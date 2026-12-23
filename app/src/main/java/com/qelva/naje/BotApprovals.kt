package com.qelva.naje

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Naje Bot Approval Cards (P08-03), Editable Draft Cards (P08-04), and Push-Notification
 * Pending Approval Deep-Link Navigation.
 *
 * - Glass style (`Modifier.najeGlass`), Arabic-first RTL with full `!Lang.rtl` toggle.
 * - Approval cards display full details (tool, kind, target, cost, parameters) with explicit
 *   «موافق» / «لا» actions posting to `POST /api/bot/approvals/:id`.
 * - Outgoing message draft cards let the user edit `to`, `subject`, and `body` directly;
 *   approving submits the edited draft payload so the edited version is what gets sent.
 * - Push notifications carry approval IDs / links parsed by [BotApprovalDeepLink] to open
 *   the exact pending approval immediately.
 * - All user-visible copy passes through [sanitizeBotCopy] so no model/vendor names appear.
 */

private fun ba(ar: String, en: String): String = Loc.pick(ar, en)

// ── Models (P08-03 / P08-04) ─────────────────────────────────────────────────

enum class BotApprovalStatus(val wire: String) {
    PENDING("pending"),
    APPROVED("approved"),
    DENIED("denied"),
    EXPIRED("expired"),
    /** Server sent a state we do not recognize (e.g. failed, executing, running). Fail closed: never actionable. */
    UNKNOWN("");

    val isPending: Boolean get() = this == PENDING

    /** Only an explicit pending state can still be acted on; everything else (incl. unknown) is resolved. */
    val isActionable: Boolean get() = this == PENDING

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        PENDING -> Loc.pick("بانتظار موافقتك", "Waiting for you", en)
        APPROVED -> Loc.pick("تمت الموافقة", "Approved", en)
        DENIED -> Loc.pick("تم الرفض", "Declined", en)
        EXPIRED -> Loc.pick("انتهت المهلة", "Expired", en)
        UNKNOWN -> Loc.pick("حالة غير معروفة", "Unknown status", en)
    }

    fun toneColor(): Color = when (this) {
        PENDING -> W.amber
        APPROVED -> W.emerald
        DENIED -> W.rose500
        EXPIRED -> Color(0xFF8B8B93)
        UNKNOWN -> Color(0xFF8B8B93)
    }

    companion object {
        fun fromWire(raw: String?): BotApprovalStatus {
            val norm = raw?.trim()?.lowercase()
            // Absent field: legacy pending-list payloads predate the status field; keep
            // previous behaviour. Any EXPLICIT but unrecognized state fails closed.
            if (norm.isNullOrEmpty()) return PENDING
            return when (norm) {
                "pending", "waiting", "waiting_approval", "open", "requested" -> PENDING
                "approved", "allow", "allowed", "accepted", "sent", "executed" -> APPROVED
                "denied", "deny", "rejected", "declined", "cancelled", "canceled" -> DENIED
                "expired", "timed_out", "timeout" -> EXPIRED
                else -> UNKNOWN
            }
        }
    }
}

enum class BotApprovalDecision(val wire: String) {
    APPROVE("approve"),
    DENY("deny"),
}

enum class BotApprovalFilter {
    PENDING,
    ALL,
    RESOLVED;

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        PENDING -> Loc.pick("بانتظارك", "Pending", en)
        ALL -> Loc.pick("الكل", "All", en)
        RESOLVED -> Loc.pick("مكتملة", "Resolved", en)
    }

    fun matches(req: BotApprovalRequest): Boolean = when (this) {
        PENDING -> req.status.isPending
        ALL -> true
        RESOLVED -> !req.status.isPending
    }
}

data class BotApprovalDetail(
    val key: String,
    val labelAr: String,
    val labelEn: String,
    val value: String,
) {
    fun label(en: Boolean = !Lang.rtl): String {
        val raw = Loc.pick(labelAr, labelEn, en)
        return sanitizeBotCopy(raw).ifBlank { key }
    }
}

/**
 * Editable outgoing message draft (P08-04).
 * When the user modifies `to`, `subject`, or `body` and approves, the edited draft is sent.
 */
data class BotMessageDraft(
    val channel: String = "email",
    val to: String = "",
    val subject: String = "",
    val body: String = "",
    val cc: String = "",
    val replyTo: String = "",
) {
    val supportsSubject: Boolean
        get() = channel.lowercase() in setOf("email", "mail", "gmail", "github", "ticket", "issue", "")

    fun channelLabel(en: Boolean = !Lang.rtl): String = when (channel.trim().lowercase()) {
        "email", "mail", "gmail" -> Loc.pick("بريد إلكتروني", "Email", en)
        "whatsapp", "wa" -> Loc.pick("واتساب", "WhatsApp", en)
        "telegram", "tg" -> Loc.pick("تيليجرام", "Telegram", en)
        "slack" -> "Slack"
        "github" -> "GitHub"
        "x", "twitter" -> "X"
        else -> sanitizeBotCopy(channel).ifBlank { Loc.pick("رسالة", "Message", en) }
    }

    fun hasEditsFrom(original: BotMessageDraft): Boolean =
        to.trim() != original.to.trim() ||
            subject.trim() != original.subject.trim() ||
            body.trim() != original.body.trim() ||
            cc.trim() != original.cc.trim()

    fun validate(): BotVaultValidation {
        val errAr = mutableListOf<String>()
        val errEn = mutableListOf<String>()
        if (to.trim().isEmpty()) {
            errAr += "اكتب المستلم قبل الإرسال."
            errEn += "Enter a recipient before sending."
        }
        if (body.trim().isEmpty()) {
            errAr += "نص الرسالة لا يمكن أن يكون فارغاً."
            errEn += "Message body cannot be empty."
        }
        return BotVaultValidation(valid = errAr.isEmpty(), errorsAr = errAr, errorsEn = errEn)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("channel", channel.ifBlank { "email" })
        put("to", to.trim())
        put("subject", subject.trim())
        put("body", body)
        if (cc.isNotBlank()) put("cc", cc.trim())
        if (replyTo.isNotBlank()) put("replyTo", replyTo.trim())
    }
}

