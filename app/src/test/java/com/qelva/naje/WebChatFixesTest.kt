package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Findings android-AdPro-140 #12/#14/#15: type normalization + watchdog progress. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WebChatFixesTest {

    @Test fun isTextChat_treatsGeneralAsText() {
        assertTrue(isTextChat("text"))
        assertTrue(isTextChat("general"))
        assertTrue(isTextChat(""))
        assertFalse(isTextChat("image"))
        assertFalse(isTextChat("video"))
        assertFalse(isTextChat("voice"))
        assertFalse(isTextChat("ui"))
        assertFalse(isTextChat("document"))
    }

    @Test fun normalizeChatTool_neverLeaksGeneralToGenerate() {
        assertEquals("text", normalizeChatTool("general"))
        assertEquals("text", normalizeChatTool("text"))
        assertEquals("image", normalizeChatTool("image"))
        assertEquals("video", normalizeChatTool("video"))
        assertEquals("ui", normalizeChatTool("ui"))
        assertEquals("document", normalizeChatTool("document"))
    }

    @Test fun isCut_stillDetectsTruncation() {
        assertTrue(isCut("```json\n{}", "MAX_TOKENS", "text"))
        assertTrue(isCut("```\ncode", "", "text"))
        assertTrue(isCut("<html><body>", "", "ui"))
        assertFalse(isCut("<html></html>", "", "ui"))
        assertFalse(isCut("hello world", "STOP", "text"))
    }

    @Test fun brand_scrubsVendorProse() {
        assertFalse(brand("Shot on Veo 3").contains("Veo"))
        assertFalse(brand("Powered by Gemini 2.5").contains("Gemini"))
        assertEquals("Naje Video test", brand("Veo test"))
    }
}
