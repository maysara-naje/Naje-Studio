package com.qelva.naje

import android.util.Base64
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/** f25 camera call: live preview in a 16dp frame; one downscaled JPEG per second goes to the call (metered server-side as video input). */
@Composable fun LiveCameraTile(onFrame: (String) -> Unit, modifier: Modifier = Modifier, preview: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    if (preview) { Box(modifier.clip(shape).background(W.zinc100).border(1.dp, W.line, shape), contentAlignment = Alignment.Center) {
        Text(if (Lang.en) "Camera preview" else "معاينة الكاميرا", color = W.muted, fontSize = 12.sp) }; return }
    val ctx = LocalContext.current; val owner = LocalLifecycleOwner.current
    val exec = remember { Executors.newSingleThreadExecutor() }
    var last by remember { mutableLongStateOf(0L) }
    DisposableEffect(Unit) { onDispose { runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() }; exec.shutdown() } }
    AndroidView({ c -> PreviewView(c).apply { scaleType = PreviewView.ScaleType.FILL_CENTER
        val fut = ProcessCameraProvider.getInstance(c)
        fut.addListener({ val p = fut.get()
            val pv = Preview.Builder().build().also { it.surfaceProvider = surfaceProvider }
            val an = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            an.setAnalyzer(exec) { img -> val now = System.currentTimeMillis()
                if (now - last >= 1000) { last = now
                    runCatching { val bm = img.toBitmap(); val sc = 640f / maxOf(bm.width, bm.height)
                        val small = if (sc < 1f) android.graphics.Bitmap.createScaledBitmap(bm, (bm.width * sc).toInt(), (bm.height * sc).toInt(), true) else bm
                        val rot = img.imageInfo.rotationDegrees; val out = if (rot != 0) android.graphics.Bitmap.createBitmap(small, 0, 0, small.width, small.height, android.graphics.Matrix().apply { postRotate(rot.toFloat()) }, true) else small
                        val bos = ByteArrayOutputStream(); out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 60, bos)
                        onFrame(Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)) } }
                img.close() }
            runCatching { p.unbindAll(); p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, pv, an) }
        }, ContextCompat.getMainExecutor(c)) } }, modifier.clip(shape).border(1.dp, W.line, shape))
}
