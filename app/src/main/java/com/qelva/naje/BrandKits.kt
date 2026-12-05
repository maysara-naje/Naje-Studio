package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Saved brand kits (طقومي). Shown only when config/me says `brandKits` is on
 * and GET /v1/brand/kits does not 404. Never touches NAJE_CAPS.
 */

internal const val BRAND_KITS_EMPTY_AR = "ما عندك طقم بعد. احفظ هوية أو استخرج من موقع."

/** Shown when extraction is off (BRAND_EXTRACT_READY = false): no extract promise. */
internal const val BRAND_KITS_EMPTY_NO_EXTRACT_AR = "ما عندك طقم بعد. احفظ هوية من نتائجك."

private fun bk(ar: String, en: String) = if (Lang.en) en else ar

internal object BrandKitFlags {
    var kits by mutableStateOf(false)
    var directions by mutableStateOf(false)
    var routeOk by mutableStateOf(true)
    var listReady by mutableStateOf(false)
    var revision by mutableStateOf(0)
    private var loadedFor: String? = null

    fun bump() { revision++ }
    fun hideRoute() { routeOk = false; listReady = false }
    fun markList() { routeOk = true; listReady = true }

    suspend fun load() { loadFor(Backend.uid) }

    /** True on a definitive answer, so a network failure is retried on the next call instead of hiding the feature for the rest of the session. */
    internal suspend fun loadFor(
        uid: String?,
        fetchFlags: suspend () -> JSONObject? = { brandFlagsNet { JSONObject(Backend.get("/api/me/flags")) } },
        fetchMe: suspend () -> JSONObject? = { brandFlagsNet { Backend.v1Get("/me") } },
    ): Boolean {
        if (uid == null) return false
        if (loadedFor == uid) return true
        val flags = fetchFlags()
        val me = fetchMe()
        val switches = brandKitSwitches(flags, me)
        kits = switches.kits
        directions = switches.directions
        // Cache only when both sources answered or a flag was found on: a single failed
        // source with the other saying off must retry instead of locking the feature off.
        val definitive = (flags != null && me != null) || switches.kits || switches.directions
        if (definitive) loadedFor = uid
        return definitive
    }

    internal fun resetForTest() {
        kits = false; directions = false; routeOk = true; listReady = false; revision = 0; loadedFor = null
    }
}

/** Both switches default to off; either config/me object may turn one on. */
internal data class BrandKitSwitches(val kits: Boolean, val directions: Boolean)

internal fun brandKitSwitches(flags: JSONObject?, me: JSONObject?): BrandKitSwitches = BrandKitSwitches(
    kits = brandFlagOn(flags, "brandKits", "NAJE_BRAND_KITS", "brand_kits") ||
        brandFlagOn(me, "brandKits", "NAJE_BRAND_KITS", "brand_kits"),
    directions = brandFlagOn(flags, "brandDirections", "NAJE_BRAND_DIRECTIONS", "brand_directions") ||
        brandFlagOn(me, "brandDirections", "NAJE_BRAND_DIRECTIONS", "brand_directions"),
)

