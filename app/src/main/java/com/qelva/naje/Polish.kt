package com.qelva.naje

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * One place for haptics so the same event always feels the same (Android haptics principles:
 * system constants, clear not buzzy, stronger only for rarer and more important moments).
 */
object Haptic {
    private fun go(v: View, code: Int) { if (Prefs.hapticsOn) v.performHapticFeedback(code) }
    fun confirm(v: View) = go(v, if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK)
    fun reject(v: View) = go(v, if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    fun tick(v: View) = go(v, HapticFeedbackConstants.CLOCK_TICK)
    fun segment(v: View) = go(v, if (android.os.Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
}

/** One process-wide default-network callback. VALIDATED means the OS probed real internet; a captive portal is not usable. */
object Net {
    var online by mutableStateOf(true)
        private set
    @Volatile private var started = false

    fun ensure(ctx: Context) {
        if (started) return
        synchronized(this) {
            if (started) return
            val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm == null) { started = true; return }
            online = usableNow(cm)
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { online = usable(caps) }
                override fun onLost(network: Network) { online = false }
                override fun onUnavailable() { online = false }
            }
            // Handler overload (API 26) delivers on the main thread. Do not call back into ConnectivityManager from the callback.
            val ok = runCatching { cm.registerDefaultNetworkCallback(cb, Handler(Looper.getMainLooper())) }.isSuccess
            started = ok
            if (!ok) online = true
        }
    }

    private fun usable(caps: NetworkCapabilities): Boolean =
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)

    private fun usableNow(cm: ConnectivityManager): Boolean {
        val n = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(n) ?: return false
        return usable(caps)
    }
}

/** Text the user sent while offline. Pictures and video are never queued — they spend points. One new-chat bucket per type; it is not flushed into an already-open chat. */
object Outbox {
    private fun p(c: Context) = c.getSharedPreferences("naje", Context.MODE_PRIVATE)
    private fun key(chatId: String?, type: String) = chatId ?: "new:${type.ifBlank { "text" }}"
    private fun read(c: Context): JSONArray {
        val s = p(c).getString("outbox_v1", "[]") ?: "[]"
        return runCatching { JSONArray(s) }.getOrElse { JSONArray() }
    }
    private fun write(c: Context, a: JSONArray) { p(c).edit().putString("outbox_v1", a.toString()).commit() }

    fun add(c: Context, chatId: String?, type: String, text: String): Long {
        val arr = read(c)
        val k = key(chatId, type)
        if (arr.length() > 0) {
            val tail = arr.getJSONObject(arr.length() - 1)
            if (tail.optString("k") == k && tail.optString("t") == text) return tail.optLong("id")
        }
        while (arr.length() >= 40) arr.remove(0)
        val id = System.nanoTime()
        arr.put(JSONObject().put("id", id).put("k", k).put("t", text))
        write(c, arr)
        return id
    }

    fun first(c: Context, chatId: String?, type: String): JSONObject? {
        val arr = read(c)
        val k = key(chatId, type)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("k") == k) return o
        }
        return null
    }

    /** A new chat that just received its id keeps the rest of its offline lines. Never call this for a chat the user opened by id. */
    fun adoptNew(c: Context, chatId: String, type: String) {
        if (chatId.isBlank()) return
        val from = key(null, type)
        val arr = read(c)
        var changed = false
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("k") == from) { o.put("k", chatId); changed = true }
        }
        if (changed) write(c, arr)
    }

    fun drop(c: Context, id: Long) {
        val arr = read(c)
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optLong("id") != id) next.put(o)
        }
        if (next.length() != arr.length()) write(c, next)
    }
}

@Composable fun rememberOnline(): State<Boolean> {
    val ctx = LocalContext.current
    SideEffect { Net.ensure(ctx) }
    return remember { derivedStateOf { Net.online } }
}

/**
 * Quiet offline strip: shows only after 2s without a network (no flicker on handovers), says what
 * still works, and on reconnect turns ink for a second before sliding away.
 */
@Composable fun rememberNetworkOnline(): Boolean {
    val ctx = LocalContext.current
    SideEffect { Net.ensure(ctx) }
    return Net.online
}

@Composable fun OfflineStrip(preview: Boolean = false, forced: Boolean? = null) {
    val ctx = LocalContext.current
    val online by rememberOnline()
    val isOn = forced?.let { !it } ?: (preview || online)
    var shownOff by remember { mutableStateOf(forced == true) }
    var back by remember { mutableStateOf(false) }
    LaunchedEffect(isOn) {
        if (!isOn) { kotlinx.coroutines.delay(2000); shownOff = true; back = false }
        else {
            if (!preview) RetryOnReconnect.onReconnect(ctx)
            if (shownOff) { back = true; kotlinx.coroutines.delay(1100); shownOff = false; back = false }
        }
    }
    AnimatedVisibility(shownOff, enter = expandVertically(tween(220)) + fadeIn(tween(220)), exit = shrinkVertically(tween(200)) + fadeOut(tween(160))) {
        Row(Modifier.fillMaxWidth().background(if (back) Ink else Field).padding(horizontal = 16.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
            Icon(if (back) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff, null, Modifier.size(16.dp), tint = if (back) Paper else Ink)
            Spacer(Modifier.width(8.dp))
            Text(if (back) (if (Lang.en) "Back online" else "رجع الاتصال")
                else (if (Lang.en) "No connection. Text you send is kept and goes out when you're back. Pictures and video need the network."
                else "لا يوجد اتصال. النص اللي بتبعتو بينحفظ وبيروح لما ترجع الشبكة. الصور والفيديو بدها نت."),
                color = if (back) Paper else Ink, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Composable fun rememberView(): View = LocalView.current

/** Under each produced file: a real look inside (first PDF page, or the first lines of a text file) before you open or save it. */
@Composable fun LocalFilePreview(url: String) {
    val f = remember(url) { java.io.File(url.removePrefix("file://")) }
    val pdf = f.name.endsWith(".pdf", true)
    val thumb by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, url) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (!pdf) null else runCatching { val r = android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY)); try {
            val p = r.openPage(0); try { val w = 720; val h = (w * p.height / p.width.toFloat()).toInt().coerceAtMost(1100)
                val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(android.graphics.Color.WHITE)
                p.render(b, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); b.asImageBitmapCompat() } finally { p.close() } } finally { r.close() } }.getOrNull() } }
    val head = remember(url) { if (pdf) null else runCatching { f.bufferedReader().useLines { it.take(6).joinToString("\n") } }.getOrNull() }
    when { thumb != null -> androidx.compose.foundation.Image(thumb!!, null, Modifier.fillMaxWidth().heightIn(max = 240.dp).background(Field), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.TopCenter)
        !head.isNullOrBlank() -> Text(head, Modifier.fillMaxWidth().background(Field).padding(14.dp, 10.dp), color = Muted, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 6) }
}

private fun android.graphics.Bitmap.asImageBitmapCompat(): androidx.compose.ui.graphics.ImageBitmap = asImageBitmap()

fun fileMeta(url: String): String { val f = java.io.File(url.removePrefix("file://")); if (!f.exists()) return ""
    val kb = f.length() / 1024.0; val size = if (kb > 1024) "%.1f MB".format(kb / 1024) else "%.0f KB".format(maxOf(kb, 1.0))
    return f.extension.uppercase().ifBlank { "FILE" } + " · " + size }

