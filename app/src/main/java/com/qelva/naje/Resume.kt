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
import kotlinx.coroutines.launch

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

    /** Sign-out wipe: the next account must not restore the previous chat/tab. */
    fun clear(ctx: Context) { p(ctx).edit().clear().apply() }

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
        internal val bgJobState = mutableStateOf<Job?>(null)
        internal val inlineBusyState = mutableStateOf(false)
        internal val bgBusyState = mutableStateOf(false)
        internal val activeJobIdState = mutableStateOf<String?>(null)

        var busy: Boolean by busyState
        var detached: Boolean by detachedState
        var remoteId: String? by remoteIdState
        var activity: String? by activityState
        var slow: Boolean by slowState
        var polling: Boolean by pollingState
        var workerId: String? by workerIdState
        var workerSection: String by workerSectionState
        var job: Job? by jobState
        var bgJob: Job? by bgJobState
        var inlineBusy: Boolean by inlineBusyState
        var bgBusy: Boolean by bgBusyState
        var activeJobId: String? by activeJobIdState

        fun syncFlags() {
            busy = inlineBusy || bgBusy
            detached = bgBusy && !inlineBusy
        }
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
            live.bgJob?.cancel()
            live.job = null
            live.bgJob = null
            live.inlineBusy = false
            live.bgBusy = false
            live.syncFlags()
        }
        if (activePending?.remoteId == id) {
            activePending?.job?.cancel()
            activePending?.bgJob?.cancel()
            activePending = null
        }
    }

    fun anyRunning(): Boolean =
        map.values.any { it.busy || it.inlineBusy || it.bgBusy || it.job?.isActive == true || it.bgJob?.isActive == true } ||
            (activePending?.let { it.busy || it.inlineBusy || it.bgBusy || it.job?.isActive == true || it.bgJob?.isActive == true } == true)

    fun anyGenerating(): Boolean =
        map.values.any { it.inlineBusy || (it.busy && !it.detached) } ||
            (activePending?.let { it.inlineBusy || (it.busy && !it.detached) } == true)
}

/**
 * Persistent background generation job coordinator (image, video, voice, document).
 * Survives screen navigation, chat switches, app backgrounding, and process recreation:
 * tracks (jobId -> chatId), polls generation_jobs/{jobId} in AppScope, and delivers
 * the finished message + media directly into the matching chatId (in-memory LiveChats,
 * Firestore messages/assistant_{jobId}, local ChatCache, and image library).
 */
object BgGenJobs {
    private const val PREFS = "naje_bg_gen_jobs"
    private const val KEY = "entries"
    private const val MAX_AGE_MS = 30L * 60L * 1000L

    data class Entry(
        val jobId: String,
        val chatId: String,
        val chatType: String,
        val genType: String,
        val prompt: String,
        val aspect: String,
        val placeholderMsgId: Long,
        val createdAt: Long = System.currentTimeMillis(),
    )

    private val entries = mutableStateMapOf<String, Entry>()
    private val pollers = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val delivered = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    @Volatile private var hydrated = false

    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasActive(): Boolean = entries.isNotEmpty() || pollers.values.any { it.isActive }

    fun activeForChat(chatId: String?): Entry? {
        if (chatId.isNullOrBlank()) return null
        return entries.values.firstOrNull { it.chatId == chatId }
    }

