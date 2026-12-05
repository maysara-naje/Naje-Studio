package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NajeMicroDetailsTest {
    @Test fun catalogHas250ItemsInTenCategoriesOf25() {
        assertEquals(10, NAJE_MICRO_DETAIL_CATEGORIES.size)
        NAJE_MICRO_DETAIL_CATEGORIES.forEach { cat ->
            assertEquals("category ${cat.id}", 25, cat.items.size)
        }
        assertEquals(250, NAJE_MICRO_DETAILS_250.size)
        assertEquals((1..250).toList(), NAJE_MICRO_DETAILS_250.map { it.id }.sorted())
    }

    @Test fun categoriesHaveRealBilingualTitles() {
        NAJE_MICRO_DETAIL_CATEGORIES.forEach { cat ->
            assertTrue("titleAr blank for ${cat.id}", cat.titleAr.isNotBlank())
            assertTrue("titleEn blank for ${cat.id}", cat.titleEn.isNotBlank())
        }
    }

    @Test fun catalogMakesNoImplementedClaims() {
        val banned = listOf("منفذة", "منفذ", "250 / 250")
        val texts = NAJE_MICRO_DETAILS_250.flatMap { listOf(it.title, it.spec, it.category) } +
            NAJE_MICRO_DETAIL_CATEGORIES.flatMap { listOf(it.titleAr, it.titleEn, it.subtitleAr) }
        texts.forEach { t ->
            banned.forEach { b ->
                assertTrue("Claim leaked: '$b' in '$t'", !t.contains(b))
            }
        }
    }

    @Test fun flattenedItemsResolveToTheirCategory() {
        val byId = NAJE_MICRO_DETAIL_CATEGORIES.associateBy { it.id }
        NAJE_MICRO_DETAILS_250.forEach { item ->
            val cat = byId[item.categoryId]
            assertTrue("orphan item ${item.id}", cat != null)
            assertEquals(cat!!.titleAr, item.category)
        }
    }

    @Test fun duplicateQueuedTextsResolveById() {
        val msgs = listOf(
            Msg("user", "نعم", kind = "pending", id = 11L),
            Msg("user", "نعم", kind = "pending", id = 22L),
            Msg("assistant", "نعم", id = 33L),
        )
        assertEquals(1, pendingMsgIndex(msgs, 22L, "نعم"))
        assertEquals(0, pendingMsgIndex(msgs, 11L, "نعم"))
        // Unknown id never bulk-matches: exact miss returns -1.
        assertEquals(-1, pendingMsgIndex(msgs, 99L, "نعم"))
        // Null id falls back to the first pending text match only.
        assertEquals(0, pendingMsgIndex(msgs, null, "نعم"))
        assertEquals(-1, pendingMsgIndex(msgs, null, "غير موجود"))
        // A sent bubble with the same text is never matched.
        val sent = listOf(Msg("user", "نعم", kind = "user", id = 44L))
        assertEquals(-1, pendingMsgIndex(sent, 44L, "نعم"))
        assertEquals(-1, pendingMsgIndex(sent, null, "نعم"))
    }

    @Test fun resolveQuoteTextUsesSelectionOrWholeText() {
        val text = "hello world"
        assertEquals("world", resolveQuoteText(text, 6, 11))
        assertEquals("hello world", resolveQuoteText(text, 3, 3))
        assertEquals("hello world", resolveQuoteText(text, 0, 0))
        assertEquals("hello world", resolveQuoteText(text, 8, 5))
        assertEquals("hello", resolveQuoteText(text, -4, 5))
        assertEquals("world", resolveQuoteText(text, 6, 500))
        assertEquals("hello world", resolveQuoteText("   ", 0, 3))
    }
}