/** Save a produced file into Downloads (MediaStore on 29+, app files otherwise) and say where it went. */
fun saveToDownloads(ctx: Context, url: String) { val f = java.io.File(url.removePrefix("file://"))
    val ok = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 29) { val cv = android.content.ContentValues().apply { put(android.provider.MediaStore.Downloads.DISPLAY_NAME, f.name); put(android.provider.MediaStore.Downloads.IS_PENDING, 1) }
            val u = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)!!
            ctx.contentResolver.openOutputStream(u)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
            cv.clear(); cv.put(android.provider.MediaStore.Downloads.IS_PENDING, 0); ctx.contentResolver.update(u, cv, null, null) }
        else f.copyTo(java.io.File(ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), f.name), true) }.isSuccess
    android.widget.Toast.makeText(ctx, if (ok) (if (Lang.en) "Saved to Downloads" else "انحفظ في التنزيلات") else (if (Lang.en) "Couldn't save the file" else "ما قدرنا نحفظ الملف"), android.widget.Toast.LENGTH_SHORT).show() }


/** DETAILS §19: chat list has scrolled under the top bar. */
object ChatScroll { var under by mutableStateOf(false) }
object ChatBusy { var msgCount by mutableIntStateOf(0); var transcript by mutableStateOf(""); var generating by mutableStateOf(false) }
/** The composer area floats OVER the message list (transparent around the box); the list pads its end by the dock's measured height so the last message can still be read. */
/** User message bubble: soft grey (never white), in every chat. Naje's bubbles stay as they were. */
val UserBubbleBg: androidx.compose.ui.graphics.Color @Composable get() = if (IsDark) androidx.compose.ui.graphics.Color(0xFF2A2A2E) else androidx.compose.ui.graphics.Color(0xFFECECEE)
class ComposerDock { var px by mutableIntStateOf(0) }
@Composable fun rememberComposerDock() = remember { ComposerDock() }
@Composable fun ComposerDock.inset(): androidx.compose.ui.unit.Dp = with(androidx.compose.ui.platform.LocalDensity.current) { px.toDp() }
fun Modifier.asDock(d: ComposerDock): Modifier = this.fillMaxWidth().onSizeChanged { d.px = it.height }
object ComposerFocus { var tick by mutableIntStateOf(0); fun request() { tick++ } }

@Composable fun PushThread(list: androidx.compose.foundation.lazy.LazyListState, dock: ComposerDock) {
    // Owner note: the box pushes the thread up instead of covering it. The root already applies imePadding, so the
    // keyboard shows up as a smaller viewport; the dock growing (attachments, longer text) is the only other push.
    val viewport = list.layoutInfo.viewportSize.height
    var prevDock by remember { mutableIntStateOf(-1) }
    var prevViewport by remember { mutableIntStateOf(-1) }
    var nearBottom by remember { mutableStateOf(true) }
    LaunchedEffect(list) {
        androidx.compose.runtime.snapshotFlow {
            val li = list.layoutInfo; val last = li.visibleItemsInfo.lastOrNull()
            !list.canScrollForward || (last != null && last.index >= li.totalItemsCount - 1 && last.offset + last.size <= li.viewportEndOffset + 400)
        }.collect { if (!list.isScrollInProgress || it) nearBottom = it }
    }
    LaunchedEffect(dock.px, viewport) {
        if (prevDock >= 0 && prevViewport > 0) {
            val grow = (prevViewport - viewport).coerceAtLeast(0) + (dock.px - prevDock).coerceAtLeast(0)
            if (grow > 1 && nearBottom) list.scrollBy(grow.toFloat())
        }
        prevDock = dock.px; prevViewport = viewport
    }
}


/** DETAILS #294 — composer points pill flashes ink briefly after a charge. */
object ChargeFlash { var until by mutableStateOf(0L); fun pulse() { until = System.currentTimeMillis() + 600 } }

/** DETAILS #289 — logo presence blink when a new reply arrives while returning to foreground. */
object ReplyBlink { var until by mutableStateOf(0L); fun pulse() { until = System.currentTimeMillis() + 900 } }
object PendingReplyBlink { @Volatile private var pending = false; fun arm() { pending = true }; fun take(): Boolean { val p = pending; pending = false; return p } }

/** DETAILS #290 — chats icon ink dot when a background run finishes unseen. */
object RunsDot { var has by mutableStateOf(false) }

/** DETAILS #298 — hairline divider: 0.5dp at 60% Line. */
@Composable fun NajeDivider(modifier: Modifier = Modifier, startInset: Dp = 0.dp) =
    HorizontalDivider(modifier.then(if (startInset > 0.dp) Modifier.padding(start = startInset) else Modifier),
        color = Line.copy(alpha = .6f), thickness = 0.5.dp)


/** DETAILS #194/#195 — Latin digits + FSI/PDI isolation for mixed Arabic/Latin runs. */
fun keepLatn(s: String): String = buildString(s.length) {
    for (c in s) append(when (c) {
        in '\u0660'..'\u0669' -> ('0'.code + (c.code - 0x0660)).toChar()
        in '\u06F0'..'\u06F9' -> ('0'.code + (c.code - 0x06F0)).toChar()
        else -> c
    })
}
fun bidiIsolate(s: String): String = if (s.isBlank()) s else "\u2068${keepLatn(s)}\u2069"

/** Vendor/model names that must never reach the user inside a raw error line. Backstop for [humanError]: [brand] scrubs prose mentions but leaves versioned ids like "gemini-2.5" intact, so a match here shows the human fallback instead. */
private val VENDOR_IN_ERROR = Regex(
    """(?<![\w/])(?:gemini|vertex|imagen|veo|openai|chatgpt|gpt(?:-?\d[\w.]*)?|Muse|claude|anthropic|deepseek|kimi|moonshot|nvidia|gro[kq]|xai|llama|mistral|qwen|elevenlabs|chirp|midjourney|sora|flux|google\s+(?:ai|cloud)|palm|bard|dall-?e|whisper|gemma|lyria|nano[-\s]?banana|جيميني|جيمناي)(?:[\s._-]*\d+(?:\.\d+)?)?(?![\w])""",
    RegexOption.IGNORE_CASE,
)

