package com.qelva.naje
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress

import androidx.compose.runtime.snapshotFlow

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.zIndex
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Web najeAd/ProControlGrid: director controls. Lists come from the web's omniAd.ts (assets), labels from its i18n,
 *  and the final prompt is composed by the web's own composeOmniAdPrompt() through the bundled JS (CV.OMNI). */
internal data class Grp(val key: String, val list: String, val title: String, val label: String)
internal val GROUPS = listOf(
    Grp("marketingGoal", "MARKETING_GOALS", "adui.goal", "adui.goal."), Grp("hookStyle", "HOOK_STYLES", "adui.hookTitle", "adui.hook."),
    Grp("cameraMotion", "CAMERA_MOTIONS", "adui.camera", "adui.cam."), Grp("lighting", "LIGHTING_LOOKS", "adui.lighting", "adui.light."),
    Grp("colorGrade", "COLOR_GRADES", "adui.grade", "adui.grade."), Grp("pace", "PACE_OPTIONS", "adui.pace", "adui.pace."),
    Grp("productPlacement", "PRODUCT_PLACEMENTS", "adui.placement", "adui.placeopt."), Grp("audioMode", "AUDIO_MODES", "adui.audio", "adui.audio."),
    Grp("voiceCast", "VOICE_CASTS", "adui.voiceMusic", "adui.voice."), Grp("musicEnergy", "MUSIC_ENERGY", "adui.voiceMusic", "adui.music."),
    Grp("cta", "CTA_MODES", "adui.cta", "adui.cta."))

class AdPro { var beatInterval by mutableStateOf<Int?>(null); val beats = mutableStateListOf<Triple<Int, Int, String>>()
    var customChar by mutableStateOf<String?>(null); var customLoc by mutableStateOf<String?>(null); var productImg by mutableStateOf<String?>(null); var productName by mutableStateOf("")
    /** web omniAd.buildBeatSlots/mergeBeatSlots: windows of `iv` seconds across the (10–40s) duration; the first starts at 1. */
    fun rebuildBeats(duration: Int) { val iv = beatInterval ?: run { beats.clear(); return }; val d = duration.coerceIn(10, 40); val step = minOf(iv, d)
        val prev = beats.toList(); beats.clear(); var c = 0; while (c < d) { val to = minOf(d, c + step); val from = if (c == 0) 1 else c; beats.add(Triple(from, to, prev.firstOrNull { it.first == from && it.second == to }?.third ?: "")); c = to } }
    val cards = mutableStateListOf<JSONObject>(); val pick: SnapshotStateMap<String, String> = mutableStateMapOf(); var aspect by mutableStateOf("16:9"); var resolution by mutableStateOf("720p"); var duration by mutableStateOf(10); val dna: SnapshotStateMap<String, String> = mutableStateMapOf(); val custom: SnapshotStateMap<String, List<AdCustom>> = mutableStateMapOf() }

/** No-op touch indication for Naje Ad so touches never trigger ripple/flash/scale flicker. */
object AdNoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node(), DrawModifierNode {
        override fun ContentDrawScope.draw() { drawContent() }
    }
    override fun hashCode(): Int = 31
    override fun equals(other: Any?): Boolean = other === this
}

@Composable private fun Modifier.adClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClick = onClick)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable fun AdProControls(st: AdPro, startOpen: Boolean = false, sampleScenes: Boolean = false) {
    CompositionLocalProvider(LocalIndication provides AdNoIndication, LocalRippleConfiguration provides null) {
    val ctx = LocalContext.current; var open by remember { mutableStateOf(startOpen) }
    if (sampleScenes) LaunchedEffect(Unit) { if (st.cards.isEmpty()) { st.cards.add(JSONObject().put("id", "s1").put("kind", "product").put("note", "Tumbler on a marble counter")); st.cards.add(JSONObject().put("id", "s2").put("kind", "character_extra").put("appearAtSec", 4).put("transition", "walk_in")); st.cards.add(JSONObject().put("id", "s3").put("kind", "logo")) } }
    val data = remember { WebData.load(ctx, "lib__omniAd") }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Tune, null, tint = Muted, modifier = Modifier.size(18.dp))
            Text(tr(R.string.ap_title), Modifier.weight(1f).padding(start = 8.dp), fontWeight = FontWeight.SemiBold, color = Ink)
            if (st.pick.isNotEmpty()) Text(tr(R.string.ap_count, st.pick.size), color = Muted, fontSize = 12.sp)
            IconButton({ open = !open }) { Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Muted) } }
        if (open) {
            Text(WebData.t(ctx, "adui.aspect"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("16:9" to "adui.landscape", "9:16" to "adui.portrait").forEach { (id, k) -> FilterChip(st.aspect == id, { st.aspect = id }, { Text(WebData.t(ctx, k) + " · " + id) }) }
                val res = data.optJSONArray("OMNI_RESOLUTIONS"); if (res != null) for (i in 0 until res.length()) { val r = res.getJSONObject(i)
                    val need = needVideo(st.duration, r.optString("id")); val lk = locked(need); FilterChip(st.resolution == r.optString("id"), { if (lk) PayGate.show = true else st.resolution = r.optString("id") }, { Text(r.optString("name")) }, trailingIcon = if (lk) ({ Icon(Icons.Outlined.Lock, null, Modifier.size(14.dp)) }) else null) } }
            AdUploads(st)
            Text(WebData.t(ctx, "adui.beatTitle", if (Lang.en) "Second-by-second direction" else "توجيه الثواني"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(5, 10, 20, 40).forEach { iv -> FilterChip(st.beatInterval == iv, { st.beatInterval = if (st.beatInterval == iv) null else iv; st.rebuildBeats(st.duration) }, { Text(WebData.t(ctx, "adui.beat.$iv")) }) } }
            st.beats.forEachIndexed { i, b -> OutlinedTextField(b.third, { t -> st.beats[i] = b.copy(third = t.take(400)) }, Modifier.fillMaxWidth().padding(top = 6.dp),
                label = { Text(WebData.t(ctx, "adui.beatRange").replace("{{from}}", "${b.first}").replace("{{to}}", "${b.second}")) }, placeholder = { Text(WebData.t(ctx, "adui.beatPlaceholder")) }, shape = RoundedCornerShape(12.dp), maxLines = 3) }
            GROUPS.forEach { g -> val arr = data.optJSONArray(g.list) ?: return@forEach
                Text(WebData.t(ctx, g.title), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); val id = o.optString("id")
                    FilterChip(st.pick[g.key] == id, { if (st.pick[g.key] == id) st.pick.remove(g.key) else st.pick[g.key] = id }, { Text(WebData.t(ctx, g.label + id, o.optString("label"))) }) } } }
            SceneBoard(st, data)
            DnaBar(st)
        }
    }
    }
}

