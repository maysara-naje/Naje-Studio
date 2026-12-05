package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dec3-fix android-BuildSettingsDesign-80: regression tests for the three HIGH findings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Dec3Fix80Test {

    private fun token(name: String, value: String) =
        JSONObject().put("name", name).put("value", value).put("kind", "color")

    // ---- finding 1: BuildSettingsDesign never throws on malformed server arrays ----

    @Test fun designTokensKeepsValidRows() {
        val data = JSONObject().put("tokens", JSONArray().put(token("--bg", "#fff")).put(token("--ink", "#000")))
        val out = designTokensOf(data)
        assertEquals(2, out.size)
        assertEquals("--bg", out[0].optString("name"))
    }

    @Test fun designTokensSkipsJunkWithoutThrowing() {
        val arr = JSONArray()
            .put(token("--bg", "#fff"))
            .put("a string row")
            .put(JSONObject.NULL)
            .put(42)
            .put(JSONArray())
            .put(token("--ink", "#000"))
        val out = designTokensOf(JSONObject().put("tokens", arr))
        assertEquals(listOf("--bg", "--ink"), out.map { it.optString("name") })
    }

    @Test fun designTokensHandlesMissingShapes() {
        assertTrue(designTokensOf(null).isEmpty())
        assertTrue(designTokensOf(JSONObject()).isEmpty())
        assertTrue(designTokensOf(JSONObject().put("tokens", JSONObject().put("name", "x"))).isEmpty())
        assertTrue(designTokensOf(JSONObject().put("tokens", JSONArray())).isEmpty())
    }

    @Test fun designStringsKeepsEveryStringSkipsJunk() {
        val arr = JSONArray()
            .put("Inter")
            .put("")
            .put(JSONObject.NULL)
            .put(42)
            .put(JSONObject().put("name", "x"))
            .put(JSONArray())
            .put("Cairo")
        assertEquals(listOf("Inter", "", "Cairo"), designStringsOf(JSONObject().put("fonts", arr), "fonts"))
    }

    @Test fun designStringsHandlesMissingShapes() {
        assertTrue(designStringsOf(null, "fonts").isEmpty())
        assertTrue(designStringsOf(JSONObject(), "routes").isEmpty())
        assertTrue(designStringsOf(JSONObject().put("routes", "not-an-array"), "routes").isEmpty())
    }

    // ---- finding 2: ChatsSheet merge + row-id helpers ----

    @Test fun remoteRowIdAcceptsOnlyNonBlankStrings() {
        assertEquals("abc", remoteRowId(JSONObject().put("_id", "abc")))
        assertEquals("abc", remoteRowId(JSONObject().put("_id", "  abc  ")))
        assertNull(remoteRowId(JSONObject()))
        assertNull(remoteRowId(JSONObject().put("_id", "")))
        assertNull(remoteRowId(JSONObject().put("_id", "   ")))
        assertNull(remoteRowId(JSONObject().put("_id", 42)))
        assertNull(remoteRowId(JSONObject().put("_id", JSONObject.NULL)))
        assertNull(remoteRowId(JSONObject().put("_id", JSONObject().put("x", 1))))
    }

    @Test fun mergePrefersBrandDropsHiddenAndSorts() {
        val base = listOf(
            ChatItem("b1", "base new", 300L, "text"),
            ChatItem("shared", "base stale", 100L, "text"),
            ChatItem("gone", "hidden", 400L, "text"),
        )
        val local = listOf(ChatItem("l1", "local", 200L, "text"))
        val brand = listOf(ChatItem("shared", "brand wins", 150L, "brand"))
        val out = mergeChatLists(base, local, brand) { it == "gone" }
        assertEquals(listOf("b1", "l1", "shared"), out.map { it.id })
        assertEquals("brand wins", out.first { it.id == "shared" }.title)
        assertEquals(listOf(300L, 200L, 150L), out.map { it.at })
    }

    @Test fun mergeIsStableAcrossIdenticalPayloads() {
        // The pull-to-refresh fix relies on this: same payload -> same merged list, and the
        // spinner is cleared by the load itself, not by observing a list change.
        val base = listOf(ChatItem("a", "A", 10L, "text"), ChatItem("b", "B", 20L, "text"))
        val first = mergeChatLists(base, emptyList(), emptyList()) { false }
        val second = mergeChatLists(base, emptyList(), emptyList()) { false }
        assertEquals(first, second)
    }

    // ---- finding 3: ImageStudio mask keeps the source aspect ratio ----

    @Test fun maskKeepsLandscapeAspect() {
        val (w, h) = maskSizeFor(3000f, 2000f)
        assertEquals(1600, w)
        assertEquals(1066, h)
    }

    @Test fun maskKeepsPortraitAspect() {
        val (w, h) = maskSizeFor(2000f, 3000f)
        assertEquals(1066, w)
        assertEquals(1600, h)
    }

    @Test fun maskNeverUpscales() {
        assertEquals(800 to 600, maskSizeFor(800f, 600f))
        assertEquals(1600 to 1600, maskSizeFor(1600f, 1600f))
        assertEquals(100 to 50, maskSizeFor(100f, 50f))
    }

    @Test fun maskFallsBackOnBadInput() {
        assertEquals(64 to 64, maskSizeFor(0f, 0f))
        assertEquals(64 to 64, maskSizeFor(-5f, 200f))
        assertEquals(64 to 64, maskSizeFor(Float.NaN, Float.NaN))
    }
}
