package com.qelva.naje

import androidx.compose.ui.semantics.clearAndSetSemantics

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.filled.Folder as FFolder
import androidx.compose.material.icons.filled.GridView as FGridView
import androidx.compose.material.icons.filled.Toll as FToll
import androidx.compose.material.icons.filled.EditNote as FEditNote
import androidx.compose.material.icons.filled.Notifications as FNotifications
import kotlin.math.cos
import kotlin.math.sin

/*
 * Naje glyph motion. Everything here is drawn by hand (no stock animated icons):
 * the send arrow folds into a stop square, checks write themselves like a pen stroke,
 * drawer icons fill with ink when chosen, and the chosen tab gets one soft accent breath.
 * Durations stay in the 150–300ms band and every effect collapses to its end state when the
 * system "Remove animations" switch is on (or in still previews).
 */

/** True when motion should be skipped: still previews, or animator duration scale set to 0. */
@Composable fun reducedMotion(): Boolean {
    if (LocalStill.current) return true
    if (Prefs.reduceMotionOn) return true
    val ctx = LocalContext.current
    return remember(Prefs.reduceMotionOn) { Prefs.reduceMotionOn || runCatching { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
}

@Composable private fun motion(target: Float, ms: Int, label: String, spec: AnimationSpec<Float>? = null): Float {
    val reduce = reducedMotion()
    return animateFloatAsState(target, if (reduce) snap() else spec ?: tween(ms, easing = FastOutSlowInEasing), label = label).value
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/* ---------- send ↔ stop ---------- */

/** One frame of the send→stop morph. p=0 is an upward arrow, p=1 a soft stop square. */
fun DrawScope.sendStopFrame(p: Float, color: Color) {
    val u = size.minDimension / 20f; val c = center; val sw = 2.1f * u
    // shaft widens and shortens into the square
    val w = lerp(sw, 10f * u, p); val h = lerp(13f * u, 10f * u, p)
    val cy = c.y + lerp(1.2f * u, 0f, p)
    drawRoundRect(color, Offset(c.x - w / 2, cy - h / 2), Size(w, h), CornerRadius(lerp(sw / 2, 2.6f * u, p)))
    // chevron arms flatten onto the square's top edge and dissolve into it
    val a = (1f - p * 1.4f).coerceIn(0f, 1f); if (a <= 0f) return
    val tip = Offset(c.x, cy - h / 2 + sw / 2); val th = Math.toRadians(lerp(45f, 0f, p).toDouble()); val len = lerp(6.4f * u, 4.6f * u, p)
    listOf(-1f, 1f).forEach { s -> drawLine(color.copy(alpha = color.alpha * a), tip, Offset(tip.x + s * len * cos(th).toFloat(), tip.y + len * sin(th).toFloat()), sw, StrokeCap.Round) }
}

@Composable fun SendStopGlyph(stop: Boolean, color: Color = LocalContentColor.current, size: Dp = 20.dp) {
    val p = motion(if (stop) 1f else 0f, 240, "sendstop", spring(dampingRatio = .72f, stiffness = 520f))
    Canvas(Modifier.size(size)) { sendStopFrame(p.coerceIn(0f, 1.08f), color) }
}

/* ---------- hand-drawn check ---------- */

/** A check that writes itself: the short leg first, then a confident long stroke. */
fun DrawScope.checkFrame(p: Float, color: Color, weight: Float = 2f) {
    if (p <= 0f) return
    val u = size.minDimension / 20f
    val path = Path().apply { moveTo(4.6f * u, 10.6f * u); lineTo(8.4f * u, 14.2f * u); quadraticTo(11.6f * u, 9.4f * u, 15.6f * u, 5.8f * u) }
    val m = PathMeasure().apply { setPath(path, false) }
    val seg = Path(); m.getSegment(0f, m.length * p.coerceIn(0f, 1f), seg, true)
    drawPath(seg, color, style = Stroke(weight * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable fun DrawnCheck(on: Boolean, color: Color = LocalContentColor.current, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    val reduce = reducedMotion()
    val a = remember { Animatable(if (on && reduce) 1f else 0f) }
    LaunchedEffect(on, reduce) { val t = if (on) 1f else 0f; if (reduce) a.snapTo(t) else a.animateTo(t, tween(if (on) 260 else 120, easing = FastOutSlowInEasing)) }
    Canvas(modifier.size(size).clearAndSetSemantics { }) { checkFrame(a.value, color) }
}

/** Copy action whose icon is redrawn as a check for a moment after copying. */
@Composable fun CopyAction(d: String, onCopy: () -> Unit) {
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(done) { if (done) { kotlinx.coroutines.delay(1400); done = false } }
    val p = motion(if (done) 1f else 0f, 200, "copy"); val view = androidx.compose.ui.platform.LocalView.current
    IconButton({ onCopy(); done = true; Haptic.confirm(view) }, Modifier.size(48.dp).pressScale(.9f)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.ContentCopy, d, Modifier.size(18.dp).graphicsLayer { alpha = 1f - p; scaleX = 1f - .3f * p; scaleY = scaleX }, tint = Muted)
            if (p > 0f) DrawnCheck(done, Ink, 20.dp)
        }
    }
}

/* ---------- fill on select ---------- */

object Filled { val Folder get() = Icons.Filled.FFolder; val GridView get() = Icons.Filled.FGridView; val Toll get() = Icons.Filled.FToll; val EditNote get() = Icons.Filled.FEditNote; val Notifications get() = Icons.Filled.FNotifications }

/** Outlined icon that fills with ink when selected: the filled glyph swells in from 80% on a soft spring. */


/** DETAILS #300 — favourite fills with a drawn stroke, same family as the check. */
@Composable fun DrawnStar(on: Boolean, color: Color = LocalContentColor.current, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    val still = LocalStill.current
    val p by animateFloatAsState(if (on) 1f else 0f, if (still) snap() else tween(420, easing = FastOutSlowInEasing), label = "star")
    Canvas(modifier.size(size).clearAndSetSemantics { }) { // DETAILS #189
        val cx = this.size.width / 2; val cy = this.size.height / 2; val r = this.size.minDimension * .42f
        val path = Path()
        for (i in 0..4) {
            val a = Math.toRadians((-90 + i * 72).toDouble())
            val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            val a2 = Math.toRadians((-90 + i * 72 + 36).toDouble())
            val r2 = r * .42f
            path.lineTo(cx + r2 * cos(a2).toFloat(), cy + r2 * sin(a2).toFloat())
        }
        path.close()
        drawPath(path, color.copy(alpha = .3f), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (p > .05f) drawPath(path, color.copy(alpha = p), style = if (p > .85f) androidx.compose.ui.graphics.drawscope.Fill else Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable fun FillIcon(outlined: ImageVector, filled: ImageVector?, selected: Boolean, tint: Color = Ink, size: Dp = 20.dp) {
    val p = motion(if (selected && filled != null) 1f else 0f, 220, "fill", spring(dampingRatio = .6f, stiffness = 700f))
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (p < 1f) Icon(outlined, null, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - p.coerceIn(0f, 1f) }, tint = tint)
        if (filled != null && p > 0f) Icon(filled, null, Modifier.fillMaxSize().graphicsLayer { alpha = p.coerceIn(0f, 1f); val s = .8f + .2f * p; scaleX = s; scaleY = s }, tint = tint)
    }
}

/* ---------- accent pulse ---------- */

/** One frame of the selection pulse: a soft accent halo that grows and fades (p 0→1). */
fun DrawScope.pulseFrame(p: Float, color: Color) {
    if (p <= 0f || p >= 1f) return
    val g = 6.dp.toPx() * p
    drawRoundRect(color.copy(alpha = .22f * (1f - p)), Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius((size.height + 2 * g) / 2))
}

/** When [on] turns true the element breathes out once in the section accent (~320ms). */
fun Modifier.selectPulse(on: Boolean, color: Color): Modifier = composed {
    val reduce = reducedMotion()
    val a = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(on) { if (on && !first && !reduce) { a.snapTo(0f); a.animateTo(1f, tween(320, easing = LinearOutSlowInEasing)) }; first = false }
    drawBehind { pulseFrame(a.value, color) }
}

/* ---------- breathing ---------- */

/** Slow breathing for "still working" indicators: 1.8s in/out, tiny scale, never distracting. */
fun Modifier.breathe(): Modifier = composed {
    if (reducedMotion()) return@composed this
    val t = rememberInfiniteTransition(label = "breathe")
    val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    graphicsLayer { val s = .94f + .06f * v; scaleX = s; scaleY = s; alpha = .7f + .3f * v }
}

/* ---------- frame sheet for screenshots ---------- */

@Composable fun MotionFrames() {
    val fr = listOf(0f, .25f, .5f, .75f, 1f)
    @Composable fun row(title: String, draw: DrawScope.(Float) -> Unit) {
        Text(title, color = Muted, fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp), modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        Row(Modifier.fillMaxWidth().tile(16.dp).padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            fr.forEach { p -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(52.dp).field(14.dp), contentAlignment = Alignment.Center) { Canvas(Modifier.size(28.dp)) { draw(p) } }
                Text("${(p * 100).toInt()}%", color = Muted, fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp), modifier = Modifier.padding(top = 4.dp)) } }
        }
    }
    val ink = Ink; val ver = Color(0xFFE5482D)
    Column(Modifier.fillMaxSize().background(Paper).padding(20.dp)) {
        Text(Loc.en("Motion frames"), color = Ink, style = MaterialTheme.typography.titleMedium)
        row("Send → Stop") { sendStopFrame(it, ink) }
        row("Check writes itself") { checkFrame(it, ink) }
        row("Selection pulse (section accent)") { p -> drawRoundRect(ink.copy(alpha = .12f), cornerRadius = CornerRadius(size.height / 2)); pulseFrame(p.coerceIn(.01f, .99f), ver) }
        row("Breathing indicator") { p -> val s = .94f + .06f * p; drawCircle(ink.copy(alpha = .7f + .3f * p), size.minDimension / 2.6f * s) }
        Text(Loc.en("Fill on select"), color = Muted, fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp), modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        Row(Modifier.fillMaxWidth().tile(16.dp).padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            fr.forEach { p -> Box(Modifier.size(52.dp).field(14.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Folder, null, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - p }, tint = ink)
                Icon(Icons.Filled.FFolder, null, Modifier.fillMaxSize().graphicsLayer { alpha = p; val s = .8f + .2f * p; scaleX = s; scaleY = s }, tint = ink) } } }
        }
    }
}
