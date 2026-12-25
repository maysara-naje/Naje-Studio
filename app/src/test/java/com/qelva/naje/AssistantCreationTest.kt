package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D4/D5 pure logic: name cap, ⋮ menu order, card visibility. The welcome
 * message is generated live by the server model — no planted copy to test. */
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
    fun menuOrderMatchesSpec() {
        assertEquals(
            listOf("rename", "search", "settings"),
            ASSISTANT_MENU_ACTIONS.map { it.id },
        )
        assertEquals(
            listOf("إعادة التسمية", "البحث في الدردشة", "إعدادات المساعد"),
            ASSISTANT_MENU_ACTIONS.map { it.ar },
        )
        assertTrue(ASSISTANT_MENU_ACTIONS.all { it.en.isNotBlank() })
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