/** Network fetch that never swallows coroutine cancellation; any other failure becomes null so the caller retries later. */
internal suspend inline fun <T> brandFlagsNet(crossinline block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** True when a config/me (or nested flags) object turns a kit flag on. Missing keys stay off. */
internal fun brandFlagOn(j: JSONObject?, vararg keys: String): Boolean {
    if (j == null || keys.isEmpty()) return false
    for (k in keys) {
        if (!j.has(k) || j.isNull(k)) continue
        when (val v = j.opt(k)) {
            is Boolean -> if (v) return true
            is Number -> if (v.toInt() != 0) return true
            is String -> if (v.equals("true", true) || v.equals("on", true) || v == "1") return true
        }
    }
    for (nest in listOf("flags", "config", "features")) {
        val o = j.optJSONObject(nest) ?: continue
        if (brandFlagOn(o, *keys)) return true
    }
    return false
}

internal data class BrandSwatch(val name: String, val hex: String, val role: String)
internal data class BrandFontSpec(val family: String, val role: String)

internal data class BrandKit(
    val id: String,
    val name: String,
    val swatches: List<BrandSwatch>,
    val fonts: List<BrandFontSpec>,
    val voice: String,
    val concept: String,
    val tagline: String,
    val logoUrl: String?,
    val isDefault: Boolean,
    val identity: JSONObject?,
)

/** Which kit the next brief/job should carry. X on the chip sends kit_id null. */
internal object BrandApply {
    var selected by mutableStateOf<BrandKit?>(null)
    var defaultKit by mutableStateOf<BrandKit?>(null)
    var overrideNull by mutableStateOf(false)
    var directionId by mutableStateOf<String?>(null)
    var directionBrief by mutableStateOf<String?>(null)

    val chipKit: BrandKit?
        get() = when {
            !visible() -> null
            overrideNull -> null
            selected != null -> selected
            else -> defaultKit
        }
    val showingDefault: Boolean get() = selected == null && !overrideNull && defaultKit != null && chipKit?.id == defaultKit?.id

    fun visible() = BrandKitFlags.kits && BrandKitFlags.routeOk && BrandKitFlags.listReady && BrandAccess.allowed

    fun select(kit: BrandKit) { selected = kit; overrideNull = false }
    fun clear() { selected = null; overrideNull = true }
    fun noteList(list: List<BrandKit>) {
        defaultKit = list.firstOrNull { it.isDefault }
        selected = selected?.let { cur -> list.firstOrNull { it.id == cur.id } }
    }
    fun pickDirection(briefId: String, id: String?) { directionBrief = briefId; directionId = id }
    fun clearDirection() { directionId = null; directionBrief = null }

    /** Attach kit_id / direction_id. Edits omit an implicit default so the job keeps the kit it started with. */
    fun stamp(body: JSONObject, editing: Boolean = false, briefId: String? = null) {
        if (BrandKitFlags.kits && BrandKitFlags.routeOk && BrandKitFlags.listReady) {
            when {
                overrideNull -> body.put("kit_id", JSONObject.NULL)
                selected != null -> body.put("kit_id", selected!!.id)
                !editing && defaultKit != null -> body.put("kit_id", defaultKit!!.id)
            }
        }
        val dir = directionId
        if (BrandKitFlags.directions && !dir.isNullOrBlank() && (briefId == null || briefId == directionBrief)) {
            body.put("direction_id", dir)
        }
    }

    internal fun resetForTest() {
        selected = null; defaultKit = null; overrideNull = false; directionId = null; directionBrief = null
    }
}

internal object BrandKitUi {
    var snack by mutableStateOf<String?>(null)
    fun say(ar: String, en: String) { snack = bk(ar, en) }
    internal fun resetForTest() { snack = null }
}

private val KIT_ID = Regex("""^[A-Za-z0-9_-]{1,80}$""")
/** `null` passes the charset but is what `optString` returns for a JSON null, so reject it as an id (any case). */
internal fun brandKitIdOk(id: String) = !id.equals("null", ignoreCase = true) && KIT_ID.matches(id)

/** Server text fields only. `optString` stringifies JSON null to "null" and stringifies objects, both of which would leak into the UI. */
internal fun brandStr(o: JSONObject?, key: String): String =
    (o?.opt(key) as? String)?.trim().takeIf { !it.isNullOrEmpty() && it != "null" }.orEmpty()

internal fun brandSwatchColor(hex: String): Color {
    val h = hex.trim().removePrefix("#")
    val full = when (h.length) {
        3 -> h.map { "$it$it" }.joinToString("")
        4 -> h.take(3).map { "$it$it" }.joinToString("")   // #RGBA: colour is the first three digits
        6 -> h
        8 -> h.take(6)   // #RRGGBBAA: colour is the first six digits
        else -> return Color(0xFFD4D4D8)
    }
    val rgb = full.toLongOrNull(16) ?: return Color(0xFFD4D4D8)
    return Color(0xFF000000 or rgb)
}

/** http(s) image only. Drops anything that is not a remote picture URL, and URLs that carry credentials. */
internal fun brandSafeMediaUrl(raw: String?): String? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty() || s.contains(' ') || s.contains('\\')) return null
    if (s.any { it.code < 0x20 }) return null
    val lower = s.lowercase()
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
    val authority = s.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
    if (authority.isEmpty() || authority.contains('@')) return null
    return s
}

/**
 * Provider/model names and raw network or tech tokens must never reach the user.
 * Anything suspicious falls back to a short localized line, and the survivor is
 * passed through [brand] so prose vendor mentions are scrubbed too.
 */
private val VENDOR_OR_TECH = Regex(
    """(?i)\b(gemini|vertex|nvidia|kimi|deepseek|grok|openai|chatgpt|claude|anthropic|veo|imagen|nemotron|remotion|flux|midjourney|sora|qwen|llama|mistral|cohere|perplexity)\b""" +
        """|(?i)\b(unable to resolve host|failed to connect|connection (refused|reset|timed?\s?out)|timed?\s?out|unknown ?host|ssl\w*|socket\w*|http\s*\d{3}|econn\w*|etimedout|enospc|enoent)\b"""
)

internal fun brandKitSafeMessage(raw: String?, fallbackAr: String, fallbackEn: String): String {
    val one = raw?.lineSequence()?.firstOrNull().orEmpty().trim()
    val bad = one.isBlank() || one.length > 180 ||
        VENDOR_OR_TECH.containsMatchIn(one) ||
        one.contains("Exception") || one.contains("\tat ") || one.contains(".kt:") || one.contains(".ts:") ||
        one.contains("{") || one.contains("Bearer") || one.contains("token", ignoreCase = true) ||
        Regex("""^(خطأ|Error)\s*\d+\s*$""").containsMatchIn(one) ||
        one.contains("stack", ignoreCase = true)
    return if (bad) bk(fallbackAr, fallbackEn) else brand(one)
}

