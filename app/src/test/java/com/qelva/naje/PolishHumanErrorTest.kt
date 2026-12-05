package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Finding [1]: humanError must never surface a raw vendor/model name to the user. */
class PolishHumanErrorTest {
    private fun noVendorLeak(s: String, what: String) {
        val banned = Regex(
            """(?<![\w/])(?:gemini|vertex|imagen|veo|openai|chatgpt|gpt-?\d|Muse|anthropic|deepseek|kimi|moonshot|nvidia|gro[kq]|xai|llama|mistral|qwen|elevenlabs|midjourney|sora)(?![\w])""",
            RegexOption.IGNORE_CASE,
        )
        assertFalse("$what leaked a vendor name: $s", banned.containsMatchIn(s))
    }

    @Test fun vendorNamesFallBackToHumanMessage_ar() {
        Lang.en = false
        val fallback = "صار شي غلط — جرّب مرة ثانية"
        listOf(
            "DeepSeek quota exceeded",
            "deepseek overloaded, try again",
            "Kimi K2 rate limit",
            "powered by Moonshot",
            "NVIDIA GPU worker failed",
            "Anthropic relay timeout",
            "Gemini 2.5 safeguard triage",
            "gemini-2.5-pro quota",
            "GPT-4o upstream error",
            "claude-sonnet-4 gateway",
            "xAI grok backend down",
            "Llama 3.3 worker crashed",
        ).forEach { msg ->
            val got = humanError(Exception(msg))
            assertEquals("humanError($msg)", fallback, got)
            noVendorLeak(got, msg)
        }
    }

    @Test fun vendorNamesFallBackToHumanMessage_en() {
        Lang.en = true
        val fallback = "Something went wrong — try again"
        try {
            listOf("DeepSeek quota exceeded", "Kimi rate limit", "NVIDIA worker failed", "Veo render fault").forEach { msg ->
                assertEquals("humanError($msg)", fallback, humanError(Exception(msg)))
            }
        } finally {
            Lang.en = false
        }
    }

    @Test fun apiErrorVendorMessageNeverReachesUser() {
        Lang.en = false
        val got = humanError(ApiError("DeepSeek overloaded", 500))
        noVendorLeak(got, "ApiError(DeepSeek)")
        val got2 = humanError(ApiError("gemini-2.5 quota exceeded", 429))
        noVendorLeak(got2, "ApiError(gemini-2.5)")
    }

    @Test fun plainMessagesStillPassThrough() {
        Lang.en = false
        assertEquals("No response from server.", humanError(Exception("No response from server.")))
        Lang.en = true
        try {
            assertEquals("No response from server.", humanError(Exception("No response from server.")))
        } finally {
            Lang.en = false
        }
    }

    @Test fun existingTechnicalFiltersStillHold() {
        Lang.en = false
        val fallback = "صار شي غلط — جرّب مرة ثانية"
        assertEquals(fallback, humanError(Exception("")))
        assertEquals(fallback, humanError(Exception("""{"error": "boom"}""")))
        assertEquals(fallback, humanError(Exception("500 Internal Server Error")))
        assertEquals(fallback, humanError(Exception("Error: something broke")))
    }

    @Test fun brandScrubsNewVendors() {
        noVendorLeak(brand("Powered by DeepSeek and Kimi"), "brand")
        noVendorLeak(brand("NVIDIA GPU worker"), "brand")
        noVendorLeak(brand("Ask Anthropic Claude or Moonshot"), "brand")
        assertTrue(brand("DeepSeek says hi").contains("Naje"))
    }
}
