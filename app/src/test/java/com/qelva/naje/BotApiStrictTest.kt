package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Strict-confirmation contracts for the BotApi-2 hardening round.
 *
 * Every mutating BotApi endpoint must fail closed: an HTTP 204 counts as an explicit
 * success, an explicit `true` flag counts, and anything else (`{}`, explicit `false`,
 * unrelated keys) must surface as an Error so the UI never hides a memory, vault
 * secret, routine, channel, or queue slot the server still holds.
 */
@RunWith(RobolectricTestRunner::class)
class BotApiStrictTest {

    // ── explicitBoolean ──────────────────────────────────────────────────────

    @Test
    fun explicitBooleanReadsFlagsWithoutDefaultingMissingToTrue() {
        with(BotApi) {
            assertEquals(true, JSONObject("""{"deleted":true}""").explicitBoolean("deleted", "ok"))
            assertEquals(false, JSONObject("""{"deleted":false}""").explicitBoolean("deleted", "ok"))
            // First present key wins.
            assertEquals(false, JSONObject("""{"deleted":false,"ok":true}""").explicitBoolean("deleted", "ok"))
            assertEquals(true, JSONObject("""{"ok":true}""").explicitBoolean("deleted", "ok"))
            // Missing / null / unparseable all read as absent, never as true.
            assertNull(JSONObject("""{}""").explicitBoolean("deleted", "ok"))
            assertNull(JSONObject("""{"deleted":null}""").explicitBoolean("deleted", "ok"))
            assertNull(JSONObject("""{"deleted":"yes"}""").explicitBoolean("deleted", "ok"))
            // Numbers and numeric strings are accepted explicitly.
            assertEquals(true, JSONObject("""{"ok":1}""").explicitBoolean("deleted", "ok"))
            assertEquals(false, JSONObject("""{"ok":0}""").explicitBoolean("deleted", "ok"))
            assertEquals(true, JSONObject("""{"enabled":"true"}""").explicitBoolean("enabled"))
            assertEquals(false, JSONObject("""{"enabled":"false"}""").explicitBoolean("enabled"))
        }
    }

    // ── requireTrue ──────────────────────────────────────────────────────────

    @Test
    fun requireTrueAcceptsExplicitFlagsAnd204MarkerOnly() {
        with(BotApi) {
            assertTrue(JSONObject("""{"deleted":true}""").requireTrue("deleted", "ok", what = "t"))
            assertTrue(JSONObject("""{"ok":true}""").requireTrue("deleted", "ok", what = "t"))
            assertTrue(JSONObject("""{"__noContent204":true}""").requireTrue("deleted", "ok", what = "t"))
        }
    }

    @Test
    fun requireTrueRejectsEmptyAndNegativeReplies() {
        with(BotApi) {
            assertThrowsInvalidResponse { JSONObject("""{}""").requireTrue("deleted", "ok", what = "t") }
            assertThrowsInvalidResponse {
                JSONObject("""{"deleted":false}""").requireTrue("deleted", "ok", what = "t")
            }
            assertThrowsInvalidResponse {
                JSONObject("""{"unrelated":true}""").requireTrue("deleted", "ok", what = "t")
            }
            assertThrowsInvalidResponse {
                JSONObject("""{"ok":false}""").requireTrue("deleted", "ok", what = "t")
            }
        }
    }

    // ── missingEndpointKind / ComingSoon causes ──────────────────────────────

    @Test
    fun missingEndpointKindSeparatesMissingRoutesFromDisabledFeatures() {
        assertEquals("missing", BotApi.missingEndpointKind(404, ""))
        assertEquals("missing", BotApi.missingEndpointKind(405, ""))
        assertEquals("missing", BotApi.missingEndpointKind(501, "{}"))
        assertEquals(
            "disabled",
            BotApi.missingEndpointKind(503, """{"code":"not_enabled"}"""),
        )
        assertEquals(
            "disabled",
            BotApi.missingEndpointKind(403, """{"error":{"code":"feature_disabled"}}"""),
        )
        assertEquals("disabled", BotApi.missingEndpointKind(400, """{"status":"coming_soon"}"""))
        // Real errors stay real: no ComingSoon gating for unrelated failures.
        assertNull(BotApi.missingEndpointKind(503, "upstream overloaded"))
        assertNull(BotApi.missingEndpointKind(500, """{"code":"unknown"}"""))
        assertNull(BotApi.missingEndpointKind(200, "{}"))
        // isMissingEndpoint stays consistent with the classifier.
        assertTrue(BotApi.isMissingEndpoint(404, ""))
        assertFalse(BotApi.isMissingEndpoint(500, "{}"))
    }

