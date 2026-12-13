package com.qelva.naje

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/**
 * Image/video composer controls, ported 1:1 from the web (NajeModelTierSelector.tsx, NajeImageQualitySelector.tsx,
 * chat/NajeVideoCardsToolbar.tsx, Chat.tsx cost estimate, hooks/usePricingConfig.ts defaults). Underlying model names
 * that the web hints carry (e.g. "(nano-banana-2)", "veo-3.1-lite") are intentionally dropped.
 */
private fun L(ar: String, en: String) = if (Lang.en) en else ar

object UserTier { var rank by mutableStateOf(0); var known by mutableStateOf(false)
    suspend fun load() { val u = Backend.uid ?: return; runCatching { val d = Backend.fsGet("users", u); rank = d.optInt("highestPurchasedTier", 0)
        d.optJSONArray("specialistPlans")?.let { a -> BrandAccess.specialist = (0 until a.length()).map { a.optString(it) } } }; known = true } }
val TIER_NAME = mapOf(1 to "Naje Lite", 2 to "Naje Core", 3 to "Naje Pro", 4 to "Naje Ultra")
/** image: standard→Lite(1), hd 2K→Core(2), ultra 4K→Pro(3). video: 720p→1, 1080p→2, 4k→3; seconds: ≤10→1, ≤20→2, ≤30→3, 40→4 */
fun needImage(q: String) = when (q) { "ultra" -> 3; "hd" -> 2; else -> 0 }
fun needVideo(sec: Int, res: String) = maxOf(when (res) { "4k" -> 3; "1080p" -> 2; else -> 0 }, when { sec > 30 -> 4; sec > 20 -> 3; sec > 10 -> 2; else -> 0 })
fun locked(need: Int) = need > 0 && need > UserTier.rank

object GenPricing {
    var cfg by mutableStateOf<JSONObject?>(null); private var loading = false
    /** Metering v3: estimates from the server's own meter formulas (GET /api/pricing/estimate). Chips show these, marked "≈". */
    var est by mutableStateOf<JSONObject?>(null)
    suspend fun load() { if (!UserTier.known) UserTier.load(); if (cfg != null && est != null || loading) return; loading = true
        runCatching { est = JSONObject(Backend.get("/api/pricing/estimate")) }
        runCatching { if (cfg == null) cfg = JSONObject(Backend.get("/api/pricing/current")) }; loading = false }
    private val sizeOf = mapOf("std" to "1k", "hd" to "2k", "ultra" to "4k")
    private fun estImage(m: String, size: String): Double? = est?.optJSONObject("image")?.optJSONObject(m)?.optDouble(size)?.takeIf { !it.isNaN() }
    private fun estVideo(fam: String, res: String): Double? = est?.optJSONObject("video")?.optJSONObject(fam)?.optDouble(res)?.takeIf { !it.isNaN() }
    private fun d(sec: String, k: String, def: Double) = cfg?.optJSONObject(sec)?.optDouble(k, def)?.takeIf { !it.isNaN() } ?: def
    private fun dd(sec: String, o: String, k: String, def: Double) = cfg?.optJSONObject(sec)?.optJSONObject(o)?.optDouble(k, def)?.takeIf { !it.isNaN() } ?: def
    // PRICING.md §3 (Oct 2026). Server values in /api/pricing/current override these defaults.
    fun imageBase(m: String) = estImage(m, "1k") ?: when (m) { "lite" -> d("image", "liteBase", 1.5); "nova" -> d("image", "proBase", 6.0); else -> d("image", "base", 1.0) }
    /** Points for one image: Lite 1K 1.5 · Imagine 1K/2K/4K 1/1.5/3.5 · Pro 1K–2K 6, 4K 10. */
    fun imagePoints(m: String, q: String) = if (est != null && estImage(m, "1k") != null) estImage(m, if (m == "lite") "1k" else sizeOf[if (q == "hd" || q == "ultra") q else "std"] ?: "1k") ?: imageBase(m) else when (m) {
        "lite" -> imageBase("lite")
        "nova" -> if (q == "ultra") d("image", "pro4k", 10.0) else imageBase("nova")
        else -> when (q) { "hd" -> imageBase("spectra") * dd("image", "qualityMultiplier", "hd", 1.5); "ultra" -> imageBase("spectra") * dd("image", "qualityMultiplier", "ultra", 3.5); else -> imageBase("spectra") } }
    fun image(st: GenSettings, imgs: Int) = imagePoints(st.imageModel, st.imageQuality) + minOf(imgs, 3) * (est?.optJSONObject("imageRefAddon")?.optDouble(st.imageModel)?.takeIf { !it.isNaN() } ?: d("image", "imageAddon", .1))
    /** Points per second. Video Lite: 720p 2, 1080p 3.5. Core/Pro/Ultra engines: 360p 1.5, 720p 4, 1080p 6, 4K 12. */
    fun videoPerSecond(model: String, res: String): Double = estVideo(if (model == "veo") "veo" else "omni", if (model == "veo" && res != "1080p") "720p" else res) ?: legacyVideoPerSecond(model, res)
    private fun legacyVideoPerSecond(model: String, res: String) = if (model == "veo") (if (res == "1080p") dd("video", "lite", "1080p", 3.5) else dd("video", "lite", "720p", 2.0))
        else when (res) { "360p" -> dd("video", "omni", "360p", 1.5); "1080p" -> dd("video", "omni", "1080p", 6.0); "4k" -> dd("video", "omni", "4k", 12.0); else -> dd("video", "omni", "720p", 4.0) }
    fun video(st: GenSettings, imgs: Int): Double { val long = st.videoModel == "veo-pro" || st.videoModel == "veo-ultra"
        val sec = st.videoDur.toDoubleOrNull() ?: if (st.videoModel == "veo") 4.0 else if (long) 10.0 else 5.0
        return sec * videoPerSecond(st.videoModel, st.videoRes) + minOf(imgs, 3) * d("video", "imageAddon", .1) }
    /** Prices show only once the server config is in (preview shows sample config); the defaults below are for estimates, never for display. */
    val live get() = cfg != null || est != null || PreviewFlags.preview
    fun fmtPer(v: Double) = fmt(v).ifBlank { null }?.let { it + if (Lang.en) "/s" else "/ث" }.orEmpty()
    fun fmt(v: Double): String { if (!live) return ""; val r = Math.round(v * 100) / 100.0; val ap = if (est != null) "≈ " else ""; val n = if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
        return ap + if (Lang.en) "$n ${if (r == 1.0) "point" else "points"}" else "$n " + when { r == 1.0 -> "نقطة"; r % 1.0 == 0.0 && r in 2.0..10.0 -> "نقاط"; else -> "نقطة" } }
}

