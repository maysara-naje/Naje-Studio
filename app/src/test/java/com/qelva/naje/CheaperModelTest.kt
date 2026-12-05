package com.qelva.naje

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Findings [3] + [4]: the cheaper-tier pick is scoped per screen and never leaks across chats. */
class CheaperModelTest {
    @Before fun reset() {
        CheaperModel.target = null
        CheaperModel.hosts = 0
    }

    @After fun cleanUp() {
        CheaperModel.target = null
        CheaperModel.hosts = 0
    }

    @Test fun takeForEmptyIsNull() {
        assertNull(CheaperModel.takeFor("chat-a"))
    }

    @Test fun takeForMatchingKeyConsumesAndClears() {
        CheaperModel.target = "chat-a" to "lite"
        assertEquals("lite", CheaperModel.takeFor("chat-a"))
        assertNull(CheaperModel.target)
    }

    @Test fun takeForForeignKeyKeepsTarget() {
        CheaperModel.target = "chat-a" to "lite"
        assertNull(CheaperModel.takeFor("chat-b"))
        assertEquals("chat-a" to "lite", CheaperModel.target)
    }
}
