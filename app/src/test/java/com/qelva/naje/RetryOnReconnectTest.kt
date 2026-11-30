package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryOnReconnectTest {
    @Test fun duplicateMessageIdIsClaimedOnlyOnce() {
        val queue = RetryQueue()
        assertTrue(queue.enqueue("send:chat:42", "مرحبا"))
        assertFalse(queue.enqueue("send:chat:42", "مرحبا"))
        assertEquals(1, queue.size())

        assertEquals(listOf("send:chat:42" to "مرحبا"), queue.drain())
        assertTrue(queue.drain().isEmpty())
        assertTrue(queue.isDelivered("send:chat:42"))
        assertFalse(queue.enqueue("send:chat:42", "مرحبا"))
    }

    @Test fun cancelledMessageIsNeverClaimed() {
        val queue = RetryQueue()
        assertTrue(queue.enqueue("send:chat:7", "نص"))
        queue.cancel("send:chat:7")

        assertFalse(queue.isQueued("send:chat:7"))
        assertTrue(queue.drain().isEmpty())
        assertFalse(queue.isDelivered("send:chat:7"))
    }

    @Test fun reconnectAffectsOnlyOutstandingMessages() {
        val queue = RetryQueue()
        queue.enqueue("send:chat:1", "first")
        queue.enqueue("send:chat:2", "second")

        assertEquals(listOf("send:chat:1" to "first", "send:chat:2" to "second"), queue.drain())
        assertEquals(0, queue.size())
        assertTrue(queue.isDelivered("send:chat:1"))
        assertTrue(queue.isDelivered("send:chat:2"))
    }
}
