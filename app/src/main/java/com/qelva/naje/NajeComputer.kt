package com.qelva.naje

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Shared client helper & UI primitives for «كمبيوتر ناجي» (Naje Computer) across chats,
 * mirroring web `src/lib/najeComputerClient.ts`.
 *
 * - Eligibility: admin OR any monthly subscription in Billing.wallet with active state
 *   (SUBSCRIPTION_STATE_ACTIVE / SUBSCRIPTION_STATE_IN_GRACE_PERIOD / SUBSCRIPTION_STATE_CANCELED)
 *   and expiryTime > now.
 * - Tapping when ineligible shows an informative toast and opens the existing Plans paywall (PayGate).
 * - Tapping when eligible toggles ON/OFF and shows the enabled toast when turning ON.
 */
private val NAJE_COMPUTER_ACTIVE_SUB_STATES = setOf(
    "SUBSCRIPTION_STATE_ACTIVE",
    "SUBSCRIPTION_STATE_IN_GRACE_PERIOD",
    "SUBSCRIPTION_STATE_CANCELED",
)

fun hasNajeComputerAccess(now: Long = System.currentTimeMillis()): Boolean {
    if (UserFlags.admin || UserTier.isAdmin) return true
    val subs = Billing.wallet.value?.optJSONArray("subscriptions") ?: return false
    for (i in 0 until subs.length()) {
        val s = subs.optJSONObject(i) ?: continue
        val state = s.optString("state")
        val expiry = maxOf(
            s.optLong("expiryTime", 0L),
            s.optLong("renewsAt", 0L),
            s.optLong("endsAt", 0L),
        )
        if (state.isNotBlank()) {
            if (state in NAJE_COMPUTER_ACTIVE_SUB_STATES && expiry > now) return true
        } else if (s.optBoolean("active", false) && (expiry == 0L || expiry > now)) {
            return true
        }
    }
    return false
}

object NajeComputerCopy {
    val label: String
        get() = if (Lang.en) "Naje Computer" else "الكمبيوتر القوي"

    fun hint(active: Boolean, eligible: Boolean): String = when {
        active -> if (Lang.en) "Active · billed per minute from balance" else "مفعّل · بينحسب بالدقيقة من الرصيد"
        eligible -> if (Lang.en) "Run code, browser & files · per minute" else "تشغيل كود ومتصفح وملفات · بالدقيقة من الرصيد"
        else -> if (Lang.en) "Available on any monthly plan" else "متاح لمشتركي أي باقة شهرية"
    }

    val enabledToast: String
        get() = if (Lang.en) {
            "Naje Computer enabled — billed per minute from balance"
        } else {
            "تفعّل الكمبيوتر القوي — بينحسب بالدقيقة من الرصيد"
        }

    val notEligibleToast: String
        get() = if (Lang.en) {
            "Naje Computer is available to monthly subscribers on any plan (billed per minute from balance)."
        } else {
            "الكمبيوتر القوي متاح لمشتركي أي باقة شهرية (وبينحسب بالدقيقة من الرصيد)."
        }

    val openDesktopLabel: String
        get() = if (Lang.en) "Open Computer" else "افتح الكمبيوتر"
}

@Stable
class NajeComputerState {
    var enabled by mutableStateOf(false)
    var sessionId by mutableStateOf<String?>(null)

    val eligible: Boolean
        get() = hasNajeComputerAccess()

    fun toggle(ctx: Context): Boolean {
        if (!eligible) {
            Toast.makeText(ctx, NajeComputerCopy.notEligibleToast, Toast.LENGTH_LONG).show()
            PayGate.reason = null
            PayGate.show = true
            return false
        }
        val next = !enabled
        enabled = next
        if (next) {
            Toast.makeText(ctx, NajeComputerCopy.enabledToast, Toast.LENGTH_SHORT).show()
        }
        return true
    }

    fun turnOff() {
        enabled = false
    }

    fun noteSession(id: String?) {
        val clean = id?.trim()
        if (!clean.isNullOrBlank() && clean != "null") {
            sessionId = clean
        }
    }
}

@Composable
fun rememberNajeComputerState(key: Any? = Unit): NajeComputerState {
    val state = remember(key) { NajeComputerState() }
    LaunchedEffect(Unit) {
        if (!PreviewFlags.preview && Billing.wallet.value == null && Backend.uid != null) {
            Billing.refreshWallet()
        }
    }
    return state
}

