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

    fun init(ctx: Context) {
        if (client != null) return
        client = BillingClient.newBuilder(ctx.applicationContext).setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection().build()
        client!!.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(r: BillingResult) { if (r.responseCode == BillingClient.BillingResponseCode.OK) scope.launch { loadProducts(); recover() } }
            override fun onBillingServiceDisconnected() {}
        })
    }

    private suspend fun loadProducts() {
        val c = client ?: return
        val params = QueryProductDetailsParams.newBuilder().setProductList(PRODUCT_OF.values.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build() }).build()
        val list = suspendCancellableCoroutine { k -> c.queryProductDetailsAsync(params) { _, res -> k.resume(res.productDetailsList) } }
        list.forEach { d -> details[d.productId] = d
            PRODUCT_OF.entries.firstOrNull { it.value == d.productId }?.let { prices[it.key] = d.oneTimePurchaseOfferDetails?.formattedPrice ?: "" } }
    }

    /** Account binding: Play stores sha256(uid); the server rejects a token whose obfuscatedAccountId isn't the caller's. */
    fun accountHash(uid: String) = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray()).joinToString("") { "%02x".format(it) }

    fun buy(activity: Activity, pkgId: String) {
        val uid = Backend.uid ?: run { status.value = tr(R.string.bill_login); return }
        val d = details[PRODUCT_OF[pkgId]] ?: run { status.value = tr(R.string.bill_unavailable); scope.launch { loadProducts() }; return }
        busy.value = pkgId
        val r = client!!.launchBillingFlow(activity, BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build()))
            .setObfuscatedAccountId(accountHash(uid)).build())
        if (r.responseCode != BillingClient.BillingResponseCode.OK) { busy.value = null; status.value = (if (Lang.en) "Purchase didn't go through — try again" else "الشراء ما تم — جرّب مرة ثانية"); hapticView?.let { Haptic.reject(it) } }
    }

    override fun onPurchasesUpdated(r: BillingResult, purchases: MutableList<Purchase>?) {
        when (r.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases?.forEach { p -> scope.launch { handle(p) } }
            BillingClient.BillingResponseCode.USER_CANCELED -> busy.value = null
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> scope.launch { recover() }
            else -> { busy.value = null; status.value = (if (Lang.en) "Purchase didn't go through — try again" else "الشراء ما تم — جرّب مرة ثانية"); hapticView?.let { Haptic.reject(it) } }
        }
    }

    @Volatile private var recovering = false
    private suspend fun recover() {
        val c = client ?: return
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
object PayGate { var show by androidx.compose.runtime.mutableStateOf(false) }
