package com.qelva.naje

import androidx.compose.ui.composed
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.graphics.graphicsLayer

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.animation.togetherWith
import org.json.JSONArray
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import org.json.JSONObject

val TIERS get() = listOf(tr(R.string.s_f3d8cfb6) to null, tr(R.string.s_feafe6f4) to "lite", tr(R.string.s_157d7087) to "core", tr(R.string.s_fd96a386) to "max", "Naje Ultra" to "ultra")

data class Attachment(
    val name: String,
    val mime: String,
    val bytes: ByteArray,
    val loading: Boolean = false,
    val id: Long = 0L,
    val uploadedUrl: String? = null,
    val fileId: String? = null,
    val sentBytes: Long = 0L,
    val totalBytes: Long = 0L,
    /** Plain-text excerpt captured once on a background thread after upload, so later turns never decode on Main. */
    val excerpt: String? = null,
    val error: String? = null,
) {
    val isText get() = mime.startsWith("text/") || mime.contains("json") || mime.contains("csv") || mime.contains("xml") || Regex("(?i)\\.(txt|md|csv|json|js|ts|tsx|py|kt|java|html|css|sql|yaml|yml)$").containsMatchIn(name)
    val isImage get() = mime.startsWith("image/")
    val isZip get() = mime.contains("zip") || name.endsWith(".zip", true)
    fun b64() = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    fun dataUrl() = "data:$mime;base64," + b64()
}

data class UriMeta(val name: String, val size: Long)

fun uriMeta(cr: android.content.ContentResolver, u: android.net.Uri, fallback: String): UriMeta {
    var name: String? = null
    var size = -1L
    cr.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (!c.moveToFirst()) return@use
        val ni = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        val si = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
        if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni)
        if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
    }
    return UriMeta(name?.takeIf { it.isNotBlank() } ?: fallback, size)
}

/** Reads a content Uri. Fails with message "big" once the stream passes [maxBytes].
 *  [known] is the provider's size when it has one, else -1. Progress is throttled by the caller. */
fun readCapped(cr: android.content.ContentResolver, u: android.net.Uri, maxBytes: Int, known: Long = -1L, onProgress: ((Long, Long) -> Unit)? = null): ByteArray {
    val input = cr.openInputStream(u) ?: error("read")
    input.use { stream ->
        val buf = java.io.ByteArrayOutputStream(if (known in 1L..maxBytes.toLong()) known.toInt() else 32 * 1024)
        val tmp = ByteArray(16 * 1024)
        var total = 0
        var mark = 0
        val step = if (known > 0) (known / 24).coerceIn(64L * 1024, 1024L * 1024).toInt() else 256 * 1024
        while (true) {
            val n = stream.read(tmp)
            if (n < 0) break
            total += n
            if (total > maxBytes) error("big")
            buf.write(tmp, 0, n)
            if (onProgress != null && total - mark >= step) { mark = total; onProgress(total.toLong(), known) }
        }
        onProgress?.invoke(total.toLong(), if (known > 0) known else total.toLong())
        return buf.toByteArray()
    }
}

@Composable fun ReadRing(p: Float, size: androidx.compose.ui.unit.Dp = 18.dp, color: androidx.compose.ui.graphics.Color = Ink) {
    if (p < 0f) CircularProgressIndicator(Modifier.size(size), color = color, strokeWidth = 2.dp)
    else Canvas(Modifier.size(size)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawArc(color.copy(alpha = .28f), 0f, 360f, false, style = stroke)
        drawArc(color, -90f, 360f * p.coerceIn(0f, 1f), false, style = stroke)
    }
}

fun jobIds(any: Any?, out: MutableList<Pair<String, Boolean>> = mutableListOf()): List<Pair<String, Boolean>> {
    when (any) {
        is JSONObject -> { any.optJSONObject("surfaceWork")?.optString("jobId")?.takeIf { it.isNotBlank() }?.let { out.add(it to true) }
            any.optString("jobId").takeIf { it.isNotBlank() && !any.has("op") }?.let { out.add(it to false) }
            if (any.has("op") && any.optString("jobId").isNotBlank()) out.add(any.optString("jobId") to true)
            any.keys().forEach { k -> if (k != "surfaceWork") jobIds(any.get(k), out) } }
        is org.json.JSONArray -> for (i in 0 until any.length()) jobIds(any.get(i), out)
    }
    return out.distinctBy { it.first }
}

