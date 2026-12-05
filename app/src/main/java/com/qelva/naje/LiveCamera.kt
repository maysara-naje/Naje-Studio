package com.qelva.naje

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.util.Size
import android.widget.Toast
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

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
                if (videoMode == "none") {
                    // Stop sharing must release the camera: unbind even though no new use cases bind.
                    runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() }
                    return@LaunchedEffect
                }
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

/** Loads the latest photo thumbnail from MediaStore if already readable; never requests extra permissions. */
private fun loadLatestGalleryThumb(ctx: Context): Bitmap? = runCatching {
    val cr = ctx.contentResolver
    val projection = arrayOf(MediaStore.Images.Media._ID)
    val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
    cr.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, null, null, sortOrder)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        val id = cursor.getLong(0)
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cr.loadThumbnail(uri, Size(160, 160), null)
        } else {
            cr.openInputStream(uri)?.use { stream ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }
    }
}.getOrNull()

/**
 * Full-screen in-app CameraX capture overlay (nov27-6a):
 * - Full-bleed edge-to-edge CameraX preview with tap-to-focus
 * - Big white round shutter centered at the bottom
 * - Flip camera (front/back), flash cycle (off/auto/on), gallery thumbnail button, and close X
 * - Captured JPEG returns a FileProvider Uri directly to the composer for upload with live progress
 */
