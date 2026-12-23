package com.qelva.naje

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Naje Bot Channels, Smart Notification Settings & Voice Memo Recording (P09-02, P09-05, P09-06, P09-07).
 *
 * Security & privacy invariants:
 * - Telegram bot token input & one-time identity code display activate `WindowManager.LayoutParams.FLAG_SECURE`
 *   via [BotWindowSecureEffect] so screenshots/recordings are blocked while visible.
 * - Bot tokens live ONLY in ephemeral `remember` memory (never `rememberSaveable`, chat state, memory, or logs),
 *   are redacted in [BotTelegramLinkDraft.toString], and are wiped immediately on submit, cancel, or dispose.
 * - Voice memo recording reuses the existing `RECORD_AUDIO` permission already declared in `AndroidManifest.xml`;
 *   zero new dangerous permissions are introduced.
 * - All entry points are hidden unless server `NAJE_BOT_*` flags are active; missing server endpoints render
 *   a graceful Arabic «قريباً» state and never crash.
 * - Zero AI model or vendor names appear in any user-visible copy.
 */

private fun bc(ar: String, en: String): String = Loc.pick(ar, en)

private fun JSONObject.cStr(vararg keys: String): String {
    for (k in keys) {
        val v = optString(k, "").trim()
        if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return ""
}

// ── 1. Channel Linking & Identity Verification Models (P09-02, P09-05) ──────

enum class BotChannelKind(val wire: String) {
    TELEGRAM("telegram"),
    WHATSAPP("whatsapp"),
    EMAIL("email");

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        TELEGRAM -> Loc.pick("تيليجرام", "Telegram", en)
        WHATSAPP -> Loc.pick("واتساب للأعمال", "WhatsApp Business", en)
        EMAIL -> Loc.pick("إيميل المساعد", "Assistant Email", en)
    }

    fun icon(): ImageVector = when (this) {
        TELEGRAM -> Icons.Outlined.Send
        WHATSAPP -> Icons.Outlined.Forum
        EMAIL -> Icons.Outlined.MarkEmailUnread
    }

    companion object {
        fun fromWire(raw: String?): BotChannelKind = when (raw?.trim()?.lowercase()) {
            "telegram", "tg" -> TELEGRAM
            "whatsapp", "wa", "whatsapp_business" -> WHATSAPP
            "email", "mail" -> EMAIL
            else -> TELEGRAM
        }
    }
}

enum class BotChannelStatus(val wire: String) {
    CONNECTED("connected"),
    AWAITING_IDENTITY("awaiting_identity"),
    DISCONNECTED("disconnected"),
    ERROR("error");

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        CONNECTED -> Loc.pick("متصل وموثّق", "Linked & verified", en)
        AWAITING_IDENTITY -> Loc.pick("بانتظار كود الهوية", "Needs identity code", en)
        DISCONNECTED -> Loc.pick("غير مربوط", "Not linked", en)
        ERROR -> Loc.pick("يحتاج مراجعة", "Needs attention", en)
    }

    @Composable
    fun color(): Color = when (this) {
        CONNECTED -> W.emerald
        AWAITING_IDENTITY -> W.amber
        DISCONNECTED -> W.muted
        ERROR -> W.rose
    }

    companion object {
        fun fromWire(raw: String?, identityVerified: Boolean = false): BotChannelStatus = when (raw?.trim()?.lowercase()) {
            "connected", "active", "linked", "verified", "ready" -> if (identityVerified) CONNECTED else AWAITING_IDENTITY
            "awaiting_identity", "pending_identity", "unverified", "pending", "needs_verification" -> AWAITING_IDENTITY
            "error", "failed", "expired", "revoked" -> ERROR
            "disconnected", "unlinked", "inactive", "off" -> DISCONNECTED
            else -> if (identityVerified) CONNECTED else DISCONNECTED
        }
    }
}

data class BotChannelAccount(
    val id: String,
    val channel: BotChannelKind = BotChannelKind.TELEGRAM,
    val status: BotChannelStatus = BotChannelStatus.DISCONNECTED,
    val botId: String = "",
    val botUsername: String = "",
    val label: String = "",
    val linkedHandle: String = "",
    val linkedExternalId: String = "",
    val identityVerified: Boolean = false,
    val linkedAt: Long = 0L,
    val errorAr: String = "",
    val errorEn: String = "",
) {
    fun displayName(en: Boolean = !Lang.rtl): String {
        val handle = sanitizeBotCopy(botUsername).ifBlank { sanitizeBotCopy(label) }
        return if (handle.isNotBlank()) handle else channel.label(en)
    }

    fun errorMessage(en: Boolean = !Lang.rtl): String =
        sanitizeBotCopy(Loc.pick(errorAr, errorEn, en))
}

data class BotIdentityLinkCode(
    val code: String,
    val channel: BotChannelKind = BotChannelKind.TELEGRAM,
    val botUsername: String = "",
    val expiresAt: Long = 0L,
    val expiresInSeconds: Int = 600,
    val instructionsAr: String = "",
    val instructionsEn: String = "",
    val linked: Boolean = false,
) {
    /** Canonical command the user sends once to their Telegram bot to prove ownership. */
    val telegramCommand: String
        get() = "/link ${code.trim()}"

    fun remainingSeconds(nowMs: Long = System.currentTimeMillis()): Int {
        if (expiresAt > 0L) {
            return ((expiresAt - nowMs) / 1000L).toInt().coerceAtLeast(0)
        }
        return expiresInSeconds.coerceAtLeast(0)
    }

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiresAt > 0L && nowMs >= expiresAt
}

/**
 * Ephemeral draft for connecting a Telegram bot via secure form.
 * [toString] strictly redacts [botToken] so credentials never leak into logs or crash reports.
 */
data class BotTelegramLinkDraft(
    val botToken: String,
    val botId: String = "",
    val label: String = "",
) {
    override fun toString(): String =
        "BotTelegramLinkDraft(botToken=[REDACTED], botId=$botId, label=$label)"
}

data class BotTelegramLinkResult(
    val channel: BotChannelAccount,
    val linkCode: BotIdentityLinkCode? = null,
    val savedToVault: Boolean = true,
    val messageAr: String = "",
    val messageEn: String = "",
)

private val TELEGRAM_BOT_TOKEN_RE = Regex("^\\d{6,15}:[A-Za-z0-9_-]{20,80}$")

/** Validates a Telegram BotFather token format before sending it over the secure channel. */
fun validateTelegramBotToken(raw: String): BotVaultValidation {
    val trimmed = raw.trim()
    val errAr = mutableListOf<String>()
    val errEn = mutableListOf<String>()
    when {
        trimmed.isEmpty() -> {
            errAr += "أدخل توكن بوت تيليجرام أولاً."
            errEn += "Enter your Telegram bot token first."
        }
        trimmed.any { it.isWhitespace() } -> {
            errAr += "التوكن يجب ألا يحتوي على مسافات أو أسطر جديدة."
            errEn += "The token must not contain spaces or line breaks."
        }
        containsRawCardPan(trimmed) -> {
            errAr += "لا تُدخل رقم بطاقة دفع في هذا الحقل."
            errEn += "Do not enter a payment card number here."
        }
        !TELEGRAM_BOT_TOKEN_RE.matches(trimmed) -> {
            errAr += "صيغة التوكن غير صحيحة. يجب أن تكون بالشكل 123456789:AAH..."
            errEn += "Invalid token format. Expected 123456789:AAH..."
        }
    }
    return BotVaultValidation(valid = errAr.isEmpty(), errorsAr = errAr, errorsEn = errEn)
}

/**
 * True only when a disconnect-channel response explicitly confirms the disconnect.
 * `{}` or an unconfirmed body keeps the channel listed.
 */
internal fun isDisconnectConfirmed(json: JSONObject): Boolean =
    json.optBoolean("disconnected", json.optBoolean("ok", json.optBoolean("success", false)))

fun buildTelegramLinkPayload(draft: BotTelegramLinkDraft): JSONObject = JSONObject().apply {
    put("channel", BotChannelKind.TELEGRAM.wire)
    put("token", draft.botToken.trim())
    put("saveToVault", true)
    draft.botId.trim().takeIf { it.isNotEmpty() }?.let { put("botId", it) }
    draft.label.trim().takeIf { it.isNotEmpty() }?.let { put("label", it) }
}

fun parseBotChannelAccount(json: JSONObject): BotChannelAccount? {
    val channelRaw = json.cStr("channel", "provider", "kind", "type")
    val id = json.cStr("id", "channelId", "channel_id").ifBlank { channelRaw }
    if (id.isEmpty() && channelRaw.isEmpty()) return null
    val channel = BotChannelKind.fromWire(channelRaw.ifBlank { id })
    val verified = json.optBoolean(
        "identityVerified",
        json.optBoolean("identity_verified", json.optBoolean("verified", false)),
    )
    val statusRaw = json.cStr("status", "state")
    val linkedHandle = sanitizeBotCopy(json.cStr("linkedHandle", "linked_handle", "ownerHandle", "telegramUsername", "senderHandle"))
    val linkedExternalId = sanitizeBotCopy(json.cStr("linkedExternalId", "linked_external_id", "externalUserId", "chatId"))
    val effectiveVerified = verified || linkedHandle.isNotBlank() || linkedExternalId.isNotBlank()
    val status = if (statusRaw.isNotEmpty()) {
        BotChannelStatus.fromWire(statusRaw, identityVerified = effectiveVerified)
    } else if (json.optBoolean("connected", false)) {
        if (effectiveVerified) BotChannelStatus.CONNECTED else BotChannelStatus.AWAITING_IDENTITY
    } else {
        BotChannelStatus.DISCONNECTED
    }
    val rawBotUser = sanitizeBotCopy(json.cStr("botUsername", "bot_username", "username", "handle"))
    val formattedBotUser = if (rawBotUser.isNotBlank() && !rawBotUser.startsWith("@") && channel == BotChannelKind.TELEGRAM) {
        "@$rawBotUser"
    } else rawBotUser
    return BotChannelAccount(
        id = id.ifBlank { channel.wire },
        channel = channel,
        status = status,
        botId = json.cStr("botId", "bot_id"),
        botUsername = formattedBotUser,
        label = sanitizeBotCopy(json.cStr("label", "name", "displayName")),
        linkedHandle = linkedHandle,
        linkedExternalId = linkedExternalId,
        identityVerified = effectiveVerified,
        linkedAt = json.optLong("linkedAt", json.optLong("linked_at", json.optLong("updatedAt", 0L))),
        errorAr = sanitizeBotCopy(json.cStr("errorAr", "error_ar", "errorMessageAr")),
        errorEn = sanitizeBotCopy(json.cStr("errorEn", "error_en", "errorMessageEn", "error")),
    )
}

fun parseBotChannelList(json: JSONObject): List<BotChannelAccount> {
    val arr = json.optJSONArray("channels")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("data")
        ?: return listOfNotNull(json.optJSONObject("telegram")?.let { parseBotChannelAccount(it) })
    return buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parseBotChannelAccount(obj)?.let { add(it) }
        }
    }
}

