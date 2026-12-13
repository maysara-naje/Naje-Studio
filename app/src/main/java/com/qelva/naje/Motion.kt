package com.qelva.naje

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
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
/** Aspect ratios from the server can be zero/negative/NaN while media is generating; Compose requires > 0. */
internal fun safeAspectRatio(aspect: Float): Float = if (aspect > 0f && !aspect.isNaN() && !aspect.isInfinite()) aspect else 1f

@Composable fun InkPlaceholder(kind: String, aspect: Float = 1f, label: String? = null) {
    val safeAspect = safeAspectRatio(aspect)
    val still = reducedMotion(); val t = if (still) 0f else clock()
    val ink = MaterialTheme.colorScheme.onSurface; val bg = MaterialTheme.colorScheme.surfaceContainerHigh
    val lines = if (Lang.en) listOf("Setting the scene…", "Sharpening the details…", "Last touches…") else listOf("بجهّز المشهد…", "بصقل التفاصيل…", "آخر لمسات…")
    val line = lines[((t * .45f).toInt()) % lines.size]
    Column {
        Box(Modifier.fillMaxWidth(if (kind == "voice") 1f else .82f).then(if (kind == "voice") Modifier.height(72.dp) else Modifier.aspectRatio(safeAspect))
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
@Composable fun NajeThinking(
    size: androidx.compose.ui.unit.Dp = 30.dp,
    label: String? = null,
    interactive: Boolean = true,
    preview: Boolean = false,
) = Row(verticalAlignment = Alignment.CenterVertically) {
    val still = preview || LocalStill.current || reducedMotion() || !MotionClock.foreground
    val t = if (still) .99f else clock()
    val isBlinking = rememberNajeLivingBlink(active = !still, preview = still)
    val gaze = rememberNajeLivingGaze(isActive = !still, preview = still)
    val satT = if (still) 0f else rememberInfiniteTransition(label = "najeThinkingSat").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2100, easing = LinearEasing)),
        label = "satT",
    ).value
    val ink = MaterialTheme.colorScheme.onSurface
    val robotBrush = if (IsDark) SolidColor(Color(0xFFAFAFAF)) else GOLD_BRUSH
    val cd = if (Lang.en) "Loading" else "عم يتحمّل"
    Canvas(
        Modifier
            .size(size, size * (211f / 300f))
            .semantics { contentDescription = cd }
            .najeLivingTapReaction(interactive = interactive && !still),
    ) {
        val k = this.size.width / 300f
        withTransform({ translate(-106f * k, -146f * k) }) {
        fun el(i: Int, cx: Float, cy: Float, draw: androidx.compose.ui.graphics.drawscope.DrawScope.(Float) -> Unit) {
            val c = (((t - i * .09f) / 1.9f) % 1f + 1f) % 1f; val (o, s) = if (still) (1f to 1f) else popAt(c)
            if (o <= .01f) return
            drawContext.canvas.save()
            drawContext.transform.translate(cx * k, cy * k); drawContext.transform.scale(s * k, s * k, Offset.Zero); drawContext.transform.translate(-cx, -cy)
            draw(o)
            drawContext.canvas.restore()
        }
        val bars = listOf(106f to 146f, 106f to 220.8f, 106f to 295.6f, 344.9f to 146f, 344.9f to 220.8f, 344.9f to 295.6f)
        val order = listOf(0, 1, 2, -1, -2, 3, 4, 5)
        order.forEachIndexed { i, b ->
            if (b >= 0) { val (x, y) = bars[b]; el(i, x + 30.5f, y + 30.5f) { a -> drawRoundRect(ink.copy(alpha = a), Offset(x, y), androidx.compose.ui.geometry.Size(61.1f, 61.1f), androidx.compose.ui.geometry.CornerRadius(13.4f)) } }
            else {
                val dx = if (b == -1) 0f else 73f
                val dy = if (b == -1) 0f else 34f
                val eyeGaze = if (b == -1) Offset(gaze.x * 2.2f, gaze.y * 2.2f) else Offset(-gaze.x * 2.2f, gaze.y * 2.2f)
                el(i, 220f + dx, 240.5f + dy) { a -> robot(dx, dy, robotBrush, alpha = a, eyeGaze = eyeGaze, isBlinking = isBlinking) }
            }
        }
        // G11-093: Satellite thought cube aligned with NajeLivingCharacters.tsx (2.1s infinite easeInOut: y [0,-3.5,0], rotate [0,18,-10,0], opacity [0.65,1,0.65])
        val satY = if (still) 0f else sampleLivingKeyframes(satT, floatArrayOf(0f, -3.5f, 0f)) * (211f / 40f)
        val satRot = if (still) 0f else sampleLivingKeyframes(satT, floatArrayOf(0f, 18f, -10f, 0f))
        val satAlpha = if (still) 0.85f else sampleLivingKeyframes(satT, floatArrayOf(0.65f, 1f, 0.65f))
        val satCx = 291f
        val satCy = 186f + satY
        drawContext.canvas.save()
        drawContext.transform.translate(satCx * k, satCy * k)
        drawContext.transform.rotate(satRot, Offset.Zero)
        drawContext.transform.scale(k, k, Offset.Zero)
        drawRoundRect(
            color = LivingTerracotta.copy(alpha = satAlpha),
            topLeft = Offset(-13f, -13f),
            size = androidx.compose.ui.geometry.Size(26f, 26f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(7.8f, 7.8f),
        )
        drawContext.canvas.restore()
        }
    }
    if (label != null) { Spacer(Modifier.width(10.dp)); Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.robot(
    dx: Float,
    dy: Float,
    brush: Brush,
    alpha: Float = 1f,
    eyeGaze: Offset = Offset.Zero,
    isBlinking: Boolean = false,
) {
    val st = Stroke(7f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    drawRoundRect(brush, Offset(191.5f + dx, 225f + dy), androidx.compose.ui.geometry.Size(57f, 44f), androidx.compose.ui.geometry.CornerRadius(10f), style = st, alpha = alpha)
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(219.5f + dx, 225f + dy); lineTo(219.5f + dx, 212f + dy); lineTo(208f + dx, 212f + dy)
        moveTo(184f + dx, 247f + dy); lineTo(191.5f + dx, 247f + dy); moveTo(248.5f + dx, 247f + dy); lineTo(256f + dx, 247f + dy)
        val gx = eyeGaze.x; val gy = eyeGaze.y
        if (isBlinking) {
            moveTo(206.5f + dx + gx, 247f + dy + gy); lineTo(213.5f + dx + gx, 247f + dy + gy)
            moveTo(225.5f + dx + gx, 247f + dy + gy); lineTo(232.5f + dx + gx, 247f + dy + gy)
        } else {
            moveTo(210f + dx + gx, 242f + dy + gy); lineTo(210f + dx + gx, 252f + dy + gy)
            moveTo(229f + dx + gx, 242f + dy + gy); lineTo(229f + dx + gx, 252f + dy + gy)
        }
    }
    drawPath(p, brush, style = st, alpha = alpha)
}

/** Chained-video progress: one pill per segment — done = ink, current = breathing ink, pending = hairline. */
internal fun clampSegmentIndex(index: Int, count: Int): Int = if (count <= 0) 1 else index.coerceIn(1, count)

@Composable fun SegmentTrack(index: Int, count: Int) {
    if (count <= 0) return
    val ink = MaterialTheme.colorScheme.onSurface; val line = MaterialTheme.colorScheme.outlineVariant
    val stillSeg = reducedMotion() || LocalStill.current || !MotionClock.foreground
    val brState: State<Float> = if (stillSeg) remember { mutableFloatStateOf(1f) }
    else rememberInfiniteTransition(label = "seg").animateFloat(.35f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")
    val br by brState
    Column(Modifier.fillMaxWidth(.82f).padding(top = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(count) { i -> val n = i + 1
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).let { m -> m.then(Modifier.graphicsLayer { alpha = if (n == index) br else 1f }) }
                    .then(Modifier.drawBehindColor(if (n <= index) ink else line))) } }
        Text(if (Lang.en) "Scene ${clampSegmentIndex(index, count)} of $count" else "مشهد ${clampSegmentIndex(index, count)} من $count",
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

/* ============================================================================
 * G11-016: Send Breath Animation (.naje-send-breath + .naje-send-mark)
 * ============================================================================ */

private val CssEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val CssEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/* ============================================================================
 * G11-031: Agent pulse / glide / blink (@keyframes najeNPulse / najeAgentGlide / najeAgentBlink)
 * Standing rule: never render an in-thread pulsing "N" row; apply to header BotAvatar / badges.
 * ============================================================================ */

/**
 * Exact 1:1 port of `index.css` `@keyframes najeNPulse` / `.naje-n-pulse` (lines 1252–1266):
 * `1.5s ease-in-out infinite`, `0%/100%` opacity `0.72` scale `0.94` → `50%` opacity `1` scale `1.1`.
 */
fun Modifier.najeNPulse(active: Boolean = true): Modifier = composed {
    if (!active || reducedMotion() || LocalStill.current || !MotionClock.foreground) return@composed this
    val inf = rememberInfiniteTransition(label = "najeNPulse")
    val p by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = CssEaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "nPulsePhase",
    )
    graphicsLayer {
        alpha = 0.72f + 0.28f * p
        val s = 0.94f + 0.16f * p
        scaleX = s
        scaleY = s
    }
}

/**
 * Exact 1:1 port of `index.css` `@keyframes najeAgentGlide` / `.naje-agent-active` (lines 1268–1295):
 * `2.6s ease-in-out infinite`:
 * - 0%, 100%: translate(0, 0), rotate(0deg)
 * - 25% (650ms): translate(3dp, -1.5dp), rotate(-3deg)
 * - 50% (1300ms): translate(6dp, 0), rotate(0deg)
 * - 75% (1950ms): translate(3dp, 1.5dp), rotate(3deg)
 */
fun Modifier.najeAgentGlide(active: Boolean = true): Modifier = composed {
    if (!active || reducedMotion() || LocalStill.current || !MotionClock.foreground) return@composed this
    val inf = rememberInfiniteTransition(label = "najeAgentGlide")
    val tx by inf.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2600
                0f at 0 using CssEaseInOut
                3f at 650 using CssEaseInOut
                6f at 1300 using CssEaseInOut
                3f at 1950 using CssEaseInOut
                0f at 2600
            },
        ),
        label = "glideTx",
    )
    val ty by inf.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2600
                0f at 0 using CssEaseInOut
                -1.5f at 650 using CssEaseInOut
                0f at 1300 using CssEaseInOut
                1.5f at 1950 using CssEaseInOut
                0f at 2600
            },
        ),
        label = "glideTy",
    )
    val rot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2600
                0f at 0 using CssEaseInOut
                -3f at 650 using CssEaseInOut
                0f at 1300 using CssEaseInOut
                3f at 1950 using CssEaseInOut
                0f at 2600
            },
        ),
        label = "glideRot",
    )
    graphicsLayer {
        translationX = tx.dp.toPx()
        translationY = ty.dp.toPx()
        rotationZ = rot
    }
}

