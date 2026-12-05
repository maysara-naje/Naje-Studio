package com.qelva.naje

import androidx.test.core.app.ApplicationProvider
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

/** Regression tests for the android-WebChat-199 review findings [1]/[2]/[4]/[5]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WebChatFixTest {

    private fun ctx() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun pdfDoc(filename: String, body: String = "0123456789ABCDEF0123456789ABCDEF-doc-body"): JSONObject {
        val b64 = android.util.Base64.encodeToString(body.toByteArray(), android.util.Base64.DEFAULT)
        return JSONObject().put("pdfBase64", b64).put("filename", filename)
    }

    @Test
    fun docFilesKeepsTraversalInsideDocsDir() {
        val c = ctx()
        val out = docFiles(c, pdfDoc("../../shared_prefs/prefs.xml"))
        assertEquals(1, out.size)
        val f = File(out[0].removePrefix("file://"))
        val docs = File(c.cacheDir, "docs").canonicalFile
        assertTrue(f.canonicalPath.startsWith(docs.path + File.separator))
        assertFalse(f.canonicalPath.contains("shared_prefs"))
        f.delete()
    }

    @Test
    fun docFilesBadBase64DoesNotCrash() {
        val c = ctx()
        val out = docFiles(c, JSONObject().put("pdfBase64", "!!!not-valid-base64-!!!-0123456789").put("filename", "x.pdf"))
        assertTrue(out.isEmpty())
        assertTrue(docFiles(c, null).isEmpty())
        assertTrue(docFiles(c, JSONObject()).isEmpty())
    }

    @Test
    fun docFilesSameNameDoesNotOverwrite() {
        val c = ctx()
        val first = docFiles(c, pdfDoc("NajeAI_Document.pdf", "0123456789ABCDEF0123456789ABCDEF-first-body"))
        val second = docFiles(c, pdfDoc("NajeAI_Document.pdf", "0123456789ABCDEF0123456789ABCDEF-second-body"))
        assertEquals(1, first.size)
        assertEquals(1, second.size)
        assertFalse(first[0] == second[0])
        val f1 = File(first[0].removePrefix("file://"))
        val f2 = File(second[0].removePrefix("file://"))
        assertTrue(f1.exists())
        assertTrue(f2.exists())
        assertFalse(f1.readBytes().contentEquals(f2.readBytes()))
        f1.delete()
        f2.delete()
    }

    @Test
    fun docFilesTextBodyIsSanitizedAndUnique() {
        val c = ctx()
        val evil = JSONObject().put("textBody", "hello").put("filename", "../../etc/note.txt")
        val a = docFiles(c, evil)
        val b = docFiles(c, JSONObject().put("textBody", "world").put("filename", "note.txt"))
        assertEquals(1, a.size)
        assertEquals(1, b.size)
        val docs = File(c.cacheDir, "docs").canonicalFile
        assertTrue(File(a[0].removePrefix("file://")).canonicalPath.startsWith(docs.path + File.separator))
        assertFalse(a[0] == b[0])
        File(a[0].removePrefix("file://")).delete()
        File(b[0].removePrefix("file://")).delete()
    }

    @Test
    fun resolveUniqueSafeFileStaysUniqueAndInsideDir() {
        val dir = File.createTempFile("naje-unique", "dir").apply { delete(); mkdirs() }
        try {
            val a = resolveUniqueSafeFile(dir, "report.pdf")
            assertEquals("report.pdf", a.name)
            a.writeText("v1")
            val b = resolveUniqueSafeFile(dir, "report.pdf")
            assertFalse(a.path == b.path)
            assertTrue(b.name.startsWith("report_"))
            assertTrue(b.name.endsWith(".pdf"))
            val escaped = resolveUniqueSafeFile(dir, "../../../evil.xml")
            assertEquals("evil.xml", escaped.name)
            assertTrue(escaped.canonicalPath.startsWith(dir.canonicalPath + File.separator))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun composerCanSendGatesBusyMediaButAllowsTextSteerAndFiles() {
        // Media modes: busy blocks (no double-spend), even with text typed.
        assertFalse(composerCanSend(hasText = true, hasReadyFiles = false, waiting = false, busy = true, textBox = false))
        // Text modes keep steering while busy.
        assertTrue(composerCanSend(hasText = true, hasReadyFiles = false, waiting = false, busy = true, textBox = true))
        // Idle media send with ready files but no text (reference photo + style).
        assertTrue(composerCanSend(hasText = false, hasReadyFiles = true, waiting = false, busy = false, textBox = false))
        // Uploads still in flight block everything.
        assertFalse(composerCanSend(hasText = true, hasReadyFiles = true, waiting = true, busy = false, textBox = true))
        assertFalse(composerCanSend(hasText = false, hasReadyFiles = false, waiting = false, busy = false, textBox = true))
    }

    @Test
    fun composerShowStopOnlyWhenBusyWithHandler() {
        assertTrue(composerShowStop(busy = true, hasOnStop = true, textBox = false, canSend = false))
        // Busy text box with steerable input keeps Send, not Stop.
        assertFalse(composerShowStop(busy = true, hasOnStop = true, textBox = true, canSend = true))
        // Busy text box with empty input shows Stop.
        assertTrue(composerShowStop(busy = true, hasOnStop = true, textBox = true, canSend = false))
        assertFalse(composerShowStop(busy = false, hasOnStop = true, textBox = false, canSend = true))
        assertFalse(composerShowStop(busy = true, hasOnStop = false, textBox = false, canSend = false))
    }

    @Test
    fun chatTypeOfNeverThrowsForUnknownIds() {
        assertNotNull(chatTypeOf("text"))
        assertNotNull(chatTypeOf("image"))
        assertNull(chatTypeOf("general"))
        assertNull(chatTypeOf("agent"))
        assertNull(chatTypeOf("cv"))
        assertNull(chatTypeOf("brand"))
        assertNull(chatTypeOf(""))
        // Callers fall back instead of crashing.
        assertEquals("general", chatTypeOf("general")?.label ?: "general")
        assertEquals("", chatTypeOf("general")?.hint.orEmpty())
    }
}