internal fun brandKitSafeError(t: Throwable, fallbackAr: String, fallbackEn: String): String =
    brandKitSafeMessage((t as? ApiError)?.message ?: t.message, fallbackAr, fallbackEn)

/**
 * Only "method not allowed / not implemented" means the route itself is absent.
 * A bare 404 on a specific id means that item is gone — it must never hide the
 * whole feature. The root list probe (GET /brand/kits) keeps its 404 → hidden
 * mapping because there a 404 really means "no such route on this server".
 */
internal fun brandRouteGone(e: ApiError) = e.code == 405 || e.code == 501

/**
 * Canonical 32-bit value of a numeric IPv4 host, accepting the `inet_aton` short forms
 * (`127.1`, `2130706433`, `0x7f.0.0.1`, `0177.0.0.1`). Null when the host is not all-numeric.
 */
internal fun brandIpv4Value(host: String): Long? {
    val parts = host.split('.')
    if (parts.isEmpty() || parts.size > 4) return null
    val nums = ArrayList<Long>(4)
    for (p in parts) {
        val n = when {
            p.startsWith("0x", true) -> p.substring(2).takeIf { it.isNotEmpty() && it.all { c -> c.isDigit() || c in 'a'..'f' || c in 'A'..'F' } }?.toLongOrNull(16)
            p.length > 1 && p.startsWith("0") -> p.substring(1).takeIf { it.all { c -> c in '0'..'7' } }?.toLongOrNull(8)
            p.all { it.isDigit() } -> p.toLongOrNull()
            else -> null
        } ?: return null
        nums += n
    }
    val last = nums.removeAt(nums.size - 1)
    if (nums.any { it > 255 }) return null
    val lastMax = when (nums.size) { 0 -> 0xFFFFFFFFL; 1 -> 0xFFFFFFL; 2 -> 0xFFFFL; else -> 0xFFL }
    if (last > lastMax) return null
    var v = 0L
    for (n in nums) v = (v shl 8) or n
    return (v shl (8 * (4 - nums.size - 1))) or last
}

/** Loopback, "this network", private LAN, CGNAT, link-local, documentation and multicast/broadcast ranges. */
internal fun brandIpv4Blocked(v: Long): Boolean {
    val a = ((v shr 24) and 0xFF).toInt()
    val b = ((v shr 16) and 0xFF).toInt()
    return a == 0 || a == 10 || a == 127 ||
        (a == 169 && b == 254) ||
        (a == 192 && b == 168) ||
        (a == 172 && b in 16..31) ||
        (a == 100 && b in 64..127) ||
        (a == 198 && (b == 18 || b == 19)) ||
        a >= 224
}

/** Block loopback, link-local, private LAN, and credentialled URLs before extract. */
internal fun brandKitPrivateUrl(raw: String): Boolean {
    val s = raw.trim()
    if (s.isEmpty()) return true
    val withScheme = if (s.contains("://")) s else "https://$s"
    val uri = runCatching { java.net.URI(withScheme) }.getOrNull() ?: return true
    val scheme = uri.scheme?.lowercase() ?: return true
    if (scheme != "http" && scheme != "https") return true
    if (!uri.userInfo.isNullOrBlank()) return true
    // java.net.URI keeps the square brackets around an IPv6 literal.
    val host = uri.host?.lowercase()?.trim('.', '[', ']') ?: return true
    if (host.isEmpty() || host == "localhost" || host.endsWith(".local") || host.endsWith(".internal") || host == "metadata" || host.startsWith("metadata.")) return true
    if (host.contains('%')) return true   // IPv6 zone id
    if (host.contains(':')) {
        if (host == "::" || host == "::1" || host == "0:0:0:0:0:0:0:1") return true
        if (host.startsWith("fe80") || host.startsWith("fc") || host.startsWith("fd") || host.startsWith("ff")) return true
        val mapped = Regex("""^::ffff:(\d{1,3}(?:\.\d{1,3}){3})$""").matchEntire(host)
        if (mapped != null) brandIpv4Value(mapped.groupValues[1])?.let { if (brandIpv4Blocked(it)) return true }
    } else {
        brandIpv4Value(host)?.let { if (brandIpv4Blocked(it)) return true }
    }
    return false
}

/** Server text that may be a plain string, a `{text|ar|name}` object, or JSON null. Shared by the Brand files. */
internal fun jsonText(o: JSONObject?, key: String): String {
    if (o == null) return ""
    val v = if (o.has(key)) o.opt(key) else return ""
    val s = when (v) {
        is String -> v
        is JSONObject -> v.optString("text").ifBlank { v.optString("ar") }.ifBlank { v.optString("name") }
        else -> ""
    }
    return s.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
}