/** DETAILS #176 — human first line, no codes. */
fun humanError(t: Throwable, fallbackAr: String = "صار شي غلط — جرّب مرة ثانية", fallbackEn: String = "Something went wrong — try again"): String {
    val m = (t as? ApiError)?.message ?: t.message.orEmpty()
    if (Regex("""(?i)billing account|outstanding balance|PERMISSION_DENIED|projects/\d{6,}""").containsMatchIn(m)) {
        return if (Lang.en) "Image and video generation is temporarily paused for service maintenance. Your Naje balance was not charged."
        else "توليد الصور والفيديو متوقّف مؤقتاً لصيانة الخدمة. رصيدك في ناجي ما انخصم."
    }
    // Never surface bots_offline / VM-not-enabled as a chat "connection failed".
    if (m.contains("bots_offline", ignoreCase = true) ||
        Regex("""(?i)vms?\s+not\s+enabled|compute\s+not\s+enabled|الكمبيوتر غير متاح""").containsMatchIn(m)) {
        return if (Lang.en) "Computer isn’t available yet." else "الكمبيوتر غير متاح بعد."
    }
    if ((t as? ApiError)?.code == 402 || m.contains("feature_locked", ignoreCase = true) || m.contains("plan_required", ignoreCase = true)) {
        return if (Lang.en) "This feature is included in a higher plan. Open Plans to upgrade."
        else "هذه الميزة متاحة في باقة أعلى. افتح «الباقات» للترقية."
    }
    return when {
        m.isBlank() -> if (Lang.en) fallbackEn else fallbackAr
        // Bare machine codes (snake_case tokens) are never user-facing.
        Regex("""^[a-z0-9]+(_[a-z0-9]+)+$""").matches(m.trim()) -> if (Lang.en) fallbackEn else fallbackAr
        // Raw HTML error pages (502 Bad Gateway, Cloud Run) are never user-facing.
        m.trimStart().startsWith('<') || Regex("(?i)<(!doctype|html)\\b").containsMatchIn(m) -> if (Lang.en) fallbackEn else fallbackAr
        m.contains('{') || m.contains("\"code\"") -> if (Lang.en) fallbackEn else fallbackAr
        m.firstOrNull()?.isDigit() == true -> if (Lang.en) fallbackEn else fallbackAr
        Regex("""(?i)^(error|code|http)\b""").containsMatchIn(m) -> if (Lang.en) fallbackEn else fallbackAr
        // Never surface a raw upstream line that names a model/provider (many
        // humanError callers show the result directly, without brand()).
        VENDOR_IN_ERROR.containsMatchIn(m) -> if (Lang.en) fallbackEn else fallbackAr
        else -> brand(m).takeIf { !VENDOR_IN_ERROR.containsMatchIn(it) } ?: if (Lang.en) fallbackEn else fallbackAr
    }
}

/** DETAILS #279 — mark clipboard as sensitive on API 33+. */
fun copySensitive(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    val clip = android.content.ClipData.newPlainText(label, text)
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        clip.description.extras = android.os.PersistableBundle().apply {
            putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)
}


/** DETAILS #210 — coalesce SSE text into ≥24-char flushes to limit recomposition. */
class StreamBuf(private val minChars: Int = 20) {
    private val buf = StringBuilder()
    private var lastFlush = 0L
    fun append(chunk: String, force: Boolean = false, emit: (String) -> Unit) {
        if (chunk.isEmpty() && !force) return
        buf.append(chunk)
        val now = System.currentTimeMillis()
        if (force || buf.length >= minChars || now - lastFlush > 50) { // campaign f5: flush every 50ms or 20 chars
            emit(buf.toString()); buf.clear(); lastFlush = now
        }
    }
    fun peek(): String = buf.toString()
    fun flush(emit: (String) -> Unit) { if (buf.isNotEmpty()) { emit(buf.toString()); buf.clear() } }
}


/** DETAILS #224/#167 — request POST_NOTIFICATIONS once, only when a long job starts. */
object NotifAsk {
    @Volatile private var asked = false
    fun maybe(ctx: android.content.Context) {
        if (asked || android.os.Build.VERSION.SDK_INT < 33) return
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) { asked = true; return }
        asked = true
        runCatching {
            val act = ctx as? android.app.Activity ?: return
            androidx.core.app.ActivityCompat.requestPermissions(act, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 224)
        }
    }
}


/** DETAILS #128 — seed Ident studio from a Creatively logo result. */
object IdentSeed {
    var url by mutableStateOf<String?>(null)
    var name by mutableStateOf("")
}


/* ============================================================================
 * G11-009, G11-010, G11-023..026: ToastContainer.tsx — Toast notifications + Confirm dialog
 * ============================================================================ */

enum class NajeToastType { INFO, SUCCESS, ERROR }

/** Exact Tailwind color palette from `ToastContainer.tsx` lines 28–44. */
object NajeToastColors {
    val successBg = Color(0xD9022C22)     // emerald-950/85
    val successBorder = Color(0x4D10B981) // emerald-500/30
    val successText = Color(0xFFA7F3D0)   // emerald-200
    val successIcon = Color(0xFF34D399)   // emerald-400

    val errorBg = Color(0xD94C0519)       // rose-950/85
    val errorBorder = Color(0x4DF43F5E)   // rose-500/30
    val errorText = Color(0xFFFECDD3)     // rose-200
    val errorIcon = Color(0xFFFB7185)     // rose-400

    val infoBg = Color(0xE60F172A)        // slate-900/90
    val infoBorder = Color(0x4D6366F1)    // indigo-500/30
    val infoText = Color(0xFFC7D2FE)      // indigo-200
    val infoIcon = Color(0xFF818CF8)      // indigo-400

    val messageText = Color(0xFFF3F4F6)   // gray-100
    val closeIcon = Color(0xFF9CA3AF)     // gray-400
}

data class NajeToastItem(
    val id: String,
    val message: String,
    val type: NajeToastType = NajeToastType.INFO,
    val exiting: Boolean = false,
)

/** Global reactive toast store mirroring `toastStore.ts` (4s auto-dismiss + spring exit). */
object NajeToastStore {
    val items = mutableStateListOf<NajeToastItem>()
    private val scope = kotlinx.coroutines.MainScope()

    fun add(message: String, type: NajeToastType = NajeToastType.INFO): String {
        val id = "${System.nanoTime()}-${items.size}"
        items.add(NajeToastItem(id = id, message = message, type = type))
        scope.launch {
            kotlinx.coroutines.delay(4000L)
            remove(id)
        }
        return id
    }

    fun success(message: String): String = add(message, NajeToastType.SUCCESS)
    fun error(message: String): String = add(message, NajeToastType.ERROR)
    fun info(message: String): String = add(message, NajeToastType.INFO)

    /** Triggers exact `ToastContainer.tsx` spring exit (`opacity:0, x:-30, scale:0.95`) before removal. */
    fun remove(id: String) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0) return
        if (items[idx].exiting) return
        items[idx] = items[idx].copy(exiting = true)
        scope.launch {
            kotlinx.coroutines.delay(260L)
            items.removeAll { it.id == id }
        }
    }

    fun clear() {
        items.clear()
    }
}

/**
 * Single toast card matching `ToastContainer.tsx` (lines 19–53):
 * - Success: emerald-950/85 (`#022C22` @ 85%), border emerald-500/30 (`#10B981` @ 30%), text emerald-200, CheckCircle emerald-400 (`#34D399`)
 * - Error: rose-950/85 (`#4C0519` @ 85%), border rose-500/30 (`#F43F5E` @ 30%), text rose-200, AlertCircle rose-400 (`#FB7185`)
 * - Info: slate-900/90 (`#0F172A` @ 90%), border indigo-500/30 (`#6366F1` @ 30%), text indigo-200, Info indigo-400 (`#818CF8`)
 * - Frosted `backdrop-blur-lg` glass sheen + `shadow-xl`
 * - Motion enter & exit: `spring(damping=22, stiffness=280)` → dampingRatio ≈ 0.657f, stiffness = 280f; `x: -30.dp`, `scale: 0.95f`
 */
