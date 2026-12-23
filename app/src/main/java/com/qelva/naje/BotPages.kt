package com.qelva.naje

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.URLEncoder

/**
 * Naje Bot Pages Viewer & Sandboxed Artifacts WebView (P10-01, P10-02).
 *
 * Security & privacy invariants:
 * - Native Compose rendering for structured page JSON blocks (`heading`, `text`, `table`, `image`,
 *   `map_link`, `checklist`, `code`, `divider`, `artifact`) with unguessable server-issued share
 *   links and explicit share revocation.
 * - Artifacts run inside a locked-down WebView:
 *   - `javaScriptEnabled` is turned ON **only** for a verified sandboxed artifact origin
 *     (`https://artifact-sandbox.naje.local/artifact/<id>` served strictly in-memory via
 *     `shouldInterceptRequest`, or a verified server sandboxed artifact origin).
 *   - `allowFileAccess`, `allowContentAccess`, `allowFileAccessFromFileURLs`,
 *     `allowUniversalAccessFromFileURLs`, `domStorageEnabled`, `databaseEnabled`, geolocation,
 *     and multiple windows are ALL explicitly disabled.
 *   - Strict Content-Security-Policy (`default-src 'none'; connect-src 'none'; ...`) and
 *     `shouldInterceptRequest` fail-closed filtering block all network egress, file reads, and
 *     navigation escapes (`shouldOverrideUrlLoading` always returns `true`).
 *   - Recovers cleanly from WebView renderer crashes (`onRenderProcessGone`).
 * - All entry points stay hidden unless the server reports `NAJE_BOT_*` flags; missing server
 *   endpoints render a graceful Arabic «قريباً» state and never crash.
 * - Zero AI model or vendor names appear in any user-visible copy.
 */

private fun bp(ar: String, en: String): String = Loc.pick(ar, en)

// ── Page JSON Block Models (P10-01) ──────────────────────────────────────────

data class BotChecklistItem(
    val id: String,
    val text: String,
    val checked: Boolean = false,
)

sealed class BotPageBlock {
    abstract val id: String

    data class Heading(
        override val id: String,
        val text: String,
        val level: Int = 2,
    ) : BotPageBlock()

    data class TextBlock(
        override val id: String,
        val text: String,
        val tone: String = "body", // body | callout | quote | subtitle
    ) : BotPageBlock()

    data class TableBlock(
        override val id: String,
        val caption: String = "",
        val headers: List<String> = emptyList(),
        val rows: List<List<String>> = emptyList(),
    ) : BotPageBlock()

    data class ImageBlock(
        override val id: String,
        val url: String,
        val alt: String = "",
        val caption: String = "",
    ) : BotPageBlock()

    data class MapLinkBlock(
        override val id: String,
        val label: String,
        val address: String = "",
        val lat: Double? = null,
        val lng: Double? = null,
        val url: String = "",
    ) : BotPageBlock()

    data class ChecklistBlock(
        override val id: String,
        val title: String = "",
        val items: List<BotChecklistItem> = emptyList(),
    ) : BotPageBlock()

    data class CodeBlock(
        override val id: String,
        val language: String = "",
        val code: String = "",
        val caption: String = "",
    ) : BotPageBlock()

    data class DividerBlock(
        override val id: String,
    ) : BotPageBlock()

    data class ArtifactEmbedBlock(
        override val id: String,
        val artifactId: String = "",
        val title: String = "",
        val kind: BotArtifactKind = BotArtifactKind.HTML,
        val html: String = "",
        val chartJson: String = "",
        val sandboxUrl: String = "",
    ) : BotPageBlock()
}

data class BotPageShareState(
    val shared: Boolean = false,
    val shareId: String? = null,
    val shareUrl: String? = null,
    val sharedAt: Long? = null,
    val revokedAt: Long? = null,
    val expiresAt: Long? = null,
) {
    val activeShareUrl: String?
        get() = if (shared) shareUrl?.trim()?.takeIf { it.isNotEmpty() } else null

    /** True when [expiresAt] is set and already in the past. */
    val isExpired: Boolean
        get() {
            val exp = expiresAt ?: return false
            return exp > 0L && exp <= System.currentTimeMillis()
        }
}

data class BotPageDocument(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val botId: String = "",
    val botName: String = "",
    val blocks: List<BotPageBlock> = emptyList(),
    val rawBody: String = "",
    val pinned: Boolean = false,
    val updatedAt: Long = 0L,
    val createdAt: Long = 0L,
    val share: BotPageShareState = BotPageShareState(),
) {
    fun displayTitle(en: Boolean = !Lang.rtl): String =
        sanitizeBotCopy(title).ifBlank { Loc.pick("صفحة بدون عنوان", "Untitled page", en) }

    fun summarySnippet(en: Boolean = !Lang.rtl): String {
        val cleanSub = sanitizeBotCopy(subtitle)
        if (cleanSub.isNotBlank()) return cleanSub
        for (b in blocks) {
            when (b) {
                is BotPageBlock.TextBlock -> if (b.text.isNotBlank()) return b.text.take(120)
                is BotPageBlock.Heading -> if (b.text.isNotBlank()) return b.text.take(120)
                is BotPageBlock.ChecklistBlock -> if (b.items.isNotEmpty()) {
                    val done = b.items.count { it.checked }
                    return Loc.pick("قائمة مهام · $done/${b.items.size} مكتمل", "Checklist · $done/${b.items.size} done", en)
                }
                is BotPageBlock.TableBlock -> if (b.rows.isNotEmpty()) {
                    return Loc.pick("جدول · ${b.rows.size} صفوف", "Table · ${b.rows.size} rows", en)
                }
                is BotPageBlock.MapLinkBlock -> if (b.label.isNotBlank()) return b.label
                else -> Unit
            }
        }
        return sanitizeBotCopy(rawBody).lineSequence().firstOrNull { it.isNotBlank() }?.take(120).orEmpty()
    }
}

// ── Artifact Models (P10-02) ─────────────────────────────────────────────────

enum class BotArtifactKind(val wire: String) {
    HTML("html"),
    CHART("chart"),
    SVG("svg"),
    CODE("code"),
    MARKDOWN("markdown");

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        HTML -> Loc.pick("صفحة تفاعلية", "Interactive HTML", en)
        CHART -> Loc.pick("رسم بياني", "Chart", en)
        SVG -> Loc.pick("رسم متجهي", "Vector Graphic", en)
        CODE -> Loc.pick("كود", "Code", en)
        MARKDOWN -> Loc.pick("مستند", "Document", en)
    }

    companion object {
        fun fromWire(raw: String?): BotArtifactKind = when (raw?.trim()?.lowercase()) {
            "html", "web", "webapp", "page", "interactive", "text/html" -> HTML
            "chart", "graph", "plot", "csv_chart", "bar", "line", "pie" -> CHART
            "svg", "image/svg+xml", "diagram" -> SVG
            "markdown", "md", "text/markdown" -> MARKDOWN
            "code", "js", "ts", "python", "json", "css" -> CODE
            else -> HTML
        }
    }
}

data class BotArtifactDocument(
    val id: String,
    val title: String,
    val kind: BotArtifactKind = BotArtifactKind.HTML,
    val botId: String = "",
    val botName: String = "",
    val conversationId: String = "",
    val html: String = "",
    val code: String = "",
    val language: String = "",
    val chartJson: String = "",
    val sandboxUrl: String = "",
    val updatedAt: Long = 0L,
    val version: Int = 1,
) {
    fun displayTitle(en: Boolean = !Lang.rtl): String =
        sanitizeBotCopy(title).ifBlank { Loc.pick("مخرج تفاعلي", "Untitled artifact", en) }

    fun inspectableSource(): String = when {
        html.isNotBlank() -> html
        chartJson.isNotBlank() -> chartJson
        code.isNotBlank() -> code
        else -> ""
    }
}

// ── Sandbox Origin & Security Validation (P10-02 + Audit §6.4) ──────────────

const val BOT_ARTIFACT_SANDBOX_HOST = "artifact-sandbox.naje.local"
private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,96}$")

/** Builds the dedicated synthetic HTTPS sandbox origin for an in-memory artifact document. */
fun buildSandboxedArtifactOriginUrl(artifactId: String): String {
    val safeId = artifactId.trim().replace(Regex("[^A-Za-z0-9_-]"), "").take(64).ifBlank { "inline" }
    return "https://$BOT_ARTIFACT_SANDBOX_HOST/artifact/$safeId"
}

/**
 * Resolves the target sandbox origin URL for an artifact.
 * Prefers our synthetic in-memory origin whenever inline HTML/chart/SVG/code payload is available,
 * and otherwise validates any server-supplied sandbox URL strictly against [isAllowedArtifactSandboxOrigin].
 */
fun resolveArtifactSandboxUrl(artifact: BotArtifactDocument): String {
    val hasInlinePayload = artifact.html.isNotBlank() ||
        artifact.chartJson.isNotBlank() ||
        artifact.code.isNotBlank()
    if (hasInlinePayload) {
        return buildSandboxedArtifactOriginUrl(artifact.id)
    }
    val candidate = artifact.sandboxUrl.trim()
    if (candidate.isNotEmpty() && isAllowedArtifactSandboxOrigin(candidate)) {
        return candidate
    }
    return buildSandboxedArtifactOriginUrl(artifact.id)
}

/**
 * Returns `true` ONLY when [url] belongs to a verified sandboxed artifact origin:
 * 1. The synthetic in-memory sandbox host `https://artifact-sandbox.naje.local/artifact/<id>`
 * 2. A server-hosted HTTPS sandbox path on `*.qelvaai.com` or `*.qelva.site` containing `/artifacts/` or `/artifact-sandbox/`
 *
 * Explicitly rejects `file://`, `content://`, `javascript:`, `data:`, `blob:`, `http://`,
 * URLs with embedded userinfo (`user:pass@`), IP literals, and arbitrary external origins.
 */
fun isAllowedArtifactSandboxOrigin(url: String?): Boolean {
    val raw = url?.trim().orEmpty()
    if (raw.isEmpty() || raw.length > 2048) return false
    val uri = runCatching { URI(raw) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (!uri.rawUserInfo.isNullOrEmpty()) return false
    val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
    val path = uri.rawPath.orEmpty()

    if (host == BOT_ARTIFACT_SANDBOX_HOST) {
        return path.startsWith("/artifact/") && path.length > "/artifact/".length && !path.contains("..")
    }

    val isTrustedSandboxHost = host == "naje-ai.qelvaai.com" ||
        host == "sandbox.qelvaai.com" ||
        host == "artifacts.qelvaai.com" ||
        host.endsWith(".sandbox.qelvaai.com") ||
        host.endsWith(".qelva.site")
    if (!isTrustedSandboxHost) return false

    return (path.startsWith("/api/bot/artifacts/") ||
        path.startsWith("/api/artifacts/") ||
        path.startsWith("/artifact-sandbox/")) &&
        !path.contains("..")
}

/**
 * Strict gate for `WebSettings.javaScriptEnabled`: JS is enabled **only** for verified sandboxed
 * artifact origins. Any non-sandbox URL keeps JS disabled.
 */
fun shouldEnableArtifactWebViewJs(url: String?): Boolean = isAllowedArtifactSandboxOrigin(url)

/**
 * Fail-closed filter for `WebViewClient.shouldInterceptRequest`.
 * Allows ONLY the exact sandboxed artifact document URL and safe inline `data:image/` / `blob:` URIs.
 * Blocks all external network egress, `file://`, `content://`, `ftp://`, and cross-origin fetches.
 */
fun isAllowedArtifactSubresourceUrl(url: String?, allowedDocumentUrl: String): Boolean {
    val raw = url?.trim().orEmpty()
    if (raw.isEmpty()) return false
    if (raw == allowedDocumentUrl) return true
    val lower = raw.lowercase()
    if (lower.startsWith("data:image/png;") ||
        lower.startsWith("data:image/jpeg;") ||
        lower.startsWith("data:image/webp;") ||
        lower.startsWith("data:image/svg+xml;") ||
        lower.startsWith("data:font/")
    ) {
        return true
    }
    return false
}

/** Strict Content-Security-Policy header enforcing zero network egress and no framing/objects. */
fun buildArtifactCspHeader(): String =
    "default-src 'none'; " +
        "script-src 'unsafe-inline'; " +
        "style-src 'unsafe-inline'; " +
        "img-src data: blob:; " +
        "font-src data:; " +
        "connect-src 'none'; " +
        "form-action 'none'; " +
        "frame-src 'none'; " +
        "frame-ancestors 'none'; " +
        "object-src 'none'; " +
        "base-uri 'none';"

/**
 * Validates a safe external HTTPS image or web URL (blocks `file://`, `content://`, `javascript:`,
 * `data:`, private/loopback IP ranges, and embedded credentials).
 */
fun validateSafeHttpsUrl(raw: String?): String? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty() || s.length > 2048) return null
    val uri = runCatching { URI(s) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    if (!uri.rawUserInfo.isNullOrEmpty()) return null
    val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
    if (host.isEmpty() || host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return null
    if (isPrivateOrLoopbackHost(host)) return null
    return s
}

/**
 * Validates a safe map link URL (`https://...` or `geo:lat,lng`) or builds a safe `geo:` URI
 * from coordinates/address so opening a map card never executes unsafe intents.
 */
fun resolveSafeMapLinkUri(block: BotPageBlock.MapLinkBlock): String? {
    validateSafeHttpsUrl(block.url)?.let { return it }
    val rawUrl = block.url.trim()
    if (rawUrl.startsWith("geo:", ignoreCase = true) && !rawUrl.contains('\n') && rawUrl.length <= 256) {
        return rawUrl
    }
    val lat = block.lat
    val lng = block.lng
    if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
        val q = URLEncoder.encode(block.label.ifBlank { block.address }.ifBlank { "$lat,$lng" }, "UTF-8")
        return "geo:$lat,$lng?q=$lat,$lng($q)"
    }
    val addr = block.address.ifBlank { block.label }.trim()
    if (addr.isNotEmpty()) {
        return "geo:0,0?q=${URLEncoder.encode(addr, "UTF-8")}"
    }
    return null
}