data class BotApprovalRequest(
    val id: String,
    val botId: String = "",
    val botName: String = "",
    val taskId: String = "",
    val toolName: String = "",
    val toolKind: String = "external", // external | write
    val summaryAr: String = "",
    val summaryEn: String = "",
    val reasonAr: String = "",
    val reasonEn: String = "",
    val target: String = "",
    val costPoints: Double? = null,
    val details: List<BotApprovalDetail> = emptyList(),
    val draft: BotMessageDraft? = null,
    val status: BotApprovalStatus = BotApprovalStatus.PENDING,
    val createdAt: Long = 0L,
    val expiresAt: Long = 0L,
) {
    val isDraftApproval: Boolean get() = draft != null

    fun summary(en: Boolean = !Lang.rtl): String {
        val raw = Loc.pick(summaryAr, summaryEn, en)
        val clean = sanitizeBotCopy(raw)
        if (clean.isNotBlank()) return clean
        val tool = localizeBotToolName(toolName, en = en)
        return Loc.pick("مطلوب موافقة: $tool", "Approval needed: $tool", en)
    }

    fun reason(en: Boolean = !Lang.rtl): String {
        val raw = Loc.pick(reasonAr, reasonEn, en)
        return sanitizeBotCopy(raw)
    }

    fun kindLabel(en: Boolean = !Lang.rtl): String = when (toolKind.trim().lowercase()) {
        "write" -> Loc.pick("إجراء كتابة", "Write action", en)
        "external" -> Loc.pick("إجراء خارجي", "External action", en)
        else -> Loc.pick("إجراء حساس", "Protected action", en)
    }
}

// ── Parsing & Payload Builders ───────────────────────────────────────────────

private fun JSONObject.aStr(vararg keys: String): String {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optString(k).trim()
        if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return ""
}

private val DETAIL_LABELS_AR = mapOf(
    "tool" to "الأداة",
    "action" to "الإجراء",
    "target" to "الهدف",
    "site" to "الموقع",
    "url" to "الرابط",
    "channel" to "القناة",
    "to" to "المستلم",
    "recipient" to "المستلم",
    "subject" to "الموضوع",
    "command" to "الأمر",
    "cmd" to "الأمر",
    "path" to "المسار",
    "file" to "الملف",
    "repo" to "المستودع",
    "repository" to "المستودع",
    "issue" to "المشكلة",
    "event" to "الموعد",
    "date" to "التاريخ",
    "amount" to "المبلغ",
    "cost" to "التكلفة",
)

private val DETAIL_LABELS_EN = mapOf(
    "tool" to "Tool",
    "action" to "Action",
    "target" to "Target",
    "site" to "Site",
    "url" to "URL",
    "channel" to "Channel",
    "to" to "To",
    "recipient" to "Recipient",
    "subject" to "Subject",
    "command" to "Command",
    "cmd" to "Command",
    "path" to "Path",
    "file" to "File",
    "repo" to "Repository",
    "repository" to "Repository",
    "issue" to "Issue",
    "event" to "Event",
    "date" to "Date",
    "amount" to "Amount",
    "cost" to "Cost",
)

private val REDACTED_DETAIL_KEYS = setOf("password", "pass", "pwd", "otp", "token", "secret", "cvv", "pan", "cardnumber", "apikey", "api_key")

fun parseBotMessageDraft(json: JSONObject?): BotMessageDraft? {
    if (json == null) return null
    val to = sanitizeBotCopy(json.aStr("to", "recipient", "recipients", "target"))
    val subject = sanitizeBotCopy(json.aStr("subject", "title"))
    val body = sanitizeBotCopy(json.aStr("body", "text", "message", "content"))
    val channel = json.aStr("channel", "provider", "kind").ifBlank { "email" }
    if (to.isEmpty() && subject.isEmpty() && body.isEmpty()) return null
    return BotMessageDraft(
        channel = channel,
        to = to,
        subject = subject,
        body = body,
        cc = sanitizeBotCopy(json.aStr("cc")),
        replyTo = sanitizeBotCopy(json.aStr("replyTo", "reply_to")),
    )
}