/**
 * Exact 1:1 port of `index.css` `@keyframes najeAgentBlink` (lines 1283–1290):
 * `3.4s ease-in-out infinite`: `0%, 42%, 48%, 92%, 98%, 100%` → `1f`; `45%, 95%` → `0.12f`.
 */
@Composable
fun rememberNajeAgentBlinkScaleY(active: Boolean = true): Float {
    if (!active || reducedMotion() || LocalStill.current || !MotionClock.foreground) return 1f
    val inf = rememberInfiniteTransition(label = "najeAgentBlink")
    val sy by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3400
                1f at 0 using LinearEasing
                1f at 1428 using CssEaseInOut   // 42%
                0.12f at 1530 using CssEaseInOut // 45%
                1f at 1632 using LinearEasing    // 48%
                1f at 3128 using CssEaseInOut   // 92%
                0.12f at 3230 using CssEaseInOut // 95%
                1f at 3332 using LinearEasing    // 98%
                1f at 3400
            },
        ),
        label = "blinkScaleY",
    )
    return sy
}

/** Exact 1:1 port of `index.css` `.naje-agent-eye-blink` (`transform-origin: center`, 3.4s `scaleY(0.12)`). */
fun Modifier.najeAgentEyeBlink(active: Boolean = true): Modifier = composed {
    val sy = rememberNajeAgentBlinkScaleY(active = active)
    if (sy == 1f) this else graphicsLayer {
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
        scaleY = sy
    }
}

/**
 * G11-078: Exact 1:1 port of `NajeLivingCharacters.tsx:handleTap` (lines 75–98):
 * On tap (when [interactive] is true), stops propagation and triggers excited scale `[1, 1.24, 0.9, 1.08, 1]`
 * and rotate `[0, -8, 8, -3, 0]` over `0.55s` with cubic-bezier `(0.22, 1, 0.36, 1)` and `750ms` timeout.
 */
fun Modifier.najeLivingTapReaction(
    interactive: Boolean = true,
    onExcitedChange: ((Boolean) -> Unit)? = null,
): Modifier = composed {
    val still = reducedMotion() || LocalStill.current || !MotionClock.foreground
    var tapTick by remember { mutableIntStateOf(0) }
    var excited by remember { mutableStateOf(false) }
    val prog = remember { Animatable(0f) }
    val latestOnExcited by rememberUpdatedState(onExcitedChange)
    val latestStillTap by rememberUpdatedState(still)

    LaunchedEffect(tapTick) {
        if (tapTick == 0) return@LaunchedEffect
        excited = true
        latestOnExcited?.invoke(true)
        try {
            if (!latestStillTap) {
                launch {
                    prog.snapTo(0f)
                    prog.animateTo(1f, tween(550, easing = LivingEase))
                }
            }
            kotlinx.coroutines.delay(750L)
        } finally {
            excited = false
            prog.snapTo(0f)
            latestOnExcited?.invoke(false)
        }
    }

    fun sample(t: Float, values: FloatArray): Float {
        val seg = t.coerceIn(0f, 1f) * (values.size - 1)
        val i = seg.toInt().coerceAtMost(values.size - 2)
        val f = seg - i
        val e = 0.5f - 0.5f * cos(f * PI.toFloat())
        return values[i] + (values[i + 1] - values[i]) * e
    }

    val tapMod = if (interactive) {
        Modifier.pointerInput(Unit) {
            detectTapGestures(
                onTap = { tapTick++ },
            )
        }
    } else Modifier

    this.then(tapMod).graphicsLayer {
        if (excited && !still) {
            val ep = prog.value
            val s = sample(ep, floatArrayOf(1f, 1.24f, 0.9f, 1.08f, 1f))
            scaleX = s
            scaleY = s
            rotationZ = sample(ep, floatArrayOf(0f, -8f, 8f, -3f, 0f))
        }
    }
}

/** Header BotAvatar wrapper applying exact 2.6s [najeAgentGlide] motion, subtle [najeLivingGaze] while thinking, and interactive tap reaction. */
@Composable
fun NajeHeaderAgentMotion(
    thinking: Boolean,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    preview: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .najeAgentGlide(active = thinking && !preview)
            .najeLivingGaze(active = thinking && !preview, scale = 0.6f, preview = preview)
            .najeLivingTapReaction(interactive = interactive && !preview),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Header BotAvatar combining the mascot with exact `index.css` 2.6s [najeAgentGlide] motion,
 * 3.4s eye-blink cadence when thinking, and `NajeLivingCharacters.tsx:handleTap` reaction on tap
 * (standing rule: live work shows inside the header bot icon).
 */
@Composable
fun NajeHeaderBotAvatar(
    shape: Int,
    color: Color,
    size: androidx.compose.ui.unit.Dp = 28.dp,
    thinking: Boolean = false,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    NajeHeaderAgentMotion(thinking = thinking, interactive = interactive, modifier = modifier, preview = preview) {
        BotAvatar(
            shape = shape,
            color = color,
            size = size,
            state = if (thinking) "thinking" else "idle",
            animate = !preview,
        )
    }
}

/* ============================================================================
 * G11-033 & G11-034: Sheet & mark entry keyframes (naje-mark-in 160ms, naje-mark-land 220ms)
 * ============================================================================ */

/** Exact 1:1 port of `index.css` `@keyframes naje-mark-in` (lines 629–632): `160ms ease-out`, `scale(0.6) -> 1`, `opacity 0 -> 1`. */
fun Modifier.najeMarkIn(key: Any = Unit): Modifier = composed {
    val still = reducedMotion() || LocalStill.current
    val p = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key, still) {
        if (still) p.snapTo(1f)
        else {
            p.snapTo(0f)
            p.animateTo(1f, tween(durationMillis = 160, easing = CssEaseOut))
        }
    }
    graphicsLayer {
        val v = p.value.coerceIn(0f, 1f)
        alpha = v
        val s = 0.6f + 0.4f * v
        scaleX = s
        scaleY = s
    }
}

