package com.qelva.naje

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The active-call header must show metered usage, never the studio per-character estimate. */
@RunWith(RobolectricTestRunner::class)
class LiveHeaderSummaryTest {

    @Test
    fun activeCallShowsConsumedPointsNotTtsEstimate() {
        Lang.en = false
        val line = liveCallHeaderSummary(
            seconds = 134,
            points = 1.34,
            voiceTier = "core",
            voiceMode = "single",
            selectedVoice = "alloy",
            speaker1Name = "عمر",
            speaker2Name = "سارة",
        )
        assertTrue(line.startsWith("2:14"))
        assertTrue(line.contains("المستهلك") && line.contains("1.34"))
        assertFalse(line.contains("التكلفة التقديرية"))
        assertFalse(line.contains("حرف"))
    }

    @Test
    fun activeCallDualModeNamesSpeakers() {
        Lang.en = true
        val line = liveCallHeaderSummary(
            seconds = 61,
            points = 0.5,
            voiceTier = "pro",
            voiceMode = "dual",
            selectedVoice = "alloy",
            speaker1Name = "Omar",
            speaker2Name = "Sara",
        )
        assertTrue(line.contains("Naje Voice Pro"))
        assertTrue(line.contains("Dual dialogue (Omar / Sara)"))
        assertTrue(line.contains("Used: 0.50 pts"))
        assertFalse(line.contains("Est. cost"))
    }
}