@Composable
fun NajeToastCard(
    item: NajeToastItem,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val still = reducedMotion() || LocalStill.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val enterProgress = remember(item.id) { Animatable(if (still && !item.exiting) 1f else 0f) }
    LaunchedEffect(item.id, item.exiting, still) {
        val target = if (item.exiting) 0f else 1f
        if (still) enterProgress.snapTo(target)
        else enterProgress.animateTo(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = 0.657f, // damping 22 / (2 * sqrt(280))
                stiffness = 280f,
            ),
        )
    }

    val dark = IsDark
    val bg = if (dark) Color(0xFF212121) else when (item.type) {
        NajeToastType.SUCCESS -> NajeToastColors.successBg
        NajeToastType.ERROR -> NajeToastColors.errorBg
        NajeToastType.INFO -> NajeToastColors.infoBg
    }
    val borderColor = if (dark) Color(0xFF3A3A3A) else when (item.type) {
        NajeToastType.SUCCESS -> NajeToastColors.successBorder
        NajeToastType.ERROR -> NajeToastColors.errorBorder
        NajeToastType.INFO -> NajeToastColors.infoBorder
    }
    val frostTint = when (item.type) {
        NajeToastType.SUCCESS -> NajeToastColors.successText.copy(alpha = 0.08f)
        NajeToastType.ERROR -> NajeToastColors.errorText.copy(alpha = 0.08f)
        NajeToastType.INFO -> NajeToastColors.infoText.copy(alpha = 0.08f)
    }
    val iconTint = when (item.type) {
        NajeToastType.SUCCESS -> NajeToastColors.successIcon
        NajeToastType.ERROR -> NajeToastColors.errorIcon
        NajeToastType.INFO -> NajeToastColors.infoIcon
    }
    val iconVec = when (item.type) {
        NajeToastType.SUCCESS -> Icons.Outlined.CheckCircle
        NajeToastType.ERROR -> Icons.Outlined.ErrorOutline
        NajeToastType.INFO -> Icons.Outlined.Info
    }

    val shape = RoundedCornerShape(12.dp)
    val p = enterProgress.value
    val slideSign = if (rtl) 1f else -1f
    val frostBrush = remember(item.type) {
        Brush.verticalGradient(listOf(frostTint, Color.Transparent))
    }

    Row(
        modifier = modifier
            .widthIn(max = 320.dp)
            .graphicsLayer {
                alpha = p.coerceIn(0f, 1f)
                val s = 0.95f + 0.05f * p
                scaleX = s
                scaleY = s
                translationX = slideSign * (1f - p) * 30.dp.toPx()
            }
            .shadow(20.dp, shape, clip = false, ambientColor = Color(0x40000000), spotColor = Color(0x73000000)) // shadow-xl
            .clip(shape)
            .background(bg)
            .then(if (dark) Modifier else Modifier.background(frostBrush))
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(iconVec, contentDescription = null, modifier = Modifier.size(16.dp), tint = iconTint)
        Text(
            text = item.message,
            modifier = Modifier.weight(1f, fill = false),
            color = NajeToastColors.messageText, // gray-100
            fontSize = 12.sp,
            lineHeight = 16.5.sp,
            fontWeight = FontWeight.SemiBold,
            softWrap = true,
        )
        val closeInteraction = remember { MutableInteractionSource() }
        val closePressed by closeInteraction.collectIsPressedAsState()
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (closePressed) Color(0x1AFFFFFF) else Color.Transparent) // hover:bg-white/10
                .clickable(
                    interactionSource = closeInteraction,
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LuX,
                contentDescription = if (Lang.en) "Close" else "إغلاق",
                modifier = Modifier.size(14.dp),
                tint = if (closePressed) Color.White else NajeToastColors.closeIcon, // gray-400 -> white
            )
        }
    }
}

/**
 * Top-start floating toast stack matching `ToastContainer.tsx#toast-root` (lines 12–56):
 * `fixed top-4 start-4 z-[9999] flex flex-col gap-2 max-w-[320px]`.
 */
@Composable
fun NajeToastContainer(
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    val shown = if (preview && NajeToastStore.items.isEmpty()) {
        listOf(
            NajeToastItem("p1", if (Lang.en) "Saved successfully" else "انحفظ بنجاح", NajeToastType.SUCCESS),
            NajeToastItem("p2", if (Lang.en) "Couldn't complete that" else "ما قدرنا نكمل الطلب", NajeToastType.ERROR),
            NajeToastItem("p3", if (Lang.en) "Heads up" else "ملاحظة سريعة", NajeToastType.INFO),
        )
    } else {
        NajeToastStore.items.toList()
    }
    if (shown.isEmpty()) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 16.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shown.forEach { toast ->
                key(toast.id) {
                    NajeToastCard(
                        item = toast,
                        onDismiss = { NajeToastStore.remove(toast.id) },
                    )
                }
            }
        }
    }
}

data class NajeConfirmState(
    val isOpen: Boolean = false,
    val title: String = "",
    val message: String = "",
    val confirmLabel: String? = null,
    val cancelLabel: String? = null,
)

/** Global confirmation store mirroring `toastStore.ts:showConfirm / closeConfirm`. */
object NajeConfirmStore {
    var state by mutableStateOf(NajeConfirmState())
        private set
    private var pendingCallback: ((Boolean) -> Unit)? = null

    fun open(
        title: String,
        message: String,
        confirmLabel: String? = null,
        cancelLabel: String? = null,
        onResult: (Boolean) -> Unit,
    ) {
        pendingCallback?.invoke(false)
        pendingCallback = onResult
        state = NajeConfirmState(
            isOpen = true,
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            cancelLabel = cancelLabel,
        )
    }

    suspend fun show(
        title: String,
        message: String,
        confirmLabel: String? = null,
        cancelLabel: String? = null,
    ): Boolean = suspendCancellableCoroutine { cont ->
        open(title, message, confirmLabel, cancelLabel) { ok ->
            if (cont.isActive) cont.resumeWith(Result.success(ok))
        }
        cont.invokeOnCancellation { close(false) }
    }

    fun close(result: Boolean) {
        val cb = pendingCallback
        pendingCallback = null
        state = state.copy(isOpen = false)
        cb?.invoke(result)
    }
}

/**
 * Full-screen confirmation dialog matching `ToastContainer.tsx#confirm-root` (lines 58–97):
 * - Scrim: `bg-black/60` (`0x99000000`), tap outside cancels
 * - Card: spring(damping=25, stiffness=250) → dampingRatio ≈ 0.79f, stiffness = 250f; enter & exit `scale 0.95, y 20.dp`
 * - Gradient: `from-[#12141c] to-[#0c0d12]`, border `indigo-500/15` (`0x266366F1`), `rounded-3xl` (24.dp), `p-6` (24.dp)
 * - Top accent bar: `4.dp` (`h-1`) gradient `indigo-500` (`#6366F1`) → `purple-500` (`#A855F7`)
 * - Title: `font-bold text-lg text-white` (18.sp / 28.sp), message: `text-sm text-gray-300 leading-relaxed` (14.sp / 22.75.sp)
 * - Buttons: indigo-600 (`#4F46E5`) confirm + gray-800 (`#1F2937`) cancel, `rounded-xl` (12.dp), `py-2.5` (10.dp)
 * - Levantine Arabic defaults: "تأكيد" / "إلغاء"
 */
