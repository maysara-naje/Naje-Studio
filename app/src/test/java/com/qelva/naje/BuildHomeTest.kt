package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Findings [3] + [4]: project-card binding and account-scoped, corruption-tolerant project loading. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BuildHomeTest {

    @Test
    fun explicitChatIdWinsOverStoredBindings() {
        val entries = mapOf<String, Any?>("pid:chat_a" to "p1", "pid:chat_b" to "p1")
        assertEquals("chat_explicit", resolveBuildChatKey("chat_explicit", entries, "p1"))
    }

    @Test
    fun storedBindingResolvesProjectChat() {
        val entries = mapOf<String, Any?>("pid:chat_a" to "p1", "at:chat_a" to 10L)
        assertEquals("chat_a", resolveBuildChatKey(null, entries, "p1"))
    }

    @Test
    fun unknownProjectResolvesToNull() {
        val entries = mapOf<String, Any?>("pid:chat_a" to "p1")
        assertNull(resolveBuildChatKey(null, entries, "p2"))
        assertNull(resolveBuildChatKey("  ", emptyMap(), ""))
    }

    @Test
    fun projectListSkipsCorruptEntriesInsteadOfDroppingAll() {
        val arr = JSONArray()
        arr.put(JSONObject().put("id", "a"))
        arr.put("oops-string")
        arr.put(JSONObject.NULL)
        arr.put(42)
        arr.put(JSONObject().put("id", "b"))

        val list = arr.toProjectList()

        assertEquals(listOf("a", "b"), list.map { it.optString("id") })
    }

    @Test
    fun cacheResetsWhenAccountChanges() {
        BuildProjects.clear()
        try {
            BuildProjects.loadedUid = "u1"
            BuildProjects.list = listOf(JSONObject().put("id", "x"))
            BuildProjects.hasAny = true
            BuildProjects.loaded = true
            BuildProjects.error = null

            BuildProjects.ensureUid("u1")
            assertTrue(BuildProjects.loaded)

            BuildProjects.ensureUid("u2")
            assertFalse(BuildProjects.loaded)
            assertFalse(BuildProjects.hasAny)
            assertTrue(BuildProjects.list.isEmpty())
            assertNull(BuildProjects.error)
            assertEquals("u2", BuildProjects.loadedUid)
        } finally {
            BuildProjects.clear()
        }
    }
}