private fun parseApprovalDetails(json: JSONObject): List<BotApprovalDetail> {
    val out = mutableListOf<BotApprovalDetail>()

    fun addEntry(rawKey: String, rawVal: Any?, labelAr: String = "", labelEn: String = "") {
        val normKey = rawKey.trim().lowercase()
        if (normKey.isEmpty() || normKey in REDACTED_DETAIL_KEYS) return
        val strVal = when (rawVal) {
            null, JSONObject.NULL -> ""
            is JSONArray -> (0 until rawVal.length()).mapNotNull { rawVal.optString(it).takeIf { s -> s.isNotBlank() } }.joinToString("، ")
            is JSONObject -> rawVal.toString()
            else -> rawVal.toString()
        }.trim()
        if (strVal.isEmpty()) return
        val cleanVal = sanitizeBotCopy(strVal)
        if (cleanVal.isEmpty()) return
        out += BotApprovalDetail(
            key = rawKey,
            labelAr = labelAr.ifBlank { DETAIL_LABELS_AR[normKey] ?: rawKey },
            labelEn = labelEn.ifBlank { DETAIL_LABELS_EN[normKey] ?: rawKey },
            value = cleanVal,
        )
    }

    val detailsArr = json.optJSONArray("details")
    if (detailsArr != null) {
        for (i in 0 until detailsArr.length()) {
            val item = detailsArr.optJSONObject(i) ?: continue
            addEntry(
                rawKey = item.aStr("key", "name").ifBlank { "detail_$i" },
                rawVal = item.opt("value"),
                labelAr = sanitizeBotCopy(item.aStr("labelAr", "label_ar", "label")),
                labelEn = sanitizeBotCopy(item.aStr("labelEn", "label_en", "label")),
            )
        }
    }

    val detailsObj = json.optJSONObject("details")
        ?: json.optJSONObject("args")
        ?: json.optJSONObject("params")
        ?: json.optJSONObject("arguments")
        ?: json.optJSONObject("payload")
    if (detailsObj != null) {
        val keys = detailsObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            addEntry(k, detailsObj.opt(k))
        }
    }

    return out
}

fun parseBotApprovalRequest(
    json: JSONObject,
    fallbackBotId: String? = null,
    fallbackTaskId: String? = null,
): BotApprovalRequest? {
    val id = json.aStr("approvalId", "approval_id", "id", "_id")
    if (id.isEmpty()) return null
    val draftObj = json.optJSONObject("draft")
        ?: json.optJSONObject("messageDraft")
        ?: json.optJSONObject("outgoingMessage")
        ?: json.takeIf { it.has("to") && (it.has("body") || it.has("subject")) }
    val draft = parseBotMessageDraft(draftObj)
    val costRaw = when {
        json.has("costPoints") && !json.isNull("costPoints") -> json.optDouble("costPoints", Double.NaN)
        json.has("cost") && !json.isNull("cost") -> json.optDouble("cost", Double.NaN)
        json.has("estimatedPoints") && !json.isNull("estimatedPoints") -> json.optDouble("estimatedPoints", Double.NaN)
        else -> Double.NaN
    }.takeIf { !it.isNaN() && it >= 0.0 }

    return BotApprovalRequest(
        id = id,
        botId = json.aStr("botId", "bot_id").ifBlank { fallbackBotId.orEmpty() },
        botName = sanitizeBotCopy(json.aStr("botName", "bot_name")),
        taskId = json.aStr("taskId", "task_id").ifBlank { fallbackTaskId.orEmpty() },
        toolName = json.aStr("toolName", "tool", "action"),
        toolKind = json.aStr("toolKind", "kind").ifBlank { "external" },
        summaryAr = sanitizeBotCopy(json.aStr("summaryAr", "summary_ar", "summary", "titleAr", "title", "intent")),
        summaryEn = sanitizeBotCopy(json.aStr("summaryEn", "summary_en", "summary", "titleEn", "title", "intent")),
        reasonAr = sanitizeBotCopy(json.aStr("reasonAr", "reason_ar", "reason", "messageAr", "description")),
        reasonEn = sanitizeBotCopy(json.aStr("reasonEn", "reason_en", "reason", "messageEn", "description")),
        target = sanitizeBotCopy(json.aStr("target", "site", "destination", "recipient").ifBlank { draft?.to.orEmpty() }),
        costPoints = costRaw,
        details = parseApprovalDetails(json),
        draft = draft,
        status = BotApprovalStatus.fromWire(json.aStr("status", "state")),
        createdAt = json.optLong("createdAt", json.optLong("created_at", System.currentTimeMillis())),
        expiresAt = json.optLong("expiresAt", json.optLong("expires_at", 0L)),
    )
}

fun parseBotApprovalList(json: JSONObject): List<BotApprovalRequest> {
    val arr: JSONArray = json.optJSONArray("approvals")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("pending")
        ?: json.optJSONArray("data")
        ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { parseBotApprovalRequest(it) }?.let { add(it) }
        }
    }
}

/**
 * Stable idempotency key for one approval decision (`approval:<id>:<decision>`), reused
 * across the 401 token-refresh retry so a safe user retry cannot double-execute the action.
 */
internal fun botApprovalIdempotencyKey(approvalId: String, decision: BotApprovalDecision): String =
    "approval:${approvalId.trim()}:${decision.wire}"