private fun isPrivateOrLoopbackHost(host: String): Boolean {
    if (host == "::1" || host == "[::1]" || host.startsWith("127.") || host.startsWith("10.") ||
        host.startsWith("169.254.") || host.startsWith("192.168.") || host == "0.0.0.0"
    ) return true
    if (host.startsWith("172.")) {
        val second = host.removePrefix("172.").substringBefore('.').toIntOrNull()
        if (second != null && second in 16..31) return true
    }
    return false
}

// ── URL Reference Detectors (Open from Chat & Library) ───────────────────────

/** Extracts a Bot Page ID if [url] points to a Naje Bot page (`/api/bot/pages/:id`, `/pages/:id`, `/p/:id`, `naje://page/:id`). */
fun extractBotPageIdFromUrl(url: String?): String? {
    val raw = url?.trim().orEmpty()
    if (raw.isEmpty()) return null
    if (raw.startsWith("naje://page/", ignoreCase = true)) {
        val id = raw.substringAfter("naje://page/").substringBefore('?').substringBefore('#').trim()
        return id.takeIf { SAFE_ID_REGEX.matches(it) }
    }
    val uri = runCatching { URI(raw) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (host.isNotEmpty() && !host.endsWith("qelvaai.com") && !host.endsWith("qelva.site") && host != BOT_ARTIFACT_SANDBOX_HOST) {
        return null
    }
    val path = uri.rawPath.orEmpty().trimEnd('/')
    val patterns = listOf(
        Regex("^/api/bot/pages/([A-Za-z0-9_-]{2,80})$"),
        Regex("^/api/bots/pages/([A-Za-z0-9_-]{2,80})$"),
        Regex("^/bot/pages/([A-Za-z0-9_-]{2,80})$"),
        Regex("^/pages/([A-Za-z0-9_-]{2,80})$"),
        Regex("^/p/([A-Za-z0-9_-]{4,80})$"),
    )
    for (rx in patterns) {
        rx.matchEntire(path)?.let { return it.groupValues[1] }
    }
    return null
}

/** Extracts a Bot Artifact ID if [url] points to a Naje Bot artifact (`/api/bot/artifacts/:id`, `/artifact-sandbox/:id`, `naje://artifact/:id`). */
fun extractBotArtifactIdFromUrl(url: String?): String? {
    val raw = url?.trim().orEmpty()
    if (raw.isEmpty()) return null
    if (raw.startsWith("naje://artifact/", ignoreCase = true)) {
        val id = raw.substringAfter("naje://artifact/").substringBefore('?').substringBefore('#').trim()
        return id.takeIf { SAFE_ID_REGEX.matches(it) }
    }
    val uri = runCatching { URI(raw) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (host.isNotEmpty() && !host.endsWith("qelvaai.com") && !host.endsWith("qelva.site") && host != BOT_ARTIFACT_SANDBOX_HOST) {
        return null
    }
    val path = uri.rawPath.orEmpty().trimEnd('/')
    val patterns = listOf(
        Regex("^/api/bot/artifacts/([A-Za-z0-9_-]{2,80})(?:/sandbox)?$"),
        Regex("^/bot/artifacts/([A-Za-z0-9_-]{2,80})$"),
        Regex("^/artifact-sandbox/([A-Za-z0-9_-]{2,80})$"),
        Regex("^/artifact/([A-Za-z0-9_-]{2,80})$"),
    )
    for (rx in patterns) {
        rx.matchEntire(path)?.let { return it.groupValues[1] }
    }
    return null
}

// ── Artifact HTML Sanitizer & Self-Contained Chart Builder ───────────────────

private val DANGEROUS_ARTIFACT_TAG_REGEX = Regex(
    """(?is)<(?:base|iframe|frame|frameset|object|embed|applet)\b[^>]*>.*?</(?:base|iframe|frame|frameset|object|embed|applet)>|<(?:base|iframe|frame|object|embed|applet)\b[^>]*/?>""",
)
private val META_REFRESH_REGEX = Regex("""(?is)<meta\b[^>]*http-equiv\s*=\s*["']?refresh["']?[^>]*>""")
private val EXTERNAL_SCRIPT_SRC_REGEX = Regex("""(?is)<script\b[^>]*\bsrc\s*=\s*["'][^"']+["'][^>]*>.*?</script>""")
private val EXTERNAL_LINK_REGEX = Regex("""(?is)<link\b[^>]*\bhref\s*=\s*["'](?:https?:|//|file:|content:)[^"']+["'][^>]*>""")
private val FILE_SCHEME_REGEX = Regex("""(?i)\b(?:file|content)://[^\s"'<>]+""")

/**
 * Strips high-risk tags (`<base>`, `<iframe>`, `<object>`, `<embed>`, `<meta http-equiv=refresh>`),
 * external `<script src>` / `<link href>` loaders, and `file://` / `content://` references from
 * an artifact HTML fragment before wrapping it under our strict CSP document shell.
 */
fun sanitizeArtifactHtmlFragment(raw: String): String {
    if (raw.isBlank()) return ""
    var cleaned = raw
    cleaned = DANGEROUS_ARTIFACT_TAG_REGEX.replace(cleaned, "")
    cleaned = META_REFRESH_REGEX.replace(cleaned, "")
    cleaned = EXTERNAL_SCRIPT_SRC_REGEX.replace(cleaned, "")
    cleaned = EXTERNAL_LINK_REGEX.replace(cleaned, "")
    cleaned = FILE_SCHEME_REGEX.replace(cleaned, "")
    return cleaned.trim()
}

private fun escapeHtml(s: String): String = s
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&#39;")

/**
 * Builds the locked-down HTML document served strictly from the sandboxed artifact origin.
 * Includes a strict `<meta http-equiv="Content-Security-Policy">` matching [buildArtifactCspHeader],
 * Arabic-first RTL layout support, dark/light styling, and a pure zero-network interactive SVG
 * renderer for `CHART` artifacts.
 */
fun buildLockedDownArtifactHtml(
    artifact: BotArtifactDocument,
    dark: Boolean = false,
    rtl: Boolean = Lang.rtl,
): String {
    val csp = escapeHtml(buildArtifactCspHeader())
    val dir = if (rtl) "rtl" else "ltr"
    val bg = if (dark) "#0B0C10" else "#FFFFFF"
    val fg = if (dark) "#F4F4F5" else "#18181B"
    val muted = if (dark) "#A1A1AA" else "#71717A"
    val cardBg = if (dark) "#161820" else "#F8FAFC"
    val border = if (dark) "#27272A" else "#E4E4E7"
    val titleEsc = escapeHtml(artifact.displayTitle(en = !rtl))

    val bodyHtml = when (artifact.kind) {
        BotArtifactKind.CHART -> buildSelfContainedChartBodyHtml(artifact, dark = dark, rtl = rtl)
        BotArtifactKind.SVG -> {
            val rawSvg = sanitizeArtifactHtmlFragment(artifact.html.ifBlank { artifact.code })
            """<div class="svg-wrap">$rawSvg</div>"""
        }
        BotArtifactKind.CODE, BotArtifactKind.MARKDOWN -> {
            val src = escapeHtml(sanitizeBotCopy(artifact.code.ifBlank { artifact.html }))
            """<pre class="code-box" dir="ltr"><code>$src</code></pre>"""
        }
        BotArtifactKind.HTML -> {
            val fragment = sanitizeArtifactHtmlFragment(artifact.html.ifBlank { artifact.code })
            if (fragment.isBlank()) {
                val emptyMsg = if (rtl) "لا يوجد محتوى للعرض حالياً." else "No artifact content available yet."
                """<div class="empty">$emptyMsg</div>"""
            } else {
                // Strip outer <html>/<head>/<body> tags if the server sent a full document so our strict CSP head always wins.
                stripOuterHtmlShell(fragment)
            }
        }
    }

    return """<!DOCTYPE html>
<html lang="${if (rtl) "ar" else "en"}" dir="$dir">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=3.0" />
<meta http-equiv="Content-Security-Policy" content="$csp" />
<title>$titleEsc</title>
<style>
  :root { color-scheme: ${if (dark) "dark" else "light"}; }
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 14px;
    background: $bg; color: $fg;
    font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
    line-height: 1.6; overflow-x: auto;
  }
  img, svg, canvas, table { max-width: 100%; }
  .svg-wrap { display: flex; justify-content: center; align-items: center; padding: 8px; }
  .code-box {
    background: $cardBg; border: 1px solid $border; border-radius: 14px;
    padding: 14px; overflow-x: auto; font-family: ui-monospace, SFMono-Regular, monospace;
    font-size: 13px; line-height: 1.55; white-space: pre-wrap; word-break: break-word;
  }
  .empty { text-align: center; color: $muted; padding: 36px 16px; font-size: 14px; }
  .chart-card {
    background: $cardBg; border: 1px solid $border; border-radius: 16px; padding: 16px;
  }
  .chart-title { font-size: 16px; font-weight: 700; margin: 0 0 4px 0; }
  .chart-sub { font-size: 12px; color: $muted; margin: 0 0 12px 0; }
  .chart-tip {
    margin-top: 10px; font-size: 13px; color: $fg; min-height: 20px;
    padding: 8px 10px; border-radius: 10px; background: ${if (dark) "#1F222C" else "#EEF2FF"};
  }
  .legend { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 10px; font-size: 12px; color: $muted; }
  .legend-item { display: inline-flex; align-items: center; gap: 6px; }
  .legend-dot { width: 10px; height: 10px; border-radius: 999px; display: inline-block; }
</style>
</head>
<body>
$bodyHtml
</body>
</html>"""
}

private fun stripOuterHtmlShell(raw: String): String {
    val bodyMatch = Regex("""(?is)<body\b[^>]*>(.*)</body>""").find(raw)
    val styleMatches = Regex("""(?is)<style\b[^>]*>.*?</style>""").findAll(raw).map { it.value }.joinToString("\n")
    val bodyContent = bodyMatch?.groupValues?.get(1) ?: raw
        .replace(Regex("""(?is)<!doctype[^>]*>"""), "")
        .replace(Regex("""(?is)</?(?:html|head|body)\b[^>]*>"""), "")
    return if (bodyMatch != null && styleMatches.isNotBlank()) "$styleMatches\n$bodyContent" else bodyContent
}

private fun buildSelfContainedChartBodyHtml(
    artifact: BotArtifactDocument,
    dark: Boolean,
    rtl: Boolean,
): String {
    // If the server already sent sanitized chart HTML with no JSON spec, render it cleanly.
    if (artifact.chartJson.isBlank() && artifact.html.isNotBlank()) {
        return stripOuterHtmlShell(sanitizeArtifactHtmlFragment(artifact.html))
    }

    val spec = runCatching { JSONObject(artifact.chartJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
    val chartType = spec.optString("type", "bar").trim().lowercase()
    val chartTitle = escapeHtml(sanitizeBotCopy(spec.optString("title").ifBlank { artifact.displayTitle(en = !rtl) }))
    val chartSubtitle = escapeHtml(sanitizeBotCopy(spec.optString("subtitle")))
    val unit = escapeHtml(sanitizeBotCopy(spec.optString("unit")))

    val labels = mutableListOf<String>()
    spec.optJSONArray("labels")?.let { arr ->
        for (i in 0 until arr.length()) labels.add(sanitizeBotCopy(arr.optString(i)))
    }
    val values = mutableListOf<Double>()
    val firstDataset = spec.optJSONArray("datasets")?.optJSONObject(0)
    val dataArr = firstDataset?.optJSONArray("data") ?: spec.optJSONArray("values") ?: spec.optJSONArray("data")
    if (dataArr != null) {
        for (i in 0 until dataArr.length()) {
            val item = dataArr.opt(i)
            when (item) {
                is Number -> values.add(item.toDouble())
                is JSONObject -> {
                    if (labels.size <= i) labels.add(sanitizeBotCopy(item.optString("label", item.optString("name", "#${i + 1}"))))
                    values.add(item.optDouble("value", item.optDouble("y", 0.0)))
                }
                is String -> values.add(item.toDoubleOrNull() ?: 0.0)
            }
        }
    }
    if (values.isEmpty()) {
        val emptyMsg = if (rtl) "لا توجد بيانات رقمية في الرسم البياني." else "No numeric data in this chart."
        return """<div class="empty">$emptyMsg</div>"""
    }
    while (labels.size < values.size) labels.add("#${labels.size + 1}")

    val palette = listOf("#2563EB", "#10B981", "#F59E0B", "#EC4899", "#8B5CF6", "#06B6D4", "#EF4444", "#14B8A6")
    val gridColor = if (dark) "#27272A" else "#E4E4E7"
    val labelColor = if (dark) "#D4D4D8" else "#3F3F46"
    val maxVal = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
    val w = 340
    val h = 210
    val padL = 34
    val padR = 16
    val padT = 18
    val padB = 34
    val plotW = w - padL - padR
    val plotH = h - padT - padB

    val svgBody = StringBuilder()
    if (chartType == "pie" || chartType == "doughnut") {
        val total = values.sum().takeIf { it > 0.0 } ?: 1.0
        val cx = w / 2.0
        val cy = h / 2.0
        val r = 74.0
        var angle = -Math.PI / 2.0
        values.forEachIndexed { idx, v ->
            val sweep = (v / total) * Math.PI * 2.0
            val x1 = cx + r * Math.cos(angle)
            val y1 = cy + r * Math.sin(angle)
            val x2 = cx + r * Math.cos(angle + sweep)
            val y2 = cy + r * Math.sin(angle + sweep)
            val large = if (sweep > Math.PI) 1 else 0
            val col = palette[idx % palette.size]
            val lbl = escapeHtml(labels[idx])
            val pct = "%.1f%%".format((v / total) * 100.0)
            val valStr = if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)
            svgBody.append(
                """<path d="M $cx $cy L $x1 $y1 A $r $r 0 $large 1 $x2 $y2 Z" fill="$col" data-tip="$lbl: $valStr $unit ($pct)" style="cursor:pointer" />""",
            )
            angle += sweep
        }
        if (chartType == "doughnut") {
            svgBody.append("""<circle cx="$cx" cy="$cy" r="38" fill="${if (dark) "#161820" else "#F8FAFC"}" />""")
        }
    } else if (chartType == "line" || chartType == "area") {
        for (g in 0..3) {
            val y = padT + (plotH * g / 3.0)
            svgBody.append("""<line x1="$padL" y1="$y" x2="${w - padR}" y2="$y" stroke="$gridColor" stroke-width="1" />""")
        }
        val pts = values.mapIndexed { idx, v ->
            val x = if (values.size == 1) padL + plotW / 2.0 else padL + (plotW * idx / (values.size - 1).toDouble())
            val y = padT + plotH - ((v.coerceAtLeast(0.0) / maxVal) * plotH)
            x to y
        }
        val poly = pts.joinToString(" ") { (x, y) -> "%.1f,%.1f".format(x, y) }
        if (chartType == "area") {
            val firstX = pts.first().first
            val lastX = pts.last().first
            val baseY = padT + plotH
            svgBody.append("""<polygon points="$firstX,$baseY $poly $lastX,$baseY" fill="#2563EB" fill-opacity="0.16" />""")
        }
        svgBody.append("""<polyline fill="none" stroke="#2563EB" stroke-width="2.5" points="$poly" />""")
        pts.forEachIndexed { idx, (x, y) ->
            val v = values[idx]
            val valStr = if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)
            val lbl = escapeHtml(labels[idx])
            svgBody.append("""<circle cx="$x" cy="$y" r="5" fill="#2563EB" data-tip="$lbl: $valStr $unit" style="cursor:pointer" />""")
            svgBody.append("""<text x="$x" y="${h - 10}" text-anchor="middle" fill="$labelColor" font-size="10">${escapeHtml(labels[idx].take(10))}</text>""")
        }
    } else {
        // Default: interactive bar chart
        for (g in 0..3) {
            val y = padT + (plotH * g / 3.0)
            svgBody.append("""<line x1="$padL" y1="$y" x2="${w - padR}" y2="$y" stroke="$gridColor" stroke-width="1" />""")
        }
        val slot = plotW.toDouble() / values.size.coerceAtLeast(1)
        val barW = (slot * 0.58).coerceIn(10.0, 44.0)
        values.forEachIndexed { idx, v ->
            val barH = ((v.coerceAtLeast(0.0) / maxVal) * plotH).coerceAtLeast(2.0)
            val x = padL + idx * slot + (slot - barW) / 2.0
            val y = padT + plotH - barH
            val col = palette[idx % palette.size]
            val valStr = if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)
            val lbl = escapeHtml(labels[idx])
            svgBody.append("""<rect x="$x" y="$y" width="$barW" height="$barH" rx="6" fill="$col" data-tip="$lbl: $valStr $unit" style="cursor:pointer" />""")
            svgBody.append("""<text x="${x + barW / 2.0}" y="${h - 10}" text-anchor="middle" fill="$labelColor" font-size="10">${escapeHtml(labels[idx].take(10))}</text>""")
        }
    }

    val legendHtml = labels.mapIndexed { idx, lbl ->
        val v = values[idx]
        val valStr = if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)
        val col = palette[idx % palette.size]
        """<span class="legend-item"><span class="legend-dot" style="background:$col"></span>${escapeHtml(lbl)} ($valStr${if (unit.isNotBlank()) " $unit" else ""})</span>"""
    }.joinToString("")

    val tapHint = if (rtl) "اضغط على أي عنصر في الرسم لعرض التفاصيل." else "Tap any item in the chart for details."
    return """<div class="chart-card">
  <h2 class="chart-title">$chartTitle</h2>
  ${if (chartSubtitle.isNotBlank()) """<p class="chart-sub">$chartSubtitle</p>""" else ""}
  <svg viewBox="0 0 $w $h" width="100%" role="img" aria-label="$chartTitle">$svgBody</svg>
  <div id="tip" class="chart-tip">$tapHint</div>
  <div class="legend">$legendHtml</div>
</div>
<script>
(function(){
  var tip = document.getElementById('tip');
  var nodes = document.querySelectorAll('[data-tip]');
  for (var i = 0; i < nodes.length; i++) {
    nodes[i].addEventListener('click', function(e) {
      var t = e.currentTarget.getAttribute('data-tip');
      if (tip && t) tip.textContent = t;
    });
  }
})();
</script>"""
}

