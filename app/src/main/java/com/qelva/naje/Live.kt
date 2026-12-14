package com.qelva.naje

import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ClosedCaption
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

private fun L(ar: String, en: String) = if (Lang.en) en else ar
private val EndRed = Color(0xFFE5484D)
/** G5-045: Vermilion active live control pill color (#f95700) + 25% shadow color (#f95700/25) from NajeLiveCallOverlay.tsx. */
val LiveOrange = Color(0xFFF95700)
val LiveOrangeShadow = Color(0x40F95700)
val LiveEndRed = Color(0xFFF25749)

/** G5-043: Lucide icons used by NajeLiveCallOverlay.tsx & VoiceChatPanel.tsx with exact strokeWidth = 2f. */
val LuVideo: ImageVector by lazy {
    lu(
        "video",
        "m16 13 5.223 3.482a.5.5 0 0 0 .777-.416V7.87a.5.5 0 0 0-.752-.432L16 10.5",
        "M4 6H14A2 2 0 0 1 16 8V16A2 2 0 0 1 14 18H4A2 2 0 0 1 2 16V8A2 2 0 0 1 4 6z",
        sw = 2f,
    )
}
val LuMonitorUp: ImageVector by lazy {
    lu(
        "monitor-up",
        "m9 10 3-3 3 3",
        "M12 13V7",
        "M4 3H20A2 2 0 0 1 22 5V15A2 2 0 0 1 20 17H4A2 2 0 0 1 2 15V5A2 2 0 0 1 4 3z",
        "M12 17v4",
        "M8 21h8",
        sw = 2f,
    )
}
val LuMicOff: ImageVector by lazy {
    lu(
        "mic-off",
        "m2 2 20 20",
        "M18.89 13.23A7.12 7.12 0 0 0 19 12v-2",
        "M5 10v2a7 7 0 0 0 12 5",
        "M15 9.34V5a3 3 0 0 0-5.68-1.33",
        "M9 9v3a3 3 0 0 0 5.12 2.12",
        "M12 19v3",
        sw = 2f,
    )
}
val LuPhoneOff: ImageVector by lazy {
    lu(
        "phone-off",
        "M10.1 13.9a14 14 0 0 0 3.732 2.668 1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2 18 18 0 0 1-12.728-5.272",
        "M22 2 2 22",
        "M4.76 13.582A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 .244.473",
        sw = 2f,
    )
}
val LuLightbulb: ImageVector by lazy {
    lu(
        "lightbulb",
        "M15 14c.2-1 .7-1.7 1.5-2.5 1-.9 1.5-2.2 1.5-3.5A6 6 0 0 0 6 8c0 1 .2 2.2 1.5 3.5.7.7 1.3 1.5 1.5 2.5",
        "M9 18h6",
        "M10 22h4",
        sw = 2f,
    )
}
val LuBookOpen: ImageVector by lazy {
    lu(
        "book-open",
        "M12 7v14",
        "M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z",
        sw = 2f,
    )
}
val LuTrophy: ImageVector by lazy {
    lu(
        "trophy",
        "M10 14.66v1.626a2 2 0 0 1-.976 1.696A5 5 0 0 0 7 21.978",
        "M14 14.66v1.626a2 2 0 0 0 .976 1.696A5 5 0 0 1 17 21.978",
        "M18 9h1.5a1 1 0 0 0 0-5H18",
        "M4 22h16",
        "M6 9a6 6 0 0 0 12 0V3a1 1 0 0 0-1-1H7a1 1 0 0 0-1 1z",
        "M6 9H4.5a1 1 0 0 1 0-5H6",
        sw = 2f,
    )
}
val LuStethoscope: ImageVector by lazy {
    lu(
        "stethoscope",
        "M11 2v2",
        "M5 2v2",
        "M5 3H4a2 2 0 0 0-2 2v4a6 6 0 0 0 12 0V5a2 2 0 0 0-2-2h-1",
        "M8 15a6 6 0 0 0 12 0v-3",
        "M18 10a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
        sw = 2f,
    )
}

private fun livePrefs(c: Context) = c.getSharedPreferences("naje", Context.MODE_PRIVATE)

/**
 * G5-050: Persist all live voice settings locally via Prefs (voice, persona, activationMode, voiceSpeed, audioOutputDevice),
 * mirroring NajeLiveCallOverlay.tsx localStorage persistence.
 */
fun Prefs.liveVoice(c: Context): String =
    (livePrefs(c).getString("live_voice", null) ?: livePrefs(c).getString("naje_live_voice", null))
        ?.takeIf { id -> LiveVoices.any { it.id == id } }
        ?: LiveVoices.first().id

fun Prefs.setLiveVoice(c: Context, v: String) =
    livePrefs(c).edit().putString("live_voice", v).putString("naje_live_voice", v).apply()

fun Prefs.liveActivation(c: Context): String =
    (livePrefs(c).getString("live_activation", null) ?: livePrefs(c).getString("naje_live_activation", "auto"))
        .let { if (it == "ptt") "ptt" else "auto" }

fun Prefs.setLiveActivation(c: Context, v: String) {
    val norm = if (v == "ptt") "ptt" else "auto"
    livePrefs(c).edit().putString("live_activation", norm).putString("naje_live_activation", norm).apply()
}

fun Prefs.liveSpeed(c: Context): Float =
    livePrefs(c).getFloat("live_speed", Float.NaN)
        .let {
            if (!it.isNaN()) it
            else livePrefs(c).getString("naje_live_speed", null)?.toFloatOrNull() ?: 1.0f
        }
        .coerceIn(0.5f, 2.0f)

fun Prefs.setLiveSpeed(c: Context, v: Float) {
    val clamped = v.coerceIn(0.5f, 2.0f)
    livePrefs(c).edit().putFloat("live_speed", clamped).putString("naje_live_speed", clamped.toString()).apply()
}

fun Prefs.liveOutputDevice(c: Context): String =
    (livePrefs(c).getString("live_output_device", null) ?: livePrefs(c).getString("naje_live_output_device", "speaker"))
        .let { if (it == "earpiece") "earpiece" else "speaker" }

fun Prefs.setLiveOutputDevice(c: Context, v: String) {
    val norm = if (v == "earpiece") "earpiece" else "speaker"
    livePrefs(c).edit().putString("live_output_device", norm).putString("naje_live_output_device", norm).apply()
}

private fun savedLiveVoice(c: Context): String = Prefs.liveVoice(c)
private fun saveLiveVoice(c: Context, v: String) = Prefs.setLiveVoice(c, v)
private fun savedLiveActivation(c: Context): String = Prefs.liveActivation(c)
private fun saveLiveActivation(c: Context, v: String) = Prefs.setLiveActivation(c, v)
private fun savedLiveSpeed(c: Context): Float = Prefs.liveSpeed(c)
private fun saveLiveSpeed(c: Context, v: Float) = Prefs.setLiveSpeed(c, v)
private fun savedLiveOutputDevice(c: Context): String = Prefs.liveOutputDevice(c)
private fun saveLiveOutputDevice(c: Context, v: String) = Prefs.setLiveOutputDevice(c, v)

val LuPlay: ImageVector by lazy {
    lu("play", "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z", sw = 2f)
}
val LuArrowLeftRight: ImageVector by lazy {
    lu("arrow-left-right", "M8 3 4 7l4 4", "M4 7h16", "m16 21 4-4-4-4", "M20 17H4", sw = 2f)
}
val LuZap: ImageVector by lazy {
    lu("zap", "M4 14a1 1 0 0 1-.78-1.63l9.9-10.2a.5.5 0 0 1 .86.46l-1.92 6.02A1 1 0 0 0 13 10h7a1 1 0 0 1 .78 1.63l-9.9 10.2a.5.5 0 0 1-.86-.46l1.92-6.02A1 1 0 0 0 11 14z", sw = 2f)
}
val LuSlidersHorizontal: ImageVector by lazy {
    lu(
        "sliders-horizontal",
        "M21 4h-7", "M10 4H3",
        "M21 12h-9", "M8 12H3",
        "M21 20h-5", "M12 20H3",
        "M14 2v4", "M8 10v4", "M16 18v4",
        sw = 2f,
    )
}
val LuSearch: ImageVector by lazy {
    lu("search", "M11 3a8 8 0 1 0 0 16a8 8 0 1 0 0-16z", "m21 21-4.34-4.34", sw = 2f)
}
private val LuCheckBold: ImageVector by lazy {
    lu("check-bold", "M20 6 9 17l-5-5", sw = 2.8f)
}
private val LuCheck25: ImageVector by lazy {
    lu("check-25", "M20 6 9 17l-5-5", sw = 2.5f)
}