/** The web's composeOmniAdPrompt with these choices; falls back to the plain brief if the JS engine fails. */
fun composeAdPrompt(ctx: Context, script: String, styleId: String?, st: AdPro, durationSec: Int): String = runCatching {
    val inp = JSONObject().put("script", script).put("dna", JSONObject().put("language", st.dna["language"] ?: if (Lang.en) "en" else "ar").put("dialect", st.dna["dialect"] ?: "").apply { st.dna["platform"]?.let { put("platform", it) } })
        .put("styleId", styleId ?: JSONObject.NULL).put("durationSec", durationSec).put("aspectRatio", st.aspect)
    st.pick.forEach { (k, v) -> inp.put(k, v) }
    st.custom.values.flatten().filter { c -> st.pick.containsValue("custom:" + c.name) || st.dna["language"] == c.name }.takeIf { it.isNotEmpty() }?.let { l -> inp.put("script", script + "\n\n" + l.joinToString("\n") { "• " + it.name + (if (it.note.isNotBlank()) ": " + it.note else "") }) }
    if (st.cards.isNotEmpty()) inp.put("sceneCards", org.json.JSONArray(st.cards.map { JSONObject(it.toString()) }))
    CvJs.str(ctx, "OMNI.composeOmniAdPrompt", inp) }.getOrDefault(script)

