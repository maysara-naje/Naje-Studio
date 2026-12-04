package com.qelva.naje

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Source
import okio.Timeout
import okio.buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Findings 1/2/5/10/11/12/13: focused unit tests for the SSE core in
 * [NajeChatStreamingUi.kt]. Pure-logic paths only (no balance fields in the
 * fixtures, so `Dispatchers.Main` is never touched and plain JUnit suffices).
 * Robolectric runner is required only because `org.json` is an Android stub
 * in unit tests (same as every other test in this module).
 */
@RunWith(RobolectricTestRunner::class)
class NajeChatStreamingUiTest {

    // -- fixtures -----------------------------------------------------------

    private fun responseOf(body: String, contentType: String? = null): Response {
        val req = Request.Builder()
            .url("https://example.com/api/generate")
            .post("".toRequestBody())
            .build()
        val rb = Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody("application/json".toMediaType()))
        if (contentType != null) rb.header("Content-Type", contentType)
        return rb.build()
    }

    /** Feeds [bytes] one byte per read — worst-case TCP fragmentation. */
    private class ByteAtATime(private val bytes: ByteArray) : Source {
        var pos = 0
        override fun read(sink: Buffer, byteCount: Long): Long {
            if (pos >= bytes.size) return -1
            sink.write(bytes, pos, 1)
            pos++
            return 1
        }

        override fun timeout(): Timeout = Timeout.NONE
        override fun close() {}
    }

    private fun chunkedSource(text: String): BufferedSource =
        ByteAtATime(text.toByteArray(Charsets.UTF_8)).buffer()

    // -- finding 2: {"error": null} must not fail --------------------------------

    @Test fun errorNullIsNotFailure(): Unit = runBlocking {
        val acc = accumulateSse("data: {\"error\": null, \"text\": \"hi\"}\n\n")
        assertEquals("hi", acc)
    }

    @Test fun errorStringStillThrows(): Unit = runBlocking {
        try {
            accumulateSse("data: {\"error\": \"boom happened\"}")
            fail("expected ApiError")
        } catch (e: ApiError) {
            assertTrue(e.message!!.contains("boom happened"))
        }
    }

    // -- finding 11/1: framing, [DONE] trim, UTF-8 splits ------------------------

    @Test fun doneWithTrailingSpaceTerminates(): Unit = runBlocking {
        var acc = ""
        var fallbacks = 0
        readNajeSse(
            Buffer().writeUtf8("data: {\"text\": \"a\"}\n\ndata: [DONE]  \n\n"),
            onEvent = { acc = applyNajeChunk(acc, it) },
            onRawFallback = { fallbacks++ },
        )
        assertEquals("a", acc)
        assertEquals(0, fallbacks)
    }

    @Test fun utf8SplitAcrossOneByteChunksStaysIntact(): Unit = runBlocking {
        val want = "مرحبا 🌍 أهلاً"
        var acc = ""
        val fallbacks = mutableListOf<String>()
        readNajeSse(
            chunkedSource("data: {\"text\": \"$want\"}\n\ndata: [DONE]\n\n"),
            onEvent = { acc = applyNajeChunk(acc, it) },
            onRawFallback = { fallbacks.add(it) },
        )
        assertEquals(want, acc)
        assertFalse(acc.contains("�"))
        assertTrue(fallbacks.isEmpty())
    }

    @Test fun multiDataLinesJoinPerSpec(): Unit = runBlocking {
        var acc = ""
        readNajeSse(
            Buffer().writeUtf8("data: {\"text\":\ndata: \"hi\"}\n\ndata: [DONE]\n\n"),
            onEvent = { acc = applyNajeChunk(acc, it) },
        )
        assertEquals("hi", acc)
    }

    // -- finding 5: raw JSON never leaks into chat text --------------------------

    @Test fun jsonLookingFallbackIsNotInjected(): Unit = runBlocking {
        var acc = ""
        val fallbacks = mutableListOf<String>()
        readNajeSse(
            Buffer().writeUtf8("data: {not json}\n\ndata: [DONE]\n\n"),
            onEvent = { acc = applyNajeChunk(acc, it) },
            onRawFallback = { fallbacks.add(it) },
        )
        assertEquals("", acc)
        assertTrue(fallbacks.isEmpty())
    }

    @Test fun plainTextFallbackStillForwarded(): Unit = runBlocking {
        val fallbacks = mutableListOf<String>()
        readNajeSse(
            Buffer().writeUtf8("data: hello world\n\ndata: [DONE]\n\n"),
            onEvent = {},
            onRawFallback = { fallbacks.add(it) },
        )
        assertEquals(listOf("hello world"), fallbacks)
    }

    @Test fun extractedTextIsBranded(): Unit {
        val out = applyNajeChunk("", JSONObject("{\"text\": \"try Gemini today\"}"))
        assertFalse(out.contains("Gemini"))
        assertTrue(out.contains("Naje"))
    }

    // -- finding 10: parseGenerateResponse ---------------------------------------

    @Test fun http200ErrorFieldThrows(): Unit = runBlocking {
        try {
            parseGenerateResponse(responseOf("{\"error\": \"nope\", \"refunded\": false}"))
            fail("expected ApiError")
        } catch (e: ApiError) {
            assertTrue(e.message!!.contains("nope"))
        }
    }

    @Test fun vendorNameInSseErrorIsScrubbed(): Unit = runBlocking {
        try {
            accumulateSse("data: {\"error\": \"Gemini quota exceeded\"}")
            fail("expected ApiError")
        } catch (e: ApiError) {
            assertFalse(e.message!!.contains("Gemini"))
        }
    }

    @Test fun vendorNameInHttp200ErrorIsScrubbed(): Unit = runBlocking {
        try {
            parseGenerateResponse(responseOf("{\"error\": \"Vertex AI overloaded\"}"))
            fail("expected ApiError")
        } catch (e: ApiError) {
            assertFalse(e.message!!.contains("Vertex"))
        }
    }

    @Test fun nullTextFallsBackToContent(): Unit = runBlocking {
        val out = parseGenerateResponse(responseOf("{\"text\": null, \"content\": \"hello\"}"))
        assertEquals("hello", out)
    }

    @Test fun dataUriInsideJsonIsNotSse(): Unit = runBlocking {
        val text = "see data:image/png;base64,xx for details"
        val out = parseGenerateResponse(responseOf("{\"text\": \"$text\"}"))
        assertEquals(text, out)
    }

    @Test fun sseBodyStreamsToText(): Unit = runBlocking {
        val out = parseGenerateResponse(
            responseOf(
                "data: {\"text\": \"مرحبا\"}\n\ndata: [DONE]\n\n",
                "text/event-stream",
            ),
        )
        assertEquals("مرحبا", out)
    }

    // -- finding 12: i18n-key shape ----------------------------------------------

    @Test fun i18nKeyShape(): Unit {
        assertTrue(I18N_KEY_RE.matches("surface.activity.uiThesis"))
        assertTrue(I18N_KEY_RE.matches("a.b"))
        assertFalse(I18N_KEY_RE.matches("جاري تحليل الطلب."))
        assertFalse(I18N_KEY_RE.matches("Thinking..."))
        assertFalse(I18N_KEY_RE.matches("Reading index.html"))
        assertFalse(I18N_KEY_RE.matches("hello world"))
        assertFalse(I18N_KEY_RE.matches("trailing."))
    }

    // -- finding 13: simulate glide ----------------------------------------------

    @Test fun simulateGlideBounds(): Unit {
        assertEquals(15f, simulateProgressAt(0), 0.001f)
        assertEquals(90f, simulateProgressAt(10 * 60_000L), 0.001f)
        val mid = simulateProgressAt(18_000L)
        assertTrue(mid > 15f && mid < 90f)
        assertEquals(15 + 75 * (1 - kotlin.math.exp(-1.0)), mid.toDouble(), 0.01)
        assertTrue(simulateProgressAt(5_000L) < simulateProgressAt(30_000L))
    }
}
