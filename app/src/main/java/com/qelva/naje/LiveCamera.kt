package com.qelva.naje

import android.util.Base64
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/**
 * G5-023: Live Camera / Screen Share PiP Preview (1:1 port of NajeLiveCallOverlay.tsx lines 1194-1230).
 * Fixed top-left aspect-[3/4] rounded-2xl bg-zinc-950 border-white/15 shadow-2xl, object-cover preview,
 * 60ms delayed camera bind/play, top X (close) + RefreshCw (flip) buttons, bottom live label pill.
 */
@Composable
fun LiveCameraTile(
    onFrame: (String) -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
    facingFront: Boolean = false,
    videoMode: String = "camera",
    onClose: (() -> Unit)? = null,
    onFlip: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val isCamera = videoMode == "camera"
    val bottomLabel = if (isCamera) {
        if (Lang.en) "Live camera" else "الكاميرا المباشرة"
    } else {
        if (Lang.en) "Screen share" else "مشاركة الشاشة"
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 24.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.45f),
            )
            .clip(shape)
            .background(Color(0xFF09090B))
            .border(1.dp, Color.White.copy(alpha = 0.15f), shape),
    ) {
        if (preview || !isCamera) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (isCamera) {
                        if (Lang.en) "Camera preview" else "معاينة الكاميرا"
                    } else {
                        if (Lang.en) "Screen share" else "مشاركة الشاشة"
                    },
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            val ctx = LocalContext.current
            val owner = LocalLifecycleOwner.current
            val exec = remember { Executors.newSingleThreadExecutor() }
            var last by remember { mutableLongStateOf(0L) }
            var pvRef by remember { mutableStateOf<PreviewView?>(null) }

            DisposableEffect(Unit) {
                onDispose {
                    runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() }
                    exec.shutdown()
                }
            }

            // 60ms delayed camera bind/play matching NajeLiveCallOverlay.tsx setTimeout(..., 60)
            // G5-038: Capture frame only when videoMode is active, scaled to maxDim=768px and compressed as JPEG at 75% (0.75) quality.
            val currentVideoMode by rememberUpdatedState(videoMode)
            LaunchedEffect(pvRef, facingFront, videoMode) {
                val view = pvRef ?: return@LaunchedEffect
                if (videoMode == "none") return@LaunchedEffect
                delay(60L)
                val fut = ProcessCameraProvider.getInstance(ctx)
                fut.addListener({
                    val p = runCatching { fut.get() }.getOrNull() ?: return@addListener
                    val pv = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                    val an = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    an.setAnalyzer(exec) { img ->
                        val now = System.currentTimeMillis()
                        if (currentVideoMode != "none" && now - last >= 1000) {
                            last = now
                            runCatching {
                                val rawBm = img.toBitmap()
                                val rot = img.imageInfo.rotationDegrees
                                val rotated = if (rot != 0) {
                                    android.graphics.Bitmap.createBitmap(
                                        rawBm, 0, 0, rawBm.width, rawBm.height,
                                        android.graphics.Matrix().apply { postRotate(rot.toFloat()) },
                                        true,
                                    )
                                } else rawBm
                                val maxDim = 768f
                                val w = rotated.width.takeIf { it > 0 } ?: 640
                                val h = rotated.height.takeIf { it > 0 } ?: 480
                                val scale = minOf(1f, maxDim / maxOf(w, h).toFloat())
                                val targetW = kotlin.math.round(w * scale).toInt().coerceAtLeast(1)
                                val targetH = kotlin.math.round(h * scale).toInt().coerceAtLeast(1)
                                val out = if (scale < 1f) {
                                    android.graphics.Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
                                } else rotated
                                val bos = ByteArrayOutputStream()
                                out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, bos)
                                onFrame(Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP))
                            }
                        }
                        img.close()
                    }
                    val selector = if (facingFront) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    runCatching {
                        p.unbindAll()
                        p.bindToLifecycle(owner, selector, pv, an)
                    }
                }, ContextCompat.getMainExecutor(ctx))
            }

            AndroidView(
                factory = { c ->
                    PreviewView(c).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        pvRef = this
                    }
                },
                update = { pvRef = it },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top controls: X (close) on left, RefreshCw (flip) on right (matches web absolute top-2 inset-x-2)
        if (onClose != null || (isCamera && onFlip != null)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 8.dp, start = 8.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onClose != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .pressScale(0.92f)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.60f))
                                .clickable(onClick = onClose)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = if (Lang.en) "Stop sharing" else "إيقاف المشاركة"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuX, null, Modifier.size(14.dp), tint = Color.White)
                        }
                    } else {
                        Spacer(Modifier.size(28.dp))
                    }
                    if (isCamera && onFlip != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .pressScale(0.92f)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.60f))
                                .clickable(onClick = onFlip)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = if (Lang.en) "Flip camera" else "تبديل الكاميرا"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuRefreshCw, null, Modifier.size(14.dp), tint = Color.White)
                        }
                    }
                }
            }
        }

        // Bottom live label pill (matches web absolute bottom-2 inset-x-2 text-center)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 8.dp, start = 8.dp, end = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = bottomLabel,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.60f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}
