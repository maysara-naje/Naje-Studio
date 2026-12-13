package com.qelva.naje

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/**
 * Image/video composer controls, ported 1:1 from the web (NajeModelTierSelector.tsx, NajeImageQualitySelector.tsx,
 * chat/NajeVideoCardsToolbar.tsx, Chat.tsx cost estimate, hooks/usePricingConfig.ts defaults). Underlying model names
 * that the web hints carry (e.g. "(nano-banana-2)", "veo-3.1-lite") are intentionally dropped.
 */
private fun L(ar: String, en: String) = if (Lang.en) en else ar

object UserTier { var rank by mutableStateOf(0); var known by mutableStateOf(false)
    /** users/{uid}.hasRecharged / isAdmin (Chat.tsx handleSend first-recharge gate). Trusted only after a successful read. */
    var hasRecharged by mutableStateOf(false); var isAdmin by mutableStateOf(false); var rechargeKnown by mutableStateOf(false)
    suspend fun load() { val u = Backend.uid ?: return; runCatching { val d = Backend.fsGet("users", u); rank = d.optInt("highestPurchasedTier", 0)
        hasRecharged = d.optBoolean("hasRecharged", false); isAdmin = d.optBoolean("isAdmin", false); rechargeKnown = true
        d.optJSONArray("specialistPlans")?.let { a -> BrandAccess.specialist = (0 until a.length()).map { a.optString(it) } } }; known = true } }

/**
 * Chat.tsx handleSend first-recharge check: until the first successful top-up, video (all), image Pro (`nova`/`pro`),
 * text `max` and ui `max` are refused before sending (server.ts enforces the same with HTTP 400).
 * Returns the refusal text, or null when the send may go ahead. Unknown state never blocks (the server still guards).
 */
fun firstTopupBlock(type: String, st: GenSettings, imageModelOverride: String? = null): String? {
    if (UserFlags.admin || UserTier.isAdmin || !UserTier.rechargeKnown || UserTier.hasRecharged) return null
    val kind = when {
        type == "video" -> "video"
        type == "image" && (imageModelOverride ?: st.imageModel).let { it == "nova" || it == "pro" || it == "ultra" } -> "image"
        type == "text" && st.textTier == "max" -> "text"
        type == "ui" && st.uiTier == "max" -> "ui"
        else -> return null
    }
    return firstTopupText(kind)
}

/** chatui.videoNeedsTopup / imageProNeedsTopup / textMaxNeedsTopup / uiMaxNeedsTopup (Levantine). */
fun firstTopupText(kind: String): String = when (kind) {
    "video" -> L("إنشاء الفيديو (العادي و Pro) بيشتغل بس بعد أول عملية شحن رصيد ناجحة. اشحن رصيدك لتفعّل محرك الفيديو.",
        "Video generation (standard and Pro) unlocks after your first successful top-up. Add points to enable the video engine.")
    "image" -> L("نماذج الصور الاحترافية (Naje Imagine Pro و Ultra) بتشتغل بس بعد أول عملية شحن رصيد ناجحة. فيك تبدّل للنموذج العادي أو تشحن رصيدك.",
        "Naje Imagine Pro and Ultra are available only after your first successful top-up. Switch to the standard model or add points.")
    "ui" -> L("نموذج Naje Max لإنشاء الواجهات بيشتغل بس بعد أول عملية شحن رصيد ناجحة. فيك تختار Naje Core/Lite أو تشحن رصيدك لتفعّل Max.",
        "Naje Max for interface generation unlocks after your first successful top-up. Choose Naje Core/Lite or add points to enable Max.")
    else -> L("نموذج Naje Max للدردشة النصية بيشتغل بس بعد أول عملية شحن رصيد ناجحة. فيك تختار Naje Core/Lite أو تشحن رصيدك لتفعّل Max.",
        "Naje Max for text chat unlocks after your first successful top-up. Choose Naje Core/Lite or add points to enable Max.")
}

/** server.ts HTTP 400 first-recharge refusal (Arabic text, or an English equivalent). */
fun isFirstTopupError(msg: String?): Boolean = msg != null && (msg.contains("أول عملية شحن") || msg.contains("first successful top-up", ignoreCase = true))

/** Thread card for a first-recharge refusal: the message + «اشحن رصيدك» (InsufficientCard), no numbers. */
fun firstTopupCard(text: String): Insufficient = Insufficient(0.0, 0.0, true, false, 0.0, null, "first_topup", text, text)
val TIER_NAME = mapOf(1 to "Naje Lite", 2 to "Naje Core", 3 to "Naje Pro", 4 to "Naje Ultra")
/** Plan id matching a gate tier, used to focus the plans screen from an upgrade card. */
fun tierPlanId(need: Int): String = when (need) { 1 -> "lite"; 2 -> "core"; 3 -> "pro"; else -> "ultra" }
/** image: standard→Lite(1), hd 2K→Core(2), ultra 4K→Pro(3). video: 720p→1, 1080p→2, 4k→3; seconds: ≤10→1, ≤20→2, ≤30→3, 40→4 */
fun needImage(q: String) = when (q) { "ultra" -> 3; "hd" -> 2; else -> 0 }
/** Robust duration parse: accepts "10", "10s", "00:10" without silently collapsing to a wrong smaller value. */
fun videoSecs(s: String): Int? = s.filter { it.isDigit() }.toIntOrNull()
fun needVideo(sec: Int, res: String): Int = needVideo(sec, res, null)
fun needVideo(sec: Int, res: String, model: String?): Int = maxOf(
    when (res) { "4k" -> 3; "1080p" -> 2; else -> 0 },
    when { sec > 30 -> 4; sec > 20 -> 3; sec > 10 -> 2; else -> 0 },
    when (model?.lowercase(java.util.Locale.US)) {
        "core" -> 2
        "veo-pro", "pro" -> 3
        "veo-ultra", "ultra" -> 4
        else -> 0
    },
)
fun locked(need: Int) = !UserFlags.admin && need > 0 && need > UserTier.rank
/** Gate a video-model switch on the target state's tier (model + normalized dur/res). Shows PayGate and returns false when locked. */
fun trySetVideoModel(st: GenSettings, v: String): Boolean {
    val tmpRes = if (v == "veo") "720p" else st.videoRes
    val tmpDur = if (st.videoDur in videoDursFor(v)) st.videoDur else when (v) { "veo" -> "4"; "core" -> "5"; "veo-pro" -> "10"; "veo-ultra" -> "40"; else -> "5" }
    val sec = videoSecs(tmpDur) ?: return false
    val need = needVideo(sec, tmpRes, v)
    if (locked(need)) { PayGate.show = true; return false }
    st.videoModel = v; normalizeVideo(st); PayGate.show = false; return true
}

object GenPricing {
    var cfg by mutableStateOf<JSONObject?>(null)
    private var loadedOnce = false
    private val loadMutex = kotlinx.coroutines.sync.Mutex()

