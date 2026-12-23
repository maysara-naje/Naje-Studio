package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

/*
 * D6 + D8 + D10 (Refs #85): unified flat «إعدادات المساعد» (spaceship settings).
 *
 * Opened by tapping the spaceship / the ⋮ «إعدادات المساعد» entry instead of
 * the profile editor; the editor stays reachable inside for name/avatar/colour.
 * Existing screens are reused as destinations (channels, connectors, vault,
 * routines, memory, appearance, privacy) — their logic is not duplicated and
 * their old entries stay, except the general app-settings Telegram card (D10),
 * which now redirects here. Telegram messages go to the user's assistant with
 * its name, persona, memory and tools (server behaviour; no endpoint invented).
 *
 * Server gaps (documented, never faked):
 * - Proactive toggles talk to GET/PUT/PATCH /api/bots/:id/proactive (naje-qv
 *   #118); a missing route degrades to a disabled «قريباً» note.
 * - Computer-spec pricing has no client-side source (BotUsage/plans carry no
 *   per-minute spec rate), so the rate is only ever displayed when the server
 *   passes it in (propose card / caller). Applying a spec change likewise
 *   needs the server endpoint from naje-qv B8; until then confirm reports the
 *   chosen spec through [AssistantSettingsScreen]'s callback and the UI says
 *   saving is not live yet instead of pretending it saved.
 */

private fun a(ar: String, en: String): String = Loc.pick(ar, en)

/** Gold is reserved for selected states only (flat theme rule). */
internal val AssistantSettingsGold = Color(0xFFC9A227)

// ── Proactive toggles (D6) ───────────────────────────────────────────────────

/**
 * Proactive assistant messages: morning briefing (08:00), evening wrap-up and
 * updates. Wire keys mirror the naje-qv #118 contract; the parser also accepts
 * the snake_case / nested spellings so a server rename does not break the UI.
 */
data class AssistantProactiveSettings(
    val morningEnabled: Boolean = false,
    val morningTime: String = "08:00",
    val eveningEnabled: Boolean = false,
    val eveningTime: String = "20:00",
    val updatesEnabled: Boolean = false,
) {
    fun withMorning(on: Boolean): AssistantProactiveSettings = copy(morningEnabled = on)
    fun withEvening(on: Boolean): AssistantProactiveSettings = copy(eveningEnabled = on)
    fun withUpdates(on: Boolean): AssistantProactiveSettings = copy(updatesEnabled = on)
}

internal fun normalizeProactiveTime(raw: String?, fallback: String): String {
    val parts = raw?.trim()?.split(":") ?: return fallback
    if (parts.size != 2) return fallback
    val h = parts[0].toIntOrNull() ?: return fallback
    val m = parts[1].toIntOrNull() ?: return fallback
    if (h !in 0..23 || m !in 0..59) return fallback
    return String.format(Locale.US, "%02d:%02d", h, m)
}

private fun JSONObject.proBool(vararg keys: String): Boolean? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        when (val v = opt(k)) {
            is Boolean -> return v
            is Number -> return v.toInt() != 0
            is String -> when (v.trim().lowercase(Locale.US)) {
                "true", "on", "1", "yes" -> return true
                "false", "off", "0", "no" -> return false
            }
            is JSONObject -> v.proBool("enabled", "on")?.let { return it }
        }
    }
    return null
}

private fun JSONObject.proStr(vararg keys: String): String {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = opt(k)
        if (v is JSONObject) {
            val inner = v.proStr("time", "at", "hour")
            if (inner.isNotBlank()) return inner
        } else {
            val s = optString(k).trim()
            if (s.isNotEmpty() && !s.equals("null", ignoreCase = true)) return s
        }
    }
    return ""
}

/** Parses GET /api/bots/:id/proactive (bare, or wrapped in proactive/settings/data). */
fun parseAssistantProactiveSettings(
    json: JSONObject,
    fallback: AssistantProactiveSettings = AssistantProactiveSettings(),
): AssistantProactiveSettings {
    val src = json.optJSONObject("proactive")
        ?: json.optJSONObject("settings")
        ?: json.optJSONObject("data")
        ?: json
    return AssistantProactiveSettings(
        morningEnabled = src.proBool("morningEnabled", "morning_enabled", "morning") ?: fallback.morningEnabled,
        morningTime = normalizeProactiveTime(
            src.proStr("morningTime", "morning_time", "morningAt", "morning").ifBlank { null },
            fallback.morningTime,
        ),
        eveningEnabled = src.proBool("eveningEnabled", "evening_enabled", "evening") ?: fallback.eveningEnabled,
        eveningTime = normalizeProactiveTime(
            src.proStr("eveningTime", "evening_time", "eveningAt", "evening").ifBlank { null },
            fallback.eveningTime,
        ),
        updatesEnabled = src.proBool("updatesEnabled", "updates_enabled", "updates") ?: fallback.updatesEnabled,
    )
}

/** Full PUT body for /api/bots/:id/proactive. */
fun buildAssistantProactivePayload(settings: AssistantProactiveSettings): JSONObject = JSONObject()
    .put("morningEnabled", settings.morningEnabled)
    .put("morningTime", normalizeProactiveTime(settings.morningTime, "08:00"))
    .put("eveningEnabled", settings.eveningEnabled)
    .put("eveningTime", normalizeProactiveTime(settings.eveningTime, "20:00"))
    .put("updatesEnabled", settings.updatesEnabled)

/** PATCH body carrying only the fields that changed between [before] and [after]. */
fun buildAssistantProactivePatch(
    before: AssistantProactiveSettings,
    after: AssistantProactiveSettings,
): JSONObject {
    val body = JSONObject()
    if (before.morningEnabled != after.morningEnabled) body.put("morningEnabled", after.morningEnabled)
    if (before.morningTime != after.morningTime) {
        body.put("morningTime", normalizeProactiveTime(after.morningTime, "08:00"))
    }
    if (before.eveningEnabled != after.eveningEnabled) body.put("eveningEnabled", after.eveningEnabled)
    if (before.eveningTime != after.eveningTime) {
        body.put("eveningTime", normalizeProactiveTime(after.eveningTime, "20:00"))
    }
    if (before.updatesEnabled != after.updatesEnabled) body.put("updatesEnabled", after.updatesEnabled)
    return body
}

// ── Computer spec (D8) ───────────────────────────────────────────────────────