fun buildBotApprovalDecisionPayload(
    decision: BotApprovalDecision,
    editedDraft: BotMessageDraft? = null,
): JSONObject = JSONObject().apply {
    put("decision", decision.wire)
    put("approved", decision == BotApprovalDecision.APPROVE)
    if (decision == BotApprovalDecision.APPROVE && editedDraft != null) {
        val draftJson = editedDraft.toJson()
        put("draft", draftJson)
        // Also provide top-level convenience fields in case the server reads flat edited draft keys.
        put("editedDraft", draftJson)
        put("to", editedDraft.to.trim())
        put("subject", editedDraft.subject.trim())
        put("body", editedDraft.body)
    }
}

fun upsertBotApproval(
    current: List<BotApprovalRequest>,
    incoming: BotApprovalRequest,
): List<BotApprovalRequest> {
    val idx = current.indexOfFirst { it.id == incoming.id }
    return if (idx < 0) listOf(incoming) + current
    else current.toMutableList().also { it[idx] = incoming }
}

fun filterBotApprovals(
    approvals: List<BotApprovalRequest>,
    filter: BotApprovalFilter,
    highlightApprovalId: String? = null,
): List<BotApprovalRequest> = approvals
    .filter { filter.matches(it) || (highlightApprovalId != null && it.id == highlightApprovalId) }
    .sortedWith(
        compareByDescending<BotApprovalRequest> { highlightApprovalId != null && it.id == highlightApprovalId }
            .thenByDescending { it.status.isPending }
            .thenByDescending { it.createdAt },
    )

fun countPendingBotApprovals(approvals: List<BotApprovalRequest>): Int =
    approvals.count { it.status.isPending }

fun sampleBotApprovals(): List<BotApprovalRequest> {
    val now = System.currentTimeMillis()
    return listOf(
        BotApprovalRequest(
            id = "apr_demo_draft_1",
            botId = "bot_demo",
            botName = "مدير المبيعات",
            taskId = "bt_demo_email",
            toolName = "mail.send",
            toolKind = "external",
            summaryAr = "إرسال مسودة بريد إلكتروني للعميل",
            summaryEn = "Send email draft to client",
            reasonAr = "يمكنك مراجعة وتعديل المستلم والموضوع والنص قبل الإرسال.",
            reasonEn = Loc.en("Review and edit the recipient, subject, and message body before sending."),
            target = "client@example.com",
            costPoints = 0.0,
            details = listOf(
                BotApprovalDetail("channel", "القناة", "Channel", "بريد إلكتروني"),
                BotApprovalDetail("action", "الإجراء", "Action", "إرسال رسالة صادرة"),
            ),
            draft = BotMessageDraft(
                channel = "email",
                to = "client@example.com",
                subject = "عرض السعر المحدّث للربع الرابع",
                body = "مرحباً،\nأرفقنا لك عرض السعر المحدّث حسب اتفاقنا اليوم. يسعدنا تواصلك لأي استفسار.\nتحياتي.",
            ),
            status = BotApprovalStatus.PENDING,
            createdAt = now - 2 * 60_000L,
        ),
        BotApprovalRequest(
            id = "apr_demo_action_2",
            botId = "bot_demo",
            botName = "مساعد العمليات",
            taskId = "bt_demo_gh",
            toolName = "github.comment",
            toolKind = "write",
            summaryAr = "نشر تعليق على طلب دمج في GitHub",
            summaryEn = "Post comment on GitHub pull request",
            reasonAr = "أداة خارجية تقوم بالكتابة على مستودع خارجي وتحتاج موافقتك.",
            reasonEn = "External write action requires your explicit approval before execution.",
            target = "org/app#142",
            costPoints = 1.5,
            details = listOf(
                BotApprovalDetail("repo", "المستودع", "Repository", "org/app"),
                BotApprovalDetail("issue", "الرقم", "PR / Issue", "#142"),
                BotApprovalDetail("action", "المحتوى", "Comment", "تم التحقق من الاختبارات وجاهز للمراجعة."),
            ),
            status = BotApprovalStatus.PENDING,
            createdAt = now - 8 * 60_000L,
        ),
    )
}

// ── Push Notification & Deep Link Routing (Item 4) ───────────────────────────

data class BotPendingApprovalNav(
    val approvalId: String,
    val botId: String? = null,
    val taskId: String? = null,
    val fromPush: Boolean = true,
)

/**
 * Parses approval push-notification extras & deep links so tapping an approval push opens
 * the exact pending approval card immediately.
 */
object BotApprovalDeepLink {
    const val EXTRA_APPROVAL_ID = "naje_approval_id"
    const val EXTRA_BOT_ID = "naje_bot_id"
    const val EXTRA_TASK_ID = "naje_task_id"

    val pending = mutableStateOf<BotPendingApprovalNav?>(null)

    private val APPROVAL_KINDS = setOf(
        "approval",
        "approval_needed",
        "bot_approval",
        "draft_approval",
        "pending_approval",
    )

    fun isApprovalNotification(kind: String?, link: String?, approvalId: String?): Boolean {
        if (!approvalId.isNullOrBlank()) return true
        if (kind?.trim()?.lowercase() in APPROVAL_KINDS) return true
        return parseLink(link) != null
    }

    fun buildLink(approvalId: String, botId: String? = null, taskId: String? = null): String {
        val cleanId = approvalId.trim()
        val params = buildList {
            botId?.trim()?.takeIf { it.isNotEmpty() }?.let { add("botId=${Uri.encode(it)}") }
            taskId?.trim()?.takeIf { it.isNotEmpty() }?.let { add("taskId=${Uri.encode(it)}") }
        }
        val base = "naje://bot/approvals/${Uri.encode(cleanId)}"
        return if (params.isEmpty()) base else "$base?${params.joinToString("&")}"
    }

