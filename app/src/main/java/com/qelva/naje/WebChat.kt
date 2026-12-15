package com.qelva.naje

import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi

import androidx.compose.foundation.layout.FlowRow

import androidx.compose.material.icons.automirrored.outlined.TrendingUp

import androidx.compose.ui.graphics.luminance

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Thinking depth options matching website NajeModelTierSelector.tsx. */
data class TextThinkingOpt(val id: String, val short: String, val ar: String, val en: String)
val TEXT_THINKING_OPTIONS = listOf(
    TextThinkingOpt("low", "Low", "سريع", "Fast"),
    TextThinkingOpt("medium", "Medium", "متوازن", "Balanced"),
    TextThinkingOpt("high", "High", "عميق", "Deep"),
    TextThinkingOpt("xhigh", "Max", "أقصى عمق", "Max"),
)
fun defaultThinkingForTier(tier: String): String = when (tier) {
    "lite" -> "low"
    "core" -> "medium"
    "max", "ultra" -> "high"
    else -> "medium"
}
fun thinkingOptionsForTier(tier: String): List<TextThinkingOpt> =
    if (tier == "lite") TEXT_THINKING_OPTIONS.filter { it.id != "xhigh" } else TEXT_THINKING_OPTIONS
fun formatThinkingDepth(level: String): String = when (level) {
    "low" -> "Low"
    "high" -> "High"
    "xhigh" -> "Max"
    else -> "Medium"
}

internal object StageBridgeGuard {
    const val MAX_ATTACH_BYTES = 15_000_000 - 1
    const val MAX_DATA_URL_CHARS = MAX_ATTACH_BYTES * 4 / 3 + 512
    const val MAX_SEND_CHARS = 4000
    const val SEND_COOLDOWN_MS = 1500L
    const val MAX_ATTACHMENTS = 10

    fun checkSend(raw: String, nowMs: Long, lastAcceptedMs: Long): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        if (lastAcceptedMs > 0L && nowMs - lastAcceptedMs < SEND_COOLDOWN_MS) return null
        return clean.take(MAX_SEND_CHARS)
    }

    fun decodeStageDataUrl(dataUrl: String, maxBytes: Int = MAX_ATTACH_BYTES): ByteArray? {
        if (dataUrl.isEmpty()) return null
        val maxChars = maxBytes.toLong() * 4L / 3L + 512L
        if (dataUrl.length.toLong() > maxChars) return null
        val bytes = runCatching {
            if (dataUrl.startsWith("data:", ignoreCase = true)) {
                val head = dataUrl.substringBefore(",")
                val body = dataUrl.substringAfter(",", "")
                if (head.contains(";base64", ignoreCase = true)) {
                    java.util.Base64.getMimeDecoder().decode(body)
                } else {
                    java.net.URLDecoder.decode(body, "UTF-8").toByteArray(Charsets.UTF_8)
                }
            } else {
                runCatching { java.util.Base64.getMimeDecoder().decode(dataUrl) }
                    .getOrElse { dataUrl.toByteArray(Charsets.UTF_8) }
            }
        }.getOrNull() ?: return null
        if (bytes.size > maxBytes) return null
        return bytes
    }
}

internal fun shouldIncludeInModelHistory(m: Msg): Boolean =
    m.kind !in setOf("insufficient", "error", "note", "progress") &&
        !m.text.trimStart().startsWith("__NAJE_ERROR_JSON__:")

/** Text used by "share chat" / copy transcript: no internal error payloads or empty bubbles, labels in the app language. */
internal fun chatShareTranscript(msgs: List<Msg>): String =
    msgs.filter { shouldIncludeInModelHistory(it) && it.text.isNotBlank() }
        .joinToString("\n\n") { m ->
            (if (m.role == "user") (if (Lang.en) "You: " else "أنت: ") else (if (Lang.en) "Naje: " else "ناجي: ")) + m.text
        }

internal fun shouldPersistAssistantMessage(m: Msg, hasComputerSession: Boolean): Boolean =
    shouldIncludeInModelHistory(m) && (m.text.isNotBlank() || m.media.isNotEmpty() || hasComputerSession)

internal class TurnUsageAccumulator {
    private var priorCost: Double? = null
    private var priorTokIn: Int? = null
    private var priorTokOut: Int? = null
    private var callCost: Double? = null
    private var callTokIn: Int? = null
    private var callTokOut: Int? = null

    fun beginSubCall() {
        priorCost = sumD(priorCost, callCost)
        priorTokIn = sumI(priorTokIn, callTokIn)
        priorTokOut = sumI(priorTokOut, callTokOut)
        callCost = null
        callTokIn = null
        callTokOut = null
    }

    fun record(cost: Double?, tokIn: Int?, tokOut: Int?) {
        if (cost != null && !cost.isNaN()) callCost = cost
        if (tokIn != null) callTokIn = tokIn
        if (tokOut != null) callTokOut = tokOut
    }

    val totalCost: Double? get() = sumD(priorCost, callCost)
    val totalTokIn: Int? get() = sumI(priorTokIn, callTokIn)
    val totalTokOut: Int? get() = sumI(priorTokOut, callTokOut)

    private fun sumD(a: Double?, b: Double?): Double? = when {
        a != null && b != null -> a + b
        a != null -> a
        else -> b
    }

    private fun sumI(a: Int?, b: Int?): Int? = when {
        a != null && b != null -> a + b
        a != null -> a
        else -> b
    }
}

internal fun cloneSubRequestBody(base: JSONObject, keepFiles: Boolean = false): JSONObject =
    JSONObject(base.toString()).apply {
        remove("clientMessageId")
        remove("clientAssistantMsgId")
        if (!keepFiles) put("files", JSONArray())
    }

internal fun isIntentionalInvalidJsonPrompt(prompt: String): Boolean =
    Regex("(?i)(invalid|broken|malformed|bad|corrupt)\\s+json|json\\s*(خاطئ|غلط|مكسور|غير\\s*صالح)").containsMatchIn(prompt)

internal fun replaceJsonCodeBlock(fullText: String, badMatch: MatchResult, repairedJson: String): String =
    fullText.replaceRange(badMatch.range, "```json\n${repairedJson.trim()}\n```")

internal fun extractServerBalance(ev: JSONObject): Double? {
    fun valid(obj: JSONObject?, key: String): Double? =
        obj?.takeIf { !it.isNull(key) }?.optDouble(key)?.takeIf { !it.isNaN() }
    valid(ev, "balance")?.let { return it }
    valid(ev, "newBalance")?.let { return it }
    valid(ev.optJSONObject("mediaAccess"), "balanceAfter")?.let { return it }
    ev.optJSONObject("uiBillingReceipt")?.let { rJson ->
        UiBillingReceipt.fromJson(rJson)?.newBalance?.takeIf { !it.isNaN() }?.let { return it }
    }
    val u = ev.optJSONObject("usage")
    valid(u?.optJSONObject("cost"), "balance")?.let { return it }
    valid(u, "newBalance")?.let { return it }
    return null
}

internal fun chatTypeLabel(id: String): String =
    CHAT_TYPES.firstOrNull { it.id == id }?.label
        ?: CHAT_TYPES.firstOrNull { it.id == "text" }?.label
        ?: id.ifBlank { "text" }

internal fun safeSlidesCount(raw: String): Int = raw.trim().toIntOrNull()?.coerceIn(1, 40) ?: 8
internal fun safePagesCount(raw: String): Int = raw.trim().toIntOrNull()?.coerceIn(1, 25) ?: 5

/** Settings state of one web chat (mirrors Chat.tsx + *ChatPanel.tsx). */
class GenSettings {
    var textTier by mutableStateOf("lite"); var textThinkingLevel by mutableStateOf("low"); var grounding by mutableStateOf(false); var thinkDeep by mutableStateOf(false)
    var imageModel by mutableStateOf("spectra"); var imageQuality by mutableStateOf("standard"); var imageSpeedMode by mutableStateOf("fast"); var imagePreset by mutableStateOf(""); var aspect by mutableStateOf("1:1")
    var videoModel by mutableStateOf("veo"); var videoRes by mutableStateOf("720p"); var videoDur by mutableStateOf("4"); var videoAspect by mutableStateOf("16:9")
    var voiceMode by mutableStateOf("single"); var voiceTier by mutableStateOf("core"); var voice by mutableStateOf("Kore"); var spk1 by mutableStateOf("Puck"); var spk2 by mutableStateOf("Kore")
    var spk1Name by mutableStateOf(tr(R.string.s_6b58ccd2)); var spk2Name by mutableStateOf(tr(R.string.s_30779869)); var delivery by mutableStateOf("default")
    var uiTier by mutableStateOf("core"); var uiMode by mutableStateOf("build")
    var docFormat by mutableStateOf("deck"); var textDocType by mutableStateOf("none"); var slides by mutableStateOf("8"); var pages by mutableStateOf("5"); var paper by mutableStateOf("a4")
    fun setTierAndPower(type: String, tierId: String, level: String? = null) {
        val safeLevel = (level ?: defaultThinkingForTier(tierId)).let { if (tierId == "lite" && it == "xhigh") "high" else it }
        if (type in listOf("ui", "document")) uiTier = tierId else textTier = tierId
        textThinkingLevel = safeLevel
        thinkDeep = safeLevel == "high" || safeLevel == "xhigh"
    }
    fun activeThinkingLevelFor(tierId: String): String =
        if (tierId == "lite" && textThinkingLevel == "xhigh") "high" else textThinkingLevel
    fun activeDocType(chatType: String): String = if (chatType == "document") docFormat else textDocType
    fun setActiveDocType(chatType: String, v: String) {
        if (chatType == "document") docFormat = v
        else { textDocType = v; if (v != "none") docFormat = v }
    }
    fun summary(type: String): List<Pair<String, Boolean>> = when (type) {
        "image" -> listOf(modelLabel(type) to true, (IMAGE_PRESETS.firstOrNull { it.id == imagePreset && it.id.isNotEmpty() }?.label ?: aspect) to false, (when { imageQuality == "ultra" && !GenPricing.isLiteImageModel(imageModel) -> "4K"; imageQuality == "hd" && !GenPricing.isLiteImageModel(imageModel) -> "2K"; else -> "1K" }) to false)
        "video" -> listOf(modelLabel(type) to true, videoRes to false, tr(R.string.s_7405b8bf, videoDur) to false, videoAspect to false)
        "voice" -> listOf(modelLabel(type) to true, (if (voiceMode == "dual") tr(R.string.s_e7777cdd, spk1Name, spk2Name) else displayVoiceName()) to false, (DELIVERY.firstOrNull { it.id == delivery }?.label ?: delivery) to false)
        "ui" -> listOf(modelLabel(type) to true, (if (uiMode == "plan") tr(R.string.s_660cb876) else tr(R.string.s_871d4b43)) to false)
        "document" -> listOf(modelLabel(type) to true) + (if (docFormat == "none") emptyList() else listOf((DOC_FORMATS.firstOrNull { it.id == docFormat }?.label ?: docFormat) to false)) + (if (docFormat == "deck") listOf(tr(R.string.s_dc6349fa, slides) to false) else if (docFormat in listOf("pdf_doc", "docx")) listOf(tr(R.string.s_6029335f, pages) to false) else emptyList())
        "text", "general" -> listOf(modelLabel(type) to true)
        else -> emptyList() }
    fun modelLabel(type: String) = when (type) {
        "image" -> IMAGE_MODELS.firstOrNull { it.id == imageModel }?.label ?: "Naje Imagine"
        "video" -> VIDEO_MODELS.firstOrNull { it.id == videoModel }?.label ?: "Naje Video"
        "voice" -> VOICE_TIERS.firstOrNull { it.id == voiceTier }?.label ?: voiceTier
        "ui", "document" -> (TEXT_TIERS.firstOrNull { it.id == uiTier }?.label ?: uiTier) + " · " + formatThinkingDepth(activeThinkingLevelFor(uiTier))
        else -> (TEXT_TIERS.firstOrNull { it.id == textTier }?.label ?: textTier) + " · " + formatThinkingDepth(activeThinkingLevelFor(textTier))
    }
    /** Never surface a raw provider voice id (e.g. engine ids) in the UI. */
    fun displayVoiceName(): String = VOICES.firstOrNull { it.id == voice }?.ar ?: "Naje Voice"
    fun body(type: String, prompt: String, chatId: String?, history: JSONArray, files: JSONArray, clientAssistantMsgId: String? = null, enableGrounding: Boolean = grounding) = JSONObject().put("chatId", chatId).put("prompt", prompt).put("type", type)
        .put("history", history).put("files", files).put("enableSearchGrounding", enableGrounding).put("autoSearch", (type == "text" || type == "general") && !enableGrounding).put("textRiskAcknowledged", false).apply {
            if (!clientAssistantMsgId.isNullOrBlank()) put("clientAssistantMsgId", clientAssistantMsgId)
            ActiveSkill.id?.let { if (type == "text" || type == "general" || type == "document" || type == "ui") put("skill_id", it) }
            when (type) {
                "text", "general" -> { put("model", textTier); put("thinkingLevel", activeThinkingLevelFor(textTier)); put("config", JSONObject().put("aspectRatio", aspect).put("quality", imageQuality)) }
                "ui" -> { put("model", uiTier); put("mode", uiMode); put("thinkingLevel", activeThinkingLevelFor(uiTier)); put("config", JSONObject().put("aspectRatio", aspect).put("quality", imageQuality)) }
                "document" -> { put("model", uiTier); put("thinkingLevel", activeThinkingLevelFor(uiTier)) }
                "image" -> { val ar = IMAGE_PRESETS.firstOrNull { it.id == imagePreset && it.id.isNotEmpty() }?.hint ?: aspect
                    put("model", imageModel); put("preset", imagePreset); put("config", JSONObject().put("aspectRatio", ar).put("quality", imageQuality).put("preset", imagePreset).put("speedMode", if (imageSpeedMode == "high") "high" else "fast")) }
                "video" -> { put("model", videoModel); put("config", JSONObject().put("aspectRatio", if (videoAspect == "9:16") "9:16" else "16:9").put("resolution", videoRes)); put("duration", videoDur) }
                "voice" -> { put("voiceMode", voiceMode); put("voiceTier", voiceTier); put("selectedVoice", voice); put("speaker1Voice", spk1); put("speaker2Voice", spk2)
                    put("speaker1Name", spk1Name); put("speaker2Name", spk2Name); put("deliveryStyle", delivery) }
            } }
}

