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

class AdPro { val cards = mutableStateListOf<JSONObject>(); val pick: SnapshotStateMap<String, String> = mutableStateMapOf(); var aspect by mutableStateOf("16:9"); var resolution by mutableStateOf("720p") }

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
        }
    }
}

/** The web's composeOmniAdPrompt with these choices; falls back to the plain brief if the JS engine fails. */
fun composeAdPrompt(ctx: Context, script: String, styleId: String?, st: AdPro, durationSec: Int): String = runCatching {
    val inp = JSONObject().put("script", script).put("dna", JSONObject().put("language", if (Lang.en) "en" else "ar").put("dialect", ""))
        .put("styleId", styleId ?: JSONObject.NULL).put("durationSec", durationSec).put("aspectRatio", st.aspect)
    st.pick.forEach { (k, v) -> inp.put(k, v) }
    if (st.cards.isNotEmpty()) inp.put("sceneCards", org.json.JSONArray(st.cards.map { JSONObject(it.toString()) }))
    CvJs.str(ctx, "OMNI.composeOmniAdPrompt", inp) }.getOrDefault(script)

/** Web najeAd/CastBoard: scene cards (base, timed entrances, identity, story). Timed kinds get an entrance second and a transition. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun SceneBoard(st: AdPro, data: JSONObject) {
    val opts = data.optJSONArray("SCENE_ADD_OPTIONS") ?: return; val byId = (0 until opts.length()).associate { opts.getJSONObject(it).let { o -> o.optString("id") to o } }
    val timed = data.optJSONArray("TIMED_SCENE_KINDS")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
    val trans = data.optJSONArray("SCENE_TRANSITIONS")
    Text(tr(R.string.ap_scenes), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
    st.cards.forEachIndexed { i, c -> val k = c.optString("kind"); val o = byId[k]
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(o?.optString("accent") ?: "#888888")) }.getOrDefault(Muted), androidx.compose.foundation.shape.CircleShape))
                Text(o?.optString("label") ?: k, Modifier.weight(1f).padding(start = 8.dp), color = Ink, fontWeight = FontWeight.Medium)
                if (k in timed) Text("${c.optInt("appearAtSec", 3)}s", color = Muted, fontSize = 12.sp)
                TextButton({ st.cards.removeAt(i) }) { Text(tr(R.string.ap_remove)) } }
            if (k in timed) Slider(c.optInt("appearAtSec", 3).toFloat(), { v -> st.cards[i] = JSONObject(c.toString()).put("appearAtSec", v.toInt()) }, valueRange = 1f..9f, steps = 7)
            if (k in timed && trans != null) Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (t in 0 until trans.length()) { val tj = trans.getJSONObject(t); FilterChip(c.optString("transition") == tj.optString("id"), { st.cards[i] = JSONObject(c.toString()).put("transition", tj.optString("id")) }, { Text(tj.optString("label"), fontSize = 12.sp) }) } }
            OutlinedTextField(c.optString("note"), { v -> st.cards[i] = JSONObject(c.toString()).put("note", v) }, Modifier.fillMaxWidth(), placeholder = { Text(o?.optString("desc").orEmpty(), fontSize = 13.sp) }, singleLine = true, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
        } }
    val groups = data.optJSONArray("SCENE_ADD_GROUPS") ?: return
    for (g in 0 until groups.length()) { val gj = groups.getJSONObject(g); val ids = gj.optJSONArray("ids") ?: continue
        Text(gj.optString("title"), color = Muted.copy(alpha = .75f), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (x in 0 until ids.length()) { val id = ids.optString(x); val o = byId[id] ?: continue
            AssistChip({ st.cards.add(JSONObject().put("id", "sc_${id}_${System.currentTimeMillis() % 100000}").put("kind", id).apply { if (id in timed) put("appearAtSec", 3).put("transition", "seamless") }) }, { Text("+ " + o.optString("label"), fontSize = 12.sp) }) } } }
}
