package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A cheaper tier chosen from the limit card; the owning screen applies it to its own settings.
 * The pending choice is scoped to the screen that offered it (ownerKey to tierId), so it can
 * never leak into another chat/session. Pure take/clear logic is unit-tested ([takeFor]). */
object CheaperModel {
    var target by mutableStateOf<Pair<String, String>?>(null)

    /** How many tier hosts are currently composed; the card hides the button when zero and no callback was given. */
    var hosts by mutableIntStateOf(0)

    /** Takes the pending tier for [key], clearing it. Null when none is pending or it belongs to another screen. */
    fun takeFor(key: String): String? {
        val (id, tier) = target ?: return null
        if (id != key) return null
        target = null
        return tier
    }

    /** Applies a pending choice to the chat settings (hosted by the chat screen). */
    @Composable
    fun Host(key: String, st: GenSettings) {
        DisposableEffect(Unit) { hosts += 1; onDispose { hosts -= 1 } }
        LaunchedEffect(target) {
            takeFor(key)?.let { p ->
                st.textTier = p
                if (st.uiTier !in listOf("lite", "core")) st.uiTier = p
            }
        }
    }

    @Composable fun HostStudio(key: String, onTier: (String) -> Unit) {
        DisposableEffect(Unit) { hosts += 1; onDispose { hosts -= 1 } }
        LaunchedEffect(target) {
            takeFor(key)?.let(onTier)
        }
    }
}

/**
 * Shown instead of a toast when the server refuses a turn for insufficient points/limit.
 * Plain Arabic reason, what is left, a usage bar, and two ways forward.
 */
@Composable fun LimitReachedCard(ins: Insufficient, modifier: Modifier = Modifier, cheaperKey: String? = null, onCheaper: ((String) -> Unit)? = null) {
    var picker by remember { mutableStateOf(false) }
    // The button promises a working path: direct callback, or a scoped pending pick a composed host will consume.
    val canCheapen = onCheaper != null || (cheaperKey != null && CheaperModel.hosts > 0)
    val estimate = ins.estimate.coerceAtLeast(0.0)
    val balance = ins.balance.coerceAtLeast(0.0)
    val botUsage = BotUsageAlertBadge.percentUsed?.takeIf { it.isFinite() && it >= 0.0 }
    val coverage = if (estimate > 0.0) (balance / estimate).coerceIn(0.0, 1.0) else 0.0
    val frac = (botUsage?.div(100.0) ?: coverage).coerceIn(0.0, 1.0).toFloat()
    val reason = when {
        ins.feature == "first_topup" && ins.message.isNotBlank() -> ins.message
        ins.stopped -> if (Lang.en) "We stopped because your points ran out. The work so far is saved." else "وقّفنا لأن رصيدك خلص. الشغل اللي خلص محفوظ."
        else -> if (Lang.en) "Your points don't cover this request." else "رصيدك ما بيكفي هالطلب."
    }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Raised).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Wallet, null, Modifier.size(18.dp), tint = Ink)
            Text(
                if (Lang.en) "You've reached the limit" else "وصلت الحد",
                Modifier.padding(start = 8.dp), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            )
        }
        Text(reason, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
        Text(
            if (Lang.en) {
                if (estimate > 0.0) "Left: ${Insufficient.fmtPts(balance)} points · this request needs about ${Insufficient.fmtPts(estimate)}"
                else "Left: ${Insufficient.fmtPts(balance)} points"
            } else {
                if (estimate > 0.0) "المتبقي: ${Insufficient.fmtPts(balance)} نقطة · هالطلب بحاجة تقريباً إلى ${Insufficient.fmtPts(estimate)}"
                else "المتبقي: ${Insufficient.fmtPts(balance)} نقطة"
            },
            color = Muted, fontSize = 12.sp,
        )
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier.fillMaxWidth(),
            color = Ink,
            trackColor = Field,
        )
        Text(
            when {
                botUsage != null -> if (Lang.en) "Assistant plan usage: ${botUsage.toInt()}%" else "استخدام باقة المساعد: ${botUsage.toInt()}٪"
                estimate > 0.0 -> if (Lang.en) "Your balance covers ${(coverage * 100).toInt()}% of this request." else "رصيدك بغطي ${(coverage * 100).toInt()}٪ من تكلفة هالطلب."
                else -> if (Lang.en) "Your current balance is shown above." else "رصيدك الحالي مكتوب فوق."
            },
            color = Muted, fontSize = 11.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { PayGate.reason = ins; PayGate.show = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp),
            ) { Text(if (Lang.en) "Top up" else "شحن", fontWeight = FontWeight.SemiBold) }
            if (canCheapen) OutlinedButton(
                onClick = { picker = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp),
            ) {
                Icon(Icons.Outlined.TrendingDown, null, Modifier.size(15.dp))
                Text(if (Lang.en) "Cheaper model" else "اختر نموذج أرخص", Modifier.padding(start = 6.dp), fontSize = 12.sp)
            }
        }
    }
    if (picker) {
        val cheaper = TEXT_TIERS.filter { it.id in listOf("lite", "core") }
        AlertDialog(
            onDismissRequest = { picker = false },
            title = { Text(if (Lang.en) "Pick a lighter model" else "اختار نموذج أخف", color = Ink) },
            text = {
                Column {
                    cheaper.forEach { t ->
                        TextButton(
                            onClick = { if (onCheaper != null) onCheaper(t.id) else if (cheaperKey != null) CheaperModel.target = cheaperKey to t.id; picker = false },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(t.label, Modifier.fillMaxWidth(), color = Ink) }
                    }
                }
            },
            confirmButton = { TextButton({ picker = false }) { Text(if (Lang.en) "Cancel" else "إلغاء", color = Ink) } },
            containerColor = Tile,
        )
    }
}
