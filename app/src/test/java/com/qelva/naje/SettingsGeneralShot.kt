package com.qelva.naje

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Full general-settings scroll shots + colours/languages screens, from the real code. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class SettingsGeneralShot {
    @get:Rule val rule = createComposeRule()

    private val dir: String get() = System.getenv("SHOTS_DIR") ?: "/home/hatch/workspace/naje-settings-shots2"

    private fun shot(name: String) {
        rule.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$dir/$name.png")
    }

    @Test fun settingsFullScroll() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent { NajeRoot(true, StartArgs("settings")) }
        rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle()
        for (i in 1..14) { rule.onAllNodes(hasScrollAction())[0].performTouchInput { swipeDown() }; rule.waitForIdle() }
        shot("settings-1-top")
        for (i in 2..11) {
            rule.onAllNodes(hasScrollAction())[0].performTouchInput { swipe(center, center.copy(y = center.y - 700f), 350) }
            rule.waitForIdle(); Thread.sleep(250); rule.waitForIdle()
            shot(if (i == 11) "settings-11-tail" else "settings-$i")
        }
    }

    @Test fun colorsScreen() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = LightC, typography = NajeType) {
                    AccentColorsScreen {}
                }
            }
        }
        shot("settings-colors")
    }

    @Test fun usageScreen() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = LightC, typography = NajeType) {
                    UsageHistorySheet(preview = true) {}
                }
            }
        }
        rule.waitForIdle(); Thread.sleep(400); rule.waitForIdle()
        shot("settings-usage")
    }

    @Test fun languagesScreen() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = LightC, typography = NajeType) {
                    LanguagesScreen {}
                }
            }
        }
        shot("settings-languages")
    }

    @Test fun connectorConnectSheet() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        val drive = BotConnectorCatalog.specs.first { it.id == "drive" }
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = LightC, typography = NajeType) {
                    BotConnectorConnectSheet(BotConnectorCatalog.toConnector(drive), onContinue = {}, onDismiss = {})
                }
            }
        }
        rule.waitForIdle(); Thread.sleep(400); rule.waitForIdle()
        shot("connector-connect-sheet")
    }

    @Test fun workspaceServicesSheet() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        // Workspace pick-what-you-need sheet: البريد pre-checked (as from the
        // assistant card), الدرايف already linked, the rest unchecked.
        val workspace = sampleBotConnectors().first { it.isWorkspace }
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = LightC, typography = NajeType) {
                    BotConnectorConnectSheet(
                        workspace,
                        initialServices = setOf("gmail"),
                        choosePrompt = true,
                        onContinue = {},
                        onDismiss = {},
                    )
                }
            }
        }
        rule.waitForIdle(); Thread.sleep(400); rule.waitForIdle()
        shot("workspace-services-sheet")
    }
}
