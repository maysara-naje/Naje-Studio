package com.qelva.naje

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Naje Bot Plans, Usage Meter, Budget Alerts & Heavy Computer Quota Queue UI
 * (P11-01, P11-02, P11-03, P11-07).
 *
 * Principles:
 * - Zero hardcoded bot plan limits or invented prices: all tier limits come strictly from the server.
 * - Usage breakdown per day / bot / feature + 50/80/100% budget alerts & soft-stop state.
 * - Truthful «بالدور» (In queue) UI with live position when a heavy computer is queued due to regional quota.
 * - Arabic-first RTL glass design with `!Lang.rtl` toggle support, zero vendor/model names, and
 *   fail-closed Arabic «قريباً» states when server endpoints are not yet mounted.
 */

private fun bu(ar: String, en: String): String = Loc.pick(ar, en)

private fun JSONObject.optCleanStr(vararg keys: String): String {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optString(k, "").trim()
        if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return ""
}

private fun JSONObject.optFiniteDouble(vararg keys: String): Double? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val raw = opt(k)
        val d = when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.trim().toDoubleOrNull()
            else -> null
        }
        if (d != null && d.isFinite()) return d
    }
    return null
}

private fun JSONObject.optFiniteInt(vararg keys: String): Int? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val raw = opt(k)
        val n = when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        }
        if (n != null) return n
    }
    return null
}

private fun JSONObject.optFiniteLong(vararg keys: String): Long? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val raw = opt(k)
        val n = when (raw) {
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull()
            else -> null
        }
        if (n != null) return n
    }
    return null
}

private fun JSONObject.optBoolOrNull(vararg keys: String): Boolean? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        when (val raw = opt(k)) {
            is Boolean -> return raw
            is Number -> return raw.toInt() == 1
            is String -> {
                val t = raw.trim().lowercase(Locale.US)
                if (t == "true" || t == "1" || t == "yes") return true
                if (t == "false" || t == "0" || t == "no") return false
            }
        }
    }
    return null
}

private fun isUnlimitedValue(raw: Any?): Boolean = when (raw) {
    is Number -> raw.toDouble() < 0.0
    is String -> raw.trim().lowercase(Locale.US) in setOf("unlimited", "inf", "infinity", "∞", "-1")
    else -> false
}

// ── Usage Range & Breakdown Tabs ─────────────────────────────────────────────

enum class BotUsageRange(val wire: String, val days: Int) {
    TODAY("today", 1),
    DAYS_7("7d", 7),
    DAYS_30("30d", 30);

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        TODAY -> Loc.pick("اليوم", "Today", en)
        DAYS_7 -> Loc.pick("٧ أيام", "7 days", en)
        DAYS_30 -> Loc.pick("٣٠ يوم", "30 days", en)
    }

    companion object {
        fun fromWire(raw: String?): BotUsageRange = when (raw?.trim()?.lowercase(Locale.US)) {
            "today", "1d", "day" -> TODAY
            "30d", "month", "30" -> DAYS_30
            else -> DAYS_7
        }
    }
}

enum class BotUsageBreakdownTab {
    BY_DAY,
    BY_BOT,
    BY_FEATURE;

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        BY_DAY -> Loc.pick("حسب اليوم", "By day", en)
        BY_BOT -> Loc.pick("حسب المساعد", "By assistant", en)
        BY_FEATURE -> Loc.pick("حسب الميزة", "By feature", en)
    }
}

// ── Budget Alerts Models (P11-03) ────────────────────────────────────────────

enum class BotBudgetAlertLevel(val thresholdPct: Int) {
    OK(0),
    WARN_50(50),
    WARN_80(80),
    LIMIT_100(100);

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        OK -> Loc.pick("ضمن الحد الطبيعي", "Within budget", en)
        WARN_50 -> Loc.pick("وصلت ٥٠٪", "50% reached", en)
        WARN_80 -> Loc.pick("وصلت ٨٠٪", "80% reached", en)
        LIMIT_100 -> Loc.pick("وصلت ١٠٠٪", "100% limit reached", en)
    }

    companion object {
        fun fromPercent(pct: Double?, softStopped: Boolean = false): BotBudgetAlertLevel {
            if (softStopped) return LIMIT_100
            val p = pct ?: return OK
            return when {
                p >= 100.0 -> LIMIT_100
                p >= 80.0 -> WARN_80
                p >= 50.0 -> WARN_50
                else -> OK
            }
        }

        fun fromWire(raw: String?): BotBudgetAlertLevel? = when (raw?.trim()?.lowercase(Locale.US)) {
            "ok", "normal", "healthy", "none" -> OK
            "50", "warn_50", "warning_50", "half", "notice" -> WARN_50
            "80", "warn_80", "warning_80", "high", "warning" -> WARN_80
            "100", "limit_100", "soft_stop", "soft_stopped", "exceeded", "critical", "stopped" -> LIMIT_100
            else -> null
        }
    }
}

data class BotBudgetThresholdState(
    val percent: Int,
    val triggered: Boolean,
    val triggeredAt: Long? = null,
)

data class BotUsageAlertItem(
    val id: String,
    val thresholdPct: Int? = null,
    val metric: String = "",
    val level: BotBudgetAlertLevel = BotBudgetAlertLevel.WARN_80,
    val messageAr: String = "",
    val messageEn: String = "",
    val triggeredAt: Long = 0L,
    val softStop: Boolean = false,
) {
    fun message(en: Boolean = !Lang.rtl): String =
        Loc.pick(messageAr, messageEn, en)
}

data class BotUsageAlertState(
    val percentUsed: Double? = null,
    val level: BotBudgetAlertLevel = BotBudgetAlertLevel.OK,
    val softStopped: Boolean = false,
    val upgradeRecommended: Boolean = false,
    val thresholds: List<BotBudgetThresholdState> = listOf(
        BotBudgetThresholdState(50, false),
        BotBudgetThresholdState(80, false),
        BotBudgetThresholdState(100, false),
    ),
    val messageAr: String = "",
    val messageEn: String = "",
    val upgradeMessageAr: String = "",
    val upgradeMessageEn: String = "",
    val items: List<BotUsageAlertItem> = emptyList(),
) {
    val hasActiveAlert: Boolean
        get() = softStopped || level != BotBudgetAlertLevel.OK

    fun summaryMessage(en: Boolean = !Lang.rtl): String {
        val explicit = Loc.pick(messageAr, messageEn, en)
        if (explicit.isNotBlank()) return explicit
        return when (level) {
            // LIMIT_100 is a budget-level alert; only claim an actual stop when the
            // server explicitly set softStopped — never invent it from the threshold.
            BotBudgetAlertLevel.LIMIT_100 -> if (softStopped) {
                Loc.pick("وصلت إلى ١٠٠٪ من حد باقة المساعد. تم تفعيل الإيقاف المؤقت — يمكنك الترقية للمتابعة فوراً.", "You've reached 100% of your assistant plan budget. Soft stop is active — upgrade your plan to keep running.", en)
            } else {
                Loc.pick("وصلت إلى ١٠٠٪ من حد باقة المساعد لهذه الفترة.", "You've reached 100% of your assistant plan budget for this period.", en)
            }
            BotBudgetAlertLevel.WARN_80 -> Loc.pick("استخدمت ٨٠٪ من حد باقة المساعد لهذه الفترة.", "You've used 80% of your assistant plan budget for this period.", en)
            BotBudgetAlertLevel.WARN_50 -> Loc.pick("تجاوزت ٥٠٪ من حد باقة المساعد لهذه الفترة.", "You've passed 50% of your assistant plan budget for this period.", en)
            BotBudgetAlertLevel.OK -> Loc.pick("استخدام المساعد ضمن الحدود الطبيعية. تصلك تنبيهات تلقائياً عند ٥٠٪ و٨٠٪ و١٠٠٪.", "Assistant usage is within normal limits. Alerts trigger automatically at 50%, 80%, and 100%.", en)
        }
    }

    fun upgradeMessage(en: Boolean = !Lang.rtl): String {
        val explicit = Loc.pick(upgradeMessageAr, upgradeMessageEn, en)
        if (explicit.isNotBlank()) return explicit
        return Loc.pick("رقِّ باقتك للحصول على حدود أعلى لمساعدين ناجي.", "Upgrade your plan for higher assistant limits.", en)
    }
}

/** Reactive lightweight summary badge for Settings / BotBetaSheet entry banners. */
object BotUsageAlertBadge {
    var activeLevel by mutableStateOf(BotBudgetAlertLevel.OK)
        private set
    var softStopped by mutableStateOf(false)
        private set
    var percentUsed by mutableStateOf<Double?>(null)
        private set

    fun update(state: BotUsageAlertState?) {
        if (state == null) return
        activeLevel = state.level
        softStopped = state.softStopped
        percentUsed = state.percentUsed
    }

    fun clear() {
        activeLevel = BotBudgetAlertLevel.OK
        softStopped = false
        percentUsed = null
    }
}

// ── Usage Meter Models (P11-02) ──────────────────────────────────────────────

data class BotUsageTotals(
    val points: Double = 0.0,
    val computerMinutes: Double = 0.0,
    val heavyMinutes: Double? = null,
    val burstMinutes: Double? = null,
    val chatMinutes: Double? = null,
    val standardMinutes: Double? = null,
    val toolCalls: Int = 0,
    val tokens: Long = 0L,
    val storageGb: Double? = null,
    val storageMb: Double? = null,
) {
    val isEmpty: Boolean
        get() = points <= 0.0 && computerMinutes <= 0.0 && toolCalls <= 0 && tokens <= 0L && (storageGb ?: 0.0) <= 0.0 && (storageMb ?: 0.0) <= 0.0
}

data class BotUsageDayRow(
    val date: String,
    val points: Double = 0.0,
    val computerMinutes: Double = 0.0,
    val toolCalls: Int = 0,
    val tokens: Long = 0L,
    val byFeature: Map<String, Double> = emptyMap(),
)

data class BotUsageBotRow(
    val botId: String,
    val botName: String,
    val points: Double = 0.0,
    val computerMinutes: Double = 0.0,
    val toolCalls: Int = 0,
    val tokens: Long = 0L,
    val sharePct: Double? = null,
)

data class BotUsageFeatureRow(
    val key: String,
    val labelAr: String? = null,
    val labelEn: String? = null,
    val points: Double = 0.0,
    val computerMinutes: Double = 0.0,
    val toolCalls: Int = 0,
    val tokens: Long = 0L,
) {
    fun displayLabel(en: Boolean = !Lang.rtl): String {
        val direct = if (en) labelEn?.takeIf { it.isNotBlank() } else labelAr?.takeIf { it.isNotBlank() }
        if (direct != null) return sanitizeBotCopy(direct)
        return localizedBotFeatureLabel(key, en)
    }
}

