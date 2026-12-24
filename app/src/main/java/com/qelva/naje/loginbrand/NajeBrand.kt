package com.qelva.naje.loginbrand

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.qelva.naje.LocalStill
import com.qelva.naje.MotionClock
import com.qelva.naje.R
import com.qelva.naje.reducedMotion
import kotlin.math.roundToInt

private const val MAX_REVEAL_BITMAP_SIDE = 560
private const val MAX_STATIC_BITMAP_SIDE = 768
private const val MAX_CACHED_BITMAPS = 16

private val bitmapCacheLock = Any()
private val bitmapCache = LinkedHashMap<Long, Bitmap>(MAX_CACHED_BITMAPS, 0.75f, true)

private fun load(res: android.content.res.Resources, id: Int, side: Int): Bitmap {
    val bounds = BitmapFactory.Options().apply {
        inScaled = false
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeResource(res, id, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= side && bounds.outHeight / (sample * 2) >= side) sample *= 2
    val decoded = requireNotNull(BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply {
        inScaled = false
        inSampleSize = sample
    }))
    if (decoded.width == side && decoded.height == side) return decoded
    return Bitmap.createScaledBitmap(decoded, side, side, true).also { if (it !== decoded) decoded.recycle() }
}

private fun loadCached(res: android.content.res.Resources, id: Int, side: Int): Bitmap {
    val key = (id.toLong() shl 32) or (side.toLong() and 0xFFFFFFFFL)
    synchronized(bitmapCacheLock) {
        bitmapCache[key]?.takeIf { !it.isRecycled }?.let { return it }
    }
    val bmp = load(res, id, side)
    synchronized(bitmapCacheLock) {
        bitmapCache[key]?.takeIf { !it.isRecycled }?.let { return it }
        bitmapCache[key] = bmp
        if (bitmapCache.size > MAX_CACHED_BITMAPS) {
            val eldest = bitmapCache.entries.iterator().next().key
            bitmapCache.remove(eldest)
        }
    }
    return bmp
}

/** الشعار الجديد: يُكتب من الرماد عند الدخول، ويثبت كاملًا بعدها. بلا مدار حوله. */
@Composable
fun NajeLogo(
    dark: Boolean,
    progress: () -> Float,
    size: Dp = 260.dp,
    still: Boolean = false,
    animate: Boolean = true,
    reveal: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val res = LocalContext.current.resources
    val requestedPx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
    val bitmapSide = requestedPx.coerceAtMost(if (reveal) MAX_REVEAL_BITMAP_SIDE else MAX_STATIC_BITMAP_SIDE)
    val n = remember(res, dark, bitmapSide) {
        loadCached(res, if (dark) R.drawable.naje_n_white else R.drawable.naje_n_black, bitmapSide)
    }
    val image = remember(n) { n.asImageBitmap() }
    val order = if (reveal) remember(res, dark, bitmapSide) {
        loadCached(res, if (dark) R.drawable.naje_n_order_dark else R.drawable.naje_n_order_light, bitmapSide)
    } else null
    val frozen = still || LocalStill.current || reducedMotion() || LocalInspectionMode.current

    if (reveal) {
        Box(modifier.size(size)) {
            val orderBitmap = requireNotNull(order)
            AshReveal(
                source = n,
                order = { x, y -> (orderBitmap.getPixel(x, y) and 255) / 255f },
                progress = progress,
                ashColor = if (dark) 0xFFB9B2A8.toInt() else 0xFF4A4642.toInt(),
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Canvas(modifier.size(size)) {
            val sidePx = this.size.minDimension.roundToInt().coerceAtLeast(1)
            val left = ((this.size.width - sidePx) / 2f).roundToInt()
            val top = ((this.size.height - sidePx) / 2f).roundToInt()
            drawImage(
                image = image,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(sidePx, sidePx),
                alpha = if (frozen) 1f else progress().coerceIn(0f, 1f),
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

private fun textBitmap(text: String, color: Int): Bitmap {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = 108f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        letterSpacing = 0.01f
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
fun NajeBrand(dark: Boolean, logoSize: Dp = 250.dp, still: Boolean = false, modifier: Modifier = Modifier) {
    // still = previews / screenshots / reduced motion: show the finished logo and name at once.
    val frozen = still || LocalStill.current || reducedMotion() || LocalInspectionMode.current
    val logo = remember { Animatable(if (frozen) 1f else 0f) }
    val name = remember { Animatable(if (frozen) 1f else 0f) }
    LaunchedEffect(frozen) {
        if (frozen) { logo.snapTo(1f); return@LaunchedEffect }
        if (logo.value < 1f) logo.animateTo(1f, tween(2600, easing = LinearEasing))
    }
    LaunchedEffect(frozen) {
        if (frozen) { name.snapTo(1f); return@LaunchedEffect }
        // الاسم يبدأ قبل ما تخلص الـ N بشوي
        if (name.value < 1f) name.animateTo(1f, tween(2200, delayMillis = 1900, easing = LinearEasing))
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        NajeLogo(dark, { logo.value }, logoSize, still = frozen, reveal = !frozen)
        NajeWordmark(dark, { name.value })
    }
}
