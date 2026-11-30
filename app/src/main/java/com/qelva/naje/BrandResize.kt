package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Brand studio ops (15a3): magic resize, brand check, social pack, brandify.
 *
 * All four surfaces are flat off by default: `brandResize` / `brandCheck` /
 * `brandSocialPack` from config/me (NAJE_BRAND_RESIZE / CHECK / SOCIAL_PACK).
 * Each hides independently when its flag is false or its route 404s.
 * Never touches NAJE_CAPS and never shows a live cost chip.
 */

private fun bz(ar: String, en: String) = if (Lang.en) en else ar

internal object BrandToolFlags {
    var resize by mutableStateOf(false)
    var check by mutableStateOf(false)
    var socialPack by mutableStateOf(false)
    // Brandify has no flag of its own: it rides on brandCheck / brandSocialPack and hides alone on a 404.
    private var brandifyRouteOk by mutableStateOf(true)
    private var loadedFor: String? = null

    private val RESIZE_KEYS = arrayOf("brandResize", "NAJE_BRAND_RESIZE", "brand_resize")
    private val CHECK_KEYS = arrayOf("brandCheck", "NAJE_BRAND_CHECK", "brand_check")
    private val SOCIAL_KEYS = arrayOf("brandSocialPack", "NAJE_BRAND_SOCIAL_PACK", "brand_social_pack")

    suspend fun load() {
        val uid = Backend.uid ?: return
        if (loadedFor == uid) return
        val flags = runCatching { JSONObject(Backend.get("/api/me/flags")) }.getOrNull()
        val me = runCatching { Backend.v1Get("/me") }.getOrNull()
        resize = brandFlagOn(flags, *RESIZE_KEYS) || brandFlagOn(me, *RESIZE_KEYS)
        check = brandFlagOn(flags, *CHECK_KEYS) || brandFlagOn(me, *CHECK_KEYS)
        socialPack = brandFlagOn(flags, *SOCIAL_KEYS) || brandFlagOn(me, *SOCIAL_KEYS)
        loadedFor = uid
    }

    fun resizeVisible(preview: Boolean = false) = preview || (resize && BrandAccess.allowed)
    fun checkVisible(preview: Boolean = false) = preview || (check && BrandAccess.allowed)
    fun socialVisible(preview: Boolean = false) = preview || (socialPack && BrandAccess.allowed)
    fun brandifyVisible(preview: Boolean = false) =
        preview || (brandifyRouteOk && (check || socialPack) && BrandAccess.allowed)

    fun hideResize() { resize = false }
    fun hideCheck() { check = false }
    fun hideSocial() { socialPack = false }
    fun hideBrandify() { brandifyRouteOk = false }

    internal fun resetForTest() {
        resize = false; check = false; socialPack = false; brandifyRouteOk = true; loadedFor = null
    }
}

// ───────────────────────── Destinations (small local copy) ─────────────────────────
// Mirrors the well-known ids/sizes of the server destination table. The server stays
// the size source of truth; these numbers only label the picker and size the previews.

internal data class BrandDestination(val id: String, val ar: String, val en: String, val width: Int, val height: Int) {
    val label get() = if (Lang.en) en else ar
    val dimension get() = if (width > 0 && height > 0) "$width×$height" else ""
}

internal val BRAND_CORE_DESTINATIONS = listOf(
    BrandDestination("instagram_post_portrait", "منشور إنستغرام عمودي ٤:٥", "Instagram portrait 4:5", 1080, 1350),
    BrandDestination("instagram_post_square", "منشور إنستغرام مربّع", "Instagram square", 1080, 1080),
    BrandDestination("instagram_story", "قصة", "Story", 1080, 1920),
    BrandDestination("facebook_post", "منشور فيسبوك", "Facebook post", 1200, 630),
    BrandDestination("x_post", "منشور X", "X post", 1600, 900),
    BrandDestination("linkedin_post", "منشور لينكدإن", "LinkedIn post", 1200, 627),
    BrandDestination("youtube_thumbnail", "صورة يوتيوب المصغّرة", "YouTube thumbnail", 1280, 720),
    BrandDestination("og_image", "معاينة الرابط (OG)", "Open Graph image", 1200, 630),
)

internal fun brandDestinationById(id: String?): BrandDestination? {
    val k = id?.trim()?.lowercase().orEmpty()
    if (k.isEmpty()) return null
    return BRAND_CORE_DESTINATIONS.firstOrNull { it.id == k }
}

private fun unknownDestination(id: String): BrandDestination =
    BrandDestination(id, id.replace('_', ' '), id.replace('_', ' '), 0, 0)

