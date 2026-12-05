package com.qelva.naje

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/** Parsed server frame from WS /api/stt/stream (nov27-6s). */
sealed class SttServerFrame {
    data class Ready(val sessionId: String, val maxSeconds: Int) : SttServerFrame()
    data class Interim(val text: String, val stability: Double? = null) : SttServerFrame()
    data class Final(val text: String, val languageCode: String? = null) : SttServerFrame()
    data class Usage(val audioSeconds: Int, val points: Double) : SttServerFrame()
    data class Error(val code: String, val messageAr: String, val messageEn: String) : SttServerFrame()
    data class Closed(val reason: String, val audioSeconds: Int, val points: Double, val newBalance: Double?) : SttServerFrame()
}

private val STT_EXTRA_VENDOR_RE = Regex(
    """(?i)\b(speech\.googleapis\.com|google\s+cloud|cloud\s+speech|google|chirp(?:[_\s-]?\d+)?|openai|anthropic|claude|gemini|veo)\b""",
)

/** Scrubs provider/model names from any STT server message before showing to users. */
fun scrubSttVendorNames(raw: String): String =
    STT_EXTRA_VENDOR_RE.replace(brand(raw), "NAJE").replace(Regex("\\s{2,}"), " ").trim()

/** Pure parser for /api/stt/stream JSON messages. */
fun parseSttServerFrame(rawJson: String): SttServerFrame? {
    val j = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
    val type = j.optString("type").lowercase()
    return when {
        type == "ready" -> SttServerFrame.Ready(
            sessionId = j.optString("sessionId"),
            maxSeconds = j.optInt("maxSeconds", 120).coerceIn(1, 120),
        )
        type == "final" || j.optBoolean("final", false) -> {
            val txt = j.optString("text").trim()
            if (txt.isEmpty()) null else SttServerFrame.Final(
                text = txt,
                languageCode = j.optString("languageCode").takeIf { it.isNotBlank() },
            )
        }
        type == "interim" || j.optBoolean("interim", false) -> {
            val txt = j.optString("text").trim()
            val stab = if (j.has("stability") && !j.isNull("stability")) j.optDouble("stability").takeIf { !it.isNaN() } else null
            SttServerFrame.Interim(text = txt, stability = stab)
        }
        type == "usage" -> SttServerFrame.Usage(
            audioSeconds = j.optInt("audioSeconds", 0),
            points = j.optDouble("points", 0.0).takeIf { !it.isNaN() } ?: 0.0,
        )
        type == "error" -> SttServerFrame.Error(
            code = j.optString("code").ifBlank { "server_error" },
            messageAr = scrubSttVendorNames(j.optString("message").ifBlank { "تعذّر الإملاء الصوتي، حاول مجدداً." }),
            messageEn = scrubSttVendorNames(j.optString("message_en").ifBlank { j.optString("message").ifBlank { "Voice dictation failed. Please try again." } }),
        )
        type == "closed" -> SttServerFrame.Closed(
            reason = j.optString("reason"),
            audioSeconds = j.optInt("audioSeconds", 0),
            points = j.optDouble("points", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            newBalance = if (j.has("newBalance") && !j.isNull("newBalance")) j.optDouble("newBalance").takeIf { !it.isNaN() } else null,
        )
        else -> null
    }
}

/** Joins committed text and newly spoken/interim text with clean spacing. */
fun joinDictationText(base: String, addition: String): String {
    val cleanAdd = addition.trim()
    if (cleanAdd.isEmpty()) return base
    if (base.isEmpty()) return cleanAdd
    return if (base.last().isWhitespace()) base + cleanAdd else "$base $cleanAdd"
}

/** Computes normalized RMS amplitude in [0f, 1f] for 16-bit signed little-endian mono PCM. */
fun computePcm16Rms(pcm: ByteArray, length: Int): Float {
    val samples = (length / 2).coerceAtLeast(0)
    if (samples == 0) return 0f
    var sumSq = 0.0
    for (i in 0 until samples) {
        val lo = pcm[i * 2].toInt() and 0xFF
        val hi = pcm[i * 2 + 1].toInt() shl 8
        val sample = (hi or lo).toShort().toDouble() / 32768.0
        sumSq += sample * sample
    }
    return sqrt(sumSq / samples).toFloat().coerceIn(0f, 1f)
}

/**
 * Renders the trailing live interim dictation segment in muted gray inside a Compose TextField,
 * while committed/typed text stays in the normal ink color. Uses OffsetMapping.Identity safely.
 */
class DictationInterimVisualTransformation(
    private val interimStart: Int,
    private val interimColor: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (interimStart < 0 || interimStart >= raw.length) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val styled = buildAnnotatedString {
            if (interimStart > 0) append(raw.substring(0, interimStart))
            withStyle(SpanStyle(color = interimColor)) {
                append(raw.substring(interimStart))
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

/** Maps a server/network STT failure to a localized, vendor-free message (Arabic-first). */
fun formatSttErrorMessage(
    code: String?,
    httpCode: Int?,
    serverAr: String?,
    serverEn: String?,
    throwable: Throwable?,
    en: Boolean,
): String {
    val cleanAr = serverAr?.let { scrubSttVendorNames(it) }?.takeIf { it.isNotBlank() }
    val cleanEn = serverEn?.let { scrubSttVendorNames(it) }?.takeIf { it.isNotBlank() }
    return when {
        code == "insufficient_balance" || httpCode == 402 ->
            if (en) (cleanEn ?: "Not enough points for voice dictation.") else (cleanAr ?: "رصيدك غير كافٍ للإملاء الصوتي.")
        code == "unauthenticated" || httpCode == 401 ->
            if (en) (cleanEn ?: "Please sign in to use voice dictation.") else (cleanAr ?: "يرجى تسجيل الدخول لاستخدام الإملاء الصوتي.")
        code == "account_blocked" || code == "scope_denied" || httpCode == 403 ->
            if (en) (cleanEn ?: "Voice dictation is not available on this account.") else (cleanAr ?: "الإملاء الصوتي غير متاح لهذا الحساب.")
        code == "rate_limited" || code == "concurrent_limit" || httpCode == 429 ->
            if (en) (cleanEn ?: "Too many requests. Please try again in a moment.") else (cleanAr ?: "تجاوزت الحد المسموح، حاول مجدداً بعد لحظات.")
        code == "max_duration" ->
            if (en) (cleanEn ?: "Reached maximum dictation length.") else (cleanAr ?: "تم الوصول للحد الأقصى لمدة الإملاء الصوتي.")
        code == "service_unavailable" || code == "unavailable" || httpCode == 404 || httpCode == 503 ->
            if (en) (cleanEn ?: "Voice dictation is temporarily unavailable.") else (cleanAr ?: "خدمة الإملاء الصوتي غير متاحة حالياً.")
        throwable is UnknownHostException || throwable is ConnectException || throwable is SocketTimeoutException || throwable is IOException ->
            if (en) "No internet connection. Check your network and try again." else "لا يوجد اتصال بالإنترنت، تأكد من الشبكة وحاول مجدداً."
        else ->
            if (en) (cleanEn ?: "Voice dictation failed. Please try again.") else (cleanAr ?: "تعذّر الإملاء الصوتي، حاول مجدداً.")
    }
}

/**
 * Low-level streaming STT session: records 16 kHz LINEAR16 mono PCM via AudioRecord,
 * streams binary frames to WS `/api/stt/stream`, detects speech/silence, and emits interim/final text.
 */
class NajeSttStreamClient(
    private val ctx: Context,
    private val scope: CoroutineScope,
    private val silenceAfterSpeechMs: Long = 2200L,
    private val initialSilenceTimeoutMs: Long = 6000L,
    private val maxDurationMs: Long = 119_000L,
    private val onState: (active: Boolean, connecting: Boolean) -> Unit = { _, _ -> },
    private val onLevel: (Float) -> Unit = {},
    private val onInterim: (String) -> Unit = {},
    private val onFinal: (String) -> Unit = {},
    private val onError: (errMsg: String, lostTranscript: String) -> Unit = { _, _ -> },
    private val onEnded: (hadTranscript: Boolean) -> Unit = {},
) {
    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val CHUNK_BYTES = 1600 // 50 ms @ 16 kHz PCM16 mono (<= 16 KiB gRPC limit)
        const val SPEECH_RMS_THRESHOLD = 0.015f
        private const val END_DRAIN_MS = 1800L
    }

    private var ws: WebSocket? = null
    private var recorder: AudioRecord? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null
    private var recordJob: Job? = null
    private var drainJob: Job? = null
    private var connectJob: Job? = null

    private val running = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)
    private val endedNotified = AtomicBoolean(false)

    @Volatile private var hasReceivedTranscript = false
    @Volatile private var lastInterim = ""

    val isActive: Boolean get() = running.get()

    @SuppressLint("MissingPermission")
    fun start(language: String = if (Lang.en) "en-US" else "ar-PS") {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onError(if (Lang.en) "Allow microphone permission from Settings." else "لازم تسمح للميكروفون من الإعدادات.", "")
            return
        }
        if (!Net.online) {
            onError(if (Lang.en) "No internet connection." else "لا يوجد اتصال بالإنترنت.", "")
            return
        }
        if (!running.compareAndSet(false, true)) return
        stopping.set(false)
        endedNotified.set(false)
        hasReceivedTranscript = false
        lastInterim = ""

        scope.launch(Dispatchers.Main.immediate) { onState(true, true) }

        connectJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = Backend.sttSocket(object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        if (!running.get()) {
                            webSocket.close(1000, "cancelled")
                            return
                        }
                        val startFrame = JSONObject()
                            .put("type", "start")
                            .put("language", language)
                            .put("sampleRateHertz", SAMPLE_RATE_HZ)
                        webSocket.send(startFrame.toString())
                        scope.launch(Dispatchers.Main.immediate) {
                            if (running.get() && !stopping.get()) onState(true, false)
                        }
                        startAudioCapture(webSocket)
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        when (val frame = parseSttServerFrame(text)) {
                            is SttServerFrame.Ready -> {
                                scope.launch(Dispatchers.Main.immediate) {
                                    if (running.get() && !stopping.get()) onState(true, false)
                                }
                            }
                            is SttServerFrame.Interim -> {
                                if (frame.text.isNotEmpty()) {
                                    hasReceivedTranscript = true
                                    lastInterim = frame.text
                                    scope.launch(Dispatchers.Main.immediate) { onInterim(frame.text) }
                                }
                            }
                            is SttServerFrame.Final -> {
                                if (frame.text.isNotEmpty()) {
                                    hasReceivedTranscript = true
                                    lastInterim = ""
                                    scope.launch(Dispatchers.Main.immediate) {
                                        onInterim("")
                                        onFinal(frame.text)
                                    }
                                }
                            }
                            is SttServerFrame.Error -> {
                                val isLimit = frame.code == "max_duration"
                                val msg = formatSttErrorMessage(
                                    code = frame.code,
                                    httpCode = null,
                                    serverAr = frame.messageAr,
                                    serverEn = frame.messageEn,
                                    throwable = null,
                                    en = Lang.en,
                                )
                                // On max_duration, keep pending interim if any; on hard error, clear interim only (keep typed text).
                                finalizeAndClose(promoteInterim = isLimit, errorToast = msg)
                            }
                            is SttServerFrame.Closed -> {
                                finalizeAndClose(promoteInterim = true, errorToast = null)
                            }
                            is SttServerFrame.Usage, null -> Unit
                        }
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        webSocket.close(1000, null)
                        finalizeAndClose(promoteInterim = true, errorToast = null)
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        finalizeAndClose(promoteInterim = true, errorToast = null)
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (stopping.get() && response == null) {
                            // Socket dropped after we already sent {"type":"end"} — promote any interim cleanly without error toast.
                            finalizeAndClose(promoteInterim = true, errorToast = null)
                            return
                        }
                        val body = runCatching { response?.body?.string().orEmpty() }.getOrDefault("")
                        val errObj = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()
                        if (response?.code == 402 && errObj != null) {
                            Insufficient.parse(errObj)?.let { PayGate.reason = it }
                        }
                        val msg = formatSttErrorMessage(
                            code = errObj?.optString("code")?.takeIf { it.isNotBlank() },
                            httpCode = response?.code,
                            serverAr = errObj?.optString("message")?.takeIf { it.isNotBlank() },
                            serverEn = errObj?.optString("message_en")?.takeIf { it.isNotBlank() },
                            throwable = t,
                            en = Lang.en,
                        )
                        finalizeAndClose(promoteInterim = false, errorToast = msg)
                    }
                })
                ws = socket
            } catch (e: Throwable) {
                val apiErr = e as? ApiError
                val msg = formatSttErrorMessage(
                    code = apiErr?.errorCode,
                    httpCode = apiErr?.code?.takeIf { it > 0 },
                    serverAr = apiErr?.message,
                    serverEn = apiErr?.message,
                    throwable = e,
                    en = Lang.en,
                )
                finalizeAndClose(promoteInterim = false, errorToast = msg)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudioCapture(socket: WebSocket) {
        if (recordJob?.isActive == true || !running.get() || stopping.get()) return
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            finalizeAndClose(
                promoteInterim = false,
                errorToast = if (Lang.en) "Microphone unavailable on this device." else "الميكروفون غير متاح على هذا الجهاز.",
            )
            return
        }
        val bufBytes = maxOf(minBuf * 2, CHUNK_BYTES * 4)
        var rec = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufBytes,
            )
        }.getOrNull()
        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { rec?.release() }
            rec = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufBytes,
                )
            }.getOrNull()
        }
        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { rec?.release() }
            finalizeAndClose(
                promoteInterim = false,
                errorToast = if (Lang.en) "Couldn't open the microphone." else "ما قدرنا نفتح الميكروفون.",
            )
            return
        }
        recorder = rec
        runCatching {
            if (NoiseSuppressor.isAvailable()) ns = NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true }
            if (AutomaticGainControl.isAvailable()) agc = AutomaticGainControl.create(rec.audioSessionId)?.apply { enabled = true }
        }
        try {
            rec.startRecording()
        } catch (_: Throwable) {
            releaseAudio()
            finalizeAndClose(
                promoteInterim = false,
                errorToast = if (Lang.en) "Couldn't start recording." else "ما قدرنا نبدأ التسجيل.",
            )
            return
        }

        recordJob = scope.launch(Dispatchers.IO) {
            val pcm = ByteArray(CHUNK_BYTES)
            val startedAt = System.currentTimeMillis()
            var lastVoiceAt = startedAt
            var heardSpeech = false
            var consecutiveSpeech = 0

            while (isActive && running.get() && !stopping.get()) {
                val n = try {
                    rec.read(pcm, 0, pcm.size)
                } catch (_: Throwable) {
                    -1
                }
                if (n < 0) break
                if (n == 0) continue

                val rms = computePcm16Rms(pcm, n)
                val level = (rms * 6.5f).coerceIn(0f, 1f)
                scope.launch(Dispatchers.Main.immediate) { onLevel(level) }

                val now = System.currentTimeMillis()
                if (rms >= SPEECH_RMS_THRESHOLD) {
                    consecutiveSpeech++
                    if (consecutiveSpeech >= 2) {
                        heardSpeech = true
                        lastVoiceAt = now
                    }
                } else {
                    consecutiveSpeech = 0
                }

                val sent = runCatching { socket.send(pcm.copyOf(n).toByteString()) }.getOrDefault(false)
                if (!sent) break

                val elapsed = now - startedAt
                if (elapsed >= maxDurationMs) {
                    stop()
                    break
                }
                val silenceElapsed = now - lastVoiceAt
                val activeSpeech = heardSpeech || hasReceivedTranscript
                if (activeSpeech && silenceElapsed >= silenceAfterSpeechMs) {
                    stop()
                    break
                }
                if (!activeSpeech && silenceElapsed >= initialSilenceTimeoutMs) {
                    stop()
                    break
                }
            }
        }
    }

    /** Stops recording gracefully, asks server to flush final transcript, then closes. */
    fun stop() {
        if (!running.get()) return
        if (!stopping.compareAndSet(false, true)) return
        releaseAudio()
        scope.launch(Dispatchers.Main.immediate) { onLevel(0f) }
        val socket = ws
        if (socket != null) {
            runCatching { socket.send(JSONObject().put("type", "end").toString()) }
            drainJob?.cancel()
            drainJob = scope.launch(Dispatchers.IO) {
                delay(END_DRAIN_MS)
                finalizeAndClose(promoteInterim = true, errorToast = null)
            }
        } else {
            finalizeAndClose(promoteInterim = true, errorToast = null)
        }
    }

    /** Hard cancel (e.g. composable disposed). Does not emit error toasts. */
    fun cancel() {
        stopping.set(true)
        running.set(false)
        connectJob?.cancel(); connectJob = null
        drainJob?.cancel(); drainJob = null
        releaseAudio()
        runCatching { ws?.close(1000, "cancelled") }
        ws = null
        lastInterim = ""
        scope.launch(Dispatchers.Main.immediate) {
            onLevel(0f)
            onInterim("")
            onState(false, false)
        }
    }

    private fun releaseAudio() {
        recordJob?.cancel()
        recordJob = null
        runCatching { ns?.release() }; ns = null
        runCatching { agc?.release() }; agc = null
        val r = recorder
        recorder = null
        if (r != null) {
            runCatching { r.stop() }
            runCatching { r.release() }
        }
    }

    private fun finalizeAndClose(promoteInterim: Boolean, errorToast: String?) {
        @Suppress("UNUSED_VARIABLE")
        val wasRunning = running.getAndSet(false)
        stopping.set(true)
        drainJob?.cancel(); drainJob = null
        connectJob?.cancel(); connectJob = null
        releaseAudio()
        val socket = ws
        ws = null
        runCatching { socket?.close(1000, "done") }

        val leftover = if (promoteInterim) lastInterim.trim() else ""
        // Transcript that would be lost on the error path (never promoted via onFinal): handed to onError directly.
        val lostOnError = if (!promoteInterim) lastInterim.trim() else ""
        lastInterim = ""
        val hadAny = hasReceivedTranscript || leftover.isNotEmpty()

        // Single gate: exactly one racing thread delivers the end callbacks.
        if (!endedNotified.compareAndSet(false, true)) return

        scope.launch(Dispatchers.Main.immediate) {
            onLevel(0f)
            onInterim("")
            if (leftover.isNotEmpty()) {
                onFinal(leftover)
            }
            onState(false, false)
            if (!errorToast.isNullOrBlank()) {
                onError(errorToast, lostOnError)
            }
            onEnded(hadAny)
        }
    }
}

