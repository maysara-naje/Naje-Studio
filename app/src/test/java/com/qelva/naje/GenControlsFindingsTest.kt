package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** android-GenControls-68 findings 1–4: tier locks, server-driven pricing, crash-safe chips, 4K Ultra. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GenControlsFindingsTest {

    @Before
    fun setUp() {
        Lang.en = false
        UserFlags.admin = false
        UserTier.rank = 0
        PreviewFlags.preview = false
        GenPricing.cfg = null
    }

    private fun withCfg(cfg: JSONObject?, block: () -> Unit) {
        val prev = GenPricing.cfg
        GenPricing.cfg = cfg
        try {
            block()
        } finally {
            GenPricing.cfg = prev
        }
    }

    // Finding 1: tier mapping behind the model-switch / quality-switch locks.
    @Test
    fun ultraVideoDefaultsNeedUltraRank() {
        // veo-ultra auto-selects 40s: needs Naje Ultra (rank 4).
        assertEquals(4, needVideo(40, "720p"))
        assertTrue(locked(needVideo(40, "720p")))
        UserTier.rank = 4
        assertFalse(locked(needVideo(40, "720p")))
        UserTier.rank = 0
    }

    @Test
    fun liteAndCoreVideoDefaultsStayOpen() {
        assertEquals(0, needVideo(4, "720p"))
        assertFalse(locked(needVideo(4, "720p")))
        assertEquals(2, needImage("hd"))
        assertTrue(locked(needImage("hd")))
        assertEquals(3, needImage("ultra"))
        UserTier.rank = 2
        assertFalse(locked(needImage("hd")))
        assertTrue(locked(needImage("ultra")))
        UserTier.rank = 0
    }

    // Finding 2: video rates come from cfg with identical fallbacks.
    @Test
    fun videoPerSecondDefaultsMatchLegacyTable() {
        withCfg(null) {
            assertEquals(0.05 / 0.7 / 0.10, GenPricing.videoPerSecond("veo", "720p"), 1e-9)
            assertEquals(0.08 / 0.7 / 0.10, GenPricing.videoPerSecond("veo", "1080p"), 1e-9)
            assertEquals(0.0695 / 0.7 / 0.10, GenPricing.videoPerSecond("core", "720p"), 1e-9)
            assertEquals(0.2085 / 0.7 / 0.10, GenPricing.videoPerSecond("veo-ultra", "4k"), 1e-9)
            // Legacy Lite ids still resolve to the Lite engine, never crash.
            assertEquals(0.05 / 0.7 / 0.10, GenPricing.videoPerSecond("veo-lite", "720p"), 1e-9)
        }
    }

    @Test
    fun videoPerSecondHonorsServerConfig() {
        withCfg(GenPricing.defaultConfig()) {
            // Defaults flow through cfg unchanged.
            assertEquals(0.0695 / 0.7 / 0.10, GenPricing.videoPerSecond("core", "720p"), 1e-9)
        }
        val cfg = GenPricing.mergeWithDefaults(
            JSONObject().put("video", JSONObject()
                .put("perSecond", 3.0)
                .put("omniPerSecond", JSONObject().put("720p", 5.0))
                .put("resolutionMultiplier", JSONObject().put("1080p", 2.0)))
        )
        withCfg(cfg) {
            assertEquals(5.0, GenPricing.videoPerSecond("core", "720p"), 1e-9)
            assertEquals(3.0, GenPricing.videoPerSecond("veo", "720p"), 1e-9)
            assertEquals(6.0, GenPricing.videoPerSecond("veo", "1080p"), 1e-9)
        }
    }

    @Test
    fun pricesStayHiddenUntilServerConfigLoads() {
        withCfg(null) {
            assertFalse(GenPricing.live)
            assertEquals("", GenPricing.fmt(1.5))
        }
    }

    // Finding 2: tts constants tunable via cfg, numerics unchanged by default.
    @Test
    fun ttsPointsDefaultsArePinned() {
        withCfg(null) {
            assertEquals(0.02, GenPricing.ttsPoints(0), 1e-9)
        }
    }

    @Test
    fun ttsPointsHonorsServerVoiceTuning() {
        val cfg = GenPricing.mergeWithDefaults(
            JSONObject().put("voice", JSONObject().put("audioTokensPerSecond", 50.0))
        )
        withCfg(cfg) {
            assertEquals(0.03, GenPricing.ttsPoints(0), 1e-9)
        }
    }

    // Finding 4: honest multipliers — Pro 2K is x1.0, not x1.5.
    @Test
    fun imageQualityMultiplierIsHonestPerModel() {
        withCfg(null) {
            assertEquals(1.0, GenPricing.imageQualityMultiplier("nova", "hd"), 1e-9)
            assertEquals(1.0, GenPricing.imageQualityMultiplier("lite", "hd"), 1e-9)
            assertEquals(1.5075, GenPricing.imageQualityMultiplier("spectra", "hd"), 1e-9)
            assertEquals(2.2537, GenPricing.imageQualityMultiplier("spectra", "ultra"), 1e-9)
            assertEquals(1.791, GenPricing.imageQualityMultiplier("nova", "ultra"), 1e-9)
        }
    }

    @Test
    fun qualityMultTextShowsOneDecimal() {
        withCfg(null) {
            assertEquals("x1.0", qualityMultText("nova", "hd"))
            assertEquals("x1.5", qualityMultText("spectra", "hd"))
            assertEquals("x2.3", qualityMultText("spectra", "ultra"))
        }
    }

    // Findings 3+4: chips never crash and show 4K Ultra.
    @Test
    fun genChipsSurviveLegacyIdsAndShowUltra() {
        val st = GenSettings()
        st.videoModel = "veo-lite"
        val chips = genChips("video", st)
        assertEquals("Naje Video Lite", chips.first { it.first == "model" }.second)

        st.imageModel = "fast"
        st.imageQuality = "ultra"
        val img = genChips("image", st)
        // Legacy Lite id forces the 1K display, never a crash.
        assertEquals("1K", img.first { it.first == "quality" }.second)

        st.imageModel = "spectra"
        st.imageQuality = "ultra"
        assertEquals("4K Ultra", genChips("image", st).first { it.first == "quality" }.second)
        st.imageQuality = "hd"
        assertEquals("2K HD", genChips("image", st).first { it.first == "quality" }.second)
    }
}
