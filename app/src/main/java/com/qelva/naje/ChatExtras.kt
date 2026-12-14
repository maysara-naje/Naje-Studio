package com.qelva.naje

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

// ───────────────────────── Additional Lucide Icons (exact paths) ─────────────────────────
internal val LuVolumeX: ImageVector by lazy {
    lu(
        "volume-x",
        "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z",
        "m22 9-6 6",
        "m16 9 6 6",
    )
}
internal val LuLock: ImageVector by lazy {
    lu("lock", "M5 11H19A2 2 0 0 1 21 13V20A2 2 0 0 1 19 22H5A2 2 0 0 1 3 20V13A2 2 0 0 1 5 11z", "M7 11V7a5 5 0 0 1 10 0v4")
}
internal val LuExternalLink: ImageVector by lazy {
    lu("external-link", "M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6")
}
internal val LuTerminal: ImageVector by lazy {
    lu("terminal", "m4 17 6-6-6-6", "M12 19h8")
}
internal val LuClock: ImageVector by lazy {
    lu("clock", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", "M12 6v6l4 2")
}
internal val LuCheckCircle2: ImageVector by lazy {
    lu("circle-check-big", "M21.801 10A10 10 0 1 1 17 3.335", "m9 11 3 3L22 4")
}
internal val LuChevronUp: ImageVector by lazy {
    lu("chevron-up", "m18 15-6-6-6 6")
}
internal val LuPaintbrush: ImageVector by lazy {
    lu(
        "paintbrush",
        "m14.622 17.897-10.68-2.913",
        "M18.376 2.622a1 1 0 1 1 3.002 3.002L17.36 9.643a.5.5 0 0 0 0 .707l.944.944a2.41 2.41 0 0 1 0 3.408l-.944.944a.5.5 0 0 1-.707 0L8.354 7.348a.5.5 0 0 1 0-.707l.944-.944a2.41 2.41 0 0 1 3.408 0l.944.944a.5.5 0 0 0 .707 0z",
        "M9 8c-1.804 2.71-3.97 3.46-6.583 3.948a.507.507 0 0 0-.302.819l7.32 8.883a1 1 0 0 0 1.185.204C12.735 20.405 16 16.792 16 15",
    )
}

// ───────────────────────── Per-Message Metadata Store (G2-016 / G2-040) ─────────────────────────
val LocalMsgId = compositionLocalOf<Long?> { null }

/** Side-table keyed by Msg.id so cachedTokens, thoughtsTokens & computerUse flow cleanly without altering Api.kt. */
object MsgExtrasStore {
    private val cached = mutableStateMapOf<Long, Int>()
    private val thoughts = mutableStateMapOf<Long, Int>()
    private val computerUses = mutableStateMapOf<Long, ComputerUseData>()
    private val computerUseRaw = mutableStateMapOf<Long, JSONObject>()
    private val computerSessionIds = mutableStateMapOf<Long, String>()
    private val routeCardsByMessage = mutableStateMapOf<Long, List<NajeRouteCard>>()
    private val routeInfoByMessage = mutableStateMapOf<Long, RouteTurnInfo>()

    fun setUsageExtras(msgId: Long, cachedTokens: Int?, thoughtsTokens: Int?) {
        if (cachedTokens != null && cachedTokens > 0) cached[msgId] = cachedTokens
        if (thoughtsTokens != null && thoughtsTokens > 0) thoughts[msgId] = thoughtsTokens
    }

    fun cachedTokens(msgId: Long?): Int? = msgId?.let { cached[it] }
    fun thoughtsTokens(msgId: Long?): Int? = msgId?.let { thoughts[it] }

    fun setComputerUse(msgId: Long, data: ComputerUseData, raw: JSONObject? = null) {
        computerUses[msgId] = data
        if (raw != null) computerUseRaw[msgId] = raw
        setComputerSessionId(msgId, data.sessionId)
    }

    fun computerUse(msgId: Long): ComputerUseData? = computerUses[msgId]
    fun computerUseJson(msgId: Long): JSONObject? = computerUseRaw[msgId]

    fun setRouteCards(msgId: Long, cards: List<NajeRouteCard>) {
        if (cards.isNotEmpty()) routeCardsByMessage[msgId] = cards.take(2)
    }

    fun routeCards(msgId: Long): List<NajeRouteCard> = routeCardsByMessage[msgId].orEmpty()

    fun setRouteInfo(msgId: Long, info: RouteTurnInfo) {
        routeInfoByMessage[msgId] = info
    }

    fun routeInfo(msgId: Long): RouteTurnInfo? = routeInfoByMessage[msgId]

    fun setComputerSessionId(msgId: Long, sessionId: String?) {
        val clean = sessionId?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return
        computerSessionIds[msgId] = clean
        NajeComputerDesktop.attachSession(clean)
    }

    fun computerSessionId(msgId: Long): String? = computerSessionIds[msgId]
}

// ───────────────────────── G2-036: Exact Speech Synthesis (MessageBubble.tsx:495-525) ─────────────────────────
/** Exact AI Studio cleanText: strip fenced code blocks and markdown tokens `#*_~`>|`, then trim. */
fun cleanTextForSpeech(text: String): String =
    text.replace(Regex("```[\\s\\S]*?```"), "")
        .replace(Regex("[#*_~`>|]"), "")
        .trim()

/** Exact AI Studio language detection: `/[\u0600-\u06FF]/.test(cleanText) ? 'ar-SA' : 'en-US'`. */
fun detectSpeechLocale(cleanText: String): Locale =
    if (Regex("[\\u0600-\\u06FF]").containsMatchIn(cleanText)) Locale("ar", "SA") else Locale.US

/** 1:1 port of MessageBubble.tsx handleSpeakMessage: cleanText, ar-SA/en-US auto-detection, onend/onerror, unmount cancel. */
object NajeSpeechReader {
    var current by mutableStateOf<Long?>(null)
    private var tts: TextToSpeech? = null
    private val main = Handler(Looper.getMainLooper())
    /** Completion for the utterance started via [speak]; cleared when it finishes, errors, or is stopped. */
    private var pendingDone: (() -> Unit)? = null
    private var pendingId: Long? = null

    private fun takePendingDone(id: Long?): (() -> Unit)? {
        if (id == null || id != pendingId) return null
        pendingId = null
        return pendingDone.also { pendingDone = null }
    }

    private fun finishPendingDone(id: Long?) {
        takePendingDone(id)?.let { cb -> main.post { runCatching { cb() } } }
    }

    fun stopIfCurrent(id: Long) {
        if (current == id) {
            runCatching { tts?.stop() }
            current = null
            finishPendingDone(id)
        }
    }

    fun stop() {
        val id = current
        runCatching { tts?.stop() }
        current = null
        finishPendingDone(id)
    }

    fun toggle(ctx: Context, id: Long, rawText: String) {
        if (current == id) {
            runCatching { tts?.stop() }
            current = null
            finishPendingDone(id)
            return
        }
        speak(ctx, id, rawText)
    }

    /**
     * Always (re)starts speaking [rawText] for [id] at [rate] and invokes [onDone] exactly once
     * when the utterance finishes, fails, or is stopped — so callers (live-call TTS fallback)
     * can await real completion instead of guessing with a fixed delay. Never reveals
     * synthesis-engine internals to users.
     */
    fun speak(ctx: Context, id: Long, rawText: String, rate: Float = 1.0f, onDone: (() -> Unit)? = null) {
        val cleanText = cleanTextForSpeech(rawText).take(3900)
        if (cleanText.isEmpty()) {
            onDone?.let { cb -> main.post { runCatching { cb() } } }
            return
        }
        // A new utterance cuts any previous one (speakNow stops the engine), so settle
        // the previous callback first instead of leaking it when ids differ.
        val prevId = pendingId
        if (prevId != null && prevId != id) finishPendingDone(prevId)
        pendingDone = onDone
        pendingId = id
        val locale = detectSpeechLocale(cleanText)

        fun speakNow(engine: TextToSpeech) {
            runCatching { engine.stop() }
            runCatching { engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f)) }
            val res = runCatching { engine.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                runCatching { engine.setLanguage(if (locale.language == "ar") Locale("ar") else Locale.US) }
            }
            current = id
            val status = runCatching {
                engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, id.toString())
            }.getOrDefault(TextToSpeech.ERROR)
            if (status == TextToSpeech.ERROR) {
                current = null
                finishPendingDone(id)
            }
        }

        tts?.let {
            speakNow(it)
            return
        }

        var created: TextToSpeech? = null
        created = TextToSpeech(ctx.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS) {
                created?.let { engine ->
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            main.post {
                                if (utteranceId != null && current.toString() == utteranceId) current = null
                                finishPendingDone(utteranceId?.toLongOrNull())
                            }
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            main.post {
                                if (utteranceId != null && current.toString() == utteranceId) current = null
                                finishPendingDone(utteranceId?.toLongOrNull())
                            }
                        }
                        override fun onError(utteranceId: String?, errorCode: Int) {
                            main.post {
                                if (utteranceId != null && current.toString() == utteranceId) current = null
                                finishPendingDone(utteranceId?.toLongOrNull())
                            }
                        }
                    })
                    tts = engine
                    main.post { speakNow(engine) }
                }
            } else {
                main.post {
                    current = null
                    Toast.makeText(
                        ctx.applicationContext,
                        if (Lang.en) "Speech synthesis is not supported" else "القراءة الصوتية مش مدعومة على هالجهاز",
                        Toast.LENGTH_SHORT,
                    ).show()
                    finishPendingDone(id)
                }
            }
        }
    }
}

