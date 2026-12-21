package com.qelva.naje

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Assistant composer: pill ↔ expanded, waveform ↔ send arrow, «+» ↔ «×» popover, placeholder. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-xxhdpi")
class AssistantComposerTest {

    @get:Rule
    val rule = createComposeRule()

    // ── Pure state ───────────────────────────────────────────────────────

    @Test
    fun placeholderUsesAssistantName() {
        assertEquals("اسأل يزن", assistantComposerPlaceholder("يزن", english = false))
        assertEquals("اسأل مساعدك", assistantComposerPlaceholder("  ", english = false))
        assertEquals("Ask Yazan", assistantComposerPlaceholder("Yazan", english = true))
        assertEquals("Ask your assistant", assistantComposerPlaceholder("", english = true))
    }

    @Test
    fun pillOnlyWhenIdleUnfocusedAndEmpty() {
        assertEquals(AssistantComposerShape.PILL, assistantComposerShape(false, "", false))
        assertEquals(AssistantComposerShape.PILL, assistantComposerShape(false, "   ", false))
        assertEquals(AssistantComposerShape.EXPANDED, assistantComposerShape(true, "", false))
        assertEquals(AssistantComposerShape.EXPANDED, assistantComposerShape(false, "هلا", false))
        assertEquals(AssistantComposerShape.EXPANDED, assistantComposerShape(false, "", true))
    }

    @Test
    fun waveformBecomesSendArrowWithTextOrAttachments() {
        assertEquals(AssistantComposerAction.LIVE_VOICE, assistantComposerAction("", false))
        assertEquals(AssistantComposerAction.LIVE_VOICE, assistantComposerAction("  ", false))
        assertEquals(AssistantComposerAction.SEND, assistantComposerAction("هلا", false))
        assertEquals(AssistantComposerAction.SEND, assistantComposerAction("", true))
    }

    @Test
    fun typingStateIdleTypingPaused() {
        assertEquals(AssistantComposerTyping.IDLE, resolveAssistantComposerTyping("", 1_000L, 1_100L))
        assertEquals(AssistantComposerTyping.TYPING, resolveAssistantComposerTyping("ه", 1_000L, 1_300L))
        assertEquals(AssistantComposerTyping.PAUSED, resolveAssistantComposerTyping("هلا", 1_000L, 1_900L))
        assertEquals(AssistantComposerTyping.PAUSED, resolveAssistantComposerTyping("هلا", 0L, 5_000L))
    }

    @Test
    fun popoverHasThreeRowsInOrder() {
        assertEquals(
            listOf("كاميرا", "معرض الصور", "الملفات"),
            AssistantAttachOption.entries.map { it.ar },
        )
        assertEquals(
            listOf("Camera", "Photo Gallery", "Files"),
            AssistantAttachOption.entries.map { it.en },
        )
    }

    // ── Compose ──────────────────────────────────────────────────────────

    private var text by mutableStateOf("")
    private var sent = 0
    private var live = 0
    private var mic = 0
    private val picked = mutableListOf<AssistantAttachOption>()

    private fun setComposer() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(Modifier.fillMaxWidth().padding(12.dp)) {
                    AssistantComposer(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = assistantComposerPlaceholder("يزن", english = false),
                        onSend = { sent++ },
                        onMic = { mic++ },
                        onLiveVoice = { live++ },
                        onCamera = { picked += AssistantAttachOption.CAMERA },
                        onGallery = { picked += AssistantAttachOption.GALLERY },
                        onFiles = { picked += AssistantAttachOption.FILES },
                    )
                }
            }
        }
    }

    private fun rootHeight() = rule.onNodeWithTag(AssistantComposerTags.ROOT).getUnclippedBoundsInRoot().let { it.bottom - it.top }

    @Test
    fun collapsedPillShowsPlaceholderPlusMicAndLiveVoice() {
        setComposer()
        rule.onNodeWithText("اسأل يزن").assertIsDisplayed()
        rule.onNodeWithTag(AssistantComposerTags.PLUS).assertIsDisplayed()
        rule.onNodeWithTag(AssistantComposerTags.MIC).assertIsDisplayed()
        rule.onNodeWithTag(AssistantComposerTags.ACTION).assertIsDisplayed()
        val h = rootHeight()
        assertTrue("pill height $h", h < 64.dp)

        // Physical layout: «+» on the right, action + mic on the left.
        val plus = rule.onNodeWithTag(AssistantComposerTags.PLUS).getUnclippedBoundsInRoot()
        val action = rule.onNodeWithTag(AssistantComposerTags.ACTION).getUnclippedBoundsInRoot()
        val micB = rule.onNodeWithTag(AssistantComposerTags.MIC).getUnclippedBoundsInRoot()
        assertTrue(plus.left > micB.left)
        assertTrue(micB.left > action.left)

        rule.onNodeWithTag(AssistantComposerTags.ACTION).performClick()
        assertEquals(1, live)
        assertEquals(0, sent)
        rule.onNodeWithTag(AssistantComposerTags.MIC).performClick()
        assertEquals(1, mic)
    }

    @Test
    fun focusExpandsAndTypingSwitchesToSendArrow() {
        setComposer()
        val pill = rootHeight()
        rule.onNodeWithTag(AssistantComposerTags.FIELD).performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(600)
        val expanded = rootHeight()
        assertTrue("expanded $expanded > pill $pill", expanded > pill + 30.dp)

        rule.onNodeWithTag(AssistantComposerTags.FIELD).performTextInput("هلا")
        rule.waitForIdle()
        rule.onNodeWithText("هلا").assertTextEquals("هلا")
        rule.onNodeWithTag(AssistantComposerTags.ACTION).performClick()
        assertEquals(1, sent)
        assertEquals(0, live)
    }

    @Test
    fun plusOpensThreeRowPopoverAndItemsFire() {
        setComposer()
        rule.onNodeWithTag(AssistantComposerTags.PLUS).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(AssistantComposerTags.POPOVER).assertIsDisplayed()
        rule.onNodeWithText("كاميرا").assertIsDisplayed()
        rule.onNodeWithText("معرض الصور").assertIsDisplayed()
        rule.onNodeWithText("الملفات").assertIsDisplayed()
        // Opening «+» keeps the idle pill collapsed.
        assertTrue(rootHeight() < 64.dp)

        rule.onNodeWithTag(AssistantComposerTags.option(AssistantAttachOption.GALLERY)).performClick()
        rule.waitForIdle()
        assertEquals(listOf(AssistantAttachOption.GALLERY), picked)
        rule.onNodeWithTag(AssistantComposerTags.POPOVER).assertDoesNotExist()

        rule.onNodeWithTag(AssistantComposerTags.PLUS).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(AssistantComposerTags.option(AssistantAttachOption.CAMERA)).performClick()
        rule.onNodeWithTag(AssistantComposerTags.PLUS).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(AssistantComposerTags.option(AssistantAttachOption.FILES)).performClick()
        rule.waitForIdle()
        assertEquals(
            listOf(AssistantAttachOption.GALLERY, AssistantAttachOption.CAMERA, AssistantAttachOption.FILES),
            picked,
        )
    }
}
