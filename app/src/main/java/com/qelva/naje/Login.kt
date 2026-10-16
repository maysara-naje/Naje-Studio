package com.qelva.naje

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.*

private val TAGLINES get() = listOf(tr(R.string.s_6e9019c8), tr(R.string.s_811fbb9c), tr(R.string.s_89592d0c), tr(R.string.s_e6423e2e), tr(R.string.s_130e92eb))

/** Landing login. [stillT] freezes the scene at that time (seconds) for screenshots. */
@Composable
fun LoginScreen(still: Boolean = false, startEmail: Boolean = false, stillT: Float = 6f, onDone: () -> Unit) {
    var email by remember { mutableStateOf(startEmail) }
    AnimatedContent(email, label = "login") { e -> if (e) EmailLogin({ email = false }, onDone) else Landing(if (still) stillT else null, { email = true }, onDone) }
}

private class Ripple(val o: Offset, val t0: Float)

@Composable
private fun Landing(stillT: Float?, onEmail: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val haptic = LocalHapticFeedback.current
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    // scene clock (seconds since launch)
    var t by remember { mutableFloatStateOf(stillT ?: 0f) }
    if (stillT == null) LaunchedEffect(Unit) { val s = withFrameNanos { it }; while (true) withFrameNanos { t = (it - s) / 1e9f } }
    // tilt parallax from gravity sensor, low-passed
    var tilt by remember { mutableStateOf(Offset.Zero) }
    if (stillT == null) DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { val tx = (-e.values[0] / 9.81f).coerceIn(-1f, 1f); val ty = ((e.values[1] - 7f) / 9.81f).coerceIn(-1f, 1f)
                tilt = Offset(tilt.x + (tx - tilt.x) * .08f, tilt.y + (ty - tilt.y) * .08f) }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {} }
        sm.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { sm.registerListener(l, it, SensorManager.SENSOR_DELAY_GAME) }
        onDispose { sm.unregisterListener(l) }
    }
    val ripples = remember { mutableStateListOf<Ripple>() }
    if (stillT != null && ripples.isEmpty() && stillT in 3f..5f) ripples.add(Ripple(Offset(.62f, .78f), stillT - .9f))
    val ink = Ink; val muted = Muted
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
        .pointerInput(Unit) { detectTapGestures { p -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); ripples.add(Ripple(Offset(p.x / size.width, p.y / size.height), t)); if (ripples.size > 4) ripples.removeAt(0) } }) {
        Scene(t, tilt, ripples, ink, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Telemetry(t, tilt, top = true)
            Spacer(Modifier.weight(.55f))
            Wordmark(t, ink, muted)
            Spacer(Modifier.height(28.dp))
            Typewriter(TAGLINES, stillT, t)
            Spacer(Modifier.weight(1.3f))
            Enter(t, 1.6f) {
                Surface({ haptic.performHapticFeedback(HapticFeedbackType.LongPress); busy = true; err = null
                    scope.launch { runCatching { Backend.googleSignIn(ctx) }.onSuccess { onDone() }.onFailure {
                        err = when (it) { is androidx.credentials.exceptions.GetCredentialCancellationException -> null
                            is androidx.credentials.exceptions.NoCredentialException -> tr(R.string.s_0f953e57)
                            else -> authError(it) } }; busy = false } },
                    Modifier.fillMaxWidth().height(56.dp), enabled = !busy, shape = RoundedCornerShape(28.dp), color = ink) {
                    PillRow(busy, MaterialTheme.colorScheme.background, { Image(painterResource(R.drawable.ic_google), null, Modifier.size(18.dp)) }, tr(R.string.login_google)) }
            }
            Spacer(Modifier.height(12.dp))
            Enter(t, 1.75f) {
                Surface({ haptic.performHapticFeedback(HapticFeedbackType.LongPress); onEmail() }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent, border = BorderStroke(1.dp, ink.copy(alpha = .5f))) {
                    PillRow(false, ink, { Icon(Icons.Outlined.AlternateEmail, null, Modifier.size(18.dp), tint = ink) }, tr(R.string.s_da3a85e1)) }
            }
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
            Spacer(Modifier.height(20.dp))
            Enter(t, 1.9f) { Terms(muted, ink) }
            Telemetry(t, tilt, top = false)
        }
    }
}

