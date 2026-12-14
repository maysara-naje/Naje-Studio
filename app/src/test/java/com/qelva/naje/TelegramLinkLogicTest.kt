package com.qelva.naje

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TelegramLinkLogicTest {

    @Test
    fun pollDelayBacksOff2To4To8SecondsAndCapsAt8() {
        assertEquals(2_000L, telegramPollDelayMs(-1))
        assertEquals(2_000L, telegramPollDelayMs(0))
        assertEquals(4_000L, telegramPollDelayMs(1))
        assertEquals(8_000L, telegramPollDelayMs(2))
        assertEquals(8_000L, telegramPollDelayMs(3))
        assertEquals(8_000L, telegramPollDelayMs(20))
    }

    @Test
    fun stopConditionsRespectStateWaitingTimeoutAndPreview() {
        assertTrue(shouldPollTelegramState("waiting"))
        assertTrue(shouldPollTelegramState("confirm"))
        assertFalse(shouldPollTelegramState("idle"))
        assertFalse(shouldPollTelegramState("linked"))
        assertFalse(shouldPollTelegramState(null))
        assertFalse(shouldPollTelegramState("unknown"))

        assertTrue(shouldContinueTelegramPoll("waiting", waitingElapsedMs = 0L))
        assertTrue(shouldContinueTelegramPoll("waiting", waitingElapsedMs = TELEGRAM_POLL_MAX_WAITING_MS - 1L))
        assertFalse(shouldContinueTelegramPoll("waiting", waitingElapsedMs = TELEGRAM_POLL_MAX_WAITING_MS))
        assertFalse(shouldContinueTelegramPoll("waiting", waitingElapsedMs = TELEGRAM_POLL_MAX_WAITING_MS + 10_000L))

        assertTrue(shouldContinueTelegramPoll("confirm", waitingElapsedMs = 0L))
        assertTrue(shouldContinueTelegramPoll("confirm", waitingElapsedMs = TELEGRAM_POLL_MAX_WAITING_MS + 60_000L))

        assertFalse(shouldContinueTelegramPoll("idle", waitingElapsedMs = 0L))
        assertFalse(shouldContinueTelegramPoll("linked", waitingElapsedMs = 0L))
        assertFalse(shouldContinueTelegramPoll("waiting", waitingElapsedMs = 0L, preview = true))
        assertFalse(shouldContinueTelegramPoll("confirm", waitingElapsedMs = 0L, preview = true))
    }

    @Test
    fun waitingToConfirmTransitionDetectsArrivalOnce() {
        val arrived = telegramLinkTransition(
            previousState = "waiting",
            nextState = "confirm",
            source = TelegramLinkUpdateSource.Poll,
        )
        assertEquals(TelegramLinkNotice.ConfirmArrived, arrived.notice)
        assertTrue(arrived.announceConfirm)
        assertFalse(arrived.resetWaitingTimer)

        val stillConfirm = telegramLinkTransition(
            previousState = "confirm",
            nextState = "confirm",
            source = TelegramLinkUpdateSource.Poll,
            currentNotice = TelegramLinkNotice.ConfirmArrived,
        )
        assertEquals(TelegramLinkNotice.ConfirmArrived, stillConfirm.notice)
        assertFalse(stillConfirm.announceConfirm)
    }

    @Test
    fun checkLinkUnchangedShowsStillWaitingAndBackgroundPollPreservesIt() {
        val checked = telegramLinkTransition(
            previousState = "waiting",
            nextState = "waiting",
            source = TelegramLinkUpdateSource.ManualCheck,
        )
        assertEquals(TelegramLinkNotice.StillWaiting, checked.notice)
        assertFalse(checked.announceConfirm)
        assertFalse(checked.resetWaitingTimer)

        val pollStillWaiting = telegramLinkTransition(
            previousState = "waiting",
            nextState = "waiting",
            source = TelegramLinkUpdateSource.Poll,
            currentNotice = TelegramLinkNotice.StillWaiting,
        )
        assertEquals(TelegramLinkNotice.StillWaiting, pollStillWaiting.notice)

        val newLink = telegramLinkTransition(
            previousState = "waiting",
            nextState = "waiting",
            source = TelegramLinkUpdateSource.Action,
            currentNotice = TelegramLinkNotice.StillWaiting,
        )
        assertEquals(TelegramLinkNotice.None, newLink.notice)
        assertTrue(newLink.resetWaitingTimer)
    }

    @Test
    fun expiryVsCancelTransitionsToIdle() {
        val expiredFromWaiting = telegramLinkTransition(
            previousState = "waiting",
            nextState = "idle",
            source = TelegramLinkUpdateSource.Poll,
        )
        assertEquals(TelegramLinkNotice.Expired, expiredFromWaiting.notice)

        val expiredFromConfirm = telegramLinkTransition(
            previousState = "confirm",
            nextState = "idle",
            source = TelegramLinkUpdateSource.ManualCheck,
        )
        assertEquals(TelegramLinkNotice.Expired, expiredFromConfirm.notice)

        val cancelledByUser = telegramLinkTransition(
            previousState = "confirm",
            nextState = "idle",
            source = TelegramLinkUpdateSource.Action,
        )
        assertEquals(TelegramLinkNotice.None, cancelledByUser.notice)

        val initialIdle = telegramLinkTransition(
            previousState = null,
            nextState = "idle",
            source = TelegramLinkUpdateSource.Initial,
        )
        assertEquals(TelegramLinkNotice.None, initialIdle.notice)
    }

    @Test
    fun pollLoopBacksOffOnFailuresResetsOnSuccessAndStopsOnLinked() = runBlocking {
        var clock = 0L
        var state = TelegramLinkStatus("waiting", "", "", null)
        var waitingSince: Long? = 0L
        val delays = mutableListOf<Long>()
        val responses = ArrayDeque(
            listOf(
                TelegramPollFetchResult.Failed,
                TelegramPollFetchResult.Failed,
                TelegramPollFetchResult.Failed,
                TelegramPollFetchResult.Value(TelegramLinkStatus("waiting", "", "", null)),
                TelegramPollFetchResult.Value(TelegramLinkStatus("confirm", "@naje_user", "cid_1", null)),
                TelegramPollFetchResult.Value(TelegramLinkStatus("linked", "@naje_user", "", null)),
            ),
        )
        val observedTransitions = mutableListOf<TelegramLinkTransition>()

        runTelegramPollLoop(
            immediateFirst = false,
            nowMs = { clock },
            currentState = { state.state },
            waitingSinceMs = { waitingSince },
            isBusy = { false },
            fetch = { responses.removeFirst() },
            onSuccess = { next ->
                observedTransitions += telegramLinkTransition(state.state, next.state, TelegramLinkUpdateSource.Poll)
                state = next
                if (next.state != "waiting") waitingSince = null
            },
            waitMs = { ms ->
                delays += ms
                clock += ms
            },
        )

        assertEquals(listOf(2_000L, 4_000L, 8_000L, 8_000L, 2_000L, 2_000L), delays)
        assertEquals("linked", state.state)
        assertEquals("@naje_user", state.account)
        assertTrue(observedTransitions.any { it.announceConfirm && it.notice == TelegramLinkNotice.ConfirmArrived })
        assertTrue(responses.isEmpty())
    }

    @Test
    fun pollLoopImmediateFirstRefreshesBeforeDelayOnResume() = runBlocking {
        var clock = 10_000L
        var state = TelegramLinkStatus("waiting", "", "", null)
        val delays = mutableListOf<Long>()
        var fetches = 0
        val responses = ArrayDeque(
            listOf(
                TelegramPollFetchResult.Value(TelegramLinkStatus("confirm", "@alice", "c_9", null)),
                TelegramPollFetchResult.Value(TelegramLinkStatus("idle", "", "", null)),
            ),
        )
        var lastNotice = TelegramLinkNotice.None

        runTelegramPollLoop(
            immediateFirst = true,
            nowMs = { clock },
            currentState = { state.state },
            waitingSinceMs = { if (state.state == "waiting") 0L else null },
            isBusy = { false },
            fetch = {
                fetches++
                responses.removeFirst()
            },
            onSuccess = { next ->
                val tr = telegramLinkTransition(state.state, next.state, TelegramLinkUpdateSource.Poll, lastNotice)
                lastNotice = tr.notice
                state = next
            },
            waitMs = { ms ->
                delays += ms
                clock += ms
            },
        )

        assertEquals(2, fetches)
        // First fetch happened immediately (no leading delay); second waited 2s then saw expiry -> idle.
        assertEquals(listOf(2_000L), delays)
        assertEquals("idle", state.state)
        assertEquals(TelegramLinkNotice.Expired, lastNotice)
    }

    @Test
    fun pollLoopStopsAfterSixMinutesInWaiting() = runBlocking {
        var clock = 0L
        var fetches = 0
        val delays = mutableListOf<Long>()

        runTelegramPollLoop(
            immediateFirst = false,
            nowMs = { clock },
            currentState = { "waiting" },
            waitingSinceMs = { 0L },
            isBusy = { false },
            fetch = {
                fetches++
                TelegramPollFetchResult.Value(TelegramLinkStatus("waiting", "", "", null))
            },
            onSuccess = {},
            waitMs = { ms ->
                delays += ms
                clock += ms
            },
        )

        // 2s..358s -> 179 polls; at 360s stops without issuing a poll past 6 minutes.
        assertEquals(179, fetches)
        assertEquals(TELEGRAM_POLL_MAX_WAITING_MS, clock)
        assertTrue(delays.all { it == 2_000L })
    }

    @Test
    fun pollLoopSkipsPreviewAndIgnoresStaleWithoutBackoff() = runBlocking {
        var previewFetches = 0
        runTelegramPollLoop(
            immediateFirst = true,
            nowMs = { 0L },
            currentState = { "waiting" },
            waitingSinceMs = { 0L },
            isBusy = { false },
            fetch = {
                previewFetches++
                TelegramPollFetchResult.Value(TelegramLinkStatus("confirm", "@x", "c", null))
            },
            onSuccess = {},
            waitMs = {},
            preview = true,
        )
        assertEquals(0, previewFetches)

        var clock = 0L
        var state = "waiting"
        val delays = mutableListOf<Long>()
        val results = ArrayDeque(
            listOf(
                TelegramPollFetchResult.Stale,
                TelegramPollFetchResult.Value(TelegramLinkStatus("idle", "", "", null)),
            ),
        )
        runTelegramPollLoop(
            immediateFirst = false,
            nowMs = { clock },
            currentState = { state },
            waitingSinceMs = { 0L },
            isBusy = { false },
            fetch = { results.removeFirst() },
            onSuccess = { state = it.state },
            waitMs = { ms ->
                delays += ms
                clock += ms
            },
        )
        assertEquals(listOf(2_000L, 2_000L), delays)
        assertEquals("idle", state)
    }

    @Test
    fun pollLoopPropagatesCancellationException() = runBlocking {
        try {
            runTelegramPollLoop(
                immediateFirst = true,
                nowMs = { 0L },
                currentState = { "waiting" },
                waitingSinceMs = { 0L },
                isBusy = { false },
                fetch = { throw CancellationException("cancelled") },
                onSuccess = {},
                waitMs = {},
            )
            fail("Expected CancellationException to propagate")
        } catch (_: CancellationException) {
            // Expected
        }
    }

    @Test
    fun checkedTelegramUrlStrictnessUnchanged() {
        val token = "A".repeat(43)
        val valid = "https://t.me/NajeAi_bot?start=$token"
        assertEquals(valid, checkedNajeTelegramUrl(valid))
        assertNull(checkedNajeTelegramUrl("http://t.me/NajeAi_bot?start=$token"))
        assertNull(checkedNajeTelegramUrl("https://t.me/NajeAi_bot?start=short"))
        assertNull(checkedNajeTelegramUrl("https://t.me/NotABotUser?start=$token"))
    }
}
