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
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.automirrored.outlined.Send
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
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.sin
import kotlin.math.sqrt

private fun L(ar: String, en: String) = if (Lang.en) en else ar
private val EndRed = Color(0xFFE5484D)

private val LuPlay: ImageVector by lazy {
    lu("play", "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z")
}
private val LuArrowLeftRight: ImageVector by lazy {
    lu("arrow-left-right", "M8 3 4 7l4 4", "M4 7h16", "m16 21 4-4-4-4", "M20 17H4")
}
private val LuZap: ImageVector by lazy {
    lu("zap", "M4 14a1 1 0 0 1-.78-1.63l9.9-10.2a.5.5 0 0 1 .86.46l-1.92 6.02A1 1 0 0 0 13 10h7a1 1 0 0 1 .78 1.63l-9.9 10.2a.5.5 0 0 1-.86-.46l1.92-6.02A1 1 0 0 0 11 14z")
}
private val LuSlidersHorizontal: ImageVector by lazy {
    lu(
        "sliders-horizontal",
        "M21 4h-7", "M10 4H3",
        "M21 12h-9", "M8 12H3",
        "M21 20h-5", "M12 20H3",
        "M14 2v4", "M8 10v4", "M16 18v4",
    )
}
private val LuSearch: ImageVector by lazy {
    lu("search", "M11 3a8 8 0 1 0 0 16a8 8 0 1 0 0-16z", "m21 21-4.34-4.34")
}
private val LuCheckBold: ImageVector by lazy {
    lu("check-bold", "M20 6 9 17l-5-5", sw = 2.8f)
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
    private val main = Handler(Looper.getMainLooper())

    internal val liveSampleMap = mapOf(
        "sanad" to "Charon",
        "layan" to "Kore",
        "noor" to "Aoede",
        "joud" to "Puck",
    )

    private fun resolveSampleVoice(voiceId: String): String =
        liveSampleMap[voiceId.lowercase(Locale.ROOT)]
            ?: VOICES.firstOrNull { it.id.equals(voiceId, ignoreCase = true) }?.id
            ?: voiceId

    private fun resolveLabel(voiceId: String): String =
        LiveVoices.firstOrNull { it.first.equals(voiceId, ignoreCase = true) }?.second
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
                setOnPreparedListener {
                    if (playing == voiceId) runCatching { it.start() } else releasePlayer()
                }
                setOnCompletionListener {
                    main.post {
                        if (playing == voiceId) playing = null
                        releasePlayer()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    main.post {
                        releasePlayer()
                        if (playing == voiceId) fallbackTts(ctx, voiceId)
                    }
                    true
                }
                prepareAsync()
            }
            player = mp
        }.onFailure {
            releasePlayer()
            fallbackTts(ctx, voiceId)
        }
    }

    private fun fallbackTts(ctx: Context, voiceId: String) {
        val label = resolveLabel(voiceId)
        val sampleText = L("مرحباً، أنا صوت $label في منصة ناجي.", "Hello, I am the $label voice on NAJE.")
        fun speak(engine: TextToSpeech) {
            engine.language = if (Lang.en) Locale.ENGLISH else Locale("ar")
            engine.setSpeechRate(0.95f)
            engine.speak(sampleText, TextToSpeech.QUEUE_FLUSH, null, voiceId)
        }
        tts?.let { speak(it); return }
        var created: TextToSpeech? = null
        created = TextToSpeech(ctx.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS) {
                created?.let { e ->
                    e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(u: String?) {}
                        override fun onDone(u: String?) { main.post { if (playing == u) playing = null } }
                        @Deprecated("Deprecated in Java")
                        override fun onError(u: String?) { main.post { if (playing == u) playing = null } }
                    })
                    tts = e
                    main.post { if (playing == voiceId) speak(e) }
                }
            } else {
                main.post { if (playing == voiceId) playing = null }
            }
        }
    }

    private fun releasePlayer() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }

    fun stop() {
        releasePlayer()
        runCatching { tts?.stop() }
        playing = null
    }
}

/** Server feature flags. Release builds show doors only when the server says the route is live. */
object Caps {
    // bots / botsCompute: missing key = false. Hide Omar until capabilities.bots===true; never acquire until botsCompute.
    var live by mutableStateOf(false); var learn by mutableStateOf(false); var build by mutableStateOf(false); var forms by mutableStateOf(true)
    var bots by mutableStateOf(false); var botsCompute by mutableStateOf(false)
    private var loaded = false
    suspend fun load() { if (loaded) return; loaded = true
        Backend.capabilities()?.let { j ->
            live = j.optBoolean("live"); learn = j.optBoolean("learn"); build = j.optBoolean("build")
            forms = j.optBoolean("askForms", true)
            bots = j.optBoolean("bots") // missing → false
            botsCompute = j.optBoolean("botsCompute")
        } }
    /** 503 bots_offline from any /api/bots* — hide the section; never toast as connection error. */
    fun markBotsOffline() { bots = false; botsCompute = false }
}

