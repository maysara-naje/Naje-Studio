package com.qelva.naje

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.math.*

/** Motion language: firm springs (no bounce), ink strokes as the recurring accent. */
val NajeSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/** Press feedback for any tappable surface: scales to 97% on touch with a damped spring. Observes touches without consuming them. */
fun Modifier.pressScale(to: Float = .965f): Modifier = composed {
    var down by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (down) to else 1f, if (reducedMotion()) snap() else tween(120), label = "press")
    this.graphicsLayer { scaleX = s; scaleY = s }.pointerInput(Unit) {
        awaitPointerEventScope { while (true) { val e = awaitPointerEvent(PointerEventPass.Initial); down = e.changes.any { it.pressed } } }
    }
}

/** Entrance for list items/messages: rises 12dp and fades in once.
 *  DETAILS #35 — user bubbles use fromComposer=true to rise farther, as if from the composer. */
@Composable fun AppearIn(key: Any, fromComposer: Boolean = false, content: @Composable () -> Unit) {
    val still = LocalStill.current
    val a = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key) { a.animateTo(1f, tween(if (fromComposer) 380 else 320, easing = FastOutSlowInEasing)) }
    val dy = if (fromComposer) 48f else 12f
    Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * dy.dp.toPx() }) { content() }
}

/** DETAILS #36 — image results reveal top-to-bottom with an ink wipe instead of a pop. */
fun Modifier.inkWipe(key: Any = Unit): Modifier = composed {
    val still = reducedMotion() || LocalStill.current
    val a = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key) { if (a.value < 1f) a.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
    this.drawWithContent {
        val h = size.height * a.value
        clipRect(left = 0f, top = 0f, right = size.width, bottom = h) { this@drawWithContent.drawContent() }
    }
}

/** True in screenshot/preview runs: animations rest on a representative frame. */
val LocalStill = staticCompositionLocalOf { false }

/** DETAILS #211 — freeze the ink clock while the process is backgrounded. */
object MotionClock { var foreground by mutableStateOf(true) }

@Composable private fun clock(): Float {
    if (LocalStill.current || !MotionClock.foreground) return 1.35f
    val tr = rememberInfiniteTransition(label = "ink")
    return tr.animateFloat(0f, 1000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing)), label = "t").value
}

