package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** LazyColumn keys for notebooks must never collide, even when the server omits ids. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LearnKeyTest {
    @Test fun prefersId() {
        assertEquals("a", learnNotebookKey(JSONObject().put("id", "a").put("_id", "b"), 0))
    }

    @Test fun fallsBackToUnderscoreId() {
        assertEquals("b", learnNotebookKey(JSONObject().put("_id", "b"), 2))
    }

    @Test fun blankIdsFallBackToIndex() {
        assertEquals("idx_3", learnNotebookKey(JSONObject(), 3))
        assertEquals("idx_1", learnNotebookKey(JSONObject().put("id", "").put("_id", ""), 1))
    }

    @Test fun duplicateBlankIdsProduceUniqueKeys() {
        val notebooks = listOf(JSONObject(), JSONObject().put("id", ""), JSONObject().put("_id", ""))
        val keys = notebooks.mapIndexed { i, n -> learnNotebookKey(n, i) }
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(keys.all { it.isNotBlank() })
    }

    @Test fun distinctIdsStayDistinct() {
        val notebooks = listOf(JSONObject().put("id", "a"), JSONObject().put("id", "b"))
        val keys = notebooks.mapIndexed { i, n -> learnNotebookKey(n, i) }
        assertEquals(listOf("a", "b"), keys)
    }
}
