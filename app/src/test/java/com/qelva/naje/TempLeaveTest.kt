package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dec3-fix/android-Skills-84 [3]: leaving a temp chat must ask whenever messages exist. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TempLeaveTest {
    @Before fun reset() {
        TempChat.on = false
        TempLeave.pending = null
    }

    @Test fun offGoesStraightThrough() {
        var ran = false
        TempLeave.ask(5) { ran = true }
        assertTrue(ran)
        assertNull(TempLeave.pending)
    }

    @Test fun emptyTempLeavesSilentlyAndSwitchesOff() {
        TempChat.on = true
        var ran = false
        TempLeave.ask(0) { ran = true }
        assertTrue(ran)
        assertNull(TempLeave.pending)
        assertFalse(TempChat.on)
    }

    @Test fun oneMessageAsksInsteadOfDeleting() {
        TempChat.on = true
        var ran = false
        TempLeave.ask(1) { TempChat.on = false; ran = true }
        assertFalse(ran)
        assertTrue(TempChat.on)
        // Dialog confirm path (TempLeaveDialog): clears temp mode and runs the navigation.
        TempLeave.pending?.invoke()
        TempLeave.pending = null
        assertTrue(ran)
        assertFalse(TempChat.on)
    }

    @Test fun twoAndThreeMessagesAsk() {
        for (n in listOf(2, 3, 4, 10)) {
            TempChat.on = true
            TempLeave.pending = null
            var ran = false
            TempLeave.ask(n) { ran = true }
            assertFalse("msgCount=$n must ask, not go", ran)
            assertEquals("msgCount=$n must arm the dialog", true, TempLeave.pending != null)
        }
    }

    @Test fun negativeCountBehavesLikeEmpty() {
        TempChat.on = true
        var ran = false
        TempLeave.ask(-1) { ran = true }
        assertTrue(ran)
        assertFalse(TempChat.on)
    }
}
