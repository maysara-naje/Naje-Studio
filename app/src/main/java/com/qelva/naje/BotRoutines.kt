package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Naje Bot Routines & Triggers management screen (P06-10, P06-09, P06-11).
 *
 * - Glass style (`Modifier.najeGlass`), Arabic-first RTL, English toggle (`!Lang.rtl`).
 * - Entry hidden unless `NAJE_BOT_*` feature flags are enabled by the server; shows Arabic «قريباً»
 *   whenever any server endpoint is missing or not enabled — never crashes.
 * - Never displays model or vendor names (all dynamic copy passes through [sanitizeBotCopy]).
 */

private fun br(ar: String, en: String): String = Loc.pick(ar, en)

const val DEFAULT_BOT_ROUTINE_TIMEZONE = "Asia/Hebron"
const val BOT_ROUTINE_RUNS_MAX = 50

// ── Routine Models (P06-10) ──────────────────────────────────────────────────

enum class BotRoutineTriggerType(
    val wire: String,
    val labelAr: String,
    val labelEn: String,
) {
    SCHEDULE("schedule", "جدولة", "Schedule"),
    ONE_SHOT("one_shot", "تذكير", "One-shot"),
    WEBHOOK("webhook", "Webhook", "Webhook"),
    WATCH("watch", "مراقبة", "Watch");

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)

    fun icon(): ImageVector = when (this) {
        SCHEDULE -> Icons.Outlined.Schedule
        ONE_SHOT -> Icons.Outlined.NotificationsActive
        WEBHOOK -> Icons.Outlined.Webhook
        WATCH -> Icons.Outlined.Visibility
    }

    @Composable
    fun accentColor(): Color = when (this) {
        SCHEDULE -> W.live
        ONE_SHOT -> W.amber
        WEBHOOK -> W.emerald
        WATCH -> Ink
    }

    companion object {
        fun fromWire(raw: String?, fallback: BotRoutineTriggerType = SCHEDULE): BotRoutineTriggerType =
            when (raw?.trim()?.lowercase()) {
                "schedule", "cron", "recurring", "periodic", "digest" -> SCHEDULE
                "one_shot", "oneshot", "one-shot", "reminder", "once" -> ONE_SHOT
                "webhook", "hook", "http_hook" -> WEBHOOK
                "watch", "watcher", "monitor", "price", "rss" -> WATCH
                else -> fallback
            }
    }
}

enum class BotRoutineStatus(
    val wire: String,
    val labelAr: String,
    val labelEn: String,
) {
    ACTIVE("active", "شغّال", "Active"),
    PAUSED("paused", "متوقّف", "Paused"),
    BUDGET_PAUSED("budget_paused", "موقوف للسقف", "Budget paused"),
    COMPLETED("completed", "مكتمل", "Completed");

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)

    @Composable
    fun toneColor(): Color = when (this) {
        ACTIVE -> W.emerald
        PAUSED -> W.amber
        BUDGET_PAUSED -> W.rose
        COMPLETED -> W.muted
    }

    companion object {
        fun fromWire(
            raw: String?,
            enabled: Boolean = true,
            budgetExceeded: Boolean = false,
            pausedReason: String? = null,
        ): BotRoutineStatus {
            val norm = raw?.trim()?.lowercase().orEmpty()
            val reason = pausedReason?.trim()?.lowercase().orEmpty()
            if (budgetExceeded || norm == "budget_paused" || norm == "budget_exceeded" || reason.contains("budget")) {
                return BUDGET_PAUSED
            }
            return when (norm) {
                "active", "running", "enabled", "scheduled" -> if (enabled) ACTIVE else PAUSED
                "paused", "disabled", "stopped", "inactive" -> PAUSED
                "completed", "done", "finished" -> COMPLETED
                else -> if (enabled) ACTIVE else PAUSED
            }
        }
    }
}

enum class BotRoutineFilter(
    val labelAr: String,
    val labelEn: String,
) {
    ALL("الكل", "All"),
    ACTIVE("شغّالة", "Active"),
    PAUSED("متوقّفة", "Paused"),
    WEBHOOK("Webhook", "Webhook");

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)

    @Composable
    fun accentColor(): Color = when (this) {
        ALL -> Ink
        ACTIVE -> W.emerald
        PAUSED -> W.amber
        WEBHOOK -> W.live
    }
}

enum class BotRoutineRunStatus(
    val wire: String,
    val labelAr: String,
    val labelEn: String,
) {
    SUCCEEDED("succeeded", "نجحت", "Succeeded"),
    FAILED("failed", "فشلت", "Failed"),
    RUNNING("running", "قيد التنفيذ", "Running"),
    BUDGET_EXCEEDED("budget_exceeded", "تجاوز السقف", "Budget cap"),
    CANCELLED("cancelled", "أُلغيت", "Cancelled"),
    UNKNOWN("unknown", "غير معروف", "Unknown");

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)

    @Composable
    fun toneColor(): Color = when (this) {
        SUCCEEDED -> W.emerald
        FAILED -> W.rose
        RUNNING -> W.live
        BUDGET_EXCEEDED -> W.amber
        CANCELLED -> W.muted
        UNKNOWN -> W.muted
    }

    fun icon(): ImageVector = when (this) {
        SUCCEEDED -> Icons.Outlined.CheckCircle
        FAILED -> Icons.Outlined.ErrorOutline
        RUNNING -> Icons.Outlined.Sync
        BUDGET_EXCEEDED -> Icons.Outlined.Savings
        CANCELLED -> Icons.Outlined.Cancel
        UNKNOWN -> Icons.Outlined.HelpOutline
    }

    companion object {
        fun fromWire(raw: String?): BotRoutineRunStatus = when (raw?.trim()?.lowercase()) {
            "succeeded", "success", "completed", "ok", "done" -> SUCCEEDED
            "failed", "error", "timed_out", "timeout" -> FAILED
            "running", "queued", "started", "in_progress", "pending" -> RUNNING
            "budget_exceeded", "skipped_budget", "budget_paused", "cap_exceeded" -> BUDGET_EXCEEDED
            "cancelled", "canceled", "skipped", "aborted" -> CANCELLED
            // Unknown/missing statuses must never read as success: they stay
            // uncounted by summarizeRoutineRuns and unlisted by the SUCCEEDED/FAILED filters.
            else -> UNKNOWN
        }
    }
}

enum class BotRoutineRunFilter(
    val labelAr: String,
    val labelEn: String,
) {
    ALL("الكل", "All"),
    SUCCEEDED("نجحت", "Succeeded"),
    FAILED("فشلت", "Failed");

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)
}

data class BotRoutineBudget(
    val dailyCap: Double? = null,
    val monthlyCap: Double? = null,
    val dailySpent: Double = 0.0,
    val monthlySpent: Double = 0.0,
    val autoPauseOnCap: Boolean = true,
    val exceeded: Boolean = false,
) {
    val hasAnyCap: Boolean
        get() = (dailyCap != null && dailyCap > 0.0) || (monthlyCap != null && monthlyCap > 0.0)

    val dailyRatio: Float
        get() {
            val cap = dailyCap ?: return 0f
            if (cap <= 0.0) return 0f
            return (dailySpent / cap).toFloat().coerceIn(0f, 1f)
        }

    val monthlyRatio: Float
        get() {
            val cap = monthlyCap ?: return 0f
            if (cap <= 0.0) return 0f
            return (monthlySpent / cap).toFloat().coerceIn(0f, 1f)
        }

    val isDailyExceeded: Boolean
        get() = dailyCap != null && dailyCap > 0.0 && dailySpent >= dailyCap

    val isMonthlyExceeded: Boolean
        get() = monthlyCap != null && monthlyCap > 0.0 && monthlySpent >= monthlyCap

    val isAnyExceeded: Boolean
        get() = exceeded || isDailyExceeded || isMonthlyExceeded
}

data class BotRoutineRunRecord(
    val id: String,
    val routineId: String = "",
    val status: BotRoutineRunStatus = BotRoutineRunStatus.UNKNOWN,
    val startedAt: Long = 0L,
    val finishedAt: Long = 0L,
    val durationMs: Long = 0L,
    val cost: Double = 0.0,
    val summary: String = "",
    val errorAr: String? = null,
    val errorEn: String? = null,
    val nextStepAr: String? = null,
    val triggerSource: String = "",
) {
    fun displaySummary(): String = sanitizeBotCopy(summary)

    fun displayError(en: Boolean = !Lang.rtl): String? {
        val raw = if (en) errorEn?.ifBlank { errorAr } else errorAr?.ifBlank { errorEn }
        return sanitizeBotCopy(raw).ifBlank { null }
    }

    fun displayNextStep(): String? = sanitizeBotCopy(nextStepAr).ifBlank { null }
}

data class BotRoutineRunSummary(
    val total: Int,
    val succeeded: Int,
    val failed: Int,
    val totalCost: Double,
)

data class BotRoutineRecord(
    val id: String,
    val botId: String = "",
    val name: String,
    val goal: String,
    val triggerType: BotRoutineTriggerType = BotRoutineTriggerType.SCHEDULE,
    val status: BotRoutineStatus = BotRoutineStatus.ACTIVE,
    val enabled: Boolean = true,
    val scheduleText: String = "",
    val cron: String = "",
    val timezone: String = DEFAULT_BOT_ROUTINE_TIMEZONE,
    val nextRunAt: Long = 0L,
    val lastRunAt: Long = 0L,
    val webhookUrl: String? = null,
    val webhookPath: String? = null,
    val webhookHeader: String = "X-Naje-Signature",
    val watchUrl: String? = null,
    val watchKind: String? = null,
    val budget: BotRoutineBudget = BotRoutineBudget(),
    val recentRuns: List<BotRoutineRunRecord> = emptyList(),
    val pausedReason: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val isPaused: Boolean
        get() = !enabled || status == BotRoutineStatus.PAUSED || status == BotRoutineStatus.BUDGET_PAUSED

    val isWebhookRoutine: Boolean
        get() = triggerType == BotRoutineTriggerType.WEBHOOK ||
            !webhookUrl.isNullOrBlank() ||
            !webhookPath.isNullOrBlank()

    fun resolvedWebhookUrl(apiBase: String = BuildConfig.API_BASE): String? =
        resolveRoutineWebhookUrl(this, apiBase = apiBase)

    fun displayName(): String = sanitizeBotCopy(name).ifBlank { id }
    fun displayGoal(): String = sanitizeBotCopy(goal)

    fun displaySchedule(en: Boolean = !Lang.rtl): String {
        val natural = sanitizeBotCopy(scheduleText)
        if (natural.isNotBlank()) return natural
        if (cron.isNotBlank()) return cron
        return when (triggerType) {
            BotRoutineTriggerType.WEBHOOK -> Loc.pick("يعمل عند وصول Webhook موقّع", "Triggered by signed webhook", en)
            BotRoutineTriggerType.ONE_SHOT -> Loc.pick("تذكير لمرة واحدة", "One-time reminder", en)
            BotRoutineTriggerType.WATCH -> Loc.pick("فحص مراقبة دوري", "Periodic watch check", en)
            BotRoutineTriggerType.SCHEDULE -> Loc.pick("روتين مجدول", "Scheduled routine", en)
        }
    }

    fun toDraft(): BotRoutineDraft = BotRoutineDraft(
        name = displayName(),
        goal = displayGoal(),
        triggerType = triggerType,
        scheduleText = scheduleText.ifBlank { cron },
        timezone = timezone.ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE },
        watchUrl = watchUrl.orEmpty(),
        watchKind = watchKind.orEmpty().ifBlank { "page" },
        dailyCapText = budget.dailyCap?.let { formatCapInput(it) }.orEmpty(),
        monthlyCapText = budget.monthlyCap?.let { formatCapInput(it) }.orEmpty(),
        autoPauseOnCap = budget.autoPauseOnCap,
    )
}

