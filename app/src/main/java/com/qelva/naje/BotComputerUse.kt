package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Computer-use handoff, screenshot, approval & progress surfaces for Naje Bot (P02-08, P03-03, P03-06).
 *
 * Server-gated: nothing here renders unless the server reports `computerUse` /
 * `NAJE_BOT_COMPUTER_USE` for the signed-in user. Event names follow
 * `17s-computer-use-agent` (`computer.handoff`, `computer.screenshot`,
 * `computer.progress`, `computer.approval`) and the generic `approval.needed` shape.
 * Payloads are parsed liberally so a missing/newer field never crashes the client.
 */

private fun bcu(ar: String, en: String): String = Loc.pick(ar, en)

/**
 * Thumbnails only: a full-screen base64 shot must never sit in the in-memory
 * feed. JVM strings are UTF-16 (~2 bytes/char), so 400k chars ≈ 0.8MB per
 * shot; with [BCU_MAX_SHOTS_PER_MSG] per message and [BCU_MAX_SHOT_MSGS]
 * messages total, the whole cache stays under ~30MB worst case.
 */
private const val BCU_MAX_IMAGE_CHARS = 400_000
private const val BCU_MAX_SHOTS_PER_MSG = 3
private const val BCU_MAX_SHOT_MSGS = 12

// ── Models ──────────────────────────────────────────────────────────────────

data class BotComputerHandoff(
    val id: String,
    val reason: String,
    val messageAr: String,
    val messageEn: String,
    val sessionId: String? = null,
) {
    val isOneTimeCode: Boolean get() = reason == "one_time_code"

    fun message(en: Boolean = !Lang.rtl): String = sanitizeBotCopy(Loc.pick(messageAr, messageEn, en))
}

data class BotComputerShot(
    val id: String,
    val image: String,
    val captionAr: String,
    val captionEn: String,
    val sessionId: String? = null,
) {
    fun caption(en: Boolean = !Lang.rtl): String = sanitizeBotCopy(Loc.pick(captionAr, captionEn, en))
}

data class BotComputerProgress(
    val id: String,
    val textAr: String,
    val textEn: String,
    val taskId: String? = null,
    val sessionId: String? = null,
    val canCancel: Boolean = false,
    val status: String = "running",
) {
    val isActive: Boolean
        get() = status.lowercase() !in setOf(
            "done", "completed", "complete", "succeeded", "success",
            "failed", "error", "cancelled", "canceled", "stopped", "expired",
        )

    fun text(en: Boolean = !Lang.rtl): String = sanitizeBotCopy(Loc.pick(textAr, textEn, en))
}

data class BotComputerApproval(
    val id: String,
    val approvalId: String? = null,
    val action: String = "",
    val target: String = "",
    val reasonAr: String,
    val reasonEn: String,
    val sessionId: String? = null,
    val status: String = "pending",
) {
    val isPending: Boolean get() = status.lowercase() in setOf("pending", "waiting", "waiting_approval", "open", "requested")

    fun reason(en: Boolean = !Lang.rtl): String = sanitizeBotCopy(Loc.pick(reasonAr, reasonEn, en))
}

sealed class BotComputerFeedEvent {
    data class Handoff(val value: BotComputerHandoff) : BotComputerFeedEvent()
    data class Shot(val value: BotComputerShot) : BotComputerFeedEvent()
    data class Progress(val value: BotComputerProgress) : BotComputerFeedEvent()
    data class Approval(val value: BotComputerApproval) : BotComputerFeedEvent()
}

// ── Defensive JSON helpers ──────────────────────────────────────────────────

private fun JSONObject.bcuStr(vararg keys: String): String {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optString(k).trim()
        if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return ""
}

private fun JSONObject.bcuBool(vararg keys: String): Boolean? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        when (val v = opt(k)) {
            is Boolean -> return v
            is Number -> return v.toInt() == 1
            is String -> {
                val t = v.trim().lowercase()
                if (t == "true" || t == "1" || t == "on" || t == "enabled") return true
                if (t == "false" || t == "0" || t == "off" || t == "disabled") return false
            }
        }
    }
    return null
}

private fun JSONObject.bcuFirstObject(vararg keys: String): JSONObject? {
    for (k in keys) {
        val o = optJSONObject(k) ?: continue
        if (o.length() > 0) return o
    }
    return null
}

private fun JSONObject.bcuSessionId(): String? =
    bcuStr("sessionId", "session_id", "desktopSessionId", "desktop_session_id", "computerSessionId")
        .ifBlank { extractComputerSessionId(this).orEmpty() }
        .takeIf { it.isNotBlank() && it != "null" }

private val BCU_COMPUTER_TOOLS = setOf(
    "browser", "computer", "computer_use", "computeruse", "computer-use",
    "desktop", "browser_navigate", "browser_open", "browser_click", "browser_type",
    "browser_scroll", "browser_download", "browser_upload", "browser_submit",
    "vault_fill",
)

