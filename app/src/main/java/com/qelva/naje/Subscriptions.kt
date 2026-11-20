package com.qelva.naje

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Levantine month names (شباط، آذار…), the way the app speaks; English uses "3 Feb 2027". */
private val AR_MONTHS = listOf("كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران", "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول")
private val EN_MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
fun walletDate(ms: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    val d = c.get(java.util.Calendar.DAY_OF_MONTH); val m = c.get(java.util.Calendar.MONTH); val y = c.get(java.util.Calendar.YEAR)
    return if (Lang.en) "$d ${EN_MONTHS[m]} $y" else "$d ${AR_MONTHS[m]} $y"
}

/** Active subscription for a plan id (lite/core/…/dev/design) from the server wallet, if any. */
fun activeSub(planId: String): JSONObject? {
    val subs = Billing.wallet.value?.optJSONArray("subscriptions") ?: return null
    for (i in 0 until subs.length()) { val s = subs.optJSONObject(i) ?: continue; if (s.optString("plan") == planId && s.optBoolean("active")) return s }
    return null
}

/** True when the user holds ANY active monthly subscription (or is admin). */
fun hasAnyActiveMonthlySub(): Boolean {
    if (UserFlags.admin) return true
    val subs = Billing.wallet.value?.optJSONArray("subscriptions") ?: return false
    for (i in 0 until subs.length()) {
        val s = subs.optJSONObject(i) ?: continue
        if (s.optBoolean("active")) return true
    }
    return false
}

fun najeComputerTitle(): String = if (Lang.en) "Naje Computer" else "كمبيوتر ناجي"

fun najeComputerSub(active: Boolean, eligible: Boolean = hasAnyActiveMonthlySub()): String = when {
    active -> if (Lang.en) "Active · billed per minute from balance" else "مفعّل · يُحسب بالدقيقة من الرصيد"
    eligible -> if (Lang.en) "Run code, browser & files · per minute" else "تشغيل كود ومتصفح وملفات · بالدقيقة من الرصيد"
    else -> if (Lang.en) "Available on any monthly plan" else "متاح لمشتركي أي باقة شهرية"
}

/** Toggle «كمبيوتر ناجي» from any chat + menu; guides non-subscribers to monthly plans. */
fun toggleNajeComputer(ctx: android.content.Context, current: Boolean, set: (Boolean) -> Unit) {
    if (!hasAnyActiveMonthlySub()) {
        val msg = if (Lang.en) "Naje Computer is available on any monthly plan (billed per minute from balance)."
            else "كمبيوتر ناجي متاح لمشتركي أي باقة شهرية (ويُحسب بالدقيقة من الرصيد)."
        android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
        PayGate.show = true
        return
    }
    val next = !current
    set(next)
    if (next) {
        val msg = if (Lang.en) "Naje Computer enabled · billed per minute from balance"
            else "تم تفعيل كمبيوتر ناجي · يُحسب بالدقيقة من الرصيد"
        android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** Top of the packs sheet: balance, which points expire when, and the plan's renewal date. */
@Composable fun WalletSummary() {
    val w = Billing.wallet.value ?: return
    val lines = mutableListOf<String>()
    val bal = w.optDouble("balance", 0.0)
    lines += if (Lang.en) "Balance: ${Insufficient.fmtPts(bal)} points" else "رصيدك: ${Insufficient.fmtPts(bal)} نقطة"
    val exp = w.optLong("nextExpiry", 0L); val expPts = w.optDouble("nextExpiryPoints", 0.0)
    if (exp > 0 && expPts > 0) lines += if (Lang.en) "${Insufficient.fmtPts(expPts)} of your points expire on ${walletDate(exp)}" else "نقاطك بتخلص بتاريخ ${walletDate(exp)} (${Insufficient.fmtPts(expPts)} نقطة)"
    val subs = w.optJSONArray("subscriptions")
    if (subs != null) for (i in 0 until subs.length()) { val s = subs.optJSONObject(i) ?: continue; if (!s.optBoolean("active")) continue
        val name = planPkg(s.optString("plan"))?.name ?: s.optString("plan")
        val renews = s.optLong("renewsAt", 0L); val ends = s.optLong("endsAt", 0L)
        lines += when {
            renews > 0 -> if (Lang.en) "$name renews on ${walletDate(renews)}" else "$name بيتجدد بتاريخ ${walletDate(renews)}"
            ends > 0 -> if (Lang.en) "$name ends on ${walletDate(ends)} (renewal is off)" else "$name بينتهي بتاريخ ${walletDate(ends)} (التجديد موقّف)"
            else -> name } }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(Raised).padding(12.dp)) {
        lines.forEach { Text(it, color = Ink, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) }
    }
}

/** Shown under a plan: monthly renewal + 3-month expiry, said plainly. */
fun subscriptionTerms(points: Int): String = if (Lang.en)
    "$points points every month. Renews automatically each month; cancel anytime in Google Play. Each month's points expire 3 months after they're added."
else "$points نقطة كل شهر. الاشتراك بيتجدد تلقائياً كل شهر، وبتقدر تلغيه من Google Play بأي وقت. نقاط كل شهر بتخلص بعد ٣ شهور من إضافتها."

@Composable fun ManageSubscriptionButton(productId: String?) {
    val ctx = LocalContext.current
    OutlinedButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Billing.manageUrl(productId)))) } }, Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp), shape = RoundedCornerShape(12.dp)) {
        Text(if (Lang.en) "Manage in Google Play" else "إدارة الاشتراك من Google Play")
    }
}