/** Shared chat surface: the main chat and every conversational studio use it, with their own context. */
@Composable
fun ChatScreen(preview: Boolean, draft: String = "", sample: List<Msg> = emptyList(), studio: Studio? = null, chatIdIn: String? = null, sampleAttach: List<String> = emptyList()) {
    val ctx = LocalContext.current
    var remoteId by remember { mutableStateOf(chatIdIn?.takeIf { !it.startsWith("android-") }) }
    val localId = remember { chatIdIn ?: "android-" + System.currentTimeMillis().toString(36) }
    val agentSources = remember { mutableStateListOf<JSONObject>() }; var agentMemory by remember { mutableStateOf<JSONObject?>(null) }
    val agentMissions = remember { mutableStateListOf<JSONObject>() }
    var agentTab by remember {
        mutableStateOf(
            when {
                preview && PreviewFlags.sub == "results" -> "results"
                preview && PreviewFlags.sub == "sources-tab" -> "sources"
                else -> "chat"
            }
        )
    }
    var cancellingMission by remember { mutableStateOf(false) }
    var activeMissionTitle by remember { mutableStateOf("") }
    var activeMissionLiveStatus by remember { mutableStateOf("") }
    var showSources by remember { mutableStateOf(preview && PreviewFlags.sub == "sources") }; var showMemory by remember { mutableStateOf(preview && PreviewFlags.sub == "memory") }
    if (studio?.id == "agent") LaunchedEffect(remoteId) { if (!preview) {
        var linkedMid: String? = null
        remoteId?.let { id ->
            runCatching { Backend.fsGet("chats", id) }.getOrNull()?.let { chatDoc ->
                linkedMid = chatDoc.optString("missionId").takeIf { it.isNotBlank() }
                chatDoc.optJSONArray("sources")?.let { a ->
                    agentSources.clear()
                    (0 until a.length()).forEach { i -> a.optJSONObject(i)?.let { agentSources.add(it) } }
                }
            }
        }
        if (agentMemory == null) {
            agentMemory = runCatching { JSONObject(Backend.get("/api/agent/memory")).optJSONObject("memory") }.getOrNull()
                ?: runCatching { Backend.fsGet("naje_agent_memory", Backend.uid!!) }.getOrNull()
        }
        val uidNow = Backend.uid
        if (uidNow != null && (remoteId != null || linkedMid != null)) {
            runCatching { Backend.fsQuery("autonoma_missions", mapOf("ownerId" to uidNow), 40) }.getOrNull()?.let { all ->
                val scoped = all.filter { m ->
                    val mid = m.optString("_id").ifBlank { m.optString("id") }
                    (remoteId != null && m.optString("chatId") == remoteId) || (linkedMid != null && mid == linkedMid)
                }.sortedByDescending { it.optLong("updatedAt", it.optLong("createdAt")) }
                agentMissions.clear()
                agentMissions.addAll(scoped)
            }
        }
    } }
    val msgs = remember { mutableStateListOf<Msg>().apply { addAll(if (chatIdIn != null) Local.load(ctx, chatIdIn).also { SearchSourcesStore.restoreChat(ctx, chatIdIn, it) } else sample) } }
    var loading by remember { mutableStateOf(remoteId != null && msgs.isEmpty()) }
    var input by remember { mutableStateOf(draft) }
    LaunchedEffect(studio?.id, StudioPrefill.revision) {
        studio?.id?.let { id -> StudioPrefill.consume(id)?.let { input = it; ComposerFocus.request() } }
    }
    CollectImageEdits { t -> input = if (input.isBlank()) t else input.trimEnd() + "\n" + t }
    val isBuild = studio?.id == "build"
    val isAgent = studio?.id == "agent"
    val isDeveloper = studio?.id == "developer"
    val isUiDesign = studio?.id == "uidesign"
    val isBuildOrUi = isBuild || isUiDesign
    // Agent/Developer: unless the user picks a mode, Naje Lite decides it per message (/v1/decide build_mode) — no keyword rules.
    val autoMode = if (isAgent || isDeveloper) autoModeLabel() else null
    var mode by remember { mutableStateOf(autoMode ?: studio?.modes?.firstOrNull() ?: tr(R.string.s_b9dae952)) }
    var decidedMode by remember { mutableStateOf<String?>(null) }
    // 226 item D: Build work line (apk / aab / web). Null until the user picks it in the «اختر خط العمل» sheet on first send.
    var workLine by remember { mutableStateOf<String?>(null) }
    var lineSheetText by remember { mutableStateOf<String?>(null) }
    var stopReq by remember { mutableStateOf(false) }
    val najeComputer = rememberNajeComputerState(studio?.id to (chatIdIn ?: localId))
    var tier by remember { mutableStateOf(if (isBuild || isAgent || isDeveloper || isUiDesign) ("Naje Core" to "core") else TIERS[0]) }
    CheaperModel.HostStudio(chatIdIn ?: localId) { id -> tier = (TEXT_TIERS.firstOrNull { it.id == id }?.label ?: id) to id }
    var thinkingLevel by remember(studio?.id) {
        mutableStateOf(if (preview) "medium" else Prefs.thinkingLevel(ctx, studio?.id ?: "chat"))
    }
    fun pickThinkingLevel(next: String) {
        thinkingLevel = next
        if (!preview) Prefs.setThinkingLevel(ctx, studio?.id ?: "chat", next)
    }
    var showModelSheet by remember { mutableStateOf(preview && PreviewFlags.sub == "model-picker") }
    var sandboxRunning by remember { mutableStateOf(false) }
    var devSandboxPreviewUrl by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // Build missions keep writing while the composer stays with Naje Lite. Edits wait in `held` until that unit finishes.
    var detached by remember { mutableStateOf(false) }
    val held = remember { mutableStateListOf<String>() }
    var workerId by remember { mutableStateOf<String?>(null) }
    var turnJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var missionPollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val remoteChatMutex = remember { kotlinx.coroutines.sync.Mutex() }
    LaunchedEffect(busy, detached) { ChatBusy.generating = busy && !detached }
    val attachments = remember { mutableStateListOf<Attachment>() }
    val attachProg = remember { mutableStateMapOf<Long, Float>() }
    val attachBytes = remember { mutableStateMapOf<Long, Pair<Long, Long>>() }
    val attachUriMap = remember { HashMap<Long, Uri>() }
    val attachNames = remember { mutableStateListOf<String>().apply { addAll(sampleAttach) } }
    var workspaceId by remember { mutableStateOf<String?>(null) }
    val sourceSnips = remember { mutableStateListOf<Pair<String, String>>() }
    var strictLock by remember(remoteId ?: localId) {
        mutableStateOf(if (preview) PreviewFlags.sub == "strict-lock" else Prefs.sourceStrictLock(ctx, remoteId ?: localId))
    }
    var liveToolLabel by remember { mutableStateOf(if (preview && PreviewFlags.sub == "tool-live") (if (Lang.en) "Reading [Source 1] (1/2)" else "قراءة [مصدر 1] (1/2)") else "") }
    // Agent tool rows / diffs / approvals / plan / rewind — populated from the existing streams.
    val agentFeed = remember(localId) { if (preview && PreviewFlags.screen == "agent-tools") AgentActivityFeed.sample() else AgentActivityFeed() }
    fun toggleStrictLock(next: Boolean = !strictLock) {
        strictLock = next
        if (!preview) {
            Prefs.setSourceStrictLock(ctx, next, localId)
            remoteId?.let { Prefs.setSourceStrictLock(ctx, next, it) }
        }
    }
    LaunchedEffect(remoteId) {
        if (!preview && studio?.id == "source") {
            remoteId?.let { rid ->
                if (Prefs.hasSourceStrictLock(ctx, rid)) strictLock = Prefs.sourceStrictLock(ctx, rid)
                else Prefs.setSourceStrictLock(ctx, strictLock, rid)
            }
        }
    }
    LaunchedEffect(remoteId) {
        if (preview || (studio?.id != "source" && studio?.id != "developer") || workspaceId != null) return@LaunchedEffect
        val rid = remoteId ?: return@LaunchedEffect
        val ws = runCatching { Backend.fsGet("chats", rid).optString("workspaceId") }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        workspaceId = ws
        if (studio.id == "source") {
            runCatching { Backend.sourceItems(ws) }.getOrNull()?.forEach { o ->
                val ex = o.optString("excerpt"); if (ex.isNotBlank()) sourceSnips.add(o.optString("title").ifBlank { "source" } to ex)
            }
        }
    }
    var attachErr by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope(); val list = rememberLazyListState(); val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(preview, studio?.id) {
        if (preview && studio?.id == "developer" && PreviewFlags.sub == "sandbox" && msgs.none { MsgExtrasStore.sandboxResult(it.id) != null }) {
            val sampleSb = Msg("assistant", if (Lang.en) "Project built and started cleanly in the sandbox." else "المشروع انبنى واشتغل بالصندوق الرملي بدون أخطاء.")
            MsgExtrasStore.setSandboxResult(sampleSb.id, previewSandboxSample())
            msgs.add(sampleSb)
        }
    }
    LaunchedEffect(msgs.size, msgs.lastOrNull()?.text?.length, busy) {
        if (msgs.isNotEmpty()) {
            val target = maxOf(0, list.layoutInfo.totalItemsCount - 1)
            list.animateScrollToItem(target)
            if (list.canScrollForward) list.scrollBy(100_000f)
        }
    }
    fun persist() {
        val activeId = remoteId ?: localId
        if (!preview && msgs.isNotEmpty() && !PendingChatDelete.isHidden(activeId)) {
            Local.saveChat(ctx, activeId, (studio?.name?.let { "$it · " } ?: "") + msgs.first().text.take(48), msgs)
            SearchSourcesStore.persistChat(ctx, activeId, msgs)
        }
    }
    LaunchedEffect(remoteId) { val rid = remoteId; if (!preview && rid != null) {
        fun toMsg(m: JSONObject): Msg {
            val doc = m.optJSONObject("documentData")
            val docMedia = sourceDocFiles(ctx, doc)
            val u = m.optJSONObject("usage")
            val det = usageDetail(u)
            val uCost = u?.optJSONObject("cost")
            val c = u?.optDouble("charged")?.takeIf { u.has("charged") && !it.isNaN() }
                ?: uCost?.optDouble("points")?.takeIf { uCost.has("points") && !it.isNaN() }
            val inTok = u?.optInt("inputTokens")?.takeIf { u.has("inputTokens") } ?: det.prompt.takeIf { it > 0 }
            val outTok = u?.optInt("outputTokens")?.takeIf { u.has("outputTokens") } ?: det.visibleOutput.takeIf { it > 0 }
            val msg = Msg(
                if (m.optString("role") == "user") "user" else "assistant",
                m.optString("content"),
                media = (findMedia(m) + docMedia).distinct(),
                remoteId = m.optString("_id").ifBlank { null },
                cost = c,
                tokIn = inTok,
                tokOut = outTok,
                costInfo = CostParse.fromMessage(m),
            )
            if (u != null) MsgExtrasStore.setUsageCost(msg.id, u)
            if (doc != null) MsgExtrasStore.setDocumentData(msg.id, doc)
            m.optJSONObject("computerUse")?.let { cu ->
                val parsed = ComputerUseData.fromJson(cu)
                MsgExtrasStore.setComputerUse(msg.id, parsed, cu)
            }
            extractComputerSessionId(m)?.let { MsgExtrasStore.setComputerSessionId(msg.id, it) }
            val restoredSites = SearchSourcesStore.restoreFromMessageJson(ctx, rid, msg.id, msg.remoteId, msg.text, m)
            return if (restoredSites > 0) msg.copy(searches = restoredSites) else msg
        }
        runCatching { Backend.remoteMessages(rid) }.onSuccess { r ->
            if (msgs.isEmpty()) {
                msgs.addAll(r.map { m -> toMsg(m) }); restoreReactions(r, msgs)
            } else {
                // A locally cached thread must still pick up replies that landed on the server
                // (web, or a background mission that finished while the app was closed).
                val knownIds = msgs.mapNotNull { it.remoteId }.toSet()
                val knownTexts = msgs.map { it.text.trim() }.filter { it.isNotEmpty() }.toSet()
                var added = 0
                r.forEach { m ->
                    val role = m.optString("role")
                    val content = m.optString("content")
                    val mid = m.optString("_id").ifBlank { null }
                    if (!isRemoteMessageKnown(knownIds, knownTexts, mid, role, content) &&
                        (content.isNotBlank() || findMedia(m).isNotEmpty())) {
                        msgs.add(toMsg(m)); added++
                    }
                }
                if (added > 0) { restoreReactions(r, msgs); persist() }
            }
        }.onFailure { it.rethrowIfJobCancelled(); if (msgs.isEmpty()) attachErr = tr(R.string.s_0a51d9d6, userFacingError(it)) }
        loading = false } }
    val chatType = studio?.id ?: "chat"
    SideEffect {
        val activeId = remoteId ?: localId
        if (!PendingChatDelete.isHidden(activeId)) {
            CurrentChat.id = activeId
            CurrentChat.title = msgs.firstOrNull { it.role == "user" }?.text?.take(40)?.replace('\n', ' ').orEmpty()
            CurrentChat.transcript = chatShareTranscript(msgs)
        }
    }
    LaunchedEffect(PendingChatDelete.tick) {
        val activeId = remoteId ?: localId
        if (PendingChatDelete.isHidden(activeId)) {
            msgs.clear()
            remoteId = null
        }
    }
    suspend fun ensureRemoteChat(type: String, title: String): String? {
        remoteId?.let { return it }
        remoteChatMutex.lock()
        try {
            remoteId?.let { return it }
            val id = runCatchingCancellable {
                Backend.newChat(type, title.take(40).ifBlank { type })
            }.getOrNull() ?: return null
            remoteId = id
            return id
        } finally {
            remoteChatMutex.unlock()
        }
    }
    suspend fun remote(role: String, text: String, extra: JSONObject? = null): String? { if (preview || (text.isBlank() && extra == null)) return null
        return runCatchingCancellable {
            val id = ensureRemoteChat(chatType, (studio?.name?.let { "$it: " } ?: "") + text.ifBlank { studio?.name ?: "chat" }.take(40)) ?: return@runCatchingCancellable null
            Backend.saveMessage(id, role, text, extra).also { Backend.touchChat(id, null) }
        }.getOrNull() }

    fun attachOneUri(u: Uri, retryId: Long? = null) {
        val max = 25 * 1024 * 1024
        val cr = ctx.contentResolver
        val id = retryId ?: System.nanoTime()
        attachUriMap[id] = u
        val existingIdx = attachments.indexOfFirst { it.id == id }
        val placeholder = Attachment("file", "application/octet-stream", ByteArray(0), loading = true, id = id, totalBytes = -1)
        if (existingIdx >= 0) attachments[existingIdx] = placeholder else attachments.add(placeholder)
        attachProg[id] = 0f
        Haptic.tick(view)
        scope.launch {
            // ContentResolver queries can block on slow providers: resolve type/name/size off Main.
            val mime = runCatching { cr.getType(u) }.getOrNull() ?: "application/octet-stream"
            val meta = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { uriMeta(cr, u, "file") } }.getOrNull()
                ?: UriMeta("file", -1)
            if (meta.size > max) {
                attachErr = tr(R.string.s_ec896fa6)
                attachProg.remove(id); attachBytes.remove(id); attachUriMap.remove(id)
                attachments.removeAll { it.id == id }
                return@launch
            }
            val name = meta.name
            val iFirst = attachments.indexOfFirst { it.id == id }
            if (iFirst < 0) { attachProg.remove(id); attachBytes.remove(id); attachUriMap.remove(id); return@launch }
            attachments[iFirst] = Attachment(name, mime, ByteArray(0), loading = true, id = id, totalBytes = meta.size.coerceAtLeast(0L))
            if (meta.size > 0) attachBytes[id] = 0L to meta.size
            val parent = this
            val gate = java.util.concurrent.atomic.AtomicLong(0)
            val got = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    readCapped(cr, u, max, meta.size) { read, total ->
                        val now = android.os.SystemClock.uptimeMillis()
                        val prev = gate.get()
                        if ((now - prev >= 80 || (read >= total && total > 0)) && gate.compareAndSet(prev, now)) {
                            val f = if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) * 0.12f else 0.05f
                            parent.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                if (attachments.indexOfFirst { it.id == id && it.loading } >= 0) {
                                    attachProg[id] = f
                                    if (total > 0) attachBytes[id] = (read / 10L) to total
                                }
                            }
                        }
                    }
                }
            }
            val i0 = attachments.indexOfFirst { it.id == id }
            if (i0 < 0) { attachProg.remove(id); attachBytes.remove(id); return@launch }
            val bytes = got.getOrNull()
            if (bytes == null) {
                attachProg.remove(id); attachBytes.remove(id); attachUriMap.remove(id)
                attachments.removeAt(i0)
                attachErr = if (got.exceptionOrNull()?.message == "big") tr(R.string.s_ec896fa6) else tr(R.string.s_e7b2485a)
                return@launch
            }
            val a = Attachment(name, mime, bytes, loading = true, id = id, totalBytes = bytes.size.toLong())
            attachments[i0] = a
            if (studio?.id == "developer" && a.isZip) {
                attachErr = null
                attachProg[id] = 0.25f
                attachBytes[id] = (bytes.size / 4L) to bytes.size.toLong()
                val packed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { a.b64() }
                runCatching { Backend.devUnpack(packed, a.name) }.onSuccess {
                    attachProg.remove(id); attachBytes.remove(id); attachUriMap.remove(id)
                    val j = attachments.indexOfFirst { it.id == id }
                    if (j < 0) return@onSuccess
                    val newWs = it.optString("workspaceId")
                    workspaceId = newWs
                    if (newWs.isNotBlank()) {
                        scope.launch {
                            val cid = ensureRemoteChat("developer", a.name.take(40))
                            if (cid != null) runCatchingCancellable { Backend.fsPatch("chats", cid, JSONObject().put("workspaceId", newWs)) }
                        }
                    }
                    attachments.removeAt(j)
                    msgs.add(Msg("assistant", tr(R.string.m_unpacked, a.name, it.optInt("fileCount"))))
                    Haptic.confirm(view)
                }.onFailure {
                    it.rethrowIfJobCancelled()
                    attachProg.remove(id); attachBytes.remove(id)
                    attachErr = tr(R.string.s_30006d37, userFacingError(it))
                    val j = attachments.indexOfFirst { it.id == id }
                    if (j >= 0) attachments[j] = attachments[j].copy(loading = false, error = userFacingError(it))
                }
                return@launch
            }
            if (studio?.id == "source") {
                attachErr = null
                attachProg[id] = 0.25f
                attachBytes[id] = (bytes.size / 4L) to bytes.size.toLong()
                val textBody = if (a.isText) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { a.bytes.decodeToString().take(200_000) } else null
                val packed = if (a.isText) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { a.b64() }
                runCatching {
                    if (a.isText) Backend.sourceAdd(workspaceId, "text", a.name, textBody, null, null, null)
                    else Backend.sourceAdd(workspaceId, if (a.isImage) "image" else "file", a.name, null, packed, a.name, a.mime)
                }.onSuccess {
                    attachProg.remove(id); attachBytes.remove(id); attachUriMap.remove(id)
                    val j = attachments.indexOfFirst { it.id == id }
                    if (j < 0) return@onSuccess
                    workspaceId = it.optString("workspaceId").ifBlank { workspaceId }
                    val ex = it.optJSONObject("item")?.optString("excerpt").orEmpty()
                    if (textBody != null) sourceSnips.add(name to textBody.take(12_000))
                    else if (ex.isNotBlank()) sourceSnips.add(name to ex)
                    workspaceId?.let { ws -> scope.launch { val cid = ensureRemoteChat("source", name.take(40)); if (cid != null) runCatchingCancellable { Backend.fsPatch("chats", cid, JSONObject().put("workspaceId", ws)) } } }
                    attachments.removeAt(j)
                    attachNames.add(name)
                    Haptic.confirm(view)
                }.onFailure {
                    it.rethrowIfJobCancelled()
                    attachProg.remove(id); attachBytes.remove(id)
                    attachErr = tr(R.string.s_600af7bb, userFacingError(it))
                    val j = attachments.indexOfFirst { it.id == id }
                    if (j >= 0) attachments[j] = attachments[j].copy(loading = false, error = userFacingError(it))
                }
                return@launch
            }
            // Real server upload with live bytes sent / total progress before enabling Send.
            attachErr = null
            val upRes = runCatchingCancellable {
                Backend.uploadFileWithProgress(name, mime, bytes, purpose = studio?.id ?: "chat") { sent, total ->
                    val frac = if (total > 0L) (0.12f + 0.88f * (sent.toFloat() / total.toFloat())).coerceIn(0.12f, 0.99f) else -1f
                    parent.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                        if (attachments.indexOfFirst { it.id == id && it.loading } >= 0) {
                            attachProg[id] = frac
                            attachBytes[id] = sent to total
                        }
                    }
                }
            }
            attachProg.remove(id); attachBytes.remove(id)
            val j = attachments.indexOfFirst { it.id == id }
            if (j < 0) return@launch
            val uploaded = upRes.getOrNull()
            if (uploaded == null) {
                upRes.exceptionOrNull()?.rethrowIfJobCancelled()
                val errTxt = userFacingError(upRes.exceptionOrNull() ?: Exception("upload_failed"))
                attachErr = errTxt
                attachments[j] = attachments[j].copy(loading = false, error = errTxt)
                return@launch
            }
            val note = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { fileExcerpt(a.name, a.mime, bytes) }
            // The server already holds the file: drop raw bytes for opaque binaries (video/pdf/zip keep up to 25MB each).
            // Text and images stay in memory: excerpts, source snippets and dev image payloads are built from them.
            val keepBytes = a.isText || a.isImage
            attachments[j] = a.copy(
                loading = false,
                bytes = if (keepBytes) bytes else ByteArray(0),
                uploadedUrl = uploaded.url.takeIf { it.isNotBlank() },
                fileId = uploaded.fileId,
                sentBytes = bytes.size.toLong(),
                totalBytes = bytes.size.toLong(),
                excerpt = note,
                error = null,
            )
            if (name !in attachNames) attachNames.add(name)
            Haptic.confirm(view)
        }
    }
    fun attachUris(uris: List<Uri>) { uris.forEach { attachOneUri(it) } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> attachUris(uris) }

    fun rollbackSnapshot(snapId: String) {
        val ws = workspaceId ?: return
        if (preview || snapId.isBlank()) return
        scope.launch {
            runCatchingCancellable {
                Backend.call("/api/developer/rollback", JSONObject().put("workspaceId", ws).put("snapshotId", snapId))
            }.onSuccess {
                msgs.add(Msg("assistant", it.optString("message").ifBlank { tr(R.string.dv_rolled) }, kind = "note"))
                persist()
            }.onFailure { e ->
                e.rethrowIfJobCancelled()
                android.widget.Toast.makeText(ctx, userFacingError(e), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun runSandbox() {
        if (sandboxRunning) return
        if (preview) {
            val sampleSb = Msg("assistant", if (Lang.en) "Project built and started cleanly in the sandbox." else "المشروع انبنى واشتغل بالصندوق الرملي بدون أخطاء.")
            MsgExtrasStore.setSandboxResult(sampleSb.id, previewSandboxSample())
            msgs.add(sampleSb)
            return
        }
        if (studioLocked("developer")) { PayGate.show = true; return }
        val ws = workspaceId
        if (ws.isNullOrBlank()) {
            msgs.add(
                Msg(
                    "assistant",
                    if (Lang.en) "Upload your project ZIP file first so we can run it in the sandbox."
                    else "ارفع ملف المشروع (ZIP) أول عشان نقدر نشغّله بالصندوق الرملي.",
                    kind = "note",
                ),
            )
            return
        }
        sandboxRunning = true
        val startLine = if (Lang.en) "Running project in sandbox…" else "عم نشغّل المشروع بالصندوق الرملي…"
        liveToolLabel = startLine
        val sbId = "dev-sandbox-${System.currentTimeMillis()}"
        workerId = sbId
        WorkLive.begin(sbId)
        BgTasks.start(sbId, "dev", if (Lang.en) "Sandbox run" else "تشغيل الصندوق الرملي")
        WorkLive.lineOn(sbId, startLine)
        scope.launch {
            var endSt = "done"
            try {
                val initRes = Backend.devRunSandbox(ws)
                val initStatus = initRes.optString("status").lowercase()
                val jobPair = jobIds(initRes).firstOrNull()
                val finalRes = if (jobPair != null && initStatus !in listOf("completed", "succeeded", "ready", "failed", "error")) {
                    val (jid, isSurf) = jobPair
                    Backend.pollJob(jid, isSurf) { tick ->
                        val tickLine = if (Lang.en) "Sandbox: $tick" else "الصندوق الرملي: $tick"
                        liveToolLabel = tickLine
                        WorkLive.lineOn(sbId, tickLine)
                        BgTasks.update(sbId, listOf(tickLine))
                    }
                } else {
                    initRes
                }
                val ins = Insufficient.parse(
                    finalRes.optJSONObject("insufficientBalance")
                        ?: finalRes.takeIf { it.has("insufficientBalance") || it.optString("code") == Insufficient.CODE },
                )
                if (ins != null) {
                    runCatching { Haptic.reject(view) }
                    PayGate.reason = ins
                    msgs.add(ins.toMsg())
                    endSt = "failed"
                    return@launch
                }
                val usageObj = finalRes.optJSONObject("usage") ?: finalRes.optJSONObject("billing")
                val uCost = usageObj?.optJSONObject("cost")
                val bal = listOf(
                    finalRes.optDouble("newBalance").takeIf { finalRes.has("newBalance") && !it.isNaN() },
                    finalRes.optDouble("balance").takeIf { finalRes.has("balance") && !it.isNaN() },
                    finalRes.optDouble("balanceAfter").takeIf { finalRes.has("balanceAfter") && !it.isNaN() },
                    finalRes.optDouble("remainingBalance").takeIf { finalRes.has("remainingBalance") && !it.isNaN() },
                    uCost?.optDouble("balance")?.takeIf { uCost.has("balance") && !it.isNaN() },
                ).firstOrNull { it != null }
                bal?.let { LiveBalance.set(it) }
                val parsed = parseDevSandboxResult(finalRes)
                if (parsed.previewUrl.startsWith("http")) {
                    devSandboxPreviewUrl = parsed.previewUrl
                    BuildView.url = parsed.previewUrl
                }
                val summaryText = parsed.summary.ifBlank {
                    if (parsed.ok) {
                        if (Lang.en) "Project ran cleanly in the sandbox." else "المشروع اشتغل بالصندوق الرملي بنجاح."
                    } else {
                        if (Lang.en) "Sandbox run hit an error — check the logs below." else "صار خطأ وقت تشغيل المشروع بالصندوق الرملي — شوف السجل تحت."
                    }
                }
                val det = usageDetail(usageObj)
                val c = finalRes.optDouble("consumedBalance").takeIf { finalRes.has("consumedBalance") && !it.isNaN() }
                    ?: finalRes.optDouble("pointsDeducted").takeIf { finalRes.has("pointsDeducted") && !it.isNaN() }
                    ?: usageObj?.optDouble("charged")?.takeIf { usageObj.has("charged") && !it.isNaN() }
                    ?: uCost?.optDouble("points")?.takeIf { uCost.has("points") && !it.isNaN() }
                val m = Msg(
                    "assistant",
                    summaryText,
                    cost = c,
                    tokIn = usageObj?.optInt("inputTokens")?.takeIf { usageObj.has("inputTokens") } ?: det.prompt.takeIf { it > 0 },
                    tokOut = usageObj?.optInt("outputTokens")?.takeIf { usageObj.has("outputTokens") } ?: det.visibleOutput.takeIf { it > 0 },
                    costInfo = CostParse.fromEvent(finalRes),
                )
                MsgExtrasStore.setSandboxResult(m.id, parsed.toJson())
                if (usageObj != null) MsgExtrasStore.setUsageCost(m.id, usageObj)
                msgs.add(m)
                tagRemoteId(msgs, m.id, remote("assistant", summaryText))
                persist()
                endSt = if (parsed.ok) "done" else "failed"
                if (parsed.ok) Haptic.confirm(view)
            } catch (e: Throwable) {
                e.rethrowIfJobCancelled()
                endSt = "failed"
                val billed = chatBillingAction(e)
                applyChatBillingSideEffects(billed)
                when {
                    billed.insufficient != null -> {
                        runCatching { Haptic.reject(view) }
                        msgs.add(billed.insufficient.toMsg())
                    }
                    billed.locked -> { }
                    else -> {
                        msgs.add(Msg("assistant", devSandboxErrorMessage(e), kind = "error"))
                    }
                }
            } finally {
                sandboxRunning = false
                liveToolLabel = ""
                BgTasks.finish(sbId, endSt)
            }
        }
    }

    val steer = remember { mutableStateListOf<String>() }; var liveMission by remember { mutableStateOf<String?>(null) }; var quote by remember { mutableStateOf<Msg?>(null) }; var pendingEdit by remember { mutableStateOf<Msg?>(null) }; var composerBeforeEdit by remember { mutableStateOf<String?>(null) }; var autoRun by remember { mutableStateOf<Long?>(null) }; var hl by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(QuoteBus.pending) { QuoteBus.pending?.let { quote = Msg("assistant", it); QuoteBus.take(); ComposerFocus.request() } }
    LaunchedEffect(hl) { if (hl != null) { kotlinx.coroutines.delay(1400); hl = null } }
    fun clearPendingUsers() {
        for (idx in msgs.indices) {
            val m = msgs[idx]
            if (m.role == "user" && m.kind == "pending") {
                msgs[idx] = m.copy(kind = "user")
            }
        }
    }
    fun pullHeld(): String {
        val pendingHeld = drainHeldText(held)
        held.clear(); clearPendingUsers()
        return pendingHeld
    }
    // Synchronous local stop of any running turn/mission, plus a best-effort server cancel.
    // Unlike cancelActiveMission it posts no chat note and preserves `held` (queued steering follows the next turn).
    fun stopTurnNow() {
        stopReq = true
        turnJob?.cancel()
        missionPollJob?.cancel()
        liveMission?.let { mid ->
            if (!preview) scope.launch { runCatchingCancellable { Backend.call(agentMissionCancelPath(mid), JSONObject()) } }
            BgTasks.finish(mid, "cancelled")
        }
        liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""; cancellingMission = false
        detached = false; busy = false; stopReq = false
    }
    fun send(text: String, again: Boolean = false) {
        val raw = text.trim(); if (raw.isEmpty()) return
        if (isBuild && !preview && !again && !busy && workLine == null) { lineSheetText = raw; return }
        SessionGreeting.shown = true
        // Deleting history is destructive: only do it after every gate below has passed.
        fun applyPendingEdit() {
            pendingEdit?.let { target ->
                val dropped = removeFromAndAfter(msgs, target)
                pendingEdit = null
                composerBeforeEdit = null
                if (dropped.isNotEmpty()) scope.launch { deleteRemoteMessages(dropped); persist() }
            }
        }
        if (!preview && studioLocked(studio?.id ?: chatType)) { PayGate.show = true; return }
        val qMsg = if (busy) null else quote
        val t = buildQuotedPrompt(qMsg?.text?.take(600), raw)
        if (busy) {
            // Queued while work is running: show as pending under the user bubble; never insert auto/system ack replies.
            applyPendingEdit()
            msgs.add(Msg("user", t, kind = "pending")); input = ""
            if (preview) return
            scope.launch {
                val action = runCatchingCancellable { Backend.v1("/decide", JSONObject().put("task", "interrupt").put("text", t)).optString("action") }.getOrNull() ?: "steer"
                val running = workerId?.let { id -> BgTasks.items.firstOrNull { it.id == id && it.status == "running" } }
                when (action) {
                    "stop" -> {
                        stopReq = true
                        held.clear(); clearPendingUsers(); detached = false
                        liveMission?.let { mid ->
                            runCatchingCancellable { Backend.call(agentMissionCancelPath(mid), JSONObject()) }
                                .onFailure { e ->
                                    e.rethrowIfJobCancelled()
                                    android.widget.Toast.makeText(ctx, userFacingError(e), android.widget.Toast.LENGTH_SHORT).show()
                                }
                        }
                        running?.id?.let { BgTasks.finish(it, "cancelled") }
                        turnJob?.cancel()
                        missionPollJob?.cancel()
                        liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""; cancellingMission = false
                        busy = false
                        stopReq = false
                    }
                    else -> {
                        // Applied to the live tools via `steer` only: runPlan drains each steered
                        // item out of `held` as it consumes it, so it is never re-sent (and re-billed)
                        // as a fresh turn when the mission finishes. `held` still gets it because a
                        // server-driven mission (poll loop) has no local steer consumer and resends via held.
                        held.add(t)
                        steer.add(t)
                        liveMission?.let { mid ->
                            runCatchingCancellable {
                                val doc = Backend.fsGet("autonoma_missions", mid)
                                Backend.fsPatch("autonoma_missions", mid, persistSteerPatch(doc?.optJSONArray("steer"), t))
                            }.onFailure { e ->
                                e.rethrowIfJobCancelled()
                                android.widget.Toast.makeText(
                                    ctx,
                                    if (Lang.en) "Couldn't apply that to the running task." else "ما قدرنا نطبّق توجيهك عالشغل الجاري.",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }
                }
            }
            return }
        if (attachments.any { it.loading || it.error != null }) return
        applyPendingEdit()
        if (qMsg != null) quote = null
        val pending = attachments.toList(); attachments.clear(); val names = attachNames.toList(); if (studio?.id != "source") attachNames.clear()
        val fileBody = pending.mapNotNull { attachmentMemoryNote(it) }.joinToString("\n\n").take(16000)
        val sentUser: Msg? = if (!again) Msg("user", raw.substringBefore("\n\n[files]\n") + if (names.isNotEmpty() && studio?.id != "source") tr(R.string.s_9f4a9fe9) + names.joinToString(tr(R.string.s_8a78cc5f)) else "", quote = qMsg?.text?.take(140), quoteId = qMsg?.id, fileBody = fileBody).also { msgs.add(it) } else null
        input = ""; busy = true; liveToolLabel = ""
        turnJob = scope.launch {
            if (preview) { busy = false; return@launch }
            val liveId = workerId?.takeIf { id -> BgTasks.items.any { it.id == id && it.status == "running" } } ?: "chat-turn-${System.currentTimeMillis()}"
            val section = studio?.id ?: "chat"
            var track = false
            var endStatus = "done"
            var handedOffToMission = false
            var ended = false
            fun endTurn(ok: Boolean) {
                if (ended || handedOffToMission) return
                ended = true
                liveToolLabel = ""
                busy = false
                detached = false
                persist()
                val pendingHeld = pullHeld()
                // Never lose words typed while a turn ran: answered as a fresh turn on success;
                // on failure the text goes back to the composer (no surprise re-billing after a
                // failed or paywalled turn).
                if (ok && pendingHeld.isNotBlank()) send(pendingHeld, again = true)
                else if (pendingHeld.isNotBlank() && input.isBlank()) input = pendingHeld
            }
            try {
            track = true; workerId = liveId; WorkLive.begin(liveId); BgTasks.start(liveId, section, t.take(140))
            // Reaction-only turn (t448u): Naje Lite judges (structured output) that this message needs no written reply → one emoji, no text.
            if (shouldUseConverseTurn(studio?.id, pending.isEmpty(), msgs.size, t.length, again)) {
                val hist = msgs.dropLast(1).filter { it.text.isNotBlank() && it.kind != "progress" }.map { (if (it.role == "user") "user" else "assistant") to it.text }
                Converse.turn("chat", hist, listOf(t))?.takeIf { it.silent }?.let { turn ->
                    // Silent = no written reply. Attach the server-chosen reaction when present, then end quietly.
                    val um = sentUser ?: msgs.last()
                    val e = turn.reaction
                    if (e != null) {
                        val rid = remote("user", t, JSONObject().put("reaction", e).put("reactedBy", "naje"))
                        val i = msgs.indexOfFirst { it.id == um.id }; val m2 = um.copy(remoteId = rid); if (i >= 0) msgs[i] = m2; Reactions.map[m2.id] = e
                    } else {
                        tagRemoteId(msgs, um.id, remote("user", t))
                    }
                    endTurn(false); return@launch }
            }
            val userRid = remote("user", t)
            if (sentUser != null) tagRemoteId(msgs, sentUser.id, userRid)
            else if (userRid != null) {
                val i = msgs.indexOfLast { it.role == "user" && it.remoteId == null && it.text == t }
                if (i >= 0) msgs[i] = msgs[i].copy(remoteId = userRid)
            }
            val effMode = if (autoMode != null && mode == autoMode) {
                val hist = org.json.JSONArray().apply { msgs.dropLast(1).takeLast(2).forEach { put(JSONObject().put("role", it.role).put("text", it.text.take(150))) } }
                val m = runCatching { Backend.v1("/decide", JSONObject().put("task", "build_mode").put("text", t).put("studio", studio!!.id).put("history", hist).put("has_workspace", workspaceId != null)).optString("mode") }.getOrNull()
                val label = when (m) { "plan_first" -> tr(R.string.s_8fc75cd7); "execute", "brief" -> tr(R.string.s_7651effd); "audit" -> tr(R.string.s_f73ee1fe); else -> tr(R.string.s_b9dae952) }
                decidedMode = label; label
            } else mode
            val histTake = if (studio?.id == "source") 4 else 10
            val histCap = if (studio?.id == "source") 600 else 8000
            val history = org.json.JSONArray().apply { msgs.dropLast(1).filter { it.role == "user" || it.kind == "reply" || it.kind == "result" }.takeLast(histTake).forEach { put(JSONObject().put("role", if (it.role == "user") "user" else "assistant").put("content", it.memoryText().take(histCap))) } }
            val ws = workspaceId
            if (isBuild || isUiDesign) {
                // Dedicated website endpoints:
                // - Naje Build ("build"): POST /api/generate {type:"ui", mode:"build"|"plan"} -> server routes to Next.js runChatBuild (/v1/build/projects)
                // - UI Design ("uidesign"): POST /api/generate {type:"ui", stack:"html", mode:"build"|"plan"} -> pure interactive HTML UI Designer
                val live = Msg("assistant", ""); msgs.add(live); var cur = live; val acc = StringBuilder(); val thought = StringBuilder(); val media = mutableListOf<String>()
                var curCost: Double? = null; var curTokIn: Int? = null; var curTokOut: Int? = null; var curCostInfo: ReplyCost? = null; var thinkAt = 0L; var thinkDone = false; var curThinkMs: Long? = null
                var stopIns: Insufficient? = null; var streamUsage: JSONObject? = null
                val pubKeyNow = remoteId ?: localId
                fun upd() {
                    val i = msgs.indexOfFirst { it.id == cur.id }
                    cur = cur.copy(
                        text = acc.toString(),
                        thought = thought.toString(),
                        thinkMs = curThinkMs ?: cur.thinkMs,
                        media = media.distinct(),
                        cost = curCost ?: cur.cost,
                        tokIn = curTokIn ?: cur.tokIn,
                        tokOut = curTokOut ?: cur.tokOut,
                        costInfo = curCostInfo ?: cur.costInfo,
                    )
                    if (i >= 0) msgs[i] = cur
                }
                val isPlanMode = mode == "تخطيط" || mode.equals("Plan", ignoreCase = true) || mode == tr(R.string.s_8fc75cd7)
                val activePid = if (isBuild) BuildPub.projectId(ctx) else null
                val baseVersion = if (isBuild) BuildPub.currentVersion() else 0
                val prevHtmlRaw = BuildPub.html?.takeIf { it.isNotBlank() }
                    ?: msgs.dropLast(1).lastOrNull { it.role == "assistant" }?.let { parseUi(it.text).second }.orEmpty()
                val effectivePrevHtml = prevHtmlRaw.ifBlank { if (isBuild && activePid != null) BuildPub.syntheticProjectShell(ctx).orEmpty() else "" }
                val isEditReq = !isPlanMode && (activePid != null || prevHtmlRaw.isNotBlank())
                if (isBuild && !isPlanMode) BuildPub.markBuildStarted()

                val writtenFiles = LinkedHashSet<String>()
                var serverBuildProject: JSONObject? = null
                var serverErrMsg: String? = null
                var serverErrEvent = false
                var planSummaryText: String? = null

                fun collectPaths(arr: JSONArray?) {
                    if (arr == null) return
                    for (idx in 0 until arr.length()) {
                        val rawItem = arr.opt(idx)
                        val path = when (rawItem) {
                            is JSONObject -> rawItem.cleanStr("path") ?: rawItem.cleanStr("file")
                            is String -> rawItem.trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                            else -> null
                        }
                        if (!path.isNullOrBlank()) writtenFiles.add(path)
                    }
                }

                // Base64-encoding multi-MB attachments must not run on Main; prefer the uploaded
                // reference and only inline data when the upload never produced one.
                val filesArr = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    JSONArray().apply {
                        pending.forEach { a ->
                            val data = if (a.uploadedUrl.isNullOrBlank() && a.fileId.isNullOrBlank()) a.dataUrl() else null
                            put(buildFilePayload(a.name, a.mime, a.uploadedUrl, a.fileId, data))
                        }
                    }
                }
                val genBody = JSONObject()
                    .put("chatId", pubKeyNow)
                    .put("prompt", t)
                    .put("type", "ui")
                    .put("mode", if (isPlanMode) "plan" else "build")
                    // OWNER-EDITS-1206 #52: project target chosen in the Build box (web or app).
                    .put("target", if (isBuild && (workLine == "app" || workLine == "apk" || workLine == "aab")) "app" else "web")
                    .put("workLine", if (isBuild) (if (workLine == "app" || workLine == "apk" || workLine == "aab") "app" else (workLine ?: "web")) else "web")
                    .put("model", tier.second ?: "core")
                    .put("history", history)
                    .put("files", filesArr)
                    .put("enableSearchGrounding", false)
                    .put("autoSearch", false)
                    .put("config", JSONObject().put("aspectRatio", "16:9").put("quality", "standard"))
                    .apply {
                        if (isUiDesign) put("stack", "html")
                        if (activePid != null) {
                            put("projectId", activePid)
                            put("project_id", activePid)
                            put("buildProjectId", activePid)
                        }
                        if (baseVersion > 0) {
                            put("currentVersion", baseVersion)
                            put("current_version", baseVersion)
                            put("baseVersion", baseVersion)
                        }
                        if (effectivePrevHtml.isNotBlank()) {
                            put("previousHtml", effectivePrevHtml)
                        }
                        if (isEditReq) {
                            put("isEdit", true)
                        }
                        if (najeComputer.enabled) put("najeComputer", true)
                    }
                runCatchingCancellable {
                    Backend.sse("/api/generate", genBody, if (isBuild) 1500L else Backend.SSE_CAP_S) { ev ->
                        WorkLive.ingest(ev, liveId)
                        SearchSourcesStore.ingestEvent(ev, msgId = cur.id, liveKey = liveId)
                        if (AgentUiFlags.anyEnabled) agentFeed.ingest(ev)
                        ev.optString("activity").takeIf { it.isNotBlank() }?.let { act ->
                            liveToolLabel = act
                            BgTasks.update(liveId, listOf(act))
                            WorkLive.lineOn(liveId, act)
                        }
                        ev.optJSONObject("buildEvent")?.let { be ->
                            val beType = be.optString("type")
                            val beStatus = be.optString("status")
                            if (beType == "file" && beStatus == "done") {
                                be.optJSONObject("data")?.cleanStr("path")?.let { writtenFiles.add(it) }
                            }
                            if (beType == "error" || beStatus == "error" || beStatus == "failed") {
                                serverErrEvent = true
                                val m = be.cleanStr("error") ?: be.cleanStr("message") ?: be.cleanStr(if (Lang.en) "en" else "ar")
                                if (!m.isNullOrBlank()) serverErrMsg = brand(m)
                            }
                            // 230: never show a raw event type («app», «plan»…) or a bare stage word («خطة») as a step —
                            // that is what produced the lone «1 خطة» row and the stray «تطبيق» label.
                            val line = buildStageLine((if (Lang.en) be.optString("en") else be.optString("ar")).trim())
                            if (line.isNotBlank()) {
                                liveToolLabel = line
                                BgTasks.update(liveId, listOf(line))
                                WorkLive.lineOn(liveId, line)
                            }
                        }
                        collectPaths(ev.optJSONArray("changedFiles"))
                        collectPaths(ev.optJSONArray("filesChanged"))
                        collectPaths(ev.optJSONArray("files_changed"))
                        collectPaths(ev.optJSONArray("writtenFiles"))
                        val evErr = ev.optJSONObject("error")?.cleanStr("message") ?: ev.cleanStr("error")
                        if (!evErr.isNullOrBlank() && ev.optString("type") != "progress") {
                            serverErrEvent = true
                            serverErrMsg = brand(evErr)
                        }
                        Insufficient.parse(ev.optJSONObject("insufficientBalance") ?: ev.takeIf { it.has("insufficientBalance") || it.optString("code") == Insufficient.CODE })?.let { stopIns = it }
                        CostParse.fromEvent(ev)?.let { curCostInfo = it; UsageStore.markStale() }
                        if (ev.has("consumedBalance") || ev.has("usage") || ev.has("metered")) {
                            val u = ev.optJSONObject("usage")
                            val uCost = u?.optJSONObject("cost")
                            val det = usageDetail(u)
                            val metered = ev.optDouble("metered").takeIf { ev.has("metered") && !it.isNaN() && it > 0 }
                                ?: u?.optDouble("metered")?.takeIf { !it.isNaN() && it > 0 }
                            val deducted = if (ev.has("consumedBalance")) ev.optDouble("consumedBalance").takeIf { !it.isNaN() }
                                else (u?.optDouble("charged")?.takeIf { u.has("charged") && !it.isNaN() }
                                    ?: uCost?.optDouble("points")?.takeIf { uCost.has("points") && !it.isNaN() })
                            val cVal = metered ?: deducted
                            if (u != null) { streamUsage = u; MsgExtrasStore.setUsageCost(cur.id, u) }
                            val inTok = u?.optInt("inputTokens")?.takeIf { u.has("inputTokens") } ?: det.prompt.takeIf { it > 0 }
                            val outTok = u?.optInt("outputTokens")?.takeIf { u.has("outputTokens") } ?: det.visibleOutput.takeIf { it > 0 }
                            if (cVal != null && !cVal.isNaN()) curCost = cVal
                            if (inTok != null) curTokIn = inTok
                            if (outTok != null) curTokOut = outTok
                        }
                        if (ev.has("newBalance")) ev.optDouble("newBalance").takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
                        if (ev.has("balance")) ev.optDouble("balance").takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
                        (ev.optString("thoughtChunk").ifBlank { ev.optString("thought") }).takeIf { it.isNotBlank() }?.let {
                            thought.append(it)
                            if (thinkAt == 0L) thinkAt = System.currentTimeMillis()
                        }
                        if (ev.has("replaceContent") && !ev.isNull("replaceContent")) {
                            acc.clear()
                            acc.append(ev.optString("replaceContent"))
                        } else {
                            val chunk = ev.optString("text").ifEmpty { ev.optString("content") }
                            if (chunk.isNotEmpty()) {
                                if (thinkAt > 0L && !thinkDone) {
                                    thinkDone = true
                                    curThinkMs = System.currentTimeMillis() - thinkAt
                                }
                                acc.append(chunk)
                            }
                        }
                        ev.optJSONObject("buildProject")?.let { bp ->
                            serverBuildProject = bp
                            bp.cleanStr("id")?.let { BuildPub.setPid(ctx, pubKeyNow, it) }
                            collectPaths(bp.optJSONArray("changedFiles"))
                            collectPaths(bp.optJSONArray("changed_files"))
                            collectPaths(bp.optJSONArray("filesChanged"))
                            collectPaths(bp.optJSONArray("files_changed"))
                            collectPaths(bp.optJSONArray("writtenFiles"))
                            collectPaths(bp.optJSONArray("modifiedFiles"))
                            (bp.cleanStr("summary") ?: bp.cleanStr("lastChangeSummary") ?: bp.cleanStr("last_change_summary"))?.let { planSummaryText = it }
                            bp.cleanStr("error")?.let { serverErrEvent = true; serverErrMsg = brand(it) }
                            bp.cleanStr("preview_url")?.takeIf { it.startsWith("http") }?.let { BuildView.url = it }
                        }
                        ev.optJSONObject("computerUse")?.let { cuJson ->
                            val cu = ComputerUseData.fromJson(cuJson)
                            MsgExtrasStore.setComputerUse(cur.id, cu, cuJson)
                            val shot = cu.latestScreenshotUrl ?: cu.latestScreenshotBase64
                            if (!shot.isNullOrBlank()) media += shot
                        }
                        extractComputerSessionId(ev)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }
                        BotComputerUseFeed.ingestChatEvent(ev, cur.id, extractComputerSessionId(ev))
                        media += findMedia(ev); upd()
                    }
                }.onFailure { e ->
                    e.rethrowIfJobCancelled()
                    endStatus = "failed"
                    val billed = chatBillingAction(e)
                    applyChatBillingSideEffects(billed)
                    if (billed.insufficient != null) {
                        runCatching { Haptic.reject(view) }
                        if (isBuild) BuildPub.markBuildFailed()
                        val i = msgs.indexOfFirst { it.id == cur.id }
                        if (acc.isEmpty() && media.isEmpty() && i >= 0) { cur = billed.insufficient.toMsg(); msgs[i] = cur } else msgs.add(billed.insufficient.toMsg())
                    } else if (billed.locked) {
                        if (isBuild) BuildPub.markBuildFailed()
                        msgs.remove(cur)
                    } else {
                        val realErr = realBuildServerError(e)
                        serverErrEvent = true
                        serverErrMsg = realErr
                        if (isBuild) BuildPub.markBuildFailed()
                        val i = msgs.indexOfFirst { it.id == cur.id }
                        if (i >= 0) { cur = cur.copy(text = realErr, kind = "error"); msgs[i] = cur }
                    }
                }
                stopIns?.let { ins ->
                    if (isBuild) BuildPub.markBuildFailed()
                    PayGate.reason = ins
                    val i = msgs.indexOfFirst { it.id == cur.id }
                    if (acc.isEmpty() && media.isEmpty() && i >= 0) { cur = ins.toMsg(); msgs[i] = cur } else msgs.add(ins.toMsg())
                }
                val finalOut = acc.toString()
                val parsedUi = parseUi(finalOut)
                val extractedHtml = parsedUi.second ?: finalOut.takeIf { it.contains("<!DOCTYPE", true) || it.contains("<html", true) }
                val shellMeta = ProjectShell.of(extractedHtml)

                if (isBuild && !isPlanMode && stopIns == null) {
                    val newPid = serverBuildProject?.cleanStr("id") ?: shellMeta?.pid ?: activePid
                    val newVersion = serverBuildProject?.optInt("version", 0)?.takeIf { it > 0 }
                        ?: shellMeta?.version?.takeIf { it > 0 }
                        ?: 0
                    val explicitChangedCount = maxOf(
                        writtenFiles.size,
                        serverBuildProject?.optInt("changedFilesCount", 0) ?: 0,
                        serverBuildProject?.optInt("files_changed_count", 0) ?: 0,
                        serverBuildProject?.optInt("filesChangedCount", 0) ?: 0,
                    )
                    val totalFilesCount = serverBuildProject?.optJSONArray("files")?.length() ?: shellMeta?.files?.size ?: 0
                    val versionAdvanced = newVersion > 0 && (baseVersion == 0 || newVersion > baseVersion)
                    val hasRealServerChanges = if (newPid != null || serverBuildProject != null) {
                        explicitChangedCount > 0 || (versionAdvanced && totalFilesCount > 0)
                    } else {
                        extractedHtml != null && (!isEditReq || extractedHtml.trim() != prevHtmlRaw.trim())
                    }
                    val buildOk = serverErrMsg == null && !serverErrEvent && cur.kind != "error" && hasRealServerChanges
                    if (buildOk) {
                        val changedCount = when {
                            explicitChangedCount > 0 -> explicitChangedCount
                            totalFilesCount > 0 -> totalFilesCount
                            else -> 1
                        }
                        if (extractedHtml != null) {
                            BuildPub.remember(ctx, pubKeyNow, extractedHtml, shellMeta?.title)
                        }
                        val nextUrl = serverBuildProject?.cleanStr("preview_url")?.takeIf { it.startsWith("http") }
                            ?: shellMeta?.preview?.takeIf { it.startsWith("http") }
                        if (nextUrl != null) {
                            val sameUrl = BuildView.url == nextUrl
                            BuildView.url = nextUrl
                            if (sameUrl) BuildView.web?.reload()
                        }
                        val changeSummary = planSummaryText
                            ?: parsedUi.first.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(180)
                            ?: if (isEditReq) {
                                if (Lang.en) "Updated $changedCount file(s)" else "تم تعديل $changedCount ملفات"
                            } else {
                                if (Lang.en) "Initial build complete" else "تم بناء التطبيق بنجاح"
                            }
                        BuildPub.markBuildFinished(
                            c = ctx,
                            key = pubKeyNow,
                            summary = changeSummary,
                            filesChanged = changedCount,
                            version = newVersion,
                            pid = newPid,
                        )
                        MsgExtrasStore.setBuildResult(
                            cur.id,
                            BuildTurnSummary(filesChanged = changedCount, version = newVersion, changedPaths = writtenFiles.toList()),
                        )
                        scope.launch { BuildPub.load(ctx) }
                    } else {
                        // Never show "done" or the published card unless the server actually returned changed files.
                        endStatus = "failed"
                        BuildPub.markBuildFailed()
                        val rawServerText = brand((serverErrMsg ?: parsedUi.first.ifBlank { finalOut }).trim())
                        val errText = when {
                            !serverErrMsg.isNullOrBlank() -> serverErrMsg!!
                            rawServerText.isNotBlank() && isEditReq -> if (Lang.en) {
                                "No files were changed on the server.\nServer response: $rawServerText"
                            } else {
                                "لم يتم تعديل أي ملف على السيرفر.\nرد السيرفر: $rawServerText"
                            }
                            rawServerText.isNotBlank() -> rawServerText
                            else -> if (Lang.en) {
                                "No files were written by the server. Please try rephrasing your request."
                            } else {
                                "لم يكتب السيرفر أي ملفات. جرّب إعادة صياغة الطلب بدقة أكثر."
                            }
                        }
                        val i = msgs.indexOfFirst { it.id == cur.id }
                        if (i >= 0) {
                            cur = cur.copy(text = errText, kind = "error")
                            msgs[i] = cur
                        }
                    }
                } else {
                    if (isBuild) BuildPub.working = false
                    if (extractedHtml != null) {
                        BuildPub.remember(ctx, pubKeyNow, extractedHtml, shellMeta?.title)
                        shellMeta?.preview?.takeIf { it.startsWith("http") }?.let { BuildView.url = it }
                    }
                }
                if (acc.isEmpty() && cur.kind != "error" && cur.kind != "insufficient" && media.isEmpty() && stopIns == null && MsgExtrasStore.computerSessionId(cur.id) == null) {
                    acc.append(tr(R.string.s_90f65bb8)); upd()
                }
                val saveExtra = JSONObject().apply {
                    if (media.isNotEmpty()) put("mediaUrls", JSONArray(media.distinct()))
                    streamUsage?.let { put("usage", it) }
                    MsgExtrasStore.computerUseJson(cur.id)?.let { put("computerUse", it) }
                    MsgExtrasStore.computerSessionId(cur.id)?.let { put("computerSessionId", it) }
                    SearchSourcesStore.toJsonArray(cur.id)?.let { put("searchSources", it) }
                }.takeIf { it.length() > 0 }
                if (cur.kind != "error" && cur.kind != "insufficient") tagRemoteId(msgs, cur.id, remote("assistant", acc.toString(), saveExtra))
                endTurn(endStatus == "done" && stopIns == null && cur.kind != "error" && cur.kind != "insufficient")
                return@launch
            }
            if (isDeveloper || studio?.id == "source") {
                // Streaming studios (same endpoints/SSE as web Naje Developer / Naje Source — never fall through to Agent!)
                val live = Msg("assistant", ""); msgs.add(live); var cur = live; val acc = StringBuilder(); val thought = StringBuilder(); val media = mutableListOf<String>()
                var curCost: Double? = null; var curTokIn: Int? = null; var curTokOut: Int? = null; var curCostInfo: ReplyCost? = null; var thinkAt = 0L; var thinkDone = false; var curThinkMs: Long? = null
                var stopIns: Insufficient? = null; var streamUsage: JSONObject? = null; var streamDocData: JSONObject? = null
                val toolLines = mutableListOf<String>()
                fun upd() {
                    val i = msgs.indexOfFirst { it.id == cur.id }
                    cur = cur.copy(
                        text = acc.toString(),
                        thought = thought.toString(),
                        thinkMs = curThinkMs ?: cur.thinkMs,
                        media = media.distinct(),
                        cost = curCost ?: cur.cost,
                        tokIn = curTokIn ?: cur.tokIn,
                        tokOut = curTokOut ?: cur.tokOut,
                        costInfo = curCostInfo ?: cur.costInfo,
                    )
                    if (i >= 0) msgs[i] = cur
                }
                val (imgs, fileNotes) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    developerChatImages(pending) to developerChatFileNotes(pending)
                }
                val grounded = if (fileNotes.isBlank()) t else t + "\n\n" + fileNotes
                val body = JSONObject().put("prompt", grounded).put("history", history).put("images", imgs).put("workspaceId", ws ?: "")
                    .put("modelTier", if (studio?.id == "source") "lite" else (tier.second ?: "core"))
                if (isDeveloper) {
                    body.put("intent", when (effMode) { tr(R.string.s_f73ee1fe) -> "audit"; tr(R.string.s_7651effd) -> "brief"; else -> "chat" })
                    body.put("thinkingLevel", thinkingLevel)
                    if (najeComputer.enabled) body.put("najeComputer", true)
                }
                else body.put("allowWeb", mode == tr(R.string.s_ab79fc14)).put("strictLock", strictLock)
                runCatchingCancellable { Backend.sse(if (isDeveloper) "/api/developer/chat" else "/api/source/chat", body) { ev ->
                    WorkLive.ingest(ev, liveId)
                    SearchSourcesStore.ingestEvent(ev, msgId = cur.id, liveKey = liveId)
                    if (ev.optString("activity") == "surface.activity.searching" && liveToolLabel.isBlank()) {
                        liveToolLabel = if (Lang.en) "Searching the web…" else "عم يبحث بالويب…"
                    }
                    if (AgentUiFlags.anyEnabled) agentFeed.ingest(ev)
                    val taObj = ev.optJSONObject("toolActivity")
                    val taLine = if (taObj != null) {
                        val lbl = taObj.optString("label").ifBlank { taObj.optString("name") }
                        val det = taObj.optString("detail")
                        if (det.isNotBlank()) "$lbl: $det" else lbl
                    } else ev.optString("toolActivity")
                    if (taLine.isNotBlank()) {
                        liveToolLabel = taLine
                        toolLines.add(taLine)
                        BgTasks.update(liveId, toolLines.takeLast(5))
                        WorkLive.lineOn(liveId, taLine)
                    }
                    Insufficient.parse(ev.optJSONObject("insufficientBalance") ?: ev.takeIf { it.has("insufficientBalance") || it.optString("code") == Insufficient.CODE })?.let { stopIns = it }
                    CostParse.fromEvent(ev)?.let { curCostInfo = it; UsageStore.markStale() }
                    if (ev.has("consumedBalance") || ev.has("usage") || ev.has("metered")) {
                        val u = ev.optJSONObject("usage")
                        val uCost = u?.optJSONObject("cost")
                        val det = usageDetail(u)
                        val metered = ev.optDouble("metered").takeIf { ev.has("metered") && !it.isNaN() && it > 0 }
                            ?: u?.optDouble("metered")?.takeIf { !it.isNaN() && it > 0 }
                        val deducted = if (ev.has("consumedBalance")) ev.optDouble("consumedBalance").takeIf { !it.isNaN() }
                            else (u?.optDouble("charged")?.takeIf { u.has("charged") && !it.isNaN() }
                                ?: uCost?.optDouble("points")?.takeIf { uCost.has("points") && !it.isNaN() })
                        val c = metered ?: deducted
                        if (u != null) {
                            streamUsage = u
                            MsgExtrasStore.setUsageCost(cur.id, u)
                            uCost?.optDouble("balance")?.takeIf { uCost.has("balance") && !it.isNaN() }?.let { b ->
                                if (!ev.has("newBalance") && !ev.has("balance")) LiveBalance.set(b)
                            }
                        }
                        val inTok = u?.optInt("inputTokens")?.takeIf { u.has("inputTokens") } ?: det.prompt.takeIf { it > 0 }
                        val outTok = u?.optInt("outputTokens")?.takeIf { u.has("outputTokens") } ?: det.visibleOutput.takeIf { it > 0 }
                        if (c != null && !c.isNaN()) curCost = c
                        if (inTok != null) curTokIn = inTok
                        if (outTok != null) curTokOut = outTok
                    }
                    if (ev.has("newBalance")) ev.optDouble("newBalance").takeIf { !it.isNaN() }?.let { b -> LiveBalance.set(b) }
                    if (ev.has("balance")) ev.optDouble("balance").takeIf { !it.isNaN() }?.let { b -> LiveBalance.set(b) }
                    (ev.optString("thoughtChunk").ifBlank { ev.optString("thought") }).takeIf { it.isNotBlank() }?.let {
                        thought.append(it)
                        if (thinkAt == 0L) thinkAt = System.currentTimeMillis()
                    }
                    if (ev.has("replaceContent")) {
                        acc.clear()
                        acc.append(ev.optString("replaceContent"))
                    } else {
                        ev.optString("text").takeIf { it.isNotEmpty() }?.let { chunk ->
                            if (thinkAt > 0L && !thinkDone) {
                                thinkDone = true
                                curThinkMs = System.currentTimeMillis() - thinkAt
                            }
                            acc.append(chunk)
                        }
                    }
                    (ev.optJSONObject("documentData") ?: ev.optJSONObject("result")?.optJSONObject("documentData"))?.let { doc ->
                        streamDocData = doc
                        MsgExtrasStore.setDocumentData(cur.id, doc)
                        val slides = doc.optJSONArray("slides")
                        if (slides == null || slides.length() == 0) {
                            val immediate = sourceDocFiles(ctx, doc)
                            if (immediate.isNotEmpty()) {
                                media += immediate
                            } else {
                                val aid = doc.optString("artifactId")
                                if (aid.isNotBlank()) {
                                    val fname = doc.optString("filename").ifBlank {
                                        (doc.optString("title").ifBlank { "naje-file" }) + "." + doc.optString("extension").ifBlank { "pdf" }
                                    }
                                    scope.launch {
                                        val dir = java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }
                                        val target = runCatching { resolveSafeFile(dir, fname) }.getOrNull() ?: return@launch
                                        runCatchingCancellable {
                                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                Backend.downloadGet(artifactDownloadPath(aid), target)
                                            }
                                        }.onSuccess { f ->
                                            media += "file://" + f.path
                                            upd()
                                            persist()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ev.optJSONObject("mdArtifact")?.let { md ->
                        val asDoc = JSONObject()
                            .put("title", md.optString("title").ifBlank { "NAJE_FIX_PROMPT.md" })
                            .put("filename", md.optString("path").substringAfterLast('/').ifBlank { "NAJE_FIX_PROMPT.md" })
                            .put("extension", "md")
                            .put("textBody", md.optString("content"))
                        media += sourceDocFiles(ctx, asDoc)
                    }
                    ev.optJSONObject("surfaceWork")?.let { w -> acc.append("\n" + (userFacingText(w.optString("error")).ifBlank { tr(R.string.m_surface, w.optString("op"), w.optString("status")) }) + "\n")
                        w.optString("jobId").takeIf { it.isNotBlank() }?.let { jid -> scope.launch { runCatchingCancellable { Backend.pollJob(jid, true) {} }.onSuccess { media += findMedia(it); upd() } } } }
                    ev.optJSONObject("mediaAccess")?.let { m ->
                        if (m.has("balanceAfter")) m.optDouble("balanceAfter").takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
                        m.optString("error").takeIf { m.optBoolean("blocked") && it.isNotBlank() }?.let { acc.append("\n${userFacingText(it)}\n") }
                    }
                    ev.optJSONObject("computerUse")?.let { cuJson ->
                        val cu = ComputerUseData.fromJson(cuJson)
                        MsgExtrasStore.setComputerUse(cur.id, cu, cuJson)
                        val shot = cu.latestScreenshotUrl ?: cu.latestScreenshotBase64
                        if (!shot.isNullOrBlank()) media += shot
                    }
                    extractComputerSessionId(ev)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }
                    BotComputerUseFeed.ingestChatEvent(ev, cur.id, extractComputerSessionId(ev))
                    media += findMedia(ev); upd() } }
                    .onFailure { e ->
                        e.rethrowIfJobCancelled()
                        endStatus = "failed"
                        val billed = chatBillingAction(e)
                        applyChatBillingSideEffects(billed)
                        if (billed.insufficient != null) {
                            runCatching { Haptic.reject(view) }
                            val i = msgs.indexOfFirst { it.id == cur.id }
                            if (acc.isEmpty() && media.isEmpty() && streamDocData == null && i >= 0) {
                                cur = billed.insufficient.toMsg()
                                msgs[i] = cur
                            } else {
                                msgs.add(billed.insufficient.toMsg())
                            }
                        } else if (billed.locked) {
                            msgs.remove(cur)
                        } else if (acc.isEmpty() && media.isEmpty() && streamDocData == null) {
                            val i = msgs.indexOfFirst { it.id == cur.id }
                            if (i >= 0) {
                                cur = cur.copy(text = userFacingError(e), kind = "error")
                                msgs[i] = cur
                            }
                        } else {
                            // Mid-stream failure with a partial reply: keep the partial text but mark the
                            // bubble as an error with a clear notice, and never save it as a complete answer.
                            val i = msgs.indexOfFirst { it.id == cur.id }
                            if (i >= 0) {
                                cur = cur.copy(text = (acc.toString().trimEnd() + "\n\n" + userFacingError(e)).trim(), kind = "error")
                                msgs[i] = cur
                            }
                        }
                    }
                stopIns?.let { ins ->
                    PayGate.reason = ins
                    val tail = "\n\n" + ins.messageAr
                    if (ins.messageAr.isNotBlank() && acc.endsWith(tail)) {
                        acc.setLength(acc.length - tail.length)
                        upd()
                    }
                    val i = msgs.indexOfFirst { it.id == cur.id }
                    if (acc.isEmpty() && media.isEmpty() && streamDocData == null && i >= 0) {
                        cur = ins.toMsg()
                        msgs[i] = cur
                    } else {
                        msgs.add(ins.toMsg())
                    }
                }
                if (acc.isEmpty() && cur.kind != "error" && cur.kind != "insufficient" && streamDocData == null && media.isEmpty() && stopIns == null && MsgExtrasStore.computerSessionId(cur.id) == null) { acc.append(tr(R.string.s_90f65bb8)); upd() }
                val saveExtra = JSONObject().apply {
                    if (media.isNotEmpty()) put("mediaUrls", JSONArray(media.distinct()))
                    streamUsage?.let { put("usage", it) }
                    MsgExtrasStore.computerUseJson(cur.id)?.let { put("computerUse", it) }
                    MsgExtrasStore.computerSessionId(cur.id)?.let { put("computerSessionId", it) }
                    SearchSourcesStore.toJsonArray(cur.id)?.let { put("searchSources", it) }
                    streamDocData?.let { d ->
                        val cleanDoc = JSONObject(d.toString())
                        if (cleanDoc.optString("artifactId").isNotBlank() && cleanDoc.optString("base64").length > 220_000) {
                            cleanDoc.remove("base64")
                        }
                        put("documentData", cleanDoc)
                    }
                }.takeIf { it.length() > 0 }
                if (cur.kind != "error" && cur.kind != "insufficient") tagRemoteId(msgs, cur.id, remote("assistant", acc.toString(), saveExtra))
                endTurn(endStatus == "done" && stopIns == null && cur.kind != "error" && cur.kind != "insufficient")
                return@launch
            }
            if (studio?.id == "agent" && !preview) {
                scope.launch {
                    val updated = runCatchingCancellable { recordAgentDirectiveIfNeeded(t, agentMemory) }.getOrNull()
                    if (updated != null) agentMemory = updated
                }
            }
            val sources = compactSources(agentSources.toList(), tr(R.string.ag_sources)).apply {
                msgs.dropLast(1).filter { it.fileBody.isNotBlank() }.takeLast(4).forEach { m -> put(JSONObject().put("title", "earlier-file").put("type", "file").put("snippet", m.fileBody.take(8000))) }
                pending.forEach { a ->
                    put(attachmentAsSource(a, tr(R.string.s_94598afb, a.name, a.mime, a.bytes.size / 1024)))
                }
            }
            val sourceManifest = JSONArray().apply {
                agentSources.forEach { s -> put(JSONObject().put("id", s.optString("id")).put("title", s.optString("title")).put("type", s.optString("type", "file"))) }
            }
            val c = Backend.ctx(studio?.id, mode, JSONObject().put("chatId", remoteId ?: localId).put("studioBrief", studio?.brief ?: "")
                .put("intent", agentIntentForMode(effMode, isAgent, SpendGuard.autoAllow, tr(R.string.s_8fc75cd7), tr(R.string.s_7651effd)))
                .put("sources", sources)
                .put("sourceManifest", sourceManifest)
                .put("sourceCount", sources.length())
                .apply {
                    if (agentSources.any { it.optString("id").startsWith("src_ui_") }) {
                        put("uiHandoff", "المستخدم نقل ملف واجهة جاهز. ابدأ إنشاء الموقع منه مباشرة. لا تسأل إن كان يريد موقعًا، ولا تعِد تصميم الواجهة من الصفر.")
                    }
                })
            val autoExec = agentAutoExec(isAgent, effMode, tr(R.string.s_7651effd))
            val turnCall = runCatchingCancellable {
                if (isAgent) agentChatTurn(msgs, remoteId, autoExec, c, agentMemory, najeComputer = najeComputer.enabled)
                else Backend.chatTurn(msgs, tier.second, c, agentMemory, najeComputer = najeComputer.enabled)
            }
            turnCall.onSuccess { j ->
                applyLiveBalanceFromPayload(j)
                val turnCuJson = j.optJSONObject("computerUse")
                    ?: j.optJSONObject("result")?.optJSONObject("computerUse")
                    ?: j.optJSONObject("turn")?.optJSONObject("computerUse")
                val turnSid = extractComputerSessionId(j)
                fun attachTurnComputer(msgId: Long) {
                    turnCuJson?.let { MsgExtrasStore.setComputerUse(msgId, ComputerUseData.fromJson(it), it) }
                    turnSid?.let { MsgExtrasStore.setComputerSessionId(msgId, it) }
                }
                val r = j.optJSONObject("result") ?: j.optJSONObject("turn") ?: JSONObject()
                val media = (findMedia(j.opt("media")) + findMedia(j.opt("surfaceWork"))).toMutableList()
                val autoStarted = j.optBoolean("autoStarted", false)
                val serverMissionId = j.optString("missionId").takeIf { it.isNotBlank() }
                val serverMission = j.optJSONObject("mission")
                if (studio?.id == "agent" && autoStarted && serverMissionId != null) {
                    val launchText = r.optString("message").ifBlank { serverMission?.optString("liveStatus").orEmpty() }
                        .ifBlank { if (Lang.en) "Started working on this in the background." else "بلّشنا نشتغل عليها بالخلفية." }
                    val launchMsg = Msg("assistant", launchText, media = media)
                    attachTurnComputer(launchMsg.id)
                    msgs.add(launchMsg)
                    val launchExtra = JSONObject().put("missionId", serverMissionId).apply {
                        turnCuJson?.let { put("computerUse", it) }
                        turnSid?.let { put("computerSessionId", it) }
                    }
                    tagRemoteId(msgs, launchMsg.id, remote("assistant", launchText, launchExtra))
                    serverMission?.let { mObj ->
                        if (!mObj.has("_id")) mObj.put("_id", serverMissionId)
                        val idxM = agentMissions.indexOfFirst { it.optString("_id").ifBlank { it.optString("id") } == serverMissionId }
                        if (idxM >= 0) agentMissions[idxM] = mObj else agentMissions.add(0, mObj)
                    }
                    BgTasks.finish(liveId, "done"); track = false
                    liveMission = serverMissionId
                    workerId = serverMissionId
                    activeMissionTitle = serverMission?.optString("title").orEmpty().ifBlank { t.take(60) }
                    activeMissionLiveStatus = serverMission?.optString("liveStatus").orEmpty()
                    detached = true
                    busy = true
                    handedOffToMission = true
                    persist()
                    missionPollJob?.cancel()
                    missionPollJob = scope.launch {
                        var pollCleaned = false
                        fun cleanupPoll(status: String, sendHeld: Boolean, lost: Boolean) {
                            if (pollCleaned) return
                            pollCleaned = true
                            BgTasks.finish(serverMissionId, status)
                            if (liveMission == serverMissionId) {
                                liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""; cancellingMission = false
                                detached = false; busy = false
                            }
                            persist()
                            if (lost) {
                                msgs.add(Msg("assistant", if (Lang.en) "Lost contact with the running task. Check your connection and try again." else "انقطع الاتصال بالمهمة الجارية. تأكد من الشبكة وجرّب مرة ثانية.", "error"))
                            }
                            val pendingHeld = pullHeld()
                            // Website rule: a message queued while a job ran still gets answered.
                            // completed/failed/cancelled -> fresh turn; lost contact -> composer.
                            if (pendingHeld.isBlank()) return
                            if (lost) { if (input.isBlank()) input = pendingHeld }
                            else send(pendingHeld, again = true)
                        }
                        var pollCancelled = false
                        try {
                        WorkLive.begin(serverMissionId)
                        BgTasks.start(serverMissionId, "build", activeMissionTitle, stop = {
                            stopReq = true
                            runCatchingCancellable { Backend.call(agentMissionCancelPath(serverMissionId), JSONObject()) }
                        })
                        var misses = 0
                        var lastSyncKey: Pair<Long, Int>? = null
                        while (liveMission == serverMissionId) {
                            val d = runCatchingCancellable { Backend.fsGet("autonoma_missions", serverMissionId) }.getOrNull()
                            if (d == null) {
                                if (++misses > 40) {
                                    cleanupPoll("failed", sendHeld = false, lost = true)
                                    break
                                }
                                kotlinx.coroutines.delay(4000); continue
                            }
                            misses = 0
                            if (!d.has("_id")) d.put("_id", serverMissionId)
                            extractComputerSessionId(d)?.let { MsgExtrasStore.setComputerSessionId(launchMsg.id, it) }
                            settleStaleMission(d)
                            val idxM = agentMissions.indexOfFirst { it.optString("_id").ifBlank { it.optString("id") } == serverMissionId }
                            if (idxM >= 0) agentMissions[idxM] = d else agentMissions.add(0, d)
                            activeMissionTitle = d.optString("title").ifBlank { activeMissionTitle }
                            activeMissionLiveStatus = d.optString("liveStatus")
                            val ws = d.optJSONArray("steps") ?: JSONArray()
                            val stepLines = mutableListOf<String>()
                            if (activeMissionLiveStatus.isNotBlank()) stepLines.add(activeMissionLiveStatus)
                            var doneCount = 0
                            for (si in 0 until ws.length()) {
                                val so = ws.optJSONObject(si) ?: continue
                                val st = so.optString("status")
                                if (st == "completed") doneCount++
                                val prefix = when (st) { "completed" -> "✓ "; "failed" -> "✕ "; "in_progress", "running" -> "… "; else -> "" }
                                stepLines.add(prefix + so.optString("title"))
                            }
                            BgTasks.update(serverMissionId, stepLines.takeLast(5), if (ws.length() > 0) doneCount.toFloat() / ws.length() else null)
                            if (activeMissionLiveStatus.isNotBlank()) WorkLive.lineOn(serverMissionId, activeMissionLiveStatus)
                            // Sync any new code preview from artifacts to BuildPub/BuildView
                            d.optJSONArray("artifacts")?.let { arts ->
                                for (ai in 0 until arts.length()) {
                                    val ao = arts.optJSONObject(ai) ?: continue
                                    val ad = ao.optJSONObject("data") ?: continue
                                    ad.optString("previewHtml").takeIf { it.isNotBlank() }?.let { h -> BuildPub.remember(ctx, remoteId ?: localId, h, ao.optString("title")) }
                                    ad.optString("previewUrl").takeIf { it.startsWith("http") }?.let { u -> BuildView.url = u }
                                }
                            }
                            // Pull any server-written wave handoff / completion messages from Firestore, but only
                            // when the mission actually moved (updatedAt / completed steps) — not every 2.5s.
                            remoteId?.let { rid ->
                                val key = missionProgressKey(d)
                                if (key == lastSyncKey) return@let
                                lastSyncKey = key
                                val fetched = runCatching { Backend.remoteMessages(rid) }.getOrNull() ?: return@let
                                val knownIds = msgs.mapNotNull { it.remoteId }.toSet()
                                val knownTexts = msgs.filter { it.role == "assistant" }.map { it.text.trim() }.filter { it.isNotEmpty() }.toSet()
                                fetched.forEach { rm ->
                                    if (rm.optString("role") != "user") {
                                        val rmId = rm.optString("_id").ifBlank { null }
                                        val rmContent = rm.optString("content")
                                        if (!isRemoteMessageKnown(knownIds, knownTexts, rmId, rm.optString("role"), rmContent) &&
                                            (rmContent.isNotBlank() || rm.optJSONArray("artifacts") != null || extractComputerSessionId(rm) != null)) {
                                            val doc = rm.optJSONObject("documentData")
                                            val msgMedia = (findMedia(rm) + sourceDocFiles(ctx, doc)).distinct()
                                            val mNew = Msg("assistant", rmContent, media = msgMedia, remoteId = rmId)
                                            if (doc != null) MsgExtrasStore.setDocumentData(mNew.id, doc)
                                            rm.optJSONObject("computerUse")?.let { cu -> MsgExtrasStore.setComputerUse(mNew.id, ComputerUseData.fromJson(cu), cu) }
                                            extractComputerSessionId(rm)?.let { MsgExtrasStore.setComputerSessionId(mNew.id, it) }
                                            msgs.add(mNew)
                                        }
                                    }
                                }
                            }
                            val stNow = d.optString("status")
                            if (stNow in listOf("completed", "failed", "cancelled", "paused", "needs_input")) {
                                // One short grace fetch so server's completion summary message lands
                                if (stNow == "completed") {
                                    kotlinx.coroutines.delay(900)
                                    var syncedCompletion = false
                                    remoteId?.let { rid ->
                                        runCatching { Backend.remoteMessages(rid) }.getOrNull()?.forEach { rm ->
                                            if (rm.optString("role") != "user") {
                                                val rmId = rm.optString("_id").ifBlank { null }
                                                val rmContent = rm.optString("content")
                                                val already = msgs.any { ex ->
                                                    (rmId != null && ex.remoteId == rmId) ||
                                                        (rmContent.isNotBlank() && ex.role == "assistant" && ex.text.trim() == rmContent.trim())
                                                }
                                                if (!already && (rmContent.isNotBlank() || extractComputerSessionId(rm) != null)) {
                                                    val doc = rm.optJSONObject("documentData")
                                                    val msgMedia = (findMedia(rm) + sourceDocFiles(ctx, doc)).distinct()
                                                    val mNew = Msg("assistant", rmContent, media = msgMedia, remoteId = rmId)
                                                    if (doc != null) MsgExtrasStore.setDocumentData(mNew.id, doc)
                                                    rm.optJSONObject("computerUse")?.let { cu -> MsgExtrasStore.setComputerUse(mNew.id, ComputerUseData.fromJson(cu), cu) }
                                                    extractComputerSessionId(rm)?.let { MsgExtrasStore.setComputerSessionId(mNew.id, it) }
                                                    msgs.add(mNew)
                                                    syncedCompletion = true
                                                }
                                            }
                                        }
                                    }
                                    if (!syncedCompletion && msgs.lastOrNull()?.text == launchText) {
                                        val parsedArts = extractArtifactsFromMissions(listOf(d), emptyList())
                                        val summary = buildLocalMissionSummary(d.optString("title"), parsedArts)
                                        val artMedia = findMedia(d.opt("artifacts")).distinct()
                                        msgs.add(Msg("assistant", summary, media = artMedia))
                                    }
                                }
                                cleanupPoll(
                                    when (stNow) { "completed" -> "done"; "cancelled" -> "cancelled"; else -> "failed" },
                                    sendHeld = stNow == "completed",
                                    lost = false,
                                )
                                break
                            }
                            kotlinx.coroutines.delay(2500)
                        }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            pollCancelled = true
                            throw e
                        } catch (e: Throwable) {
                            e.rethrowIfJobCancelled()
                            cleanupPoll("failed", sendHeld = false, lost = true)
                        } finally {
                            if (!pollCleaned && !pollCancelled && liveMission == serverMissionId) {
                                cleanupPoll("failed", sendHeld = false, lost = true)
                            }
                        }
                    }
                    return@onSuccess
                }
                when (r.optString("type")) {
                    "clarification" -> {
                        val qs = r.optJSONArray("questions")?.takeIf { it.length() > 0 }
                        msgs.add(Msg("assistant", if (qs != null) "" else r.optString("question"), "clarify", quick = if (qs != null) emptyList() else clarifyQuickReplies(r),
                            proposal = qs?.let { JSONObject().put("questions", it) })) }
                    "proposal" -> { val p = turnProposal(r) ?: JSONObject()
                        // Agent missions: show launchMessage and start right away.
                        if (isAgent) {
                            val web = Regex("(?i)(\\b(website|web ?site|landing|page|app|store|shop)\\b|موقع|صفحة|تطبيق|متجر|واجهة)").containsMatchIn(t)
                            val steps = p.optJSONArray("steps") ?: org.json.JSONArray().also { p.put("steps", it) }
                            val hasSite = (0 until steps.length()).any { k -> steps.optJSONObject(k)?.optJSONArray("tools")?.let { ts -> (0 until ts.length()).any { ts.optJSONObject(it)?.optString("name") == "fullstack_engineer" } } == true }
                            if (steps.length() == 0 || (web && !hasSite)) {
                                val tool = if (web) "fullstack_engineer" else "compose_artifact"; val title = if (web) "بناء الموقع" else "تنفيذ الطلب"
                                steps.put(JSONObject().put("title", title).put("description", t.take(600))
                                    .put("tools", org.json.JSONArray().put(JSONObject().put("name", tool).put("title", title).put("inputParams", JSONObject().put("userRequest", t.take(4000)).put("brief", t.take(2000))))))
                                if (p.optString("missionTitle").isBlank()) p.put("missionTitle", t.take(60))
                            }
                            val launchText = r.optString("message").ifBlank { p.optString("launchMessage") }.ifBlank { p.optString("planSummary") }
                                .ifBlank { if (Lang.en) "Started working on this in the background." else "بلّشنا نشتغل عليها بالخلفية." }
                            msgs.add(Msg("assistant", launchText))
                            p.put("_auto", true); val pm = Msg("assistant", p.optString("planSummary"), "proposal", proposal = p); msgs.add(pm); autoRun = pm.id
                        } else if ((p.optJSONArray("steps")?.length() ?: 0) == 0) msgs.add(Msg("assistant", p.optString("planSummary").takeIf { it.isNotBlank() }?.plus("\n\n").orEmpty() + tr(R.string.ag_empty_plan), "clarify", quick = listOf(tr(R.string.ag_try_again))))
                        else msgs.add(Msg("assistant", p.optString("planSummary"), "proposal", proposal = p)) }
                    else -> { val m = Msg("assistant", r.optString("message").ifBlank { outputText(r) }.ifBlank { tr(R.string.s_dbe22575) }, media = media); msgs.add(m)
                        val jobs = jobIds(j.opt("surfaceWork")).ifEmpty { jobIds(j.opt("media")) }
                        jobs.forEach { (jid, surf) -> scope.launch { var cur = m
                            runCatchingCancellable { Backend.pollJob(jid, surf) { tick -> val i = msgs.indexOfFirst { it.id == cur.id }; cur = cur.copy(steps = listOf(Step(tr(R.string.s_e54198b0), emptyList(), "running", tick))); if (i >= 0) msgs[i] = cur } }
                                .onSuccess { res -> val found = findMedia(res); MediaLibrary.saveAll(ctx, found, prompt = raw.take(300), source = studio?.id ?: "chat"); val i = msgs.indexOfFirst { it.id == cur.id }; cur = cur.copy(steps = listOf(Step(tr(R.string.s_e54198b0), emptyList(), "done")), media = (cur.media + found).distinct()); if (i >= 0) msgs[i] = cur; persist() }
                                .onFailure { e -> e.rethrowIfJobCancelled(); val i = msgs.indexOfFirst { it.id == cur.id }; cur = cur.copy(steps = listOf(Step(tr(R.string.s_e54198b0), emptyList(), "failed", userFacingError(e)))); if (i >= 0) msgs[i] = cur } } }
                    }
                }
                msgs.lastOrNull()?.let { lastM ->
                    attachTurnComputer(lastM.id)
                    val extra = JSONObject().apply {
                        MsgExtrasStore.computerUseJson(lastM.id)?.let { put("computerUse", it) }
                        MsgExtrasStore.computerSessionId(lastM.id)?.let { put("computerSessionId", it) }
                    }.takeIf { it.length() > 0 }
                    tagRemoteId(msgs, lastM.id, remote("assistant", lastM.memoryText(), extra))
                }
            }.onFailure { e ->
                e.rethrowIfJobCancelled()
                endStatus = "failed"
                val billed = chatBillingAction(e)
                applyChatBillingSideEffects(billed)
                when {
                    billed.insufficient != null -> {
                        runCatching { Haptic.reject(view) }
                        msgs.add(billed.insufficient.toMsg())
                    }
                    billed.locked -> { }
                    else -> msgs.add(Msg("assistant", userFacingError(e), "error"))
                }
            }
            if (!handedOffToMission) endTurn(endStatus == "done")
            } finally {
                liveToolLabel = ""
                if (track) BgTasks.finish(liveId, endStatus)
                if (!handedOffToMission && !ended) {
                    busy = false
                    detached = false
                }
            }
        }
    }
    // Never lose words queued while work ran: answered as a fresh turn when the run ends
    // (matching the success path); when re-sending is unsafe (billing wall / lost contact)
    // the text goes back to the composer so the user can send it again.
    fun releaseHeld(sendFresh: Boolean) {
        val pendingHeld = pullHeld()
        if (pendingHeld.isBlank()) return
        if (sendFresh) send(pendingHeld, again = true)
        else if (input.isBlank()) input = pendingHeld
    }

    suspend fun handBuild(summary: String, ok: Boolean) {
        val pending = held.joinToString("\n").trim()
        held.clear(); clearPendingUsers()
        detached = false; busy = false
        if (ok && pending.isNotBlank()) send(pending, again = true)
        persist()
    }

    // Reattach: if this chat's mission is still running on the server (app was closed/offline), follow it live again.
    LaunchedEffect(remoteId) { val rid = remoteId; if (!preview && rid != null && liveMission == null) {
        val mid = runCatching { Backend.fsGet("chats", rid).optString("missionId") }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val mDoc = runCatching { Backend.fsGet("autonoma_missions", mid) }.getOrNull() ?: return@LaunchedEffect
        val st = mDoc.optString("status")
        if (st !in listOf("executing", "paused", "needs_input")) return@LaunchedEffect
        liveMission = mid; workerId = mid; busy = st == "executing"; detached = st == "executing"
        activeMissionTitle = mDoc.optString("title")
        activeMissionLiveStatus = mDoc.optString("liveStatus")
        if (st == "executing") {
            WorkLive.begin(mid)
            BgTasks.start(mid, "build", activeMissionTitle.ifBlank { msgs.lastOrNull { it.role == "user" }?.text?.take(140).orEmpty() }, stop = { stopReq = true; runCatchingCancellable { Backend.call(agentMissionCancelPath(mid), JSONObject()) } })
        }
        var cur = msgs.lastOrNull { it.kind == "progress" } ?: Msg("assistant", tr(R.string.bg_running), "progress").also { msgs.add(it) }
        watchMission(mid) { steps, text, kind, media -> val i = msgs.indexOfFirst { it.id == cur.id }
            cur = cur.copy(steps = steps, text = text ?: cur.text, kind = kind ?: cur.kind, media = media ?: cur.media); if (i >= 0) msgs[i] = cur
            if (st == "executing") BgTasks.update(mid, steps.map { s -> (when (s.status) { "done" -> "✓ "; "failed" -> "✕ "; "running" -> "… "; else -> "" }) + s.title },
                if (steps.isEmpty()) null else steps.count { it.status == "done" }.toFloat() / steps.size) }
        // Refresh mission doc & any server-written completion messages for Results grid & thread
        runCatching { Backend.fsGet("autonoma_missions", mid) }.getOrNull()?.let { latestDoc ->
            if (!latestDoc.has("_id")) latestDoc.put("_id", mid)
            val idxM = agentMissions.indexOfFirst { it.optString("_id").ifBlank { it.optString("id") } == mid }
            if (idxM >= 0) agentMissions[idxM] = latestDoc else agentMissions.add(0, latestDoc)
        }
        runCatching { Backend.remoteMessages(rid) }.getOrNull()?.forEach { rm ->
            if (rm.optString("role") != "user") {
                val rmId = rm.optString("_id").ifBlank { null }
                val rmContent = rm.optString("content")
                val already = msgs.any { ex -> (rmId != null && ex.remoteId == rmId) || (rmContent.isNotBlank() && ex.role == "assistant" && ex.text.trim() == rmContent.trim()) }
                if (!already && rmContent.isNotBlank()) msgs.add(Msg("assistant", rmContent, media = findMedia(rm).distinct(), remoteId = rmId))
            }
        }
        if (st == "executing") BgTasks.finish(mid, if (cur.kind == "result") "done" else "failed")
        liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""
        handBuild(cur.text, cur.kind == "result") } }
    fun runPlan(m: Msg) {
        val p = m.proposal ?: return; val idx = msgs.indexOf(m)
        // Same mission model as web NajeAgent: autonoma_missions doc, statuses waiting_approval → executing → completed|failed.
        val built = buildPlanSteps(p.optJSONArray("steps"), { i -> tr(R.string.s_e0889fd1, i) }, tr(R.string.s_75029f39))
        val wsteps = built.first
        val steps = built.second.toMutableList()
        val run = Msg("assistant", tr(R.string.s_76d9d83d) + p.optString("missionTitle"), "progress", steps = steps.toList()); msgs.add(run)
        var cur = run; var bgId: String? = null
        fun upd(newSteps: List<Step>, text: String = cur.text, kind: String = cur.kind, media: List<String> = cur.media) {
            val i = msgs.indexOfFirst { it.id == cur.id }; cur = cur.copy(steps = newSteps, text = text, kind = kind, media = media); if (i >= 0) msgs[i] = cur
            // t416u: mirror the mission's real step states into the shared background-task dock.
            bgId?.let { id -> BgTasks.update(id, newSteps.map { s -> (when (s.status) { "done" -> "✓ "; "failed" -> "✕ "; "running" -> "… "; else -> "" }) + s.title },
                if (newSteps.isEmpty()) null else newSteps.count { it.status == "done" }.toFloat() / newSteps.size)
                when { kind == "result" -> BgTasks.finish(id, "done"); kind == "error" -> BgTasks.finish(id, "failed"); text == tr(R.string.bg_cancelled) -> BgTasks.finish(id, "cancelled") } } }
        busy = true
        turnJob = scope.launch {
            if (preview) { busy = false; return@launch }
            stopReq = false
            var planFinished = false; var heldToComposer = false
            try {
            val userPrompt = msgs.take(idx + 1).filter { it.role == "user" }.joinToString(" | ") { it.text }.ifBlank { p.optString("missionTitle") }
            val bc = p.optJSONObject("brandContext")
            var brand = JSONObject().put("brandName", bc?.optString("brandName") ?: "").put("industry", bc?.optString("industry") ?: "").put("tone", bc?.optString("tone") ?: "")
                .put("colors", bc?.optJSONArray("colors") ?: org.json.JSONArray())
            val now = System.currentTimeMillis()
            val missionId = runCatchingCancellable { Backend.fsCreate("autonoma_missions", JSONObject().put("ownerId", Backend.uid).put("title", p.optString("missionTitle", tr(R.string.s_5028b258)))
                .put("userPrompt", userPrompt).put("status", "waiting_approval").put("estimatedPoints", p.optDouble("totalEstimatedPoints", 0.0)).put("consumedPoints", 0)
                .put("planSummary", p.optString("planSummary")).put("steps", wsteps).put("artifacts", org.json.JSONArray()).put("auditHistory", org.json.JSONArray()).put("brandContext", brand)
                .put("decisions", org.json.JSONArray().put(JSONObject().put("at", now).put("choice", "accept_plan").put("reason", p.optString("planSummary").take(280))))
                .put("checkpoint", JSONObject().put("index", 0).put("title", "accepted").put("at", now)).put("createdAt", now).put("updatedAt", now).put("platform", "android").apply { remoteId?.let { put("chatId", it) } }) }
                .getOrElse { e -> e.rethrowIfJobCancelled(); upd(steps, tr(R.string.s_7237dffe, userFacingError(e)), "error"); busy = false; persist(); return@launch }
            liveMission = missionId
            activeMissionTitle = p.optString("missionTitle", tr(R.string.s_5028b258))
            detached = true
            bgId = missionId; workerId = missionId; WorkLive.begin(missionId); BgTasks.start(missionId, "build", userPrompt, stop = { stopReq = true; runCatchingCancellable { Backend.call(agentMissionCancelPath(missionId), JSONObject()) } })
            upd(steps.toList())
            remoteId?.let { rid -> runCatching { Backend.fsPatch("chats", rid, JSONObject().put("missionId", missionId).put("updatedAt", now)) } }
            val localMissionDoc = JSONObject().put("_id", missionId).put("title", activeMissionTitle).put("status", "executing").put("steps", wsteps).put("artifacts", JSONArray()).put("brandContext", brand).put("createdAt", now).put("updatedAt", now)
            agentMissions.add(0, localMissionDoc)
            suspend fun write(o: JSONObject) { runCatching { Backend.fsPatch("autonoma_missions", missionId, o.put("updatedAt", System.currentTimeMillis())) } }
            // Fallback local runner when server did not auto-start the mission in chat-turn.
            write(JSONObject().put("status", "executing"))
            var consumed = 0.0; val allMedia = mutableListOf<String>(); val collectedArtifacts = JSONArray(); val audit = org.json.JSONArray(); val steered = mutableListOf<String>()
            for (i in steps.indices) {
                val stepObj = wsteps.optJSONObject(i) ?: continue
                steps[i] = steps[i].copy(status = "running"); upd(steps.toList()); stepObj.put("status", "running"); write(JSONObject().put("steps", wsteps))
                val tcs = stepObj.optJSONArray("toolCalls") ?: JSONArray(); var ok = true; val outStep = StringBuilder()
                for (k in 0 until tcs.length()) {
                    val tc = tcs.optJSONObject(k) ?: continue; val key = "$missionId:step_${i + 1}:${tc.optString("id")}:1"
                    // Mid-run steering: anything the user typed while this ran is applied from the next tool call on.
                    val steerNow = drainSteer(steer, held); if (stopReq || steerNow.isNotEmpty()) { steered += steerNow
                        if (stopReq) { stopReq = false; held.clear(); clearPendingUsers(); detached = false; liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""; steps[i] = steps[i].copy(status = "pending"); write(JSONObject().put("status", "cancelled").put("checkpoint", JSONObject().put("index", i).put("title", "user_stop").put("at", System.currentTimeMillis())))
                            upd(steps.toList(), tr(R.string.bg_cancelled)); busy = false; persist(); return@launch }
                        steps[i] = steps[i].copy(output = (steps[i].output + "\n" + tr(R.string.st_applied) + " " + steerNow.joinToString(" / ")).trim()); upd(steps.toList())
                        write(JSONObject().put("decisions", org.json.JSONArray().put(JSONObject().put("at", System.currentTimeMillis()).put("choice", "user_steer").put("reason", steerNow.joinToString(" / ").take(280))))) }
                    val up2 = if (steered.isEmpty()) userPrompt else userPrompt + " | " + tr(R.string.st_prompt) + " " + steered.joinToString(" / ")
                    val mctx = JSONObject().put("missionId", missionId).put("ownerId", Backend.uid).put("brandContext", brand).put("userPrompt", up2).put("auditHistory", audit)
                    fun body(k2: String, note: String?) = JSONObject().put("toolName", tc.optString("name")).put("inputParams", JSONObject(tc.optJSONObject("input")?.toString() ?: "{}").put("brandContext", brand).apply { note?.let { put("repairNote", it) }; if (steered.isNotEmpty()) put("userSteer", steered.joinToString("\n"))
                        // Naje Build: follow-ups edit this chat's Next.js project (only the files the change needs).
                        if (tc.optString("name") == "fullstack_engineer") {
                            BuildPub.projectId(ctx)?.let {
                                put("buildProjectId", it)
                                put("projectId", it)
                                put("project_id", it)
                            }
                            BuildPub.currentVersion().takeIf { it > 0 }?.let {
                                put("currentVersion", it)
                                put("current_version", it)
                            }
                            put("chatId", remoteId ?: localId)
                        } })
                        .put("brandContext", brand).put("missionContext", mctx).put("stepTitle", tc.optString("title")).put("idempotencyKey", k2).apply { if (najeComputer.enabled) put("najeComputer", true) }
                    suspend fun cancelledByUser(): Nothing {
                        stopReq = false; held.clear(); clearPendingUsers(); detached = false
                        liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""
                        steps[i] = steps[i].copy(status = "pending")
                        write(JSONObject().put("status", "cancelled").put("checkpoint", JSONObject().put("index", i).put("title", "user_stop").put("at", System.currentTimeMillis())))
                        upd(steps.toList(), tr(R.string.bg_cancelled)); busy = false; persist()
                        throw kotlinx.coroutines.CancellationException("user-stop")
                    }
                    suspend fun exec(k2: String, note: String?): JSONObject = if (tc.optString("name") == "fullstack_engineer") { val t0 = System.currentTimeMillis() / 1000 - 15
                        // The chat's project may exist before this step (created on the first send): remember its version to see a new one land.
                        val pid0 = BuildPub.projectId(ctx); val v0 = if (pid0 == null) 0 else loadBuildProjects(false).firstOrNull { it.optString("id") == pid0 }?.optInt("current_version") ?: 0
                        try {
                        var done: JSONObject? = null
                        Backend.executeToolStream(body(k2, note)) { ev -> WorkLive.ingest(ev, missionId); if (AgentUiFlags.anyEnabled) agentFeed.ingest(ev); extractComputerSessionId(ev)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }; BotComputerUseFeed.ingestChatEvent(ev, cur.id, extractComputerSessionId(ev)); when (ev.optString("type")) {
                            "progress" -> { steps[i] = steps[i].copy(output = ev.optString("statusMessage").ifBlank { ev.optString("activeFilePath").ifBlank { ev.optJSONObject("progress")?.optString("statusMessage").orEmpty() } }); upd(steps.toList()) }
                            "complete" -> done = ev
                            "error" -> throw ApiError(ev.optString("error", tr(R.string.s_fa1abcc3))) } }
                        done ?: throw ApiError(tr(R.string.s_4f2b6262))
                    } catch (e: Throwable) {
                        if (e.isJobCancellation()) throw e
                        // Only transport drops (offline/timeout) are worth waiting for: an explicit server
                        // rejection (error event, 401/402, out of points) is final — fail fast instead of
                        // polling for up to 3 + 15 minutes while the user watches a stuck mission.
                        if (!isRetryableNetworkError(e)) throw e
                        // The build keeps running on the server when the stream drops (timeout, app in background):
                        // wait for the project this step started and adopt it instead of failing the mission.
                        suspend fun fresh(): JSONObject? = runCatchingCancellable { loadBuildProjects(false) }.getOrNull()
                            ?.let { ps -> ps.firstOrNull { pid0 != null && it.optString("id") == pid0 } ?: ps.firstOrNull { it.optLong("created_at") >= t0 } ?: ps.firstOrNull { it.optLong("updated_at") >= t0 } }
                        // Built = a version newer than before this step, with a live preview.
                        fun built(p: JSONObject) = p.optInt("current_version") > (if (p.optString("id") == pid0) v0 else 0) && p.optString("preview_url").startsWith("http")
                        // The drop is often the network itself: keep looking for up to 3 min until it is back.
                        var found: JSONObject? = fresh(); val seek = System.currentTimeMillis() + 180_000
                        while (found == null && !stopReq && System.currentTimeMillis() < seek) {
                            steps[i] = steps[i].copy(output = if (Lang.en) "Connection dropped — reconnecting to the build…" else "انقطع الاتصال — عم نرجع نتصل بالبناء…"); upd(steps.toList())
                            kotlinx.coroutines.delay(10_000); found = fresh() }
                        if (stopReq) cancelledByUser()
                        var proj: JSONObject = found ?: throw e
                        val until = System.currentTimeMillis() + 900_000
                        while (!built(proj) && !stopReq && System.currentTimeMillis() < until) {
                            steps[i] = steps[i].copy(output = if (Lang.en) "Still building on the server…" else "البناء مكمّل على السيرفر…"); upd(steps.toList())
                            kotlinx.coroutines.delay(10_000); proj = fresh() ?: proj }
                        if (stopReq) cancelledByUser()
                        if (!built(proj)) throw e
                        BuildPub.adopt(ctx, proj, null); BuildView.url = proj.optString("preview_url").takeIf { it.startsWith("http") }
                        JSONObject().put("output", JSONObject().put("projectName", proj.optString("name")).put("previewUrl", proj.optString("preview_url")).put("message", (if (Lang.en) "Site ready: " else "الموقع جاهز: ") + proj.optString("name")))
                    } } else Backend.call("/api/agent/execute-tool", body(k2, note))
                    var attemptPoints = 0.0
                    val res = runCatchingCancellable {
                        val first = exec(key, null)
                        applyLiveBalanceFromPayload(first)
                        attemptPoints += pointsDeductedFromTool(first)
                        val a = first.optJSONObject("audit")
                        if (a != null && !a.optBoolean("passed", true)) {
                            audit.put(JSONObject().put("stepTitle", tc.optString("title")).put("feedback", a.optString("feedback")).put("passed", false).put("timestamp", System.currentTimeMillis()))
                            steps[i] = steps[i].copy(output = tr(R.string.s_3c0b1831)); upd(steps.toList())
                            val retry = exec(key.removeSuffix(":1") + ":2", a.optString("feedback"))
                            applyLiveBalanceFromPayload(retry)
                            attemptPoints += pointsDeductedFromTool(retry)
                            retry.optJSONObject("audit")?.takeIf { !it.optBoolean("passed", true) }?.let { throw ApiError(tr(R.string.s_350ff9fe) + it.optString("feedback").take(200)) }
                            retry
                        } else first
                    }
                    consumed += attemptPoints
                    res.onSuccess { r ->
                        extractComputerSessionId(r)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }
                        if (studio?.id == "agent") r.optJSONObject("output")?.let { o -> o.optString("previewHtml").takeIf { it.isNotBlank() }?.let { BuildPub.remember(ctx, remoteId ?: localId, it, o.optString("projectName")) } }
                        val out = r.opt("output"); allMedia += findMedia(r); outStep.append(outputText(out).take(1500)).append('\n')
                        if (tc.optString("name") == "brand_identity" && out is JSONObject && out.has("palette")) brand = JSONObject(brand.toString()).apply { out.keys().forEach { put(it, out.get(it)) } }
                        // Collect rich artifact objects for the Results grid (mirrors NajeAgent.tsx:1480-1493)
                        var addedAnyArt = false
                        r.optJSONObject("artifact")?.let { artObj ->
                            collectedArtifacts.put(JSONObject(artObj.toString()).put("sourceTool", tc.optString("name")).put("sourceMission", missionId))
                            addedAnyArt = true
                        }
                        r.optJSONArray("artifacts")?.let { arr ->
                            for (ai in 0 until arr.length()) arr.optJSONObject(ai)?.let { artObj ->
                                collectedArtifacts.put(JSONObject(artObj.toString()).put("sourceTool", tc.optString("name")).put("sourceMission", missionId))
                                addedAnyArt = true
                            }
                        }
                        if (!addedAnyArt && out is JSONObject) {
                            synthesizeToolArtifact(missionId, "step_${i + 1}", tc.optString("id"), tc.optString("name"), tc.optString("title"), out)?.let {
                                collectedArtifacts.put(it)
                            }
                        }
                        val mIdxLive = agentMissions.indexOfFirst { it.optString("_id") == missionId }
                        if (mIdxLive >= 0) agentMissions[mIdxLive] = JSONObject(localMissionDoc.toString()).put("artifacts", collectedArtifacts).put("steps", wsteps).put("brandContext", brand).put("updatedAt", System.currentTimeMillis())
                        tc.put("status", "completed").put("output", outputText(out).take(2000))
                        jobIds(r).forEach { (jid, surf) -> steps[i] = steps[i].copy(output = tr(R.string.s_18c08bae)); upd(steps.toList())
                            runCatchingCancellable { Backend.pollJob(jid, surf) { tick -> steps[i] = steps[i].copy(output = tr(R.string.s_b6b0143d, tick)); upd(steps.toList()) } }
                                .onSuccess { allMedia += findMedia(it) }.onFailure { e -> e.rethrowIfJobCancelled(); outStep.append(userFacingError(e)).append('\n') } }
                    }.onFailure { e ->
                        e.rethrowIfJobCancelled()
                        ok = false
                        val billed = chatBillingAction(e)
                        applyChatBillingSideEffects(billed)
                        if (billed.insufficient != null) {
                            runCatching { Haptic.reject(view) }
                            msgs.add(billed.insufficient.toMsg())
                        }
                        outStep.append(userFacingError(e)); tc.put("status", "failed")
                    }
                    if (!ok) break
                }
                steps[i] = steps[i].copy(status = if (ok) "done" else "failed", output = outStep.toString().trim())
                stepObj.put("status", if (ok) "completed" else "failed"); write(JSONObject().put("steps", wsteps).put("artifacts", collectedArtifacts).put("consumedPoints", consumed).put("auditHistory", audit))
                upd(steps.toList(), media = allMedia.distinct())
                // A failed side step in an Agent mission doesn't stop the fullstack_engineer step after it.
                val siteLater = isAgent && (i + 1 until steps.size).any { n -> wsteps.optJSONObject(n)?.optJSONArray("toolCalls")?.let { a2 -> (0 until a2.length()).any { a2.optJSONObject(it)?.optString("name") == "fullstack_engineer" } } == true }
                if (!ok && siteLater) continue
                if (!ok) { write(JSONObject().put("status", "failed")); upd(steps.toList(), (if (Lang.en) "The mission stopped at: ${steps[i].title}." else "توقّفت المهمة عند: ${steps[i].title}."), "error"); tagRemoteId(msgs, cur.id, remote("assistant", cur.text))
                    liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""; detached = false
                    busy = false; persist(); releaseHeld(true); return@launch }
            }
            val finalArtifactsPayload = if (collectedArtifacts.length() > 0) collectedArtifacts else org.json.JSONArray(allMedia.distinct())
            write(JSONObject().put("status", "completed").put("consumedPoints", consumed).put("artifacts", finalArtifactsPayload).put("checkpoint", JSONObject().put("index", steps.size).put("title", "delivery").put("at", System.currentTimeMillis())))
            val finalDoc = JSONObject(localMissionDoc.toString()).put("status", "completed").put("artifacts", finalArtifactsPayload).put("steps", wsteps).put("brandContext", brand).put("updatedAt", System.currentTimeMillis())
            val mIdxDone = agentMissions.indexOfFirst { it.optString("_id") == missionId }
            if (mIdxDone >= 0) agentMissions[mIdxDone] = finalDoc else agentMissions.add(0, finalDoc)
            val parsedDoneArts = extractArtifactsFromMissions(listOf(finalDoc), emptyList())
            val completionText = if (studio?.id == "agent") buildLocalMissionSummary(p.optString("missionTitle"), parsedDoneArts) else (tr(R.string.s_45a65c35) + p.optString("missionTitle"))
            upd(steps.toList(), completionText, "result", allMedia.distinct())
            tagRemoteId(msgs, cur.id, remote("assistant", cur.text + "\n" + allMedia.joinToString("\n")))
            liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""
            planFinished = true
            handBuild(cur.text, true)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                e.rethrowIfJobCancelled()
                val billed = chatBillingAction(e)
                applyChatBillingSideEffects(billed)
                if (billed.insufficient != null) {
                    heldToComposer = true
                    runCatching { Haptic.reject(view) }
                    msgs.add(billed.insufficient.toMsg())
                }
                upd(steps.toList(), userFacingError(e), "error")
            } finally {
                if (!planFinished && (busy || liveMission != null)) {
                    bgId?.let { id ->
                        val st = when {
                            cur.kind == "result" -> "done"
                            cur.text == tr(R.string.bg_cancelled) -> "cancelled"
                            else -> "failed"
                        }
                        BgTasks.finish(id, st)
                    }
                    liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""; cancellingMission = false
                    detached = false; busy = false
                    releaseHeld(!heldToComposer)
                }
            }
        }
    }
    LaunchedEffect(autoRun) { autoRun?.let { id -> autoRun = null; msgs.firstOrNull { it.id == id }?.let { runPlan(it) } } }

    val saveAgentSources: () -> Unit = {
        remoteId?.let { id ->
            if (!preview) scope.launch {
                runCatching {
                    Backend.fsPatch(
                        "chats",
                        id,
                        JSONObject()
                            .put("sources", sanitizeSourcesForRemote(agentSources.toList()))
                            .put("updatedAt", System.currentTimeMillis())
                    )
                }
            }
        }
    }
    val cancelActiveMission: () -> Unit = {
        val mid = liveMission
        if (mid != null && !cancellingMission) {
            cancellingMission = true
            stopReq = true
            held.clear(); clearPendingUsers(); detached = false
            scope.launch {
                if (!preview) runCatchingCancellable { Backend.call(agentMissionCancelPath(mid), JSONObject()) }
                    .onFailure { e ->
                        e.rethrowIfJobCancelled()
                        android.widget.Toast.makeText(ctx, userFacingError(e), android.widget.Toast.LENGTH_SHORT).show()
                    }
                BgTasks.finish(mid, "cancelled")
                turnJob?.cancel()
                missionPollJob?.cancel()
                liveMission = null; activeMissionTitle = ""; activeMissionLiveStatus = ""
                busy = false; cancellingMission = false; stopReq = false
                msgs.add(Msg("assistant", if (Lang.en) "Stopped background execution as you asked." else "وقّفت الشغل بالخلفية بطلبك.", kind = "note"))
                persist()
            }
        }
    }
    // Artifact extraction parses JSON across every message: only compute it for the Agent studio, and key
    // on the message count (not the list instance) so each streamed token doesn't re-run it on the Main thread.
    val agentArtifacts = remember(agentMissions.toList(), msgs.size, preview, agentTab, studio?.id) {
        if (studio?.id != "agent") emptyList()
        else {
            val extracted = extractArtifactsFromMissions(agentMissions.toList(), msgs.toList())
            if (preview && extracted.isEmpty() && agentTab == "results") previewSampleArtifacts() else extracted
        }
    }
    val dock = rememberComposerDock(); val dockH = dock.inset()
    val activeBubbleBar = remember { mutableStateOf<Any?>(null) }
    val isBlackBubbleStudio = isBuild || isAgent
    PushThread(list, dock)
    CompositionLocalProvider(LocalActiveBubbleBar provides activeBubbleBar) {
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        if (studio?.id == "agent") {
            AgentSubTabBar(
                tab = agentTab,
                resultsCount = agentArtifacts.size,
                sourcesCount = agentSources.size,
                runningTitle = if (liveMission != null) activeMissionTitle.ifBlank { if (Lang.en) "Running" else "شغّال" } else null,
                cancelling = cancellingMission,
                onTab = { agentTab = it },
                onCancel = cancelActiveMission,
            )
        }
        when {
            studio?.id == "agent" && agentTab == "results" -> AgentResultsTabView(
                artifacts = agentArtifacts,
                preview = preview,
                onToggleFav = { art ->
                    val targetMid = art.sourceMission
                    if (!preview && !targetMid.isNullOrBlank()) {
                        val mIdx = agentMissions.indexOfFirst { it.optString("_id").ifBlank { it.optString("id") } == targetMid }
                        if (mIdx >= 0) {
                            val mCopy = JSONObject(agentMissions[mIdx].toString())
                            val arts = mCopy.optJSONArray("artifacts") ?: JSONArray()
                            for (i in 0 until arts.length()) {
                                val o = arts.optJSONObject(i) ?: continue
                                if (o.optString("id") == art.id) o.put("isFavorite", !art.isFavorite)
                            }
                            mCopy.put("artifacts", arts).put("updatedAt", System.currentTimeMillis())
                            agentMissions[mIdx] = mCopy
                            scope.launch { runCatching { Backend.fsPatch("autonoma_missions", targetMid, JSONObject().put("artifacts", arts).put("updatedAt", System.currentTimeMillis())) } }
                        }
                    }
                },
                onGoChat = { agentTab = "chat" },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            studio?.id == "agent" && agentTab == "sources" -> AgentSourcesTabView(
                sources = agentSources,
                save = saveAgentSources,
                onLaunchWithSources = { prompt -> agentTab = "chat"; send(prompt) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            loading -> Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = dockH), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
            msgs.isEmpty() -> EmptyChat(studio, Modifier.weight(1f).padding(bottom = dockH), pick = { input = it }, preview = preview, onSources = { agentTab = "sources" }, sourcesCount = agentSources.size, onZip = { picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) })
            else -> LazyColumn(
                Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                    detectTapGestures(onTap = { activeBubbleBar.value = null })
                },
                state = list,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 20.dp + dockH),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(msgs, key = { _, it -> it.id }) { i, m ->
                // Build bug (229): a resend/reconnect can echo the same user line twice in a row — show it once.
                if (isBlackBubbleStudio && m.role == "user" && m.media.isEmpty() && m.text.isNotBlank()) {
                    val prev = msgs.subList(0, i).lastOrNull { !(it.role == "assistant" && it.text.isBlank() && it.media.isEmpty()) }
                    if (prev != null && prev.role == "user" && prev.text.trim() == m.text.trim()) return@itemsIndexed
                }
                if (i == 0 || dayLabel(m.at) != dayLabel(msgs[i - 1].at)) {
                    Text(dayLabel(m.at), Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Muted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                CompositionLocalProvider(LocalMsgId provides m.id,
                    LocalPreviousAssistantText provides rememberPreviousAssistantDeliverable(msgs, i),
                    LocalQueuedActions provides rememberQueuedActions(msgs, steer, held,
                        onStop = { stopTurnNow() },
                        sendNow = { text -> send(text) })) {
                    MessageShell(m, hl == m.id, onReply = { quote = it; ComposerFocus.request() }, onQuoteTap = { qid -> val i2 = msgs.indexOfFirst { it.id == qid }; if (i2 >= 0) { hl = qid; scope.launch { list.animateScrollToItem(i2) } } }, onRegenerate = null, onEdit = if (m.role == "user") ({ stopTurnNow(); composerBeforeEdit = input; pendingEdit = m; input = m.text; ComposerFocus.request() }) else null, tapBar = !isBlackBubbleStudio && isBuildOrUi && !isDeveloper, onAssistantTap = if (isBlackBubbleStudio || isDeveloper) ({ activeBubbleBar.value = if (activeBubbleBar.value == m.id) null else m.id }) else null) {
                        MessageView(
                            m,
                            busy || sandboxRunning,
                            onQuick = ::send,
                            onApprove = { runPlan(m) },
                            balance = LiveBalance.value,
                            buildChrome = isBuildOrUi,
                            blackBubble = isBlackBubbleStudio,
                            tapActions = isDeveloper,
                            onRunSandbox = if (isDeveloper) ({ runSandbox() }) else null,
                            onRollbackSnapshot = if (isDeveloper && workspaceId != null) ({ snapId: String -> rollbackSnapshot(snapId) }) else null,
                            isStreaming = m.id == msgs.lastOrNull()?.id && (busy || sandboxRunning),
                            latest = m.id == msgs.lastOrNull { it.role == "assistant" }?.id,
                            cheaperKey = chatIdIn ?: localId,
                        )
                    }
                } }
                val agentFlagsNow = AgentUiFlags.snapshot()
                if (agentFlagsNow.anyEnabled && agentFeed.hasContent) item("agent-tools") {
                    BoundAgentTranscriptSection(
                        feed = agentFeed,
                        flags = agentFlagsNow,
                        preview = preview,
                        scope = scope,
                        ctx = ctx,
                        sessionId = remoteId ?: localId,
                        projectId = workspaceId.orEmpty(),
                    )
                }
                // Show the Build summary/preview card ONLY when a build/edit job has finished cleanly
                // (never while working, never while the user is composing/requesting an edit, never on error).
                val lastBuildMsg = msgs.lastOrNull()
                val userRequestingEdit = input.isNotBlank() || lastBuildMsg?.role == "user"
                val lastBuildReplyOk = lastBuildMsg != null &&
                    lastBuildMsg.role == "assistant" &&
                    lastBuildMsg.kind != "error" &&
                    lastBuildMsg.kind != "insufficient" &&
                    lastBuildMsg.kind != "progress" &&
                    lastBuildMsg.text.isNotBlank()
                val showPublishedCard = isBuild && (
                    if (preview) PreviewFlags.sub.startsWith("pub-")
                    else !busy && !detached && !BuildPub.working && !userRequestingEdit &&
                        BuildPub.lastBuildFinished && lastBuildReplyOk &&
                        (BuildPub.html != null || BuildPub.project != null)
                )
                if (showPublishedCard) item("pub-card") {
                    PublishedAppCard(
                        preview = preview,
                        appName = pubAppName(),
                        onPreview = {
                            BuildPub.previewOrLiveUrl()?.let { BuildView.url = it }
                            BuildView.tab = "preview"
                        },
                    ) { BuildPub.sheet = "publish" }
                }
            }
        }
    }
    Row(
        Modifier.align(Alignment.TopEnd).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isDeveloper && (workspaceId != null || preview)) {
            DevSandboxHeaderButton(running = sandboxRunning, enabled = !busy && !sandboxRunning) { runSandbox() }
        }
        if (studio?.id == "source") {
            SourceLockHeaderToggle(strictLock) { toggleStrictLock() }
        }
        if ((busy || sandboxRunning || preview) && liveToolLabel.isNotBlank()) {
            SourceToolActivityPill(liveToolLabel) {
                workerId?.let { WorkLive.focus(it) }
                WorkLive.open = true
            }
        }
        if (!isBuildOrUi && !isAgent && !isDeveloper) BgHeaderIcon()
    }
    Column(Modifier.align(Alignment.BottomCenter).asDock(dock).najeComposerSurround()) {
        if (attachNames.isNotEmpty() || attachments.any { it.loading || it.error != null } || attachErr != null || workspaceId != null) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (workspaceId != null) AssistChip({}, { Text(if (isDeveloper) tr(R.string.s_b9b1ffa9) else tr(R.string.s_a99acfb4, attachNames.size)) }, leadingIcon = { Icon(Icons.Outlined.CheckCircle, null, Modifier.size(16.dp)) }, modifier = Modifier.padding(end = 6.dp))
            if (isDeveloper && workspaceId != null) AssistChip(
                onClick = { runSandbox() },
                enabled = !sandboxRunning && !busy,
                label = { Text(if (sandboxRunning) (if (Lang.en) "Running…" else "عم يشتغل…") else (if (Lang.en) "Run Sandbox" else "شغّل المشروع")) },
                leadingIcon = { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp), tint = Color(0xFF10B981)) },
                modifier = Modifier.padding(end = 6.dp),
            )
            attachments.filter { it.loading }.forEach { a ->
                val p = attachProg[a.id] ?: -1f
                val bp = attachBytes[a.id]
                val pct = if (p >= 0f) "${(p * 100).toInt().coerceIn(0, 99)}%" else ""
                val bytesTxt = if (bp != null && bp.second > 0L) "${formatUploadBytes(bp.first)}/${formatUploadBytes(bp.second)}" else ""
                val stat = listOf(pct, bytesTxt).filter { it.isNotBlank() }.joinToString(" · ")
                InputChip(true, { attachProg.remove(a.id); attachBytes.remove(a.id); attachUriMap.remove(a.id); attachments.removeAll { it.id == a.id } }, {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ReadRing(p, 14.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(a.name.take(16) + if (stat.isNotBlank()) " · $stat" else "", maxLines = 1, fontSize = 12.sp)
                    }
                }, trailingIcon = { Icon(Icons.Outlined.Close, tr(R.string.s_eed790a8), Modifier.size(16.dp)) }, modifier = Modifier.padding(end = 6.dp))
            }
            attachments.filter { !it.loading && it.error != null }.forEach { a ->
                InputChip(true, {
                    val u = attachUriMap[a.id]
                    if (u != null) attachOneUri(u, retryId = a.id)
                    else { attachUriMap.remove(a.id); attachments.removeAll { it.id == a.id } }
                }, {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Refresh, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text((if (Lang.en) "Retry: " else "إعادة: ") + a.name.take(14), maxLines = 1, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }, trailingIcon = {
                    Icon(Icons.Outlined.Close, tr(R.string.s_eed790a8), Modifier.size(16.dp).clickable { attachUriMap.remove(a.id); attachments.removeAll { it.id == a.id } })
                }, modifier = Modifier.padding(end = 6.dp))
            }
            if (studio?.id != "source") attachNames.forEach { n -> InputChip(true, { attachNames.remove(n); attachments.removeAll { it.name == n && !it.loading } }, { Text(n.take(28)) },
                trailingIcon = { Icon(Icons.Outlined.Close, tr(R.string.s_eed790a8), Modifier.size(16.dp)) }, modifier = Modifier.padding(end = 6.dp)) }
            attachErr?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        }
        EditUndoChip(pendingEdit != null) { input = composerBeforeEdit.orEmpty(); pendingEdit = null; composerBeforeEdit = null }
        QuoteBar(quote) { quote = null }
        if (studio?.id == "cv") CvBar(busy) { send(it) }
        // Naje Build & UI Design preview binding (BuildPub); PublishHost only for Naje Build.
        val pubKey = remoteId ?: localId
        if (isBuildOrUi) {
            LaunchedEffect(pubKey) {
                // Migrate the local build only when THIS conversation upgrades its temp
                // android-* id to its server id — never on a plain switch to another chat.
                val upgradeFrom = localId.takeIf { it != pubKey && it.startsWith("android-") && remoteId != null && pubKey == remoteId }
                BuildPub.bind(ctx, pubKey, preview, migrateFrom = upgradeFrom)
                if (isBuild) {
                    if (preview) { BuildPub.project = previewPubProject(PreviewFlags.sub !in listOf("pub-new", "pub-card-new")); BuildPub.sheet = when (PreviewFlags.sub) {
                        "pub-new", "publish", "pub-live", "pub-unpublish" -> "publish"; "pub-settings" -> "settings"; "pub-secrets" -> "secrets"; "pub-access" -> "access"
                        "pub-domain", "pub-domain-records" -> "domain"; "pub-files" -> "files"; "pub-github", "pub-github-linked" -> "github"; "gh-import", "gh-import-branch" -> "gh-import"; else -> null } }
                    else BuildPub.load(ctx)
                }
            }
            // A page in a plain reply (```html) counts as the latest build/UI preview too.
            LaunchedEffect(msgs.size) { if (!preview) msgs.lastOrNull { it.role == "assistant" && it.kind == "reply" }?.let { m -> parseUi(m.text).second?.let { BuildPub.remember(ctx, pubKey, it) } } }
        }
        // Header title & live preview URL for Build, UI Design, and Developer.
        if (isBuildOrUi || isDeveloper) LaunchedEffect(msgs.size, BuildPub.project) {
            BuildView.title = (if (isBuild) BuildPub.project?.optString("name")?.takeIf { it.isNotBlank() } else null)
                ?: msgs.firstOrNull { it.role == "user" }?.text?.lineSequence()?.firstOrNull()?.trim()?.take(40)?.takeIf { it.isNotBlank() }
        }
        if (isBuild) LaunchedEffect(msgs.size, BuildPub.project) {
            // Never wipe a live SSE-provided URL with null while a new build is still loading:
            // only assign when a real URL is available.
            nextBuildViewUrl(
                BuildView.url,
                BuildPub.openUrl(),
                BuildPub.project?.optString("preview_url")?.takeIf { it.isNotBlank() },
                if (preview && msgs.any { it.kind == "result" }) "https://naje.qelva.site" else null,
            )?.let { BuildView.url = it }
        }
        if (isBuild) PublishHost(preview, pubAppName())
        if (preview && PreviewFlags.sub.startsWith("pub-")) LaunchedEffect(msgs.size) { kotlinx.coroutines.delay(400); runCatching { list.scrollToItem(msgs.size + 1) } }
        // Web NajeDeveloper: export the workspace as a zip, list snapshots and roll one back.
        var snaps by remember { mutableStateOf<List<JSONObject>?>(null) }
        var showSkills by remember { mutableStateOf(preview && PreviewFlags.sub.startsWith("skills")) }
        var showFiles by remember { mutableStateOf(preview && PreviewFlags.sub.startsWith("files")) }
        // Dev export/snapshots/files/skills → BuildChrome overflow (BuildMore), not a chip row.
        LaunchedEffect(BuildMore.tick) {
            when (BuildMore.action) {
                "skills" -> { showSkills = true; BuildMore.consume() }
                "skill-creator" -> { BuildMore.consume(); SkillCreator.show(SkillCreator.historyOf(msgs)) }
                "files" -> { showFiles = true; BuildMore.consume() }
                "sandbox" -> { BuildMore.consume(); runSandbox() }
                "export" -> {
                    BuildMore.consume()
                    if (!preview) scope.launch {
                        runCatching {
                            val f = Backend.downloadTo("/api/developer/export", JSONObject().put("workspaceId", workspaceId), java.io.File(java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }, "workspace-naje.zip"))
                            ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/zip").putExtra(android.content.Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), f.name))
                        }.onFailure { android.widget.Toast.makeText(ctx, userFacingError(it), android.widget.Toast.LENGTH_SHORT).show() }
                    }
                }
                "snaps" -> {
                    BuildMore.consume()
                    scope.launch {
                        snaps = if (preview) listOf(JSONObject().put("id", "s1").put("summary", tr(R.string.dv_sample)).put("createdAt", System.currentTimeMillis() - 600_000).put("modifiedPaths", org.json.JSONArray().put("src/App.tsx")))
                        else runCatching { JSONObject(Backend.get("/api/developer/snapshots?workspaceId=" + java.net.URLEncoder.encode(workspaceId ?: "", "UTF-8"))).optJSONArray("snapshots")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } }.getOrNull() ?: emptyList()
                    }
                }
                "sources" -> { if (studio?.id == "agent") agentTab = "sources" else showSources = true; BuildMore.consume() }
                "memory" -> { showMemory = true; BuildMore.consume() }
                "publish" -> { BuildPub.sheet = "publish"; BuildMore.consume() }
                else -> {}
            }
        }
        if (showSkills) SkillsSheet(SkillCreator.historyOf(msgs)) { showSkills = false }
        // Hoisted: one sheet for the whole screen (StepList rows only set StepsSheetState.open).
        if (StepsSheetState.open != null) StepsSheet()
        if (isDeveloper) LaunchedEffect(workspaceId) { BuildView.workspace = workspaceId }
        if (showFiles) DevFiles(workspaceId, preview) { showFiles = false }
        var showLib by remember { mutableStateOf(preview && PreviewFlags.sub == "library") }
        var link by remember { mutableStateOf("") }; var paste by remember { mutableStateOf("") }; var adding by remember { mutableStateOf(false) }
        if (studio?.id == "source") {
            fun keep(j: JSONObject, title: String, body: String) {
                workspaceId = j.optString("workspaceId").ifBlank { workspaceId }
                val ex = j.optJSONObject("item")?.optString("excerpt").orEmpty().ifBlank { body.take(900) }
                if (ex.isNotBlank()) sourceSnips.add(title to ex)
                workspaceId?.let { ws -> scope.launch { val cid = ensureRemoteChat("source", title.take(40)); if (cid != null) runCatchingCancellable { Backend.fsPatch("chats", cid, JSONObject().put("workspaceId", ws)) } } }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(link, { link = it }, Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(12.dp), placeholder = { Text(if (Lang.en) "https:// article" else "رابط المقال") })
                    TextButton({ if (preview) { sourceSnips.add(link to link); link = ""; return@TextButton }; adding = true; scope.launch {
                        runCatchingCancellable { Backend.sourceAdd(workspaceId, "url", link.trim(), null, null, null, null, link.trim()) }.onSuccess { keep(it, link.trim(), ""); link = "" }.onFailure { e -> e.rethrowIfJobCancelled(); attachErr = userFacingError(e) }; adding = false
                    } }, enabled = !adding && link.trim().startsWith("http")) { Text(if (Lang.en) "Add" else "أضف") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(paste, { paste = it }, Modifier.weight(1f), minLines = 1, maxLines = 3, shape = RoundedCornerShape(12.dp), placeholder = { Text(if (Lang.en) "Paste a passage" else "الصق مقطعاً") })
                    TextButton({ if (preview) { sourceSnips.add("نص" to paste); paste = ""; return@TextButton }; adding = true; val body = paste.trim(); scope.launch {
                        runCatchingCancellable { Backend.sourceAdd(workspaceId, "text", if (Lang.en) "Pasted text" else "نص ملصوق", body, null, null, null) }.onSuccess { keep(it, if (Lang.en) "Pasted text" else "نص ملصوق", body); paste = "" }.onFailure { e -> e.rethrowIfJobCancelled(); attachErr = userFacingError(e) }; adding = false
                    } }, enabled = !adding && paste.isNotBlank()) { Text(if (Lang.en) "Save" else "احفظ") }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssistChip({ showLib = true }, { Text(tr(R.string.sl_title)) }, enabled = workspaceId != null || preview || sourceSnips.isNotEmpty(), leadingIcon = { Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp)) })
                    FilterChip(
                        selected = strictLock,
                        onClick = { toggleStrictLock() },
                        label = {
                            Text(
                                if (Lang.en) (if (strictLock) "Source lock · Locked" else "Source lock · Smart")
                                else (if (strictLock) "قفل المصادر · مقفّل" else "قفل المصادر · ذكي"),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (strictLock) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                contentDescription = if (Lang.en) "Source lock" else "قفل المصادر",
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }
        if (showLib) SourceLibrary(workspaceId, preview) { showLib = false }
        snaps?.let { list -> AlertDialog({ snaps = null }, confirmButton = { TextButton({ snaps = null }) { Text(tr(R.string.dv_close)) } }, title = { Text(tr(R.string.dv_snaps)) }, text = {
            if (list.isEmpty()) Text(tr(R.string.dv_none), color = Muted) else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { list.take(12).forEach { sn -> Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(sn.optString("summary").ifBlank { sn.optString("id") }, color = Ink, fontSize = 14.sp, maxLines = 2)
                    Text(fmtTime(sn.optLong("createdAt")) + " · " + (sn.optJSONArray("modifiedPaths")?.length() ?: 0) + " " + tr(R.string.dv_files), color = Muted, fontSize = 12.sp) }
                TextButton({ if (!preview) scope.launch { runCatching { Backend.call("/api/developer/rollback", JSONObject().put("workspaceId", workspaceId).put("snapshotId", sn.optString("id"))) }
                    .onSuccess { msgs.add(Msg("assistant", it.optString("message").ifBlank { tr(R.string.dv_rolled) })); snaps = null }.onFailure { e -> android.widget.Toast.makeText(ctx, userFacingError(e), android.widget.Toast.LENGTH_SHORT).show() } } }) { Text(tr(R.string.dv_rollback)) } } } } }) }
        if (showSources) AgentSourcesSheet(agentSources, saveAgentSources, { showSources = false }, onLaunchWithSources = { prompt -> agentTab = "chat"; send(prompt) })
        if (showMemory) AgentMemorySheet(preview, { showMemory = false }, brandContext = agentMissions.firstOrNull()?.optJSONObject("brandContext"))
        BuildPub.chatPrompt?.let { pr -> LaunchedEffect(pr) { if (!busy) { BuildPub.chatPrompt = null; send(pr) } } }
        if (studio?.id != "agent" || agentTab == "chat") {
        // Build: one compact row of previous projects (or starter templates) pinned above the composer.
        // UI Design keeps the old template strip, which only fills the input.
        val openSavedChat = LocalOpenChat.current
        if (isBuild && msgs.isEmpty()) BuildComposerCardRow(busy = busy, onOpenProject = { p ->
            if (!busy) openBuildProjectCard(ctx, p, remoteId ?: localId, openSavedChat)
        }, onSendTemplate = { prompt -> if (!busy) send(prompt) }, preview = preview)
        if (isUiDesign && msgs.isEmpty()) BuildTemplateStrip { input = it }
        if (isAgent && agentSources.isNotEmpty()) {
            AgentSourcesComposerTray(
                sources = agentSources.toList(),
                onRemove = { agentSources.remove(it); saveAgentSources() },
                onOpenSources = { agentTab = "sources" },
            )
        }
        if (isBlackBubbleStudio && busy && msgs.lastOrNull()?.role != "assistant") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                AgentThinkingIcon(
                    section = if (isBuild) "build" else "agent",
                    running = true,
                    thought = WorkLive.log,
                    stepLabels = BgTasks.items.firstOrNull { it.status == "running" }?.lines.orEmpty(),
                )
            }
        }
        lineSheetText?.let { pending -> WorkLineSheet({ lineSheetText = null }) { ln -> workLine = ln; lineSheetText = null; send(pending) } }
        Composer(input, { input = it }, busy && !detached, studio, mode, { mode = it; decidedMode = null }, tier, { tier = it }, onAttach = { picker.launch(arrayOf("*/*")) },
            onAttachUris = ::attachUris, workLine = workLine, onWorkLine = { workLine = it },
            tiers = if (isDeveloper) DEV_TIERS else if (isBuild || isUiDesign || isAgent) listOf("Naje Core" to "core", "Naje Max" to "max") else TIERS,
            tierChipLabel = if (isDeveloper) devTierChipLabel(tier.first, thinkingLevel) else null,
            onTierChipClick = if (isDeveloper) ({ showModelSheet = true }) else null,
            menu = when (studio?.id) {
                "build" -> listOf(MenuGroup(null, listOf(MenuRow(GithubMark(), if (Lang.en) "Import from GitHub" else "استورد من GitHub",
                    if (Lang.en) "Pick a repo and branch; Naje continues on it" else "اختار مستودع وفرع، وناجي بيكمّل عليه") { BuildPub.sheet = "gh-import" })))
                "source" -> listOf(MenuGroup(null, listOf(MenuRow(
                    if (strictLock) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    if (Lang.en) (if (strictLock) "Source lock (Locked)" else "Source lock (Smart)") else (if (strictLock) "قفل المصادر (مقفّل)" else "قفل المصادر (ذكي)"),
                    if (strictLock) (if (Lang.en) "Answers stay strictly inside attached sources" else "الإجابة محصورة بالمصادر المرفقة بس")
                    else (if (Lang.en) "Smart access: pulls sources when needed and answers general questions" else "وصول ذكي: بيسحب من المصادر وقت الحاجة وبيجاوب الأسئلة العامة"),
                    on = strictLock,
                ) { toggleStrictLock() })))
                else -> emptyList()
            },
            autoMode = autoMode, glass = isBuildOrUi || isAgent || isDeveloper, holdSend = attachments.any { it.loading || it.error != null },
            liveHint = if ((isBuildOrUi || isAgent || isDeveloper) && busy) activeMissionLiveStatus.ifBlank { liveToolLabel }.ifBlank { buildLiveActivity(workerId) } else "",
            najeComputer = if (isBuildOrUi || isAgent || isDeveloper) najeComputer else null,
            onSendComputerPrompt = if (isBuildOrUi || isAgent || isDeveloper) ({ msg -> najeComputer.enabled = true; send(msg) }) else null,
            onOpenSkills = { BuildMore.fire("skills") },
            onStop = {
                val id = workerId
                stopTurnNow()
                scope.launch { id?.let { wid -> BgTasks.items.firstOrNull { t -> t.id == wid }?.stop?.let { s -> runCatchingCancellable { s() } } } }
                id?.let { BgTasks.finish(it, "cancelled") }
                held.clear(); clearPendingUsers()
                if (isBuild) BuildPub.working = false
            }) { send(input) }
        }
        if (showModelSheet && (isDeveloper || studio?.id == "source")) {
            NajeModelThinkingSheet(
                sourceMode = studio?.id == "source",
                strictLock = strictLock,
                onToggleStrictLock = if (studio?.id == "source") ({ toggleStrictLock() }) else null,
                selectedTier = tier,
                onSelectTier = { tier = it },
                thinkingLevel = thinkingLevel,
                onSelectThinking = ::pickThinkingLevel,
                onDismiss = { showModelSheet = false },
            )
        }
    }
    }
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun EmptyChat(studio: Studio?, modifier: Modifier, pick: (String) -> Unit, preview: Boolean = false, onZip: () -> Unit = {}, onSources: () -> Unit = {}, sourcesCount: Int = 0) {
    // Only Naje Build uses BuildEmptyHome (Hammer + «ابني التطبيق» + previous Build projects).
    // Agent, Developer, and UI Design each render their own title, description, and starters.
    if (studio?.id == "build") { BuildEmptyHome(modifier, preview); return }
    if (studio?.id == "developer") { DevEmptyChat(modifier, pick, onZip); return }
    if (studio?.id == "agent") { AgentEmptyChat(modifier, pick, onSources, sourcesCount); return }
    if (studio?.id == "uidesign") { UiDesignEmptyChat(modifier); return }
    // Copied from the website's empty chat (TextChatPanel.tsx): centered serif greeting, muted subtitle, rounded suggestion chips that wrap.
    val chipBg = if (IsDark) Color(0xFF212121) else Color(0xFFF8F8FA)
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(studio?.name ?: tr(R.string.s_a1c067e9), color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Normal, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(studio?.desc ?: tr(R.string.s_01735082), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(20.dp))
        val starters = studio?.starters ?: listOf(tr(R.string.s_97f49e10), tr(R.string.s_bc739e81), tr(R.string.s_5b601efa))
        androidx.compose.foundation.layout.FlowRow(
            Modifier.widthIn(max = 360.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            starters.forEach {
                Text(
                    it, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(chipBg).clickable { pick(it) }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        // D4.1: inline «إنشاء مساعد» card when the user has no assistant yet
        // (self-checking; hides silently if /api/bots is unavailable).
        if (studio == null) {
            Spacer(Modifier.height(20.dp))
            // No assistant yet → «إنشاء مساعد» card; with an assistant → compact «اسأل <name>» pill.
            AssistantHomeEntryCard(preview = preview)
        }
    }
}

/** One row in the composer's + sheet (t413u: every option lives here, never as chips in the box). */
data class MenuRow(val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val sub: String, val on: Boolean = false, val onClick: () -> Unit)
data class MenuGroup(val title: String?, val rows: List<MenuRow>)

/** Plain-language one-liners for the studio work modes shown in the + sheet. */
fun modeSub(m: String): String = when (m) {
    tr(R.string.s_8fc75cd7) -> if (Lang.en) "Naje lays out the steps and the price first" else "ناجي بيرتّب الخطوات والسعر قبل ما يبلّش"
    tr(R.string.s_b9dae952) -> if (Lang.en) "Just talk it through, nothing runs" else "حكي ونقاش بس، بدون تنفيذ"
    tr(R.string.s_7651effd) -> if (Lang.en) "Go straight to building" else "يبلّش يبني على طول"
    tr(R.string.s_f73ee1fe) -> if (Lang.en) "Read and review your code" else "يقرأ كودك ويراجعه"
    else -> ""
}

@Composable
fun Composer(input: String, onInput: (String) -> Unit, busy: Boolean, studio: Studio?, mode: String, onMode: (String) -> Unit,
             tier: Pair<String, String?>, onTier: (Pair<String, String?>) -> Unit, onAttach: () -> Unit = {}, tiers: List<Pair<String, String?>> = TIERS,
             menu: List<MenuGroup> = emptyList(), note: String? = null, modeRows: Boolean = true, autoMode: String? = null, glass: Boolean = false, solid: Boolean = false, holdSend: Boolean = false, liveHint: String = "", onStop: (() -> Unit)? = null, onAttachUris: ((List<Uri>) -> Unit)? = null,
             tierChipLabel: String? = null, onTierChipClick: (() -> Unit)? = null, najeComputer: NajeComputerState? = null, onSendComputerPrompt: ((String) -> Unit)? = null, onOpenSkills: (() -> Unit)? = null, workLine: String? = null, onWorkLine: (String) -> Unit = {}, onSend: () -> Unit) {
    // t413u: an uncluttered box. Text on top; one tool row: visual LEFT send + mic, visual RIGHT model chip + "+". Everything else is in the + sheet.
    LaunchedEffect(input.isNotBlank()) { if (input.isNotBlank()) Backend.warm() }   // warm the server while the user types
    val ctx = LocalContext.current
    var tierMenu by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(PreviewFlags.sub == "plus" || PreviewFlags.sub == "empty-plus") }
    var buildPlus by remember { mutableStateOf(false) }
    var linkDlg by remember { mutableStateOf(false) }
    // Website plus menu: Full-screen CameraX / Gallery (PickVisualMedia) / Files; Skills / Links inject into the box.
    var showFullScreenCamera by remember { mutableStateOf(false) }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showFullScreenCamera = true
        else android.widget.Toast.makeText(ctx, if (Lang.en) "Allow camera permission from Settings" else "لازم تسمح للكاميرا من الإعدادات", android.widget.Toast.LENGTH_SHORT).show()
    }
    fun openCamera() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) showFullScreenCamera = true
        else camPerm.launch(android.Manifest.permission.CAMERA)
    }
    val galLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris -> if (uris.isNotEmpty()) onAttachUris?.invoke(uris) ?: onAttach() }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) onAttachUris?.invoke(it) ?: onAttach() }
    val inkOn = W.ink; val mute = if (IsDark) Color(0xFF8E8E8E) else W.muted
    val dictation = rememberNajeDictation(input, onInput)
    val hasInterim = dictation.interimText.isNotBlank()
    val displayInput = if (hasInterim) joinDictationText(input, dictation.interimText) else input
    val interimStart = if (hasInterim) (displayInput.length - dictation.interimText.trim().length).coerceAtLeast(0) else -1
    val interimVisual = remember(interimStart, hasInterim, mute) {
        if (hasInterim && interimStart >= 0) DictationInterimVisualTransformation(interimStart, mute)
        else androidx.compose.ui.text.input.VisualTransformation.None
    }
    val hasText = displayInput.isNotBlank()
    val showStop = busy && onStop != null
    val ready = composerReady(hasText, holdSend, busy)
    val modes = studio?.modes ?: emptyList()
    val picked = modeRows && modes.isNotEmpty() && mode != (autoMode ?: modes.first())
    Column(Modifier.fillMaxWidth().background(Color.Transparent).padding(start = 12.dp, end = 12.dp, bottom = 12.dp, top = 10.dp)) {
        // Compact context line (cost before start, a chosen mode). Tapping it opens the same + sheet.
        val ctxLine = listOfNotNull(if (picked) mode else null, note).joinToString("  ·  ")
        if (ctxLine.isNotBlank()) Text(ctxLine, Modifier.padding(start = 8.dp, end = 8.dp, bottom = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { sheet = true }.padding(horizontal = 4.dp, vertical = 2.dp),
            color = W.icon, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        val buildBox = studio?.id == "build" || studio?.id == "uidesign"
        var wellFocused by remember { mutableStateOf(false) }
        val inputScroll = rememberScrollState()
        LaunchedEffect(input.length, input.count { it == '\n' }) {
            if (input.contains('\n')) {
                kotlinx.coroutines.yield()
                inputScroll.scrollTo(inputScroll.maxValue)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .najeComposerBox(radius = 16.dp) // web: rounded-2xl on phones (Build + all)
                .animateContentSize(),
        ) {
                if (najeComputer != null) {
                    NajeComputerChip(
                        enabled = najeComputer.enabled,
                        onDisable = { najeComputer.turnOff() },
                        onOpenDesktop = { najeComputer.openDesktop(ctx, onSendPrompt = onSendComputerPrompt) },
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                    )
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp, max = 148.dp).verticalScroll(inputScroll)) {
                if (buildBox && !hasText && (busy || liveHint.isNotBlank())) {
                    WhileWorkingInk(liveHint.ifBlank { buildLiveActivity() }, Modifier.padding(horizontal = 14.dp, vertical = 14.dp))
                }
                TextField(
                    value = displayInput,
                    onValueChange = { next ->
                        if (dictation.active || hasInterim) dictation.cancel()
                        onInput(next)
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                    placeholder = { if (!(buildBox && !hasText && (busy || liveHint.isNotBlank()))) Text(when {
                        studio?.id == "build" -> if (Lang.en) "Write to build..." else "اكتب للبناء..."
                        studio?.id == "uidesign" -> if (Lang.en) "Describe the UI to design..." else "صف الواجهة لتصميمها..."
                        else -> studio?.inputLabel ?: (if (Lang.en) "Message Naje" else "اكتب لناجي")
                    }, color = mute) },
                    maxLines = Int.MAX_VALUE,
                    visualTransformation = interimVisual,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        cursorColor = inkOn, focusedTextColor = inkOn, unfocusedTextColor = inkOn))
                }
                // FINAL owner layout (absolute, never flips): visual LEFT = send, mic; visual RIGHT = model chip, +.
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val showTalk = !hasText && !dictation.active && !busy && studio == null
                    val face = composerFace(showTalk, ready, showStop)
                    val view = androidx.compose.ui.platform.LocalView.current
                    val sendFocus = androidx.compose.ui.platform.LocalFocusManager.current
                    val sendKbd = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                    PopSwap(face) {
                    val sendShape = if (buildBox) RoundedCornerShape(12.dp) else CircleShape
                    val sendBg = if (IsDark) Color(0xFF2F2F2F) else W.ink
                    val sendFg = if (IsDark) Color.White else W.inverse
                    Box(Modifier.size(36.dp).pressScale(.92f).clip(sendShape).background(if (showStop) sendBg else if (showTalk || ready) sendBg else if (buildBox) (if (IsDark) Color(0xFF212121) else Color(0xFFE4E4E7)) else W.zinc300).clickable(enabled = showStop || showTalk || ready) {
                        when {
                            showStop -> onStop?.invoke()
                            showTalk -> LiveCall.open = true
                            else -> {
                                if (dictation.active) dictation.commitAndStop()
                                Haptic.confirm(view); onSend()
                                // ANDROID-UI-1206 (#11): after sending, hide the keyboard and drop focus so the box sits back down (all chats share this Composer).
                                sendKbd?.hide(); sendFocus.clearFocus()
                            }
                        }
                    }, contentAlignment = Alignment.Center) {
                        when {
                            showStop -> Icon(LuSquare, if (Lang.en) "Stop" else "إيقاف", tint = sendFg, modifier = Modifier.size(12.dp))
                            showTalk -> Icon(NajeCallWave, if (Lang.en) "Call" else "مكالمة", tint = sendFg, modifier = Modifier.size(18.dp))
                            else -> Icon(if (buildBox) LuArrowUpBold else LuArrowUp, if (Lang.en) "Send" else "إرسال", tint = if (ready || buildBox) sendFg else Color.White, modifier = Modifier.size(if (buildBox) 16.dp else 18.dp))
                        }
                    }
                    }
                    Spacer(Modifier.width(4.dp))
                    val micActive = dictation.active
                    val micScale by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (micActive) (1f + dictation.level * 0.14f) else 1f,
                        animationSpec = androidx.compose.animation.core.tween(90),
                        label = "chatMicPulse",
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (buildBox) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .graphicsLayer { scaleX = micScale; scaleY = micScale }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (micActive) Color(0xFFEF4444) else (if (IsDark) Color(0xFF2F2F2F) else Color.White))
                                    .border(1.dp, if (micActive) Color(0xFFEF4444) else (if (IsDark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7)), RoundedCornerShape(12.dp))
                                    .pointerInput(micActive) {
                                        detectTapGestures(
                                            onLongPress = { if (!micActive) dictation.toggleLanguage() },
                                            onTap = { dictation.toggle() },
                                        )
                                    }
                                    .semantics { contentDescription = if (micActive) (if (Lang.en) "Stop dictation" else "إيقاف الإملاء") else (if (Lang.en) "Voice dictation" else "إملاء صوتي") },
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    micActive && dictation.connecting -> CircularProgressIndicator(Modifier.size(15.dp), color = Color.White, strokeWidth = 2.dp)
                                    micActive -> Icon(LuSquare, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    else -> Icon(LuMic, if (Lang.en) "Voice" else "صوت", tint = if (IsDark) Color.White else W.zinc700, modifier = Modifier.size(18.dp))
                                }
                            }
                        } else {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .graphicsLayer { scaleX = micScale; scaleY = micScale }
                                    .clip(CircleShape)
                                    .background(if (micActive) Color(0xFFEF4444) else if (IsDark) Color(0xFF2F2F2F) else Color.Transparent)
                                    .border(1.dp, if (micActive) Color(0xFFEF4444) else if (IsDark) Color(0xFF3A3A3A) else Color.Transparent, CircleShape)
                                    .pointerInput(micActive) {
                                        detectTapGestures(
                                            onLongPress = { if (!micActive) dictation.toggleLanguage() },
                                            onTap = { dictation.toggle() },
                                        )
                                    }
                                    .semantics { contentDescription = if (micActive) (if (Lang.en) "Stop dictation" else "إيقاف الإملاء") else (if (Lang.en) "Voice dictation" else "إملاء صوتي") },
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    micActive && dictation.connecting -> CircularProgressIndicator(Modifier.size(15.dp), color = Color.White, strokeWidth = 2.dp)
                                    micActive -> Icon(LuSquare, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    else -> Icon(LuMic, if (Lang.en) "Voice" else "صوت", tint = if (IsDark) Color.White else W.icon, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (micActive) {
                            Text(
                                text = if (dictation.connecting) (if (Lang.en) "Connecting…" else "يتصل…") else (if (Lang.en) "Listening…" else "يستمع…"),
                                color = Color(0xFFEF4444),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (buildBox) {
                        // Build/UI Design pill then rounded-xl + button. Owner layout: these stay visual RIGHT.
                        val planLabel = if (Lang.en) "Plan" else "تخطيط"
                        val isPlan = mode == planLabel || mode == tr(R.string.s_8fc75cd7)
                        val primaryLabel = if (studio?.id == "uidesign") (if (Lang.en) "Design" else "تصميم") else (if (Lang.en) "Build" else "بناء")
                        // OWNER-EDITS-1206 #52: Build box offers Web / App (the project target) instead of Plan / Build. UI Design keeps Design / Plan.
                        val isBuildStudio = studio?.id != "uidesign"
                        val lineLabel = if (Lang.en) "Work line" else "خط العمل"
                        val isApp = workLine == "app" || workLine == "apk" || workLine == "aab"
                        val pillIcon = if (studio?.id == "uidesign") LuLayoutPanel else if (isApp) LuSmartphone else LuGlobe
                        var modeOpen by remember { mutableStateOf(false) }
                        Box {
                            Row(Modifier.height(32.dp).clip(RoundedCornerShape(12.dp)).background(if (IsDark) Color(0xFF212121) else Color.White)
                                .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7), RoundedCornerShape(12.dp))
                                .clickable { modeOpen = true }.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("▼", color = mute, fontSize = 9.sp)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBuildStudio) lineLabel else if (isPlan) planLabel else primaryLabel, color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(4.dp))
                                Icon(pillIcon, null, Modifier.size(14.dp), tint = W.zinc700)
                            }
                            DropdownMenu(modeOpen, { modeOpen = false }) {
                                if (isBuildStudio) {
                                    DropdownMenuItem({ Text(if (Lang.en) "App" else "تطبيق") }, { onWorkLine("app"); modeOpen = false })
                                    DropdownMenuItem({ Text(if (Lang.en) "Website" else "موقع ويب") }, { onWorkLine("web"); modeOpen = false })
                                } else {
                                    DropdownMenuItem({ Text(primaryLabel) }, { onMode(primaryLabel); modeOpen = false })
                                    DropdownMenuItem({ Text(planLabel) }, { onMode(planLabel); modeOpen = false })
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Box {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (buildPlus) W.ink else (if (IsDark) Color(0xFF2F2F2F) else Color.White))
                                .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7), RoundedCornerShape(12.dp))
                                .clickable { buildPlus = !buildPlus }, contentAlignment = Alignment.Center) {
                                Icon(LuPlus, if (Lang.en) "Options" else "خيارات", tint = if (buildPlus) W.inverse else if (IsDark) Color.White else W.zinc700, modifier = Modifier.size(18.dp).then(if (buildPlus) Modifier else Modifier))
                            }
                            BuildPlusPopup(buildPlus, { buildPlus = false },
                                onCamera = { buildPlus = false; openCamera() },
                                onGallery = { buildPlus = false; galLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onFiles = { buildPlus = false; fileLauncher.launch(arrayOf("text/*", "application/json", "text/html", "text/css", "text/javascript", "application/javascript", "*/*")) },
                                onSkills = {
                                    buildPlus = false
                                    onOpenSkills?.invoke()
                                },
                                onLinks = { buildPlus = false; linkDlg = true },
                                najeComputer = najeComputer?.enabled == true,
                                najeComputerEligible = najeComputer?.eligible == true,
                                onNajeComputer = najeComputer?.let { nc -> { buildPlus = false; nc.openDesktop(ctx, onSendPrompt = onSendComputerPrompt) } })
                        }
                    } else {
                        if (tiers.size > 1 || tierChipLabel != null) Box {
                            Row(Modifier.height(30.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, mute.copy(alpha = 0.35f), RoundedCornerShape(12.dp)).clickable { onTierChipClick?.invoke() ?: run { tierMenu = true } }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(tierChipLabel ?: tier.first, color = W.icon, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Icon(LuChevronDown, null, Modifier.padding(start = 2.dp).size(14.dp), tint = mute)
                            }
                            if (onTierChipClick == null) DropdownMenu(tierMenu, { tierMenu = false }) { tiers.forEach { t -> DropdownMenuItem({ Text(t.first) }, { onTier(t); tierMenu = false }) } }
                        }
                        Spacer(Modifier.width(2.dp))
                        Box { WebTool({ sheet = true }) { Icon(LuPlus, if (Lang.en) "Options" else "خيارات", tint = W.ink, modifier = Modifier.size(20.dp)) }
                            if (picked) Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(6.dp).clip(CircleShape).background(W.ink)) }
                    }
                }
                }
            }
        }
    if (showFullScreenCamera) {
        NajeFullScreenCamera(
            onCaptured = { uri, _ ->
                showFullScreenCamera = false
                onAttachUris?.invoke(listOf(uri)) ?: onAttach()
            },
            onOpenGallery = {
                showFullScreenCamera = false
                galLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showFullScreenCamera = false },
        )
    }
    if (linkDlg) BuildLinkDialog(onConfirm = { url ->
        val inj = if (Lang.en) "Draw from this reference URL and build a similar app: $url" else "استلهم واجهات وهيكل هذا الرابط وابنِ تطبيقاً مشابهاً: $url"
        onInput(if (input.isBlank()) inj else input.trimEnd() + "\n\n[رابط مرجعي للتصميم]: $url")
    }, onDismiss = { linkDlg = false })
    if (sheet) {
        val groups = buildList {
            add(MenuGroup(null, buildList {
                add(MenuRow(Icons.Outlined.Image, if (Lang.en) "Upload image" else "رفع صورة", if (Lang.en) "From the album" else "من الألبوم") {
                    sheet = false
                    galLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                add(MenuRow(Icons.Outlined.PhotoCamera, if (Lang.en) "Open the camera" else "فتح الكاميرا", if (Lang.en) "A photo from the camera" else "صورة من الكاميرا") {
                    sheet = false
                    openCamera()
                })
                add(MenuRow(LuPaperclip, if (Lang.en) "Attach a file" else "إرفاق ملف", if (Lang.en) "A document or media" else "مستند أو وسائط") {
                    sheet = false
                    onAttach()
                })
                if (najeComputer != null && menu.none { g -> g.rows.any { it.title == NajeComputerCopy.label } }) {
                    add(najeComputerMenuRow(najeComputer, ctx, onSendPrompt = onSendComputerPrompt))
                }
            }))
            if (modeRows && modes.size > 1) add(MenuGroup(if (Lang.en) "How should Naje work?" else "كيف بدك ناجي يشتغل؟", (autoMode?.let { a -> listOf(MenuRow(LuSparkles, "$a (الافتراضي)".let { if (Lang.en) "$a (default)" else it },
                if (Lang.en) "Naje picks plan, chat or run from your message" else "ناجي بيقرّر من رسالتك: خطة، محادثة، أو تنفيذ", on = mode == a) { onMode(a); sheet = false }) } ?: emptyList()) + modes.mapIndexed { k, m ->
                MenuRow(when (m) { tr(R.string.s_8fc75cd7) -> Icons.Outlined.Checklist; tr(R.string.s_7651effd) -> Icons.Outlined.PlayArrow; tr(R.string.s_f73ee1fe) -> Icons.Outlined.RateReview; else -> Icons.Outlined.ChatBubbleOutline },
                    m + if (k == 0 && autoMode == null) (if (Lang.en) " (default)" else " (الافتراضي)") else "", modeSub(m), on = m == mode) { onMode(m); sheet = false } }))
            addAll(menu.map { g -> g.copy(rows = g.rows.map { r -> r.copy(onClick = { sheet = false; r.onClick() }) }) })
        }
        AttachPopover(groups, note) { sheet = false }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ComposerSheet(groups: List<MenuGroup>, note: String?, dismiss: () -> Unit) {
    val sheetBg = if (IsDark) Color(0xFF212121) else Color(0xFFEAEBF0)
    val rowBg = if (IsDark) Color(0xFF2F2F2F) else Color(0xFFE0E1E7)
    ModalBottomSheet(dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = sheetBg, dragHandle = { NajeGrabber() }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            groups.forEach { g ->
                g.title?.let { Text(it, Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp), color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                g.rows.forEach { r ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(rowBg).border(if (r.on) 1.5.dp else 1.dp, if (r.on) Ink else Line, RoundedCornerShape(16.dp))
                        .clickable(onClick = r.onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(W.zinc100), contentAlignment = Alignment.Center) { Icon(r.icon, null, Modifier.size(18.dp), tint = W.ink) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title, color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            if (r.sub.isNotBlank()) Text(r.sub, color = W.muted, fontSize = 12.sp, maxLines = 2, lineHeight = 17.sp)
                        }
                        if (r.on) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = W.ink)
                    }
                }
            }
            note?.let { Text(it, Modifier.padding(start = 4.dp, top = 10.dp), color = W.icon, fontSize = 12.sp) }
        }
    }
}

/** A12 (229): website NajeImageAttachmentMenu — a compact 240dp card that opens just above the + button
 *  (.naje-attach-sheet: p-6, rounded-16, white / #121214, zinc border, soft shadow; rows min-h 44, rounded-12). */
@Composable fun AttachPopover(groups: List<MenuGroup>, note: String?, dismiss: () -> Unit) {
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val gap = with(dens) { 8.dp.roundToPx() }
    val provider = remember(gap) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                val x = (if (rtl) anchorBounds.right - popupContentSize.width - gap else anchorBounds.left + gap)
                    .coerceIn(gap, (windowSize.width - popupContentSize.width - gap).coerceAtLeast(gap))
                var y = anchorBounds.top - popupContentSize.height - gap
                if (y < gap) y = gap
                return androidx.compose.ui.unit.IntOffset(x, y)
            }
        }
    }
    val anim = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(160, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    androidx.compose.ui.window.Popup(popupPositionProvider = provider, onDismissRequest = dismiss, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
        Column(
            Modifier
                .graphicsLayer { alpha = anim.value; scaleX = .6f + .4f * anim.value; scaleY = .6f + .4f * anim.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f) }
                .width(240.dp)
                .heightIn(max = 460.dp)
                .then(if (IsDark) Modifier else Modifier.shadow(20.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x33000000), spotColor = Color(0x55000000)))
                .clip(RoundedCornerShape(16.dp))
                .background(if (IsDark) Color(0xFF212121) else Color.White)
                .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7), RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState())
                .padding(6.dp),
        ) {
            groups.forEachIndexed { gi, g ->
                if (gi > 0) Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(1.dp).background(if (IsDark) Color(0xFF3A3A3A) else Color(0xFFF4F4F5)))
                g.title?.let { Text(it, Modifier.padding(start = 10.dp, top = 6.dp, bottom = 4.dp), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                g.rows.forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (r.on) W.ink.copy(alpha = .06f) else Color.Transparent)
                            .clickable(onClick = r.onClick).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(r.icon, null, Modifier.size(18.dp), tint = W.ink)
                        Column(Modifier.weight(1f)) {
                            Text(r.title, color = W.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (r.sub.isNotBlank()) Text(r.sub, color = W.muted, fontSize = 11.sp, maxLines = 2, lineHeight = 15.sp)
                        }
                        if (r.on) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = W.ink)
                    }
                }
            }
            note?.let { Text(it, Modifier.padding(start = 10.dp, top = 6.dp, bottom = 4.dp), color = W.icon, fontSize = 11.sp) }
        }
    }
}

