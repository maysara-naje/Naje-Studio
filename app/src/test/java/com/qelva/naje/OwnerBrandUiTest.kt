package com.qelva.naje

import android.graphics.BitmapFactory
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class OwnerBrandUiTest {
    @get:Rule val rule = createComposeRule()

    @Before fun setEnglishStrings() {
        L10n.apply(ApplicationProvider.getApplicationContext(), "en")
    }

    @After fun restoreArabicStrings() {
        L10n.apply(ApplicationProvider.getApplicationContext(), "ar")
    }

    @Test fun thinkingKeepsLoadingDescriptionAndLabelInDarkTheme() {
        rule.setContent { MaterialTheme(colorScheme = DarkC) { NajeThinking(label = "Working", preview = true) } }
        rule.onNodeWithContentDescription("Loading").assertExists()
        rule.onNodeWithText("Working").assertExists()
    }

    @Test fun thinkingKeepsLoadingDescriptionAndLabelInLightTheme() {
        rule.setContent { MaterialTheme(colorScheme = LightC) { NajeThinking(label = "Working", preview = true) } }
        rule.onNodeWithContentDescription("Loading").assertExists()
        rule.onNodeWithText("Working").assertExists()
    }

    @Test fun loginKeepsGoogleSignInAndAdminEntryInDarkPreview() {
        rule.setContent { LoginScreen(still = true, previewDark = true) {} }
        rule.onNodeWithText(tr(R.string.login_google)).assertExists()
        rule.onNodeWithText("Admin sign-in").assertExists()
    }

    @Test fun loginKeepsGoogleSignInAndAdminEntryInLightPreview() {
        rule.setContent { LoginScreen(still = true, previewDark = false) {} }
        rule.onNodeWithText(tr(R.string.login_google)).assertExists()
        rule.onNodeWithText("Admin sign-in").assertExists()
    }

    @Test fun thinkingLogosKeepTransparentCorners() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val black = BitmapFactory.decodeResource(context.resources, R.drawable.naje_n_black)
        val white = BitmapFactory.decodeResource(context.resources, R.drawable.naje_n_white)
        assertEquals(0, black.getPixel(0, 0) ushr 24)
        assertEquals(0, white.getPixel(0, 0) ushr 24)
        black.recycle()
        white.recycle()
    }
}
