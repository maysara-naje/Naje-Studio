package com.qelva.naje

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.android.billingclient.api.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.security.MessageDigest
import kotlin.coroutines.resume

/**
 * Google Play Billing — the ONLY payment path on Android (Play policy).
 * Packs are monthly auto-renewing SUBSCRIPTIONS (t425u): product naje_<plan>_monthly, base plan `monthly`.
 * Flow: launchBillingFlow (offer token) → onPurchasesUpdated → POST /api/play/subscription/verify (server reads
 * purchases.subscriptionsv2, grants the plan's points as a lot that expires 3 months later, once per orderId,
 * acknowledges) → client acknowledge as a fallback. Subscriptions are acknowledged, never consumed.
 * On every connect: owned subscriptions go to /api/play/sync (renewals, lapses) and unfinished old one-time
 * purchases (naje_<plan>, INAPP) still go to /api/play/verify so nothing paid is ever lost.
 */
object Billing : PurchasesUpdatedListener {
    /** tier id → Play product id (see PLAY_PRODUCTS.md) */
    val PRODUCT_OF = mapOf(
        "lite" to "naje_lite_monthly", "core" to "naje_core_monthly", "pro" to "naje_pro_monthly", "ultra" to "naje_ultra_monthly",
        "design_lite" to "naje_design_lite_monthly", "design_pro" to "naje_design_monthly", "design" to "naje_design_monthly",
        "dev_lite" to "naje_dev_monthly", "dev_pro" to "naje_dev_pro_monthly", "dev" to "naje_dev_monthly")
    /** Subscription SKUs with a deterministic preview price. Production reads whatever Play returns. */
    private val KNOWN_IN_PLAY = setOf("naje_lite_monthly", "naje_core_monthly", "naje_pro_monthly", "naje_ultra_monthly", "naje_dev_monthly", "naje_design_monthly")
    /** Cache hint only (localized price / preview text). Never use this to hide the buy button: Play is the authority. */
    fun hasStoreProduct(pkgId: String): Boolean {
        val pid = PRODUCT_OF[pkgId] ?: TOPUP_OF[pkgId] ?: return false
        if (PreviewFlags.preview) return pid in KNOWN_IN_PLAY
        return pid !in missing && details.containsKey(pid)
    }

    /** Old one-time products: only to finish purchases made before subscriptions. */
    private val LEGACY_INAPP = setOf("naje_lite", "naje_core", "naje_pro", "naje_ultra", "naje_dev", "naje_design")
    /** One-time top-ups (INAPP consumables) → credited by /api/play/verify as a 3-month lot, then consumed. */
    val TOPUP_OF = mapOf("topup5" to "naje_topup_5", "topup10" to "naje_topup_10", "topup15" to "naje_topup_15", "topup20" to "naje_topup_20")
    const val BASE_PLAN = "monthly"
    private val RANK = mapOf("lite" to 1, "core" to 2, "pro" to 3, "ultra" to 4)
    /** Server wallet (/api/play/sync, /api/points/wallet): balance, next expiry, subscriptions with renewal dates. */
    val wallet = mutableStateOf<JSONObject?>(null)
    /** productId → purchase token of subscriptions this Play account owns. */
    private val ownedSubs = mutableMapOf<String, String>()
    private val offerToken = mutableMapOf<String, String>()
    val prices = mutableStateMapOf<String, String>()          // pkg id → localized Play price
    val status = mutableStateOf<String?>(null)                 // last user-visible result
    val busy = mutableStateOf<String?>(null)                   // pkg id being bought
    private var client: BillingClient? = null
    @Volatile var hapticView: android.view.View? = null
    private val details = mutableMapOf<String, ProductDetails>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var appCtx: Context? = null
    @Volatile private var ready = false
    @Volatile private var lastSetupCode = BillingClient.BillingResponseCode.SERVICE_DISCONNECTED
    @Volatile private var lastQueryCode = BillingClient.BillingResponseCode.OK
    /** Play's own debug text for the last failure — shown (short) so a tester can tell us the exact reason. */
    @Volatile private var lastDebug: String = ""
    /** product ids Play reported as not fetchable (not created / not active / not available to this account) */
    private val missing = mutableSetOf<String>()
    private var connecting: CompletableDeferred<Int>? = null
    /** Kept for the billing-unavailable preview only. Production never sets this; every country sees Subscribe and Play itself accepts or rejects the purchase. */
    val regionBlocked = mutableStateOf(false)
    /** ISO-3166 alpha-2 Play country from getBillingConfigAsync, when Play gives it. */
    val country = mutableStateOf<String?>(null)
    private fun loadCountry() { val c = client ?: return
        runCatching { c.getBillingConfigAsync(GetBillingConfigParams.newBuilder().build()) { r, cfg ->
            if (r.responseCode == BillingClient.BillingResponseCode.OK) cfg?.countryCode?.takeIf { it.isNotBlank() }?.let { cc ->
                scope.launch { country.value = cc.uppercase() } } } } }

