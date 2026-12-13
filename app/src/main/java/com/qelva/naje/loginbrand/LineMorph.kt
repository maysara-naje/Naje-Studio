package com.qelva.naje.loginbrand

import android.graphics.Path
import android.graphics.PathMeasure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalInspectionMode
import com.qelva.naje.LocalStill
import com.qelva.naje.reducedMotion
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

private const val N = 420
private const val W = 360f
private const val H = 190f

private fun sample(build: Path.() -> Unit): FloatArray {
    val measure = PathMeasure(Path().apply(build), false)
    val pos = FloatArray(2)
    val out = FloatArray(N * 2)
    for (i in 0 until N) {
        measure.getPosTan(measure.length * i / (N - 1), pos, null)
        out[i * 2] = pos[0]
        out[i * 2 + 1] = pos[1]
    }
    return out
}

private fun Path.poly(vararg p: Float) {
    moveTo(p[0], p[1])
    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
}

private val shapes: List<FloatArray> by lazy {
    listOf(
        // ٠: الخط الحر مع العقدة
        sample {
            moveTo(8f, 108f)
            cubicTo(50f, 68f, 90f, 45f, 130f, 68f)
            cubicTo(160f, 85f, 170f, 112f, 188f, 108f)
            cubicTo(225f, 100f, 262f, 112f, 256f, 135f)
            cubicTo(250f, 154f, 226f, 148f, 242f, 132f)
            cubicTo(262f, 116f, 292f, 142f, 312f, 132f)
            lineTo(354f, 98f)
        },
        // ١: الصورة
        sample {
            poly(116f, 180f, 116f, 16f, 244f, 16f, 244f, 180f, 116f, 180f, 116f, 138f)
            cubicTo(146f, 96f, 162f, 96f, 196f, 140f)
            cubicTo(214f, 122f, 228f, 112f, 244f, 116f)
            lineTo(206f, 62f)
        },
        // ٢: الموجة الصوتية
        sample {
            moveTo(10f, 100f)
            for (i in 1..300) {
                val t = i / 300f
                val env = sin(PI.toFloat() * t) * (0.35f + 0.65f * kotlin.math.abs(sin(2f * PI.toFloat() * t)))
                lineTo(10f + 340f * t, 100f + 56f * env * sin(2f * PI.toFloat() * 17f * t))
            }
        },
        // ٣: الزكزاك
        sample {
            poly(100f, 36f, 18f, 94f, 100f, 154f, 130f, 162f, 176f, 30f, 206f, 36f, 340f, 98f, 204f, 158f)
        },
        // ٤: البنية التحتية
        sample {
            moveTo(36f, 160f)
            lineTo(36f, 40f)
            for (i in 0 until 10) {
                val x = 36f + i * 29f
                lineTo(x + 8f, 40f); lineTo(x + 8f, 60f); lineTo(x + 21f, 60f); lineTo(x + 21f, 40f); lineTo(x + 29f, 40f)
            }
            lineTo(326f, 160f)
            for (i in 9 downTo 0) {
                val x = 36f + i * 29f
                lineTo(x + 21f, 160f); lineTo(x + 21f, 138f); lineTo(x + 8f, 138f); lineTo(x + 8f, 160f); lineTo(x, 160f)
            }
            moveTo(36f, 160f)
        },
    )
}

/** خط واحد بيتحوّل من شكل للثاني، مع رعشة خفيفة وقت التحوّل */
@Composable
fun LineMorph(index: Int, color: Color, modifier: Modifier = Modifier, still: Boolean = false) {
    val safeIndex = ((index % shapes.size) + shapes.size) % shapes.size
    val frozen = still || LocalStill.current || reducedMotion() || LocalInspectionMode.current
    if (frozen) {
        Canvas(modifier) {
            val scale = min(size.width / W, size.height / H)
            val dx = (size.width - W * scale) / 2f
            val dy = (size.height - H * scale) / 2f
            val points = shapes[safeIndex]
            var prev = Offset(dx + points[0] * scale, dy + points[1] * scale)
            for (i in 1 until N) {
                val next = Offset(dx + points[i * 2] * scale, dy + points[i * 2 + 1] * scale)
                val u = i / (N - 1f)
                val width = 0.7f + 2.9f * min(1f, min(u, 1f - u) * 6f)
                drawLine(color, prev, next, strokeWidth = width * scale, cap = StrokeCap.Round)
                prev = next
            }
            drawCircle(color, radius = 3.6f * scale, center = prev)
        }
        return
    }
    var from by remember { mutableStateOf(shapes[safeIndex]) }
    var to by remember { mutableStateOf(shapes[safeIndex]) }
    val t = remember { Animatable(0f) }

    LaunchedEffect(safeIndex) {
        val k = t.value
        from = if (from === to) to else FloatArray(N * 2) { from[it] + (to[it] - from[it]) * k }
        to = shapes[safeIndex]
        t.snapTo(0f)
        if (from === shapes[0] && to === shapes[0]) {
            t.animateTo(1f, tween(1600, delayMillis = 500, easing = FastOutSlowInEasing)) // أول ظهور: ينرسم
        } else {
            t.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
        }
    }

    Canvas(modifier) {
        val s = min(size.width / W, size.height / H)
        val dx = (size.width - W * s) / 2f
        val dy = (size.height - H * s) / 2f
        val k = t.value
        val drawingIn = from === to
        val wobble = if (drawingIn) 0f else sin(PI.toFloat() * k) * 6f
        fun point(i: Int): Offset {
            val x = from[i * 2] + (to[i * 2] - from[i * 2]) * k + wobble * sin(i * 0.31f)
            val y = from[i * 2 + 1] + (to[i * 2 + 1] - from[i * 2 + 1]) * k + wobble * sin(i * 0.23f + 2f)
            return Offset(dx + x * s, dy + y * s)
        }
        val last = if (drawingIn) ((N - 1) * k).toInt() else N - 1
        var prev = point(0)
        for (i in 1..last) {
            val next = point(i)
            val u = i / (N - 1f)
            // رفيع من الأطراف وسميك من النص
            val width = 0.7f + 2.9f * min(1f, min(u, 1f - u) * 6f)
            drawLine(color, prev, next, strokeWidth = width * s, cap = StrokeCap.Round)
            prev = next
        }
        if (last > 0) drawCircle(color, radius = 3.6f * s, center = prev)
    }
}
