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
    suspend fun load() { if (!UserTier.known) UserTier.load(); if (cfg != null || loading) return; loading = true; runCatching { cfg = JSONObject(Backend.get("/api/pricing/current")) }; loading = false }
    private fun d(sec: String, k: String, def: Double) = cfg?.optJSONObject(sec)?.optDouble(k, def)?.takeIf { !it.isNaN() } ?: def
    private fun dd(sec: String, o: String, k: String, def: Double) = cfg?.optJSONObject(sec)?.optJSONObject(o)?.optDouble(k, def)?.takeIf { !it.isNaN() } ?: def
    // PRICING.md §3 (Oct 2026). Server values in /api/pricing/current override these defaults.
    fun imageBase(m: String) = when (m) { "lite" -> d("image", "liteBase", 1.5); "nova" -> d("image", "proBase", 6.0); else -> d("image", "base", 3.0) }
    /** Points for one image: Lite 1K 1.5 · Imagine 1K/2K/4K 3/4/6 · Pro 1K–2K 6, 4K 10. */
    fun imagePoints(m: String, q: String) = when (m) {
        "lite" -> imageBase("lite")
        "nova" -> if (q == "ultra") d("image", "pro4k", 10.0) else imageBase("nova")
        else -> when (q) { "hd" -> imageBase("spectra") * dd("image", "qualityMultiplier", "hd", 4.0 / 3.0); "ultra" -> imageBase("spectra") * dd("image", "qualityMultiplier", "ultra", 2.0); else -> imageBase("spectra") } }
    fun image(st: GenSettings, imgs: Int) = imagePoints(st.imageModel, st.imageQuality) + minOf(imgs, 3) * d("image", "imageAddon", .1)
    /** Points per second. Video Lite: 720p 2, 1080p 3.5. Core/Pro/Ultra engines: 360p 1.5, 720p 4, 1080p 6, 4K 12. */
    fun videoPerSecond(model: String, res: String) = if (model == "veo") (if (res == "1080p") dd("video", "lite", "1080p", 3.5) else dd("video", "lite", "720p", 2.0))
        else when (res) { "360p" -> dd("video", "omni", "360p", 1.5); "1080p" -> dd("video", "omni", "1080p", 6.0); "4k" -> dd("video", "omni", "4k", 12.0); else -> dd("video", "omni", "720p", 4.0) }
    fun video(st: GenSettings, imgs: Int): Double { val long = st.videoModel == "veo-pro" || st.videoModel == "veo-ultra"
        val sec = st.videoDur.toDoubleOrNull() ?: if (st.videoModel == "veo") 4.0 else if (long) 10.0 else 5.0
        return sec * videoPerSecond(st.videoModel, st.videoRes) + minOf(imgs, 3) * d("video", "imageAddon", .1) }
    /** Prices show only once the server config is in (preview shows sample config); the defaults below are for estimates, never for display. */
    val live get() = cfg != null || PreviewFlags.preview
    fun fmtPer(v: Double) = fmt(v).ifBlank { null }?.let { it + if (Lang.en) "/s" else "/ث" }.orEmpty()
    fun fmt(v: Double): String { if (!live) return ""; val r = Math.round(v * 100) / 100.0; val n = if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
        return if (Lang.en) "$n ${if (r == 1.0) "point" else "points"}" else "$n " + when { r == 1.0 -> "نقطة"; r % 1.0 == 0.0 && r in 2.0..10.0 -> "نقاط"; else -> "نقطة" } }
}

/** "from N pts/s" at 720p for a video engine. */
private fun perSec(m: String): String { if (!GenPricing.live) return ""; val v = GenPricing.videoPerSecond(m, "720p"); val n = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
    return if (Lang.en) "from $n pts/s" else "من $n نقطة/ث" }

data class GenModel(val id: String, val name: String, val desc: String, val badges: List<String>, val icon: ImageVector)
val IMAGE_GEN_MODELS get() = listOf(
    GenModel("lite", "Naje Imagine Lite", L("خفيف وفائق السرعة للمسودات والأفكار السريعة.", "Light and ultra-fast for drafts and quick ideas."), listOf(GenPricing.fmt(GenPricing.imageBase("lite")), L("1K فقط", "1K only")), Icons.Outlined.AutoAwesome),
    GenModel("spectra", "Naje Imagine", L("توازن مثالي بين الدقة العالية وتفاصيل الألوان.", "The ideal balance of high fidelity and rich colour."), listOf(GenPricing.fmt(GenPricing.imageBase("spectra")) + L(" (افتراضي)", " (default)"), "1K & 2K"), Icons.Outlined.Diamond),
    GenModel("nova", "Naje Imagine Pro", L("أقصى واقعية سينمائية ودقة متناهية بالتفاصيل.", "Peak cinematic realism and exquisite detail."), listOf(GenPricing.fmt(GenPricing.imageBase("nova")) + L(" (احترافي)", " (pro)"), "1K · 2K · 4K"), Icons.Outlined.Diamond))