/** Assistant computer size. Options/defaults are the D8 spec, nothing else. */
data class AssistantComputerSpec(
    val vCpu: Int = DEFAULT_VCPU,
    val ramGiB: Int = DEFAULT_RAM_GIB,
    val storageGiB: Int = DEFAULT_STORAGE_GIB,
) {
    /** Snaps every axis to the nearest allowed option (ties go to the smaller). */
    fun normalized(): AssistantComputerSpec = AssistantComputerSpec(
        vCpu = snapToOption(vCpu, VCPU_OPTIONS),
        ramGiB = snapToOption(ramGiB, RAM_OPTIONS_GIB),
        storageGiB = snapToOption(storageGiB, STORAGE_OPTIONS_GIB),
    )

    fun summary(en: Boolean = !Lang.rtl): String =
        Loc.pick("$vCpu vCPU · ذاكرة $ramGiB GiB · تخزين $storageGiB GiB", "$vCpu vCPU · $ramGiB GiB RAM · $storageGiB GiB storage", en)

    companion object {
        val VCPU_OPTIONS = listOf(2, 4, 8)
        val RAM_OPTIONS_GIB = listOf(4, 8, 16)
        val STORAGE_OPTIONS_GIB = listOf(5, 20, 50)
        const val DEFAULT_VCPU = 2
        const val DEFAULT_RAM_GIB = 4
        const val DEFAULT_STORAGE_GIB = 20
        val DEFAULT = AssistantComputerSpec()
    }
}

internal fun snapToOption(value: Int, options: List<Int>): Int =
    options.minWithOrNull(compareBy({ kotlin.math.abs(it - value) }, { it })) ?: value

/**
 * D8 plan gate: computer settings are unlocked on every paid plan and locked
 * (upgrade CTA) on Naje Free. Plan truth is [UserTier.rank]
 * (users/{uid}.highestPurchasedTier): 0 = no purchased tier = Free,
 * 1..4 = Lite/Core/Pro/Ultra. Admins are unlocked. Unknown tier state is
 * treated as Free until [UserTier.load] answers, so the lock never flashes
 * open for a free user; the server still enforces the real gate.
 */
fun isPaidPlanForComputer(rank: Int, isAdmin: Boolean): Boolean = isAdmin || rank >= 1

fun computerSpecLocked(rank: Int, isAdmin: Boolean): Boolean = !isPaidPlanForComputer(rank, isAdmin)

/**
 * Live per-minute rate label. There is no client-side pricing source for
 * computer specs, so a null/invalid rate is shown as server-computed rather
 * than inventing a number.
 */
fun formatComputerRate(pointsPerMinute: Double?, en: Boolean = !Lang.rtl): String {
    val rate = pointsPerMinute?.takeIf { it.isFinite() && it > 0.0 }
        ?: return Loc.pick("السعر يُحسب من الخادم", "Rate calculated by the server", en)
    val shown = if (rate == rate.toLong().toDouble()) {
        rate.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
    }
    return Loc.pick("$shown نقطة/دقيقة", "$shown points/min", en)
}

private fun JSONObject.specInt(vararg keys: String): Int? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        when (val v = opt(k)) {
            is Number -> return v.toInt()
            is String -> v.trim().toIntOrNull()?.let { return it }
        }
    }
    return null
}

private fun JSONObject.specDouble(vararg keys: String): Double? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        when (val v = opt(k)) {
            is Number -> return v.toDouble()
            is String -> v.trim().toDoubleOrNull()?.let { return it }
        }
    }
    return null
}

/** Parses a spec object ({vCpu, ramGiB, storageGiB} plus snake_case twins). */
fun parseAssistantComputerSpec(json: JSONObject?): AssistantComputerSpec? {
    if (json == null) return null
    val vCpu = json.specInt("vCpu", "vcpu", "v_cpu", "cpu", "cpus")
    val ram = json.specInt("ramGiB", "ram_gib", "ramGb", "ram_gb", "ram", "memoryGiB", "memory_gib")
    val storage = json.specInt("storageGiB", "storage_gib", "storageGb", "storage_gb", "storage", "diskGiB", "disk_gib")
    if (vCpu == null && ram == null && storage == null) return null
    return AssistantComputerSpec(
        vCpu = vCpu ?: AssistantComputerSpec.DEFAULT_VCPU,
        ramGiB = ram ?: AssistantComputerSpec.DEFAULT_RAM_GIB,
        storageGiB = storage ?: AssistantComputerSpec.DEFAULT_STORAGE_GIB,
    ).normalized()
}

/**
 * `propose_computer_spec_change` confirmation card data: current spec →
 * proposed spec + the new per-minute rate (server-supplied; may be absent).
 * Nothing is applied until the user confirms.
 */
data class ProposeComputerSpecChange(
    val current: AssistantComputerSpec,
    val proposed: AssistantComputerSpec,
    val currentRatePointsPerMinute: Double? = null,
    val proposedRatePointsPerMinute: Double? = null,
) {
    val isNoOp: Boolean get() = current.normalized() == proposed.normalized()
}

/**
 * Parses the card payload without inventing an endpoint: accepts the tool
 * name under type/tool/name, specs under current/proposed (or from/to, or a
 * flat proposed spec), and rates under the usual spellings. Returns null when
 * the payload is not this card or carries no proposed spec.
 */
fun parseProposeComputerSpecChange(json: JSONObject): ProposeComputerSpecChange? {
    val kind = listOf("type", "tool", "name", "kind")
        .firstNotNullOfOrNull { k -> json.optString(k).trim().takeIf { it.isNotEmpty() } }
    if (kind != null && kind != "propose_computer_spec_change") return null
    val args = json.optJSONObject("args") ?: json.optJSONObject("input") ?: json.optJSONObject("data") ?: json
    val proposed = parseAssistantComputerSpec(
        args.optJSONObject("proposed") ?: args.optJSONObject("to") ?: args.optJSONObject("spec") ?: args,
    ) ?: return null
    val current = parseAssistantComputerSpec(args.optJSONObject("current") ?: args.optJSONObject("from"))
        ?: AssistantComputerSpec.DEFAULT
    return ProposeComputerSpecChange(
        current = current,
        proposed = proposed,
        currentRatePointsPerMinute = args.specDouble(
            "currentRatePointsPerMinute", "current_rate_points_per_minute", "currentRate", "current_rate",
        ),
        proposedRatePointsPerMinute = args.specDouble(
            "proposedRatePointsPerMinute", "proposed_rate_points_per_minute",
            "ratePointsPerMinute", "rate_points_per_minute", "pointsPerMinute", "points_per_minute",
            "rate", "newRate", "new_rate",
        ),
    )
}