// ───────────────────────── G2-040: NajeComputerUseCard (NajeComputerUseCard.tsx) ─────────────────────────
data class ComputerActionStep(
    val stepIndex: Int,
    val action: String,
    val params: String = "",
    val reasoning: String = "",
    val screenshotBase64: String? = null,
    val status: String? = null,
    val pageTitle: String? = null,
)

data class ComputerUseData(
    val success: Boolean = true,
    val sessionId: String? = null,
    val environment: String? = null,
    val targetUrl: String = "https://google.com",
    val pageTitle: String? = null,
    val steps: List<ComputerActionStep> = emptyList(),
    val latestScreenshotBase64: String? = null,
    val latestScreenshotUrl: String? = null,
    val finalSummary: String? = null,
    val durationMs: Long? = null,
    val adkConnected: Boolean = false,
    val realBrowserExecuted: Boolean = false,
) {
    companion object {
        fun fromJson(o: JSONObject): ComputerUseData {
            val stepsArr = o.optJSONArray("steps") ?: JSONArray()
            val stepsList = buildList {
                for (i in 0 until stepsArr.length()) {
                    val s = stepsArr.optJSONObject(i) ?: continue
                    val paramsStr = s.opt("params")?.let { if (it === JSONObject.NULL) "" else it.toString() }.orEmpty()
                    add(
                        ComputerActionStep(
                            stepIndex = s.optInt("stepIndex", i + 1),
                            action = s.optString("action").ifBlank { "ACTION" },
                            params = paramsStr,
                            reasoning = s.optString("reasoning"),
                            screenshotBase64 = s.optString("screenshotBase64").takeIf { it.isNotBlank() },
                            status = s.optString("status").takeIf { it.isNotBlank() },
                            pageTitle = s.optString("pageTitle").takeIf { it.isNotBlank() },
                        )
                    )
                }
            }
            return ComputerUseData(
                success = o.optBoolean("success", true),
                sessionId = o.optString("sessionId").takeIf { it.isNotBlank() },
                environment = o.optString("environment").takeIf { it.isNotBlank() },
                targetUrl = o.optString("targetUrl").ifBlank { "https://google.com" },
                pageTitle = o.optString("pageTitle").takeIf { it.isNotBlank() },
                steps = stepsList,
                latestScreenshotBase64 = o.optString("latestScreenshotBase64").takeIf { it.isNotBlank() },
                latestScreenshotUrl = o.optString("latestScreenshotUrl").takeIf { it.isNotBlank() },
                finalSummary = o.optString("finalSummary").takeIf { it.isNotBlank() },
                durationMs = o.optLong("durationMs", -1L).takeIf { it > 0L },
                adkConnected = o.optBoolean("adkConnected", false),
                realBrowserExecuted = o.optBoolean("realBrowserExecuted", false),
            )
        }
    }
}

