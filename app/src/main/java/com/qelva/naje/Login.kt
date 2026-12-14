package com.qelva.naje

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import com.qelva.naje.loginbrand.NajeBrand
import com.qelva.naje.loginbrand.LineMorph
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.*

private val TAGLINES get() = listOf(tr(R.string.s_6e9019c8), tr(R.string.s_811fbb9c), tr(R.string.s_89592d0c), tr(R.string.s_e6423e2e), tr(R.string.s_130e92eb))

/** Landing login. [stillT] freezes the scene at that time (seconds) for screenshots. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun LoginScreen(still: Boolean = false, startEmail: Boolean = false, stillT: Float = 3.4f, previewDark: Boolean? = null, onDone: () -> Unit) {
    var email by remember { mutableStateOf(startEmail) }
    val frozen = still || LocalStill.current || reducedMotion() || LocalInspectionMode.current
    val dark = previewDark ?: isSystemInDarkTheme()
    val context = LocalContext.current
    val host = LocalView.current
    DisposableEffect(context, host, dark) {
        val controller = context.findActivity()?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, host) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !dark
        controller?.isAppearanceLightNavigationBars = !dark
        onDispose {
            if (previousStatus != null) controller?.isAppearanceLightStatusBars = previousStatus
            if (previousNavigation != null) controller?.isAppearanceLightNavigationBars = previousNavigation
        }
    }
    MaterialTheme(colorScheme = if (dark) DarkC else LightC, typography = NajeType) {
        Landing(if (frozen) stillT else null, { email = true }, onDone)
        if (email) ModalBottomSheet({ email = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Tile) {
            Box(Modifier.fillMaxWidth().heightIn(max = 620.dp)) { EmailLogin({ email = false }, onDone) }
        }
    }
}

// ---- timeline: one shared clock drives the tagline and the ink line ----
private const val T0 = 1.3f; private const val TYPE = .055f; private const val HOLD = 1.9f; private const val DEL = .02f; private const val GAP = .35f
private fun lineDur(l: String) = l.length * TYPE + HOLD + l.length * DEL + GAP
/** (line index, seconds into that line) */
private fun phase(t: Float, lines: List<String>): Pair<Int, Float> {
    if (t < T0) return -1 to 0f
    val total = lines.sumOf { lineDur(it).toDouble() }.toFloat(); var x = (t - T0) % total; val loop = ((t - T0) / total).toInt()
    lines.forEachIndexed { i, l -> val d = lineDur(l); if (x < d) return (i + loop * lines.size) to x; x -= d }
    return 0 to 0f
}
private fun typed(l: String, x: Float): String { val n = l.length
    val k = when { x < n * TYPE -> (x / TYPE).toInt(); x < n * TYPE + HOLD -> n; else -> (n - ((x - n * TYPE - HOLD) / DEL).toInt()).coerceAtLeast(0) }
    return l.take(k.coerceIn(0, n)) }