/**
 * Exact 1:1 port of `index.css` `@keyframes naje-mark-land` (lines 624–628):
 * `220ms ease-out` (or `320ms` via [najeEmptyMark] for `.naje-empty-mark`):
 * `0%` (ty -5dp, scale 0.7, alpha 0) → `65%` (ty +1dp, scale 1.05, alpha 1) → `100%` (ty 0, scale 1, alpha 1).
 */
fun Modifier.najeMarkLand(key: Any = Unit, durationMillis: Int = 220): Modifier = composed {
    val still = reducedMotion() || LocalStill.current
    val dur = durationMillis.coerceAtLeast(1)
    val mid = (dur * 0.65f).roundToInt().coerceIn(1, dur)
    val ty = remember(key) { Animatable(if (still) 0f else -5f) }
    val sc = remember(key) { Animatable(if (still) 1f else 0.7f) }
    val al = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key, still, dur) {
        if (still) {
            ty.snapTo(0f); sc.snapTo(1f); al.snapTo(1f)
        } else {
            kotlinx.coroutines.coroutineScope {
                launch {
                    ty.snapTo(-5f)
                    ty.animateTo(0f, keyframes {
                        this.durationMillis = dur
                        -5f at 0 using CssEaseOut
                        1f at mid using CssEaseOut
                        0f at dur
                    })
                }
                launch {
                    sc.snapTo(0.7f)
                    sc.animateTo(1f, keyframes {
                        this.durationMillis = dur
                        0.7f at 0 using CssEaseOut
                        1.05f at mid using CssEaseOut
                        1f at dur
                    })
                }
                launch {
                    al.snapTo(0f)
                    al.animateTo(1f, keyframes {
                        this.durationMillis = dur
                        0f at 0 using CssEaseOut
                        1f at mid using LinearEasing
                        1f at dur
                    })
                }
            }
        }
    }
    graphicsLayer {
        alpha = al.value.coerceIn(0f, 1f)
        translationY = ty.value.dp.toPx()
        scaleX = sc.value
        scaleY = sc.value
    }
}

/**
 * G11-086: Exact 1:1 port of `index.css` `.naje-empty-mark` (lines 612–614, 749):
 * `animation: naje-mark-land 320ms ease-out` (longer 320ms land for empty-state marks; `none` under reduced motion).
 */
fun Modifier.najeEmptyMark(key: Any = Unit): Modifier = najeMarkLand(key = key, durationMillis = 320)

/**
 * Exact 1:1 port of `index.css` `.naje-send-breath::before` (lines 558–571):
 * - `inset: -4px`, `border-radius: 16px`, `1px solid currentColor`
 * - `@keyframes naje-send-breath`: 0%/100% opacity 0, scale 0.88 → 50% opacity 0.38, scale 1.0, `2.8s ease-in-out infinite`
 */
fun Modifier.najeSendBreath(
    active: Boolean = true,
    color: Color? = null,
    radius: androidx.compose.ui.unit.Dp = 16.dp,
): Modifier = composed {
    val still = !active || reducedMotion() || LocalStill.current || !MotionClock.foreground
    if (still) return@composed this
    val ringColor = color ?: Ink
    val inf = rememberInfiniteTransition(label = "sendBreath")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = CssEaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathPhase",
    )
    this.drawWithContent {
        val insetPx = 4.dp.toPx()
        val scale = 0.88f + 0.12f * phase
        val alpha = 0.38f * phase
        if (alpha > 0.005f) {
            val fullW = size.width + insetPx * 2f
            val fullH = size.height + insetPx * 2f
            val w = fullW * scale
            val h = fullH * scale
            val left = (size.width - w) * 0.5f
            val top = (size.height - h) * 0.5f
            val r = min(radius.toPx() * scale, min(w, h) * 0.5f)
            drawRoundRect(
                color = ringColor.copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = androidx.compose.ui.geometry.Size(w, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        drawContent()
    }
}

/** Exact 1:1 port of `index.css` `.naje-send-mark` (lines 572–578): `scale 1 -> 0.84 -> 1`, `2.8s ease-in-out infinite`. */
fun Modifier.najeSendMark(active: Boolean = true): Modifier = composed {
    if (!active || reducedMotion() || LocalStill.current || !MotionClock.foreground) return@composed this
    val inf = rememberInfiniteTransition(label = "sendMark")
    val s by inf.animateFloat(
        initialValue = 1f,
        targetValue = 0.84f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = CssEaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "markScale",
    )
    graphicsLayer { scaleX = s; scaleY = s }
}

/* ============================================================================
 * G11-035: Send Ready Stroke-Dash Draw (.naje-send-ready svg + @keyframes naje-send-draw)
 * Standing rule: Send button is ALWAYS send (upward arrow, never stop).
 * ============================================================================ */

/**
 * Exact 1:1 state helper for `index.css` `.naje-send-ready svg` / `@keyframes naje-send-draw` (lines 579–586, 753–756):
 * `stroke-dasharray: 32; stroke-dashoffset: 32 -> 0; animation: naje-send-draw 420ms ease-out forwards`.
 * Returns the current stroke-dashoffset in 24×24 SVG units (`32f -> 0f`), or `0f` under reduced motion / preview.
 */
@Composable
fun rememberNajeSendDrawOffset(ready: Boolean, preview: Boolean = false): Float {
    val still = preview || reducedMotion() || LocalStill.current
    val dashOffset = remember { Animatable(if (!ready || still) 0f else 32f) }
    LaunchedEffect(ready, still) {
        if (!ready || still) {
            dashOffset.snapTo(0f)
        } else {
            dashOffset.snapTo(32f)
            dashOffset.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 420, easing = CssEaseOut),
            )
        }
    }
    return dashOffset.value
}

/**
 * G11-035: Upward Send arrow (`ArrowUp`, `strokeWidth = 2.5`) with exact `index.css` `.naje-send-ready svg`
 * stroke-dasharray/offset (`32 -> 0`, `420ms ease-out forwards`) draw-in animation when [ready] becomes true.
 * Standing rule: always renders Send (never Stop).
 */
@Composable
fun NajeSendReadyGlyph(
    ready: Boolean,
    color: Color = androidx.compose.material3.LocalContentColor.current,
    size: androidx.compose.ui.unit.Dp = 18.dp,
    strokeWidth: androidx.compose.ui.unit.Dp = 2.5.dp,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    val dashOffsetUnits = rememberNajeSendDrawOffset(ready = ready, preview = preview)
    val cd = if (Lang.en) "Send" else "إرسال"
    Canvas(modifier.size(size).semantics { contentDescription = cd }) {
        val u = this.size.minDimension / 24f
        val sw = strokeWidth.toPx() * (this.size.minDimension / 20.dp.toPx()).coerceIn(0.85f, 1.25f)
        val dashPx = 32f * u
        val offsetPx = dashOffsetUnits.coerceIn(0f, 32f) * u
        val effect = if (offsetPx > 0.01f) {
            androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                intervals = floatArrayOf(dashPx, dashPx),
                phase = -offsetPx,
            )
        } else null
        val style = Stroke(
            width = sw,
            cap = StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
            pathEffect = effect,
        )
        // Lucide ArrowUp (24×24): M12 19V5 and M5 12l7-7 7 7
        val shaft = androidx.compose.ui.graphics.Path().apply {
            moveTo(12f * u, 19f * u)
            lineTo(12f * u, 5f * u)
        }
        val chevron = androidx.compose.ui.graphics.Path().apply {
            moveTo(5f * u, 12f * u)
            lineTo(12f * u, 5f * u)
            lineTo(19f * u, 12f * u)
        }
        drawPath(shaft, color, style = style)
        drawPath(chevron, color, style = style)
    }
}

/** Icon swap in the composer: the call mark becomes send with a short firm scale and subtle 2.8s breathing ring when ready (`key == "go"`). */
@Composable fun PopSwap(key: Any, breatheWhenReady: Boolean = (key == "go"), content: @Composable () -> Unit) {
    val still = reducedMotion() || LocalStill.current
    val a = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (!seen || still) { seen = true; a.snapTo(1f); return@LaunchedEffect }
        a.snapTo(.76f)
        a.animateTo(1f, spring(dampingRatio = .58f, stiffness = 720f))
    }
    Box(
        Modifier
            .najeSendBreath(active = breatheWhenReady, radius = 16.dp)
            .graphicsLayer { scaleX = a.value; scaleY = a.value },
    ) { content() }
}

/* ============================================================================
 * G11-013 & G11-014: NajeLivingCharacters (NajeLivingCharacters.tsx 1:1 port)
 * - Variant INLINE / TIMELINE (22–36dp, 40×40 viewBox)
 * - Variant DUO (header thinking companion, 110×68 viewBox)
 * ============================================================================ */