    fun defaultConfig(): JSONObject = JSONObject()
        .put("image", JSONObject()
            .put("liteBase", 0.84)
            .put("liteEdit", 0.84)
            .put("base", 1.675)
            .put("edit", 1.675)
            .put("proBase", 3.35)
            .put("proEdit", 3.35)
            .put("imageAddon", 0.014)
            .put("qualityMultiplier", JSONObject().put("standard", 1.0).put("hd", 1.5075).put("ultra", 2.2537))
            .put("proQualityMultiplier", JSONObject().put("standard", 1.0).put("hd", 1.0).put("ultra", 1.791)))
        .put("video", JSONObject()
            .put("perSecond", 0.05 / 0.7 / 0.10)
            .put("editMultiplier", 1.0)
            .put("imageAddon", 0.014)
            .put("resolutionMultiplier", JSONObject().put("720p", 1.0).put("1080p", 0.08 / 0.05))
            .put("omniPerSecond", JSONObject().put("360p", 0.0232 / 0.7 / 0.10).put("720p", 0.0695 / 0.7 / 0.10).put("1080p", 0.1043 / 0.7 / 0.10).put("4k", 0.2085 / 0.7 / 0.10)))
        .put("document", JSONObject()
            .put("a4PerPage", 0.15)
            .put("a5PerPage", 0.10)
            .put("pdf_per_slide", 0.20)
            .put("pptx_bracket1_max", 10)
            .put("pptx_bracket1_cost", 3)
            .put("pptx_bracket2_cost", 6)
            .put("word_bracket1_max", 5)
            .put("word_bracket1_cost", 2)
            .put("word_bracket2_cost", 4))
        .put("ui", JSONObject()
            .put("perGeneration", 1.0)
            .put("editMultiplier", 0.5)
            .put("tierMultiplier", JSONObject().put("lite", 0.6).put("core", 1.0).put("max", 2.0)))
        .put("voice", JSONObject()
            .put("costPerAudioSecond", 0.0125)
            .put("estimatedWordsPerMinute", 140)
            .put("minCost", 0.05)
            .put("pointsPerCharacter", 0.001)
            .put("pointsPerCharacterPro", 0.001))
        .put("agent", JSONObject())
        .put("najeAd", JSONObject()
            .put("enabled", true)
            .put("pointsRatePerSecond", 0.0695 / 0.7 / 0.10)
            .put("durationOptionsSec", org.json.JSONArray(listOf(10, 20, 30, 40)))
            .put("maxShotsPerVideo", 1)
            .put("defaultModelEndpointId", "video_omni")
            .put("resolutionMultiplier", JSONObject().put("360p", 0.3333).put("720p", 1.0).put("1080p", 1.5).put("4k", 3.0))
            .put("editMultiplier", 1.0))
        .put("najeIdent", JSONObject()
            .put("enabled", true)
            .put("pointsRatePerSecond", 0.0695 / 0.7 / 0.10)
            .put("durationOptionsSec", org.json.JSONArray(listOf(5, 10)))
            .put("resolutionMultiplier", JSONObject().put("360p", 0.3333).put("720p", 1.0).put("1080p", 1.5).put("4k", 3.0))
            .put("fullPackDiscountPercent", 15)
            .put("stingerBasePoints", 5)
            .put("logoRevealBasePoints", 10)
            .put("modelEndpointId", "naje-video-studio"))
        .put("najeCv", JSONObject()
            .put("enabled", true)
            .put("baseDossierCost", 8)
            .put("coverLetterCost", 4)
            .put("linkedInOptimizationCost", 5)
            .put("interviewPrepCost", 6)
            .put("bilingualAddonCost", 3)
            .put("portfolioWebCost", 5)
            .put("docxExportCost", 1)
            .put("maxRevisionsIncluded", 3))
        .put("najePrompt", JSONObject()
            .put("enabled", true)
            .put("promptOptimizationCost", 2)
            .put("fewShotDatasetCost", 5)
            .put("multiModelAdapterCost", 3)
            .put("chainOfThoughtCost", 4))
        .put("creativeStudio", JSONObject()
            .put("enabled", true)
            .put("socialMediaPostCost", 4)
            .put("marketingFlyerCost", 6)
            .put("brandKitBundleCost", 12)
            .put("bannerAdCost", 5)
            .put("vectorExportAddon", 2))
        .put("najeDeveloper", JSONObject()
            .put("enabled", true)
            .put("codeProjectCost", 10)
            .put("securityAuditCost", 4)
            .put("repoAnalysisCost", 8)
            .put("dockerCiGenCost", 3))

    private fun mergeJsonObj(base: JSONObject, over: JSONObject?): JSONObject {
        val out = JSONObject(base.toString())
        if (over == null) return out
        over.keys().forEach { k ->
            val ov = over.opt(k)
            val bv = out.optJSONObject(k)
            if (bv != null && ov is JSONObject) out.put(k, mergeJsonObj(bv, ov))
            else if (ov != null && ov !== JSONObject.NULL) out.put(k, ov)
        }
        return out
    }

    fun mergeWithDefaults(raw: JSONObject?): JSONObject = mergeJsonObj(defaultConfig(), raw)

    suspend fun load(force: Boolean = false) {
        if (!UserTier.known) UserTier.load()
        if (!force && loadedOnce && cfg != null) return
        loadMutex.lock()
        try {
            if (!force && loadedOnce && cfg != null) return
            runCatching {
                val remote = JSONObject(Backend.getRaw("/api/pricing/current"))
                cfg = mergeWithDefaults(remote)
                loadedOnce = true
            }.onFailure {
                if (cfg == null) cfg = defaultConfig()
            }
        } finally {
            loadMutex.unlock()
        }
    }

    suspend fun refresh() = load(force = true)

    suspend fun fetchCachedJson(force: Boolean = false): String {
        load(force = force)
        return (cfg ?: defaultConfig()).toString()
    }

    private fun d(sec: String, k: String, def: Double) = cfg?.optJSONObject(sec)?.optDouble(k, def)?.takeIf { !it.isNaN() } ?: def
    private fun dd(sec: String, o: String, k: String, def: Double) = cfg?.optJSONObject(sec)?.optJSONObject(o)?.optDouble(k, def)?.takeIf { !it.isNaN() } ?: def
    private fun ceilUp2(v: Double): Double = kotlin.math.ceil(v * 100.0 - 1e-6) / 100.0

    private fun imgTier(model: String?): String = when (model.orEmpty().lowercase(java.util.Locale.US)) {
        "lite", "fast", "image_lite", "image_fast" -> "lite"
        "nova", "pro", "image_pro", "image_hd" -> "pro"
        "ultra", "image_ultra", "imagine-ultra", "naje-imagine-ultra" -> "ultra"
        else -> "core"
    }

    /** Legacy Lite ids ("fast", "image_lite", …) price as Lite — chips, labels and quality gates must treat them as Lite too. */
    fun isLiteImageModel(m: String?) = imgTier(m) == "lite"

    private fun imgQualityKey(q: String?): String = when (q.orEmpty().lowercase(java.util.Locale.US)) {
        "ultra", "4k" -> "ultra"
        "hd", "2k", "high" -> "hd"
        else -> "standard"
    }

    // Canonical defaults (10 pts = $1, 60% margin): liteBase=0.84, base=1.675, proBase=3.35.
    fun imageBase(m: String): Double = when (imgTier(m)) {
        "lite" -> d("image", "liteBase", 0.84)
        "pro" -> d("image", "proBase", 3.35)
        // Naje Imagine Ultra: official per-image cost x25 (same 60% image margin) = 0.84 / 1.26 / 2.83.
        "ultra" -> d("image", "ultraBase", 0.97)
        else -> d("image", "base", 1.675)
    }

    /** Effective quality multiplier for an image model (server `image.qualityMultiplier` /
     * `image.proQualityMultiplier`, fallback defaults). Used for honest (x..) labels: Pro 2K is x1.0. */
    fun imageQualityMultiplier(m: String, q: String?): Double {
        val tier = imgTier(m)
        val qk = if (tier == "lite") "standard" else imgQualityKey(q)
        return when (tier) {
            "lite" -> 1.0
            "pro" -> when (qk) {
                "ultra" -> dd("image", "proQualityMultiplier", "ultra", 1.791)
                "hd" -> dd("image", "proQualityMultiplier", "hd", 1.0)
                else -> dd("image", "proQualityMultiplier", "standard", 1.0)
            }
            "ultra" -> when (qk) {
                "ultra" -> dd("image", "ultraQualityMultiplier", "ultra", 3.041)
                "hd" -> dd("image", "ultraQualityMultiplier", "hd", 1.433)
                else -> dd("image", "ultraQualityMultiplier", "standard", 1.0)
            }
            else -> when (qk) {
                "ultra" -> dd("image", "qualityMultiplier", "ultra", 2.2537)
                "hd" -> dd("image", "qualityMultiplier", "hd", 1.5075)
                else -> dd("image", "qualityMultiplier", "standard", 1.0)
            }
        }
    }

    /** Exact imageUnitPoints: Lite 1K=0.84 · Core 1K/2K/4K=1.68/2.53/3.78 · Pro 1K/2K/4K=3.35/3.35/6.0 (rounded up to 0.01). */
    fun imageUnitPoints(m: String, q: String? = "standard", isEdit: Boolean = false): Double {
        val tier = imgTier(m)
        val qk = if (tier == "lite") "standard" else imgQualityKey(q)
        val base = when (tier) {
            "lite" -> if (isEdit) d("image", "liteEdit", d("image", "liteBase", 0.84)) else imageBase("lite")
            "pro" -> if (isEdit) d("image", "proEdit", d("image", "proBase", 3.35)) else imageBase("nova")
            "ultra" -> imageBase("ultra")
            else -> if (isEdit) d("image", "edit", d("image", "base", 1.675)) else imageBase("spectra")
        }
        return ceilUp2(base * imageQualityMultiplier(m, qk))
    }

    fun imagePoints(m: String, q: String): Double = imageUnitPoints(m, q, isEdit = false)

    fun image(st: GenSettings, imgs: Int): Double =
        ceilUp2(imageUnitPoints(st.imageModel, st.imageQuality) + minOf(imgs.coerceAtLeast(0), 3) * d("image", "imageAddon", 0.014))