private fun isComputerToolName(raw: String): Boolean {
    val t = raw.trim().lowercase()
    if (t.isEmpty()) return false
    return t in BCU_COMPUTER_TOOLS || t.contains("browser") || t.contains("desktop") || t.contains("computer")
}

private fun handoffReasonOf(raw: String): String? {
    val r = raw.trim().lowercase()
    if (r.isEmpty()) return null
    return when {
        r.contains("one_time") || r.contains("one-time") || r.contains("otp") ||
            r.contains("2fa") || r.contains("two_factor") || r.contains("two-factor") ||
            r.contains("verification_code") || r.contains("passcode") -> "one_time_code"
        r.contains("sign_in") || r.contains("signin") || r.contains("sign-in") ||
            r.contains("login") || r.contains("log_in") || r.contains("password") ||
            r.contains("credential") || r.contains("verification") -> "sign_in"
        else -> null
    }
}

private fun normalizeComputerImage(raw: String?, apiBase: String = BuildConfig.API_BASE): String? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty() || s.equals("null", ignoreCase = true)) return null
    if (s.length > BCU_MAX_IMAGE_CHARS) return null

    if (s.startsWith("data:image/", ignoreCase = true)) {
        if (s.startsWith("data:image/svg", ignoreCase = true)) return null
        return s
    }
    if (s.startsWith("http://", ignoreCase = true) || s.startsWith("https://", ignoreCase = true) || s.startsWith("/")) {
        return validatePortPreviewUrl(s, apiBase)
    }
    // Bare base64 thumbnail (server may omit the data-uri prefix). Never accept enormous payloads.
    if (s.length >= 64 && s.matches(Regex("^[A-Za-z0-9+/=_\\-\\r\\n]+$"))) {
        return "data:image/jpeg;base64," + s.replace("\r", "").replace("\n", "")
    }
    return null
}

private val BCU_HANDOFF_TYPES = setOf(
    "computer.handoff", "computer_handoff", "computer.handoff.requested",
    "computer.handoff_needed", "computer.handoff.needed", "computer.awaiting_user",
    "computer.awaiting_human",
)

private val BCU_SHOT_TYPES = setOf(
    "computer.screenshot", "computer_screenshot", "computer.screenshot.ready",
    "computer.thumbnail", "computer_thumbnail", "computer.thumbnail.ready", "computer.shot",
)

private val BCU_PROGRESS_TYPES = setOf(
    "computer.progress", "computer_progress", "computer.step", "computer_step",
    "computer.status", "computer.task.progress", "computer.task.update",
    "subagent.progress", "subagent_progress",
)

private val BCU_APPROVAL_TYPES = setOf(
    "computer.approval", "computer.approval.needed", "approval.needed",
    "approval_needed", "bot.approval.needed",
)

private fun approvalReasonCopy(action: String, target: String): Pair<String, String> {
    val a = action.lowercase()
    val site = target.trim()
    val suffixAr = if (site.isNotBlank()) " ($site)" else ""
    val suffixEn = if (site.isNotBlank()) " ($site)" else ""
    return when {
        a.contains("download") || a.contains("file") ->
            "ناجي بدو ينزّل ملف من المتصفح$suffixAr. اسمح أو ارفض." to
                "Naje wants to download a file from the browser$suffixEn. Allow or deny."
        a.contains("pay") || a.contains("purchase") || a.contains("checkout") || a.contains("submit") ->
            "ناجي بدو يرسل نموذجاً على المتصفح$suffixAr — يمكن يكون دفع. راجع قبل ما تسمح." to
                "Naje wants to submit a browser form$suffixEn — this may be a payment. Review before allowing."
        a.contains("navigate") || a.contains("open") || a.contains("site") || a.contains("url") ->
            "ناجي بدو يفتح موقعاً جديداً على المتصفح$suffixAr. اسمح أو ارفض." to
                "Naje wants to open a new site in the browser$suffixEn. Allow or deny."
        else ->
            "ناجي بدو يعمل إجراءً على المتصفح$suffixAr. اسمح أو ارفض." to
                "Naje wants to perform a browser action$suffixEn. Allow or deny."
    }
}

// ── Event & flag parsing ────────────────────────────────────────────────────

/** Reads a server-side computer-use flag from config/me, status JSON, or a stream payload. */
fun parseBotComputerFlag(json: JSONObject): Boolean? {
    val flatCandidates = buildList {
        add(json)
        json.optJSONObject("flags")?.let { add(it) }
        json.optJSONObject("botFlags")?.let { add(it) }
        json.optJSONObject("features")?.let { add(it) }
        json.optJSONObject("config")?.let { add(it) }
        json.optJSONObject("data")?.let { d ->
            add(d)
            d.optJSONObject("flags")?.let { add(it) }
            d.optJSONObject("features")?.let { add(it) }
            d.optJSONObject("config")?.let { add(it) }
        }
    }
    for (c in flatCandidates) {
        c.bcuBool(
            "computerUse", "computer_use", "NAJE_BOT_COMPUTER_USE", "NAJE_BOT_COMPUTER_USE_UI",
            "computerBrowser", "computer_browser", "NAJE_BOT_COMPUTER_BROWSER",
            "computerPersistProfile", "computer_persist_profile",
        )?.let { return it }
    }
    val computerObjects = buildList {
        json.bcuFirstObject("computerUse", "computer_use", "computerBrowser", "computer_browser", "computer")?.let { add(it) }
        json.optJSONObject("data")?.bcuFirstObject("computerUse", "computer_use", "computerBrowser", "computer_browser", "computer")?.let { add(it) }
    }
    for (c in computerObjects) {
        c.bcuBool("enabled", "available", "active", "serverEnabled", "server_enabled", "use")?.let { return it }
    }
    return null
}

