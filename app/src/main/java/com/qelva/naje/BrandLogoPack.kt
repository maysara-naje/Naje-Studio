package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Logo pack (باقة الشعار): real variation files + composite mockups returned by a finished
 * Brand job as `variations[]` / `mockups[]`. Shown only when config/me says `brandLogoPack`
 * is on; a 404 from `POST /brand/jobs/:id/logo-pack` hides the whole block. Never touches NAJE_CAPS.
 */

private fun bp(ar: String, en: String) = if (Lang.en) en else ar

internal object BrandLogoPackFlags {
    var on by mutableStateOf(false)
    var routeOk by mutableStateOf(true)
    private var loadedFor: String? = null

    suspend fun load() { loadFor(Backend.uid) }

    /** True on a definitive answer, so a network failure is retried on the next call instead of hiding the pack for the rest of the session. */
    internal suspend fun loadFor(
        uid: String?,
        fetchFlags: suspend () -> JSONObject? = { brandFlagsNet { JSONObject(Backend.get("/api/me/flags")) } },
        fetchMe: suspend () -> JSONObject? = { brandFlagsNet { Backend.v1Get("/me") } },
    ): Boolean {
        if (uid == null) return false
        if (loadedFor == uid) return true
        val flags = fetchFlags()
        val me = fetchMe()
        on = brandFlagOn(flags, "brandLogoPack", "NAJE_BRAND_LOGO_PACK", "brand_logo_pack", "logoPack") ||
            brandFlagOn(me, "brandLogoPack", "NAJE_BRAND_LOGO_PACK", "brand_logo_pack", "logoPack")
        // Cache only when both sources answered or the flag was found on: a single failed
        // source with the other saying off must retry instead of locking the pack off.
        val definitive = (flags != null && me != null) || on
        if (definitive) loadedFor = uid
        return definitive
    }

    fun hideRoute() { routeOk = false }

    internal fun resetForTest() {
        on = false; routeOk = true; loadedFor = null
    }
}

internal data class BrandPackFile(
    val id: String,
    val format: String,
    val url: String,
    val width: Int,
    val height: Int,
)

internal data class BrandPackVariation(
    val key: String,
    val role: String,
    val files: List<BrandPackFile>,
)

internal data class BrandPackMockup(
    val key: String,
    val role: String,
    val format: String,
    val url: String,
    val width: Int,
    val height: Int,
) {
    fun file() = BrandPackFile(key, format, url, width, height)
}

/** http(s) or server-relative media; `preview:` is only used by the design fixtures. */
internal fun brandPackMediaUrl(raw: String?): String? {
    val s = raw?.trim().orEmpty()
    if (s.isBlank() || s.equals("null", ignoreCase = true)) return null
    if (s.startsWith("preview:")) return s
    brandSafeMediaUrl(s)?.let { return it }
    val n = normalizeMediaUrl(s)
    return n.takeIf { it.startsWith("https://") || it.startsWith("http://") }
}

private fun packText(o: JSONObject, vararg keys: String): String {
    for (k in keys) {
        if (!o.has(k)) continue
        when (val v = o.opt(k)) {
            is String -> v.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }?.let { return it }
            is Number -> return v.toString()
        }
    }
    return ""
}

internal fun brandPackRoleKey(raw: String): String =
    raw.trim().lowercase().replace('-', '_').replace(':', '_').replace(' ', '_').trim('_')

private fun packFormatName(raw: String, url: String): String {
    val f = raw.trim().lowercase().removePrefix(".")
    if (f.isNotBlank() && f != "null") {
        if (f.contains("/")) return when {
            f.contains("svg") -> "svg"
            f.contains("pdf") -> "pdf"
            f.contains("png") -> "png"
            f.contains("jpeg") || f.contains("jpg") -> "jpg"
            f.contains("webp") -> "webp"
            else -> f.substringAfterLast('/')
        }
        return when (f) { "jpeg" -> "jpg"; "svg+xml" -> "svg"; else -> f }
    }
    val ext = url.substringBefore('?').substringAfterLast('.', "").lowercase()
    return when (ext) {
        "jpeg" -> "jpg"
        "png", "svg", "pdf", "zip", "jpg", "webp", "gif" -> ext
        else -> ""
    }
}

