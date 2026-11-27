package com.qelva.naje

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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Naje Bot Routines & Triggers management screen (P06-10, P06-09, P06-11).
 *
 * - Glass style (`Modifier.najeGlass`), Arabic-first RTL, English toggle (`Lang.en`).
 * - Entry hidden unless `NAJE_BOT_*` feature flags are enabled by the server; shows Arabic «قريباً»
 *   whenever any server endpoint is missing or not enabled — never crashes.
 * - Never displays model or vendor names (all dynamic copy passes through [sanitizeBotCopy]).
 */

private fun br(ar: String, en: String): String = if (Lang.en) en else ar

const val DEFAULT_BOT_ROUTINE_TIMEZONE = "Asia/Hebron"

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

    fun label(en: Boolean = Lang.en): String = if (en) labelEn else labelAr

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

    fun label(en: Boolean = Lang.en): String = if (en) labelEn else labelAr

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

    fun label(en: Boolean = Lang.en): String = if (en) labelEn else labelAr

    @Composable
    fun accentColor(): Color = when (this) {
        ALL -> Ink
        ACTIVE -> W.emerald
        PAUSED -> W.amber
        WEBHOOK -> W.live
    }
}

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

    fun displayName(): String = sanitizeBotCopy(name).ifBlank { id }
    fun displayGoal(): String = sanitizeBotCopy(goal)

    fun displaySchedule(en: Boolean = Lang.en): String {
        val natural = sanitizeBotCopy(scheduleText)
        if (natural.isNotBlank()) return natural
        if (cron.isNotBlank()) return cron
        return when (triggerType) {
            BotRoutineTriggerType.WEBHOOK -> if (en) "Triggered by signed webhook" else "يعمل عند وصول Webhook موقّع"
            BotRoutineTriggerType.ONE_SHOT -> if (en) "One-time reminder" else "تذكير لمرة واحدة"
            BotRoutineTriggerType.WATCH -> if (en) "Periodic watch check" else "فحص مراقبة دوري"
            BotRoutineTriggerType.SCHEDULE -> if (en) "Scheduled routine" else "روتين مجدول"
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
) {
    fun toFallbackRecord(id: String, botId: String = ""): BotRoutineRecord {
        val now = System.currentTimeMillis()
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
    fun label(en: Boolean = Lang.en): String = if (en) labelEn else labelAr
}

data class BotRoutineSchedulePreset(
    val phraseAr: String,
    val phraseEn: String,
    val triggerType: BotRoutineTriggerType = BotRoutineTriggerType.SCHEDULE,
) {
    fun phrase(en: Boolean = Lang.en): String = if (en) phraseEn else phraseAr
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
    en: Boolean = Lang.en,
): String {
    val clean = normalizeArabicDigits(scheduleText.trim())
    if (clean.isEmpty()) {
        return when (triggerType) {
            BotRoutineTriggerType.WEBHOOK -> if (en) "Runs whenever a signed webhook hits its endpoint." else "يعمل فور وصول طلب Webhook موقّع للرابط."
            BotRoutineTriggerType.ONE_SHOT -> if (en) "Example: \"In 2 hours\" or \"Tomorrow 8 AM\"" else "مثال: «بعد ساعتين» أو «بكرا ٨ الصبح»"
            BotRoutineTriggerType.WATCH -> if (en) "Example: \"Every 2 hours\" or \"Every day 9 AM\"" else "مثال: «كل ساعتين» أو «كل يوم ٩ الصبح»"
            BotRoutineTriggerType.SCHEDULE -> if (en) "Example: \"Every Thursday 9 AM\" or \"0 8 * * *\"" else "مثال: «كل خميس ٩ الصبح» أو «أول يوم بكل شهر» أو «0 8 * * *»"
        }
    }
    if (CRON_FIVE_FIELD_REGEX.matches(clean)) {
        return if (en) "Cron expression recognized ($clean)" else "تعبير Cron صالح ($clean)"
    }
    val lower = clean.lowercase()
    return when {
        lower.contains("أول يوم") || lower.contains("اول يوم") || lower.contains("first day") ->
            if (en) "Monthly on day 1" else "شهرياً في أول يوم من كل شهر"
        lower.contains("كل خميس") || lower.contains("every thursday") ->
            if (en) "Weekly every Thursday" else "أسبوعياً كل يوم خميس"
        lower.contains("كل جمعة") || lower.contains("كل جمعه") || lower.contains("every friday") ->
            if (en) "Weekly every Friday" else "أسبوعياً كل يوم جمعة"
        lower.contains("كل أحد") || lower.contains("كل احد") || lower.contains("every sunday") ->
            if (en) "Weekly every Sunday" else "أسبوعياً كل يوم أحد"
        lower.contains("كل يوم") || lower.contains("يومياً") || lower.contains("يوميا") || lower.contains("every day") || lower.contains("daily") ->
            if (en) "Daily recurring schedule" else "جدول يومي متكرر"
        lower.contains("كل ساعة") || lower.contains("كل ساعه") || lower.contains("every hour") || lower.contains("hourly") ->
            if (en) "Hourly recurring schedule" else "جدول متكرر كل ساعة"
        lower.contains("كل ساعتين") || lower.contains("every 2 hours") ->
            if (en) "Repeats every 2 hours" else "يتكرر كل ساعتين"
        lower.contains("بعد ") || lower.startsWith("in ") || lower.contains("بكرا") || lower.contains("غداً") || lower.contains("tomorrow") ->
            if (en) "One-shot reminder time" else "تذكير لمرة واحدة بالموعد المحدد"
        else ->
            if (en) "Natural-language schedule (parsed by server)" else "صيغة طبيعية — سيحلّلها المجدول حسب منطقتك"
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

fun validateBotRoutineDraft(draft: BotRoutineDraft): BotRoutineValidation {
    val errsAr = mutableListOf<String>()
    val errsEn = mutableListOf<String>()

    if (draft.name.trim().length < 2) {
        errsAr += "اسم الروتين يجب أن يكون حرفين على الأقل."
        errsEn += "Routine name must be at least 2 characters."
    }
    if (draft.goal.trim().length < 3) {
        errsAr += "اكتب هدفاً واضحاً لما سيفعله البوت في هذا الروتين."
        errsEn += "Enter a clear goal for what the bot should do."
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
    return BotRoutineValidation(errsAr.isEmpty(), errsAr, errsEn)
}

// ── JSON Serialization & Parsing ─────────────────────────────────────────────

fun buildBotRoutinePayload(draft: BotRoutineDraft, botId: String? = null): JSONObject {
    val cleanZone = draft.timezone.trim().ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE }
    val cleanSchedule = draft.scheduleText.trim()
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
    botId?.trim()?.takeIf { it.isNotEmpty() }?.let { body.put("botId", it) }
    return body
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

    val status = BotRoutineStatus.fromWire(
        raw = obj.optString("status"),
        enabled = enabled,
        budgetExceeded = budgetExceeded,
        pausedReason = pausedReason,
    )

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
            createdAt = now - 864_000_000L,
            updatedAt = now - 3_600_000L,
        ),
        BotRoutineRecord(
            id = "rt_weekly_report",
            name = "تقرير المبيعات الأسبوعي",
            goal = "اجمع أرقام الأسبوع وحضّر مقارنة مع الأسبوع الماضي.",
            triggerType = BotRoutineTriggerType.SCHEDULE,
            status = BotRoutineStatus.PAUSED,
            enabled = false,
            scheduleText = "كل خميس ٩ الصبح",
            cron = "0 9 * * 4",
            timezone = "Asia/Riyadh",
            lastRunAt = now - 259_200_000L,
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
            createdAt = now - 432_000_000L,
            updatedAt = now - 1_800_000L,
        ),
    )
}

internal fun formatRoutineTimestamp(epochMs: Long, en: Boolean = Lang.en): String {
    if (epochMs <= 0L) return ""
    val fmt = SimpleDateFormat("dd MMM · HH:mm", if (en) Locale.US else Locale("ar"))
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
            imageVector = if (Lang.en) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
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
    val scope = rememberCoroutineScope()
    var routines by remember { mutableStateOf(if (preview) sampleBotRoutines() else emptyList()) }
    var filter by remember { mutableStateOf(BotRoutineFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(!preview) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var editorOpen by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<BotRoutineRecord?>(null) }
    var savingEditor by remember { mutableStateOf(false) }
    var editorError by remember { mutableStateOf<String?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<BotRoutineRecord?>(null) }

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
        containerColor = Bar,
    ) {
        BotRoutinesContent(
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
                    editorError = if (Lang.en) validation.errorsEn.firstOrNull() else validation.errorsAr.firstOrNull()
                    return@BotRoutineEditorSheet
                }
                if (preview) {
                    val rec = if (editingRoutine != null) {
                        editingRoutine!!.copy(
                            name = sanitizeBotCopy(draft.name.trim()),
                            goal = sanitizeBotCopy(draft.goal.trim()),
                            triggerType = draft.triggerType,
                            scheduleText = draft.scheduleText.trim(),
                            timezone = draft.timezone.trim().ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE },
                            watchUrl = draft.watchUrl.trim().takeIf { it.isNotEmpty() },
                            watchKind = draft.watchKind.trim().takeIf { it.isNotEmpty() },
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
                            editorError = res.error.message(Lang.en)
                        }
                    }
                    savingEditor = false
                }
            },
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            containerColor = Bar,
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
    modifier: Modifier = Modifier,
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
                modifier = Modifier.testTag("bot_routines_refresh"),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = br("تحديث", "Refresh"), tint = Ink)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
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
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotRoutineFilter.entries.forEach { f ->
                    val selected = filter == f
                    val accent = f.accentColor()
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) accent.copy(alpha = if (IsDark) 0.22f else 0.12f)
                                else W.zinc100,
                            )
                            .border(
                                1.dp,
                                if (selected) accent.copy(alpha = 0.45f) else W.line,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { onFilterChange(f) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("bot_routine_filter_${f.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${f.label(Lang.en)} (${counts[f] ?: 0})",
                            color = if (selected) accent else Ink,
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
                    Text(err.message(Lang.en), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(err.nextStep(Lang.en), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }

        when {
            comingSoon -> {
                BotComingSoonCard(
                    messageAr = comingSoonMsg?.first ?: "شاشة الروتينات والمحفّزات قريباً على حسابك.",
                    messageEn = comingSoonMsg?.second ?: "Routines & triggers are coming soon.",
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
                            shape = RoundedCornerShape(12.dp),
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
                        onEdit = { onEditClick(routine) },
                        onTogglePause = { onTogglePause(routine) },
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
    onEdit: () -> Unit,
    onTogglePause: () -> Unit,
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
                    text = routine.triggerType.label(Lang.en),
                    color = W.muted,
                    fontSize = 11.5.sp,
                )
            }
            Text(
                text = routine.status.label(Lang.en),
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
                text = routine.displaySchedule(Lang.en),
            )
            RoutineMetaChip(
                icon = Icons.Outlined.Public,
                text = routine.timezone.ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE },
            )
            if (routine.nextRunAt > 0L && !routine.isPaused) {
                RoutineMetaChip(
                    icon = Icons.Outlined.Schedule,
                    text = br("القادم: ", "Next: ") + formatRoutineTimestamp(routine.nextRunAt, Lang.en),
                )
            }
        }

        // ── Action Row ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = if (IsDark) 0.16f else 0.09f))
            .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = tint,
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Bar,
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
                            "شو بدك البوت يعمل كل ما يشتغل هالروتين؟",
                            "What should the bot do every time this routine runs?",
                        ),
                    )
                },
                shape = RoundedCornerShape(14.dp),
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
                    val accent = t.accentColor()
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent.copy(alpha = if (IsDark) 0.22f else 0.12f) else W.zinc100)
                            .border(1.dp, if (selected) accent.copy(alpha = 0.45f) else W.line, RoundedCornerShape(12.dp))
                            .clickable { triggerType = t }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("bot_routine_trigger_${t.wire}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(t.icon(), contentDescription = null, tint = if (selected) accent else W.muted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = t.label(Lang.en),
                            color = if (selected) accent else Ink,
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
                )

                Text(
                    text = describeScheduleHint(scheduleText, triggerType, Lang.en),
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
                        val phrase = preset.phrase(Lang.en)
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
                        text = "${tz.label(Lang.en)} · ${tz.id}",
                        color = if (selected) W.live else Ink,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) W.live.copy(alpha = if (IsDark) 0.20f else 0.11f) else W.zinc100)
                            .border(1.dp, if (selected) W.live.copy(alpha = 0.40f) else W.line, RoundedCornerShape(999.dp))
                            .clickable { timezone = tz.id }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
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
                    shape = RoundedCornerShape(12.dp),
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
                            ),
                        )
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bot_routine_save_btn"),
                    shape = RoundedCornerShape(12.dp),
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