// ── JSON Parsers (Pages, Blocks, Share State & Artifacts) ────────────────────

private fun JSONObject.pStr(vararg keys: String): String {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val v = optString(k).trim()
            if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
        }
    }
    return ""
}

private fun JSONObject.pLong(vararg keys: String): Long? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            when (val v = opt(k)) {
                is Number -> return v.toLong()
                is String -> v.trim().toLongOrNull()?.let { return it }
            }
        }
    }
    return null
}

private fun JSONObject.pDouble(vararg keys: String): Double? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            when (val v = opt(k)) {
                is Number -> return v.toDouble()
                is String -> v.trim().toDoubleOrNull()?.let { return it }
            }
        }
    }
    return null
}

fun parseBotPageShareState(json: JSONObject?): BotPageShareState {
    if (json == null) return BotPageShareState()
    val shareObj = json.optJSONObject("share") ?: json
    val shareId = shareObj.pStr("shareId", "share_id", "publicId", "public_id", "token").ifBlank { null }
    val shareUrl = shareObj.pStr("shareUrl", "share_url", "publicUrl", "public_url", "url").ifBlank { null }
    val revokedAt = shareObj.pLong("revokedAt", "revoked_at")
    val explicitlyRevoked = shareObj.optBoolean("revoked", false)
    val sharedFlag = if (shareObj.has("shared")) {
        shareObj.optBoolean("shared", false)
    } else if (shareObj.has("isPublic")) {
        shareObj.optBoolean("isPublic", false)
    } else if (shareObj.has("public")) {
        shareObj.optBoolean("public", false)
    } else {
        !explicitlyRevoked && (shareId != null || shareUrl != null)
    }
    // An expired link is not active even if the server still echoes shareId/shareUrl:
    // never derive `shared=true` from the mere presence of id/url fields.
    val expiresAt = shareObj.pLong("expiresAt", "expires_at")
    val expired = expiresAt != null && expiresAt > 0L && expiresAt <= System.currentTimeMillis()
    val effectiveShared = sharedFlag && !explicitlyRevoked && !expired
    return BotPageShareState(
        shared = effectiveShared,
        shareId = if (effectiveShared) shareId else null,
        shareUrl = if (effectiveShared) shareUrl else null,
        sharedAt = shareObj.pLong("sharedAt", "shared_at"),
        revokedAt = revokedAt,
        expiresAt = expiresAt,
    )
}

private fun shareSignalContainer(json: JSONObject): JSONObject =
    json.optJSONObject("share") ?: json

/** True when the payload carries any share-state field (nested `share` object or flat). */
internal fun hasAnyShareSignal(json: JSONObject): Boolean {
    if (json.has("share")) return true
    val o = shareSignalContainer(json)
    return listOf(
        "shared", "isPublic", "public",
        "shareId", "share_id", "publicId", "public_id", "token",
        "shareUrl", "share_url", "publicUrl", "public_url", "url",
        "sharedAt", "shared_at", "revoked", "revokedAt", "revoked_at",
        "expiresAt", "expires_at",
    ).any { o.has(it) }
}

/** True when the payload carries any revocation-confirmation field. */
internal fun hasAnyRevokeSignal(json: JSONObject): Boolean {
    if (json.has("share")) return hasAnyShareSignal(json)
    val o = shareSignalContainer(json)
    return listOf(
        "revoked", "revokedAt", "revoked_at", "deleted",
        "ok", "success", "shared", "isPublic", "public",
    ).any { o.has(it) }
}

/**
 * Parses a revoke-share response into the cleared share state, or returns null when the
 * response does NOT explicitly confirm revocation (no revoke signal, or the server still
 * reports `shared:true`). Callers must treat null as a failed revoke and keep the old link.
 */
internal fun parseBotPageRevokeConfirmation(json: JSONObject): BotPageShareState? {
    if (!hasAnyRevokeSignal(json)) return null
    val state = parseBotPageShareState(json)
    if (state.shared) return null
    return state.copy(
        shared = false,
        shareId = null,
        shareUrl = null,
        revokedAt = state.revokedAt ?: System.currentTimeMillis(),
    )
}

/** Builds the `PATCH /api/bot/pages/:id` checklist-toggle body with an idempotency operation id. */
internal fun buildPageChecklistTogglePayload(
    blockId: String,
    itemId: String,
    checked: Boolean,
    operationId: String,
): JSONObject = JSONObject()
    .put("operationId", operationId)
    .put("checklistToggle", JSONObject().put("blockId", blockId).put("itemId", itemId).put("checked", checked))

/** Unique per-attempt operation id (`<prefix>_<uuid>`) for idempotent mutations + retries. */
internal fun newBotOperationId(prefix: String): String =
    "${prefix.trim().ifBlank { "op" }}_${java.util.UUID.randomUUID()}"