enum class LivingCharacterVariant { INLINE, TIMELINE, DUO }

private val LivingEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val LivingTerracotta = Color(0xFFD96548)
private val LivingTerracottaDark = Color(0xFFB84F35)
private val LivingInkDark = Color(0xFF141413)
private val LivingPaperLight = Color(0xFFFAF9F5)

private val GazeDirections = listOf(
    Offset(0f, 0f),
    Offset(-1.4f, -0.6f),
    Offset(1.5f, -0.4f),
    Offset(0.8f, 0.8f),
    Offset(-1.1f, 0.5f),
    Offset(0f, -1.1f),
)

internal fun sampleLivingKeyframes(t: Float, values: FloatArray): Float {
    if (values.size <= 1) return values.firstOrNull() ?: 0f
    val seg = t.coerceIn(0f, 1f) * (values.size - 1)
    val i = seg.toInt().coerceAtMost(values.size - 2)
    val f = seg - i
    val eased = 0.5f - 0.5f * cos(f * PI.toFloat())
    return values[i] + (values[i + 1] - values[i]) * eased
}

/**
 * G11-094: Exact 1:1 port of `NajeLivingCharacters.tsx:useEffect blink` (lines 37–52):
 * Randomized `2200..5000ms` delay (`2200 + Math.random() * 2800`) followed by `140ms` closed eyes.
 */
@Composable
fun rememberNajeLivingBlink(active: Boolean = true, preview: Boolean = false): Boolean {
    val still = !active || preview || reducedMotion() || LocalStill.current || !MotionClock.foreground
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(still) {
        if (still) {
            isBlinking = false
            return@LaunchedEffect
        }
        val rng = java.util.Random()
        while (true) {
            kotlinx.coroutines.delay(2200L + rng.nextInt(2800).toLong())
            isBlinking = true
            kotlinx.coroutines.delay(140L)
            isBlinking = false
        }
    }
    return isBlinking
}

/**
 * G11-091: Exact 1:1 port of `NajeLivingCharacters.tsx:useEffect gaze` (lines 55–73):
 * Picks randomly from the 6 [GazeDirections] every `1800ms` while [isActive], transitioning over
 * `260ms` with cubic-bezier `(0.22, 1, 0.36, 1)`.
 */
@Composable
fun rememberNajeLivingGaze(isActive: Boolean = true, preview: Boolean = false): Offset {
    val still = !isActive || preview || reducedMotion() || LocalStill.current || !MotionClock.foreground
    var gazeTarget by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(still) {
        if (still) {
            gazeTarget = Offset.Zero
            return@LaunchedEffect
        }
        val rng = java.util.Random()
        while (true) {
            kotlinx.coroutines.delay(1800L)
            gazeTarget = GazeDirections[rng.nextInt(GazeDirections.size)]
        }
    }
    val gx by animateFloatAsState(gazeTarget.x, if (still) snap() else tween(260, easing = LivingEase), label = "livingGazeX")
    val gy by animateFloatAsState(gazeTarget.y, if (still) snap() else tween(260, easing = LivingEase), label = "livingGazeY")
    return Offset(gx, gy)
}

/** G11-091: Subtle `1800ms` living eye-gaze drift modifier for header thinking characters. */
fun Modifier.najeLivingGaze(
    active: Boolean = true,
    scale: Float = 1f,
    preview: Boolean = false,
): Modifier = composed {
    val gaze = rememberNajeLivingGaze(isActive = active, preview = preview)
    if (gaze == Offset.Zero) this else graphicsLayer {
        translationX = (gaze.x * scale).dp.toPx()
        translationY = (gaze.y * scale).dp.toPx()
    }
}

/**
 * Unified 1:1 port of `NajeLivingCharacters.tsx` supporting `INLINE`, `TIMELINE`, and `DUO` variants:
 * - Natural randomized blinking (`2200..5000ms`, `140ms` shut) + 3.4s `scaleY(0.12)` eye blink support
 * - Expressive 6-direction pupil gaze (`1800ms`, `260ms` cubic-bezier `(0.22, 1, 0.36, 1)`)
 * - Breathing squash-and-stretch (`y`, `scaleY [1, 0.96, 1.03, 1]`)
 * - Orbiting satellite thought cubes
 * - Interactive tap reaction: excited jump, smile, and warm terracotta sparkles
 */
@Composable
fun NajeLivingCharacters(
    variant: LivingCharacterVariant = LivingCharacterVariant.DUO,
    size: androidx.compose.ui.unit.Dp = if (variant == LivingCharacterVariant.TIMELINE) 22.dp else 36.dp,
    isActive: Boolean = true,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    when (variant) {
        LivingCharacterVariant.INLINE, LivingCharacterVariant.TIMELINE ->
            NajeLivingCharacterInline(
                variant = variant,
                size = if (variant == LivingCharacterVariant.TIMELINE) 22.dp else size,
                isActive = isActive,
                interactive = interactive,
                modifier = modifier,
            )
        LivingCharacterVariant.DUO ->
            NajeLivingCharacterDuoFull(
                size = size,
                isActive = isActive,
                interactive = interactive,
                modifier = modifier,
            )
    }
}