/** Parses one computer-use event. Returns `null` for unrelated or payload-less frames. */
fun parseBotComputerEvent(json: JSONObject, fallbackSessionId: String? = null): BotComputerFeedEvent? {
    val candidates = buildList {
        add(json)
        json.optJSONObject("event")?.let { add(it) }
        json.optJSONObject("data")?.let { add(it) }
        json.optJSONObject("payload")?.let { add(it) }
        json.optJSONObject("computer")?.let { add(it) }
    }
    for (c in candidates) {
        parseBotComputerEventOne(c, fallbackSessionId)?.let { return it }
    }
    return null
}

private fun parseBotComputerEventOne(c: JSONObject, fallbackSessionId: String?): BotComputerFeedEvent? {
    val type = c.bcuStr("type", "event", "eventType", "event_type", "name").trim().lowercase()
    val explicitComputer = type.startsWith("computer") || type.startsWith("desktop") || c.has("computerUse") || c.has("computer_use")
    val reasonRaw = c.bcuStr("reason", "handoffReason", "handoff_reason", "handoff", "status", "why")
    val reason = handoffReasonOf(reasonRaw)

    // 1) Sign-in / one-time-code handoff.
    val handoffType = type in BCU_HANDOFF_TYPES || (type.contains("handoff") && explicitComputer)
    if (handoffType || (reason != null && type in BCU_HANDOFF_TYPES)) {
        val resolvedReason = reason ?: "sign_in"
        val sid = c.bcuSessionId() ?: fallbackSessionId
        val messageAr = c.bcuStr("messageAr", "message_ar", "textAr", "text_ar", "bannerAr", "banner_ar")
            .ifBlank { "ناجي واقف. سجّل دخولك أو حط الرمز هون، وبعدين اضغط رجّع السيطرة." }
        val messageEn = c.bcuStr("messageEn", "message_en", "textEn", "text_en", "bannerEn", "banner_en")
            .ifBlank { "Naje is paused. Sign in or enter the code here, then tap Return control." }
        val id = c.bcuStr("id", "handoffId", "handoff_id", "eventId", "event_id")
            .ifBlank { "handoff_${resolvedReason}_${sid.orEmpty()}" }
        return BotComputerFeedEvent.Handoff(
            BotComputerHandoff(
                id = id,
                reason = resolvedReason,
                messageAr = sanitizeBotCopy(messageAr),
                messageEn = sanitizeBotCopy(messageEn),
                sessionId = sid,
            ),
        )
    }

    // 2) Screenshot / thumbnail cards in chat.
    val imageRaw = c.bcuStr(
        "imageBase64", "image_base64", "thumbnailBase64", "thumbnail_base64",
        "screenshotBase64", "screenshot_base64", "base64", "image",
        "imageUrl", "image_url", "url", "screenshotUrl", "screenshot_url",
        "thumbnailUrl", "thumbnail_url", "src",
    )
    val shotType = type in BCU_SHOT_TYPES ||
        (explicitComputer && (type.contains("screenshot") || type.contains("thumbnail") || type.contains("shot"))) ||
        (type.isBlank() && explicitComputer && imageRaw.isNotBlank())
    if (shotType) {
        val image = normalizeComputerImage(imageRaw) ?: return null
        val sid = c.bcuSessionId() ?: fallbackSessionId
        val captionAr = c.bcuStr("captionAr", "caption_ar", "messageAr", "message_ar", "titleAr", "title")
            .ifBlank { "لقطة من الكمبيوتر" }
        val captionEn = c.bcuStr("captionEn", "caption_en", "messageEn", "message_en", "titleEn", "title")
            .ifBlank { "Screenshot from the computer" }
        return BotComputerFeedEvent.Shot(
            BotComputerShot(
                id = c.bcuStr("id", "shotId", "shot_id", "eventId", "event_id")
                    .ifBlank { "shot_${image.hashCode()}" },
                image = image,
                captionAr = sanitizeBotCopy(captionAr),
                captionEn = sanitizeBotCopy(captionEn),
                sessionId = sid,
            ),
        )
    }

    // 3) Subagent / desktop task progress.
    val taskObj = c.optJSONObject("task")
    val tool = c.bcuStr("tool", "toolName", "tool_name", "currentTool", "current_tool", "subagent", "subagentKind")
    val haystack = listOf(
        type,
        tool,
        taskObj?.bcuStr("kind", "currentTool", "current_tool", "title", "source").orEmpty(),
        c.bcuStr("kind", "toolKind", "tool_kind", "agent"),
    ).joinToString(" ").lowercase()
    val computerish = haystack.contains("computer") || haystack.contains("browser") || haystack.contains("desktop")
    val progressType = type in BCU_PROGRESS_TYPES || type == "task.update"
    if (progressType && (computerish || type.startsWith("computer"))) {
        val textAr = c.bcuStr("textAr", "text_ar", "messageAr", "message_ar", "captionAr", "statusAr", "status_ar", "title")
            .ifBlank { taskObj?.bcuStr("statusLineAr", "currentStep", "current_step", "title").orEmpty() }
            .ifBlank { "عم يفحص الشاشة…" }
        val textEn = c.bcuStr("textEn", "text_en", "messageEn", "message_en", "captionEn", "statusEn", "status_en", "title")
            .ifBlank { taskObj?.bcuStr("statusLineEn", "currentStep", "current_step", "title").orEmpty() }
            .ifBlank { "Checking the screen…" }
        val rawStatus = c.bcuStr("status", "state").ifBlank { taskObj?.bcuStr("status", "state").orEmpty() }
            .ifBlank { "running" }
        val taskId = c.bcuStr("taskId", "task_id", "subagentId", "subagent_id")
            .ifBlank { taskObj?.bcuStr("id", "taskId", "task_id").orEmpty() }
            .takeIf { it.isNotBlank() && it != "null" }
        val canCancel = c.bcuBool("cancelable", "cancellable", "canCancel", "can_cancel")
            ?: (taskId != null && rawStatus.lowercase() !in setOf("done", "completed", "failed", "cancelled", "canceled"))
        return BotComputerFeedEvent.Progress(
            BotComputerProgress(
                id = c.bcuStr("id", "eventId", "event_id").ifBlank { "progress_${System.currentTimeMillis()}" },
                textAr = sanitizeBotCopy(textAr),
                textEn = sanitizeBotCopy(textEn),
                taskId = taskId,
                sessionId = c.bcuSessionId() ?: fallbackSessionId,
                canCancel = canCancel,
                status = rawStatus,
            ),
        )
    }

    // 4) Approval cards for risky browser/computer actions.
    val approvalType = type in BCU_APPROVAL_TYPES || type.contains("approval")
    if (approvalType) {
        val action = c.bcuStr("action", "intent", "summary", "tool", "toolName", "tool_name")
        val target = c.bcuStr("target", "site", "url", "destination")
        val kind = c.bcuStr("kind", "toolKind", "tool_kind")
        val looksBrowserAction = action.lowercase().let {
            it.contains("navigate") || it.contains("download") || it.contains("submit") || it.contains("payment") || it.contains("checkout")
        } && target.isNotBlank()
        val computerish = type.startsWith("computer") || isComputerToolName(tool) || isComputerToolName(action) ||
            kind.lowercase().contains("computer") || looksBrowserAction
        if (computerish) {
            val (defAr, defEn) = approvalReasonCopy(action, target)
            val reasonAr = c.bcuStr("reasonAr", "reason_ar", "reason", "messageAr", "message_ar", "detailsAr")
                .ifBlank { defAr }
            val reasonEn = c.bcuStr("reasonEn", "reason_en", "reason", "messageEn", "message_en", "detailsEn")
                .ifBlank { defEn }
            val approvalId = c.bcuStr("approvalId", "approval_id", "id", "approvalRef", "approval_ref")
                .takeIf { it.isNotBlank() && it != "null" }
            val id = c.bcuStr("id", "eventId", "event_id").ifBlank { approvalId ?: "apr_${System.currentTimeMillis()}" }
            return BotComputerFeedEvent.Approval(
                BotComputerApproval(
                    id = id,
                    approvalId = approvalId,
                    action = sanitizeBotCopy(action),
                    target = sanitizeBotCopy(target),
                    reasonAr = sanitizeBotCopy(reasonAr),
                    reasonEn = sanitizeBotCopy(reasonEn),
                    sessionId = c.bcuSessionId() ?: fallbackSessionId,
                    status = c.bcuStr("status", "state").ifBlank { "pending" },
                ),
            )
        }
    }

    return null
}