private fun packFiles(o: JSONObject, role: String): List<BrandPackFile> {
    val out = ArrayList<BrandPackFile>()
    fun add(fmtRaw: String, urlRaw: String?, id: String, w: Int, h: Int) {
        val url = brandPackMediaUrl(urlRaw) ?: return
        val format = packFormatName(fmtRaw, url).ifBlank { "file" }
        out += BrandPackFile(id.ifBlank { role + "_" + format }, format, url, w, h)
    }
    fun fromArray(arr: JSONArray?) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            when (val v = arr.opt(i)) {
                is JSONObject -> add(packText(v, "format", "mime_type"), packText(v, "url", "media_url", "file_url"), packText(v, "id"), v.optInt("width"), v.optInt("height"))
                is String -> add("", v, "", 0, 0)
            }
        }
    }
    fun fromObject(obj: JSONObject?) {
        if (obj == null) return
        obj.keys().forEach { key ->
            when (val v = obj.opt(key)) {
                is String -> add(key, v, key, 0, 0)
                is JSONObject -> add(packText(v, "format").ifBlank { key }, packText(v, "url", "media_url", "file_url"), packText(v, "id").ifBlank { key }, v.optInt("width"), v.optInt("height"))
            }
        }
    }
    add(packText(o, "format", "mime_type"), packText(o, "url", "media_url", "file_url", "preview_url"), packText(o, "id"), o.optInt("width"), o.optInt("height"))
    fromArray(o.optJSONArray("formats"))
    fromObject(o.optJSONObject("formats"))
    fromArray(o.optJSONArray("files"))
    return out.distinctBy { it.format + "|" + it.url }
}

internal fun parseBrandPackVariations(job: JSONObject): List<BrandPackVariation> {
    val node = job.opt("variations") ?: job.opt("logo_variations") ?: job.optJSONObject("logo_pack")?.opt("variations") ?: return emptyList()
    val groups = LinkedHashMap<String, MutableList<BrandPackFile>>()
    if (node is JSONArray) {
        for (i in 0 until node.length()) {
            val o = node.optJSONObject(i) ?: continue
            val role = brandPackRoleKey(packText(o, "role", "variant", "kind", "type"))
            if (role.isBlank()) continue
            val files = packFiles(o, role)
            if (files.isEmpty()) continue
            groups.getOrPut(role) { ArrayList() }.addAll(files)
        }
    } else if (node is JSONObject) {
        node.keys().forEach { key ->
            val role = brandPackRoleKey(key)
            val o = node.optJSONObject(key) ?: JSONObject()
            val files = packFiles(o, role)
            if (role.isNotBlank() && files.isNotEmpty()) groups.getOrPut(role) { ArrayList() }.addAll(files)
        }
    }
    return groups.map { (role, files) -> BrandPackVariation(role, role, files) }
}

internal fun parseBrandPackMockups(job: JSONObject): List<BrandPackMockup> {
    val node = job.opt("mockups") ?: job.opt("mock_ups") ?: job.optJSONObject("logo_pack")?.opt("mockups") ?: return emptyList()
    val arr = node as? JSONArray ?: return emptyList()
    val out = ArrayList<BrandPackMockup>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val role = brandPackRoleKey(packText(o, "role", "kind", "type", "scene")).ifBlank { "mockup" }
        val url = brandPackMediaUrl(packText(o, "url", "media_url", "image_url", "preview_url")) ?: continue
        out += BrandPackMockup(role + "_" + i, role, packFormatName(packText(o, "format"), url).ifBlank { "png" }, url, o.optInt("width"), o.optInt("height"))
    }
    return out
}

