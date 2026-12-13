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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import org.json.JSONArray
import org.json.JSONObject

/** One-time top-ups (t431u): INAPP consumables, 10 points per dollar, each lot expires 3 months after it's added. */
data class TopUp(val id: String, val usd: Int, val points: Int)
val TOPUPS = listOf(TopUp("topup5", 5, 50), TopUp("topup10", 10, 100), TopUp("topup15", 15, 150), TopUp("topup20", 20, 200))

private fun l(ar: String, en: String) = if (Lang.en) en else ar

/** t436u/t437u: plans & balance as its own full screen. Every entry point (Settings row, paywall, «اشحن رصيدك») opens this. */
@Composable fun PlansScreen(onBack: () -> Unit, focusPlan: String? = null) = Dialog(onBack, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    val window = (LocalContext.current as? android.app.Activity)?.window
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Unit) {
        if (!PreviewFlags.preview) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        Billing.hapticView = view
        onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE); if (Billing.hapticView === view) Billing.hapticView = null }
    }
    val scrim = if (IsDark) Color(0xFF0E0E10) else Color(0xFFE8E8ED)
    Surface(Modifier.fillMaxSize(), color = scrim) { Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, l("رجوع", "Back"), tint = W.ink) }
            Text(l("الباقات والرصيد", "Plans & balance"), color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        PlansContent(focusPlan)
    } }
}