/**
 * High-level Compose dictation controller shared by WebChatScreen and ChatScreen.
 * Streams 16 kHz mono PCM to `/api/stt/stream`, displays live gray interim text inside the composer,
 * commits final text directly into the composer, and preserves all previously typed text on error.
 */
@Stable
class NajeDictationState(
    private val ctx: Context,
    private val scope: CoroutineScope,
    private val getInput: () -> String,
    private val setInput: (String) -> Unit,
    private val requestPermission: () -> Unit,
) {
    var active by mutableStateOf(false)
        private set
    var connecting by mutableStateOf(false)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    var interimText by mutableStateOf("")
        private set
    var lang by mutableStateOf(if (Lang.en) "en-US" else "ar-PS")
        private set
    /** Localized dictation failure, already scrubbed of provider names. */
    var error by mutableStateOf<String?>(null)
        private set
    /** Transcript kept when dictation fails or the app goes to the background. */
    var draft by mutableStateOf<String?>(null)
        private set

    private var client: NajeSttStreamClient? = null
    private var gotErrorInSession = false

    fun toggle() {
        if (active) {
            stop()
        } else {
            start()
        }
    }

    fun start() {
        if (active) return
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermission()
            return
        }
        startWithPermission()
    }

    internal fun startWithPermission() {
        if (active) return
        if (!Net.online) {
            Toast.makeText(
                ctx,
                if (Lang.en) "No internet connection." else "لا يوجد اتصال بالإنترنت.",
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        gotErrorInSession = false
        error = null
        interimText = ""
        val c = NajeSttStreamClient(
            ctx = ctx,
            scope = scope,
            onState = { isAct, isConn ->
                active = isAct
                connecting = isConn
            },
            onLevel = { level = it },
            onInterim = { txt -> interimText = txt },
            onFinal = { finalTxt ->
                if (finalTxt.isNotBlank()) {
                    setInput(joinDictationText(getInput(), finalTxt))
                }
            },
            onError = { errMsg, lostTranscript ->
                gotErrorInSession = true
                // Keep everything spoken so far as a recoverable draft; never drop the transcript.
                // lostTranscript carries the last interim that finalizeAndClose already cleared.
                val keep = joinDictationText(getInput(), lostTranscript.ifBlank { interimText })
                if (keep.isNotBlank()) {
                    setInput(keep)
                    draft = keep
                }
                interimText = ""
                error = errMsg
                Toast.makeText(ctx, errMsg, Toast.LENGTH_SHORT).show()
            },
            onEnded = { hadTranscript ->
                if (!hadTranscript && !gotErrorInSession) {
                    Toast.makeText(
                        ctx,
                        if (Lang.en) "No speech detected." else "لم يُلتقط صوت.",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        )
        client = c
        c.start(language = lang)
    }

    fun stop() {
        client?.stop()
    }

    /** Commits any pending interim text immediately and stops recording (e.g. when user taps Send). */
    fun commitAndStop(): String {
        val pending = interimText.trim()
        interimText = ""
        error = null
        draft = null
        client?.cancel()
        client = null
        active = false
        connecting = false
        level = 0f
        if (pending.isNotEmpty()) {
            val merged = joinDictationText(getInput(), pending)
            setInput(merged)
            return merged
        }
        return getInput()
    }

    fun cancel() {
        interimText = ""
        error = null
        draft = null
        client?.cancel()
        client = null
        active = false
        connecting = false
        level = 0f
    }

    /** Trial: continue the interrupted dictation from the draft. */
    fun resumeDraft() {
        draft = null
        error = null
        if (getInput().isBlank()) return
        start()
    }

    fun dismissDraft() {
        draft = null
        error = null
    }

    fun retry() {
        error = null
        start()
    }

    /** Called on ON_STOP: keep the transcript instead of silently losing it. */
    fun saveDraftOnBackground() {
        if (!active && interimText.isBlank()) return
        val keep = joinDictationText(getInput(), interimText)
        if (keep.isNotBlank()) {
            setInput(keep)
            draft = keep
        }
        interimText = ""
        client?.cancel()
        client = null
        active = false
        connecting = false
        level = 0f
    }

    fun toggleLanguage() {
        lang = if (lang.startsWith("ar", ignoreCase = true)) "en-US" else "ar-PS"
        val isAr = lang.startsWith("ar", ignoreCase = true)
        Toast.makeText(
            ctx,
            if (Lang.en) "Dictation: ${if (isAr) "Arabic" else "English"}" else "الإملاء: ${if (isAr) "عربي" else "إنجليزي"}",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

@Composable
fun rememberNajeDictation(
    input: String,
    onInput: (String) -> Unit,
): NajeDictationState {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestInput by rememberUpdatedState(input)
    val latestOnInput by rememberUpdatedState(onInput)

    var holderRef by remember { mutableStateOf<NajeDictationState?>(null) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            holderRef?.startWithPermission()
        } else {
            Toast.makeText(
                ctx,
                if (Lang.en) "Allow microphone permission from Settings." else "لازم تسمح للميكروفون من الإعدادات.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val state = remember(ctx, scope) {
        NajeDictationState(
            ctx = ctx,
            scope = scope,
            getInput = { latestInput },
            setInput = { latestOnInput(it) },
            requestPermission = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) },
        )
    }
    holderRef = state

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(state, lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) state.saveDraftOnBackground()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            state.cancel()
        }
    }
    return state
}