    private fun hydrate(ctx: Context) {
        if (hydrated) return
        hydrated = true
        val now = System.currentTimeMillis()
        runCatching {
            val arr = org.json.JSONArray(p(ctx).getString(KEY, "[]") ?: "[]")
            var pruned = false
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val jid = o.optString("jobId")
                val cid = o.optString("chatId")
                val created = o.optLong("createdAt", 0L)
                if (jid.isBlank() || cid.isBlank() || (created > 0L && now - created > MAX_AGE_MS)) {
                    pruned = true
                    continue
                }
                entries[jid] = Entry(
                    jobId = jid,
                    chatId = cid,
                    chatType = o.optString("chatType", "image").ifBlank { "image" },
                    genType = o.optString("genType", "image").ifBlank { "image" },
                    prompt = o.optString("prompt"),
                    aspect = o.optString("aspect", "1:1").ifBlank { "1:1" },
                    placeholderMsgId = o.optLong("placeholderMsgId", 0L),
                    createdAt = if (created > 0L) created else now,
                )
            }
            if (pruned) persist(ctx)
        }
    }

    private fun persist(ctx: Context) {
        val arr = org.json.JSONArray()
        entries.values.forEach { e ->
            arr.put(
                org.json.JSONObject()
                    .put("jobId", e.jobId)
                    .put("chatId", e.chatId)
                    .put("chatType", e.chatType)
                    .put("genType", e.genType)
                    .put("prompt", e.prompt.take(300))
                    .put("aspect", e.aspect)
                    .put("placeholderMsgId", e.placeholderMsgId)
                    .put("createdAt", e.createdAt)
            )
        }
        p(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    /** Record a newly created job so it can be resumed even if the process dies or user leaves the chat. */
    fun track(ctx: Context, entry: Entry) {
        if (entry.jobId.isBlank() || entry.chatId.isBlank()) return
        val app = ctx.applicationContext
        hydrate(app)
        entries[entry.jobId] = entry
        persist(app)
        WorkKeeper.sync(app, true, entry.prompt.take(60))
    }

    /** Mark a job finished (called when foreground WebChatScreen already handled completion cleanly). */
    fun complete(ctx: Context, jobId: String) {
        if (jobId.isBlank()) return
        val app = ctx.applicationContext
        delivered.add(jobId)
        pollers.remove(jobId)?.cancel()
        entries.remove(jobId)
        persist(app)
    }

    /** Resume polling all persisted background jobs (called on app launch, foreground return, and chat open). */
    fun resumeAll(ctx: Context) {
        val app = ctx.applicationContext
        hydrate(app)
        if (Backend.uid == null) return
        val now = System.currentTimeMillis()
        entries.values.toList().forEach { e ->
            if (now - e.createdAt > MAX_AGE_MS) {
                entries.remove(e.jobId)
                persist(app)
            } else {
                ensurePoller(app, e)
            }
        }
    }

    /** Check Firestore for any recent in-flight or just-completed generation_jobs belonging to [chatId]. */
    suspend fun checkRemoteForChat(ctx: Context, chatId: String): Boolean {
        val app = ctx.applicationContext
        val uid = Backend.uid ?: return false
        hydrate(app)
        entries.values.firstOrNull { it.chatId == chatId }?.let { e ->
            ensurePoller(app, e)
            return true
        }
        val jobs = runCatching { Backend.fsQuery("generation_jobs", mapOf("chatId" to chatId, "ownerId" to uid), 15) }
            .getOrDefault(emptyList())
            .sortedByDescending { it.optLong("createdAt", 0L) }
        val now = System.currentTimeMillis()
        val recent = jobs.firstOrNull { j ->
            val created = j.optLong("createdAt", 0L)
            created > 0L && (now - created) < MAX_AGE_MS
        } ?: return false
        val jid = recent.optString("_id").ifBlank { recent.optString("id") }
        if (jid.isBlank() || jid in delivered) return false
        val st = recent.optString("status").lowercase()
        val genType = recent.optString("type", "image").ifBlank { "image" }
        val entry = Entry(
            jobId = jid,
            chatId = chatId,
            chatType = genType,
            genType = genType,
            prompt = recent.optString("prompt"),
            aspect = recent.optString("aspectRatio", "1:1").ifBlank { "1:1" },
            placeholderMsgId = 0L,
            createdAt = recent.optLong("createdAt", now),
        )
        return when {
            st in listOf("queued", "generating", "running", "processing", "editing", "pending") -> {
                track(app, entry)
                ensurePoller(app, entry)
                true
            }
            st in listOf("completed", "succeeded", "done", "finished") -> {
                val live = LiveChats.get(chatId)
                val alreadyHas = live?.msgs?.any { it.remoteId == "assistant_$jid" && it.media.isNotEmpty() } == true
                if (!alreadyHas) {
                    deliverCompleted(app, entry, recent)
                    true
                } else false
            }
            else -> false
        }
    }

    /** Trigger an immediate poll check when returning to foreground. */
    fun nudge(ctx: Context) {
        val app = ctx.applicationContext
        hydrate(app)
        if (Backend.uid == null) return
        entries.values.toList().forEach { e ->
            val live = LiveChats.get(e.chatId)
            val foregroundActive = live?.job?.isActive == true && live.activeJobId == e.jobId
            if (!foregroundActive) {
                ensurePoller(app, e)
            }
        }
    }

    private fun ensurePoller(ctx: Context, entry: Entry) {
        val live = LiveChats.get(entry.chatId)
        if (live?.job?.isActive == true && live.activeJobId == entry.jobId) return
        val existing = pollers[entry.jobId]
        if (existing?.isActive == true) return
        val job = AppScope.scope.launch {
            try {
                BgTasks.start(entry.jobId, entry.genType, entry.prompt.ifBlank { entry.genType }.take(140))
                WorkKeeper.sync(ctx, true, entry.prompt.take(60))
                val done = Backend.pollJob(
                    jobId = entry.jobId,
                    surface = false,
                    maxMs = if (entry.genType == "video") 900_000L else 690_000L,
                    request = entry.prompt,
                    lateStageCapMs = Backend.POLL_LATE_STAGE_CAP_MS,
                    resultMessageFallback = true,
                ) { tick ->
                    BgTasks.update(entry.jobId, listOf(tick))
                    LiveChats.get(entry.chatId)?.let { lv ->
                        if (lv.activeJobId == null || lv.activeJobId == entry.jobId) {
                            lv.activeJobId = entry.jobId
                            lv.polling = true
                            lv.activity = tr(R.string.s_0b1afb6f, tick)
                        }
                    }
                }
                deliverCompleted(ctx, entry, done)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                deliverFailure(ctx, entry, t)
            } finally {
                pollers.remove(entry.jobId)
                val stillRunning = BgTasks.items.any { it.status == "running" } || ChatBusy.generating || LiveChats.anyRunning() || hasActive()
                WorkKeeper.sync(ctx, stillRunning, BgTasks.items.firstOrNull { it.status == "running" }?.let { it.title ?: it.request.take(60) })
            }
        }
        pollers[entry.jobId] = job
    }

    internal suspend fun deliverCompleted(ctx: Context, entry: Entry, done: org.json.JSONObject) {
        if (!delivered.add(entry.jobId)) {
            entries.remove(entry.jobId)
            persist(ctx)
            return
        }
        entries.remove(entry.jobId)
        persist(ctx)
        if (entry.placeholderMsgId != 0L) MsgExtrasStore.clearPendingMedia(entry.placeholderMsgId)
        val docUrls = docFiles(ctx, done.optJSONObject("documentData") ?: done.optJSONObject("result")?.optJSONObject("documentData"))
        val media = (extractGeneratedMedia(done, entry.genType) + docUrls).distinctMedia()
        val text = dedupeRepeatedParagraphs(done.optString("message")
            .ifBlank { done.optString("assistantReply") }
            .ifBlank { tr(R.string.s_9d6429f7) })
        val docId = "assistant_${entry.jobId}"
        // A reporting consumedBalance=0 (meter-v3 media) must not mask the real settled `cost`.
        val costCandidates = listOf(
            done.optDouble("consumedBalance").takeIf { !done.isNull("consumedBalance") && !it.isNaN() },
            done.optDouble("costInPoints").takeIf { !done.isNull("costInPoints") && !it.isNaN() },
            done.optDouble("cost").takeIf { !done.isNull("cost") && !it.isNaN() },
        )
        val cost = costCandidates.firstOrNull { it != null && it > 0.0 } ?: costCandidates.firstOrNull { it != null }
        val costInfo = CostParse.fromEvent(done)

        val aspectFloat = parseAspectRatio(entry.aspect)
        media.forEach { u -> if (isImage(u)) MsgExtrasStore.setMediaAspect(u, aspectFloat) }
        if (entry.placeholderMsgId != 0L) MsgExtrasStore.clearPendingMedia(entry.placeholderMsgId)

        // 1. Insert or update directly in the right chat's live in-memory message list (if loaded).
        val live = LiveChats.get(entry.chatId)
        if (live != null) {
            val msgs = live.msgs
            val existingIdx = msgs.indexOfFirst {
                (entry.placeholderMsgId != 0L && it.id == entry.placeholderMsgId) ||
                    it.remoteId == docId
            }
            val fallbackBlankIdx = if (existingIdx < 0) {
                msgs.indexOfLast { it.role == "assistant" && it.text.isBlank() && it.media.isEmpty() && it.kind != "error" }
            } else -1
            val targetIdx = if (existingIdx >= 0) existingIdx else fallbackBlankIdx
            val updated = if (targetIdx >= 0) {
                val prev = msgs[targetIdx]
                val mergedMedia = (media + prev.media).distinctMedia()
                prev.copy(
                    text = text,
                    kind = "reply",
                    media = mergedMedia,
                    remoteId = docId,
                    cost = cost ?: prev.cost,
                    costInfo = costInfo ?: prev.costInfo,
                    steps = emptyList(),
                ).also { msgs[targetIdx] = it }
            } else {
                // Guard against duplicate insertion if already loaded from Firestore
                val dup = msgs.any { m -> m.role == "assistant" && media.isNotEmpty() && m.media.any { u -> mediaKey(u) == mediaKey(media.first()) } }
                if (!dup) {
                    Msg("assistant", text, media = media, remoteId = docId, cost = cost, costInfo = costInfo).also { msgs.add(it) }
                } else null
            }
            if (updated != null && entry.chatId.isNotBlank() && !PendingChatDelete.isHidden(entry.chatId)) {
                ChatCache.putThreadWithUsage(
                    ctx,
                    entry.chatId,
                    entry.chatType,
                    msgs.firstOrNull { it.role == "user" }?.text?.take(48).orEmpty(),
                    msgs.toList(),
                )
            }
            if (live.activeJobId == entry.jobId) {
                live.activeJobId = null
                live.polling = false
                live.bgBusy = false
                live.syncFlags()
                if (!live.busy) live.activity = null
            }
        } else if (entry.chatId.isNotBlank() && !PendingChatDelete.isHidden(entry.chatId)) {
            // Chat is not currently mounted in LiveChats — update the cached thread on disk so reopening it is instant.
            val cached = ChatCache.threadWithUsage(ctx, entry.chatId).toMutableList()
            val dup = cached.any { m -> m.remoteId == docId || (media.isNotEmpty() && m.media.any { u -> mediaKey(u) == mediaKey(media.first()) }) }
            if (!dup) {
                cached.add(Msg("assistant", text, media = media, remoteId = docId, cost = cost))
                ChatCache.putThreadWithUsage(
                    ctx,
                    entry.chatId,
                    entry.chatType,
                    cached.firstOrNull { it.role == "user" }?.text?.take(48).orEmpty(),
                    cached,
                )
            }
        }

        // 2. Persist assistant message to Firestore by chatId with stable docId (idempotent with server write).
        runCatching {
            val extra = org.json.JSONObject().put("mediaUrls", org.json.JSONArray(media)).apply {
                media.firstOrNull()?.let { put("mediaUrl", it) }
                cost?.takeIf { !it.isNaN() }?.let { put("costInPoints", it) }
            }
            Backend.saveMessage(entry.chatId, "assistant", text, extra, docId = docId)
            Backend.touchChat(entry.chatId, null)
        }

        // 3. Automatically save generated images/videos into the image library (المكتبة).
        MediaLibrary.saveAll(ctx, media, prompt = entry.prompt, source = entry.genType)
        media.forEach { u ->
            Local.addFile(ctx, u, entry.genType)
        }
        PendingReplyBlink.arm()
        BgTasks.finish(entry.jobId, "done")
    }

    private fun deliverFailure(ctx: Context, entry: Entry, err: Throwable) {
        entries.remove(entry.jobId)
        persist(ctx)
        if (entry.placeholderMsgId != 0L) MsgExtrasStore.clearPendingMedia(entry.placeholderMsgId)
        val live = LiveChats.get(entry.chatId)
        if (live != null) {
            val msgs = live.msgs
            val idx = msgs.indexOfFirst { entry.placeholderMsgId != 0L && it.id == entry.placeholderMsgId }
            val ins = Insufficient.of(err)
            val errMsg = ins?.toMsg() ?: Msg(
                "assistant",
                formatNajeErrorJson(ctx, err.message?.takeIf { it.isNotBlank() } ?: humanError(err, tr(R.string.s_ab6d4a0b), tr(R.string.s_ab6d4a0b))),
                kind = "error",
            )
            if (idx >= 0) msgs[idx] = errMsg else msgs.add(errMsg)
            if (live.activeJobId == entry.jobId) {
                live.activeJobId = null
                live.polling = false
                live.bgBusy = false
                live.syncFlags()
                if (!live.busy) live.activity = null
            }
        }
        BgTasks.finish(entry.jobId, "failed")
    }
}