// ── Server-gated feed (shared by chat + desktop screen) ─────────────────────

/**
 * Pure per-message shot merge: dedupes by shot id (cheap — never compares the
 * multi-hundred-KB base64 payloads) and keeps only the newest
 * [BCU_MAX_SHOTS_PER_MSG] shots.
 */
internal fun mergeBotComputerShotsForMsg(
    current: List<BotComputerShot>,
    incoming: BotComputerShot,
): List<BotComputerShot> =
    (current.filterNot { it.id == incoming.id } + incoming).takeLast(BCU_MAX_SHOTS_PER_MSG)

object BotComputerUseFeed {
    var serverFlag by mutableStateOf<Boolean?>(null)
        private set

    var handoff by mutableStateOf<BotComputerHandoff?>(null)
        private set

    var screenProgress by mutableStateOf<BotComputerProgress?>(null)
        private set

    var screenApproval by mutableStateOf<BotComputerApproval?>(null)
        private set

    /** Timestamp of the automatic takeover attempt for the current handoff (0 = not attempted). */
    var handoffAutoAttemptedAt by mutableStateOf(0L)
        private set

    private val handoffByMsg = mutableStateMapOf<Long, BotComputerHandoff>()
    private val shotsByMsg = mutableStateMapOf<Long, List<BotComputerShot>>()
    private val progressByMsg = mutableStateMapOf<Long, BotComputerProgress>()
    private val approvalByMsg = mutableStateMapOf<Long, BotComputerApproval>()

