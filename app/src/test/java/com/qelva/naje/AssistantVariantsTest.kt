package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** D3: 20 variants, stable ids, legacy colour migration. Pure logic, no Android. */
class AssistantVariantsTest {

    @Test
    fun catalogueIsTenAccentsTimesTwoBodies() {
        assertEquals(10, ASSISTANT_ACCENTS.size)
        assertEquals(
            listOf("gold", "green", "purple", "blue", "pink", "red", "orange", "cyan", "yellow", "teal"),
            ASSISTANT_ACCENTS.map { it.id },
        )
        assertEquals(20, AssistantVariant.ALL.size)
        assertEquals(20, AssistantVariant.ALL.map { it.id }.toSet().size)
        assertTrue(AssistantVariant.ALL.all { it.accent.ar.isNotBlank() && it.accent.en.isNotBlank() })
    }

    @Test
    fun variantIdFormatMatchesWebModelNaming() {
        assertEquals("white-gold", AssistantVariant.DEFAULT.id)
        assertEquals("black-gold", AssistantVariant(AssistantBody.BLACK, ASSISTANT_ACCENTS[0]).id)
        assertEquals("black-teal", AssistantVariant.parse("black-teal")!!.id)
    }

    @Test
    fun parseIsTolerantAndRejectsUnknown() {
        assertEquals("white-blue", AssistantVariant.parse(" White_Blue ")!!.id)
        assertEquals("white-blue", AssistantVariant.parse("blue-white")!!.id)
        assertNull(AssistantVariant.parse(null))
        assertNull(AssistantVariant.parse(""))
        assertNull(AssistantVariant.parse("white"))
        assertNull(AssistantVariant.parse("white-mauve"))
        assertNull(AssistantVariant.parse("grey-gold"))
        assertNull(AssistantVariant.parse("white-gold-extra"))
    }

    @Test
    fun everyVariantRoundTripsThroughIdAndColourHex() {
        for (variant in AssistantVariant.ALL) {
            assertEquals(variant, AssistantVariant.parse(variant.id))
            // Legacy colour keeps the accent; body re-derives from theme.
            val migrated = AssistantVariant.fromBotColorHex(variant.toBotColorHex(), darkTheme = variant.body == AssistantBody.BLACK)
            assertEquals(variant, migrated)
        }
    }

    @Test
    fun legacyPaletteColoursMapToNearestAccent() {
        // Existing BOT_PALETTE / avatar colours must land on a sane accent.
        assertEquals("blue", AssistantVariant.fromBotColorHex("#2563eb", false).accent.id)
        assertEquals("teal", AssistantVariant.fromBotColorHex("#14b8a6", false).accent.id)
        assertEquals("purple", AssistantVariant.fromBotColorHex("#8b5cf6", false).accent.id)
        assertEquals("red", AssistantVariant.fromBotColorHex("#f43f5e", false).accent.id)
        assertEquals("yellow", AssistantVariant.fromBotColorHex("#f59e0b", false).accent.id)
        // Near-grey legacy defaults carry no accent signal → gold default.
        assertEquals("gold", AssistantVariant.fromBotColorHex("#777777", false).accent.id)
        assertEquals("gold", AssistantVariant.fromBotColorHex("#111111", true).accent.id)
    }

    @Test
    fun bodyDefaultsFromThemeLikeWeb() {
        assertEquals(AssistantBody.WHITE, AssistantVariant.fromBotColorHex("#2563eb", darkTheme = false).body)
        assertEquals(AssistantBody.BLACK, AssistantVariant.fromBotColorHex("#2563eb", darkTheme = true).body)
    }

    @Test
    fun resolvePrefersStoredVariantThenColourThenDefault() {
        assertEquals("black-pink", AssistantVariant.resolve("black-pink", "#2563eb", false).id)
        assertEquals("white-blue", AssistantVariant.resolve("bogus", "#2563eb", false).id)
        assertEquals("white-gold", AssistantVariant.resolve(null, null, false).id)
        assertEquals("black-gold", AssistantVariant.resolve("", "not-a-colour", true).id)
    }

    @Test
    fun hexParsingHandlesShortAndAlphaForms() {
        assertEquals(Triple(255, 0, 0), parseHexRgb("#f00"))
        assertEquals(Triple(37, 99, 235), parseHexRgb("2563EB"))
        assertEquals(Triple(37, 99, 235), parseHexRgb("#FF2563EB"))
        assertNull(parseHexRgb("#12"))
        assertNull(parseHexRgb("#gggggg"))
        assertNull(parseHexRgb(null))
    }
}
