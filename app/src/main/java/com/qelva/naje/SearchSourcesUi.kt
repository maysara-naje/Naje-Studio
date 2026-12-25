package com.qelva.naje

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

/* ============================================================================
 * nov27-10a: Live Search Sources, NAJE-Proxied Favicons, Count Chip & Sheet
 * ============================================================================
 * Supports both:
 *  - Legacy server payloads: { activity: "surface.activity.searching", searchQueries } + final { searchSources: [{ title, url }] }
 *  - Live 10s server payloads: incremental { searchSource: { url, title, domain, faviconUrl } } + enriched final { searchSources }
 * Favicons are ALWAYS loaded from NAJE's own `/api/favicon?domain=...` endpoint (never third-party icon vendors).
 * Never displays model/vendor names in user-visible text. Arabic-first RTL with full English toggle support.
 */

data class SearchSourceEntry(
    val url: String,
    val title: String,
    val domain: String,
    val faviconUrl: String?,
)

private const val MAX_SEARCH_SOURCES = 30
private const val MAX_SEARCH_QUERIES = 3
private const val MAX_URL_LENGTH = 2048
private const val MAX_TITLE_LENGTH = 240
private const val SEARCH_SOURCES_PREFS = "naje_search_sources"
private const val MAX_PERSISTED_ENTRIES = 120

private val BLOCKED_HOSTNAME_SUFFIXES = listOf(
    ".local",
    ".localhost",
    ".internal",
    ".localdomain",
    ".arpa",
    ".lan",
    ".home",
    ".corp",
    ".intranet",
)

private val GROUNDING_REDIRECT_HOSTS = setOf(
    "vertexaisearch.cloud.google.com",
    "grounding-api-redirect.googleusercontent.com",
)

private val IPV4_LITERAL_RE = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")
private val DNS_LABEL_RE = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")
private val FORBIDDEN_HOST_CHARS_RE = Regex("[\\s/\\\\:?#@%<>'\"`()\\[\\]{}|^~]")
private val SEARCH_VENDOR_NAME_RE = Regex(
    "(?:\\b(?:gemini|google|openai|chatgpt|claude|anthropic|veo|vertex\\s*ai|vertexaisearch)\\b|جيميني|جيمناي)",
    RegexOption.IGNORE_CASE,
)

/**
 * Validates and normalizes a public DNS hostname (matching server 10s `normalizePublicDomain`).
 * Strips leading `www.` when 3+ labels exist. Rejects IP literals, loopback/internal suffixes, and vendor redirect hosts.
 */
fun normalizeSearchPublicDomain(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val trimmed = raw.trim().lowercase(Locale.ROOT)
    if (trimmed.isEmpty() || trimmed.length > 253) return null
    if (FORBIDDEN_HOST_CHARS_RE.containsMatchIn(trimmed)) return null

    var host = runCatching {
        val uri = URI("https://$trimmed")
        if (uri.userInfo != null || uri.port != -1) return null
        (uri.toASCIIString().removePrefix("https://").substringBefore('/').substringBefore('?').substringBefore('#'))
            .lowercase(Locale.ROOT)
    }.getOrNull() ?: return null

    while (host.endsWith(".")) host = host.dropLast(1)
    if (host.isEmpty() || host.length > 253) return null
    if (host.contains(':') || host.startsWith('[') || host.endsWith(']')) return null
    if (IPV4_LITERAL_RE.matches(host)) return null
    if (host == "localhost" || host == "0.0.0.0" || host.contains("metadata")) return null
    if (BLOCKED_HOSTNAME_SUFFIXES.any { host.endsWith(it) }) return null

    val labels = host.split('.')
    if (labels.size < 2) return null
    if (labels.any { !DNS_LABEL_RE.matches(it) }) return null
    val tld = labels.last()
    if (tld.length < 2 || tld.all { it.isDigit() }) return null

    return if (host.startsWith("www.") && labels.size >= 3) host.removePrefix("www.") else host
}

private fun isGroundingRedirectHost(hostname: String): Boolean {
    val lower = hostname.trim().lowercase(Locale.ROOT).trimEnd('.')
    return lower in GROUNDING_REDIRECT_HOSTS ||
        lower.endsWith(".cloud.google.com") ||
        lower.endsWith(".googleusercontent.com")
}

private fun extractDomainFromTitleHint(title: String): String? {
    val cleaned = title.trim()
        .replace(Regex("^https?://", RegexOption.IGNORE_CASE), "")
        .split('/', '?', '#', ' ', '\t', '\n')
        .firstOrNull()
        .orEmpty()
    if (cleaned.isEmpty() || !cleaned.contains('.')) return null
    val domain = normalizeSearchPublicDomain(cleaned) ?: return null
    if (isGroundingRedirectHost(domain) || SEARCH_VENDOR_NAME_RE.containsMatchIn(domain)) return null
    return domain
}

