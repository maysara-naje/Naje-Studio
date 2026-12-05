package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BotComputerUseTest {

    @Test
    fun computerUseFlagRequiresExplicitServerOptIn() {
        assertTrue(BotFeatureFlags.isComputerUseEnabled(mapOf("NAJE_BOT_COMPUTER_USE" to true)))
        assertTrue(BotFeatureFlags.isComputerUseEnabled(mapOf("NAJE_BOT_COMPUTER_USE_UI" to true)))
        assertFalse(
            BotFeatureFlags.isComputerUseEnabled(
                mapOf("NAJE_BOT_COMPUTER_USE" to false, "NAJE_BOT_RUNTIME" to true),
            ),
        )
        // Unrelated bot flags must not unlock the new computer-use surfaces.
        assertFalse(BotFeatureFlags.isComputerUseEnabled(mapOf("NAJE_BOT_COMPUTER_TOOLS" to true)))
        assertFalse(BotFeatureFlags.isComputerUseEnabled(emptyMap()))
    }

    @Test
    fun parsesComputerUseFlagFromConfigStatusAndNestedObjects() {
        assertEquals(true, parseBotComputerFlag(JSONObject("""{"computerUse":true}""")))
        assertEquals(false, parseBotComputerFlag(JSONObject("""{"computer_use":false}""")))
        assertEquals(true, parseBotComputerFlag(JSONObject("""{"computerUse":{"enabled":true}}""")))
        assertEquals(true, parseBotComputerFlag(JSONObject("""{"flags":{"NAJE_BOT_COMPUTER_USE":true}}""")))
        assertEquals(true, parseBotComputerFlag(JSONObject("""{"computerBrowser":"true"}""")))
        assertNull(parseBotComputerFlag(JSONObject("""{"ok":true}""")))
    }

    @Test
    fun parsesSignInAndOneTimeCodeHandoffsWithArabicDefaults() {
        val otp = parseBotComputerEvent(
            JSONObject("""{"type":"computer.handoff","reason":"one_time_code","sessionId":"sess_1"}"""),
        )
        assertTrue(otp is BotComputerFeedEvent.Handoff)
        val otpValue = (otp as BotComputerFeedEvent.Handoff).value
        assertEquals("one_time_code", otpValue.reason)
        assertEquals("sess_1", otpValue.sessionId)
        assertTrue(otpValue.messageAr.contains("رجّع السيطرة"))

        val signIn = parseBotComputerEvent(
            JSONObject("""{"type":"computer.handoff","reason":"sign_in","messageAr":"سجّل دخولك","messageEn":"Sign in"}"""),
        )
        val signInValue = (signIn as BotComputerFeedEvent.Handoff).value
        assertEquals("sign_in", signInValue.reason)
        assertEquals("سجّل دخولك", signInValue.messageAr)
        assertEquals("Sign in", signInValue.messageEn)

        // Unrelated subagent handoff stays untouched.
        assertNull(parseBotComputerEvent(JSONObject("""{"type":"handoff","reason":"research"}""")))
    }

    @Test
    fun handoffCopyIsScrubbedOfVendorNames() {
        val ev = parseBotComputerEvent(
            JSONObject("""{"type":"computer.handoff","reason":"sign_in","messageAr":"افتح Google وسجّل دخولك"}"""),
        )
        val value = (ev as BotComputerFeedEvent.Handoff).value
        assertFalse(value.messageAr.contains("Google", ignoreCase = true))
    }

    @Test
    fun parsesScreenshotThumbnailsAndSkipsUnsafeOrEmptyPayloads() {
        val urlEvent = parseBotComputerEvent(
            JSONObject("""{"type":"computer.screenshot","imageUrl":"https://cdn.example.com/shot.jpg","sessionId":"sess_1"}"""),
        )
        val shot = (urlEvent as BotComputerFeedEvent.Shot).value
        assertEquals("https://cdn.example.com/shot.jpg", shot.image)
        assertEquals("لقطة من الكمبيوتر", shot.captionAr)

        val dataEvent = parseBotComputerEvent(
            JSONObject("""{"type":"computer.thumbnail","imageBase64":"data:image/jpeg;base64,AAAA"}"""),
        )
        assertTrue(dataEvent is BotComputerFeedEvent.Shot)

        assertNull(parseBotComputerEvent(JSONObject("""{"type":"computer.screenshot"}""")))
        assertNull(
            parseBotComputerEvent(
                JSONObject("""{"type":"computer.screenshot","imageUrl":"https://127.0.0.1/secret.png"}"""),
            ),
        )
        assertNull(
            parseBotComputerEvent(
                JSONObject("""{"type":"computer.screenshot","imageUrl":"javascript:alert(1)"}"""),
            ),
        )
    }

    @Test
    fun parsesProgressWithCancelAndIgnoresNonComputerTasks() {
        val progress = parseBotComputerEvent(
            JSONObject("""{"type":"computer.progress","textAr":"عم يفحص الشاشة…","taskId":"task_9"}"""),
        )
        val value = (progress as BotComputerFeedEvent.Progress).value
        assertEquals("عم يفحص الشاشة…", value.textAr)
        assertEquals("task_9", value.taskId)
        assertTrue(value.canCancel)

        val taskUpdate = JSONObject(
            """
            {"type":"task.update","task":{"id":"task_10","kind":"computer_use","status":"RUNNING","statusLineAr":"عم يضغط على الشاشة…"}}
            """.trimIndent(),
        )
        val fromTask = (parseBotComputerEvent(taskUpdate) as BotComputerFeedEvent.Progress).value
        assertEquals("task_10", fromTask.taskId)
        assertTrue(fromTask.isActive)

        assertNull(
            parseBotComputerEvent(
                JSONObject("""{"type":"task.update","task":{"id":"task_11","kind":"email","status":"RUNNING"}}"""),
            ),
        )
    }

    @Test
    fun parsesOnlyComputerBrowserApprovals() {
        val browser = parseBotComputerEvent(
            JSONObject(
                """
                {"type":"approval.needed","approvalId":"apr_1","tool":"browser","action":"navigate",
                 "target":"https://example.com","summary":"افتح موقع"}
                """.trimIndent(),
            ),
        )
        val approval = (browser as BotComputerFeedEvent.Approval).value
        assertEquals("apr_1", approval.approvalId)
        assertEquals("https://example.com", approval.target)
        assertTrue(approval.isPending)

        assertNull(
            parseBotComputerEvent(
                JSONObject("""{"type":"approval.needed","approvalId":"apr_2","tool":"send_email","target":"a@b.c"}"""),
            ),
        )
    }

    @Test
    fun shotMergeDedupesByIdWithoutComparingPayloadsAndCapsPerMessage() {
        val shot = { id: String ->
            BotComputerShot(id = id, image = "data:image/jpeg;base64," + "A".repeat(100), captionAr = "ل", captionEn = "s")
        }
        var list = emptyList<BotComputerShot>()
        list = mergeBotComputerShotsForMsg(list, shot("s1"))
        list = mergeBotComputerShotsForMsg(list, shot("s2"))
        list = mergeBotComputerShotsForMsg(list, shot("s1"))
        // Re-adding s1 moves it last without duplicating.
        assertEquals(listOf("s2", "s1"), list.map { it.id })

        var capped = emptyList<BotComputerShot>()
        repeat(5) { i -> capped = mergeBotComputerShotsForMsg(capped, shot("k$i")) }
        assertEquals(3, capped.size)
        assertEquals(listOf("k2", "k3", "k4"), capped.map { it.id })
    }

    @Test
    fun oversizedBase64ScreenshotsAreRejectedAtThumbnailCap() {
        val huge = "A".repeat(400_001)
        assertNull(
            parseBotComputerEvent(
                JSONObject("""{"type":"computer.screenshot","imageBase64":"$huge"}"""),
            ),
        )
        assertTrue(
            parseBotComputerEvent(
                JSONObject("""{"type":"computer.screenshot","imageBase64":"data:image/jpeg;base64,AAAA"}"""),
            ) is BotComputerFeedEvent.Shot,
        )
    }

    @Test
    fun feedCapsTotalShotMessagesAndEvictsOldestFirst() {
        BotComputerUseFeed.conversationReset()
        try {
            repeat(13) { i ->
                val msgId = (i + 1).toLong()
                BotComputerUseFeed.ingestChatEvent(
                    JSONObject("""{"type":"computer.screenshot","imageUrl":"https://cdn.example.com/shot$msgId.png"}"""),
                    msgId,
                )
            }
            // Oldest message evicted once the 12-message cap is exceeded.
            assertTrue(BotComputerUseFeed.shotsFor(1L).isEmpty())
            assertEquals(1, BotComputerUseFeed.shotsFor(13L).size)
            // Per-message cap still holds with repeated shots on one message.
            repeat(5) { i ->
                BotComputerUseFeed.ingestChatEvent(
                    JSONObject("""{"type":"computer.screenshot","imageUrl":"https://cdn.example.com/extra$i.png"}"""),
                    13L,
                )
            }
            assertEquals(3, BotComputerUseFeed.shotsFor(13L).size)
        } finally {
            BotComputerUseFeed.conversationReset()
        }
    }

    @Test
    fun downloadApprovalGetsArabicReason() {
        val download = parseBotComputerEvent(
            JSONObject("""{"type":"computer.approval","approvalId":"apr_3","action":"download","target":"setup.exe"}"""),
        )
        val value = (download as BotComputerFeedEvent.Approval).value
        assertTrue(value.reasonAr.contains("ينزّل"))
        assertEquals("setup.exe", value.target)
    }
}