/** Core destinations plus every destination the job already used (strings or objects). */
internal fun brandJobDestinations(job: JSONObject?): List<BrandDestination> {
    val out = LinkedHashMap<String, BrandDestination>()
    BRAND_CORE_DESTINATIONS.forEach { out[it.id] = it }
    val arr = job?.optJSONArray("destinations") ?: return out.values.toList()
    for (i in 0 until arr.length()) {
        when (val v = arr.opt(i)) {
            is String -> {
                val id = v.trim().lowercase()
                if (id.isNotBlank() && !out.containsKey(id)) out[id] = unknownDestination(id)
            }
            is JSONObject -> {
                val id = v.optString("id").ifBlank { v.optString("destination") }.trim().lowercase()
                if (id.isBlank() || id == "null") continue
                val known = brandDestinationById(id)
                val w = v.optInt("width", known?.width ?: 0)
                val h = v.optInt("height", known?.height ?: 0)
                val ar = v.optString("label_ar").ifBlank { v.optString("label") }.takeIf { it.isNotBlank() && it != "null" }
                val en = v.optString("label_en").takeIf { it.isNotBlank() && it != "null" }
                out[id] = known ?: BrandDestination(id, ar ?: id.replace('_', ' '), en ?: ar ?: id.replace('_', ' '), w, h)
            }
        }
    }
    return out.values.toList()
}

internal fun brandJobDestinationIds(job: JSONObject?): Set<String> {
    val out = LinkedHashSet<String>()
    val arr = job?.optJSONArray("destinations") ?: return out
    for (i in 0 until arr.length()) {
        val id = when (val v = arr.opt(i)) {
            is String -> v
            is JSONObject -> v.optString("id").ifBlank { v.optString("destination") }
            else -> ""
        }
        if (id.isNotBlank() && id != "null") out += id.trim().lowercase()
    }
    return out
}

internal fun brandPieceName(j: JSONObject): String {
    val fromPieces = j.optJSONArray("pieces")?.optJSONObject(0)?.let { it.optString("name").ifBlank { it.optString("label") } }
    val fromItems = j.optJSONArray("items")?.optJSONObject(0)?.optString("label")
    val picked = (fromPieces ?: fromItems).orEmpty()
    if (picked.isNotBlank() && picked != "null") return picked.take(80)
    return j.optString("kind").ifBlank { "design" }.take(80)
}

// ───────────────────────── Resize model + fixtures ─────────────────────────

internal data class BrandResizeItem(
    val destination: String,
    val labelAr: String,
    val labelEn: String,
    val width: Int,
    val height: Int,
    val url: String,
    val format: String,
) {
    val label get() = if (Lang.en && labelEn.isNotBlank()) labelEn else labelAr
    val aspect get() = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else null
    val dimension get() = if (width > 0 && height > 0) "$width×$height" else ""
}

internal fun brandResizePreviewItems(): List<BrandResizeItem> {
    fun d(id: String, url: String): BrandResizeItem {
        val spec = brandDestinationById(id) ?: unknownDestination(id)
        return BrandResizeItem(spec.id, spec.ar, spec.en, spec.width, spec.height, url, "png")
    }
    return listOf(
        d("instagram_story", "preview:kit"),
        d("instagram_post_square", "preview:1"),
        d("youtube_thumbnail", "preview:ad"),
        d("og_image", "preview:3"),
    )
}

private fun firstText(o: JSONObject, vararg keys: String): String =
    keys.firstNotNullOfOrNull { k ->
        o.optString(k).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }.orEmpty()

internal fun parseBrandResizeItems(j: JSONObject?): List<BrandResizeItem> {
    if (j == null) return emptyList()
    fun arrOf(o: JSONObject): JSONArray? = o.optJSONArray("items") ?: o.optJSONArray("data")
        ?: o.optJSONArray("outputs") ?: o.optJSONArray("results") ?: o.optJSONArray("files")
    val nested = j.optJSONObject("job")?.takeIf { it.length() > 0 }
        ?: j.optJSONObject("result")?.takeIf { it.length() > 0 }
    val arr = arrOf(j) ?: nested?.let { arrOf(it) } ?: return emptyList()
    val out = ArrayList<BrandResizeItem>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = firstText(o, "destination", "id").trim().lowercase()
        if (id.isBlank()) continue
        val rawUrl = firstText(o, "url", "media_url", "mediaUrl", "image_url", "imageUrl", "preview_url")
        if (rawUrl.isBlank()) continue
        val url = normalizeMediaUrl(rawUrl)
        if (url.isBlank()) continue
        val known = brandDestinationById(id)
        val w = o.optInt("width", known?.width ?: 0).takeIf { it > 0 } ?: (known?.width ?: 0)
        val h = o.optInt("height", known?.height ?: 0).takeIf { it > 0 } ?: (known?.height ?: 0)
        val ar = firstText(o, "label_ar", "label").ifBlank { known?.ar ?: id.replace('_', ' ') }
        val en = firstText(o, "label_en").ifBlank { known?.en ?: ar }
        val fmt = firstText(o, "format").ifBlank { url.substringBefore('?').substringAfterLast('.', "png") }.lowercase().ifBlank { "png" }
        out += BrandResizeItem(id, ar, en, w, h, url, fmt)
    }
    return out
}

