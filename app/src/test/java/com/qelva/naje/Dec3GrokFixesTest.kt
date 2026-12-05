package com.qelva.naje

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression tests for the dec3-grok-fixes batch (AiStudio / Chat-2 / Bot):
 * provider-name scrubbing, capability-error privacy, cursor-aware dialogue,
 * infographic draft composition, deck JSON hardening, receipt flags, preset labels.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Dec3GrokFixesTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    // ── [3] provider-name sanitizer ──────────────────────────────────────────
    @Test
    fun sanitizerCoversNamedProvidersAndModelForms() {
        val prev = Lang.en
        Lang.en = true
        try {
            val cases = mapOf(
                "Powered by Vertex AI today" to "vertex",
                "vertex_ai endpoint" to "vertex_ai",
                "served on NVIDIA GPUs" to "nvidia",
                "served via nvidia/llama-3.1-nemotron" to "nemotron",
                "NIM microservice ready" to "nim",
                "kimi-k2 answered" to "kimi",
                "Kimi is fast" to "kimi",
                "DeepSeek R1 reasoned" to "deepseek",
                "deepseek-chat failed" to "deepseek-chat",
                "Nemotron 70B here" to "nemotron",
                "reply from gemini here" to "gemini",
                "Grok did it" to "grok",
                "gpt-4o result" to "gpt-4o",
                "Claude Sonnet wrote this" to "claude",
                "veo clip rendered" to "veo",
                "imagen picture done" to "imagen",
                "asked openai first" to "openai",
                "anthropic policy note" to "anthropic",
                "via Google ADK agent" to "google",
            )
            for ((input, banned) in cases) {
                val out = sanitizeReasoningText(input)
                assertFalse("leaks '$banned': '$input' -> '$out'", out.contains(banned, ignoreCase = true))
            }
            // Hyphenated and snake IDs are scrubbed whole — no dangling suffix.
            assertEquals("Naje AI output", sanitizeReasoningText("gemini-pro output"))
            assertEquals("Naje AI variant", sanitizeReasoningText("gemini_pro variant"))
            // Ordinary copy passes through untouched.
            assertEquals("hello world, all good", sanitizeReasoningText("hello world, all good"))
            assertEquals("", sanitizeReasoningText("   "))
        } finally {
            Lang.en = prev
        }
    }

    @Test
    fun sanitizerUsesArabicReplacementWhenArabic() {
        val prev = Lang.en
        Lang.en = false
        try {
            val out = sanitizeReasoningText("Vertex AI")
            assertFalse(out.contains("vertex", ignoreCase = true))
            assertTrue(out.contains("نظام ناجي الذكي"))
        } finally {
            Lang.en = prev
        }
    }

    // ── [8] capability errors never show the raw server text ─────────────────
    @Test
    fun capabilityErrorHidesRawTextAndKeepsSupportCode() {
        val prev = Lang.en
        Lang.en = true
        try {
            val raw = "Error: capability_unknown — skill_revoked while executing Gemini vertex task /tmp/x (code 500)"
            val payload = formatNajeErrorJson(ctx, raw)
            val o = JSONObject(payload.removePrefix("__NAJE_ERROR_JSON__:"))
            val explanation = o.optString("explanation")
            assertEquals("The tool could not run because of its current access or resource limits.", explanation)
            assertFalse(explanation.contains("gemini", ignoreCase = true))
            assertFalse(explanation.contains("capability_unknown", ignoreCase = true))
            assertEquals("capability_unknown", o.optString("supportCode"))
            // The raw text survives only in the admin-only channel.
            assertTrue(o.optString("errorStr").contains("Gemini"))
        } finally {
            Lang.en = prev
        }
    }

    // ── [11] cursor-aware dialogue insertion ─────────────────────────────────
    @Test
    fun nextSpeakerInsertedAtCursorFromTextBeforeIt() {
        val s1 = "Omar"
        val s2 = "Sara"
        // Cursor right after Sara's line: next speaker is Omar, inserted at the cursor.
        val input = "Omar: a\nSara: b\nTAIL"
        val at = input.indexOf("Sara: b") + "Sara: b".length
        val (nt, nc) = insertNextSpeakerLineAt(input, at, s1, s2)
        assertEquals("Omar: a\nSara: b\nOmar: \nTAIL", nt)
        assertEquals(at + "\nOmar: ".length, nc)
        // Empty box starts with the first speaker.
        val (empty, emptyCur) = insertNextSpeakerLineAt("", 0, s1, s2)
        assertEquals("Omar: ", empty)
        assertEquals("Omar: ".length, emptyCur)
        // Out-of-range cursor clamps to the end.
        val (clamped, _) = insertNextSpeakerLineAt("Omar: a", 9999, s1, s2)
        assertEquals("Omar: a\nSara: ", clamped)
    }

    @Test
    fun sameSpeakerRepeatsLastSpeakerAtCursor() {
        val (nt, nc) = insertSameSpeakerLineAt("Omar: a\nSara: b", 15, "Omar", "Sara")
        assertEquals("Omar: a\nSara: b\nSara: ", nt)
        assertEquals("Omar: a\nSara: b".length + "\nSara: ".length, nc)
    }

    @Test
    fun insertionReplacesSelectionRange() {
        val (nt, nc) = insertSpeakerLineAt("abCD", 1, 3, "Omar", "Sara", sameSpeaker = false)
        assertEquals("a\nOmar: D", nt)
        assertEquals("a\nOmar: ".length, nc)
    }

    @Test
    fun lastSpeakerNullWhenNoSpeakerYet() {
        assertEquals(null, getLastDialogueSpeaker("just some text", "Omar", "Sara"))
        assertEquals("Sara", getLastDialogueSpeaker("Omar: a\nSara: b", "Omar", "Sara"))
    }

    // ── [13] infographic draft composition ───────────────────────────────────
    @Test
    fun templatePromptNeverDiscardsUserData() {
        assertEquals("tpl prompt", combineTemplatePrompt("", "tpl prompt"))
        assertEquals("tpl prompt", combineTemplatePrompt("   ", "tpl prompt"))
        assertEquals("my data", combineTemplatePrompt("my data", "  "))
        assertEquals("my data\n\ntpl prompt", combineTemplatePrompt("my data", "tpl prompt"))
    }

    @Test
    fun infographicTemplateIdsStableAndUnique() {
        val ids = INFOGRAPHIC_TEMPLATES.map { it.id }
        assertTrue(ids.isNotEmpty())
        assertTrue(ids.all { it.isNotBlank() })
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(INFOGRAPHIC_TEMPLATES.all { it.samplePrompt.isNotBlank() })
    }

    // ── [14] deck JSON hardening ─────────────────────────────────────────────
    @Test
    fun jsonStrRejectsNullArraysObjectsAndNumbers() {
        val o = JSONObject("""{"n":null,"a":["x"],"o":{"k":1},"i":5,"s":"  hi  "}""")
        assertEquals("", o.jsonStr("n"))
        assertEquals("", o.jsonStr("a"))
        assertEquals("", o.jsonStr("o"))
        assertEquals("", o.jsonStr("i"))
        assertEquals("hi", o.jsonStr("s"))
        assertEquals("", o.jsonStr("missing"))
        val arr = JSONArray("""["x",null,5,{"k":1},"  y "]""")
        assertEquals("x", arr.jsonStrAt(0))
        assertEquals("", arr.jsonStrAt(1))
        assertEquals("", arr.jsonStrAt(2))
        assertEquals("", arr.jsonStrAt(3))
        assertEquals("y", arr.jsonStrAt(4))
        assertEquals("", arr.jsonStrAt(99))
        assertEquals("", arr.jsonStrAt(-1))
    }

    // ── [4] receipt reconciliation flag ──────────────────────────────────────
    @Test
    fun receiptReconciledOnlyOnExplicitServerFlag() {
        val base = JSONObject().put("receiptId", "r1").put("grandTotal", 1.5)
        assertFalse(UiBillingReceipt.fromJson(base)!!.reconciled)
        assertFalse(UiBillingReceipt.fromJson(JSONObject(base.toString()))!!.reconciled)
        assertTrue(UiBillingReceipt.fromJson(JSONObject(base.toString()).put("reconciled", true))!!.reconciled)
        assertTrue(
            UiBillingReceipt.fromJson(JSONObject(base.toString()).put("ledgerCommitted", true))!!.reconciled,
        )
        assertTrue(
            UiBillingReceipt.fromJson(
                JSONObject(base.toString()).put("ledger", JSONObject().put("reconciled", true)),
            )!!.reconciled,
        )
        // Defaults stay sane when the server omits fields.
        val parsed = UiBillingReceipt.fromJson(JSONObject().put("grandTotal", 2.0))!!
        assertEquals("rcpt-ui", parsed.receiptId)
        assertEquals(2.0, parsed.grandTotal, 0.0)
    }

    // ── [9][10] preset labels match the aspect actually sent ─────────────────
    @Test
    fun everyPresetLabelMatchesItsMappedAspect() {
        val ratioInLabel = Regex("""\((\d+:\d+)\)""")
        fun check(pairs: List<Pair<String, String>>, ratios: Map<String, String>) {
            assertTrue(pairs.isNotEmpty())
            for ((id, label) in pairs) {
                val advertised = ratioInLabel.find(label)?.groupValues?.get(1)
                assertTrue("preset $id label has no ratio: $label", advertised != null)
                assertEquals("preset $id label/ratio mismatch: $label", advertised, ratios[id])
                // The client cannot produce these aspects (IMAGE_ASPECT_IDS lacks them).
                assertFalse("preset $id advertises unproducible 3:1", advertised == "3:1")
                assertFalse("preset $id advertises unproducible 4:1", advertised == "4:1")
                assertTrue("preset $id ratio not offerable: $advertised", advertised in IMAGE_ASPECT_IDS)
            }
        }
        check(IMAGE_PANEL_PRESETS, IMAGE_PRESET_TO_ASPECT)
        check(WEB_IMAGE_PRESETS, WEB_PRESET_RATIO)
    }
}
