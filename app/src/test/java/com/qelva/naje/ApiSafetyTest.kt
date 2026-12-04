package com.qelva.naje

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Billing-safe retries, poll failure classification, SSE sniffing, ownership gates, sign-in copy (Api.kt). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ApiSafetyTest {
    private val json = "application/json".toMediaType()
    private fun post(body: String): Request = Request.Builder().url("https://x.test/p")
        .post(body.toRequestBody(json)).build()

    // [1] 502-504 replay only when idempotent.
    @Test fun idempotentRetryGetAndDelete() {
        assertTrue(Request.Builder().url("https://x.test/p").get().build().isIdempotentRetryable())
        assertTrue(
            Request.Builder().url("https://x.test/p")
                .delete("{\"a\":1}".toRequestBody(json)).build().isIdempotentRetryable(),
        )
        assertTrue(Request.Builder().url("https://x.test/p").delete().build().isIdempotentRetryable())
    }

    @Test fun idempotentRetryPostNeedsKey() {
        assertFalse(post("{\"prompt\":\"hi\"}").isIdempotentRetryable())
        assertTrue(post("{\"prompt\":\"hi\",\"idempotencyKey\":\"k-1\"}").isIdempotentRetryable())
        assertFalse(post("not json").isIdempotentRetryable())
    }

    @Test fun idempotentRetryNullBodyPostIsNotRetryable() {
        val req = Request.Builder().url("https://x.test/p").post(ByteArray(0).toRequestBody(json)).build()
        assertFalse(req.isIdempotentRetryable())
    }

    @Test fun idempotentRetryNeverBuffersHugeBodies() {
        var written = false
        val huge = object : RequestBody() {
            override fun contentType() = json
            override fun contentLength() = 40L * 1024L * 1024L
            override fun writeTo(sink: BufferedSink) {
                written = true
                sink.write(ByteArray(8))
            }
        }
        val req = Request.Builder().url("https://x.test/p").post(huge).build()
        assertFalse(req.isIdempotentRetryable())
        assertFalse(written)
    }

    // [7] explicit connect-error classifier with fenced precedence.
    @Test fun retryableConnectErrors() {
        assertTrue(isRetryableConnectError(ConnectException("refused")))
        assertTrue(isRetryableConnectError(UnknownHostException("dns")))
        assertTrue(isRetryableConnectError(SocketTimeoutException("connect timed out")))
        assertTrue(isRetryableConnectError(SocketTimeoutException("Connect timed out")))
        assertFalse(isRetryableConnectError(SocketTimeoutException("Read timed out")))
        assertFalse(isRetryableConnectError(SocketTimeoutException(null)))
        assertFalse(isRetryableConnectError(IOException("reset")))
    }

    // [8] poll fetch failures: cancellation + auth/billing rethrow, noise is ignored.
    @Test fun pollFetchClassification() {
        assertEquals(PollFetchAction.RETHROW, classifyPollFetchError(kotlinx.coroutines.CancellationException("stop")))
        assertEquals(
            PollFetchAction.RETHROW,
            classifyPollFetchError(runCatching {
                kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeout(1) { kotlinx.coroutines.delay(5000) } }
            }.exceptionOrNull()!!),
        )
        assertEquals(PollFetchAction.RETHROW, classifyPollFetchError(ApiError("s", 401)))
        assertEquals(PollFetchAction.RETHROW, classifyPollFetchError(ApiError("s", 402)))
        assertEquals(PollFetchAction.RETHROW, classifyPollFetchError(ApiError("s", 403)))
        assertEquals(PollFetchAction.IGNORE_TRANSIENT, classifyPollFetchError(ApiError("s", 500)))
        assertEquals(PollFetchAction.IGNORE_TRANSIENT, classifyPollFetchError(ApiError("s", -1)))
        assertEquals(PollFetchAction.IGNORE_TRANSIENT, classifyPollFetchError(IOException("noise")))
        assertEquals(PollFetchAction.IGNORE_TRANSIENT, classifyPollFetchError(RuntimeException("noise")))
    }

    // [9] SSE sniffing must be line-anchored, never substring-anchored.
    @Test fun sseSniffing() {
        assertTrue(isSsePayload("data: {\"text\":\"hi\"}"))
        assertTrue(isSsePayload("\n\ndata: {\"text\":\"hi\"}"))
        assertTrue(isSsePayload("{\"a\":1}\ndata: {\"text\":\"hi\"}"))
        assertFalse(isSsePayload("{\"text\":\"see data: inside the prose\"}"))
        assertFalse(isSsePayload("{\"url\":\"https://x.test/data:feed\"}"))
        assertFalse(isSsePayload(""))
        assertFalse(isSsePayload("plain text"))
    }

    @Test fun ssePayloadsDropNoise() {
        val raw = ": heartbeat\n\ndata: {\"text\":\"a\"}  \ndata: hello-noise\ndata: [DONE]\n   \ndata:{\"text\":\"b\"}"
        assertEquals(listOf("{\"text\":\"a\"}", "hello-noise", "{\"text\":\"b\"}"), askSseDataPayloads(raw))
        assertTrue(askSseDataPayloads("{\"text\":\"no frames data: here\"}").isEmpty())
    }

    // [2] client-side ownership gates.
    @Test fun ownershipGates() {
        assertEquals("u1", docOwnerId(JSONObject().put("ownerId", "u1")))
        assertEquals("u9", docOwnerId(JSONObject().put("userId", "u9")))
        assertTrue(isOwnedBy(JSONObject().put("ownerId", "u1"), "u1"))
        assertFalse(isOwnedBy(JSONObject().put("ownerId", "u1"), "u2"))
        assertTrue(isOwnedBy(JSONObject().put("ownerId", "u1").put("userId", "u1"), "u1"))
        assertFalse(isOwnedBy(JSONObject().put("ownerId", "u1").put("userId", "u1"), "u2"))
        assertTrue(isOwnedBy(JSONObject().put("userId", "u7"), "u7"))
        // Legacy doc without any owner field: permissive so old chats keep working (rules still decide).
        assertTrue(isOwnedBy(JSONObject().put("title", "old"), "u1"))
        // Signed out: no identity to compare, server rules decide.
        assertTrue(isOwnedBy(JSONObject().put("ownerId", "u1"), null))
    }

    // [1] per-intent key: added once, never overwritten.
    @Test fun idempotencyKeyStamping() {
        val fresh = ensureIdempotencyKey(JSONObject().put("prompt", "hi"))
        assertTrue(fresh.has("idempotencyKey"))
        assertTrue(fresh.optString("idempotencyKey").isNotBlank())
        val kept = ensureIdempotencyKey(JSONObject().put("idempotencyKey", "k-keep"))
        assertEquals("k-keep", kept.optString("idempotencyKey"))
    }

    // [3] user copy never leaks exception internals; details stay opt-in.
    @Test fun signInErrorCopyIsHeadOnly() {
        val err = Backend.GoogleSignInError(Exception("boom-secret"), null)
        assertEquals("صار خطأ بالدخول بجوجل.", err.arabic())
        assertFalse(err.arabic().contains("Exception"))
        assertFalse(err.arabic().contains("boom"))
        assertTrue(err.debugDetails().contains("Exception"))
        val timeout = runCatching {
            kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeout(1) { kotlinx.coroutines.delay(5000) } }
        }.exceptionOrNull()!!
        val terr = Backend.GoogleSignInError(timeout, null)
        assertEquals("انتهت مهلة الدخول بجوجل. تأكد من الإنترنت وجرّب مرة ثانية.", terr.arabic())
        assertTrue(terr.debugDetails().contains("TimeoutCancellationException"))
    }
}