/** Thinking indicator: a short ink stroke that writes itself, lifts, and writes again. */
@Composable fun InkThinking(label: String? = null, color: Color = MaterialTheme.colorScheme.onSurface) = Row(verticalAlignment = Alignment.CenterVertically) {
    val t = clock()
    Canvas(Modifier.size(34.dp, 16.dp)) {
        val cyc = (t % 1.6f) / 1.6f; val head = (cyc / .7f).coerceAtMost(1f); val tail = ((cyc - .55f) / .45f).coerceIn(0f, 1f)
        val n = 40; val nib = -.6f
        fun p(s: Float) = Offset(size.width * s, size.height * (.5f - .32f * sin(s * 2 * PI.toFloat() * 1.25f + t * 2f)))
        for (i in 1..n) { val s0 = (i - 1f) / n; val s1 = i.toFloat() / n; if (s1 > head || s0 < tail) continue
            val a = p(s0); val b = p(s1); val ang = atan2(b.y - a.y, b.x - a.x)
            drawLine(color, a, b, (1.2f + 1.8f * abs(sin(ang - nib))).dp.toPx() * .9f, StrokeCap.Round) }
    }
    if (label != null) { Spacer(Modifier.width(10.dp)); Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
}

/** Streaming caret appended to text while a reply is arriving. */
@Composable fun InkCaret(color: Color = MaterialTheme.colorScheme.onSurface, blinking: Boolean = true) {
    if (!blinking) return
    val t = clock(); val on = LocalStill.current || (t * 1.8f).toInt() % 2 == 0
    Box(Modifier.padding(top = 4.dp).size(8.dp, 18.dp).graphicsLayer { alpha = if (on) 1f else .15f }) {
        Canvas(Modifier.matchParentSize()) { drawLine(color, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2.5f.dp.toPx(), StrokeCap.Round) }
    }
}

/** §D3 generation placeholder: a 6dp-pitch dot matrix whose opacity wave travels diagonally, sized to the final aspect.
 *  One grey status line cycles «بجهّز المشهد… بصقل التفاصيل… آخر لمسات». Still under reduce-motion. */
@Composable fun InkPlaceholder(kind: String, aspect: Float = 1f, label: String? = null) {
    val still = reducedMotion(); val t = if (still) 0f else clock()
    val ink = MaterialTheme.colorScheme.onSurface; val bg = MaterialTheme.colorScheme.surfaceContainerHigh
    val lines = if (Lang.en) listOf("Setting the scene…", "Sharpening the details…", "Last touches…") else listOf("بجهّز المشهد…", "بصقل التفاصيل…", "آخر لمسات…")
    val line = lines[((t * .45f).toInt()) % lines.size]
    Column {
        Box(Modifier.fillMaxWidth(if (kind == "voice") 1f else .82f).then(if (kind == "voice") Modifier.height(72.dp) else Modifier.aspectRatio(aspect))
            .clip(RoundedCornerShape(16.dp)).background(bg), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                val pitch = 6.dp.toPx(); var y = pitch / 2
                while (y < size.height) { var x = pitch / 2
                    while (x < size.width) {
                        val wave = ((x + y) / (size.width + size.height) + t * .35f) % 1f
                        val a = .08f + .22f * (1f - abs(wave - .5f) * 2f)
                        drawCircle(ink.copy(alpha = a), 1.1.dp.toPx(), Offset(x, y)); x += pitch }
                    y += pitch }
                if (kind == "video") { val r = 7.dp.toPx(); for (k in 0 until 8) { val cx = size.width * (k + .5f) / 8
                    drawRoundRect(ink.copy(alpha = .2f), Offset(cx - r / 2, 8.dp.toPx()), androidx.compose.ui.geometry.Size(r, r * .7f), androidx.compose.ui.geometry.CornerRadius(2f), style = Stroke(1.2f))
                    drawRoundRect(ink.copy(alpha = .2f), Offset(cx - r / 2, size.height - 8.dp.toPx() - r * .7f), androidx.compose.ui.geometry.Size(r, r * .7f), androidx.compose.ui.geometry.CornerRadius(2f), style = Stroke(1.2f)) } }
            }
        }
        Text(label ?: line, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/** Points that count up/down to their new value. */
@Composable fun AnimatedPoints(value: Double, style: TextStyle, color: Color, suffix: (String) -> String = { it }) {
    val still = LocalStill.current
    val v by animateFloatAsState(value.toFloat(), if (still) snap() else tween(900, easing = FastOutSlowInEasing), label = "pts")
    val txt = if (value % 1.0 == 0.0) v.roundToInt().toString() else String.format(java.util.Locale.US, "%.1f", v)
    val labeled = suffix(txt).replace(" ", "\u202F").replace("\u00A0", "\u202F")
    Text(labeled, style = style, color = color)
}

/** Short calligraphic underline: the login ink stroke in miniature. */
@Composable fun InkAccent(modifier: Modifier = Modifier.size(56.dp, 10.dp), color: Color = MaterialTheme.colorScheme.onSurface) {
    val still = LocalStill.current; val d = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { d.animateTo(1f, tween(900, 150, FastOutSlowInEasing)) }
    Canvas(modifier.clearAndSetSemantics { }) { val n = 30; val last = (n * d.value).toInt()
        for (i in 1..last) { val s0 = (i - 1f) / n; val s1 = i.toFloat() / n
            fun p(s: Float) = Offset(size.width * s, size.height * (.55f - .35f * sin(s * PI.toFloat() * 1.6f)))
            val taper = min(1f, min(i / 6f, (n - i) / 6f)).coerceAtLeast(.3f)
            drawLine(color, p(s0), p(s1), 3.dp.toPx() * taper, StrokeCap.Round) } }
}

// ---- official NAJE thinking mark (bars in ink, gold robot marks kept), animated like the source SVG's najePop ----
private val GOLD_BRUSH = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFEBC85A), Color(0xFFD4AF37)))
private fun popAt(c: Float): Pair<Float, Float> { // (opacity, scale) over one 0..1 cycle
    fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f
    return when {
        c < .11f -> { val f = c / .11f; lerp(0f, 1f, f) to lerp(.25f, 1.12f, f) }
        c < .20f -> 1f to lerp(1.12f, 1f, (c - .11f) / .09f)
        c < .52f -> 1f to 1f
        c < .70f -> { val f = (c - .52f) / .18f; lerp(1f, 0f, f) to lerp(1f, .25f, f) }
        else -> 0f to .25f
    }
}
@Composable fun NajeThinking(size: androidx.compose.ui.unit.Dp = 30.dp, label: String? = null) = Row(verticalAlignment = Alignment.CenterVertically) {
    val t = if (LocalStill.current) .99f else clock()
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(size, size * (211f / 300f))) {
        val k = this.size.width / 300f
        drawContext.transform.translate(-106f * k, -146f * k)
        fun el(i: Int, cx: Float, cy: Float, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
            val c = (((t - i * .09f) / 1.9f) % 1f + 1f) % 1f; val (o, s) = if (LocalStillValue) (1f to 1f) else popAt(c)
            if (o <= .01f) return
            drawContext.canvas.save()
            drawContext.transform.translate(cx * k, cy * k); drawContext.transform.scale(s * k, s * k, Offset.Zero); drawContext.transform.translate(-cx, -cy)
            drawIntoAlpha(o) { draw() }
            drawContext.canvas.restore()
        }
        val bars = listOf(106f to 146f, 106f to 220.8f, 106f to 295.6f, 344.9f to 146f, 344.9f to 220.8f, 344.9f to 295.6f)
        val order = listOf(0, 1, 2, -1, -2, 3, 4, 5)
        order.forEachIndexed { i, b ->
            if (b >= 0) { val (x, y) = bars[b]; el(i, x + 30.5f, y + 30.5f) { drawRoundRect(ink.copy(alpha = alphaNow), Offset(x, y), androidx.compose.ui.geometry.Size(61.1f, 61.1f), androidx.compose.ui.geometry.CornerRadius(13.4f)) } }
            else { val dx = if (b == -1) 0f else 73f; val dy = if (b == -1) 0f else 34f
                el(i, 220f + dx, 240.5f + dy) { robot(dx, dy) } }
        }
    }
    if (label != null) { Spacer(Modifier.width(10.dp)); Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
}
private var LocalStillValue = false
private var alphaNow = 1f
private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIntoAlpha(a: Float, block: () -> Unit) { val p = alphaNow; alphaNow = a; block(); alphaNow = p }
private fun androidx.compose.ui.graphics.drawscope.DrawScope.robot(dx: Float, dy: Float) {
    val st = Stroke(7f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    drawRoundRect(GOLD_BRUSH, Offset(191.5f + dx, 225f + dy), androidx.compose.ui.geometry.Size(57f, 44f), androidx.compose.ui.geometry.CornerRadius(10f), style = st, alpha = alphaNow)
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(219.5f + dx, 225f + dy); lineTo(219.5f + dx, 212f + dy); lineTo(208f + dx, 212f + dy)
        moveTo(184f + dx, 247f + dy); lineTo(191.5f + dx, 247f + dy); moveTo(248.5f + dx, 247f + dy); lineTo(256f + dx, 247f + dy)
        moveTo(210f + dx, 242f + dy); lineTo(210f + dx, 252f + dy); moveTo(229f + dx, 242f + dy); lineTo(229f + dx, 252f + dy) }
    drawPath(p, GOLD_BRUSH, style = st, alpha = alphaNow)
}

