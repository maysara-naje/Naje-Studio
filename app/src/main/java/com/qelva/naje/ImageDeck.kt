package com.qelva.naje

import android.content.Intent

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** data:…;base64 → bytes (Coil 2 can't load data URIs); missing/invalid base64 falls back to the raw string. Pure: unit-tested. */
internal fun deckImageData(norm: String): Any =
    if (norm.startsWith("data:")) deckImageBytes(norm) ?: norm else norm

/** data: URL → MIME (e.g. `data:image/png;base64,…` → `image/png`); anything else → `image/jpeg`. */
internal fun deckImageMime(u: String): String {
    if (!u.startsWith("data:")) return "image/jpeg"
    val mime = u.substringAfter("data:").substringBefore(',').substringBefore(';').trim()
    return if ('/' in mime) mime else "image/jpeg"
}

/** data: URL → decoded bytes, or null when missing/invalid (empty decodes count as invalid). */
internal fun deckImageBytes(u: String): ByteArray? {
    if (!u.startsWith("data:")) return null
    return runCatching { android.util.Base64.decode(u.substringAfter(","), android.util.Base64.DEFAULT).takeIf { it.isNotEmpty() } }.getOrNull()
}

/** MIME → safe file extension; unknown → `jpg`. */
internal fun deckImageExt(mime: String): String =
    mime.substringAfter('/').substringBefore(';').substringBefore('+').trim().lowercase()
        .takeIf { it.length in 2..5 && it.all { c -> c.isLetterOrDigit() } } ?: "jpg"

/** Materializes [u] as a temp image file under cacheDir/shared for FileProvider sharing.
 * data: URLs are decoded; same-API http(s) URLs are downloaded with the session token
 * (covers /api/media-blob temp links a recipient could never open); anything else → null. */
internal suspend fun deckCacheImage(ctx: android.content.Context, u: String): Pair<java.io.File, String>? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }
        if (u.startsWith("data:")) {
            val bytes = deckImageBytes(u) ?: error("bad-base64")
            val mime = deckImageMime(u)
            val f = java.io.File(dir, "naje-deck-${System.currentTimeMillis()}.${deckImageExt(mime)}")
            f.writeBytes(bytes)
            f to mime
        } else {
            val base = BuildConfig.API_BASE.trimEnd('/')
            if (!u.startsWith(base)) error("external")
            val f = java.io.File(dir, "naje-deck-${System.currentTimeMillis()}.jpg")
            Backend.downloadGet(u.removePrefix(base).ifBlank { "/" }, f)
            f to "image/*"
        }
    }.getOrNull()
}

/** Saves [u] into Downloads via MediaStore. data: URLs are decoded; same-API http(s) URLs are
 * downloaded with the session token first. Returns false when nothing could be saved. */
internal suspend fun deckSaveToDownloads(ctx: android.content.Context, u: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val dir = java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }
        val mime: String
        val src: java.io.File
        if (u.startsWith("data:")) {
            val bytes = deckImageBytes(u) ?: error("bad-base64")
            mime = deckImageMime(u)
            src = java.io.File(dir, "naje-save-${System.currentTimeMillis()}.${deckImageExt(mime)}").apply { writeBytes(bytes) }
        } else {
            val base = BuildConfig.API_BASE.trimEnd('/')
            if (!u.startsWith(base)) error("external")
            mime = "image/jpeg"
            src = java.io.File(dir, "naje-save-${System.currentTimeMillis()}.jpg")
            Backend.downloadGet(u.removePrefix(base).ifBlank { "/" }, src)
        }
        try {
            val safeName = "naje-image-${System.currentTimeMillis()}.${deckImageExt(mime)}"
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
                    put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("insert")
                ctx.contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } } ?: error("write")
                values.clear()
                values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                ctx.contentResolver.update(uri, values, null, null)
            } else {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime)
                }
                val uri = ctx.contentResolver.insert(android.provider.MediaStore.Files.getContentUri("external"), values) ?: error("insert")
                ctx.contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } } ?: error("write")
            }
            true
        } finally {
            runCatching { src.delete() }
        }
    }.getOrDefault(false)
}

