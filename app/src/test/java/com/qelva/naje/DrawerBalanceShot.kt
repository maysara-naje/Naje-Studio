package com.qelva.naje

import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Metering v3: the side drawer shows the live balance as a plain 2-decimal number. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class DrawerBalanceShot {
    @get:Rule val rule = createComposeRule()

    @Test fun drawerLiveBalanceLight() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        LiveBalance.set(194.4237)
        rule.setContent { NajeRoot(true, StartArgs("drawer")) }
        rule.waitForIdle()
        rule.onNodeWithTextExists("194.42")
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android-metering/screens/drawer-balance.png")
        // a stream event moves the counter (plain number, no animation)
        LiveBalance.set(193.87)
        rule.waitForIdle()
        rule.onNodeWithTextExists("193.87")
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android-metering/screens/drawer-balance-after.png")
    }

    @Test fun formatIsTwoDecimals() { assertEquals("0.46", LiveBalance.text(0.4600)); assertEquals("1234.50", LiveBalance.text(1234.5)) }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onNodeWithTextExists(t: String) {
        onNode(androidx.compose.ui.test.hasText(t, substring = true)).assertExists()
    }
}
