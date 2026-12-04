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

@RunWith(RobolectricTestRunner::class)
class BotComputerTest {

    @Test
    fun powerStateMapsSessionApiStatesTruthfullyToArabicChips() {
        // نايم (Sleeping)
        assertEquals(BotComputerPowerState.SLEEPING, resolveBotComputerPowerState(rawState = "sleeping", hasSession = true))
        assertEquals(BotComputerPowerState.SLEEPING, resolveBotComputerPowerState(rawState = "stopped", hasSession = false))
        assertEquals(BotComputerPowerState.SLEEPING, resolveBotComputerPowerState(rawState = "error", hasSession = true))
        assertEquals(BotComputerPowerState.SLEEPING, resolveBotComputerPowerState(rawState = "running", hasError = true))
        assertEquals("نايم", BotComputerPowerState.SLEEPING.labelAr())
        assertEquals("Sleeping", BotComputerPowerState.SLEEPING.labelEn())

        // عم يصحى (Waking)
        assertEquals(BotComputerPowerState.WAKING, resolveBotComputerPowerState(rawState = "starting", hasSession = true))
        assertEquals(BotComputerPowerState.WAKING, resolveBotComputerPowerState(rawState = "waking", hasSession = true))
        assertEquals(
            BotComputerPowerState.WAKING,
            resolveBotComputerPowerState(rawState = "running", bootPhase = "acquiring_machine", streamReady = false, hasSession = true),
        )
        assertEquals(
            BotComputerPowerState.WAKING,
            resolveBotComputerPowerState(rawState = "running", bootPhase = "opening_screen", streamReady = false, hasSession = true),
        )
        assertEquals("عم يصحى", BotComputerPowerState.WAKING.labelAr())
        assertEquals("Waking up", BotComputerPowerState.WAKING.labelEn())

        // جاهز (Ready)
        assertEquals(
            BotComputerPowerState.READY,
            resolveBotComputerPowerState(rawState = "running", bootPhase = "live", streamReady = true, hasSession = true),
        )
        assertEquals(BotComputerPowerState.READY, resolveBotComputerPowerState(rawState = "ready", hasSession = true))
        assertEquals(BotComputerPowerState.READY, resolveBotComputerPowerState(rawState = "working", hasSession = true))
        assertEquals(BotComputerPowerState.READY, resolveBotComputerPowerState(rawState = "idle", hasSession = true))
        assertEquals("جاهز", BotComputerPowerState.READY.labelAr())
        assertEquals("Ready", BotComputerPowerState.READY.labelEn())
    }

    @Test
    fun parseComputerStatusHandlesCurrentAndFutureSessionSchemas() {
        val sleepingJson = JSONObject("""{"ok":true,"enabled":true,"eligible":true,"state":"stopped","session":null}""")
        val sleeping = parseBotComputerStatus(sleepingJson, apiBase = "https://naje-ai.qelvaai.com")
        assertEquals(BotComputerPowerState.SLEEPING, sleeping.powerState)
        assertNull(sleeping.sessionId)

        val readyJson = JSONObject(
            """
            {
              "ok": true,
              "held": true,
              "idleShutdownMinutes": 10,
              "disk": { "usedGb": 18.5, "sizeGb": 50 },
              "session": {
                "sessionId": "sess_42",
                "state": "running",
                "bootPhase": "live",
                "streamReady": true,
                "tier": "heavy"
              },
              "previews": [
                { "port": 3000, "url": "/api/computer/preview/3000?sig=abc", "title": "Next App" }
              ]
            }
            """.trimIndent(),
        )
        val ready = parseBotComputerStatus(readyJson, apiBase = "https://naje-ai.qelvaai.com")
        assertEquals(BotComputerPowerState.READY, ready.powerState)
        assertEquals("sess_42", ready.sessionId)
        assertEquals(true, ready.held)
        assertEquals(10, ready.idleShutdownMinutes)
        assertEquals(18.5, ready.diskUsedGb!!, 0.01)
        assertEquals(50.0, ready.diskSizeGb!!, 0.01)
        assertEquals(1, ready.previewLinks.size)
        assertEquals(3000, ready.previewLinks[0].port)
        assertEquals("https://naje-ai.qelvaai.com/api/computer/preview/3000?sig=abc", ready.previewLinks[0].url)
    }

