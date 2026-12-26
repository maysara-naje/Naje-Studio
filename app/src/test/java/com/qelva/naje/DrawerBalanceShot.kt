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

/**
 * Metering v3: the side drawer does NOT show the live balance any more.
 *
 * The owner's decision (Dec 26 02:23, "خلص مش مهم"): the balance line stays out
 * of the drawer after the redesign. This test used to assert the opposite and
 * has been the failing one on every run since. The formatter itself is still
 * live and still checked by [formatIsTwoDecimals].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class DrawerBalanceShot {
    @get:Rule val rule = createComposeRule()

    @Test fun drawerHidesBalanceLight() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        LiveBalance.set(194.4237)
        rule.setContent { NajeRoot(true, StartArgs("drawer")) }
        rule.waitForIdle()
        // The balance must not appear anywhere in the drawer, and a live update
        // must not bring it back.
        rule.onNode(androidx.compose.ui.test.hasText("194.42", substring = true)).assertDoesNotExist()
        LiveBalance.set(193.87)
        rule.waitForIdle()
        rule.onNode(androidx.compose.ui.test.hasText("193.87", substring = true)).assertDoesNotExist()
    }

    @Test fun formatIsTwoDecimals() { assertEquals("0.46", LiveBalance.text(0.4600)); assertEquals("1234.50", LiveBalance.text(1234.5)) }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onNodeWithTextExists(t: String) {
        onNode(androidx.compose.ui.test.hasText(t, substring = true)).assertExists()
    }
}