/** Confirm applies the proposed spec; cancel (or a no-op) keeps the current one. */
fun resolveComputerSpecChange(
    change: ProposeComputerSpecChange,
    confirmed: Boolean,
): AssistantComputerSpec = if (confirmed) change.proposed.normalized() else change.current.normalized()

// ── Telegram entry decision (D10) ────────────────────────────────────────────

enum class TelegramEntrySurface { ASSISTANT_CHANNELS, GENERAL_APP_SETTINGS, IN_CHAT_CARD }

enum class TelegramEntryDecision { SHOW_LINK_FLOW, REDIRECT_TO_ASSISTANT_CHANNELS, KEEP_AS_IS }

/**
 * D10: Telegram linking lives inside Assistant Channels only. The general
 * app-settings entry redirects there (already-linked users keep working —
 * the same link card/flow is reused, nothing is unlinked). In-chat cards are
 * not settings entries and stay as they are.
 */
fun telegramEntryDecision(surface: TelegramEntrySurface): TelegramEntryDecision = when (surface) {
    TelegramEntrySurface.ASSISTANT_CHANNELS -> TelegramEntryDecision.SHOW_LINK_FLOW
    TelegramEntrySurface.GENERAL_APP_SETTINGS -> TelegramEntryDecision.REDIRECT_TO_ASSISTANT_CHANNELS
    TelegramEntrySurface.IN_CHAT_CARD -> TelegramEntryDecision.KEEP_AS_IS
}

/** Telegram status line for the channels row, from the channels list. */
fun telegramStatusLabel(channels: List<BotChannelAccount>?, en: Boolean = !Lang.rtl): String {
    if (channels == null) return Loc.pick("تيليجرام", "Telegram", en)
    val telegram = channels.firstOrNull { it.channel == BotChannelKind.TELEGRAM }
    return when {
        telegram == null || telegram.status == BotChannelStatus.DISCONNECTED ->
            Loc.pick("تيليجرام · غير مرتبط", "Telegram · not linked", en)
        telegram.identityVerified ->
            Loc.pick("تيليجرام · مرتبط", "Telegram · linked", en)
        else -> Loc.pick("تيليجرام · بانتظار التأكيد", "Telegram · awaiting verification", en)
    }
}

// ── Flat building blocks (W theme only, RTL start/end) ──────────────────────

/** One white grouped card per section; rows inside are flat, split by hairlines. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.groupedCard)
            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(18.dp)),
    ) { content() }
}

@Composable
private fun SettingsHairline() {
    HorizontalDivider(
        thickness = 1.dp, color = W.line.copy(alpha = .6f),
        modifier = Modifier.padding(start = 56.dp),
    )
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        color = W.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 22.dp, bottom = 8.dp, start = 6.dp, end = 6.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    titleColor: Color? = null,
    tag: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor ?: W.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = W.muted, fontSize = 12.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onClick != null) {
            Icon(
                if (!Lang.rtl) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
                contentDescription = null, tint = W.muted, modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (enabled) W.ink else W.muted, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = W.muted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedTrackColor = NajeAccent.color,
                checkedThumbColor = NajeAccent.onColor,
                uncheckedTrackColor = W.zinc100,
                uncheckedBorderColor = W.line,
                uncheckedThumbColor = W.muted,
            ),
        )
    }
}

@Composable
private fun SettingsSegmented(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(label, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.CircleShape).background(W.zinc100).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEach { (key, text) ->
                val on = key == selected
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (on) NajeAccent.color else Color.Transparent)
                        .clickable(enabled = enabled) { onSelect(key) }
                        .semantics { this.selected = on }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text,
                        color = if (!enabled) W.muted else if (on) NajeAccent.onColor else W.icon,
                        fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** ±30-minute pill stepper for a proactive briefing time; saves via the same API. */