fun parseBotIdentityLinkCode(
    json: JSONObject,
    fallbackChannel: BotChannelKind = BotChannelKind.TELEGRAM,
): BotIdentityLinkCode? {
    val container = json.optJSONObject("linkCode")
        ?: json.optJSONObject("identityCode")
        ?: json.optJSONObject("verification")
        ?: json
    val code = container.cStr("code", "linkCode", "link_code", "oneTimeCode", "otp")
    if (code.isEmpty()) return null
    val expiresIn = container.optInt("expiresInSeconds", container.optInt("expires_in", container.optInt("ttlSeconds", 600)))
        .coerceIn(30, 3600)
    val rawExpiresAt = container.optLong("expiresAt", container.optLong("expires_at", 0L))
    val expiresAt = if (rawExpiresAt > 0L) rawExpiresAt else System.currentTimeMillis() + expiresIn * 1000L
    val ch = container.cStr("channel", "provider").takeIf { it.isNotEmpty() }?.let { BotChannelKind.fromWire(it) } ?: fallbackChannel
    val rawBot = sanitizeBotCopy(container.cStr("botUsername", "bot_username", "username"))
    val botUser = if (rawBot.isNotBlank() && !rawBot.startsWith("@") && ch == BotChannelKind.TELEGRAM) "@$rawBot" else rawBot
    return BotIdentityLinkCode(
        code = code.uppercase(Locale.US),
        channel = ch,
        botUsername = botUser,
        expiresAt = expiresAt,
        expiresInSeconds = expiresIn,
        instructionsAr = sanitizeBotCopy(container.cStr("instructionsAr", "instructions_ar")),
        instructionsEn = sanitizeBotCopy(container.cStr("instructionsEn", "instructions_en")),
        linked = container.optBoolean("linked", container.optBoolean("verified", false)),
    )
}

fun parseBotTelegramLinkResult(
    json: JSONObject,
    fallbackBotId: String = "",
): BotTelegramLinkResult {
    val chObj = json.optJSONObject("channel") ?: json.optJSONObject("account") ?: json
    val parsed = parseBotChannelAccount(chObj)
    val linkCode = parseBotIdentityLinkCode(json, fallbackChannel = BotChannelKind.TELEGRAM)
    if (parsed == null && linkCode == null) {
        // Malformed payload: no channel/account AND no identity code. Never claim a
        // successful link — surface an unconfirmed state instead (fake success otherwise).
        return BotTelegramLinkResult(
            channel = BotChannelAccount(
                id = fallbackBotId.ifBlank { "tg_unconfirmed" },
                channel = BotChannelKind.TELEGRAM,
                status = BotChannelStatus.ERROR,
                botId = fallbackBotId,
                botUsername = sanitizeBotCopy(json.cStr("botUsername", "bot_username")),
                identityVerified = false,
            ),
            linkCode = null,
            savedToVault = false,
            messageAr = "ما قدرنا نأكد الربط، جرّب تحديث الحالة.",
            messageEn = Loc.en("Couldn't confirm the link, try refreshing."),
        )
    }
    val channel = parsed ?: BotChannelAccount(
        // Code issued but no channel object yet: identity is still pending, not linked.
        id = fallbackBotId.ifBlank { "tg_unconfirmed" },
        channel = BotChannelKind.TELEGRAM,
        status = BotChannelStatus.AWAITING_IDENTITY,
        botId = fallbackBotId,
        botUsername = sanitizeBotCopy(json.cStr("botUsername", "bot_username")),
        identityVerified = false,
    )
    return BotTelegramLinkResult(
        channel = if (channel.botId.isBlank() && fallbackBotId.isNotBlank()) channel.copy(botId = fallbackBotId) else channel,
        linkCode = linkCode,
        savedToVault = json.optBoolean("savedToVault", json.optBoolean("saved_to_vault", true)),
        messageAr = sanitizeBotCopy(json.cStr("messageAr", "message_ar")).ifBlank {
            if (parsed == null) "تم إصدار كود التأكيد. أرسله عبر تيليجرام لإتمام الربط."
            else "تم حفظ التوكن في الخزنة وربط بوت تيليجرام بنجاح."
        },
        messageEn = sanitizeBotCopy(json.cStr("messageEn", "message_en")).ifBlank {
            if (parsed == null) "Verification code issued. Send it via Telegram to finish linking."
            else "Token stored securely in Vault and Telegram bot linked."
        },
    )
}

fun sampleBotChannels(): List<BotChannelAccount> = listOf(
    BotChannelAccount(
        id = "tg_demo_1",
        channel = BotChannelKind.TELEGRAM,
        status = BotChannelStatus.AWAITING_IDENTITY,
        botId = "bot_main",
        botUsername = "@NajePersonalBot",
        label = "مساعدي على تيليجرام",
        identityVerified = false,
    ),
)

fun sampleBotIdentityLinkCode(): BotIdentityLinkCode = BotIdentityLinkCode(
    code = "NAJE-7392",
    channel = BotChannelKind.TELEGRAM,
    botUsername = "@NajePersonalBot",
    expiresAt = System.currentTimeMillis() + 600_000L,
    expiresInSeconds = 600,
    instructionsAr = "أرسل هذا الكود لمرة واحدة داخل محادثتك مع المساعد في تيليجرام لتأكيد هويتك.",
    instructionsEn = "Send this one-time code once to your Telegram bot to verify your identity.",
)

// ── 2. Smart Notification Settings: Quiet Hours & Categories (P09-06) ───────

enum class BotNotificationCategory(
    val wire: String,
    val prefKey: String,
    val defaultEnabled: Boolean = true,
    val isUrgentByDefault: Boolean = false,
) {
    APPROVALS("approvals", "pref_bot_notif_approvals", defaultEnabled = true, isUrgentByDefault = true),
    ROUTINES("routines", "pref_bot_notif_routines", defaultEnabled = true),
    TASKS("tasks", "pref_bot_notif_tasks", defaultEnabled = true),
    CHANNELS("channels", "pref_bot_notif_channels", defaultEnabled = true),
    VOICE_MEMOS("voice_memos", "pref_bot_notif_voice_memos", defaultEnabled = true),
    DIGEST("digest", "pref_bot_notif_digest", defaultEnabled = true);

    fun title(en: Boolean = !Lang.rtl): String = when (this) {
        APPROVALS -> Loc.pick("الموافقات والإجراءات الحساسة", "Approvals & sensitive actions", en)
        ROUTINES -> Loc.pick("الروتينات والمحفّزات", "Routines & triggers", en)
        TASKS -> Loc.pick("المهام والطوابير", "Tasks & queues", en)
        CHANNELS -> Loc.pick("رسائل القنوات الخارجية", "External channel replies", en)
        VOICE_MEMOS -> Loc.pick("نتائج المذكرات الصوتية", "Voice memo results", en)
        DIGEST -> Loc.pick("الملخصات الدورية", "Periodic digests", en)
    }

    fun subtitle(en: Boolean = !Lang.rtl): String = when (this) {
        APPROVALS -> Loc.pick("الرسائل الطالعة، المسودات، وطلبات «بدي مساعدتك»", "Outgoing messages, drafts, and «help me» requests", en)
        ROUTINES -> Loc.pick("التشغيلات المجدولة، المراقبات، ومحفّزات Webhook", "Scheduled runs, watches, and webhook triggers", en)
        TASKS -> Loc.pick("اكتمال المهام، الأخطاء، وتحديثات المساعدين", "Task completions, failures, and subagent updates", en)
        CHANNELS -> Loc.pick("تنبيهات تيليجرام وإشعارات ربط الهوية", "Telegram alerts and identity link notices", en)
        VOICE_MEMOS -> Loc.pick("عند انتهاء تفريغ المذكرة الصوتية أو جاهزية الرد", "When a voice memo finishes transcribing or replying", en)
        DIGEST -> Loc.pick("الملخصات اليومية والأسبوعية بالعربي", "Daily or weekly Arabic summaries", en)
    }

    fun icon(): ImageVector = when (this) {
        APPROVALS -> Icons.Outlined.FactCheck
        ROUTINES -> Icons.Outlined.Schedule
        TASKS -> Icons.Outlined.TaskAlt
        CHANNELS -> Icons.Outlined.Send
        VOICE_MEMOS -> Icons.Outlined.GraphicEq
        DIGEST -> Icons.Outlined.AutoAwesome
    }

    companion object {
        fun fromWire(raw: String?): BotNotificationCategory? = when (raw?.trim()?.lowercase()) {
            "approval", "approvals", "approval_needed", "bot_approval", "draft_approval", "handoff_help" -> APPROVALS
            "routine", "routines", "bot_routine", "trigger", "watch", "reminder" -> ROUTINES
            "task", "tasks", "bot_task", "subagent", "queue" -> TASKS
            "channel", "channels", "telegram", "whatsapp", "bot_channel" -> CHANNELS
            "voice_memo", "voice_memos", "voice" -> VOICE_MEMOS
            "digest", "summary", "bot_digest" -> DIGEST
            else -> null
        }
    }
}

data class BotQuietHoursConfig(
    val enabled: Boolean = true,
    val startMinuteOfDay: Int = 23 * 60, // 23:00
    val endMinuteOfDay: Int = 8 * 60,    // 08:00
    val timezoneId: String = TimeZone.getDefault().id,
    val allowUrgentBypass: Boolean = true,
    val deferNonUrgent: Boolean = true,
) {
    val startHour: Int get() = (normalizeMinute(startMinuteOfDay) / 60)
    val startMinute: Int get() = (normalizeMinute(startMinuteOfDay) % 60)
    val endHour: Int get() = (normalizeMinute(endMinuteOfDay) / 60)
    val endMinute: Int get() = (normalizeMinute(endMinuteOfDay) % 60)

    /**
     * Pure deterministic check for whether quiet hours are active at [minuteOfDay] (0..1439).
     * Handles both overnight spans (e.g. 23:00 → 08:00) and same-day spans (e.g. 13:00 → 15:00).
     */
    fun isActiveAt(minuteOfDay: Int): Boolean {
        if (!enabled) return false
        val m = normalizeMinute(minuteOfDay)
        val s = normalizeMinute(startMinuteOfDay)
        val e = normalizeMinute(endMinuteOfDay)
        if (s == e) return false
        return if (s < e) {
            m in s until e
        } else {
            m >= s || m < e
        }
    }

    fun isActiveNow(cal: Calendar = Calendar.getInstance()): Boolean {
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return isActiveAt(minuteOfDay)
    }

    /** True if a notification with urgency [urgent] should be suppressed/silenced right now. */
    fun shouldQuietAt(minuteOfDay: Int, urgent: Boolean): Boolean {
        if (!isActiveAt(minuteOfDay)) return false
        return !(urgent && allowUrgentBypass)
    }

    fun startLabel(en: Boolean = !Lang.rtl): String = formatMinuteOfDay(startMinuteOfDay, en)
    fun endLabel(en: Boolean = !Lang.rtl): String = formatMinuteOfDay(endMinuteOfDay, en)

    fun rangeSummary(en: Boolean = !Lang.rtl): String =
        if (!enabled) {
            Loc.pick("ساعات الهدوء متوقفة", "Quiet hours off", en)
        } else {
            Loc.pick("من ${startLabel(false)} إلى ${endLabel(false)}", "${startLabel(true)} – ${endLabel(true)}", en)
        }

    companion object {
        const val MINUTES_PER_DAY = 24 * 60

        fun normalizeMinute(minute: Int): Int {
            val mod = minute % MINUTES_PER_DAY
            return if (mod < 0) mod + MINUTES_PER_DAY else mod
        }

        fun formatHhMm(minuteOfDay: Int): String {
            val norm = normalizeMinute(minuteOfDay)
            return String.format(Locale.US, "%02d:%02d", norm / 60, norm % 60)
        }

        fun parseHhMm(raw: String?, fallback: Int): Int {
            val clean = raw?.trim().orEmpty()
            val parts = clean.split(":")
            if (parts.size != 2) return fallback
            val h = parts[0].toIntOrNull() ?: return fallback
            val m = parts[1].toIntOrNull() ?: return fallback
            if (h !in 0..23 || m !in 0..59) return fallback
            return h * 60 + m
        }

        fun formatMinuteOfDay(minuteOfDay: Int, en: Boolean): String {
            val norm = normalizeMinute(minuteOfDay)
            val h24 = norm / 60
            val m = norm % 60
            val isPm = h24 >= 12
            val h12 = when {
                h24 == 0 -> 12
                h24 > 12 -> h24 - 12
                else -> h24
            }
            val mm = String.format(Locale.US, "%02d", m)
            return if (en) {
                "$h12:$mm ${if (isPm) "PM" else "AM"}"
            } else {
                "$h12:$mm ${if (isPm) "م" else "ص"}"
            }
        }
    }
}

