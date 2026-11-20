package com.qelva.naje

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Global controller to launch Naje Computer live desktop from any activity chip or screen. */
object ComputerDesktop {
    var open by mutableStateOf(false)
    var sessionId by mutableStateOf<String?>(null)
    var botName by mutableStateOf("ناجي")
    var initialTask by mutableStateOf<String?>(null)
    var mockPhase by mutableStateOf<String?>(null)

    fun openCurrent(sid: String? = null, name: String = "ناجي", task: String? = null) {
        sessionId = sid
        botName = name.ifBlank { "ناجي" }
        initialTask = task
        mockPhase = null
        open = true
    }

    fun close() {
        open = false
        mockPhase = null
    }
}

data class DesktopPendingConfirm(
    val id: String,
    val action: String,
    val explanation: String,
    val reason: String,
)

data class DesktopSessionUi(
    val sessionId: String,
    val state: String,
    val bootPhase: String, // acquiring_machine | opening_screen | live
    val streamReady: Boolean,
    val lock: String, // agent | user
    val billedMinutes: Int = 0,
    val totalPointsCharged: Double = 0.0,
    val intentCaption: String? = null,
    val botName: String = "ناجي",
    val trackpadMode: Boolean = false,
    val ratePointsPerMin: Double = 0.2,
    val startedAt: Long = System.currentTimeMillis(),
    val pendingConfirm: DesktopPendingConfirm? = null,
)

/** HTTP client for CLOUD-COMPUTER-DESKTOP-API.md endpoints. */
object ComputerDesktopApi {
    suspend fun start(surface: String = "desktop", task: String? = null, botName: String = "ناجي"): JSONObject {
        val body = JSONObject().put("surface", surface).put("botName", botName)
        if (!task.isNullOrBlank()) body.put("task", task)
        return Backend.call("/api/computer/desktop/start", body)
    }

    suspend fun status(sessionId: String): JSONObject =
        JSONObject(Backend.get("/api/computer/session/$sessionId").ifBlank { "{}" })

    suspend fun viewToken(sessionId: String, mode: String): JSONObject =
        JSONObject(Backend.get("/api/computer/session/$sessionId/view?mode=$mode").ifBlank { "{}" })

    suspend fun takeover(sessionId: String): JSONObject =
        Backend.call("/api/computer/session/$sessionId/takeover", JSONObject())

    suspend fun handback(sessionId: String): JSONObject =
        Backend.call("/api/computer/session/$sessionId/handback", JSONObject())

    suspend fun screenshot(sessionId: String): JSONObject =
        Backend.call("/api/computer/session/$sessionId/screenshot", JSONObject())

    suspend fun clipboardCopy(sessionId: String): JSONObject =
        Backend.call("/api/computer/session/$sessionId/clipboard", JSONObject().put("action", "copy"))

    suspend fun clipboardPaste(sessionId: String, text: String): JSONObject =
        Backend.call("/api/computer/session/$sessionId/clipboard", JSONObject().put("action", "paste").put("text", text))

    suspend fun recenter(sessionId: String): JSONObject =
        Backend.call("/api/computer/session/$sessionId/recenter", JSONObject())

    suspend fun trackpad(sessionId: String, enabled: Boolean): JSONObject =
        Backend.call("/api/computer/session/$sessionId/trackpad", JSONObject().put("enabled", enabled))

    suspend fun confirm(sessionId: String, decision: String): JSONObject =
        Backend.call("/api/computer/session/$sessionId/confirm", JSONObject().put("decision", decision))

    suspend fun stop(): JSONObject =
        Backend.call("/api/computer/stop", JSONObject())

    fun parseSession(j: JSONObject, fallbackId: String, fallbackBot: String): DesktopSessionUi {
        val pc = j.optJSONObject("pendingConfirmation")?.let { o ->
            DesktopPendingConfirm(
                id = o.optString("id"),
                action = o.optString("action"),
                explanation = o.optString("explanation"),
                reason = o.optString("reason", "hitl_safety"),
            )
        }
        return DesktopSessionUi(
            sessionId = j.optString("sessionId", fallbackId),
            state = j.optString("state", "starting"),
            bootPhase = j.optString("bootPhase", "acquiring_machine"),
            streamReady = j.optBoolean("streamReady", false),
            lock = j.optString("lock", "agent"),
            billedMinutes = j.optInt("billedMinutes", 0),
            totalPointsCharged = j.optDouble("totalPointsCharged", 0.0),
            intentCaption = j.optString("intentCaption").takeIf { it.isNotBlank() && it != "null" },
            botName = j.optString("botName").ifBlank { fallbackBot },
            trackpadMode = j.optBoolean("trackpadMode", false),
            ratePointsPerMin = j.optDouble("ratePointsPerMin", 0.2),
            startedAt = j.optLong("startedAt", System.currentTimeMillis()),
            pendingConfirm = pc,
        )
    }