object LiveCall { var open by mutableStateOf(false) }

/** Per-user flags from GET /api/me/flags; the server decides (no client email list). Naje Motion (ident studio) stays hidden until the server says motion=true. Video chat is available to everyone. */
object UserFlags {
    var admin by mutableStateOf(false); var motion by mutableStateOf(false)
    private var forUid: String? = null
    suspend fun load() { val u = Backend.uid ?: run { admin = false; motion = false; forUid = null; return }; if (forUid == u) return
        runCatching { JSONObject(Backend.get("/api/me/flags")) }.onSuccess { j -> admin = j.optBoolean("admin"); motion = j.optBoolean("motion"); forUid = u } }
    fun type(t: String) = t
}
/** original = the raw speech-to-text line when Naje Lite corrected it (tap shows it). */
data class Caption(val role: String, val text: String, val original: String? = null)

/** Voices from MASTER_PLAN §J. The id is what the server maps to a voice; the name is what people see. */
val LiveVoices = listOf("sanad" to "سَند", "layan" to "ليان", "noor" to "نور", "joud" to "جود")

/** Call personas (same ids as the web live overlay; the server adds the matching instructions). */
val LivePersonas get() = listOf(
    "assistant" to L("مساعد", "Assistant"), "storyteller" to L("راوي", "Storyteller"), "kids_story" to L("وقت القصة · أطفال", "Story time · kids"),
    "kids_trivia" to L("تريفيا · أطفال", "Trivia · kids"), "meditation" to L("تأمل", "Meditation"), "therapist" to L("مستمع داعم", "Supportive listener"),
    "doctor" to L("شرح صحي", "Health explainer"), "conspiracy" to L("نظريات للتسلية", "Fun theories"))

/**
 * One call. Protocol (ANDROID_CONTRACTS.md §Live):
 *  client → {"type":"start","voice","lang"} then binary PCM16 16 kHz mono 20 ms frames; {"type":"mute","on"}; {"type":"end"}
 *  server → {"type":"ready"} · binary PCM16 24 kHz · {"type":"caption","role":"user|naje","text","final"} · {"type":"interrupted"}
 *           {"type":"meter","seconds","points"} · {"type":"low_balance"} · {"type":"ending","reason"} · {"type":"error","message"}
 */
class LiveSession(private val ctx: Context, private val scope: CoroutineScope) {
    var status by mutableStateOf("connecting"); var muted by mutableStateOf(false)
    var inLevel by mutableFloatStateOf(0f); var outLevel by mutableFloatStateOf(0f)
    var seconds by mutableIntStateOf(0); var points by mutableDoubleStateOf(0.0); var low by mutableStateOf(false)
    /** Server estimate (t424u): approximate points per minute from the live meter, and the stop payload. */
    var perMinute by mutableDoubleStateOf(0.0); var insufficient by mutableStateOf<Insufficient?>(null)
    var error by mutableStateOf<String?>(null); private var metered = false
    val captions = mutableStateListOf<Caption>()
    private var ws: WebSocket? = null; private var rec: AudioRecord? = null; private var track: AudioTrack? = null
    private val play = Channel<ByteArray>(64); private var jobs = mutableListOf<Job>()
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focus: AudioFocusRequest? = null