@Composable
fun NajeConfirmDialog(
    visible: Boolean,
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    confirmLabel: String = if (Lang.en) "Confirm" else "تأكيد",
    cancelLabel: String = if (Lang.en) "Cancel" else "إلغاء",
    preview: Boolean = false,
) {
    val active = visible || preview
    val still = preview || reducedMotion() || LocalStill.current
    var mounted by remember { mutableStateOf(active) }
    val anim = remember { Animatable(if (active && still) 1f else 0f) }
    LaunchedEffect(active, still) {
        if (active) {
            mounted = true
            if (still) anim.snapTo(1f)
            else anim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.79f, // damping 25 / (2 * sqrt(250))
                    stiffness = 250f,
                ),
            )
        } else if (mounted) {
            if (still) {
                anim.snapTo(0f)
                mounted = false
            } else {
                anim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.79f, stiffness = 250f),
                )
                mounted = false
            }
        }
    }
    if (!mounted) return

    val shape = RoundedCornerShape(24.dp)
    val dark = IsDark
    val cardGradient: Brush = if (dark) SolidColor(Color(0xFF212121)) else Brush.linearGradient(
        listOf(
            Color(0xFF12141C),
            Color(0xFF0C0D12),
        ),
    )
    val topBarGradient: Brush = if (dark) SolidColor(Color(0xFF2F2F2F)) else Brush.horizontalGradient(
        listOf(
            Color(0xFF6366F1), // indigo-500
            Color(0xFFA855F7), // purple-500
        ),
    )

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val p = anim.value.coerceIn(0f, 1f)
        val density = androidx.compose.ui.platform.LocalDensity.current
        val blurSmPx = with(density) { 4.dp.roundToPx() } // Tailwind backdrop-blur-sm (4px)
        val dialogWindow = (LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { win ->
                win.setDimAmount(0f)
                if (!dark && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    runCatching { win.setBackgroundBlurRadius((blurSmPx * p).toInt()) }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f * p)) // bg-black/60 + backdrop-blur-sm
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCancel,
                )
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 448.dp) // max-w-md
                    .graphicsLayer {
                        alpha = p.coerceIn(0f, 1f)
                        val s = 0.95f + 0.05f * p
                        scaleX = s
                        scaleY = s
                        translationY = (1f - p) * 20.dp.toPx()
                    }
                    .shadow(if (dark) 0.dp else 24.dp, shape, clip = false, ambientColor = Color(0x88000000), spotColor = Color(0xCC000000))
                    .clip(shape)
                    .background(cardGradient)
                    .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0x266366F1), shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                // Top indigo → purple 4dp (`h-1`) bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(topBarGradient),
                )
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 18.sp,
                        lineHeight = 28.sp, // text-lg
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    Text(
                        text = message,
                        color = Color(0xFFD1D5DB), // gray-300
                        fontSize = 14.sp,
                        lineHeight = 22.75.sp, // text-sm leading-relaxed
                        modifier = Modifier.padding(bottom = 24.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val btnShape = RoundedCornerShape(12.dp)
                        val confirmInteraction = remember { MutableInteractionSource() }
                        val confirmPressed by confirmInteraction.collectIsPressedAsState()
                        val cancelInteraction = remember { MutableInteractionSource() }
                        val cancelPressed by cancelInteraction.collectIsPressedAsState()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .pressScale(.95f)
                                .shadow(6.dp, btnShape, clip = false, ambientColor = Color(0x1A4F46E5), spotColor = Color(0x1A4F46E5))
                                .clip(btnShape)
                                .background(if (confirmPressed) Color(0xFF6366F1) else Color(0xFF4F46E5)) // indigo-600 / hover indigo-500
                                .clickable(
                                    interactionSource = confirmInteraction,
                                    indication = null,
                                    onClick = onConfirm,
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = confirmLabel,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .pressScale(.95f)
                                .clip(btnShape)
                                .background(if (cancelPressed) Color(0xFF374151) else Color(0xFF1F2937)) // gray-800 / hover gray-700
                                .clickable(
                                    interactionSource = cancelInteraction,
                                    indication = null,
                                    onClick = onCancel,
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cancelLabel,
                                color = Color(0xFFD1D5DB), // gray-300
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Reactive host bound to [NajeConfirmStore]. */
@Composable
fun NajeConfirmHost(preview: Boolean = false) {
    val s = NajeConfirmStore.state
    NajeConfirmDialog(
        visible = s.isOpen,
        title = s.title.ifBlank { if (Lang.en) "Confirm action" else "تأكيد العملية" },
        message = s.message.ifBlank { if (Lang.en) "Are you sure you want to continue?" else "متأكد بدك تكمّل؟" },
        confirmLabel = s.confirmLabel ?: if (Lang.en) "Confirm" else "تأكيد",
        cancelLabel = s.cancelLabel ?: if (Lang.en) "Cancel" else "إلغاء",
        onConfirm = { NajeConfirmStore.close(true) },
        onCancel = { NajeConfirmStore.close(false) },
        preview = preview && !s.isOpen,
    )
}

/** Combined toast + confirm host matching `ToastContainer.tsx`. */
@Composable
fun NajeToastAndConfirmHost(preview: Boolean = false) {
    NajeToastContainer(preview = preview)
    NajeConfirmHost(preview = false)
}

/* ============================================================================
 * G11-030: Prose Table Styling (.naje-prose-table, index.css lines 1219–1249)
 * ============================================================================ */

/** Exact light/dark colors and dimensions from `index.css` `.naje-prose-table`. */
object NajeProseTableTokens {
    val thBg @Composable get() = if (IsDark) Color(0x0BFFFFFF) else Color(0xBFF4F5F8)     // rgba(255,255,255,0.045) / rgba(244,245,248,0.75)
    val thText @Composable get() = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF52525B)   // #a1a1aa / #52525b
    val thBorder @Composable get() = if (IsDark) Color(0x17FFFFFF) else Color(0xD9E4E4E7) // rgba(255,255,255,0.09) / rgba(228,228,231,0.85)
    val tdText @Composable get() = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B)   // #f4f4f5 / #18181b
    val tdBorder @Composable get() = if (IsDark) Color(0x12FFFFFF) else Color(0xA6E4E4E7) // rgba(255,255,255,0.07) / rgba(228,228,231,0.65)
    val cellPadH = 14.dp
    val cellPadV = 10.dp
    val thFontSize = 12.5.sp
    val tdFontSize = 14.sp
}

/**
 * Exact 1:1 port of `index.css` `.naje-prose-table` (lines 1219–1249):
 * - `th`: `12.5sp` Bold, zinc tinted bg + `1dp` bottom border, `padding(14.dp, 10.dp)`, `softWrap = false`
 * - `td`: `padding(14.dp, 10.dp)`, top-aligned, `1dp` bottom border (`#18181B` / `#F4F4F5`)
 * - Last body row has no bottom border (`tbody tr:last-child td { border-bottom: 0 }`)
 */
@Composable
fun NajeProseTable(
    rows: List<List<String>>,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
    cellContent: (@Composable (row: Int, col: Int, text: String) -> Unit)? = null,
) {
    val data = if (preview && rows.isEmpty()) {
        listOf(
            listOf(if (Lang.en) "Feature" else "الميزة", if (Lang.en) "Status" else "الحالة"),
            listOf(if (Lang.en) "Fast reply" else "رد سريع", if (Lang.en) "Ready" else "جاهز"),
            listOf(if (Lang.en) "Arabic RTL" else "عربي RTL", if (Lang.en) "Active" else "شغّال"),
        )
    } else rows
    if (data.isEmpty()) return

    val colCount = data.maxOf { it.size }.coerceAtLeast(1)
    val thBg = NajeProseTableTokens.thBg
    val thText = NajeProseTableTokens.thText
    val thBorder = NajeProseTableTokens.thBorder
    val tdText = NajeProseTableTokens.tdText
    val tdBorder = NajeProseTableTokens.tdBorder

    fun columnWidth(c: Int): Dp =
        (data.maxOf { it.getOrElse(c) { "" }.replace("**", "").length } * 7f + 32f).coerceIn(92f, 180f).dp

    Box(modifier = modifier.fillMaxWidth().najeReplyGlass(radius = 12.dp, lift = 2.dp)) {
        Column(modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
            data.forEachIndexed { r, row ->
                val isHeader = r == 0
                val isLast = r == data.lastIndex
                Row(
                    modifier = Modifier.then(if (isHeader) Modifier.background(thBg) else Modifier),
                    verticalAlignment = Alignment.Top,
                ) {
                    for (c in 0 until colCount) {
                        val txt = row.getOrElse(c) { "" }
                        Box(
                            modifier = Modifier
                                .width(columnWidth(c))
                                .padding(horizontal = NajeProseTableTokens.cellPadH, vertical = NajeProseTableTokens.cellPadV),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            if (cellContent != null) {
                                cellContent(r, c, txt)
                            } else {
                                Text(
                                    text = najeInlineAnnotated(txt),
                                    color = if (isHeader) thText else tdText,
                                    fontSize = if (isHeader) NajeProseTableTokens.thFontSize else NajeProseTableTokens.tdFontSize,
                                    lineHeight = if (isHeader) 18.sp else 20.sp,
                                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                    softWrap = !isHeader,
                                    maxLines = if (isHeader) 1 else Int.MAX_VALUE,
                                    style = LocalTextStyle.current.copy(
                                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                    ),
                                )
                            }
                        }
                    }
                }
                if (!isLast) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = if (isHeader) thBorder else tdBorder,
                    )
                }
            }
        }
    }
}