data class BotRoutineDraft(
    val name: String = "",
    val goal: String = "",
    val triggerType: BotRoutineTriggerType = BotRoutineTriggerType.SCHEDULE,
    val scheduleText: String = "",
    val timezone: String = defaultBotRoutineTimezone(),
    val watchUrl: String = "",
    val watchKind: String = "page",
    val dailyCapText: String = "",
    val monthlyCapText: String = "",
    val autoPauseOnCap: Boolean = true,
) {
    fun toFallbackRecord(id: String, botId: String = ""): BotRoutineRecord {
        val now = System.currentTimeMillis()
        val daily = parseOptionalBudgetCap(dailyCapText).getOrNull()
        val monthly = parseOptionalBudgetCap(monthlyCapText).getOrNull()
        return BotRoutineRecord(
            id = id,
            botId = botId,
            name = sanitizeBotCopy(name.trim()),
            goal = sanitizeBotCopy(goal.trim()),
            triggerType = triggerType,
            status = BotRoutineStatus.ACTIVE,
            enabled = true,
            scheduleText = scheduleText.trim(),
            timezone = timezone.trim().ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE },
            watchUrl = watchUrl.trim().takeIf { it.isNotEmpty() },
            watchKind = watchKind.trim().takeIf { it.isNotEmpty() },
            budget = BotRoutineBudget(
                dailyCap = daily,
                monthlyCap = monthly,
                autoPauseOnCap = autoPauseOnCap,
            ),
            createdAt = now,
            updatedAt = now,
        )
    }
}

data class BotRoutineValidation(
    val valid: Boolean,
    val errorsAr: List<String> = emptyList(),
    val errorsEn: List<String> = emptyList(),
)

data class BotRoutineTimezoneOption(
    val id: String,
    val labelAr: String,
    val labelEn: String,
) {
    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)
}

data class BotRoutineSchedulePreset(
    val phraseAr: String,
    val phraseEn: String,
    val triggerType: BotRoutineTriggerType = BotRoutineTriggerType.SCHEDULE,
) {
    fun phrase(en: Boolean = !Lang.rtl): String = Loc.pick(phraseAr, phraseEn, en)
}

val BOT_ROUTINE_TIMEZONES: List<BotRoutineTimezoneOption> = listOf(
    BotRoutineTimezoneOption("Asia/Hebron", "الخليل / فلسطين", "Hebron / Palestine"),
    BotRoutineTimezoneOption("Asia/Riyadh", "الرياض", "Riyadh"),
    BotRoutineTimezoneOption("Asia/Dubai", "دبي", "Dubai"),
    BotRoutineTimezoneOption("Africa/Cairo", "القاهرة", "Cairo"),
    BotRoutineTimezoneOption("Asia/Amman", "عمّان", "Amman"),
    BotRoutineTimezoneOption("Asia/Baghdad", "بغداد", "Baghdad"),
    BotRoutineTimezoneOption("Asia/Kuwait", "الكويت", "Kuwait"),
    BotRoutineTimezoneOption("Asia/Qatar", "الدوحة", "Doha"),
    BotRoutineTimezoneOption("Asia/Beirut", "بيروت", "Beirut"),
    BotRoutineTimezoneOption("Africa/Casablanca", "الدار البيضاء", "Casablanca"),
    BotRoutineTimezoneOption("Europe/London", "لندن", "London"),
    BotRoutineTimezoneOption("America/New_York", "نيويورك", "New York"),
    BotRoutineTimezoneOption("UTC", "التوقيت العالمي UTC", "UTC"),
)

val BOT_ROUTINE_SCHEDULE_PRESETS: List<BotRoutineSchedulePreset> = listOf(
    BotRoutineSchedulePreset("كل يوم ٨ الصبح", "Every day at 8:00 AM", BotRoutineTriggerType.SCHEDULE),
    BotRoutineSchedulePreset("كل خميس ٩ الصبح", "Every Thursday at 9:00 AM", BotRoutineTriggerType.SCHEDULE),
    BotRoutineSchedulePreset("أول يوم بكل شهر", "First day of every month", BotRoutineTriggerType.SCHEDULE),
    BotRoutineSchedulePreset("كل ساعتين", "Every 2 hours", BotRoutineTriggerType.SCHEDULE),
    BotRoutineSchedulePreset("بعد ساعتين", "In 2 hours", BotRoutineTriggerType.ONE_SHOT),
    BotRoutineSchedulePreset("بكرا ٨ الصبح", "Tomorrow at 8:00 AM", BotRoutineTriggerType.ONE_SHOT),
)

private val IANA_ZONE_REGEX = Regex("""^(?:UTC|GMT|[A-Za-z_]+/[A-Za-z0-9_+-]+(?:/[A-Za-z0-9_+-]+)?)$""")
private val CRON_FIVE_FIELD_REGEX = Regex("""^[\d*/,-]+\s+[\d*/,-]+\s+[\d*/,-]+\s+[\d*/,-]+\s+[\d*/,-]+$""")

fun defaultBotRoutineTimezone(): String {
    val raw = runCatching { TimeZone.getDefault().id }.getOrNull()?.trim().orEmpty()
    return if (raw.isNotEmpty() && isValidIanaTimezone(raw)) raw else DEFAULT_BOT_ROUTINE_TIMEZONE
}

fun isValidIanaTimezone(zone: String): Boolean {
    val clean = zone.trim()
    if (clean.isEmpty() || !IANA_ZONE_REGEX.matches(clean)) return false
    val available = TimeZone.getAvailableIDs()
    if (available.isEmpty()) return true
    return clean in available || clean == DEFAULT_BOT_ROUTINE_TIMEZONE || clean == "UTC"
}

/**
 * Provides an instant human-readable schedule preview hint for Arabic/English natural language
 * or 5-field cron expressions while the server performs authoritative schedule compilation.
 */
fun describeScheduleHint(
    scheduleText: String,
    triggerType: BotRoutineTriggerType,
    en: Boolean = !Lang.rtl,
): String {
    val clean = normalizeArabicDigits(scheduleText.trim())
    if (clean.isEmpty()) {
        return when (triggerType) {
            BotRoutineTriggerType.WEBHOOK -> Loc.pick("يعمل فور وصول طلب Webhook موقّع للرابط.", "Runs whenever a signed webhook hits its endpoint.", en)
            BotRoutineTriggerType.ONE_SHOT -> Loc.pick("مثال: «بعد ساعتين» أو «بكرا ٨ الصبح»", "Example: \"In 2 hours\" or \"Tomorrow 8 AM\"", en)
            BotRoutineTriggerType.WATCH -> Loc.pick("مثال: «كل ساعتين» أو «كل يوم ٩ الصبح»", "Example: \"Every 2 hours\" or \"Every day 9 AM\"", en)
            BotRoutineTriggerType.SCHEDULE -> Loc.pick("مثال: «كل خميس ٩ الصبح» أو «أول يوم بكل شهر» أو «0 8 * * *»", "Example: \"Every Thursday 9 AM\" or \"0 8 * * *\"", en)
        }
    }
    if (CRON_FIVE_FIELD_REGEX.matches(clean)) {
        return Loc.pick("تعبير Cron صالح ($clean)", "Cron expression recognized ($clean)", en)
    }
    val lower = clean.lowercase()
    return when {
        lower.contains("أول يوم") || lower.contains("اول يوم") || lower.contains("first day") ->
            Loc.pick("شهرياً في أول يوم من كل شهر", "Monthly on day 1", en)
        lower.contains("كل خميس") || lower.contains("every thursday") ->
            Loc.pick("أسبوعياً كل يوم خميس", "Weekly every Thursday", en)
        lower.contains("كل جمعة") || lower.contains("كل جمعه") || lower.contains("every friday") ->
            Loc.pick("أسبوعياً كل يوم جمعة", "Weekly every Friday", en)
        lower.contains("كل أحد") || lower.contains("كل احد") || lower.contains("every sunday") ->
            Loc.pick("أسبوعياً كل يوم أحد", "Weekly every Sunday", en)
        lower.contains("كل يوم") || lower.contains("يومياً") || lower.contains("يوميا") || lower.contains("every day") || lower.contains("daily") ->
            Loc.pick("جدول يومي متكرر", "Daily recurring schedule", en)
        lower.contains("كل ساعة") || lower.contains("كل ساعه") || lower.contains("every hour") || lower.contains("hourly") ->
            Loc.pick("جدول متكرر كل ساعة", "Hourly recurring schedule", en)
        lower.contains("كل ساعتين") || lower.contains("every 2 hours") ->
            Loc.pick("يتكرر كل ساعتين", "Repeats every 2 hours", en)
        lower.contains("بعد ") || lower.startsWith("in ") || lower.contains("بكرا") || lower.contains("غداً") || lower.contains("tomorrow") ->
            Loc.pick("تذكير لمرة واحدة بالموعد المحدد", "One-shot reminder time", en)
        else ->
            Loc.pick("صيغة طبيعية — سيحلّلها المجدول حسب منطقتك", "Natural-language schedule (parsed by server)", en)
    }
}

private fun normalizeArabicDigits(input: String): String {
    if (input.isEmpty()) return input
    val sb = StringBuilder(input.length)
    for (c in input) {
        when (c) {
            in '٠'..'٩' -> sb.append(('0'.code + (c.code - '٠'.code)).toChar())
            in '۰'..'۹' -> sb.append(('0'.code + (c.code - '۰'.code)).toChar())
            else -> sb.append(c)
        }
    }
    return sb.toString()
}