    fun parseLink(rawLink: String?): BotPendingApprovalNav? {
        val link = rawLink?.trim().orEmpty()
        if (link.isEmpty()) return null
        val uri = runCatching {
            Uri.parse(if (link.startsWith("/")) "https://naje.local$link" else link)
        }.getOrNull() ?: return null
        // Non-hierarchical uris (naje:bot, mailto:, tel:) throw on getQueryParameter — never an approval link.
        if (!uri.isHierarchical) return null

        val botId = uri.getQueryParameter("botId")?.takeIf { it.isNotBlank() }
            ?: uri.getQueryParameter("bot_id")?.takeIf { it.isNotBlank() }
        val taskId = uri.getQueryParameter("taskId")?.takeIf { it.isNotBlank() }
            ?: uri.getQueryParameter("task_id")?.takeIf { it.isNotBlank() }

        // Query param form: ?approvalId=apr_123 or ?approval_id=apr_123
        val qApproval = uri.getQueryParameter("approvalId")?.takeIf { it.isNotBlank() }
            ?: uri.getQueryParameter("approval_id")?.takeIf { it.isNotBlank() }
            ?: uri.getQueryParameter("approval")?.takeIf { it.isNotBlank() }
        if (qApproval != null) {
            return BotPendingApprovalNav(approvalId = qApproval, botId = botId, taskId = taskId, fromPush = true)
        }

        // Path form: naje://bot/approvals/<id>, /bot/approvals/<id>, /api/bot/approvals/<id>, /approvals/<id>
        val segments = buildList {
            uri.host?.takeIf { it.equals("bot", ignoreCase = true) || it.equals("approvals", ignoreCase = true) }?.let { add(it) }
            addAll(uri.pathSegments.orEmpty())
        }
        val idx = segments.indexOfFirst { it.equals("approvals", ignoreCase = true) || it.equals("approval", ignoreCase = true) }
        if (idx >= 0) {
            val nextId = segments.getOrNull(idx + 1)?.trim().orEmpty()
            if (nextId.isNotEmpty()) {
                return BotPendingApprovalNav(approvalId = nextId, botId = botId, taskId = taskId, fromPush = true)
            }
            // Path pointed to /bot/approvals with no specific id — open the pending list.
            return BotPendingApprovalNav(approvalId = "", botId = botId, taskId = taskId, fromPush = true)
        }
        return null
    }

    fun parseIntent(intent: Intent?): BotPendingApprovalNav? {
        if (intent == null) return null
        val directId = intent.getStringExtra(EXTRA_APPROVAL_ID)?.trim()?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra("approvalId")?.trim()?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra("approval_id")?.trim()?.takeIf { it.isNotEmpty() }
        val botId = intent.getStringExtra(EXTRA_BOT_ID)?.trim()?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra("botId")?.trim()?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra("bot_id")?.trim()?.takeIf { it.isNotEmpty() }
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)?.trim()?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra("taskId")?.trim()?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra("task_id")?.trim()?.takeIf { it.isNotEmpty() }

        if (directId != null) {
            return BotPendingApprovalNav(approvalId = directId, botId = botId, taskId = taskId, fromPush = true)
        }

        val candidates = listOfNotNull(
            intent.getStringExtra("naje_link"),
            intent.getStringExtra("link"),
            intent.getStringExtra("url"),
            intent.dataString,
        )
        for (c in candidates) {
            parseLink(c)?.let { parsed ->
                return parsed.copy(
                    botId = parsed.botId ?: botId,
                    taskId = parsed.taskId ?: taskId,
                )
            }
        }

        val kind = intent.getStringExtra("kind") ?: intent.getStringExtra("type")
        if (kind?.trim()?.lowercase() in APPROVAL_KINDS) {
            return BotPendingApprovalNav(approvalId = "", botId = botId, taskId = taskId, fromPush = true)
        }
        return null
    }
}

// ── Pending Count Badge State ────────────────────────────────────────────────

object BotApprovalBadge {
    private const val STALE_MS = 30_000L

    var pendingCount by mutableStateOf(0)
        private set

    @Volatile private var updatedAtMs: Long = 0L

    fun update(approvals: List<BotApprovalRequest>) {
        pendingCount = countPendingBotApprovals(approvals)
        updatedAtMs = System.currentTimeMillis()
    }

    suspend fun refreshIfStale() {
        if (System.currentTimeMillis() - updatedAtMs < STALE_MS) return
        updatedAtMs = System.currentTimeMillis()
        val res = BotApi.listApprovals(status = "pending")
        if (res is BotApiResult.Success) update(res.data)
    }
}

// ── Entry Banner ─────────────────────────────────────────────────────────────