private fun swatchesFrom(node: Any?): List<BrandSwatch> {
    val arr = when (node) {
        is JSONArray -> node
        is JSONObject -> node.optJSONArray("palette") ?: node.optJSONArray("colors")
        else -> null
    } ?: return emptyList()
    val out = ArrayList<BrandSwatch>()
    for (i in 0 until arr.length()) {
        when (val v = arr.opt(i)) {
            is String -> {
                val hex = v.trim()
                if (hex.startsWith("#") || Regex("""^[0-9a-fA-F]{3,8}$""").matches(hex)) out += BrandSwatch("", if (hex.startsWith("#")) hex else "#$hex", "")
            }
            is JSONObject -> {
                val hex = brandStr(v, "hex").ifBlank { brandStr(v, "color") }
                if (hex.isNotBlank()) out += BrandSwatch(jsonText(v, "name"), if (hex.startsWith("#")) hex else "#$hex", jsonText(v, "role"))
            }
        }
    }
    return out.take(8)
}

private fun fontsFrom(node: Any?): List<BrandFontSpec> {
    val arr = when (node) {
        is JSONArray -> node
        is JSONObject -> node.optJSONArray("fonts") ?: node.optJSONArray("fonts_guess")
        else -> null
    } ?: return emptyList()
    val out = ArrayList<BrandFontSpec>()
    for (i in 0 until arr.length()) {
        when (val v = arr.opt(i)) {
            is String -> if (v.isNotBlank() && v != "null") out += BrandFontSpec(v.trim(), "")
            is JSONObject -> {
                val family = brandStr(v, "family").ifBlank { brandStr(v, "name") }
                if (family.isNotBlank()) out += BrandFontSpec(family, jsonText(v, "role"))
            }
        }
    }
    return out.take(6)
}

internal fun parseBrandKit(o: JSONObject): BrandKit? {
    val id = brandStr(o, "id").ifBlank { brandStr(o, "kit_id") }
    if (!brandKitIdOk(id)) return null
    val identity = o.optJSONObject("identity")
    val name = brandStr(o, "name").ifBlank { jsonText(identity, "name") }.ifBlank { bk("طقم", "Kit") }
    var swatches = swatchesFrom(identity)
    if (swatches.isEmpty()) swatches = swatchesFrom(o.opt("palette"))
    if (swatches.isEmpty()) swatches = swatchesFrom(o.opt("colors"))
    var fonts = fontsFrom(identity)
    if (fonts.isEmpty()) fonts = fontsFrom(o.opt("fonts"))
    if (fonts.isEmpty()) fonts = fontsFrom(o.opt("fonts_guess"))
    val logo = brandSafeMediaUrl(
        brandStr(o, "logo_url").ifBlank { brandStr(o, "logo_thumb") }.ifBlank { brandStr(o, "thumb_url") }
            .ifBlank { brandStr(o, "logo_preview_url") }.ifBlank { jsonText(identity, "logo_url") }
    )
    return BrandKit(
        id = id,
        name = name.take(80),
        swatches = swatches,
        fonts = fonts,
        voice = jsonText(identity, "voice").ifBlank { jsonText(o, "voice") },
        concept = jsonText(identity, "concept").ifBlank { jsonText(o, "concept") },
        tagline = jsonText(identity, "tagline").ifBlank { jsonText(o, "tagline") },
        logoUrl = logo,
        isDefault = o.optBoolean("default") || o.optBoolean("is_default"),
        identity = identity,
    )
}

internal fun parseBrandKits(j: JSONObject): List<BrandKit> {
    val arr = j.optJSONArray("data") ?: j.optJSONArray("kits") ?: j.optJSONArray("items") ?: JSONArray()
    // LazyRow keys on the id; a repeated id would crash it.
    return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { parseBrandKit(it) } }.distinctBy { it.id }
}

internal fun brandJobCanSaveKit(j: JSONObject): Boolean {
    if (!BrandKitFlags.kits || !BrandKitFlags.routeOk || !BrandKitFlags.listReady || !BrandAccess.allowed) return false
    if (brandStr(j, "status") != "done") return false
    val id = brandStr(j, "id")
    if (id.isEmpty() || !brandKitIdOk(id)) return false
    if (id.startsWith("preview")) return false
    val kind = brandStr(j, "kind").lowercase()
    if (kind in setOf("logo", "kit", "identity", "brand")) return true
    if (j.optJSONObject("identity") != null) return true
    val guide = brandStr(j, "guide_pdf_url")
    if (guide.startsWith("http://") || guide.startsWith("https://")) return true
    return false
}

internal fun brandKitPreviewSamples(): List<BrandKit> = listOf(
    BrandKit(
        "bk_preview", "سُمّاق",
        listOf(BrandSwatch("زيتوني", "#55642F", "primary"), BrandSwatch("قمحي", "#D4A574", "accent"), BrandSwatch("حبر", "#1F1A17", "ink")),
        listOf(BrandFontSpec("Cairo", "text")),
        "دافئ وبسيط", "دائرة زيتية وورقة سماق", "", null, true, null,
    )
)

internal sealed class KitFetch {
    data object Hidden : KitFetch()
    data class Ok(val list: List<BrandKit>) : KitFetch()
    data class Fail(val message: String) : KitFetch()
}

/** The extract sheet is still a stub; keep its entry points hidden instead of opening a sheet that closes itself. The empty card copy above stays honest about that. */
internal const val BRAND_EXTRACT_READY = false