/** G11-013: `NajeLivingCharacters.tsx` `inline` & `timeline` variants (viewBox 40×40, 22–36dp). */
@Composable
fun NajeLivingCharacterInline(
    variant: LivingCharacterVariant = LivingCharacterVariant.INLINE,
    size: androidx.compose.ui.unit.Dp = if (variant == LivingCharacterVariant.TIMELINE) 22.dp else 36.dp,
    isActive: Boolean = true,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val still = reducedMotion() || LocalStill.current || !MotionClock.foreground
    val isBlinking = rememberNajeLivingBlink(active = !still)
    val gaze = rememberNajeLivingGaze(isActive = isActive && !still)
    val gazeX = gaze.x
    val gazeY = gaze.y
    var tapTick by remember { mutableIntStateOf(0) }
    var excited by remember { mutableStateOf(false) }

    val excitedProg = remember { Animatable(0f) }
    val latestStillInline by rememberUpdatedState(still)
    LaunchedEffect(tapTick) {
        if (tapTick == 0) return@LaunchedEffect
        excited = true
        try {
            if (!latestStillInline) {
                launch {
                    excitedProg.snapTo(0f)
                    excitedProg.animateTo(1f, tween(550, easing = LivingEase))
                }
            } else {
                excitedProg.snapTo(0f)
            }
            kotlinx.coroutines.delay(750L)
        } finally {
            excited = false
            excitedProg.snapTo(0f)
        }
    }

    // No infinite transitions while still, backgrounded, or inactive: static frames, no 60fps recomposition.
    val animInline = !still && isActive
    val breathTState: State<Float> = if (animInline) rememberInfiniteTransition(label = "livingInlineBreath")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "breathT")
    else remember { mutableFloatStateOf(0f) }
    val cubeTState: State<Float> = if (animInline) rememberInfiniteTransition(label = "livingInlineCube")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2100, easing = LinearEasing)), label = "cubeT")
    else remember { mutableFloatStateOf(0f) }
    val dotTState: State<Float> = if (animInline) rememberInfiniteTransition(label = "livingInlineDot")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "dotT")
    else remember { mutableFloatStateOf(0f) }
    val feetTState: State<Float> = if (animInline) rememberInfiniteTransition(label = "livingInlineFeet")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "feetT")
    else remember { mutableFloatStateOf(0f) }

    // Keyframe helpers matching Framer Motion arrays
    fun sampleKeyframes(t: Float, values: FloatArray): Float {
        if (values.size <= 1) return values.firstOrNull() ?: 0f
        val seg = t.coerceIn(0f, 1f) * (values.size - 1)
        val i = seg.toInt().coerceAtMost(values.size - 2)
        val f = seg - i
        val eased = 0.5f - 0.5f * cos(f * PI.toFloat())
        return values[i] + (values[i + 1] - values[i]) * eased
    }

    val isTimeline = variant == LivingCharacterVariant.TIMELINE
    val bodyColor = when {
        isTimeline -> LivingTerracotta
        dark -> LivingPaperLight
        else -> LivingInkDark
    }
    val feetColor = when {
        isTimeline -> LivingTerracottaDark
        dark -> LivingPaperLight
        else -> LivingInkDark
    }
    val eyeColor = when {
        isTimeline -> LivingPaperLight
        dark -> LivingInkDark
        else -> LivingPaperLight
    }
    val cd = if (Lang.en) "Naje is thinking" else "ناجي عم يفكّر"

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = cd }
            .then(
                if (interactive) Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { tapTick++ },
                    )
                } else Modifier,
            )
            .graphicsLayer {
                // Frame values are read here (draw phase), never during composition: no per-frame recomposition.
                val epIn = excitedProg.value
                val bT = breathTState.value
                val ex = excited && !still
                val sc = if (ex) sampleKeyframes(epIn, floatArrayOf(1f, 1.24f, 0.9f, 1.08f, 1f)) else 1f
                translationY = (if (!still && isActive && !ex) sampleKeyframes(bT, floatArrayOf(0f, -1.5f, 0f)) else 0f).dp.toPx()
                scaleX = sc
                scaleY = if (!still && isActive && !ex) sampleKeyframes(bT, floatArrayOf(1f, 0.96f, 1.03f, 1f)) else sc
                rotationZ = if (ex) sampleKeyframes(epIn, floatArrayOf(0f, -8f, 8f, -3f, 0f)) else 0f
            },
    ) {
        val k = this.size.minDimension / 40f
        drawContext.canvas.save()
        drawContext.transform.scale(k, k, Offset.Zero)

        // Floating thought satellite cube (x=30 y=5 w=5 h=5 rx=1.5)
        val cubeTv = cubeTState.value
        val cubeY = if (!still && isActive) sampleKeyframes(cubeTv, floatArrayOf(0f, -3.5f, 0f)) else 0f
        val cubeRot = if (!still && isActive) sampleKeyframes(cubeTv, floatArrayOf(0f, 18f, -10f, 0f)) else 0f
        val cubeAlpha = if (isActive) (if (still) 0.85f else sampleKeyframes(cubeTv, floatArrayOf(0.65f, 1f, 0.65f))) else 0.4f
        drawContext.canvas.save()
        drawContext.transform.rotate(cubeRot, Offset(32.5f, 7.5f + cubeY))
        drawRoundRect(
            color = LivingTerracotta.copy(alpha = cubeAlpha),
            topLeft = Offset(30f, 5f + cubeY),
            size = androidx.compose.ui.geometry.Size(5f, 5f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f, 1.5f),
        )
        drawContext.canvas.restore()

        // Secondary thought dot (cx=7 cy=9 r=2, delay 0.4s)
        val dotPhase = ((dotTState.value - 0.4f / 1.8f) % 1f + 1f) % 1f
        val dotY = if (!still && isActive) sampleKeyframes(dotPhase, floatArrayOf(0f, -2.5f, 0f)) else 0f
        val dotScale = if (!still && isActive) sampleKeyframes(dotPhase, floatArrayOf(0.9f, 1.2f, 0.9f)) else 1f
        val dotAlpha = if (isActive) 0.7f else 0.3f
        drawCircle(
            color = LivingTerracotta.copy(alpha = dotAlpha),
            radius = 2f * dotScale,
            center = Offset(7f, 9f + dotY),
        )

        // Main living character body (9..31 × 8..32, top radius 7, bottom radius 6)
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(9f, 8f),
            size = androidx.compose.ui.geometry.Size(22f, 24f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.5f, 6.5f),
        )

        // Little playful alternating feet
        val feetTv = feetTState.value
        val leftFootY = if (!still && isActive) sampleKeyframes(feetTv, floatArrayOf(0f, -1.5f, 0f)) else 0f
        val rightFootY = if (!still && isActive) sampleKeyframes(feetTv, floatArrayOf(-1.5f, 0f, -1.5f)) else 0f
        drawRoundRect(feetColor, Offset(13.5f, 31f + leftFootY), androidx.compose.ui.geometry.Size(4f, 4.5f), androidx.compose.ui.geometry.CornerRadius(2f, 2f))
        drawRoundRect(feetColor, Offset(22.5f, 31f + rightFootY), androidx.compose.ui.geometry.Size(4f, 4.5f), androidx.compose.ui.geometry.CornerRadius(2f, 2f))

        // Expressive eyes with gaze translation & blinking
        drawContext.canvas.save()
        drawContext.transform.translate(gazeX, gazeY)
        if (isBlinking) {
            drawRoundRect(eyeColor, Offset(13.5f, 18.5f), androidx.compose.ui.geometry.Size(4.5f, 1.4f), androidx.compose.ui.geometry.CornerRadius(0.7f, 0.7f))
            drawRoundRect(eyeColor, Offset(22f, 18.5f), androidx.compose.ui.geometry.Size(4.5f, 1.4f), androidx.compose.ui.geometry.CornerRadius(0.7f, 0.7f))
        } else {
            drawRoundRect(eyeColor, Offset(14f, 16.5f), androidx.compose.ui.geometry.Size(3.6f, 4.8f), androidx.compose.ui.geometry.CornerRadius(1.8f, 1.8f))
            drawRoundRect(eyeColor, Offset(22.4f, 16.5f), androidx.compose.ui.geometry.Size(3.6f, 4.8f), androidx.compose.ui.geometry.CornerRadius(1.8f, 1.8f))
        }
        drawContext.canvas.restore()

        drawContext.canvas.restore()
    }
}

