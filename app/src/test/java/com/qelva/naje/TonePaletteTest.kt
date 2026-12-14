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
            val scheme = Room.colorScheme(theme, dark = true)
            assertEquals(theme.name, Color.Black, scheme.background)
            assertEquals(theme.name, Color(0xFF212121), scheme.surface)
            assertEquals(theme.name, Color(0xFF2F2F2F), scheme.surfaceVariant)
            assertEquals(theme.name, Color.White, scheme.onBackground)
            assertEquals(theme.name, Color.White, scheme.onSurface)
            assertEquals(theme.name, Color(0xFFAFAFAF), scheme.onSurfaceVariant)
            assertEquals(theme.name, Color(0xFF3A3A3A), scheme.outlineVariant)
        }
    }

    @Test fun defaultDarkColorSchemeUsesFlatNeutralTokens() {
        assertEquals(Color.Black, DarkC.background)
        assertEquals(Color(0xFF212121), DarkC.surface)
        assertEquals(Color(0xFF2F2F2F), DarkC.surfaceContainerHigh)
        assertEquals(Color.White, DarkC.onBackground)
        assertEquals(Color(0xFFAFAFAF), DarkC.onSurfaceVariant)
        assertEquals(Color(0xFF3A3A3A), DarkC.outlineVariant)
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
