package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs under Robolectric so android.util-backed org.json works, like every other JSON-touching test class. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatPolishTest {
    @Test fun quotePrefixMarksEveryLine() {
        assertEquals("> first\n> second\n\n", quotePrefix("first\nsecond"))
    }

    @Test fun quotePrefixTrimsAndHandlesBlankLines() {
        assertEquals("> one\n>\n> two\n\n", quotePrefix("  one\n\n two  "))
        assertEquals("", quotePrefix("   "))
    }

    @Test fun quotedPromptBuildsOnceAndCanBeStripped() {
        val prompt = buildQuotedPrompt("quoted", "answer this")
        assertEquals("> quoted\n\nanswer this", prompt)
        assertEquals("answer this", stripQuotePrefix(prompt))
        assertEquals("no quote", buildQuotedPrompt(null, "no quote"))
    }

    @Test fun queuedEditCancelAndSendNow() {
        val initial = QueuedState(listOf(QueuedItem(1, "one"), QueuedItem(2, "two")))
        val edited = initial.edit(1, "  one edited  ")
        assertEquals("one edited", edited.items.first { it.id == 1L }.text)
        assertEquals(QueuedStatus.Editing, edited.items.first { it.id == 1L }.status)
        val back = edited.finishEditing(1)
        assertEquals(QueuedStatus.Pending, back.items.first { it.id == 1L }.status)

        val cancelled = back.cancel(2)
        assertEquals(QueuedStatus.Cancelled, cancelled.items.first { it.id == 2L }.status)
        assertEquals(listOf(1L), cancelled.pending().map { it.id })

        val (sending, text) = cancelled.takeForSend(1)
        assertEquals("one edited", text)
        assertEquals(QueuedStatus.Sending, sending.items.first { it.id == 1L }.status)
        assertTrue(sending.pending().isEmpty())
    }

    @Test fun emptyEditIsIgnored() {
        val initial = QueuedState(listOf(QueuedItem(7, "keep")))
        assertEquals(initial, initial.edit(7, "   "))
    }

    @Test fun takeForSendWithoutIdUsesFirstPending() {
        val state = QueuedState(listOf(QueuedItem(1, "a", QueuedStatus.Cancelled), QueuedItem(2, "b")))
        val (_, text) = state.takeForSend()
        assertEquals("b", text)
    }

    @Test fun planTierNeverExceedsRank() {
        assertEquals("lite", highestReasoningTier(1, false, true, true).id)
        assertEquals("core", highestReasoningTier(2, false, true, true).id)
        assertEquals("max", highestReasoningTier(3, false, true, true).id)
        assertEquals("ultra", highestReasoningTier(4, false, true, true).id)
        assertEquals("ultra", highestReasoningTier(0, true, false, true).id)
    }

    @Test fun maxNeedsFirstTopup() {
        assertEquals("core", highestReasoningTier(3, false, false, true).id)
        assertEquals("max", highestReasoningTier(3, false, false, false).id)
    }

    @Test fun unreadAnchorOnlyMarksWhileScrolledAway() {
        assertEquals(-1, nextUnreadAnchor(false, 4, 6, -1))
        assertEquals(4, nextUnreadAnchor(true, 4, 6, -1))
        assertEquals(4, nextUnreadAnchor(true, 6, 7, 4))
        assertEquals(-1, nextUnreadAnchor(true, 0, 2, -1))
        assertEquals(-1, nextUnreadAnchor(true, 6, 6, 4))
    }

    @Test fun writingBlockParsesMarkdownAndJson() {
        val md = parseWritingBlock("# Launch post\n## LinkedIn\nHello **world** 👋")
        assertEquals("Launch post", md?.title)
        assertEquals("LinkedIn", md?.subtitle)
        assertEquals("Hello **world** 👋", md?.body)
        val json = parseWritingBlock("""{"title":"Email","body":"Dear team"}""")
        assertEquals("Email", json?.title)
        assertEquals("Dear team", json?.body)
        assertNull(parseWritingBlock("   "))
    }
}