/** 230: bare build-stage labels from the server (buildStages STAGE_LABELS) read as a full step line. */
internal fun buildStageLine(raw: String): String {
    val t = raw.trim()
    return when (t.lowercase()) {
        "", "null", "app", "تطبيق", "plan_first", "execute", "brief", "file", "ui", "web", "apk", "aab" -> ""
        "خطة", "plan" -> if (Lang.en) "Preparing the build plan" else "تجهيز خطة البناء"
        else -> t
    }
}

@Composable
private fun WebTool(onClick: () -> Unit, icon: @Composable () -> Unit) {
    val dark = IsDark
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .then(if (dark) Modifier.background(Color(0xFF2F2F2F)).border(1.dp, Color(0xFF3A3A3A), CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { icon() }
}

@Composable fun Thinking() = NajeThinking(label = tr(R.string.s_19642046))

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun MessageView(m: Msg, busy: Boolean, onQuick: (String) -> Unit, onApprove: () -> Unit, onRegenerate: (() -> Unit)? = null, onEdit: (() -> Unit)? = null, onOpenVideo: (String) -> Unit = {}, onVersions: (() -> Unit)? = null, fav: Boolean? = null, onFav: () -> Unit = {}, voted: String? = null, onVote: (String) -> Unit = {}, cheaperKey: String? = null,
                onBranch: (() -> Unit)? = null, onSearch: (() -> Unit)? = null, balance: Double? = null, buildChrome: Boolean = false,
                blackBubble: Boolean = false,
                onRunSandbox: (() -> Unit)? = null, onRollbackSnapshot: ((String) -> Unit)? = null,
                isStreaming: Boolean = false, latest: Boolean = false, tapActions: Boolean = false) {
    val ctx = LocalContext.current; val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val topReq = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val scopeTop = rememberCoroutineScope()
    val activeBar = LocalActiveBubbleBar.current
    val isDark = IsDark
    if (m.role == "user") {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            if (m.media.size >= 2) ImageDeck(m.media, alignEnd = true, width = 220.dp)
            else m.media.firstOrNull()?.let { u -> var z by remember { mutableStateOf(false) }
                AsyncImage(imageModel(u), null, Modifier.padding(bottom = 6.dp).size(180.dp).tile(16.dp).background(Raised).clickable { z = true }, contentScale = ContentScale.Crop)
                if (z) DeckViewer(listOf(u), 0) { z = false } }
            m.attach.filterIndexed { i, _ -> m.media.isEmpty() || i >= m.media.size }.forEach { a -> Row(Modifier.padding(bottom = 6.dp).tile(12.dp).padding(10.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AttachFile, null, Modifier.size(14.dp), tint = Muted); Spacer(Modifier.width(6.dp)); Text(a.take(30), fontSize = 12.sp, color = Muted) } }
            Row(Modifier.fillMaxWidth().padding(start = 48.dp), horizontalArrangement = Arrangement.End) {
                // owner: soft grey (UserBubbleBg), not white; r16, 12×20 pad, 15/24.4 — no actions under it (edit/copy live in the long-press sheet).
                Text(m.text, Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(22.dp)).background(UserBubbleBg).padding(18.dp, 12.dp), color = Ink, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 24.4.sp, fontWeight = FontWeight.Normal, textDirection = androidx.compose.ui.text.style.TextDirection.Content)) }
            if (m.kind == "pending") {
                Row(Modifier.padding(top = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Schedule, null, Modifier.size(12.dp), tint = Muted)
                    Text(if (Lang.en) "Pending…" else "بانتظار الإرسال…", color = Muted, fontSize = 11.sp)
                }
                QueuedMessageInline(m.text)
            }
        }
        return
    }
    val useBlackBubble = blackBubble && m.kind != "error" && m.kind != "insufficient"
    val bubbleMod = when {
        useBlackBubble -> Modifier
            .padding(end = 24.dp)
            .widthIn(max = 340.dp)
            .clip(BlackBubbleShape)
            .background(BlackBubbleBg)
            .then(if (isDark) Modifier.border(1.dp, BlackBubbleDarkBorder, BlackBubbleShape) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp)
        buildChrome -> Modifier.padding(end = 28.dp).clip(RoundedCornerShape(16.dp)).background(Raised).padding(horizontal = 14.dp, vertical = 10.dp)
        else -> Modifier.fillMaxWidth()
    }
    // Build bug (229): no empty black blob — a reply with no text yet (or only a result card) draws no bubble.
    val bubbleEmpty = useBlackBubble && m.kind != "note" && m.memoryNotes.isEmpty() && parseUi(stripRepeatedWelcomeBack(m.text)).first.isBlank()
    Column(Modifier.fillMaxWidth().semantics { contentDescription = tr(R.string.s_766df3f4) }.bringIntoViewRequester(topReq), horizontalAlignment = Alignment.Start) {
        if (useBlackBubble && (m.thought.isNotBlank() || m.steps.isNotEmpty() || (busy && m.text.isBlank()))) {
            AgentThinkingIcon(
                section = if (buildChrome) "build" else "agent",
                running = busy && m.text.isBlank(),
                thought = m.thought,
                steps = m.steps,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Column(if (bubbleEmpty) Modifier else bubbleMod) {
            CompositionLocalProvider(
                LocalOnDarkBubble provides (useBlackBubble && !bubbleEmpty),
                LocalContentColor provides if (useBlackBubble && !bubbleEmpty) Color.White else Ink,
            ) {
        if (m.kind == "error") Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.errorContainer.copy(alpha = .35f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(m.text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (onRegenerate != null && !busy) TextButton(onRegenerate) { Text(tr(R.string.ct_retry_btn)) } }
        else if (m.kind == "insufficient") LimitReachedCard(Insufficient.parse(m.text) ?: Insufficient(0.0, 0.0, true, false, 0.0, null, null, m.text, m.text), cheaperKey = cheaperKey)
        else if (m.kind == "note") CompositionLocalProvider(LocalReply provides onQuick) { RichText(stripRepeatedWelcomeBack(m.text)) }
        else { if (hasTimeline(m) && !useBlackBubble) ThoughtTimeline(m, PreviewFlags.screen == "thinking-open")
            val ui = parseUi(stripRepeatedWelcomeBack(m.text)); if (ui.first.isNotBlank()) CompositionLocalProvider(LocalReply provides onQuick) { RichText(ui.first) }
            ui.second?.let { html ->
                CompositionLocalProvider(LocalOnDarkBubble provides false) {
                    // Website UiChatPanel (type ui): compact «تم بناء التطبيق» card that jumps to رؤية / ملفات.
                    if (buildChrome) BuildResultCard(MsgExtrasStore.buildResult(m.id)) else UiPreview(html)
                }
            }
            if (m.memoryNotes.isNotEmpty()) MemoryChips(m.memoryNotes) }
            }
        }
        // A7 (release 226): action bar lives UNDER the message, hidden until the bubble is tapped; the latest reply keeps it visible like the website.
        if (useBlackBubble && m.kind != "note" && m.text.isNotBlank() && !isStreaming) {
            BlackBubbleActionBar(
                visible = activeBar?.value == m.id || PreviewFlags.sub == "bar" || PreviewFlags.screen == "chatactions",
                copyText = m.text,
                voted = voted,
                onVote = onVote,
                onDismissBar = { activeBar?.value = null },
                inside = false,
                moreMenu = { more, dismissMore ->
                    MsgMoreMenu(
                        more,
                        dismissMore,
                        onBranch = onBranch,
                        onRetry = onRegenerate,
                        onSearch = onSearch,
                        cost = m.cost,
                        balance = balance,
                        tokensIn = m.tokIn,
                        tokensOut = m.tokOut,
                        fav = fav,
                        onFav = onFav,
                        extra = listOfNotNull(
                            onVersions?.let { v -> Triple(LuRefreshCw, tr(R.string.s_70c71ac7), v) },
                            onRunSandbox?.takeIf { !busy }?.let { run -> Triple(Icons.Outlined.PlayArrow, if (Lang.en) "Run in sandbox" else "شغّل بالصندوق الرملي", run) },
                        ),
                    )
                },
            )
        }
        // Owner spec (12/07): no quick-answer buttons under messages. Row kept disabled, not deleted, so Msg.quick callers still compile.
        if (false && m.quick.isNotEmpty()) Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState())) {
            m.quick.forEach { q -> SuggestionChip({ onQuick(q) }, { Text(q) }, Modifier.padding(end = 8.dp)) } }
        m.proposal?.takeIf { m.kind == "proposal" }?.let { ProposalCard(it, busy, onApprove, m.id) }
        m.proposal?.optJSONArray("questions")?.takeIf { m.kind == "clarify" }?.let { ClarifyCard(it, busy, onQuick, m.id, replyText = m.text) }
        if (m.steps.isNotEmpty() && !hasTimeline(m) && !useBlackBubble) StepList(m.steps)
        if (wantsReceipt(m, parseUi(m.text).second != null)) CostReceipt(m, PreviewFlags.screen == "receipt-open")
        ReplyCostAffordance(m, isStreaming)
        m.videoPrompt?.let { vp -> Button({ onOpenVideo(vp) }, Modifier.padding(top = 12.dp).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Outlined.Movie, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(tr(R.string.s_cff554aa)) } }
        val docData = MsgExtrasStore.documentData(m.id)
        val docSlides = docData?.optJSONArray("slides")
        if (docSlides != null && docSlides.length() > 0) {
            DeckPreview(
                title = docData.jsonStr("title").ifBlank { if (Lang.en) "Presentation" else "عرض تقديمي" },
                slides = docSlides,
                theme = docData.optJSONObject("theme"),
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        val computerUse = MsgExtrasStore.computerUse(m.id)
        val computerSessionId = MsgExtrasStore.computerSessionId(m.id)
        if (computerUse != null) {
            NajeComputerUseCard(computerUse, fallbackSessionId = computerSessionId)
        } else if (computerSessionId != null) {
            NajeComputerSessionCard(computerSessionId)
        }
        if (BotComputerUseFeed.enabled) BotComputerUseMessageExtras(m.id)
        val sbJson = MsgExtrasStore.sandboxResult(m.id) as? JSONObject
        if (sbJson != null) {
            val sb = parseDevSandboxResult(sbJson)
            val logs = sbJson.optString("logs").ifBlank { sbJson.optString("stderr").ifBlank { sbJson.optString("stdout") } }
            Column(
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (IsDark) Color(0xFF212121) else Color(0xFFF8FAFC))
                    .border(1.dp, if (sb.ok) Color(0x5510B981) else Color(0x55EF4444), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        if (sb.ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (sb.ok) Color(0xFF10B981) else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        if (sb.ok) (if (Lang.en) "Sandbox ready" else "الصندوق الرملي جاهز")
                        else (if (Lang.en) "Sandbox error" else "خطأ في الصندوق الرملي"),
                        color = W.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (logs.isNotBlank()) {
                    Text(
                        logs.take(1200),
                        color = Muted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        maxLines = 8,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (sb.previewUrl.startsWith("http")) {
                        Row(
                            Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(W.ink)
                                .clickable { BuildView.url = sb.previewUrl; BuildView.tab = "preview" }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(LuEye, null, Modifier.size(14.dp), tint = W.inverse)
                            Text(if (Lang.en) "Open preview" else "افتح المعاينة", color = W.inverse, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (onRunSandbox != null) {
                        Row(
                            Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (IsDark) Color(0xFF2F2F2F) else Color.White)
                                .border(1.dp, W.line, RoundedCornerShape(10.dp))
                                .clickable(enabled = !busy, onClick = onRunSandbox)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, Modifier.size(14.dp), tint = Color(0xFF10B981))
                            Text(if (Lang.en) "Run again" else "شغّل مرة ثانية", color = W.ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        val snapshotId = sbJson?.optString("snapshotId")?.takeIf { it.isNotBlank() }
            ?: docData?.optString("snapshotId")?.takeIf { it.isNotBlank() }
            ?: m.proposal?.optString("snapshotId")?.takeIf { it.isNotBlank() }
        if (snapshotId != null && onRollbackSnapshot != null) {
            TextButton({ onRollbackSnapshot(snapshotId) }, enabled = !busy, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Outlined.Undo, null, Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr(R.string.dv_rollback), fontSize = 12.sp)
            }
        }
        val imgs = m.media.filter { isImage(it) || it.startsWith("data:image") }
        if (imgs.size >= 2) { ImageDeck(imgs); m.media.filterNot { it in imgs }.forEach { MediaItem(it, voted, fav, onVote, onFav) } } else m.media.forEach { MediaItem(it, voted, fav, onVote, onFav) }
        // Visible-length check: raw m.text can hold extracted html/code, which showed a stray row.
        if (parseUi(stripRepeatedWelcomeBack(m.text)).first.length > 900) {
            TextButton({ scopeTop.launch { topReq.bringIntoView() } }, Modifier.padding(top = 4.dp)) {
                Text(if (Lang.en) "Back to top of this reply" else "ارجع لأعلى الرد", fontSize = 12.sp, color = Muted)
            }
        }
        val msgSearchSources = SearchSourcesStore.forMessage(m.id)
        if (!isStreaming && msgSearchSources.isNotEmpty()) {
            SearchSourcesFooterChip(sources = msgSearchSources)
        }
        // web MessageBubble action row: copy · up · down · volume · share · ⋮
        // For black-bubble chats (Build, Agent): NEVER shown inline/inside — appears BELOW only on bubble tap.
        val hasContentOrDoc = m.text.isNotBlank() || m.media.isNotEmpty() || docData != null || sbJson != null
        val canShowActions = hasContentOrDoc && !(busy && onRegenerate == null && m.text.isEmpty() && m.media.isEmpty() && docData == null && sbJson == null)
        val shareText = m.text.ifBlank { docData?.optString("title").orEmpty() }
        if (canShowActions && blackBubble) {
            // action bar renders inside the black bubble (item 17)
        } else if (canShowActions && (!tapActions || activeBar?.value == m.id || PreviewFlags.sub == "bar")) Box(Modifier.padding(top = 20.dp)) {
            var more by remember { mutableStateOf(PreviewFlags.screen == "msgmenu" || PreviewFlags.screen == "msgcost") }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            var copied by remember { mutableStateOf(false) }
            LaunchedEffect(copied) { if (copied) { kotlinx.coroutines.delay(1600); copied = false } }
            WIconBtn(if (copied) LuCheck else LuCopy, tr(R.string.s_eb32f766)) { clip.setText(androidx.compose.ui.text.AnnotatedString(shareText)); copied = true }
            run {
                WIconBtn(LuThumbsUp, tr(R.string.s_d5ac0dd2), active = voted == "up", tint = if (voted == "up") W.ink else W.icon) { onVote("up") }
                WIconBtn(LuThumbsDown, tr(R.string.s_d9fde492), active = voted == "down", tint = if (voted == "down") W.ink else W.icon) { onVote("down") } }
            val speaking = ReadAloud.current == m.id
            WIconBtn(if (speaking) LuSquare else LuVolume2, if (speaking) (if (Lang.en) "Stop reading" else "وقّف القراءة") else (if (Lang.en) "Read aloud" else "اقرأ بصوت"), active = speaking) { ReadAloud.toggle(ctx, m.id, shareText) }
            WIconBtn(LuShare2, tr(R.string.s_81a50c9d)) { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText), tr(R.string.s_81a50c9d))) }
            WIconBtn(LuEllipsisVertical, if (Lang.en) "More" else "المزيد", active = more) { more = true } }
            // Anchored under the row, aligned to its start (visual right in Arabic) like the web menu.
                MsgMoreMenu(more, { more = false }, onBranch = onBranch, onRetry = onRegenerate, onSearch = onSearch, cost = m.cost, balance = balance, tokensIn = m.tokIn, tokensOut = m.tokOut, fav = fav, onFav = onFav,
                    extra = listOfNotNull(
                        onVersions?.let { v -> Triple(LuRefreshCw, tr(R.string.s_70c71ac7), v) },
                        onRunSandbox?.takeIf { !busy }?.let { run -> Triple(Icons.Outlined.PlayArrow, if (Lang.en) "Run in sandbox" else "شغّل بالصندوق الرملي", run) },
                    ))
        }
    }
}
@Composable fun ActionIcon(i: androidx.compose.ui.graphics.vector.ImageVector, d: String, onClick: () -> Unit) =
    IconButton(onClick, Modifier.size(44.dp)) { Icon(i, d, Modifier.size(18.dp), tint = Ink.copy(alpha = .42f)) }

/** On-device read-aloud (Android TextToSpeech): nothing leaves the phone. One reply at a time; tap again to stop. */
object ReadAloud {
    var current by mutableStateOf<Long?>(null); private var tts: android.speech.tts.TextToSpeech? = null
    fun toggle(ctx: android.content.Context, id: Long, text: String) {
        if (current == id) { tts?.stop(); current = null; return }
        val plain = text.replace(Regex("```[\\s\\S]*?```"), " ").replace(Regex("[*_#`>|]"), " ").take(3900)
        fun go(t: android.speech.tts.TextToSpeech) { t.language = if (Lang.en) java.util.Locale.ENGLISH else java.util.Locale("ar"); current = id; t.speak(plain, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, id.toString()) }
        tts?.let { go(it); return }
        var t: android.speech.tts.TextToSpeech? = null
        t = android.speech.tts.TextToSpeech(ctx.applicationContext) { st -> if (st == android.speech.tts.TextToSpeech.SUCCESS) t?.let { e ->
            e.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(u: String?) {}
                override fun onDone(u: String?) { if (u != null && current.toString() == u) current = null }
                @Deprecated("Deprecated in Java") override fun onError(u: String?) { if (u != null && current.toString() == u) current = null } })
            tts = e; go(e) } }
    }
}

/** Per-message proposal decision so scrolling the thread can never re-arm the approve button. */
private val proposalDecisions = mutableStateMapOf<String, String>()

/** Stable key for a proposal card: server id first, then the message it belongs to. */
fun proposalKey(p: JSONObject, msgId: Long? = null): String =
    p.optString("id").ifBlank { p.optString("proposalId") }
        .ifBlank { msgId?.takeIf { it != 0L }?.toString().orEmpty() }
        .ifBlank { p.toString().hashCode().toString() }

@Composable
fun ProposalCard(p: JSONObject, busy: Boolean, onApprove: () -> Unit, msgId: Long? = null) {
    val key = remember(p, msgId) { proposalKey(p, msgId) }
    var state by remember(key) { mutableStateOf(proposalDecisions[key] ?: "open") }
    val steps = p.optJSONArray("steps"); val pts = p.optDouble("totalEstimatedPoints", 0.0)
    // Build auto-runs its plan (owner T8): the card is just the step list — no prices, no approve/decline.
    val auto = p.optBoolean("_auto")
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().chatCard(14.dp).padding(16.dp)) {
        Text(p.optString("missionTitle"), style = MaterialTheme.typography.titleMedium, color = Ink)
        for (i in 0 until (steps?.length() ?: 0)) { val s = steps?.optJSONObject(i) ?: continue
            // f14: each step's own price = the sum of its tools' server-computed estimatedPoints (agentPlanner.computeProposalPricing).
            val tools = s.optJSONArray("tools"); val stepPts = (0 until (tools?.length() ?: 0)).sumOf { tools!!.optJSONObject(it)?.optDouble("estimatedPoints", 0.0) ?: 0.0 }
            Row(Modifier.padding(top = 10.dp)) { Text("${i + 1}", color = Muted, modifier = Modifier.width(22.dp), style = MaterialTheme.typography.bodyMedium)
                Column(Modifier.weight(1f)) { Text(s.optString("title"), color = Ink, style = MaterialTheme.typography.bodyMedium)
                    s.optString("description").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 13.sp, lineHeight = 19.sp) } }
                if (false && stepPts > 0) Text(tr(R.string.s_b2b7a3a0, Insufficient.fmtPts(stepPts)), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp)) } }
        if (!auto) {
        NajeDivider(Modifier.padding(vertical = 14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f)) // owner T8: no price on the plan card
            when (state) {
                "open" -> { TextButton({ state = "declined"; proposalDecisions[key] = "declined" }, Modifier.heightIn(min = 48.dp)) { Text(tr(R.string.s_b4ebd2b7)) }
                    Button({ state = "approved"; proposalDecisions[key] = "approved"; onApprove() }, Modifier.heightIn(min = 48.dp), enabled = !busy, shape = RoundedCornerShape(10.dp)) { Text(tr(R.string.s_1e30465f)) } }
                "approved" -> Text(tr(R.string.s_2088d925), color = Accent, style = MaterialTheme.typography.bodyMedium)
                else -> Text(tr(R.string.s_d32deaea), color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        }
        // Metering v3: no balance on this screen (the live balance is in the side drawer only).
    }
}

/**
 * f12: the model's structured clarifying questions (agentPlanner ask_clarifying_question.questions), one at a time.
 * Chips (36dp, 12dp corners, picked = 1.5dp ink border), «اكتب شي ثاني», «كمّل بالافتراضي» (the model's own defaultOption).
 * The answers go back as one user message, so the planner sees them in the conversation like any reply.
 */
/** Only well-formed question objects; skips nulls/strings so one bad row can't crash the thread. */
fun clarifyItems(qs: JSONArray): List<JSONObject> = (0 until qs.length()).mapNotNull { qs.optJSONObject(it) }

/** Per-message clarify answers so scrolling away and back never re-opens the card. */
private val clarifyDone = mutableStateMapOf<Long, Boolean>()
private val clarifyStoredAnswers = mutableStateMapOf<Long, Map<Int, List<String>>>()

@Composable
fun ClarifyCard(qs: JSONArray, busy: Boolean, onSend: (String) -> Unit, msgId: Long? = null, replyText: String = "") {
    // A9 (229): the reply bubble already says the question — don't repeat it as the card's question title.
    fun norm(t: String) = t.replace(Regex("[\\s\\p{Punct}؟،]+"), " ").trim().lowercase()
    val replyNorm = remember(replyText) { norm(replyText) }
    fun dupOfReply(q: String) = replyNorm.isNotBlank() && norm(q).let { it.isNotBlank() && replyNorm.contains(it) }
    val qsKey = remember(qs) { qs.toString() }
    val items = remember(qsKey) { clarifyItems(qs) }
    if (items.isEmpty()) return
    val n = items.size
    var step by remember(msgId, qsKey) { mutableIntStateOf(0) }
    val answers = remember(msgId, qsKey) {
        mutableStateMapOf<Int, List<String>>().also { m ->
            msgId?.let { clarifyStoredAnswers[it]?.let { saved -> m.putAll(saved) } }
        }
    }
    var other by remember(msgId, qsKey) { mutableStateOf<String?>(null) }
    var done by remember(msgId, qsKey) { mutableStateOf(clarifyDone[msgId] == true || PreviewFlags.sub == "clarify-done") }
    // A fresh question gets a fresh custom-answer box.
    LaunchedEffect(step) { other = null }
    fun rememberAnswer(i: Int, v: List<String>) {
        answers[i] = v
        msgId?.let { clarifyStoredAnswers[it] = answers.toMap() }
    }
    fun opts(q: JSONObject) = q.optJSONArray("options")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
    fun default(q: JSONObject) = q.optString("defaultOption").takeIf { it.isNotBlank() && it != "null" }
    fun finish() {
        done = true
        msgId?.let { clarifyDone[it] = true }
        onSend(items.indices.joinToString("\n") { i -> "${items[i].optString("question")} ${answers[i]?.joinToString("، ") ?: default(items[i]) ?: if (Lang.en) "(your choice)" else "(على راحتك)"}" }) }
    Column(Modifier.padding(top = 4.dp).fillMaxWidth().chatCard(14.dp).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (Lang.en) "Let me get this right for you" else "خليني أحدد لك التنفيذ المناسب", color = Ink, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (n > 1 && !done) Text(if (Lang.en) "${(step + 1).coerceAtMost(n)} of $n" else "${(step + 1).coerceAtMost(n)} من $n", color = Muted, fontSize = 12.sp) }
        if (done) { items.forEachIndexed { i, q -> Text("${q.optString("question")} · ${answers[i]?.joinToString("، ") ?: default(q) ?: "—"}", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }; return@Column }
        androidx.compose.animation.AnimatedContent(step.coerceIn(0, n - 1), transitionSpec = {
            (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(200)) { if (targetState > initialState) -it else it } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200))) togetherWith
                (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(200)) { if (targetState > initialState) it else -it } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200))) }, label = "clarify") { i ->
            val q = items.getOrNull(i) ?: return@AnimatedContent
            val multi = q.optBoolean("multi"); val picked = answers[i].orEmpty()
            Column {
                if (!dupOfReply(q.optString("question"))) Text(q.optString("question"), color = Ink, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp))
                @OptIn(ExperimentalLayoutApi::class) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    opts(q).forEach { o -> val on = o in picked
                        Box(Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Ink else Field).border(1.dp, if (on) Ink else Line, RoundedCornerShape(12.dp))
                            .clickable(enabled = !busy) {
                                if (multi) rememberAnswer(i, if (on) picked - o else picked + o)
                                else { rememberAnswer(i, listOf(o)); if (i < n - 1) step = i + 1 else finish() } }
                            .semantics { selected = on }.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) { Text(o, color = if (on) Paper else Ink, fontSize = 14.sp) } }
                    Box(Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(12.dp)).background(Field).border(1.dp, Line, RoundedCornerShape(12.dp)).clickable(enabled = !busy) { other = "" }
                        .padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) { Text(if (Lang.en) "Something else" else "اكتب شي ثاني", color = Muted, fontSize = 14.sp) }
                }
                other?.let { t -> OutlinedTextField(t, { other = it }, Modifier.fillMaxWidth().padding(top = 10.dp), singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                    trailingIcon = { TextButton({ if (t.isNotBlank()) { rememberAnswer(i, listOf(t.trim())); other = null; if (i < n - 1) step = i + 1 else finish() } }) { Text(if (Lang.en) "OK" else "تمام") } }) }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (i > 0) TextButton({ step = i - 1 }) { Text(if (Lang.en) "Back" else "رجوع") }
                    Spacer(Modifier.weight(1f))
                    TextButton({ finish() }, enabled = !busy) { Text(if (Lang.en) "Continue with defaults" else "كمّل بالافتراضي") }
                    if (multi && picked.isNotEmpty()) Button({ if (i < n - 1) step = i + 1 else finish() }, enabled = !busy, shape = RoundedCornerShape(10.dp)) { Text(if (i < n - 1) (if (Lang.en) "Next" else "التالي") else (if (Lang.en) "Send" else "إرسال")) }
                }
            }
        }
    }
}

