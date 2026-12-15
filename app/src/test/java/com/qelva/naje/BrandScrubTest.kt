package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Test

/** brand() is the last barrier before provider names reach the user: no provider may leak. */
class BrandScrubTest {
    @Test fun scrubsNewProviders() {
        assertEquals("Naje", brand("NVIDIA"))
        assertEquals("Powered by Naje", brand("Powered by NVIDIA NIM"))
        assertEquals("Naje error", brand("NIM error"))
        assertEquals("Naje", brand("Nemotron"))
        assertEquals("Naje R1 is down", brand("DeepSeek R1 is down"))
        assertEquals("Naje had an error", brand("Grok had an error"))
        assertEquals("Try Naje again", brand("Try Qwen again"))
        assertEquals("Naje 3 is busy", brand("Llama 3 is busy"))
        assertEquals("Naje is down", brand("Meta AI is down"))
        assertEquals("from Naje", brand("from Meta"))
        assertEquals("Naje is slow", brand("Mistral is slow"))
        assertEquals("Naje failed", brand("Kimi failed"))
    }

    @Test fun keepsExistingCoverage() {
        assertEquals("Naje is busy", brand("Gemini 2.5 is busy"))
        assertEquals("Naje Video failed", brand("Veo failed"))
        assertEquals("Naje", brand("OpenAI"))
        assertEquals("Naje", brand("GPT"))
        assertEquals("Naje", brand("GPT-4"))
        assertEquals("Naje", brand("xAI"))
        assertEquals("Naje", brand("Claude"))
        assertEquals("ناجي", brand("جيميني"))
    }

    @Test fun leavesModelIdsIntact() {
        assertEquals("veo-3.1", brand("veo-3.1"))
        assertEquals("gemini-2.5-flash failed", brand("gemini-2.5-flash failed"))
    }

    @Test fun doesNotTouchOrdinaryWords() {
        assertEquals("", brand(""))
        assertEquals("metadata", brand("metadata"))
        assertEquals("Hello world", brand("Hello world"))
    }

    @Test fun isStableWhenAppliedTwice() {
        val once = brand("Veo failed")
        assertEquals(once, brand(once))
        val nim = brand("NVIDIA NIM is down")
        assertEquals(nim, brand(nim))
    }
}
