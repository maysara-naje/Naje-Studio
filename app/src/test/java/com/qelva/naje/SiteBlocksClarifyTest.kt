package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Finding [3]: parseClarify must not throw on numbers beyond Int range. */
class SiteBlocksClarifyTest {
    @Test fun hugeQuestionNumberDoesNotThrowAndFallsBack() {
        val raw = "99999999999999999999999. Which plan fits?\n- Option A\n- Option B"
        val qs = parseClarify(raw)
        assertEquals(1, qs.size)
        assertEquals(1, qs[0].n)
        assertEquals("Which plan fits?", qs[0].q)
        assertEquals(listOf("Option A", "Option B"), qs[0].options)
    }

    @Test fun justOverIntMaxDoesNotThrow() {
        val raw = "2147483648) Big id?\n- A\n- B"
        val qs = parseClarify(raw)
        assertEquals(1, qs.size)
        assertEquals(listOf("A", "B"), qs[0].options)
    }

    @Test fun phoneLikeLeadingNumberDoesNotThrow() {
        val raw = "201017123456. Call me?\n- Yes\n- No"
        val qs = parseClarify(raw)
        assertEquals(1, qs.size)
        assertTrue(qs[0].options.size >= 2)
    }

    @Test fun normalNumberingIsPreserved() {
        val raw = "1. First?\n- A\n- B\n2. Second?\n- C\n- D"
        val qs = parseClarify(raw)
        assertEquals(listOf(1, 2), qs.map { it.n })
        assertEquals(listOf("A", "B"), qs[0].options)
        assertEquals(listOf("C", "D"), qs[1].options)
    }

    @Test fun emptyAndOptionlessInputYieldsNothing() {
        assertTrue(parseClarify("   ").isEmpty())
        assertTrue(parseClarify("1. Lonely?\n- Only one").isEmpty())
    }
}
