package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Settings → الاستخدام → رصيد الاستخدام الإضافي, on the same screen as the
 * usage board, in the approved reference style: one big white rounded card
 * with hairline-separated rows (الرصيد / اشحن أكثر / الشحن التلقائي /
 * حد الإنفاق الشهري). Presentation only — every path is the existing real
 * one:
 *  - الرصيد الإضافي / اشحن أكثر: NAJE's own top-up packs (TOPUPS →
 *    Billing.buy → /api/play/verify credits a 3-month lot on top of the free
 *    monthly 10, which never rolls over).
 *  - الشحن التلقائي / حد الإنفاق الشهري: GET/PUT /api/points/settings on the
 *    server; the monthly limit is enforced in the server deduction path, and
 *    when auto-recharge is due this screen opens the chosen purchase
 *    automatically (Play still asks the user to confirm — one-time products
 *    cannot be charged silently).
 */
data class BalanceSettingsView(
    val balance: Double,
    val freeBalance: Double,
    val extraBalance: Double,
    val autoRechargeEnabled: Boolean,
    val autoRechargeThresholdPoints: Double,
    val autoRechargeTopupId: String,
    val autoRechargeDue: Boolean,
    val monthlySpendLimitPoints: Double,
    val monthSpentPoints: Double,
    val monthlyLimitRemainingPoints: Double?,
)

object BalanceSettingsParse {
    fun parse(raw: String?): BalanceSettingsView? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val o = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (!o.has("balance") && !o.has("extraBalance")) return null
        return BalanceSettingsView(
            balance = o.optDouble("balance", 0.0),
            freeBalance = o.optDouble("freeBalance", 0.0),
            extraBalance = o.optDouble("extraBalance", 0.0),
            autoRechargeEnabled = o.optBoolean("autoRechargeEnabled", false),
            autoRechargeThresholdPoints = o.optDouble("autoRechargeThresholdPoints", 10.0),
            autoRechargeTopupId = o.optString("autoRechargeTopupId", "topup10").ifBlank { "topup10" },
            autoRechargeDue = o.optBoolean("autoRechargeDue", false),
            monthlySpendLimitPoints = o.optDouble("monthlySpendLimitPoints", 0.0),
            monthSpentPoints = o.optDouble("monthSpentPoints", 0.0),
            monthlyLimitRemainingPoints = if (o.isNull("monthlyLimitRemainingPoints")) null
                else o.optDouble("monthlyLimitRemainingPoints", 0.0),
        )
    }
}

object BalanceSettingsApi {
    suspend fun fetch(): BalanceSettingsView? = withContext(Dispatchers.IO) {
        BalanceSettingsParse.parse(Backend.get("/api/points/settings"))
    }

    suspend fun save(body: JSONObject): BalanceSettingsView? = withContext(Dispatchers.IO) {
        BalanceSettingsParse.parse(Backend.put("/api/points/settings", body))
    }

    suspend fun markPrompted(): BalanceSettingsView? = withContext(Dispatchers.IO) {
        BalanceSettingsParse.parse(Backend.call("/api/points/settings/auto-recharge-prompted", JSONObject()).toString())
    }
}