/** Parses an optional numeric budget cap (blank -> null/unlimited; negative or invalid -> failure). */
fun parseOptionalBudgetCap(raw: String): Result<Double?> {
    val clean = normalizeArabicDigits(raw.trim()).replace(",", ".")
    if (clean.isEmpty()) return Result.success(null)
    val parsed = clean.toDoubleOrNull()
        ?: return Result.failure(IllegalArgumentException("invalid_number"))
    if (parsed <= 0.0 || parsed.isNaN() || parsed.isInfinite()) {
        return Result.failure(IllegalArgumentException("non_positive"))
    }
    return Result.success(parsed)
}

internal fun formatCapInput(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)

fun formatRoutinePoints(value: Double, en: Boolean = !Lang.rtl): String {
    val num = if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)
    return Loc.pick("$num نقطة", "$num pts", en)
}

fun normalizeRoutineRuns(runs: List<BotRoutineRunRecord>): List<BotRoutineRunRecord> =
    runs.sortedByDescending { it.startedAt }.take(BOT_ROUTINE_RUNS_MAX)

fun filterRoutineRuns(
    runs: List<BotRoutineRunRecord>,
    filter: BotRoutineRunFilter = BotRoutineRunFilter.ALL,
): List<BotRoutineRunRecord> = when (filter) {
    BotRoutineRunFilter.ALL -> runs
    BotRoutineRunFilter.SUCCEEDED -> runs.filter { it.status == BotRoutineRunStatus.SUCCEEDED }
    BotRoutineRunFilter.FAILED -> runs.filter {
        it.status == BotRoutineRunStatus.FAILED || it.status == BotRoutineRunStatus.BUDGET_EXCEEDED
    }
}

fun summarizeRoutineRuns(runs: List<BotRoutineRunRecord>): BotRoutineRunSummary = BotRoutineRunSummary(
    total = runs.size,
    succeeded = runs.count { it.status == BotRoutineRunStatus.SUCCEEDED },
    failed = runs.count { it.status == BotRoutineRunStatus.FAILED || it.status == BotRoutineRunStatus.BUDGET_EXCEEDED },
    totalCost = runs.sumOf { it.cost.coerceAtLeast(0.0) },
)

fun validateBotRoutineDraft(draft: BotRoutineDraft): BotRoutineValidation {
    val errsAr = mutableListOf<String>()
    val errsEn = mutableListOf<String>()

    if (draft.name.trim().length < 2) {
        errsAr += "اسم الروتين يجب أن يكون حرفين على الأقل."
        errsEn += "Routine name must be at least 2 characters."
    }
    if (draft.goal.trim().length < 3) {
        errsAr += "اكتب هدفاً واضحاً لما سيفعله المساعد في هذا الروتين."
        errsEn += "Enter a clear goal for what the assistant should do."
    }
    if (draft.triggerType != BotRoutineTriggerType.WEBHOOK && draft.scheduleText.trim().length < 2) {
        errsAr += "أدخل موعداً أو صيغة جدول (مثلاً: كل يوم ٨ الصبح)."
        errsEn += "Enter a natural-language schedule or cron expression."
    }
    if (!isValidIanaTimezone(draft.timezone)) {
        errsAr += "المنطقة الزمنية غير صالحة (مثال: Asia/Hebron)."
        errsEn += "Invalid IANA timezone (example: Asia/Hebron)."
    }
    if (draft.triggerType == BotRoutineTriggerType.WATCH) {
        val url = draft.watchUrl.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            errsAr += "رابط المراقبة يجب أن يبدأ بـ https:// أو http://."
            errsEn += "Watch URL must start with https:// or http://."
        }
    }
    val dailyParsed = parseOptionalBudgetCap(draft.dailyCapText)
    if (dailyParsed.isFailure) {
        errsAr += "السقف اليومي يجب أن يكون رقماً موجباً أو فارغاً بدون حد."
        errsEn += "Daily budget cap must be a positive number or left blank."
    }
    val monthlyParsed = parseOptionalBudgetCap(draft.monthlyCapText)
    if (monthlyParsed.isFailure) {
        errsAr += "السقف الشهري يجب أن يكون رقماً موجباً أو فارغاً بدون حد."
        errsEn += "Monthly budget cap must be a positive number or left blank."
    }
    val dailyCap = dailyParsed.getOrNull()
    val monthlyCap = monthlyParsed.getOrNull()
    if (dailyCap != null && monthlyCap != null && monthlyCap < dailyCap) {
        errsAr += "السقف الشهري يجب أن يكون أكبر من أو يساوي السقف اليومي."
        errsEn += "Monthly cap must be greater than or equal to the daily cap."
    }
    return BotRoutineValidation(errsAr.isEmpty(), errsAr, errsEn)
}

// ── JSON Serialization & Parsing ─────────────────────────────────────────────

fun buildBotRoutinePayload(draft: BotRoutineDraft, botId: String? = null): JSONObject {
    val cleanZone = draft.timezone.trim().ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE }
    val cleanSchedule = draft.scheduleText.trim()
    val dailyCap = parseOptionalBudgetCap(draft.dailyCapText).getOrNull()
    val monthlyCap = parseOptionalBudgetCap(draft.monthlyCapText).getOrNull()
    val body = JSONObject()
        .put("name", draft.name.trim())
        .put("goal", draft.goal.trim())
        .put("triggerType", draft.triggerType.wire)
        .put("trigger", draft.triggerType.wire)
        .put("timezone", cleanZone)
        .put("zone", cleanZone)

    if (cleanSchedule.isNotEmpty()) {
        body.put("schedule", cleanSchedule)
        body.put("scheduleText", cleanSchedule)
        body.put("naturalSchedule", cleanSchedule)
        if (CRON_FIVE_FIELD_REGEX.matches(normalizeArabicDigits(cleanSchedule))) {
            body.put("cron", normalizeArabicDigits(cleanSchedule))
        }
    }
    if (draft.triggerType == BotRoutineTriggerType.WATCH && draft.watchUrl.isNotBlank()) {
        body.put("watchUrl", draft.watchUrl.trim())
        body.put("watchKind", draft.watchKind.trim().ifBlank { "page" })
        body.put(
            "watch",
            JSONObject()
                .put("url", draft.watchUrl.trim())
                .put("kind", draft.watchKind.trim().ifBlank { "page" }),
        )
    }
    val budgetObj = JSONObject().put("autoPauseOnCap", draft.autoPauseOnCap)
    if (dailyCap != null) {
        budgetObj.put("dailyCap", dailyCap)
        body.put("dailyBudgetCap", dailyCap)
    } else {
        budgetObj.put("dailyCap", JSONObject.NULL)
        body.put("dailyBudgetCap", JSONObject.NULL)
    }
    if (monthlyCap != null) {
        budgetObj.put("monthlyCap", monthlyCap)
        body.put("monthlyBudgetCap", monthlyCap)
    } else {
        budgetObj.put("monthlyCap", JSONObject.NULL)
        body.put("monthlyBudgetCap", JSONObject.NULL)
    }
    body.put("budget", budgetObj)
    botId?.trim()?.takeIf { it.isNotEmpty() }?.let { body.put("botId", it) }
    return body
}

private fun optPositiveDouble(obj: JSONObject?, vararg keys: String): Double? {
    if (obj == null) return null
    for (k in keys) {
        if (!obj.has(k) || obj.isNull(k)) continue
        val v = obj.optDouble(k, Double.NaN)
        if (!v.isNaN() && !v.isInfinite() && v > 0.0) return v
    }
    return null
}

private fun optNonNegativeDouble(obj: JSONObject?, vararg keys: String): Double {
    if (obj == null) return 0.0
    for (k in keys) {
        if (!obj.has(k) || obj.isNull(k)) continue
        val v = obj.optDouble(k, Double.NaN)
        if (!v.isNaN() && !v.isInfinite() && v >= 0.0) return v
    }
    return 0.0
}

fun parseBotRoutineBudget(obj: JSONObject): BotRoutineBudget {
    val b = obj.optJSONObject("budget")
    val dailyCap = optPositiveDouble(b, "dailyCap", "daily", "dailyLimit", "daily_cap")
        ?: optPositiveDouble(obj, "dailyBudgetCap", "dailyCap", "dailyBudget", "daily_cap")
    val monthlyCap = optPositiveDouble(b, "monthlyCap", "monthly", "monthlyLimit", "monthly_cap")
        ?: optPositiveDouble(obj, "monthlyBudgetCap", "monthlyCap", "monthlyBudget", "monthly_cap")
    val dailySpent = optNonNegativeDouble(b, "dailySpent", "spentToday", "daily_spent")
        .takeIf { it > 0.0 }
        ?: optNonNegativeDouble(obj, "dailySpent", "spentToday", "daily_spent")
    val monthlySpent = optNonNegativeDouble(b, "monthlySpent", "spentMonth", "monthly_spent")
        .takeIf { it > 0.0 }
        ?: optNonNegativeDouble(obj, "monthlySpent", "spentMonth", "monthly_spent")
    val autoPause = b?.optBoolean("autoPauseOnCap", b.optBoolean("autoPause", true))
        ?: obj.optBoolean("autoPauseOnCap", true)
    val exceeded = b?.optBoolean("exceeded", false) == true || obj.optBoolean("budgetExceeded", false)
    return BotRoutineBudget(
        dailyCap = dailyCap,
        monthlyCap = monthlyCap,
        dailySpent = dailySpent,
        monthlySpent = monthlySpent,
        autoPauseOnCap = autoPause,
        exceeded = exceeded,
    )
}

fun parseBotRoutineRunList(
    json: JSONObject,
    fallbackRoutineId: String = "",
): List<BotRoutineRunRecord> {
    val arr = json.optJSONArray("runs")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("history")
        ?: json.optJSONArray("data")
        ?: JSONArray()
    val out = ArrayList<BotRoutineRunRecord>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        parseBotRoutineRunRecord(obj, fallbackRoutineId = fallbackRoutineId)?.let { out += it }
    }
    return normalizeRoutineRuns(out)
}