/** "from N pts/s" at 720p for a video engine. */
private fun pts(v: Double): String {
    val r = Math.round(v * 100) / 100.0
    val n = if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
    return if (Lang.en) "$n pt" else "$n نقطة"
}

data class GenModel(val id: String, val name: String, val desc: String, val badges: List<String>, val icon: ImageVector)
val IMAGE_GEN_MODELS get() = listOf(
    GenModel("lite", "Naje Image Lite", L("فائق السرعة (1K)", "Ultra Fast (1K)"), listOf(pts(GenPricing.imageBase("lite"))), Icons.Outlined.Bolt),
    GenModel("spectra", "Naje Image Spectra", L("المتوازن الافتراضي", "Balanced (Default)"), listOf(pts(GenPricing.imageBase("spectra"))), Icons.Outlined.AutoAwesome),
    GenModel("nova", "Naje Image Pro", L("أقصى دقة سينمائية", "Pro Cinematic Fidelity"), listOf(pts(GenPricing.imageBase("nova"))), Icons.Outlined.Diamond))
val VIDEO_GEN_MODELS get() = listOf(
    GenModel("veo", "Naje Video Lite", L("فائق السرعة · دقة 720p (4، 6، 8 ثوانٍ)", "Ultra Fast · 720p (4, 6, 8s)"), emptyList(), Icons.Outlined.PlayCircleOutline),
    GenModel("core", "Naje Video Core", L("المتوازن الافتراضي · حتى 10 ثوانٍ", "Balanced · Up to 10s"), emptyList(), Icons.Outlined.HighQuality),
    GenModel("veo-pro", "Naje Video Pro", L("احترافي سينمائي · 10، 20، 30 ثانية", "Pro Cinematic · 10, 20, 30s"), emptyList(), Icons.Outlined.Videocam),
    GenModel("veo-ultra", "Naje Video Ultra", L("أقصى وضوح ومدى · 40 ثانية كاملة", "Maximum Length · Full 40s"), emptyList(), Icons.Outlined.Stars))

/** NajeVideoCardsToolbar rules */
fun videoResFor(m: String) = if (m == "veo") listOf("720p" to "720p HD") else listOf("720p" to "720p HD", "1080p" to "1080p Full HD", "4k" to "4K Ultra HD", "360p" to "360p SD")
/** Native clip lengths, matching the website selectors. Locks follow needVideo. */
fun videoDursFor(m: String) = when (m) { "veo" -> listOf("4", "6", "8", "11", "13", "15"); "core" -> (3..15).map { "$it" }; "veo-pro" -> listOf("10", "20", "30"); "veo-ultra" -> listOf("40"); else -> listOf("5", "10") }
fun normalizeVideo(st: GenSettings) {
    if (st.videoModel == "veo") st.videoRes = "720p"
    if (st.videoDur !in videoDursFor(st.videoModel)) st.videoDur = when (st.videoModel) { "veo" -> "4"; "core" -> "5"; "veo-pro" -> "10"; "veo-ultra" -> "40"; else -> "5" }
    if (st.videoAspect !in listOf("16:9", "9:16")) st.videoAspect = "16:9"
}
val IMAGE_ASPECT_IDS = listOf("1:1", "16:9", "9:16", "4:3", "3:4", "21:9", "4:5", "5:4")
/** Mirrors server VIDEO_TIER_LIMITS: Lite 10s/720p · Core 20s/1080p · Pro 30s/4K · Ultra 40s/4K */
fun tierForVideo(sec: Int, res: String): String? = when { sec > 30 -> "Naje Ultra"; sec > 20 || res == "4k" -> "Naje Pro"; sec > 10 || res == "1080p" -> "Naje Core"; else -> null }
fun durLabel(s: String) = if (Lang.en) "$s s" else "$s " + (if ((s.toIntOrNull() ?: 0) in 3..10) "ثوانٍ" else "ثانية")

