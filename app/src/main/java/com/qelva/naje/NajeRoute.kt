package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Central smart router client contract (maysara-naje/naje-qv#53).
 * Pure Kotlin parser, request mapper, subtle params chip formatter, and persistence helpers.
 */
data class NajeRoute(
    val v: Int,
    val turnId: String,
    val intent: String,
    val confidence: Double,
    val source: String,
    val handoff: Boolean,
    val needsSearch: Boolean,
    val thinking: String?,
    val asksCapabilities: Boolean,
    val image: RouteImage?,
    val video: RouteVideo?,
    val voice: RouteVoice?,
    val file: RouteFile?,
    val cards: List<NajeRouteCard>,
    val safety: RouteSafety? = null,
    val notes: String? = null,
) {
    companion object {
        private val CONTROL_CHARS = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")

        internal val INTENTS = setOf(
            "chat", "image", "image_edit", "video", "voice", "file",
            "search", "build_intent", "brand_intent", "other",
        )
        internal val SOURCES = setOf("router", "rules", "fallback")
        internal val THINKING_LEVELS = setOf("low", "medium", "high")
        internal val SAFETY_FLAGS = setOf(
            "prompt_injection", "asks_internal_info", "sexual", "self_harm",
            "violence", "illegal", "pii",
        )
        internal val CARD_TYPES = setOf(
            "naje_build", "naje_brand", "naje_imagine", "naje_video", "naje_voice", "naje_telegram",
        )
        internal val IMAGE_ACTIONS = setOf(
            "generate", "edit", "transparent", "cutout", "upscale", "layers", "svg",
        )
        internal val IMAGE_TIERS = setOf("lite", "standard", "pro", "ultra")
        internal val IMAGE_QUALITIES = setOf("1K", "2K", "4K", "8K")
        internal val IMAGE_ASPECT_RATIOS = setOf(
            "1:1", "3:4", "4:3", "9:16", "16:9", "21:9", "4:5", "5:4",
            "2:3", "3:2", "1:4", "4:1", "1:8", "8:1",
        )
        internal val VIDEO_TIERS = setOf("lite", "core", "pro", "ultra")
        internal val VIDEO_RESOLUTIONS = setOf("360p", "720p", "1080p", "4k")
        internal val VIDEO_ASPECT_RATIOS = setOf("16:9", "9:16")
        internal val VOICE_TIERS = setOf("core", "pro")
        internal val VOICE_MODES = setOf("single", "dual")
        internal val VOICE_DIALECTS = setOf(
            "auto", "palestinian", "levantine", "gulf", "egyptian", "maghrebi", "msa", "english",
        )
        internal val DELIVERY_STYLES = setOf(
            "default", "conversational", "warm", "professional", "energetic", "storytelling", "news", "calm",
        )
        internal val FILE_FORMATS = setOf(
            "pptx", "docx", "pdf_doc", "pdf_slides", "markdown", "csv", "json", "html", "txt", "xlsx",
        )
        internal val OPEN_FILE_FORMATS = setOf("markdown", "csv", "json", "html", "txt", "xlsx")

        private val CANONICAL_VOICES = listOf(
            "Fenrir", "Aoede", "Charon", "Kore", "Puck", "Zephyr", "Leda", "Orus",
            "Callirrhoe", "Autonoe", "Enceladus", "Iapetus", "Umbriel", "Algieba",
            "Despina", "Erinome", "Algenib", "Rasalgethi", "Laomedeia", "Achernar",
            "Alnilam", "Schedar", "Gacrux", "Pulcherrima", "Achird", "Zubenelgenubi",
            "Vindemiatrix", "Sadachbia", "Sadaltager", "Sulafat",
        )

        private val VOICE_ALIASES: Map<String, String> = buildMap {
            CANONICAL_VOICES.forEach { put(it.lowercase(Locale.US), it) }
            put("fenrir", "Fenrir")
            put("sanad", "Charon")
            put("layan", "Kore")
            put("noor", "Aoede")
            put("joud", "Puck")
            put("jood", "Puck")
            put("rami", "Orus")
            put("dana", "Leda")
            put("karam", "Iapetus")
            put("salma", "Callirrhoe")
        }

        private val VOICE_LABELS: Map<String, Pair<String, String>> = mapOf(
            "Fenrir" to ("فنرير" to "Fenrir"),
            "Aoede" to ("نور" to "Noor"),
            "Charon" to ("سَنَد" to "Sanad"),
            "Kore" to ("ليان" to "Layan"),
            "Puck" to ("جود" to "Joud"),
            "Zephyr" to ("زفير" to "Zephyr"),
            "Leda" to ("دانة" to "Dana"),
            "Orus" to ("رامي" to "Rami"),
            "Callirrhoe" to ("سلمى" to "Salma"),
            "Autonoe" to ("أوتونو" to "Autonoe"),
            "Enceladus" to ("إنسيلادوس" to "Enceladus"),
            "Iapetus" to ("كرم" to "Karam"),
            "Umbriel" to ("أومبريل" to "Umbriel"),
            "Algieba" to ("الجبة" to "Algieba"),
            "Despina" to ("ديسبينا" to "Despina"),
            "Erinome" to ("إرينومي" to "Erinome"),
            "Algenib" to ("الجانب" to "Algenib"),
            "Rasalgethi" to ("رأس الجاثي" to "Rasalgethi"),
            "Laomedeia" to ("لاوميديا" to "Laomedeia"),
            "Achernar" to ("آخر النهر" to "Achernar"),
            "Alnilam" to ("النظام" to "Alnilam"),
            "Schedar" to ("الصدر" to "Schedar"),
            "Gacrux" to ("جاكروكس" to "Gacrux"),
            "Pulcherrima" to ("بولكيريما" to "Pulcherrima"),
            "Achird" to ("أكيرد" to "Achird"),
            "Zubenelgenubi" to ("الزبنى" to "Zubenelgenubi"),
            "Vindemiatrix" to ("مقدم القطاف" to "Vindemiatrix"),
            "Sadachbia" to ("سعد الأخبية" to "Sadachbia"),
            "Sadaltager" to ("سعد التاجر" to "Sadaltager"),
            "Sulafat" to ("السلحفاة" to "Sulafat"),
        )

        private val DELIVERY_LABELS: Map<String, Pair<String, String>> = mapOf(
            "default" to ("طبيعي" to "Natural"),
            "conversational" to ("حواري" to "Conversational"),
            "warm" to ("دافئ" to "Warm"),
            "professional" to ("احترافي" to "Professional"),
            "energetic" to ("حماسي" to "Energetic"),
            "storytelling" to ("قصصي" to "Storytelling"),
            "news" to ("إخباري" to "News"),
            "calm" to ("هادئ" to "Calm"),
        )

        private val ULTRA_ACTION_LABELS: Map<String, Pair<String, String>> = mapOf(
            "transparent" to ("خلفية شفافة" to "Transparent"),
            "cutout" to ("قص العنصر" to "Cut out"),
            "upscale" to ("رفع الدقة" to "Upscale"),
            "layers" to ("طبقات" to "Layers"),
            "svg" to ("SVG" to "SVG"),
        )

        internal fun cleanText(raw: Any?, maxLen: Int): String =
            (raw as? String)?.replace(CONTROL_CHARS, "")?.trim()?.take(maxLen) ?: ""

        internal fun resolveVoiceId(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.replace(Regex("\\.(wav|mp3)$", RegexOption.IGNORE_CASE), "").trim().lowercase(Locale.US)
            if (!cleaned.matches(Regex("^[a-z]+$"))) return null
            return VOICE_ALIASES[cleaned]
        }

        internal fun voiceDisplayLabel(voiceRaw: String, en: Boolean): String {
            val canonical = resolveVoiceId(voiceRaw)
            val pair = canonical?.let { VOICE_LABELS[it] }
            return if (pair != null) (Loc.pick(pair.first, pair.second, en)) else (Loc.pick("صوت", "Voice", en))
        }

        internal fun deliveryDisplayLabel(style: String, en: Boolean): String {
            val resId = when (style) {
                "default" -> R.string.route_chip_delivery_default
                "conversational" -> R.string.route_chip_delivery_conversational
                "warm" -> R.string.route_chip_delivery_warm
                "professional" -> R.string.route_chip_delivery_professional
                "energetic" -> R.string.route_chip_delivery_energetic
                "storytelling" -> R.string.route_chip_delivery_storytelling
                "news" -> R.string.route_chip_delivery_news
                "calm" -> R.string.route_chip_delivery_calm
                else -> 0
            }
            val fromRes = if (resId != 0) tr(resId) else ""
            if (fromRes.isNotBlank()) return fromRes
            val pair = DELIVERY_LABELS[style] ?: DELIVERY_LABELS.getValue("default")
            return Loc.pick(pair.first, pair.second, en)
        }

        internal fun ultraActionDisplayLabel(action: String, en: Boolean): String? {
            val resId = when (action) {
                "transparent" -> R.string.route_chip_ultra_transparent
                "cutout" -> R.string.route_chip_ultra_cutout
                "upscale" -> R.string.route_chip_ultra_upscale
                "layers" -> R.string.route_chip_ultra_layers
                "svg" -> R.string.route_chip_ultra_svg
                else -> return null
            }
            val fromRes = tr(resId)
            if (fromRes.isNotBlank()) return fromRes
            val pair = ULTRA_ACTION_LABELS[action] ?: return null
            return Loc.pick(pair.first, pair.second, en)
        }

        private fun exactInt(value: Any?): Int? = when (value) {
            is Int -> value
            is Long -> if (value in Int.MIN_VALUE..Int.MAX_VALUE) value.toInt() else null
            is Number -> {
                val d = value.toDouble()
                if (d.isFinite() && d == kotlin.math.floor(d) && d in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()) d.toInt() else null
            }
            else -> null
        }

        private fun strictString(o: JSONObject, key: String): String? =
            (o.opt(key) as? String)?.takeIf { it.isNotEmpty() }

        fun parse(ev: JSONObject): NajeRoute? = runCatching {
            val o = ev.optJSONObject("najeRoute") ?: return null
            if (exactInt(o.opt("v")) != 1) return null
            val intent = strictString(o, "intent")?.takeIf { it in INTENTS } ?: return null
            val handoff = (o.opt("handoff") as? Boolean) ?: return null

            val confRaw = o.opt("confidence")
            val confidence = when {
                confRaw == null || confRaw === JSONObject.NULL -> 0.0
                confRaw is Number -> {
                    val d = confRaw.toDouble()
                    if (d.isFinite() && d in 0.0..1.0) d else return null
                }
                else -> return null
            }
            val source = strictString(o, "source")?.takeIf { it in SOURCES } ?: "fallback"
            val thinking = strictString(o, "thinking")?.takeIf { it in THINKING_LEVELS }
            val safety = o.optJSONObject("safety")?.let { s ->
                val rawFlags = s.optJSONArray("flags")
                val flags = if (rawFlags == null) emptyList() else (0 until rawFlags.length())
                    .mapNotNull { i -> (rawFlags.opt(i) as? String)?.takeIf { it in SAFETY_FLAGS } }
                RouteSafety(flags = flags, block = s.opt("block") == true)
            }
            NajeRoute(
                v = 1,
                turnId = cleanText(o.opt("turnId"), 128),
                intent = intent,
                confidence = confidence,
                source = source,
                handoff = handoff,
                needsSearch = o.opt("needsSearch") == true,
                thinking = thinking,
                asksCapabilities = o.opt("asksCapabilities") == true,
                image = parseImage(o.optJSONObject("image")),
                video = parseVideo(o.optJSONObject("video")),
                voice = parseVoice(o.optJSONObject("voice")),
                file = parseFile(o.optJSONObject("file")),
                cards = parseCards(o.optJSONArray("cards")),
                safety = safety,
                notes = cleanText(o.opt("notes"), 500).takeIf { it.isNotBlank() },
            )
        }.getOrNull()

        private fun parseImage(o: JSONObject?): RouteImage? {
            o ?: return null
            val action = strictString(o, "action")?.takeIf { it in IMAGE_ACTIONS } ?: return null
            val tier = strictString(o, "tier")?.takeIf { it in IMAGE_TIERS } ?: return null
            val quality = strictString(o, "quality")?.takeIf { it in IMAGE_QUALITIES } ?: return null
            val aspect = strictString(o, "aspectRatio")?.takeIf { it in IMAGE_ASPECT_RATIOS } ?: return null
            val transparentRaw = o.opt("transparent")
            val transparent = when {
                transparentRaw == null || transparentRaw === JSONObject.NULL -> false
                transparentRaw is Boolean -> transparentRaw
                else -> return null
            }
            val countRaw = o.opt("count")
            val count = when {
                countRaw == null || countRaw === JSONObject.NULL -> 1
                else -> exactInt(countRaw)?.takeIf { it in 1..4 } ?: return null
            }
            return RouteImage(action, tier, quality, aspect, transparent, count)
        }

        private fun parseVideo(o: JSONObject?): RouteVideo? {
            o ?: return null
            val tier = strictString(o, "tier")?.takeIf { it in VIDEO_TIERS } ?: return null
            val durationSec = exactInt(o.opt("durationSec"))?.takeIf { it in 1..40 } ?: return null
            val resolution = strictString(o, "resolution")?.takeIf { it in VIDEO_RESOLUTIONS } ?: return null
            val aspect = strictString(o, "aspectRatio")?.takeIf { it in VIDEO_ASPECT_RATIOS } ?: return null
            return RouteVideo(tier, durationSec, resolution, aspect)
        }

        private fun parseVoice(o: JSONObject?): RouteVoice? {
            o ?: return null
            val tier = strictString(o, "tier")?.takeIf { it in VOICE_TIERS } ?: return null
            val canonicalVoice = resolveVoiceId(strictString(o, "voice")) ?: return null
            val mode = strictString(o, "mode")?.takeIf { it in VOICE_MODES } ?: return null
            val dialect = strictString(o, "dialect")?.takeIf { it in VOICE_DIALECTS } ?: return null
            val delivery = strictString(o, "deliveryStyle")?.takeIf { it in DELIVERY_STYLES } ?: return null
            val textRaw = o.opt("text")
            val text = when {
                textRaw == null || textRaw === JSONObject.NULL -> ""
                textRaw is String -> if (textRaw.length > 5000) return null else cleanText(textRaw, 5000)
                else -> return null
            }
            return RouteVoice(tier, canonicalVoice, mode, dialect, delivery, text)
        }

        private fun parseFile(o: JSONObject?): RouteFile? {
            o ?: return null
            val format = strictString(o, "format")?.takeIf { it in FILE_FORMATS } ?: return null
            val slidesRaw = o.opt("slides")
            val slides = when {
                slidesRaw == null || slidesRaw === JSONObject.NULL -> null
                else -> exactInt(slidesRaw)?.takeIf { it in 1..100 } ?: return null
            }
            return RouteFile(format, slides)
        }

        private fun parseCards(a: JSONArray?): List<NajeRouteCard> {
            if (a == null) return emptyList()
            val out = ArrayList<NajeRouteCard>(2)
            for (i in 0 until a.length()) {
                if (out.size >= 2) break
                val o = a.optJSONObject(i) ?: continue
                val type = strictString(o, "type")?.takeIf { it in CARD_TYPES } ?: continue
                val id = cleanText(o.opt("id"), 128)
                val prefill = cleanText(o.opt("prefill"), 500)
                out.add(NajeRouteCard(type = type, prefill = prefill, id = id))
            }
            return out
        }

        fun mapImageTierToModel(tier: String): String = when (tier) {
            "lite" -> "lite"
            "pro" -> "nova"
            "ultra" -> "ultra"
            else -> "spectra"
        }

        fun mapModelToImageTier(model: String): String = when (model) {
            "lite" -> "lite"
            "nova", "pro" -> "pro"
            "ultra" -> "ultra"
            else -> "standard"
        }

        fun mapVideoTierToModel(tier: String): String = when (tier) {
            "lite" -> "veo"
            "core" -> "core"
            "pro" -> "veo-pro"
            "ultra" -> "veo-ultra"
            else -> "veo"
        }

        fun mapModelToVideoTier(model: String): String = when (model) {
            "veo" -> "lite"
            "core" -> "core"
            "veo-pro", "pro" -> "pro"
            "veo-ultra", "ultra" -> "ultra"
            else -> "lite"
        }

        /** Clamps image quality per tier rules in maysara-naje/naje-qv#53 (for /api/generate). */
        fun effectiveStandardImageQuality(tier: String, quality: String): String = when (tier) {
            "lite" -> "1K"
            "standard" -> if (quality == "4K" || quality == "8K") "2K" else quality
            else -> if (quality == "8K") "4K" else quality
        }

        fun mapImageQualityToConfig(quality: String): String = when (quality) {
            "2K" -> "hd"
            "4K" -> "4k"
            else -> "standard"
        }

        fun mapImageQualityToSettings(quality: String): String = when (quality) {
            "2K" -> "hd"
            "4K", "8K" -> "ultra"
            else -> "standard"
        }

        fun mapSettingsQualityToRoute(settingsQuality: String): String = when (settingsQuality) {
            "hd" -> "2K"
            "ultra", "4k" -> "4K"
            else -> "1K"
        }
    }

    fun isUltraImageEndpoint(): Boolean {
        val img = image ?: return false
        return img.action !in setOf("generate", "edit") || img.quality == "8K" || img.transparent
    }

    fun effectiveChatType(): String = when {
        (intent == "image" || intent == "image_edit") && image != null -> "image"
        intent == "video" && video != null -> "video"
        intent == "voice" && voice != null -> "voice"
        intent == "file" && file != null -> "document"
        else -> "text"
    }

    fun canEditParams(): Boolean = handoff && when (effectiveChatType()) {
        "image" -> image != null
        "video" -> video != null
        "voice" -> voice != null
        else -> false
    }

    fun toGenerateRequest(
        current: GenSettings,
        prompt: String = "",
        images: List<String> = emptyList(),
    ): RouteGenerateRequest? {
        if (!handoff) return null
        return when {
            (intent == "image" || intent == "image_edit") && image != null -> imageRequest(image, current, prompt, images)
            intent == "video" && video != null -> RouteGenerateRequest(
                type = "video",
                endpoint = "/api/generate",
                body = JSONObject()
                    .put("type", "video")
                    .put("model", mapVideoTierToModel(video.tier))
                    .put("duration", video.durationSec.toString())
                    .put("prompt", prompt)
                    .put("config", JSONObject()
                        .put("resolution", video.resolution)
                        .put("aspectRatio", video.aspectRatio))
                    .put("files", JSONArray()),
            )
            intent == "voice" && voice != null -> RouteGenerateRequest(
                type = "voice",
                endpoint = "/api/generate",
                body = JSONObject()
                    .put("type", "voice")
                    .put("voiceTier", voice.tier)
                    .put("selectedVoice", voice.voice)
                    .put("voiceMode", voice.mode)
                    .put("voiceDialect", voice.dialect)
                    .put("deliveryStyle", voice.deliveryStyle)
                    .put("speaker1Voice", current.spk1)
                    .put("speaker2Voice", current.spk2)
                    .put("speaker1Name", current.spk1Name)
                    .put("speaker2Name", current.spk2Name)
                    .put("prompt", voice.text.ifBlank { prompt })
                    .put("files", JSONArray()),
            )
            intent == "file" && file != null -> {
                val slides = file.slides ?: safeSlidesCount(current.slides)
                if (file.format in OPEN_FILE_FORMATS) {
                    val format = if (file.format == "xlsx") "csv" else file.format
                    RouteGenerateRequest(
                        type = "document",
                        endpoint = "/api/create/stream",
                        body = JSONObject()
                            .put("format", format)
                            .put("prompt", prompt)
                            .put("slidesCount", slides),
                    )
                } else {
                    RouteGenerateRequest(
                        type = "document",
                        endpoint = "/api/generate",
                        body = JSONObject()
                            .put("type", "document")
                            .put("docType", file.format)
                            .put("prompt", prompt)
                            .put("slidesCount", slides)
                            .put("pagesCount", safePagesCount(current.pages))
                            .put("paperSize", current.paper),
                    )
                }
            }
            else -> null
        }
    }

    private fun imageRequest(
        img: RouteImage,
        current: GenSettings,
        prompt: String,
        images: List<String>,
    ): RouteGenerateRequest {
        if (isUltraImageEndpoint()) {
            val action = when {
                img.action in setOf("generate", "edit") -> if (img.transparent) "transparent" else "generate"
                else -> img.action
            }
            val ultraThinking = when (thinking) {
                "low" -> "MINIMAL"
                "high" -> "HIGH"
                else -> "MEDIUM"
            }
            return RouteGenerateRequest(
                type = "image",
                endpoint = "/api/image/ultra",
                body = buildUltraImageBody(
                    action = action,
                    size = img.quality,
                    aspectRatio = img.aspectRatio,
                    prompt = prompt,
                    images = JSONArray(images),
                    thinking = ultraThinking,
                ),
            )
        }
        val clampedQuality = effectiveStandardImageQuality(img.tier, img.quality)
        val configQuality = mapImageQualityToConfig(clampedQuality)
        val model = mapImageTierToModel(img.tier)
        val isEdit = intent == "image_edit" || img.action == "edit"
        return RouteGenerateRequest(
            type = "image",
            endpoint = "/api/generate",
            body = JSONObject()
                .put("type", "image")
                .put("model", model)
                .put("prompt", prompt)
                .put("isEdit", isEdit)
                .put("config", JSONObject()
                    .put("quality", configQuality)
                    .put("aspectRatio", img.aspectRatio)
                    .put("speedMode", if (current.imageSpeedMode == "high") "high" else "fast")
                    .put("count", img.count))
                .put("files", JSONArray()),
        )
    }

    /** Copies the routed parameters into a throwaway GenSettings instance for existing UI controls (never mutating user defaults). */
    fun applyToTempSettings(target: GenSettings) {
        image?.let { img ->
            val model = if (isUltraImageEndpoint()) "ultra" else mapImageTierToModel(img.tier)
            val effQ = if (isUltraImageEndpoint()) img.quality else effectiveStandardImageQuality(img.tier, img.quality)
            target.imageModel = model
            target.imageQuality = mapImageQualityToSettings(effQ)
            target.imagePreset = ""
            target.aspect = img.aspectRatio
        }
        video?.let { vid ->
            target.videoModel = mapVideoTierToModel(vid.tier)
            target.videoRes = vid.resolution
            target.videoDur = vid.durationSec.toString()
            target.videoAspect = vid.aspectRatio
        }
        voice?.let { vc ->
            target.voiceTier = vc.tier
            target.voiceMode = vc.mode
            target.voice = vc.voice
            target.delivery = if (DELIVERY.any { it.id == vc.deliveryStyle }) vc.deliveryStyle else "default"
        }
        file?.let { f ->
            target.docFormat = if (f.format == "xlsx") "csv" else f.format
            f.slides?.let { target.slides = it.toString() }
        }
    }

    /** Produces a new handoff NajeRoute reflecting changes made in the existing GenSettings sheet. */
    fun withUpdatedSettings(edited: GenSettings): NajeRoute = when (effectiveChatType()) {
        "image" -> {
            val base = image ?: return this
            val nextTier = mapModelToImageTier(edited.imageModel)
            val nextQuality = effectiveStandardImageQuality(nextTier, mapSettingsQualityToRoute(edited.imageQuality))
            val nextAspect = (WEB_PRESET_RATIO[edited.imagePreset] ?: edited.aspect)
                .takeIf { it in IMAGE_ASPECT_RATIOS } ?: base.aspectRatio
            val keepUltraAction = nextTier == "ultra" && base.action !in setOf("generate", "edit")
            val nextAction = if (keepUltraAction) base.action else if (intent == "image_edit") "edit" else "generate"
            val nextTransparent = nextTier == "ultra" && base.transparent
            copy(
                handoff = true,
                image = base.copy(
                    action = nextAction,
                    tier = nextTier,
                    quality = nextQuality,
                    aspectRatio = nextAspect,
                    transparent = nextTransparent,
                ),
            )
        }
        "video" -> {
            val base = video ?: return this
            val nextTier = mapModelToVideoTier(edited.videoModel)
            val nextDur = edited.videoDur.toIntOrNull()?.coerceIn(1, 40) ?: base.durationSec
            val nextRes = edited.videoRes.takeIf { it in VIDEO_RESOLUTIONS } ?: base.resolution
            val nextAspect = edited.videoAspect.takeIf { it in VIDEO_ASPECT_RATIOS } ?: base.aspectRatio
            copy(
                handoff = true,
                video = base.copy(
                    tier = nextTier,
                    durationSec = nextDur,
                    resolution = if (nextTier == "lite") "720p" else nextRes,
                    aspectRatio = nextAspect,
                ),
            )
        }
        "voice" -> {
            val base = voice ?: return this
            val nextTier = edited.voiceTier.takeIf { it in VOICE_TIERS } ?: base.tier
            val nextMode = edited.voiceMode.takeIf { it in VOICE_MODES } ?: base.mode
            val nextVoice = resolveVoiceId(edited.voice) ?: base.voice
            val nextDelivery = edited.delivery.takeIf { it in DELIVERY_STYLES } ?: base.deliveryStyle
            copy(
                handoff = true,
                voice = base.copy(
                    tier = nextTier,
                    mode = nextMode,
                    voice = nextVoice,
                    deliveryStyle = nextDelivery,
                ),
            )
        }
        else -> this
    }

    /**
     * Subtle muted chip label shown above handoff results/progress.
     * Uses public Naje names only — never vendor/model IDs or router internals.
     */
    fun paramsChipText(en: Boolean = !Lang.rtl): String? = when (effectiveChatType()) {
        "image" -> image?.let { img ->
            val ultra = isUltraImageEndpoint()
            val tierLabel = when {
                ultra || img.tier == "ultra" -> "Imagine Ultra"
                img.tier == "pro" -> "Imagine Pro"
                img.tier == "lite" -> "Imagine Lite"
                else -> "Imagine"
            }
            val effQuality = if (ultra) img.quality else effectiveStandardImageQuality(img.tier, img.quality)
            val actionTag = when {
                img.action !in setOf("generate", "edit") -> ultraActionDisplayLabel(img.action, en)
                img.transparent -> ultraActionDisplayLabel("transparent", en)
                else -> null
            }
            listOfNotNull(tierLabel, actionTag, effQuality, img.aspectRatio).joinToString(" · ")
        }
        "video" -> video?.let { vid ->
            val kindLabel = tr(R.string.route_chip_video).ifBlank { Loc.pick("فيديو", "Video", en) }
            val resLabel = if (vid.resolution == "4k") "4K" else vid.resolution
            val secUnit = tr(R.string.route_chip_sec_unit).ifBlank { Loc.pick("ث", "s", en) }
            listOf(kindLabel, resLabel, "${vid.durationSec} $secUnit", vid.aspectRatio).joinToString(" · ")
        }
        "voice" -> voice?.let { vc ->
            val kindLabel = tr(R.string.route_chip_voice).ifBlank { Loc.pick("صوت", "Voice", en) }
            val who = if (vc.mode == "dual") {
                tr(R.string.route_chip_two_voices).ifBlank { Loc.pick("صوتان", "Two voices", en) }
            } else {
                voiceDisplayLabel(vc.voice, en)
            }
            val style = deliveryDisplayLabel(vc.deliveryStyle, en)
            listOf(kindLabel, who, style).joinToString(" · ")
        }
        "document" -> file?.let { f ->
            when (f.format) {
                "pptx" -> "PowerPoint"
                "docx" -> "Word"
                "pdf_doc", "pdf_slides" -> "PDF"
                "markdown" -> "Markdown"
                "csv", "xlsx" -> "CSV"
                "json" -> "JSON"
                "html" -> "HTML"
                else -> "TXT"
            }
        }
        else -> null
    }
}

data class RouteSafety(val flags: List<String>, val block: Boolean)

data class RouteImage(
    val action: String,
    val tier: String,
    val quality: String,
    val aspectRatio: String,
    val transparent: Boolean = false,
    val count: Int = 1,
)

data class RouteVideo(
    val tier: String,
    val durationSec: Int,
    val resolution: String,
    val aspectRatio: String,
)

data class RouteVoice(
    val tier: String,
    val voice: String,
    val mode: String,
    val dialect: String,
    val deliveryStyle: String,
    val text: String = "",
)

data class RouteFile(
    val format: String,
    val slides: Int? = null,
)

data class NajeRouteCard(
    val type: String,
    val prefill: String,
    val id: String = "",
)

data class RouteGenerateRequest(
    val type: String,
    val endpoint: String,
    val body: JSONObject,
)

/** Per-message router metadata for the subtle params chip and regenerate-with-changes flow. */
data class RouteTurnInfo(
    val route: NajeRoute,
    val prompt: String,
    val carriedFiles: JSONArray? = null,
)

fun routeCardsToJson(cards: List<NajeRouteCard>): JSONArray = JSONArray().apply {
    cards.filter { it.type in NajeRoute.CARD_TYPES }.take(2).forEach { card ->
        put(JSONObject().apply {
            if (card.id.isNotBlank()) put("id", card.id.take(128))
            put("type", card.type)
            put("prefill", card.prefill.trim().take(500))
        })
    }
}

fun routeCardsFromJson(json: JSONArray?): List<NajeRouteCard> {
    if (json == null) return emptyList()
    val out = ArrayList<NajeRouteCard>(2)
    for (i in 0 until json.length()) {
        if (out.size >= 2) break
        val o = json.optJSONObject(i) ?: continue
        val type = (o.opt("type") as? String)?.takeIf { it in NajeRoute.CARD_TYPES } ?: continue
        out.add(NajeRouteCard(
            type = type,
            prefill = NajeRoute.cleanText(o.opt("prefill"), 500),
            id = NajeRoute.cleanText(o.opt("id"), 128),
        ))
    }
    return out
}

fun routeTurnInfoToJson(info: RouteTurnInfo): JSONObject? {
    val r = info.route
    if (!r.handoff) return null
    val routeObj = JSONObject()
        .put("v", 1)
        .put("turnId", r.turnId)
        .put("intent", r.intent)
        .put("confidence", r.confidence)
        .put("source", r.source)
        .put("handoff", true)
        .put("needsSearch", r.needsSearch)
        .put("asksCapabilities", r.asksCapabilities)
    r.thinking?.let { routeObj.put("thinking", it) }
    r.image?.let { img ->
        routeObj.put("image", JSONObject()
            .put("action", img.action)
            .put("tier", img.tier)
            .put("quality", img.quality)
            .put("aspectRatio", img.aspectRatio)
            .put("transparent", img.transparent)
            .put("count", img.count))
    }
    r.video?.let { vid ->
        routeObj.put("video", JSONObject()
            .put("tier", vid.tier)
            .put("durationSec", vid.durationSec)
            .put("resolution", vid.resolution)
            .put("aspectRatio", vid.aspectRatio))
    }
    r.voice?.let { vc ->
        routeObj.put("voice", JSONObject()
            .put("tier", vc.tier)
            .put("voice", vc.voice)
            .put("mode", vc.mode)
            .put("dialect", vc.dialect)
            .put("deliveryStyle", vc.deliveryStyle)
            .put("text", vc.text.take(5000)))
    }
    r.file?.let { f ->
        routeObj.put("file", JSONObject()
            .put("format", f.format)
            .apply { if (f.slides != null) put("slides", f.slides) })
    }
    return JSONObject()
        .put("najeRoute", routeObj)
        .put("prompt", info.prompt.take(2000))
}

fun routeTurnInfoFromJson(json: JSONObject?): RouteTurnInfo? {
    json ?: return null
    val route = NajeRoute.parse(json) ?: return null
    if (!route.handoff) return null
    return RouteTurnInfo(route = route, prompt = NajeRoute.cleanText(json.opt("prompt"), 2000))
}