// G5-021 / G5-043: Persona icons ported 1:1 from NajeLiveCallOverlay.tsx:renderPersonaIcon (lines 81-130)
private val LuPersonaAssistant: ImageVector get() = LuLightbulb
private val LuPersonaTherapist: ImageVector by lazy {
    lu(
        "persona-therapist",
        "M19 9V6a2 2 0 0 0-2-2H7a2 2 0 0 0-2 2v3",
        "M3 16a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-5a2 2 0 0 0-4 0v2H7v-2a2 2 0 0 0-4 0Z",
        "M5 18v2",
        "M19 18v2",
        sw = 2f,
    )
}
private val LuPersonaStoryteller: ImageVector get() = LuBookOpen
private val LuPersonaKidsStory: ImageVector by lazy {
    ImageVector.Builder("persona-kids-story", 24.dp, 24.dp, 24f, 24f).apply {
        val strokePaths = listOf(
            "M4.5 7a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0",
            "M14.5 7a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0",
            "M6 13a6 6 0 1 0 12 0a6 6 0 1 0 -12 0",
            "M10.5 14.5c.8.7 2.2.7 3 0",
        )
        strokePaths.forEach { d ->
            addPath(
                addPathNodes(d),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        val eyePaths = listOf(
            "M9.2 11.5a0.8 0.8 0 1 0 1.6 0a0.8 0.8 0 1 0 -1.6 0",
            "M13.2 11.5a0.8 0.8 0 1 0 1.6 0a0.8 0.8 0 1 0 -1.6 0",
        )
        eyePaths.forEach { d ->
            addPath(
                addPathNodes(d),
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
}
private val LuPersonaKidsTrivia: ImageVector get() = LuTrophy
private val LuPersonaMeditation: ImageVector by lazy {
    lu(
        "persona-meditation",
        "M8.8 7a3.2 1.8 0 1 0 6.4 0a3.2 1.8 0 1 0 -6.4 0",
        "M7.2 12a4.8 2.2 0 1 0 9.6 0a4.8 2.2 0 1 0 -9.6 0",
        "M5.5 17.5a6.5 2.5 0 1 0 13 0a6.5 2.5 0 1 0 -13 0",
        sw = 2f,
    )
}
private val LuPersonaDoctor: ImageVector get() = LuStethoscope
private val LuPersonaConspiracy: ImageVector by lazy {
    lu(
        "persona-conspiracy",
        "M7 11a5 5 0 0 1 10 0",
        "M3 12.5a9 3.5 0 1 0 18 0a9 3.5 0 1 0 -18 0",
        "M8 16l-1.5 3",
        "M12 16v3.5",
        "M16 16l1.5 3",
        sw = 2f,
    )
}

fun personaIconVector(icon: String): ImageVector = when (icon) {
    "therapist" -> LuPersonaTherapist
    "storyteller" -> LuPersonaStoryteller
    "kids_story" -> LuPersonaKidsStory
    "kids_trivia" -> LuPersonaKidsTrivia
    "meditation" -> LuPersonaMeditation
    "doctor" -> LuPersonaDoctor
    "conspiracy" -> LuPersonaConspiracy
    else -> LuPersonaAssistant
}

@Composable
fun RenderPersonaIcon(
    icon: String,
    modifier: Modifier = Modifier.size(20.dp),
    tint: Color = LocalContentColor.current,
) {
    Icon(
        imageVector = personaIconVector(icon),
        contentDescription = null,
        modifier = modifier,
        tint = tint,
    )
}

/** Voice chat configuration payload state (mirrors VoiceChatPanel.tsx buildVoiceChatPayload). */
data class VoiceChatPayloadState(
    val voiceMode: String = "single",
    val voiceTier: String = "core",
    val selectedVoice: String = "Kore",
    val speaker1Voice: String = "Puck",
    val speaker2Voice: String = "Kore",
    val speaker1Name: String = "",
    val speaker2Name: String = "",
    val deliveryStyle: String = "default",
)

/** Mirrors VoiceChatPanel.tsx buildVoiceChatPayload for 1:1 server parity. */
fun buildVoiceChatPayload(state: VoiceChatPayloadState): JSONObject = JSONObject()
    .put("voiceMode", state.voiceMode)
    .put("voiceTier", state.voiceTier.ifBlank { "core" })
    .put("selectedVoice", state.selectedVoice)
    .put("speaker1Voice", state.speaker1Voice)
    .put("speaker2Voice", state.speaker2Voice)
    .put("speaker1Name", state.speaker1Name)
    .put("speaker2Name", state.speaker2Name)
    .put("deliveryStyle", state.deliveryStyle)

/** Voice script billing estimate (mirrors src/lib/voicePricing.ts calcVoicePointsCost). */
data class VoiceCostEstimate(
    val chars: Int,
    val perChar: Double,
    val cost: Double,
)

fun spokenTextFromVoiceScript(script: String): String {
    if (script.isEmpty()) return ""
    return script.split('\n').joinToString(" ") { line ->
        val idx = line.indexOf(':')
        if (idx >= 0) line.substring(idx + 1) else line
    }
}

fun countBillableVoiceChars(text: String): Int {
    if (text.isEmpty()) return 0
    return text.replace(Regex("\\s+"), " ").trim().length
}

fun calcVoicePointsCost(
    text: String,
    tier: String = "core",
    pointsPerCharacter: Double? = null,
    pointsPerCharacterPro: Double? = null,
    minCost: Double? = null,
): VoiceCostEstimate {
    val vCfg = GenPricing.cfg?.optJSONObject("voice")
    val basePerChar = pointsPerCharacter
        ?: vCfg?.optDouble("pointsPerCharacter", 0.01)?.takeIf { !it.isNaN() }
        ?: 0.01
    val proPerChar = pointsPerCharacterPro
        ?: vCfg?.optDouble("pointsPerCharacterPro", basePerChar)?.takeIf { !it.isNaN() }
        ?: basePerChar
    val perChar = if (tier == "pro") proPerChar else basePerChar
    val min = minCost
        ?: vCfg?.optDouble("minCost", 0.1)?.takeIf { !it.isNaN() }
        ?: 0.1
    val chars = countBillableVoiceChars(text)
    val cost = if (chars <= 0) min else maxOf(min, kotlin.math.round(chars * perChar * 10000.0) / 10000.0)
    return VoiceCostEstimate(chars = chars, perChar = perChar, cost = cost)
}

data class DualScriptLine(
    val speaker: String,
    val speakerName: String,
    val text: String,
    val lineNum: Int,
)

data class DualScriptParseResult(
    val parsed: List<DualScriptLine>,
    val errors: List<String>,
    val isValid: Boolean,
    val isInformalNarrative: Boolean,
)

/** Mirrors VoiceChatPanel.tsx parseDualScriptLines. */
fun parseDualScriptLines(text: String, spk1Name: String, spk2Name: String): DualScriptParseResult {
    val lines = text.split('\n')
    val spk1Trimmed = spk1Name.trim().lowercase(Locale.ROOT)
    val spk2Trimmed = spk2Name.trim().lowercase(Locale.ROOT)
    val parsed = mutableListOf<DualScriptLine>()
    val errors = mutableListOf<String>()

    val hasColons = text.contains(':')
    val informalRegex = Regex("بيقول|ترد|قال|قالت|سأل|أجاب|بيحكي|تقول|بدون")
    val isInformalNarrative = !hasColons || informalRegex.containsMatchIn(text)

    var activeSpeaker: String? = null
    var activeSpeakerName = ""

    lines.forEachIndexed { i, rawLine ->
        val line = rawLine.trim()
        if (line.isEmpty()) return@forEachIndexed
        val colonIdx = line.indexOf(':')
        if (colonIdx == -1) {
            if (activeSpeaker != null && parsed.isNotEmpty()) {
                val prev = parsed.last()
                parsed[parsed.lastIndex] = prev.copy(text = if (prev.text.isNotEmpty()) "${prev.text} $line" else line)
                return@forEachIndexed
            }
            if (!isInformalNarrative) {
                errors += L("السطر ${i + 1} ناقصه اسم المتحدث ($spk1Name:)", "Line ${i + 1} is missing a speaker prefix ($spk1Name:)")
            }
            parsed += DualScriptLine("informal", L("سرد", "Narrative"), line, i + 1)
            return@forEachIndexed
        }

        val speakerPart = line.substring(0, colonIdx).trim()
        val dialoguePart = line.substring(colonIdx + 1).trim()
        val speakerLower = speakerPart.lowercase(Locale.ROOT)

        when {
            spk1Trimmed.isNotEmpty() && speakerLower == spk1Trimmed -> {
                activeSpeaker = "speaker1"
                activeSpeakerName = speakerPart
                parsed += DualScriptLine("speaker1", speakerPart, dialoguePart, i + 1)
            }
            spk2Trimmed.isNotEmpty() && speakerLower == spk2Trimmed -> {
                activeSpeaker = "speaker2"
                activeSpeakerName = speakerPart
                parsed += DualScriptLine("speaker2", speakerPart, dialoguePart, i + 1)
            }
            activeSpeaker != null && speakerPart.length > 28 && parsed.isNotEmpty() -> {
                val prev = parsed.last()
                parsed[parsed.lastIndex] = prev.copy(text = "${prev.text} $line".trim())
            }
            else -> {
                activeSpeaker = null
                activeSpeakerName = ""
                if (!isInformalNarrative) {
                    errors += L(
                        "السطر ${i + 1}: المتحدث «$speakerPart» مش مطابق لـ $spk1Name أو $spk2Name",
                        "Line ${i + 1}: Speaker \"$speakerPart\" doesn't match $spk1Name or $spk2Name"
                    )
                }
                parsed += DualScriptLine("informal", speakerPart.ifEmpty { activeSpeakerName }, dialoguePart, i + 1)
            }
        }
    }
    return DualScriptParseResult(parsed, errors, errors.isEmpty(), isInformalNarrative)
}

/** Configuration produced by DualSpeakersSetupModal (mirrors VoiceChatPanel.tsx). */
data class DualSpeakersConfig(
    val name1: String,
    val name2: String,
    val voice1: String,
    val voice2: String,
)

/**
 * Audio sample preview player for Live & Dual-Speaker voice pickers (mirrors Chat.tsx playVoicePreview).
 * Plays GET /api/voice-sample?voice=<voiceName> with MediaPlayer and falls back to on-device TTS on error.
 */
object VoicePreviewPlayer {
    var playing by mutableStateOf<String?>(null)
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingTtsVoiceId: String? = null
    private val ttsStarting = AtomicBoolean(false)
    private val main = Handler(Looper.getMainLooper())

    internal val liveSampleMap = mapOf(
        "ara" to "Zephyr",
        "sol" to "Puck",
        "nour" to "Kore",
        "rami" to "Charon",
        "zaid" to "Fenrir",
    )

    private fun resolveSampleVoice(voiceId: String): String =
        LiveVoices.firstOrNull { it.id.equals(voiceId, ignoreCase = true) }?.engineVoice
            ?: liveSampleMap[voiceId.lowercase(Locale.ROOT)]
            ?: VOICES.firstOrNull { it.id.equals(voiceId, ignoreCase = true) }?.id
            ?: voiceId

    private fun resolveLabel(voiceId: String): String =
        LiveVoices.firstOrNull { it.id.equals(voiceId, ignoreCase = true) }?.label
            ?: VOICES.firstOrNull { it.id.equals(voiceId, ignoreCase = true) }?.ar
            ?: voiceId

    fun toggle(ctx: Context, voiceId: String, preview: Boolean = false) {
        if (playing == voiceId) {
            stop()
            return
        }
        stop()
        playing = voiceId
        if (preview) return

        val sampleVoice = resolveSampleVoice(voiceId)
        val url = BuildConfig.API_BASE + "/api/voice-sample?voice=" + URLEncoder.encode(sampleVoice, "UTF-8")
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { mp ->
                    if (player === mp && playing == voiceId) runCatching { mp.start() }
                    else runCatching { mp.release() }
                }
                setOnCompletionListener { mp ->
                    main.post {
                        runCatching { mp.release() }
                        if (player === mp) {
                            player = null
                            if (playing == voiceId) playing = null
                        }
                    }
                }
                setOnErrorListener { mp, _, _ ->
                    main.post {
                        runCatching { mp.release() }
                        if (player === mp) {
                            player = null
                            if (playing == voiceId) fallbackTts(ctx, voiceId)
                        }
                    }
                    true
                }
            }
            player = mp
            mp.prepareAsync()
        }.onFailure {
            releasePlayer()
            fallbackTts(ctx, voiceId)
        }
    }

    private fun fallbackTts(ctx: Context, voiceId: String) {
        fun speak(engine: TextToSpeech, targetVoiceId: String) {
            val label = resolveLabel(targetVoiceId)
            val sampleText = L("مرحباً، أنا صوت $label في منصة ناجي.", "Hello, I am the $label voice on NAJE.")
            engine.language = if (Lang.en) Locale.ENGLISH else Locale("ar")
            engine.setSpeechRate(0.95f)
            engine.speak(sampleText, TextToSpeech.QUEUE_FLUSH, null, targetVoiceId)
        }
        val readyEngine = if (ttsReady) tts else null
        if (readyEngine != null) {
            speak(readyEngine, voiceId)
            return
        }
        pendingTtsVoiceId = voiceId
        if (!ttsStarting.compareAndSet(false, true)) return
        var created: TextToSpeech? = null
        created = TextToSpeech(ctx.applicationContext) { st ->
            main.post {
                ttsStarting.set(false)
                val e = created ?: tts
                if (st == TextToSpeech.SUCCESS && e != null && tts === e) {
                    ttsReady = true
                    e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(u: String?) {}
                        override fun onDone(u: String?) { main.post { if (playing == u) playing = null } }
                        @Deprecated("Deprecated in Java")
                        override fun onError(u: String?) { main.post { if (playing == u) playing = null } }
                    })
                    val target = pendingTtsVoiceId
                    pendingTtsVoiceId = null
                    if (target != null && playing == target) speak(e, target)
                } else {
                    ttsReady = false
                    if (tts === e) tts = null
                    runCatching { e?.shutdown() }
                    val target = pendingTtsVoiceId
                    pendingTtsVoiceId = null
                    if (target != null && playing == target) playing = null
                }
            }
        }
        tts = created
    }

    private fun releasePlayer() {
        val mp = player
        player = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
    }

    fun stop() {
        releasePlayer()
        pendingTtsVoiceId = null
        runCatching { tts?.stop() }
        playing = null
    }

    fun release() {
        stop()
        ttsStarting.set(false)
        ttsReady = false
        val engine = tts
        tts = null
        runCatching { engine?.shutdown() }
    }
}

/** Server feature flags. Release builds show doors only when the server says the route is live. */
object Caps {
    // bots / botsCompute: missing key = false. Hide Omar until capabilities.bots===true; never acquire until botsCompute.
    var live by mutableStateOf(false); var learn by mutableStateOf(false); var build by mutableStateOf(false); var forms by mutableStateOf(true)
    var bots by mutableStateOf(false); var botsCompute by mutableStateOf(false)
    internal val loadGate = CapsLoadGate()
    suspend fun load(force: Boolean = false) {
        if (!loadGate.tryBegin(force)) return
        var ok = false
        try {
            val j = Backend.capabilities()
            if (j != null) {
                val snap = capsFromCapabilitiesJson(j)
                withContext(Dispatchers.Main.immediate) {
                    live = snap.live
                    learn = snap.learn
                    build = snap.build
                    forms = snap.forms
                    bots = snap.bots
                    botsCompute = snap.botsCompute
                }
                ok = true
            }
        } finally {
            loadGate.complete(success = ok)
        }
    }
    suspend fun reload() = load(force = true)
    /** 503 bots_offline from any /api/bots* — hide the section; never toast as connection error. */
    fun markBotsOffline() { bots = false; botsCompute = false }
    /** Sign-out wipe: the next account must re-fetch its own capabilities. */
    fun clear() { live = false; learn = false; build = false; forms = true; bots = false; botsCompute = false; loadGate.resetForTest() }
}

object LiveCall {
    var open by mutableStateOf(false)
    var onLiveDraftChange: ((LiveCallDraftState?) -> Unit)? = null
    var onOpenAttachmentMenu: (() -> Unit)? = null
}

/** Per-user flags from GET /api/me/flags; the server decides (no client email list). Naje Motion (ident studio) stays hidden until the server says motion=true. Video chat is available to everyone. */
object UserFlags {
    var admin by mutableStateOf(false); var motion by mutableStateOf(false)
    /** nov27-12a: server `meteredBilling` boolean (separate from NAJE_CAPS). Off = the usage section, budget card and nudges stay hidden. */
    var metered by mutableStateOf(false)
    private var forUid: String? = null
    suspend fun load() { val u = Backend.uid ?: run { clear(); return }; if (forUid == u) return
        runCatching { JSONObject(Backend.get("/api/me/flags")) }.onSuccess { j -> admin = j.optBoolean("admin"); motion = j.optBoolean("motion"); metered = j.optBoolean("meteredBilling"); forUid = u } }
    /** Sign-out wipe: no admin/motion doors for the next account on this device. */
    fun clear() { admin = false; motion = false; metered = false; forUid = null }
    fun type(t: String) = t
}
/** original = the raw speech-to-text line when Naje Lite corrected it (tap shows it). */
data class Caption(val role: String, val text: String, val original: String? = null)

/** G5-022: Exact NAJE_LIVE_VOICES from NajeLiveCallOverlay.tsx (lines 48-61). */
data class LiveVoiceOption(
    val id: String,
    val label: String,
    val engineVoice: String,
    val desc: String,
)

val LiveVoices get() = listOf(
    LiveVoiceOption("Ara", "Ara", "Zephyr", L("صوت طبيعي ودافي ومتوازن", "Natural, warm & balanced voice")),
    LiveVoiceOption("Sol", "Sol", "Puck", L("صوت حيوي وودود وسريع البديهة", "Lively, friendly & quick-witted voice")),
    LiveVoiceOption("Nour", "Nour", "Kore", L("صوت هادي وواضح ومريح", "Calm, clear & soothing voice")),
    LiveVoiceOption("Rami", "Rami", "Charon", L("صوت عميق وواثق ورزين", "Deep, confident & composed voice")),
    LiveVoiceOption("Zaid", "Zaid", "Fenrir", L("صوت قوي وحماسي ومعبّر", "Strong, energetic & expressive voice")),
)

/** G5-021: Exact NAJE_LIVE_PERSONAS from NajeLiveCallOverlay.tsx (lines 63-79). */
data class LivePersonaOption(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val icon: String = id,
)

val LivePersonas get() = listOf(
    LivePersonaOption("assistant", L("مساعد", "Assistant"), icon = "assistant"),
    LivePersonaOption("therapist", L("\"المعالج النفسي\"", "\"Therapist\""), icon = "therapist"),
    LivePersonaOption("storyteller", L("راوي", "Storyteller"), icon = "storyteller"),
    LivePersonaOption("kids_story", L("وقت القصة", "Story time"), L("أطفال", "Kids"), icon = "kids_story"),
    LivePersonaOption("kids_trivia", L("لعبة تريفيا", "Trivia game"), L("أطفال", "Kids"), icon = "kids_trivia"),
    LivePersonaOption("meditation", L("تأمل", "Meditation"), icon = "meditation"),
    LivePersonaOption("doctor", L("\"الطبيب\"", "\"Doctor\""), icon = "doctor"),
    LivePersonaOption("conspiracy", L("مؤامرة", "Conspiracy"), icon = "conspiracy"),
)

/** G5-024: Deduplicating merge of spell corrections (1:1 port of NajeLiveCallOverlay.tsx:159-174). */
private fun mergeCorrections(
    a: List<SpellCorrectionItem>,
    b: List<SpellCorrectionItem>,
): List<SpellCorrectionItem> {
    val out = mutableListOf<SpellCorrectionItem>()
    val seen = mutableSetOf<String>()
    for (item in a + b) {
        if (item.original.isBlank() || item.corrected.isBlank() || item.original == item.corrected) continue
        val key = "${item.original}->${item.corrected}"
        if (seen.add(key)) out += item
    }
    return out
}

/** Extract word-level corrections when server returns a corrected user transcript. */
private fun extractWordCorrections(original: String, corrected: String): List<SpellCorrectionItem> {
    val origTokens = original.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val corrTokens = corrected.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (origTokens.isEmpty() || corrTokens.isEmpty() || origTokens.size != corrTokens.size) {
        return if (original.isNotBlank() && corrected.isNotBlank() && original.trim() != corrected.trim()) {
            listOf(SpellCorrectionItem(original.trim(), corrected.trim()))
        } else emptyList()
    }
    val out = mutableListOf<SpellCorrectionItem>()
    val punct = ".,!?،؛:()\"'«»"
    for (i in origTokens.indices) {
        val o = origTokens[i].trim { it in punct }
        val c = corrTokens[i].trim { it in punct }
        if (o.isNotEmpty() && c.isNotEmpty() && o != c) {
            out += SpellCorrectionItem(o, c)
        }
    }
    return out
}

/**
 * G5-035: WebAudio AnalyserNode equivalent (fftSize=256, smoothingTimeConstant=0.5, Blackman window,
 * minDecibels=-100, maxDecibels=-30) producing true time-domain RMS, speechBandAvg (bins 1..16),
 * and the 5-bar equalizer levels matching NajeLiveCallOverlay.tsx lines 839-884.
 */
private class LiveAudioAnalyser(
    private val fftSize: Int = 256,
    private val smoothingTimeConstant: Float = 0.5f,
) {
    data class AnalysisResult(
        val rms: Float,
        val speechBandAvg: Float,
        val levels: List<Float>,
    )

    private val half = fftSize / 2
    private val window = DoubleArray(fftSize) { i ->
        val x = 2.0 * PI * i / (fftSize - 1)
        0.42 - 0.5 * cos(x) + 0.08 * cos(2.0 * x)
    }
    private val sampleRing = FloatArray(fftSize)
    private val re = DoubleArray(fftSize)
    private val im = DoubleArray(fftSize)
    private val smoothedMag = DoubleArray(half)
    private val freqBytes = FloatArray(half)

    fun reset() {
        sampleRing.fill(0f)
        smoothedMag.fill(0.0)
        freqBytes.fill(0f)
    }

    fun analyzePcm16(pcm: ByteArray, length: Int): AnalysisResult {
        val totalSamples = (length / 2).coerceAtLeast(0)
        if (totalSamples == 0) {
            return AnalysisResult(0f, 0f, listOf(0.20f, 0.25f, 0.30f, 0.25f, 0.20f))
        }
        if (totalSamples >= fftSize) {
            val startSample = totalSamples - fftSize
            for (i in 0 until fftSize) {
                val byteIdx = (startSample + i) * 2
                val s = ((pcm[byteIdx + 1].toInt() shl 8) or (pcm[byteIdx].toInt() and 0xff)).toShort()
                sampleRing[i] = s / 32768f
            }
        } else {
            val keep = fftSize - totalSamples
            System.arraycopy(sampleRing, totalSamples, sampleRing, 0, keep)
            for (i in 0 until totalSamples) {
                val byteIdx = i * 2
                val s = ((pcm[byteIdx + 1].toInt() shl 8) or (pcm[byteIdx].toInt() and 0xff)).toShort()
                sampleRing[keep + i] = s / 32768f
            }
        }

        // True time-domain RMS amplitude (0.0 .. 1.0) over 256 samples
        var sumSquares = 0.0
        for (i in 0 until fftSize) {
            val norm = sampleRing[i].toDouble()
            sumSquares += norm * norm
            re[i] = norm * window[i]
            im[i] = 0.0
        }
        val rms = sqrt(sumSquares / fftSize).toFloat()

        // In-place radix-2 Cooley-Tukey FFT
        fftRadix2(re, im)

        // Smoothing (smoothingTimeConstant = 0.5) & dB -> byte [0..255] (-100 dB .. -30 dB)
        val alpha = smoothingTimeConstant.toDouble()
        val invAlpha = 1.0 - alpha
        val invN = 1.0 / fftSize
        for (k in 0 until half) {
            val mag = sqrt(re[k] * re[k] + im[k] * im[k]) * invN
            val sm = alpha * smoothedMag[k] + invAlpha * mag
            smoothedMag[k] = sm
            val db = if (sm <= 1e-10) -100.0 else 20.0 * log10(sm)
            freqBytes[k] = (((db + 100.0) / 70.0) * 255.0).coerceIn(0.0, 255.0).toFloat()
        }

        // Human speech frequency band energy (bins 1..16)
        var speechBandSum = 0f
        for (i in 1..16) {
            speechBandSum += freqBytes[i]
        }
        val speechBandAvg = speechBandSum / 16f

        fun binOr(idx: Int, fallback: Float): Float = if (freqBytes[idx] > 0f) freqBytes[idx] else fallback
        val b0 = (binOr(1, 18f) / 165f).coerceIn(0.20f, 1f)
        val b1 = (binOr(3, 30f) / 155f).coerceIn(0.25f, 1f)
        val b2 = maxOf(rms * 5.5f, binOr(5, 40f) / 145f).coerceIn(0.30f, 1f)
        val b3 = (binOr(8, 30f) / 155f).coerceIn(0.25f, 1f)
        val b4 = (binOr(12, 18f) / 165f).coerceIn(0.20f, 1f)
        return AnalysisResult(rms, speechBandAvg, listOf(b0, b1, b2, b3, b4))
    }

    private fun fftRadix2(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang)
            val wLenIm = sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                val halfLen = len shr 1
                for (k in 0 until halfLen) {
                    val uRe = real[i + k]
                    val uIm = imag[i + k]
                    val vRe = real[i + k + halfLen] * wRe - imag[i + k + halfLen] * wIm
                    val vIm = real[i + k + halfLen] * wIm + imag[i + k + halfLen] * wRe
                    real[i + k] = uRe + vRe
                    imag[i + k] = uIm + vIm
                    real[i + k + halfLen] = uRe - vRe
                    imag[i + k + halfLen] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}

/** G5-036: Wrap raw 16 kHz mono PCM16 bytes in a standard 44-byte RIFF/WAVE header for /api/naje-live-transcribe-stream. */
private fun encodePcm16MonoToWav(pcm: ByteArray, sampleRate: Int = 16000): ByteArray {
    val dataSize = pcm.size
    val totalChunkSize = 36 + dataSize
    val byteRate = sampleRate * 2
    val out = ByteArray(44 + dataSize)
    fun putAscii(off: Int, s: String) { for (i in s.indices) out[off + i] = s[i].code.toByte() }
    fun putIntLE(off: Int, v: Int) {
        out[off] = (v and 0xff).toByte()
        out[off + 1] = ((v ushr 8) and 0xff).toByte()
        out[off + 2] = ((v ushr 16) and 0xff).toByte()
        out[off + 3] = ((v ushr 24) and 0xff).toByte()
    }
    fun putShortLE(off: Int, v: Int) {
        out[off] = (v and 0xff).toByte()
        out[off + 1] = ((v ushr 8) and 0xff).toByte()
    }
    putAscii(0, "RIFF")
    putIntLE(4, totalChunkSize)
    putAscii(8, "WAVE")
    putAscii(12, "fmt ")
    putIntLE(16, 16)
    putShortLE(20, 1) // PCM
    putShortLE(22, 1) // mono
    putIntLE(24, sampleRate)
    putIntLE(28, byteRate)
    putShortLE(32, 2) // block align
    putShortLE(34, 16) // bits per sample
    putAscii(36, "data")
    putIntLE(40, dataSize)
    System.arraycopy(pcm, 0, out, 44, dataSize)
    return out
}

/**
 * One call. Protocol (ANDROID_CONTRACTS.md §Live):
 *  client → {"type":"start","voice","lang"} then binary PCM16 16 kHz mono 20 ms frames; {"type":"mute","on"}; {"type":"end"}
 *  server → {"type":"ready"} · binary PCM16 24 kHz · {"type":"caption","role":"user|naje","text","final"} · {"type":"interrupted"}
 *           {"type":"meter","seconds","points"} · {"type":"low_balance"} · {"type":"ending","reason"} · {"type":"error","message"}
 */
class LiveSession(private val ctx: Context, private val scope: CoroutineScope) {
    var status by mutableStateOf("connecting"); var muted by mutableStateOf(false)
    var speakerMuted by mutableStateOf(false)
    /** G5-032: Explicit voice activation mode ("auto" | "ptt") + PTT hold state. */
    var activationMode by mutableStateOf("auto")
    var isPttPressed by mutableStateOf(false)
    var voiceSpeed by mutableFloatStateOf(1.0f)
    var audioOutputDevice by mutableStateOf("speaker") // "speaker" | "earpiece"
    var inLevel by mutableFloatStateOf(0f); var outLevel by mutableFloatStateOf(0f)
    /** G5-035: Real 5-bar equalizer levels driven by 256-pt FFT bins [1, 3, 5, 8, 12] + RMS. */
    var audioLevels by mutableStateOf(listOf(0.25f, 0.55f, 0.85f, 0.45f, 0.25f))
    var seconds by mutableIntStateOf(0); var points by mutableDoubleStateOf(0.0); var remaining by mutableStateOf<Double?>(null); var low by mutableStateOf(false)
    var lowSecondsLeft by mutableStateOf<Int?>(null); var endedInsufficient by mutableStateOf(false); @Volatile private var endedForInsufficient = false
    /** Server estimate (t424u): approximate points per minute from the live meter, and the stop payload. */
    var perMinute by mutableDoubleStateOf(0.0); var insufficient by mutableStateOf<Insufficient?>(null)
    var error by mutableStateOf<String?>(null); private var metered = false
    val captions = mutableStateListOf<Caption>()
    /** G5-024 / G5-025 / G5-036 / G5-037 / G5-041: Live HUD transcript, raw transcript, auto-corrections, word-by-word assistant stream, draft state, and speaking VAD flag. */
    var liveTranscript by mutableStateOf("")
    var liveRawTranscript by mutableStateOf("")
    var liveCorrections by mutableStateOf<List<SpellCorrectionItem>>(emptyList())
    var liveAssistantStream by mutableStateOf("")
    var liveDraft by mutableStateOf<LiveCallDraftState?>(null)
    var onLiveDraftChange: ((LiveCallDraftState?) -> Unit)? = null
    var lastFrameBase64 by mutableStateOf<String?>(null)
    var isUserSpeakingNow by mutableStateOf(false)
    @Volatile var isSpeakingSpeechVAD: Boolean = false
        private set

    @Volatile private var assistantWordTimerJob: Job? = null
    private var assistantTargetText: String = ""
    private var assistantWordIndex: Int = 0
    @Volatile private var thinkingTimeoutJob: Job? = null
    @Volatile private var connectTimeoutJob: Job? = null

    internal fun updateLiveDraft(
        status: String,
        userText: String = liveTranscript,
        rawUserText: String? = liveRawTranscript.takeIf { it.isNotBlank() },
        corrections: List<SpellCorrectionItem> = liveCorrections,
        assistantText: String? = liveAssistantStream.takeIf { it.isNotBlank() },
    ) {
        val effectiveUserText = if (status == "thinking" && userText.isBlank()) {
            L("جاري كتابة كلامك وتدقيقه إملائياً...", "Transcribing and spell-checking your speech...")
        } else {
            userText
        }
        val draft = LiveCallDraftState(
            userText = effectiveUserText,
            rawUserText = rawUserText.orEmpty(),
            userDraftText = effectiveUserText,
            corrections = corrections,
            assistantText = assistantText.orEmpty(),
            assistantStreamingText = assistantText.orEmpty(),
            status = status,
        )
        liveDraft = draft
        onLiveDraftChange?.invoke(draft)
    }

    internal fun clearLiveDraft() {
        liveDraft = null
        onLiveDraftChange?.invoke(null)
    }

    /** G5-041: Transition into 'thinking' state with live draft "جاري كتابة كلامك وتدقيقه إملائياً...". */
    private fun enterThinkingState() {
        if (status in listOf("ended", "connecting", "reconnecting")) return
        isUserSpeakingNow = false
        liveAssistantStream = ""
        stopAssistantWordStream(clearText = true)
        if (liveTranscript.isNotBlank()) {
            val initialSpell = smartSpellCheckText(liveTranscript, isCompleteSentence = true)
            if (initialSpell.correctedText.isNotBlank()) {
                liveTranscript = initialSpell.correctedText
                liveCorrections = mergeCorrections(liveCorrections, initialSpell.corrections)
            }
        }
        status = "thinking"
        updateLiveDraft(
            status = "thinking",
            userText = liveTranscript.ifBlank {
                L("جاري كتابة كلامك وتدقيقه إملائياً...", "Transcribing and spell-checking your speech...")
            },
            rawUserText = liveRawTranscript.takeIf { it.isNotBlank() },
            corrections = liveCorrections,
        )
        thinkingTimeoutJob?.cancel()
        thinkingTimeoutJob = sessionScope.launch {
            delay(8_000L)
            if (status == "thinking") {
                resumeListeningState()
            }
        }
    }

    /**
     * G5-037: Stream Naje's response word-by-word on the screen as Naje speaks (110ms interval, +2 words per tick),
     * updating liveAssistantStream and onLiveDraftChange with status = 'speaking'.
     * 1:1 port of NajeLiveCallOverlay.tsx lines 595-613.
     */
    private fun startOrUpdateAssistantWordStream(targetText: String, reset: Boolean) {
        val clean = targetText.trim()
        if (clean.isEmpty()) {
            stopAssistantWordStream(clearText = true)
            return
        }
        thinkingTimeoutJob?.cancel()
        if (PreviewFlags.preview) {
            assistantTargetText = clean
            val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
            assistantWordIndex = words.size
            liveAssistantStream = clean
            updateLiveDraft(status = "speaking", assistantText = clean)
            return
        }
        sessionScope.launch(Dispatchers.Main.immediate) {
            val isNewTurn = reset ||
                assistantTargetText.isEmpty() ||
                !clean.startsWith(assistantTargetText.take(minOf(8, assistantTargetText.length)))
            if (isNewTurn) {
                assistantWordTimerJob?.cancel()
                assistantWordTimerJob = null
                assistantWordIndex = 0
                liveAssistantStream = ""
            }
            assistantTargetText = clean
            if (status != "ended" && !speakerMuted) {
                status = "speaking"
            }
            if (assistantWordTimerJob?.isActive == true) return@launch
            val waitBeforeFirstTick = !isNewTurn && assistantWordIndex > 0
            assistantWordTimerJob = sessionScope.launch(Dispatchers.Main) {
                if (waitBeforeFirstTick) delay(110L)
                while (isActive && status != "ended") {
                    val replyWords = assistantTargetText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                    if (replyWords.isEmpty()) break
                    assistantWordIndex = minOf(replyWords.size, assistantWordIndex + 2)
                    val partialReply = replyWords.subList(0, assistantWordIndex).joinToString(" ")
                    liveAssistantStream = partialReply
                    updateLiveDraft(
                        status = "speaking",
                        userText = liveTranscript,
                        rawUserText = liveRawTranscript.takeIf { it.isNotBlank() },
                        corrections = liveCorrections,
                        assistantText = partialReply,
                    )
                    if (assistantWordIndex >= replyWords.size) break
                    delay(110L)
                }
                assistantWordTimerJob = null
            }
        }
    }

    private fun stopAssistantWordStream(clearText: Boolean = false) {
        assistantWordTimerJob?.cancel()
        assistantWordTimerJob = null
        onMain {
            if (clearText) {
                assistantTargetText = ""
                assistantWordIndex = 0
                liveAssistantStream = ""
            } else if (assistantTargetText.isNotBlank()) {
                liveAssistantStream = assistantTargetText
            }
        }
    }

    @Volatile private var ws: WebSocket? = null
    private var rec: AudioRecord? = null; private var track: AudioTrack? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null
    private val play = Channel<ByteArray>(64)
    private val sessionJob = SupervisorJob(scope.coroutineContext[Job])
    private val sessionScope = CoroutineScope(scope.coroutineContext + sessionJob)
    private val stopped = AtomicBoolean(false)
    private val audioLoopsStarted = AtomicBoolean(false)
    private val audioLifecycleLock = Any()
    private val recLock = Any()
    private val trackLock = Any()
    private val previewLock = Any()
    private var previewInFlight = false
    private var pendingFinalPcm: ByteArray? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focus: AudioFocusRequest? = null
    private var reconnectCarrySeconds = 0
    private var reconnectCarryPoints = 0.0
    private val socketGen = AtomicInteger(0)

    // G5-035 / G5-036: WebAudio-equivalent FFT analyser + 150ms chunk accumulator + 650ms preview streamer
    private val inAnalyser = LiveAudioAnalyser(fftSize = 256, smoothingTimeConstant = 0.5f)
    private val outAnalyser = LiveAudioAnalyser(fftSize = 256, smoothingTimeConstant = 0.5f)
    private val captureLock = Any()
    private val captureChunks = ArrayList<ByteArray>()
    private val captureChunkAccum = ByteArrayOutputStream(CHUNK_150MS_BYTES)
    private var captureTotalBytes = 0
    private var consecutiveSpeechFrames = 0
    private var speechActiveMs = 0L
    private var lastSpeechTimeMs = 0L
    private var peakRms = 0f
    private var lastPreviewSentAtMs = 0L
    @Volatile private var previewEpoch = 0

    private var retries = 0; private var lastVoice = ""; private var lastPersona = "assistant"; private var lastDual: DualSpeakersConfig? = null; private var lastTier = "core"; private var lastDelivery = "default"; private var lastVoicePayload: VoiceChatPayloadState? = null
    var camera by mutableStateOf(false)

    companion object {
        // Exact thresholds & timings from NajeLiveCallOverlay.tsx (G5-035 / G5-036)
        private const val CHUNK_150MS_BYTES = 4800 // 150ms @ 16kHz PCM16 mono
        private const val MAX_CAPTURE_BYTES = 512_000 // ~16s safety cap
        private const val VAD_START_RMS = 0.018f
        private const val VAD_START_BAND = 32f
        private const val VAD_CONT_RMS = 0.013f
        private const val VAD_CONT_BAND = 24f
        private const val VAD_CONSECUTIVE_FRAMES = 2
        private const val VAD_SPEAKING_UI_MS = 120L
        private const val VAD_MIN_SPEECH_MS = 200L
        private const val VAD_MIN_PEAK_RMS = 0.016f
        private const val VAD_SILENCE_SEND_MS = 1000L
        private const val VAD_MAX_SPEECH_MS = 16_000L
        private const val PREVIEW_MIN_SPEECH_MS = 300L
        private const val PREVIEW_INTERVAL_MS = 650L
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post(block)
    }

    fun start(
        voice: String,
        persona: String = "assistant",
        dual: DualSpeakersConfig? = null,
        tier: String = "core",
        delivery: String = "default",
        voicePayload: VoiceChatPayloadState? = null,
    ) {
        lastVoice = voice; lastPersona = persona; lastDual = dual; lastTier = tier; lastDelivery = delivery; lastVoicePayload = voicePayload
        val engineVoice = resolveLiveEngineVoice(voice, voicePayload?.selectedVoice.orEmpty())
        val effectivePayload = voicePayload ?: VoiceChatPayloadState(
            voiceMode = if (dual != null) "dual" else "single",
            voiceTier = tier.ifBlank { "core" },
            selectedVoice = engineVoice,
            speaker1Voice = dual?.voice1 ?: "Puck",
            speaker2Voice = dual?.voice2 ?: "Kore",
            speaker1Name = dual?.name1 ?: "",
            speaker2Name = dual?.name2 ?: "",
            deliveryStyle = delivery,
        )
        val gen = socketGen.incrementAndGet()
        sessionScope.launch(Dispatchers.IO) {
            runCatching {
                val socket = Backend.socket("/api/live", object : WebSocketListener() {
                    private fun isCurrent(w: WebSocket): Boolean =
                        !stopped.get() && gen == socketGen.get() && (ws == null || liveIsCurrentSocket(w, ws))
                    override fun onOpen(w: WebSocket, r: Response) {
                        if (!isCurrent(w)) return
                        ws = w
                        val payload = buildVoiceChatPayload(effectivePayload)
                            .put("type", "start")
                            .put("voice", engineVoice)
                            .put("engineVoice", engineVoice)
                            .put("voiceId", voice)
                            .put("persona", persona)
                            .put("lang", if (Lang.en) "en" else "ar")
                        w.send(payload.toString())
                    }
                    override fun onMessage(w: WebSocket, b: ByteString) {
                        if (!isCurrent(w)) return
                        val a = b.toByteArray()
                        if (isSpeakingSpeechVAD) resetSpeechCapture()
                        thinkingTimeoutJob?.cancel()
                        if (speakerMuted) {
                            onMain { isUserSpeakingNow = false; outLevel = 0f }
                            return
                        }
                        val outAnalysis = outAnalyser.analyzePcm16(a, a.size)
                        val level = (outAnalysis.rms * 4f).coerceIn(0f, 1f)
                        val levels = outAnalysis.levels
                        play.trySend(a)
                        onMain {
                            if (!stopped.get()) {
                                isUserSpeakingNow = false
                                outLevel = level
                                audioLevels = levels
                                if (status != "ended") status = "speaking"
                            }
                        }
                    }
                    override fun onMessage(w: WebSocket, t: String) {
                        if (!isCurrent(w)) return
                        val j = runCatching { JSONObject(t) }.getOrNull() ?: return
                        if (liveIsInsufficientEndingFrame(j)) endedForInsufficient = true
                        sessionScope.launch(Dispatchers.Main.immediate) { onEvent(j) }
                    }
                    override fun onFailure(w: WebSocket, e: Throwable, r: Response?) {
                        if (!isCurrent(w)) return
                        // A dropped network mid-call: one quiet reconnect (new metered session) before giving up.
                        val curStatus = status
                        if (liveShouldQuietReconnect(curStatus, retries, r == null, endedForInsufficient)) {
                            retries++
                            socketGen.incrementAndGet()
                            connectTimeoutJob?.cancel()
                            ws = null
                            onMain {
                                if (!stopped.get()) {
                                    reconnectCarrySeconds = seconds
                                    reconnectCarryPoints = points
                                    status = "reconnecting"
                                    sessionScope.launch {
                                        delay(1500)
                                        if (status == "reconnecting" && !stopped.get()) {
                                            start(lastVoice, lastPersona, lastDual, lastTier, lastDelivery, lastVoicePayload)
                                        }
                                    }
                                }
                            }
                            return
                        }
                        if (status != "ended" && !endedForInsufficient) {
                            onMain {
                                error = if (r?.code == 404) L("المكالمات المباشرة مش متاحة لسا.", "Live calls aren't available yet.") else L("انقطع الاتصال بالمكالمة.", "The call dropped.")
                            }
                            stop()
                        }
                    }
                    override fun onClosed(w: WebSocket, c: Int, r: String) {
                        if (!isCurrent(w)) return
                        stop()
                    }
                })
                if (gen == socketGen.get() && !stopped.get()) {
                    ws = socket
                } else {
                    runCatching { socket.close(1000, "stale") }
                }
            }.onFailure {
                if (gen != socketGen.get() || stopped.get()) return@launch
                onMain { error = L("ما قدرنا نبدأ المكالمة.", "Couldn't start the call.") }
                stop()
            }
        }
        connectTimeoutJob?.cancel()
        connectTimeoutJob = sessionScope.launch {
            delay(12_000)
            if (gen == socketGen.get() && liveConnectTimeoutApplies(status) && !stopped.get()) {
                onMain {
                    error = L("المكالمة ما اتصلت — السيرفر ما رد. سكّر وجرّب كمان مرة.", "Call didn't connect — server never answered. Close and try again.")
                }
                stop()
            }
        }
    }

    /** G5-032: Mirror NajeLiveCallOverlay.tsx startListeningSession (listening / muted / ptt_idle). */
    private fun resumeListeningState() {
        if (status == "ended") return
        when {
            muted -> {
                status = "muted"
                isUserSpeakingNow = false
            }
            activationMode == "ptt" && !isPttPressed -> {
                status = "ptt_idle"
                isUserSpeakingNow = false
            }
            else -> {
                status = "listening"
            }
        }
    }

    private fun onEvent(j: JSONObject) { when (j.optStr("type")) {
        "ready" -> {
            connectTimeoutJob?.cancel()
            perMinute = j.optDouble("points_per_minute", 0.0).takeIf { !it.isNaN() } ?: 0.0
            j.optLiveDouble("balance_points")?.coerceAtLeast(0.0)?.let { remaining = it; LiveBalance.set(it) }
            resumeListeningState()
            if (muted || (activationMode == "ptt" && !isPttPressed)) {
                ws?.send(JSONObject().put("type", "mute").put("on", true).toString())
            }
            if (rec == null) startAudio()
        }
        "caption" -> {
            val role = j.optStr("role")
            val text = j.optStr("text")
            val isFinal = j.optBoolean("final")
            val last = captions.lastOrNull()
            val isNewTurn = last == null || last.role != role || j.optBoolean("new")
            val fullText = if (!isNewTurn && last != null) {
                if (j.optBoolean("delta")) last.text + text else text
            } else text
            val serverCorrArr = j.optJSONArray("corrections")
            val serverCorrections = buildList {
                if (serverCorrArr != null) {
                    for (i in 0 until serverCorrArr.length()) {
                        val item = serverCorrArr.optJSONObject(i) ?: continue
                        val orig = item.optStr("original").trim()
                        val corr = item.optStr("corrected").trim()
                        if (orig.isNotEmpty() && corr.isNotEmpty() && orig != corr) {
                            add(SpellCorrectionItem(orig, corr))
                        }
                    }
                }
            }
            if (role == "user") {
                val spell = smartSpellCheckText(fullText, isCompleteSentence = isFinal)
                val correctedUserText = spell.correctedText.ifBlank { fullText }
                val combinedCorr = mergeCorrections(
                    mergeCorrections(liveCorrections, serverCorrections),
                    spell.corrections,
                )
                if (!isNewTurn && last != null) {
                    captions[captions.lastIndex] = Caption(
                        role = role,
                        text = correctedUserText,
                        original = if (spell.wasCorrected) fullText else last.original,
                    )
                } else {
                    captions.add(
                        Caption(
                            role = role,
                            text = correctedUserText,
                            original = if (spell.wasCorrected) fullText else null,
                        )
                    )
                }
                liveRawTranscript = fullText
                liveTranscript = correctedUserText
                liveCorrections = combinedCorr
                if (!isFinal) {
                    isUserSpeakingNow = true
                    updateLiveDraft(
                        status = "listening",
                        userText = correctedUserText,
                        rawUserText = fullText,
                        corrections = combinedCorr,
                    )
                } else {
                    isUserSpeakingNow = false
                    if (status == "listening" || status == "ptt_idle") {
                        enterThinkingState()
                    }
                }
            } else {
                if (!isNewTurn && last != null) {
                    captions[captions.lastIndex] = Caption(role, fullText, last.original)
                } else {
                    captions.add(Caption(role, fullText))
                }
                isUserSpeakingNow = false
                startOrUpdateAssistantWordStream(fullText, reset = isNewTurn)
            }
        }
        "interrupted" -> { thinkingTimeoutJob?.cancel(); stopAssistantWordStream(); while (play.tryReceive().isSuccess) {}; synchronized(trackLock) { runCatching { track?.run { pause(); flush(); play() } } }; outLevel = 0f; resumeListeningState() }
        "turn_complete" -> { thinkingTimeoutJob?.cancel(); outLevel = 0f; isUserSpeakingNow = false; resetSpeechCapture(); resumeListeningState(); correctLastUser() }
        "meter" -> {
            val m = parseLiveMeterFrame(j, seconds, points)
            val reading = liveMeterAfterReconnect(reconnectCarrySeconds, reconnectCarryPoints, m.seconds, m.points)
            seconds = reading.seconds; points = reading.points; metered = true
            m.balancePoints?.let { remaining = it; LiveBalance.set(it) }
            m.pointsPerMinute?.let { perMinute = it }
        }
        "low_balance" -> {
            low = true
            val lb = parseLiveLowBalanceFrame(j)
            lb.balancePoints?.let { remaining = it; LiveBalance.set(it) }
            lb.secondsLeft?.let { lowSecondsLeft = it }
            Insufficient.parse(j)?.let { insufficient = it; PayGate.reason = it }
        }
        "ending", "error" -> {
            if (liveIsInsufficientEndingFrame(j)) {
                endedForInsufficient = true; endedInsufficient = true; low = true
                j.optLiveDouble("balance_points")?.coerceAtLeast(0.0)?.let { remaining = it; LiveBalance.set(it) }
                Insufficient.parse(j)?.let { insufficient = it; PayGate.reason = it }
                PayGate.show = true
                stop(keepTranscript = true)
            } else {
                if (j.optStr("type") == "error") error = brand(j.optStr("message", L("صار خطأ.", "Something went wrong.")))
                stop()
            }
        }
    } }

    private fun startSpeechCapture(now: Long) {
        synchronized(captureLock) {
            captureChunks.clear()
            captureChunkAccum.reset()
            captureTotalBytes = 0
            speechActiveMs = 0L
            peakRms = 0f
            lastSpeechTimeMs = now
            lastPreviewSentAtMs = now
            previewEpoch++
        }
        synchronized(previewLock) { pendingFinalPcm = null }
        isSpeakingSpeechVAD = true
        thinkingTimeoutJob?.cancel()
        stopAssistantWordStream(clearText = true)
        sessionScope.launch(Dispatchers.Main.immediate) {
            if (status == "thinking") status = "listening"
            liveTranscript = ""
            liveRawTranscript = ""
            liveCorrections = emptyList()
            liveAssistantStream = ""
        }
    }

    private fun resetSpeechCapture() {
        isSpeakingSpeechVAD = false
        synchronized(previewLock) { pendingFinalPcm = null }
        synchronized(captureLock) {
            captureChunks.clear()
            captureChunkAccum.reset()
            captureTotalBytes = 0
            consecutiveSpeechFrames = 0
            speechActiveMs = 0L
            peakRms = 0f
            previewEpoch++
        }
    }

    /** Append PCM into 150ms chunks (4800B); returns a full PCM snapshot only when HTTP preview fallback is active. */
    private fun appendPcmAndMaybeFlushChunk(buf: ByteArray, length: Int): ByteArray? {
        val wantHttpPreview = liveShouldHttpTranscriptPreview(wsConnected = ws != null, status = status)
        synchronized(captureLock) {
            if (captureTotalBytes >= MAX_CAPTURE_BYTES) return null
            val writable = minOf(length, MAX_CAPTURE_BYTES - captureTotalBytes)
            captureTotalBytes += writable
            if (!wantHttpPreview) return null
            captureChunkAccum.write(buf, 0, writable)
            if (captureChunkAccum.size() >= CHUNK_150MS_BYTES) {
                captureChunks.add(captureChunkAccum.toByteArray())
                captureChunkAccum.reset()
                return snapshotCapturedPcmLocked()
            }
            return null
        }
    }

    private fun snapshotCapturedPcmLocked(): ByteArray {
        var total = captureChunkAccum.size()
        for (c in captureChunks) total += c.size
        if (total == 0) return ByteArray(0)
        val out = ByteArray(total)
        var pos = 0
        for (c in captureChunks) {
            System.arraycopy(c, 0, out, pos, c.size)
            pos += c.size
        }
        val rem = captureChunkAccum.toByteArray()
        if (rem.isNotEmpty()) System.arraycopy(rem, 0, out, pos, rem.size)
        return out
    }

    private fun finalizeAutoVadCapture(manualTap: Boolean) {
        val wantHttpPreview = liveShouldHttpTranscriptPreview(wsConnected = ws != null, status = status)
        val snapshot: ByteArray
        val capturedBytes: Int
        val totalSpeechMs: Long
        val maxRms: Float
        synchronized(captureLock) {
            capturedBytes = captureTotalBytes
            snapshot = if (wantHttpPreview) snapshotCapturedPcmLocked() else ByteArray(0)
            totalSpeechMs = speechActiveMs
            maxRms = peakRms
            captureChunks.clear()
            captureChunkAccum.reset()
            captureTotalBytes = 0
            consecutiveSpeechFrames = 0
            speechActiveMs = 0L
            peakRms = 0f
        }
        isSpeakingSpeechVAD = false
        onMain { if (!stopped.get()) isUserSpeakingNow = false }

        val hasRealSpeech = capturedBytes > 500 && totalSpeechMs >= VAD_MIN_SPEECH_MS && maxRms >= VAD_MIN_PEAK_RMS
        if (hasRealSpeech) {
            val wasListening = status == "listening"
            sessionScope.launch(Dispatchers.Main.immediate) {
                enterThinkingState()
            }
            if (wantHttpPreview && snapshot.size > 500) {
                requestRealtimeTranscriptPreview(snapshot, isFinalTurnPreview = true)
            }
            if (manualTap && wasListening && !muted) {
                // Signal end-of-speech turn immediately on manual status-pill tap
                ws?.send(JSONObject().put("type", "mute").put("on", true).toString())
                sessionScope.launch {
                    delay(80)
                    if (status != "ended" && !muted && activationMode == "auto") {
                        ws?.send(JSONObject().put("type", "mute").put("on", false).toString())
                    }
                }
            }
        } else if (status == "listening") {
            synchronized(captureLock) { previewEpoch++ }
            sessionScope.launch(Dispatchers.Main.immediate) {
                if (!isSpeakingSpeechVAD && liveAssistantStream.isBlank()) {
                    liveTranscript = ""
                    liveRawTranscript = ""
                    liveCorrections = emptyList()
                    clearLiveDraft()
                }
            }
        }
    }

    /** G5-035: Manual send when user taps status pill during active VAD speech. */
    fun completeCurrentSpeechTurn() {
        if (isSpeakingSpeechVAD) {
            finalizeAutoVadCapture(manualTap = true)
        }
    }

    /**
     * G5-036: Stream partial 150ms-chunked audio to POST /api/naje-live-transcribe-stream every 650ms
     * while speaking, merging server corrections + client smartSpellCheckText via mergeCorrections().
     * 1:1 port of NajeLiveCallOverlay.tsx requestRealtimeTranscriptPreview (lines 376-449).
     */
    private fun requestRealtimeTranscriptPreview(pcmSnapshot: ByteArray, isFinalTurnPreview: Boolean = false) {
        if (PreviewFlags.preview) return
        // Live WebSocket already streams STT captions; do not re-upload the full PCM snapshot.
        if (!liveShouldHttpTranscriptPreview(wsConnected = ws != null, status = status)) return
        if (status == "ended" || status == "speaking" || (status == "thinking" && !isFinalTurnPreview)) return
        if (pcmSnapshot.size < 600) return
        synchronized(previewLock) {
            val decision = decideTranscriptPreviewRequest(previewInFlight, isFinalTurnPreview)
            if (!decision.startNow) {
                if (decision.queueFinal) {
                    pendingFinalPcm = pcmSnapshot
                    previewEpoch++
                }
                return
            }
            previewInFlight = true
        }

        lastPreviewSentAtMs = System.currentTimeMillis()
        val epoch = previewEpoch
        val prevTranscript = liveTranscript

        sessionScope.launch(Dispatchers.IO) {
            try {
                val wavBytes = encodePcm16MonoToWav(pcmSnapshot, 16000)
                if (wavBytes.size < 600 || status == "ended" || status == "speaking" || (status == "thinking" && !isFinalTurnPreview)) {
                    return@launch
                }
                val b64 = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
                val body = JSONObject()
                    .put("audioBase64", b64)
                    .put("audioMimeType", "audio/wav")
                    .put("previousTranscript", prevTranscript)
                val data = runCatching { Backend.call("/api/naje-live-transcribe-stream", body) }.getOrNull()
                    ?: return@launch
                if (status == "ended" || status == "speaking" || (status == "thinking" && !isFinalTurnPreview) || epoch != previewEpoch) {
                    return@launch
                }
                if (!data.optBoolean("silent", false)) {
                    val rawText = data.optStr("rawTranscript")
                        .ifBlank { data.optStr("correctedTranscript") }
                        .trim()
                    val serverCorrected = data.optStr("correctedTranscript")
                        .ifBlank { rawText }
                        .trim()
                    if (serverCorrected.isNotEmpty()) {
                        val serverCorrArr = data.optJSONArray("corrections")
                        val serverCorrections = buildList {
                            if (serverCorrArr != null) {
                                for (i in 0 until serverCorrArr.length()) {
                                    val item = serverCorrArr.optJSONObject(i) ?: continue
                                    val orig = item.optStr("original").trim()
                                    val corr = item.optStr("corrected").trim()
                                    if (orig.isNotEmpty() && corr.isNotEmpty() && orig != corr) {
                                        add(SpellCorrectionItem(orig, corr))
                                    }
                                }
                            }
                        }
                        val clientSpell = smartSpellCheckText(serverCorrected, isCompleteSentence = isFinalTurnPreview)
                        val finalCorrected = clientSpell.correctedText.trim()
                        val combinedCorr = mergeCorrections(
                            mergeCorrections(liveCorrections, serverCorrections),
                            clientSpell.corrections,
                        )
                        if (finalCorrected.isNotEmpty()) {
                            withContext(Dispatchers.Main.immediate) {
                                if (status != "ended" && epoch == previewEpoch) {
                                    liveRawTranscript = rawText
                                    liveTranscript = finalCorrected
                                    liveCorrections = combinedCorr
                                    updateLiveDraft(
                                        status = if (status == "thinking") "thinking" else "listening",
                                        userText = finalCorrected,
                                        rawUserText = rawText,
                                        corrections = combinedCorr,
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // ignore transient preview error
            } finally {
                val pending = synchronized(previewLock) {
                    previewInFlight = false
                    val next = pendingFinalPcm
                    pendingFinalPcm = null
                    next
                }
                if (pending != null && !stopped.get()) {
                    requestRealtimeTranscriptPreview(pending, isFinalTurnPreview = true)
                }
            }
        }
    }

    private fun attachAudioEffects(sessionId: Int) {
        synchronized(recLock) {
            if (AcousticEchoCanceler.isAvailable()) {
                aec = runCatching { AcousticEchoCanceler.create(sessionId)?.also { it.enabled = true } }.getOrNull()
            }
            if (NoiseSuppressor.isAvailable()) {
                ns = runCatching { NoiseSuppressor.create(sessionId)?.also { it.enabled = true } }.getOrNull()
            }
            if (AutomaticGainControl.isAvailable()) {
                agc = runCatching { AutomaticGainControl.create(sessionId)?.also { it.enabled = true } }.getOrNull()
            }
        }
    }

    private fun releaseAudioEffects() {
        val a: AcousticEchoCanceler?; val n: NoiseSuppressor?; val g: AutomaticGainControl?
        synchronized(recLock) {
            a = aec; aec = null
            n = ns; ns = null
            g = agc; agc = null
        }
        runCatching { a?.release() }
        runCatching { n?.release() }
        runCatching { g?.release() }
    }

    private fun releaseRecorder() {
        val r: AudioRecord?
        synchronized(recLock) {
            r = rec
            rec = null
            if (r != null) {
                runCatching { r.stop() }
                runCatching { r.release() }
            }
        }
        releaseAudioEffects()
    }

    private fun releaseTrack() {
        synchronized(trackLock) {
            val t = track
            track = null
            if (t != null) {
                runCatching { t.pause() }
                runCatching { t.flush() }
                runCatching { t.release() }
            }
        }
    }

    private fun abandonCallAudio() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.clearCommunicationDevice()
            else @Suppress("DEPRECATION") { am.isSpeakerphoneOn = false }
            focus?.let { am.abandonAudioFocusRequest(it) }; focus = null; am.mode = AudioManager.MODE_NORMAL
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudio() {
        if (stopped.get()) return
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { error = L("ناجي محتاج المايك عشان يسمعك.", "NAJE needs the microphone to hear you."); stop(); return }
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build().also { am.requestAudioFocus(it) }
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        val inMin = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(inMin, 3200))
        }.getOrNull()
        if (r == null || r.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { r?.release() }
            error = L("ما قدرنا نفتح المايك.", "Couldn't open the microphone.")
            stop()
            return
        }
        val outMin = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = runCatching {
            AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(maxOf(outMin, 24000 * 2 / 10)).setTransferMode(AudioTrack.MODE_STREAM).build()
        }.getOrNull()
        if (t == null || t.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { r.release() }
            runCatching { t?.release() }
            error = L("ما قدرنا نفتح الصوت.", "Couldn't open the speaker.")
            stop()
            return
        }
        val startedCleanly: Boolean? = synchronized(audioLifecycleLock) {
            if (stopped.get()) {
                false
            } else {
                synchronized(recLock) { rec = r }
                synchronized(trackLock) { track = t }
                attachAudioEffects(r.audioSessionId)
                applyAudioOutputRouting(audioOutputDevice)
                if (voiceSpeed != 1.0f) runCatching { t.playbackParams = t.playbackParams.setSpeed(voiceSpeed) }
                try {
                    r.startRecording()
                    if (!speakerMuted) t.play()
                } catch (_: Throwable) {
                    return@synchronized null
                }
                audioLoopsStarted.set(true)
                sessionScope.launch(Dispatchers.IO) {
                    val buf = ByteArray(640)   // 20 ms @ 16 kHz PCM16
                    var lastTickMs = System.currentTimeMillis()
                    var consecutiveReadErrors = 0
                    inAnalyser.reset()
                    while (isActive && status != "ended" && !stopped.get()) {
                        val n = r.read(buf, 0, buf.size)
                        val action = classifyAudioRecordRead(n)
                        if (action == LiveMicReadAction.Backoff) consecutiveReadErrors++ else if (action == LiveMicReadAction.Process) consecutiveReadErrors = 0
                        if (liveShouldAbortOnReadErrors(action, consecutiveReadErrors)) {
                            if (!stopped.get()) {
                                onMain {
                                    if (!stopped.get()) {
                                        error = L("انقطع الميكروفون. جرّب تبدأ المكالمة مرة ثانية.", "Microphone lost. Please restart the call.")
                                        stop()
                                    }
                                }
                            }
                            break
                        }
                        when (action) {
                            LiveMicReadAction.Backoff -> { delay(20); continue }
                            LiveMicReadAction.YieldEmpty -> { delay(10); continue }
                            LiveMicReadAction.Process, LiveMicReadAction.Abort -> Unit
                        }
                        val now = System.currentTimeMillis()
                        val dt = (now - lastTickMs).coerceIn(8L, 50L)
                        lastTickMs = now

                        val canTransmit = !muted && (activationMode == "auto" || isPttPressed)
                        val analysis = if (muted) null else inAnalyser.analyzePcm16(buf, n)
                        val trueRms = analysis?.rms ?: 0f
                        val speechBandAvg = analysis?.speechBandAvg ?: 0f

                        val nextIn = if (canTransmit) (trueRms * 4f).coerceIn(0f, 1f) else 0f
                        val nextLevels = if (analysis != null && status == "listening" && canTransmit) analysis.levels else null
                        onMain {
                            if (!stopped.get()) {
                                inLevel = nextIn
                                if (nextLevels != null) audioLevels = nextLevels
                            }
                        }

                        if (canTransmit) {
                            ws?.send(buf.copyOf(n).toByteString())
                        }

                        // G5-035: Auto VAD (fftSize=256, smoothing=0.5, RMS > 0.018 / band > 32, continue > 0.013 / 24,
                        // 2 consecutive frames, 120ms speaking UI, 150ms chunks, 650ms preview, 1000ms silence, 16s cap)
                        if (activationMode == "auto" && !muted && (status == "listening" || status == "thinking")) {
                            val isVoiceDetected = trueRms > VAD_START_RMS || speechBandAvg > VAD_START_BAND
                            val isContinuingVoice = isSpeakingSpeechVAD && (trueRms > VAD_CONT_RMS || speechBandAvg > VAD_CONT_BAND)

                            if (isVoiceDetected || isContinuingVoice) {
                                consecutiveSpeechFrames += 1
                                lastSpeechTimeMs = now

                                if (!isSpeakingSpeechVAD && consecutiveSpeechFrames >= VAD_CONSECUTIVE_FRAMES) {
                                    startSpeechCapture(now)
                                }

                                if (isSpeakingSpeechVAD) {
                                    speechActiveMs += dt
                                    if (trueRms > peakRms) peakRms = trueRms
                                    if (speechActiveMs >= VAD_SPEAKING_UI_MS && !isUserSpeakingNow) {
                                        onMain { if (!stopped.get()) isUserSpeakingNow = true }
                                    }
                                    val chunkSnapshot = appendPcmAndMaybeFlushChunk(buf, n)
                                    if (
                                        chunkSnapshot != null &&
                                        speechActiveMs >= PREVIEW_MIN_SPEECH_MS &&
                                        now - lastPreviewSentAtMs >= PREVIEW_INTERVAL_MS
                                    ) {
                                        requestRealtimeTranscriptPreview(chunkSnapshot)
                                    }
                                    if (speechActiveMs > VAD_MAX_SPEECH_MS) {
                                        consecutiveSpeechFrames = 0
                                        finalizeAutoVadCapture(manualTap = false)
                                    }
                                }
                            } else {
                                consecutiveSpeechFrames = 0
                                if (isSpeakingSpeechVAD) {
                                    appendPcmAndMaybeFlushChunk(buf, n)
                                    val silenceElapsed = now - lastSpeechTimeMs
                                    if (silenceElapsed > VAD_SILENCE_SEND_MS) {
                                        finalizeAutoVadCapture(manualTap = false)
                                    }
                                }
                            }
                        } else if (activationMode == "ptt" && isPttPressed && !muted) {
                            // G5-036: Real-time 650ms preview during Push-to-Talk hold (NajeLiveCallOverlay.tsx lines 1061-1071)
                            val chunkSnapshot = appendPcmAndMaybeFlushChunk(buf, n)
                            if (chunkSnapshot != null && now - lastPreviewSentAtMs >= PREVIEW_INTERVAL_MS) {
                                requestRealtimeTranscriptPreview(chunkSnapshot)
                            }
                        } else if (isSpeakingSpeechVAD) {
                            resetSpeechCapture()
                            onMain { if (!stopped.get()) isUserSpeakingNow = false }
                        }
                    }
                }.invokeOnCompletion {
                    releaseRecorder()
                }
                sessionScope.launch(Dispatchers.IO) {
                    for (a in play) {
                        if (status == "ended" || stopped.get()) break
                        if (!speakerMuted) runCatching { t.write(a, 0, a.size) }
                    }
                }.invokeOnCompletion {
                    releaseTrack()
                }
                sessionScope.launch {
                    while (isActive && status != "ended" && !stopped.get()) {
                        delay(1000)
                        if (!liveTickSecondsWhile(status) || stopped.get()) continue
                        onMain {
                            if (liveTickSecondsWhile(status) && !stopped.get()) {
                                seconds++
                                if (!metered && perMinute > 0) points = seconds / 60.0 * perMinute /* server rate until the first real meter */
                            }
                        }
                    }
                }
                true
            }
        }
        if (startedCleanly == false) {
            runCatching { r.release() }
            runCatching { t.release() }
            abandonCallAudio()
        } else if (startedCleanly == null) {
            error = L("انقطع الميكروفون. جرّب تبدأ المكالمة مرة ثانية.", "Microphone lost. Please restart the call.")
            stop()
        }
    }

    /** Type instead of talking (web parity): spell-checked and forwarded as a user turn. */
    fun sendText(t: String) {
        val x = t.trim()
        if (x.isEmpty() || ws == null) return
        val checked = smartSpellCheckText(x, isCompleteSentence = true)
        val finalText = checked.correctedText.ifBlank { x }
        liveRawTranscript = x
        liveTranscript = finalText
        liveCorrections = mergeCorrections(liveCorrections, checked.corrections)
        enterThinkingState()
        val payload = JSONObject().put("type", "text").put("text", finalText.take(2000))
        if (camera && !lastFrameBase64.isNullOrBlank()) {
            payload.put("frameBase64", lastFrameBase64)
        }
        ws?.send(payload.toString())
        captions.add(Caption("user", finalText, original = if (checked.wasCorrected) x else null))
    }

    /** f18 / G5-040: the user's finished line goes through Naje Lite once (metered /v1/live/correct); merges server + client fixes into liveCorrections. */
    private fun correctLastUser() {
        val i = captions.indexOfLast { it.role == "user" }; if (i < 0) return
        val c = captions[i]; if (c.original != null || c.text.length < 3) return
        val ctxArr = org.json.JSONArray().apply { captions.takeLast(6).forEach { put(JSONObject().put("role", it.role).put("text", it.text)) } }
        sessionScope.launch {
            runCatching { Backend.v1("/live/correct", JSONObject().put("text", c.text).put("context", ctxArr)) }.getOrNull()?.let { j ->
                if (j.optBoolean("changed")) {
                    val serverFixed = j.optStr("text", c.text)
                    val serverCorrArr = j.optJSONArray("corrections")
                    val serverCorrections = buildList {
                        if (serverCorrArr != null) {
                            for (idx in 0 until serverCorrArr.length()) {
                                val item = serverCorrArr.optJSONObject(idx) ?: continue
                                val orig = item.optStr("original").trim()
                                val corr = item.optStr("corrected").trim()
                                if (orig.isNotEmpty() && corr.isNotEmpty() && orig != corr) {
                                    add(SpellCorrectionItem(orig, corr))
                                }
                            }
                        }
                    }
                    val clientSpell = smartSpellCheckText(serverFixed, isCompleteSentence = true)
                    val fixed = clientSpell.correctedText.trim().ifBlank { serverFixed }
                    withContext(Dispatchers.Main.immediate) {
                        if (stopped.get()) return@withContext
                        val k = captions.indexOf(c)
                        if (k >= 0) captions[k] = c.copy(text = fixed, original = c.text)
                        val diffs = extractWordCorrections(c.text, fixed)
                        liveTranscript = fixed
                        liveCorrections = mergeCorrections(
                            mergeCorrections(mergeCorrections(liveCorrections, serverCorrections), diffs),
                            clientSpell.corrections,
                        )
                    }
                }
            }
        }
    }

    /** f25 / G5-038: one 768px 75%-quality JPEG frame (≤1 fps) when videoMode is active; the server meters it as video input. */
    fun sendImage(b64: String) {
        if (!camera || b64.isBlank() || stopped.get()) return
        onMain { if (!stopped.get()) lastFrameBase64 = b64 }
        if (status in listOf("listening", "thinking", "speaking", "ptt_idle")) {
            ws?.send(JSONObject().put("type", "image").put("data", b64).put("mime_type", "image/jpeg").toString())
        }
    }

    fun toggleMute() = setMicMuted(!muted)

    fun setMicMuted(on: Boolean) {
        if (muted == on) return
        muted = on
        if (on) {
            isPttPressed = false
            isUserSpeakingNow = false
            resetSpeechCapture()
            if (status !in listOf("ended", "connecting", "reconnecting")) {
                status = "muted"
            }
            ws?.send(JSONObject().put("type", "mute").put("on", true).toString())
        } else {
            resumeListeningState()
            val wireMuted = (activationMode == "ptt" && !isPttPressed)
            ws?.send(JSONObject().put("type", "mute").put("on", wireMuted).toString())
        }
    }

    /** G5-032: Explicit auto / push-to-talk mode switcher; updates callStatus to ptt_idle without faking mic mute. */
    @JvmName("applyActivationMode")
    fun setActivationMode(mode: String) {
        val next = if (mode == "ptt") "ptt" else "auto"
        activationMode = next
        isPttPressed = false
        isUserSpeakingNow = false
        resetSpeechCapture()
        if (status !in listOf("ended", "connecting", "reconnecting", "speaking", "thinking")) {
            resumeListeningState()
        }
        if (status != "ended" && status != "connecting") {
            val wireMuted = muted || (next == "ptt")
            ws?.send(JSONObject().put("type", "mute").put("on", wireMuted).toString())
        }
    }

    /** G5-032 / G5-039: Push-to-Talk press start (NajeLiveCallOverlay.tsx handlePttStart). */
    fun startPtt() {
        if (activationMode != "ptt" || muted || status == "ended") return
        thinkingTimeoutJob?.cancel()
        stopAssistantWordStream(clearText = true)
        if (status == "speaking") bargeIn()
        isPttPressed = true
        if (status !in listOf("connecting", "reconnecting")) {
            status = "listening"
        }
        isUserSpeakingNow = true
        synchronized(captureLock) {
            captureChunks.clear()
            captureChunkAccum.reset()
            captureTotalBytes = 0
            lastPreviewSentAtMs = System.currentTimeMillis()
            previewEpoch++
        }
        liveTranscript = ""
        liveRawTranscript = ""
        liveCorrections = emptyList()
        liveAssistantStream = ""
        ws?.send(JSONObject().put("type", "mute").put("on", false).toString())
    }

    /** G5-032 / G5-039: Push-to-Talk press release (NajeLiveCallOverlay.tsx handlePttEnd). */
    fun endPtt() {
        if (activationMode != "ptt" || !isPttPressed) return
        isPttPressed = false
        isUserSpeakingNow = false
        val wantHttpPreview = liveShouldHttpTranscriptPreview(wsConnected = ws != null, status = status)
        val capturedBytes: Int
        val snapshot: ByteArray
        synchronized(captureLock) {
            capturedBytes = captureTotalBytes
            snapshot = if (wantHttpPreview) snapshotCapturedPcmLocked() else ByteArray(0)
            captureChunks.clear()
            captureChunkAccum.reset()
            captureTotalBytes = 0
        }
        ws?.send(JSONObject().put("type", "mute").put("on", true).toString())
        if (capturedBytes > 500) {
            enterThinkingState()
            if (wantHttpPreview && snapshot.size > 500) {
                requestRealtimeTranscriptPreview(snapshot, isFinalTurnPreview = true)
            }
        } else if (status == "listening") {
            status = "ptt_idle"
        }
    }

    /** G5-026: Speaker output mute/unmute (stops assistant audio immediately when muted). */
    fun toggleSpeakerMute() = setSpeakerMuted(!speakerMuted)

    @JvmName("applySpeakerMuted")
    fun setSpeakerMuted(on: Boolean) {
        if (speakerMuted == on) return
        speakerMuted = on
        if (on) {
            stopAssistantWordStream()
            while (play.tryReceive().isSuccess) {}
            synchronized(trackLock) { runCatching { track?.run { pause(); flush() } } }
            outLevel = 0f
            if (status == "speaking") resumeListeningState()
        } else {
            synchronized(trackLock) { runCatching { track?.play() } }
        }
    }

    /** G5-029 / G5-033: Live voice playback speed (0.5x – 2.0x). */
    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        voiceSpeed = clamped
        synchronized(trackLock) { runCatching { track?.let { it.playbackParams = it.playbackParams.setSpeed(clamped) } } }
        ws?.send(JSONObject().put("type", "config").put("speed", clamped.toDouble()).toString())
    }

    /** G5-029 / G5-034: Switch audio output between speakerphone and earpiece. */
    fun setOutputDevice(device: String) {
        audioOutputDevice = device
        applyAudioOutputRouting(device)
    }

    private fun applyAudioOutputRouting(device: String) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val wantType = if (device == "speaker") AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                val target = am.availableCommunicationDevices.firstOrNull { it.type == wantType }
                if (target != null) am.setCommunicationDevice(target) else am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = (device == "speaker")
            }
        }
    }

    /** G5-030 / G5-031: Live voice/persona update while in call. */
    fun updateLiveConfig(voice: String? = null, persona: String? = null, payload: VoiceChatPayloadState? = null) {
        val j = JSONObject().put("type", "config")
        if (voice != null) {
            lastVoice = voice
            val engineVoice = resolveLiveEngineVoice(voice, payload?.selectedVoice ?: voice)
            if (payload == null) lastVoicePayload = lastVoicePayload?.copy(selectedVoice = engineVoice)
            j.put("voice", engineVoice).put("engineVoice", engineVoice).put("voiceId", voice)
        }
        if (persona != null) {
            lastPersona = persona
            j.put("persona", persona)
        }
        if (payload != null) {
            lastVoicePayload = payload
            lastTier = payload.voiceTier
            lastDelivery = payload.deliveryStyle
            lastDual = if (payload.voiceMode == "dual") {
                DualSpeakersConfig(payload.speaker1Name, payload.speaker2Name, payload.speaker1Voice, payload.speaker2Voice)
            } else null
            val extra = buildVoiceChatPayload(payload)
            extra.keys().forEach { k -> if (!j.has(k)) j.put(k, extra.get(k)) }
        }
        ws?.send(j.toString())
    }

    /** G5-052: Stop any playing assistant audio immediately (1:1 port of NajeLiveCallOverlay.tsx stopAssistantAudio). */
    fun stopAssistantAudio() {
        thinkingTimeoutJob?.cancel()
        stopAssistantWordStream()
        while (play.tryReceive().isSuccess) {}
        synchronized(trackLock) { runCatching { track?.run { pause(); flush(); if (!speakerMuted) play() } } }
        outLevel = 0f
    }

    /** G5-052: Resume listening state cleanly (1:1 port of NajeLiveCallOverlay.tsx startListeningSession). */
    fun startListeningSession() {
        if (status == "ended") return
        resumeListeningState()
        if (status == "listening" && !muted && (activationMode == "auto" || isPttPressed)) {
            ws?.send(JSONObject().put("type", "mute").put("on", false).toString())
        }
    }

    /** G5-025 / G5-052: Tap barge-in — immediately stop assistant audio and switch back to listening. */
    fun bargeIn() {
        stopAssistantAudio()
        if (status == "speaking" || status == "thinking") startListeningSession()
        ws?.send(JSONObject().put("type", "interrupt").toString())
    }

    fun stop(keepTranscript: Boolean = false) {
        if (!stopped.compareAndSet(false, true)) return
        socketGen.incrementAndGet()
        connectTimeoutJob?.cancel()
        thinkingTimeoutJob?.cancel()
        stopAssistantWordStream(clearText = !keepTranscript)
        resetSpeechCapture()
        synchronized(recLock) { runCatching { rec?.stop() } }
        synchronized(trackLock) { runCatching { track?.pause() } }
        val activeWs = ws
        ws = null
        runCatching { activeWs?.send(JSONObject().put("type", "end").toString()); activeWs?.close(1000, "bye") }
        play.close()
        sessionJob.cancel()
        synchronized(audioLifecycleLock) {
            if (!audioLoopsStarted.get()) {
                releaseRecorder()
                releaseTrack()
            }
        }
        abandonCallAudio()
        onMain {
            status = "ended"
            isUserSpeakingNow = false
            isPttPressed = false
            clearLiveDraft()
        }
    }
}

/** §B2 empty-composer state: an ink «تكلم» pill with the exact NajeCallWave vector icon (w-5 h-5). Opens the live call. */
@Composable fun LiveCallButton(size: Dp = 40.dp) {
    Row(Modifier.height(size).pressScale(.97f).clip(CircleShape).background(Ink).clickable { LiveCall.open = true }.padding(horizontal = 14.dp)
        .semantics { contentDescription = L("مكالمة مباشرة مع ناجي", "Live call with NAJE") }, verticalAlignment = Alignment.CenterVertically) {
        val c = Paper
        Icon(NajeCallWave, contentDescription = null, modifier = Modifier.size(20.dp), tint = c)
        Spacer(Modifier.width(6.dp)); Text(L("تكلم", "Talk"), color = c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun livePulseAlpha(still: Boolean, from: Float, to: Float, durationMs: Int, label: String): State<Float> {
    return if (still) {
        remember(from) { mutableFloatStateOf(from) }
    } else {
        rememberInfiniteTransition(label = label).animateFloat(
            initialValue = from,
            targetValue = to,
            animationSpec = infiniteRepeatable(tween(durationMs, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = label,
        )
    }
}

@Composable
private fun liveSpinAngle(still: Boolean, durationMs: Int, label: String): State<Float> {
    return if (still) {
        remember { mutableFloatStateOf(225f) }
    } else {
        rememberInfiniteTransition(label = label).animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(durationMs, easing = LinearEasing)),
            label = label,
        )
    }
}

/** The NAJE Orb: a soft disc that swells with NAJE's voice, pulses while thinking, and ripples with yours. */
@Composable fun NajeOrb(status: String, inLevel: Float, outLevel: Float, size: Dp = 200.dp) =
    NajeOrb(status, { inLevel }, { outLevel }, size)

@Composable fun NajeOrb(status: String, inLevel: () -> Float, outLevel: () -> Float, size: Dp = 200.dp) {
    val dark = IsDark
    val calm = dark || LocalStill.current || reducedMotion()
    val idle = livePulseAlpha(calm || status == "thinking" || status == "muted", 0f, 1f, 2400, "orb_idle")
    val thinkPulse = livePulseAlpha(calm || status != "thinking", 0f, 1f, 900, "orb_think")
    val spin = liveSpinAngle(calm, 9000, "orb_spin")
    val accent = Accent; val ink = Ink
    val paper = Paper
    Canvas(Modifier.size(size)) {
        val inl = inLevel()
        val out = outLevel()
        val idleV = idle.value
        val thinkV = thinkPulse.value
        val spinV = spin.value
        val r0 = this.size.minDimension / 2 * .56f; val c = center
        val r = r0 * (1f + (if (calm) 0f else if (status == "thinking") thinkV * .045f else idleV * .025f) + (if (status == "speaking") out * .18f else 0f))
        if (dark) {
            drawCircle(Color(0xFF2F2F2F), r, c)
            if (status == "listening" && inl > .03f) for (k in 1..2) {
                drawCircle(Color(0xFFAFAFAF), r * (1f + k * .13f + inl * .1f), c, style = Stroke(1.25.dp.toPx()))
            }
            if (status == "speaking" && out > .03f) {
                drawCircle(Color(0xFFAFAFAF), r * (1.08f + out * .12f), c, style = Stroke(1.25.dp.toPx()))
            }
            if (status == "connecting" || status == "idle" || status == "reconnecting") {
                drawArc(Color(0xFFAFAFAF), 0f, 60f, false, Offset(c.x - r * 1.16f, c.y - r * 1.16f), androidx.compose.ui.geometry.Size(r * 2.32f, r * 2.32f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
            }
            return@Canvas
        }
        // your voice: two thin rings that open outward with mic level
        if (status == "listening" && inl > .03f) for (k in 1..2) drawCircle(ink.copy(alpha = (.22f - k * .07f) * (inl * 2).coerceAtMost(1f)), r * (1f + k * .13f + inl * .1f), c, style = Stroke(1.25.dp.toPx()))
        // G5-041: thinking state halo & dual orbiting arcs
        if (status == "thinking") {
            drawCircle(ink.copy(alpha = .06f + (if (calm) .04f else thinkV * .08f)), r * (1.14f + (if (calm) 0f else thinkV * .08f)), c)
            val arcOffset = Offset(c.x - r * 1.18f, c.y - r * 1.18f)
            val arcSize = Size(r * 2.36f, r * 2.36f)
            drawArc(ink.copy(alpha = .42f), spinV * 3f, 72f, false, arcOffset, arcSize, style = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round))
            drawArc(ink.copy(alpha = .22f), spinV * 3f + 180f, 72f, false, arcOffset, arcSize, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
        }
        // NAJE's voice: a halo that swells with output
        if (status == "speaking") drawCircle(ink.copy(alpha = .07f + out * .1f), r * (1.18f + out * .12f), c)
        drawCircle(if (status == "muted") ink.copy(alpha = .35f) else ink, r, c)
        // a slow travelling light inside the disc, so it reads as a lit object, not a flat dot
        val a = Math.toRadians(if (calm) 225.0 else spinV.toDouble()); val lx = c.x + (r * .38f * kotlin.math.cos(a)).toFloat(); val ly = c.y + (r * .38f * kotlin.math.sin(a)).toFloat()
        drawCircle(Brush.radialGradient(listOf(paper.copy(alpha = .28f), Color.Transparent), Offset(lx, ly), r * .75f), r, c)
        drawCircle(accent.copy(alpha = .0f), r, c)
        if (status == "connecting" || status == "idle" || status == "reconnecting") drawArc(ink.copy(alpha = .35f), spinV * 2, 60f, false, Offset(c.x - r * 1.16f, c.y - r * 1.16f), androidx.compose.ui.geometry.Size(r * 2.32f, r * 2.32f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

private var s0: LiveSession? = null

/**
 * G5-024: Real-Time On-Screen Speech & Smart Spell-Check HUD Card.
 * 1:1 port of NajeLiveCallOverlay.tsx lines 1235-1285.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveTranscriptHudCard(
    status: String,
    liveTranscript: String,
    liveCorrections: List<SpellCorrectionItem>,
    liveAssistantStream: String,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val still = LocalStill.current || reducedMotion()
    val isWide = LocalConfiguration.current.screenWidthDp >= 600
    val pulseAlpha = livePulseAlpha(still, 1f, 0.35f, 900, "live_hud_pulse")

    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = if (dark) Color(0xFF18181B).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.95f)
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7).copy(alpha = 0.90f)
    val headerTextCol = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
    val badgeBg = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)
    val badgeBorder = if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7).copy(alpha = 0.80f)
    val badgeTextCol = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
    val checkTint = if (dark) Color(0xFF34D399) else Color(0xFF059669)
    val bodyCol = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val mutedCol = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val chipBg = if (dark) Color(0xFF022C22).copy(alpha = 0.40f) else Color(0xFFECFDF5)
    val chipBorder = if (dark) Color(0xFF065F46).copy(alpha = 0.50f) else Color(0xFFA7F3D0).copy(alpha = 0.70f)
    val chipFg = if (dark) Color(0xFF6EE7B7) else Color(0xFF065F46)

    CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 576.dp)
                .padding(bottom = 12.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = cardShape,
                    ambientColor = Color.Black.copy(alpha = 0.08f),
                    spotColor = Color.Black.copy(alpha = 0.14f),
                )
                .clip(cardShape)
                .background(cardBg)
                .border(1.dp, cardBorder, cardShape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // Header row: pulsing emerald-500 dot + status title | smart spellcheck badge
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .graphicsLayer { alpha = if (still) 1f else pulseAlpha.value }
                            .clip(CircleShape)
                            .background(Color(0xFF10B981)),
                    )
                    Text(
                        text = if (status == "speaking") {
                            L("رد ناجي المباشر", "Naje live reply")
                        } else {
                            L("كتابة كلامك أول بأول", "Transcribing live")
                        },
                        color = headerTextCol,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeBg)
                        .border(1.dp, badgeBorder, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(LuCheck25, null, Modifier.size(12.dp), tint = checkTint)
                    Text(
                        text = L("تدقيق إملائي ذكي", "Smart spellcheck"),
                        color = badgeTextCol,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            // User's live spell-checked speech (G5-040 / G5-041: shows thinking draft "جاري كتابة كلامك وتدقيقه إملائياً..." when thinking)
            Text(
                text = liveTranscript.ifBlank {
                    if (status == "thinking") {
                        L("جاري كتابة كلامك وتدقيقه إملائياً...", "Transcribing and spell-checking your speech...")
                    } else {
                        L("جاري التقاط كلامك وكتابته فوراً...", "Capturing and transcribing your speech...")
                    }
                },
                color = bodyCol,
                fontSize = if (isWide) 15.sp else 14.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.animateContentSize(),
            )

            // Smart Spell-Check Corrections Chips (emerald-50 / emerald-950/40)
            if (liveCorrections.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                    thickness = 1.dp,
                    color = if (dark) Color(0xFF27272A).copy(alpha = 0.80f) else Color(0xFFF4F4F5),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = L("تم التصحيح تلقائياً:", "Auto-corrected:"),
                        color = mutedCol,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    liveCorrections.takeLast(4).forEach { corr ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(chipBg)
                                .border(1.dp, chipBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = corr.original,
                                color = chipFg.copy(alpha = 0.60f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.LineThrough,
                            )
                            Text(
                                text = if (Lang.en) "→" else "←",
                                color = chipFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = corr.corrected,
                                color = chipFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Naje's live word-by-word spoken response stream OR G5-049 explicit thinking draft indicator
            if (liveAssistantStream.isNotBlank()) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                    thickness = 1.dp,
                    color = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7).copy(alpha = 0.70f),
                )
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = if (dark) Color.White else Color(0xFF18181B),
                            )
                        ) {
                            append(L("ناجي: ", "NAJE: "))
                        }
                        append(liveAssistantStream)
                    },
                    color = headerTextCol,
                    fontSize = if (isWide) 14.sp else 12.sp,
                    lineHeight = 20.sp,
                )
            } else if (status == "thinking" && liveTranscript.isNotBlank()) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                    thickness = 1.dp,
                    color = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7).copy(alpha = 0.70f),
                )
                Text(
                    text = L("جاري كتابة كلامك وتدقيقه إملائياً...", "Transcribing and spell-checking your speech..."),
                    color = mutedCol,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun LiveEqBars(
    audioLevels: () -> List<Float>,
    activeAnim: Boolean,
    still: Boolean,
    barColor: Color,
) {
    val levels = if (activeAnim) audioLevels() else null
    val animLevels = List(5) { idx ->
        val raw = levels?.getOrElse(idx) { 0.25f } ?: 0.25f
        val targetH = if (activeAnim) maxOf(4f, raw * 16f) else 4f
        animateFloatAsState(
            targetValue = targetH,
            animationSpec = tween(durationMillis = if (still) 0 else 100),
            label = "eq$idx",
        )
    }
    Canvas(modifier = Modifier.width(21.dp).height(16.dp)) {
        val barW = 2.2.dp.toPx()
        val gap = 2.5.dp.toPx()
        val radius = CornerRadius(barW / 2f, barW / 2f)
        for (i in 0 until 5) {
            val hPx = animLevels[i].value.dp.toPx().coerceIn(4.dp.toPx(), size.height)
            val x = i * (barW + gap)
            val y = (size.height - hPx) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barW, hPx),
                cornerRadius = radius,
            )
        }
    }
}

/**
 * G5-025 / G5-052: Floating "تفضل" Status Pill with 5-bar Canvas Equalizer, PTT press/release & tap barge-in.
 * 1:1 port of NajeLiveCallOverlay.tsx lines 1287-1330.
 */
@Composable
private fun LiveStatusPill(
    statusLabel: String,
    audioLevels: () -> List<Float>,
    activeAnim: Boolean,
    isListeningPulse: Boolean,
    isError: Boolean,
    isPttMode: Boolean,
    isPttPressed: Boolean = false,
    isMicMuted: Boolean = false,
    isSpeaking: Boolean = false,
    onPttStart: () -> Unit,
    onPttEnd: () -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val still = LocalStill.current || reducedMotion()
    val bg = if (dark) Color(0xFF18181B) else Color.White
    val border = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7).copy(alpha = 0.90f)
    val barColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val textColor = when {
        isError -> EndRed
        dark -> Color(0xFFF4F4F5)
        else -> Color(0xFF18181B)
    }

    val labelPulse = livePulseAlpha(still || !isListeningPulse, 1f, 0.60f, 900, "pill_listen_pulse")
    val curPtt by rememberUpdatedState(isPttMode)
    val curMuted by rememberUpdatedState(isMicMuted)
    val curSpeaking by rememberUpdatedState(isSpeaking)
    val curStart by rememberUpdatedState(onPttStart)
    val curEnd by rememberUpdatedState(onPttEnd)
    val curTap by rememberUpdatedState(onTap)

    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed || isPttPressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = if (still) 0 else 100),
        label = "pillScale",
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier
                .widthIn(max = 340.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(
                    elevation = 2.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.06f),
                    spotColor = Color.Black.copy(alpha = 0.10f),
                )
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, border, CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            val startedPtt = livePttPressShouldStart(curPtt, curMuted, curSpeaking)
                            try {
                                if (startedPtt) curStart()
                                tryAwaitRelease()
                            } finally {
                                if (startedPtt) curEnd()
                                pressed = false
                            }
                        },
                        onTap = {
                            if (livePttTapShouldFire(curPtt, curMuted, curSpeaking)) curTap()
                        },
                    )
                }
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = statusLabel
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiveEqBars(audioLevels = audioLevels, activeAnim = activeAnim, still = still, barColor = barColor)

            CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                Text(
                    text = statusLabel,
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = if (isListeningPulse && !still) labelPulse.value else 1f
                    },
                )
            }
        }
    }
}

/**
 * G5-031: Horizontal Persona Carousel with custom SVG icons, bold title, optional subtitle,
 * and selected 2dp border + shadow-xs (1:1 port of NajeLiveCallOverlay.tsx lines 1586-1620).
 */
@Composable
private fun LivePersonaCarousel(
    selectedPersona: String,
    onSelect: (String) -> Unit,
    onTintedSurface: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LivePersonas.forEach { p ->
            val isSelected = selectedPersona == p.id
            val pShape = RoundedCornerShape(16.dp)
            val pBg = if (dark) {
                if (isSelected) Color(0xFF27272A) else Color(0xFF27272A).copy(alpha = 0.80f)
            } else {
                Color.White
            }
            val pBorderColor = if (isSelected) {
                if (dark) Color.White else Color(0xFF09090B)
            } else if (onTintedSurface) {
                Color.Transparent
            } else {
                if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
            }
            val pFg = if (isSelected) {
                if (dark) Color.White else Color(0xFF09090B)
            } else {
                if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
            }
            val pIconTint = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)

            Row(
                modifier = Modifier
                    .then(
                        if (isSelected) Modifier.shadow(
                            elevation = 1.dp,
                            shape = pShape,
                            ambientColor = Color.Black.copy(alpha = 0.06f),
                            spotColor = Color.Black.copy(alpha = 0.10f),
                        ) else Modifier
                    )
                    .clip(pShape)
                    .background(pBg)
                    .border(if (isSelected) 2.dp else 1.dp, pBorderColor, pShape)
                    .clickable { onSelect(p.id) }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .semantics {
                        role = Role.RadioButton
                        contentDescription = listOfNotNull(p.title, p.subtitle).joinToString(" ")
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RenderPersonaIcon(
                    icon = p.icon,
                    modifier = Modifier.size(20.dp),
                    tint = pIconTint,
                )
                Text(
                    text = p.title,
                    color = pFg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (p.subtitle != null) {
                    Text(
                        text = p.subtitle,
                        color = Color(0xFFA1A1AA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMicActivityDots(
    audioLevels: () -> List<Float>,
    callStatus: String,
    isPttPressed: Boolean,
    still: Boolean,
    dark: Boolean,
    micFg: Color,
) {
    val levels = if (callStatus == "listening") audioLevels() else emptyList()
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (dotIdx in 0 until 5) {
            val dotActive = callStatus == "listening" && levels.getOrElse(dotIdx) { 0f } > 0.32f
            val dotAlphaState = animateFloatAsState(
                targetValue = if (dotActive) 1f else 0.60f,
                animationSpec = tween(durationMillis = if (still) 0 else 100),
                label = "micDot$dotIdx",
            )
            val dotColor = if (dotActive) {
                if (isPttPressed) micFg else if (dark) Color.White else Color(0xFF18181B)
            } else {
                if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA)
            }
            Box(
                modifier = Modifier
                    .size(3.dp)
                    .graphicsLayer { alpha = dotAlphaState.value }
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

/**
 * G5-026 & G5-028: Grok-style 4-pill Control Dock (Video, Speaker, Mic+5-dots+PTT, Settings+PersonaBadge)
 * + Bottom Row (Red End-Call Pill + Compact Inline Composer with live smartSpellCheckText).
 * 1:1 port of NajeLiveCallOverlay.tsx lines 1332-1514.
 */
@Composable
private fun LiveControlDock(
    videoMode: String,
    isSpeakerMuted: Boolean,
    isMicMuted: Boolean,
    isPttMode: Boolean,
    isPttPressed: Boolean,
    callStatus: String,
    audioLevels: () -> List<Float>,
    activePersona: LivePersonaOption,
    inlineInput: TextFieldValue,
    onInlineInputChange: (TextFieldValue) -> Unit,
    onInlineSubmit: () -> Unit,
    onToggleVideoMenu: () -> Unit,
    onOpenAttachmentMenu: (() -> Unit)? = null,
    onToggleSpeaker: () -> Unit,
    onToggleMic: () -> Unit,
    onPttStart: () -> Unit,
    onPttEnd: () -> Unit,
    onOpenSettings: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val still = LocalStill.current || reducedMotion()
    val neutralBg = if (dark) Color(0xFF27272A).copy(alpha = 0.90f) else Color(0xFFF4F4F5)
    val neutralFg = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val orangeShadow = Modifier.shadow(
        elevation = 8.dp,
        shape = CircleShape,
        ambientColor = LiveOrangeShadow,
        spotColor = LiveOrangeShadow,
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 672.dp)
                .padding(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // G5-026: 4 equal rounded-full h-13 (52dp) pills with 10dp gap (grid-cols-4 gap-2.5)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 1. Video / Screen Share Button (Leftmost)
                val videoActive = videoMode != "none"
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .pressScale(0.95f)
                        .then(if (videoActive) orangeShadow else Modifier)
                        .clip(CircleShape)
                        .background(if (videoActive) LiveOrange else neutralBg)
                        .clickable(onClick = onToggleVideoMenu)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (LIVE_SCREEN_SHARE_IMPLEMENTED) {
                                L("الكاميرا ومشاركة الشاشة", "Camera & screen share")
                            } else {
                                L("الكاميرا", "Camera")
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LuVideo,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (videoActive) Color.White else neutralFg,
                    )
                }

                // 2. Speaker Output Mute/Unmute Button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .pressScale(0.95f)
                        .then(if (isSpeakerMuted) orangeShadow else Modifier)
                        .clip(CircleShape)
                        .background(if (isSpeakerMuted) LiveOrange else neutralBg)
                        .clickable(onClick = onToggleSpeaker)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (isSpeakerMuted) L("تشغيل مكبر الصوت", "Unmute speaker") else L("كتم مكبر الصوت", "Mute speaker")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isSpeakerMuted) LuVolumeX else LuVolume2,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (isSpeakerMuted) Color.White else neutralFg,
                    )
                }

                // 3. Microphone Mute/Unmute Button (5 audio dots underneath when active, orange when muted, PTT press-and-hold)
                val micBg = when {
                    isMicMuted -> LiveOrange
                    isPttPressed -> if (dark) Color.White else Color(0xFF18181B)
                    else -> neutralBg
                }
                val micFg = when {
                    isMicMuted -> Color.White
                    isPttPressed -> if (dark) Color(0xFF18181B) else Color.White
                    else -> neutralFg
                }
                var micPressed by remember { mutableStateOf(false) }
                val micScale by animateFloatAsState(
                    targetValue = if (micPressed || isPttPressed) 0.95f else 1f,
                    animationSpec = tween(durationMillis = if (still) 0 else 100),
                    label = "micScale",
                )
                val curMicMuted by rememberUpdatedState(isMicMuted)
                val curToggleMic by rememberUpdatedState(onToggleMic)
                val curPttStart by rememberUpdatedState(onPttStart)
                val curPttEnd by rememberUpdatedState(onPttEnd)
                val micInteractionModifier = if (isPttMode) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                micPressed = true
                                val unmuteOnly = curMicMuted
                                val startedPtt = !unmuteOnly
                                try {
                                    if (unmuteOnly) curToggleMic()
                                    else curPttStart()
                                    tryAwaitRelease()
                                } finally {
                                    if (startedPtt) curPttEnd()
                                    micPressed = false
                                }
                            }
                        )
                    }
                } else {
                    Modifier.pressScale(0.95f).clickable(onClick = onToggleMic)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .graphicsLayer { scaleX = micScale; scaleY = micScale }
                        .then(if (isMicMuted) orangeShadow else Modifier)
                        .clip(CircleShape)
                        .background(micBg)
                        .then(micInteractionModifier)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (isMicMuted) L("إلغاء كتم الميكروفون", "Unmute microphone") else L("كتم الميكروفون", "Mute microphone")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isMicMuted) {
                        Icon(LuMicOff, null, Modifier.size(20.dp), tint = micFg)
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(LuMic, null, Modifier.size(18.dp), tint = micFg)
                            LiveMicActivityDots(
                                audioLevels = audioLevels,
                                callStatus = callStatus,
                                isPttPressed = isPttPressed,
                                still = still,
                                dark = dark,
                                micFg = micFg,
                            )
                        }
                    }
                }

                // 4. Voice Settings Button with absolute -top-1 left-2 active Persona floating badge
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pressScale(0.95f)
                            .clip(CircleShape)
                            .background(neutralBg)
                            .clickable(onClick = onOpenSettings)
                            .semantics {
                                role = Role.Button
                                contentDescription = L("إعدادات الصوت والشخصية", "Voice & persona settings")
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuSettings, null, Modifier.size(20.dp), tint = neutralFg)
                    }
                    // Floating Active Persona Badge (absolute -top-1 left-2 w-6 h-6)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = 8.dp, y = (-4).dp)
                            .size(24.dp)
                            .shadow(
                                elevation = 2.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.08f),
                                spotColor = Color.Black.copy(alpha = 0.12f),
                            )
                            .clip(CircleShape)
                            .background(if (dark) Color(0xFF18181B) else Color.White)
                            .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        RenderPersonaIcon(
                            icon = activePersona.icon,
                            modifier = Modifier.size(14.dp),
                            tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                        )
                    }
                }
            }

            // G5-028: Bottom-most Row — Red End-Call Pill (#f25749) + Compact Pill Inline Composer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Red End Call Pill Button (h-12 px-6 rounded-full bg-[#f25749])
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .pressScale(0.95f)
                        .shadow(
                            elevation = 2.dp,
                            shape = CircleShape,
                            ambientColor = LiveEndRed.copy(alpha = 0.20f),
                            spotColor = LiveEndRed.copy(alpha = 0.25f),
                        )
                        .clip(CircleShape)
                        .background(LiveEndRed)
                        .clickable(onClick = onEndCall)
                        .padding(horizontal = 24.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = L("إنهاء المكالمة", "End call")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuPhoneOff, null, Modifier.size(20.dp), tint = Color.White)
                }

                // Compact Pill Input ("اسأل عن أي شيء (مع تدقيق إملائي ذكي)")
                var inputFocused by remember { mutableStateOf(false) }
                val inputBorder = if (inputFocused) {
                    if (dark) Color(0xFF3F3F46) else Color(0xFFD4D4D8)
                } else {
                    Color.Transparent
                }
                val hasText = inlineInput.text.isNotBlank()

                CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(neutralBg)
                            .border(1.dp, inputBorder, CircleShape)
                            .padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BasicTextField(
                            value = inlineInput,
                            onValueChange = onInlineInputChange,
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { inputFocused = it.isFocused },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = neutralFg,
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Default,
                            ),
                            cursorBrush = SolidColor(neutralFg),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onInlineSubmit() }),
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                    if (inlineInput.text.isEmpty()) {
                                        Text(
                                            text = L(
                                                "اسأل عن أي شيء (مع تدقيق إملائي ذكي)",
                                                "Ask anything (smart spellcheck)"
                                            ),
                                            color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )

                        if (hasText) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .pressScale(0.95f)
                                    .clip(CircleShape)
                                    .background(if (dark) Color.White else Color(0xFF18181B))
                                    .clickable(onClick = onInlineSubmit)
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = L("إرسال", "Send")
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = LuArrowUpBold,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (dark) Color(0xFF18181B) else Color.White,
                                )
                            }
                        } else {
                            // G5-056: Plus button in live inline composer when no text; calls onOpenAttachmentMenu or toggles video menu
                            val plusInteraction = remember { MutableInteractionSource() }
                            val plusPressed by plusInteraction.collectIsPressedAsState()
                            val plusBg = if (plusPressed) {
                                if (dark) Color(0xFF3F3F46).copy(alpha = 0.60f) else Color(0xFFE4E4E7).copy(alpha = 0.70f)
                            } else {
                                Color.Transparent
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .pressScale(0.95f)
                                    .clip(CircleShape)
                                    .background(plusBg)
                                    .clickable(
                                        interactionSource = plusInteraction,
                                        indication = null,
                                        onClick = {
                                            if (onOpenAttachmentMenu != null) onOpenAttachmentMenu()
                                            else onToggleVideoMenu()
                                        },
                                    )
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = L("إضافة مرفق أو كاميرا", "Add attachment or camera")
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = LuPlus,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * G5-026: Video / Screen Share floating menu anchored above the leftmost Video pill.
 * 1:1 port of NajeLiveCallOverlay.tsx lines 1336-1374.
 */
@Composable
private fun LiveVideoMenuOverlay(
    visible: Boolean,
    videoMode: String,
    onDismiss: () -> Unit,
    onSelectCamera: () -> Unit,
    onSelectScreen: (() -> Unit)? = null,
    onStopVideo: () -> Unit,
) {
    val dark = IsDark
    val still = LocalStill.current || reducedMotion()
    val dur = if (still) 0 else 150
    val slideOffsetPx = with(LocalDensity.current) { 8.dp.roundToPx() }
    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = if (dark) Color(0xFF18181B) else Color.White
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7).copy(alpha = 0.80f)
    val textCol = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val iconCol = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)

    if (visible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(35f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(38f)
                .systemBarsPadding()
                .imePadding()
                .padding(start = 20.dp, bottom = 136.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(dur, easing = LinearOutSlowInEasing)) +
                    scaleIn(tween(dur, easing = LinearOutSlowInEasing), initialScale = 0.96f) +
                    slideInVertically(tween(dur, easing = LinearOutSlowInEasing)) { slideOffsetPx },
                exit = fadeOut(tween(dur, easing = LinearOutSlowInEasing)) +
                    scaleOut(tween(dur, easing = LinearOutSlowInEasing), targetScale = 0.96f) +
                    slideOutVertically(tween(dur, easing = LinearOutSlowInEasing)) { slideOffsetPx },
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                    Column(
                        modifier = Modifier
                            .width(192.dp)
                            .shadow(
                                elevation = 24.dp,
                                shape = cardShape,
                                ambientColor = Color.Black.copy(alpha = 0.25f),
                                spotColor = Color.Black.copy(alpha = 0.35f),
                            )
                            .clip(cardShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, cardShape)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onSelectCamera)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = L("كاميرا", "Camera"),
                                color = textCol,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(LuVideo, null, Modifier.size(16.dp), tint = iconCol)
                        }
                        if (LIVE_SCREEN_SHARE_IMPLEMENTED && onSelectScreen != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onSelectScreen)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = L("مشاركة الشاشة", "Screen share"),
                                    color = textCol,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(LuMonitorUp, null, Modifier.size(16.dp), tint = iconCol)
                            }
                        }
                        if (videoMode != "none") {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 2.dp),
                                thickness = 1.dp,
                                color = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onStopVideo)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = L("إيقاف الفيديو", "Stop video"),
                                    color = Color(0xFFDC2626),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(LuX, null, Modifier.size(14.dp), tint = Color(0xFFDC2626))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * G5-029 / G5-030 / G5-031: In-call Voice Settings Bottom Sheet ("إعدادات الصوت").
 * 1:1 port of NajeLiveCallOverlay.tsx lines 1516-1711:
 * - Scrim bg-black/40, sheet max-w-lg rounded-t-[28px] bg-[#f4f4f6] dark:bg-zinc-900 pt-3 pb-7 px-5 shadow-2xl
 * - Drag handle w-10 h-1.5 zinc-300/700, title "إعدادات الصوت"
 * - 1. Expandable Voice selector card + LiveVoices list with desc & Check (G5-030)
 * - 2. Persona horizontal carousel (G5-031)
 * - 3. Voice activation mode (الافتراضي / اضغط للكلام)
 * - 4. Voice speed custom slider (0.5x – 2.0x)
 * - 5. Audio output device toggle card (مكبر الصوت / سماعة الجهاز)
 */
@Composable
private fun LiveVoiceSettingsSheet(
    visible: Boolean,
    showVoicePicker: Boolean,
    onToggleVoicePicker: () -> Unit,
    selectedVoiceId: String,
    onSelectVoice: (LiveVoiceOption) -> Unit,
    selectedPersona: String,
    onSelectPersona: (String) -> Unit,
    activationMode: String,
    onSelectActivationMode: (String) -> Unit,
    voiceSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    audioOutputDevice: String,
    onToggleAudioOutputDevice: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dark = IsDark
    val still = LocalStill.current || reducedMotion()
    val fadeDur = if (still) 0 else 150
    val slideDur = if (still) 0 else 200
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val sheetBg = if (dark) Color(0xFF18181B) else Color(0xFFF4F4F6)
    val cardBg = if (dark) Color(0xFF27272A).copy(alpha = 0.90f) else Color.White
    val listBg = if (dark) Color(0xFF27272A) else Color.White
    val listBorder = if (dark) Color(0xFF3F3F46).copy(alpha = 0.70f) else Color(0xFFF4F4F5)
    val titleCol = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val secondaryCol = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B)
    val mutedCol = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val activeVoiceObj = LiveVoices.firstOrNull { it.id == selectedVoiceId } ?: LiveVoices.first()

    Box(modifier = Modifier.fillMaxSize().zIndex(50f)) {
        // Scrim: bg-black/40 backdrop-blur-[2px] animate-in fade-in duration-150 (G5-044)
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(fadeDur, easing = LinearOutSlowInEasing)),
            exit = fadeOut(tween(fadeDur, easing = LinearOutSlowInEasing)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.40f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        // Bottom Sheet Container: animate-in slide-in-from-bottom duration-200 + scale(0.96) + shadow-2xl (G5-044)
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(fadeDur, easing = LinearOutSlowInEasing)) +
                scaleIn(tween(slideDur, easing = LinearOutSlowInEasing), initialScale = 0.96f) +
                slideInVertically(tween(slideDur, easing = LinearOutSlowInEasing)) { it },
            exit = fadeOut(tween(fadeDur, easing = LinearOutSlowInEasing)) +
                scaleOut(tween(slideDur, easing = LinearOutSlowInEasing), targetScale = 0.96f) +
                slideOutVertically(tween(slideDur, easing = LinearOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 512.dp)
                        .shadow(
                            elevation = 24.dp,
                            shape = sheetShape,
                            ambientColor = Color.Black.copy(alpha = 0.25f),
                            spotColor = Color.Black.copy(alpha = 0.35f),
                        )
                        .clip(sheetShape)
                        .background(sheetBg)
                        .heightIn(max = maxSheetHeight)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(top = 12.dp, bottom = 28.dp, start = 20.dp, end = 20.dp),
                ) {
                    // Top Drag Handle (w-10 h-1.5 rounded-full bg-zinc-300 dark:bg-zinc-700 mx-auto mb-4)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(if (dark) Color(0xFF3F3F46) else Color(0xFFD4D4D8)),
                        )
                    }

                    // Sheet Header Title ("إعدادات الصوت")
                    Text(
                        text = L("إعدادات الصوت", "Voice Settings"),
                        color = titleCol,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp),
                    )

                    // 1. الصوت (Expandable Voice Selector Card — G5-030)
                    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                        val chevronRot by animateFloatAsState(
                            targetValue = if (showVoicePicker) (if (Lang.en) 90f else -90f) else 0f,
                            animationSpec = if (still) snap() else NajeSpring,
                            label = "voiceChevron",
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(
                                    elevation = 1.dp,
                                    shape = RoundedCornerShape(16.dp),
                                    ambientColor = Color.Black.copy(alpha = 0.04f),
                                    spotColor = Color.Black.copy(alpha = 0.06f),
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .clickable(onClick = onToggleVoicePicker)
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "${L("الصوت", "Voice")}: ${activeVoiceObj.label}"
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = L("الصوت", "Voice"),
                                color = titleCol,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = activeVoiceObj.label,
                                    color = secondaryCol,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Icon(
                                    imageVector = if (Lang.en) LuChevronRight else LuChevronLeft,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp).rotate(chevronRot),
                                    tint = secondaryCol,
                                )
                            }
                        }

                        val modalDur = if (still) 0 else 160
                        AnimatedVisibility(
                            visible = showVoicePicker,
                            enter = fadeIn(tween(modalDur, easing = LinearOutSlowInEasing)) +
                                scaleIn(tween(modalDur, easing = LinearOutSlowInEasing), initialScale = 0.96f),
                            exit = fadeOut(tween(modalDur, easing = LinearOutSlowInEasing)) +
                                scaleOut(tween(modalDur, easing = LinearOutSlowInEasing), targetScale = 0.96f),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .shadow(
                                        elevation = 2.dp,
                                        shape = RoundedCornerShape(16.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.06f),
                                        spotColor = Color.Black.copy(alpha = 0.10f),
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(listBg)
                                    .border(1.dp, listBorder, RoundedCornerShape(16.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                LiveVoices.forEach { v ->
                                    val isSelected = v.id == selectedVoiceId
                                    val rowBg = if (isSelected) {
                                        if (dark) Color.White else Color(0xFF18181B)
                                    } else {
                                        Color.Transparent
                                    }
                                    val rowFg = if (isSelected) {
                                        if (dark) Color(0xFF18181B) else Color.White
                                    } else {
                                        if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
                                    }
                                    val descCol = if (isSelected) {
                                        if (dark) Color(0xFF52525B) else Color(0xFFD4D4D8)
                                    } else {
                                        Color(0xFF71717A)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(rowBg)
                                            .clickable { onSelectVoice(v) }
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .semantics {
                                                role = Role.RadioButton
                                                contentDescription = "${v.label} ${v.desc}"
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = v.label,
                                                color = rowFg,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = v.desc,
                                                color = descCol,
                                                fontSize = 12.sp,
                                            )
                                        }
                                        if (isSelected) {
                                            Spacer(Modifier.width(8.dp))
                                            Icon(LuCheck, null, Modifier.size(16.dp), tint = rowFg)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. الشخصية (Persona Horizontal Carousel — G5-031)
                    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                        Text(
                            text = L("الشخصية", "Persona"),
                            color = titleCol,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 12.dp),
                        )
                        LivePersonaCarousel(
                            selectedPersona = selectedPersona,
                            onSelect = onSelectPersona,
                            onTintedSurface = true,
                        )
                    }

                    // 3. تفعيل الصوت (Voice Activation Mode — auto / ptt)
                    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                        Text(
                            text = L("تفعيل الصوت", "Voice Activation"),
                            color = titleCol,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 12.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            listOf(
                                "auto" to L("الافتراضي", "Default"),
                                "ptt" to L("اضغط للكلام", "Push to talk"),
                            ).forEach { (id, label) ->
                                val selected = activationMode == id
                                val btnShape = if (selected) CircleShape else RoundedCornerShape(16.dp)
                                val btnBg = if (selected) {
                                    if (dark) Color.White else Color(0xFF09090B)
                                } else {
                                    cardBg
                                }
                                val btnFg = if (selected) {
                                    if (dark) Color(0xFF09090B) else Color.White
                                } else {
                                    titleCol
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(
                                            if (selected) Modifier.shadow(
                                                elevation = 1.dp,
                                                shape = btnShape,
                                                ambientColor = Color.Black.copy(alpha = 0.08f),
                                                spotColor = Color.Black.copy(alpha = 0.12f),
                                            ) else Modifier
                                        )
                                        .clip(btnShape)
                                        .background(btnBg)
                                        .clickable { onSelectActivationMode(id) }
                                        .padding(vertical = 14.dp, horizontal = 16.dp)
                                        .semantics {
                                            role = Role.RadioButton
                                            contentDescription = label
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        color = btnFg,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // 4. سرعة الصوت (Voice Speed Slider 0.5x – 2.0x)
                    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                        val speedLabel = if (kotlin.math.abs(voiceSpeed - kotlin.math.round(voiceSpeed)) < 0.01f) {
                            "${kotlin.math.round(voiceSpeed).toInt()}x"
                        } else {
                            String.format(Locale.US, "%.1fx", voiceSpeed)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = L("سرعة الصوت", "Voice Speed"),
                                color = titleCol,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = speedLabel,
                                    color = titleCol,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        val isRtl = !Lang.en
                        val currentOnSpeedChange by rememberUpdatedState(onSpeedChange)
                        val fillFraction = (((voiceSpeed - 0.5f) / 1.5f).coerceIn(0.08f, 0.92f))
                        var trackWidthPx by remember { mutableFloatStateOf(1f) }
                        fun updateSpeedFromX(x: Float) {
                            val w = trackWidthPx.coerceAtLeast(1f)
                            val frac = if (isRtl) (1f - (x / w)).coerceIn(0f, 1f) else (x / w).coerceIn(0f, 1f)
                            val raw = 0.5f + frac * 1.5f
                            val snapped = (kotlin.math.round(raw * 10f) / 10f).coerceIn(0.5f, 2.0f)
                            currentOnSpeedChange(snapped)
                        }
                        val fillBarColor = if (dark) Color.White else Color(0xFF09090B)
                        val trackBarColor = if (dark) Color(0xFF27272A) else Color.White
                        val endDotColor = if (dark) Color(0xFFD4D4D8) else Color(0xFF18181B)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .padding(horizontal = 4.dp)
                                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                                .pointerInput(isRtl) {
                                    detectTapGestures { offset -> updateSpeedFromX(offset.x) }
                                }
                                .pointerInput(isRtl) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        updateSpeedFromX(change.position.x)
                                    }
                                }
                                .semantics {
                                    contentDescription = "${L("سرعة الصوت", "Voice Speed")} $speedLabel"
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Start filled dark bar
                            Box(
                                modifier = Modifier
                                    .weight(fillFraction)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp))
                                    .background(fillBarColor),
                            )
                            // Vertical thumb bar
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .width(4.dp)
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(fillBarColor),
                            )
                            // Remaining light bar with end dot
                            Box(
                                modifier = Modifier
                                    .weight((1f - fillFraction).coerceAtLeast(0.08f))
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(topEnd = 7.dp, bottomEnd = 7.dp))
                                    .background(trackBarColor),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(endDotColor),
                                )
                            }
                        }
                    }

                    // 5. جهاز تشغيل الصوت (Audio Output Device Card)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 1.dp,
                                shape = RoundedCornerShape(16.dp),
                                ambientColor = Color.Black.copy(alpha = 0.04f),
                                spotColor = Color.Black.copy(alpha = 0.06f),
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .clickable(onClick = onToggleAudioOutputDevice)
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = L("جهاز تشغيل الصوت", "Audio Output Device")
                            },
                    ) {
                        Text(
                            text = L("جهاز تشغيل الصوت", "Audio Output Device"),
                            color = titleCol,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(LuVolume2, null, Modifier.size(14.dp), tint = mutedCol)
                            Text(
                                text = if (audioOutputDevice == "speaker") L("مكبر الصوت", "Speaker") else L("سماعة الجهاز", "Earpiece"),
                                color = mutedCol,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Full-screen call. Foreground-only in v1: leaving the screen ends the call. */
@Composable fun LiveCallScreen(preview: Boolean = false, close: () -> Unit) =
    LiveCallScreen(
        preview = preview,
        onLiveDraftChange = LiveCall.onLiveDraftChange,
        onOpenAttachmentMenu = LiveCall.onOpenAttachmentMenu,
        close = close,
    )

@Composable fun LiveCallScreen(
    preview: Boolean = false,
    onLiveDraftChange: ((LiveCallDraftState?) -> Unit)?,
    onOpenAttachmentMenu: (() -> Unit)? = null,
    close: () -> Unit,
) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var voice by remember { mutableStateOf(if (preview) LiveVoices.first().id else Prefs.liveVoice(ctx)) }
    var persona by remember { mutableStateOf(if (preview) "kids_story" else Prefs.livePersona(ctx)) }
    var voiceMode by remember { mutableStateOf(if (preview && PreviewFlags.sub == "studio_dual") "dual" else "single") }
    var voiceTier by remember { mutableStateOf("core") }
    var deliveryStyle by remember { mutableStateOf("default") }
    var selectedStudioVoice by remember { mutableStateOf(LiveVoices.firstOrNull { it.id == voice }?.engineVoice ?: LiveVoices.first().engineVoice) }
    var speaker1Name by remember { mutableStateOf(L("عمر", "Omar")) }
    var speaker2Name by remember { mutableStateOf(L("سارة", "Sara")) }
    var speaker1Voice by remember { mutableStateOf("Puck") }
    var speaker2Voice by remember { mutableStateOf("Kore") }
    var showDualSetup by remember { mutableStateOf(preview && PreviewFlags.sub == "dual") }
    var showVoiceStudio by remember { mutableStateOf(preview && PreviewFlags.sub in listOf("studio", "studio_dual")) }
    var showSettingsSheet by remember { mutableStateOf(preview && PreviewFlags.sub in listOf("settings", "settings_voices")) }
    var showVoicePicker by remember { mutableStateOf(preview && PreviewFlags.sub == "settings_voices") }
    var showVideoMenu by remember { mutableStateOf(preview && PreviewFlags.sub == "video_menu") }
    var cameraFacingFront by remember { mutableStateOf(false) }
    var videoMode by remember { mutableStateOf(if (preview && PreviewFlags.sub == "camera") "camera" else "none") }
    var activationMode by remember { mutableStateOf(if (preview) (if (PreviewFlags.sub in listOf("ptt_idle", "ptt_pressed")) "ptt" else "auto") else Prefs.liveActivation(ctx)) } // "auto" | "ptt"
    var voiceSpeed by remember { mutableFloatStateOf(if (preview) 1.0f else Prefs.liveSpeed(ctx)) }
    var audioOutputDevice by remember { mutableStateOf(if (preview) "speaker" else Prefs.liveOutputDevice(ctx)) } // "speaker" | "earpiece"
    var inlineInput by remember { mutableStateOf(TextFieldValue("")) }
    var asked by remember { mutableStateOf(preview) }
    var granted by remember { mutableStateOf(preview || ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    var camOk by remember { mutableStateOf(preview || ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        camOk = ok
        if (ok) {
            s0?.camera = true
            videoMode = "camera"
        }
    }
    val s = remember { LiveSession(ctx, scope).apply {
        this.activationMode = activationMode
        this.voiceSpeed = voiceSpeed
        this.audioOutputDevice = audioOutputDevice
        this.onLiveDraftChange = onLiveDraftChange
        if (preview) {
            val st = PreviewFlags.sub.takeIf { it in listOf("connecting", "listening", "thinking", "speaking", "muted", "reconnecting", "camera", "ptt_idle", "ptt_pressed") } ?: "speaking"
            status = when (st) {
                "muted" -> "muted"
                "camera", "ptt_pressed" -> "listening"
                else -> st
            }
            isPttPressed = st == "ptt_pressed"
            muted = st == "muted"; camera = st == "camera"
            outLevel = if (st == "speaking") .55f else 0f; inLevel = if (st in listOf("listening", "camera", "ptt_pressed")) .5f else 0f
            if (st != "connecting") { seconds = 134; points = 1.34 /* sample data, preview only */
                val rawSample = "ناجي ساعدني أرتب يومي بكره"
                val fixedSample = "ناجي، ساعدني أرتّب يومي بكرة"
                captions.add(Caption("user", fixedSample, original = rawSample))
                liveRawTranscript = rawSample
                liveTranscript = fixedSample
                liveCorrections = mergeCorrections(
                    smartSpellCheckText(rawSample, true).corrections,
                    extractWordCorrections(rawSample, fixedSample),
                )
                if (st == "listening" || st == "ptt_pressed") isUserSpeakingNow = true
                if (st !in listOf("listening", "thinking", "ptt_idle", "ptt_pressed")) {
                    val replySample = "أكيد. خلّينا نبدأ بالأهم: شو أول موعد عندك الصبح؟"
                    captions.add(Caption("naje", replySample))
                    liveAssistantStream = replySample
                }
                if (st in listOf("listening", "thinking", "speaking", "ptt_pressed")) {
                    updateLiveDraft(status = status)
                }
            }
        }
    } }
    SideEffect { s.onLiveDraftChange = onLiveDraftChange }
    val studioInput = remember(preview, s.captions.size) {
        if (preview && PreviewFlags.sub in listOf("studio", "studio_dual")) {
            L("عمر: أهلاً فيك بحلقة اليوم، عندنا موضوع شيّق.\nسارة: أهلاً، مبسوطة بالحكي معك، خلّينا نبدأ!", "Omar: Welcome to today's episode.\nSara: Glad to be here, let's dive right in!")
        } else {
            s.captions.joinToString("\n") { it.text }
        }
    }
    // DETAILS #191 — captions on by default when system captions are enabled
    val sysCaptions = remember {
        runCatching {
            val cm = ctx.getSystemService(android.content.Context.CAPTIONING_SERVICE) as? android.view.accessibility.CaptioningManager
            cm?.isEnabled == true
        }.getOrDefault(true)
    }
    var showCaptions by remember { mutableStateOf(preview || sysCaptions) }
    SideEffect { s0 = s }
    var started by remember { mutableStateOf(preview && PreviewFlags.sub !in listOf("pick", "dual", "studio", "studio_dual")) }
    val still = LocalStill.current || reducedMotion()
    LaunchedEffect(Unit) { if (!preview) { Caps.load(); GenPricing.load() } }
    DisposableEffect(Unit) { onDispose { VoicePreviewPlayer.release(); s.stop() } }
    val finish = {
        VoicePreviewPlayer.release()
        showVideoMenu = false
        showSettingsSheet = false
        showVoicePicker = false
        s.camera = false
        videoMode = "none"
        s.stop()
        close()
    }
    val startNow = {
        VoicePreviewPlayer.stop()
        started = true
        s.voiceSpeed = voiceSpeed
        s.activationMode = activationMode
        s.audioOutputDevice = audioOutputDevice
        val engineVoice = resolveLiveEngineVoice(voice, selectedStudioVoice)
        val dualCfg = if (voiceMode == "dual") DualSpeakersConfig(speaker1Name, speaker2Name, speaker1Voice, speaker2Voice) else null
        val voicePayload = VoiceChatPayloadState(
            voiceMode = voiceMode,
            voiceTier = voiceTier,
            selectedVoice = engineVoice,
            speaker1Voice = speaker1Voice,
            speaker2Voice = speaker2Voice,
            speaker1Name = speaker1Name,
            speaker2Name = speaker2Name,
            deliveryStyle = deliveryStyle,
        )
        s.start(engineVoice, persona, dualCfg, tier = voiceTier, delivery = deliveryStyle, voicePayload = voicePayload)
    }
    val pushStudioIfLive = {
        if (started) {
            val engineVoice = resolveLiveEngineVoice(voice, selectedStudioVoice)
            s.updateLiveConfig(
                voice = engineVoice,
                payload = VoiceChatPayloadState(
                    voiceMode = voiceMode,
                    voiceTier = voiceTier,
                    selectedVoice = engineVoice,
                    speaker1Voice = speaker1Voice,
                    speaker2Voice = speaker2Voice,
                    speaker1Name = speaker1Name,
                    speaker2Name = speaker2Name,
                    deliveryStyle = deliveryStyle,
                ),
            )
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val finishLive = rememberUpdatedState(finish)
    DisposableEffect(lifecycleOwner, started, preview) {
        val obs = LifecycleEventObserver { _, event ->
            if (liveShouldEndOnBackground(event == Lifecycle.Event.ON_STOP, started, preview)) {
                finishLive.value()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    // G5-028 / G5-040: Live Smart Spell-Check onChange matching NajeLiveCallOverlay.tsx handleInlineInputChange
    val handleInlineInputChange: (TextFieldValue) -> Unit = { next ->
        val valStr = next.text
        val hasBoundary = valStr.isNotEmpty() && (valStr.last().isWhitespace() || valStr.last() in listOf('،', '؟', '!', '.'))
        if (hasBoundary) {
            val trailing = valStr.takeLastWhile { it.isWhitespace() }
            val checked = smartSpellCheckText(valStr.trimEnd(), isCompleteSentence = false)
            val correctedFull = checked.correctedText + trailing
            inlineInput = if (correctedFull != valStr) {
                TextFieldValue(correctedFull, TextRange(correctedFull.length))
            } else {
                next
            }
            s.liveRawTranscript = valStr.trim()
            s.liveTranscript = checked.correctedText
            if (checked.corrections.isNotEmpty()) {
                s.liveCorrections = mergeCorrections(s.liveCorrections, checked.corrections)
            }
            s.updateLiveDraft(
                status = "listening",
                userText = checked.correctedText,
                rawUserText = valStr.trim(),
                corrections = s.liveCorrections,
            )
        } else {
            inlineInput = next
            val previewCheck = smartSpellCheckText(valStr, isCompleteSentence = false)
            if (valStr.isNotBlank()) {
                s.liveRawTranscript = valStr
                s.liveTranscript = previewCheck.correctedText
                if (previewCheck.corrections.isNotEmpty()) {
                    s.liveCorrections = mergeCorrections(s.liveCorrections, previewCheck.corrections)
                }
                s.updateLiveDraft(
                    status = "listening",
                    userText = previewCheck.correctedText,
                    rawUserText = valStr,
                    corrections = s.liveCorrections,
                )
            } else if (!s.isUserSpeakingNow && s.status != "thinking" && s.liveAssistantStream.isBlank()) {
                s.liveRawTranscript = ""
                s.liveTranscript = ""
                s.liveCorrections = emptyList()
                s.clearLiveDraft()
            }
        }
    }
    val handleInlineSubmit = {
        val trimmed = inlineInput.text.trim()
        if (trimmed.isNotEmpty()) {
            val checked = smartSpellCheckText(trimmed, isCompleteSentence = true)
            inlineInput = TextFieldValue("")
            s.sendText(checked.correctedText)
        }
    }
    val handlePttStart = { s.startPtt() }
    val handlePttEnd = { s.endPtt() }
    val activePersonaObj = LivePersonas.firstOrNull { it.id == persona } ?: LivePersonas.first()

    Dialog(
        onDismissRequest = {
            // Back press/gesture closes the topmost sheet first and only ends
            // the call when nothing else is open.
            when {
                showVoicePicker -> showVoicePicker = false
                showSettingsSheet -> showSettingsSheet = false
                showVideoMenu -> showVideoMenu = false
                else -> finish()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val callDialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        val dark = IsDark
        SideEffect {
            callDialogWindow?.let { win ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { win.setBackgroundBlurRadius(if (!dark && (showSettingsSheet || showVideoMenu)) 6 else 0) }
                }
            }
        }
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val small = LocalConfiguration.current.screenHeightDp < 720
        val headerSpoken = remember(studioInput, s.liveTranscript) {
            spokenTextFromVoiceScript(if (s.liveTranscript.isNotBlank()) s.liveTranscript else studioInput)
        }
        val headerBilled = remember(headerSpoken, voiceTier, GenPricing.cfg) {
            calcVoicePointsCost(text = headerSpoken, tier = if (voiceTier == "pro") "pro" else "core")
        }
        val headerWords = remember(headerSpoken) {
            headerSpoken.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        }
        val headerApproxSec = remember(started, s.seconds, headerWords) {
            if (started && s.seconds > 0) s.seconds else maxOf(0, kotlin.math.round((headerWords / 140.0) * 60.0).toInt())
        }
        val headerSummaryText = remember(
            voiceTier,
            voiceMode,
            selectedStudioVoice,
            speaker1Name,
            speaker2Name,
            headerBilled.chars,
            headerBilled.cost,
            headerApproxSec,
            started,
            s.seconds,
            s.points,
        ) {
            if (started) {
                liveCallHeaderSummary(
                    seconds = s.seconds,
                    points = s.points,
                    voiceTier = voiceTier,
                    voiceMode = voiceMode,
                    selectedVoice = selectedStudioVoice,
                    speaker1Name = speaker1Name,
                    speaker2Name = speaker2Name,
                )
            } else {
                formatVoiceStudioSummaryLine(
                    voiceTier = voiceTier,
                    voiceMode = voiceMode,
                    selectedVoice = selectedStudioVoice,
                    speaker1Name = speaker1Name,
                    speaker2Name = speaker2Name,
                    chars = headerBilled.chars,
                    approxSec = headerApproxSec,
                    cost = headerBilled.cost,
                )
            }
        }

        Box(Modifier.fillMaxSize().background(Paper)) {
            // Round 2 call screen: web-style quiet chrome · orb + live HUD card + floating status pill + Grok-style 4-pill dock.
            Column(
                Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    WIconBtn(Icons.Outlined.KeyboardArrowDown, L("تصغير وإنهاء", "Close"), size = 36.dp, glyph = 22.dp, tint = Ink) { finish() }
                    Column(Modifier.weight(1f).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(L("ناجي", "NAJE"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        if (started) {
                            LiveCreditBadge(used = s.points, remaining = s.remaining, low = s.low)
                        } else {
                            // G5-046: Top summary info line (tabular-nums xs zinc-500, tier · mode (with names) · chars · ≈sec · cost.toFixed(2) نقطة)
                            Text(
                                text = headerSummaryText,
                                color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (started) {
                            WIconBtn(
                                Icons.Outlined.ClosedCaption,
                                if (showCaptions) L("إخفاء الكلام المكتوب", "Hide captions") else L("إظهار الكلام المكتوب", "Show captions"),
                                size = 36.dp,
                                glyph = 18.dp,
                                tint = if (showCaptions) Ink else Muted,
                            ) { showCaptions = !showCaptions }
                        }
                        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                            WIconBtn(LuSlidersHorizontal, L("اللوحة الاحترافية للصوت والإخراج", "Voice Studio Settings"), size = 36.dp, glyph = 18.dp, tint = Ink) { showVoiceStudio = true }
                            if (s.low) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(8.dp).clip(CircleShape).background(EndRed).semantics { contentDescription = L("الرصيد قرب يخلص", "Balance almost out") })
                        }
                    }
                }
                s.insufficient?.let { ins -> InsufficientCard(ins, Modifier.padding(vertical = 6.dp)) }
                if ((s.low || s.endedInsufficient) && s.insufficient == null) {
                    LiveLowBalanceNotice(secondsLeft = s.lowSecondsLeft, modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.weight(if (!started) .16f else .45f))
                NajeOrb(
                    if (started) (if (s.muted) "muted" else s.status) else "idle",
                    inLevel = { if (s.muted) 0f else s.inLevel },
                    outLevel = { s.outLevel },
                    size = if (small) (if (started) 168.dp else 108.dp) else if (started) 210.dp else 142.dp,
                )

                if (!started) {
                    Text(
                        text = s.error ?: L("اختار صوت ناجي وشخصيته", "Pick NAJE's voice and persona"),
                        color = if (s.error != null) EndRed else Muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                // Middle region: Pre-call pickers OR Active Live HUD Card + Floating Status Pill
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp),
                    contentAlignment = if (started) Alignment.BottomCenter else Alignment.TopCenter,
                ) {
                    if (started) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // G5-024 / G5-040 / G5-041 / G5-044: Real-Time On-Screen Speech & Smart Spell-Check HUD Card
                            // animate-in fade-in slide-in-from-bottom-2 (8dp) duration-150
                            val hudDur = if (still) 0 else 150
                            val hudSlidePx = with(LocalDensity.current) { 8.dp.roundToPx() }
                            AnimatedVisibility(
                                visible = showCaptions && (s.liveTranscript.isNotBlank() || s.isUserSpeakingNow || s.status == "thinking" || s.liveAssistantStream.isNotBlank()),
                                enter = fadeIn(tween(hudDur, easing = LinearOutSlowInEasing)) +
                                    slideInVertically(tween(hudDur, easing = LinearOutSlowInEasing)) { hudSlidePx },
                                exit = fadeOut(tween(hudDur, easing = LinearOutSlowInEasing)) +
                                    slideOutVertically(tween(hudDur, easing = LinearOutSlowInEasing)) { hudSlidePx },
                            ) {
                                AppearIn(key = "live_hud_card") {
                                    LiveTranscriptHudCard(
                                        status = s.status,
                                        liveTranscript = s.liveTranscript,
                                        liveCorrections = s.liveCorrections,
                                        liveAssistantStream = s.liveAssistantStream,
                                    )
                                }
                            }

                            // G5-025 / G5-032 / G5-039 / G5-041: Floating "تفضل" Status Pill with 5-bar Canvas Equalizer
                            val statusLabel = when {
                                s.error != null -> s.error!!
                                s.status == "connecting" -> L("عم يتّصل…", "Connecting…")
                                s.status == "reconnecting" -> L("الشبكة قطعت، عم يرجع يتّصل…", "Network dropped, reconnecting…")
                                s.status == "ended" -> L("خلصت المكالمة", "Call ended")
                                s.muted || s.status == "muted" -> L("الميكروفون مكتوم", "Mic muted")
                                s.status == "thinking" -> L("يفكر ناجي...", "NAJE is thinking...")
                                s.status == "speaking" -> L("يتحدث ناجي...", "NAJE is speaking...")
                                s.status == "ptt_idle" || (activationMode == "ptt" && !s.isPttPressed) -> L("اضغط مطولاً للكلام", "Hold to speak")
                                s.isUserSpeakingNow -> L("جاري الاستماع والكتابة...", "Listening & transcribing...")
                                else -> L("تفضل", "Go ahead")
                            }
                            val activeEq = s.status == "listening" || s.status == "speaking"
                            val listenPulse = s.status == "listening" && !s.muted && (activationMode != "ptt" || s.isPttPressed)

                            LiveStatusPill(
                                statusLabel = statusLabel,
                                audioLevels = { s.audioLevels },
                                activeAnim = activeEq,
                                isListeningPulse = listenPulse,
                                isError = s.error != null,
                                isPttMode = activationMode == "ptt",
                                isPttPressed = s.isPttPressed,
                                isMicMuted = s.muted,
                                isSpeaking = s.status == "speaking",
                                onPttStart = handlePttStart,
                                onPttEnd = handlePttEnd,
                                onTap = {
                                    when {
                                        s.status == "speaking" -> s.bargeIn()
                                        s.isSpeakingSpeechVAD -> s.completeCurrentSpeechTurn()
                                        s.muted -> s.toggleMute()
                                    }
                                },
                                modifier = Modifier.padding(bottom = 16.dp),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // G5-010: Speaker mode segmented toggle (صوت واحد / صوتان (حوار)) + Studio launcher
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                VoiceSpeakerModeToggle(
                                    voiceMode = voiceMode,
                                    onModeChange = { nextMode ->
                                        // Never enter dual mode before the user confirms it in
                                        // DualSpeakersSetupModal (onConfirmDual sets "dual").
                                        if (nextMode == "dual") showDualSetup = true
                                        else voiceMode = "single"
                                    },
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (dark) Color(0xFF212121) else Color(0xFFF8F8FA))
                                        .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(10.dp))
                                        .clickable { showVoiceStudio = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = L("اللوحة الاحترافية للصوت والإخراج", "Voice Studio Settings")
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(LuSlidersHorizontal, null, Modifier.size(13.dp), tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46))
                                    Text(
                                        text = L("الإعدادات", "Studio"),
                                        color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            // G5-022: Exact NAJE_LIVE_VOICES (Ara, Sol, Nour, Rami, Zaid) OR Dual speakers summary card
                            if (voiceMode == "single") {
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LiveVoices.forEach { opt ->
                                        VoiceCard(
                                            name = opt.label,
                                            voiceId = "",
                                            subtitle = opt.desc,
                                            isSelected = voice == opt.id,
                                            isPlaying = VoicePreviewPlayer.playing == opt.id,
                                            onSelect = {
                                                voice = opt.id
                                                selectedStudioVoice = opt.engineVoice
                                                Prefs.setLiveVoice(ctx, opt.id)
                                            },
                                            onTogglePlay = { VoicePreviewPlayer.toggle(ctx, opt.id, preview) },
                                            modifier = Modifier.width(220.dp),
                                        )
                                    }
                                }
                            } else {
                                val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
                                val cardBg = if (dark) Color(0xFF212121) else Color(0xFFF8F8FA)
                                val spk1VoiceAr = VOICES.firstOrNull { it.id.equals(speaker1Voice, ignoreCase = true) }?.ar ?: speaker1Voice
                                val spk2VoiceAr = VOICES.firstOrNull { it.id.equals(speaker2Voice, ignoreCase = true) }?.ar ?: speaker2Voice
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cardBg)
                                        .border(1.dp, borderZinc, RoundedCornerShape(12.dp))
                                        .clickable { showDualSetup = true }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "$speaker1Name ($spk1VoiceAr)  ↔  $speaker2Name ($spk2VoiceAr)",
                                            color = if (dark) Color.White else Color(0xFF18181B),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = L("اضغط لتعديل المتحدثين والأصوات", "Tap to edit speakers and voices"),
                                            color = Color(0xFF71717A),
                                            fontSize = 11.sp,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (dark) Color(0xFF09090B) else Color.White)
                                            .border(1.dp, borderZinc, RoundedCornerShape(8.dp))
                                            .clickable {
                                                val prevN = speaker1Name; val prevV = speaker1Voice
                                                speaker1Name = speaker2Name; speaker2Name = prevN
                                                speaker1Voice = speaker2Voice; speaker2Voice = prevV
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(LuArrowLeftRight, null, Modifier.size(12.dp), tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46))
                                        Text(
                                            text = L("تبديل الأدوار", "Swap"),
                                            color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }

                            // G5-009: Core / Pro voice engine tier cards
                            VoiceEngineTierCards(
                                voiceTier = voiceTier,
                                onSelectTier = { voiceTier = it },
                            )

                            // G5-021 / G5-031: Persona Horizontal Carousel with exact web titles & custom SVG icons
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = L("الشخصية", "Persona"),
                                    color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                                )
                                LivePersonaCarousel(
                                    selectedPersona = persona,
                                    onSelect = { nextId ->
                                        persona = nextId
                                        Prefs.setLivePersona(ctx, nextId)
                                    },
                                    onTintedSurface = false,
                                )
                            }
                        }
                    }
                }

                if (!granted && asked) Text(L("المكالمة بدها إذن المايك. فعّله من الإعدادات.", "Calls need microphone access. Turn it on in Settings."), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))

                if (!started) {
                    Box(Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(W.ink).clickable { if (!granted) perm.launch(Manifest.permission.RECORD_AUDIO) else startNow() }, contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Icon(NajeCallWave, null, Modifier.size(18.dp), tint = W.inverse); Spacer(Modifier.width(8.dp))
                            Text(if (granted) L("ابدأ المكالمة", "Start call") else L("اسمح بالمايك وابدأ", "Allow mic and start"), color = W.inverse, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) } }
                    Text(L("ناجي بيستخدم المايك وقت المكالمة بس، وما بنخزّن صوتك.", "NAJE uses the mic only during the call. Your voice isn't stored."), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp, bottom = 40.dp))
                } else {
                    // G5-026 + G5-028 + G5-056: Exact 4-pill control dock + End-Call & Inline Composer bottom row
                    LiveControlDock(
                        videoMode = videoMode,
                        isSpeakerMuted = s.speakerMuted,
                        isMicMuted = s.muted,
                        isPttMode = activationMode == "ptt",
                        isPttPressed = s.isPttPressed,
                        callStatus = s.status,
                        audioLevels = { s.audioLevels },
                        activePersona = activePersonaObj,
                        inlineInput = inlineInput,
                        onInlineInputChange = handleInlineInputChange,
                        onInlineSubmit = handleInlineSubmit,
                        onToggleVideoMenu = { showVideoMenu = !showVideoMenu },
                        onOpenAttachmentMenu = onOpenAttachmentMenu,
                        onToggleSpeaker = { s.toggleSpeakerMute() },
                        onToggleMic = { s.toggleMute() },
                        onPttStart = handlePttStart,
                        onPttEnd = handlePttEnd,
                        onOpenSettings = {
                            showVideoMenu = false
                            showSettingsSheet = true
                        },
                        onEndCall = finish,
                    )
                }
            }

            // G5-023 / G5-038: Fixed physical top-left PiP Preview (only active when videoMode != "none")
            if (started && videoMode != "none") {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(40f)
                            .systemBarsPadding()
                            .padding(top = 64.dp, start = 16.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        LiveCameraTile(
                            onFrame = { if (videoMode != "none") s.sendImage(it) },
                            modifier = Modifier
                                .width(if (screenWidthDp >= 600) 176.dp else 144.dp)
                                .aspectRatio(3f / 4f),
                            preview = preview,
                            facingFront = cameraFacingFront,
                            videoMode = videoMode,
                            onClose = {
                                s.camera = false
                                videoMode = "none"
                            },
                            onFlip = {
                                cameraFacingFront = !cameraFacingFront
                            },
                        )
                    }
                }
            }

            // G5-026: Video / Screen Share menu popup
            if (started) {
                LiveVideoMenuOverlay(
                    visible = showVideoMenu,
                    videoMode = videoMode,
                    onDismiss = { showVideoMenu = false },
                    onSelectCamera = {
                        showVideoMenu = false
                        if (camOk) {
                            s.camera = true
                            videoMode = "camera"
                        } else {
                            camPerm.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onSelectScreen = null,
                    onStopVideo = {
                        showVideoMenu = false
                        s.camera = false
                        videoMode = "none"
                    },
                )
            }

            // G5-029 / G5-030 / G5-031 / G5-050: In-Call Voice Settings Bottom Sheet ("إعدادات الصوت")
            LiveVoiceSettingsSheet(
                visible = showSettingsSheet,
                showVoicePicker = showVoicePicker,
                onToggleVoicePicker = { showVoicePicker = !showVoicePicker },
                selectedVoiceId = voice,
                onSelectVoice = { opt ->
                    voice = opt.id
                    selectedStudioVoice = opt.engineVoice
                    Prefs.setLiveVoice(ctx, opt.id)
                    showVoicePicker = false
                    if (started) s.updateLiveConfig(voice = opt.id)
                },
                selectedPersona = persona,
                onSelectPersona = { nextId ->
                    persona = nextId
                    Prefs.setLivePersona(ctx, nextId)
                    if (started) s.updateLiveConfig(persona = nextId)
                },
                activationMode = activationMode,
                onSelectActivationMode = { nextMode ->
                    activationMode = nextMode
                    Prefs.setLiveActivation(ctx, nextMode)
                    s.setActivationMode(nextMode)
                },
                voiceSpeed = voiceSpeed,
                onSpeedChange = { nextSpeed ->
                    voiceSpeed = nextSpeed
                    Prefs.setLiveSpeed(ctx, nextSpeed)
                    s.setPlaybackSpeed(nextSpeed)
                },
                audioOutputDevice = audioOutputDevice,
                onToggleAudioOutputDevice = {
                    val nextDev = if (audioOutputDevice == "speaker") "earpiece" else "speaker"
                    audioOutputDevice = nextDev
                    Prefs.setLiveOutputDevice(ctx, nextDev)
                    s.setOutputDevice(nextDev)
                },
                onDismiss = {
                    showSettingsSheet = false
                    showVoicePicker = false
                },
            )
        }
    }
    DualSpeakersSetupModal(
        isOpen = showDualSetup,
        onClose = { showDualSetup = false },
        voiceMode = voiceMode,
        speaker1Name = speaker1Name,
        speaker2Name = speaker2Name,
        speaker1Voice = speaker1Voice,
        speaker2Voice = speaker2Voice,
        playingVoiceSample = VoicePreviewPlayer.playing,
        playVoicePreview = { v -> VoicePreviewPlayer.toggle(ctx, v, preview) },
        onConfirmDual = { cfg ->
            voiceMode = "dual"
            speaker1Name = cfg.name1
            speaker2Name = cfg.name2
            speaker1Voice = cfg.voice1
            speaker2Voice = cfg.voice2
            pushStudioIfLive()
        },
        onSwitchToSingle = { voiceMode = "single"; pushStudioIfLive() },
        preview = preview,
    )
    if (showVoiceStudio) {
        VoiceStudioSettingsDialog(
            voiceMode = voiceMode,
            setVoiceMode = { voiceMode = it; pushStudioIfLive() },
            voiceTier = voiceTier,
            setVoiceTier = { voiceTier = it; pushStudioIfLive() },
            selectedVoice = selectedStudioVoice,
            setSelectedVoice = { next ->
                selectedStudioVoice = next
                LiveVoices.firstOrNull { it.engineVoice.equals(next, ignoreCase = true) }?.let {
                    voice = it.id
                    Prefs.setLiveVoice(ctx, it.id)
                }
                pushStudioIfLive()
            },
            speaker1Name = speaker1Name,
            setSpeaker1Name = { speaker1Name = it; pushStudioIfLive() },
            speaker1Voice = speaker1Voice,
            setSpeaker1Voice = { speaker1Voice = it; pushStudioIfLive() },
            speaker2Name = speaker2Name,
            setSpeaker2Name = { speaker2Name = it; pushStudioIfLive() },
            speaker2Voice = speaker2Voice,
            setSpeaker2Voice = { speaker2Voice = it; pushStudioIfLive() },
            deliveryStyle = deliveryStyle,
            setDeliveryStyle = { deliveryStyle = it; pushStudioIfLive() },
            playingVoiceSample = VoicePreviewPlayer.playing,
            playVoicePreview = { v -> VoicePreviewPlayer.toggle(ctx, v, preview) },
            input = studioInput,
            onBackToChat = { showVoiceStudio = false },
            preview = preview,
        )
    }
    LaunchedEffect(granted, asked) { if (granted && asked && !started && !preview) startNow() }
}

/**
 * Play/Square voice sample preview toggle button (VoiceChatPanel.tsx DualSpeakersSetupModal lines 228-240).
 * Default: 36dp (w-9 h-9), rounded-lg (8dp), 14dp icon (w-3.5 h-3.5), active dark/light zinc-900 swap.
 */
@Composable
fun VoicePreviewButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 14.dp,
    invertedOnSelected: Boolean = false,
    subtleSurface: Boolean = false,
    cardPlayVariant: Boolean = false,
    contentDesc: String? = null,
) {
    val dark = IsDark
    val bg = when {
        isPlaying && invertedOnSelected -> if (dark) Color(0xFF18181B) else Color.White.copy(alpha = 0.20f)
        isPlaying -> if (dark) Color.White else Color(0xFF18181B)
        invertedOnSelected -> Color.Transparent
        cardPlayVariant -> Color.Transparent
        subtleSurface -> if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA)
        else -> if (dark) Color(0xFF09090B) else Color.White
    }
    val borderColor = when {
        isPlaying && invertedOnSelected -> if (dark) Color(0xFF18181B) else Color.White.copy(alpha = 0.40f)
        isPlaying -> if (dark) Color.White else Color(0xFF18181B)
        invertedOnSelected -> if (dark) Color(0xFFD4D4D8) else Color.White.copy(alpha = 0.25f)
        else -> if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    }
    val tint = when {
        isPlaying && invertedOnSelected -> Color.White
        isPlaying -> if (dark) Color(0xFF18181B) else Color.White
        invertedOnSelected -> if (dark) Color(0xFF18181B) else Color.White
        cardPlayVariant -> if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B)
        else -> if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = contentDesc ?: L("معاينة الصوت", "Preview voice")
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) LuSquare else LuPlay,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = tint,
        )
    }
}

/**
 * Single voice card (1:1 port of VoiceChatPanel.tsx lines 829-872, G5-016).
 * p-3 (12dp) rounded-xl (12dp) border, selected = bg-zinc-900 dark:bg-white text-white/zinc-900 shadow-xs,
 * bold name + mono id + Check (stroke 2.8), gender · tone 10.5sp, w-8 h-8 (32dp) Play/Square toggle.
 */
@Composable
fun VoiceCard(
    name: String,
    voiceId: String,
    subtitle: String,
    isSelected: Boolean,
    isPlaying: Boolean,
    onSelect: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val cardShape = RoundedCornerShape(12.dp)
    val primaryBg = if (dark) Color.White else Color(0xFF18181B)
    val primaryFg = if (dark) Color(0xFF18181B) else Color.White
    val unselectedBg = if (dark) Color(0xFF09090B) else Color.White
    val unselectedBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val unselectedFg = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val mutedColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)

    val cardBg = if (isSelected) primaryBg else unselectedBg
    val cardBorder = if (isSelected) primaryBg else unselectedBorder
    val cardFg = if (isSelected) primaryFg else unselectedFg

    Row(
        modifier = modifier
            .then(
                if (isSelected) Modifier.shadow(
                    elevation = 1.dp,
                    shape = cardShape,
                    ambientColor = Color.Black.copy(alpha = 0.06f),
                    spotColor = Color.Black.copy(alpha = 0.10f),
                ) else Modifier
            )
            .clip(cardShape)
            .background(cardBg)
            .border(1.dp, cardBorder, cardShape)
            .clickable(onClick = onSelect)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = name,
                    color = cardFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (voiceId.isNotBlank()) {
                    Text(
                        text = voiceId,
                        color = if (isSelected) cardFg.copy(alpha = 0.70f) else Color(0xFFA1A1AA),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
                if (isSelected) {
                    Icon(LuCheckBold, null, Modifier.size(14.dp), tint = cardFg)
                }
            }
            Text(
                text = subtitle,
                color = if (isSelected) cardFg.copy(alpha = 0.80f) else mutedColor,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        VoicePreviewButton(
            isPlaying = isPlaying,
            onClick = onTogglePlay,
            size = 32.dp,
            iconSize = 14.dp,
            invertedOnSelected = isSelected,
            cardPlayVariant = true,
            contentDesc = L("معاينة صوت $name", "Preview $voiceId voice"),
        )
    }
}

/**
 * Full-screen centered modal for Two-Speaker Dual Dialogue Setup.
 * 1:1 port of VoiceChatPanel.tsx:DualSpeakersSetupModal (G5-001 through G5-005).
 */
@Composable
fun DualSpeakersSetupModal(
    isOpen: Boolean,
    onClose: () -> Unit,
    voiceMode: String,
    speaker1Name: String,
    speaker2Name: String,
    speaker1Voice: String,
    speaker2Voice: String,
    playingVoiceSample: String?,
    playVoicePreview: (String) -> Unit,
    onConfirmDual: (DualSpeakersConfig) -> Unit,
    onSwitchToSingle: () -> Unit,
    preview: Boolean = false,
) {
    val visibleState = remember { MutableTransitionState(isOpen) }
    LaunchedEffect(isOpen) { visibleState.targetState = isOpen }
    if (!visibleState.currentState && !visibleState.targetState) return

    var name1 by remember { mutableStateOf(speaker1Name.ifBlank { L("عمر", "Omar") }) }
    var name2 by remember { mutableStateOf(speaker2Name.ifBlank { L("سارة", "Sara") }) }
    var v1 by remember { mutableStateOf(speaker1Voice.ifBlank { "Puck" }) }
    var v2 by remember { mutableStateOf(speaker2Voice.ifBlank { "Kore" }) }

    LaunchedEffect(isOpen, speaker1Name, speaker2Name, speaker1Voice, speaker2Voice) {
        if (isOpen) {
            name1 = speaker1Name.ifBlank { L("عمر", "Omar") }
            name2 = speaker2Name.ifBlank { L("سارة", "Sara") }
            v1 = speaker1Voice.ifBlank { "Puck" }
            v2 = speaker2Voice.ifBlank { "Kore" }
        }
    }

    val clean1 = name1.trim().ifEmpty { L("عمر", "Omar") }
    val clean2 = name2.trim().ifEmpty { L("سارة", "Sara") }
    val handleSwap = {
        val prevN1 = name1; val prevV1 = v1
        name1 = name2; name2 = prevN1
        v1 = v2; v2 = prevV1
    }

    val dark = IsDark
    val calm = reducedMotion()
    val dur = if (calm || preview) 0 else 160
    val isWide = LocalConfiguration.current.screenWidthDp >= 600
    val density = LocalDensity.current
    val slideOffsetPx = with(density) { 10.dp.roundToPx() }
    val cardRadius = if (isWide) 24.dp else 16.dp
    val cardShape = RoundedCornerShape(cardRadius)

    val modalBg = if (dark) Color(0xFF212121) else Color.White
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val headerBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7).copy(alpha = 0.80f)
    val iconTileBg = if (dark) Color.White else Color(0xFF18181B)
    val iconTileTint = if (dark) Color(0xFF18181B) else Color.White
    val titleColor = if (dark) Color.White else Color(0xFF18181B)
    val subColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { win ->
                win.setDimAmount(0f)
                if (!dark && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { win.setBackgroundBlurRadius(8) }
                }
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentAlignment = Alignment.Center,
            ) {
                // Backdrop: bg-black/50 + backdrop-blur-xs (opacity 0 -> 1)
                AnimatedVisibility(
                    visibleState = visibleState,
                    enter = fadeIn(tween(dur, easing = LinearOutSlowInEasing)),
                    exit = fadeOut(tween(dur, easing = LinearOutSlowInEasing)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.50f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onClose,
                            )
                    )
                }

                // Centered modal panel: scale 0.96 -> 1, y: 10dp -> 0, opacity 0 -> 1, 160ms easeOut
                AnimatedVisibility(
                    visibleState = visibleState,
                    enter = fadeIn(tween(dur, easing = LinearOutSlowInEasing)) +
                        scaleIn(tween(dur, easing = LinearOutSlowInEasing), initialScale = 0.96f) +
                        slideInVertically(tween(dur, easing = LinearOutSlowInEasing)) { slideOffsetPx },
                    exit = fadeOut(tween(dur, easing = LinearOutSlowInEasing)) +
                        scaleOut(tween(dur, easing = LinearOutSlowInEasing), targetScale = 0.96f) +
                        slideOutVertically(tween(dur, easing = LinearOutSlowInEasing)) { slideOffsetPx },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (isWide) 16.dp else 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 512.dp)
                                .shadow(
                                    elevation = 24.dp,
                                    shape = cardShape,
                                    ambientColor = Color.Black.copy(alpha = 0.25f),
                                    spotColor = Color.Black.copy(alpha = 0.35f),
                                )
                                .clip(cardShape)
                                .background(modalBg)
                                .border(1.dp, borderZinc, cardShape)
                                .verticalScroll(rememberScrollState())
                                .padding(if (isWide) 24.dp else 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // G5-002: Header (Users icon in w-9 h-9 rounded-xl + bold title + subtext + close X)
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(iconTileBg),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = LuUsers,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = iconTileTint,
                                            )
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = L("إعداد الحوار الثنائي بين شخصين", "Two-Speaker Dialogue Setup"),
                                                color = titleColor,
                                                fontSize = if (isWide) 16.sp else 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                lineHeight = if (isWide) 22.sp else 20.sp,
                                            )
                                            Text(
                                                text = L(
                                                    "اكتب اسمي المتحاورين — والمحرّر بيبدّل الاسم تلقائياً مع كل سطر جديد لما تضغط Enter",
                                                    "Enter both speakers' names — the editor automatically alternates speakers on each new line when pressing Enter"
                                                ),
                                                color = subColor,
                                                fontSize = if (isWide) 12.sp else 11.sp,
                                                lineHeight = 16.sp,
                                                modifier = Modifier.padding(top = 2.dp),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onClose)
                                            .semantics {
                                                role = Role.Button
                                                contentDescription = L("إغلاق", "Close")
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(LuX, null, Modifier.size(16.dp), tint = Color(0xFFA1A1AA))
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = headerBorder)
                            }

                            // G5-003 & G5-004: Two Speaker Cards (grid-cols-1 sm:grid-cols-2 gap-3)
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    DualSpeakerCard(
                                        label = L("المتحدث الأول", "First speaker"),
                                        indexLabel = "01",
                                        name = name1,
                                        onNameChange = { name1 = it },
                                        placeholder = L("مثال: عمر", "e.g. Omar"),
                                        voiceId = v1,
                                        onVoiceChange = { v1 = it },
                                        playingVoiceSample = playingVoiceSample,
                                        playVoicePreview = playVoicePreview,
                                        isWide = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    DualSpeakerCard(
                                        label = L("المتحدث الثاني", "Second speaker"),
                                        indexLabel = "02",
                                        name = name2,
                                        onNameChange = { name2 = it },
                                        placeholder = L("مثال: سارة", "e.g. Sara"),
                                        voiceId = v2,
                                        onVoiceChange = { v2 = it },
                                        playingVoiceSample = playingVoiceSample,
                                        playVoicePreview = playVoicePreview,
                                        isWide = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    DualSpeakerCard(
                                        label = L("المتحدث الأول", "First speaker"),
                                        indexLabel = "01",
                                        name = name1,
                                        onNameChange = { name1 = it },
                                        placeholder = L("مثال: عمر", "e.g. Omar"),
                                        voiceId = v1,
                                        onVoiceChange = { v1 = it },
                                        playingVoiceSample = playingVoiceSample,
                                        playVoicePreview = playVoicePreview,
                                        isWide = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    DualSpeakerCard(
                                        label = L("المتحدث الثاني", "Second speaker"),
                                        indexLabel = "02",
                                        name = name2,
                                        onNameChange = { name2 = it },
                                        placeholder = L("مثال: سارة", "e.g. Sara"),
                                        voiceId = v2,
                                        onVoiceChange = { v2 = it },
                                        playingVoiceSample = playingVoiceSample,
                                        playVoicePreview = playVoicePreview,
                                        isWide = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            // G5-005: Live Preview of Auto-Alternating Behavior + Swap Roles Button
                            val previewBg = if (dark) Color(0xFF18181B).copy(alpha = 0.40f) else Color(0xFFFAFAFA).copy(alpha = 0.70f)
                            val previewBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7).copy(alpha = 0.80f)
                            val swapColor = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
                            val monoColor = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
                            val enterHintColor = Color(0xFFA1A1AA)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(previewBg)
                                    .border(1.dp, previewBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = L("معاينة التبديل التلقائي أثناء الكتابة:", "Auto-alternating preview while typing:"),
                                        color = subColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    // G5-006: Inline swap roles button (ArrowLeftRight + "تبديل الأدوار", zinc-700/300 -> zinc-950/white)
                                    val swapInteraction = remember { MutableInteractionSource() }
                                    val swapPressed by swapInteraction.collectIsPressedAsState()
                                    val activeSwapColor = if (swapPressed) {
                                        if (dark) Color.White else Color(0xFF09090B)
                                    } else {
                                        swapColor
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(
                                                interactionSource = swapInteraction,
                                                indication = null,
                                                onClick = handleSwap,
                                            )
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                            .semantics {
                                                role = Role.Button
                                                contentDescription = L("تبديل الأدوار", "Swap roles")
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(LuArrowLeftRight, null, Modifier.size(12.dp), tint = activeSwapColor)
                                        Text(
                                            text = L("تبديل الأدوار", "Swap roles"),
                                            color = activeSwapColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$clean1:") }
                                            append(" ")
                                            append(L("أهلاً فيك بحلقة اليوم… ", "Welcome to today's episode… "))
                                            withStyle(SpanStyle(color = enterHintColor)) { append("(Enter ↵)") }
                                        },
                                        color = monoColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 18.sp,
                                    )
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$clean2:") }
                                            append(" ")
                                            append(L("أهلاً، مبسوط بالحكي معك… ", "Hi, glad to talk with you… "))
                                            withStyle(SpanStyle(color = enterHintColor)) { append("(Enter ↵)") }
                                        },
                                        color = monoColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 18.sp,
                                    )
                                }
                            }

                            // G5-007: Footer Actions (flex-wrap justify-between gap-2 pt-1, conditional left button, primary active:scale-97 + shadow-xs)
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (voiceMode == "dual") {
                                    val stopInteraction = remember { MutableInteractionSource() }
                                    val stopPressed by stopInteraction.collectIsPressedAsState()
                                    val stopBg = if (stopPressed) {
                                        if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)
                                    } else {
                                        Color.Transparent
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(stopBg)
                                            .border(1.dp, borderZinc, RoundedCornerShape(12.dp))
                                            .clickable(
                                                interactionSource = stopInteraction,
                                                indication = null,
                                            ) {
                                                onSwitchToSingle()
                                                onClose()
                                            }
                                            .padding(horizontal = 14.dp)
                                            .semantics { role = Role.Button },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = L("إيقاف الحوار (صوت واحد)", "Stop dialogue (one voice)"),
                                            color = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                } else {
                                    val cancelInteraction = remember { MutableInteractionSource() }
                                    val cancelPressed by cancelInteraction.collectIsPressedAsState()
                                    val cancelTextColor = if (cancelPressed) {
                                        if (dark) Color.White else Color(0xFF18181B)
                                    } else {
                                        Color(0xFF71717A)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(
                                                interactionSource = cancelInteraction,
                                                indication = null,
                                                onClick = onClose,
                                            )
                                            .padding(horizontal = 14.dp)
                                            .semantics { role = Role.Button },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = L("إلغاء", "Cancel"),
                                            color = cancelTextColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                val primaryShape = RoundedCornerShape(12.dp)
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .pressScale(0.97f)
                                        .shadow(
                                            elevation = 1.dp,
                                            shape = primaryShape,
                                            ambientColor = Color.Black.copy(alpha = 0.06f),
                                            spotColor = Color.Black.copy(alpha = 0.10f),
                                        )
                                        .clip(primaryShape)
                                        .background(iconTileBg)
                                        .clickable {
                                            onConfirmDual(DualSpeakersConfig(clean1, clean2, v1, v2))
                                            onClose()
                                        }
                                        .padding(horizontal = 20.dp)
                                        .semantics { role = Role.Button },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (voiceMode == "dual") L("حفظ وتحديث الأسماء", "Save & update names") else L("تفعيل الحوار الثنائي", "Enable dual dialogue"),
                                        color = iconTileTint,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Single speaker configuration card inside DualSpeakersSetupModal (G5-003 & G5-004). */
@Composable
private fun DualSpeakerCard(
    label: String,
    indexLabel: String,
    name: String,
    onNameChange: (String) -> Unit,
    placeholder: String,
    voiceId: String,
    onVoiceChange: (String) -> Unit,
    playingVoiceSample: String?,
    playVoicePreview: (String) -> Unit,
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val cardBg = if (dark) Color(0xFF18181B).copy(alpha = 0.70f) else Color(0xFFF8F8FA)
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val inputBg = if (dark) Color(0xFF09090B) else Color.White
    val focusBorder = if (dark) Color(0xFFD4D4D8) else Color(0xFF18181B)
    val labelColor = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
    val inputTextColor = if (dark) Color.White else Color(0xFF18181B)
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, borderZinc, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                indexLabel,
                color = Color(0xFF71717A),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(inputBg)
                .border(1.dp, if (focused) focusBorder else borderZinc, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = name,
                onValueChange = { onNameChange(it.take(32)) },
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                singleLine = true,
                textStyle = TextStyle(
                    color = inputTextColor,
                    fontSize = if (isWide) 14.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = Cairo,
                ),
                cursorBrush = SolidColor(inputTextColor),
                decorationBox = { inner ->
                    if (name.isEmpty()) {
                        Text(
                            placeholder,
                            color = Color(0xFFA1A1AA),
                            fontSize = if (isWide) 14.sp else 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    inner()
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NajeVoiceSelect(
                value = voiceId,
                onChange = onVoiceChange,
                modifier = Modifier.weight(1f),
            )
            VoicePreviewButton(
                isPlaying = playingVoiceSample == voiceId,
                onClick = { playVoicePreview(voiceId) },
            )
        }
    }
}

/** Voice dropdown selector matching NajeSelect.tsx styling for the 30 studio voices in Catalog.kt. */
@Composable
private fun NajeVoiceSelect(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    var expanded by remember { mutableStateOf(false) }
    val voices = VOICES
    val formatVoice: (Voice) -> String = { v ->
        val gender = if (v.gender == "male") L("رجالي", "Male") else L("نسائي", "Female")
        "${v.ar} ($gender) · ${v.tone}"
    }
    val selected = voices.firstOrNull { it.id.equals(value, ignoreCase = true) }
    val displayText = selected?.let(formatVoice) ?: value
    val fieldBg = if (dark) Color(0xFF09090B) else Color.White
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val textColor = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
    val menuBg = if (dark) Color(0xFF212121) else Color.White

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(fieldBg)
                .border(1.dp, borderZinc, RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = displayText,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(LuChevronDown, null, Modifier.size(14.dp), tint = Color(0xFF71717A))
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .heightIn(max = 280.dp)
                .widthIn(min = 200.dp, max = 300.dp)
                .background(menuBg),
        ) {
            voices.forEach { v ->
                val isSelected = v.id.equals(value, ignoreCase = true)
                val rowBg = if (isSelected) (if (dark) Color.White else Color(0xFF18181B)) else Color.Transparent
                val rowFg = if (isSelected) (if (dark) Color(0xFF18181B) else Color.White) else textColor
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(rowBg)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = formatVoice(v),
                                color = rowFg,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(LuCheck, null, Modifier.size(14.dp), tint = rowFg)
                            }
                        }
                    },
                    onClick = {
                        onChange(v.id)
                        expanded = false
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

private fun formatPerChar(v: Double): String {
    val s = String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
    return if (s.isEmpty()) "0" else s
}

/** Resolve Arabic display name for a voice ID or live voice ID. */
fun resolveVoiceDisplayName(selectedVoice: String): String {
    val engineId = LiveVoices.firstOrNull { it.id.equals(selectedVoice, ignoreCase = true) }?.engineVoice ?: selectedVoice
    return VOICES.firstOrNull { it.id.equals(engineId, ignoreCase = true) }?.ar
        ?: VOICES.firstOrNull { it.id.equals(selectedVoice, ignoreCase = true) }?.ar
        ?: selectedVoice
}

/**
 * G5-046: Build the exact VoiceStudioSettingsScreen top summary line segments and combined string:
 * `{tier} · {mode (with names)} · {chars} حرف · ≈ {approxSec} ثانية · التكلفة التقديرية: {cost.toFixed(2)} نقطة`
 */
fun voiceStudioSummarySegments(
    voiceTier: String,
    voiceMode: String,
    selectedVoice: String,
    speaker1Name: String,
    speaker2Name: String,
    chars: Int,
    approxSec: Int,
    cost: Double,
): List<String> {
    val tierText = if (voiceTier == "pro") "Naje Voice Pro" else "Naje Voice Core"
    val selectedVoiceAr = resolveVoiceDisplayName(selectedVoice)
    val modeText = if (voiceMode == "dual") {
        L(
            "حوار ثنائي (${speaker1Name.ifBlank { "عمر" }} / ${speaker2Name.ifBlank { "سارة" }})",
            "Dual dialogue (${speaker1Name.ifBlank { "Omar" }} / ${speaker2Name.ifBlank { "Sara" }})"
        )
    } else {
        L("صوت فردي ($selectedVoiceAr)", "Single voice ($selectedVoiceAr)")
    }
    val charsText = "$chars ${L("حرف", "chars")}"
    val costFormatted = String.format(Locale.US, "%.2f", cost)
    val costText = L("التكلفة التقديرية: $costFormatted نقطة", "Est. cost: $costFormatted pts")
    return buildList {
        add(tierText)
        add(modeText)
        add(charsText)
        if (approxSec > 0) {
            add("≈ $approxSec ${L("ثانية", "sec")}")
        }
        add(costText)
    }
}

/**
 * Active-call header line: duration · tier · mode · actually-consumed points.
 * While a call runs, billing is the metered live-call usage — never the
 * per-character studio estimate for the last typed sentence.
 */
fun liveCallHeaderSummary(
    seconds: Int,
    points: Double,
    voiceTier: String,
    voiceMode: String,
    selectedVoice: String,
    speaker1Name: String,
    speaker2Name: String,
): String {
    val dur = "%d:%02d".format(Locale.US, seconds / 60, seconds % 60)
    val tierText = if (voiceTier == "pro") "Naje Voice Pro" else "Naje Voice Core"
    val modeText = if (voiceMode == "dual") {
        L(
            "حوار ثنائي (${speaker1Name.ifBlank { "عمر" }} / ${speaker2Name.ifBlank { "سارة" }})",
            "Dual dialogue (${speaker1Name.ifBlank { "Omar" }} / ${speaker2Name.ifBlank { "Sara" }})",
        )
    } else {
        L("صوت فردي (${resolveVoiceDisplayName(selectedVoice)})", "Single voice (${resolveVoiceDisplayName(selectedVoice)})")
    }
    val used = L("المستهلك", "Used")
    val pts = String.format(Locale.US, "%.2f", points)
    return "$dur · $tierText · $modeText · $used: $pts ${L("نقطة", "pts")}"
}

fun formatVoiceStudioSummaryLine(
    voiceTier: String,
    voiceMode: String,
    selectedVoice: String,
    speaker1Name: String,
    speaker2Name: String,
    chars: Int,
    approxSec: Int,
    cost: Double,
): String = voiceStudioSummarySegments(
    voiceTier = voiceTier,
    voiceMode = voiceMode,
    selectedVoice = selectedVoice,
    speaker1Name = speaker1Name,
    speaker2Name = speaker2Name,
    chars = chars,
    approxSec = approxSec,
    cost = cost,
).joinToString(" · ")

/**
 * G5-046: Top summary info bar for VoiceStudioSettingsScreen (VoiceChatPanel.tsx lines 454-468).
 * tabular-nums, text-xs (12.sp), text-zinc-500 dark:text-zinc-400, gap-2 (8.dp),
 * `tier · mode (with names) · chars · ≈sec · التكلفة التقديرية: cost.toFixed(2) نقطة`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStudioSummaryLine(
    voiceTier: String,
    voiceMode: String,
    selectedVoice: String,
    speaker1Name: String,
    speaker2Name: String,
    chars: Int,
    approxSec: Int,
    cost: Double,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val mutedColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val tabularStyle = TextStyle(
        color = mutedColor,
        fontSize = 12.sp,
        fontFeatureSettings = "tnum",
    )
    val segments = remember(voiceTier, voiceMode, selectedVoice, speaker1Name, speaker2Name, chars, approxSec, cost) {
        voiceStudioSummarySegments(
            voiceTier = voiceTier,
            voiceMode = voiceMode,
            selectedVoice = selectedVoice,
            speaker1Name = speaker1Name,
            speaker2Name = speaker2Name,
            chars = chars,
            approxSec = approxSec,
            cost = cost,
        )
    }
    val combinedSummary = remember(segments) { segments.joinToString(" · ") }

    FlowRow(
        modifier = modifier.semantics { contentDescription = combinedSummary },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEachIndexed { index, segment ->
            if (index > 0) {
                Text(text = "·", color = mutedColor, fontSize = 12.sp, style = tabularStyle)
            }
            Text(text = segment, color = mutedColor, fontSize = 12.sp, style = tabularStyle)
        }
    }
}

/**
 * G5-047: Back to Chat button for Voice Studio screen (VoiceChatPanel.tsx lines 471-478).
 * h-9 (36.dp) px-4 (16.dp) rounded-xl (12.dp) bg-zinc-900 dark:bg-white text-white dark:text-zinc-900
 * text-xs (12.sp) font-bold inline-flex items-center gap-2 (8.dp): MessageSquare (w-3.5 h-3.5 = 14.dp) + "العودة إلى الدردشة".
 */
@Composable
fun VoiceStudioBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val primaryBg = if (dark) Color.White else Color(0xFF18181B)
    val primaryFg = if (dark) Color(0xFF18181B) else Color.White
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(36.dp)
            .pressScale(0.97f)
            .clip(shape)
            .background(primaryBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .semantics {
                role = Role.Button
                contentDescription = L("العودة إلى الدردشة", "Back to chat")
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(LuMessageSquare, null, Modifier.size(14.dp), tint = primaryFg)
        Text(
            text = L("العودة إلى الدردشة", "Back to chat"),
            color = primaryFg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Full-screen Dialog wrapper for VoiceStudioSettingsScreen (G5-008 / G5-044).
 * Applies 0.16s easeOut scale(0.96) + opacity entrance, backdrop-blur, and shadow-2xl.
 */
@Composable
fun VoiceStudioSettingsDialog(
    voiceMode: String,
    setVoiceMode: (String) -> Unit,
    voiceTier: String = "core",
    setVoiceTier: (String) -> Unit,
    selectedVoice: String,
    setSelectedVoice: (String) -> Unit,
    speaker1Name: String,
    setSpeaker1Name: (String) -> Unit,
    speaker1Voice: String,
    setSpeaker1Voice: (String) -> Unit,
    speaker2Name: String,
    setSpeaker2Name: (String) -> Unit,
    speaker2Voice: String,
    setSpeaker2Voice: (String) -> Unit,
    deliveryStyle: String,
    setDeliveryStyle: (String) -> Unit,
    playingVoiceSample: String?,
    playVoicePreview: (String) -> Unit,
    input: String = "",
    onBackToChat: () -> Unit,
    preview: Boolean = false,
) {
    val still = LocalStill.current || reducedMotion() || preview
    val dur = if (still) 0 else 160
    val visibleState = remember { MutableTransitionState(still) }
    LaunchedEffect(Unit) { visibleState.targetState = true }

    Dialog(
        onDismissRequest = onBackToChat,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        val darkModal = IsDark
        SideEffect {
            dialogWindow?.let { win ->
                win.setDimAmount(0.4f)
                if (!darkModal && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { win.setBackgroundBlurRadius(8) }
                }
            }
        }
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(dur, easing = LinearOutSlowInEasing)) +
                scaleIn(tween(dur, easing = LinearOutSlowInEasing), initialScale = 0.96f),
            exit = fadeOut(tween(dur, easing = LinearOutSlowInEasing)) +
                scaleOut(tween(dur, easing = LinearOutSlowInEasing), targetScale = 0.96f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (darkModal) Modifier else Modifier.shadow(
                            elevation = 24.dp,
                            ambientColor = Color.Black.copy(alpha = 0.25f),
                            spotColor = Color.Black.copy(alpha = 0.35f),
                        ),
                    ),
            ) {
                VoiceStudioSettingsScreen(
                    voiceMode = voiceMode,
                    setVoiceMode = setVoiceMode,
                    voiceTier = voiceTier,
                    setVoiceTier = setVoiceTier,
                    selectedVoice = selectedVoice,
                    setSelectedVoice = setSelectedVoice,
                    speaker1Name = speaker1Name,
                    setSpeaker1Name = setSpeaker1Name,
                    speaker1Voice = speaker1Voice,
                    setSpeaker1Voice = setSpeaker1Voice,
                    speaker2Name = speaker2Name,
                    setSpeaker2Name = setSpeaker2Name,
                    speaker2Voice = speaker2Voice,
                    setSpeaker2Voice = setSpeaker2Voice,
                    deliveryStyle = deliveryStyle,
                    setDeliveryStyle = setDeliveryStyle,
                    playingVoiceSample = playingVoiceSample,
                    playVoicePreview = playVoicePreview,
                    input = input,
                    onBackToChat = onBackToChat,
                    preview = preview,
                )
            }
        }
    }
}

/**
 * Full-Screen Tab: Professional Voice Studio Settings ("اللوحة الاحترافية للصوت والإخراج").
 * 1:1 port of VoiceChatPanel.tsx:VoiceStudioSettingsScreen (G5-008 through G5-015).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStudioSettingsScreen(
    voiceMode: String,
    setVoiceMode: (String) -> Unit,
    voiceTier: String = "core",
    setVoiceTier: (String) -> Unit,
    selectedVoice: String,
    setSelectedVoice: (String) -> Unit,
    speaker1Name: String,
    setSpeaker1Name: (String) -> Unit,
    speaker1Voice: String,
    setSpeaker1Voice: (String) -> Unit,
    speaker2Name: String,
    setSpeaker2Name: (String) -> Unit,
    speaker2Voice: String,
    setSpeaker2Voice: (String) -> Unit,
    deliveryStyle: String,
    setDeliveryStyle: (String) -> Unit,
    playingVoiceSample: String?,
    playVoicePreview: (String) -> Unit,
    input: String = "",
    onBackToChat: () -> Unit,
    preview: Boolean = false,
) {
    val dark = IsDark
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val isWide = screenWidth >= 600
    val isDesktopGrid = screenWidth >= 840

    var voiceSearch by remember { mutableStateOf("") }
    var genderFilter by remember { mutableStateOf("all") }
    var assignTarget by remember { mutableStateOf("speaker1") }

    val spoken = remember(input) { spokenTextFromVoiceScript(input) }
    val billed = remember(spoken, voiceTier, GenPricing.cfg) {
        calcVoicePointsCost(text = spoken, tier = if (voiceTier == "pro") "pro" else "core")
    }
    val wordCount = remember(spoken) {
        spoken.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }
    val approxSec = remember(wordCount) {
        maxOf(0, kotlin.math.round((wordCount / 140.0) * 60.0).toInt())
    }

    val allVoices = VOICES
    val filteredVoices = remember(voiceSearch, genderFilter, allVoices) {
        val q = voiceSearch.trim().lowercase(Locale.ROOT)
        allVoices.filter { v ->
            if (genderFilter != "all" && v.gender != genderFilter) return@filter false
            if (q.isEmpty()) return@filter true
            v.id.lowercase(Locale.ROOT).contains(q) ||
                v.ar.lowercase(Locale.ROOT).contains(q) ||
                v.tone.lowercase(Locale.ROOT).contains(q)
        }
    }

    val activeVoiceId = when {
        voiceMode == "single" -> selectedVoice
        assignTarget == "speaker1" -> speaker1Voice
        else -> speaker2Voice
    }

    val handleAssignVoice: (String) -> Unit = { voiceId ->
        when {
            voiceMode == "single" -> setSelectedVoice(voiceId)
            assignTarget == "speaker1" -> setSpeaker1Voice(voiceId)
            else -> setSpeaker2Voice(voiceId)
        }
    }

    val parsedResult = remember(voiceMode, input, speaker1Name, speaker2Name) {
        if (voiceMode == "dual" && input.isNotBlank()) {
            parseDualScriptLines(input, speaker1Name, speaker2Name)
        } else {
            null
        }
    }

    val pageBg = if (dark) Color.Black else Color.White
    val sectionBg = if (dark) Color(0xFF212121) else Color(0xFFF8F8FA)
    val borderZinc = if (dark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7)
    val titleColor = if (dark) Color.White else Color(0xFF18181B)
    val mutedColor = if (dark) Color(0xFFAFAFAF) else Color(0xFF71717A)
    val primaryBg = if (dark) Color.White else Color(0xFF18181B)
    val primaryFg = if (dark) Color.Black else Color.White
    val selectedVoiceAr = allVoices.firstOrNull { it.id.equals(selectedVoice, ignoreCase = true) }?.ar ?: selectedVoice

    CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBg)
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(if (isWide) 24.dp else 16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1024.dp)
                    .padding(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Top Professional Studio Bar (G5-008 / G5-046 / G5-047)
                Column(Modifier.fillMaxWidth()) {
                    val headerContent: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = L("اللوحة الاحترافية للصوت والإخراج", "Professional Voice & Direction Studio"),
                                color = titleColor,
                                fontSize = if (isWide) 24.sp else 18.sp,
                                fontFamily = FontFamily.Default,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = (-0.4).sp,
                                lineHeight = if (isWide) 32.sp else 26.sp,
                            )
                            VoiceStudioSummaryLine(
                                voiceTier = voiceTier,
                                voiceMode = voiceMode,
                                selectedVoice = selectedVoice,
                                speaker1Name = speaker1Name,
                                speaker2Name = speaker2Name,
                                chars = billed.chars,
                                approxSec = approxSec,
                                cost = billed.cost,
                            )
                        }
                    }

                    val backButton: @Composable () -> Unit = {
                        VoiceStudioBackButton(onClick = onBackToChat)
                    }

                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f).padding(end = 12.dp)) { headerContent() }
                            backButton()
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            headerContent()
                            backButton()
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = borderZinc)
                }

                // Main 2-Column Studio Grid (lg:grid-cols-12 -> 5 + 7 cols)
                val controlsColumn: @Composable (Modifier) -> Unit = { colMod ->
                    Column(
                        modifier = colMod,
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        // G5-009: Engine Tier Section
                        VoiceEngineTierSection(
                            voiceTier = voiceTier,
                            onSelectTier = setVoiceTier,
                            perChar = billed.perChar,
                        )

                        // G5-010: Mode & Speakers Configuration Section
                        VoiceSpeakerModeSection(
                            voiceMode = voiceMode,
                            onModeChange = setVoiceMode,
                            selectedVoice = selectedVoice,
                            speaker1Name = speaker1Name,
                            setSpeaker1Name = setSpeaker1Name,
                            speaker1Voice = speaker1Voice,
                            setSpeaker1Voice = setSpeaker1Voice,
                            speaker2Name = speaker2Name,
                            setSpeaker2Name = setSpeaker2Name,
                            speaker2Voice = speaker2Voice,
                            setSpeaker2Voice = setSpeaker2Voice,
                            assignTarget = assignTarget,
                            setAssignTarget = { assignTarget = it },
                            playingVoiceSample = playingVoiceSample,
                            playVoicePreview = playVoicePreview,
                        )

                        // Delivery Style Section
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(sectionBg)
                                .border(1.dp, borderZinc, RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = L("أسلوب الإلقاء والنبرة", "Delivery style & tone"),
                                color = titleColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            NajeDeliverySelect(
                                value = deliveryStyle,
                                onChange = setDeliveryStyle,
                            )
                        }

                        // Live Script Dialogue Breakdown (when dual & input non-empty)
                        if (parsedResult != null && parsedResult.parsed.isNotEmpty()) {
                            val itemBg = if (dark) Color(0xFF09090B) else Color.White
                            val itemBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7).copy(alpha = 0.80f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(sectionBg)
                                    .border(1.dp, borderZinc, RoundedCornerShape(16.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = L("تحليل نص الحوار الحالي", "Current dialogue breakdown"),
                                        color = titleColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "${parsedResult.parsed.size} ${L("أدوار", "turns")}",
                                        color = Color(0xFF71717A),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                    )
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 176.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    parsedResult.parsed.forEach { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(itemBg)
                                                .border(1.dp, itemBorder, RoundedCornerShape(12.dp))
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text(
                                                text = "#${item.lineNum}",
                                                color = Color(0xFFA1A1AA),
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                            )
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = titleColor)) {
                                                        append("${item.speakerName}: ")
                                                    }
                                                    withStyle(SpanStyle(color = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B))) {
                                                        append(item.text.ifEmpty { "…" })
                                                    }
                                                },
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val voicesGalleryColumn: @Composable (Modifier) -> Unit = { colMod ->
                    val inputBg = if (dark) Color(0xFF09090B) else Color.White
                    val inputTextColor = if (dark) Color.White else Color(0xFF18181B)
                    var searchFocused by remember { mutableStateOf(false) }
                    Column(
                        modifier = colMod
                            .clip(RoundedCornerShape(16.dp))
                            .background(sectionBg)
                            .border(1.dp, borderZinc, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // G5-015: Gallery header + conditional dual assign target pills (flex-col sm:flex-row)
                        val galleryHeaderTitle: @Composable (Modifier) -> Unit = { titleMod ->
                            Column(titleMod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(LuVolume2, null, Modifier.size(16.dp), tint = titleColor)
                                    Text(
                                        text = L("مكتبة الأصوات الاحترافية (${allVoices.size})", "Professional Voice Library (${allVoices.size})"),
                                        color = titleColor,
                                        fontSize = if (isWide) 14.sp else 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                Text(
                                    text = if (voiceMode == "dual") {
                                        val targetLabel = if (assignTarget == "speaker1") {
                                            speaker1Name.ifBlank { L("المتحدث ١", "Speaker 1") }
                                        } else {
                                            speaker2Name.ifBlank { L("المتحدث ٢", "Speaker 2") }
                                        }
                                        L("اختار الصوت المخصّص لـ «$targetLabel» مع المعاينة المباشرة", "Pick the voice for \"$targetLabel\" with live preview")
                                    } else {
                                        L("اسمع العينات الصوتية واختار النبرة المناسبة لنصك", "Listen to voice samples and pick the best tone for your script")
                                    },
                                    color = mutedColor,
                                    fontSize = 11.sp,
                                )
                            }
                        }

                        val dualAssignPills: @Composable () -> Unit = {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(inputBg)
                                    .border(1.dp, borderZinc, RoundedCornerShape(12.dp))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    "speaker1" to L("صوت ${speaker1Name.ifBlank { "المتحدث ١" }}", "${speaker1Name.ifBlank { "Speaker 1" }}'s voice"),
                                    "speaker2" to L("صوت ${speaker2Name.ifBlank { "المتحدث ٢" }}", "${speaker2Name.ifBlank { "Speaker 2" }}'s voice"),
                                ).forEach { (id, label) ->
                                    val on = assignTarget == id
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (on) primaryBg else Color.Transparent)
                                            .clickable { assignTarget = id }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                            .semantics {
                                                role = Role.RadioButton
                                                contentDescription = label
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (on) primaryFg else Color(0xFF71717A),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        if (isWide && voiceMode == "dual") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                galleryHeaderTitle(Modifier.weight(1f))
                                dualAssignPills()
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                galleryHeaderTitle(Modifier.fillMaxWidth())
                                if (voiceMode == "dual") {
                                    dualAssignPills()
                                }
                            }
                        }

                        // G5-015: Search (absolute start-3 icon, ps-9 pe-3 h-9 rounded-xl) + Gender Segmented Filter
                        val searchBox: @Composable (Modifier) -> Unit = { sMod ->
                            Box(
                                modifier = sMod
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(inputBg)
                                    .border(
                                        width = 1.dp,
                                        color = if (searchFocused) Color(0xFF71717A) else borderZinc,
                                        shape = RoundedCornerShape(12.dp),
                                    ),
                            ) {
                                Icon(
                                    imageVector = LuSearch,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(start = 12.dp)
                                        .size(14.dp),
                                    tint = Color(0xFFA1A1AA),
                                )
                                BasicTextField(
                                    value = voiceSearch,
                                    onValueChange = { voiceSearch = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.CenterStart)
                                        .padding(start = 36.dp, end = 12.dp)
                                        .onFocusChanged { searchFocused = it.isFocused },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = inputTextColor,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Default,
                                    ),
                                    cursorBrush = SolidColor(inputTextColor),
                                    decorationBox = { inner ->
                                        if (voiceSearch.isEmpty()) {
                                            Text(
                                                text = L("ابحث بالاسم أو النبرة (إعلاني، وثائقي، بودكاست)...", "Search by name or tone (ad, documentary, podcast)..."),
                                                color = Color(0xFFA1A1AA),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        inner()
                                    },
                                )
                            }
                        }

                        val genderPills: @Composable () -> Unit = {
                            VoiceGenderFilterPills(
                                genderFilter = genderFilter,
                                onSelectGender = { genderFilter = it },
                            )
                        }

                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                searchBox(Modifier.weight(1f))
                                genderPills()
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                searchBox(Modifier.fillMaxWidth())
                                genderPills()
                            }
                        }

                        // G5-015 / G5-016 / G5-017: Voices Grid (1 col mobile / 2 cols wide, max-h-[460dp] scrollable)
                        if (filteredVoices.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = L("ما في أصوات مطابقة للبحث.", "No matching voices found."),
                                    color = Color(0xFF71717A),
                                    fontSize = 12.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        } else {
                            val cols = if (isWide) 2 else 1
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 460.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(end = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                filteredVoices.chunked(cols).forEach { rowVoices ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        rowVoices.forEach { v ->
                                            val isSelected = activeVoiceId.equals(v.id, ignoreCase = true)
                                            val isPlaying = playingVoiceSample.equals(v.id, ignoreCase = true)
                                            val genderText = if (v.gender == "male") L("رجالي", "Male") else L("نسائي", "Female")
                                            VoiceCard(
                                                name = v.ar,
                                                voiceId = v.id,
                                                subtitle = "$genderText · ${v.tone}",
                                                isSelected = isSelected,
                                                isPlaying = isPlaying,
                                                onSelect = { handleAssignVoice(v.id) },
                                                onTogglePlay = { playVoicePreview(v.id) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (rowVoices.size < cols) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isDesktopGrid) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        controlsColumn(Modifier.weight(5f))
                        voicesGalleryColumn(Modifier.weight(7f))
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        controlsColumn(Modifier.fillMaxWidth())
                        voicesGalleryColumn(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/**
 * G5-048: Segmented gender filter pills ("الكل" / "رجالي" / "نسائي") for VoiceStudioSettingsScreen voice gallery.
 * 1:1 port of VoiceChatPanel.tsx lines 796-816:
 * flex items-center gap-1 bg-white dark:bg-zinc-950 p-1 rounded-xl border border-zinc-200 dark:border-zinc-800 shrink-0,
 * button px-3 py-1 rounded-lg text-[11px] font-bold, selected = bg-zinc-900 text-white dark:bg-white dark:text-zinc-900,
 * unselected = text-zinc-500 hover:text-zinc-900 dark:hover:text-white.
 */
@Composable
fun VoiceGenderFilterPills(
    genderFilter: String,
    onSelectGender: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val containerBg = if (dark) Color(0xFF09090B) else Color.White
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val selectedBg = if (dark) Color.White else Color(0xFF18181B)
    val selectedFg = if (dark) Color(0xFF18181B) else Color.White
    val unselectedFg = Color(0xFF71717A)
    val hoverFg = if (dark) Color.White else Color(0xFF18181B)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(containerBg)
            .border(1.dp, borderZinc, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            "all" to L("الكل", "All"),
            "male" to L("رجالي", "Male"),
            "female" to L("نسائي", "Female"),
        ).forEach { (id, label) ->
            val on = genderFilter == id
            val inter = remember { MutableInteractionSource() }
            val pressed by inter.collectIsPressedAsState()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) selectedBg else Color.Transparent)
                    .clickable(interactionSource = inter, indication = null) { onSelectGender(id) }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .semantics {
                        role = Role.RadioButton
                        contentDescription = label
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = when {
                        on -> selectedFg
                        pressed -> hoverFg
                        else -> unselectedFg
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Voice Engine Tier Card Section ("محرك وجودة الصوت" + per-char cost badge + Core/Pro buttons).
 * 1:1 port of VoiceChatPanel.tsx lines 486-534 (G5-009).
 */
@Composable
fun VoiceEngineTierSection(
    voiceTier: String,
    onSelectTier: (String) -> Unit,
    perChar: Double,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val sectionBg = if (dark) Color(0xFF212121) else Color(0xFFF8F8FA)
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val titleColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(sectionBg)
            .border(1.dp, borderZinc, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(LuSlidersHorizontal, null, Modifier.size(14.dp), tint = titleColor)
                Text(
                    text = L("محرك وجودة الصوت", "Voice engine & quality"),
                    color = titleColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Text(
                text = "${formatPerChar(perChar)} / ${L("حرف", "char")}",
                color = Color(0xFF71717A),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
            )
        }

        VoiceEngineTierCards(
            voiceTier = voiceTier,
            onSelectTier = onSelectTier,
        )
    }
}

/**
 * Side-by-side Core / Pro voice engine selection cards (G5-009).
 * Exact states: selected = bg-zinc-900 dark:bg-white text-white/inverse shadow-xs;
 * Zap for Core, Sparkles for Pro; exact descriptions.
 */
@Composable
fun VoiceEngineTierCards(
    voiceTier: String,
    onSelectTier: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val selectedBg = if (dark) Color.White else Color(0xFF18181B)
    val selectedFg = if (dark) Color(0xFF18181B) else Color.White
    val unselectedBg = if (dark) Color(0xFF09090B) else Color.White
    val unselectedBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val unselectedFg = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)

    data class TierCardSpec(val id: String, val title: String, val desc: String, val icon: ImageVector)
    val items = listOf(
        TierCardSpec(
            id = "core",
            title = "Naje Voice Core",
            desc = L(
                "نقاء عالٍ واستجابة سريعة للتعليقات والحوارات اليومية.",
                "High clarity and fast response for daily narration and dialogues."
            ),
            icon = LuZap,
        ),
        TierCardSpec(
            id = "pro",
            title = "Naje Voice Pro",
            desc = L(
                "أداء تمثيلي أعمق ومخارج حروف استوديو فائقة.",
                "Deeper dramatic performance and studio-grade articulation."
            ),
            icon = LuSparkles,
        ),
    )

    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            val selected = voiceTier == item.id
            val shape = RoundedCornerShape(12.dp)
            val bg = if (selected) selectedBg else unselectedBg
            val borderCol = if (selected) selectedBg else unselectedBorder
            val fg = if (selected) selectedFg else unselectedFg
            val descColor = if (selected) selectedFg.copy(alpha = 0.80f) else Color(0xFF71717A)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pressScale(0.98f)
                    .then(
                        if (selected) Modifier.shadow(
                            elevation = 1.dp,
                            shape = shape,
                            ambientColor = Color.Black.copy(alpha = 0.06f),
                            spotColor = Color.Black.copy(alpha = 0.10f),
                        ) else Modifier
                    )
                    .clip(shape)
                    .background(bg)
                    .border(1.dp, borderCol, shape)
                    .clickable { onSelectTier(item.id) }
                    .padding(12.dp)
                    .semantics {
                        role = Role.RadioButton
                        contentDescription = item.title
                    },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.title,
                        color = fg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(item.icon, null, Modifier.size(14.dp), tint = fg)
                }
                Text(
                    text = item.desc,
                    color = descColor,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                )
            }
        }
    }
}

/**
 * Segmented single/dual speaker mode pill control (G5-010).
 * Exact VoiceChatPanel.tsx lines 540-567: bg-white dark:bg-zinc-950 p-1 rounded-xl border,
 * User + "صوت واحد" / Users + "صوتان (حوار)", selected = bg-zinc-900 text-white / dark:bg-white dark:text-zinc-900.
 */
@Composable
fun VoiceSpeakerModeToggle(
    voiceMode: String,
    onModeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val trackBg = if (dark) Color(0xFF09090B) else Color.White
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val selectedBg = if (dark) Color.White else Color(0xFF18181B)
    val selectedFg = if (dark) Color(0xFF18181B) else Color.White
    val unselectedFg = Color(0xFF71717A)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(trackBg)
            .border(1.dp, borderZinc, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            Triple("single", LuUser, L("صوت واحد", "One voice")),
            Triple("dual", LuUsers, L("صوتان (حوار)", "Two voices (dialogue)")),
        ).forEach { (id, icon, label) ->
            val on = voiceMode == id
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) selectedBg else Color.Transparent)
                    .clickable { onModeChange(id) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .semantics {
                        role = Role.RadioButton
                        contentDescription = label
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(icon, null, Modifier.size(12.dp), tint = if (on) selectedFg else unselectedFg)
                Text(
                    text = label,
                    color = if (on) selectedFg else unselectedFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Mode & Speakers Configuration card inside VoiceStudioSettingsScreen (G5-010).
 * Switches between Single Voice active card and Dual Speaker cards with inline swap button.
 */
@Composable
fun VoiceSpeakerModeSection(
    voiceMode: String,
    onModeChange: (String) -> Unit,
    selectedVoice: String,
    speaker1Name: String,
    setSpeaker1Name: (String) -> Unit,
    speaker1Voice: String,
    setSpeaker1Voice: (String) -> Unit,
    speaker2Name: String,
    setSpeaker2Name: (String) -> Unit,
    speaker2Voice: String,
    setSpeaker2Voice: (String) -> Unit,
    assignTarget: String,
    setAssignTarget: (String) -> Unit,
    playingVoiceSample: String?,
    playVoicePreview: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val sectionBg = if (dark) Color(0xFF212121) else Color(0xFFF8F8FA)
    val cardBg = if (dark) Color(0xFF09090B) else Color.White
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val activeBorder = if (dark) Color(0xFFE4E4E7) else Color(0xFF18181B)
    val titleColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val mutedColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val inputBg = if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA)
    val inputTextColor = if (dark) Color.White else Color(0xFF18181B)

    val allVoices = VOICES
    val selectedVoiceObj = allVoices.firstOrNull { it.id.equals(selectedVoice, ignoreCase = true) }
    val spk1VoiceAr = allVoices.firstOrNull { it.id.equals(speaker1Voice, ignoreCase = true) }?.ar ?: speaker1Voice
    val spk2VoiceAr = allVoices.firstOrNull { it.id.equals(speaker2Voice, ignoreCase = true) }?.ar ?: speaker2Voice

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(sectionBg)
            .border(1.dp, borderZinc, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = L("نظام المتحدثين", "Speaker system"),
                color = titleColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            VoiceSpeakerModeToggle(
                voiceMode = voiceMode,
                onModeChange = onModeChange,
            )
        }

        if (voiceMode == "single") {
            // G5-011: Active single voice card
            val isPlaying = playingVoiceSample.equals(selectedVoice, ignoreCase = true)
            val listenInteraction = remember { MutableInteractionSource() }
            val listenPressed by listenInteraction.collectIsPressedAsState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardBg)
                    .border(1.dp, borderZinc, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = L("الصوت المعتمد حالياً", "Active voice"),
                        color = mutedColor,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = inputTextColor)) {
                                append(selectedVoiceObj?.ar ?: selectedVoice)
                            }
                            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = inputTextColor)) {
                                append(" · ")
                            }
                            withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal, color = Color(0xFF71717A), fontSize = 11.sp)) {
                                append(selectedVoice)
                            }
                        },
                        color = inputTextColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!selectedVoiceObj?.tone.isNullOrBlank()) {
                        Text(
                            text = selectedVoiceObj!!.tone,
                            color = mutedColor,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                val btnBg = if (isPlaying) {
                    if (dark) Color.White else Color(0xFF18181B)
                } else {
                    if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA)
                }
                val btnBorder = when {
                    isPlaying -> if (dark) Color.White else Color(0xFF18181B)
                    listenPressed -> Color(0xFFA1A1AA)
                    else -> borderZinc
                }
                val btnFg = if (isPlaying) {
                    if (dark) Color(0xFF18181B) else Color.White
                } else {
                    if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
                }
                val btnLabel = if (isPlaying) L("إيقاف", "Stop") else L("استماع", "Listen")
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(btnBg)
                        .border(1.dp, btnBorder, RoundedCornerShape(12.dp))
                        .clickable(interactionSource = listenInteraction, indication = null) {
                            playVoicePreview(selectedVoice)
                        }
                        .padding(horizontal = 12.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = btnLabel
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(if (isPlaying) LuSquare else LuPlay, null, Modifier.size(14.dp), tint = btnFg)
                    Text(
                        text = btnLabel,
                        color = btnFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        } else {
            // G5-012: Dual speaker cards + centered swap button
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                @Composable
                fun StudioSpeakerCard(
                    targetId: String,
                    indexText: String,
                    voiceAr: String,
                    voiceId: String,
                    name: String,
                    onNameChange: (String) -> Unit,
                    placeholder: String,
                    previewDesc: String,
                ) {
                    val isTarget = assignTarget == targetId
                    var nameFocused by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardBg)
                            .border(1.dp, if (isTarget) activeBorder else borderZinc, RoundedCornerShape(12.dp))
                            .clickable { setAssignTarget(targetId) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.Bold)) {
                                        append("$indexText · ")
                                    }
                                    withStyle(SpanStyle(color = titleColor, fontWeight = FontWeight.Bold)) {
                                        append(voiceAr)
                                    }
                                },
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            VoicePreviewButton(
                                isPlaying = playingVoiceSample.equals(voiceId, ignoreCase = true),
                                onClick = { playVoicePreview(voiceId) },
                                size = 28.dp,
                                iconSize = 12.dp,
                                subtleSurface = true,
                                contentDesc = previewDesc,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(inputBg)
                                .border(1.dp, if (nameFocused) Color(0xFF71717A) else borderZinc, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                value = name,
                                onValueChange = { onNameChange(it.take(32)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { nameFocused = it.isFocused },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = inputTextColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Default,
                                ),
                                cursorBrush = SolidColor(inputTextColor),
                                decorationBox = { inner ->
                                    if (name.isEmpty()) {
                                        Text(
                                            text = placeholder,
                                            color = Color(0xFFA1A1AA),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    inner()
                                },
                            )
                        }
                    }
                }

                StudioSpeakerCard(
                    targetId = "speaker1",
                    indexText = L("المتحدث ١", "Speaker 1"),
                    voiceAr = spk1VoiceAr,
                    voiceId = speaker1Voice,
                    name = speaker1Name,
                    onNameChange = setSpeaker1Name,
                    placeholder = L("اسم المتحدث الأول (مثال: عمر)", "First speaker name (e.g. Omar)"),
                    previewDesc = L("استماع لعينة المتحدث الأول", "Preview speaker 1 voice"),
                )

                // Swap speakers & voices button
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val swapInter = remember { MutableInteractionSource() }
                    val swapPressed by swapInter.collectIsPressedAsState()
                    val swapTint = if (swapPressed) {
                        if (dark) Color.White else Color(0xFF09090B)
                    } else {
                        if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B)
                    }
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cardBg)
                            .border(1.dp, borderZinc, RoundedCornerShape(8.dp))
                            .clickable(interactionSource = swapInter, indication = null) {
                                val prevName = speaker1Name
                                val prevVoice = speaker1Voice
                                setSpeaker1Name(speaker2Name)
                                setSpeaker2Name(prevName)
                                setSpeaker1Voice(speaker2Voice)
                                setSpeaker2Voice(prevVoice)
                            }
                            .padding(horizontal = 12.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = L("عكس المتحدثين وأصواتهما", "Swap speakers & voices")
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(LuArrowLeftRight, null, Modifier.size(12.dp), tint = swapTint)
                        Text(
                            text = L("عكس المتحدثين وأصواتهما", "Swap speakers & voices"),
                            color = swapTint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                StudioSpeakerCard(
                    targetId = "speaker2",
                    indexText = L("المتحدث ٢", "Speaker 2"),
                    voiceAr = spk2VoiceAr,
                    voiceId = speaker2Voice,
                    name = speaker2Name,
                    onNameChange = setSpeaker2Name,
                    placeholder = L("اسم المتحدث الثاني (مثال: سارة)", "Second speaker name (e.g. Sara)"),
                    previewDesc = L("استماع لعينة المتحدث الثاني", "Preview speaker 2 voice"),
                )
            }
        }
    }
}