fun autoModeLabel() = if (Lang.en) "Auto" else "تلقائي"
@Deprecated("Mid-run intent is decided by Naje Lite (/v1/decide interrupt)") val stopWords = Regex("(?i)^\\s*(وقف|اوقف|أوقف|توقف|الغ|ألغ|إلغاء|stop|cancel|abort)")

/** Follow a server-side mission (autonoma_missions/{id}) until it ends: live steps, outputs, artifacts. Survives reconnects. */
suspend fun watchMission(id: String, onUpdate: (List<Step>, String?, String?, List<String>?) -> Unit) {
    var misses = 0
    while (true) {
        val d = runCatching { Backend.fsGet("autonoma_missions", id) }.getOrNull()
        if (d == null) { if (++misses > 40) return; kotlinx.coroutines.delay(4000); continue }; misses = 0
        val ws = d.optJSONArray("steps") ?: org.json.JSONArray()
        val steps = (0 until ws.length()).mapNotNull { i -> ws.optJSONObject(i)?.let { missionStepFromJson(it) } }
        val media = findMedia(d.opt("artifacts")).distinct()
        // Owner 11-20 (stale «الخطوة ٣ من ٣» row): Build missions are driven by the app; if that run died, the doc stays
        // "executing" forever. No write for 20 min = dead: settle it (all steps done → completed, else failed) and stop.
        if (!d.has("_id")) d.put("_id", id); settleStaleMission(d)
        when (d.optString("status")) {
            "completed" -> { onUpdate(steps, tr(R.string.s_45a65c35) + d.optString("title"), "result", media); return }
            "failed" -> { onUpdate(steps, tr(R.string.bg_failed, steps.count { it.status == "done" }, steps.size), "error", media); return }
            "paused", "needs_input" -> { onUpdate(steps, tr(R.string.bg_paused), "progress", media); return }
            "cancelled" -> { onUpdate(steps, tr(R.string.bg_cancelled), "progress", media); return }
            else -> onUpdate(steps, null, null, media)
        }
        kotlinx.coroutines.delay(2500)
    }
}

