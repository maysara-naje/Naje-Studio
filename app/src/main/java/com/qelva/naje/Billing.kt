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
 * Google Play Billing — the ONLY payment path on Android (Play policy). Each web package (pkg_5/10/20) maps to a
 * consumable in-app product. Flow: launchBillingFlow → onPurchasesUpdated → POST /api/play/verify (server checks the
 * token with the Android Publisher API, credits points idempotently, consumes) → client consume as a fallback.
 * Unfinished purchases are re-sent on every connect so nothing paid is ever lost.
 */
object Billing : PurchasesUpdatedListener {
    /** tier id → Play product id (see PLAY_PRODUCTS.md) */
    val PRODUCT_OF = mapOf("lite" to "naje_lite", "core" to "naje_core", "pro" to "naje_pro", "ultra" to "naje_ultra", "dev" to "naje_dev", "design" to "naje_design")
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

    fun init(ctx: Context) {
        if (client != null) return
        appCtx = ctx.applicationContext
        client = BillingClient.newBuilder(ctx.applicationContext).setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection().build()
        scope.launch { if (connect() == BillingClient.BillingResponseCode.OK) { loadProducts(); recover() } }
    }

    /** Connects (or reuses a live connection). Up to 3 tries with backoff; returns the last setup response code. */
    private suspend fun connect(): Int {
        val c = client ?: return BillingClient.BillingResponseCode.SERVICE_DISCONNECTED
        if (ready && c.isReady) return BillingClient.BillingResponseCode.OK
        connecting?.let { return it.await() }
        val d = CompletableDeferred<Int>(); connecting = d
        var code = BillingClient.BillingResponseCode.SERVICE_DISCONNECTED
        for (attempt in 0 until 3) {
            code = suspendCancellableCoroutine { k ->
                var done = false
                c.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(r: BillingResult) { ready = r.responseCode == BillingClient.BillingResponseCode.OK
                        if (!ready) lastDebug = r.debugMessage.orEmpty()
                        android.util.Log.i("NajeBilling", "setup code=${r.responseCode} debug=${r.debugMessage}"); if (!done) { done = true; k.resume(r.responseCode) } }
                    override fun onBillingServiceDisconnected() { ready = false; if (!done) { done = true; k.resume(BillingClient.BillingResponseCode.SERVICE_DISCONNECTED) } }
                })
            }
            lastSetupCode = code
            if (code == BillingClient.BillingResponseCode.OK || code == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE) break
            delay(800L * (attempt + 1))
        }
        connecting = null; d.complete(code); return code
    }

    private suspend fun loadProducts() {
        val c = client ?: return
        val params = QueryProductDetailsParams.newBuilder().setProductList(PRODUCT_OF.values.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build() }).build()
        val (code, list, unfetched) = suspendCancellableCoroutine { k -> c.queryProductDetailsAsync(params) { r, res ->
            if (r.responseCode != BillingClient.BillingResponseCode.OK) lastDebug = r.debugMessage.orEmpty()
            else if (res.unfetchedProductList.isNotEmpty()) lastDebug = res.unfetchedProductList.joinToString { "${it.productId}:${it.statusCode}" }
            k.resume(Triple(r.responseCode, res.productDetailsList, res.unfetchedProductList.map { it.productId })) } }
        lastQueryCode = code
        if (code == BillingClient.BillingResponseCode.OK) { missing.clear(); missing.addAll(unfetched) }
        android.util.Log.i("NajeBilling", "query code=$code got=${list.map { it.productId }} unfetched=$unfetched")
        list.forEach { d -> details[d.productId] = d; missing.remove(d.productId)
            PRODUCT_OF.entries.firstOrNull { it.value == d.productId }?.let { prices[it.key] = d.oneTimePurchaseOfferDetails?.formattedPrice ?: "" } }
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

    fun buy(activity: Activity, pkgId: String) {
        val uid = Backend.uid ?: run { status.value = tr(R.string.bill_login); return }
        val pid = PRODUCT_OF[pkgId] ?: return
        busy.value = pkgId; status.value = null
        scope.launch {
            val code = connect()
            if (code != BillingClient.BillingResponseCode.OK) { fail(reason(code, null)); return@launch }
            if (details[pid] == null) loadProducts()
            val d = details[pid] ?: run {
                fail(reason(if (lastQueryCode != BillingClient.BillingResponseCode.OK) lastQueryCode else BillingClient.BillingResponseCode.ITEM_UNAVAILABLE, pid)); return@launch }
            val r = client!!.launchBillingFlow(activity, BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build()))
                .setObfuscatedAccountId(accountHash(uid)).build())
            if (r.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) { recover(); return@launch }
            if (r.responseCode != BillingClient.BillingResponseCode.OK) fail(reason(r.responseCode, pid))
        }
    }

    private fun fail(msg: String) { busy.value = null; status.value = msg; hapticView?.let { Haptic.reject(it) } }

    override fun onPurchasesUpdated(r: BillingResult, purchases: MutableList<Purchase>?) {
        when (r.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases?.forEach { p -> scope.launch { handle(p) } }
            BillingClient.BillingResponseCode.USER_CANCELED -> busy.value = null
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> scope.launch { recover() }
            else -> fail(reason(r.responseCode, null))
        }
    }

    @Volatile private var recovering = false
    private suspend fun recover() {
        val c = client ?: return
        if (!c.isReady) return
        recovering = true
        try {
            val owned = suspendCancellableCoroutine { k -> c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()) { _, l -> k.resume(l) } }
            owned.forEach { handle(it) }
        } finally { recovering = false }
    }

    private suspend fun handle(p: Purchase) {
        if (p.purchaseState == Purchase.PurchaseState.PENDING) { busy.value = null; status.value = tr(R.string.bill_pending); return }
        if (p.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val res = runCatching { withContext(Dispatchers.IO) { Backend.call("/api/play/verify", JSONObject().put("productId", p.products.firstOrNull()).put("purchaseToken", p.purchaseToken).put("orderId", p.orderId)) } }
        busy.value = null
        res.onSuccess { j ->
            val st = j.optString("status")
            if (st in setOf("credited", "already_credited")) {
                if (p.products.firstOrNull() == "naje_design") BrandAccess.specialist = (BrandAccess.specialist + "design").distinct()
                if (p.products.firstOrNull() == "naje_dev") BrandAccess.specialist = (BrandAccess.specialist + "dev").distinct()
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
}
object PayGate { var show by androidx.compose.runtime.mutableStateOf(false)
    /** Why the sheet opened: the server's insufficient_balance payload (real estimate + balance), shown on top. */
    var reason by androidx.compose.runtime.mutableStateOf<Insufficient?>(null) }