/** G11-014: Full 1:1 `NajeLivingCharacters.tsx` `duo` variant (110×68 viewBox, interactive header thinking companion). */
@Composable
private fun NajeLivingCharacterDuoFull(
    size: androidx.compose.ui.unit.Dp = 36.dp,
    isActive: Boolean = true,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val still = reducedMotion() || LocalStill.current || !MotionClock.foreground
    val isBlinking = rememberNajeLivingBlink(active = !still)
    val gaze = rememberNajeLivingGaze(isActive = isActive && !still)
    val gazeX = gaze.x
    val gazeY = gaze.y
    var tapTick by remember { mutableIntStateOf(0) }
    var excited by remember { mutableStateOf(false) }

    val leftExcitedProg = remember { Animatable(0f) }
    val rightExcitedProg = remember { Animatable(0f) }
    val latestStillDuo by rememberUpdatedState(still)
    LaunchedEffect(tapTick) {
        if (tapTick == 0) return@LaunchedEffect
        excited = true
        try {
            if (!latestStillDuo) {
                launch {
                    leftExcitedProg.snapTo(0f)
                    leftExcitedProg.animateTo(1f, tween(500, easing = LivingEase))
                }
                launch {
                    rightExcitedProg.snapTo(0f)
                    rightExcitedProg.animateTo(1f, tween(550, delayMillis = 50, easing = LivingEase))
                }
            } else {
                leftExcitedProg.snapTo(0f)
                rightExcitedProg.snapTo(0f)
            }
            kotlinx.coroutines.delay(750L)
        } finally {
            excited = false
            leftExcitedProg.snapTo(0f)
            rightExcitedProg.snapTo(0f)
        }
    }

    // No infinite transitions while still, backgrounded, or inactive: static frames, no per-frame recomposition.
    val animDuo = !still && isActive
    val leftTState: State<Float> = if (animDuo) rememberInfiniteTransition(label = "livingDuoLeft")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "leftT")
    else remember { mutableFloatStateOf(0f) }
    val rightTState: State<Float> = if (animDuo) rememberInfiniteTransition(label = "livingDuoRight")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2100, easing = LinearEasing)), label = "rightT")
    else remember { mutableFloatStateOf(0f) }
    val cube1TState: State<Float> = if (animDuo) rememberInfiniteTransition(label = "livingDuoCube1")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "cube1T")
    else remember { mutableFloatStateOf(0f) }
    val cube2TState: State<Float> = if (animDuo) rememberInfiniteTransition(label = "livingDuoCube2")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "cube2T")
    else remember { mutableFloatStateOf(0f) }
    val duoDotTState: State<Float> = if (animDuo) rememberInfiniteTransition(label = "livingDuoDot")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1900, easing = LinearEasing)), label = "dotT")
    else remember { mutableFloatStateOf(0f) }
    val antTState: State<Float> = if (animDuo) rememberInfiniteTransition(label = "livingDuoAnt")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "antT")
    else remember { mutableFloatStateOf(0f) }

    fun sample(t: Float, values: FloatArray): Float = sampleLivingKeyframes(t, values)

    val mainBody = if (dark) LivingPaperLight else LivingInkDark
    val mainEyes = if (dark) LivingInkDark else LivingPaperLight
    val shadowCol = if (dark) Color.White.copy(alpha = 0.10f) else Color(0xFF18181B).copy(alpha = 0.08f)
    val cubeSecondary = if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA)
    val cd = if (Lang.en) "Tap to interact with Naje" else "اضغط تتفاعل مع ناجي"

    Canvas(
        modifier = modifier
            .size(width = size * 1.65f, height = size)
            .semantics { contentDescription = cd }
            .then(
                if (interactive) Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { tapTick++ },
                    )
                } else Modifier,
            ),
    ) {
        val sx = this.size.width / 110f
        val sy = this.size.height / 68f
        val epLeft = leftExcitedProg.value
        val epRight = rightExcitedProg.value

        drawContext.canvas.save()
        drawContext.transform.scale(sx, sy, Offset.Zero)

        // Subtle ground shadow (cx=55 cy=63 rx=38 ry=3)
        drawOval(shadowCol, Offset(17f, 60f), androidx.compose.ui.geometry.Size(76f, 6f))

        // 1) Satellite thought cube #1 (x=48 y=7 w=7 h=7 rx=2)
        val cube1Tv = cube1TState.value
        val c1Y = if (!still) sample(cube1Tv, floatArrayOf(0f, -5f, 0f)) else 0f
        val c1Rot = if (!still) sample(cube1Tv, floatArrayOf(0f, 15f, -12f, 0f)) else 0f
        val c1Scale = if (!still) {
            if (excited) sample(cube1Tv, floatArrayOf(1f, 1.35f, 1f)) else sample(cube1Tv, floatArrayOf(1f, 1.08f, 1f))
        } else 1f
        drawContext.canvas.save()
        drawContext.transform.translate(51.5f, 10.5f + c1Y)
        drawContext.transform.rotate(c1Rot, Offset.Zero)
        drawContext.transform.scale(c1Scale, c1Scale, Offset.Zero)
        drawRoundRect(LivingTerracotta, Offset(-3.5f, -3.5f), androidx.compose.ui.geometry.Size(7f, 7f), androidx.compose.ui.geometry.CornerRadius(2f, 2f))
        drawContext.canvas.restore()

        // 2) Satellite thought cube #2 (x=60 y=14 w=4.5 h=4.5 rx=1.2, delay 0.35s)
        val c2Phase = ((cube2TState.value - 0.35f / 2.0f) % 1f + 1f) % 1f
        val c2Y = if (!still) sample(c2Phase, floatArrayOf(0f, -3.5f, 0f)) else 0f
        val c2Rot = if (!still) sample(c2Phase, floatArrayOf(0f, -20f, 10f, 0f)) else 0f
        drawContext.canvas.save()
        drawContext.transform.translate(62.25f, 16.25f + c2Y)
        drawContext.transform.rotate(c2Rot, Offset.Zero)
        drawRoundRect(cubeSecondary, Offset(-2.25f, -2.25f), androidx.compose.ui.geometry.Size(4.5f, 4.5f), androidx.compose.ui.geometry.CornerRadius(1.2f, 1.2f))
        drawContext.canvas.restore()

        // 3) Satellite thought dot (cx=41 cy=15 r=2.5, delay 0.7s)
        val dPhase = ((duoDotTState.value - 0.7f / 1.9f) % 1f + 1f) % 1f
        val dY = if (!still) sample(dPhase, floatArrayOf(0f, -4f, 0f)) else 0f
        val dAlpha = if (!still) sample(dPhase, floatArrayOf(0.5f, 1f, 0.5f)) else 0.75f
        drawCircle(LivingTerracotta.copy(alpha = 0.75f * dAlpha), 2.5f, Offset(41f, 15f + dY))

        // ── Left Character: Tall Architectural Robot-Blob (2.6s glide) ──
        val leftY = when {
            still -> 0f
            excited -> sample(epLeft, floatArrayOf(0f, -9f, 0f))
            isActive -> sample(leftTState.value, floatArrayOf(0f, -2.5f, 0f))
            else -> 0f
        }
        val leftRot = when {
            still -> 0f
            excited -> sample(epLeft, floatArrayOf(0f, -6f, 4f, 0f))
            isActive -> sample(leftTState.value, floatArrayOf(0f, -1.2f, 0.8f, 0f))
            else -> 0f
        }
        val antScale = if (!still && isActive) sample(antTState.value, floatArrayOf(1f, 1.3f, 1f)) else 1f

        drawContext.canvas.save()
        drawContext.transform.translate(28f, 38f + leftY)
        drawContext.transform.rotate(leftRot, Offset.Zero)
        drawContext.transform.translate(-28f, -38f)

        drawLine(mainBody, Offset(28f, 14f), Offset(28f, 20f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawCircle(LivingTerracotta, 2.5f * antScale, Offset(28f, 12.5f))
        drawRoundRect(mainBody, Offset(13f, 19f), androidx.compose.ui.geometry.Size(30f, 36f), androidx.compose.ui.geometry.CornerRadius(10f, 10f))

        // Left eyes (randomized 2.2-5s blink + gaze, matching NajeLivingCharacters.tsx lines 369-407)
        drawContext.canvas.save()
        drawContext.transform.translate(gazeX * 1.1f, gazeY)
        if (isBlinking) {
            drawRoundRect(mainEyes, Offset(19f, 31f), androidx.compose.ui.geometry.Size(5f, 1.6f), androidx.compose.ui.geometry.CornerRadius(0.8f, 0.8f))
            drawRoundRect(mainEyes, Offset(30f, 31f), androidx.compose.ui.geometry.Size(5f, 1.6f), androidx.compose.ui.geometry.CornerRadius(0.8f, 0.8f))
        } else {
            drawRoundRect(mainEyes, Offset(19.5f, 28.5f), androidx.compose.ui.geometry.Size(4.2f, 6f), androidx.compose.ui.geometry.CornerRadius(2.1f, 2.1f))
            drawRoundRect(mainEyes, Offset(30.5f, 28.5f), androidx.compose.ui.geometry.Size(4.2f, 6f), androidx.compose.ui.geometry.CornerRadius(2.1f, 2.1f))
        }
        drawContext.canvas.restore()

        if (excited) {
            val smile = androidx.compose.ui.graphics.Path().apply {
                moveTo(24f, 40f)
                cubicTo(25.5f, 42f, 30.5f, 42f, 32f, 40f)
            }
            drawPath(smile, LivingTerracotta, style = Stroke(width = 2f, cap = StrokeCap.Round))
        }
        drawRoundRect(mainBody, Offset(19f, 54f), androidx.compose.ui.geometry.Size(5f, 6f), androidx.compose.ui.geometry.CornerRadius(2.5f, 2.5f))
        drawRoundRect(mainBody, Offset(31f, 54f), androidx.compose.ui.geometry.Size(5f, 6f), androidx.compose.ui.geometry.CornerRadius(2.5f, 2.5f))
        drawContext.canvas.restore()

        // ── Right Character: Warm Terracotta Companion Blob (2.1s squash, delay 0.3s) ──
        val rPhase = ((rightTState.value - 0.3f / 2.1f) % 1f + 1f) % 1f
        val rightY = when {
            still -> 0f
            excited -> sample(epRight, floatArrayOf(0f, -12f, 0f))
            isActive -> sample(rPhase, floatArrayOf(0f, -3.2f, 0f))
            else -> 0f
        }
        val rightScaleX = if (!still && excited) sample(epRight, floatArrayOf(1f, 1.12f, 0.92f, 1f)) else 1f
        val rightScaleY = when {
            still -> 1f
            excited -> sample(epRight, floatArrayOf(1f, 0.88f, 1.1f, 1f))
            isActive -> sample(rPhase, floatArrayOf(1f, 0.96f, 1.03f, 1f))
            else -> 1f
        }

        drawContext.canvas.save()
        drawContext.transform.translate(79.5f, 54f + rightY)
        drawContext.transform.scale(rightScaleX, rightScaleY, Offset.Zero)
        drawContext.transform.translate(-79.5f, -54f)

        drawRoundRect(LivingTerracotta, Offset(64f, 26f), androidx.compose.ui.geometry.Size(31f, 29f), androidx.compose.ui.geometry.CornerRadius(13f, 13f))

        // Companion eyes (counter-gaze toward partner + randomized 2.2-5s blink, matching NajeLivingCharacters.tsx lines 474-498)
        drawContext.canvas.save()
        drawContext.transform.translate(-gazeX, gazeY)
        if (isBlinking) {
            drawRoundRect(LivingPaperLight, Offset(71.5f, 37.5f), androidx.compose.ui.geometry.Size(4.5f, 1.5f), androidx.compose.ui.geometry.CornerRadius(0.75f, 0.75f))
            drawRoundRect(LivingPaperLight, Offset(81.5f, 37.5f), androidx.compose.ui.geometry.Size(4.5f, 1.5f), androidx.compose.ui.geometry.CornerRadius(0.75f, 0.75f))
        } else {
            drawCircle(LivingPaperLight, radius = 2.5f, center = Offset(73.8f, 37.5f))
            drawCircle(LivingPaperLight, radius = 2.5f, center = Offset(83.8f, 37.5f))
        }
        drawContext.canvas.restore()

        drawRoundRect(LivingTerracottaDark, Offset(71f, 54f), androidx.compose.ui.geometry.Size(4.8f, 5.5f), androidx.compose.ui.geometry.CornerRadius(2.4f, 2.4f))
        drawRoundRect(LivingTerracottaDark, Offset(83f, 54f), androidx.compose.ui.geometry.Size(4.8f, 5.5f), androidx.compose.ui.geometry.CornerRadius(2.4f, 2.4f))
        drawContext.canvas.restore()

        // Tap sparkle burst when excited
        if (excited && !still) {
            val spAlpha = sin(epRight * PI.toFloat()).coerceIn(0f, 1f)
            val spScale = 0.6f + 0.6f * epRight
            fun drawSparkle(cx: Float, cy: Float, r: Float, col: Color) {
                val rr = r * spScale
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy - rr); lineTo(cx + rr * 0.3f, cy - rr * 0.3f); lineTo(cx + rr, cy)
                    lineTo(cx + rr * 0.3f, cy + rr * 0.3f); lineTo(cx, cy + rr); lineTo(cx - rr * 0.3f, cy + rr * 0.3f)
                    lineTo(cx - rr, cy); lineTo(cx - rr * 0.3f, cy - rr * 0.3f); close()
                }
                drawPath(p, col.copy(alpha = spAlpha))
            }
            drawSparkle(9f, 16f, 4.2f, LivingTerracotta)
            drawSparkle(99f, 20f, 3.8f, Color(0xFFF59E0B))
            drawSparkle(55f, 4f, 3.2f, LivingTerracotta)
        }

        drawContext.canvas.restore()
    }
}