fun parseBotPageBlocks(arr: JSONArray?): List<BotPageBlock> {
    if (arr == null || arr.length() == 0) return emptyList()
    val out = mutableListOf<BotPageBlock>()
    // Server/bot content repeats ids; LazyColumn keys must be unique or Compose
    // throws. First use keeps the id, repeats get a stable "#n" suffix.
    val seenIds = HashMap<String, Int>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val rawBid = obj.pStr("id", "blockId").ifBlank { "blk_$i" }
        val dup = seenIds.getOrDefault(rawBid, 0)
        seenIds[rawBid] = dup + 1
        val bid = if (dup == 0) rawBid else "$rawBid#$dup"
        when (val type = obj.pStr("type", "kind").lowercase()) {
            "heading", "h1", "h2", "h3", "title" -> {
                val lvl = when (type) {
                    "h1", "title" -> 1
                    "h2" -> 2
                    "h3" -> 3
                    else -> obj.optInt("level", 2).coerceIn(1, 3)
                }
                val txt = sanitizeBotCopy(obj.pStr("text", "title", "content", "value"))
                if (txt.isNotBlank()) out.add(BotPageBlock.Heading(id = bid, text = txt, level = lvl))
            }

            "text", "paragraph", "prose", "markdown", "callout", "quote", "note", "subtitle" -> {
                val txt = sanitizeBotCopy(obj.pStr("text", "body", "content", "markdown", "value"))
                val tone = when {
                    type == "callout" || type == "note" -> "callout"
                    type == "quote" -> "quote"
                    type == "subtitle" -> "subtitle"
                    else -> obj.pStr("tone", "variant").lowercase().ifBlank { "body" }
                }
                if (txt.isNotBlank()) out.add(BotPageBlock.TextBlock(id = bid, text = txt, tone = tone))
            }

            "table", "grid" -> {
                val caption = sanitizeBotCopy(obj.pStr("caption", "title", "label"))
                val headers = buildList {
                    val hArr = obj.optJSONArray("headers") ?: obj.optJSONArray("columns")
                    if (hArr != null) {
                        for (h in 0 until hArr.length()) add(sanitizeBotCopy(hArr.optString(h)))
                    }
                }
                val rows = buildList {
                    val rArr = obj.optJSONArray("rows") ?: obj.optJSONArray("data")
                    if (rArr != null) {
                        for (r in 0 until rArr.length()) {
                            val rowArr = rArr.optJSONArray(r) ?: continue
                            val cells = buildList {
                                for (c in 0 until rowArr.length()) add(sanitizeBotCopy(rowArr.optString(c)))
                            }
                            if (cells.isNotEmpty()) add(cells)
                        }
                    }
                }
                if (headers.isNotEmpty() || rows.isNotEmpty()) {
                    out.add(BotPageBlock.TableBlock(id = bid, caption = caption, headers = headers, rows = rows))
                }
            }

            "image", "img", "photo" -> {
                val safeUrl = validateSafeHttpsUrl(obj.pStr("url", "src", "imageUrl"))
                val alt = sanitizeBotCopy(obj.pStr("alt", "title"))
                val caption = sanitizeBotCopy(obj.pStr("caption", "subtitle"))
                if (safeUrl != null) {
                    out.add(BotPageBlock.ImageBlock(id = bid, url = safeUrl, alt = alt, caption = caption))
                } else if (alt.isNotBlank() || caption.isNotBlank()) {
                    out.add(BotPageBlock.TextBlock(id = bid, text = caption.ifBlank { alt }, tone = "callout"))
                }
            }

            "map", "map_link", "maplink", "location", "place" -> {
                val label = sanitizeBotCopy(obj.pStr("label", "title", "name", "place"))
                val address = sanitizeBotCopy(obj.pStr("address", "subtitle", "description"))
                val lat = obj.pDouble("lat", "latitude")
                val lng = obj.pDouble("lng", "lon", "longitude")
                val url = obj.pStr("url", "href", "link")
                if (label.isNotBlank() || address.isNotBlank() || (lat != null && lng != null) || url.isNotBlank()) {
                    out.add(
                        BotPageBlock.MapLinkBlock(
                            id = bid,
                            label = label.ifBlank { address }.ifBlank { bp("موقع على الخريطة", "Map location") },
                            address = address,
                            lat = lat,
                            lng = lng,
                            url = url,
                        ),
                    )
                }
            }

            "checklist", "todos", "todo_list", "tasks" -> {
                val title = sanitizeBotCopy(obj.pStr("title", "label", "heading"))
                val itemsArr = obj.optJSONArray("items") ?: obj.optJSONArray("todos")
                val items = buildList {
                    if (itemsArr != null) {
                        for (j in 0 until itemsArr.length()) {
                            val rawItem = itemsArr.opt(j)
                            when (rawItem) {
                                is JSONObject -> {
                                    val iid = rawItem.pStr("id", "itemId").ifBlank { "${bid}_item_$j" }
                                    val txt = sanitizeBotCopy(rawItem.pStr("text", "label", "content", "title"))
                                    val checked = rawItem.optBoolean("checked", rawItem.optBoolean("done", rawItem.optBoolean("completed", false)))
                                    if (txt.isNotBlank()) add(BotChecklistItem(id = iid, text = txt, checked = checked))
                                }
                                is String -> {
                                    val txt = sanitizeBotCopy(rawItem)
                                    if (txt.isNotBlank()) add(BotChecklistItem(id = "${bid}_item_$j", text = txt, checked = false))
                                }
                            }
                        }
                    }
                }
                if (items.isNotEmpty()) {
                    out.add(BotPageBlock.ChecklistBlock(id = bid, title = title, items = items))
                }
            }

            "code", "snippet" -> {
                val lang = obj.pStr("language", "lang")
                val code = obj.pStr("code", "content", "text")
                val caption = sanitizeBotCopy(obj.pStr("caption", "title"))
                if (code.isNotBlank()) {
                    out.add(BotPageBlock.CodeBlock(id = bid, language = lang, code = code, caption = caption))
                }
            }

            "divider", "hr", "rule" -> out.add(BotPageBlock.DividerBlock(id = bid))

            "artifact", "chart", "html", "embed" -> {
                val aid = obj.pStr("artifactId", "artifact_id", "id").ifBlank { bid }
                val title = sanitizeBotCopy(obj.pStr("title", "label"))
                val kind = BotArtifactKind.fromWire(obj.pStr("artifactKind", "kind").ifBlank { if (type == "chart") "chart" else "html" })
                val html = obj.pStr("html", "content")
                val chartSpec = obj.optJSONObject("chart")?.toString()
                    ?: obj.optJSONObject("spec")?.toString()
                    ?: obj.pStr("chartJson", "specJson")
                val sandboxUrl = obj.pStr("sandboxUrl", "sandbox_url", "url")
                out.add(
                    BotPageBlock.ArtifactEmbedBlock(
                        id = bid,
                        artifactId = aid,
                        title = title,
                        kind = kind,
                        html = html,
                        chartJson = chartSpec,
                        sandboxUrl = sandboxUrl,
                    ),
                )
            }

            else -> {
                val fallback = sanitizeBotCopy(obj.pStr("text", "content", "body", "title"))
                if (fallback.isNotBlank()) out.add(BotPageBlock.TextBlock(id = bid, text = fallback))
            }
        }
    }
    return out
}

/**
 * Converts a legacy markdown/plain `save_page` body string into native [BotPageBlock]s
 * (headings, checklists `- [ ]`/`- [x]`, markdown tables, dividers, and paragraphs) so legacy
 * pages also render natively in Compose.
 */
fun parseLegacyBodyToBlocks(body: String): List<BotPageBlock> {
    val clean = sanitizeBotCopy(body)
    if (clean.isBlank()) return emptyList()
    val lines = clean.lines()
    val out = mutableListOf<BotPageBlock>()
    val para = StringBuilder()
    var idx = 0
    var i = 0

    fun flushPara() {
        val text = para.toString().trim()
        if (text.isNotEmpty()) {
            out.add(BotPageBlock.TextBlock(id = "p_${idx++}", text = text))
        }
        para.clear()
    }

    val tableSepRx = Regex("""^\s*\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)*\|?\s*$""")
    val checkRx = Regex("""^\s*[-*•]\s*\[([ xX✓✔])]\s+(.+)$""")

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> {
                flushPara()
                i++
            }
            trimmed.startsWith("#") -> {
                flushPara()
                val lvl = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 3)
                val txt = trimmed.dropWhile { it == '#' }.trim()
                if (txt.isNotEmpty()) out.add(BotPageBlock.Heading(id = "h_${idx++}", text = txt, level = lvl))
                i++
            }
            trimmed == "---" || trimmed == "***" -> {
                flushPara()
                out.add(BotPageBlock.DividerBlock(id = "d_${idx++}"))
                i++
            }
            checkRx.matches(trimmed) -> {
                flushPara()
                val items = mutableListOf<BotChecklistItem>()
                val cid = "chk_${idx++}"
                var ci = 0
                while (i < lines.size) {
                    val m = checkRx.matchEntire(lines[i].trim()) ?: break
                    val done = m.groupValues[1].trim().isNotEmpty()
                    items.add(BotChecklistItem(id = "${cid}_${ci++}", text = m.groupValues[2].trim(), checked = done))
                    i++
                }
                if (items.isNotEmpty()) out.add(BotPageBlock.ChecklistBlock(id = cid, items = items))
            }
            trimmed.startsWith("|") && i + 1 < lines.size && tableSepRx.matches(lines[i + 1].trim()) -> {
                flushPara()
                fun splitRow(r: String) = r.trim().trim('|').split('|').map { it.trim() }
                val headers = splitRow(trimmed)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    rows.add(splitRow(lines[i]))
                    i++
                }
                out.add(BotPageBlock.TableBlock(id = "tbl_${idx++}", headers = headers, rows = rows))
            }
            else -> {
                if (para.isNotEmpty()) para.append('\n')
                para.append(line)
                i++
            }
        }
    }
    flushPara()
    return out
}

fun parseBotPageDocument(json: JSONObject): BotPageDocument? {
    val obj = json.optJSONObject("page") ?: json.optJSONObject("data") ?: json
    val id = obj.pStr("id", "pageId", "page_id", "_id")
    if (id.isEmpty()) return null
    val title = sanitizeBotCopy(obj.pStr("title", "name"))
    val subtitle = sanitizeBotCopy(obj.pStr("subtitle", "summary", "description"))
    val rawBody = sanitizeBotCopy(obj.pStr("body", "markdown", "content"))
    val blocksArr = obj.optJSONArray("blocks")
        ?: obj.optJSONObject("content")?.optJSONArray("blocks")
        ?: obj.optJSONObject("document")?.optJSONArray("blocks")
    val parsedBlocks = parseBotPageBlocks(blocksArr).ifEmpty { parseLegacyBodyToBlocks(rawBody) }
    val share = parseBotPageShareState(obj)
    return BotPageDocument(
        id = id,
        title = title,
        subtitle = subtitle,
        botId = obj.pStr("botId", "bot_id"),
        botName = sanitizeBotCopy(obj.pStr("botName", "bot_name")),
        blocks = parsedBlocks,
        rawBody = rawBody,
        pinned = obj.optBoolean("pinned", false),
        updatedAt = obj.pLong("updatedAt", "updated_at") ?: 0L,
        createdAt = obj.pLong("createdAt", "created_at") ?: 0L,
        share = share,
    )
}

fun parseBotPageList(json: JSONObject): List<BotPageDocument> {
    val arr = json.optJSONArray("pages")
        ?: json.optJSONArray("items")
        ?: json.optJSONObject("data")?.optJSONArray("pages")
        ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { parseBotPageDocument(it)?.let(::add) }
        }
    }.sortedWith(compareByDescending<BotPageDocument> { it.pinned }.thenByDescending { it.updatedAt })
}

fun parseBotArtifactDocument(json: JSONObject): BotArtifactDocument? {
    val obj = json.optJSONObject("artifact") ?: json.optJSONObject("data") ?: json
    val id = obj.pStr("id", "artifactId", "artifact_id", "_id")
    if (id.isEmpty()) return null
    val kind = BotArtifactKind.fromWire(obj.pStr("kind", "type", "mimeType", "format"))
    val html = obj.pStr("html", "sanitizedHtml", "sanitized_html", "bundleHtml", "bundle_html")
    val code = obj.pStr("code", "source", "content", "body")
    val chartSpec = obj.optJSONObject("chart")?.toString()
        ?: obj.optJSONObject("spec")?.toString()
        ?: obj.optJSONObject("chartSpec")?.toString()
        ?: obj.pStr("chartJson", "chart_json", "specJson")
    return BotArtifactDocument(
        id = id,
        title = sanitizeBotCopy(obj.pStr("title", "name")),
        kind = kind,
        botId = obj.pStr("botId", "bot_id"),
        botName = sanitizeBotCopy(obj.pStr("botName", "bot_name")),
        conversationId = obj.pStr("conversationId", "conversation_id"),
        html = html,
        code = code,
        language = obj.pStr("language", "lang"),
        chartJson = chartSpec,
        sandboxUrl = obj.pStr("sandboxUrl", "sandbox_url", "previewUrl", "url"),
        updatedAt = obj.pLong("updatedAt", "updated_at") ?: 0L,
        version = obj.optInt("version", 1).coerceAtLeast(1),
    )
}

