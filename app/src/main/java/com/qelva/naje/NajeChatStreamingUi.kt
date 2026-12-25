package com.qelva.naje

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InputStreamReader
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.exp
import kotlin.math.roundToInt


/* ============================================================================
 * Smooth stream reveal + pinned auto-scroll (shared by every streaming chat)
 *
 * Root causes fixed here:
 * - Server chunks arrive in uneven blocks; painting each block at once made
 *   the reply jump. The reveal below drains whatever has arrived over a few
 *   frames (a fifth of the backlog per frame, at least one char), so text
 *   flows char by char at natural speed and never lags the stream by more
 *   than ~100ms. It does not slow the stream down: a big backlog reveals in
 *   proportionally bigger steps, and a finished reply shows in full at once.
 * - Scroll follow used animateScrollToItem(last) (+ a huge scrollBy) on every
 *   delta: that animates to the TOP of the last item, gets cancelled and
 *   restarted by the next delta, and hijacked the reader. FollowChatStream
 *   instead tracks "pinned to bottom": while pinned it nudges the list by
 *   exactly the overflow the new text created; the moment the reader scrolls
 *   up it lets go, and it re-pins when they return to the bottom.
 * ============================================================================ */

/** Reveals [target] smoothly while [streaming]; full text immediately otherwise. */
@Composable
fun rememberSmoothStreamText(target: String, streaming: Boolean, key: Any? = Unit): String {
    val still = LocalStill.current || reducedMotion()
    var shown by remember(key) { mutableStateOf(if (streaming && !still) "" else target) }
    val latest by rememberUpdatedState(target)
    LaunchedEffect(key, streaming, still) {
        if (!streaming || still) {
            shown = latest
            return@LaunchedEffect
        }
        while (true) {
            val t = latest
            when {
                // replaceContent / shrink / divergent rewrite: snap, never rewind char by char.
                !t.startsWith(shown) -> shown = t
                shown.length < t.length -> {
                    val pending = t.length - shown.length
                    var step = maxOf(1, (pending + 4) / 5)
                    // Never split a surrogate pair across frames.
                    val cut = shown.length + step
                    if (cut < t.length && t[cut - 1].isHighSurrogate()) step += 1
                    shown = t.substring(0, minOf(t.length, shown.length + step))
                }
            }
            withFrameNanos { }
        }
    }
    return if (streaming && !still) shown else target
}

/** Instant scroll to the very bottom (end of the last item, not its top). */
suspend fun LazyListState.scrollToBottom() {
    val total = layoutInfo.totalItemsCount
    if (total == 0) return
    scrollToItem(total - 1)
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull { it.index == total - 1 } ?: return
    val overflow = (last.offset + last.size) - info.viewportEndOffset
    if (overflow > 0) scrollBy(overflow.toFloat())
}

/** Animated scroll to the very bottom, for explicit "jump to latest" taps. */
suspend fun LazyListState.animateScrollToBottom() {
    val total = layoutInfo.totalItemsCount
    if (total == 0) return
    val visibleLast = layoutInfo.visibleItemsInfo.lastOrNull { it.index == total - 1 }
    if (visibleLast == null) animateScrollToItem(total - 1)
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull { it.index == total - 1 } ?: return
    val overflow = (last.offset + last.size) - info.viewportEndOffset
    if (overflow > 0) animateScrollBy(overflow.toFloat())
}

/**
 * Keeps [list] glued to the bottom while the reader is at the bottom.
 * [forceKey] changing (the reader just sent a message) re-pins and follows.
 * Scrolling up to read releases the pin until the reader returns to the end.
 */
@Composable
fun FollowChatStream(list: LazyListState, forceKey: Any? = null) {
    var pinned by remember(list) { mutableStateOf(true) }
    var following by remember(list) { mutableStateOf(false) }
    LaunchedEffect(forceKey) { if (forceKey != null) pinned = true }
    // Pin state follows the reader: at the end = pinned; a reader-driven
    // scroll with more content below = released. Our own follow nudges and
    // content growth alone never release the pin.
    LaunchedEffect(list) {
        snapshotFlow { Triple(list.isScrollInProgress, list.canScrollForward, following) }
            .collect { (scrolling, canForward, ours) ->
                if (!canForward) pinned = true
                else if (scrolling && !ours) pinned = false
            }
    }
    LaunchedEffect(list) {
        snapshotFlow { list.layoutInfo }.collect { info ->
            if (!pinned || following || list.isScrollInProgress) return@collect
            val total = info.totalItemsCount
            if (total == 0) return@collect
            val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return@collect
            following = true
            try {
                if (lastVisible.index < total - 1) {
                    list.scrollToBottom()
                } else {
                    val overflow = (lastVisible.offset + lastVisible.size) - info.viewportEndOffset
                    if (overflow > 0) list.scrollBy(overflow.toFloat())
                }
            } finally {
                following = false
            }
        }
    }
}

/* ============================================================================
 * G3-050: NAJE THINKING BADGE (NajeThinkingBadge.tsx + NajeSpinner.tsx + CSS)
 * ============================================================================ */

/**
 * Port of `NajeSpinner.tsx` + `naje-loader-signature.svg` + `.naje-n-pulse`.
 * Renders the 48x48 orbital indigo ring with counter-rotating gold 4-point star.
 */
@Composable
fun NajeSpinner(
    size: Dp = 16.dp,
    pulse: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val still = LocalStill.current || reducedMotion()
    val dark = IsDark
    val inf = rememberInfiniteTransition(label = "najeSpinner")
    val ringRot by inf.animateFloat(
        initialValue = 0f,
        targetValue = if (still) 0f else 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "ringRot",
    )
    val starRot by inf.animateFloat(
        initialValue = 0f,
        targetValue = if (still) 0f else -360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "starRot",
    )
    val pulseScale by inf.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "nPulseScale",
    )
    val pulseAlpha by inf.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "nPulseAlpha",
    )
    val trackColor = if (dark) Color(0xFF3A3A3A) else Color(0xFFE2E8F0)

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (pulse && !still && !dark) {
                    scaleX = pulseScale
                    scaleY = pulseScale
                    alpha = pulseAlpha
                }
            },
    ) {
        val k = this.size.minDimension / 48f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val radius = 17f * k
        drawCircle(
            color = trackColor,
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = 3f * k),
        )
        rotate(degrees = ringRot, pivot = Offset(cx, cy)) {
            drawArc(
                brush = if (dark) SolidColor(Color(0xFFAFAFAF)) else Brush.linearGradient(
                    colors = listOf(Color(0xFF818CF8), Color(0xFF7C3AED)),
                    start = Offset(cx - radius, cy - radius),
                    end = Offset(cx + radius, cy + radius),
                ),
                startAngle = 0f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 3.5f * k, cap = StrokeCap.Round),
            )
        }
        rotate(degrees = starRot, pivot = Offset(cx, cy)) {
            val s = 0.5f * k
            val star = Path().apply {
                moveTo(cx, cy - 16f * s)
                lineTo(cx + 2f * s, cy - 8f * s)
                lineTo(cx + 10f * s, cy)
                lineTo(cx + 2f * s, cy + 8f * s)
                lineTo(cx, cy + 16f * s)
                lineTo(cx - 2f * s, cy + 8f * s)
                lineTo(cx - 10f * s, cy)
                lineTo(cx - 2f * s, cy - 8f * s)
                close()
            }
            drawPath(
                path = star,
                brush = if (dark) SolidColor(Color.White) else Brush.linearGradient(
                    colors = listOf(Color(0xFFFCD34D), Color(0xFFF59E0B)),
                    start = Offset(cx - 10f * s, cy - 16f * s),
                    end = Offset(cx + 10f * s, cy + 16f * s),
                ),
            )
        }
    }
}

/**
 * Port of `.naje-thinking-shimmer` (`index.css:1143-1187`):
 * 90deg linear gradient sliding smoothly over 2.8s ease-in-out with terracotta highlight `#D96548`.
 */
@Composable
fun NajeThinkingShimmerText(
    text: String,
    active: Boolean = true,
    fontSize: TextUnit = 12.sp,
    lineHeight: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight = FontWeight.SemiBold,
    staticColor: Color = if (IsDark) Color(0xFFAFAFAF) else Color(0xFF71717A),
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val still = LocalStill.current || reducedMotion()
    if (!active || still || dark) {
        Text(
            text = text,
            color = staticColor,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow,
            style = TextStyle(textDirection = TextDirection.Content),
            modifier = modifier,
        )
        return
    }
    val inf = rememberInfiniteTransition(label = "najeShimmerText")
    val shift by inf.animateFloat(
        initialValue = 1.2f,
        targetValue = -1.2f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing)),
        label = "shimmerPos",
    )
    val base = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val ink = if (dark) Color(0xFFFAF9F5) else Color(0xFF141413)
    val terra = Color(0xFFD96548)
    val spanPx = with(LocalDensity.current) { 220.dp.toPx() }
    val startX = shift * spanPx
    val brush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to base,
            0.45f to ink,
            0.55f to terra,
            1.0f to base,
        ),
        start = Offset(startX, 0f),
        end = Offset(startX + spanPx, 0f),
    )
    Text(
        text = text,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        style = TextStyle(
            brush = brush,
            textDirection = TextDirection.Content,
        ),
        modifier = modifier,
    )
}

/**
 * G3-050: Port of `NajeThinkingBadge.tsx` — headline first, thinking
 * loader under it, theme-aware with no card or frame.
 */
