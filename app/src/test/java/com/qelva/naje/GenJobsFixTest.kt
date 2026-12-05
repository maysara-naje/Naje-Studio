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

/**
 * Bug A (attachments never reach the model): /api/generate `files` entries must carry
 * inline `data` even when the upload already produced url/fileId — the server only
 * reads `data`/`base64` into the model. Bug B (generated image stuck at 95%): a job
 * parked in `finalizing`/>=95 must resolve from the durable server result message
 * (`messages/assistant_{jobId}`) instead of waiting until maxMs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GenJobsFixTest {

    @Test fun dataUrlNormalizesRawBase64() {
        assertEquals(
            "data:image/png;base64,abcd",
            chatFileDataUrl("image/png", "abcd"),
        )
    }

    @Test fun dataUrlPassesThroughFullDataUrl() {
        val full = "data:image/jpeg;base64,xyz="
        assertEquals(full, chatFileDataUrl("image/png", full))
    }

    @Test fun dataUrlRejectsBlanks() {
        assertNull(chatFileDataUrl("image/png", null))
        assertNull(chatFileDataUrl("image/png", "  "))
        assertNull(chatFileDataUrl("image/png", "null"))
        assertEquals("data:application/octet-stream;base64,abcd", chatFileDataUrl("", "abcd"))
    }

    @Test fun uploadedFileKeepsInlineData() {
        // Regression: url + fileId present must NOT drop `data` (the model input).
        val e = generateFileEntry(
            OutgoingGenerateFile(
                name = "red42.png",
                mimeType = "image/png",
                base64 = "abcd",
                url = "https://api.example.com/v1/files/abc/content",
                fileId = "abc",
            ),
        )
        assertEquals("red42.png", e.optString("name"))
        assertEquals("image/png", e.optString("mimeType"))
        assertEquals("data:image/png;base64,abcd", e.optString("data"))
        assertEquals("https://api.example.com/v1/files/abc/content", e.optString("url"))
        assertEquals("abc", e.optString("fileId"))
    }

    @Test fun filesParamPutsSourceImageFirst() {
        val arr = buildGenerateFilesParam(
            listOf(
                OutgoingGenerateFile("a.png", "image/png", base64 = "qq=="),
            ),
            sourceImageDataUrl = "data:image/png;base64,src==",
        )
        assertEquals(2, arr.length())
        assertEquals("source_image.png", arr.getJSONObject(0).optString("name"))
        assertEquals("data:image/png;base64,qq==", arr.getJSONObject(1).optString("data"))
    }

    @Test fun lateStageDetection() {
        assertTrue(isLateStageJob("finalizing", 95))
        assertTrue(isLateStageJob("FINALIZING", 10))
        assertTrue(isLateStageJob("generating", 95))
        assertTrue(isLateStageJob("generating", 100))
        assertFalse(isLateStageJob("generating", 60))
        assertFalse(isLateStageJob("generating", null))
        assertFalse(isLateStageJob("completed", 100))
        assertFalse(isLateStageJob(null, null))
    }

    @Test fun resultMessageBuildsCompletedDoc() {
        val msg = JSONObject()
            .put("content", "done")
            .put("jobId", "j1")
            .put("jobKind", "image")
            .put("mediaUrls", org.json.JSONArray().put("https://cdn.example.com/x.png"))
        val done = completedFromResultMessage(msg)
        assertNotNull(done)
        assertEquals("completed", done!!.optString("status"))
        assertEquals("done", done.optString("message"))
        assertTrue(extractGeneratedMedia(done, "image").any { it.contains("x.png") })
    }

    @Test fun resultMessageRejectsErrorsAndEmpties() {
        assertNull(
            completedFromResultMessage(
                JSONObject().put("isError", true)
                    .put("mediaUrls", org.json.JSONArray().put("https://cdn.example.com/x.png")),
            ),
        )
        assertNull(completedFromResultMessage(JSONObject().put("content", "hello")))
    }
}