    fun init(ctx: Context) {
        if (client != null) return
        appCtx = ctx.applicationContext
        client = BillingClient.newBuilder(ctx.applicationContext).setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection().build()
        scope.launch { if (connect() == BillingClient.BillingResponseCode.OK) { loadCountry(); loadProducts(); recover() } }
    }

    /** Connects (or reuses a live connection). Up to 3 tries with backoff; returns the last setup response code. */
    private suspend fun connect(): Int {
        val c = client ?: return BillingClient.BillingResponseCode.SERVICE_DISCONNECTED
        if (ready && c.isReady) return BillingClient.BillingResponseCode.OK
        connecting?.let { return it.await() }
        val d = CompletableDeferred<Int>(); connecting = d
        var code = BillingClient.BillingResponseCode.SERVICE_DISCONNECTED
        for (attempt in 0 until 3) {
            // startConnection may never call back on a broken Play service — never hang buy()/init() on it.
            code = withTimeoutOrNull(CONNECT_TIMEOUT_MS) {
                suspendCancellableCoroutine { k ->
                    var done = false
                    c.startConnection(object : BillingClientStateListener {
                        override fun onBillingSetupFinished(r: BillingResult) { ready = r.responseCode == BillingClient.BillingResponseCode.OK
                            if (!ready) lastDebug = r.debugMessage.orEmpty()
                            android.util.Log.i("NajeBilling", "setup code=${r.responseCode} debug=${r.debugMessage}"); if (!done && k.isActive) { done = true; k.resume(r.responseCode) } }
                        override fun onBillingServiceDisconnected() { ready = false; if (!done && k.isActive) { done = true; k.resume(BillingClient.BillingResponseCode.SERVICE_DISCONNECTED) } }
                    })
                }
            } ?: BillingClient.BillingResponseCode.SERVICE_DISCONNECTED
            lastSetupCode = code
            if (code == BillingClient.BillingResponseCode.OK || code == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE) break
            delay(800L * (attempt + 1))
        }
        connecting = null; d.complete(code); return code
    }