fun parseBotRoutineRunRecord(
    obj: JSONObject,
    fallbackRoutineId: String = "",
): BotRoutineRunRecord? {
    val startedAt = obj.optLong("startedAt", obj.optLong("at", obj.optLong("createdAt", obj.optLong("ts", 0L))))
    val id = obj.optString("id").ifBlank { obj.optString("runId") }.ifBlank {
        if (startedAt > 0L) "run_$startedAt" else ""
    }.trim()
    if (id.isEmpty()) return null

    val finishedAt = obj.optLong("finishedAt", obj.optLong("completedAt", 0L))
    val durationMs = obj.optLong("durationMs", if (finishedAt > startedAt && startedAt > 0L) finishedAt - startedAt else 0L)
        .coerceAtLeast(0L)
    val cost = optNonNegativeDouble(obj, "cost", "creditsUsed", "points", "credits", "costPoints")
    val rawErrorAr = obj.optString("errorAr")
        .ifBlank { obj.optString("error_ar") }
        .ifBlank { obj.optString("error") }
        .trim()
        .ifEmpty { null }
    val rawErrorEn = obj.optString("errorEn")
        .ifBlank { obj.optString("error_en") }
        .trim()
        .ifEmpty { null }
    val nextStepAr = obj.optString("nextStepAr")
        .ifBlank { obj.optString("next_step_ar") }
        .trim()
        .ifEmpty { null }

    return BotRoutineRunRecord(
        id = id,
        routineId = obj.optString("routineId").ifBlank { fallbackRoutineId }.trim(),
        status = BotRoutineRunStatus.fromWire(obj.optString("status")),
        startedAt = startedAt,
        finishedAt = finishedAt,
        durationMs = durationMs,
        cost = cost,
        summary = sanitizeBotCopy(obj.optString("summary").ifBlank { obj.optString("note") }.ifBlank { obj.optString("outputSummary") }),
        errorAr = rawErrorAr?.let { sanitizeBotCopy(it) },
        errorEn = rawErrorEn?.let { sanitizeBotCopy(it) },
        nextStepAr = nextStepAr?.let { sanitizeBotCopy(it) },
        triggerSource = sanitizeBotCopy(obj.optString("triggerSource").ifBlank { obj.optString("trigger") }),
    )
}

fun parseBotRoutineList(json: JSONObject): List<BotRoutineRecord> {
    val arr = json.optJSONArray("routines")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("data")
        ?: JSONArray()
    val out = ArrayList<BotRoutineRecord>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        parseBotRoutineRecord(obj)?.let { out += it }
    }
    return out.sortedWith(
        compareByDescending<BotRoutineRecord> { !it.isPaused }
            .thenByDescending { maxOf(it.updatedAt, it.createdAt, it.lastRunAt) },
    )
}

fun parseBotRoutineRecord(obj: JSONObject): BotRoutineRecord? {
    val id = obj.optString("id").ifBlank { obj.optString("routineId") }.trim()
    val name = obj.optString("name").ifBlank { obj.optString("title") }.trim()
    if (id.isEmpty() && name.isEmpty()) return null

    val triggerObj = obj.optJSONObject("trigger")
    val webhookObj = obj.optJSONObject("webhook")
    val watchObj = obj.optJSONObject("watch")

    val webhookUrl = obj.optString("webhookUrl")
        .ifBlank { obj.optString("webhook_url") }
        .ifBlank { webhookObj?.optString("url").orEmpty() }
        .ifBlank { triggerObj?.optString("webhookUrl").orEmpty() }
        .trim()
        .ifEmpty { null }
    val webhookPath = obj.optString("webhookPath")
        .ifBlank { obj.optString("webhook_path") }
        .ifBlank { webhookObj?.optString("path").orEmpty() }
        .trim()
        .ifEmpty { null }
    val webhookHeader = obj.optString("webhookHeader")
        .ifBlank { webhookObj?.optString("signatureHeader").orEmpty() }
        .ifBlank { "X-Naje-Signature" }

    val watchUrl = obj.optString("watchUrl")
        .ifBlank { watchObj?.optString("url").orEmpty() }
        .ifBlank { triggerObj?.optString("url").orEmpty() }
        .trim()
        .ifEmpty { null }
    val watchKind = obj.optString("watchKind")
        .ifBlank { watchObj?.optString("kind").orEmpty() }
        .trim()
        .ifEmpty { null }

    val rawTrigger = obj.optString("triggerType")
        .ifBlank { obj.optString("trigger_type") }
        .ifBlank { obj.optString("kind") }
        .ifBlank { if (obj.opt("trigger") is String) obj.optString("trigger") else "" }
        .ifBlank { triggerObj?.optString("type").orEmpty() }
    val inferredTrigger = when {
        rawTrigger.isNotBlank() -> BotRoutineTriggerType.fromWire(rawTrigger)
        webhookUrl != null || webhookPath != null -> BotRoutineTriggerType.WEBHOOK
        watchUrl != null -> BotRoutineTriggerType.WATCH
        obj.optBoolean("oneShot", false) -> BotRoutineTriggerType.ONE_SHOT
        else -> BotRoutineTriggerType.SCHEDULE
    }

    val enabled = when {
        obj.has("enabled") -> obj.optBoolean("enabled", true)
        obj.has("paused") -> !obj.optBoolean("paused", false)
        else -> true
    }
    val pausedReason = obj.optString("pausedReason")
        .ifBlank { obj.optString("paused_reason") }
        .trim()
        .ifEmpty { null }
    val budgetExceeded = obj.optBoolean("budgetExceeded", false) ||
        obj.optJSONObject("budget")?.optBoolean("exceeded", false) == true

    val budget = parseBotRoutineBudget(obj)
    val status = BotRoutineStatus.fromWire(
        raw = obj.optString("status"),
        enabled = enabled,
        budgetExceeded = budgetExceeded || budget.isAnyExceeded,
        pausedReason = pausedReason,
    )
    val embeddedRuns = if (obj.has("runs") || obj.has("recentRuns")) {
        val runsWrapper = JSONObject().put("runs", obj.optJSONArray("runs") ?: obj.optJSONArray("recentRuns") ?: JSONArray())
        parseBotRoutineRunList(runsWrapper, fallbackRoutineId = id)
    } else emptyList()

    val legacyEvery = obj.optString("every").trim()
    val legacyHour = obj.optInt("hour", -1)
    val legacySchedule = when {
        legacyEvery == "hour" -> "كل ساعة"
        legacyEvery == "day" && legacyHour in 0..23 -> String.format(Locale.US, "كل يوم %02d:00", legacyHour)
        else -> ""
    }
    val scheduleText = obj.optString("scheduleText")
        .ifBlank { obj.optString("naturalSchedule") }
        .ifBlank { obj.optString("schedulePhrase") }
        .ifBlank { if (obj.opt("schedule") is String) obj.optString("schedule") else "" }
        .ifBlank { obj.optJSONObject("schedule")?.optString("text").orEmpty() }
        .ifBlank { legacySchedule }
        .trim()
    val cron = obj.optString("cron")
        .ifBlank { obj.optJSONObject("schedule")?.optString("cron").orEmpty() }
        .trim()
    val timezone = obj.optString("timezone")
        .ifBlank { obj.optString("zone") }
        .ifBlank { obj.optString("tz") }
        .ifBlank { obj.optJSONObject("schedule")?.optString("timezone").orEmpty() }
        .ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE }
        .trim()

    return BotRoutineRecord(
        id = id.ifBlank { "rt_${name.hashCode().toUInt()}" },
        botId = obj.optString("botId").trim(),
        name = sanitizeBotCopy(name.ifBlank { id }),
        goal = sanitizeBotCopy(obj.optString("goal").ifBlank { obj.optString("prompt") }.ifBlank { obj.optString("instructions") }),
        triggerType = inferredTrigger,
        status = status,
        enabled = status == BotRoutineStatus.ACTIVE && enabled,
        scheduleText = sanitizeBotCopy(scheduleText),
        cron = cron,
        timezone = timezone,
        nextRunAt = obj.optLong("nextRunAt", obj.optLong("next_run_at", 0L)),
        lastRunAt = obj.optLong("lastRunAt", obj.optLong("lastRun", obj.optLong("last_run_at", 0L))),
        webhookUrl = webhookUrl,
        webhookPath = webhookPath,
        webhookHeader = webhookHeader,
        watchUrl = watchUrl,
        watchKind = watchKind,
        budget = budget,
        recentRuns = embeddedRuns,
        pausedReason = pausedReason?.let { sanitizeBotCopy(it) },
        createdAt = obj.optLong("createdAt", obj.optLong("created_at", 0L)),
        updatedAt = obj.optLong("updatedAt", obj.optLong("updated_at", 0L)),
    )
}

// ── Pure Filter & State Helpers ──────────────────────────────────────────────

fun filterBotRoutines(
    routines: List<BotRoutineRecord>,
    filter: BotRoutineFilter = BotRoutineFilter.ALL,
    query: String = "",
): List<BotRoutineRecord> {
    val q = query.trim().lowercase()
    return routines.filter { r ->
        val matchesFilter = when (filter) {
            BotRoutineFilter.ALL -> true
            BotRoutineFilter.ACTIVE -> !r.isPaused && r.status == BotRoutineStatus.ACTIVE
            BotRoutineFilter.PAUSED -> r.isPaused
            BotRoutineFilter.WEBHOOK -> r.isWebhookRoutine
        }
        val matchesQuery = q.isEmpty() ||
            r.name.lowercase().contains(q) ||
            r.goal.lowercase().contains(q) ||
            r.scheduleText.lowercase().contains(q) ||
            r.timezone.lowercase().contains(q)
        matchesFilter && matchesQuery
    }
}

fun countBotRoutinesByFilter(routines: List<BotRoutineRecord>): Map<BotRoutineFilter, Int> = mapOf(
    BotRoutineFilter.ALL to routines.size,
    BotRoutineFilter.ACTIVE to routines.count { !it.isPaused && it.status == BotRoutineStatus.ACTIVE },
    BotRoutineFilter.PAUSED to routines.count { it.isPaused },
    BotRoutineFilter.WEBHOOK to routines.count { it.isWebhookRoutine },
)

fun upsertBotRoutine(
    routines: List<BotRoutineRecord>,
    updated: BotRoutineRecord,
): List<BotRoutineRecord> {
    val idx = routines.indexOfFirst { it.id == updated.id }
    val next = if (idx >= 0) {
        routines.toMutableList().apply { this[idx] = updated }
    } else {
        listOf(updated) + routines
    }
    return next.sortedWith(
        compareByDescending<BotRoutineRecord> { !it.isPaused }
            .thenByDescending { maxOf(it.updatedAt, it.createdAt, it.lastRunAt) },
    )
}

fun removeBotRoutine(
    routines: List<BotRoutineRecord>,
    routineId: String,
): List<BotRoutineRecord> = routines.filterNot { it.id == routineId }

fun applyBotRoutinePauseState(
    routines: List<BotRoutineRecord>,
    routineId: String,
    paused: Boolean,
): List<BotRoutineRecord> = routines.map { r ->
    if (r.id != routineId) r
    else r.copy(
        enabled = !paused,
        status = if (paused) BotRoutineStatus.PAUSED else BotRoutineStatus.ACTIVE,
        pausedReason = if (paused) r.pausedReason else null,
        updatedAt = System.currentTimeMillis(),
    )
}

