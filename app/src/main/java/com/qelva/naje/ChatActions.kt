package com.qelva.naje

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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
        .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, color = Ink, style = MaterialTheme.typography.bodyLarge, maxLines = 1); if (sub.isNotBlank()) Text(sub, color = Muted, fontSize = 13.sp) }
        if (pinned) Text(if (Lang.en) "Pinned" else "مثبت", color = Muted, fontSize = 12.sp)
    }
}

/** Pin / rename / move to project / delete: same chats-doc fields as the web (isPinned, title, projectId).
 *  Device-only chats (id "android-…") have no server doc: rename and delete act on the local copy; pin/move need the server doc. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ChatActions(id: String, title: String, pinned: Boolean, preview: Boolean, dismiss: () -> Unit, changed: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current; val scope = rememberCoroutineScope()
    val local = id.startsWith("android-")
    var mode by remember { mutableStateOf("menu") }; var name by remember { mutableStateOf(title) }
    var projects by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    // A failed write used to be swallowed and the sheet closed as if it worked; now it says so and stays open.
    fun run(block: suspend () -> Unit) { if (busy) return; busy = true
        scope.launch { val r = runCatching { if (!preview) block() }; busy = false
            if (r.isSuccess) { changed(); dismiss() }
            else android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't update the chat. Try again." else "ما زبط تعديل المحادثة، جرّب كمان مرة.", android.widget.Toast.LENGTH_SHORT).show() } }
    ModalBottomSheet(dismiss, containerColor = Bar) { Column(Modifier.padding(bottom = 24.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        when (mode) {
            "menu" -> {
                if (!local) ListRow(WebData.t(ctx, if (pinned) "shell.unpinChat" else "shell.pinChat", if (pinned) "Unpin" else "Pin"), "", Icons.Outlined.PushPin, onClick = { run { Backend.fsPatch("chats", id, JSONObject().put("isPinned", !pinned)) } })
                ListRow(WebData.t(ctx, "shell.renameChat", "Rename"), "", Icons.Outlined.Edit, onClick = { mode = "rename" })
                if (!local) ListRow(WebData.t(ctx, "shell.moveChatProject", "Move to project"), "", Icons.Outlined.DriveFileMove, onClick = { mode = "move"
                    scope.launch { projects = runCatching { Backend.fsQuery("projects", mapOf("ownerId" to (Backend.uid ?: ""))) }.getOrDefault(emptyList()) } })
                ListRow(WebData.t(ctx, "shell.deleteChat", "Delete"), "", Icons.Outlined.DeleteOutline, onClick = { mode = "delete" })
            }
            "rename" -> Column(Modifier.padding(horizontal = 24.dp).imePadding()) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), placeholder = { Text(WebData.t(ctx, "shell.renamePlaceholder", "")) }, singleLine = true, shape = RoundedCornerShape(14.dp))
                Button({ val n = name.trim(); run { if (local) Local.renameChat(ctx, id, n) else { Backend.fsPatch("chats", id, JSONObject().put("title", n)); ChatCache.rename(ctx, id, n) } } },
                    Modifier.fillMaxWidth().padding(top = 12.dp).height(50.dp), enabled = name.isNotBlank() && !busy, shape = RoundedCornerShape(25.dp)) { Text(WebData.t(ctx, "common.save", "Save")) } }
            "move" -> Column {
                ListRow(WebData.t(ctx, "shell.noProject", "—"), "", Icons.Outlined.FolderOff, onClick = { run { Backend.fsPatch("chats", id, JSONObject().put("projectId", JSONObject.NULL)) } })
                projects.forEach { p -> ListRow(p.optString("name"), "", Icons.Outlined.Folder, onClick = { run { Backend.fsPatch("chats", id, JSONObject().put("projectId", p.optString("_id"))) } }) } }
            "delete" -> Column(Modifier.padding(horizontal = 24.dp)) {
                Text(WebData.t(ctx, "shell.deleteChatDesc", tr(R.string.pj_del_body)), color = Muted, style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton({ mode = "menu" }, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(24.dp)) { Text(WebData.t(ctx, "shell.goBackClose", tr(R.string.s_eed790a8))) }
                    Button({
                        if (!preview) PendingChatDelete.schedule(id, title, kotlinx.coroutines.MainScope(), ctx.applicationContext) { }
                        dismiss(); changed()
                    }, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(WebData.t(ctx, "shell.confirmDeleteSpace", tr(R.string.s_b9568e86))) } } }
        }
    } }
}


/** Deferred chat delete: the row hides at once, 5 s undo window, then the server (or device) delete runs.
 *  Every list filters [isHidden] and reloads on [tick], so a deleted chat never sits in the sidebar looking undeleted. */
object PendingChatDelete {
    var id by androidx.compose.runtime.mutableStateOf<String?>(null)
    var title by androidx.compose.runtime.mutableStateOf("")
    /** Bumped after each finished delete (or a failed one, so lists put the row back). */
    var tick by androidx.compose.runtime.mutableIntStateOf(0)
    private val gone = androidx.compose.runtime.mutableStateListOf<String>()
    private var job: kotlinx.coroutines.Job? = null
    private var pending: (suspend () -> Unit)? = null
    fun isHidden(chatId: String) = chatId == id || chatId in gone
    fun schedule(id: String, title: String, scope: kotlinx.coroutines.CoroutineScope, ctx: android.content.Context? = null, onGone: () -> Unit) {
        flush(scope) // a second delete inside the window commits the first instead of dropping it
        this.id = id; this.title = title
        val commit: suspend () -> Unit = {
            val ok = runCatching {
                if (id.startsWith("android-")) { ctx?.let { Local.deleteChat(it, id) } }
                else {
                    // Messages first (best effort, like the web), then the chat doc — a message query error must not keep the chat alive.
                    val me = Backend.uid ?: ""
                    listOf("ownerId", "userId").forEach { f -> runCatching { Backend.fsQuery("messages", mapOf("chatId" to id, f to me)).forEach { m -> runCatching { Backend.fsDelete("messages", m.optString("_id")) } } } }
                    Backend.fsDelete("chats", id)
                    ctx?.let { ChatCache.drop(it, id) }
                }
            }.isSuccess
            if (ok) gone.add(id)
            else ctx?.let { android.widget.Toast.makeText(it, if (Lang.en) "Couldn't delete the chat." else "ما زبط حذف المحادثة.", android.widget.Toast.LENGTH_SHORT).show() }
        }
        pending = commit
        job = scope.launch {
            kotlinx.coroutines.delay(5_000)
            pending = null; commit()
            if (this@PendingChatDelete.id == id) clear(); tick++; onGone()
        }
    }
    fun undo() { job?.cancel(); job = null; pending = null; clear(); tick++ }
    private fun flush(scope: kotlinx.coroutines.CoroutineScope) {
        val p = pending ?: return; job?.cancel(); job = null; pending = null
        scope.launch { p(); tick++ }
    }
    private fun clear() { id = null; title = "" }
}

/** Quiet inline undo line for lists without a snackbar host (the sidebar). */
@Composable fun PendingDeleteLine() {
    if (PendingChatDelete.id == null) return
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (Lang.en) "Chat deleted" else "انمسحت المحادثة", Modifier.weight(1f), color = Muted, fontSize = 12.sp)
        Text(if (Lang.en) "Undo" else "تراجع", Modifier.clip(RoundedCornerShape(8.dp)).clickable { PendingChatDelete.undo() }.padding(horizontal = 10.dp, vertical = 8.dp), color = Ink, fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
    }
}