/* ============================================================================
 * G11-019: Fluid Wave Chat Frame (.smoke-chat-frame + SmokeChatWrapper.tsx)
 * ============================================================================ */

enum class FluidWaveIntensity(val factor: Float) {
    SUBTLE(0.7f),
    NORMAL(1.0f),
    HIGH(1.3f),
}

enum class FluidFrameVariant { CARD, DOCK }

private val FluidFastCurve = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * Exact 1:1 port of `.smoke-chat-frame` (`index.css` lines 1015–1112) and `SmokeChatWrapper.tsx`:
 * - Clipped strictly inside boundaries (`24.dp` / `1.5rem` for `CARD`, `0.dp` for `DOCK`)
 * - Layered waves matching exact timings:
 *   - Front wave left: `10s` linear idle / `2.4s` cubic-bezier(0.25,0.1,0.25,1) active
 *   - Counter-wave right: `12s` linear idle / `2.8s` cubic-bezier(0.25,0.1,0.25,1) active
 *   - Liquid crest shimmer: `7s` linear idle / `1.8s` cubic-bezier(0.25,0.1,0.25,1) active
 *   - Surge glow pulse: `1.4s` ease-in-out infinite (`opacity 0.35->0.85`, `scale 0.98->1.05`)
 */
@Composable
fun FluidWaveCanvas(
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    intensity: FluidWaveIntensity = FluidWaveIntensity.NORMAL,
    variant: FluidFrameVariant = FluidFrameVariant.CARD,
    color1: Color = Color(0xFF6366F1),
    color2: Color = Color(0xFF8B5CF6),
) {
    val still = reducedMotion() || LocalStill.current || !MotionClock.foreground
    val energy by animateFloatAsState(
        targetValue = if (isActive) intensity.factor else 0f,
        animationSpec = if (still) snap() else tween(420, easing = FastOutSlowInEasing),
        label = "fluidEnergy",
    )

    // No infinite transitions while still/backgrounded: fixed representative frames, no per-frame recomposition.
    val tau = (2.0 * PI).toFloat()
    val primarySlowS: State<Float> = if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "fluidWavePSlow")
        .animateFloat(0f, tau, infiniteRepeatable(tween(10_000, easing = LinearEasing)), label = "pSlow")
    val primaryFastS: State<Float> = if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "fluidWavePFast")
        .animateFloat(0f, tau, infiniteRepeatable(tween(2_400, easing = FluidFastCurve)), label = "pFast")
    val counterSlowS: State<Float> = if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "fluidWaveCSlow")
        .animateFloat(0f, tau, infiniteRepeatable(tween(12_000, easing = LinearEasing)), label = "cSlow")
    val counterFastS: State<Float> = if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "fluidWaveCFast")
        .animateFloat(0f, tau, infiniteRepeatable(tween(2_800, easing = FluidFastCurve)), label = "cFast")
    val crestSlowS: State<Float> = if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "fluidWaveCrSlow")
        .animateFloat(0f, tau, infiniteRepeatable(tween(7_000, easing = LinearEasing)), label = "crSlow")
    val crestFastS: State<Float> = if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "fluidWaveCrFast")
        .animateFloat(0f, tau, infiniteRepeatable(tween(1_800, easing = FluidFastCurve)), label = "crFast")
    val surgePulseS: State<Float> = if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "fluidWaveSurge")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = CssEaseInOut), RepeatMode.Reverse), label = "surge")

    val isDock = variant == FluidFrameVariant.DOCK
    val dark = IsDark

    Canvas(modifier.clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        if (dark) {
            drawRect(if (isDock) Color.Black else Color(0xFF212121))
            return@Canvas
        }

        // Frame values are read here (draw phase), never during composition: no per-frame recomposition.
        val pPhase = if (still) 0.9f else if (isActive) primaryFastS.value else primarySlowS.value
        val cPhase = if (still) 1.7f else if (isActive) counterFastS.value else counterSlowS.value
        val crPhase = if (still) 0.5f else if (isActive) crestFastS.value else crestSlowS.value
        val surge = surgePulseS.value
        val pulseAlpha = if (still) 0.55f else 0.35f + 0.50f * surge
        val pulseScale = if (still) 1f else 0.98f + 0.07f * surge

        // 1. Internal Ambient Glow Layer
        val glowRadius = max(w * 0.65f, 300.dp.toPx()) * pulseScale
        drawRect(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                0f to color1.copy(alpha = ((0.12f + energy * 0.16f) * (0.65f + 0.35f * pulseAlpha)).coerceIn(0f, 1f)),
                0.5f to color2.copy(alpha = ((0.06f + energy * 0.10f) * (0.65f + 0.35f * pulseAlpha)).coerceIn(0f, 1f)),
                1f to Color.Transparent,
                center = Offset(w * 0.5f, h + 10.dp.toPx()),
                radius = glowRadius,
            ),
        )

        val baseHeight = if (isDock) min(h * 0.52f, 76.dp.toPx()) else min(h * 0.45f, 68.dp.toPx())
        val surgeLift = energy * (if (isDock) 24.dp.toPx() else 22.dp.toPx())
        val baseY = h - baseHeight + 10.dp.toPx() - surgeLift

        // 2. Deep Harmonic Counter-Wave (moving right: 12s idle / 2.8s active)
        run {
            val amp2 = (7f + energy * 15f).dp.toPx()
            val freq2 = (2f * PI.toFloat()) / max(w * (if (isDock) 0.65f else 0.85f), 240.dp.toPx())
            val path2 = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                lineTo(0f, baseY)
                val step = max(w / 28f, 8f)
                var x = 0f
                while (x <= w + step) {
                    val cx = x.coerceAtMost(w)
                    val y = baseY + 6.dp.toPx() +
                        sin(cx * freq2 - cPhase) * amp2 +
                        cos(cx * freq2 * 0.5f + pPhase * 0.6f) * (amp2 * 0.35f)
                    lineTo(cx, y)
                    x += step
                }
                lineTo(w, h)
                close()
            }
            drawPath(
                path = path2,
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to color2.copy(alpha = (0.18f + energy * 0.20f).coerceIn(0f, 1f)),
                    0.55f to color2.copy(alpha = (0.08f + energy * 0.09f).coerceIn(0f, 1f)),
                    1f to color2.copy(alpha = 0.01f),
                    startY = (baseY - amp2).coerceAtLeast(0f),
                    endY = h,
                ),
            )
        }

        // 3. Primary Luminous Wave (moving left: 10s idle / 2.4s active) + 4. Shimmering Crest Line (7s / 1.8s)
        run {
            val amp1 = (10f + energy * 18f).dp.toPx()
            val freq1 = (2f * PI.toFloat()) / max(w * (if (isDock) 0.55f else 0.72f), 200.dp.toPx())
            val step = max(w / 32f, 6f)
            val fillPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                lineTo(0f, baseY)
            }
            val crestPath = androidx.compose.ui.graphics.Path()
            var x = 0f
            var first = true
            while (x <= w + step) {
                val cx = x.coerceAtMost(w)
                val ripple = if (energy > 0.08f) sin(cx * 0.042f + crPhase * 2.4f) * (3.5f * energy).dp.toPx() else 0f
                val y = baseY +
                    sin(cx * freq1 + pPhase) * amp1 +
                    sin(cx * freq1 * 1.7f - crPhase * 0.8f) * (amp1 * 0.28f) +
                    ripple
                fillPath.lineTo(cx, y)
                if (first) { crestPath.moveTo(cx, y); first = false } else crestPath.lineTo(cx, y)
                x += step
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to color1.copy(alpha = (0.28f + energy * 0.28f).coerceIn(0f, 1f)),
                    0.4f to color1.copy(alpha = (0.14f + energy * 0.14f).coerceIn(0f, 1f)),
                    1f to color1.copy(alpha = 0.02f),
                    startY = (baseY - amp1).coerceAtLeast(0f),
                    endY = h,
                ),
            )

            drawPath(
                path = crestPath,
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    0f to color1.copy(alpha = (0.35f + energy * 0.45f).coerceIn(0f, 1f)),
                    0.5f to color2.copy(alpha = (0.65f + energy * 0.35f).coerceIn(0f, 1f)),
                    1f to color1.copy(alpha = (0.35f + energy * 0.45f).coerceIn(0f, 1f)),
                ),
                style = Stroke(width = (1.3f + energy * 1.1f).dp.toPx(), cap = StrokeCap.Round),
            )
        }

        // 5. Internal Ambient Luminous Edge Reflection when energized
        if (energy > 0.12f) {
            val edgeH = 20.dp.toPx()
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to color1.copy(alpha = (0.20f * energy).coerceIn(0f, 1f)),
                    startY = (h - edgeH).coerceAtLeast(0f),
                    endY = h,
                ),
                topLeft = Offset(0f, (h - edgeH).coerceAtLeast(0f)),
                size = androidx.compose.ui.geometry.Size(w, edgeH),
            )
        }
    }
}

