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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val online by rememberOnline()
    val isOn = forced?.let { !it } ?: (preview || online)
    var shownOff by remember { mutableStateOf(forced == true) }
    var back by remember { mutableStateOf(false) }
    LaunchedEffect(isOn) {
        if (!isOn) { kotlinx.coroutines.delay(2000); shownOff = true; back = false }
        else if (shownOff) { back = true; kotlinx.coroutines.delay(1100); shownOff = false; back = false }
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

/** DETAILS #176 — human first line, no codes. */
fun humanError(t: Throwable, fallbackAr: String = "صار شي غلط — جرّب مرة ثانية", fallbackEn: String = "Something went wrong — try again"): String {
    val m = (t as? ApiError)?.message ?: t.message.orEmpty()
    if (Regex("""(?i)billing account|outstanding balance|PERMISSION_DENIED|projects/\d{6,}""").containsMatchIn(m)) {
        return if (Lang.en) "Image and video generation is paused until the service's Google billing is settled. Your Naje balance was not charged."
        else "توليد الصور والفيديو واقف لين ما تنحل فوترة Google الخاصة بالخدمة. رصيدك في ناجي ما انخصم."
    }
    // Never surface bots_offline / VM-not-enabled as a chat "connection failed".
    if (m.contains("bots_offline", ignoreCase = true) ||
        Regex("""(?i)vms?\s+not\s+enabled|compute\s+not\s+enabled|الكمبيوتر غير متاح""").containsMatchIn(m)) {
        return if (Lang.en) "Computer isn’t available yet." else "الكمبيوتر غير متاح بعد."
    }
    return when {
        m.isBlank() -> if (Lang.en) fallbackEn else fallbackAr
        m.contains('{') || m.contains("\"code\"") -> if (Lang.en) fallbackEn else fallbackAr
        m.firstOrNull()?.isDigit() == true -> if (Lang.en) fallbackEn else fallbackAr
        Regex("""(?i)^(error|code|http)\b""").containsMatchIn(m) -> if (Lang.en) fallbackEn else fallbackAr
        else -> m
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
 * G11-009 & G11-010: ToastContainer.tsx — Toast notifications + Confirm dialog
 * ============================================================================ */

enum class NajeToastType { INFO, SUCCESS, ERROR }

data class NajeToastItem(
    val id: String,
    val message: String,
    val type: NajeToastType = NajeToastType.INFO,
)

/** Global reactive toast store mirroring `toastStore.ts` (4s auto-dismiss). */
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

    fun remove(id: String) {
        items.removeAll { it.id == id }
    }

    fun clear() {
        items.clear()
    }
}

/**
 * Single toast card matching `ToastContainer.tsx` (lines 19–53):
 * - Success: emerald-950/85 (`#022C22` @ 85%), border emerald-500/30 (`#10B981` @ 30%), CheckCircle emerald-400 (`#34D399`)
 * - Error: rose-950/85 (`#4C0519` @ 85%), border rose-500/30 (`#F43F5E` @ 30%), AlertCircle rose-400 (`#FB7185`)
 * - Info: slate-900/90 (`#0F172A` @ 90%), border indigo-500/30 (`#6366F1` @ 30%), Info indigo-400 (`#818CF8`)
 * - Motion: spring(damping=22, stiffness=280) → dampingRatio ≈ 0.657f, stiffness = 280f; x = -30.dp, scale = 0.95f
 */
@Composable
fun NajeToastCard(
    item: NajeToastItem,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val still = reducedMotion() || LocalStill.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val enterProgress = remember(item.id) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(item.id, still) {
        if (still) enterProgress.snapTo(1f)
        else enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.657f, // damping 22 / (2 * sqrt(280))
                stiffness = 280f,
            ),
        )
    }

    val bg = when (item.type) {
        NajeToastType.SUCCESS -> Color(0xD9022C22) // emerald-950/85
        NajeToastType.ERROR -> Color(0xD94C0519)   // rose-950/85
        NajeToastType.INFO -> Color(0xE60F172A)    // slate-900/90
    }
    val borderColor = when (item.type) {
        NajeToastType.SUCCESS -> Color(0x4D10B981) // emerald-500/30
        NajeToastType.ERROR -> Color(0x4DF43F5E)   // rose-500/30
        NajeToastType.INFO -> Color(0x4D6366F1)    // indigo-500/30
    }
    val iconTint = when (item.type) {
        NajeToastType.SUCCESS -> Color(0xFF34D399) // emerald-400
        NajeToastType.ERROR -> Color(0xFFFB7185)   // rose-400
        NajeToastType.INFO -> Color(0xFF818CF8)    // indigo-400
    }
    val iconVec = when (item.type) {
        NajeToastType.SUCCESS -> Icons.Outlined.CheckCircle
        NajeToastType.ERROR -> Icons.Outlined.ErrorOutline
        NajeToastType.INFO -> Icons.Outlined.Info
    }

    val shape = RoundedCornerShape(12.dp)
    val p = enterProgress.value
    val slideSign = if (rtl) 1f else -1f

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
            .shadow(16.dp, shape, clip = false, ambientColor = Color(0x66000000), spotColor = Color(0x88000000))
            .clip(shape)
            .background(bg)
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
            color = Color(0xFFF3F4F6), // gray-100
            fontSize = 12.sp,
            lineHeight = 16.5.sp,
            fontWeight = FontWeight.SemiBold,
            softWrap = true,
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onDismiss)
                .padding(2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LuX,
                contentDescription = if (Lang.en) "Close" else "إغلاق",
                modifier = Modifier.size(14.dp),
                tint = Color(0xFF9CA3AF), // gray-400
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
 * - Card: spring(damping=25, stiffness=250) → dampingRatio ≈ 0.79f, stiffness = 250f; scale 0.95, y 20.dp
 * - Gradient: `from-[#12141c] to-[#0c0d12]`, border `indigo-500/15` (`0x266366F1`), `rounded-3xl` (24.dp), `p-6` (24.dp)
 * - Top accent bar: `4.dp` gradient `indigo-500` (`#6366F1`) → `purple-500` (`#A855F7`)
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
    if (!visible && !preview) return
    val still = preview || reducedMotion() || LocalStill.current
    val anim = remember(visible) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(visible, still) {
        if (still) anim.snapTo(1f)
        else anim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.79f, // damping 25 / (2 * sqrt(250))
                stiffness = 250f,
            ),
        )
    }

    val shape = RoundedCornerShape(24.dp)
    val cardGradient = Brush.linearGradient(
        listOf(
            Color(0xFF12141C),
            Color(0xFF0C0D12),
        ),
    )
    val topBarGradient = Brush.horizontalGradient(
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
        val p = anim.value
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000).copy(alpha = 0.6f * p.coerceIn(0f, 1f)))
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
                    .shadow(24.dp, shape, clip = false, ambientColor = Color(0x88000000), spotColor = Color(0xCC000000))
                    .clip(shape)
                    .background(cardGradient)
                    .border(1.dp, Color(0x266366F1), shape) // indigo-500/15
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                // Top indigo → purple 4dp bar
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
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    Text(
                        text = message,
                        color = Color(0xFFD1D5DB), // gray-300
                        fontSize = 14.sp,
                        lineHeight = 22.75.sp,
                        modifier = Modifier.padding(bottom = 24.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val btnShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .pressScale(.95f)
                                .shadow(6.dp, btnShape, clip = false, spotColor = Color(0x1A4F46E5))
                                .clip(btnShape)
                                .background(Color(0xFF4F46E5)) // indigo-600
                                .clickable(onClick = onConfirm)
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
                                .background(Color(0xFF1F2937)) // gray-800
                                .clickable(onClick = onCancel)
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