@Composable
fun NajeThinkingBadge(
    label: String = Loc.pick("عم يفكّر", "Thinking"),
    subLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    Column(
        modifier = modifier.padding(vertical = 4.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NajeThinkingShimmerText(
                text = label,
                active = true,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = "· $subLabel",
                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(textDirection = TextDirection.Content),
                )
            }
        }
        NajeThinking(size = 38.dp, interactive = false)
    }
}

/* ============================================================================
 * G3-051: NAJE REASONING INDICATOR (NajeReasoningIndicator.tsx full port)
 * ============================================================================ */

enum class TimelineNodeKind { THOUGHT, FILE, STEP }

data class ParsedTimelineNode(
    val id: String,
    val kind: TimelineNodeKind,
    val title: String? = null,
    val text: String,
    val fileName: String? = null,
)

private val HEADING_BOLD_RE = Regex("^\\*\\*(.+?)\\*\\*[:：]?$")
private val HEADING_HASH_RE = Regex("^#{1,6}\\s+(.+)$")
private val FILE_CREATING_RE = Regex("(?:Creating|إنشاء ملف|كتابة ملف)\\s+`?([a-zA-Z0-9_\\-.]+\\.[a-zA-Z0-9]+)`?", RegexOption.IGNORE_CASE)
private val FILE_EXT_RE = Regex("\\b([a-zA-Z0-9_\\-]+\\.(?:html|tsx|ts|css|js|py|json|md))\\b")
private val HTML_TITLE_RE = Regex("<title>([^<]{1,40})</title>", RegexOption.IGNORE_CASE)
private val WEB_SEARCH_HINT_RE = Regex("search|بحث|مواقع|ويب|github|وثائق", RegexOption.IGNORE_CASE)

/**
 * Finding 12: strict i18n-key shape (no spaces, at least one dot).
 * Plain live-activity sentences ("جاري تحليل الطلب.", "Thinking...", "Reading index.html")
 * must NOT be treated as translation keys.
 */
internal val I18N_KEY_RE = Regex("^[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+$")

/**
 * Finding 2: `JSONObject.optString` returns the literal "null" for JSON null.
 * Null-safe, blank-safe accessor — use it for every optional string field
 * (`error`, `type`, `status`, `code`, `stepLabel`, `text`, ...).
 */
private fun JSONObject.optNonBlankString(key: String): String? =
    if (has(key) && !isNull(key)) optString(key, "").takeIf { it.isNotBlank() } else null

/** Finding 13: honest simulated glide used while `simulate == true` (15% -> ~90%, asymptotic). */
internal fun simulateProgressAt(elapsedMs: Long): Float =
    (15 + 75 * (1 - exp(-elapsedMs / 18000.0))).toFloat().coerceIn(15f, 90f)

/**
 * Finding 3: timeout-class failures (server was slow after accepting the request).
 * These must NOT trigger an automatic re-POST of a billed `/api/generate` call.
 */
private fun isTimeoutBeforeAccept(err: Throwable?): Boolean {
    if (err is SocketTimeoutException) return true
    if (err is InterruptedIOException) return true
    return Regex("timeout|timed out", RegexOption.IGNORE_CASE).containsMatchIn(err?.message.orEmpty())
}

fun cleanInlineHeadline(raw: String): String =
    sanitizeReasoningText(raw)
        .replace(Regex("^#{1,6}\\s+"), "")
        .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
        .replace(Regex("__([^_]+)__"), "$1")
        .replace(Regex("\\*([^*]+)\\*"), "$1")
        .replace(Regex("`([^`]+)`"), "$1")
        .replace("**", "")
        .trim()

private fun isStandaloneHeadingLine(line: String): String? {
    val s = line.trim()
    if (s.isEmpty() || s.length > 140) return null
    HEADING_BOLD_RE.matchEntire(s)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    HEADING_HASH_RE.matchEntire(s)?.groupValues?.getOrNull(1)?.replace("**", "")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    return null
}

/**
 * G3-051: Full port of `NajeReasoningIndicator.tsx:parseThoughtTimeline`.
 * Note: `skillSteps` has no default so 1-arg `parseThoughtTimeline(raw)` in `Campaign.kt` stays unambiguous.
 */
fun parseThoughtTimeline(
    thought: String?,
    skillSteps: List<String>,
    rawHtml: String? = null,
    chatType: String? = null,
): List<ParsedTimelineNode> {
    val nodes = mutableListOf<ParsedTimelineNode>()
    val seen = HashSet<String>()

    fun addNode(kind: TimelineNodeKind, text: String, title: String? = null, fileName: String? = null) {
        val key = "${kind.name}:${title.orEmpty()}:${text.take(80)}"
        if (key in seen || (text.isBlank() && title.isNullOrBlank())) return
        seen.add(key)
        nodes.add(
            ParsedTimelineNode(
                id = "node_${nodes.size + 1}",
                kind = kind,
                title = title,
                text = text,
                fileName = fileName,
            ),
        )
    }

    for (step in skillSteps) {
        val clean = sanitizeReasoningText(step)
        if (clean.isEmpty()) continue
        addNode(kind = TimelineNodeKind.STEP, text = clean)
    }

    if (!thought.isNullOrBlank()) {
        val blocks = thought
            .replace("\r\n", "\n")
            .split(Regex("\\n{2,}"))
            .map { sanitizeReasoningText(it) }
            .filter { it.length > 2 }

        var pendingTitle: String? = null

        for (block in blocks) {
            val singleLineHeading = if (!block.contains('\n')) isStandaloneHeadingLine(block) else null
            if (singleLineHeading != null) {
                if (pendingTitle != null) {
                    addNode(kind = TimelineNodeKind.THOUGHT, title = pendingTitle, text = "")
                }
                pendingTitle = singleLineHeading
                continue
            }

            var title = pendingTitle
            var body = block
            pendingTitle = null

            val lines = block.split('\n')
            val firstLineHeading = isStandaloneHeadingLine(lines.firstOrNull().orEmpty())
            if (firstLineHeading != null && lines.size > 1) {
                title = title ?: firstLineHeading
                body = lines.drop(1).joinToString("\n").trim()
            }

            val fileMatch = FILE_CREATING_RE.find(body) ?: FILE_EXT_RE.find(body)

            addNode(kind = TimelineNodeKind.THOUGHT, title = title, text = body)

            val matchedFile = fileMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            if (matchedFile != null) {
                addNode(
                    kind = TimelineNodeKind.FILE,
                    text = Loc.en("Creating $matchedFile"),
                    fileName = matchedFile,
                )
            }
        }

        if (pendingTitle != null) {
            addNode(kind = TimelineNodeKind.THOUGHT, title = pendingTitle, text = "")
        }
    }

    if (chatType == "ui" && !rawHtml.isNullOrBlank() && rawHtml.trim().length > 20) {
        val titleMatch = HTML_TITLE_RE.find(rawHtml)?.groupValues?.getOrNull(1)?.trim()
        val fileLabel = if (!titleMatch.isNullOrEmpty()) {
            "${titleMatch.replace(Regex("\\s+"), "-").lowercase(Locale.ROOT)}.html"
        } else {
            "interface.html"
        }
        addNode(
            kind = TimelineNodeKind.FILE,
            text = Loc.en("Creating $fileLabel"),
            fileName = fileLabel,
        )
    }

    return nodes
}

