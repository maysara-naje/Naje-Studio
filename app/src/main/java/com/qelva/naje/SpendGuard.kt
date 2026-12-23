package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Server-side metering compares balance with the real token cost and answers in chat when short.
 * There is intentionally no client-side spend gate: the confirm path (holdFirst/ask + sheets)
 * was removed (dec3 Skills-84) because metering v3 answers short balances on the server. */
object SpendGuard {
    var autoAllow by mutableStateOf(true); var cap by mutableIntStateOf(0) // 0 = no cap
    var mode by mutableStateOf<String?>("auto"); var loaded by mutableStateOf(true)
    suspend fun loadServer(ctx: Context) {
        mode = "auto"; autoAllow = true; loaded = true
    }
    suspend fun setMode(ctx: Context, m: String) {
        mode = m; autoAllow = (m == "auto"); save(ctx)
        runCatching { Backend.put("/v1/me/spend-mode", JSONObject().put("mode", m)) }
    }
    private fun key() = "spend_" + (Backend.uid ?: "anon")
    fun load(ctx: Context) { val p = ctx.getSharedPreferences(key(), 0); cap = p.getInt("cap", 0); autoAllow = p.getBoolean("auto", true) }
    /** Sign-out wipe: reset spend state for the previous account. */
    fun clear() { cap = 0; autoAllow = true; mode = "auto" }
    fun save(ctx: Context) { ctx.getSharedPreferences(key(), 0).edit().putBoolean("auto", autoAllow).putInt("cap", cap).apply() }
    /** Short label for cost hints. */
    fun hint() = if (autoAllow) (Loc.pick("موافقة تلقائية", "Auto-approved")) + (if (cap > 0) " ≤ $cap" else "") else null
}

@Composable fun SpendSettings(preview: Boolean) {
    // Informational by design: metering is server-side (see SpendGuard), so
    // there is no client toggle to offer here — a switch would change nothing.
    Row {
        SetIcon(Icons.Outlined.AccountBalanceWallet)
        Spacer(Modifier.width(12.dp))
        Text(
            Loc.pick("ناجي بيحسب التكلفة الفعلية حسب الاستخدام الفعلي، وما بيسألك قبل كل مهمة. إذا رصيدك ما كفى بيحكيلك بالدردشة.", "Naje charges the real usage cost and doesn't ask before every task. If your balance runs short it tells you in the chat."),
            color = Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