/** Chained-video progress: one pill per segment — done = ink, current = breathing ink, pending = hairline. */
@Composable fun SegmentTrack(index: Int, count: Int) {
    val ink = MaterialTheme.colorScheme.onSurface; val line = MaterialTheme.colorScheme.outlineVariant
    val br = if (reducedMotion()) 1f else rememberInfiniteTransition(label = "seg").animateFloat(.35f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a").value
    Column(Modifier.fillMaxWidth(.82f).padding(top = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(count) { i -> val n = i + 1
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).let { m -> m.then(Modifier.graphicsLayer { alpha = if (n == index) br else 1f }) }
                    .then(Modifier.drawBehindColor(if (n <= index) ink else line))) } }
        Text(if (Lang.en) "Scene ${index.coerceIn(1, count)} of $count" else "مشهد ${index.coerceIn(1, count)} من $count",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite })
    }
}
private fun Modifier.drawBehindColor(c: Color) = this.then(Modifier.background(c))

private object MarkOnce { var shown = false }
/** §C2: the NAJE mark draws itself in once per launch — a 900ms ease-out reveal sweeping in reading order. Still under reduced motion and in previews. */
@Composable fun NajeMarkReveal(modifier: Modifier = Modifier) {
    val still = reducedMotion() || MarkOnce.shown || androidx.compose.ui.platform.LocalInspectionMode.current || PreviewFlags.screen != null
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { MarkOnce.shown = true; if (p.value < 1f) p.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_logo), null,
        modifier.graphicsLayer { alpha = .25f + .75f * p.value }.drawWithContent {
            val w = size.width * p.value
            clipRect(left = if (rtl) size.width - w else 0f, right = if (rtl) size.width else w) { this@drawWithContent.drawContent() } },
        tint = MaterialTheme.colorScheme.onSurface)
}

/** Icon swap in the composer: the call mark becomes send (or stop) with a short firm scale, not a hard cut. */
@Composable fun PopSwap(key: Any, content: @Composable () -> Unit) {
    val still = reducedMotion() || LocalStill.current
    val a = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (!seen || still) { seen = true; a.snapTo(1f); return@LaunchedEffect }
        a.snapTo(.76f)
        a.animateTo(1f, spring(dampingRatio = .58f, stiffness = 720f))
    }
    Box(Modifier.graphicsLayer { scaleX = a.value; scaleY = a.value }) { content() }
}
