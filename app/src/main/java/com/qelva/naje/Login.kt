package com.qelva.naje

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.*

private val TAGLINES get() = listOf(tr(R.string.s_6e9019c8), tr(R.string.s_811fbb9c), tr(R.string.s_89592d0c), tr(R.string.s_e6423e2e), tr(R.string.s_130e92eb))

/** Landing login. [stillT] freezes the scene at that time (seconds) for screenshots. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun LoginScreen(still: Boolean = false, startEmail: Boolean = false, stillT: Float = 3.4f, onDone: () -> Unit) {
    var email by remember { mutableStateOf(startEmail) }
    val freeze = still || reducedMotion()
    Landing(if (freeze) stillT else null, { email = true }, onDone)
    if (email) ModalBottomSheet({ email = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Tile) {
        Box(Modifier.fillMaxWidth().heightIn(max = 620.dp)) { EmailLogin({ email = false }, onDone) } }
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
    if (stillT == null) LaunchedEffect(Unit) { val s = withFrameNanos { it }; while (true) withFrameNanos { t = (it - s) / 1e9f } }
    val lines = TAGLINES; val (idx, x) = phase(t, lines)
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
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Aura(t, ink, Modifier.fillMaxSize())
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(.8f))
        // parallax: the wordmark floats a touch slower than the background layers
        Box(Modifier.graphicsLayer { translationY = sin(t * .45f) * 3.dp.toPx() }) { Wordmark(t, ink, muted) }
        Spacer(Modifier.height(8.dp))
        InkLine(t, idx, x, ink, Modifier.fillMaxWidth().height(170.dp))
        Spacer(Modifier.height(8.dp))
        // tagline
        val shown = if (idx < 0) "" else typed(lines[idx % lines.size], x)
        Row(Modifier.height(28.dp).alpha(((t - 1f) / .4f).coerceIn(0f, 1f)), verticalAlignment = Alignment.CenterVertically) {
            Text(shown, fontSize = 17.sp, color = muted)
            Box(Modifier.padding(start = 3.dp).width(2.dp).height(20.dp).background(if ((t * 1.9f).toInt() % 2 == 0) ink else Color.Transparent))
        }
        Spacer(Modifier.weight(1f))
        Enter(t, 1.5f) {
            Surface({ if (!guard()) return@Surface
                haptic.performHapticFeedback(HapticFeedbackType.LongPress); busy = true; err = null
                scope.launch { runCatching { Backend.googleSignIn(ctx) }.onSuccess { onDone() }.onFailure {
                    android.util.Log.e("NajeAuth", "google login failed", it); err = googleAuthError(it) }; busy = false } },
                Modifier.fillMaxWidth().height(56.dp).pressScale(), enabled = !busy, shape = RoundedCornerShape(28.dp), color = ink, shadowElevation = if (IsDark) 0.dp else 6.dp) {
                PillRow(busy, MaterialTheme.colorScheme.background, { Image(painterResource(R.drawable.ic_google), null, Modifier.size(18.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.background)) }, tr(R.string.login_google)) }
        }
        Spacer(Modifier.height(12.dp))
        Enter(t, 1.62f) {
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
        Enter(t, 1.76f) {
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
        Spacer(Modifier.height(28.dp))
    }
    }
    doc?.let { LegalSheet(it) { doc = null } }
}

/** Layered ambient background: three soft light pools drifting at different speeds (parallax depth)
 *  and a hairline ink orbit. Pure Canvas, no bitmaps; frozen when motion is reduced (t is fixed). */