@Composable
private fun ProactiveTimeStepper(time: String, enabled: Boolean, onShift: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(a("الوقت", "Time"), color = W.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        listOf(-30 to "−30", 30 to "+30").forEach { (delta, label) ->
            Text(
                label, color = if (enabled) W.ink else W.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(W.zinc100)
                    .border(1.dp, W.line.copy(alpha = .6f), androidx.compose.foundation.shape.CircleShape)
                    .clickable(enabled = enabled) { onShift(delta) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Text(time, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun shiftProactiveTime(time: String, deltaMinutes: Int): String {
    val parts = normalizeProactiveTime(time, "08:00").split(":")
    val total = ((parts[0].toInt() * 60 + parts[1].toInt() + deltaMinutes) % 1440 + 1440) % 1440
    return String.format(Locale.US, "%02d:%02d", total / 60, total % 60)
}

// ── D8: computer settings section + propose card ────────────────────────────

/**
 * «إعدادات كمبيوتر المساعد»: flat spec pickers, locked with an upgrade CTA on
 * Naje Free. [ratePointsPerMinute] is server-supplied (see file header); when
 * absent the rate line says the server computes it. Confirming a change goes
 * through the same propose/confirm card the assistant uses — nothing applies
 * before Confirm, and [onSpecConfirmed] is where the caller persists it once
 * the server endpoint (naje-qv B8) exists.
 */
@Composable
fun AssistantComputerSettingsSection(
    current: AssistantComputerSpec,
    ratePointsPerMinute: Double?,
    locked: Boolean,
    onUpgrade: () -> Unit,
    onSpecConfirmed: (AssistantComputerSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember(current) { mutableStateOf(current.normalized()) }
    var pending by remember { mutableStateOf<ProposeComputerSpecChange?>(null) }

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.groupedCard)
            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(18.dp))
            .padding(vertical = 6.dp).testTag("assistant_computer_settings"),
    ) {
        if (locked) {
            Text(
                a(
                    "إعدادات الكمبيوتر متاحة على الخطط المدفوعة. خطتك الحالية Naje Free.",
                    "Computer settings are available on paid plans. Your current plan is Naje Free.",
                ),
                color = W.muted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            Button(
                onClick = onUpgrade,
                modifier = Modifier.padding(horizontal = 16.dp).height(40.dp).testTag("assistant_computer_upgrade"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
            ) {
                Text(a("ترقية الخطة", "Upgrade plan"), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
        }
        SettingsSegmented(
            label = "vCPU",
            options = AssistantComputerSpec.VCPU_OPTIONS.map { it.toString() to it.toString() },
            selected = draft.vCpu.toString(),
            enabled = !locked,
        ) { draft = draft.copy(vCpu = it.toInt()) }
        SettingsSegmented(
            label = a("الذاكرة (GiB)", "RAM (GiB)"),
            options = AssistantComputerSpec.RAM_OPTIONS_GIB.map { it.toString() to it.toString() },
            selected = draft.ramGiB.toString(),
            enabled = !locked,
        ) { draft = draft.copy(ramGiB = it.toInt()) }
        SettingsSegmented(
            label = a("التخزين (GiB)", "Storage (GiB)"),
            options = AssistantComputerSpec.STORAGE_OPTIONS_GIB.map { it.toString() to it.toString() },
            selected = draft.storageGiB.toString(),
            enabled = !locked,
        ) { draft = draft.copy(storageGiB = it.toInt()) }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(a("السعر الحالي", "Current rate"), color = W.muted, fontSize = 12.sp)
                Text(
                    formatComputerRate(ratePointsPerMinute),
                    color = W.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("assistant_computer_rate"),
                )
            }
            if (!locked) {
                Button(
                    onClick = {
                        pending = ProposeComputerSpecChange(
                            current = current.normalized(),
                            proposed = draft.normalized(),
                            currentRatePointsPerMinute = ratePointsPerMinute,
                            // New rate is computed by the server (B8); never guessed here.
                            proposedRatePointsPerMinute = null,
                        )
                    },
                    enabled = draft.normalized() != current.normalized(),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                    modifier = Modifier.testTag("assistant_computer_save"),
                ) {
                    Text(a("حفظ", "Save"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    pending?.let { change ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(a("تغيير مواصفات الكمبيوتر؟", "Change computer specs?")) },
            text = {
                ProposeComputerSpecChangeCard(
                    change = change,
                    onConfirm = {
                        pending = null
                        onSpecConfirmed(resolveComputerSpecChange(change, confirmed = true))
                    },
                    onCancel = { pending = null },
                )
            },
            confirmButton = {},
            dismissButton = {},
        )
    }
}

/**
 * The assistant's `propose_computer_spec_change` card: current → proposed
 * specs and the new per-minute rate, Confirm / Cancel. Rendering only —
 * applying happens in the caller's onConfirm.
 */
@Composable
fun ProposeComputerSpecChangeCard(
    change: ProposeComputerSpecChange,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.groupedCard)
            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(18.dp)).padding(14.dp)
            .testTag("propose_computer_spec_change_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            a("إعدادات كمبيوتر المساعد", "Assistant computer settings"),
            color = W.ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            a("الحالي: ${change.current.summary(false)}", "Current: ${change.current.summary(true)}"),
            color = W.muted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Text(
            a("المقترح: ${change.proposed.summary(false)}", "Proposed: ${change.proposed.summary(true)}"),
            color = W.ink,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Text(
            a(
                "السعر الجديد: ${formatComputerRate(change.proposedRatePointsPerMinute, en = false)}",
                "New rate: ${formatComputerRate(change.proposedRatePointsPerMinute, en = true)}",
            ),
            color = W.muted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onConfirm,
                enabled = !change.isNoOp,
                modifier = Modifier.weight(1f).height(44.dp).testTag("propose_computer_confirm"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
            ) {
                Text(a("تأكيد", "Confirm"), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f).height(44.dp).testTag("propose_computer_cancel"),
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(a("إلغاء", "Cancel"), color = W.ink)
            }
        }
    }
}

// ── D6: unified assistant settings screen ───────────────────────────────────

private enum class AssistantSettingsDestination {
    CHANNELS, ACCOUNT, PRIVACY, CONNECTORS, VAULT, NOTIFICATIONS, ROUTINES, MEMORY, APPEARANCE, HELP, START_SCREEN, PERSONALITY,
}

/**
 * Flat «إعدادات المساعد» opened from the spaceship / ⋮ menu. Destinations
 * reuse the existing sheets/screens; [onEditProfile] keeps the profile editor
 * (name/avatar/colour) reachable, [onDeleted] fires after a confirmed delete,
 * [onSignOut] is the app's existing sign-out path.
 */
@Composable
fun AssistantSettingsScreen(
    preview: Boolean,
    bot: Bot,
    theme: String,
    setTheme: (String) -> Unit,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onDeleted: () -> Unit,
    onSignOut: () -> Unit,
    computerSpec: AssistantComputerSpec = AssistantComputerSpec.DEFAULT,
    computerRatePointsPerMinute: Double? = null,
    onComputerSpecConfirmed: (AssistantComputerSpec) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val settingsCtx = LocalContext.current.applicationContext
    var startScreen by remember { mutableStateOf(AssistantStartScreenPrefs.read(settingsCtx)) }
    var destination by remember { mutableStateOf<AssistantSettingsDestination?>(null) }
    var askDelete by remember { mutableStateOf(false) }
    var askRestart by remember { mutableStateOf(false) }
    var askSignOut by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    // Live summaries: telegram status + connector count (best-effort, silent).
    var channels by remember { mutableStateOf<List<BotChannelAccount>?>(if (preview) sampleBotChannels() else null) }
    var connectorCount by remember { mutableStateOf<Int?>(if (preview) sampleBotConnectors().count { it.status == BotConnectorStatus.CONNECTED } else null) }
    LaunchedEffect(preview, bot.id) {
        if (preview) return@LaunchedEffect
        (BotApi.listChannels(bot.id.takeIf { it.isNotEmpty() }) as? BotApiResult.Success)?.let { channels = it.data }
        (BotApi.listConnectors() as? BotApiResult.Success)?.let { res ->
            connectorCount = res.data.count { it.status == BotConnectorStatus.CONNECTED }
            BotConnectorHealth.update(res.data)
        }
        if (!UserTier.known) UserTier.load()
    }

    // Proactive toggles: server state only; a missing endpoint disables them.
    var proactive by remember { mutableStateOf(AssistantProactiveSettings()) }
    var proactiveState by remember { mutableStateOf(if (preview) "ready" else "loading") } // loading|ready|soon|error
    var proactiveBusy by remember { mutableStateOf(false) }
    var proactiveReload by remember { mutableStateOf(0) }
    LaunchedEffect(preview, bot.id, proactiveReload) {
        if (preview || bot.id.isEmpty()) {
            proactiveState = "ready"
            return@LaunchedEffect
        }
        proactiveState = when (val res = BotApi.getProactiveSettings(bot.id)) {
            is BotApiResult.Success -> {
                proactive = res.data
                "ready"
            }
            is BotApiResult.ComingSoon -> "soon"
            is BotApiResult.Error -> "error"
        }
    }
    fun saveProactive(next: AssistantProactiveSettings) {
        val before = proactive
        proactive = next
        if (preview || bot.id.isEmpty()) return
        proactiveBusy = true
        scope.launch {
            when (val res = BotApi.updateProactiveSettings(bot.id, before, next)) {
                is BotApiResult.Success -> proactive = res.data
                is BotApiResult.ComingSoon -> {
                    proactive = before
                    proactiveState = "soon"
                }
                is BotApiResult.Error -> {
                    proactive = before
                    err = res.error.message(!Lang.rtl)
                }
            }
            proactiveBusy = false
        }
    }

    val email = if (preview) "demo@example.com" else Backend.auth?.currentUser?.email.orEmpty()
    val planName = activeSubName()
        ?: TIER_NAME[UserTier.rank]
        ?: a("Naje Free", "Naje Free")
    val computerLocked = !preview && computerSpecLocked(UserTier.rank, UserFlags.admin || UserTier.isAdmin)

    Column(Modifier.fillMaxSize().background(W.groupedBg).testTag("assistant_settings_screen")) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.floatingCircle()) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, a("رجوع", "Back"), tint = W.ink, modifier = Modifier.size(22.dp))
            }
            Text(
                a("إعدادات المساعد", "Assistant settings"),
                color = W.ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 48.dp),
        ) {
            // Assistant identity: the real robot model centred, name under
            // it (approved composition); tapping edits name/avatar/colour.
            Column(
                Modifier.fillMaxWidth().clickable(onClick = onEditProfile)
                    .padding(top = 8.dp, bottom = 4.dp)
                    .testTag("assistant_settings_profile"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AssistantRobot(
                    variant = AssistantVariant.resolve(bot.variant, bot.color, IsDark),
                    size = 56.dp,
                    fallbackKind = bot.avatar,
                    fallbackColor = bot.color,
                    fallbackSpec = bot.avatarSpec,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    bot.name, color = W.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    a("الاسم والأفاتار واللون", "Name, avatar and colour"),
                    color = W.muted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            SettingsSectionLabel(a("قنوات المساعد", "Assistant channels"))
            SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.Send,
                title = a("قنوات المساعد", "Assistant channels"),
                subtitle = telegramStatusLabel(channels),
                tag = "assistant_settings_channels",
            ) { destination = AssistantSettingsDestination.CHANNELS }
            }

            SettingsSectionLabel(a("الحساب", "Account"))
            SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.Person,
                title = a("الحساب", "Account"),
                subtitle = listOf(email, planName).filter { it.isNotBlank() }.joinToString(" · "),
                tag = "assistant_settings_account",
            ) { destination = AssistantSettingsDestination.ACCOUNT }
            SettingsHairline()
            SettingsRow(
                icon = Icons.Outlined.Lock,
                title = a("الخصوصية", "Privacy"),
                subtitle = a("الذاكرة والبيانات على هذا الجهاز", "Memory and data on this device"),
                tag = "assistant_settings_privacy",
            ) { destination = AssistantSettingsDestination.PRIVACY }
            }

            SettingsSectionLabel(a("الأدوات", "Tools"))
            SettingsGroup {
            SettingsRow(
                icon = LuPlug,
                title = a("إضافاتك", "Your add-ons"),
                subtitle = connectorCount?.let {
                    a("$it موصل مرتبط", "$it connected")
                } ?: a("حساباتك كأدوات للمساعد", "Your accounts as assistant tools"),
                tag = "assistant_settings_connectors",
            ) { destination = AssistantSettingsDestination.CONNECTORS }
            SettingsHairline()
            SettingsRow(
                icon = Icons.Outlined.EnhancedEncryption,
                title = a("الخزنة", "Vault"),
                subtitle = a("تسجيلات الدخول والبطاقات المشفّرة", "Encrypted logins and cards"),
                tag = "assistant_settings_vault",
            ) { destination = AssistantSettingsDestination.VAULT }
            SettingsHairline()
            SettingsRow(
                icon = Icons.Outlined.Schedule,
                title = a("الروتينات", "Routines"),
                subtitle = a("جدولة ومهام متكررة للمساعد", "Schedules and recurring assistant work"),
                tag = "assistant_settings_routines",
            ) { destination = AssistantSettingsDestination.ROUTINES }
            SettingsHairline()
            SettingsRow(
                icon = Icons.Outlined.Face,
                title = a("الشخصية", "Personality"),
                subtitle = a("الأسلوب والنبرة والتعليمات المخصصة", "Style, tone and custom instructions"),
                tag = "assistant_settings_personality",
            ) { destination = AssistantSettingsDestination.PERSONALITY }
            SettingsHairline()
            SettingsRow(
                icon = Icons.Outlined.Psychology,
                title = a("ذاكرة المساعد", "Assistant memory"),
                subtitle = a("عرض ما يتذكره ومسحه", "View and clear what it remembers"),
                tag = "assistant_settings_memory",
            ) { destination = AssistantSettingsDestination.MEMORY }
            }

            SettingsSectionLabel(a("الإشعارات", "Notifications"))
            SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.Notifications,
                title = a("الإشعارات وساعات الهدوء", "Notifications and quiet hours"),
                subtitle = a("فئات التنبيه وساعات الهدوء", "Alert categories and quiet hours"),
                tag = "assistant_settings_notifications",
            ) { destination = AssistantSettingsDestination.NOTIFICATIONS }
            SettingsHairline()
            val proactiveEnabled = proactiveState == "ready" && !proactiveBusy
            SettingsToggleRow(
                title = a("ملخص الصباح", "Morning briefing"),
                subtitle = a("كل يوم ${proactive.morningTime}", "Daily at ${proactive.morningTime}"),
                checked = proactive.morningEnabled,
                enabled = proactiveEnabled,
                tag = "assistant_proactive_morning",
            ) { saveProactive(proactive.withMorning(it)) }
            if (proactive.morningEnabled) {
                ProactiveTimeStepper(proactive.morningTime, proactiveEnabled) { delta ->
                    saveProactive(proactive.copy(morningTime = shiftProactiveTime(proactive.morningTime, delta)))
                }
            }
            SettingsHairline()
            SettingsToggleRow(
                title = a("ملخص المساء", "Evening wrap-up"),
                subtitle = a("كل يوم ${proactive.eveningTime}", "Daily at ${proactive.eveningTime}"),
                checked = proactive.eveningEnabled,
                enabled = proactiveEnabled,
                tag = "assistant_proactive_evening",
            ) { saveProactive(proactive.withEvening(it)) }
            if (proactive.eveningEnabled) {
                ProactiveTimeStepper(proactive.eveningTime, proactiveEnabled) { delta ->
                    saveProactive(proactive.copy(eveningTime = shiftProactiveTime(proactive.eveningTime, delta)))
                }
            }
            SettingsHairline()
            SettingsToggleRow(
                title = a("تحديثات استباقية", "Proactive updates"),
                subtitle = a("ينبّهك المساعد عند حدوث شيء مهم", "Your assistant flags anything important"),
                checked = proactive.updatesEnabled,
                enabled = proactiveEnabled,
                tag = "assistant_proactive_updates",
            ) { saveProactive(proactive.withUpdates(it)) }
            if (proactiveState == "soon") {
                Text(
                    a(
                        "الرسائل الاستباقية قريباً على حسابك.",
                        "Proactive messages are coming soon to your account.",
                    ),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (proactiveState == "error") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        a("ما قدرنا نحمّل إعدادات الرسائل الاستباقية.", "Couldn't load proactive message settings."),
                        color = W.muted, fontSize = 12.sp, modifier = Modifier.weight(1f),
                    )
                    Text(
                        a("إعادة", "Retry"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(W.zinc100)
                            .border(1.dp, W.line.copy(alpha = .6f), androidx.compose.foundation.shape.CircleShape)
                            .clickable { proactiveState = "loading"; proactiveReload++ }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("assistant_proactive_retry"),
                    )
                }
            }
            }

            SettingsSectionLabel(a("إعدادات كمبيوتر المساعد", "Assistant computer settings"))
            SettingsGroup {
            SettingsRow(
                icon = LuRefreshCw,
                title = a("إعادة تشغيل الكمبيوتر", "Restart computer"),
                subtitle = a("يعيد بناء الكمبيوتر مع الحفاظ على ملفاتك", "Rebuilds the computer, keeping your files"),
                tag = "assistant_computer_restart",
            ) { askRestart = true }
            }
            Spacer(Modifier.height(8.dp))
            AssistantComputerSettingsSection(
                current = computerSpec,
                ratePointsPerMinute = computerRatePointsPerMinute,
                locked = computerLocked,
                onUpgrade = { PayGate.show = true },
                onSpecConfirmed = { spec ->
                    onComputerSpecConfirmed(spec)
                    // No apply endpoint yet (naje-qv B8): say so, never fake a save.
                    notice = a(
                        "اخترت ${spec.summary(false)}. تطبيق المواصفات من الخادم قريباً.",
                        "You picked ${spec.summary(true)}. Applying specs from the server is coming soon.",
                    )
                },
            )

            SettingsSectionLabel(a("الواجهة الرئيسية", "Start screen"))
            SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.Home,
                title = a("ضبط الواجهة الرئيسية للتطبيق", "Default start screen"),
                subtitle = startScreen.summary(!Lang.rtl),
                tag = "assistant_settings_start_screen",
            ) { destination = AssistantSettingsDestination.START_SCREEN }
            }

            SettingsSectionLabel(a("المظهر", "Appearance"))
            SettingsGroup {
            SettingsSegmented(
                label = a("الثيم", "Theme"),
                options = listOf(
                    "light" to a("فاتح", "Light"),
                    "dark" to a("داكن", "Dark"),
                    "system" to a("النظام", "System"),
                ),
                selected = theme,
                enabled = true,
            ) { setTheme(it) }
            SettingsHairline()
            SettingsRow(
                icon = Icons.Outlined.Palette,
                title = a("المظهر وحجم النص", "Appearance and text size"),
                subtitle = a("الثيم وحجم الخط والقراءة", "Theme, text size and reading"),
                tag = "assistant_settings_appearance",
            ) { destination = AssistantSettingsDestination.APPEARANCE }
            }

            SettingsSectionLabel(a("المساعدة", "Help"))
            SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.HelpOutline,
                title = a("مساعدة", "Help"),
                subtitle = a("بلّغ عن مشكلة أو اقرأ السياسات", "Report a problem or read the policies"),
                tag = "assistant_settings_help",
            ) { destination = AssistantSettingsDestination.HELP }
            }

            SettingsSectionLabel(a("المساعد", "Assistant"))
            SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.Edit,
                title = a("إعادة التسمية وتغيير الأفاتار واللون", "Rename, avatar and colour"),
                tag = "assistant_settings_rename",
            ) { onEditProfile() }
            SettingsHairline()
            SettingsRow(
                icon = Icons.Outlined.DeleteOutline,
                title = a("حذف المساعد", "Delete assistant"),
                titleColor = W.rose,
                tag = "assistant_settings_delete",
            ) { askDelete = true }
            SettingsHairline()
            SettingsRow(
                icon = Icons.Outlined.Logout,
                title = a("تسجيل الخروج", "Sign out"),
                subtitle = email,
                titleColor = W.rose,
                tag = "assistant_settings_sign_out",
            ) { askSignOut = true }
            }

            notice?.let { Text(it, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp)) }
            err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp)) }
        }
    }

    // ── Destinations (existing screens, reused as-is) ──
    when (destination) {
        AssistantSettingsDestination.CHANNELS -> AssistantChannelsDestination(
            preview = preview,
            bot = bot,
            onDismiss = { destination = null },
        )
        AssistantSettingsDestination.CONNECTORS ->
            BotConnectorsScreenSheet(preview = preview) { destination = null }
        AssistantSettingsDestination.PERSONALITY -> AssistantPersonalityScreen(
            preview = preview,
            bot = bot,
            onDismiss = { destination = null },
        )
        AssistantSettingsDestination.VAULT ->
            BotVaultScreenSheet(preview = preview) { destination = null }
        AssistantSettingsDestination.NOTIFICATIONS -> BotChannelsScreenSheet(
            preview = preview,
            botId = bot.id.takeIf { it.isNotEmpty() },
            initialTab = BotChannelsTab.NOTIFICATIONS,
        ) { destination = null }
        AssistantSettingsDestination.ROUTINES -> BotRoutinesScreenSheet(
            preview = preview,
            botId = bot.id.takeIf { it.isNotEmpty() },
        ) { destination = null }
        AssistantSettingsDestination.MEMORY -> BotMemoryScreenSheet(
            preview = preview,
            botId = bot.id.takeIf { it.isNotEmpty() },
        ) { destination = null }
        AssistantSettingsDestination.APPEARANCE -> Dialog(
            onDismissRequest = { destination = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Surface(Modifier.fillMaxSize(), color = W.groupedBg) {
                AppearanceScreen(preview, theme, setTheme) { destination = null }
            }
        }
        AssistantSettingsDestination.ACCOUNT -> AssistantAccountDestination(
            email = email,
            planName = planName,
            onUpgrade = { PayGate.show = true },
            onDismiss = { destination = null },
        )
        AssistantSettingsDestination.PRIVACY -> AssistantPrivacyDestination(
            onDismiss = { destination = null },
        )
        AssistantSettingsDestination.HELP -> AssistantHelpDestination(
            onDismiss = { destination = null },
        )
        AssistantSettingsDestination.START_SCREEN -> AssistantStartScreenDestination(
            selected = startScreen,
            onSelect = { choice ->
                startScreen = choice
                AssistantStartScreenPrefs.write(settingsCtx, choice)
            },
            onDismiss = { destination = null },
        )
        null -> Unit
    }

    if (askRestart) {
        AlertDialog(
            onDismissRequest = { askRestart = false },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        askRestart = false
                        if (preview) {
                            notice = a("إعادة التشغيل غير متاحة في المعاينة.", "Restart is not available in preview.")
                        } else {
                            busy = true
                            scope.launch {
                                when (val res = BotApi.repairComputer()) {
                                    is BotApiResult.Success -> notice = a("بدأت إعادة تشغيل الكمبيوتر.", "Computer restart started.")
                                    is BotApiResult.ComingSoon -> notice = a(res.messageAr, res.messageEn)
                                    is BotApiResult.Error -> err = res.error.message(!Lang.rtl)
                                }
                                busy = false
                            }
                        }
                    },
                ) { Text(a("إعادة تشغيل", "Restart"), color = W.ink, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton({ askRestart = false }) { Text(a("إلغاء", "Cancel")) } },
            title = { Text(a("إعادة تشغيل الكمبيوتر؟", "Restart the computer?")) },
            text = { Text(a("رح ينعاد بناء كمبيوتر المساعد مع الحفاظ على ملفاتك. المهام الجارية رح توقف.", "The assistant computer will be rebuilt, keeping your files. Running tasks will stop.")) },
        )
    }
    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        askDelete = false
                        if (preview || bot.id.isEmpty()) {
                            onDeleted()
                        } else {
                            busy = true
                            scope.launch {
                                runCatching { Bots.delete(bot.id) }
                                    .onSuccess { busy = false; onDeleted() }
                                    .onFailure { busy = false; err = it.message }
                            }
                        }
                    },
                ) { Text(a("احذف", "Delete"), color = W.rose) }
            },
            dismissButton = { TextButton({ askDelete = false }) { Text(a("إلغاء", "Cancel")) } },
            title = { Text(a("نحذف ${bot.name}؟", "Delete ${bot.name}?")) },
            text = {
                Text(
                    a(
                        "بينحذف المساعد ومهامه، وبينطفى كمبيوتره وبينمسح.",
                        "The assistant and its tasks are deleted, and its computer is shut down and wiped.",
                    ),
                )
            },
        )
    }
    if (askSignOut) {
        AlertDialog(
            onDismissRequest = { askSignOut = false },
            confirmButton = {
                TextButton({
                    askSignOut = false
                    onSignOut()
                }) { Text(a("تسجيل الخروج", "Sign out"), color = W.rose) }
            },
            dismissButton = { TextButton({ askSignOut = false }) { Text(a("إلغاء", "Cancel")) } },
            title = { Text(a("تسجيل الخروج؟", "Sign out?")) },
            text = { Text(a("رح تطلع من $email", "Sign out of $email")) },
        )
    }
}