/** Composer toolbar chips (site order): quality · model · aspect. Duration lives in the quality sheet for video. */
fun genChips(type: String, st: GenSettings): List<Pair<String, String>> = when (type) {
    "image" -> listOf(
        "quality" to (if (st.imageQuality == "hd" && st.imageModel != "lite") "2K HD" else "1K"),
        "model" to when (st.imageModel) { "lite" -> "Lite"; "nova" -> "Pro"; else -> "Spectra" },
        "aspect" to st.aspect)
    "video" -> listOf(
        "aspect" to st.videoAspect,
        "duration" to (st.videoDur + if (Lang.en) "s" else "ث"),
        "quality" to (if (st.videoModel == "veo") "720p" else st.videoRes),
        "model" to VIDEO_GEN_MODELS.first { it.id == st.videoModel }.name)
    "voice" -> listOf(
        "voice" to ("Naje Voice " + (if (st.voiceTier == "pro") "Pro" else "Core") + " (" + (if (st.voiceMode == "dual") L("صوتان", "Two voices") else (VOICES.firstOrNull { it.id == st.voice }?.ar ?: st.voice)) + ")"))
    else -> emptyList() }

/** Anchored above the composer, like the site: a floating card that grows up from the chip row. */
internal class AboveAnchor(val gap: Int) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize, layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize) =
        androidx.compose.ui.unit.IntOffset(anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2, (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(0)) }

@Composable fun GenPopover(kind: String, type: String, st: GenSettings, dismiss: () -> Unit) = androidx.compose.ui.window.Popup(popupPositionProvider = AboveAnchor(with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.roundToPx() }), onDismissRequest = dismiss, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
    val img = type == "image"
    val wide = kind == "aspect" || kind == "model" || kind == "voice" || kind == "duration" || (kind == "quality" && img)
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }; val calm = reducedMotion(); LaunchedEffect(Unit) { if (calm) shown.snapTo(1f) else shown.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .86f, stiffness = 420f)) }
    Surface(Modifier.then(if (wide) Modifier.fillMaxWidth(.92f) else Modifier.width(270.dp)).heightIn(max = 460.dp).graphicsLayerCompat(shown.value.coerceIn(0f, 1f), .96f + .04f * shown.value), shape = RoundedCornerShape(16.dp), color = if (IsDark) androidx.compose.ui.graphics.Color(0xFF12141C) else androidx.compose.ui.graphics.Color.White, border = BorderStroke(1.dp, if (IsDark) androidx.compose.ui.graphics.Color(0xFF27272A) else androidx.compose.ui.graphics.Color(0xE6E4E4E7)), shadowElevation = if (IsDark) 0.dp else 16.dp) {
        GenPanelContent(kind, type, st, dismiss)
    }
}