@Composable private fun Aura(t: Float, ink: Color, modifier: Modifier) {
    val dark = IsDark
    val warm = ink // black-and-white only: no tinted pools
    val fade = ((t - .1f) / 1.2f).coerceIn(0f, 1f)
    Canvas(modifier) {
        if (dark) return@Canvas
        val w = size.width; val h = size.height; val r = max(w, h)
        fun pool(c: Color, a: Float, cx: Float, cy: Float, rad: Float) =
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(c.copy(alpha = a * fade), Color.Transparent), Offset(cx, cy), rad), rad, Offset(cx, cy))
        // far layer: slow, large
        pool(warm, .16f, w * (.78f + .06f * sin(t * .11f)), h * (.18f + .04f * cos(t * .09f)), r * .62f)
        // mid layer
        pool(ink, .07f, w * (.18f + .08f * cos(t * .17f)), h * (.42f + .05f * sin(t * .14f)), r * .48f)
        // near layer: quicker, smaller, low behind the buttons
        pool(warm, .10f, w * (.55f + .12f * sin(t * .23f)), h * (.86f + .03f * cos(t * .21f)), r * .42f)
        // hairline orbit around the wordmark
        val o = Offset(w / 2f, h * .3f); val rad = w * .46f
        drawArc(ink.copy(alpha = .07f * fade), startAngle = (t * 9f) % 360f, sweepAngle = 250f, useCenter = false,
            topLeft = Offset(o.x - rad, o.y - rad), size = androidx.compose.ui.geometry.Size(rad * 2, rad * 2),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable private fun Enter(t: Float, at: Float, c: @Composable () -> Unit) {
    val p = ((t - at) / .6f).coerceIn(0f, 1f); val e = 1 - (1 - p).pow(3)
    Box(Modifier.graphicsLayer { alpha = e; translationY = (1 - e) * 28.dp.toPx(); scaleX = .96f + .04f * e; scaleY = .96f + .04f * e }) { c() }
}

@Composable private fun PillRow(busy: Boolean, fg: Color, icon: @Composable () -> Unit, label: String) =
    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = fg) else icon()
        Spacer(Modifier.width(12.dp)); Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg) }

/** Bilingual wordmark: heavy Latin "Naje" with the Arabic "ناجي" set beneath a hairline, "STUDIO" opposite. */
@Composable private fun Wordmark(t: Float, ink: Color, muted: Color) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                "Naje".forEachIndexed { i, c ->
                    val p = ((t - .2f - i * .1f) / .7f).coerceIn(0f, 1f); val e = 1 - (1 - p).pow(4)
                    Text(c.toString(), fontSize = 104.sp, fontWeight = FontWeight.Black, letterSpacing = (-3).sp, lineHeight = 104.sp, color = ink,
                        modifier = Modifier.graphicsLayer { alpha = e; translationY = (1 - e) * 36.dp.toPx() })
                }
            }
            val d = ((t - .75f) / .7f).coerceIn(0f, 1f); val de = 1 - (1 - d).pow(3)
            Box(Modifier.fillMaxWidth(de).height(1.dp).background(ink.copy(alpha = .6f)))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp).alpha(((t - 1f) / .5f).coerceIn(0f, 1f)), verticalAlignment = Alignment.CenterVertically) {
                Text("STUDIO", fontSize = 12.sp, letterSpacing = 6.sp, fontWeight = FontWeight.Medium, color = muted)
                Spacer(Modifier.weight(1f))
                Text("ناجي", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
            }
        }
    }
}