fun sampleBotRoutines(): List<BotRoutineRecord> {
    val now = 1764249600000L
    return listOf(
        BotRoutineRecord(
            id = "rt_morning_digest",
            name = "ملخص الصباح اليومي",
            goal = "لخّص المهام العاجلة والرسائل المهمة وأرسلها كملخص عربي مختصر.",
            triggerType = BotRoutineTriggerType.SCHEDULE,
            status = BotRoutineStatus.ACTIVE,
            enabled = true,
            scheduleText = "كل يوم ٨ الصبح",
            cron = "0 8 * * *",
            timezone = "Asia/Hebron",
            nextRunAt = now + 14_400_000L,
            lastRunAt = now - 72_000_000L,
            budget = BotRoutineBudget(
                dailyCap = 5.0,
                monthlyCap = 80.0,
                dailySpent = 1.5,
                monthlySpent = 24.0,
                autoPauseOnCap = true,
            ),
            recentRuns = listOf(
                BotRoutineRunRecord(
                    id = "run_m1",
                    routineId = "rt_morning_digest",
                    status = BotRoutineRunStatus.SUCCEEDED,
                    startedAt = now - 72_000_000L,
                    durationMs = 4_200L,
                    cost = 1.5,
                    summary = "تم إرسال ملخص الصباح وفيه ٥ مهام ذات أولوية.",
                    triggerSource = "schedule",
                ),
                BotRoutineRunRecord(
                    id = "run_m2",
                    routineId = "rt_morning_digest",
                    status = BotRoutineRunStatus.FAILED,
                    startedAt = now - 158_400_000L,
                    durationMs = 12_000L,
                    cost = 0.0,
                    errorAr = "انتهت المهلة أثناء قراءة مصدر الأخبار.",
                    nextStepAr = "سيُعاد المحاولة تلقائياً في الموعد القادم.",
                    triggerSource = "schedule",
                ),
            ),
            createdAt = now - 864_000_000L,
            updatedAt = now - 3_600_000L,
        ),
        BotRoutineRecord(
            id = "rt_weekly_report",
            name = "تقرير المبيعات الأسبوعي",
            goal = "اجمع أرقام الأسبوع وحضّر مقارنة مع الأسبوع الماضي.",
            triggerType = BotRoutineTriggerType.SCHEDULE,
            status = BotRoutineStatus.BUDGET_PAUSED,
            enabled = false,
            scheduleText = "كل خميس ٩ الصبح",
            cron = "0 9 * * 4",
            timezone = "Asia/Riyadh",
            lastRunAt = now - 259_200_000L,
            budget = BotRoutineBudget(
                dailyCap = 10.0,
                monthlyCap = 30.0,
                dailySpent = 10.0,
                monthlySpent = 30.0,
                autoPauseOnCap = true,
                exceeded = true,
            ),
            pausedReason = "تجاوز الروتين السقف الشهري المحدد (30 نقطة).",
            recentRuns = listOf(
                BotRoutineRunRecord(
                    id = "run_w1",
                    routineId = "rt_weekly_report",
                    status = BotRoutineRunStatus.BUDGET_EXCEEDED,
                    startedAt = now - 259_200_000L,
                    cost = 0.0,
                    errorAr = "توقف التشغيل تلقائياً بسبب الوصول إلى سقف الميزانية.",
                    nextStepAr = "ارفع السقف من تعديل الروتين ثم اضغط استئناف.",
                    triggerSource = "schedule",
                ),
            ),
            createdAt = now - 1_728_000_000L,
            updatedAt = now - 86_400_000L,
        ),
        BotRoutineRecord(
            id = "rt_order_webhook",
            name = "استقبال طلبات المتجر",
            goal = "عند وصول طلب جديد من المتجر، راجع التفاصيل وأرسل تنبيهاً فورياً.",
            triggerType = BotRoutineTriggerType.WEBHOOK,
            status = BotRoutineStatus.ACTIVE,
            enabled = true,
            scheduleText = "",
            timezone = "Asia/Hebron",
            webhookPath = "/api/bot/hooks/rt_order_webhook",
            lastRunAt = now - 1_800_000L,
            budget = BotRoutineBudget(
                dailyCap = 15.0,
                monthlyCap = 200.0,
                dailySpent = 3.0,
                monthlySpent = 42.0,
                autoPauseOnCap = true,
            ),
            recentRuns = listOf(
                BotRoutineRunRecord(
                    id = "run_h1",
                    routineId = "rt_order_webhook",
                    status = BotRoutineRunStatus.SUCCEEDED,
                    startedAt = now - 1_800_000L,
                    durationMs = 1_900L,
                    cost = 0.5,
                    summary = "تم استلام الطلب #4821 وتنبيه الفريق.",
                    triggerSource = "webhook",
                ),
            ),
            createdAt = now - 432_000_000L,
            updatedAt = now - 1_800_000L,
        ),
    )
}

/**
 * Resolves the signed webhook endpoint URL (`POST /api/bot/hooks/:routineId`) for webhook routines (`P06-06`).
 * Returns `null` for non-webhook routines without a configured webhook URL/path.
 */
fun resolveRoutineWebhookUrl(
    routine: BotRoutineRecord,
    apiBase: String = BuildConfig.API_BASE,
): String? {
    if (!routine.isWebhookRoutine) return null
    val explicit = routine.webhookUrl?.trim().orEmpty()
    if (explicit.startsWith("https://") || explicit.startsWith("http://")) {
        return explicit
    }
    val base = apiBase.trim().trimEnd('/')
    if (base.isEmpty()) return null
    val path = routine.webhookPath?.trim().orEmpty()
    if (path.isNotEmpty()) {
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return "$base$cleanPath"
    }
    val cleanId = routine.id.trim()
    if (cleanId.isEmpty()) return null
    val encodedId = URLEncoder.encode(cleanId, "UTF-8")
    return "$base/api/bot/hooks/$encodedId"
}

/** Copies a webhook routine's URL to the system clipboard and displays a localized Toast confirmation. */
fun copyRoutineWebhookUrl(context: Context, url: String): Boolean {
    val clean = url.trim()
    if (clean.isEmpty()) return false
    return runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Naje Routine Webhook URL", clean))
        Toast.makeText(
            context,
            Loc.pick("تم نسخ رابط الـ Webhook", "Webhook URL copied"),
            Toast.LENGTH_SHORT,
        ).show()
        true
    }.getOrDefault(false)
}

internal fun formatRoutineTimestamp(epochMs: Long, en: Boolean = !Lang.rtl): String {
    if (epochMs <= 0L) return ""
    val fmt = SimpleDateFormat("dd MMM · HH:mm", Lang.locale)
    return fmt.format(Date(epochMs))
}

// ── Reusable Entry Banner ────────────────────────────────────────────────────

/**
 * Compact glass RTL entry banner to open the Bot Routines screen.
 * Caller must gate behind [BotFeatureFlags.routinesEnabled].
 */
@Composable
fun BotRoutinesEntryBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 4.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bot_routines_entry_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = W.emerald,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = br("الروتينات والمحفّزات", "Routines & triggers"),
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = br(
                    "جدولة بلغة طبيعية، سجل التشغيلات، والميزانية",
                    "Natural-language schedules, run history & budgets",
                ),
                color = W.muted,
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

