package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the Creative AI Pro Chat review fixes (dec3-grok-fixes).
 * Covers the pure policy helpers extracted from CreativeAiProChat.kt.
 */
class CreativeAiProChatLogicTest {

    // [1] Attachment cap: take() must never receive a negative count.
    @Test
    fun attachmentRoom_neverNegative() {
        assertEquals(4, attachmentRoom(0))
        assertEquals(2, attachmentRoom(2))
        assertEquals(0, attachmentRoom(4))
        assertEquals(0, attachmentRoom(5))
        assertEquals(0, attachmentRoom(99))
    }

    @Test
    fun attachmentRoom_takeNeverThrowsWhenOverCap() {
        val uris = listOf("a", "b", "c")
        // Regression: old code ran uris.take(4 - attachments.size) -> take(-1) -> crash.
        assertEquals(emptyList<String>(), uris.take(attachmentRoom(5)))
        assertEquals(listOf("a", "b"), uris.take(attachmentRoom(2)))
    }

    @Test
    fun canAddAttachment_respectsCap() {
        assertTrue(canAddAttachment(0))
        assertTrue(canAddAttachment(3))
        assertFalse(canAddAttachment(4))
        assertFalse(canAddAttachment(7))
    }

    // [3] Edit/redesign must carry the media URL: dedupe, keep the cap by dropping oldest.
    @Test
    fun mergeEditAttachmentUrls_dedupesAndCaps() {
        assertEquals(listOf("u1"), mergeEditAttachmentUrls(emptyList(), "u1"))
        assertEquals(listOf("u1"), mergeEditAttachmentUrls(listOf("u1"), "u1"))
        assertEquals(listOf("a", "b"), mergeEditAttachmentUrls(listOf("a", "b"), ""))
        assertEquals(listOf("a", "b"), mergeEditAttachmentUrls(listOf("a", "b"), "   "))
        val full = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "d", "n"), mergeEditAttachmentUrls(full, "n"))
        assertEquals(full, mergeEditAttachmentUrls(full, "c"))
    }

    // [4] Video outcome: FAILED only when both operationName and direct URL are blank.
    @Test
    fun classifyVideoResponse_failedOnlyWhenBothBlank() {
        assertEquals(ProVideoOutcome.POLL, classifyVideoResponse("op-1", ""))
        assertEquals(ProVideoOutcome.POLL, classifyVideoResponse("op-1", "https://x/v.mp4"))
        assertEquals(ProVideoOutcome.DIRECT, classifyVideoResponse("", "https://x/v.mp4"))
        assertEquals(ProVideoOutcome.FAILED, classifyVideoResponse("", ""))
        assertEquals(ProVideoOutcome.FAILED, classifyVideoResponse("   ", "  "))
    }

    // [5] Local-only gallery ids vs server generated_media doc ids.
    @Test
    fun isServerGalleryId_distinguishesLocalIds() {
        assertFalse(isServerGalleryId("gallery-1712345678901"))
        assertTrue(isServerGalleryId("abc123"))
        assertTrue(isServerGalleryId(""))
    }
}