/**
 * D10 destination: «قنوات المساعد» is the one place Telegram linking lives.
 * Reuses the account link card plus the per-assistant channels sheet; linked
 * users keep the exact same flow they had in general settings.
 */
@Composable
internal fun AssistantChannelsDestination(preview: Boolean, bot: Bot?, onDismiss: () -> Unit) {
    var channelsSheetOpen by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = W.groupedBg) {
            Column(Modifier.fillMaxSize().background(W.groupedBg)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.floatingCircle()) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, a("رجوع", "Back"), tint = W.ink)
                    }
                    Text(
                        a("قنوات المساعد", "Assistant channels"),
                        color = W.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp).padding(bottom = 48.dp)
                        .testTag("assistant_channels_destination"),
                ) {
                    Text(
                        if (bot != null) {
                            a(
                                "رسائل تيليجرام بتروح لمساعدك ${bot.name} بنفس الاسم والشخصية والذاكرة والأدوات.",
                                "Telegram messages go to your assistant ${bot.name} with the same name, persona, memory and tools.",
                            )
                        } else {
                            a(
                                "رسائل تيليجرام بتروح لمساعدك بنفس الاسم والشخصية والذاكرة والأدوات.",
                                "Telegram messages go to your assistant with the same name, persona, memory and tools.",
                            )
                        },
                        color = W.muted,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    // Primary link flow (moved here from general app settings, D10).
                    NajeTelegramLinkCard(preview)
                    SettingsSectionLabel(a("قنوات هذا المساعد", "This assistant's channels"))
                    SettingsGroup {
                    SettingsRow(
                        icon = Icons.Outlined.Send,
                        title = a("تيليجرام لهذا المساعد", "Telegram for this assistant"),
                        subtitle = a("حالة الربط وكود الهوية", "Link status and identity code"),
                        tag = "assistant_channels_telegram_sheet",
                    ) { channelsSheetOpen = true }
                    }
                }
            }
        }
    }
    if (channelsSheetOpen) {
        BotChannelsScreenSheet(
            preview = preview,
            botId = bot?.id?.takeIf { it.isNotEmpty() },
            initialTab = BotChannelsTab.TELEGRAM,
        ) { channelsSheetOpen = false }
    }
}