/** Main chat = web /chat/:id: typed chats (text/image/video/voice/ui) through /api/generate. */
@Composable
fun WebChatScreen(preview: Boolean, type: String, draft: String = "", sample: List<Msg> = emptyList(), chatIdIn: String? = null, onType: (String) -> Unit, onNewChat: (String, String) -> Unit = { _, _ -> }, openSettingsInitially: Boolean = false, st: GenSettings = remember { GenSettings() }, onChatId: (String) -> Unit = {}, wasRestored: Boolean = false) {
    val ctx = LocalContext.current; val appCtx = remember(ctx) { ctx.applicationContext }; val haptic = LocalHapticFeedback.current; val view = androidx.compose.ui.platform.LocalView.current
    val existingLive = remember(chatIdIn) { if (chatIdIn != null && !preview) LiveChats.get(chatIdIn) else null }
    val liveHolder = remember(chatIdIn) {
        existingLive ?: LiveChats.Live(mutableStateListOf<Msg>().apply { addAll(sample) }).also {
            it.remoteId = chatIdIn
            if (preview && PreviewFlags.screen in listOf("thinking", "steer", "trace")) it.busy = true
            if (chatIdIn != null && !preview) LiveChats.put(chatIdIn, it)
        }
    }
    val reattached = existingLive != null
    val skipRemoteLoad = remember(chatIdIn) { reattached && (liveHolder.busy || liveHolder.job?.isActive == true || liveHolder.msgs.isNotEmpty()) }
    var remoteId by liveHolder.remoteIdState
    val najeComputer = rememberNajeComputerState(chatIdIn ?: type)
    val temp = TempChat.on && chatIdIn == null
    LaunchedEffect(TempChat.on) { if (TempChat.on && type != "text" && type != "general") onType("text") }
    val msgs = liveHolder.msgs
    // Agent tool rows / diffs / approvals / plan / rewind — populated from the existing text stream.
    val agentFeed = remember(chatIdIn) { if (preview && PreviewFlags.screen == "agent-tools") AgentActivityFeed.sample() else AgentActivityFeed() }
    var busy by liveHolder.busyState
    var activity by liveHolder.activityState
    var detached by liveHolder.detachedState
    var workerSection by liveHolder.workerSectionState
    var workerId by liveHolder.workerIdState
    var job by liveHolder.jobState
    var slow by liveHolder.slowState
    var polling by liveHolder.pollingState
    var activeJobId by liveHolder.activeJobIdState
    fun assignRemoteId(nid: String) {
        remoteId = nid
        if (!preview && !temp) {
            LiveChats.put(nid, liveHolder)
            LastChat.save(appCtx, nid, type, null, null, Tab.Chat.name, pendingNew = false)
            onChatId(nid)
        }
    }
    fun syncBgWork() {
        ChatBusy.generating = LiveChats.anyGenerating() || (busy && !detached)
        val running = BgTasks.items.any { it.status == "running" } || ChatBusy.generating || LiveChats.anyRunning() || BgGenJobs.hasActive()
        val text = BgTasks.items.firstOrNull { it.status == "running" }?.let { it.title ?: it.request.take(60) }
        WorkKeeper.sync(appCtx, running, text)
    }
    LaunchedEffect(remoteId, msgs.size, busy, temp) {
        if (!temp) {
            CurrentChat.id = remoteId
            CurrentChat.title = msgs.firstOrNull { it.role == "user" }?.text?.take(40)?.replace('\n', ' ').orEmpty()
            val transcript = chatShareTranscript(msgs)
            CurrentChat.transcript = transcript
            ChatBusy.transcript = transcript
        }
        ChatBusy.msgCount = msgs.size
        if (msgs.lastOrNull()?.role == "assistant") PendingReplyBlink.arm()
    }
    var loading by remember(chatIdIn) { mutableStateOf(chatIdIn != null && !preview && !skipRemoteLoad) }
    val draftPrefs = remember { ctx.getSharedPreferences("naje_drafts", 0) }
    val fav = remember { ctx.getSharedPreferences("naje_fav", 0) }
    LaunchedEffect(Unit) { if (!preview) { fav.getString("imageModel", null)?.let { st.imageModel = it }; fav.getString("imageQuality", null)?.let { st.imageQuality = it }; fav.getString("imageSpeedMode", null)?.takeIf { it == "fast" || it == "high" }?.let { st.imageSpeedMode = it }; fav.getString("aspect", null)?.let { st.aspect = it }
        fav.getString("videoModel", null)?.let { st.videoModel = it }; fav.getString("videoRes", null)?.let { st.videoRes = it }; fav.getString("videoDur", null)?.let { st.videoDur = it }; fav.getString("videoAspect", null)?.let { st.videoAspect = it }
        fav.getString("textTier", null)?.takeIf { it == "lite" || it == "core" || it == "max" || it == "ultra" }?.let { st.textTier = it }
        fav.getString("uiTier", null)?.takeIf { it == "lite" || it == "core" || it == "max" }?.let { st.uiTier = it }
        fav.getString("voice", null)?.let { st.voice = it }
        snapshotFlow { listOf(st.imageModel, st.imageQuality, st.aspect, st.videoModel, st.videoRes, st.videoDur, st.videoAspect, st.textTier, st.uiTier, st.voice, st.imageSpeedMode) }.collect { v -> fav.edit().putString("imageModel", v[0]).putString("imageQuality", v[1]).putString("aspect", v[2]).putString("videoModel", v[3]).putString("videoRes", v[4]).putString("videoDur", v[5]).putString("videoAspect", v[6]).putString("textTier", v[7]).putString("uiTier", v[8]).putString("voice", v[9]).putString("imageSpeedMode", v[10]).apply() } } }
    // GC-059: observe LiveBalance directly (no duplicate local balance state); keep preview overrides compiling.
    val currentBalance: Double? = if (preview) when {
        PreviewFlags.sub == "lowbal" -> 0.5
        PreviewFlags.screen == "msgcost" -> 9880.0
        else -> LiveBalance.value
    } else LiveBalance.value
    LaunchedEffect(Unit) { if (!preview) { SpendGuard.load(ctx); LiveBalance.refresh() } }
    // DETAILS #289 — blink logo when returning with a finished reply waiting
    val lifeOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifeOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_START) {
                MotionClock.foreground = true
                if (PendingReplyBlink.take()) ReplyBlink.pulse()
                if (!preview) BgGenJobs.nudge(appCtx)
            }
            if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) MotionClock.foreground = false
        }
        lifeOwner.lifecycle.addObserver(obs)
        onDispose { lifeOwner.lifecycle.removeObserver(obs) }
    }

    var input by remember(chatIdIn) { mutableStateOf(if (draft.startsWith("pop-") || (preview && draft == "seg")) "" else draft.ifBlank { if (preview) "" else (if (temp) "" else draftPrefs.getString("d_" + (chatIdIn ?: "new_$type"), "").orEmpty()) }) }
    var editRatio by remember(chatIdIn) { mutableStateOf<String?>(null) }
    LaunchedEffect(input) { if (!preview && !temp) { kotlinx.coroutines.delay(400); draftPrefs.edit().putString("d_" + (chatIdIn ?: "new_$type"), input).apply() } }
    var pasteChip by remember(chatIdIn) { mutableStateOf<Pair<String, Int>?>(null) }
    var dismissedInfographicChip by remember(chatIdIn) { mutableStateOf(false) }
    var composerCursor by remember { mutableStateOf<Int?>(null) }
    var cursorRequest by remember { mutableStateOf<Int?>(null) }
    fun insertDualSpeaker(sameSpeaker: Boolean, at: Int? = null): Boolean {
        if (type != "voice" || st.voiceMode != "dual") return false
        val cur = (at ?: composerCursor ?: input.length).coerceIn(0, input.length)
        val (nt, nc) = insertSpeakerLineAt(input, cur, cur, st.spk1Name, st.spk2Name, sameSpeaker, ctx)
        input = nt
        composerCursor = nc
        cursorRequest = nc
        ComposerFocus.request()
        return true
    }
    var showInfographicModal by remember { mutableStateOf(preview && PreviewFlags.screen == "infographic-modal") }
    var showDualSpeakersModal by remember { mutableStateOf(preview && PreviewFlags.screen == "dual-speakers") }
    var playingVoiceSample by remember { mutableStateOf<String?>(null) }
    fun setInput(v: String) {
        if (v.length - input.length > 1200) { pasteChip = v to (v.count { it == '\n' } + 1); input = "" }
        else if (type == "voice" && st.voiceMode == "dual" && v.length == input.length + 1 && v.endsWith("\n") && v.startsWith(input)) {
            val nextSpk = getNextDialogueSpeaker(input, st.spk1Name, st.spk2Name, ctx)
            input = "$v$nextSpk: "
        } else { input = v; if (v.isEmpty()) pasteChip = null }
    }
    CollectImageEdits { t ->
        val ratio = ImageEditDraft.takeAspect()
        editRatio = ratio
        if (ratio != null) { st.aspect = ratio; st.imagePreset = "" }
        input = if (input.isBlank()) t else input.trimEnd() + "\n" + t
    }
    // Long work (image, video, voice, document, ui) keeps the composer with Naje Lite. `busy` stays true so a second send
    // talks to Lite or waits; `detached` is what actually unlocks the box and hides the thinking lock.
    val held = remember(chatIdIn) { mutableStateListOf<String>() }
    LaunchedEffect(busy, detached) { ChatBusy.generating = LiveChats.anyGenerating() || (busy && !detached) }
    var pop by remember { mutableStateOf(if (preview && PreviewFlags.sub.startsWith("pop-")) PreviewFlags.sub.removePrefix("pop-") else null) }; LaunchedEffect(type) { if (!(preview && PreviewFlags.sub.startsWith("pop-"))) pop = null }; LaunchedEffect(Unit) { if (!preview) { GenPricing.load(); SystemStatus.load() } else UserTier.rank = 1 }
    if (preview) remember { if (PreviewFlags.sub == "seg") { GenSegments.index = 2; GenSegments.count = 3 } else GenSegments.reset(); 0 }
    var showSettings by remember { mutableStateOf(openSettingsInitially && type != "document" && type != "image" && type != "video") }; var showDocSettings by remember { mutableStateOf((openSettingsInitially && type == "document") || (preview && PreviewFlags.screen == "docsettings")) }; var showImageSettings by remember { mutableStateOf((openSettingsInitially && type == "image") || (preview && PreviewFlags.screen == "imagesettings")) }; var showVideoSettings by remember { mutableStateOf((openSettingsInitially && type == "video") || (preview && PreviewFlags.screen == "videosettings")) }; var showModels by remember { mutableStateOf(false) }
    var showImageStudioModal by remember { mutableStateOf(preview && PreviewFlags.screen in listOf("imagestudio", "imagestudio-ref", "imagestudio-styles")) }
    var imageStudioTab by remember { mutableStateOf(when { preview && PreviewFlags.screen == "imagestudio-ref" -> ImageStudioTab.Reference; preview && PreviewFlags.screen == "imagestudio-styles" -> ImageStudioTab.Styles; else -> ImageStudioTab.Aspect }) }
    var showVideoStudioModal by remember { mutableStateOf(preview && PreviewFlags.screen == "videostudio") }
    LaunchedEffect(type) {
        if (type != "text" && type != "general" && type != "document") showDocSettings = false
        if (type != "image") { showImageSettings = false; showImageStudioModal = false }
        if (type != "video") { showVideoSettings = false; showVideoStudioModal = false }
    }
    val scope = rememberCoroutineScope(); val list = rememberLazyListState()
    var pendingEdit by remember(chatIdIn) { mutableStateOf<Msg?>(null) }
    var composerBeforeEdit by remember(chatIdIn) { mutableStateOf<String?>(null) }
    var quote by remember(chatIdIn) { mutableStateOf<Msg?>(if (preview && PreviewFlags.screen == "reply") sample.lastOrNull { it.role == "assistant" } else null) }; val queued = remember(chatIdIn) { mutableStateListOf<String>().apply { if (preview && PreviewFlags.screen == "steer") add(tr(R.string.ix_sample_steer)) } }; var hl by remember(chatIdIn) { mutableStateOf<Long?>(null) }; var activeMsgBar by remember(chatIdIn) { mutableStateOf<Long?>(null) }
    var seenCount by remember { mutableIntStateOf(msgs.size) }; var userScrolled by remember { mutableStateOf(false) }
    LaunchedEffect(list.canScrollForward, msgs.size) { if (!list.canScrollForward) seenCount = msgs.size }
    LaunchedEffect(Unit) { snapshotFlow { list.isScrollInProgress }.collect { if (it) userScrolled = true } }
    LaunchedEffect(QuoteBus.pending) { QuoteBus.pending?.let { quote = Msg("assistant", it); QuoteBus.take(); ComposerFocus.request() } }
    val unreadAnchor = if (userScrolled && list.canScrollForward && seenCount in 0 until msgs.size) {
        (seenCount until msgs.size).firstOrNull { msgs[it].role == "assistant" } ?: -1
    } else -1
    if (preview && PreviewFlags.screen == "steer") LaunchedEffect(Unit) { kotlinx.coroutines.delay(50); list.scrollToItem(maxOf(0, list.layoutInfo.totalItemsCount - 1)); list.scrollBy(4000f) }
    if (preview && PreviewFlags.screen == "react-only") LaunchedEffect(Unit) { sample.lastOrNull { it.role == "user" }?.let { Reactions.map[it.id] = "👍" } }
    if (preview && PreviewFlags.screen in listOf("reply", "react", "steer")) LaunchedEffect(Unit) { sample.firstOrNull { it.role == "user" }?.let { Reactions.map[it.id] = "❤️" }; sample.lastOrNull { it.role == "assistant" }?.let { Reactions.map[it.id] = "👍" } }
    LaunchedEffect(hl) { if (hl != null) { kotlinx.coroutines.delay(1400); hl = null } }
    // Follow the stream only while the reader is at the bottom; a new message from the user always brings the view down.
    var lastCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(msgs.size, msgs.lastOrNull()?.text?.length, busy) { if (msgs.isEmpty()) return@LaunchedEffect
        val li = list.layoutInfo; val nearEnd = (li.visibleItemsInfo.lastOrNull()?.index ?: 0) >= li.totalItemsCount - 2
        val grew = msgs.size != lastCount; lastCount = msgs.size
        if (nearEnd || (grew && msgs.last().role == "user") || li.totalItemsCount == 0) {
            val target = maxOf(0, list.layoutInfo.totalItemsCount - 1)
            // During an active stream use a direct jump (cheap, no animation fight);
            // animate only for a settled new message so the user can still scroll up mid-stream.
            if (busy) list.scrollToItem(target) else list.animateScrollToItem(target)
        }
    }
    LaunchedEffect(chatIdIn) { val id = chatIdIn ?: return@LaunchedEffect; if (preview) return@LaunchedEffect
        if (skipRemoteLoad) { loading = false; return@LaunchedEffect }
        runCatching { Backend.remoteMessages(id) }.onSuccess { r ->
            val mapped = r.map { m -> val u = m.optJSONObject("usage"); val uCost = u?.optJSONObject("cost"); val det = usageDetail(u); val role = if (m.optString("role") == "user") "user" else "assistant"; val content = if (role == "user" || findMedia(m).isEmpty()) m.optString("content") else dedupeRepeatedParagraphs(m.optString("content")); val msg = Msg(role, content, media = findMedia(m), remoteId = m.optString("_id").ifBlank { null },
            cost = m.optDouble("costInPoints").takeIf { !m.isNull("costInPoints") && !it.isNaN() }
                ?: u?.optDouble("charged")?.takeIf { !u.isNull("charged") && !it.isNaN() }
                ?: uCost?.optDouble("points")?.takeIf { !uCost.isNull("points") && !it.isNaN() }, tokIn = u?.optInt("inputTokens")?.takeIf { !u.isNull("inputTokens") } ?: det.prompt.takeIf { it > 0 }, tokOut = u?.optInt("outputTokens")?.takeIf { !u.isNull("outputTokens") } ?: det.visibleOutput.takeIf { it > 0 },
            costInfo = CostParse.fromMessage(m),
            thinkMs = m.optLong("thinkMs").takeIf { it > 0 }, searches = m.optInt("searches"), balanceAfter = null, thought = m.optString("thought"), memoryNotes = notesFromJson(m),
            routeCards = routeCardsFromJson(m.optJSONArray("routeCards")))
            if (u != null) MsgExtrasStore.setUsageCost(msg.id, u)
            MsgExtrasStore.setRouteCards(msg.id, msg.routeCards)
            routeTurnInfoFromJson(m.optJSONObject("routeParams"))?.let { MsgExtrasStore.setRouteInfo(msg.id, it) }
            m.optJSONObject("uiBillingReceipt")?.let { rJson ->
                UiBillingReceipt.fromJson(rJson)?.let { MsgExtrasStore.setUiReceipt(msg.id, it, rJson) }
            }
            m.optJSONObject("computerUse")?.let { cu ->
                val parsed = ComputerUseData.fromJson(cu)
                MsgExtrasStore.setComputerUse(msg.id, parsed, cu)
            }
            extractComputerSessionId(m)?.let { MsgExtrasStore.setComputerSessionId(msg.id, it) }
            val restoredSites = SearchSourcesStore.restoreFromMessageJson(appCtx, id, msg.id, msg.remoteId, msg.text, m)
            if (restoredSites > 0) msg.copy(searches = restoredSites) else msg }
            if (msgs.isEmpty()) { msgs.addAll(mapped); restoreReactions(r, msgs) }
            ChatCache.putThreadWithUsage(appCtx, id, type, mapped.firstOrNull { it.role == "user" }?.text?.take(48).orEmpty(), mapped)
        }.onFailure { e ->
            val saved = ChatCache.threadWithUsage(appCtx, id)
            if (saved.isNotEmpty()) {
                if (msgs.isEmpty()) msgs.addAll(saved)
                msgs.add(Msg("assistant", if (Lang.en) "Showing the copy saved on this phone." else "عم نعرض النسخة المحفوظة على هالجهاز.", "note"))
            } else msgs.add(Msg("assistant", if (!Net.online) (if (Lang.en) "This chat isn't saved on this phone yet." else "هاي المحادثة لسا مو محفوظة على هالجهاز.")
                else humanError(e, "ما قدرنا نحمّل المحادثة", "Couldn't load the chat"), "note"))
        }
        val resumedBgJob = runCatching { BgGenJobs.checkRemoteForChat(appCtx, id) }.getOrDefault(false)
        if (wasRestored && !resumedBgJob && !busy && job?.isActive != true && BgGenJobs.activeForChat(id) == null && msgs.lastOrNull()?.role == "user" && Reactions.map[msgs.last().id] == null) {
            msgs.add(Msg("assistant", if (Lang.en) "The reply was interrupted when the app closed — tap retry to continue" else "انقطع الرد لما سكّرت التطبيق — اضغط إعادة لنكمّل", "error"))
        }
        loading = false }
    LaunchedEffect(remoteId, msgs.size, busy, loading) {
        if (preview || temp || busy || loading) return@LaunchedEffect
        val id = remoteId ?: return@LaunchedEffect
        if (msgs.none { it.role == "user" }) return@LaunchedEffect
        kotlinx.coroutines.delay(800)
        ChatCache.putThreadWithUsage(ctx, id, type, msgs.firstOrNull { it.role == "user" }?.text?.take(48).orEmpty(), msgs.toList())
    }

    val files = remember(chatIdIn) { mutableStateListOf<JSONObject>().apply { if (preview && PreviewFlags.screen == "attach") add(JSONObject().put("name", tr(R.string.s_d1560145))) } }
    val thumbs = remember(chatIdIn) { mutableStateMapOf<Long, android.graphics.Bitmap>() }
    val prog = remember(chatIdIn) { mutableStateMapOf<Long, Float>() }
    val progBytes = remember(chatIdIn) { mutableStateMapOf<Long, Pair<Long, Long>>() }
    val uploadErrs = remember(chatIdIn) { mutableStateMapOf<Long, String>() }
    val loads = remember(chatIdIn) { mutableStateMapOf<Long, kotlinx.coroutines.Job>() }
    val uploadedFiles = remember(chatIdIn) { HashMap<Long, Backend.UploadedFile>() }
    val sourceUris = remember(chatIdIn) { HashMap<Long, Triple<android.net.Uri, String, String>>() }
    // The bytes that will be sent. Kept off snapshot state: a multi-megabyte string in the chip list is what made the row pop in fully formed.
    val payloads = remember(chatIdIn) { HashMap<Long, String>() }
    androidx.compose.runtime.DisposableEffect(chatIdIn) {
        onDispose { loads.values.forEach { it.cancel() } }
    }
    fun takeUri(u: android.net.Uri, fallbackName: String, fallbackMime: String, retryId: Long? = null) {
        val cr = ctx.contentResolver
        val mime0 = cr.getType(u) ?: fallbackMime
        val meta = uriMeta(cr, u, fallbackName)
        val name = meta.name
        val mime = if (mime0 == "application/octet-stream" && name.endsWith(".svg", true)) "image/svg+xml" else mime0
        val max = 15_000_000 - 1
        if (meta.size > max) {
            android.widget.Toast.makeText(ctx, tr(R.string.s_f54beaa5), android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val id = retryId ?: System.nanoTime()
        sourceUris[id] = Triple(u, fallbackName, fallbackMime)
        uploadErrs.remove(id)
        val existingIdx = files.indexOfFirst { it.optLong("id") == id }
        val loadingObj = JSONObject().put("id", id).put("name", name).put("mimeType", mime).put("loading", true)
        if (existingIdx >= 0) files[existingIdx] = loadingObj else files.add(loadingObj)
        prog[id] = 0f
        if (meta.size > 0) progBytes[id] = 0L to meta.size
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        loads.remove(id)?.cancel()
        val job = AppScope.scope.launch {
            val parent = this
            val gate = java.util.concurrent.atomic.AtomicLong(0)
            val thumbJob = launch(kotlinx.coroutines.Dispatchers.IO) {
                val b = runCatching { peekThumb(appCtx, u, mime) }.getOrNull() ?: return@launch
                withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    if (isActive && thumbs[id] == null && files.indexOfFirst { it.optLong("id") == id } >= 0) thumbs[id] = b
                }
            }
            // Phase 1: read file bytes from device + preview decode (0% -> 10%)
            val readRes = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val bytes = readCapped(cr, u, max, meta.size) { read, total ->
                        val now = android.os.SystemClock.uptimeMillis()
                        val prev = gate.get()
                        if ((now - prev >= 80 || (read >= total && total > 0)) && gate.compareAndSet(prev, now)) {
                            val f = if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) * 0.10f else 0.05f
                            parent.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                if (files.indexOfFirst { it.optLong("id") == id && it.optBoolean("loading") } >= 0) {
                                    prog[id] = f
                                    if (total > 0) progBytes[id] = (read / 10L) to total
                                }
                            }
                        }
                    }
                    val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    val excerpt = fileExcerpt(name, mime, bytes)
                    val frame = if (mime.startsWith("image") && !mime.contains("svg")) decodePreview(bytes) else null
                    Triple(bytes, Triple(b64, excerpt, frame), bytes.size.toLong())
                }
            }
            thumbJob.join()
            if (!isActive) return@launch
            val i0 = files.indexOfFirst { it.optLong("id") == id }
            if (i0 < 0) { loads.remove(id); prog.remove(id); progBytes.remove(id); return@launch }
            val readData = readRes.getOrNull()
            if (readData == null) {
                loads.remove(id); prog.remove(id); progBytes.remove(id); sourceUris.remove(id)
                files.removeAt(i0); thumbs.remove(id)
                android.widget.Toast.makeText(appCtx, if (readRes.exceptionOrNull()?.message == "big") tr(R.string.s_f54beaa5) else tr(R.string.s_e7b2485a), android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            val (bytes, payloadTriple, totalSize) = readData
            if (thumbs[id] == null) payloadTriple.third?.let { thumbs[id] = it } else payloadTriple.third?.recycle()
            prog[id] = 0.10f
            progBytes[id] = 0L to totalSize

            // Phase 2: real server upload with live bytes sent / total progress (10% -> 100%), throttled like phase 1.
            val upGate = java.util.concurrent.atomic.AtomicLong(0)
            val upRes = if (preview) {
                Result.success(Backend.UploadedFile("preview:$name", null, totalSize))
            } else {
                runCatching {
                    Backend.uploadFileWithProgress(name, mime, bytes, purpose = type.ifBlank { "chat" }) { sent, total ->
                        val now = android.os.SystemClock.uptimeMillis()
                        val prev = upGate.get()
                        if ((now - prev >= 80 || (sent >= total && total > 0L)) && upGate.compareAndSet(prev, now)) {
                            val frac = if (total > 0L) (0.10f + 0.90f * (sent.toFloat() / total.toFloat())).coerceIn(0.10f, 0.99f) else -1f
                            parent.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                if (files.indexOfFirst { it.optLong("id") == id && it.optBoolean("loading") } >= 0) {
                                    prog[id] = frac
                                    progBytes[id] = sent to total
                                }
                            }
                        }
                    }
                }
            }
            if (!isActive) return@launch
            loads.remove(id); prog.remove(id); progBytes.remove(id)
            val i = files.indexOfFirst { it.optLong("id") == id }
            if (i < 0) return@launch
            val uploaded = upRes.getOrNull()
            if (uploaded == null) {
                val errMsg = humanError(upRes.exceptionOrNull() ?: Exception("upload_failed"))
                uploadErrs[id] = errMsg
                files[i] = JSONObject().put("id", id).put("name", name).put("mimeType", mime).put("loading", false)
                android.widget.Toast.makeText(appCtx, errMsg, android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            uploadErrs.remove(id)
            uploadedFiles[id] = uploaded
            // Keep the bytes for the /api/generate `files` entry: the server only
            // reads inline `data` into the model and never resolves url/fileId.
            payloads[id] = payloadTriple.first
            files[i] = JSONObject()
                .put("id", id)
                .put("name", name)
                .put("mimeType", mime)
                .put("loading", false)
                .apply {
                    if (uploaded.url.isNotBlank()) put("url", uploaded.url)
                    uploaded.fileId?.let { put("fileId", it) }
                    payloadTriple.second?.let { put("excerpt", it) }
                }
            runCatching { Haptic.confirm(view) }
        }
        loads[id] = job
    }
    var tmpl by remember { mutableStateOf<Tmpl?>(null) }; var showTmpl by remember { mutableStateOf(preview && PreviewFlags.screen == "templates") }; var attachMenu by remember { mutableStateOf(false) }; var showAttachSkills by remember { mutableStateOf(false) }
    var risk by remember { mutableStateOf<Pair<String, JSONObject?>?>(if (preview && PreviewFlags.screen == "textrisk") tr(R.string.s_81c978d5) to JSONObject().put("wordCount", 3).put("extractedText", tr(R.string.s_34667a1f)) else null) }
    val favs = remember { mutableStateListOf<String>() }; val votes = remember { mutableStateMapOf<String, String>() }
    var fb by remember { mutableStateOf<Pair<Msg, String>?>(if (preview && PreviewFlags.screen == "feedback") Msg("assistant", "") to "down" else null) }
    LaunchedEffect(Unit) { if (!preview) runCatching { Backend.fsQuery("favorites", mapOf("ownerId" to (Backend.uid ?: ""))).map { it.optString("messageId") } }.onSuccess { favs.addAll(it) } }
    fun toggleFav(m: Msg) { val mid = m.remoteId ?: return; val did = "${Backend.uid}_$mid"; val on = mid in favs
        if (on) favs.remove(mid) else favs.add(mid); haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { runCatching { if (on) Backend.fsDelete("favorites", did) else Backend.fsSet("favorites", did, JSONObject().put("messageId", mid).put("ownerId", Backend.uid).put("userId", Backend.uid).put("createdAt", System.currentTimeMillis())) } } }
    var editSrc by remember(chatIdIn) { mutableStateOf<String?>(null) }; var mask by remember(chatIdIn) { mutableStateOf<String?>(null) }
    var editingMessageId by remember(chatIdIn) { mutableStateOf<Long?>(null) }
    var editInstruction by remember(chatIdIn) { mutableStateOf("") }
    var selectedCoord by remember(chatIdIn) { mutableStateOf<ImageCoord?>(null) }
    var inpaintImageUrl by remember(chatIdIn) { mutableStateOf<String?>(null) }
    var inpaintMsgId by remember(chatIdIn) { mutableStateOf<Long?>(null) }
    var isLiveCallActive by remember { mutableStateOf(preview && PreviewFlags.screen == "live-overlay") }
    var activeClarificationKind by remember {
        mutableStateOf<ClarificationKind?>(
            when {
                preview && PreviewFlags.screen == "clarify-github" -> ClarificationKind.GITHUB
                preview && PreviewFlags.screen == "clarify-arch" -> ClarificationKind.ARCHITECTURE
                else -> null
            }
        )
    }
    var showMicroDetailsModal by remember { mutableStateOf(preview && PreviewFlags.screen == "micro-details") }
    var liveCallDraft by remember {
        mutableStateOf<LiveCallDraftState?>(
            if (preview && PreviewFlags.screen == "live-overlay") {
                LiveCallDraftState(
                    userText = if (Lang.en) "Help me plan my day tomorrow" else "أنا بدي أرتّب يومي بكرة",
                    userDraftText = if (Lang.en) "Help me plan my day tomorrow" else "أنا بدي أرتّب يومي بكرة",
                    corrections = listOf(SpellCorrectionItem("انا", "أنا"), SpellCorrectionItem("بكره", "بكرة")),
                    assistantStreamingText = if (Lang.en) "Sure! Let's start with your first appointment." else "أكيد! خلّينا نبدأ بأول موعد عندك الصبح.",
                    status = "processing",
                )
            } else null
        )
    }
    LaunchedEffect(chatIdIn) {
        if (!(preview && PreviewFlags.screen == "live-overlay")) {
            isLiveCallActive = false
            liveCallDraft = null
        }
        if (!(preview && PreviewFlags.screen in listOf("clarify-github", "clarify-arch"))) {
            activeClarificationKind = null
        }
    }
    LaunchedEffect(liveCallDraft?.userDraftText, liveCallDraft?.assistantStreamingText, liveCallDraft?.status) {
        val d = liveCallDraft
        if (isLiveCallActive && d != null && (d.userDraftText.isNotBlank() || d.assistantStreamingText.isNotBlank() || d.status == "processing")) {
            val lastIdx = maxOf(0, list.layoutInfo.totalItemsCount - 1)
            runCatching { list.animateScrollToItem(lastIdx) }
        }
    }
    LaunchedEffect(preview) {
        if (preview && PreviewFlags.screen == "computer-use") {
            val target = msgs.lastOrNull { it.role == "assistant" }
            if (target != null) {
                MsgExtrasStore.setComputerUse(
                    target.id,
                    ComputerUseData(
                        success = true,
                        targetUrl = "https://naje.ai",
                        pageTitle = if (Lang.en) "Naje Workspace" else "مساحة عمل ناجي",
                        steps = listOf(
                            ComputerActionStep(1, "navigate", reasoning = if (Lang.en) "Opened target URL" else "فتح الرابط المطلوب"),
                            ComputerActionStep(2, "screenshot", reasoning = if (Lang.en) "Captured viewport" else "التقاط لقطة الشاشة"),
                        ),
                        durationMs = 2400L,
                    ),
                )
            }
        } else if (preview && PreviewFlags.screen == "receipt-open") {
            val target = msgs.lastOrNull { it.role == "assistant" }
            if (target != null && MsgExtrasStore.uiReceipt(target.id) == null) {
                MsgExtrasStore.setUiReceipt(
                    target.id,
                    UiBillingReceipt(
                        receiptId = "rcpt_1763665200_a8f2k",
                        timestamp = System.currentTimeMillis(),
                        grandTotal = 4.258,
                        currency = "نقطة",
                        breakdown = UiBillingBreakdown(
                            code = UiBillingCodeBreakdown(tokens = 6420, inputTokens = 1820, outputTokens = 4600, cost = 0.898),
                            images = UiBillingMediaBreakdown(count = 2, cost = 3.36, slots = listOf("gen-hero", "gen-feature")),
                            videos = UiBillingMediaBreakdown(),
                        ),
                    ),
                )
            }
        }
    }
    var versions by remember(chatIdIn) { mutableStateOf(preview && PreviewFlags.screen == "versions") }
    var paywall by remember { mutableStateOf(preview && PreviewFlags.screen == "paywall") }; var pendingPaywall by remember { mutableStateOf(false) }
    LaunchedEffect(busy, pendingPaywall) { if (!busy && pendingPaywall) { pendingPaywall = false; paywall = true } }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { takeUri(it, if (Lang.en) "File" else "ملف", "application/octet-stream") } }
    val galleryPicker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        uris.forEach { takeUri(it, if (Lang.en) "Photo" else "صورة", "image/jpeg") } }
    var showFullScreenCamera by remember { mutableStateOf(false) }
    val camPerm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showFullScreenCamera = true
        else android.widget.Toast.makeText(ctx, if (Lang.en) "Allow camera permission from Settings" else "لازم تسمح للكاميرا من الإعدادات", android.widget.Toast.LENGTH_SHORT).show()
    }
    fun openCamera() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) showFullScreenCamera = true
        else camPerm.launch(android.Manifest.permission.CAMERA)
    }
    SystemEntry.bindComposer(onText = { input = it }, onFile = { takeUri(it, if (Lang.en) "File" else "ملف", "application/octet-stream") }, onCamera = { openCamera() })
    val dictation = rememberNajeDictation(input, ::setInput)
    // NAJE reactions in WebChat come solely from the turn's server router (Backend.decide -> d.react):
    // no duplicate per-message Converse.turn LLM call (WebChat-1-139) and no client-side suggestReaction
    // emoji attributed to NAJE (BuildWebChrome-70).
    fun clearPendingUsers(matchText: String? = null, matchQuoteId: Long? = null) {
        for (idx in msgs.indices) {
            val m = msgs[idx]
            if (m.role == "user" && m.kind == "pending") {
                val ok = when {
                    matchQuoteId != null -> m.quoteId == matchQuoteId
                    matchText != null -> m.text == matchText
                    else -> true
                }
                if (ok) {
                    msgs[idx] = m.copy(kind = "user")
                    if (matchText != null || matchQuoteId != null) break
                }
            }
        }
    }
    fun send(t0: String, resend: Boolean = false, ack: Boolean = false, forceModel: String? = null, asIs: Boolean = false, retryMessageId: Long? = null, routeOverride: NajeRoute? = null, carriedFiles: JSONArray? = null) {
        val raw = t0.trim(); if (raw.isEmpty() && files.isEmpty() && editSrc == null && (carriedFiles == null || carriedFiles.length() == 0)) return
        SessionGreeting.shown = true
        if (!preview && studioLocked(type)) { paywall = true; return }
        val queueable = !temp && pendingEdit == null && (type == "text" || type == "general" || type.isBlank()) && files.isEmpty() && editSrc == null && tmpl?.requiresPhoto != true
        if (!preview && !Net.online) {
            if (queueable) {
                val q0 = if (asIs) null else quote
                val stored = buildQuotedPrompt(q0?.text?.take(600), raw)
                val id = Outbox.add(ctx, remoteId, type.ifBlank { "text" }, stored)
                if (!resend) {
                    if (!asIs) quote = null
                    val um = Msg("user", raw, kind = "pending", quote = q0?.text?.take(140), quoteId = id)
                    msgs.add(um)
                    RetryOnReconnect.track(ctx, id, remoteId, type, um.id) {
                        val i = msgs.indexOfFirst { it.id == um.id }
                        if (i >= 0) msgs[i] = um.copy(kind = "user")
                    }
                    if (!asIs) input = ""
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                return
            }
            android.widget.Toast.makeText(ctx, if (Lang.en) "This needs a connection." else "هذا يحتاج اتصال.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        // GC-019 (Chat.tsx handleSend): first-recharge gate for video / image Pro / text Max / ui Max. Re-read users/{uid} first so a
        // fresh top-up is never refused from a stale flag; the input stays and a card offers «اشحن رصيدك».
        val topupType = routeOverride?.effectiveChatType() ?: type
        val topupModel = routeOverride?.image?.let { if (routeOverride.isUltraImageEndpoint()) "ultra" else NajeRoute.mapImageTierToModel(it.tier) } ?: forceModel
        if (!preview) firstTopupBlock(topupType, st, topupModel)?.let {
            AppScope.scope.launch {
                UserTier.load()
                val still = firstTopupBlock(topupType, st, topupModel)
                if (still == null) send(t0, resend, ack, forceModel, asIs, retryMessageId, routeOverride, carriedFiles)
                else { runCatching { Haptic.reject(view) }; msgs.add(firstTopupCard(still).toMsg()) }
            }
            return
        }
        // Queued follow-up messages while a job is running: show as pending under the user bubble; never insert auto/system ack replies.
        val aboutRunning = !detached || Regex("(?i)(غيّر|غير |عدّل|عدل |بدّل|بدل |ضيف|أضف|اضف|احذف|شيل|الملف|التقرير|المستند|الصورة|الفيديو|وقّف|وقف|كنسل|الغي|ألغ|\\b(change|edit|add|remove|make it|the (file|report|doc|document|pdf|image|video)|stop|cancel)\\b)").containsMatchIn(raw)
        if (busy && detached && aboutRunning) {
            input = ""
            val um = Msg("user", raw, kind = "pending")
            msgs.add(um)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            AppScope.scope.launch {
                val action = runCatching { Backend.v1("/decide", JSONObject().put("task", "interrupt").put("text", raw)).optString("action") }.getOrNull() ?: "steer"
                if (!busy && !detached) {
                    clearPendingUsers(matchText = raw)
                    send(raw, resend = true)
                    return@launch
                }
                if (action == "stop") {
                    job?.cancel()
                    msgs.remove(um)
                    if (held.isNotEmpty()) { queued.addAll(0, held.toList()); held.clear() }
                    detached = false; busy = false; activity = null; syncBgWork()
                    return@launch
                }
                held.add(raw)
            }
            return
        }
        if (busy && aboutRunning) {
            input = ""
            val um = Msg("user", raw, kind = "pending")
            msgs.add(um)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            AppScope.scope.launch {
                val action = runCatching { Backend.v1("/decide", JSONObject().put("task", "interrupt").put("text", raw)).optString("action") }.getOrNull() ?: "steer"
                if (!busy && !detached) {
                    clearPendingUsers(matchText = raw)
                    send(raw, resend = true)
                    return@launch
                }
                if (action == "stop") {
                    job?.cancel()
                    msgs.remove(um)
                    if (held.isNotEmpty()) { queued.addAll(0, held.toList()); held.clear() }
                    busy = false; activity = null; detached = false; syncBgWork()
                    return@launch
                }
                queued.add(raw)
            }
            return }
        if (busy && detached) {
            input = ""
            msgs.add(Msg("user", raw, kind = "pending"))
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            held.add(raw)
            return
        }
        // Billing guard: never run two paid generations concurrently. Text steering
        // is queued above; any other send while busy (e.g. a stale retry) must stop here.
        if (busy && !isTextChat(type)) return
        if (files.any { it.optBoolean("loading") } || uploadErrs.isNotEmpty()) {
            android.widget.Toast.makeText(ctx, if (Lang.en) "Please wait for the upload to finish." else "انتظر اكتمال الرفع.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val q = if (asIs) null else quote
        if (!asIs) quote = null
        val t = buildQuotedPrompt(q?.text?.take(600), raw)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (tmpl?.requiresPhoto == true && files.isEmpty() && editSrc == null) { android.widget.Toast.makeText(ctx, tr(R.string.s_e35d3500), android.widget.Toast.LENGTH_SHORT).show(); return }
        // Apply pendingEdit only after every validation/online/spend/attachment gate has passed so failures never delete history.
        pendingEdit?.let { target ->
            val dropped = removeFromAndAfter(msgs, target)
            pendingEdit = null
            composerBeforeEdit = null
            if (dropped.isNotEmpty()) AppScope.scope.launch { deleteRemoteMessages(dropped) }
        }
        val src = editSrc; val sentMask = mask; val sentCoord = selectedCoord
        editSrc = null; mask = null; editingMessageId = null; inpaintMsgId = null; selectedCoord = null
        // Web parity: the model only sees inline `data`. The uploaded url/fileId
        // stay on the entry as storage references, never as the model input.
        val sentFiles = carriedFiles ?: buildGenerateFilesParam(
            files.filter { !it.optBoolean("loading") }.map { o ->
                val fid = o.optLong("id")
                val up = uploadedFiles[fid]
                OutgoingGenerateFile(
                    name = o.optString("name"),
                    mimeType = o.optString("mimeType"),
                    base64 = payloads[fid]?.takeIf { it.isNotBlank() } ?: o.optString("data").takeIf { it.isNotBlank() },
                    url = up?.url?.takeIf { it.isNotBlank() } ?: o.optString("url").takeIf { it.isNotBlank() },
                    fileId = up?.fileId ?: o.optString("fileId").takeIf { it.isNotBlank() },
                    path = o.optString("path").takeIf { it.isNotBlank() },
                )
            },
            sourceImageDataUrl = src,
        )
        val fileNames = if (carriedFiles != null) (0 until carriedFiles.length()).mapNotNull { carriedFiles.optJSONObject(it)?.optString("name")?.takeIf(String::isNotBlank) } else files.map { it.optString("name") }
        val files0 = files.toList(); files.clear(); thumbs.clear(); prog.clear(); progBytes.clear(); uploadErrs.clear(); uploadedFiles.clear(); sourceUris.clear(); payloads.clear()
        val fileBody = files0.mapNotNull { it.optString("excerpt").takeIf { s -> s.isNotBlank() } }.joinToString("\n\n").take(16000)
        if (!resend) { val upImgs = (0 until sentFiles.length()).map { sentFiles.getJSONObject(it) }.filter { it.optString("mimeType").startsWith("image/") && it.optString("name") != "source_image.png" }.map { f ->
                val remoteUrl = f.optString("url").takeIf { it.startsWith("http") }
                remoteUrl ?: f.optString("data").let { d -> if (d.startsWith("data:")) d else "data:${f.optString("mimeType")};base64,$d" }
            }
            val um = Msg("user", raw, media = upImgs, attach = fileNames.filterNot { nm -> files0.any { it.optString("name") == nm && it.optString("mimeType").startsWith("image/") } }, quote = q?.text?.take(140), quoteId = q?.id, fileBody = fileBody); msgs.add(um)
        }; if (!asIs) input = ""; busy = true; activity = null
        slow = false; polling = false
        if (!preview && !temp) {
            val rid = remoteId
            if (rid != null) LiveChats.put(rid, liveHolder) else LiveChats.activePending = liveHolder
        }
        if (!preview) syncBgWork()
        job = AppScope.scope.launch {
            if (preview) { busy = false; return@launch }
            val liveId = "turn-${System.nanoTime()}"
            var track = false
            var endStatus = "done"
            var aborted = false
            try {
            // G2-104 + standing rule: show active work inside the header bot icon (BgHeaderIcon) from the first moment of the turn.
            track = true; workerId = liveId; workerSection = type.ifBlank { "text" }
            WorkLive.begin(liveId, takeFocus = BgTasks.running == 0)
            BgTasks.start(liveId, workerSection, raw.take(140), stop = { job?.cancel() })
            BgTasks.update(liveId, listOf(if (Lang.en) "Thinking" else "جارٍ التفكير"))
            syncBgWork()
            // General chat: the server's text model decides the tool/model/quality/size (free text turn). Heuristic only if that call fails.
            val routedDecision = routeOverride?.let { route ->
                when {
                    route.image != null -> Decision(
                        "image",
                        model = if (route.isUltraImageEndpoint()) "ultra" else NajeRoute.mapImageTierToModel(route.image.tier),
                        quality = NajeRoute.mapImageQualityToSettings(route.image.quality),
                        size = route.image.aspectRatio,
                        prompt = t,
                        byModel = true,
                    )
                    route.video != null -> Decision(
                        "video",
                        model = NajeRoute.mapVideoTierToModel(route.video.tier),
                        size = route.video.aspectRatio,
                        prompt = t,
                        byModel = true,
                    )
                    route.voice != null -> Decision(
                        "voice",
                        voice = route.voice.voice,
                        prompt = route.voice.text.ifBlank { t },
                        byModel = true,
                    )
                    route.file != null -> Decision(
                        "document",
                        docFormat = if (route.file.format == "xlsx") "csv" else route.file.format,
                        slides = route.file.slides,
                        prompt = t,
                        byModel = true,
                    )
                    else -> null
                }
            }
            val d: Decision = routedDecision ?: if (src != null) Decision("image", size = editRatio ?: st.aspect, prompt = t).also { editRatio = null }
                else if (isTextChat(type) && st.textDocType != "none") Decision("document", docFormat = st.textDocType, slides = st.slides.toIntOrNull(), pages = st.pages.toIntOrNull(), prompt = t)
                else if (isTextChat(type)) {
                activity = if (Lang.en) "Thinking" else "جارٍ التفكير"
                val still = async { kotlinx.coroutines.delay(3500); if (activity == (if (Lang.en) "Thinking" else "جارٍ التفكير")) { val lbl = if (Lang.en) "Still thinking" else "ما زلت أفكر"; activity = lbl; BgTasks.update(liveId, listOf(lbl)) } }
                try {
                    Backend.decide(t, fileNames.isNotEmpty())
                        ?: kotlinx.coroutines.withTimeoutOrNull(4_000) { serverRoute(t) }
                        ?: Decision("text", prompt = t)
                } finally { still.cancel() }
            } else if (type == "document" && st.docFormat == "none") Decision("text", prompt = t)
            else Decision(if (type == "document") "document" else type, prompt = t)
            // Smart reaction: the router model judged this message needs no reply ("تمام", "ok", thanks) → react on it instead of answering.
            if (isTextChat(type) && !resend && d.react != null && fileNames.isEmpty()) { msgs.lastOrNull { it.role == "user" }?.let { um -> Reactions.set(appCtx, um, d.react, fromNaje = true)
                    // Keep it in history like any turn: the user's message, carrying Naje's reaction (web reads messages.reaction).
                    val cid = remoteId ?: (if (temp) null else runCatching { Backend.newChat(type, t.take(40)) }.getOrNull()?.also { assignRemoteId(it) })
                    cid?.let { c -> runCatching { val mid = Backend.saveMessage(c, "user", t, JSONObject().put("reaction", d.react).put("reactedBy", "naje"))
                        val i = msgs.indexOfFirst { it.id == um.id }; if (i >= 0) msgs[i] = um.copy(remoteId = mid) } } }
                runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }; busy = false; activity = null; return@launch }
            // Background work only for a real image / video / file the user explicitly asked for; everything else answers inline.
            val et = resolveChatTool(type, src, d.tool, routeOverride)
            if (et == "video" && isTextChat(type) && routeOverride == null) { busy = false; activity = null
                msgs.add(Msg("assistant", tr(R.string.s_dce9de14), videoPrompt = t)); return@launch }
            if (et != "text") {
                WorkLive.begin(liveId); workerSection = et; detached = true
                BgTasks.start(liveId, et, raw.take(140), stop = { job?.cancel() })
                syncBgWork()
            }
            val use = if (isTextChat(type) && et != "text") GenSettings().apply { textTier = st.textTier; uiTier = st.textTier; grounding = st.grounding
                d.model?.takeIf { m -> IMAGE_MODELS.any { it.id == m } }?.let { imageModel = it }; imageQuality = if (GenPricing.isLiteImageModel(imageModel)) "standard" else (d.quality?.takeIf { q -> IMAGE_QUALITY.any { it.id == q } } ?: "standard")
                aspect = d.size?.takeIf { z -> (src != null && Regex("^\\d+:\\d+$").matches(z)) || ASPECTS.any { it.id == z } } ?: "1:1"; docFormat = d.docFormat ?: "deck"; d.slides?.let { slides = it.toString() }; d.pages?.let { pages = it.toString() }
                d.voice?.takeIf { v -> VOICES.any { it.id == v } }?.let { voice = it }
                routeOverride?.applyToTempSettings(this) } else st
            val effectiveGrounding = st.grounding || (isTextChat(type) && d.search)
            val history = JSONArray().apply { msgs.dropLast(1).filter { shouldIncludeInModelHistory(it) }.takeLast(8).forEach { put(JSONObject().put("role", if (it.role == "user") "user" else "assistant").put("content", it.memoryText().take(2000))) } }
            val id = remoteId ?: (if (temp) null else runCatching { Backend.newChat(type, t.take(40)) }.getOrNull()?.also { assignRemoteId(it) })
            val userMessageId = retryMessageId ?: msgs.lastOrNull { it.role == "user" }?.id ?: 0L
            id?.let { RetryOnReconnect.saveUserMessageOrRetry(it, t, userMessageId, checkExisting = resend) }
            val clientAssistantMsgId = if (id != null && !temp) RetryOnReconnect.assistantDocId(id, userMessageId) else null
            var assistantDocId = clientAssistantMsgId
            val tp = tmpl; val finalPrompt = when { tp == null -> t; type == "video" -> "${tp.prompt} Subject: $t"
                type == "image" -> listOfNotNull(tp.prompt, IDENTITY_LOCK.takeIf { tp.requiresPhoto || sentFiles.length() > 0 }, QUALITY_ANCHOR, t.takeIf { it.isNotBlank() }?.let { "Additional User Details: $it" }, NEGATIVE_DIRECTIVES).joinToString("\n\n")
                else -> t }
            // Widget, craft, and rich-reply catalogs stay on the server and load only when the model calls find_capability.
            val effectivePrompt = routeOverride?.voice?.text?.takeIf { it.isNotBlank() } ?: finalPrompt
            val ultraImages = if (routeOverride?.isUltraImageEndpoint() == true) {
                (0 until sentFiles.length()).mapNotNull { idx ->
                    val file = sentFiles.optJSONObject(idx) ?: return@mapNotNull null
                    file.optString("data").takeIf { it.isNotBlank() }?.let { rawData ->
                        if (rawData.startsWith("data:")) rawData else "data:${file.optString("mimeType", "image/png")};base64,$rawData"
                    } ?: file.optString("url").takeIf { it.isNotBlank() }
                }
            } else emptyList()
            val routeRequest = routeOverride?.takeIf { it.handoff }?.toGenerateRequest(use, effectivePrompt, ultraImages)
            val ultraRoute = routeRequest?.endpoint == "/api/image/ultra"
            val body = routeRequest?.body ?: use.body(if (et == "document" || et == "general") "text" else et, effectivePrompt, id, history, sentFiles, clientAssistantMsgId = clientAssistantMsgId, enableGrounding = effectiveGrounding)
            if (!ultraRoute) {
                body.put("chatId", id).put("prompt", effectivePrompt).put("history", history).put("files", sentFiles)
                if (!clientAssistantMsgId.isNullOrBlank()) body.put("clientAssistantMsgId", clientAssistantMsgId)
                body.put("clientMessageId", RetryOnReconnect.userDocId(id, userMessageId))
                if (najeComputer.enabled) body.put("najeComputer", true)
                if (temp) body.put("temporary", true).put("skipMemory", true).put("saveHistory", false)
                if (ack) body.put("textRiskAcknowledged", true); forceModel?.let { body.put("model", it) }
                if (src != null) {
                    body.put("isEdit", true)
                    sentMask?.let { body.put("maskData", it) }
                    sentCoord?.let { c -> body.put("selectedCoord", JSONObject().put("x", c.x.toDouble()).put("y", c.y.toDouble())) }
                }
            }
            val uiEditPid = if (et == "ui" && st.uiMode != "plan") BuildPub.projectId(appCtx) else null
            val uiBaseVersion = if (et == "ui" && st.uiMode != "plan") BuildPub.currentVersion() else 0
            val uiPrevHtml = if (et == "ui" && st.uiMode != "plan") {
                BuildPub.html?.takeIf { it.isNotBlank() }
                    ?: msgs.dropLast(1).lastOrNull { it.role == "assistant" }?.let { parseUi(it.text).second }.orEmpty()
                    .ifBlank { if (uiEditPid != null) BuildPub.syntheticProjectShell(appCtx).orEmpty() else "" }
            } else ""
            val isUiEditRequest = et == "ui" && st.uiMode != "plan" && (uiEditPid != null || uiPrevHtml.isNotBlank())
            if (et == "ui" && st.uiMode != "plan") {
                if (uiEditPid != null) {
                    body.put("projectId", uiEditPid)
                    body.put("project_id", uiEditPid)
                    body.put("buildProjectId", uiEditPid)
                }
                if (uiBaseVersion > 0) {
                    body.put("currentVersion", uiBaseVersion)
                    body.put("current_version", uiBaseVersion)
                    body.put("baseVersion", uiBaseVersion)
                }
                if (uiPrevHtml.isNotBlank()) body.put("previousHtml", uiPrevHtml)
                if (isUiEditRequest) body.put("isEdit", true)
            }
            val live = Msg("assistant", "", routeCards = routeOverride?.cards.orEmpty()); msgs.add(live); var cur = live
            MsgExtrasStore.setRouteCards(live.id, live.routeCards)
            if (routeOverride != null && routeOverride.handoff) {
                MsgExtrasStore.setRouteInfo(live.id, RouteTurnInfo(routeOverride, t, sentFiles))
            }
            if (isTextChat(type) && et != "text" && src == null) {
                // The moment a background job starts, Naje Lite says so in one short Arabic line and the user keeps chatting.
                val what = when (et) { "image" -> "الصورة"; "video" -> "الفيديو"; "voice" -> "الصوت"; else -> "الملف" }
                val ack = Msg("assistant", if (Lang.en) "Got it — it's getting ready in the background. Keep chatting as usual." else "تمام، $what عم تجهز بالخلفية — كمّل حكي عادي")
                msgs.add(msgs.indexOfFirst { it.id == live.id }.coerceAtLeast(0), ack)
                launch { val line = kotlinx.coroutines.withTimeoutOrNull(6_000) { runCatching { Backend.v1("/decide", JSONObject().put("task", "bg_ack").put("text", t.take(500)).put("section", et)).optString("line") }.getOrNull() }
                    if (!line.isNullOrBlank() && !Lang.en) { val i = msgs.indexOfFirst { it.id == ack.id }; if (i >= 0) msgs[i] = msgs[i].copy(text = line) } }
            }
            if (detached && !(isTextChat(type) && et != "text")) {
                val i0 = msgs.indexOfFirst { it.id == cur.id }
                cur = cur.copy(steps = listOf(Step(if (et == "image") (if (Lang.en) "Naje is drawing…" else "ناجي عم يصوّر…") else tr(R.string.s_aef8ad6f), emptyList(), "running")))
                if (i0 >= 0) msgs[i0] = cur
            }
            if (isTextChat(type) && et != "text" && routeOverride == null) { val lbl = (chatTypeOf(et)?.label ?: chatTypeLabel(et)) + when (et) {
                    "image" -> " · ${use.modelLabel("image")} · ${use.imageQuality.uppercase()} · ${use.aspect}"
                    "document" -> " · " + (DOC_FORMATS.firstOrNull { it.id == use.docFormat }?.label ?: use.docFormat)
                    "voice" -> " · " + (VOICES.firstOrNull { it.id == use.voice }?.ar ?: "")
                    else -> ""
                }
                live.let { _ -> val i0 = msgs.indexOfFirst { it.id == cur.id }; cur = cur.copy(steps = listOf(Step((if (d.byModel) tr(R.string.s_5cf83fde) else tr(R.string.s_9ea40c64)) + lbl, emptyList(), "done"))); if (i0 >= 0) msgs[i0] = cur } }
            fun upd(f: (Msg) -> Msg) { val i = msgs.indexOfFirst { it.id == cur.id }; cur = f(cur); if (i >= 0) msgs[i] = cur }
            var stopIns: Insufficient? = null // server stopped mid-stream: balance reached; the text so far is kept
            val usageAcc = TurnUsageAccumulator()
            var chatReplyFromServer = false
            fun applyUsageAndBalance(ev: JSONObject): Boolean {
                Insufficient.parse(ev.optJSONObject("insufficientBalance"))?.let { stopIns = it }
                // nov30-30a: exact `cost` on the settled reply/job (SSE meter, /api/generate result, polled job).
                CostParse.fromEvent(ev)?.let { rc -> upd { m -> m.copy(costInfo = rc) }; UsageStore.markStale() }
                // GC-032 / GC-033: consumedBalance / usage.charged / usage.cost.points → message cost & tokens; server balance → LiveBalance.
                if (ev.has("consumedBalance") || ev.has("usage") || ev.has("metered")) {
                    val u = ev.optJSONObject("usage")
                    val uCost = u?.optJSONObject("cost")
                    val det = usageDetail(u)
                    val metered = ev.optDouble("metered").takeIf { !ev.isNull("metered") && !it.isNaN() && it > 0 }
                        ?: u?.optDouble("metered")?.takeIf { !u.isNull("metered") && !it.isNaN() && it > 0 }
                    val deducted = ev.optDouble("consumedBalance").takeIf { !ev.isNull("consumedBalance") && !it.isNaN() }
                        ?: u?.optDouble("charged")?.takeIf { !u.isNull("charged") && !it.isNaN() }
                        ?: uCost?.optDouble("points")?.takeIf { !uCost.isNull("points") && !it.isNaN() }
                    val c = metered ?: deducted
                    if (u != null) MsgExtrasStore.setUsageCost(cur.id, u)
                    val inTok = u?.optInt("inputTokens")?.takeIf { !u.isNull("inputTokens") } ?: det.prompt.takeIf { it > 0 }
                    val outTok = u?.optInt("outputTokens")?.takeIf { !u.isNull("outputTokens") } ?: det.visibleOutput.takeIf { it > 0 }
                    usageAcc.record(c, inTok, outTok)
                    upd { m -> m.copy(cost = usageAcc.totalCost ?: m.cost, tokIn = usageAcc.totalTokIn ?: m.tokIn, tokOut = usageAcc.totalTokOut ?: m.tokOut) }
                }
                ev.optJSONObject("uiBillingReceipt")?.let { rJson ->
                    UiBillingReceipt.fromJson(rJson)?.let { receipt ->
                        MsgExtrasStore.setUiReceipt(cur.id, receipt, rJson)
                        if (receipt.grandTotal > 0.0) {
                            if (usageAcc.totalCost == null) usageAcc.record(receipt.grandTotal, null, null)
                            upd { m -> m.copy(cost = usageAcc.totalCost ?: m.cost ?: receipt.grandTotal) }
                        }
                    }
                }
                val serverBal = extractServerBalance(ev)
                if (serverBal != null) {
                    LiveBalance.set(serverBal)
                    return true
                }
                return false
            }
            var routedHandoff: NajeRoute? = null
            fun applyNajeRoute(ev: JSONObject): NajeRoute? {
                val route = NajeRoute.parse(ev) ?: return null
                if (route.cards.isNotEmpty()) {
                    MsgExtrasStore.setRouteCards(cur.id, route.cards)
                    upd { it.copy(routeCards = route.cards) }
                }
                if (route.handoff && routeOverride == null && route.toGenerateRequest(use) != null) routedHandoff = route
                return route
            }
            runCatching {
                if (et == "document" && use.docFormat !in listOf("pdf_doc", "docx", "pptx", "pdf_slides")) {
                    // web Chat.tsx open-format path → /api/create/stream
                    val f = use.docFormat; val acc = StringBuilder()
                    val cb = JSONObject().put("prompt", if (f == "deck") tr(R.string.s_e00c300a, t, use.slides) else t).put("format", f).put("search", effectiveGrounding).put("history", JSONArray().apply { for (i in maxOf(0, history.length() - 8) until history.length()) put(history.get(i)) })
                    if (najeComputer.enabled) cb.put("najeComputer", true)
                    if (f == "deck") cb.put("slidesCount", safeSlidesCount(use.slides))
                    activity = tr(R.string.s_8508fc17)
                    streamNajeSse("/api/create/stream", cb) { ev ->
                        WorkLive.ingest(ev, liveId)
                        if (ev.optBoolean("heartbeat") || ev.optString("type") == "heartbeat") BgTasks.update(liveId, listOf(activity ?: (if (Lang.en) "Working…" else "شغّال…")))
                        applyUsageAndBalance(ev)
                        ev.optJSONObject("computerUse")?.let { cuJson ->
                            val cu = ComputerUseData.fromJson(cuJson)
                            MsgExtrasStore.setComputerUse(cur.id, cu, cuJson)
                        }
                        extractComputerSessionId(ev)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }
                        BotComputerUseFeed.ingestChatEvent(ev, cur.id, extractComputerSessionId(ev))
                        val streamSiteCount = SearchSourcesStore.ingestEvent(ev, msgId = cur.id, liveKey = liveId)
                        if (streamSiteCount > 0 && cur.searches != streamSiteCount) upd { m -> m.copy(searches = streamSiteCount) }
                        ev.optString("activity").takeIf { it.isNotBlank() }?.let { key -> activity = speakActivity(appCtx, key); if (key == "surface.activity.searching") ev.optJSONArray("searchQueries")?.takeIf { q -> q.length() > 0 }?.let { q -> activity = speakActivity(appCtx, key) + " · " + (0 until q.length()).joinToString(" · ") { j -> q.optString(j) } }; activity?.let { a -> BgTasks.update(liveId, listOf(a)) } }
                        if (f != "deck") {
                            val delta = ev.optString("text").ifEmpty { ev.optString("content") }
                            if (delta.isNotEmpty()) acc.append(delta)
                        }
                        if (ev.has("replaceContent") && !ev.isNull("replaceContent")) { acc.clear(); acc.append(ev.optString("replaceContent")) }
                        ev.optJSONObject("deck")?.let { d -> acc.clear(); acc.append("## ${d.optString("title")}\n"); val sl = d.optJSONArray("slides") ?: JSONArray()
                            for (i in 0 until sl.length()) { val o = sl.optJSONObject(i) ?: continue; acc.append("\n**${i + 1}. ${o.optString("title")}**\n"); o.optJSONArray("bullets")?.let { b -> for (k in 0 until b.length()) acc.append("- ${b.optString(k)}\n") } } }
                        docFiles(appCtx, ev.optJSONObject("artifact")?.let { a -> JSONObject().put("textBody", a.optString("text")).put("filename", a.optString("filename")) }).takeIf { it.isNotEmpty() }?.let { fs -> upd { it.copy(media = (it.media + fs).distinct()) } }
                        ev.optJSONObject("artifact")?.let { a -> acc.clear(); acc.append("**${a.optString("filename").ifBlank { a.optString("title") }}**\n\n```${a.optString("extension")}\n${a.optString("text")}\n```") }
                        upd { it.copy(text = acc.toString(), media = (it.media + findMedia(ev)).distinctMedia()) } }
                    // The server also appends its message as text for the web; the card below carries it here.
                    stopIns?.let { si ->
                        val curText = acc.toString()
                        val msgAr = si.messageAr.trim()
                        val tail = "\n\n" + si.messageAr
                        when {
                            msgAr.isNotEmpty() && curText.trim() == msgAr -> { acc.clear(); upd { it.copy(text = "") } }
                            si.messageAr.isNotEmpty() && curText.endsWith(tail) -> { acc.setLength(curText.length - tail.length); upd { it.copy(text = acc.toString()) } }
                            msgAr.isNotEmpty() && curText.trimEnd().endsWith(msgAr) -> { val stripped = curText.trimEnd().removeSuffix(msgAr).trimEnd(); acc.clear(); acc.append(stripped); upd { it.copy(text = acc.toString()) } }
                        }
                    }
                    if (acc.isEmpty() && stopIns == null) upd { it.copy(text = tr(R.string.s_90f65bb8)) }
                } else if (et == "text" || et == "ui") {
                    val acc = StringBuilder(); val thought = StringBuilder(); var finish = ""; val stream = StreamBuf(20) // DETAILS #210 · f5
                    var thinkAt = 0L; var thinkDone = false; var lastHeadParseMs = 0L
                    var refundedErr: ApiError? = null
                    val uiWrittenFiles = LinkedHashSet<String>()
                    var uiBuildProject: JSONObject? = null
                    var uiServerErr: String? = null
                    fun collectUiPaths(arr: JSONArray?) {
                        if (arr == null) return
                        for (idx in 0 until arr.length()) {
                            val item = arr.opt(idx)
                            val p = when (item) {
                                is JSONObject -> item.cleanStr("path") ?: item.cleanStr("file")
                                is String -> item.trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                                else -> null
                            }
                            if (!p.isNullOrBlank()) uiWrittenFiles.add(p)
                        }
                    }
                    fun stripInsufficientFromAcc() {
                        // GC-028 & GC-029: server appends "\n\n" + body.message_ar on mid-stream stop and sends body.message_ar on pre-start refusal; InsufficientCard renders it once.
                        stopIns?.let { si ->
                            val curText = acc.toString()
                            val msgAr = si.messageAr.trim()
                            val tail = "\n\n" + si.messageAr
                            when {
                                msgAr.isNotEmpty() && curText.trim() == msgAr -> {
                                    acc.clear()
                                    upd { it.copy(text = "") }
                                }
                                si.messageAr.isNotEmpty() && curText.endsWith(tail) -> {
                                    acc.setLength(curText.length - tail.length)
                                    upd { it.copy(text = acc.toString()) }
                                }
                                msgAr.isNotEmpty() && curText.trimEnd().endsWith(msgAr) -> {
                                    val stripped = curText.trimEnd().removeSuffix(msgAr).trimEnd()
                                    acc.clear(); acc.append(stripped)
                                    upd { it.copy(text = acc.toString()) }
                                }
                            }
                        }
                    }
                    try {
                        streamNajeSse("/api/generate", body) { ev ->
                            applyNajeRoute(ev)
                            if (AgentUiFlags.anyEnabled) agentFeed.ingest(ev)
                            ev.optJSONObject("memory")?.let { mem ->
                                val line = mem.optString("line")
                                if (line.isNotBlank()) { val bit = encodeMemoryNote(mem.optString("action", "save"), line); upd { m -> if (bit in m.memoryNotes) m else m.copy(memoryNotes = m.memoryNotes + bit) } }
                            }
                            WorkLive.ingest(ev, liveId)
                            if (ev.optBoolean("heartbeat") || ev.optString("type") == "heartbeat") BgTasks.update(liveId, listOf(activity ?: (if (Lang.en) "Working…" else "شغّال…")))
                            val streamSiteCount = SearchSourcesStore.ingestEvent(ev, msgId = cur.id, liveKey = liveId)
                        if (streamSiteCount > 0 && cur.searches != streamSiteCount) upd { m -> m.copy(searches = streamSiteCount) }
                        ev.optString("activity").takeIf { it.isNotBlank() }?.let { key -> activity = speakActivity(appCtx, key); if (key == "surface.activity.searching") ev.optJSONArray("searchQueries")?.takeIf { q -> q.length() > 0 }?.let { q -> activity = speakActivity(appCtx, key) + " · " + (0 until q.length()).joinToString(" · ") { j -> q.optString(j) } }; activity?.let { a -> BgTasks.update(liveId, listOf(a)) } }
                            ev.optString("skillStep").takeIf { it.isNotBlank() }?.let { s -> upd { m -> m.copy(steps = (m.steps + Step(s, emptyList(), "done")).distinctBy { it.title }) } }
                            if (et == "ui") {
                                ev.optJSONObject("buildEvent")?.let { be ->
                                    if (be.optString("type") == "file" && be.optString("status") == "done") {
                                        be.optJSONObject("data")?.cleanStr("path")?.let { uiWrittenFiles.add(it) }
                                    }
                                    if (be.optString("type") == "error" || be.optString("status") in listOf("error", "failed")) {
                                        val em = be.cleanStr("error") ?: be.cleanStr("message") ?: be.cleanStr(if (Lang.en) "en" else "ar")
                                        if (!em.isNullOrBlank()) uiServerErr = brand(em)
                                    }
                                }
                                collectUiPaths(ev.optJSONArray("changedFiles"))
                                collectUiPaths(ev.optJSONArray("filesChanged"))
                                collectUiPaths(ev.optJSONArray("files_changed"))
                                ev.optJSONObject("buildProject")?.let { bp ->
                                    uiBuildProject = bp
                                    bp.cleanStr("id")?.let { pid -> BuildPub.setPid(appCtx, id ?: "web-ui", pid) }
                                    collectUiPaths(bp.optJSONArray("changedFiles"))
                                    collectUiPaths(bp.optJSONArray("files_changed"))
                                    bp.cleanStr("error")?.let { uiServerErr = brand(it) }
                                }
                            }
                            applyUsageAndBalance(ev)
                            ev.optJSONObject("computerUse")?.let { cuJson ->
                                val cu = ComputerUseData.fromJson(cuJson)
                                MsgExtrasStore.setComputerUse(cur.id, cu, cuJson)
                                val shot = cu.latestScreenshotUrl ?: cu.latestScreenshotBase64
                                if (!shot.isNullOrBlank()) upd { m -> m.copy(media = (m.media + shot).distinctMedia()) }
                            }
                            extractComputerSessionId(ev)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }
                            BotComputerUseFeed.ingestChatEvent(ev, cur.id, extractComputerSessionId(ev))
                            val evMedia = findMedia(ev)
                            if (evMedia.isNotEmpty()) upd { it.copy(media = (it.media + evMedia).distinctMedia()) }
                            (ev.optString("thoughtChunk").ifBlank { ev.optString("thought") }).takeIf { it.isNotBlank() }?.let { thought.append(it)
                                // G2-111 / G3-051: NajeReasoningIndicator — live headline = latest parsed timeline node, throttled to ~250ms.
                                val nowMs = System.currentTimeMillis()
                                if (nowMs - lastHeadParseMs >= 250) {
                                    lastHeadParseMs = nowMs
                                    val parsedNodes = parseThoughtTimeline(thought.toString(), cur.steps.map { s -> s.title }, parseUi(acc.toString()).second, et)
                                    val latestNode = parsedNodes.lastOrNull()
                                    val head = when {
                                        latestNode?.kind == TimelineNodeKind.FILE -> latestNode.text
                                        latestNode != null -> cleanInlineHeadline(latestNode.title ?: latestNode.text.lineSequence().firstOrNull().orEmpty()).takeIf { h -> h.isNotBlank() }
                                        else -> null
                                    } ?: extractReasoningHeadline(thought.toString()) ?: tr(R.string.s_15db0a8c)
                                    if (head != activity) { activity = head; BgTasks.update(liveId, listOf(head)) }
                                }
                                if (thinkAt == 0L) thinkAt = System.currentTimeMillis() }
                            if (ev.has("replaceContent") && !ev.isNull("replaceContent")) { acc.clear(); acc.append(ev.optString("replaceContent")); stream.flush { _ -> }; upd { it.copy(text = acc.toString(), thought = thought.toString()) } }
                            else {
                                val chunkText = ev.optString("text").ifEmpty { ev.optString("content") }
                                chunkText.takeIf { it.isNotEmpty() }?.let { chunk -> activity = null
                                    if (thinkAt > 0L && !thinkDone) { thinkDone = true; val ms = System.currentTimeMillis() - thinkAt; upd { m -> m.copy(thinkMs = ms) } }
                                    stream.append(chunk) { piece -> acc.append(piece); upd { it.copy(text = acc.toString(), thought = thought.toString()) } } }
                                ev.optString("finishReason").takeIf { it.isNotBlank() }?.let { finish = it }
                                if (chunkText.isEmpty()) upd { it.copy(thought = thought.toString()) }
                            } }
                    } catch (e: ApiError) {
                        // GC-030: preserve refunded empty-response error so the silent retry can run first.
                        if (e.refunded && acc.isEmpty() && stopIns == null) refundedErr = e else throw e
                    }
                    stream.flush { piece -> acc.append(piece); upd { it.copy(text = acc.toString(), thought = thought.toString()) } }
                    stripInsufficientFromAcc()
                    routedHandoff?.let { route ->
                        msgs.remove(cur)
                        if (track) { BgTasks.finish(liveId, "done"); track = false } else WorkLive.drop(liveId)
                        busy = false; detached = false; activity = null
                        send(t, resend = true, ack = ack, forceModel = forceModel, asIs = true,
                            retryMessageId = userMessageId, routeOverride = route, carriedFiles = sentFiles)
                        return@launch
                    }
                    // Never empty-handed: one silent retry before giving up honestly.
                    // The retry reuses the original body (attachments preserved) and the same
                    // event handling as the first attempt; balance errors are never swallowed.
                    if (acc.isEmpty() && stopIns == null) { activity = tr(R.string.ct_retry); BgTasks.update(liveId, listOf(tr(R.string.ct_retry))); upd { m -> m.copy(steps = m.steps + Step(tr(R.string.ct_retry), emptyList(), "done")) }
                        usageAcc.beginSubCall()
                        try {
                            streamNajeSse("/api/generate", cloneSubRequestBody(body, keepFiles = true)) { ev ->
                                applyNajeRoute(ev)
                                val retrySites = SearchSourcesStore.ingestEvent(ev, msgId = cur.id, liveKey = liveId)
                                if (retrySites > 0 && cur.searches != retrySites) upd { m -> m.copy(searches = retrySites) }
                                applyUsageAndBalance(ev)
                                if (Insufficient.parse(ev.optJSONObject("insufficientBalance")) != null) stopIns = Insufficient.parse(ev.optJSONObject("insufficientBalance"))
                                ev.optJSONObject("computerUse")?.let { cuJson ->
                                    MsgExtrasStore.setComputerUse(cur.id, ComputerUseData.fromJson(cuJson), cuJson)
                                    ComputerUseData.fromJson(cuJson).latestScreenshotUrl?.takeIf { it.isNotBlank() }?.let { shot -> upd { m -> m.copy(media = (m.media + shot).distinctMedia()) } }
                                }
                                extractComputerSessionId(ev)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }
                                BotComputerUseFeed.ingestChatEvent(ev, cur.id, extractComputerSessionId(ev))
                                if (et == "ui") {
                                    ev.optJSONObject("buildEvent")?.let { be ->
                                        if (be.optString("type") == "file" && be.optString("status") == "done") be.optJSONObject("data")?.cleanStr("path")?.let { uiWrittenFiles.add(it) }
                                        if (be.optString("type") == "error" || be.optString("status") in listOf("error", "failed")) {
                                            val em = be.cleanStr("error") ?: be.cleanStr("message") ?: be.cleanStr(if (Lang.en) "en" else "ar")
                                            if (!em.isNullOrBlank()) uiServerErr = brand(em)
                                        }
                                    }
                                    collectUiPaths(ev.optJSONArray("changedFiles"))
                                    collectUiPaths(ev.optJSONArray("filesChanged"))
                                    collectUiPaths(ev.optJSONArray("files_changed"))
                                    ev.optJSONObject("buildProject")?.let { bp ->
                                        uiBuildProject = bp
                                        collectUiPaths(bp.optJSONArray("changedFiles"))
                                        collectUiPaths(bp.optJSONArray("files_changed"))
                                        bp.cleanStr("error")?.let { uiServerErr = brand(it) }
                                    }
                                }
                                val retryMedia = findMedia(ev)
                                if (retryMedia.isNotEmpty()) upd { it.copy(media = (it.media + retryMedia).distinctMedia()) }
                                (ev.optString("thoughtChunk").ifBlank { ev.optString("thought") }).takeIf { it.isNotBlank() }?.let { thought.append(it); upd { m -> m.copy(thought = thought.toString()) } }
                                if (ev.has("replaceContent") && !ev.isNull("replaceContent")) { acc.clear(); acc.append(ev.optString("replaceContent")) }
                                else {
                                    val updated = applyNajeChunk(acc.toString(), ev)
                                    if (updated != acc.toString()) { acc.clear(); acc.append(updated) }
                                }
                                upd { it.copy(text = acc.toString(), thought = thought.toString()) }
                            }
                        } catch (e: ApiError) {
                            if (e.refunded) refundedErr = e else throw e
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Throwable) { if (Insufficient.of(e) != null || (e as? ApiError)?.code in listOf(402, 429)) throw e }
                        stripInsufficientFromAcc()
                    }
                    // Automatic continuation when the output was cut (token limit, open code fence, unclosed HTML).
                    var part = 1
                    while (part < 2 && stopIns == null && acc.isNotEmpty() && isCut(acc.toString(), finish, et)) { part++; finish = ""
                        activity = tr(R.string.ct_continue, part); BgTasks.update(liveId, listOf(tr(R.string.ct_continue, part))); upd { m -> m.copy(steps = m.steps + Step(tr(R.string.ct_continue, part), emptyList(), "done")) }
                        usageAcc.beginSubCall()
                        val cb = cloneSubRequestBody(body)
                            .put("prompt", tr(R.string.ct_prompt) + "\n" + acc.takeLast(1500))
                            .put("history", JSONArray().put(JSONObject().put("role", "user").put("content", t.take(1500))).put(JSONObject().put("role", "assistant").put("content", acc.takeLast(1500).toString())))
                        val before = acc.length
                        runCatching { streamNajeSse("/api/generate", cb) { ev -> applyNajeRoute(ev); applyUsageAndBalance(ev); val delta = ev.optString("text").ifEmpty { ev.optString("content") }; if (delta.isNotEmpty()) acc.append(delta); ev.optString("finishReason").takeIf { it.isNotBlank() }?.let { finish = it }; upd { it.copy(text = acc.toString()) } } }
                        if (acc.length == before) break }
                    // Verification pass: JSON blocks must parse; if not, ask for a repaired block once (skip when user asked for invalid JSON).
                    if (stopIns == null && !isIntentionalInvalidJsonPrompt(t)) Regex("```json\\s*([\\s\\S]*?)```").findAll(acc).firstOrNull { match ->
                        val b = match.groupValues[1]
                        runCatching { if (b.trim().startsWith("[")) JSONArray(b) else JSONObject(b) }.isFailure
                    }?.let { badMatch ->
                        val bad = badMatch.groupValues[1]
                        activity = tr(R.string.ct_verify); BgTasks.update(liveId, listOf(tr(R.string.ct_verify))); upd { m -> m.copy(steps = m.steps + Step(tr(R.string.ct_verify_fail), emptyList(), "done")) }
                        usageAcc.beginSubCall()
                        val fix = StringBuilder(); runCatching { streamNajeSse("/api/generate", cloneSubRequestBody(body).put("prompt", tr(R.string.ct_fix_json) + "\n```json\n" + bad.take(8000) + "\n```").put("history", JSONArray())) { ev -> applyNajeRoute(ev); applyUsageAndBalance(ev); val delta = ev.optString("text").ifEmpty { ev.optString("content") }; if (delta.isNotEmpty()) fix.append(delta) } }
                        Regex("```json\\s*([\\s\\S]*?)```").find(fix)?.groupValues?.get(1)?.takeIf { f -> runCatching { if (f.trim().startsWith("[")) JSONArray(f) else JSONObject(f) }.isSuccess }?.let { good ->
                            val txt = replaceJsonCodeBlock(acc.toString(), badMatch, good); acc.clear(); acc.append(txt); upd { m -> m.copy(text = txt, steps = m.steps + Step(tr(R.string.ct_verify_ok), emptyList(), "done")) } } }
                    // UI: verify changed files on edit + real sandbox check of the HTML.
                    val uiParsed = parseUi(acc.toString())
                    val html = uiParsed.second ?: Regex("```html\\s*([\\s\\S]*?)```").find(acc)?.groupValues?.get(1)
                    if (stopIns == null && et == "ui" && st.uiMode != "plan") {
                        val shell = ProjectShell.of(html)
                        val newVer = uiBuildProject?.optInt("version", 0)?.takeIf { it > 0 } ?: shell?.version ?: 0
                        val changedCount = maxOf(
                            uiWrittenFiles.size,
                            uiBuildProject?.optInt("changedFilesCount", 0) ?: 0,
                            uiBuildProject?.optInt("files_changed_count", 0) ?: 0,
                        )
                        val totalFiles = uiBuildProject?.optJSONArray("files")?.length() ?: shell?.files?.size ?: 0
                        val versionBumped = newVer > 0 && (uiBaseVersion == 0 || newVer > uiBaseVersion)
                        val changed = uiServerErr == null && (
                            if (uiEditPid != null || uiBuildProject != null || shell != null) {
                                changedCount > 0 || (versionBumped && totalFiles > 0)
                            } else {
                                html != null && (!isUiEditRequest || html.trim() != uiPrevHtml.trim())
                            }
                        )
                        if (!changed) {
                            endStatus = "failed"
                            val detail = brand((uiServerErr ?: uiParsed.first.ifBlank { acc.toString() }).trim())
                            val errMsg = when {
                                !uiServerErr.isNullOrBlank() -> uiServerErr!!
                                detail.isNotBlank() && isUiEditRequest -> if (Lang.en) "No files were changed on the server.\nServer response: $detail" else "لم يتم تعديل أي ملف على السيرفر.\nرد السيرفر: $detail"
                                detail.isNotBlank() -> detail
                                else -> if (Lang.en) "No files were written by the server. Try rephrasing your request." else "لم يكتب السيرفر أي ملفات. جرّب إعادة صياغة الطلب."
                            }
                            upd { it.copy(text = errMsg, kind = "error") }
                        } else {
                            val countOut = if (changedCount > 0) changedCount else if (totalFiles > 0) totalFiles else 1
                            if (html != null) BuildPub.remember(appCtx, id ?: "web-ui", html, shell?.title)
                            BuildPub.markBuildFinished(appCtx, id ?: "web-ui", summary = uiParsed.first.lineSequence().firstOrNull { it.isNotBlank() }?.take(180), filesChanged = countOut, version = newVer, pid = uiBuildProject?.cleanStr("id") ?: shell?.pid ?: uiEditPid)
                            MsgExtrasStore.setBuildResult(cur.id, BuildTurnSummary(filesChanged = countOut, version = newVer, changedPaths = uiWrittenFiles.toList()))
                        }
                    }
                    if (stopIns == null && et == "ui" && st.uiMode != "plan" && cur.kind != "error" && html != null && html.length > 200 && ProjectShell.of(html) == null) { activity = tr(R.string.ct_sandbox); BgTasks.update(liveId, listOf(tr(R.string.ct_sandbox))); upd { m -> m.copy(steps = m.steps + Step(tr(R.string.ct_sandbox), emptyList(), "running")) }
                        runCatching { Backend.call("/api/ui/sandbox-validate", JSONObject().put("html", html.take(100_000)).put("prompt", "Inspect this HTML for syntax errors, broken tags, script errors and RTL/accessibility issues. Start your answer with PASS or FAIL.")) }
                            .onSuccess { r -> val out = r.optString("outputText"); val pass = !Regex("(?i)^\\s*FAIL|\\bSyntaxError\\b|Uncaught").containsMatchIn(out)
                                upd { m -> m.copy(steps = m.steps.dropLast(1) + Step(if (pass) tr(R.string.ct_sandbox_ok) else tr(R.string.ct_sandbox_fail), emptyList(), "done", brand(out.take(220)))) }
                                if (!pass) { activity = tr(R.string.ct_repair); val fix = StringBuilder(); usageAcc.beginSubCall()
                                    runCatching { streamNajeSse("/api/generate", cloneSubRequestBody(body).put("history", JSONArray().put(JSONObject().put("role", "user").put("content", t.take(1500))).put(JSONObject().put("role", "assistant").put("content", acc.takeLast(1500).toString()))).put("prompt", tr(R.string.ct_repair_prompt) + "\n" + out.take(1500) + "\n```html\n" + html.take(12000) + "\n```")) { ev -> applyNajeRoute(ev); applyUsageAndBalance(ev); val updated = applyNajeChunk(fix.toString(), ev); if (updated != fix.toString()) { fix.clear(); fix.append(updated) } } }
                                    if (Regex("```html").containsMatchIn(fix)) { acc.clear(); acc.append(fix); upd { m -> m.copy(text = fix.toString(), steps = m.steps + Step(tr(R.string.ct_repaired), emptyList(), "done")) } } } }
                            .onFailure { e -> upd { m -> m.copy(steps = m.steps.dropLast(1) + Step(tr(R.string.ct_sandbox_skip), emptyList(), "done", humanError(e).take(120))) } } }
                    if (acc.isEmpty() && stopIns == null && MsgExtrasStore.computerSessionId(cur.id) == null) {
                        refundedErr?.let { throw it }
                        upd { it.copy(text = tr(R.string.s_90f65bb8)) }
                    }
                } else {
                    activity = tr(R.string.s_bf08afd5)
                    val targetAspectStr = if (et == "video") use.videoAspect else (IMAGE_PRESETS.firstOrNull { it.id == use.imagePreset && it.id.isNotEmpty() }?.hint ?: use.aspect)
                    val targetAspect = parseAspectRatio(targetAspectStr)
                    if (et in listOf("image", "video", "voice")) {
                        MsgExtrasStore.setPendingMedia(cur.id, et, targetAspect)
                    }
                    val myJob = newFsId(); body.put("jobId", myJob); GenSegments.reset(if (et == "video") GenSegments.expected(use.videoDur.toIntOrNull() ?: 0) else 0)
                    if (et == "document") { body.put("type", "document").put("docType", use.docFormat).put("pagesCount", safePagesCount(use.pages)).put("slidesCount", safeSlidesCount(use.slides)).put("paperSize", use.paper) }
                    val j = Backend.call(routeRequest?.endpoint ?: "/api/generate", body)
                    applyNajeRoute(j)
                    val jSites = SearchSourcesStore.ingestEvent(j, msgId = cur.id, liveKey = liveId)
                    if (jSites > 0) upd { m -> m.copy(searches = jSites) }
                    j.optJSONObject("computerUse")?.let { cuJson -> MsgExtrasStore.setComputerUse(cur.id, ComputerUseData.fromJson(cuJson), cuJson) }
                    extractComputerSessionId(j)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }
                    // GC-038..041: read consumedBalance / newBalance / balance from /api/generate HTTP response.
                    val jHasBal = applyUsageAndBalance(j)
                    if (ultraRoute) {
                        Insufficient.parse(j.optJSONObject("insufficientBalance"))?.let { insufficient ->
                            throw ApiError(insufficient.message, 402, insufficient = insufficient)
                        }
                        if (!j.optBoolean("success")) throw ApiError(j.optString("error").ifBlank { tr(R.string.s_ab6d4a0b) })
                        val ultraFileUrls = j.optJSONArray("files")?.let { arr ->
                            (0 until arr.length()).mapNotNull { idx ->
                                arr.optJSONObject(idx)?.optString("url")?.takeIf { it.isNotBlank() }?.let { normalizeMediaUrl(it) }
                            }
                        }.orEmpty()
                        val media = (findMedia(j) + ultraFileUrls).distinctMedia()
                        if (media.isEmpty()) throw ApiError(tr(R.string.s_ab6d4a0b))
                        media.forEach { u -> if (isImage(u)) MsgExtrasStore.setMediaAspect(u, targetAspect) }
                        MsgExtrasStore.clearPendingMedia(cur.id)
                        upd { it.copy(media = (it.media + media).distinctMedia()) }
                        if (!jHasBal) LiveBalance.refresh()
                        throw Done()
                    }
                    if (j.optString("action") == "model_upgrade_suggestion") { MsgExtrasStore.clearPendingMedia(cur.id); risk = t to j.optJSONObject("textRisk"); msgs.remove(cur); throw Done() }
                    if (j.optBoolean("needsClarification") || j.optString("action") == "chat") { MsgExtrasStore.clearPendingMedia(cur.id); chatReplyFromServer = true; upd { it.copy(text = j.optString("message").ifBlank { j.optString("chatReply") }) }; throw Done() }
                    val jid = j.optString("jobId").ifBlank { if (j.optString("status") == "queued" || j.optBoolean("success")) myJob else "" }
                    if (jid.isNotBlank()) {
                        if (id != null && !temp) {
                            assistantDocId = "assistant_$jid"
                            BgGenJobs.track(
                                appCtx,
                                BgGenJobs.Entry(
                                    jobId = jid,
                                    chatId = id,
                                    chatType = type.ifBlank { et },
                                    genType = et,
                                    prompt = raw.take(300),
                                    aspect = targetAspectStr,
                                    placeholderMsgId = cur.id,
                                ),
                            )
                        }
                        if (et == "video") runCatching { NotifAsk.maybe(ctx) }; activeJobId = jid; polling = true; val done = try { Backend.pollJob(jid, false, maxMs = if (et == "video") 300_000L + GenSegments.expected(use.videoDur.toIntOrNull() ?: 0) * 240_000L else 690_000L, lateStageCapMs = Backend.POLL_LATE_STAGE_CAP_MS, resultMessageFallback = true, onPlan = { lines -> if (et == "video") { val at = msgs.indexOf(cur).let { if (it < 0) msgs.size else it }; msgs.add(at, Msg("assistant", (if (Lang.en) "The director's plan:\n" else "خطة المخرج للفيديو:\n") + lines.joinToString("\n") { "• " + it }, kind = "note")) } }) { tick ->
                        val label = GenSegments.label()?.let { seg -> "$seg · $tick" } ?: tr(R.string.s_0b1afb6f, tick)
                        activity = label
                        if (et in listOf("image", "video", "voice")) MsgExtrasStore.setPendingMedia(cur.id, et, targetAspect, label)
                        BgTasks.update(liveId, listOf(label))
                    } } catch (e: Throwable) { MsgExtrasStore.clearPendingMedia(cur.id); if (id != null && !temp && e !is kotlinx.coroutines.CancellationException) BgGenJobs.complete(appCtx, jid); throw e } finally { polling = false; activeJobId = null }
                        // GC-038..041: extract consumedBalance → cur.cost and newBalance → LiveBalance from completed generation_jobs doc.
                        val doneHasBal = applyUsageAndBalance(done)
                        val doneSites = SearchSourcesStore.ingestEvent(done, msgId = cur.id, liveKey = liveId)
                        if (doneSites > 0) upd { m -> m.copy(searches = doneSites) }
                        done.optJSONObject("computerUse")?.let { cuJson -> MsgExtrasStore.setComputerUse(cur.id, ComputerUseData.fromJson(cuJson), cuJson) }
                        extractComputerSessionId(done)?.let { MsgExtrasStore.setComputerSessionId(cur.id, it) }
                        if (cur.cost == null) {
                            val fallbackCost = done.optDouble("cost").takeIf { !done.isNull("cost") && !it.isNaN() }
                                ?: j.optDouble("cost").takeIf { !j.isNull("cost") && !it.isNaN() }
                            if (fallbackCost != null) upd { it.copy(cost = fallbackCost) }
                        }
                        if (!jHasBal && !doneHasBal) {
                            val consumed = done.optDouble("consumedBalance").takeIf { !done.isNull("consumedBalance") && !it.isNaN() }
                            if (consumed != null) {
                                LiveBalance.value?.let { curBal ->
                                    LiveBalance.set(maxOf(0.0, curBal - consumed))
                                }
                            }
                        }
                        docFiles(appCtx, done.optJSONObject("documentData") ?: done.optJSONObject("result")?.optJSONObject("documentData")).takeIf { it.isNotEmpty() }?.let { fs -> upd { it.copy(media = (it.media + fs).distinct()) } }
                        if (done.optString("action") == "model_upgrade_suggestion") {
                            MsgExtrasStore.clearPendingMedia(cur.id)
                            BgGenJobs.complete(appCtx, jid)
                            risk = t to done.optJSONObject("textRisk"); msgs.remove(cur); throw Done()
                        }
                        val resolvedMedia = extractGeneratedMedia(done, et, cur.media)
                        resolvedMedia.forEach { u -> if (isImage(u)) MsgExtrasStore.setMediaAspect(u, targetAspect) }
                        MsgExtrasStore.clearPendingMedia(cur.id)
                        upd { it.copy(text = dedupeRepeatedParagraphs(done.optString("message").ifBlank { done.optString("assistantReply") }.ifBlank { tr(R.string.s_9d6429f7) }), media = resolvedMedia, remoteId = assistantDocId ?: it.remoteId, steps = emptyList()) }
                        // Ensure the live chat registered by chatId has this message even if user navigated away and re-mounted a new Live instance.
                        if (id != null && !temp) {
                            LiveChats.get(id)?.takeIf { it !== liveHolder }?.let { otherLive ->
                                val docIdCheck = assistantDocId
                                val already = otherLive.msgs.any { m -> (docIdCheck != null && m.remoteId == docIdCheck) || (resolvedMedia.isNotEmpty() && m.media.any { u -> mediaKey(u) == mediaKey(resolvedMedia.first()) }) }
                                if (!already) otherLive.msgs.add(cur)
                            }
                            BgGenJobs.complete(appCtx, jid)
                        }
                    } else {
                        if (cur.cost == null) {
                            j.optDouble("cost").takeIf { !j.isNull("cost") && !it.isNaN() }?.let { c -> upd { it.copy(cost = c) } }
                        }
                        val resolvedMedia = extractGeneratedMedia(j, et, cur.media)
                        resolvedMedia.forEach { u -> if (isImage(u)) MsgExtrasStore.setMediaAspect(u, targetAspect) }
                        MsgExtrasStore.clearPendingMedia(cur.id)
                        upd { it.copy(text = dedupeRepeatedParagraphs(j.optString("message").ifBlank { j.optString("assistantReply").ifBlank { j.optString("chatReply").ifBlank { outputText(j).ifBlank { tr(R.string.s_dbe22575) } } } }), media = resolvedMedia, steps = emptyList()) }
                    }
                }
            }.onFailure { e -> if (e is Done) Unit else if (e is kotlinx.coroutines.CancellationException) { aborted = true; endStatus = if (e is StallCancel) "failed" else "cancelled"; if (e is StallCancel && input.isBlank()) input = raw; if (cur.text.isBlank() && cur.media.isEmpty()) upd { it.copy(text = if (e is StallCancel) tr(R.string.ct_stalled) else tr(R.string.ct_stopped), kind = if (e is StallCancel) "error" else "note") } } else if (RetryOnReconnect.intercept(appCtx, id, et, t, raw, e, msgs, userMessageId)) { endStatus = "failed"; msgs.remove(cur); cur = Msg("assistant", "", "note") } else if (Insufficient.of(e) != null) { runCatching { Haptic.reject(view) }; val ins = Insufficient.of(e)!!; if (cur.text.isBlank() && cur.media.isEmpty()) { val i = msgs.indexOfFirst { it.id == cur.id }; if (i >= 0) msgs[i] = ins.toMsg() } else msgs.add(ins.toMsg()) }
              else if ((e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true) { msgs.remove(cur); pendingPaywall = true } else if ((e as? ApiError)?.code == 429) { runCatching { Haptic.reject(view) }; upd { it.copy(text = when {
                            (e as ApiError).errorCode == "in_flight" -> if (Lang.en) "Still finishing the last request — tap retry." else "لسا بنخلّص الطلب السابق — اضغط إعادة المحاولة."
                            else -> formatNajeErrorJson(appCtx, brand(e.message?.ifBlank { "429 rate limit" } ?: "429 rate limit"))
                        }, kind = "error") } } else if ((e as? ApiError)?.refunded == true) { runCatching { Haptic.reject(view) }; upd { it.copy(text = formatRefundedErrorJson(brand(e.message.orEmpty())), kind = "error") } } else if (isFirstTopupError(e.message)) { runCatching { Haptic.reject(view) }; val card = firstTopupCard(firstTopupText(when (et) { "video" -> "video"; "image" -> "image"; "ui" -> "ui"; else -> "text" })).toMsg(); val i = msgs.indexOfFirst { it.id == cur.id }; if (cur.text.isBlank() && cur.media.isEmpty() && i >= 0) msgs[i] = card else msgs.add(card) } else { runCatching { Haptic.reject(view) }; val rawErr = brand(e.message?.takeIf { it.isNotBlank() } ?: humanError(e, tr(R.string.s_ab6d4a0b), tr(R.string.s_ab6d4a0b))); upd { it.copy(text = formatNajeErrorJson(appCtx, rawErr), kind = "error") } } }
            stopIns?.let { ins ->
                PayGate.reason = ins
                val i = msgs.indexOfFirst { it.id == cur.id }
                if (i >= 0 && (cur.text.isBlank() || cur.text.trim() == ins.messageAr.trim()) && cur.media.isEmpty()) {
                    val insMsg = ins.toMsg()
                    cur = insMsg
                    msgs[i] = insMsg
                } else {
                    msgs.add(ins.toMsg())
                }
            }
            val pending0 = if (detached) held.joinToString("\n").trim() else ""
            if (detached && pending0.isNotEmpty()) held.clear()
            val handback = !aborted && detached && cur.kind != "error" && cur.kind != "note" && (cur.media.isNotEmpty() || cur.text.isNotBlank())
            if (handback && pending0.isBlank() && !chatReplyFromServer) {
                val hist = msgs.filter { it.text.isNotBlank() && it.kind != "progress" && it.kind != "note" }.takeLast(8).map { (if (it.role == "user") "user" else "assistant") to it.text }
                val spoke = Converse.turn(workerSection, hist, listOf(raw.take(400)), status = "done", hold = true, pending = null, statusLine = (if (cur.media.isNotEmpty()) "artifact ready. " else "") + cur.text.take(280))
                spoke?.takeIf { !it.silent }?.reply?.takeIf { it.isNotBlank() }?.let { line -> upd { m ->
                    if (m.text.isBlank()) m.copy(text = line) else m.copy(text = dedupeRepeatedParagraphs(line + "\n\n" + m.text))
                } }
            }
            if (et == "ui" && cur.kind != "error" && cur.text.isNotBlank()) id?.let { rid -> runCatching { val n = Backend.fsQuery("edit_history", mapOf("docId" to rid, "ownerId" to (Backend.uid ?: ""))).size + 1
                Backend.fsCreate("edit_history", JSONObject().put("docId", rid).put("ownerId", Backend.uid).put("version", n).put("changeSummary", t.take(100)).put("content", cur.text).put("timestamp", System.currentTimeMillis())) } }
            if (shouldPersistAssistantMessage(cur, MsgExtrasStore.computerSessionId(cur.id) != null)) id?.let { rid ->
                runCatching {
                    val extra = JSONObject().put("mediaUrls", JSONArray(cur.media)).apply {
                        if (cur.thought.isNotBlank()) put("thought", cur.thought)
                        cur.thinkMs?.let { put("thinkMs", it) }
                        if (cur.searches > 0) put("searches", cur.searches)
                        SearchSourcesStore.toJsonArray(cur.id)?.let { put("searchSources", it) }
                        if (cur.memoryNotes.isNotEmpty()) put("memoryNotes", notesToJson(cur.memoryNotes))
                        if (cur.routeCards.isNotEmpty()) put("routeCards", routeCardsToJson(cur.routeCards))
                        MsgExtrasStore.routeInfo(cur.id)?.let { routeTurnInfoToJson(it) }?.let { put("routeParams", it) }
                        MsgExtrasStore.computerUseJson(cur.id)?.let { put("computerUse", it) }
                        MsgExtrasStore.computerSessionId(cur.id)?.let { put("computerSessionId", it) }
                        MsgExtrasStore.uiReceiptJson(cur.id)?.let { put("uiBillingReceipt", it) }
                        cur.cost?.takeIf { !it.isNaN() }?.let { put("costInPoints", it) }
                        val usageObj = buildMsgUsageJson(cur)
                        if (usageObj != null) put("usage", usageObj)
                    }
                    val mid = Backend.saveMessage(rid, "assistant", cur.text, extra, docId = assistantDocId)
                    SearchSourcesStore.persistMessage(appCtx, rid, cur.id, mid, cur.text)
                    upd { it.copy(remoteId = mid) }
                    Backend.touchChat(rid, null)
                }
            }
            if (!temp) id?.let { rid -> if (!PendingChatDelete.isHidden(rid)) ChatCache.putThreadWithUsage(appCtx, rid, type, msgs.firstOrNull { it.role == "user" }?.text?.take(48).orEmpty(), msgs.toList()) }
            if (!temp) {
                MediaLibrary.saveAll(appCtx, cur.media, prompt = raw.take(300), source = et.ifBlank { type })
                cur.media.forEach { Local.addFile(appCtx, it, chatTypeLabel(type)) }
            }
            PendingReplyBlink.arm()
            val pending = listOf(pending0, if (detached) held.joinToString("\n").trim() else "").filter { it.isNotBlank() }.joinToString("\n")
            if (detached && pending.isNotEmpty()) held.clear()
            activity = null; detached = false; busy = false
            if (pending.isNotBlank()) { clearPendingUsers(); send(pending, resend = true) }
            } finally {
                if (job === coroutineContext[kotlinx.coroutines.Job]) {
                    job = null; busy = false; detached = false; activity = null
                    msgs.lastOrNull { it.role == "assistant" }?.let { MsgExtrasStore.clearPendingMedia(it.id) }
                }
                if (LiveChats.activePending === liveHolder && !busy) LiveChats.activePending = null
                if (track) BgTasks.finish(liveId, endStatus) else WorkLive.drop(liveId)
                syncBgWork()
            }
        }
        // Watchdog: never a silent wait. "Taking longer" after 20s without progress; after 90s without any progress the turn ends in a visible error with Retry.
        // A detached background build (stage/lab/3D: the chat stays free) gets 5 min — the live server composes a stage silently for 2–4 min.
        val myJob = job; if (!preview && myJob != null) AppScope.scope.launch { var sig: Any? = null; var changed = System.currentTimeMillis(); var notifiedSlow = false
            while (myJob.isActive) { kotlinx.coroutines.delay(1000)
                val l = msgs.lastOrNull(); val now = listOf(activity, l?.id, l?.text?.length, l?.thought?.length, l?.media?.size, l?.steps?.size, l?.steps?.lastOrNull()?.output)
                if (now != sig) { sig = now; changed = System.currentTimeMillis(); slow = false; notifiedSlow = false }
                val idle = System.currentTimeMillis() - changed
                if (idle > 20_000) {
                    slow = true
                    if (!notifiedSlow) {
                        notifiedSlow = true
                        workerId?.let { wid -> BgTasks.update(wid, listOf(tr(R.string.ct_slow))) }
                    }
                }
                if (idle > (if (detached) 300_000 else 90_000) && !polling && myJob.isActive) { myJob.cancel(StallCancel(tr(R.string.ct_stalled))); myJob.join()
                    if (job == null || job === myJob) { busy = false; detached = false; if (held.isNotEmpty()) { queued.addAll(0, held.toList()); held.clear() }; activity = null; slow = false; syncBgWork() }
                    val last = msgs.lastOrNull()
                    if (last != null && last.role == "assistant" && last.text.isBlank() && last.media.isEmpty()) msgs[msgs.size - 1] = last.copy(text = tr(R.string.ct_stalled), kind = "error")
                    else if (last?.kind != "error") msgs.add(Msg("assistant", tr(R.string.ct_stalled), "error"))
                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } } }
            slow = false }
    }

    LaunchedEffect(busy) {
        if (!busy && queued.isNotEmpty() && !preview) {
            val n = queued.removeAt(0)
            clearPendingUsers(matchText = n)
            kotlinx.coroutines.delay(250)
            send(n, resend = true)
        }
    }
    val bornHere = chatIdIn == null
    val online by rememberOnline()
    LaunchedEffect(online, busy, remoteId, loading, RetryOnReconnect.reconnectTick) {
        if (preview || temp || busy || !online || loading) return@LaunchedEffect
        val rid = remoteId
        if (bornHere && rid != null) Outbox.adoptNew(ctx, rid, type)
        if (bornHere && rid != null) RetryOnReconnect.adoptBucket(ctx, rid, type)
        val item = Outbox.first(ctx, rid, type) ?: return@LaunchedEffect
        val id = item.optLong("id")
        if (!RetryOnReconnect.canDrain(ctx, id)) return@LaunchedEffect
        val retryUserId = RetryOnReconnect.messageId(ctx, id)
        val text = item.optString("t")
        if (text.isBlank()) { Outbox.drop(ctx, id); return@LaunchedEffect }
        kotlinx.coroutines.delay(300)
        if (busy || !Net.online || loading || !RetryOnReconnect.canDrain(ctx, id)) return@LaunchedEffect
        clearPendingUsers(matchQuoteId = id)
        msgs.removeAll { it.kind == "note" && it.quoteId == id }
        Outbox.drop(ctx, id)
        RetryOnReconnect.complete(ctx, id)
        val have = msgs.any { m -> m.role == "user" && m.text.isNotBlank() && (m.text == text || text.endsWith("\n\n" + m.text)) }
        send(text, resend = have, asIs = true, retryMessageId = retryUserId)
    }
    CompositionLocalProvider(LocalImageEdit provides { u: String, m: String? -> editSrc = u; mask = m; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }) {
    val dock = rememberComposerDock(); val dockH = dock.inset()
    PushThread(list, dock)
    Box(Modifier.fillMaxSize().then(if (temp) Modifier.tempWash() else Modifier)) {
    // v7 stage bridge: naje.send()/naje.ask() inside a reply stage sends into this chat.
    // v7 TextChatPanel: an intentional tap on the thread (not a scroll drag) closes the keyboard.
    val threadFocus = androidx.compose.ui.platform.LocalFocusManager.current
    val stageSnackbar = remember { SnackbarHostState() }
    var lastStageSendAt by remember(chatIdIn) { mutableLongStateOf(0L) }
    var pendingStageSend by remember(chatIdIn) { mutableStateOf<String?>(null) }
    val stageSendNow by androidx.compose.runtime.rememberUpdatedState<(String) -> Unit> { t ->
        if (busy || pendingStageSend != null) return@rememberUpdatedState
        val now = android.os.SystemClock.uptimeMillis()
        val clean = StageBridgeGuard.checkSend(t, now, lastStageSendAt) ?: return@rememberUpdatedState
        lastStageSendAt = now
        pendingStageSend = clean
    }
    val stageToastNow by androidx.compose.runtime.rememberUpdatedState<(String, StageToastKind) -> Unit> { msg, kind ->
        scope.launch {
            stageSnackbar.currentSnackbarData?.dismiss()
            stageSnackbar.showSnackbar(
                message = msg,
                actionLabel = if (kind == StageToastKind.SUCCESS) "✓" else null,
                duration = SnackbarDuration.Short,
            )
        }
    }
    val stageAttachNow by androidx.compose.runtime.rememberUpdatedState<(String, String, String, String) -> Unit> { name, mime, dataUrl, prompt ->
        if (files.size >= StageBridgeGuard.MAX_ATTACHMENTS) {
            android.widget.Toast.makeText(ctx, if (Lang.en) "Too many attachments." else "عدد المرفقات كبير جداً.", android.widget.Toast.LENGTH_SHORT).show()
            return@rememberUpdatedState
        }
        if (stageDataUrlTooLarge(dataUrl) || dataUrl.length > StageBridgeGuard.MAX_DATA_URL_CHARS) {
            stageToastNow(if (Lang.en) "File is too large to attach" else "الملف كبير جداً ولا يمكن إرفاقه", StageToastKind.INFO)
            return@rememberUpdatedState
        }
        val fid = System.nanoTime()
        val safeName = name.ifBlank { "naje-result.png" }
        val mimeNorm = normalizeStageAttachMime(mime.ifBlank { "image/png" })
        if (mimeNorm == null) {
            stageToastNow(if (Lang.en) "File type is not supported for attach" else "نوع الملف غير مدعوم للإرفاق", StageToastKind.INFO)
            return@rememberUpdatedState
        }
        files.add(JSONObject().put("id", fid).put("name", safeName).put("mimeType", mimeNorm).put("loading", true))
        prog[fid] = 0f
        if (prompt.isNotBlank() && input.isBlank()) input = prompt.take(StageBridgeGuard.MAX_SEND_CHARS)
        ComposerFocus.request()
        loads.remove(fid)?.cancel()
        val jobAttach = AppScope.scope.launch {
            val parent = this
            val decoded = withContext(kotlinx.coroutines.Dispatchers.IO) {
                val bytes = StageBridgeGuard.decodeStageDataUrl(dataUrl) ?: return@withContext null
                val excerpt = fileExcerpt(safeName, mimeNorm, bytes)
                val frame = if (mimeNorm.startsWith("image/") && !mimeNorm.contains("svg", ignoreCase = true)) decodePreview(bytes) else null
                Triple(bytes, excerpt, frame)
            }
            if (!isActive) return@launch
            val i0 = files.indexOfFirst { it.optLong("id") == fid }
            if (i0 < 0) { loads.remove(fid); prog.remove(fid); progBytes.remove(fid); return@launch }
            if (decoded == null) {
                loads.remove(fid); prog.remove(fid); progBytes.remove(fid)
                files.removeAt(i0); thumbs.remove(fid)
                android.widget.Toast.makeText(appCtx, tr(R.string.s_f54beaa5), android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            val (bytes, excerpt, frame) = decoded
            frame?.let { thumbs[fid] = it }
            val totalSize = bytes.size.toLong()
            prog[fid] = 0.10f
            progBytes[fid] = 0L to totalSize
            val upGate = java.util.concurrent.atomic.AtomicLong(0)
            val upRes = if (preview) {
                Result.success(Backend.UploadedFile("preview:$safeName", null, totalSize))
            } else {
                runCatching {
                    Backend.uploadFileWithProgress(safeName, mimeNorm, bytes, purpose = type.ifBlank { "chat" }) { sent, total ->
                        val now = android.os.SystemClock.uptimeMillis()
                        val prev = upGate.get()
                        if ((now - prev >= 80 || (sent >= total && total > 0L)) && upGate.compareAndSet(prev, now)) {
                            val frac = if (total > 0L) (0.10f + 0.90f * (sent.toFloat() / total.toFloat())).coerceIn(0.10f, 0.99f) else -1f
                            parent.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                if (files.indexOfFirst { it.optLong("id") == fid && it.optBoolean("loading") } >= 0) {
                                    prog[fid] = frac
                                    progBytes[fid] = sent to total
                                }
                            }
                        }
                    }
                }
            }
            if (!isActive) return@launch
            loads.remove(fid); prog.remove(fid); progBytes.remove(fid)
            val i = files.indexOfFirst { it.optLong("id") == fid }
            if (i < 0) return@launch
            val uploaded = upRes.getOrNull()
            if (uploaded == null) {
                val errMsg = humanError(upRes.exceptionOrNull() ?: Exception("upload_failed"))
                uploadErrs[fid] = errMsg
                files[i] = JSONObject().put("id", fid).put("name", safeName).put("mimeType", mimeNorm).put("loading", false)
                android.widget.Toast.makeText(appCtx, errMsg, android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            uploadErrs.remove(fid)
            uploadedFiles[fid] = uploaded
            // Keep the bytes for the /api/generate `files` entry: the server only
            // reads inline `data` into the model and never resolves url/fileId.
            payloads[fid] = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            files[i] = JSONObject()
                .put("id", fid)
                .put("name", safeName)
                .put("mimeType", mimeNorm)
                .put("loading", false)
                .apply {
                    if (uploaded.url.isNotBlank()) put("url", uploaded.url)
                    uploaded.fileId?.let { put("fileId", it) }
                    excerpt?.let { put("excerpt", it) }
                }
        }
        loads[fid] = jobAttach
    }
    val stageScopeId = remember { "stage-" + System.nanoTime().toString(36) }
    androidx.compose.runtime.DisposableEffect(stageScopeId) {
        val f: (String) -> Unit = { t -> stageSendNow(t) }
        val t: (String, StageToastKind) -> Unit = { m, k -> stageToastNow(m, k) }
        val a: (String, String, String, String) -> Unit = { n, m, d, p -> stageAttachNow(n, m, d, p) }
        StageRuntime.bindStageHandlers(stageScopeId, f, t, a)
        onDispose { StageRuntime.unbindStageHandlers(stageScopeId, f, t, a) }
    }
    // G2-104 preview support: show active work inside header bot icon (BgHeaderIcon) when previewing thinking/steer/trace.
    DisposableEffect(preview, PreviewFlags.screen) {
        val pvId = if (preview && PreviewFlags.screen in listOf("thinking", "steer", "trace")) "pv-chat-work" else null
        if (pvId != null) {
            BgTasks.start(pvId, type.ifBlank { "text" }, if (Lang.en) "Thinking…" else "عم يفكّر…")
            BgTasks.update(pvId, listOf(if (Lang.en) "Working on your reply…" else "شغّال على ردّك…"))
        }
        onDispose { if (pvId != null) { BgTasks.items.removeAll { it.id == pvId }; WorkLive.drop(pvId) } }
    }
    val showMaintenance = (SystemStatus.isMaintenance || (preview && PreviewFlags.screen == "maintenance")) && !SystemStatus.dismissed
    Column(Modifier.fillMaxSize()) {
        RetryOnReconnect.PendingStrip(appCtx, remoteId, type)
        if (showMaintenance && msgs.isEmpty()) {
            MaintenanceModeCard(onClose = { SystemStatus.dismissed = true }, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp))
        }
        // G2-120: AI Studio «Incognito Chat Info Modal» (3 points) — opened by tapping the stealth banner text.
        var showIncognitoModal by remember { mutableStateOf(preview && PreviewFlags.screen == "incognito") }
        StealthTempBanner(visible = temp && msgs.isNotEmpty(), onClose = { TempLeave.ask(msgs.size) { TempChat.on = false } }, onInfo = { showIncognitoModal = true })
        IncognitoInfoModal(visible = showIncognitoModal, onClose = { showIncognitoModal = false })
        // Temp chat: owner asked to drop the strip under the header — the centred TempEmpty text says it all.
        if (editSrc != null) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (mask != null) Icons.Outlined.Brush else Icons.Outlined.Edit, null, Modifier.size(16.dp), tint = Ink); Spacer(Modifier.width(8.dp))
            Text(if (mask != null) tr(R.string.s_ca27e89f) else tr(R.string.s_e95fafce), Modifier.weight(1f), color = Ink, fontSize = 13.sp)
            IconButton({ editSrc = null; mask = null }) { Icon(Icons.Outlined.Close, tr(R.string.s_c5f60175), Modifier.size(18.dp), tint = Muted) } }
        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = dockH), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
            msgs.isEmpty() && !isLiveCallActive && activeClarificationKind == null && temp -> TempEmpty(Modifier.weight(1f).padding(bottom = dockH))
            msgs.isEmpty() && !isLiveCallActive && activeClarificationKind == null -> WebEmpty(type, Modifier.weight(1f).padding(bottom = dockH), onType, tmpl, { tmpl = it; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }, st.modelLabel(type), sendNow = { send(it) }, typing = input.isNotBlank(), st = st, telegramCard = if (!temp && (!preview || PreviewFlags.sub == "telegram")) ({ NajeTelegramLinkCard(preview) }) else null) { input = it }
            else -> Box(Modifier.weight(1f).fillMaxWidth()) { LazyColumn(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { threadFocus.clearFocus() }) }, state = list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp + dockH), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                if (showMaintenance) item(key = "maintenance_card") {
                    MaintenanceModeCard(onClose = { SystemStatus.dismissed = true }, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp))
                }
                itemsIndexed(msgs, key = { _, it -> it.id }) { i, m ->
                    if (i == unreadAnchor) UnreadDivider()
                    // web shows no day chip; keep one only where the day actually changes inside a chat.
                    if (i > 0 && dayLabel(m.at) != dayLabel(msgs[i - 1].at)) {
                        Text(dayLabel(m.at), Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Muted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                    val last = m.role == "assistant" && m.id == msgs.lastOrNull()?.id
                    // DETAILS #92 — consecutive assistant turns show a small "continued" step
                    if (m.role == "assistant" && i > 0 && msgs[i - 1].role == "assistant") {
                        Text(if (Lang.en) "continued" else "استمرار", Modifier.padding(start = 4.dp, bottom = 2.dp), color = Muted, fontSize = 11.sp)
                    }
                    val prevUserPrompt = remember(m.id, i, msgs.size) {
                        (0 until i).reversed().map { msgs[it] }.firstOrNull { it.role == "user" }?.text.orEmpty()
                    }
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalStageContextPrompt provides prevUserPrompt,
                        LocalStageAttachments provides remember(m.id, i, msgs.size) { stageAttsFor(msgs, i) },
                        LocalMsgId provides m.id,
                        LocalStageHandlers provides remember {
                            StageHandlers(
                                send = { t -> stageSendNow(t) },
                                toast = { m, k -> stageToastNow(m, k) },
                                attach = { n, m, d, p -> stageAttachNow(n, m, d, p) },
                            )
                        },
                        LocalReply provides { send(it) },
                        LocalQueuedActions provides rememberQueuedActions(msgs, queued, held,
                            onStop = { job?.cancel(); busy = false; activity = null; detached = false; if (held.isNotEmpty()) { queued.addAll(0, held.toList()); held.clear() }; syncBgWork() },
                            sendNow = { text -> send(text, asIs = true) }),
                    ) { AppearIn(m.id, fromComposer = m.role == "user") { MessageShell(m, hl == m.id, onReply = { quote = it; ComposerFocus.request() }, onQuoteTap = { qid -> val i = msgs.indexOfFirst { it.id == qid }; if (i >= 0) { hl = qid; scope.launch { list.animateScrollToItem(i) } } },
                        onRegenerate = if (last && !busy) ({ val u = msgs.lastOrNull { it.role == "user" }; msgs.remove(m); u?.let { send(it.text, resend = true) } }) else null,
                        onEdit = if (m.role == "user") ({ if (busy) { job?.cancel(); busy = false; activity = null }; composerBeforeEdit = input; pendingEdit = m; input = m.text; ComposerFocus.request() }) else null, onAssistantTap = { activeMsgBar = if (activeMsgBar == m.id) null else m.id }) {
                        val retryThis: (() -> Unit)? = if (last && !busy) ({ val u = msgs.lastOrNull { it.role == "user" }; msgs.remove(m); u?.let { send(it.text, resend = true) } }) else null
                        if (m.role == "assistant" && m.text.trimStart().startsWith("__NAJE_ERROR_JSON__:")) {
                            NajeErrorCard(jsonContent = m.text, onRetry = retryThis)
                        } else if (m.role == "assistant" && m.kind == "insufficient") {
                            LimitReachedCard(Insufficient.parse(m.text) ?: Insufficient(0.0, 0.0, true, false, 0.0, null, null, m.text, m.text)) { id ->
                                st.setTierAndPower(if (type == "ui" || type == "document") "ui" else "text", id)
                            }
                        } else {
                        Column(Modifier.fillMaxWidth()) {
                        val msgSearchSources = SearchSourcesStore.forMessage(m.id)
                        val msgSearchingWeb = SearchSourcesStore.isSearching(m.id)
                        val msgSearchQueries = SearchSourcesStore.queriesFor(m.id)
                        val isStreamingThis = last && busy && !detached
                        val showReasoning = m.role == "assistant" && m.kind !in listOf("error", "insufficient", "note") &&
                            (hasTimeline(m) || msgSearchSources.isNotEmpty() || msgSearchingWeb || (isStreamingThis && type in listOf("text", "general", "ui", "document")))
                        if (showReasoning) {
                            val uiHtml = remember(m.text) { parseUi(m.text).second.orEmpty() }
                            NajeReasoningIndicator(
                                chatType = type.ifBlank { "text" },
                                rawHtml = uiHtml,
                                hasStartedContent = m.text.isNotBlank(),
                                thought = m.thought,
                                isStreaming = isStreamingThis,
                                liveActivity = if (isStreamingThis) activity.orEmpty() else "",
                                skillSteps = m.steps.map { it.title },
                                defaultOpenSheet = PreviewFlags.screen == "thinking-open" && last,
                                searchSourcesCount = if (msgSearchSources.isNotEmpty()) uniqueSiteCount(msgSearchSources) else m.searches,
                                searchSources = msgSearchSources,
                                isSearchingWeb = msgSearchingWeb,
                                searchQueries = msgSearchQueries,
                            )
                        }
                        val bubbleMsg = if (showReasoning) m.copy(thought = "", thinkMs = null, searches = 0, steps = emptyList()) else m
                        if (m.role == "assistant") {
                            MsgExtrasStore.routeInfo(m.id)?.let { routeInfo ->
                                NajeRouteParamsChip(
                                    info = routeInfo,
                                    busy = busy,
                                    onRegenerate = { updatedRoute, promptText, carried ->
                                        if (!busy) {
                                            msgs.remove(m)
                                            send(
                                                promptText,
                                                resend = true,
                                                asIs = true,
                                                routeOverride = updatedRoute,
                                                carriedFiles = carried,
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        WebChatMessageBubble(
                            m = bubbleMsg,
                            chatType = type,
                            busy = busy,
                            onQuick = { send(it) },
                            fav = m.remoteId?.let { it in favs },
                            onFav = { toggleFav(m) },
                            voted = m.remoteId?.let { votes[it] },
                            onVote = { sig -> fb = m to sig },
                            onOpenVideo = { onNewChat("video", it) },
                            onBranch = if (m.role == "assistant" && !temp) ({ onNewChat("text", "> " + m.text.take(600).replace("\n", "\n> ") + "\n\n") }) else null,
                            onSearch = if (last && !busy && (type == "text" || type == "general")) ({ st.grounding = true; val u = msgs.lastOrNull { it.role == "user" }; msgs.remove(m); u?.let { send(it.text, resend = true) } }) else null,
                            balance = currentBalance,
                            buildChrome = type == "ui",
                            onRegenerate = retryThis,
                            onVersions = if (m.role == "assistant" && (type == "ui" || (type == "image" && m.media.isNotEmpty()))) ({ versions = true }) else null,
                            editingMessageId = editingMessageId,
                            onSetEditingMessageId = { id ->
                                editingMessageId = id
                                if (id == null) {
                                    editInstruction = ""
                                    selectedCoord = null
                                }
                            },
                            editInstruction = editInstruction,
                            onEditInstructionChange = { editInstruction = it },
                            selectedCoord = selectedCoord,
                            onSelectCoord = { selectedCoord = it },
                            onOpenInpaint = { imgUrl, msgId ->
                                inpaintImageUrl = imgUrl
                                inpaintMsgId = msgId
                            },
                            hasMaskReady = mask != null && editingMessageId == m.id,
                            onApplyImageEdit = { targetMsg, instr ->
                                val imgUrl = targetMsg.media.firstOrNull { isImage(it) || it.startsWith("data:image") }
                                if (imgUrl != null) editSrc = imgUrl
                                val coord = selectedCoord?.takeIf { it.msgId == targetMsg.id }
                                val finalInstr = if (coord != null) {
                                    val px = (coord.x * 100).toInt()
                                    val py = (coord.y * 100).toInt()
                                    "$instr [at ($px%, $py%)]"
                                } else instr
                                editInstruction = ""
                                send(finalInstr)
                            },
                            isStreaming = isStreamingThis,
                            latest = m.id == msgs.lastOrNull { it.role == "assistant" }?.id,
                            tapped = activeMsgBar == m.id,
                        )
                        if (m.role == "assistant") {
                            val routeCards = MsgExtrasStore.routeCards(m.id).ifEmpty { m.routeCards }
                            if (routeCards.isNotEmpty()) NajeRouteCards(
                                routeCards,
                                onOpen = { card ->
                                    when (card.type) {
                                        "naje_build" -> {
                                            BuildView.reset++
                                            BuildView.tab = "chat"
                                            BuildPub.chatKey = ""
                                            BuildPub.project = null
                                            BuildPub.html = null
                                            BuildPub.name = null
                                            BuildView.title = null
                                            BuildView.url = null
                                            BuildView.workspace = null
                                            StudioPrefill.offer("build", card.prefill)
                                            OpenStudio.id = "build"
                                        }
                                        "naje_brand" -> { StudioPrefill.offer("brand", card.prefill); OpenStudio.id = "brand" }
                                        "naje_imagine" -> onNewChat("image", card.prefill)
                                        "naje_video" -> onNewChat("video", card.prefill)
                                        "naje_voice" -> onNewChat("voice", card.prefill)
                                        "naje_telegram" -> Unit
                                    }
                                },
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp),
                            )
                            MsgExtrasStore.uiReceipt(m.id)?.let { receipt ->
                                UiBillingReceiptCard(
                                    receipt = receipt,
                                    initialExpanded = PreviewFlags.screen == "receipt-open",
                                )
                            }
                        }
                        }
                        }
                    } } } }
                val followAssistant = msgs.lastOrNull()?.takeIf {
                    it.role == "assistant" && it.text.isNotBlank() && it.kind !in listOf("error", "insufficient", "note", "progress")
                }
                if ((type == "text" || type == "general") && !busy && !temp && followAssistant != null) {
                    val lastUserText = msgs.lastOrNull { it.role == "user" }?.text.orEmpty()
                    item(key = "follow_ups_${followAssistant.id}") {
                        FollowUpsRow(
                            chatId = remoteId,
                            messageId = followAssistant.id,
                            lastUserText = lastUserText,
                            lastAnswerText = followAssistant.text,
                            enabled = true,
                            onFill = { setInput(it) },
                            onSend = { send(it) },
                            onThinkHarder = {
                                val planned = highestReasoningTier(UserTier.rank, UserFlags.admin || UserTier.isAdmin, UserTier.hasRecharged, UserTier.rechargeKnown)
                                st.setTierAndPower(type, planned.id, planned.level)
                                msgs.remove(followAssistant)
                                if (lastUserText.isNotBlank()) send(lastUserText, resend = true)
                            },
                            onQuickAnswer = {
                                val fast = fastestTier()
                                st.setTierAndPower(type, fast.id, fast.level)
                                msgs.remove(followAssistant)
                                if (lastUserText.isNotBlank()) send(lastUserText, resend = true)
                            },
                        )
                    }
                }
                val agentFlagsNow = AgentUiFlags.snapshot()
                if (agentFlagsNow.anyEnabled && agentFeed.hasContent) {
                    item(key = "agent_tools") {
                        BoundAgentTranscriptSection(
                            feed = agentFeed,
                            flags = agentFlagsNow,
                            preview = preview,
                            scope = scope,
                            ctx = ctx,
                            sessionId = remoteId ?: chatIdIn.orEmpty(),
                        )
                    }
                }
                if (isLiveCallActive && liveCallDraft != null) {
                    item(key = "live_call_draft_bubbles") {
                        LiveCallDraftBubbles(liveCallDraft!!)
                    }
                }
                // Normal chat thinking indicator: while waiting show "Thinking" with the pulsing N under it,
                // then transition seamlessly into live snippets of the reasoning stream.
                val hasInlinePending = msgs.lastOrNull()?.let { MsgExtrasStore.pendingMedia(it.id) != null } == true
                if (busy && !detached && !hasInlinePending) item {
                    val lastMsg = msgs.lastOrNull()
                    val streaming = lastMsg?.let { it.role == "assistant" && it.text.isNotBlank() && it.media.isEmpty() } == true
                    val hasAssistantTail = lastMsg?.role == "assistant" && lastMsg.kind !in listOf("error", "insufficient", "note")
                    if (streaming && queued.isEmpty()) {
                        InkCaret(blinking = !LocalStill.current)
                    } else {
                        Column {
                            if (!hasAssistantTail && type in listOf("text", "general", "ui", "document")) {
                                NajeReasoningIndicator(
                                    chatType = type.ifBlank { "text" },
                                    isStreaming = true,
                                    liveActivity = activity.orEmpty(),
                                    searchSources = SearchSourcesStore.forLive(workerId),
                                    isSearchingWeb = SearchSourcesStore.isSearchingLive(workerId),
                                    searchQueries = SearchSourcesStore.queriesForLive(workerId),
                                )
                            }
                            when (type) {
                                "image" -> InkPlaceholder("image", parseAspectRatio(st.aspect), null)
                                "video" -> Column {
                                    InkPlaceholder("video", if (st.videoAspect == "9:16") 9f / 16f else 16f / 9f, null)
                                    if (GenSegments.count > 1) SegmentTrack(GenSegments.index, GenSegments.count)
                                }
                                "voice" -> InkPlaceholder("voice", 1f, null)
                            }
                            if (polling && type in listOf("image", "video", "voice", "document")) {
                                NajeProgressLine(
                                    jobId = activeJobId,
                                    jobType = type,
                                    stepLabel = activity,
                                )
                            }
                        }
                    }
                }
                if (activeClarificationKind != null) {
                    item(key = "active_clarification_card") {
                        ActiveClarificationThreadCard(
                            kind = activeClarificationKind!!,
                            disabled = busy,
                            onClose = { activeClarificationKind = null },
                            onSubmitPlan = { compiledPrompt ->
                                activeClarificationKind = null
                                send(compiledPrompt)
                            },
                        )
                    }
                }
            }
            var seen by remember { mutableIntStateOf(msgs.size) }; LaunchedEffect(list.canScrollForward, msgs.size) { if (!list.canScrollForward) seen = msgs.size }
            Box(Modifier.matchParentSize().padding(bottom = dockH)) { JumpDown(list.canScrollForward, (msgs.size - seen).coerceAtLeast(0)) { scope.launch { list.animateScrollToItem(maxOf(0, list.layoutInfo.totalItemsCount - 1)) } } } }
        }
    }
    SnackbarHost(stageSnackbar, Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 12.dp).padding(bottom = dockH))
    CompositionLocalProvider(LocalNajeScreenBg provides (if (temp) Paper else null)) {
    Column(Modifier.align(Alignment.BottomCenter).asDock(dock).najeComposerSurround()) {
        pendingStageSend?.let { prompt ->
            AlertDialog(
                onDismissRequest = { pendingStageSend = null },
                containerColor = Tile,
                title = { Text(if (Lang.en) "Send message from stage?" else "إرسال رسالة من العرض التفاعلي؟", fontSize = 17.sp) },
                text = { Text(prompt.take(400), color = Muted, maxLines = 6, overflow = TextOverflow.Ellipsis) },
                confirmButton = {
                    Button(
                        onClick = {
                            pendingStageSend = null
                            if (!busy) send(prompt)
                            else android.widget.Toast.makeText(ctx, if (Lang.en) "Still finishing the last request — tap retry." else "لسا بنخلّص الطلب السابق — اضغط إعادة المحاولة.", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background),
                    ) { Text(if (Lang.en) "Send" else "إرسال") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingStageSend = null }) {
                        Text(if (Lang.en) "Cancel" else "إلغاء", color = Ink)
                    }
                },
            )
        }
        // Mode pills stay on the empty chat while the keyboard is open or the user is typing.
        // Web hides the mode bar while typing / keyboard open; app keeps it (owner rule nov27: empty home never hides chips on type).
        if (msgs.isEmpty() && !loading && !busy && !temp && !TempChat.on && editSrc == null && pendingEdit == null) ModeTabs(type, paired = false) { id -> if (id.startsWith("studio:")) OpenStudio.id = id.removePrefix("studio:") else if (id != type) onType(id) }
        ActiveSkillChip()
        EditUndoChip(pendingEdit != null) { setInput(composerBeforeEdit.orEmpty()); pendingEdit = null; composerBeforeEdit = null }
        QuoteBar(quote) { quote = null }
        DictationDraftChip(dictation)
        pasteChip?.let { (txt, lines) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Raised).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp), tint = Ink)
                Text(if (Lang.en) "Pasted text · $lines lines" else "نص ملصق · $lines أسطر", Modifier.weight(1f).padding(horizontal = 10.dp), color = Ink, fontSize = 13.sp, maxLines = 1)
                IconButton({ pasteChip = null }, Modifier.size(48.dp)) { Icon(Icons.Outlined.Close, tr(R.string.s_eed790a8), tint = Muted, modifier = Modifier.size(18.dp)) }
            }
        }
        // P0 calm: no action pills above composer for text/general (website one-row).
        val composerActions: List<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>> = emptyList()
        LaunchedEffect(isLiveCallActive) { if (isLiveCallActive) LiveCallInsufficient.clear() }
        if (type != "ui" && isLiveCallActive) {
            NajeLiveCallOverlay(
                isActive = isLiveCallActive,
                preview = preview,
                onEndCall = {
                    isLiveCallActive = false
                    liveCallDraft = null
                    LiveCallInsufficient.take()?.let { ins ->
                        PayGate.reason = ins
                        msgs.add(ins.toMsg())
                        scope.launch { runCatching { list.animateScrollToItem(maxOf(0, msgs.size - 1)) } }
                    }
                },
                onTurnComplete = { uText, aText, _ ->
                    val um = Msg("user", uText)
                    val am = Msg("assistant", aText)
                    msgs.add(um)
                    msgs.add(am)
                    scope.launch {
                        runCatching { list.animateScrollToItem(maxOf(0, msgs.size - 1)) }
                        if (!preview && !temp) {
                            val cid = remoteId ?: runCatching { Backend.newChat("text", uText.take(36).ifBlank { if (Lang.en) "Live call" else "مكالمة مع ناجي" }) }.getOrNull()?.also { assignRemoteId(it) }
                            cid?.let { id ->
                                runCatching { Backend.saveMessage(id, "user", uText) }
                                runCatching {
                                    val mid = Backend.saveMessage(id, "assistant", aText)
                                    val idx = msgs.indexOfFirst { it.id == am.id }
                                    if (idx >= 0) msgs[idx] = am.copy(remoteId = mid)
                                    Backend.touchChat(id, null)
                                }
                            }
                        }
                    }
                },
                onLiveDraftChange = { liveCallDraft = it },
                onOpenAttachmentMenu = { galleryPicker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onOpenCamera = { openCamera() },
                chatHistory = msgs.filter { shouldIncludeInModelHistory(it) }.map { (if (it.role == "assistant") "assistant" else "user") to it.text },
            )
        } else {
        val composerFiles = files.map { o ->
            val fid = o.optLong("id")
            val bp = progBytes[fid]
            ComposerFile(
                name = o.optString("name"),
                mime = o.optString("mimeType"),
                loading = o.optBoolean("loading"),
                preview = thumbs[fid],
                progress = prog[fid] ?: -1f,
                sentBytes = bp?.first ?: 0L,
                totalBytes = bp?.second ?: 0L,
                error = uploadErrs[fid],
                uploadedUrl = o.optString("url").takeIf { it.isNotBlank() },
            )
        }
        val removeFileAt: (Int) -> Unit = { i -> val id = files.getOrNull(i)?.optLong("id") ?: 0L; if (id != 0L) { loads.remove(id)?.cancel(); thumbs.remove(id); prog.remove(id); progBytes.remove(id); uploadErrs.remove(id); uploadedFiles.remove(id); sourceUris.remove(id); payloads.remove(id) }; if (i in files.indices) files.removeAt(i) }
        val retryFileAt: (Int) -> Unit = { i ->
            val id = files.getOrNull(i)?.optLong("id") ?: 0L
            sourceUris[id]?.let { (u, fn, fm) -> takeUri(u, fn, fm, retryId = id) }
        }
        WebComposer(input, ::setInput, busy && !detached, onStop = { job?.cancel(); if (held.isNotEmpty()) { queued.addAll(0, held.toList()); held.clear() }; detached = false; busy = false; activity = null; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }, type, composerFiles, onAttach = { pop = null; attachMenu = true }, onMic = { dictation.toggle() }, onMicLong = { dictation.toggleLanguage() }, dictating = dictation.active, dictationConnecting = dictation.connecting, dictationLevel = dictation.level, interimText = dictation.interimText, onCancelDictation = { dictation.cancel() }, style = if ((type == "image" || type == "video") && (tmpl != null || msgs.isNotEmpty())) (tmpl?.name ?: tr(R.string.s_e676bb79)) else null, onStyle = { when (type) { "image" -> { imageStudioTab = ImageStudioTab.Styles; showImageStudioModal = true }; "video" -> showVideoStudioModal = true; else -> showTmpl = true } }, onRemove = removeFileAt, onRetryFile = retryFileAt, onMoveFile = { i, d -> if (i in files.indices) { val j = (i + d).coerceIn(0, files.lastIndex); if (j != i) files.add(j, files.removeAt(i)) } }, onSettings = { when (type) { "document" -> showDocSettings = !showDocSettings; "image" -> showImageSettings = !showImageSettings; "video" -> showVideoSettings = !showVideoSettings; else -> showSettings = true } }, grounding = st.grounding,
            actions = composerActions, controls = if (TempChat.on) emptyList() else st.summary(type), onModel = { showModels = true }, textTier = if (TempChat.on) null else st.textTier, textThinking = st.activeThinkingLevelFor(st.textTier), onTextTier = { t, l -> st.setTierAndPower(type, t, l) }, chips = if (TempChat.on) emptyList() else genChips(type, st), onChip = { attachMenu = false; pop = if (pop == it) null else it; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }, activeChip = pop, overlay = pop?.let { k -> { GenPopover(k, type, st, files.size) { pop = null } } },
            cost = when (type) { "image" -> GenPricing.image(st, files.size); "video" -> GenPricing.video(st, files.size); else -> null }?.takeIf { GenPricing.live }?.let { c -> (if (type == "video") GenPricing.fmtVideo(c, st.videoModel) else GenPricing.fmt(c)) + (if (currentBalance != null && currentBalance < c) (if (Lang.en) " · not enough" else " · ما بتكفي") else "") },
            onGrounding = { st.grounding = !st.grounding; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
            hasPaste = pasteChip != null,
            uiMode = if (type == "ui") st.uiMode else null,
            onUiMode = if (type == "ui") ({ st.uiMode = it }) else null,
            inbox = when {
                type == "image" -> ({
                    ImageSettingsPanel(
                        visible = showImageSettings,
                        st = st,
                        filesCount = files.size,
                        onClose = { showImageSettings = false },
                    )
                })
                type == "video" -> ({
                    VideoSettingsPanel(
                        visible = showVideoSettings,
                        st = st,
                        filesCount = files.size,
                        onClose = { showVideoSettings = false },
                    )
                })
                type == "voice" && st.voiceMode == "dual" -> ({
                    DualDialogueHelperBar(
                        input = input,
                        speaker1Name = st.spk1Name,
                        speaker2Name = st.spk2Name,
                        onInsertNextSpeaker = { insertDualSpeaker(sameSpeaker = false) },
                        onEditNames = { showDualSpeakersModal = true },
                    )
                })
                type == "text" || type == "general" || type == "document" -> ({
                    val curDoc = st.activeDocType(type)
                    DocSettingsPanel(
                        visible = showDocSettings,
                        docType = curDoc,
                        onDocType = { st.setActiveDocType(type, it) },
                        slidesCount = st.slides.toIntOrNull() ?: 8,
                        onSlidesCount = { st.slides = it.toString() },
                        paperSize = st.paper,
                        onPaperSize = { st.paper = it },
                        pagesCount = st.pages.toIntOrNull() ?: 5,
                        onPagesCount = { st.pages = it.toString() },
                        onClose = { showDocSettings = false },
                    )
                    if (type == "text" || type == "general") {
                        NajeComputerChip(
                            enabled = najeComputer.enabled,
                            onDisable = { najeComputer.turnOff() },
                            onOpenDesktop = { najeComputer.openDesktop(ctx, onSendPrompt = { msg -> najeComputer.enabled = true; send(msg) }) },
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    if (curDoc != "none" && !showDocSettings) {
                        DocActiveBadge(
                            docType = curDoc,
                            slidesCount = st.slides.toIntOrNull() ?: 8,
                            pagesCount = st.pages.toIntOrNull() ?: 5,
                            paperSize = st.paper,
                            onToggle = { showDocSettings = !showDocSettings },
                            onClear = if (type != "document") ({ st.setActiveDocType(type, "none") }) else null,
                        )
                    }
                    if ((type == "text" || type == "general") && !dismissedInfographicChip && input.trim().length > 3 && INFOGRAPHIC_TRIGGER_REGEX.containsMatchIn(input)) {
                        InfographicSuggestionChip(
                            onSmartInfographic = {
                                if (!input.startsWith("صمم إنفوجرافيك")) {
                                    input = "صمم إنفوجرافيك احترافي يوضح: $input"
                                }
                                dismissedInfographicChip = true
                            },
                            onBrowseTemplates = {
                                showInfographicModal = true
                                dismissedInfographicChip = true
                            },
                            onDismiss = { dismissedInfographicChip = true },
                        )
                    }
                })
                else -> null
            },
            liveActivity = if (busy && !detached) (if (slow) tr(R.string.ct_slow) else activity) else null,
            onCursorChange = if (type == "voice" && st.voiceMode == "dual") ({ composerCursor = it }) else null,
            onDualEnter = if (type == "voice" && st.voiceMode == "dual") ({ at -> insertDualSpeaker(sameSpeaker = false, at = at) }) else null,
            onDualShiftEnter = if (type == "voice" && st.voiceMode == "dual") ({ at -> insertDualSpeaker(sameSpeaker = true, at = at) }) else null,
            cursorRequest = cursorRequest,
            onCursorRequestConsumed = { cursorRequest = null },
            onSend = {
                val finalInput = if (dictation.active) dictation.commitAndStop() else input
                val body = listOfNotNull(pasteChip?.first, finalInput.takeIf { it.isNotBlank() }).joinToString("\n\n")
                pasteChip = null; send(body)
            },
            attachOpen = attachMenu,
            onAttachDismiss = { attachMenu = false },
            onLiveCall = { isLiveCallActive = true },
            voiceMode = st.voiceMode,
            onOpenDualDialogue = if (type == "voice") ({ showDualSpeakersModal = true }) else null,
            imageSpeedMode = st.imageSpeedMode,
            onToggleImageSpeed = if (type == "image" && !TempChat.on) ({
                st.imageSpeedMode = if (st.imageSpeedMode == "high") "fast" else "high"
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }) else null,
            attachPanel = {
                val textBox = type == "text" || type == "general"
                AttachSheet(type == "image", { attachMenu = false; galleryPicker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }, { attachMenu = false; openCamera() }, { attachMenu = false; picker.launch(arrayOf("*/*")) },
                    { attachMenu = false }, thinking = st.thinkDeep, onThinking = if (textBox) ({ st.thinkDeep = it }) else null, search = st.grounding, onSearch = if (textBox) ({ st.grounding = it }) else null,
                    onSkills = if (textBox && !TempChat.on) ({ attachMenu = false; showAttachSkills = true }) else null, onConnectors = null,
                    onStyles = when (type) {
                        "image" -> ({ attachMenu = false; imageStudioTab = ImageStudioTab.Styles; showImageStudioModal = true })
                        "video" -> ({ attachMenu = false; showVideoStudioModal = true })
                        else -> null
                    },
                    onImageStudio = if (type == "image") ({ attachMenu = false; pop = null; imageStudioTab = ImageStudioTab.Aspect; showImageStudioModal = true }) else null,
                    onDocSettings = if (textBox || type == "document") ({ attachMenu = false; showDocSettings = !showDocSettings }) else null,
                    onImageSettings = if (type == "image") ({ attachMenu = false; pop = null; showImageSettings = !showImageSettings }) else null,
                    onVideoSettings = if (type == "video") ({ attachMenu = false; pop = null; showVideoSettings = !showVideoSettings }) else null,
                    onMicroDetails = null,
                    najeComputer = najeComputer.enabled,
                    najeComputerEligible = najeComputer.eligible,
                    onNajeComputer = if (textBox) ({ attachMenu = false; najeComputer.openDesktop(ctx, onSendPrompt = { msg -> najeComputer.enabled = true; send(msg) }) }) else null,
                    onPaste = if (!textBox) null else {
                        {
                            attachMenu = false
                            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val item = cm.primaryClip?.getItemAt(0)
                            val imgUri = item?.uri
                            if (imgUri != null) takeUri(imgUri, "paste_${System.currentTimeMillis()}.png", "image/png")
                            else android.widget.Toast.makeText(ctx, if (Lang.en) "No image on clipboard" else "لا صورة في الحافظة", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    })
            })
        }
    }
    }
    }
    }
    if (showFullScreenCamera) {
        NajeFullScreenCamera(
            onCaptured = { uri, fileName ->
                showFullScreenCamera = false
                takeUri(uri, fileName, "image/jpeg")
            },
            onOpenGallery = {
                showFullScreenCamera = false
                galleryPicker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showFullScreenCamera = false },
        )
    }
    if (inpaintImageUrl != null) {
        val targetUrl = inpaintImageUrl!!
        InpaintDialog(
            url = targetUrl,
            apply = { maskB64 ->
                inpaintImageUrl = null
                inpaintMsgId?.let { editingMessageId = it }
                editSrc = targetUrl
                mask = maskB64
                editInstruction = ""
                android.widget.Toast.makeText(
                    ctx,
                    if (Lang.en) "Mask ready! Write your edit and tap Apply." else "تم تحديد القناع بالفرشاة! اكتب تفاصيل التعديل واضغط تطبيق.",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            },
            dismiss = { inpaintImageUrl = null },
        )
    }
    if (showModels) ModelSheet(type, st) { showModels = false }
    if (paywall) PaywallSheet { paywall = false }
    risk?.let { (p, r) -> TextRiskSheet(r, onPro = { risk = null; st.imageModel = "nova"; send(p, resend = true, ack = true, forceModel = "nova") }, onKeep = { risk = null; send(p, resend = true, ack = true) }) { risk = null } }
    if (showAttachSkills) SkillsSheet { showAttachSkills = false }
    // Hoisted: one sheet for the whole screen (StepList rows only set StepsSheetState.open).
    if (StepsSheetState.open != null) StepsSheet()
        if (showTmpl) TemplateSheet(if (type == "video") VIDEO_TEMPLATES else IMAGE_TEMPLATES, tmpl, { tmpl = it; showTmpl = false }, isVideo = type == "video") { showTmpl = false }
    NajeImageStudioDialog(
        isOpen = showImageStudioModal,
        onClose = { showImageStudioModal = false },
        initialTab = imageStudioTab,
        aspectRatio = st.aspect,
        onAspectRatioChange = { st.aspect = it; st.imagePreset = "" },
        selectedTemplate = tmpl,
        onSelectTemplate = { tmpl = it },
        imageTemplates = IMAGE_TEMPLATES,
        files = files.map { o -> val fid = o.optLong("id"); val bp = progBytes[fid]; ComposerFile(o.optString("name"), o.optString("mimeType"), o.optBoolean("loading"), thumbs[fid], prog[fid] ?: -1f, bp?.first ?: 0L, bp?.second ?: 0L, uploadErrs[fid], o.optString("url").takeIf { it.isNotBlank() }) },
        onPickReferenceImage = { galleryPicker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRemoveFile = { i -> val id = files.getOrNull(i)?.optLong("id") ?: 0L; if (id != 0L) { loads.remove(id)?.cancel(); thumbs.remove(id); prog.remove(id); progBytes.remove(id); uploadErrs.remove(id); uploadedFiles.remove(id); sourceUris.remove(id); payloads.remove(id) }; if (i in files.indices) files.removeAt(i) },
    )
    NajeVideoStudioDialog(
        isOpen = showVideoStudioModal,
        onClose = { showVideoStudioModal = false },
        selectedTemplate = tmpl,
        onSelectTemplate = { tmpl = it },
        videoTemplates = VIDEO_TEMPLATES,
    )
    fb?.let { (m, sig) -> FeedbackSheet(sig) { reasons, note -> fb = null; m.remoteId?.let { votes[it] = sig }
        if (!preview) scope.launch { runCatching { Backend.fsCreate("feedback_signals", JSONObject().put("ownerId", Backend.uid).put("chatId", remoteId).put("messageId", m.remoteId).put("chatType", type)
            .put("decision_matrix_key", "${type}_" + when (type) { "image" -> st.imagePreset.ifBlank { st.imageModel }; "document" -> st.docFormat; else -> st.textTier }).put("signal", sig).put("reasons", JSONArray(reasons)).put("note", note.trim())
            .put("templateId", JSONObject.NULL).put("isEdit", false).put("modelUsed", when (type) { "image" -> st.imageModel; "video" -> st.videoModel; else -> st.textTier }).put("createdAt", System.currentTimeMillis())) }
            android.widget.Toast.makeText(ctx, tr(R.string.s_d0091352), android.widget.Toast.LENGTH_SHORT).show() } } }
    if (versions) VersionSheet(type, remoteId, preview, msgs.filter { it.role == "assistant" }, onRestore = { txt -> msgs.add(Msg("assistant", txt)) }) { versions = false }
    if (showSettings) SettingsSheet(type, st) { showSettings = false }
    NajeMicroDetailsModal(
        isOpen = showMicroDetailsModal,
        onClose = { showMicroDetailsModal = false },
        onInsertPlanningCard = { kind ->
            activeClarificationKind = kind
            scope.launch {
                kotlinx.coroutines.delay(100)
                val lastIdx = maxOf(0, list.layoutInfo.totalItemsCount - 1)
                runCatching { list.animateScrollToItem(lastIdx) }
            }
        },
    )
    InfographicTemplatesModal(
        isOpen = showInfographicModal,
        onClose = { showInfographicModal = false },
        onSelectTemplate = { _, prompt ->
            // Preserve the user's own composer data: append the template description for review.
            input = combineTemplatePrompt(input, prompt)
            showInfographicModal = false
            ComposerFocus.request()
        },
    )
    DualSpeakersSetupModal(
        isOpen = showDualSpeakersModal,
        onClose = { showDualSpeakersModal = false },
        voiceMode = st.voiceMode,
        speaker1Name = st.spk1Name,
        speaker2Name = st.spk2Name,
        speaker1Voice = st.spk1,
        speaker2Voice = st.spk2,
        playingVoiceSample = playingVoiceSample,
        playVoicePreview = { vid ->
            if (playingVoiceSample == vid) {
                runCatching { samplePlayer?.stop() }
                playingVoiceSample = null
            } else {
                playingVoiceSample = vid
                playSample(vid)
            }
        },
        onSwitchToSingle = { st.voiceMode = "single" },
        onConfirmDual = { cfg ->
            st.spk1Name = cfg.name1
            st.spk2Name = cfg.name2
            st.spk1 = cfg.voice1
            st.spk2 = cfg.voice2
            st.voiceMode = "dual"
            if (input.isBlank()) {
                input = "${cfg.name1}: "
            }
            ComposerFocus.request()
        },
        preview = preview,
    )
}

@Composable
fun WebEmpty(type: String, modifier: Modifier, onType: (String) -> Unit, tmpl: Tmpl? = null, onTmpl: (Tmpl?) -> Unit = {}, modelName: String = "", sendNow: ((String) -> Unit)? = null, typing: Boolean = false, st: GenSettings? = null, telegramCard: (@Composable () -> Unit)? = null, pick: (String) -> Unit): Unit {
    if (type == "text" || type == "general") AiWelcome(modifier, webFirstName(), pick, pick, typing, telegramCard)
    else if (type == "voice") VoiceWelcome(modifier, typing, st?.spk1Name.orEmpty(), st?.spk2Name.orEmpty()) { p, dual -> st?.voiceMode = if (dual) "dual" else "single"; pick(p) }
    else if (type == "image" || type == "video") StyleWall(if (type == "video") VIDEO_TEMPLATES else IMAGE_TEMPLATES, tmpl, onTmpl, type, modifier)
    else {
        val kind = siteKind(type)
        if (kind != null) SiteKindEmpty(kind, modifier) { p -> (sendNow ?: pick)(p) }
        else Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp)) {
            Spacer(Modifier.height(14.dp))
            Text(tr(R.string.s_a1c067e9), style = MaterialTheme.typography.headlineSmall, color = Ink)
            Text(chatTypeOf(type)?.hint ?: CHAT_TYPES.firstOrNull()?.hint.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(28.dp))
            // A5 (release 226): website TextChatPanel PROMPT_STARTERS, a 2-column pill grid, for text chats.
            if (type.isBlank() || type == "text" || type == "general") {
                WebStarterGrid(pick)
            } else {
            val starters = TYPE_STARTERS[type].orEmpty()
            if (starters.isNotEmpty()) Column(Modifier.fillMaxWidth().tile(18.dp)) {
                starters.forEachIndexed { i, s ->
                    if (i > 0) NajeDivider()
                    Column(Modifier.fillMaxWidth().clickable { pick(s.prompt) }.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(s.title, color = Ink, style = MaterialTheme.typography.bodyLarge)
                        Text(s.desc, color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
            }
        }
    }
}

/** web chatTypeConfig empty hero + feature cards (voice, build). A tap sends the card prompt. */
private data class SiteFeat(val title: String, val desc: String, val prompt: String, val badge: String)
private data class SiteKind(val name: String, val title: String, val sub: String, val color: androidx.compose.ui.graphics.Color, val tint: androidx.compose.ui.graphics.Color, val mark: androidx.compose.ui.graphics.vector.ImageVector, val cards: List<SiteFeat>)
private fun siteKind(type: String): SiteKind? {
    fun c(argb: Long) = androidx.compose.ui.graphics.Color(argb.toInt())
    val en = Lang.en
    return when (type) {
        "voice" -> SiteKind(if (en) "Voice Studio" else "محادثة صوتية", if (en) "Voiceover and speech studio" else "استوديو النطق والتعليق الصوتي", if (en) "Arabic voiceovers, podcasts, and two-voice dialogue." else "إنتاج مقاطع صوتية وبودكاست وحوارات ثنائية بأصوات عربية طبيعية عالية النقاء.", c(0xFF8B5CF6), c(0x1F8B5CF6), Icons.Outlined.Mic, listOf(
            SiteFeat(if (en) "Ad voiceover" else "تعليق صوتي إعلاني تسويقي", if (en) "A bright ad read for a product." else "صياغة نبرة إعلانية حماسية وجذابة لترويج تطبيق أو منتج جديد.", "مرحباً بكم في منصتنا الرائدة، حيث يتحول خيالكم إلى واقع ملموس بدقة لا مثيل لها.", if (en) "Ad" else "إعلاني"),
            SiteFeat(if (en) "Two-voice podcast" else "حوار بودكاست ثنائي تفاعلي", if (en) "A host and a guest, turn by turn." else "سيناريو حواري شيق بين معلقين اثنين مع تبادل أدوار سلس وطبيعي.", "المقدم: مرحباً بكم في حلقة اليوم، معي خبير الذكاء الاصطناعي لمناقشة مستقبل التقنية.\nالضيف: أهلاً بك وبالمستمعين الأعزاء، يسعدني التواجد معكم.", if (en) "Podcast" else "بودكاست ثنائي"),
            SiteFeat(if (en) "Documentary tone" else "نبرة وثائقية تأملية عميقة", if (en) "A quiet read for a film or a story." else "تعليق هادئ ومؤثر مناسب للأفلام الوثائقية والروايات الأدبية.", "في أعماق الصحراء العربية، كانت الرمال تحكي قصصاً من الصبر والمجد عبر آلاف السنين.", if (en) "Doc" else "وثائقي"),
            SiteFeat(if (en) "Welcome line" else "رسالة ترحيبية وتوجيهية رسمية", if (en) "A calm line for an event or a lobby." else "صوت هادئ وموثوق للرد الآلي وتوجيه العملاء في المؤتمرات والفعاليات.", "أهلاً بكم في قمة الابتكار الرقمي، يرجى التوجه إلى القاعة الرئيسية لبدء الجلسات الافتتاحية.", if (en) "Welcome" else "ترحيب رسمي")))
        "ui" -> SiteKind(if (en) "Build Web UI" else "بناء المواقع والتطبيقات", if (en) "Build the app" else "ابني التطبيق — بناء المواقع والتطبيقات", if (en) "Design and build a live site or app." else "تصميم وبناء تطبيقات ومواقع تفاعلية عصرية مع معاينة حية فورية وتوليد كود نظيف.", c(0xFF0EA5E9), c(0x1F0EA5E9), LuLayoutGrid, listOf(
            SiteFeat(if (en) "SaaS landing page" else "صفحة هبوط منصة SaaS عصرية", if (en) "Header, pricing, quotes, and a signup." else "هيدر جذاب، بطاقات تسعير، آراء العملاء، وزر اشتراك تفاعلي.", "صمم صفحة هبوط عصرية لمنصة إدارة مشاريع سحابية بتدرجات داكنة زجاجية وبطاقات إحصائيات تفاعلية", "Landing Page"),
            SiteFeat(if (en) "Analytics dashboard" else "لوحة تحكم إحصائيات ومؤشرات", if (en) "Charts, KPI cards, and a user table." else "رسوم بيانية، بطاقات KPI، جدول مستخدمين، وقائمة تنقل جانبية.", "صمم لوحة تحكم Analytics متكاملة تحتوي على مؤشرات الإيرادات والمبيعات ومخطط بياني وجدول طلبات", "Dashboard"),
            SiteFeat(if (en) "Phone storefront" else "واجهة متجر إلكتروني للهواتف", if (en) "A product grid, filters, and a cart." else "شبكة منتجات مع فلاتر ذكية وسلة شراء عائمة وبطاقات فخمة.", "صمم واجهة متجر هواتف وإلكترونيات أنيق مع بطاقات منتجات وزر إضافة للسلة وتقييم النجوم", "E-Commerce"),
            SiteFeat(if (en) "Sign-in and profile" else "بوابة تسجيل دخول وملف شخصي", if (en) "An auth form with a Google button." else "نموذج مصادقة أنيق مع دعم تسجيل الدخول الاجتماعي وحفظ البيانات.", "صمم نموذج تسجيل دخول واشتراك تفاعلي بخلفية ضبابية مع حقول التحقق وزر الدخول عبر جوجل", "Auth UI")))
        else -> null
    }
}

@Composable private fun SiteKindEmpty(k: SiteKind, modifier: Modifier, send: (String) -> Unit) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(k.color), contentAlignment = Alignment.Center) { Icon(k.mark, null, Modifier.size(28.dp), tint = androidx.compose.ui.graphics.Color.White) }
        Row(Modifier.padding(top = 12.dp).clip(RoundedCornerShape(999.dp)).background(k.tint).border(1.5.dp, k.color.copy(alpha = .32f), RoundedCornerShape(999.dp)).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(k.mark, null, Modifier.size(14.dp), tint = k.color); Spacer(Modifier.width(6.dp)); Text(k.name, color = k.color, fontSize = 12.sp, fontWeight = FontWeight.Black)
        }
        Text(k.title, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Text(k.sub, color = Muted, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(k.color)); Spacer(Modifier.width(8.dp))
            Text((if (Lang.en) "Ideas · " else "أفكار ") + k.name, Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Black, fontSize = 13.sp)
            Text(if (Lang.en) "Try now" else "جرّب الآن", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        k.cards.forEach { f ->
            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).najeEmptyCard(16.dp, k.color.copy(alpha = .24f)).clickable { send(f.prompt) }.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(f.title, Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Text(f.badge, color = k.color, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(k.tint).border(1.dp, k.color.copy(alpha = .32f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                }
                Text(f.desc, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
                Text((if (Lang.en) "Quick try: " else "تجربة سريعة: ") + "\"" + f.prompt.take(72) + "\"", color = k.color, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** New image/video chat: the 50 web styles grid (AI Studio TextChatPanel.tsx:1149-1361). */
@Composable fun StyleWall(list: List<Tmpl>, sel: Tmpl?, pick: (Tmpl?) -> Unit, type: String = "image", modifier: Modifier = Modifier) {
    var q by remember { mutableStateOf("") }
    val en = Lang.en
    val dark = IsDark
    val isVideo = type == "video"
    val title = if (isVideo) (if (en) "Video Styles & Templates" else "أنماط وتصاميم الفيديو") else (if (en) "Image Styles & Templates" else "أنماط وتصاميم الصور")
    val placeholder = if (isVideo) (if (en) "Search 50 video styles..." else "ابحث في أنماط الفيديو الـ 50...") else (if (en) "Search 50 styles..." else "ابحث في الأنماط الـ 50...")
    val trimmed = q.trim()
    val found = remember(list, trimmed) {
        if (trimmed.isEmpty()) list
        else list.filter { it.name.contains(trimmed, ignoreCase = true) || it.desc.contains(trimmed, ignoreCase = true) }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        val cols = when {
            maxWidth >= 1024.dp -> 5
            maxWidth >= 768.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val gap = if (wide) 14.dp else 12.dp

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
            @Composable fun TitleGroup() {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (isVideo) LuFilm else LuLayoutGrid, null, Modifier.size(16.dp), tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, color = if (dark) Color(0xFFE5E7EB) else Color(0xFF111827), fontWeight = FontWeight.Bold, fontSize = if (wide) 14.sp else 13.sp)
                        Text(
                            "${list.size} " + if (en) "styles" else "نمط",
                            Modifier
                                .clip(CircleShape)
                                .background(if (dark) Color(0x9909090B) else Color(0xFFFAFAFA))
                                .border(1.dp, if (dark) Color(0xCC27272A) else Color(0xFFE4E4E7), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            @Composable fun SearchControls(rowMod: Modifier = Modifier) {
                Row(rowMod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val searchShape = RoundedCornerShape(12.dp)
                    Row(
                        Modifier
                            .then(if (wide) Modifier.width(224.dp) else Modifier.weight(1f))
                            .shadow(if (dark) 0.dp else 1.dp, searchShape, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
                            .clip(searchShape)
                            .background(if (dark) Color(0xFF212121) else Color.White)
                            .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB), searchShape)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.Search, null, Modifier.size(14.dp), tint = if (dark) Color(0xFF8E8E8E) else Color(0xFF9CA3AF))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (q.isEmpty()) Text(placeholder, color = if (dark) Color(0xFF8E8E8E) else Color(0xFF9CA3AF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicTextField(
                                value = q,
                                onValueChange = { q = it },
                                singleLine = true,
                                textStyle = TextStyle(color = if (dark) Color(0xFFE5E7EB) else Color(0xFF1F2937), fontSize = 12.sp, fontFamily = FontFamily.Default),
                                cursorBrush = SolidColor(if (dark) Color.White else Color(0xFF18181B)),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (q.isNotEmpty()) {
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .clickable { q = "" }
                                    .padding(2.dp)
                                    .semantics { contentDescription = if (en) "Clear search" else "مسح البحث" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(LuX, null, Modifier.size(12.dp), tint = Color(0xFF9CA3AF))
                            }
                        }
                    }

                    if (sel != null) {
                        val clrShape = RoundedCornerShape(12.dp)
                        Row(
                            Modifier
                                .clip(clrShape)
                                .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), clrShape)
                                .clickable { pick(null) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(LuX, null, Modifier.size(12.dp), tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46))
                            Text(if (en) "Clear selection" else "إلغاء المحدد", color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            if (wide) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TitleGroup()
                    SearchControls()
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TitleGroup()
                    SearchControls(Modifier.fillMaxWidth())
                }
            }

            Spacer(Modifier.height(12.dp))

            if (found.isEmpty()) {
                DashedEmptyStylesCard(
                    text = if (en) {
                        if (isVideo) "No matching video styles found" else "No matching styles found"
                    } else "ما في أنماط مطابقة لبحثك",
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    found.chunked(cols).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEach { t ->
                                val on = t.id == sel?.id
                                val interaction = remember { MutableInteractionSource() }
                                val imgScale = rememberImageHoverScale(interaction, active = on)
                                val cardShape = RoundedCornerShape(16.dp)
                                val borderColor = if (on) (if (dark) Color(0xFFFBBF24) else Color(0xFF18181B)) else (if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB))
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .hoverable(interaction)
                                        .then(if (on && isVideo && !dark) Modifier.border(2.dp, Color(0x3318181B), cardShape) else Modifier)
                                        .then(if (!on && !dark) Modifier.shadow(1.dp, cardShape, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000)) else Modifier)
                                        .clip(cardShape)
                                        .background(if (dark) Color(0xFF212121) else Color.White)
                                        .border(if (on) 1.5.dp else 1.dp, borderColor, cardShape)
                                        .clickable(interactionSource = interaction, indication = null) { pick(if (on) null else t) },
                                ) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clipToBounds().background(if (dark) Color(0xFF2F2F2F) else Color(0xFFF3F4F6))) {
                                        coil.compose.AsyncImage(
                                            t.thumb?.let { "file:///android_asset/$it" },
                                            t.name,
                                            Modifier.fillMaxSize().graphicsLayer { scaleX = imgScale; scaleY = imgScale },
                                            contentScale = ContentScale.Crop,
                                        )
                                        Box(
                                            Modifier.matchParentSize().background(
                                                Brush.verticalGradient(
                                                    0f to Color.Transparent,
                                                    0.50f to Color.Black.copy(alpha = 0.35f),
                                                    1f to Color.Black.copy(alpha = 0.90f),
                                                ),
                                            ),
                                        )
                                        if (on) NajeCheckMark(Modifier.align(Alignment.TopStart).padding(8.dp))
                                        if (t.requiresPhoto) {
                                            Text(
                                                if (en) "Photo" else "يتطلب صورة",
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.Black.copy(alpha = 0.60f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Text(
                                            t.name,
                                            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(8.dp),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 1.5f), 4f)),
                                        )
                                    }
                                    Text(
                                        t.desc,
                                        Modifier.padding(10.dp).heightIn(min = 30.dp),
                                        color = if (dark) Color(0xFFAFAFAF) else Color(0xFF374151),
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

fun typeIcon(t: String) = when (t) { "image" -> Icons.Outlined.Image; "video" -> Icons.Outlined.Movie; "voice" -> Icons.Outlined.GraphicEq; "ui" -> Icons.Outlined.Web; "document" -> Icons.Outlined.Description; else -> Icons.Outlined.Notes }

private fun fitThumb(b: android.graphics.Bitmap, max: Int = 360): android.graphics.Bitmap {
    val w = b.width; val h = b.height; val m = maxOf(w, h)
    if (m <= max || m == 0) return b
    val s = max.toFloat() / m
    val out = android.graphics.Bitmap.createScaledBitmap(b, (w * s).toInt().coerceAtLeast(1), (h * s).toInt().coerceAtLeast(1), true)
    if (out != b) b.recycle()
    return out
}

/** System thumbnail, without reading the file into the app. Null when the provider has none. */
private fun peekThumb(ctx: android.content.Context, u: android.net.Uri, mime: String): android.graphics.Bitmap? {
    val visual = (mime.startsWith("image/") && !mime.contains("svg")) || mime.startsWith("video")
    if (!visual) return null
    if (android.os.Build.VERSION.SDK_INT >= 29) {
        runCatching { ctx.contentResolver.loadThumbnail(u, android.util.Size(360, 360), null) }.getOrNull()?.let { return fitThumb(it) }
    }
    if (!mime.startsWith("video")) return null
    val r = android.media.MediaMetadataRetriever()
    return try {
        r.setDataSource(ctx, u)
        r.getFrameAtTime(0, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { fitThumb(it) }
    } catch (_: Exception) { null } finally { runCatching { r.release() } }
}

private fun decodePreview(bytes: ByteArray): android.graphics.Bitmap? = runCatching {
    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    var s = 1
    while (o.outWidth > 0 && maxOf(o.outWidth, o.outHeight) / (s * 2) >= 360) s *= 2
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = s })?.let { fitThumb(it) }
}.getOrNull()

data class ComposerFile(
    val name: String,
    val mime: String = "",
    val loading: Boolean = false,
    val preview: android.graphics.Bitmap? = null,
    val progress: Float = -1f,
    val sentBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val error: String? = null,
    val uploadedUrl: String? = null,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun UploadTile(
    f: ComposerFile,
    onRetry: (() -> Unit)? = null,
    onRemove: () -> Unit,
    onMoveLeft: (() -> Unit)? = null,
    onMoveRight: (() -> Unit)? = null,
) {
    var moveMenu by remember { mutableStateOf(false) }
    val media = (f.mime.startsWith("image") && !f.mime.contains("svg")) || f.mime.startsWith("video")
    val hasErr = !f.loading && f.error != null
    val pct = if (f.progress >= 0f) "${(f.progress * 100).toInt().coerceIn(0, 99)}%" else ""
    val bytesTxt = if (f.totalBytes > 0L) "${formatUploadBytes(f.sentBytes)} / ${formatUploadBytes(f.totalBytes)}" else ""
    Box(
        Modifier
            .height(76.dp)
            .then(if (media || f.preview != null) Modifier.width(if (f.loading) 88.dp else 76.dp) else Modifier.widthIn(min = 156.dp, max = 224.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Field)
            .then(if (hasErr) Modifier.border(1.5.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(16.dp)) else Modifier)
            .combinedClickable(
                onClick = { if (hasErr && onRetry != null) onRetry() },
                onLongClick = { if (onMoveLeft != null || onMoveRight != null) moveMenu = true },
            )
    ) {
        val shot = f.preview
        if (shot != null) {
            androidx.compose.foundation.Image(shot.asImageBitmap(), f.name, Modifier.fillMaxSize().inkWipe(f.name), contentScale = ContentScale.Crop)
            if (f.loading) Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .52f)))
            else if (hasErr) Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .62f)))
            if (f.mime.startsWith("video") && !f.loading && !hasErr) Box(Modifier.align(Alignment.Center).size(28.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .45f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.PlayArrow, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp)) }
        } else if (!f.loading && !hasErr) Row(Modifier.padding(start = 12.dp, end = 28.dp).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (f.mime.startsWith("video")) Icons.Outlined.Movie else if (f.mime.startsWith("image")) Icons.Outlined.Image else Icons.Outlined.InsertDriveFile, null, tint = Muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(f.name, color = Ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (Lang.en) "Uploaded" else "تم الرفع", color = Color(0xFF10B981), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        } else if (!media) Row(Modifier.padding(start = 12.dp, end = 30.dp).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            if (hasErr) Icon(Icons.Outlined.Refresh, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            else ReadRing(f.progress, 18.dp)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(f.name, color = Ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        hasErr -> if (Lang.en) "Failed · tap to retry" else "فشل الرفع · اضغط للإعادة"
                        bytesTxt.isNotBlank() -> "$pct · $bytesTxt"
                        pct.isNotBlank() -> pct
                        else -> if (Lang.en) "Uploading…" else "جارٍ الرفع…"
                    },
                    color = if (hasErr) MaterialTheme.colorScheme.error else Muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
        if (f.loading && (media || f.preview != null)) {
            Column(Modifier.matchParentSize().padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val fg = if (f.preview != null) Color.White else Ink
                ReadRing(f.progress, 20.dp, fg)
                if (pct.isNotBlank()) Text(pct, color = fg, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                if (bytesTxt.isNotBlank()) Text(bytesTxt, color = fg.copy(alpha = .85f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (hasErr && (media || f.preview != null)) {
            Column(Modifier.matchParentSize().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.Refresh, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(if (Lang.en) "Retry" else "إعادة", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (f.loading) {
            val frac = f.progress.coerceIn(0f, 1f)
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = .2f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(if (f.preview != null) Color.White else Ink))
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .55f)).clickable(onClick = onRemove), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, if (Lang.en) "Remove" else "إزالة", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(13.dp)) }
        DropdownMenu(moveMenu, { moveMenu = false }) {
            onMoveLeft?.let { action ->
                DropdownMenuItem({ Text(tr(R.string.cp_move_left), color = Ink) }, { action(); moveMenu = false })
            }
            onMoveRight?.let { action ->
                DropdownMenuItem({ Text(tr(R.string.cp_move_right), color = Ink) }, { action(); moveMenu = false })
            }
        }
    }
}

/** Activity keys from the server (`surface.activity.*`) are never shown raw. */
private fun speakActivity(ctx: android.content.Context, key: String): String {
    val fb = when (key) {
        "surface.activity.computerUse" -> if (Lang.en) "Using the computer" else "يشغّل الكمبيوتر"
        "surface.activity.searching" -> if (Lang.en) "Searching" else "يبحث"
        "surface.activity.uiDocs" -> if (Lang.en) "Checking current library docs" else "يراجع أحدث توثيق للمكتبات"
        "surface.activity.uiComponents" -> if (Lang.en) "Picking pro components" else "يختار مكوّنات احترافية"
        else -> if (key.startsWith("surface.")) (if (Lang.en) "Working" else "يشتغل") else key
    }
    return if (key.startsWith("surface.")) WebData.t(ctx, key, fb) else key
}

private val LuCropImg: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    lu("crop", "M6 2v14a2 2 0 0 0 2 2h14", "M18 22V8a2 2 0 0 0-2-2H2")
}
private val LuZapImg: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    lu("zap", "M4 14a1 1 0 0 1-.78-1.63l9.9-10.2a.5.5 0 0 1 .86.46l-1.92 6.02A1 1 0 0 0 13 10h7a1 1 0 0 1 .78 1.63l-9.9 10.2a.5.5 0 0 1-.86-.46l1.92-6.02A1 1 0 0 0 11 14z")
}

/** Pure composer gating (unit-tested in WebChatFixTest): paid media modes must not
 * send while a generation is running (double-spend), while text modes keep steering. */
internal fun composerCanSend(hasText: Boolean, hasReadyFiles: Boolean, waiting: Boolean, busy: Boolean, textBox: Boolean): Boolean =
    (hasText || hasReadyFiles) && !waiting && (!busy || textBox)

/** Pure stop-button gating: show Stop instead of Send while busy, except when the
 * text box can still steer the running turn. */
internal fun composerShowStop(busy: Boolean, hasOnStop: Boolean, textBox: Boolean, canSend: Boolean): Boolean =
    busy && hasOnStop && !(textBox && canSend)

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
fun WebComposer(input: String, onInput: (String) -> Unit, busy: Boolean, onStop: (() -> Unit)? = null, type: String, files: List<ComposerFile>, onAttach: () -> Unit, onMic: (() -> Unit)? = null, onMicLong: (() -> Unit)? = null, dictating: Boolean = false, dictationConnecting: Boolean = false, dictationLevel: Float = 0f, interimText: String = "", onCancelDictation: () -> Unit = {}, style: String? = null, onStyle: () -> Unit = {}, onRemove: (Int) -> Unit, onRetryFile: (Int) -> Unit = {}, onMoveFile: ((Int, Int) -> Unit)? = null, onSettings: () -> Unit, grounding: Boolean, controls: List<Pair<String, Boolean>> = emptyList(), onModel: () -> Unit = {}, chips: List<Pair<String, String>> = emptyList(), onChip: (String) -> Unit = {}, cost: String? = null, activeChip: String? = null, overlay: (@Composable () -> Unit)? = null, actions: List<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>> = emptyList(), onGrounding: () -> Unit, onSend: () -> Unit, hasPaste: Boolean = false, uiMode: String? = null, onUiMode: ((String) -> Unit)? = null, inbox: (@Composable () -> Unit)? = null, attachOpen: Boolean = false, onAttachDismiss: () -> Unit = {}, attachPanel: (@Composable () -> Unit)? = null, onLiveCall: (() -> Unit)? = null, voiceMode: String = "single", onOpenDualDialogue: (() -> Unit)? = null, imageSpeedMode: String = "fast", onToggleImageSpeed: (() -> Unit)? = null, liveActivity: String? = null, onCursorChange: ((Int) -> Unit)? = null, onDualEnter: ((cursor: Int) -> Boolean)? = null, onDualShiftEnter: ((cursor: Int) -> Boolean)? = null, cursorRequest: Int? = null, onCursorRequestConsumed: () -> Unit = {}, textTier: String? = null, textThinking: String = "low", onTextTier: ((String, String?) -> Unit)? = null) =
    Column(Modifier.fillMaxWidth()) {
    Spacer(Modifier.fillMaxWidth().height(4.dp))
    Box(Modifier.fillMaxWidth().najeComposerSurround().padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 8.dp)) {
    var heldOverlay by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    androidx.compose.runtime.SideEffect { if (overlay != null) heldOverlay = overlay }
    androidx.compose.animation.AnimatedVisibility(
        visible = overlay != null,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160, easing = MotionEaseOut)) + androidx.compose.animation.scaleIn(initialScale = .96f, animationSpec = androidx.compose.animation.core.spring(dampingRatio = .78f, stiffness = 320f)),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140, easing = MotionEaseOut)),
    ) { heldOverlay?.invoke() }
    Column {
    if (actions.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEach { (label, icon, go) ->
            Row(Modifier.pressScale(.97f).clip(RoundedCornerShape(20.dp)).background(Field).border(1.dp, Line, RoundedCornerShape(20.dp)).clickable(onClick = go).heightIn(min = 36.dp).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(14.dp), tint = Muted); Spacer(Modifier.width(6.dp)); Text(label, color = Ink, fontSize = 12.sp, maxLines = 1) } } }
    // Website chat card: text on top, tools underneath, send at the end.
        LaunchedEffect(input.isNotBlank()) { if (input.isNotBlank()) Backend.warm() }   // warm the server while the user types
        // Opaque composer; the dock behind it is the screen color, not a second white.
        val inputScroll = rememberScrollState()
        LaunchedEffect(input.length, input.count { it == '\n' }) {
            if (input.contains('\n')) {
                kotlinx.coroutines.yield()
                inputScroll.scrollTo(inputScroll.maxValue)
            }
        }
        var boxFocused by remember { mutableStateOf(false) }
        Column(Modifier.najeComposerBox(radius = 16.dp, focused = boxFocused).onFocusChanged { boxFocused = it.hasFocus }.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp).animateContentSize()) {
            inbox?.let { panel ->
                Column(Modifier.fillMaxWidth()) { panel() }
            }
            if (files.isNotEmpty()) Row(Modifier.padding(horizontal = 2.dp, vertical = 4.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                files.forEachIndexed { i, f ->
                    UploadTile(
                        f,
                        onRetry = { onRetryFile(i) },
                        onRemove = { onRemove(i) },
                        onMoveLeft = if (onMoveFile != null && i > 0) ({ onMoveFile(i, -1) }) else null,
                        onMoveRight = if (onMoveFile != null && i < files.lastIndex) ({ onMoveFile(i, 1) }) else null,
                    )
                } }
            val focusReq = remember { androidx.compose.ui.focus.FocusRequester() }
            var wellFocused by remember { mutableStateOf(false) }   // placeholder phrases stop rotating while typing
            LaunchedEffect(ComposerFocus.tick) { if (ComposerFocus.tick > 0) runCatching { focusReq.requestFocus() } }
            val caretAccent = LocalCursorAccent.current ?: Ink
            val phrases = boxPhrases(type)
            var phraseI by remember(type) { mutableIntStateOf(0) }
            LaunchedEffect(type, wellFocused) { if (phrases.size > 1 && !wellFocused) while (true) { kotlinx.coroutines.delay(3200); phraseI = (phraseI + 1) % phrases.size } }
            val ph = when {
                busy && !liveActivity.isNullOrBlank() && sanitizeReasoningText(liveActivity).isNotBlank() -> sanitizeReasoningText(liveActivity)
                busy && (type == "text" || type == "general") -> if (Lang.en) "Add to it or steer NAJE while it works…" else "أضف أو وجّه ناجي وهو يشتغل…"
                TempChat.on -> if (Lang.en) "Temporary message…" else "رسالة مؤقتة…"
                phrases.isNotEmpty() -> phrases[phraseI % phrases.size]
                type == "image" -> tr(R.string.s_bc7cb5f4)
                type == "video" -> tr(R.string.s_741405ec)
                type == "voice" -> tr(R.string.s_5147eef0)
                type == "ui" -> tr(R.string.s_a37302d1)
                else -> if (Lang.en) "Ask about anything" else "اسأل عن أي شيء"
            }
            val textBox = type == "text" || type == "general"
            val hasInterim = interimText.isNotBlank()
            val displayInput = if (hasInterim) joinDictationText(input, interimText) else input
            val interimStart = if (hasInterim) (displayInput.length - interimText.trim().length).coerceAtLeast(0) else -1
            val interimColor = W.muted
            val interimVisual = remember(interimStart, hasInterim, interimColor) {
                if (hasInterim && interimStart >= 0) DictationInterimVisualTransformation(interimStart, interimColor)
                else androidx.compose.ui.text.input.VisualTransformation.None
            }
            val hasText = displayInput.isNotBlank() || hasPaste
            val waiting = files.any { it.loading || it.error != null }
            val hasReadyFiles = files.isNotEmpty() && !waiting
            val canSend = composerCanSend(hasText, hasReadyFiles, waiting, busy, textBox)
            val showTalk = displayInput.isBlank() && !dictating && !busy && textBox && files.isEmpty()
            val showStop = composerShowStop(busy, onStop != null, textBox, canSend)
            @Composable fun SendOrStop() {
                val key = when { showStop -> "stop"; showTalk -> "talk"; canSend -> "go"; else -> "idle" }
                val view = androidx.compose.ui.platform.LocalView.current
                val sendKbd = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                PopSwap(key) {
                when {
                    // Stop a running generation (was missing: onStop was passed but never shown).
                    showStop -> Box(
                        Modifier.size(32.dp).pressScale(.92f).clip(CircleShape).background(W.ink)
                            .clickable { Haptic.confirm(view); onStop?.invoke() }
                            .semantics { contentDescription = if (Lang.en) "Stop" else "إيقاف" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(LuSquare, null, Modifier.size(10.dp), tint = W.inverse) }
                    // Restored core-chat dialogue («حوار») button — visible whenever text input is empty & idle (matches TextChatPanel.tsx).
                    // Web: talk button w-8 h-8 rounded-full bg-zinc-950 dark:bg-white shadow-sm, NajeCallWaveIcon w-4.5 (18px), no text.
                    showTalk -> Box(
                        Modifier
                            .size(32.dp)
                            .pressScale(.92f)
                            .then(if (IsDark) Modifier else Modifier.shadow(1.dp, CircleShape, clip = false))
                            .clip(CircleShape)
                            .background(if (IsDark) Color.White else Color(0xFF09090B))
                            .clickable { onLiveCall?.invoke() ?: run { LiveCall.open = true } }
                            .semantics { contentDescription = if (Lang.en) "Dialogue with NAJE" else "حوار مباشر مع ناجي" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(NajeCallWave, null, Modifier.size(18.dp), tint = if (IsDark) Color.Black else Color.White)
                    }
                    // Web send: ready bg-zinc-900 / white + shadow-md, icon white / zinc-900; disabled bg-gray-100 / gray-800/80,
                    // border gray-200/80 / gray-700/60, icon gray-400 / gray-600.
                    else -> Box(Modifier.size(32.dp).pressScale(.92f)
                        .then(if (canSend && !IsDark) Modifier.shadow(3.dp, CircleShape, clip = false) else Modifier)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (canSend) (if (IsDark) Color.White else Color(0xFF18181B)) else (if (IsDark) Color(0xFF212121) else Color(0xFFF3F4F6)))
                        .border(1.dp, if (canSend) Color.Transparent else (if (IsDark) Color(0xFF3A3A3A) else Color(0xCCE5E7EB)), CircleShape)
                        .clickable(enabled = canSend) {
                        Haptic.confirm(view); onSend()
                        // ANDROID-UI-1206 (#11): hide the keyboard and drop focus on send (all chats).
                        sendKbd?.hide(); view.clearFocus()
                    }.semantics { contentDescription = if (Lang.en) "Send" else "إرسال" }, contentAlignment = Alignment.Center) {
                        Icon(LuArrowUpBold, null, Modifier.size(16.dp), tint = if (canSend) (if (IsDark) Color.Black else Color.White) else (if (IsDark) Color(0xFF8E8E8E) else Color(0xFF9CA3AF))) }
                }
                }
            }
            @Composable fun AttachPlus() {
                if (type == "voice") return
                Box {
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                attachOpen && IsDark -> Color(0xFFFBBF24)
                                attachOpen -> W.ink
                                IsDark -> Color(0xFF2F2F2F)
                                else -> Color.White
                            },
                        )
                        .border(
                            1.dp,
                            when {
                                attachOpen && IsDark -> Color(0xFFFBBF24)
                                attachOpen -> W.ink
                                IsDark -> Color(0xFF3A3A3A)
                                else -> Color(0xFFE4E4E7)
                            },
                            RoundedCornerShape(8.dp),
                        )
                        .clickable(onClick = { if (!attachOpen) onAttach() }, indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }).semantics { contentDescription = tr(R.string.s_02e23e7e) }, contentAlignment = Alignment.Center) {
                        Icon(LuPlus, null, tint = if (attachOpen) W.inverse else (if (IsDark) Color.White else Color(0xFF3F3F46)), modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = if (attachOpen) 45f else 0f })
                    }
                    if (attachOpen && attachPanel != null) androidx.compose.ui.window.Popup(popupPositionProvider = AboveAnchor(with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.roundToPx() }), onDismissRequest = onAttachDismiss, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
                        Surface(Modifier.width(248.dp), shape = RoundedCornerShape(16.dp), color = if (IsDark) androidx.compose.ui.graphics.Color(0xFF212121) else androidx.compose.ui.graphics.Color(0xFFEAEBF0), border = BorderStroke(1.dp, if (IsDark) androidx.compose.ui.graphics.Color(0xFF3A3A3A) else androidx.compose.ui.graphics.Color(0xFFD4D5DC)), shadowElevation = if (IsDark) 0.dp else 12.dp) { attachPanel() }
                    }
                }
            }
            @Composable fun MicBtn() {
                if (onMic != null && (dictating || type == "text" || type == "general")) {
                    val pulseScale by animateFloatAsState(
                        targetValue = if (dictating) (1f + dictationLevel * 0.16f) else 1f,
                        animationSpec = tween(90),
                        label = "micPulse",
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .graphicsLayer { scaleX = pulseScale; scaleY = pulseScale }
                                .pressScale(.92f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (dictating) Color(0xFFEF4444) else if (IsDark) Color(0xFF2F2F2F) else Color.Transparent)
                                .border(1.dp, if (dictating) Color(0xFFEF4444) else (if (IsDark) Color(0xFF3A3A3A) else Color(0xCCE4E4E7)), RoundedCornerShape(12.dp))
                                .pointerInput(onMic, onMicLong, dictating) {
                                    detectTapGestures(
                                        onLongPress = { if (!dictating) onMicLong?.invoke() },
                                        onTap = { onMic() },
                                    )
                                }
                                .semantics {
                                    contentDescription = if (dictating) {
                                        if (Lang.en) "Stop dictation" else "إيقاف الإملاء"
                                    } else {
                                        tr(R.string.s_898844b8)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                dictating && dictationConnecting -> CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                                dictating -> Icon(LuSquare, null, tint = Color.White, modifier = Modifier.size(11.dp))
                                else -> Icon(LuMic, null, tint = if (IsDark) Color.White else Color(0xFF3F3F46), modifier = Modifier.size(16.dp))
                            }
                        }
                        if (dictating) {
                            Text(
                                text = if (dictationConnecting) {
                                    if (Lang.en) "Connecting…" else "يتصل…"
                                } else {
                                    if (Lang.en) "Listening…" else "يستمع…"
                                },
                                color = Color(0xFFEF4444),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            @Composable fun TextModelChip() {
                if (textBox && textTier != null && onTextTier != null) {
                    // Owner 12/07: website NajeModelTierSelector popup («اختر نموذج المعالجة» + ‹ «قوة التفكير»), not a bottom sheet.
                    var tierOpen by remember { mutableStateOf(false) }
                    Box {
                        WebTierChip(textTier, textThinking, tierOpen, Modifier.pressScale()) { if (!busy) tierOpen = !tierOpen }
                        if (tierOpen) WebTierPopup(
                            tierId = textTier, thinking = textThinking,
                            onPickTier = { onTextTier(it, null); tierOpen = false },
                            onPickTierWithThinking = { t, l -> onTextTier(t, l); tierOpen = false },
                            onDismiss = { tierOpen = false },
                        )
                    }
                    return
                }
                controls.firstOrNull { it.second }?.let { (label, _) ->
                    // web model chip: h21, 10sp/700, #F4F4F5 on #D4D4D8, r12 — shows tier + active power level (e.g. Naje Core · Medium).
                    Text(label.removeSuffix(" ⚡").trim().let { bidiIsolate(it) }.take(28), Modifier.pressScale().clip(RoundedCornerShape(12.dp)).background(if (activeChip == "model") W.ink else W.zinc100).border(1.dp, W.zinc300, RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = onModel, onLongClick = onModel).padding(horizontal = 10.dp, vertical = 2.dp),
                        color = if (activeChip == "model") W.inverse else W.zinc700, fontSize = 10.sp, lineHeight = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
                }
            }
            val fieldColors = TextFieldDefaults.colors(
                focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                cursorColor = caretAccent, focusedTextColor = Ink, unfocusedTextColor = Ink)
            // Arabic WhatsApp-style chrome: force Rtl so visual is ↑/تكلم … field … +
            // (send on the left, + on the right). Same single row for text AND image/video.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            @Composable fun MediaChips() {
                if (type == "voice") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onOpenDualDialogue != null) {
                            val isDual = voiceMode == "dual"
                            Row(
                                Modifier
                                    .height(32.dp)
                                    .pressScale(.94f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isDual) Ink else androidx.compose.ui.graphics.Color.Transparent)
                                    .border(1.dp, if (isDual) Ink else Line, RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenDualDialogue)
                                    .padding(horizontal = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Outlined.Groups, null, Modifier.size(15.dp), tint = if (isDual) Paper else Ink)
                                Text(if (Lang.en) "Dialogue" else "حوار", color = if (isDual) Paper else Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(if (activeChip == "voice") Ink else androidx.compose.ui.graphics.Color.Transparent).border(1.dp, if (activeChip == "voice") Ink else Line, RoundedCornerShape(10.dp)).clickable { onChip("voice") }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Tune, null, Modifier.size(16.dp), tint = if (activeChip == "voice") Paper else Ink)
                        }
                    }
                    return
                }
                if (type == "ui" && uiMode != null && onUiMode != null) {
                    Row(Modifier.clip(RoundedCornerShape(18.dp)).background(Field).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("plan" to tr(R.string.s_660cb876), "build" to tr(R.string.s_871d4b43)).forEach { (id, label) ->
                            val on = uiMode == id
                            Text(label, Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) Ink else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { onUiMode(id) }.padding(horizontal = 10.dp, vertical = 6.dp),
                                color = if (on) Paper else Muted, fontSize = 12.sp, fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal, maxLines = 1)
                        }
                    }
                }
                val toolbarChips = chips
                if (type == "image" && toolbarChips.isNotEmpty()) {
                    // G2-066: Exact AI Studio TextChatPanel.tsx image buttons (h-7 px-2.5 rounded-lg font-mono 2K HD/1K, Sparkles model, High/Fast toggle, Crop aspect; no provider names).
                    // In Ltr row anchored next to + on the right, order left→right is: [Fast/High] [2K HD/1K] [Sparkles Model] [Crop Aspect] (+).
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (onToggleImageSpeed != null) {
                            val isHigh = imageSpeedMode == "high"
                            ImageCleanBtn(
                                label = if (isHigh) "High" else "Fast",
                                active = isHigh,
                                mono = true,
                                leading = if (isHigh) LuSlidersHoriz else LuZapImg,
                                iconSize = 12.dp,
                                iconGap = 4.dp,
                                enabled = !busy,
                                desc = if (isHigh) (if (Lang.en) "High quality — tap for Fast" else "جودة عالية — اضغط للتبديل لسريع") else (if (Lang.en) "Fast — tap for High quality" else "سريع — اضغط للتبديل لجودة عالية"),
                                onClick = onToggleImageSpeed,
                            )
                        }
                        toolbarChips.forEach { (kind, raw) ->
                            val label = raw.removeSuffix(" ⚡").trim().let { bidiIsolate(it) }
                            when (kind) {
                                "quality" -> ImageCleanBtn(
                                    label = label,
                                    active = activeChip == "quality",
                                    mono = true,
                                    enabled = !busy,
                                    desc = if (Lang.en) "Image resolution & quality" else "دقة وجودة الصورة",
                                    onClick = { onChip("quality") },
                                )
                                "model" -> ImageCleanBtn(
                                    label = label,
                                    active = activeChip == "model",
                                    mono = false,
                                    leading = LuSparkles,
                                    iconSize = 14.dp,
                                    iconGap = 6.dp,
                                    enabled = !busy,
                                    desc = if (Lang.en) "Image generation model" else "نموذج توليد الصور",
                                    onClick = { onChip("model") },
                                    onLongClick = onModel,
                                )
                                "aspect" -> ImageCleanBtn(
                                    label = label,
                                    active = activeChip == "aspect",
                                    mono = true,
                                    leading = LuCropImg,
                                    iconSize = 14.dp,
                                    iconGap = 6.dp,
                                    enabled = !busy,
                                    desc = if (Lang.en) "Image aspect ratio" else "أبعاد ونسب الصورة",
                                    onClick = { onChip("aspect") },
                                )
                                else -> ComposerChip(label, active = activeChip == kind, onClick = { onChip(kind) })
                            }
                        }
                    }
                } else if (toolbarChips.isEmpty()) {
                    if (style != null) ComposerChip(style.take(16), active = false, onClick = onStyle)
                } else {
                    toolbarChips.forEach { (kind, raw) ->
                        val label = raw.removeSuffix(" ⚡").trim().let { bidiIsolate(it) }
                        val leading: androidx.compose.ui.graphics.vector.ImageVector? = when (kind) {
                            "model" -> if (type == "video") Icons.Outlined.Movie else Icons.Outlined.AutoAwesome
                            "aspect" -> if (type == "video" && raw.contains("9:16")) Icons.Outlined.CropPortrait else if (type == "video") Icons.Outlined.Crop169 else Icons.Outlined.Crop
                            "voice" -> Icons.Outlined.Mic
                            else -> null
                        }
                        ComposerChip(label, active = activeChip == kind, leading = leading, trailing = kind == "model" || kind == "voice",
                            onClick = { onChip(kind) }, onLongClick = if (kind == "model") onModel else null)
                    }
                }
            }
            run {
                Column(Modifier.fillMaxWidth()) {
                    if (type == "voice") chips.firstOrNull()?.let { (_, raw) ->
                        Row(Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                            ComposerChip(raw, active = activeChip == "voice", leading = Icons.Outlined.Mic, trailing = true, onClick = { onChip("voice") })
                        }
                    }
                    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp, max = 148.dp).verticalScroll(inputScroll)) {
                        // Cursor tracking for dual-dialogue Enter handling: String contract stays, cursor rides inside.
                        var fieldValue by remember { mutableStateOf(TextFieldValue(displayInput)) }
                        if (fieldValue.text != displayInput) {
                            fieldValue = fieldValue.copy(text = displayInput, selection = TextRange(displayInput.length))
                        }
                        LaunchedEffect(cursorRequest) {
                            cursorRequest?.let { req ->
                                fieldValue = fieldValue.copy(selection = TextRange(req.coerceIn(0, fieldValue.text.length)))
                                onCursorRequestConsumed()
                            }
                        }
                        TextField(
                            value = fieldValue,
                            onValueChange = { next ->
                                fieldValue = next
                                if (dictating || hasInterim) onCancelDictation()
                                onInput(next.text)
                                onCursorChange?.invoke(next.selection.start.coerceIn(0, next.text.length))
                            },
                            modifier = Modifier.fillMaxWidth().focusRequester(focusReq).onFocusChanged { wellFocused = it.hasFocus }
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    if (ev.key != Key.Enter && ev.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                                    val handler = (if (ev.isShiftPressed) onDualShiftEnter else onDualEnter)
                                        ?: return@onPreviewKeyEvent false
                                    val cur = fieldValue.selection.start.coerceIn(0, fieldValue.text.length)
                                    handler(cur)
                                },
                            placeholder = { Text(ph, color = if (IsDark) Color(0xFF8E8E8E) else W.muted, fontSize = 12.sp, lineHeight = 19.5.sp) },
                            maxLines = Int.MAX_VALUE,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp, lineHeight = 19.5.sp, textDirection = androidx.compose.ui.text.style.TextDirection.Content),
                            visualTransformation = interimVisual,
                            colors = fieldColors,
                        )
                    }
                    cost?.let { c ->
                        // GC-067: silent composer cost label matching AI Studio TextChatPanel.tsx (no ChargeFlash ink animation).
                        Text(
                            c,
                            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = if (IsDark) Color(0xFFAFAFAF) else Color(0xFF71717A),
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum", textDirection = androidx.compose.ui.text.style.TextDirection.Content),
                            maxLines = 1,
                        )
                    }
                    // FINAL owner layout (absolute, never flips): visual LEFT = send, mic, model/chips toward center; visual RIGHT = +.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    // web layout: visual LEFT = send/live · mic; visual RIGHT = model chip · + (chip sits next to +).
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SendOrStop()
                        MicBtn()
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { if (textBox) TextModelChip() else MediaChips() } }
                        } }
                        AttachPlus()
                    }
                    }
                }
            }
            if (input.length > 6400) Text("${input.length}/8000", Modifier.padding(start = 8.dp), color = Muted, fontSize = 11.sp)
        }
    }
    }
    }
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun ImageCleanBtn(
    label: String,
    active: Boolean,
    mono: Boolean,
    leading: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconSize: androidx.compose.ui.unit.Dp = 14.dp,
    iconGap: androidx.compose.ui.unit.Dp = 6.dp,
    enabled: Boolean = true,
    desc: String = label,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val dark = IsDark
    val shape = RoundedCornerShape(8.dp)
    val bg = if (active) {
        if (dark) Color.White else Color(0xFF18181B)
    } else {
        if (dark) Color(0xFF09090B) else Color.White
    }
    val borderCol = if (active) {
        if (dark) Color.White else Color(0xFF18181B)
    } else {
        if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    }
    val fg = if (active) {
        if (dark) Color(0xFF18181B) else Color.White
    } else {
        if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
    }
    val iconTint = if (active) fg else (if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A))
    Row(
        Modifier
            .height(28.dp)
            .pressScale(.95f)
            .then(if (active && !dark) Modifier.shadow(1.dp, shape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000)) else Modifier)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderCol, shape)
            .then(
                if (onLongClick != null) Modifier.combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)
                else Modifier.clickable(enabled = enabled, onClick = onClick)
            )
            .padding(horizontal = 10.dp)
            .semantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(iconGap),
    ) {
        if (leading != null) {
            Icon(leading, null, Modifier.size(iconSize), tint = iconTint)
        }
        Text(
            label,
            color = fg,
            fontSize = 11.sp,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun ComposerChip(label: String, active: Boolean, leading: androidx.compose.ui.graphics.vector.ImageVector? = null, trailing: Boolean = false, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    Row(Modifier.pressScale().clip(RoundedCornerShape(12.dp)).background(if (active) Ink else if (IsDark) androidx.compose.ui.graphics.Color(0xFF09090B) else androidx.compose.ui.graphics.Color.White).border(1.dp, if (active) Ink else Line, RoundedCornerShape(12.dp)).then(
        if (onLongClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
        else Modifier.clickable(onClick = onClick)
    ).heightIn(min = 28.dp).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) { Icon(leading, null, Modifier.size(14.dp), tint = if (active) Paper else Muted); Spacer(Modifier.width(4.dp)) }
        Text(label, color = if (active) Paper else Ink, fontSize = 11.sp, maxLines = 1, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        if (trailing) Icon(Icons.Outlined.ExpandMore, null, Modifier.padding(start = 1.dp).size(12.dp), tint = if (active) Paper.copy(alpha = .8f) else Muted)
    }
}


/** All purchase entry points open the dedicated plans screen (t437u). */
@Composable fun PaywallSheet(dismiss: () -> Unit) = PlansScreen(dismiss, PayGate.focusPlan)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
/** §B5: model sheet — NAJE name, purpose, tiny plan badge, trailing point cost + per-model power selector (Low/Medium/High/Max, matching NajeModelTierSelector.tsx). No provider names. */
fun ModelSheet(type: String, st: GenSettings, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Tile, dragHandle = { NajeGrabber() }) {
    /** need mirrors the badge (Core+ → 2, Pro+ → 3, Ultra → 4); same locked() policy as MediaDock. The server still enforces. */
    data class ModelRow(val id: String, val name: String, val purpose: String, val badge: String?, val cost: String, val need: Int = 0, val set: () -> Boolean)
    fun loc(ar: String, en: String) = if (Lang.en) en else ar
    val isTextLike = UserFlags.type(type) !in listOf("image", "video", "voice")
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        Text(tr(R.string.s_0663b269), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(bottom = 12.dp, start = 4.dp))
        val rows: List<ModelRow> = when (UserFlags.type(type)) {
            "image" -> listOf(
                ModelRow("lite", "Naje Imagine Lite", loc("مسودات سريعة", "Quick drafts"), null, GenPricing.fmt(GenPricing.imageBase("lite"))) { st.imageModel = "lite"; st.imageQuality = "standard"; true },
                ModelRow("spectra", "Naje Imagine", loc("توازن الدقة واللون", "Balance of fidelity and colour"), null, GenPricing.fmt(GenPricing.imageBase("spectra"))) { st.imageModel = "spectra"; true },
                ModelRow("nova", "Naje Imagine Pro", loc("واقعية سينمائية", "Cinematic realism"), loc("Pro وفوق", "Pro+"), GenPricing.fmt(GenPricing.imageBase("nova")), 3) { st.imageModel = "nova"; true },
                ModelRow("ultra", "Naje Imagine Ultra", loc("الأقوى: حتى 4K، خلفية شفافة، نصوص دقيقة", "Strongest: up to 4K, transparent PNG, exact text"), loc("Pro وفوق", "Pro+"), GenPricing.fmt(GenPricing.imageBase("ultra")), 3) { st.imageModel = "ultra"; true })
            "video" -> listOf(
                ModelRow("veo", "Naje Video Lite", loc("مشاهد سريعة 720p", "Quick 720p scenes"), null, GenPricing.fmtPer(GenPricing.videoPerSecond("veo", "720p"))) { trySetVideoModel(st, "veo") },
                ModelRow("core", "Naje Video Core", loc("حتى 4K", "Up to 4K"), loc("Core وفوق", "Core+"), GenPricing.fmtPer(GenPricing.videoPerSecond("core", "720p")), 2) { trySetVideoModel(st, "core") },
                ModelRow("veo-pro", "Naje Video Pro", loc("لقطات أطول", "Longer takes"), loc("Pro وفوق", "Pro+"), GenPricing.fmtPer(GenPricing.videoPerSecond("veo-pro", "720p")), 3) { trySetVideoModel(st, "veo-pro") },
                ModelRow("veo-ultra", "Naje Video Ultra", loc("أعلى قدرة", "Highest power"), "Ultra", GenPricing.fmtPer(GenPricing.videoPerSecond("veo-ultra", "720p")), 4) { trySetVideoModel(st, "veo-ultra") })
            "voice" -> VOICE_TIERS.map { o ->
                ModelRow(o.id, o.label, if (o.id == "pro") loc("أداء صوتي أغنى", "Richer delivery") else loc("صوت طبيعي وسريع", "Natural and fast"), if (o.id == "pro") loc("Pro وفوق", "Pro+") else null, "—", if (o.id == "pro") 3 else 0) { st.voiceTier = o.id; true }
            }
            else -> {
                TEXT_TIERS.map { o ->
                    ModelRow(o.id, o.label, o.hint, when (o.id) { "max", "pro" -> loc("Pro وفوق", "Pro+"); "ultra" -> "Ultra"; else -> null }, "—", when (o.id) { "ultra" -> 4; "max", "pro" -> 3; else -> 0 }) {
                        st.setTierAndPower(type, o.id); true
                    }
                }
            }
        }
        val sel = when (type) {
            "image" -> st.imageModel
            "video" -> st.videoModel
            "voice" -> st.voiceTier
            "ui", "document" -> st.uiTier
            else -> st.textTier
        }
        rows.forEach { r ->
            val on = r.id == sel
            val gated = locked(r.need)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Tile)
                    .border(if (on) 1.5.dp else 1.dp, if (on) Ink else Line, RoundedCornerShape(14.dp))
                    .clickable { if (gated) PayGate.show = true else if (r.set()) dismiss() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                        if (r.purpose.isNotBlank()) Text(r.purpose, color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    r.badge?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp)) }
                    if (r.cost.isNotBlank() && r.cost != "—") Text(r.cost, color = Muted, fontSize = 13.sp)
                    if (on) Icon(Icons.Outlined.Check, null, tint = Ink, modifier = Modifier.padding(start = 8.dp).size(18.dp))
                }
                // Model power selector (Low / Medium / High / Max) for EVERY text model, matching NajeModelTierSelector.tsx
                if (isTextLike) {
                    val opts = thinkingOptionsForTier(r.id)
                    val curLevel = if (on) st.activeThinkingLevelFor(r.id) else null
                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        opts.forEach { opt ->
                            val picked = on && curLevel == opt.id
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (picked) Ink else Field)
                                    .border(1.dp, if (picked) Ink else Line, RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (gated) PayGate.show = true
                                        else {
                                            st.setTierAndPower(type, r.id, opt.id)
                                            dismiss()
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    opt.short,
                                    color = if (picked) Paper else Ink,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Text(
                                    if (Lang.en) opt.en else opt.ar,
                                    color = if (picked) Paper.copy(alpha = .82f) else Muted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun Modifier.clip16() = this.clip(RoundedCornerShape(16.dp))

@Composable fun OptRow(title: String, opts: List<Opt>, sel: String, set: (String) -> Unit) = Column(Modifier.padding(top = 16.dp)) {
    Text(title, color = Muted, fontSize = 13.sp)
    Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.forEach { o -> FilterChip(o.id == sel, { set(o.id) }, { Text(o.label) }, Modifier.heightIn(min = 40.dp)) } } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(type: String, st: GenSettings, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar, dragHandle = { NajeGrabber() }) {
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Text(tr(R.string.s_33b7f2e9, chatTypeOf(type)?.label ?: if (Lang.en) "Settings" else "الإعدادات"), style = MaterialTheme.typography.titleMedium, color = Ink)
        when (type) {
            "image" -> { OptRow(tr(R.string.s_38e6f2bf), IMAGE_PRESETS, st.imagePreset) { st.imagePreset = it }
                Column(Modifier.padding(top = 16.dp)) {
                    Text(if (Lang.en) "Processing Mode (Fast / High)" else "وضع المعالجة (السرعة / الجودة)", color = if (IsDark) androidx.compose.ui.graphics.Color(0xFF9CA3AF) else androidx.compose.ui.graphics.Color(0xFF1F2937), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF18181B) else androidx.compose.ui.graphics.Color(0xFFF4F4F5)).border(1.dp, if (IsDark) androidx.compose.ui.graphics.Color(0xFF27272A) else androidx.compose.ui.graphics.Color(0xFFE4E4E7), RoundedCornerShape(12.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("fast" to (if (Lang.en) "Fast" else "سريع · Fast"), "high" to (if (Lang.en) "High" else "جودة عالية · High")).forEach { (mode, label) ->
                            val active = if (mode == "high") st.imageSpeedMode == "high" else st.imageSpeedMode != "high"
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (active) (if (IsDark) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color(0xFF18181B)) else androidx.compose.ui.graphics.Color.Transparent).clickable { st.imageSpeedMode = mode }.padding(vertical = 6.dp, horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                Text(label, color = if (active) (if (IsDark) androidx.compose.ui.graphics.Color(0xFF18181B) else androidx.compose.ui.graphics.Color.White) else (if (IsDark) androidx.compose.ui.graphics.Color(0xFFA1A1AA) else androidx.compose.ui.graphics.Color(0xFF52525B)), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
                if (st.imagePreset.isEmpty()) OptRow(tr(R.string.s_b8a494a8), ASPECTS, st.aspect) { st.aspect = it }
                OptRow(tr(R.string.s_931ded96), if (GenPricing.isLiteImageModel(st.imageModel)) IMAGE_QUALITY.take(1) else IMAGE_QUALITY, st.imageQuality) { q -> val need = needImage(q); if (locked(need)) PayGate.show = true else st.imageQuality = q } }
            "video" -> {
                val resOpts = videoResFor(st.videoModel).map { Opt(it.first, it.second) }
                val durOpts = videoDursFor(st.videoModel).map { Opt(it, durLabel(it)) }
                OptRow(tr(R.string.s_ccac5b98), resOpts, st.videoRes) { id ->
                    if (locked(needVideo(0, id))) PayGate.show = true else st.videoRes = id
                }
                OptRow(tr(R.string.s_71aec9a4), durOpts, st.videoDur) { d ->
                    if (locked(needVideo(d.toIntOrNull() ?: 0, st.videoRes))) PayGate.show = true else st.videoDur = d
                }
                OptRow(tr(R.string.s_b8a494a8), ASPECTS.take(3).drop(1), st.videoAspect) { st.videoAspect = it } }
            "voice" -> { OptRow(tr(R.string.s_d303b201), listOf(Opt("single", tr(R.string.s_3706518d)), Opt("dual", tr(R.string.s_709c4080))), st.voiceMode) { st.voiceMode = it }
                OptRow(tr(R.string.s_74b99649), DELIVERY, st.delivery) { st.delivery = it }
                val vs = VOICES.map { Opt(it.id, it.ar + if (it.gender == "female") tr(R.string.s_cb8f4bba) else tr(R.string.s_2463f374), it.tone) }
                if (st.voiceMode == "single") OptRow(tr(R.string.s_1caf4c10), vs, st.voice) { st.voice = it }
                else { OutlinedTextField(st.spk1Name, { st.spk1Name = it }, Modifier.fillMaxWidth().padding(top = 16.dp), label = { Text(tr(R.string.s_567d11e5)) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    OptRow(tr(R.string.s_212cfb3a), vs, st.spk1) { st.spk1 = it }
                    OutlinedTextField(st.spk2Name, { st.spk2Name = it }, Modifier.fillMaxWidth().padding(top = 16.dp), label = { Text(tr(R.string.s_65c86e50)) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    OptRow(tr(R.string.s_212cfb3a), vs, st.spk2) { st.spk2 = it } }
                VOICES.firstOrNull { it.id == st.voice }?.let { Text(it.tone, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                Row(Modifier.padding(top = 8.dp)) { (if (st.voiceMode == "single") listOf(st.voice) else listOf(st.spk1, st.spk2)).forEach { v ->
                    OutlinedButton({ playSample(v) }, Modifier.padding(end = 8.dp), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr(R.string.s_a6901c72) + (VOICES.firstOrNull { it.id == v }?.ar ?: v)) } } } }
            "ui" -> OptRow(tr(R.string.s_49bdb3cf), listOf(Opt("build", tr(R.string.s_871d4b43)), Opt("plan", tr(R.string.s_660cb876))), st.uiMode) { st.uiMode = it }
            "document" -> { OptRow(tr(R.string.s_ac419af7), DOC_FORMATS, st.docFormat) { st.docFormat = it }
                if (st.docFormat == "deck") OptRow(tr(R.string.s_4bc79fd0), listOf("5", "8", "10", "12", "15").map { Opt(it, it) }, st.slides) { st.slides = it }
                if (st.docFormat in listOf("pdf_doc", "docx")) OptRow(tr(R.string.s_ef63c809), listOf("1", "3", "5", "10", "15", "25").map { Opt(it, it) }, st.pages) { st.pages = it }
                if (st.docFormat in listOf("pdf_doc", "docx")) OptRow(tr(R.string.s_349db3b4), listOf(Opt("a4", "A4"), Opt("a5", "A5")), st.paper) { st.paper = it } }
            else -> Text(if (Lang.en) "Web search is automatic: Naje searches when it needs fresh facts or when you ask it to." else "البحث في الويب تلقائي: يبحث ناجي عندما يحتاج معلومات حديثة أو عندما تطلب ذلك.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp))
        }
    }
}

class Done : Exception()
/** A "general" session is a text session (web parity): route, stream and bill it as text. */
internal fun isTextChat(t: String): Boolean = t == "text" || t == "general" || t.isBlank()

/** Normalize a router/server tool id into the streaming branch: "general" never escapes to /api/generate. */
internal fun normalizeChatTool(tool: String): String = if (tool == "general") "text" else tool

/**
 * Resolves the execution tool for a chat turn.
 * In general text chat without uploaded media, UI requests must stay inline as text
 * (using the server's interactive_widgets protocol) rather than switching to a detached Build job.
 */
internal fun resolveChatTool(type: String, src: Any?, dTool: String?, routeOverride: Any? = null): String {
    val allowedTools = when {
        isTextChat(type) && src == null -> if (routeOverride != null) setOf("text", "image", "video", "voice", "document") else setOf("text", "image", "video", "document")
        routeOverride != null -> setOf("text", "image", "video", "voice", "document", "ui")
        else -> setOf("text", "image", "video", "document", "ui")
    }
    val rawEt = normalizeChatTool(UserFlags.type(dTool ?: "text"))
    return if (isTextChat(type) && src == null && (rawEt == "ui" || rawEt !in allowedTools)) "text" else rawEt
}

/** Output looks truncated: model hit its limit, an odd number of code fences, or HTML never closed. */
fun isCut(t: String, finish: String, tool: String): Boolean {
    if (finish.uppercase() in listOf("MAX_TOKENS", "LENGTH", "MAX_OUTPUT_TOKENS")) return true
    if (Regex("```").findAll(t).count() % 2 == 1) return true
    if (tool == "ui" && Regex("(?i)<html").containsMatchIn(t) && !Regex("(?i)</html>").containsMatchIn(t)) return true
    return false
}
fun newFsId(): String { val a = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"; val r = java.security.SecureRandom(); return (1..20).map { a[r.nextInt(a.length)] }.joinToString("") }
data class Decision(val tool: String, val model: String? = null, val quality: String? = null, val size: String? = null, val docFormat: String? = null,
                    val slides: Int? = null, val pages: Int? = null, val voice: String? = null, val search: Boolean = false, val prompt: String = "", val byModel: Boolean = false, val react: String? = null)
/** Fallback when the in-app Lite router fails: the server's Lite route (/v1/decide chat_route); if that fails too, a plain text answer
 *  (the text model can still offer to make an image/doc) — never a keyword guess. */
suspend fun serverRoute(t: String): Decision = runCatching {
    val j = Backend.v1("/decide", org.json.JSONObject().put("task", "chat_route").put("text", t.take(2000)))
    Decision(j.optString("tool").ifBlank { "text" }, j.optString("model").ifBlank { null }, j.optString("quality").ifBlank { "standard" }, j.optString("aspect").takeIf { it.isNotBlank() && it != "null" }, j.optString("doc_format").takeIf { it.isNotBlank() && it != "null" }, search = j.optBoolean("search"), prompt = t, byModel = true)
}.getOrElse { Decision("text", "spectra", "standard", null, null, search = false, prompt = t) }

/** web NajeVersionHistoryDrawer (edit_history by docId=chatId) for UI chats; for image chats every generated image is a version. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun VersionSheet(type: String, chatId: String?, preview: Boolean, replies: List<Msg>, onRestore: (String) -> Unit, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar, dragHandle = { NajeGrabber() }) {
    var list by remember { mutableStateOf<List<JSONObject>?>(null) }
    LaunchedEffect(chatId) { list = if (type == "image") emptyList() else if (preview) listOf(JSONObject().put("version", 2).put("changeSummary", tr(R.string.s_04df698a)), JSONObject().put("version", 1).put("changeSummary", tr(R.string.s_5eb6bb48)))
        else runCatching { Backend.fsQuery("edit_history", mapOf("docId" to (chatId ?: ""), "ownerId" to (Backend.uid ?: ""))).sortedByDescending { it.optInt("version") } }.getOrDefault(emptyList()) }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Text(tr(R.string.s_70c71ac7), style = MaterialTheme.typography.titleMedium, color = Ink)
        if (type == "image") { val imgs = replies.flatMap { it.media }.filter { isImage(it) }.reversed()
            if (imgs.isEmpty()) Text(if (preview) tr(R.string.s_0f96473c) else tr(R.string.s_21a4c409), color = Muted, modifier = Modifier.padding(top = 16.dp))
            imgs.forEachIndexed { i, u -> Text(tr(R.string.s_c128dcb8, imgs.size - i), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp)); MediaItem(u) } }
        else when { list == null -> CircularProgressIndicator(Modifier.padding(top = 24.dp).size(24.dp), strokeWidth = 2.dp)
            list!!.isEmpty() -> Text(tr(R.string.s_6ed67215), color = Muted, modifier = Modifier.padding(top = 16.dp))
            else -> list!!.forEach { v -> Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(tr(R.string.s_c128dcb8, v.optInt("version")), color = Ink); Text(v.optString("changeSummary"), color = Muted, fontSize = 13.sp, maxLines = 2) }
                TextButton({ v.optString("content").takeIf { it.isNotBlank() }?.let(onRestore); dismiss() }, enabled = v.optString("content").isNotBlank()) { Text(tr(R.string.s_14c4cb02)) } }; NajeDivider() } }
    }
}

/** web Chat.tsx feedback modal → feedback_signals */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable fun FeedbackSheet(signal: String, submit: (List<String>, String) -> Unit) {
    val reasons = if (signal == "up") listOf(tr(R.string.s_956869eb), tr(R.string.s_d54960fe), tr(R.string.s_d8010f46), tr(R.string.s_1c843681), tr(R.string.s_05f2c791))
        else listOf(tr(R.string.s_78384fb7), tr(R.string.s_c62be539), tr(R.string.s_79118cf7), tr(R.string.s_0edd4a74), tr(R.string.s_665660c4), tr(R.string.s_05f2c791))
    val ctx = LocalContext.current
    val sel = remember { mutableStateListOf<String>().also { it.addAll(Prefs.feedbackReasons(ctx).filter { r -> r in reasons }) } }; var note by remember { mutableStateOf("") }
    ModalBottomSheet({ submit(emptyList(), "") }, containerColor = Bar) { Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
        Text(tr(R.string.s_28e4e4ac), style = MaterialTheme.typography.titleMedium, color = Ink)
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { reasons.forEach { r -> FilterChip(r in sel, { if (r in sel) sel.remove(r) else sel.add(r) }, { Text(r) }) } }
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text(tr(R.string.s_a37b8c2c)) }, minLines = 3, shape = RoundedCornerShape(12.dp))
        Button({ Prefs.setFeedbackReasons(ctx, sel.toSet()); submit(sel.toList(), note) }, Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.s_6dbd36c3)) } } }
}

private var samplePlayer: android.media.MediaPlayer? = null
/** web playVoicePreview → GET /api/voice-sample?voice= */
fun playSample(voice: String) { runCatching { samplePlayer?.release(); samplePlayer = android.media.MediaPlayer().apply {
    setDataSource(BuildConfig.API_BASE + "/api/voice-sample?voice=" + java.net.URLEncoder.encode(voice, "UTF-8")); setOnPreparedListener { it.start() }; prepareAsync() } } }

/** web NajeImageAttachmentMenu: upload image / camera / attach files */
@OptIn(ExperimentalMaterial3Api::class)
/** §B4 + §B6: attach popover groups (camera/photos/files · skills/connectors) and think/search toggles. */
@Composable fun AttachSheet(image: Boolean, onImage: () -> Unit, onCamera: () -> Unit, onFiles: () -> Unit, dismiss: () -> Unit,
    thinking: Boolean = false, onThinking: ((Boolean) -> Unit)? = null, search: Boolean = false, onSearch: ((Boolean) -> Unit)? = null,
    onSkills: (() -> Unit)? = null, onConnectors: (() -> Unit)? = null, onPaste: (() -> Unit)? = null, onStyles: (() -> Unit)? = null, onDocSettings: (() -> Unit)? = null,
    onImageSettings: (() -> Unit)? = null,
    onVideoSettings: (() -> Unit)? = null,
    onImageStudio: (() -> Unit)? = null,
    onMicroDetails: (() -> Unit)? = null,
    najeComputer: Boolean = false,
    najeComputerEligible: Boolean = false,
    onNajeComputer: (() -> Unit)? = null) =
    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val sectionBg = if (IsDark) Color(0xFF25252B) else Color(0xFFE1E2E8)
        @Composable fun section(content: @Composable ColumnScope.() -> Unit) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(sectionBg)
                    .padding(4.dp),
                content = content,
            )
        }
        @Composable fun row(ic: androidx.compose.ui.graphics.vector.ImageVector, label: String, go: () -> Unit, hint: String? = null, on: Boolean = false) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = go).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(ic, null, Modifier.size(16.dp), tint = Ink)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
                    if (hint != null) Text(hint, color = Muted, fontSize = 11.sp, maxLines = 1)
                }
                if (on) Box(Modifier.size(20.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, null, Modifier.size(12.dp), tint = Paper) }
            }
        }
        section {
            onImageStudio?.let { go -> row(LuCropImg, if (Lang.en) "Image Studio Options" else "خيارات استوديو الصورة", go, if (Lang.en) "Aspect ratios, reference & 50 styles" else "الأبعاد، صورة مرجعية، والأنماط الـ 50") }
            onStyles?.let { go -> row(if (image) Icons.Outlined.Palette else Icons.Outlined.Movie, if (image) (if (Lang.en) "Image styles" else "أنماط وتأثيرات الصور") else (if (Lang.en) "Video styles" else "أنماط وتصاميم الفيديو"), go, if (image) (if (Lang.en) "Browse a visual style" else "استعراض واختيار نمط بصري") else (if (Lang.en) "50 cinematic styles" else "استعراض الـ 50 نمطاً سينمائياً")) }
            onImageSettings?.let { go -> row(LuSlidersHoriz, if (Lang.en) "Image settings" else "إعدادات الصور", go, if (Lang.en) "Model, quality, speed & dimensions" else "النموذج، الجودة، السرعة والأبعاد") }
            onVideoSettings?.let { go -> row(LuFilm, if (Lang.en) "Video settings" else "إعدادات الفيديو", go, if (Lang.en) "Model, resolution, duration & frame" else "النموذج، الدقة، المدة والإطار") }
            onDocSettings?.let { go -> row(LuFileText, if (Lang.en) "Generate document" else "توليد مستندات", go, if (Lang.en) "PDF, Word, Slides, CSV..." else "PDF، Word، شرائح، جداول...") }
            row(Icons.Outlined.Image, if (Lang.en) "Upload image" else "رفع صورة", onImage, if (Lang.en) "From the album" else "من الألبوم")
            row(Icons.Outlined.PhotoCamera, if (Lang.en) "Open the camera" else "فتح الكاميرا", onCamera, if (Lang.en) "A photo from the camera" else "صورة من الكاميرا")
            row(Icons.Outlined.AttachFile, if (Lang.en) "Attach a file" else "إرفاق ملف", onFiles, if (Lang.en) "A document or media" else "مستند أو وسائط")
            if (onPaste != null) row(Icons.Outlined.ContentPaste, if (Lang.en) "Paste image" else "الصق صورة", onPaste)
        }
        if (onSkills != null || onConnectors != null) {
            section {
                onSkills?.let { go -> row(Icons.Outlined.Extension, if (Lang.en) "Skills" else "المهارات", go) }
                onConnectors?.let { go -> row(Icons.Outlined.Hub, if (Lang.en) "Connectors" else "الموصلات", go) }
            }
        }
        if (onThinking != null || onSearch != null || onNajeComputer != null) {
            section {
                onThinking?.let { set -> row(Icons.Outlined.Psychology, if (Lang.en) "Think deeper" else "تفكير أعمق", { set(!thinking) }, if (thinking) (if (Lang.en) "On" else "مفعّل") else (if (Lang.en) "Off" else "متوقف"), thinking) }
                onSearch?.let { set -> row(Icons.Outlined.TravelExplore, if (Lang.en) "Web search" else "البحث في الويب", { set(!search) }, if (search) (if (Lang.en) "Active — live sources" else "مفعّل — بحث حي بالمصادر") else (if (Lang.en) "Search live web sources" else "بحث مباشر في الإنترنت"), search) }
                onNajeComputer?.let { go -> row(LuMonitor, NajeComputerCopy.label, go, NajeComputerCopy.hint(najeComputer, najeComputerEligible), najeComputer) }
            }
        }
    }

/** web NajeImageStudioModal styles tab / TextChatPanel template gallery (50 image + 50 video templates with the web thumbnails) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TemplateSheet(list: List<Tmpl>, sel: Tmpl?, pick: (Tmpl?) -> Unit, isVideo: Boolean = false, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar, dragHandle = { NajeGrabber() }) {
    var q by remember { mutableStateOf("") }
    val en = Lang.en
    val filtered = remember(list, q) {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) list
        else list.filter { it.name.contains(trimmed, ignoreCase = true) || it.desc.contains(trimmed, ignoreCase = true) }
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(tr(R.string.s_8fbc9e90), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f)); if (sel != null) TextButton({ pick(null) }) { Text(tr(R.string.s_1c639f6d)) } }
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text(tr(R.string.s_12e5f2f8)) }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = RoundedCornerShape(12.dp))
        if (filtered.isEmpty()) {
            DashedEmptyStylesCard(
                text = if (en) {
                    if (isVideo) "No matching video styles found" else "No matching styles found"
                } else "ما في أنماط مطابقة لبحثك",
                modifier = Modifier.padding(bottom = 24.dp),
            )
        } else {
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Fixed(3), Modifier.heightIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
                items(filtered.size, key = { filtered[it].id }) { i ->
                    val t = filtered[i]
                    val on = t == sel
                    val interaction = remember { MutableInteractionSource() }
                    val imgScale = rememberImageHoverScale(interaction, active = on)
                    Column(
                        Modifier
                            .hoverable(interaction)
                            .clip(RoundedCornerShape(12.dp))
                            .border(if (on) 2.dp else 1.dp, if (on) (if (IsDark) Color(0xFFFBBF24) else Ink) else Line, RoundedCornerShape(12.dp))
                            .clickable(interactionSource = interaction, indication = null) { pick(if (on) null else t) },
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().background(Raised)) {
                            coil.compose.AsyncImage(
                                t.thumb?.let { "file:///android_asset/$it" },
                                t.name,
                                Modifier.fillMaxSize().graphicsLayer { scaleX = imgScale; scaleY = imgScale },
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                            Box(
                                Modifier.matchParentSize().background(
                                    Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.50f to Color.Black.copy(alpha = 0.35f),
                                        1f to Color.Black.copy(alpha = 0.90f),
                                    ),
                                ),
                            )
                            Text(
                                t.name,
                                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(6.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 1.5f), 4f)),
                            )
                        }
                        if (t.requiresPhoto) Text(tr(R.string.s_44ed7169), Modifier.padding(horizontal = 6.dp, vertical = 4.dp), fontSize = 10.sp, color = Muted)
                    }
                }
            }
        }
    }
}

/** web Chat.tsx text-risk card (action=model_upgrade_suggestion): upgrade to Nova / keep current model / cancel */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TextRiskSheet(r: JSONObject?, onPro: () -> Unit, onKeep: () -> Unit, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar, dragHandle = { NajeGrabber() }) {
    var more by remember { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
        Text(tr(R.string.s_f3d86af4), style = MaterialTheme.typography.titleMedium, color = Ink)
        val novaLabel = IMAGE_MODELS.firstOrNull { it.id == "nova" }?.label ?: "Naje Imagine Pro"
        Text(tr(R.string.m_risk, r?.optInt("wordCount") ?: 0, novaLabel), color = Muted, modifier = Modifier.padding(top = 8.dp))
        r?.optString("extractedText")?.takeIf { it.isNotBlank() }?.let { t -> Text(if (more) t else t.take(120), color = Ink, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp).background(Raised, RoundedCornerShape(10.dp)).padding(10.dp))
            if (t.length > 120) TextButton({ more = !more }) { Text(if (more) tr(R.string.s_d30c6ace) else tr(R.string.s_7848727f)) } }
        Button(onPro, Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.m_upgrade, novaLabel)) }
        OutlinedButton(onKeep, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.s_42ec012a)) }
        TextButton(dismiss, Modifier.fillMaxWidth().padding(top = 4.dp)) { Text(tr(R.string.s_ae1aa436)) }
    }
}