/** Builds a NAJE-hosted `/api/favicon?domain=<host>` URL for a validated public domain. */
fun buildNajeFaviconUrl(domain: String?, apiBase: String = BuildConfig.API_BASE): String? {
    val normalized = normalizeSearchPublicDomain(domain) ?: return null
    if (isGroundingRedirectHost(normalized) || SEARCH_VENDOR_NAME_RE.containsMatchIn(normalized)) return null
    val base = apiBase.trimEnd('/')
    if (base.isEmpty()) return null
    val encoded = URLEncoder.encode(normalized, "UTF-8")
    return "$base/api/favicon?domain=$encoded"
}

/**
 * Resolves a favicon URL strictly via NAJE `/api/favicon?...`.
 * Never returns a third-party icon vendor URL; falls back to deriving `{API_BASE}/api/favicon?domain={host}`.
 */
fun resolveNajeFaviconUrl(
    rawFaviconUrl: String?,
    domain: String?,
    apiBase: String = BuildConfig.API_BASE,
): String? {
    val base = apiBase.trimEnd('/')
    val raw = rawFaviconUrl?.trim().orEmpty()
    if (raw.isNotEmpty() && !SEARCH_VENDOR_NAME_RE.containsMatchIn(raw)) {
        if (raw.startsWith("/api/favicon")) {
            return if (base.isNotEmpty()) "$base$raw" else raw
        }
        if (base.isNotEmpty() && raw.startsWith("$base/api/favicon", ignoreCase = true)) {
            return raw
        }
    }
    return buildNajeFaviconUrl(domain, apiBase)
}

/**
 * Normalizes a single search source (from either legacy `{ title, url }` or 10s `{ url, title, domain, faviconUrl }`).
 * Rejects non-http(s) URLs, strips internal redirect hostnames, scrubs vendor names, and derives NAJE faviconUrl.
 */
fun normalizeSearchSourceEntry(
    rawUrl: String?,
    rawTitle: String? = null,
    rawDomain: String? = null,
    rawFaviconUrl: String? = null,
    apiBase: String = BuildConfig.API_BASE,
): SearchSourceEntry? {
    val cleanUrl = rawUrl?.trim().orEmpty()
    if (cleanUrl.isEmpty() || cleanUrl.length > MAX_URL_LENGTH) return null

    val parsed = runCatching { URI(cleanUrl) }.getOrNull() ?: return null
    val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return null
    if (scheme != "http" && scheme != "https") return null
    val urlHost = parsed.host?.lowercase(Locale.ROOT)?.trimEnd('.').orEmpty()
    if (urlHost.isEmpty()) return null

    val isRedirect = isGroundingRedirectHost(urlHost)
    val cleanRawTitle = rawTitle?.trim().orEmpty()

    var domain: String? = rawDomain?.let { normalizeSearchPublicDomain(it) }
        ?.takeUnless { isGroundingRedirectHost(it) || SEARCH_VENDOR_NAME_RE.containsMatchIn(it) }
    if (domain == null) {
        domain = if (!isRedirect) {
            normalizeSearchPublicDomain(urlHost)
        } else if (cleanRawTitle.isNotEmpty()) {
            extractDomainFromTitleHint(cleanRawTitle)
        } else {
            null
        }
    }
    if (domain != null && SEARCH_VENDOR_NAME_RE.containsMatchIn(domain)) {
        domain = null
    }

    val safeTitle = when {
        cleanRawTitle.isEmpty() -> when {
            !domain.isNullOrBlank() -> domain
            !isRedirect && !SEARCH_VENDOR_NAME_RE.containsMatchIn(cleanUrl) -> cleanUrl
            else -> Loc.pick("موقع ويب", "Web site")
        }
        isRedirect && SEARCH_VENDOR_NAME_RE.containsMatchIn(cleanRawTitle) ->
            domain ?: Loc.pick("موقع ويب", "Web site")
        else -> {
            val branded = brand(cleanRawTitle).trim()
            if (SEARCH_VENDOR_NAME_RE.containsMatchIn(branded)) {
                SEARCH_VENDOR_NAME_RE.replace(branded, Loc.pick("ناجي", "Naje")).trim()
            } else {
                branded
            }.ifBlank { domain ?: Loc.pick("موقع ويب", "Web site") }
        }
    }.take(MAX_TITLE_LENGTH)

    val finalDomain = domain.orEmpty()
    val faviconUrl = resolveNajeFaviconUrl(rawFaviconUrl, finalDomain.ifBlank { null }, apiBase)

    return SearchSourceEntry(
        url = cleanUrl,
        title = safeTitle,
        domain = finalDomain,
        faviconUrl = faviconUrl,
    )
}

fun parseSearchSourceJson(obj: JSONObject?, apiBase: String = BuildConfig.API_BASE): SearchSourceEntry? {
    if (obj == null) return null
    val url = obj.optString("url").ifBlank { obj.optString("uri") }
    if (url.isBlank()) return null
    return normalizeSearchSourceEntry(
        rawUrl = url,
        rawTitle = obj.optString("title").takeIf { it.isNotBlank() && it != "null" },
        rawDomain = obj.optString("domain").takeIf { it.isNotBlank() && it != "null" },
        rawFaviconUrl = obj.optString("faviconUrl").takeIf { it.isNotBlank() && it != "null" },
        apiBase = apiBase,
    )
}