data class BotUsageReport(
    val range: BotUsageRange = BotUsageRange.DAYS_7,
    val totals: BotUsageTotals = BotUsageTotals(),
    val byDay: List<BotUsageDayRow> = emptyList(),
    val byBot: List<BotUsageBotRow> = emptyList(),
    val byFeature: List<BotUsageFeatureRow> = emptyList(),
    val alerts: BotUsageAlertState = BotUsageAlertState(),
    val reconciledWithLedger: Boolean? = null,
    val ledgerPoints: Double? = null,
    val ledgerDeltaPct: Double? = null,
    val planId: String? = null,
    val planNameAr: String? = null,
    val planNameEn: String? = null,
    val updatedAt: Long = 0L,
)

// ── Bot Plan Limits Models (P11-01 — 100% Server-Driven, Zero Hardcoding) ────

data class BotPlanExtraLimit(
    val key: String,
    val labelAr: String,
    val labelEn: String,
    val valueTextAr: String,
    val valueTextEn: String,
) {
    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)
    fun valueText(en: Boolean = !Lang.rtl): String = Loc.pick(valueTextAr, valueTextEn, en)
}

/**
 * Every numeric limit is nullable so client NEVER invents or hardcodes defaults.
 * Unlimited capabilities are explicitly tracked in [unlimitedKeys].
 */
data class BotPlanLimits(
    val computerMinutes: Double? = null,
    val maxBots: Int? = null,
    val maxRoutines: Int? = null,
    val maxConnectors: Int? = null,
    val storageGb: Double? = null,
    val storageMb: Double? = null,
    val unlimitedKeys: Set<String> = emptySet(),
    val extraLimits: List<BotPlanExtraLimit> = emptyList(),
) {
    val hasAnyValue: Boolean
        get() = computerMinutes != null || maxBots != null || maxRoutines != null ||
            maxConnectors != null || storageGb != null || storageMb != null ||
            unlimitedKeys.isNotEmpty() || extraLimits.isNotEmpty()
}

data class BotPlanCurrentUsage(
    val computerMinutesUsed: Double? = null,
    val botsUsed: Int? = null,
    val routinesUsed: Int? = null,
    val connectorsUsed: Int? = null,
    val storageGbUsed: Double? = null,
    val storageMbUsed: Double? = null,
)

data class BotPlanTierSpec(
    val id: String,
    val nameAr: String? = null,
    val nameEn: String? = null,
    val isCurrent: Boolean = false,
    val priceLabel: String? = null,
    val pendingOwnerConfig: Boolean = false,
    val limits: BotPlanLimits = BotPlanLimits(),
    val upgradeMessageAr: String? = null,
    val upgradeMessageEn: String? = null,
) {
    fun displayName(en: Boolean = !Lang.rtl): String {
        val raw = if (en) nameEn?.takeIf { it.isNotBlank() } else nameAr?.takeIf { it.isNotBlank() }
        if (raw != null) return sanitizeBotCopy(raw)
        return when (id.trim().lowercase(Locale.US)) {
            "free" -> Loc.pick("مجاني", "Free", en)
            "pro" -> "Pro"
            "max" -> "Max"
            "core" -> "Core"
            "lite" -> "Lite"
            "ultra" -> "Ultra"
            "studio" -> "Studio"
            "enterprise" -> Loc.pick("للشركات", "Enterprise", en)
            else -> sanitizeBotCopy(id)
        }
    }
}

data class BotPlansSnapshot(
    val currentPlanId: String? = null,
    val currentPlanNameAr: String? = null,
    val currentPlanNameEn: String? = null,
    val tiers: List<BotPlanTierSpec> = emptyList(),
    val currentUsage: BotPlanCurrentUsage? = null,
    val alerts: BotUsageAlertState? = null,
    val configured: Boolean = true,
    val noteAr: String? = null,
    val noteEn: String? = null,
) {
    fun currentTier(): BotPlanTierSpec? =
        tiers.firstOrNull { it.isCurrent }
            ?: currentPlanId?.let { cid -> tiers.firstOrNull { it.id.equals(cid, ignoreCase = true) } }
            ?: tiers.firstOrNull()
}

/**
 * Computer queue route chain. The mounted queue contract first, then the legacy
 * bot-scoped alias, then session status (which also carries queue state).
 * Every hop only fires when the previous route is unmounted ([BotApiResult.ComingSoon]).
 */
internal object BotComputerQueueRoutes {
    const val QUEUE = "/api/computer/queue"
    const val BOT_QUEUE = "/api/bot/computer/queue"
    const val STATUS = "/api/computer/status"
    val statusPaths: List<String> = listOf(QUEUE, BOT_QUEUE, STATUS)

    const val QUEUE_CANCEL = "/api/computer/queue/cancel"
    const val BOT_QUEUE_LEAVE = "/api/bot/computer/queue"
    val leavePaths: List<String> = listOf(QUEUE, BOT_QUEUE_LEAVE)
}

// ── Heavy Computer Quota Queue Models (P11-07) ───────────────────────────────

data class BotComputerQueueState(
    val queued: Boolean = false,
    val position: Int? = null,
    val queueLength: Int? = null,
    val estimatedWaitSec: Int? = null,
    val tier: String? = null,
    val region: String? = null,
    val ticketId: String? = null,
    val reasonAr: String? = null,
    val reasonEn: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isActiveQueue: Boolean
        get() = queued || (position != null && position > 0)

    fun badgeText(en: Boolean = !Lang.rtl): String {
        val base = Loc.pick("بالدور", "In queue", en)
        val pos = position?.takeIf { it > 0 } ?: return base
        return Loc.pick("$base · رقم $pos", "$base · #$pos", en)
    }

    fun positionHeadline(en: Boolean = !Lang.rtl): String {
        val pos = position?.takeIf { it > 0 }
        val total = queueLength?.takeIf { it > 0 && (pos == null || it >= pos) }
        return when {
            pos != null && total != null -> Loc.pick("دورك رقم $pos من $total", "Position #$pos of $total", en)
            pos != null -> Loc.pick("دورك رقم $pos في الانتظار", "Position #$pos in queue", en)
            else -> Loc.pick("بانتظار دورك لتشغيل الجهاز", "Waiting in queue", en)
        }
    }

    fun etaLabel(en: Boolean = !Lang.rtl): String? {
        val sec = estimatedWaitSec?.takeIf { it > 0 } ?: return null
        return when {
            sec < 60 -> Loc.pick("الوقت المتوقع: نحو $sec ثانية", "Est. wait: ~${sec}s", en)
            else -> {
                val mins = max(1, (sec + 30) / 60)
                Loc.pick("الوقت المتوقع: نحو $mins دقيقة", "Est. wait: ~$mins min", en)
            }
        }
    }

    fun description(en: Boolean = !Lang.rtl): String {
        val explicit = if (en) reasonEn?.takeIf { it.isNotBlank() } else reasonAr?.takeIf { it.isNotBlank() }
        if (explicit != null) return sanitizeBotCopy(explicit)
        return Loc.pick("الكمبيوتر القوي عليه ضغط حالياً — حجزنا لك مكانك بالدور ورح يشتغل جهازك تلقائياً فور توفر الموارد، بدون الحاجة لإعادة المحاولة.", "Heavy computers are currently at regional capacity. Your spot is reserved and the machine will start automatically as soon as resources free up.", en)
    }
}

/**
 * True only when a leave-queue response explicitly confirms the ticket was cancelled.
 * `{}` or an unconfirmed body keeps the ticket live in the UI.
 */
internal fun isQueueLeaveConfirmed(json: JSONObject): Boolean =
    json.optBoolean("ok", json.optBoolean("cancelled", json.optBoolean("left", json.optBoolean("disconnected", false))))

// ── Defensive JSON Parsers ───────────────────────────────────────────────────

fun localizedBotFeatureLabel(key: String, en: Boolean = !Lang.rtl): String {
    val norm = key.trim().lowercase(Locale.US)
    return when {
        norm in setOf("computer", "computer_heavy", "heavy", "desktop", "vm") ->
            Loc.pick("الكمبيوتر القوي", "Heavy computer", en)
        norm in setOf("burst", "computer_burst") ->
            Loc.pick("كمبيوتر Burst", "Burst computer (8 vCPU)", en)
        norm in setOf("chat_computer", "computer_chat", "chat_container") ->
            Loc.pick("حاوية الدردشة", "Chat container", en)
        norm in setOf("standard", "computer_standard") ->
            Loc.pick("الكمبيوتر القياسي", "Standard computer", en)
        norm.startsWith("shell") || norm == "terminal" ->
            Loc.pick("الطرفية والأوامر", "Shell & terminal", en)
        norm.startsWith("file") || norm == "files" ->
            Loc.pick("ملفات الكمبيوتر", "Workspace files", en)
        norm.startsWith("browser") ->
            Loc.pick("المتصفح الآلي", "Browser automation", en)
        norm.startsWith("tool") ->
            Loc.pick("استدعاءات الأدوات", "Tool calls", en)
        norm.startsWith("research") || norm == "search" || norm == "web" ->
            Loc.pick("البحث العميق", "Deep research & search", en)
        norm.startsWith("routine") || norm.startsWith("trigger") || norm == "cron" ->
            Loc.pick("الروتينات والمحفّزات", "Routines & triggers", en)
        norm.startsWith("connector") || norm == "mcp" ->
            Loc.pick("الموصّلات", "Connectors", en)
        norm.startsWith("memory") ->
            Loc.pick("الذاكرة", "Assistant memory", en)
        norm.startsWith("page") || norm == "canvas" || norm.startsWith("artifact") ->
            Loc.pick("الصفحات والـ Artifacts", "Pages & Artifacts", en)
        norm.startsWith("voice") || norm == "audio" || norm == "tts" || norm == "stt" ->
            Loc.pick("الصوت والمذكرات", "Voice & audio", en)
        norm.startsWith("storage") || norm == "disk" ->
            Loc.pick("التخزين", "Storage", en)
        norm.startsWith("image") || norm.startsWith("brand") ->
            Loc.pick("الصور والهوية", "Images & Brand", en)
        norm.startsWith("video") || norm.startsWith("motion") ->
            Loc.pick("الفيديو والحركة", "Video & Motion", en)
        norm.startsWith("build") || norm == "code" ->
            Loc.pick("ناجي Build", "Naje Build", en)
        norm.startsWith("token") || norm == "text" || norm == "chat" ->
            Loc.pick("المحادثات والتوكنز", "Chat & tokens", en)
        norm.startsWith("subagent") ->
            Loc.pick("المساعدين الفرعيين", "Subagents", en)
        else -> sanitizeBotCopy(key.replace('_', ' ')).ifBlank { Loc.pick("أخرى", "Other", en) }
    }
}

