package com.qelva.naje

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * أيقونة التفكير/التحميل الجديدة في كل التطبيق، زي ما هي على الواجهة:
 * بلا بطاقة ولا إطار ولا خلفية، وحسب الثيم (أبيض+ذهبي على الغامق، أسود+ذهبي على الفاتح).
 *
 * التنفيذ: إطارات WebP متحركة مولّدة إطارًا بإطار من ملفي اللودر الأصليين
 * (final-loader-dark.svg / final-loader-light.svg، دورة 7.5 ثانية: نقاط تتجمّع
 * على شكل الشعار ثم يظهر الشعار ويدور) بخلفية شفافة، وتُعرض بـ AnimatedImageDrawable
 * — نفس آلية حلقة التفكير القديمة. اخترنا هذا بدل WebView لكل مؤشر (ثقيل مع عشرات
 * المؤشرات) وبدل رسم Compose يدوي (1352 نقطة ومسارات قناع لا تُعاد كتابتها بأمانة).
 *
 * التوقيع يطابق CircularProgressIndicator الذي حلّ محلّه في كل مواضع التحميل:
 * [modifier] يحمل المقاس، و[color] إن مُرّر يحدد النسخة من إضاءته (لون فاتح =
 * سطح غامق = نسخة الغامق)، و[strokeWidth] يُقبل للتوافق ولا يُستخدم.
 */
@Composable
fun NajeLoader(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    strokeWidth: Dp = 4.dp,
    dark: Boolean? = null,
    stillOverride: Boolean = false,
) {
    val onDark = dark ?: if (color == Color.Unspecified) IsDark else color.luminance() > 0.30f
    val still = stillOverride || LocalStill.current || reducedMotion() ||
        !MotionClock.foreground || LocalInspectionMode.current
    val description = Loc.pick("عم يتحمّل", "Loading")
    Box(modifier.semantics { contentDescription = description }) {
        // المقاس الافتراضي 40dp؛ أي Modifier.size من المستدعي يقيّده للمقاس المطلوب.
        if (!still && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            AnimatedLoaderWebp(onDark, Modifier.size(40.dp))
        } else {
            Image(
                painterResource(
                    if (onDark) R.drawable.naje_loader_poster_dark else R.drawable.naje_loader_poster_light
                ),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.P)
@Composable
private fun AnimatedLoaderWebp(onDark: Boolean, modifier: Modifier) {
    val resources = LocalContext.current.resources
    val resId = if (onDark) R.drawable.naje_loader_dark else R.drawable.naje_loader_light
    val animation by produceState<AnimatedImageDrawable?>(null, resources, resId) {
        value = withContext(Dispatchers.IO) {
            try {
                (ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, resId))
                    as? AnimatedImageDrawable)?.apply { repeatCount = AnimatedImageDrawable.REPEAT_INFINITE }
            } catch (_: java.io.IOException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
    val drawable = animation
    if (drawable == null) {
        Image(
            painterResource(
                if (onDark) R.drawable.naje_loader_poster_dark else R.drawable.naje_loader_poster_light
            ),
            contentDescription = null,
            modifier = modifier,
        )
        return
    }
    AndroidView(
        modifier = modifier,
        factory = { ImageView(it).apply {
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            scaleType = ImageView.ScaleType.FIT_CENTER
        } },
        update = { view ->
            if (view.drawable !== drawable) view.setImageDrawable(drawable)
            if (!drawable.isRunning) drawable.start()
        },
        onReset = null,
        onRelease = { view -> drawable.stop(); view.setImageDrawable(null) },
    )
    DisposableEffect(drawable) { onDispose { drawable.stop() } }
}