/** §E1 step timeline: 2dp hair connector, 10dp state dots, collapsed by default to «N خطوات ⌄». */
@Composable fun StepList(steps: List<Step>) {
    if (steps.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val ink = MaterialTheme.colorScheme.onSurface; val line = MaterialTheme.colorScheme.outlineVariant; val err = MaterialTheme.colorScheme.error
    Column(Modifier.padding(top = 14.dp).fillMaxWidth().animateContentSize(spring(.9f, 400f))) {
        Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable { expanded = !expanded }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (Lang.en) "${steps.size} steps" else "${steps.size} خطوات", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, Modifier.size(18.dp).padding(start = 2.dp), tint = Muted)
            Spacer(Modifier.weight(1f))
            TextButton({ StepsSheetState.open = steps }) { Text(if (Lang.en) "Steps" else "الخطوات", fontSize = 12.sp, color = Muted) } }
        AnimatedVisibility(expanded) {
            Column {
                steps.forEachIndexed { i, s -> var open by remember { mutableStateOf(false) }; val lastNode = i == steps.lastIndex
                    AppearIn(s.title) { Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(Modifier.width(22.dp).fillMaxHeight()) {
                            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                                val cx = size.width / 2; val cy = 19.dp.toPx()
                                if (i > 0) drawLine(line, androidx.compose.ui.geometry.Offset(cx, 0f), androidx.compose.ui.geometry.Offset(cx, cy - 6.dp.toPx()), 2.dp.toPx())
                                if (!lastNode) drawLine(line, androidx.compose.ui.geometry.Offset(cx, cy + 6.dp.toPx()), androidx.compose.ui.geometry.Offset(cx, size.height), 2.dp.toPx())
                                when (s.status) {
                                    "done" -> drawCircle(ink, 5.dp.toPx(), androidx.compose.ui.geometry.Offset(cx, cy))
                                    "failed" -> { val d = 4.dp.toPx(); drawLine(err, androidx.compose.ui.geometry.Offset(cx - d, cy - d), androidx.compose.ui.geometry.Offset(cx + d, cy + d), 1.6.dp.toPx()); drawLine(err, androidx.compose.ui.geometry.Offset(cx + d, cy - d), androidx.compose.ui.geometry.Offset(cx - d, cy + d), 1.6.dp.toPx()) }
                                    "running" -> {}
                                    else -> drawCircle(line, 5.dp.toPx(), androidx.compose.ui.geometry.Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx())) } }
                            if (s.status == "running") Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp)) { NajeThinking(16.dp) } }
                        Column(Modifier.weight(1f).padding(start = 10.dp, bottom = if (lastNode) 0.dp else 4.dp).clickable(enabled = s.output.isNotBlank()) { open = !open }.padding(vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TypedOnce(s.title, color = if (s.status == "pending") Muted else Ink, modifier = Modifier.weight(1f, false))
                                if (s.output.isNotBlank()) Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Muted, modifier = Modifier.padding(start = 4.dp).size(16.dp)) }
                            if (s.tools.isNotEmpty()) Text(s.tools.joinToString("  ·  "), color = Muted, fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                            AnimatedVisibility(open) { Text(s.output.take(1200), color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp)) } } } } }
            }
        }
    }
}

