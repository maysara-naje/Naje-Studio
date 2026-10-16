package com.qelva.naje

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp

/** Hand-built empty-state vignette: two offset paper sheets, one with a notched (cut-out) corner,
 *  a pen-stroke scribble and the subject icon pinned off-centre. Breathes slowly; no gradients/glows. */
@Composable fun Vignette(icon: ImageVector, accent: Color = Ink, modifier: Modifier = Modifier) {
    val still = LocalInspectionMode.current
    val t = if (still) 0f else rememberInfiniteTransition(label = "v").animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b").value
    val paper = MaterialTheme.colorScheme.background; val line = Line; val ink = Ink; val raised = Raised
    Box(modifier.size(132.dp, 104.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width; val h = size.height; val r = 14.dp.toPx(); val hair = 1.dp.toPx()
            // back sheet, tilted
            rotate(-7f + t * 1.5f, Offset(w * .42f, h * .55f)) {
                drawRoundRect(raised, Offset(w * .08f, h * .14f), Size(w * .58f, h * .72f), CornerRadius(r))
                drawRoundRect(line, Offset(w * .08f, h * .14f), Size(w * .58f, h * .72f), CornerRadius(r), style = Stroke(hair)) }
            // front sheet with a notched top-end corner
            val l = w * .30f; val tp = h * .06f + t * 2.dp.toPx(); val fw = w * .62f; val fh = h * .80f; val n = 18.dp.toPx()
            val p = Path().apply { moveTo(l + r, tp); lineTo(l + fw - n, tp); lineTo(l + fw, tp + n); lineTo(l + fw, tp + fh - r)
                quadraticTo(l + fw, tp + fh, l + fw - r, tp + fh); lineTo(l + r, tp + fh); quadraticTo(l, tp + fh, l, tp + fh - r); lineTo(l, tp + r); quadraticTo(l, tp, l + r, tp); close() }
            drawPath(p, paper); drawPath(p, ink, style = Stroke(1.25.dp.toPx(), join = StrokeJoin.Round))
            drawLine(ink, Offset(l + fw - n, tp), Offset(l + fw - n, tp + n), 1.25.dp.toPx()); drawLine(ink, Offset(l + fw - n, tp + n), Offset(l + fw, tp + n), 1.25.dp.toPx())
            // text lines, deliberately uneven
            listOf(.55f, .78f, .40f).forEachIndexed { i, f -> val y = tp + fh * (.52f + i * .14f)
                drawLine(line, Offset(l + 12.dp.toPx(), y), Offset(l + 12.dp.toPx() + (fw - 24.dp.toPx()) * f, y), 3.dp.toPx(), StrokeCap.Round) }
            // pen scribble crossing out of the sheet (asymmetric flourish)
            val s = Path().apply { moveTo(w * .04f, h * .92f); cubicTo(w * .18f, h * .70f, w * .26f, h * 1.02f, w * .40f, h * .86f) }
            drawPath(s, accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(accent, 3.dp.toPx(), Offset(w * .97f, h * .18f + t * 3.dp.toPx())) }
        Icon(icon, null, tint = ink, modifier = Modifier.padding(start = 52.dp, top = 18.dp).size(22.dp))
    }
}