private suspend fun brandKitsRefresh(): KitFetch = try {
    val list = parseBrandKits(Backend.v1Get("/brand/kits"))
    BrandKitFlags.markList()
    BrandApply.noteList(list)
    KitFetch.Ok(list)
} catch (e: CancellationException) {
    throw e
} catch (e: ApiError) {
    if (e.code == 404 || e.code == 405 || e.code == 501) {
        BrandKitFlags.hideRoute(); KitFetch.Hidden
    } else KitFetch.Fail(brandKitSafeError(e, "ما قدرنا نحمّل الطقوم.", "Couldn't load your kits."))
} catch (e: Exception) {
    KitFetch.Fail(brandKitSafeError(e, "ما قدرنا نحمّل الطقوم.", "Couldn't load your kits."))
}

private suspend fun brandKitFetch(id: String): BrandKit? {
    if (!brandKitIdOk(id)) return null
    return try {
        parseBrandKit(Backend.v1Get("/brand/kits/$id"))
    } catch (e: CancellationException) {
        throw e
    } catch (e: ApiError) {
        // 404 here means this kit is gone, not that the route is gone: refresh the
        // list so the deleted kit disappears instead of hiding the whole feature.
        if (brandRouteGone(e)) BrandKitFlags.hideRoute() else BrandKitFlags.bump()
        null
    } catch (_: Exception) { null }
}

/** Kit list for the 15a3 pickers. Hidden/failed routes return an empty list; no raw error. */
internal suspend fun brandKitsForPicker(): List<BrandKit> = when (val r = brandKitsRefresh()) {
    is KitFetch.Ok -> r.list
    else -> emptyList()
}

internal suspend fun brandKitById(id: String): BrandKit? = brandKitFetch(id)

@Composable fun BrandKitsStrip(preview: Boolean, compact: Boolean = false, onMotionStarted: ((JSONObject) -> Unit)? = null) {
    BrandKitsStrip(preview, compact, onMotionStarted, loader = { brandKitsRefresh() })
}

/** Same row with an injectable loader so JVM tests can render the failure and empty states. */
@Composable internal fun BrandKitsStrip(preview: Boolean, compact: Boolean = false, onMotionStarted: ((JSONObject) -> Unit)? = null, loader: suspend () -> KitFetch) {
    val fixture = preview && PreviewFlags.sub == "kits"
    var kits by remember { mutableStateOf(if (fixture) brandKitPreviewSamples() else emptyList()) }
    var ready by remember { mutableStateOf(fixture) }
    var soft by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<BrandKit?>(null) }
    var social by remember { mutableStateOf<BrandKit?>(null) }
    var motion by remember { mutableStateOf<Pair<BrandKit, String>?>(null) }
    var extract by remember { mutableStateOf(false) }
    // Flag loading mutates BrandKitFlags.kits, so it must not share an effect key
    // with the list load below — otherwise the effect cancels and restarts itself
    // mid-fetch and the server gets hit twice.
    LaunchedEffect(fixture, Backend.uid) {
        if (!fixture) BrandKitFlags.load()
    }
    LaunchedEffect(BrandKitFlags.kits, BrandKitFlags.revision, fixture, BrandAccess.allowed) {
        if (fixture) {
            kits = brandKitPreviewSamples(); BrandApply.noteList(kits); ready = true; return@LaunchedEffect
        }
        if (!BrandKitFlags.kits || !BrandAccess.allowed) return@LaunchedEffect
        when (val r = loader()) {
            KitFetch.Hidden -> { ready = false; kits = emptyList() }
            is KitFetch.Ok -> { kits = r.list; soft = null; ready = true }
            is KitFetch.Fail -> { soft = r.message; ready = true }
        }
    }
    // `ready` (not listReady) so a first-load failure still shows its error instead of hiding the row silently.
    val show = fixture || (BrandKitFlags.kits && BrandKitFlags.routeOk && BrandAccess.allowed && ready)
    if (!show) return
    if (compact && kits.isEmpty() && soft == null) return
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 8.dp, bottom = 2.dp).testTag("brand-kits-row")) {
        if (!compact) Text(bk("طقومي", "My kits"), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp), color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        when {
            kits.isNotEmpty() -> LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(kits, key = { it.id }) { kit -> BrandKitCard(kit) { open = kit } }
                if (!compact && BRAND_EXTRACT_READY) item { BrandExtractChip { extract = true } }
            }
            soft != null -> { if (!compact) BrandKitsErrorCard(soft.orEmpty()) { soft = null; ready = false; BrandKitFlags.bump() } }
            else -> { if (!compact) BrandKitsEmptyCard(if (BRAND_EXTRACT_READY) ({ extract = true }) else null) }
        }
    }
    open?.let { kit ->
        BrandKitDetailSheet(kit, preview = fixture || preview, onClose = { open = null }, onChanged = { open = it },
            onGone = { open = null; BrandKitFlags.bump() }, onSocialPack = if (preview || BrandToolFlags.socialVisible()) ({ social = it; open = null }) else null,
            onMotionPack = if (preview || BrandMotionFlags.packVisible()) ({ pack -> motion = kit to pack; open = null }) else null)
    }
    social?.let { kit -> BrandSocialPackSheet(kit, preview = fixture || preview) { social = null } }
    motion?.let { (kit, pack) ->
        BrandRevealSheet(kit = kit, job = null, initialPack = pack, preview = fixture || preview,
            onClose = { motion = null }, onStarted = { motion = null; onMotionStarted?.invoke(it) })
    }
    if (extract) BrandExtractSheet { extract = false }
}

