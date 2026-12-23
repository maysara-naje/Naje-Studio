package com.qelva.naje

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URI
import java.text.DateFormat
import java.util.Date

/**
 * Naje Bot Computer controls & in-app port preview viewer (P02-04, P02-05, P02-08, P02-09, P02-12).
 *
 * - State chip: نايم / عم يصحى / جاهز mapped truthfully from the session API.
 * - Hold screen toggle: «أنا بتحكم» / «رجّع السيطرة» wired to `/api/bots/computer/hold`
 *   and synchronized with live desktop takeover/handback when open.
 * - Restore from snapshot + «صلّح كمبيوتري» buttons with Arabic-first confirmation dialogs
 *   (handles `not_enabled` / missing endpoints cleanly with an Arabic «قريباً» state).
 * - In-app hardened WebView viewer for signed port preview links (`/api/computer/preview/:port`).
 */

private fun bc(ar: String, en: String): String = Loc.pick(ar, en)

// ── Models & Pure State Mapping ──────────────────────────────────────────────

enum class BotComputerPowerState(val wire: String) {
    SLEEPING("sleeping"),
    QUEUED("queued"),
    WAKING("waking"),
    READY("ready");

    fun labelAr(): String = when (this) {
        SLEEPING -> "نايم"
        QUEUED -> "بالدور"
        WAKING -> "عم يصحى"
        READY -> "جاهز"
    }

    fun labelEn(): String = when (this) {
        SLEEPING -> "Sleeping"
        QUEUED -> "In queue"
        WAKING -> "Waking up"
        READY -> "Ready"
    }

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr(), labelEn(), en)
}

private val QUEUED_STATES = setOf(
    "queued", "in_queue", "waiting_queue", "waiting_quota", "quota_queued", "quota_wait", "pending_quota",
)

private val SLEEPING_STATES = setOf(
    "sleeping", "asleep", "sleep", "stopped", "idle_stopped",
    "off", "suspended", "hibernated", "terminated", "error", "offline",
)

private val WAKING_STATES = setOf(
    "waking", "waking_up", "starting", "booting", "provisioning",
    "acquiring", "acquiring_machine", "opening_screen", "resuming",
    "restoring", "repairing", "restarting", "initializing",
)

private val READY_STATES = setOf(
    "ready", "running", "working", "active", "live", "online", "awake", "idle",
)

/**
 * Maps session API status fields truthfully into `نايم` (SLEEPING), `بالدور` (QUEUED), `عم يصحى` (WAKING), or `جاهز` (READY).
 * Never reports READY unless an active session is actually running/live (per audit `_report.md`).
 */
fun resolveBotComputerPowerState(
    rawState: String? = null,
    bootPhase: String? = null,
    streamReady: Boolean = false,
    hasSession: Boolean = true,
    isLoading: Boolean = false,
    hasError: Boolean = false,
    isQueued: Boolean = false,
): BotComputerPowerState {
    if (hasError) return BotComputerPowerState.SLEEPING

    val st = rawState?.trim()?.lowercase().orEmpty()
    val bp = bootPhase?.trim()?.lowercase().orEmpty()

    if (isQueued || st in QUEUED_STATES || bp in QUEUED_STATES) return BotComputerPowerState.QUEUED
    if (st in SLEEPING_STATES) return BotComputerPowerState.SLEEPING
    if (st in WAKING_STATES) return BotComputerPowerState.WAKING

    if (!hasSession) {
        return if (isLoading) BotComputerPowerState.WAKING else BotComputerPowerState.SLEEPING
    }

    if (bp == "acquiring_machine" || bp == "opening_screen") {
        return if (streamReady) BotComputerPowerState.READY else BotComputerPowerState.WAKING
    }

    if (st in READY_STATES) {
        return BotComputerPowerState.READY
    }

    if (bp == "live" || streamReady) {
        return BotComputerPowerState.READY
    }

    return if (isLoading) BotComputerPowerState.WAKING else BotComputerPowerState.SLEEPING
}

/** Convenience overload for mapping [DesktopSessionView] from `NajeComputer.kt`. */
fun resolveBotComputerPowerState(
    session: DesktopSessionView?,
    hasError: Boolean = false,
    isStreamLive: Boolean = false,
    isLoading: Boolean = false,
): BotComputerPowerState {
    if (hasError) return BotComputerPowerState.SLEEPING
    if (session == null) {
        // A missing session with no load in flight means "no known live session",
        // which the primary overload maps to SLEEPING — never a perpetual WAKING.
        return if (isLoading) BotComputerPowerState.WAKING else BotComputerPowerState.SLEEPING
    }
    return resolveBotComputerPowerState(
        rawState = session.state,
        bootPhase = session.bootPhase,
        streamReady = session.streamReady || isStreamLive,
        hasSession = session.sessionId.isNotBlank(),
        isLoading = false,
        hasError = false,
        isQueued = session.queueState?.isActiveQueue == true,
    )
}

data class BotComputerHoldResult(
    val held: Boolean,
    val lock: String = if (held) "user" else "agent",
    val messageAr: String? = null,
)

data class BotComputerSnapshot(
    val id: String,
    val label: String,
    val createdAt: Long = 0L,
    val sizeGb: Double? = null,
    val status: String = "ready",
)

data class BotComputerActionResult(
    val ok: Boolean,
    val status: String = "ok",
    val messageAr: String,
    val messageEn: String,
) {
    fun message(en: Boolean = !Lang.rtl): String = Loc.pick(messageAr, messageEn, en)
}

data class BotComputerRepairResult(
    val ok: Boolean,
    val status: String = "ok",
    /**
     * Null when the server did not explicitly confirm the outcome: unknown must
     * never be rendered as a "/home is preserved" guarantee.
     */
    val preservedHome: Boolean? = null,
    val lostItems: List<String> = emptyList(),
    val messageAr: String,
    val messageEn: String,
) {
    fun message(en: Boolean = !Lang.rtl): String = Loc.pick(messageAr, messageEn, en)
}

data class BotPortPreviewLink(
    val port: Int,
    val url: String,
    val title: String = "",
    val expiresAt: Long? = null,
    val expiresInSec: Int? = null,
)

data class BotComputerStatus(
    val sessionId: String? = null,
    val powerState: BotComputerPowerState = BotComputerPowerState.SLEEPING,
    val rawState: String = "stopped",
    val bootPhase: String = "",
    val tier: String? = null,
    val held: Boolean? = null,
    val idleShutdownMinutes: Int? = null,
    val diskUsedGb: Double? = null,
    val diskSizeGb: Double? = null,
    val previewLinks: List<BotPortPreviewLink> = emptyList(),
    val snapshots: List<BotComputerSnapshot> = emptyList(),
    val eligible: Boolean = true,
    val enabled: Boolean = true,
    val queueState: BotComputerQueueState? = null,
    /** Server-reported computer-use flag (`computerUse` / `NAJE_BOT_COMPUTER_USE`), null when absent. */
    val computerUse: Boolean? = null,
    /**
     * Server-reported snapshot/restore & repair support. Null = the server did not
     * say (legacy payload): keep current behaviour and rely on ComingSoon fail-closed.
     * Explicit false disables the destructive buttons with an honest unavailable label.
     */
    val restoreSupported: Boolean? = null,
    val repairSupported: Boolean? = null,
)

// ── Defensive JSON Parsers ───────────────────────────────────────────────────

private fun JSONObject.optCleanString(vararg keys: String): String {
    for (k in keys) {
        val v = optString(k, "").trim()
        if (v.isNotEmpty() && v != "null") return v
    }
    return ""
}

private fun JSONObject.optNullableBool(vararg keys: String): Boolean? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val v = opt(k)
            when (v) {
                is Boolean -> return v
                is Number -> return v.toInt() == 1
                is String -> {
                    val t = v.trim().lowercase()
                    if (t == "true" || t == "1") return true
                    if (t == "false" || t == "0") return false
                }
            }
        }
    }
    return null
}