    /**
     * True only when the server says computer-use is enabled. An explicit `NAJE_BOT_COMPUTER_USE`
     * value always wins; otherwise the `computerUse` flag from the status/config JSON is required.
     */
    val enabled: Boolean
        get() {
            BotFeatureFlags.flags["NAJE_BOT_COMPUTER_USE"]?.let { return it }
            BotFeatureFlags.flags["NAJE_BOT_COMPUTER_USE_UI"]?.let { return it }
            return serverFlag == true
        }

    fun observeServerFlag(value: Boolean?) {
        if (value != null) serverFlag = value
    }

    fun handoffFor(msgId: Long): BotComputerHandoff? = handoffByMsg[msgId]
    fun shotsFor(msgId: Long): List<BotComputerShot> = shotsByMsg[msgId].orEmpty()
    fun progressFor(msgId: Long): BotComputerProgress? = progressByMsg[msgId]
    fun approvalFor(msgId: Long): BotComputerApproval? = approvalByMsg[msgId]

    fun ingestChatEvent(json: JSONObject, msgId: Long?, fallbackSessionId: String? = null) {
        parseBotComputerFlag(json)?.let { observeServerFlag(it) }
        val event = parseBotComputerEvent(json, fallbackSessionId) ?: return
        apply(event, msgId?.takeIf { it > 0L })
    }

    fun ingestRaw(raw: String?) {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return
        ingestChatEvent(json, msgId = null)
    }

    fun ingestBotEvent(event: BotEvent) {
        when (event) {
            is BotEvent.Unknown -> ingestRaw(event.rawJson)
            is BotEvent.TaskUpdate -> {
                val t = event.task
                val hay = (t.kind + " " + t.currentTool + " " + t.title + " " + t.statusLineAr).lowercase()
                if (hay.contains("computer") || hay.contains("browser") || hay.contains("desktop")) {
                    val textAr = t.statusLineAr.ifBlank { t.currentStep }.ifBlank { t.title }.ifBlank { "عم يفحص الشاشة…" }
                    val textEn = t.statusLineEn.ifBlank { t.currentStep }.ifBlank { t.title }.ifBlank { Loc.en("Checking the screen…") }
                    screenProgress = BotComputerProgress(
                        id = "task_${t.id}_${t.updatedAt}",
                        textAr = sanitizeBotCopy(textAr),
                        textEn = sanitizeBotCopy(textEn),
                        taskId = t.id.takeIf { it.isNotBlank() },
                        canCancel = t.status.isActive,
                        status = t.status.wire.lowercase(),
                    )
                }
            }
            is BotEvent.ToolCall -> {
                if (isComputerToolName(event.toolName)) {
                    val textAr = event.intent.ifBlank { "عم يشتغل على الشاشة…" }
                    screenProgress = BotComputerProgress(
                        id = "tool_${event.callId}",
                        textAr = sanitizeBotCopy(textAr),
                        textEn = sanitizeBotCopy(textAr),
                        taskId = event.taskId,
                        canCancel = event.taskId != null,
                    )
                }
            }
            is BotEvent.ApprovalNeeded -> {
                val incoming = event.approval
                val tool = incoming?.toolName.orEmpty().ifBlank { event.toolName }
                if (isComputerToolName(tool) || incoming?.toolKind?.lowercase()?.contains("computer") == true) {
                    val (defAr, defEn) = approvalReasonCopy(event.action, incoming?.target.orEmpty())
                    screenApproval = BotComputerApproval(
                        id = event.eventId ?: event.approvalId.ifBlank { "apr_${System.currentTimeMillis()}" },
                        approvalId = event.approvalId.takeIf { it.isNotBlank() },
                        action = sanitizeBotCopy(event.action),
                        target = sanitizeBotCopy(incoming?.target.orEmpty()),
                        reasonAr = sanitizeBotCopy(incoming?.reasonAr?.ifBlank { defAr } ?: defAr),
                        reasonEn = sanitizeBotCopy(incoming?.reasonEn?.ifBlank { defEn } ?: defEn),
                        status = incoming?.status?.wire ?: "pending",
                    )
                }
            }
            else -> Unit
        }
    }

