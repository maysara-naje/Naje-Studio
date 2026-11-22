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
    fun fromObj(o: JSONObject?): String? {
        if (o == null) return null
        val direct = clean(o.optJSONObject("computerUse")?.optString("sessionId"))
            ?: clean(o.optJSONObject("computer_use")?.optString("session_id"))
            ?: clean(o.optString("computerSessionId"))
            ?: clean(o.optString("desktopSessionId"))
            ?: clean(o.optString("computer_session_id"))
            ?: clean(o.optString("desktop_session_id"))
            ?: clean(o.optJSONObject("computer")?.optString("sessionId"))
            ?: clean(o.optJSONObject("computer")?.optString("session_id"))
            ?: clean(o.optJSONObject("computerSession")?.optString("sessionId"))
            ?: clean(o.optJSONObject("computerSession")?.optString("id"))
            ?: clean(o.optJSONObject("computer_session")?.optString("session_id"))
            ?: clean(o.optJSONObject("computer_session")?.optString("id"))
        if (direct != null) return direct
        val kind = o.optString("type").ifBlank { o.optString("event") }.lowercase()
        if (kind in setOf("computer", "computer_session", "computer_started", "computersession", "desktop_session", "desktop_started")) {
            return clean(o.optString("sessionId")) ?: clean(o.optString("session_id"))
        }
        return null
    }
    return fromObj(obj)
        ?: fromObj(obj.optJSONObject("result"))
        ?: fromObj(obj.optJSONObject("turn"))
        ?: fromObj(obj.optJSONObject("data"))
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
 * Active composer pill «الكمبيوتر القوي ✕» shown while toggled ON.
 * Never opens the live desktop screen — only toggles the tool off.
 */
@Composable
fun NajeComputerChip(
    enabled: Boolean,
    onDisable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(W.ink)
                .clickable(onClick = onDisable)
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
                    .size(16.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuX, if (Lang.en) "Disable" else "إيقاف", Modifier.size(11.dp), tint = W.inverse)
            }
        }
    }
}

/**
 * Chat-reply card/button shown when the server actually starts a live Naje Computer session.
 * Tapping opens the full-screen live desktop WebView for that sessionId.
 */
@Composable
fun NajeComputerSessionCard(
    sessionId: String,
    modifier: Modifier = Modifier,
) {
    val sid = sessionId.trim().takeIf { it.isNotBlank() && it != "null" } ?: return
    val dark = IsDark
    val cardShape = RoundedCornerShape(14.dp)
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val bgCol = if (dark) Color(0xFF131620) else Color(0xFFF8FAFC)
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(cardShape)
            .background(bgCol)
            .border(1.dp, borderCol, cardShape)
            .clickable { NajeComputerDesktop.open(sid) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (dark) Color(0xFF18181B) else Color.White)
                .border(1.dp, borderCol, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LuMonitor, null, Modifier.size(17.dp), tint = W.ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF10B981)))
                Text(
                    NajeComputerCopy.label,
                    color = W.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                if (Lang.en) "Live computer session started" else "بدأت جلسة كمبيوتر مباشرة",
                color = W.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(W.ink)
                .clickable { NajeComputerDesktop.open(sid) }
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(LuMonitor, null, Modifier.size(13.dp), tint = W.inverse)
            Text(
                NajeComputerCopy.openDesktopLabel,
                color = W.inverse,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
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
