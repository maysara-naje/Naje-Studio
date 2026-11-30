package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure helpers behind the 13a/13b system-polish UI (widget sizing, cache label, text scale). */
class UiPolishHelpersTest {
    @Test fun widgetChatRowsNeedRoomAtEveryFontScale() {
        assertEquals(228, widgetChatRowsMinHeightDp(1f))
        assertTrue(widgetChatRowsMinHeightDp(1.5f) > widgetChatRowsMinHeightDp(1f))
        assertEquals(228, widgetChatRowsMinHeightDp(0.8f))
        assertEquals(228, widgetChatRowsMinHeightDp(0f))
        assertEquals(228, widgetChatRowsMinHeightDp(Float.NaN))
        assertEquals(widgetChatRowsMinHeightDp(2f), widgetChatRowsMinHeightDp(9f))
    }

    @Test fun freedLabelFormatsEnglishAndArabic() {
        assertEquals("Nothing cached locally", PrivacyControls.freedLabel(0, true))
        assertEquals("ما في كاش محلي", PrivacyControls.freedLabel(0, false))
        assertEquals("Freed 0.3 MB", PrivacyControls.freedLabel(256L * 1024, true))
        assertEquals("تحرّر 0.3 م.ب", PrivacyControls.freedLabel(256L * 1024, false))
        assertEquals("Freed 0.05 MB", PrivacyControls.freedLabel(52_428, true))
        assertEquals("Freed 2.5 MB", PrivacyControls.freedLabel(2L * 1024 * 1024 + 512L * 1024, true))
        assertEquals("Nothing cached locally", PrivacyControls.freedLabel(-5, true))
    }

    @Test fun textScalePercentAndIndexFollowSteps() {
        assertEquals(85, AppScale.percent(0.85f))
        assertEquals(100, AppScale.percent(1f))
        assertEquals(150, AppScale.percent(1.5f))
        assertEquals(0, AppScale.indexOf(0.85f))
        assertEquals(1, AppScale.indexOf(0.95f))
        assertEquals(4, AppScale.indexOf(1.5f))
        assertEquals(1, AppScale.indexOf(Float.NaN))
    }
}
