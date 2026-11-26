package com.qelva.naje

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob

/** Process-wide scope for chat sends/streams/polls so leaving or recreating the activity does not cancel work. */
object AppScope {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}

/** Persists the active chat/tab/studio across activity recreation and short background trips. */
object LastChat {
    private const val PREFS = "naje_last_chat"
    private const val MAX_IDLE_MS = 30L * 60L * 1000L

    data class Snap(
        val chatId: String?,
        val type: String,
        val studioId: String?,
        val studioChatId: String?,
        val tab: String,
        val leftAt: Long,
        val pendingNew: Boolean,
    )

    @Volatile
    var recreated: Boolean = false

    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(
        ctx: Context,
        chatId: String?,
        type: String,
        studioId: String?,
        studioChatId: String?,
        tab: String,
        pendingNew: Boolean = (chatId == null && studioId == null),
    ) {
        val now = System.currentTimeMillis()
        p(ctx).edit().apply {
            putBoolean("saved", true)
            if (chatId.isNullOrBlank()) remove("chatId") else putString("chatId", chatId)
            putString("type", type.ifBlank { "text" })
            if (studioId.isNullOrBlank()) remove("studioId") else putString("studioId", studioId)
            if (studioChatId.isNullOrBlank()) remove("studioChatId") else putString("studioChatId", studioChatId)
            putString("tab", tab.ifBlank { Tab.Chat.name })
            putBoolean("pendingNew", pendingNew)
            putLong("leftAt", now)
        }.apply()
    }

    fun markLeft(ctx: Context) {
        p(ctx).edit().putLong("leftAt", System.currentTimeMillis()).apply()
    }

    fun markReturned(ctx: Context) {
        p(ctx).edit().putLong("leftAt", System.currentTimeMillis()).apply()
    }

    fun clearIfMatch(ctx: Context, id: String) {
        if (id.isBlank()) return
        val sp = p(ctx)
        val cid = sp.getString("chatId", null)
        val scid = sp.getString("studioChatId", null)
        if (cid == id || scid == id) {
            sp.edit().apply {
                if (cid == id) remove("chatId")
                if (scid == id) remove("studioChatId")
                putBoolean("pendingNew", true)
            }.apply()
        }
    }

    fun restore(ctx: Context): Snap? {
        val sp = p(ctx)
        if (!sp.getBoolean("saved", false)) return null
        val leftAt = sp.getLong("leftAt", 0L)
        val recent = leftAt > 0L && (System.currentTimeMillis() - leftAt) < MAX_IDLE_MS
        val running = LiveChats.anyRunning() || BgTasks.items.any { it.status == "running" }
        if (!recreated && !recent && !running) return null
        return Snap(
            chatId = sp.getString("chatId", null)?.takeIf { it.isNotBlank() },
            type = sp.getString("type", "text")?.takeIf { it.isNotBlank() } ?: "text",
            studioId = sp.getString("studioId", null)?.takeIf { it.isNotBlank() },
            studioChatId = sp.getString("studioChatId", null)?.takeIf { it.isNotBlank() },
            tab = sp.getString("tab", Tab.Chat.name)?.takeIf { it.isNotBlank() } ?: Tab.Chat.name,
            leftAt = leftAt,
            pendingNew = sp.getBoolean("pendingNew", false),
        )
    }
}

/** Process-level holder so a recreated WebChatScreen re-attaches to the exact live state and running job. */
object LiveChats {
    class Live(val msgs: SnapshotStateList<Msg>) {
        internal val busyState = mutableStateOf(false)
        internal val detachedState = mutableStateOf(false)
        internal val remoteIdState = mutableStateOf<String?>(null)
        internal val activityState = mutableStateOf<String?>(null)
        internal val slowState = mutableStateOf(false)
        internal val pollingState = mutableStateOf(false)
        internal val workerIdState = mutableStateOf<String?>(null)
        internal val workerSectionState = mutableStateOf("chat")
        internal val jobState = mutableStateOf<Job?>(null)

        var busy: Boolean by busyState
        var detached: Boolean by detachedState
        var remoteId: String? by remoteIdState
        var activity: String? by activityState
        var slow: Boolean by slowState
        var polling: Boolean by pollingState
        var workerId: String? by workerIdState
        var workerSection: String by workerSectionState
        var job: Job? by jobState
    }

    val map = mutableStateMapOf<String, Live>()
    internal var activePending by mutableStateOf<Live?>(null)

    fun get(id: String): Live? = map[id]

    fun put(id: String, live: Live) {
        if (id.isBlank()) return
        map[id] = live
        if (activePending === live) activePending = null
    }

    fun drop(id: String) {
        if (id.isBlank()) return
        map.remove(id)?.let { live ->
            live.job?.cancel()
            live.busy = false
            live.detached = false
        }
        if (activePending?.remoteId == id) {
            activePending?.job?.cancel()
            activePending = null
        }
    }

    fun anyRunning(): Boolean =
        map.values.any { it.busy || it.job?.isActive == true } ||
            (activePending?.let { it.busy || it.job?.isActive == true } == true)

    fun anyGenerating(): Boolean =
        map.values.any { it.busy && !it.detached } ||
            (activePending?.let { it.busy && !it.detached } == true)
}
