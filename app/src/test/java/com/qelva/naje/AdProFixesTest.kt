package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Findings android-AdPro-140 #3/#9: duration clamping + client price estimate. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AdProFixesTest {

    @Test fun adPoints_isOnePointPerSecond_regardlessOfResolution() {
        val data = JSONObject()
        assertEquals(10, adPoints(10, "720p", data))
        assertEquals(20, adPoints(20, "1080p", data))
        assertEquals(30, adPoints(30, "4k", data))
        assertEquals(40, adPoints(40, "720p", data))
    }

    @Test fun adPoints_clampsOutOfRangeDurations() {
        val data = JSONObject()
        assertEquals(10, adPoints(5, "720p", data))
        assertEquals(10, adPoints(0, "720p", data))
        assertEquals(40, adPoints(99, "4k", data))
    }

    @Test fun adPoints_resolutionDoesNotMultiply() {
        val data = JSONObject()
        assertEquals(adPoints(20, "720p", data), adPoints(20, "4k", data))
        assertEquals(adPoints(40, "720p", data), adPoints(40, "1080p", data))
    }

    @Test fun clampAppearAtSec_staysInsideDurationWindow() {
        assertEquals(1, clampAppearAtSec(0, 10))
        assertEquals(1, clampAppearAtSec(1, 10))
        assertEquals(3, clampAppearAtSec(3, 10))
        assertEquals(9, clampAppearAtSec(9, 10))
        assertEquals(9, clampAppearAtSec(20, 10))
        assertEquals(39, clampAppearAtSec(39, 40))
        assertEquals(39, clampAppearAtSec(99, 40))
        // Degenerate duration still yields a valid 1..1 window.
        assertEquals(1, clampAppearAtSec(5, 1))
    }

    @Test fun clampAdCards_reboundsExistingCardsAfterDurationShrink() {
        val cards = mutableListOf(
            JSONObject().put("id", "a").put("kind", "character_extra").put("appearAtSec", 20),
            JSONObject().put("id", "b").put("kind", "character_extra").put("appearAtSec", 5),
            JSONObject().put("id", "c").put("kind", "product"),
        )
        clampAdCards(cards, 10)
        assertEquals(9, cards[0].optInt("appearAtSec"))
        assertEquals(5, cards[1].optInt("appearAtSec"))
        assertTrue(!cards[2].has("appearAtSec") || cards[2].optInt("appearAtSec", 3) == 3)
    }

    @Test fun adScaledDims_capsLongestSideAt1280() {
        assertEquals(1280 to 720, adScaledDims(2560, 1440))
        assertEquals(720 to 1280, adScaledDims(1440, 2560))
        assertEquals(640 to 480, adScaledDims(640, 480))
        assertEquals(1 to 1, adScaledDims(1, 1))
    }
}