    private var retries = 0; private var lastVoice = ""; private var lastPersona = "assistant"; private var lastDual: DualSpeakersConfig? = null; private var lastTier = "core"; private var lastDelivery = "default"; private var lastVoicePayload: VoiceChatPayloadState? = null
    var camera by mutableStateOf(false)
    fun start(
        voice: String,
        persona: String = "assistant",
        dual: DualSpeakersConfig? = null,
        tier: String = "core",
        delivery: String = "default",
        voicePayload: VoiceChatPayloadState? = null,
    ) {
        lastVoice = voice; lastPersona = persona; lastDual = dual; lastTier = tier; lastDelivery = delivery; lastVoicePayload = voicePayload
        val effectivePayload = voicePayload ?: VoiceChatPayloadState(
            voiceMode = if (dual != null) "dual" else "single",
            voiceTier = tier.ifBlank { "core" },
            selectedVoice = VoicePreviewPlayer.liveSampleMap[voice.lowercase(Locale.ROOT)] ?: voice,
            speaker1Voice = dual?.voice1 ?: "Puck",
            speaker2Voice = dual?.voice2 ?: "Kore",
            speaker1Name = dual?.name1 ?: "",
            speaker2Name = dual?.name2 ?: "",
            deliveryStyle = delivery,
        )
        jobs += scope.launch(Dispatchers.IO) {
            runCatching {
                ws = Backend.socket("/api/live", object : WebSocketListener() {
                    override fun onOpen(w: WebSocket, r: Response) {
                        val payload = buildVoiceChatPayload(effectivePayload)
                            .put("type", "start")
                            .put("voice", voice)
                            .put("persona", persona)
                            .put("lang", if (Lang.en) "en" else "ar")
                        w.send(payload.toString())
                    }
                    override fun onMessage(w: WebSocket, b: ByteString) { val a = b.toByteArray(); outLevel = rms(a); if (status != "ended") status = "speaking"; play.trySend(a) }
                    override fun onMessage(w: WebSocket, t: String) { val j = runCatching { JSONObject(t) }.getOrNull() ?: return; onEvent(j) }
                    override fun onFailure(w: WebSocket, e: Throwable, r: Response?) {
                        // A dropped network mid-call: one quiet reconnect (new metered session) before giving up.
                        if (status in listOf("listening", "speaking") && retries < 1 && r == null) { retries++; status = "reconnecting"; ws = null
                            scope.launch { delay(1500); if (status == "reconnecting") start(lastVoice, lastPersona, lastDual, lastTier, lastDelivery, lastVoicePayload) }; return }
                        if (status != "ended") { error = if (r?.code == 404) L("المكالمات المباشرة مش متاحة لسا.", "Live calls aren't available yet.") else L("انقطع الاتصال بالمكالمة.", "The call dropped."); stop() } }
                    override fun onClosed(w: WebSocket, c: Int, r: String) { stop() }
                })
            }.onFailure { error = L("ما قدرنا نبدأ المكالمة.", "Couldn't start the call."); stop() }
        }
        jobs += scope.launch {
            delay(12_000)
            if (status == "connecting") {
                error = L("المكالمة ما اتصلت — السيرفر ما رد. سكّر وجرّب كمان مرة.", "Call didn't connect — server never answered. Close and try again.")
                stop()
            }
        }
    }

    private fun onEvent(j: JSONObject) { when (j.optString("type")) {
        "ready" -> { perMinute = j.optDouble("points_per_minute", 0.0).takeIf { !it.isNaN() } ?: 0.0; status = "listening"; if (rec == null) startAudio() }
        "caption" -> { val role = j.optString("role"); val text = j.optString("text"); val last = captions.lastOrNull()
            if (last != null && last.role == role && !j.optBoolean("new")) captions[captions.lastIndex] = Caption(role, if (j.optBoolean("delta")) last.text + text else text) else captions.add(Caption(role, text)) }
        "interrupted" -> { while (play.tryReceive().isSuccess) {}; track?.run { pause(); flush(); play() }; status = "listening"; outLevel = 0f }
        "turn_complete" -> { status = "listening"; outLevel = 0f; correctLastUser() }
        "meter" -> { seconds = j.optInt("seconds", seconds); points = j.optDouble("points", points); metered = true }
        "low_balance" -> { low = true; Insufficient.parse(j)?.let { insufficient = it; PayGate.reason = it } }
        "ending", "error" -> { if (j.optString("type") == "error") error = brand(j.optString("message", L("صار خطأ.", "Something went wrong."))); stop() }
    } }