/** Web najeAd/CastBoard: scene cards (base, timed entrances, identity, story). Timed kinds get an entrance second and a transition. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun SceneBoard(st: AdPro, data: JSONObject) {
    slEn = Lang.en
    val opts = data.optJSONArray("SCENE_ADD_OPTIONS") ?: return; val byId = (0 until opts.length()).associate { opts.getJSONObject(it).let { o -> o.optString("id") to o } }
    val timed = data.optJSONArray("TIMED_SCENE_KINDS")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
    val trans = data.optJSONArray("SCENE_TRANSITIONS")
    Text(tr(R.string.ap_scenes), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
    // DETAILS #138 — drag (long-press) to reorder with a lift shadow
    var liftId by remember { mutableStateOf<String?>(null) }
    st.cards.forEachIndexed { i, c -> val k = c.optString("kind"); val o = byId[k]; val cardId = c.optString("id").ifBlank { "$k@$i" }
        val elev by androidx.compose.animation.core.animateDpAsState(if (liftId == cardId) 10.dp else 0.dp, label = "lift")
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).shadow(elev, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(if (liftId == cardId) Raised else Tile).border(1.dp, if (liftId == cardId) Ink else Line, RoundedCornerShape(12.dp))
            .pointerInput(cardId) {
                var accumulated = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { accumulated = 0f; liftId = cardId },
                    onDragEnd = { liftId = null },
                    onDragCancel = { liftId = null },
                    onDrag = { change, drag ->
                        change.consume()
                        accumulated += drag.y
                        val from = st.cards.indexOfFirst { it.optString("id") == cardId }
                        if (from < 0) return@detectDragGesturesAfterLongPress
                        val to = when {
                            accumulated > 48 -> (from + 1).coerceAtMost(st.cards.lastIndex)
                            accumulated < -48 -> (from - 1).coerceAtLeast(0)
                            else -> from
                        }
                        if (to != from) {
                            st.cards.add(to, st.cards.removeAt(from)); liftId = cardId; accumulated = 0f
                        }
                    })
            }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⋮⋮", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(end = 2.dp))
                Box(Modifier.padding(start = 6.dp).size(8.dp).background(runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(o?.optString("accent") ?: "#888888")) }.getOrDefault(Muted), androidx.compose.foundation.shape.CircleShape))
                Text(sl(o?.optString("label") ?: k), Modifier.weight(1f).padding(start = 8.dp), color = Ink, fontWeight = FontWeight.Medium)
                if (k in timed) Text("${c.optInt("appearAtSec", 3)}s", color = Muted, fontSize = 12.sp)
                TextButton({ val at = st.cards.indexOfFirst { it.optString("id") == cardId }.takeIf { it >= 0 } ?: i; if (at in st.cards.indices) st.cards.removeAt(at) }) { Text(tr(R.string.ap_remove)) } }
            if (k in timed) { val maxAppearSb = (st.duration - 1).coerceAtLeast(1); val appearSb = c.optInt("appearAtSec", 3).coerceIn(1, maxAppearSb)
                Slider(appearSb.toFloat(), { v -> val at = st.cards.indexOfFirst { it.optString("id") == cardId }; if (at >= 0) st.cards[at] = JSONObject(st.cards[at].toString()).put("appearAtSec", v.toInt().coerceIn(1, maxAppearSb)) }, valueRange = 1f..maxAppearSb.toFloat()) }
            if (k in timed && trans != null) Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (t in 0 until trans.length()) { val tj = trans.getJSONObject(t); FilterChip(c.optString("transition") == tj.optString("id"), { val at = st.cards.indexOfFirst { it.optString("id") == cardId }; if (at >= 0) st.cards[at] = JSONObject(st.cards[at].toString()).put("transition", tj.optString("id")) }, { Text(sl(tj.optString("label")), fontSize = 12.sp) }) } }
            OutlinedTextField(c.optString("note"), { v -> val at = st.cards.indexOfFirst { it.optString("id") == cardId }; if (at >= 0) st.cards[at] = JSONObject(st.cards[at].toString()).put("note", v) }, Modifier.fillMaxWidth(), placeholder = { Text(sl(o?.optString("desc").orEmpty()), fontSize = 13.sp) }, singleLine = true, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
        } }
    val groups = data.optJSONArray("SCENE_ADD_GROUPS") ?: return
    for (g in 0 until groups.length()) { val gj = groups.getJSONObject(g); val ids = gj.optJSONArray("ids") ?: continue
        Text(sl(gj.optString("title")), color = Muted.copy(alpha = .75f), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (x in 0 until ids.length()) { val id = ids.optString(x); val o = byId[id] ?: continue
            AssistChip({ st.cards.add(JSONObject().put("id", "sc_${id}_${System.currentTimeMillis() % 100000}").put("kind", id).apply { if (id in timed) put("appearAtSec", 3).put("transition", "seamless") }) }, { Text("+ " + sl(o.optString("label")), fontSize = 12.sp) }) } } }
}

private val SCENE_EN = mapOf("منتج" to "Product", "البطل البصري للإعلان" to "The visual hero of the ad", "شخصية" to "Character", "الممثل على الكاميرا" to "On-camera talent", "مكان" to "Location", "موقع التصوير الأساسي" to "Main set", "شخصية إضافية" to "Extra character", "تظهر عند الثانية التي تختارها" to "Enters at the second you pick", "مكان إضافي" to "Extra location", "انتقال للموقع عند ثانية محددة" to "Cuts to a new set at a set second", "شعار العلامة" to "Brand logo", "قفل هوية في الكرت أو المنتج" to "Locks identity on the card or product", "الإطار الأول" to "First frame", "قفل أول لقطة" to "Locks the opening shot", "الإطار الأخير" to "Last frame", "قفل نهاية المشهد" to "Locks the closing shot", "إكسسوار" to "Prop", "عنصر يُمسك أو يُعرض" to "Something held or shown", "تغليف" to "Packaging", "علبة أو زجاجة المنتج" to "The box or bottle", "مرجع لون" to "Colour reference", "لوحة ألوان العلامة" to "Brand palette", "نص على الشاشة" to "On-screen text", "سطر واحد مقروء أو لا شيء" to "One legible line, or none", "كرت النهاية" to "End card", "شعار + دعوة في آخر ثانية" to "Logo and call to action in the last second", "قبل" to "Before", "المشكلة قبل المنتج" to "The problem before the product", "بعد" to "After", "النتيجة بعد الاستخدام" to "The result after use", "منتج ثانٍ" to "Second product", "يظهر لاحقاً في المشهد" to "Appears later in the shot", "سيارة" to "Vehicle", "مركبة تدخل أو تُعرض" to "A car enters or is shown", "حيوان أليف" to "Pet", "رفيق في المشهد" to "A companion in the scene", "مجموعة" to "Crowd", "حضور بشري حول البطل" to "People around the hero", "لقطة تفاصيل" to "Detail shot", "ماكرو أو قصة بصرية جانبية" to "Macro or a visual side story", "طقس" to "Weather", "مطر أو ضباب عند ثانية" to "Rain or fog at a set second", "تحول الوقت" to "Time shift", "من نهار إلى ليل داخل المشهد" to "Day to night within the shot", "هاتف في اليد" to "Phone in hand", "شاشة حقيقية مقروءة" to "A real, legible screen", "الأساس" to "Basics", "ظهور عند ثانية" to "Timed entrances", "هوية وتكوين" to "Identity and framing", "قصة وإغلاق" to "Story and close", "عالم المشهد" to "Scene world", "انتقال سلس" to "Seamless", "يدخل إلى الكادر" to "Walks in", "يخرج من الكادر" to "Walks out", "كشف درامي" to "Reveal", "قص متطابق" to "Match cut", "بان إلى المشهد" to "Pan in", "تحول المكان" to "Morph", "سحب فوكاس" to "Focus pull", "دوران يكشف" to "Orbit reveal")
private var slEn = false
private fun sl(s: String) = if (slEn) SCENE_EN[s] ?: s else s

/** Web najeAd/AdDnaPanel: platform (sets the frame), spoken language and dialect, from adDnaEngine. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun DnaBar(st: AdPro) {
    val ctx = LocalContext.current
    @Composable fun c(n: String) = remember(n) { runCatching { org.json.JSONArray(CvJs.const(ctx, "DNA.$n")) }.getOrDefault(org.json.JSONArray()) }
    fun lbl(o: JSONObject): String { val l = o.optString("label"); if (!Lang.en) return l
        when (o.optString("id")) { "general" -> return "General / multi-platform"; "tv_commercial" -> return "TV and digital screens" }
        return if (l.firstOrNull()?.let { it < '\u0600' } == true) l.substringBefore(" (") else Regex("\\(([^)]*)\\)").find(l)?.groupValues?.get(1) ?: l }
    val plats = c("PLATFORM_OPTIONS"); val langs = c("LANGUAGE_OPTIONS")
    val dialects = remember(st.dna["language"]) { runCatching { JSONObject(CvJs.const(ctx, "DNA.DIALECT_OPTIONS")).optJSONArray(st.dna["language"] ?: if (Lang.en) "en" else "ar") }.getOrNull() ?: org.json.JSONArray() }
    @Composable fun group(title: Int, a: org.json.JSONArray, key: String, def: String, onPick: (JSONObject) -> Unit = {}) {
        Text(tr(title), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); val id = o.optString("id")
                FilterChip((st.dna[key] ?: def) == id, { st.dna[key] = id; onPick(o) }, { Text(lbl(o), fontSize = 12.sp) }) } } }
    group(R.string.ap_platform, plats, "platform", "general") { o -> o.optString("defaultRatio").takeIf { it.isNotBlank() }?.let { st.aspect = it } }
    group(R.string.ap_language, langs, "language", if (Lang.en) "en" else "ar") { st.dna.remove("dialect") }
    if (dialects.length() > 1) group(R.string.ap_dialect, dialects, "dialect", dialects.getJSONObject(0).optString("id"))
}


/** web CastingRoom/LocationScout/CastBoard uploads: your own talent, location and product photo (+ product name). */
@Composable fun AdUploads(st: AdPro) {
    val ctx = LocalContext.current; val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun pick(set: (String) -> Unit) = { u: android.net.Uri? ->
        if (u != null) scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val s = encodeImage(ctx, u)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { set(s) }
            } catch (e: Throwable) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(ctx, e.message ?: if (Lang.en) "Couldn't read this image" else "تعذر قراءة الصورة", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        Unit
    }
    val pc = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent(), pick { st.customChar = it })
    val pl = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent(), pick { st.customLoc = it })
    val pp = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent(), pick { st.productImg = it })
    Text(WebData.t(ctx, "adui.uploadProduct"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
    OutlinedTextField(st.productName, { st.productName = it.take(80) }, Modifier.fillMaxWidth(), label = { Text(if (Lang.en) "Product name" else "اسم المنتج") }, singleLine = true, shape = RoundedCornerShape(12.dp))
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UploadTile(st.productImg, if (Lang.en) "Product" else "المنتج", Modifier.weight(1f), { st.productImg = null }) { pp.launch("image/*") }
        UploadTile(st.customChar, WebData.t(ctx, "adui.attachedCharacter"), Modifier.weight(1f), { st.customChar = null }) { pc.launch("image/*") }
        UploadTile(st.customLoc, WebData.t(ctx, "adui.attachedPlace"), Modifier.weight(1f), { st.customLoc = null }) { pl.launch("image/*") } }
}

@Composable private fun UploadTile(b64: String?, label: String, m: Modifier, clear: () -> Unit, add: () -> Unit) {
    val decoded = remember(b64) { b64?.let { runCatching { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }.getOrNull() } }
    Column(m.clip(RoundedCornerShape(12.dp)).border(1.dp, if (b64 != null) Ink else Line, RoundedCornerShape(12.dp)).adClickable(onClick = add), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Raised), contentAlignment = Alignment.Center) {
            if (decoded != null) { coil.compose.AsyncImage(decoded, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                IconButton(clear, Modifier.align(Alignment.TopEnd).size(28.dp)) { Icon(Icons.Outlined.Close, null, Modifier.size(14.dp), tint = Ink) } }
            else Icon(Icons.Outlined.AddPhotoAlternate, null, tint = Muted) }
        Text(label, fontSize = 11.sp, color = Ink, maxLines = 1, modifier = Modifier.padding(6.dp)) }
}

