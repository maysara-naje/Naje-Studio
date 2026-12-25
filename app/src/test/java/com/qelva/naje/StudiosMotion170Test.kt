package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Findings dec3-fix/android-Studios-170: pure-logic guards for the Studios/Motion fixes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StudiosMotion170Test {

    private fun resetTier() {
        UserTier.rank = 0
        UserTier.known = false
        UserFlags.admin = false
        BrandAccess.specialist = emptyList()
        PayGate.show = false
        Lang.en = false
    }

    // [7] studioLocked honours specialist plans and admin, not just rank.
    @Test fun studioLocked_designPlanUnlocksAd() {
        resetTier()
        try {
            assertTrue(studioLocked("ad"))
            BrandAccess.specialist = listOf("design_pro")
            assertFalse(studioLocked("ad"))
            BrandAccess.specialist = listOf("dev")
            assertTrue(studioLocked("ad"))
            UserTier.rank = 3
            assertFalse(studioLocked("ad"))
        } finally {
            resetTier()
        }
    }

    // The assistant is one-per-plan incl. Naje Free (rank 0): send must never
    // bounce a Free user with balance to the plans screen; the server balance
    // gate is the only gate. Regression: "bot" was pinned to Ultra (4).
    @Test fun studioLocked_assistantOpenOnFree() {
        resetTier()
        try {
            assertEquals(0, UserTier.rank)
            assertFalse(studioLocked("bot"))
            UserTier.rank = 1
            assertFalse(studioLocked("bot"))
        } finally {
            resetTier()
        }
    }

    @Test fun studioLocked_adminAndFreeStudios() {
        resetTier()
        try {
            UserFlags.admin = true
            assertFalse(studioLocked("ad"))
            UserFlags.admin = false
            assertFalse(studioLocked("store"))
            assertFalse(studioLocked(""))
            assertTrue(studioLocked("brand"))
            UserTier.rank = 4
            assertFalse(studioLocked("brand"))
        } finally {
            resetTier()
        }
    }

    // [8] genErrorText: 402 opens PayGate, refunds get the returned-points line, vendor names scrubbed.
    @Test fun genErrorText_402opensPayGate() {
        resetTier()
        try {
            val t = genErrorText(ApiError("insufficient", 402))
            assertTrue(PayGate.show)
            assertTrue(t.isNotBlank())
        } finally {
            resetTier()
        }
    }

    @Test fun genErrorText_refundLine() {
        resetTier()
        try {
            assertEquals("التوليد فشل — رجّعنا نقاطك.", genErrorText(ApiError("job failed, refund issued", refunded = true)))
            assertEquals("التوليد فشل — رجّعنا نقاطك.", genErrorText(ApiError("رجّعنا نقاطك للمحفظة")))
            assertFalse(PayGate.show)
        } finally {
            resetTier()
        }
    }

    @Test fun genErrorText_scrubsVendorsAndCodes() {
        resetTier()
        try {
            val v = genErrorText(ApiError("Vertex AI quota exceeded for imagen"))
            assertFalse(v.contains("Vertex", ignoreCase = true))
            assertFalse(v.contains("imagen", ignoreCase = true))
            val n = genErrorText(ApiError("nvidia triton timeout"))
            assertFalse(n.contains("nvidia", ignoreCase = true))
            val k = genErrorText(ApiError("Kimi K2 thinking failed"))
            assertFalse(k.contains("Kimi", ignoreCase = true))
            val d = genErrorText(ApiError("DeepSeek reasoner overloaded"))
            assertFalse(d.contains("DeepSeek", ignoreCase = true))
            assertEquals("صار شي غلط — جرّب مرة ثانية", genErrorText(ApiError("HTTP 500")))
        } finally {
            resetTier()
        }
    }

    // [5] idempotency keys are fresh per attempt.
    @Test fun idempotencyKeysUnique() {
        val a = newIdempotencyKey()
        val b = newIdempotencyKey()
        assertTrue(a.isNotBlank())
        assertNotEquals(a, b)
    }

    // [3] memory quota guard.
    @Test fun memoryFileAllowed_capsAt5MB() {
        assertTrue(memoryFileAllowed(100L, 0L))
        assertTrue(memoryFileAllowed(PROJECT_MEMORY_CAP_BYTES, 0L))
        assertFalse(memoryFileAllowed(PROJECT_MEMORY_CAP_BYTES + 1, 0L))
        assertFalse(memoryFileAllowed(100L, PROJECT_MEMORY_CAP_BYTES))
        assertTrue(memoryFileAllowed(100L, PROJECT_MEMORY_CAP_BYTES - 100L))
        assertFalse(memoryFileAllowed(101L, PROJECT_MEMORY_CAP_BYTES - 100L))
        assertFalse(memoryFileAllowed(-1L, 0L))
        assertFalse(memoryFileAllowed(0L, 0L))
    }

    // [6] share MIME never emits image/jpg.
    @Test fun shareMime_knownTypes() {
        assertEquals("video/mp4", shareMimeForExt("mp4"))
        assertEquals("image/png", shareMimeForExt("png"))
        assertEquals("image/jpeg", shareMimeForExt("jpg"))
        assertEquals("image/jpeg", shareMimeForExt("JPEG"))
        assertEquals("image/jpeg", shareMimeForExt("webp"))
        assertEquals("image/jpeg", shareMimeForExt(""))
    }

    // [9] project memory paths encode the id.
    @Test fun memoryPaths_encodePid() {
        val p = projectMemoryPath("a/b c")
        assertTrue(p.startsWith("/api/projects/"))
        assertTrue(p.endsWith("/memory"))
        assertTrue(p.contains("%2F"))
        assertFalse(p.contains("/b"))
        val item = projectMemoryItemPath("a/b", "x/y")
        assertEquals("/api/projects/a%2Fb/memory/x%2Fy", item)
    }

    // [10] segment index never coerces into an empty range.
    @Test fun clampSegmentIndex_emptyCount() {
        assertEquals(1, clampSegmentIndex(2, 0))
        assertEquals(1, clampSegmentIndex(5, -3))
        assertEquals(1, clampSegmentIndex(0, 5))
        assertEquals(5, clampSegmentIndex(7, 5))
        assertEquals(3, clampSegmentIndex(3, 5))
    }

    // [11] aspect ratios are sanitised before aspectRatio().
    @Test fun safeAspectRatio_rejectsBadValues() {
        assertEquals(1f, safeAspectRatio(0f))
        assertEquals(1f, safeAspectRatio(-2f))
        assertEquals(1f, safeAspectRatio(Float.NaN))
        assertEquals(1f, safeAspectRatio(Float.POSITIVE_INFINITY))
        assertEquals(16f / 9f, safeAspectRatio(16f / 9f))
    }

    // [14] keyframe sampler still interpolates after the refactor.
    @Test fun keyframes_midpoint() {
        assertEquals(0f, sampleLivingKeyframes(0f, floatArrayOf(0f, 10f)))
        assertEquals(10f, sampleLivingKeyframes(1f, floatArrayOf(0f, 10f)))
        assertEquals(5f, sampleLivingKeyframes(0.5f, floatArrayOf(0f, 10f)), 0.001f)
        assertEquals(7f, sampleLivingKeyframes(0f, floatArrayOf(7f)))
    }
}