data class BotNotificationSettings(
    val quietHours: BotQuietHoursConfig = BotQuietHoursConfig(),
    val groupSimilar: Boolean = true,
    val categories: Map<BotNotificationCategory, Boolean> = BotNotificationCategory.entries.associateWith { it.defaultEnabled },
) {
    fun isCategoryEnabled(category: BotNotificationCategory): Boolean =
        categories[category] ?: category.defaultEnabled

    fun withCategory(category: BotNotificationCategory, enabled: Boolean): BotNotificationSettings =
        copy(categories = categories + (category to enabled))
}

data class BotDeferredNotification(
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    val link: String?,
    val receivedAt: Long,
)

/**
 * Local persistence & runtime decision helper for [Push] and [BotChannelsScreenSheet].
 * Uses the existing `"naje"` SharedPreferences store so zero new files/permissions are needed,
 * and falls back safely to defaults when context is null (e.g. pure JVM tests).
 */
object BotNotificationPrefs {
    private const val PREFS_NAME = "naje"
    private const val KEY_CUSTOMIZED = "pref_bot_qh_customized"
    private const val KEY_QH_ENABLED = "pref_bot_qh_enabled"
    private const val KEY_QH_START = "pref_bot_qh_start_min"
    private const val KEY_QH_END = "pref_bot_qh_end_min"
    private const val KEY_QH_TZ = "pref_bot_qh_tz"
    private const val KEY_QH_URGENT_BYPASS = "pref_bot_qh_urgent_bypass"
    private const val KEY_QH_DEFER_NON_URGENT = "pref_bot_qh_defer_non_urgent"
    private const val KEY_GROUP_SIMILAR = "pref_bot_notif_group_similar"
    private const val KEY_DEFERRED_QUEUE = "pref_bot_notif_deferred_v1"
    private const val MAX_DEFERRED = 30

    fun load(ctx: Context?): BotNotificationSettings {
        if (ctx == null) return BotNotificationSettings()
        val p = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val qh = BotQuietHoursConfig(
            enabled = p.getBoolean(KEY_QH_ENABLED, true),
            startMinuteOfDay = p.getInt(KEY_QH_START, 23 * 60),
            endMinuteOfDay = p.getInt(KEY_QH_END, 8 * 60),
            timezoneId = p.getString(KEY_QH_TZ, null)?.takeIf { it.isNotBlank() } ?: TimeZone.getDefault().id,
            allowUrgentBypass = p.getBoolean(KEY_QH_URGENT_BYPASS, true),
            deferNonUrgent = p.getBoolean(KEY_QH_DEFER_NON_URGENT, true),
        )
        val cats = BotNotificationCategory.entries.associateWith { cat ->
            p.getBoolean(cat.prefKey, cat.defaultEnabled)
        }
        return BotNotificationSettings(
            quietHours = qh,
            groupSimilar = p.getBoolean(KEY_GROUP_SIMILAR, true),
            categories = cats,
        )
    }

    fun isCustomized(ctx: Context?): Boolean =
        ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.getBoolean(KEY_CUSTOMIZED, false) == true

    fun save(ctx: Context, settings: BotNotificationSettings) {
        val ed = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_CUSTOMIZED, true)
            .putBoolean(KEY_QH_ENABLED, settings.quietHours.enabled)
            .putInt(KEY_QH_START, BotQuietHoursConfig.normalizeMinute(settings.quietHours.startMinuteOfDay))
            .putInt(KEY_QH_END, BotQuietHoursConfig.normalizeMinute(settings.quietHours.endMinuteOfDay))
            .putString(KEY_QH_TZ, settings.quietHours.timezoneId.ifBlank { TimeZone.getDefault().id })
            .putBoolean(KEY_QH_URGENT_BYPASS, settings.quietHours.allowUrgentBypass)
            .putBoolean(KEY_QH_DEFER_NON_URGENT, settings.quietHours.deferNonUrgent)
            .putBoolean(KEY_GROUP_SIMILAR, settings.groupSimilar)
        BotNotificationCategory.entries.forEach { cat ->
            ed.putBoolean(cat.prefKey, settings.isCategoryEnabled(cat))
        }
        ed.apply()
    }

    /** Resolves which bot category (if any) a push notification belongs to. */
    fun resolveCategory(kind: String?, link: String?, approvalId: String?): BotNotificationCategory? {
        if (BotApprovalDeepLink.isApprovalNotification(kind, link, approvalId)) {
            return BotNotificationCategory.APPROVALS
        }
        return BotNotificationCategory.fromWire(kind)
    }

    fun isUrgentNotification(kind: String?, link: String?, approvalId: String?, urgentFlag: Boolean = false): Boolean {
        if (urgentFlag) return true
        val cat = resolveCategory(kind, link, approvalId)
        return cat?.isUrgentByDefault == true
    }

    /** Records a non-urgent bot notification deferred during quiet hours so the user can inspect it later. */
    fun enqueueDeferred(
        ctx: Context,
        title: String,
        body: String,
        category: String,
        link: String?,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val p = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(p.getString(KEY_DEFERRED_QUEUE, "[]") ?: "[]") }.getOrDefault(JSONArray())
        val item = JSONObject()
            .put("id", "def_${nowMs}_${title.hashCode()}")
            .put("title", sanitizeBotCopy(title).ifBlank { Loc.pick("ناجي", "NAJE") })
            .put("body", sanitizeBotCopy(body))
            .put("category", category)
            .put("link", link.orEmpty())
            .put("receivedAt", nowMs)
        val next = JSONArray()
        next.put(item)
        val keep = (MAX_DEFERRED - 1).coerceAtLeast(0)
        for (i in 0 until minOf(arr.length(), keep)) {
            arr.optJSONObject(i)?.let { next.put(it) }
        }
        p.edit().putString(KEY_DEFERRED_QUEUE, next.toString()).apply()
    }

    fun listDeferred(ctx: Context): List<BotDeferredNotification> {
        val p = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(p.getString(KEY_DEFERRED_QUEUE, "[]") ?: "[]") }.getOrDefault(JSONArray())
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    BotDeferredNotification(
                        id = o.cStr("id").ifBlank { "def_$i" },
                        title = sanitizeBotCopy(o.cStr("title")),
                        body = sanitizeBotCopy(o.cStr("body")),
                        category = o.cStr("category"),
                        link = o.cStr("link").takeIf { it.isNotEmpty() },
                        receivedAt = o.optLong("receivedAt", 0L),
                    ),
                )
            }
        }
    }

    fun clearDeferred(ctx: Context) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_DEFERRED_QUEUE)
            .apply()
    }
}

fun buildBotNotificationSettingsPayload(settings: BotNotificationSettings): JSONObject {
    val qh = settings.quietHours
    val qhObj = JSONObject()
        .put("enabled", qh.enabled)
        .put("start", BotQuietHoursConfig.formatHhMm(qh.startMinuteOfDay))
        .put("end", BotQuietHoursConfig.formatHhMm(qh.endMinuteOfDay))
        .put("startMinuteOfDay", BotQuietHoursConfig.normalizeMinute(qh.startMinuteOfDay))
        .put("endMinuteOfDay", BotQuietHoursConfig.normalizeMinute(qh.endMinuteOfDay))
        .put("timezone", qh.timezoneId.ifBlank { TimeZone.getDefault().id })
        .put("urgentBypass", qh.allowUrgentBypass)
        .put("deferNonUrgent", qh.deferNonUrgent)
    val catsObj = JSONObject()
    BotNotificationCategory.entries.forEach { cat ->
        catsObj.put(cat.wire, settings.isCategoryEnabled(cat))
    }
    return JSONObject()
        .put("quietHours", qhObj)
        .put("groupSimilar", settings.groupSimilar)
        .put("categories", catsObj)
}

fun parseBotNotificationSettings(
    json: JSONObject,
    fallback: BotNotificationSettings? = null,
): BotNotificationSettings {
    val base = fallback ?: BotNotificationSettings()
    val root = json.optJSONObject("settings") ?: json
    val qhObj = root.optJSONObject("quietHours") ?: root.optJSONObject("quiet_hours")
    val qh = if (qhObj != null) {
        val startMin = when {
            qhObj.has("startMinuteOfDay") -> qhObj.optInt("startMinuteOfDay", base.quietHours.startMinuteOfDay)
            qhObj.has("start") -> BotQuietHoursConfig.parseHhMm(qhObj.optString("start"), base.quietHours.startMinuteOfDay)
            qhObj.has("startHour") -> qhObj.optInt("startHour", 23) * 60 + qhObj.optInt("startMinute", 0)
            else -> base.quietHours.startMinuteOfDay
        }
        val endMin = when {
            qhObj.has("endMinuteOfDay") -> qhObj.optInt("endMinuteOfDay", base.quietHours.endMinuteOfDay)
            qhObj.has("end") -> BotQuietHoursConfig.parseHhMm(qhObj.optString("end"), base.quietHours.endMinuteOfDay)
            qhObj.has("endHour") -> qhObj.optInt("endHour", 8) * 60 + qhObj.optInt("endMinute", 0)
            else -> base.quietHours.endMinuteOfDay
        }
        BotQuietHoursConfig(
            enabled = qhObj.optBoolean("enabled", base.quietHours.enabled),
            startMinuteOfDay = BotQuietHoursConfig.normalizeMinute(startMin),
            endMinuteOfDay = BotQuietHoursConfig.normalizeMinute(endMin),
            timezoneId = qhObj.cStr("timezone", "tz", "timeZone").ifBlank { base.quietHours.timezoneId },
            allowUrgentBypass = qhObj.optBoolean("urgentBypass", qhObj.optBoolean("allowUrgentBypass", base.quietHours.allowUrgentBypass)),
            deferNonUrgent = qhObj.optBoolean("deferNonUrgent", qhObj.optBoolean("defer_non_urgent", base.quietHours.deferNonUrgent)),
        )
    } else base.quietHours

    val catsObj = root.optJSONObject("categories")
    val cats = BotNotificationCategory.entries.associateWith { cat ->
        if (catsObj != null && catsObj.has(cat.wire)) {
            catsObj.optBoolean(cat.wire, base.isCategoryEnabled(cat))
        } else {
            base.isCategoryEnabled(cat)
        }
    }
    return BotNotificationSettings(
        quietHours = qh,
        groupSimilar = root.optBoolean("groupSimilar", root.optBoolean("group_similar", base.groupSimilar)),
        categories = cats,
    )
}

// ── 3. Voice Memo Models, WAV Encoder & Audio Recorder (P09-07) ─────────────

/**
 * Multipart upload route chain for voice memos. Documented contract first, then the
 * alternate mounted voice routes. Every hop is multipart (never JSON base64); each hop
 * only fires when the previous route is unmounted ([BotApiResult.ComingSoon]).
 */
internal object BotVoiceMemoRoutes {
    const val PRIMARY = "/api/bot/voice-memo"
    const val ALT_MEMO = "/api/bot/voice/memo"
    const val ALT_CHANNEL_MEMO = "/api/bot/voice/channel-memo"
    val uploadPaths: List<String> = listOf(PRIMARY, ALT_MEMO, ALT_CHANNEL_MEMO)
}

/**
 * Notification settings route chain. Documented `settings` contract first, then the
 * alternate `preferences` contract with the same method and payload shape.
 */
internal object BotNotificationRoutes {
    const val SETTINGS = "/api/bot/notifications/settings"
    const val PREFERENCES = "/api/bot/notifications/preferences"
    val getPaths: List<String> = listOf(SETTINGS, PREFERENCES)
    /** (path, method) in attempt order: documented contract first, same payload everywhere. */
    val updateChain: List<Pair<String, String>> = listOf(
        SETTINGS to "PUT",
        SETTINGS to "POST",
        PREFERENCES to "PUT",
        PREFERENCES to "POST",
    )
}

