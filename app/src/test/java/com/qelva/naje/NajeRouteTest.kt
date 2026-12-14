package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NajeRouteTest {
    private fun route(vararg extras: Pair<String, Any?>) = JSONObject().put("najeRoute", JSONObject()
        .put("v", 1)
        .put("turnId", "rt_9f2c1a")
        .put("intent", "chat")
        .put("confidence", 0.93)
        .put("source", "router")
        .put("handoff", false)
        .put("needsSearch", false)
        .put("thinking", JSONObject.NULL)
        .put("asksCapabilities", false)
        .put("cards", JSONArray())
        .apply { extras.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } })

    @Test fun parsesFullValidContractEvent() {
        val parsed = NajeRoute.parse(route(
            "intent" to "build_intent",
            "asksCapabilities" to true,
            "thinking" to "medium",
            "safety" to JSONObject().put("flags", JSONArray().put("asks_internal_info").put("bogus_flag")).put("block", false),
            "cards" to JSONArray().put(
                JSONObject().put("id", "card_rt_1").put("type", "naje_build").put("prefill", "  بدي موقع لمطعم  ")
            ),
        ))
        assertNotNull(parsed)
        assertEquals(1, parsed!!.v)
        assertEquals("rt_9f2c1a", parsed.turnId)
        assertEquals("build_intent", parsed.intent)
        assertEquals(0.93, parsed.confidence, 0.0001)
        assertEquals("router", parsed.source)
        assertFalse(parsed.handoff)
        assertTrue(parsed.asksCapabilities)
        assertEquals("medium", parsed.thinking)
        assertEquals(listOf("asks_internal_info"), parsed.safety?.flags)
        assertEquals(1, parsed.cards.size)
        assertEquals("card_rt_1", parsed.cards[0].id)
        assertEquals("naje_build", parsed.cards[0].type)
        assertEquals("بدي موقع لمطعم", parsed.cards[0].prefill)
    }

    @Test fun dropsInvalidCardTypesBeforeApplyingTwoCardLimit() {
        val parsed = NajeRoute.parse(route("cards" to JSONArray()
            .put(JSONObject().put("id", "c1").put("type", "naje_build").put("prefill", "  build a site  "))
            .put(JSONObject().put("id", "c2").put("type", "unrecognized").put("prefill", "ignored"))
            .put(JSONObject().put("id", "c3").put("type", "naje_brand").put("prefill", "logo for cafe"))
            .put(JSONObject().put("id", "c4").put("type", "naje_video").put("prefill", "third dropped"))))
        assertNotNull(parsed)
        assertEquals(2, parsed!!.cards.size)
        assertEquals("naje_build", parsed.cards[0].type)
        assertEquals("build a site", parsed.cards[0].prefill)
        assertEquals("naje_brand", parsed.cards[1].type)
        assertEquals("logo for cafe", parsed.cards[1].prefill)
    }

    @Test fun rejectsMissingRouteWrongVersionAndMalformedTopLevelValues() {
        assertNull(NajeRoute.parse(JSONObject()))
        assertNull(NajeRoute.parse(JSONObject().put("najeRoute", JSONObject().put("v", 2).put("intent", "chat").put("handoff", false))))
        assertNull(NajeRoute.parse(JSONObject().put("najeRoute", JSONObject().put("v", 1.5).put("intent", "chat").put("handoff", false))))
        assertNull(NajeRoute.parse(JSONObject().put("najeRoute", JSONObject().put("v", "1").put("intent", "chat").put("handoff", false))))
        assertNull(NajeRoute.parse(JSONObject().put("najeRoute", "not an object")))
        assertNull(NajeRoute.parse(route("intent" to "unknown_intent")))
        assertNull(NajeRoute.parse(route("handoff" to "yes")))
        assertNull(NajeRoute.parse(route("confidence" to 1.5)))
        assertNull(NajeRoute.parse(route("confidence" to "high")))
    }

    @Test fun trimsPrefillCapsAtFiveHundredCharsAndStripsControlChars() {
        val text = "  \u0000\u0007" + "x".repeat(600) + "  "
        val cards = JSONArray()
            .put(JSONObject().put("id", "c1").put("type", "naje_build").put("prefill", text))
            .put(JSONObject().put("id", "c2").put("type", "naje_brand").put("prefill", "ok"))
            .put(JSONObject().put("id", "c3").put("type", "naje_video").put("prefill", "extra"))
        val parsed = NajeRoute.parse(route("cards" to cards))!!
        assertEquals(2, parsed.cards.size)
        assertEquals(500, parsed.cards[0].prefill.length)
        assertFalse(parsed.cards[0].prefill.contains('\u0000'))
    }

    @Test fun dropsSubObjectOnUnknownEnumsWithoutRejectingWholeRoute() {
        // Unknown image tier, quality, aspect ratio, or forbidden mask_edit action drops only image.
        for (badImg in listOf(
            JSONObject().put("action", "generate").put("tier", "unknown").put("quality", "1K").put("aspectRatio", "1:1").put("transparent", false).put("count", 1),
            JSONObject().put("action", "mask_edit").put("tier", "ultra").put("quality", "2K").put("aspectRatio", "1:1").put("transparent", false).put("count", 1),
            JSONObject().put("action", "generate").put("tier", "pro").put("quality", "16K").put("aspectRatio", "1:1").put("transparent", false).put("count", 1),
            JSONObject().put("action", "generate").put("tier", "pro").put("quality", "2K").put("aspectRatio", "99:99").put("transparent", false).put("count", 1),
            JSONObject().put("action", "generate").put("tier", "pro").put("quality", "2K").put("aspectRatio", "1:1").put("transparent", false).put("count", 9),
        )) {
            val parsed = NajeRoute.parse(route("intent" to "image", "handoff" to true, "image" to badImg))
            assertNotNull(parsed)
            assertNull(parsed!!.image)
        }

        // Bad video duration (> 40) or bad aspect ratio drops only video.
        val badVideo = NajeRoute.parse(route("intent" to "video", "handoff" to true,
            "video" to JSONObject().put("tier", "pro").put("durationSec", 60).put("resolution", "1080p").put("aspectRatio", "16:9")))
        assertNotNull(badVideo)
        assertNull(badVideo!!.video)

        // Unknown voice id or delivery style drops only voice.
        val badVoice = NajeRoute.parse(route("intent" to "voice", "handoff" to true,
            "voice" to JSONObject().put("tier", "core").put("voice", "NotAVoice").put("mode", "single").put("dialect", "auto").put("deliveryStyle", "default").put("text", "hi")))
        assertNotNull(badVoice)
        assertNull(badVoice!!.voice)

        // Unknown file format or invalid slides drops only file.
        val badFile = NajeRoute.parse(route("intent" to "file", "handoff" to true,
            "file" to JSONObject().put("format", "exe").put("slides", JSONObject.NULL)))
        assertNotNull(badFile)
        assertNull(badFile!!.file)
    }

    @Test fun malformedHostileInputNeverThrows() {
        val hostile = listOf(
            JSONObject().put("najeRoute", JSONObject.NULL),
            JSONObject().put("najeRoute", JSONArray()),
            JSONObject().put("najeRoute", JSONObject().put("v", "x")),
            JSONObject().put("najeRoute", JSONObject().put("v", 1).put("intent", 42).put("handoff", true)),
            JSONObject().put("najeRoute", JSONObject().put("v", 1).put("intent", "chat").put("handoff", false).put("cards", "oops").put("image", "oops").put("video", 123)),
        )
        hostile.forEach { ev ->
            // Must never throw.
            NajeRoute.parse(ev)
        }
        assertNull(NajeRoute.parse(hostile[0]))
        assertNull(NajeRoute.parse(hostile[1]))
        assertNull(NajeRoute.parse(hostile[2]))
        assertNull(NajeRoute.parse(hostile[3]))
        assertNotNull(NajeRoute.parse(hostile[4]))
    }

    @Test fun studioPrefillConsumesOnceAndTracksPendingEvenWhenBlank() {
        StudioPrefill.offer("brand", "")
        assertTrue(StudioPrefill.isPending("brand"))
        assertFalse(StudioPrefill.isPending("build"))
        assertEquals("", StudioPrefill.consume("brand"))
        assertFalse(StudioPrefill.isPending("brand"))
        assertNull(StudioPrefill.consume("brand"))

        StudioPrefill.offer("build", "  " + "a".repeat(600))
        val consumed = StudioPrefill.consume("build")
        assertNotNull(consumed)
        assertEquals(500, consumed!!.length)
        assertNull(StudioPrefill.consume("build"))
    }
}
