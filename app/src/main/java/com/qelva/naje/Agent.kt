package com.qelva.naje

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun a(ctx: android.content.Context, k: String, fb: String = "") = WebData.t(ctx, "tools.agent.$k", fb.ifEmpty { k })

/** Web lib/agentContext.ts compactProjectSources: UI 18000, other 1000 each / 6000 total. */
fun compactSources(src: List<JSONObject>, mediaLabel: String): JSONArray { var used = 0
    return JSONArray(src.map { s -> val ui = s.optString("id").startsWith("src_ui_")
        val raw = s.optString("content").takeIf { it.isNotEmpty() }?.take(if (ui) 18000 else 1000) ?: s.optString("url").ifEmpty { mediaLabel }
        val room = if (ui) raw.length else maxOf(0, 6000 - used); val snip = raw.take(room); if (!ui) used += snip.length
        JSONObject().put("title", s.optString("title")).put("type", s.optString("type", "file")).put("snippet", snip.ifEmpty { s.optString("title").ifEmpty { mediaLabel } }) }) }

/** NajeAgent "sources" tab: file / logo / link / brief, stored on chats/{id}.sources like the web. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AgentSourcesSheet(sources: androidx.compose.runtime.snapshots.SnapshotStateList<JSONObject>, save: () -> Unit, dismiss: () -> Unit) {
    val ctx = LocalContext.current
    var adding by remember { mutableStateOf<String?>(null) }; var title by remember { mutableStateOf("") }; var body by remember { mutableStateOf("") }
    fun add(o: JSONObject) { sources.add(0, o.put("id", "src_${System.currentTimeMillis()}_${(Math.random() * 1e6).toInt().toString(36)}").put("addedAt", System.currentTimeMillis())); save(); adding = null; title = ""; body = "" }
    fun read(u: Uri, image: Boolean) { runCatching { val cr = ctx.contentResolver; val name = u.lastPathSegment?.substringAfterLast('/') ?: "file"; val bytes = cr.openInputStream(u)!!.use { it.readBytes() }
        if (image) add(JSONObject().put("title", name).put("type", "image").put("content", a(ctx, "refImage").replace("{{name}}", name).replace("{{size}}", "%.1f".format(java.util.Locale.US, bytes.size / 1024.0))).put("size", bytes.size))
        else add(JSONObject().put("title", name).put("type", "file").put("content", bytes.decodeToString().take(10000)).put("size", bytes.size)) } }
    val doc = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let { u -> read(u, false) } }
    val img = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let { u -> read(u, true) } }
    ModalBottomSheet(dismiss, containerColor = Bar) { Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
        Text(a(ctx, "sourcesTitle", tr(R.string.ag_sources)), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ doc.launch("text/*") }, { Text(a(ctx, "uploadDoc")) }, leadingIcon = { Icon(Icons.Outlined.Description, null, Modifier.size(18.dp)) })
            AssistChip({ img.launch("image/*") }, { Text(a(ctx, "uploadLogo")) }, leadingIcon = { Icon(Icons.Outlined.Image, null, Modifier.size(18.dp)) }) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ adding = "link" }, { Text(a(ctx, "addLink")) }, leadingIcon = { Icon(Icons.Outlined.Link, null, Modifier.size(18.dp)) })
            AssistChip({ adding = "text" }, { Text(a(ctx, "writeBrief")) }, leadingIcon = { Icon(Icons.Outlined.EditNote, null, Modifier.size(18.dp)) }) }
        adding?.let { t -> Column(Modifier.padding(top = 14.dp)) {
            Field(title, { title = it }, a(ctx, "sourceTitlePh"))
            OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(if (t == "link") "URL" else a(ctx, "briefPh")) }, minLines = if (t == "link") 1 else 4, shape = RoundedCornerShape(12.dp))
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ adding = null }, shape = RoundedCornerShape(24.dp)) { Text(tr(R.string.s_eed790a8)) }
                Button({ if (title.isBlank()) return@Button; add(if (t == "link") JSONObject().put("title", title.trim()).put("type", "link").put("url", body.trim()).put("content", body.trim()) else JSONObject().put("title", title.trim()).put("type", "text").put("content", body.trim())) },
                    Modifier.weight(1f), shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(a(ctx, "saveSource"), fontWeight = FontWeight.Bold) } } } }
        HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 14.dp))
        if (sources.isEmpty()) Text(a(ctx, "noSources", tr(R.string.ag_empty)), color = Muted)
        sources.toList().forEach { s -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(when (s.optString("type")) { "image" -> Icons.Outlined.Image; "link" -> Icons.Outlined.Link; "text" -> Icons.Outlined.Notes; else -> Icons.Outlined.Description }, null, tint = Muted, modifier = Modifier.size(22.dp))
            Column(Modifier.padding(start = 14.dp).weight(1f)) { Text(s.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(s.optString("url").ifEmpty { s.optString("content") }.take(90).replace('\n', ' '), color = Muted, fontSize = 12.sp, maxLines = 1) }
            IconButton({ sources.remove(s); save() }) { Icon(Icons.Outlined.Close, a(ctx, "deleteSource"), tint = Muted) } } }
    } }
}

/** Agent memory modal: naje_agent_memory/{uid}.lessonsLearned (same doc + fields as lib/agentMemory.ts). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AgentMemorySheet(preview: Boolean, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var lessons by remember { mutableStateOf<List<JSONObject>?>(if (preview) listOf(JSONObject().put("id", "l1").put("lesson", tr(R.string.ag_sample_lesson)).put("context", "manual")) else null) }
    var input by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { if (!preview) lessons = runCatching { (Backend.fsGet("naje_agent_memory", Backend.uid!!).optJSONArray("lessonsLearned") ?: JSONArray()).let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) } } }.getOrDefault(emptyList()) }
    fun save(next: List<JSONObject>) { lessons = next; if (!preview) scope.launch { runCatching { Backend.fsPatch("naje_agent_memory", Backend.uid!!, JSONObject().put("userId", Backend.uid).put("lessonsLearned", JSONArray(next)).put("updatedAt", System.currentTimeMillis())) } } }
    ModalBottomSheet(dismiss, containerColor = Bar) { Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Text(tr(R.string.ag_memory), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text(tr(R.string.ag_memory_sub), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr(R.string.ag_lesson_ph), maxLines = 2) }, shape = RoundedCornerShape(12.dp))
            IconButton({ if (input.isNotBlank()) { save(listOf(JSONObject().put("id", "lesson_${System.currentTimeMillis()}").put("context", "manual").put("lesson", input.trim()).put("createdAt", System.currentTimeMillis())) + lessons.orEmpty()); input = "" } }) { Icon(Icons.Outlined.Add, null, tint = Ink) } }
        when { lessons == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { NajeThinking() }
            lessons!!.isEmpty() -> Text(tr(R.string.ag_no_lessons), color = Muted, modifier = Modifier.padding(top = 16.dp))
            else -> lessons!!.forEach { l -> Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                Text("—", color = Muted, modifier = Modifier.padding(end = 10.dp)); Text(l.optString("lesson"), color = Ink, modifier = Modifier.weight(1f))
                IconButton({ save(lessons!!.filter { it.optString("id") != l.optString("id") }) }, Modifier.size(28.dp)) { Icon(Icons.Outlined.Close, null, tint = Muted, modifier = Modifier.size(16.dp)) } }
                HorizontalDivider(color = Line) } }
    } }
}