val VIDEO_GEN_MODELS get() = listOf(
    GenModel("veo", "Naje Video Lite", L("توليد فوري وانسيابي للمشاهد السريعة والحركات اليومية بجودة 720p HD.", "Instant, fluid generation for quick scenes and everyday motion in 720p HD."), listOf(perSec("veo"), "720p · 1080p", L("4–40 ث", "4–40 s")), Icons.Outlined.PlayCircleOutline),
    GenModel("core", "Naje Video Core", L("محرك ذكي متعدد الجودات حتى 4K لإنتاج مقاطع ديناميكية بتفاصيل سينمائية متزنة.", "A smart multi-quality engine up to 4K for dynamic clips with balanced cinematic detail."), listOf(perSec("core"), L("حتى 4K", "up to 4K"), L("3–40 ث", "3–40 s")), Icons.Outlined.HighQuality),
    GenModel("veo-pro", "Naje Video Pro", L("إخراج سينمائي متقدم لمدد أطول حتى 30 ثانية بدقة 4K مع تحكم بصري عميق وثبات عالٍ.", "Advanced cinematic direction for longer takes up to 30 s in 4K, with deep visual control and stability."), listOf(perSec("veo-pro"), "4K", L("10–40 ث", "10–40 s")), Icons.Outlined.Videocam),
    GenModel("veo-ultra", "Naje Video Ultra", L("أعلى قدرة إخراجية سينمائية للمشاهد الطويلة حتى 40 ثانية متواصلة بدقة 4K Ultra HD.", "Our highest cinematic power for long scenes up to 40 continuous seconds in 4K Ultra HD."), listOf(perSec("veo-ultra"), "4K Ultra", L("10–40 ث", "10–40 s")), Icons.Outlined.Stars))

/** NajeVideoCardsToolbar rules */
fun videoResFor(m: String) = if (m == "veo") listOf("720p" to "720p HD") else listOf("360p" to "360p SD", "720p" to "720p HD", "1080p" to "1080p Full HD", "4k" to "4K Ultra HD")
/** Native clip lengths, matching the website selectors. Locks follow needVideo. */
fun videoDursFor(m: String) = when (m) { "veo" -> listOf("4", "6", "8"); "core" -> (3..10).map { "$it" }; "veo-pro" -> listOf("10", "20", "30"); "veo-ultra" -> listOf("40"); else -> listOf("5", "10") }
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
        "quality" to (if (st.imageModel == "lite") "1K" else if (st.imageQuality == "ultra" && st.imageModel == "nova") "4K" else if (st.imageQuality != "standard") "2K" else "1K"),
        "model" to IMAGE_GEN_MODELS.first { it.id == st.imageModel }.name,
        "aspect" to st.aspect)
    "video" -> listOf(
        "quality" to st.videoRes,
        "model" to VIDEO_GEN_MODELS.first { it.id == st.videoModel }.name,
        "aspect" to st.videoAspect)
    "voice" -> listOf(
        "voice" to (if (st.voiceMode == "dual") L("صوتان", "Two voices") else (VOICES.firstOrNull { it.id == st.voice }?.ar ?: st.voice)),
        "model" to (if (st.voiceTier == "pro") "Pro" else "Core"))
    else -> emptyList() }

/** Anchored above the composer, like the site: a floating card that grows up from the chip row. */
private class AboveAnchor(val gap: Int) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize, layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize) =
        androidx.compose.ui.unit.IntOffset(anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2, (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(0)) }