@Composable fun PlansContent(focusPlan: String? = null) {
    LaunchedEffect(Unit) { if (PreviewFlags.preview && Billing.wallet.value == null) Billing.wallet.value = previewWallet() else Billing.refreshWallet() }
    // Re-query Play when the screen opens so a transient failure at launch cannot leave stale/cached prices.
    LaunchedEffect(Unit) { Billing.refreshStore() }
    val blocked = PreviewFlags.screen == "billing-unavailable"
    var tab by remember { mutableStateOf(if (PreviewFlags.preview && PreviewFlags.sub in listOf("designers", "devs")) PreviewFlags.sub else when (focusPlan) { "design_lite", "design_pro" -> "designers"; "dev_lite", "dev_pro" -> "devs"; else -> "all" }) }
    var botUsageOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
        PayGate.reason?.let { Spacer(Modifier.height(8.dp)); InsufficientNote(it) }
        WalletHero()
        WalletDetails()
        if (BotFeatureFlags.botPlansEnabled) {
            BotPlanLimitsCard(
                preview = PreviewFlags.preview,
                onOpenUsage = if (BotFeatureFlags.usageEnabled) ({ botUsageOpen = true }) else null,
            )
        }
        if (blocked) RegionUnavailableCard()
        Billing.status.value?.let { Text(it, color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
        PlansLabel(l("الباقات الشهرية", "Monthly plans"))
        PlanTabs(tab) { tab = it }
        val list = when (tab) { "designers" -> DESIGN_PACKAGES; "devs" -> DEV_PACKAGES; else -> PACKAGES }
        if (tab != "all") Text(PlanCatalog.specialistNote.t,
            color = W.muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 10.dp))
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { list.forEach { p -> PlanRow(p, blocked, p.id == focusPlan) } }
        PlansLabel(l("شحن رصيد", "Top up"))
        Text(l("دفعة لمرة وحدة، بدون اشتراك. النقاط بتخلص بعد 3 شهور من إضافتها.", "One payment, no subscription. Points expire 3 months after they're added."),
            color = W.muted, fontSize = 13.sp, lineHeight = 20.sp)
        TopUpGrid(blocked)
        val ctxPlay = LocalContext.current
        Text(PlanCatalog.renewNote.t,
            color = W.muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 28.dp))
        Text(l("متوفر على Google Play", "Get it on Google Play"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp).clickable { runCatching { ctxPlay.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=com.qelva.naje"))) } })
    }
    if (botUsageOpen && BotFeatureFlags.usageEnabled) {
        BotUsageScreenSheet(preview = PreviewFlags.preview, onOpenPlans = { botUsageOpen = false }) { botUsageOpen = false }
    }
}

@Composable private fun PlanTabs(tab: String, onPick: (String) -> Unit) {
    val items = listOf("all" to PlanCatalog.groupAll.t, "designers" to PlanCatalog.groupDesigners.t, "devs" to PlanCatalog.groupDevs.t)
    val track = if (IsDark) Color(0xFF1A1A1D) else Color.White
    val line = if (IsDark) Color.White.copy(0.10f) else Color(0x1409090B)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp).shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(if (IsDark) 0.28f else 0.04f), spotColor = Color.Black.copy(if (IsDark) 0.28f else 0.04f))
        .clip(RoundedCornerShape(16.dp)).background(track).border(1.dp, line, RoundedCornerShape(16.dp)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        items.forEach { (id, label) ->
            val on = tab == id
            Box(Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(13.dp)).background(if (on) W.ink else Color.Transparent).clickable { onPick(id) }, contentAlignment = Alignment.Center) {
                Text(label, color = if (on) W.inverse else W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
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
        active.forEach { s -> val name = planPkg(s.optString("plan"))?.name ?: s.optString("plan")
            val renews = s.optLong("renewsAt", 0L); val ends = s.optLong("endsAt", 0L)
            Text(when { renews > 0 -> l("$name · بيتجدد بتاريخ ${walletDate(renews)}", "$name · renews on ${walletDate(renews)}")
                ends > 0 -> l("$name · بينتهي بتاريخ ${walletDate(ends)}", "$name · ends on ${walletDate(ends)}"); else -> name }, color = W.row, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)) }
    }
}

@Composable private fun PlanRow(p: Pkg, blocked: Boolean, highlight: Boolean = false) {
    val ctx = LocalContext.current
    val sub = activeSub(p.id) ?: activeSub(when (p.id) { "design_pro" -> "design"; "dev_lite" -> "dev"; else -> "" })
    val busy = Billing.busy.value
    val ready = Billing.hasStoreProduct(p.id)
    val featured = !p.badge.isNullOrBlank()
    val sh = RoundedCornerShape(20.dp)
    val price = Billing.prices[p.id]?.takeIf { it.isNotBlank() } ?: "$${p.usdFallback}"
    val cta = Modifier.fillMaxWidth().padding(top = 14.dp).height(46.dp)
    val ctaShape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().planGlass(sh, featured).then(if (highlight) Modifier.border(2.dp, W.ink, sh) else Modifier).padding(horizontal = 20.dp, vertical = 18.dp)) {
        if (highlight) Text(l("هذه الباقة تفتح الميزة المقفلة", "This plan unlocks the feature"), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 10.dp).clip(RoundedCornerShape(8.dp)).background((if (IsDark) Color.White else Color.Black).copy(alpha = .07f)).padding(horizontal = 10.dp, vertical = 4.dp))
        p.badge?.let { Text(it, color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 10.dp).clip(RoundedCornerShape(8.dp)).background((if (IsDark) Color.White else Color.Black).copy(alpha = .07f)).padding(horizontal = 10.dp, vertical = 4.dp)) }
        Text(p.name, color = W.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(p.tagline, color = W.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 3.dp))
        Text(price, color = W.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFamily = Cairo, modifier = Modifier.padding(top = 10.dp))
        Text(PlanCatalog.pointsLine.t.replace("{points}", p.points.toString()), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        PlanCatalog.plan(p.id)?.takeIf { it.bonus > 0 }?.let { Text(PlanCatalog.bonusLine.t.replace("{bonus}", it.bonus.toString()), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 1.dp)) }
        if (sub != null) {
            Text(sub.optLong("renewsAt", 0L).takeIf { it > 0 }?.let { l("مشترك · بيتجدد بتاريخ ${walletDate(it)}", "Subscribed · renews on ${walletDate(it)}") } ?: l("مشترك · التجديد موقّف", "Subscribed · renewal is off"),
                color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
            ManageSubscriptionButton(Billing.PRODUCT_OF[p.id])
        } else if (!blocked) {
            // Play is the authority on what can be sold: always start the real flow and let it accept or reject.
            Button({ Billing.buy(Billing.activityOf(ctx), p.id) }, cta, shape = ctaShape, enabled = busy == null,
                colors = ButtonDefaults.buttonColors(W.ink, W.inverse)) {
                Text(if (busy == p.id) l("بانتظار Google Play…", "Waiting for Google Play…") else l("اشترك الآن", "Subscribe now"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            if (!ready) Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(l("ما قدرنا نحمّل خيارات الدفع.", "Couldn't load payment options."), color = W.muted, fontSize = 12.sp,
                    lineHeight = 16.sp, modifier = Modifier.weight(1f))
                TextButton({ Billing.retryStore() }) { Text(l("إعادة المحاولة", "Retry"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        val spec = PlanCatalog.plan(p.id)
        if (spec != null) PlanProductList(spec) else Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            p.features.drop(1).forEach { f ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.Check, null, Modifier.padding(top = 1.dp).size(16.dp), tint = W.ink.copy(alpha = .50f))
                    Text(f, color = W.row, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}

@Composable private fun Modifier.planGlass(sh: RoundedCornerShape, featured: Boolean = false): Modifier {
    val dark = IsDark
    val card = if (dark) Color(0xFF2F2F2F) else Color.White
    val edge = when {
        dark -> Color(0xFF3A3A3A)
        featured -> Color(0x2E09090B)
        else -> Color(0x0F09090B)
    }
    if (dark) return this.clip(sh).background(card).border(1.dp, edge, sh)
    val sheen = Brush.linearGradient(listOf(Color.White.copy(if (dark) 0.06f else 0.22f), Color.Transparent), start = Offset(0f, 0f), end = Offset(Float.POSITIVE_INFINITY, 90f))
    val lift = if (featured) 8.dp else 5.dp
    val shade = Color.Black.copy(if (dark) 0.32f else 0.045f)
    return this.shadow(lift, sh, ambientColor = shade, spotColor = shade)
        .clip(sh).background(card).background(sheen).border(1.dp, edge, sh)
}

@Composable private fun TopUpGrid(blocked: Boolean) {
    val ctx = LocalContext.current; val busy = Billing.busy.value
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { TOPUPS.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { t -> val sh = RoundedCornerShape(20.dp)
            Column(Modifier.weight(1f).planGlass(sh)
                .clickable(enabled = !blocked && busy == null) { Billing.buy(Billing.activityOf(ctx), t.id) }.padding(16.dp)) {
                Text(Billing.prices[t.id]?.takeIf { it.isNotBlank() } ?: "$${t.usd}", color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(if (busy == t.id) l("بانتظار Google Play…", "Waiting…") else l("${t.points} نقطة", "${t.points} points"), color = W.muted, fontSize = 13.sp)
            } } } } }
}

/** f13: where the points sit (each live lot and when it expires, straight from /api/points/wallet) and where they went
 *  (the last 30 days of metered usage from /v1/usage, grouped by meter-line family). Nothing estimated: empty data shows nothing. */
@Composable private fun WalletDetails() {
    val w = Billing.wallet.value ?: return
    var open by remember { mutableStateOf(PreviewFlags.sub == "wallet-open") }
    var usage by remember { mutableStateOf<JSONObject?>(null) }
    // A missing/failed usage route must surface the empty state, never a stuck spinner.
    var usageFailed by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open && usage == null && !usageFailed) {
            usage = if (PreviewFlags.preview) previewUsage() else runCatching { JSONObject(Backend.get("/v1/usage?days=30")) }.getOrNull()
            if (usage == null) usageFailed = true
        }
    }
    val lots = w.optJSONArray("lots")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
    Text(if (open) l("إخفاء التفاصيل", "Hide details") else l("وين نقاطي ووين راحت؟", "Where are my points, and where did they go?"),
        color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp).clickable { open = !open }.padding(vertical = 4.dp))
    if (!open) return
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(18.dp)).background(W.card).padding(16.dp)) {
        Text(l("رصيدك على دفعات", "Your balance by batch"), color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (lots.isEmpty()) Text(l("ما في دفعات بتاريخ انتهاء.", "No batches with an expiry date."), color = W.row, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        lots.forEach { lot ->
            val exp = lot.optLong("expiresAt", 0L)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(lotSource(lot.optString("source")), color = W.ink, fontSize = 13.sp)
                    if (exp > 0) Text(l("بتخلص بتاريخ ${walletDate(exp)}", "Expires on ${walletDate(exp)}"), color = W.muted, fontSize = 12.sp) }
                Text(l("${Insufficient.fmtPts(lot.optDouble("points", 0.0))} نقطة", "${Insufficient.fmtPts(lot.optDouble("points", 0.0))} pts"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(14.dp)); Hair()
        Text(l("وين راحت نقاطك (آخر 30 يوم)", "Where your points went (last 30 days)"), color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        val u = usage
        if (u == null && !usageFailed) Text("…", color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        else {
            val groups = spendGroups(u); val total = usageTotal(u)
            if (groups.isEmpty()) Text(l("ما في استهلاك مسجّل بهالفترة.", "No recorded usage in this period."), color = W.row, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            groups.forEach { (k, pts) ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(spendLabel(k), color = W.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(l("${Insufficient.fmtPts(pts)} نقطة", "${Insufficient.fmtPts(pts)} pts"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                if (total > 0) Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(W.line)) {
                    Box(Modifier.fillMaxWidth((pts / total).toFloat().coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(W.ink)) }
            }
            if (total > 0) Text(l("المجموع ${Insufficient.fmtPts(total)} نقطة", "Total ${Insufficient.fmtPts(total)} points"), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            // Run-rate only after 7+ days with recorded usage, and always labelled as an estimate.
            val activeDays = u?.optJSONArray("days")?.let { a -> (0 until a.length()).count { (a.optJSONObject(it)?.optDouble("points", 0.0) ?: 0.0) > 0 } } ?: 0
            val bal = w.optDouble("balance", 0.0)
            if (activeDays >= 7 && total > 0 && bal > 0 && !UserFlags.admin) { val perDay = total / 30.0; val until = System.currentTimeMillis() + (bal / perDay * 86400000).toLong()
                Text(l("على هالمعدل رصيدك بيكفي لحد ${walletDate(until)} (تقدير)", "At this rate your balance lasts until ${walletDate(until)} (estimate)"), color = W.row, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
        }
    }
}

/** Sums every day's byKind and folds meter-line kinds (text_in, video_lite_720p, music_clip…) into their family. Top 4 + the rest. */
internal fun spendGroups(u: JSONObject?): List<Pair<String, Double>> {
    val m = linkedMapOf<String, Double>(); val days = u?.optJSONArray("days") ?: return emptyList()
    for (i in 0 until days.length()) {
        // byKind on current servers, byFeature on older ones (same family folding either way).
        val bk = days.optJSONObject(i)?.optJSONObject("byKind") ?: days.optJSONObject(i)?.optJSONObject("byFeature") ?: continue
        bk.keys().forEach { k -> val fam = k.substringBefore('_'); m[fam] = (m[fam] ?: 0.0) + bk.optDouble(k, 0.0) } }
    val sorted = m.entries.filter { it.value > 0 }.sortedByDescending { it.value }.map { it.key to it.value }
    return if (sorted.size <= 5) sorted else sorted.take(4) + ("other" to sorted.drop(4).sumOf { it.second })
}

/** Total points for the usage window. Primary key first; aliases only fill in when it is absent. */
internal fun usageTotal(u: JSONObject?): Double {
    if (u == null) return 0.0
    for (k in listOf("totalPoints", "total_points", "points")) {
        if (!u.isNull(k)) {
            val v = u.optDouble(k, Double.NaN)
            if (v.isFinite() && v >= 0) return v
        }
    }
    return 0.0
}
internal fun spendLabel(k: String) = when (k) {
    "text", "chat", "agent" -> l("محادثات ونصوص", "Chats and text"); "image" -> l("صور", "Images"); "video", "clip" -> l("فيديو", "Video")
    "music", "audio" -> l("موسيقى وصوت", "Music and audio"); "tts" -> l("تحويل نص لصوت", "Text to speech"); "stt" -> l("تفريغ صوت", "Transcription")
    "live" -> l("مكالمات ناجي لايف", "Naje Live calls"); "search", "web" -> l("بحث", "Search"); "storage" -> l("تخزين", "Storage")
    "embed" -> l("فهرسة الملفات", "File indexing"); "translate" -> l("ترجمة", "Translation"); else -> l("أخرى", "Other") }
private fun lotSource(s: String) = when {
    s.startsWith("play_sub") || s == "google_play_subscription" -> l("نقاط الباقة الشهرية", "Monthly plan points")
    s.startsWith("play_inapp") || s == "google_play" || s == "paypal" -> l("شحن رصيد", "Top-up")
    else -> l("رصيد", "Balance") }
/** Preview fixture for screenshots. Kept parseable by spendGroups/usageTotal (pinned by tests). */
internal fun previewUsage() = JSONObject().put("totalPoints", 41.2).put("days", JSONArray()
    .put(JSONObject().put("byKind", JSONObject().put("text_out", 12.4).put("text_in", 3.1).put("image_hd", 14.0)))
    .put(JSONObject().put("byKind", JSONObject().put("live_audio", 8.5).put("tts_core", 3.2))))

fun previewWallet() = JSONObject().put("balance", 137.5).put("nextExpiry", System.currentTimeMillis() + 40L * 86400000).put("nextExpiryPoints", 50)
    .put("lots", JSONArray().put(JSONObject().put("points", 50).put("source", "play_inapp:naje_topup_5").put("expiresAt", System.currentTimeMillis() + 40L * 86400000))
        .put(JSONObject().put("points", 87.5).put("source", "play_sub:naje_core_monthly").put("expiresAt", System.currentTimeMillis() + 71L * 86400000)))
    .put("subscriptions", JSONArray().put(JSONObject().put("plan", "core").put("active", true).put("renewsAt", System.currentTimeMillis() + 12L * 86400000)))

/**
 * t442u: each plan sits on its own soft card. A gentle diagonal wash (two close tints) plus one faint glow in the
 * leading-top corner, distinct per tier; no border, no shadow. [k] < 1 lightens it (specialist plans, top-ups).
 */
private val WASH_LIGHT = mapOf(
    "lite" to Triple(0xFFEEF6F0, 0xFFF8FAF6, 0xFFDDEFE3),      // sage
    "core" to Triple(0xFFEDF2FA, 0xFFF7F8FC, 0xFFDCE6F7),      // mist blue
    "pro" to Triple(0xFFF2EEFA, 0xFFFAF4F6, 0xFFE6DDF6),       // lavender → blush
    "ultra" to Triple(0xFFF7F0E4, 0xFFF5EFF0, 0xFFF0E2C8),     // champagne → warm stone
    "dev" to Triple(0xFFEDF4F3, 0xFFF7F9F9, 0xFFDCECEA),       // slate teal
    "design" to Triple(0xFFFBF0EA, 0xFFFAF7F5, 0xFFF6E0D4),    // peach clay
    "topup5" to Triple(0xFFF4F6F3, 0xFFFAFAF9, 0xFFE8EEE6),
    "topup10" to Triple(0xFFF2F5F9, 0xFFFAFAFB, 0xFFE4EAF4),
    "topup15" to Triple(0xFFF5F2F9, 0xFFFBFAFB, 0xFFEBE4F4),
    "topup20" to Triple(0xFFF8F4EC, 0xFFFBFAF8, 0xFFF2E8D6),
)
private val WASH_DARK = mapOf(
    "lite" to Triple(0xFF17201A, 0xFF141615, 0xFF1F3326), "core" to Triple(0xFF161B24, 0xFF141518, 0xFF1F2B40),
    "pro" to Triple(0xFF1D1825, 0xFF181518, 0xFF2D2342), "ultra" to Triple(0xFF231E15, 0xFF1A1716, 0xFF3A2E18),
    "dev" to Triple(0xFF152020, 0xFF141717, 0xFF1D3331), "design" to Triple(0xFF251B17, 0xFF1A1716, 0xFF3D271D),
)
@Composable private fun Modifier.tierWash(id: String, k: Float = 1f): Modifier {
    val dark = IsDark
    if (dark) return this.background(W.card)
    val (a, b, g) = (if (dark) WASH_DARK[id] ?: WASH_DARK[when (id) { "topup5" -> "lite"; "topup10" -> "core"; "topup15" -> "pro"; else -> "ultra" }] else WASH_LIGHT[id]) ?: Triple(0xFFF6F6F8, 0xFFFAFAFA, 0xFFEDEDF0)
    val base = W.canvas
    fun mix(c: Long) = lerpColor(base, Color(c), if (dark) k.coerceAtLeast(.6f) else k)
    val ca = mix(a); val cb = mix(b); val cg = mix(g)
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    return this.background(Brush.linearGradient(listOf(ca, cb), start = Offset(if (rtl) Float.POSITIVE_INFINITY else 0f, 0f), end = Offset(if (rtl) 0f else Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)))
        .drawBehind { val r = size.maxDimension * .55f; val c = Offset(if (rtl) size.width else 0f, 0f)
            drawCircle(Brush.radialGradient(listOf(cg.copy(alpha = .9f), cg.copy(alpha = 0f)), center = c, radius = r), radius = r, center = c) }
}
private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))

/** Settings: one quiet row, plan + balance as subtitle. */
@Composable fun PlansSettingsRow() {
    val w = Billing.wallet.value
    val plan = activeSubName(); val bal = w?.let { Insufficient.fmtPts(it.optDouble("balance", 0.0)) }
    SetCard { SetRow(l("الباقات والرصيد", "Plans & balance"), Icons.Outlined.Star,
        listOfNotNull(plan ?: l("بدون اشتراك", "No plan"), bal?.let { l("$it نقطة", "$it points") }).joinToString(" · ")) { PayGate.show = true } }
}
fun activeSubName(): String? { val s = Billing.wallet.value?.optJSONArray("subscriptions") ?: return null
    for (i in 0 until s.length()) { val o = s.optJSONObject(i) ?: continue; if (o.optBoolean("active")) return planPkg(o.optString("plan"))?.name }
    return null }


/** Every product a plan unlocks: name + (i) + one simple line. (i) opens a short explanation sheet. */
@Composable internal fun PlanProductList(spec: PlanSpecUi) {
    var open by remember { mutableStateOf<PlanProduct?>(null) }
    Text(PlanCatalog.included.t, color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        spec.entries.forEach { e ->
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Check, null, Modifier.padding(top = 2.dp).size(16.dp), tint = W.ink.copy(alpha = .55f))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(e.product.name.t, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        PlanInfoDot(PlanCatalog.moreInfo.t.replace("{name}", e.product.name.t)) { open = e.product }
                    }
                    Text(e.detail?.let { e.product.line.t + " " + it.t } ?: e.product.line.t, color = W.row, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
        spec.extras.forEach { x ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.Star, null, Modifier.padding(top = 2.dp).size(16.dp), tint = W.ink.copy(alpha = .55f))
                Text(x.t, color = W.row, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
    open?.let { pr -> PlanProductSheet(pr) { open = null } }
}

@Composable private fun PlanInfoDot(desc: String, onClick: () -> Unit) {
    Box(Modifier.padding(start = 6.dp).size(32.dp).clip(CircleShape).clickable(onClick = onClick).semantics { contentDescription = desc; role = Role.Button }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(18.dp).clip(CircleShape).border(1.3.dp, W.ink.copy(alpha = .55f), CircleShape), contentAlignment = Alignment.Center) {
            Text("i", color = W.ink.copy(alpha = .75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun PlanProductSheet(p: PlanProduct, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = if (IsDark) Color(0xFF1C1C1F) else Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp).testTag("plan_product_sheet")) {
            Text(p.name.t, color = W.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(p.line.t, color = W.muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
            Text(p.info.t, color = W.row, fontSize = 15.sp, lineHeight = 24.sp, modifier = Modifier.padding(top = 16.dp))
            Button(onDismiss, Modifier.fillMaxWidth().padding(top = 24.dp).height(46.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(W.ink, W.inverse)) {
                Text(l("تم", "Got it"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