    private fun apply(event: BotComputerFeedEvent, msgId: Long?) {
        when (event) {
            is BotComputerFeedEvent.Handoff -> {
                handoff = event.value
                handoffAutoAttemptedAt = 0L
                if (msgId != null) handoffByMsg[msgId] = event.value
            }
            is BotComputerFeedEvent.Shot -> {
                if (msgId != null) {
                    shotsByMsg[msgId] = mergeBotComputerShotsForMsg(shotsByMsg[msgId].orEmpty(), event.value)
                    // Global cap: evict the oldest messages first so a long
                    // screenshot-heavy chat (or a missing conversationReset())
                    // cannot grow the cache without bound.
                    while (shotsByMsg.size > BCU_MAX_SHOT_MSGS) {
                        shotsByMsg.remove(shotsByMsg.keys.first())
                    }
                }
            }
            is BotComputerFeedEvent.Progress -> {
                screenProgress = event.value
                if (msgId != null) progressByMsg[msgId] = event.value
            }
            is BotComputerFeedEvent.Approval -> {
                screenApproval = event.value
                if (msgId != null) approvalByMsg[msgId] = event.value
            }
        }
    }

    fun markHandoffAutoAttempt() {
        handoffAutoAttemptedAt = System.currentTimeMillis()
    }

    fun clearHandoff(sessionId: String? = null) {
        val current = handoff
        val matches = sessionId == null || current == null || current.sessionId == null || current.sessionId == sessionId
        if (!matches) return
        handoff = null
        handoffAutoAttemptedAt = 0L
        handoffByMsg.clear()
    }

    fun clearScreenProgress(taskId: String? = null) {
        val current = screenProgress ?: return
        if (taskId == null || current.taskId == taskId) screenProgress = null
    }

    fun markScreenProgressCancelled(taskId: String? = null) {
        val current = screenProgress ?: return
        if (taskId != null && current.taskId != taskId) return
        screenProgress = current.copy(status = "cancelled", canCancel = false)
        if (current.taskId != null) {
            progressByMsg.entries.filter { it.value.taskId == current.taskId }.forEach { (id, p) ->
                progressByMsg[id] = p.copy(status = "cancelled", canCancel = false)
            }
        }
    }

    fun resolveApproval(approval: BotComputerApproval, status: String = "approved") {
        if (screenApproval?.id == approval.id) screenApproval = null
        val targetId = approval.approvalId
        approvalByMsg.entries
            .filter { (_, a) -> a.id == approval.id || (targetId != null && a.approvalId == targetId) }
            .forEach { (msgId, _) -> approvalByMsg[msgId] = approval.copy(status = status) }
    }

    fun conversationReset() {
        handoff = null
        handoffAutoAttemptedAt = 0L
        screenProgress = null
        screenApproval = null
        handoffByMsg.clear()
        shotsByMsg.clear()
        progressByMsg.clear()
        approvalByMsg.clear()
    }
}

// ── Chat transcript extras ─────────────────────────────────────────────────

/** One call from the chat bubble renders handoff, progress, screenshots & approval cards for that message. */
@Composable
fun BotComputerUseMessageExtras(msgId: Long) {
    if (!BotComputerUseFeed.enabled) return
    val handoff = BotComputerUseFeed.handoffFor(msgId)
    val progress = BotComputerUseFeed.progressFor(msgId)
    val shots = BotComputerUseFeed.shotsFor(msgId)
    val approval = BotComputerUseFeed.approvalFor(msgId)
    if (handoff == null && progress == null && shots.isEmpty() && approval == null) return

    Column(Modifier.fillMaxWidth()) {
        handoff?.let { BotComputerChatHandoffCard(it) }
        progress?.let { BotComputerProgressChatRow(it) }
        shots.forEach { BotComputerShotCard(it) }
        approval?.let { BotComputerApprovalChatCard(it) }
    }
}

