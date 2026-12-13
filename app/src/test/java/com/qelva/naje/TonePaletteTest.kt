package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Test
import androidx.compose.ui.graphics.Color

class TonePaletteTest {
    @Test fun everyNamedDarkThemeUsesTheFlatNeutralPalette() {
        val expected = RoomPalette(
            canvas = Color(0xFF000000),
            elevated = Color(0xFF212121),
            card = Color(0xFF2F2F2F),
            ink = Color.White,
            muted = Color(0xFFAFAFAF),
            line = Color(0xFF3A3A3A),
        )

        NajeColorTheme.entries.forEach { theme ->
            assertEquals(theme.name, expected, Room.palette(theme, dark = true))
        }
    }

    @Test fun lightThemePaletteRemainsUnchanged() {
        assertEquals(
            RoomPalette(
                canvas = Color.White,
                elevated = Color.White,
                card = Color.White,
                ink = Color(0xFF18181B),
                muted = Color(0xFF71717A),
                line = Color(0xFFE4E4E7),
            ),
            Room.palette(NajeColorTheme.VIOLET, dark = false),
        )
    }
}