@Composable
fun BotApprovalsEntryBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    LaunchedEffect(preview) {
        if (preview) BotApprovalBadge.update(sampleBotApprovals())
        else runCatching { BotApprovalBadge.refreshIfStale() }
    }
    val pendingCount = BotApprovalBadge.pendingCount
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 4.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bot_approvals_entry_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.amber.copy(alpha = if (IsDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.FactCheck, contentDescription = null, tint = W.amber, modifier = Modifier.size(18.dp))
            }
            if (pendingCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(W.amber)
                        .testTag("bot_approvals_pending_dot"),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ba("الموافقات والمسودات", "Approvals & drafts"),
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (pendingCount > 0) {
                    ba("$pendingCount بانتظار موافقتك قبل التنفيذ", "$pendingCount waiting for your approval")
                } else {
                    ba("مراجعة الإجراءات الخارجية وتعديل المسودات", "Review external actions & edit outgoing drafts")
                },
                color = if (pendingCount > 0) W.amber else W.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (!Lang.rtl) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
            contentDescription = null,
            tint = W.muted,
            modifier = Modifier.size(18.dp),
        )
    }
}

// ── Editable Draft Card (P08-04) ─────────────────────────────────────────────

/**
 * Editable outgoing message draft card (`to`, `subject`, `body`).
 * The edited version is passed to [onApproveDraft] when the user taps «موافق» so the
 * server sends the user's edited text.
 */
@Composable
fun BotDraftCard(
    draft: BotMessageDraft,
    modifier: Modifier = Modifier,
    approvalId: String = "draft",
    enabled: Boolean = true,
    busy: Boolean = false,
    showActions: Boolean = true,
    onApproveDraft: (BotMessageDraft) -> Unit = {},
    onDeny: () -> Unit = {},
) {
    var to by remember(approvalId, draft) { mutableStateOf(draft.to) }
    var subject by remember(approvalId, draft) { mutableStateOf(draft.subject) }
    var body by remember(approvalId, draft) { mutableStateOf(draft.body) }
    var validationError by remember(approvalId, draft) { mutableStateOf<String?>(null) }

    val currentDraft = remember(to, subject, body, draft) {
        draft.copy(to = to, subject = subject, body = body)
    }
    val isEdited = remember(currentDraft, draft) { currentDraft.hasEditsFrom(draft) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 4.dp, variant = NajeGlassVariant.WELL)
            .padding(12.dp)
            .testTag("bot_draft_card_$approvalId"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Channel + edited status row
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(W.live.copy(alpha = if (IsDark) 0.18f else 0.10f))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Outlined.EditNote, contentDescription = null, tint = W.live, modifier = Modifier.size(13.dp))
                Text(
                    text = ba("مسودة · ${draft.channelLabel(false)}", "Draft · ${draft.channelLabel(true)}"),
                    color = W.live,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.weight(1f))
            if (isEdited) {
                Text(
                    text = ba("معدّلة", "Edited"),
                    color = W.amber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("bot_draft_edited_badge_$approvalId"),
                )
                if (enabled && !busy) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ba("استعادة", "Reset"),
                        color = W.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable {
                                to = draft.to
                                subject = draft.subject
                                body = draft.body
                                validationError = null
                            }
                            .testTag("bot_draft_reset_$approvalId"),
                    )
                }
            }
        }

        // Recipient (`to`)
        OutlinedTextField(
            value = to,
            onValueChange = { to = it; validationError = null },
            modifier = Modifier.fillMaxWidth().testTag("bot_draft_to_$approvalId"),
            enabled = enabled && !busy,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            label = { Text(ba("إلى (المستلم)", "To")) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                disabledContainerColor = W.groupedCard,
                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
            ),
        )

        // Subject (`subject`)
        if (draft.supportsSubject || subject.isNotBlank()) {
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it; validationError = null },
                modifier = Modifier.fillMaxWidth().testTag("bot_draft_subject_$approvalId"),
                enabled = enabled && !busy,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                label = { Text(ba("الموضوع", "Subject")) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                    disabledContainerColor = W.groupedCard,
                    focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                ),
            )
        }

        // Body (`body`)
        OutlinedTextField(
            value = body,
            onValueChange = { body = it; validationError = null },
            modifier = Modifier.fillMaxWidth().testTag("bot_draft_body_$approvalId"),
            enabled = enabled && !busy,
            minLines = 3,
            maxLines = 8,
            shape = RoundedCornerShape(12.dp),
            label = { Text(ba("نص الرسالة", "Body")) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                disabledContainerColor = W.groupedCard,
                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
            ),
        )

        if (!validationError.isNullOrBlank()) {
            Text(validationError!!, color = W.rose, fontSize = 12.sp, modifier = Modifier.testTag("bot_draft_error_$approvalId"))
        }

        if (showActions && enabled) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDeny,
                    enabled = !busy,
                    modifier = Modifier.weight(0.9f).height(44.dp).testTag("bot_approval_deny_$approvalId"),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(ba("لا", "No"), color = W.rose, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        val v = currentDraft.validate()
                        if (!v.valid) {
                            validationError = Loc.pick(v.errorsAr.firstOrNull() ?: "", v.errorsEn.firstOrNull() ?: "").ifBlank { null }
                            return@Button
                        }
                        onApproveDraft(currentDraft)
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1.3f).height(44.dp).testTag("bot_approval_approve_$approvalId"),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = W.inverse)
                    } else {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isEdited) ba("موافق وإرسال المعدّل", "Approve & send edited")
                            else ba("موافق وإرسال", "Approve & send"),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

// ── Approval Card with Full Details (P08-03) ─────────────────────────────────

