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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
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
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

// مدار الشريط كامل (متتبَّع من الشعار) كنِسَب من عرض الصورة. أول FRONT نقطة قدّام الحرف، والباقي وراه
private val DARK_PATH = floatArrayOf(0.8676f, 0.2994f, 0.8802f, 0.3033f, 0.8910f, 0.3104f, 0.8997f, 0.3204f, 0.9069f, 0.3318f, 0.9128f, 0.3440f, 0.9170f, 0.3568f, 0.9192f, 0.3701f, 0.9191f, 0.3836f, 0.9171f, 0.3970f, 0.9135f, 0.4100f, 0.9085f, 0.4227f, 0.9023f, 0.4348f, 0.8948f, 0.4461f, 0.8862f, 0.4566f, 0.8770f, 0.4667f, 0.8675f, 0.4766f, 0.8579f, 0.4863f, 0.8481f, 0.4958f, 0.8382f, 0.5052f, 0.8279f, 0.5142f, 0.8174f, 0.5230f, 0.8066f, 0.5313f, 0.7955f, 0.5392f, 0.7841f, 0.5467f, 0.7724f, 0.5538f, 0.7605f, 0.5605f, 0.7485f, 0.5670f, 0.7363f, 0.5732f, 0.7240f, 0.5791f, 0.7116f, 0.5849f, 0.6992f, 0.5905f, 0.6866f, 0.5960f, 0.6740f, 0.6013f, 0.6614f, 0.6065f, 0.6487f, 0.6116f, 0.6360f, 0.6166f, 0.6232f, 0.6214f, 0.6104f, 0.6261f, 0.5975f, 0.6306f, 0.5846f, 0.6351f, 0.5716f, 0.6394f, 0.5586f, 0.6437f, 0.5456f, 0.6479f, 0.5326f, 0.6521f, 0.5196f, 0.6562f, 0.5065f, 0.6603f, 0.4935f, 0.6643f, 0.4804f, 0.6683f, 0.4673f, 0.6723f, 0.4542f, 0.6762f, 0.4411f, 0.6802f, 0.4280f, 0.6841f, 0.4149f, 0.6879f, 0.4018f, 0.6918f, 0.3887f, 0.6956f, 0.3756f, 0.6993f, 0.3624f, 0.7031f, 0.3492f, 0.7067f, 0.3361f, 0.7104f, 0.3229f, 0.7139f, 0.3097f, 0.7174f, 0.2964f, 0.7208f, 0.2832f, 0.7242f, 0.2699f, 0.7274f, 0.2566f, 0.7304f, 0.2432f, 0.7332f, 0.2298f, 0.7358f, 0.2163f, 0.7381f, 0.2028f, 0.7401f, 0.1892f, 0.7415f, 0.1756f, 0.7425f, 0.1619f, 0.7430f, 0.1483f, 0.7429f, 0.1347f, 0.7422f, 0.1211f, 0.7406f, 0.1078f, 0.7378f, 0.0951f, 0.7334f, 0.0834f, 0.7270f, 0.0735f, 0.7182f, 0.0662f, 0.7072f, 0.0621f, 0.6947f, 0.0615f, 0.6816f, 0.0642f, 0.6686f, 0.0695f, 0.6563f, 0.0766f, 0.6447f, 0.0848f, 0.6338f, 0.0935f, 0.6233f, 0.1027f, 0.6132f, 0.1121f, 0.6033f, 0.1218f, 0.5937f, 0.1318f, 0.5843f, 0.1419f, 0.5752f, 0.1523f, 0.5663f, 0.1628f, 0.5576f, 0.1735f, 0.5491f, 0.1844f, 0.5408f, 0.1954f, 0.5327f, 0.2064f, 0.5246f, 0.2176f, 0.5167f, 0.2288f, 0.5089f, 0.2401f, 0.5013f, 0.2515f, 0.4937f, 0.2630f, 0.4863f, 0.2745f, 0.4790f, 0.2862f, 0.4718f, 0.2979f, 0.4649f, 0.3098f, 0.4581f, 0.3218f, 0.4516f, 0.3339f, 0.4453f, 0.3462f, 0.4392f, 0.3585f, 0.4333f, 0.3709f, 0.4276f, 0.3834f, 0.4221f, 0.3959f, 0.4166f, 0.4085f, 0.4113f, 0.4211f, 0.4060f, 0.4338f, 0.4008f, 0.4464f, 0.3956f, 0.4590f, 0.3903f, 0.4717f, 0.3852f, 0.4843f, 0.3800f, 0.4970f, 0.3749f, 0.5097f, 0.3699f, 0.5225f, 0.3650f, 0.5353f, 0.3602f, 0.5481f, 0.3555f, 0.5610f, 0.3509f, 0.5739f, 0.3464f, 0.5868f, 0.3421f, 0.5998f, 0.3378f, 0.6128f, 0.3336f, 0.6259f, 0.3295f, 0.6389f, 0.3255f, 0.6520f, 0.3215f, 0.6651f, 0.3177f, 0.6783f, 0.3141f, 0.6915f, 0.3107f, 0.7048f, 0.3075f, 0.7182f, 0.3046f, 0.7316f, 0.3021f, 0.7451f, 0.3001f, 0.7587f, 0.2984f, 0.7723f, 0.2973f, 0.7859f, 0.2964f, 0.7996f, 0.2960f, 0.8132f, 0.2958f, 0.8269f, 0.2960f, 0.8405f, 0.2965f, 0.8542f, 0.2975f)
private const val DARK_FRONT = 94
private val LIGHT_PATH = floatArrayOf(0.8556f, 0.2976f, 0.8686f, 0.3011f, 0.8808f, 0.3067f, 0.8921f, 0.3141f, 0.9025f, 0.3227f, 0.9121f, 0.3322f, 0.9202f, 0.3430f, 0.9259f, 0.3549f, 0.9286f, 0.3678f, 0.9284f, 0.3812f, 0.9260f, 0.3945f, 0.9221f, 0.4074f, 0.9168f, 0.4199f, 0.9100f, 0.4316f, 0.9020f, 0.4425f, 0.8929f, 0.4526f, 0.8832f, 0.4621f, 0.8729f, 0.4711f, 0.8623f, 0.4795f, 0.8512f, 0.4875f, 0.8398f, 0.4950f, 0.8282f, 0.5022f, 0.8165f, 0.5091f, 0.8047f, 0.5159f, 0.7929f, 0.5227f, 0.7809f, 0.5292f, 0.7689f, 0.5356f, 0.7567f, 0.5418f, 0.7444f, 0.5477f, 0.7321f, 0.5535f, 0.7197f, 0.5592f, 0.7073f, 0.5648f, 0.6948f, 0.5703f, 0.6823f, 0.5757f, 0.6697f, 0.5810f, 0.6571f, 0.5863f, 0.6445f, 0.5915f, 0.6319f, 0.5966f, 0.6192f, 0.6016f, 0.6065f, 0.6066f, 0.5938f, 0.6115f, 0.5810f, 0.6163f, 0.5683f, 0.6211f, 0.5556f, 0.6260f, 0.5429f, 0.6310f, 0.5302f, 0.6360f, 0.5176f, 0.6411f, 0.5049f, 0.6463f, 0.4923f, 0.6514f, 0.4796f, 0.6564f, 0.4669f, 0.6613f, 0.4541f, 0.6660f, 0.4412f, 0.6705f, 0.4283f, 0.6749f, 0.4154f, 0.6792f, 0.4024f, 0.6834f, 0.3894f, 0.6876f, 0.3764f, 0.6917f, 0.3634f, 0.6957f, 0.3503f, 0.6996f, 0.3373f, 0.7035f, 0.3242f, 0.7073f, 0.3110f, 0.7109f, 0.2979f, 0.7145f, 0.2847f, 0.7179f, 0.2714f, 0.7212f, 0.2582f, 0.7242f, 0.2448f, 0.7270f, 0.2314f, 0.7294f, 0.2179f, 0.7315f, 0.2044f, 0.7332f, 0.1908f, 0.7345f, 0.1772f, 0.7354f, 0.1636f, 0.7359f, 0.1500f, 0.7358f, 0.1364f, 0.7351f, 0.1229f, 0.7335f, 0.1097f, 0.7307f, 0.0968f, 0.7264f, 0.0848f, 0.7203f, 0.0741f, 0.7124f, 0.0655f, 0.7024f, 0.0601f, 0.6907f, 0.0587f, 0.6779f, 0.0610f, 0.6649f, 0.0662f, 0.6527f, 0.0734f, 0.6412f, 0.0818f, 0.6306f, 0.0909f, 0.6205f, 0.1005f, 0.6108f, 0.1104f, 0.6013f, 0.1203f, 0.5921f, 0.1305f, 0.5830f, 0.1410f, 0.5743f, 0.1519f, 0.5661f, 0.1631f, 0.5585f, 0.1748f, 0.5514f, 0.1867f, 0.5447f, 0.1987f, 0.5384f, 0.2109f, 0.5322f, 0.2231f, 0.5262f, 0.2354f, 0.5202f, 0.2476f, 0.5142f, 0.2598f, 0.5081f, 0.2720f, 0.5020f, 0.2841f, 0.4957f, 0.2962f, 0.4894f, 0.3082f, 0.4829f, 0.3201f, 0.4763f, 0.3320f, 0.4697f, 0.3439f, 0.4631f, 0.3558f, 0.4564f, 0.3677f, 0.4498f, 0.3797f, 0.4432f, 0.3916f, 0.4366f, 0.4036f, 0.4301f, 0.4157f, 0.4238f, 0.4278f, 0.4175f, 0.4400f, 0.4114f, 0.4522f, 0.4054f, 0.4646f, 0.3996f, 0.4769f, 0.3938f, 0.4893f, 0.3882f, 0.5018f, 0.3826f, 0.5142f, 0.3771f, 0.5268f, 0.3717f, 0.5393f, 0.3664f, 0.5520f, 0.3613f, 0.5646f, 0.3562f, 0.5773f, 0.3513f, 0.5901f, 0.3465f, 0.6029f, 0.3419f, 0.6158f, 0.3374f, 0.6288f, 0.3331f, 0.6417f, 0.3290f, 0.6548f, 0.3250f, 0.6679f, 0.3211f, 0.6810f, 0.3174f, 0.6941f, 0.3139f, 0.7074f, 0.3106f, 0.7206f, 0.3074f, 0.7339f, 0.3045f, 0.7473f, 0.3018f, 0.7607f, 0.2995f, 0.7742f, 0.2976f, 0.7878f, 0.2961f, 0.8014f, 0.2951f, 0.8150f, 0.2947f, 0.8286f, 0.2949f, 0.8422f, 0.2957f)
private const val LIGHT_FRONT = 95