internal fun brandPackVariationLabel(role: String): String = when (brandPackRoleKey(role)) {
    "color_transparent", "color", "transparent" -> bp("ملوّن شفاف", "Colour on transparent")
    "color_white" -> bp("ملوّن على أبيض", "Colour on white")
    "color_brand", "brand_color", "on_brand" -> bp("على لون الهوية", "On brand colour")
    "black" -> bp("أسود", "Black")
    "white" -> bp("أبيض", "White")
    "stacked", "square", "stacked_square", "logo_primary" -> bp("مربّع", "Stacked")
    "horizontal", "landscape", "logo_horizontal" -> bp("أفقي", "Horizontal")
    "vertical", "logo_vertical" -> bp("عمودي", "Vertical")
    "app_icon", "icon" -> bp("أيقونة", "App icon")
    "favicon" -> bp("فافيكون", "Favicon")
    else -> bp("نسخة أخرى", "Other version")
}

internal fun brandPackMockupLabel(role: String): String = when (brandPackRoleKey(role)) {
    "card", "business_card" -> bp("بطاقة أعمال", "Business card")
    "signage", "sign", "storefront", "signage_horizontal", "signage_vertical" -> bp("لافتة", "Signage")
    "apparel", "tshirt", "t_shirt", "shirt", "tshirt_print" -> bp("تيشيرت", "Apparel")
    "phone", "social", "mobile", "phone_mockup", "social_post" -> bp("هاتف", "Phone")
    else -> bp("مووك أب", "Mockup")
}

private fun brandPackJobKindOk(j: JSONObject): Boolean {
    if (j.optJSONObject("identity") != null) return true
    return packText(j, "kind").lowercase() in setOf("logo", "kit", "identity", "brand")
}

private fun packDownloadName(base: String, format: String): String {
    val safe = base.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").trim('_').ifBlank { "naje-logo" }.take(52)
    return safe + if (format.isBlank() || format == "file") "" else "." + format
}

private fun packDownload(ctx: Context, file: BrandPackFile, base: String) {
    if (!file.url.startsWith("http://") && !file.url.startsWith("https://")) return
    brandDownload(ctx, file.url, packDownloadName(base, file.format))
}

private fun raster(fmt: String) = fmt in setOf("png", "jpg", "jpeg", "webp", "gif")

/** Design preview fixtures: a full role row and two mockups, all local (`preview:` art). */
internal fun brandLogoPackPreviewVariations(): JSONArray {
    fun f(id: String, role: String, fmt: String, url: String, w: Int, h: Int) =
        JSONObject().put("id", id).put("role", role).put("format", fmt).put("url", url).put("width", w).put("height", h)
    return JSONArray().apply {
        put(f("vo_ct_png", "color_transparent", "png", "preview:1", 1024, 1024))
        put(f("vo_ct_svg", "color_transparent", "svg", "preview:1", 1024, 1024))
        put(f("vo_ct_pdf", "color_transparent", "pdf", "preview:1", 1024, 1024))
        put(f("vo_cw_png", "color_white", "png", "preview:1", 1024, 1024))
        put(f("vo_cb_png", "color_brand", "png", "preview:1", 1024, 1024))
        put(f("vo_bk_png", "black", "png", "preview:1", 1024, 1024))
        put(f("vo_bk_svg", "black", "svg", "preview:1", 1024, 1024))
        put(f("vo_wh_png", "white", "png", "preview:1", 1024, 1024))
        put(f("vo_st_png", "stacked", "png", "preview:2", 1024, 1024))
        put(f("vo_ho_png", "horizontal", "png", "preview:1", 1600, 400))
        put(f("vo_ai_png", "app_icon", "png", "preview:3", 1024, 1024))
        put(f("vo_fv_png", "favicon", "png", "preview:3", 512, 512))
    }
}

internal fun brandLogoPackPreviewMockups(): JSONArray = JSONArray().apply {
    put(JSONObject().put("id", "mo_card").put("role", "card").put("format", "png").put("url", "preview:kit").put("width", 1400).put("height", 900))
    put(JSONObject().put("id", "mo_sign").put("role", "signage").put("format", "png").put("url", "preview:ad").put("width", 1600).put("height", 900))
}

private data class PackViewer(val title: String, val files: List<BrandPackFile>, val start: Int)

/**
 * «نسخ الشعار» + «على المنتجات» rows for one finished job. [onReload] re-fetches the job after
 * a successful pack build so the rest of the result (files, ZIP) stays in sync.
 */