    /** Video models served by the Omni engine (Core / Pro / Ultra / Naje Video Studio — everything except Veo Lite). */
    fun isOmniVideoModel(model: String?): Boolean {
        val m = model.orEmpty().lowercase(java.util.Locale.US)
        return m != "veo" && m != "lite" && m != "veo-lite" && m != "naje-video-lite" && m != "video_veo_lite"
    }

    private fun normVideoRes(res: String?): String = when (res.orEmpty().lowercase(java.util.Locale.US)) {
        "4k", "2160p" -> "4k"
        "1080p", "1080" -> "1080p"
        "360p", "360" -> "360p"
        else -> "720p"
    }

    /** JS Math.round (half up). kotlin.math.round is half-even (22.5 → 22), which drifts from the site on 15s@1080p etc. */
    private fun jsRound(v: Double): Double = kotlin.math.floor(v + 0.5)

    /** Official USD/s with audio (the default Naje path). User pts/s = official ÷ 0.7 ÷ $0.10 (30% margin). */
    private const val POINT_USD = 0.10
    private const val VIDEO_COST_SHARE = 0.7
    private fun videoPtsFromUsd(usd: Double) = usd / VIDEO_COST_SHARE / POINT_USD
    // Core / Pro / Ultra / Studio share one Omni 1.2 official table. Chips are pre-hold estimates;
    // the server settles the real token cost ÷ 0.7 (falling back to these rates if usage is missing).
    // Fallback pts/s only: the live /api/pricing/current values (video.perSecond, video.omniPerSecond,
    // video.resolutionMultiplier) always win when loaded.
    private val VEO_LITE_PTS_720 = videoPtsFromUsd(0.05)
    private val VEO_LITE_MULT_1080 = 0.08 / 0.05
    private val OMNI_PTS = mapOf("360p" to videoPtsFromUsd(0.0232), "720p" to videoPtsFromUsd(0.0695),
        "1080p" to videoPtsFromUsd(0.1043), "4k" to videoPtsFromUsd(0.2085))

    /** Server video.omniPerSecond[res] (pts/s), falling back to the Omni 1.2 table above. */
    private fun omniRate(res: String): Double {
        val key = normVideoRes(res)
        return dd("video", "omniPerSecond", key, OMNI_PTS[key] ?: 1.0)
    }

    /** Server video.perSecond (Lite 720p base, pts/s) times video.resolutionMultiplier for 1080p. */
    private fun veoLiteRate(res: String): Double {
        val base = d("video", "perSecond", VEO_LITE_PTS_720)
        return if (normVideoRes(res) == "1080p") base * dd("video", "resolutionMultiplier", "1080p", VEO_LITE_MULT_1080) else base
    }

    /** exactCost.ts videoPointsPerSecondRaw: official USD/s ÷ 0.7 ÷ $0.10, every video model. */
    fun videoPerSecond(model: String, res: String): Double =
        if (isOmniVideoModel(model)) omniRate(res) else veoLiteRate(res)

    /**
     * exactCost.ts videoPoints: seconds × official ÷ 0.7, rounded up to 0.01 pt (min 0.01).
     * An edit is a new generation of the same length (no edit multiplier).
     */
    @Suppress("UNUSED_PARAMETER")
    fun videoJobPoints(model: String, durationSec: Double, res: String, isEdit: Boolean = false): Double {
        val sec = maxOf(1.0, if (durationSec.isNaN()) 0.0 else durationSec)
        return maxOf(0.01, kotlin.math.ceil(sec * videoPerSecond(model, res) * 100.0 - 1e-9) / 100.0)
    }

    /** Chat.tsx getCalculatedCost (video): default length 4s Lite / 10s Core·Pro·Ultra / 5s other; + min(refs, 3) × 0.014. */
    fun video(st: GenSettings, imgs: Int): Double {
        val isVeo = st.videoModel == "veo"
        val long = st.videoModel == "core" || st.videoModel == "veo-pro" || st.videoModel == "veo-ultra"
        val sec = st.videoDur.toDoubleOrNull()?.takeIf { it > 0 } ?: if (isVeo) 4.0 else if (long) 10.0 else 5.0
        val jobPts = videoJobPoints(st.videoModel, sec, st.videoRes)
        val addon = minOf(imgs.coerceAtLeast(0), 3) * d("video", "imageAddon", d("image", "imageAddon", 0.014))
        return jsRound((jobPts + addon) * 100.0) / 100.0
    }

    /**
     * exactCost.ts ttsPoints(chars) through the cost engine (TTS: $1/1M text in, $20/1M audio out, 25 audio tok/s,
     * 25 pts per $1): each line rounded up to 0.001 pt, the job rounded up to 0.01 pt, minimum 0.01.
     * Every constant is tunable from /api/pricing/current `voice` (voice.charsPerToken,
     * voice.audioTokensPerSecond, voice.textUsdPer1M, voice.audioUsdPer1M, voice.pointsPerUsd); the
     * numbers below are fallback defaults only.
     */
    fun ttsPoints(textChars: Int, seconds: Double? = null): Double {
        val chars = maxOf(0, textChars)
        val s = seconds ?: maxOf(1.0, chars / 14.0)
        val inTok = kotlin.math.ceil(chars / d("voice", "charsPerToken", 3.2))
        val outAud = kotlin.math.ceil(s * d("voice", "audioTokensPerSecond", 25.0))
        val ppu = d("voice", "pointsPerUsd", 25.0)
        val textUsdPer1M = d("voice", "textUsdPer1M", 1.0)
        val audioUsdPer1M = d("voice", "audioUsdPer1M", 20.0)
        fun mp(usd: Double) = if (usd <= 0) 0.0 else kotlin.math.ceil(usd * ppu * 1000.0 - 1e-9)
        val raw = mp(inTok * textUsdPer1M / 1e6) + mp(outAud * audioUsdPer1M / 1e6)
        if (raw <= 0) return 0.0
        return maxOf(10.0, kotlin.math.ceil(raw / 10.0 - 1e-9) * 10.0) / 1000.0
    }

    /** Prices show only once the server config is in (preview shows sample config); the defaults below are for estimates, never for display. */
    fun docUnitRate(paperSize: String): Double =
        if (paperSize == "a5") d("document", "a5PerPage", 0.10) else d("document", "a4PerPage", 0.15)

    fun docSlideRate(): Double = d("document", "pdf_per_slide", 0.20)

    fun document(docType: String, paperSize: String, pagesCount: Int, slidesCount: Int = 8): Double = when (docType) {
        "pdf_doc", "docx" -> jsRound(pagesCount * docUnitRate(paperSize) * 100.0) / 100.0
        "pptx", "pdf_slides" -> jsRound(slidesCount * docSlideRate() * 100.0) / 100.0
        else -> 0.0
    }

    fun spokenTextFromVoiceScript(script: String): String =
        if (script.isEmpty()) "" else script.split('\n').joinToString(" ") { line ->
            val idx = line.indexOf(':')
            if (idx >= 0) line.substring(idx + 1) else line
        }

    fun countBillableVoiceChars(text: String): Int =
        if (text.isEmpty()) 0 else text.replace(Regex("\\s+"), " ").trim().length

    fun voice(script: String): Double {
        val chars = countBillableVoiceChars(spokenTextFromVoiceScript(script))
        return ttsPoints(maxOf(1, chars))
    }

    /** Prices show only once the server config is in (preview shows sample config); the defaults below are for estimates, never for display. */
    val live get() = loadedOnce || PreviewFlags.preview
    fun fmtCompact(v: Double): String {
        val r = Math.round(v * 1000.0) / 1000.0
        return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
    }
    fun fmtPer(v: Double) = fmt(v).ifBlank { null }?.let { it + if (Lang.en) "/s" else "/ث" }.orEmpty()
    fun fmt(v: Double): String { if (!live) return ""; val r = Math.round(v * 100) / 100.0; val n = if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
        return if (Lang.en) "$n ${if (r == 1.0) "point" else "points"}" else "$n " + when { r == 1.0 -> "نقطة"; r % 1.0 == 0.0 && r in 2.0..10.0 -> "نقاط"; else -> "نقطة" } }
    fun costCaption(estimate: Boolean) = if (estimate) L("تقدير التكلفة:", "Estimated cost:") else L("التكلفة الفورية:", "Instant cost:")
    fun fmtVideo(v: Double, model: String): String {
        val s = fmt(v)
        return if (s.isNotEmpty() && isOmniVideoModel(model)) "≈ $s" else s
    }
    fun fmtCompactVideo(v: Double, model: String): String {
        val s = fmtCompact(v)
        return if (isOmniVideoModel(model)) "≈ $s" else s
    }
}

