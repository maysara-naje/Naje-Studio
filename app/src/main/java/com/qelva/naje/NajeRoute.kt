package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject

data class NajeRoute(
    val v: Int,
    val turnId: String,
    val intent: String,
    val confidence: Double,
    val source: String,
    val handoff: Boolean,
    val needsSearch: Boolean,
    val thinking: Any?,
    val asksCapabilities: Boolean,
    val image: RouteImage?,
    val video: RouteVideo?,
    val voice: RouteVoice?,
    val file: RouteFile?,
    val cards: List<NajeRouteCard>,
) {
    companion object {
        private val cardTypes = setOf("naje_build", "naje_brand", "naje_imagine", "naje_video", "naje_voice", "naje_telegram")
        private val imageTiers = setOf("lite", "default", "nova", "ultra")
        private val qualities = setOf("standard", "hd", "4k")
        private val videoTiers = setOf("veo", "core", "veo-pro", "veo-ultra")
        private val documentTypes = setOf("pptx", "docx", "pdf_doc", "pdf_slides", "markdown", "csv", "json", "html", "txt")

        fun parse(ev: JSONObject): NajeRoute? = runCatching {
            val o = ev.optJSONObject("najeRoute") ?: return null
            if (o.opt("v") !is Number || o.optInt("v") != 1) return null
            val confidence = o.optDouble("confidence", Double.NaN)
            if (!confidence.isFinite() || confidence !in 0.0..1.0) return null
            val intent = o.optString("intent").takeIf { it.isNotBlank() && it.length <= 64 } ?: return null
            NajeRoute(
                v = 1,
                turnId = o.optString("turnId").take(128),
                intent = intent,
                confidence = confidence.coerceIn(0.0, 1.0),
                source = o.optString("source").take(64),
                handoff = o.optBoolean("handoff"),
                needsSearch = o.optBoolean("needsSearch"),
                thinking = when (val value = o.opt("thinking")) {
                    is String -> value.takeIf { it in setOf("low", "medium", "high", "xhigh", "LOW", "MEDIUM", "HIGH") }
                    is JSONObject -> JSONObject(value.toString())
                    else -> null
                },
                asksCapabilities = o.optBoolean("asksCapabilities"),
                image = parseImage(o.optJSONObject("image")),
                video = parseVideo(o.optJSONObject("video")),
                voice = parseVoice(o.optJSONObject("voice")),
                file = parseFile(o.optJSONObject("file")),
                cards = parseCards(o.optJSONArray("cards")),
            )
        }.getOrNull()

        private fun parseImage(o: JSONObject?): RouteImage? {
            o ?: return null
            val tier = o.optString("tier").takeIf { it in imageTiers } ?: return null
            val quality = o.optString("quality").takeIf { it in qualities } ?: return null
            val aspect = o.optString("aspectRatio").takeIf { it.matches(Regex("\\d{1,2}:\\d{1,2}")) } ?: return null
            val action = o.optString("action").takeIf { it.isNotBlank() }?.let {
                it.takeIf { value -> value in setOf("generate", "transparent", "cutout", "layers", "mask_edit", "upscale", "svg") } ?: return null
            }
            val size = o.optString("size").takeIf { it.isNotBlank() }?.let {
                it.uppercase().takeIf { value -> value in setOf("1K", "2K", "4K", "8K") } ?: return null
            }
            return RouteImage(tier, quality, size, aspect, action, o.optBoolean("transparent"), o.optJSONArray("images")?.let { JSONArray(it.toString()) })
        }

        private fun parseVideo(o: JSONObject?): RouteVideo? {
            o ?: return null
            val tier = o.optString("tier").takeIf { it in videoTiers } ?: return null
            val duration = o.opt("duration")?.toString()?.toIntOrNull()?.takeIf { it in 1..120 } ?: return null
            val resolution = o.optString("resolution").takeIf { it in setOf("360p", "720p", "1080p", "4k") } ?: return null
            val aspect = o.optString("aspectRatio").takeIf { it in setOf("16:9", "9:16", "1:1") } ?: return null
            return RouteVideo(tier, duration, resolution, aspect)
        }

        private fun parseVoice(o: JSONObject?): RouteVoice? {
            o ?: return null
            val tier = o.optString("voiceTier").takeIf { it in setOf("core", "pro") } ?: return null
            val voice = o.optString("selectedVoice").takeIf { it in voiceIds } ?: return null
            val mode = o.optString("voiceMode").takeIf { it in setOf("single", "dual") } ?: return null
            val dialect = o.optString("voiceDialect").takeIf { it.length <= 32 } ?: return null
            val delivery = o.optString("deliveryStyle").takeIf { it in deliveryStyles } ?: return null
            return RouteVoice(tier, voice, mode, dialect, delivery)
        }

        private fun parseFile(o: JSONObject?): RouteFile? {
            o ?: return null
            val docType = o.optString("docType").takeIf { it in documentTypes } ?: return null
            return RouteFile(docType)
        }

        private fun parseCards(a: JSONArray?): List<NajeRouteCard> {
            if (a == null) return emptyList()
            return (0 until minOf(a.length(), 2)).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val type = o.optString("type").takeIf { it in cardTypes } ?: return@mapNotNull null
                NajeRouteCard(type, o.optString("prefill").trim().take(500))
            }
        }

        private val voiceIds = setOf(
            "Kore", "Puck", "Charon", "Zephyr", "Aoede", "Fenrir", "Leda", "Orus", "Callirrhoe",
            "Autonoe", "Enceladus", "Iapetus", "Umbriel", "Algieba", "Despina", "Erinome", "Algenib",
            "Rasalgethi", "Laomedeia", "Achernar", "Alnilam", "Schedar", "Gacrux", "Pulcherrima",
            "Achird", "Zubenelgenubi", "Vindemiatrix", "Sadachbia", "Sadaltager", "Sulafat",
        )
        private val deliveryStyles = setOf("default", "professional", "warm", "energetic", "news")
    }

    fun toGenerateRequest(current: GenSettings): RouteGenerateRequest? = when {
        intent == "image" && image != null -> imageRequest(image, current)
        intent == "video" && video != null -> RouteGenerateRequest("video", "/api/generate", JSONObject()
            .put("type", "video").put("model", video.tier).put("duration", video.duration)
            .put("config", JSONObject().put("resolution", video.resolution).put("aspectRatio", video.aspectRatio)))
        intent == "voice" && voice != null -> RouteGenerateRequest("voice", "/api/generate", JSONObject()
            .put("type", "voice").put("voiceTier", voice.tier).put("selectedVoice", voice.selectedVoice)
            .put("voiceMode", voice.mode).put("voiceDialect", voice.dialect).put("deliveryStyle", voice.deliveryStyle))
        intent == "file" && file != null -> RouteGenerateRequest("document", "/api/generate", JSONObject().put("type", "document").put("docType", file.docType))
        else -> null
    }

    private fun imageRequest(image: RouteImage, current: GenSettings): RouteGenerateRequest {
        val tier = if (image.tier == "default") "default" else image.tier
        val quality = if (tier == "lite") "standard" else when (image.quality) {
            "4k" -> "ultra"
            else -> image.quality
        }
        val requestedSize = image.size ?: when (quality) { "ultra" -> "4K"; "hd" -> "2K"; else -> "1K" }
        val size = if (tier == "lite") "1K" else requestedSize
        val ultra = image.transparent || requestedSize == "8K" || image.action in setOf("transparent", "cutout", "layers", "mask_edit", "upscale", "svg")
        if (ultra) {
            val action = image.action ?: if (image.transparent) "transparent" else "generate"
            return RouteGenerateRequest("image", "/api/image/ultra", JSONObject()
                .put("action", action).put("size", size).put("aspectRatio", image.aspectRatio)
                .put("prompt", "").put("images", image.images ?: JSONArray()).put("thinking", thinking ?: "MEDIUM"))
        }
        val model = if (tier == "default") "default" else tier
        return RouteGenerateRequest("image", "/api/generate", JSONObject()
            .put("type", "image").put("model", model)
            .put("config", JSONObject().put("quality", quality).put("aspectRatio", image.aspectRatio)
                .put("speedMode", if (current.imageSpeedMode == "high") "high" else "fast"))
            .put("prompt", "").put("files", JSONArray()))
    }
}