// ── Top-Level Routines Screen Sheet (P06-10) ─────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotRoutinesScreenSheet(
    preview: Boolean = false,
    botId: String? = null,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var routines by remember { mutableStateOf(if (preview) sampleBotRoutines() else emptyList()) }
    var filter by remember { mutableStateOf(BotRoutineFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(!preview) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var copiedWebhookId by remember { mutableStateOf<String?>(null) }

    var editorOpen by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<BotRoutineRecord?>(null) }
    var savingEditor by remember { mutableStateOf(false) }
    var editorError by remember { mutableStateOf<String?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<BotRoutineRecord?>(null) }
    var runsTarget by remember { mutableStateOf<BotRoutineRecord?>(null) }

    fun loadRoutines() {
        if (preview) return
        scope.launch {
            loading = true
            bannerError = null
            when (val res = BotApi.listRoutines(botId = botId)) {
                is BotApiResult.Success -> {
                    comingSoon = false
                    routines = res.data
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = true
                    comingSoonMsg = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> bannerError = res.error
            }
            loading = false
        }
    }

    LaunchedEffect(botId, preview) {
        if (!preview) loadRoutines()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        BotRoutinesContent(
            preview = preview,
            routines = routines,
            filter = filter,
            query = query,
            loading = loading,
            comingSoon = comingSoon,
            comingSoonMsg = comingSoonMsg,
            bannerError = bannerError,
            busyIds = busyIds,
            onFilterChange = { filter = it },
            onQueryChange = { query = it },
            onRefresh = { loadRoutines() },
            onCreateClick = {
                editingRoutine = null
                editorError = null
                editorOpen = true
            },
            onEditClick = { target ->
                editingRoutine = target
                editorError = null
                editorOpen = true
            },
            onTogglePause = { target ->
                val wantPaused = !target.isPaused
                if (preview) {
                    routines = applyBotRoutinePauseState(routines, target.id, wantPaused)
                    return@BotRoutinesContent
                }
                if (target.id in busyIds) return@BotRoutinesContent
                busyIds = busyIds + target.id
                bannerError = null
                scope.launch {
                    val res = if (wantPaused) BotApi.pauseRoutine(target.id) else BotApi.resumeRoutine(target.id)
                    when (res) {
                        is BotApiResult.Success -> {
                            routines = if (res.data != null) {
                                upsertBotRoutine(routines, res.data)
                            } else {
                                applyBotRoutinePauseState(routines, target.id, wantPaused)
                            }
                        }
                        is BotApiResult.ComingSoon -> {
                            comingSoon = true
                            comingSoonMsg = res.messageAr to res.messageEn
                        }
                        is BotApiResult.Error -> bannerError = res.error
                    }
                    busyIds = busyIds - target.id
                }
            },
            onDeleteClick = { target -> deleteConfirmTarget = target },
            onRunsClick = { target -> runsTarget = target },
            copiedWebhookId = copiedWebhookId,
            onCopyWebhook = { target, url ->
                if (copyRoutineWebhookUrl(ctx, url)) {
                    copiedWebhookId = target.id
                    scope.launch {
                        delay(2_200L)
                        if (copiedWebhookId == target.id) copiedWebhookId = null
                    }
                }
            },
        )
    }

    if (editorOpen) {
        BotRoutineEditorSheet(
            initial = editingRoutine,
            saving = savingEditor,
            errorText = editorError,
            onDismiss = {
                if (!savingEditor) {
                    editorOpen = false
                    editingRoutine = null
                    editorError = null
                }
            },
            onSave = { draft ->
                val validation = validateBotRoutineDraft(draft)
                if (!validation.valid) {
                    editorError = Loc.pick(validation.errorsAr.firstOrNull() ?: "", validation.errorsEn.firstOrNull() ?: "").ifBlank { null }
                    return@BotRoutineEditorSheet
                }
                if (preview) {
                    val daily = parseOptionalBudgetCap(draft.dailyCapText).getOrNull()
                    val monthly = parseOptionalBudgetCap(draft.monthlyCapText).getOrNull()
                    val rec = if (editingRoutine != null) {
                        editingRoutine!!.copy(
                            name = sanitizeBotCopy(draft.name.trim()),
                            goal = sanitizeBotCopy(draft.goal.trim()),
                            triggerType = draft.triggerType,
                            scheduleText = draft.scheduleText.trim(),
                            timezone = draft.timezone.trim().ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE },
                            watchUrl = draft.watchUrl.trim().takeIf { it.isNotEmpty() },
                            watchKind = draft.watchKind.trim().takeIf { it.isNotEmpty() },
                            budget = editingRoutine!!.budget.copy(
                                dailyCap = daily,
                                monthlyCap = monthly,
                                autoPauseOnCap = draft.autoPauseOnCap,
                            ),
                            updatedAt = System.currentTimeMillis(),
                        )
                    } else {
                        draft.toFallbackRecord("rt_preview_${System.currentTimeMillis()}", botId = botId.orEmpty())
                    }
                    routines = upsertBotRoutine(routines, rec)
                    editorOpen = false
                    editingRoutine = null
                    editorError = null
                    return@BotRoutineEditorSheet
                }
                savingEditor = true
                editorError = null
                scope.launch {
                    val existing = editingRoutine
                    val res = if (existing != null) {
                        BotApi.updateRoutine(existing.id, draft, botId = botId)
                    } else {
                        BotApi.createRoutine(draft, botId = botId)
                    }
                    when (res) {
                        is BotApiResult.Success -> {
                            routines = upsertBotRoutine(routines, res.data)
                            editorOpen = false
                            editingRoutine = null
                        }
                        is BotApiResult.ComingSoon -> {
                            comingSoon = true
                            comingSoonMsg = res.messageAr to res.messageEn
                            editorOpen = false
                            editingRoutine = null
                        }
                        is BotApiResult.Error -> {
                            editorError = res.error.message(!Lang.rtl)
                        }
                    }
                    savingEditor = false
                }
            },
        )
    }

    runsTarget?.let { target ->
        BotRoutineRunsSheet(
            routine = target,
            preview = preview,
            onDismiss = { runsTarget = null },
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            containerColor = W.groupedBg,
            title = {
                Text(
                    text = br("حذف الروتين؟", "Delete routine?"),
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = br(
                        "سيتم حذف «${target.displayName()}» نهائياً ولن يعمل مجدداً.",
                        "\"${target.displayName()}\" will be permanently deleted and will stop running.",
                    ),
                    color = W.muted,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toDelete = target
                        deleteConfirmTarget = null
                        if (preview) {
                            routines = removeBotRoutine(routines, toDelete.id)
                            return@TextButton
                        }
                        busyIds = busyIds + toDelete.id
                        scope.launch {
                            when (val res = BotApi.deleteRoutine(toDelete.id)) {
                                is BotApiResult.Success -> routines = removeBotRoutine(routines, toDelete.id)
                                is BotApiResult.ComingSoon -> {
                                    comingSoon = true
                                    comingSoonMsg = res.messageAr to res.messageEn
                                }
                                is BotApiResult.Error -> bannerError = res.error
                            }
                            busyIds = busyIds - toDelete.id
                        }
                    },
                ) {
                    Text(br("حذف", "Delete"), color = W.rose, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text(br("إلغاء", "Cancel"), color = Ink)
                }
            },
        )
    }
}

// ── Pure Compose-Testable Routines Content ───────────────────────────────────

@Composable
private fun BotRoutinesPreviewBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(W.amber.copy(alpha = if (IsDark) 0.16f else 0.10f))
            .border(1.dp, W.amber.copy(alpha = 0.40f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("bot_routines_preview_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Visibility, contentDescription = null, tint = W.amber, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = br(
                "وضع معاينة — البيانات تجريبية والتغييرات محلية فقط ولا تُحفظ.",
                "Preview mode — sample data; changes are local only and are not saved.",
            ),
            color = Ink,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
    }
}

@Composable
fun BotRoutinesContent(
    routines: List<BotRoutineRecord>,
    filter: BotRoutineFilter,
    query: String,
    loading: Boolean,
    comingSoon: Boolean,
    comingSoonMsg: Pair<String, String>?,
    bannerError: BotArabicError?,
    busyIds: Set<String>,
    onFilterChange: (BotRoutineFilter) -> Unit,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onCreateClick: () -> Unit,
    onEditClick: (BotRoutineRecord) -> Unit,
    onTogglePause: (BotRoutineRecord) -> Unit,
    onDeleteClick: (BotRoutineRecord) -> Unit,
    onRunsClick: (BotRoutineRecord) -> Unit = {},
    copiedWebhookId: String? = null,
    onCopyWebhook: (BotRoutineRecord, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    val counts = remember(routines) { countBotRoutinesByFilter(routines) }
    val visible = remember(routines, filter, query) { filterBotRoutines(routines, filter, query) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
            .testTag("bot_routines_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Preview mode shows sample routines with local-only CRUD: always label it
        // so sample data is never mistaken for real server state.
        if (preview) {
            BotRoutinesPreviewBanner()
        }
        // ── Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = br("الروتينات والمحفّزات", "Routines & triggers"),
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = br(
                        "شغل تلقائي بجدول طبيعي، مراقبة، أو Webhook",
                        "Automated runs via natural schedule, watch, or webhook",
                    ),
                    color = W.muted,
                    fontSize = 12.sp,
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !loading,
                modifier = Modifier.floatingCircle().testTag("bot_routines_refresh"),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = br("تحديث", "Refresh"), tint = Ink)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(W.ink)
                    .clickable(onClick = onCreateClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("bot_routines_create_btn"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = W.inverse, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = br("روتين جديد", "New"),
                    color = W.inverse,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // ── Search & Filter Pills ──
        if (!comingSoon) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bot_routines_search"),
                singleLine = true,
                placeholder = {
                    Text(
                        text = br("ابحث في الروتينات أو المواعيد…", "Search routines or schedules…"),
                        color = W.muted,
                        fontSize = 13.sp,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = W.muted, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = br("مسح", "Clear"), tint = W.muted, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                    disabledContainerColor = W.groupedCard,
                    focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotRoutineFilter.entries.forEach { f ->
                    val selected = filter == f
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) NajeAccent.color else W.groupedCard)
                            .border(
                                1.dp,
                                if (selected) NajeAccent.color else W.line.copy(alpha = .6f),
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { onFilterChange(f) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("bot_routine_filter_${f.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${f.label(!Lang.rtl)} (${counts[f] ?: 0})",
                            color = if (selected) NajeAccent.onColor else Ink,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        if (loading && routines.isEmpty() && !comingSoon) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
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
                    messageAr = comingSoonMsg?.first ?: "شاشة الروتينات والمحفّزات قريباً على حسابك.",
                    messageEn = comingSoonMsg?.second ?: Loc.en("Routines & triggers are coming soon."),
                )
            }
            !loading && visible.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 18.dp, lift = 6.dp)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (routines.isEmpty()) br("لا توجد روتينات بعد", "No routines yet")
                        else br("لا توجد روتينات مطابقة", "No matching routines"),
                        color = Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = br(
                            "أنشئ روتيناً بجدول طبيعي مثل «كل يوم ٨ الصبح» وسيعمل تلقائياً بتوقيت منطقتك.",
                            "Create a routine with a natural schedule like \"Every day 8 AM\" and it runs in your timezone.",
                        ),
                        color = W.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    if (routines.isEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onCreateClick,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(br("أنشئ أول روتين", "Create first routine"))
                        }
                    }
                }
            }
            else -> {
                visible.forEach { routine ->
                    BotRoutineCard(
                        routine = routine,
                        busy = routine.id in busyIds,
                        webhookCopied = copiedWebhookId == routine.id,
                        onEdit = { onEditClick(routine) },
                        onTogglePause = { onTogglePause(routine) },
                        onRuns = { onRunsClick(routine) },
                        onCopyWebhook = { url -> onCopyWebhook(routine, url) },
                        onDelete = { onDeleteClick(routine) },
                    )
                }
            }
        }
    }
}

// ── Routine Card ─────────────────────────────────────────────────────────────

