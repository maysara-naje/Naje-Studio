package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "Always allow when balance is enough": skip point-spend confirmations when the balance covers the cost (and the task is under the cap). Stored per account. */
object SpendGuard {
    var autoAllow by mutableStateOf(false); var cap by mutableIntStateOf(0) // 0 = no cap
    private fun key() = "spend_" + (Backend.uid ?: "anon")
    fun load(ctx: Context) { val p = ctx.getSharedPreferences(key(), 0); autoAllow = p.getBoolean("auto", false); cap = p.getInt("cap", 0) }
    fun save(ctx: Context) { ctx.getSharedPreferences(key(), 0).edit().putBoolean("auto", autoAllow).putInt("cap", cap).apply() }
    /** null = go ahead; otherwise the reason to ask first. */
    fun ask(cost: Double, balance: Double?): String? = when {
        balance != null && balance < cost -> if (Lang.en) "Your balance (%.1f) doesn't cover this (%.1f points).".format(balance, cost) else "رصيدك (%.1f) ما بيكفي لهالمهمة (%.1f نقطة).".format(balance, cost)
        !autoAllow -> if (Lang.en) "This will use %.1f points.".format(cost) else "هالمهمة رح تستهلك %.1f نقطة.".format(cost)
        cap > 0 && cost > cap -> if (Lang.en) "This task is above your %d-point cap (%.1f points).".format(cap, cost) else "هالمهمة أكبر من الحد اللي حطيته (%d نقطة): %.1f نقطة.".format(cap, cost)
        else -> null }
    /** Short label for cost hints. */
    fun hint() = if (autoAllow) (if (Lang.en) "Auto-approved" else "موافقة تلقائية") + (if (cap > 0) " ≤ $cap" else "") else null
}

@Composable fun SpendSettings(preview: Boolean) {
    val ctx = LocalContext.current; LaunchedEffect(Unit) { if (preview) { SpendGuard.autoAllow = true; SpendGuard.cap = 50 } else SpendGuard.load(ctx) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(if (Lang.en) "Always allow when balance is enough" else "اسمح دائماً متى توفّر الرصيد", color = Ink, style = MaterialTheme.typography.bodyLarge)
            Text(if (Lang.en) "Naje won't ask before spending points if your balance covers it. It still asks when it doesn't." else "ناجي ما رح يسألك قبل ما يصرف نقاط إذا رصيدك بيكفي، وبيسألك إذا ما كفى.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp) }
        Switch(SpendGuard.autoAllow, { SpendGuard.autoAllow = it; SpendGuard.save(ctx) }, colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = MaterialTheme.colorScheme.background)) }
    if (SpendGuard.autoAllow) {
        Text((if (Lang.en) "Ask me if one task costs more than " else "اسألني إذا مهمة وحدة كلّفت أكتر من ") + (if (SpendGuard.cap == 0) (if (Lang.en) "— (no cap)" else "— (بلا حد)") else "${SpendGuard.cap} " + (if (Lang.en) "points" else "نقطة")), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
        val view = rememberView(); var lastTick by remember { mutableIntStateOf(SpendGuard.cap / 50) }
        Slider(SpendGuard.cap.toFloat(), {
            SpendGuard.cap = (it / 5).toInt() * 5
            val step = SpendGuard.cap / 50
            if (step != lastTick) { Haptic.tick(view); lastTick = step }
        }, onValueChangeFinished = { SpendGuard.save(ctx) }, valueRange = 0f..500f, colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Ink))
    }
}

/** Confirmation dialog used before spending points. */
@Composable fun SpendConfirm(reason: String, short: Boolean, onOk: () -> Unit, onTopUp: () -> Unit, dismiss: () -> Unit) =
    AlertDialog(dismiss, containerColor = Tile, title = { Text(if (Lang.en) "Spend points?" else "نصرف نقاط؟", fontSize = 17.sp) }, text = { Text(reason) },
        confirmButton = { if (short) Button(onTopUp, colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "Top up" else "اشحن رصيد") } else Button(onOk, colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "Go ahead" else "يلا") } },
        dismissButton = { TextButton(dismiss) { Text(if (Lang.en) "Cancel" else "إلغاء", color = Ink) } })