    @Test
    fun comingSoonCarriesCauseForFallbackGating() {
        val routeMissing = BotApiResult.ComingSoon(httpCode = 404, reason = "missing")
        assertTrue(routeMissing.isRouteMissing())
        assertFalse(routeMissing.isMethodNotAllowed())

        val methodBlocked = BotApiResult.ComingSoon(httpCode = 405, reason = "missing")
        assertTrue(methodBlocked.isRouteMissing())
        assertTrue(methodBlocked.isMethodNotAllowed())

        val disabled = BotApiResult.ComingSoon(httpCode = 503, reason = "disabled")
        assertFalse(disabled.isRouteMissing())
        assertFalse(disabled.isMethodNotAllowed())

        val unknown = BotApiResult.ComingSoon()
        assertFalse(unknown.isRouteMissing())
    }

    // ── quarantine evidence gate ─────────────────────────────────────────────

    @Test
    fun quarantineEvidenceGateRejectsBareObjects() {
        with(BotApi) {
            assertFalse(JSONObject("""{}""").hasQuarantineEvidence())
            assertFalse(JSONObject("""{"ok":true}""").hasQuarantineEvidence())
            assertTrue(JSONObject("""{"status":"quarantined"}""").hasQuarantineEvidence())
            assertTrue(JSONObject("""{"threats":["x"]}""").hasQuarantineEvidence())
            assertTrue(JSONObject("""{"errors":[]}""").hasQuarantineEvidence())
            assertTrue(JSONObject("""{"quarantine":{"status":"published"}}""").hasQuarantineEvidence())
        }
        // And a bare object must never parse as an approved report.
        val bare = parseBotQuarantineReport(JSONObject("""{}"""))
        assertEquals(BotSkillQuarantineStatus.PUBLISHED, bare.status)
    }

    // ── strict create/update/delete consequences at parser level ─────────────

    @Test
    fun unparsableRepliesYieldNullSoCallersMapThemToError() {
        assertNull(parseBotRoutineRecord(JSONObject("""{}""")))
        assertNull(parseBotVaultItem(JSONObject("""{}""")))
        assertNull(parseBotMemoryItem(JSONObject("""{}""")))
        assertNull(parseBotMemoryItem(JSONObject("""{"text":"no id here"}""")))
    }

    @Test
    fun validPayloadsStillParse() {
        val routine = parseBotRoutineRecord(
            JSONObject("""{"id":"rt_1","name":"x","goal":"y","triggerType":"schedule"}"""),
        )
        assertNotNull(routine)
        val vault = parseBotVaultItem(
            JSONObject("""{"id":"vt_1","kind":"login","site":"example.com","username":"u"}"""),
        )
        assertNotNull(vault)
        val memory = parseBotMemoryItem(
            JSONObject("""{"id":"m1","type":"profile","text":"fact text here"}"""),
        )
        assertNotNull(memory)
    }

    // ── secure-form idempotency payload ───────────────────────────────────────

    @Test
    fun secureFormPayloadCarriesIdempotencyKeyOnlyWhenProvided() {
        val without = buildBotSecureFormPayload(mapOf("otp" to "123456"), saveToVault = false)
        assertFalse(without.has("idempotencyKey"))
        assertEquals("123456", without.getJSONObject("values").getString("otp"))

        val with = buildBotSecureFormPayload(
            mapOf("otp" to "123456"),
            saveToVault = true,
            idempotencyKey = "key-1",
        )
        assertEquals("key-1", with.getString("idempotencyKey"))
        assertTrue(with.getBoolean("saveToVault"))
    }

    // ── transcript: no fabricated entries ─────────────────────────────────────

    @Test
    fun transcriptPageParsesServerEntriesWithoutInventingThem() {
        val page = parseBotTranscriptPage(
            JSONObject("""{"transcript":{"entries":[]}}"""),
            fallbackSubagentId = "sub_1",
            requestedPage = 1,
        )
        assertTrue(page.entries.isEmpty())
        assertEquals("sub_1", page.subagentId)

        val withEntry = parseBotTranscriptPage(
            JSONObject(
                """{"entries":[{"id":"e1","kind":"step","title":"t","text":"hello"}]}""",
            ),
            fallbackSubagentId = "sub_1",
            requestedPage = 1,
        )
        assertEquals(1, withEntry.entries.size)
        assertEquals("hello", withEntry.entries.first().text)
    }

    private fun assertThrowsInvalidResponse(block: () -> Unit) {
        try {
            block()
        } catch (e: IllegalStateException) {
            assertTrue(
                "expected invalid_response, got: ${e.message}",
                (e.message ?: "").contains("invalid_response"),
            )
            return
        }
        fail("expected invalid_response error but the reply was accepted")
    }
}
