package com.qelva.naje

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * dec3 BrandKits-66: regression tests for the review findings.
 * Pure-logic tests run headless; marked tests render Compose under Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BrandKitsFixTest {

    // ── F3: error scrubbing ──────────────────────────────────────────────

    @Test fun safeErrorFallsBackOnVendorNames() {
        Lang.en = true
        // Direct message path (what a non-ApiError, or a pre-brand message, carries).
        assertEquals("EN", brandKitSafeMessage("Gemini exploded mid-render", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("DeepSeek timed out", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("claude quota exceeded", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("Veo render failed", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("nvidia worker died", "AR", "EN"))
    }

    @Test fun safeErrorFallsBackOnRawNetworkAndTechText() {
        Lang.en = true
        assertEquals("EN", brandKitSafeMessage("Unable to resolve host \"api.example.com\"", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("Failed to connect to /10.0.0.1", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("HTTP 502 Bad Gateway", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("connection reset by peer", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("Bearer eyJhbGciOiJIUzI1NiJ9", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("Error 404", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("java.lang.Exception: boom", "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage(null, "AR", "EN"))
        assertEquals("EN", brandKitSafeMessage("x".repeat(181), "AR", "EN"))
    }

    @Test fun safeErrorPassesCleanCopyThroughBrand() {
        Lang.en = true
        assertEquals("تم الحفظ بنجاح", brandKitSafeMessage("تم الحفظ بنجاح", "AR", "EN"))
        assertEquals("Kit saved.", brandKitSafeMessage("Kit saved.", "AR", "EN"))
        // Prose vendor mentions are rewritten by brand(), not dropped.
        assertEquals("Naje error", brandKitSafeMessage("Google AI Studio error", "AR", "EN"))
        // Our own tier/model names stay visible.
        assertEquals("Naje Video Ultra", brandKitSafeMessage("Naje Video Ultra", "AR", "EN"))
        // ApiError path: a raw network message (which brand() leaves alone) falls back.
        val t = ApiError("Unable to resolve host \"api.example.com\"", -1)
        assertEquals("Couldn't start the motion.", brandKitSafeError(t, "ما قدرنا نبدأ الحركة.", "Couldn't start the motion."))
    }

    // ── F2: route-gone detection ─────────────────────────────────────────

    @Test fun routeGoneOnlyOnMethodOrImpl() {
        assertFalse(brandRouteGone(ApiError("gone", 404)))
        assertFalse(brandRouteGone(ApiError("forbidden", 403)))
        assertFalse(brandRouteGone(ApiError("server blew up", 500)))
        assertTrue(brandRouteGone(ApiError("nope", 405)))
        assertTrue(brandRouteGone(ApiError("nope", 501)))
    }

    // ── F12: duplicate block ids ─────────────────────────────────────────

    @Test fun duplicateBlockIdsGetStableSuffix() {
        val arr = JSONArray(
            """[
              {"id":"b1","type":"text","text":"one"},
              {"id":"b1","type":"text","text":"two"},
              {"id":"b1","type":"text","text":"three"},
              {"type":"text","text":"four"},
              {"type":"text","text":"five"}
            ]""".trimIndent(),
        )
        val ids = parseBotPageBlocks(arr).map { it.id }
        assertEquals(listOf("b1", "b1#1", "b1#2", "blk_3", "blk_4"), ids)
        assertEquals(ids.size, ids.toSet().size)
    }

    // ── F8/F9/F10: durations, quality, tier needs ────────────────────────

    @Test fun videoDurationsFollowModel() {
        assertEquals(listOf("4", "6", "8", "11", "13", "15"), videoDursFor("veo"))
        assertEquals((3..15).map { "$it" }, videoDursFor("core"))
        assertEquals(listOf("10", "20", "30"), videoDursFor("veo-pro"))
        assertEquals(listOf("40"), videoDursFor("veo-ultra"))
    }

    @Test fun videoRespectsModelCaps() {
        assertEquals(listOf("720p" to "720p HD"), videoResFor("veo"))
        assertTrue(videoResFor("core").any { it.first == "4k" })
    }

    @Test fun tierNeedsMatchAdvertisedBadges() {
        assertEquals(0, needImage("standard"))
        assertEquals(2, needImage("hd"))
        assertEquals(3, needImage("ultra"))
        assertEquals(4, needVideo(40, "720p"))
        assertEquals(2, needVideo(20, "720p"))
        assertEquals(3, needVideo(10, "4k"))
        assertEquals("Naje Ultra", tierForVideo(40, "720p"))
        assertTrue(IMAGE_QUALITY.any { it.id == "ultra" })
        assertFalse(locked(0))
    }

    @Test fun normalizeVideoKeepsPlanDurations() {
        val st = GenSettings()
        st.videoModel = "veo-pro"
        st.videoDur = "8"
        normalizeVideo(st)
        assertEquals("10", st.videoDur)
        st.videoModel = "veo-ultra"
        st.videoDur = "15"
        normalizeVideo(st)
        assertEquals("40", st.videoDur)
    }

    // ── F6: plan points match the feature copy ───────────────────────────

    @Test fun planPointsMatchFeatureCopy() {
        L10n.apply(ApplicationProvider.getApplicationContext<Context>(), "ar")
        Lang.en = false
        (PACKAGES + SPECIALIST_PACKAGES).forEach { p ->
            assertTrue(
                "${p.id}: no feature mentions ${p.points}",
                p.features.any { it.contains(p.points.toString()) },
            )
        }
    }

    // ── Compose checks ───────────────────────────────────────────────────

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun emptyCardHonestWhenExtractOff() {
        Lang.en = false
        composeRule.setContent { BrandKitsEmptyCard(null) }
        composeRule.onNodeWithText("ما عندك طقم بعد. احفظ هوية من نتائجك.").assertIsDisplayed()
        composeRule.onNodeWithText("استخرج من موقع", substring = true).assertDoesNotExist()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun emptyCardPromisesExtractOnlyWhenOffered() {
        Lang.en = false
        composeRule.setContent { BrandKitsEmptyCard({}) }
        composeRule.onNodeWithText("استخرج من موقع").assertIsDisplayed()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun libraryErrorCardDismisses() {
        Lang.en = false
        var dismissed = false
        val err = BotArabicError("x", "تعذّر التحميل", "حاول مجدداً", "Load failed", "Try again")
        composeRule.setContent {
            BotPagesLibraryContent(
                activeTab = BotPagesLibraryTab.PAGES,
                onSelectTab = {},
                pages = emptyList(),
                artifacts = emptyList(),
                loading = false,
                comingSoon = null,
                error = err,
                onRefresh = {},
                onOpenPage = {},
                onOpenArtifact = {},
                onDismissError = { dismissed = true },
            )
        }
        composeRule.onNodeWithText("تعذّر التحميل").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_pages_error_dismiss").performClick()
        assertTrue(dismissed)
    }
}
