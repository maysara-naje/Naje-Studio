package com.qelva.naje.loginbrand

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.qelva.naje.R
import kotlin.math.PI
import kotlin.math.sin

// مقاسات مدار الشريط الذهبي بالنسبة لعرض الصورة (مأخوذة من الشعار)
private const val CX = 0.4925f
private const val CY = 0.5223f
private const val RX = 0.4679f
private const val RY = 0.1364f
private const val TILT = -22.44f

private fun load(res: android.content.res.Resources, id: Int, side: Int): Bitmap {
    val raw = BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inScaled = false })
    return Bitmap.createScaledBitmap(raw, side, side, true)
}

/** الشعار: الـ N تنكتب من الرماد، والشريط يضل يلف */
@Composable
fun NajeLogo(dark: Boolean, progress: () -> Float, size: Dp = 260.dp, still: Boolean = false) {
    val res = LocalContext.current.resources
    val n = remember(dark) { load(res, if (dark) R.drawable.naje_n_white else R.drawable.naje_n_black, 560) }
    val order = remember { load(res, R.drawable.naje_n_order, 560) }
    val ring = remember { load(res, R.drawable.naje_ring, 560).asImageBitmap() }
    val spin = if (still) 32f else rememberInfiniteTransition(label = "ring").animateFloat(
        0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "angle"
    ).value

    Box(Modifier.size(size)) {
        AshReveal(
            source = n,
            order = { x, y -> (order.getPixel(x, y) and 255) / 255f },
            progress = progress,
            ashColor = if (dark) 0xFFB9B2A8.toInt() else 0xFF4A4642.toInt(),
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize()) {
            val side = this.size.width
            val appear = (progress() * 3f).coerceIn(0f, 1f)
            drawImage(ring, dstSize = IntSize(side.toInt(), side.toInt()), alpha = appear)

            // الضو اللي بيلف على الشريط (بيختفي لما يمر ورا الحرف)
            val center = Offset(CX * side, CY * side)
            rotate(TILT, pivot = center) {
                for (i in 0 until 22) {
                    val a = (spin - i * 4f + 360f) % 360f
                    val front = sin(a * PI.toFloat() / 180f)
                    if (front <= 0f) continue
                    drawArc(
                        color = Color(0xFFFFF4C2),
                        startAngle = a,
                        sweepAngle = 4.6f,
                        useCenter = false,
                        topLeft = Offset(center.x - RX * side, center.y - RY * side),
                        size = Size(2 * RX * side, 2 * RY * side),
                        alpha = (1f - i / 22f) * front.coerceAtMost(1f) * appear,
                        style = Stroke(width = side * 0.009f * (1f - i / 30f), cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}

private fun textBitmap(text: String, color: Int): Bitmap {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = 108f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    val fm = paint.fontMetrics
    val w = paint.measureText(text).toInt() + 40
    val h = (fm.descent - fm.ascent).toInt() + 40
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
        android.graphics.Canvas(it).drawText(text, 20f, 20f - fm.ascent, paint)
    }
}

/** اسم الاستوديو بنفس طريقة كتابة الـ N */
@Composable
fun NajeWordmark(dark: Boolean, progress: () -> Float, modifier: Modifier = Modifier) {
    val bmp = remember(dark) {
        textBitmap("Naje AI Studios", if (dark) 0xFFF4F0E8.toInt() else 0xFF161412.toInt())
    }
    AshReveal(
        source = bmp,
        order = { x, _ -> x.toFloat() / bmp.width },
        progress = progress,
        ashColor = if (dark) 0xFFB9B2A8.toInt() else 0xFF4A4642.toInt(),
        particles = 2600,
        modifier = modifier.fillMaxWidth(0.82f).aspectRatio(bmp.width.toFloat() / bmp.height),
    )
}

@Composable
fun NajeBrand(dark: Boolean, logoSize: Dp, still: Boolean, modifier: Modifier = Modifier) {
    val logo = remember(still) { Animatable(if (still) 1f else 0f) }
    val name = remember(still) { Animatable(if (still) 1f else 0f) }
    if (!still) {
        LaunchedEffect(logo) { logo.animateTo(1f, tween(2600, easing = LinearEasing)) }
        LaunchedEffect(name) { name.animateTo(1f, tween(2200, delayMillis = 1900, easing = LinearEasing)) }
    }
    Column(modifier.semantics { contentDescription = "Naje AI Studios" }, horizontalAlignment = Alignment.CenterHorizontally) {
        NajeLogo(dark, { logo.value }, size = logoSize, still = still)
        NajeWordmark(dark, { name.value })
    }
}