private fun saveComputerScreenshot(ctx: Context, screenshot: String, cleanDomain: String) {
    val filename = "naje-screen-${cleanDomain.replace(Regex("[^a-zA-Z0-9]"), "_")}-${System.currentTimeMillis()}.png"
    if (screenshot.startsWith("http://") || screenshot.startsWith("https://")) {
        download(ctx, screenshot)
        return
    }
    runCatching {
        val rawB64 = if (screenshot.startsWith("data:")) screenshot.substringAfter(",") else screenshot
        val bytes = Base64.decode(rawB64, Base64.DEFAULT)
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Naje").apply { mkdirs() }
        val out = File(dir, filename)
        out.writeBytes(bytes)
        Toast.makeText(ctx, if (Lang.en) "Saved $filename" else "انحفظت اللقطة: $filename", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(ctx, if (Lang.en) "Couldn't save screenshot" else "ما قدرنا نحفظ اللقطة", Toast.LENGTH_SHORT).show()
    }
}

/** 1:1 port of AI Studio NajeComputerUseCard.tsx. */
@Composable
fun NajeComputerUseCard(data: ComputerUseData, modifier: Modifier = Modifier, fallbackSessionId: String? = null) {
    val ctx = LocalContext.current
    val en = Lang.en
    val dark = IsDark
    var showSteps by remember { mutableStateOf(false) }
    var zoomSrc by remember { mutableStateOf<String?>(null) }

    val screenshot = data.latestScreenshotUrl ?: data.latestScreenshotBase64
    val targetUrl = data.targetUrl.ifBlank { "https://google.com" }
    val cleanDomain = targetUrl.replace(Regex("^https?://", RegexOption.IGNORE_CASE), "").substringBefore("/")
    val stepsCount = data.steps.size
    val durationSec = data.durationMs?.let { "%.1f".format(Locale.US, it / 1000.0) }

    val cardShape = RoundedCornerShape(16.dp)
    val borderCol = if (dark) Color(0xCC27272A) else Color(0xCCE4E4E7)
    val headerBg = if (dark) Color(0xE618181B) else Color(0xE6F4F4F5)
    val bodyBg = if (dark) Color(0x8009090B) else Color(0x99FAFAFA)
    val emeraldText = if (dark) Color(0xFF34D399) else Color(0xFF059669)

    val still = LocalStill.current || reducedMotion()
    val pulseAlpha by rememberInfiniteTransition(label = "cu_pulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "dot",
    )

    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .shadow(if (dark) 0.dp else 1.dp, cardShape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(cardShape)
            .background(bodyBg)
            .border(1.dp, borderCol, cardShape)
    ) {
        // Browser Chrome Window Header
        Row(
            Modifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val dotCol = if (dark) Color(0xFF3F3F46) else Color(0xFFD4D4D8)
                    repeat(3) { Box(Modifier.size(10.dp).clip(CircleShape).background(dotCol)) }
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (dark) Color(0xFF27272A) else Color(0xB3E4E4E7))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(LuMonitor, null, Modifier.size(12.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
                    Text(
                        if (en) "Naje Browser" else "متصفح ناجي",
                        color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val hasLiveBrowser = data.realBrowserExecuted || !(data.sessionId ?: fallbackSessionId).isNullOrBlank()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(LuCheckCircle2, null, Modifier.size(12.dp), tint = if (hasLiveBrowser) emeraldText else W.muted)
                    Text(
                        if (hasLiveBrowser) (if (en) "Real browser" else "تصفح حقيقي")
                        else (if (en) "Browser snapshot" else "لقطة متصفح"),
                        color = if (hasLiveBrowser) emeraldText else W.muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (!screenshot.isNullOrBlank()) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { saveComputerScreenshot(ctx, screenshot, cleanDomain) }
                            .padding(6.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = if (en) "Download screenshot" else "تنزيل لقطة الشاشة"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuDownload, null, Modifier.size(14.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(borderCol))

        // Mobile URL Bar
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (dark) Color(0x9918181B) else Color(0xB3FFFFFF))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(LuLock, null, Modifier.size(12.dp), tint = Color(0xFF059669))
            Text(
                targetUrl,
                Modifier.weight(1f),
                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))) }
                    }
                    .padding(4.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = if (en) "Open link" else "فتح الرابط"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuExternalLink, null, Modifier.size(12.dp), tint = Color(0xFFA1A1AA))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0x9927272A) else Color(0x99E4E4E7)))

        // Main Content
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Info Bar
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .graphicsLayer { alpha = if (still) 1f else pulseAlpha }
                            .clip(CircleShape)
                            .background(Color(0xFF10B981))
                    )
                    Text(
                        if (!data.pageTitle.isNullOrBlank()) {
                            if (en) "Page: ${data.pageTitle}" else "صفحة: ${data.pageTitle}"
                        } else {
                            if (en) "Page interacted & documented" else "تم التفاعل وتوثيق الصفحة بنجاح"
                        },
                        color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    Modifier.padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (durationSec != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(LuClock, null, Modifier.size(12.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A))
                            Text(
                                if (en) "${durationSec}s" else "$durationSec ثانية",
                                color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                fontSize = 11.sp,
                            )
                        }
                    }
                    if (stepsCount > 0) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (dark) Color(0xFF27272A) else Color(0xCCE4E4E7))
                                .clickable { showSteps = !showSteps }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(LuLayers, null, Modifier.size(12.dp), tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46))
                            Text(
                                if (en) "$stepsCount steps" else "$stepsCount خطوات تفاعلية",
                                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Icon(
                                if (showSteps) LuChevronUp else LuChevronDown,
                                null,
                                Modifier.size(12.dp),
                                tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                            )
                        }
                    }
                }
            }

            // Open Live Naje Computer desktop when a sessionId is present
            (data.sessionId ?: fallbackSessionId)?.trim()?.takeIf { it.isNotBlank() && it != "null" }?.let { sid ->
                Row(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(W.ink)
                        .clickable { NajeComputerDesktop.open(sid) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(LuMonitor, null, Modifier.size(14.dp), tint = W.inverse)
                    Text(
                        NajeComputerCopy.openDesktopLabel,
                        color = W.inverse,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Collapsible Steps List
            AnimatedVisibility(
                visible = showSteps && data.steps.isNotEmpty(),
                enter = fadeIn(tween(150)) + expandVertically(),
                exit = fadeOut(tween(120)) + shrinkVertically(),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (dark) Color(0xCC18181B) else Color(0xCCF4F4F5))
                        .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(LuTerminal, null, Modifier.size(14.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
                        Text(
                            if (en) "Smart browser action sequence:" else "تسلسل إجراءات التصفح الذكي:",
                            color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    data.steps.forEach { step ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    step.stepIndex.toString(),
                                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            Text(
                                step.action.uppercase(Locale.US),
                                Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (dark) Color(0xFF27272A) else Color(0x99E4E4E7))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                step.reasoning.ifBlank { step.params.ifBlank { "{}" } },
                                Modifier.weight(1f),
                                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
            }

            // Live Screenshot Viewport
            if (!screenshot.isNullOrBlank()) {
                val vpShape = RoundedCornerShape(12.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(vpShape)
                        .background(if (dark) Color(0x66000000) else Color(0x0D000000))
                        .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), vpShape)
                        .clickable { zoomSrc = screenshot }
                ) {
                    AsyncImage(
                        model = imageModel(screenshot),
                        contentDescription = data.pageTitle ?: if (en) "Naje computer screenshot" else "لقطة شاشة حاسوب ناجي",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 420.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Row(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC18181B))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(LuMaximize, null, Modifier.size(12.dp), tint = Color.White)
                        Text(
                            if (en) "Zoom screenshot" else "تكبير لقطة الشاشة",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            } else {
                val dashCol = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .drawBehind {
                            drawRoundRect(
                                color = dashCol,
                                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)),
                            )
                        }
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (en) "Commands executed successfully without returning a visual screenshot." else "اتنفّذت الأوامر بنجاح بدون ما ترجع لقطة شاشة.",
                        color = Color(0xFFA1A1AA),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    if (zoomSrc != null) {
        ZoomDialog(zoomSrc!!, dismiss = { zoomSrc = null })
    }
}

// ───────────────────────── G2-035: Image Edit Coordinate & WebChatMessageBubble ─────────────────────────
data class ImageCoord(val msgId: Long, val x: Float, val y: Float)

/** Animated ink-blot dot matching LocalMediaRenderer.tsx:189-194 (w-3 h-3 bg-zinc-950 border border-white). */
@Composable
private fun InkBlotMarker(xFraction: Float, yFraction: Float, containerSize: IntSize) {
    if (containerSize.width <= 0 || containerSize.height <= 0) return
    val scale = remember(xFraction, yFraction) { Animatable(0.3f) }
    LaunchedEffect(xFraction, yFraction) {
        scale.animateTo(1f, tween(220, easing = LinearOutSlowInEasing))
    }
    val dens = LocalDensity.current
    val halfPx = with(dens) { 6.dp.toPx() }
    val px = (xFraction.coerceIn(0f, 1f) * containerSize.width - halfPx).roundToInt()
    val py = (yFraction.coerceIn(0f, 1f) * containerSize.height - halfPx).roundToInt()
    Box(
        Modifier
            .offset { IntOffset(px, py) }
            .size(12.dp)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Color(0xFF09090B))
            .border(1.5.dp, Color.White, CircleShape)
    )
}

/**
 * Interactive image card matching LocalMediaRenderer.tsx:
 * - In normal mode: tap opens ZoomDialog.
 * - When [isEditing] is true: tap selects exact normalized `(x, y)` coordinate and renders the ink-blot marker.
 */
@Composable
private fun InteractiveMediaImage(
    url: String,
    isEditing: Boolean,
    selectedCoord: ImageCoord?,
    onSelectCoord: (Float, Float) -> Unit,
    voted: String?,
    fav: Boolean?,
    onVote: (String) -> Unit,
    onFav: () -> Unit,
    expectedAspect: Float? = null,
) {
    val en = Lang.en
    val normUrl = remember(url) { normalizeMediaUrl(url) }
    if (normUrl.isBlank()) return
    var zoom by remember { mutableStateOf(false) }
    var failed by remember(normUrl) { mutableStateOf(false) }
    var tick by remember(normUrl) { mutableIntStateOf(0) }
    var imgSize by remember { mutableStateOf(IntSize.Zero) }
    var measuredAspect by remember(normUrl) {
        mutableStateOf(expectedAspect?.takeIf { it.isFinite() && it > 0.05f } ?: MsgExtrasStore.mediaAspect(normUrl))
    }
    // ANDROID-UI-1206 (#11): never spin forever — a hung image load flips to the tap-to-retry state after 45s.
    var loaded by remember(normUrl, tick) { mutableStateOf(false) }
    val loadedNow = androidx.compose.runtime.rememberUpdatedState(loaded)
    LaunchedEffect(normUrl, tick) { kotlinx.coroutines.delay(45_000); if (!loadedNow.value) failed = true }
    val ratio = (measuredAspect ?: 1f).coerceIn(0.45f, 2.2f)
    val shape = RoundedCornerShape(16.dp)
    val borderCol = if (isEditing) W.ink else if (IsDark) Color(0x1AFFFFFF) else Color(0xFFE2E8F0)

    Box(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .widthIn(max = if (ratio < 0.85f) 320.dp else 576.dp)
            .heightIn(min = 140.dp, max = 440.dp)
            .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 0.85f)
            .clip(shape)
            .background(if (IsDark) Color(0x4D000000) else Color(0x0D000000))
            .border(if (isEditing) 1.5.dp else 1.dp, borderCol, shape)
            .onSizeChanged { imgSize = it }
            .pointerInput(isEditing, normUrl) {
                detectTapGestures { offset ->
                    if (isEditing) {
                        if (size.width > 0 && size.height > 0) {
                            val nx = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val ny = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                            onSelectCoord(nx, ny)
                        }
                    } else if (!failed) {
                        zoom = true
                    }
                }
            }
    ) {
        if (failed) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Field)
                    .clickable { failed = false; tick++ },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Refresh, if (en) "Retry" else "أعد المحاولة", tint = Muted, modifier = Modifier.size(28.dp))
                    Text(
                        if (en) "Couldn't load — tap to retry" else "ما تحمّلت — اضغط لإعادة المحاولة",
                        color = Muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        } else {
            key(tick) {
                SubcomposeAsyncImage(
                    model = imageModel(normUrl, px = 1080),
                    contentDescription = tr(R.string.s_fada903d),
                    modifier = Modifier.fillMaxSize().background(Raised).inkWipe(normUrl),
                    contentScale = ContentScale.Crop,
                    loading = {
                        Box(Modifier.fillMaxSize().background(Raised), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = Muted)
                        }
                    },
                    onSuccess = { s ->
                        loaded = true
                        val d = s.painter.intrinsicSize
                        if (d.width.isFinite() && d.height.isFinite() && d.width > 0f && d.height > 0f) {
                            val r = (d.width / d.height).coerceIn(0.45f, 2.2f)
                            measuredAspect = r
                            MsgExtrasStore.setMediaAspect(normUrl, r)
                        }
                    },
                    onError = { failed = true },
                )
            }
        }

        if (isEditing) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC09090B))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    if (selectedCoord != null) {
                        val px = (selectedCoord.x * 100).roundToInt()
                        val py = (selectedCoord.y * 100).roundToInt()
                        if (en) "Point selected ($px%, $py%)" else "تحدّدت النقطة ($px%, $py%)"
                    } else {
                        if (en) "Tap image to pick edit point" else "اضغط عالصورة لتحديد مكان التعديل"
                    },
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (selectedCoord != null) {
            InkBlotMarker(selectedCoord.x, selectedCoord.y, imgSize)
        }
    }

    if (zoom) ZoomDialog(normUrl, { zoom = false }, onVote, voted, fav, onFav)
}