private const val TAIL = 0.66f   // طول الذيل كنسبة من الدورة
private const val COMET_LOOP_MS = 1100f
private const val STILL_COMET_HEAD = 0.25f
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

/** الشريط نفسه مذنّب: رأس مضوي وذيل بيرفّع ويتلاشى، وباقي المدار فاضي */
private fun DrawScope.comet(path: FloatArray, frontCount: Int, head: Float, front: Boolean, dark: Boolean, appear: Float) {
    if (appear <= 0f) return
    val count = path.size / 2
    val side = size.minDimension
    val dx = (size.width - side) / 2f
    val dy = (size.height - side) / 2f
    val smallBoost = 1f + ((160f - side) / 160f).coerceIn(0f, 1f) * 0.45f
    val gold = if (dark) Color(0xFFFFB30F) else Color(0xFFF2A500)
    val hot = if (dark) Color(0xFFFFF7CF) else Color(0xFFFFE566)
    for (i in 0 until count) {
        if ((i < frontCount) != front) continue
        val j = (i + 1) % count
        val behind = (head - i.toFloat() / count + 1f) % 1f
        if (behind > TAIL) continue
        val life = 1f - behind / TAIL
        // سميك من قدّام ورفيع من ورا الحرف
        val depth = if (front) 0.45f + 0.55f * sin(PI.toFloat() * i / frontCount) else 0.16f
        val width = side * 0.026f * smallBoost * depth * (0.2f + 0.8f * life)
        val start = Offset(dx + path[i * 2] * side, dy + path[i * 2 + 1] * side)
        val end = Offset(dx + path[j * 2] * side, dy + path[j * 2 + 1] * side)
        val color = lerp(gold, hot, (1f - behind / 0.09f).coerceIn(0f, 1f))
        val alpha = (life * 2.2f).coerceAtMost(1f) * appear
        drawLine(color, start, end, strokeWidth = width * 2.8f, cap = StrokeCap.Butt, alpha = alpha * 0.12f) // التوهج
        drawLine(color, start, end, strokeWidth = width, cap = StrokeCap.Round, alpha = alpha)
        if (behind < 1.5f / count) {
            drawCircle(hot, radius = width * 1.6f, center = start, alpha = 0.3f * appear)
            drawCircle(hot, radius = width * 0.7f, center = start, alpha = appear)
        }
    }
}

