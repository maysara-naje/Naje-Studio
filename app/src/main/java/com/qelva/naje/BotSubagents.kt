package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

/**
 * Parallel subagent progress cards & paged «شو صار» transcript viewer (P03-06, P03-11).
 *
 * - Supports up to 3 concurrent subagents running in parallel with live Arabic status lines,
 *   progress indicators, budget/partial-result hints, and bounded ≤5s cancel flow.
 * - Opens a glass-styled RTL «شو صار» ModalBottomSheet displaying paged subagent transcripts
 *   (cursor or page-based), category filters, clipboard export, and graceful «قريباً» fallback.
 * - Never displays model or vendor names; all server-sourced copy passes through [sanitizeBotCopy].
 */

const val BOT_SUBAGENT_CANCEL_DEADLINE_MS = 5_000L
const val BOT_SUBAGENT_MAX_PARALLEL = 3
private const val BOT_TRANSCRIPT_PAGE_SIZE = 30

private fun bs(ar: String, en: String): String = Loc.pick(ar, en)

// ── Models & Pure Helpers ────────────────────────────────────────────────────

enum class BotSubagentKind(val wire: String) {
    EXECUTOR("executor"),
    COMPUTER_USE("computerUse"),
    KNOWLEDGE("knowledge"),
    RESEARCH("research"),
    BUILD("build"),
    STUDIO("studio"),
    CRITIC("critic"),
    GENERAL("subagent");

    fun labelAr(): String = when (this) {
        EXECUTOR -> "مساعد التنفيذ"
        COMPUTER_USE -> "مساعد الكمبيوتر"
        KNOWLEDGE -> "مساعد المعرفة"
        RESEARCH -> "بحث عميق"
        BUILD -> "مساعد البناء"
        STUDIO -> "مساعد الاستوديو"
        CRITIC -> "المراجِع"
        GENERAL -> "مساعد فرعي"
    }

    fun labelEn(): String = when (this) {
        EXECUTOR -> "Executor"
        COMPUTER_USE -> "Computer"
        KNOWLEDGE -> "Knowledge"
        RESEARCH -> "Deep Research"
        BUILD -> "Builder"
        STUDIO -> "Studio"
        CRITIC -> "Critic"
        GENERAL -> "Sub-assistant"
    }

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr(), labelEn(), en)

    fun icon(): ImageVector = when (this) {
        EXECUTOR -> Icons.Outlined.Terminal
        COMPUTER_USE -> Icons.Outlined.Computer
        KNOWLEDGE -> Icons.Outlined.MenuBook
        RESEARCH -> Icons.Outlined.TravelExplore
        BUILD -> Icons.Outlined.Construction
        STUDIO -> Icons.Outlined.AutoAwesome
        CRITIC -> Icons.Outlined.RateReview
        GENERAL -> Icons.Outlined.AutoAwesome
    }

    companion object {
        fun fromWire(raw: String?): BotSubagentKind = when (raw?.trim()?.lowercase()) {
            "executor", "exec", "shell", "files" -> EXECUTOR
            "computeruse", "computer_use", "computer-use", "computer", "browser", "desktop" -> COMPUTER_USE
            "knowledge", "memory", "kb", "docs" -> KNOWLEDGE
            "research", "deep_research", "deep-research", "search" -> RESEARCH
            "build", "builder", "code" -> BUILD
            "studio", "brand", "media", "image", "video" -> STUDIO
            "critic", "reviewer", "review" -> CRITIC
            else -> GENERAL
        }
    }
}

data class BotSubagentBudget(
    val stepsUsed: Int? = null,
    val maxSteps: Int? = null,
    val pointsUsed: Double? = null,
    val maxPoints: Double? = null,
    val elapsedMs: Long? = null,
    val maxMs: Long? = null,
    val exceeded: Boolean = false,
) {
    fun stepsLabel(en: Boolean = !Lang.rtl): String? {
        val u = stepsUsed ?: return null
        val m = maxSteps?.takeIf { it > 0 }
        return if (m != null) {
            Loc.pick("الخطوة $u من $m", "Step $u/$m", en)
        } else {
            Loc.pick("$u خطوات", "$u steps", en)
        }
    }
}

data class BotSubagentRun(
    val id: String,
    val parentTaskId: String? = null,
    val botId: String = "",
    val kind: BotSubagentKind = BotSubagentKind.GENERAL,
    val title: String = "",
    val status: BotTaskStatus = BotTaskStatus.QUEUED,
    val statusLineAr: String = "",
    val statusLineEn: String = "",
    val progress: Int = 0,
    val currentTool: String = "",
    val steps: List<BotTaskStepProgress> = emptyList(),
    val budget: BotSubagentBudget? = null,
    val partialResult: Boolean = false,
    val summaryAr: String = "",
    val errorCode: String? = null,
    val errorAr: String? = null,
    val nextStepAr: String? = null,
    val errorEn: String? = null,
    val nextStepEn: String? = null,
    val hasTranscript: Boolean = true,
    val transcriptCount: Int? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val cancelling: Boolean = false,
    val cancelRequestedAtMs: Long? = null,
) {
    val canCancel: Boolean get() = status.isActive && !cancelling

    fun displayTitle(en: Boolean = !Lang.rtl): String {
        val clean = sanitizeBotCopy(title)
        if (clean.isNotBlank()) return clean
        return kind.label(en)
    }

    /**
     * Always yields a non-empty Arabic-first (or English when [en]) status line describing
     * what this subagent is currently doing or how it finished.
     */
    fun displayStatusLine(en: Boolean = !Lang.rtl): String {
        if (cancelling) {
            return Loc.pick("جاري إيقاف المساعد…", "Stopping sub-assistant…", en)
        }
        val explicit = sanitizeBotCopy(if (en) statusLineEn.ifBlank { statusLineAr } else statusLineAr)
        if (explicit.isNotBlank()) return explicit
        if (currentTool.isNotBlank() && status == BotTaskStatus.RUNNING) {
            val toolLabel = localizeBotToolName(currentTool, en)
            return Loc.pick("عم يستخدم $toolLabel…", "Using $toolLabel…", en)
        }
        val lastStep = steps.lastOrNull()?.title?.takeIf { it.isNotBlank() }
        if (lastStep != null && status.isActive) return sanitizeBotCopy(lastStep)
        if (partialResult) {
            return Loc.pick("وصل للحد المسموح ورجّع نتيجة جزئية.", "Reached limit — returned partial result.", en)
        }
        if (status == BotTaskStatus.SUCCEEDED && summaryAr.isNotBlank() && !en) {
            return sanitizeBotCopy(summaryAr)
        }
        return when (status) {
            BotTaskStatus.QUEUED -> Loc.pick("بالانتظار وعم يجهّز السياق…", "Queued and preparing context…", en)
            BotTaskStatus.RUNNING -> Loc.pick("شغّال على تنفيذ الخطوات…", "Working on the assigned steps…", en)
            BotTaskStatus.WAITING_APPROVAL -> Loc.pick("بانتظار موافقتك قبل المتابعة.", "Waiting for your approval to continue.", en)
            BotTaskStatus.SUCCEEDED -> Loc.pick("خلص ورجّع النتيجة للمدير.", "Completed and sent results back.", en)
            BotTaskStatus.FAILED -> sanitizeBotCopy(Loc.pickOrNull(errorAr, errorEn ?: errorAr))
                .ifBlank { Loc.pick("تعذّر إكمال مهمة المساعد.", "Could not finish this sub-task.", en) }
            BotTaskStatus.CANCELLED -> Loc.pick("تم الإيقاف بناءً على طلبك.", "Stopped by your request.", en)
        }
    }
}

data class BotSubagentCancelResult(
    val id: String,
    val cancelled: Boolean,
    val elapsedMs: Long,
    val updated: BotSubagentRun? = null,
    val messageAr: String? = null,
)

/** Outcome of folding a subagent cancel response into UI state. */
internal sealed class SubagentCancelOutcome {
    data class Confirmed(val run: BotSubagentRun) : SubagentCancelOutcome()
    data class NotConfirmed(val reverted: BotSubagentRun) : SubagentCancelOutcome()
}

/**
 * Pure next-state for a ≤5s subagent cancel round-trip.
 * A `cancelled=false` server reply reverts the optimistic cancelling card instead of
 * announcing «تم الإيقاف» while the subagent is still running (and billing points).
 */
internal fun foldSubagentCancelResult(
    optimistic: BotSubagentRun,
    res: BotSubagentCancelResult,
    nowMs: Long = System.currentTimeMillis(),
): SubagentCancelOutcome {
    if (!res.cancelled) {
        return SubagentCancelOutcome.NotConfirmed(optimistic.copy(cancelling = false, cancelRequestedAtMs = null))
    }
    val confirmed = (res.updated ?: optimistic).copy(
        status = BotTaskStatus.CANCELLED,
        cancelling = false,
        cancelRequestedAtMs = null,
        statusLineAr = res.messageAr ?: "تم الإيقاف خلال ${(res.elapsedMs / 1000.0).coerceAtLeast(0.1).let { String.format(java.util.Locale.US, "%.1f", it) }}ث.",
        updatedAt = nowMs,
    )
    return SubagentCancelOutcome.Confirmed(confirmed)
}