/* ============================================================================
 * G11-033: Anchored Attach Sheet (.naje-attach-sheet + NajeImageAttachmentMenu.tsx)
 * ============================================================================ */

data class NajeAttachRow(
    val label: String,
    val hint: String = "",
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

private class NajeAnchoredPopupPositionProvider(
    private val gapPx: Int,
    private val marginPx: Int,
    private val alignStart: Boolean = true,
) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: androidx.compose.ui.unit.IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: androidx.compose.ui.unit.IntSize,
    ): androidx.compose.ui.unit.IntOffset {
        val rtl = layoutDirection == LayoutDirection.Rtl
        val rawX = if (alignStart) {
            if (rtl) anchorBounds.right - popupContentSize.width else anchorBounds.left
        } else {
            if (rtl) anchorBounds.left else anchorBounds.right - popupContentSize.width
        }
        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        val x = rawX.coerceIn(marginPx, maxX)

        val aboveY = anchorBounds.top - gapPx - popupContentSize.height
        val belowY = anchorBounds.bottom + gapPx
        val y = when {
            aboveY >= marginPx -> aboveY
            belowY + popupContentSize.height <= windowSize.height - marginPx -> belowY
            else -> aboveY.coerceAtLeast(marginPx)
        }
        return androidx.compose.ui.unit.IntOffset(x, y)
    }
}

/**
 * Exact 1:1 port of `index.css` `.naje-attach-sheet` (lines 633–670) and `NajeImageAttachmentMenu.tsx`:
 * - Anchored `bottom: calc(100% + 8px)`, `inset-inline-start: 0`
 * - Width `min(240.dp, screenWidth - 24.dp)`, `padding = 6.dp`, `RoundedCornerShape(16.dp)`
 * - Light: `#FFFFFF` bg, `#09090B` ink, `1.dp` `#E4E4E7` border; Dark: `#121214` bg, `#F4F4F5` ink, `1.dp` `#27272A` border
 * - Shadow `0 16px 40px -24px rgba(0,0,0,0.45)`, `najeMarkIn` `160ms ease-out`
 * - Rows: `minHeight = 44.dp`, `padding(10.dp, 8.dp)`, `gap = 10.dp`, `RoundedCornerShape(12.dp)`, press tint `rgba(0,0,0,0.06)` / `rgba(255,255,255,0.08)`
 */
@Composable
fun NajeAttachSheet(
    expanded: Boolean,
    onDismiss: () -> Unit,
    rows: List<NajeAttachRow>,
    toolRows: List<NajeAttachRow> = emptyList(),
    preview: Boolean = false,
) {
    if (!expanded && !preview) return
    val dark = IsDark
    val density = androidx.compose.ui.platform.LocalDensity.current
    val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val sheetWidth = minOf(240.dp, (screenW - 24.dp).coerceAtLeast(168.dp))

    val displayRows = if (preview && rows.isEmpty()) {
        listOf(
            NajeAttachRow(
                label = if (Lang.en) "Attach photo" else "إرفاق صورة",
                hint = if (Lang.en) "From gallery" else "من المعرض",
                icon = Icons.Outlined.CheckCircle,
                onClick = {},
            ),
            NajeAttachRow(
                label = if (Lang.en) "Attach file" else "إرفاق ملف",
                hint = if (Lang.en) "PDF or document" else "ملف أو مستند",
                icon = Icons.Outlined.Info,
                onClick = {},
            ),
        )
    } else rows

    val cardContent: @Composable () -> Unit = {
        val shape = RoundedCornerShape(16.dp)
        val bg = if (dark) Color(0xFF1C1C20) else Color(0xFFEAEBF0)
        val ink = if (dark) Color(0xFFF4F4F5) else Color(0xFF09090B)
        val border = if (dark) Color(0xFF2E2E35) else Color(0xFFD4D5DC)
        val hoverBg = if (dark) Color(0x14FFFFFF) else Color(0x0F000000)
        val dividerCol = if (dark) Color(0xCC27272A) else Color(0xCCE4E4E7)

        @Composable
        fun AttachRowView(row: NajeAttachRow) {
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val rowShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(rowShape)
                    .background(if (pressed) hoverBg else Color.Transparent)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {
                            onDismiss()
                            row.onClick()
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(row.icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = ink)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.label,
                        color = ink,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    if (row.hint.isNotBlank()) {
                        Text(
                            text = row.hint,
                            color = Color(0xFF71717A),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            maxLines = 1,
                        )
                    }
                }
                if (row.active) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (dark) Color.White else Color(0xFF18181B)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = if (dark) Color(0xFF18181B) else Color.White,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .width(sheetWidth)
                .najeMarkIn(key = expanded)
                .shadow(
                    elevation = 16.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color(0x40000000),
                    spotColor = Color(0x73000000), // rgba(0, 0, 0, 0.45)
                )
                .clip(shape)
                .background(bg)
                .border(1.dp, border, shape)
                .padding(6.dp),
        ) {
            displayRows.forEach { AttachRowView(it) }
            if (toolRows.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    thickness = 1.dp,
                    color = dividerCol,
                )
                toolRows.forEach { AttachRowView(it) }
            }
        }
    }

    if (preview && !expanded) {
        cardContent()
        return
    }

    val posProvider = remember(density) {
        with(density) {
            NajeAnchoredPopupPositionProvider(
                gapPx = 8.dp.roundToPx(),
                marginPx = 8.dp.roundToPx(),
                alignStart = true,
            )
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = posProvider,
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        cardContent()
    }
}