@Composable
private fun AssistantAccountDestination(
    email: String,
    planName: String,
    onUpgrade: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        title = { Text(a("الحساب", "Account")) },
        text = {
            SettingsGroup {
                SettingsRow(Icons.Outlined.Person, a("البريد", "Email"), email)
                SettingsHairline()
                SettingsRow(Icons.Outlined.Computer, a("الخطة", "Plan"), planName)
                SettingsHairline()
                SettingsRow(
                    Icons.Outlined.Palette,
                    a("الخطط والرصيد", "Plans and balance"),
                    a("ترقية أو شحن نقاط", "Upgrade or add points"),
                ) { onDismiss(); onUpgrade() }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(a("تم", "Done")) } },
    )
}

@Composable
private fun AssistantPrivacyDestination(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = W.groupedBg) {
            Column(
                Modifier.fillMaxSize().background(W.groupedBg).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp).padding(bottom = 48.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.floatingCircle()) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, a("رجوع", "Back"), tint = W.ink)
                    }
                    Text(a("الخصوصية", "Privacy"), color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                // Reused as-is; account deletion keeps its existing two-step flow.
                PrivacyControls.Section(onDeleteAccount = {
                    onDismiss()
                    PrivacyControls.requestDelete()
                })
            }
        }
    }
}

@Composable
private fun AssistantHelpDestination(onDismiss: () -> Unit) {
    var reportOpen by remember { mutableStateOf(false) }
    var legalDoc by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        title = { Text(a("مساعدة", "Help")) },
        text = {
            SettingsGroup {
                SettingsRow(
                    Icons.Outlined.HelpOutline,
                    a("بلّغ عن مشكلة", "Report a problem"),
                ) { reportOpen = true }
                SettingsHairline()
                SettingsRow(Icons.Outlined.Lock, a("سياسة الخصوصية", "Privacy policy")) { legalDoc = "privacy" }
                SettingsHairline()
                SettingsRow(Icons.Outlined.Person, a("شروط الاستخدام", "Terms of use")) { legalDoc = "terms" }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(a("تم", "Done")) } },
    )
    if (reportOpen) ReportProblemSheet { reportOpen = false }
    legalDoc?.let { doc -> LegalReader(doc) { legalDoc = null } }
}