private fun JSONObject.optPositiveDouble(vararg keys: String): Double? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val d = optDouble(k, Double.NaN)
            if (!d.isNaN() && d >= 0.0) return d
        }
    }
    return null
}

fun parseBotComputerStatus(
    json: JSONObject,
    defaultWaking: Boolean = false,
    apiBase: String = BuildConfig.API_BASE,
): BotComputerStatus {
    val sessionObj = json.optJSONObject("session")
    val src = sessionObj ?: json

    val sessionId = src.optCleanString("sessionId", "session_id", "id")
        .ifBlank { json.optCleanString("sessionId", "session_id") }
        .ifBlank { null }

    val rawState = src.optCleanString("powerState", "power_state", "sleepState", "sleep_state", "state", "status")
        .ifBlank { json.optCleanString("powerState", "power_state", "sleepState", "sleep_state", "state", "status") }
        .ifBlank { if (defaultWaking) "waking" else "stopped" }

    val bootPhase = src.optCleanString("bootPhase", "boot_phase")
        .ifBlank { json.optCleanString("bootPhase", "boot_phase") }

    val streamReady = src.optBoolean("streamReady", false) ||
        src.optBoolean("stream_ready", false) ||
        json.optBoolean("streamReady", false)

    val hasSession = sessionObj != null || sessionId != null
    val queueState = parseBotComputerQueueState(json)

    val powerState = resolveBotComputerPowerState(
        rawState = rawState,
        bootPhase = bootPhase,
        streamReady = streamReady,
        hasSession = hasSession,
        isLoading = defaultWaking,
        hasError = false,
        isQueued = queueState?.isActiveQueue == true,
    )

    val lock = src.optCleanString("lock").ifBlank { json.optCleanString("lock") }.lowercase()
    val explicitHeld = json.optNullableBool("held", "screenHeld", "screen_held")
        ?: sessionObj?.optNullableBool("held", "screenHeld", "screen_held")
    val held = explicitHeld ?: when (lock) {
        "user" -> true
        "agent" -> false
        else -> null
    }

    val tier = src.optCleanString("tier").ifBlank { json.optCleanString("tier") }.ifBlank { null }

    val idleMin = listOf("idleShutdownMinutes", "idle_shutdown_minutes", "idleTimeoutMinutes")
        .firstNotNullOfOrNull { k ->
            val v = src.optInt(k, json.optInt(k, -1))
            if (v > 0) v else null
        }

    val diskObj = json.optJSONObject("disk") ?: sessionObj?.optJSONObject("disk")
    val diskUsedGb = diskObj?.optPositiveDouble("usedGb", "used_gb")
        ?: json.optPositiveDouble("diskUsedGb", "disk_used_gb")
    val diskSizeGb = diskObj?.optPositiveDouble("sizeGb", "size_gb", "totalGb", "total_gb")
        ?: json.optPositiveDouble("diskSizeGb", "disk_size_gb")

    val previewArr = json.optJSONArray("previews")
        ?: json.optJSONArray("previewLinks")
        ?: json.optJSONArray("preview_links")
        ?: json.optJSONArray("ports")
        ?: sessionObj?.optJSONArray("previews")
        ?: sessionObj?.optJSONArray("ports")
    val previews = parseBotPortPreviewList(previewArr, apiBase)

    val snapshots = parseBotComputerSnapshots(json)

    val computerUseObj = json.botComputerUseObject()
        ?: sessionObj?.botComputerUseObject()
        ?: src.botComputerUseObject()
    val computerUse = json.optNullableBool(
        "computerUse", "computer_use", "NAJE_BOT_COMPUTER_USE", "computerBrowser", "computer_browser",
        "computerPersistProfile", "computer_persist_profile",
    ) ?: sessionObj?.optNullableBool(
        "computerUse", "computer_use", "NAJE_BOT_COMPUTER_USE", "computerBrowser", "computer_browser",
    ) ?: computerUseObj?.optNullableBool("enabled", "available", "active", "serverEnabled", "server_enabled")

    val capabilitiesObj = json.optJSONObject("capabilities")
        ?: json.optJSONObject("features")
        ?: sessionObj?.optJSONObject("capabilities")
    val restoreSupported = json.optNullableBool(
        "restoreSupported", "restore_supported", "restoreEnabled", "restore_enabled",
        "canRestore", "can_restore", "snapshotsSupported", "snapshots_supported",
        "snapshotsEnabled", "snapshots_enabled",
    ) ?: capabilitiesObj?.optNullableBool(
        "restore", "snapshots", "computerRestore", "computer_restore",
    )
    val repairSupported = json.optNullableBool(
        "repairSupported", "repair_supported", "repairEnabled", "repair_enabled",
        "canRepair", "can_repair", "computerRepair", "computer_repair",
    ) ?: capabilitiesObj?.optNullableBool("repair", "computerRepair", "computer_repair")

    return BotComputerStatus(
        sessionId = sessionId,
        powerState = powerState,
        rawState = rawState,
        bootPhase = bootPhase,
        tier = tier,
        restoreSupported = restoreSupported,
        repairSupported = repairSupported,
        held = held,
        idleShutdownMinutes = idleMin,
        diskUsedGb = diskUsedGb,
        diskSizeGb = diskSizeGb,
        previewLinks = previews,
        snapshots = snapshots,
        eligible = json.optBoolean("eligible", true),
        enabled = json.optBoolean("enabled", true),
        queueState = queueState,
        computerUse = computerUse,
    )
}

private fun JSONObject.botComputerUseObject(): JSONObject? =
    optJSONObject("computerUse")
        ?: optJSONObject("computer_use")
        ?: optJSONObject("computer")
        ?: optJSONObject("computerConfig")
        ?: optJSONObject("computer_config")

fun parseBotComputerSnapshots(json: JSONObject): List<BotComputerSnapshot> {
    val arr = json.optJSONArray("snapshots")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("data")
        ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optCleanString("id", "snapshotId", "snapshot_id", "name")
            if (id.isBlank()) continue
            val label = sanitizeBotCopy(o.optCleanString("label", "title", "description", "name"))
                .ifBlank { id }
            val createdAt = o.optLong("createdAt", o.optLong("created_at", o.optLong("timestamp", 0L)))
            val sizeGb = o.optPositiveDouble("sizeGb", "size_gb", "diskSizeGb")
            val status = o.optCleanString("status", "state").ifBlank { "ready" }
            add(BotComputerSnapshot(id = id, label = label, createdAt = createdAt, sizeGb = sizeGb, status = status))
        }
    }.sortedByDescending { it.createdAt }
}

/**
 * True only when [selectedId] names a real snapshot from [snapshots]. Never accepts
 * a `"latest"` sentinel or any id the server did not list: confirming a destructive
 * restore requires a concrete, Listed target.
 */
fun canConfirmBotRestore(snapshots: List<BotComputerSnapshot>, selectedId: String?): Boolean =
    !selectedId.isNullOrBlank() && snapshots.any { it.id == selectedId }

fun parseBotComputerActionResult(
    json: JSONObject,
    defaultAr: String,
    defaultEn: String,
): BotComputerActionResult {
    // Fail closed: an absent `ok` (empty body, proxy HTML-as-JSON, unexpected schema)
    // must never be reported as a successful destructive action.
    val ok = json.optBoolean("ok", false)
    val status = json.optCleanString("status").ifBlank { if (ok) "ok" else "failed" }
    val msgAr = sanitizeBotCopy(json.optCleanString("messageAr", "message_ar", "message"))
        .ifBlank { if (ok) defaultAr else bc("تعذّر تنفيذ العملية.", "Couldn't complete the operation.") }
    val msgEn = sanitizeBotCopy(json.optCleanString("messageEn", "message_en"))
        .ifBlank { if (ok) defaultEn else "Couldn't complete the operation." }
    return BotComputerActionResult(ok = ok, status = status, messageAr = msgAr, messageEn = msgEn)
}