/** Strict base64 payload check (standard alphabet, correct padding) on the data after an
 *  optional `data:...;base64,` prefix. The platform decoder is lenient in JVM unit tests,
 *  so garbage would otherwise decode into a corrupt file instead of being rejected. */
internal fun base64PayloadOrNull(raw: String): String? {
    val payload = raw.substringAfter(",", raw).filterNot { it == '\n' || it == '\r' || it == ' ' || it == '\t' }
    if (payload.length < 20 || payload.length % 4 != 0) return null
    if (!payload.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '+' || it == '/' || it == '=' }) return null
    val pad = payload.indexOf('=')
    if (pad >= 0 && (payload.length - pad > 2 || !payload.substring(pad).all { it == '=' })) return null
    return payload
}

/** web MessageBubble: documentData.pdfBase64 → PDF file, textBody → text file. Returns file:// paths for MediaItem. */
fun docFiles(ctx: android.content.Context, d: JSONObject?): List<String> {
    if (d == null) return emptyList()
    val dir = java.io.File(ctx.cacheDir, "docs")
    val out = mutableListOf<String>()
    d.optString("pdfBase64").takeIf { it.length > 20 }?.let { b ->
        val payload = base64PayloadOrNull(b) ?: return@let
        val base = sanitizeArtifactFileName(d.optString("filename").ifBlank { "NajeAI_Document.pdf" }, "NajeAI_Document.pdf")
        val pdfName = if (base.endsWith(".pdf", ignoreCase = true)) base else base.substringBeforeLast('.', base) + ".pdf"
        val f = runCatching { resolveUniqueSafeFile(dir, pdfName) }.getOrNull() ?: return@let
        runCatching {
            f.writeBytes(android.util.Base64.decode(payload, android.util.Base64.DEFAULT))
            out += "file://" + f.path
        }
    }
    d.optString("textBody").takeIf { it.isNotBlank() }?.let { t ->
        val name = sanitizeArtifactFileName(d.optString("filename").ifBlank { "naje.txt" }, "naje.txt")
        val f = runCatching { resolveUniqueSafeFile(dir, name) }.getOrNull() ?: return@let
        runCatching {
            f.writeText(t)
            out += "file://" + f.path
        }
    }
    return out
}