@Composable private fun Enter(t: Float, at: Float, c: @Composable () -> Unit) {
    val p = ((t - at) / .55f).coerceIn(0f, 1f); val e = 1 - (1 - p).pow(3)
    Box(Modifier.graphicsLayer { alpha = e; translationY = (1 - e) * 28.dp.toPx() }) { c() }
}

@Composable private fun PillRow(busy: Boolean, fg: Color, icon: @Composable () -> Unit, label: String) =
    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = fg) else icon()
        Spacer(Modifier.width(12.dp)); Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg) }

@Composable private fun Terms(muted: Color, ink: Color) {
    val uri = LocalUriHandler.current
    val link = androidx.compose.ui.text.SpanStyle(color = ink, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
    fun lk(url: String) = androidx.compose.ui.text.LinkAnnotation.Url(url, androidx.compose.ui.text.TextLinkStyles(link)) { uri.openUri(url) }
    val terms = androidx.compose.ui.text.buildAnnotatedString {
        append(tr(R.string.s_2b15b807)); withLink(lk(BuildConfig.API_BASE + "/Terms-of-Service")) { append(tr(R.string.login_terms)) }
        append(tr(R.string.s_977409a5)); withLink(lk(BuildConfig.API_BASE + "/Privacy-Policy")) { append(tr(R.string.login_privacy)) } }
    Text(terms, color = muted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 18.sp, modifier = Modifier.heightIn(min = 48.dp).wrapContentHeight())
}

/** Blueprint telemetry: monospace corner readouts. */
@Composable private fun Telemetry(t: Float, tilt: Offset, top: Boolean) {
    val style = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.sp, letterSpacing = .6.sp, color = Muted.copy(alpha = .75f))
    val a = ((t - .2f) / .6f).coerceIn(0f, 1f)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth().alpha(a).padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (top) { Text("N 32.2211°  E 35.2544°\nGRID 24×∞  FOV 62°", style = style)
                Text("NAJE/STUDIO\nv${BuildConfig.VERSION_NAME} · ${if (Lang.en) "EN" else "AR"}", style = style, textAlign = TextAlign.End) }
            else { val n = builtEdges(t); Text("MODELS 12\nTOOLS 9 · STUDIOS ${STUDIOS.size}", style = style)
                Text(String.format(java.util.Locale.US, "LINKS %02d/%02d\nTILT %+.2f %+.2f", n, EDGES.size, tilt.x, tilt.y), style = style, textAlign = TextAlign.End) }
        }
    }
}

/** Huge wordmark: letters rise in staggered, then a dimension line draws beneath with ticks. */
@Composable private fun Wordmark(t: Float, ink: Color, muted: Color) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                "Naje".forEachIndexed { i, c ->
                    val p = ((t - .25f - i * .12f) / .7f).coerceIn(0f, 1f); val e = 1 - (1 - p).pow(4)
                    Text(c.toString(), fontSize = 112.sp, fontWeight = FontWeight.Black, letterSpacing = (-4).sp, lineHeight = 112.sp, color = ink,
                        modifier = Modifier.alignByBaseline().graphicsLayer { alpha = e; translationY = (1 - e) * 60.dp.toPx(); scaleY = .85f + .15f * e })
                }
                val ps = ((t - .95f) / .5f).coerceIn(0f, 1f)
                Text("Studio", fontSize = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp, color = muted,
                    modifier = Modifier.alignByBaseline().padding(start = 8.dp).alpha(ps).graphicsLayer { translationX = (1 - ps) * -12.dp.toPx() })
            }
            val d = ((t - .9f) / .8f).coerceIn(0f, 1f); val de = 1 - (1 - d).pow(3)
            Canvas(Modifier.width(260.dp).height(14.dp)) {
                val c = ink.copy(alpha = .45f); val w = size.width * de; val y = size.height / 2
                drawLine(c, Offset(0f, y), Offset(w, y), 1f)
                drawLine(c, Offset(0f, 0f), Offset(0f, size.height), 1f)
                if (de > .98f) drawLine(c, Offset(size.width, 0f), Offset(size.width, size.height), 1f)
                var x = 0f; while (x <= w) { drawLine(c, Offset(x, y - 3f), Offset(x, y + 3f), 1f); x += size.width / 20 }
            }
        }
    }
}

