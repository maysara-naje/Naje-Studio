package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** android-GenControls-68 findings 5–7: image sources carry media, no fake deliverables, safe settle. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AgentFindingsTest {

    @Before
    fun setUp() {
        Lang.en = false
    }

    // Finding 5: upload stamping + compact forwarding.
    @Test
    fun stampSourceUploadRecordsFetchableMedia() {
        val src = JSONObject().put("title", "logo.png").put("type", "image").put("content", "Reference image")
        stampSourceUpload(src, "https://cdn.example/i.png", "file_1", "image/png")
        assertEquals("https://cdn.example/i.png", src.optString("url"))
        assertEquals("file_1", src.optString("fileId"))
        assertEquals("image/png", src.optString("mimeType"))
        // A later stamp never wipes the recorded mime.
        stampSourceUpload(src, null, null, "image/jpeg")
        assertEquals("image/png", src.optString("mimeType"))
        assertEquals("https://cdn.example/i.png", src.optString("url"))
    }

    @Test
    fun compactSourcesForwardsUrlAndFileId() {
        val src = JSONObject().put("title", "logo.png").put("type", "image")
            .put("content", "Reference image: logo.png")
            .put("url", "https://cdn.example/i.png").put("fileId", "file_1").put("mimeType", "image/png")
        val arr = compactSources(listOf(src), "sources")
        assertEquals(1, arr.length())
        assertEquals("https://cdn.example/i.png", arr.getJSONObject(0).optString("url"))
        assertEquals("file_1", arr.getJSONObject(0).optString("fileId"))
        assertEquals("image/png", arr.getJSONObject(0).optString("mimeType"))
    }

    @Test
    fun sanitizeStripsLocalPreviewButKeepsRemoteUrl() {
        val src = JSONObject().put("title", "logo.png").put("type", "image")
            .put("previewUrl", "file:///cache/agent_sources/1_logo.png")
            .put("url", "https://cdn.example/i.png")
        val arr = sanitizeSourcesForRemote(listOf(src))
        assertFalse(arr.getJSONObject(0).has("previewUrl"))
        assertEquals("https://cdn.example/i.png", arr.getJSONObject(0).optString("url"))
    }

    // Finding 6: pending/partial outputs synthesize to null, real payloads still synthesize.
    @Test
    fun videoOperationWithoutUrlSynthesizesNothing() {
        assertNull(synthesizeToolArtifact("m", "s", "t", "video_director", "Clip", JSONObject().put("videoOperationName", "op_1")))
        val art = synthesizeToolArtifact("m", "s", "t", "video_director", "Clip", JSONObject().put("videoUrl", "https://cdn.example/v.mp4"))
        assertNotNull(art)
        assertEquals("video", art!!.optString("type"))
        assertEquals("https://cdn.example/v.mp4", art.optString("url"))
    }

    @Test
    fun audioTitleWithoutFileSynthesizesNothing() {
        assertNull(synthesizeToolArtifact("m", "s", "t", "voice_narration", "Line", JSONObject().put("trackTitle", "Intro")))
        val art = synthesizeToolArtifact("m", "s", "t", "audio_music_lab", "Song", JSONObject().put("audioUrl", "https://cdn.example/a.mp3").put("trackTitle", "Song"))
        assertNotNull(art)
        assertEquals("audio", art!!.optString("type"))
    }

    @Test
    fun codeProjectNeedsFilesOrPreview() {
        assertNull(synthesizeToolArtifact("m", "s", "t", "fullstack_engineer", "Site", JSONObject().put("projectName", "Site")))
        assertNotNull(synthesizeToolArtifact("m", "s", "t", "fullstack_engineer", "Site",
            JSONObject().put("projectName", "Site").put("files", JSONArray().put(JSONObject().put("path", "index.html")))))
        assertNotNull(synthesizeToolArtifact("m", "s", "t", "fullstack_engineer", "Site",
            JSONObject().put("projectName", "Site").put("previewHtml", "<html></html>")))
    }

    @Test
    fun researchNeedsSourcesOrReport() {
        assertNull(synthesizeToolArtifact("m", "s", "t", "deep_web_researcher", "Report", JSONObject()))
        assertNotNull(synthesizeToolArtifact("m", "s", "t", "deep_web_researcher", "Report",
            JSONObject().put("sources", JSONArray().put(JSONObject().put("title", "s")))))
        assertNotNull(synthesizeToolArtifact("m", "s", "t", "web_grounding", "Report",
            JSONObject().put("reportMarkdown", "# findings")))
    }

    @Test
    fun documentNeedsReadablePayload() {
        assertNull(synthesizeToolArtifact("m", "s", "t", "document_architect", "Doc", JSONObject()))
        assertNotNull(synthesizeToolArtifact("m", "s", "t", "document_architect", "Doc", JSONObject().put("content", "hello")))
        assertNotNull(synthesizeToolArtifact("m", "s", "t", "compose_artifact", "Deck",
            JSONObject().put("slides", JSONArray().put(JSONObject()))))
    }

    @Test
    fun establishedPayloadsStillSynthesize() {
        assertNotNull(synthesizeToolArtifact("m", "s", "t", "image_studio", "Art", JSONObject().put("url", "https://cdn.example/i.png")))
        assertNotNull(synthesizeToolArtifact("m", "s", "t", "brand_identity", "Brand", JSONObject().put("palette", JSONObject().put("primary", "#111111"))))
    }

    // Finding 7: pure settle decision.
    @Test
    fun staleMissionTargetSettlesOnlyStaleExecuting() {
        val now = 1_700_000_000_000L
        fun mission(status: String, updatedAt: Long, steps: JSONArray) = JSONObject()
            .put("_id", "m1").put("status", status).put("updatedAt", updatedAt).put("steps", steps)

        fun stepsOf(vararg s: String) = JSONArray().apply { s.forEach { put(JSONObject().put("status", it)) } }

        // Fresh heartbeat: no settle.
        assertNull(staleMissionTarget(mission("executing", now - 60_000L, stepsOf("running")), now))
        // Exactly at the boundary: no settle.
        assertNull(staleMissionTarget(mission("executing", now - 20 * 60_000L, stepsOf("running")), now))
        // Stale with every step done: complete.
        assertEquals("completed", staleMissionTarget(mission("executing", now - 21 * 60_000L, stepsOf("completed", "completed")), now))
        // Stale mid-run: fail.
        assertEquals("failed", staleMissionTarget(mission("executing", now - 21 * 60_000L, stepsOf("completed", "running")), now))
        // Non-executing or timeless docs: never settle.
        assertNull(staleMissionTarget(mission("completed", now - 60 * 60_000L, stepsOf("completed")), now))
        assertNull(staleMissionTarget(JSONObject().put("status", "executing").put("steps", stepsOf("running")), now))
        assertTrue(staleMissionTarget(mission("completed", now, stepsOf())) == null)
    }
}
