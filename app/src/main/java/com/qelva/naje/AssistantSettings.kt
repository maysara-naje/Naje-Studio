package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
 *   chosen spec through its callback and the UI says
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
        Loc.pick("$vCpu vCPU · ذاكرة $ramGiB GiB · تخزين $storageGiB GiB", "$vCpu vCPU · $ramGiB GiB RAM · $storageGiB GiB storage")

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
        ?: return Loc.pick("السعر يُحسب من الخادم", "Rate calculated by the server")
    val shown = if (rate == rate.toLong().toDouble()) {
        rate.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
    }
    return Loc.pick("$shown نقطة/دقيقة", "$shown points/min")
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
    if (channels == null) return Loc.pick("تيليجرام", "Telegram")
    val telegram = channels.firstOrNull { it.channel == BotChannelKind.TELEGRAM }
    return when {
        telegram == null || telegram.status == BotChannelStatus.DISCONNECTED ->
            Loc.pick("تيليجرام · غير مرتبط", "Telegram · not linked")
        telegram.identityVerified ->
            Loc.pick("تيليجرام · مرتبط", "Telegram · linked")
        else -> Loc.pick("تيليجرام · بانتظار التأكيد", "Telegram · awaiting verification")
    }
}

// ── Approved-preview building blocks (assistant-*.png, literal) ─────────────
// Light-gray grouped background, white grouped cards (radius ~28dp, ~16dp
// page margins), bare black outline icons (~26dp, no gray tiles), gray
// chevron, hairline indented past the icon, small gray section titles at the
// start edge, natural-size switches, floating white circular buttons, and
// no line header anywhere. Dark mode mirrors the same grouping.

/** Grouped page background behind the white cards. */
internal val AssistantUiBg: Color
    @Composable get() = if (IsDark) Color(0xFF0E0E10) else Color(0xFFF2F2F4)

/** White grouped-card surface. */
internal val AssistantUiCard: Color
    @Composable get() = if (IsDark) Color(0xFF1C1C1F) else Color.White

/** Gray inset/search field surface sitting on the page or inside a card. */
internal val AssistantUiInset: Color
    @Composable get() = if (IsDark) Color(0xFF26262A) else Color(0xFFF0F0F3)

internal val AssistantUiHairline: Color
    @Composable get() = if (IsDark) Color(0xFF2C2C30) else Color(0xFFECECF0)

/** White grouped card (radius 28dp) as a modifier, for existing card bodies. */
@Composable
internal fun Modifier.assistantGroupCard(): Modifier =
    this.clip(RoundedCornerShape(24.dp)).background(AssistantUiCard)

/** Gray inset box inside a card / on the page (keeps the caller's radius). */
@Composable
internal fun Modifier.assistantInset(radius: Dp = 20.dp): Modifier =
    this.clip(RoundedCornerShape(radius)).background(AssistantUiInset)

/** Pill search field colours: gray fill, no outline (vault preview). */
@Composable
internal fun assistantSearchFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = AssistantUiInset,
    unfocusedContainerColor = AssistantUiInset,
    disabledContainerColor = AssistantUiInset,
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
    disabledBorderColor = Color.Transparent,
)

/** Pill search field, as in the vault preview. */
@Composable
internal fun Modifier.assistantSearchField(): Modifier =
    this.clip(RoundedCornerShape(999.dp)).background(AssistantUiInset)

@Composable
internal fun AssistantGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().assistantGroupCard().padding(vertical = 4.dp), content = content)
}

/** Small gray section title at the start edge, above its card. */
@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        color = W.muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp),
    )
}

/** Natural-size switch colours from the previews (green on, light gray off). */
@Composable
internal fun assistantSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = Color(0xFF34C759),
    checkedThumbColor = Color.White,
    checkedBorderColor = Color.Transparent,
    uncheckedTrackColor = if (IsDark) Color(0xFF39393D) else Color(0xFFE9E9EA),
    uncheckedBorderColor = Color.Transparent,
    uncheckedThumbColor = Color.White,
)

