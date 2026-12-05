package com.qelva.naje

import org.json.JSONArray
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
import java.io.File

/** Regression tests for the dec3 SourceLib-194 review findings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SourceLibFixTest {

    // [1] Upload cap: declared-size pre-check boundary (readCapped enforces the same cap mid-stream).
    @Test
    fun uploadCapBoundary() {
        assertFalse(isSourceUploadTooLarge(-1L)) // unknown size -> streaming guard decides
        assertFalse(isSourceUploadTooLarge(0L))
        assertFalse(isSourceUploadTooLarge(SOURCE_MAX_BYTES.toLong()))
        assertFalse(isSourceUploadTooLarge((15 * 1024 * 1024).toLong()))
        assertTrue(isSourceUploadTooLarge(SOURCE_MAX_BYTES.toLong() + 1))
        assertTrue(isSourceUploadTooLarge(300L * 1024 * 1024))
    }

    // [2] Remote history docs map to chat state; blank roles are skipped, unknown roles read as assistant.
    @Test
    fun mapsUserMessageWithImagesAndUsage() {
        val doc = JSONObject()
            .put("_id", "m1")
            .put("role", "user")
            .put("content", "hello")
            .put("images", JSONArray().put("data:image/jpeg;base64,AAA"))
            .put("usage", JSONObject().put("charged", 0.25))
        val m = mapSourceChatMessage(doc)
        assertNotNull(m)
        assertEquals("m1", m!!.id)
        assertEquals("user", m.role)
        assertEquals("hello", m.content)
        assertEquals(listOf("data:image/jpeg;base64,AAA"), m.images)
        assertEquals(0.25, m.usageCharged!!, 1e-9)
    }

    @Test
    fun mapsAssistantMessageWithCostPointsFallbackAndDocument() {
        val docData = JSONObject().put("title", "summary").put("extension", "md")
        val doc = JSONObject()
            .put("_id", "m2")
            .put("role", "assistant")
            .put("content", "reply")
            .put("documentData", docData)
            .put("usage", JSONObject().put("cost", JSONObject().put("points", 1.5)))
        val m = mapSourceChatMessage(doc)!!
        assertEquals("assistant", m.role)
        assertEquals("reply", m.content)
        assertEquals("summary", m.documentData!!.optString("title"))
        assertEquals(1.5, m.usageCharged!!, 1e-9)
    }

    @Test
    fun blankRoleIsSkippedAndUnknownRoleReadsAsAssistant() {
        assertNull(mapSourceChatMessage(JSONObject().put("role", "").put("content", "x")))
        val m = mapSourceChatMessage(JSONObject().put("_id", "m3").put("role", "system").put("content", "y"))!!
        assertEquals("assistant", m.role)
        assertEquals("m3", m.id)
    }

    @Test
    fun fallsBackToIdFieldThenGeneratesId() {
        val byId = mapSourceChatMessage(JSONObject().put("id", "abc").put("role", "user").put("content", "x"))!!
        assertEquals("abc", byId.id)
        val generated = mapSourceChatMessage(JSONObject().put("role", "user").put("content", "same"))!!
        assertTrue(generated.id.startsWith("r_"))
    }

    // [5][6] The Workspace sheet must never claim file creation or Google OAuth again.
    @Test
    fun workspaceSheetMakesNoCreationOrOAuthClaims() {
        val root = listOf(File("app/src/main/java"), File("src/main/java")).first { it.exists() }
        val src = File(root, "com/qelva/naje/SourceLib.kt").readText()
        val banned = listOf(
            "via Google OAuth",
            "Google OAuth",
            "Create File Now",
            "Instant Create",
            "إنشاء الملف الآن",
            "إنشاء وتصدير فوري",
            "Connected directly to",
            "ربط مباشر مع",
            "Google Connectors",
        )
        val hits = banned.filter { src.contains(it) }
        assertTrue("Fake workspace claims still present: $hits", hits.isEmpty())
    }
}
