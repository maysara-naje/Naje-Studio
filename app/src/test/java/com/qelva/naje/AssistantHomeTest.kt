package com.qelva.naje

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AssistantHomeTest {

    @Test
    fun cardModeNoAssistantShowsCreate() {
        assertEquals(AssistantHomeCardMode.CREATE, assistantHomeCardMode(loaded = true, botCount = 0, failed = false))
    }

    @Test
    fun cardModeWithAssistantShowsCompactAsk() {
        assertEquals(AssistantHomeCardMode.ASK, assistantHomeCardMode(loaded = true, botCount = 1, failed = false))
        assertEquals(AssistantHomeCardMode.ASK, assistantHomeCardMode(loaded = true, botCount = 3, failed = false))
    }

    @Test
    fun cardModeHiddenWhileLoadingOrFailed() {
        assertEquals(AssistantHomeCardMode.HIDDEN, assistantHomeCardMode(loaded = false, botCount = 0, failed = false))
        assertEquals(AssistantHomeCardMode.HIDDEN, assistantHomeCardMode(loaded = true, botCount = 0, failed = true))
        assertEquals(AssistantHomeCardMode.HIDDEN, assistantHomeCardMode(loaded = true, botCount = 2, failed = true))
    }

    @Test
    fun askLabelUsesAssistantName() {
        assertEquals("اسأل يزن", askAssistantLabel("يزن", en = false))
        assertEquals("اسأل مساعدك", askAssistantLabel("  ", en = false))
        assertEquals("اسأل مساعدك", askAssistantLabel(null, en = false))
        assertEquals("Ask Yazan", askAssistantLabel("Yazan", en = true))
        assertEquals("Ask your assistant", askAssistantLabel("", en = true))
    }

    @Test
    fun startScreenDefaultsToTextChat() {
        assertEquals(StartScreenChoice.TEXT_CHAT, StartScreenChoice.DEFAULT)
        assertEquals(StartScreenChoice.TEXT_CHAT, StartScreenChoice.fromId(null))
        assertEquals(StartScreenChoice.TEXT_CHAT, StartScreenChoice.fromId("garbage"))
        assertEquals(StartScreenChoice.ASSISTANT, StartScreenChoice.fromId("assistant"))
        assertEquals(resolveStartScreen(StartScreenChoice.TEXT_CHAT, hasAssistant = true), StartScreenChoice.TEXT_CHAT)
    }

    @Test
    fun startScreenAssistantSelectedWithAssistantOpensAssistant() {
        assertEquals(resolveStartScreen(StartScreenChoice.ASSISTANT, hasAssistant = true), StartScreenChoice.ASSISTANT)
    }

    @Test
    fun startScreenAssistantSelectedWithoutAssistantFallsBackToTextChat() {
        assertEquals(resolveStartScreen(StartScreenChoice.ASSISTANT, hasAssistant = false), StartScreenChoice.TEXT_CHAT)
    }

    @Test
    fun startScreenOptionTitlesMatchOwnerWording() {
        assertEquals(listOf(StartScreenChoice.ASSISTANT, StartScreenChoice.TEXT_CHAT), START_SCREEN_OPTIONS)
        assertEquals("ضبط المساعد كواجهة دردشة أولى في التطبيق", StartScreenChoice.ASSISTANT.title(en = false))
        assertEquals("ضبط الواجهة الأولى دردشة نصية", StartScreenChoice.TEXT_CHAT.title(en = false))
    }

    @Test
    fun startScreenPrefsPersistPerAccount() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(StartScreenChoice.TEXT_CHAT, AssistantStartScreenPrefs.read(ctx, "u1"))
        AssistantStartScreenPrefs.write(ctx, StartScreenChoice.ASSISTANT, "u1")
        assertEquals(StartScreenChoice.ASSISTANT, AssistantStartScreenPrefs.read(ctx, "u1"))
        assertEquals(StartScreenChoice.TEXT_CHAT, AssistantStartScreenPrefs.read(ctx, "u2"))
        AssistantStartScreenPrefs.write(ctx, StartScreenChoice.TEXT_CHAT, "u1")
        assertEquals(StartScreenChoice.TEXT_CHAT, AssistantStartScreenPrefs.read(ctx, "u1"))
    }

    @Test
    fun onlyNormalLaunchAppliesStartScreen() {
        assertTrue(isNormalAppLaunch(false, false, false, false, false, false))
        assertFalse(isNormalAppLaunch(true, false, false, false, false, false))
        assertFalse(isNormalAppLaunch(false, true, false, false, false, false))
        assertFalse(isNormalAppLaunch(false, false, true, false, false, false))
        assertFalse(isNormalAppLaunch(false, false, false, true, false, false))
        assertFalse(isNormalAppLaunch(false, false, false, false, true, false))
        assertFalse(isNormalAppLaunch(false, false, false, false, false, true))
    }
}
