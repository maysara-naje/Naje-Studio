package com.qelva.naje

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pure queued-message state so the edit/cancel/send-now transitions are unit tested. */
enum class QueuedStatus { Pending, Editing, Sending, Sent, Cancelled }

data class QueuedItem(val id: Long, val text: String, val status: QueuedStatus = QueuedStatus.Pending)

data class QueuedState(val items: List<QueuedItem> = emptyList()) {
    fun pending() = items.filter { it.status == QueuedStatus.Pending }

    fun edit(id: Long, text: String): QueuedState {
        val clean = text.trim()
        if (clean.isEmpty()) return this
        return copy(items = items.map { if (it.id == id && it.status == QueuedStatus.Pending) it.copy(text = clean, status = QueuedStatus.Editing) else it })
    }

    fun finishEditing(id: Long): QueuedState =
        copy(items = items.map { if (it.id == id && it.status == QueuedStatus.Editing) it.copy(status = QueuedStatus.Pending) else it })

    fun cancel(id: Long): QueuedState =
        copy(items = items.map { if (it.id == id && it.status != QueuedStatus.Sent) it.copy(status = QueuedStatus.Cancelled) else it })

    /** Marks one item as sending and returns its text; the first pending item is used when [id] is absent. */
    fun takeForSend(id: Long? = null): Pair<QueuedState, String?> {
        val target = items.firstOrNull { it.status == QueuedStatus.Pending && (id == null || it.id == id) } ?: return this to null
        val next = copy(items = items.map { if (it.id == target.id) it.copy(status = QueuedStatus.Sending) else it })
        return next to target.text
    }
}

/**
 * Callbacks supplied by the chat screen while a run is active. Call sites without a provider
 * simply render nothing, so the pending bubble looks exactly like before.
 */
class QueuedActions(
    val onEditSubmit: (oldText: String, newText: String) -> Unit,
    val onCancel: (text: String) -> Unit,
    val onSendNow: (text: String) -> Unit,
)

val LocalQueuedActions = compositionLocalOf<QueuedActions?> { null }

/** Edit / cancel / send-now row shown inside the pending user bubble. */
@Composable
fun QueuedMessageInline(text: String) {
    val host = LocalQueuedActions.current ?: return
    var editing by remember(text) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton({ editing = true }, Modifier.padding(0.dp)) {
            Text(tr(R.string.cp_edit), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        TextButton({ host.onCancel(text) }, Modifier.padding(0.dp)) {
            Text(tr(R.string.cp_cancel), color = Muted, fontSize = 12.sp)
        }
        TextButton({ host.onSendNow(text) }, Modifier.padding(0.dp)) {
            Text(tr(R.string.cp_send_now), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    if (editing) {
        QueuedEditDialog(
            initial = text,
            onDismiss = { editing = false },
            onSave = { next -> host.onEditSubmit(text, next); editing = false },
        )
    }
}

@Composable
fun QueuedEditDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ val clean = value.trim(); if (clean.isNotEmpty()) onSave(clean) }, enabled = value.isNotBlank()) {
                Text(tr(R.string.cp_save_edit))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr(R.string.cp_cancel)) } },
        title = { Text(tr(R.string.cp_edit), fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(color = Ink, fontSize = 14.sp),
                minLines = 2,
                maxLines = 8,
            )
        },
    )
}

/** Wires the queued bubble buttons to the chat state without duplicating the send/stop logic. */
@Composable
fun rememberQueuedActions(
    msgs: SnapshotStateList<Msg>,
    queued: SnapshotStateList<String>,
    held: SnapshotStateList<String>,
    onStop: () -> Unit,
    sendNow: (String) -> Unit,
): QueuedActions = remember(msgs, queued, held) {
    QueuedActions(
        onEditSubmit = { old, next ->
            val pending = msgs.filter { it.role == "user" && it.kind == "pending" && it.text == old }
            pending.forEach { m ->
                val i = msgs.indexOfFirst { it.id == m.id }
                if (i >= 0) msgs[i] = m.copy(text = next)
            }
            val qi = queued.indexOf(old)
            if (qi >= 0) queued[qi] = next
            val hi = held.indexOf(old)
            if (hi >= 0) held[hi] = next
        },
        onCancel = { old ->
            msgs.removeAll { it.role == "user" && it.kind == "pending" && it.text == old }
            queued.remove(old)
            held.remove(old)
        },
        onSendNow = { old ->
            msgs.removeAll { it.role == "user" && it.kind == "pending" && it.text == old }
            queued.remove(old)
            held.remove(old)
            onStop()
            sendNow(old)
        },
    )
}