fun parseBotUsageAlertState(json: JSONObject?): BotUsageAlertState {
    if (json == null) return BotUsageAlertState()
    val alertsObj = json.optJSONObject("alerts")
        ?: json.optJSONObject("budgetAlerts")
        ?: json.optJSONObject("budget_alerts")
        ?: json.optJSONObject("budget")
        ?: json.optJSONObject("alertState")
        ?: json

    val pct = alertsObj.optFiniteDouble("percentUsed", "percent_used", "usagePercent", "usage_percent", "pct", "ratioPercent")
        ?: alertsObj.optFiniteDouble("ratio", "utilization")?.let { r -> if (r in 0.0..1.5) r * 100.0 else r }

    val softStopped = alertsObj.optBoolOrNull("softStopped", "soft_stopped", "softStop", "soft_stop", "stopped", "blocked") == true ||
        json.optBoolOrNull("softStopped", "soft_stopped") == true

    val rawLevel = alertsObj.optCleanStr("level", "state", "status", "severity", "activeLevel", "active_level")
    val levelFromWire = BotBudgetAlertLevel.fromWire(rawLevel)

    // Parse threshold markers (50 / 80 / 100)
    val triggeredMap = linkedMapOf<Int, Pair<Boolean, Long?>>(
        50 to (false to null),
        80 to (false to null),
        100 to (false to null),
    )

    val thresholdsArr = alertsObj.optJSONArray("thresholds") ?: alertsObj.optJSONArray("milestones")
    if (thresholdsArr != null) {
        for (i in 0 until thresholdsArr.length()) {
            when (val entry = thresholdsArr.opt(i)) {
                is Number -> {
                    val t = entry.toInt()
                    if (t in setOf(50, 80, 100)) triggeredMap[t] = true to null
                }
                is JSONObject -> {
                    val t = entry.optFiniteInt("percent", "threshold", "thresholdPct", "pct", "level") ?: continue
                    val trig = entry.optBoolOrNull("triggered", "sent", "reached", "fired", "active") ?: true
                    val at = entry.optFiniteLong("triggeredAt", "triggered_at", "sentAt", "at")
                    triggeredMap[t] = trig to at
                }
            }
        }
    }

    val thresholdsObj = alertsObj.optJSONObject("thresholds") ?: alertsObj.optJSONObject("triggered")
    if (thresholdsObj != null) {
        for (pctKey in listOf(50, 80, 100)) {
            val k1 = pctKey.toString()
            val k2 = "p$pctKey"
            val raw = when {
                thresholdsObj.has(k1) && !thresholdsObj.isNull(k1) -> thresholdsObj.opt(k1)
                thresholdsObj.has(k2) && !thresholdsObj.isNull(k2) -> thresholdsObj.opt(k2)
                else -> null
            } ?: continue
            when (raw) {
                is Boolean -> triggeredMap[pctKey] = raw to null
                is Number -> triggeredMap[pctKey] = (raw.toLong() > 0L) to (raw.toLong().takeIf { it > 1_000_000_000L })
                is JSONObject -> {
                    val trig = raw.optBoolOrNull("triggered", "sent", "reached", "active") ?: true
                    val at = raw.optFiniteLong("triggeredAt", "triggered_at", "at")
                    triggeredMap[pctKey] = trig to at
                }
            }
        }
    }

    // Parse individual alert items (from alertsObj.items or top-level alerts array)
    val itemsArr = alertsObj.optJSONArray("items")
        ?: alertsObj.optJSONArray("active")
        ?: alertsObj.optJSONArray("events")
        ?: json.optJSONArray("alerts")
        ?: json.optJSONArray("budgetAlerts")
    val items = buildList {
        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val o = itemsArr.optJSONObject(i) ?: continue
                val th = o.optFiniteInt("threshold", "thresholdPct", "threshold_pct", "percent", "pct")
                // Never infer a stop from the threshold: only an explicit server flag counts.
                val soft = o.optBoolOrNull("softStop", "soft_stop", "softStopped") == true
                val itemLevel = BotBudgetAlertLevel.fromWire(o.optCleanStr("level", "severity", "state"))
                    ?: BotBudgetAlertLevel.fromPercent(th?.toDouble(), soft)
                val msgAr = sanitizeBotCopy(o.optCleanStr("messageAr", "message_ar", "message", "text"))
                val msgEn = sanitizeBotCopy(o.optCleanStr("messageEn", "message_en"))
                if (th != null && th in triggeredMap) {
                    val at = o.optFiniteLong("triggeredAt", "triggered_at", "createdAt", "at")
                    triggeredMap[th] = true to (at ?: triggeredMap[th]?.second)
                }
                add(
                    BotUsageAlertItem(
                        id = o.optCleanStr("id", "alertId").ifBlank { "alert_${i}_${th ?: 0}" },
                        thresholdPct = th,
                        metric = o.optCleanStr("metric", "kind", "resource"),
                        level = itemLevel,
                        messageAr = msgAr,
                        messageEn = msgEn,
                        triggeredAt = o.optFiniteLong("triggeredAt", "triggered_at", "createdAt", "at") ?: 0L,
                        softStop = soft,
                    ),
                )
            }
        }
    }

    // Infer triggered thresholds from percentUsed if server only reported percentUsed.
    // softStopped comes ONLY from the explicit wire flag above — a 100% alert level
    // or a 100% item threshold is not a stop.
    val effectiveSoftStop = softStopped
    if (pct != null) {
        if (pct >= 50.0 && triggeredMap[50]?.first != true) triggeredMap[50] = true to null
        if (pct >= 80.0 && triggeredMap[80]?.first != true) triggeredMap[80] = true to null
        if (pct >= 100.0 && triggeredMap[100]?.first != true) triggeredMap[100] = true to null
    }
    if (effectiveSoftStop && triggeredMap[100]?.first != true) {
        triggeredMap[100] = true to null
    }

    val highestTriggered = triggeredMap.entries
        .filter { it.value.first }
        .maxOfOrNull { it.key }

    val resolvedLevel = when {
        effectiveSoftStop -> BotBudgetAlertLevel.LIMIT_100
        levelFromWire != null -> levelFromWire
        pct != null -> BotBudgetAlertLevel.fromPercent(pct, false)
        highestTriggered != null -> BotBudgetAlertLevel.fromPercent(highestTriggered.toDouble(), false)
        else -> BotBudgetAlertLevel.OK
    }

    val thresholds = triggeredMap.entries
        .sortedBy { it.key }
        .map { (k, pair) -> BotBudgetThresholdState(percent = k, triggered = pair.first, triggeredAt = pair.second) }

    val msgAr = sanitizeBotCopy(alertsObj.optCleanStr("messageAr", "message_ar", "summaryAr", "summary_ar", "message"))
    val msgEn = sanitizeBotCopy(alertsObj.optCleanStr("messageEn", "message_en", "summaryEn", "summary_en"))
    val upgAr = sanitizeBotCopy(alertsObj.optCleanStr("upgradeMessageAr", "upgrade_message_ar", "upgradeAr"))
    val upgEn = sanitizeBotCopy(alertsObj.optCleanStr("upgradeMessageEn", "upgrade_message_en", "upgradeEn"))
    // Explicit server signal only: never invent an upgrade prompt from the alert level.
    val upgradeRec = alertsObj.optBoolOrNull("upgradeRecommended", "upgrade_recommended", "suggestUpgrade")
        ?: false

    return BotUsageAlertState(
        percentUsed = pct,
        level = resolvedLevel,
        softStopped = effectiveSoftStop,
        upgradeRecommended = upgradeRec,
        thresholds = thresholds,
        messageAr = msgAr,
        messageEn = msgEn,
        upgradeMessageAr = upgAr,
        upgradeMessageEn = upgEn,
        items = items,
    )
}

