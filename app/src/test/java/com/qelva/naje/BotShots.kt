package com.qelva.naje

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodes
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class BotShots {
    @get:Rule val rule = createComposeRule()

    private fun start(draft: String) {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent { NajeRoot(true, StartArgs("bot", draft = draft)) }
        rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle()
    }

    private fun shot(name: String) =
        com.github.takahirom.roborazzi.captureScreenRoboImage((System.getenv("SHOTS_DIR") ?: "build/shots") + "/$name.png")

    @Test fun list() { start("list"); shot("bots-1-list") }
    @Test fun chat() { start("chat"); shot("bots-2-chat") }
    @Test fun chatMenu() { start("chat"); rule.onNodeWithContentDescription("المزيد").performClick(); rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle(); shot("bots-3-chat-menu") }
    @Test fun plusMenu() { start("chat"); rule.onNodeWithContentDescription("إرفاق").performClick(); rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle(); shot("bots-4-plus-menu") }
    @Test fun page() { start("page"); shot("bots-5-page") }
    @Test fun pageMenu() { start("page"); rule.onAllNodes(hasClickAction())[1].performClick(); rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle(); shot("bots-6-page-menu") }
}