@Composable
fun BotComputerChatHandoffCard(handoff: BotComputerHandoff, modifier: Modifier = Modifier) {
    val arrow = if (!Lang.rtl) Icons.AutoMirrored.Outlined.ArrowForward else Icons.AutoMirrored.Outlined.ArrowBack
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .najeGlass(radius = 16.dp, lift = 6.dp)
            .border(1.dp, W.amber.copy(alpha = 0.38f), RoundedCornerShape(16.dp))
            .then(
                if (handoff.sessionId != null) {
                    Modifier.clickable { NajeComputerDesktop.open(handoff.sessionId) }
                } else Modifier,
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(W.amber.copy(alpha = if (IsDark) 0.20f else 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.TouchApp, null, Modifier.size(17.dp), tint = W.amber700)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                bcu("ناجي واقف بانتظارك", "Naje is paused for you"),
                color = Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                handoff.message(!Lang.rtl),
                color = W.muted,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (handoff.sessionId != null) {
            Icon(arrow, null, Modifier.size(16.dp), tint = W.muted)
        }
    }
}

@Composable
fun BotComputerProgressChatRow(progress: BotComputerProgress, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var busy by remember(progress.id) { mutableStateOf(false) }
    var local by remember(progress.id) { mutableStateOf(progress) }
    // Same-id server updates (e.g. repeated `tool_<callId>` progress rows) must
    // refresh the card; without this the first text sticks forever.
    LaunchedEffect(progress) { if (progress != local) local = progress }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Glass.replyWellFill)
            .border(1.dp, Glass.replyWellEdge, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (local.isActive) {
            CircularProgressIndicator(color = W.live, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
        } else {
            Icon(LuMonitor, null, Modifier.size(14.dp), tint = if (local.status.contains("fail")) W.rose else W.emerald)
        }
        Text(
            local.text(!Lang.rtl),
            color = Ink,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (local.canCancel && local.isActive && local.taskId != null) {
            Text(
                text = if (busy) "…" else bcu("إلغاء", "Cancel"),
                color = W.rose,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !busy) {
                        busy = true
                        scope.launch {
                            when (val res = BotApi.cancelTask(local.taskId!!)) {
                                is BotApiResult.Success -> {
                                    local = local.copy(status = "cancelled", canCancel = false)
                                    BotComputerUseFeed.markScreenProgressCancelled(local.taskId)
                                }
                                is BotApiResult.ComingSoon -> {
                                    android.widget.Toast.makeText(ctx, Loc.pick(res.messageAr, res.messageEn), android.widget.Toast.LENGTH_SHORT).show()
                                }
                                is BotApiResult.Error -> {
                                    android.widget.Toast.makeText(ctx, res.error.message(!Lang.rtl), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            busy = false
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
fun BotComputerShotCard(shot: BotComputerShot, modifier: Modifier = Modifier) {
    var preview by remember(shot.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .padding(top = 10.dp)
            .widthIn(max = 232.dp)
            .najeGlass(radius = 14.dp, lift = 4.dp)
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (IsDark) Color(0xFF111318) else Color(0xFFEFF2F6))
                .clickable { preview = true },
        ) {
            AsyncImage(
                model = imageModel(shot.image),
                contentDescription = shot.caption(!Lang.rtl),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(LuCamera, null, Modifier.size(13.dp), tint = W.muted)
            Text(
                shot.caption(!Lang.rtl),
                color = Ink,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (shot.sessionId != null) {
                Icon(
                    LuMonitor,
                    contentDescription = bcu("افتح الكمبيوتر", "Open computer"),
                    tint = W.live,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { NajeComputerDesktop.open(shot.sessionId) },
                )
            }
        }
    }

    if (preview) {
        BotComputerShotPreview(shot) { preview = false }
    }
}

@Composable
private fun BotComputerShotPreview(shot: BotComputerShot, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable { onDismiss() },
        ) {
            AsyncImage(
                model = imageModel(shot.image),
                contentDescription = shot.caption(!Lang.rtl),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
            ) {
                Icon(Icons.Outlined.Close, bcu("إغلاق", "Close"), tint = Color.White)
            }
            Text(
                shot.caption(!Lang.rtl),
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun BotComputerApprovalChatCard(approval: BotComputerApproval, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var local by remember(approval.id) { mutableStateOf(approval) }
    var busy by remember(approval.id) { mutableStateOf(false) }
    // Same-id server updates (new reason/status for the same approval) must
    // refresh the card; without this a stale reason stays on screen.
    LaunchedEffect(approval) { if (approval != local) local = approval }

    fun decide(decision: BotApprovalDecision) {
        if (busy) return
        val id = local.approvalId
        if (id.isNullOrBlank()) {
            android.widget.Toast.makeText(
                ctx,
                bcu("قريباً — رد الموافقة من كمبيوتر ناجي.", "Coming soon — answer the approval from Naje Computer."),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
            return
        }
        busy = true
        scope.launch {
            when (val res = BotApi.decideApproval(id, decision)) {
                is BotApiResult.Success -> {
                    val status = if (decision == BotApprovalDecision.APPROVE) "approved" else "denied"
                    local = local.copy(status = status)
                    BotComputerUseFeed.resolveApproval(local, status)
                }
                is BotApiResult.ComingSoon -> {
                    android.widget.Toast.makeText(ctx, Loc.pick(res.messageAr, res.messageEn), android.widget.Toast.LENGTH_SHORT).show()
                }
                is BotApiResult.Error -> {
                    android.widget.Toast.makeText(ctx, res.error.message(!Lang.rtl), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            busy = false
        }
    }

    BotComputerApprovalCard(
        approval = local,
        modifier = modifier.padding(top = 10.dp),
        busy = busy,
        dark = false,
        onAllow = { decide(BotApprovalDecision.APPROVE) },
        onDeny = { decide(BotApprovalDecision.DENY) },
        onTakeControl = {
            val sid = local.sessionId
            if (sid != null) NajeComputerDesktop.open(sid) else NajeComputerDesktop.openWorkspace()
            scope.launch {
                local.sessionId?.let { BotApi.setComputerHeld(true, it) }
            }
        },
    )
}

// ── Presentational cards (shared light chat / dark desktop) ─────────────────

@Composable
fun BotComputerHandoffBanner(
    handoff: BotComputerHandoff,
    held: Boolean,
    busy: Boolean,
    onTakeControl: () -> Unit,
    onReturnControl: () -> Unit,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
) {
    val bg = if (dark) Color(0xEE16161A) else Glass.replyWellFill
    val border = if (dark) W.amber.copy(alpha = 0.55f) else W.amber.copy(alpha = 0.40f)
    val titleColor = if (dark) Color.White else Ink
    val bodyColor = if (dark) Color.White.copy(alpha = 0.78f) else W.muted

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.TouchApp, null, Modifier.size(17.dp), tint = W.amber)
            Text(
                if (handoff.isOneTimeCode) bcu("ناجي واقف — رمز الدخول", "Naje is paused — one-time code")
                else bcu("ناجي واقف — تسجيل الدخول", "Naje is paused — sign-in"),
                color = titleColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(handoff.message(!Lang.rtl), color = bodyColor, fontSize = 12.5.sp, lineHeight = 18.sp)
        Text(
            bcu(
                "اكتب كلمة السر أو الرمز على شاشة الكمبيوتر مباشرة — ما تبعتهم بالدردشة.",
                "Type the password or code directly on the computer screen — never paste them into chat.",
            ),
            color = if (dark) Color.White.copy(alpha = 0.55f) else W.muted.copy(alpha = 0.85f),
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (USER_DESKTOP_TAKEOVER_ENABLED || held) {
                BotComputerPillAction(
                    label = when {
                        busy -> "…"
                        held -> bcu("رجّع السيطرة", "Return control")
                        else -> bcu("تولَّ السيطرة", "Take control")
                    },
                    primary = true,
                    enabled = !busy,
                    dark = dark,
                    onClick = { if (held) onReturnControl() else onTakeControl() },
                )
            }
        }
    }
}

@Composable
fun BotComputerApprovalCard(
    approval: BotComputerApproval,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    dark: Boolean = false,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    onTakeControl: (() -> Unit)? = null,
) {
    val bg = if (dark) Color(0xEE16161A) else Glass.replyWellFill
    val border = if (dark) Color.White.copy(alpha = 0.16f) else Glass.replyWellEdge
    val titleColor = if (dark) Color.White else Ink
    val bodyColor = if (dark) Color.White.copy(alpha = 0.76f) else W.muted

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Shield, null, Modifier.size(17.dp), tint = W.amber)
            Text(
                bcu("إجراء على المتصفح", "Browser action"),
                color = titleColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (!approval.isPending) {
                Text(
                    if (approval.status.equals("approved", true)) bcu("تمت الموافقة", "Approved")
                    else bcu("مرفوض", "Denied"),
                    color = if (approval.status.equals("approved", true)) W.emerald else W.rose,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Text(approval.reason(!Lang.rtl), color = bodyColor, fontSize = 12.5.sp, lineHeight = 18.sp)
        if (approval.target.isNotBlank()) {
            Text(
                approval.target,
                color = if (dark) Color.White.copy(alpha = 0.60f) else W.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (approval.isPending) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                BotComputerPillAction(bcu("اسمح", "Allow"), primary = true, enabled = !busy, dark = dark, onClick = onAllow)
                BotComputerPillAction(bcu("ارفض", "Deny"), primary = false, enabled = !busy, dark = dark, onClick = onDeny)
                if (onTakeControl != null && USER_DESKTOP_TAKEOVER_ENABLED) {
                    BotComputerPillAction(
                        bcu("خلّيني أتحكم", "Let me control"),
                        primary = false,
                        enabled = !busy,
                        dark = dark,
                        onClick = onTakeControl,
                    )
                }
            }
        }
    }
}

@Composable
fun BotComputerProgressPill(progress: BotComputerProgress, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xD916161A))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (progress.isActive) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 1.6.dp, modifier = Modifier.size(12.dp))
        } else {
            Icon(LuCheck, null, Modifier.size(12.dp), tint = Color.White.copy(alpha = 0.9f))
        }
        Text(
            progress.text(!Lang.rtl),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BotComputerPillAction(
    label: String,
    primary: Boolean,
    enabled: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
) {
    val bg = when {
        !enabled -> if (dark) Color.White.copy(alpha = 0.12f) else W.zinc100
        primary -> if (dark) Color.White else W.ink
        else -> if (dark) Color.White.copy(alpha = 0.14f) else W.zinc100
    }
    val fg = when {
        !enabled -> if (dark) Color.White.copy(alpha = 0.45f) else W.muted
        primary -> if (dark) Color(0xFF121212) else W.inverse
        else -> if (dark) Color.White else Ink
    }
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
