package com.qelva.naje

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun NajeThinkingLoop(size: Dp, modifier: Modifier = Modifier, stillOverride: Boolean = false) {
    val still = stillOverride || LocalStill.current || reducedMotion() || !MotionClock.foreground
    val description = if (Lang.en) "Naje is thinking" else "ناجي يفكّر"
    Box(modifier.size(size).clip(RoundedCornerShape(20)).background(Color.Black)
        .semantics { contentDescription = description }) {
        if (!still && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            AnimatedThinkingWebp(Modifier.matchParentSize())
        } else {
            ThinkingPoster(Modifier.matchParentSize())
        }
    }
}

@Composable
private fun ThinkingPoster(modifier: Modifier) {
    Image(painterResource(R.drawable.naje_thinking_poster), contentDescription = null, modifier = modifier)
}

@RequiresApi(Build.VERSION_CODES.P)
@Composable
private fun AnimatedThinkingWebp(modifier: Modifier) {
    val resources = LocalContext.current.resources
    val animation by produceState<AnimatedImageDrawable?>(null, resources) {
        value = withContext(Dispatchers.IO) {
            try {
                (ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, R.drawable.naje_thinking_loop))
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
        ThinkingPoster(modifier)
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
