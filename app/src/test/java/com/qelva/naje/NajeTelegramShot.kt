package com.qelva.naje

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class NajeTelegramShot {
    @get:Rule val rule = createComposeRule()

    @Test fun emptyTextChatShowsArabicTelegramCard() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent { NajeRoot(true, StartArgs("chat", draft = "telegram", dark = false, chatType = "text")) }
        rule.waitForIdle()
        rule.onNode(hasText("ناجي على تيليجرام")).assertExists()
        rule.onNode(hasText("ربط الحساب")).assertExists()
        captureScreenRoboImage("/tmp/naje-telegram-android-first-chat.png")
    }

    @Test fun onlyOfficialBotDeepLinksAreAccepted() {
        val code = "A".repeat(43)
        val url = "https://t.me/TestNaje_bot?start=$code"
        assertEquals(url, checkedNajeTelegramUrl(url))
        assertNull(checkedNajeTelegramUrl("https://t.me.example/TestNaje_bot?start=$code"))
        assertNull(checkedNajeTelegramUrl("https://t.me/TestNaje_bot?start=$code&other=1"))
    }
}
