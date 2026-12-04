package com.qelva.naje

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** t554u: the sidebar chat row's ⋮ and long-press must open the chat actions, and the actions must react to taps. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class SidebarActionsTest {
    @get:Rule val rule = createComposeRule()

    private fun start(screen: String) {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, "ar")
        // PendingChatDelete is process-global: a scheduled hide from another test would
        // leak into this one and depend on execution order, so reset it for isolation.
        PendingChatDelete.undo()
        rule.setContent { NajeRoot(true, StartArgs(screen)) }
        rule.waitForIdle()
    }

    @Test fun dotsOpenActionsAndDeleteConfirm() {
        start("drawer")
        val title = tr(R.string.s_288b042f)
        rule.onAllNodesWithText(title).assertCountEquals(1)
        // Chat rows sit below the fold of the tall drawer: scroll, settle, then tap.
        rule.onAllNodesWithContentDescription("خيارات المحادثة").onFirst().performScrollTo()
        rule.waitForIdle()
        rule.onAllNodesWithContentDescription("خيارات المحادثة").onFirst().performClick()
        rule.waitForIdle()
        // sheet open: its header repeats the chat title
        rule.onAllNodesWithText(title).assertCountEquals(2)
        com.github.takahirom.roborazzi.captureScreenRoboImage("/tmp/naje-shots/sidebar-actions.png")
        // ChatOptionsMenuSheet copy (Arabic): menu row «حذف», confirm «نعم، احذف».
        rule.onNodeWithText("حذف").performClick(); rule.waitForIdle()
        rule.onNodeWithText("نعم، احذف").assertExists()
        com.github.takahirom.roborazzi.captureScreenRoboImage("/tmp/naje-shots/sidebar-delete-confirm.png")
        rule.onNodeWithText("نعم، احذف").performClick(); rule.waitForIdle()
        // Confirming removes the row from the drawer list (optimistic delete) and closes the sheet.
        rule.onAllNodesWithText(title).assertCountEquals(0)
    }

    @Test fun longPressOpensActions() {
        start("drawer")
        val title = tr(R.string.s_288b042f)
        rule.onNodeWithText(title).performScrollTo()
        rule.waitForIdle()
        rule.onNodeWithText(title).performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onAllNodesWithText(title).assertCountEquals(2)
        // ChatOptionsMenuSheet copy (Arabic): menu row «إعادة تسمية», save «حفظ».
        rule.onNodeWithText("إعادة تسمية").performClick(); rule.waitForIdle()
        rule.onNodeWithText("حفظ").assertExists()
    }

    @Test fun deleteHidesRowWithUndo() {
        start("drawer")
        val title = tr(R.string.s_288b042f)
        rule.runOnIdle { PendingChatDelete.schedule("s1", title, kotlinx.coroutines.MainScope()) { } }
        rule.waitForIdle()
        rule.onAllNodesWithText(title).assertCountEquals(0)
        rule.onNodeWithText("تراجع").performScrollTo(); rule.waitForIdle()
        rule.onNodeWithText("تراجع").performClick(); rule.waitForIdle()
        rule.onAllNodesWithText(title).assertCountEquals(1)
        assertTrue(!PendingChatDelete.isHidden("s1"))
    }

    @Test fun adminRowOnlyForAdmin() {
        UserFlags.admin = false; PreviewFlags.admin = false
        start("settings")
        rule.onAllNodesWithText("شحن باقة لمستخدم").assertCountEquals(0)
    }

    @Test fun adminRowOpensGrantSheet() {
        PreviewFlags.admin = true
        start("settings")
        rule.onNodeWithText("شحن باقة لمستخدم").performScrollTo().performClick(); rule.waitForIdle()
        rule.onAllNodesWithText("شحن باقة لمستخدم").assertCountEquals(2) // row + sheet title
        rule.onNodeWithText("بحث").assertExists()
        PreviewFlags.admin = false
    }
}