/** web handleExportChatToPDF: the whole conversation as a PDF, opened via the share sheet. */
fun exportChatPdf(ctx: android.content.Context, msgs: List<Msg>, title: String) {
    val pdf = android.graphics.pdf.PdfDocument(); val W = 595; val H = 842; val m = 48f
    val paint = android.text.TextPaint().apply { textSize = 12f; isAntiAlias = true; typeface = runCatching { ctx.resources.getFont(R.font.cairo) }.getOrNull() }
    var page = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(W, H, 1).create()); var y = m; var n = 1
    fun block(text: String, bold: Boolean) { paint.isFakeBoldText = bold
        val lay = android.text.StaticLayout.Builder.obtain(text, 0, text.length, paint, (W - 2 * m).toInt()).setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL).setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL).build()
        var line = 0
        while (line < lay.lineCount) { if (y + 18 > H - m) { pdf.finishPage(page); n++; page = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(W, H, n).create()); y = m }
            val c = page.canvas; c.save(); c.translate(m, y - lay.getLineTop(line)); c.clipRect(0f, lay.getLineTop(line).toFloat(), W.toFloat(), lay.getLineBottom(line).toFloat()); lay.draw(c); c.restore()
            y += lay.getLineBottom(line) - lay.getLineTop(line); line++ }
        y += 10 }
    block(tr(R.string.s_aebefea8, title), true)
    msgs.forEach { block(if (it.role == "user") tr(R.string.s_c6be60f8) else tr(R.string.s_d760b429), true); block(it.text.ifBlank { it.media.joinToString("\n") }, false) }
    pdf.finishPage(page)
    val f = java.io.File(java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }, "naje-chat-${System.currentTimeMillis()}.pdf"); f.outputStream().use { pdf.writeTo(it) }; pdf.close()
    val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/pdf").putExtra(android.content.Intent.EXTRA_STREAM, u).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), tr(R.string.s_a6d89e37)))
}