/* ============================================================================
 * G11-034: Long-Press Hold Sheet & Marks (.naje-hold-sheet + .naje-hold-mark + MessageHold.tsx)
 * ============================================================================ */

/** Exact 5 reaction marks from `MessageHold.tsx` line 4. */
val NAJE_HOLD_MARKS = listOf("♥", "✦", "؟", "…", "✔")

/** Persisted per-message reaction mark store mirroring `MessageHold.tsx` (`naje-message-marks-v1`). */
object NajeMessageMarkStore {
    private const val PREF_KEY = "naje-message-marks-v1"
    val marks = mutableStateMapOf<String, String>()
    @Volatile private var loaded = false

    fun ensure(ctx: Context) {
        if (loaded) return
        loaded = true
        val raw = ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).getString(PREF_KEY, null) ?: return
        runCatching {
            val obj = JSONObject(raw)
            obj.keys().forEach { k ->
                val v = obj.optString(k)
                if (v.isNotEmpty()) marks[k] = v
            }
        }
    }

    fun get(ctx: Context, messageId: String): String {
        ensure(ctx)
        return marks[messageId].orEmpty()
    }

    fun choose(ctx: Context, messageId: String, mark: String) {
        ensure(ctx)
        if (marks[messageId] == mark) marks.remove(messageId) else marks[messageId] = mark
        val obj = JSONObject()
        marks.forEach { (k, v) -> obj.put(k, v) }
        ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().putString(PREF_KEY, obj.toString()).apply()
    }
}

/** Exact 1:1 port of `index.css` `.naje-mark` / `.naje-empty-mark` + `MessageHold.tsx:MessageMark` (`naje-mark-land` 220ms, or 320ms when [empty]). */
@Composable
fun NajeMessageMarkBadge(
    mark: String,
    modifier: Modifier = Modifier,
    inline: Boolean = false,
    empty: Boolean = false,
) {
    if (mark.isBlank()) return
    val dark = IsDark
    val bg = if (dark) Color(0xFF09090B) else Color.White
    val ink = if (dark) Color.White else Color(0xFF09090B)
    val shape = RoundedCornerShape(999.dp)
    val animMod = when {
        inline -> Modifier
        empty -> Modifier.najeEmptyMark(key = mark)
        else -> Modifier.najeMarkLand(key = mark)
    }
    Box(
        modifier = modifier
            .then(animMod)
            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, ink, shape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = mark,
            color = ink,
            fontSize = 12.sp,
            lineHeight = 12.sp,
        )
    }
}

data class NajeHoldAction(
    val label: String,
    val onClick: () -> Unit,
)

/**
 * Exact 1:1 port of `index.css` `.naje-hold-sheet` / `.naje-hold-mark` / `.naje-hold-row` (lines 671–733)
 * and `MessageHold.tsx:HoldSheet`:
 * - Width `min(240.dp, screenWidth - 16.dp)`, `padding = 8.dp`, `RoundedCornerShape(16.dp)`
 * - Light: `#FFFFFF` bg, `#09090B` ink, `1.dp` `#E4E4E7` border; Dark: `#121214` bg, `#F4F4F5` ink, `1.dp` `#27272A` border
 * - Shadow `0 16px 40px -24px rgba(0,0,0,0.45)`, `najeMarkIn` `160ms ease-out`
 * - Marks row: 5 buttons `36.dp × 36.dp`, `RoundedCornerShape(10.dp)`, `gap = 4.dp`, `marginBottom = 6.dp`
 *   - Pressed/hover: `rgba(0,0,0,0.06)` light / `rgba(255,255,255,0.08)` dark
 *   - Active (`is-on`): `#09090B` bg + `#FFFFFF` text (light) / `#F4F4F5` bg + `#09090B` text (dark)
 * - Action rows: `minHeight = 40.dp`, `padding(10.dp, 8.dp)`, `RoundedCornerShape(10.dp)`, `13.sp` Bold
 *   - Default Levantine actions: "انسخ الكلام" + "لا، كمّل من هون"
 */
