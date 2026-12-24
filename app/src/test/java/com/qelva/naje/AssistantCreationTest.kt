package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D4/D5 pure logic: name cap, greeting, ⋮ menu order, card visibility. */
class AssistantCreationTest {

    @Test
    fun nameCapIsForty() {
        assertEquals(40, ASSISTANT_NAME_MAX)
        assertEquals(40, capAssistantNameInput("a".repeat(55)).length)
        assertEquals("يزن", capAssistantNameInput("يزن"))
        // Live cap does not trim, so spaces can still be typed mid-name.
        assertEquals("نور ", capAssistantNameInput("نور "))
    }

    @Test
    fun normalizeTrimsAndCaps() {
        assertEquals("يزن", normalizeAssistantName("  يزن  "))
        assertEquals(40, normalizeAssistantName(" " + "ب".repeat(50) + " ").length)
        assertEquals("", normalizeAssistantName("   "))
    }

    @Test
    fun nameValidation() {
        assertTrue(isValidAssistantName("يزن"))
        assertTrue(isValidAssistantName("a".repeat(40)))
        assertFalse(isValidAssistantName(""))
        assertFalse(isValidAssistantName("   "))
        assertFalse(isValidAssistantName("a".repeat(41)))
    }

    @Test
    fun greetingArabicNamesUserAndAssistant() {
        val g = assistantGreeting(userName = "ميسرة", assistantName = "يزن", en = false)
        assertTrue(g.contains("ميسرة"))
        assertTrue(g.contains("أنا يزن"))
        assertTrue(g.contains("مساعدك"))
    }

    @Test
    fun greetingWithoutUserNameStillIntroduces() {
        val ar = assistantGreeting(userName = null, assistantName = "نور", en = false)
        assertTrue(ar.startsWith("أهلاً!"))
        assertTrue(ar.contains("أنا نور"))
        val blank = assistantGreeting(userName = "  ", assistantName = "نور", en = false)
        assertEquals(ar, blank)
    }

    @Test
    fun greetingEnglishTwin() {
        val g = assistantGreeting(userName = "Sara", assistantName = "Yazan", en = true)
        assertTrue(g.contains("Sara"))
        assertTrue(g.contains("I'm Yazan"))
        val anon = assistantGreeting(userName = null, assistantName = "Yazan", en = true)
        assertTrue(anon.startsWith("Hi!"))
    }

    @Test
    fun greetingFallsBackWhenAssistantNameBlank() {
        assertTrue(assistantGreeting(null, "  ", en = false).contains("مساعدك"))
        assertTrue(assistantGreeting(null, "", en = true).contains("your assistant"))
    }

    @Test
    fun menuOrderMatchesSpec() {
        assertEquals(
            listOf("rename", "search", "share_template", "settings"),
            ASSISTANT_MENU_ACTIONS.map { it.id },
        )
        assertEquals(
            listOf("إعادة التسمية", "البحث في الدردشة", "مشاركة كقالب…", "إعدادات المساعد"),
            ASSISTANT_MENU_ACTIONS.map { it.ar },
        )
        assertTrue(ASSISTANT_MENU_ACTIONS.all { it.en.isNotBlank() })
    }

    @Test
    fun welcomeMessagesIntroduceCapabilitiesAndInviteCommand() {
        val msgs = assistantWelcomeMessages(userName = null, assistantName = "يزن", en = false)
        assertTrue(msgs.size >= 3)
        assertTrue(msgs[0].contains("أنا مساعد يزن"))
        assertTrue(msgs.any { it.contains("فيديو") && it.contains("مواقع") })
        assertTrue(msgs.last().contains("أمر"))
        val en = assistantWelcomeMessages(userName = "Sara", assistantName = "Yazan", en = true)
        assertTrue(en[0].contains("assistant Yazan"))
    }

    @Test
    fun createCardOnlyWhenLoadedEmptyAndNotFailed() {
        assertTrue(shouldShowCreateAssistantCard(loaded = true, botCount = 0, failed = false))
        // Still loading: hidden.
        assertFalse(shouldShowCreateAssistantCard(loaded = false, botCount = 0, failed = false))
        // Already has an assistant: hidden.
        assertFalse(shouldShowCreateAssistantCard(loaded = true, botCount = 1, failed = false))
        // Check failed / offline: hide silently.
        assertFalse(shouldShowCreateAssistantCard(loaded = true, botCount = 0, failed = true))
    }
}