/** Website settings boxes (Image/Video/Voice settings panels): labeled selects, not a chip wall. */
@Composable fun MediaDock(type: String, st: GenSettings) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFFF4F4F5).copy(alpha = if (IsDark) 0.06f else 1f) else androidx.compose.ui.graphics.Color(0xFFF4F4F5)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (type) {
            "image" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        DockBox(L("النموذج", "Model"), IMAGE_GEN_MODELS.first { it.id == st.imageModel }.name, IMAGE_GEN_MODELS.map { it.id to it.name }) { id -> st.imageModel = id; if (id == "lite") st.imageQuality = "standard" }
                    }
                    Box(Modifier.weight(1f)) {
                        val qs = when (st.imageModel) { "lite" -> listOf("standard" to "Standard 1K (x1.0)"); "nova" -> listOf("standard" to "Standard 1K (x1.0)", "hd" to "HD 2K (x1.5)", "ultra" to "Ultra 4K"); else -> listOf("standard" to "Standard 1K (x1.0)", "hd" to "HD 2K (x1.5)") }
                        DockBox(L("الجودة", "Quality"), qs.firstOrNull { it.first == st.imageQuality }?.second ?: st.imageQuality, qs) { q -> val need = needImage(if (q == "ultra") "ultra" else if (q == "hd") "hd" else "standard"); if (locked(need)) PayGate.show = true else st.imageQuality = q }
                    }
                }
                val presets = listOf("" to L("أبعاد مخصّصة", "Custom aspect")) + WEB_IMAGE_PRESETS
                DockBox(L("الأبعاد", "Dimensions"), presets.firstOrNull { it.first == st.imagePreset }?.second ?: L("أبعاد مخصّصة", "Custom aspect"), presets) { id ->
                    st.imagePreset = id
                    WEB_PRESET_RATIO[id]?.let { st.aspect = it }
                }
                if (st.imagePreset.isEmpty()) DockBox(L("نسبة العرض", "Aspect ratio"), st.aspect, IMAGE_ASPECT_IDS.map { it to it }) { st.aspect = it }
            }
            "video" -> {
                val models = listOf("veo" to "Naje Video Lite", "core" to "Naje Video Core", "veo-pro" to "Naje Video Pro (10-30s)", "veo-ultra" to "Naje Video Ultra (40s)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { DockBox(L("النموذج", "Model"), models.first { it.first == st.videoModel }.second, models) { id -> st.videoModel = id; normalizeVideo(st) } }
                    Box(Modifier.weight(1f)) { DockBox(L("الدقة", "Resolution"), videoResFor(st.videoModel).firstOrNull { it.first == st.videoRes }?.second ?: st.videoRes, videoResFor(st.videoModel)) { id -> val need = needVideo(0, id); if (locked(need)) PayGate.show = true else st.videoRes = id } }
                }
                val durs = videoDursFor(st.videoModel).map { d -> d to durLabel(d) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { DockBox(L("المدة", "Duration"), durs.firstOrNull { it.first == st.videoDur }?.second ?: durLabel(st.videoDur), durs) { d -> val need = needVideo(d.toInt(), st.videoRes); if (locked(need)) PayGate.show = true else st.videoDur = d } }
                    Box(Modifier.weight(1f)) { DockBox(L("الإطار", "Frame"), if (st.videoAspect == "9:16") L("طولي", "Portrait") else L("عرضي", "Landscape"), listOf("16:9" to L("عرضي", "Landscape"), "9:16" to L("طولي", "Portrait"))) { st.videoAspect = it } }
                }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seg(listOf("core" to "Core", "pro" to "Pro"), st.voiceTier) { st.voiceTier = it }
                    Seg(listOf("single" to L("صوت واحد", "One voice"), "dual" to L("حوار", "Dialogue")), st.voiceMode) { st.voiceMode = it }
                }
                val voices = VOICES.map { it.id to "${it.ar} · ${it.tone}" }
                if (st.voiceMode == "single") {
                    DockBox(L("الصوت", "Voice"), voices.firstOrNull { it.first == st.voice }?.second ?: st.voice, voices) { st.voice = it }
                } else {
                    OutlinedTextField(st.spk1Name, { st.spk1Name = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(L("المتحدّث الأول", "Speaker 1")) }, shape = RoundedCornerShape(12.dp))
                    DockBox(L("صوت الأول", "Voice 1"), voices.firstOrNull { it.first == st.spk1 }?.second ?: st.spk1, voices) { st.spk1 = it }
                    OutlinedTextField(st.spk2Name, { st.spk2Name = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(L("المتحدّث الثاني", "Speaker 2")) }, shape = RoundedCornerShape(12.dp))
                    DockBox(L("صوت الثاني", "Voice 2"), voices.firstOrNull { it.first == st.spk2 }?.second ?: st.spk2, voices) { st.spk2 = it }
                }
                DockBox(L("الأداء", "Delivery"), DELIVERY.firstOrNull { it.id == st.delivery }?.label ?: st.delivery, DELIVERY.map { it.id to it.label }) { st.delivery = it }
            }
        }
    }
}

private val WEB_IMAGE_PRESETS = listOf(
    "fb_cover" to "Facebook Cover (16:9)", "fb_post" to "Facebook Post (1:1)",
    "ig_square" to "Instagram Square (1:1)", "ig_portrait" to "Instagram Portrait (4:5)", "ig_story" to "Instagram Story / Reel (9:16)",
    "tw_post" to "X / Twitter Post (16:9)", "tw_header" to "X / Twitter Header (3:1)",
    "yt_thumb" to "YouTube Thumbnail (16:9)", "yt_cover" to "YouTube Channel Art (16:9)",
    "li_cover" to "LinkedIn Cover (4:1)", "li_post" to "LinkedIn Post (1:1)",
    "sc_story" to "Snapchat Story (9:16)", "tt_video" to "TikTok Video Background (9:16)",
)
private val WEB_PRESET_RATIO = mapOf(
    "fb_cover" to "16:9", "fb_post" to "1:1", "ig_square" to "1:1", "ig_portrait" to "4:5", "ig_story" to "9:16",
    "tw_post" to "16:9", "tw_header" to "3:1", "yt_thumb" to "16:9", "yt_cover" to "16:9",
    "li_cover" to "4:1", "li_post" to "1:1", "sc_story" to "9:16", "tt_video" to "9:16",
)