private fun brandResizeFileName(it: BrandResizeItem, index: Int): String {
    val base = it.destination.replace(Regex("[^a-z0-9_-]+"), "-").trim('-').ifBlank { "brand-size-${index + 1}" }
    val ext = it.format.ifBlank { "png" }
    return if (it.dimension.isBlank()) "$base.$ext" else "$base-${it.width}x${it.height}.$ext"
}

private data class BrandResizeRun(val items: List<BrandResizeItem>, val jobId: String?)

private suspend fun brandResizeRequest(jobId: String, pieceName: String, ids: List<String>): BrandResizeRun {
    val body = JSONObject().put("job_id", jobId).put("piece_name", pieceName)
        .put("destinations", JSONArray(ids))
    BrandApply.chipKit?.id?.takeIf { it.isNotBlank() }?.let { body.put("kit_id", it) }
    val res = Backend.v1("/brand/resize", body)
    var items = parseBrandResizeItems(res)
    val child = firstText(res, "job_id", "id").ifBlank { res.optJSONObject("job")?.optString("id").orEmpty() }
        .takeIf { it.isNotBlank() && it != "null" }
    if (items.isEmpty() && child != null) {
        var tries = 0
        while (tries++ < 24) {
            delay(2500)
            val j = runCatching { Backend.v1Get("/brand/jobs/$child") }.getOrNull() ?: break
            items = parseBrandResizeItems(j)
            if (items.isNotEmpty()) break
            if (j.optString("status") in setOf("done", "failed", "error", "cancelled")) break
        }
    }
    return BrandResizeRun(items, child)
}

// ───────────────────────── Shared result tool chip ─────────────────────────

