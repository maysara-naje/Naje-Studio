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

/**
 * Contract + fail-closed parsing tests for the BotApi findings batch
 * (android-BotApi-165): explicit server confirmations, route chains, share-state
 * expiry, and idempotent mutation payloads.
 */
@RunWith(RobolectricTestRunner::class)
class BotApiContractTest {

    // ── Route chains ─────────────────────────────────────────────────────

    @Test
    fun voiceMemoUploadChainIsMultipartOnlyAndDocumentedFirst() {
        assertEquals("/api/bot/voice-memo", BotVoiceMemoRoutes.PRIMARY)
        assertEquals(
            listOf("/api/bot/voice-memo", "/api/bot/voice/memo", "/api/bot/voice/channel-memo"),
            BotVoiceMemoRoutes.uploadPaths,
        )
        // No JSON base64 fallback route may remain in the chain.
        assertTrue(BotVoiceMemoRoutes.uploadPaths.none { it.contains("channels/voice-memo") })
    }

    @Test
    fun notificationRoutesTrySettingsBeforePreferences() {
        assertEquals(
            listOf("/api/bot/notifications/settings", "/api/bot/notifications/preferences"),
            BotNotificationRoutes.getPaths,
        )
        assertEquals(
            listOf(
                "/api/bot/notifications/settings" to "PUT",
                "/api/bot/notifications/settings" to "POST",
                "/api/bot/notifications/preferences" to "PUT",
                "/api/bot/notifications/preferences" to "POST",
            ),
            BotNotificationRoutes.updateChain,
        )
    }

    @Test
    fun linkCodeRoutesTryIdentityCodeThenAliases() {
        assertEquals("/api/bot/channels/identity/code", BotChannelLinkCodeRoutes.PRIMARY)
        assertEquals("/api/bot/channels/link-codes", BotChannelLinkCodeRoutes.LINK_CODES_ALIAS)
        assertEquals(
            "/api/bot/channels/telegram/link-code",
            BotChannelLinkCodeRoutes.legacyChannelPath("telegram"),
        )
    }

    @Test
    fun computerQueueRoutesUseMountedContractFirst() {
        assertEquals(
            listOf("/api/computer/queue", "/api/bot/computer/queue", "/api/computer/status"),
            BotComputerQueueRoutes.statusPaths,
        )
        assertEquals(
            listOf("/api/computer/queue", "/api/bot/computer/queue"),
            BotComputerQueueRoutes.leavePaths,
        )
        assertEquals("/api/computer/queue/cancel", BotComputerQueueRoutes.QUEUE_CANCEL)
    }

    // ── Explicit confirmations (fail closed, never default-true) ─────────

    @Test
    fun formCancelRequiresExplicitConfirmation() {
        assertTrue(isFormCancelConfirmed(JSONObject("""{"ok":true}""")))
        assertTrue(isFormCancelConfirmed(JSONObject("""{"cancelled":true}""")))
        assertTrue(isFormCancelConfirmed(JSONObject("""{"success":true}""")))
        assertFalse(isFormCancelConfirmed(JSONObject("{}")))
        assertFalse(isFormCancelConfirmed(JSONObject("""{"ok":false}""")))
        assertFalse(isFormCancelConfirmed(JSONObject("""{"cancelled":false,"ok":false}""")))
    }

    @Test
    fun disconnectRequiresExplicitConfirmation() {
        assertTrue(isDisconnectConfirmed(JSONObject("""{"disconnected":true}""")))
        assertTrue(isDisconnectConfirmed(JSONObject("""{"ok":true}""")))
        assertFalse(isDisconnectConfirmed(JSONObject("{}")))
        assertFalse(isDisconnectConfirmed(JSONObject("""{"disconnected":false}""")))
    }

    @Test
    fun queueLeaveRequiresExplicitConfirmation() {
        assertTrue(isQueueLeaveConfirmed(JSONObject("""{"ok":true}""")))
        assertTrue(isQueueLeaveConfirmed(JSONObject("""{"cancelled":true}""")))
        assertTrue(isQueueLeaveConfirmed(JSONObject("""{"left":true}""")))
        assertTrue(isQueueLeaveConfirmed(JSONObject("""{"disconnected":true}""")))
        assertFalse(isQueueLeaveConfirmed(JSONObject("{}")))
        assertFalse(isQueueLeaveConfirmed(JSONObject("""{"ok":false}""")))
    }

    // ── Share state: explicit state wins, revoked/expired never active ───