    @SuppressLint("MissingPermission")
    private fun startAudio() {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { error = L("ناجي محتاج المايك عشان يسمعك.", "NAJE needs the microphone to hear you."); stop(); return }
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build().also { am.requestAudioFocus(it) }
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        val inMin = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(inMin, 3200)); rec = r
        if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(r.audioSessionId)?.enabled = true
        if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(r.audioSessionId)?.enabled = true
        if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(r.audioSessionId)?.enabled = true
        val outMin = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(maxOf(outMin, 24000 * 2 / 10)).setTransferMode(AudioTrack.MODE_STREAM).build(); track = t
        r.startRecording(); t.play()
        jobs += scope.launch(Dispatchers.IO) { val buf = ByteArray(640)   // 20 ms @ 16 kHz PCM16
            while (isActive && status != "ended") { val n = r.read(buf, 0, buf.size); if (n <= 0) continue
                inLevel = if (muted) 0f else rms(buf); if (!muted) ws?.send(buf.copyOf(n).toByteString()) } }
        jobs += scope.launch(Dispatchers.IO) { for (a in play) { if (status == "ended") break; t.write(a, 0, a.size) } }
        jobs += scope.launch { while (isActive && status != "ended") { delay(1000); seconds++; if (!metered && perMinute > 0) points = seconds / 60.0 * perMinute /* server rate until the first real meter */ } }
    }

    /** Type instead of talking (web parity): the server forwards it as a user turn. */
    fun sendText(t: String) { val x = t.trim(); if (x.isEmpty() || ws == null) return
        ws?.send(JSONObject().put("type", "text").put("text", x.take(2000)).toString()); captions.add(Caption("user", x)) }
    /** f18: the user's finished line goes through Naje Lite once (metered /v1/live/correct); a fixed line keeps its original for a tap. */
    private fun correctLastUser() { val i = captions.indexOfLast { it.role == "user" }; if (i < 0) return; val c = captions[i]; if (c.original != null || c.text.length < 3) return
        val ctxArr = org.json.JSONArray().apply { captions.takeLast(6).forEach { put(JSONObject().put("role", it.role).put("text", it.text)) } }
        scope.launch { runCatching { Backend.v1("/live/correct", JSONObject().put("text", c.text).put("context", ctxArr)) }.getOrNull()?.let { j ->
            if (j.optBoolean("changed")) { val k = captions.indexOf(c); if (k >= 0) captions[k] = c.copy(text = j.optString("text", c.text), original = c.text) } } } }
    /** f25: one JPEG frame (≤1 fps) from the camera; the server meters it as video input. */
    fun sendImage(b64: String) { if (status in listOf("listening", "speaking")) ws?.send(JSONObject().put("type", "image").put("data", b64).put("mime_type", "image/jpeg").toString()) }
    fun toggleMute() { muted = !muted; ws?.send(JSONObject().put("type", "mute").put("on", muted).toString()) }

    fun stop() { if (status == "ended") return; status = "ended"
        runCatching { ws?.send(JSONObject().put("type", "end").toString()); ws?.close(1000, "bye") }
        runCatching { rec?.stop(); rec?.release() }; runCatching { track?.pause(); track?.flush(); track?.release() }
        runCatching { focus?.let { am.abandonAudioFocusRequest(it) }; am.mode = AudioManager.MODE_NORMAL }
        play.close(); jobs.forEach { it.cancel() } }

    private fun rms(a: ByteArray): Float { var s = 0.0; var i = 0; var n = 0
        while (i + 1 < a.size) { val v = ((a[i + 1].toInt() shl 8) or (a[i].toInt() and 0xff)).toShort() / 32768.0; s += v * v; i += 4; n++ }
        return if (n == 0) 0f else sqrt(s / n).toFloat().times(4f).coerceIn(0f, 1f) }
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

