package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject

/** One-time top-ups (t431u): INAPP consumables, 10 points per dollar, each lot expires 3 months after it's added. */
data class TopUp(val id: String, val usd: Int, val points: Int)
val TOPUPS = listOf(TopUp("topup5", 5, 50), TopUp("topup10", 10, 100), TopUp("topup15", 15, 150), TopUp("topup20", 20, 200))

private fun l(ar: String, en: String) = if (Lang.en) en else ar

/** t436u/t437u: plans & balance as its own full screen. Every entry point (Settings row, paywall, «اشحن رصيدك») opens this. */
@Composable fun PlansScreen(onBack: () -> Unit) = Dialog(onBack, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    val window = (LocalContext.current as? android.app.Activity)?.window
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Unit) {
        if (!PreviewFlags.preview) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        Billing.hapticView = view
        onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE); if (Billing.hapticView === view) Billing.hapticView = null }
    }
    Surface(Modifier.fillMaxSize(), color = W.canvas) { Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, l("رجوع", "Back"), tint = W.ink) }
            Text(l("الباقات والرصيد", "Plans & balance"), color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        PlansContent()
    } }
}

@Composable fun PlansContent() {
    LaunchedEffect(Unit) { if (PreviewFlags.preview && Billing.wallet.value == null) Billing.wallet.value = previewWallet() else Billing.refreshWallet() }
    val blocked = Billing.regionBlocked.value || PreviewFlags.screen == "billing-unavailable"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
        PayGate.reason?.let { Spacer(Modifier.height(8.dp)); InsufficientNote(it) }
        WalletHero()
        if (blocked) RegionUnavailableCard()
        Billing.status.value?.let { Text(it, color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
        PlansLabel(l("الباقات الشهرية", "Monthly plans"))
        PACKAGES.forEachIndexed { i, p -> if (i > 0) Hair(); PlanRow(p, blocked, big = true) }
        PlansLabel(l("شحن رصيد", "Top up"))
        Text(l("دفعة لمرة وحدة، بدون اشتراك. النقاط بتخلص بعد ٣ شهور من إضافتها.", "One payment, no subscription. Points expire 3 months after they're added."),
            color = W.muted, fontSize = 13.sp, lineHeight = 20.sp)
        TopUpGrid(blocked)
        PlansLabel(l("باقات متخصصة", "Specialist plans"))
        Text(l("بتنضاف فوق باقتك الحالية بدون ما تغيّر مستواها.", "Added on top of your current plan without changing its level."), color = W.muted, fontSize = 13.sp)
        SPECIALIST_PACKAGES.forEachIndexed { i, p -> if (i > 0) Hair(); PlanRow(p, blocked, big = false) }
        Text(l("الاشتراك بيتجدد تلقائياً كل شهر، وبتقدر تلغيه من Google Play بأي وقت. نقاط كل شهر بتخلص بعد ٣ شهور من إضافتها.",
            "Plans renew automatically each month; cancel anytime in Google Play. Each month's points expire 3 months after they're added."),
            color = W.muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 28.dp))
    }
}

@Composable private fun PlansLabel(t: String) = Text(t, color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 32.dp, bottom = 6.dp))
@Composable private fun Hair() = Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .7f)))

/** Balance as the one big number; expiry and plan status as quiet lines. No box. */
@Composable private fun WalletHero() {
    val w = Billing.wallet.value
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(l("رصيدك", "Your balance"), color = W.muted, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(w?.let { Insufficient.fmtPts(it.optDouble("balance", 0.0)) } ?: "…", color = W.ink, fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = Cairo)
            Text(l(" نقطة", " points"), color = W.muted, fontSize = 15.sp, modifier = Modifier.padding(bottom = 10.dp)) }
        val exp = w?.optLong("nextExpiry", 0L) ?: 0L; val expPts = w?.optDouble("nextExpiryPoints", 0.0) ?: 0.0
        if (exp > 0 && expPts > 0) Text(l("نقاطك بتخلص بتاريخ ${walletDate(exp)} (${Insufficient.fmtPts(expPts)} نقطة)", "${Insufficient.fmtPts(expPts)} points expire on ${walletDate(exp)}"), color = W.row, fontSize = 13.sp)
        val subs = w?.optJSONArray("subscriptions")
        val active = (0 until (subs?.length() ?: 0)).mapNotNull { subs!!.optJSONObject(it) }.filter { it.optBoolean("active") }
        if (active.isEmpty()) Text(l("ما عندك اشتراك هلأ.", "No active plan."), color = W.row, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        active.forEach { s -> val name = (PACKAGES + SPECIALIST_PACKAGES).firstOrNull { it.id == s.optString("plan") }?.name ?: s.optString("plan")
            val renews = s.optLong("renewsAt", 0L); val ends = s.optLong("endsAt", 0L)
            Text(when { renews > 0 -> l("$name · بيتجدد بتاريخ ${walletDate(renews)}", "$name · renews on ${walletDate(renews)}")
                ends > 0 -> l("$name · بينتهي بتاريخ ${walletDate(ends)}", "$name · ends on ${walletDate(ends)}"); else -> name }, color = W.row, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)) }
    }
}

