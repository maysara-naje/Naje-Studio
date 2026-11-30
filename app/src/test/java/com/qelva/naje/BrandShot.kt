package com.qelva.naje

import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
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
class BrandShot {
    @get:Rule val rule = createComposeRule()

    private fun start(sub: String, dark: Boolean = false) {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent { NajeRoot(true, StartArgs("studios", "brand", sub, dark = dark)) }
        rule.waitForIdle()
        Thread.sleep(300)
        rule.waitForIdle()
    }

    private fun shot(name: String) =
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android/screens/$name.png")

    @Test fun chatHome() { start(""); shot("bc-brand-home") }
    @Test fun studio() { start("studio"); shot("bc-brand-studio") }
    @Test fun studioDark() { start("studio", dark = true); shot("bc-brand-studio-dark") }
    @Test fun sentFromStudio() { start("sent"); shot("bc-brand-sent") }
    @Test fun resizeSheet() { start("resize"); shot("bc-brand-resize") }
    @Test fun checkSheet() { start("check"); shot("bc-brand-check") }
    @Test fun kits() { start("kits"); shot("bc-brand-kits") }
    @Test fun revealSheet() { start("reveal"); shot("bc-brand-reveal") }
    @Test fun motionResult() { start("motion"); shot("bc-brand-motion") }
    @Test fun hybridSheet() { start("hybrid"); shot("bc-brand-hybrid") }
}