private fun bl(ar: String, en: String) = Loc.pick(ar, en)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BalanceTopUpSection(preview: Boolean = false) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var view by remember { mutableStateOf<BalanceSettingsView?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var prompted by remember { mutableStateOf(false) }
    var limitText by remember { mutableStateOf("") }
    var selectedTopup by remember { mutableStateOf(TOPUPS.first().id) }
    var topUpSheet by remember { mutableStateOf(false) }

    suspend fun load() {
        loadFailed = false
        val v = if (preview) previewBalanceSettings() else runCatching { BalanceSettingsApi.fetch() }.getOrNull()
        if (v == null) loadFailed = true else {
            view = v
            if (v.monthlySpendLimitPoints > 0) limitText = fmtCostPoints(v.monthlySpendLimitPoints)
        }
    }

    fun save(body: JSONObject) {
        if (preview || saving) return
        saving = true
        saveFailed = false
        scope.launch {
            val v = runCatching { BalanceSettingsApi.save(body) }.getOrNull()
            if (v == null) saveFailed = true else view = v
            saving = false
        }
    }

    LaunchedEffect(Unit) {
        load()
        if (!preview) Billing.refreshStore()
    }

    // الشحن التلقائي: due on the server → open the chosen top-up purchase once
    // (server starts the 24h cooldown), Play asks for confirmation.
    LaunchedEffect(view?.autoRechargeDue, view?.autoRechargeTopupId) {
        val v = view ?: return@LaunchedEffect
        if (!preview && v.autoRechargeDue && !prompted) {
            prompted = true
            runCatching { BalanceSettingsApi.markPrompted() }.getOrNull()?.let { view = it }
            Billing.buy(Billing.activityOf(ctx), v.autoRechargeTopupId)
        }
    }

    Text(
        bl("رصيد الاستخدام الإضافي", "Extra usage balance"),
        color = W.muted, fontSize = 13.sp,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 8.dp),
    )

    val v = view
    if (v == null) {
        SetCard(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            if (loadFailed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        bl("ما قدرنا نحمّل رصيدك.", "Couldn't load your balance."),
                        color = W.muted, fontSize = 13.sp, modifier = Modifier.weight(1f),
                    )
                    Text(
                        bl("إعادة المحاولة", "Retry"), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).clickable { scope.launch { load() } }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            } else {
                Text(bl("عم نحمّل رصيدك…", "Loading your balance…"), color = W.muted, fontSize = 13.sp)
            }
        }
        return
    }

    // One grouped card, hairline-separated rows, reference style.
    SetCard(Modifier.padding(horizontal = 20.dp)) {
        // الرصيد الإضافي
        Row(
            Modifier.fillMaxWidth().padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(bl("الرصيد الإضافي", "Extra balance"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    bl(
                        "رصيدك الكلي ${fmtCostPoints(v.balance)} نقطة، منها ${fmtCostPoints(v.freeBalance)} مجانية بتتجدد شهريًا.",
                        "Total ${fmtCostPoints(v.balance)} points, including ${fmtCostPoints(v.freeBalance)} free renewed monthly.",
                    ),
                    color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                bl("${fmtCostPoints(v.extraBalance)} نقطة", "${fmtCostPoints(v.extraBalance)} pts"),
                color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = Cairo,
            )
        }

        BalanceHairline()

        // اشحن أكثر: a row only — the packs appear in a bottom sheet when
        // tapped (owner 2026-12-25), same sheet style as «استخدام مساعدك».
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { topUpSheet = true }
                .padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(bl("اشحن أكثر", "Top up more"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    bl("أضف رصيد لحسابك، دفعة لمرة وحدة بدون اشتراك.",
                        "Add balance to your account, one payment, no subscription."),
                    color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                Modifier.size(20.dp), tint = W.muted,
            )
        }

        BalanceHairline()

        // الشحن التلقائي
        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(bl("إعداد إعادة الشحن التلقائي", "Auto-recharge setup"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        bl(
                            "لما ينزل رصيدك للحد اللي بتختاره، بنفتحلك شراء الشحن تلقائيًا لتأكيده.",
                            "When your balance drops to your chosen level, we open the top-up purchase automatically for you to confirm.",
                        ),
                        color = W.muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = v.autoRechargeEnabled,
                    onCheckedChange = { on -> save(JSONObject().put("autoRechargeEnabled", on)) },
                    enabled = !saving && !preview,
                    colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color),
                )
            }
            if (v.autoRechargeEnabled) {
                Text(
                    bl("لما يصير رصيدي", "When my balance reaches"), color = W.muted, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                )
                BalanceChips(
                    options = listOf(5.0, 10.0, 20.0, 50.0).map { it to bl("${fmtCostPoints(it)} نقطة", "${fmtCostPoints(it)} pts") },
                    selected = v.autoRechargeThresholdPoints,
                    enabled = !saving && !preview,
                ) { save(JSONObject().put("autoRechargeThresholdPoints", it)) }
                Text(
                    bl("اشحن", "Top up"), color = W.muted, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                )
                BalanceChips(
                    options = TOPUPS.map { t ->
                        val price = Billing.prices[t.id]?.takeIf { it.isNotBlank() } ?: "$${t.usd}"
                        t.id to bl("${t.points} نقطة · $price", "${t.points} pts · $price")
                    },
                    selected = v.autoRechargeTopupId,
                    enabled = !saving && !preview,
                ) { save(JSONObject().put("autoRechargeTopupId", it)) }
            }
        }

        BalanceHairline()

        // حد الإنفاق الشهري
        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(bl("حد الإنفاق الشهري", "Monthly spend limit"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        if (v.monthlySpendLimitPoints > 0) bl(
                            "صرفت ${fmtCostPoints(v.monthSpentPoints)} من ${fmtCostPoints(v.monthlySpendLimitPoints)} نقطة هالشهر، وباقيلك ${fmtCostPoints(v.monthlyLimitRemainingPoints ?: 0.0)}.",
                            "You've spent ${fmtCostPoints(v.monthSpentPoints)} of ${fmtCostPoints(v.monthlySpendLimitPoints)} points this month, ${fmtCostPoints(v.monthlyLimitRemainingPoints ?: 0.0)} left.",
                        ) else bl(
                            "سقف لإنفاقك الشهري بالنقاط، وبنوقف الخصم لما توصله. بلا حدود لما يكون مطفي.",
                            "A cap on your monthly point spend; charging stops when you reach it. No limit while it's off.",
                        ),
                        color = W.muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                if (v.monthlySpendLimitPoints <= 0) {
                    Text(bl("بلا حدود", "No limit"), color = W.muted, fontSize = 13.sp)
                    Spacer(Modifier.width(10.dp))
                }
                Switch(
                    checked = v.monthlySpendLimitPoints > 0,
                    onCheckedChange = { on ->
                        val target = if (on) (limitText.toDoubleOrNull()?.takeIf { it > 0 } ?: 100.0) else 0.0
                        if (on) limitText = fmtCostPoints(target)
                        save(JSONObject().put("monthlySpendLimitPoints", target))
                    },
                    enabled = !saving && !preview,
                    colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color),
                )
            }
            if (v.monthlySpendLimitPoints > 0) {
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(W.zinc100)) {
                    val share = (v.monthSpentPoints / v.monthlySpendLimitPoints).toFloat().coerceIn(0f, 1f)
                    if (share > 0f) Box(Modifier.fillMaxWidth(share).fillMaxHeight().clip(CircleShape).background(NajeAccent.color))
                }
                Spacer(Modifier.height(14.dp))
                BalanceChips(
                    options = listOf(50.0, 100.0, 200.0, 500.0).map { it to bl("${fmtCostPoints(it)} نقطة", "${fmtCostPoints(it)} pts") },
                    selected = v.monthlySpendLimitPoints,
                    enabled = !saving && !preview,
                ) { limitText = fmtCostPoints(it); save(JSONObject().put("monthlySpendLimitPoints", it)) }
                Row(
                    Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(bl("حد مخصص (نقطة)", "Custom limit (points)"), fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            limitText.toDoubleOrNull()?.takeIf { it > 0 }?.let {
                                save(JSONObject().put("monthlySpendLimitPoints", it))
                            }
                        },
                        enabled = !saving && !preview && (limitText.toDoubleOrNull() ?: 0.0) > 0,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(W.ink, W.inverse),
                    ) { Text(bl("حفظ", "Save"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        if (saving) Text(bl("عم نحفظ…", "Saving…"), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 14.dp))
        if (saveFailed) Text(
            bl("ما قدرنا نحفظ. جرّب مرة ثانية.", "Couldn't save. Try again."),
            color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 14.dp),
        )
    }

    if (topUpSheet) {
        ModalBottomSheet(
            onDismissRequest = { topUpSheet = false },
            containerColor = W.groupedBg,
            dragHandle = { NajeGrabber() },
        ) {
          androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides Lang.layoutDirection,
          ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text(bl("اشحن أكثر", "Top up more"), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                bl("أضف رصيد لحسابك عشان تتجنب أي انقطاع غير متوقع للخدمة. دفعة لمرة وحدة، بدون اشتراك، وبينضاف فوق رصيدك وبيضل 3 شهور.",
                    "Add balance to avoid any unexpected interruption. One payment, no subscription; it adds on top of your balance and lasts 3 months."),
                color = W.muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp),
            )
            Spacer(Modifier.height(14.dp))
            val busy = Billing.busy.value
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TOPUPS.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { t ->
                            val on = t.id == selectedTopup
                            val price = Billing.prices[t.id]?.takeIf { it.isNotBlank() } ?: "$${t.usd}"
                            Column(
                                Modifier.weight(1f).clip(CircleShape)
                                    .background(if (on) NajeAccent.color else W.zinc100)
                                    .border(1.dp, if (on) Color.Transparent else W.line.copy(alpha = .6f), CircleShape)
                                    .clickable(enabled = busy == null) { selectedTopup = t.id }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    price,
                                    color = if (on) NajeAccent.onColor else Ink,
                                    fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                                )
                                Text(
                                    bl("${t.points} نقطة", "${t.points} points"),
                                    color = if (on) NajeAccent.onColor.copy(alpha = .85f) else W.muted,
                                    fontSize = 12.sp, maxLines = 1,
                                )
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(W.ink)
                    .then(if (busy != null) Modifier.alpha(.5f) else Modifier)
                    .clickable(enabled = busy == null) {
                        if (!preview) Billing.buy(Billing.activityOf(ctx), selectedTopup)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (busy == selectedTopup) bl("بانتظار تأكيد الشراء…", "Waiting for purchase confirmation…")
                    else bl("اشحن الآن", "Top up now"),
                    color = W.inverse, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            Billing.status.value?.let {
                Text(it, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
            }
          }
        }
    }
}

@Composable
private fun BalanceHairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .7f)))
}

@Composable
private fun <T> BalanceChips(
    options: List<Pair<T, String>>,
    selected: T,
    enabled: Boolean,
    onPick: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (value, label) ->
                    val on = value == selected
                    Box(
                        Modifier.weight(1f).clip(CircleShape)
                            .background(if (on) NajeAccent.color else W.zinc100)
                            .border(1.dp, if (on) Color.Transparent else W.line.copy(alpha = .6f), CircleShape)
                            .clickable(enabled = enabled && !on) { onPick(value) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label, color = if (on) NajeAccent.onColor else Ink,
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun previewBalanceSettings() = BalanceSettingsView(
    balance = 60.0, freeBalance = 10.0, extraBalance = 50.0,
    autoRechargeEnabled = true, autoRechargeThresholdPoints = 10.0,
    autoRechargeTopupId = "topup10", autoRechargeDue = false,
    monthlySpendLimitPoints = 100.0, monthSpentPoints = 35.0,
    monthlyLimitRemainingPoints = 65.0,
)