fun parseBotUsageReport(
    json: JSONObject,
    fallbackRange: BotUsageRange = BotUsageRange.DAYS_7,
): BotUsageReport {
    val root = json.optJSONObject("usage") ?: json.optJSONObject("data") ?: json
    val rangeStr = root.optCleanStr("range", "window").ifBlank { json.optCleanStr("range", "window") }
    val range = if (rangeStr.isNotBlank()) BotUsageRange.fromWire(rangeStr) else fallbackRange

    val totalsObj = root.optJSONObject("totals") ?: root.optJSONObject("summary") ?: root
    val tiersObj = totalsObj.optJSONObject("computerByTier")
        ?: totalsObj.optJSONObject("byTier")
        ?: root.optJSONObject("computerByTier")
        ?: root.optJSONObject("byTier")

    val byDayArr = root.optJSONArray("byDay")
        ?: root.optJSONArray("days")
        ?: root.optJSONArray("daily")
        ?: json.optJSONArray("byDay")
        ?: json.optJSONArray("days")
    val byDay = buildList {
        if (byDayArr != null) {
            for (i in 0 until byDayArr.length()) {
                val o = byDayArr.optJSONObject(i) ?: continue
                val date = o.optCleanStr("date", "day", "label", "key")
                if (date.isBlank()) continue
                val bfMap = linkedMapOf<String, Double>()
                val bfObj = o.optJSONObject("byFeature") ?: o.optJSONObject("byKind") ?: o.optJSONObject("features")
                if (bfObj != null) {
                    val keys = bfObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = bfObj.optDouble(k, Double.NaN)
                        if (v.isFinite() && v > 0.0) bfMap[k] = v
                    }
                }
                add(
                    BotUsageDayRow(
                        date = date,
                        points = o.optFiniteDouble("points", "totalPoints", "costPoints") ?: 0.0,
                        computerMinutes = o.optFiniteDouble("computerMinutes", "computer_minutes", "minutes") ?: 0.0,
                        toolCalls = o.optFiniteInt("toolCalls", "tool_calls", "calls") ?: 0,
                        tokens = o.optFiniteLong("tokens", "totalTokens", "total_tokens") ?: 0L,
                        byFeature = bfMap,
                    ),
                )
            }
        }
    }.sortedByDescending { it.date }

    val byBotArr = root.optJSONArray("byBot")
        ?: root.optJSONArray("bots")
        ?: json.optJSONArray("byBot")
    val byBot = buildList {
        if (byBotArr != null) {
            for (i in 0 until byBotArr.length()) {
                val o = byBotArr.optJSONObject(i) ?: continue
                val id = o.optCleanStr("botId", "bot_id", "id").ifBlank { "bot_$i" }
                val name = sanitizeBotCopy(o.optCleanStr("botName", "bot_name", "name", "title"))
                    .ifBlank { if (id == "default" || id == "unassigned") "عام" else id }
                add(
                    BotUsageBotRow(
                        botId = id,
                        botName = name,
                        points = o.optFiniteDouble("points", "totalPoints") ?: 0.0,
                        computerMinutes = o.optFiniteDouble("computerMinutes", "computer_minutes", "minutes") ?: 0.0,
                        toolCalls = o.optFiniteInt("toolCalls", "tool_calls", "calls") ?: 0,
                        tokens = o.optFiniteLong("tokens", "totalTokens", "total_tokens") ?: 0L,
                        sharePct = o.optFiniteDouble("sharePct", "share_pct", "percent"),
                    ),
                )
            }
        }
    }.sortedByDescending { max(it.points, max(it.computerMinutes, it.toolCalls.toDouble())) }

    // Parse byFeature from array or map object (and fall back to folding byDay.byFeature)
    val byFeatureRaw = root.opt("byFeature")
        ?: root.opt("features")
        ?: root.opt("byKind")
        ?: json.opt("byFeature")
    val byFeature = buildList {
        when (byFeatureRaw) {
            is JSONArray -> {
                for (i in 0 until byFeatureRaw.length()) {
                    val o = byFeatureRaw.optJSONObject(i) ?: continue
                    val key = o.optCleanStr("feature", "key", "kind", "id", "name")
                    if (key.isBlank()) continue
                    add(
                        BotUsageFeatureRow(
                            key = key,
                            labelAr = o.optCleanStr("labelAr", "label_ar", "titleAr").ifBlank { null },
                            labelEn = o.optCleanStr("labelEn", "label_en", "titleEn").ifBlank { null },
                            points = o.optFiniteDouble("points", "totalPoints") ?: 0.0,
                            computerMinutes = o.optFiniteDouble("computerMinutes", "computer_minutes", "minutes") ?: 0.0,
                            toolCalls = o.optFiniteInt("toolCalls", "tool_calls", "calls", "count") ?: 0,
                            tokens = o.optFiniteLong("tokens", "totalTokens", "total_tokens") ?: 0L,
                        ),
                    )
                }
            }
            is JSONObject -> {
                val keys = byFeatureRaw.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = byFeatureRaw.opt(k)
                    when (v) {
                        is Number -> {
                            val pts = v.toDouble()
                            if (pts.isFinite() && pts > 0.0) {
                                add(BotUsageFeatureRow(key = k, points = pts))
                            }
                        }
                        is JSONObject -> {
                            add(
                                BotUsageFeatureRow(
                                    key = k,
                                    labelAr = v.optCleanStr("labelAr", "label_ar").ifBlank { null },
                                    labelEn = v.optCleanStr("labelEn", "label_en").ifBlank { null },
                                    points = v.optFiniteDouble("points", "totalPoints") ?: 0.0,
                                    computerMinutes = v.optFiniteDouble("computerMinutes", "computer_minutes", "minutes") ?: 0.0,
                                    toolCalls = v.optFiniteInt("toolCalls", "tool_calls", "calls", "count") ?: 0,
                                    tokens = v.optFiniteLong("tokens", "totalTokens", "total_tokens") ?: 0L,
                                ),
                            )
                        }
                    }
                }
            }
        }
        if (isEmpty() && byDay.any { it.byFeature.isNotEmpty() }) {
            val folded = linkedMapOf<String, Double>()
            byDay.forEach { d ->
                d.byFeature.forEach { (k, v) -> folded[k] = (folded[k] ?: 0.0) + v }
            }
            folded.entries.forEach { (k, v) ->
                if (v > 0.0) add(BotUsageFeatureRow(key = k, points = v))
            }
        }
    }.sortedByDescending { max(it.points, max(it.computerMinutes, it.toolCalls.toDouble())) }

    val totalPts = totalsObj.optFiniteDouble("points", "totalPoints", "total_points")
        ?: byDay.sumOf { it.points }
    val totalMin = totalsObj.optFiniteDouble("computerMinutes", "computer_minutes", "totalComputerMinutes", "minutes")
        ?: byDay.sumOf { it.computerMinutes }
    val totalCalls = totalsObj.optFiniteInt("toolCalls", "tool_calls", "totalToolCalls", "calls")
        ?: byDay.sumOf { it.toolCalls }
    val totalTokens = totalsObj.optFiniteLong("tokens", "totalTokens", "total_tokens")
        ?: byDay.sumOf { it.tokens }

    val totals = BotUsageTotals(
        points = totalPts,
        computerMinutes = totalMin,
        heavyMinutes = tiersObj?.optFiniteDouble("heavy") ?: totalsObj.optFiniteDouble("heavyMinutes", "heavy_minutes"),
        burstMinutes = tiersObj?.optFiniteDouble("burst") ?: totalsObj.optFiniteDouble("burstMinutes", "burst_minutes"),
        chatMinutes = tiersObj?.optFiniteDouble("chat") ?: totalsObj.optFiniteDouble("chatMinutes", "chat_minutes"),
        standardMinutes = tiersObj?.optFiniteDouble("standard") ?: totalsObj.optFiniteDouble("standardMinutes", "standard_minutes"),
        toolCalls = totalCalls,
        tokens = totalTokens,
        storageGb = totalsObj.optFiniteDouble("storageGb", "storage_gb"),
        storageMb = totalsObj.optFiniteDouble("storageMb", "storage_mb"),
    )

    val ledgerObj = root.optJSONObject("reconciliation") ?: root.optJSONObject("ledger") ?: json.optJSONObject("reconciliation")
    val reconciled = ledgerObj?.optBoolOrNull("ok", "reconciled", "matched")
        ?: root.optBoolOrNull("reconciled", "reconciledWithLedger", "reconciled_with_ledger")
    val ledgerPts = ledgerObj?.optFiniteDouble("ledgerPoints", "ledger_points", "points")
        ?: root.optFiniteDouble("ledgerPoints", "ledger_points")
    val deltaPct = ledgerObj?.optFiniteDouble("deltaPct", "delta_pct", "diffPct")
        ?: root.optFiniteDouble("ledgerDeltaPct", "ledger_delta_pct")

    val alerts = parseBotUsageAlertState(root)
    val planObj = root.optJSONObject("plan") ?: json.optJSONObject("plan")

    return BotUsageReport(
        range = range,
        totals = totals,
        byDay = byDay,
        byBot = byBot,
        byFeature = byFeature,
        alerts = alerts,
        reconciledWithLedger = reconciled,
        ledgerPoints = ledgerPts,
        ledgerDeltaPct = deltaPct,
        planId = planObj?.optCleanStr("id", "tier")?.ifBlank { null }
            ?: root.optCleanStr("planId", "plan_id", "plan").ifBlank { null },
        planNameAr = planObj?.optCleanStr("nameAr", "name_ar", "name")?.ifBlank { null },
        planNameEn = planObj?.optCleanStr("nameEn", "name_en", "name")?.ifBlank { null },
        updatedAt = root.optFiniteLong("updatedAt", "updated_at", "generatedAt") ?: System.currentTimeMillis(),
    )
}

/**
 * Parses server-driven bot plan limits (`GET /api/bot/plans` or `GET /api/bot/plan`).
 * Never invents numbers or prices: any unset / placeholder value remains `null`.
 */
fun parseBotPlansSnapshot(json: JSONObject): BotPlansSnapshot {
    val root = json.optJSONObject("data") ?: json
    val currentPlanObj = root.optJSONObject("currentPlan") ?: root.optJSONObject("current_plan") ?: root.optJSONObject("plan")
    val currentPlanId = currentPlanObj?.optCleanStr("id", "planId", "tier", "key")?.ifBlank { null }
        ?: root.optCleanStr("currentPlanId", "current_plan_id", "currentPlan", "planId", "tier").ifBlank { null }

    val configured = root.optBoolOrNull("configured", "ownerConfigured", "ready")
        ?: !(root.optBoolOrNull("pendingOwnerConfig", "pending_owner_config", "placeholder") ?: false)

    fun parseLimits(obj: JSONObject?): BotPlanLimits {
        if (obj == null) return BotPlanLimits()
        val src = obj.optJSONObject("limits") ?: obj.optJSONObject("botLimits") ?: obj.optJSONObject("bot_limits") ?: obj
        val unlimited = linkedSetOf<String>()

        fun checkUnlimited(canonicalKey: String, vararg keys: String) {
            for (k in keys) {
                if (src.has(k) && !src.isNull(k) && isUnlimitedValue(src.opt(k))) {
                    unlimited.add(canonicalKey)
                }
            }
        }

        checkUnlimited("computerMinutes", "computerMinutes", "computer_minutes", "computerMinutesPerMonth", "computerHours", "computer_hours")
        checkUnlimited("maxBots", "bots", "maxBots", "max_bots")
        checkUnlimited("maxRoutines", "routines", "maxRoutines", "max_routines")
        checkUnlimited("maxConnectors", "connectors", "maxConnectors", "max_connectors")
        checkUnlimited("storage", "storageGb", "storage_gb", "storageMb", "storage_mb", "storage")

        val compMin = if ("computerMinutes" in unlimited) null else {
            src.optFiniteDouble("computerMinutes", "computer_minutes", "computerMinutesPerMonth", "computer_minutes_per_month")
                ?.takeIf { it >= 0.0 }
                ?: src.optFiniteDouble("computerHours", "computer_hours", "computerHoursPerMonth")
                    ?.takeIf { it >= 0.0 }?.times(60.0)
        }
        val maxBots = if ("maxBots" in unlimited) null else src.optFiniteInt("maxBots", "max_bots", "bots")?.takeIf { it >= 0 }
        val maxRoutines = if ("maxRoutines" in unlimited) null else src.optFiniteInt("maxRoutines", "max_routines", "routines")?.takeIf { it >= 0 }
        val maxConnectors = if ("maxConnectors" in unlimited) null else src.optFiniteInt("maxConnectors", "max_connectors", "connectors")?.takeIf { it >= 0 }
        val storageGb = if ("storage" in unlimited) null else src.optFiniteDouble("storageGb", "storage_gb", "storage")?.takeIf { it >= 0.0 }
        val storageMb = if ("storage" in unlimited) null else src.optFiniteDouble("storageMb", "storage_mb")?.takeIf { it >= 0.0 }

        val extrasArr = src.optJSONArray("extra") ?: src.optJSONArray("extraLimits")
        val extras = buildList {
            if (extrasArr != null) {
                for (i in 0 until extrasArr.length()) {
                    val eo = extrasArr.optJSONObject(i) ?: continue
                    val k = eo.optCleanStr("key", "id").ifBlank { "extra_$i" }
                    val lAr = sanitizeBotCopy(eo.optCleanStr("labelAr", "label_ar", "label"))
                    val lEn = sanitizeBotCopy(eo.optCleanStr("labelEn", "label_en", "label"))
                    val vAr = sanitizeBotCopy(eo.optCleanStr("valueAr", "value_ar", "value"))
                    val vEn = sanitizeBotCopy(eo.optCleanStr("valueEn", "value_en", "value"))
                    if (lAr.isNotBlank() || lEn.isNotBlank()) {
                        add(BotPlanExtraLimit(k, lAr, lEn, vAr, vEn))
                    }
                }
            }
        }

        return BotPlanLimits(
            computerMinutes = compMin,
            maxBots = maxBots,
            maxRoutines = maxRoutines,
            maxConnectors = maxConnectors,
            storageGb = storageGb,
            storageMb = storageMb,
            unlimitedKeys = unlimited,
            extraLimits = extras,
        )
    }

    fun parseTier(o: JSONObject, fallbackId: String? = null): BotPlanTierSpec? {
        val id = o.optCleanStr("id", "planId", "tier", "key", "slug").ifBlank { fallbackId.orEmpty() }
        if (id.isBlank()) return null
        val isCurr = o.optBoolOrNull("isCurrent", "is_current", "current", "active")
            ?: (currentPlanId != null && id.equals(currentPlanId, ignoreCase = true))
        val pending = o.optBoolOrNull("pendingOwnerConfig", "pending_owner_config", "placeholder")
            ?: (o.optBoolOrNull("configured") == false)
        val priceLbl = o.optCleanStr("priceLabel", "price_label", "displayPrice", "display_price")
            .takeIf { it.isNotBlank() }
            ?.let { sanitizeBotCopy(it) }
        return BotPlanTierSpec(
            id = id,
            nameAr = o.optCleanStr("nameAr", "name_ar", "titleAr", "labelAr").ifBlank { null },
            nameEn = o.optCleanStr("nameEn", "name_en", "titleEn", "labelEn", "name").ifBlank { null },
            isCurrent = isCurr,
            priceLabel = priceLbl,
            pendingOwnerConfig = pending,
            limits = parseLimits(o),
            upgradeMessageAr = o.optCleanStr("upgradeMessageAr", "upgrade_message_ar").ifBlank { null },
            upgradeMessageEn = o.optCleanStr("upgradeMessageEn", "upgrade_message_en").ifBlank { null },
        )
    }

    val tiers = buildList {
        val plansRaw = root.opt("plans") ?: root.opt("tiers") ?: root.opt("botPlans") ?: root.opt("bot_plans")
        when (plansRaw) {
            is JSONArray -> {
                for (i in 0 until plansRaw.length()) {
                    val o = plansRaw.optJSONObject(i) ?: continue
                    parseTier(o)?.let { add(it) }
                }
            }
            is JSONObject -> {
                val keys = plansRaw.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val o = plansRaw.optJSONObject(k) ?: continue
                    parseTier(o, fallbackId = k)?.let { add(it) }
                }
            }
        }
        if (isEmpty() && currentPlanObj != null) {
            parseTier(currentPlanObj, fallbackId = currentPlanId ?: "current")?.let { add(it.copy(isCurrent = true)) }
        }
        if (isEmpty()) {
            val directLimits = parseLimits(root)
            if (directLimits.hasAnyValue || currentPlanId != null) {
                add(
                    BotPlanTierSpec(
                        id = currentPlanId ?: "current",
                        nameAr = root.optCleanStr("planNameAr", "plan_name_ar").ifBlank { null },
                        nameEn = root.optCleanStr("planNameEn", "plan_name_en").ifBlank { null },
                        isCurrent = true,
                        pendingOwnerConfig = !configured,
                        limits = directLimits,
                    ),
                )
            }
        }
    }

    val usageObj = root.optJSONObject("currentUsage")
        ?: root.optJSONObject("current_usage")
        ?: root.optJSONObject("usage")
    val currentUsage = usageObj?.let { u ->
        val compUsed = u.optFiniteDouble("computerMinutes", "computer_minutes", "computerMinutesUsed", "computer_minutes_used")
        val botsUsed = u.optFiniteInt("bots", "botsUsed", "bots_used", "activeBots")
        val routinesUsed = u.optFiniteInt("routines", "routinesUsed", "routines_used", "activeRoutines")
        val connectorsUsed = u.optFiniteInt("connectors", "connectorsUsed", "connectors_used", "connectedConnectors")
        val stGb = u.optFiniteDouble("storageGb", "storage_gb", "storageGbUsed", "storage_gb_used")
        val stMb = u.optFiniteDouble("storageMb", "storage_mb", "storageMbUsed", "storage_mb_used")
        if (compUsed != null || botsUsed != null || routinesUsed != null || connectorsUsed != null || stGb != null || stMb != null) {
            BotPlanCurrentUsage(
                computerMinutesUsed = compUsed,
                botsUsed = botsUsed,
                routinesUsed = routinesUsed,
                connectorsUsed = connectorsUsed,
                storageGbUsed = stGb,
                storageMbUsed = stMb,
            )
        } else null
    }

    val hasAlerts = root.has("alerts") || root.has("budgetAlerts") || root.has("budget")
    val alerts = if (hasAlerts) parseBotUsageAlertState(root) else null

    return BotPlansSnapshot(
        currentPlanId = currentPlanId ?: tiers.firstOrNull { it.isCurrent }?.id,
        currentPlanNameAr = currentPlanObj?.optCleanStr("nameAr", "name_ar")?.ifBlank { null }
            ?: root.optCleanStr("currentPlanNameAr", "planNameAr").ifBlank { null },
        currentPlanNameEn = currentPlanObj?.optCleanStr("nameEn", "name_en")?.ifBlank { null }
            ?: root.optCleanStr("currentPlanNameEn", "planNameEn").ifBlank { null },
        tiers = tiers,
        currentUsage = currentUsage,
        alerts = alerts,
        configured = configured,
        noteAr = root.optCleanStr("noteAr", "note_ar", "messageAr", "message_ar").ifBlank { null }?.let { sanitizeBotCopy(it) },
        noteEn = root.optCleanStr("noteEn", "note_en", "messageEn", "message_en").ifBlank { null }?.let { sanitizeBotCopy(it) },
    )
}