    private suspend fun loadProducts() {
        val c = client ?: return
        val params = QueryProductDetailsParams.newBuilder().setProductList(PRODUCT_OF.values.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.SUBS).build() }).build()
        val (code, list, unfetched) = suspendCancellableCoroutine { k -> c.queryProductDetailsAsync(params) { r, res ->
            if (r.responseCode != BillingClient.BillingResponseCode.OK) lastDebug = r.debugMessage.orEmpty()
            else if (res.unfetchedProductList.isNotEmpty()) lastDebug = res.unfetchedProductList.joinToString { "${it.productId}:${it.statusCode}" }
            k.resume(Triple(r.responseCode, res.productDetailsList, res.unfetchedProductList.map { it.productId })) } }
        lastQueryCode = code
        runCatching { val tp = QueryProductDetailsParams.newBuilder().setProductList(TOPUP_OF.values.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build() }).build()
            val tl = suspendCancellableCoroutine { k -> c.queryProductDetailsAsync(tp) { _, res -> k.resume(res.productDetailsList) } }
            tl.forEach { d -> details[d.productId] = d; TOPUP_OF.entries.firstOrNull { it.value == d.productId }?.let { prices[it.key] = d.oneTimePurchaseOfferDetails?.formattedPrice ?: "" } } }
        if (code == BillingClient.BillingResponseCode.OK) { missing.clear(); missing.addAll(unfetched) }
        android.util.Log.i("NajeBilling", "query code=$code got=${list.map { it.productId }} unfetched=$unfetched")
        list.forEach { d -> details[d.productId] = d; missing.remove(d.productId)
            // The base plan `monthly` without an extra offer; its last pricing phase is the recurring monthly price.
            val offers = d.subscriptionOfferDetails.orEmpty().filter { it.basePlanId == BASE_PLAN }
            val o = offers.firstOrNull { it.offerId == null } ?: offers.firstOrNull()
            if (o != null) offerToken[d.productId] = o.offerToken
            PRODUCT_OF.entries.firstOrNull { it.value == d.productId }?.let { prices[it.key] = o?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice ?: "" } }
    }

    /** Reload product details when the plans screen opens: a transient Play/network failure must not keep the
     *  buy buttons in a stale "not loaded" state. The button stays live either way; this only refreshes prices. */
    fun refreshStore() {
        if (client == null) return
        scope.launch {
            if (connect() != BillingClient.BillingResponseCode.OK) return@launch
            if (details.isEmpty() || lastQueryCode != BillingClient.BillingResponseCode.OK || missing.isNotEmpty()) loadProducts()
        }
    }

    /** Explicit user retry after a failed product query (the quiet hint under the Subscribe button). */
    fun retryStore() {
        if (client == null) return
        scope.launch { if (connect() == BillingClient.BillingResponseCode.OK) loadProducts() }
    }

    private fun installedFromPlay(): Boolean = runCatching {
        val ctx = appCtx ?: return true
        val src = if (android.os.Build.VERSION.SDK_INT >= 30) ctx.packageManager.getInstallSourceInfo(ctx.packageName).installingPackageName
            else @Suppress("DEPRECATION") ctx.packageManager.getInstallerPackageName(ctx.packageName)
        src == "com.android.vending"
    }.getOrDefault(true)

    /** The real reason the buy can't start, in the user's language. Every branch maps exactly one Play response code;
     *  unknown codes keep the number + Play's debug text so nothing is mislabelled as "Play not available". */
    private fun reason(code: Int, productId: String?): String {
        val fromPlay = installedFromPlay()
        val base = when {
            !fromPlay -> tr(R.string.bill_not_from_play)
            code == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> tr(R.string.bill_no_billing)          // account country / payments not supported
            code == BillingClient.BillingResponseCode.NETWORK_ERROR -> tr(R.string.bill_network)
            code == BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE || code == BillingClient.BillingResponseCode.SERVICE_DISCONNECTED -> tr(R.string.bill_unavailable)
            code == BillingClient.BillingResponseCode.ITEM_UNAVAILABLE || (productId != null && productId in missing) -> tr(R.string.bill_not_found)
            code == BillingClient.BillingResponseCode.DEVELOPER_ERROR -> tr(R.string.bill_dev_error)
            code == BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED -> tr(R.string.bill_old_play)
            code == BillingClient.BillingResponseCode.ERROR -> tr(R.string.bill_play_error)
            else -> tr(R.string.bill_code, code)
        }
        val dbg = lastDebug.trim().take(90)
        return base + "\n" + tr(R.string.bill_detail, code) + (if (dbg.isNotEmpty()) " · $dbg" else "")
    }

    /** Account binding: Play stores sha256(uid); the server rejects a token whose obfuscatedAccountId isn't the caller's. */
    fun accountHash(uid: String) = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray()).joinToString("") { "%02x".format(it) }

    /** Compose Dialog content gets a ContextThemeWrapper, not the Activity: walk baseContext until we reach it. */
    fun activityOf(ctx: Context?): Activity? { var c = ctx
        while (c != null) { if (c is Activity) return c; c = (c as? android.content.ContextWrapper)?.baseContext }
        return null }

    /** Bumped on every buy and on every onPurchasesUpdated so a stale watchdog never touches a newer purchase. */
    @Volatile private var buyGen = 0
    private var watchdog: Job? = null
    private const val SHEET_TIMEOUT_MS = 20_000L
    /** One startConnection attempt never waits longer than this (finding 8: no callback must hang buy()/init()). */
    internal const val CONNECT_TIMEOUT_MS = 10_000L

    fun buy(activity: Activity?, pkgId: String) {
        val uid = Backend.uid ?: run { fail(tr(R.string.bill_login)); return }
        val pid = PRODUCT_OF[pkgId] ?: TOPUP_OF[pkgId] ?: run { fail(tr(R.string.bill_code, -1)); return }
        // Sideloaded APK: Play won't sell to it, so say so now instead of hanging on a flow that never shows.
        if (!installedFromPlay()) { fail(tr(R.string.bill_not_from_play)); return }
        if (activity == null) { fail(tr(R.string.bill_no_activity)); return }
        watchdog?.cancel(); val gen = ++buyGen
        busy.value = pkgId; status.value = null
        scope.launch { try {
            val code = connect()
            if (code != BillingClient.BillingResponseCode.OK) { fail(reason(code, null)); return@launch }
            if (details[pid] == null) loadProducts()
            val d = details[pid] ?: run {
                fail(reason(if (lastQueryCode != BillingClient.BillingResponseCode.OK) lastQueryCode else BillingClient.BillingResponseCode.ITEM_UNAVAILABLE, pid)); return@launch }
            val c = client ?: run { fail(reason(BillingClient.BillingResponseCode.SERVICE_DISCONNECTED, pid)); return@launch }
            suspend fun launched(r: BillingResult) {
                if (r.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
                    recover(); busy.value = null
                    if (status.value == null) status.value = if (Lang.en) "This purchase is already on the account." else "هذا الشراء موجود على الحساب."
                    return
                }
                if (r.responseCode != BillingClient.BillingResponseCode.OK) { if (r.debugMessage.isNotBlank()) lastDebug = r.debugMessage; fail(reason(r.responseCode, pid)); return }
                lastLaunchCode = r.responseCode; armWatchdog(activity, pkgId, gen)
            }
            if (pid in TOPUP_OF.values) {
                launched(c.launchBillingFlow(activity, BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build()))
                    .setObfuscatedAccountId(accountHash(uid)).build()))
                return@launch
            }
            val tok = offerToken[pid] ?: run { fail(reason(BillingClient.BillingResponseCode.ITEM_UNAVAILABLE, pid)); return@launch }
            val flow = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).setOfferToken(tok).build()))
                .setObfuscatedAccountId(accountHash(uid))
            // One main plan at a time: switching replaces the current one. Up = now at the full new price (its points
            // are granted with the new order); down = from the next renewal. Dev/Design run beside any plan.
            RANK[pkgId]?.let { newRank -> PRODUCT_OF.entries.firstOrNull { (k, v) -> RANK[k] != null && k != pkgId && ownedSubs[v] != null }?.let { (k, v) ->
                flow.setSubscriptionUpdateParams(BillingFlowParams.SubscriptionUpdateParams.newBuilder().setOldPurchaseToken(ownedSubs[v]!!)
                    .setSubscriptionReplacementMode(if (newRank > (RANK[k] ?: 0)) BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.CHARGE_FULL_PRICE
                        else BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.DEFERRED).build()) } }
            launched(c.launchBillingFlow(activity, flow.build()))
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("NajeBilling", "buy failed", e); lastDebug = (e.message ?: e.javaClass.simpleName)
            if (gen == buyGen) fail(reason(BillingClient.BillingResponseCode.ERROR, pid)) } }
    }

    @Volatile private var lastLaunchCode = BillingClient.BillingResponseCode.OK

    /** launchBillingFlow said OK but Play may still never show its sheet. After ~20s with no onPurchasesUpdated, if our
     *  activity is in front (resumed = no Play sheet over it), un-stick the buttons and say why. While the sheet is up
     *  (activity paused) we keep waiting so a slow payer isn't interrupted. */
    private fun armWatchdog(activity: Activity, pkgId: String, gen: Int) {
        watchdog?.cancel(); sheetEverHidUs = false
        watchdog = scope.launch {
            delay(SHEET_TIMEOUT_MS)
            var resumedSince = 0L
            while (gen == buyGen && busy.value == pkgId) {
                val resumed = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.currentState
                    ?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ?: true
                if (activity.isFinishing || activity.isDestroyed) { busy.value = null; return@launch }
                if (resumed) {
                    if (resumedSince == 0L) resumedSince = System.currentTimeMillis()
                    if (System.currentTimeMillis() - resumedSince >= 2_500L || !sheetEverHidUs) {
                        android.util.Log.w("NajeBilling", "no Play sheet after ${SHEET_TIMEOUT_MS}ms for $pkgId (launch code=$lastLaunchCode)")
                        val dbg = lastDebug.trim().take(90)
                        fail(tr(R.string.bill_no_sheet) + "\n" + tr(R.string.bill_detail, lastLaunchCode) + (if (dbg.isNotEmpty()) " · $dbg" else ""))
                        return@launch
                    }
                } else { resumedSince = 0L; sheetEverHidUs = true }
                delay(1_000L)
            }
        }
    }
    @Volatile private var sheetEverHidUs = false

    /** Every failure is visible: status text above the plans AND a toast, since the user is usually scrolled down to the button. */
    private fun fail(msg: String) {
        watchdog?.cancel(); watchdog = null
        busy.value = null; status.value = msg; hapticView?.let { Haptic.reject(it) }
        val ctx = hapticView?.context ?: appCtx ?: return
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            runCatching { android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show() } }
    }

    override fun onPurchasesUpdated(r: BillingResult, purchases: MutableList<Purchase>?) {
        buyGen++; watchdog?.cancel(); watchdog = null
        if (r.responseCode != BillingClient.BillingResponseCode.OK && r.debugMessage.isNotBlank()) lastDebug = r.debugMessage
        when (r.responseCode) {
            BillingClient.BillingResponseCode.OK -> if (purchases.isNullOrEmpty()) busy.value = null else purchases.forEach { p -> scope.launch { handle(p) } }
            BillingClient.BillingResponseCode.USER_CANCELED -> busy.value = null
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> scope.launch { recover() }
            else -> fail(reason(r.responseCode, null))
        }
    }

    @Volatile private var recovering = false

    /** A Play purchases query counts only when its response code is OK; anything else (e.g. NETWORK_ERROR
     *  with an empty list) must never wipe local state. */
    internal fun purchasesQueryOk(code: Int) = code == BillingClient.BillingResponseCode.OK

    private suspend fun recover() {
        val c = client ?: return
        if (!c.isReady) return
        recovering = true
        try {
            val inapp = suspendCancellableCoroutine { k -> c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()) { r, l -> k.resume(r.responseCode to l) } }
            if (purchasesQueryOk(inapp.first)) {
                inapp.second.filter { it.products.any { p -> p in LEGACY_INAPP || p in TOPUP_OF.values } }.forEach { handle(it) }
            } else lastDebug = "purchases(INAPP) code=${inapp.first}"
            val subq = suspendCancellableCoroutine { k -> c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()) { r, l -> k.resume(r.responseCode to l) } }
            if (purchasesQueryOk(subq.first)) {
                ownedSubs.clear(); subq.second.forEach { p -> p.products.firstOrNull()?.let { ownedSubs[it] = p.purchaseToken } }
                subq.second.filter { !it.isAcknowledged }.forEach { handle(it) }
            } else lastDebug = "purchases(SUBS) code=${subq.first}"
            sync()
        } finally { recovering = false }
    }

    /** App launch / renewal check: the server re-reads every subscription token (renewals grant once per orderId). */
    suspend fun sync() {
        if (Backend.uid == null) return
        runCatching { withContext(Dispatchers.IO) { Backend.call("/api/play/sync", JSONObject().put("purchaseTokens", org.json.JSONArray(ownedSubs.values.toList()))) } }
            .onSuccess { j -> j.optJSONObject("wallet")?.let { wallet.value = it } }
    }
    fun refreshWallet() { scope.launch { if (client?.isReady == true) recover() else sync() } }

    private suspend fun handle(p: Purchase) {
        if (p.purchaseState == Purchase.PurchaseState.PENDING) { busy.value = null; status.value = tr(R.string.bill_pending); return }
        if (p.purchaseState != Purchase.PurchaseState.PURCHASED) { busy.value = null; return }
        if (p.products.none { it in LEGACY_INAPP || it in TOPUP_OF.values }) { handleSub(p); return }
        val res = runCatching { withContext(Dispatchers.IO) { Backend.call("/api/play/verify", JSONObject().put("productId", p.products.firstOrNull()).put("purchaseToken", p.purchaseToken).put("orderId", p.orderId)) } }
        busy.value = null
        res.onSuccess { j ->
            val st = j.optString("status")
            if (st in setOf("credited", "already_credited")) {
                when (p.products.firstOrNull()) {
                    "naje_design" -> BrandAccess.specialist = (BrandAccess.specialist + "design_pro").distinct()
                    "naje_dev" -> BrandAccess.specialist = (BrandAccess.specialist + "dev_lite").distinct()
                }
                val pts = j.optInt("points_added")
                val restored = st == "already_credited" || recovering
                status.value = if (restored)
                    (if (Lang.en) "Purchase restored · $pts points" else "استُعيد الشراء · $pts نقطة")
                else tr(R.string.bill_done, pts)
                hapticView?.let { Haptic.confirm(it) }
                // Receipt for settings (§159)
                runCatching {
                    val app = hapticView?.context?.applicationContext
                    if (app != null) Prefs.setLastPurchase(app, p.products.firstOrNull() ?: "", pts, System.currentTimeMillis())
                }
                client?.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { _, _ -> }
            } else status.value = tr(R.string.bill_failed)
        }.onFailure { status.value = tr(R.string.bill_retry) } // not consumed → retried on next launch
    }

    /** The server must confirm the subscription before the client grants anything: an error payload
     *  (e.g. {"error": "invalid_token"}) or an unknown status never unlocks local access. */
    internal fun subscriptionVerifyOk(j: JSONObject): Boolean {
        val errObj = j.optJSONObject("error")
        val err = j.optString("error").takeIf { it.isNotBlank() }
            ?: errObj?.optString("message")?.takeIf { it.isNotBlank() }
            ?: errObj?.optString("code")?.takeIf { it.isNotBlank() }
        if (err != null) return false
        if (j.optBoolean("success", false)) return true
        return when (j.optString("status").lowercase(java.util.Locale.US)) {
            "", "ok", "okay", "success", "active", "activated", "credited", "already_credited",
            "subscribed", "verified", "valid", "acknowledged", "trial", "trialing" -> true
            else -> false
        }
    }

    private suspend fun handleSub(p: Purchase) {
        val pid = p.products.firstOrNull() ?: return
        ownedSubs[pid] = p.purchaseToken
        val res = runCatching { withContext(Dispatchers.IO) { Backend.call("/api/play/subscription/verify", JSONObject().put("productId", pid).put("purchaseToken", p.purchaseToken)) } }
        busy.value = null
        res.onSuccess { j ->
            if (!subscriptionVerifyOk(j)) {
                ownedSubs.remove(pid)
                status.value = j.optString("error").takeIf { it.isNotBlank() } ?: tr(R.string.bill_failed)
                return@onSuccess
            }
            j.optJSONObject("wallet")?.let { wallet.value = it }
            when (pid) {
                "naje_design_monthly" -> BrandAccess.specialist = (BrandAccess.specialist + "design_pro").distinct()
                "naje_design_lite_monthly" -> BrandAccess.specialist = (BrandAccess.specialist + "design_lite").distinct()
                "naje_dev_monthly" -> BrandAccess.specialist = (BrandAccess.specialist + "dev_lite").distinct()
                "naje_dev_pro_monthly" -> BrandAccess.specialist = (BrandAccess.specialist + "dev_pro").distinct()
            }
            val pts = j.optInt("points_added")
            status.value = if (pts > 0) tr(R.string.bill_done, pts) else if (Lang.en) "Subscription is active" else "اشتراكك فعّال"
            hapticView?.let { Haptic.confirm(it) }
            runCatching { val app = hapticView?.context?.applicationContext; if (app != null && pts > 0) Prefs.setLastPurchase(app, pid, pts, System.currentTimeMillis()) }
            // Subscriptions are acknowledged (the server does it; this is the fallback), never consumed.
            // Only after the server confirmed: an explicit error leaves the purchase unacknowledged so it is
            // re-sent on the next launch (Play refunds after 3 days if never acknowledged).
            if (!p.isAcknowledged) client?.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { _ -> }
        }.onFailure { status.value = tr(R.string.bill_retry) } // unacknowledged → re-sent on next launch (Play refunds after 3 days if never acknowledged)
    }

    /** Play's own page to cancel or change a subscription. */
    fun manageUrl(productId: String?) = "https://play.google.com/store/account/subscriptions" + (productId?.let { "?sku=$it&package=com.qelva.naje" } ?: "")
}
object PayGate { var show by androidx.compose.runtime.mutableStateOf(false)
    /** Why the sheet opened: the server's insufficient_balance payload (real estimate + balance), shown on top. */
    var reason by androidx.compose.runtime.mutableStateOf<Insufficient?>(null)
    /** Plan the gate highlights when a feature lock opened it (null = plain balance top-up). */
    var focusPlan by androidx.compose.runtime.mutableStateOf<String?>(null) }