enum class BotTranscriptEntryKind(val wire: String) {
    MANAGER("manager"),
    SUBAGENT("subagent"),
    STEP("step"),
    TOOL_CALL("tool_call"),
    TOOL_RESULT("tool_result"),
    CRITIC("critic"),
    BUDGET("budget"),
    ERROR("error"),
    SUMMARY("summary"),
    SYSTEM("system");

    fun labelAr(): String = when (this) {
        MANAGER -> "توجيه المدير"
        SUBAGENT -> "المساعد"
        STEP -> "خطوة"
        TOOL_CALL -> "استدعاء أداة"
        TOOL_RESULT -> "نتيجة أداة"
        CRITIC -> "ملاحظة المراجِع"
        BUDGET -> "الميزانية"
        ERROR -> "خطأ"
        SUMMARY -> "الخلاصة"
        SYSTEM -> "النظام"
    }

    fun labelEn(): String = when (this) {
        MANAGER -> "Manager brief"
        SUBAGENT -> "Sub-assistant"
        STEP -> "Step"
        TOOL_CALL -> "Tool call"
        TOOL_RESULT -> "Tool result"
        CRITIC -> "Critic review"
        BUDGET -> "Budget"
        ERROR -> "Error"
        SUMMARY -> "Summary"
        SYSTEM -> "System"
    }

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr(), labelEn(), en)

    fun icon(): ImageVector = when (this) {
        MANAGER -> Icons.Outlined.Flag
        SUBAGENT -> Icons.Outlined.AutoAwesome
        STEP -> Icons.Outlined.CheckCircle
        TOOL_CALL -> Icons.Outlined.Build
        TOOL_RESULT -> Icons.Outlined.TaskAlt
        CRITIC -> Icons.Outlined.RateReview
        BUDGET -> Icons.Outlined.Bolt
        ERROR -> Icons.Outlined.ErrorOutline
        SUMMARY -> Icons.Outlined.Description
        SYSTEM -> Icons.Outlined.Info
    }

    companion object {
        fun fromWire(raw: String?): BotTranscriptEntryKind = when (raw?.trim()?.lowercase()) {
            "manager", "brief", "prompt", "user", "dispatch" -> MANAGER
            "subagent", "assistant", "thought", "message", "reply" -> SUBAGENT
            "step", "step.start", "step.end", "progress" -> STEP
            "tool_call", "tool.call", "tool", "call" -> TOOL_CALL
            "tool_result", "tool.result", "result", "observation" -> TOOL_RESULT
            "critic", "review", "reviewer" -> CRITIC
            "budget", "limit", "partial" -> BUDGET
            "error", "failure", "failed" -> ERROR
            "summary", "final", "output" -> SUMMARY
            else -> SYSTEM
        }
    }
}

enum class BotTranscriptFilter {
    ALL,
    TOOLS,
    STEPS,
    NOTES;

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        ALL -> Loc.pick("الكل", "All", en)
        TOOLS -> Loc.pick("الأدوات", "Tools", en)
        STEPS -> Loc.pick("الخطوات", "Steps", en)
        NOTES -> Loc.pick("الملاحظات", "Notes", en)
    }

    fun matches(entry: BotTranscriptEntry): Boolean = when (this) {
        ALL -> true
        TOOLS -> entry.kind == BotTranscriptEntryKind.TOOL_CALL || entry.kind == BotTranscriptEntryKind.TOOL_RESULT
        STEPS -> entry.kind == BotTranscriptEntryKind.STEP || entry.kind == BotTranscriptEntryKind.MANAGER
        NOTES -> entry.kind == BotTranscriptEntryKind.SUBAGENT ||
            entry.kind == BotTranscriptEntryKind.CRITIC ||
            entry.kind == BotTranscriptEntryKind.SUMMARY ||
            entry.kind == BotTranscriptEntryKind.BUDGET ||
            entry.kind == BotTranscriptEntryKind.ERROR
    }
}

data class BotTranscriptEntry(
    val id: String,
    val seq: Int? = null,
    val kind: BotTranscriptEntryKind = BotTranscriptEntryKind.SUBAGENT,
    val title: String = "",
    val text: String = "",
    val toolName: String? = null,
    val ok: Boolean? = null,
    val timestampMs: Long? = null,
    val durationMs: Long? = null,
    val untrusted: Boolean = false,
)

data class BotTranscriptPage(
    val subagentId: String,
    val entries: List<BotTranscriptEntry>,
    val page: Int = 1,
    val totalPages: Int? = null,
    val totalCount: Int? = null,
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val subagentTitle: String? = null,
    val status: BotTaskStatus? = null,
    val partialResult: Boolean = false,
)

// ── Defensive JSON Parsing & Pure State Reducers ─────────────────────────────

private fun JSONObject.bsStr(vararg keys: String): String {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val v = optString(k).trim()
            if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
        }
    }
    return ""
}

private fun JSONObject.bsInt(vararg keys: String): Int? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            when (val v = opt(k)) {
                is Number -> return v.toInt()
                is String -> v.trim().toIntOrNull()?.let { return it }
            }
        }
    }
    return null
}

private fun JSONObject.bsLong(vararg keys: String): Long? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            when (val v = opt(k)) {
                is Number -> return v.toLong()
                is String -> v.trim().toLongOrNull()?.let { return it }
            }
        }
    }
    return null
}

private fun JSONObject.bsDouble(vararg keys: String): Double? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            when (val v = opt(k)) {
                is Number -> return v.toDouble()
                is String -> v.trim().toDoubleOrNull()?.let { return it }
            }
        }
    }
    return null
}

