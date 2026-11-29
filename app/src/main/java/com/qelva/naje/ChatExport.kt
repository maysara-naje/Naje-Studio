package com.qelva.naje

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Export a conversation from the chat ⋮ menu as Markdown, plain text, or PDF.
 * Only the user/assistant prose and attachment links go out: cost, token and admin fields never do,
 * and progress/note rows (tool noise) are dropped.
 */
object ChatExport {
    data class Request(val chatId: String?, val title: String)
    enum class Format { MARKDOWN, TEXT, PDF }

    var pending by mutableStateOf<Request?>(null)
    var busy by mutableStateOf(false)

    private fun envelope(msgs: List<Msg>): List<Msg> = msgs.map { it.copy(text = clean(it.text)) }.filter { m ->
        m.kind !in setOf("progress", "note", "insufficient") && (m.text.isNotBlank() || m.media.isNotEmpty())
    }

    private fun clean(text: String): String = text
        .replace(Regex("(?m)^__NAJE_[A-Z0-9_]+__:.*$"), "")
        .replace(Regex("(?m)^\\[tool[^]]*].*$"), "")
        .trim()

    fun markdown(msgs: List<Msg>, title: String): String = buildString {
        append("# ").append(title.ifBlank { if (Lang.en) "Chat" else "محادثة" }).append("\n\n")
        envelope(msgs).forEach { m ->
            append("**").append(if (m.role == "user") (if (Lang.en) "You" else "أنت") else "Naje").append("**\n\n")
            val body = clean(m.text)
            if (body.isNotBlank()) { append(body); append("\n\n") }
            m.media.forEach { u -> append("- ").append(if (isImage(u)) "![" else "[").append(if (Lang.en) "attachment" else "مرفق").append("](").append(u).append(")\n") }
            if (m.media.isNotEmpty()) append("\n")
        }
    }.trimEnd() + "\n"

    fun plain(msgs: List<Msg>, title: String): String = buildString {
        append(title.ifBlank { if (Lang.en) "Chat" else "محادثة" }).append("\n")
        append("─".repeat(24)).append("\n\n")
        envelope(msgs).forEach { m ->
            append(if (m.role == "user") (if (Lang.en) "You:" else "أنت:") else "Naje:").append("\n")
            val body = clean(m.text)
            if (body.isNotBlank()) { append(body); append("\n") }
            m.media.forEach { append("• ").append(it).append("\n") }
            append("\n")
        }
    }

    private fun isImage(u: String) = Regex("(?i)\\.(png|jpe?g|webp|gif|heic)(\\?|$)").containsMatchIn(u)

    suspend fun messagesFor(ctx: Context, chatId: String?): List<Msg> {
        val id = chatId ?: CurrentChat.id ?: return emptyList()
        if (id.startsWith("android-")) return Local.load(ctx, id)
        val remote = runCatching { Backend.remoteMessages(id) }.getOrNull()
        if (!remote.isNullOrEmpty()) return remote.map { o ->
            Msg(
                o.optString("role").ifBlank { "assistant" },
                o.optString("content"),
                o.optString("kind").ifBlank { if (o.optString("role") == "user") "user" else "reply" },
                media = o.optJSONArray("mediaUrls")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
            )
        }
        return ChatCache.thread(ctx, id)
    }

    fun export(ctx: Context, req: Request, msgs: List<Msg>, format: Format) {
        val title = req.title.ifBlank { if (Lang.en) "Chat" else "محادثة" }
        if (format == Format.PDF) { exportChatPdf(ctx, envelope(msgs), title); return }
        val body = if (format == Format.MARKDOWN) markdown(msgs, title) else plain(msgs, title)
        val ext = if (format == Format.MARKDOWN) "md" else "txt"
        val mime = if (format == Format.MARKDOWN) "text/markdown" else "text/plain"
        val safe = title.replace(Regex("""[^\p{L}\p{N}_-]+"""), "-").trim('-').take(40).ifBlank { "chat" }
        val dir = java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }
        val f = java.io.File(dir, "naje-$safe-${System.currentTimeMillis()}.$ext")
        f.writeText(body, Charsets.UTF_8)
        shareFile(ctx, f, mime)
    }

    private fun shareFile(ctx: Context, f: java.io.File, mime: String) {
        runCatching {
            val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, u)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(Intent.createChooser(i, if (Lang.en) "Share chat" else "مشاركة المحادثة"))
        }.onFailure {
            android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't prepare the file." else "ما قدرنا نجهّز الملف.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

/** Hosted once by the app shell so the format sheet survives the chat menu closing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ChatExportHost(preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val req = ChatExport.pending ?: return
    ModalBottomSheet(
        onDismissRequest = { ChatExport.pending = null },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Bar,
    ) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(if (Lang.en) "Export chat" else "تصدير المحادثة", Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            listOf(
                Triple(ChatExport.Format.MARKDOWN, Icons.Outlined.Description, if (Lang.en) "Markdown (.md)" else "Markdown (‎.md‎)"),
                Triple(ChatExport.Format.TEXT, Icons.Outlined.TextSnippet, if (Lang.en) "Plain text (.txt)" else "نص عادي (‎.txt‎)"),
                Triple(ChatExport.Format.PDF, Icons.Outlined.PictureAsPdf, if (Lang.en) "PDF" else "PDF"),
            ).forEach { (fmt, icon, label) ->
                ExportRow(icon, label, enabled = !ChatExport.busy) {
                    ChatExport.pending = null
                    if (preview) { android.widget.Toast.makeText(ctx, label, android.widget.Toast.LENGTH_SHORT).show(); return@ExportRow }
                    ChatExport.busy = true
                    scope.launch {
                        val msgs = runCatching { ChatExport.messagesFor(ctx, req.chatId) }.getOrDefault(emptyList())
                        if (msgs.isEmpty()) android.widget.Toast.makeText(ctx, if (Lang.en) "Nothing to export yet." else "ما في محتوى للتصدير بعد.", android.widget.Toast.LENGTH_SHORT).show()
                        else runCatching { ChatExport.export(ctx, req, msgs, fmt) }
                        ChatExport.busy = false
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Icon(Icons.Outlined.IosShare, null, Modifier.padding(end = 8.dp, top = 2.dp), tint = Muted)
                Text(if (Lang.en) "Files open in the system share sheet and keep the Arabic order." else "الملف بيفتح بشاشة المشاركة وبيحافظ على ترتيب العربي.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
}

@Composable private fun ExportRow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.padding(end = 12.dp), tint = Ink)
        Text(label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/** «تصدير» row for the chat actions sheet. */
@Composable fun ChatExportActionRow(chatId: String?, title: String, close: () -> Unit) {
    ChatMenuExtraRow(Icons.Outlined.IosShare, if (Lang.en) "Export" else "تصدير") {
        ChatExport.pending = ChatExport.Request(chatId, title)
        close()
    }
}