/** Load failure: one short line and a retry. Never the "no kit yet" copy, which would be a lie. */
@Composable private fun BrandKitsErrorCard(message: String, onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).najeEmptyCard(16.dp).padding(14.dp).testTag("brand-kits-error"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, Modifier.weight(1f), color = W.muted, fontSize = 12.sp, lineHeight = 18.sp)
        Text(
            bk("إعادة المحاولة", "Retry"),
            Modifier.padding(start = 10.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, W.line, RoundedCornerShape(10.dp))
                .clickable(onClick = onRetry).padding(horizontal = 12.dp, vertical = 6.dp),
            color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable internal fun BrandKitsEmptyCard(onExtract: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).najeEmptyCard(16.dp).padding(14.dp).testTag("brand-kits-empty"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            bk(
                if (onExtract != null) BRAND_KITS_EMPTY_AR else BRAND_KITS_EMPTY_NO_EXTRACT_AR,
                if (onExtract != null) "No kit yet. Save an identity or extract one from a site." else "No kit yet. Save an identity from your results.",
            ),
            color = W.ink, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium,
        )
        val extractAction = onExtract
        if (extractAction != null) {
            Spacer(Modifier.height(10.dp))
            WPill(bk("استخرج من موقع", "Extract from a site"), primary = true, modifier = Modifier.height(36.dp)) { extractAction() }
        }
    }
}