    @Test
    fun parseRepairResultAndSnapshotsSanitizeVendorNames() {
        val repairJson = JSONObject(
            """
            {
              "ok": true,
              "preservedHome": true,
              "messageAr": "تم إصلاح الجهاز على Google Cloud بنجاح",
              "lostItems": ["حزمة مؤقتة", "Gemini cache"]
            }
            """.trimIndent(),
        )
        val rep = parseBotComputerRepairResult(repairJson)
        assertTrue(rep.ok)
        assertEquals(true, rep.preservedHome)
        assertFalse(rep.messageAr.contains("Google", ignoreCase = true))
        assertEquals(2, rep.lostItems.size)
        assertFalse(rep.lostItems[1].contains("Gemini", ignoreCase = true))

        val snapsJson = JSONObject(
            """
            {
              "snapshots": [
                {"id": "snap_old", "label": "نسخة قديمة", "createdAt": 1000},
                {"id": "snap_new", "label": "نسخة اليوم", "createdAt": 2000}
              ]
            }
            """.trimIndent(),
        )
        val snaps = parseBotComputerSnapshots(snapsJson)
        assertEquals(2, snaps.size)
        assertEquals("snap_new", snaps[0].id)
    }

    @Test
    fun portPreviewUrlValidationEnforcesSafeSchemesAndBlocksPrivateIps() {
        val base = "https://naje-ai.qelvaai.com"

        // Valid relative & HTTPS URLs
        assertEquals(
            "https://naje-ai.qelvaai.com/api/computer/preview/3000?token=xyz",
            validatePortPreviewUrl("/api/computer/preview/3000?token=xyz", base),
        )
        assertEquals(
            "https://preview.qelvaai.com/app",
            validatePortPreviewUrl("https://preview.qelvaai.com/app", base),
        )

        // Unsafe schemes rejected
        assertNull(validatePortPreviewUrl("javascript:alert(1)", base))
        assertNull(validatePortPreviewUrl("file:///etc/passwd", base))
        assertNull(validatePortPreviewUrl("content://com.qelva.naje/secret", base))
        assertNull(validatePortPreviewUrl("intent://scan/#Intent;end", base))
        assertNull(validatePortPreviewUrl("http://evil.example.com/phish", base))

        // Private / metadata hosts rejected
        assertNull(validatePortPreviewUrl("https://169.254.169.254/latest/meta-data", base))
        assertNull(validatePortPreviewUrl("https://127.0.0.1:3000/", base))
        assertNull(validatePortPreviewUrl("https://10.0.0.5:8080/", base))
        assertNull(validatePortPreviewUrl("https://192.168.1.1/", base))
        assertNull(validatePortPreviewUrl("https://localhost:3000/", base))

        // Sanitized display strips query tokens
        val display = sanitizePreviewHostForDisplay("https://naje-ai.qelvaai.com/api/computer/preview/3000?token=super_secret_sig")
        assertEquals("naje-ai.qelvaai.com/api/computer/preview/3000", display)
        assertFalse(display.contains("super_secret_sig"))
    }

    @Test
    fun actionAndRepairParsersFailClosedWithoutExplicitOk() {
        // Empty / unexpected payloads must never read as a successful destructive action.
        val emptyAction = parseBotComputerActionResult(JSONObject("{}"), "ok-ar", "ok-en")
        assertFalse(emptyAction.ok)
        assertEquals("failed", emptyAction.status)

        val emptyRepair = parseBotComputerRepairResult(JSONObject("{}"))
        assertFalse(emptyRepair.ok)
        assertEquals("failed", emptyRepair.status)
        assertNull(emptyRepair.preservedHome)
        // Unknown outcome must not print a /home-preserved guarantee.
        assertFalse(emptyRepair.messageAr.contains("/home"))
        assertFalse(emptyRepair.messageEn.contains("/home"))

        // Explicit ok=true keeps the success contract (incl. /home preservation text).
        val okRepair = parseBotComputerRepairResult(JSONObject("""{"ok":true,"preservedHome":true}"""))
        assertTrue(okRepair.ok)
        assertEquals(true, okRepair.preservedHome)

        // Explicit preservedHome=false survives (reset happened, reported honestly).
        val resetRepair = parseBotComputerRepairResult(JSONObject("""{"ok":true,"preservedHome":false}"""))
        assertTrue(resetRepair.ok)
        assertEquals(false, resetRepair.preservedHome)

        // ok=false with no message falls back to a neutral failure string, not success copy.
        val failedAction = parseBotComputerActionResult(JSONObject("""{"ok":false}"""), "ok-ar", "ok-en")
        assertFalse(failedAction.ok)
    }