@Composable
fun BotRoutineCard(
    routine: BotRoutineRecord,
    busy: Boolean,
    webhookCopied: Boolean = false,
    onEdit: () -> Unit,
    onTogglePause: () -> Unit,
    onRuns: () -> Unit = {},
    onCopyWebhook: (String) -> Unit = {},
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColor = routine.status.toneColor()
    val triggerColor = routine.triggerType.accentColor()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 6.dp)
            .padding(14.dp)
            .testTag("bot_routine_card_${routine.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ── Title & Status ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(triggerColor.copy(alpha = if (IsDark) 0.18f else 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = routine.triggerType.icon(),
                    contentDescription = null,
                    tint = triggerColor,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = routine.displayName(),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = routine.triggerType.label(!Lang.rtl),
                    color = W.muted,
                    fontSize = 11.5.sp,
                )
            }
            Text(
                text = routine.status.label(!Lang.rtl),
                color = statusColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(statusColor.copy(alpha = if (IsDark) 0.18f else 0.10f))
                    .border(1.dp, statusColor.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }

        if (routine.displayGoal().isNotBlank()) {
            Text(
                text = routine.displayGoal(),
                color = W.muted,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // ── Schedule & Zone Chips ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoutineMetaChip(
                icon = Icons.Outlined.EventRepeat,
                text = routine.displaySchedule(!Lang.rtl),
            )
            RoutineMetaChip(
                icon = Icons.Outlined.Public,
                text = routine.timezone.ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE },
            )
            if (routine.nextRunAt > 0L && !routine.isPaused) {
                RoutineMetaChip(
                    icon = Icons.Outlined.Schedule,
                    text = br("القادم: ", "Next: ") + formatRoutineTimestamp(routine.nextRunAt, !Lang.rtl),
                )
            }
        }

        // ── Webhook URL Copy Well (P06-06) ──
        routine.resolvedWebhookUrl()?.let { hookUrl ->
            BotRoutineWebhookUrlBox(
                url = hookUrl,
                signatureHeader = routine.webhookHeader,
                routineId = routine.id,
                copied = webhookCopied,
                onCopy = { onCopyWebhook(hookUrl) },
            )
        }

        // ── Budget Cap Strip (P06-11) ──
        if (routine.budget.hasAnyCap || routine.budget.isAnyExceeded || !routine.pausedReason.isNullOrBlank()) {
            BotRoutineBudgetStrip(
                budget = routine.budget,
                pausedReason = routine.pausedReason,
                routineId = routine.id,
            )
        }

        // ── Action Row ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoutineActionChip(
                label = if (busy) "…" else if (routine.isPaused) br("استئناف", "Resume") else br("إيقاف", "Pause"),
                icon = if (routine.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                tint = if (routine.isPaused) W.emerald else W.amber,
                enabled = !busy,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bot_routine_toggle_${routine.id}"),
                onClick = onTogglePause,
            )
            RoutineActionChip(
                label = br("السجل", "Runs"),
                icon = Icons.Outlined.History,
                tint = W.live,
                enabled = !busy,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bot_routine_runs_${routine.id}"),
                onClick = onRuns,
            )
            RoutineActionChip(
                label = br("تعديل", "Edit"),
                icon = Icons.Outlined.Edit,
                tint = Ink,
                enabled = !busy,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bot_routine_edit_${routine.id}"),
                onClick = onEdit,
            )
            IconButton(
                onClick = onDelete,
                enabled = !busy,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.14f else 0.08f))
                    .testTag("bot_routine_delete_${routine.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = br("حذف", "Delete"),
                    tint = W.rose,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun RoutineMetaChip(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(W.zinc100)
            .border(1.dp, W.line, RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = W.muted, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(4.dp))
        Text(text = text, color = Ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun RoutineActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // One approved action style: small floating pill, hairline, linear icon.
    val danger = tint == W.rose || tint == W.rose500
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) W.zinc100 else Color.Transparent)
            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) tint else W.muted, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = if (!enabled) W.muted else if (danger) W.rose else Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── Create / Edit Routine Sheet (Natural-Language Schedule + Timezone) ───────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotRoutineEditorSheet(
    initial: BotRoutineRecord?,
    saving: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onSave: (BotRoutineDraft) -> Unit,
) {
    val start = remember(initial?.id) { initial?.toDraft() ?: BotRoutineDraft() }
    var name by remember(initial?.id) { mutableStateOf(start.name) }
    var goal by remember(initial?.id) { mutableStateOf(start.goal) }
    var triggerType by remember(initial?.id) { mutableStateOf(start.triggerType) }
    var scheduleText by remember(initial?.id) { mutableStateOf(start.scheduleText) }
    var timezone by remember(initial?.id) { mutableStateOf(start.timezone) }
    var watchUrl by remember(initial?.id) { mutableStateOf(start.watchUrl) }
    var watchKind by remember(initial?.id) { mutableStateOf(start.watchKind) }
    var dailyCapText by remember(initial?.id) { mutableStateOf(start.dailyCapText) }
    var monthlyCapText by remember(initial?.id) { mutableStateOf(start.monthlyCapText) }
    var autoPauseOnCap by remember(initial?.id) { mutableStateOf(start.autoPauseOnCap) }
    val ctx = LocalContext.current
    var editorWebhookCopied by remember(initial?.id) { mutableStateOf(false) }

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
                .padding(bottom = 28.dp)
                .testTag("bot_routine_editor"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (initial == null) br("روتين جديد", "New routine") else br("تعديل الروتين", "Edit routine"),
                color = Ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bot_routine_field_name"),
                singleLine = true,
                label = { Text(br("اسم الروتين", "Routine name")) },
                placeholder = { Text(br("مثلاً: ملخص الصباح اليومي", "e.g. Morning daily digest")) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                    disabledContainerColor = W.groupedCard,
                    focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                ),
            )

            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bot_routine_field_goal"),
                minLines = 2,
                maxLines = 5,
                label = { Text(br("الهدف / التعليمات", "Goal / instructions")) },
                placeholder = {
                    Text(
                        br(
                            "شو بدك المساعد يعمل كل ما يشتغل هالروتين؟",
                            "What should the assistant do every time this routine runs?",
                        ),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                    disabledContainerColor = W.groupedCard,
                    focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                ),
            )

            // ── Trigger Type Selector ──
            Text(
                text = br("نوع المحفّز", "Trigger type"),
                color = Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotRoutineTriggerType.entries.forEach { t ->
                    val selected = triggerType == t
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) NajeAccent.color else W.groupedCard)
                            .border(1.dp, if (selected) NajeAccent.color else W.line.copy(alpha = .6f), RoundedCornerShape(999.dp))
                            .clickable { triggerType = t }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("bot_routine_trigger_${t.wire}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(t.icon(), contentDescription = null, tint = if (selected) NajeAccent.onColor else W.muted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = t.label(!Lang.rtl),
                            color = if (selected) NajeAccent.onColor else Ink,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            // ── Natural-Language Schedule Field + Suggestions ──
            if (triggerType != BotRoutineTriggerType.WEBHOOK) {
                OutlinedTextField(
                    value = scheduleText,
                    onValueChange = { scheduleText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bot_routine_field_schedule"),
                    singleLine = true,
                    label = {
                        Text(
                            if (triggerType == BotRoutineTriggerType.ONE_SHOT) br("موعد التذكير", "Reminder time")
                            else br("الجدول (لغة طبيعية أو Cron)", "Schedule (natural language or cron)"),
                        )
                    },
                    placeholder = {
                        Text(
                            if (triggerType == BotRoutineTriggerType.ONE_SHOT) br("بعد ساعتين · بكرا ٨ الصبح", "In 2 hours · Tomorrow 8 AM")
                            else br("كل خميس ٩ الصبح · أول يوم بكل شهر", "Every Thursday 9 AM · 0 8 * * *"),
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                        disabledContainerColor = W.groupedCard,
                        focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                    ),
                )

                Text(
                    text = describeScheduleHint(scheduleText, triggerType, !Lang.rtl),
                    color = W.muted,
                    fontSize = 11.5.sp,
                    modifier = Modifier.testTag("bot_routine_schedule_hint"),
                )

                val relevantPresets = remember(triggerType) {
                    BOT_ROUTINE_SCHEDULE_PRESETS.filter {
                        if (triggerType == BotRoutineTriggerType.ONE_SHOT) it.triggerType == BotRoutineTriggerType.ONE_SHOT
                        else it.triggerType == BotRoutineTriggerType.SCHEDULE
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    relevantPresets.forEach { preset ->
                        val phrase = preset.phrase(!Lang.rtl)
                        Text(
                            text = phrase,
                            color = Ink,
                            fontSize = 11.5.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(W.zinc100)
                                .border(1.dp, W.line, RoundedCornerShape(999.dp))
                                .clickable { scheduleText = phrase }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // ── Webhook Info / Copy Box in Editor (P06-06) ──
            if (triggerType == BotRoutineTriggerType.WEBHOOK) {
                val existing = initial
                val existingUrl = existing?.resolvedWebhookUrl()
                if (existingUrl != null && existing != null) {
                    BotRoutineWebhookUrlBox(
                        url = existingUrl,
                        signatureHeader = existing.webhookHeader,
                        routineId = "${existing.id}_editor",
                        copied = editorWebhookCopied,
                        onCopy = {
                            if (copyRoutineWebhookUrl(ctx, existingUrl)) {
                                editorWebhookCopied = true
                            }
                        },
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(W.emerald.copy(alpha = if (IsDark) 0.14f else 0.08f))
                            .border(1.dp, W.emerald.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Webhook, contentDescription = null, tint = W.emerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = br(
                                "سيُنشأ رابط Webhook موقّع (HMAC) جاهز للنسخ فور حفظ الروتين.",
                                "A signed HMAC webhook URL will be generated and ready to copy once saved.",
                            ),
                            color = Ink,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }

            // ── Watch URL Field ──
            if (triggerType == BotRoutineTriggerType.WATCH) {
                OutlinedTextField(
                    value = watchUrl,
                    onValueChange = { watchUrl = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bot_routine_field_watch_url"),
                    singleLine = true,
                    label = { Text(br("الرابط المراد مراقبته", "URL to watch")) },
                    placeholder = { Text("https://example.com/product") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                        disabledContainerColor = W.groupedCard,
                        focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                    ),
                )
            }

            // ── Timezone Field + Quick IANA Zone Picker ──
            OutlinedTextField(
                value = timezone,
                onValueChange = { timezone = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bot_routine_field_timezone"),
                singleLine = true,
                label = { Text(br("المنطقة الزمنية (IANA)", "Timezone (IANA)")) },
                placeholder = { Text(DEFAULT_BOT_ROUTINE_TIMEZONE) },
                leadingIcon = {
                    Icon(Icons.Outlined.Public, contentDescription = null, tint = W.muted, modifier = Modifier.size(18.dp))
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                    disabledContainerColor = W.groupedCard,
                    focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BOT_ROUTINE_TIMEZONES.forEach { tz ->
                    val selected = timezone.trim().equals(tz.id, ignoreCase = true)
                    Text(
                        text = "${tz.label(!Lang.rtl)} · ${tz.id}",
                        color = if (selected) NajeAccent.onColor else Ink,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) NajeAccent.color else W.groupedCard)
                            .border(1.dp, if (selected) NajeAccent.color else W.line.copy(alpha = .6f), RoundedCornerShape(999.dp))
                            .clickable { timezone = tz.id }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // ── Budget Caps Section (P06-11) ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.zinc100)
                    .border(1.dp, W.line, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Savings, contentDescription = null, tint = W.amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = br("سقف التكلفة (الميزانية)", "Budget caps"),
                        color = Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = dailyCapText,
                        onValueChange = { dailyCapText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bot_routine_field_daily_cap"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        label = { Text(br("يومي (نقطة)", "Daily (pts)"), fontSize = 12.sp) },
                        placeholder = { Text(br("بلا حد", "No limit")) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    OutlinedTextField(
                        value = monthlyCapText,
                        onValueChange = { monthlyCapText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bot_routine_field_monthly_cap"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        label = { Text(br("شهري (نقطة)", "Monthly (pts)"), fontSize = 12.sp) },
                        placeholder = { Text(br("بلا حد", "No limit")) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = br("إيقاف تلقائي مع إشعار عند تجاوز السقف", "Auto-pause & notify when cap is reached"),
                        color = W.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = autoPauseOnCap,
                        onCheckedChange = { autoPauseOnCap = it },
                        modifier = Modifier.testTag("bot_routine_field_autopause"),
                        colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color, checkedThumbColor = NajeAccent.onColor,
                            uncheckedTrackColor = W.zinc100, uncheckedBorderColor = W.line, uncheckedThumbColor = W.muted),
                    )
                }
            }

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = sanitizeBotCopy(errorText),
                    color = W.rose,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("bot_routine_editor_error"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(br("إلغاء", "Cancel"), color = Ink)
                }
                Button(
                    onClick = {
                        onSave(
                            BotRoutineDraft(
                                name = name,
                                goal = goal,
                                triggerType = triggerType,
                                scheduleText = scheduleText,
                                timezone = timezone,
                                watchUrl = watchUrl,
                                watchKind = watchKind,
                                dailyCapText = dailyCapText,
                                monthlyCapText = monthlyCapText,
                                autoPauseOnCap = autoPauseOnCap,
                            ),
                        )
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bot_routine_save_btn"),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    if (saving) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = W.inverse)
                    } else {
                        Text(if (initial == null) br("إنشاء", "Create") else br("حفظ التعديلات", "Save changes"))
                    }
                }
            }
        }
    }
}

// ── Webhook URL Copy Well (P06-06) ───────────────────────────────────────────

@Composable
fun BotRoutineWebhookUrlBox(
    url: String,
    signatureHeader: String,
    routineId: String,
    copied: Boolean,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(W.emerald.copy(alpha = if (IsDark) 0.12f else 0.07f))
            .border(1.dp, W.emerald.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("bot_routine_webhook_box_$routineId"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Webhook, contentDescription = null, tint = W.emerald, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = br("رابط الـ Webhook الموقّع", "Signed webhook URL"),
                color = Ink,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (copied) W.emerald else W.ink)
                    .clickable(onClick = onCopy)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("bot_routine_copy_webhook_$routineId"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = null,
                    tint = W.inverse,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (copied) br("تم النسخ", "Copied") else br("نسخ الرابط", "Copy URL"),
                    color = W.inverse,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = url,
                color = Ink,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(W.canvas.copy(alpha = if (IsDark) 0.55f else 0.80f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("bot_routine_webhook_url_$routineId"),
            )
        }
        Text(
            text = br(
                "يتطلب توقيع HMAC عبر الترويسة: $signatureHeader",
                "Requires HMAC signature header: $signatureHeader",
            ),
            color = W.muted,
            fontSize = 10.5.sp,
        )
    }
}

// ── Budget Strip Component (P06-11) ──────────────────────────────────────────

@Composable
fun BotRoutineBudgetStrip(
    budget: BotRoutineBudget,
    pausedReason: String?,
    routineId: String,
    modifier: Modifier = Modifier,
) {
    val exceeded = budget.isAnyExceeded
    val accent = if (exceeded) W.rose else W.amber
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = if (IsDark) 0.12f else 0.07f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("bot_routine_budget_$routineId"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (exceeded || !pausedReason.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = W.rose, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = sanitizeBotCopy(pausedReason).ifBlank {
                        br("توقف تلقائياً لتجاوز سقف الميزانية.", "Auto-paused after reaching budget cap.")
                    },
                    color = W.rose,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        budget.dailyCap?.let { cap ->
            BudgetBarRow(
                label = br("السقف اليومي", "Daily cap"),
                spent = budget.dailySpent,
                cap = cap,
                ratio = budget.dailyRatio,
            )
        }
        budget.monthlyCap?.let { cap ->
            BudgetBarRow(
                label = br("السقف الشهري", "Monthly cap"),
                spent = budget.monthlySpent,
                cap = cap,
                ratio = budget.monthlyRatio,
            )
        }
    }
}

@Composable
private fun BudgetBarRow(
    label: String,
    spent: Double,
    cap: Double,
    ratio: Float,
) {
    val barColor = when {
        ratio >= 1f -> W.rose
        ratio >= 0.8f -> W.amber
        else -> W.emerald
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, color = W.muted, fontSize = 11.sp)
            Text(
                text = "${formatRoutinePoints(spent, !Lang.rtl)} / ${formatRoutinePoints(cap, !Lang.rtl)}",
                color = Ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = barColor,
            trackColor = W.zinc100,
        )
    }
}

// ── Run History Sheet — Last 50 Runs (P06-09) ────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotRoutineRunsSheet(
    routine: BotRoutineRecord,
    preview: Boolean = false,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var runs by remember(routine.id) { mutableStateOf(normalizeRoutineRuns(routine.recentRuns)) }
    var filter by remember(routine.id) { mutableStateOf(BotRoutineRunFilter.ALL) }
    var loading by remember(routine.id) { mutableStateOf(!preview) }
    var comingSoon by remember(routine.id) { mutableStateOf(false) }
    var comingSoonMsg by remember(routine.id) { mutableStateOf<Pair<String, String>?>(null) }
    var error by remember(routine.id) { mutableStateOf<BotArabicError?>(null) }

    fun loadRuns() {
        if (preview) return
        scope.launch {
            loading = true
            error = null
            when (val res = BotApi.listRoutineRuns(routine.id, limit = BOT_ROUTINE_RUNS_MAX)) {
                is BotApiResult.Success -> {
                    comingSoon = false
                    runs = normalizeRoutineRuns(res.data)
                }
                is BotApiResult.ComingSoon -> {
                    if (routine.recentRuns.isNotEmpty()) {
                        comingSoon = false
                        runs = normalizeRoutineRuns(routine.recentRuns)
                    } else {
                        comingSoon = true
                        comingSoonMsg = res.messageAr to res.messageEn
                    }
                }
                is BotApiResult.Error -> error = res.error
            }
            loading = false
        }
    }

    LaunchedEffect(routine.id, preview) {
        if (!preview) loadRuns()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        BotRoutineRunsContent(
            routine = routine,
            runs = runs,
            filter = filter,
            loading = loading,
            comingSoon = comingSoon,
            comingSoonMsg = comingSoonMsg,
            error = error,
            onFilterChange = { filter = it },
            onRefresh = { loadRuns() },
        )
    }
}

@Composable
fun BotRoutineRunsContent(
    routine: BotRoutineRecord,
    runs: List<BotRoutineRunRecord>,
    filter: BotRoutineRunFilter,
    loading: Boolean,
    comingSoon: Boolean,
    comingSoonMsg: Pair<String, String>?,
    error: BotArabicError?,
    onFilterChange: (BotRoutineRunFilter) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val capped = remember(runs) { normalizeRoutineRuns(runs) }
    val summary = remember(capped) { summarizeRoutineRuns(capped) }
    val visible = remember(capped, filter) { filterRoutineRuns(capped, filter) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
            .testTag("bot_routine_runs_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = br("سجل التشغيلات (آخر ٥٠)", "Run history (last 50)"),
                    color = Ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = routine.displayName(),
                    color = W.muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.floatingCircle()) {
                Icon(Icons.Outlined.Refresh, contentDescription = br("تحديث", "Refresh"), tint = Ink)
            }
        }

        if (routine.budget.hasAnyCap || routine.budget.isAnyExceeded) {
            BotRoutineBudgetStrip(
                budget = routine.budget,
                pausedReason = routine.pausedReason,
                routineId = "${routine.id}_runs",
            )
        }

        if (!comingSoon && capped.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RunStatPill(
                    label = br("التشغيلات", "Runs"),
                    value = "${summary.total}/$BOT_ROUTINE_RUNS_MAX",
                    accent = Ink,
                    modifier = Modifier.weight(1f),
                )
                RunStatPill(
                    label = br("نجحت", "OK"),
                    value = summary.succeeded.toString(),
                    accent = W.emerald,
                    modifier = Modifier.weight(1f),
                )
                RunStatPill(
                    label = br("فشلت", "Failed"),
                    value = summary.failed.toString(),
                    accent = W.rose,
                    modifier = Modifier.weight(1f),
                )
                RunStatPill(
                    label = br("التكلفة", "Cost"),
                    value = formatRoutinePoints(summary.totalCost, !Lang.rtl),
                    accent = W.amber,
                    modifier = Modifier.weight(1.2f),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotRoutineRunFilter.entries.forEach { f ->
                    val selected = filter == f
                    Text(
                        text = f.label(!Lang.rtl),
                        color = if (selected) NajeAccent.onColor else Ink,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) NajeAccent.color else W.groupedCard)
                            .border(1.dp, if (selected) NajeAccent.color else W.line.copy(alpha = .6f), RoundedCornerShape(999.dp))
                            .clickable { onFilterChange(f) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("bot_routine_run_filter_${f.name.lowercase()}"),
                    )
                }
            }
        }

        if (loading && capped.isEmpty() && !comingSoon) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        error?.let { err ->
            Text(
                text = err.message(!Lang.rtl),
                color = W.rose,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        when {
            comingSoon -> {
                BotComingSoonCard(
                    messageAr = comingSoonMsg?.first ?: "سجل تشغيلات الروتين قريباً على حسابك.",
                    messageEn = comingSoonMsg?.second ?: Loc.en("Routine run history is coming soon."),
                )
            }
            !loading && visible.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 16.dp, lift = 4.dp)
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = W.muted, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = br("لا توجد تشغيلات مسجّلة بعد", "No recorded runs yet"),
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            else -> {
                visible.forEach { run ->
                    BotRoutineRunRow(run = run)
                }
            }
        }
    }
}

@Composable
private fun RunStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(W.zinc100)
            .border(1.dp, W.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(text = label, color = W.muted, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun BotRoutineRunRow(run: BotRoutineRunRecord) {
    val color = run.status.toneColor()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 14.dp, lift = 3.dp)
            .padding(12.dp)
            .testTag("bot_routine_run_${run.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(run.status.icon(), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = run.status.label(!Lang.rtl),
                color = color,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            if (run.cost > 0.0) {
                Text(
                    text = formatRoutinePoints(run.cost, !Lang.rtl),
                    color = W.amber,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
            }
            if (run.startedAt > 0L) {
                Text(
                    text = formatRoutineTimestamp(run.startedAt, !Lang.rtl),
                    color = W.muted,
                    fontSize = 11.sp,
                )
            }
        }
        if (run.durationMs > 0L) {
            val sec = run.durationMs / 1000.0
            Text(
                text = br("المدة: ", "Duration: ") + String.format(Locale.US, "%.1fs", sec),
                color = W.muted,
                fontSize = 11.sp,
            )
        }
        if (run.displaySummary().isNotBlank()) {
            Text(
                text = run.displaySummary(),
                color = Ink,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
        }
        run.displayError(!Lang.rtl)?.let { errMsg ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.14f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                    .padding(9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(text = errMsg, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                run.displayNextStep()?.let { hint ->
                    Text(text = hint, color = W.muted, fontSize = 11.sp)
                }
            }
        }
    }
}