/**
 * Channel identity link-code route chain. Documented `identity/code` first, then the
 * alternate `link-codes` alias, then the legacy per-channel link-code route.
 */
internal object BotChannelLinkCodeRoutes {
    const val PRIMARY = "/api/bot/channels/identity/code"
    const val LINK_CODES_ALIAS = "/api/bot/channels/link-codes"
    fun legacyChannelPath(channelWire: String): String = "/api/bot/channels/$channelWire/link-code"
}

const val BOT_VOICE_MEMO_SAMPLE_RATE_HZ = 16_000
const val BOT_VOICE_MEMO_MIN_DURATION_MS = 800L
const val BOT_VOICE_MEMO_MAX_DURATION_MS = 120_000L
const val BOT_VOICE_MEMO_MAX_BYTES = 5 * 1024 * 1024 // 5 MiB

data class BotVoiceMemoResult(
    val memoId: String,
    val taskId: String = "",
    val botId: String = "",
    val status: String = "completed",
    val transcript: String = "",
    val replyText: String = "",
    val replyAudioUrl: String = "",
    val durationMs: Long = 0L,
)

fun validateBotVoiceMemo(byteCount: Int, durationMs: Long): BotVaultValidation {
    val errAr = mutableListOf<String>()
    val errEn = mutableListOf<String>()
    when {
        byteCount <= 44 -> {
            errAr += "التسجيل الصوتي فارغ."
            errEn += "Audio recording is empty."
        }
        durationMs < BOT_VOICE_MEMO_MIN_DURATION_MS -> {
            errAr += "المذكرة الصوتية قصيرة جداً (أقل من ثانية)."
            errEn += "Voice memo is too short (under 1 second)."
        }
        durationMs > BOT_VOICE_MEMO_MAX_DURATION_MS -> {
            errAr += "مدة المذكرة الصوتية تتجاوز الحد الأقصى (دقيقتين)."
            errEn += "Voice memo exceeds the 2-minute limit."
        }
        byteCount > BOT_VOICE_MEMO_MAX_BYTES -> {
            errAr += "حجم الملف الصوتي يتجاوز الحد المسموح (5 ميغابايت)."
            errEn += "Audio file exceeds the 5 MB limit."
        }
    }
    return BotVaultValidation(valid = errAr.isEmpty(), errorsAr = errAr, errorsEn = errEn)
}

/**
 * Pure PCM16-LE mono/stereo to canonical RIFF/WAVE (`audio/wav`) encoder.
 * Produces a universally readable WAV container accepted by server STT pipelines without platform codec issues.
 */
fun encodePcm16ToWav(
    pcmBytes: ByteArray,
    sampleRateHz: Int = BOT_VOICE_MEMO_SAMPLE_RATE_HZ,
    channels: Int = 1,
): ByteArray {
    val bitsPerSample = 16
    val byteRate = sampleRateHz * channels * (bitsPerSample / 8)
    val blockAlign = channels * (bitsPerSample / 8)
    val dataSize = pcmBytes.size
    val chunkSize = 36 + dataSize
    val out = ByteArray(44 + dataSize)

    fun putAscii(offset: Int, text: String) {
        for (i in text.indices) out[offset + i] = text[i].code.toByte()
    }
    fun putIntLE(offset: Int, v: Int) {
        out[offset] = (v and 0xFF).toByte()
        out[offset + 1] = ((v ushr 8) and 0xFF).toByte()
        out[offset + 2] = ((v ushr 16) and 0xFF).toByte()
        out[offset + 3] = ((v ushr 24) and 0xFF).toByte()
    }
    fun putShortLE(offset: Int, v: Int) {
        out[offset] = (v and 0xFF).toByte()
        out[offset + 1] = ((v ushr 8) and 0xFF).toByte()
    }

    putAscii(0, "RIFF")
    putIntLE(4, chunkSize)
    putAscii(8, "WAVE")
    putAscii(12, "fmt ")
    putIntLE(16, 16)              // PCM fmt chunk length
    putShortLE(20, 1)             // AudioFormat = 1 (PCM)
    putShortLE(22, channels)
    putIntLE(24, sampleRateHz)
    putIntLE(28, byteRate)
    putShortLE(32, blockAlign)
    putShortLE(34, bitsPerSample)
    putAscii(36, "data")
    putIntLE(40, dataSize)
    System.arraycopy(pcmBytes, 0, out, 44, dataSize)
    return out
}

fun formatVoiceDuration(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

fun parseBotVoiceMemoResult(json: JSONObject): BotVoiceMemoResult {
    val root = json.optJSONObject("memo") ?: json.optJSONObject("result") ?: json
    return BotVoiceMemoResult(
        memoId = root.cStr("memoId", "memo_id", "id").ifBlank { "vm_${System.currentTimeMillis()}" },
        taskId = root.cStr("taskId", "task_id"),
        botId = root.cStr("botId", "bot_id"),
        status = root.cStr("status").ifBlank { "completed" },
        transcript = sanitizeBotCopy(root.cStr("transcript", "text", "transcription")),
        replyText = sanitizeBotCopy(root.cStr("replyText", "reply_text", "reply", "answer", "messageAr")),
        replyAudioUrl = root.cStr("replyAudioUrl", "reply_audio_url", "audioUrl", "ttsUrl"),
        durationMs = root.optLong("durationMs", root.optLong("duration_ms", 0L)),
    )
}

data class BotRecordedMemo(
    val file: File,
    val bytes: ByteArray,
    val durationMs: Long,
    /**
     * Stable idempotency key minted once per recording. Sent with the upload so a
     * retry/double-tap can never execute (and bill) the same memo twice.
     */
    val clientMemoId: String = UUID.randomUUID().toString(),
)

/** True when the server explicitly reports the memo as not executed. */
fun BotVoiceMemoResult.isFailed(): Boolean =
    status.trim().lowercase(Locale.US) in setOf("failed", "error", "rejected")

/**
 * On-device voice memo recorder reusing the existing `RECORD_AUDIO` permission.
 * Captures 16 kHz mono PCM16 via [AudioRecord] (same proven source fallback chain as [NajeSttStreamClient]),
 * computes live RMS amplitude via [computePcm16Rms], and writes a clean temporary WAV file in `cacheDir`.
 */
class BotVoiceMemoRecorder(
    private val ctx: Context,
    private val scope: CoroutineScope,
    private val maxDurationMs: Long = BOT_VOICE_MEMO_MAX_DURATION_MS,
    private val onLevel: (Float) -> Unit = {},
    private val onElapsedMs: (Long) -> Unit = {},
    private val onFinished: (BotRecordedMemo) -> Unit = {},
    private val onError: (String) -> Unit = {},
) {
    private var recorder: AudioRecord? = null
    private var recordJob: Job? = null
    private val recording = AtomicBoolean(false)
    private val cancelled = AtomicBoolean(false)

    val isRecording: Boolean get() = recording.get()

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onError(bc("يرجى السماح بصلاحية الميكروفون أولاً.", "Please allow microphone permission first."))
            return false
        }
        if (!recording.compareAndSet(false, true)) return false
        cancelled.set(false)

        recordJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                BOT_VOICE_MEMO_SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            val bufBytes = maxOf(minBuf, 3200)
            var rec = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    BOT_VOICE_MEMO_SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufBytes,
                )
            }.getOrNull()
            if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { rec?.release() }
                rec = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        BOT_VOICE_MEMO_SAMPLE_RATE_HZ,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufBytes,
                    )
                }.getOrNull()
            }
            if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { rec?.release() }
                recording.set(false)
                scope.launch(Dispatchers.Main.immediate) {
                    onError(bc("تعذّر تشغيل الميكروفون. تأكد أنه غير مستخدم بتطبيق آخر.", "Could not start the microphone. Make sure no other app is using it."))
                }
                return@launch
            }

            recorder = rec
            val pcmOut = ByteArrayOutputStream(64 * 1024)
            val chunk = ByteArray(1600) // 50ms @ 16kHz PCM16 mono
            val startAt = System.currentTimeMillis()
            val maxPcmBytes = BOT_VOICE_MEMO_MAX_BYTES - 44

            try {
                rec.startRecording()
                while (isActive && recording.get()) {
                    val read = rec.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        if (pcmOut.size() + read <= maxPcmBytes) {
                            pcmOut.write(chunk, 0, read)
                        } else {
                            recording.set(false)
                            break
                        }
                        val rms = computePcm16Rms(chunk, read)
                        val elapsed = System.currentTimeMillis() - startAt
                        scope.launch(Dispatchers.Main.immediate) {
                            onLevel((rms * 4.5f).coerceIn(0.05f, 1f))
                            onElapsedMs(elapsed)
                        }
                        if (elapsed >= maxDurationMs) {
                            recording.set(false)
                            break
                        }
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (_: Exception) {
                cancelled.set(true)
                scope.launch(Dispatchers.Main.immediate) {
                    onError(bc("توقّف التسجيل بشكل غير متوقع.", "Recording stopped unexpectedly."))
                }
            } finally {
                runCatching { rec.stop() }
                runCatching { rec.release() }
                recorder = null
                recording.set(false)
            }

            if (cancelled.get()) return@launch
            val pcm = pcmOut.toByteArray()
            val durationMs = ((pcm.size.toLong() * 1000L) / (BOT_VOICE_MEMO_SAMPLE_RATE_HZ * 2L))
                .coerceAtLeast(System.currentTimeMillis() - startAt)
            val wav = encodePcm16ToWav(pcm, sampleRateHz = BOT_VOICE_MEMO_SAMPLE_RATE_HZ, channels = 1)
            val dir = File(ctx.cacheDir, "bot_voice_memos").apply { mkdirs() }
            val file = File(dir, "memo_${System.currentTimeMillis()}.wav")
            runCatching { file.writeBytes(wav) }
            scope.launch(Dispatchers.Main.immediate) {
                onLevel(0f)
                onFinished(BotRecordedMemo(file = file, bytes = wav, durationMs = durationMs))
            }
        }
        return true
    }

    fun stop() {
        recording.set(false)
    }

    fun cancel() {
        cancelled.set(true)
        recording.set(false)
        recordJob?.cancel()
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
    }
}

// ── 4. Sensitive Clipboard Helper ───────────────────────────────────────────

private fun copySensitiveCode(ctx: Context, label: String, value: String, toastAr: String, toastEn: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText(label, value).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
    }
    cm.setPrimaryClip(clip)
    Toast.makeText(ctx, bc(toastAr, toastEn), Toast.LENGTH_SHORT).show()
}

// ── 5. Navigation Tabs & Entry Banner ───────────────────────────────────────

enum class BotChannelsTab {
    TELEGRAM,
    NOTIFICATIONS,
    VOICE_MEMO;

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        TELEGRAM -> Loc.pick("تيليجرام", "Telegram", en)
        NOTIFICATIONS -> Loc.pick("ساعات الهدوء", "Quiet hours", en)
        VOICE_MEMO -> Loc.pick("مذكرة صوتية", "Voice memo", en)
    }

    fun icon(): ImageVector = when (this) {
        TELEGRAM -> Icons.Outlined.Send
        NOTIFICATIONS -> Icons.Outlined.Bedtime
        VOICE_MEMO -> Icons.Outlined.Mic
    }
}

