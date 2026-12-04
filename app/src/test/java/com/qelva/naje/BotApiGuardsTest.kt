package com.qelva.naje

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards for the BotApi fail-closed hardening (dec3 BotApi-1 findings):
 * exact-code ComingSoon detection, non-JSON success bodies, stale flag cache,
 * strict hold parsing, invalid fabricated records, SSE backoff stability,
 * bounded body reads, and route-missing-gated write fallbacks.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BotApiGuardsTest {

    // ── Finding 3: exact-code ComingSoon, no substring fallback ──────────────

    @Test
    fun missingEndpointKeepsRouteMissingAndExactCodes() {
        assertTrue(BotApi.isMissingEndpoint(404, ""))
        assertTrue(BotApi.isMissingEndpoint(405, "<html>not found</html>"))
        assertTrue(BotApi.isMissingEndpoint(501, ""))
        assertTrue(BotApi.isMissingEndpoint(403, """{"error":"not_enabled"}"""))
        assertTrue(BotApi.isMissingEndpoint(403, """{"code":"flag_disabled"}"""))
        assertTrue(BotApi.isMissingEndpoint(503, """{"code":"flag_disabled"}"""))
        assertTrue(BotApi.isMissingEndpoint(503, """{"error":{"code":"not_enabled"}}"""))
        assertFalse(BotApi.isMissingEndpoint(403, """{"error":"forbidden_other_user"}"""))
    }

    @Test
    fun missingEndpointRejectsSubstringFalsePositives() {
        // A real 403 whose message merely mentions a token is a permission failure, not ComingSoon.
        assertFalse(BotApi.isMissingEndpoint(403, """{"error":"feature_disabled for this action"}"""))
        assertFalse(BotApi.isMissingEndpoint(400, """{"error":"validation failed: not_implemented field xyz"}"""))
        // Plain-text / HTML bodies never count, even when they contain a token.
        assertFalse(BotApi.isMissingEndpoint(403, "feature_disabled"))
        assertFalse(BotApi.isMissingEndpoint(503, "Service Unavailable"))
        assertFalse(BotApi.isMissingEndpoint(503, "<html><body>overloaded coming_soon?</body></html>"))
        assertFalse(BotApi.isMissingEndpoint(400, "not_enabled"))
        // Statuses outside 400/403/404/405/501/503 never count, even with an exact code.
        assertFalse(BotApi.isMissingEndpoint(500, """{"error":"not_enabled"}"""))
        assertFalse(BotApi.isMissingEndpoint(200, """{"ok":false,"error":"not_enabled"}"""))
    }

    @Test
    fun routeMissingOnlyForUnmountedStatuses() {
        assertTrue(BotApi.isRouteMissingHttp(404))
        assertTrue(BotApi.isRouteMissingHttp(405))
        assertTrue(BotApi.isRouteMissingHttp(501))
        assertFalse(BotApi.isRouteMissingHttp(403))
        assertFalse(BotApi.isRouteMissingHttp(503))
        assertFalse(BotApi.isRouteMissingHttp(200))
        assertFalse(BotApi.isRouteMissingHttp(500))
    }

    @Test
    fun writeFallbackOnlyWhenRouteMissing() {
        with(BotApi) {
            assertTrue(BotApiResult.ComingSoon(routeMissing = true).isRouteMissingFallback())
            assertFalse(BotApiResult.ComingSoon(routeMissing = false).isRouteMissingFallback())
            assertFalse(BotApiResult.ComingSoon().isRouteMissingFallback())
            assertFalse(BotApiResult.Success("ok").isRouteMissingFallback())
            assertFalse(
                BotApiResult.Error(BotArabicErrors.resolve(code = "timeout"), 503)
                    .isRouteMissingFallback(),
            )
        }
    }

    // ── Finding 4: non-JSON 200 bodies are invalid, never `{}` ──────────────

    @Test
    fun decodeSuccessBodyRejectsBlankAndNonJson() {
        assertNull(BotApi.decodeSuccessBody("", 200))
        assertNull(BotApi.decodeSuccessBody("   ", 200))
        assertNull(BotApi.decodeSuccessBody("<html><body>proxy</body></html>", 200))
        assertNull(BotApi.decodeSuccessBody("Service Unavailable", 503))
        assertNull(BotApi.decodeSuccessBody("plain text", 200))
        assertNull(BotApi.decodeSuccessBody("""{"a":1""", 200))
    }

    @Test
    fun decodeSuccessBodyAcceptsJsonAnd204() {
        val obj = BotApi.decodeSuccessBody("""{"ok":true}""", 200)
        assertNotNull(obj)
        assertTrue(obj!!.optBoolean("ok"))

        val arr = BotApi.decodeSuccessBody("""[1,2]""", 200)
        assertNotNull(arr)
        assertEquals(2, arr!!.optJSONArray("items")!!.length())

        // 204 No Content is an honest success: parse an empty object (delete/cancel defaults).
        assertNotNull(BotApi.decodeSuccessBody("", 204))
    }

    // ── Findings 1+2: flag cache freshness and stale grace ───────────────────

    @Test
    fun cacheEntryFreshOnlyForSameUidInsideTtl() {
        val now = 1_000_000L
        // Fresh, same user, loaded: usable.
        assertTrue(BotApiGuardsFresh.fixture(now, fetchedAgoMs = 1_000L))
        // Forced refresh bypasses the cache.
        assertFalse(
            BotFeatureFlags.isCacheEntryFresh(now, now - 1_000L, true, "u1", "u1", true),
        )
        // Different user: never reuse.
        assertFalse(
            BotFeatureFlags.isCacheEntryFresh(now, now - 1_000L, true, "u1", "u2", false),
        )
        // Never loaded or signed out: never fresh.
        assertFalse(
            BotFeatureFlags.isCacheEntryFresh(now, now - 1_000L, false, "u1", "u1", false),
        )
        assertFalse(
            BotFeatureFlags.isCacheEntryFresh(now, now - 1_000L, true, "u1", null, false),
        )
        assertFalse(
            BotFeatureFlags.isCacheEntryFresh(now, now - 1_000L, true, "u1", "  ", false),
        )
        // TTL expired: refetch.
        assertFalse(
            BotFeatureFlags.isCacheEntryFresh(now, now - 60_000L, true, "u1", "u1", false),
        )
    }

    @Test
    fun staleGraceFailsClosedAfterFiveMinutes() {
        assertEquals(5 * 60_000L, BotFeatureFlags.MAX_STALE_MS)
        val now = 10_000_000L
        assertFalse(BotFeatureFlags.isStaleBeyondGrace(now, now - 1_000L))
        assertFalse(BotFeatureFlags.isStaleBeyondGrace(now, now - BotFeatureFlags.MAX_STALE_MS))
        assertTrue(BotFeatureFlags.isStaleBeyondGrace(now, now - BotFeatureFlags.MAX_STALE_MS - 1L))
        // Never successfully fetched: immediately stale (fail closed, never trust empty cache).
        assertTrue(BotFeatureFlags.isStaleBeyondGrace(now, 0L))
    }

    // ── Findings 7+8+9: strict hold parsing ─────────────────────────────────

    @Test
    fun holdStateRequiresExplicitField() {
        assertEquals(true, BotApi.optHoldState(JSONObject("""{"held":true}""")))
        assertEquals(false, BotApi.optHoldState(JSONObject("""{"held":false}""")))
        assertEquals(true, BotApi.optHoldState(JSONObject("""{"screenHeld":true}""")))
        assertEquals(false, BotApi.optHoldState(JSONObject("""{"screen_held":0}""")))
        assertEquals(true, BotApi.optHoldState(JSONObject("""{"held":"1"}""")))
        // Missing or unparseable is unknown (null) — never defaulted to false.
        assertNull(BotApi.optHoldState(JSONObject("""{}""")))
        assertNull(BotApi.optHoldState(JSONObject("""{"ok":true}""")))
        assertNull(BotApi.optHoldState(JSONObject("""{"held":"yes"}""")))
    }

    // ── Finding 5: no fabricated records ─────────────────────────────────────

    @Test
    fun voiceMemoResultStrictRejectsEmptyPayloads() {
        assertThrows(IllegalStateException::class.java) {
            BotApi.parseBotVoiceMemoResultStrict(JSONObject("""{}"""))
        }
        assertThrows(IllegalStateException::class.java) {
            BotApi.parseBotVoiceMemoResultStrict(JSONObject("""{"ok":true}"""))
        }
        val memo = BotApi.parseBotVoiceMemoResultStrict(
            JSONObject("""{"memoId":"m1","status":"completed"}"""),
        )
        assertEquals("m1", memo.memoId)
    }

    @Test
    fun invalidResponseCatalogEntryResolves() {
        val err = BotArabicErrors.resolve(code = "invalid_response", httpCode = 200)
        assertEquals("invalid_response", err.code)
        assertFalse(err.retryable)
    }

    // ── Findings 11+12: SSE stability, bounds, payload detection ────────────

    @Test
    fun sseBackoffResetsOnlyAfterStableConnection() {
        // Events received: stable even if instant.
        assertTrue(BotApi.shouldResetSseBackoff(1_000L, 1_050L, 1))
        // Long-lived silent connection: stable.
        assertTrue(BotApi.shouldResetSseBackoff(1_000L, 1_000L + 30_000L, 0))
        // Short-lived with no events: keep counting (protects maxReconnects).
        assertFalse(BotApi.shouldResetSseBackoff(1_000L, 1_050L, 0))
        assertFalse(BotApi.shouldResetSseBackoff(1_000L, 1_000L + 29_999L, 0))
    }

    @Test
    fun bodyReadIsBounded() {
        val media = "text/plain".toMediaType()
        val small = "hello".toResponseBody(media)
        assertEquals("hello", BotApi.readBodyCapped(small, 64L))

        val big = "x".repeat(200).toResponseBody(media)
        assertEquals("x".repeat(64), BotApi.readBodyCapped(big, 64L))

        val empty = ByteArray(0).toResponseBody(media)
        assertEquals("", BotApi.readBodyCapped(empty, 64L))
        assertEquals("", BotApi.readBodyCapped(null, 64L))
    }

    // ── Payload-level not-enabled detection still exact ──────────────────────

    @Test
    fun payloadNotEnabledDetectsExactCodes() {
        assertTrue(BotApi.isPayloadNotEnabled(JSONObject("""{"ok":false,"error":"not_enabled"}""")))
        assertTrue(BotApi.isPayloadNotEnabled(JSONObject("""{"ok":false,"error":"feature_disabled"}""")))
        assertTrue(BotApi.isPayloadNotEnabled(JSONObject("""{"status":"not_enabled"}""")))
        assertFalse(BotApi.isPayloadNotEnabled(JSONObject("""{"ok":true,"status":"restored"}""")))
        assertFalse(BotApi.isPayloadNotEnabled(JSONObject("""{"ok":false,"error":"boom"}""")))
    }

    /** Helper to keep the freshness happy-path readable. */
    private object BotApiGuardsFresh {
        fun fixture(now: Long, fetchedAgoMs: Long): Boolean =
            BotFeatureFlags.isCacheEntryFresh(now, now - fetchedAgoMs, true, "u1", "u1", false)
    }
}
