package com.qelva.naje

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Web najeAd/ProControlGrid: director controls. Lists come from the web's omniAd.ts (assets), labels from its i18n,
 *  and the final prompt is composed by the web's own composeOmniAdPrompt() through the bundled JS (CV.OMNI). */
private data class Grp(val key: String, val list: String, val title: String, val label: String)
private val GROUPS = listOf(
    Grp("marketingGoal", "MARKETING_GOALS", "adui.goal", "adui.goal."), Grp("hookStyle", "HOOK_STYLES", "adui.hookTitle", "adui.hook."),
    Grp("cameraMotion", "CAMERA_MOTIONS", "adui.camera", "adui.cam."), Grp("lighting", "LIGHTING_LOOKS", "adui.lighting", "adui.light."),
    Grp("colorGrade", "COLOR_GRADES", "adui.grade", "adui.grade."), Grp("pace", "PACE_OPTIONS", "adui.pace", "adui.pace."),
    Grp("productPlacement", "PRODUCT_PLACEMENTS", "adui.placement", "adui.placeopt."), Grp("audioMode", "AUDIO_MODES", "adui.audio", "adui.audio."),
    Grp("voiceCast", "VOICE_CASTS", "adui.voiceMusic", "adui.voice."), Grp("musicEnergy", "MUSIC_ENERGY", "adui.voiceMusic", "adui.music."),
    Grp("cta", "CTA_MODES", "adui.cta", "adui.cta."))

class AdPro { val cards = mutableStateListOf<JSONObject>(); val pick: SnapshotStateMap<String, String> = mutableStateMapOf(); var aspect by mutableStateOf("16:9"); var resolution by mutableStateOf("720p"); val dna: SnapshotStateMap<String, String> = mutableStateMapOf() }

@OptIn(ExperimentalLayoutApi::class)
@Composable fun AdProControls(st: AdPro, startOpen: Boolean = false, sampleScenes: Boolean = false) {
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
                    FilterChip(st.resolution == r.optString("id"), { st.resolution = r.optString("id") }, { Text(r.optString("name")) }) } }
            GROUPS.forEach { g -> val arr = data.optJSONArray(g.list) ?: return@forEach
                Text(WebData.t(ctx, g.title), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); val id = o.optString("id")
                    FilterChip(st.pick[g.key] == id, { if (st.pick[g.key] == id) st.pick.remove(g.key) else st.pick[g.key] = id }, { Text(WebData.t(ctx, g.label + id, o.optString("label"))) }) } } }
            SceneBoard(st, data)
            DnaBar(st)
        }
    }
}

/** The web's composeOmniAdPrompt with these choices; falls back to the plain brief if the JS engine fails. */
fun composeAdPrompt(ctx: Context, script: String, styleId: String?, st: AdPro, durationSec: Int): String = runCatching {
    val inp = JSONObject().put("script", script).put("dna", JSONObject().put("language", st.dna["language"] ?: if (Lang.en) "en" else "ar").put("dialect", st.dna["dialect"] ?: "").apply { st.dna["platform"]?.let { put("platform", it) } })
        .put("styleId", styleId ?: JSONObject.NULL).put("durationSec", durationSec).put("aspectRatio", st.aspect)
    st.pick.forEach { (k, v) -> inp.put(k, v) }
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
    st.cards.forEachIndexed { i, c -> val k = c.optString("kind"); val o = byId[k]
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(o?.optString("accent") ?: "#888888")) }.getOrDefault(Muted), androidx.compose.foundation.shape.CircleShape))
                Text(sl(o?.optString("label") ?: k), Modifier.weight(1f).padding(start = 8.dp), color = Ink, fontWeight = FontWeight.Medium)
                if (k in timed) Text("${c.optInt("appearAtSec", 3)}s", color = Muted, fontSize = 12.sp)
                TextButton({ st.cards.removeAt(i) }) { Text(tr(R.string.ap_remove)) } }
            if (k in timed) Slider(c.optInt("appearAtSec", 3).toFloat(), { v -> st.cards[i] = JSONObject(c.toString()).put("appearAtSec", v.toInt()) }, valueRange = 1f..9f, steps = 7)
            if (k in timed && trans != null) Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (t in 0 until trans.length()) { val tj = trans.getJSONObject(t); FilterChip(c.optString("transition") == tj.optString("id"), { st.cards[i] = JSONObject(c.toString()).put("transition", tj.optString("id")) }, { Text(sl(tj.optString("label")), fontSize = 12.sp) }) } }
            OutlinedTextField(c.optString("note"), { v -> st.cards[i] = JSONObject(c.toString()).put("note", v) }, Modifier.fillMaxWidth(), placeholder = { Text(sl(o?.optString("desc").orEmpty()), fontSize = 13.sp) }, singleLine = true, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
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
