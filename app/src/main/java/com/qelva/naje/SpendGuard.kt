package com.qelva.naje

import android.content.Context
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Server-side metering compares balance with the real token cost and answers in chat when short. */
object SpendGuard {
    var autoAllow by mutableStateOf(true); var cap by mutableIntStateOf(0) // 0 = no cap
    var mode by mutableStateOf<String?>("auto"); var loaded by mutableStateOf(true)
    var pending by mutableStateOf<(() -> Unit)?>(null); var sheet by mutableStateOf(false)
    suspend fun loadServer(ctx: Context) {
        mode = "auto"; autoAllow = true; loaded = true
    }
    suspend fun setMode(ctx: Context, m: String) {
        mode = m; autoAllow = true; save(ctx)
        runCatching { Backend.put("/v1/me/spend-mode", JSONObject().put("mode", m)) }
    }
    fun holdFirst(task: () -> Unit): Boolean = false
    private fun key() = "spend_" + (Backend.uid ?: "anon")
    fun load(ctx: Context) { cap = ctx.getSharedPreferences(key(), 0).getInt("cap", 0) }
    /** Sign-out wipe: drop any pending prompt and sheet for the previous account. */
    fun clear() { pending = null; sheet = false; cap = 0; autoAllow = true; mode = "auto" }
    fun save(ctx: Context) { ctx.getSharedPreferences(key(), 0).edit().putBoolean("auto", autoAllow).putInt("cap", cap).apply() }
    /** Always returns null; metering and short-balance handling live on the server. */
    fun ask(cost: Double, balance: Double?): String? = null
    /** Short label for cost hints. */
    fun hint() = if (autoAllow) (if (Lang.en) "Auto-approved" else "موافقة تلقائية") + (if (cap > 0) " ≤ $cap" else "") else null
}

@Composable fun SpendSettings(preview: Boolean) {
    Text(
        if (Lang.en) "Naje charges the real token cost and doesn't ask before every task. If your balance runs short it tells you in the chat."
        else "ناجي بيحسب التكلفة الفعلية حسب التوكنز اللي انصرفت، وما بيسألك قبل كل مهمة. إذا رصيدك ما كفى بيحكيلك بالدردشة.",
        color = Muted,
        fontSize = 13.sp,
        lineHeight = 19.sp
    )
}

/** Confirmation dialog used before spending points. */
@Composable fun SpendConfirm(reason: String, short: Boolean, onOk: () -> Unit, onTopUp: () -> Unit, dismiss: () -> Unit) =
    AlertDialog(dismiss, containerColor = Tile, title = { Text(if (Lang.en) "Spend points?" else "نصرف نقاط؟", fontSize = 17.sp) }, text = { Text(reason) },
        confirmButton = { if (short) Button(onTopUp, colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "Top up" else "اشحن") } else Button(onOk, colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "Go ahead" else "يلا") } },
        dismissButton = { TextButton(dismiss) { Text(if (Lang.en) "Cancel" else "إلغاء", color = Ink) } })

@Composable fun SpendConsentSheet(preview: Boolean) {}
