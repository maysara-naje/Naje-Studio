package com.qelva.naje

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

/** History row: tap opens, long-press opens actions (web Dashboard chat menu). */
@OptIn(ExperimentalFoundationApi::class)
@Composable fun ChatRow(title: String, sub: String, icon: ImageVector, pinned: Boolean, onOpen: () -> Unit, onMenu: () -> Unit) {
    val hap = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().pressScale(.98f).combinedClickable(onClick = onOpen, onLongClick = { hap.performHapticFeedback(HapticFeedbackType.LongPress); onMenu() })
        .heightIn(min = 60.dp).padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Muted, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) { Text(title, color = Ink, style = MaterialTheme.typography.bodyLarge, maxLines = 1); if (sub.isNotBlank()) Text(sub, color = Muted, fontSize = 13.sp) }
        if (pinned) Icon(Icons.Outlined.PushPin, null, tint = Ink, modifier = Modifier.size(16.dp))
        IconButton(onMenu) { Icon(Icons.Outlined.MoreVert, WebData.t(androidx.compose.ui.platform.LocalContext.current, "common.options", "…"), tint = Muted) }
    }
}

/** Pin / rename / move to project / delete: same chats-doc fields as the web (isPinned, title, projectId). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ChatActions(id: String, title: String, pinned: Boolean, preview: Boolean, dismiss: () -> Unit, changed: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current; val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("menu") }; var name by remember { mutableStateOf(title) }
    var projects by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    fun run(block: suspend () -> Unit) { scope.launch { runCatching { if (!preview) block() }; changed(); dismiss() } }
    ModalBottomSheet(dismiss, containerColor = Bar) { Column(Modifier.padding(bottom = 24.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        when (mode) {
            "menu" -> {
                ListRow(WebData.t(ctx, if (pinned) "shell.unpinChat" else "shell.pinChat", if (pinned) "Unpin" else "Pin"), "", Icons.Outlined.PushPin, onClick = { run { Backend.fsPatch("chats", id, JSONObject().put("isPinned", !pinned)) } })
                ListRow(WebData.t(ctx, "shell.renameChat", "Rename"), "", Icons.Outlined.Edit, onClick = { mode = "rename" })
                ListRow(WebData.t(ctx, "shell.moveChatProject", "Move to project"), "", Icons.Outlined.DriveFileMove, onClick = { mode = "move"
                    scope.launch { projects = runCatching { Backend.fsQuery("projects", mapOf("ownerId" to (Backend.uid ?: ""))) }.getOrDefault(emptyList()) } })
                ListRow(WebData.t(ctx, "shell.deleteChat", "Delete"), "", Icons.Outlined.DeleteOutline, onClick = { mode = "delete" })
            }
            "rename" -> Column(Modifier.padding(horizontal = 24.dp).imePadding()) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), placeholder = { Text(WebData.t(ctx, "shell.renamePlaceholder", "")) }, singleLine = true, shape = RoundedCornerShape(14.dp))
                Button({ run { Backend.fsPatch("chats", id, JSONObject().put("title", name.trim())) } }, Modifier.fillMaxWidth().padding(top = 12.dp).height(50.dp), enabled = name.isNotBlank(), shape = RoundedCornerShape(25.dp)) { Text(WebData.t(ctx, "common.save", "Save")) } }
            "move" -> Column {
                ListRow(WebData.t(ctx, "shell.noProject", "—"), "", Icons.Outlined.FolderOff, onClick = { run { Backend.fsPatch("chats", id, JSONObject().put("projectId", JSONObject.NULL)) } })
                projects.forEach { p -> ListRow(p.optString("name"), "", Icons.Outlined.Folder, onClick = { run { Backend.fsPatch("chats", id, JSONObject().put("projectId", p.optString("_id"))) } }) } }
            "delete" -> Column(Modifier.padding(horizontal = 24.dp)) {
                Text(WebData.t(ctx, "shell.deleteChatDesc", tr(R.string.pj_del_body)), color = Muted, style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton({ mode = "menu" }, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(24.dp)) { Text(WebData.t(ctx, "shell.goBackClose", tr(R.string.s_eed790a8))) }
                    Button({
                        val scope = kotlinx.coroutines.MainScope()
                        PendingChatDelete.schedule(id, title, scope) { }
                        dismiss(); changed()
                    }, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(WebData.t(ctx, "shell.confirmDeleteSpace", tr(R.string.s_b9568e86))) } } }
        }
    } }
}


/** Deferred chat delete: 5 s undo window before the server delete runs. */
object PendingChatDelete {
    var id by androidx.compose.runtime.mutableStateOf<String?>(null)
    var title by androidx.compose.runtime.mutableStateOf("")
    private var job: kotlinx.coroutines.Job? = null
    fun schedule(id: String, title: String, scope: kotlinx.coroutines.CoroutineScope, onGone: () -> Unit) {
        cancel(); this.id = id; this.title = title
        job = scope.launch {
            kotlinx.coroutines.delay(5_000)
            runCatching {
                Backend.fsQuery("messages", mapOf("chatId" to id, "ownerId" to (Backend.uid ?: ""))).forEach { Backend.fsDelete("messages", it.optString("_id")) }
                Backend.fsDelete("chats", id)
            }
            clear(); onGone()
        }
    }
    fun undo() { cancel(); clear() }
    private fun cancel() { job?.cancel(); job = null }
    private fun clear() { id = null; title = "" }
}
