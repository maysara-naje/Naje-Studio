package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-JVM checks for the CV export hardening (no Android framework needed). */
class CvExportSafetyTest {

    @Test
    fun fileBaseStripsTraversalAndControls() {
        assertEquals("CV", sanitizeExportFileBase(null))
        assertEquals("CV", sanitizeExportFileBase("   "))
        val evil = sanitizeExportFileBase("../../etc/passwd\u0000\u000B")
        assertFalse(evil.contains("/"))
        assertFalse(evil.contains(".."))
        assertFalse(evil.contains("\u0000"))
        assertEquals("_", sanitizeExportFileBase(".."))
        assertTrue(sanitizeExportFileBase("سيرة محمد").length <= 80)
        assertEquals("A_B", sanitizeExportFileBase("A/B"))
    }

    @Test
    fun viewerCssNeverLocksHeightOrClipsOverflow() {
        val wrapped = wrapCvHtmlForA4Viewer("<article>hello</article>", 0.5f, true)
        assertFalse(wrapped.contains("overflow: hidden", ignoreCase = true))
        assertFalse(wrapped.contains("overflow:hidden", ignoreCase = true))
        assertTrue(wrapped.contains("min-height"))
        assertTrue(wrapped.contains("dir=\"rtl\"") || wrapped.contains("direction: rtl"))
    }
}