    @Test
    fun statusParsesSnapshotRepairCapabilities() {
        val withCaps = JSONObject(
            """
            {
              "ok": true,
              "state": "running",
              "session": {"sessionId": "s1", "state": "running", "bootPhase": "live", "streamReady": true},
              "snapshots": [{"id": "snap_1", "label": "a", "createdAt": 5}],
              "capabilities": {"restore": true, "repair": false}
            }
            """.trimIndent(),
        )
        val parsed = parseBotComputerStatus(withCaps, apiBase = "https://naje-ai.qelvaai.com")
        assertEquals(true, parsed.restoreSupported)
        assertEquals(false, parsed.repairSupported)
        assertEquals(1, parsed.snapshots.size)

        // Legacy payloads without capability flags stay null (unknown), not false.
        val legacy = JSONObject("""{"ok":true,"state":"sleeping","session":null}""")
        val legacyParsed = parseBotComputerStatus(legacy, apiBase = "https://naje-ai.qelvaai.com")
        assertNull(legacyParsed.restoreSupported)
        assertNull(legacyParsed.repairSupported)
    }

    @Test
    fun nullSessionOverloadSleepsUnlessLoading() {
        // Matches the primary overload: no session + no load in flight = SLEEPING, not endless WAKING.
        assertEquals(BotComputerPowerState.SLEEPING, resolveBotComputerPowerState(session = null))
        assertEquals(
            BotComputerPowerState.WAKING,
            resolveBotComputerPowerState(session = null, isLoading = true),
        )
        assertEquals(BotComputerPowerState.SLEEPING, resolveBotComputerPowerState(session = null, hasError = true))
    }

    @Test
    fun restoreConfirmRequiresAListedSnapshot() {
        val snaps = listOf(
            BotComputerSnapshot(id = "snap_a", label = "a", createdAt = 1L),
            BotComputerSnapshot(id = "snap_b", label = "b", createdAt = 2L),
        )
        assertTrue(canConfirmBotRestore(snaps, "snap_a"))
        assertTrue(canConfirmBotRestore(snaps, "snap_b"))
        // No "latest" sentinel, no blank, no unknown id — nothing to confirm.
        assertFalse(canConfirmBotRestore(snaps, "latest"))
        assertFalse(canConfirmBotRestore(snaps, null))
        assertFalse(canConfirmBotRestore(snaps, ""))
        assertFalse(canConfirmBotRestore(emptyList(), null))
        assertFalse(canConfirmBotRestore(emptyList(), "latest"))
    }

    @Test
    fun samePreviewOriginConfinesMainFrameNavigation() {
        val initial = "https://naje-ai.qelvaai.com/api/computer/preview/3000?token=secret"
        // Same origin, different path/query (token refresh, in-app routing): allowed.
        assertTrue(samePreviewOrigin("https://naje-ai.qelvaai.com/api/computer/preview/3000?token=other", initial))
        assertTrue(samePreviewOrigin("https://naje-ai.qelvaai.com/other/app", initial))
        // Cross-origin hops: blocked even when they are valid https.
        assertFalse(samePreviewOrigin("https://evil.example.com/phish", initial))
        assertFalse(samePreviewOrigin("https://naje-ai.qelvaai.com.evil.example.com/", initial))
        assertFalse(samePreviewOrigin("http://naje-ai.qelvaai.com/api/computer/preview/3000", initial))
        assertFalse(samePreviewOrigin("https://naje-ai.qelvaai.com:8443/api", initial))
        assertFalse(samePreviewOrigin("not a url", initial))
        assertFalse(samePreviewOrigin("", initial))
        // Explicit ports normalize against defaults.
        assertTrue(
            samePreviewOrigin(
                "https://preview.qelvaai.com:443/app",
                "https://preview.qelvaai.com/app",
            ),
        )
    }

    @Test
    fun notEnabledDetectionAndFeatureFlagGatingBehaveCorrectly() {
        assertTrue(BotApi.isMissingEndpoint(404, ""))
        assertTrue(BotApi.isMissingEndpoint(403, """{"error":"not_enabled"}"""))
        assertTrue(BotApi.isMissingEndpoint(503, """{"code":"flag_disabled"}"""))
        assertFalse(BotApi.isMissingEndpoint(403, """{"error":"forbidden_other_user"}"""))

        assertTrue(BotApi.isPayloadNotEnabled(JSONObject("""{"ok":false,"error":"not_enabled"}""")))
        assertTrue(BotApi.isPayloadNotEnabled(JSONObject("""{"status":"not_enabled"}""")))
        assertFalse(BotApi.isPayloadNotEnabled(JSONObject("""{"ok":true,"status":"restored"}""")))

        // Feature flag gating defaults OFF and respects explicit overrides
        assertFalse(BotFeatureFlags.isComputerControlsEnabled(emptyMap()))
        assertTrue(BotFeatureFlags.isComputerControlsEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertFalse(BotFeatureFlags.isComputerControlsEnabled(mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_COMPUTER" to false)))
        assertTrue(BotFeatureFlags.isComputerControlsEnabled(mapOf("NAJE_BOT_COMPUTER_CONTROLS" to true)))
    }
}
