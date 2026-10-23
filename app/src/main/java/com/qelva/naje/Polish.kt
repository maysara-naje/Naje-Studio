package com.qelva.naje

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

/** Live connectivity as Compose state (validated internet). */
@Composable fun rememberOnline(): State<Boolean> {
    val ctx = LocalContext.current
    val cm = remember { ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    val st = remember { mutableStateOf(cm?.activeNetwork?.let { n -> cm.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) } ?: true) }
    DisposableEffect(cm) {
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { st.value = true }
            override fun onLost(network: Network) { st.value = cm?.activeNetwork != null && cm.activeNetwork != network }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }
    return st
}

/**
 * Quiet offline strip: shows only after 2s without a network (no flicker on handovers), says what
 * still works, and on reconnect turns ink for a second before sliding away.
 */
@Composable fun rememberNetworkOnline(): Boolean {
    val ctx = LocalContext.current
    val cm = remember { ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    var online by remember { mutableStateOf(cm?.activeNetwork?.let { n -> cm.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) } ?: true) }
    DisposableEffect(cm) {
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online = true }
            override fun onLost(network: Network) { online = cm?.activeNetwork != null }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }
    return online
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
                else (if (Lang.en) "No connection. Your chats are still here; new messages wait until you're back." else "لا يوجد اتصال. محادثاتك موجودة، والرسائل الجديدة تنتظر رجوع الشبكة."),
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
object ChatBusy { var msgCount by mutableIntStateOf(0) }