@Composable
private fun Typewriter(lines: List<String>, stillT: Float?, t: Float) {
    var shown by remember(lines) { mutableStateOf(if (stillT != null) lines[0].take(((stillT - 1.2f) * 18).toInt().coerceIn(0, lines[0].length)) else "") }
    var caret by remember { mutableStateOf(true) }
    if (stillT == null) {
        LaunchedEffect(lines) { delay(1200); var i = 0; while (true) { val l = lines[i % lines.size]
            for (k in 1..l.length) { shown = l.take(k); delay(55) }; delay(1800)
            for (k in l.length downTo 0) { shown = l.take(k); delay(22) }; delay(350); i++ } }
        LaunchedEffect(Unit) { while (true) { delay(530); caret = !caret } }
    }
    Row(Modifier.height(28.dp).alpha(((t - .9f) / .4f).coerceIn(0f, 1f)), verticalAlignment = Alignment.CenterVertically) {
        Text(shown, fontSize = 17.sp, color = Muted)
        Box(Modifier.padding(start = 3.dp).width(2.dp).height(20.dp).background(if (caret) Ink else Color.Transparent))
    }
}

// ---- scene ----
// Nodes live on the floor plane: (worldX in [-1,1], depth z). Edges form one by one, then the network holds and rebuilds.
private val NODES = listOf(-.9f to 2.2f, -.45f to 1.5f, .1f to 2.6f, .55f to 1.6f, .95f to 2.4f, -.2f to 4.2f, .4f to 3.6f, -.7f to 3.4f, .8f to 4.8f, .05f to 1.2f, -1.1f to 5.2f, .3f to 6f, -.4f to 7f, 1.1f to 3.2f)
private val EDGES = listOf(9 to 1, 9 to 3, 1 to 0, 3 to 4, 1 to 2, 2 to 3, 2 to 6, 2 to 5, 5 to 7, 0 to 7, 6 to 8, 4 to 13, 13 to 8, 5 to 11, 7 to 10, 11 to 12, 6 to 11, 10 to 12)
private const val BUILD_START = 1.4f; private const val PER_EDGE = .45f; private const val CYCLE = 22f
private fun cycT(t: Float) = if (t < BUILD_START) -1f else (t - BUILD_START) % CYCLE
private fun builtEdges(t: Float) = cycT(t).let { if (it < 0) 0 else min(EDGES.size, (it / PER_EDGE).toInt() + 1).coerceAtMost(EDGES.size) }

