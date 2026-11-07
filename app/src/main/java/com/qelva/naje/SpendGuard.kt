package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import kotlinx.coroutines.launch

/** "Always allow when balance is enough": skip point-spend confirmations when the balance covers the cost (and the task is under the cap). Stored per account. */
object SpendGuard {
    var autoAllow by mutableStateOf(false); var cap by mutableIntStateOf(0) // 0 = no cap
    /** Server choice shared with the web: "auto" | "ask" | null (not chosen yet → the consent sheet shows once). */
    var mode by mutableStateOf<String?>(null); var loaded by mutableStateOf(false)
    /** The task waiting on the first-time choice; it runs (or waits for approval in ask mode) once the user picks. */
    var pending by mutableStateOf<(() -> Unit)?>(null); var sheet by mutableStateOf(false)
    suspend fun loadServer(ctx: Context) {
        val result = runCatching { JSONObject(Backend.get("/v1/me/spend-mode")).optString("mode").takeIf { it == "auto" || it == "ask" } }
        if (result.isFailure) {
            loaded = true
            if (mode == null) { mode = "ask"; autoAllow = false }
            return
        }
        val m = result.getOrNull()
        mode = m; loaded = true
        if (m != null) { autoAllow = m == "auto"; save(ctx) }
    }
    suspend fun setMode(ctx: Context, m: String) {
        mode = m; autoAllow = m == "auto"; save(ctx)
        runCatching { Backend.put("/v1/me/spend-mode", JSONObject().put("mode", m)) }
    }
    /** First charged task and no choice yet: hold it and show the sheet. Returns true when the task was held. */
    fun holdFirst(task: () -> Unit): Boolean {
        if (!loaded || mode != null) return false
        pending = task; sheet = true; return true
    }
    private fun key() = "spend_" + (Backend.uid ?: "anon")
    fun load(ctx: Context) { cap = ctx.getSharedPreferences(key(), 0).getInt("cap", 0) }
    fun save(ctx: Context) { ctx.getSharedPreferences(key(), 0).edit().putBoolean("auto", autoAllow).putInt("cap", cap).apply() }
    /** null = go ahead; otherwise the reason to ask first. */
    fun ask(cost: Double, balance: Double?): String? = when {
        balance != null && balance < cost -> if (Lang.en) "You have %.1f points; this needs %.1f.".format(balance, cost) else "عندك %.1f نقطة؛ هالمهمة بدها %.1f.".format(balance, cost)
        !autoAllow -> if (Lang.en) "This will use %.1f points.".format(cost) else "هالمهمة رح تستهلك %.1f نقطة.".format(cost)
        cap > 0 && cost > cap -> if (Lang.en) "This task is above your %d-point cap (%.1f points).".format(cap, cost) else "هالمهمة أكبر من الحد اللي حطيته (%d نقطة): %.1f نقطة.".format(cap, cost)
        else -> null }
    /** Short label for cost hints. */
    fun hint() = if (autoAllow) (if (Lang.en) "Auto-approved" else "موافقة تلقائية") + (if (cap > 0) " ≤ $cap" else "") else null
}

@Composable fun SpendSettings(preview: Boolean) {
    val ctx = LocalContext.current; LaunchedEffect(Unit) { if (preview) { SpendGuard.autoAllow = true; SpendGuard.cap = 50 } else SpendGuard.load(ctx) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(if (Lang.en) "Always allow when points cover it" else "اسمح دايمًا لما تكفي نقاطك", color = Ink, style = MaterialTheme.typography.bodyLarge)
            Text(if (Lang.en) "Naje won't ask before spending if your points cover it. It still asks when they don't." else "ناجي ما رح يسألك قبل ما يصرف إذا نقاطك بتكفي، وبيسألك إذا ما كفت.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp) }
        val scopeS = rememberCoroutineScope()
        Switch(SpendGuard.autoAllow, { v -> if (preview) SpendGuard.autoAllow = v else scopeS.launch { SpendGuard.setMode(ctx, if (v) "auto" else "ask") } }, colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = MaterialTheme.colorScheme.background)) }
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
        confirmButton = { if (short) Button(onTopUp, colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "Top up" else "اشحن") } else Button(onOk, colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "Go ahead" else "يلا") } },
        dismissButton = { TextButton(dismiss) { Text(if (Lang.en) "Cancel" else "إلغاء", color = Ink) } })

/** First-time spending consent (owner, Oct 31): two choices, stored on the server so web and app agree. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun SpendConsentSheet(preview: Boolean) {
    if (!SpendGuard.sheet) return
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    fun pick(m: String) { scope.launch {
        if (!preview) SpendGuard.setMode(ctx, m) else { SpendGuard.mode = m; SpendGuard.autoAllow = m == "auto" }
        SpendGuard.sheet = false; val t = SpendGuard.pending; SpendGuard.pending = null; t?.invoke() } }
    ModalBottomSheet({ SpendGuard.sheet = false; SpendGuard.pending = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Paper,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(L("كيف بدك ناجي يتعامل مع رصيدك؟", "How should Naje handle your points?"), color = Ink, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, lineHeight = 28.sp)
            Spacer(Modifier.height(16.dp))
            @Composable fun opt(m: String, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String) =
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(Raised)
                    .border(1.dp, Line.copy(alpha = .6f), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { pick(m) }.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, Modifier.size(22.dp), tint = Ink); Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) { Text(title, color = Ink, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                        Spacer(Modifier.height(3.dp)); Text(sub, color = Muted, fontSize = 13.sp, lineHeight = 20.sp) } }
            opt("auto", androidx.compose.material.icons.Icons.Outlined.Bolt, L("خلّي ناجي يشتغل مباشرة", "Let Naje start right away"),
                L("بيبلش فوراً طالما رصيدك بيكفي، وبتشوف التكلفة بعد كل مهمة", "Starts at once while your points cover it; you see the cost after each task"))
            opt("ask", androidx.compose.material.icons.Icons.Outlined.FactCheck, L("اسألني قبل كل مهمة", "Ask me before every task"),
                L("بيوريك التكلفة التقريبية وبيستنى موافقتك", "Shows the estimated cost and waits for your approval"))
            Spacer(Modifier.height(12.dp))
            Text(L("بتقدر تغيّر هاد الخيار أي وقت من الإعدادات", "You can change this any time in Settings"), color = Muted, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
private fun L(ar: String, en: String) = if (Lang.en) en else ar