@Composable
fun NajeFullScreenCamera(
    onCaptured: (uri: Uri, fileName: String) -> Unit,
    onOpenGallery: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val en = Lang.en

    var facingFront by remember { mutableStateOf(false) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var hasFlash by remember { mutableStateOf(false) }
    var hasFrontCamera by remember { mutableStateOf(true) }
    var capturing by remember { mutableStateOf(false) }
    var flashBlink by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    var galleryThumb by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(Unit) {
        galleryThumb = withContext(Dispatchers.IO) { loadLatestGalleryThumb(ctx) }
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(900L)
            focusPoint = null
        }
    }

    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() }
            captureExecutor.shutdown()
        }
    }

    LaunchedEffect(previewViewRef, facingFront) {
        val pv = previewViewRef ?: return@LaunchedEffect
        cameraError = null
        val fut = ProcessCameraProvider.getInstance(ctx)
        fut.addListener({
            val provider = runCatching { fut.get() }.getOrNull()
            if (provider == null) {
                cameraError = if (en) "Couldn't initialize the camera." else "ما قدرنا نشغّل الكاميرا."
                return@addListener
            }
            val backAvail = runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
            val frontAvail = runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
            hasFrontCamera = frontAvail && backAvail
            val selector = when {
                facingFront && frontAvail -> CameraSelector.DEFAULT_FRONT_CAMERA
                backAvail -> CameraSelector.DEFAULT_BACK_CAMERA
                frontAvail -> CameraSelector.DEFAULT_FRONT_CAMERA
                else -> {
                    cameraError = if (en) "No camera available on this device." else "لا توجد كاميرا متاحة على هذا الجهاز."
                    return@addListener
                }
            }
            val previewUseCase = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
            val effectiveFlash = if (facingFront) ImageCapture.FLASH_MODE_OFF else flashMode
            val captureUseCase = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(effectiveFlash)
                .build()
            runCatching {
                provider.unbindAll()
                val cam = provider.bindToLifecycle(owner, selector, previewUseCase, captureUseCase)
                boundCamera = cam
                imageCaptureRef = captureUseCase
                hasFlash = !facingFront && cam.cameraInfo.hasFlashUnit()
                if (!hasFlash) flashMode = ImageCapture.FLASH_MODE_OFF
            }.onFailure {
                cameraError = if (en) "Couldn't open the camera." else "ما قدرنا نفتح الكاميرا."
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    LaunchedEffect(flashMode, imageCaptureRef) {
        imageCaptureRef?.flashMode = if (hasFlash) flashMode else ImageCapture.FLASH_MODE_OFF
    }

    fun takePhoto() {
        val ic = imageCaptureRef ?: return
        if (capturing) return
        capturing = true
        flashBlink = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val outFile = runCatching {
            val dir = File(ctx.cacheDir, "cam").apply { mkdirs() }
            File(dir, "shot_${System.currentTimeMillis()}.jpg")
        }.getOrNull()
        if (outFile == null) {
            capturing = false
            flashBlink = false
            Toast.makeText(ctx, if (en) "Couldn't save photo." else "ما قدرنا نحفظ الصورة.", Toast.LENGTH_SHORT).show()
            return
        }
        val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
        ic.takePicture(
            opts,
            captureExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val uri = runCatching {
                        FileProvider.getUriForFile(ctx, ctx.packageName + ".files", outFile)
                    }.getOrNull()
                    ContextCompat.getMainExecutor(ctx).execute {
                        capturing = false
                        flashBlink = false
                        if (uri != null) {
                            onCaptured(uri, outFile.name)
                        } else {
                            Toast.makeText(ctx, if (en) "Couldn't save photo." else "ما قدرنا نحفظ الصورة.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    ContextCompat.getMainExecutor(ctx).execute {
                        capturing = false
                        flashBlink = false
                        Toast.makeText(ctx, if (en) "Capture failed, try again." else "فشل التقاط الصورة، حاول مجدداً.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }

    LaunchedEffect(flashBlink) {
        if (flashBlink) {
            delay(120L)
            flashBlink = false
        }
    }

    Dialog(
        onDismissRequest = { if (!capturing) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = !capturing,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            // Full-bleed CameraX live viewfinder
            AndroidView(
                factory = { c ->
                    PreviewView(c).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        previewViewRef = this
                    }
                },
                update = { previewViewRef = it },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val pv = previewViewRef ?: return@detectTapGestures
                            val cam = boundCamera ?: return@detectTapGestures
                            val pt = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(pt)
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            runCatching { cam.cameraControl.startFocusAndMetering(action) }
                            focusPoint = offset
                        }
                    },
            )

            // Tap-to-focus ring feedback
            focusPoint?.let { pt ->
                val ringPx = with(density) { 64.dp.toPx() }
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                (pt.x - ringPx / 2f).roundToInt(),
                                (pt.y - ringPx / 2f).roundToInt(),
                            )
                        }
                        .size(64.dp)
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                )
            }

            // Brief white flash feedback on shutter capture
            AnimatedVisibility(
                visible = flashBlink,
                enter = fadeIn(tween(40)),
                exit = fadeOut(tween(140)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.35f)))
            }

            // Camera initialization error fallback
            cameraError?.let { err ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(err, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                        ) {
                            Text(if (en) "Close" else "إغلاق", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Top gradient + Close X & Flash toggle
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.52f),
                                1f to Color.Transparent,
                            ),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Close X
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .pressScale(0.92f)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.46f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .clickable(enabled = !capturing, onClick = onDismiss)
                            .semantics {
                                role = Role.Button
                                contentDescription = if (en) "Close camera" else "إغلاق الكاميرا"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuX, null, Modifier.size(20.dp), tint = Color.White)
                    }

                    // Flash cycle button (Off -> Auto -> On)
                    val flashActive = hasFlash && flashMode != ImageCapture.FLASH_MODE_OFF
                    val flashIcon = when (if (hasFlash) flashMode else ImageCapture.FLASH_MODE_OFF) {
                        ImageCapture.FLASH_MODE_ON -> Icons.Outlined.FlashOn
                        ImageCapture.FLASH_MODE_AUTO -> Icons.Outlined.FlashAuto
                        else -> Icons.Outlined.FlashOff
                    }
                    val flashDesc = when (flashMode) {
                        ImageCapture.FLASH_MODE_ON -> if (en) "Flash on" else "الفلاش يعمل"
                        ImageCapture.FLASH_MODE_AUTO -> if (en) "Flash auto" else "فلاش تلقائي"
                        else -> if (en) "Flash off" else "الفلاش مغلق"
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .pressScale(0.92f)
                            .clip(CircleShape)
                            .background(if (flashActive) Color(0xFFFACC15).copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.46f))
                            .border(1.dp, Color.White.copy(alpha = if (flashActive) 0.35f else 0.16f), CircleShape)
                            .clickable(enabled = hasFlash && !capturing) {
                                flashMode = when (flashMode) {
                                    ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
                                    ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                                    else -> ImageCapture.FLASH_MODE_OFF
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            .semantics {
                                role = Role.Button
                                contentDescription = flashDesc
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = flashIcon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = when {
                                !hasFlash -> Color.White.copy(alpha = 0.35f)
                                flashActive -> Color.Black
                                else -> Color.White
                            },
                        )
                    }
                }

                // Bottom gradient + Gallery thumb · Big white round shutter · Flip camera
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.65f),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Gallery thumbnail button -> opens PickVisualMedia gallery
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .pressScale(0.92f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.48f))
                            .border(1.8.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                            .clickable(enabled = !capturing) {
                                onDismiss()
                                onOpenGallery()
                            }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (en) "Open photo gallery" else "فتح معرض الصور"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val thumb = galleryThumb
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(22.dp), tint = Color.White)
                        }
                    }

                    // Big white round shutter centered at bottom (matching reference 33.jpg)
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .pressScale(0.90f)
                            .clip(CircleShape)
                            .border(3.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(enabled = !capturing && cameraError == null) { takePhoto() }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (en) "Take photo" else "التقاط صورة"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (capturing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = Color.Black,
                                strokeWidth = 2.5.dp,
                            )
                        }
                    }

                    // Flip camera button
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .pressScale(0.92f)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable(enabled = hasFrontCamera && !capturing) {
                                facingFront = !facingFront
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (en) "Flip camera" else "تبديل الكاميرا"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Cameraswitch,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = if (hasFrontCamera) Color.White else Color.White.copy(alpha = 0.35f),
                        )
                    }
                }
            }
        }
    }
}
