package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiveLogicTest {

    @Test
    fun optStrUsesFallbackWhenJsonNull() {
        val j = JSONObject().put("rawTranscript", JSONObject.NULL).put("correctedTranscript", "مرحبا")
        assertEquals("null", j.optString("rawTranscript"))
        assertEquals("", j.optStr("rawTranscript"))
        assertEquals("مرحبا", j.optStr("correctedTranscript"))
        assertEquals("fallback", JSONObject().optStr("missing", "fallback"))
        assertEquals("صار خطأ.", JSONObject().put("message", JSONObject.NULL).optStr("message", "صار خطأ."))
    }

    @Test
    fun capsFromCapabilitiesJsonReadsFlags() {
        val snap = capsFromCapabilitiesJson(
            JSONObject()
                .put("live", true)
                .put("learn", true)
                .put("build", false)
                .put("bots", true)
                .put("botsCompute", false),
        )
        assertTrue(snap.live)
        assertTrue(snap.learn)
        assertFalse(snap.build)
        assertTrue(snap.forms)
        assertTrue(snap.bots)
        assertFalse(snap.botsCompute)
    }

    @Test
    fun capsLoadGateStaysUnloadedOnFailureAndRetries() {
        val gate = CapsLoadGate()
        assertTrue(gate.tryBegin())
        assertFalse(gate.tryBegin())
        gate.complete(success = false)
        assertFalse(gate.loaded)
        assertTrue(gate.tryBegin())
        gate.complete(success = true)
        assertTrue(gate.loaded)
        assertFalse(gate.tryBegin())
        assertTrue(gate.tryBegin(force = true))
        gate.complete(success = true)
    }

    @Test
    fun classifyAudioRecordReadStopsOnDeadMic() {
        assertEquals(LiveMicReadAction.Process, classifyAudioRecordRead(640))
        assertEquals(LiveMicReadAction.YieldEmpty, classifyAudioRecordRead(0))
        assertEquals(LiveMicReadAction.Abort, classifyAudioRecordRead(LiveMicRead.ERROR_DEAD_OBJECT))
        assertEquals(LiveMicReadAction.Abort, classifyAudioRecordRead(LiveMicRead.ERROR_INVALID_OPERATION))
        assertEquals(LiveMicReadAction.Backoff, classifyAudioRecordRead(LiveMicRead.ERROR))
        assertEquals(LiveMicReadAction.Backoff, classifyAudioRecordRead(LiveMicRead.ERROR_BAD_VALUE))
        assertTrue(liveShouldAbortOnReadErrors(LiveMicReadAction.Abort, 0))
        assertFalse(liveShouldAbortOnReadErrors(LiveMicReadAction.Backoff, 24))
        assertTrue(liveShouldAbortOnReadErrors(LiveMicReadAction.Backoff, 25))
        assertFalse(liveShouldAbortOnReadErrors(LiveMicReadAction.Process, 100))
    }

    @Test
    fun reconnectIgnoresStaleSocketsAndTimesOutWhileReconnecting() {
        val live = Any()
        val stale = Any()
        assertTrue(liveIsCurrentSocket(live, live))
        assertFalse(liveIsCurrentSocket(stale, live))
        assertFalse(liveIsCurrentSocket(stale, null))
        assertTrue(liveShouldQuietReconnect("listening", 0, true))
        assertFalse(liveShouldQuietReconnect("listening", 1, true))
        assertFalse(liveShouldQuietReconnect("listening", 0, false))
        assertFalse(liveShouldQuietReconnect("connecting", 0, true))
        assertTrue(liveConnectTimeoutApplies("connecting"))
        assertTrue(liveConnectTimeoutApplies("reconnecting"))
        assertFalse(liveConnectTimeoutApplies("listening"))
        assertFalse(liveTickSecondsWhile("reconnecting"))
        assertFalse(liveTickSecondsWhile("connecting"))
        assertTrue(liveTickSecondsWhile("listening"))
    }

    @Test
    fun meterAfterReconnectKeepsPriorSecondsAndPoints() {
        val first = liveMeterAfterReconnect(90, 1.5, 0, 0.0)
        assertEquals(90, first.seconds)
        assertEquals(1.5, first.points, 0.0001)

        val growing = liveMeterAfterReconnect(90, 1.5, 12, 0.2)
        assertEquals(102, growing.seconds)
        assertEquals(1.7, growing.points, 0.0001)

        // New metered session eventually exceeds pre-reconnect seconds; total must keep adding, never jump back.
        val pastPrior = liveMeterAfterReconnect(10, 0.1, 40, 0.8)
        assertEquals(50, pastPrior.seconds)
        assertEquals(0.9, pastPrior.points, 0.0001)

        // No prior reconnect: carry is 0 so incoming meter is returned unchanged.
        val noReconnect = liveMeterAfterReconnect(0, 0.0, 40, 0.8)
        assertEquals(40, noReconnect.seconds)
        assertEquals(0.8, noReconnect.points, 0.0001)
    }

    @Test
    fun httpTranscriptPreviewIsSkippedWhenWebsocketIsLiveOrReconnecting() {
        assertFalse(liveShouldHttpTranscriptPreview(wsConnected = true))
        assertFalse(liveShouldHttpTranscriptPreview(wsConnected = false, status = "reconnecting"))
        assertFalse(liveShouldHttpTranscriptPreview(wsConnected = false, status = "connecting"))
        assertFalse(liveShouldHttpTranscriptPreview(wsConnected = false, status = "ended"))
        assertTrue(liveShouldHttpTranscriptPreview(wsConnected = false, status = "listening"))
    }

    @Test
    fun finalPreviewQueuesWhenAPartialRequestIsInFlight() {
        assertEquals(PreviewRequestDecision(startNow = true, queueFinal = false), decideTranscriptPreviewRequest(false, false))
        assertEquals(PreviewRequestDecision(startNow = true, queueFinal = false), decideTranscriptPreviewRequest(false, true))
        assertEquals(PreviewRequestDecision(startNow = false, queueFinal = false), decideTranscriptPreviewRequest(true, false))
        assertEquals(PreviewRequestDecision(startNow = false, queueFinal = true), decideTranscriptPreviewRequest(true, true))
    }

    @Test
    fun resolveLiveEngineVoicePrefersStudioSelection() {
        assertEquals("Aoede", resolveLiveEngineVoice("Ara", "Aoede"))
        assertEquals("Zephyr", resolveLiveEngineVoice("Ara", "Zephyr"))
        assertEquals("Zephyr", resolveLiveEngineVoice("Ara", ""))
        assertEquals("Puck", resolveLiveEngineVoice("Sol", ""))
        assertEquals("Puck", resolveLiveEngineVoice("", ""))
    }

    @Test
    fun pttPressAndTapGatesMatchStatusPill() {
        assertTrue(livePttPressShouldStart(isPttMode = true, isMicMuted = false, isSpeaking = false))
        assertFalse(livePttPressShouldStart(isPttMode = true, isMicMuted = true, isSpeaking = false))
        assertFalse(livePttPressShouldStart(isPttMode = true, isMicMuted = false, isSpeaking = true))
        assertFalse(livePttPressShouldStart(isPttMode = false, isMicMuted = false, isSpeaking = false))
        assertTrue(livePttTapShouldFire(isPttMode = false, isMicMuted = false, isSpeaking = false))
        assertTrue(livePttTapShouldFire(isPttMode = true, isMicMuted = true, isSpeaking = false))
        assertFalse(livePttTapShouldFire(isPttMode = true, isMicMuted = false, isSpeaking = false))
    }

    @Test
    fun callEndsOnStopOnlyWhenStartedAndNotPreview() {
        assertTrue(liveShouldEndOnBackground(isOnStop = true, started = true, preview = false))
        assertFalse(liveShouldEndOnBackground(isOnStop = true, started = true, preview = true))
        assertFalse(liveShouldEndOnBackground(isOnStop = true, started = false, preview = false))
        assertFalse(liveShouldEndOnBackground(isOnStop = false, started = true, preview = false))
    }

    @Test
    fun screenShareIsNotOfferedUntilMediaProjectionExists() {
        assertFalse(LIVE_SCREEN_SHARE_IMPLEMENTED)
    }

    @Test
    fun voiceChatPayloadKeepsStudioVoiceAndTier() {
        val payload = buildVoiceChatPayload(
            VoiceChatPayloadState(
                voiceMode = "single",
                voiceTier = "pro",
                selectedVoice = "Aoede",
                deliveryStyle = "calm",
            ),
        )
        assertEquals("Aoede", payload.getString("selectedVoice"))
        assertEquals("pro", payload.getString("voiceTier"))
        assertEquals("calm", payload.getString("deliveryStyle"))
    }

    @Test
    fun liveCallCreditLineFormatsArEnRemainingNullLowAndLocaleUsDigits() {
        val prevLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals("المستهلك 0.35 · المتبقي 1.55 نقطة", liveCallCreditLine(0.35, 1.55, low = false, en = false))
            assertEquals("Used 0.35 · Left 1.55 pts", liveCallCreditLine(0.35, 1.55, low = false, en = true))
            assertEquals("المستهلك 0.35 · المتبقي 0.10 نقطة", liveCallCreditLine(0.35, 0.1, low = true, en = false))
            assertEquals("Used 0.35 · Left 0.10 pts", liveCallCreditLine(0.35, 0.1, low = true, en = true))
            // Offline / older server: no remaining field -> omit "Left" / "المتبقي" segment.
            assertEquals("المستهلك 0.35 نقطة", liveCallCreditLine(0.35, null, low = false, en = false))
            assertEquals("Used 0.35 pts", liveCallCreditLine(0.35, null, low = true, en = true))
            // NaN / negative clamped cleanly to 0.00
            assertEquals("Used 0.00 · Left 0.00 pts", liveCallCreditLine(Double.NaN, -1.5, low = false, en = true))
            assertEquals("Used 0.00 pts", liveCallCreditLine(-0.2, Double.POSITIVE_INFINITY, low = false, en = true))
        } finally {
            Locale.setDefault(prevLocale)
        }
    }

    @Test
    fun parseLiveMeterFrameHandlesOldAndNewPayloads() {
        val oldFrame = parseLiveMeterFrame(
            JSONObject().put("type", "meter").put("seconds", 30).put("points", 0.35),
        )
        assertEquals(30, oldFrame.seconds)
        assertEquals(0.35, oldFrame.points, 1e-9)
        assertNull(oldFrame.balancePoints)
        assertNull(oldFrame.pointsPerMinute)

        val newFrame = parseLiveMeterFrame(
            JSONObject()
                .put("type", "meter")
                .put("seconds", 40)
                .put("points", 0.48)
                .put("balance_points", 1.55)
                .put("points_per_minute", 0.72),
        )
        assertEquals(40, newFrame.seconds)
        assertEquals(0.48, newFrame.points, 1e-9)
        assertEquals(1.55, newFrame.balancePoints!!, 1e-9)
        assertEquals(0.72, newFrame.pointsPerMinute!!, 1e-9)

        val nullFields = parseLiveMeterFrame(
            JSONObject()
                .put("type", "meter")
                .put("seconds", 10)
                .put("points", 0.12)
                .put("balance_points", JSONObject.NULL)
                .put("points_per_minute", JSONObject.NULL),
        )
        assertNull(nullFields.balancePoints)
        assertNull(nullFields.pointsPerMinute)
    }

    @Test
    fun parseLiveLowBalanceFrameAndNoticeHandlesOldAndNewPayloads() {
        val oldLb = parseLiveLowBalanceFrame(JSONObject().put("type", "low_balance"))
        assertNull(oldLb.secondsLeft)
        assertNull(oldLb.balancePoints)

        val newLb = parseLiveLowBalanceFrame(
            JSONObject().put("type", "low_balance").put("seconds_left", 25).put("balance_points", 0.3),
        )
        assertEquals(25, newLb.secondsLeft)
        assertEquals(0.3, newLb.balancePoints!!, 1e-9)

        assertEquals("رصيدك قارب على النفاد", liveLowBalanceNoticeText(null, en = false))
        assertEquals("Your credit is almost out", liveLowBalanceNoticeText(null, en = true))
        assertEquals("رصيدك قارب على النفاد · ≈ 25 ث", liveLowBalanceNoticeText(25, en = false))
        assertEquals("Your credit is almost out · ≈ 25s left", liveLowBalanceNoticeText(25, en = true))
    }

    @Test
    fun insufficientBalanceEndingDisablesQuietReconnect() {
        assertTrue(liveIsInsufficientEndingFrame(JSONObject().put("type", "ending").put("reason", "insufficient_balance")))
        assertFalse(liveIsInsufficientEndingFrame(JSONObject().put("type", "ending").put("reason", "timeout")))
        assertFalse(liveIsInsufficientEndingFrame(JSONObject().put("type", "error").put("reason", "insufficient_balance")))
        assertFalse(liveShouldQuietReconnect("listening", 0, true, endedInsufficientBalance = true))
        assertTrue(liveShouldQuietReconnect("listening", 0, true, endedInsufficientBalance = false))
    }

    @Test
    fun applyLiveTurnCreditJsonParsesNewAndOldServerResponses() {
        val start = initialLiveTurnCreditState(2.0)
        val afterNew = applyLiveTurnCredit(
            start,
            JSONObject().put("chargedPoints", 0.35).put("newBalance", 1.65).put("path", "direct"),
        )
        assertEquals(0.35, afterNew.usedThisCall, 1e-9)
        assertEquals(1.65, afterNew.remaining!!, 1e-9)
        assertFalse(afterNew.low)

        // Old server omits chargedPoints -> fallback previous balance - newBalance
        val afterOld = applyLiveTurnCredit(afterNew, JSONObject().put("newBalance", 1.40))
        assertEquals(0.60, afterOld.usedThisCall, 1e-9)
        assertEquals(1.40, afterOld.remaining!!, 1e-9)
    }
}