fun parseSearchSourcesArray(arr: JSONArray?, apiBase: String = BuildConfig.API_BASE): List<SearchSourceEntry> {
    if (arr == null || arr.length() == 0) return emptyList()
    val out = ArrayList<SearchSourceEntry>(minOf(arr.length(), MAX_SEARCH_SOURCES))
    for (i in 0 until arr.length()) {
        if (out.size >= MAX_SEARCH_SOURCES) break
        val entry = parseSearchSourceJson(arr.optJSONObject(i), apiBase) ?: continue
        out.add(entry)
    }
    return mergeSearchSources(emptyList(), out)
}

/** Deduplicates sources by normalized URL while preserving order and upgrading richer metadata. */
fun mergeSearchSources(
    existing: List<SearchSourceEntry>,
    incoming: List<SearchSourceEntry>,
    cap: Int = MAX_SEARCH_SOURCES,
): List<SearchSourceEntry> {
    if (existing.isEmpty() && incoming.isEmpty()) return emptyList()
    val map = LinkedHashMap<String, SearchSourceEntry>(existing.size + incoming.size)
    fun putEntry(e: SearchSourceEntry) {
        val key = e.url.trim().lowercase(Locale.ROOT)
        val prev = map[key]
        if (prev == null) {
            if (map.size < cap) map[key] = e
        } else {
            val betterDomain = prev.domain.ifBlank { e.domain }
            val betterFavicon = prev.faviconUrl ?: e.faviconUrl
            val betterTitle = if (prev.title.isBlank() || prev.title == prev.url || prev.title == prev.domain) {
                e.title.ifBlank { prev.title }
            } else {
                prev.title
            }
            map[key] = prev.copy(title = betterTitle, domain = betterDomain, faviconUrl = betterFavicon)
        }
    }
    existing.forEach(::putEntry)
    incoming.forEach(::putEntry)
    return map.values.toList()
}

/** Unique site key: normalized domain when known, otherwise normalized URL. */
fun searchSiteKey(entry: SearchSourceEntry): String =
    entry.domain.ifBlank { entry.url }.lowercase(Locale.ROOT)

/** Returns one representative source per unique website domain (preserving first-seen order). */
fun deduplicateSitesByDomain(sources: List<SearchSourceEntry>): List<SearchSourceEntry> {
    if (sources.isEmpty()) return emptyList()
    val seen = LinkedHashSet<String>(sources.size)
    val out = ArrayList<SearchSourceEntry>(sources.size)
    for (src in sources) {
        if (seen.add(searchSiteKey(src))) {
            out.add(src)
        }
    }
    return out
}

/** Real unique-site count (distinct domains, never query count). */
fun uniqueSiteCount(sources: List<SearchSourceEntry>): Int = deduplicateSitesByDomain(sources).size

/** 1–2 uppercase initials derived dynamically from domain (or title), never hardcoded W/GH placeholders. */
fun searchDomainInitials(entry: SearchSourceEntry): String {
    val label = entry.domain
        .substringBefore('.')
        .trim()
        .ifBlank { entry.title.trim() }
    if (label.isEmpty()) return "•"

    val parts = label.split('-', '_', ' ')
        .map { seg -> seg.filter { it.isLetterOrDigit() } }
        .filter { it.isNotEmpty() }
    if (parts.size >= 2) {
        return "${parts[0].first()}${parts[1].first()}".uppercase(Locale.ROOT)
    }
    val alnum = label.filter { it.isLetterOrDigit() }
    if (alnum.isEmpty()) return "•"
    return alnum.take(2).uppercase(Locale.ROOT)
}

/** Safe display subtitle (clean domain or sanitized host/path, never exposing grounding redirect hosts). */
fun searchDisplaySubtitle(entry: SearchSourceEntry): String {
    if (entry.domain.isNotBlank()) return entry.domain
    val parsed = runCatching { URI(entry.url) }.getOrNull() ?: return ""
    val host = parsed.host?.lowercase(Locale.ROOT)?.trimEnd('.').orEmpty()
    if (host.isEmpty() || isGroundingRedirectHost(host) || SEARCH_VENDOR_NAME_RE.containsMatchIn(host)) return ""
    return host.removePrefix("www.")
}

/** Chip label under finished answers: Arabic `N مواقع` (grammatical) / English `N sites`. */
fun formatSitesChipLabel(count: Int, en: Boolean = !Lang.rtl): String {
    val n = count.coerceAtLeast(1)
    if (en) return if (n == 1) "1 site" else "$n sites"
    return when {
        n == 1 -> "موقع واحد"
        n == 2 -> "موقعان"
        n in 3..10 -> "$n مواقع"
        else -> "$n موقع"
    }
}

/** Prepositional count for thinking screen: "يبحث في N مواقع" / "تم البحث في N مواقع". */
fun formatThinkingSearchLabel(count: Int, isDone: Boolean, en: Boolean = !Lang.rtl): String {
    if (count <= 0) {
        return if (isDone) {
            Loc.pick("تم البحث في الويب", "Searched the web", en)
        } else {
            Loc.pick("يبحث في الويب…", "Searching the web…", en)
        }
    }
    if (en) {
        val noun = if (count == 1) "1 site" else "$count sites"
        return if (isDone) "Searched $noun" else "Searching $noun"
    }
    val phrase = when {
        count == 1 -> "موقع واحد"
        count == 2 -> "موقعين"
        count in 3..10 -> "$count مواقع"
        else -> "$count موقع"
    }
    return if (isDone) "تم البحث في $phrase" else "يبحث في $phrase"
}