/**
 * G11-090: Exact 1:1 port of `index.css` `.fluid-surge-pulse` / `@keyframes fluidWavePulseSurge` (lines 1033–1042, 1109–1112):
 * `1.4s ease-in-out infinite`, `0%/100%`: `opacity 0.35, scale 0.98` → `50%`: `opacity 0.85, scale 1.05`.
 */
fun Modifier.fluidSurgePulse(active: Boolean = true): Modifier = composed {
    if (!active || IsDark || reducedMotion() || LocalStill.current || !MotionClock.foreground) return@composed this
    val inf = rememberInfiniteTransition(label = "fluidSurgePulse")
    val p by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = CssEaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "surgePulsePhase",
    )
    graphicsLayer {
        alpha = 0.35f + 0.50f * p
        val s = 0.98f + 0.07f * p
        scaleX = s
        scaleY = s
    }
}

/**
 * Container matching `SmokeChatWrapper.tsx` + `.smoke-chat-frame` (`1.5rem` = `24.dp` rounded clip for cards,
 * full-bleed clip for docks) with optional `.naje-reply-glass` integration and `.fluid-surge-pulse` glow layer.
 */
@Composable
fun FluidWaveChatFrame(
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    intensity: FluidWaveIntensity = FluidWaveIntensity.NORMAL,
    variant: FluidFrameVariant = FluidFrameVariant.CARD,
    color1: Color = Color(0xFF6366F1),
    color2: Color = Color(0xFF8B5CF6),
    applyReplyGlass: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = IsDark
    val clipMod = if (variant == FluidFrameVariant.CARD) {
        if (applyReplyGlass) Modifier.najeReplyGlass(radius = 24.dp) else Modifier.clip(RoundedCornerShape(24.dp))
    } else {
        Modifier.clip(androidx.compose.ui.graphics.RectangleShape)
    }
    Box(modifier = modifier.then(clipMod)) {
        if (isActive && !dark) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .fluidSurgePulse(active = true)
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            0f to color1.copy(alpha = (0.14f * intensity.factor).coerceIn(0f, 0.35f)),
                            0.65f to color2.copy(alpha = (0.07f * intensity.factor).coerceIn(0f, 0.2f)),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }
        FluidWaveCanvas(
            modifier = Modifier.matchParentSize(),
            isActive = isActive,
            intensity = intensity,
            variant = variant,
            color1 = color1,
            color2 = color2,
        )
        content()
    }
}

/** Modifier convenience to attach fluid wave timing animation + `.fluid-surge-pulse` behind any clipped reply glass card. */
fun Modifier.najeFluidWaveBackground(
    isActive: Boolean = false,
    intensity: FluidWaveIntensity = FluidWaveIntensity.NORMAL,
    color1: Color = Color(0xFF6366F1),
    color2: Color = Color(0xFF8B5CF6),
    radius: androidx.compose.ui.unit.Dp = 24.dp,
): Modifier = composed {
    if (IsDark) return@composed this
    val still = reducedMotion() || LocalStill.current || !MotionClock.foreground
    // No infinite transitions while still/backgrounded: fixed representative frames instead.
    val tauBg = (2.0 * PI).toFloat()
    val energyS: State<Float> = if (still) remember(isActive, intensity) { mutableFloatStateOf(if (isActive) intensity.factor else 0f) } else {
        val e by animateFloatAsState(
            targetValue = if (isActive) intensity.factor else 0f,
            animationSpec = tween(420, easing = FastOutSlowInEasing),
            label = "fluidBgEnergy",
        )
        rememberUpdatedState(e)
    }
    val pPhaseS: State<Float> = if (still) remember { mutableFloatStateOf(0.9f) } else rememberInfiniteTransition(label = "fluidBgP")
        .animateFloat(0f, tauBg, infiniteRepeatable(tween(if (isActive) 2_400 else 10_000, easing = if (isActive) FluidFastCurve else LinearEasing)), label = "bgP")
    val cPhaseS: State<Float> = if (still) remember { mutableFloatStateOf(1.7f) } else rememberInfiniteTransition(label = "fluidBgC")
        .animateFloat(0f, tauBg, infiniteRepeatable(tween(if (isActive) 2_800 else 12_000, easing = if (isActive) FluidFastCurve else LinearEasing)), label = "bgC")
    val surgeS: State<Float> = if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "fluidBgSurge")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = CssEaseInOut), RepeatMode.Reverse), label = "bgSurge")

    clip(RoundedCornerShape(radius)).drawWithContent {
        // Frame values are read here (draw phase), never during composition: no per-frame recomposition.
        val energy = energyS.value
        val w = size.width; val h = size.height
        if (w > 0f && h > 0f) {
            if (isActive) {
                val surge = surgeS.value
                val pulseAlpha = if (still) 0.55f else 0.35f + 0.50f * surge
                val pulseScale = if (still) 1f else 0.98f + 0.07f * surge
                val glowR = max(w * 0.65f, 240.dp.toPx()) * pulseScale
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        0f to color1.copy(alpha = ((0.12f + energy * 0.14f) * pulseAlpha).coerceIn(0f, 1f)),
                        0.55f to color2.copy(alpha = ((0.06f + energy * 0.08f) * pulseAlpha).coerceIn(0f, 1f)),
                        1f to Color.Transparent,
                        center = Offset(w * 0.5f, h + 10.dp.toPx()),
                        radius = glowR,
                    ),
                )
            }
            val baseY = h - min(h * 0.45f, 68.dp.toPx()) + 10.dp.toPx() - energy * 22.dp.toPx()
            val amp1 = (10f + energy * 18f).dp.toPx()
            val freq1 = (2f * PI.toFloat()) / max(w * 0.72f, 200.dp.toPx())
            val p1 = pPhaseS.value
            val c1 = cPhaseS.value
            val wave = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h); lineTo(0f, baseY)
                val step = max(w / 24f, 8f)
                var x = 0f
                while (x <= w + step) {
                    val cx = x.coerceAtMost(w)
                    val y = baseY + sin(cx * freq1 + p1) * amp1 + cos(cx * freq1 * 0.5f - c1) * (amp1 * 0.3f)
                    lineTo(cx, y); x += step
                }
                lineTo(w, h); close()
            }
            drawPath(
                path = wave,
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to color1.copy(alpha = (0.24f + energy * 0.24f).coerceIn(0f, 1f)),
                    0.5f to color2.copy(alpha = (0.10f + energy * 0.12f).coerceIn(0f, 1f)),
                    1f to Color.Transparent,
                    startY = (baseY - amp1).coerceAtLeast(0f),
                    endY = h,
                ),
            )
        }
        drawContent()
    }
}