    fun resolveWsUrl(wsUrl: String): String {
        if (wsUrl.startsWith("ws://") || wsUrl.startsWith("wss://")) return wsUrl
        val base = BuildConfig.API_BASE.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://").trimEnd('/')
        val path = if (wsUrl.startsWith("/")) wsUrl else "/$wsUrl"
        return base + path
    }
}

/** Friendly circular bot orb matching the reference header emblem (`1-boot.jpg`..`5-control-toolbar.jpg`). */
@Composable
private fun DesktopBotOrb() {
    Canvas(Modifier.size(24.dp)) {
        drawCircle(color = Color.White, radius = size.minDimension / 2f)
        drawCircle(color = Color(0xFF141416), radius = 1.9.dp.toPx(), center = Offset(size.width * 0.40f, size.height * 0.40f))
        drawCircle(color = Color(0xFF141416), radius = 1.9.dp.toPx(), center = Offset(size.width * 0.62f, size.height * 0.48f))
    }
}

/**
 * Full-screen Naje Computer Live Desktop viewer matching all 5 reference screenshots:
 * 1) Booting checklist (`الحصول على آلة` / `جارٍ فتح شاشته`) + `تولَّ السيطرة`
 * 2) Live watch mode (`• مباشر`, canvas, `تولَّ السيطرة`, camera screenshot)
 * 3) Control mode toolbar (`⋮`, `?`, `• مباشر`, `كمّل`, keyboard, camera, clipboard)
 * 4) Clipboard popover (`لصق` / `نسخ`)
 * 5) Overflow menu (`وضع لوحة التتبع` ✓ / `إعادة توسيط المؤشر`)
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ComputerDesktopScreen(preview: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPreview = preview || ComputerDesktop.mockPhase != null
    val initialMockPhase = ComputerDesktop.mockPhase ?: if (preview) PreviewFlags.sub.ifBlank { "live" } else "live"

    var sessionId by remember { mutableStateOf(ComputerDesktop.sessionId ?: if (isPreview) "mock_desktop_1" else "") }
    var session by remember {
        mutableStateOf(
            if (isPreview) {
                val live = initialMockPhase != "boot"
                val ctrl = initialMockPhase in listOf("control", "paste", "menu")
                DesktopSessionUi(
                    sessionId = "mock_desktop_1",
                    state = if (live) "running" else "starting",
                    bootPhase = if (live) "live" else "opening_screen",
                    streamReady = live,
                    lock = if (ctrl) "user" else "agent",
                    billedMinutes = 2,
                    totalPointsCharged = 0.4,
                    intentCaption = if (live && !ctrl) "عم يتصفح الصفحة…" else null,
                    botName = ComputerDesktop.botName,
                    trackpadMode = initialMockPhase == "menu",
                    startedAt = System.currentTimeMillis() - 120_000L,
                )
            } else null
        )
    }

    var errorMsg by remember { mutableStateOf<String?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(isPreview && initialMockPhase == "menu") }
    var clipboardOpen by remember { mutableStateOf(isPreview && initialMockPhase == "paste") }
    var helpOpen by remember { mutableStateOf(false) }
    var keyboardOpen by remember { mutableStateOf(false) }
    var typedText by remember { mutableStateOf("") }
    var trackpadOn by remember { mutableStateOf(isPreview && initialMockPhase == "menu") }
    var wsUrl by remember { mutableStateOf<String?>(null) }
    var wsTtlSec by remember { mutableIntStateOf(240) }
    var web by remember { mutableStateOf<WebView?>(null) }

    fun showToast(msg: String) {
        toastMsg = msg
        scope.launch {
            delay(2500)
            if (toastMsg == msg) toastMsg = null
        }
    }

    fun connectWebView(url: String, control: Boolean) {
        wsUrl = url
        val w = web ?: return
        val quoted = JSONObject.quote(url)
        w.evaluateJavascript("window.najeConnect && window.najeConnect($quoted, $control)", null)
    }

    // Intercept Android Back button cleanly — NEVER navigate the remote page
    BackHandler(enabled = true) {
        when {
            menuOpen -> menuOpen = false
            clipboardOpen -> clipboardOpen = false
            keyboardOpen -> keyboardOpen = false
            helpOpen -> helpOpen = false
            else -> onClose()
        }
    }

    // Start desktop session if not already started
    LaunchedEffect(isPreview, sessionId) {
        if (isPreview) return@LaunchedEffect
        if (sessionId.isBlank()) {
            runCatching { ComputerDesktopApi.start("desktop", ComputerDesktop.initialTask, ComputerDesktop.botName) }
                .onSuccess { res ->
                    val sid = res.optString("sessionId")
                    if (sid.isNotBlank()) {
                        sessionId = sid
                        session = ComputerDesktopApi.parseSession(res, sid, ComputerDesktop.botName)
                    } else {
                        errorMsg = "تعذّر تشغيل حاسوب ناجي."
                    }
                }
                .onFailure { e ->
                    val apiErr = e as? ApiError
                    when {
                        apiErr?.code == 403 -> errorMsg = "كمبيوتر ناجي غير مفعّل حالياً."
                        apiErr?.code == 402 -> {
                            PayGate.show = true
                            errorMsg = "كمبيوتر ناجي متاح لمشتركي الباقات الشهرية."
                        }
                        else -> errorMsg = e.message ?: "تعذّر تشغيل حاسوب ناجي."
                    }
                }
        }
    }

    // Poll session status every 2.5s
    LaunchedEffect(isPreview, sessionId) {
        if (isPreview || sessionId.isBlank()) return@LaunchedEffect
        while (true) {
            runCatching { ComputerDesktopApi.status(sessionId) }
                .onSuccess { j ->
                    val parsed = ComputerDesktopApi.parseSession(j, sessionId, ComputerDesktop.botName)
                    session = parsed
                    trackpadOn = parsed.trackpadMode
                }
            delay(2500)
        }
    }

    // Fetch initial view token once live
    LaunchedEffect(isPreview, sessionId, session?.bootPhase) {
        if (isPreview || sessionId.isBlank() || session?.bootPhase != "live" || wsUrl != null) return@LaunchedEffect
        val mode = if (session?.lock == "user") "control" else "view"
        runCatching { ComputerDesktopApi.viewToken(sessionId, mode) }
            .onSuccess { j ->
                val raw = j.optString("wsUrl")
                if (raw.isNotBlank()) {
                    wsTtlSec = j.optInt("expiresInSec", 240)
                    connectWebView(ComputerDesktopApi.resolveWsUrl(raw), mode == "control")
                }
            }
    }

    // Silent token refresh loop before expiry (never steals takeover lock)
    LaunchedEffect(isPreview, sessionId, wsUrl, wsTtlSec, session?.lock) {
        if (isPreview || sessionId.isBlank() || wsUrl == null) return@LaunchedEffect
        val waitMs = ((wsTtlSec - 30).coerceAtLeast(30)) * 1000L
        while (true) {
            delay(waitMs)
            val mode = if (session?.lock == "user") "control" else "view"
            runCatching { ComputerDesktopApi.viewToken(sessionId, mode) }
                .onSuccess { j ->
                    val tok = j.optString("token")
                    if (tok.isNotBlank()) {
                        web?.evaluateJavascript("window.najeRefreshToken && window.najeRefreshToken(${JSONObject.quote(tok)})", null)
                    }
                }
        }
    }

    val isLive = session?.bootPhase == "live"
    val isControl = session?.lock == "user"
    val acquiringDone = session?.bootPhase == "opening_screen" || session?.bootPhase == "live"
    val botName = session?.botName ?: ComputerDesktop.botName

    fun shareScreenshotBytes(bytes: ByteArray) {
        runCatching {
            val dir = java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }
            val file = java.io.File(dir, "naje-desktop-${System.currentTimeMillis()}.jpg")
            file.writeBytes(bytes)
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
            ctx.startActivity(
                android.content.Intent.createChooser(
                    android.content.Intent(android.content.Intent.ACTION_SEND)
                        .setType("image/jpeg")
                        .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    "لقطة شاشة"
                )
            )
        }.onFailure { showToast("تعذّر حفظ لقطة الشاشة") }
    }

    fun doTakeover() {
        if (!isLive || busy) return
        if (isPreview) {
            session = session?.copy(lock = "user", intentCaption = null)
            showToast("أنت تتحكم بالجهاز الآن")
            return
        }
        busy = true
        scope.launch {
            runCatching { ComputerDesktopApi.takeover(sessionId) }
                .onSuccess { j ->
                    session = session?.copy(lock = "user", pendingConfirm = null)
                    val raw = j.optString("wsUrl")
                    if (raw.isNotBlank()) {
                        wsTtlSec = j.optInt("expiresInSec", 240)
                        connectWebView(ComputerDesktopApi.resolveWsUrl(raw), true)
                    } else {
                        web?.evaluateJavascript("window.najeControl && window.najeControl(true)", null)
                    }
                    showToast("أنت تتحكم بالجهاز الآن")
                }
                .onFailure { showToast("تعذّر تولّي السيطرة") }
            busy = false
        }
    }

    fun doHandback() {
        if (busy) return
        menuOpen = false; clipboardOpen = false; keyboardOpen = false
        if (isPreview) {
            session = session?.copy(lock = "agent", intentCaption = "ناجي يكمّل الشغل…")
            showToast("ناجي كمّل الشغل")
            return
        }
        busy = true
        scope.launch {
            runCatching { ComputerDesktopApi.handback(sessionId) }
                .onSuccess { j ->
                    session = session?.copy(lock = "agent")
                    val raw = j.optString("wsUrl")
                    if (raw.isNotBlank()) {
                        wsTtlSec = j.optInt("expiresInSec", 240)
                        connectWebView(ComputerDesktopApi.resolveWsUrl(raw), false)
                    } else {
                        web?.evaluateJavascript("window.najeControl && window.najeControl(false)", null)
                    }
                    showToast("ناجي كمّل الشغل")
                }
                .onFailure { showToast("تعذّر إرجاع السيطرة") }
            busy = false
        }
    }

    fun doScreenshot() {
        if (busy) return
        if (isPreview) {
            showToast("تم حفظ لقطة الشاشة")
            return
        }
        busy = true
        scope.launch {
            runCatching { ComputerDesktopApi.screenshot(sessionId) }
                .onSuccess { j ->
                    val b64 = j.optString("imageBase64")
                    if (b64.isNotBlank()) {
                        val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                        shareScreenshotBytes(bytes)
                    } else {
                        showToast("تعذّر أخذ لقطة الشاشة")
                    }
                }
                .onFailure { showToast("تعذّر أخذ لقطة الشاشة") }
            busy = false
        }
    }

    fun doClipboard(action: String) {
        clipboardOpen = false
        if (!isControl) return
        if (isPreview) {
            showToast(if (action == "paste") "تم اللصق" else "تم النسخ")
            return
        }
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        scope.launch {
            if (action == "paste") {
                val txt = cm?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                if (txt.isBlank()) {
                    showToast("الحافظة فارغة")
                    return@launch
                }
                runCatching { ComputerDesktopApi.clipboardPaste(sessionId, txt) }
                    .onSuccess { showToast("تم اللصق") }
                    .onFailure { showToast("تعذّر اللصق") }
            } else {
                runCatching { ComputerDesktopApi.clipboardCopy(sessionId) }
                    .onSuccess { j ->
                        val txt = j.optString("text")
                        cm?.setPrimaryClip(ClipData.newPlainText("naje", txt))
                        showToast("تم النسخ للحافظة")
                    }
                    .onFailure { showToast("تعذّر النسخ") }
            }
        }
    }

    fun doToggleTrackpad() {
        val next = !trackpadOn
        trackpadOn = next
        menuOpen = false
        web?.evaluateJavascript("window.najeTrackpad && window.najeTrackpad($next)", null)
        if (!isPreview && sessionId.isNotBlank()) {
            scope.launch { runCatching { ComputerDesktopApi.trackpad(sessionId, next) } }
        }
        showToast(if (next) "تم تفعيل وضع لوحة التتبع" else "تم إيقاف وضع لوحة التتبع")
    }

    fun doRecenter() {
        menuOpen = false
        web?.evaluateJavascript("window.najeRecenter && window.najeRecenter()", null)
        if (!isPreview && sessionId.isNotBlank()) {
            scope.launch { runCatching { ComputerDesktopApi.recenter(sessionId) } }
        }
        showToast("تمت إعادة توسيط المؤشر")
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            Modifier
                .fillMaxSize()
                .background(if (isLive) Color.Black else Color(0xFF121212))
                .systemBarsPadding()
                .imePadding()
        ) {
            // Top bar matching 1-boot / 2-live-takeover / 5-control-toolbar
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(Color(0xFF141416))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // RTL Start (physical right): Back arrow
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "رجوع", tint = Color.White)
                }

                // Center: Bot orb + name
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DesktopBotOrb()
                    Spacer(Modifier.width(8.dp))
                    Text(
                        botName,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // RTL End (physical left): Help (?) + Overflow (⋮ in control mode)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { helpOpen = true; menuOpen = false; clipboardOpen = false }) {
                        Icon(Icons.Outlined.HelpOutline, "مساعدة", tint = Color.White)
                    }
                    if (isLive && isControl) {
                        IconButton(onClick = { menuOpen = !menuOpen; clipboardOpen = false }) {
                            Icon(Icons.Outlined.MoreVert, "خيارات التحكم", tint = Color.White)
                        }
                    }
                }
            }

            // Main Stage
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(if (isLive) Color.Black else Color(0xFF121212)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    errorMsg != null -> {
                        Column(
                            Modifier
                                .padding(24.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF1A1A1C))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(errorMsg!!, color = Color.White, fontSize = 15.sp)
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = onClose,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF121212))
                            ) { Text("رجوع", fontWeight = FontWeight.SemiBold) }
                        }
                    }

                    !isLive -> {
                        // Boot Checklist (`1-boot.jpg`)
                        Column(
                            Modifier.padding(horizontal = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (acquiringDone) {
                                    Icon(Icons.Outlined.Check, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                                } else {
                                    CircularProgressIndicator(color = Color.White.copy(alpha = 0.8f), strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(14.dp))
                                Text("الحصول على آلة", color = Color.White.copy(alpha = 0.92f), fontSize = 18.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(color = Color.White.copy(alpha = 0.8f), strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(14.dp))
                                Text("جارٍ فتح شاشته", color = Color.White.copy(alpha = 0.90f), fontSize = 18.sp)
                            }
                        }
                    }

                    else -> {
                        // Live desktop stream (WebView in production, crisp preview card in debug preview mode)
                        if (isPreview) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(Color(0xFFF8FAFC))
                                    .padding(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFE2E8F0))
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("https://naje.qelvaai.com/workspace", color = Color(0xFF334155), fontSize = 11.sp)
                                    }
                                    Text("حاسوب ناجي — سطح المكتب المباشر", color = Color(0xFF0F172A), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Text("معاينة مباشرة للواجهة (1280 × 720)", color = Color(0xFF475569), fontSize = 12.sp)
                                }
                            }
                        } else {
                            AndroidView(
                                factory = { c ->
                                    WebView(c).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        setBackgroundColor(android.graphics.Color.BLACK)
                                        val loader = WebViewAssetLoader.Builder()
                                            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(c))
                                            .build()
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest) =
                                                loader.shouldInterceptRequest(r.url)

                                            override fun shouldOverrideUrlLoading(v: WebView?, r: WebResourceRequest?) = true

                                            override fun onRenderProcessGone(
                                                view: WebView,
                                                detail: android.webkit.RenderProcessGoneDetail
                                            ): Boolean {
                                                (view.parent as? android.view.ViewGroup)?.removeView(view)
                                                view.destroy()
                                                return true
                                            }
                                        }
                                        addJavascriptInterface(object {
                                            @JavascriptInterface
                                            fun onEvent(raw: String) {
                                                post {
                                                    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return@post
                                                    when (obj.optString("type")) {
                                                        "need_token" -> {
                                                            scope.launch {
                                                                val m = if (session?.lock == "user") "control" else "view"
                                                                runCatching { ComputerDesktopApi.viewToken(sessionId, m) }
                                                                    .onSuccess { j ->
                                                                        val u = j.optString("wsUrl")
                                                                        if (u.isNotBlank()) connectWebView(ComputerDesktopApi.resolveWsUrl(u), m == "control")
                                                                    }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }, "NajeDesktop")
                                        val initUrl = wsUrl?.let { java.net.URLEncoder.encode(it, "UTF-8") }.orEmpty()
                                        val ctrlFlag = if (isControl) "1" else "0"
                                        loadUrl("https://appassets.androidplatform.net/assets/novnc/desktop.html?control=$ctrlFlag&url=$initUrl")
                                        web = this
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Floating top pills (physical left: `• مباشر`, physical right: `كمّل` in control mode or intentCaption)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // `• مباشر` pill
                                Row(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xE6161618))
                                        .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("مباشر", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.width(7.dp))
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF5C7CFA)))
                                }

                                if (isControl) {
                                    Button(
                                        onClick = { doHandback() },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF121212)),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text("كمّل", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                } else if (!session?.intentCaption.isNullOrBlank()) {
                                    Box(
                                        Modifier
                                            .widthIn(max = 220.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xD9161618))
                                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            session!!.intentCaption!!,
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Overflow menu popover (`4-menu-trackpad.jpg`) anchored physical top-left
                if (menuOpen && isLive && isControl) {
                    Column(
                        Modifier
                            .align(Alignment.TopEnd) // In RTL, TopEnd is physical top-left!
                            .padding(top = 8.dp, end = 12.dp)
                            .width(256.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0xFF161618))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(26.dp))
                            .padding(vertical = 8.dp)
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { doToggleTrackpad() }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.OpenWith, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("وضع لوحة التتبع", color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            if (trackpadOn) {
                                Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { doRecenter() }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.OpenWith, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("إعادة توسيط المؤشر", color = Color.White, fontSize = 16.sp)
                        }
                    }
                }

                // Clipboard Paste/Copy popover (`3-control-paste-copy.jpg`) anchored above bottom-right buttons
                if (clipboardOpen && isLive && isControl) {
                    Column(
                        Modifier
                            .align(Alignment.BottomStart) // In RTL, BottomStart is physical bottom-right!
                            .padding(bottom = 92.dp, start = 16.dp)
                            .width(240.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0xFF161618))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(26.dp))
                            .padding(vertical = 8.dp)
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { doClipboard("paste") }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Download, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(14.dp))
                            Text("لصق", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { doClipboard("copy") }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(14.dp))
                            Text("نسخ", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Inline IME keyboard bar for Arabic & English typing
                if (keyboardOpen && isLive && isControl) {
                    Row(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 92.dp)
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(Color(0xFF18181B))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = typedText,
                            onValueChange = { typedText = it },
                            placeholder = { Text("اكتب ليصل مباشرة إلى الحاسوب…", color = Color.White.copy(alpha = 0.45f), fontSize = 13.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (typedText.isNotEmpty()) {
                                    web?.evaluateJavascript("window.najeType && window.najeType(${JSONObject.quote(typedText)})", null)
                                    typedText = ""
                                } else {
                                    web?.evaluateJavascript("window.najeKey && window.najeKey('Enter')", null)
                                }
                            }),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            if (typedText.isNotEmpty()) {
                                web?.evaluateJavascript("window.najeType && window.najeType(${JSONObject.quote(typedText)})", null)
                                typedText = ""
                            } else {
                                web?.evaluateJavascript("window.najeKey && window.najeKey('Enter')", null)
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.Send, "إرسال", tint = Color.White)
                        }
                    }
                }

                // Bottom Controls Chrome (physical LTR layout matching screenshots 1, 2, 3, 4, 5)
                if (errorMsg == null) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp)
                        ) {
                            when {
                                !isLive -> {
                                    Button(
                                        onClick = {},
                                        enabled = false,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            disabledContainerColor = Color.White.copy(alpha = 0.90f),
                                            disabledContentColor = Color(0xFF121212)
                                        ),
                                        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
                                        modifier = Modifier.align(Alignment.Center)
                                    ) {
                                        Text("تولَّ السيطرة", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                !isControl -> {
                                    // `2-live-takeover.jpg`: centered white pill + bottom-right Camera circle
                                    Button(
                                        onClick = { doTakeover() },
                                        enabled = !busy,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF121212)),
                                        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
                                        modifier = Modifier.align(Alignment.Center)
                                    ) {
                                        Text("تولَّ السيطرة", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Box(
                                        Modifier
                                            .align(Alignment.CenterEnd)
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1A1A1C))
                                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                            .clickable { doScreenshot() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.PhotoCamera, "لقطة شاشة", tint = Color.White, modifier = Modifier.size(24.dp))
                                    }
                                }

                                else -> {
                                    // `5-control-toolbar.jpg`: bottom-left Keyboard, bottom-right Camera + Clipboard
                                    Box(
                                        Modifier
                                            .align(Alignment.CenterStart)
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(if (keyboardOpen) Color.White else Color(0xFF1A1A1C))
                                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                            .clickable {
                                                keyboardOpen = !keyboardOpen
                                                clipboardOpen = false
                                                menuOpen = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.Keyboard,
                                            "لوحة المفاتيح",
                                            tint = if (keyboardOpen) Color(0xFF121212) else Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Row(
                                        Modifier.align(Alignment.CenterEnd),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF1A1A1C))
                                                .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                                .clickable { doScreenshot() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.PhotoCamera, "لقطة شاشة", tint = Color.White, modifier = Modifier.size(24.dp))
                                        }
                                        Box(
                                            Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(if (clipboardOpen) Color.White else Color(0xFF1A1A1C))
                                                .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                                .clickable {
                                                    clipboardOpen = !clipboardOpen
                                                    menuOpen = false
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.ContentCopy,
                                                "نسخ ولصق",
                                                tint = if (clipboardOpen) Color(0xFF121212) else Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Toast banner
                toastMsg?.let { t ->
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 60.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF222226))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(t, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }

                // HITL Safety Confirmation Sheet
                session?.pendingConfirm?.let { confirm ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(16.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color(0xFF161618))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(26.dp))
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("تأكيد مطلوب قبل المتابعة", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(confirm.explanation, color = Color.White.copy(alpha = 0.82f), fontSize = 14.sp, lineHeight = 20.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { doTakeover() },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF121212)),
                                    modifier = Modifier.weight(1f)
                                ) { Text("تولَّ السيطرة", fontWeight = FontWeight.SemiBold) }
                                if (confirm.reason != "credential_entry") {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                runCatching { ComputerDesktopApi.confirm(sessionId, "confirm") }
                                                session = session?.copy(pendingConfirm = null)
                                            }
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.15f), contentColor = Color.White),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("تأكيد") }
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        runCatching { ComputerDesktopApi.confirm(sessionId, "deny") }
                                        session = session?.copy(pendingConfirm = null)
                                    }
                                }) { Text("رفض", color = Color(0xFFFCA5A5)) }
                            }
                        }
                    }
                }

                // Help & Session Info Sheet (`?` button)
                if (helpOpen) {
                    val elapsedMin = ((System.currentTimeMillis() - (session?.startedAt ?: System.currentTimeMillis())) / 60_000L).toInt().coerceAtLeast(1)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.62f))
                            .clickable { helpOpen = false }
                            .padding(16.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color(0xFF161618))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(26.dp))
                                .clickable(enabled = false) {}
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("حاسوب ناجي", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                IconButton(onClick = { helpOpen = false }) {
                                    Icon(Icons.Outlined.Close, "إغلاق", tint = Color.White.copy(alpha = 0.7f))
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.06f)).padding(12.dp)
                                ) {
                                    Text("المدة", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                                    Text("$elapsedMin دقيقة", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.06f)).padding(12.dp)
                                ) {
                                    Text("سعر الجهاز", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                                    Text("${session?.ratePointsPerMin ?: 0.2} نقطة/دقيقة", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Text(
                                "• اضغط «تولَّ السيطرة» في أي لحظة للتحكم بالماوس والكيبورد.\n• عند إدخال كلمة مرور أو تحقق يتوقف ناجي ويترك التحكم لك.\n• بعد الانتهاء اضغط «كمّل» ليعود ناجي لإكمال المهمة.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                lineHeight = 19.sp
                            )
                            Button(
                                onClick = {
                                    helpOpen = false
                                    scope.launch {
                                        if (!isPreview) runCatching { ComputerDesktopApi.stop() }
                                        onClose()
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0x33EF4444), contentColor = Color(0xFFFECACA)),
                                modifier = Modifier.fillMaxWidth().height(46.dp)
                            ) {
                                Icon(Icons.Outlined.PowerSettingsNew, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("إيقاف الحاسوب", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