fun searchSourcesToJsonArray(entries: List<SearchSourceEntry>): JSONArray? {
    if (entries.isEmpty()) return null
    return JSONArray().apply {
        entries.take(MAX_SEARCH_SOURCES).forEach { e ->
            put(
                JSONObject().apply {
                    put("url", e.url)
                    put("title", e.title)
                    if (e.domain.isNotBlank()) put("domain", e.domain)
                    e.faviconUrl?.takeIf { it.isNotBlank() }?.let { put("faviconUrl", it) }
                },
            )
        }
    }
}

/** Opens an http/https source URL safely in the user's browser. */
fun openSearchSourceUrl(ctx: Context, rawUrl: String) {
    val clean = rawUrl.trim()
    val scheme = runCatching { URI(clean).scheme?.lowercase(Locale.ROOT) }.getOrNull()
    if (scheme != "http" && scheme != "https") return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }
}

/* ============================================================================
 * Sidecar Store & On-Device Persistence (No Msg / Api.kt schema changes needed)
 * ============================================================================ */

object SearchSourcesStore {
    private val byMsgId = mutableStateMapOf<Long, List<SearchSourceEntry>>()
    private val byLiveKey = mutableStateMapOf<String, List<SearchSourceEntry>>()
    private val searchingMsgIds = mutableStateMapOf<Long, Boolean>()
    private val searchingLiveKeys = mutableStateMapOf<String, Boolean>()
    private val queriesByMsgId = mutableStateMapOf<Long, List<String>>()
    private val queriesByLiveKey = mutableStateMapOf<String, List<String>>()

    fun forMessage(msgId: Long): List<SearchSourceEntry> = byMsgId[msgId].orEmpty()

    fun forLive(liveKey: String?): List<SearchSourceEntry> =
        if (liveKey.isNullOrBlank()) emptyList() else byLiveKey[liveKey].orEmpty()

    fun isSearching(msgId: Long): Boolean = searchingMsgIds[msgId] == true

    fun isSearchingLive(liveKey: String?): Boolean =
        !liveKey.isNullOrBlank() && searchingLiveKeys[liveKey] == true

    fun queriesFor(msgId: Long): List<String> = queriesByMsgId[msgId].orEmpty()

    fun queriesForLive(liveKey: String?): List<String> =
        if (liveKey.isNullOrBlank()) emptyList() else queriesByLiveKey[liveKey].orEmpty()

    fun hasAny(msgId: Long): Boolean =
        byMsgId[msgId]?.isNotEmpty() == true || searchingMsgIds[msgId] == true

    fun uniqueCountForMessage(msgId: Long): Int = uniqueSiteCount(forMessage(msgId))

    fun setForMessage(msgId: Long, entries: List<SearchSourceEntry>) {
        if (entries.isEmpty()) return
        byMsgId[msgId] = mergeSearchSources(byMsgId[msgId].orEmpty(), entries)
    }

    fun setForLive(liveKey: String, entries: List<SearchSourceEntry>) {
        if (liveKey.isBlank() || entries.isEmpty()) return
        byLiveKey[liveKey] = mergeSearchSources(byLiveKey[liveKey].orEmpty(), entries)
    }

    fun clearLive(liveKey: String?) {
        if (liveKey.isNullOrBlank()) return
        byLiveKey.remove(liveKey)
        searchingLiveKeys.remove(liveKey)
        queriesByLiveKey.remove(liveKey)
    }

    fun clearAllForTest() {
        byMsgId.clear()
        byLiveKey.clear()
        searchingMsgIds.clear()
        searchingLiveKeys.clear()
        queriesByMsgId.clear()
        queriesByLiveKey.clear()
    }

