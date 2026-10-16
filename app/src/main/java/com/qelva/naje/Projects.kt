package com.qelva.naje

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Projects, ported from pages/Projects.tsx: same Firestore docs (projects, chats.projectId, messages), create / open / memory / export ZIP / delete-with-cascade. */
private val CLASSES = listOf("individual" to "فرد", "business" to "شركة", "government" to "جهة حكومية", "nonprofit" to "مؤسسة غير ربحية", "other" to "")
private fun classLabel(ctx: android.content.Context, id: String) = WebData.t(ctx, "shell.projects.class_$id", WebData.t(ctx, "shell.projects.classification.$id", id))

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ProjectsScreen(preview: Boolean) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val openChat = LocalOpenChat.current
    var list by remember { mutableStateOf<List<JSONObject>?>(if (preview) listOf(JSONObject().put("_id", "p1").put("name", tr(R.string.s_5ee6394f)).put("classification", "business").put("createdAt", System.currentTimeMillis()),
        JSONObject().put("_id", "p2").put("name", tr(R.string.s_22592970)).put("classification", "individual").put("createdAt", System.currentTimeMillis() - 86400000L * 3)) else null) }
    var err by remember { mutableStateOf<String?>(null) }; var reload by remember { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }; var open by remember { mutableStateOf<JSONObject?>(if (preview && PreviewFlags.sub == "detail") list?.firstOrNull() else null) }
    LaunchedEffect(reload) { if (!preview) runCatching { Backend.fsQuery("projects", mapOf("ownerId" to (Backend.uid ?: ""))).sortedByDescending { it.optLong("createdAt") } }
        .onSuccess { list = it }.onFailure { err = it.message } }
    Box(Modifier.fillMaxSize()) {
        when {
            list == null && err == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NajeThinking() }
            list.isNullOrEmpty() -> Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                InkAccent(); Text(err ?: tr(R.string.s_364ccbe7), color = Ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                Text(tr(R.string.s_21bced7c), color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                items(list!!, key = { it.optString("_id") }) { p -> AppearIn(p.optString("_id")) {
                    Row(Modifier.fillMaxWidth().pressScale(.98f).clickable { open = p }.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.FolderOpen, null, tint = Ink, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) { Text(p.optString("name"), color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(listOf(p.optString("entityType").ifBlank { CLASSES.firstOrNull { it.first == p.optString("classification") }?.second.orEmpty() }, fmtTime(p.optLong("createdAt"))).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 13.sp) }
                    }
                    HorizontalDivider(color = Line, modifier = Modifier.padding(start = 58.dp)) } }
            }
        }
        ExtendedFloatingActionButton(onClick = { creating = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).pressScale(), containerColor = Ink, contentColor = MaterialTheme.colorScheme.background,
            icon = { Icon(Icons.Outlined.Add, null) }, text = { Text(WebData.t(ctx, "shell.projects.newProject", tr(R.string.pj_new))) })
    }
    if (creating) NewProjectSheet(preview, { creating = false }) { reload++ }
    open?.let { ProjectDetail(it, preview, onClose = { open = null }, onChanged = { reload++; open = null }, openChat = openChat) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun NewProjectSheet(preview: Boolean, dismiss: () -> Unit, done: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }; var owner by remember { mutableStateOf("") }; var cls by remember { mutableStateOf("individual") }; var other by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).imePadding()) {
        Text(tr(R.string.pj_new), style = MaterialTheme.typography.headlineSmall, color = Ink)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().padding(top = 16.dp), label = { Text(tr(R.string.pj_name)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
        OutlinedTextField(owner, { owner = it }, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text(tr(R.string.pj_owner)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
        Text(tr(R.string.pj_class), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { CLASSES.forEach { (id, ar) ->
            FilterChip(cls == id, { cls = id }, { Text(if (id == "other") tr(R.string.pj_other) else if (Lang.en) id.replaceFirstChar { it.uppercase() } else ar) }) } }
        if (cls == "other") OutlinedTextField(other, { other = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, shape = RoundedCornerShape(14.dp))
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
        Button({ busy = true; scope.launch {
            runCatching { if (!preview) Backend.fsCreate("projects", JSONObject().put("ownerId", Backend.uid).put("name", name.trim())
                .put("ownerDisplayName", owner.trim().ifBlank { Backend.auth?.currentUser?.displayName ?: "" }).put("classification", cls).put("classificationOther", if (cls == "other") other.trim() else "")
                .put("entityType", CLASSES.first { it.first == cls }.second.ifBlank { "فرد" }).put("createdAt", System.currentTimeMillis())) }
                .onSuccess { done(); dismiss() }.onFailure { err = it.message }; busy = false } },
            Modifier.fillMaxWidth().padding(top = 20.dp).height(52.dp), enabled = name.isNotBlank() && !busy, shape = RoundedCornerShape(26.dp)) { Text(tr(R.string.pj_create)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun ProjectDetail(p: JSONObject, preview: Boolean, onClose: () -> Unit, onChanged: () -> Unit, openChat: (String, String) -> Unit) = ModalBottomSheet(onClose, containerColor = Bar) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val pid = p.optString("_id")
    var chats by remember { mutableStateOf<List<JSONObject>?>(if (preview) listOf(JSONObject().put("_id", "c1").put("title", tr(R.string.s_288b042f)).put("type", "text").put("isPinned", true).put("updatedAt", System.currentTimeMillis() - 3600000),
        JSONObject().put("_id", "c2").put("title", tr(R.string.s_5ee6394f)).put("type", "image").put("updatedAt", System.currentTimeMillis() - 86400000)) else null) }
    var mem by remember { mutableStateOf(false) }; var confirm by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(pid) { if (!preview) chats = runCatching { Backend.fsQuery("chats", mapOf("projectId" to pid, "ownerId" to (Backend.uid ?: ""))) }.getOrDefault(emptyList()) }
    Column(Modifier.padding(bottom = 24.dp)) {
        Text(p.optString("name"), style = MaterialTheme.typography.headlineSmall, color = Ink, modifier = Modifier.padding(horizontal = 24.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ mem = true }, { Text(tr(R.string.s_59fda196)) }, leadingIcon = { Icon(Icons.Outlined.Psychology, null, Modifier.size(18.dp)) })
            AssistChip({ busy = "export"; scope.launch { runCatching { exportZip(ctx, p, chats.orEmpty()) }; busy = null } }, { Text(if (busy == "export") "…" else tr(R.string.pj_export)) }, leadingIcon = { Icon(Icons.Outlined.Archive, null, Modifier.size(18.dp)) })
            AssistChip({ busy = "pdf"; scope.launch { runCatching { exportPdfReport(ctx, p, chats.orEmpty()) }; busy = null } }, { Text(if (busy == "pdf") "…" else "PDF") }, leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(18.dp)) })
            AssistChip({ confirm = true }, { Text(tr(R.string.s_b9568e86)) }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(18.dp)) })
        }
        // New chat inside this project (web: handleDirectCreateChat(type) with projectId)
        Text(tr(R.string.s_592932e2), color = Ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CHAT_TYPES.forEach { ct -> val ty = ct.id; AssistChip({ if (busy == null) { busy = "new"; scope.launch { runCatching {
                    val id = if (preview) "p" else Backend.newChat(ty, p.optString("name")).also { Backend.fsPatch("chats", it, JSONObject().put("projectId", pid)) }
                    onClose(); openChat(id, ty) }; busy = null } } }, { Text(ct.label) }, leadingIcon = { Icon(typeIcon(ty), null, Modifier.size(18.dp)) }) } }
        HorizontalDivider(color = Line)
        HorizontalDivider(color = Line)
        when { chats == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { NajeThinking() }
            chats!!.isEmpty() -> Text(tr(R.string.s_71d8c626), color = Muted, modifier = Modifier.padding(24.dp))
            else -> chats!!.forEach { c -> ChatRow(c.optString("title").ifBlank { tr(R.string.s_64997986) }, fmtTime(c.optLong("updatedAt", c.optLong("createdAt"))), typeIcon(c.optString("type", "text")), c.optBoolean("isPinned"),
                onOpen = { onClose(); openChat(c.optString("_id"), c.optString("type", "text")) }, onMenu = { menu = c }) } }
    }
    menu?.let { c -> ChatActions(c.optString("_id"), c.optString("title"), c.optBoolean("isPinned"), preview, { menu = null }) { menu = null; chats = null; scope.launch { chats = runCatching { Backend.fsQuery("chats", mapOf("projectId" to pid, "ownerId" to (Backend.uid ?: ""))) }.getOrDefault(emptyList()) } } }
    if (mem) MemorySheet(pid, p.optString("name"), preview) { mem = false }
    if (confirm) AlertDialog({ confirm = false }, confirmButton = { TextButton({ confirm = false; scope.launch {
            runCatching { if (!preview) { Backend.fsDelete("projects", pid); chats.orEmpty().forEach { c -> val cid = c.optString("_id")
                Backend.fsQuery("messages", mapOf("chatId" to cid, "ownerId" to (Backend.uid ?: ""))).forEach { Backend.fsDelete("messages", it.optString("_id")) }; Backend.fsDelete("chats", cid) } } }
            onChanged() } }) { Text(tr(R.string.s_b9568e86), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ confirm = false }) { Text(tr(R.string.s_eed790a8)) } }, title = { Text(tr(R.string.m_del_q, p.optString("name"))) }, text = { Text(tr(R.string.pj_del_body)) })
}

/** Web handleExportProjectPDF: one report with every chat transcript of the project. */
private suspend fun exportPdfReport(ctx: android.content.Context, p: JSONObject, chats: List<JSONObject>) {
    val msgs = chats.flatMap { c -> listOf(Msg("assistant", "— " + c.optString("title").ifBlank { "chat" } + " —")) +
        Backend.fsQuery("messages", mapOf("chatId" to c.optString("_id"), "ownerId" to (Backend.uid ?: ""))).sortedBy { it.optLong("createdAt") }.map { Msg(it.optString("role"), it.optString("content")) } }
    exportChatPdf(ctx, msgs, p.optString("name"))
}

private suspend fun exportZip(ctx: android.content.Context, p: JSONObject, chats: List<JSONObject>) {
    val dir = File(ctx.cacheDir, "docs").apply { mkdirs() }; val f = File(dir, p.optString("name").replace(Regex("\\s+"), "_") + "_export.zip")
    val transcripts = chats.map { c -> c to Backend.fsQuery("messages", mapOf("chatId" to c.optString("_id"), "ownerId" to (Backend.uid ?: ""))).sortedBy { it.optLong("createdAt") } }
    ZipOutputStream(f.outputStream()).use { z ->
        val root = p.optString("name").replace("/", "-") + "/"
        z.putNextEntry(ZipEntry(root + "brand_profile.json")); z.write(JSONObject().put("name", p.optString("name")).put("entityType", p.optString("entityType")).put("createdAt", p.opt("createdAt")).toString(2).toByteArray())
        transcripts.forEach { (c, ms) -> z.putNextEntry(ZipEntry(root + c.optString("title").ifBlank { "chat" }.replace("/", "-") + "/transcript.txt"))
            z.write(ms.joinToString("") { m -> "[${if (m.optString("role") == "user") "User" else "Naje AI"}] ${fmtTime(m.optLong("createdAt"))}\n${m.optString("content")}\n\n" + (m.optString("mediaUrl").takeIf { it.isNotBlank() }?.let { "Media: $it\n\n" } ?: "") }.toByteArray()) }
    }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
}