data class RouteImage(
    val tier: String,
    val quality: String,
    val size: String?,
    val aspectRatio: String,
    val action: String?,
    val transparent: Boolean,
    val images: JSONArray?,
)

data class RouteVideo(val tier: String, val duration: Int, val resolution: String, val aspectRatio: String)
data class RouteVoice(val tier: String, val selectedVoice: String, val mode: String, val dialect: String, val deliveryStyle: String)
data class RouteFile(val docType: String)
data class NajeRouteCard(val type: String, val prefill: String)
data class RouteGenerateRequest(val type: String, val endpoint: String, val body: JSONObject)

fun routeCardsToJson(cards: List<NajeRouteCard>): JSONArray = JSONArray().apply {
    cards.take(2).forEach { put(JSONObject().put("type", it.type).put("prefill", it.prefill.take(500))) }
}

fun routeCardsFromJson(json: JSONArray?): List<NajeRouteCard> {
    if (json == null) return emptyList()
    return (0 until minOf(json.length(), 2)).mapNotNull { i ->
        val o = json.optJSONObject(i) ?: return@mapNotNull null
        val type = o.optString("type").takeIf { it in setOf("naje_build", "naje_brand", "naje_imagine", "naje_video", "naje_voice", "naje_telegram") }
            ?: return@mapNotNull null
        NajeRouteCard(type, o.optString("prefill").trim().take(500))
    }
}