    /**
     * Ingests an SSE chunk or JSON response payload.
     * Supports:
     *  - `{ activity: "surface.activity.searching", searchQueries: [...] }`
     *  - incremental `{ searchSource: { url, title, domain, faviconUrl } }`
     *  - final `{ searchSources: [...] }` (both legacy `{ title, url }` and enriched 10s items)
     *
     * Returns the current real unique-site count for the target message/liveKey (0 if no sites yet).
     */
    fun ingestEvent(
        ev: JSONObject,
        msgId: Long? = null,
        liveKey: String? = null,
        apiBase: String = BuildConfig.API_BASE,
    ): Int {
        val activity = ev.optString("activity")
        if (activity == "surface.activity.searching") {
            msgId?.let { searchingMsgIds[it] = true }
            liveKey?.takeIf { it.isNotBlank() }?.let { searchingLiveKeys[it] = true }
            ev.optJSONArray("searchQueries")?.let { arr ->
                val qs = (0 until arr.length())
                    .mapNotNull { i -> arr.optString(i).trim().takeIf { it.isNotEmpty() && it != "null" } }
                    .map { brand(it).take(160) }
                    .distinct()
                    .take(MAX_SEARCH_QUERIES)
                if (qs.isNotEmpty()) {
                    msgId?.let { queriesByMsgId[it] = qs }
                    liveKey?.takeIf { it.isNotBlank() }?.let { queriesByLiveKey[it] = qs }
                }
            }
        }

        val incoming = mutableListOf<SearchSourceEntry>()
        ev.optJSONObject("searchSource")?.let { single ->
            parseSearchSourceJson(single, apiBase)?.let { incoming.add(it) }
        }
        ev.optJSONArray("searchSources")?.let { arr ->
            incoming.addAll(parseSearchSourcesArray(arr, apiBase))
        }

        if (incoming.isNotEmpty()) {
            var latest: List<SearchSourceEntry> = incoming
            if (msgId != null) {
                searchingMsgIds[msgId] = true
                latest = mergeSearchSources(byMsgId[msgId].orEmpty(), incoming)
                byMsgId[msgId] = latest
            }
            if (!liveKey.isNullOrBlank()) {
                searchingLiveKeys[liveKey] = true
                latest = mergeSearchSources(byLiveKey[liveKey].orEmpty(), incoming)
                byLiveKey[liveKey] = latest
            }
            return uniqueSiteCount(latest)
        }

        return when {
            msgId != null -> uniqueSiteCount(byMsgId[msgId].orEmpty())
            !liveKey.isNullOrBlank() -> uniqueSiteCount(byLiveKey[liveKey].orEmpty())
            else -> 0
        }
    }

    fun toJsonArray(msgId: Long): JSONArray? = searchSourcesToJsonArray(byMsgId[msgId].orEmpty())

    private fun contentKey(chatId: String, msgText: String): String? {
        val norm = msgText.trim().take(240)
        if (chatId.isBlank() || norm.isEmpty()) return null
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$chatId|$norm".toByteArray(Charsets.UTF_8))
        val hex = digest.take(10).joinToString("") { "%02x".format(it) }
        return "c_$hex"
    }

    private fun persistUnderKeys(ctx: Context, keys: List<String>, entries: List<SearchSourceEntry>) {
        if (keys.isEmpty() || entries.isEmpty()) return
        val json = searchSourcesToJsonArray(entries)?.toString() ?: return
        runCatching {
            val prefs = ctx.applicationContext.getSharedPreferences(SEARCH_SOURCES_PREFS, Context.MODE_PRIVATE)
            val order = runCatching { JSONArray(prefs.getString("_keys", "[]") ?: "[]") }.getOrDefault(JSONArray())
            val ordered = LinkedHashSet<String>()
            keys.forEach { ordered.add(it) }
            for (i in 0 until order.length()) {
                order.optString(i).takeIf { it.isNotBlank() }?.let { ordered.add(it) }
            }
            val keep = ordered.take(MAX_PERSISTED_ENTRIES)
            val keepSet = keep.toSet()
            val ed = prefs.edit()
            keys.forEach { ed.putString(it, json) }
            ed.putString("_keys", JSONArray(keep).toString())
            prefs.all.keys.forEach { k ->
                if (k != "_keys" && k !in keepSet) ed.remove(k)
            }
            ed.apply()
        }
    }

    private fun readPersisted(ctx: Context, keys: List<String>): List<SearchSourceEntry> {
        if (keys.isEmpty()) return emptyList()
        return runCatching<List<SearchSourceEntry>> {
            val prefs = ctx.applicationContext.getSharedPreferences(SEARCH_SOURCES_PREFS, Context.MODE_PRIVATE)
            for (k in keys) {
                val raw = prefs.getString(k, null) ?: continue
                val parsed = parseSearchSourcesArray(JSONArray(raw))
                if (parsed.isNotEmpty()) return@runCatching parsed
            }
            emptyList()
        }.getOrDefault(emptyList())
    }

    /** Persists a message's search sources on-device so leaving and reopening a chat restores them. */
    fun persistMessage(
        ctx: Context,
        chatId: String?,
        msgId: Long,
        remoteId: String?,
        msgText: String,
    ) {
        val entries = byMsgId[msgId].orEmpty()
        if (entries.isEmpty()) return
        val keys = buildList {
            remoteId?.takeIf { it.isNotBlank() }?.let { add("r_$it") }
            if (!chatId.isNullOrBlank()) contentKey(chatId, msgText)?.let { add(it) }
        }
        persistUnderKeys(ctx, keys, entries)
    }

    fun persistChat(ctx: Context, chatId: String?, msgs: List<Msg>) {
        if (chatId.isNullOrBlank()) return
        msgs.forEach { m ->
            if (m.role == "assistant" && byMsgId[m.id]?.isNotEmpty() == true) {
                persistMessage(ctx, chatId, m.id, m.remoteId, m.text)
            }
        }
    }