internal fun Modifier.graphicsLayerCompat(a: Float, sc: Float) = graphicsLayer { alpha = a; translationY = (1f - a) * 36f; scaleX = sc; scaleY = sc }


/** web TextChatPanel PROMPT_STARTERS: small centred pills, each with a tinted icon tile; tapping drops the starter into the composer. */
private data class PStarter(val ar: String, val en: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val light: Long, val dark: Long)
private val P_STARTERS = listOf(
    PStarter("لخص لي ", "Summarize for me: ", Icons.Outlined.Description, 0xFF0284C7, 0xFF38BDF8),
    PStarter("اصنع شرائح تشرح الملف المرفق: ", "Create slides explaining the attached file: ", Icons.Outlined.GridView, 0xFF52525B, 0xFFA1A1AA),
    PStarter("اكتب لي رواية تتحدث عن ", "Write me a story about: ", Icons.Outlined.AutoStories, 0xFFD97706, 0xFFFBBF24),
    PStarter("اقترح أفكاراً إبداعية لـ ", "Suggest creative ideas for: ", Icons.Outlined.Lightbulb, 0xFF059669, 0xFF34D399),
    PStarter("صغ خطة تسويقية لـ ", "Draft a marketing strategy for: ", Icons.AutoMirrored.Outlined.TrendingUp, 0xFFE11D48, 0xFFFB7185),
    PStarter("حلل واستخرج أهم الأفكار من ", "Extract key insights from: ", Icons.Outlined.BarChart, 0xFF52525B, 0xFFA1A1AA))
