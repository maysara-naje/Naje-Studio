package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/** Idempotency contract for admin grant retries: one op keeps one requestId. */
class AdminGrantIdempotencyTest {

    @Test
    fun sameOpReusesRequestIdAcrossRetries() {
        val sync = AdminGrantIdempotency()
        val first = sync.requestIdFor("user@gmail.com|plan_pro")
        assertEquals(first, sync.requestIdFor("user@gmail.com|plan_pro"))
        assertEquals(first, sync.requestIdFor("user@gmail.com|plan_pro"))
    }

    @Test
    fun requestIdIsUuid() {
        val sync = AdminGrantIdempotency()
        val id = sync.requestIdFor("user@gmail.com|plan_pro")
        // Must parse as a UUID (no weak timestamp+random scheme).
        UUID.fromString(id)
    }

    @Test
    fun opChangeMintsNewRequestId() {
        val sync = AdminGrantIdempotency()
        val a = sync.requestIdFor("a@gmail.com|plan_pro")
        val b = sync.requestIdFor("b@gmail.com|plan_pro")
        val c = sync.requestIdFor("a@gmail.com|topup_100")
        assertNotEquals(a, b)
        assertNotEquals(a, c)
        // Original op still stable afterwards.
        assertEquals(a, sync.requestIdFor("a@gmail.com|plan_pro"))
    }

    @Test
    fun successDropsIdAndLocksOpUntilNewIntent() {
        val sync = AdminGrantIdempotency()
        val op = "user@gmail.com|plan_pro"
        val before = sync.requestIdFor(op)
        assertFalse(sync.isGranted(op))

        sync.markSuccess(op)
        assertTrue(sync.isGranted(op))
        assertFalse(sync.isGranted("other@gmail.com|plan_pro"))

        // A later grant for the same op is a NEW intent with a NEW id (no replay).
        val after = sync.requestIdFor(op)
        assertNotEquals(before, after)
        UUID.fromString(after)

        // Fresh intent (new lookup / email edit / pack change) unlocks the button.
        sync.onNewIntent()
        assertFalse(sync.isGranted(op))
    }
}