/**
 * Delivery style dropdown matching NajeSelect.tsx styling for the 5 delivery styles (G5-013).
 * Uses descriptive Levantine Arabic / English labels mirroring chatui.delivery.* in AI Studio.
 */
@Composable
private fun NajeDeliverySelect(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        "default" to L("طبيعي ومتوازن (تلقائي)", "Natural and balanced (automatic)"),
        "professional" to L("رسمي هادي واحترافي", "Calm, formal, professional"),
        "warm" to L("ودود ودافي (بودكاست)", "Warm and friendly (podcast)"),
        "energetic" to L("حماسي وإعلاني (طاقة عالية)", "Energetic ad delivery (high energy)"),
        "news" to L("إخباري واضح ومباشر", "Clear, direct news reading"),
    )
    val displayText = options.firstOrNull { it.first == value }?.second
        ?: DELIVERY.firstOrNull { it.id == value }?.label
        ?: value
    val fieldBg = if (dark) Color(0xFF09090B) else Color.White
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val openBorder = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val textColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val menuTextColor = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46)
    val menuBg = if (dark) Color(0xFF212121) else Color.White
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion()) 0 else 200),
        label = "deliveryChevron",
    )

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(fieldBg)
                .border(1.dp, if (expanded) openBorder else borderZinc, RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .semantics {
                    role = Role.DropdownList
                    contentDescription = displayText
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = displayText,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = LuChevronDown,
                contentDescription = null,
                modifier = Modifier.size(14.dp).rotate(chevronRot),
                tint = if (expanded) textColor else Color(0xFFA1A1AA),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 200.dp, max = 340.dp)
                .background(menuBg),
        ) {
            options.forEach { (id, label) ->
                val isSelected = id == value
                val rowBg = if (isSelected) (if (dark) Color.White else Color(0xFF18181B)) else Color.Transparent
                val rowFg = if (isSelected) (if (dark) Color(0xFF18181B) else Color.White) else menuTextColor
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(rowBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = label,
                                color = rowFg,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(LuCheck, null, Modifier.size(14.dp), tint = rowFg)
                            }
                        }
                    },
                    onClick = {
                        onChange(id)
                        expanded = false
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}