fun parseBotArtifactList(json: JSONObject): List<BotArtifactDocument> {
    val arr = json.optJSONArray("artifacts")
        ?: json.optJSONArray("items")
        ?: json.optJSONObject("data")?.optJSONArray("artifacts")
        ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { parseBotArtifactDocument(it)?.let(::add) }
        }
    }.sortedByDescending { it.updatedAt }
}

/** Converts a legacy [BotSavedPage] from `Bots.kt` into a rich [BotPageDocument]. */
fun BotSavedPage.toBotPageDocument(): BotPageDocument = BotPageDocument(
    id = id,
    title = sanitizeBotCopy(title),
    botName = sanitizeBotCopy(botName),
    blocks = parseLegacyBodyToBlocks(body),
    rawBody = sanitizeBotCopy(body),
    pinned = pinned,
    updatedAt = updatedAt,
)

/** Immutably updates a checklist item inside a [BotPageDocument]. */
fun togglePageChecklistItem(
    page: BotPageDocument,
    blockId: String,
    itemId: String,
    checked: Boolean,
): BotPageDocument = page.copy(
    blocks = page.blocks.map { block ->
        if (block is BotPageBlock.ChecklistBlock && block.id == blockId) {
            block.copy(
                items = block.items.map { item ->
                    if (item.id == itemId) item.copy(checked = checked) else item
                },
            )
        } else block
    },
)

// ── Preview / Demo Samples ───────────────────────────────────────────────────

fun sampleBotPages(): List<BotPageDocument> {
    val now = System.currentTimeMillis()
    return listOf(
        BotPageDocument(
            id = "pg_hebron_trip",
            title = bp("خطة رحلة عمّان · نهاية الأسبوع", "Amman Weekend Trip Plan"),
            subtitle = bp("جدول يومين، مواقع على الخريطة، وقائمة تجهيز جاهزة للمشاركة.", "Two-day itinerary, map pins, and a ready-to-share packing checklist."),
            botName = bp("مدير السفر", "Travel Manager"),
            pinned = true,
            updatedAt = now - 600_000L,
            share = BotPageShareState(
                shared = true,
                shareId = "shr_9k4m2x8q1p",
                shareUrl = "https://naje-ai.qelvaai.com/p/shr_9k4m2x8q1p",
                sharedAt = now - 300_000L,
            ),
            blocks = listOf(
                BotPageBlock.Heading("h1", bp("ملخص الرحلة", "Trip overview"), level = 1),
                BotPageBlock.TextBlock("t1", bp("رحلة سريعة لمدة يومين مع التركيز على الأماكن الهادئة والمطاعم المحلية.", "A compact two-day trip focused on calm spots and local food."), tone = "callout"),
                BotPageBlock.TableBlock(
                    id = "tbl1",
                    caption = bp("الجدول الزمني", "Schedule"),
                    headers = listOf(bp("اليوم", "Day"), bp("النشاط", "Activity"), bp("التكلفة التقديرية", "Est. Cost")),
                    rows = listOf(
                        listOf(bp("الجمعة", "Friday"), bp("جولة جبل اللويبدة والغداء", "Jabal Al-Weibdeh walk & lunch"), "35 JD"),
                        listOf(bp("السبت", "Saturday"), bp("وسط البلد والقلعة", "Downtown & Citadel"), "25 JD"),
                    ),
                ),
                BotPageBlock.MapLinkBlock(
                    id = "m1",
                    label = bp("جبل اللويبدة · عمّان", "Jabal Al-Weibdeh · Amman"),
                    address = bp("دوار باريس، عمّان", "Paris Circle, Amman"),
                    lat = 31.9566,
                    lng = 35.9163,
                ),
                BotPageBlock.ChecklistBlock(
                    id = "chk1",
                    title = bp("قائمة التجهيز", "Packing checklist"),
                    items = listOf(
                        BotChecklistItem("c1", bp("جواز السفر والهوية", "Passport & ID"), checked = true),
                        BotChecklistItem("c2", bp("شاحن متنقّل", "Power bank"), checked = false),
                        BotChecklistItem("c3", bp("حجز الفندق المؤكّد", "Confirmed hotel booking"), checked = true),
                    ),
                ),
                BotPageBlock.ArtifactEmbedBlock(
                    id = "art1",
                    artifactId = "art_budget_chart",
                    title = bp("توزيع ميزانية الرحلة", "Trip budget breakdown"),
                    kind = BotArtifactKind.CHART,
                    chartJson = """{"type":"bar","title":"توزيع الميزانية","unit":"JD","labels":["إقامة","طعام","مواصلات","أنشطة"],"values":[90,60,30,25]}""",
                ),
            ),
        ),
        BotPageDocument(
            id = "pg_coffee_brief",
            title = bp("ملخص أسعار البن", "Coffee Suppliers Brief"),
            subtitle = bp("مقارنة بين ٣ مورّدين محليين مع التوصية.", "Comparison across 3 local suppliers with recommendation."),
            botName = bp("رصد", "Scout"),
            pinned = false,
            updatedAt = now - 3_600_000L,
            blocks = listOf(
                BotPageBlock.Heading("h2", bp("المقارنة السريعة", "Quick comparison"), level = 2),
                BotPageBlock.TextBlock("t2", bp("تم فحص عروض الأسعار المحدثة لهذا الأسبوع وتثبيت أفضل خيار للشحن السريع.", "Reviewed this week's updated quotes and highlighted the fastest delivery option.")),
            ),
        ),
    )
}

fun sampleBotArtifacts(): List<BotArtifactDocument> {
    val now = System.currentTimeMillis()
    return listOf(
        BotArtifactDocument(
            id = "art_budget_chart",
            title = bp("توزيع ميزانية الرحلة", "Trip budget breakdown"),
            kind = BotArtifactKind.CHART,
            botName = bp("مدير السفر", "Travel Manager"),
            chartJson = """{"type":"bar","title":"توزيع الميزانية","subtitle":"بالدينار الأردني","unit":"JD","labels":["إقامة","طعام","مواصلات","أنشطة"],"values":[90,60,30,25]}""",
            updatedAt = now - 400_000L,
            version = 2,
        ),
        BotArtifactDocument(
            id = "art_roi_calc",
            title = bp("حاسبة هامش الربح التفاعلية", "Interactive Margin Calculator"),
            kind = BotArtifactKind.HTML,
            botName = bp("محلل الأعمال", "Business Analyst"),
            html = """<div style="padding:12px;border-radius:14px;border:1px solid #e4e4e7">
              <h3 style="margin-top:0">حاسبة هامش الربح</h3>
              <label>سعر البيع: <input id="sell" type="number" value="120" style="width:90px" /></label><br/><br/>
              <label>التكلفة: <input id="cost" type="number" value="75" style="width:90px" /></label>
              <p id="out" style="font-weight:700;margin-top:12px">الربح: 45 (37.5%)</p>
              <script>
                function calc(){
                  var s = parseFloat(document.getElementById('sell').value)||0;
                  var c = parseFloat(document.getElementById('cost').value)||0;
                  var p = s - c;
                  var pct = s > 0 ? ((p/s)*100).toFixed(1) : '0.0';
                  document.getElementById('out').textContent = 'الربح: ' + p.toFixed(1) + ' (' + pct + '%)';
                }
                document.getElementById('sell').addEventListener('input', calc);
                document.getElementById('cost').addEventListener('input', calc);
              </script>
            </div>""",
            updatedAt = now - 1_200_000L,
            version = 1,
        ),
    )
}

// ── Root Viewer Hosts (wired in Viewers.kt) ──────────────────────────────────

@Composable
fun BotPageViewerHost() {
    val pageId = Viewer.botPageId ?: return
    BotPageViewerDialog(
        pageId = pageId,
        initialPage = Viewer.botPageInitial,
        preview = Viewer.botPagePreview,
        onDismiss = { Viewer.closePage() },
        onOpenArtifact = { artifact ->
            Viewer.openArtifact(artifactId = artifact.id, initial = artifact, preview = Viewer.botPagePreview)
        },
    )
}

@Composable
fun BotArtifactViewerHost() {
    val artifactId = Viewer.botArtifactId
    val initial = Viewer.botArtifactInitial
    if (artifactId == null && initial == null) return
    BotArtifactViewerDialog(
        artifactId = artifactId ?: initial?.id.orEmpty(),
        initialArtifact = initial,
        preview = Viewer.botArtifactPreview,
        onDismiss = { Viewer.closeArtifact() },
    )
}

// ── 1. Native Compose Page Viewer + Share/Revoke (P10-01) ────────────────────

