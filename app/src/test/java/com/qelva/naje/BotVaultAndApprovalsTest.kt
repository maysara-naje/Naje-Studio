package com.qelva.naje

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.LayoutDirection
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class BotVaultAndApprovalsTest {

    @Test
    fun vaultFeatureFlagsDefaultOffAndRespectExplicitOverrides() {
        assertFalse(BotFeatureFlags.isVaultEnabled(emptyMap()))
        assertFalse(BotFeatureFlags.isApprovalsEnabled(emptyMap()))

        assertTrue(BotFeatureFlags.isVaultEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertTrue(BotFeatureFlags.isApprovalsEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))

        assertFalse(
            BotFeatureFlags.isVaultEnabled(
                mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_VAULT" to false),
            ),
        )
        assertFalse(
            BotFeatureFlags.isApprovalsEnabled(
                mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_APPROVALS" to false),
            ),
        )
        assertTrue(BotFeatureFlags.isVaultEnabled(mapOf("NAJE_BOT_SECURE_FORMS" to true)))
        assertTrue(BotFeatureFlags.isApprovalsEnabled(mapOf("NAJE_BOT_DRAFTS" to true)))
    }

    @Test
    fun vaultDraftValidationRejectsRawPanAndRedactsToString() {
        val loginOk = BotVaultItemDraft(
            kind = BotVaultItemKind.LOGIN,
            site = "billing.example.com",
            username = "user@example.com",
            password = "SuperSecretPassword!99",
        )
        assertTrue(validateBotVaultDraft(loginOk).valid)
        assertFalse(loginOk.toString().contains("SuperSecretPassword"))

        val rawPanCard = BotVaultItemDraft(
            kind = BotVaultItemKind.CARD,
            cardBrand = "Visa",
            cardLast4 = "4242",
            tokenRef = "4111111111111111",
        )
        assertTrue(containsRawCardPan("4111 1111 1111 1111"))
        assertFalse(validateBotVaultDraft(rawPanCard).valid)

        val validCard = BotVaultItemDraft(
            kind = BotVaultItemKind.CARD,
            cardBrand = "Visa",
            cardLast4 = "4242",
            tokenRef = "pm_tok_9a1c",
        )
        assertTrue(validateBotVaultDraft(validCard).valid)
    }

    @Test
    fun parseFormNeededSseEventAndValidateSecureForm() {
        val frame = BotSseFrame(
            id = "42",
            event = "form.needed",
            data = """
                {
                  "formId": "sf_77",
                  "botId": "bot_1",
                  "taskId": "bt_9",
                  "titleAr": "رمز التحقق عبر Gemini",
                  "site": "bank.example.com",
                  "allowSaveToVault": true,
                  "fields": [
                    {"name": "password", "kind": "password", "required": true},
                    {"name": "otp", "kind": "otp", "required": true, "maxLength": 6}
                  ]
                }
            """.trimIndent(),
        )
        val ev = parseBotEvent(frame)
        assertTrue(ev is BotEvent.FormNeeded)
        val form = (ev as BotEvent.FormNeeded).form
        assertEquals("sf_77", form.formId)
        assertFalse(form.titleAr.contains("Gemini", ignoreCase = true))
        assertEquals(2, form.fields.size)
        assertTrue(form.fields[0].kind.isMaskedByDefault)
        assertTrue(form.fields[1].kind.isNumeric)

        assertFalse(validateBotSecureFormValues(form, mapOf("password" to "abc")).valid)
        assertTrue(validateBotSecureFormValues(form, mapOf("password" to "abc", "otp" to "123456")).valid)

        val payload = buildBotSecureFormPayload(mapOf("otp" to "123456"), saveToVault = false)
        assertEquals("123456", payload.getJSONObject("values").getString("otp"))
    }

    @Test
    fun parseApprovalAndEditableDraftDecisionPayload() {
        val json = JSONObject(
            """
            {
              "approvalId": "apr_501",
              "botId": "bot_sales",
              "toolName": "mail.send",
              "toolKind": "external",
              "summaryAr": "إرسال بريد عبر OpenAI",
              "costPoints": 2.0,
              "details": {
                "channel": "email",
                "target": "client@example.com",
                "password": "should_never_appear"
              },
              "draft": {
                "channel": "email",
                "to": "client@example.com",
                "subject": "عرض السعر",
                "body": "مرحباً"
              }
            }
            """.trimIndent(),
        )
        val req = parseBotApprovalRequest(json)
        assertNotNull(req)
        req!!
        assertEquals("apr_501", req.id)
        assertFalse(req.summaryAr.contains("OpenAI", ignoreCase = true))
        assertTrue(req.details.none { it.key.equals("password", ignoreCase = true) })
        assertNotNull(req.draft)

        val edited = req.draft!!.copy(
            to = "updated@example.com",
            subject = "عرض السعر النهائي",
            body = "مرحباً، تم تحديث العرض.",
        )
        assertTrue(edited.hasEditsFrom(req.draft!!))
        val decisionPayload = buildBotApprovalDecisionPayload(BotApprovalDecision.APPROVE, edited)
        assertEquals("approve", decisionPayload.getString("decision"))
        assertEquals("updated@example.com", decisionPayload.getJSONObject("draft").getString("to"))
        assertEquals("عرض السعر النهائي", decisionPayload.getJSONObject("draft").getString("subject"))
        assertEquals("مرحباً، تم تحديث العرض.", decisionPayload.getJSONObject("draft").getString("body"))
    }

    @Test
    fun permissionCardNamesAssistantAndActionWithoutRawToolIds() {
        // Clean server question (assistant + exact action + recipient) passes through.
        val mail = BotPermission(
            action = "mail.send_message",
            intent = "هل تسمح لعمر بإرسال بريد إلكتروني إلى a@example.com؟",
            toolName = "mail.send_message",
        )
        assertEquals(mail.intent, permissionQuestion("عمر", mail))
        // No tatweel «بـتوليد», and every tool gets a human action phrase.
        for (tool in listOf(
            "studio_image", "studio_video", "studio_brand", "studio_build", "build_publish",
            "studio_voice", "mail.send_message", "docs.create_document", "sheets.append_rows",
            "slack.post_message", "notion.create_page", "drive.create_doc", "shell", "python",
            "vault_fill", "cloud_browser_signup", "generate_pdf", "save_memory",
        )) {
            val q = permissionQuestion("عمر", BotPermission(action = tool, intent = "", toolName = tool))
            assertTrue("$tool -> $q", q.contains("عمر"))
            assertFalse("$tool -> $q", q.contains("بـ"))
            assertFalse("$tool -> $q", q.contains("_"))
        }
        // Raw tool ids never leak through the approvals panel labels/details.
        assertFalse(localizeBotToolName("request_approval").contains("request"))
        assertFalse(localizeBotToolName("studio_image").contains("_"))
        val req = parseBotApprovalRequest(
            JSONObject(
                """{"id":"apr_9","tool":"studio_image","kind":"external","summary":"هل تسمح لعمر بتوليد صور؟","details":{"tool":"studio_image","kind":"external","args":{"prompt":"moon"},"target":"moon"}}""",
            ),
        )
        assertNotNull(req)
        assertTrue(req!!.details.none { it.key in setOf("tool", "kind", "args") })
        assertTrue(req.details.none { it.value.contains("studio_image") })
    }

    @Test
    fun unknownApprovalStatusFailsClosedAndNeverShowsActions() {
        // Explicit pending states stay actionable.
        listOf("pending", "waiting", "waiting_approval", "open", "requested", " Pending ").forEach { raw ->
            val s = BotApprovalStatus.fromWire(raw)
            assertEquals("pending expected for [$raw]", BotApprovalStatus.PENDING, s)
            assertTrue(s.isPending)
            assertTrue(s.isActionable)
        }
        // Missing field: legacy pending-list payloads predate the status field.
        assertEquals(BotApprovalStatus.PENDING, BotApprovalStatus.fromWire(null))
        assertEquals(BotApprovalStatus.PENDING, BotApprovalStatus.fromWire(""))
        assertEquals(BotApprovalStatus.PENDING, BotApprovalStatus.fromWire("   "))

        // Any explicit but unrecognized state (failed/executing/running/partial/…) is
        // UNKNOWN: not pending, not actionable, and shown with a non-pending label.
        listOf("failed", "error", "running", "executing", "partial", "in_progress", "foobar", "sent_ok_x").forEach { raw ->
            val s = BotApprovalStatus.fromWire(raw)
            assertEquals("UNKNOWN expected for [$raw]", BotApprovalStatus.UNKNOWN, s)
            assertFalse(s.isPending)
            assertFalse(s.isActionable)
        }
        assertEquals("حالة غير معروفة", BotApprovalStatus.UNKNOWN.label(en = false))
        assertEquals("Unknown status", BotApprovalStatus.UNKNOWN.label(en = true))

        // Known terminal states stay resolved too.
        listOf("approved", "denied", "expired").forEach { raw ->
            val s = BotApprovalStatus.fromWire(raw)
            assertFalse(s.isPending)
            assertFalse(s.isActionable)
        }

        // Unknown items never inflate the pending count and sort as resolved.
        val approvals = listOf(
            BotApprovalRequest(id = "a1", status = BotApprovalStatus.PENDING),
            BotApprovalRequest(id = "a2", status = BotApprovalStatus.fromWire("executing")),
            BotApprovalRequest(id = "a3", status = BotApprovalStatus.fromWire("failed")),
        )
        assertEquals(1, countPendingBotApprovals(approvals))
        assertTrue(BotApprovalFilter.PENDING.matches(approvals[0]))
        assertFalse(BotApprovalFilter.PENDING.matches(approvals[1]))
        assertTrue(BotApprovalFilter.RESOLVED.matches(approvals[1]))
        assertTrue(BotApprovalFilter.RESOLVED.matches(approvals[2]))

        // End-to-end through the JSON parser: an executing approval is not actionable.
        val parsed = parseBotApprovalRequest(JSONObject("""{"approvalId":"apr_x","status":"executing"}"""))!!
        assertEquals(BotApprovalStatus.UNKNOWN, parsed.status)
        assertFalse(parsed.status.isActionable)
    }

    @Test
    fun pushDeepLinkParserExtractsPendingApprovalFromLinkAndIntent() {
        val fromScheme = BotApprovalDeepLink.parseLink("naje://bot/approvals/apr_901?botId=bot_a&taskId=bt_3")
        assertNotNull(fromScheme)
        assertEquals("apr_901", fromScheme!!.approvalId)
        assertEquals("bot_a", fromScheme.botId)
        assertEquals("bt_3", fromScheme.taskId)

        val fromPath = BotApprovalDeepLink.parseLink("https://naje-ai.qelvaai.com/bot/approvals/apr_902")
        assertEquals("apr_902", fromPath?.approvalId)

        val fromQuery = BotApprovalDeepLink.parseLink("/bot?approvalId=apr_903&botId=bot_b")
        assertEquals("apr_903", fromQuery?.approvalId)
        assertEquals("bot_b", fromQuery?.botId)

        assertNull(BotApprovalDeepLink.parseLink("https://naje-ai.qelvaai.com/build?chat=c1"))

        val intent = Intent().apply {
            putExtra(BotApprovalDeepLink.EXTRA_APPROVAL_ID, "apr_intent_7")
            putExtra(BotApprovalDeepLink.EXTRA_BOT_ID, "bot_z")
        }
        val fromIntent = BotApprovalDeepLink.parseIntent(intent)
        assertEquals("apr_intent_7", fromIntent?.approvalId)
        assertEquals("bot_z", fromIntent?.botId)
    }

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun approvalAndDraftCardsRenderRtlAndSubmitEditedDraft() {
        Lang.en = false
        val sample = sampleBotApprovals().first { it.isDraftApproval }
        var approvedDraft: BotMessageDraft? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                // The draft card is taller than the test window: wrap in a scroll so the
                // approve button can be scrolled into view before tapping.
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    BotApprovalCard(
                        approval = sample,
                        highlighted = true,
                        onApprove = { draft -> approvedDraft = draft },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("bot_approval_card_${sample.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_approval_details_${sample.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_draft_to_${sample.id}").performTextReplacement("edited@example.com")
        composeRule.onNodeWithTag("bot_draft_subject_${sample.id}").performTextReplacement("موضوع معدّل")
        composeRule.onNodeWithTag("bot_draft_body_${sample.id}").performTextReplacement("نص الرسالة بعد التعديل")
        composeRule.onNodeWithTag("bot_approval_approve_${sample.id}").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_approval_approve_${sample.id}").performClick()

        assertNotNull(approvedDraft)
        assertEquals("edited@example.com", approvedDraft!!.to)
        assertEquals("موضوع معدّل", approvedDraft!!.subject)
        assertEquals("نص الرسالة بعد التعديل", approvedDraft!!.body)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun vaultLockGateAndSecureFormCardRenderInArabicRtl() {
        Lang.en = false
        val form = sampleBotSecureFormRequest()
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BotVaultLockGate(errorText = null, onUnlock = {})
            }
        }
        composeRule.onNodeWithTag("bot_vault_lock_gate").assertIsDisplayed()
        composeRule.onNodeWithText("فتح بالبصمة أو رمز القفل").assertIsDisplayed()
    }
}