private val STARTER_LABEL_EN = listOf("Summarize for me...", "Create slides explaining the attached file...", "Write me a story about...", "Suggest creative ideas for...", "Draft a marketing strategy for...", "Extract key insights from...")

@OptIn(ExperimentalLayoutApi::class)
@Composable fun PromptStarters(modifier: Modifier, pick: (String) -> Unit, type: String = "text") {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 28.dp)) {
        Text(if (Lang.en) "Start with" else "ابدأ بـ", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        Column(Modifier.fillMaxWidth().tile(18.dp)) {
            P_STARTERS.forEachIndexed { i, st ->
                if (i > 0) NajeDivider(startInset = 16.dp)
                Text(if (Lang.en) STARTER_LABEL_EN[i] else st.ar.trimEnd().removeSuffix(":") , Modifier.fillMaxWidth().clickable { pick(if (Lang.en) st.en else st.ar) }.padding(horizontal = 16.dp, vertical = 16.dp), color = Ink, fontSize = 15.sp)
            }
        }
    }
}

/** Cancellation raised by the chat watchdog when a reply makes no progress for 90s. */
class StallCancel(msg: String) : kotlinx.coroutines.CancellationException(msg)


/** web TextChatPanel registeredName: first word of the display name, else a cleaned email prefix. */
fun webFirstName(): String { if (PreviewFlags.preview) return "Mahmoud"
    val u = Backend.auth?.currentUser
    u?.displayName?.trim()?.takeIf { it.isNotBlank() }?.let { return it.split(Regex("\\s+")).first() }
    u?.email?.substringBefore('@')?.replace(Regex("[0-9._-]+"), " ")?.trim()?.takeIf { it.isNotBlank() }?.let { return it.replaceFirstChar { c -> c.uppercase() } }
    return "" }