@Composable
private fun Landing(stillT: Float?, onEmail: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val haptic = LocalHapticFeedback.current
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    var t by remember { mutableFloatStateOf(stillT ?: 0f) }
    val running = stillT == null && MotionClock.foreground
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t += ((now - last) / 1e9f).coerceIn(0f, 0.1f)
            last = now
        }
    }
    val lines = TAGLINES; val (idx, x) = phase(stillT ?: t, lines)
    val ink = Ink; val muted = Muted
    // Consent lives on the welcome screen: one checkbox under the sign-in buttons, remembered forever.
    var agreed by remember { mutableStateOf(ConsentStore.pre(ctx)) }
    var warn by remember { mutableStateOf(false) }
    var doc by remember { mutableStateOf<String?>(null) }
    val shake = remember { androidx.compose.animation.core.Animatable(0f) }
    fun guard(): Boolean {
        if (agreed) { ConsentStore.setPre(ctx, true); return true }
        warn = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { if (stillT == null) { shake.snapTo(0f); for (d in listOf(14f, -12f, 9f, -6f, 3f, 0f)) shake.animateTo(d, androidx.compose.animation.core.tween(55)) } }
        return false
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val bgModifier = if (dark) {
        Modifier.background(MaterialTheme.colorScheme.background)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(Color(0xFFFBF9F4), Color(0xFFEFEAE0))))
    }
    BoxWithConstraints(Modifier.fillMaxSize().then(bgModifier).safeDrawingPadding()) {
        val screen = maxHeight
        val compact = screen < 700.dp
        val scene = if (idx < 0) 0 else idx % lines.size
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = screen)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(top = if (compact) 16.dp else 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NajeBrand(dark = dark, logoSize = if (compact) 180.dp else 248.dp, still = stillT != null)
                Spacer(Modifier.height(8.dp))
                LineMorph(scene, ink, Modifier.fillMaxWidth().height(if (compact) 96.dp else 132.dp), still = stillT != null)
                Spacer(Modifier.height(8.dp))
                val shown = when {
                    stillT != null -> lines[scene]
                    idx < 0 -> ""
                    else -> "${typed(lines[scene], x)}|"
                }
                Text(
                    shown,
                    fontSize = 15.sp,
                    color = muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                )
            }

            Column(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Enter(if (stillT != null) 5f else t, 1.5f) {
                    Surface({ if (!guard()) return@Surface
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress); busy = true; err = null
                        scope.launch { runCatching { Backend.googleSignIn(ctx) }.onSuccess { onDone() }.onFailure {
                            android.util.Log.e("NajeAuth", "google login failed", it); err = googleAuthError(it) }; busy = false } },
                        Modifier.fillMaxWidth().height(56.dp).pressScale(), enabled = !busy, shape = RoundedCornerShape(28.dp), color = ink, shadowElevation = if (dark) 0.dp else 6.dp) {
                        PillRow(busy, MaterialTheme.colorScheme.background, { Image(painterResource(R.drawable.ic_google), null, Modifier.size(18.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.background)) }, tr(R.string.login_google)) }
                }
                Spacer(Modifier.height(12.dp))
                Enter(if (stillT != null) 5f else t, 1.62f) {
                    // Email/password sign-in is disabled (NAJE-226): Google is the main path; a small admin entry keeps EmailLogin reachable.
                    Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AlternateEmail, null, Modifier.size(14.dp), tint = muted)
                        Spacer(Modifier.width(6.dp))
                        Text(if (Lang.en) "Email sign-in is temporarily disabled" else "تسجيل الدخول بالبريد معطل حالياً", fontSize = 13.sp, color = muted)
                        Spacer(Modifier.width(10.dp))
                        Text(if (Lang.en) "Admin sign-in" else "دخول المشرف", fontSize = 13.sp, color = ink,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = !busy) { if (guard()) onEmail() }.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Enter(if (stillT != null) 5f else t, 1.76f) {
                    Row(Modifier.fillMaxWidth().graphicsLayer { translationX = shake.value.dp.toPx() }.clip(RoundedCornerShape(14.dp))
                        .background(if (warn && !agreed) MaterialTheme.colorScheme.error.copy(alpha = .08f) else Color.Transparent)
                        .toggleable(agreed, role = androidx.compose.ui.semantics.Role.Checkbox) { agreed = it; if (it) { warn = false; ConsentStore.setPre(ctx, true) } else ConsentStore.setPre(ctx, false) }
                        .padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(agreed, null, colors = CheckboxDefaults.colors(checkedColor = ink, checkmarkColor = MaterialTheme.colorScheme.background,
                            uncheckedColor = if (warn) MaterialTheme.colorScheme.error else muted))
                        Spacer(Modifier.width(4.dp))
                        ConsentText(muted, { doc = it })
                    }
                }
                androidx.compose.animation.AnimatedVisibility(warn && !agreed) {
                    Text(if (Lang.en) "Please agree to the Terms and Privacy Policy first" else "لازم توافق على شروط الخدمة وسياسة الخصوصية أولاً",
                        color = MaterialTheme.colorScheme.error, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
            }
        }
    }
    doc?.let { LegalSheet(it) { doc = null } }
}

@Composable private fun Enter(t: Float, at: Float, c: @Composable () -> Unit) {
    val p = ((t - at) / .6f).coerceIn(0f, 1f); val e = 1 - (1 - p).pow(3)
    Box(Modifier.graphicsLayer { alpha = e; translationY = (1 - e) * 28.dp.toPx(); scaleX = .96f + .04f * e; scaleY = .96f + .04f * e }) { c() }
}

@Composable private fun PillRow(busy: Boolean, fg: Color, icon: @Composable () -> Unit, label: String) =
    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = fg) else icon()
        Spacer(Modifier.width(12.dp)); Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg) }

/** App-wide language flag (kept here; PR #58 dropped it with the old login art). */
object Lang { var en by mutableStateOf(false) }

@Preview(name = "Login — Dark", showBackground = true, backgroundColor = 0xFF000000)
@Composable private fun LoginScreenDarkPreview() {
    LoginScreen(still = true, previewDark = true) {}
}

@Preview(name = "Login — Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable private fun LoginScreenLightPreview() {
    LoginScreen(still = true, previewDark = false) {}
}
