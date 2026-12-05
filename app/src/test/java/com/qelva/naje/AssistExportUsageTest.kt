package com.qelva.naje

import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** dec3-82: assist launch intent, avatar export size clamp, wallet usage parsing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AssistExportUsageTest {
    // [1] The assist session must open the chat with the pinned intent.
    @Test fun assistIntentOpensChat() {
        val i = AssistLaunch.intent(RuntimeEnvironment.getApplication())
        assertEquals(Intent.ACTION_ASSIST, i.action)
        assertEquals("chat", i.getStringExtra("screen"))
        assertEquals("1", i.getStringExtra("assist"))
        assertEquals(MainActivity::class.java.name, i.component?.className)
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        assertEquals(flags, i.flags and flags)
    }

    // [2] The export size clamp is shared by PNG and SVG.
    @Test fun exportSizeClamped() {
        assertEquals(64, avatarExportSize(0))
        assertEquals(64, avatarExportSize(-5))
        assertEquals(512, avatarExportSize(512))
        assertEquals(2048, avatarExportSize(9000))
    }

    // [3] Wallet usage parsing: family folding and totals.
    @Test fun spendGroupsFoldsFamilies() {
        val u = JSONObject().put("totalPoints", 41.2).put("days", JSONArray()
            .put(JSONObject().put("byKind", JSONObject().put("text_out", 12.4).put("text_in", 3.1).put("image_hd", 14.0)))
            .put(JSONObject().put("byKind", JSONObject().put("live_audio", 8.5).put("tts_core", 3.2))))
        val groups = spendGroups(u).toMap()
        assertEquals(15.5, groups["text"]!!, 1e-9)
        assertEquals(14.0, groups["image"]!!, 1e-9)
        assertEquals(8.5, groups["live"]!!, 1e-9)
        assertEquals(3.2, groups["tts"]!!, 1e-9)
        assertEquals(41.2, usageTotal(u), 1e-9)
    }

    @Test fun spendGroupsHandlesMissingAndLegacyShapes() {
        assertTrue(spendGroups(null).isEmpty())
        assertEquals(0.0, usageTotal(null), 1e-9)
        assertTrue(spendGroups(JSONObject()).isEmpty())
        assertEquals(0.0, usageTotal(JSONObject()), 1e-9)
        // Older servers send byFeature; aliases fill the total.
        val legacy = JSONObject().put("total_points", 7.0).put("days", JSONArray()
            .put(JSONObject().put("byFeature", JSONObject().put("video_hd", 7.0))))
        assertEquals(listOf("video" to 7.0), spendGroups(legacy))
        assertEquals(7.0, usageTotal(legacy), 1e-9)
        // Primary total key wins; Top 4 + the rest bucket.
        val many = JSONObject().put("totalPoints", 60.0).put("points", 1.0).put("days", JSONArray().put(JSONObject()
            .put("byKind", JSONObject().put("a_x", 6.0).put("b_x", 5.0).put("c_x", 4.0).put("d_x", 3.0).put("e_x", 2.0).put("f_x", 1.0))))
        assertEquals(60.0, usageTotal(many), 1e-9)
        val g = spendGroups(many)
        assertEquals(5, g.size)
        assertEquals("other", g.last().first)
        assertEquals(3.0, g.last().second, 1e-9)
    }

    @Test fun previewUsageMatchesParser() {
        // The preview fixture must stay parseable by the real parser (no stale empty states in shots).
        val u = previewUsage()
        assertEquals(41.2, usageTotal(u), 1e-9)
        assertEquals(41.2, spendGroups(u).sumOf { it.second }, 1e-6)
    }
}