/** §C1: one personality mark per surface — a bold headline and the model name in quiet grey. No watermark, no gradient. */
@Composable fun EmptyHeadline(modifier: Modifier, model: String) {
    val ctx = LocalContext.current
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val day = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) }
    val greet = remember(day) {
        val first = !SessionGreeting.shown && Prefs.greetingDay(ctx) != day
        if (first) { SessionGreeting.shown = true; Prefs.setGreetingDay(ctx, day) }
        first
    }
    val line = when {
        greet && hour < 12 -> if (Lang.en) "Good morning — what are we working on?" else "صباح الخير — شو بدك نشتغل؟"
        greet && hour >= 17 -> if (Lang.en) "Good evening — what are we working on?" else "مساء الخير — شو بدك نشتغل؟"
        else -> if (Lang.en) "What are we working on today?" else "شو بدك نشتغل اليوم؟"
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(18.dp))
        Text(line, color = Ink, fontSize = 28.sp, lineHeight = 38.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (model.isNotBlank()) Text(bidiIsolate(model), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Request to open a studio from inside a chat (composer action chips). MainActivity consumes it. */
object OpenStudio { var id by mutableStateOf<String?>(null) }
private fun L(ar: String, en: String) = if (Lang.en) en else ar


/** Preview-only card (billing-unavailable). Production always offers Subscribe and lets Play handle the country. */
@Composable fun RegionUnavailableCard() {
    val ctx = LocalContext.current
    val cc = Billing.country.value ?: if (PreviewFlags.screen == "billing-unavailable") "PS" else null
    val region = cc?.let { java.util.Locale("", it).getDisplayCountry(if (Lang.en) java.util.Locale.ENGLISH else java.util.Locale("ar")).takeIf { n -> n.isNotBlank() && n != it } }
    val title = if (Lang.en) (if (region != null) "Payment through Google Play isn’t available in your region ($region) yet." else "Payment through Google Play isn’t available in your region yet.")
        else (if (region != null) "إنت بمنطقة ($region) الدفع فيها عن طريق Google Play مش متوفّر لسا." else "إنت بمنطقة الدفع فيها عن طريق Google Play مش متوفّر لسا.")
    val sh = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(sh).background(if (IsDark) W.elevated else W.canvas).border(1.dp, W.line.copy(alpha = .7f), sh).padding(18.dp)) {
        Text(title, color = Ink, style = MaterialTheme.typography.bodyLarge, lineHeight = 24.sp)
        Text(if (Lang.en) "Contact us at support@qelvaai.com to get support." else "تواصل معنا على support@qelvaai.com للحصول على دعم.",
            color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        OutlinedButton({
            val email = if (PreviewFlags.preview) "you@example.com" else Backend.auth?.currentUser?.email.orEmpty()
            val body = (if (Lang.en) "Hello, I can’t pay through Google Play.\n" else "مرحبا، ما بقدر أدفع عن طريق Google Play.\n") +
                "Account: ${email.ifBlank { "—" }}\nPlay country: ${cc ?: "—"}\n"
            val uri = Uri.parse("mailto:support@qelvaai.com?subject=" + Uri.encode("دعم الدفع - ناجي") + "&body=" + Uri.encode(body))
            runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, uri)) }
        }, Modifier.fillMaxWidth().padding(top = 14.dp).height(48.dp), shape = RoundedCornerShape(12.dp)) {
            Text(if (Lang.en) "Get support" else "الحصول على دعم", color = Ink) }
    }
}

