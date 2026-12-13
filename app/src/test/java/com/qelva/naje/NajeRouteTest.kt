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
    private fun route(vararg extras: Pair<String, Any>) = JSONObject().put("najeRoute", JSONObject()
        .put("v", 1).put("turnId", "turn-1").put("intent", "image").put("confidence", .9)
        .put("source", "router").put("handoff", true).put("needsSearch", false)
        .put("asksCapabilities", false).apply { extras.forEach { put(it.first, it.second) } })

    @Test fun acceptsVersionOneAndDropsInvalidCardTypes() {
        val parsed = NajeRoute.parse(route("cards" to JSONArray()
            .put(JSONObject().put("type", "naje_build").put("prefill", "  build a site  "))
            .put(JSONObject().put("type", "unrecognized").put("prefill", "ignored"))
            .put(JSONObject().put("type", "naje_brand"))))
        assertNotNull(parsed)
        assertEquals(2, parsed!!.cards.size)
        assertEquals("build a site", parsed.cards[0].prefill)
    }

    @Test fun rejectsMissingRouteWrongVersionAndMalformedValues() {
        assertNull(NajeRoute.parse(JSONObject()))
        assertNull(NajeRoute.parse(JSONObject().put("najeRoute", JSONObject().put("v", 2))))
        assertNull(NajeRoute.parse(JSONObject().put("najeRoute", "not an object")))
    }

    @Test fun limitsCardsAndTrimsPrefillToFiveHundredChars() {
        val text = "  " + "x".repeat(600) + "  "
        val cards = JSONArray().put(JSONObject().put("type", "naje_build").put("prefill", text))
            .put(JSONObject().put("type", "naje_brand")).put(JSONObject().put("type", "naje_video"))
        val parsed = NajeRoute.parse(route("cards" to cards))!!
        assertEquals(2, parsed.cards.size)
        assertEquals(500, parsed.cards.first().prefill.length)
    }

    @Test fun dropsUnknownImageEnumWithoutRejectingRoute() {
        val parsed = NajeRoute.parse(route("image" to JSONObject()
            .put("tier", "unknown").put("quality", "standard").put("aspectRatio", "1:1")))
        assertNotNull(parsed)
        assertNull(parsed!!.image)
    }

    @Test fun malformedHostileInputNeverEscapesParser() {
        listOf(JSONObject().put("najeRoute", null), JSONObject().put("najeRoute", JSONArray()), JSONObject().put("najeRoute", JSONObject().put("v", "x")))
            .forEach { assertNull(NajeRoute.parse(it)) }
    }

    @Test fun mapsImageTiersAndClampsLiteQuality() {
        val current = GenSettings()
        for ((tier, expected) in listOf("lite" to "lite", "default" to "default", "nova" to "nova", "ultra" to "ultra")) {
            val r = NajeRoute.parse(route("image" to JSONObject().put("tier", tier).put("quality", "standard").put("aspectRatio", "1:1")))!!
            assertEquals(expected, r.toGenerateRequest(current)!!.body.getString("model"))
        }
        val lite = NajeRoute.parse(route("image" to JSONObject().put("tier", "lite").put("quality", "4k").put("size", "8k").put("aspectRatio", "1:1")))!!
        val request = lite.toGenerateRequest(current)!!
        assertEquals("/api/generate", request.endpoint)
        assertEquals("standard", request.body.getJSONObject("config").getString("quality"))
    }

    @Test fun mapsImageFourKAndUltraActions() {
        val current = GenSettings()
        val image = NajeRoute.parse(route("image" to JSONObject().put("tier", "nova").put("quality", "4k").put("size", "4k").put("aspectRatio", "16:9")))!!
            .toGenerateRequest(current)!!
        assertEquals("ultra", image.body.getJSONObject("config").getString("quality"))
        val transparent = NajeRoute.parse(route("image" to JSONObject().put("tier", "default").put("quality", "standard")
            .put("aspectRatio", "1:1").put("transparent", true)))!!.toGenerateRequest(current)!!
        assertEquals("/api/image/ultra", transparent.endpoint)
        assertEquals("transparent", transparent.body.getString("action"))
        assertTrue(transparent.body.has("images"))
        assertTrue(transparent.body.has("thinking"))
        val eightK = NajeRoute.parse(route("image" to JSONObject().put("tier", "default").put("quality", "standard")
            .put("size", "8K").put("aspectRatio", "1:1")))!!.toGenerateRequest(current)!!
        assertEquals("/api/image/ultra", eightK.endpoint)
        assertEquals("generate", eightK.body.getString("action"))
        assertEquals("8K", eightK.body.getString("size"))
    }

    @Test fun mapsVideoVoiceAndDocumentParameters() {
        val current = GenSettings()
        val video = NajeRoute.parse(route("intent" to "video", "video" to JSONObject().put("tier", "veo-pro").put("duration", 20)
            .put("resolution", "1080p").put("aspectRatio", "16:9")))!!.toGenerateRequest(current)!!
        assertEquals("veo-pro", video.body.getString("model"))
        assertEquals(20, video.body.getInt("duration"))
        val voice = NajeRoute.parse(route("intent" to "voice", "voice" to JSONObject().put("voiceTier", "core").put("selectedVoice", "Kore")
            .put("voiceMode", "single").put("voiceDialect", "ar").put("deliveryStyle", "natural")))!!.toGenerateRequest(current)!!
        assertEquals("Kore", voice.body.getString("selectedVoice"))
        assertEquals("natural", voice.body.getString("deliveryStyle"))
        val file = NajeRoute.parse(route("intent" to "file", "file" to JSONObject().put("docType", "pdf_slides")))!!.toGenerateRequest(current)!!
        assertEquals("pdf_slides", file.body.getString("docType"))
    }

    @Test fun routeCardsSurviveSaveRestoreAndLegacyJsonIsEmpty() {
        val cards = listOf(NajeRouteCard("naje_build", "Build this"), NajeRouteCard("naje_brand", "Brand this"))
        assertEquals(cards, routeCardsFromJson(routeCardsToJson(cards)))
        assertTrue(routeCardsFromJson(null).isEmpty())
        assertFalse(routeCardsFromJson(JSONArray().put(JSONObject().put("type", "unknown"))).isNotEmpty())
    }
}
