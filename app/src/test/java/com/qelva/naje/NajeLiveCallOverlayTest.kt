package com.qelva.naje

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the NajeLiveCallOverlay decision helpers (findings 153/1-9).
 * Pure logic only — no Compose, no MediaPlayer, no Robolectric needed — so
 * regressions in the turn/reset, PTT, STT-restart, error-routing and permission
 * rules fail fast here.
 */
class NajeLiveCallOverlayTest {

    // liveCallStatusAfterTurn — the single source of truth for post-turn status.

    @Test
    fun statusAfterTurn_mutedWinsOverEverything() {
        assertEquals("muted", liveCallStatusAfterTurn(isMicMuted = true, activationMode = "ptt", isPttPressed = false))
        assertEquals("muted", liveCallStatusAfterTurn(isMicMuted = true, activationMode = "auto", isPttPressed = false))
    }

    @Test
    fun statusAfterTurn_pttIdleWhenReleased() {
        assertEquals("ptt_idle", liveCallStatusAfterTurn(isMicMuted = false, activationMode = "ptt", isPttPressed = false))
    }

    @Test
    fun statusAfterTurn_listeningOtherwise() {
        assertEquals("listening", liveCallStatusAfterTurn(isMicMuted = false, activationMode = "auto", isPttPressed = false))
        // Mid-press PTT burst ending in auto-like state must not strand "ptt_idle".
        assertEquals("listening", liveCallStatusAfterTurn(isMicMuted = false, activationMode = "ptt", isPttPressed = true))
    }

    // liveCallPttPressAllowed — finding 2/4: press only in ptt, unmuted, idle.

    @Test
    fun pttPress_allowedOnlyWhenPttUnmutedIdle() {
        assertTrue(liveCallPttPressAllowed("ptt", isMicMuted = false, isProcessingTurn = false))
        assertFalse(liveCallPttPressAllowed("auto", isMicMuted = false, isProcessingTurn = false))
        assertFalse(liveCallPttPressAllowed("ptt", isMicMuted = true, isProcessingTurn = false))
        assertFalse(liveCallPttPressAllowed("ptt", isMicMuted = false, isProcessingTurn = true))
    }

    // liveCallEffectiveSpokenText — finding 5: interim fallback saves quick PTT releases.

    @Test
    fun effectiveSpokenText_prefersCommittedFallsBackToInterim() {
        assertEquals("hello world", liveCallEffectiveSpokenText("hello world", "stale"))
        assertEquals("quick words", liveCallEffectiveSpokenText("", "quick words"))
        assertEquals("  spaced  ".trim(), liveCallEffectiveSpokenText("   ", "  spaced  "))
        assertEquals("", liveCallEffectiveSpokenText("", ""))
        assertEquals("", liveCallEffectiveSpokenText("   ", "   "))
    }

    // liveCallFallbackSpeechDelayMs / liveCallTtsWaitMs — word-paced waits with caps.

    @Test
    fun fallbackDelays_scaleWithWordsAndCap() {
        assertEquals(0L, liveCallFallbackSpeechDelayMs(0))
        assertEquals(650L, liveCallFallbackSpeechDelayMs(10))
        assertEquals(1800L, liveCallFallbackSpeechDelayMs(1000))
        assertEquals(0L, liveCallFallbackSpeechDelayMs(-5))
        // TTS bound is generous (real speech, not a 2.4s guess) but finite.
        assertTrue(liveCallTtsWaitMs(10) > 2400L)
        assertEquals(60_000L, liveCallTtsWaitMs(10_000))
    }

    // liveCallRestartDelayMs — finding 5/7: no restart when muted/busy/ptt; one backoff retry.

    @Test
    fun restartDelay_cleanEndRestartsFast() {
        assertEquals(600L, liveCallRestartDelayMs(false, 0, false, false, "auto"))
    }

    @Test
    fun restartDelay_neverWhenMutedBusyOrPtt() {
        assertNull(liveCallRestartDelayMs(false, 0, true, false, "auto"))
        assertNull(liveCallRestartDelayMs(false, 0, false, true, "auto"))
        assertNull(liveCallRestartDelayMs(false, 0, false, false, "ptt"))
        assertNull(liveCallRestartDelayMs(true, 5, false, false, "ptt"))
    }

    @Test
    fun restartDelay_oneBackoffRetryThenExplicitError() {
        assertEquals(2000L, liveCallRestartDelayMs(true, 0, false, false, "auto"))
        assertNull(liveCallRestartDelayMs(true, 1, false, false, "auto"))
        assertNull(liveCallRestartDelayMs(true, 3, false, false, "auto"))
    }

    // liveCallShouldRethrowTurnError — finding 1: cancellations propagate (repo convention).

    @Test
    fun shouldRethrow_onlyRealJobCancellation() {
        assertTrue(liveCallShouldRethrowTurnError(CancellationException("stop")))
        val timeout = kotlinx.coroutines.runBlocking {
            runCatching {
                kotlinx.coroutines.withTimeout(1) { kotlinx.coroutines.delay(50) }
            }.exceptionOrNull()
        }
        assertTrue(timeout is TimeoutCancellationException)
        assertFalse(liveCallShouldRethrowTurnError(timeout!!))
        assertFalse(liveCallShouldRethrowTurnError(RuntimeException("boom")))
    }

    // liveCallIsPaywallError — finding 8: 402 opens the plans sheet, nothing else does.

