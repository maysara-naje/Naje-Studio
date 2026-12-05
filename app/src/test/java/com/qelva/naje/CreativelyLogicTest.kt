package com.qelva.naje

import androidx.compose.ui.geometry.Offset
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Contract + logic tests for the Creatively studio fixes (dec3 Creatively-1 findings). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CreativelyLogicTest {

    @get:Rule
    val tmp = TemporaryFolder()

    // [1] Client endpoint contract: every standalone-studio call stays on /api/creatively/*.
    @Test fun endpointContract() {
        assertEquals("/api/creatively/generate", CreativelyEndpoints.GENERATE)
        assertEquals("/api/creatively/video-status", CreativelyEndpoints.VIDEO_STATUS)
        assertEquals("/api/creatively/gallery", CreativelyEndpoints.GALLERY)
        assertEquals("/api/creatively/designs/rate", CreativelyEndpoints.RATE)
        val url = CreativelyEndpoints.videoDownload("op 1&x=2")
        assertTrue(url.startsWith("https://naje-ai.qelvaai.com/api/creatively/video-download?operationName="))
        assertTrue(url.contains("op+1%26x%3D2"))
        assertFalse(url.contains(" "))
    }

    // [4] Blank inputs must stay blank so generate() can refuse before billing.
    @Test fun blankPromptStaysBlank() {
        val out = buildCreativeBasePrompt(null, emptyMap(), "   ", "  ") { it.optString("id") }
        assertEquals("", out)
    }

    @Test fun promptAndLogoNameCompose() {
        val out = buildCreativeBasePrompt(null, emptyMap(), "  coffee shop  ", "Sumac") { it.optString("id") }
        assertTrue(out.contains("Project Details: coffee shop"))
        assertTrue(out.contains("Logo Name: Sumac"))
    }

    @Test fun fieldsModeUsesStableValuesAndSkipsBadEntries() {
        val fields = JSONArray().apply {
            put(JSONObject().put("id", "resultType").put("labelAr", "النوع").put("labelEn", "Type"))
            put("not-an-object")
            put(JSONObject.NULL)
        }
        val out = buildCreativeBasePrompt(fields, mapOf("resultType" to "video"), "", "") { it.optString("id") }
        assertEquals("resultType: video", out)
    }

    // [14] Non-object option entries never crash the form.
    @Test fun safeFormOptionsSkipsNonObjects() {
        val f = JSONObject().put("options", JSONArray().apply {
            put(JSONObject().put("id", "a"))
            put("b")
            put(JSONObject.NULL)
            put(42)
        })
        val opts = safeFormOptions(f)
        assertEquals(1, opts.size)
        assertEquals("a", opts[0].optString("id"))
        assertTrue(safeFormOptions(JSONObject()).isEmpty())
    }

    // [15] The stored value is the stable id, never the translated label.
    @Test fun formOptionValuePrefersStableId() {
        assertEquals("video", formOptionValue(JSONObject().put("id", "video").put("labelAr", "فيديو").put("labelEn", "Video")))
        assertEquals("v2", formOptionValue(JSONObject().put("value", "v2").put("labelEn", "Label")))
        assertEquals("Only", formOptionValue(JSONObject().put("labelEn", "Only")))
        assertEquals("", formOptionValue(JSONObject()))
    }

    // [8] XML attribute escaping for the SVG wrapper.
    @Test fun escapeXmlAttrEscapes() {
        assertEquals("a&amp;b&quot;c&lt;d&gt;e", escapeXmlAttr("a&b\"c<d>e"))
        assertEquals("plain", escapeXmlAttr("plain"))
    }

    // [10] Raw server errors are scrubbed; technical ones collapse to null (generic message).
    @Test fun scrubServerErrorCollapsesTechnical() {
        assertNull(scrubServerError(null))
        assertNull(scrubServerError("   "))
        assertNull(scrubServerError("null"))
        assertNull(scrubServerError("{\"code\":500}"))
        assertNull(scrubServerError("404 not found"))
        assertNull(scrubServerError("Error: upstream failed"))
    }

    @Test fun scrubServerErrorKeepsHumanText() {
        assertEquals("try again later", scrubServerError("try again later"))
    }

    @Test fun scrubServerErrorMasksProviderName() {
        val scrubbed = scrubServerError("veo-3.1 quota exceeded")
        assertNotNull(scrubbed)
        assertFalse(scrubbed!!.contains("veo", ignoreCase = true))
    }

    // [7] Fatal classification: 4xx (except 429) stops polling at once.
    @Test fun fatalVideoStatusError() {
        assertTrue(isFatalVideoStatusError(ApiError("nope", 404)))
        assertTrue(isFatalVideoStatusError(ApiError("denied", 403)))
        assertFalse(isFatalVideoStatusError(ApiError("slow down", 429)))
        assertFalse(isFatalVideoStatusError(ApiError("boom", 500)))
        assertFalse(isFatalVideoStatusError(ApiError("net", -1)))
        assertFalse(isFatalVideoStatusError(RuntimeException("x")))
    }

    // [6] Cache hygiene: old creative videos are dropped, fresh ones kept.
    @Test fun cleanupOldCreativeVideosDropsOnlyStale() {
        val dir = tmp.newFolder("cache")
        val old = File(dir, "creative_video_1.mp4").apply { writeBytes(ByteArray(8)); setLastModified(0L) }
        val fresh = File(dir, "creative_video_2.mp4").apply { writeBytes(ByteArray(8)) }
        val other = File(dir, "notes.txt").apply { writeBytes(ByteArray(8)); setLastModified(0L) }
        cleanupOldCreativeVideos(dir, nowMs = 25L * 60 * 60 * 1000)
        assertFalse(old.exists())
        assertTrue(fresh.exists())
        assertTrue(other.exists())
    }

    // [13] Doodle export renders real PNG bytes, rejects bad sizes.
    @Test fun doodleExportProducesPng() {
        val strokes = listOf(
            DoodleStroke(listOf(Offset(2f, 2f), Offset(8f, 8f), Offset(14f, 4f)), -0x10000, 3f),
            DoodleStroke(listOf(Offset(5f, 5f)), -0xff0100, 2f),
        )
        val png = doodleStrokesToPngBytes(strokes, 16, 16, -0x1)
        assertNotNull(png)
        assertTrue(png!!.size > 16)
        assertEquals(0x89.toByte(), png[0])
        assertEquals(0x50.toByte(), png[1])
        assertEquals(0x4E.toByte(), png[2])
        assertEquals(0x47.toByte(), png[3])
    }

    @Test fun doodleExportRejectsBadSize() {
        assertNull(doodleStrokesToPngBytes(emptyList(), 0, 16, -0x1))
        assertNull(doodleStrokesToPngBytes(emptyList(), 16, -1, -0x1))
        assertNull(doodleStrokesToPngBytes(emptyList(), 5000, 16, -0x1))
    }
}