// ---- the ink line: one continuous stroke that becomes each thing Naje makes ----
private const val N = 260
private fun resample(pts: List<Offset>): List<Offset> {
    val acc = FloatArray(pts.size); for (i in 1 until pts.size) acc[i] = acc[i - 1] + (pts[i] - pts[i - 1]).getDistance()
    val L = acc.last(); var j = 0
    return List(N) { k -> val s = L * k / (N - 1); while (j < pts.size - 2 && acc[j + 1] < s) j++
        val f = ((s - acc[j]) / max(1e-6f, acc[j + 1] - acc[j])).coerceIn(0f, 1f); pts[j] + (pts[j + 1] - pts[j]) * f }
}
private fun curve(n: Int, f: (Float) -> Offset) = List(n + 1) { f(it / n.toFloat()) }
/** Shapes in a unit box (x 0..1, y 0..1). Every shape is a single open path. */
private val FORMS: List<List<Offset>> by lazy { listOf(
    // 0 brush: a calligraphic sweep with a loop, like a written stroke
    resample(curve(400) { s -> val a = s * 2.2f * PI.toFloat(); val g = exp(-((s - .62f) / .11f).pow(2)); val lp = (s - .62f) * 28f
        Offset(.04f + .92f * s - .07f * g * sin(lp), .55f - .26f * sin(a) * (1 - .35f * s) - .12f * g * (1 - cos(lp))) }),
    // 1 image frame with a horizon of hills inside
    resample(listOf(Offset(.30f, .92f), Offset(.30f, .08f), Offset(.70f, .08f), Offset(.70f, .92f), Offset(.30f, .92f), Offset(.30f, .74f)) +
        curve(60) { s -> Offset(.30f + .40f * s, .74f - .22f * sin(s * PI.toFloat() * 1.6f).absoluteValue * (1 - .4f * s)) } + listOf(Offset(.58f, .30f))),
    // 2 sound waveform
    resample(curve(500) { s -> val env = sin(s * PI.toFloat()).coerceAtLeast(0f).pow(1.3f) * (.55f + .45f * sin(s * 9f)); Offset(.04f + .92f * s, .5f - .40f * env * sin(s * 2 * PI.toFloat() * 11f)) }),
    // 3 code: < / >
    resample(listOf(Offset(.36f, .18f), Offset(.14f, .5f), Offset(.36f, .82f), Offset(.44f, .86f), Offset(.56f, .14f), Offset(.64f, .18f), Offset(.86f, .5f), Offset(.64f, .82f))),
    // 4 film strip: perforated top, frame divider, perforated bottom
    resample(run { val p = mutableListOf(Offset(.08f, .82f), Offset(.08f, .18f)); var x = .08f; val step = .84f / 10
        for (k in 0 until 10) { p += Offset(x + step * .3f, .18f); p += Offset(x + step * .3f, .28f); p += Offset(x + step * .7f, .28f); p += Offset(x + step * .7f, .18f); x += step; p += Offset(x, .18f) }
        p += Offset(.92f, .82f); x = .92f
        for (k in 0 until 10) { p += Offset(x - step * .3f, .82f); p += Offset(x - step * .3f, .72f); p += Offset(x - step * .7f, .72f); p += Offset(x - step * .7f, .82f); x -= step; p += Offset(x, .82f) }
        p += Offset(.5f, .82f); p += Offset(.5f, .30f); p }),
) }

@Composable
private fun InkLine(t: Float, idx: Int, x: Float, ink: Color, modifier: Modifier) = Canvas(modifier) {
    val w = size.width; val h = size.height
    val cur = if (idx < 0) 0 else idx % FORMS.size; val prev = if (idx <= 0) 0 else (idx - 1) % FORMS.size
    val m = if (idx <= 0) 1f else (x / 1.1f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    val draw = ((t - .5f) / 1.6f).coerceIn(0f, 1f).let { 1 - (1 - it).pow(2) }
    val A = FORMS[prev]; val B = FORMS[cur]
    // the box is wider for horizontal forms, square-ish for icons
    val pad = 8.dp.toPx(); val nib = (-35f) * PI.toFloat() / 180f; val base = 3.4f.dp.toPx()
    val pts = List(N) { i -> val a = A[i]; val b = B[i]; val p = a + (b - a) * m
        // a breath of the hand: tiny living wobble
        val wob = sin(t * 1.3f + i * .09f) * .004f
        Offset(pad + (w - 2 * pad) * p.x, pad + (h - 2 * pad) * (p.y + wob)) }
    val last = (draw * (N - 1)).toInt()
    for (i in 1..last) { val a = pts[i - 1]; val b = pts[i]; val d = b - a
        val ang = atan2(d.y, d.x); val k = .28f + .72f * abs(sin(ang - nib))
        val taper = min(1f, min(i / 18f, (N - i) / 18f)).coerceAtLeast(.25f)
        drawLine(ink, a, b, base * k * taper, StrokeCap.Round) }
    // the nib: a small dot that rides the stroke while it draws, then rests at the end
    drawCircle(ink, 2.6f.dp.toPx(), pts[last])
}

/** App language flag (Arabic default). Wired to the settings language switch. */
object Lang { var en by mutableStateOf(false) }