/** MessageBubble.stageAttachments (v7): the nearest earlier user turn with images feeds window.naje.attachments(). */
fun stageAttsFor(msgs: List<Msg>, i: Int): List<org.json.JSONObject> {
    if (i !in msgs.indices || msgs[i].role != "assistant") return emptyList()
    val u = (i - 1 downTo 0).asSequence().map { msgs[it] }.firstOrNull { it.role == "user" && it.media.isNotEmpty() } ?: return emptyList()
    return u.media.filter { it.startsWith("https://") || it.startsWith("data:image") }.take(8).mapIndexed { k, url ->
        org.json.JSONObject().put("name", "image-${k + 1}.jpg").put("mimeType", "image/jpeg").put("dataUrl", url) }
}

/** GC-057: builds the canonical Firestore/cache `usage` object for a message (preserving raw server fields + ensuring charged/inputTokens/outputTokens/cachedTokens/thoughtsTokens). */
internal fun buildMsgUsageJson(m: Msg): JSONObject? {
    val raw = MsgExtrasStore.usageJson(m.id)?.let { runCatching { JSONObject(it.toString()) }.getOrNull() }
    val cached = MsgExtrasStore.cachedTokens(m.id)
    val thoughts = MsgExtrasStore.thoughtsTokens(m.id)
    val hasAny = raw != null || m.cost != null || m.tokIn != null || m.tokOut != null || cached != null || thoughts != null
    if (!hasAny) return null
    val out = raw ?: JSONObject()
    m.cost?.takeIf { !it.isNaN() }?.let { if (out.isNull("charged")) out.put("charged", it) }
    m.tokIn?.let { if (out.isNull("inputTokens")) out.put("inputTokens", it) }
    m.tokOut?.let { if (out.isNull("outputTokens")) out.put("outputTokens", it) }
    cached?.let { if (out.isNull("cachedTokens")) out.put("cachedTokens", it) }
    thoughts?.let { if (out.isNull("thoughtsTokens")) out.put("thoughtsTokens", it) }
    return out
}

/** GC-057: persists per-message `costInPoints`, `usage` (tokens + cost lines), and `uiBillingReceipt` alongside ChatCache offline threads. */
internal fun ChatCache.putThreadWithUsage(c: android.content.Context, chatId: String, type: String, title: String, msgs: List<Msg>) {
    putThread(c, chatId, type, title, msgs)
    if (chatId.isBlank()) return
    val body = msgs.filter { it.kind != "note" && it.kind != "progress" }.takeLast(30)
    if (body.isEmpty()) return
    runCatching {
        val prefs = c.getSharedPreferences("naje_threads", android.content.Context.MODE_PRIVATE)
        val arr = JSONArray()
        body.forEach { m ->
            val o = JSONObject()
            m.cost?.takeIf { !it.isNaN() }?.let { o.put("costInPoints", it) }
            m.tokIn?.let { o.put("tokIn", it) }
            m.tokOut?.let { o.put("tokOut", it) }
            buildMsgUsageJson(m)?.let { o.put("usage", it) }
            MsgExtrasStore.uiReceiptJson(m.id)?.let { o.put("uiBillingReceipt", it) }
            SearchSourcesStore.toJsonArray(m.id)?.let { o.put("searchSources", it) }
            MsgExtrasStore.routeInfo(m.id)?.let { routeTurnInfoToJson(it) }?.let { o.put("routeParams", it) }
            arr.put(o)
        }
        val ids = runCatching { JSONArray(prefs.getString("ids", "[]") ?: "[]") }.getOrDefault(JSONArray())
        val keep = (0 until ids.length()).map { ids.optString(it) }.toSet()
        val ed = prefs.edit().putString("mu_$chatId", arr.toString())
        prefs.all.keys.forEach { k ->
            if (k.startsWith("mu_") && k.removePrefix("mu_") !in keep) ed.remove(k)
        }
        ed.apply()
    }
}

/** GC-057: restores offline cached thread messages together with their saved `costInPoints`, `usage`, and `uiBillingReceipt`. */
internal fun ChatCache.threadWithUsage(c: android.content.Context, chatId: String): List<Msg> {
    val base = thread(c, chatId)
    if (base.isEmpty() || chatId.isBlank()) return base
    return runCatching {
        val prefs = c.getSharedPreferences("naje_threads", android.content.Context.MODE_PRIVATE)
        val raw = prefs.getString("mu_$chatId", null) ?: return base
        val arr = JSONArray(raw)
        if (arr.length() != base.size) return base
        base.mapIndexed { idx, msg ->
            val o = arr.optJSONObject(idx) ?: return@mapIndexed msg
            val u = o.optJSONObject("usage")
            val uCost = u?.optJSONObject("cost")
            val det = usageDetail(u)
            val cost = o.optDouble("costInPoints").takeIf { !o.isNull("costInPoints") && !it.isNaN() }
                ?: u?.optDouble("charged")?.takeIf { !u.isNull("charged") && !it.isNaN() }
                ?: uCost?.optDouble("points")?.takeIf { !uCost.isNull("points") && !it.isNaN() }
            val tokIn = o.optInt("tokIn").takeIf { !o.isNull("tokIn") }
                ?: u?.optInt("inputTokens")?.takeIf { !u.isNull("inputTokens") }
                ?: det.prompt.takeIf { it > 0 }
            val tokOut = o.optInt("tokOut").takeIf { !o.isNull("tokOut") }
                ?: u?.optInt("outputTokens")?.takeIf { !u.isNull("outputTokens") }
                ?: det.visibleOutput.takeIf { it > 0 }
            val hydrated = msg.copy(cost = cost ?: msg.cost, tokIn = tokIn ?: msg.tokIn, tokOut = tokOut ?: msg.tokOut)
            if (u != null) MsgExtrasStore.setUsageCost(hydrated.id, u)
            MsgExtrasStore.setRouteCards(hydrated.id, hydrated.routeCards)
            routeTurnInfoFromJson(o.optJSONObject("routeParams"))?.let { MsgExtrasStore.setRouteInfo(hydrated.id, it) }
            o.optJSONObject("uiBillingReceipt")?.let { rJson ->
                UiBillingReceipt.fromJson(rJson)?.let { MsgExtrasStore.setUiReceipt(hydrated.id, it, rJson) }
            }
            val cachedSites = SearchSourcesStore.restoreFromMessageJson(c, chatId, hydrated.id, hydrated.remoteId, hydrated.text, o)
            if (cachedSites > 0) hydrated.copy(searches = cachedSites) else hydrated
        }
    }.getOrDefault(base)
}


/** Release 226 A5: exact port of web TextChatPanel PROMPT_STARTERS (grid-cols-2 gap-1.5 max-w-360px; pill rounded-xl bg #f8f8fa / dark #131620, border zinc-200/90, icon tile 20dp rounded-md, 11sp short label). A tap drops the starter prompt into the composer. */
private data class WChatStarter(val shortAr: String, val shortEn: String, val promptAr: String, val promptEn: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val W_STARTERS = listOf(
    WChatStarter("حلل شخصيتي", "Analyze personality", "حلل شخصيتي", "Analyze my personality", Icons.Outlined.Psychology),
    WChatStarter("محاكاة 3D حية", "Live 3D Scene", "صمّم محاكاة تفاعلية ثلاثية الأبعاد (3D) توضّح ", "Build an interactive 3D simulation explaining ", LuBox),
    WChatStarter("شرح بصور ومخطط", "Visual Guide", "اشرح لي بعمق مدعوماً بصور حقيقية ومخطط توضيحي ومصادر عن ", "Explain in depth with real photos, visual diagrams, and sources about ", LuGlobe),
    WChatStarter("مختبر تفاعلي", "Interactive Lab", "حوّل هذا المفهوم إلى مختبر تفاعلي حي بالمعادلات والتجربة المباشرة: ", "Turn this concept into a live interactive lab with formulas and real controls: ", LuFlaskConical),
    WChatStarter("معالجة صورة وملف", "File & Image Tool", "ابنِ لي أداة تفاعلية حية لمعالجة الصورة أو الملف المرفق وتنفيذ: ", "Build a live interactive tool to process my attached image or file and: ", LuSlidersHoriz),
    WChatStarter("لعبة بقوانين حقيقية", "Playable Game", "ابتكر لعبة تفاعلية حقيقية كاملة القواعد وسلسة على الجوال عن ", "Create a complete, mobile-friendly playable game with real rules about ", LuGamepad2),
    WChatStarter("فاجئني بفكرة ذكية", "Surprise Build", "اختر فكرة علمية أو هندسية أو إبداعية غير متوقعة وقدّمها بأقوى مزيج من الشرح الذكي والصور والمخطط والبيئة التفاعلية الحية.", "Pick a surprising scientific, engineering, or creative idea and showcase it with crisp prose, real visuals, diagrams, and a live interactive stage.", LuCompass),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun WebStarterGrid(pick: (String) -> Unit) {
    val en = Lang.en
    val pillBg = if (IsDark) Color(0xFF212121) else Color(0xFFF8F8FA)
    val pillLine = if (IsDark) Color(0xFF3A3A3A) else Color(0xE6E4E4E7)
    val tileBg = if (IsDark) Color(0xFF2F2F2F) else Color.White
    val tileLine = if (IsDark) Color(0xFF3A3A3A) else Color(0xCCE4E4E7)
    val label = if (IsDark) Color.White else Color(0xFF3F3F46)
    val iconTint = if (IsDark) Color.White else Color(0xFF27272A)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        FlowRow(
            Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            maxItemsInEachRow = 2,
        ) {
            W_STARTERS.forEach { s ->
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pillBg)
                        .border(1.dp, pillLine, RoundedCornerShape(12.dp))
                        .clickable { pick(if (en) s.promptEn else s.promptAr) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(tileBg).border(1.dp, tileLine, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                        Icon(s.icon, null, Modifier.size(12.dp), tint = iconTint)
                    }
                    Text(if (en) s.shortEn else s.shortAr, color = label, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

