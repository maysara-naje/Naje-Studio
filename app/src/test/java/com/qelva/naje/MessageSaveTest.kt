package com.qelva.naje

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * BUG27 (Issue #14): on an image request the user message was never stored, because saving under the
 * client docId first read a doc that did not exist yet (HTTP 404) and the failure was swallowed.
 */
@RunWith(RobolectricTestRunner::class)
class MessageSaveTest {
    private class FakeStore(private val uid: String) {
        val docs = linkedMapOf<String, JSONObject>()
        val writes = mutableListOf<String>()
        private var seq = 0
        suspend fun get(id: String): JSONObject = docs[id]?.let { JSONObject(it.toString()) } ?: throw ApiError("HTTP 404", 404)
        suspend fun patch(id: String, d: JSONObject, mustNotExist: Boolean) {
            if (mustNotExist && docs.containsKey(id)) throw ApiError("HTTP 409", 409)
            docs[id] = JSONObject(d.toString()); writes += id
        }
        suspend fun create(d: JSONObject): String { val id = "auto_${seq++}"; docs[id] = JSONObject(d.toString()); writes += id; return id }
        fun owned(doc: JSONObject): JSONObject { if (!isOwnedBy(doc, uid)) throw ApiError("forbidden", 403); return doc }
        suspend fun save(docId: String?, data: JSONObject) = MessageSave.save(docId, data, ::get, ::patch, ::create, ::owned)
    }

    private fun msg(role: String, content: String, at: Long, owner: String = "u1") =
        JSONObject().put("chatId", "c1").put("ownerId", owner).put("userId", owner).put("role", role).put("content", content).put("createdAt", at)

    @Test fun firstSendCreatesUserMessageAndItSortsBeforeTheImageReply() = runBlocking {
        val store = FakeStore("u1")
        val userId = store.save("android_user1", msg("user", "ارسم قطة", 1_000L))
        val imageId = store.save(null, msg("assistant", "", 2_000L).put("mediaType", "image"))

        assertEquals("android_user1", userId)
        assertEquals(listOf("android_user1", imageId), store.writes)
        val ordered = store.docs.values.sortedBy { it.optLong("createdAt") }.map { it.optString("role") }
        assertEquals(listOf("user", "assistant"), ordered)
        assertEquals("ارسم قطة", store.docs["android_user1"]!!.optString("content"))
    }

    @Test fun existingDocStillNeedsOwnership() = runBlocking {
        val store = FakeStore("u1")
        store.docs["android_x"] = msg("user", "someone else", 5L, owner = "u2")
        try {
            store.save("android_x", msg("user", "mine", 6L))
            fail("expected 403")
        } catch (e: ApiError) {
            assertEquals(403, e.code)
        }
        assertEquals("someone else", store.docs["android_x"]!!.optString("content"))
    }

    @Test fun ownExistingDocIsPatched() = runBlocking {
        val store = FakeStore("u1")
        store.docs["android_y"] = msg("user", "old", 5L)
        store.save("android_y", msg("user", "new", 6L))
        assertEquals("new", store.docs["android_y"]!!.optString("content"))
    }

    @Test fun nonNotFoundReadErrorsAreNotTreatedAsNewDoc() = runBlocking {
        var patched = false
        try {
            MessageSave.save("android_z", msg("user", "x", 1L), get = { throw ApiError("HTTP 500", 500) },
                patch = { _, _, _ -> patched = true }, create = { "n" }, owned = { it })
            fail("expected 500")
        } catch (e: ApiError) {
            assertEquals(500, e.code)
        }
        assertTrue(!patched)
    }

    @Test fun failedUserSaveIsLoggedAndRetriedOnce() = runBlocking {
        val logs = mutableListOf<String>()
        val checks = mutableListOf<Boolean>()
        val id = RetryOnReconnect.saveUserMessageOrRetry("c1", "hi", 7L, checkExisting = false,
            save = { check -> checks += check; if (checks.size == 1) throw ApiError("HTTP 503", 503) else "android_ok" },
            log = { logs += it }, backoffMs = 0L)
        assertEquals("android_ok", id)
        assertEquals(listOf(false, true), checks)
        assertEquals(1, logs.size)
        assertTrue(logs[0].contains("503"))
        assertTrue(!logs[0].contains("hi"))
    }

    @Test fun givesUpAfterOneRetry() = runBlocking {
        val logs = mutableListOf<String>()
        var calls = 0
        val id = RetryOnReconnect.saveUserMessageOrRetry("c1", "hi", 8L, checkExisting = false,
            save = { calls++; throw ApiError("HTTP 404", 404) }, log = { logs += it }, backoffMs = 0L)
        assertNull(id)
        assertEquals(2, calls)
        assertEquals(2, logs.size)
    }
}