/** One-decimal multiplier text for honest (x..) quality labels (1.5075→"1.5", 1.0→"1.0", 2.2537→"2.3"). */
fun qualityMultText(model: String, q: String): String {
    val r = Math.round(GenPricing.imageQualityMultiplier(model, q) * 10) / 10.0
    return "x" + r.toString()
}

/** "from N pts/s" at 720p for a video engine. */
private fun pts(v: Double): String {
    val r = Math.round(v * 1000.0) / 1000.0
    val n = if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
    return if (Lang.en) "$n pt" else "$n نقطة"
}

data class GenModel(val id: String, val name: String, val desc: String, val badges: List<String>, val icon: ImageVector)
val IMAGE_GEN_MODELS get() = listOf(
    GenModel("lite", "Naje Image Lite", L("فائق السرعة (1K)", "Ultra Fast (1K)"), listOf(pts(GenPricing.imageBase("lite"))), Icons.Outlined.Bolt),
    GenModel("spectra", "Naje Image Spectra", L("المتوازن الافتراضي", "Balanced (Default)"), listOf(pts(GenPricing.imageBase("spectra"))), Icons.Outlined.AutoAwesome),
    GenModel("nova", "Naje Image Pro", L("أقصى دقة سينمائية", "Pro Cinematic Fidelity"), listOf(pts(GenPricing.imageBase("nova"))), Icons.Outlined.Diamond),
    GenModel("ultra", "Naje Imagine Ultra", L("الأقوى: حتى 8K، شفاف، طبقات، فرشاة، SVG", "Strongest: up to 8K, transparent, layers, brush, SVG"), listOf(pts(GenPricing.imageBase("ultra"))), Icons.Outlined.Stars))
val VIDEO_GEN_MODELS get() = listOf(
    GenModel("veo", "Naje Video Lite", L("فائق السرعة · دقة 720p (4، 6، 8 ثوانٍ)", "Ultra Fast · 720p (4, 6, 8s)"), emptyList(), Icons.Outlined.PlayCircleOutline),
    GenModel("core", "Naje Video Core", L("المتوازن الافتراضي · حتى 15 ثانية", "Balanced · Up to 15s"), emptyList(), Icons.Outlined.HighQuality),
    GenModel("veo-pro", "Naje Video Pro", L("احترافي سينمائي · 10، 20، 30 ثانية", "Pro Cinematic · 10, 20, 30s"), emptyList(), Icons.Outlined.Videocam),
    GenModel("veo-ultra", "Naje Video Ultra", L("أقصى وضوح ومدى · 40 ثانية كاملة", "Maximum Length · Full 40s"), emptyList(), Icons.Outlined.Stars))

/** NajeVideoCardsToolbar rules */
fun videoResFor(m: String) = if (m == "veo") listOf("720p" to "720p HD") else listOf("720p" to "720p HD", "1080p" to "1080p Full HD", "4k" to "4K Ultra HD", "360p" to "360p SD")
/** Native clip lengths, matching the website selectors. Locks follow needVideo. */
fun videoDursFor(m: String) = when (m) { "veo" -> listOf("4", "6", "8", "11", "13", "15"); "core" -> (3..15).map { "$it" }; "veo-pro" -> listOf("10", "20", "30"); "veo-ultra" -> listOf("40"); else -> listOf("5", "10") }
fun normalizeVideo(st: GenSettings) {
    if (st.videoModel == "veo") st.videoRes = "720p"
    if (st.videoDur !in videoDursFor(st.videoModel)) st.videoDur = when (st.videoModel) { "veo" -> "4"; "core" -> "5"; "veo-pro" -> "10"; "veo-ultra" -> "40"; else -> "5" }
    if (st.videoAspect !in listOf("16:9", "9:16")) st.videoAspect = "16:9"
}
val IMAGE_ASPECT_IDS = listOf("1:1", "16:9", "9:16", "4:3", "3:4", "21:9", "4:5", "5:4")
/** Mirrors server VIDEO_TIER_LIMITS: Lite 10s/720p · Core 20s/1080p · Pro 30s/4K · Ultra 40s/4K */
fun tierForVideo(sec: Int, res: String): String? = when { sec > 30 -> "Naje Ultra"; sec > 20 || res == "4k" -> "Naje Pro"; sec > 10 || res == "1080p" -> "Naje Core"; else -> null }
fun durLabel(s: String) = if (Lang.en) "$s s" else "$s " + (if ((s.toIntOrNull() ?: 0) in 3..10) "ثوانٍ" else "ثانية")

/** Composer toolbar chips (site order): quality · model · aspect. Duration lives in the quality sheet for video. */
fun genChips(type: String, st: GenSettings): List<Pair<String, String>> = when (type) {
    "image" -> listOf(
        "quality" to when {
            st.imageQuality == "ultra" && !GenPricing.isLiteImageModel(st.imageModel) -> "4K Ultra"
            st.imageQuality == "hd" && !GenPricing.isLiteImageModel(st.imageModel) -> "2K HD"
            else -> "1K"
        },
        "model" to when (st.imageModel) { "lite" -> "Lite"; "nova" -> "Pro"; "ultra" -> "Ultra"; else -> "Spectra" },
        "aspect" to st.aspect)
    "video" -> listOf(
        "aspect" to st.videoAspect,
        "duration" to (st.videoDur + if (Lang.en) "s" else "ث"),
        "quality" to (if (st.videoModel == "veo") "720p" else st.videoRes),
        "model" to (VIDEO_GEN_MODELS.firstOrNull { it.id == st.videoModel }?.name ?: VIDEO_GEN_MODELS.first().name))
    "voice" -> listOf(
        "voice" to ("Naje Voice " + (if (st.voiceTier == "pro") "Pro" else "Core") + " (" + (if (st.voiceMode == "dual") L("صوتان", "Two voices") else (VOICES.firstOrNull { it.id == st.voice }?.ar ?: st.voice)) + ")"))
    else -> emptyList() }

/** Anchored above the composer, like the site: a floating card that grows up from the chip row. */
internal class AboveAnchor(val gap: Int) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize, layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize) =
        androidx.compose.ui.unit.IntOffset(anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2, (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(0)) }

@Composable fun GenPopover(kind: String, type: String, st: GenSettings, filesCount: Int = 0, dismiss: () -> Unit) = androidx.compose.ui.window.Popup(popupPositionProvider = AboveAnchor(with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.roundToPx() }), onDismissRequest = dismiss, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
    val img = type == "image"
    val wide = kind == "aspect" || kind == "model" || kind == "voice" || kind == "duration" || (kind == "quality" && img)
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }; val calm = reducedMotion(); LaunchedEffect(Unit) { if (calm) shown.snapTo(1f) else shown.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .78f, stiffness = 320f)) }
    Surface(Modifier.then(if (wide) Modifier.fillMaxWidth(.92f) else Modifier.width(270.dp)).heightIn(max = 460.dp).graphicsLayerCompat(shown.value.coerceIn(0f, 1f), .96f + .04f * shown.value), shape = RoundedCornerShape(16.dp), color = if (IsDark) androidx.compose.ui.graphics.Color(0xFF12141C) else androidx.compose.ui.graphics.Color.White, border = BorderStroke(1.dp, if (IsDark) androidx.compose.ui.graphics.Color(0xFF27272A) else androidx.compose.ui.graphics.Color(0xE6E4E4E7)), shadowElevation = if (IsDark) 0.dp else 16.dp) {
        GenPanelContent(kind, type, st, filesCount, dismiss)
    }
}