/** data:…;base64 → bytes (Coil 2 can't load data URIs); normalizes relative /api/ paths; ImageRequest with display-size hint & optional crossfade. */
@Composable fun imageModel(u: String, px: Int = 0, crossfade: Boolean = true): Any {
    val norm = remember(u) { normalizeMediaUrl(u) }
    val sizePx = if (px > 0) px else with(androidx.compose.ui.platform.LocalDensity.current) { 420.dp.roundToPx() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember(norm, sizePx, crossfade) {
        coil.request.ImageRequest.Builder(ctx)
            .data(deckImageData(norm))
            .memoryCacheKey(norm.hashCode().toString())
            .size(sizePx)
            .crossfade(if (crossfade) 220 else 0)
            .build()
    }
}

/**
 * A message with 2+ images becomes a physical deck: the top card follows the finger (tilting with the drag), and a fling past
 * ~28% of its width throws it off with a spring, sliding it to the back while the next card settles forward. Back cards peek out,
 * slightly rotated/offset. Tap → fullscreen pager. Counter + position dots under the stack. Single images keep the normal view.
 */
@Composable fun ImageDeck(urls: List<String>, alignEnd: Boolean = false, width: androidx.compose.ui.unit.Dp = 260.dp) {
    val n = urls.size; var top by remember(urls) { mutableIntStateOf(0) }
    val dx = remember { Animatable(0f) }; val scope = rememberCoroutineScope(); val hap = LocalHapticFeedback.current
    val wPx = with(LocalDensity.current) { width.toPx() }; var viewer by remember { mutableStateOf<Int?>(null) }
    val settle = remember { Animatable(1f) }
    val topHover = remember { MutableInteractionSource() }
    val topHovered by topHover.collectIsHoveredAsState()
    var topPressed by remember(urls, top) { mutableStateOf(false) }
    val calm = reducedMotion()
    // G4-078: group-hover:scale-105 transition duration-300 on the active deck image card
    val topImgScale by animateFloatAsState(
        targetValue = if (topHovered || topPressed) 1.05f else 1f,
        animationSpec = tween(durationMillis = if (calm) 1 else 300, easing = FastOutSlowInEasing),
        label = "deckImgScale",
    )
    fun advance(dir: Int) = scope.launch {
        hap.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        dx.animateTo(dir * wPx * 1.25f, spring(dampingRatio = .82f, stiffness = 420f))
        top = (top + 1) % n; dx.snapTo(0f); settle.snapTo(0f)
        settle.animateTo(1f, spring(dampingRatio = .55f, stiffness = 380f))
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Box(Modifier.width(width + 22.dp).height(width * 1.12f + 18.dp), contentAlignment = Alignment.Center) {
            val depth = minOf(n, 3)
            for (layer in depth - 1 downTo 0) {
                val idx = (top + layer) % n
                Box(Modifier.size(width, width * 1.12f).graphicsLayer {
                        // Read in the draw phase, not composition: dragging must not recompose every card per frame.
                        val p = (kotlin.math.abs(dx.value) / wPx).coerceIn(0f, 1f)
                        // a back card moves one step forward as the top card is dragged away (and springs in after the throw)
                        val eff = if (layer == 0) 0f else (layer - p - (1f - settle.value) * 0f).coerceAtLeast(0f)
                        val rot = if (layer == 0) dx.value / wPx * 14f else (if (idx % 2 == 0) 1 else -1) * (2.6f * eff + 1.2f * (1 - settle.value))
                        translationX = if (layer == 0) dx.value else (if (idx % 2 == 0) 1 else -1) * 9f * eff * density
                        translationY = if (layer == 0) (1f - settle.value) * 10f * density else -7f * eff * density
                        rotationZ = rot; val s = 1f - .045f * eff; scaleX = s; scaleY = s
                        alpha = if (layer == 0) 1f else (1f - .18f * eff) }
                    .shadow(if (layer == 0) 10.dp else 3.dp, RoundedCornerShape(18.dp), clip = false)
                    .clip(RoundedCornerShape(18.dp)).background(Raised).border(1.dp, Line, RoundedCornerShape(18.dp))
                    .then(if (layer == 0) Modifier.hoverable(topHover).pointerInput(urls, top) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                topPressed = ev.changes.any { it.pressed }
                            }
                        }
                    }.pointerInput(urls, top) {
                        detectHorizontalDragGestures(onDragEnd = {
                            topPressed = false
                            if (kotlin.math.abs(dx.value) > wPx * .28f) advance(if (dx.value > 0) 1 else -1)
                            else scope.launch { dx.animateTo(0f, spring(dampingRatio = .5f, stiffness = 500f)) } },
                            onDragCancel = { topPressed = false; scope.launch { dx.animateTo(0f, spring()) } }) { ch, d -> ch.consume(); scope.launch { dx.snapTo(dx.value + d) } }
                    }.pointerInput(urls, top) { detectTapGestures(onDoubleTap = { viewer = top }, onTap = { viewer = top }) } else Modifier)) {
                    AsyncImage(
                        imageModel(urls[idx]),
                        null,
                        Modifier
                            .fillMaxSize()
                            .then(if (layer == 0) Modifier.graphicsLayer { scaleX = topImgScale; scaleY = topImgScale } else Modifier)
                            .background(Raised)
                            .inkWipe(urls[idx]),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
        Row(Modifier.padding(top = 6.dp, start = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Collections, null, Modifier.size(15.dp), tint = Muted); Spacer(Modifier.width(6.dp))
            Text(if (Lang.en) "$n images" else "$n " + (if (n in 3..10) "صور" else "صورة"), fontSize = 12.sp, color = Muted)
            Spacer(Modifier.width(10.dp))
            repeat(minOf(n, 8)) { i -> val on = i == top % 8
                val w by animateDpAsState(if (on) 14.dp else 5.dp, spring(dampingRatio = .6f), label = "dot")
                Box(Modifier.padding(horizontal = 2.dp).size(w, 5.dp).clip(RoundedCornerShape(3.dp)).background(if (on) Ink else Line)) }
        }
    }
    viewer?.let { start -> DeckViewer(urls, start) { viewer = null } }
}

@Composable fun DeckViewer(urls: List<String>, start: Int, dismiss: () -> Unit) = androidx.compose.ui.window.Dialog(dismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
    val cleanUrls = remember(urls) { urls.map(::normalizeMediaUrl).filter { it.isNotBlank() } }
    if (cleanUrls.isEmpty()) { LaunchedEffect(Unit) { dismiss() }; return@Dialog }
    val ps = rememberPagerState(start.coerceIn(0, cleanUrls.lastIndex)) { cleanUrls.size }; val ctx = LocalContext.current
    var editing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var ioBusy by remember { mutableStateOf(false) }
    fun toast(msg: String) = android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
    // Shares the actual image file via FileProvider (data: URLs are decoded, API URLs re-downloaded
    // with the session token); falls back to sharing link text only for external URLs.
    fun shareImage(u: String) {
        if (ioBusy) return
        ioBusy = true
        scope.launch {
            try {
                val cached = deckCacheImage(ctx, u)
                if (cached != null) {
                    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", cached.first)
                    runCatching {
                        ctx.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType(cached.second).putExtra(Intent.EXTRA_STREAM, uri)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                if (Lang.en) "Share" else "مشاركة",
                            ),
                        )
                    }.onFailure { toast(if (Lang.en) "Couldn't share this image" else "تعذّر مشاركة الصورة") }
                } else if (!u.startsWith("data:")) {
                    runCatching {
                        ctx.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, u),
                                if (Lang.en) "Share" else "مشاركة",
                            ),
                        )
                    }.onFailure { toast(if (Lang.en) "Couldn't share this image" else "تعذّر مشاركة الصورة") }
                } else {
                    // A data: URL that can't be materialized must never be shared as raw
                    // Base64 text (useless to the recipient, risks TransactionTooLarge).
                    toast(if (Lang.en) "Couldn't share this image" else "تعذّر مشاركة الصورة")
                }
            } finally {
                ioBusy = false
            }
        }
    }
    // Saves data: images too (MediaStore); external links keep the platform downloader.
    fun saveImage(u: String) {
        if (ioBusy) return
        if (!u.startsWith("data:") && !u.startsWith(BuildConfig.API_BASE.trimEnd('/'))) {
            download(ctx, u)
            return
        }
        ioBusy = true
        scope.launch {
            try {
                val ok = deckSaveToDownloads(ctx, u)
                toast(if (ok) (if (Lang.en) "Saved to Downloads" else "انحفظ بالتنزيلات") else (if (Lang.en) "Couldn't save this image" else "تعذّر حفظ الصورة"))
            } finally {
                ioBusy = false
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(ps, Modifier.fillMaxSize()) { i -> AsyncImage(imageModel(cleanUrls[i], px = 1600, crossfade = false), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        Row(Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(8.dp)) {
            IconButton({ editing = true }) { Icon(Icons.Outlined.Edit, if (Lang.en) "Edit" else "تعديل", tint = Color.White) }
            IconButton({ saveImage(cleanUrls[ps.currentPage]) }, enabled = !ioBusy) { Icon(Icons.Outlined.Download, if (Lang.en) "Save" else "حفظ", tint = Color.White) }
            IconButton({ shareImage(cleanUrls[ps.currentPage]) }, enabled = !ioBusy) { Icon(Icons.Outlined.Share, if (Lang.en) "Share" else "مشاركة", tint = Color.White) }
            IconButton(dismiss) { Icon(Icons.Outlined.Close, null, tint = Color.White) } }
        Text("${ps.currentPage + 1} / ${cleanUrls.size}", Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp), color = Color.White, fontSize = 13.sp)
    }
    if (editing) ImageStudio(cleanUrls[ps.currentPage], { editing = false })
}