fun parseBotSubagentRun(json: JSONObject): BotSubagentRun? {
    val id = json.bsStr("id", "taskId", "task_id", "subagentId", "subagent_id", "_id")
    if (id.isEmpty()) return null

    val rawStatus = json.bsStr("status", "state")
    val isPartialStatus = rawStatus.equals("PARTIAL", ignoreCase = true) ||
        rawStatus.equals("BUDGET_EXCEEDED", ignoreCase = true) ||
        rawStatus.equals("LIMIT_REACHED", ignoreCase = true)
    val status = if (isPartialStatus) BotTaskStatus.SUCCEEDED else BotTaskStatus.fromWire(rawStatus)

    val rawKind = json.bsStr("subagentKind", "subagent_kind", "kind", "role", "type")
    val kind = BotSubagentKind.fromWire(rawKind)

    val progress = (json.bsInt("progress", "percent", "pct") ?: when (status) {
        BotTaskStatus.SUCCEEDED -> 100
        else -> 0
    }).coerceIn(0, 100)

    val statusLineAr = sanitizeBotCopy(
        json.bsStr(
            "statusLineAr", "status_line_ar", "statusLine", "status_line",
            "arabicStatus", "statusAr", "currentStep", "current_step", "stepTitle",
        ),
    )
    val statusLineEn = sanitizeBotCopy(json.bsStr("statusLineEn", "status_line_en"))

    val budgetObj = json.optJSONObject("budget")
    val stepsUsed = json.bsInt("stepsCompleted", "steps_completed", "stepCount")
        ?: budgetObj?.bsInt("usedSteps", "stepsUsed", "completedSteps", "steps")
    val maxSteps = json.bsInt("maxSteps", "max_steps")
        ?: budgetObj?.bsInt("maxSteps", "stepLimit")
    val pointsUsed = budgetObj?.bsDouble("usedPoints", "pointsUsed", "points")
    val maxPoints = budgetObj?.bsDouble("maxPoints", "pointLimit")
    val elapsedMs = json.bsLong("elapsedMs", "elapsed_ms") ?: budgetObj?.bsLong("elapsedMs", "usedMs")
    val maxMs = budgetObj?.bsLong("maxMs", "timeoutMs")
    val budgetExceeded = isPartialStatus ||
        json.optBoolean("budgetExceeded", false) ||
        json.optBoolean("budget_exceeded", false) ||
        json.optBoolean("partialResult", false) ||
        json.optBoolean("partial_result", false) ||
        json.optBoolean("partial", false) ||
        (budgetObj?.optBoolean("exceeded", false) == true)

    val budget = if (stepsUsed != null || maxSteps != null || pointsUsed != null || maxPoints != null || budgetExceeded) {
        BotSubagentBudget(
            stepsUsed = stepsUsed,
            maxSteps = maxSteps,
            pointsUsed = pointsUsed,
            maxPoints = maxPoints,
            elapsedMs = elapsedMs,
            maxMs = maxMs,
            exceeded = budgetExceeded,
        )
    } else null

    val stepsArr = json.optJSONArray("steps")
    val steps = buildList {
        if (stepsArr != null) {
            for (i in 0 until stepsArr.length()) {
                val s = stepsArr.optJSONObject(i) ?: continue
                val sid = s.bsStr("id", "stepId").ifBlank { "step_$i" }
                val stitle = sanitizeBotCopy(s.bsStr("title", "label", "intent", "action", "toolName"))
                val tool = s.bsStr("toolName", "tool", "action").takeIf { it.isNotBlank() }
                val sstatus = s.bsStr("status").ifBlank { if (s.optBoolean("ok", true)) "done" else "failed" }
                val detail = sanitizeBotCopy(s.bsStr("summary", "detail", "output")).takeIf { it.isNotBlank() }
                if (stitle.isNotBlank() || tool != null) {
                    add(BotTaskStepProgress(sid, stitle.ifBlank { localizeBotToolName(tool.orEmpty(), en = false) }, tool, sstatus, detail))
                }
            }
        }
    }

    val rawErrObj = json.optJSONObject("error")
    val errCode = json.bsStr("errorCode", "error_code", "failureClass", "failure_class")
        .ifBlank { rawErrObj?.bsStr("code").orEmpty() }
        .ifBlank { null }
    val rawErrMsg = json.bsStr("errorMessage", "error_message")
        .ifBlank { if (rawErrObj != null) rawErrObj.bsStr("message", "error") else json.bsStr("error") }
        .ifBlank { null }
    val rawErrAr = json.bsStr("errorAr", "error_ar", "userMessage")
        .ifBlank { rawErrObj?.bsStr("messageAr", "errorAr", "userMessage").orEmpty() }
        .ifBlank { null }
    val rawHintAr = json.bsStr("nextStepAr", "next_step_ar", "hintAr", "hint_ar")
        .ifBlank { rawErrObj?.bsStr("nextStepAr", "hintAr", "nextStep").orEmpty() }
        .ifBlank { null }

    val resolvedErr = if (status == BotTaskStatus.FAILED || rawErrAr != null || errCode != null || rawErrMsg != null) {
        BotArabicErrors.resolve(
            code = errCode,
            rawMessage = rawErrMsg,
            serverErrorAr = rawErrAr,
            serverHintAr = rawHintAr,
        )
    } else null

    val transcriptCount = json.bsInt("transcriptCount", "transcript_count", "entryCount")
    val hasTranscript = json.optBoolean("hasTranscript", json.optBoolean("has_transcript", true))

    return BotSubagentRun(
        id = id,
        parentTaskId = json.bsStr("parentTaskId", "parent_task_id", "managerTaskId").ifBlank { null },
        botId = json.bsStr("botId", "bot_id"),
        kind = kind,
        title = sanitizeBotCopy(json.bsStr("title", "brief", "goal", "name", "label")),
        status = status,
        statusLineAr = statusLineAr,
        statusLineEn = statusLineEn,
        progress = progress,
        currentTool = json.bsStr("currentTool", "current_tool", "activeTool", "toolName"),
        steps = steps,
        budget = budget,
        partialResult = budgetExceeded,
        summaryAr = sanitizeBotCopy(json.bsStr("summaryAr", "summary_ar", "summary", "resultSummary", "partialSummary")),
        errorCode = resolvedErr?.code,
        errorAr = resolvedErr?.messageAr,
        nextStepAr = resolvedErr?.nextStepAr,
        errorEn = resolvedErr?.messageEn,
        nextStepEn = resolvedErr?.nextStepEn,
        hasTranscript = hasTranscript,
        transcriptCount = transcriptCount,
        createdAt = json.bsLong("createdAt", "created_at", "startedAt", "started_at") ?: 0L,
        updatedAt = json.bsLong("updatedAt", "updated_at") ?: 0L,
    )
}

fun parseBotSubagentList(json: JSONObject): List<BotSubagentRun> {
    val arr = json.optJSONArray("subagents")
        ?: json.optJSONArray("runs")
        ?: json.optJSONArray("tasks")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("data")
        ?: JSONArray()
    val out = mutableListOf<BotSubagentRun>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        parseBotSubagentRun(obj)?.let { out.add(it) }
    }
    return sortSubagentRuns(out)
}

fun parseBotTranscriptPage(
    json: JSONObject,
    fallbackSubagentId: String,
    requestedPage: Int = 1,
): BotTranscriptPage {
    val container = json.optJSONObject("transcript") ?: json
    val arr = container.optJSONArray("entries")
        ?: container.optJSONArray("messages")
        ?: container.optJSONArray("items")
        ?: container.optJSONArray("events")
        ?: json.optJSONArray("entries")
        ?: json.optJSONArray("items")
        ?: JSONArray()

    // LazyColumn keys on entry ids must never repeat: tool_call/tool_result pairs
    // routinely share one callId, so disambiguate duplicates within the page.
    val usedIds = HashSet<String>(arr.length() * 2 + 1)
    val entries = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val seq = obj.bsInt("seq", "index", "stepIndex")
            val kindHint = obj.bsStr("kind", "type", "role", "event").ifBlank { "entry" }
            var id = obj.bsStr("id", "entryId", "entry_id", "eventId", "callId")
                .ifBlank { "entry_${requestedPage}_${seq ?: i}" }
            if (!usedIds.add(id)) {
                var dup = 1
                while (!usedIds.add("${id}#${kindHint}_$dup")) dup++
                id = "${id}#${kindHint}_$dup"
            }
            val kind = BotTranscriptEntryKind.fromWire(
                obj.bsStr("kind", "type", "role", "event"),
            )
            val toolName = obj.bsStr("toolName", "tool", "tool_name").takeIf { it.isNotBlank() }
            val title = sanitizeBotCopy(obj.bsStr("title", "label", "intent", "action", "stepTitle"))
            val text = sanitizeBotCopy(
                obj.bsStr("text", "content", "body", "messageAr", "message", "summary", "output", "detail", "reasonAr", "errorAr"),
            )
            val ok = when {
                obj.has("ok") && !obj.isNull("ok") -> obj.optBoolean("ok")
                obj.has("success") && !obj.isNull("success") -> obj.optBoolean("success")
                kind == BotTranscriptEntryKind.ERROR -> false
                else -> null
            }
            val ts = obj.bsLong("timestampMs", "timestamp", "ts", "at", "createdAt", "created_at")
            val dur = obj.bsLong("durationMs", "duration_ms", "elapsedMs")
            val untrusted = obj.optBoolean("untrusted", false) || obj.optBoolean("isUntrusted", false)

            if (text.isNotBlank() || title.isNotBlank() || toolName != null) {
                add(
                    BotTranscriptEntry(
                        id = id,
                        seq = seq,
                        kind = kind,
                        title = title,
                        text = text,
                        toolName = toolName,
                        ok = ok,
                        timestampMs = ts,
                        durationMs = dur,
                        untrusted = untrusted,
                    ),
                )
            }
        }
    }

    val pageObj = container.optJSONObject("pagination") ?: json.optJSONObject("pagination")
    val page = container.bsInt("page") ?: pageObj?.bsInt("page") ?: requestedPage
    val totalPages = container.bsInt("totalPages", "total_pages") ?: pageObj?.bsInt("totalPages", "total_pages")
    val totalCount = container.bsInt("total", "totalCount", "total_count") ?: pageObj?.bsInt("total", "totalCount")
    val nextCursor = container.bsStr("nextCursor", "next_cursor", "cursor")
        .ifBlank { pageObj?.bsStr("nextCursor", "next_cursor").orEmpty() }
        .ifBlank { null }
    val explicitHasMore = when {
        container.has("hasMore") -> container.optBoolean("hasMore", false)
        container.has("has_more") -> container.optBoolean("has_more", false)
        pageObj != null && pageObj.has("hasMore") -> pageObj.optBoolean("hasMore", false)
        else -> null
    }
    val inferredHasMore = explicitHasMore ?: (
        nextCursor != null ||
            (totalPages != null && page < totalPages) ||
            (totalCount != null && (page * BOT_TRANSCRIPT_PAGE_SIZE) < totalCount)
        )

    val statusRaw = container.bsStr("status", "state").ifBlank { json.bsStr("status", "state") }
    val status = statusRaw.takeIf { it.isNotBlank() }?.let { BotTaskStatus.fromWire(it) }
    val title = sanitizeBotCopy(
        container.bsStr("title", "brief", "subagentTitle").ifBlank { json.bsStr("title", "subagentTitle") },
    ).ifBlank { null }
    val partial = container.optBoolean("partialResult", false) ||
        container.optBoolean("budgetExceeded", false) ||
        json.optBoolean("partialResult", false)

    return BotTranscriptPage(
        subagentId = container.bsStr("subagentId", "taskId", "id").ifBlank { fallbackSubagentId },
        entries = entries,
        page = page,
        totalPages = totalPages,
        totalCount = totalCount,
        nextCursor = nextCursor,
        hasMore = inferredHasMore,
        subagentTitle = title,
        status = status,
        partialResult = partial,
    )
}

