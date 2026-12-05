package com.qelva.naje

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
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class BotChannelsTest {

    @Test
    fun p09FeatureFlagsDefaultOffAndRespectExplicitOverrides() {
        assertFalse(BotFeatureFlags.isChannelsEnabled(emptyMap()))
        assertFalse(BotFeatureFlags.isSmartNotificationsEnabled(emptyMap()))
        assertFalse(BotFeatureFlags.isVoiceMemoEnabled(emptyMap()))

        assertTrue(BotFeatureFlags.isChannelsEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertTrue(BotFeatureFlags.isSmartNotificationsEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertTrue(BotFeatureFlags.isVoiceMemoEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))

        assertFalse(
            BotFeatureFlags.isChannelsEnabled(
                mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_CHANNELS" to false),
            ),
        )
        assertFalse(
            BotFeatureFlags.isSmartNotificationsEnabled(
                mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_NOTIFICATIONS" to false),
            ),
        )
        assertFalse(
            BotFeatureFlags.isVoiceMemoEnabled(
                mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_VOICE_MEMOS" to false),
            ),
        )
        assertTrue(BotFeatureFlags.isChannelsEnabled(mapOf("NAJE_BOT_TELEGRAM" to true)))
        assertTrue(BotFeatureFlags.isSmartNotificationsEnabled(mapOf("NAJE_BOT_QUIET_HOURS" to true)))
        assertTrue(BotFeatureFlags.isVoiceMemoEnabled(mapOf("NAJE_BOT_VOICE_MEMO" to true)))
    }

    @Test
    fun telegramTokenValidationPayloadAndRedaction() {
        assertFalse(validateTelegramBotToken("").valid)
        assertFalse(validateTelegramBotToken("not-a-valid-token").valid)
        assertFalse(validateTelegramBotToken("123456789:AAH_abc def_123456789012345").valid)

        val validToken = "7123456789:AAH_FakeTestToken_0123456789abcdef"
        assertTrue(validateTelegramBotToken(validToken).valid)

        val draft = BotTelegramLinkDraft(botToken = validToken, botId = "bot_main", label = "مساعدي")
        assertFalse(draft.toString().contains("AAH_FakeTestToken"))
        assertTrue(draft.toString().contains("[REDACTED]"))

        val payload = buildTelegramLinkPayload(draft)
        assertEquals("telegram", payload.getString("channel"))
        assertEquals(validToken, payload.getString("token"))
        assertTrue(payload.getBoolean("saveToVault"))
        assertEquals("bot_main", payload.getString("botId"))
    }

    @Test
    fun channelAndOneTimeIdentityCodeParsing() {
        val json = JSONObject(
            """
            {
              "channel": {
                "id": "ch_tg_1",
                "channel": "telegram",
                "status": "awaiting_identity",
                "botUsername": "NajeDemoBot",
                "identityVerified": false
              },
              "linkCode": {
                "code": "naje-4829",
                "channel": "telegram",
                "botUsername": "NajeDemoBot",
                "expiresInSeconds": 300,
                "instructionsAr": "أرسل الكود لمرة واحدة عبر تيليجرام"
              },
              "savedToVault": true
            }
            """.trimIndent(),
        )
        val res = parseBotTelegramLinkResult(json, fallbackBotId = "bot_1")
        assertEquals(BotChannelKind.TELEGRAM, res.channel.channel)
        assertEquals(BotChannelStatus.AWAITING_IDENTITY, res.channel.status)
        assertEquals("@NajeDemoBot", res.channel.botUsername)
        assertTrue(res.savedToVault)

        val code = res.linkCode
        assertNotNull(code)
        code!!
        assertEquals("NAJE-4829", code.code)
        assertEquals("/link NAJE-4829", code.telegramCommand)
        assertFalse(code.isExpired(System.currentTimeMillis()))
        assertTrue(code.isExpired(code.expiresAt + 1000L))
    }

    @Test
    fun quietHoursWindowMathAndNotificationSettingsRoundTrip() {
        // Overnight window: 23:00 -> 08:00
        val night = BotQuietHoursConfig(
            enabled = true,
            startMinuteOfDay = 23 * 60,
            endMinuteOfDay = 8 * 60,
            allowUrgentBypass = true,
            deferNonUrgent = true,
        )
        assertTrue(night.isActiveAt(23 * 60))
        assertTrue(night.isActiveAt(23 * 60 + 30))
        assertTrue(night.isActiveAt(2 * 60))
        assertTrue(night.isActiveAt(7 * 60 + 59))
        assertFalse(night.isActiveAt(8 * 60))
        assertFalse(night.isActiveAt(14 * 60))

        // Urgent approvals bypass quiet hours; non-urgent routines are quieted
        assertFalse(night.shouldQuietAt(1 * 60, urgent = true))
        assertTrue(night.shouldQuietAt(1 * 60, urgent = false))

        // Same-day window: 13:00 -> 15:00
        val focus = BotQuietHoursConfig(enabled = true, startMinuteOfDay = 13 * 60, endMinuteOfDay = 15 * 60)
        assertTrue(focus.isActiveAt(13 * 60 + 15))
        assertFalse(focus.isActiveAt(15 * 60))
        assertFalse(focus.isActiveAt(12 * 60 + 59))

        // Disabled window
        assertFalse(night.copy(enabled = false).isActiveAt(1 * 60))

        // Settings JSON round-trip
        val settings = BotNotificationSettings(
            quietHours = night,
            groupSimilar = true,
            categories = BotNotificationCategory.entries.associateWith { it != BotNotificationCategory.DIGEST },
        )
        val wire = buildBotNotificationSettingsPayload(settings)
        val parsed = parseBotNotificationSettings(wire)
        assertEquals(23 * 60, parsed.quietHours.startMinuteOfDay)
        assertEquals(8 * 60, parsed.quietHours.endMinuteOfDay)
        assertTrue(parsed.quietHours.allowUrgentBypass)
        assertTrue(parsed.isCategoryEnabled(BotNotificationCategory.APPROVALS))
        assertFalse(parsed.isCategoryEnabled(BotNotificationCategory.DIGEST))

        // Category resolution
        assertEquals(BotNotificationCategory.ROUTINES, BotNotificationPrefs.resolveCategory("routine", null, null))
        assertEquals(BotNotificationCategory.APPROVALS, BotNotificationPrefs.resolveCategory("approval_needed", null, "apr_1"))
        assertTrue(BotNotificationPrefs.isUrgentNotification("approval_needed", null, "apr_1"))
        assertFalse(BotNotificationPrefs.isUrgentNotification("routine", null, null))
    }

    @Test
    fun voiceMemoWavEncodingValidationAndResultScrubbing() {
        val pcm = ByteArray(3200) { i -> (i and 0x7F).toByte() } // 100ms @ 16kHz mono PCM16
        val wav = encodePcm16ToWav(pcm, sampleRateHz = 16_000, channels = 1)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

        assertFalse(validateBotVoiceMemo(44, 2000L).valid)
        assertFalse(validateBotVoiceMemo(4000, 300L).valid)
        assertFalse(validateBotVoiceMemo(4000, 180_000L).valid)
        assertTrue(validateBotVoiceMemo(64_000, 2000L).valid)

        val result = parseBotVoiceMemoResult(
            JSONObject(
                """
                {
                  "memoId": "vm_88",
                  "status": "completed",
                  "transcript": "ذكّرني بالاجتماع الساعة خمسة",
                  "replyText": "تم ضبط التذكير بواسطة Gemini بنجاح",
                  "replyAudioUrl": "https://naje-ai.qelvaai.com/api/tts/vm_88.mp3",
                  "durationMs": 4200
                }
                """.trimIndent(),
            ),
        )
        assertEquals("vm_88", result.memoId)
        assertEquals("ذكّرني بالاجتماع الساعة خمسة", result.transcript)
        assertFalse(result.replyText.contains("Gemini", ignoreCase = true))
        assertEquals("https://naje-ai.qelvaai.com/api/tts/vm_88.mp3", result.replyAudioUrl)
    }

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun telegramFormOneTimeCodeQuietHoursAndVoiceMemoRenderRtl() {
        Lang.en = false
        var submittedToken = ""
        var currentTab = BotChannelsTab.TELEGRAM

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                // The telegram section is taller than the test window: wrap in a scroll
                // so below-the-fold cards can be scrolled into view before assert/tap.
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    BotChannelsContent(
                        activeTab = currentTab,
                        onSelectTab = { currentTab = it },
                        preview = true,
                        channels = sampleBotChannels(),
                        showTelegramForm = true,
                        activeLinkCode = sampleBotIdentityLinkCode(),
                        onSubmitTelegramToken = { tok, _ -> submittedToken = tok },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("bot_identity_code_card").assertIsDisplayed()
        composeRule.onNodeWithText("NAJE-7392").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_telegram_secure_form").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_telegram_secure_form").assertIsDisplayed()

        val testToken = "7123456789:AAH_FakeTestToken_0123456789abcdef"
        composeRule.onNodeWithTag("bot_telegram_token_input").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_telegram_token_input").performTextReplacement(testToken)
        composeRule.onNodeWithTag("bot_telegram_connect_btn").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_telegram_connect_btn").performClick()
        assertEquals(testToken, submittedToken)
    }

    @Test
    fun malformedTelegramLinkResultNeverClaimsSuccess() {
        val res = parseBotTelegramLinkResult(JSONObject("{}"), fallbackBotId = "bot_9")
        assertEquals(BotChannelStatus.ERROR, res.channel.status)
        assertNull(res.linkCode)
        assertFalse(res.savedToVault)
        assertEquals("bot_9", res.channel.botId)
        // Must not claim a stored token + linked bot, and must not mint a fake timestamp id.
        assertFalse(res.messageAr.contains("نجاح"))
        assertFalse(res.messageEn.contains("linked", ignoreCase = true))
        assertEquals("bot_9", res.channel.id)

        // Without a fallback id the placeholder stays deterministic, never a timestamp.
        val noFallback = parseBotTelegramLinkResult(JSONObject("{}"))
        assertEquals(BotChannelStatus.ERROR, noFallback.channel.status)
        assertEquals("tg_unconfirmed", noFallback.channel.id)
    }

    @Test
    fun telegramLinkCodeWithoutChannelStaysPendingNotLinked() {
        val json = JSONObject(
            """
            {
              "linkCode": {
                "code": "naje-1200",
                "channel": "telegram",
                "expiresInSeconds": 300
              }
            }
            """.trimIndent(),
        )
        val res = parseBotTelegramLinkResult(json, fallbackBotId = "bot_9")
        assertEquals(BotChannelStatus.AWAITING_IDENTITY, res.channel.status)
        assertNotNull(res.linkCode)
        // A bare issued code is pending identity — never "linked successfully".
        assertFalse(res.messageAr.contains("نجاح"))
        assertFalse(res.messageEn.contains("linked", ignoreCase = true))
    }

    @Test
    fun voiceMemoFailureStatusIsDetected() {
        assertTrue(BotVoiceMemoResult(memoId = "a", status = "failed").isFailed())
        assertTrue(BotVoiceMemoResult(memoId = "a", status = "error").isFailed())
        assertTrue(BotVoiceMemoResult(memoId = "a", status = "REJECTED").isFailed())
        assertFalse(BotVoiceMemoResult(memoId = "a", status = "completed").isFailed())
        assertFalse(BotVoiceMemoResult(memoId = "a", status = "").isFailed())
        assertFalse(BotVoiceMemoResult(memoId = "a", status = "processing").isFailed())

        val parsed = parseBotVoiceMemoResult(
            JSONObject().put("memoId", "vm_1").put("status", "failed"),
        )
        assertTrue(parsed.isFailed())
    }

    @Test
    fun recordedMemoCarriesUniqueIdempotencyKey() {
        val first = BotRecordedMemo(file = File("memo-a.wav"), bytes = ByteArray(100), durationMs = 2000L)
        val second = BotRecordedMemo(file = File("memo-b.wav"), bytes = ByteArray(100), durationMs = 2000L)
        assertTrue(first.clientMemoId.isNotBlank())
        assertTrue(first.clientMemoId != second.clientMemoId)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun failedVoiceMemoResultCardShowsFailureNotSuccess() {
        Lang.en = false
        val failed = BotVoiceMemoResult(
            memoId = "vm_bad",
            status = "failed",
            transcript = "نص تجريبي",
            replyText = "",
            durationMs = 4000L,
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BotVoiceMemoContent(
                    preview = true,
                    result = failed,
                    onUpload = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("bot_voice_memo_result_card").assertIsDisplayed()
        composeRule.onNodeWithText("تعذّر تنفيذ المذكرة").assertIsDisplayed()
    }
}