/**
 * G3-051: Full port of `NajeReasoningIndicator.tsx`.
 * Standing rule respected: never renders the in-thread pulsing "N" logo row (live work stays in the header bot icon).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NajeReasoningIndicator(
    chatType: String = "text",
    rawHtml: String = "",
    hasStartedContent: Boolean = false,
    thought: String = "",
    isStreaming: Boolean = false,
    liveActivity: String = "",
    skillSteps: List<String> = emptyList(),
    defaultOpenSheet: Boolean = false,
    searchSourcesCount: Int = 0,
    searchSources: List<SearchSourceEntry> = emptyList(),
    isSearchingWeb: Boolean = false,
    searchQueries: List<String> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val en = !Lang.rtl
    val isRtl = !en || LocalLayoutDirection.current == LayoutDirection.Rtl
    val still = LocalStill.current || reducedMotion()

    var sheetOpen by remember(defaultOpenSheet) { mutableStateOf(defaultOpenSheet) }

    val hasActualThought = thought.isNotBlank()
    val isDone = !isStreaming && (hasStartedContent || hasActualThought || searchSources.isNotEmpty())
    val timelineNodes = remember(thought, skillSteps, rawHtml, chatType) {
        parseThoughtTimeline(thought, skillSteps, rawHtml, chatType)
    }

    val currentTickerHeadline = remember(liveActivity, timelineNodes, isDone, chatType, en) {
        val act = liveActivity.trim()
        if (act.isNotEmpty()) {
            if (I18N_KEY_RE.matches(act)) {
                val translated = WebData.t(ctx, act, "")
                if (translated.isNotBlank() && translated != act) {
                    return@remember cleanInlineHeadline(translated)
                }
            }
            val cleaned = cleanInlineHeadline(act)
            if (cleaned.isNotEmpty()) return@remember cleaned
        }
        if (timelineNodes.isNotEmpty()) {
            val latest = timelineNodes.last()
            if (latest.kind == TimelineNodeKind.FILE) {
                return@remember latest.text
            }
            val rawLine = latest.title ?: latest.text.lineSequence().firstOrNull().orEmpty()
            val firstLine = cleanInlineHeadline(rawLine)
            if (firstLine.isNotEmpty()) {
                return@remember if (firstLine.length > 82) "${firstLine.take(80)}..." else firstLine
            }
        }
        when {
            isDone -> Loc.pick("عرض ملخص التفكير والخطوات.", "View thinking summary.")
            chatType == "ui" -> Loc.pick("عم يبني ويهندس عناصر الواجهة التفاعلية.", "Architecting interactive interface.")
            else -> Loc.pick("عم يفكّر", "Thinking")
        }
    }

    val chevronIcon = if (isRtl) LuChevronLeft else LuChevronRight

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Clickable ticker headline -> opens full timeline sheet
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 576.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { sheetOpen = true }
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = Loc.pick("اضغط لعرض ملخص التفكير الكامل", "Click to view full thinking summary")
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NajeThinkingShimmerText(
                text = currentTickerHeadline,
                active = !isDone,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = if (!isDone) FontWeight.Medium else FontWeight.Normal,
                staticColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = chevronIcon,
                contentDescription = null,
                tint = if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA),
                modifier = Modifier.size(16.dp),
            )
        }

        // Thinking loader under the headline, theme-aware, no card (web parity).
        if (!isDone) {
            Box(Modifier.padding(horizontal = 4.dp)) {
                NajeThinking(size = 40.dp, interactive = false)
            }
        }

        // Live reasoning snippet preview while streaming (turns "Thinking" into live snippets of the reasoning stream)
        if (!isDone && timelineNodes.isNotEmpty()) {
            val latestBody = timelineNodes.last().text
                .lineSequence()
                .map { cleanInlineHeadline(it) }
                .firstOrNull { it.isNotBlank() && it != currentTickerHeadline }
                .orEmpty()
            if (latestBody.isNotBlank()) {
                Text(
                    text = latestBody.take(140),
                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .clickable { sheetOpen = true },
                )
            }
        }
    }

    if (sheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetBg = if (dark) Color(0xFF212121) else Color(0xFFFAF9F5)
        val dividerCol = if (dark) Color(0xFF3A3A3A) else Color(0x99E4E4E7)
        val railDot = if (dark) Color(0xFF3A3A3A) else Color(0xFFD5D3CD)
        val railLine = if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E3DD)
        val headingCol = if (dark) Color.White else Color(0xFF141413)
        val bodyCol = if (dark) Color(0xFFAFAFAF) else Color(0xFF52525B)
        val terracotta = Color(0xFFD96548)

        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = sheetBg,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 4.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color(0xFF3A3A3A) else Color(0xFFD4D4D8)),
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp),
            ) {
                // Sheet header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.dp, Color.Transparent)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (dark) Color(0xFF2F2F2F) else Color(0xBFE4E4E7))
                            .clickable { sheetOpen = false }
                            .semantics {
                                role = Role.Button
                                contentDescription = Loc.pick("إغلاق الملخص", "Close summary")
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = LuX,
                            contentDescription = null,
                            tint = if (dark) Color.White else Color(0xFF52525B),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Text(
                        text = Loc.pick("ملخص التفكير", "Summary"),
                        color = headingCol,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                        NajeLivingCharactersDuo(size = 30.dp, isActive = !isDone)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerCol),
                )

                // Scrollable timeline content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                ) {
                    if (timelineNodes.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(
                                modifier = Modifier.width(20.dp).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Spacer(Modifier.height(6.dp))
                                Box(Modifier.size(10.dp).clip(CircleShape).background(railDot))
                                Spacer(Modifier.height(4.dp))
                                Box(Modifier.width(1.dp).height(48.dp).background(railLine))
                            }
                            Text(
                                text = currentTickerHeadline,
                                color = bodyCol,
                                fontSize = 15.sp,
                                lineHeight = 26.sp,
                                style = TextStyle(textDirection = TextDirection.Content),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        timelineNodes.forEachIndexed { idx, node ->
                            val isFile = node.kind == TimelineNodeKind.FILE
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    if (isFile) {
                                        Box(
                                            modifier = Modifier
                                                .padding(vertical = 2.dp)
                                                .size(20.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (dark) Color(0xFF27272A) else Color(0xCCE4E4E7)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.NoteAdd,
                                                contentDescription = null,
                                                tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.height(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(railDot),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 4.dp)
                                            .width(1.dp)
                                            .weight(1f)
                                            .heightIn(min = if (idx == timelineNodes.lastIndex) 24.dp else 32.dp)
                                            .background(railLine),
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = 20.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (isFile) {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = node.text,
                                                color = bodyCol,
                                                fontSize = 13.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                modifier = Modifier.padding(vertical = 2.dp),
                                            )
                                        }
                                    } else {
                                        if (!node.title.isNullOrBlank()) {
                                            Text(
                                                text = node.title,
                                                color = headingCol,
                                                fontSize = 15.5.sp,
                                                lineHeight = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                style = TextStyle(textDirection = TextDirection.Content),
                                            )
                                        }
                                        if (node.text.isNotBlank()) {
                                            CompositionLocalProvider(LocalContentColor provides bodyCol) {
                                                RichText(node.text.take(6000))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom status row: Thinking / Completed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier.width(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!isDone) {
                                val pingInf = rememberInfiniteTransition(label = "reasonPing")
                                val pingScale by pingInf.animateFloat(
                                    initialValue = 1f,
                                    targetValue = if (still) 1f else 1.85f,
                                    animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing)),
                                    label = "pingScale",
                                )
                                val pingAlpha by pingInf.animateFloat(
                                    initialValue = 0.6f,
                                    targetValue = if (still) 0.6f else 0f,
                                    animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing)),
                                    label = "pingAlpha",
                                )
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .graphicsLayer {
                                                scaleX = pingScale
                                                scaleY = pingScale
                                                alpha = pingAlpha
                                            }
                                            .clip(CircleShape)
                                            .background(terracotta),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(terracotta),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(terracotta.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = LuCheck,
                                        contentDescription = null,
                                        tint = terracotta,
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (!isDone) "Thinking" else "Completed",
                                color = terracotta,
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (!isDone) {
                                    Loc.pick("ناجي عم يفكّر هلق...", "Naje is thinking...")
                                } else {
                                    val count = timelineNodes.size.coerceAtLeast(1)
                                    Loc.pick("$count خطوات مكتملة", "$count steps completed")
                                },
                                color = if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA),
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }

}

@Composable
fun NajeThinkingGeneric(label: String? = null, modifier: Modifier = Modifier) {
    NajeReasoningIndicator(
        chatType = "text",
        hasStartedContent = false,
        isStreaming = true,
        liveActivity = label.orEmpty(),
        modifier = modifier,
    )
}

@Composable
fun NajePlanningIndicator(hasStarted: Boolean = false, modifier: Modifier = Modifier) {
    NajeReasoningIndicator(
        chatType = "ui",
        hasStartedContent = hasStarted,
        isStreaming = !hasStarted,
        liveActivity = "surface.activity.uiThesis",
        modifier = modifier,
    )
}

/* ============================================================================
 * G3-053: NAJE PROGRESS LINE + parseAndCategorizeError (NajeProgressLine.tsx)
 * ============================================================================ */

data class FormattedError(
    val kind: String,
    val title: String,
    val emoji: String,
    val icon: String,
    val intro: String,
    val explanation: String,
    val solutions: List<String>,
    val errorStr: String? = null,
)

private fun errorEmojiGlyph(key: String): String = when (key.lowercase(Locale.ROOT)) {
    "quota" -> "⏱️"
    "shield" -> "🛡️"
    "warning" -> "⚠️"
    "wallet" -> "💳"
    "folder" -> "📁"
    "document" -> "📄"
    "globe" -> "🌐"
    "cpu" -> "⚡"
    "gear" -> "⚙️"
    else -> "⚠️"
}

/**
 * 1:1 port of `utils/statusFormatter.ts:parseAndCategorizeErrorSync`.
 */