/** Row hairline: preview RowItem divider, start-inset 18dp, 0.7dp. */
@Composable
internal fun AssistantHairline(indented: Boolean = true) {
    HorizontalDivider(
        thickness = 0.7.dp,
        color = AssistantUiHairline,
        modifier = Modifier.padding(start = 18.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    titleColor: Color? = null,
    tag: String? = null,
    value: String? = null,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = titleColor ?: W.ink, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor ?: W.ink, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = W.muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(value, color = W.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = W.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
    if (showDivider) AssistantHairline()
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    icon: ImageVector? = null,
    showDivider: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = W.ink, modifier = Modifier.size(23.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = if (enabled) W.ink else W.muted, fontSize = 16.sp)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = W.muted, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(tag),
            colors = assistantSwitchColors(),
        )
    }
    if (showDivider) AssistantHairline(indented = icon != null)
}

@Composable
private fun SettingsSegmented(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
        Text(label, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AssistantUiInset)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEach { (key, text) ->
                val on = key == selected
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp)
                        .then(if (on) Modifier.shadow(1.dp, RoundedCornerShape(11.dp)) else Modifier)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (on) AssistantUiCard else Color.Transparent)
                        .clickable(enabled = enabled) { onSelect(key) }
                        .semantics { this.selected = on }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text,
                        color = if (!enabled) W.muted else if (on) W.ink else W.icon,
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

/** Floating white circular button (close / back / add), as in the previews. */
@Composable
internal fun AssistantFloatingButton(
    icon: ImageVector,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(AssistantUiCard)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = tint ?: if (enabled) W.ink else W.muted,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * Header rule (author, 2026-12-23): no title word at all, no line header —
 * a floating card on one side and, opposite it, a floating three-dots card
 * holding a few options and the app version name. These settings sheets have
 * no drawer path of their own, so the start-side floating card is the back
 * button (the way out to the chat, where the sidebar lives); the screen's
 * own functional actions stay as floating circles beside the three dots
 * rather than being hidden or dropped. [title] is kept only as the header's
 * accessibility label, never drawn.
 */
@Composable
internal fun AssistantCenteredHeader(
    title: String,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    backDescription: String? = null,
    endContent: @Composable () -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp)
                .semantics { contentDescription = title },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                AssistantFloatingButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    description = backDescription,
                    onClick = onBack,
                )
            } else {
                Spacer(Modifier.width(44.dp))
            }
            Spacer(Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                endContent()
                Box {
                    AssistantFloatingButton(
                        icon = Icons.Outlined.MoreVert,
                        description = a("خيارات", "Options"),
                        onClick = { menuOpen = true },
                        modifier = Modifier.testTag("assistant_header_options"),
                    )
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        modifier = Modifier.background(AssistantUiCard, RoundedCornerShape(24.dp)),
                    ) {
                        if (onBack != null) {
                            DropdownMenuItem(
                                text = { Text(a("رجوع", "Back"), color = W.ink) },
                                onClick = {
                                    menuOpen = false
                                    onBack()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    a(
                                        "ناجي ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                        "NAJE ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                    ),
                                    color = W.muted,
                                )
                            },
                            onClick = { menuOpen = false },
                            modifier = Modifier.testTag("assistant_header_version"),
                        )
                    }
                }
            }
        }
        if (subtitle.isNotBlank()) {
            Text(
                subtitle,
                color = W.muted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
            )
        }
    }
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

    AssistantGroupCard(modifier.testTag("assistant_computer_settings")) {
        if (locked) {
            Text(
                a(
                    "إعدادات الكمبيوتر متاحة على الخطط المدفوعة. خطتك الحالية Naje Free.",
                    "Computer settings are available on paid plans. Your current plan is Naje Free.",
                ),
                color = W.muted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            )
            Button(
                onClick = onUpgrade,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(48.dp).testTag("assistant_computer_upgrade"),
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
        AssistantHairline(indented = false)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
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
        modifier = modifier.fillMaxWidth().assistantInset(28.dp).padding(18.dp)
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
        Surface(Modifier.fillMaxSize(), color = AssistantUiBg) {
            Column(Modifier.fillMaxSize().background(AssistantUiBg).padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(16.dp))
                AssistantCenteredHeader(
                    title = a("قنوات المساعد", "Assistant channels"),
                    onBack = onDismiss,
                    backDescription = a("رجوع", "Back"),
                )
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(bottom = 48.dp)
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
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
                    )
                    // Primary link flow (moved here from general app settings, D10).
                    NajeTelegramLinkCard(preview)
                    SettingsSectionLabel(a("قنوات هذا المساعد", "This assistant's channels"))
                    AssistantGroupCard {
                        SettingsRow(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = a("تيليجرام لهذا المساعد", "Telegram for this assistant"),
                            subtitle = a("حالة الربط وكود الهوية", "Link status and identity code"),
                            tag = "assistant_channels_telegram_sheet",
                            showDivider = false,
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