@Composable
fun BotPageViewerDialog(
    pageId: String,
    initialPage: BotPageDocument? = null,
    preview: Boolean = false,
    onDismiss: () -> Unit,
    onOpenArtifact: (BotArtifactDocument) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var page by remember(pageId, initialPage) {
        mutableStateOf(
            initialPage ?: if (preview) sampleBotPages().firstOrNull { it.id == pageId } ?: sampleBotPages().first() else null,
        )
    }
    var loading by remember(pageId) { mutableStateOf(!preview && initialPage == null) }
    var shareBusy by remember(pageId) { mutableStateOf(false) }
    var confirmRevoke by remember(pageId) { mutableStateOf(false) }
    var comingSoon by remember(pageId) { mutableStateOf<Pair<String, String>?>(null) }
    var errorBanner by remember(pageId) { mutableStateOf<BotArabicError?>(null) }
    var zoomImageUrl by remember(pageId) { mutableStateOf<String?>(null) }
    // Unkeyed on purpose: survives a pageId change so the previous page's
    // request is cancelled instead of overwriting the new page.
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun loadPage() {
        if (preview) return
        // Single-flight: an older request must not overwrite a newer page.
        loadJob?.cancel()
        loadJob = scope.launch {
            loading = true
            errorBanner = null
            try {
                when (val res = BotApi.getPage(pageId)) {
                    is BotApiResult.Success -> {
                        page = res.data
                        comingSoon = null
                    }
                    is BotApiResult.ComingSoon -> {
                        if (page == null) comingSoon = res.messageAr to res.messageEn
                    }
                    is BotApiResult.Error -> {
                        if (page == null) errorBanner = res.error
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // BotApi is fail-closed, but a bug must show a banner, never crash the viewer.
                if (page == null) errorBanner = BotArabicErrors.resolve(rawMessage = t.message)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(pageId, preview) {
        if (!preview) loadPage()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .najeCanvas()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color.Transparent,
        ) {
            BotPageViewerContent(
                page = page,
                loading = loading,
                shareBusy = shareBusy,
                comingSoon = comingSoon,
                error = errorBanner,
                onClose = onDismiss,
                onRefresh = { loadPage() },
                onCreateShare = {
                    val cur = page ?: return@BotPageViewerContent
                    if (shareBusy) return@BotPageViewerContent
                    if (preview) {
                        val demoId = "shr_${cur.id.takeLast(6)}_demo"
                        page = cur.copy(
                            share = BotPageShareState(
                                shared = true,
                                shareId = demoId,
                                shareUrl = "https://naje-ai.qelvaai.com/p/$demoId",
                                sharedAt = System.currentTimeMillis(),
                            ),
                        )
                        return@BotPageViewerContent
                    }
                    shareBusy = true
                    errorBanner = null
                    scope.launch {
                        try {
                            when (val res = BotApi.sharePage(cur.id)) {
                                is BotApiResult.Success -> {
                                    page = cur.copy(share = res.data)
                                    comingSoon = null
                                    Toast.makeText(ctx, bp("تم إنشاء رابط المشاركة", "Share link created"), Toast.LENGTH_SHORT).show()
                                }
                                is BotApiResult.ComingSoon -> {
                                    comingSoon = res.messageAr to res.messageEn
                                }
                                is BotApiResult.Error -> errorBanner = res.error
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            errorBanner = BotArabicErrors.resolve(rawMessage = t.message)
                        } finally {
                            shareBusy = false
                        }
                    }
                },
                onRequestRevokeShare = { confirmRevoke = true },
                onCopyShareUrl = { url ->
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Naje Page", url))
                    Toast.makeText(ctx, bp("تم نسخ رابط الصفحة", "Page link copied"), Toast.LENGTH_SHORT).show()
                },
                onSystemShareUrl = { title, url ->
                    val intent = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, title)
                        .putExtra(Intent.EXTRA_TEXT, "$title\n$url")
                    runCatching {
                        ctx.startActivity(
                            Intent.createChooser(intent, bp("مشاركة الصفحة", "Share page"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                onToggleChecklist = { blockId, itemId, checked ->
                    val cur = page ?: return@BotPageViewerContent
                    val updated = togglePageChecklistItem(cur, blockId, itemId, checked)
                    page = updated
                    if (!preview) {
                        scope.launch {
                            // Optimistic UI above stays; a failure must not crash the viewer.
                            try {
                                when (val res = BotApi.updatePageChecklistItem(cur.id, blockId, itemId, checked)) {
                                    is BotApiResult.Success -> {
                                        // Server-confirmed document wins (reconciles concurrent
                                        // edits from another device); null keeps the optimistic toggle.
                                        res.data?.let { page = it }
                                    }
                                    is BotApiResult.ComingSoon -> {
                                        // Server has no checklist sync yet: keep the optimistic
                                        // toggle locally, it will reconcile on next refresh.
                                    }
                                    is BotApiResult.Error -> {
                                        errorBanner = res.error
                                        // Revert the optimistic toggle to the last confirmed page.
                                        page = cur
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Throwable) {
                                Unit
                            }
                        }
                    }
                },
                onOpenMap = { block ->
                    val uriStr = resolveSafeMapLinkUri(block)
                    if (uriStr != null) {
                        runCatching {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure {
                            Toast.makeText(ctx, bp("لا يوجد تطبيق خرائط متاح", "No maps app available"), Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onZoomImage = { url -> zoomImageUrl = url },
                onOpenArtifact = onOpenArtifact,
            )
        }
    }

    if (confirmRevoke) {
        val cur = page
        AlertDialog(
            onDismissRequest = { confirmRevoke = false },
            title = { Text(bp("إلغاء رابط المشاركة؟", "Revoke share link?"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    bp(
                        "سيتوقف الرابط الحالي عن العمل فوراً ولن يتمكن أي شخص لديه الرابط من فتح الصفحة.",
                        "The current link will stop working immediately and anyone with it will lose access.",
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRevoke = false
                        if (cur == null) return@TextButton
                        if (preview) {
                            page = cur.copy(share = BotPageShareState(shared = false, revokedAt = System.currentTimeMillis()))
                            return@TextButton
                        }
                        shareBusy = true
                        scope.launch {
                            try {
                                when (val res = BotApi.revokePageShare(cur.id)) {
                                    is BotApiResult.Success -> {
                                        // revokePageShare only succeeds on explicit server confirmation;
                                        // force-clear local share fields so a stale payload can never resurrect the link.
                                        page = cur.copy(share = res.data.copy(shared = false, shareId = null, shareUrl = null))
                                        Toast.makeText(ctx, bp("تم إلغاء رابط المشاركة", "Share link revoked"), Toast.LENGTH_SHORT).show()
                                    }
                                    is BotApiResult.ComingSoon -> {
                                        comingSoon = res.messageAr to res.messageEn
                                    }
                                    is BotApiResult.Error -> errorBanner = res.error
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                errorBanner = BotArabicErrors.resolve(rawMessage = t.message)
                            } finally {
                                shareBusy = false
                            }
                        }
                    },
                ) {
                    Text(bp("إلغاء المشاركة", "Revoke"), color = W.rose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevoke = false }) {
                    Text(bp("تراجع", "Cancel"), color = Ink)
                }
            },
        )
    }

    zoomImageUrl?.let { imgUrl ->
        Dialog(
            onDismissRequest = { zoomImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { zoomImageUrl = null }
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                SubcomposeAsyncImage(
                    model = imgUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                )
                IconButton(
                    onClick = { zoomImageUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = bp("إغلاق", "Close"), tint = Color.White)
                }
            }
        }
    }
}

/** Pure Compose-testable body for the native Page JSON block viewer + Share/Revoke bar. */
@Composable
fun BotPageViewerContent(
    page: BotPageDocument?,
    loading: Boolean,
    shareBusy: Boolean,
    comingSoon: Pair<String, String>?,
    error: BotArabicError?,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
    onCreateShare: () -> Unit,
    onRequestRevokeShare: () -> Unit,
    onCopyShareUrl: (String) -> Unit,
    onSystemShareUrl: (String, String) -> Unit,
    onToggleChecklist: (blockId: String, itemId: String, checked: Boolean) -> Unit,
    onOpenMap: (BotPageBlock.MapLinkBlock) -> Unit,
    onZoomImage: (String) -> Unit,
    onOpenArtifact: (BotArtifactDocument) -> Unit,
) {
    val en = !Lang.rtl
    Column(modifier = Modifier.fillMaxSize()) {
        // ── Top Glass Header Bar ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onClose, modifier = Modifier.floatingCircle().testTag("bot_page_close")) {
                Icon(Icons.Outlined.Close, contentDescription = bp("إغلاق", "Close"), tint = Ink, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f, fill = false).floatingPill().padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(
                    text = page?.displayTitle(en) ?: bp("صفحة ناجي", "Naje Page"),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    page?.botName?.takeIf { it.isNotBlank() }?.let { add(it) }
                    if (page != null) {
                        add(if (page.share.shared) bp("مشاركة مفعّلة", "Shared") else bp("خاصة بك", "Private"))
                    }
                }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(text = meta, color = W.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.floatingCircle()) {
                Icon(Icons.Outlined.Refresh, contentDescription = bp("تحديث", "Refresh"), tint = Ink, modifier = Modifier.size(20.dp))
            }
        }

        if (loading && page == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Ink)
            }
            return
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("bot_page_blocks_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (comingSoon != null) {
                item(key = "coming_soon") {
                    BotComingSoonCard(messageAr = comingSoon.first, messageEn = comingSoon.second)
                }
            }

            if (error != null) {
                item(key = "error_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(W.rose.copy(alpha = if (IsDark) 0.16f else 0.09f))
                            .border(1.dp, W.rose.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(error.message(en), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(error.nextStep(en), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }

            if (page == null) {
                if (comingSoon == null && error == null) {
                    item(key = "empty_page") {
                        Text(
                            text = bp("تعذّر العثور على هذه الصفحة.", "Could not find this page."),
                            color = W.muted,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
                return@LazyColumn
            }

            // ── Share / Revoke Card (P10-01) ──
            item(key = "share_bar") {
                BotPageShareControlCard(
                    page = page,
                    busy = shareBusy,
                    onCreateShare = onCreateShare,
                    onRevokeShare = onRequestRevokeShare,
                    onCopyUrl = onCopyShareUrl,
                    onSystemShare = { url -> onSystemShareUrl(page.displayTitle(en), url) },
                )
            }

            if (page.subtitle.isNotBlank()) {
                item(key = "subtitle") {
                    Text(
                        text = page.subtitle,
                        color = W.muted,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        style = TextStyle(textDirection = TextDirection.Content),
                    )
                }
            }

            if (page.blocks.isEmpty()) {
                item(key = "no_blocks") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .najeGlass(radius = 16.dp, lift = 4.dp)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.Article, contentDescription = null, tint = W.muted, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(bp("الصفحة فارغة حالياً.", "This page has no blocks yet."), color = W.muted, fontSize = 13.sp)
                    }
                }
            } else {
                items(items = page.blocks, key = { it.id }) { block ->
                    BotPageBlockView(
                        block = block,
                        onToggleChecklist = { itemId, checked -> onToggleChecklist(block.id, itemId, checked) },
                        onOpenMap = onOpenMap,
                        onZoomImage = onZoomImage,
                        onOpenArtifact = onOpenArtifact,
                    )
                }
            }
        }
    }
}

@Composable
private fun BotPageShareControlCard(
    page: BotPageDocument,
    busy: Boolean,
    onCreateShare: () -> Unit,
    onRevokeShare: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onSystemShare: (String) -> Unit,
) {
    val activeUrl = page.share.activeShareUrl
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 6.dp)
            .animateContentSize()
            .padding(14.dp)
            .testTag("bot_page_share_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background((if (page.share.shared) W.emerald else W.ink).copy(alpha = if (IsDark) 0.18f else 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (page.share.shared) Icons.Outlined.Public else Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = if (page.share.shared) W.emerald else Ink,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (page.share.shared) bp("مشاركة برابط عام مفعّلة", "Public share link active")
                    else bp("صفحة خاصة", "Private page"),
                    color = Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (page.share.shared) bp("أي شخص لديه الرابط السري يمكنه القراءة فقط. يمكنك إلغاؤه بأي وقت.", "Anyone with the unguessable link can view read-only. Revoke anytime.")
                    else bp("أنشئ رابطاً غير قابل للتخمين لمشاركة هذه الصفحة.", "Create an unguessable read-only link to share this page."),
                    color = W.muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
            if (!page.share.shared) {
                Button(
                    onClick = onCreateShare,
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("bot_page_share_btn"),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = W.inverse)
                    } else {
                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(bp("مشاركة", "Share"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (page.share.shared && activeUrl != null) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activeUrl,
                        color = Ink,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { onCopyUrl(activeUrl) },
                    enabled = !busy,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("bot_page_copy_share_btn"),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = Ink)
                    Spacer(Modifier.width(5.dp))
                    Text(bp("نسخ الرابط", "Copy link"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { onSystemShare(activeUrl) },
                    enabled = !busy,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.IosShare, contentDescription = null, modifier = Modifier.size(15.dp), tint = Ink)
                    Spacer(Modifier.width(5.dp))
                    Text(bp("إرسال", "Send"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onRevokeShare,
                    enabled = !busy,
                    modifier = Modifier.testTag("bot_page_revoke_btn"),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = W.rose)
                    } else {
                        Icon(Icons.Outlined.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp), tint = W.rose)
                        Spacer(Modifier.width(4.dp))
                        Text(bp("إلغاء المشاركة", "Revoke"), color = W.rose, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BotPageBlockView(
    block: BotPageBlock,
    onToggleChecklist: (itemId: String, checked: Boolean) -> Unit,
    onOpenMap: (BotPageBlock.MapLinkBlock) -> Unit,
    onZoomImage: (String) -> Unit,
    onOpenArtifact: (BotArtifactDocument) -> Unit,
) {
    val ctx = LocalContext.current
    when (block) {
        is BotPageBlock.Heading -> {
            val fontSize = when (block.level) {
                1 -> 22.sp
                2 -> 18.sp
                else -> 16.sp
            }
            Text(
                text = block.text,
                color = Ink,
                style = TextStyle(
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.35f,
                    fontWeight = FontWeight.Bold,
                    textDirection = TextDirection.Content,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (block.level == 1) 6.dp else 2.dp),
            )
        }

        is BotPageBlock.TextBlock -> {
            val containerMod = when (block.tone) {
                "callout" -> Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 14.dp, lift = 2.dp, variant = NajeGlassVariant.WELL)
                    .padding(12.dp)
                "quote" -> Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                else -> Modifier.fillMaxWidth()
            }
            SelectionContainer {
                if (block.tone == "quote") {
                    Row(modifier = containerMod.height(IntrinsicSize.Min)) {
                        Box(Modifier.width(3.dp).fillMaxHeight().clip(CircleShape).background(W.muted))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = block.text,
                            color = W.muted,
                            style = TextStyle(fontSize = 14.sp, lineHeight = 23.sp, textDirection = TextDirection.Content),
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Box(modifier = containerMod) {
                        Text(
                            text = block.text,
                            color = if (block.tone == "subtitle") W.muted else Ink,
                            style = TextStyle(fontSize = 15.sp, lineHeight = 25.sp, textDirection = TextDirection.Content),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        is BotPageBlock.TableBlock -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 16.dp, lift = 4.dp)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (block.caption.isNotBlank()) {
                    Text(block.caption, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                val colCount = maxOf(block.headers.size, block.rows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    if (block.headers.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(W.zinc100.copy(alpha = if (IsDark) 0.35f else 0.9f))
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                        ) {
                            for (c in 0 until colCount) {
                                Text(
                                    text = block.headers.getOrElse(c) { "" },
                                    color = Ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(textDirection = TextDirection.Content),
                                    modifier = Modifier.width(120.dp).padding(horizontal = 6.dp),
                                )
                            }
                        }
                    }
                    block.rows.forEachIndexed { rIdx, row ->
                        Row(
                            modifier = Modifier
                                .background(if (rIdx % 2 == 1) W.zinc100.copy(alpha = if (IsDark) 0.14f else 0.4f) else Color.Transparent)
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                        ) {
                            for (c in 0 until colCount) {
                                Text(
                                    text = row.getOrElse(c) { "" },
                                    color = Ink,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    style = TextStyle(textDirection = TextDirection.Content),
                                    modifier = Modifier.width(120.dp).padding(horizontal = 6.dp),
                                )
                            }
                        }
                        if (rIdx < block.rows.lastIndex) {
                            HorizontalDivider(color = W.line, thickness = 0.5.dp)
                        }
                    }
                }
            }
        }

        is BotPageBlock.ImageBlock -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 16.dp, lift = 4.dp)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SubcomposeAsyncImage(
                    model = block.url,
                    contentDescription = block.alt.ifBlank { block.caption }.ifBlank { null },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 280.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(W.zinc100)
                        .clickable { onZoomImage(block.url) },
                    loading = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = W.muted)
                        }
                    },
                    error = {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                            Text(bp("تعذّر تحميل الصورة", "Couldn't load image"), color = W.muted, fontSize = 12.sp)
                        }
                    },
                )
                if (block.caption.isNotBlank()) {
                    Text(block.caption, color = W.muted, fontSize = 12.sp, style = TextStyle(textDirection = TextDirection.Content))
                }
            }
        }

        is BotPageBlock.MapLinkBlock -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 16.dp, lift = 4.dp)
                    .clickable { onOpenMap(block) }
                    .padding(12.dp)
                    .testTag("bot_page_map_${block.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.11f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Place, contentDescription = null, tint = W.emerald, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(block.label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (block.address.isNotBlank()) {
                        Text(block.address, color = W.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (block.lat != null && block.lng != null) {
                        Text(
                            text = "%.4f, %.4f".format(block.lat, block.lng),
                            color = W.muted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(W.ink.copy(alpha = if (IsDark) 0.18f else 0.08f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(bp("خريطة", "Map"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = Ink, modifier = Modifier.size(14.dp))
                }
            }
        }

        is BotPageBlock.ChecklistBlock -> {
            val doneCount = block.items.count { it.checked }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 16.dp, lift = 4.dp)
                    .padding(12.dp)
                    .testTag("bot_page_checklist_${block.id}"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = block.title.ifBlank { bp("قائمة التحقق", "Checklist") },
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$doneCount/${block.items.size}",
                        color = if (doneCount == block.items.size && block.items.isNotEmpty()) W.emerald else W.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                block.items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleChecklist(item.id, !item.checked) }
                            .padding(vertical = 4.dp, horizontal = 4.dp)
                            .testTag("bot_page_check_item_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = item.checked,
                            onCheckedChange = { onToggleChecklist(item.id, it) },
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.text,
                            color = if (item.checked) W.muted else Ink,
                            fontSize = 14.sp,
                            textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                            style = TextStyle(textDirection = TextDirection.Content),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        is BotPageBlock.CodeBlock -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 16.dp, lift = 4.dp)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = block.caption.ifBlank { block.language.uppercase().ifBlank { bp("كود", "Code") } },
                        color = W.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = bp("نسخ", "Copy"),
                        color = Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Code", block.code))
                            Toast.makeText(ctx, bp("تم النسخ", "Copied"), Toast.LENGTH_SHORT).show()
                        },
                    )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .najeGlass(radius = 10.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp),
                    ) {
                        Text(
                            text = block.code,
                            color = Ink,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        }

        is BotPageBlock.DividerBlock -> {
            HorizontalDivider(color = W.line, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
        }

        is BotPageBlock.ArtifactEmbedBlock -> {
            val doc = BotArtifactDocument(
                id = block.artifactId.ifBlank { block.id },
                title = block.title,
                kind = block.kind,
                html = block.html,
                chartJson = block.chartJson,
                sandboxUrl = block.sandboxUrl,
            )
            BotInlineArtifactCard(
                artifact = doc,
                onOpen = { onOpenArtifact(doc) },
            )
        }
    }
}

// ── 2. Locked-Down Sandboxed Artifact WebView Viewer (P10-02) ────────────────

@Composable
fun BotArtifactViewerDialog(
    artifactId: String,
    initialArtifact: BotArtifactDocument? = null,
    preview: Boolean = false,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var artifact by remember(artifactId, initialArtifact) {
        mutableStateOf(
            initialArtifact ?: if (preview) sampleBotArtifacts().firstOrNull { it.id == artifactId } ?: sampleBotArtifacts().first() else null,
        )
    }
    var loading by remember(artifactId) { mutableStateOf(!preview && initialArtifact == null && artifactId.isNotBlank()) }
    var comingSoon by remember(artifactId) { mutableStateOf<Pair<String, String>?>(null) }
    var errorBanner by remember(artifactId) { mutableStateOf<BotArabicError?>(null) }
    var showSource by remember(artifactId) { mutableStateOf(false) }
    var reloadEpoch by remember(artifactId) { mutableIntStateOf(0) }

    // Unkeyed on purpose: survives an artifactId change so the previous
    // artifact's request is cancelled instead of overwriting the new one.
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun loadArtifact() {
        if (preview || artifactId.isBlank()) return
        loadJob?.cancel()
        loadJob = scope.launch {
            loading = true
            errorBanner = null
            try {
                when (val res = BotApi.getArtifact(artifactId)) {
                    is BotApiResult.Success -> {
                        artifact = res.data
                        comingSoon = null
                    }
                    is BotApiResult.ComingSoon -> {
                        if (artifact == null) comingSoon = res.messageAr to res.messageEn
                    }
                    is BotApiResult.Error -> {
                        if (artifact == null) errorBanner = res.error
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // BotApi is fail-closed, but a bug must show a banner, never crash the viewer.
                if (artifact == null) errorBanner = BotArabicErrors.resolve(rawMessage = t.message)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(artifactId, preview) {
        if (!preview && artifact == null && artifactId.isNotBlank()) loadArtifact()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .najeCanvas()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color.Transparent,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ── Top Glass Bar ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.floatingCircle().testTag("bot_artifact_close")) {
                        Icon(Icons.Outlined.Close, contentDescription = bp("إغلاق", "Close"), tint = Ink, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f, fill = false).floatingPill().padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(
                            text = artifact?.displayTitle(!Lang.rtl) ?: bp("معاينة معزولة", "Sandboxed Artifact"),
                            color = Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = W.emerald, modifier = Modifier.size(12.dp))
                            Text(
                                text = bp("بيئة معزولة · بدون شبكة أو ملفات", "Sandboxed · No network or files"),
                                color = W.muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (artifact != null) {
                        TextButton(
                            onClick = { showSource = !showSource },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.floatingPill().testTag("bot_artifact_toggle_source"),
                        ) {
                            Text(
                                text = if (showSource) bp("معاينة", "Preview") else bp("الكود", "Code"),
                                color = Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(onClick = { reloadEpoch++ }, modifier = Modifier.floatingCircle()) {
                            Icon(Icons.Outlined.Refresh, contentDescription = bp("تحديث", "Reload"), tint = Ink, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                when {
                    loading && artifact == null -> {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Ink)
                        }
                    }
                    comingSoon != null && artifact == null -> {
                        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
                            BotComingSoonCard(messageAr = comingSoon!!.first, messageEn = comingSoon!!.second)
                        }
                    }
                    errorBanner != null && artifact == null -> {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(errorBanner!!.message(!Lang.rtl), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                            Text(errorBanner!!.nextStep(!Lang.rtl), color = W.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { loadArtifact() }) { Text(bp("إعادة المحاولة", "Retry")) }
                        }
                    }
                    artifact != null && showSource -> {
                        val src = artifact!!.inspectableSource()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = artifact!!.kind.label(!Lang.rtl),
                                    color = W.muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                OutlinedButton(
                                    onClick = {
                                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Artifact", src))
                                        Toast.makeText(ctx, bp("تم نسخ الكود", "Source copied"), Toast.LENGTH_SHORT).show()
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = Ink)
                                    Spacer(Modifier.width(5.dp))
                                    Text(bp("نسخ الكود", "Copy code"), color = Ink, fontSize = 12.sp)
                                }
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                SelectionContainer {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .najeGlass(radius = 16.dp, lift = 2.dp, variant = NajeGlassVariant.WELL)
                                            .verticalScroll(rememberScrollState())
                                            .horizontalScroll(rememberScrollState())
                                            .padding(14.dp),
                                    ) {
                                        Text(
                                            text = src.ifBlank { bp("لا يوجد كود مصدري متاح.", "No source available.") },
                                            color = Ink,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            lineHeight = 19.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    artifact != null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, W.line, RoundedCornerShape(18.dp)),
                        ) {
                            BotSandboxedArtifactWebView(
                                artifact = artifact!!,
                                epoch = reloadEpoch,
                                onRequestReload = { reloadEpoch++ },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Locked-down WebView for rendering Naje Bot artifacts (`P10-02`).
 * - JS is turned ON **only** when [shouldEnableArtifactWebViewJs] verifies the sandboxed artifact origin.
 * - Zero file access, zero content provider access, zero DOM storage, zero geolocation, zero popups,
 *   zero native JS interfaces, and zero external network requests.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BotSandboxedArtifactWebView(
    artifact: BotArtifactDocument,
    epoch: Int = 0,
    onRequestReload: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val rtl = Lang.rtl
    val sandboxOriginUrl = remember(artifact.id, artifact.sandboxUrl, artifact.html, artifact.chartJson, artifact.code) {
        resolveArtifactSandboxUrl(artifact)
    }
    val jsEnabledForOrigin = remember(sandboxOriginUrl) { shouldEnableArtifactWebViewJs(sandboxOriginUrl) }
    val lockedHtmlBytes = remember(artifact, dark, rtl) {
        buildLockedDownArtifactHtml(artifact, dark = dark, rtl = rtl).toByteArray(Charsets.UTF_8)
    }
    val isSyntheticInMemoryOrigin = remember(sandboxOriginUrl) {
        runCatching { URI(sandboxOriginUrl).host?.equals(BOT_ARTIFACT_SANDBOX_HOST, ignoreCase = true) == true }
            .getOrDefault(true)
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember(sandboxOriginUrl, epoch) { mutableIntStateOf(0) }
    var loadError by remember(sandboxOriginUrl, epoch) { mutableStateOf<String?>(null) }

    Box(modifier = modifier.testTag("bot_artifact_webview_box")) {
        if (loadError != null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(bp("تعذّر عرض المخرج داخل البيئة المعزولة.", "Couldn't render artifact in sandbox."), color = Ink, fontSize = 14.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        loadError = null
                        onRequestReload()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                    shape = CircleShape,
                ) {
                    Text(bp("إعادة المحاولة", "Retry"), fontWeight = FontWeight.Bold)
                }
            }
        } else {
            key(sandboxOriginUrl, epoch, dark, rtl) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            // Strictly locked-down WebView settings (P10-02 + Audit §6.4)
                            settings.javaScriptEnabled = jsEnabledForOrigin
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = false
                            settings.domStorageEnabled = false
                            @Suppress("DEPRECATION")
                            settings.databaseEnabled = false
                            settings.setGeolocationEnabled(false)
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.safeBrowsingEnabled = true
                            settings.cacheMode = WebSettings.LOAD_NO_CACHE
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false

                            runCatching { CookieManager.getInstance().setAcceptThirdPartyCookies(this, false) }

                            // Deny all permission/dialog/file-chooser/geolocation callbacks inside the sandbox.
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onPermissionRequest(request: PermissionRequest?) {
                                    request?.deny()
                                }

                                override fun onGeolocationPermissionsShowPrompt(
                                    origin: String?,
                                    callback: GeolocationPermissions.Callback?,
                                ) {
                                    callback?.invoke(origin, false, false)
                                }

                                override fun onShowFileChooser(
                                    webView: WebView?,
                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                    fileChooserParams: FileChooserParams?,
                                ): Boolean {
                                    filePathCallback?.onReceiveValue(null)
                                    return true
                                }

                                override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                    result?.cancel()
                                    return true
                                }

                                override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                    result?.cancel()
                                    return true
                                }

                                override fun onJsPrompt(
                                    view: WebView?,
                                    url: String?,
                                    message: String?,
                                    defaultValue: String?,
                                    result: JsPromptResult?,
                                ): Boolean {
                                    result?.cancel()
                                    return true
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    // Re-enforce JS gate dynamically on every top-level navigation.
                                    view?.settings?.javaScriptEnabled = shouldEnableArtifactWebViewJs(url)
                                    loadError = null
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    progress = 100
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    // Never navigate out of the locked-down artifact sandbox.
                                    return true
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): WebResourceResponse? {
                                    val reqUrl = request?.url?.toString()
                                    if (isSyntheticInMemoryOrigin && reqUrl == sandboxOriginUrl) {
                                        return WebResourceResponse(
                                            "text/html",
                                            "UTF-8",
                                            200,
                                            "OK",
                                            mapOf(
                                                "Content-Security-Policy" to buildArtifactCspHeader(),
                                                "X-Content-Type-Options" to "nosniff",
                                                "Referrer-Policy" to "no-referrer",
                                                "Cache-Control" to "no-store",
                                            ),
                                            ByteArrayInputStream(lockedHtmlBytes),
                                        )
                                    }
                                    if (isAllowedArtifactSubresourceUrl(reqUrl, sandboxOriginUrl)) {
                                        return null
                                    }
                                    // Fail closed: block all external network & file/content requests.
                                    return WebResourceResponse(
                                        "text/plain",
                                        "UTF-8",
                                        403,
                                        "Blocked",
                                        mapOf("Cache-Control" to "no-store"),
                                        ByteArrayInputStream(ByteArray(0)),
                                    )
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        view?.stopLoading()
                                        view?.visibility = android.view.View.GONE
                                        loadError = error?.description?.toString()?.ifBlank { "sandbox_load_failed" } ?: "sandbox_load_failed"
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    errorResponse: WebResourceResponse?,
                                ) {
                                    if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                                        view?.stopLoading()
                                        view?.visibility = android.view.View.GONE
                                        loadError = "sandbox_load_failed"
                                    }
                                }

                                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                                    if (webViewRef === view) webViewRef = null
                                    (view.parent as? ViewGroup)?.removeView(view)
                                    runCatching { view.destroy() }
                                    Handler(Looper.getMainLooper()).post { onRequestReload() }
                                    return true
                                }
                            }

                            webViewRef = this
                            loadUrl(sandboxOriginUrl)
                        }
                    },
                )
            }
            DisposableEffect(sandboxOriginUrl, epoch, dark, rtl) {
                onDispose {
                    webViewRef?.let { wv ->
                        runCatching { wv.stopLoading() }
                        runCatching { wv.loadUrl("about:blank") }
                        runCatching { wv.clearHistory() }
                        runCatching { wv.destroy() }
                    }
                    webViewRef = null
                }
            }
        }

        if (progress in 1..99 && loadError == null) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.TopCenter),
                color = Ink,
                trackColor = Color.Transparent,
            )
        }
    }
}

// ── 3. Inline Chat Cards & Library Sheet (Item 3: Open from Chat & Library) ─

/** Compact glass card shown inside chat bubbles / bot stream to open a Page directly. */
@Composable
fun BotInlinePageCard(
    title: String,
    subtitle: String = "",
    shared: Boolean = false,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 4.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("bot_inline_page_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(W.ink.copy(alpha = if (IsDark) 0.18f else 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Article, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = sanitizeBotCopy(title).ifBlank { bp("صفحة ناجي", "Naje Page") },
                    color = Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (shared) {
                    Icon(Icons.Outlined.Public, contentDescription = null, tint = W.emerald, modifier = Modifier.size(13.dp))
                }
            }
            Text(
                text = sanitizeBotCopy(subtitle).ifBlank { bp("اضغط لفتح الصفحة التفاعلية", "Tap to open interactive page") },
                color = W.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = bp("فتح", "Open"),
            color = Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(CircleShape)
                .background(W.zinc100)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

/** Compact glass card shown inside chat bubbles / page blocks to open a sandboxed Artifact directly. */
@Composable
fun BotInlineArtifactCard(
    artifact: BotArtifactDocument,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    val icon: ImageVector = when (artifact.kind) {
        BotArtifactKind.CHART -> Icons.Outlined.BarChart
        BotArtifactKind.SVG -> Icons.Outlined.Brush
        BotArtifactKind.CODE -> Icons.Outlined.Code
        BotArtifactKind.MARKDOWN -> Icons.Outlined.Description
        BotArtifactKind.HTML -> Icons.Outlined.Web
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 4.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("bot_inline_artifact_${artifact.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(W.live.copy(alpha = if (IsDark) 0.20f else 0.11f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = W.live, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artifact.displayTitle(!Lang.rtl),
                color = Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${artifact.kind.label(!Lang.rtl)} · ${bp("معاينة معزولة", "Sandboxed preview")}",
                color = W.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = bp("معاينة", "Preview"),
            color = W.live,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(CircleShape)
                .background(W.live.copy(alpha = if (IsDark) 0.18f else 0.10f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

enum class BotPagesLibraryTab { PAGES, ARTIFACTS }

/** Compact glass entry banner inside `BotBetaSheet` and Library (hidden unless P10 flags are active). */
@Composable
fun BotPagesEntryBanner(
    onOpen: (BotPagesLibraryTab) -> Unit,
    preview: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 6.dp)
            .clickable { onOpen(BotPagesLibraryTab.PAGES) }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.ink.copy(alpha = if (IsDark) 0.18f else 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.AutoStories, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bp("صفحات ناجي والـ Artifacts", "Naje Pages & Artifacts"),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bp("صفحات منظّمة مع مشاركة وإلغاء، ومعاينة تفاعلية معزولة", "Structured pages with share/revoke & sandboxed previews"),
                    color = W.muted,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Outlined.ChevronLeft, contentDescription = null, tint = W.muted, modifier = Modifier.size(18.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (BotFeatureFlags.pagesEnabled || preview) {
                BotPagesQuickPill(
                    label = bp("الصفحات", "Pages"),
                    icon = Icons.Outlined.Article,
                    onClick = { onOpen(BotPagesLibraryTab.PAGES) },
                )
            }
            if (BotFeatureFlags.artifactsEnabled || preview) {
                BotPagesQuickPill(
                    label = bp("الـ Artifacts", "Artifacts"),
                    icon = Icons.Outlined.BarChart,
                    onClick = { onOpen(BotPagesLibraryTab.ARTIFACTS) },
                )
            }
        }
    }
}

@Composable
private fun BotPagesQuickPill(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(W.zinc100.copy(alpha = if (IsDark) 0.35f else 0.85f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(13.dp))
        Text(label, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Full library sheet for browsing and opening Naje Bot Pages and Artifacts from Library or Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotPagesLibrarySheet(
    preview: Boolean = false,
    botId: String? = null,
    initialTab: BotPagesLibraryTab = BotPagesLibraryTab.PAGES,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var pages by remember(preview) { mutableStateOf(if (preview) sampleBotPages() else emptyList()) }
    var artifacts by remember(preview) { mutableStateOf(if (preview) sampleBotArtifacts() else emptyList()) }
    var loading by remember(preview) { mutableStateOf(!preview) }
    var comingSoonPages by remember { mutableStateOf<Pair<String, String>?>(null) }
    var comingSoonArtifacts by remember { mutableStateOf<Pair<String, String>?>(null) }
    var errorBanner by remember { mutableStateOf<BotArabicError?>(null) }

    // Single-flight across botId changes: an older refresh must neither
    // overwrite a newer bot's lists nor clear its spinner.
    var loadJob by remember { mutableStateOf<Job?>(null) }
    var reqId by remember { mutableIntStateOf(0) }

    fun refresh() {
        if (preview) return
        loadJob?.cancel()
        val my = ++reqId
        loadJob = scope.launch {
            loading = true
            errorBanner = null
            try {
                when (val pr = BotApi.listPages(botId = botId)) {
                    is BotApiResult.Success -> {
                        if (my != reqId) return@launch
                        pages = pr.data
                        comingSoonPages = null
                    }
                    is BotApiResult.ComingSoon -> {
                        if (my != reqId) return@launch
                        comingSoonPages = pr.messageAr to pr.messageEn
                    }
                    is BotApiResult.Error -> {
                        if (my != reqId) return@launch
                        errorBanner = pr.error
                    }
                }
                when (val ar = BotApi.listArtifacts(botId = botId)) {
                    is BotApiResult.Success -> {
                        if (my != reqId) return@launch
                        artifacts = ar.data
                        comingSoonArtifacts = null
                    }
                    is BotApiResult.ComingSoon -> {
                        if (my != reqId) return@launch
                        comingSoonArtifacts = ar.messageAr to ar.messageEn
                    }
                    is BotApiResult.Error -> {
                        if (my != reqId) return@launch
                        if (errorBanner == null) errorBanner = ar.error
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // BotApi is fail-closed, but a bug must show a banner, never crash the sheet.
                if (my == reqId) errorBanner = BotArabicErrors.resolve(rawMessage = t.message)
            } finally {
                if (my == reqId) loading = false
            }
        }
    }

    LaunchedEffect(preview, botId) {
        if (!preview) refresh()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
    ) {
        BotPagesLibraryContent(
            activeTab = activeTab,
            onSelectTab = { activeTab = it },
            pages = pages,
            artifacts = artifacts,
            loading = loading,
            comingSoon = if (activeTab == BotPagesLibraryTab.PAGES) comingSoonPages else comingSoonArtifacts,
            error = errorBanner,
            onRefresh = { refresh() },
            onOpenPage = { doc ->
                Viewer.openPage(pageId = doc.id, initial = doc, preview = preview)
            },
            onOpenArtifact = { art ->
                Viewer.openArtifact(artifactId = art.id, initial = art, preview = preview)
            },
            onDismissError = { errorBanner = null },
        )
    }
}

/** Pure Compose-testable content for [BotPagesLibrarySheet]. */
@Composable
fun BotPagesLibraryContent(
    activeTab: BotPagesLibraryTab,
    onSelectTab: (BotPagesLibraryTab) -> Unit,
    pages: List<BotPageDocument>,
    artifacts: List<BotArtifactDocument>,
    loading: Boolean,
    comingSoon: Pair<String, String>?,
    error: BotArabicError?,
    onRefresh: () -> Unit,
    onOpenPage: (BotPageDocument) -> Unit,
    onOpenArtifact: (BotArtifactDocument) -> Unit,
    onDismissError: (() -> Unit)? = null,
) {
    val en = !Lang.rtl
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bp("صفحات ناجي والـ Artifacts", "Naje Pages & Artifacts"),
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bp("افتح صفحات المساعد والمخرجات التفاعلية من المكتبة", "Open assistant pages and interactive artifacts from your library"),
                    color = W.muted,
                    fontSize = 12.sp,
                )
            }
            IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.floatingCircle()) {
                Icon(Icons.Outlined.Refresh, contentDescription = bp("تحديث", "Refresh"), tint = Ink)
            }
        }

        // Tab switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 14.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BotPagesLibraryTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val label = when (tab) {
                    BotPagesLibraryTab.PAGES -> bp("الصفحات (${pages.size})", "Pages (${pages.size})")
                    BotPagesLibraryTab.ARTIFACTS -> bp("الـ Artifacts (${artifacts.size})", "Artifacts (${artifacts.size})")
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) W.ink else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp)
                        .testTag("bot_pages_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (selected) W.inverse else Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        if (error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(error.message(en), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(error.nextStep(en), color = W.muted, fontSize = 12.sp)
                }
                val dismissError = onDismissError
                if (dismissError != null) {
                    IconButton(onClick = dismissError, modifier = Modifier.testTag("bot_pages_error_dismiss")) {
                        Icon(Icons.Outlined.Close, contentDescription = bp("إغلاق الخطأ", "Dismiss error"), tint = W.muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        when {
            comingSoon != null -> {
                BotComingSoonCard(messageAr = comingSoon.first, messageEn = comingSoon.second)
            }
            activeTab == BotPagesLibraryTab.PAGES -> {
                if (!loading && pages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .najeGlass(radius = 16.dp, lift = 4.dp)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.Article, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(bp("لا توجد صفحات محفوظة بعد", "No saved pages yet"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = bp("اطلب من المساعد إنشاء تقرير أو خطة رحلة أو لوحة لتظهر هنا.", "Ask your assistant to create a report, trip plan, or board to see it here."),
                            color = W.muted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                } else {
                    pages.forEach { doc ->
                        BotInlinePageCard(
                            title = (if (doc.pinned) "★ " else "") + doc.displayTitle(en),
                            subtitle = listOf(doc.botName, doc.summarySnippet(en)).filter { it.isNotBlank() }.joinToString(" · "),
                            shared = doc.share.shared,
                            onOpen = { onOpenPage(doc) },
                        )
                    }
                }
            }
            else -> {
                if (!loading && artifacts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .najeGlass(radius = 16.dp, lift = 4.dp)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.BarChart, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(bp("لا توجد مخرجات تفاعلية بعد", "No interactive artifacts yet"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = bp("أي رسم بياني أو صفحة HTML ينشئها المساعد ستفتح هنا داخل بيئة معزولة.", "Any chart or HTML artifact created by your assistant will open here in a sandbox."),
                            color = W.muted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                } else {
                    artifacts.forEach { art ->
                        BotInlineArtifactCard(
                            artifact = art,
                            onOpen = { onOpenArtifact(art) },
                        )
                    }
                }
            }
        }
    }
}