/** Converts a [BotUnifiedTask] to a [BotSubagentRun] when it represents a subagent. */
fun BotUnifiedTask.toSubagentRunOrNull(): BotSubagentRun? {
    if (!isSubagent && parentTaskId == null && kind.lowercase() !in BOT_SUBAGENT_WIRE_KINDS) return null
    val budget = if (stepsCompleted != null || maxSteps != null || budgetExceeded) {
        BotSubagentBudget(stepsUsed = stepsCompleted, maxSteps = maxSteps, exceeded = budgetExceeded)
    } else null
    return BotSubagentRun(
        id = id,
        parentTaskId = parentTaskId,
        botId = botId,
        kind = BotSubagentKind.fromWire(kind),
        title = title,
        status = status,
        statusLineAr = statusLineAr.ifBlank { currentStep },
        statusLineEn = statusLineEn,
        progress = progress,
        currentTool = currentTool,
        steps = steps,
        budget = budget,
        partialResult = budgetExceeded,
        summaryAr = summaryAr,
        errorCode = errorCode,
        errorAr = errorAr,
        nextStepAr = nextStepAr,
        errorEn = errorEn,
        nextStepEn = nextStepEn,
        hasTranscript = hasTranscript || steps.isNotEmpty() || summaryAr.isNotBlank(),
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

/** Deterministic sort for parallel subagent cards: active first (running > waiting > queued), then newest updated. */
fun sortSubagentRuns(runs: Collection<BotSubagentRun>): List<BotSubagentRun> =
    runs.sortedWith(
        compareByDescending<BotSubagentRun> { it.status.isActive }
            .thenBy {
                when (it.status) {
                    BotTaskStatus.RUNNING -> 0
                    BotTaskStatus.WAITING_APPROVAL -> 1
                    BotTaskStatus.QUEUED -> 2
                    BotTaskStatus.SUCCEEDED -> 3
                    BotTaskStatus.FAILED -> 4
                    BotTaskStatus.CANCELLED -> 5
                }
            }
            .thenByDescending { maxOf(it.updatedAt, it.createdAt) }
            .thenBy { it.id },
    )

/** Merges server-fetched or task-derived subagent runs while preserving in-flight cancel state. */
fun mergeSubagentRuns(
    existing: Map<String, BotSubagentRun>,
    incoming: List<BotSubagentRun>,
): Map<String, BotSubagentRun> {
    if (incoming.isEmpty()) return existing
    val next = existing.toMutableMap()
    for (run in incoming) {
        val prev = next[run.id]
        next[run.id] = if (prev == null) {
            run
        } else {
            val stillCancelling = prev.cancelling && run.status.isActive
            run.copy(
                title = run.title.ifBlank { prev.title },
                statusLineAr = run.statusLineAr.ifBlank { prev.statusLineAr },
                statusLineEn = run.statusLineEn.ifBlank { prev.statusLineEn },
                steps = if (run.steps.isNotEmpty()) run.steps else prev.steps,
                budget = run.budget ?: prev.budget,
                summaryAr = run.summaryAr.ifBlank { prev.summaryAr },
                cancelling = stillCancelling,
                cancelRequestedAtMs = if (stillCancelling) prev.cancelRequestedAtMs else null,
            )
        }
    }
    return next
}

/**
 * Pure reducer folding live [BotEvent] stream items into the parallel subagents map.
 * Updates existing subagent cards on step/tool/error events and inserts new cards when
 * a subagent-typed `task.update` arrives.
 */
fun reduceSubagentEvent(
    current: Map<String, BotSubagentRun>,
    event: BotEvent,
): Map<String, BotSubagentRun> {
    if (event is BotEvent.TaskUpdate) {
        val incoming = event.task.toSubagentRunOrNull()
        val prev = current[event.task.id]
        if (incoming == null && prev == null) return current
        val base = incoming ?: prev!!.copy(
            status = event.task.status,
            progress = event.task.progress,
            statusLineAr = event.task.statusLineAr.ifBlank { event.task.currentStep.ifBlank { prev.statusLineAr } },
            currentTool = event.task.currentTool,
            steps = if (event.task.steps.isNotEmpty()) event.task.steps else prev.steps,
            updatedAt = maxOf(event.task.updatedAt, event.timestampMs ?: prev.updatedAt),
        )
        return mergeSubagentRuns(current, listOf(base))
    }

    val tid = event.taskId?.takeIf { it.isNotBlank() } ?: return current
    val prev = current[tid] ?: return current
    val now = event.timestampMs ?: System.currentTimeMillis()

    val updated = when (event) {
        is BotEvent.StepStart -> {
            val stepTitle = event.title.ifBlank { prev.statusLineAr }
            val pct = if (event.index != null && event.total != null && event.total > 0) {
                (((event.index).coerceAtLeast(0).toFloat() / event.total.toFloat()) * 100f).toInt().coerceIn(5, 95)
            } else prev.progress
            val step = BotTaskStepProgress(id = event.stepId, title = stepTitle, status = "running")
            prev.copy(
                status = BotTaskStatus.RUNNING,
                statusLineAr = stepTitle,
                progress = maxOf(prev.progress, pct),
                steps = (prev.steps.filterNot { it.id == event.stepId } + step).takeLast(12),
                budget = prev.budget?.copy(stepsUsed = event.index ?: prev.budget.stepsUsed, maxSteps = event.total ?: prev.budget.maxSteps)
                    ?: if (event.index != null || event.total != null) BotSubagentBudget(stepsUsed = event.index, maxSteps = event.total) else null,
                updatedAt = now,
            )
        }

        is BotEvent.StepEnd -> {
            val nextSteps = prev.steps.map { s ->
                if (s.id == event.stepId) s.copy(status = if (event.ok) "done" else "failed", detail = event.summary.ifBlank { s.detail })
                else s
            }
            prev.copy(
                steps = nextSteps,
                currentTool = "",
                updatedAt = now,
            )
        }

        is BotEvent.ToolCall -> {
            val label = event.intent.ifBlank { localizeBotToolName(event.toolName, en = false) }
            val step = BotTaskStepProgress(id = event.callId, title = label, toolName = event.toolName, status = "running")
            prev.copy(
                status = BotTaskStatus.RUNNING,
                currentTool = event.toolName,
                statusLineAr = event.intent.ifBlank { prev.statusLineAr },
                steps = (prev.steps.filterNot { it.id == event.callId } + step).takeLast(12),
                updatedAt = now,
            )
        }

        is BotEvent.ToolResult -> {
            val nextSteps = prev.steps.map { s ->
                if (s.id == event.callId) s.copy(status = if (event.ok) "done" else "failed", detail = event.summary.ifBlank { event.error?.messageAr ?: s.detail })
                else s
            }
            prev.copy(
                currentTool = if (prev.currentTool == event.toolName) "" else prev.currentTool,
                steps = nextSteps,
                errorCode = event.error?.code ?: prev.errorCode,
                errorAr = event.error?.messageAr ?: prev.errorAr,
                nextStepAr = event.error?.nextStepAr ?: prev.nextStepAr,
                errorEn = event.error?.messageEn ?: prev.errorEn,
                nextStepEn = event.error?.nextStepEn ?: prev.nextStepEn,
                updatedAt = now,
            )
        }

        is BotEvent.ApprovalNeeded -> prev.copy(
            status = BotTaskStatus.WAITING_APPROVAL,
            statusLineAr = event.reasonAr,
            currentTool = event.toolName.ifBlank { prev.currentTool },
            updatedAt = now,
        )

        is BotEvent.ErrorEvent -> prev.copy(
            status = BotTaskStatus.FAILED,
            cancelling = false,
            cancelRequestedAtMs = null,
            currentTool = "",
            errorCode = event.error.code,
            errorAr = event.error.messageAr,
            nextStepAr = event.error.nextStepAr,
            errorEn = event.error.messageEn,
            nextStepEn = event.error.nextStepEn,
            updatedAt = now,
        )

        is BotEvent.TextDelta, is BotEvent.Unknown, is BotEvent.TaskUpdate, is BotEvent.TodoUpdate, is BotEvent.MemorySuggestionEvent, is BotEvent.FormNeeded, is BotEvent.PageUpdated, is BotEvent.ArtifactReady -> prev
    }

    return current + (tid to updated)
}

/** Merges paged transcript entries while deduplicating by [BotTranscriptEntry.id] in order. */
fun mergeTranscriptPages(
    existing: List<BotTranscriptEntry>,
    incoming: List<BotTranscriptEntry>,
): List<BotTranscriptEntry> {
    if (incoming.isEmpty()) return existing
    val seen = LinkedHashMap<String, BotTranscriptEntry>(existing.size + incoming.size)
    for (item in existing) seen[item.id] = item
    for (item in incoming) seen[item.id] = item
    return seen.values.toList()
}

/** Builds a local fallback transcript from live SSE steps when the server transcript route is unavailable («قريباً»). */
fun buildLocalFallbackTranscript(run: BotSubagentRun): List<BotTranscriptEntry> = buildList {
    if (run.title.isNotBlank()) {
        add(
            BotTranscriptEntry(
                id = "local_brief_${run.id}",
                seq = 0,
                kind = BotTranscriptEntryKind.MANAGER,
                title = "ملخص المهمة",
                text = sanitizeBotCopy(run.title),
                timestampMs = run.createdAt.takeIf { it > 0L },
            ),
        )
    }
    run.steps.forEachIndexed { idx, step ->
        val kind = if (!step.toolName.isNullOrBlank()) BotTranscriptEntryKind.TOOL_CALL else BotTranscriptEntryKind.STEP
        val ok = when (step.status.lowercase()) {
            "done", "completed", "succeeded" -> true
            "failed", "error" -> false
            else -> null
        }
        add(
            BotTranscriptEntry(
                id = "local_step_${step.id}_$idx",
                seq = idx + 1,
                kind = kind,
                title = sanitizeBotCopy(step.title),
                text = sanitizeBotCopy(step.detail).ifBlank { sanitizeBotCopy(step.title) },
                toolName = step.toolName,
                ok = ok,
            ),
        )
    }
    if (run.summaryAr.isNotBlank()) {
        add(
            BotTranscriptEntry(
                id = "local_summary_${run.id}",
                seq = run.steps.size + 1,
                kind = BotTranscriptEntryKind.SUMMARY,
                title = if (run.partialResult) "نتيجة جزئية" else "النتيجة",
                text = sanitizeBotCopy(run.summaryAr),
                ok = true,
                timestampMs = run.updatedAt.takeIf { it > 0L },
            ),
        )
    }
    if (!run.errorAr.isNullOrBlank()) {
        add(
            BotTranscriptEntry(
                id = "local_err_${run.id}",
                seq = run.steps.size + 2,
                kind = BotTranscriptEntryKind.ERROR,
                title = "تعذّر الإكمال",
                text = listOfNotNull(sanitizeBotCopy(run.errorAr), sanitizeBotCopy(run.nextStepAr).ifBlank { null })
                    .joinToString("\n"),
                ok = false,
                timestampMs = run.updatedAt.takeIf { it > 0L },
            ),
        )
    }
}

/** Formats readable transcript lines for clipboard copy without leaking vendor names or secrets. */
fun formatTranscriptForClipboard(
    run: BotSubagentRun,
    entries: List<BotTranscriptEntry>,
    en: Boolean = !Lang.rtl,
): String = buildString {
    appendLine(run.displayTitle(en))
    appendLine("${run.kind.label(en)} · ${Loc.pick(run.status.labelAr(), run.status.labelEn(), en)}")
    appendLine("—".repeat(24))
    for (entry in entries) {
        val header = buildList {
            add(entry.kind.label(en))
            entry.toolName?.takeIf { it.isNotBlank() }?.let { add(localizeBotToolName(it, en)) }
            entry.title.takeIf { it.isNotBlank() }?.let { add(sanitizeBotCopy(it)) }
        }.joinToString(" · ")
        appendLine("• $header")
        val body = sanitizeBotCopy(entry.text)
        if (body.isNotBlank() && body != sanitizeBotCopy(entry.title)) {
            appendLine("  $body")
        }
    }
}.trim()

// ── Preview & Test Sample Fixtures (Zero Vendor Names) ───────────────────────

fun sampleParallelSubagentRuns(): List<BotSubagentRun> = listOf(
    BotSubagentRun(
        id = "sub_research_1",
        parentTaskId = "task_root_1",
        botId = "bot_main",
        kind = BotSubagentKind.RESEARCH,
        title = "مقارنة أسعار الشحن والمورّدين في السوق المحلي",
        status = BotTaskStatus.RUNNING,
        statusLineAr = "عم يقرأ المصادر الموثّقة ويقارن الأسعار (١٢ من ١٥ مصدر)…",
        statusLineEn = "Reading verified sources and comparing prices (12 of 15)…",
        progress = 68,
        currentTool = "deep_research",
        steps = listOf(
            BotTaskStepProgress("s1", "خطة البحث وتحديد المعايير", "deep_research", "done"),
            BotTaskStepProgress("s2", "جمع نتائج المورّدين والمقارنة", "web_search", "running"),
        ),
        budget = BotSubagentBudget(stepsUsed = 5, maxSteps = 8),
        createdAt = 1_732_710_000_000L,
        updatedAt = 1_732_710_060_000L,
    ),
    BotSubagentRun(
        id = "sub_executor_2",
        parentTaskId = "task_root_1",
        botId = "bot_main",
        kind = BotSubagentKind.EXECUTOR,
        title = "تحويل ملفات العرض وتجهيز ملف PDF منسّق",
        status = BotTaskStatus.RUNNING,
        statusLineAr = "عم يدمج الجداول ويصدّر التقرير النهائي بصيغة PDF…",
        statusLineEn = "Merging tables and exporting formatted PDF report…",
        progress = 42,
        currentTool = "files",
        steps = listOf(
            BotTaskStepProgress("e1", "قراءة ملفات البيانات من المكتبة", "files", "done"),
            BotTaskStepProgress("e2", "توليد ملف التقرير النهائي", "shell", "running"),
        ),
        budget = BotSubagentBudget(stepsUsed = 3, maxSteps = 8),
        createdAt = 1_732_710_005_000L,
        updatedAt = 1_732_710_055_000L,
    ),
    BotSubagentRun(
        id = "sub_computer_3",
        parentTaskId = "task_root_1",
        botId = "bot_main",
        kind = BotSubagentKind.COMPUTER_USE,
        title = "التحقق من توفر المواعيد في البوابة الإلكترونية",
        status = BotTaskStatus.RUNNING,
        statusLineAr = "عم يتحقق من جدول المواعيد المتاحة وياخذ لقطة تأكيد…",
        statusLineEn = "Checking available appointment slots and capturing snapshot…",
        progress = 85,
        currentTool = "browser",
        steps = listOf(
            BotTaskStepProgress("c1", "فتح بوابة المواعيد", "browser", "done"),
            BotTaskStepProgress("c2", "استخراج الأوقات المتاحة", "capture_screen", "running"),
        ),
        budget = BotSubagentBudget(stepsUsed = 6, maxSteps = 8),
        createdAt = 1_732_710_010_000L,
        updatedAt = 1_732_710_050_000L,
    ),
)

fun sampleSubagentTranscriptPages(subagentId: String): Pair<BotTranscriptPage, BotTranscriptPage> {
    val page1 = BotTranscriptPage(
        subagentId = subagentId,
        entries = listOf(
            BotTranscriptEntry(
                id = "${subagentId}_e1",
                seq = 1,
                kind = BotTranscriptEntryKind.MANAGER,
                title = "توجيه المهمة",
                text = "ابحث عن أفضل خيارات الشحن السريع وقارن الأسعار والمدة بمصادر موثّقة.",
                timestampMs = 1_732_710_000_000L,
            ),
            BotTranscriptEntry(
                id = "${subagentId}_e2",
                seq = 2,
                kind = BotTranscriptEntryKind.TOOL_CALL,
                title = "بحث الويب عن شركات الشحن",
                text = "تنفيذ دفعة بحث أولى لجمع الجداول الرسمية.",
                toolName = "web_search",
                timestampMs = 1_732_710_012_000L,
            ),
            BotTranscriptEntry(
                id = "${subagentId}_e3",
                seq = 3,
                kind = BotTranscriptEntryKind.TOOL_RESULT,
                title = "نتائج البحث الأولية",
                text = "تم العثور على ١٢ مصدراً موثّقاً لأسعار الشحن الداخلي والدولي.",
                toolName = "web_search",
                ok = true,
                durationMs = 1_450L,
                untrusted = true,
                timestampMs = 1_732_710_014_000L,
            ),
        ),
        page = 1,
        totalPages = 2,
        totalCount = 5,
        nextCursor = "cursor_p2",
        hasMore = true,
    )
    val page2 = BotTranscriptPage(
        subagentId = subagentId,
        entries = listOf(
            BotTranscriptEntry(
                id = "${subagentId}_e4",
                seq = 4,
                kind = BotTranscriptEntryKind.CRITIC,
                title = "مراجعة المراجِع",
                text = "المقارنة دقيقة وتم التحقق من تواريخ الأسعار قبل الإرسال للمدير.",
                ok = true,
                timestampMs = 1_732_710_040_000L,
            ),
            BotTranscriptEntry(
                id = "${subagentId}_e5",
                seq = 5,
                kind = BotTranscriptEntryKind.SUMMARY,
                title = "ملخص النتيجة",
                text = "تم تجهيز جدول مقارنة واضح بين ٣ شركات شحن مع أسرع خيار وأقل تكلفة.",
                ok = true,
                timestampMs = 1_732_710_055_000L,
            ),
        ),
        page = 2,
        totalPages = 2,
        totalCount = 5,
        nextCursor = null,
        hasMore = false,
    )
    return page1 to page2
}

// ── UI Components (Glass Style, Arabic-First RTL, English Toggle) ────────────

@Composable
private fun subagentAccentColor(kind: BotSubagentKind): Color = when (kind) {
    BotSubagentKind.EXECUTOR -> W.ink
    BotSubagentKind.COMPUTER_USE -> W.live
    BotSubagentKind.KNOWLEDGE -> W.emerald
    BotSubagentKind.RESEARCH -> Color(0xFF6366F1)
    BotSubagentKind.BUILD -> W.amber700
    BotSubagentKind.STUDIO -> Color(0xFF9333EA)
    BotSubagentKind.CRITIC -> W.amber
    BotSubagentKind.GENERAL -> W.muted
}

/**
 * Parallel subagent cards section (`P03-06`).
 * Renders a compact summary bar for active parallel slots (up to 3) plus individual glass cards
 * with Arabic status lines, live progress, «شو صار» transcript trigger, and ≤5s cancel action.
 */
@Composable
fun BotSubagentParallelSection(
    runs: List<BotSubagentRun>,
    modifier: Modifier = Modifier,
    comingSoon: Boolean = false,
    comingSoonAr: String? = null,
    comingSoonEn: String? = null,
    onCancel: (BotSubagentRun) -> Unit,
    onOpenTranscript: (BotSubagentRun) -> Unit,
    onRefresh: (() -> Unit)? = null,
) {
    val en = !Lang.rtl
    val ordered = remember(runs) { sortSubagentRuns(runs) }
    val activeCount = remember(ordered) { ordered.count { it.status.isActive } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bot_subagents_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ── Section header with live parallel badge ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Hub,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bs("المساعدون الفرعيون", "Parallel Sub-assistants"),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (activeCount > 0) {
                        bs(
                            "$activeCount شغّالين على التوازي (الحد الأقصى $BOT_SUBAGENT_MAX_PARALLEL)",
                            "$activeCount running in parallel (max $BOT_SUBAGENT_MAX_PARALLEL)",
                        )
                    } else {
                        bs("متابعة شغل المساعدين وسجل «شو صار»", "Track sub-assistant progress & transcripts")
                    },
                    color = W.muted,
                    fontSize = 11.sp,
                )
            }
            if (activeCount > 0) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(W.live.copy(alpha = if (IsDark) 0.18f else 0.10f))
                        .border(1.dp, W.live.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(W.live),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "$activeCount/$BOT_SUBAGENT_MAX_PARALLEL",
                        color = W.live,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (onRefresh != null) {
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = bs("تحديث المساعدين", "Refresh sub-assistants"),
                        tint = W.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // ── Quick parallel overview strip when 2+ subagents are present ──
        if (ordered.size >= 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ordered.forEach { run ->
                    val chipColor = when {
                        run.cancelling -> W.amber
                        run.status == BotTaskStatus.RUNNING -> W.live
                        run.status == BotTaskStatus.SUCCEEDED -> W.emerald
                        run.status == BotTaskStatus.FAILED -> W.rose
                        run.status == BotTaskStatus.WAITING_APPROVAL -> W.amber
                        else -> W.muted
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .najeGlass(radius = 999.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                            .clickable { onOpenTranscript(run) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(chipColor),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = run.kind.label(en),
                            color = Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        if (run.progress in 1..100) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${run.progress}%",
                                color = W.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        when {
            comingSoon && ordered.isEmpty() -> {
                BotComingSoonCard(
                    messageAr = comingSoonAr ?: "المساعدون الفرعيون قريباً على حسابك.",
                    messageEn = comingSoonEn ?: Loc.en("Parallel sub-assistants are coming soon."),
                )
            }
            ordered.isNotEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ordered.forEach { run ->
                        BotSubagentProgressCard(
                            run = run,
                            onCancel = { onCancel(run) },
                            onOpenTranscript = { onOpenTranscript(run) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Single glass-styled parallel subagent progress card (`P03-06`, `P03-11`).
 * Displays kind icon, Arabic status line, determinate/indeterminate progress bar,
 * budget/partial badge, «شو صار» transcript button, and bounded ≤5s «إيقاف» cancel button.
 */
@Composable
fun BotSubagentProgressCard(
    run: BotSubagentRun,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
    onOpenTranscript: (() -> Unit)? = null,
) {
    val en = !Lang.rtl
    val statusColor = when {
        run.cancelling -> W.amber
        run.status == BotTaskStatus.RUNNING -> W.live
        run.status == BotTaskStatus.WAITING_APPROVAL -> W.amber
        run.status == BotTaskStatus.SUCCEEDED && run.partialResult -> W.amber700
        run.status == BotTaskStatus.SUCCEEDED -> W.emerald
        run.status == BotTaskStatus.FAILED -> W.rose
        else -> W.muted
    }
    val kindAccent = subagentAccentColor(run.kind)

    val pulseAlpha = if (run.status == BotTaskStatus.RUNNING && !run.cancelling) {
        val inf = rememberInfiniteTransition(label = "subagentPulse_${run.id}")
        inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "subagentDotAlpha_${run.id}",
        ).value
    } else 1f

    // Live countdown helper while cancel is in flight (≤5s SLA visibility).
    var cancelRemainingSec by remember(run.id, run.cancelling, run.cancelRequestedAtMs) {
        mutableIntStateOf(5)
    }
    LaunchedEffect(run.id, run.cancelling, run.cancelRequestedAtMs) {
        if (!run.cancelling) return@LaunchedEffect
        val reqAt = run.cancelRequestedAtMs ?: System.currentTimeMillis()
        while (true) {
            val elapsed = (System.currentTimeMillis() - reqAt).coerceAtLeast(0L)
            val rem = (((BOT_SUBAGENT_CANCEL_DEADLINE_MS - elapsed) + 999L) / 1000L).toInt().coerceIn(0, 5)
            cancelRemainingSec = rem
            if (rem <= 0) break
            delay(250L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("subagent_card_${run.id}")
            .najeGlass(radius = 18.dp, lift = 8.dp)
            .animateContentSize()
            .padding(14.dp),
    ) {
        // ── Header: Kind icon badge + Title + Kind label + Status pill ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(kindAccent.copy(alpha = if (IsDark) 0.20f else 0.11f))
                    .border(1.dp, kindAccent.copy(alpha = 0.30f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = run.kind.icon(),
                    contentDescription = null,
                    tint = if (IsDark && run.kind == BotSubagentKind.EXECUTOR) Ink else kindAccent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = run.displayTitle(en),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = run.kind.label(en),
                        color = W.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                    run.budget?.stepsLabel(en)?.let { stepText ->
                        Text("·", color = W.muted, fontSize = 11.sp)
                        Text(
                            text = stepText,
                            color = W.muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            val statusBadgeText = when {
                run.cancelling -> bs("جاري الإيقاف…", "Stopping…")
                run.partialResult && run.status == BotTaskStatus.SUCCEEDED -> bs("نتيجة جزئية", "Partial")
                else -> Loc.pick(run.status.labelAr(), run.status.labelEn())
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(statusColor.copy(alpha = if (IsDark) 0.18f else 0.11f))
                    .border(1.dp, statusColor.copy(alpha = 0.34f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = statusBadgeText,
                    color = statusColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        // ── Progress bar & percentage row ──
        if (run.status.isActive || run.progress in 1..99) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (run.progress > 0) {
                    val animProgress by animateFloatAsState(
                        targetValue = (run.progress / 100f).coerceIn(0f, 1f),
                        animationSpec = tween(260),
                        label = "subagentProgress_${run.id}",
                    )
                    LinearProgressIndicator(
                        progress = { animProgress },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = statusColor,
                        trackColor = W.zinc100,
                    )
                    Text(
                        text = "${run.progress}%",
                        color = Ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = statusColor,
                        trackColor = W.zinc100,
                    )
                }
            }
        }

        // ── Arabic status line well ──
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = run.displayStatusLine(en),
                color = Ink,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("subagent_status_${run.id}"),
            )
            if (run.currentTool.isNotBlank() && run.status.isActive && !run.cancelling) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Build,
                        contentDescription = null,
                        tint = W.muted,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = bs("الأداة الحالية: ", "Active tool: ") + localizeBotToolName(run.currentTool, en),
                        color = W.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (run.partialResult) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = W.amber700,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = bs("توقف عند سقف الميزانية مع حفظ النتيجة الجزئية.", "Stopped at budget limit with partial result."),
                        color = W.amber700,
                        fontSize = 11.sp,
                    )
                }
            }
        }

        // ── Friendly Arabic error box when failed ──
        val errorMsg = sanitizeBotCopy(Loc.pickOrNull(run.errorAr, run.errorEn ?: run.errorAr))
        val hintMsg = sanitizeBotCopy(Loc.pickOrNull(run.nextStepAr, run.nextStepEn ?: run.nextStepAr))
        if (run.status == BotTaskStatus.FAILED && errorMsg.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                    .padding(9.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = W.rose,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(15.dp),
                )
                Spacer(Modifier.width(7.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(errorMsg, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    if (hintMsg.isNotBlank()) {
                        Text(hintMsg, color = W.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }

        // ── Action Row: «شو صار» (Transcript) + «إيقاف» (Cancel ≤5s) ──
        val showTranscript = run.hasTranscript && onOpenTranscript != null
        val showCancel = (run.status.isActive || run.cancelling) && onCancel != null
        if (showTranscript || showCancel) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showTranscript) {
                    SubagentActionButton(
                        label = bs("شو صار", "What happened"),
                        icon = Icons.Outlined.Article,
                        danger = false,
                        enabled = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subagent_transcript_btn_${run.id}"),
                        onClick = onOpenTranscript!!,
                    )
                }
                if (showCancel) {
                    val cancelLabel = if (run.cancelling) {
                        bs("جاري الإيقاف (${cancelRemainingSec}ث)…", "Stopping (${cancelRemainingSec}s)…")
                    } else {
                        bs("إيقاف", "Cancel")
                    }
                    SubagentActionButton(
                        label = cancelLabel,
                        icon = Icons.Outlined.StopCircle,
                        danger = true,
                        enabled = run.canCancel,
                        loading = run.cancelling,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subagent_cancel_btn_${run.id}"),
                        onClick = onCancel!!,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubagentActionButton(
    label: String,
    icon: ImageVector,
    danger: Boolean,
    enabled: Boolean,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = W.zinc100
    val fg = if (danger) W.rose else Ink
    val edge = W.line.copy(alpha = .6f)

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, edge, RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = fg,
            )
        } else {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── «شو صار» Paged Transcript Sheet (P03-11) ─────────────────────────────────

/**
 * «شو صار» modal sheet displaying a subagent's readable transcript with pagination.
 * Supports both cursor-based and page-based server paging, plus graceful «قريباً» fallback
 * and optional custom [fetchPage] loader for preview/testing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotSubagentTranscriptSheet(
    run: BotSubagentRun,
    preview: Boolean = false,
    fetchPage: (suspend (subagentId: String, cursor: String?, page: Int) -> BotApiResult<BotTranscriptPage>)? = null,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val en = !Lang.rtl

    var entries by remember(run.id) { mutableStateOf<List<BotTranscriptEntry>>(emptyList()) }
    var currentPage by remember(run.id) { mutableIntStateOf(0) }
    var totalPages by remember(run.id) { mutableStateOf<Int?>(null) }
    var totalCount by remember(run.id) { mutableStateOf<Int?>(null) }
    var nextCursor by remember(run.id) { mutableStateOf<String?>(null) }
    var hasMore by remember(run.id) { mutableStateOf(false) }
    var loadingInitial by remember(run.id) { mutableStateOf(true) }
    var loadingMore by remember(run.id) { mutableStateOf(false) }
    var comingSoon by remember(run.id) { mutableStateOf(false) }
    var comingSoonMsg by remember(run.id) { mutableStateOf<Pair<String, String>?>(null) }
    var error by remember(run.id) { mutableStateOf<BotArabicError?>(null) }
    var activeFilter by remember(run.id) { mutableStateOf(BotTranscriptFilter.ALL) }

    val localFallbackEntries = remember(run.id, run.steps, run.summaryAr, run.errorAr) {
        buildLocalFallbackTranscript(run)
    }

    suspend fun loadPage(reset: Boolean) {
        val targetPage = if (reset) 1 else (currentPage + 1).coerceAtLeast(1)
        val cursorArg = if (reset) null else nextCursor
        if (reset) {
            loadingInitial = true
            error = null
            comingSoon = false
        } else {
            if (loadingMore || !hasMore) return
            loadingMore = true
            error = null
        }

        val res: BotApiResult<BotTranscriptPage> = when {
            fetchPage != null -> fetchPage(run.id, cursorArg, targetPage)
            preview -> {
                val (p1, p2) = sampleSubagentTranscriptPages(run.id)
                BotApiResult.Success(if (targetPage <= 1) p1 else p2)
            }
            else -> BotApi.getSubagentTranscript(
                subagentId = run.id,
                cursor = cursorArg,
                page = targetPage,
                limit = BOT_TRANSCRIPT_PAGE_SIZE,
            )
        }

        when (res) {
            is BotApiResult.Success -> {
                val pageData = res.data
                comingSoon = false
                entries = if (reset) pageData.entries else mergeTranscriptPages(entries, pageData.entries)
                currentPage = pageData.page.coerceAtLeast(targetPage)
                totalPages = pageData.totalPages ?: totalPages
                totalCount = pageData.totalCount ?: totalCount
                nextCursor = pageData.nextCursor
                hasMore = pageData.hasMore
            }
            is BotApiResult.ComingSoon -> {
                comingSoon = true
                comingSoonMsg = res.messageAr to res.messageEn
                hasMore = false
            }
            is BotApiResult.Error -> {
                error = res.error
            }
        }
        loadingInitial = false
        loadingMore = false
    }

    LaunchedEffect(run.id, preview) {
        loadPage(reset = true)
    }

    val filteredEntries = remember(entries, activeFilter) {
        entries.filter { activeFilter.matches(it) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .testTag("bot_transcript_sheet")
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // ── Sheet Header: «شو صار» + Subagent metadata + Actions ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bs("شو صار", "What happened"),
                        color = Ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${run.kind.label(en)} · ${run.displayTitle(en)}",
                        color = W.muted,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(6.dp))
                if (entries.isNotEmpty() || localFallbackEntries.isNotEmpty()) {
                    IconButton(
                        modifier = Modifier.floatingCircle(),
                        onClick = {
                            val listToCopy = entries.ifEmpty { localFallbackEntries }
                            val text = formatTranscriptForClipboard(run, listToCopy, en)
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("naje_subagent_transcript", text))
                            Toast.makeText(
                                ctx,
                                bs("تم نسخ السجل", "Transcript copied"),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = bs("نسخ السجل", "Copy transcript"),
                            tint = Ink,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { scope.launch { loadPage(reset = true) } },
                    enabled = !loadingInitial && !loadingMore,
                    modifier = Modifier.floatingCircle(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = bs("تحديث", "Refresh"),
                        tint = Ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // ── Filter chips ──
            if (entries.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BotTranscriptFilter.entries.forEach { f ->
                        val selected = f == activeFilter
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) NajeAccent.color else W.groupedCard)
                                .border(
                                    1.dp,
                                    if (selected) NajeAccent.color else W.line.copy(alpha = .6f),
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { activeFilter = f }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = f.label(en),
                                color = if (selected) NajeAccent.onColor else Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            if (loadingInitial) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp)),
                    color = Ink,
                    trackColor = W.zinc100,
                )
            }

            // ── Error banner with retry ──
            error?.let { err ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                        .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(err.message(en), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(err.nextStep(en), color = W.muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = { scope.launch { loadPage(reset = entries.isEmpty()) } }) {
                        Text(bs("إعادة المحاولة", "Retry"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // ── Body: ComingSoon / Empty / Paged LazyColumn ──
            when {
                comingSoon && entries.isEmpty() -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item {
                            BotComingSoonCard(
                                messageAr = comingSoonMsg?.first ?: "سجل «شو صار» الكامل قريباً على حسابك.",
                                messageEn = comingSoonMsg?.second ?: Loc.en("Full sub-assistant transcript is coming soon."),
                            )
                        }
                        if (localFallbackEntries.isNotEmpty()) {
                            item {
                                Text(
                                    // Honest label: this is the local step fallback, not the full server transcript.
                                    text = bs("السجل الكامل غير متاح — آخر الخطوات المستلمة:", "Full transcript unavailable — latest received steps:"),
                                    color = W.muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            items(localFallbackEntries, key = { it.id }) { entry ->
                                BotTranscriptEntryCard(entry = entry, en = en)
                            }
                        }
                    }
                }

                !loadingInitial && filteredEntries.isEmpty() && error == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .najeGlass(radius = 18.dp, lift = 6.dp)
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.Article, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (activeFilter == BotTranscriptFilter.ALL) {
                                bs("لا توجد تفاصيل مسجّلة بعد", "No transcript entries yet")
                            } else {
                                bs("لا توجد عناصر ضمن هذا الفلتر", "No entries match this filter")
                            },
                            color = Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = bs("تظهر خطوات وأدوات المساعد هنا أولاً بأول.", "Steps and tool calls will appear here as the sub-assistant works."),
                            color = W.muted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("bot_transcript_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 26.dp),
                    ) {
                        items(filteredEntries, key = { it.id }) { entry ->
                            BotTranscriptEntryCard(entry = entry, en = en)
                        }

                        // ── Pagination Footer ──
                        item(key = "transcript_pager_footer") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val pageSummary = buildString {
                                    if (totalPages != null && totalPages!! > 0) {
                                        append(bs("صفحة $currentPage من $totalPages", "Page $currentPage of $totalPages"))
                                    } else if (currentPage > 0) {
                                        append(bs("صفحة $currentPage", "Page $currentPage"))
                                    }
                                    val shown = entries.size
                                    val tot = totalCount
                                    if (tot != null && tot >= shown) {
                                        if (isNotEmpty()) append(" · ")
                                        append(bs("$shown من $tot عنصر", "$shown of $tot entries"))
                                    } else if (shown > 0) {
                                        if (isNotEmpty()) append(" · ")
                                        append(bs("$shown عنصر", "$shown entries"))
                                    }
                                }
                                if (pageSummary.isNotBlank()) {
                                    Text(
                                        text = pageSummary,
                                        color = W.muted,
                                        fontSize = 11.sp,
                                    )
                                }

                                if (hasMore) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .testTag("bot_transcript_load_more")
                                            .clip(RoundedCornerShape(999.dp))
                                            .najeGlass(radius = 999.dp, lift = 4.dp)
                                            .clickable(enabled = !loadingMore) {
                                                scope.launch { loadPage(reset = false) }
                                            },
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (loadingMore) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = Ink,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = bs("جاري تحميل الصفحة التالية…", "Loading next page…"),
                                                color = Ink,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        } else {
                                            Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = bs("تحميل المزيد", "Load more"),
                                                color = Ink,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                } else if (!loadingInitial && entries.isNotEmpty()) {
                                    Text(
                                        text = bs("نهاية السجل", "End of transcript"),
                                        color = W.muted,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotTranscriptEntryCard(
    entry: BotTranscriptEntry,
    en: Boolean,
) {
    val tint = when (entry.kind) {
        BotTranscriptEntryKind.ERROR -> W.rose
        BotTranscriptEntryKind.TOOL_RESULT -> if (entry.ok == false) W.rose else W.emerald
        BotTranscriptEntryKind.SUMMARY -> W.emerald
        BotTranscriptEntryKind.CRITIC, BotTranscriptEntryKind.BUDGET -> W.amber700
        BotTranscriptEntryKind.TOOL_CALL -> W.live
        else -> Ink
    }
    var expanded by remember(entry.id) { mutableStateOf(false) }
    val longText = entry.text.length > 220

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 14.dp, lift = 2.dp, variant = NajeGlassVariant.WELL)
            .clickable(enabled = longText) { expanded = !expanded }
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = entry.kind.icon(),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = entry.kind.label(en),
                color = tint,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            entry.toolName?.takeIf { it.isNotBlank() }?.let { tool ->
                Text(
                    text = localizeBotToolName(tool, en),
                    color = Ink,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(W.zinc100)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    maxLines = 1,
                )
            }
            if (entry.untrusted) {
                Text(
                    text = bs("محتوى خارجي", "External"),
                    color = W.amber700,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(W.amber.copy(alpha = if (IsDark) 0.18f else 0.12f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.weight(1f))
            entry.durationMs?.takeIf { it > 0L }?.let { ms ->
                val durLabel = if (ms >= 1000L) {
                    val sec = String.format(java.util.Locale.US, "%.1f", ms / 1000.0)
                    Loc.pick("${sec}ث", "${sec}s", en)
                } else {
                    Loc.pick("${ms}م.ث", "${ms}ms", en)
                }
                Text(text = durLabel, color = W.muted, fontSize = 10.sp)
            }
            entry.timestampMs?.takeIf { it > 0L }?.let { ts ->
                val formatted = remember(ts) {
                    runCatching { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ts)) }.getOrDefault("")
                }
                if (formatted.isNotBlank()) {
                    Text(text = formatted, color = W.muted, fontSize = 10.sp)
                }
            }
        }

        if (entry.title.isNotBlank()) {
            Text(
                text = entry.title,
                color = Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (entry.text.isNotBlank() && entry.text != entry.title) {
            Text(
                text = entry.text,
                color = if (entry.title.isNotBlank()) W.muted else Ink,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
            )
            if (longText) {
                Text(
                    text = if (expanded) bs("عرض أقل", "Show less") else bs("عرض الكل", "Show more"),
                    color = Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

// ── Live Stateful Host (used inside BotBetaSheet or chat hosts) ──────────────

/**
 * Stateful container managing server fetches, ≤5s cancel SLA, and «شو صار» transcript sheet
 * for parallel subagents (`P03-06`, `P03-11`).
 */
@Composable
fun BotSubagentsPanel(
    streamSubagents: Map<String, BotSubagentRun>,
    preview: Boolean = false,
    botId: String? = null,
    modifier: Modifier = Modifier,
    onSubagentUpdated: (BotSubagentRun) -> Unit = {},
    onError: (BotArabicError) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var fetchedRuns by remember(botId, preview) {
        mutableStateOf<Map<String, BotSubagentRun>>(
            if (preview) sampleParallelSubagentRuns().associateBy { it.id } else emptyMap(),
        )
    }
    var localOverrides by remember(botId) { mutableStateOf<Map<String, BotSubagentRun>>(emptyMap()) }
    var comingSoon by remember(botId) { mutableStateOf(false) }
    var comingSoonMsg by remember(botId) { mutableStateOf<Pair<String, String>?>(null) }
    var selectedTranscriptRun by remember { mutableStateOf<BotSubagentRun?>(null) }

    fun refreshSubagents() {
        if (preview) return
        scope.launch {
            when (val res = BotApi.listSubagents(botId = botId)) {
                is BotApiResult.Success -> {
                    comingSoon = false
                    fetchedRuns = res.data.associateBy { it.id }
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = true
                    comingSoonMsg = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> onError(res.error)
            }
        }
    }

    LaunchedEffect(botId, preview) {
        if (!preview) refreshSubagents()
    }

    val mergedRuns = remember(fetchedRuns, streamSubagents, localOverrides) {
        val m1 = mergeSubagentRuns(fetchedRuns, streamSubagents.values.toList())
        val m2 = mergeSubagentRuns(m1, localOverrides.values.toList())
        sortSubagentRuns(m2.values)
    }

    // Hide the panel if nothing is loaded yet and the server has no subagents (except in preview or explicit comingSoon).
    if (mergedRuns.isNotEmpty() || comingSoon || preview) {
        BotSubagentParallelSection(
            runs = mergedRuns,
            modifier = modifier,
            comingSoon = comingSoon && mergedRuns.isEmpty(),
            comingSoonAr = comingSoonMsg?.first,
            comingSoonEn = comingSoonMsg?.second,
            onRefresh = if (!preview) ({ refreshSubagents() }) else null,
            onOpenTranscript = { run -> selectedTranscriptRun = run },
            onCancel = { run ->
                if (!run.canCancel) return@BotSubagentParallelSection
                val now = System.currentTimeMillis()
                val optimistic = run.copy(cancelling = true, cancelRequestedAtMs = now)
                localOverrides = localOverrides + (run.id to optimistic)
                onSubagentUpdated(optimistic)

                if (preview) {
                    scope.launch {
                        delay(450L)
                        val stopped = optimistic.copy(
                            status = BotTaskStatus.CANCELLED,
                            cancelling = false,
                            cancelRequestedAtMs = null,
                            statusLineAr = "تم الإيقاف بناءً على طلبك.",
                            statusLineEn = "Stopped by your request.",
                            updatedAt = System.currentTimeMillis(),
                        )
                        localOverrides = localOverrides + (run.id to stopped)
                        onSubagentUpdated(stopped)
                    }
                } else {
                    scope.launch {
                        when (val res = BotApi.cancelSubagent(run.id, deadlineMs = BOT_SUBAGENT_CANCEL_DEADLINE_MS)) {
                            is BotApiResult.Success -> {
                                when (val outcome = foldSubagentCancelResult(optimistic, res.data)) {
                                    is SubagentCancelOutcome.Confirmed -> {
                                        localOverrides = localOverrides + (run.id to outcome.run)
                                        onSubagentUpdated(outcome.run)
                                    }
                                    is SubagentCancelOutcome.NotConfirmed -> {
                                        localOverrides = localOverrides + (run.id to outcome.reverted)
                                        onError(BotArabicErrors.resolve(code = "cancel_not_confirmed", serverErrorAr = res.data.messageAr))
                                        return@launch
                                    }
                                }
                            }
                            is BotApiResult.ComingSoon -> {
                                val reverted = optimistic.copy(cancelling = false, cancelRequestedAtMs = null)
                                localOverrides = localOverrides + (run.id to reverted)
                                comingSoon = true
                                comingSoonMsg = res.messageAr to res.messageEn
                            }
                            is BotApiResult.Error -> {
                                val reverted = optimistic.copy(cancelling = false, cancelRequestedAtMs = null)
                                localOverrides = localOverrides + (run.id to reverted)
                                onError(res.error)
                            }
                        }
                    }
                }
            },
        )
    }

    selectedTranscriptRun?.let { run ->
        BotSubagentTranscriptSheet(
            run = mergedRuns.firstOrNull { it.id == run.id } ?: run,
            preview = preview,
            onDismiss = { selectedTranscriptRun = null },
        )
    }
}