    @Test
    fun isPaywallError_onlyBillingFailures() {
        assertTrue(liveCallIsPaywallError(ApiError("x", 402)))
        assertTrue(liveCallIsPaywallError(ApiError("x", 402, Insufficient.CODE)))
        assertTrue(liveCallIsPaywallError(ApiError("x", 500, Insufficient.CODE)))
        assertFalse(liveCallIsPaywallError(ApiError("net", -1)))
        assertFalse(liveCallIsPaywallError(ApiError("auth", 401)))
        assertFalse(liveCallIsPaywallError(ApiError("limited", 429)))
        assertFalse(liveCallIsPaywallError(RuntimeException("boom")))
    }

    // liveCallTurnErrorText — finding 8: errors are visible and vendor-neutral.

    @Test
    fun turnErrorText_prefersServerMessageAndHasFallbacks() {
        assertEquals("nope", liveCallTurnErrorText(RuntimeException("nope"), en = false))
        val authAr = liveCallTurnErrorText(ApiError("", 401), en = false)
        val authEn = liveCallTurnErrorText(ApiError("", 401), en = true)
        assertTrue(authAr.isNotBlank() && authEn.isNotBlank())
        assertTrue(liveCallTurnErrorText(ApiError("", 429), en = true).isNotBlank())
        // Never leaks provider/model names to users.
        val scrubbed = liveCallTurnErrorText(RuntimeException("Gemini failed at Vertex"), en = true)
        assertFalse(scrubbed.contains("Gemini", ignoreCase = true))
        assertFalse(scrubbed.contains("Vertex", ignoreCase = true))
    }

    // Turn-based credit tracking: usedThisCall accumulation, fallback delta, offline/old server.

    @Test
    fun creditTracking_accumulatesChargedPointsAcrossTurns() {
        val s0 = initialLiveTurnCreditState(initialBalance = 5.0)
        assertEquals(0.0, s0.usedThisCall, 1e-9)
        assertEquals(5.0, s0.remaining!!, 1e-9)
        assertFalse(s0.low)

        val s1 = applyLiveTurnCreditValues(s0, chargedPoints = 0.25, newBalance = 4.75)
        assertEquals(0.25, s1.usedThisCall, 1e-9)
        assertEquals(4.75, s1.remaining!!, 1e-9)
        assertFalse(s1.low)

        val s2 = applyLiveTurnCreditValues(s1, chargedPoints = 4.40, newBalance = 0.35)
        assertEquals(4.65, s2.usedThisCall, 1e-9)
        assertEquals(0.35, s2.remaining!!, 1e-9)
        assertTrue(s2.low)
    }

    @Test
    fun creditTracking_fallsBackToBalanceDiffWhenChargedPointsMissing() {
        val s0 = initialLiveTurnCreditState(initialBalance = 2.00)
        val s1 = applyLiveTurnCreditValues(s0, chargedPoints = null, newBalance = 1.65)
        assertEquals(0.35, s1.usedThisCall, 1e-9)
        assertEquals(1.65, s1.remaining!!, 1e-9)

        // If balance went up (e.g. concurrent top-up), delta clamps to 0 instead of subtracting.
        val s2 = applyLiveTurnCreditValues(s1, chargedPoints = null, newBalance = 10.0)
        assertEquals(0.35, s2.usedThisCall, 1e-9)
        assertEquals(10.0, s2.remaining!!, 1e-9)

        // Offline / old server without newBalance keeps remaining null so badge omits "Left".
        val offline = applyLiveTurnCreditValues(initialLiveTurnCreditState(null), chargedPoints = 0.20, newBalance = null)
        assertEquals(0.20, offline.usedThisCall, 1e-9)
        assertNull(offline.remaining)
    }

    // 402 / insufficient handling: graceful end with plans sheet, no error toast.

    @Test
    fun turnErrorDecision_402EndsGracefullyWithPlansSheetAndNoToast() {
        val current = LiveTurnCreditState(usedThisCall = 0.45, remaining = 0.05, low = false)
        val ins = Insufficient(0.10, 0.0, true, true, 0.45, null, "live", "رصيدك خلص", "Out of credit")
        val d402 = decideLiveTurnErrorAction(ApiError("out", 402, Insufficient.CODE, insufficient = ins), current)
        assertTrue(d402.endGracefullyWithPlans)
        assertFalse(d402.shouldShowToast)
        assertEquals(ins, d402.insufficient)
        assertTrue(d402.updatedCredit.low)
        assertEquals(0.0, d402.updatedCredit.remaining!!, 1e-9)
        assertEquals(0.45, d402.updatedCredit.usedThisCall, 1e-9)

        val d402NoBody = decideLiveTurnErrorAction(ApiError("paywall", 402), current)
        assertTrue(d402NoBody.endGracefullyWithPlans)
        assertFalse(d402NoBody.shouldShowToast)
        assertNull(d402NoBody.insufficient)
        assertTrue(d402NoBody.updatedCredit.low)
        assertEquals(0.05, d402NoBody.updatedCredit.remaining!!, 1e-9)

        val dNet = decideLiveTurnErrorAction(ApiError("net", -1), current)
        assertFalse(dNet.endGracefullyWithPlans)
        assertTrue(dNet.shouldShowToast)
        assertEquals(current, dNet.updatedCredit)
    }
}