/** Extracts a Naje Computer sessionId from any SSE chunk, message, or API response JSON. */
fun extractComputerSessionId(obj: JSONObject?): String? {
    if (obj == null) return null
    fun clean(s: String?): String? = s?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    return clean(obj.optJSONObject("computerUse")?.optString("sessionId"))
        ?: clean(obj.optString("computerSessionId"))
        ?: clean(obj.optString("desktopSessionId"))
        ?: clean(obj.optJSONObject("computer")?.optString("sessionId"))
        ?: clean(obj.optJSONObject("result")?.optJSONObject("computerUse")?.optString("sessionId"))
        ?: clean(obj.optJSONObject("result")?.optString("computerSessionId"))
        ?: clean(obj.optJSONObject("turn")?.optJSONObject("computerUse")?.optString("sessionId"))
        ?: clean(obj.optJSONObject("turn")?.optString("computerSessionId"))
}

/** Builds a MenuRow for ComposerSheet (+ bottom sheet in Brand and studio chats). */
fun najeComputerMenuRow(state: NajeComputerState, ctx: Context): MenuRow = MenuRow(
    icon = LuMonitor,
    title = NajeComputerCopy.label,
    sub = NajeComputerCopy.hint(state.enabled, state.eligible),
    on = state.enabled,
) {
    state.toggle(ctx)
}

/**
 * Active composer chip «كمبيوتر ناجي ✕» (and «افتح الكمبيوتر» button when a live sessionId is known).
 */
@Composable
fun NajeComputerChip(
    enabled: Boolean,
    sessionId: String?,
    onDisable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sid = sessionId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    if (!enabled && sid == null) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (enabled) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.ink)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(LuMonitor, null, Modifier.size(13.dp), tint = W.inverse)
                Text(
                    NajeComputerCopy.label,
                    color = W.inverse,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDisable),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuX, if (Lang.en) "Disable" else "إيقاف", Modifier.size(12.dp), tint = W.inverse)
                }
            }
        }
        if (sid != null) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (IsDark) Color(0xFF18181B) else Color.White)
                    .border(1.dp, if (IsDark) Color(0xFF3F3F46) else Color(0xFFD4D4D8), RoundedCornerShape(12.dp))
                    .clickable { NajeComputerDesktop.open(sid) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(LuMonitor, null, Modifier.size(12.dp), tint = W.ink)
                Text(
                    NajeComputerCopy.openDesktopLabel,
                    color = W.ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Global host state for opening the full-screen live desktop WebView from any chat or card. */
object NajeComputerDesktop {
    var sessionId by mutableStateOf<String?>(null)
    fun open(id: String) {
        val clean = id.trim()
        if (clean.isNotBlank() && clean != "null") {
            sessionId = clean
        }
    }
    fun close() {
        sessionId = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NajeComputerDesktopHost() {
    val sid = NajeComputerDesktop.sessionId ?: return
    Dialog(
        onDismissRequest = { NajeComputerDesktop.close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        NajeComputerDesktopScreen(sessionId = sid, onClose = { NajeComputerDesktop.close() })
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun NajeComputerDesktopScreen(sessionId: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val base = BuildConfig.API_BASE.trimEnd('/')
    val url = remember(sessionId) { "$base/computer/${URLEncoder.encode(sessionId, "UTF-8")}" }
    var authReady by remember(sessionId) { mutableStateOf(false) }
    var token by remember(sessionId) { mutableStateOf<String?>(null) }
    var loading by remember(sessionId) { mutableStateOf(true) }
    var web by remember(sessionId) { mutableStateOf<WebView?>(null) }

    LaunchedEffect(sessionId) {
        token = Backend.idToken()
        authReady = true
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0C))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(Color(0xFF0B0B0C))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, if (Lang.en) "Close" else "إغلاق", tint = Color.White)
            }
            Icon(LuMonitor, null, Modifier.size(18.dp), tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(
                NajeComputerCopy.label,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = {
                val headers = token?.let { mapOf("Authorization" to "Bearer $it") }
                loading = true
                if (headers != null) web?.loadUrl(url, headers) else web?.loadUrl(url)
            }) {
                Icon(LuRotateCw, if (Lang.en) "Reload" else "تحديث", Modifier.size(18.dp), tint = Color.White)
            }
        }
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = Color.White,
                trackColor = Color(0xFF27272A),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (!authReady) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            } else {
                AndroidView(
                    factory = { c ->
                        WebView(c).apply {
                            setBackgroundColor(android.graphics.Color.parseColor("#0B0B0C"))
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean = false
                                override fun onPageFinished(v: WebView, finishedUrl: String?) {
                                    loading = false
                                }
                                override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                                    (view.parent as? android.view.ViewGroup)?.removeView(view)
                                    view.destroy()
                                    return true
                                }
                            }
                            val headers = token?.let { mapOf("Authorization" to "Bearer $it") }
                            if (headers != null) loadUrl(url, headers) else loadUrl(url)
                            web = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { web?.destroy() }
            web = null
        }
    }
}