object StepsSheetState { var open by mutableStateOf<List<Step>?>(null) }
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun StepsSheet() {
    val steps = StepsSheetState.open ?: return
    ModalBottomSheet({ StepsSheetState.open = null }, containerColor = Bar) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
            Text(if (Lang.en) "Steps" else "الخطوات", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(bottom = 12.dp))
            steps.forEachIndexed { i, s ->
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                    Text("${i + 1}.", color = Muted, modifier = Modifier.width(28.dp))
                    Column { Text(s.title, color = Ink, fontWeight = FontWeight.SemiBold)
                        if (s.tools.isNotEmpty()) Text(s.tools.joinToString(" · "), color = Muted, fontSize = 12.sp)
                        if (s.output.isNotBlank()) Text(s.output.take(800), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) } } }
        }
    }
}

/** Text that types itself in the first time it appears (and stays still in screenshots). */
@Composable fun TypedOnce(text: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val still = LocalStill.current; var n by remember(text) { mutableIntStateOf(if (still) text.length else 0) }
    LaunchedEffect(text) { while (n < text.length) { n = minOf(text.length, n + 2); kotlinx.coroutines.delay(16) } }
    Text(text.take(n), color = color, style = MaterialTheme.typography.bodyMedium, modifier = modifier)
}

/** True for platform URLs that need the session token (DownloadManager could never fetch them). */
fun isProtectedServerUrl(u: String): Boolean {
    val s = u.trim()
    if (s.isBlank()) return false
    if (s.startsWith("data:") || s.startsWith("blob:") || s.startsWith("file://") || s.startsWith("preview:")) return false
    return s.startsWith(BuildConfig.API_BASE) || s.startsWith("/api/") || s.startsWith("/v1/")
}

/** Path (+query) form of a platform URL for Backend.downloadGet. */
fun serverPathOf(url: String): String? {
    val s = url.trim()
    if (s.startsWith(BuildConfig.API_BASE)) return s.removePrefix(BuildConfig.API_BASE).takeIf { it.startsWith("/") }
    if (s.startsWith("/api/") || s.startsWith("/v1/")) return s
    return null
}

/** Decode a data: URL straight into Downloads (DownloadManager only speaks http/https). */
fun saveDataUrlToDownloads(ctx: Context, url: String, name: String) {
    val ok = runCatching {
        val mime = url.substringAfter("data:", "").substringBefore(",", "").substringBefore(";").trim()
        val ext = when {
            mime.contains("png") -> "png"; mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            mime.contains("webp") -> "webp"; mime.contains("gif") -> "gif"; mime.contains("pdf") -> "pdf"
            mime.contains("mp4") -> "mp4"; mime.contains("mp3") -> "mp3"; mime.contains("wav") -> "wav"
            else -> "bin"
        }
        val safe = sanitizeArtifactFileName(name.substringBefore('.').ifBlank { "naje-file" } + ".$ext", "naje-file.$ext")
        val bytes = android.util.Base64.decode(url.substringAfter(",", ""), android.util.Base64.DEFAULT)
        if (bytes.isEmpty()) error("empty")
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, safe)
                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
            }
            val u = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)!!
            ctx.contentResolver.openOutputStream(u)!!.use { it.write(bytes) }
            cv.clear(); cv.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
            ctx.contentResolver.update(u, cv, null, null)
        } else {
            java.io.File(ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), safe).writeBytes(bytes)
        }
    }.isSuccess
    android.widget.Toast.makeText(ctx, if (ok) (if (Lang.en) "Saved to Downloads" else "انحفظ في التنزيلات") else (if (Lang.en) "Couldn't save the file" else "ما قدرنا نحفظ الملف"), android.widget.Toast.LENGTH_SHORT).show()
}

/** Content Uri for a file:// media URL, or null outside the FileProvider roots. Never throws. */
fun fileUriForShare(ctx: Context, normUrl: String): Uri? = runCatching {
    val path = Uri.parse(normUrl).path?.takeIf { it.isNotBlank() } ?: return null
    androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", java.io.File(path))
}.getOrNull()

fun openExternal(ctx: Context, uri: Uri) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }.onFailure {
        android.widget.Toast.makeText(ctx, if (Lang.en) "No app can open this file" else "لا يوجد تطبيق لفتح هذا الملف", android.widget.Toast.LENGTH_SHORT).show()
    }
}

