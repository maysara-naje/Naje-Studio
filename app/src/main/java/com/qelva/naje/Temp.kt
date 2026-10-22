package com.qelva.naje

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Temporary chat: an off-the-record conversation. While on, the chat is never created on the
 * server's chat list, no message is stored, generated files skip the Files library, drafts are not
 * kept, and requests ask the server to skip memory. Leaving the chat (new chat, opening another
 * chat, switching section, or toggling off) drops it from memory for good.
 */
object TempChat {
    var on by mutableStateOf(false)
    val icon get() = Icons.Outlined.HistoryToggleOff
}

/** Quiet strip under the header so it's always clear this conversation won't be kept. */
@Composable fun TempBanner() = AppearIn("temp") {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).field(14.dp).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(TempChat.icon, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(L("محادثة مؤقتة", "Temporary chat"), color = Ink, fontSize = 14.sp, style = MaterialTheme.typography.titleSmall)
            Text(L("لن تُحفظ في السجل ولن يتذكرها ناجي، وتُحذف عند مغادرتها.", "Not saved to history, not remembered by Naje, and gone when you leave."), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
private fun L(ar: String, en: String) = if (Lang.en) en else ar


/** DETAILS §238: leaving a temporary chat with messages asks once. */
object TempLeave {
    var pending by mutableStateOf<(() -> Unit)?>(null)
    fun ask(msgCount: Int, go: () -> Unit) {
        if (!TempChat.on || msgCount <= 3) go() else pending = go
    }
}

@Composable fun TempLeaveDialog() {
    val go = TempLeave.pending ?: return
    AlertDialog(
        onDismissRequest = { TempLeave.pending = null },
        title = { Text(if (Lang.en) "Leave temporary chat?" else "مغادرة المحادثة المؤقتة؟") },
        text = { Text(if (Lang.en) "This chat will be deleted." else "ستُحذف هذه المحادثة.") },
        confirmButton = {
            TextButton({ TempLeave.pending = null; TempChat.on = false; go() }) {
                Text(if (Lang.en) "Leave" else "غادر", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton({ TempLeave.pending = null }) { Text(if (Lang.en) "Stay" else "ابقَ") }
        })
}
