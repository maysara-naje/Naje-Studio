package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

/** Subtle vertical tonal wash behind a temp chat — calm ink/paper, never a purple glow. */
@Composable fun Modifier.tempWash(): Modifier {
    if (IsDark) return this.background(Color.Black)
    val top = Field.copy(alpha = if (IsDark) .35f else .55f)
    val paper = Paper
    return this.then(Modifier.background(Brush.verticalGradient(colorStops = arrayOf(0f to top, 0.45f to paper, 1f to paper))))
}

/** Website TextChatPanel stealth banner: ghost tile + «وضع الدردشة المؤقتة مفعّل» + close. */
@Composable fun TempBanner(onClose: (() -> Unit)? = null) = AppearIn("temp") {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        .clip(RoundedCornerShape(16.dp)).background(if (IsDark) Color(0xFF212121) else Color(0xFFFAFAFA))
        .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7), RoundedCornerShape(16.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(12.dp)).background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFFE4E4E7)), contentAlignment = Alignment.Center) {
            Icon(NajeGhost, null, Modifier.size(18.dp), tint = Ink) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(L("وضع الدردشة المؤقتة مفعّل", "Incognito Chat Active"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(L("لن يتم حفظ هذه المحادثة في السجل وستختفي تلقائياً عند المغادرة.", "Messages stay out of history and will disappear upon leaving."),
                color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
        if (onClose != null) TextButton(onClose) { Text(L("إغلاق", "Close"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = W.zinc700) }
    }
}

/** Empty temp home: ghost mark + short note — text-only, no suggestion chips. */
@Composable fun TempEmpty(modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Text(L("محادثة مؤقتة", "Temporary chat"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            L("هالمحادثة ما بتنحفظ بالسجل. اكتب أي شي، ولما تطلع بتنمحي.", "This chat isn’t saved to history. Write anything — it disappears when you leave."),
            color = Muted, fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
        )
    }
}

/**
 * Top ⋮ overflow for an active temp chat (after the first message) — share transcript, end/delete.
 * Hidden on empty temp so the header stays calm.
 */
@Composable fun TempOverflowMenu(hasMessages: Boolean, transcript: String, onEnd: () -> Unit) {
    if (!TempChat.on || !hasMessages) return
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.floatingCircle(), contentAlignment = Alignment.Center) {
            IconButton({ open = true }, Modifier.size(48.dp)) {
                Icon(Icons.Outlined.MoreVert, Loc.pick("خيارات المحادثة المؤقتة", "Temporary chat options"), tint = Ink, modifier = Modifier.size(22.dp))
            }
        }
        DropdownMenu(open, { open = false }, containerColor = Pop, shape = RoundedCornerShape(16.dp)) {
            DropdownMenuItem(
                { Text(Loc.pick("مشاركة", "Share")) },
                {
                    open = false
                    val body = transcript.ifBlank { Loc.pick("(محادثة مؤقتة فارغة)", "(empty temporary chat)") }
                    ctx.startActivity(android.content.Intent.createChooser(
                        android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, body),
                        Loc.pick("مشاركة", "Share")))
                },
                leadingIcon = { Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)) },
            )
            DropdownMenuItem(
                { Text(Loc.pick("إنهاء المحادثة المؤقتة", "End temporary chat")) },
                { open = false; onEnd() },
                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) },
            )
        }
    }
}

private fun L(ar: String, en: String) = Loc.pick(ar, en)

/** DETAILS §238: leaving a temporary chat with messages asks once. */
object TempLeave {
    var pending by mutableStateOf<(() -> Unit)?>(null)
    fun ask(msgCount: Int, go: () -> Unit) {
        if (!TempChat.on) go()
        else if (msgCount <= 0) { TempChat.on = false; go() }
        else pending = go
    }
}

@Composable fun TempLeaveDialog() {
    val go = TempLeave.pending ?: return
    AlertDialog(
        onDismissRequest = { TempLeave.pending = null },
        title = { Text(Loc.pick("مغادرة المحادثة المؤقتة؟", "Leave temporary chat?")) },
        text = { Text(Loc.pick("ستُحذف هذه المحادثة.", "This chat will be deleted.")) },
        confirmButton = {
            TextButton({ TempLeave.pending = null; TempChat.on = false; go() }) {
                Text(Loc.pick("غادر", "Leave"), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton({ TempLeave.pending = null }) { Text(Loc.pick("ابقَ", "Stay")) }
        })
}
