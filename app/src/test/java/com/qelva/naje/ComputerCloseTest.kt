package com.qelva.naje

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Finding [5]: closing the UI asks first only while a session id is bound. */
class ComputerCloseTest {
    @Test fun noSessionNeedsNoConfirm() {
        assertFalse(computerNeedsCloseConfirm(""))
        assertFalse(computerNeedsCloseConfirm("   "))
    }

    @Test fun activeSessionNeedsConfirm() {
        assertTrue(computerNeedsCloseConfirm("sess_123"))
    }
}