@Composable private fun PlanRow(p: Pkg, blocked: Boolean, big: Boolean) {
    val ctx = LocalContext.current; var open by remember { mutableStateOf(false) }
    val sub = activeSub(p.id); val busy = Billing.busy.value
    Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, color = W.ink, fontSize = if (big) 17.sp else 15.sp, fontWeight = FontWeight.SemiBold)
                    p.badge?.let { Text(it, color = W.icon, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp).clip(CircleShape).background(W.zinc100).padding(horizontal = 8.dp, vertical = 2.dp)) } }
                Text(p.tagline, color = W.muted, fontSize = 13.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text((Billing.prices[p.id]?.takeIf { it.isNotBlank() } ?: "$${p.usd}") + l(" · شهري", " / month"), color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(l("${p.points} نقطة كل شهر", "${p.points} points a month"), color = W.muted, fontSize = 12.sp) }
        }
        (if (open) p.features.drop(1) else p.features.drop(1).take(3)).forEach { f -> Text("·  $f", color = W.row, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp)) }
        if (p.features.size > 4) Text(if (open) l("أقل", "Less") else l("كل المميزات", "All benefits"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        if (sub != null) { Text(sub.optLong("renewsAt", 0L).takeIf { it > 0 }?.let { l("مشترك · بيتجدد بتاريخ ${walletDate(it)}", "Subscribed · renews on ${walletDate(it)}") } ?: l("مشترك · التجديد موقّف", "Subscribed · renewal is off"),
                color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp)); ManageSubscriptionButton(Billing.PRODUCT_OF[p.id]) }
        else if (!blocked) Button({ (ctx as? android.app.Activity)?.let { Billing.buy(it, p.id) } }, Modifier.padding(top = 12.dp).heightIn(min = 40.dp), shape = CircleShape, enabled = busy == null,
            colors = ButtonDefaults.buttonColors(W.ink, W.inverse)) {
            Text(if (busy == p.id) l("بانتظار Google Play…", "Waiting for Google Play…") else l("اشترك عبر Google Play", "Subscribe with Google Play"), fontSize = 13.sp) }
    }
}

@Composable private fun TopUpGrid(blocked: Boolean) {
    val ctx = LocalContext.current; val busy = Billing.busy.value
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { TOPUPS.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { t -> val sh = RoundedCornerShape(16.dp)
            Column(Modifier.weight(1f).clip(sh).border(1.dp, W.line.copy(alpha = .7f), sh)
                .clickable(enabled = !blocked && busy == null) { (ctx as? android.app.Activity)?.let { Billing.buy(it, t.id) } }.padding(16.dp)) {
                Text(Billing.prices[t.id]?.takeIf { it.isNotBlank() } ?: "$${t.usd}", color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(if (busy == t.id) l("بانتظار Google Play…", "Waiting…") else l("${t.points} نقطة", "${t.points} points"), color = W.muted, fontSize = 13.sp)
            } } } } }
}

private fun previewWallet() = JSONObject().put("balance", 137.5).put("nextExpiry", System.currentTimeMillis() + 40L * 86400000).put("nextExpiryPoints", 50)
    .put("subscriptions", JSONArray().put(JSONObject().put("plan", "core").put("active", true).put("renewsAt", System.currentTimeMillis() + 12L * 86400000)))

/** Settings: one quiet row, plan + balance as subtitle. */
@Composable fun PlansSettingsRow() {
    val w = Billing.wallet.value
    val plan = activeSubName(); val bal = w?.let { Insufficient.fmtPts(it.optDouble("balance", 0.0)) }
    SetCard { SetRow(l("الباقات والرصيد", "Plans & balance"), Icons.Outlined.Star,
        listOfNotNull(plan ?: l("بدون اشتراك", "No plan"), bal?.let { l("$it نقطة", "$it points") }).joinToString(" · ")) { PayGate.show = true } }
}
fun activeSubName(): String? { val s = Billing.wallet.value?.optJSONArray("subscriptions") ?: return null
    for (i in 0 until s.length()) { val o = s.optJSONObject(i) ?: continue; if (o.optBoolean("active")) return (PACKAGES + SPECIALIST_PACKAGES).firstOrNull { it.id == o.optString("plan") }?.name }
    return null }