/** Image → base64 JPEG, longest side ≤ 1280 (the web strips the data-URL prefix the same way).
 * Callers must run this on Dispatchers.IO and surface the thrown message to the user. */
fun encodeImage(ctx: Context, u: android.net.Uri): String {
    if (Lang.en.not()) Unit // keep Lang reference stable; messages below are Arabic-first on purpose
    val stream = ctx.contentResolver.openInputStream(u) ?: error("تعذر فتح الصورة")
    val bytes = stream.use { it.readBytes() }
    if (bytes.isEmpty()) error("تعذر فتح الصورة")
    if (bytes.size > 15_000_000) error("حجم الصورة كبير جداً")
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("صيغة الصورة غير مدعومة")
    var sample = 1
    while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 1280) sample *= 2
    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
    val bm = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        ?: error("صيغة الصورة غير مدعومة")
    try {
        val sc = minOf(1f, 1280f / maxOf(bm.width, bm.height))
        val w = (bm.width * sc).toInt().coerceAtLeast(1); val h = (bm.height * sc).toInt().coerceAtLeast(1)
        val scaled = if (sc >= 1f) bm else android.graphics.Bitmap.createScaledBitmap(bm, w, h, true)
        try {
            val out = java.io.ByteArrayOutputStream()
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
            return android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
        } finally {
            if (scaled !== bm) scaled.recycle()
        }
    } finally {
        bm.recycle()
    }
}

/** Longest-side cap shared by the ad image path; pure for unit tests. */
internal fun adScaledDims(w: Int, h: Int, maxSide: Int = 1280): Pair<Int, Int> {
    if (w <= 0 || h <= 0) error("صيغة الصورة غير مدعومة")
    val sc = minOf(1f, maxSide.toFloat() / maxOf(w, h))
    return ((w * sc).toInt().coerceAtLeast(1) to (h * sc).toInt().coerceAtLeast(1))
}

/** Clamp per-card entrance seconds after a duration change; pure for unit tests. */
internal fun clampAppearAtSec(v: Int, durationSec: Int): Int =
    v.coerceIn(1, (durationSec - 1).coerceAtLeast(1))

internal fun clampAdCards(cards: MutableList<JSONObject>, durationSec: Int) {
    val maxAppear = (durationSec - 1).coerceAtLeast(1)
    for (i in cards.indices) {
        val c = cards[i]
        if (c.has("appearAtSec")) cards[i] = JSONObject(c.toString()).put("appearAtSec", c.optInt("appearAtSec", 3).coerceIn(1, maxAppear))
    }
}

/** Naje Ad client estimate: one point per second (10s = 10 … 40s = 40). Resolution
 * intentionally does not multiply — access to higher resolutions is gated by
 * [needVideo]/[locked], not by a price multiplier. The server remains the final
 * authority for the actual charge; [res] and [data] are kept so callers pass the
 * same pricing context the server uses and future resolution pricing needs no call-site change. */
fun adPoints(durationSec: Int, res: String, data: JSONObject?): Int {
    if (res.isEmpty() && data == null) Unit // keep pricing-context params referenced without changing behaviour
    return durationSec.coerceIn(10, 40)
}

// ===================== Naje Ad stage: matches the live web page (talent → location → style → scene board → panels → duration → direction → script → produce) =====================

class AdCustom(val name: String, val note: String)