@Composable
fun BotApprovalCard(
    approval: BotApprovalRequest,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    busy: Boolean = false,
    onApprove: (BotMessageDraft?) -> Unit = {},
    onDeny: () -> Unit = {},
) {
    val statusTone = approval.status.toneColor()
    val borderColor = when {
        highlighted -> W.amber
        approval.status.isPending -> W.amber.copy(alpha = 0.40f)
        else -> Glass.edge
    }
    var detailsExpanded by remember(approval.id) { mutableStateOf(approval.status.isPending || highlighted) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = if (highlighted) 10.dp else 6.dp)
            .border(if (highlighted) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("bot_approval_card_${approval.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header: icon + summary + status badge
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(statusTone.copy(alpha = if (IsDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (approval.isDraftApproval) Icons.Outlined.MailOutline else Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = statusTone,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = approval.summary(!Lang.rtl),
                    color = Ink,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaLine = buildList {
                    if (approval.botName.isNotBlank()) add(approval.botName)
                    if (approval.toolName.isNotBlank()) add(localizeBotToolName(approval.toolName, !Lang.rtl))
                }.joinToString(" · ")
                if (metaLine.isNotBlank()) {
                    Text(metaLine, color = W.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(
                text = approval.status.label(!Lang.rtl),
                color = statusTone,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(statusTone.copy(alpha = if (IsDark) 0.18f else 0.10f))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
                    .testTag("bot_approval_status_${approval.id}"),
            )
        }

        // Metadata pills: kind, target, cost
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ApprovalMetaChip(icon = Icons.Outlined.Security, text = approval.kindLabel(!Lang.rtl))
            if (approval.target.isNotBlank()) {
                ApprovalMetaChip(icon = Icons.Outlined.AlternateEmail, text = approval.target)
            }
            approval.costPoints?.let { pts ->
                val fmt = if (pts % 1.0 == 0.0) pts.toInt().toString() else "%.1f".format(pts)
                val costText = if (pts <= 0.0) ba("بدون نقاط إضافية", "No extra points")
                else ba("التكلفة: $fmt نقطة", "Cost: $fmt pts")
                ApprovalMetaChip(icon = Icons.Outlined.Toll, text = costText)
            }
        }

        val reason = approval.reason(!Lang.rtl)
        if (reason.isNotBlank()) {
            Text(text = reason, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
        }

        // Full details section (always inspectable before approving)
        if (approval.details.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.zinc100)
                    .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("bot_approval_details_${approval.id}"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { detailsExpanded = !detailsExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = ba("التفاصيل الكاملة (${approval.details.size})", "Full details (${approval.details.size})"),
                        color = Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = if (detailsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = W.muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (detailsExpanded) {
                    approval.details.forEach { d ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "${d.label(!Lang.rtl)}:",
                                color = W.muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.widthIn(min = 72.dp, max = 110.dp),
                            )
                            Text(
                                text = d.value,
                                color = Ink,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Draft editor card (P08-04) OR standard موافق / لا actions (P08-03)
        if (approval.draft != null) {
            BotDraftCard(
                draft = approval.draft,
                approvalId = approval.id,
                enabled = approval.status.isActionable,
                busy = busy,
                showActions = approval.status.isActionable,
                onApproveDraft = { edited -> onApprove(edited) },
                onDeny = onDeny,
            )
        } else if (approval.status.isActionable) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDeny,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).height(44.dp).testTag("bot_approval_deny_${approval.id}"),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = W.rose, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(ba("لا", "No"), color = W.rose, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onApprove(null) },
                    enabled = !busy,
                    modifier = Modifier.weight(1.2f).height(44.dp).testTag("bot_approval_approve_${approval.id}"),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = W.inverse)
                    } else {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(ba("موافق", "Approve"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApprovalMetaChip(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (IsDark) Color(0x16FFFFFF) else Color(0xCCF4F5F8))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = W.muted, modifier = Modifier.size(12.dp))
        Text(text = text, color = Ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ── Approvals Screen Sheet & Pure Content ────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotApprovalsScreenSheet(
    preview: Boolean = false,
    botId: String? = null,
    highlightApprovalId: String? = null,
    fromPush: Boolean = false,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var approvals by remember { mutableStateOf(if (preview) sampleBotApprovals() else emptyList()) }
    var filter by remember { mutableStateOf(BotApprovalFilter.PENDING) }
    var loading by remember { mutableStateOf(!preview) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun load() {
        if (preview) return
        scope.launch {
            loading = true
            bannerError = null
            val targetId = highlightApprovalId?.trim()?.takeIf { it.isNotEmpty() }
            var listLoaded = false

            when (val res = BotApi.listApprovals(botId = botId)) {
                is BotApiResult.Success -> {
                    comingSoon = false
                    approvals = res.data
                    BotApprovalBadge.update(res.data)
                    listLoaded = true
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = true
                    comingSoonMsg = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    bannerError = res.error
                }
            }

            if (targetId != null && approvals.none { it.id == targetId }) {
                when (val single = BotApi.getApproval(targetId)) {
                    is BotApiResult.Success -> {
                        comingSoon = false
                        bannerError = null
                        approvals = upsertBotApproval(approvals, single.data)
                        BotApprovalBadge.update(approvals)
                    }
                    is BotApiResult.ComingSoon -> {
                        if (!listLoaded) {
                            comingSoon = true
                            comingSoonMsg = single.messageAr to single.messageEn
                        }
                    }
                    is BotApiResult.Error -> {
                        if (!listLoaded) bannerError = single.error
                    }
                }
            }
            loading = false
        }
    }

    LaunchedEffect(botId, highlightApprovalId, preview) {
        if (!preview) load()
    }

    fun submitDecision(approval: BotApprovalRequest, decision: BotApprovalDecision, editedDraft: BotMessageDraft?) {
        if (approval.id in busyIds) return
        if (preview) {
            val nextStatus = if (decision == BotApprovalDecision.APPROVE) BotApprovalStatus.APPROVED else BotApprovalStatus.DENIED
            approvals = upsertBotApproval(approvals, approval.copy(status = nextStatus, draft = editedDraft ?: approval.draft))
            BotApprovalBadge.update(approvals)
            return
        }
        busyIds = busyIds + approval.id
        bannerError = null
        scope.launch {
            when (val res = BotApi.decideApproval(approval.id, decision, editedDraft)) {
                is BotApiResult.Success -> {
                    // Only the server-confirmed approval replaces local state: decideApproval
                    // never returns Success(null), so reaching here means the decision was recorded.
                    approvals = upsertBotApproval(approvals, res.data)
                    BotApprovalBadge.update(approvals)
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = true
                    comingSoonMsg = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    bannerError = res.error
                }
            }
            busyIds = busyIds - approval.id
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ba("الموافقات والمسودات", "Approvals & drafts"),
                        color = Ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (fromPush) ba("فُتحت مباشرة من الإشعار لمراجعتك", "Opened directly from notification for your review")
                        else ba("لا يُرسل المساعد أي إجراء خارجي قبل موافقتك", "The assistant never executes external actions without your approval"),
                        color = W.muted,
                        fontSize = 12.sp,
                    )
                }
                IconButton(onClick = { load() }, enabled = !loading && !preview, modifier = Modifier.floatingCircle()) {
                    Icon(Icons.Outlined.Refresh, contentDescription = ba("تحديث", "Refresh"), tint = Ink)
                }
            }

            BotApprovalsContent(
                approvals = approvals,
                filter = filter,
                highlightApprovalId = highlightApprovalId,
                loading = loading,
                comingSoon = comingSoon,
                comingSoonMsg = comingSoonMsg,
                bannerError = bannerError,
                busyIds = busyIds,
                onFilterChange = { filter = it },
                onApprove = { req, draft -> submitDecision(req, BotApprovalDecision.APPROVE, draft) },
                onDeny = { req -> submitDecision(req, BotApprovalDecision.DENY, null) },
            )
        }
    }
}

@Composable
fun BotApprovalsContent(
    approvals: List<BotApprovalRequest>,
    filter: BotApprovalFilter,
    highlightApprovalId: String? = null,
    loading: Boolean = false,
    comingSoon: Boolean = false,
    comingSoonMsg: Pair<String, String>? = null,
    bannerError: BotArabicError? = null,
    busyIds: Set<String> = emptySet(),
    onFilterChange: (BotApprovalFilter) -> Unit = {},
    onApprove: (BotApprovalRequest, BotMessageDraft?) -> Unit = { _, _ -> },
    onDeny: (BotApprovalRequest) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val filtered = remember(approvals, filter, highlightApprovalId) {
        filterBotApprovals(approvals, filter, highlightApprovalId)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (loading && approvals.isEmpty() && !comingSoon) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        if (!comingSoon) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BotApprovalFilter.entries.forEach { f ->
                    val count = approvals.count { f.matches(it) }
                    val accent = when (f) {
                        BotApprovalFilter.PENDING -> W.amber
                        BotApprovalFilter.ALL -> W.live
                        BotApprovalFilter.RESOLVED -> W.emerald
                    }
                    BotFilterPill(
                        label = "${f.label(!Lang.rtl)} ($count)",
                        selected = filter == f,
                        accent = accent,
                        onClick = { onFilterChange(f) },
                    )
                }
            }
        }

        bannerError?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(err.message(!Lang.rtl), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(err.nextStep(!Lang.rtl), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }

        when {
            comingSoon -> {
                BotComingSoonCard(
                    messageAr = comingSoonMsg?.first ?: "موافقات ومسودات مساعدك قريباً على حسابك.",
                    messageEn = comingSoonMsg?.second ?: Loc.en("Your Assistant approvals & drafts are coming soon."),
                )
            }
            !loading && filtered.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 18.dp, lift = 6.dp)
                        .padding(20.dp)
                        .testTag("bot_approvals_empty"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null, tint = W.emerald, modifier = Modifier.size(28.dp))
                    Text(
                        text = ba("لا توجد موافقات معلّقة حالياً", "No pending approvals right now"),
                        color = Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = ba("عندما يحتاج المساعد موافقتك على إجراء خارجي أو مسودة رسالة ستظهر هنا فوراً.", "Whenever the assistant needs approval for an external action or outgoing draft, it will appear here."),
                        color = W.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                filtered.forEach { req ->
                    key(req.id) {
                        BotApprovalCard(
                            approval = req,
                            highlighted = !highlightApprovalId.isNullOrBlank() && req.id == highlightApprovalId,
                            busy = req.id in busyIds,
                            onApprove = { draft -> onApprove(req, draft) },
                            onDeny = { onDeny(req) },
                        )
                    }
                }
            }
        }
    }
}