@Composable private fun Seg(opts: List<Pair<String, String>>, cur: String, pick: (String) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF27272A) else androidx.compose.ui.graphics.Color(0xFFE4E4E7)).padding(3.dp)) {
        opts.forEach { (id, label) -> val on = id == cur
            Text(label, Modifier.clip(RoundedCornerShape(9.dp)).background(if (on) Ink else androidx.compose.ui.graphics.Color.Transparent).clickable { pick(id) }.padding(horizontal = 10.dp, vertical = 6.dp),
                color = if (on) MaterialTheme.colorScheme.background else Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable private fun DockBox(label: String, value: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Box(Modifier.padding(top = 4.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF09090B) else androidx.compose.ui.graphics.Color.White).border(1.dp, Line, RoundedCornerShape(12.dp)).clickable { open = true }.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(value, Modifier.weight(1f), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp), tint = Muted)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (id, lab) -> DropdownMenuItem(text = { Text(lab, maxLines = 1) }, onClick = { onPick(id); open = false }) }
            }
        }
    }
}

/** Website Image/Video/Voice settings panel: the details live inside the composer card, not in a floating sheet. */
@Composable fun GenPanelContent(kind: String, type: String, st: GenSettings, dismiss: () -> Unit) {
    val img = type == "image"
    fun done() = dismiss()
    Column(Modifier.padding(horizontal = 12.dp).padding(top = 10.dp, bottom = 8.dp).heightIn(max = 440.dp).verticalScroll(rememberScrollState()).animateContentSize()) {
        val (title, badge) = when (kind) {
            "voice" -> L("استوديو الصوت", "Voice studio") to (if (st.voiceTier == "pro") "Pro" else "Core")
            "model" -> (if (type == "voice") L("مستوى الصوت", "Voice tier") else if (img) L("نموذج توليد الصور", "Image Model") else L("نموذج الفيديو", "Video Model")) to ""
            "quality" -> (if (img) L("دقة وجودة الصورة", "Image Quality") else L("دقة وجودة الفيديو", "Video Quality")) to (if (img) "" else if (st.videoModel == "veo") "720p" else st.videoRes)
            "duration" -> L("مدة الفيديو", "Video Duration") to (st.videoDur + if (Lang.en) " s" else " ث")
            else -> (if (img) L("أبعاد ونسب الصورة", "Image Aspect Ratio") else L("أبعاد كادر الفيديو", "Video Aspect Ratio")) to (if (img) st.aspect else st.videoAspect) }
        Row(Modifier.padding(horizontal = 2.dp).padding(bottom = 6.dp).fillMaxWidth().border(width = 0.dp, color = androidx.compose.ui.graphics.Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
            val head = when (kind) {
                "model" -> if (type == "voice") Icons.Outlined.Mic else if (img) Icons.Outlined.AutoAwesome else Icons.Outlined.Movie
                "quality" -> Icons.Outlined.AutoAwesome
                "duration" -> Icons.Outlined.Timer
                "voice" -> Icons.Outlined.Mic
                else -> if (img) Icons.Outlined.Crop else Icons.Outlined.AspectRatio
            }
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(Field), contentAlignment = Alignment.Center) { Icon(head, null, Modifier.size(12.dp), tint = Ink) }
            Text(title, Modifier.padding(start = 6.dp).weight(1f, fill = false), color = Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            if (badge.isNotBlank()) Text(badge, color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(Field).padding(horizontal = 6.dp, vertical = 1.dp))
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = dismiss), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, L("إغلاق", "Close"), Modifier.size(14.dp), tint = Muted) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line.copy(alpha = .45f)))
        Spacer(Modifier.height(8.dp))
        when (kind) {
            "voice" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seg(listOf("core" to "Core", "pro" to "Pro"), st.voiceTier) { st.voiceTier = it }
                    Seg(listOf("single" to L("صوت واحد", "One voice"), "dual" to L("حوار", "Two voices")), st.voiceMode) { st.voiceMode = it }
                }
                val vs = VOICES.map { it.id to it.ar }
                if (st.voiceMode == "single") {
                    DockBox(L("اختيار الصوت", "Voice"), vs.firstOrNull { it.first == st.voice }?.second ?: st.voice, vs) { st.voice = it }
                    TextButton({ playSample(st.voice) }, Modifier.padding(top = 4.dp)) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(L("استماع لعينة", "Preview")) }
                    DockBox(L("أسلوب الأداء", "Delivery"), DELIVERY.firstOrNull { it.id == st.delivery }?.label ?: st.delivery, DELIVERY.map { it.id to it.label }) { st.delivery = it }
                } else {
                    OutlinedTextField(st.spk1Name, { st.spk1Name = it.take(24) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(L("المتحدّث الأول", "Speaker 1")) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    DockBox(L("صوت الأول", "Voice 1"), vs.firstOrNull { it.first == st.spk1 }?.second ?: st.spk1, vs) { st.spk1 = it }
                    TextButton({ playSample(st.spk1) }) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(L("استماع", "Preview")) }
                    OutlinedTextField(st.spk2Name, { st.spk2Name = it.take(24) }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text(L("المتحدّث الثاني", "Speaker 2")) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    DockBox(L("صوت الثاني", "Voice 2"), vs.firstOrNull { it.first == st.spk2 }?.second ?: st.spk2, vs) { st.spk2 = it }
                    TextButton({ playSample(st.spk2) }) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(L("استماع", "Preview")) }
                }
            }
            "model" -> if (type == "voice") {
                listOf("core" to L("صوت طبيعي وسريع", "Natural and fast"), "pro" to L("أداء أغنى", "Richer delivery")).forEach { (id, desc) ->
                    val on = st.voiceTier == id
                    SiteCard(on, { st.voiceTier = id; done() }, Modifier.padding(bottom = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(if (id == "pro") "Naje Voice Pro" else "Naje Voice Core", color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(desc, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp)
                        }
                        if (on) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                    }
                }
            } else (if (img) IMAGE_GEN_MODELS else VIDEO_GEN_MODELS).forEach { m ->
                val on = m.id == (if (img) st.imageModel else st.videoModel)
                SiteCard(on, { if (img) { st.imageModel = m.id; if (m.id == "lite") st.imageQuality = "standard" } else { st.videoModel = m.id; normalizeVideo(st) }; done() }, Modifier.padding(bottom = 8.dp)) {
                    Icon(m.icon, null, Modifier.size(18.dp), tint = if (on) MaterialTheme.colorScheme.background else Ink)
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(m.name, color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        Text(m.desc, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp, maxLines = 2)
                    }
                    m.badges.firstOrNull()?.takeIf { it.isNotBlank() }?.let { b ->
                        Text(b, color = if (on) MaterialTheme.colorScheme.background else Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(8.dp)).background(if (on) MaterialTheme.colorScheme.background.copy(alpha = .18f) else Raised).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    if (on) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                }
            }
            "quality" -> if (img) {
                val lite = st.imageModel == "lite"
                val hd = st.imageQuality == "hd" && !lite
                SiteCard(!hd, { st.imageQuality = "standard"; done() }) {
                    SiteMark("1K", !hd)
                    Column(Modifier.weight(1f)) {
                        Text("Standard 1K (1024×1024)", color = if (!hd) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(L("دقة قياسية سريعة وخفيفة (1.0x)", "Standard fast 1024px (1.0x)"), color = if (!hd) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp)
                    }
                    if (!hd) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                }
                if (lite) Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Line, RoundedCornerShape(16.dp)).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, null, Modifier.size(14.dp), tint = Muted)
                        Text("HD 2K (2048×2048)", Modifier.padding(start = 6.dp).weight(1f), color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(L("غير متاح على Lite", "Not on Lite"), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(L("نموذج Lite مخصص لسرعة 1K فقط. قم بالترقية لـ Spectra لتفعيل دقة 2K.", "Lite is restricted to 1K. Upgrade to Spectra for 2K."), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    Text(L("التبديل إلى Naje Image وتفعيل 2K", "Switch to Naje Image & Enable 2K"), color = MaterialTheme.colorScheme.background, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Ink).clickable { st.imageModel = "spectra"; st.imageQuality = "hd"; done() }.padding(vertical = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                } else SiteCard(hd, { val need = needImage("hd"); if (locked(need)) PayGate.show = true else { st.imageQuality = "hd"; done() } }, Modifier.padding(top = 8.dp)) {
                    SiteMark("2K", hd)
                    Column(Modifier.weight(1f)) {
                        Text("HD 2K (2048×2048)", color = if (hd) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(L("أقصى نقاء وتفاصيل فائقة (1.5x)", "Ultra cinematic clarity (1.5x)"), color = if (hd) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp)
                    }
                    if (hd) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                }
            } else {
                val opts = videoResFor(st.videoModel)
                opts.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (id, lbl) ->
                            val on = (if (st.videoModel == "veo") "720p" else st.videoRes) == id
                            val desc = when (id) { "720p" -> L(if (st.videoModel == "veo") "دقة عالية قياسية" else "عالي الدقة", "Standard HD"); "1080p" -> L("وضوح سينمائي فائق", "Full HD"); "4k" -> L("أقصى نقاء", "Ultra HD"); else -> L("سريع وخفيف", "Fast Preview") }
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) Ink else Field).border(1.dp, if (on) Ink else Line, RoundedCornerShape(16.dp)).clickable { val need = needVideo(0, id); if (locked(need)) PayGate.show = true else { st.videoRes = id; done() } }.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Text(lbl, Modifier.weight(1f), color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace); if (on) Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.background) }
                                Text(desc, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            "duration" -> videoDursFor(st.videoModel).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { d ->
                        val on = st.videoDur == d
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) Ink else Field).border(1.dp, if (on) Ink else Line, RoundedCornerShape(16.dp)).clickable { val need = needVideo(d.toInt(), "720p"); if (locked(need)) PayGate.show = true else { st.videoDur = d; done() } }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d, color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = FontFamily.Monospace)
                            Text(if (Lang.en) "seconds" else "ثوانٍ", color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .8f) else Muted, fontSize = 10.sp)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            else -> if (img) {
                val presets = listOf(
                    "1:1" to L("مربع", "Square"), "9:16" to L("طولي (ستوري)", "Story / Reels"), "16:9" to L("شاشة عريضة", "Widescreen"), "4:5" to L("إنستغرام", "Instagram"),
                    "4:3" to L("أفقي قياسي", "Standard 4:3"), "3:4" to L("عمودي بورتريه", "Portrait 3:4"), "21:9" to L("سينمائي عريض", "Ultrawide"), "3:2" to L("كاميرا 35mm", "Photo 3:2"))
                presets.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (id, name) ->
                            val on = st.aspect == id
                            Column(Modifier.weight(1f).height(92.dp).clip(RoundedCornerShape(16.dp)).background(if (on) Ink else Field).border(1.dp, if (on) Ink else Line, RoundedCornerShape(16.dp)).clickable { st.aspect = id; st.imagePreset = ""; done() }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { AspectFrame(id, on) }
                                Text(id, color = if (on) MaterialTheme.colorScheme.background else Ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(name, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .8f) else Muted, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                }
            } else listOf(
                "16:9" to L("عرضي (شاشة كاملة)", "Widescreen (Landscape)") to L("يوتيوب، حواسيب، عروض تقديمية", "YouTube, Desktop, TV"),
                "9:16" to L("طولي (ستوري وريلز)", "Vertical (Story & Reels)") to L("تيك توك، إنستغرام، سناب شات", "TikTok, Reels, Shorts")
            ).forEach { (pair, desc) ->
                val (id, name) = pair
                val on = st.videoAspect == id
                SiteCard(on, { st.videoAspect = id; done() }, Modifier.padding(bottom = 8.dp)) {
                    Icon(if (id == "9:16") Icons.Outlined.Smartphone else Icons.Outlined.Monitor, null, Modifier.size(18.dp), tint = if (on) MaterialTheme.colorScheme.background else Ink)
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text("$id  $name", color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        Text(desc, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable private fun SiteCard(on: Boolean, pick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (on) Ink else Field).border(1.dp, if (on) Ink else Line, RoundedCornerShape(16.dp)).clickable(onClick = pick).padding(12.dp), verticalAlignment = Alignment.CenterVertically, content = content)

@Composable private fun SiteMark(tag: String, on: Boolean) =
    Box(Modifier.padding(end = 10.dp).size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (on) MaterialTheme.colorScheme.background.copy(alpha = .2f) else Raised), contentAlignment = Alignment.Center) {
        Text(tag, color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp) }

@Composable private fun AspectFrame(id: String, on: Boolean) {
    val (w, h) = when (id) { "9:16" -> 16 to 28; "16:9" -> 28 to 16; "4:5" -> 20 to 26; "4:3" -> 26 to 20; "3:4" -> 20 to 26; "21:9" -> 32 to 14; "3:2" -> 28 to 18; else -> 22 to 22 }
    Box(Modifier.size(w.dp, h.dp).border(1.5.dp, if (on) MaterialTheme.colorScheme.background else Muted, RoundedCornerShape(2.dp)))
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable private fun GenRow(on: Boolean, icon: ImageVector?, name: String, desc: String, badges: List<String>, tag: String? = null, enabled: Boolean = true, lockTier: Int? = null, pick: () -> Unit) =
    Surface(onClick = pick, enabled = enabled, shape = RoundedCornerShape(16.dp), color = if (on) Field else androidx.compose.ui.graphics.Color.Transparent, border = if (on) BorderStroke(1.25.dp, Ink) else null,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).pressScale()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(40.dp).background(if (on) Tile else Field, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                if (icon != null) Icon(icon, null, Modifier.size(19.dp), tint = Ink) else Text(tag.orEmpty(), color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, color = if (enabled) Ink else Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    badges.filter { it.isNotBlank() }.let { bs -> bs.forEachIndexed { i, b -> val pts = i == bs.lastIndex && bs.size > 1
                        Text(b, fontSize = 10.sp, fontFamily = if (pts) null else FontFamily.Monospace, color = if (pts && on) MaterialTheme.colorScheme.background else Ink,
                            modifier = Modifier.align(Alignment.CenterVertically).clip(RoundedCornerShape(7.dp)).background(if (pts) (if (on) Ink else Raised) else MaterialTheme.colorScheme.background).border(0.75.dp, if (pts) androidx.compose.ui.graphics.Color.Transparent else Line, RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) } } }
                Text(desc, color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
            }
            lockTier?.let { LockTag(it) }
            if (on) { Spacer(Modifier.width(8.dp)); Box(Modifier.size(22.dp).background(Ink, CircleShape), contentAlignment = Alignment.Center) { DrawnCheck(true, MaterialTheme.colorScheme.background, 14.dp) } }
        }
    }

@Composable private fun PillRow(on: Boolean, label: String, lockTier: Int? = null, pick: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Ink else androidx.compose.ui.graphics.Color.Transparent).clickable(onClick = pick).heightIn(min = 46.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, fontSize = 15.sp)
        lockTier?.let { LockTag(it) }
        DrawnCheck(on, MaterialTheme.colorScheme.background, 18.dp)
    }

/** Small lock + "upgrade to <plan>" pill shown on options above the user's plan; tapping the row opens the plans sheet. */
@Composable private fun RowScope.LockTag(tier: Int) { Spacer(Modifier.width(8.dp))
    Row(Modifier.tile(8.dp).padding(horizontal = 7.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Lock, null, Modifier.size(11.dp), tint = Muted); Spacer(Modifier.width(4.dp))
        Text(L("ترقية إلى ", "Upgrade to ") + TIER_NAME[tier], fontSize = 10.sp, color = Muted) } }

/** Rotating composer placeholders, same lines as the website chatTypeConfig. */
fun boxPhrases(type: String): List<String> = if (Lang.en) when (type) {
    "image" -> listOf("Describe the cinematic scene, the light, and the angle…", "Design a poster, a logo, or a 3D character…", "Turn the idea into a 4K picture…", "Write the picture and the image engine will make it…")
    "video" -> listOf("Describe the camera move, the scene, and the light…", "Make a cinematic or ad clip…", "Move characters and stage the shot…", "Write the shot and the video director will make it…")
    "voice" -> listOf("Write the radio line or the podcast…", "A clean Arabic voiceover…", "Match the tone and the feeling…", "Write what you want said and I’ll voice it…")
    "ui" -> listOf("Write to build: a web app, a game, or a full tool…", "Build a site or an app with a live preview…", "Ask to change the layout, add interaction, or recolor…", "Turn the idea into a real app…")
    "text", "general" -> listOf("Ask about an idea, a language, an analysis, or a draft…", "Drafting, careful proofreading, and precise ideas…", "Write a report, a formal letter, or a full paper…", "Word documents and slide decks in one tap…")
    else -> emptyList()
} else when (type) {
    "image" -> listOf("صف تفاصيل المشهد السينمائي، الإضاءة، والزوايا الفنية…", "صمم بوستر إعلاني، شعاراً فخماً، أو شخصية ثلاثية الأبعاد…", "حوّل خيالك إلى لوحة بصرية بدقة 4K وتفاصيل فائقة…", "اكتب وصف صورتك وسيقوم محرك الصور بابتكارها فوراً…")
    "video" -> listOf("صف حركة الكاميرا، المشهد، والإضاءة لتوليد فيديو سينمائي…", "أنتج مقطع فيديو إعلاني أو سينمائي بدقة فائقة…", "تحريك الشخصيات وتجسيد المشاهد الخيالية في لقطات حية…", "اكتب سيناريو اللقطة وسيتولى مخرج الفيديو تنفيذها…")
    "voice" -> listOf("اكتب نص الحوار الإذاعي أو البودكاست بصوت نقي…", "توليد تعليق صوتي احترافي بأصوات خليجية وعربية متنوعة…", "محاكاة نبرة الصوت والمشاعر لإنتاج محتوى مسموع مبهر…", "اكتب ما تود قوله وسأحوله إلى نبرة إذاعية ساحرة…")
    "ui" -> listOf("اكتب للبناء: صمم تطبيق ويب تفاعلي أو لعبة أو أداة كاملة…", "بناء تطبيقات ومواقع كاملة مع معاينة حية فورية…", "اطلب تعديل الواجهات، إضافة ميزات تفاعلية، أو تغيير الألوان…", "حوّل فكرتك إلى تطبيق حقيقي متكامل بضغطة زر…")
    "text", "general" -> listOf("اسأل عن أي فكرة، لغة، تحليل، أو صياغة وسأجيبك فوراً…", "صياغة نصوص، تدقيق لغوي احترافي، وتوليد الأفكار بدقة…", "اكتب تقريراً أو خطاباً رسمياً أو بحثاً متكاملاً…", "توليد مستندات Word وعروض تقديمية بضغطة زر…")
    else -> emptyList()
}