/** Website settings boxes (Image/Video/Voice settings panels): labeled selects, not a chip wall. */
@Composable fun MediaDock(type: String, st: GenSettings) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFFF4F4F5).copy(alpha = if (IsDark) 0.06f else 1f) else androidx.compose.ui.graphics.Color(0xFFF4F4F5)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (type) {
            "image" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        DockBox(L("النموذج", "Model"), IMAGE_GEN_MODELS.firstOrNull { it.id == st.imageModel }?.name ?: IMAGE_GEN_MODELS.first().name, IMAGE_GEN_MODELS.map { it.id to it.name }) { id -> st.imageModel = id; if (GenPricing.isLiteImageModel(id)) st.imageQuality = "standard" }
                    }
                    Box(Modifier.weight(1f)) {
                        // 4K Ultra is a Spectra/Pro quality (GenPricing qualityMultiplier); Lite stays 1K-only.
                        // The (x..) suffix is the real GenPricing multiplier — Pro 2K is x1.0, not x1.5.
                        val qs = if (GenPricing.isLiteImageModel(st.imageModel)) {
                            listOf("standard" to "Standard 1K (${qualityMultText("lite", "standard")})")
                        } else listOf(
                                "standard" to "Standard 1K (${qualityMultText(st.imageModel, "standard")})",
                                "hd" to "HD 2K (${qualityMultText(st.imageModel, "hd")})",
                                "ultra" to "Ultra 4K (${qualityMultText(st.imageModel, "ultra")})")
                        DockBox(L("الجودة", "Quality"), qs.firstOrNull { it.first == st.imageQuality }?.second ?: st.imageQuality, qs) { q -> val need = needImage(if (q == "ultra") "ultra" else if (q == "hd") "hd" else "standard"); if (locked(need)) PayGate.show = true else st.imageQuality = q }
                    }
                }
                val presets = listOf("" to L("أبعاد مخصّصة", "Custom aspect")) + WEB_IMAGE_PRESETS
                DockBox(L("الأبعاد", "Dimensions"), presets.firstOrNull { it.first == st.imagePreset }?.second ?: L("أبعاد مخصّصة", "Custom aspect"), presets) { id ->
                    st.imagePreset = id
                    WEB_PRESET_RATIO[id]?.let { st.aspect = it }
                }
                if (st.imagePreset.isEmpty()) DockBox(L("نسبة العرض", "Aspect ratio"), st.aspect, IMAGE_ASPECT_IDS.map { it to it }) { st.aspect = it }
                if (st.imageModel == "ultra") UltraToolsEntry(st.aspect)
            }
            "video" -> {
                val models = listOf("veo" to "Naje Video Lite", "core" to "Naje Video Core", "veo-pro" to "Naje Video Pro (10-30s)", "veo-ultra" to "Naje Video Ultra (40s)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Switching engine resets length/resolution via normalizeVideo — that auto-change must
                    // pass the tier lock first (e.g. Ultra 40s needs Naje Ultra), or the model stays put.
                    Box(Modifier.weight(1f)) { DockBox(L("النموذج", "Model"), models.firstOrNull { it.first == st.videoModel }?.second ?: models.first().second, models) { id -> trySetVideoModel(st, id) } }
                    Box(Modifier.weight(1f)) { DockBox(L("الدقة", "Resolution"), videoResFor(st.videoModel).firstOrNull { it.first == st.videoRes }?.second ?: st.videoRes, videoResFor(st.videoModel)) { id -> val sec = videoSecs(st.videoDur) ?: 4; val need = needVideo(sec, id, st.videoModel); if (locked(need)) PayGate.show = true else st.videoRes = id } }
                }
                val durs = videoDursFor(st.videoModel).map { d -> d to durLabel(d) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { DockBox(L("المدة", "Duration"), durs.firstOrNull { it.first == st.videoDur }?.second ?: durLabel(st.videoDur), durs) { d -> val sec = videoSecs(d) ?: run { PayGate.show = true; return@DockBox }; val need = needVideo(sec, st.videoRes, st.videoModel); if (locked(need)) PayGate.show = true else st.videoDur = d } }
                    Box(Modifier.weight(1f)) { DockBox(L("الإطار", "Frame"), if (st.videoAspect == "9:16") L("طولي", "Portrait") else L("عرضي", "Landscape"), listOf("16:9" to L("عرضي", "Landscape"), "9:16" to L("طولي", "Portrait"))) { st.videoAspect = it } }
                }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seg(listOf("core" to "Core", "pro" to "Pro"), st.voiceTier) { st.voiceTier = it }
                    Seg(listOf("single" to L("صوت واحد", "One voice"), "dual" to L("حوار", "Dialogue")), st.voiceMode) { st.voiceMode = it }
                }
                val voices = VOICES.map { it.id to "${it.ar} · ${it.tone}" }
                if (st.voiceMode == "single") {
                    DockBox(L("الصوت", "Voice"), voices.firstOrNull { it.first == st.voice }?.second ?: st.voice, voices) { st.voice = it }
                } else {
                    OutlinedTextField(st.spk1Name, { st.spk1Name = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(L("المتحدّث الأول", "Speaker 1")) }, shape = RoundedCornerShape(12.dp))
                    DockBox(L("صوت الأول", "Voice 1"), voices.firstOrNull { it.first == st.spk1 }?.second ?: st.spk1, voices) { st.spk1 = it }
                    OutlinedTextField(st.spk2Name, { st.spk2Name = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(L("المتحدّث الثاني", "Speaker 2")) }, shape = RoundedCornerShape(12.dp))
                    DockBox(L("صوت الثاني", "Voice 2"), voices.firstOrNull { it.first == st.spk2 }?.second ?: st.spk2, voices) { st.spk2 = it }
                }
                DockBox(L("الأداء", "Delivery"), DELIVERY.firstOrNull { it.id == st.delivery }?.label ?: st.delivery, DELIVERY.map { it.id to it.label }) { st.delivery = it }
            }
        }
    }
}

// internal for the preset/aspect consistency unit test.
internal val WEB_IMAGE_PRESETS = listOf(
    "fb_cover" to "Facebook Cover (16:9)", "fb_post" to "Facebook Post (1:1)",
    "ig_square" to "Instagram Square (1:1)", "ig_portrait" to "Instagram Portrait (4:5)", "ig_story" to "Instagram Story / Reel (9:16)",
    "tw_post" to "X / Twitter Post (16:9)", "tw_header" to "X / Twitter Header (16:9)",
    "yt_thumb" to "YouTube Thumbnail (16:9)", "yt_cover" to "YouTube Channel Art (16:9)",
    "li_cover" to "LinkedIn Cover (16:9)", "li_post" to "LinkedIn Post (1:1)",
    "sc_story" to "Snapchat Story (9:16)", "tt_video" to "TikTok Video Background (9:16)",
)
// internal for the preset/aspect consistency unit test.
internal val WEB_PRESET_RATIO = mapOf(
    "fb_cover" to "16:9", "fb_post" to "1:1", "ig_square" to "1:1", "ig_portrait" to "4:5", "ig_story" to "9:16",
    "tw_post" to "16:9", "tw_header" to "16:9", "yt_thumb" to "16:9", "yt_cover" to "16:9",
    "li_cover" to "16:9", "li_post" to "1:1", "sc_story" to "9:16", "tt_video" to "9:16",
)

@Composable private fun Seg(opts: List<Pair<String, String>>, cur: String, pick: (String) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF27272A) else androidx.compose.ui.graphics.Color(0xFFE4E4E7)).padding(3.dp)) {
        opts.forEach { (id, label) -> val on = id == cur
            Text(label, Modifier.clip(RoundedCornerShape(9.dp)).background(if (on) Ink else androidx.compose.ui.graphics.Color.Transparent).clickable { pick(id) }.padding(horizontal = 10.dp, vertical = 6.dp),
                color = if (on) MaterialTheme.colorScheme.background else Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable private fun DockBox(label: String, value: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Box(Modifier.padding(top = 4.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF09090B) else androidx.compose.ui.graphics.Color.White).border(1.dp, Line, RoundedCornerShape(12.dp)).clickable { open = true }.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(value, Modifier.weight(1f), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp), tint = Muted)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (id, lab) -> DropdownMenuItem(text = { Text(lab, maxLines = 1) }, onClick = { onPick(id); open = false }) }
            }
        }
    }
}