private val QUEUE_WIRE_STATES = setOf(
    "queued", "in_queue", "waiting_queue", "waiting_quota", "quota_queued", "quota_wait", "pending_quota",
)

/**
 * Parses a heavy computer waiting-queue response (`P11-07` «بالدور») from any session,
 * status, start, or queue API JSON payload. Returns null if the payload does not indicate queueing.
 */
fun parseBotComputerQueueState(json: JSONObject?): BotComputerQueueState? {
    if (json == null) return null
    val sessionObj = json.optJSONObject("session")
    val queueObj = json.optJSONObject("queue")
        ?: json.optJSONObject("quotaQueue")
        ?: json.optJSONObject("quota_queue")
        ?: json.optJSONObject("waitingQueue")
        ?: sessionObj?.optJSONObject("queue")
        ?: sessionObj?.optJSONObject("quotaQueue")

    val rawState = listOfNotNull(
        queueObj?.optCleanStr("status", "state"),
        sessionObj?.optCleanStr("state", "status", "bootPhase", "boot_phase"),
        json.optCleanStr("state", "status", "bootPhase", "boot_phase", "error", "code"),
    ).firstOrNull { it.lowercase(Locale.US) in QUEUE_WIRE_STATES }

    val explicitQueued = queueObj?.optBoolOrNull("queued", "inQueue", "in_queue", "waiting")
        ?: sessionObj?.optBoolOrNull("queued", "inQueue", "in_queue")
        ?: json.optBoolOrNull("queued", "inQueue", "in_queue")

    val pos = queueObj?.optFiniteInt("position", "queuePosition", "queue_position", "rank")
        ?: sessionObj?.optFiniteInt("queuePosition", "queue_position", "position")
        ?: json.optFiniteInt("queuePosition", "queue_position", "position")
        ?: queueObj?.optFiniteInt("ahead", "usersAhead")?.let { if (it >= 0) it + 1 else null }
        ?: json.optFiniteInt("ahead", "usersAhead")?.let { if (it >= 0) it + 1 else null }

    val isQueued = when {
        explicitQueued == false -> false
        explicitQueued == true -> true
        rawState != null -> true
        queueObj != null && (pos != null && pos > 0) -> true
        else -> false
    }
    if (!isQueued) return null

    val length = queueObj?.optFiniteInt("queueLength", "queue_length", "total", "size", "length")
        ?: sessionObj?.optFiniteInt("queueLength", "queue_length", "queueSize")
        ?: json.optFiniteInt("queueLength", "queue_length", "queueSize", "totalQueued")

    val eta = queueObj?.optFiniteInt("estimatedWaitSec", "estimated_wait_sec", "etaSec", "eta_sec", "waitSeconds")
        ?: sessionObj?.optFiniteInt("estimatedWaitSec", "estimated_wait_sec", "etaSec")
        ?: json.optFiniteInt("estimatedWaitSec", "estimated_wait_sec", "etaSec")
        ?: queueObj?.optFiniteInt("estimatedWaitMin", "etaMin")?.let { if (it > 0) it * 60 else null }

    val tier = queueObj?.optCleanStr("tier")?.ifBlank { null }
        ?: sessionObj?.optCleanStr("tier")?.ifBlank { null }
        ?: json.optCleanStr("tier")?.ifBlank { null }

    val region = queueObj?.optCleanStr("region", "zone")?.ifBlank { null }
        ?: json.optCleanStr("region", "zone")?.ifBlank { null }

    val ticketId = queueObj?.optCleanStr("ticketId", "ticket_id", "queueId", "queue_id", "id")?.ifBlank { null }
        ?: json.optCleanStr("ticketId", "ticket_id", "queueId", "queue_id")?.ifBlank { null }

    val reasonAr = (queueObj?.optCleanStr("messageAr", "message_ar", "reasonAr", "reason_ar")
        ?: json.optCleanStr("messageAr", "message_ar", "reasonAr", "reason_ar"))
        .ifBlank { null }
        ?.let { sanitizeBotCopy(it) }
    val reasonEn = (queueObj?.optCleanStr("messageEn", "message_en", "reasonEn", "reason_en")
        ?: json.optCleanStr("messageEn", "message_en", "reasonEn", "reason_en"))
        .ifBlank { null }
        ?.let { sanitizeBotCopy(it) }

    return BotComputerQueueState(
        queued = true,
        position = pos?.takeIf { it > 0 },
        queueLength = length?.takeIf { it > 0 },
        estimatedWaitSec = eta?.takeIf { it > 0 },
        tier = tier,
        region = region,
        ticketId = ticketId,
        reasonAr = reasonAr,
        reasonEn = reasonEn,
        updatedAt = System.currentTimeMillis(),
    )
}

/**
 * Extracts a [BotComputerQueueState] if an API error message carries a queued JSON payload
 * (e.g. HTTP 202/429/503 with `{"error":"quota_queued","position":3}`) or explicit Arabic «بالدور» wording.
 */
fun parseBotComputerQueueFromError(rawMessage: String?): BotComputerQueueState? {
    val raw = rawMessage?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val braceStart = raw.indexOf('{')
    val braceEnd = raw.lastIndexOf('}')
    if (braceStart >= 0 && braceEnd > braceStart) {
        val parsed = runCatching { JSONObject(raw.substring(braceStart, braceEnd + 1)) }.getOrNull()
        val fromJson = parseBotComputerQueueState(parsed)
        if (fromJson != null) return fromJson
    }
    val lower = raw.lowercase(Locale.US)
    val matchesQueueCode = lower == "queued" ||
        QUEUE_WIRE_STATES.any { it != "queued" && lower.contains(it) } ||
        raw.contains("بالدور")
    if (matchesQueueCode) {
        val posMatch = Regex("""(?:position|rank|رقم|#)\s*[:=]?\s*(\d+)""", RegexOption.IGNORE_CASE).find(raw)
        val pos = posMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
        return BotComputerQueueState(
            queued = true,
            position = pos,
            reasonAr = if (raw.any { it in '\u0600'..'\u06FF' }) sanitizeBotCopy(raw) else null,
        )
    }
    return null
}

// ── Formatting Helpers ───────────────────────────────────────────────────────

internal fun formatCompactTokens(tokens: Long): String = when {
    tokens >= 1_000_000L -> String.format(Locale.US, "%.1fM", tokens / 1_000_000.0)
    tokens >= 1_000L -> String.format(Locale.US, "%.1fK", tokens / 1_000.0)
    else -> tokens.toString()
}

