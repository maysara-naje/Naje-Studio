package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Unified «مساعدك»: one default assistant, and no separate "Naje Bot" wording reaches the user. */
class AssistantUnifyTest {
    private fun bot(id: String, pinned: Boolean = false) = Bot(id, id, 0, "#111111", "", pinned = pinned)

    @Test fun pickAssistantPrefersPinnedThenFirst() {
        assertEquals("a", pickAssistant(listOf(bot("a"), bot("b"))).id)
        assertEquals("b", pickAssistant(listOf(bot("a"), bot("b", pinned = true))).id)
    }

    @Test fun serverCopyUsesAssistantWording() {
        val ar = sanitizeBotCopy("تمت الموافقة من ناجي بوت")
        val en = sanitizeBotCopy("Naje Bot finished your routine")
        assertEquals("تمت الموافقة من مساعدك", ar)
        assertFalse(en.contains("Bot", ignoreCase = true))
        assertEquals("Assistant finished your routine", en)
    }
}