/** The NAJE Orb: a soft disc that swells with NAJE's voice and ripples with yours. */
@Composable fun NajeOrb(status: String, inLevel: Float, outLevel: Float, size: Dp = 200.dp) {
    val calm = reducedMotion(); val t = rememberInfiniteTransition(label = "orb")
    val idle by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "idle")
    val out by animateFloatAsState(outLevel, tween(120), label = "out"); val inl by animateFloatAsState(inLevel, tween(90), label = "in")
    val accent = Accent; val ink = Ink; val field = Field
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin")
    val paper = Paper
    Canvas(Modifier.size(size)) { val r0 = this.size.minDimension / 2 * .56f; val c = center
        val r = r0 * (1f + (if (calm) 0f else idle * .025f) + (if (status == "speaking") out * .18f else 0f))
        // your voice: two thin rings that open outward with mic level
        if (status == "listening" && inl > .03f) for (k in 1..2) drawCircle(ink.copy(alpha = (.22f - k * .07f) * (inl * 2).coerceAtMost(1f)), r * (1f + k * .13f + inl * .1f), c, style = Stroke(1.25.dp.toPx()))
        // NAJE's voice: a halo that swells with output
        if (status == "speaking") drawCircle(ink.copy(alpha = .07f + out * .1f), r * (1.18f + out * .12f), c)
        drawCircle(if (status == "muted") ink.copy(alpha = .35f) else ink, r, c)
        // a slow travelling light inside the disc, so it reads as a lit object, not a flat dot
        val a = Math.toRadians(if (calm) 225.0 else spin.toDouble()); val lx = c.x + (r * .38f * kotlin.math.cos(a)).toFloat(); val ly = c.y + (r * .38f * kotlin.math.sin(a)).toFloat()
        drawCircle(Brush.radialGradient(listOf(paper.copy(alpha = .28f), Color.Transparent), Offset(lx, ly), r * .75f), r, c)
        drawCircle(accent.copy(alpha = .0f), r, c)
        if (status == "connecting" || status == "idle" || status == "reconnecting") drawArc(ink.copy(alpha = .35f), spin * 2, 60f, false, Offset(c.x - r * 1.16f, c.y - r * 1.16f), androidx.compose.ui.geometry.Size(r * 2.32f, r * 2.32f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

private var s0: LiveSession? = null
/** Full-screen call. Foreground-only in v1: leaving the screen ends the call. */
@Composable fun LiveCallScreen(preview: Boolean = false, close: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var voice by remember { mutableStateOf(LiveVoices[0].first) }
    var persona by remember { mutableStateOf(if (preview) "kids_story" else Prefs.livePersona(ctx)) }
    var voiceMode by remember { mutableStateOf(if (preview && PreviewFlags.sub == "studio_dual") "dual" else "single") }
    var voiceTier by remember { mutableStateOf("core") }
    var deliveryStyle by remember { mutableStateOf("default") }
    var selectedStudioVoice by remember { mutableStateOf("Kore") }
    var speaker1Name by remember { mutableStateOf(L("عمر", "Omar")) }
    var speaker2Name by remember { mutableStateOf(L("سارة", "Sara")) }
    var speaker1Voice by remember { mutableStateOf("Puck") }
    var speaker2Voice by remember { mutableStateOf("Kore") }
    var showDualSetup by remember { mutableStateOf(preview && PreviewFlags.sub == "dual") }
    var showVoiceStudio by remember { mutableStateOf(preview && PreviewFlags.sub in listOf("studio", "studio_dual")) }
    var asked by remember { mutableStateOf(preview) }
    var granted by remember { mutableStateOf(preview || ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    var camOk by remember { mutableStateOf(preview || ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> camOk = ok; if (ok) s0?.camera = true }
    val s = remember { LiveSession(ctx, scope).apply { if (preview) { val st = PreviewFlags.sub.takeIf { it in listOf("connecting", "listening", "speaking", "muted", "reconnecting", "camera") } ?: "speaking"
        status = if (st == "muted" || st == "camera") "listening" else st; muted = st == "muted"; camera = st == "camera"
        outLevel = if (st == "speaking") .55f else 0f; inLevel = if (st == "listening" || st == "camera") .5f else 0f
        if (st != "connecting") { seconds = 134; points = 1.34 /* sample data, preview only */
            captions.add(Caption("user", "ناجي، ساعدني أرتّب يومي بكرة", original = "ناجي ساعدني أرتب يومي بكره"))
            if (st != "listening") captions.add(Caption("naje", "أكيد. خلّينا نبدأ بالأهم: شو أول موعد عندك الصبح؟")) } } } }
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
    LaunchedEffect(Unit) { if (!preview) GenPricing.load() }
    DisposableEffect(Unit) { onDispose { VoicePreviewPlayer.stop(); s.stop() } }
    val finish = { VoicePreviewPlayer.stop(); s.stop(); close() }
    val startNow = {
        VoicePreviewPlayer.stop()
        started = true
        val dualCfg = if (voiceMode == "dual") DualSpeakersConfig(speaker1Name, speaker2Name, speaker1Voice, speaker2Voice) else null
        val voicePayload = VoiceChatPayloadState(
            voiceMode = voiceMode,
            voiceTier = voiceTier,
            selectedVoice = selectedStudioVoice,
            speaker1Voice = speaker1Voice,
            speaker2Voice = speaker2Voice,
            speaker1Name = speaker1Name,
            speaker2Name = speaker2Name,
            deliveryStyle = deliveryStyle,
        )
        s.start(voice, persona, dualCfg, tier = voiceTier, delivery = deliveryStyle, voicePayload = voicePayload)
    }
    Dialog(finish, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Round 2 call screen: web-style quiet chrome · orb + one large live line · a single control dock.
        Column(Modifier.fillMaxSize().background(Paper).systemBarsPadding().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                WIconBtn(Icons.Outlined.KeyboardArrowDown, L("تصغير وإنهاء", "Close"), size = 36.dp, glyph = 22.dp, tint = Ink) { finish() }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(L("ناجي", "NAJE"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(if (!started || s.seconds == 0) L("بتنحسب حسب الاستهلاك الفعلي بالثانية", "Billed by actual use, per second")
                        else "%d:%02d  ·  %.1f %s".format(s.seconds / 60, s.seconds % 60, s.points, L("نقطة", "pt")), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    WIconBtn(LuSlidersHorizontal, L("اللوحة الاحترافية للصوت والإخراج", "Voice Studio Settings"), size = 36.dp, glyph = 18.dp, tint = Ink) { showVoiceStudio = true }
                    if (s.low) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(8.dp).clip(CircleShape).background(EndRed).semantics { contentDescription = L("الرصيد قرب يخلص", "Balance almost out") })
                }
            }
            s.insufficient?.let { ins -> InsufficientCard(ins, Modifier.padding(vertical = 6.dp)) }
            if (s.low && s.insufficient == null) Text(L("الرصيد قرب يخلص", "Balance is almost out"), color = EndRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).background(EndRed.copy(alpha = .08f)).padding(12.dp, 5.dp))
            Spacer(Modifier.weight(if (!started) .18f else .5f))
            val small = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 720
            androidx.compose.animation.AnimatedVisibility(started && s.camera) {
                LiveCameraTile({ s.sendImage(it) }, Modifier.padding(bottom = 12.dp).fillMaxWidth(.62f).aspectRatio(3f / 4f), preview) }
            NajeOrb(if (started) (if (s.muted) "muted" else s.status) else "idle", if (s.muted) 0f else s.inLevel, s.outLevel, size = if (s.camera) 96.dp else if (small) (if (started) 180.dp else 112.dp) else if (started) 220.dp else 148.dp)
            val stateLine = when { s.error != null -> s.error!!; !started -> L("اختار صوت ناجي وشخصيته", "Pick NAJE's voice and persona"); s.status == "connecting" -> L("عم يتّصل…", "Connecting…"); s.status == "reconnecting" -> L("الشبكة قطعت، عم نرجع نوصل…", "Network dropped, reconnecting…"); s.status == "speaking" -> L("ناجي عم يحكي", "NAJE is speaking"); s.status == "ended" -> L("خلصت المكالمة", "Call ended"); s.muted -> L("المايك مسكّر", "Mic is off"); else -> L("ناجي سامعك", "NAJE is listening") }
            Text(stateLine, color = if (s.error != null) EndRed else Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
            // Live line: the newest caption, large and centred (previous turn small above it). Captions toggle in the dock.
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.TopCenter) {
                if (started && showCaptions && s.captions.isNotEmpty()) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val last = s.captions.last(); val prev = s.captions.getOrNull(s.captions.lastIndex - 1)
                    if (prev != null) Text(prev.text, color = Muted, fontSize = 13.sp, lineHeight = 20.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    var showOrig by remember(last) { mutableStateOf(false) }
                    Text(if (showOrig) last.original ?: last.text else last.text, color = if (last.role == "naje") Ink else Muted, fontSize = 19.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium, maxLines = 5,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.animateContentSize().then(if (last.original != null) Modifier.clickable { showOrig = !showOrig } else Modifier))
                    if (last.original != null) Text(if (showOrig) L("هاد اللي انسمع · اضغط للتصحيح", "As heard · tap for the fix") else L("ناجي صحّح كلمة · اضغط للأصل", "NAJE fixed a word · tap for the original"),
                        color = W.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
                if (!started) Column(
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
                                voiceMode = nextMode
                                if (nextMode == "dual") showDualSetup = true
                            },
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (IsDark) Color(0xFF131620) else Color(0xFFF8F8FA))
                                .border(1.dp, if (IsDark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(10.dp))
                                .clickable { showVoiceStudio = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = L("اللوحة الاحترافية للصوت والإخراج", "Voice Studio Settings")
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(LuSlidersHorizontal, null, Modifier.size(13.dp), tint = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46))
                            Text(
                                text = L("الإعدادات", "Studio"),
                                color = if (IsDark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    // G5-016: Single voice picker cards OR Dual speakers summary card
                    if (voiceMode == "single") {
                        val catalogVoices = VOICES
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiveVoices.forEach { (id, name) ->
                                val engineId = VoicePreviewPlayer.liveSampleMap[id.lowercase(Locale.ROOT)] ?: id
                                val meta = catalogVoices.firstOrNull { it.id.equals(engineId, ignoreCase = true) }
                                val genderText = if (meta?.gender == "male") L("رجالي", "Male") else L("نسائي", "Female")
                                val toneText = meta?.tone ?: ""
                                val subtitle = if (toneText.isNotEmpty()) "$genderText · $toneText" else genderText
                                VoiceCard(
                                    name = name,
                                    voiceId = engineId,
                                    subtitle = subtitle,
                                    isSelected = voice == id,
                                    isPlaying = VoicePreviewPlayer.playing == id,
                                    onSelect = {
                                        voice = id
                                        selectedStudioVoice = engineId
                                    },
                                    onTogglePlay = { VoicePreviewPlayer.toggle(ctx, id, preview) },
                                    modifier = Modifier.width(204.dp),
                                )
                            }
                        }
                    } else {
                        val dark = IsDark
                        val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
                        val cardBg = if (dark) Color(0xFF131620) else Color(0xFFF8F8FA)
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

                    // Persona selector
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(L("الشخصية", "Persona"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { LivePersonas.forEach { (id, name) ->
                            val on = persona == id
                            Text(name, color = if (on) W.inverse else W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(CircleShape).background(if (on) W.ink else W.canvas).border(1.dp, if (on) W.ink else W.line, CircleShape)
                                    .clickable { persona = id; Prefs.setLivePersona(ctx, id) }.padding(12.dp, 7.dp)) } }
                    }
                }
            }
            if (started && s.status != "ended") { var typed by remember { mutableStateOf("") }
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(CircleShape).border(1.dp, W.line, CircleShape).background(W.canvas).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.text.BasicTextField(typed, { typed = it }, Modifier.weight(1f).padding(vertical = 12.dp), singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp, fontFamily = Cairo), cursorBrush = androidx.compose.ui.graphics.SolidColor(Ink)) { inner ->
                        if (typed.isEmpty()) Text(L("اكتب لناجي بدل ما تحكي…", "Type to NAJE instead…"), color = Muted, fontSize = 14.sp); inner() }
                    Box(Modifier.size(36.dp).clip(CircleShape).background(if (typed.isNotBlank()) W.ink else W.zinc100).clickable(enabled = typed.isNotBlank()) { s.sendText(typed); typed = "" }
                        .semantics { contentDescription = L("إرسال", "Send") }, contentAlignment = Alignment.Center) {
                        Icon(LuArrowUp, null, Modifier.size(18.dp), tint = if (typed.isNotBlank()) W.inverse else W.muted) } } }
            if (!granted && asked) Text(L("المكالمة بدها إذن المايك. فعّله من الإعدادات.", "Calls need microphone access. Turn it on in Settings."), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            if (!started) {
                Box(Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(W.ink).clickable { if (!granted) perm.launch(Manifest.permission.RECORD_AUDIO) else startNow() }, contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(NajeCallWave, null, Modifier.size(18.dp), tint = W.inverse); Spacer(Modifier.width(8.dp))
                        Text(if (granted) L("ابدأ المكالمة", "Start call") else L("اسمح بالمايك وابدأ", "Allow mic and start"), color = W.inverse, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) } }
                Text(L("ناجي بيستخدم المايك وقت المكالمة بس، وما بنخزّن صوتك.", "NAJE uses the mic only during the call. Your voice isn't stored."), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp, bottom = 40.dp))
            } else Row(Modifier.padding(bottom = 16.dp).clip(CircleShape).background(W.zinc100).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                @Composable fun Dock(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, on: Boolean, bg: Color? = null, tint: Color? = null, click: () -> Unit) =
                    Box(Modifier.size(56.dp).clip(CircleShape).background(bg ?: if (on) W.ink else W.canvas).clickable(onClick = click).semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
                        Icon(icon, null, Modifier.size(22.dp), tint = tint ?: if (on) W.inverse else W.ink) }
                Dock(Icons.Outlined.ClosedCaption, if (showCaptions) L("إخفاء الكلام المكتوب", "Hide captions") else L("إظهار الكلام المكتوب", "Show captions"), showCaptions) { showCaptions = !showCaptions }
                Dock(if (s.camera) Icons.Outlined.VideocamOff else Icons.Outlined.Videocam, if (s.camera) L("سكّر الكاميرا", "Camera off") else L("افتح الكاميرا", "Camera on"), s.camera) {
                    if (s.camera) s.camera = false else if (camOk) s.camera = true else camPerm.launch(Manifest.permission.CAMERA) }
                Dock(if (s.muted) Icons.Outlined.MicOff else Icons.Outlined.Mic, if (s.muted) L("شغّل المايك", "Unmute") else L("سكّر المايك", "Mute"), s.muted) { s.toggleMute() }
                Dock(Icons.Outlined.CallEnd, L("إنهاء المكالمة", "End call"), false, bg = EndRed, tint = Color.White) { finish() }
            }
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
        },
        onSwitchToSingle = { voiceMode = "single" },
        preview = preview,
    )
    if (showVoiceStudio) {
        VoiceStudioSettingsDialog(
            voiceMode = voiceMode,
            setVoiceMode = { voiceMode = it },
            voiceTier = voiceTier,
            setVoiceTier = { voiceTier = it },
            selectedVoice = selectedStudioVoice,
            setSelectedVoice = { selectedStudioVoice = it },
            speaker1Name = speaker1Name,
            setSpeaker1Name = { speaker1Name = it },
            speaker1Voice = speaker1Voice,
            setSpeaker1Voice = { speaker1Voice = it },
            speaker2Name = speaker2Name,
            setSpeaker2Name = { speaker2Name = it },
            speaker2Voice = speaker2Voice,
            setSpeaker2Voice = { speaker2Voice = it },
            deliveryStyle = deliveryStyle,
            setDeliveryStyle = { deliveryStyle = it },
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
                Text(
                    text = voiceId,
                    color = if (isSelected) cardFg.copy(alpha = 0.70f) else Color(0xFFA1A1AA),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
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

    val modalBg = if (dark) Color(0xFF131620) else Color.White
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
    val menuBg = if (dark) Color(0xFF131620) else Color.White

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

/**
 * Full-screen Dialog wrapper for VoiceStudioSettingsScreen (G5-008).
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
    Dialog(
        onDismissRequest = onBackToChat,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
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

    val pageBg = if (dark) Color(0xFF0C0D10) else Color.White
    val sectionBg = if (dark) Color(0xFF131620) else Color(0xFFF8F8FA)
    val borderZinc = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val titleColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val mutedColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val primaryBg = if (dark) Color.White else Color(0xFF18181B)
    val primaryFg = if (dark) Color(0xFF18181B) else Color.White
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
                // Top Professional Studio Bar (G5-008)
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
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (voiceTier == "pro") "Naje Voice Pro" else "Naje Voice Core",
                                    color = mutedColor,
                                    fontSize = 12.sp,
                                )
                                Text("·", color = mutedColor, fontSize = 12.sp)
                                Text(
                                    text = if (voiceMode == "dual") {
                                        L(
                                            "حوار ثنائي (${speaker1Name.ifBlank { "عمر" }} / ${speaker2Name.ifBlank { "سارة" }})",
                                            "Dual dialogue (${speaker1Name.ifBlank { "Omar" }} / ${speaker2Name.ifBlank { "Sara" }})"
                                        )
                                    } else {
                                        L("صوت فردي ($selectedVoiceAr)", "Single voice ($selectedVoiceAr)")
                                    },
                                    color = mutedColor,
                                    fontSize = 12.sp,
                                )
                                Text("·", color = mutedColor, fontSize = 12.sp)
                                Text(
                                    text = "${billed.chars} ${L("حرف", "chars")}",
                                    color = mutedColor,
                                    fontSize = 12.sp,
                                )
                                if (approxSec > 0) {
                                    Text("·", color = mutedColor, fontSize = 12.sp)
                                    Text(
                                        text = "≈ $approxSec ${L("ثانية", "sec")}",
                                        color = mutedColor,
                                        fontSize = 12.sp,
                                    )
                                }
                                Text("·", color = mutedColor, fontSize = 12.sp)
                                Text(
                                    text = L(
                                        "التكلفة التقديرية: ${String.format(Locale.US, "%.2f", billed.cost)} نقطة",
                                        "Est. cost: ${String.format(Locale.US, "%.2f", billed.cost)} pts"
                                    ),
                                    color = mutedColor,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    val backButton: @Composable () -> Unit = {
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .pressScale(0.97f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(primaryBg)
                                .clickable(onClick = onBackToChat)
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
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(inputBg)
                                    .border(1.dp, borderZinc, RoundedCornerShape(12.dp))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    "all" to L("الكل", "All"),
                                    "male" to L("رجالي", "Male"),
                                    "female" to L("نسائي", "Female"),
                                ).forEach { (id, label) ->
                                    val on = genderFilter == id
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (on) primaryBg else Color.Transparent)
                                            .clickable { genderFilter = id }
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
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
                                        )
                                    }
                                }
                            }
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
    val sectionBg = if (dark) Color(0xFF131620) else Color(0xFFF8F8FA)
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
    val sectionBg = if (dark) Color(0xFF131620) else Color(0xFFF8F8FA)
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
    val menuBg = if (dark) Color(0xFF131620) else Color.White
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
