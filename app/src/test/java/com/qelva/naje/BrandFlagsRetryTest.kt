package com.qelva.naje

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** BrandLogoPack-79: flag loads must retry after a transient network failure instead of locking the pack off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BrandFlagsRetryTest {
    @Before fun reset() {
        BrandLogoPackFlags.resetForTest()
        BrandMotionFlags.resetForTest()
        BrandKitFlags.resetForTest()
    }

    @Test fun logoPackBothSourcesFailRetries() = runBlocking {
        var calls = 0
        suspend fun down(): JSONObject? { calls++; return null }
        assertFalse(BrandLogoPackFlags.loadFor("u1", ::down, ::down))
        assertFalse(BrandLogoPackFlags.on)
        assertFalse(BrandLogoPackFlags.loadFor("u1", ::down, ::down))
        assertEquals(4, calls)
    }

    @Test fun logoPackSingleFailureWithOtherOffRetries() = runBlocking {
        var calls = 0
        val off: suspend () -> JSONObject? = { calls++; JSONObject() }
        val down: suspend () -> JSONObject? = { calls++; null }
        assertFalse(BrandLogoPackFlags.loadFor("u1", down, off))
        assertFalse(BrandLogoPackFlags.on)
        // Not cached: the next open retries the failed source.
        assertFalse(BrandLogoPackFlags.loadFor("u1", down, off))
        assertEquals(4, calls)
    }

    @Test fun logoPackSingleSuccessWithFlagOnCaches() = runBlocking {
        var calls = 0
        val down: suspend () -> JSONObject? = { calls++; null }
        val on: suspend () -> JSONObject? = { calls++; JSONObject().put("brandLogoPack", true) }
        assertTrue(BrandLogoPackFlags.loadFor("u1", down, on))
        assertTrue(BrandLogoPackFlags.on)
        // Cached: no more network.
        assertTrue(BrandLogoPackFlags.loadFor("u1", down, on))
        assertEquals(2, calls)
    }

    @Test fun logoPackBothAnswerOffCachesOff() = runBlocking {
        var calls = 0
        val off: suspend () -> JSONObject? = { calls++; JSONObject() }
        assertTrue(BrandLogoPackFlags.loadFor("u1", off, off))
        assertFalse(BrandLogoPackFlags.on)
        assertTrue(BrandLogoPackFlags.loadFor("u1", off, off))
        assertEquals(2, calls)
    }

    @Test fun logoPackCancellationIsNotSwallowed() = runBlocking {
        val boom: suspend () -> JSONObject? = { throw CancellationException("stop") }
        val off: suspend () -> JSONObject? = { JSONObject() }
        try {
            BrandLogoPackFlags.loadFor("u1", boom, off)
            fail("expected CancellationException")
        } catch (_: CancellationException) {
        }
        assertFalse(BrandLogoPackFlags.on)
        // Nothing cached: a later definitive answer still loads.
        assertTrue(BrandLogoPackFlags.loadFor("u1", off, off))
    }

    @Test fun motionBothSourcesFailRetries() = runBlocking {
        var calls = 0
        suspend fun down(): JSONObject? { calls++; return null }
        assertFalse(BrandMotionFlags.loadFor("u1", ::down, ::down))
        assertFalse(BrandMotionFlags.motionPack)
        assertFalse(BrandMotionFlags.loadFor("u1", ::down, ::down))
        assertEquals(4, calls)
    }

    @Test fun motionSingleFailureWithOtherOffRetries() = runBlocking {
        var calls = 0
        val down: suspend () -> JSONObject? = { calls++; null }
        val off: suspend () -> JSONObject? = { calls++; JSONObject() }
        assertFalse(BrandMotionFlags.loadFor("u1", down, off))
        assertFalse(BrandMotionFlags.fromBuild)
        assertFalse(BrandMotionFlags.loadFor("u1", down, off))
        assertEquals(4, calls)
    }

    @Test fun motionFlagOnFromOneSourceCaches() = runBlocking {
        var calls = 0
        val down: suspend () -> JSONObject? = { calls++; null }
        val on: suspend () -> JSONObject? = { calls++; JSONObject().put("brandMotionPack", true) }
        assertTrue(BrandMotionFlags.loadFor("u1", down, on))
        assertTrue(BrandMotionFlags.motionPack)
        assertTrue(BrandMotionFlags.loadFor("u1", down, on))
        assertEquals(2, calls)
    }

    @Test fun kitsSingleFailureWithOtherMissingKeysRetries() = runBlocking {
        // The exact reported lock-out: /flags fails, /me answers without kit keys.
        var calls = 0
        val down: suspend () -> JSONObject? = { calls++; null }
        val me: suspend () -> JSONObject? = { calls++; JSONObject().put("name", "n") }
        assertFalse(BrandKitFlags.loadFor("u1", down, me))
        assertFalse(BrandKitFlags.kits)
        assertFalse(BrandKitFlags.loadFor("u1", down, me))
        assertEquals(4, calls)
    }

    @Test fun kitsBothAnswerOffCachesOff() = runBlocking {
        var calls = 0
        val off: suspend () -> JSONObject? = { calls++; JSONObject() }
        assertTrue(BrandKitFlags.loadFor("u1", off, off))
        assertFalse(BrandKitFlags.kits)
        assertTrue(BrandKitFlags.loadFor("u1", off, off))
        assertEquals(2, calls)
    }

    @Test fun brandFlagsNetRethrowsCancellation() = runBlocking {
        try {
            brandFlagsNet { throw CancellationException("stop") }
            fail("expected CancellationException")
        } catch (_: CancellationException) {
        }
        assertNull(brandFlagsNet { throw java.io.IOException("down") })
        assertEquals("ok", brandFlagsNet { "ok" })
    }

    @Test fun motionUnknownOrMissingStatusIsOngoing() {
        assertTrue(isMotionOngoingStatus(null))
        assertTrue(isMotionOngoingStatus("running"))
        assertTrue(isMotionOngoingStatus("queued"))
        assertTrue(isMotionOngoingStatus("pending"))
        assertTrue(isMotionOngoingStatus("processing"))
        assertFalse(isMotionOngoingStatus("done"))
        assertFalse(isMotionOngoingStatus("completed"))
        assertFalse(isMotionOngoingStatus("ready"))
        assertFalse(isMotionOngoingStatus("failed"))
        assertFalse(isMotionOngoingStatus("error"))
        assertFalse(isMotionOngoingStatus("cancelled"))
    }
}