    /**
     * Restores search sources for a loaded message from:
     * 1) `rawJson.optJSONArray("searchSources")` (Firestore / ChatCache payload), then
     * 2) on-device SharedPreferences sidecar (by `remoteId` or `(chatId, contentHash)`).
     * Mirrors Firestore payloads into the on-device sidecar so offline reopen also works.
     * Returns the unique site count (0 if none).
     */
    fun restoreFromMessageJson(
        ctx: Context,
        chatId: String?,
        msgId: Long,
        remoteId: String?,
        msgText: String,
        rawJson: JSONObject? = null,
    ): Int {
        val fromJson = rawJson?.optJSONArray("searchSources")?.let { parseSearchSourcesArray(it) }.orEmpty()
        val keys = buildList {
            remoteId?.takeIf { it.isNotBlank() }?.let { add("r_$it") }
            if (!chatId.isNullOrBlank()) contentKey(chatId, msgText)?.let { add(it) }
        }
        val entries = if (fromJson.isNotEmpty()) {
            persistUnderKeys(ctx, keys, fromJson)
            fromJson
        } else {
            readPersisted(ctx, keys)
        }
        if (entries.isNotEmpty()) {
            byMsgId[msgId] = mergeSearchSources(byMsgId[msgId].orEmpty(), entries)
            return uniqueSiteCount(byMsgId[msgId].orEmpty())
        }
        return uniqueSiteCount(byMsgId[msgId].orEmpty())
    }

    fun restoreChat(ctx: Context, chatId: String?, msgs: List<Msg>) {
        if (chatId.isNullOrBlank()) return
        msgs.forEach { m ->
            if (m.role == "assistant") {
                restoreFromMessageJson(ctx, chatId, m.id, m.remoteId, m.text, null)
            }
        }
    }
}

/* ============================================================================
 * UI Components: Favicon Badge, Overlapping Stack, Live List, Chip & Sheet
 * ============================================================================ */

private val FAVICON_FALLBACK_LIGHT = listOf(
    Color(0xFFE4E4E7),
    Color(0xFFE2E8F0),
    Color(0xFFE7E5E4),
    Color(0xFFE0E7FF),
    Color(0xFFDCFCE7),
    Color(0xFFFEF3C7),
)

private val FAVICON_FALLBACK_DARK = listOf(
    Color(0xFF27272A),
    Color(0xFF1E293B),
    Color(0xFF292524),
    Color(0xFF1E1B4B),
    Color(0xFF14532D),
    Color(0xFF422006),
)

@Composable
private fun DomainInitialsFallback(
    entry: SearchSourceEntry,
    size: Dp,
    shape: Shape,
) {
    val dark = IsDark
    val initials = remember(entry.domain, entry.title) { searchDomainInitials(entry) }
    val palette = if (dark) FAVICON_FALLBACK_DARK else FAVICON_FALLBACK_LIGHT
    val bg = palette[(searchSiteKey(entry).hashCode() and 0x7FFFFFFF) % palette.size]
    val fg = if (dark) Color(0xFFF4F4F5) else Color(0xFF27272A)
    val fontSize = when {
        size >= 30.dp -> 11.sp
        size >= 22.dp -> 9.sp
        else -> 8.sp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = fg,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            lineHeight = fontSize,
        )
    }
}

/**
 * Displays the site's real favicon loaded strictly via NAJE's proxied `/api/favicon?domain=...`
 * endpoint (the server returns a PNG, converting ICO/SVG). A neutral globe shows while it
 * loads; the 1–2 domain initials appear only when loading actually fails (or no domain is known).
 */
@Composable
fun SearchFaviconBadge(
    entry: SearchSourceEntry,
    size: Dp = 20.dp,
    shape: Shape = CircleShape,
    borderColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val chipBg = if (dark) Color(0xFF18181B) else Color.White
    val resolvedUrl = entry.faviconUrl?.takeIf { it.isNotBlank() }
        ?: remember(entry.domain) { buildNajeFaviconUrl(entry.domain.ifBlank { null }) }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(chipBg)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (resolvedUrl.isNullOrBlank()) {
            DomainInitialsFallback(entry = entry, size = size, shape = shape)
        } else {
            val req = remember(resolvedUrl) {
                ImageRequest.Builder(ctx)
                    .data(resolvedUrl)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = req,
                contentDescription = entry.domain.ifBlank { entry.title },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (size >= 28.dp) 4.dp else 2.dp)
                    .clip(shape),
                loading = {
                    Box(
                        modifier = Modifier.fillMaxSize().clip(shape)
                            .background(if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = LuGlobe,
                            contentDescription = null,
                            tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                            modifier = Modifier.size(size * 0.62f),
                        )
                    }
                },
                error = { DomainInitialsFallback(entry = entry, size = size, shape = shape) },
            )
        }
    }
}

/**
 * Overlapping circular real favicon chips (replaces hardcoded W/GH pills).
 * Uses layout-direction-aware offset so overlap mirrors cleanly in Arabic RTL and English LTR.
 */