fun download(ctx: Context, url: String) {
    val rawName = mediaNameOf(url).substringBefore('#').ifBlank { "naje-file" }
    val name = sanitizeArtifactFileName(rawName, "naje-file")
    if (url.startsWith("data:")) { saveDataUrlToDownloads(ctx, url, name); return }
    val path = serverPathOf(normalizeMediaUrl(url))
    if (path != null) { downloadNajeServerFile(ctx, path, name); return }
    runCatching {
        val r = DownloadManager.Request(Uri.parse(url)).setTitle(name).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Naje/$name")
        (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(r)
    }.onSuccess {
        android.widget.Toast.makeText(ctx, tr(R.string.s_e34f9a42, name), android.widget.Toast.LENGTH_SHORT).show()
    }.onFailure {
        android.widget.Toast.makeText(ctx, userFacingError(it), android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** Token-gated Naje server file (/v1/files, /api/media...): fetch in-app with the signed-in session, then hand it
 *  to Downloads. Works after a stored signed link expired (the server lets the owner's session through), which a
 *  plain DownloadManager request cannot do. BUG31: old motion/brand video downloads failed with 404. */
fun downloadNajeServerFile(ctx: Context, path: String, name: String) {
    run {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val dir = java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }
                    val tmp = resolveSafeFile(dir, name)
                    Backend.downloadGet(path, tmp)
                    tmp
                }
            }
            saved.onSuccess { saveToDownloads(ctx, "file://" + it.path) }.onFailure { e ->
                e.rethrowIfJobCancelled()
                android.widget.Toast.makeText(ctx, userFacingError(e), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

}
fun isImage(u: String): Boolean {
    if (u.isBlank()) return false
    if (u.startsWith("data:image/")) return true
    if (isVideoUrl(u) || isAudioUrl(u) || isDocUrl(u)) return false
    return Regex("(?i)\\.(png|jpe?g|webp|gif)(\\?|$)").containsMatchIn(u) || u.contains("/api/media") || u.contains("/v1/files/")
}

fun parseAspectRatio(raw: String?): Float {
    val s = raw?.trim().orEmpty()
    val parts = s.split(":", "/", "x", "×")
    if (parts.size == 2) {
        val w = parts[0].trim().toFloatOrNull()
        val h = parts[1].trim().toFloatOrNull()
        if (w != null && h != null && w.isFinite() && h.isFinite() && w > 0f && h > 0f) {
            return (w / h).coerceIn(0.45f, 2.2f)
        }
    }
    return 1f
}

@Composable
fun MediaItem(url: String, voted: String? = null, fav: Boolean? = null, onVote: ((String) -> Unit)? = null, onFav: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val normUrl = remember(url) { normalizeMediaUrl(url) }
    if (normUrl.isBlank()) return
    if (isDocUrl(normUrl) && !isImage(normUrl)) {
        val docName = mediaNameOf(normUrl).take(60)
        Column(Modifier.padding(top = 10.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (normUrl.startsWith("file://")) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, Line, RoundedCornerShape(14.dp)).clickable { Viewer.open(normUrl, docName) }) {
                    LocalFilePreview(normUrl)
                }
            }
            FileCard(normUrl, docName)
        }
        return
    }
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().chatCard(14.dp)) {
        var zoom by remember { mutableStateOf(false) }
        if (isImage(normUrl)) {
            var failed by remember(normUrl) { mutableStateOf(false) }; var tick by remember(normUrl) { mutableIntStateOf(0) }
            var measured by remember(normUrl) { mutableStateOf(MsgExtrasStore.mediaAspect(normUrl)) }
            val ratio = (measured ?: 1f).coerceIn(0.45f, 2.2f)
            if (failed) Box(Modifier.fillMaxWidth().height(180.dp).background(Field).clickable { failed = false; tick++ }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Refresh, if (Lang.en) "Retry" else "أعد المحاولة", tint = Muted, modifier = Modifier.size(28.dp))
                    Text(if (Lang.en) "Couldn't load — tap to retry" else "ما تحمّلت — اضغط لإعادة المحاولة", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
            } else key(tick) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .then(if (ratio < 0.85f) Modifier.widthIn(max = 320.dp) else Modifier)
                        .heightIn(min = 140.dp, max = 420.dp)
                        .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 0.85f)
                        .background(Raised)
                        .clickable { zoom = true },
                ) {
                    coil.compose.SubcomposeAsyncImage(
                        model = imageModel(normUrl, px = 1080),
                        contentDescription = tr(R.string.s_fada903d),
                        modifier = Modifier.fillMaxSize().inkWipe(normUrl),
                        contentScale = ContentScale.Crop,
                        loading = {
                            Box(Modifier.fillMaxSize().background(Raised), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = Muted)
                            }
                        },
                        onSuccess = { s ->
                            val d = s.painter.intrinsicSize
                            if (d.width.isFinite() && d.height.isFinite() && d.width > 0f && d.height > 0f) {
                                val r = (d.width / d.height).coerceIn(0.45f, 2.2f)
                                measured = r
                                MsgExtrasStore.setMediaAspect(normUrl, r)
                            }
                        },
                        onError = { failed = true },
                    )
                }
            }
        }
        if (zoom) ZoomDialog(normUrl, { zoom = false }, onVote, voted, fav, onFav)
        val edit = LocalImageEdit.current; var paint by remember { mutableStateOf(PreviewFlags.screen == "inpaint") }
        if (edit != null && isImage(normUrl)) Row(Modifier.padding(start = 8.dp, top = 4.dp)) {
            // ANDROID-UI-1206 (#11): edit and brush under an image are icons only (no text), like copy / download / like.
            IconButton({ edit(normUrl, null) }, Modifier.size(40.dp)) { Icon(Icons.Outlined.Edit, tr(R.string.s_b453ea20), Modifier.size(18.dp)) }
            IconButton({ paint = true }, Modifier.size(40.dp)) { Icon(Icons.Outlined.Brush, tr(R.string.s_5ecc1faf), Modifier.size(18.dp)) } }
        if (paint && edit != null) InpaintDialog(normUrl, { m -> paint = false; edit(normUrl, m) }) { paint = false }
        if (isVideoUrl(normUrl)) { InlineVideo(normUrl); TextButton({ Viewer.open(normUrl) }) { Icon(Icons.Outlined.Fullscreen, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(if (Lang.en) "Full screen" else "ملء الشاشة") } } else if (isAudioUrl(normUrl)) InlineAudio(normUrl)
        else if (normUrl.startsWith("file://") && !isImage(normUrl)) LocalFilePreview(normUrl)
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(fileIcon(normUrl), null, tint = Muted, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) { Text(mediaNameOf(normUrl).take(40), color = Ink, fontSize = 13.sp, maxLines = 1)
                fileMeta(normUrl).takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 11.sp) } }
            if (normUrl.startsWith("file://")) {
                fun shareUri(): Uri? = fileUriForShare(ctx, normUrl).also { u ->
                    if (u == null) android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't open this file" else "تعذّر فتح هذا الملف", android.widget.Toast.LENGTH_SHORT).show()
                }
                IconButton({ shareUri()?.let { u -> runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }.onFailure {
                    android.widget.Toast.makeText(ctx, if (Lang.en) "No app can open this file" else "لا يوجد تطبيق لفتح هذا الملف", android.widget.Toast.LENGTH_SHORT).show() } } }) { Icon(Icons.Outlined.OpenInNew, tr(R.string.s_b42b9ec2)) }
                IconButton({ saveToDownloads(ctx, normUrl) }) { Icon(Icons.Outlined.Download, tr(R.string.s_99dae68e)) }
                IconButton({ shareUri()?.let { u -> runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("*/*").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), tr(R.string.s_81a50c9d))) }.onFailure {
                    android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't share this file" else "تعذّرت مشاركة هذا الملف", android.widget.Toast.LENGTH_SHORT).show() } } }) { Icon(Icons.Outlined.Share, tr(R.string.s_81a50c9d)) } }
            else { IconButton({ openExternal(ctx, Uri.parse(normUrl)) }) { Icon(Icons.Outlined.OpenInNew, tr(R.string.s_b42b9ec2)) }
            IconButton({ download(ctx, normUrl) }) { Icon(Icons.Outlined.Download, tr(R.string.s_99dae68e)) } }
        }
    }
}
fun fileIcon(u: String) = when {
    isImage(u) -> Icons.Outlined.Image; u.contains(".pdf") -> Icons.Outlined.PictureAsPdf
    Regex("(?i)\\.(mp4|webm)|video").containsMatchIn(u) -> Icons.Outlined.Movie; Regex("(?i)\\.(mp3|wav)").containsMatchIn(u) -> Icons.Outlined.Audiotrack
    else -> Icons.Outlined.InsertDriveFile }

/** web NajeCv extras: target country (lib/cvStudio COUNTRIES), job match, cover letter, Word/PDF export request, import via attach. */
val CV_COUNTRIES get() = listOf("SA" to tr(R.string.s_79af5b4d), "AE" to tr(R.string.s_28622d65), "QA" to tr(R.string.s_378d5379), "KW" to tr(R.string.s_e4b24166), "BH" to tr(R.string.s_0601dfbc), "OM" to tr(R.string.s_93bf0692), "EG" to tr(R.string.s_8df90dec), "JO" to tr(R.string.s_5fbe37b5), "INTL" to tr(R.string.s_3b0c3f39))
@Composable fun CvBar(busy: Boolean, send: (String) -> Unit) {
    var country by remember { mutableStateOf("SA") }; var job by remember { mutableStateOf(false) }; var jd by remember { mutableStateOf("") }
    val cn = CV_COUNTRIES.first { it.first == country }.second
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CV_COUNTRIES.forEach { (id, ar) -> FilterChip(id == country, { country = id }, { Text(ar, fontSize = 12.sp) }) } }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip({ job = !job }, { Text(tr(R.string.s_c90f838a)) }, enabled = !busy)
            AssistChip({ send(tr(R.string.s_b808592c, cn)) }, { Text(tr(R.string.s_a94b1acd)) }, enabled = !busy)
            AssistChip({ send(tr(R.string.s_dceca0d6, cn)) }, { Text(tr(R.string.s_d160e29a)) }, enabled = !busy) }
        if (job) Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(jd, { jd = it }, Modifier.weight(1f), label = { Text(tr(R.string.s_50c5ba31)) }, maxLines = 4, shape = RoundedCornerShape(12.dp))
            TextButton({ send(tr(R.string.s_e3c65093, cn, jd)); jd = ""; job = false }, enabled = jd.isNotBlank() && !busy) { Text(tr(R.string.s_82acae2e)) } }
    }
}

/** (sourceUrl, maskBase64Png?) → arms an image edit in the chat composer (web Chat.tsx editingMessageId / inpaint). */
val LocalImageEdit = compositionLocalOf<((String, String?) -> Unit)?> { null }

/** Aspect-preserving inpaint target: longest side capped at [maxSide]. Null when nothing is measurable. */
fun inpaintTargetSize(rawW: Float, rawH: Float, maxSide: Float = 2048f): Pair<Int, Int>? {
    if (!rawW.isFinite() || !rawH.isFinite() || rawW <= 0f || rawH <= 0f) return null
    val scale = minOf(1f, maxSide / maxOf(rawW, rawH))
    return (rawW * scale).roundToInt().coerceIn(1, 2048) to (rawH * scale).roundToInt().coerceIn(1, 2048)
}

/** web NajeImageInpainter: brush over the area to change; mask = white strokes on black, PNG base64, image resolution. */
@Composable fun InpaintDialog(url: String, apply: (String) -> Unit, dismiss: () -> Unit) = androidx.compose.ui.window.Dialog(dismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
    val strokes = remember { mutableStateListOf<MutableList<androidx.compose.ui.geometry.Offset>>() }
    var box by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }; var intrinsic by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Unspecified) }
    var brush by remember { mutableFloatStateOf(36f) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var working by remember { mutableStateOf(false) }
    fun imgRect(): androidx.compose.ui.geometry.Rect { if (intrinsic == androidx.compose.ui.geometry.Size.Unspecified || box.width == 0 || !intrinsic.width.isFinite() || !intrinsic.height.isFinite() || intrinsic.width <= 0f || intrinsic.height <= 0f) return androidx.compose.ui.geometry.Rect(0f, 0f, box.width.toFloat(), box.height.toFloat())
        val sc = minOf(box.width / intrinsic.width, box.height / intrinsic.height); val w = intrinsic.width * sc; val h = intrinsic.height * sc
        return androidx.compose.ui.geometry.Rect((box.width - w) / 2, (box.height - h) / 2, (box.width + w) / 2, (box.height + h) / 2) }
    Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(dismiss) { Icon(Icons.Outlined.Close, tr(R.string.s_9932cca0), tint = androidx.compose.ui.graphics.Color.White) }
            Text(tr(R.string.s_d1f72b91), color = androidx.compose.ui.graphics.Color.White, modifier = Modifier.weight(1f))
            IconButton({ if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) { Icon(Icons.Outlined.Undo, tr(R.string.s_32d990bf), tint = androidx.compose.ui.graphics.Color.White) } }
        Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { box = it }) {
            AsyncImage(model = imageModel(url), contentDescription = tr(R.string.s_59df4772), modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit, onSuccess = { intrinsic = it.painter.intrinsicSize })
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectDragGestures(onDragStart = { strokes.add(mutableStateListOf(it)) }) { ch, _ -> strokes.lastOrNull()?.add(ch.position) } }) {
                strokes.forEach { st -> for (i in 1 until st.size) drawLine(androidx.compose.ui.graphics.Color(0x99EF4444), st[i - 1], st[i], brush, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    if (st.size == 1) drawCircle(androidx.compose.ui.graphics.Color(0x99EF4444), brush / 2, st[0]) } }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr(R.string.s_f3a00453), color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp); Slider(brush, { brush = it }, Modifier.weight(1f).padding(horizontal = 12.dp), valueRange = 12f..96f, colors = SliderDefaults.colors(thumbColor = androidx.compose.ui.graphics.Color.White, activeTrackColor = androidx.compose.ui.graphics.Color.White, inactiveTrackColor = androidx.compose.ui.graphics.Color(0x55FFFFFF)))
            Button({
                val r = imgRect()
                if (r.width <= 0f || r.height <= 0f) {
                    android.widget.Toast.makeText(ctx, if (Lang.en) "Image isn't ready yet" else "الصورة لسّا ما جهزت", android.widget.Toast.LENGTH_SHORT).show()
                    return@Button
                }
                val rawW = if (intrinsic.isSpecified) intrinsic.width else r.width
                val rawH = if (intrinsic.isSpecified) intrinsic.height else r.height
                val size = inpaintTargetSize(rawW, rawH)
                if (size == null) {
                    android.widget.Toast.makeText(ctx, if (Lang.en) "Image isn't ready yet" else "الصورة لسّا ما جهزت", android.widget.Toast.LENGTH_SHORT).show()
                    return@Button
                }
                val (iw, ih) = size
                val snap = strokes.map { it.toList() }; val bw = brush
                working = true
                scope.launch {
                    val b64 = withContext(Dispatchers.Default) {
                        val bmp = android.graphics.Bitmap.createBitmap(iw, ih, android.graphics.Bitmap.Config.ARGB_8888)
                        try {
                            val c = android.graphics.Canvas(bmp); c.drawColor(android.graphics.Color.BLACK)
                            val k = iw / r.width
                            val p = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; strokeWidth = bw * k; strokeCap = android.graphics.Paint.Cap.ROUND; isAntiAlias = false; style = android.graphics.Paint.Style.STROKE }
                            snap.forEach { st -> val pts = st.map { ((it.x - r.left) * k) to ((it.y - r.top) * k) }; if (pts.size == 1) c.drawCircle(pts[0].first, pts[0].second, bw * k / 2, android.graphics.Paint(p).apply { style = android.graphics.Paint.Style.FILL })
                                for (i in 1 until pts.size) c.drawLine(pts[i - 1].first, pts[i - 1].second, pts[i].first, pts[i].second, p) }
                            val out = java.io.ByteArrayOutputStream(); bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                            android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                        } finally {
                            bmp.recycle()
                        }
                    }
                    working = false
                    if (b64.isNotBlank()) apply(b64)
                    else android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't build the mask" else "ما قدرنا نجهّز القناع", android.widget.Toast.LENGTH_SHORT).show()
                }
            }, enabled = strokes.isNotEmpty() && !working, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.White, contentColor = androidx.compose.ui.graphics.Color.Black, disabledContainerColor = androidx.compose.ui.graphics.Color(0x33FFFFFF), disabledContentColor = androidx.compose.ui.graphics.Color(0x99FFFFFF))) { Text(tr(R.string.s_97ac1be9)) } }
    }
}

/** web parseUiMessage: fenced ```html block or raw <!DOCTYPE html>/<html> → (chatText, html) */
fun parseUi(content: String): Pair<String, String?> {
    val t = content.trim()
    Regex("```html?\\s*([\\s\\S]*?)(?:```|$)", RegexOption.IGNORE_CASE).find(t)?.let {
        val h = it.groupValues[1].trim()
        if (h.isNotEmpty()) {
            val before = t.substring(0, it.range.first).trim()
            val after = t.substring(minOf(t.length, it.range.last + 1)).trim()
            val text = listOf(before, after).filter { s -> s.isNotBlank() }.joinToString("\n\n")
            return text to h
        }
    }
    // A raw document inside another fence (```naje-stage …) is that block's body, not a UI page (v7: stages render in ReplyStage).
    Regex("(<!DOCTYPE\\s+html[\\s\\S]*|<html[\\s\\S]*)", RegexOption.IGNORE_CASE).find(t)?.takeIf { m -> Regex("```").findAll(t.substring(0, m.range.first)).count() % 2 == 0 }?.let { return t.substring(0, it.range.first).trim() to it.value }
    return t to null
}

/** web Chat.tsx thought toggle */
@Composable fun ThoughtBlock(t: String) { var open by remember { mutableStateOf(false) }
    Column(Modifier.padding(bottom = 8.dp)) {
        Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable { open = !open }.heightIn(min = 48.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Psychology, null, Modifier.size(16.dp), tint = Muted); Spacer(Modifier.width(6.dp)); Text(if (open) tr(R.string.s_890a275c) else tr(R.string.s_8405b825), color = Muted, fontSize = 13.sp)
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, Modifier.size(16.dp), tint = Muted) }
        AnimatedVisibility(open) { Text(t, color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 12.dp, top = 4.dp).border(width = 0.dp, color = Line).padding(start = 8.dp)) } } }

/** Preserve real server build error messages (scrubbing vendor/model names only) instead of hiding them behind generic fallbacks. */
internal fun realBuildServerError(e: Throwable): String {
    val raw = brand(((e as? ApiError)?.message ?: e.message).orEmpty().trim())
    if (raw.isNotBlank() && !raw.startsWith("{") && !raw.startsWith("[") && !raw.startsWith("<") &&
        !raw.contains("<html", ignoreCase = true) && !raw.contains("<!doctype", ignoreCase = true)) {
        return raw.take(400)
    }
    return humanError(e)
}

/** Website UiChatPanel post-build card: «تم بناء التطبيق وتحديثه» with buttons that switch the header pill to رؤية / ملفات. */
@Composable fun BuildResultCard(summary: BuildTurnSummary? = null) {
    // UiChatPanel.tsx: p-3 rounded-2xl bg-zinc-50 dark:bg-[#131620] border zinc-200/80 dark:zinc-800/90 max-w-md
    Column(Modifier.padding(top = 10.dp).widthIn(max = 448.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFFFAFAFA))
        .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xCCE4E4E7), RoundedCornerShape(16.dp))
        .padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(LuCheck, null, Modifier.size(16.dp), tint = Color(0xFF10B981))
            Spacer(Modifier.width(6.dp))
            val title = when {
                summary != null && summary.filesChanged > 0 -> {
                    val fTxt = if (Lang.en) {
                        if (summary.filesChanged == 1) "1 file" else "${summary.filesChanged} files"
                    } else {
                        if (summary.filesChanged == 1) "ملف واحد" else "${summary.filesChanged} ملفات"
                    }
                    val vTxt = if (summary.version > 0) " · v${summary.version}" else ""
                    if (Lang.en) "Updated ($fTxt$vTxt)" else "تم التحديث ($fTxt$vTxt)"
                }
                else -> if (Lang.en) "App built and updated" else "تم بناء التطبيق وتحديثه"
            }
            Text(title, color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .5f)))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(12.dp)).background(W.ink).clickable { BuildView.tab = "preview" },
                contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(LuEye, null, Modifier.size(14.dp), tint = W.inverse); Spacer(Modifier.width(6.dp))
                    Text(if (Lang.en) "Live preview" else "معاينة حية (رؤية)", color = W.inverse, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(12.dp))
                .background(if (IsDark) Color(0xFF2F2F2F) else Color(0xCCE4E4E7)).clickable { BuildView.tab = "code" },
                contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val codeFg = if (IsDark) Color(0xFFE4E4E7) else Color(0xFF27272A)
                    Icon(LuCode2, null, Modifier.size(14.dp), tint = codeFg); Spacer(Modifier.width(6.dp))
                    Text(if (Lang.en) "Code files" else "شجرة ملفات الكود", color = codeFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** web UI chat: preview / code tabs, full-screen preview (non-Build / legacy) */
@Composable fun UiPreview(html: String) {
    var tab by remember { mutableStateOf("preview") }; var full by remember { mutableStateOf(false) }; val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().chatCard(14.dp)) {
        Row(Modifier.fillMaxWidth().background(Raised).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("preview" to tr(R.string.s_d9d31308), "code" to tr(R.string.s_1f41be38)).forEach { (id, l) -> TextButton({ tab = id }) { Text(l, color = if (tab == id) Ink else Muted) } }
            Spacer(Modifier.weight(1f)); Text(tr(R.string.s_8e6c7fe5, html.lines().size), color = Muted, fontSize = 12.sp)
            IconButton({ clip.setText(androidx.compose.ui.text.AnnotatedString(html)) }) { Icon(Icons.Outlined.ContentCopy, tr(R.string.s_145f4bf0), Modifier.size(18.dp), tint = Muted) }
            IconButton({ full = true }) { Icon(Icons.Outlined.OpenInFull, tr(R.string.s_5a5cbecd), Modifier.size(18.dp), tint = Muted) } }
        if (tab == "preview") HtmlView(html, Modifier.fillMaxWidth().height(420.dp))
        else androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            Text(html.take(20000), Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.sp, color = Ink) }
    }
    if (full) androidx.compose.ui.window.Dialog({ full = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Bar).systemBarsPadding()) { Row { IconButton({ full = false }) { Icon(Icons.Outlined.Close, tr(R.string.s_9932cca0)) } }; HtmlView(html, Modifier.fillMaxSize()) } }
}
/** Unique opaque origin per preview so localStorage/IndexedDB can never leak across projects. */
fun htmlPreviewOrigin(html: String): String =
    "https://p-${html.hashCode().toUInt().toString(36)}.naje.invalid/"

/** True when a WebView sub-request must be dropped: non-https schemes, the cleartext web, LAN/loopback. */
fun htmlRequestBlocked(scheme: String?, host: String?): Boolean {
    if (scheme == null) return true
    if (scheme == "data" || scheme == "blob" || scheme == "about") return false
    if (scheme != "https") return true
    val h = (host ?: return true).lowercase().trim().removePrefix("[").removeSuffix("]")
    if (h == "naje.invalid" || h.endsWith(".naje.invalid")) return false
    if (h == "localhost" || h == "0.0.0.0" || h == "::" || h == "::1" || h == "::ffff:127.0.0.1") return true
    if (h.startsWith("127.") || h.startsWith("10.") || h.startsWith("192.168.") || h.startsWith("169.254.")) return true
    if (h.startsWith("172.")) {
        val second = h.split(".").getOrNull(1)?.toIntOrNull()
        if (second != null && second in 16..31) return true
    }
    if (h.startsWith("::ffff:")) {
        val v4 = h.removePrefix("::ffff:")
        if (v4.startsWith("127.") || v4.startsWith("10.") || v4.startsWith("192.168.") || v4.startsWith("169.254.")) return true
    }
    return false
}

@android.annotation.SuppressLint("SetJavaScriptEnabled")
@Composable fun HtmlView(
    html: String,
    modifier: Modifier,
    viewportWidthPx: Int = 0,
    frameWidthPx: Int = 0,
    trackActiveWebView: Boolean = false,
) {
    // epoch recreates the view after the renderer process dies (onRenderProcessGone must return true or the app is killed).
    var epoch by remember { mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current.density.coerceAtLeast(1f)
    val preparedHtml = remember(html, viewportWidthPx, frameWidthPx, density) {
        if (viewportWidthPx > 0) {
            val frameDp = if (frameWidthPx > 0) frameWidthPx / density else viewportWidthPx.toFloat()
            applyHtmlViewport(html, viewportWidthPx, (frameDp / viewportWidthPx.toFloat()).coerceIn(0.15f, 2.0f))
        } else html
    }
    val renderKey = "$viewportWidthPx|$frameWidthPx|${preparedHtml.hashCode()}|${preparedHtml.length}"
    val vpState = remember { intArrayOf(viewportWidthPx, frameWidthPx) }
    vpState[0] = viewportWidthPx; vpState[1] = frameWidthPx
    key(epoch) {
        androidx.compose.ui.viewinterop.AndroidView(factory = { c -> android.webkit.WebView(c).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = viewportWidthPx > 0
            settings.loadWithOverviewMode = viewportWidthPx > 0
            settings.builtInZoomControls = viewportWidthPx > 0
            settings.displayZoomControls = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.safeBrowsingEnabled = true
            @Suppress("DEPRECATION") settings.allowUniversalAccessFromFileURLs = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : android.webkit.WebViewClient() {
                override fun shouldOverrideUrlLoading(v: android.webkit.WebView?, r: android.webkit.WebResourceRequest?) = true
                override fun onPageFinished(v: android.webkit.WebView?, finishedUrl: String?) {
                    super.onPageFinished(v, finishedUrl)
                    if (v != null && vpState[0] > 0) applyWebViewViewport(v, vpState[0], vpState[1])
                }
                override fun shouldInterceptRequest(v: android.webkit.WebView?, r: android.webkit.WebResourceRequest?): android.webkit.WebResourceResponse? {
                    val u = r?.url ?: return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                    if (htmlRequestBlocked(u.scheme, u.host)) return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                    return null
                }
                override fun onRenderProcessGone(view: android.webkit.WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                    if (BuildView.web === view) BuildView.web = null
                    (view.parent as? android.view.ViewGroup)?.removeView(view)
                    view.destroy()
                    android.os.Handler(android.os.Looper.getMainLooper()).post { epoch++ }
                    return true
                }
            }
            if (viewportWidthPx > 0) applyWebViewViewport(this, viewportWidthPx, frameWidthPx)
            if (trackActiveWebView) BuildView.web = this
            tag = renderKey
            loadDataWithBaseURL(htmlPreviewOrigin(preparedHtml), preparedHtml, "text/html", "utf-8", null)
        } }, modifier = modifier, update = { wv ->
            if (trackActiveWebView) BuildView.web = wv
            if (wv.tag != renderKey) {
                if (viewportWidthPx > 0) applyWebViewViewport(wv, viewportWidthPx, frameWidthPx)
                wv.tag = renderKey
                wv.loadDataWithBaseURL(htmlPreviewOrigin(preparedHtml), preparedHtml, "text/html", "utf-8", null)
            }
        }, onRelease = {
            if (BuildView.web === it) BuildView.web = null
            it.destroy()
        })
    }
}

private fun pubAppName(): String = BuildPub.project?.optString("name")?.takeIf { it.isNotBlank() } ?: BuildPub.name ?: if (Lang.en) "My app" else "تطبيقي"

/** File path a media url points at: the decoded `p=` object path for proxied links like
 *  /api/media-gcs?p=generated_media%2F…mp4&u=…, otherwise the url without its query. */
/** Display name for a media url: last segment of mediaPathOf (proxied /api/media-gcs links show the real file name, not "media-gcs"). */
fun mediaNameOf(u: String): String = mediaPathOf(u).substringAfterLast('/')
fun mediaPathOf(u: String): String {
    val q = u.substringAfter('?', "")
    val p = q.split('&').firstOrNull { it.startsWith("p=") }?.removePrefix("p=")
    return if (!p.isNullOrBlank()) runCatching { java.net.URLDecoder.decode(p, "UTF-8") }.getOrDefault(p) else u.substringBefore('?').substringBefore('#')
}
fun isVideoUrl(u: String) = Regex("(?i)\\.(mp4|webm|mov|m4v)(\\?|$)").containsMatchIn(u) || Regex("(?i)\\.(mp4|webm|mov|m4v)$").containsMatchIn(mediaPathOf(u))
fun isAudioUrl(u: String) = Regex("(?i)\\.(mp3|wav|m4a|ogg|aac)(\\?|$)").containsMatchIn(u) || Regex("(?i)\\.(mp3|wav|m4a|ogg|aac)$").containsMatchIn(mediaPathOf(u))

/** Inline video result: plays right in the thread (system controls), first frame as the poster. */
@Composable fun InlineVideo(url: String) {
    val ctx = LocalContext.current
    var playUrl by remember(url) { mutableStateOf(if (isProtectedServerUrl(url) || url.startsWith("data:")) null else url) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        failed = false
        if (playUrl == null) {
            playUrl = mediaPlayablePath(ctx, url)
            if (playUrl == null) failed = true
        }
    }
    if (failed) {
        Text(if (Lang.en) "Couldn't load this video" else "تعذّر تحميل هذا الفيديو", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
        return
    }
    val src = playUrl
    if (src == null) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(androidx.compose.ui.graphics.Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = androidx.compose.ui.graphics.Color.White)
        }
        return
    }
    androidx.compose.ui.viewinterop.AndroidView({ c ->
        android.widget.VideoView(c).apply {
            val mc = android.widget.MediaController(c); mc.setAnchorView(this); setMediaController(mc)
            tag = src
            setVideoURI(Uri.parse(src))
            setOnPreparedListener { seekTo(1) }
            setOnErrorListener { _, _, _ ->
                android.widget.Toast.makeText(c, if (Lang.en) "Couldn't play this video" else "تعذّر تشغيل هذا الفيديو", android.widget.Toast.LENGTH_SHORT).show()
                true
            }
        } }, Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(androidx.compose.ui.graphics.Color.Black),
        update = { vv ->
            if (vv.tag != src) {
                vv.tag = src
                runCatching { vv.setVideoURI(Uri.parse(src)) }
            }
        },
        onRelease = { runCatching { it.stopPlayback() } })
}

/** Local playable path for audio/video: data: decoded to cache, token-gated platform
 *  files fetched with the session, everything else streamed as-is. Null = unplayable. */
suspend fun mediaPlayablePath(ctx: Context, url: String): String? = withContext(Dispatchers.IO) {
    val norm = normalizeMediaUrl(url)
    if (norm.startsWith("data:")) {
        runCatching {
            val bytes = android.util.Base64.decode(norm.substringAfter(",", ""), android.util.Base64.DEFAULT)
            if (bytes.isEmpty()) error("empty")
            val dir = java.io.File(ctx.cacheDir, "media").apply { mkdirs() }
            val ext = if (norm.contains("video")) "mp4" else if (norm.contains("wav")) "wav" else "mp3"
            val f = resolveSafeFile(dir, "play-${abs(norm.hashCode())}.$ext")
            if (!f.exists()) f.writeBytes(bytes)
            f.path
        }.getOrNull()
    } else {
        val path = serverPathOf(norm)
        if (path != null) {
            runCatching {
                val dir = java.io.File(ctx.cacheDir, "media").apply { mkdirs() }
                val name = sanitizeArtifactFileName(mediaNameOf(norm).substringBefore('#').ifBlank { "media" }, "media")
                val f = resolveSafeFile(dir, "${abs(norm.hashCode())}-$name")
                if (!f.exists() || f.length() == 0L) Backend.downloadGet(path, f)
                f.path
            }.getOrNull()
        } else norm.takeIf { it.isNotBlank() }
    }
}

/** Inline audio result (voice): play/pause + progress, no external app. */
@Composable fun InlineAudio(url: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mp by remember(url) { mutableStateOf<android.media.MediaPlayer?>(null) }
    var playing by remember(url) { mutableStateOf(false) }; var loading by remember(url) { mutableStateOf(false) }
    var pos by remember(url) { mutableIntStateOf(0) }; var dur by remember(url) { mutableIntStateOf(0) }
    DisposableEffect(url) { onDispose { runCatching { mp?.release() }; mp = null } }
    LaunchedEffect(playing) { while (playing) { pos = runCatching { mp?.currentPosition ?: 0 }.getOrDefault(0); kotlinx.coroutines.delay(250) } }
    fun fail(msg: String) {
        loading = false; playing = false
        android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
    }
    fun toggle() {
        val p = mp
        if (p == null) {
            if (loading) return
            loading = true
            scope.launch {
                val src = mediaPlayablePath(ctx, url)
                if (src == null) { fail(if (Lang.en) "Couldn't load this audio" else "تعذّر تحميل هذا الصوت"); return@launch }
                val fresh = android.media.MediaPlayer()
                if (!runCatching { fresh.setDataSource(src) }.isSuccess) {
                    runCatching { fresh.release() }; mp = null
                    fail(if (Lang.en) "Couldn't play this audio" else "تعذّر تشغيل هذا الصوت")
                    return@launch
                }
                fresh.setOnPreparedListener { dur = it.duration; loading = false; it.start(); playing = true }
                fresh.setOnCompletionListener { playing = false; pos = 0 }
                fresh.setOnErrorListener { it, _, _ ->
                    runCatching { it.release() }; mp = null
                    fail(if (Lang.en) "Couldn't play this audio" else "تعذّر تشغيل هذا الصوت")
                    true
                }
                mp = fresh
                runCatching { fresh.prepareAsync() }.onFailure {
                    runCatching { fresh.release() }; mp = null
                    fail(if (Lang.en) "Couldn't play this audio" else "تعذّر تشغيل هذا الصوت")
                }
            }
        } else if (playing) { runCatching { p.pause() }; playing = false } else {
            if (loading) return
            runCatching { p.start() }.onSuccess { playing = true }.onFailure {
                fail(if (Lang.en) "Couldn't play this audio" else "تعذّر تشغيل هذا الصوت")
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ toggle() }) {
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Ink)
            else Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (playing) (if (Lang.en) "Pause" else "إيقاف مؤقت") else (if (Lang.en) "Play" else "تشغيل"), tint = Ink) }
        LinearProgressIndicator({ if (dur > 0) pos / dur.toFloat() else 0f }, Modifier.weight(1f).padding(horizontal = 8.dp), color = Ink, trackColor = Line)
        Text(String.format(java.util.Locale.US, "%d:%02d", (if (playing || pos > 0) pos else dur) / 60000, ((if (playing || pos > 0) pos else dur) / 1000) % 60), color = Muted, fontSize = 12.sp)
    }
}

// ───────────────────────── Source 2.0: Strict Lock, Live Tool Activity, Document & Deck Preview (G12-001/002/003, GC-051) ─────────────────────────

private val msgDocumentData = mutableStateMapOf<Long, JSONObject>()
private val msgBuildResult = mutableStateMapOf<Long, BuildTurnSummary>()
data class PendingMediaState(val kind: String, val aspect: Float = 1f, val label: String? = null)
private val msgPendingMedia = mutableStateMapOf<Long, PendingMediaState>()
private val mediaAspectCache = mutableStateMapOf<String, Float>()

fun MsgExtrasStore.setPendingMedia(msgId: Long, kind: String, aspect: Float = 1f, label: String? = null) {
    msgPendingMedia[msgId] = PendingMediaState(kind, aspect.takeIf { it.isFinite() && it > 0.05f }?.coerceIn(0.45f, 2.2f) ?: 1f, label)
}

fun MsgExtrasStore.pendingMedia(msgId: Long?): PendingMediaState? =
    msgId?.let { msgPendingMedia[it] }

fun MsgExtrasStore.clearPendingMedia(msgId: Long) {
    msgPendingMedia.remove(msgId)
}

fun MsgExtrasStore.setMediaAspect(url: String, aspect: Float) {
    val k = mediaKey(normalizeMediaUrl(url))
    if (k.isNotBlank() && aspect.isFinite() && aspect > 0.05f) {
        mediaAspectCache[k] = aspect.coerceIn(0.45f, 2.2f)
    }
}

fun MsgExtrasStore.mediaAspect(url: String?): Float? {
    if (url.isNullOrBlank()) return null
    return mediaAspectCache[mediaKey(normalizeMediaUrl(url))]
}

fun MsgExtrasStore.setDocumentData(msgId: Long, doc: JSONObject?) {
    if (doc != null) msgDocumentData[msgId] = doc
}

fun MsgExtrasStore.documentData(msgId: Long?): JSONObject? =
    msgId?.let { msgDocumentData[it] }

fun MsgExtrasStore.setBuildResult(msgId: Long, res: BuildTurnSummary?) {
    if (res != null) msgBuildResult[msgId] = res else msgBuildResult.remove(msgId)
}

fun MsgExtrasStore.buildResult(msgId: Long?): BuildTurnSummary? =
    msgId?.let { msgBuildResult[it] }

fun Prefs.hasSourceStrictLock(c: Context, chatId: String?): Boolean {
    if (chatId.isNullOrBlank()) return false
    return c.getSharedPreferences("naje", Context.MODE_PRIVATE).contains("strict_lock_$chatId")
}

fun Prefs.sourceStrictLock(c: Context, chatId: String? = null): Boolean {
    val sp = c.getSharedPreferences("naje", Context.MODE_PRIVATE)
    val key = chatId?.takeIf { it.isNotBlank() }?.let { "strict_lock_$it" }
    return if (key != null && sp.contains(key)) sp.getBoolean(key, false) else sp.getBoolean("source_strict_lock", false)
}

