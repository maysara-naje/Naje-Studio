package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BotLiveSupportTest {

    @Test
    fun sampleSizeHalvesUntilWithinMaxEdge() {
        assertEquals(1, bitmapSampleSize(800, 600, 1600))
        assertEquals(2, bitmapSampleSize(1920, 1080, 960))
        assertEquals(8, bitmapSampleSize(3840, 2160, 800))
        assertEquals(1, bitmapSampleSize(100, 100, 0))
        assertEquals(1, bitmapSampleSize(0, 0, 800))
    }

    @Test
    fun fitTouchIgnoresLetterboxAndClicksOutsideImage() {
        // 1000x500 image fitted into 1000x1000 box → 250px bars top/bottom, image occupies y=250..750
        val inside = mapFitTouchToScreen(500f, 500f, 1000f, 1000f, 1000f, 500f)
        assertNotNull(inside)
        assertEquals(500, inside!!.x1000)
        assertEquals(500, inside.y1000)

        val topBar = mapFitTouchToScreen(500f, 10f, 1000f, 1000f, 1000f, 500f)
        assertNull(topBar)

        val leftEdge = mapFitTouchToScreen(0f, 500f, 1000f, 1000f, 1000f, 500f)
        assertEquals(0, leftEdge!!.x1000)
        assertEquals(500, leftEdge.y1000)
    }

    @Test
    fun taskPollSlowsWhenIdleAndBacksOffOnFailure() {
        assertEquals(1_000L, botTaskPollDelayMs(hasActiveTask = true, failStreak = 0))
        assertEquals(12_000L, botTaskPollDelayMs(hasActiveTask = false, failStreak = 0))
        assertEquals(2_000L, botTaskPollDelayMs(hasActiveTask = false, failStreak = 1))
        assertEquals(4_000L, botTaskPollDelayMs(hasActiveTask = true, failStreak = 2))
        assertEquals(30_000L, botTaskPollDelayMs(hasActiveTask = true, failStreak = 9))
    }

    @Test
    fun computerPollIsFasterInControlAndBacksOff() {
        assertEquals(2_000L, computerScreenPollDelayMs(control = true, failStreak = 0))
        assertEquals(7_000L, computerScreenPollDelayMs(control = false, failStreak = 0))
        assertEquals(8_000L, computerScreenPollDelayMs(control = true, failStreak = 2))
    }

    @Test
    fun mergeKeepsUnmatchedLocalTasksAndSkipsUnchangedLists() {
        val local = BotTask("local_1", "draft a plan", "running")
        val server = listOf(BotTask("srv_1", "open site", "completed"))
        val merged = mergeBotTasks(server, listOf(local))
        assertEquals(2, merged.size)
        assertEquals("local_1", merged[0].id)
        assertEquals("srv_1", merged[1].id)

        val same = listOf(BotTask("a", "g", "running", note = "n"))
        assertTrue(botTasksUnchanged(same, listOf(BotTask("a", "g", "running", note = "n"))))
        assertFalse(botTasksUnchanged(same, listOf(BotTask("a", "g", "completed", note = "n"))))
        assertTrue(hasActiveBotTask(listOf(BotTask("a", "g", "needs_permission"))))
        assertFalse(hasActiveBotTask(listOf(BotTask("a", "g", "completed"))))
    }

    @Test
    fun acquireParserReadsNestedMachineAndSessionIds() {
        val nested = parseBotMachineAcquire(
            JSONObject("""{"machine":{"id":"m_9"},"session":{"id":"s_3"},"vncPath":"/vnc","url":"https://example.com"}"""),
        )
        assertEquals("m_9", nested.machineId)
        assertEquals("s_3", nested.sessionId)
        assertEquals("/vnc", nested.vncPath)
        assertEquals("https://example.com", nested.url)

        val flat = parseBotMachineAcquire(JSONObject("""{"machineId":"mac","sessionId":"sess"}"""))
        assertEquals("mac", flat.machineId)
        assertEquals("sess", flat.sessionId)
        assertNull(flat.vncPath)
    }

    @Test
    fun novncNavigationStaysOnAssetHost() {
        assertTrue(isAllowedNovncNav("https://appassets.androidplatform.net/assets/novnc/live.html"))
        assertTrue(isAllowedNovncNav("about:blank"))
        assertFalse(isAllowedNovncNav("https://evil.example/phish"))
        assertFalse(isAllowedNovncNav("file:///sdcard/secret"))
        assertFalse(isAllowedNovncNav("javascript:alert(1)"))
    }

    @Test
    fun mediaShotKeysStayUniqueWhenIdsCollide() {
        assertEquals("0#shot#12", botMediaShotKey("", 0, 12))
        assertTrue(botMediaShotKey("dup", 0, 10) != botMediaShotKey("dup", 1, 10))
    }
}