/** الشعار: الـ N تنكتب من الرماد، والمذنّب ما بيوقف لف حواليها */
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
    val path = if (dark) DARK_PATH else LIGHT_PATH
    val frontCount = if (dark) DARK_FRONT else LIGHT_FRONT
    val frozen = still || LocalStill.current || reducedMotion() || LocalInspectionMode.current
    val active = !frozen && animate && MotionClock.foreground
    var phase by remember { mutableFloatStateOf(if (frozen) STILL_COMET_HEAD else 0f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
            lastNanos = now
            phase = (phase + dtMs / COMET_LOOP_MS) % 1f
        }
    }

    if (reveal) {
        Box(modifier.size(size)) {
            // النص الخلفي من المدار: بيمر ورا الحرف
            Canvas(Modifier.fillMaxSize()) {
                val head = if (frozen) STILL_COMET_HEAD else phase
                comet(path, frontCount, head, false, dark, (progress() * 3f).coerceIn(0f, 1f))
            }
            val orderBitmap = requireNotNull(order)
            AshReveal(
                source = n,
                order = { x, y -> (orderBitmap.getPixel(x, y) and 255) / 255f },
                progress = progress,
                ashColor = if (dark) 0xFFB9B2A8.toInt() else 0xFF4A4642.toInt(),
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(Modifier.fillMaxSize()) {
                val head = if (frozen) STILL_COMET_HEAD else phase
                comet(path, frontCount, head, true, dark, (progress() * 3f).coerceIn(0f, 1f))
            }
        }
    } else {
        Canvas(modifier.size(size)) {
            val head = if (frozen) STILL_COMET_HEAD else phase
            val appear = (progress() * 3f).coerceIn(0f, 1f)
            // النص الخلفي من المدار: بيمر ورا الحرف
            comet(path, frontCount, head, false, dark, appear)
            val sidePx = this.size.minDimension.roundToInt().coerceAtLeast(1)
            val left = ((this.size.width - sidePx) / 2f).roundToInt()
            val top = ((this.size.height - sidePx) / 2f).roundToInt()
            drawImage(
                image = image,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(sidePx, sidePx),
                filterQuality = FilterQuality.Medium,
            )
            comet(path, frontCount, head, true, dark, appear)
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
