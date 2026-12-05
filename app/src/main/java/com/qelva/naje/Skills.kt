package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.material.icons.outlined.AutoAwesome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Web developer/NajeSkillsStudio: discover, inspect and validate skill manifests — all logic from the web's skillsPlatform.ts (CV.SKILLS). */
/** Owner note: skills are real — the picked skill rides the next messages (server `skill_id`) until removed. */
object ActiveSkill { var id by mutableStateOf<String?>(null); var name by mutableStateOf("") }

@Composable fun ActiveSkillChip() { val id = ActiveSkill.id ?: return
    Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp).clip(RoundedCornerShape(999.dp)).background(W.zinc100).padding(start = 12.dp, end = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Icon(androidx.compose.material.icons.Icons.Outlined.AutoAwesome, null, Modifier.size(14.dp), tint = W.ink)
        Text((if (Lang.en) "Skill: " else "مهارة: ") + ActiveSkill.name.ifBlank { id }, Modifier.padding(start = 6.dp), color = W.ink, fontSize = 12.sp, maxLines = 1)
        TextButton({ ActiveSkill.id = null }) { Text("✕", color = W.muted, fontSize = 12.sp) } } }

/** Null- and type-safe read of a discoverSkills payload: skips nulls and non-object entries instead of throwing. */
fun parseDiscoveredSkills(a: JSONArray): List<JSONObject> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun SkillsSheet(history: JSONArray? = null, onDismiss: () -> Unit) {
    val ctx = LocalContext.current; var q by remember { mutableStateOf("") }; var inspect by remember { mutableStateOf<JSONObject?>(null) }
    var botCatalogOpen by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(if (PreviewFlags.sub == "skills-validate") 1 else 0) }
    // G8-SKILLS84: the Rhino JS engine runs off the main thread and debounced, so typing never janks;
    // a slow/disposed query simply resolves into the latest LaunchedEffect restart.
    var results by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    LaunchedEffect(q) {
        kotlinx.coroutines.delay(180)
        results = withContext(Dispatchers.Default) {
            runCatching { parseDiscoveredSkills(CvJs.arr(ctx, "SKILLS.discoverSkills", q, JSONObject().put("limit", 20))) }.getOrDefault(emptyList())
        }
    }
    ModalBottomSheet(onDismiss, containerColor = Tile) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxHeight(.9f)) {
            Text(tr(R.string.sk_title), style = MaterialTheme.typography.titleLarge, color = Ink)
            // t415u: the user's own skills live in صانع المهارات (create from this conversation, test, attach).
            Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(W.zinc50).clickable { onDismiss(); SkillCreator.show(history) }.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(androidx.compose.material.icons.Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), tint = W.ink); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { Text(if (Lang.en) "My skills · Skill creator" else "مهاراتي · صانع المهارات", color = W.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(if (Lang.en) "Make one from this conversation, test it, use it here" else "اعمل مهارة من هالمحادثة، جرّبها، واستعملها هون", color = W.muted, fontSize = 12.sp) } }
            // Flag-gated Bot Skills Catalog (official + user skills with enable/disable, P05-03 / P05-04).
            if (BotFeatureFlags.skillsEnabled) {
                Spacer(Modifier.height(8.dp))
                BotSkillsEntryBanner(onOpen = { botCatalogOpen = true })
            }
            TabRow(tab, containerColor = androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.padding(vertical = 8.dp)) {
                Tab(tab == 0, { tab = 0 }, text = { Text(tr(R.string.sk_discover)) }); Tab(tab == 1, { tab = 1 }, text = { Text(tr(R.string.sk_validate)) }) }
            if (tab == 0) {
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text(tr(R.string.sk_search)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
                LazyColumn(Modifier.padding(top = 8.dp)) { items(results) { r -> val s = r.optJSONObject("skill")?.optJSONObject("skill") ?: JSONObject()
                    Column(Modifier.fillMaxWidth().combinedClickable(onClick = { ActiveSkill.id = s.optString("id").ifBlank { null }; ActiveSkill.name = if (Lang.en) s.optString("name") else s.optString("name_ar").ifBlank { s.optString("name") }
                        android.widget.Toast.makeText(ctx, if (Lang.en) "Skill attached to your next messages" else "انضافت المهارة لرسائلك الجاية", android.widget.Toast.LENGTH_SHORT).show(); onDismiss() },
                        onLongClick = { inspect = r.optJSONObject("skill") }).padding(vertical = 12.dp)) {
                        Row { Text(if (Lang.en) s.optString("name") else s.optString("name_ar").ifBlank { s.optString("name") }, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f))
                            Text("%.0f".format(r.optDouble("score", 0.0)), color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
                        Text(if (Lang.en) s.optString("description") else s.optString("description_ar").ifBlank { s.optString("description") }, color = Muted, fontSize = 13.sp, maxLines = 2)
                        Text(s.optString("namespace") + " · v" + s.optString("version") + " · " + tr(R.string.sk_credits, r.optDouble("estimatedTotalCredits", 0.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(java.util.Locale.US, it) }), color = Muted.copy(alpha = .7f), fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
                    NajeDivider() } }
            } else ValidatePane()
        }
    }
    inspect?.let { m -> val clip = LocalClipboardManager.current; AlertDialog({ inspect = null }, confirmButton = { TextButton({ clip.setText(AnnotatedString(m.optJSONObject("skill")?.optString("id").orEmpty())); inspect = null }) { Text(tr(R.string.sk_copy_id)) } },
        title = { Text(m.optJSONObject("skill")?.optString("id").orEmpty(), fontFamily = FontFamily.Monospace, fontSize = 15.sp) },
        text = { Text(m.toString(2), Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Ink, softWrap = false) }) }
    if (botCatalogOpen && BotFeatureFlags.skillsEnabled) {
        BotSkillsCatalogSheet(
            preview = false,
            history = history,
            onDismiss = { botCatalogOpen = false },
        )
    }
}

@Composable private fun ValidatePane() {
    val ctx = LocalContext.current
    var txt by remember { mutableStateOf(if (PreviewFlags.sub == "skills-validate") """{"schema_version":"1.0","skill":{"id":"user.custom.menu_writer","name":"Menu writer","version":"0.1.0","description":"Writes café menus","namespace":"user.custom","language":"ar","status":"draft","owners":["me"],"tags":["menu"]}}""" else "") }
    var res by remember { mutableStateOf<JSONObject?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.verticalScroll(rememberScrollState())) {
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) { OutlinedTextField(txt, { txt = it; res = null }, Modifier.fillMaxWidth().heightIn(min = 160.dp), textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp), placeholder = { Text(tr(R.string.sk_paste)) }, shape = RoundedCornerShape(14.dp)) }
        // G8-SKILLS84: Rhino validation runs on Dispatchers.Default; the button stays disabled meanwhile.
        Button({ scope.launch { checking = true
                res = withContext(Dispatchers.Default) { runCatching { val v = CvJs.obj(ctx, "SKILLS.validateSkillManifest", JSONObject(txt))
                    val adv = v.optJSONObject("manifest")?.let { CvJs.obj(ctx, "SKILLS.detectAdversarialSkillContent", it) } ?: JSONObject().put("safe", true)
                    v.put("safe", adv.optBoolean("safe", true)).put("threats", adv.optJSONArray("threatsDetected") ?: JSONArray()) }.getOrElse { JSONObject().put("valid", false).put("errors", JSONArray().put(tr(R.string.sk_bad_json))) } }
                checking = false } },
            Modifier.padding(top = 10.dp), enabled = txt.isNotBlank() && !checking, shape = RoundedCornerShape(14.dp)) { Text(tr(R.string.sk_check)) }
        res?.let { r -> val ok = r.optBoolean("valid") && r.optBoolean("safe", true)
            Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Raised).padding(14.dp)) {
                Text(if (ok) tr(R.string.sk_ok) else tr(R.string.sk_fail), fontWeight = FontWeight.SemiBold, color = if (ok) Ink else MaterialTheme.colorScheme.error)
                listOf("errors", "threats", "warnings").forEach { k -> r.optJSONArray(k)?.let { a -> for (i in 0 until a.length()) Text("· " + a.opt(i).let { if (it is JSONObject) it.optString("message", it.toString()) else it.toString() }, fontSize = 12.sp, color = Muted) } } } }
    }
}