/** Compact glass entry banner inside `BotBetaSheet` (hidden unless P09 flags are active). */
@Composable
fun BotChannelsEntryBanner(
    onOpen: (BotChannelsTab) -> Unit,
    preview: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val settings = remember(preview) { BotNotificationPrefs.load(ctx) }
    val qhActive = settings.quietHours.isActiveNow()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 6.dp)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen(BotChannelsTab.TELEGRAM) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.zinc100),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Send, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bc("القنوات والإشعارات والصوت", "Channels, quiet hours & voice"),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (qhActive) {
                        bc("تيليجرام · ساعات الهدوء نشطة الآن · مذكرة صوتية", "Telegram · Quiet hours active · Voice memo")
                    } else {
                        bc("ربط تيليجرام، ساعات الهدوء، ومذكرات صوتية للمساعد", "Link Telegram, quiet hours & assistant voice memos")
                    },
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
                modifier = Modifier.size(20.dp),
            )
        }

        // Quick-jump glass chips for all 3 P09 items
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (BotFeatureFlags.channelsEnabled || preview) {
                BotChannelQuickChip(
                    icon = Icons.Outlined.Send,
                    label = bc("ربط تيليجرام", "Link Telegram"),
                    onClick = { onOpen(BotChannelsTab.TELEGRAM) },
                )
            }
            if (BotFeatureFlags.smartNotificationsEnabled || preview) {
                BotChannelQuickChip(
                    icon = Icons.Outlined.Bedtime,
                    label = bc("ساعات الهدوء", "Quiet hours"),
                    badge = if (qhActive) bc("نشطة", "On") else null,
                    onClick = { onOpen(BotChannelsTab.NOTIFICATIONS) },
                )
            }
            if (BotFeatureFlags.voiceMemoEnabled || preview) {
                BotChannelQuickChip(
                    icon = Icons.Outlined.Mic,
                    label = bc("مذكرة صوتية", "Voice memo"),
                    onClick = { onOpen(BotChannelsTab.VOICE_MEMO) },
                )
            }
        }
    }
}

@Composable
private fun BotChannelQuickChip(
    icon: ImageVector,
    label: String,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(W.zinc100)
            .border(1.dp, W.line, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(14.dp))
        Text(label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        if (!badge.isNullOrBlank()) {
            Text(
                text = badge,
                color = W.emerald,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// ── 6. Main Channels, Quiet Hours & Voice Memo Sheet ────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotChannelsScreenSheet(
    preview: Boolean = false,
    botId: String? = null,
    initialTab: BotChannelsTab = BotChannelsTab.TELEGRAM,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    // Channels & Telegram state
    var channels by remember(preview) { mutableStateOf(if (preview) sampleBotChannels() else emptyList()) }
    var channelsLoading by remember(preview) { mutableStateOf(!preview) }
    var channelsComingSoon by remember { mutableStateOf<Pair<String, String>?>(null) }
    var channelsError by remember { mutableStateOf<BotArabicError?>(null) }
    var activeLinkCode by remember(preview) { mutableStateOf(if (preview) sampleBotIdentityLinkCode() else null) }
    var telegramBusy by remember { mutableStateOf(false) }
    var codeBusy by remember { mutableStateOf(false) }
    var telegramStatusBanner by remember { mutableStateOf<String?>(null) }
    var showTelegramForm by remember(preview) { mutableStateOf(preview) }

    // Notification settings state
    var notifSettings by remember { mutableStateOf(BotNotificationPrefs.load(ctx)) }
    var notifSyncBusy by remember { mutableStateOf(false) }
    var notifStatusNote by remember { mutableStateOf<String?>(null) }
    var deferredItems by remember { mutableStateOf(BotNotificationPrefs.listDeferred(ctx)) }

    // Voice memo state
    var voiceResult by remember { mutableStateOf<BotVoiceMemoResult?>(null) }
    var voiceComingSoon by remember { mutableStateOf<Pair<String, String>?>(null) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var voiceUploading by remember { mutableStateOf(false) }
    // Idempotency guard: the clientMemoId of the last memo the server confirmed,
    // so re-sending the same recording can never execute (and bill) twice.
    var lastSentVoiceMemoId by remember { mutableStateOf<String?>(null) }

    fun refreshChannels() {
        if (preview) return
        scope.launch {
            channelsLoading = true
            channelsError = null
            when (val res = BotApi.listChannels(botId = botId)) {
                is BotApiResult.Success -> {
                    channelsComingSoon = null
                    channels = res.data
                    val tg = res.data.firstOrNull { it.channel == BotChannelKind.TELEGRAM }
                    if (tg == null || tg.status == BotChannelStatus.DISCONNECTED) {
                        showTelegramForm = true
                    }
                    if (tg?.identityVerified == true && activeLinkCode != null) {
                        activeLinkCode = activeLinkCode?.copy(linked = true)
                    }
                }
                is BotApiResult.ComingSoon -> {
                    channelsComingSoon = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    channelsError = res.error
                }
            }
            channelsLoading = false
        }
    }

    LaunchedEffect(preview, botId) {
        if (preview) return@LaunchedEffect
        refreshChannels()
        launch {
            when (val r = BotApi.getNotificationSettings()) {
                is BotApiResult.Success -> {
                    notifSettings = r.data
                    BotNotificationPrefs.save(ctx, r.data)
                }
                else -> Unit // Keep local SharedPreferences settings silently
            }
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
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sheet header
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bc("القنوات والصوت والإشعارات", "Channels, voice & notifications"),
                        color = Ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = bc("ربط تيليجرام، ساعات الهدوء، والمذكرات الصوتية", "Telegram linking, quiet hours & voice memos"),
                        color = W.muted,
                        fontSize = 12.sp,
                    )
                }
                IconButton(onClick = {
                    deferredItems = BotNotificationPrefs.listDeferred(ctx)
                    refreshChannels()
                }, modifier = Modifier.floatingCircle()) {
                    Icon(Icons.Outlined.Refresh, contentDescription = bc("تحديث", "Refresh"), tint = Ink)
                }
            }

            BotChannelsContent(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
                preview = preview,
                channels = channels,
                channelsLoading = channelsLoading,
                channelsComingSoon = channelsComingSoon,
                channelsError = channelsError,
                showTelegramForm = showTelegramForm,
                onToggleTelegramForm = { showTelegramForm = it },
                telegramBusy = telegramBusy,
                telegramStatusBanner = telegramStatusBanner,
                activeLinkCode = activeLinkCode,
                codeBusy = codeBusy,
                onSubmitTelegramToken = { rawToken, label ->
                    if (telegramBusy) return@BotChannelsContent
                    if (preview) {
                        val demoCh = BotChannelAccount(
                            id = "tg_demo_linked",
                            channel = BotChannelKind.TELEGRAM,
                            status = BotChannelStatus.AWAITING_IDENTITY,
                            botId = botId.orEmpty(),
                            botUsername = "@NajePersonalBot",
                            label = label,
                            identityVerified = false,
                        )
                        channels = listOf(demoCh)
                        activeLinkCode = sampleBotIdentityLinkCode()
                        telegramStatusBanner = bc("تم حفظ التوكن في الخزنة (معاينة). أرسل الكود لتأكيد هويتك.", "Token saved to Vault (preview). Send the code to verify your identity.")
                        showTelegramForm = false
                        return@BotChannelsContent
                    }
                    telegramBusy = true
                    channelsError = null
                    telegramStatusBanner = null
                    scope.launch {
                        val draft = BotTelegramLinkDraft(botToken = rawToken, botId = botId.orEmpty(), label = label)
                        when (val r = BotApi.linkTelegramBot(draft)) {
                            is BotApiResult.Success -> {
                                channelsComingSoon = null
                                channels = channels.filterNot { it.channel == BotChannelKind.TELEGRAM } + r.data.channel
                                if (r.data.linkCode != null) {
                                    activeLinkCode = r.data.linkCode
                                }
                                telegramStatusBanner = bc(r.data.messageAr, r.data.messageEn)
                                showTelegramForm = false
                            }
                            is BotApiResult.ComingSoon -> {
                                channelsComingSoon = r.messageAr to r.messageEn
                            }
                            is BotApiResult.Error -> {
                                channelsError = r.error
                            }
                        }
                        telegramBusy = false
                    }
                },
                onGenerateLinkCode = {
                    if (codeBusy) return@BotChannelsContent
                    if (preview) {
                        activeLinkCode = sampleBotIdentityLinkCode().copy(
                            code = "NAJE-${(1000..9999).random()}",
                            expiresAt = System.currentTimeMillis() + 600_000L,
                        )
                        return@BotChannelsContent
                    }
                    codeBusy = true
                    channelsError = null
                    scope.launch {
                        when (val r = BotApi.createChannelLinkCode(BotChannelKind.TELEGRAM, botId = botId)) {
                            is BotApiResult.Success -> {
                                channelsComingSoon = null
                                activeLinkCode = r.data
                            }
                            is BotApiResult.ComingSoon -> {
                                channelsComingSoon = r.messageAr to r.messageEn
                            }
                            is BotApiResult.Error -> {
                                channelsError = r.error
                            }
                        }
                        codeBusy = false
                    }
                },
                onCheckIdentityStatus = {
                    if (preview) telegramStatusBanner = bc("فحص الهوية من الخادم متاح بالجلسة الحقيقية، مو بالمعاينة.", "Server identity check runs in the live session, not preview.")
                    else refreshChannels()
                },
                onDisconnectTelegram = { ch ->
                    if (telegramBusy) return@BotChannelsContent
                    if (preview) {
                        channels = emptyList()
                        activeLinkCode = null
                        showTelegramForm = true
                        return@BotChannelsContent
                    }
                    telegramBusy = true
                    scope.launch {
                        when (val r = BotApi.disconnectChannel(BotChannelKind.TELEGRAM, channelId = ch.id, botId = botId)) {
                            is BotApiResult.Success -> {
                                channels = channels.filterNot { it.channel == BotChannelKind.TELEGRAM }
                                activeLinkCode = null
                                showTelegramForm = true
                                telegramStatusBanner = bc("تم فصل بوت تيليجرام وحذف الربط.", "Telegram bot disconnected.")
                            }
                            is BotApiResult.ComingSoon -> channelsComingSoon = r.messageAr to r.messageEn
                            is BotApiResult.Error -> channelsError = r.error
                        }
                        telegramBusy = false
                    }
                },
                notifSettings = notifSettings,
                notifSyncBusy = notifSyncBusy,
                notifStatusNote = notifStatusNote,
                deferredItems = deferredItems,
                onNotifSettingsChanged = { updated ->
                    notifSettings = updated
                    BotNotificationPrefs.save(ctx, updated)
                    notifStatusNote = null
                },
                onSyncNotifSettings = {
                    BotNotificationPrefs.save(ctx, notifSettings)
                    if (preview) {
                        notifStatusNote = bc("تم حفظ إعدادات الإشعارات وساعات الهدوء.", "Notification settings & quiet hours saved.")
                        return@BotChannelsContent
                    }
                    notifSyncBusy = true
                    scope.launch {
                        when (val r = BotApi.updateNotificationSettings(notifSettings)) {
                            is BotApiResult.Success -> {
                                notifSettings = r.data
                                BotNotificationPrefs.save(ctx, r.data)
                                notifStatusNote = bc("تم الحفظ والمزامنة مع السيرفر بنجاح.", "Saved and synced with server.")
                            }
                            is BotApiResult.ComingSoon -> {
                                notifStatusNote = bc(
                                    "تم الحفظ محلياً على جهازك — مزامنة السيرفر قريباً.",
                                    "Saved locally on your device — server sync is coming soon.",
                                )
                            }
                            is BotApiResult.Error -> {
                                notifStatusNote = bc(
                                    "تم الحفظ محلياً (${r.error.messageAr})",
                                    "Saved locally (${r.error.messageEn})",
                                )
                            }
                        }
                        notifSyncBusy = false
                    }
                },
                onClearDeferred = {
                    BotNotificationPrefs.clearDeferred(ctx)
                    deferredItems = emptyList()
                },
                voiceUploading = voiceUploading,
                voiceResult = voiceResult,
                voiceComingSoon = voiceComingSoon,
                voiceError = voiceError,
                onUploadVoiceMemo = { memo, wantAudioReply ->
                    if (voiceUploading) return@BotChannelsContent
                    if (memo.clientMemoId == lastSentVoiceMemoId && voiceResult?.isFailed() == false) return@BotChannelsContent
                    voiceError = null
                    voiceComingSoon = null
                    if (preview) {
                        voiceResult = BotVoiceMemoResult(
                            memoId = "vm_demo_1",
                            status = "completed",
                            transcript = bc("(معاينة) ذكّرني بكرا الساعة تسعة الصبح أراجع عرض السعر.", "(Preview) Remind me tomorrow at 9 AM to review the quote."),
                            replyText = bc("(معاينة) هيك بيرد المساعد على مذكرة صوتية — ما انجدول شي فعلياً.", "(Preview) This is how the assistant replies to a voice memo — nothing was actually scheduled."),
                            durationMs = memo.durationMs,
                        )
                        return@BotChannelsContent
                    }
                    voiceUploading = true
                    scope.launch {
                        when (val r = BotApi.uploadVoiceMemo(
                            audioBytes = memo.bytes,
                            durationMs = memo.durationMs,
                            botId = botId,
                            wantAudioReply = wantAudioReply,
                            clientMemoId = memo.clientMemoId,
                        )) {
                            is BotApiResult.Success -> {
                                voiceResult = r.data
                                lastSentVoiceMemoId = memo.clientMemoId
                                // Keep the local file when the server reports failure so the
                                // user can replay it and retry; drop it only on success.
                                if (!r.data.isFailed()) {
                                    runCatching { memo.file.delete() }
                                }
                            }
                            is BotApiResult.ComingSoon -> {
                                voiceComingSoon = r.messageAr to r.messageEn
                            }
                            is BotApiResult.Error -> {
                                voiceError = r.error.message(!Lang.rtl)
                            }
                        }
                        voiceUploading = false
                    }
                },
            )
        }
    }
}

/**
 * Pure Compose-testable content for [BotChannelsScreenSheet].
 * Splits Telegram linking (P09-02/05), Quiet Hours & Categories (P09-06), and Voice Memo upload (P09-07).
 */
@Composable
fun BotChannelsContent(
    activeTab: BotChannelsTab,
    onSelectTab: (BotChannelsTab) -> Unit,
    preview: Boolean = false,
    channels: List<BotChannelAccount> = emptyList(),
    channelsLoading: Boolean = false,
    channelsComingSoon: Pair<String, String>? = null,
    channelsError: BotArabicError? = null,
    showTelegramForm: Boolean = true,
    onToggleTelegramForm: (Boolean) -> Unit = {},
    telegramBusy: Boolean = false,
    telegramStatusBanner: String? = null,
    activeLinkCode: BotIdentityLinkCode? = null,
    codeBusy: Boolean = false,
    onSubmitTelegramToken: (token: String, label: String) -> Unit = { _, _ -> },
    onGenerateLinkCode: () -> Unit = {},
    onCheckIdentityStatus: () -> Unit = {},
    onDisconnectTelegram: (BotChannelAccount) -> Unit = {},
    notifSettings: BotNotificationSettings = BotNotificationSettings(),
    notifSyncBusy: Boolean = false,
    notifStatusNote: String? = null,
    deferredItems: List<BotDeferredNotification> = emptyList(),
    onNotifSettingsChanged: (BotNotificationSettings) -> Unit = {},
    onSyncNotifSettings: () -> Unit = {},
    onClearDeferred: () -> Unit = {},
    voiceUploading: Boolean = false,
    voiceResult: BotVoiceMemoResult? = null,
    voiceComingSoon: Pair<String, String>? = null,
    voiceError: String? = null,
    onUploadVoiceMemo: (BotRecordedMemo, wantAudioReply: Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Glass segmented tab bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(W.zinc100)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BotChannelsTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) NajeAccent.color else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .testTag("bot_channels_tab_${tab.name.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = tab.icon(),
                        contentDescription = null,
                        tint = if (selected) NajeAccent.onColor else W.icon,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = tab.label(!Lang.rtl),
                        color = if (selected) NajeAccent.onColor else W.icon,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        when (activeTab) {
            BotChannelsTab.TELEGRAM -> {
                BotTelegramSection(
                    channels = channels,
                    loading = channelsLoading,
                    comingSoon = channelsComingSoon,
                    error = channelsError,
                    showForm = showTelegramForm,
                    onToggleForm = onToggleTelegramForm,
                    busy = telegramBusy,
                    statusBanner = telegramStatusBanner,
                    activeLinkCode = activeLinkCode,
                    codeBusy = codeBusy,
                    onSubmitToken = onSubmitTelegramToken,
                    onGenerateLinkCode = onGenerateLinkCode,
                    onCheckIdentityStatus = onCheckIdentityStatus,
                    onDisconnect = onDisconnectTelegram,
                )
            }
            BotChannelsTab.NOTIFICATIONS -> {
                BotNotificationSettingsContent(
                    settings = notifSettings,
                    syncBusy = notifSyncBusy,
                    statusNote = notifStatusNote,
                    deferredItems = deferredItems,
                    onSettingsChanged = onNotifSettingsChanged,
                    onSaveAndSync = onSyncNotifSettings,
                    onClearDeferred = onClearDeferred,
                )
            }
            BotChannelsTab.VOICE_MEMO -> {
                BotVoiceMemoContent(
                    preview = preview,
                    uploading = voiceUploading,
                    result = voiceResult,
                    comingSoon = voiceComingSoon,
                    uploadError = voiceError,
                    onUpload = onUploadVoiceMemo,
                )
            }
        }
    }
}

// ── 7. Telegram Link + One-Time Code Section (P09-02, P09-05) ───────────────

@Composable
private fun BotTelegramSection(
    channels: List<BotChannelAccount>,
    loading: Boolean,
    comingSoon: Pair<String, String>?,
    error: BotArabicError?,
    showForm: Boolean,
    onToggleForm: (Boolean) -> Unit,
    busy: Boolean,
    statusBanner: String?,
    activeLinkCode: BotIdentityLinkCode?,
    codeBusy: Boolean,
    onSubmitToken: (token: String, label: String) -> Unit,
    onGenerateLinkCode: () -> Unit,
    onCheckIdentityStatus: () -> Unit,
    onDisconnect: (BotChannelAccount) -> Unit,
) {
    val telegram = channels.firstOrNull { it.channel == BotChannelKind.TELEGRAM }
    var confirmDisconnect by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        statusBanner?.takeIf { it.isNotBlank() }?.let { msg ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.16f else 0.10f))
                    .border(1.dp, W.emerald.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = W.emerald, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(msg, color = Ink, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
            }
        }

        error?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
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

        if (comingSoon != null) {
            BotComingSoonCard(messageAr = comingSoon.first, messageEn = comingSoon.second)
        }

        // Connected / Awaiting-Identity Telegram channel card
        if (telegram != null && telegram.status != BotChannelStatus.DISCONNECTED) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 18.dp, lift = 8.dp)
                    .padding(14.dp)
                    .testTag("bot_telegram_status_card"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(W.live.copy(alpha = if (IsDark) 0.18f else 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Send, contentDescription = null, tint = W.live, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = telegram.displayName(!Lang.rtl),
                            color = Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        val sub = when {
                            telegram.identityVerified && telegram.linkedHandle.isNotBlank() ->
                                bc("الحساب الموثّق: ${telegram.linkedHandle}", "Verified account: ${telegram.linkedHandle}")
                            telegram.identityVerified ->
                                bc("تم إثبات ملكية حسابك بنجاح", "Account ownership verified")
                            else ->
                                bc("أرسل كود الربط لمرة واحدة لإثبات هويتك", "Send the one-time code to verify your identity")
                        }
                        Text(sub, color = W.muted, fontSize = 12.sp)
                    }
                    val stColor = telegram.status.color()
                    Text(
                        text = telegram.status.label(!Lang.rtl),
                        color = stColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(stColor.copy(alpha = if (IsDark) 0.18f else 0.10f))
                            .border(1.dp, stColor.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onGenerateLinkCode,
                        enabled = !codeBusy,
                        modifier = Modifier.weight(1f).height(42.dp).testTag("bot_telegram_generate_code_btn"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                    ) {
                        if (codeBusy) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = W.inverse)
                        } else {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = bc(
                                    if (telegram.identityVerified) "توليد كود جديد" else "كود ربط الهوية",
                                    if (telegram.identityVerified) "New code" else "Identity code",
                                ),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onToggleForm(!showForm) },
                        modifier = Modifier.height(42.dp),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(bc("تحديث التوكن", "Update token"), color = Ink, fontSize = 12.sp)
                    }
                    IconButton(onClick = { confirmDisconnect = true }, enabled = !busy) {
                        Icon(Icons.Outlined.LinkOff, contentDescription = bc("فصل القناة", "Disconnect"), tint = W.rose)
                    }
                }
            }
        }

        // One-time identity code card (P09-05)
        activeLinkCode?.let { code ->
            BotIdentityLinkCodeCard(
                linkCode = code,
                busy = codeBusy,
                onRegenerate = onGenerateLinkCode,
                onCheckStatus = onCheckIdentityStatus,
            )
        }

        // Secure form for Telegram bot token (P09-02)
        if (showForm || telegram == null || telegram.status == BotChannelStatus.DISCONNECTED) {
            BotTelegramSecureLinkCard(
                busy = busy,
                isUpdatingExisting = telegram != null && telegram.status != BotChannelStatus.DISCONNECTED,
                onSubmit = onSubmitToken,
            )
        }

        // Other planned channels teaser (truthful "قريباً" status)
    }

    if (confirmDisconnect && telegram != null) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text(bc("فصل بوت تيليجرام؟", "Disconnect Telegram bot?")) },
            text = {
                Text(
                    bc(
                        "سيتوقف المساعد عن استقبال رسائل تيليجرام وسيتم حذف التوكن من الربط.",
                        "Your assistant will stop receiving Telegram messages and the link will be removed.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisconnect = false
                    onDisconnect(telegram)
                }) {
                    Text(bc("فصل", "Disconnect"), color = W.rose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) {
                    Text(bc("إلغاء", "Cancel"), color = Ink)
                }
            },
        )
    }
}