@Composable
internal fun BrandToolChip(icon: ImageVector, label: String, onClick: () -> Unit) =
    Row(
        Modifier.height(30.dp).clip(RoundedCornerShape(10.dp)).background(W.elevated)
            .border(1.dp, W.line.copy(alpha = .9f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = W.zinc700)
        Text(label, Modifier.padding(start = 6.dp), color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }

/** One row of the 15a3 actions on a finished Brand result. Emits nothing when all flags are off. */
@Composable
internal fun BrandResultToolRow(
    j: JSONObject,
    preview: Boolean,
    onTrack: ((String) -> Unit)?,
    onFix: ((String) -> Unit)?,
) {
    val resize = BrandToolFlags.resizeVisible(preview)
    val check = BrandToolFlags.checkVisible(preview)
    val social = BrandToolFlags.socialVisible(preview)
    val brandify = BrandToolFlags.brandifyVisible(preview) && BrandKitFlags.kits
    if (!resize && !check && !social && !brandify) return
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (resize) BrandResizeChip(j, preview, onTrack)
        if (check) BrandCheckChip(j, preview, onTrack, onFix)
        if (social) BrandSocialPackChip(j, preview)
        if (brandify) BrandifyChip(j, preview, onTrack)
    }
}

// ───────────────────────── Resize UI ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrandResizeChip(j: JSONObject, preview: Boolean, onTrack: ((String) -> Unit)?) {
    if (j.optString("status") != "done") return
    if (j.optString("id").isBlank()) return
    var open by remember(j.optString("id")) { mutableStateOf(preview && PreviewFlags.sub == "resize") }
    BrandToolChip(LuLayoutGrid, bz("مقاسات ثانية", "More sizes")) { open = true }
    if (open) BrandResizeSheet(j, preview, onTrack) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BrandResizeSheet(j: JSONObject, preview: Boolean, onTrack: ((String) -> Unit)?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val jobId = j.optString("id")
    val destinations = remember(jobId) { brandJobDestinations(j) }
    val used = remember(jobId) { brandJobDestinationIds(j) }
    val selected = remember(jobId) { mutableStateListOf<String>() }
    val pieceName = remember(jobId) { brandPieceName(j) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var items by remember(jobId) { mutableStateOf(if (preview && PreviewFlags.sub == "resize") brandResizePreviewItems() else emptyList()) }
    var child by remember(jobId) { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onClose, containerColor = W.canvas) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(bz("مقاسات ثانية", "More sizes"), color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(pieceName, color = W.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)

            if (items.isEmpty()) {
                Text(bz("اختار للمنصات وين بدك تستعمل التصميم:", "Pick the platforms where you'll use it:"), color = W.zinc700, fontSize = 13.sp, lineHeight = 20.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    destinations.forEach { d ->
                        val on = d.id in selected
                        Column(
                            Modifier.clip(RoundedCornerShape(12.dp))
                                .background(if (on) W.ink else W.zinc100)
                                .border(1.dp, if (on) W.ink else W.line, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (on) selected.remove(d.id)
                                    else if (selected.size < 20) selected.add(d.id)
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("brand-resize-dest-${d.id}"),
                        ) {
                            Text(d.label, color = if (on) W.inverse else W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            if (d.dimension.isNotBlank()) Text(
                                d.dimension + if (d.id in used) bz(" · مستعمل", " · used") else "",
                                color = if (on) W.inverse.copy(alpha = .8f) else W.muted, fontSize = 10.sp,
                            )
                        }
                    }
                }
                if (selected.size >= 20) Text(bz("أقصى ٢٠ مقاس بالمرة.", "Up to 20 sizes at a time."), color = W.muted, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WPill(bz("جهّز المقاسات", "Make the sizes"), primary = true, modifier = Modifier.weight(1f).height(42.dp)) {
                        if (busy || selected.isEmpty()) return@WPill
                        busy = true; err = null
                        scope.launch {
                            try {
                                val run = brandResizeRequest(jobId, pieceName, selected.toList())
                                items = run.items
                                child = run.jobId
                                if (run.items.isEmpty()) err = bz("ما رجعت مقاسات. جرّب مرة ثانية.", "No sizes came back. Try again.")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: ApiError) {
                                if (e.code == 404 || e.code == 405 || e.code == 501) { BrandToolFlags.hideResize(); onClose() }
                                else err = brandKitSafeError(e, "ما قدرنا نغيّر المقاس.", "Couldn't resize.")
                            } catch (e: Exception) {
                                err = brandKitSafeError(e, "ما قدرنا نغيّر المقاس.", "Couldn't resize.")
                            } finally {
                                busy = false
                            }
                        }
                    }
                    if (selected.isNotEmpty()) WPill(bz("امسح", "Clear"), primary = false, modifier = Modifier.height(42.dp)) {
                        if (!busy) selected.clear()
                    }
                }
            }

            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = W.muted)
                Text(bz("عم نجهّز المقاسات…", "Preparing the sizes…"), Modifier.padding(start = 8.dp), color = W.muted, fontSize = 12.sp)
            }
            err?.let { Text(it, color = W.rose, fontSize = 12.sp, lineHeight = 18.sp) }

            if (items.isNotEmpty()) {
                Text(bz("المقاسات الجاهزة", "Your sizes"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                items.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEachIndexed { idx, it ->
                            BrandResizeCard(it, Modifier.weight(1f)) {
                                brandDownload(ctx, it.url, brandResizeFileName(it, idx))
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    child?.let { cid ->
                        onTrack?.let { track ->
                            WPill(bz("افتح الطلب", "Open the job"), primary = true, modifier = Modifier.weight(1f).height(40.dp)) {
                                track(cid); onClose()
                            }
                        }
                    }
                    WPill(bz("مقاسات ثانية", "More sizes"), primary = false, modifier = Modifier.weight(1f).height(40.dp)) {
                        if (!busy) { items = emptyList(); child = null; err = null }
                    }
                }
                Text(bz("كل مقاس بالحجم الدقيق للمنصة، وبتقدر تنزّله من الزر.", "Each size is exact for its platform; download it with the button."), color = W.muted, fontSize = 11.sp, lineHeight = 17.sp)
            }
        }
    }
}

@Composable
private fun BrandResizeCard(it: BrandResizeItem, modifier: Modifier = Modifier, onDownload: () -> Unit) {
    Column(modifier.najeEmptyCard(12.dp).padding(8.dp).testTag("brand-resize-${it.destination}")) {
        BrandPic(it.url, it.aspect, Modifier.fillMaxWidth())
        Text(it.label, Modifier.padding(top = 6.dp), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(it.dimension, Modifier.weight(1f), color = W.muted, fontSize = 11.sp)
            WIconBtn(LuDownload, bz("تنزيل المقاس", "Download size"), size = 30.dp, glyph = 16.dp) { onDownload() }
        }
    }
}
