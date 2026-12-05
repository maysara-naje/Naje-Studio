package com.qelva.naje

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dec3 Legal-71: video paywall gates, robust duration parsing, sanitize fallback, FCM token filtering. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LegalVideoPushTest {

    @Test fun videoSecsParsesPlainAndSuffixed() {
        assertEquals(4, videoSecs("4"))
        assertEquals(10, videoSecs("10"))
        assertEquals(10, videoSecs("10s"))
        assertEquals(10, videoSecs("00:10"))
        assertNull(videoSecs(""))
        assertNull(videoSecs("abc"))
    }

    @Test fun needVideoModelTierGating() {
        // Lite model stays free at short 720p.
        assertEquals(0, needVideo(4, "720p", "veo"))
        // Core requires Core (2) even for a short clip.
        assertEquals(2, needVideo(4, "720p", "core"))
        // Pro requires Pro (3) even at its shortest 10s.
        assertEquals(3, needVideo(10, "720p", "veo-pro"))
        // Ultra requires Ultra (4) at 40s.
        assertEquals(4, needVideo(40, "720p", "veo-ultra"))
        // Back-compat: no model behaves like before.
        assertEquals(0, needVideo(4, "720p"))
        assertEquals(0, needVideo(4, "720p", null))
        assertEquals(2, needVideo(15, "720p"))
        assertEquals(2, needVideo(4, "1080p"))
        assertEquals(3, needVideo(4, "4k"))
        assertEquals(4, needVideo(40, "720p"))
    }

    @Test fun needVideoResolutionUsesRealDuration() {
        // [5]: a 40s clip at 4k needs Ultra, not the 0-sec underestimate.
        assertTrue(needVideo(40, "4k", "core") >= 4)
        assertEquals(0, needVideo(0, "720p", "veo"))
    }

    @Test fun lockedRespectsRankAndAdmin() {
        val oldRank = UserTier.rank
        val oldAdmin = UserFlags.admin
        try {
            UserFlags.admin = false
            UserTier.rank = 0
            assertFalse(locked(0))
            assertTrue(locked(2))
            UserTier.rank = 3
            assertFalse(locked(3))
            assertTrue(locked(4))
            UserFlags.admin = true
            assertFalse(locked(4))
        } finally {
            UserTier.rank = oldRank
            UserFlags.admin = oldAdmin
            PayGate.show = false
        }
    }

    @Test fun trySetVideoModelBlocksProOnLiteRank() {
        val oldRank = UserTier.rank
        val oldAdmin = UserFlags.admin
        try {
            UserFlags.admin = false
            UserTier.rank = 0
            PayGate.show = false
            val st = GenSettings()
            st.videoModel = "veo"; st.videoRes = "720p"; st.videoDur = "4"
            assertFalse(trySetVideoModel(st, "veo-ultra"))
            assertTrue(PayGate.show)
            assertEquals("veo", st.videoModel)
            PayGate.show = false
            assertFalse(trySetVideoModel(st, "veo-pro"))
            assertEquals("veo", st.videoModel)
            // Lite -> Lite stays allowed.
            assertTrue(trySetVideoModel(st, "veo"))
            assertFalse(PayGate.show)
        } finally {
            UserTier.rank = oldRank
            UserFlags.admin = oldAdmin
            PayGate.show = false
        }
    }

    @Test fun sanitizeNeverLeaksVendorThroughFallback() {
        Lang.en = true
        val raw = "Powered by Gemini"
        val safe = sanitizeBotCopy(raw)
        assertFalse(safe.contains("Gemini", ignoreCase = true))
        val title = sanitizeBotCopy(raw).ifBlank { "NAJE" }
        assertFalse(title.contains("Gemini", ignoreCase = true))
        // Blank sanitized input falls back to a generic brand, never the raw copy.
        val blankSafe = sanitizeBotCopy("   ")
        assertTrue(blankSafe.isBlank())
        val generic = blankSafe.ifBlank { "NAJE" }
        assertEquals("NAJE", generic)
        Lang.en = false
        val genericAr = sanitizeBotCopy("   ").ifBlank { "ناجي" }
        assertEquals("ناجي", genericAr)
    }

    @Test fun fcmTokensMinusRemovesOnlyThisDevice() {
        val cur = JSONArray().put("a").put("b").put("").put("c")
        val next = Push.fcmTokensMinus(cur, "b")
        assertEquals(2, next.length())
        assertEquals("a", next.optString(0))
        assertEquals("c", next.optString(1))
        // Unknown token leaves the array untouched (caller skips the write).
        val same = Push.fcmTokensMinus(cur, "zzz")
        assertEquals(3, same.length())
    }
}
