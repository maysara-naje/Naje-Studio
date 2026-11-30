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
import kotlinx.coroutines.launch

/** data:…;base64 → bytes (Coil 2 can't load data URIs); normalizes relative /api/ paths; ImageRequest with display-size hint & optional crossfade. */
@Composable fun imageModel(u: String, px: Int = 0, crossfade: Boolean = true): Any {
    val norm = normalizeMediaUrl(u)
    val sizePx = if (px > 0) px else with(androidx.compose.ui.platform.LocalDensity.current) { 420.dp.roundToPx() }
    val data: Any = if (norm.startsWith("data:")) runCatching { android.util.Base64.decode(norm.substringAfter(","), android.util.Base64.DEFAULT) }.getOrDefault(norm) else norm
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return coil.request.ImageRequest.Builder(ctx).data(data).size(sizePx).crossfade(if (crossfade) 220 else 0).build()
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
                val p = (kotlin.math.abs(dx.value) / wPx).coerceIn(0f, 1f)
                // a back card moves one step forward as the top card is dragged away (and springs in after the throw)
                val eff = if (layer == 0) 0f else (layer - p - (1f - settle.value) * 0f).coerceAtLeast(0f)
                val rot = if (layer == 0) dx.value / wPx * 14f else (if (idx % 2 == 0) 1 else -1) * (2.6f * eff + 1.2f * (1 - settle.value))
                Box(Modifier.size(width, width * 1.12f).graphicsLayer {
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
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(ps, Modifier.fillMaxSize()) { i -> AsyncImage(imageModel(cleanUrls[i], px = 1600, crossfade = false), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        Row(Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(8.dp)) {
            IconButton({ editing = true }) { Icon(Icons.Outlined.Edit, if (Lang.en) "Edit" else "تعديل", tint = Color.White) }
            if (!cleanUrls[ps.currentPage].startsWith("data:")) IconButton({ download(ctx, cleanUrls[ps.currentPage]) }) { Icon(Icons.Outlined.Download, if (Lang.en) "Save" else "حفظ", tint = Color.White) }
            IconButton({
                val u = cleanUrls[ps.currentPage]
                runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, u), if (Lang.en) "Share" else "مشاركة")) }
            }) { Icon(Icons.Outlined.Share, if (Lang.en) "Share" else "مشاركة", tint = Color.White) }
            IconButton(dismiss) { Icon(Icons.Outlined.Close, null, tint = Color.White) } }
        Text("${ps.currentPage + 1} / ${cleanUrls.size}", Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp), color = Color.White, fontSize = 13.sp)
    }
    if (editing) ImageStudio(cleanUrls[ps.currentPage], { editing = false })
}