    @Test
    fun staleShareIdEchoDoesNotFlipUnsharedToShared() {
        val stale = parseBotPageShareState(
            JSONObject(
                """{"shared":false,"shareId":"shr_old","shareUrl":"https://naje-ai.qelvaai.com/p/shr_old"}""",
            ),
        )
        assertFalse(stale.shared)
        assertNull(stale.activeShareUrl)
        assertNull(stale.shareId)
        assertNull(stale.shareUrl)
    }

    @Test
    fun revokedOrExpiredShareIsNotActive() {
        val revoked = parseBotPageShareState(
            JSONObject("""{"shared":true,"revoked":true,"shareUrl":"https://naje-ai.qelvaai.com/p/old"}"""),
        )
        assertFalse(revoked.shared)
        assertNull(revoked.activeShareUrl)

        val expired = parseBotPageShareState(
            JSONObject(
                """{"shared":true,"shareId":"shr_x","shareUrl":"https://naje-ai.qelvaai.com/p/shr_x","expiresAt":1}""",
            ),
        )
        assertFalse(expired.shared)
        assertTrue(expired.isExpired)

        val live = parseBotPageShareState(
            JSONObject(
                """{"shared":true,"shareId":"shr_live","shareUrl":"https://naje-ai.qelvaai.com/p/shr_live","expiresAt":4102444800000}""",
            ),
        )
        assertTrue(live.shared)
        assertFalse(live.isExpired)
        assertEquals("https://naje-ai.qelvaai.com/p/shr_live", live.activeShareUrl)
    }

    @Test
    fun shareAndRevokeSignalDetection() {
        assertFalse(hasAnyShareSignal(JSONObject("{}")))
        assertTrue(hasAnyShareSignal(JSONObject("""{"shared":false}""")))
        assertTrue(hasAnyShareSignal(JSONObject("""{"share":{"shared":false}}""")))

        assertFalse(hasAnyRevokeSignal(JSONObject("{}")))
        assertTrue(hasAnyRevokeSignal(JSONObject("""{"ok":true}""")))
        assertTrue(hasAnyRevokeSignal(JSONObject("""{"shared":false}""")))
    }

    @Test
    fun revokeConfirmationRequiresExplicitSignalAndInactiveState() {
        // Empty body: no confirmation.
        assertNull(parseBotPageRevokeConfirmation(JSONObject("{}")))

        // Server still reports shared:true: not revoked.
        assertNull(
            parseBotPageRevokeConfirmation(
                JSONObject("""{"ok":true,"shared":true,"shareUrl":"https://naje-ai.qelvaai.com/p/x"}"""),
            ),
        )

        // Explicit confirmations clear the state.
        val byOk = parseBotPageRevokeConfirmation(JSONObject("""{"ok":true}"""))
        assertNotNull(byOk)
        assertFalse(byOk!!.shared)
        assertNull(byOk.shareId)
        assertNull(byOk.shareUrl)

        val byRevoked = parseBotPageRevokeConfirmation(
            JSONObject("""{"revoked":true,"revokedAt":1700000000000}"""),
        )
        assertNotNull(byRevoked)
        assertFalse(byRevoked!!.shared)
        assertEquals(1700000000000L, byRevoked.revokedAt)
    }

    // ── Idempotent mutation payloads ─────────────────────────────────────

    @Test
    fun checklistTogglePayloadCarriesOperationId() {
        val payload = buildPageChecklistTogglePayload(
            blockId = "b7",
            itemId = "i2",
            checked = true,
            operationId = "chk_test_1",
        )
        assertEquals("chk_test_1", payload.getString("operationId"))
        val toggle = payload.getJSONObject("checklistToggle")
        assertEquals("b7", toggle.getString("blockId"))
        assertEquals("i2", toggle.getString("itemId"))
        assertTrue(toggle.getBoolean("checked"))
    }

    @Test
    fun operationIdsAreUniqueAndPrefixed() {
        val first = newBotOperationId("chk")
        val second = newBotOperationId("chk")
        assertTrue(first.startsWith("chk_"))
        assertTrue(second.startsWith("chk_"))
        assertTrue(first != second)
    }

    @Test
    fun approvalIdempotencyKeyIsStablePerDecision() {
        assertEquals(
            "approval:apr_1:approve",
            botApprovalIdempotencyKey("apr_1", BotApprovalDecision.APPROVE),
        )
        assertEquals(
            "approval:apr_1:deny",
            botApprovalIdempotencyKey("  apr_1  ", BotApprovalDecision.DENY),
        )
        assertTrue(
            botApprovalIdempotencyKey("apr_1", BotApprovalDecision.APPROVE) !=
                botApprovalIdempotencyKey("apr_1", BotApprovalDecision.DENY),
        )
    }
}
