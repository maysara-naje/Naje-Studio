package com.qelva.naje

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.qelva.naje.loginbrand.LineMorph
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
        MotionClock.foreground = true
        L10n.apply(ApplicationProvider.getApplicationContext(), "en")
    }

    @After fun restoreArabicStrings() {
        MotionClock.foreground = true
        L10n.apply(ApplicationProvider.getApplicationContext(), "ar")
    }

    @Test fun thinkingKeepsLoadingDescriptionAndLabelInDarkTheme() {
        rule.setContent { MaterialTheme(colorScheme = DarkC) { NajeThinking(size = 24.dp, label = "Working", preview = true) } }
        rule.onNodeWithContentDescription("Loading").assertExists()
        rule.onNodeWithText("Working").assertExists()
    }

    @Test fun thinkingKeepsLoadingDescriptionAndLabelInLightTheme() {
        rule.setContent { MaterialTheme(colorScheme = LightC) { NajeThinking(size = 56.dp, label = "Working", preview = true) } }
        rule.onNodeWithContentDescription("Loading").assertExists()
        rule.onNodeWithText("Working").assertExists()
    }

    @Test fun thinkingUsesArabicAccessibilityDescriptionWhenArabic() {
        L10n.apply(ApplicationProvider.getApplicationContext(), "ar")
        rule.setContent { MaterialTheme(colorScheme = DarkC) { NajeThinking(preview = true) } }
        rule.onNodeWithContentDescription("عم يتحمّل").assertExists()
    }

    @Test fun reasoningIndicatorShowsThinkingWhileStreamingAndHidesWhenDone() {
        rule.setContent {
            CompositionLocalProvider(LocalStill provides true) {
                MaterialTheme(colorScheme = DarkC) {
                    NajeReasoningIndicator(chatType = "text", hasStartedContent = false, isStreaming = true)
                }
            }
        }
        rule.onNodeWithContentDescription("Loading").assertExists()
    }

    @Test fun reasoningIndicatorOmitsThinkingWhenDone() {
        rule.setContent {
            CompositionLocalProvider(LocalStill provides true) {
                MaterialTheme(colorScheme = LightC) {
                    NajeReasoningIndicator(chatType = "text", hasStartedContent = true, isStreaming = false, thought = "Analyzed request")
                }
            }
        }
        rule.onNodeWithContentDescription("Loading").assertDoesNotExist()
    }

    @Test fun thinkingBadgeShowsCometAndLabel() {
        rule.setContent {
            CompositionLocalProvider(LocalStill provides true) {
                MaterialTheme(colorScheme = DarkC) {
                    NajeThinkingBadge(label = "Thinking")
                }
            }
        }
        rule.onNodeWithContentDescription("Loading").assertExists()
        rule.onNodeWithText("Thinking").assertExists()
    }

    @Test fun lineMorphHandlesAllScenesSafely() {
        rule.setContent {
            MaterialTheme(colorScheme = DarkC) {
                LineMorph(index = -1, color = Color.White, modifier = Modifier.size(120.dp, 60.dp), still = true)
                LineMorph(index = 7, color = Color.White, modifier = Modifier.size(120.dp, 60.dp), still = true)
            }
        }
    }

    @Test fun loginKeepsGoogleAndEmailSignInInDarkPreview() {
        rule.setContent { LoginScreen(still = true, previewDark = true) {} }
        rule.onNodeWithText(tr(R.string.login_google)).assertExists()
        rule.onNodeWithText(tr(R.string.login_email)).assertExists()
    }

    @Test fun loginKeepsGoogleAndEmailSignInInLightPreview() {
        rule.setContent { LoginScreen(still = true, previewDark = false) {} }
        rule.onNodeWithText(tr(R.string.login_google)).assertExists()
        rule.onNodeWithText(tr(R.string.login_email)).assertExists()
    }

    @Test fun loginKeepsArabicCopyInRtl() {
        L10n.apply(ApplicationProvider.getApplicationContext(), "ar")
        rule.setContent { LoginScreen(still = true, previewDark = true) {} }
        rule.onNodeWithText(tr(R.string.login_google)).assertExists()
        rule.onNodeWithText("الدخول بالبريد").assertExists()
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
