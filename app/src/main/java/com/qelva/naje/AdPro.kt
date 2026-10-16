package com.qelva.naje

import android.content.Context
import androidx.compose.animation.animateContentSize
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

class AdPro { val pick: SnapshotStateMap<String, String> = mutableStateMapOf(); var aspect by mutableStateOf("16:9"); var resolution by mutableStateOf("720p") }

@OptIn(ExperimentalLayoutApi::class)
@Composable fun AdProControls(st: AdPro, startOpen: Boolean = false) {
    val ctx = LocalContext.current; var open by remember { mutableStateOf(startOpen) }
    val data = remember { WebData.load(ctx, "lib__omniAd") }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Tune, null, tint = Muted, modifier = Modifier.size(18.dp))
            Text(WebData.t(ctx, "adui.modelGuide", tr(R.string.ap_title)), Modifier.weight(1f).padding(start = 8.dp), fontWeight = FontWeight.SemiBold, color = Ink)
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
        }
    }
}

/** The web's composeOmniAdPrompt with these choices; falls back to the plain brief if the JS engine fails. */
fun composeAdPrompt(ctx: Context, script: String, styleId: String?, st: AdPro, durationSec: Int): String = runCatching {
    val inp = JSONObject().put("script", script).put("dna", JSONObject().put("language", if (Lang.en) "en" else "ar").put("dialect", ""))
        .put("styleId", styleId ?: JSONObject.NULL).put("durationSec", durationSec).put("aspectRatio", st.aspect)
    st.pick.forEach { (k, v) -> inp.put(k, v) }
    CvJs.str(ctx, "OMNI.composeOmniAdPrompt", inp) }.getOrDefault(script)
