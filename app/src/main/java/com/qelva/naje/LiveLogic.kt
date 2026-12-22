package com.qelva.naje

import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Live-call helpers extracted so session, billing, and UI policy can be unit-tested
 * without spinning up [LiveSession] audio or a WebSocket.
 */

/** Android `JSONObject.optString` returns the literal `"null"` for JSON null; this does not. */
internal fun JSONObject.optStr(key: String, fallback: String = ""): String {
    if (!has(key) || isNull(key)) return fallback
    val value = opt(key) ?: return fallback
    if (value == JSONObject.NULL) return fallback
    val text = value.toString()
    return if (text.isEmpty()) fallback else text
}

internal data class CapsSnapshot(
    val live: Boolean,
    val learn: Boolean,
    val build: Boolean,
    val forms: Boolean,
    val bots: Boolean,
    val botsCompute: Boolean,
)

internal fun capsFromCapabilitiesJson(j: JSONObject): CapsSnapshot = CapsSnapshot(
    live = j.optBoolean("live"),
    learn = j.optBoolean("learn"),
    build = j.optBoolean("build"),
    forms = j.optBoolean("askForms", true),
    bots = j.optBoolean("bots"),
    botsCompute = j.optBoolean("botsCompute"),
)

/** One-shot / retry gate: `loaded` flips true only after a successful capabilities payload. */
internal class CapsLoadGate {
    @Volatile var loaded: Boolean = false
        private set
    private val loading = AtomicBoolean(false)

    fun tryBegin(force: Boolean = false): Boolean {
        if (loaded && !force) return false
        return loading.compareAndSet(false, true)
    }

    fun complete(success: Boolean) {
        if (success) loaded = true
        loading.set(false)
    }

    fun resetForTest() {
        loaded = false
        loading.set(false)
    }
}

internal enum class LiveMicReadAction { Process, YieldEmpty, Backoff, Abort }

/** Matches `android.media.AudioRecord` error codes (kept numeric so tests stay off-device). */
internal object LiveMicRead {
    const val ERROR = -1
    const val ERROR_BAD_VALUE = -2
    const val ERROR_INVALID_OPERATION = -3
    const val ERROR_DEAD_OBJECT = -6
}

internal fun classifyAudioRecordRead(n: Int): LiveMicReadAction = when {
    n > 0 -> LiveMicReadAction.Process
    n == 0 -> LiveMicReadAction.YieldEmpty
    n == LiveMicRead.ERROR_DEAD_OBJECT || n == LiveMicRead.ERROR_INVALID_OPERATION -> LiveMicReadAction.Abort
    else -> LiveMicReadAction.Backoff
}

internal fun liveShouldAbortOnReadErrors(action: LiveMicReadAction, consecutiveErrors: Int): Boolean =
    action == LiveMicReadAction.Abort || (action == LiveMicReadAction.Backoff && consecutiveErrors >= 25)

internal fun liveIsCurrentSocket(eventSocket: Any?, currentSocket: Any?): Boolean =
    eventSocket != null && eventSocket === currentSocket

internal fun liveShouldQuietReconnect(
    status: String,
    retries: Int,
    responseNull: Boolean,
    endedInsufficientBalance: Boolean = false,
): Boolean =
    !endedInsufficientBalance &&
        status in listOf("listening", "thinking", "speaking", "ptt_idle", "muted") &&
        retries < 1 &&
        responseNull

internal fun liveConnectTimeoutApplies(status: String): Boolean =
    status == "connecting" || status == "reconnecting"

internal fun liveTickSecondsWhile(status: String): Boolean =
    status !in listOf("ended", "connecting", "reconnecting")

internal data class LiveMeterReading(val seconds: Int, val points: Double)

/**
 * Every `/api/live` reconnect opens a new server metered session starting at 0 s / 0 pts,
 * so the total shown to the user is always the pre-reconnect carry plus the current session's meter.
 */
internal fun liveMeterAfterReconnect(
    priorSeconds: Int,
    priorPoints: Double,
    incomingSeconds: Int,
    incomingPoints: Double,
): LiveMeterReading = LiveMeterReading(
    seconds = priorSeconds + incomingSeconds.coerceAtLeast(0),
    points = priorPoints + incomingPoints.coerceAtLeast(0.0),
)

/**
 * Pure credit summary line for both voice-call screens (2 decimals, Locale.US digits).
 * When [remaining] is null (offline / older server), omits the "Left" / "المتبقي" segment.
 */
internal fun liveCallCreditLine(
    points: Double,
    remaining: Double?,
    low: Boolean,
    en: Boolean,
): String {
    val safeUsed = if (points.isFinite() && points > 0.0) points else 0.0
    val usedStr = String.format(Locale.US, "%.2f", safeUsed)
    val safeRem = remaining?.takeIf { it.isFinite() }?.coerceAtLeast(0.0)
    if (safeRem != null) {
        val remStr = String.format(Locale.US, "%.2f", safeRem)
        return Loc.pick("المستهلك $usedStr · المتبقي $remStr نقطة", "Used $usedStr · Left $remStr pts", en)
    }
    return Loc.pick("المستهلك $usedStr نقطة", "Used $usedStr pts", en)
}

/**
 * Live `/api/live` already streams STT captions over the socket. Extra HTTP POSTs of the
 * full PCM snapshot are only for a future HTTP-only fallback (no WebSocket and not reconnecting).
 */
internal fun liveShouldHttpTranscriptPreview(wsConnected: Boolean, status: String = "listening"): Boolean =
    !wsConnected && status !in listOf("ended", "connecting", "reconnecting", "speaking")

internal data class PreviewRequestDecision(val startNow: Boolean, val queueFinal: Boolean)

internal fun decideTranscriptPreviewRequest(inFlight: Boolean, isFinal: Boolean): PreviewRequestDecision = when {
    !inFlight -> PreviewRequestDecision(startNow = true, queueFinal = false)
    isFinal -> PreviewRequestDecision(startNow = false, queueFinal = true)
    else -> PreviewRequestDecision(startNow = false, queueFinal = false)
}

internal fun resolveLiveEngineVoice(pickerVoiceId: String, selectedStudioVoice: String): String {
    val studio = selectedStudioVoice.trim()
    if (studio.isNotBlank()) {
        LiveVoices.firstOrNull {
            it.engineVoice.equals(studio, ignoreCase = true) || it.id.equals(studio, ignoreCase = true)
        }?.engineVoice?.let { return it }
        return studio
    }
    return LiveVoices.firstOrNull { it.id.equals(pickerVoiceId, ignoreCase = true) }?.engineVoice
        ?: pickerVoiceId.ifBlank { "Puck" }
}

internal fun livePttPressShouldStart(isPttMode: Boolean, isMicMuted: Boolean, isSpeaking: Boolean): Boolean =
    isPttMode && !isMicMuted && !isSpeaking

internal fun livePttTapShouldFire(isPttMode: Boolean, isMicMuted: Boolean, isSpeaking: Boolean): Boolean =
    !isPttMode || isMicMuted || isSpeaking

internal fun liveShouldEndOnBackground(isOnStop: Boolean, started: Boolean, preview: Boolean): Boolean =
    isOnStop && started && !preview

/** Screen capture needs MediaProjection + a mediaProjection FGS; v1 is foreground-only. */
internal const val LIVE_SCREEN_SHARE_IMPLEMENTED = false
