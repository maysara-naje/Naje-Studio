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
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NajeRouteMappingTest {
    private fun ev(intent: String, handoff: Boolean = true, vararg extras: Pair<String, Any?>) =
        JSONObject().put("najeRoute", JSONObject()
            .put("v", 1)
            .put("turnId", "rt_map")
            .put("intent", intent)
            .put("confidence", 0.95)
            .put("source", "router")
            .put("handoff", handoff)
            .put("needsSearch", false)
            .put("asksCapabilities", false)
            .put("cards", JSONArray())
            .apply { extras.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } })

    private fun img(
        action: String = "generate",
        tier: String = "standard",
        quality: String = "1K",
        aspectRatio: String = "1:1",
        transparent: Boolean = false,
        count: Int = 1,
    ) = JSONObject()
        .put("action", action)
        .put("tier", tier)
        .put("quality", quality)
        .put("aspectRatio", aspectRatio)
        .put("transparent", transparent)
        .put("count", count)

    @Test fun handoffFalseReturnsNullGenerateRequest() {
        val r = NajeRoute.parse(ev("image", handoff = false, "image" to img()))!!
        assertNull(r.toGenerateRequest(GenSettings(), "cat"))
    }

    @Test fun mapsAllImageTiersToExpectedModelIds() {
        val settings = GenSettings()
        val rows = listOf(
            "lite" to "lite",
            "standard" to "spectra",
            "pro" to "nova",
            "ultra" to "ultra",
        )
        for ((tier, expectedModel) in rows) {
            val r = NajeRoute.parse(ev("image", true, "image" to img(tier = tier, quality = "1K", aspectRatio = "16:9")))!!
            val req = r.toGenerateRequest(settings, "a red fox")!!
            assertEquals("/api/generate", req.endpoint)
            assertEquals("image", req.type)
            assertEquals(expectedModel, req.body.getString("model"))
            assertEquals("standard", req.body.getJSONObject("config").getString("quality"))
            assertEquals("16:9", req.body.getJSONObject("config").getString("aspectRatio"))
            assertFalse(req.body.getBoolean("isEdit"))
        }
    }

    @Test fun mapsImageQualitiesAndClampsLiteAndStandardPerContract() {
        val settings = GenSettings()
        // Lite clamps 2K and 4K to 1K (standard) on /api/generate.
        for (q in listOf("1K", "2K", "4K")) {
            val r = NajeRoute.parse(ev("image", true, "image" to img(tier = "lite", quality = q)))!!
            val req = r.toGenerateRequest(settings, "cat")!!
            assertEquals("/api/generate", req.endpoint)
            assertEquals("lite", req.body.getString("model"))
            assertEquals("standard", req.body.getJSONObject("config").getString("quality"))
        }
        // Standard allows 1K->standard and 2K->hd, clamps 4K->hd (<=2K).
        val std2k = NajeRoute.parse(ev("image", true, "image" to img(tier = "standard", quality = "2K")))!!
            .toGenerateRequest(settings, "cat")!!
        assertEquals("hd", std2k.body.getJSONObject("config").getString("quality"))
        val std4k = NajeRoute.parse(ev("image", true, "image" to img(tier = "standard", quality = "4K")))!!
            .toGenerateRequest(settings, "cat")!!
        assertEquals("hd", std4k.body.getJSONObject("config").getString("quality"))

        // Pro & Ultra allow 4K -> config.quality = "4k".
        val pro4k = NajeRoute.parse(ev("image", true, "image" to img(tier = "pro", quality = "4K", aspectRatio = "16:9")))!!
            .toGenerateRequest(settings, "cat")!!
        assertEquals("/api/generate", pro4k.endpoint)
        assertEquals("nova", pro4k.body.getString("model"))
        assertEquals("4k", pro4k.body.getJSONObject("config").getString("quality"))
    }

    @Test fun imageEditSetsIsEditFlag() {
        val r = NajeRoute.parse(ev("image_edit", true, "image" to img(action = "edit", tier = "standard", quality = "2K")))!!
        val req = r.toGenerateRequest(GenSettings(), "make background blue")!!
        assertEquals("/api/generate", req.endpoint)
        assertTrue(req.body.getBoolean("isEdit"))
    }

    @Test fun mapsEightKTransparentAndUltraActionsToUltraEndpoint() {
        val settings = GenSettings()

        // 8K -> POST /api/image/ultra
        val eightK = NajeRoute.parse(ev("image", true, "thinking" to "high",
            "image" to img(action = "generate", tier = "ultra", quality = "8K", aspectRatio = "16:9")))!!
            .toGenerateRequest(settings, "mountain panorama", listOf("data:image/png;base64,AAA"))!!
        assertEquals("/api/image/ultra", eightK.endpoint)
        assertEquals("generate", eightK.body.getString("action"))
        assertEquals("8K", eightK.body.getString("size"))
        assertEquals("16:9", eightK.body.getString("aspectRatio"))
        assertEquals("mountain panorama", eightK.body.getString("prompt"))
        assertEquals(1, eightK.body.getJSONArray("images").length())
        assertEquals("HIGH", eightK.body.getString("thinking"))

        // transparent=true -> POST /api/image/ultra action="transparent"
        val transparent = NajeRoute.parse(ev("image", true,
            "image" to img(action = "generate", tier = "standard", quality = "4K", aspectRatio = "1:1", transparent = true)))!!
            .toGenerateRequest(settings, "apple icon")!!
        assertEquals("/api/image/ultra", transparent.endpoint)
        assertEquals("transparent", transparent.body.getString("action"))
        assertEquals("4K", transparent.body.getString("size"))
        assertEquals("MEDIUM", transparent.body.getString("thinking"))

        // Explicit ultra actions: cutout, upscale, layers, svg
        for (act in listOf("cutout", "upscale", "layers", "svg")) {
            val req = NajeRoute.parse(ev("image_edit", true,
                "image" to img(action = act, tier = "ultra", quality = "2K", aspectRatio = "4:5")))!!
                .toGenerateRequest(settings, "process")!!
            assertEquals("/api/image/ultra", req.endpoint)
            assertEquals(act, req.body.getString("action"))
            assertEquals("2K", req.body.getString("size"))
            assertEquals("4:5", req.body.getString("aspectRatio"))
        }
    }

    @Test fun mapsAllVideoTiersAndParameters() {
        val settings = GenSettings()
        val rows = listOf(
            "lite" to "veo",
            "core" to "core",
            "pro" to "veo-pro",
            "ultra" to "veo-ultra",
        )
        for ((tier, expectedModel) in rows) {
            val r = NajeRoute.parse(ev("video", true, "video" to JSONObject()
                .put("tier", tier)
                .put("durationSec", 10)
                .put("resolution", "1080p")
                .put("aspectRatio", "9:16")))!!
            val req = r.toGenerateRequest(settings, "sunset waves")!!
            assertEquals("/api/generate", req.endpoint)
            assertEquals("video", req.type)
            assertEquals(expectedModel, req.body.getString("model"))
            assertEquals("10", req.body.getString("duration"))
            assertEquals("1080p", req.body.getJSONObject("config").getString("resolution"))
            assertEquals("9:16", req.body.getJSONObject("config").getString("aspectRatio"))
        }
    }

    @Test fun mapsVoiceParametersAndResolvesVoiceAliasAndText() {
        val settings = GenSettings()
        val r = NajeRoute.parse(ev("voice", true, "voice" to JSONObject()
            .put("tier", "pro")
            .put("voice", "layan")
            .put("mode", "single")
            .put("dialect", "palestinian")
            .put("deliveryStyle", "warm")
            .put("text", "أهلاً وسهلاً بكم في ناجي")))!!
        val req = r.toGenerateRequest(settings, "اقرألي هالنص")!!
        assertEquals("/api/generate", req.endpoint)
        assertEquals("voice", req.type)
        assertEquals("pro", req.body.getString("voiceTier"))
        assertEquals("Kore", req.body.getString("selectedVoice"))
        assertEquals("single", req.body.getString("voiceMode"))
        assertEquals("palestinian", req.body.getString("voiceDialect"))
        assertEquals("warm", req.body.getString("deliveryStyle"))
        assertEquals("أهلاً وسهلاً بكم في ناجي", req.body.getString("prompt"))
    }

    @Test fun mapsDocumentAndOpenFormatFiles() {
        val settings = GenSettings()
        for (docFmt in listOf("pptx", "docx", "pdf_doc", "pdf_slides")) {
            val r = NajeRoute.parse(ev("file", true, "file" to JSONObject().put("format", docFmt).put("slides", 8)))!!
            val req = r.toGenerateRequest(settings, "solar energy deck")!!
            assertEquals("/api/generate", req.endpoint)
            assertEquals("document", req.type)
            assertEquals(docFmt, req.body.getString("docType"))
            assertEquals(8, req.body.getInt("slidesCount"))
        }
        for (openFmt in listOf("markdown", "csv", "json", "html", "txt")) {
            val r = NajeRoute.parse(ev("file", true, "file" to JSONObject().put("format", openFmt).put("slides", JSONObject.NULL)))!!
            val req = r.toGenerateRequest(settings, "budget sheet")!!
            assertEquals("/api/create/stream", req.endpoint)
            assertEquals(openFmt, req.body.getString("format"))
        }
        val xlsx = NajeRoute.parse(ev("file", true, "file" to JSONObject().put("format", "xlsx").put("slides", JSONObject.NULL)))!!
            .toGenerateRequest(settings, "monthly budget")!!
        assertEquals("/api/create/stream", xlsx.endpoint)
        assertEquals("csv", xlsx.body.getString("format"))
    }

    @Test fun routedParamsNeverMutateUserGenSettingsDefaults() {
        val userDefaults = GenSettings()
        val origImageModel = userDefaults.imageModel
        val origVideoModel = userDefaults.videoModel
        val origVoice = userDefaults.voice

        val imgRoute = NajeRoute.parse(ev("image", true, "image" to img(tier = "ultra", quality = "4K", aspectRatio = "16:9")))!!
        imgRoute.toGenerateRequest(userDefaults, "test")
        val temp = GenSettings()
        imgRoute.applyToTempSettings(temp)
        temp.imageModel = "nova"
        temp.imageQuality = "hd"
        val updated = imgRoute.withUpdatedSettings(temp)
        assertEquals("pro", updated.image!!.tier)
        assertEquals("2K", updated.image!!.quality)

        // User's own GenSettings remained completely untouched.
        assertEquals(origImageModel, userDefaults.imageModel)
        assertEquals(origVideoModel, userDefaults.videoModel)
        assertEquals(origVoice, userDefaults.voice)
    }

    @Test fun paramsChipsUsePublicNamesOnlyAndContainNoVendorOrInternalTerms() {
        val banned = Regex(
            """\b(?:gemini|imagen|nano\s*banana|veo|vertex|openai|chatgpt|claude|anthropic|google|gpt|spectra|nova|confidence|fallback|handoff|turnId)\b""",
            RegexOption.IGNORE_CASE,
        )
        val routes = listOf(
            NajeRoute.parse(ev("image", true, "image" to img(tier = "ultra", quality = "4K", aspectRatio = "16:9")))!!,
            NajeRoute.parse(ev("image", true, "image" to img(tier = "lite", quality = "4K", aspectRatio = "1:1")))!!,
            NajeRoute.parse(ev("image", true, "image" to img(tier = "pro", quality = "2K", aspectRatio = "4:5", transparent = true)))!!,
            NajeRoute.parse(ev("video", true, "video" to JSONObject().put("tier", "pro").put("durationSec", 10).put("resolution", "1080p").put("aspectRatio", "16:9")))!!,
            NajeRoute.parse(ev("voice", true, "voice" to JSONObject().put("tier", "core").put("voice", "Kore").put("mode", "single").put("dialect", "auto").put("deliveryStyle", "default").put("text", "hi")))!!,
            NajeRoute.parse(ev("file", true, "file" to JSONObject().put("format", "pptx").put("slides", 8)))!!,
        )
        for (r in routes) {
            for (en in listOf(false, true)) {
                val chip = r.paramsChipText(en)
                assertNotNull(chip)
                assertFalse("Banned term in chip '$chip'", banned.containsMatchIn(chip!!))
            }
        }
        assertEquals("Imagine Ultra · 4K · 16:9", routes[0].paramsChipText(en = true))
        assertEquals("Imagine Lite · 1K · 1:1", routes[1].paramsChipText(en = true))
        assertEquals("فيديو · 1080p · 10 ث · 16:9", routes[3].paramsChipText(en = false))
        assertEquals("صوت · ليان · طبيعي", routes[4].paramsChipText(en = false))
    }

    @Test fun newRouterStringResourcesContainNoVendorNamesOrRouterInternals() {
        val banned = Regex(
            """\b(?:gemini|imagen|nano\s*banana|veo|vertex|openai|chatgpt|claude|anthropic|google|gpt|grok|elevenlabs|flux|midjourney|sora|dall-?e|confidence|handoff|turnId|fallback)\b|جيميني|جيمناي|جوجل|كلود|غروك""",
            RegexOption.IGNORE_CASE,
        )
        val resRoot = listOf(File("app/src/main/res"), File("src/main/res")).first { it.exists() }
        // Ten-language layout: values/ is the English default, Arabic lives in values-ar/.
        val files = listOf(
            File(resRoot, "values-ar/strings_router.xml"),
            File(resRoot, "values/strings_router.xml"),
        )
        val dbf = DocumentBuilderFactory.newInstance()
        val arKeys = mutableSetOf<String>()
        val enKeys = mutableSetOf<String>()
        for (f in files) {
            assertTrue("Missing ${f.path}", f.exists())
            val doc = dbf.newDocumentBuilder().parse(f)
            val nodes = doc.documentElement.childNodes
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val key = el.getAttribute("name")
                val text = el.textContent.orEmpty()
                assertTrue("Empty string $key in ${f.path}", text.isNotBlank())
                assertFalse("Banned term in ${f.path} [$key]: $text", banned.containsMatchIn(text))
                if (f.parentFile?.name == "values-ar") arKeys.add(key) else enKeys.add(key)
            }
        }
        assertEquals("Arabic and English router strings must have matching keys", arKeys, enKeys)
    }
}