fun Prefs.setSourceStrictLock(c: Context, v: Boolean, chatId: String? = null) {
    val ed = c.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().putBoolean("source_strict_lock", v)
    chatId?.takeIf { it.isNotBlank() }?.let { ed.putBoolean("strict_lock_$it", v) }
    ed.apply()
}

/** Reuses WebChat docFiles (pdfBase64, textBody) and adds Source 2.0 create_file base64 (PDF/DOCX) support. */
fun sourceDocFiles(ctx: Context, d: JSONObject?): List<String> {
    if (d == null) return emptyList()
    val slides = d.optJSONArray("slides")
    if (slides != null && slides.length() > 0) return emptyList()
    val out = docFiles(ctx, d).toMutableList()
    val b64 = d.optString("base64")
    if (b64.length > 20) {
        val dir = java.io.File(ctx.cacheDir, "docs")
        val ext = sanitizeArtifactFileName(d.optString("extension").ifBlank { d.optString("type").ifBlank { "pdf" } }, "pdf")
        val rawName = d.optString("filename").ifBlank {
            sanitizeArtifactFileName(d.optString("title").ifBlank { "naje-file" }, "naje-file") + "." + ext
        }
        val safeName = if (rawName.contains('.')) rawName else "$rawName.$ext"
        // resolveSafeFile already pins the path inside dir (canonical check); resolveUniqueFile additionally
        // avoids silently overwriting a previous download that used the same server-supplied name.
        val f = runCatching { resolveUniqueFile(dir, safeName) }.getOrNull()
        if (f != null) runCatching {
            f.writeBytes(android.util.Base64.decode(b64.substringAfter(",", b64), android.util.Base64.DEFAULT))
            val url = "file://" + f.path
            if (url !in out) out += url
        }
    }
    return out
}

/** Web NajeSource header toggle («ذكي / مقفّل» + Lock/Unlock icon). Default OFF = ذكي (Smart access). */
@Composable
fun SourceLockHeaderToggle(strictLock: Boolean, onToggle: () -> Unit) {
    val dark = IsDark
    val bg = if (strictLock) W.ink else (if (dark) Color(0xE618181B) else Color(0xF2FFFFFF))
    val fg = if (strictLock) W.inverse else W.ink
    val borderCol = if (strictLock) W.ink else W.line
    val badgeBg = if (strictLock) W.inverse.copy(alpha = .18f) else (if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
    val badgeFg = if (strictLock) W.inverse else W.muted
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .semantics {
                selected = strictLock
                contentDescription = if (Lang.en) {
                    if (strictLock) "Source lock: Locked" else "Source lock: Smart"
                } else {
                    if (strictLock) "قفل المصادر: مقفّل" else "قفل المصادر: ذكي"
                }
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            if (strictLock) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp),
        )
        Text(
            if (Lang.en) "Source lock" else "قفل المصادر",
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(badgeBg)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                if (strictLock) (if (Lang.en) "Locked" else "مقفّل") else (if (Lang.en) "Smart" else "ذكي"),
                color = badgeFg,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

/** Header live tool-activity pill beside BgHeaderIcon (never an in-thread spinner). Tap opens ThinkingSheet. */
@Composable
fun SourceToolActivityPill(label: String, onClick: () -> Unit) {
    val dark = IsDark
    Row(
        Modifier
            .height(32.dp)
            .widthIn(max = 220.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (dark) Color(0xE618181B) else Color(0xF2FFFFFF))
            .border(1.dp, W.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(W.ink))
        Text(
            label,
            color = W.ink,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/** First usable slide image across the known server keys (content first, then slide level). */
fun deckImageUrl(slide: JSONObject, content: JSONObject?): String {
    val keys = listOf("imageUrl", "image", "backgroundImage", "background_image", "coverImage", "cover_image")
    for (k in keys) content?.optString(k)?.takeIf { it.isNotBlank() }?.let { return normalizeMediaUrl(it) }
    for (k in keys) slide.optString(k)?.takeIf { it.isNotBlank() }?.let { return normalizeMediaUrl(it) }
    return ""
}

/** Normalized card-icon kind for a server iconKeyword; "" = no match, hide the label. */
fun deckIconKind(keyword: String): String = when (keyword.trim().lowercase().replace(Regex("[\\s_\\-]+"), "")) {
    "chart", "charts", "analytics", "graph", "graphs", "bars", "stats", "statistics", "growth", "trend" -> "chart"
    "rocket", "launch", "startup" -> "rocket"
    "bulb", "lightbulb", "idea", "ideas", "tip", "tips", "light" -> "idea"
    "star", "favorite", "favourite", "highlight", "award", "trophy" -> "star"
    "check", "checkcircle", "done", "success", "tick" -> "check"
    "image", "picture", "photo", "camera" -> "image"
    "code", "developer", "terminal" -> "code"
    "palette", "design", "brush", "color", "colors" -> "design"
    "build", "tools", "tool", "settings", "gear", "wrench", "hammer" -> "build"
    "school", "education", "learn", "book", "graduation" -> "learn"
    "work", "business", "briefcase" -> "work"
    "heart", "love" -> "heart"
    "bolt", "zap", "fast", "speed" -> "fast"
    else -> ""
}

@Composable private fun DeckCardIcon(kind: String, tint: Color) {
    val v = when (kind) {
        "chart" -> Icons.Outlined.BarChart
        "rocket" -> Icons.Outlined.RocketLaunch
        "idea" -> Icons.Outlined.Lightbulb
        "star" -> Icons.Outlined.Star
        "check" -> Icons.Outlined.CheckCircle
        "image" -> Icons.Outlined.Image
        "code" -> Icons.Outlined.Code
        "design" -> Icons.Outlined.Palette
        "build" -> Icons.Outlined.Build
        "learn" -> Icons.Outlined.School
        "work" -> Icons.Outlined.Work
        "heart" -> Icons.Outlined.Favorite
        else -> Icons.Outlined.Bolt
    }
    Icon(v, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
}

private fun parseDeckHexColor(raw: String?, fallback: Color): Color {
    val s = raw?.trim()?.removePrefix("#").orEmpty()
    val hex = when (s.length) {
        3 -> "${s[0]}${s[0]}${s[1]}${s[1]}${s[2]}${s[2]}"
        6 -> s
        else -> return fallback
    }
    val v = hex.toLongOrNull(16) ?: return fallback
    return Color(0xFF000000 or v)
}

/** LLM-shaped JSON is untrustworthy: `optString` returns the literal `"null"` for JSON null
 *  and raw JSON text for arrays/objects, which would leak into the rendered PDF deck.
 *  These helpers accept only real strings (trimmed) and fall back to `""` otherwise. */
fun JSONObject.jsonStr(key: String): String {
    val v = opt(key)
    return if (v is String) v.trim() else ""
}

fun JSONArray.jsonStrAt(i: Int): String {
    if (i < 0 || i >= length()) return ""
    val v = opt(i)
    return if (v is String) v.trim() else ""
}

/** 1:1 Jetpack Compose port of DeckPreviewPane.tsx + DeckSlideStage.tsx for SSE documentData.slides (G12-003). */
@Composable
fun DeckPreview(
    title: String,
    slides: JSONArray,
    theme: JSONObject? = null,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val total = slides.length()
    if (total <= 0) return
    var index by remember(title, total) { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, total - 1)
    val slide = slides.optJSONObject(safeIndex) ?: JSONObject()
    val dark = IsDark
    val containerBg = if (dark) Color(0xFF212121) else Color(0xFFF1F5F9)
    val borderCol = if (dark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7)

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(containerBg)
            .border(1.dp, borderCol, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Top status + Export PDF toolbar
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFF2F2F2F) else Color.White)
                    .border(1.dp, borderCol, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("✔", color = Color(0xFF10B981), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (Lang.en) "Presentation ready" else "تم بناء العرض",
                    color = W.ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF212121) else Color.White)
                    .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                    .clickable { exportDeckPdf(ctx, title, slides) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, tint = W.ink, modifier = Modifier.size(15.dp))
                Text(
                    if (Lang.en) "Export PDF" else "تصدير PDF",
                    color = W.ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Slide navigation row (Prev / Slide X of N / Next / Title)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val prevEnabled = safeIndex > 0
            val nextEnabled = safeIndex < total - 1
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (prevEnabled) W.ink else W.ink.copy(alpha = .3f))
                    .clickable(enabled = prevEnabled) { index = (safeIndex - 1).coerceAtLeast(0) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (Lang.en) Icons.Outlined.ChevronLeft else Icons.Outlined.ChevronRight,
                    contentDescription = if (Lang.en) "Previous slide" else "الشريحة السابقة",
                    tint = W.inverse,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                if (Lang.en) "Slide ${safeIndex + 1} of $total" else "شريحة ${safeIndex + 1} من $total",
                Modifier.padding(horizontal = 14.dp),
                color = W.ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (nextEnabled) W.ink else W.ink.copy(alpha = .3f))
                    .clickable(enabled = nextEnabled) { index = (safeIndex + 1).coerceAtMost(total - 1) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (Lang.en) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
                    contentDescription = if (Lang.en) "Next slide" else "الشريحة التالية",
                    tint = W.inverse,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (title.isNotBlank()) {
                Spacer(Modifier.width(10.dp))
                Text(
                    title,
                    color = W.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }

        // 16:9 Slide Stage (DeckSlideStage.tsx)
        DeckSlideStageView(
            slide = slide,
            theme = theme,
            index = safeIndex,
            total = total,
            deckTitle = title,
        )
    }
}

@Composable
private fun DeckSlideStageView(
    slide: JSONObject,
    theme: JSONObject?,
    index: Int,
    total: Int,
    deckTitle: String,
) {
    val slideTheme = slide.optJSONObject("colors") ?: slide.optJSONObject("theme") ?: theme
    val accent = parseDeckHexColor(slideTheme?.optString("accent") ?: theme?.optString("accent"), Color(0xFF4F46E5))
    val content = slide.optJSONObject("content")
    val title = slide.jsonStr("slideTitle")
        .ifBlank { slide.jsonStr("title") }
        .ifBlank { content?.jsonStr("text").orEmpty() }
        .ifBlank { if (Lang.en) "Slide ${index + 1}" else "شريحة ${index + 1}" }
    val subtitle = slide.jsonStr("slideSubtitle").ifBlank { slide.jsonStr("subtitle") }
    val eyebrow = slide.jsonStr("eyebrow")
    val text = content?.jsonStr("text").orEmpty()
    val bulletsArr = content?.optJSONArray("bulletPoints") ?: slide.optJSONArray("bullets")
    val bullets = remember(slide) {
        buildList {
            if (bulletsArr != null) {
                for (i in 0 until minOf(6, bulletsArr.length())) {
                    val b = bulletsArr.jsonStrAt(i)
                    if (b.isNotBlank()) add(b)
                }
            }
        }
    }
    val cardsArr = content?.optJSONArray("cards")
    val cards = remember(slide) {
        buildList {
            if (cardsArr != null) {
                for (i in 0 until minOf(4, cardsArr.length())) {
                    val c = cardsArr.optJSONObject(i) ?: continue
                    val ct = c.jsonStr("title")
                    val cx = c.jsonStr("text")
                    val ck = c.jsonStr("iconKeyword")
                    if (ct.isNotBlank() || cx.isNotBlank()) add(Triple(ct, cx, ck))
                }
            }
        }
    }
    val barsArr = content?.optJSONArray("comparisons")
    val bars = remember(slide) {
        buildList {
            if (barsArr != null) {
                for (i in 0 until minOf(5, barsArr.length())) {
                    val b = barsArr.optJSONObject(i) ?: continue
                    val bl = b.jsonStr("label")
                    val bv = b.optDouble("value", 0.0).let { if (it.isNaN()) 0.0 else it }
                    val bm = b.optDouble("max", 100.0).let { if (it.isNaN() || it <= 0.0) 100.0 else it }
                    if (bl.isNotBlank()) add(Triple(bl, bv, bm))
                }
            }
        }
    }
    val stats = content?.optJSONObject("stats")
    val statVal = stats?.jsonStr("value").orEmpty()
    val statLbl = stats?.jsonStr("label").orEmpty()
    val layoutIn = slide.optString("layoutTemplate", "bullet_list")
    val isDarkSlide = layoutIn == "full_background_image"
    val isTitleSlide = isDarkSlide || layoutIn == "title_slide"
    val slideBg = if (isDarkSlide) Color(0xFF0F172A) else Color.White
    val slideInk = if (isDarkSlide) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val slideMuted = if (isDarkSlide) Color(0xFFCBD5E1) else Color(0xFF334155)
    val slideFaint = if (isDarkSlide) Color(0xFF94A3B8) else Color(0xFF64748B)
    val slideLine = if (isDarkSlide) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val bgImg = remember(slide) { deckImageUrl(slide, content) }

    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(slideBg)
            .border(1.dp, slideLine, RoundedCornerShape(12.dp)),
    ) {
        // Top accent bar
        Box(Modifier.fillMaxWidth().height(6.dp).background(accent))

        if (isTitleSlide) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (isDarkSlide && bgImg.isNotBlank()) {
                    coil.compose.AsyncImage(
                        model = imageModel(bgImg),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    Box(Modifier.fillMaxSize().background(Color(0xFF0F172A).copy(alpha = .62f)))
                }
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                if (eyebrow.isNotBlank()) {
                    Text(
                        eyebrow,
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    title,
                    color = slideInk,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 3,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        subtitle,
                        color = if (isDarkSlide) Color(0xFFC4B5FD) else accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                if (text.isNotBlank() && text != title) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text,
                        color = slideMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 3,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                }
            }
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                if (eyebrow.isNotBlank()) {
                    Text(eyebrow, color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Text(
                    title,
                    color = slideInk,
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        layoutIn == "showcase" && statVal.isNotBlank() -> {
                            Column(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(statVal, color = accent, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                                if (statLbl.isNotBlank() || subtitle.isNotBlank()) {
                                    Text(statLbl.ifBlank { subtitle }, color = slideInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                if (text.isNotBlank()) {
                                    Text(text, color = slideMuted, fontSize = 11.5.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                        }
                        bars.isNotEmpty() && (layoutIn == "comparison_bars" || layoutIn == "chart_column" || layoutIn == "chart_compare") -> {
                            Column(
                                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                bars.forEach { (lbl, v, max) ->
                                    val pct = (v / max).toFloat().coerceIn(0.04f, 1f)
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(lbl, color = slideInk, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.width(88.dp))
                                        LinearProgressIndicator(
                                            progress = { pct },
                                            modifier = Modifier.weight(1f).height(8.dp).clip(CircleShape),
                                            color = accent,
                                            trackColor = Color(0xFFEEF2FF),
                                        )
                                        Text(
                                            if (v == Math.floor(v)) v.toLong().toString() else "%.1f".format(v),
                                            color = slideInk,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(start = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                        cards.size >= 2 -> {
                            Row(
                                Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                cards.take(3).forEachIndexed { ci, (ct, cx, ck) ->
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFF8FAFC))
                                            .border(1.dp, slideLine, RoundedCornerShape(10.dp))
                                            .padding(8.dp),
                                    ) {
                                        val ckKind = remember(ck) { deckIconKind(ck) }
                                        if (ckKind.isNotBlank()) {
                                            DeckCardIcon(ckKind, accent)
                                            Spacer(Modifier.height(4.dp))
                                        }
                                        Text(ct.ifBlank { "${ci + 1}" }, color = slideInk, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                                        if (cx.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                cx,
                                                color = slideMuted,
                                                fontSize = 10.5.sp,
                                                lineHeight = 14.sp,
                                                maxLines = 4,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        layoutIn == "split_image_left" || layoutIn == "split_image_right" -> {
                            val slideImg = remember(slide) { deckImageUrl(slide, content) }
                            val promptTxt = content?.jsonStr("aiImagePrompt").orEmpty().ifBlank { subtitle.ifBlank { title } }
                            val flip = layoutIn == "split_image_left"
                            Row(
                                Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                @Composable
                                fun CopyPane(m: Modifier) {
                                    Column(
                                        m.fillMaxHeight().verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        if (text.isNotBlank() && text != title) {
                                            Text(text, color = slideMuted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(bottom = 4.dp))
                                        }
                                        bullets.forEach { item ->
                                            Row(
                                                Modifier.padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Box(Modifier.padding(top = 5.dp).size(5.dp).clip(CircleShape).background(accent))
                                                Text(item, color = slideInk, fontSize = 11.5.sp, lineHeight = 16.sp)
                                            }
                                        }
                                    }
                                }
                                @Composable
                                fun VisualPane(m: Modifier) {
                                    if (slideImg.isNotBlank()) {
                                        coil.compose.AsyncImage(
                                            model = imageModel(slideImg),
                                            contentDescription = null,
                                            modifier = m.fillMaxHeight().clip(RoundedCornerShape(12.dp)),
                                            contentScale = ContentScale.Crop,
                                        )
                                    } else {
                                        // Clean placeholder: no prompt text, no fake labels.
                                        Box(
                                            m.fillMaxHeight()
                                                .clip(RoundedCornerShape(12.dp))
                                                .then(if (IsDark) Modifier.background(Color(0xFF212121)) else Modifier.background(
                                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                                        listOf(accent.copy(alpha = .28f), slideLine),
                                                    ),
                                                )),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Outlined.Image, contentDescription = null, tint = slideFaint, modifier = Modifier.size(28.dp))
                                        }
                                    }
                                }
                                if (flip) {
                                    VisualPane(Modifier.weight(1f))
                                    CopyPane(Modifier.weight(1.15f))
                                } else {
                                    CopyPane(Modifier.weight(1.15f))
                                    VisualPane(Modifier.weight(1f))
                                }
                            }
                        }
                        else -> {
                            val lines = if (bullets.isNotEmpty()) bullets else listOfNotNull(text.takeIf { it.isNotBlank() && it != title })
                            Column(
                                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (text.isNotBlank() && text != title && bullets.isNotEmpty()) {
                                    Text(text, color = slideMuted, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 2)
                                }
                                lines.forEach { item ->
                                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(accent))
                                        Text(
                                            item,
                                            color = slideInk,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Slide footer bar
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (isDarkSlide) Color(0xFF0F172A) else Color.White)
                .border(0.5.dp, slideLine)
                .padding(horizontal = 16.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                deckTitle.ifBlank { "NAJE" },
                color = slideFaint,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                "${index + 1} / $total",
                color = slideFaint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Exports a slide deck JSONArray to a landscape PDF in cacheDir/docs, saves to Downloads, and opens Viewer. */
fun exportDeckPdf(ctx: Context, title: String, slides: JSONArray) {
    val total = slides.length()
    if (total <= 0) return
    val pdf = android.graphics.pdf.PdfDocument()
    val pageW = 842
    val pageH = 474
    val margin = 40f
    val titlePaint = android.text.TextPaint().apply {
        textSize = 22f
        isAntiAlias = true
        isFakeBoldText = true
        color = android.graphics.Color.rgb(15, 23, 42)
    }
    val subPaint = android.text.TextPaint().apply {
        textSize = 14f
        isAntiAlias = true
        isFakeBoldText = true
        color = android.graphics.Color.rgb(79, 70, 229)
    }
    val bodyPaint = android.text.TextPaint().apply {
        textSize = 13f
        isAntiAlias = true
        color = android.graphics.Color.rgb(51, 65, 85)
    }
    val accentBarPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.rgb(79, 70, 229)
    }
    for (i in 0 until total) {
        val s = slides.optJSONObject(i) ?: continue
        val content = s.optJSONObject("content")
        val sTitle = s.optString("slideTitle").ifBlank { s.optString("title") }.ifBlank { "Slide ${i + 1}" }
        val sSub = s.optString("slideSubtitle").ifBlank { s.optString("subtitle") }
        val sText = content?.optString("text").orEmpty()
        val bulletsArr = content?.optJSONArray("bulletPoints") ?: s.optJSONArray("bullets")
        val cardsArr = content?.optJSONArray("cards")
        val page = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create())
        val c = page.canvas
        c.drawColor(android.graphics.Color.WHITE)
        c.drawRect(0f, 0f, pageW.toFloat(), 8f, accentBarPaint)
        var y = margin
        fun drawBlock(text: String, paint: android.text.TextPaint) {
            if (text.isBlank() || y > pageH - margin) return
            val lay = android.text.StaticLayout.Builder
                .obtain(text, 0, text.length, paint, (pageW - 2 * margin).toInt())
                .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .build()
            c.save()
            c.translate(margin, y)
            lay.draw(c)
            c.restore()
            y += lay.height + 10f
        }
        drawBlock(sTitle, titlePaint)
        if (sSub.isNotBlank()) drawBlock(sSub, subPaint)
        if (sText.isNotBlank() && sText != sTitle) drawBlock(sText, bodyPaint)
        if (bulletsArr != null) {
            for (k in 0 until bulletsArr.length()) {
                val b = bulletsArr.optString(k).trim()
                if (b.isNotBlank()) drawBlock("• $b", bodyPaint)
            }
        }
        if (cardsArr != null) {
            for (k in 0 until cardsArr.length()) {
                val card = cardsArr.optJSONObject(k) ?: continue
                val line = listOf(card.optString("title").trim(), card.optString("text").trim()).filter { it.isNotBlank() }.joinToString(": ")
                if (line.isNotBlank()) drawBlock("• $line", bodyPaint)
            }
        }
        pdf.finishPage(page)
    }
    val slug = title.replace(Regex("[^\\p{L}\\p{N}\\-_ ]"), "").trim().replace(Regex("\\s+"), "-").take(48).ifBlank { "naje-deck" }
    val dir = java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }
    val f = java.io.File(dir, "$slug.pdf")
    try {
        f.outputStream().use { pdf.writeTo(it) }
        saveToDownloads(ctx, "file://" + f.path)
        Viewer.open("file://" + f.path, f.name)
    } catch (t: Throwable) {
        t.rethrowIfJobCancelled()
        android.widget.Toast.makeText(ctx, userFacingError(t), android.widget.Toast.LENGTH_SHORT).show()
    } finally {
        runCatching { pdf.close() }
    }
}


/** Owner 12/07: exact port of the website NajeDeveloper.tsx empty state (mobile breakpoint values). */
private data class DevStarter(val shortAr: String, val shortEn: String, val promptAr: String, val promptEn: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val DEV_STARTERS get() = listOf(
    DevStarter("فحص المشروع", "Audit project", "افحصلي المشروع الحالي فحصاً شاملاً:\n- مراجعة البنية والملفات الأساسية\n- اكتشاف الأخطاء البرمجية والمنطقية\n- تقييم الأمان والأداء\n- توصيات عملية مرتبة حسب الأولوية", "Audit the current project thoroughly:\n- Review structure and key files\n- Find code and logic bugs\n- Assess security and performance\n- Practical recommendations by priority", Icons.Outlined.Search),
    DevStarter("برومبت إصلاح (.md)", "Fix prompt (.md)", "افحص ملفات المشروع واكتب لي برومبت إصلاح وتطوير منظم داخل ملف NAJE_FIX_PROMPT.md:\nالمشكلة أو الهدف: \nالملفات المتوقعة: \nشروط الحفاظ على التصميم: ", "Inspect the project files and write a structured fix prompt in NAJE_FIX_PROMPT.md:\nProblem or goal: \nExpected files: \nDesign constraints: ", Icons.Outlined.Description),
    DevStarter("الأخطاء والأمان", "Bugs & security", "ابحث داخل ملفات المشروع عن الأخطاء البرمجية والثغرات الأمنية:\n- فحص نقاط الضعف (XSS / مفاتيح مكشوفة / معالجة الأخطاء)\n- تحديد أرقام الأسطر والملفات\n- اقتراح الإصلاح لكل مشكلة", "Search the project files for bugs and security holes:\n- Weak points (XSS / exposed keys / error handling)\n- File and line numbers\n- A fix for each issue", Icons.Outlined.Shield),
    DevStarter("تعديل ميزة", "Modify feature", "عدّل أو طوّر هذا الجزء في المشروع الحالي:\nاسم الملف أو الميزة: \nالتعديل المطلوب: \nالسلوك المتوقع بعد التعديل: ", "Modify or upgrade this part of the current project:\nFile or feature: \nRequested change: \nExpected behaviour after the change: ", Icons.Outlined.Build),
    DevStarter("شجرة الملفات", "File tree", "استعرض شجرة ملفات المشروع واشرح لي:\n- خريطة المجلدات ونقاط البداية\n- كيف ترتبط الواجهات بالمنطق الخلفي\n- الملفات الأهم التي أبدأ منها", "Walk the project file tree and explain:\n- Folder map and entry points\n- How the UI connects to the backend logic\n- The most important files to start with", Icons.Outlined.AccountTree),
)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DevEmptyChat(modifier: Modifier, pick: (String) -> Unit, onZip: () -> Unit) {
    val chipBg = if (IsDark) Color(0xFF212121) else Color(0xFFF8F8FA)
    val boxBorder = if (IsDark) Color(0xFF3A3A3A) else Color(0xCCE4E4E7)
    val boxBg = if (IsDark) Color(0xFF2F2F2F) else Color.White
    val label = if (IsDark) Color(0xFFAFAFAF) else Color(0xFF3F3F46)
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        // h2: text-xl font-serif font-normal tracking-tight zinc-900; p: text-xs font-medium zinc-500 mt-1.5; wrapper mb-3
        Text(if (Lang.en) "Develop your current project" else "تطوير مشروعك الحالي", color = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B), fontSize = 20.sp, fontWeight = FontWeight.Normal, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, letterSpacing = (-0.4).sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(if (Lang.en) "Pick a starting point to fill the box, or upload a ZIP and talk it through with Naje" else "اختر نقطة بداية لتعبئة الصندوق، أو ارفع ملف ZIP وناقش ناجي مباشرة", color = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF71717A), fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp))
        Spacer(Modifier.height(12.dp))
        // grid grid-cols-2 gap-1.5 max-w-[380px] py-1 px-1
        androidx.compose.foundation.layout.FlowRow(Modifier.widthIn(max = 380.dp).fillMaxWidth().padding(4.dp), maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DEV_STARTERS.forEach { st ->
                Row(Modifier.weight(1f).webStarterCard().clickable { pick(if (Lang.en) st.promptEn else st.promptAr) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(boxBg).border(1.dp, boxBorder, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                        Icon(st.icon, null, Modifier.size(12.dp), tint = if (IsDark) Color(0xFFE4E4E7) else Color(0xFF27272A))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if (Lang.en) st.shortEn else st.shortAr, color = label, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // mt-4 px-4 py-2 rounded-xl border zinc-200/90 white; Upload icon 3.5 emerald-600
        Row(Modifier.padding(top = 16.dp).clip(RoundedCornerShape(12.dp)).background(if (IsDark) Color(0xFF2F2F2F) else Color.White)
            .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xE6E4E4E7), RoundedCornerShape(12.dp)).clickable(onClick = onZip).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Upload, null, Modifier.size(14.dp), tint = if (IsDark) Color(0xFF34D399) else Color(0xFF059669))
            Spacer(Modifier.width(8.dp))
            Text(if (Lang.en) "Attach a project ZIP for smart review" else "أرفق ملف مشروع ZIP للفحص الذكي", color = label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Web starter button: rounded-xl bg-[#f8f8fa] dark:bg-[#212121] border-zinc-200/90 dark:border-[#3A3A3A] shadow-2xs. */
fun Modifier.webStarterCard(): Modifier = composed {
    val shape = RoundedCornerShape(12.dp)
    this.shadow(if (IsDark) 0.dp else 1.dp, shape, clip = false, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000)).clip(shape)
        .background(if (IsDark) Color(0xFF212121) else Color(0xFFF8F8FA))
        .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xE6E4E4E7), shape)
}

private data class AgentStarter(val ar: String, val en: String, val pAr: String, val pEn: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
/** naje-qv src/pages/NajeAgent.tsx AGENT_STARTER_CARDS + appTools.ts tools.agent.suggest1..4. */
private val AGENT_STARTERS get() = listOf(
    AgentStarter("هوية وحملة كاملة", "Full brand & ads", "ابنِ لي هوية بصرية كاملة مع إعلانات سوشيال ميديا وفيديو ترويجي لمتجري", "Build a full visual identity with social ads and a promo video for my store", LuPalette),
    AgentStarter("تحليل مصادر وإطلاق", "Analyze & launch", "حلل مصادر مشروعي وأنشئ لوحة الألوان والشعار مع حملة إعلانات إطلاق", "Analyze my project sources and create a color palette, logo, and launch ad campaign", LuBookOpen),
    AgentStarter("إعلان فيديو سينمائي", "Promo video ad", "اصنع إعلان فيديو سينمائي مع سيناريو وتعليق صوتي فخم لمنتجي", "Create a cinematic video ad with script and premium voiceover for my product", LuFilm),
    AgentStarter("متجر إلكتروني متكامل", "Full e-commerce", "بناء موقع تجارة إلكترونية كامل مع هوية البراند وتصاميم الإعلانات", "Build a full e-commerce site with brand identity and ad designs", LuLayoutPanel),
)

/** Exact port of NajeAgent.tsx empty chat (tab 'chat'): serif h2 «وكيل ناجي», subtitle, 2-col starter grid (max-w 380), sources button. */
@Composable
private fun AgentEmptyChat(modifier: Modifier, pick: (String) -> Unit, onSources: () -> Unit, sourcesCount: Int) {
    val label = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (Lang.en) "Naje Agent" else "وكيل ناجي", color = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B), fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.25).sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(if (Lang.en) "Autonomous multi-agent team for planning, branding, web apps, and campaigns" else "فريق وكلاء متكامل للتخطيط وبناء الهوية والمواقع والحملات خطوة بخطوة",
            color = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF71717A), fontSize = 12.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.widthIn(max = 448.dp).padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        androidx.compose.foundation.layout.FlowRow(Modifier.widthIn(max = 380.dp).fillMaxWidth().padding(4.dp), maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AGENT_STARTERS.forEach { st ->
                Row(Modifier.weight(1f).webStarterCard().clickable { pick(if (Lang.en) st.pEn else st.pAr) }.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (IsDark) Color(0xFF2F2F2F) else Color.White).border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xCCE4E4E7), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                        Icon(st.icon, null, Modifier.size(12.dp), tint = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if (Lang.en) st.en else st.ar, color = label, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.padding(top = 16.dp).clip(RoundedCornerShape(12.dp)).background(if (IsDark) Color(0xFF212121) else Color.White)
            .border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0xE6E4E4E7), RoundedCornerShape(12.dp)).clickable(onClick = onSources).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(LuBookOpen, null, Modifier.size(14.dp), tint = label)
            Spacer(Modifier.width(8.dp))
            Text(if (sourcesCount > 0) "${if (Lang.en) "Project sources" else "مصادر المشروع"} ($sourcesCount)" else (if (Lang.en) "Add project sources" else "إضافة مصادر للمشروع"),
                color = if (IsDark) Color(0xFFE4E4E7) else Color(0xFF27272A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** UI designer: TextChatPanel.tsx generic empty state with chatTypeConfig ui meta (#0ea5e9, Layout) + surfaceStudio ui texts. */
@Composable
private fun UiDesignEmptyChat(modifier: Modifier) {
    val sky = Color(0xFF0EA5E9)
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 24.dp, horizontal = 8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(sky), contentAlignment = Alignment.Center) { Icon(LuLayoutPanel, null, Modifier.size(28.dp), tint = Color.White) }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.clip(RoundedCornerShape(50)).background(sky.copy(alpha = .12f)).border(1.5.dp, sky.copy(alpha = .32f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(LuLayoutPanel, null, Modifier.size(14.dp), tint = sky)
            Text(if (Lang.en) "UI and web design" else "واجهات وتصاميم", color = sky, fontSize = 12.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(10.dp))
        Text(if (Lang.en) "Engineer and designer of interactive interfaces" else "مهندس ومصمم واجهات المستخدم التفاعلية", color = if (IsDark) Color.White else Color(0xFF111827), fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(if (Lang.en) "Design and build modern web and app screens with a live preview and clean code." else "تصميم وبناء واجهات ويب وتطبيقات عصرية مع معاينة حية فورية وتوليد كود نظيف.",
            color = if (IsDark) Color(0xFFD1D5DB) else Color(0xFF374151), fontSize = 12.sp, lineHeight = 19.5.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.widthIn(max = 512.dp))
    }
}


/** Release 226 item D: sheet shown on the first Build send to pick the work line (App, website). Flat theme. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkLineSheet(dismiss: () -> Unit, pick: (String) -> Unit) {
    val sheetBg = if (IsDark) Color(0xFF000000) else Color.White
    val titleColor = if (IsDark) Color.White else Color(0xFF18181B)
    val gold = Color(0xFFF59E0B)
    var selectedKey by remember { mutableStateOf<String?>("app") }
    ModalBottomSheet(
        dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sheetBg,
        dragHandle = { NajeGrabber() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (Lang.en) "Choose the work line" else "اختر خط العمل",
                color = titleColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            @Composable
            fun opt(
                ic: androidx.compose.ui.graphics.vector.ImageVector,
                title: String,
                sub: String,
                key: String
            ) {
                val isSelected = selectedKey == key
                val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val rowBg = when {
                    isPressed -> if (IsDark) Color(0xFF2F2F2F) else Color(0xFFE4E4E7)
                    else -> if (IsDark) Color(0xFF212121) else Color(0xFFF4F4F5)
                }
                val borderColor = when {
                    isSelected -> gold
                    else -> if (IsDark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7)
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(rowBg)
                        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            selectedKey = key
                            pick(key)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFFE4E4E7)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(ic, null, Modifier.size(18.dp), tint = if (isSelected) gold else (if (IsDark) Color.White else Color(0xFF18181B)))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = if (IsDark) Color.White else Color(0xFF18181B), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(sub, color = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF71717A), fontSize = 12.sp)
                    }
                    if (isSelected) {
                        Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = gold)
                    }
                }
            }

            opt(
                LuSmartphone,
                if (Lang.en) "App" else "تطبيق",
                if (Lang.en) "Mobile app for Android" else "تطبيق هاتف للأندرويد",
                "app"
            )
            opt(
                LuGlobe,
                if (Lang.en) "Website" else "موقع ويب",
                if (Lang.en) "A live site on the web" else "موقع حي على الويب",
                "web"
            )
        }
    }
}
