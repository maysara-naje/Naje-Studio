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
        assertTrue(rep.preservedHome)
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
