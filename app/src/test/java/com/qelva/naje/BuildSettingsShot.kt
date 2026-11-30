package com.qelva.naje

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots of the Naje Build settings panel (offline sample data). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class BuildSettingsShot {
    @get:Rule val rule = createComposeRule()

    private fun shot(section: String, dark: Boolean = false) {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalStill provides true) {
                MaterialTheme(colorScheme = if (dark) DarkC else LightC, typography = NajeType) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { NajeBuildSettingsUi(Modifier.fillMaxSize(), preview = true, startSection = section) }
                }
            }
        }
        rule.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android-buildpro/screens/build-settings-$section${if (dark) "-dark" else ""}.png")
    }

    @Test fun overview() = shot("overview")
    @Test fun design() = shot("design")
    @Test fun designDark() = shot("design", true)
    @Test fun publish() = shot("publish")
    @Test fun seo() = shot("seo")
    @Test fun versions() = shot("versions")
    @Test fun analytics() = shot("analytics")
    @Test fun ai() = shot("ai")
}