fun parseBotComputerRepairResult(json: JSONObject): BotComputerRepairResult {
    // Fail closed: without an explicit `ok == true`, and without an explicit
    // `preservedHome`, never claim /home was kept — surface the uncertainty instead.
    val ok = json.optBoolean("ok", false)
    val status = json.optCleanString("status").ifBlank { if (ok) "repaired" else "failed" }
    val preservedHome = json.optNullableBool("preservedHome", "preserved_home")
    val lostArr = json.optJSONArray("lostItems")
        ?: json.optJSONArray("lost_items")
        ?: json.optJSONArray("lost")
        ?: json.optJSONArray("resetItems")
        ?: JSONArray()
    val lostItems = buildList {
        for (i in 0 until lostArr.length()) {
            val item = sanitizeBotCopy(lostArr.optString(i))
            if (item.isNotBlank()) add(item)
        }
    }
    val msgAr = sanitizeBotCopy(json.optCleanString("messageAr", "message_ar", "message"))
        .ifBlank {
            if (ok) "بدأ إصلاح الكمبيوتر مع الحفاظ على ملفاتك في /home."
            else "لم نتمكن من تأكيد نتيجة الإصلاح. تحقق من حالة الجهاز وحاول مرة ثانية."
        }
    val msgEn = sanitizeBotCopy(json.optCleanString("messageEn", "message_en"))
        .ifBlank {
            if (ok) "Started repairing your computer while keeping your /home files."
            else "Couldn't confirm the repair result. Check the device state and try again."
        }
    return BotComputerRepairResult(
        ok = ok,
        status = status,
        preservedHome = preservedHome,
        lostItems = lostItems,
        messageAr = msgAr,
        messageEn = msgEn,
    )
}

private fun parseBotPortPreviewList(arr: JSONArray?, apiBase: String): List<BotPortPreviewLink> {
    if (arr == null) return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            when (item) {
                is JSONObject -> parseBotPortPreviewLink(item, apiBase = apiBase)?.let { add(it) }
                is Number -> {
                    val p = item.toInt()
                    if (p in 1..65535) {
                        add(BotPortPreviewLink(port = p, url = ""))
                    }
                }
            }
        }
    }
}

fun parseBotPortPreviewLink(
    json: JSONObject,
    fallbackPort: Int = 0,
    apiBase: String = BuildConfig.API_BASE,
): BotPortPreviewLink? {
    val port = json.optInt("port", fallbackPort).takeIf { it in 1..65535 } ?: fallbackPort
    val rawUrl = json.optCleanString("url", "previewUrl", "preview_url", "signedUrl", "signed_url", "href")
    if (rawUrl.isBlank()) return null
    val safeUrl = validatePortPreviewUrl(rawUrl, apiBase) ?: return null
    val title = sanitizeBotCopy(json.optCleanString("title", "label", "name"))
    val expiresAt = json.optLong("expiresAt", json.optLong("expires_at", 0L)).takeIf { it > 0L }
    val expiresIn = json.optInt("expiresInSec", json.optInt("expires_in_sec", 0)).takeIf { it > 0 }
    return BotPortPreviewLink(
        port = port,
        url = safeUrl,
        title = title,
        expiresAt = expiresAt,
        expiresInSec = expiresIn,
    )
}

// ── URL Safety & Hygiene for In-App Port Preview (P02-09 + _report.md) ───────

private fun isPrivateOrLoopbackHost(host: String): Boolean {
    val h = host.trim().lowercase().removePrefix("[").removeSuffix("]")
    if (h.isEmpty()) return true
    if (h == "localhost" || h.endsWith(".localhost") || h == "::1" || h == "0.0.0.0") return true
    val parts = h.split('.')
    if (parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }) {
        val a = parts[0].toInt()
        val b = parts[1].toInt()
        return a == 10 ||
            a == 127 ||
            a == 0 ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168)
    }
    return false
}

/**
 * Validates and normalizes a port preview URL before loading it inside the in-app WebView.
 * - Resolves relative `/api/...` paths against [apiBase].
 * - Rejects `javascript:`, `file:`, `content:`, `data:`, `intent:` and private/metadata IPs.
 * - Allows `https://`, or `http://` only when [apiBase] itself uses `http://` on the same host.
 */
fun validatePortPreviewUrl(rawUrl: String?, apiBase: String = BuildConfig.API_BASE): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.any { it.isISOControl() }) return null

    val baseUri = runCatching { URI(apiBase.trimEnd('/')) }.getOrNull()
    val candidate = if (trimmed.startsWith("/")) {
        val base = apiBase.trimEnd('/')
        if (base.isBlank()) return null
        "$base$trimmed"
    } else {
        trimmed
    }

    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase().orEmpty()
    val host = uri.host?.lowercase().orEmpty()
    if (host.isBlank()) return null

    val matchesBaseHost = baseUri?.host?.equals(host, ignoreCase = true) == true
    val allowedScheme = when (scheme) {
        "https" -> true
        "http" -> matchesBaseHost && baseUri?.scheme.equals("http", ignoreCase = true)
        else -> false
    }
    if (!allowedScheme) return null

    if (isPrivateOrLoopbackHost(host) && !matchesBaseHost) return null
    return uri.toASCIIString()
}

private fun defaultPortForScheme(scheme: String): Int = when (scheme.lowercase()) {
    "https" -> 443
    "http" -> 80
    else -> -1
}

/**
 * True only when [target] shares the exact origin (scheme + host + effective port)
 * of the initial signed preview URL [initial]. Used to confine main-frame navigation
 * inside the in-app viewer: any cross-origin hop is a phishing risk because the
 * chrome keeps showing the original preview host.
 */
fun samePreviewOrigin(target: String, initial: String): Boolean {
    val t = runCatching { URI(target.trim()) }.getOrNull() ?: return false
    val i = runCatching { URI(initial.trim()) }.getOrNull() ?: return false
    val tScheme = t.scheme?.lowercase().orEmpty()
    val iScheme = i.scheme?.lowercase().orEmpty()
    if (tScheme != iScheme || tScheme.isBlank()) return false
    val tHost = t.host?.lowercase().orEmpty()
    val iHost = i.host?.lowercase().orEmpty()
    if (tHost.isBlank() || tHost != iHost) return false
    val tPort = t.port.takeIf { it >= 0 } ?: defaultPortForScheme(tScheme)
    val iPort = i.port.takeIf { it >= 0 } ?: defaultPortForScheme(iScheme)
    return tPort == iPort
}

/** Formats a preview URL for UI chrome without exposing query tokens or secrets. */
fun sanitizePreviewHostForDisplay(url: String): String {
    val uri = runCatching { URI(url) }.getOrNull() ?: return ""
    val host = uri.host.orEmpty()
    val path = uri.path.orEmpty().takeIf { it.isNotBlank() && it != "/" }.orEmpty()
    return "$host$path".take(64)
}

// ── Reusable Glass UI Components ─────────────────────────────────────────────

/**
 * State chip showing `نايم` / `بالدور` / `عم يصحى` / `جاهز` from the session API (P02-05, P11-07).
 */