@Composable private fun BrandKitCard(kit: BrandKit, onOpen: () -> Unit) {
    Column(
        Modifier.width(168.dp).najeEmptyCard(14.dp).clickable(onClick = onOpen).padding(10.dp).testTag("brand-kit-${kit.id}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandKitMark(kit.logoUrl, kit.swatches, 36.dp)
            Column(Modifier.padding(start = 8.dp).weight(1f)) {
                Text(kit.name, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (kit.isDefault) Text(bk("افتراضي", "Default"), color = W.terracotta, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (kit.swatches.isNotEmpty()) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            kit.swatches.take(5).forEach { s ->
                Spacer(Modifier.size(14.dp).clip(CircleShape).background(brandSwatchColor(s.hex)).border(1.dp, W.line, CircleShape))
            }
        }
    }
}

/** Placeholder until the extract sheet is wired. Closes without a raw error. */
@Composable private fun BrandExtractSheet(onClose: () -> Unit) {
    LaunchedEffect(Unit) { onClose() }
}

@Composable private fun BrandExtractChip(onClick: () -> Unit) {
    Column(
        Modifier.width(112.dp).height(74.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, W.line, RoundedCornerShape(14.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(LuGlobe, null, Modifier.size(18.dp), tint = W.zinc700)
        Text(bk("استخراج", "Extract"), Modifier.padding(top = 4.dp), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable internal fun BrandKitMark(url: String?, swatches: List<BrandSwatch>, size: androidx.compose.ui.unit.Dp) {
    if (!url.isNullOrBlank()) {
        DesignImage(url, Modifier.size(size).clip(RoundedCornerShape(10.dp)))
    } else if (swatches.isNotEmpty()) {
        Row(Modifier.size(size).clip(RoundedCornerShape(10.dp))) {
            swatches.take(3).forEach { s -> Spacer(Modifier.weight(1f).height(size).background(brandSwatchColor(s.hex))) }
        }
    } else {
        BoxMark(size)
    }
}

@Composable private fun BoxMark(size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(W.card),
        contentAlignment = Alignment.Center,
    ) { Icon(LuPalette, null, Modifier.size(size * .45f), tint = W.muted) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable private fun BrandKitDetailSheet(
    kit: BrandKit,
    onClose: () -> Unit,
    onChanged: (BrandKit) -> Unit,
    onGone: () -> Unit,
    preview: Boolean = false,
    onSocialPack: ((BrandKit) -> Unit)? = null,
    onMotionPack: ((String) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var current by remember(kit.id) { mutableStateOf(kit) }
    var busy by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var nameDraft by remember(kit.id) { mutableStateOf(kit.name) }
    var askDelete by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(kit.id, preview) {
        if (preview) return@LaunchedEffect
        brandKitFetch(kit.id)?.let { full -> current = full; onChanged(full) }
        if (!BrandKitFlags.routeOk) onClose()
    }
    ModalBottomSheet(onClose, containerColor = W.canvas) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandKitMark(current.logoUrl, current.swatches, 72.dp)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(current.name, color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (current.isDefault) Text(bk("الطقم الافتراضي", "Default kit"), color = W.terracotta, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (current.tagline.isNotBlank()) Text(current.tagline, color = W.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (current.swatches.isNotEmpty()) {
                Text(bk("الألوان", "Colours"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    current.swatches.forEach { s ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.size(18.dp).clip(CircleShape).background(brandSwatchColor(s.hex)).border(1.dp, W.line, CircleShape))
                            Text(bidiIsolate(s.hex) + (s.role.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), Modifier.padding(start = 6.dp), color = W.ink, fontSize = 12.sp)
                        }
                    }
                }
            }
            if (current.fonts.isNotEmpty()) {
                Text(bk("الخطوط", "Fonts"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                current.fonts.forEach { f ->
                    Text(bidiIsolate(f.family) + (f.role.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), color = W.ink, fontSize = 13.sp)
                }
            }
            if (current.voice.isNotBlank()) {
                Text(bk("النبرة", "Voice"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(current.voice, color = W.ink, fontSize = 13.sp, lineHeight = 20.sp)
            }
            err?.let { Text(it, color = W.rose, fontSize = 12.sp) }
            WPill(bk("استعمل بهالطلب", "Use on this request"), primary = true, modifier = Modifier.fillMaxWidth().height(42.dp)) {
                BrandApply.select(current); onClose()
            }
            if (onSocialPack != null && (preview || BrandToolFlags.socialVisible())) {
                WPill(bk("باقة سوشيال", "Social pack"), primary = false, modifier = Modifier.fillMaxWidth().height(42.dp).testTag("brand-kit-social")) {
                    onSocialPack(current)
                }
            }
            if (onMotionPack != null) {
                Text(bk("حركة الشعار", "Logo motion"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BRAND_MOTION_PACKS.forEach { pack ->
                        WPill(pack.label, primary = false, modifier = Modifier.weight(1f).height(40.dp).testTag("brand-kit-motion-${pack.id}")) {
                            onMotionPack(pack.id)
                        }
                    }
                }
                Text(
                    bk("حركة للشعار من ٨ إلى ٤٥ ثانية، بدون تصوير حي.", "A logo animation from 8 to 45 seconds, no live filming."),
                    color = W.muted, fontSize = 11.sp, lineHeight = 17.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!current.isDefault) Text(bk("خليّه الافتراضي", "Make default"), Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, W.line, RoundedCornerShape(12.dp)).clickable(enabled = !busy) {
                    if (busy) return@clickable
                    // Set synchronously (before launch): a second tap in the same frame must see busy == true.
                    busy = true; err = null
                    scope.launch {
                        val act = kitAct { Backend.v1("/brand/kits/${current.id}/default", JSONObject()) }
                        busy = false
                        if (act == KitAct.Hidden) { onGone(); return@launch }
                        (act as? KitAct.Fail)?.let { err = it.message; return@launch }
                        BrandKitFlags.bump(); onChanged(current.copy(isDefault = true)); current = current.copy(isDefault = true)
                    }
                }.padding(horizontal = 12.dp, vertical = 8.dp), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(bk("عدّل الاسم", "Edit name"), Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, W.line, RoundedCornerShape(12.dp)).clickable(enabled = !busy) { renaming = true }.padding(horizontal = 12.dp, vertical = 8.dp), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(bk("حذف", "Delete"), Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = !busy) { askDelete = true }.padding(horizontal = 12.dp, vertical = 8.dp), color = W.rose, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (renaming) AlertDialog(
        onDismissRequest = { renaming = false }, containerColor = W.canvas,
        title = { Text(bk("اسم الطقم", "Kit name"), color = W.ink, fontWeight = FontWeight.Bold) },
        text = { OutlinedTextField(nameDraft, { nameDraft = it.take(80) }, singleLine = true) },
        confirmButton = { TextButton({
            val n = nameDraft.trim()
            if (n.isBlank() || busy) return@TextButton
            renaming = false
            // Set synchronously (before launch): a second tap in the same frame must see busy == true.
            busy = true
            scope.launch {
                val act = kitAct { Backend.v1Patch("/brand/kits/${current.id}", JSONObject().put("name", n)) }
                busy = false
                if (act == KitAct.Hidden) { onGone(); return@launch }
                (act as? KitAct.Fail)?.let { err = it.message; return@launch }
                if (act == KitAct.Ok) { current = current.copy(name = n); onChanged(current); BrandKitFlags.bump() }
            }
        }) { Text(bk("حفظ", "Save"), color = W.ink, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton({ renaming = false }) { Text(bk("إلغاء", "Cancel"), color = W.zinc700) } },
    )
    if (askDelete) AlertDialog(
        onDismissRequest = { askDelete = false }, containerColor = W.canvas,
        title = { Text(bk("تحذف هالطقم؟", "Delete this kit?"), color = W.ink, fontWeight = FontWeight.Bold) },
        text = { Text(bk("ما برجع بعد الحذف.", "This can't be undone."), color = W.muted, fontSize = 13.sp) },
        confirmButton = { TextButton({
            askDelete = false
            if (busy) return@TextButton
            // Set synchronously (before launch): a second tap in the same frame must see busy == true.
            busy = true
            scope.launch {
                val act = kitAct { Backend.v1Delete("/brand/kits/${current.id}") }
                busy = false
                // Gone on the server counts as deleted: close and let the bumped
                // list drop it. Other failures stay on screen with the message.
                (act as? KitAct.Fail)?.let { if (!it.gone) err = it.message; else { if (BrandApply.selected?.id == current.id) BrandApply.selected = null; onGone() }; return@launch }
                if (BrandApply.selected?.id == current.id) BrandApply.selected = null
                onGone()
            }
        }) { Text(bk("حذف", "Delete"), color = W.rose, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton({ askDelete = false }) { Text(bk("إلغاء", "Cancel"), color = W.zinc700) } },
    )
}

internal sealed class KitAct {
    data object Ok : KitAct()
    data object Hidden : KitAct()
    data class Fail(val message: String, val gone: Boolean = false) : KitAct()
}

/**
 * Only 405/501 hides the feature (the route itself is absent). A 404 on a
 * specific kit means the kit is gone: the list refreshes and the caller shows
 * the message in place. Other failures get one short safe line and no stack.
 */
private suspend fun kitAct(block: suspend () -> JSONObject): KitAct = try {
    block(); KitAct.Ok
} catch (e: CancellationException) {
    throw e
} catch (e: ApiError) {
    if (brandRouteGone(e)) {
        BrandKitFlags.hideRoute(); KitAct.Hidden
    } else {
        if (e.code == 404) BrandKitFlags.bump()
        val msg = brandKitSafeError(e, "ما تمّ الطلب.", "That didn't work.")
        // brandKitSafeError already picks the language. Don't double-wrap.
        BrandKitUi.say(msg, msg)
        KitAct.Fail(msg, gone = e.code == 404)
    }
} catch (e: Exception) {
    val msg = bk("ما تمّ الطلب.", "That didn't work.")
    BrandKitUi.say(msg, msg)
    KitAct.Fail(msg)
}

@Composable fun BrandKitComposerChip() {
    val kit = BrandApply.chipKit ?: return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).testTag("brand-kit-chip"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(W.elevated).border(1.dp, W.line, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (kit.swatches.isNotEmpty()) Spacer(Modifier.size(12.dp).clip(CircleShape).background(brandSwatchColor(kit.swatches.first().hex)))
            Text(kit.name, Modifier.padding(start = 6.dp).widthIn(max = 180.dp), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (BrandApply.showingDefault) Text(bk("افتراضي", "Default"), Modifier.padding(start = 6.dp), color = W.terracotta, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Icon(LuX, bk("شيل الطقم", "Remove kit"), Modifier.padding(start = 6.dp).size(14.dp).clickable { BrandApply.clear() }, tint = W.muted)
        }
    }
}

@Composable fun BrandSaveKitPill(job: JSONObject) {
    if (!brandJobCanSaveKit(job)) return
    val scope = rememberCoroutineScope()
    val id = brandStr(job, "id")
    var busy by remember(id) { mutableStateOf(false) }
    var done by remember(id) { mutableStateOf(false) }
    val label = when {
        done -> bk("انحفظ", "Saved")
        busy -> bk("عم نحفظ…", "Saving…")
        else -> bk("حفظ كطقم هوية", "Save as a brand kit")
    }
    Text(
        label,
        Modifier.padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = .16f)).clickable(enabled = !busy && !done) {
            if (busy || done) return@clickable
            // Set synchronously (before launch): a second tap in the same frame must see busy == true.
            busy = true
            scope.launch {
                try {
                    val name = jsonText(job.optJSONObject("identity"), "name")
                        .ifBlank { brandStr(job, "brief").lineSequence().firstOrNull()?.trim()?.take(60).orEmpty() }
                        .ifBlank { bk("طقم هوية", "Brand kit") }
                    val act = kitAct { Backend.v1("/brand/kits", JSONObject().put("source_job_id", id).put("name", name.take(80))) }
                    if (act != KitAct.Ok) return@launch
                    done = true
                    BrandKitFlags.bump()
                    BrandKitUi.say("انحفظ الطقم. بتلاقيه بطقومي.", "Kit saved. You'll find it in My kits.")
                } finally {
                    busy = false
                }
            }
        }.padding(horizontal = 10.dp, vertical = 6.dp).testTag("brand-save-kit"),
        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
    )
}

@Composable fun BrandKitSnackHost(modifier: Modifier = Modifier) {
    if (!BrandKitFlags.kits && BrandKitUi.snack == null) return
    val host = remember { SnackbarHostState() }
    val msg = BrandKitUi.snack
    LaunchedEffect(msg) {
        val m = msg ?: return@LaunchedEffect
        host.showSnackbar(m)
        if (BrandKitUi.snack == m) BrandKitUi.snack = null
    }
    SnackbarHost(host, modifier)
}
