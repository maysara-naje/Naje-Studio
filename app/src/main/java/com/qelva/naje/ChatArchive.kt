package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Server chats keep «مؤرشفة» in the same Firestore document the app already patches for isPinned.
 * Device-only chats («android-…») have no document, so their flag lives on the device.
 * The local mirror also lets the list stay filtered while offline.
 */
object ChatArchive {
    private fun p(c: Context) = c.getSharedPreferences("naje_archive", Context.MODE_PRIVATE)

    fun isLocalArchived(c: Context, id: String): Boolean = id.isNotBlank() && p(c).getBoolean(id, false)

    fun setLocalArchived(c: Context, id: String, archived: Boolean) {
        if (id.isBlank()) return
        p(c).edit().apply { if (archived) putBoolean(id, true) else remove(id) }.apply()
    }

    /** Sign-out wipe: local archive flags + queued patches of the previous account. */
    fun clear(c: Context) { c.getSharedPreferences("naje_archive", Context.MODE_PRIVATE).edit().clear().apply() }

    /** A remote chats document carries the flag; the local mirror covers the offline and device-only cases. */
    fun isArchived(c: Context, doc: JSONObject): Boolean {
        val id = doc.optString("_id")
        return doc.optBoolean("isArchived") || isLocalArchived(c, id)
    }

    fun localIds(c: Context): Set<String> = p(c).all.entries.filter { it.value == true }.map { it.key }.toSet()

    private fun pending(c: Context) = c.getSharedPreferences("naje_archive", Context.MODE_PRIVATE).getStringSet("pending", emptySet()).orEmpty()
    private fun savePending(c: Context, ids: Set<String>) =
        p(c).edit().putStringSet("pending", ids).apply()

    /** Mirror the server flag so every recent list and offline cache applies the same filter.
     *  A chat archived while the write was offline stays archived locally and the patch is retried here. */
    suspend fun mirrorRemote(c: Context, docs: List<JSONObject>) {
        val pend = pending(c).toMutableSet()
        val seen = HashSet<String>()
        docs.forEach { doc ->
            val id = doc.optString("_id")
            if (id.isBlank()) return@forEach
            seen.add(id)
            if (id in pend) {
                val want = isLocalArchived(c, id)
                val ok = runCatching { Backend.fsPatch("chats", id, JSONObject().put("isArchived", want)) }.isSuccess
                if (ok) pend.remove(id) else setLocalArchived(c, id, want)
            } else setLocalArchived(c, id, doc.optBoolean("isArchived"))
        }
        pend.retainAll(seen)
        savePending(c, pend)
    }

    fun recents(c: Context, rows: List<Triple<String, String, Long>>): List<Triple<String, String, Long>> =
        rows.filterNot { isLocalArchived(c, it.first) }

    /** Server chats: patch the document (retried later if the network is down). Device chats: the local flag only. */
    suspend fun setArchived(c: Context, id: String, archived: Boolean): Result<Unit> = runCatching {
        if (id.isBlank()) return@runCatching
        setLocalArchived(c, id, archived)
        ChatCache.setArchived(c, id, archived)
        if (!id.startsWith("android-")) {
            val ok = runCatching { Backend.fsPatch("chats", id, JSONObject().put("isArchived", archived)) }.isSuccess
            savePending(c, if (ok) pending(c) - id else pending(c) + id)
        }
    }
}

/** Resolve a row's current flag, including a server chat opened outside the main chats list. */
@Composable fun rememberChatArchived(chatId: String?, remoteValue: Boolean? = null): Boolean {
    val ctx = LocalContext.current
    var archived by remember(chatId, remoteValue) {
        mutableStateOf(remoteValue ?: (chatId != null && ChatArchive.isLocalArchived(ctx, chatId)))
    }
    LaunchedEffect(chatId, remoteValue) {
        if (remoteValue != null) archived = remoteValue
        else if (chatId != null && !chatId.startsWith("android-")) {
            runCatching { Backend.fsGet("chats", chatId) }.getOrNull()?.let { doc ->
                archived = doc.optBoolean("isArchived")
                ChatArchive.setLocalArchived(ctx, chatId, archived)
            }
        }
    }
    return archived
}

/** One row in a chat actions sheet; matches the menu rows beside it. */
@Composable fun ChatMenuExtraRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .heightIn(min = 40.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = Muted)
        Text(label, Modifier.padding(start = 12.dp), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** «أرشفة» / «إلغاء الأرشفة» row for the chat actions sheet. */
@Composable fun ChatArchiveActionRow(
    chatId: String?,
    title: String,
    preview: Boolean,
    onChanged: () -> Unit,
    close: () -> Unit,
    remoteValue: Boolean? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var archived = rememberChatArchived(chatId, remoteValue)
    var busy by remember { mutableStateOf(false) }
    if (chatId == null) return
    val label = if (archived) (if (Lang.en) "Unarchive" else "إلغاء الأرشفة") else (if (Lang.en) "Archive" else "أرشفة")
    ChatMenuExtraRow(if (archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, label) {
        if (busy) return@ChatMenuExtraRow
        val target = !archived
        if (preview) {
            archived = target; ChatArchive.setLocalArchived(ctx, chatId, target); onChanged(); close(); return@ChatMenuExtraRow
        }
        busy = true
        scope.launch {
            val r = ChatArchive.setArchived(ctx, chatId, target)
            busy = false
            if (r.isSuccess) {
                archived = target
                onChanged()
                close()
                android.widget.Toast.makeText(
                    ctx,
                    if (target) (if (Lang.en) "Chat archived" else "تمت أرشفة المحادثة")
                    else (if (Lang.en) "Chat unarchived" else "رجعت المحادثة من الأرشيف"),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            } else {
                android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't archive the chat." else "ما زبطت الأرشفة، جرّب كمان مرة.", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
}