/**
 * FLAG_SECURE Telegram bot token entry card (P09-02).
 * Token stays strictly in ephemeral `remember` memory and is wiped on submit, cancel, or dispose.
 */
@Composable
fun BotTelegramSecureLinkCard(
    busy: Boolean = false,
    isUpdatingExisting: Boolean = false,
    onSubmit: (token: String, label: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Block screenshots & screen recordings while bot token form is on screen.
    BotWindowSecureEffect(active = true)

    // Ephemeral state ONLY (never rememberSaveable).
    var token by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var revealToken by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    fun wipeToken() {
        token = ""
        revealToken = false
    }

    DisposableEffect(Unit) {
        onDispose { wipeToken() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 8.dp)
            .border(1.dp, W.emerald.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("bot_telegram_secure_form"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = W.emerald, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bc(
                        if (isUpdatingExisting) "تحديث توكن تيليجرام بأمان" else "ربط بوت تيليجرام بنموذج آمن",
                        if (isUpdatingExisting) "Update Telegram token securely" else "Link Telegram bot via secure form",
                    ),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bc("حماية الشاشة مفعّلة · يُحفظ التوكن مشفّراً في الخزنة فقط", "Screen protection on · Token saved encrypted in Vault only"),
                    color = W.emerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Concise steps
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = bc("١. افتح @BotFather في تيليجرام وأنشئ بوتاً بأمر /newbot.", "1. Open @BotFather in Telegram and create a bot with /newbot."),
                color = Ink,
                fontSize = 12.sp,
            )
            Text(
                text = bc("٢. انسخ التوكن والصقه هنا — لن يظهر في المحادثة أو السجلات.", "2. Paste the token below — it is never stored in chat or logs."),
                color = Ink,
                fontSize = 12.sp,
            )
            Text(
                text = bc("٣. بعد الربط سيظهر كود لمرة واحدة لإثبات ملكية حسابك.", "3. After linking, send the one-time code to verify your identity."),
                color = W.muted,
                fontSize = 12.sp,
            )
        }

        OutlinedTextField(
            value = token,
            onValueChange = { next ->
                token = next.replace("\n", "").replace("\r", "").take(128)
                localError = null
            },
            label = { Text(bc("توكن بوت تيليجرام", "Telegram Bot Token")) },
            placeholder = { Text("123456789:AAH...", color = W.muted) },
            singleLine = true,
            visualTransformation = if (revealToken) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
            ),
            trailingIcon = {
                IconButton(onClick = { revealToken = !revealToken }) {
                    Icon(
                        imageVector = if (revealToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = bc("إظهار أو إخفاء التوكن", "Toggle token visibility"),
                        tint = W.muted,
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("bot_telegram_token_input"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                disabledContainerColor = W.groupedCard,
                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
            ),
        )

        OutlinedTextField(
            value = label,
            onValueChange = { label = it.take(48) },
            label = { Text(bc("اسم وصفي (اختياري)", "Label (optional)")) },
            placeholder = { Text(bc("مثلاً: مساعد عملي الشخصي", "e.g., My personal assistant"), color = W.muted) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                disabledContainerColor = W.groupedCard,
                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
            ),
        )

        localError?.let { err ->
            Text(err, color = W.rose, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }

        Button(
            onClick = {
                val v = validateTelegramBotToken(token)
                if (!v.valid) {
                    localError = Loc.pick(v.errorsAr.firstOrNull() ?: "", v.errorsEn.firstOrNull() ?: "").ifBlank { null }
                    return@Button
                }
                val cleanToken = token.trim()
                val cleanLabel = label.trim()
                wipeToken()
                onSubmit(cleanToken, cleanLabel)
            },
            enabled = !busy && token.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("bot_telegram_connect_btn"),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = W.inverse)
            } else {
                Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = bc("حفظ في الخزنة وربط تيليجرام", "Save to Vault & link Telegram"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/**
 * One-time identity linking code display (P09-05).
 * Protected with FLAG_SECURE + live expiry countdown + sensitive clipboard copy.
 */
@Composable
fun BotIdentityLinkCodeCard(
    linkCode: BotIdentityLinkCode,
    busy: Boolean = false,
    onRegenerate: () -> Unit = {},
    onCheckStatus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BotWindowSecureEffect(active = true)

    val ctx = LocalContext.current
    var nowMs by remember(linkCode.code, linkCode.expiresAt) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(linkCode.code, linkCode.expiresAt, linkCode.linked) {
        if (linkCode.linked) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            if (linkCode.isExpired(nowMs)) break
            delay(1000L)
        }
    }

    val remaining = linkCode.remainingSeconds(nowMs)
    val expired = !linkCode.linked && linkCode.isExpired(nowMs)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 8.dp)
            .border(
                1.dp,
                when {
                    linkCode.linked -> W.emerald.copy(alpha = 0.45f)
                    expired -> W.rose.copy(alpha = 0.35f)
                    else -> W.amber.copy(alpha = 0.45f)
                },
                RoundedCornerShape(18.dp),
            )
            .padding(14.dp)
            .testTag("bot_identity_code_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (linkCode.linked) Icons.Outlined.VerifiedUser else Icons.Outlined.QrCode2,
                contentDescription = null,
                tint = if (linkCode.linked) W.emerald else W.amber700,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bc("كود إثبات الهوية لمرة واحدة", "One-time identity link code"),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                val statusSub = when {
                    linkCode.linked -> bc("تم توثيق هويتك بنجاح", "Identity verified")
                    expired -> bc("انتهت صلاحية الكود — ولّد كوداً جديداً", "Code expired — generate a new one")
                    else -> bc(
                        "صالح لمدة ${formatVoiceDuration(remaining * 1000L)}",
                        "Expires in ${formatVoiceDuration(remaining * 1000L)}",
                    )
                }
                Text(statusSub, color = if (expired) W.rose else W.muted, fontSize = 12.sp)
            }
        }

        // Prominent one-time code box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(W.zinc100)
                .border(1.dp, W.line, RoundedCornerShape(14.dp))
                .padding(vertical = 14.dp, horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = linkCode.code,
                    color = if (expired) W.muted else Ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                    modifier = Modifier.testTag("bot_identity_code_value"),
                )
                if (linkCode.botUsername.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bc("أرسل: ${linkCode.telegramCommand} إلى ${linkCode.botUsername}", "Send: ${linkCode.telegramCommand} to ${linkCode.botUsername}"),
                        color = W.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Text(
            text = if (!Lang.rtl) {
                linkCode.instructionsEn.ifBlank {
                    "Send this one-time code to your Telegram bot to prove ownership. Messages from unlinked senders cannot run assistant tools."
                }
            } else {
                linkCode.instructionsAr.ifBlank {
                    "أرسل هذا الكود مرة واحدة لمساعدك في تيليجرام لإثبات ملكية الحساب. أي رسالة من حساب غير مربوط لن تشغّل أدوات المساعد."
                }
            },
            color = W.muted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    copySensitiveCode(
                        ctx = ctx,
                        label = "Naje Link Code",
                        value = linkCode.telegramCommand,
                        toastAr = "تم نسخ أمر الربط (${linkCode.code})",
                        toastEn = Loc.en("Link command copied (${linkCode.code})"),
                    )
                },
                enabled = !expired,
                modifier = Modifier.weight(1f).height(42.dp).testTag("bot_identity_copy_btn"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(bc("نسخ الكود", "Copy code"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = if (expired) onRegenerate else onCheckStatus,
                enabled = !busy,
                modifier = Modifier.weight(1f).height(42.dp),
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(
                    text = if (expired) bc("كود جديد", "New code") else bc("تحقق من الربط", "Check status"),
                    color = Ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

// ── 8. Notification Settings: Quiet Hours & Categories (P09-06) ─────────────

@Composable
fun BotNotificationSettingsContent(
    settings: BotNotificationSettings,
    syncBusy: Boolean = false,
    statusNote: String? = null,
    deferredItems: List<BotDeferredNotification> = emptyList(),
    onSettingsChanged: (BotNotificationSettings) -> Unit,
    onSaveAndSync: () -> Unit,
    onClearDeferred: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val qh = settings.quietHours
    val activeNow = qh.isActiveNow()

    Column(
        modifier = modifier.fillMaxWidth().testTag("bot_notification_settings"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quiet hours glass card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 18.dp, lift = 8.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(W.zinc100),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = bc("ساعات الهدوء", "Quiet hours"),
                            color = Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (activeNow) {
                            Text(
                                text = bc("نشطة الآن", "Active now"),
                                color = W.emerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.10f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = "${qh.rangeSummary(!Lang.rtl)} · ${qh.timezoneId}",
                        color = W.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = qh.enabled,
                    onCheckedChange = { enabled ->
                        onSettingsChanged(settings.copy(quietHours = qh.copy(enabled = enabled)))
                    },
                    modifier = Modifier.testTag("bot_quiet_hours_switch"),
                    colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color, checkedThumbColor = NajeAccent.onColor,
                        uncheckedTrackColor = W.zinc100, uncheckedBorderColor = W.line, uncheckedThumbColor = W.muted),
                )
            }

            if (qh.enabled) {
                // Start & End time steppers (30-min increments)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuietTimeStepper(
                        title = bc("البداية", "Start"),
                        valueLabel = qh.startLabel(!Lang.rtl),
                        onMinus = {
                            onSettingsChanged(
                                settings.copy(
                                    quietHours = qh.copy(
                                        startMinuteOfDay = BotQuietHoursConfig.normalizeMinute(qh.startMinuteOfDay - 30),
                                    ),
                                ),
                            )
                        },
                        onPlus = {
                            onSettingsChanged(
                                settings.copy(
                                    quietHours = qh.copy(
                                        startMinuteOfDay = BotQuietHoursConfig.normalizeMinute(qh.startMinuteOfDay + 30),
                                    ),
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    QuietTimeStepper(
                        title = bc("النهاية", "End"),
                        valueLabel = qh.endLabel(!Lang.rtl),
                        onMinus = {
                            onSettingsChanged(
                                settings.copy(
                                    quietHours = qh.copy(
                                        endMinuteOfDay = BotQuietHoursConfig.normalizeMinute(qh.endMinuteOfDay - 30),
                                    ),
                                ),
                            )
                        },
                        onPlus = {
                            onSettingsChanged(
                                settings.copy(
                                    quietHours = qh.copy(
                                        endMinuteOfDay = BotQuietHoursConfig.normalizeMinute(qh.endMinuteOfDay + 30),
                                    ),
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Quick presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val presets = listOf(
                        Triple(bc("ليلي 11م–8ص", "Night 11PM–8AM"), 23 * 60, 8 * 60),
                        Triple(bc("نوم 10م–7ص", "Sleep 10PM–7AM"), 22 * 60, 7 * 60),
                        Triple(bc("تركيز 9ص–12ظ", "Focus 9AM–12PM"), 9 * 60, 12 * 60),
                    )
                    presets.forEach { (lbl, sMin, eMin) ->
                        val selected = qh.startMinuteOfDay == sMin && qh.endMinuteOfDay == eMin
                        Text(
                            text = lbl,
                            color = if (selected) W.inverse else Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) W.ink else W.zinc100)
                                .clickable {
                                    onSettingsChanged(
                                        settings.copy(
                                            quietHours = qh.copy(startMinuteOfDay = sMin, endMinuteOfDay = eMin),
                                        ),
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                NajeDivider()

                BotNotifToggleRow(
                    title = bc("تجاوز الهدوء للموافقات العاجلة", "Allow urgent approvals to bypass"),
                    subtitle = bc("بطاقات الموافقة وطلبات المساعدة العاجلة تصلك فوراً", "Approvals & urgent handoffs still notify immediately"),
                    checked = qh.allowUrgentBypass,
                    onCheckedChange = {
                        onSettingsChanged(settings.copy(quietHours = qh.copy(allowUrgentBypass = it)))
                    },
                )
                BotNotifToggleRow(
                    title = bc("تأجيل الإشعارات غير المستعجلة", "Defer non-urgent alerts"),
                    subtitle = bc("حفظها في قائمة المؤجّلة بدل إزعاجك أثناء الهدوء", "Hold non-urgent alerts quietly instead of buzzing"),
                    checked = qh.deferNonUrgent,
                    onCheckedChange = {
                        onSettingsChanged(settings.copy(quietHours = qh.copy(deferNonUrgent = it)))
                    },
                )
                BotNotifToggleRow(
                    title = bc("تجميع الإشعارات المتشابهة", "Group similar notifications"),
                    subtitle = bc("جمع تنبيهات الروتينات والمهام المتكررة في بطاقة واحدة", "Bundle repeated routine and task updates"),
                    checked = settings.groupSimilar,
                    onCheckedChange = {
                        onSettingsChanged(settings.copy(groupSimilar = it))
                    },
                )
            }
        }

        // Categories glass card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 18.dp, lift = 8.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = bc("فئات إشعارات مساعدك", "Assistant notification categories"),
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = bc("اختر التنبيهات التي تريد استلامها لكل نوع نشاط.", "Choose which assistant activity types can notify you."),
                color = W.muted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(4.dp))
            BotNotificationCategory.entries.forEachIndexed { idx, cat ->
                if (idx > 0) NajeDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .testTag("bot_notif_category_${cat.wire}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(W.zinc100),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(cat.icon(), contentDescription = null, tint = Ink, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(cat.title(!Lang.rtl), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (cat.isUrgentByDefault) {
                                Text(
                                    text = bc("عاجل", "Urgent"),
                                    color = W.amber700,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(W.amber.copy(alpha = if (IsDark) 0.18f else 0.12f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(cat.subtitle(!Lang.rtl), color = W.muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.isCategoryEnabled(cat),
                        onCheckedChange = { onSettingsChanged(settings.withCategory(cat, it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color, checkedThumbColor = NajeAccent.onColor,
                            uncheckedTrackColor = W.zinc100, uncheckedBorderColor = W.line, uncheckedThumbColor = W.muted),
                    )
                }
            }
        }

        // Deferred quiet-hours queue (if any alerts were deferred while quiet hours were active)
        if (deferredItems.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 16.dp, lift = 4.dp)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.NotificationsPaused, contentDescription = null, tint = W.muted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = bc("إشعارات مؤجّلة أثناء الهدوء (${deferredItems.size})", "Deferred during quiet hours (${deferredItems.size})"),
                        color = Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClearDeferred, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text(bc("مسح", "Clear"), color = W.muted, fontSize = 12.sp)
                    }
                }
                deferredItems.take(5).forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(W.zinc100)
                            .padding(8.dp),
                    ) {
                        Text(item.title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (item.body.isNotBlank()) {
                            Text(item.body, color = W.muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        statusNote?.takeIf { it.isNotBlank() }?.let { note ->
            Text(
                text = note,
                color = W.emerald,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Button(
            onClick = onSaveAndSync,
            enabled = !syncBusy,
            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("bot_notif_save_btn"),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
        ) {
            if (syncBusy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = W.inverse)
            } else {
                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(bc("حفظ ومزامنة الإعدادات", "Save & sync settings"), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun QuietTimeStepper(
    title: String,
    valueLabel: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(W.zinc100)
            .border(1.dp, W.line, RoundedCornerShape(14.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Bar)
                    .border(1.dp, W.line, CircleShape)
                    .clickable(onClick = onMinus),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = bc("تقليل 30 دقيقة", "Minus 30 min"), tint = Ink, modifier = Modifier.size(15.dp))
            }
            Text(
                text = valueLabel,
                color = Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Bar)
                    .border(1.dp, W.line, CircleShape)
                    .clickable(onClick = onPlus),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = bc("زيادة 30 دقيقة", "Plus 30 min"), tint = Ink, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun BotNotifToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = W.muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color, checkedThumbColor = NajeAccent.onColor,
                uncheckedTrackColor = W.zinc100, uncheckedBorderColor = W.line, uncheckedThumbColor = W.muted),)
    }
}

// ── 9. Voice Memo Record → Upload to Bot Section (P09-07) ───────────────────

@Composable
fun BotVoiceMemoContent(
    preview: Boolean = false,
    uploading: Boolean = false,
    result: BotVoiceMemoResult? = null,
    comingSoon: Pair<String, String>? = null,
    uploadError: String? = null,
    onUpload: (BotRecordedMemo, wantAudioReply: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasMicPermission by remember {
        mutableStateOf(
            preview || ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var liveLevels by remember { mutableStateOf(List(20) { 0.12f }) }
    var recordedMemo by remember { mutableStateOf<BotRecordedMemo?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }
    var wantAudioReply by remember { mutableStateOf(true) }
    var playingLocal by remember { mutableStateOf(false) }
    var playingReplyAudio by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        playingLocal = false
        playingReplyAudio = false
    }

    val recorder = remember(ctx) {
        BotVoiceMemoRecorder(
            ctx = ctx,
            scope = scope,
            onLevel = { lvl -> liveLevels = liveLevels.drop(1) + lvl },
            onElapsedMs = { ms -> elapsedMs = ms },
            onFinished = { memo ->
                isRecording = false
                recordedMemo = memo
                elapsedMs = memo.durationMs
            },
            onError = { err ->
                isRecording = false
                localError = err
            },
        )
    }

    // Reuses the existing RECORD_AUDIO permission already declared in AndroidManifest.xml (no new permissions).
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
        if (granted) {
            localError = null
            stopPlayback()
            recordedMemo?.file?.delete()
            recordedMemo = null
            elapsedMs = 0L
            isRecording = recorder.start()
        } else {
            localError = bc("صلاحية الميكروفون مطلوبة لتسجيل مذكرة صوتية.", "Microphone permission is required to record a voice memo.")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            stopPlayback()
            runCatching { recordedMemo?.file?.delete() }
        }
    }

    // Once the server confirms a memo, drop the local copy so «Send to bot» can no
    // longer re-submit the same recording (which would execute and bill twice).
    // A failed result keeps the recording so the user can replay it and retry.
    LaunchedEffect(result?.memoId) {
        val confirmed = result
        if (confirmed != null && !confirmed.isFailed() && recordedMemo != null) {
            stopPlayback()
            runCatching { recordedMemo?.file?.delete() }
            recordedMemo = null
        }
    }

    fun startRecording() {
        localError = null
        stopPlayback()
        if (preview) {
            val fakePcm = ByteArray(BOT_VOICE_MEMO_SAMPLE_RATE_HZ * 2 * 3) // 3s silence demo WAV
            val wav = encodePcm16ToWav(fakePcm)
            val f = File(ctx.cacheDir, "preview_voice_memo.wav").apply { runCatching { writeBytes(wav) } }
            recordedMemo = BotRecordedMemo(file = f, bytes = wav, durationMs = 3_000L)
            elapsedMs = 3_000L
            return
        }
        if (!hasMicPermission) {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        recordedMemo?.file?.delete()
        recordedMemo = null
        elapsedMs = 0L
        liveLevels = List(20) { 0.12f }
        isRecording = recorder.start()
    }

    fun toggleLocalPreview(file: File) {
        if (playingLocal) {
            stopPlayback()
            return
        }
        stopPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    playingLocal = false
                    runCatching { release() }
                    mediaPlayer = null
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            playingLocal = true
        }.onFailure {
            localError = bc("تعذّر تشغيل المعاينة الصوتية.", "Could not play audio preview.")
        }
    }

    fun toggleReplyAudio(url: String) {
        if (playingReplyAudio) {
            stopPlayback()
            return
        }
        stopPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(url)
                setOnPreparedListener { it.start() }
                setOnCompletionListener {
                    playingReplyAudio = false
                    runCatching { release() }
                    mediaPlayer = null
                }
                setOnErrorListener { _, _, _ ->
                    playingReplyAudio = false
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
            playingReplyAudio = true
        }.onFailure {
            localError = bc("تعذّر تشغيل الرد الصوتي.", "Could not play spoken reply.")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth().testTag("bot_voice_memo_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Recorder glass card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .najeGlass(radius = 18.dp, lift = 8.dp)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = bc("سجّل مذكرة صوتية لمساعدك", "Record a voice memo for Assistant"),
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = bc(
                    "سيتفرّغ صوتك تلقائياً ويُنفّذ الأمر فوراً، مع خيار الرد الصوتي.",
                    "Your voice is transcribed and executed automatically, with an optional spoken reply.",
                ),
                color = W.muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
            )

            // Live waveform visualizer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.zinc100)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                liveLevels.forEach { lvl ->
                    val frac = if (isRecording) lvl.coerceIn(0.12f, 1f) else if (recordedMemo != null) 0.35f else 0.14f
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight(frac)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                when {
                                    isRecording -> W.rose
                                    recordedMemo != null -> W.live
                                    else -> W.muted.copy(alpha = 0.45f)
                                },
                            ),
                    )
                }
            }

            // Timer
            Text(
                text = "${formatVoiceDuration(elapsedMs)} / ${formatVoiceDuration(BOT_VOICE_MEMO_MAX_DURATION_MS)}",
                color = if (isRecording) W.rose else Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.testTag("bot_voice_memo_timer"),
            )

            // Record / Stop primary circular control
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(if (isRecording) W.rose else W.ink)
                    .clickable(enabled = !uploading) {
                        if (isRecording) recorder.stop() else startRecording()
                    }
                    .testTag("bot_voice_memo_record_btn"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                    contentDescription = bc(
                        if (isRecording) "إيقاف التسجيل" else "بدء التسجيل",
                        if (isRecording) "Stop recording" else "Start recording",
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }

            Text(
                text = when {
                    isRecording -> bc("جاري التسجيل… اضغط للإيقاف", "Recording… tap to stop")
                    recordedMemo != null -> bc("التسجيل جاهز للمعاينة أو الإرسال للمساعد", "Recording ready to preview or send")
                    !hasMicPermission -> bc("سيطلب التطبيق استخدام الميكروفون عند البدء", "Will ask for microphone access when you start")
                    else -> bc("اضغط لبدء تسجيل مذكرة صوتية", "Tap to start recording a voice memo")
                },
                color = W.muted,
                fontSize = 12.sp,
            )

            // Optional spoken TTS reply toggle (P09-07)
            BotNotifToggleRow(
                title = bc("اطلب رداً صوتياً من المساعد", "Request a spoken reply"),
                subtitle = bc("قراءة رد المساعد بصوت بشري طبيعي عند توفره", "Play back the assistant's reply with natural voice when available"),
                checked = wantAudioReply,
                onCheckedChange = { wantAudioReply = it },
            )

            // Recorded memo preview + Discard + Send row
            recordedMemo?.let { memo ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { toggleLocalPreview(memo.file) },
                        enabled = !uploading && !isRecording,
                        modifier = Modifier.height(44.dp),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(
                            imageVector = if (playingLocal) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            tint = Ink,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(bc(if (playingLocal) "إيقاف" else "استماع", if (playingLocal) "Stop" else "Play"), color = Ink, fontSize = 12.sp)
                    }
                    IconButton(
                        onClick = {
                            stopPlayback()
                            runCatching { memo.file.delete() }
                            recordedMemo = null
                            elapsedMs = 0L
                            localError = null
                        },
                        enabled = !uploading,
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = bc("حذف التسجيل", "Discard"), tint = W.rose)
                    }
                    Button(
                        onClick = {
                            stopPlayback()
                            val v = validateBotVoiceMemo(memo.bytes.size, memo.durationMs)
                            if (!v.valid) {
                                localError = Loc.pick(v.errorsAr.firstOrNull() ?: "", v.errorsEn.firstOrNull() ?: "").ifBlank { null }
                                return@Button
                            }
                            onUpload(memo, wantAudioReply)
                        },
                        enabled = !uploading && !isRecording,
                        modifier = Modifier.weight(1f).height(44.dp).testTag("bot_voice_memo_upload_btn"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                    ) {
                        if (uploading) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = W.inverse)
                            Spacer(Modifier.width(6.dp))
                            Text(bc("جاري الرفع…", "Uploading…"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(bc("إرسال للمساعد", "Send to assistant"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Error banner
        val errText = localError ?: uploadError
        errText?.takeIf { it.isNotBlank() }?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(err, color = Ink, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
            }
        }

        // Coming soon fallback when endpoint is not mounted
        if (comingSoon != null) {
            BotComingSoonCard(messageAr = comingSoon.first, messageEn = comingSoon.second)
        }

        // Transcription + Bot Reply card
        result?.let { res ->
            val failed = res.isFailed()
            val accent = if (failed) W.rose else W.emerald
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 18.dp, lift = 8.dp)
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(14.dp)
                    .testTag("bot_voice_memo_result_card"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (failed) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (failed) bc("تعذّر تنفيذ المذكرة", "Voice memo failed")
                        else bc("وصلت المذكرة الصوتية للمساعد", "Voice memo received by assistant"),
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (res.transcript.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                            .padding(10.dp),
                    ) {
                        Text(bc("التفريغ الصوتي", "Transcript"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(3.dp))
                        Text(res.transcript, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
                if (res.replyText.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(W.emerald.copy(alpha = if (IsDark) 0.14f else 0.08f))
                            .padding(10.dp),
                    ) {
                        Text(bc("رد مساعدك", "Assistant reply"), color = W.emerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(3.dp))
                        Text(res.replyText, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
                if (res.replyAudioUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { toggleReplyAudio(res.replyAudioUrl) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = if (playingReplyAudio) Icons.Outlined.Stop else Icons.Outlined.VolumeUp,
                            contentDescription = null,
                            tint = Ink,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = bc(if (playingReplyAudio) "إيقاف الرد الصوتي" else "تشغيل الرد الصوتي", if (playingReplyAudio) Loc.en("Stop spoken reply") else Loc.en("Play spoken reply")),
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