@Composable
private fun Scene(t: Float, tilt: Offset, ripples: List<Ripple>, ink: Color, modifier: Modifier) = Canvas(modifier) {
    val w = size.width; val h = size.height
    val intro = ((t - .1f) / 1.2f).coerceIn(0f, 1f).let { 1 - (1 - it).pow(3) }
    val hz = h * .50f + tilt.y * 14.dp.toPx() + (1 - intro) * h * .25f
    val vpx = w / 2 + tilt.x * 36.dp.toPx()
    val focal = (h - hz) * .55f
    fun proj(x: Float, z: Float) = Offset(vpx + x * w * .9f / z, hz + focal / z)
    fun disp(p: Offset): Offset {
        var dy = 0f
        for (r in ripples) { val age = t - r.t0; if (age < 0 || age > 2.4f) continue
            val o = Offset(r.o.x * w, r.o.y * h); val d = (p - o).getDistance(); val front = age * w * .55f
            val band = d - front; if (abs(band) < 70.dp.toPx()) dy += -sin(band / 14.dp.toPx()) * 7.dp.toPx() * (1 - age / 2.4f) * exp(-abs(band) / 40.dp.toPx()) }
        return Offset(p.x, p.y + dy)
    }
    val line = ink
    // horizon
    drawLine(line.copy(alpha = .28f * intro), Offset(0f, hz), Offset(w, hz), 1.2f)
    val scroll = (t * .35f) % 1f
    // depth rows
    for (i in 0 until 22) { val z = 1f + i - scroll; if (z < .55f) continue
        val y = hz + focal / z; if (y > h + 40) continue
        val a = (.04f + .14f * (1f / z).coerceAtMost(1f)) * intro
        val path = Path(); val seg = 28
        for (s in 0..seg) { val p = disp(Offset(w * s / seg, y)); if (s == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        drawPath(path, line.copy(alpha = a), style = Stroke(1f)) }
    // converging columns
    for (j in -16..16) { val x = j / 8f
        val path = Path(); val seg = 18
        for (s in 0..seg) { val z = .55f + (s.toFloat() / seg).pow(2) * 40f; val p = disp(proj(x, z)); if (s == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        drawPath(path, line.copy(alpha = .085f * intro), style = Stroke(1f)) }
    // network
    val ct = cycT(t); val fadeOut = if (ct > CYCLE - 1.2f) ((CYCLE - ct) / 1.2f).coerceIn(0f, 1f) else 1f
    val drift = { i: Int -> Offset(sin(t * .6f + i) * 2.dp.toPx(), cos(t * .5f + i * 1.3f) * 1.5f.dp.toPx()) }
    val pts = NODES.mapIndexed { i, (x, z) -> disp(proj(x, z)) + drift(i) }
    val lift = 0f
    if (ct >= 0) EDGES.forEachIndexed { k, (a, b) ->
        val e0 = k * PER_EDGE; val p = ((ct - e0) / .5f).coerceIn(0f, 1f); if (p <= 0f) return@forEachIndexed
        val A = pts[a]; val B = pts[b]; val end = A + (B - A) * p
        val fresh = (1f - (ct - e0 - .5f) / .8f).coerceIn(0f, 1f)
        drawLine(line.copy(alpha = (.22f + .4f * fresh) * fadeOut), A, end, 1.1f + 1.2f * fresh)
        // travelling pulse on built edges
        if (p >= 1f) { val ph = ((t * .5f + k * .37f) % 1f); drawCircle(line.copy(alpha = .55f * fadeOut), 1.8f.dp.toPx(), A + (B - A) * ph) }
    }
    pts.forEachIndexed { i, o ->
        val born = EDGES.indexOfFirst { it.first == i || it.second == i }.let { if (it < 0) 0f else it * PER_EDGE }
        val p = if (ct < 0) 0f else ((ct - born) / .4f).coerceIn(0f, 1f); if (p <= 0f) return@forEachIndexed
        val z = NODES[i].second; val r = (4.5f / sqrt(z)).dp.toPx() * p
        drawCircle(line.copy(alpha = .85f * fadeOut), r, o)
        val ring = ((ct - born) / 1.1f).coerceIn(0f, 1f)
        if (ring < 1f) drawCircle(line.copy(alpha = .35f * (1 - ring) * fadeOut), r + ring * 14.dp.toPx(), o, style = Stroke(1f))
    }
}

/** App language flag (Arabic default). Wired to the settings language switch. */
object Lang { var en by mutableStateOf(false) }