@Composable
internal fun BrandLogoPackSection(job: JSONObject, onReload: (() -> Unit)? = null) {
    val jobId = packText(job, "id")
    val fixture = PreviewFlags.preview && PreviewFlags.sub == "gallery" &&
        (job.optJSONArray("variations")?.length() ?: 0) > 0
    if (!fixture && !(BrandLogoPackFlags.on && BrandLogoPackFlags.routeOk)) return

    var local by remember(jobId) { mutableStateOf<JSONObject?>(null) }
    val localJson = local
    val localHasPack = localJson != null &&
        ((localJson.optJSONArray("variations")?.length() ?: 0) > 0 ||
            (localJson.optJSONArray("mockups")?.length() ?: 0) > 0 ||
            packText(localJson, "logo_pack_zip_url").isNotBlank())
    val src = if (localHasPack) localJson!! else job
    val varSig = src.optJSONArray("variations")?.toString()?.hashCode() ?: 0
    val mockSig = src.optJSONArray("mockups")?.toString()?.hashCode() ?: 0
    val variations = remember(varSig, src.optString("status")) { runCatching { parseBrandPackVariations(src) }.getOrDefault(emptyList()) }
    val mockups = remember(mockSig, src.optString("status")) { runCatching { parseBrandPackMockups(src) }.getOrDefault(emptyList()) }
    val dedicatedZip = brandPackMediaUrl(packText(src, "logo_pack_zip_url"))
    var busy by remember(jobId) { mutableStateOf(false) }
    var done by remember(jobId) { mutableStateOf(false) }
    var err by remember(jobId) { mutableStateOf<String?>(null) }
    var viewer by remember { mutableStateOf<PackViewer?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    val finished = src.optString("status") == "done"
    val needPack = variations.isEmpty() && mockups.isEmpty() && dedicatedZip == null
    val requestable = finished && needPack && !fixture && brandPackJobKindOk(src)
    if (variations.isEmpty() && mockups.isEmpty() && dedicatedZip == null && !requestable) return

    val onDark = LocalOnDarkBubble.current
    val titleColor = if (onDark) Color.White.copy(alpha = .74f) else W.muted
    val cardBg = if (onDark) Color.White.copy(alpha = .07f) else W.elevated
    val cardLine = if (onDark) Color.White.copy(alpha = .18f) else W.line
    val ink = if (onDark) Color.White else W.ink
    val sub = if (onDark) Color.White.copy(alpha = .62f) else W.icon
    val bundle = normalizeMediaUrl(job.optString("bundle_zip_url"))
    val showZip = dedicatedZip != null && dedicatedZip != bundle

    fun openViewer(v: BrandPackVariation, start: Int) = run {
        viewer = PackViewer(brandPackVariationLabel(v.role), v.files, start.coerceIn(0, (v.files.size - 1).coerceAtLeast(0)))
    }

    Column(Modifier.fillMaxWidth().padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (variations.isNotEmpty()) {
            Text(bp("نسخ الشعار", "Logo variations"), Modifier.padding(bottom = 2.dp), color = titleColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(variations, key = { it.key }) { v ->
                    VariationCard(v, cardBg, cardLine, ink, sub, onOpen = { f, i -> openViewer(v, i) }, onDownload = { f -> packDownload(ctx, f, "naje-logo-" + v.role) })
                }
            }
        }
        if (mockups.isNotEmpty()) {
            Text(bp("على المنتجات", "On products"), Modifier.padding(top = if (variations.isNotEmpty()) 2.dp else 0.dp, bottom = 2.dp), color = titleColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(mockups, key = { it.key }) { m ->
                    MockupCard(m, cardBg, cardLine, ink, sub,
                        onOpen = { viewer = PackViewer(brandPackMockupLabel(m.role), listOf(m.file()), 0) },
                        onDownload = { packDownload(ctx, m.file(), "naje-mockup-" + m.role) })
                }
            }
        }
        if (requestable) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cardBg).border(1.dp, cardLine, RoundedCornerShape(14.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(bp("جهّز باقة الشعار", "Prepare the logo pack"), color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(bp("نسخ جاهزة ومووك أب بملفات منفصلة.", "Ready variations and mockups as separate files."), Modifier.padding(top = 2.dp), color = sub, fontSize = 11.sp, lineHeight = 16.sp)
                    err?.let { Text(it, Modifier.padding(top = 3.dp), color = W.rose, fontSize = 11.sp) }
                }
                Spacer(Modifier.width(10.dp))
                WPill(
                    when { busy -> bp("عم نجهّز…", "Preparing…"); done -> bp("تم الطلب", "Requested"); else -> bp("جهّز الباقة", "Prepare") },
                    primary = !done, modifier = Modifier.height(36.dp),
                ) {
                    if (busy || done) return@WPill
                    val id = packText(src, "id")
                    // Same charset as kit ids; also rejects the literal "null" from JSON null.
                    if (!brandKitIdOk(id)) return@WPill
                    val kitId = packText(src, "kit_id", "kitId").takeIf { brandKitIdOk(it) }
                    // Set synchronously (before launch): a second tap in the same frame must see busy == true.
                    busy = true; err = null
                    scope.launch {
                        try {
                            val r = Backend.v1(if (kitId != null) "/brand/kits/$kitId/logo-pack" else "/brand/jobs/$id/logo-pack", JSONObject())
                            val pack = r.optJSONObject("job") ?: r.optJSONObject("data") ?: r
                            val merged = JSONObject(src.toString())
                            (pack.opt("variations") as? JSONArray)?.let { merged.put("variations", it) }
                            (pack.opt("mockups") as? JSONArray)?.let { merged.put("mockups", it) }
                            packText(pack, "logo_pack_zip_url").takeIf { it.isNotBlank() }?.let { merged.put("logo_pack_zip_url", it) }
                            local = merged
                            done = true
                            onReload?.invoke()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: ApiError) {
                            // Per job/kit: a 404 means this item is gone, not the
                            // route. Only 405/501 hides the logo-pack feature.
                            if (brandRouteGone(e)) BrandLogoPackFlags.hideRoute()
                            else err = brandKitSafeError(e, "الشغل غير موجود أو انتهت صلاحيته.", "This job is gone or expired.")
                        } catch (e: Exception) {
                            err = brandKitSafeError(e, "ما قدرنا نجهّز الباقة. جرّب كمان مرة.", "Couldn't prepare the pack. Try again.")
                        } finally {
                            busy = false
                        }
                    }
                }
            }
        }
        if (showZip) Row(Modifier.fillMaxWidth()) {
            WPill(bp("تحميل باقة الشعار (ZIP)", "Download logo pack (ZIP)"), primary = false, modifier = Modifier.height(36.dp)) {
                dedicatedZip?.let { brandDownload(ctx, it, "naje-logo-pack.zip") }
            }
        }
    }
    viewer?.let { v -> PackViewerDialog(v, onClose = { viewer = null }) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VariationCard(
    v: BrandPackVariation,
    cardBg: Color,
    cardLine: Color,
    ink: Color,
    sub: Color,
    onOpen: (BrandPackFile, Int) -> Unit,
    onDownload: (BrandPackFile) -> Unit,
) {
    var selected by remember(v.key, v.files.size) { mutableIntStateOf(0) }
    val thumb = v.files.firstOrNull { raster(it.format) } ?: v.files.firstOrNull() ?: return
    val current = v.files.getOrNull(selected) ?: thumb
    Column(Modifier.width(138.dp)) {
        Box(
            Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(12.dp)).background(cardBg)
                .border(1.dp, cardLine, RoundedCornerShape(12.dp))
                .combinedClickable(onClick = { onOpen(current, selected) }, onLongClick = { onDownload(current) }),
        ) {
            PackThumb(thumb, Modifier.fillMaxSize().padding(8.dp), checker = true)
            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = .38f))
                .clickable { onDownload(current) }.semantics { contentDescription = bp("تنزيل النسخة", "Download this version") }, contentAlignment = Alignment.Center) {
                Icon(LuDownload, null, Modifier.size(14.dp), tint = Color.White)
            }
        }
        Text(brandPackVariationLabel(v.role), Modifier.padding(top = 5.dp), color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (v.files.size > 1) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            v.files.forEachIndexed { i, f ->
                val on = i == selected
                Text(
                    f.format.uppercase(),
                    Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) Color.White else Color.White.copy(alpha = .06f))
                        .border(1.dp, if (on) Color.White else Color.White.copy(alpha = .22f), RoundedCornerShape(6.dp))
                        .clickable { selected = i }.padding(horizontal = 5.dp, vertical = 2.dp),
                    color = if (on) Color(0xFF18181B) else sub, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MockupCard(
    m: BrandPackMockup,
    cardBg: Color,
    cardLine: Color,
    ink: Color,
    sub: Color,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
) {
    Column(Modifier.width(196.dp)) {
        Box(
            Modifier.fillMaxWidth().height(124.dp).clip(RoundedCornerShape(12.dp)).background(cardBg)
                .border(1.dp, cardLine, RoundedCornerShape(12.dp))
                .combinedClickable(onClick = onOpen, onLongClick = onDownload),
        ) {
            PackThumb(m.file(), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = .38f))
                .clickable { onDownload() }.semantics { contentDescription = bp("تنزيل الصورة", "Download the image") }, contentAlignment = Alignment.Center) {
                Icon(LuDownload, null, Modifier.size(14.dp), tint = Color.White)
            }
        }
        Text(brandPackMockupLabel(m.role), Modifier.padding(top = 5.dp), color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(bp("معاينة · مو قابلة للتعديل", "Preview · not editable"), color = sub, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PackThumb(file: BrandPackFile, modifier: Modifier, contentScale: ContentScale = ContentScale.Fit, checker: Boolean = false) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (checker) PackChecker(Modifier.fillMaxSize())
        when {
            file.url.startsWith("preview:") -> PreviewArt(file.url.removePrefix("preview:"), Modifier.fillMaxSize())
            raster(file.format) -> coil.compose.SubcomposeAsyncImage(
                model = imageModel(file.url),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = W.muted) } },
                error = { PackFormatBadge(file.format) },
            )
            else -> PackFormatBadge(file.format)
        }
    }
}