/**
 * WebChat message renderer mirroring AI Studio MessageBubble.tsx 1:1 while preserving all MessageView features:
 * - G2-016: MsgMoreMenu with cachedTokens / thoughtsTokens & exact formatNajePoints
 * - G2-035: Inline image edit (Wand2 + editInstruction input + Apply/Cancel), image tap selectedCoord ink-blot, Brush (Inpaint)
 * - G2-036: Volume2 -> pulsing VolumeX using NajeSpeechReader (exact cleanText + /[\u0600-\u06FF]/ ar-SA/en-US + unmount cancel)
 * - G2-040: NajeComputerUseCard when computerUse data is attached
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun WebChatMessageBubble(
    m: Msg,
    chatType: String,
    busy: Boolean,
    onQuick: (String) -> Unit,
    onApprove: () -> Unit = {},
    onRegenerate: (() -> Unit)? = null,
    onOpenVideo: (String) -> Unit = {},
    onVersions: (() -> Unit)? = null,
    fav: Boolean? = null,
    onFav: () -> Unit = {},
    voted: String? = null,
    onVote: (String) -> Unit = {},
    onBranch: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    balance: Double? = null,
    buildChrome: Boolean = false,
    editingMessageId: Long? = null,
    onSetEditingMessageId: (Long?) -> Unit = {},
    editInstruction: String = "",
    onEditInstructionChange: (String) -> Unit = {},
    selectedCoord: ImageCoord? = null,
    onSelectCoord: (ImageCoord?) -> Unit = {},
    onOpenInpaint: (imageUrl: String, msgId: Long) -> Unit = { _, _ -> },
    hasMaskReady: Boolean = false,
    onApplyImageEdit: (msg: Msg, instruction: String) -> Unit = { _, _ -> },
    isStreaming: Boolean = false,
    latest: Boolean = false,
    tapped: Boolean = false,
) {
    val ctx = LocalContext.current
    val en = Lang.en
    val dark = IsDark
    val clip = LocalClipboardManager.current
    val topReq = remember { BringIntoViewRequester() }
    val scopeTop = rememberCoroutineScope()

    DisposableEffect(m.id) {
        onDispose { NajeSpeechReader.stopIfCurrent(m.id) }
    }

    if (m.role == "user") {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            if (m.media.size >= 2) {
                ImageDeck(m.media, alignEnd = true, width = 220.dp)
            } else {
                m.media.firstOrNull()?.let { u ->
                    var z by remember { mutableStateOf(false) }
                    AsyncImage(
                        imageModel(u),
                        null,
                        Modifier.padding(bottom = 6.dp).size(180.dp).tile(16.dp).background(Raised).clickable { z = true },
                        contentScale = ContentScale.Crop,
                    )
                    if (z) DeckViewer(listOf(u), 0) { z = false }
                }
            }
            m.attach.filterIndexed { i, _ -> m.media.isEmpty() || i >= m.media.size }.forEach { a ->
                Row(Modifier.padding(bottom = 6.dp).tile(12.dp).padding(10.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AttachFile, null, Modifier.size(14.dp), tint = Muted)
                    Spacer(Modifier.width(6.dp))
                    Text(a.take(30), fontSize = 12.sp, color = Muted)
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 48.dp), horizontalArrangement = Arrangement.End) {
                // Standing rule: user bubble light grey (UserBubbleBg).
                Text(
                    m.text,
                    Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(16.dp)).background(UserBubbleBg).padding(20.dp, 12.dp),
                    color = Ink,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        lineHeight = 24.4.sp,
                        fontWeight = FontWeight.Normal,
                        textDirection = TextDirection.Content,
                    ),
                )
            }
            if (m.kind == "pending") {
                Row(
                    Modifier.padding(top = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Outlined.Schedule, null, Modifier.size(12.dp), tint = Muted)
                    Text(if (en) "Pending…" else "بانتظار الإرسال…", color = Muted, fontSize = 11.sp)
                }
                QueuedMessageInline(m.text)
            }
        }
        return
    }

    val computerUse = MsgExtrasStore.computerUse(m.id)
    val computerSessionId = MsgExtrasStore.computerSessionId(m.id)
    val imgs = m.media.filter { isImage(it) || it.startsWith("data:image") }
    val primaryImg = imgs.firstOrNull()
    val hasMedia = m.media.isNotEmpty()
    val isEditingThis = editingMessageId == m.id
    val msgCoord = selectedCoord?.takeIf { it.msgId == m.id }

    Column(
        Modifier
            .fillMaxWidth()
            .semantics { contentDescription = tr(R.string.s_766df3f4) }
            .bringIntoViewRequester(topReq)
            .then(
                if (buildChrome) Modifier.padding(end = 28.dp).clip(RoundedCornerShape(16.dp)).background(Raised).padding(horizontal = 14.dp, vertical = 10.dp)
                else Modifier
            )
    ) {
        if (m.kind == "error") {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.errorContainer.copy(alpha = .35f)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(m.text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (onRegenerate != null && !busy) TextButton(onRegenerate) { Text(tr(R.string.ct_retry_btn)) }
            }
        } else if (m.kind == "insufficient") {
            InsufficientCard(Insufficient.parse(m.text) ?: Insufficient(0.0, 0.0, true, false, 0.0, null, null, m.text, m.text))
        } else if (m.kind == "note") {
            CompositionLocalProvider(LocalReply provides onQuick) { RichText(stripRepeatedWelcomeBack(m.text)) }
        } else {
            if (hasTimeline(m)) ThoughtTimeline(m, PreviewFlags.screen == "thinking-open")
            val ui = parseUi(stripRepeatedWelcomeBack(m.text))
            if (ui.first.isNotBlank()) CompositionLocalProvider(LocalReply provides onQuick) { RichText(ui.first) }
            ui.second?.let { html ->
                if (buildChrome) BuildResultCard(MsgExtrasStore.buildResult(m.id)) else UiPreview(html)
            }
            if (m.memoryNotes.isNotEmpty()) MemoryChips(m.memoryNotes)
        }

        // Owner spec (12/07): no quick-answer buttons under messages (same as Chat.kt, PR #45).
        if (false && m.quick.isNotEmpty()) {
            Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState())) {
                m.quick.forEach { q -> SuggestionChip({ onQuick(q) }, { Text(q) }, Modifier.padding(end = 8.dp)) }
            }
        }
        m.proposal?.takeIf { m.kind == "proposal" }?.let { ProposalCard(it, busy, onApprove, m.id) }
        m.proposal?.optJSONArray("questions")?.takeIf { m.kind == "clarify" }?.let { ClarifyCard(it, busy, onQuick, m.id, replyText = m.text) }
        if (m.steps.isNotEmpty() && !hasTimeline(m)) StepList(m.steps)
        if (wantsReceipt(m, parseUi(m.text).second != null)) CostReceipt(m, PreviewFlags.screen == "receipt-open")
        ReplyCostAffordance(m, isStreaming)
        m.videoPrompt?.let { vp ->
            Button({ onOpenVideo(vp) }, Modifier.padding(top = 12.dp).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Outlined.Movie, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr(R.string.s_cff554aa))
            }
        }

        // G2-040: ComputerUseCard takes precedence over raw screenshot media (MessageBubble.tsx:889-900)
        val pendingMedia = MsgExtrasStore.pendingMedia(m.id)
        if (computerUse != null) {
            NajeComputerUseCard(computerUse, fallbackSessionId = computerSessionId)
        } else {
            if (computerSessionId != null) {
                NajeComputerSessionCard(computerSessionId)
            }
            androidx.compose.animation.Crossfade(
                targetState = m.media.isEmpty() && pendingMedia != null,
                animationSpec = tween(260),
                label = "mediaSwap",
            ) { showPending ->
                if (showPending && pendingMedia != null) {
                    Column(Modifier.padding(top = 10.dp)) {
                        InkPlaceholder(pendingMedia.kind, pendingMedia.aspect, pendingMedia.label)
                        if (pendingMedia.kind == "video" && GenSegments.count > 1) {
                            SegmentTrack(GenSegments.index, GenSegments.count)
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        if (imgs.size == 1) {
                            // Single image: supports exact tap-for-coordinate selection when editing (G2-035)
                            InteractiveMediaImage(
                                url = imgs.first(),
                                isEditing = isEditingThis,
                                selectedCoord = msgCoord,
                                onSelectCoord = { nx, ny -> onSelectCoord(ImageCoord(m.id, nx, ny)) },
                                voted = voted,
                                fav = fav,
                                onVote = onVote,
                                onFav = onFav,
                                expectedAspect = pendingMedia?.aspect,
                            )
                            m.media.filterNot { it in imgs }.forEach { MediaItem(it, voted, fav, onVote, onFav) }
                        } else if (imgs.size >= 2) {
                            ImageDeck(imgs)
                            m.media.filterNot { it in imgs }.forEach { MediaItem(it, voted, fav, onVote, onFav) }
                        } else {
                            m.media.forEach { MediaItem(it, voted, fav, onVote, onFav) }
                        }
                    }
                }
            }
        }

        if (BotComputerUseFeed.enabled) BotComputerUseMessageExtras(m.id)

        if (m.text.length > 900) {
            TextButton({ scopeTop.launch { topReq.bringIntoView() } }, Modifier.padding(top = 4.dp)) {
                Text(if (en) "Back to top of this reply" else "ارجع لأعلى الرد", fontSize = 12.sp, color = Muted)
            }
        }

        val searchSources = SearchSourcesStore.forMessage(m.id)
        if (!isStreaming && searchSources.isNotEmpty()) {
            SearchSourcesFooterChip(sources = searchSources)
        }

        // Action row (MessageBubble.tsx:902-1053)
        val showActions = (m.text.isNotBlank() || hasMedia || computerUse != null || computerSessionId != null) && !(busy && onRegenerate == null && m.text.isEmpty() && !hasMedia && computerSessionId == null)
        if (showActions) {
            // A7 (release 226): hidden until the message is tapped; the latest reply keeps it visible (website behaviour).
            AnimatedVisibility(
                visible = latest || tapped || PreviewFlags.preview,
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(160)),
            ) {
            Box(Modifier.padding(top = 12.dp)) {
                var more by remember { mutableStateOf(PreviewFlags.screen == "msgmenu" || PreviewFlags.screen == "msgcost") }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // G2-035: Edit button (Wand2) for media
                    if (hasMedia && primaryImg != null) {
                        Row(
                            Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isEditingThis) Color(0xFF52525B) else Color.Transparent)
                                .clickable {
                                    if (isEditingThis) {
                                        onSetEditingMessageId(null)
                                        onSelectCoord(null)
                                    } else {
                                        onSetEditingMessageId(m.id)
                                    }
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(LuWandSparkles, null, Modifier.size(16.dp), tint = if (isEditingThis) Color.White else W.icon)
                            Text(
                                if (en) "Edit" else "تعديل",
                                color = if (isEditingThis) Color.White else W.icon,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        // G2-035: Brush (Inpaint) button
                        Row(
                            Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenInpaint(primaryImg, m.id) }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(LuPaintbrush, null, Modifier.size(16.dp), tint = W.icon)
                            Text(
                                if (en) "Brush" else "الفرشاة",
                                color = W.icon,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    // Download button for media
                    if (hasMedia) {
                        val targetUrl = m.media.first()
                        WIconBtn(
                            LuDownload,
                            if (en) "Download" else "تحميل",
                        ) { download(ctx, targetUrl) }
                    }

                    // 1. Copy
                    var copied by remember { mutableStateOf(false) }
                    LaunchedEffect(copied) { if (copied) { delay(2000); copied = false } }
                    WIconBtn(
                        if (copied) LuCheck else LuCopy,
                        if (copied) (if (en) "Copied" else "تم النسخ") else tr(R.string.s_eb32f766),
                        tint = if (copied) W.ink else W.icon,
                    ) {
                        clip.setText(AnnotatedString(m.text))
                        copied = true
                    }

                    // 2. Thumbs Up
                    WIconBtn(
                        LuThumbsUp,
                        if (en) "Helpful" else "مفيد",
                        active = voted == "up",
                        tint = if (voted == "up") W.ink else W.icon,
                    ) { onVote("up") }

                    // 3. Thumbs Down
                    WIconBtn(
                        LuThumbsDown,
                        if (en) "Not helpful" else "غير مفيد",
                        active = voted == "down",
                        tint = if (voted == "down") W.ink else W.icon,
                    ) { onVote("down") }

                    // 4. Read Aloud / Speaker (G2-036: Volume2 -> pulsing VolumeX)
                    val speaking = NajeSpeechReader.current == m.id
                    val stillSpeak = LocalStill.current
                    val speakPulse by rememberInfiniteTransition(label = "speak").animateFloat(
                        initialValue = 1f,
                        targetValue = 0.45f,
                        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
                        label = "sp",
                    )
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (speaking) W.icon.copy(alpha = .15f) else Color.Transparent)
                            .clickable { NajeSpeechReader.toggle(ctx, m.id, m.text) }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (speaking) {
                                    if (en) "Stop reading" else "إيقاف القراءة الصوتية"
                                } else {
                                    if (en) "Read aloud" else "قراءة الرسالة صوتياً"
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (speaking) LuVolumeX else LuVolume2,
                            null,
                            Modifier
                                .size(18.dp)
                                .graphicsLayer { alpha = if (speaking && !stillSpeak) speakPulse else 1f },
                            tint = if (speaking) W.ink else W.icon,
                        )
                    }

                    // 5. Share
                    WIconBtn(LuShare2, if (en) "Share message" else "مشاركة الرسالة") {
                        ctx.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m.text),
                                tr(R.string.s_81a50c9d),
                            )
                        )
                    }

                    // 6. More Options (G2-016)
                    WIconBtn(LuEllipsisVertical, if (en) "More options" else "المزيد من الخيارات", active = more) { more = true }
                }

                MsgMoreMenu(
                    open = more,
                    dismiss = { more = false },
                    onBranch = onBranch,
                    onRetry = onRegenerate,
                    onSearch = onSearch,
                    cost = m.cost,
                    balance = balance,
                    tokensIn = m.tokIn,
                    tokensOut = m.tokOut,
                    fav = fav,
                    onFav = onFav,
                    extra = listOfNotNull(onVersions?.let { v -> Triple(LuRefreshCw, tr(R.string.s_70c71ac7), v) }),
                    tokensCached = MsgExtrasStore.cachedTokens(m.id),
                    tokensThoughts = MsgExtrasStore.thoughtsTokens(m.id),
                )
            }
            }
        }

        // G2-035: Inline edit instruction row (MessageBubble.tsx:1055-1089)
        AnimatedVisibility(
            visible = isEditingThis,
            enter = fadeIn(tween(150)) + expandVertically(),
            exit = fadeOut(tween(120)) + shrinkVertically(),
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasMaskReady || msgCoord != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (hasMaskReady) {
                            Text(
                                if (en) "Brush mask ready" else "قناع الفرشاة جاهز",
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x2010B981))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                color = if (dark) Color(0xFF34D399) else Color(0xFF047857),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (msgCoord != null) {
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(W.zinc100)
                                    .border(1.dp, W.line, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    "(${(msgCoord.x * 100).roundToInt()}%, ${(msgCoord.y * 100).roundToInt()}%)",
                                    color = W.ink,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Box(Modifier.clickable { onSelectCoord(null) }.padding(2.dp)) {
                                    Icon(LuX, null, Modifier.size(11.dp), tint = W.muted)
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (dark) Color(0xFF09090B) else Color.White)
                            .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (editInstruction.isEmpty()) {
                            Text(
                                if (en) "Write your edit here…" else "اكتب تعديلك هون...",
                                color = W.muted,
                                fontSize = 14.sp,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = editInstruction,
                            onValueChange = onEditInstructionChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Default,
                                textDirection = TextDirection.Content,
                            ),
                            cursorBrush = SolidColor(W.ink),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (editInstruction.trim().isNotEmpty()) {
                                    onApplyImageEdit(m, editInstruction.trim())
                                }
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (dark) Color.White else Color(0xFF18181B))
                            .clickable(enabled = editInstruction.trim().isNotEmpty()) {
                                if (editInstruction.trim().isNotEmpty()) {
                                    onApplyImageEdit(m, editInstruction.trim())
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (en) "Apply" else "تطبيق",
                            color = if (dark) Color(0xFF18181B) else Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onSetEditingMessageId(null)
                                onSelectCoord(null)
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (en) "Cancel" else "إلغاء",
                            color = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }
}