internal fun formatMinutesValue(minutes: Double, en: Boolean = !Lang.rtl): String {
    val rounded = if (abs(minutes - minutes.roundToInt()) < 0.05) {
        minutes.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", minutes)
    }
    return Loc.pick("$rounded د", "$rounded min", en)
}

internal fun formatStorageValue(gb: Double?, mb: Double?, en: Boolean = !Lang.rtl): String? = when {
    gb != null -> {
        val s = if (abs(gb - gb.roundToInt()) < 0.05) gb.roundToInt().toString() else String.format(Locale.US, "%.1f", gb)
        Loc.pick("$s غيغابايت", "$s GB", en)
    }
    mb != null -> {
        val s = if (abs(mb - mb.roundToInt()) < 0.05) mb.roundToInt().toString() else String.format(Locale.US, "%.0f", mb)
        Loc.pick("$s ميغابايت", "$s MB", en)
    }
    else -> null
}

// ── Reusable Queue Card («بالدور» with Position — P11-07) ────────────────────

@Composable
fun BotComputerQueueCard(
    queue: BotComputerQueueState,
    modifier: Modifier = Modifier,
    darkOverlay: Boolean = false,
    busy: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onLeaveQueue: (() -> Unit)? = null,
) {
    val en = !Lang.rtl
    val accent = NajeAccent.color
    val inf = rememberInfiniteTransition(label = "botQueuePulse")
    val pulseAlpha by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "queueDotAlpha",
    )

    val cardModifier = if (darkOverlay) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1A1B24))
            .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(20.dp))
            .padding(18.dp)
    } else {
        modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 6.dp)
            .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    }
    val titleColor = if (darkOverlay) Color.White else Ink
    val subColor = if (darkOverlay) Color.White.copy(alpha = 0.78f) else W.muted

    Column(
        modifier = cardModifier.testTag("bot_computer_queue_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = if (darkOverlay || IsDark) 0.22f else 0.12f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (darkOverlay || IsDark) 0.26f else 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.42f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Text(
                            text = bu("بالدور", "In queue"),
                            color = if (darkOverlay) Color.White else accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    queue.tier?.let { tier ->
                        Text(
                            text = when (tier.lowercase(Locale.US)) {
                                "heavy" -> bu("الكمبيوتر القوي", "Heavy")
                                "burst" -> "Burst"
                                else -> sanitizeBotCopy(tier)
                            },
                            color = subColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = queue.positionHeadline(en),
                    color = titleColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("bot_computer_queue_position"),
                )
            }
            queue.position?.takeIf { it > 0 }?.let { pos ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (darkOverlay || IsDark) 0.25f else 0.12f))
                        .border(1.5.dp, accent.copy(alpha = 0.50f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "#$pos",
                        color = if (darkOverlay) Color.White else accent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = Cairo,
                    )
                }
            }
        }

        Text(
            text = queue.description(en),
            color = subColor,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
        )

        queue.etaLabel(en)?.let { eta ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Text(eta, color = titleColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (onRefresh != null || onLeaveQueue != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onRefresh != null) {
                    Button(
                        onClick = onRefresh,
                        enabled = !busy,
                        shape = CircleShape,
                        colors = if (darkOverlay) {
                            ButtonDefaults.buttonColors(Color.White, Color(0xFF121212))
                        } else {
                            ButtonDefaults.buttonColors(W.ink, W.inverse)
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                color = if (darkOverlay) Color(0xFF121212) else W.inverse,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp),
                            )
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(bu("تحديث الدور", "Refresh position"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (onLeaveQueue != null) {
                    OutlinedButton(
                        onClick = onLeaveQueue,
                        enabled = !busy,
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = titleColor),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Text(bu("خروج من الدور", "Leave queue"), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ── Server-Driven Bot Plan Limits Card (P11-01 — Zero Hardcoding) ────────────

@Composable
fun BotPlanLimitsCard(
    modifier: Modifier = Modifier,
    preview: Boolean = false,
    snapshotOverride: BotPlansSnapshot? = null,
    onOpenUsage: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val en = !Lang.rtl

    var snapshot by remember(snapshotOverride) { mutableStateOf(snapshotOverride) }
    var loading by remember(snapshotOverride) { mutableStateOf(snapshotOverride == null && !preview) }
    var comingSoon by remember { mutableStateOf<Pair<String, String>?>(null) }
    var error by remember { mutableStateOf<BotArabicError?>(null) }
    var selectedTierId by remember { mutableStateOf<String?>(snapshotOverride?.currentTier()?.id) }

    fun loadPlans() {
        if (snapshotOverride != null || preview) return
        scope.launch {
            loading = true
            comingSoon = null
            error = null
            when (val res = BotApi.getBotPlans()) {
                is BotApiResult.Success -> {
                    snapshot = res.data
                    selectedTierId = res.data.currentTier()?.id
                    BotUsageAlertBadge.update(res.data.alerts)
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    error = res.error
                }
            }
            loading = false
        }
    }

    LaunchedEffect(snapshotOverride, preview) {
        if (snapshotOverride != null) {
            snapshot = snapshotOverride
            selectedTierId = snapshotOverride.currentTier()?.id
            loading = false
        } else if (preview) {
            // Preview displays server-pending placeholder without inventing limits or prices.
            snapshot = BotPlansSnapshot(
                currentPlanId = null,
                tiers = emptyList(),
                configured = false,
                noteAr = "تُحمَّل حدود المساعد مباشرة من الخادم حسب باقتك.",
                noteEn = "Assistant plan limits are loaded directly from the server for your account.",
            )
            loading = false
        } else {
            loadPlans()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
            .najeGlass(radius = 20.dp, lift = 6.dp)
            .padding(16.dp)
            .animateContentSize()
            .testTag("bot_plan_limits_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .najeGlass(radius = 10.dp, lift = 0.dp, variant = NajeGlassVariant.WELL),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bu("حدود مساعدك في الباقات", "Assistant Plan Limits"),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                val currName = snapshot?.currentTier()?.displayName(en)
                    ?: (if (en) snapshot?.currentPlanNameEn else snapshot?.currentPlanNameAr)
                Text(
                    text = if (!currName.isNullOrBlank()) {
                        bu("باقتك الحالية: $currName", "Current plan: $currName")
                    } else {
                        bu("القيم مباشرة من الخادم بدون ثوابت مخمّنة", "Live server limits for your account")
                    },
                    color = W.muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onOpenUsage != null) {
                TextButton(
                    onClick = onOpenUsage,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(bu("الاستخدام", "Usage"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        when {
            loading -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
            }
            comingSoon != null -> {
                BotComingSoonCard(
                    messageAr = comingSoon!!.first,
                    messageEn = comingSoon!!.second,
                )
            }
            error != null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(W.rose.copy(alpha = if (IsDark) 0.14f else 0.08f))
                        .border(1.dp, W.rose.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(error!!.message(en), color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(error!!.nextStep(en), color = W.muted, fontSize = 11.5.sp)
                    }
                    TextButton(onClick = { loadPlans() }) {
                        Text(bu("إعادة", "Retry"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            snapshot != null -> {
                val snap = snapshot!!
                val tiers = snap.tiers
                val selectedTier = tiers.firstOrNull { it.id == selectedTierId } ?: snap.currentTier()

                // Alert strip if server reported a budget alert on plans payload
                snap.alerts?.takeIf { it.hasActiveAlert }?.let { al ->
                    BotBudgetAlertMiniStrip(alert = al)
                }

                // Dynamic tier pills (populated strictly from server tiers list)
                if (tiers.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        tiers.forEach { tier ->
                            val isSel = tier.id == selectedTier?.id
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSel) NajeAccent.color else W.zinc100)
                                    .clickable { selectedTierId = tier.id }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = tier.displayName(en),
                                    color = if (isSel) NajeAccent.onColor else Ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                                if (tier.isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(W.emerald),
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedTier == null) {
                    val note = (Loc.pickOrNull(snap.noteAr, snap.noteEn))?.takeIf { it.isNotBlank() }
                        ?: bu("لا توجد حدود مهيّأة على الخادم حالياً.", "No assistant plan limits configured on the server yet.")
                    Text(note, color = W.muted, fontSize = 12.5.sp, lineHeight = 18.sp)
                } else {
                    // Tier header row (only show priceLabel if server explicitly sent it — never invent prices)
                    if (selectedTier.priceLabel != null || selectedTier.isCurrent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = selectedTier.displayName(en),
                                color = Ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                selectedTier.priceLabel?.let { p ->
                                    Text(p, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (selectedTier.isCurrent) {
                                    Text(
                                        text = bu("باقتك", "Current"),
                                        color = W.emerald,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.11f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }

                    val lim = selectedTier.limits
                    val currUsage = if (selectedTier.isCurrent) snap.currentUsage else null
                    val tbd = bu("يُحدَّد لاحقاً", "TBD")
                    val unlimited = bu("غير محدود", "Unlimited")

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BotPlanLimitMetricRow(
                            icon = LuMonitor,
                            label = bu("دقائق الكمبيوتر", "Computer minutes"),
                            valueText = when {
                                "computerMinutes" in lim.unlimitedKeys -> unlimited
                                lim.computerMinutes != null -> formatMinutesValue(lim.computerMinutes, en)
                                else -> tbd
                            },
                            used = currUsage?.computerMinutesUsed,
                            limit = lim.computerMinutes,
                            usedText = currUsage?.computerMinutesUsed?.let { formatMinutesValue(it, en) },
                        )
                        BotPlanLimitMetricRow(
                            icon = Icons.Outlined.AutoAwesome,
                            label = bu("عدد المساعدين", "Bots"),
                            valueText = when {
                                "maxBots" in lim.unlimitedKeys -> unlimited
                                lim.maxBots != null -> lim.maxBots.toString()
                                else -> tbd
                            },
                            used = currUsage?.botsUsed?.toDouble(),
                            limit = lim.maxBots?.toDouble(),
                            usedText = currUsage?.botsUsed?.toString(),
                        )
                        BotPlanLimitMetricRow(
                            icon = Icons.Outlined.Schedule,
                            label = bu("الروتينات", "Routines"),
                            valueText = when {
                                "maxRoutines" in lim.unlimitedKeys -> unlimited
                                lim.maxRoutines != null -> lim.maxRoutines.toString()
                                else -> tbd
                            },
                            used = currUsage?.routinesUsed?.toDouble(),
                            limit = lim.maxRoutines?.toDouble(),
                            usedText = currUsage?.routinesUsed?.toString(),
                        )
                        BotPlanLimitMetricRow(
                            icon = Icons.Outlined.Hub,
                            label = bu("الموصّلات", "Connectors"),
                            valueText = when {
                                "maxConnectors" in lim.unlimitedKeys -> unlimited
                                lim.maxConnectors != null -> lim.maxConnectors.toString()
                                else -> tbd
                            },
                            used = currUsage?.connectorsUsed?.toDouble(),
                            limit = lim.maxConnectors?.toDouble(),
                            usedText = currUsage?.connectorsUsed?.toString(),
                        )
                        BotPlanLimitMetricRow(
                            icon = Icons.Outlined.Storage,
                            label = bu("مساحة التخزين", "Storage"),
                            valueText = when {
                                "storage" in lim.unlimitedKeys -> unlimited
                                else -> formatStorageValue(lim.storageGb, lim.storageMb, en) ?: tbd
                            },
                            used = currUsage?.storageGbUsed ?: currUsage?.storageMbUsed,
                            limit = if (currUsage?.storageGbUsed != null) lim.storageGb else lim.storageMb,
                            usedText = formatStorageValue(currUsage?.storageGbUsed, currUsage?.storageMbUsed, en),
                        )
                        lim.extraLimits.forEach { ex ->
                            BotPlanLimitMetricRow(
                                icon = Icons.Outlined.Analytics,
                                label = ex.label(en),
                                valueText = ex.valueText(en).ifBlank { tbd },
                            )
                        }
                    }

                    if (selectedTier.pendingOwnerConfig || !snap.configured) {
                        val note = (Loc.pickOrNull(snap.noteAr, snap.noteEn))?.takeIf { it.isNotBlank() }
                            ?: bu("بعض الحدود قيد الضبط من الإدارة على الخادم.", "Some limits are pending final server configuration.")
                        Text(note, color = W.muted, fontSize = 11.5.sp, lineHeight = 16.sp)
                    }

                    if (!selectedTier.isCurrent) {
                        Button(
                            onClick = { PayGate.show = true },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                            modifier = Modifier.height(40.dp).testTag("bot_plan_upgrade_btn"),
                        ) {
                            Text(bu("الترقية لهذه الباقة", "Upgrade to this plan"), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    val upgMsg = Loc.pickOrNull(selectedTier.upgradeMessageAr, selectedTier.upgradeMessageEn)
                    if (!upgMsg.isNullOrBlank()) {
                        Text(sanitizeBotCopy(upgMsg), color = W.row, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BotPlanLimitMetricRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    used: Double? = null,
    limit: Double? = null,
    usedText: String? = null,
) {
    val ratio = if (used != null && limit != null && limit > 0.0) (used / limit).toFloat().coerceIn(0f, 1f) else null
    val barColor = when {
        ratio == null -> W.ink
        ratio >= 1f -> W.rose
        ratio >= 0.8f -> W.amber
        else -> W.emerald
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background((if (IsDark) Color.White else Color.Black).copy(alpha = 0.04f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = W.muted, modifier = Modifier.size(16.dp))
            Text(label, color = Ink, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (usedText != null && ratio != null) "$usedText / $valueText" else valueText,
                color = Ink,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        if (ratio != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(W.line),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(barColor),
                )
            }
        }
    }
}

// ── Budget Alerts State Card (P11-03) ────────────────────────────────────────

@Composable
fun BotBudgetAlertsCard(
    alert: BotUsageAlertState,
    onUpgrade: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val en = !Lang.rtl
    val accent = when (alert.level) {
        BotBudgetAlertLevel.OK -> W.emerald
        BotBudgetAlertLevel.WARN_50 -> W.amber
        BotBudgetAlertLevel.WARN_80 -> Color(0xFFF97316)
        BotBudgetAlertLevel.LIMIT_100 -> W.rose
    }
    val icon = when (alert.level) {
        BotBudgetAlertLevel.OK -> Icons.Outlined.CheckCircle
        BotBudgetAlertLevel.WARN_50, BotBudgetAlertLevel.WARN_80 -> Icons.Outlined.WarningAmber
        BotBudgetAlertLevel.LIMIT_100 -> Icons.Outlined.ErrorOutline
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = if (IsDark) 0.16f else 0.09f))
            .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("bot_usage_alerts_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bu("حالة التنبيهات والميزانية", "Budget & Alerts"),
                    color = Ink,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = alert.level.label(en),
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            alert.percentUsed?.let { pct ->
                Text(
                    text = "${pct.roundToInt().coerceAtLeast(0)}%",
                    color = accent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = Cairo,
                )
            }
        }

        // Progress bar when server provides percentUsed
        alert.percentUsed?.let { pct ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(W.line),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((pct / 100.0).toFloat().coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accent),
                )
            }
        }

        // 50% / 80% / 100% milestone chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            alert.thresholds.forEach { th ->
                val chipAccent = when {
                    !th.triggered -> W.muted
                    th.percent >= 100 -> W.rose
                    th.percent >= 80 -> Color(0xFFF97316)
                    else -> W.amber
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (th.triggered) chipAccent.copy(alpha = if (IsDark) 0.22f else 0.14f)
                            else (if (IsDark) Color.White else Color.Black).copy(alpha = 0.04f),
                        )
                        .border(
                            1.dp,
                            if (th.triggered) chipAccent.copy(alpha = 0.42f) else W.line,
                            RoundedCornerShape(10.dp),
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (th.triggered) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(chipAccent),
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = "${th.percent}%",
                        color = if (th.triggered) chipAccent else W.muted,
                        fontSize = 12.sp,
                        fontWeight = if (th.triggered) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }

        Text(
            text = alert.summaryMessage(en),
            color = Ink,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
        )

        if (alert.items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                alert.items.take(3).forEach { item ->
                    val txt = item.message(en)
                    if (txt.isNotBlank()) {
                        Text("• $txt", color = W.row, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }

        if ((alert.softStopped || alert.upgradeRecommended) && onUpgrade != null) {
            Button(
                onClick = onUpgrade,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(W.ink, W.inverse),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp),
            ) {
                Text(bu("عرض الباقات والترقية", "View plans & upgrade"), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun BotBudgetAlertMiniStrip(alert: BotUsageAlertState) {
    val accent = when (alert.level) {
        BotBudgetAlertLevel.LIMIT_100 -> W.rose
        BotBudgetAlertLevel.WARN_80 -> Color(0xFFF97316)
        BotBudgetAlertLevel.WARN_50 -> W.amber
        BotBudgetAlertLevel.OK -> W.emerald
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = if (IsDark) 0.16f else 0.10f))
            .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(
            text = alert.summaryMessage(!Lang.rtl),
            color = Ink,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

// ── Entry Banner (used in BotBetaSheet) ──────────────────────────────────────

@Composable
fun BotUsageEntryBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val en = !Lang.rtl
    val level = BotUsageAlertBadge.activeLevel
    val hasAlert = level != BotBudgetAlertLevel.OK || BotUsageAlertBadge.softStopped
    val badgeAccent = when (level) {
        BotBudgetAlertLevel.LIMIT_100 -> W.rose
        BotBudgetAlertLevel.WARN_80 -> Color(0xFFF97316)
        BotBudgetAlertLevel.WARN_50 -> W.amber
        BotBudgetAlertLevel.OK -> W.emerald
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 6.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LuChartColumn, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = bu("استخدام المساعد والحدود", "Assistant usage & limits"),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasAlert) {
                    Text(
                        text = level.label(en),
                        color = badgeAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(badgeAccent.copy(alpha = if (IsDark) 0.20f else 0.12f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = bu("حسب اليوم والمساعد والميزة + تنبيهات الميزانية", "By day, assistant & feature + budget alerts"),
                color = W.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (en) Icons.AutoMirrored.Outlined.ArrowForward else Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = null,
            tint = W.muted,
            modifier = Modifier.size(16.dp),
        )
    }
}

// ── Full Usage Screen Sheet (P11-02 + P11-03 + P11-01) ───────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotUsageScreenSheet(
    preview: Boolean = false,
    botId: String? = null,
    onOpenPlans: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides Lang.layoutDirection) {
            BotUsageScreenContent(
                preview = preview,
                botId = botId,
                onOpenPlans = onOpenPlans ?: {
                    onDismiss()
                    PayGate.show = true
                },
                onClose = onDismiss,
            )
        }
    }
}

@Composable
fun BotUsageScreenContent(
    preview: Boolean = false,
    botId: String? = null,
    reportOverride: BotUsageReport? = null,
    plansOverride: BotPlansSnapshot? = null,
    queueOverride: BotComputerQueueState? = null,
    onOpenPlans: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val en = !Lang.rtl

    var range by remember { mutableStateOf(reportOverride?.range ?: BotUsageRange.DAYS_7) }
    var tab by remember { mutableStateOf(BotUsageBreakdownTab.BY_DAY) }
    var report by remember(reportOverride) { mutableStateOf(reportOverride) }
    var queueState by remember(queueOverride) { mutableStateOf(queueOverride) }
    var loading by remember(reportOverride) { mutableStateOf(reportOverride == null && !preview) }
    var comingSoon by remember { mutableStateOf<Pair<String, String>?>(null) }
    var error by remember { mutableStateOf<BotArabicError?>(null) }

    fun loadUsage(selectedRange: BotUsageRange = range) {
        if (reportOverride != null || preview) return
        scope.launch {
            loading = true
            comingSoon = null
            error = null
            when (val res = BotApi.getBotUsage(range = selectedRange.wire, botId = botId)) {
                is BotApiResult.Success -> {
                    report = res.data
                    BotUsageAlertBadge.update(res.data.alerts)
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    error = res.error
                }
            }
            if (BotFeatureFlags.quotaQueueEnabled) {
                when (val qRes = BotApi.getComputerQueueStatus()) {
                    is BotApiResult.Success -> queueState = qRes.data.takeIf { it.isActiveQueue }
                    else -> Unit
                }
            }
            loading = false
        }
    }

    LaunchedEffect(range, preview, reportOverride) {
        if (reportOverride != null) {
            report = reportOverride
            loading = false
        } else if (preview) {
            report = previewBotUsageReport(range)
            loading = false
        } else {
            loadUsage(range)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 32.dp)
            .animateContentSize()
            .testTag("bot_usage_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bu("استخدام مساعدك", "Assistant Usage"),
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bu("عدّاد يومي وحسب المساعد والميزة مع تنبيهات الميزانية", "Per day, assistant & feature with budget alerts"),
                    color = W.muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { loadUsage(range) }, enabled = !loading && !preview && reportOverride == null, modifier = Modifier.floatingCircle()) {
                Icon(Icons.Outlined.Refresh, contentDescription = bu("تحديث", "Refresh"), tint = Ink)
            }
            if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.floatingCircle()) {
                    Icon(Icons.Outlined.Close, contentDescription = bu("إغلاق", "Close"), tint = Ink)
                }
            }
        }

        // Range pills (اليوم / ٧ أيام / ٣٠ يوم)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BotUsageRange.entries.forEach { r ->
                val selected = range == r
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(if (selected) NajeAccent.color else W.groupedCard)
                        .border(1.dp, if (selected) NajeAccent.color else W.line.copy(alpha = .6f), CircleShape)
                        .clickable {
                            if (range != r) {
                                range = r
                            }
                        }
                        .testTag("bot_usage_range_${r.wire}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = r.label(en),
                        color = if (selected) NajeAccent.onColor else Ink,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }

        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        // Active heavy computer queue card if user is currently in queue («بالدور»)
        queueState?.takeIf { it.isActiveQueue }?.let { q ->
            BotComputerQueueCard(
                queue = q,
                onRefresh = { loadUsage(range) },
            )
        }

        when {
            comingSoon != null -> {
                BotComingSoonCard(
                    messageAr = comingSoon!!.first,
                    messageEn = comingSoon!!.second,
                )
            }
            error != null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                        .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(error!!.message(en), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(error!!.nextStep(en), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    TextButton(onClick = { loadUsage(range) }) {
                        Text(bu("إعادة", "Retry"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            report != null -> {
                val rep = report!!

                // 1) Budget Alerts State Card (50% / 80% / 100% + soft stop)
                BotBudgetAlertsCard(
                    alert = rep.alerts,
                    onUpgrade = onOpenPlans,
                )

                // 2) KPI Summary Grid
                BotUsageSummaryGrid(report = rep)

                // 3) Breakdown Segmented Tabs (By Day / By Bot / By Feature)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 16.dp, lift = 2.dp, variant = NajeGlassVariant.WELL)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    BotUsageBreakdownTab.entries.forEach { t ->
                        val on = tab == t
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(if (on) NajeAccent.color else Color.Transparent)
                                .clickable { tab = t }
                                .testTag("bot_usage_tab_${t.name.lowercase(Locale.US)}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = t.label(en),
                                color = if (on) NajeAccent.onColor else Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // 4) Active Breakdown List
                when (tab) {
                    BotUsageBreakdownTab.BY_DAY -> BotUsageByDaySection(rows = rep.byDay)
                    BotUsageBreakdownTab.BY_BOT -> BotUsageByBotSection(rows = rep.byBot)
                    BotUsageBreakdownTab.BY_FEATURE -> BotUsageByFeatureSection(rows = rep.byFeature)
                }
            }
        }

        // 5) Server-driven Bot Plan Limits Card (when enabled or overridden)
        if (plansOverride != null || BotFeatureFlags.botPlansEnabled || preview) {
            BotPlanLimitsCard(
                preview = preview,
                snapshotOverride = plansOverride,
            )
        }
    }
}

@Composable
private fun BotUsageSummaryGrid(report: BotUsageReport) {
    val en = !Lang.rtl
    val t = report.totals
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BotUsageKpiTile(
                modifier = Modifier.weight(1f),
                label = bu("دقائق الكمبيوتر", "Computer time"),
                value = formatMinutesValue(t.computerMinutes, en),
                subtitle = buildTierSummary(t, en),
            )
            BotUsageKpiTile(
                modifier = Modifier.weight(1f),
                label = bu("استدعاءات الأدوات", "Tool calls"),
                value = t.toolCalls.toString(),
                subtitle = bu("إجمالي الأدوات", "Total calls"),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BotUsageKpiTile(
                modifier = Modifier.weight(1f),
                label = bu("التوكنز", "Tokens"),
                value = formatCompactTokens(t.tokens),
                subtitle = bu("خلال الفترة", "In selected range"),
            )
            BotUsageKpiTile(
                modifier = Modifier.weight(1f),
                label = bu("النقاط المسجّلة", "Points used"),
                value = Insufficient.fmtPts(t.points),
                subtitle = when {
                    report.reconciledWithLedger == true -> bu("متطابق مع دفتر الرصيد", "Reconciled with ledger")
                    formatStorageValue(t.storageGb, t.storageMb, en) != null ->
                        bu("التخزين: ${formatStorageValue(t.storageGb, t.storageMb, en)}", "Storage: ${formatStorageValue(t.storageGb, t.storageMb, en)}")
                    else -> bu("نقطة", "points")
                },
            )
        }
    }
}

private fun buildTierSummary(t: BotUsageTotals, en: Boolean): String {
    val parts = buildList {
        t.heavyMinutes?.takeIf { it > 0.0 }?.let { add(Loc.pick("قوي ${formatMinutesValue(it, false)}", "Heavy ${formatMinutesValue(it, true)}", en)) }
        t.burstMinutes?.takeIf { it > 0.0 }?.let { add("Burst ${formatMinutesValue(it, en)}") }
        t.chatMinutes?.takeIf { it > 0.0 }?.let { add(Loc.pick("دردشة ${formatMinutesValue(it, false)}", "Chat ${formatMinutesValue(it, true)}", en)) }
    }
    return if (parts.isNotEmpty()) parts.joinToString(" · ") else Loc.pick("كل الطبقات", "All tiers", en)
}

@Composable
private fun BotUsageKpiTile(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .najeGlass(radius = 16.dp, lift = 4.dp)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label, color = W.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = Cairo, maxLines = 1)
        Text(subtitle, color = W.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BotUsageByDaySection(rows: List<BotUsageDayRow>) {
    val en = !Lang.rtl
    if (rows.isEmpty()) {
        BotUsageEmptyCard(bu("لا يوجد استخدام يومي مسجّل خلال هذه الفترة.", "No daily usage recorded in this range."))
        return
    }
    val maxVal = rows.maxOfOrNull { max(it.points, max(it.computerMinutes, it.toolCalls.toDouble())) }?.coerceAtLeast(1.0) ?: 1.0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 4.dp)
            .padding(14.dp)
            .testTag("bot_usage_by_day_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { row ->
            val metric = max(row.points, max(row.computerMinutes, row.toolCalls.toDouble()))
            val ratio = (metric / maxVal).toFloat().coerceIn(0.03f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(row.date, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = buildList {
                            if (row.points > 0.0) add(Loc.pick("${Insufficient.fmtPts(row.points)} نقطة", "${Insufficient.fmtPts(row.points)} pts"))
                            if (row.computerMinutes > 0.0) add(formatMinutesValue(row.computerMinutes, en))
                            if (row.toolCalls > 0) add(Loc.pick("${row.toolCalls} أداة", "${row.toolCalls} calls"))
                        }.ifEmpty { listOf(Loc.pick("٠", "0")) }.joinToString(" · "),
                        color = W.muted,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(W.line),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(W.ink),
                    )
                }
            }
        }
    }
}

@Composable
private fun BotUsageByBotSection(rows: List<BotUsageBotRow>) {
    val en = !Lang.rtl
    if (rows.isEmpty()) {
        BotUsageEmptyCard(bu("لا يوجد استهلاك مسجّل لكل مساعد بعد.", "No per-assistant usage recorded yet."))
        return
    }
    val maxVal = rows.maxOfOrNull { max(it.points, max(it.computerMinutes, it.toolCalls.toDouble())) }?.coerceAtLeast(1.0) ?: 1.0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 4.dp)
            .padding(14.dp)
            .testTag("bot_usage_by_bot_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        rows.forEach { row ->
            val metric = max(row.points, max(row.computerMinutes, row.toolCalls.toDouble()))
            val ratio = (metric / maxVal).toFloat().coerceIn(0.03f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Ink, modifier = Modifier.size(16.dp))
                    Text(
                        text = row.botName,
                        color = Ink,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (row.points > 0.0) {
                            Loc.pick("${Insufficient.fmtPts(row.points)} نقطة", "${Insufficient.fmtPts(row.points)} pts")
                        } else {
                            formatMinutesValue(row.computerMinutes, en)
                        },
                        color = Ink,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = buildList {
                        if (row.computerMinutes > 0.0) add(formatMinutesValue(row.computerMinutes, en))
                        if (row.toolCalls > 0) add(Loc.pick("${row.toolCalls} استدعاء", "${row.toolCalls} tools"))
                        if (row.tokens > 0L) add("${formatCompactTokens(row.tokens)} ${Loc.pick("توكن", "tokens")}")
                    }.joinToString(" · "),
                    color = W.muted,
                    fontSize = 11.5.sp,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(W.line),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(W.ink),
                    )
                }
            }
        }
    }
}

@Composable
private fun BotUsageByFeatureSection(rows: List<BotUsageFeatureRow>) {
    val en = !Lang.rtl
    if (rows.isEmpty()) {
        BotUsageEmptyCard(bu("لا يوجد استهلاك مسجّل حسب الميزة بعد.", "No per-feature usage recorded yet."))
        return
    }
    val maxVal = rows.maxOfOrNull { max(it.points, max(it.computerMinutes, it.toolCalls.toDouble())) }?.coerceAtLeast(1.0) ?: 1.0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 4.dp)
            .padding(14.dp)
            .testTag("bot_usage_by_feature_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { row ->
            val metric = max(row.points, max(row.computerMinutes, row.toolCalls.toDouble()))
            val ratio = (metric / maxVal).toFloat().coerceIn(0.03f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = row.displayLabel(en),
                        color = Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildList {
                            if (row.points > 0.0) add(Loc.pick("${Insufficient.fmtPts(row.points)} نقطة", "${Insufficient.fmtPts(row.points)} pts"))
                            if (row.computerMinutes > 0.0) add(formatMinutesValue(row.computerMinutes, en))
                            if (row.toolCalls > 0) add(Loc.pick("${row.toolCalls} أداة", "${row.toolCalls} calls"))
                        }.ifEmpty { listOf(Loc.pick("٠", "0")) }.joinToString(" · "),
                        color = W.muted,
                        fontSize = 11.5.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(W.line),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(W.ink),
                    )
                }
            }
        }
    }
}

@Composable
private fun BotUsageEmptyCard(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 4.dp)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(LuChartColumn, contentDescription = null, tint = W.muted, modifier = Modifier.size(26.dp))
        Text(message, color = W.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

/** Preview-only fixture (never shown as live server data). */
private fun previewBotUsageReport(range: BotUsageRange): BotUsageReport = BotUsageReport(
    range = range,
    totals = BotUsageTotals(
        points = 28.5,
        computerMinutes = 42.0,
        heavyMinutes = 34.0,
        chatMinutes = 8.0,
        toolCalls = 64,
        tokens = 185_000L,
        storageGb = 4.2,
    ),
    byDay = listOf(
        BotUsageDayRow(date = "2026-11-27", points = 12.0, computerMinutes = 18.0, toolCalls = 26, tokens = 72_000L),
        BotUsageDayRow(date = "2026-11-26", points = 9.5, computerMinutes = 14.0, toolCalls = 21, tokens = 64_000L),
        BotUsageDayRow(date = "2026-11-25", points = 7.0, computerMinutes = 10.0, toolCalls = 17, tokens = 49_000L),
    ),
    byBot = listOf(
        BotUsageBotRow(botId = "bot_main", botName = "مدير الأعمال", points = 19.0, computerMinutes = 30.0, toolCalls = 41, tokens = 120_000L),
        BotUsageBotRow(botId = "bot_research", botName = "باحث ناجي", points = 9.5, computerMinutes = 12.0, toolCalls = 23, tokens = 65_000L),
    ),
    byFeature = listOf(
        BotUsageFeatureRow(key = "computer", points = 14.5, computerMinutes = 42.0),
        BotUsageFeatureRow(key = "research", points = 8.0, toolCalls = 24),
        BotUsageFeatureRow(key = "routines", points = 6.0, toolCalls = 40),
    ),
    alerts = BotUsageAlertState(
        percentUsed = 56.0,
        level = BotBudgetAlertLevel.WARN_50,
        softStopped = false,
        thresholds = listOf(
            BotBudgetThresholdState(50, true),
            BotBudgetThresholdState(80, false),
            BotBudgetThresholdState(100, false),
        ),
    ),
    reconciledWithLedger = true,
)
