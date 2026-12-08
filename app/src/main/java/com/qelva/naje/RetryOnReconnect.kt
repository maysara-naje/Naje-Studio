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
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Pure one-shot bookkeeping used by the reconnect coordinator and its unit tests. */
class RetryQueue {
    private val queued = LinkedHashMap<String, String>()
    private val delivered = HashSet<String>()

    @Synchronized fun enqueue(key: String, payload: String): Boolean {
        if (key.isBlank() || key in delivered || key in queued) return false
        queued[key] = payload
        return true
    }

    /** Claims each outstanding item once; a repeated drain returns nothing. */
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

/** Coordinates the existing Outbox with stable per-message Firestore ids and one reconnect attempt. */
object RetryOnReconnect {
    private val reverts = ConcurrentHashMap<Long, () -> Unit>()
    var count by mutableIntStateOf(0)
        private set
    var reconnectTick by mutableIntStateOf(0)
        private set

    private fun p(ctx: Context) = ctx.getSharedPreferences("naje_retry", Context.MODE_PRIVATE)
    private fun read(ctx: Context): JSONObject = runCatching {
        JSONObject(p(ctx).getString("items", "{}") ?: "{}")
    }.getOrElse { JSONObject() }
    private fun write(ctx: Context, value: JSONObject) {
        p(ctx).edit().putString("items", value.toString()).apply()
        count = value.length()
    }
    private fun bucket(chatId: String?, type: String) = chatId ?: "new:${type.ifBlank { "text" }}"

    /** Track one Outbox row and its local user-message id. Metadata survives process recreation. */
    fun track(
        ctx: Context,
        itemId: Long,
        chatId: String?,
        type: String,
        messageId: Long,
        blockedUntilReconnect: Boolean = false,
        revert: (() -> Unit)? = null,
    ) {
        if (itemId == 0L || messageId == 0L) return
        val all = read(ctx)
        val key = itemId.toString()
        val old = all.optJSONObject(key)
        all.put(key, JSONObject()
            .put("m", messageId)
            .put("k", bucket(chatId, type))
            .put("b", old?.optBoolean("b") ?: blockedUntilReconnect))
        if (revert != null) reverts[itemId] = revert
        val cancelled = p(ctx).getStringSet("cancelled", emptySet()).orEmpty().toMutableSet()
        cancelled.remove(itemId.toString())
        p(ctx).edit().putStringSet("cancelled", cancelled).apply()
        write(ctx, all)
    }

    fun messageId(ctx: Context, itemId: Long): Long? =
        read(ctx).optJSONObject(itemId.toString())?.optLong("m")?.takeIf { it != 0L }

    /** A brand-new chat got its server id: the pending rows now belong to that chat's strip. */
    fun adoptBucket(ctx: Context, toChatId: String, type: String) {
        if (toChatId.isBlank()) return
        val from = bucket(null, type)
        val all = read(ctx)
        val keys = all.keys()
        var changed = false
        while (keys.hasNext()) {
            val o = all.optJSONObject(keys.next()) ?: continue
            if (o.optString("k") == from) { o.put("k", toChatId); changed = true }
        }
        if (changed) write(ctx, all)
    }

    /** Intercepted failures wait for a real offline-to-online edge; initially queued offline text is eligible. */
    fun canDrain(ctx: Context, itemId: Long): Boolean =
        itemId.toString() !in p(ctx).getStringSet("cancelled", emptySet()).orEmpty() &&
            read(ctx).optJSONObject(itemId.toString())?.optBoolean("b") != true

    /** The Outbox row is claimed before sending. A network failure creates a fresh tracked row. */
    fun complete(ctx: Context, itemId: Long) {
        val all = read(ctx)
        all.remove(itemId.toString())
        reverts.remove(itemId)
        write(ctx, all)
    }

    fun onReconnect(ctx: Context) {
        val all = read(ctx)
        val keys = all.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            all.optJSONObject(key)?.put("b", false)
        }
        write(ctx, all)
        reconnectTick++
    }

    private fun looksLikeNetwork(e: Throwable): Boolean {
        if ((e as? ApiError)?.code == -1) return true
        if (e is java.io.IOException || e is java.net.UnknownHostException || e is java.net.ConnectException) return true
        val msg = e.message.orEmpty().lowercase()
        return msg.contains("unable to resolve") || msg.contains("failed to connect") ||
            (e.cause != null && e.cause is java.io.IOException)
    }