@Composable
private fun PackFormatBadge(format: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(LuFileText, null, Modifier.size(22.dp), tint = W.muted)
        Text(format.uppercase().ifBlank { "FILE" }, Modifier.padding(top = 3.dp), color = W.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PackChecker(modifier: Modifier) {
    Canvas(modifier.background(Color(0xFFF7F7F8))) {
        val cell = 9.dp.toPx()
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else cell
            while (x < size.width) {
                drawRect(Color(0xFFE7E7EA), Offset(x, y), Size(cell, cell))
                x += cell * 2
            }
            y += cell
            row++
        }
    }
}

@Composable
private fun PackViewerDialog(v: PackViewer, onClose: () -> Unit) {
    var selected by remember(v.title, v.files.map { it.url }) { mutableIntStateOf(v.start.coerceIn(0, (v.files.size - 1).coerceAtLeast(0))) }
    val file = v.files.getOrNull(selected) ?: v.files.firstOrNull() ?: return
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(if (IsDark) Color.Black else Color(0xFF09090B)).padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(v.title, Modifier.weight(1f), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                WIconBtn(LuX, bp("إغلاق", "Close"), size = 34.dp, glyph = 18.dp, tint = Color.White) { onClose() }
            }
            if (v.files.size > 1) Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                v.files.forEachIndexed { i, f ->
                    val on = i == selected
                    Text(
                        f.format.uppercase(),
                        Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) Color.White else Color.White.copy(alpha = .1f))
                            .border(1.dp, if (on) Color.White else Color.White.copy(alpha = .28f), RoundedCornerShape(8.dp))
                            .clickable { selected = i }.padding(horizontal = 10.dp, vertical = 5.dp),
                        color = if (on) Color(0xFF18181B) else Color(0xFFD4D4D8), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF151515)).padding(12.dp),
                contentAlignment = Alignment.Center,
            ) { PackThumb(file, Modifier.fillMaxSize(), checker = true) }
            WPill(bp("تنزيل", "Download"), primary = true, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(44.dp)) {
                packDownload(ctx, file, "naje-logo")
            }
        }
    }
}