@Composable fun GenPopover(kind: String, type: String, st: GenSettings, dismiss: () -> Unit) = androidx.compose.ui.window.Popup(popupPositionProvider = AboveAnchor(with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.roundToPx() }), onDismissRequest = dismiss, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
    val img = type == "image"
    val wide = kind == "model" || kind == "voice" || (kind == "quality" && img)
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }; val calm = reducedMotion(); LaunchedEffect(Unit) { if (calm) shown.snapTo(1f) else shown.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .62f, stiffness = 520f)) }
    Surface(Modifier.then(if (wide) Modifier.fillMaxWidth(.94f) else Modifier.width(260.dp)).heightIn(max = 460.dp).graphicsLayerCompat(shown.value.coerceIn(0f, 1f), .9f + .1f * shown.value), shape = RoundedCornerShape(22.dp), color = Pop, border = BorderStroke(0.75.dp, Line.copy(alpha = .7f)), shadowElevation = if (IsDark) 0.dp else 10.dp) {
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
    val wide = kind == "model" || kind == "voice" || (kind == "quality" && img)
    Column(Modifier.padding(horizontal = 12.dp).padding(top = 10.dp, bottom = 8.dp).heightIn(max = 280.dp).verticalScroll(rememberScrollState()).animateContentSize()) {
        val (title, sub, icon) = when (kind) {
            "voice" -> Triple(L("استوديو الصوت", "Voice studio"), if (st.voiceTier == "pro") "Pro" else "Core", Icons.Outlined.Mic)
            "model" -> Triple(if (type == "voice") L("مستوى الصوت", "Voice tier") else if (img) L("اختر نموذج توليد الصور", "Choose an image model") else L("اختر نموذج توليد الفيديو", "Choose a video model"), if (img) "Naje Imagine Studio" else if (type == "voice") "Naje Voice" else "Naje Video Studio", if (img) Icons.Outlined.Image else if (type == "voice") Icons.Outlined.Mic else Icons.Outlined.Movie)
            "quality" -> Triple(if (img) L("جودة ودقة الصورة", "Image quality & resolution") else L("اختر الجودة", "Choose quality"), if (img) IMAGE_GEN_MODELS.first { it.id == st.imageModel }.name else VIDEO_GEN_MODELS.first { it.id == st.videoModel }.name.removePrefix("Naje Video "), Icons.Outlined.Tune)
            "duration" -> Triple(L("اختر المدة", "Choose duration"), VIDEO_GEN_MODELS.first { it.id == st.videoModel }.name.removePrefix("Naje Video "), Icons.Outlined.Timer)
            else -> Triple(L("الأبعاد", "Aspect ratio"), if (img) "Naje Imagine" else "Naje Video", Icons.Outlined.AspectRatio) }
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (wide) { Icon(icon, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(8.dp)) }
            Text(title, Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp); Text(sub, color = Muted, fontSize = 12.sp)
            Icon(Icons.Outlined.Close, L("إغلاق", "Close"), Modifier.padding(start = 8.dp).size(18.dp).clickable(onClick = dismiss), tint = Muted)
        }
        NajeDivider(Modifier.padding(top = 10.dp, bottom = 6.dp))
        when (kind) {
            "voice" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("core" to "Core", "pro" to "Pro").forEach { (id, label) ->
                        val on = st.voiceTier == id
                        Text(label, Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) Ink else Field).clickable { st.voiceTier = id }.padding(horizontal = 14.dp, vertical = 8.dp), color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    listOf("single" to L("صوت واحد", "One voice"), "dual" to L("حوار", "Dialogue")).forEach { (id, label) ->
                        val on = st.voiceMode == id
                        Text(label, Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) Ink else Field).clickable { st.voiceMode = id }.padding(horizontal = 14.dp, vertical = 8.dp), color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Text(L("الأداء", "Delivery"), Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                DELIVERY.forEach { d -> PillRow(st.delivery == d.id, d.label) { st.delivery = d.id } }
                val vs = VOICES.map { it.id to (it.ar + if (it.gender == "female") " · " + L("أنثى", "female") else " · " + L("ذكر", "male")) }
                if (st.voiceMode == "single") {
                    Text(L("الصوت", "Voice"), Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    vs.forEach { (id, label) -> PillRow(st.voice == id, label) { st.voice = id } }
                } else {
                    OutlinedTextField(st.spk1Name, { st.spk1Name = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(L("المتحدّث الأول", "Speaker 1")) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    vs.forEach { (id, label) -> PillRow(st.spk1 == id, label) { st.spk1 = id } }
                    OutlinedTextField(st.spk2Name, { st.spk2Name = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(L("المتحدّث الثاني", "Speaker 2")) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    vs.forEach { (id, label) -> PillRow(st.spk2 == id, label) { st.spk2 = id } }
                }
            }
            "model" -> if (type == "voice") {
                listOf("core" to L("صوت طبيعي وسريع", "Natural and fast"), "pro" to L("أداء أغنى", "Richer delivery")).forEach { (id, desc) ->
                    PillRow(st.voiceTier == id, if (id == "pro") "Naje Voice Pro · $desc" else "Naje Voice Core · $desc") { st.voiceTier = id; done() }
                }
            } else (if (img) IMAGE_GEN_MODELS else VIDEO_GEN_MODELS).forEach { m -> val on = m.id == (if (img) st.imageModel else st.videoModel)
                GenRow(on, m.icon, m.name, m.desc, m.badges) { if (img) { st.imageModel = m.id; if (m.id == "lite") st.imageQuality = "standard" } else { st.videoModel = m.id; normalizeVideo(st) }; done() } }
            "quality" -> if (img) {
                val b = GenPricing.imageBase(st.imageModel); val lite = st.imageModel == "lite"
                Row(Modifier.fillMaxWidth().background(Raised, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) { Text(L("النموذج النشط:", "Active model:"), color = Muted, fontSize = 12.sp); Spacer(Modifier.weight(1f)); Text(IMAGE_GEN_MODELS.first { it.id == st.imageModel }.name, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(10.dp))
                GenRow(st.imageQuality == "standard" || lite, null, "Standard 1K", L("دقة قياسية وتوليد فوري فائق السرعة.", "Standard 1024px, fastest response."), listOf("1024×1024", GenPricing.fmt(GenPricing.imagePoints(st.imageModel, "standard"))), tag = "1K") { st.imageQuality = "standard"; done() }
                val hdLock = locked(2); val uLock = locked(3); val pro = st.imageModel == "nova"
                GenRow(st.imageQuality == "hd" && !lite, null, "HD 2K", if (lite) L("غير متاح على Lite — اختر Naje Imagine أو Pro.", "Not on Lite — switch to Naje Imagine or Pro.") else L("أقصى نقاء سينمائي وتفاصيل فائقة الوضوح.", "Ultra-crisp 2048px cinematic sharpness."),
                    listOf("2048×2048", GenPricing.fmt(GenPricing.imagePoints(st.imageModel, "hd"))), tag = "2K", enabled = !lite, lockTier = if (hdLock) 2 else null) { if (hdLock) PayGate.show = true else st.imageQuality = "hd"; done() }
                GenRow(st.imageQuality == "ultra" && pro, null, "Ultra 4K", if (!pro) L("متاح على Naje Imagine Pro فقط.", "Available on Naje Imagine Pro only.") else L("أعلى دقة ممكنة للطباعة والعرض الكبير.", "Maximum resolution for print and large displays."),
                    listOf("4096×4096", GenPricing.fmt(GenPricing.imagePoints("nova", "ultra"))), tag = "4K", enabled = pro || uLock, lockTier = if (uLock) 3 else null) { if (uLock) PayGate.show = true else { st.imageQuality = "ultra" }; done() }
                if (lite) TextButton({ st.imageModel = "spectra"; st.imageQuality = "hd"; done() }, Modifier.fillMaxWidth()) { Text(L("الترقية إلى Naje Imagine بدقة 2K", "Upgrade to Naje Imagine in 2K"), color = Ink) }
            } else {
                videoResFor(st.videoModel).forEach { (id, lbl) -> val need = needVideo(0, id); PillRow(st.videoRes == id, lbl, if (locked(need)) need else null) { if (locked(need)) PayGate.show = true else st.videoRes = id; done() } }
                Text(L("المدة", "Duration"), Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                videoDursFor(st.videoModel).forEach { d -> val need = needVideo(d.toInt(), "720p"); PillRow(st.videoDur == d, durLabel(d) + (if (locked(need)) "" else GenPricing.fmt(d.toDouble() * GenPricing.videoPerSecond(st.videoModel, st.videoRes)).ifBlank { null }?.let { " · $it" }.orEmpty()), if (locked(need)) need else null) { if (locked(need)) PayGate.show = true else st.videoDur = d; done() } }
            }
            "duration" -> videoDursFor(st.videoModel).forEach { d -> val need = needVideo(d.toInt(), "720p"); PillRow(st.videoDur == d, durLabel(d) + (if (locked(need)) "" else GenPricing.fmt(d.toDouble() * GenPricing.videoPerSecond(st.videoModel, st.videoRes)).ifBlank { null }?.let { " · $it" }.orEmpty()), if (locked(need)) need else null) { if (locked(need)) PayGate.show = true else st.videoDur = d; done() } }
            else -> (if (img) IMAGE_ASPECT_IDS else listOf("16:9", "9:16")).forEach { a -> PillRow((if (img) st.aspect else st.videoAspect) == a, if (img) a else a + L(if (a == "16:9") "  عرضي" else "  طولي", if (a == "16:9") "  landscape" else "  portrait")) {
                if (img) { st.aspect = a; st.imagePreset = "" } else st.videoAspect = a; done() } }
        }
    }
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