fun parseAndCategorizeError(ctx: Context, rawError: String): FormattedError {
    // Finding 4: never surface the raw server/gateway string (may name vendors or leak HTML).
    val errStr = brand(rawError.ifBlank { "Unknown error" })
    val lower = errStr.lowercase(Locale.ROOT)
    val en = !Lang.rtl

    fun build(kind: String, icon: String, fallbackTitleAr: String, fallbackTitleEn: String, fallbackIntroAr: String, fallbackIntroEn: String): FormattedError {
        val title = WebData.t(ctx, "chatui.err.$kind.title", Loc.pick(fallbackTitleAr, fallbackTitleEn))
        val intro = WebData.t(ctx, "chatui.err.$kind.intro", Loc.pick(fallbackIntroAr, fallbackIntroEn))
        val explanation = WebData.t(ctx, "chatui.err.$kind.explanation", Loc.pick("جرّب تعيد المحاولة بعد شوي.", "Please try again shortly."))
        val sols = listOf(
            WebData.t(ctx, "chatui.err.$kind.s1", ""),
            WebData.t(ctx, "chatui.err.$kind.s2", ""),
            WebData.t(ctx, "chatui.err.$kind.s3", ""),
        ).filter { it.isNotBlank() && !it.startsWith("chatui.err.") }
        return FormattedError(
            kind = kind,
            title = title,
            emoji = errorEmojiGlyph(icon),
            icon = icon,
            intro = intro,
            explanation = explanation,
            solutions = sols,
            errorStr = errStr,
        )
    }

    return when {
        listOf("quota", "rate limit", "resource_exhausted", "429", "exceeded your current quota", "limit exceeded").any { it in lower } ->
            build("quota", "quota", "تجاوزت الحد المؤقت للطلبات", "Rate limit reached", "في ضغط مؤقت على الطلبات، استنى شوي وجرّب مرة تانية.", "Request rate limit reached. Wait a moment and try again.")
        listOf("safety", "block", "harmful", "flagged", "unacceptable", "حظر", "مخالفته", "فحص أمني", "الفحص الأمني").any { it in lower } ->
            build("safety", "shield", "تم إيقاف الطلب بسبب سياسة الأمان", "Blocked by safety policy", "ما قدرنا نكمّل الطلب لأنه تعارض مع إرشادات الأمان.", "Couldn't complete this request due to safety guidelines.")
        listOf("permission_denied", "permission", "unauthorized", "403", "denied access", "billing", "requires billing", "صلاحيات", "غير مصرح").any { it in lower } ->
            build("permission", "warning", "توقّف مؤقت بالخدمة", "Temporary service pause", "في تحديث أو ضغط مؤقت منع إتمام طلبك هلق.", "A temporary update or load prevented completing your request.")
        listOf("balance", "insufficient", "غير كاف", "لا يغطي", "402").any { it in lower } &&
            listOf("permission", "403", "فشل خصم", "خصم الرصيد", "تحديث الرصيد").none { it in lower } ->
            build("balance", "wallet", "رصيد النقاط ما بكفّي", "Insufficient balance", "رصيدك الحالي ما بغطي تكلفة هالطلب.", "Your current balance doesn't cover this request.")
        listOf("unsupported file format", "corrupt file", "invalid uploaded file", "file size exceeds", "ملف مرفق", "الملفات المرفقة", "تنسيق الملف المرفوع", "حجم الملف المرفوع").any { it in lower } ->
            build("file", "folder", "مشكلة بالملف المرفق", "Uploaded file issue", "الملف المرفق غير مدعوم أو حجمه أكبر من المسموح.", "The uploaded file isn't supported or exceeds size limits.")
        listOf("تعذر إنشاء الملف", "تعذّر إنشاء الملف", "توليد المستند", "إنشاء المستند", "docx_corrupt", "pptx_corrupt", "pdf_corrupt", "empty pdf").any { it in lower } ->
            build("doc_generation", "document", "ما قدرنا ننشئ المستند", "Document generation failed", "صارت مشكلة أثناء تجهيز الملف، جرّب تبعت الطلب تاني.", "Failed while building the document. Try again.")
        listOf("timeout", "network", "fetch", "connect", "502", "503", "504", "529", "cloud", "overloaded", "retryable", "unavailable").any { it in lower } ->
            build("network", "globe", "مشكلة بالاتصال", "Connection issue", "تأخّر الاتصال بالخادم أو انقطع، تأكد من الإنترنت وجرّب تاني.", "The server connection timed out or dropped. Check your connection and retry.")
        listOf("تعذّر قراءة رد النموذج", "قراءة رد النموذج", "high demand", "spikes in demand", "stream ended", "empty response").any { it in lower } ->
            build("model_stream_interrupted", "cpu", "انقطع البث أثناء التوليد", "Stream interrupted", "انقطع الرد قبل ما يكمّل بسبب الضغط، جرّب إعادة المحاولة.", "The response stream ended early under load. Please retry.")
        listOf("capability_unknown", "profile_unavailable", "skill_revoked", "skill_unknown", "cost_approval_required", "validation_failed", "القدرة غير متاحة", "تأكيد وموافقة المستخدم").any { it in lower } ->
            FormattedError(
                kind = "capability",
                title = Loc.pick("حدود تشغيل القدرات والحزم التخصصية", "Capability & package limits"),
                emoji = errorEmojiGlyph("shield"),
                icon = "shield",
                intro = Loc.pick("توقّف تشغيل الأداة بسبب سياسات الأمان أو قيود الموارد.", "This tool was paused or blocked by safety policies or resource limits."),
                explanation = if (errStr.length > 200) errStr.take(200) + "..." else errStr,
                solutions = if (en) listOf(
                    "Check that the capability package is enabled.",
                    "Use Standard quality for lighter execution.",
                    "Make sure you have enough balance to run this tool.",
                ) else listOf(
                    "تأكّد إنه الحزمة مفعّلة وموافق على تشغيلها.",
                    "جرّب خيار جودة قياسي (Standard) لتشغيل أخف.",
                    "تأكّد إنه عندك رصيد كافي لتشغيل الأداة.",
                ),
                errorStr = errStr,
            )
        else -> build("unknown", "gear", "صار خطأ فني غير متوقّع", "Unexpected technical error", "نعتذر، صارت مشكلة فنية أثناء معالجة طلبك.", "Sorry, a technical problem happened while processing your request.")
    }
}

private data class ProgressJobMeta(
    val title: String,
    val icon: ImageVector,
    val badgeBg: Color,
    val badgeBorder: Color,
    val badgeFg: Color,
    val gradient: List<Color>,
    val defaultLabel: String,
)

/**
 * G3-053: Exact port of `NajeProgressLine.tsx` with full `JobMeta`, radial background glow,
 * honest warm-up floor (`0..15%`), indeterminate progress bar shimmer, animated step subtitle,
 * optional live `generation_jobs/{jobId}` polling, and `parseAndCategorizeError` error block.
 */
