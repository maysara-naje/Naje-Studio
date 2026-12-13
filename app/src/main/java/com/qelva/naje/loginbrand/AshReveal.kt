package com.qelva.naje.loginbrand

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val BANDS = 96
private const val GROUPS = 24

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun mix(a: Int, b: Int, t: Float): Int {
    fun ch(s: Int) = (((a shr s) and 255) + (((b shr s) and 255) - ((a shr s) and 255)) * t).toInt()
    return (255 shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

/** يجهّز البكسلات مرة واحدة: ترتيب الكتابة + حبيبات الرماد */
private class AshModel(source: Bitmap, order: (x: Int, y: Int) -> Float, count: Int) {
    val w = source.width
    val h = source.height
    private val target = IntArray(w * h).also { source.getPixels(it, 0, w, 0, 0, w, h) }
    private val shown = IntArray(w * h)
    val bitmap: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private val bands: Array<IntArray>
    private var revealed = 0

    // الحبيبات
    val tx: FloatArray
    val ty: FloatArray
    val ox: FloatArray
    val oy: FloatArray
    val arrive: FloatArray
    val travel: FloatArray
    val color: IntArray
    val phase: FloatArray

    init {
        val lists = Array(BANDS) { ArrayList<Int>() }
        val solid = ArrayList<Int>()
        val u = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val alpha = target[i] ushr 24
            if (alpha == 0) continue
            u[i] = order(x, y).coerceIn(0f, 1f)
            lists[min((u[i] * BANDS).toInt(), BANDS - 1)].add(i)
            if (alpha > 120) solid.add(i)
        }
        bands = Array(BANDS) { lists[it].toIntArray() }

        val rnd = Random(7)
        val n = if (solid.isEmpty()) 0 else count
        tx = FloatArray(n); ty = FloatArray(n); ox = FloatArray(n); oy = FloatArray(n)
        arrive = FloatArray(n); travel = FloatArray(n); color = IntArray(n); phase = FloatArray(n)
        for (k in 0 until n) {
            val i = solid[rnd.nextInt(solid.size)]
            tx[k] = (i % w).toFloat()
            ty[k] = (i / w).toFloat()
            // سحابة الرماد: تحت الهدف وحواليه
            ox[k] = tx[k] + (rnd.nextFloat() - 0.5f) * w * 0.55f
            oy[k] = ty[k] + h * (0.08f + rnd.nextFloat() * 0.35f)
            arrive[k] = 0.24f + 0.70f * u[i]
            travel[k] = 0.18f + rnd.nextFloat() * 0.08f
            color[k] = target[i] or (255 shl 24)
            phase[k] = rnd.nextFloat() * (2f * PI.toFloat())
        }
    }

    fun revealTo(progress: Float) {
        val head = (progress - 0.26f) / 0.70f
        val goal = if (progress >= 0.999f) BANDS else (head * BANDS).toInt().coerceIn(0, BANDS)
        if (goal == revealed) return
        if (goal < revealed) {
            shown.fill(0)
            revealed = 0
        }
        for (b in revealed until goal) for (i in bands[b]) shown[i] = target[i]
        revealed = goal
        bitmap.setPixels(shown, 0, w, 0, 0, w, h)
    }
}

/**
 * يكتب أي صورة من الرماد.
 * progress من 0 إلى 1، و order يحدد ترتيب الكتابة لكل بكسل (0 = أول، 1 = آخر).
 */
@Composable
fun AshReveal(
    source: Bitmap,
    order: (x: Int, y: Int) -> Float,
    progress: () -> Float,
    ashColor: Int,
    modifier: Modifier = Modifier,
    particles: Int = 4200,
    emberColor: Int = 0xFFFF8A1F.toInt(),
) {
    val model = remember(source) { AshModel(source, order, particles) }
    val bitmapPaint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val dot = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND } }
    val dstRect = remember { RectF() }
    val points = remember { Array(GROUPS) { FloatArray(particles * 2) } }
    val colors = remember { IntArray(GROUPS) }
    val sizes = remember { IntArray(GROUPS) }

    Canvas(modifier) {
        val p = progress()
        model.revealTo(p)
        val scale = min(size.width / model.w, size.height / model.h)
        val left = (size.width - model.w * scale) / 2f
        val top = (size.height - model.h * scale) / 2f

        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            dstRect.set(left, top, left + model.w * scale, top + model.h * scale)
            c.drawBitmap(model.bitmap, null, dstRect, bitmapPaint)
            if (p <= 0f || p >= 1f) return@drawIntoCanvas

            // نجمع الحبيبات بمجموعات لونية لرسمها دفعة واحدة
            sizes.fill(0)
            for (k in model.tx.indices) {
                val t = (p - (model.arrive[k] - model.travel[k])) / model.travel[k]
                if (t <= 0f || t >= 1f) continue
                val e = smooth(t)
                val s = sin(PI.toFloat() * t)
                val x = model.ox[k] + (model.tx[k] - model.ox[k]) * e +
                    s * model.w * 0.06f * sin(model.phase[k] + p * 9f)
                val y = model.oy[k] + (model.ty[k] - model.oy[k]) * e - s * model.h * 0.07f
                val kind = k % 3              // 0 رماد، 1 رماد فاتح، 2 جمر
                val step = min((t * 8).toInt(), 7)
                val g = kind * 8 + step
                val start = if (kind == 2) emberColor else mix(ashColor, emberColor, kind * 0.15f)
                colors[g] = mix(start, model.color[k], smooth((step / 7f - 0.55f) / 0.45f))
                points[g][sizes[g]++] = left + x * scale
                points[g][sizes[g]++] = top + y * scale
            }
            for (g in 0 until GROUPS) {
                if (sizes[g] == 0) continue
                dot.color = colors[g]
                dot.alpha = if (g % 8 == 0) 120 else 220
                dot.strokeWidth = scale * if (g >= 16) 2.6f else 2.0f
                c.drawPoints(points[g], 0, sizes[g], dot)
            }
        }
    }
}