@Composable
fun SearchFaviconStack(
    sources: List<SearchSourceEntry>,
    maxCount: Int = 4,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val borderCol = if (dark) Color(0xFF09090B) else Color.White
    val unique = remember(sources, maxCount) { deduplicateSitesByDomain(sources).take(maxCount) }

    if (unique.isEmpty()) {
        Box(
            modifier = modifier
                .size(iconSize)
                .clip(CircleShape)
                .background(if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7))
                .border(1.dp, borderCol, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LuGlobe,
                contentDescription = null,
                tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                modifier = Modifier.size(iconSize * 0.6f),
            )
        }
        return
    }

    val step = iconSize * 0.68f
    val totalWidth = iconSize + step * (unique.size - 1)
    Box(
        modifier = modifier
            .width(totalWidth)
            .height(iconSize),
    ) {
        unique.forEachIndexed { idx, entry ->
            SearchFaviconBadge(
                entry = entry,
                size = iconSize,
                shape = CircleShape,
                borderColor = borderCol,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = step * idx),
            )
        }
    }
}

/**
 * Live streaming list of searched sites (favicon + domain + optional short title, RTL-aware).
 * Used in the open thinking ticker, `ThoughtTimeline`, and `SourceLib` while search is active.
 */
@Composable
fun LiveSearchSitesStream(
    sources: List<SearchSourceEntry>,
    queries: List<String> = emptyList(),
    isStreaming: Boolean = true,
    maxInlineRows: Int = 5,
    onOpenAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val en = !Lang.rtl
    val still = LocalStill.current || reducedMotion()
    val cardBg = if (dark) Color(0xFF141417) else Color(0xFFFAFAFA)
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val domainCol = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
    val titleCol = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)

    if (sources.isEmpty() && queries.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (queries.isNotEmpty() && isStreaming) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                queries.forEach { q ->
                    Text(
                        text = q,
                        color = titleCol,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }

        val visible = if (maxInlineRows > 0 && sources.size > maxInlineRows) {
            sources.takeLast(maxInlineRows)
        } else {
            sources
        }

        visible.forEach { src ->
            val host = remember(src) { searchDisplaySubtitle(src) }
            val showTitle = src.title.isNotBlank() && !src.title.equals(host, ignoreCase = true)
            AnimatedVisibility(
                visible = true,
                enter = if (still) fadeIn(tween(0)) else fadeIn(tween(180)) + expandVertically(tween(180)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (onOpenAll != null && isStreaming) onOpenAll() else openSearchSourceUrl(ctx, src.url)
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchFaviconBadge(
                        entry = src,
                        size = 18.dp,
                        shape = CircleShape,
                        borderColor = cardBorder,
                    )
                    if (host.isNotBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = host,
                                color = domainCol,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(textDirection = TextDirection.Ltr),
                            )
                        }
                    }
                    if (showTitle) {
                        Text(
                            text = src.title,
                            color = titleCol,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(textDirection = TextDirection.Content),
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (!isStreaming) {
                        Icon(
                            imageVector = LuExternalLink,
                            contentDescription = Loc.pick("فتح في المتصفح", "Open in browser"),
                            tint = titleCol,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }

        val hiddenCount = sources.size - visible.size
        if (hiddenCount > 0 && onOpenAll != null) {
            Text(
                text = Loc.pick("+$hiddenCount مواقع أخرى", "+$hiddenCount more sites"),
                color = titleCol,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenAll)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * Timeline rail section inside `NajeReasoningIndicator`'s bottom sheet showing live/final searched sites.
 */
@Composable
fun ThinkingSearchTimelineSection(
    sources: List<SearchSourceEntry>,
    queries: List<String>,
    isStreaming: Boolean,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val en = !Lang.rtl
    val railLine = if (dark) Color(0xFF27272A) else Color(0xFFE5E3DD)
    val headingCol = if (dark) Color(0xFFFAF9F5) else Color(0xFF141413)
    val subCol = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val rowBg = if (dark) Color(0xFF212121) else Color(0xFFF4F3EF)
    val rowBorder = if (dark) Color(0xFF3A3A3A) else Color(0xFFE6E4DE)

    val uniqueCount = remember(sources) { uniqueSiteCount(sources) }
    val headerText = remember(uniqueCount, isStreaming, en) {
        formatThinkingSearchLabel(uniqueCount, isDone = !isStreaming, en = en)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            modifier = Modifier
                .width(20.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LuGlobe,
                    contentDescription = null,
                    tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46),
                    modifier = Modifier.size(12.dp),
                )
            }
            Box(
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .width(1.dp)
                    .weight(1f)
                    .heightIn(min = 24.dp)
                    .background(railLine),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = headerText,
                    color = headingCol,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (sources.isNotEmpty()) {
                    SearchFaviconStack(sources = sources, maxCount = 4, iconSize = 18.dp)
                }
            }

            if (queries.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    queries.forEach { q ->
                        Text(
                            text = q,
                            color = subCol,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 240.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(rowBg)
                                .border(1.dp, rowBorder, RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (sources.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sources.forEach { src ->
                        val subtitle = remember(src) { searchDisplaySubtitle(src) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(rowBg)
                                .border(1.dp, rowBorder, RoundedCornerShape(12.dp))
                                .clickable { openSearchSourceUrl(ctx, src.url) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SearchFaviconBadge(
                                entry = src,
                                size = 22.dp,
                                shape = CircleShape,
                                borderColor = rowBorder,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                if (subtitle.isNotBlank()) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = subtitle,
                                            color = headingCol,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(textDirection = TextDirection.Ltr),
                                        )
                                    }
                                }
                                if (src.title.isNotBlank() && !src.title.equals(subtitle, ignoreCase = true)) {
                                    Text(
                                        text = src.title,
                                        color = subCol,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(textDirection = TextDirection.Content),
                                    )
                                }
                            }
                            Icon(
                                imageVector = LuExternalLink,
                                contentDescription = Loc.pick("فتح في المتصفح", "Open in browser"),
                                tint = subCol,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tappable count chip under a finished answer: overlapping real favicons + `N مواقع` (English: `N sites`).
 * Tap opens the `المصادر` / `Sources` bottom sheet.
 */
@Composable
fun SearchSourcesFooterChip(
    sources: List<SearchSourceEntry>,
    modifier: Modifier = Modifier,
) {
    if (sources.isEmpty()) return
    val dark = IsDark
    val en = !Lang.rtl
    val isRtl = !en || LocalLayoutDirection.current == LayoutDirection.Rtl
    val siteCount = remember(sources) { uniqueSiteCount(sources) }
    val label = remember(siteCount, en) { formatSitesChipLabel(siteCount, en) }
    var sheetOpen by remember { mutableStateOf(false) }

    val bg = if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5)
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val inkCol = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val chevronCol = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)

    Row(
        modifier = modifier
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(999.dp))
            .clickable { sheetOpen = true }
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .semantics {
                role = Role.Button
                contentDescription = Loc.pick("$label — اضغط لعرض المصادر", "$label — tap to view sources")
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SearchFaviconStack(sources = sources, maxCount = 3, iconSize = 18.dp)
        Text(
            text = label,
            color = inkCol,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Icon(
            imageVector = if (isRtl) LuChevronLeft else LuChevronRight,
            contentDescription = null,
            tint = chevronCol,
            modifier = Modifier.size(14.dp),
        )
    }

    if (sheetOpen) {
        SearchSourcesBottomSheet(
            sources = sources,
            onDismiss = { sheetOpen = false },
        )
    }
}

/**
 * Modal bottom sheet listing all cited sources with NAJE-proxied favicons, title, domain/url,
 * and open-in-browser action. Titled `المصادر` / `Sources`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSourcesBottomSheet(
    sources: List<SearchSourceEntry>,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val en = !Lang.rtl
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val siteCount = remember(sources) { uniqueSiteCount(sources) }
    val countLabel = remember(siteCount, en) { formatSitesChipLabel(siteCount, en) }

    val sheetBg = if (dark) Color(0xFF212121) else Color(0xFFFAF9F5)
    val dividerCol = if (dark) Color(0xFF3A3A3A) else Color(0x99E4E4E7)
    val headingCol = if (dark) Color.White else Color(0xFF141413)
    val subCol = if (dark) Color(0xFFAFAFAF) else Color(0xFF71717A)
    val cardBg = if (dark) Color(0xFF2F2F2F) else Color.White
    val cardBorder = if (dark) Color(0xFF3A3A3A) else Color(0xFFE6E4DE)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = sheetBg,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFF3A3A3A) else Color(0xFFD4D4D8)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp),
        ) {
            // Sheet header: Close · المصادر / Sources · N مواقع
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color(0xFF27272A) else Color(0xBFE4E4E7))
                        .clickable(onClick = onDismiss)
                        .semantics {
                            role = Role.Button
                            contentDescription = Loc.pick("إغلاق المصادر", "Close sources")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LuX,
                        contentDescription = null,
                        tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                        modifier = Modifier.size(18.dp),
                    )
                }

                Text(
                    text = Loc.pick("المصادر", "Sources"),
                    color = headingCol,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center),
                )

                Text(
                    text = countLabel,
                    color = subCol,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (dark) Color(0xFF27272A) else Color(0xFFEFECE6))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(dividerCol),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                sources.forEach { src ->
                    val domainSub = remember(src) { searchDisplaySubtitle(src) }
                    val cleanUrlLine = remember(src.url, domainSub) {
                        val parsed = runCatching { URI(src.url) }.getOrNull()
                        val host = parsed?.host?.lowercase(Locale.ROOT)?.trimEnd('.').orEmpty()
                        if (host.isNotEmpty() && !isGroundingRedirectHost(host) && !SEARCH_VENDOR_NAME_RE.containsMatchIn(src.url)) {
                            val path = parsed?.rawPath?.takeIf { it.isNotBlank() && it != "/" }.orEmpty()
                            (host.removePrefix("www.") + path).take(90)
                        } else {
                            domainSub
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .clickable { openSearchSourceUrl(ctx, src.url) }
                            .padding(horizontal = 12.dp, vertical = 11.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = "${src.title} ${domainSub}"
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SearchFaviconBadge(
                            entry = src,
                            size = 32.dp,
                            shape = RoundedCornerShape(10.dp),
                            borderColor = cardBorder,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = src.title,
                                color = headingCol,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(textDirection = TextDirection.Content),
                            )
                            if (cleanUrlLine.isNotBlank()) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = cleanUrlLine,
                                        color = subCol,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.SansSerif,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(textDirection = TextDirection.Ltr),
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = LuExternalLink,
                                contentDescription = Loc.pick("فتح في المتصفح", "Open in browser"),
                                tint = subCol,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