/**
 * «ضبط الواجهة الرئيسية للتطبيق»: two flat radio options —
 * «ضبط المساعد كواجهة دردشة أولى في التطبيق» or «ضبط الواجهة الأولى دردشة نصية» (default).
 * Saved locally per account; applied only on a normal app launch.
 */
@Composable
internal fun AssistantStartScreenDestination(
    selected: StartScreenChoice,
    onSelect: (StartScreenChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = W.groupedBg) {
            Column(Modifier.fillMaxSize().background(W.groupedBg).testTag("assistant_start_screen_destination")) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.floatingCircle()) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, a("رجوع", "Back"), tint = W.ink)
                    }
                    Text(
                        a("ضبط الواجهة الرئيسية للتطبيق", "Default start screen"),
                        color = W.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp).padding(bottom = 48.dp),
                ) {
                    SettingsGroup {
                    START_SCREEN_OPTIONS.forEachIndexed { index, choice ->
                        val on = choice == selected
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { onSelect(choice) }
                                .semantics { this.selected = on }
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("assistant_start_screen_" + choice.id),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(choice.title(!Lang.rtl), color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    when (choice) {
                                        StartScreenChoice.ASSISTANT -> a("يفتح التطبيق على دردشة مساعدك مباشرة.", "The app opens straight into your assistant chat.")
                                        StartScreenChoice.TEXT_CHAT -> a("يفتح التطبيق على الدردشة النصية العادية (الافتراضي).", "The app opens on the standard text chat (default).")
                                    },
                                    color = W.muted,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Box(
                                Modifier.size(22.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                    .border(if (on) 6.dp else 1.5.dp, if (on) NajeAccent.color else W.line, androidx.compose.foundation.shape.CircleShape),
                            )
                        }
                        if (index < START_SCREEN_OPTIONS.lastIndex) SettingsHairline()
                    }
                    }
                    Text(
                        a(
                            "بتقدر دايماً تنتقل بين المساعد والدردشة النصية من القائمة الجانبية بضغطة وحدة.",
                            "You can always switch between the assistant and the standard text chat from the side menu in one tap.",
                        ),
                        color = W.muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Entry from app settings into the separate assistant-settings screen.
 * Resolves the user's real assistant (pinned first); with none yet, or when
 * the list cannot load, it says so instead of opening a dead screen.
 * Profile editing reuses the real [BotProfile] editor.
 */
@Composable
fun AssistantSettingsFromApp(
    preview: Boolean,
    theme: String,
    setTheme: (String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    var bot by remember { mutableStateOf<Bot?>(if (preview) Bots.samples.firstOrNull() else null) }
    var state by remember { mutableStateOf(if (preview) "ready" else "loading") }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(preview) {
        if (preview) return@LaunchedEffect
        val mine = runCatching { Bots.snapshot().bots }.getOrNull()
        when {
            mine == null -> state = "error"
            mine.isEmpty() -> state = "none"
            else -> { bot = pickAssistant(mine); state = "ready" }
        }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = W.groupedBg) {
            val cur = bot
            when {
                editing && cur != null -> BotProfile(
                    preview = preview, start = cur, isNew = false,
                    onBack = { editing = false },
                    onSaved = { bot = it; editing = false },
                    onLive = { editing = false },
                    onDeleted = onDismiss,
                )
                state == "ready" && cur != null -> AssistantSettingsScreen(
                    preview = preview, bot = cur, theme = theme, setTheme = setTheme,
                    onBack = onDismiss,
                    onEditProfile = { editing = true },
                    onDeleted = onDismiss,
                    onSignOut = onSignOut,
                )
                else -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        when (state) {
                            "none" -> Loc.pick("ما عندك مساعد بعد. أنشئه من «مساعدك» أول.", "You don't have an assistant yet. Create one from Your Assistant first.")
                            "error" -> Loc.pick("ما قدرنا نحمّل مساعدك.", "Couldn't load your assistant.")
                            else -> Loc.pick("عم نحمّل…", "Loading…")
                        },
                        color = W.ink, fontSize = 15.sp, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = onDismiss) { Text(Loc.pick("إغلاق", "Close"), color = W.ink) }
                }
            }
        }
    }
}
