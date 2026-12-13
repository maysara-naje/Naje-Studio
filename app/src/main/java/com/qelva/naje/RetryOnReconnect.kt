package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Pure bookkeeping for a send that failed while the device was offline.
 * A message id is accepted at most once and delivered at most once, so a reconnect
 * that races with another screen cannot send the same message twice.
 */
class RetryQueue {
    private val queued = LinkedHashMap<String, String>()
    private val delivered = HashSet<String>()

    @Synchronized fun enqueue(key: String, payload: String): Boolean {
        if (key.isBlank() || key in delivered || key in queued) return false
        queued[key] = payload
        return true
    }

    /** Hands the outstanding items to the caller once; a second call returns nothing. */
    @Synchronized fun drain(): List<Pair<String, String>> {
        val out = queued.entries.map { it.key to it.value }
        queued.keys.forEach { delivered.add(it) }
        queued.clear()
        return out
    }

    @Synchronized fun cancel(key: String) { queued.remove(key) }

    @Synchronized fun clear() { queued.clear() }

    @Synchronized fun isQueued(key: String) = key in queued

    @Synchronized fun isDelivered(key: String) = key in delivered

    @Synchronized fun size() = queued.size
}

/**
 * Offline retry for a send that fails because the connection dropped mid-flight.
 * The text goes into the existing Outbox (which the chat screen already drains when the
 * network returns), the user bubble stays as «بانتظار الاتصال», and the queue guarantees
 * one delivery per message id.
 */
object RetryOnReconnect {
    private class Entry(val key: String, val itemId: Long, val revert: () -> Unit)

    private val queue = RetryQueue()
    private val entries = mutableListOf<Entry>()
    var count by mutableIntStateOf(0)
        private set

    private fun looksLikeNetwork(e: Throwable): Boolean {
        val api = e as? ApiError
        if (api != null && api.code == -1) return true
        if (e is java.io.IOException || e is java.net.UnknownHostException || e is java.net.ConnectException) return true
        val msg = (e.message ?: "").lowercase()
        return msg.contains("unable to resolve") || msg.contains("failed to connect") || msg.contains("network") ||
            (e.cause != null && (e.cause is java.io.IOException || e.cause is java.net.UnknownHostException))
    }

    /** True when the failure was a network drop and the text is now waiting for the connection. */
    fun intercept(ctx: Context, chatId: String?, type: String, text: String, e: Throwable, msgs: MutableList<Msg>): Boolean {
        if (text.isBlank()) return false
        if (type.isNotBlank() && type != "text" && type != "general") return false
        if (!looksLikeNetwork(e)) return false
        val um = msgs.lastOrNull { it.role == "user" && it.text == text && it.kind != "pending" } ?: return false
        val key = "send:${chatId ?: "new"}:${um.id}"
        if (!queue.enqueue(key, text)) return true
        val itemId = Outbox.add(ctx, chatId, type.ifBlank { "text" }, text)
        val idx = msgs.indexOf(um)
        if (idx >= 0) msgs[idx] = um.copy(kind = "pending")
        entries += Entry(key, itemId) {
            val i = msgs.indexOfFirst { it.id == um.id }
            if (i >= 0) msgs[i] = msgs[i].copy(kind = "user")
        }
        count = queue.size()
        return true
    }

    /** The network is back: mark the queued sends as claimed; the chat's Outbox effect delivers each once. */
    fun onReconnect() {
        if (queue.size() == 0) { count = 0; entries.clear(); return }
        queue.drain()
        entries.clear()
        count = 0
    }

    /** Drop every waiting send (cancel). The text stays on screen as an ordinary user message. */
    fun cancelAll(ctx: Context) {
        queue.clear()
        entries.forEach { Outbox.drop(ctx, it.itemId); runCatching { it.revert() } }
        entries.clear()
        count = 0
    }
}

/** Thin line above the composer while a failed send waits for the connection. */
@Composable fun RetryOnReconnect.PendingStrip(ctx: Context) {
    if (count <= 0) return
    Row(
        Modifier.fillMaxWidth().background(Field).padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Schedule, null, Modifier.size(14.dp), tint = Ink)
        Text(
            if (Lang.en) "Your message is waiting for the connection and will be sent once." else "رسالتك بانتظار الاتصال ورح تنبعت مرة واحدة.",
            Modifier.weight(1f).padding(horizontal = 8.dp),
            color = Ink, fontSize = 12.sp, lineHeight = 16.sp,
        )
        Text(
            if (Lang.en) "Cancel" else "إلغاء",
            Modifier.clip(RoundedCornerShape(8.dp)).clickable { RetryOnReconnect.cancelAll(ctx) }.padding(horizontal = 8.dp, vertical = 4.dp),
            color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}
