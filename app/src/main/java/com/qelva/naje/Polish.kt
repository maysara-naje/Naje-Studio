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
    fun confirm(v: View) = v.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK)
    fun reject(v: View) = v.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    fun tick(v: View) = v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    fun segment(v: View) = v.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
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
