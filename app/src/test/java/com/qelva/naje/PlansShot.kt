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
class PlansShot {
    @get:Rule val rule = createComposeRule()

    private fun start(dark: Boolean = false, sub: String = "") {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        rule.setContent { NajeRoot(true, StartArgs("plans", draft = sub, dark = dark)) }
        rule.waitForIdle()
    }

    @Test fun everyoneLight() {
        start()
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android/screens/plans-everyone-light.png")
    }

    @Test fun designersLight() {
        start(sub = "designers")
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android/screens/plans-designers-light.png")
    }

    @Test fun developersLight() {
        start(sub = "devs")
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android/screens/plans-developers-light.png")
    }

    @Test fun everyoneDark() {
        start(dark = true)
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android/screens/plans-everyone-dark.png")
    }
}