@Composable
fun NajeProgressLine(
    jobId: String? = null,
    jobType: String = "text",
    progressOverride: Float? = null,
    statusOverride: String? = null,
    stepLabel: String? = null,
    errorMessage: String? = null,
    simulate: Boolean = false,
    isCompleted: Boolean = false,
    onFinished: (() -> Unit)? = null,
    fallbackLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val en = !Lang.rtl
    val still = LocalStill.current || reducedMotion()

    fun trKey(key: String, arFallback: String, enFallback: String): String =
        WebData.t(ctx, key, Loc.pick(arFallback, enFallback))

    var progress by remember(jobId) { mutableFloatStateOf(progressOverride ?: 0f) }
    var label by remember(jobId) {
        mutableStateOf(
            stepLabel?.takeIf { it.isNotBlank() }
                ?: fallbackLabel?.takeIf { it.isNotBlank() }
                ?: trKey("surface.progress.working", "عم نجهّز ونولّد بلمسة ناجي الذكية...", "Naje is working on this..."),
        )
    }
    var status by remember(jobId) { mutableStateOf(statusOverride ?: "generating") }
    var errorMsg by remember(jobId) { mutableStateOf(errorMessage.orEmpty()) }
    var detectedType by remember(jobId, jobType) { mutableStateOf(jobType.ifBlank { "text" }) }

    LaunchedEffect(progressOverride) {
        if (progressOverride != null) progress = maxOf(progress, progressOverride.coerceIn(0f, 100f))
    }
    LaunchedEffect(stepLabel) {
        if (!stepLabel.isNullOrBlank()) label = stepLabel
    }
    LaunchedEffect(statusOverride) {
        if (!statusOverride.isNullOrBlank()) status = statusOverride
    }
    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) errorMsg = errorMessage
    }

    // 1. Live Firestore polling for generation_jobs/{jobId} when jobId is given and not simulated.
    // Finding 8: bounded (5 min deadline, max 5 consecutive errors, exponential backoff) and
    // never swallows CancellationException.
    LaunchedEffect(jobId, simulate, statusOverride) {
        if (jobId.isNullOrBlank() || simulate || statusOverride != null) return@LaunchedEffect
        var consecutiveErrors = 0
        val deadline = System.currentTimeMillis() + 5 * 60_000L
        while (status == "generating" && System.currentTimeMillis() < deadline) {
            try {
                val data = Backend.fsGet("generation_jobs", jobId)
                consecutiveErrors = 0
                data.optNonBlankString("type")?.let { detectedType = it }
                val docStatus = data.optNonBlankString("status").orEmpty()
                if (docStatus == "failed") {
                    status = "failed"
                    errorMsg = data.optNonBlankString("error")
                        ?: trKey("surface.progress.failedUnexpected", "صار خطأ غير متوقّع أثناء معالجة الطلب.", "Something unexpected went wrong while processing the request.")
                    label = data.optNonBlankString("stepLabel")
                        ?: trKey("surface.progress.failed", "فشلت معالجة الطلب.", "Processing failed.")
                } else {
                    val rawProg = if (!data.isNull("progress")) data.optDouble("progress", 15.0).toFloat() else 15f
                    progress = maxOf(progress, rawProg.coerceIn(0f, 100f))
                    data.optNonBlankString("stepLabel")?.let { label = it }
                    if (docStatus == "completed" || rawProg >= 100f) {
                        progress = 100f
                        status = "completed"
                        if (onFinished != null) {
                            delay(1000)
                            onFinished()
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (++consecutiveErrors >= 5) {
                    status = "failed"
                    errorMsg = trKey("surface.progress.failedUnexpected", "صار خطأ غير متوقّع أثناء معالجة الطلب.", "Something unexpected went wrong while processing the request.")
                    label = trKey("surface.progress.failed", "فشلت معالجة الطلب.", "Processing failed.")
                    break
                }
            }
            if (status == "generating") delay((1800L * (1L shl consecutiveErrors.coerceAtMost(3))).coerceAtMost(15_000L))
        }
        if (status == "generating") {
            status = "failed"
            errorMsg = trKey("surface.progress.failedUnexpected", "صار خطأ غير متوقّع أثناء معالجة الطلب.", "Something unexpected went wrong while processing the request.")
            label = trKey("surface.progress.failed", "فشلت معالجة الطلب.", "Processing failed.")
        }
    }

    // 2. Honest warm-up floor: ease gently up to 15% over ~2s so the bar isn't empty at start.
    // Finding 13: with simulate == true keep gliding asymptotically toward ~90% until completion.
    LaunchedEffect(simulate, isCompleted, status, still) {
        if (still || isCompleted || status == "completed" || status == "failed") return@LaunchedEffect
        val startMs = System.currentTimeMillis()
        while (status == "generating" && !isCompleted) {
            val elapsed = System.currentTimeMillis() - startMs
            val floor = (15.0 * (1.0 - exp(-elapsed / 1000.0))).roundToInt().coerceIn(0, 15).toFloat()
            val target = if (simulate) maxOf(floor, simulateProgressAt(elapsed)) else floor
            if (target > progress) progress = target
            if (!simulate && floor >= 15f) break
            if (simulate && target >= 90f) break
            delay(if (simulate) 200 else 80)
        }
    }

    // 3. Parent completion trigger
    LaunchedEffect(isCompleted) {
        if (isCompleted) {
            progress = 100f
            status = "completed"
            label = trKey("surface.progress.done", "اكتمل التوليد والمعالجة بنجاح!", "Generation finished.")
            if (onFinished != null) {
                delay(1000)
                onFinished()
            }
        }
    }

    val errorCat = remember(status, errorMsg, en) {
        if (status == "failed" && errorMsg.isNotBlank()) parseAndCategorizeError(ctx, errorMsg) else null
    }

    val meta = remember(detectedType, dark, en) {
        when (detectedType.lowercase(Locale.ROOT)) {
            "voice" -> ProgressJobMeta(
                title = trKey("surface.progress.voiceTitle", "نموذج التوليد الصوتي الذكي", "Smart voice model"),
                icon = LuVolume2,
                badgeBg = Color(0x2606B6D4),
                badgeBorder = Color(0x4D06B6D4),
                badgeFg = if (dark) Color(0xFF22D3EE) else Color(0xFF0891B2),
                gradient = listOf(Color(0xFF06B6D4), Color(0xFF0EA5E9), Color(0xFF4F46E5)),
                defaultLabel = trKey("surface.progress.voiceLabel", "عم يحوّل النص ويجهّز النبرات الصوتية الطبيعية...", "Turning text into a natural voice..."),
            )
            "image", "design" -> ProgressJobMeta(
                title = trKey("surface.progress.imageTitle", "نموذج توليد الصور والرسوم", "Image generation model"),
                icon = LuImage,
                badgeBg = Color(0x26F59E0B),
                badgeBorder = Color(0x4DF59E0B),
                badgeFg = if (dark) Color(0xFFFBBF24) else Color(0xFFD97706),
                gradient = listOf(Color(0xFFF59E0B), Color(0xFFF97316), Color(0xFFF43F5E)),
                defaultLabel = trKey("surface.progress.imageLabel", "عم يرسم ويولّد الصورة بدقة عالية...", "Drawing high-resolution pixels..."),
            )
            "video" -> ProgressJobMeta(
                title = trKey("surface.progress.videoTitle", "نموذج إخراج وتحريك الفيديو", "Video generation model"),
                icon = LuFilm,
                badgeBg = Color(0x26A855F7),
                badgeBorder = Color(0x4DA855F7),
                badgeFg = if (dark) Color(0xFFC084FC) else Color(0xFF9333EA),
                gradient = listOf(Color(0xFFA855F7), Color(0xFFD946EF), Color(0xFFEC4899)),
                defaultLabel = trKey("surface.progress.videoLabel", "عم يعالج الكادرات ويحرّك إطارات الفيديو...", "Rendering and animating video frames..."),
            )
            "document" -> ProgressJobMeta(
                title = trKey("surface.progress.docTitle", "محرك بناء وصياغة المستندات المتقدم", "Document builder engine"),
                icon = LuFileText,
                badgeBg = Color(0x266366F1),
                badgeBorder = Color(0x4D6366F1),
                badgeFg = if (dark) Color(0xFF818CF8) else Color(0xFF4F46E5),
                gradient = listOf(Color(0xFF6366F1), Color(0xFF3B82F6), Color(0xFF06B6D4)),
                defaultLabel = trKey("surface.progress.docLabel", "عم يخطّط ويصيغ محتوى المستند...", "Planning and writing document content..."),
            )
            "ui" -> ProgressJobMeta(
                title = trKey("surface.progress.uiTitle", "مطور الواجهات والأكواد التفاعلية", "Interactive UI & code builder"),
                icon = LuLayoutGrid,
                badgeBg = Color(0x2610B981),
                badgeBorder = Color(0x4D10B981),
                badgeFg = if (dark) Color(0xFF34D399) else Color(0xFF059669),
                gradient = listOf(Color(0xFF10B981), Color(0xFF14B8A6), Color(0xFF0EA5E9)),
                defaultLabel = trKey("surface.progress.uiLabel", "عم يبني الواجهة ويصمّم العناصر...", "Building the interface and components..."),
            )
            else -> ProgressJobMeta(
                title = trKey("surface.progress.textTitle", "نموذج التفكير والمعالجة الذكية", "Smart reasoning model"),
                icon = Icons.Outlined.Psychology,
                badgeBg = Color(0x266366F1),
                badgeBorder = Color(0x4D6366F1),
                badgeFg = if (dark) Color(0xFF818CF8) else Color(0xFF4F46E5),
                gradient = listOf(Color(0xFF6366F1), Color(0xFFA855F7), Color(0xFFEC4899)),
                defaultLabel = trKey("surface.progress.textLabel", "عم يفكّر ويجهّز الرد المناسب...", "Thinking and crafting your reply..."),
            )
        }
    }

    val inf = rememberInfiniteTransition(label = "najeProgress")
    val iconPulse by inf.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "badgePulse",
    )
    val sparkRot by inf.animateFloat(
        initialValue = 0f,
        targetValue = if (still) 0f else 360f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)),
        label = "sparkRot",
    )
    val barShimmer by inf.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "barShimmer",
    )
    val animatedFrac by animateFloatAsState(
        targetValue = (progress / 100f).coerceIn(0f, 1f),
        animationSpec = if (status == "completed") tween(500, easing = FastOutSlowInEasing) else tween(300, easing = LinearEasing),
        label = "barWidth",
    )

    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = if (dark) Color(0xFF212121) else Color.White
    val cardBorder = if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB)
    val subDyPx = with(LocalDensity.current) { 4.dp.roundToPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 512.dp)
            .padding(vertical = 12.dp)
            .shadow(
                elevation = if (dark) 0.dp else 10.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = if (dark) 0f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (dark) 0f else 0.10f),
            )
            .clip(cardShape)
            .background(cardBg)
            .border(1.dp, cardBorder, cardShape)
            .drawBehind {
                if (!dark) drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x146366F1), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.4f),
                        radius = maxOf(size.width, size.height) * 0.85f,
                    ),
                )
            }
            .padding(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Model Category Badge + Percentage
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(meta.badgeBg)
                            .border(1.dp, meta.badgeBorder, RoundedCornerShape(8.dp))
                            .padding(6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = meta.icon,
                            contentDescription = null,
                            tint = meta.badgeFg,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { alpha = if (status == "generating" && !still) iconPulse else 1f },
                        )
                    }
                    Text(
                        text = meta.title,
                        color = if (dark) Color.White else Color(0xFF111827),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = "${progress.roundToInt()}%",
                    color = if (dark) Color.White else Color(0xFF4F46E5),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (dark) Color(0xFF2F2F2F) else Color(0xFFEEF2FF))
                        .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0xFFC7D2FE), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .height(1.dp)
                    .background(if (dark) Color(0xFF3A3A3A) else Color(0xFFF3F4F6)),
            )

            // Status row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (status) {
                    "completed" -> Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (dark) Color(0xFF34D399) else Color(0xFF059669),
                        modifier = Modifier.size(16.dp),
                    )
                    "failed" -> Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (dark) Color(0xFFFB7185) else Color(0xFFE11D48),
                        modifier = Modifier.size(16.dp),
                    )
                    else -> Icon(
                        imageVector = LuSparkles,
                        contentDescription = null,
                        tint = if (dark) Color(0xFF818CF8) else Color(0xFF4F46E5),
                        modifier = Modifier
                            .size(14.dp)
                            .graphicsLayer { rotationZ = sparkRot },
                    )
                }
                val statusLabel = when (status) {
                    "completed" -> trKey("surface.progress.doneShort", "اكتمل التوليد بنجاح!", "Generation complete")
                    "failed" -> trKey("surface.progress.failedShort", "فشلت المعالجة", "Processing failed")
                    else -> trKey("surface.progress.connecting", "عم يتّصل ويولّد مباشرة...", "Connecting and generating live...")
                }
                if (status == "generating") {
                    NajeThinkingShimmerText(
                        text = statusLabel,
                        active = true,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        staticColor = if (dark) Color(0xFFAFAFAF) else Color(0xFF374151),
                    )
                } else {
                    Text(
                        text = statusLabel,
                        color = when (status) {
                            "completed" -> if (dark) Color(0xFF34D399) else Color(0xFF059669)
                            else -> if (dark) Color(0xFFFB7185) else Color(0xFFE11D48)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Progress Track & Glowing Gradient Bar with indeterminate shimmer overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFF2F2F2F) else Color(0xFFF3F4F6))
                    .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB), CircleShape),
            ) {
                val barGradient = if (status == "failed") {
                    listOf(Color(0xFFF43F5E), Color(0xFFDC2626))
                } else {
                    meta.gradient
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFrac.coerceAtLeast(0.02f))
                        .clip(CircleShape)
                        .then(if (dark) Modifier.background(Color(0xFFAFAFAF)) else Modifier.background(Brush.horizontalGradient(barGradient)))
                        .drawBehind {
                            if (!dark && status != "completed" && !still && size.width > 1f) {
                                val bandW = size.width * 0.34f
                                val x = barShimmer * size.width
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.40f), Color.Transparent),
                                        startX = x,
                                        endX = x + bandW,
                                    ),
                                    topLeft = Offset(x, 0f),
                                    size = Size(bandW, size.height),
                                )
                            }
                        },
                )
            }

            // Animated subtitle / step label
            val displayLabel = label.ifBlank { meta.defaultLabel }
            AnimatedContent(
                targetState = displayLabel,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(200)) { subDyPx }) togetherWith
                        (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -subDyPx })
                },
                label = "progressSubtitle",
                modifier = Modifier.padding(top = 10.dp),
            ) { currentLabel ->
                Text(
                    text = currentLabel,
                    color = when (status) {
                        "failed" -> if (dark) Color(0xFFFB7185) else Color(0xFFE11D48)
                        "completed" -> if (dark) Color(0xFF34D399) else Color(0xFF059669)
                        else -> if (dark) Color(0xFFD1D5DB) else Color(0xFF4B5563)
                    },
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    fontWeight = if (status == "failed" || status == "completed") FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(textDirection = TextDirection.Content),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Error detail block
            AnimatedVisibility(
                visible = status == "failed" && errorMsg.isNotBlank() && errorCat != null,
                enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { subDyPx },
                exit = fadeOut(tween(160)),
            ) {
                errorCat?.let { cat ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (dark) Color(0x4D4C0519) else Color(0xFFFFF1F2))
                            .border(1.dp, if (dark) Color(0x669F1239) else Color(0xFFFECDD3), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${cat.emoji} ${cat.title}",
                            color = if (dark) Color(0xFFFDA4AF) else Color(0xFFBE123C),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(textDirection = TextDirection.Content),
                        )
                        Text(
                            text = cat.intro,
                            color = if (dark) Color(0xFFFDA4AF) else Color(0xFFBE123C),
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            style = TextStyle(textDirection = TextDirection.Content),
                        )
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * G3-055 & G3-056: askNaje.ts + sseRead.ts (exact SSE frame parser & retries)
 * ============================================================================ */

data class AskNajeFile(
    val data: String,
    val mimeType: String,
    val name: String? = null,
)

data class AskNajeOptions(
    val model: String = "core", // "lite" | "core" | "max"
    val thinkingLevel: String? = null, // "low" | "medium" | "high" | "xhigh"
    val history: List<Pair<String, String>> = emptyList(),
    val files: List<AskNajeFile> = emptyList(),
    val onChunk: (suspend (String) -> Unit)? = null,
)

private val NAJE_STREAM_HTTP: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(Backend.SSE_CAP_S, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { ch ->
            val r = ch.request()
            val api = runCatching { java.net.URI(BuildConfig.API_BASE).host }.getOrNull()
            ch.proceed(
                if (api == null || r.url.host == api) {
                    r.newBuilder()
                        .header("X-Naje-Client", "android")
                        .header("X-Naje-Client-Version", BuildConfig.VERSION_CODE.toString())
                        .build()
                } else {
                    r
                },
            )
        }
        // Finding 3: never auto-retry a billed POST at the socket layer (double-charge risk).
        .retryOnConnectionFailure(false)
        .build()
}

private suspend fun fetchFirebaseIdToken(force: Boolean = false): String? {
    val u = Backend.auth?.currentUser ?: return null
    for (attempt in 0..1) {
        try {
            val t = withTimeout(if (attempt == 0) 20_000L else 30_000L) { u.getIdToken(force).await()?.token }
            if (!t.isNullOrBlank()) return t
        } catch (e: CancellationException) {
            throw e
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidUserException) {
            throw ApiError(tr(R.string.s_b0f5ce91), 401)
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
            throw ApiError(tr(R.string.s_b0f5ce91), 401)
        } catch (_: Exception) {
            if (attempt == 0) delay(600)
        }
    }
    return null
}

/**
 * Finding 9: snapshot-state writes (`LiveBalance`, `PayGate.reason`) must happen on
 * `Dispatchers.Main.immediate` — never straight from a `Dispatchers.IO` read loop.
 * Pure extraction stays outside the Main switch so logic is unit-testable without a looper.
 */
private suspend fun syncSseBalanceAndInsufficient(ev: JSONObject) {
    fun num(o: JSONObject?, k: String): Double? =
        if (o != null && o.has(k) && !o.isNull(k)) o.optDouble(k).takeIf { !it.isNaN() } else null
    val nb = num(ev, "newBalance")
        ?: num(ev, "balance")
        ?: num(ev.optJSONObject("usage"), "newBalance")
        ?: num(ev.optJSONObject("usage"), "balance")
        ?: num(ev.optJSONObject("usage")?.optJSONObject("cost"), "balance")
        ?: num(ev.optJSONObject("naje_usage"), "balance")
        ?: num(ev.optJSONObject("naje_usage"), "newBalance")
        ?: num(ev.optJSONObject("mediaAccess"), "balanceAfter")
        ?: num(ev.optJSONObject("uiBillingReceipt"), "newBalance")
        ?: num(ev.optJSONObject("wallet"), "balance")
    val insObj = ev.optJSONObject("insufficientBalance") ?: ev.takeIf { it.optNonBlankString("code") == Insufficient.CODE }
    val ins = Insufficient.parse(insObj)
    val mirrorBalance = nb == null && insObj?.has("balance_points") == true
    if (nb == null && ins == null) return
    withContext(Dispatchers.Main.immediate) {
        if (nb != null) LiveBalance.set(nb)
        if (ins != null) {
            PayGate.reason = ins
            if (mirrorBalance) LiveBalance.set(ins.balance)
        }
    }
}

/** Port of `askNaje.ts:parseModelJson`. */
fun parseNajeModelJson(raw: String): JSONObject? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    val fence = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(t)
    val body = fence?.groupValues?.getOrNull(1) ?: t
    val start = body.indexOf('{')
    val end = body.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return runCatching { JSONObject(body.substring(start, end + 1)) }.getOrNull()
}

/** Port of `askNaje.ts:applyChunk` (`replaceContent`, `text`, `content`). */
fun applyNajeChunk(acc: String, j: JSONObject): String = when {
    // Finding 5: brand() only the extracted user-visible text, never the raw JSON structure.
    j.has("replaceContent") && !j.isNull("replaceContent") -> brand(j.optString("replaceContent"))
    j.has("text") && !j.isNull("text") -> acc + brand(j.optString("text"))
    j.has("content") && !j.isNull("content") -> acc + brand(j.optString("content"))
    else -> acc
}

/**
 * Port of `askNaje.ts:accumulateSse`.
 * Findings 2/5: parses the UNBRANDED payload first (brand only extracted text),
 * uses [optNonBlankString] so `{"error": null}` is not misread as failure,
 * and never injects JSON-looking payloads into the chat text via fallback.
 */
suspend fun accumulateSse(raw: String): String {
    var acc = ""
    for (line in raw.replace("\r\n", "\n").split('\n')) {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) continue
        val payload = trimmed.replace(Regex("^data:\\s?"), "").trim()
        if (payload.isEmpty() || payload == "[DONE]") continue
        try {
            val j = JSONObject(payload)
            syncSseBalanceAndInsufficient(j)
            val err = j.optNonBlankString("error").takeIf { j.optNonBlankString("type") != "progress" }
            if (err != null) throw ApiError(humanError(Exception(brand(err))), refunded = j.optBoolean("refunded", false))
            acc = applyNajeChunk(acc, j)
        } catch (_: JSONException) {
            val t = brand(payload)
            if (t.isNotBlank() && !t.trimStart().startsWith("{") && !t.trimStart().startsWith("[")) {
                acc += t
            }
        }
    }
    return acc.trim()
}

/** Port of `askNaje.ts:isAbortError`. */
fun isAbortError(err: Throwable?): Boolean {
    if (err == null) return false
    if (err is CancellationException) return true
    val msg = err.message.orEmpty()
    return Regex("aborted|AbortError|The user aborted|Canceled", RegexOption.IGNORE_CASE).containsMatchIn(msg)
}

/** Port of `askNaje.ts:isNetworkError`. */
fun isNetworkError(err: Throwable?): Boolean {
    if (err == null || isAbortError(err)) return false
    if (err is ConnectException || err is UnknownHostException || err is SocketTimeoutException) return true
    if (err is IOException && err !is InterruptedIOException) return true
    val msg = err.message.orEmpty()
    return Regex("failed to fetch|network|offline|timeout|Load failed|NetworkError|unable to resolve host|connection reset|end of stream", RegexOption.IGNORE_CASE)
        .containsMatchIn(msg)
}

/**
 * G3-056: Exact port of `sseRead.ts:readNajeSse`.
 * Incrementally decodes UTF-8 stream chunks into a buffer, splits on `\n\n` event boundaries,
 * extracts `data:` lines, terminates on `[DONE]`, parses JSON with error throw (`parsed.error`),
 * and optionally forwards unparseable payloads to [onRawFallback].
 *
 * Findings 1/2/5/11: decodes via an `InputStreamReader` (no split multi-byte chars),
 * drains incrementally with `indexOf("\n\n")` (no O(N^2) full-buffer re-split),
 * parses UNBRANDED JSON first (brand only user-visible text), trims `[DONE]`,
 * strips a leading BOM, and joins multi-`data:` lines per the SSE spec.
 */
suspend fun readNajeSse(
    source: BufferedSource,
    onEvent: suspend (JSONObject) -> Unit,
    onRawFallback: (suspend (String) -> Unit)? = null,
) {
    val buffer = StringBuilder()
    // Finding 1: stateful UTF-8 decoding — a split Arabic letter / emoji across TCP
    // chunks or 4KB reads can no longer corrupt into U+FFFD.
    val reader = InputStreamReader(source.inputStream(), Charsets.UTF_8)
    val cbuf = CharArray(4096)
    var bomStripped = false

    suspend fun handleParsed(parsed: JSONObject) {
        syncSseBalanceAndInsufficient(parsed)
        val err = parsed.optNonBlankString("error").takeIf { parsed.optNonBlankString("type") != "progress" }
        if (err != null) {
            throw ApiError(humanError(Exception(brand(err))), refunded = parsed.optBoolean("refunded", false))
        }
        onEvent(parsed)
    }

    suspend fun emitDataPayload(trimmed: String): Boolean {
        if (trimmed.isEmpty()) return false
        if (trimmed == "[DONE]") return true
        try {
            handleParsed(JSONObject(trimmed))
        } catch (_: JSONException) {
            // Finding 5: never inject JSON-looking raws into the chat text.
            val t = brand(trimmed)
            if (t.isNotBlank() && !t.trimStart().startsWith("{") && !t.trimStart().startsWith("[")) {
                onRawFallback?.invoke(t)
            }
        }
        return false
    }

    suspend fun emitBlock(block: String): Boolean {
        if (block.isBlank()) return false
        val lines = block.split('\n')
        val dataLines = lines.filter { it.startsWith("data:") }
        if (dataLines.isEmpty()) {
            // Also tolerate bare single-line JSON chunks from non-standard proxies
            val bare = block.trim().removePrefix("\uFEFF")
            if (bare.startsWith("{") && bare.endsWith("}")) {
                val parsedBare = runCatching { JSONObject(bare) }.getOrNull()
                if (parsedBare != null) handleParsed(parsedBare)
            }
            return false
        }
        val payloads = dataLines.map {
            if (it.startsWith("data: ")) it.substring(6) else it.removePrefix("data:").trimStart()
        }
        // SSE spec: several `data:` lines in one event join with "\n" into a single payload.
        if (payloads.size > 1) {
            val joined = payloads.joinToString("\n").trim()
            if (joined.isNotEmpty() && joined != "[DONE]") {
                val parsedJoined = runCatching { JSONObject(joined) }.getOrNull()
                if (parsedJoined != null) {
                    handleParsed(parsedJoined)
                    return false
                }
            }
        }
        for (payload in payloads) {
            if (emitDataPayload(payload.trim())) return true
        }
        return false
    }

    suspend fun drainEvents(flushAll: Boolean): Boolean {
        while (true) {
            val idx = buffer.indexOf("\n\n")
            if (idx < 0) break
            val block = buffer.substring(0, idx)
            buffer.delete(0, idx + 2)
            if (emitBlock(block)) return true
        }
        if (flushAll && buffer.isNotBlank()) {
            val tail = buffer.toString()
            buffer.clear()
            val t = tail.trim()
            // A pretty-printed (multi-paragraph) JSON remainder without SSE framing:
            // try it whole before splitting so it is not cut in half and dropped.
            if (!t.contains("data:") && t.trimStart().startsWith("{")) {
                val parsedTail = runCatching { JSONObject(t) }.getOrNull()
                if (parsedTail != null) {
                    handleParsed(parsedTail)
                    return false
                }
            }
            if (emitBlock(tail)) return true
        }
        return false
    }

    while (true) {
        val read = withContext(Dispatchers.IO) { reader.read(cbuf, 0, cbuf.size) }
        if (read < 0) {
            drainEvents(flushAll = true)
            break
        }
        if (read > 0) {
            // Raw CR bytes are SSE line terminators, never JSON content (valid JSON
            // escapes them), so strip them on append to keep "\n\n" framing exact.
            for (i in 0 until read) {
                val c = cbuf[i]
                if (c != '\r') buffer.append(c)
            }
            if (!bomStripped && buffer.isNotEmpty()) {
                if (buffer[0] == '\uFEFF') buffer.deleteCharAt(0)
                bomStripped = true
            }
            if (drainEvents(flushAll = false)) return
        }
    }
}

/** Overload accepting an OkHttp [Response], matching `readNajeSse(res, onEvent)` in `sseRead.ts`. */
suspend fun readNajeSse(
    res: Response,
    onEvent: suspend (JSONObject) -> Unit,
    onRawFallback: (suspend (String) -> Unit)? = null,
) {
    val body = res.body ?: throw ApiError(Loc.pick("ما في رد من الخادم.", "No response from server."))
    readNajeSse(body.source(), onEvent, onRawFallback)
}

/** Port of `askNaje.ts:parseGenerateResponse`. */
suspend fun parseGenerateResponse(
    res: Response,
    rawFallback: String? = null,
    onChunk: (suspend (String) -> Unit)? = null,
): String {
    val ctype = res.header("Content-Type").orEmpty()
    val isEventStream = ctype.contains("event-stream", ignoreCase = true)
    if (res.body != null && isEventStream && rawFallback == null) {
        var acc = ""
        readNajeSse(
            res = res,
            onEvent = { j ->
                acc = applyNajeChunk(acc, j)
                if (acc.isNotEmpty()) onChunk?.invoke(acc)
            },
            onRawFallback = { raw ->
                acc += raw
                if (acc.isNotEmpty()) onChunk?.invoke(acc)
            },
        )
        return acc.trim()
    }
    // Finding 5: keep the raw body UNBRANDED for JSON parsing; brand only user-visible text.
    val raw = (rawFallback ?: withContext(Dispatchers.IO) { res.body?.string().orEmpty() })
    // Finding 10: a plain JSON reply containing "data:" (e.g. a data:image URI) is NOT an SSE stream.
    if (isEventStream || raw.trimStart().removePrefix("\uFEFF").startsWith("data:")) {
        val acc = accumulateSse(raw)
        if (acc.isNotEmpty()) {
            onChunk?.invoke(acc)
            return acc
        }
    }
    return try {
        val j = JSONObject(raw)
        syncSseBalanceAndInsufficient(j)
        // Finding 10: an HTTP-200 carrying {"error": ...} is a failure, not a reply.
        val err = j.optNonBlankString("error").takeIf { j.optNonBlankString("type") != "progress" }
        if (err != null) {
            throw ApiError(humanError(Exception(brand(err))), refunded = j.optBoolean("refunded", false))
        }
        // Finding 2: optString("text") on {"text": null} yields the literal "null" — guard it.
        val text = listOf("text", "content", "reply", "output")
            .firstNotNullOfOrNull { k -> j.optNonBlankString(k)?.let { brand(it) } }
            ?: raw
        onChunk?.invoke(text)
        text
    } catch (_: JSONException) {
        val safe = brand(raw)
        onChunk?.invoke(safe)
        safe
    }
}

/**
 * G3-055: Exact port of `lib/askNaje.ts:askNaje` — POST `/api/generate` with model/history/files,
 * streaming SSE via `readNajeSse` (`replaceContent`/`text`/`content`), `onChunk` callback,
 * exact error mapping, and one automatic retry on pre-accept network errors.
 */
suspend fun askNaje(
    prompt: String,
    opts: AskNajeOptions = AskNajeOptions(),
): String = withContext(Dispatchers.IO) {
    val token = fetchFirebaseIdToken(force = false)
        ?: throw ApiError(Loc.pick("يلزم تسجيل الدخول", "Sign in required"), 401)
    ensureActive()

    val filesArr = JSONArray().apply {
        opts.files
            .filter { it.data.isNotBlank() && it.mimeType.isNotBlank() }
            .forEach { f ->
                put(JSONObject().put("data", f.data).put("mimeType", f.mimeType))
            }
    }
    val historyArr = JSONArray().apply {
        opts.history.forEach { (role, content) ->
            put(JSONObject().put("role", role).put("content", content))
        }
    }
    val payload = JSONObject()
        .put("type", "text")
        .put("prompt", prompt)
        .put("history", historyArr)
        .put("model", opts.model.ifBlank { "core" })
        .apply {
            if (!opts.thinkingLevel.isNullOrBlank()) put("thinkingLevel", opts.thinkingLevel)
            if (filesArr.length() > 0) put("files", filesArr)
        }

    var accepted = false
    // Finding 3: one idempotency key per user attempt, reused across all retries of this call.
    val idempotencyKey = UUID.randomUUID().toString()
    suspend fun invoke(bearer: String): String {
        val req = Request.Builder()
            .url(BuildConfig.API_BASE + "/api/generate")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .header("Authorization", "Bearer $bearer")
            .header("Idempotency-Key", idempotencyKey)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val call = NAJE_STREAM_HTTP.newCall(req)
        call.timeout().timeout(Backend.SSE_CAP_S, TimeUnit.SECONDS)
        // Finding 7: the cancellation watcher stays armed for the whole response —
        // headers AND the SSE body read — so Stop/leave-the-screen cancels the call.
        return coroutineScope {
            val handedOff = AtomicBoolean(false)
            val watcher = launch {
                try {
                    awaitCancellation()
                } finally {
                    if (!handedOff.get()) call.cancel()
                }
            }
            try {
                val res = call.execute()
                accepted = true
                res.use { r ->
                    if (!r.isSuccessful) {
                        val raw = r.body?.string().orEmpty()
                        val parsed = runCatching { JSONObject(raw) }.getOrNull()
                        if (r.code == 402 || r.code == 400) {
                            Insufficient.parse(parsed)?.let { ins ->
                                val mirror = raw.contains("\"balance_points\"")
                                withContext(Dispatchers.Main.immediate) {
                                    PayGate.reason = ins
                                    if (mirror) LiveBalance.set(ins.balance)
                                }
                                throw ApiError(ins.message, 402, Insufficient.CODE, insufficient = ins)
                            }
                        }
                        // Findings 2/4: null-safe error read, scrubbed + humanized before surfacing.
                        // The raw-body fallback is branded too: gateway HTML may name vendors.
                        val errMsg = parsed?.optNonBlankString("error")?.let { brand(it) }
                            ?: brand(raw.take(180)).ifBlank { Loc.pick("تعذر التواصل مع ناجي", "Couldn't reach Naje") }
                        throw ApiError(humanError(Exception(errMsg)), r.code)
                    }
                    val ctype = r.header("Content-Type").orEmpty()
                    val canStream = r.body != null && ctype.contains("event-stream", ignoreCase = true)
                    parseGenerateResponse(
                        res = r,
                        rawFallback = if (canStream) null else r.body?.string().orEmpty(),
                        onChunk = opts.onChunk?.let { cb ->
                            { chunk -> withContext(Dispatchers.Main) { cb(chunk) } }
                        },
                    )
                }
            } finally {
                handedOff.set(true)
                watcher.cancel()
            }
        }
    }

    try {
        invoke(token)
    } catch (err: Throwable) {
        if (isAbortError(err)) throw CancellationException(Loc.pick("تم الإيقاف", "Stopped"))
        if ((err as? ApiError)?.code == 401 && Backend.auth?.currentUser != null) {
            val fresh = fetchFirebaseIdToken(force = true)
            if (!fresh.isNullOrBlank()) return@withContext invoke(fresh)
        }
        // Finding 3: never auto-retry a possibly-accepted billed POST after a timeout.
        if (!accepted && isNetworkError(err) && !isTimeoutBeforeAccept(err)) {
            try {
                return@withContext invoke(token)
            } catch (retryErr: Throwable) {
                if (isAbortError(retryErr)) throw CancellationException(Loc.pick("تم الإيقاف", "Stopped"))
                throw retryErr
            }
        }
        throw err
    }
}

/**
 * G3-055 & G3-056: Full streaming SSE client for `WebChat.kt` (`/api/generate`, `/api/create/stream`)
 * combining exact `readNajeSse` `\n\n` framing + pre-accept network retry + 401 token refresh +
 * 429 `in_flight` retry + `LiveBalance` / `Insufficient` syncing.
 */
suspend fun streamNajeSse(
    path: String,
    body: JSONObject,
    capS: Long = Backend.SSE_CAP_S,
    onEvent: suspend (JSONObject) -> Unit,
) = withContext(Dispatchers.IO) {
    var forceToken = false
    var inflightTries = 0
    var netRetries = 0
    val meterRun = MeterRun.forRequest(path, body)
    // Finding 3: one idempotency key per user attempt, reused across all retries of this call.
    val idempotencyKey = UUID.randomUUID().toString()

    while (true) {
        ensureActive()
        val tok = fetchFirebaseIdToken(force = forceToken)
        if (Backend.auth?.currentUser != null && tok.isNullOrBlank()) {
            throw ApiError(tr(R.string.s_b0f5ce91), 401)
        }
        val reqBuilder = Request.Builder()
            .url(BuildConfig.API_BASE + path)
            .header("Accept", "text/event-stream")
            .header("Idempotency-Key", idempotencyKey)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
        tok?.let { reqBuilder.header("Authorization", "Bearer $it") }

        var accepted = false
        val call = NAJE_STREAM_HTTP.newCall(reqBuilder.build())
        call.timeout().timeout(capS, TimeUnit.SECONDS)

        val shouldRefresh401 = try {
            val res = coroutineScope {
                val handedOff = AtomicBoolean(false)
                val watcher = launch {
                    try {
                        awaitCancellation()
                    } finally {
                        if (!handedOff.get()) call.cancel()
                    }
                }
                try {
                    call.execute()
                } finally {
                    handedOff.set(true)
                    watcher.cancel()
                }
            }
            accepted = true

            res.use { r ->
                if (!r.isSuccessful) {
                    if (r.code == 401 && !forceToken && Backend.auth?.currentUser != null) {
                        return@use true
                    }
                    // Finding 3: retry 502/503 only — never 504/timeout (server may have executed).
                    if (r.code in 502..503 && netRetries == 0) {
                        netRetries++
                        delay(1500)
                        return@use false
                    }
                    val t = r.body?.string().orEmpty()
                    val parsed = runCatching { JSONObject(t) }.getOrNull()
                    val errObj = parsed?.opt("error")
                    // Finding 2: null-safe reads — {"code": null} must not become the literal "null".
                    val errCode = when (errObj) {
                        is JSONObject -> errObj.optNonBlankString("code")
                        is String -> if (errObj == "in_flight") "in_flight" else parsed.optNonBlankString("code")
                        else -> parsed?.optNonBlankString("code")
                    }
                    val errMsg = when (errObj) {
                        is JSONObject -> errObj.optNonBlankString("message") ?: errObj.optNonBlankString("code")
                        is String -> errObj.ifBlank { null }
                        else -> parsed?.optNonBlankString("error")
                    }
                    val retryAfter = when (errObj) {
                        is JSONObject -> errObj.optInt("retryAfterSec", parsed?.optInt("retryAfterSec", 2) ?: 2)
                        else -> parsed?.optInt("retryAfterSec", 2) ?: 2
                    }.coerceIn(1, 30)
                    if (r.code == 429 && errCode == "in_flight") {
                        throw ApiError(
                            Loc.pick("لسا بنخلّص الطلب السابق…", "Still finishing the last request…"),
                            429,
                            "in_flight",
                            retryAfter,
                        )
                    }
                    val ins = if (r.code == 402 || r.code == 400) {
                        Insufficient.parse(parsed)?.also {
                            // Finding 9: snapshot-state writes on Main, never straight from IO.
                            val mirror = t.contains("\"balance_points\"")
                            val snapshot = it
                            withContext(Dispatchers.Main.immediate) {
                                PayGate.reason = snapshot
                                if (mirror) LiveBalance.set(snapshot.balance)
                            }
                        }
                    } else {
                        null
                    }
                    if (ins != null) throw ApiError(ins.message, 402, Insufficient.CODE, retryAfter, ins)
                    // Finding 4: scrub + humanize the server message before surfacing it.
                    val safeMsg = errMsg?.let { humanError(Exception(brand(it))) }
                    throw ApiError(
                        safeMsg ?: when (r.code) {
                            402 -> tr(R.string.s_65c0c18e)
                            401, 403 -> tr(R.string.s_b0f5ce91)
                            429 -> tr(R.string.s_6fe6139f)
                            else -> tr(R.string.s_a6cc0bd9, r.code)
                        },
                        r.code,
                        errCode,
                        retryAfter,
                    )
                }

                coroutineScope {
                    val readDone = AtomicBoolean(false)
                    val watcher = launch {
                        try {
                            awaitCancellation()
                        } finally {
                            if (!readDone.get()) call.cancel()
                        }
                    }
                    try {
                        readNajeSse(
                            res = r,
                            onEvent = { ev -> withContext(Dispatchers.Main) { Metering.ingest(ev, meterRun); onEvent(ev) } },
                            onRawFallback = { raw ->
                                if (raw.isNotBlank()) {
                                    withContext(Dispatchers.Main) {
                                        onEvent(JSONObject().put("text", raw))
                                    }
                                }
                            },
                        )
                        readDone.set(true)
                    } finally {
                        watcher.cancel()
                    }
                }
                null
            }
        } catch (e: ApiError) {
            if (e.code == 429 && e.errorCode == "in_flight" && inflightTries < 4) {
                inflightTries++
                delay(e.retryAfterSec.coerceAtLeast(1) * 1000L)
                continue
            }
            throw e
        } catch (e: Throwable) {
            if (isAbortError(e)) throw if (e is CancellationException) e else CancellationException(e.message)
            // Finding 3: never auto-retry a possibly-accepted billed POST after a timeout.
            if (!accepted && isNetworkError(e) && !isTimeoutBeforeAccept(e) && netRetries == 0) {
                netRetries++
                delay(1200)
                continue
            }
            if (e is IOException) {
                throw ApiError(
                    if (e is SocketTimeoutException || e is InterruptedIOException) tr(R.string.ct_net_timeout)
                    else tr(R.string.ct_net_error),
                    -1,
                )
            }
            throw e
        }

        if (shouldRefresh401 == true) {
            forceToken = true
            continue
        }
        if (shouldRefresh401 == false) {
            continue
        }
        return@withContext
    }
}