@Composable
fun NajeHoldSheet(
    expanded: Boolean,
    onDismiss: () -> Unit,
    activeMark: String = "",
    onMark: (String) -> Unit,
    onCopy: (() -> Unit)? = null,
    onInterrupt: (() -> Unit)? = null,
    extraActions: List<NajeHoldAction> = emptyList(),
    preview: Boolean = false,
) {
    if (!expanded && !preview) return
    val dark = IsDark
    val density = androidx.compose.ui.platform.LocalDensity.current
    val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val sheetWidth = minOf(240.dp, (screenW - 16.dp).coerceAtLeast(168.dp))

    val allActions = buildList {
        if (onCopy != null) {
            add(NajeHoldAction(if (Lang.en) "Copy text" else "انسخ الكلام", onCopy))
        }
        if (onInterrupt != null) {
            add(NajeHoldAction(if (Lang.en) "No, continue from here" else "لا، كمّل من هون", onInterrupt))
        }
        addAll(extraActions)
        if (preview && isEmpty()) {
            add(NajeHoldAction(if (Lang.en) "Copy text" else "انسخ الكلام") {})
            add(NajeHoldAction(if (Lang.en) "No, continue from here" else "لا، كمّل من هون") {})
        }
    }

    val cardContent: @Composable () -> Unit = {
        val shape = RoundedCornerShape(16.dp)
        val bg = if (dark) Color(0xFF1C1C20) else Color(0xFFEAEBF0)
        val ink = if (dark) Color(0xFFF4F4F5) else Color(0xFF09090B)
        val border = if (dark) Color(0xFF2E2E35) else Color(0xFFD4D5DC)
        val hoverBg = if (dark) Color(0x14FFFFFF) else Color(0x0F000000)
        val onBg = if (dark) Color(0xFFF4F4F5) else Color(0xFF09090B)
        val onInk = if (dark) Color(0xFF09090B) else Color.White

        Column(
            modifier = Modifier
                .width(sheetWidth)
                .najeMarkIn(key = expanded)
                .shadow(
                    elevation = 16.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color(0x40000000),
                    spotColor = Color(0x73000000), // rgba(0, 0, 0, 0.45)
                )
                .clip(shape)
                .background(bg)
                .border(1.dp, border, shape)
                .padding(8.dp),
        ) {
            // `.naje-hold-marks`: flex, gap 4dp, margin-bottom 6dp
            Row(
                modifier = Modifier.padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NAJE_HOLD_MARKS.forEach { mark ->
                    val isOn = mark == activeMark
                    val interaction = remember(mark) { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val markShape = RoundedCornerShape(10.dp)
                    val markBg = when {
                        isOn -> onBg
                        pressed -> hoverBg
                        else -> Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(markShape)
                            .background(markBg)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = {
                                    onMark(mark)
                                    onDismiss()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mark,
                            color = if (isOn) onInk else ink,
                            fontSize = 15.sp,
                        )
                    }
                }
            }

            // `.naje-hold-row`: min-height 40dp, padding 8dp 10dp, rounded-10, 13sp bold
            allActions.forEach { action ->
                val interaction = remember(action.label) { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val rowShape = RoundedCornerShape(10.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clip(rowShape)
                        .background(if (pressed) hoverBg else Color.Transparent)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = {
                                action.onClick()
                                onDismiss()
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = action.label,
                        color = ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    if (preview && !expanded) {
        cardContent()
        return
    }

    val posProvider = remember(density) {
        with(density) {
            NajeAnchoredPopupPositionProvider(
                gapPx = 10.dp.roundToPx(),
                marginPx = 8.dp.roundToPx(),
                alignStart = false, // RTL aligns rect.left, LTR aligns rect.right - width (MessageHold.tsx line 195)
            )
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = posProvider,
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        cardContent()
    }
}

/* ============================================================================
 * G11-036: Empty Return Style (.naje-empty-return + .naje-ink-rule.is-fixed)
 * ============================================================================ */

/** Exact tokens from `index.css` `.naje-empty-return` (lines 481–506) & `.naje-ink-rule.is-fixed` (lines 467–480). */
object NajeEmptyReturnTokens {
    val textColor @Composable get() = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val buttonColor @Composable get() = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF09090B)
    val fontSize = 13.sp
    val lineHeight = 18.2.sp // 13px * 1.4
    val gap = 8.dp
    val topMargin = 4.dp
    val ruleWidth = 28.dp
    val ruleHeight = 1.dp
    const val ruleAlpha = 0.55f
}

/**
 * Exact 1:1 port of `index.css` `.naje-empty-return button` (lines 494–506):
 * Transparent background, `13.sp` / `1.4` line-height, `FontWeight.Bold`,
 * `#09090B` (light) / `#F4F4F5` (dark), `padding(bottom = 1.dp)`, `1.dp` bottom underline border in `currentColor`.
 */
@Composable
fun NajeEmptyReturnButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = NajeEmptyReturnTokens.buttonColor
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Text(
        text = text,
        color = if (pressed) color.copy(alpha = 0.72f) else color,
        fontSize = NajeEmptyReturnTokens.fontSize,
        lineHeight = NajeEmptyReturnTokens.lineHeight,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(bottom = 1.dp)
            .drawBehind {
                val strokePx = 1.dp.toPx()
                val y = size.height - strokePx * 0.5f
                drawLine(
                    color = if (pressed) color.copy(alpha = 0.72f) else color,
                    start = androidx.compose.ui.geometry.Offset(0f, y),
                    end = androidx.compose.ui.geometry.Offset(size.width, y),
                    strokeWidth = strokePx,
                )
            },
    )
}

/**
 * Exact 1:1 port of `index.css` `.naje-empty-return` (lines 481–506) and `MessageBubble.tsx` (lines 873–887):
 * - `FlowRow` (`flex-wrap`, `gap: 8dp`, `margin-top: 4dp`, center-aligned)
 * - Status copy `13.sp`, `1.4` line-height (`18.2.sp`), `#71717A` light / `#A1A1AA` dark
 * - Fixed `28.dp × 1.dp` ink rule (`opacity: 0.55`) between copy and underlined bold suggestion button(s)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NajeEmptyReturn(
    message: String = if (Lang.en) "Nothing came back" else "ما رجّع شي",
    actionLabel: String? = if (Lang.en) "Put the request back in the box" else "رجّع الطلب للصندوق",
    onAction: (() -> Unit)? = null,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
    showRule: Boolean = true,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    val textColor = NajeEmptyReturnTokens.textColor
    val resolvedActions = buildList {
        if (!actionLabel.isNullOrBlank() && (onAction != null || preview)) {
            add(actionLabel to (onAction ?: {}))
        }
        addAll(actions)
    }

    FlowRow(
        modifier = modifier.padding(top = NajeEmptyReturnTokens.topMargin),
        horizontalArrangement = Arrangement.spacedBy(NajeEmptyReturnTokens.gap),
        verticalArrangement = Arrangement.spacedBy(NajeEmptyReturnTokens.gap, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (message.isNotBlank()) {
            Text(
                text = message,
                color = textColor,
                fontSize = NajeEmptyReturnTokens.fontSize,
                lineHeight = NajeEmptyReturnTokens.lineHeight,
            )
        }
        if (showRule && message.isNotBlank() && resolvedActions.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .width(NajeEmptyReturnTokens.ruleWidth)
                    .height(NajeEmptyReturnTokens.ruleHeight)
                    .background(textColor.copy(alpha = NajeEmptyReturnTokens.ruleAlpha)),
            )
        }
        resolvedActions.forEach { (label, click) ->
            NajeEmptyReturnButton(text = label, onClick = click)
        }
    }
}

/* ============================================================================
 * G11-037: Notification Panel Surface (.naje-notifications-panel, index.css lines 230–252)
 * ============================================================================ */

/** Exact `.naje-notifications-panel .border-b, .divide-y > *` divider (`#E4E4E7` light / `#27272A` dark). */
@Composable
fun NajeNotificationsDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = Glass.notificationsPanelDivider,
    )
}

/**
 * Exact 1:1 surface container for `.naje-notifications-panel` (`index.css` lines 230–252):
 * - Light: `#FFFFFF` bg, `1.5.dp` `#E4E4E7` border, `20.dp` shadow (`rgba(0,0,0,0.12)`)
 * - Dark: `#18181B` bg, `1.5.dp` `#27272A` border, `20.dp` shadow (`rgba(0,0,0,0.5)`)
 * - `backdrop-filter: blur(24px)`: applies API 31+ `setBackgroundBlurRadius(24.dp)` when hosted inside a dialog window
 */
@Composable
fun NajeNotificationsPanel(
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
    preview: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!preview) {
        val dark = IsDark
        val density = androidx.compose.ui.platform.LocalDensity.current
        val blurPx = with(density) { Glass.notificationsPanelBlurRadius.roundToPx() }
        val dialogWindow = (LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        SideEffect {
            if (!dark && dialogWindow != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                runCatching { dialogWindow.setBackgroundBlurRadius(blurPx) }
            }
        }
    }
    Column(
        modifier = modifier.najeNotificationsPanel(radius = radius),
        content = content,
    )
}

/* ============================================================================
 * G11-088: Time Rule Inline (.naje-time-rule, index.css lines 734–740)
 * ============================================================================ */

/**
 * Exact 1:1 port of `index.css` `.naje-time-rule` (lines 734–740):
 * `display: inline-block; height: 1px; background: currentColor; opacity: 0.7; vertical-align: middle;`
 * Pair with `Row(verticalAlignment = Alignment.CenterVertically)` for inline timestamp separators.
 */
@Composable
fun NajeTimeRule(
    modifier: Modifier = Modifier,
    width: Dp? = null,
    color: Color = LocalContentColor.current,
) {
    Box(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.defaultMinSize(minWidth = 24.dp))
            .height(1.dp)
            .background(color.copy(alpha = color.alpha * 0.7f)),
    )
}

/**
 * Inline chat timestamp separator using [NajeTimeRule] (`1.dp`, `currentColor` @ `0.7` opacity, vertically centered).
 */
@Composable
fun NajeTimeSeparator(
    label: String,
    modifier: Modifier = Modifier,
    color: Color = Muted,
    ruleWidth: Dp = 24.dp,
    preview: Boolean = false,
) {
    val shown = label.ifBlank { if (preview) (if (Lang.en) "Today" else "اليوم") else "" }
    if (shown.isBlank()) return
    CompositionLocalProvider(LocalContentColor provides color) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NajeTimeRule(width = ruleWidth, color = color)
            Text(
                text = shown,
                color = color,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            NajeTimeRule(width = ruleWidth, color = color)
        }
    }
}