    /** Keep the user bubble pending and queue one retry after connectivity returns. */
    fun intercept(
        ctx: Context,
        chatId: String?,
        type: String,
        storedText: String,
        visibleText: String,
        e: Throwable,
        msgs: MutableList<Msg>,
        messageId: Long? = null,
    ): Boolean {
        if (visibleText.isBlank() || (type.isNotBlank() && type != "text" && type != "general")) return false
        if (!looksLikeNetwork(e)) return false
        val um = msgs.lastOrNull { it.role == "user" && it.id == messageId && it.kind != "pending" }
            ?: msgs.lastOrNull { it.role == "user" && it.kind != "pending" && (it.text == visibleText || storedText.endsWith("\n\n" + it.text)) }
            ?: return false
        if (read(ctx).let { all -> all.keys().asSequence().any { all.optJSONObject(it)?.optLong("m") == um.id } }) return true
        val itemId = Outbox.add(ctx, chatId, type.ifBlank { "text" }, storedText)
        val idx = msgs.indexOfFirst { it.id == um.id }
        if (idx >= 0) msgs[idx] = um.copy(kind = "pending", quoteId = itemId)
        track(ctx, itemId, chatId, type, um.id, blockedUntilReconnect = true) {
            val i = msgs.indexOfFirst { it.id == um.id }
            if (i >= 0) msgs[i] = um
        }
        return true
    }

    private fun cancelMatching(ctx: Context, wantedBucket: String?) {
        val all = read(ctx)
        val cancelled = p(ctx).getStringSet("cancelled", emptySet()).orEmpty().toMutableSet()
        val ids = all.keys().asSequence().toList()
        ids.forEach { key ->
            val item = all.optJSONObject(key) ?: return@forEach
            if (wantedBucket == null || item.optString("k") == wantedBucket) {
                cancelled.add(key)
                key.toLongOrNull()?.let { id ->
                    Outbox.drop(ctx, id)
                    reverts.remove(id)?.let { runCatching { it() } }
                }
                all.remove(key)
            }
        }
        p(ctx).edit().putStringSet("cancelled", cancelled).apply()
        write(ctx, all)
    }

    fun cancel(ctx: Context, chatId: String?, type: String) = cancelMatching(ctx, bucket(chatId, type))
    fun cancelAll(ctx: Context) = cancelMatching(ctx, null)

    private fun pendingCount(ctx: Context, chatId: String?, type: String): Int {
        count // Recompose after track/complete/cancel.
        val wanted = bucket(chatId, type)
        val all = read(ctx)
        return all.keys().asSequence().count { all.optJSONObject(it)?.optString("k") == wanted }
    }

    /** Stable idempotency key derived from the local message id, scoped to this account and chat. */
    fun userDocId(chatId: String?, messageId: Long): String = stableId(chatId, messageId, "user")
    fun assistantDocId(chatId: String?, messageId: Long): String = stableId(chatId, messageId, "assistant")

    private fun stableId(chatId: String?, messageId: Long, role: String): String {
        val raw = "${Backend.uid.orEmpty()}|${chatId ?: "new"}|$messageId|$role"
        val hash = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "android_" + hash.take(16).joinToString("") { "%02x".format(it) }
    }

    /** On retry, read the deterministic server doc first; either way, patch the same doc instead of duplicating it. */
    suspend fun saveUserMessage(chatId: String, text: String, messageId: Long, checkExisting: Boolean): String {
        val docId = userDocId(chatId, messageId)
        if (checkExisting) {
            val existing = runCatching { Backend.fsGet("messages", docId) }.getOrNull()
            if (existing != null && existing.optString("chatId") == chatId && existing.optString("role") == "user") return docId
        }
        return Backend.saveMessage(chatId, "user", text, JSONObject().put("clientMessageId", docId), docId = docId)
    }

    /**
     * BUG27: the send path used to swallow a failed user-message save silently. Log it (no message text)
     * and retry once; the retry re-reads the same deterministic doc, so it never duplicates the message.
     */
    suspend fun saveUserMessageOrRetry(
        chatId: String,
        text: String,
        messageId: Long,
        checkExisting: Boolean,
        save: suspend (Boolean) -> String = { check -> saveUserMessage(chatId, text, messageId, check) },
        log: (String) -> Unit = { android.util.Log.w("NajeSave", it) },
        backoffMs: Long = 600L,
    ): String? {
        for (attempt in 0..1) {
            try {
                return save(checkExisting || attempt > 0)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                log("user message save failed (attempt ${attempt + 1}/2, chat=$chatId): ${e.javaClass.simpleName} ${(e as? ApiError)?.code ?: ""}".trim())
                if (attempt == 0) kotlinx.coroutines.delay(backoffMs)
            }
        }
        return null
    }

    @Composable fun PendingStrip(ctx: Context, chatId: String? = null, type: String = "text") {
        if (pendingCount(ctx, chatId, type) <= 0) return
        Row(
            Modifier.fillMaxWidth().background(Field).padding(horizontal = 16.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Schedule, null, Modifier.size(14.dp), tint = Ink)
            Text(
                if (Lang.en) "Waiting for a connection. One retry will be sent when you're back online." else "بانتظار الاتصال. رح نعيد الإرسال مرة واحدة لما ترجع الشبكة.",
                Modifier.weight(1f).padding(horizontal = 8.dp),
                color = Ink, fontSize = 12.sp, lineHeight = 16.sp,
            )
            Text(
                if (Lang.en) "Cancel" else "إلغاء",
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { cancel(ctx, chatId, type) }.padding(horizontal = 8.dp, vertical = 4.dp),
                color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