/** Website Image/Video/Voice settings panel: the details live inside the composer card, not in a floating sheet. */
@Composable fun GenPanelContent(kind: String, type: String, st: GenSettings, filesCount: Int = 0, dismiss: () -> Unit) {
    val img = type == "image"
    fun done() = dismiss()
    Column(Modifier.padding(horizontal = 12.dp).padding(top = 10.dp, bottom = 8.dp).heightIn(max = 440.dp).verticalScroll(rememberScrollState()).animateContentSize()) {
        val (title, badge) = when (kind) {
            "voice" -> L("استوديو الصوت", "Voice studio") to (if (st.voiceTier == "pro") "Pro" else "Core")
            "model" -> (if (type == "voice") L("مستوى الصوت", "Voice tier") else if (img) L("نموذج توليد الصور", "Image Model") else L("نموذج الفيديو", "Video Model")) to ""
            "quality" -> (if (img) L("دقة وجودة الصورة", "Image Quality") else L("دقة وجودة الفيديو", "Video Quality")) to (if (img) "" else if (st.videoModel == "veo") "720p" else st.videoRes)
            "duration" -> L("مدة الفيديو", "Video Duration") to (st.videoDur + if (Lang.en) " s" else " ث")
            else -> (if (img) L("أبعاد ونسب الصورة", "Image Aspect Ratio") else L("أبعاد كادر الفيديو", "Video Aspect Ratio")) to (if (img) st.aspect else st.videoAspect) }
        Row(Modifier.padding(horizontal = 2.dp).padding(bottom = 6.dp).fillMaxWidth().border(width = 0.dp, color = androidx.compose.ui.graphics.Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
            val head = when (kind) {
                "model" -> if (type == "voice") Icons.Outlined.Mic else if (img) Icons.Outlined.AutoAwesome else Icons.Outlined.Movie
                "quality" -> Icons.Outlined.AutoAwesome
                "duration" -> Icons.Outlined.Timer
                "voice" -> Icons.Outlined.Mic
                else -> if (img) Icons.Outlined.Crop else Icons.Outlined.AspectRatio
            }
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(Field), contentAlignment = Alignment.Center) { Icon(head, null, Modifier.size(12.dp), tint = Ink) }
            Text(title, Modifier.padding(start = 6.dp).weight(1f, fill = false), color = Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            if (badge.isNotBlank()) Text(badge, color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(Field).padding(horizontal = 6.dp, vertical = 1.dp))
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = dismiss), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, L("إغلاق", "Close"), Modifier.size(14.dp), tint = Muted) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line.copy(alpha = .45f)))
        Spacer(Modifier.height(8.dp))
        when (kind) {
            "voice" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seg(listOf("core" to "Core", "pro" to "Pro"), st.voiceTier) { st.voiceTier = it }
                    Seg(listOf("single" to L("صوت واحد", "One voice"), "dual" to L("حوار", "Two voices")), st.voiceMode) { st.voiceMode = it }
                }
                val vs = VOICES.map { it.id to it.ar }
                if (st.voiceMode == "single") {
                    DockBox(L("اختيار الصوت", "Voice"), vs.firstOrNull { it.first == st.voice }?.second ?: st.voice, vs) { st.voice = it }
                    TextButton({ playSample(st.voice) }, Modifier.padding(top = 4.dp)) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(L("استماع لعينة", "Preview")) }
                    DockBox(L("أسلوب الأداء", "Delivery"), DELIVERY.firstOrNull { it.id == st.delivery }?.label ?: st.delivery, DELIVERY.map { it.id to it.label }) { st.delivery = it }
                } else {
                    OutlinedTextField(st.spk1Name, { st.spk1Name = it.take(24) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(L("المتحدّث الأول", "Speaker 1")) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    DockBox(L("صوت الأول", "Voice 1"), vs.firstOrNull { it.first == st.spk1 }?.second ?: st.spk1, vs) { st.spk1 = it }
                    TextButton({ playSample(st.spk1) }) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(L("استماع", "Preview")) }
                    OutlinedTextField(st.spk2Name, { st.spk2Name = it.take(24) }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text(L("المتحدّث الثاني", "Speaker 2")) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    DockBox(L("صوت الثاني", "Voice 2"), vs.firstOrNull { it.first == st.spk2 }?.second ?: st.spk2, vs) { st.spk2 = it }
                    TextButton({ playSample(st.spk2) }) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(L("استماع", "Preview")) }
                }
            }
            "model" -> if (type == "voice") {
                listOf("core" to L("صوت طبيعي وسريع", "Natural and fast"), "pro" to L("أداء أغنى", "Richer delivery")).forEach { (id, desc) ->
                    val on = st.voiceTier == id
                    SiteCard(on, { st.voiceTier = id; done() }, Modifier.padding(bottom = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(if (id == "pro") "Naje Voice Pro" else "Naje Voice Core", color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(desc, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp)
                        }
                        if (on) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                    }
                }
            } else (if (img) IMAGE_GEN_MODELS else VIDEO_GEN_MODELS).forEach { m ->
                val on = m.id == (if (img) st.imageModel else st.videoModel)
                SiteCard(on, { if (img) { st.imageModel = m.id; if (GenPricing.isLiteImageModel(m.id)) st.imageQuality = "standard"; done() } else { if (trySetVideoModel(st, m.id)) done() } }, Modifier.padding(bottom = 8.dp)) {
                    Icon(m.icon, null, Modifier.size(18.dp), tint = if (on) MaterialTheme.colorScheme.background else Ink)
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(m.name, color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        Text(m.desc, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp, maxLines = 2)
                    }
                    m.badges.firstOrNull()?.takeIf { it.isNotBlank() }?.let { b ->
                        Text(b, color = if (on) MaterialTheme.colorScheme.background else Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(8.dp)).background(if (on) MaterialTheme.colorScheme.background.copy(alpha = .18f) else Raised).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    if (on) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                }
            }
            "quality" -> if (img) {
                val lite = GenPricing.isLiteImageModel(st.imageModel)
                val sel = if (lite) "standard" else st.imageQuality
                val stdN = qualityMultText(st.imageModel, "standard").removePrefix("x")
                val hdN = qualityMultText(st.imageModel, "hd").removePrefix("x")
                val ultraN = qualityMultText(st.imageModel, "ultra").removePrefix("x")
                SiteCard(sel == "standard", { st.imageQuality = "standard"; done() }) {
                    SiteMark("1K", sel == "standard")
                    Column(Modifier.weight(1f)) {
                        Text("Standard 1K (1024×1024)", color = if (sel == "standard") MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(L("دقة قياسية سريعة وخفيفة (${stdN}x)", "Standard fast 1024px (${stdN}x)"), color = if (sel == "standard") MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp)
                    }
                    if (sel == "standard") Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                }
                if (lite) Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Line, RoundedCornerShape(16.dp)).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, null, Modifier.size(14.dp), tint = Muted)
                        Text("HD 2K (2048×2048)", Modifier.padding(start = 6.dp).weight(1f), color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(L("غير متاح على Lite", "Not on Lite"), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(L("نموذج Lite مخصص لسرعة 1K فقط. قم بالترقية لـ Spectra لتفعيل دقة 2K.", "Lite is restricted to 1K. Upgrade to Spectra for 2K."), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    Text(L("التبديل إلى Naje Image وتفعيل 2K", "Switch to Naje Image & Enable 2K"), color = MaterialTheme.colorScheme.background, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Ink).clickable {
                            val need = needImage("hd")
                            if (locked(need)) PayGate.show = true
                            else { st.imageModel = "spectra"; st.imageQuality = "hd"; done() }
                        }.padding(vertical = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                } else {
                    SiteCard(sel == "hd", { val need = needImage("hd"); if (locked(need)) PayGate.show = true else { st.imageQuality = "hd"; done() } }, Modifier.padding(top = 8.dp)) {
                        SiteMark("2K", sel == "hd")
                        Column(Modifier.weight(1f)) {
                            Text("HD 2K (2048×2048)", color = if (sel == "hd") MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(L("أقصى نقاء وتفاصيل فائقة (${hdN}x)", "Ultra cinematic clarity (${hdN}x)"), color = if (sel == "hd") MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp)
                        }
                        if (sel == "hd") Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                    }
                    SiteCard(sel == "ultra", { val need = needImage("ultra"); if (locked(need)) PayGate.show = true else { st.imageQuality = "ultra"; done() } }, Modifier.padding(top = 8.dp)) {
                        SiteMark("4K", sel == "ultra")
                        Column(Modifier.weight(1f)) {
                            Text("Ultra 4K", color = if (sel == "ultra") MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(L("أعلى دقة سينمائية فائقة (${ultraN}x)", "Maximum cinematic detail (${ultraN}x)"), color = if (sel == "ultra") MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp)
                        }
                        if (sel == "ultra") Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.background)
                    }
                }
            } else {
                val opts = videoResFor(st.videoModel)
                opts.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (id, lbl) ->
                            val on = (if (st.videoModel == "veo") "720p" else st.videoRes) == id
                            val desc = when (id) { "720p" -> L(if (st.videoModel == "veo") "دقة عالية قياسية" else "عالي الدقة", "Standard HD"); "1080p" -> L("وضوح سينمائي فائق", "Full HD"); "4k" -> L("أقصى نقاء", "Ultra HD"); else -> L("سريع وخفيف", "Fast Preview") }
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) Ink else Field).border(1.dp, if (on) Ink else Line, RoundedCornerShape(16.dp)).clickable { val sec = videoSecs(st.videoDur) ?: 4; val need = needVideo(sec, id, st.videoModel); if (locked(need)) PayGate.show = true else { st.videoRes = id; done() } }.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Text(lbl, Modifier.weight(1f), color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace); if (on) Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.background) }
                                Text(desc, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            "duration" -> videoDursFor(st.videoModel).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { d ->
                        val on = st.videoDur == d
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) Ink else Field).border(1.dp, if (on) Ink else Line, RoundedCornerShape(16.dp)).clickable { val sec = videoSecs(d) ?: run { PayGate.show = true; return@clickable }; val need = needVideo(sec, st.videoRes, st.videoModel); if (locked(need)) PayGate.show = true else { st.videoDur = d; done() } }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d, color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = FontFamily.Monospace)
                            Text(if (Lang.en) "seconds" else "ثوانٍ", color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .8f) else Muted, fontSize = 10.sp)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            else -> if (img) {
                AspectRatioLivePreview(
                    aspectRatio = st.aspect,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                AspectRatioPresetGrid(
                    aspectRatio = st.aspect,
                    onSelect = { id -> st.aspect = id; st.imagePreset = ""; done() },
                )
            } else listOf(
                "16:9" to L("عرضي (شاشة كاملة)", "Widescreen (Landscape)") to L("يوتيوب، حواسيب، عروض تقديمية", "YouTube, Desktop, TV"),
                "9:16" to L("طولي (ستوري وريلز)", "Vertical (Story & Reels)") to L("تيك توك، إنستغرام، سناب شات", "TikTok, Reels, Shorts")
            ).forEach { (pair, desc) ->
                val (id, name) = pair
                val on = st.videoAspect == id
                SiteCard(on, { st.videoAspect = id; done() }, Modifier.padding(bottom = 8.dp)) {
                    Icon(if (id == "9:16") Icons.Outlined.Smartphone else Icons.Outlined.Monitor, null, Modifier.size(18.dp), tint = if (on) MaterialTheme.colorScheme.background else Ink)
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text("$id  $name", color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        Text(desc, color = if (on) MaterialTheme.colorScheme.background.copy(alpha = .75f) else Muted, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
        if ((type == "video" || type == "image") && GenPricing.live) {
            val dark = IsDark
            val footShape = RoundedCornerShape(12.dp)
            val calculatedCost = if (type == "image") GenPricing.image(st, filesCount) else GenPricing.video(st, filesCount)
            val ptsShort = L("نقطة", "pts")
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(footShape)
                    .background(if (dark) Color(0xFF09090B) else Color.White)
                    .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), footShape)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(16.dp), tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A))
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        GenPricing.costCaption(type == "video" && GenPricing.isOmniVideoModel(st.videoModel)),
                        color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Image(painterResource(R.drawable.naje_coins), null, Modifier.size(14.dp))
                    Text(
                        if (type == "video") GenPricing.fmtCompactVideo(calculatedCost, st.videoModel) else GenPricing.fmtCompact(calculatedCost),
                        color = if (dark) Color.White else Color(0xFF18181B),
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        ptsShort,
                        color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (filesCount > 0) {
                        Text(
                            L("($filesCount صور مرجعية)", "($filesCount source images)"),
                            color = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable private fun SiteCard(on: Boolean, pick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (on) Ink else Field).border(1.dp, if (on) Ink else Line, RoundedCornerShape(16.dp)).clickable(onClick = pick).padding(12.dp), verticalAlignment = Alignment.CenterVertically, content = content)

@Composable private fun SiteMark(tag: String, on: Boolean) =
    Box(Modifier.padding(end = 10.dp).size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (on) MaterialTheme.colorScheme.background.copy(alpha = .2f) else Raised), contentAlignment = Alignment.Center) {
        Text(tag, color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp) }

@Composable private fun AspectFrame(id: String, on: Boolean) {
    val (w, h) = when (id) { "9:16" -> 16 to 28; "16:9" -> 28 to 16; "4:5" -> 20 to 26; "4:3" -> 26 to 20; "3:4" -> 20 to 26; "21:9" -> 32 to 14; "3:2" -> 28 to 18; else -> 22 to 22 }
    Box(Modifier.size(w.dp, h.dp).border(1.5.dp, if (on) MaterialTheme.colorScheme.background else Muted, RoundedCornerShape(2.dp)))
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable private fun GenRow(on: Boolean, icon: ImageVector?, name: String, desc: String, badges: List<String>, tag: String? = null, enabled: Boolean = true, lockTier: Int? = null, pick: () -> Unit) =
    Surface(onClick = pick, enabled = enabled, shape = RoundedCornerShape(16.dp), color = if (on) Field else androidx.compose.ui.graphics.Color.Transparent, border = if (on) BorderStroke(1.25.dp, Ink) else null,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).pressScale()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(40.dp).background(if (on) Tile else Field, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                if (icon != null) Icon(icon, null, Modifier.size(19.dp), tint = Ink) else Text(tag.orEmpty(), color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, color = if (enabled) Ink else Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    badges.filter { it.isNotBlank() }.let { bs -> bs.forEachIndexed { i, b -> val pts = i == bs.lastIndex && bs.size > 1
                        Text(b, fontSize = 10.sp, fontFamily = if (pts) null else FontFamily.Monospace, color = if (pts && on) MaterialTheme.colorScheme.background else Ink,
                            modifier = Modifier.align(Alignment.CenterVertically).clip(RoundedCornerShape(7.dp)).background(if (pts) (if (on) Ink else Raised) else MaterialTheme.colorScheme.background).border(0.75.dp, if (pts) androidx.compose.ui.graphics.Color.Transparent else Line, RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) } } }
                Text(desc, color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
            }
            lockTier?.let { LockTag(it) }
            if (on) { Spacer(Modifier.width(8.dp)); Box(Modifier.size(22.dp).background(Ink, CircleShape), contentAlignment = Alignment.Center) { DrawnCheck(true, MaterialTheme.colorScheme.background, 14.dp) } }
        }
    }

@Composable private fun PillRow(on: Boolean, label: String, lockTier: Int? = null, pick: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Ink else androidx.compose.ui.graphics.Color.Transparent).clickable(onClick = pick).heightIn(min = 46.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, fontSize = 15.sp)
        lockTier?.let { LockTag(it) }
        DrawnCheck(on, MaterialTheme.colorScheme.background, 18.dp)
    }

/** Small lock + "upgrade to <plan>" pill shown on options above the user's plan; tapping the row opens the plans sheet. */
@Composable private fun RowScope.LockTag(tier: Int) { Spacer(Modifier.width(8.dp))
    Row(Modifier.tile(8.dp).padding(horizontal = 7.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Lock, null, Modifier.size(11.dp), tint = Muted); Spacer(Modifier.width(4.dp))
        Text(L("ترقية إلى ", "Upgrade to ") + TIER_NAME[tier], fontSize = 10.sp, color = Muted) } }

/** Rotating composer placeholders, same lines as the website chatTypeConfig. */
fun boxPhrases(type: String): List<String> = if (Lang.en) when (type) {
    "image" -> listOf("Describe the cinematic scene, the light, and the angle…", "Design a poster, a logo, or a 3D character…", "Turn the idea into a 4K picture…", "Write the picture and the image engine will make it…")
    "video" -> listOf("Describe the camera move, the scene, and the light…", "Make a cinematic or ad clip…", "Move characters and stage the shot…", "Write the shot and the video director will make it…")
    "voice" -> listOf("Write the radio line or the podcast…", "A clean Arabic voiceover…", "Match the tone and the feeling…", "Write what you want said and I’ll voice it…")
    "ui" -> listOf("Write to build: a web app, a game, or a full tool…", "Build a site or an app with a live preview…", "Ask to change the layout, add interaction, or recolor…", "Turn the idea into a real app…")
    "text", "general" -> listOf("Ask about an idea, a language, an analysis, or a draft…", "Drafting, careful proofreading, and precise ideas…", "Write a report, a formal letter, or a full paper…", "Word documents and slide decks in one tap…")
    else -> emptyList()
} else when (type) {
    "image" -> listOf("صف تفاصيل المشهد السينمائي، الإضاءة، والزوايا الفنية…", "صمم بوستر إعلاني، شعاراً فخماً، أو شخصية ثلاثية الأبعاد…", "حوّل خيالك إلى لوحة بصرية بدقة 4K وتفاصيل فائقة…", "اكتب وصف صورتك وسيقوم محرك الصور بابتكارها فوراً…")
    "video" -> listOf("صف حركة الكاميرا، المشهد، والإضاءة لتوليد فيديو سينمائي…", "أنتج مقطع فيديو إعلاني أو سينمائي بدقة فائقة…", "تحريك الشخصيات وتجسيد المشاهد الخيالية في لقطات حية…", "اكتب سيناريو اللقطة وسيتولى مخرج الفيديو تنفيذها…")
    "voice" -> listOf("اكتب نص الحوار الإذاعي أو البودكاست بصوت نقي…", "توليد تعليق صوتي احترافي بأصوات خليجية وعربية متنوعة…", "محاكاة نبرة الصوت والمشاعر لإنتاج محتوى مسموع مبهر…", "اكتب ما تود قوله وسأحوله إلى نبرة إذاعية ساحرة…")
    "ui" -> listOf("اكتب للبناء: صمم تطبيق ويب تفاعلي أو لعبة أو أداة كاملة…", "بناء تطبيقات ومواقع كاملة مع معاينة حية فورية…", "اطلب تعديل الواجهات، إضافة ميزات تفاعلية، أو تغيير الألوان…", "حوّل فكرتك إلى تطبيق حقيقي متكامل بضغطة زر…")
    "text", "general" -> listOf("اسأل عن أي فكرة، لغة، تحليل، أو صياغة وسأجيبك فوراً…", "صياغة نصوص، تدقيق لغوي احترافي، وتوليد الأفكار بدقة…", "اكتب تقريراً أو خطاباً رسمياً أو بحثاً متكاملاً…", "توليد مستندات Word وعروض تقديمية بضغطة زر…")
    else -> emptyList()
}

/**
 * GC-013 / GC-014: Settings → Pricing table from the public exact-cost card (GET /v1/pricing, pricing.ts exactPriceCard):
 * text per 1M tokens, image, video per second, voice / Live per minute, search, and the exact-cost note. Falls back to the
 * legacy /api/pricing/current numbers (image + video only). Naje names only. Drop-in replacement for Profile.kt PricingTable.
 */
@Composable fun ExactPricingTable(preview: Boolean) {
    var card by remember { mutableStateOf<JSONObject?>(if (preview) JSONObject(PRICING_CARD_SAMPLE) else null) }
    var err by remember { mutableStateOf(false) }
    if (!preview) LaunchedEffect(Unit) { runCatching { card = Backend.pricingCard() }.onFailure { err = true } }
    fun num(v: Double): String { val r = Math.round(v * 10000.0) / 10000.0; return if (r % 1.0 == 0.0) r.toLong().toString() else r.toBigDecimal().stripTrailingZeros().toPlainString() }
    fun ptsTxt(v: Double, unit: String = "") = (if (Lang.en) "${num(v)} pts" else "${num(v)} نقطة") + unit
    fun naje(key: String) = key.split('-').joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
    fun resLabel(k: String) = if (k == "4k") "4K" else k.uppercase().replace("P", "p")
    val sections = remember(card, Lang.en) {
        val c = card ?: return@remember emptyList<Pair<String, List<Pair<String, String>>>>()
        val out = mutableListOf<Pair<String, List<Pair<String, String>>>>()
        if (c.optBoolean("legacy")) {
            val im = c.optJSONObject("image"); val vd = c.optJSONObject("video")
            im?.let { o -> out += L("الصور", "Images") to listOfNotNull(
                o.optDouble("liteBase").takeIf { !it.isNaN() }?.let { "Naje Imagine Lite" to ptsTxt(it) },
                o.optDouble("base").takeIf { !it.isNaN() }?.let { "Naje Imagine" to ptsTxt(it) },
                o.optDouble("proBase").takeIf { !it.isNaN() }?.let { "Naje Imagine Pro" to ptsTxt(it) }) }
            vd?.let { o -> out += L("الفيديو (لكل ثانية)", "Video (per second)") to listOfNotNull(
                o.optDouble("perSecond").takeIf { !it.isNaN() }?.let { "Naje Video Lite · 720p" to ptsTxt(it) }) +
                (o.optJSONObject("omniPerSecond")?.let { m -> m.keys().asSequence().toList().map { k -> "Naje Video · ${resLabel(k)}" to ptsTxt(m.optDouble(k)) } } ?: emptyList()) }
            return@remember out.filter { it.second.isNotEmpty() }
        }
        c.optJSONObject("text")?.let { t -> out += L("النص (لكل مليون توكن)", "Text (per 1M tokens)") to t.keys().asSequence().toList().mapNotNull { k ->
            val o = t.optJSONObject(k) ?: return@mapNotNull null
            naje(k) to L("دخل ${num(o.optDouble("per1MInput", 0.0))} · طلع ${num(o.optDouble("per1MOutput", 0.0))}", "in ${num(o.optDouble("per1MInput", 0.0))} · out ${num(o.optDouble("per1MOutput", 0.0))}") } }
        c.optJSONObject("image")?.let { t -> out += L("الصور (للصورة)", "Images (per image)") to t.keys().asSequence().toList().flatMap { k ->
            val o = t.optJSONObject(k) ?: return@flatMap emptyList()
            o.keys().asSequence().toList().map { s -> "${naje(k)} · ${s.uppercase()}" to ptsTxt(o.optDouble(s)) } } }
        (c.optJSONObject("videoPerSecondWithAudio") ?: c.optJSONObject("videoPerSecond"))?.let { t -> out += L("الفيديو (لكل ثانية)", "Video (per second)") to t.keys().asSequence().toList().flatMap { k ->
            val o = t.optJSONObject(k) ?: return@flatMap emptyList()
            o.keys().asSequence().toList().map { r -> "${naje(k)} · ${resLabel(r)}" to ptsTxt(o.optDouble(r)) } } }
        c.optJSONObject("audio")?.let { a ->
            val perMin = L(" / دقيقة", " / min")
            out += L("الصوت", "Voice") to listOfNotNull(
                a.optDouble("ttsPerMinute").takeIf { !it.isNaN() }?.let { L("تحويل النص لصوت", "Text to speech") to ptsTxt(it, perMin) },
                a.optDouble("sttPerMinute").takeIf { !it.isNaN() }?.let { L("تحويل الصوت لنص", "Speech to text") to ptsTxt(it, perMin) },
                a.optDouble("livePerMinuteEstimate").takeIf { !it.isNaN() }?.let { L("المحادثة المباشرة (تقريباً)", "Live (approx.)") to ptsTxt(it, perMin) },
                a.optDouble("musicClip").takeIf { !it.isNaN() }?.let { L("مقطع موسيقى", "Music clip") to ptsTxt(it) },
                a.optDouble("musicSong").takeIf { !it.isNaN() }?.let { L("أغنية كاملة", "Full song") to ptsTxt(it) })
        }
        c.optDouble("searchPerQuery").takeIf { !it.isNaN() }?.let { out += L("البحث", "Search") to listOf(L("بحث على الويب", "Web search") to ptsTxt(it, L(" / بحث", " / query"))) }
        out.filter { it.second.isNotEmpty() }
    }
    Column(Modifier.padding(start = 38.dp, bottom = 8.dp)) {
        when {
            err && card == null -> Text(L("ما قدرنا نجيب الأسعار هلأ. جرّب كمان شوي.", "Couldn't load prices right now. Try again shortly."), color = Muted, fontSize = 13.sp)
            card == null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
            else -> {
                sections.forEach { (title, rows) ->
                    Text(title, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                    rows.forEach { (l, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Text(l, Modifier.weight(1f), color = Ink, fontSize = 14.sp); Text(v, color = Muted, fontSize = 14.sp) } }
                }
                Text(L("كل مهمة بتتحاسب حسب تكلفتها الفعلية بالتقريب لأقرب 0.01 نقطة.", card?.optString("note")?.ifBlank { null } ?: "Every job is charged from its exact measured cost, rounded up to 0.01 point."),
                    color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

private const val PRICING_CARD_SAMPLE = """{"pricingVersion":"naje-meter-2026-10-31","pointUsd":0.1,"exactCost":true,
"text":{"naje-lite":{"per1MInput":2.5,"per1MOutput":10},"naje-core":{"per1MInput":12.5,"per1MOutput":75},"naje-pro":{"per1MInput":50,"per1MOutput":300}},
"image":{"naje-imagine-lite":{"1k":0.84},"naje-imagine":{"1k":1.675,"2k":2.525,"4k":3.775},"naje-imagine-pro":{"1k":3.35,"2k":3.35,"4k":6}},
"videoPerSecondWithAudio":{"naje-video-lite":{"720p":0.7143},"naje-video-core":{"360p":0.3314,"720p":0.9929,"1080p":1.49,"4k":2.9786},"naje-video-director":{"360p":0.3314,"720p":0.9929,"1080p":1.49,"4k":2.9786}},
"audio":{"ttsPerMinute":0.78,"sttPerMinute":0.12,"livePerMinuteEstimate":1.2,"musicClip":1,"musicSong":2},"searchPerQuery":0.35,
"note":"Approximate per-unit rates. Every job is charged from its exact measured cost, rounded up to 0.01 point."}"""