/** One stacked-card carousel (web CastingRoom / LocationScout / StyleGallery / CastBoard): the centre card is large and upright, neighbours sit behind it, smaller and tilted. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun StackDeck(count: Int, state: androidx.compose.foundation.pager.PagerState, cardH: androidx.compose.ui.unit.Dp = 270.dp, card: @Composable (Int, Boolean) -> Unit) {
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(state) { var last = state.currentPage; snapshotFlow { state.currentPage }.collect { p -> if (p != last) { last = p; Haptic.segment(view) } } }
    Box(Modifier.fillMaxWidth().field(18.dp).padding(vertical = 18.dp)) {
        androidx.compose.foundation.pager.HorizontalPager(state, Modifier.fillMaxWidth().height(cardH), contentPadding = PaddingValues(horizontal = 88.dp), pageSpacing = (-28).dp, beyondViewportPageCount = 2) { p ->
            val off = ((state.currentPage - p) + state.currentPageOffsetFraction).coerceIn(-2f, 2f); val a = kotlin.math.abs(off)
            Box(Modifier.fillMaxSize().zIndexCompat(1f - a).graphicsLayer { scaleX = 1f - .2f * a.coerceAtMost(1f); scaleY = scaleX; rotationZ = off * 5f; alpha = 1f - .35f * a.coerceAtMost(1.5f) }) { card(p, a < .5f) } }
    }
    Text("\u2066${state.currentPage + 1} / $count\u2069", Modifier.fillMaxWidth().padding(top = 8.dp), color = Muted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
}
private fun Modifier.zIndexCompat(z: Float) = this.zIndex(z)

@Composable private fun StagePanel(title: String, sub: String? = null, counter: String? = null, action: (@Composable () -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).tile(18.dp).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp); sub?.let { Text(it, color = Muted, fontSize = 12.sp) } }
            counter?.let { Text("\u2066$it\u2069", Modifier.clip(RoundedCornerShape(8.dp)).background(Tile).padding(horizontal = 8.dp, vertical = 3.dp), color = Ink, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace) }
            action?.invoke() }
        Spacer(Modifier.height(10.dp)); body() }

@Composable private fun SearchBox(v: String, hint: String, on: (String) -> Unit) =
    OutlinedTextField(v, on, Modifier.fillMaxWidth().heightIn(min = 48.dp), placeholder = { Text(hint, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(18.dp)) }, singleLine = true, shape = RoundedCornerShape(12.dp), textStyle = MaterialTheme.typography.bodyMedium)

@Composable private fun DropSel(label: String, opts: List<Pair<String?, String>>, sel: String?, m: Modifier, on: (String?) -> Unit) { var open by remember { mutableStateOf(false) }
    Box(m) { Button({ open = true }, Modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(12.dp)), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Field, contentColor = Ink), elevation = null, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Text(opts.firstOrNull { it.first == sel }?.second ?: label, Modifier.weight(1f), color = Ink, fontSize = 13.sp, maxLines = 1); Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp), tint = Muted) }
        DropdownMenu(open, { open = false }) { opts.forEach { (id, n) -> DropdownMenuItem({ Text(n) }, { on(id); open = false }, trailingIcon = if (id == sel) ({ Icon(Icons.Outlined.Check, null, Modifier.size(16.dp)) }) else null) } } } }

@Composable private fun UploadCard(label: String, b64: String?, tint: androidx.compose.ui.graphics.Color, onPick: () -> Unit) {
    val decoded = remember(b64) { b64?.let { runCatching { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }.getOrNull() } }
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(tint).border(1.dp, Ink.copy(alpha = .8f), RoundedCornerShape(16.dp)).adClickable(onClick = onPick).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.width(18.dp).height(3.dp).background(Ink, RoundedCornerShape(2.dp))); Text("  " + WebData.t(LocalContext.current, "adui.attachSwipe") + "  ", fontSize = 10.sp, color = Ink); Box(Modifier.width(18.dp).height(3.dp).background(Ink, RoundedCornerShape(2.dp))) }
        Box(Modifier.fillMaxSize().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).dashed(Muted), contentAlignment = Alignment.Center) {
            if (decoded != null) coil.compose.AsyncImage(decoded, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            else Column(horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Raised), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.FileUpload, null, Modifier.size(18.dp), tint = Ink) }
                Text(label, Modifier.padding(10.dp), fontSize = 11.sp, color = Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 15.sp) } } }
}

private fun Modifier.dashed(c: androidx.compose.ui.graphics.Color) = this.drawBehind {
    drawRoundRect(c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f))), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())) }

@Composable private fun PhotoCard(url: String?, title: String, sub: String, selected: Boolean, front: Boolean, badge: String?, cta: String, onChoose: () -> Unit) =
    Column(Modifier.fillMaxSize().then(if (selected) Modifier.option(true, 16.dp, Tungsten, 1.5.dp) else Modifier.tile(16.dp)).padding(6.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(Raised)) {
            if (url != null) coil.compose.AsyncImage(url, title, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            val tag = if (selected) "✓ " + (if (Lang.en) "Selected" else "مختار") else badge
            tag?.let { Text(it, Modifier.padding(6.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.background.copy(alpha = .88f)).padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 9.sp, color = Ink) } }
        Text(title, Modifier.padding(top = 5.dp, start = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1)
        if (front && sub.isNotBlank()) Text(sub, Modifier.padding(start = 2.dp), fontSize = 10.sp, color = Muted, maxLines = 1)
        Box(
            Modifier.fillMaxWidth().padding(top = 5.dp).height(28.dp).clip(RoundedCornerShape(8.dp))
                .background(if (front) Ink else Raised).adClickable(onClick = onChoose),
            contentAlignment = Alignment.Center,
        ) { Text(cta, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (front) MaterialTheme.colorScheme.background else Muted) } }

private val AGE_EN = mapOf("young_adult" to "18–25", "adult_26_35" to "26–35", "adult_36_45" to "36–45", "adult_46_55" to "46–55", "senior_56_65" to "56–65", "senior_66_plus" to "66+")

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable fun AdStage(st: AdPro, script: String, onScript: (String) -> Unit, style: AdOpt?, onStyle: (AdOpt?) -> Unit, cast: AdOpt?, onCast: (AdOpt?) -> Unit, loc: AdOpt?, onLoc: (AdOpt?) -> Unit, preview: Boolean) {
    CompositionLocalProvider(LocalIndication provides AdNoIndication, LocalRippleConfiguration provides null) {
    val ctx = LocalContext.current; val data = remember { WebData.load(ctx, "lib__omniAd") }; slEn = Lang.en
    val ioScope = androidx.compose.runtime.rememberCoroutineScope()
    @Composable fun pickImg(set: (String) -> Unit) = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { u ->
        if (u != null) ioScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val s = encodeImage(ctx, u)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { set(s) }
            } catch (e: Throwable) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(ctx, e.message ?: if (Lang.en) "Couldn't read this image" else "تعذر قراءة الصورة", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val pc = pickImg { st.customChar = it; onCast(null) }; val pl = pickImg { st.customLoc = it; onLoc(null) }; val pp = pickImg { st.productImg = it }
    // ---- Talent ----
    val avReg = remember { WebData.load(ctx, "data__avatars__avatarRegistry") }; val regAr = remember { WebData.load(ctx, "data__avatars__avatarRegionLabels").optJSONObject("REGION_LABEL_AR") }
    val registryMissing = remember(avReg) { avReg.optJSONObject("AVATAR_REGISTRY") == null || avReg.optJSONArray("AVATAR_REGIONS") == null }
    val avatars = remember(avReg) { avReg.optJSONObject("AVATAR_REGISTRY")?.let { r -> r.keys().asSequence().mapNotNull { k -> runCatching { r.getJSONObject(k) }.getOrNull() }.toList() }.orEmpty()
        .ifEmpty { AD_AVATARS.map { JSONObject().put("id", it.id).put("name", it.name).put("profession", it.sub) } } }
    val regs = remember(avReg) { avReg.optJSONArray("AVATAR_REGIONS")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty() }
    var q by remember { mutableStateOf("") }; var region by remember { mutableStateOf<String?>(null) }; var age by remember { mutableStateOf<String?>(null) }
    val avF = remember(avatars, region, age, q) { avatars.filter { a -> (region == null || a.optString("visualRegion").startsWith(region!!)) && (age == null || a.optString("ageGroup") == age) && (q.isBlank() || a.optString("name").contains(q, true) || a.optString("profession").contains(q, true)) } }
    val tp = androidx.compose.foundation.pager.rememberPagerState(if (preview) 2 else 0) { avF.size + 1 }
    LaunchedEffect(avF.size) { if (tp.currentPage !in 0..avF.size) tp.scrollToPage(0) }
    if (registryMissing) Text(WebData.t(ctx, "adui.loadFail", if (Lang.en) "Couldn't load ad options — showing built-in choices" else "تعذر تحميل خيارات الإعلان — نعرض الخيارات الأساسية"), color = Muted, fontSize = 12.sp)
    StagePanel(WebData.t(ctx, "adui.character"), WebData.t(ctx, "adui.characterHint"), "${tp.currentPage + 1} / ${avF.size + 1}") {
        SearchBox(q, WebData.t(ctx, "adui.searchTalent")) { q = it }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Icons.Outlined.FilterAlt, null, Modifier.size(18.dp), tint = Muted)
            DropSel(WebData.t(ctx, "adui.allRegions"), listOf<Pair<String?, String>>(null to WebData.t(ctx, "adui.allRegions")) + regs.map { it to (if (Lang.en) it else regAr?.optString(it) ?: it) }, region, Modifier.weight(1f)) { region = it }
            DropSel(WebData.t(ctx, "adui.ageAll"), listOf<Pair<String?, String>>(null to WebData.t(ctx, "adui.ageAll")) + AGE_EN.map { it.key to it.value }, age, Modifier.weight(1f)) { age = it } }
        Spacer(Modifier.height(10.dp))
        StackDeck(avF.size + 1, tp) { p, front -> if (p == 0) UploadCard(WebData.t(ctx, "adui.uploadTalent"), st.customChar, Tile) { pc.launch("image/*") }
            else { val a = avF.getOrNull(p - 1) ?: return@StackDeck; val id = a.optString("id"); PhotoCard(BuildConfig.API_BASE + "/avatars/$id.jpg", a.optString("name"), a.optString("profession"), cast?.id == id, front, null, WebData.t(ctx, "adui.choose")) { onCast(if (cast?.id == id) null else AdOpt(id, a.optString("name"), a.optString("profession"))); st.customChar = null } } } }
    // ---- Location ----
    val locReg = remember { WebData.load(ctx, "data__locations__locationRegistry") }; val catAr = remember { WebData.load(ctx, "data__locations__locationCategoryLabels").optJSONObject("CATEGORY_LABEL_AR") }
    val locs = remember(locReg) { locReg.optJSONObject("LOCATION_REGISTRY")?.let { r -> r.keys().asSequence().mapNotNull { k -> runCatching { r.getJSONObject(k) }.getOrNull() }.toList() }.orEmpty()
        .ifEmpty { AD_LOCATIONS.map { JSONObject().put("id", it.id).put("name", it.name).put("category", it.sub) } } }
    val cats = remember(locReg) { locReg.optJSONArray("LOCATION_CATEGORIES")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty() }
    var lq by remember { mutableStateOf("") }; var cat by remember { mutableStateOf<String?>(null) }
    val lF = remember(locs, cat, lq) { locs.filter { (cat == null || it.optString("category") == cat) && (lq.isBlank() || it.optString("name").contains(lq, true)) } }
    val lp = androidx.compose.foundation.pager.rememberPagerState(if (preview) 1 else 0) { lF.size + 1 }
    LaunchedEffect(lF.size) { if (lp.currentPage !in 0..lF.size) lp.scrollToPage(0) }
    StagePanel(WebData.t(ctx, "adui.place"), WebData.t(ctx, "adui.placeHint"), "${lp.currentPage + 1} / ${lF.size + 1}") {
        SearchBox(lq, WebData.t(ctx, "adui.searchPlace")) { lq = it }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Icons.Outlined.FilterAlt, null, Modifier.size(18.dp), tint = Muted)
            DropSel(WebData.t(ctx, "adui.allCategories"), listOf<Pair<String?, String>>(null to WebData.t(ctx, "adui.allCategories")) + cats.map { it to (if (Lang.en) it else catAr?.optString(it) ?: it) }, cat, Modifier.weight(1f)) { cat = it } }
        Spacer(Modifier.height(10.dp))
        StackDeck(lF.size + 1, lp) { p, front -> if (p == 0) UploadCard(WebData.t(ctx, "adui.uploadPlace"), st.customLoc, Tile) { pl.launch("image/*") }
            else { val l = lF.getOrNull(p - 1) ?: return@StackDeck; val id = l.optString("id"); PhotoCard(BuildConfig.API_BASE + "/locations/$id.webp", l.optString("name"), "", loc?.id == id, front, WebData.t(ctx, "adui.approved"), WebData.t(ctx, "adui.choose")) { onLoc(if (loc?.id == id) null else AdOpt(id, l.optString("name"), l.optString("category"))); st.customLoc = null } } } }
    // ---- Ad style ----
    val styles = remember { WebData.load(ctx, "data__adStyles").optJSONArray("AD_STYLES")?.let { a -> (0 until a.length()).mapNotNull { i -> runCatching { a.getJSONObject(i) }.getOrNull() } }.orEmpty()
        .ifEmpty { AD_STYLES.map { JSONObject().put("id", it.id).put("name", it.name).put("desc", it.sub) } } }
    var sq by remember { mutableStateOf("") }; val sF = remember(styles, sq, Lang.en) { styles.filter { sq.isBlank() || it.optString("name").contains(sq, true) || WebData.t(ctx, "adui.style." + it.optString("id"), "").contains(sq, true) } }
    val sp = androidx.compose.foundation.pager.rememberPagerState { sF.size.coerceAtLeast(1) }
    LaunchedEffect(sF.size) { if (sF.isEmpty() || sp.currentPage !in sF.indices) sp.scrollToPage(0) }
    fun sName(o: JSONObject) = WebData.t(ctx, "adui.style." + o.optString("id"), o.optString("name"))
    StagePanel(WebData.t(ctx, "adui.styleTitle"), WebData.t(ctx, "adui.styleCurrent") + " " + (style?.let { s -> styles.firstOrNull { it.optString("id") == s.id }?.let(::sName) } ?: WebData.t(ctx, "adui.stylePick")), if (sF.isEmpty()) "0 / 0" else "${(sp.currentPage + 1).coerceAtMost(sF.size)} / ${sF.size}") {
        SearchBox(sq, WebData.t(ctx, "adui.searchStyle")) { sq = it }; Spacer(Modifier.height(10.dp))
        if (sF.isEmpty()) {
            Text(if (Lang.en) "No matching styles" else "لا توجد أنماط مطابقة", color = Muted, fontSize = 12.sp)
        } else StackDeck(sF.size, sp) { p, front -> val o = sF.getOrNull(p) ?: return@StackDeck; val id = o.optString("id")
            PhotoCard(BuildConfig.API_BASE + o.optString("image"), sName(o), WebData.t(ctx, "adui.styleDesc.$id", o.optString("desc")), style?.id == id, front, null, WebData.t(ctx, "adui.adoptStyle")) { onStyle(if (style?.id == id) null else AD_STYLES.firstOrNull { it.id == id } ?: AdOpt(id, sName(o), "")) } } }
    // ---- Scene board: product / talent / location + timed cards + an Add card that is always there ----
    val opts = remember(data) { data.optJSONArray("SCENE_ADD_OPTIONS") }
    val byId = remember(opts) { (0 until (opts?.length() ?: 0)).associate { opts!!.getJSONObject(it).let { o -> o.optString("id") to o } } }
    val timed = remember(data) { data.optJSONArray("TIMED_SCENE_KINDS")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet() }
    var adding by remember { mutableStateOf(preview && PreviewFlags.sub == "fadd") }
    val slots = 3 + st.cards.size + 1; val bp = androidx.compose.foundation.pager.rememberPagerState { slots }
    LaunchedEffect(st.cards.size) { val last = (st.cards.size + 3).coerceAtLeast(0); if (bp.currentPage > last) bp.scrollToPage(last) }
    StagePanel(WebData.t(ctx, "adui.boardTitle"), if (Lang.en) "Swipe the cards. Add is always there — talent or place appears at the second you choose." else "اسحب الكروت. الإضافة موجودة دائماً — الشخصية أو المكان تظهر في الثانية التي تختارها.", "${(bp.currentPage + 1).coerceAtMost(slots)} / $slots") {
        StackDeck(slots, bp, 250.dp) { p, front -> when (p) {
            0 -> if (st.productImg == null) UploadCard(WebData.t(ctx, "adui.uploadProduct"), null, Tile) { pp.launch("image/*") } else SlotCard(sl("منتج"), st.productImg, null, Tungsten) { st.productImg = null }
            1 -> if (cast == null && st.customChar == null) UploadCard(WebData.t(ctx, "adui.uploadCharacter"), null, Tile) { pc.launch("image/*") } else SlotCard(WebData.t(ctx, "adui.kind.character"), st.customChar, cast?.let { BuildConfig.API_BASE + "/avatars/${it.id}.jpg" }, Tungsten) { onCast(null); st.customChar = null }
            2 -> if (loc == null && st.customLoc == null) UploadCard(WebData.t(ctx, "adui.uploadLocation"), null, Tile) { pl.launch("image/*") } else SlotCard(WebData.t(ctx, "adui.kind.location"), st.customLoc, loc?.let { BuildConfig.API_BASE + "/locations/${it.id}.webp" }, Tungsten) { onLoc(null); st.customLoc = null }
            slots - 1 -> Column(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).dashed(Ink).adClickable { adding = true }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Icon(Icons.Outlined.Add, null, tint = Ink); Text(WebData.t(ctx, "adui.addSwipe"), fontSize = 12.sp, color = Ink) }
            else -> { val c = st.cards.getOrNull(p - 3) ?: return@StackDeck; val o = byId[c.optString("kind")]; SlotCard(sl(o?.optString("label") ?: c.optString("kind")), null, null, runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(o?.optString("accent") ?: "#888888")) }.getOrDefault(Muted), sub = sl(o?.optString("desc").orEmpty()) + (if (c.optString("kind") in timed) " · ${c.optInt("appearAtSec", 3)}s" else "")) { val at = st.cards.indexOfFirst { it.optString("id") == c.optString("id") }; if (at >= 0) st.cards.removeAt(at) } } } }
        val cur = bp.currentPage - 3; if (cur in st.cards.indices) { val c = st.cards[cur]; val k = c.optString("kind"); val trans = data.optJSONArray("SCENE_TRANSITIONS")
            if (k in timed) { val maxAppear = (st.duration - 1).coerceAtLeast(1); val appear = c.optInt("appearAtSec", 3).coerceIn(1, maxAppear)
                Text((if (Lang.en) "Appears at " else "يظهر عند الثانية ") + appear + "s", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                Slider(appear.toFloat(), { v -> st.cards[cur] = JSONObject(c.toString()).put("appearAtSec", v.toInt().coerceIn(1, maxAppear)) }, valueRange = 1f..maxAppear.toFloat(), colors = SliderDefaults.colors(thumbColor = Tungsten, activeTrackColor = Tungsten))
                if (trans != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (t in 0 until trans.length()) { val tj = trans.getJSONObject(t); OptChip(c.optString("transition") == tj.optString("id"), sl(tj.optString("label"))) { st.cards[cur] = JSONObject(c.toString()).put("transition", tj.optString("id")) } } } }
            OutlinedTextField(c.optString("note"), { v -> st.cards[cur] = JSONObject(c.toString()).put("note", v) }, Modifier.fillMaxWidth().padding(top = 8.dp), placeholder = { Text(sl(byId[k]?.optString("desc").orEmpty()), fontSize = 13.sp) }, singleLine = true, shape = RoundedCornerShape(12.dp)) }
        if (bp.currentPage == 0) OutlinedTextField(st.productName, { st.productName = it.take(80) }, Modifier.fillMaxWidth().padding(top = 10.dp), placeholder = { Text(if (Lang.en) "Product name" else "اسم المنتج", fontSize = 13.sp) }, singleLine = true, shape = RoundedCornerShape(12.dp)) }
    if (adding) ModalBottomSheet({ adding = false }, containerColor = Tile) { Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScrollCompat()) {
        val groups = data.optJSONArray("SCENE_ADD_GROUPS"); if (groups != null) for (g in 0 until groups.length()) { val gj = groups.getJSONObject(g); val ids = gj.optJSONArray("ids") ?: continue
            Text(sl(gj.optString("title")), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
            for (x in 0 until ids.length()) { val id = ids.optString(x); val o = byId[id] ?: continue; if (id in listOf("product", "character", "location")) continue
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).adClickable { st.cards.add(JSONObject().put("id", "sc_${id}_${System.currentTimeMillis() % 100000}").put("kind", id).apply { if (id in timed) put("appearAtSec", 3).put("transition", "seamless") }); adding = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(o.optString("accent"))) }.getOrDefault(Muted), androidx.compose.foundation.shape.CircleShape))
                    Column(Modifier.padding(start = 10.dp)) { Text(sl(o.optString("label")), color = Ink, fontSize = 14.sp); Text(sl(o.optString("desc")), color = Muted, fontSize = 12.sp) } } } } } }
    // ---- Quality + aspect ----
    StagePanel(WebData.t(ctx, "adui.quality")) { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val res = data.optJSONArray("OMNI_RESOLUTIONS"); if (res != null) for (i in 0 until res.length()) { val r = res.getJSONObject(i); val id = r.optString("id"); val need = needVideo(st.duration, id); val lk = locked(need)
            OptChip(st.resolution == id, r.optString("name") + "  ·  " + adPoints(st.duration, id, data), lock = lk) { if (lk) PayGate.show = true else st.resolution = id } } } }
    StagePanel(WebData.t(ctx, "adui.aspect")) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Triple("9:16", "adui.portrait", "TikTok · Reels · Shorts · Snap · Stories"), Triple("16:9", "adui.landscape", "YouTube · TV · Web")).forEach { (id, k, sub) -> val on = st.aspect == id
            Column(Modifier.weight(1f).option(on, 12.dp, Ink, 1.5.dp).adClickable { st.aspect = id }.padding(12.dp)) {
                Text(WebData.t(ctx, k) + "  " + id, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text(sub, color = Muted, fontSize = 10.sp, maxLines = 1) } } } }
    // ---- Option panels: single-select chips + "Add" (custom option modal) ----
    var addTo by remember { mutableStateOf<Pair<String, String>?>(if (preview && PreviewFlags.sub == "fmodal") "marketingGoal" to WebData.t(ctx, "adui.goal") else null) }
    val panels = listOf("hookStyle" to listOf("hookStyle"), "cameraMotion" to listOf("cameraMotion"), "lighting" to listOf("lighting"), "pace" to listOf("pace"), "colorGrade" to listOf("colorGrade"), "productPlacement" to listOf("productPlacement"),
        "marketingGoal" to listOf("marketingGoal"), "audioMode" to listOf("audioMode"), "voiceCast" to listOf("voiceCast", "musicEnergy"), "cta" to listOf("cta"))
    panels.forEach { (pk, keys) -> val g0 = GROUPS.first { it.key == pk }; val title = WebData.t(ctx, g0.title)
        StagePanel(title, action = { AddBtn { addTo = pk to title } }) { keys.forEach { key -> val g = GROUPS.first { it.key == key }; val arr = data.optJSONArray(g.list) ?: return@forEach
            FlowRow(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); val id = o.optString("id"); OptChip(st.pick[key] == id, WebData.t(ctx, g.label + id, o.optString("label"))) { if (st.pick[key] == id) st.pick.remove(key) else st.pick[key] = id } }
                if (key == keys.first()) st.custom[pk]?.forEach { c -> val id = "custom:" + c.name; OptChip(st.pick[key] == id, c.name) { if (st.pick[key] == id) st.pick.remove(key) else st.pick[key] = id } } } } } }
    StagePanel(WebData.t(ctx, "adui.dialogueLang"), action = { AddBtn { addTo = "dialogue" to WebData.t(ctx, "adui.dialogueLang") } }) { FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("ar" to "Arabic", "en" to "English", "fr" to "French", "es" to "Spanish", "tr" to "Turkish", "de" to "German").forEach { (id, n) -> val cur = st.dna["language"] ?: if (Lang.en) "en" else "ar"
            OptChip(cur == id, WebData.t(ctx, "adui.lang.$id", n)) { st.dna["language"] = id } }
        st.custom["dialogue"]?.forEach { c -> OptChip(st.dna["language"] == c.name, c.name) { st.dna["language"] = c.name } } } }
    // ---- Duration ----
    StagePanel(WebData.t(ctx, "adui.duration")) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(10, 20, 30, 40).forEach { d -> val need = needVideo(d, st.resolution); val lk = locked(need)
        OptChip(st.duration == d, "${d}s", lock = lk) { if (lk) PayGate.show = true else { st.duration = d; clampAdCards(st.cards, d); st.rebuildBeats(d) } } } } }
    // ---- Model direction ----
    StagePanel(WebData.t(ctx, "adui.modelGuide")) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { listOf(5, 10, 20, 40).forEach { iv -> OptChip(st.beatInterval == iv, WebData.t(ctx, "adui.beat.$iv")) { st.beatInterval = if (st.beatInterval == iv) null else iv; st.rebuildBeats(st.duration) } } }
        st.beats.forEachIndexed { i, b -> Column(Modifier.fillMaxWidth().padding(top = 8.dp).tile(12.dp).padding(10.dp)) {
            Text(WebData.t(ctx, "adui.beatRange").replace("{{from}}", "${b.first}").replace("{{to}}", "${b.second}"), color = Muted, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            OutlinedTextField(b.third, { t -> st.beats[i] = b.copy(third = t.take(400)) }, Modifier.fillMaxWidth().padding(top = 4.dp), placeholder = { Text(WebData.t(ctx, "adui.beatPlaceholder"), fontSize = 13.sp) }, shape = RoundedCornerShape(10.dp), maxLines = 3) } } }
    Text(WebData.t(ctx, "adui.omniPolicy"), color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 12.dp))
    // ---- Ad script ----
    StagePanel(WebData.t(ctx, "adui.scriptLabel")) { OutlinedTextField(script, onScript, Modifier.fillMaxWidth().heightIn(min = 110.dp), placeholder = { Text(if (Lang.en) "Describe your idea, product and audience…" else "صف فكرتك ومنتجك وجمهورك…", fontSize = 13.sp) }, shape = RoundedCornerShape(12.dp)) }
    DnaBar(st)
    addTo?.let { (key, title) -> var n by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
        AlertDialog({ addTo = null }, containerColor = Tile, title = { Text(WebData.t(ctx, "adui.addTo").replace("{{title}}", title), fontSize = 16.sp) }, text = { Column {
                Text(WebData.t(ctx, "adui.visibleName"), color = Muted, fontSize = 12.sp); OutlinedTextField(n, { n = it.take(40) }, Modifier.fillMaxWidth(), placeholder = { Text(if (Lang.en) "Example: Ramadan launch" else "مثال: إطلاق رمضان") }, singleLine = true, shape = RoundedCornerShape(10.dp))
                Text(WebData.t(ctx, "adui.modelWillDo"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)); OutlinedTextField(note, { note = it.take(300) }, Modifier.fillMaxWidth().heightIn(min = 80.dp), placeholder = { Text(if (Lang.en) "A short note added to the direction" else "ملاحظة قصيرة تُضاف إلى التوجيه") }, shape = RoundedCornerShape(10.dp)) } },
            confirmButton = { Button({ if (n.isNotBlank()) { st.custom[key] = (st.custom[key] ?: emptyList()) + AdCustom(n.trim(), note.trim()); if (key == "dialogue") st.dna["language"] = n.trim() else st.pick[key] = "custom:" + n.trim() }; addTo = null }, enabled = n.isNotBlank(), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(WebData.t(ctx, "common.save", "Save")) } },
            dismissButton = { OutlinedButton({ addTo = null }) { Text(WebData.t(ctx, "common.cancel", "Cancel")) } }) }
    }
}

@Composable private fun SlotCard(title: String, b64: String?, url: String?, accent: androidx.compose.ui.graphics.Color, sub: String = "", onClear: () -> Unit) {
    val decoded = remember(b64) { b64?.let { runCatching { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }.getOrNull() } }
    Column(Modifier.fillMaxSize().tile(16.dp).padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(title, Modifier.weight(1f), color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold); Icon(Icons.Outlined.Close, null, Modifier.size(14.dp).adClickable(onClick = onClear), tint = Muted) }
        Box(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(Raised), contentAlignment = Alignment.Center) {
            when { decoded != null -> coil.compose.AsyncImage(decoded, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                url != null -> coil.compose.AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else -> Text(sub, Modifier.padding(10.dp), color = Muted, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) } } }
}

@Composable private fun AddBtn(on: () -> Unit) =
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Field).border(1.dp, Line, RoundedCornerShape(8.dp)).adClickable(onClick = on)) {
        Text("+ " + (if (Lang.en) "Add" else "إضافة"), Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 11.sp, color = Ink) }

@Composable fun OptChip(on: Boolean, label: String, lock: Boolean = false, click: () -> Unit) { val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(10.dp)).background(if (on) Tile else Field).border(if (on) 1.5.dp else 1.dp, if (on) Ink else Line, RoundedCornerShape(10.dp)).adClickable { hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove); click() }, contentAlignment = Alignment.Center) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (on) { Icon(Icons.Outlined.Check, null, Modifier.size(13.dp), tint = Ink); Spacer(Modifier.width(4.dp)) }
            Text(label, fontSize = 12.sp, color = if (lock) Muted else Ink)
            if (lock) { Spacer(Modifier.width(4.dp)); Icon(Icons.Outlined.Lock, null, Modifier.size(12.dp), tint = Muted) } } } }

@Composable private fun Modifier.verticalScrollCompat() = this.verticalScroll(androidx.compose.foundation.rememberScrollState())
