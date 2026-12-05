package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Regression tests for the dec3 BrandStudio billing/safety fixes (PROMPT findings 1-3). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BrandStudioFixTest {

    @Test fun safeError_blankFallsBackToGeneric() {
        Lang.en = false
        val ar = safeBrandError(null)
        assertTrue(ar.isNotBlank())
        assertFalse(ar.equals("null", ignoreCase = true))
        assertEquals(safeBrandError(""), safeBrandError(null))
        assertEquals(safeBrandError("null"), safeBrandError(null))
    }

    @Test fun safeError_vendorNamesNeverSurface() {
        Lang.en = true
        val scrubbed = safeBrandError("gemini-2.5 API error 500: quota exceeded")
        assertFalse(scrubbed.contains("gemini", ignoreCase = true))
        assertFalse(scrubbed.contains("500"))
        val nvidia = safeBrandError("upstream NVIDIA NIM exception: traceback failed")
        assertFalse(nvidia.contains("nvidia", ignoreCase = true))
        assertFalse(nvidia.contains("traceback", ignoreCase = true))
        val http = safeBrandError("request failed http 503")
        assertFalse(http.contains("http", ignoreCase = true))
        val generic = "The design stopped due to a temporary issue. Please try again."
        assertEquals(generic, scrubbed)
        assertEquals(generic, nvidia)
        assertEquals(generic, http)
    }

    @Test fun safeError_plainServerTextPassesThrough() {
        Lang.en = false
        val msg = "تعذّر حفظ التصميم، حاول مرة ثانية"
        assertEquals(msg, safeBrandError(msg))
        Lang.en = true
        val en = "Design is still rendering, check back soon"
        assertEquals(en, safeBrandError(en))
    }

    @Test fun estimate_missingBaselineAlwaysReshows() {
        // No old baseline (NaN): must never start silently at the new price.
        assertTrue(brandShouldReshowEstimate(Double.NaN, 10.0))
        assertFalse(brandShouldReshowEstimate(10.0, Double.NaN))
        assertFalse(brandShouldReshowEstimate(Double.NaN, Double.NaN))
    }

    @Test fun estimate_onlyRealIncreaseReshows() {
        assertFalse(brandShouldReshowEstimate(10.0, 10.0))
        assertFalse(brandShouldReshowEstimate(10.0, 10.005))
        assertFalse(brandShouldReshowEstimate(10.0, 9.0))
        assertTrue(brandShouldReshowEstimate(10.0, 10.02))
        assertTrue(brandShouldReshowEstimate(10.0, 12.5))
    }

    @Test fun pendingMerge_neverDropsEitherSide() {
        assertEquals("note", brandMergePending("", "note"))
        assertEquals("typed", brandMergePending("typed", "  "))
        assertEquals("typed\nnote", brandMergePending("typed", "note"))
        assertEquals("typed\nnote", brandMergePending("typed\n", "note"))
    }

    @Test fun idemKeys_uniquePerIntent() {
        val a = newBrandIdemKey("confirm-b1")
        val b = newBrandIdemKey("confirm-b1")
        assertTrue(a.startsWith("brand-confirm-b1-"))
        assertTrue(b.startsWith("brand-confirm-b1-"))
        assertNotEquals(a, b)
    }
}