@Composable
fun BotComputerPowerChip(
    state: BotComputerPowerState,
    modifier: Modifier = Modifier,
    darkOverlay: Boolean = false,
    queuePosition: Int? = null,
    onClick: (() -> Unit)? = null,
) {
    val en = !Lang.rtl
    val dotColor = when (state) {
        BotComputerPowerState.SLEEPING -> Color(0xFF94A3B8)
        BotComputerPowerState.QUEUED -> Color(0xFF6366F1)
        BotComputerPowerState.WAKING -> W.amber
        BotComputerPowerState.READY -> W.emerald
    }

    val pulseAlpha = if (state == BotComputerPowerState.WAKING || state == BotComputerPowerState.QUEUED) {
        val inf = rememberInfiniteTransition(label = "botComputerWakePulse")
        inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "wakeDotAlpha",
        ).value
    } else 1f

    val bg = if (darkOverlay) {
        Color(0xFF1E1E24)
    } else {
        dotColor.copy(alpha = if (IsDark) 0.18f else 0.11f)
    }
    val border = if (darkOverlay) {
        dotColor.copy(alpha = 0.38f)
    } else {
        dotColor.copy(alpha = 0.32f)
    }
    val textColor = if (darkOverlay) Color.White.copy(alpha = 0.94f) else dotColor
    val chipLabel = if (state == BotComputerPowerState.QUEUED && queuePosition != null && queuePosition > 0) {
        Loc.pick("${state.labelAr()} · رقم $queuePosition", "${state.labelEn()} · #$queuePosition")
    } else {
        state.label(en)
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(pulseAlpha)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = chipLabel,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * Toggle pill wired to the held endpoint (`P02-08`): «أنا بتحكم» / «رجّع السيطرة».
 */
@Composable
fun BotHoldControlPill(
    held: Boolean,
    busy: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    darkOverlay: Boolean = false,
) {
    val activeEnabled = enabled && !busy
    val bgColor = when {
        !activeEnabled && darkOverlay -> Color.White.copy(alpha = 0.14f)
        !activeEnabled -> W.zinc100
        held -> W.emerald
        darkOverlay -> Color.White
        else -> W.ink
    }
    val contentColor = when {
        !activeEnabled && darkOverlay -> Color.White.copy(alpha = 0.5f)
        !activeEnabled -> W.muted
        held -> Color.White
        darkOverlay -> Color(0xFF121212)
        else -> W.inverse
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .clickable(enabled = activeEnabled, onClick = onToggle)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(
                color = contentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = when {
                busy -> "…"
                held -> bc("رجّع السيطرة", "Return control")
                else -> bc("أنا بتحكم", "I'm in control")
            },
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

// ── Compact Entry Card (used in BotBetaSheet / Settings) ─────────────────────

@Composable
fun BotComputerSummaryRow(
    preview: Boolean = false,
    onOpenControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var powerState by remember { mutableStateOf(if (preview) BotComputerPowerState.READY else BotComputerPowerState.SLEEPING) }
    var held by remember { mutableStateOf(false) }
    var queueState by remember { mutableStateOf<BotComputerQueueState?>(null) }

    LaunchedEffect(preview) {
        if (preview) return@LaunchedEffect
        when (val res = BotApi.getComputerStatus()) {
            is BotApiResult.Success -> {
                powerState = res.data.powerState
                held = res.data.held == true
                queueState = res.data.queueState?.takeIf { it.isActiveQueue }
                BotComputerUseFeed.observeServerFlag(res.data.computerUse)
            }
            else -> Unit
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 6.dp)
            .clickable(onClick = onOpenControls)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LuMonitor, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = bc("تحكّم كمبيوتر ناجي", "Naje Computer Controls"),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BotComputerPowerChip(state = powerState, queuePosition = queueState?.position)
            }
            Text(
                text = when {
                    queueState?.isActiveQueue == true -> queueState!!.positionHeadline(!Lang.rtl)
                    held -> bc("الشاشة معك الآن · معاينة المنافذ، استعادة وإصلاح", "You hold control · port preview, restore & repair")
                    else -> bc("السيطرة، معاينة المنافذ، الاستعادة، وصلّح كمبيوتري", "Hold screen, port preview, restore & repair")
                },
                color = W.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (!Lang.rtl) Icons.AutoMirrored.Outlined.ArrowForward else Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = null,
            tint = W.muted,
            modifier = Modifier.size(16.dp),
        )
    }
}

// ── Full Computer Controls Sheet (P02-05, P02-08, P02-09, P02-12) ────────────

private val QUICK_PREVIEW_PORTS = listOf(3000, 5173, 8080, 8000)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotComputerControlsSheet(
    sessionId: String? = null,
    initialPowerState: BotComputerPowerState? = null,
    initialHeld: Boolean? = null,
    preview: Boolean = false,
    onHoldChanged: ((Boolean) -> Unit)? = null,
    onOpenPortPreview: ((BotPortPreviewLink) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var localPreview by remember { mutableStateOf<BotPortPreviewLink?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides Lang.layoutDirection) {
            BotComputerControlsContent(
                sessionId = sessionId,
                initialPowerState = initialPowerState,
                initialHeld = initialHeld,
                preview = preview,
                onHoldChanged = onHoldChanged,
                onOpenPortPreview = { link ->
                    if (onOpenPortPreview != null) onOpenPortPreview(link)
                    else localPreview = link
                },
            )
        }
    }

    localPreview?.let { link ->
        BotPortPreviewDialog(preview = link, onDismiss = { localPreview = null })
    }
}

@Composable
fun BotComputerControlsContent(
    sessionId: String? = null,
    initialPowerState: BotComputerPowerState? = null,
    initialHeld: Boolean? = null,
    preview: Boolean = false,
    onHoldChanged: ((Boolean) -> Unit)? = null,
    onOpenPortPreview: (BotPortPreviewLink) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val en = !Lang.rtl

    var status by remember(sessionId) {
        mutableStateOf(
            BotComputerStatus(
                sessionId = sessionId,
                powerState = initialPowerState ?: if (preview) BotComputerPowerState.READY else BotComputerPowerState.SLEEPING,
                held = initialHeld,
            ),
        )
    }
    var snapshots by remember { mutableStateOf<List<BotComputerSnapshot>>(emptyList()) }
    var loading by remember { mutableStateOf(!preview) }
    var busyAction by remember { mutableStateOf<String?>(null) }
    var portInput by remember { mutableStateOf("3000") }

    // Feedback banners
    var comingSoonNotice by remember { mutableStateOf<Pair<String, String>?>(null) }
    var successNotice by remember { mutableStateOf<String?>(null) }
    var repairReport by remember { mutableStateOf<BotComputerRepairResult?>(null) }
    var errorNotice by remember { mutableStateOf<BotArabicError?>(null) }

    // Confirmation dialogs
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showRepairDialog by remember { mutableStateOf(false) }

    fun clearNotices() {
        comingSoonNotice = null
        successNotice = null
        repairReport = null
        errorNotice = null
    }

    // Monotonic refresh generation: only the latest refresh may apply its result,
    // so a stale response can never overwrite a newer wake/hold/restore/repair outcome.
    var refreshGeneration by remember { mutableIntStateOf(0) }

    fun refreshAll() {
        if (preview || busyAction != null) return
        val generation = ++refreshGeneration
        scope.launch {
            loading = true
            when (val res = BotApi.getComputerStatus(sessionId)) {
                is BotApiResult.Success -> {
                    if (generation == refreshGeneration) {
                        status = res.data.copy(
                            held = res.data.held ?: status.held ?: initialHeld,
                        )
                        BotComputerUseFeed.observeServerFlag(res.data.computerUse)
                        if (res.data.snapshots.isNotEmpty()) snapshots = res.data.snapshots
                    }
                }
                is BotApiResult.ComingSoon -> {
                    if (generation == refreshGeneration) comingSoonNotice = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    if (generation == refreshGeneration) errorNotice = res.error
                }
            }
            if (generation == refreshGeneration && snapshots.isEmpty()) {
                when (val snapRes = BotApi.listComputerSnapshots(sessionId)) {
                    is BotApiResult.Success -> {
                        if (generation == refreshGeneration) snapshots = snapRes.data
                    }
                    else -> Unit
                }
            }
            if (generation == refreshGeneration) loading = false
        }
    }

    LaunchedEffect(sessionId, preview) {
        if (!preview) refreshAll()
    }

    // Sync updates pushed from parent NajeComputer.kt
    LaunchedEffect(initialPowerState, initialHeld) {
        status = status.copy(
            powerState = initialPowerState ?: status.powerState,
            held = initialHeld ?: status.held,
        )
    }

    val isHeld = status.held == true

    fun triggerWake() {
        if (preview) {
            comingSoonNotice = "إيقاظ الكمبيوتر متاح بالجلسة الحقيقية، مو بالمعاينة." to "Waking the computer runs in the live session, not preview."
            return
        }
        if (busyAction != null) return
        clearNotices()
        scope.launch {
            busyAction = "wake"
            status = status.copy(powerState = BotComputerPowerState.WAKING)
            when (val res = BotApi.wakeComputer(status.sessionId ?: sessionId)) {
                is BotApiResult.Success -> {
                    status = res.data.copy(held = res.data.held ?: status.held)
                    if (res.data.queueState?.isActiveQueue == true) {
                        successNotice = res.data.queueState.positionHeadline(en)
                    } else {
                        successNotice = bc("عم يصحى كمبيوتر ناجي الآن…", "Waking up Naje Computer…")
                    }
                }
                is BotApiResult.ComingSoon -> {
                    status = status.copy(powerState = BotComputerPowerState.SLEEPING)
                    comingSoonNotice = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    if (res.error.code == "quota_queued") {
                        val hydrated = (BotApi.getComputerQueueStatus(status.sessionId ?: sessionId) as? BotApiResult.Success)
                            ?.data?.takeIf { it.isActiveQueue }
                            ?: BotComputerQueueState(queued = true)
                        status = status.copy(powerState = BotComputerPowerState.QUEUED, queueState = hydrated)
                        successNotice = hydrated.positionHeadline(en)
                    } else {
                        status = status.copy(powerState = BotComputerPowerState.SLEEPING)
                        errorNotice = res.error
                    }
                }
            }
            busyAction = null
        }
    }

    fun triggerHoldToggle() {
        if (busyAction != null) return
        val nextHeld = !isHeld
        if (preview) {
            status = status.copy(held = nextHeld)
            onHoldChanged?.invoke(nextHeld)
            return
        }
        clearNotices()
        scope.launch {
            if (status.held == null && initialHeld == null) {
                // Hold state is unknown (probe failed or never confirmed): block the toggle
                // instead of guessing from a null that would flip to the wrong lock.
                errorNotice = BotArabicError(
                    code = "hold_unknown",
                    messageAr = "تعذّر تأكيد حالة السيطرة على الشاشة.",
                    nextStepAr = "حدّث الحالة أولاً ثم أعد المحاولة.",
                    messageEn = Loc.en("Could not confirm the screen hold state."),
                    nextStepEn = "Refresh the status first, then try again.",
                    retryable = false,
                )
                return@launch
            }
            busyAction = "hold"
            when (val res = BotApi.setComputerHeld(nextHeld, status.sessionId ?: sessionId)) {
                is BotApiResult.Success -> {
                    status = status.copy(held = res.data.held)
                    onHoldChanged?.invoke(res.data.held)
                    successNotice = res.data.messageAr ?: if (res.data.held) {
                        bc("الشاشة معك الآن — المساعد واقف ومستنيك.", "You're in control — the assistant is paused waiting for you.")
                    } else {
                        bc("رجّعت السيطرة لناجي ليكمّل شغله.", "Control returned to Naje to continue.")
                    }
                }
                is BotApiResult.ComingSoon -> {
                    comingSoonNotice = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    errorNotice = res.error
                }
            }
            busyAction = null
        }
    }

    fun triggerRestore(snapshotId: String?) {
        showRestoreDialog = false
        if (preview) {
            comingSoonNotice = "استعادة النسخة متاحة بالجلسة الحقيقية، مو بالمعاينة." to "Snapshot restore runs in the live session, not preview."
            return
        }
        if (busyAction != null) return
        // Defense in depth: never send a blank/"latest" sentinel — the dialog only
        // confirms real listed ids (see canConfirmBotRestore).
        if (snapshotId.isNullOrBlank()) {
            errorNotice = BotArabicError(
                code = "no_snapshot",
                messageAr = "لا توجد نسخة صالحة للاستعادة.",
                nextStepAr = "انتظر ظهور النسخ المتاحة ثم حاول مرة ثانية.",
                messageEn = "No valid snapshot available to restore.",
                nextStepEn = "Wait for available snapshots to appear, then try again.",
                retryable = false,
            )
            return
        }
        clearNotices()
        scope.launch {
            busyAction = "restore"
            when (val res = BotApi.restoreComputerSnapshot(snapshotId, status.sessionId ?: sessionId)) {
                is BotApiResult.Success -> {
                    status = status.copy(powerState = BotComputerPowerState.WAKING)
                    successNotice = res.data.message(en)
                }
                is BotApiResult.ComingSoon -> {
                    comingSoonNotice = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    errorNotice = res.error
                }
            }
            busyAction = null
        }
    }

    fun triggerRepair() {
        showRepairDialog = false
        if (preview) {
            comingSoonNotice = "إصلاح الكمبيوتر متاح بالجلسة الحقيقية، مو بالمعاينة." to "Computer repair runs in the live session, not preview."
            return
        }
        if (busyAction != null) return
        clearNotices()
        scope.launch {
            busyAction = "repair"
            when (val res = BotApi.repairComputer(status.sessionId ?: sessionId)) {
                is BotApiResult.Success -> {
                    status = status.copy(powerState = BotComputerPowerState.WAKING)
                    repairReport = res.data
                }
                is BotApiResult.ComingSoon -> {
                    comingSoonNotice = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    errorNotice = res.error
                }
            }
            busyAction = null
        }
    }

    fun triggerPortPreview(port: Int, existingUrl: String? = null) {
        if (busyAction != null) return
        val validExisting = validatePortPreviewUrl(existingUrl)
        if (validExisting != null) {
            onOpenPortPreview(BotPortPreviewLink(port = port, url = validExisting))
            return
        }
        if (preview) {
            comingSoonNotice = "معاينة المنفذ :$port متاحة بالجلسات المباشرة." to "Port :$port preview is available in live sessions."
            return
        }
        clearNotices()
        scope.launch {
            busyAction = "preview:$port"
            when (val res = BotApi.getPortPreview(port, status.sessionId ?: sessionId)) {
                is BotApiResult.Success -> {
                    onOpenPortPreview(res.data)
                }
                is BotApiResult.ComingSoon -> {
                    comingSoonNotice = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    errorNotice = res.error
                }
            }
            busyAction = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Header with Power State Chip (نايم / عم يصحى / جاهز) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bc("كمبيوتر ناجي", "Naje Computer"),
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                val subtitle = buildString {
                    append(
                        when (status.powerState) {
                            BotComputerPowerState.SLEEPING -> bc("الجهاز نايم لتوفير النقاط", "Machine sleeping to save points")
                            BotComputerPowerState.QUEUED -> status.queueState?.positionHeadline(en)
                                ?: bc("بالدور لتشغيل الكمبيوتر القوي", "In queue for heavy computer")
                            BotComputerPowerState.WAKING -> bc("عم يصحى الجهاز الآن…", "Machine waking up…")
                            BotComputerPowerState.READY -> bc("الجهاز صاحي وجاهز للشغل", "Machine awake and ready")
                        },
                    )
                    status.idleShutdownMinutes?.let { mins ->
                        append(" · ")
                        append(bc("خمول $mins د", "Idle ${mins}m"))
                    }
                }
                Text(subtitle, color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BotComputerPowerChip(
                state = status.powerState,
                queuePosition = status.queueState?.position,
                onClick = if (status.powerState == BotComputerPowerState.SLEEPING) {
                    { triggerWake() }
                } else null,
            )
            IconButton(onClick = { refreshAll() }, enabled = !loading && !preview && busyAction == null, modifier = Modifier.floatingCircle()) {
                Icon(Icons.Outlined.Refresh, contentDescription = bc("تحديث", "Refresh"), tint = Ink)
            }
        }

        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        // Heavy computer queue card («بالدور» with position — P11-07)
        val activeQueue = status.queueState?.takeIf { it.isActiveQueue }
            ?: if (status.powerState == BotComputerPowerState.QUEUED) BotComputerQueueState(queued = true) else null
        if (activeQueue != null) {
            BotComputerQueueCard(
                queue = activeQueue,
                busy = busyAction == "leave_queue",
                onRefresh = { refreshAll() },
                onLeaveQueue = if (!preview) {
                    {
                        if (busyAction == null) {
                            scope.launch {
                                busyAction = "leave_queue"
                                when (val lr = BotApi.leaveComputerQueue(activeQueue.ticketId)) {
                                    is BotApiResult.Success -> {
                                        status = status.copy(powerState = BotComputerPowerState.SLEEPING, queueState = null)
                                        successNotice = bc("تم الخروج من طابور الانتظار.", "Left the waiting queue.")
                                    }
                                    is BotApiResult.ComingSoon -> comingSoonNotice = lr.messageAr to lr.messageEn
                                    is BotApiResult.Error -> errorNotice = lr.error
                                }
                                busyAction = null
                            }
                        }
                    }
                } else null,
            )
        }

        // Wake action card when sleeping
        if (status.powerState == BotComputerPowerState.SLEEPING) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 16.dp, lift = 4.dp)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bc("الكمبيوتر نايم حالياً", "Computer is sleeping"),
                        color = Ink,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = bc("بيصحى تلقائياً مع أي مهمة، أو اضغط لإيقاظه الآن.", "Wakes automatically on any task, or tap to wake now."),
                        color = W.muted,
                        fontSize = 11.5.sp,
                    )
                }
                BotComputerPillButton(
                    label = if (busyAction == "wake") "…" else bc("صحّي الجهاز", "Wake up"),
                    primary = true,
                    enabled = busyAction == null,
                    onClick = { triggerWake() },
                )
            }
        }

        // ── Feedback Banners (Coming Soon / Success / Repair Report / Error) ──
        comingSoonNotice?.let { (ar, enMsg) ->
            BotComingSoonCard(messageAr = ar, messageEn = enMsg)
        }

        successNotice?.let { msg ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.16f else 0.10f))
                    .border(1.dp, W.emerald.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = W.emerald, modifier = Modifier.size(18.dp))
                Text(msg, color = Ink, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
            }
        }

        repairReport?.let { rep ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.16f else 0.10f))
                    .border(1.dp, W.emerald.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = W.emerald, modifier = Modifier.size(18.dp))
                    Text(rep.message(en), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = when (rep.preservedHome) {
                        true -> bc("مجلد /home وملفاتك الشخصية محفوظة بأمان.", "Your /home folder and personal files are preserved.")
                        false -> bc("تمت إعادة تهيئة بيئة النظام.", "System environment was reset.")
                        null -> bc(
                            "لم يؤكد الخادم الحفاظ على /home — تحقق من ملفاتك قبل المتابعة.",
                            "The server did not confirm /home was preserved — check your files before continuing.",
                        )
                    },
                    color = W.muted,
                    fontSize = 12.sp,
                )
                if (rep.lostItems.isNotEmpty()) {
                    Text(
                        text = bc("ما تم تصفيره أثناء الإصلاح:", "Items cleared during repair:"),
                        color = Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    rep.lostItems.take(6).forEach { item ->
                        Text("• $item", color = W.muted, fontSize = 11.5.sp)
                    }
                }
            }
        }

        errorNotice?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(err.message(en), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(err.nextStep(en), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }

        // ── 1. Hold Screen Toggle («أنا بتحكم» / «رجّع السيطرة» — P02-08) ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 18.dp, lift = 6.dp)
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
                        .size(34.dp)
                        .najeGlass(radius = 10.dp, lift = 0.dp, variant = NajeGlassVariant.WELL),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TouchApp,
                        contentDescription = null,
                        tint = if (isHeld) W.emerald else Ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bc("السيطرة على الشاشة", "Screen control"),
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (isHeld) {
                            bc("الشاشة معك الآن — أي أداة متصفح بتستناك.", "You hold the screen — assistant browser tools are paused.")
                        } else {
                            bc("المساعد شغّال — اضغط «أنا بتحكم» لتمسك الشاشة بنفسك.", "Assistant can act — tap 'I'm in control' to take over.")
                        },
                        color = W.muted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                BotHoldControlPill(
                    held = isHeld,
                    busy = busyAction == "hold",
                    enabled = busyAction == null,
                    onToggle = { triggerHoldToggle() },
                )
            }
        }

        // ── 2. Port Preview Links (معاينة المنافذ — P02-09) ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 18.dp, lift = 6.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(LuGlobe, contentDescription = null, tint = Ink, modifier = Modifier.size(17.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bc("معاينة المنافذ", "Port preview"),
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = bc("افتح أي سيرفر شغّال على الجهاز مباشرة داخل التطبيق.", "Open any local server running on your computer inside the app."),
                        color = W.muted,
                        fontSize = 12.sp,
                    )
                }
            }

            // Active links reported by session API (if any)
            if (status.previewLinks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    status.previewLinks.forEach { link ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                                .clickable(enabled = busyAction == null) {
                                    triggerPortPreview(link.port, link.url.ifBlank { null })
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(LuLink, contentDescription = null, tint = W.live, modifier = Modifier.size(14.dp))
                            Text(
                                text = link.title.ifBlank { bc("المنفذ :${link.port}", "Port :${link.port}") },
                                color = Ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (busyAction == "preview:${link.port}") "…" else bc("فتح", "Open"),
                                color = W.live,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Quick port chips (3000, 5173, 8080, 8000)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QUICK_PREVIEW_PORTS.forEach { port ->
                    val isThisBusy = busyAction == "preview:$port"
                    Row(
                        modifier = Modifier
                            .najeGlass(radius = 999.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                            .clickable(enabled = busyAction == null) { triggerPortPreview(port) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (isThisBusy) {
                            CircularProgressIndicator(color = Ink, strokeWidth = 1.5.dp, modifier = Modifier.size(12.dp))
                        }
                        Text(
                            text = ":$port",
                            color = Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            // Custom port input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.INPUT)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    BasicTextField(
                        value = portInput,
                        onValueChange = { raw -> portInput = raw.filter { it.isDigit() }.take(5) },
                        singleLine = true,
                        textStyle = TextStyle(color = Ink, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(Ink),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            portInput.toIntOrNull()?.let { triggerPortPreview(it) }
                        }),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (portInput.isEmpty()) {
                                Text(bc("رقم المنفذ (مثلاً 3000)", "Port number (e.g. 3000)"), color = W.muted, fontSize = 12.5.sp)
                            }
                            inner()
                        },
                    )
                }
                BotComputerPillButton(
                    label = if (busyAction?.startsWith("preview:") == true) "…" else bc("معاينة", "Preview"),
                    primary = true,
                    enabled = busyAction == null && portInput.toIntOrNull() in 1..65535,
                    onClick = { portInput.toIntOrNull()?.let { triggerPortPreview(it) } },
                )
            }
        }

        // ── 3. Restore from Snapshot & «صلّح كمبيوتري» (P02-04, P02-12) ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 18.dp, lift = 6.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Build, contentDescription = null, tint = Ink, modifier = Modifier.size(17.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bc("النسخ الاحتياطية والإصلاح", "Snapshots & repair"),
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    // Never promise "daily/automatic" snapshots from disk usage alone:
                    // snapshot availability comes only from the listed snapshots.
                    val diskNote = if (status.diskUsedGb != null && status.diskSizeGb != null) {
                        bc(
                            "القرص: %.1f / %.0f جيجا".format(status.diskUsedGb, status.diskSizeGb),
                            "Disk: %.1f / %.0f GB".format(status.diskUsedGb, status.diskSizeGb),
                        )
                    } else {
                        bc("استرجع نسخة سابقة أو أعد بناء النظام مع الحفاظ على /home.", "Restore a previous snapshot or rebuild while keeping /home.")
                    }
                    Text(diskNote, color = W.muted, fontSize = 12.sp)
                }
            }

            // Restore/repair tiles stay disabled with an honest label until the server
            // actually reports support (explicit false) or lists a real snapshot.
            // Unknown capability (null) keeps legacy behaviour: ComingSoon fail-closed.
            val restoreUnavailable = status.restoreSupported == false
            val repairUnavailable = status.repairSupported == false
            val canRestore = busyAction == null && !restoreUnavailable && snapshots.isNotEmpty()
            val canRepair = busyAction == null && !repairUnavailable
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotComputerActionTile(
                    icon = LuHistory,
                    title = bc("استعادة من نسخة", "Restore snapshot"),
                    subtitle = when {
                        restoreUnavailable -> bc("غير متاح حالياً", "Currently unavailable")
                        snapshots.isNotEmpty() -> bc("${snapshots.size} نسخة متاحة", "${snapshots.size} available")
                        else -> bc("لا توجد نسخ متاحة", "No snapshots available")
                    },
                    busy = busyAction == "restore",
                    enabled = canRestore,
                    destructive = false,
                    onClick = { showRestoreDialog = true },
                    modifier = Modifier.weight(1f),
                )
                BotComputerActionTile(
                    icon = LuHammer,
                    title = bc("صلّح كمبيوتري", "Repair my computer"),
                    subtitle = if (repairUnavailable) {
                        bc("غير متاح حالياً", "Currently unavailable")
                    } else {
                        bc("يحافظ على /home", "Keeps /home files")
                    },
                    busy = busyAction == "repair",
                    enabled = canRepair,
                    destructive = true,
                    onClick = { showRepairDialog = true },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // ── Confirm Dialogs (Item 3) ──
    if (showRestoreDialog) {
        BotRestoreSnapshotDialog(
            snapshots = snapshots,
            onDismiss = { showRestoreDialog = false },
            onConfirm = { selectedId -> triggerRestore(selectedId) },
        )
    }

    if (showRepairDialog) {
        BotRepairComputerDialog(
            onDismiss = { showRepairDialog = false },
            onConfirm = { triggerRepair() },
        )
    }
}

@Composable
private fun BotComputerPillButton(
    label: String,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        !enabled -> W.zinc100
        primary -> W.ink
        else -> W.zinc100
    }
    val fg = when {
        !enabled -> W.muted
        primary -> W.inverse
        else -> Ink
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun BotComputerActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    busy: Boolean,
    enabled: Boolean,
    destructive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (destructive) W.rose else Ink
    val border = W.line.copy(alpha = .6f)
    val bg = W.zinc100

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled && !busy, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (busy) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            } else {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Text(
                text = title,
                color = Ink,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = subtitle,
            color = W.muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── Confirmation Dialogs (Restore from Snapshot & «صلّح كمبيوتري») ──────────

@Composable
fun BotRestoreSnapshotDialog(
    snapshots: List<BotComputerSnapshot>,
    onDismiss: () -> Unit,
    onConfirm: (snapshotId: String?) -> Unit,
) {
    // No "latest" sentinel: without a listed snapshot there is nothing to confirm.
    var selectedId by remember(snapshots) { mutableStateOf(snapshots.firstOrNull()?.id) }
    val canConfirm = canConfirmBotRestore(snapshots, selectedId)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        icon = { Icon(LuHistory, contentDescription = null, tint = Ink, modifier = Modifier.size(24.dp)) },
        title = {
            Text(
                text = bc("استعادة الكمبيوتر من نسخة؟", "Restore from snapshot?"),
                color = Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = bc(
                        "رح يرجع قرص الكمبيوتر لحالة النسخة المختارة، وأي تعديلات غير محفوظة بعد تاريخ النسخة رح تنلغي.",
                        "Your computer disk will be restored to the selected snapshot. Unsaved changes made after that snapshot will be replaced.",
                    ),
                    color = W.muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                if (snapshots.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        snapshots.take(4).forEach { snap ->
                            val isSelected = selectedId == snap.id
                            val dateStr = if (snap.createdAt > 0L) {
                                runCatching { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(snap.createdAt)) }.getOrDefault("")
                            } else ""
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) W.ink.copy(alpha = 0.12f) else W.zinc100.copy(alpha = 0.5f))
                                    .border(1.dp, if (isSelected) W.ink else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { selectedId = snap.id }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RadioButton(selected = isSelected, onClick = { selectedId = snap.id })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(snap.label, color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (dateStr.isNotBlank()) {
                                        Text(dateStr, color = W.muted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = bc(
                            "لا توجد نسخة صالحة للاستعادة.",
                            "No valid snapshot available to restore.",
                        ),
                        color = W.muted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedId) },
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                shape = CircleShape,
            ) {
                Text(bc("نعم، استعادة", "Yes, restore"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(bc("إلغاء", "Cancel"), color = Ink, fontSize = 13.sp)
            }
        },
    )
}

@Composable
fun BotRepairComputerDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        icon = { Icon(LuHammer, contentDescription = null, tint = W.amber700, modifier = Modifier.size(24.dp)) },
        title = {
            Text(
                text = bc("صلّح كمبيوتري؟", "Repair my computer?"),
                color = Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = bc(
                    "رح نعيد بناء نظام الكمبيوتر من الصورة الأصلية مع الحفاظ على ملفاتك في /home، ورح نعرضلك تقرير بالبرامج أو الإعدادات اللي انحذفت.",
                    "We'll rebuild your computer OS from the clean image while keeping your files in /home, and show a report of any reset packages.",
                ),
                color = W.muted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = W.amber700, contentColor = Color.White),
                shape = CircleShape,
            ) {
                Text(bc("نعم، صلّح كمبيوتري", "Yes, repair"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(bc("إلغاء", "Cancel"), color = Ink, fontSize = 13.sp)
            }
        },
    )
}

// ── In-App Port Preview Viewer (P02-09) ──────────────────────────────────────

/**
 * Hardened full-screen in-app WebView viewer for signed Naje Computer port preview URLs (`/api/computer/preview/:port`).
 * - Blocks file/content/javascript/intent schemes and private IPs.
 * - Never logs or displays signed query tokens.
 * - Recovers cleanly from WebView renderer crashes (`onRenderProcessGone`).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BotPortPreviewDialog(
    preview: BotPortPreviewLink,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val safeUrl = remember(preview.url) { validatePortPreviewUrl(preview.url) }
    // Live address bar: always derived from the actually-loaded URL, never stuck
    // on the initial link, so a navigation can never masquerade as the preview host.
    var shownUrl by remember(safeUrl) { mutableStateOf(safeUrl) }
    val displayHost = remember(shownUrl) { shownUrl?.let { sanitizePreviewHostForDisplay(it) }.orEmpty() }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var pageTitle by remember(preview.title) { mutableStateOf(preview.title) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var blockedExternal by remember { mutableStateOf(false) }
    var showExternalOpenConfirm by remember { mutableStateOf(false) }
    var epoch by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides Lang.layoutDirection) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Bar)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // ── Top Glass Bar ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeReplyGlassBar(radius = 0.dp)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = bc("إغلاق", "Close"), tint = Ink)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = pageTitle.ifBlank { bc("معاينة المنفذ", "Port preview") },
                                color = Ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (preview.port in 1..65535) {
                                Text(
                                    text = ":${preview.port}",
                                    color = W.live,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(W.live.copy(alpha = if (IsDark) 0.18f else 0.10f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (displayHost.isNotBlank()) {
                            Text(
                                text = displayHost,
                                color = W.muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = bc("السابق", "Back"),
                            tint = if (canGoBack) Ink else W.muted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        enabled = canGoForward,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = bc("التالي", "Forward"),
                            tint = if (canGoForward) Ink else W.muted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            loadError = null
                            webViewRef?.reload()
                        },
                        enabled = safeUrl != null,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = bc("تحديث", "Reload"), tint = Ink, modifier = Modifier.size(18.dp))
                    }
                    // No copy button on purpose: the preview URL carries a signed query
                    // token, and the clipboard is readable by other apps/keyboards.
                    // Opening outside the app also leaves only after explicit consent.
                    if (safeUrl != null) {
                        IconButton(
                            onClick = { showExternalOpenConfirm = true },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = bc("فتح بالمتصفح", "Open in browser"), tint = Ink, modifier = Modifier.size(17.dp))
                        }
                    }
                }

                if (progress in 1..99 && loadError == null) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = W.live,
                        trackColor = W.zinc100,
                    )
                }

                if (blockedExternal) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(W.amber.copy(alpha = if (IsDark) 0.16f else 0.10f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = bc(
                                "تم منع الانتقال إلى موقع خارجي حفاظاً على جلسة المعاينة.",
                                "Blocked navigation to an external site to protect the preview session.",
                            ),
                            color = Ink,
                            fontSize = 11.5.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // ── WebView Body ──
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        safeUrl == null -> {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(30.dp))
                                Text(
                                    text = bc("رابط المعاينة غير صالح أو غير آمن.", "Preview link is invalid or unsafe."),
                                    color = Ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )
                                Button(onClick = onDismiss, shape = CircleShape) {
                                    Text(bc("رجوع", "Back"))
                                }
                            }
                        }

                        loadError != null -> {
                            Column(
                                modifier = Modifier
                                    .padding(24.dp)
                                    .najeGlass(radius = 20.dp, lift = 6.dp)
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(LuGlobe, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                                Text(
                                    text = bc("تعذّر فتح معاينة المنفذ", "Couldn't load port preview"),
                                    color = Ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = bc(
                                        "تأكد إنو السيرفر شغّال على المنفذ :${preview.port} على كمبيوتر ناجي وحاول مرة ثانية.",
                                        "Make sure a server is running on port :${preview.port} on Naje Computer and try again.",
                                    ),
                                    color = W.muted,
                                    fontSize = 12.5.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = {
                                        loadError = null
                                        epoch += 1
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                                    shape = CircleShape,
                                ) {
                                    Text(bc("إعادة المحاولة", "Retry"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        else -> {
                            key(safeUrl, epoch) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { c ->
                                        WebView(c).apply {
                                            settings.javaScriptEnabled = true
                                            settings.domStorageEnabled = true
                                            settings.useWideViewPort = true
                                            settings.loadWithOverviewMode = true
                                            settings.builtInZoomControls = true
                                            settings.displayZoomControls = false
                                            settings.allowFileAccess = false
                                            settings.allowContentAccess = false
                                            settings.safeBrowsingEnabled = true
                                            @Suppress("DEPRECATION")
                                            settings.allowUniversalAccessFromFileURLs = false
                                            @Suppress("DEPRECATION")
                                            settings.allowFileAccessFromFileURLs = false
                                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

                                            webChromeClient = object : WebChromeClient() {
                                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                    progress = newProgress
                                                }

                                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                                    val clean = sanitizeBotCopy(title)
                                                    if (clean.isNotBlank()) pageTitle = clean
                                                }
                                            }

                                            webViewClient = object : WebViewClient() {
                                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                    loadError = null
                                                    blockedExternal = false
                                                    if (url != null && validatePortPreviewUrl(url) != null) shownUrl = url
                                                    canGoBack = view?.canGoBack() == true
                                                    canGoForward = view?.canGoForward() == true
                                                }

                                                override fun onPageFinished(view: WebView?, url: String?) {
                                                    progress = 100
                                                    if (url != null && validatePortPreviewUrl(url) != null) shownUrl = url
                                                    canGoBack = view?.canGoBack() == true
                                                    canGoForward = view?.canGoForward() == true
                                                }

                                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                                    val target = request?.url?.toString() ?: return true
                                                    // Main-frame hops must stay on the exact preview origin:
                                                    // anything else (even valid https) is blocked so a compromised
                                                    // page cannot render a phishing site under our preview chrome.
                                                    if (request?.isForMainFrame != false) {
                                                        val origin = safeUrl
                                                        if (origin == null || !samePreviewOrigin(target, origin)) {
                                                            blockedExternal = true
                                                            return true
                                                        }
                                                    }
                                                    // Block unsafe schemes or private network escapes; keep safe http(s) in-app.
                                                    return validatePortPreviewUrl(target) == null
                                                }

                                                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                                    val scheme = request?.url?.scheme?.lowercase() ?: return null
                                                    if (scheme == "https" || scheme == "http") return null
                                                    // data:/blob:/about: allowed only as subresources (images, fonts).
                                                    // A top-level data:/blob:/about: document would render with our
                                                    // chrome and no verifiable origin, so it is blocked.
                                                    if ((scheme == "data" || scheme == "blob" || scheme == "about") &&
                                                        request?.isForMainFrame != true
                                                    ) {
                                                        return null
                                                    }
                                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                                }

                                                override fun onReceivedError(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                    error: WebResourceError?,
                                                ) {
                                                    if (request?.isForMainFrame == true) {
                                                        view?.stopLoading()
                                                        view?.visibility = android.view.View.GONE
                                                        loadError = error?.description?.toString()?.ifBlank { "load_failed" } ?: "load_failed"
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
                                                        loadError = "load_failed"
                                                    }
                                                }

                                                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                                                    // No automatic reload: re-creating the WebView on every
                                                    // renderer death can spin a crash loop / drain battery.
                                                    // Surface the error state (which offers a manual Retry) once.
                                                    if (webViewRef === view) webViewRef = null
                                                    runCatching { (view.parent as? ViewGroup)?.removeView(view) }
                                                    runCatching { view.destroy() }
                                                    if (detail.didCrash()) {
                                                        Handler(Looper.getMainLooper()).post {
                                                            progress = 0
                                                            canGoBack = false
                                                            canGoForward = false
                                                            loadError = "renderer_gone"
                                                        }
                                                    }
                                                    return true
                                                }
                                            }

                                            webViewRef = this
                                            loadUrl(safeUrl)
                                        }
                                    },
                                )
                            }
                            DisposableEffect(safeUrl, epoch) {
                                onDispose {
                                    // Detach before destroy so a dismissed view never keeps a
                                    // destroyed WebView attached to a parent (and never destroys
                                    // a newer instance via the shared mutable ref).
                                    val wv = webViewRef
                                    webViewRef = null
                                    runCatching { wv?.stopLoading() }
                                    runCatching { (wv?.parent as? ViewGroup)?.removeView(wv) }
                                    runCatching { wv?.destroy() }
                                }
                            }
                        }
                    }
                }
            }

            // Explicit consent before the signed URL leaves the app: whoever opens
            // it gains full access to the preview session until the token expires.
            if (showExternalOpenConfirm && safeUrl != null) {
                AlertDialog(
                    onDismissRequest = { showExternalOpenConfirm = false },
                    containerColor = W.groupedBg,
                    icon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = W.amber700, modifier = Modifier.size(24.dp)) },
                    title = {
                        Text(
                            text = bc("فتح الرابط خارج التطبيق؟", "Open link outside the app?"),
                            color = Ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    text = {
                        Text(
                            text = bc(
                                "رابط المعاينة يمنح من يفتحه دخولاً كاملاً لجلسة المنفذ :${preview.port}. شاركه فقط مع من تثق به.",
                                "The preview link gives whoever opens it full access to port :${preview.port}. Only continue with someone you trust.",
                            ),
                            color = W.muted,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showExternalOpenConfirm = false
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = W.amber700, contentColor = Color.White),
                            shape = CircleShape,
                        ) {
                            Text(bc("نعم، فتح", "Yes, open"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showExternalOpenConfirm = false }) {
                            Text(bc("إلغاء", "Cancel"), color = Ink, fontSize = 13.sp)
                        }
                    },
                )
            }
        }
    }
}
