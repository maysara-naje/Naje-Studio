package com.qelva.naje

import androidx.compose.foundation.BorderStroke

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.floor
import kotlin.math.roundToInt






/** All the Creatively form inputs in one holder, so an embedded copy (inside a Naje Brand chat) keeps its state per chat across tab switches. */
class CreativeFormState(initialMode: String = "identity") {
    val refs = mutableStateListOf<Pair<String, String>>()
    /** image name -> 'product' | 'logo' | 'reference' | 'other' (embedded copy only). */
    val refRoles = mutableStateMapOf<String, String>()
    var entity by mutableStateOf("company")
    val traits = mutableStateListOf<String>()
    var otherTrait by mutableStateOf("")
    var genTier by mutableStateOf("standard")
    var mode by mutableStateOf(initialMode)
    var logoFmt by mutableStateOf("default")
    var idFmt by mutableStateOf("social_post")
    val df = mutableStateMapOf<String, Any>()
    var prompt by mutableStateOf("")
    var logoName by mutableStateOf("")
    val scroll = ScrollState(0)
}

/** Embedded mode: the same form, hosted inside a Naje Brand chat. «توليد» hands the structured request to the chat instead of calling Creatively. */
class CreativeEmbed(val form: CreativeFormState, val busy: Boolean, val onGenerate: (studio: JSONObject, images: List<Triple<String, String, String>>) -> Unit)

/** Web data bundled verbatim from naje-qv (tools/export_web_data.ts → assets/web). */
object WebData {
    private val cache = HashMap<String, JSONObject>()
    fun load(ctx: Context, name: String): JSONObject = cache.getOrPut(name) { runCatching { JSONObject(ctx.assets.open("web/$name.json").bufferedReader().readText()) }.getOrDefault(JSONObject()) }
    private var i18n: JSONObject? = null; private var i18nLang = ""
    /** Web i18n key lookup (flattened ar/en packs from the site). */
    fun t(ctx: Context, key: String, fallback: String = key): String {
        val lg = if (Lang.en) "en" else "ar"
        if (i18n == null || i18nLang != lg) { i18n = runCatching { JSONObject(ctx.assets.open("web/i18n_$lg.json").bufferedReader().readText()) }.getOrNull(); i18nLang = lg }
        return i18n?.optString(key)?.takeIf { it.isNotBlank() } ?: fallback
    }
}
fun JSONObject.label(): String = if (Lang.en) optString("labelEn", optString("nameEn", optString("labelAr"))) else optString("labelAr", optString("nameAr", optString("labelEn")))

private data class CMode(val id: String, val key: String)
private val MODES get() = listOf(CMode("logo", "creative.logoCardTitle"), CMode("identity", "creative.identityCardTitle"), CMode("video_ad", "creative.videoCardTitle"), CMode("brand_kit", ""), CMode("doodle", ""))
private val LOGO_FORMATS = listOf("default" to "creative.logoDefault", "app_icon" to "creative.logoAppIcon", "billboard" to "creative.logoBillboard")
private val ID_FORMATS = listOf("logo_and_identity" to "creative.idLogoAndIdentity", "horizontal_logo" to "creative.idHorizontal", "youtube_cover" to "creative.idYoutubeCover", "youtube_thumbnail" to "creative.idYoutubeThumbnail",
    "social_post" to "creative.idSocialPost", "story" to "creative.idStory", "business_card" to "creative.idBusinessCard", "whatsapp_channel" to "creative.idWhatsappChannel")

/** Creatively AI, ported from pages/CreativelyAI.tsx: same modes/formats, the web's FORM_CONFIGS fields, same creatively API calls and Firestore saves. */
/** Creatively's signature: "Studio Vermilion", the warm red of a printer's registration mark. Only this studio carries it. */
val VermilionLight = androidx.compose.ui.graphics.Color(0xFFD2412A)
val VermilionDark = androidx.compose.ui.graphics.Color(0xFFFF6B4F)
// Web parity (owner t406u): studios follow the web's monochrome ink accent; no per-studio red.
val Vermilion @Composable get() = MaterialTheme.colorScheme.onSurface
@Composable fun creativelyFieldColors() = najeFieldColors(cursor = Vermilion) // DETAILS #293


@Composable
fun CreativelyStudio(preview: Boolean, onBack: () -> Unit = {}, embed: CreativeEmbed? = null) {
    val a = Vermilion
    CompositionLocalProvider(
        androidx.compose.foundation.text.selection.LocalTextSelectionColors provides androidx.compose.foundation.text.selection.TextSelectionColors(a, a.copy(alpha = .28f)),
        LocalCursorAccent provides a,
    ) {
        if (embed == null) {
            Box(Modifier.fillMaxSize()) {
                CreativelyAmbientBackdrop(gallery = false)
                CreativelyBody(preview, onBack, embed)
            }
        } else {
            CreativelyBody(preview, onBack, embed)
        }
    }
}

/** Fixed ambient studio lighting: exact purple/amber radial gradients (or gallery zinc orbs) + 32dp architectural grid at 70% opacity. */
@Composable
private fun CreativelyAmbientBackdrop(gallery: Boolean = false) {
    val dark = IsDark
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val bg = if (dark) Color(0xFF070709) else Color(0xFFFBFBFB)
    val studioBlend = if (dark) BlendMode.Screen else BlendMode.SrcOver
    val galleryBlend = if (dark) BlendMode.Screen else BlendMode.Multiply

    androidx.compose.foundation.Canvas(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        drawRect(bg)

        if (!gallery) {
            // Radial 1: ellipse 80% 50% at 15% -10%, rgba(168,85,247,0.16) (dark: /20 + Screen) -> transparent 60%
            val c1 = androidx.compose.ui.geometry.Offset(w * 0.15f, -h * 0.10f)
            val rx1 = (w * 0.80f).coerceAtLeast(1f)
            val ry1 = (h * 0.50f).coerceAtLeast(1f)
            val purple = Color(0xFFA855F7).copy(alpha = if (dark) 0.20f else 0.16f)
            withTransform({
                scale(scaleX = 1f, scaleY = ry1 / rx1, pivot = c1)
            }) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to purple,
                        0.60f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = c1,
                        radius = rx1,
                    ),
                    radius = rx1,
                    center = c1,
                    blendMode = studioBlend,
                )
            }

            // Radial 2: ellipse 60% 40% at 90% 0%, rgba(245,158,11,0.12) (dark: /20 + Screen) -> transparent 55%
            val c2 = androidx.compose.ui.geometry.Offset(w * 0.90f, 0f)
            val rx2 = (w * 0.60f).coerceAtLeast(1f)
            val ry2 = (h * 0.40f).coerceAtLeast(1f)
            val amber = Color(0xFFF59E0B).copy(alpha = if (dark) 0.20f else 0.12f)
            withTransform({
                scale(scaleX = 1f, scaleY = ry2 / rx2, pivot = c2)
            }) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to amber,
                        0.55f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = c2,
                        radius = rx2,
                    ),
                    radius = rx2,
                    center = c2,
                    blendMode = studioBlend,
                )
            }
        } else {
            // Gallery blurred zinc ambient orbs (40rem top-start, 50rem bottom-end)
            val cTop = androidx.compose.ui.geometry.Offset(if (isRtl) w * 1.10f else -w * 0.10f, -h * 0.10f)
            val rTop = 320.dp.toPx()
            val topCol = if (dark) Color(0xFF27272A).copy(alpha = 0.20f) else Color(0xFFD4D4D8).copy(alpha = 0.30f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to topCol,
                    0.55f to topCol.copy(alpha = topCol.alpha * 0.4f),
                    1.0f to Color.Transparent,
                    center = cTop,
                    radius = rTop,
                ),
                radius = rTop,
                center = cTop,
                blendMode = galleryBlend,
            )

            val cBot = androidx.compose.ui.geometry.Offset(if (isRtl) -w * 0.10f else w * 1.10f, h * 1.10f)
            val rBot = 400.dp.toPx()
            val botCol = if (dark) Color(0xFF18181B).copy(alpha = 0.30f) else Color(0xFFA1A1AA).copy(alpha = 0.20f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to botCol,
                    0.55f to botCol.copy(alpha = botCol.alpha * 0.4f),
                    1.0f to Color.Transparent,
                    center = cBot,
                    radius = rBot,
                ),
                radius = rBot,
                center = cBot,
                blendMode = galleryBlend,
            )
        }

        // 32px grid pattern (#8080800a) at 70% opacity
        val step = 32.dp.toPx()
        val stroke = 1.dp.toPx()
        val gridColor = Color(0xFF808080).copy(alpha = (10f / 255f) * 0.70f)
        var x = 0f
        while (x <= w) {
            drawLine(gridColor, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, h), strokeWidth = stroke)
            x += step
        }
        var y = 0f
        while (y <= h) {
            drawLine(gridColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(w, y), strokeWidth = stroke)
            y += step
        }
    }
}

/** Registration mark: crosshair + ring, the designer's signature in the corner of every proof. */
@Composable fun RegMark(size: androidx.compose.ui.unit.Dp = 18.dp, color: androidx.compose.ui.graphics.Color = Vermilion) = androidx.compose.foundation.Canvas(Modifier.size(size)) {
    val c = center; val r = this.size.minDimension * .32f; val w = this.size.minDimension * .08f
    drawCircle(color, r, c, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
    drawLine(color, androidx.compose.ui.geometry.Offset(0f, c.y), androidx.compose.ui.geometry.Offset(this.size.width, c.y), w)
    drawLine(color, androidx.compose.ui.geometry.Offset(c.x, 0f), androidx.compose.ui.geometry.Offset(c.x, this.size.height), w)
}

// ---- Omni Video Studio constants & points estimate (G9-031, ported from omniAd.ts + CreativelyAI.tsx) ----
const val NAJE_VIDEO_STUDIO_MODEL = "naje-video-studio"
const val NAJE_VIDEO_STUDIO_LABEL = "ناجي فيديو استديو"

data class OmniResolutionSpec(
    val id: String,
    val name: String,
    val rateHintAr: String,
    val rateHintEn: String,
    val multiplier: Double,
)

val OMNI_RESOLUTIONS: List<OmniResolutionSpec> = listOf(
    OmniResolutionSpec("360p", "360p", "نقطة لكل 3 ثوانٍ", "1 pt / 3s", 1.0 / 3.0),
    OmniResolutionSpec("720p", "720p", "1 نقطة/ثانية", "1 pt / s", 1.0),
    OmniResolutionSpec("1080p", "1080p", "1.5 نقطة/ثانية", "1.5 pts / s", 1.5),
    OmniResolutionSpec("4k", "4K", "3 نقاط/ثانية", "3 pts / s", 3.0),
)

/** Matches omniAd.ts estimateOmniPoints (half-up rounding like JS Math.round, minSec = 3..40). */
fun estimateOmniPoints(
    durationSec: Int,
    resolution: String = "720p",
    pointsRatePerSecond: Double = 1.0,
    minSec: Int = 3,
): Int {
    val seconds = durationSec.coerceIn(minSec, 40)
    val mul = OMNI_RESOLUTIONS.firstOrNull { it.id.equals(resolution, ignoreCase = true) }?.multiplier ?: 1.0
    return maxOf(1, floor(seconds * pointsRatePerSecond * mul + 0.5).toInt())
}

// ---- Exact Video Polling + Simulated 0-95% Progress + Blob Download (G9-016 & G9-024) ----
internal data class VideoPollResult(val url: String? = null, val error: String? = null)

private val videoBlobHttp by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()
}

/**
 * Exact video polling matching CreativelyAI.tsx (lines 1321-1428) & CreativeAiProChat.tsx (lines 1003-1133):
 * - 5s start, 1.5x exponential backoff capped at 30s, 10min total timeout (`creative.videoTimeout`).
 * - Concurrent 2000ms simulated progress `prev < 95 -> prev + (95 - prev) * 0.05` (capped at 95% before done).
 * - Authenticated blob download into local cache `.mp4` with exact `creative.videoFileFail` / `creative.videoDownloadError` messages.
 */
internal suspend fun pollCreativelyVideo(
    ctx: Context,
    operationName: String,
    onProgress: (Int) -> Unit,
): VideoPollResult = coroutineScope {
    val pollStartMs = 5_000L
    val pollMaxMs = 30_000L
    val backoffFactor = 1.5
    val maxTotalWaitMs = 10L * 60L * 1000L // 10 minutes
    val simIntervalMs = 2_000L
    val startedAt = System.currentTimeMillis()

    var simProgress = 0.0
    onProgress(0)

    val simJob = launch {
        while (true) {
            delay(simIntervalMs)
            if (simProgress < 95.0) {
                simProgress += (95.0 - simProgress) * 0.05
                onProgress(simProgress.roundToInt().coerceIn(0, 95))
            }
        }
    }

    try {
        var currentDelay = pollStartMs
        while (true) {
            delay(currentDelay)
            if (System.currentTimeMillis() - startedAt > maxTotalWaitMs) {
                simJob.cancel()
                return@coroutineScope VideoPollResult(
                    error = WebData.t(
                        ctx,
                        "creative.videoTimeout",
                        if (Lang.en) "Video generation took longer than expected. Please try again." else "توليد الفيديو أخد وقت أطول من المتوقع. جرّب مرة ثانية.",
                    )
                )
            }

            val statusResult = runCatching { Backend.videoStatus(operationName) }.getOrNull()
            if (statusResult == null) {
                currentDelay = minOf((currentDelay * backoffFactor).toLong(), pollMaxMs)
                continue
            }

            val serverProg = statusResult.optInt("progress", -1)
            if (serverProg > 0) {
                val clamped = serverProg.coerceAtMost(95)
                if (clamped > simProgress) simProgress = clamped.toDouble()
                onProgress(clamped)
            }

            val errText = statusResult.optString("error").takeIf { it.isNotBlank() && it != "null" }
            val state = statusResult.optString("state").uppercase(Locale.US)
            val isDone = statusResult.optBoolean("done", false) || state == "SUCCEEDED" || state == "COMPLETED"

            if ((errText != null && !isDone) || state == "FAILED") {
                simJob.cancel()
                return@coroutineScope VideoPollResult(
                    error = errText ?: WebData.t(ctx, "creative.m296", if (Lang.en) "Failed to generate video." else "فشل إنشاء الفيديو.")
                )
            }

            if (isDone) {
                simJob.cancel()
                onProgress(100)
                return@coroutineScope downloadVideoBlob(ctx, operationName)
            }

            currentDelay = minOf((currentDelay * backoffFactor).toLong(), pollMaxMs)
        }
    } finally {
        simJob.cancel()
    }
    @Suppress("UNREACHABLE_CODE")
    VideoPollResult(error = WebData.t(ctx, "creative.videoTimeout"))
}

private suspend fun downloadVideoBlob(ctx: Context, operationName: String): VideoPollResult = withContext(Dispatchers.IO) {
    val downloadUrl = Backend.videoDownloadUrl(operationName)
    try {
        val token = runCatching { Backend.auth?.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
        val reqBuilder = Request.Builder().url(downloadUrl)
        if (!token.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $token")
        videoBlobHttp.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                return@withContext VideoPollResult(
                    error = WebData.t(ctx, "creative.videoFileFail", if (Lang.en) "Failed to load the final video file." else "فشل تحميل ملف الفيديو النهائي.")
                )
            }
            val bodyBytes = resp.body?.bytes()
            if (bodyBytes == null || bodyBytes.isEmpty()) {
                return@withContext VideoPollResult(
                    error = WebData.t(ctx, "creative.videoFileFail", if (Lang.en) "Failed to load the final video file." else "فشل تحميل ملف الفيديو النهائي.")
                )
            }
            val outFile = File(ctx.cacheDir, "creative_video_${System.currentTimeMillis()}.mp4")
            outFile.writeBytes(bodyBytes)
            VideoPollResult(url = "file://${outFile.absolutePath}")
        }
    } catch (_: Throwable) {
        VideoPollResult(
            error = WebData.t(ctx, "creative.videoDownloadError", if (Lang.en) "Something went wrong while downloading the video." else "صار غلط أثناء تنزيل الفيديو.")
        )
    }
}

/** Exact video processing progress bar (G9-024): "جاري معالجة الفيديو..." + 0-95% simulated cap before poll completion. */
@Composable
internal fun VideoProcessingBar(progress: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val dark = IsDark
    val shown by androidx.compose.animation.core.animateIntAsState(
        targetValue = progress.coerceIn(0, 100),
        animationSpec = tween(480, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "videoProg",
    )
    val label = if (shown > 0) {
        WebData.t(ctx, "creative.videoProcessing", if (Lang.en) "Processing video ($shown%)..." else "جاري معالجة الفيديو ($shown%)...")
            .replace("{{progress}}", "$shown")
    } else {
        if (Lang.en) "Processing video..." else "جاري معالجة الفيديو..."
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (dark) Color(0x1AD946EF) else Color(0xFFFDF4FF),
        border = BorderStroke(1.dp, if (dark) Color(0x33D946EF) else Color(0xFFF5D0FE)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NajeGallerySpinner(Modifier.size(18.dp), color = if (dark) Color(0xFFF0ABFC) else Color(0xFFA21CAF))
                    Text(
                        text = label,
                        color = if (dark) Color(0xFFF0ABFC) else Color(0xFF86198F),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "$shown%",
                    color = if (dark) Color(0xFFF0ABFC) else Color(0xFF86198F),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                )
            }
            LinearProgressIndicator(
                progress = { (shown / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = if (dark) Color(0xFFE879F9) else Color(0xFFA21CAF),
                trackColor = if (dark) Color.White.copy(alpha = 0.10f) else Color(0xFFF5D0FE),
            )
        }
    }
}

// ---- Brand Kit Items & Sliding Right Config Sheet (G9-019, ported 1:1 from CreativelyAI.tsx) ----
data class BrandKitFieldOption(val value: String, val labelAr: String, val labelEn: String)
data class BrandKitFieldSpec(
    val id: String,
    val type: String = "text", // "text" | "radio" | "checkbox"
    val labelAr: String,
    val labelEn: String,
    val options: List<BrandKitFieldOption> = emptyList(),
)
data class BrandKitItemSpec(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val descAr: String,
    val descEn: String,
    val icon: ImageVector,
    val defaultDimension: String,
    val defaultQuality: String,
    val fields: List<BrandKitFieldSpec>,
)
data class BrandKitItemConfig(
    val dimension: String = "",
    val quality: String = "",
    val notes: String = "",
    val fields: Map<String, Any> = emptyMap(),
)

private val BRAND_KIT_ITEMS: List<BrandKitItemSpec> = listOf(
    BrandKitItemSpec(
        id = "brand_guidelines",
        labelAr = "الدليل الإرشادي (Brand Guidelines)",
        labelEn = "Brand Guidelines Document",
        descAr = "كتيب متكامل يشرح قواعد استخدام الشعار والألوان والخطوط لبناء هوية ثابتة.",
        descEn = "Comprehensive rulebook for logo usage, typography, and color palette.",
        icon = Icons.Outlined.AutoAwesome,
        defaultDimension = "16:9 Landscape Layout",
        defaultQuality = "Ultra HD 4K (2160p)",
        fields = listOf(
            BrandKitFieldSpec("slogan", "text", "الشعار اللفظي (إن وجد)", "Brand Slogan (Optional)"),
            BrandKitFieldSpec("industry", "text", "مجال العمل الرئيسي", "Primary Industry"),
            BrandKitFieldSpec("tone_of_voice", "radio", "نبرة العلامة التجارية", "Brand Tone of Voice", listOf(
                BrandKitFieldOption("professional", "رسمي واحترافي", "Professional & Formal"),
                BrandKitFieldOption("friendly", "ودود ومقرب", "Friendly & Approachable"),
                BrandKitFieldOption("innovative", "مبتكر وتقني", "Innovative & Tech"),
                BrandKitFieldOption("luxury", "فاخر وحصري", "Luxury & Exclusive"),
            )),
            BrandKitFieldSpec("typography", "radio", "الخط المفضل (Typography)", "Preferred Typography", listOf(
                BrandKitFieldOption("sans_serif", "عصري بدون حواف (Sans-Serif)", "Modern (Sans-Serif)"),
                BrandKitFieldOption("serif", "كلاسيكي بحواف (Serif)", "Classic (Serif)"),
                BrandKitFieldOption("script", "متصل/توقيع (Script)", "Script / Signature"),
                BrandKitFieldOption("bold_display", "عريض وبارز (Display)", "Bold Display"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "logo",
        labelAr = "الشعار الرئيسي للعلامة (Logo)",
        labelEn = "Main Brand Logo Icon",
        descAr = "شعار أيقوني يدرس فلسفة المشروع كرمز فريد ومستقل.",
        descEn = "Iconic custom symbol embedding project philosophy.",
        icon = Icons.Outlined.CropFree,
        defaultDimension = "1:1 Square (1024x1024)",
        defaultQuality = "Vector Sharp Format",
        fields = listOf(
            BrandKitFieldSpec("slogan", "text", "الشعار اللفظي (إن وجد)", "Brand Slogan (Optional)"),
            BrandKitFieldSpec("brand_colors", "text", "ألوان الهوية (اختياري)", "Brand Colors (Optional)"),
            BrandKitFieldSpec("logo_type", "radio", "نوع الشعار", "Logo Type", listOf(
                BrandKitFieldOption("icon", "أيقونة فقط", "Icon Only"),
                BrandKitFieldOption("wordmark", "نصي (Wordmark)", "Text Wordmark"),
                BrandKitFieldOption("combination", "مدمج (أيقونة + نص)", "Combination Mark"),
                BrandKitFieldOption("emblem", "ختم / شارة (Emblem)", "Emblem/Badge"),
            )),
            BrandKitFieldSpec("design_style", "checkbox", "أسلوب التصميم", "Design Style", listOf(
                BrandKitFieldOption("minimalist", "بسيط", "Minimalist"),
                BrandKitFieldOption("modern", "عصري", "Modern"),
                BrandKitFieldOption("elegant", "أنيق", "Elegant"),
                BrandKitFieldOption("bold", "جريء", "Bold"),
                BrandKitFieldOption("vintage", "كلاسيكي", "Vintage"),
                BrandKitFieldOption("abstract", "تجريدي", "Abstract"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "horizontal_logo",
        labelAr = "الشعار الرئيسي الأفقي (Horizontal)",
        labelEn = "Main Horizontal Logo",
        descAr = "تنسيق أفقي للشعار مع النص لسهولة وضعه في المواقع والمطبوعات.",
        descEn = "Horizontal layout optimized for website headers and letterheads.",
        icon = Icons.Outlined.AutoFixHigh,
        defaultDimension = "16:9 Presentation Format",
        defaultQuality = "Ultra HD 4K (2160p)",
        fields = listOf(
            BrandKitFieldSpec("slogan", "text", "الشعار اللفظي (إن وجد)", "Brand Slogan (Optional)"),
            BrandKitFieldSpec("usage", "checkbox", "الاستخدام الأساسي", "Primary Usage", listOf(
                BrandKitFieldOption("website_header", "ترويسة موقع إلكتروني", "Website Header"),
                BrandKitFieldOption("documents", "المستندات والفواتير", "Documents & Invoices"),
                BrandKitFieldOption("billboards", "لوحات إعلانية", "Billboards"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "business_card",
        labelAr = "بطاقة الأعمال الشخصية (Business Card)",
        labelEn = "Professional Business Card",
        descAr = "تصميم بطاقة أعمال فخمة ومميزة تحتوي على معلومات التواصل.",
        descEn = "Premium double-sided layout for commercial networking.",
        icon = Icons.Outlined.Badge,
        defaultDimension = "9x5 cm Standard",
        defaultQuality = "Print Ready (300 DPI)",
        fields = listOf(
            BrandKitFieldSpec("name", "text", "الاسم كامل", "Full Name"),
            BrandKitFieldSpec("title", "text", "المسمى الوظيفي", "Job Title"),
            BrandKitFieldSpec("phone", "text", "رقم الهاتف", "Phone Number"),
            BrandKitFieldSpec("email", "text", "البريد الإلكتروني", "Email Address"),
            BrandKitFieldSpec("website", "text", "الموقع الإلكتروني", "Website"),
            BrandKitFieldSpec("address", "text", "العنوان", "Address"),
            BrandKitFieldSpec("socials", "text", "حسابات التواصل (اختياري)", "Social Media Handles"),
            BrandKitFieldSpec("sides", "radio", "التصميم (وجه أم وجهان؟)", "Design (One or Two-sided?)", listOf(
                BrandKitFieldOption("one_sided", "وجه واحد", "One-sided"),
                BrandKitFieldOption("two_sided", "وجهان", "Two-sided"),
            )),
            BrandKitFieldSpec("qr_code", "radio", "هل تريد QR Code؟", "Do you want a QR Code?", listOf(
                BrandKitFieldOption("yes", "نعم", "Yes"),
                BrandKitFieldOption("no", "لا", "No"),
            )),
            BrandKitFieldSpec("material_finish", "radio", "نوع الطباعة المفضل", "Preferred Print Finish", listOf(
                BrandKitFieldOption("matte", "مطفي (Matte)", "Matte"),
                BrandKitFieldOption("glossy", "لامع (Glossy)", "Glossy"),
                BrandKitFieldOption("textured", "بارز الملمس (Textured)", "Textured"),
            )),
            BrandKitFieldSpec("design_style", "checkbox", "أسلوب التصميم", "Design Style", listOf(
                BrandKitFieldOption("simple", "بسيط (Simple)", "Simple"),
                BrandKitFieldOption("modern", "عصري (Modern)", "Modern"),
                BrandKitFieldOption("professional", "احترافي (Professional)", "Professional"),
                BrandKitFieldOption("luxurious", "فخم (Luxurious)", "Luxurious"),
                BrandKitFieldOption("creative", "إبداعي (Creative)", "Creative"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "letterhead_envelope",
        labelAr = "الورق الرسمي والظروف المطبوعة (Stationery)",
        labelEn = "Official Letterhead & Stationery",
        descAr = "تصميم ورق المراسلات الرسمي والظرف المطبوع لهيبة المراسلات.",
        descEn = "Elegant corporate letterhead header and envelope mockups.",
        icon = Icons.Outlined.AccountBalance,
        defaultDimension = "A4 Format (210x297 mm)",
        defaultQuality = "Print Ready (300 DPI)",
        fields = listOf(
            BrandKitFieldSpec("phones", "text", "أرقام التواصل", "Contact Numbers"),
            BrandKitFieldSpec("email", "text", "البريد الإلكتروني", "Email"),
            BrandKitFieldSpec("website", "text", "الموقع الإلكتروني", "Website"),
            BrandKitFieldSpec("address", "text", "العنوان الفعلي", "Physical Address"),
            BrandKitFieldSpec("watermark", "radio", "علامة مائية في الخلفية؟", "Background Watermark?", listOf(
                BrandKitFieldOption("yes", "نعم (Yes)", "Yes"),
                BrandKitFieldOption("no", "لا (No)", "No"),
            )),
            BrandKitFieldSpec("layout_style", "radio", "نمط التصميم للورق الرسمي", "Letterhead Layout Style", listOf(
                BrandKitFieldOption("minimal", "نظيف وبسيط (Minimal)", "Clean Minimal"),
                BrandKitFieldOption("colored_borders", "إطارات ملونة (Colored Borders)", "Colored Borders"),
                BrandKitFieldOption("geometric", "أشكال هندسية (Geometric)", "Geometric Shapes"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "whatsapp_channel",
        labelAr = "غلاف وصورة قناة واتس آب (WhatsApp Channel Cover)",
        labelEn = "WhatsApp Channel Cover Art",
        descAr = "صورة غلاف وغطاء متناسقة ومصممة بألوان الهوية لقناتك.",
        descEn = "Custom brand cover layout designed perfectly for WhatsApp.",
        icon = Icons.Outlined.Groups,
        defaultDimension = "16:9 aspect ratio",
        defaultQuality = "High Definition HD (1080p)",
        fields = listOf(
            BrandKitFieldSpec("channelName", "text", "اسم القناة", "Channel Name"),
            BrandKitFieldSpec("slogan", "text", "الرسالة الترحيبية / الشعار", "Welcome Message / Slogan"),
            BrandKitFieldSpec("category", "radio", "تصنيف القناة", "Channel Category", listOf(
                BrandKitFieldOption("business", "أعمال وشركات", "Business & Corporate"),
                BrandKitFieldOption("store", "متجر إلكتروني", "E-commerce Store"),
                BrandKitFieldOption("creator", "صانع محتوى", "Content Creator"),
                BrandKitFieldOption("news", "أخبار ومجتمع", "News & Community"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "youtube_cover",
        labelAr = "غلاف القناة وصور اليوتيوب (YouTube Banner)",
        labelEn = "YouTube Channel Cover Graphic",
        descAr = "غلاف يوتيوب احترافي يربط المتابعين بالهوية البصرية للمشروع.",
        descEn = "Stunning widescreen cover banner to captivate audiences.",
        icon = Icons.Outlined.Image,
        defaultDimension = "2560x1440 px",
        defaultQuality = "Ultra HD 4K (2160p)",
        fields = listOf(
            BrandKitFieldSpec("channelName", "text", "اسم القناة", "Channel Name"),
            BrandKitFieldSpec("schedule", "text", "مواعيد النشر (اختياري)", "Upload Schedule (Optional)"),
            BrandKitFieldSpec("socials", "text", "أسماء الحسابات الأخرى (إن وجدت)", "Other Social Handles"),
            BrandKitFieldSpec("vibe", "radio", "جو القناة العام (Vibe)", "Channel Vibe", listOf(
                BrandKitFieldOption("gaming", "ألعاب (Gaming)", "Gaming"),
                BrandKitFieldOption("vlog", "فلوجات وحياة (Vlog)", "Lifestyle Vlog"),
                BrandKitFieldOption("tech", "تقنية وتعليم (Tech/Edu)", "Tech & Education"),
                BrandKitFieldOption("podcast", "بودكاست وحوارات (Podcast)", "Podcast"),
                BrandKitFieldOption("business", "أعمال رسمي (Business)", "Corporate Business"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "social_post",
        labelAr = "قالب منشورات السوشال ميديا (Social Post)",
        labelEn = "Social Media Template Post",
        descAr = "قالب إعلاني مذهل وتفاعلي لنشر المنتجات والعروض على المنصات.",
        descEn = "Eye-catching social visual template aligned with the style.",
        icon = Icons.Outlined.Photo,
        defaultDimension = "1080x1080 px Square",
        defaultQuality = "High Definition HD (1080p)",
        fields = listOf(
            BrandKitFieldSpec("headline", "text", "العنوان الرئيسي (المانشيت)", "Headline"),
            BrandKitFieldSpec("offer", "text", "تفاصيل العرض / المحتوى", "Offer / Content Details"),
            BrandKitFieldSpec("cta", "text", "نداء الإجراء (CTA)", "Call to Action (CTA)"),
            BrandKitFieldSpec("platform", "radio", "المنصة", "Platform", listOf(
                BrandKitFieldOption("instagram", "انستجرام", "Instagram"),
                BrandKitFieldOption("twitter", "تويتر / X", "Twitter / X"),
                BrandKitFieldOption("facebook", "فيسبوك", "Facebook"),
                BrandKitFieldOption("linkedin", "لينكد إن", "LinkedIn"),
            )),
            BrandKitFieldSpec("visual_focus", "radio", "التركيز البصري للتصميم", "Visual Focus", listOf(
                BrandKitFieldOption("product", "صورة المنتج", "Product Photo"),
                BrandKitFieldOption("people", "أشخاص / تفاعل", "People / Lifestyle"),
                BrandKitFieldOption("text", "نصوص واضحة", "Text-heavy"),
                BrandKitFieldOption("minimal", "بسيط وتجريدي", "Minimal Abstract"),
            )),
            BrandKitFieldSpec("emotion", "checkbox", "الانطباع المطلوب", "Desired Emotion", listOf(
                BrandKitFieldOption("excitement", "حماس وعرض خاص", "Excitement / Offer"),
                BrandKitFieldOption("trust", "ثقة واحترافية", "Trust & Professionalism"),
                BrandKitFieldOption("urgency", "إلحاح (وقت محدود)", "Urgency"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "story",
        labelAr = "تصميم ستوري / ريلز (Vertical Story)",
        labelEn = "WhatsApp & Instagram Story Graphic",
        descAr = "تصميم طولي عمودي احترافي للإعلانات اليومية على المنصات.",
        descEn = "Vertical dynamic template designed for stories or reels.",
        icon = Icons.Outlined.Movie,
        defaultDimension = "1080x1920 px (9:16)",
        defaultQuality = "High Definition HD (1080p)",
        fields = listOf(
            BrandKitFieldSpec("headline", "text", "النص القصير", "Short Text"),
            BrandKitFieldSpec("cta", "text", "زر التفاعل (مثال: اسحب للأعلى)", "Action Button (e.g., Swipe Up)"),
            BrandKitFieldSpec("interactive", "radio", "عنصر تفاعلي؟", "Interactive Element?", listOf(
                BrandKitFieldOption("poll", "استطلاع رأي (Poll)", "Poll Placeholder"),
                BrandKitFieldOption("question", "صندوق أسئلة (Q&A)", "Q&A Box"),
                BrandKitFieldOption("link", "ملصق رابط (Link Sticker)", "Link Sticker"),
                BrandKitFieldOption("none", "بدون تفاعل", "None"),
            )),
            BrandKitFieldSpec("vibe", "radio", "طابع القصة", "Story Vibe", listOf(
                BrandKitFieldOption("aesthetic", "جمالية هادئة", "Calm Aesthetic"),
                BrandKitFieldOption("energetic", "حيوية وسريعة", "Energetic & Fast"),
                BrandKitFieldOption("behind_scenes", "كواليس العمل", "Behind the Scenes"),
            )),
        ),
    ),
    BrandKitItemSpec(
        id = "packaging_mockup",
        labelAr = "غلاف المنتجات وتطبيقات الهوية (Packaging & Mugs)",
        labelEn = "Corporate Mug & Packaging Mockup",
        descAr = "تطبيق الهوية البصرية والشعار على الأكياس، الأكواب، أو الهدايا.",
        descEn = "Stunning representation on tangible mockups like bags & mugs.",
        icon = Icons.Outlined.Business,
        defaultDimension = "16:9 Presentation Format",
        defaultQuality = "Ultra HD 4K (2160p)",
        fields = listOf(
            BrandKitFieldSpec("productName", "text", "اسم المنتج", "Product Name"),
            BrandKitFieldSpec("productType", "text", "نوع المنتج / الوصف", "Product Type / Description"),
            BrandKitFieldSpec("details", "text", "التفاصيل (الوزن، المكونات، إلخ)", "Details (Weight, Ingredients, etc.)"),
            BrandKitFieldSpec("packagingType", "radio", "نوع العبوة", "Packaging Type", listOf(
                BrandKitFieldOption("box", "صندوق", "Box"),
                BrandKitFieldOption("bag", "كيس", "Bag"),
                BrandKitFieldOption("bottle", "زجاجة", "Bottle"),
                BrandKitFieldOption("can", "علبة", "Can"),
                BrandKitFieldOption("pouch", "كيس مرن (Pouch)", "Stand-up Pouch"),
                BrandKitFieldOption("mug_cup", "كوب / فنجان", "Mug / Cup"),
            )),
            BrandKitFieldSpec("target_audience", "radio", "الجمهور المستهدف للمنتج", "Target Audience", listOf(
                BrandKitFieldOption("premium", "فاخر وحصري", "Premium & Luxury"),
                BrandKitFieldOption("eco", "صديق للبيئة وطبيعي", "Eco-friendly & Natural"),
                BrandKitFieldOption("kids", "أطفال ومرح", "Kids & Fun"),
                BrandKitFieldOption("general", "عام ويومي", "General Everyday"),
            )),
            BrandKitFieldSpec("key_benefits", "text", "أهم ميزة لعرضها على الغلاف", "Key benefit to highlight on packaging"),
            BrandKitFieldSpec("design_style", "checkbox", "نمط التصميم للغلاف", "Packaging Design Style", listOf(
                BrandKitFieldOption("minimal", "بسيط وهادئ", "Minimalist"),
                BrandKitFieldOption("vibrant", "ألوان صاخبة", "Vibrant Colors"),
                BrandKitFieldOption("pattern", "نقوش وزخارف", "Patterns & Textures"),
                BrandKitFieldOption("typographic", "اعتماد على الخطوط", "Typographic Focus"),
            )),
        ),
    ),
)

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun CreativelyBody(preview: Boolean, onBack: () -> Unit = {}, embed: CreativeEmbed? = null) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    val forms = remember { WebData.load(ctx, "lib__formConfigs").optJSONObject("FORM_CONFIGS") ?: JSONObject() }
    var tab by remember { mutableIntStateOf(if (preview && embed == null && PreviewFlags.sub == "pro") 2 else 0) }
    val st = embed?.form ?: remember { CreativeFormState(if (preview && PreviewFlags.sub.substringBefore("@") in listOf("logo", "identity", "video_ad", "brand_kit")) PreviewFlags.sub.substringBefore("@") else "identity") }
    val refs = st.refs; var entity by st::entity; val traits = st.traits; var otherTrait by st::otherTrait
    var genTier by st::genTier
    var mode by st::mode; var logoFmt by st::logoFmt; var idFmt by st::idFmt
    val df = st.df
    var prompt by st::prompt; var logoName by st::logoName
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }; var progress by remember { mutableIntStateOf(0) }
    var videoPolling by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<JSONObject?>(if (preview) JSONObject().put("conceptTitle", tr(R.string.s_e62ff0a8)).put("conceptExplanation", tr(R.string.s_c5f1a8a1)) else null) }
    var designId by remember { mutableStateOf<String?>(null) }; var rating by remember { mutableIntStateOf(0) }; var isRated by remember { mutableStateOf(false) }
    var videoUrl by remember { mutableStateOf<String?>(null) }; var paywall by remember { mutableStateOf(false) }
    var lastPromptUsed by remember { mutableStateOf("") }

    // Brand Kit item selection + sliding right config sheet state (G9-019)
    val selectedKitItems = remember { mutableStateListOf<String>() }
    val kitItemConfigs = remember { mutableStateMapOf<String, BrandKitItemConfig>() }
    var activeKitItemToConfigure by remember { mutableStateOf<String?>(null) }

    // Personal Creations Modal (G9-014)
    var showPersonalGalleryModal by remember { mutableStateOf(false) }
    var personalCreations by remember { mutableStateOf<List<ProGalleryItem>>(emptyList()) }
    LaunchedEffect(showPersonalGalleryModal) {
        if (!preview && showPersonalGalleryModal) {
            runCatching {
                val uid = Backend.uid ?: return@runCatching
                val docs = Backend.fsQuery("generated_media", mapOf("ownerId" to uid), limit = 60)
                personalCreations = docs.mapNotNull { d ->
                    val u = d.optString("mediaUrl").ifBlank { d.optString("url") }
                    if (u.isBlank()) null
                    else ProGalleryItem(
                        id = d.optString("_id", "g-${u.hashCode()}"),
                        type = if (d.optString("type") == "video" || d.optString("mediaType") == "video") "video" else "image",
                        url = u,
                        prompt = d.optString("prompt").ifBlank { d.optString("title") },
                        createdAt = d.optLong("createdAt", System.currentTimeMillis()),
                    )
                }
            }
        }
    }

    val configKey = when (mode) { "video_ad" -> "video_ad"; "brand_kit" -> "brand_kit"; "logo" -> if (logoFmt == "billboard") "billboard" else null; else -> idFmt }
    val fields = configKey?.let { forms.optJSONArray(it) }

    fun buildPrompt(): String {
        val base = if (fields != null) (0 until fields.length()).mapNotNull { i ->
            val f = fields.getJSONObject(i); val v = df[f.optString("id")]
            when {
                v == null -> null
                v is List<*> -> if (v.isEmpty()) null else "${f.label()}:\n - " + v.joinToString("\n - ")
                (v as? String).isNullOrBlank() -> null
                else -> "${f.label()}: $v"
            }
        }.joinToString("\n\n")
        else listOfNotNull(
            prompt.trim().takeIf { it.isNotEmpty() }?.let { "Project Details: $it" },
            logoName.trim().takeIf { it.isNotEmpty() }?.let { "Logo Name: $it" },
        ).joinToString("\n").ifBlank { "Logo Design" }

        if (mode == "brand_kit" && selectedKitItems.isNotEmpty()) {
            val kitSummary = selectedKitItems.mapNotNull { itemId ->
                val spec = BRAND_KIT_ITEMS.firstOrNull { it.id == itemId } ?: return@mapNotNull null
                val cfg = kitItemConfigs[itemId]
                val fieldsLine = cfg?.fields?.entries?.mapNotNull { (k, v) ->
                    val txt = when (v) {
                        is List<*> -> v.joinToString(", ").takeIf { it.isNotBlank() }
                        else -> v.toString().takeIf { it.isNotBlank() }
                    }
                    txt?.let { "$k: $it" }
                }?.joinToString("; ").orEmpty()
                val notes = cfg?.notes?.takeIf { it.isNotBlank() }?.let { " | Notes: $it" }.orEmpty()
                "- ${spec.labelEn} (${spec.labelAr})${if (fieldsLine.isNotBlank()) ": $fieldsLine" else ""}$notes"
            }.joinToString("\n")
            return listOf(base, "Selected Brand Kit Assets:\n$kitSummary").filter { it.isNotBlank() }.joinToString("\n\n")
        }
        return base
    }

    /** The structured request the Brand chat receives from the embedded studio (`studio` on /v1/brand/brief). */
    fun studioPayload(): JSONObject = buildStudioPayload(
        mode = mode, entityType = entity, lang = if (Lang.en) "en" else "ar", prompt = buildPrompt(), modelTier = genTier,
        logoFormat = logoFmt, identityFormat = idFmt, logoName = logoName.trim(), traits = traits.toList(), otherTrait = otherTrait.trim(),
        fieldsConfig = fields, values = df.toMap(), labelOf = { it.label() },
        images = refs.map { (nm, _) -> nm to (st.refRoles[nm] ?: "product") })

    fun generate(concept: String? = null, overridePrompt: String? = null, isEditAction: Boolean = false) {
        val p = concept ?: overridePrompt ?: buildPrompt()
        if (p.isBlank()) { err = WebData.t(ctx, "creative.errorInputCompanyDetails"); return }
        if (!preview && studioLocked("creative")) { PayGate.show = true; return }
        val baseImagePayload = if (isEditAction) result?.optString("imageUrl")?.takeIf { it.isNotBlank() } else null
        lastPromptUsed = p
        hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        busy = true; videoPolling = false; err = null; result = null; videoUrl = null; designId = null; rating = 0; isRated = false; progress = 0
        scope.launch {
            runCatching {
                val rt = if (mode == "video_ad") fields?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("id") == "resultType" } }
                    ?.optJSONArray("options")?.let { o -> (0 until o.length()).map { o.getJSONObject(it) }.firstOrNull { it.optString("labelAr") == df["resultType"] || it.optString("labelEn") == df["resultType"] }?.optString("id") } ?: "video" else null
                val b = JSONObject().put("prompt", p).put("mode", mode).put("logoName", logoName).put("chatId", "creatively_${mode}_${System.currentTimeMillis()}")
                if (mode == "identity") b.put("identityFormat", idFmt)
                if (mode == "logo") b.put("logoFormat", logoFmt)
                if (mode == "video_ad") {
                    b.put("resultType", rt)
                    b.put("videoDuration", (df["videoDuration"] as? String)?.takeIf { it.isNotBlank() } ?: "5s")
                    b.put("videoResolution", (df["videoResolution"] as? String)?.takeIf { it.isNotBlank() } ?: "720p")
                    if (rt == "video") {
                        b.put("model", NAJE_VIDEO_STUDIO_MODEL)
                        b.put("modelLabel", NAJE_VIDEO_STUDIO_LABEL)
                    }
                    (df["aspectRatio"] as? String)?.let { b.put("aspectRatio", it.replace('_', ':')) }
                }
                concept?.let { b.put("selectedConceptPrompt", it) }
                baseImagePayload?.let { b.put("baseImage", it) }
                b.put("entityType", entity).put("lang", if (Lang.en) "en" else "ar").put("selectedTraits", JSONArray(traits.toList())).put("otherTrait", otherTrait)
                    .put("productImages", JSONArray(refs.map { it.second })).put("useCreativePro", genTier == "pro").put("complexity", when (genTier) { "lite" -> "low"; "pro" -> "high"; else -> "medium" })
                val d = Backend.creatively(b)
                when {
                    d.optString("type") == "concepts" -> result = d
                    d.optString("type") == "video_operation" -> {
                        val op = d.optString("operationName")
                        result = d
                        videoPolling = true
                        val pollRes = pollCreativelyVideo(ctx, op) { pct -> progress = pct }
                        videoPolling = false
                        if (pollRes.url != null) {
                            videoUrl = pollRes.url
                            runCatching {
                                val uid = Backend.uid ?: return@runCatching
                                Backend.fsCreate("generated_media", JSONObject().put("ownerId", uid).put("userId", uid).put("type", "video").put("mediaType", "video").put("mediaUrl", pollRes.url).put("prompt", d.optString("conceptTitle").ifBlank { p }).put("studio", "creativelyAI").put("createdAt", System.currentTimeMillis()))
                            }
                        } else if (pollRes.error != null) {
                            err = pollRes.error
                        }
                    }
                    else -> {
                        result = d
                        runCatching {
                            val uid = Backend.uid ?: return@runCatching
                            designId = Backend.fsCreate("creatively_designs", JSONObject().put("url", d.optString("imageUrl")).put("prompt", p).put("type", mode).put("conceptTitle", d.optString("conceptTitle")).put("conceptExplanation", d.optString("conceptExplanation")).put("ownerId", uid).put("userId", uid).put("createdAt", java.time.Instant.now().toString()))
                            Backend.fsCreate("generated_media", JSONObject().put("ownerId", uid).put("userId", uid).put("type", "image").put("mediaType", "image").put("mediaUrl", d.optString("imageUrl")).put("prompt", d.optString("conceptTitle").ifBlank { p }).put("studio", "creativelyAI").put("createdAt", System.currentTimeMillis()))
                        }
                    }
                }
            }.onFailure { e -> if ((e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true) paywall = true else err = humanError(e) }
            videoPolling = false
            busy = false
        }
    }

    if (embed == null && tab == 1) {
        CreativelyGallery(preview = preview, onBack = { tab = 0 })
        return
    }
    if (embed == null && tab == 2) {
        CreativeAiProChat(
            preview = preview,
            onClose = { tab = 0 },
            onSwitchToStandard = { tab = 0 },
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (embed == null) {
                FaceBar("Creatively Studio", Icons.Outlined.Palette, "studio", { tab = if (it == "gallery") 1 else 0 }, onBack)
                // Studio quick bar: Creative AI Pro chat launcher (G9-007) + Personal Library Modal (G9-014)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { tab = 2 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (IsDark) Color(0x1AF59E0B) else Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, if (IsDark) Color(0x4DF59E0B) else Color(0xFFFDE68A)),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(15.dp), tint = Color(0xFFF59E0B))
                            Text(
                                if (Lang.en) "Creative AI Pro" else "المساعد الفائق Pro",
                                color = if (IsDark) Color(0xFFFCD34D) else Color(0xFF92400E),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Surface(
                        onClick = { showPersonalGalleryModal = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (IsDark) Color.White.copy(alpha = 0.05f) else Color(0xFFF4F4F5),
                        border = BorderStroke(1.dp, Line),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.History, null, Modifier.size(15.dp), tint = Color(0xFFF59E0B))
                            Text(
                                WebData.t(ctx, "creative.m272", if (Lang.en) "My Library" else "مكتبتي الفنية"),
                                color = Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (personalCreations.isNotEmpty()) {
                                Surface(shape = CircleShape, color = Color(0x26F59E0B)) {
                                    Text(
                                        "${personalCreations.size}",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        color = if (IsDark) Color(0xFFFBBF24) else Color(0xFFB45309),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val formScroll = embed?.form?.scroll ?: rememberScrollState(); if (preview && PreviewFlags.sub.endsWith("@form")) LaunchedEffect(formScroll.maxValue) { formScroll.scrollTo(1500.coerceAtMost(formScroll.maxValue)) }
            Column(Modifier.weight(1f).verticalScroll(formScroll).padding(20.dp).animateContentSize()) {
                // Quiet open — no engine badge, no hype journey copy.
                Text(WebData.t(ctx, "creative.workspaceTitle", if (Lang.en) "What are you making?" else "شو بدك تصمّم؟"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
                Text(WebData.t(ctx, "creative.workspaceSub", if (Lang.en) "Pick a type, fill in the details, then create." else "اختر النوع، عبّي التفاصيل، واضغط إنشاء."),
                    Modifier.padding(top = 6.dp, bottom = 16.dp), color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
                // 2×2 mode grid
                val modes = listOf(
                    Triple("logo", Icons.Outlined.Image, Triple("creative.logoCardTitle", if (Lang.en) "Logo" else "شعار", if (Lang.en) "A mark for your name or product." else "علامة لاسمك أو منتجك.")),
                    Triple("identity", Icons.Outlined.Tag, Triple("creative.identityCardTitle", if (Lang.en) "Identity" else "هوية", if (Lang.en) "Posts, covers, cards — one look." else "منشورات وبطاقات بنفس الروح.")),
                    Triple("doodle", Icons.Outlined.Draw, Triple("creative.doodleCardTitle", if (Lang.en) "Doodle" else "رسمة", if (Lang.en) "Sketch a frame, then animate it." else "ارسم إطاراً وحرّكه.")),
                    Triple("video_ad", Icons.Outlined.Movie, Triple("creative.videoCardTitle", if (Lang.en) "Video ad" else "إعلان فيديو", if (Lang.en) "A short promotional clip." else "مقطع ترويجي قصير.")),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    modes.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (id, ic, labels) ->
                                val (titleKey, titleFb, descFb) = labels
                                val on = mode == id || (id == "identity" && mode == "brand_kit")
                                Column(Modifier.weight(1f).gOption(on, 16.dp).clickable { mode = id; df.clear() }.padding(14.dp)) {
                                    Icon(ic, null, Modifier.size(16.dp), tint = Ink)
                                    Text(WebData.t(ctx, titleKey, titleFb), Modifier.padding(top = 10.dp), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Text(WebData.t(ctx, titleKey.replace("Title", "Desc"), descFb), Modifier.padding(top = 4.dp), color = Muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2)
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                // ---- form panel ----
                Column(Modifier.fillMaxWidth().padding(top = 14.dp).tile(18.dp).padding(14.dp)) {
                    if (mode == "doodle") { DoodlePad { prompt = it; mode = "video_ad" }; return@Column }
                    when (mode) {
                        "logo" -> {
                            Text(WebData.t(ctx, "creative.selectLogoType", if (Lang.en) "Logo format" else "نوع الشعار"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Seg(LOGO_FORMATS.map { (id, k) -> id to WebData.t(ctx, k, id) }, logoFmt) { logoFmt = it }
                        }
                        "identity", "brand_kit" -> {
                            Text(WebData.t(ctx, "creative.selectIdentityType", if (Lang.en) "Format" else "الصيغة"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            val idOpts = ID_FORMATS.map { it.first to WebData.t(ctx, it.second, it.first) } + ("brand_kit" to WebData.t(ctx, "creative.welcome.card.app_brand_kit.name", if (Lang.en) "Brand kit" else "طقم الهوية"))
                            Seg(idOpts, if (mode == "brand_kit") "brand_kit" else idFmt) { id ->
                                if (id == "brand_kit") mode = "brand_kit" else { mode = "identity"; idFmt = id }; df.clear()
                            }
                        }
                    }
                    // upload
                    val up = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()) { us -> us.take(4 - refs.size).forEach { u ->
                        val name = runCatching {
                            ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                                if (c.moveToFirst()) c.getString(0) else null
                            }
                        }.getOrNull()?.takeIf { !it.isNullOrBlank() } ?: "photo_${refs.size + 1}.jpg"
                        runCatching { encodeImage(ctx, u) }.getOrNull()?.let { enc ->
                            var nm = name; var n = 2; while (refs.any { it.first == nm }) { nm = name.substringBeforeLast('.', name) + "_$n." + name.substringAfterLast('.', "jpg"); n++ }
                            refs.add(nm to "data:image/jpeg;base64,$enc") }
                    } }
                    CLabel(Icons.Outlined.FileUpload, WebData.t(ctx, when { mode == "video_ad" -> "creative.uploadProductTitleVideo"; mode == "logo" && logoFmt == "billboard" -> "creative.uploadProductTitleBillboard"; else -> "creative.uploadProductTitle" }), Modifier.padding(top = 14.dp))
                    Column(Modifier.fillMaxWidth().najeGlass(12.dp, 3.dp).clickable { up.launch("image/*") }.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (refs.isEmpty()) { Icon(Icons.Outlined.FileUpload, null, Modifier.size(18.dp), tint = Muted); Text(WebData.t(ctx, "creative.uploadPlaceholder"), Modifier.padding(top = 6.dp), color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center) }
                        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { refs.forEachIndexed { i, (name, r) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box { AsyncImage(android.util.Base64.decode(r.substringAfter(","), 0), null, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                                    Icon(Icons.Outlined.Close, null, Modifier.align(Alignment.TopEnd).size(16.dp).background(Tile, RoundedCornerShape(8.dp)).clickable { refs.removeAt(i) }, tint = Ink) }
                                Text(name.take(14), color = Muted, fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                            } } } }
                    if (embed != null && refs.isNotEmpty()) {
                        refs.forEach { (nm, _) ->
                            val role = st.refRoles[nm] ?: "product"
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(nm.take(16), Modifier.width(92.dp), color = Muted, fontSize = 11.sp, maxLines = 1)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("product" to (if (Lang.en) "Product" else "منتج"), "logo" to (if (Lang.en) "Old logo" else "شعار قديم"), "reference" to (if (Lang.en) "Reference" else "مرجع"), "other" to (if (Lang.en) "Other" else "آخر")).forEach { (r, l) ->
                                        CChip(role == r, l) { st.refRoles[nm] = r } } }
                            }
                        }
                    }
                    Text(if (Lang.en) "Plain backgrounds work best" else "الخلفيات البسيطة أفضل", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    // Step 1 — who
                    Text(if (Lang.en) "1 · Who is this for?" else "١ · لمين التصميم؟", Modifier.padding(top = 18.dp, bottom = 8.dp), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Seg(listOf("company", "individual", "non_profit", "government").map { it to WebData.t(ctx, "creative.entity.$it") }, entity) { entity = it }
                    // Step 2 — what
                    Text(if (Lang.en) "2 · What should it say?" else "٢ · شو المحتوى؟", Modifier.padding(top = 18.dp, bottom = 8.dp), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (fields == null) {
                        OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth().heightIn(min = 110.dp), placeholder = { Text(WebData.t(ctx, if (mode == "identity" && idFmt == "logo_and_identity") "creative.ph.logoIdentity" else "creative.ph.logo"), fontSize = 13.sp) }, shape = RoundedCornerShape(12.dp))
                        CBox { Text(WebData.t(ctx, "creative.logoNameQuestion"), color = Ink, fontSize = 12.sp); OutlinedTextField(logoName, { logoName = it }, Modifier.fillMaxWidth().padding(top = 6.dp), placeholder = { Text(if (Lang.en) "Enter name here..." else "اكتب الاسم هنا...", fontSize = 13.sp) }, singleLine = true, shape = RoundedCornerShape(10.dp)) }
                        if (mode == "logo") CBox { Text(WebData.t(ctx, if (logoFmt == "app_icon") "creative.traitsQuestionIcon" else "creative.traitsQuestionLogo"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
                            FlowRow(maxItemsInEachRow = 3) { (0..26).forEach { i -> val l = WebData.t(ctx, "creative.trait.$i"); val on = l in traits
                                Row(Modifier.weight(1f).clickable { if (on) traits.remove(l) else traits.add(l) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(if (on) Ink else Tile).border(1.dp, if (on) Ink else Line, RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) { if (on) Icon(Icons.Outlined.Check, null, Modifier.size(11.dp), tint = Paper) }
                                    Text(l, Modifier.padding(start = 6.dp), fontSize = 11.sp, color = Ink, maxLines = 1) } } }
                            OutlinedTextField(otherTrait, { otherTrait = it }, Modifier.fillMaxWidth().padding(top = 8.dp), placeholder = { Text(WebData.t(ctx, "creative.otherTraits"), fontSize = 12.sp) }, singleLine = true, shape = RoundedCornerShape(10.dp)) }
                    } else {
                        (0 until fields.length()).forEach { i ->
                            val f = fields.getJSONObject(i)
                            val fId = f.optString("id")
                            if (fId == "videoDuration") {
                                val rtStr = (df["resultType"] as? String).orEmpty()
                                val isVid = rtStr.isBlank() || rtStr.contains("Video", ignoreCase = true) || rtStr.contains("فيديو")
                                if (!isVid) return@forEach
                            }
                            if (f.optString("type") != "image_upload") CBox { FormField(f, df, busy) }
                        }
                    }

                    // Brand Kit elements selector (G9-019)
                    if (mode == "brand_kit") {
                        BrandKitSelectorGrid(
                            selectedItems = selectedKitItems,
                            onSelectAll = {
                                selectedKitItems.clear()
                                BRAND_KIT_ITEMS.forEach { item ->
                                    selectedKitItems.add(item.id)
                                    if (!kitItemConfigs.containsKey(item.id)) {
                                        kitItemConfigs[item.id] = BrandKitItemConfig(item.defaultDimension, item.defaultQuality)
                                    }
                                }
                            },
                            onClearAll = { selectedKitItems.clear() },
                            onToggle = { item ->
                                if (item.id in selectedKitItems) {
                                    selectedKitItems.remove(item.id)
                                } else {
                                    selectedKitItems.add(item.id)
                                    if (!kitItemConfigs.containsKey(item.id)) {
                                        kitItemConfigs[item.id] = BrandKitItemConfig(item.defaultDimension, item.defaultQuality)
                                    }
                                }
                            },
                            onConfigure = { item -> activeKitItemToConfigure = item.id },
                        )
                    }

                    if (mode != "video_ad") { Text(if (embed != null) (if (Lang.en) "Quality" else "الجودة") else WebData.t(ctx, "creative.chooseModel"), Modifier.padding(top = 12.dp, bottom = 6.dp), color = Ink, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(Triple("lite", if (embed != null) (if (Lang.en) "Lite" else "لايت") else "Naje Imagine Lite", "0.5"), Triple("standard", if (embed != null) (if (Lang.en) "Standard" else "عادي") else "Naje Imagine", "1"), Triple("pro", if (embed != null) (if (Lang.en) "Pro" else "برو") else "Naje Imagine Pro", "1.5")).forEach { (id, n, _) -> val on = genTier == id
                            Column(Modifier.weight(1f).gOption(on, 10.dp).clickable { genTier = id }.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(n, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1)
                            } } } }
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
                    Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                        Button({ generate() }, Modifier.height(46.dp).pressScale(), enabled = !busy, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background), contentPadding = PaddingValues(horizontal = 22.dp)) {
                            Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp))
                            Text(WebData.t(ctx, "creative.startInnovatingBtn", tr(R.string.s_a761ed65)), fontWeight = FontWeight.SemiBold, fontSize = 13.sp) } }
                }
                Spacer(Modifier.height(20.dp))

                // Loading / Video Progress (G9-024)
                if (busy || videoPolling) {
                    if (mode == "video_ad" || videoPolling) {
                        VideoProcessingBar(progress = progress)
                        Spacer(Modifier.height(10.dp))
                        InkPlaceholder("video", 16f / 9f, if (progress > 0) "$progress%" else (if (Lang.en) "Processing video..." else "جاري معالجة الفيديو..."))
                    } else {
                        InkPlaceholder("image", 1f, tr(R.string.s_3c7255bc))
                    }
                }

                // Results: Concepts (G9-013), Image Result Card (G9-017), Video Result
                result?.let { r ->
                    // 5-Card Concept Options Grid (G9-013)
                    r.optJSONArray("concepts")?.let { cs ->
                        val conceptList = (0 until cs.length()).mapNotNull { cs.optJSONObject(it) }
                        if (conceptList.isNotEmpty() && r.optString("imageUrl").isBlank()) {
                            CreativeConceptsGrid(
                                concepts = conceptList,
                                busy = busy,
                                onSelect = { draftPrompt -> generate(concept = draftPrompt) },
                            )
                        }
                    }

                    // Full Image Result Card (G9-017)
                    r.optString("imageUrl").takeIf { it.isNotBlank() }?.let { url ->
                        CreativeImageResultCard(
                            imageUrl = url,
                            mode = mode,
                            logoName = logoName,
                            conceptTitle = r.optString("conceptTitle").takeIf { it.isNotBlank() },
                            conceptExplanation = r.optString("conceptExplanation").takeIf { it.isNotBlank() },
                            brandKitSlogan = if (mode == "brand_kit") r.optString("brandKitSlogan").takeIf { it.isNotBlank() } else null,
                            brandKitColors = if (mode == "brand_kit") r.optJSONArray("brandKitColors") else null,
                            brandKitTypography = if (mode == "brand_kit") r.optString("brandKitTypography").takeIf { it.isNotBlank() } else null,
                            brandKitGuidelines = if (mode == "brand_kit") r.optString("brandKitGuidelines").takeIf { it.isNotBlank() } else null,
                            rating = rating,
                            isRated = isRated,
                            busy = busy,
                            onRate = { star ->
                                rating = star
                                isRated = true
                                designId?.let { id ->
                                    scope.launch {
                                        runCatching { Backend.call("/api/creatively/designs/rate", JSONObject().put("id", id).put("rating", star)) }
                                    }
                                }
                            },
                            onRedesign = {
                                val note = if (Lang.en) {
                                    "\n\n[REDESIGN - DEEP BRAINSTORM]: Please strictly maintain the user's original concept, core requests, and selected options with absolute precision and dedication. Re-architect and redesign this with spectacular new colors, ground-breaking creative concepts, and a completely refreshed, highly refined visual layout detailed down to every single pixel, while keeping the original brand identity, function, name, and elements fully intact."
                                } else {
                                    "\n\n[إعادة التصميم - عصف ذهني متعمق]: يرجى الحفاظ على الفكرة الأساسية وطلب المستخدم الأصلي والخيارات المحددة بدقة تامة وبأعلى درجات الالتزام. أعد ابتكار التصميم بمفهوم جديد كلياً وألوان مذهلة وتفاصيل فائقة الجودة في كل بكسل، ولكن دون نسيان أو تجاهل الهوية الأصلية والوظيفة والاسم وعناصر العلامة التجارية."
                                }
                                generate(overridePrompt = lastPromptUsed.ifBlank { buildPrompt() } + note)
                            },
                            onApplyEdit = { editRequest ->
                                val tag = if (Lang.en) "\n\nRequested revisions to update design:\n" else "\n\nالتعديلات المطلوبة لتحديث التصميم:\n"
                                val newP = lastPromptUsed.ifBlank { buildPrompt() } + tag + editRequest
                                generate(overridePrompt = newP, isEditAction = true)
                            },
                            onNew = {
                                prompt = ""
                                result = null
                                videoUrl = null
                                refs.clear()
                                err = null
                                rating = 0
                                isRated = false
                                designId = null
                            },
                        )
                    } ?: run {
                        // Preview / text-only concept explanation fallback when no imageUrl
                        if (r.optJSONArray("concepts") == null) {
                            r.optString("conceptTitle").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.padding(top = 16.dp)) }
                            r.optString("conceptExplanation").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
                        }
                    }

                    // Video Result Card
                    videoUrl?.let { vUrl ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = if (IsDark) Color(0xE618181B) else Color.White,
                            border = BorderStroke(1.dp, Line),
                        ) {
                            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    WebData.t(ctx, "creative.m019", if (Lang.en) "Video successfully generated!" else "تم تجهيز الفيديو بنجاح!"),
                                    color = Ink,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                MediaItem(vUrl)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { downloadDesign(ctx, vUrl, isVideo = true) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(Ink, Paper),
                                    ) {
                                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(WebData.t(ctx, "creative.m018", if (Lang.en) "Download Video" else "تحميل الفيديو"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { videoUrl = null; result = null; prompt = ""; refs.clear() },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(WebData.t(ctx, "creative.newBtn", if (Lang.en) "New" else "جديد"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Brand Kit Sliding Right Configuration Sheet (G9-019)
        BrandKitConfigSheet(
            activeItemId = activeKitItemToConfigure,
            existingConfig = activeKitItemToConfigure?.let { kitItemConfigs[it] },
            isSelected = activeKitItemToConfigure?.let { it in selectedKitItems } == true,
            onSave = { itemId, newCfg ->
                kitItemConfigs[itemId] = newCfg
                if (itemId !in selectedKitItems) selectedKitItems.add(itemId)
                activeKitItemToConfigure = null
            },
            onRemove = { itemId ->
                selectedKitItems.remove(itemId)
                activeKitItemToConfigure = null
            },
            onDismiss = { activeKitItemToConfigure = null },
        )
    }

    if (showPersonalGalleryModal) {
        CreativeGalleryModal(
            items = personalCreations,
            onDelete = { id -> personalCreations = personalCreations.filterNot { it.id == id } },
            onDismiss = { showPersonalGalleryModal = false },
        )
    }
    if (paywall) PaywallSheet { paywall = false }
}

/** 5-Card Creative Concepts Grid (G9-013): philosophyName, artMovementUsed badge, whyItWorks, purple-600 Generate This Design button. */
@Composable
internal fun CreativeConceptsGrid(
    concepts: List<JSONObject>,
    busy: Boolean,
    onSelect: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = if (dark) Color(0xE618181B) else Color.White,
        border = BorderStroke(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)),
        shadowElevation = if (dark) 0.dp else 4.dp,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (Lang.en) "5 Unique Creative Concepts Synthesized for Your Brand:" else "5 مفاهيم إبداعية فريدة تم استنباطها لعلامتك:",
                color = Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = if (Lang.en) "Select the creative philosophy that best fits your vision to generate your design:" else "اختر المفهوم الفلسفي الأنسب لرؤيتك ورح يولّد الاستوديو التصميم فوراً:",
                color = Muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            concepts.forEachIndexed { idx, c ->
                val title = c.optString("philosophyName")
                    .ifBlank { c.optString("title") }
                    .ifBlank { c.optString("name") }
                    .ifBlank { WebData.t(ctx, "creative.conceptFallback", if (Lang.en) "Concept ${idx + 1}" else "مفهوم ${idx + 1}").replace("{{n}}", "${idx + 1}") }
                val artMovement = c.optString("artMovementUsed").takeIf { it.isNotBlank() }
                val synthesisPrinciple = c.optString("synthesisPrincipleUsed").takeIf { it.isNotBlank() }
                val desc = c.optString("whyItWorks")
                    .ifBlank { c.optString("description") }
                    .ifBlank { c.optString("explanation") }
                    .ifBlank { c.optString("prompt") }
                val draftPrompt = c.optString("imagePromptDraft")
                    .ifBlank { c.optString("prompt") }
                    .ifBlank { c.optString("description") }
                    .ifBlank { title }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (dark) Color(0xFF121216) else Color(0xFFFAFAFA),
                    border = BorderStroke(1.dp, if (dark) Color(0xE627272A) else Color(0xFFE4E4E7)),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x1AA855F7))
                                    .border(1.dp, Color(0x33A855F7), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${idx + 1}",
                                    color = if (dark) Color(0xFFC084FC) else Color(0xFF9333EA),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            artMovement?.let { mov ->
                                Surface(
                                    shape = CircleShape,
                                    color = if (dark) Color(0x663B0764) else Color(0xFFFAF5FF),
                                    border = BorderStroke(1.dp, if (dark) Color(0x996B21A8) else Color(0xFFE9D5FF)),
                                ) {
                                    Text(
                                        mov,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        color = if (dark) Color(0xFFD8B4FE) else Color(0xFF7E22CE),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
                        synthesisPrinciple?.let { sp ->
                            Text(sp, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                        if (desc.isNotBlank()) {
                            Text(desc, color = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B), fontSize = 13.sp, lineHeight = 19.sp)
                        }

                        Button(
                            onClick = { onSelect(draftPrompt) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().pressScale(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF9333EA), // purple-600
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (Lang.en) "Generate This Design" else "توليد هذا التصميم الآن",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Full Image Result Card (G9-017): max-h 70vh image, PNG & SVG download, Redesign, Edit box, 5-star amber glow rating, Concept explanation. */
@Composable
private fun CreativeImageResultCard(
    imageUrl: String,
    mode: String,
    logoName: String,
    conceptTitle: String?,
    conceptExplanation: String?,
    brandKitSlogan: String?,
    brandKitColors: JSONArray?,
    brandKitTypography: String?,
    brandKitGuidelines: String?,
    rating: Int,
    isRated: Boolean,
    busy: Boolean,
    onRate: (Int) -> Unit,
    onRedesign: () -> Unit,
    onApplyEdit: (String) -> Unit,
    onNew: () -> Unit,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val maxImgHeight = (LocalConfiguration.current.screenHeightDp * 0.70f).dp
    var zoom by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var editInput by remember { mutableStateOf("") }

    val cardBg = if (dark) Color(0xE618181B) else Color.White
    val subBg = if (dark) Color(0x9909090B) else Color(0xFFFAFAFA)
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderCol),
        shadowElevation = if (dark) 0.dp else 3.dp,
    ) {
        Column(
            Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (mode == "logo") {
                    WebData.t(ctx, "creative.resultLogoHeader", if (Lang.en) "Your Logo" else "الشعار الخاص بك")
                } else {
                    WebData.t(ctx, "creative.resultIdentityHeader", if (Lang.en) "Your Visual Identity" else "الهوية البصرية الخاصة بك")
                },
                color = Ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )

            // Generated image (max-h 70vh, object-contain)
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (dark) Color(0xFF09090B) else Color(0xFFF4F4F5))
                    .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                    .clickable { zoom = true },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(imageUrl).crossfade(true).build(),
                    contentDescription = "Generated Design",
                    modifier = Modifier.fillMaxWidth().heightIn(max = maxImgHeight),
                    contentScale = ContentScale.Fit,
                )
            }

            if ((mode == "logo" || mode == "identity" || mode == "brand_kit") && UserFlags.motion) {
                TextButton({ IdentSeed.url = imageUrl; IdentSeed.name = logoName; OpenStudio.id = "ident" }) {
                    Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (Lang.en) "Use as Ident" else "استخدم كمعرّف")
                }
            }

            // Action Buttons: Download PNG, Download SVG, Redesign, Edit Design, New
            val dlLabel = if (Lang.en) "Download" else "تحميل"
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { downloadDesign(ctx, imageUrl, isVideo = false) },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dark) Color.White else Color(0xFF09090B),
                            contentColor = if (dark) Color(0xFF09090B) else Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("$dlLabel (PNG)", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(
                        onClick = { downloadSvgDesign(ctx, imageUrl, mode) },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dark) Color.White else Color(0xFF09090B),
                            contentColor = if (dark) Color(0xFF09090B) else Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("$dlLabel (SVG)", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRedesign,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderCol),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Outlined.AutoFixHigh, null, Modifier.size(15.dp), tint = Ink)
                        Spacer(Modifier.width(5.dp))
                        Text(WebData.t(ctx, "creative.redesignBtn", if (Lang.en) "Re-design" else "إعادة التصميم"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { isEditing = !isEditing },
                        enabled = !busy,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderCol),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Outlined.AutoFixHigh, null, Modifier.size(15.dp), tint = Ink)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (isEditing) WebData.t(ctx, "creative.cancelEditBtn", if (Lang.en) "Cancel Edit" else "إلغاء التعديل")
                            else WebData.t(ctx, "creative.editDesignBtn", if (Lang.en) "Edit Design" else "تعديل التصميم"),
                            color = Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onNew,
                        modifier = Modifier.height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderCol),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(15.dp), tint = Ink)
                        Spacer(Modifier.width(4.dp))
                        Text(WebData.t(ctx, "creative.newBtn", if (Lang.en) "New" else "جديد"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            // Expandable Edit Design Textarea
            AnimatedVisibility(visible = isEditing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = subBg,
                    border = BorderStroke(1.dp, borderCol),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            WebData.t(ctx, "creative.editLabel", if (Lang.en) "Write your edit requests" else "اكتب طلبات التعديل الخاصة بك"),
                            color = Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = editInput,
                            onValueChange = { editInput = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
                            placeholder = {
                                Text(
                                    WebData.t(ctx, "creative.editPlaceholder", if (Lang.en) "Example: Make the colors closer to blue, the concept is great but I want it to look more corporate..." else "مثال: اجعل الألوان أقرب للأزرق، الفكرة ممتازة لكن أريدها أن تبدو رسمية أكثر..."),
                                    fontSize = 12.sp,
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = creativelyFieldColors(),
                        )
                        Button(
                            onClick = {
                                val trimmed = editInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    isEditing = false
                                    editInput = ""
                                    onApplyEdit(trimmed)
                                }
                            },
                            enabled = editInput.isNotBlank() && !busy,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (dark) Color.White else Color(0xFF09090B),
                                contentColor = if (dark) Color(0xFF09090B) else Color.White,
                            ),
                        ) {
                            Text(
                                if (busy) WebData.t(ctx, "creative.m015", if (Lang.en) "Revising design..." else "جاري تعديل التصميم...")
                                else WebData.t(ctx, "creative.applyEditBtn", if (Lang.en) "Apply Edits" else "تطبيق التعديلات"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }

            // 5-Star Rating Card with Amber-400 Fill & Radial Glow Drop-Shadow
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = subBg,
                border = BorderStroke(1.dp, borderCol),
            ) {
                Column(
                    Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        WebData.t(ctx, "creative.m014", if (Lang.en) "What do you think of this design?" else "شو رأيك بهاد التصميم؟"),
                        color = Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        (1..5).forEach { star ->
                            val selected = star <= rating
                            val scale by animateFloatAsState(if (selected) 1.1f else 1f, label = "starScale$star")
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .drawBehind {
                                        if (selected) {
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(Color(0x80FBBF24), Color.Transparent),
                                                    center = center,
                                                    radius = size.minDimension * 0.65f,
                                                ),
                                            )
                                        }
                                    }
                                    .clip(CircleShape)
                                    .clickable(enabled = !isRated) { onRate(star) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "$star",
                                    modifier = Modifier.size(34.dp),
                                    tint = if (selected) Color(0xFFFBBF24) else Color(0xFF64748B),
                                )
                            }
                        }
                    }
                    if (isRated) {
                        Text(
                            WebData.t(ctx, "creative.m013", if (Lang.en) "Thank you for your feedback!" else "شكراً لتقييمك! نحنا منتعلم ومنتطور بفضلك."),
                            color = Color(0xFFFBBF24),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Brand Kit Visual Strategy Pack OR Concept Explanation Card
            if (mode == "brand_kit" && (brandKitSlogan != null || brandKitColors != null || brandKitTypography != null || brandKitGuidelines != null)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = subBg,
                    border = BorderStroke(1.dp, borderCol),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), tint = Color(0xFF10B981))
                            Text(WebData.t(ctx, "creative.m012", if (Lang.en) "Brand Visual Strategy Pack" else "حزمة استراتيجية الهوية البصرية"), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                        }
                        if (!conceptTitle.isNullOrBlank() && !conceptExplanation.isNullOrBlank()) {
                            Text(conceptTitle, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(conceptExplanation, color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
                        }
                        brandKitSlogan?.let { sl ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = if (dark) Color(0x33064E3B) else Color(0x80ECFDF5),
                                border = BorderStroke(1.dp, if (dark) Color(0x99065F46) else Color(0xFFA7F3D0)),
                            ) {
                                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(WebData.t(ctx, "creative.m011", if (Lang.en) "Suggested Slogan" else "الشعار اللفظي المقترح"), color = Color(0xFF10B981), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("“$sl”", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                        brandKitColors?.let { cs ->
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (0 until cs.length()).forEach { i ->
                                    val raw = cs.opt(i).let { if (it is JSONObject) it.optString("hex") else it.toString() }.trim()
                                    val hex = if (raw.startsWith("#")) raw else "#$raw"
                                    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()?.let { c ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(c)
                                                    .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                                                    .pointerInput(hex) {
                                                        detectTapGestures(onLongPress = { android.widget.Toast.makeText(ctx, hex, android.widget.Toast.LENGTH_SHORT).show() })
                                                    }
                                            )
                                            Text(hex.uppercase(Locale.US), fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Muted, modifier = Modifier.padding(top = 4.dp))
                                        }
                                    }
                                }
                            }
                        }
                        brandKitTypography?.let { typo ->
                            Text(WebData.t(ctx, "creative.m009", if (Lang.en) "Recommended Typography" else "الخطوط المقترحة"), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(typo, color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
                        }
                        brandKitGuidelines?.let { g ->
                            Text(WebData.t(ctx, "creative.m008", if (Lang.en) "Brand Usage Guidelines" else "دليل إرشادات استخدام الهوية"), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(g, color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
                        }
                    }
                }
            } else if (!conceptTitle.isNullOrBlank() && !conceptExplanation.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = subBg,
                    border = BorderStroke(1.dp, borderCol),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), tint = if (dark) Color(0xFFC084FC) else Color(0xFF9333EA))
                            Text(conceptTitle, color = if (dark) Color(0xFFD8B4FE) else Color(0xFF7E22CE), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(conceptExplanation, color = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B), fontSize = 14.sp, lineHeight = 22.sp)
                    }
                }
            }
        }
    }

    if (zoom) ZoomDialog(imageUrl, { zoom = false })
}

/** Exact SVG wrapper generator & save to Downloads (G9-017, matching CreativelyAI.tsx lines 3705-3713). */
internal fun downloadSvgDesign(ctx: Context, imageUrl: String, mode: String) {
    if (imageUrl.isBlank()) return
    val svgContent = """<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024"><image href="$imageUrl" width="1024" height="1024"/></svg>"""
    val fileName = "creative-ai-$mode-${System.currentTimeMillis()}.svg"
    runCatching {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/svg+xml")
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
            }
        }
        val collection = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
        } else {
            android.provider.MediaStore.Files.getContentUri("external")
        }
        ctx.contentResolver.insert(collection, values)?.let { uri ->
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(svgContent.toByteArray(Charsets.UTF_8)) }
        }
        android.widget.Toast.makeText(ctx, if (Lang.en) "SVG saved to Downloads" else "انحفظ ملف SVG بالتنزيلات", android.widget.Toast.LENGTH_SHORT).show()
    }.onFailure {
        android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't save SVG" else "ما قدرنا نحفظ ملف SVG", android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** Brand Kit 10-item selection grid (G9-019). */
@Composable
private fun BrandKitSelectorGrid(
    selectedItems: List<String>,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onToggle: (BrandKitItemSpec) -> Unit,
    onConfigure: (BrandKitItemSpec) -> Unit,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    Column(Modifier.fillMaxWidth().padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), tint = Color(0xFFFBBF24))
            Text(
                WebData.t(ctx, "creative.m039", if (Lang.en) "Select Brand Identity elements:" else "حدد عناصر الهوية البصرية المطلوب تضمينها:"),
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = onSelectAll,
                shape = RoundedCornerShape(10.dp),
                color = Color(0x26D946EF),
                border = BorderStroke(1.dp, Color(0x66D946EF)),
            ) {
                Text(
                    WebData.t(ctx, "creative.m037", if (Lang.en) "Select All (10/10)" else "تحديد كافة العناصر (10/10)"),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    color = if (dark) Color(0xFFF0ABFC) else Color(0xFFA21CAF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (selectedItems.isNotEmpty()) {
                Surface(
                    onClick = onClearAll,
                    shape = RoundedCornerShape(10.dp),
                    color = if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFFF4F4F5),
                    border = BorderStroke(1.dp, Line),
                ) {
                    Text(
                        WebData.t(ctx, "creative.m036", if (Lang.en) "Clear All" else "إلغاء تحديد الكل"),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        color = Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        BRAND_KIT_ITEMS.forEach { item ->
            val isSelected = item.id in selectedItems
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) {
                    if (dark) Color(0x33064E3B) else Color(0xB3ECFDF5)
                } else {
                    if (dark) Color(0xCC18181B) else Color.White
                },
                border = BorderStroke(
                    if (isSelected) 1.5.dp else 1.dp,
                    if (isSelected) Color(0xFF10B981) else Line,
                ),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) Color(0x3310B981) else if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(item.icon, null, Modifier.size(20.dp), tint = if (isSelected) Color(0xFF10B981) else Muted)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                WebData.t(ctx, "creative.kit.${item.id}.label", if (Lang.en) item.labelEn else item.labelAr),
                                color = Ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                WebData.t(ctx, "creative.kit.${item.id}.desc", if (Lang.en) item.descEn else item.descAr),
                                color = Muted,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = { onConfigure(item) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5),
                            border = BorderStroke(1.dp, Line),
                        ) {
                            Text(
                                if (isSelected) WebData.t(ctx, "creative.m034", if (Lang.en) "Edit Options" else "تعديل الخيارات")
                                else WebData.t(ctx, "creative.m033", if (Lang.en) "Configure" else "تخصيص الخيارات"),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                color = Ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = { onToggle(item) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color(0xFF059669) else if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5),
                            border = if (isSelected) null else BorderStroke(1.dp, Line),
                        ) {
                            Text(
                                if (isSelected) WebData.t(ctx, "common.remove", if (Lang.en) "Remove" else "إزالة")
                                else WebData.t(ctx, "common.select", if (Lang.en) "Select" else "اختيار"),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                color = if (isSelected) Color.White else Ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Sliding Right Sheet for Brand Kit Item Configuration (G9-019): exact slide-in-right, text/radio/checkbox fields, i18n labels, emerald-600 Save + Remove. */
@Composable
private fun BrandKitConfigSheet(
    activeItemId: String?,
    existingConfig: BrandKitItemConfig?,
    isSelected: Boolean,
    onSave: (String, BrandKitItemConfig) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val item = remember(activeItemId) { BRAND_KIT_ITEMS.firstOrNull { it.id == activeItemId } }

    var tempNotes by remember(activeItemId) { mutableStateOf(existingConfig?.notes.orEmpty()) }
    val tempFields = remember(activeItemId) {
        mutableStateMapOf<String, Any>().apply {
            existingConfig?.fields?.let { putAll(it) }
        }
    }

    AnimatedVisibility(visible = item != null, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.60f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
        )
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        AnimatedVisibility(
            visible = item != null,
            enter = slideInHorizontally(tween(280)) { it },
            exit = slideOutHorizontally(tween(240)) { it },
        ) {
            item?.let { kit ->
                val sheetBg = if (dark) Color(0xFF111116) else Color.White
                val fieldBg = if (dark) Color(0x9909090B) else Color(0xFFFAFAFA)
                val borderCol = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)

                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 512.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    color = sheetBg,
                    border = BorderStroke(1.dp, borderCol),
                    shadowElevation = 24.dp,
                ) {
                    Column(Modifier.fillMaxSize().padding(20.dp)) {
                        // Sheet Header
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    WebData.t(ctx, "creative.m007", if (Lang.en) "Configure Asset Options" else "إعداد عنصر الحزمة"),
                                    color = if (dark) Color(0xFF34D399) else Color(0xFF059669),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    WebData.t(ctx, "creative.kit.${kit.id}.label", if (Lang.en) kit.labelEn else kit.labelAr),
                                    color = Ink,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Outlined.Close, null, tint = Muted)
                            }
                        }
                        HorizontalDivider(color = borderCol)

                        // Scrollable Fields (text / radio / checkbox + Notes)
                        Column(
                            Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            kit.fields.forEach { field ->
                                val fLabel = WebData.t(
                                    ctx,
                                    "creative.kit.${kit.id}.f.${field.id}",
                                    if (Lang.en) field.labelEn else field.labelAr,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(fLabel, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    when (field.type) {
                                        "radio" -> {
                                            val curVal = tempFields[field.id] as? String
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                color = fieldBg,
                                                border = BorderStroke(1.dp, borderCol),
                                            ) {
                                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    field.options.forEach { opt ->
                                                        val optLabel = when (opt.value) {
                                                            "yes" -> WebData.t(ctx, "common.yes", if (Lang.en) "Yes" else "نعم")
                                                            "no" -> WebData.t(ctx, "common.no", if (Lang.en) "No" else "لا")
                                                            else -> WebData.t(ctx, "creative.kit.${kit.id}.f.${field.id}.${opt.value}", if (Lang.en) opt.labelEn else opt.labelAr)
                                                        }
                                                        val sel = curVal == opt.value
                                                        Row(
                                                            Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable { tempFields[field.id] = opt.value }
                                                                .padding(vertical = 4.dp, horizontal = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        ) {
                                                            Box(
                                                                Modifier
                                                                    .size(20.dp)
                                                                    .clip(CircleShape)
                                                                    .background(if (sel) Color(0x33D946EF) else Color.Transparent)
                                                                    .border(2.dp, if (sel) Color(0xFFD946EF) else Muted.copy(alpha = 0.5f), CircleShape),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                if (sel) Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF10B981)))
                                                            }
                                                            Text(optLabel, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        "checkbox" -> {
                                            @Suppress("UNCHECKED_CAST")
                                            val curList = (tempFields[field.id] as? List<String>).orEmpty()
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                color = fieldBg,
                                                border = BorderStroke(1.dp, borderCol),
                                            ) {
                                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    field.options.chunked(2).forEach { rowOpts ->
                                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            rowOpts.forEach { opt ->
                                                                val optLabel = when (opt.value) {
                                                                    "yes" -> WebData.t(ctx, "common.yes", if (Lang.en) "Yes" else "نعم")
                                                                    "no" -> WebData.t(ctx, "common.no", if (Lang.en) "No" else "لا")
                                                                    else -> WebData.t(ctx, "creative.kit.${kit.id}.f.${field.id}.${opt.value}", if (Lang.en) opt.labelEn else opt.labelAr)
                                                                }
                                                                val checked = opt.value in curList
                                                                Row(
                                                                    Modifier
                                                                        .weight(1f)
                                                                        .clip(RoundedCornerShape(8.dp))
                                                                        .clickable {
                                                                            tempFields[field.id] = if (checked) curList - opt.value else curList + opt.value
                                                                        }
                                                                        .padding(vertical = 4.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                ) {
                                                                    Box(
                                                                        Modifier
                                                                            .size(20.dp)
                                                                            .clip(RoundedCornerShape(6.dp))
                                                                            .background(if (checked) Color(0x3310B981) else Color.Transparent)
                                                                            .border(2.dp, if (checked) Color(0xFF10B981) else Muted.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
                                                                        contentAlignment = Alignment.Center,
                                                                    ) {
                                                                        if (checked) Icon(Icons.Outlined.Check, null, Modifier.size(13.dp), tint = Color(0xFF10B981))
                                                                    }
                                                                    Text(optLabel, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                                                                }
                                                            }
                                                            if (rowOpts.size == 1) Spacer(Modifier.weight(1f))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        else -> {
                                            val ph = WebData.t(ctx, "creative.enterField", if (Lang.en) "Enter $fLabel..." else "أدخل $fLabel...").replace("{{label}}", fLabel)
                                            OutlinedTextField(
                                                value = (tempFields[field.id] as? String).orEmpty(),
                                                onValueChange = { tempFields[field.id] = it },
                                                modifier = Modifier.fillMaxWidth(),
                                                placeholder = { Text(ph, fontSize = 12.sp) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = najeFieldColors(cursor = Color(0xFF10B981)),
                                            )
                                        }
                                    }
                                }
                            }

                            // Additional Directives / Notes
                            HorizontalDivider(color = borderCol.copy(alpha = 0.5f))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    WebData.t(ctx, "creative.m005", if (Lang.en) "Additional Notes & Directives (Optional):" else "ملاحظات وتوجيهات إضافية (اختياري):"),
                                    color = Ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                OutlinedTextField(
                                    value = tempNotes,
                                    onValueChange = { tempNotes = it },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                                    placeholder = { Text(WebData.t(ctx, "creative.m004", if (Lang.en) "Any other details you want to add..." else "أي تفاصيل إضافية بدك تضيفها للتصميم..."), fontSize = 12.sp) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = najeFieldColors(cursor = Color(0xFF10B981)),
                                )
                            }
                        }

                        // Footer Actions: Save (emerald-600) + Remove
                        HorizontalDivider(color = borderCol)
                        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onSave(
                                        kit.id,
                                        BrandKitItemConfig(
                                            dimension = existingConfig?.dimension?.ifBlank { kit.defaultDimension } ?: kit.defaultDimension,
                                            quality = existingConfig?.quality?.ifBlank { kit.defaultQuality } ?: kit.defaultQuality,
                                            notes = tempNotes,
                                            fields = tempFields.toMap(),
                                        ),
                                    )
                                },
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF059669), // emerald-600
                                    contentColor = Color.White,
                                ),
                            ) {
                                Text(
                                    WebData.t(ctx, "creative.m001", if (Lang.en) "Confirm & Add to Bundle" else "تأكيد وإضافة للحزمة"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            }
                            if (isSelected) {
                                Surface(
                                    onClick = { onRemove(kit.id) },
                                    modifier = Modifier.height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0x1ADC2626),
                                    border = BorderStroke(1.dp, Color(0x4DEF4444)),
                                ) {
                                    Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            WebData.t(ctx, "common.remove", if (Lang.en) "Remove" else "إزالة"),
                                            color = Color(0xFFF87171),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Seg(items: List<Pair<String, String>>, sel: String, on: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, l) -> val on2 = id == sel
            Surface({ on(id) }, Modifier.pressScale().then(if (on2) Modifier else Modifier.najeGlass(20.dp, 2.dp)), shape = RoundedCornerShape(20.dp), color = if (on2) Vermilion else Color.Transparent,
                border = if (on2) BorderStroke(1.5.dp, Vermilion) else null) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(l, color = if (on2) Paper else Ink, fontSize = 14.sp, fontWeight = if (on2) FontWeight.SemiBold else FontWeight.Normal)
                    if (on2) { Spacer(Modifier.width(6.dp)); DrawnCheck(true, Paper, 14.dp) } } } } }

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun FormField(f: JSONObject, df: MutableMap<String, Any>, busy: Boolean = false) {
    val id = f.optString("id"); val opts = f.optJSONArray("options")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
    Column(Modifier.padding(vertical = 6.dp)) {
        when {
            // G9-032: Interactive 5-guide Billboard Size Picker + Live 3D Billboard Simulator
            id == "billboardSize" -> {
                Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
                BillboardSizeAndSimulator(df = df, disabled = busy)
            }
            // G9-031: Omni Video Model (NAJE_VIDEO_STUDIO + OMNI_RESOLUTIONS + 3-15s Slider + Chips + estimateOmniPoints)
            id == "videoDuration" -> {
                Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
                OmniVideoDurationControl(df = df, disabled = busy)
            }
            f.optString("type") in listOf("radio", "select") -> {
                Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
                val pairs = opts.map { o -> o.label() to o.label() }
                val sel = (df[id] as? String) ?: pairs.firstOrNull()?.first.orEmpty()
                if (df[id] == null && pairs.isNotEmpty()) df[id] = pairs.first().first
                Seg(pairs, sel) { df[id] = it }
            }
            f.optString("type") in listOf("multicheckbox", "checkbox") -> {
                Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                @Suppress("UNCHECKED_CAST") val cur = (df[id] as? List<String>).orEmpty()
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    opts.forEach { o -> val l = o.label()
                        CChip(l in cur, l) { df[id] = if (l in cur) cur - l else cur + l } }
                }
            }
            else -> {
                Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                OutlinedTextField((df[id] as? String).orEmpty(), { df[id] = it }, Modifier.fillMaxWidth().then(if (f.optString("type") == "textarea") Modifier.heightIn(min = 90.dp) else Modifier),
                    placeholder = { Text(f.optString(if (Lang.en) "placeholderEn" else "placeholderAr", f.label() + "..."), fontSize = 12.sp) }, singleLine = f.optString("type") != "textarea", shape = RoundedCornerShape(10.dp), colors = creativelyFieldColors())
            }
        }
    }
}

/** Omni Video Model selector (G9-031): NAJE_VIDEO_STUDIO + 4 OMNI_RESOLUTIONS with rate hints + 3-15s slider + [3,5,8,10,12,15] chips + estimateOmniPoints. */
@Composable
private fun OmniVideoDurationControl(df: MutableMap<String, Any>, disabled: Boolean) {
    val dark = IsDark
    val rawDur = (df["videoDuration"] as? String).orEmpty()
    val parsedSec = Regex("\\d+").find(rawDur)?.value?.toIntOrNull()
    val currentSec = (parsedSec ?: 5).coerceIn(3, 15)
    val rawRes = (df["videoResolution"] as? String).orEmpty().lowercase(Locale.US)
    val currentRes = OMNI_RESOLUTIONS.firstOrNull { it.id == rawRes } ?: OMNI_RESOLUTIONS[1] // default 720p
    val currentPts = estimateOmniPoints(currentSec, currentRes.id, 1.0, minSec = 3)

    LaunchedEffect(Unit) {
        if (df["videoDuration"] == null) df["videoDuration"] = "${currentSec}s"
        if (df["videoResolution"] == null) df["videoResolution"] = currentRes.id
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Amber model + estimate summary strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = if (dark) Color(0x40451A03) else Color(0xCCFFFBEB),
            border = BorderStroke(1.dp, if (dark) Color(0x99B45309) else Color(0xB3FCD34D)),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (Lang.en) "Naje Video Studio" else NAJE_VIDEO_STUDIO_LABEL,
                        color = if (dark) Color(0xFFFCD34D) else Color(0xFF78350F),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        "${currentRes.name} (${if (Lang.en) currentRes.rateHintEn else currentRes.rateHintAr})",
                        color = Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = if (Lang.en) "${currentSec}s = $currentPts pts" else "$currentSec ثوانٍ = $currentPts ${if (currentPts in 3..10) "نقاط" else "نقطة"}",
                    color = Ink,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        // 4 Resolution Pills (360p / 720p / 1080p / 4K) with exact rate hints
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OMNI_RESOLUTIONS.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { res ->
                        val active = currentRes.id == res.id
                        Surface(
                            onClick = { if (!disabled) df["videoResolution"] = res.id },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                active && dark -> Color(0xFFFBBF24)
                                active && !dark -> Color(0xFF18181B)
                                dark -> Color(0xCC18181B)
                                else -> Color.White
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    active && dark -> Color(0xFFFBBF24)
                                    active && !dark -> Color(0xFF18181B)
                                    else -> Line
                                },
                            ),
                        ) {
                            Column(
                                Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    res.name,
                                    color = when {
                                        active && dark -> Color(0xFF09090B)
                                        active && !dark -> Color.White
                                        else -> Ink
                                    },
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    if (Lang.en) res.rateHintEn else res.rateHintAr,
                                    color = when {
                                        active && dark -> Color(0xCC09090B)
                                        active && !dark -> Color.White.copy(alpha = 0.85f)
                                        else -> Muted
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Duration Slider 3s - 15s
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("3s", color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            Slider(
                value = currentSec.toFloat(),
                onValueChange = { v -> df["videoDuration"] = "${v.roundToInt().coerceIn(3, 15)}s" },
                valueRange = 3f..15f,
                steps = 11,
                enabled = !disabled,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = if (dark) Color(0xFFFBBF24) else Color(0xFF18181B),
                    activeTrackColor = if (dark) Color(0xFFFBBF24) else Color(0xFF18181B),
                ),
            )
            Text("15s", color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }

        // Specific Duration Chips: [3, 5, 8, 10, 12, 15]
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(3, 5, 8, 10, 12, 15).forEach { sec ->
                val active = currentSec == sec
                val chipPts = estimateOmniPoints(sec, currentRes.id, 1.0, minSec = 3)
                Surface(
                    onClick = { if (!disabled) df["videoDuration"] = "${sec}s" },
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        active && dark -> Color(0xFFFBBF24)
                        active && !dark -> Color(0xFF18181B)
                        dark -> Color(0xCC18181B)
                        else -> Color.White
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            active && dark -> Color(0xFFFBBF24)
                            active && !dark -> Color(0xFF18181B)
                            else -> Line
                        },
                    ),
                ) {
                    Text(
                        text = if (Lang.en) "${sec}s ($chipPts pts)" else "$sec ث ($chipPts ن)",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        color = when {
                            active && dark -> Color(0xFF09090B)
                            active && !dark -> Color.White
                            else -> Ink
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

// ---- 3D Billboard Simulator (G9-032, ported 1:1 from CreativelyAI.tsx lines 2642-2991) ----
private data class BillboardSizeGuide(
    val id: String,
    val ratio: String,
    val labelAr: String,
    val labelEn: String,
    val descAr: String,
    val descEn: String,
    val aspect: Float,
    val widthFrac: Float,
    val widthLabel: String,
    val heightLabel: String,
    val type: String, // "storefront" | "street" | "sidewalk" | "custom"
    val previewW: Int,
    val previewH: Int,
)

private val BILLBOARD_GUIDES = listOf(
    BillboardSizeGuide("wide_3x1", "3:1", "لوحة واجهة محل عريضة (3 متر × 1 متر)", "Widescreen Storefront Sign (3x1 meters)", "مثالية لواجهات المحلات والمعارض الكبيرة لظهور اسم متجرك بشكل عريض وواضح جدًا.", "Perfect for large storefronts to show your name very wide and clearly.", 3f / 1f, 0.88f, "3.00m", "1.00m", "storefront", 48, 16),
    BillboardSizeGuide("std_2x1", "2:1", "لوحة واجهة متوسطة (2 متر × 1 متر)", "Medium Storefront Sign (2x1 meters)", "المقاس الأكثر شهرة وشيوعاً للمحلات الصغيرة كالبقالات والصيدليات والمقاهي.", "The most popular size for small to medium shops, cafes, and groceries.", 2f / 1f, 0.80f, "2.00m", "1.00m", "storefront", 40, 20),
    BillboardSizeGuide("street_4x3", "4:3", "يافطة إعلانية كبيرة للشارع (4 متر × 3 متر)", "Large Street Billboard (4x3 meters)", "لوحة إعلانية عملاقة تُنصب بجانب الطرق والشوارع الرئيسية لترويج حملتك الإعلانية.", "A giant billboard placed by main roads and highways to promote campaigns.", 4f / 3f, 0.72f, "4.00m", "3.00m", "street", 32, 24),
    BillboardSizeGuide("stand_1_2x1_8", "2:3", "ستاند واقف طولي للرصيف أو داخل المجمع (1.2 متر × 1.8 متر)", "Vertical Pedestrian/Mupis Stand (1.2x1.8 meters)", "لوحة إعلانية عمودية ومضيئة مخصصة للمشاة عند الأرصفة أو ممرات المجمعات والأسواق.", "A vertical, illuminated display designed for pedestrians on sidewalks or mall walkways.", 2f / 3f, 0.44f, "1.20m", "1.80m", "sidewalk", 24, 36),
    BillboardSizeGuide("custom", "مرن", "مقاس مخصص آخر حسب رغبتي", "Other Custom Dimensions", "تحديد مقاسات خاصة تناسب مساحتك بدقة ومراعاة نسب طباعة فريدة.", "Specify unique dimensions matching your physical storefront perfectly.", 1.6f, 0.78f, "", "", "custom", 36, 24),
)

@Composable
private fun BillboardSizeAndSimulator(df: MutableMap<String, Any>, disabled: Boolean) {
    val ctx = LocalContext.current
    val dark = IsDark
    val curVal = (df["billboardSize"] as? String).orEmpty()
    val activeGuide = BILLBOARD_GUIDES.firstOrNull { it.labelAr == curVal || it.labelEn == curVal } ?: BILLBOARD_GUIDES.first()

    LaunchedEffect(Unit) {
        if (df["billboardSize"] == null) {
            df["billboardSize"] = if (Lang.en) BILLBOARD_GUIDES.first().labelEn else BILLBOARD_GUIDES.first().labelAr
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 5 Interactive Size Guide Cards
        BILLBOARD_GUIDES.forEach { guide ->
            val guideVal = if (Lang.en) guide.labelEn else guide.labelAr
            val isSelected = activeGuide.id == guide.id
            Surface(
                onClick = { if (!disabled) df["billboardSize"] = guideVal },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) {
                    if (dark) Color(0x33451A03) else Color(0xB3FFFBEB)
                } else {
                    if (dark) Color(0xCC18181B) else Color.White
                },
                border = BorderStroke(
                    if (isSelected) 1.5.dp else 1.dp,
                    if (isSelected) Color(0xFFF59E0B) else Line,
                ),
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Schematic aspect ratio box
                    Box(
                        Modifier
                            .size(width = 62.dp, height = 46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (dark) Color(0xCC27272A) else Color(0xFFF4F4F5))
                            .border(1.dp, if (isSelected) Color(0x80F59E0B) else Line, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(width = guide.previewW.dp, height = guide.previewH.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (isSelected) Color(0x33F59E0B) else if (dark) Color(0xFF18181B) else Color.White)
                                .border(1.5.dp, if (isSelected) Color(0xFFF59E0B) else Muted, RoundedCornerShape(3.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (guide.id == "custom") WebData.t(ctx, "creative.flexSize", if (Lang.en) "Flex" else "مرن") else guide.ratio,
                                color = Ink,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                WebData.t(ctx, "creative.ff.billboard.billboardSize.${guide.id}", guideVal),
                                color = if (isSelected) (if (dark) Color(0xFFFCD34D) else Color(0xFFB45309)) else Ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) Color(0x33F59E0B) else if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5),
                                border = BorderStroke(1.dp, if (isSelected) Color(0x66F59E0B) else Line),
                            ) {
                                Text(
                                    if (guide.id == "custom") WebData.t(ctx, "creative.flexSize", if (Lang.en) "Flex" else "مرن") else guide.ratio,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    color = if (isSelected) (if (dark) Color(0xFFFCD34D) else Color(0xFF92400E)) else Muted,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Text(
                            WebData.t(ctx, "creative.guide.${guide.id}.desc", if (Lang.en) guide.descEn else guide.descAr),
                            color = Muted,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }

        // Live 3D Environment Billboard Simulator
        Billboard3DSimulator(df = df, activeGuide = activeGuide)
    }
}

@Composable
private fun Billboard3DSimulator(df: Map<String, Any>, activeGuide: BillboardSizeGuide) {
    val ctx = LocalContext.current
    val dark = IsDark
    var simNight by remember { mutableStateOf(true) }

    val storeName = (df["projectName"] as? String)?.takeIf { it.isNotBlank() }
        ?: WebData.t(ctx, "creative.m042", if (Lang.en) "AL-LUXURY SHOWROOM" else "معرض التميز والفخامة")
    val sloganText = (df["slogan"] as? String)?.takeIf { it.isNotBlank() }
        ?: WebData.t(ctx, "creative.m041", if (Lang.en) "Premium Quality & Elegant Taste" else "أرقى المأكولات والمشروبات بنكهات أصلية")
    val calligraphy = (df["calligraphyStyle"] as? String)?.takeIf { it.isNotBlank() }
        ?: WebData.t(ctx, "creative.m040", if (Lang.en) "Arabic Typography" else "الخط العربي الفني")
    val contactInfo = (df["contactInfo"] as? String)?.takeIf { it.isNotBlank() }

    // Dynamic glow color driven by df["preferredColors"]
    val preferredCol = (df["preferredColors"] as? String).orEmpty().lowercase(Locale.US)
    val (glowTextColor, glowBorderColor) = when {
        preferredCol.contains("أزرق") || preferredCol.contains("كحلي") || preferredCol.contains("blue") || preferredCol.contains("navy") ->
            Color(0xFF67E8F9) to Color(0xFF22D3EE) // cyan
        preferredCol.contains("أحمر") || preferredCol.contains("red") || preferredCol.contains("وردي") || preferredCol.contains("pink") ->
            Color(0xFFFB7185) to Color(0xFFFB7185) // rose
        preferredCol.contains("أخضر") || preferredCol.contains("green") ->
            Color(0xFF6EE7B7) to Color(0xFF34D399) // emerald
        preferredCol.contains("ذهبي") || preferredCol.contains("gold") || preferredCol.contains("أصفر") || preferredCol.contains("yellow") ->
            Color(0xFFFDE047) to Color(0xFFFACC15) // yellow
        else ->
            Color(0xFFD8B4FE) to Color(0xFFA855F7) // default majestic purple
    }

    val billboardType = (df["billboardType"] as? String).orEmpty()
    val isIlluminatedType = !billboardType.contains("بدون إضاءة") && !billboardType.contains("Banner", ignoreCase = true)
    val shouldGlow = simNight && isIlluminatedType

    val inf = rememberInfiniteTransition(label = "billboardSim")
    val pulse by inf.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "simPulse",
    )

    val widthMetric = activeGuide.widthLabel.ifBlank { WebData.t(ctx, "creative.customWidth", if (Lang.en) "Custom" else "عرض مخصص") }
    val heightMetric = activeGuide.heightLabel.ifBlank { WebData.t(ctx, "creative.customHeight", if (Lang.en) "Height" else "ارتفاع") }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        shape = RoundedCornerShape(22.dp),
        color = if (dark) Color(0xFF09090B) else Color.White,
        border = BorderStroke(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)),
        shadowElevation = 4.dp,
    ) {
        Column {
            // Simulator Header + Day/Night Toggle
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (dark) Color(0xE618181B) else Color(0xFFFAFAFA))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp).graphicsLayer { alpha = pulse },
                        tint = Color(0xFFF59E0B),
                    )
                    Column {
                        Text(
                            WebData.t(ctx, "creative.m046", if (Lang.en) "Interactive Live Billboard & Scene Simulator" else "محاكي اللوحة والبيئة التفاعلي (رؤية ثلاثية الأبعاد)"),
                            color = Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                        )
                        Text(
                            WebData.t(ctx, "creative.m045", if (Lang.en) "Real-time look in a simulated physical space" else "معاينة حية للمقاس والإضاءة ببيئة مقاربة للواقع"),
                            color = Muted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Day / Night Toggle Pill
                Surface(
                    onClick = { simNight = !simNight },
                    shape = CircleShape,
                    color = if (simNight) Color(0x663B0764) else Color(0x1AF59E0B),
                    border = BorderStroke(1.dp, if (simNight) Color(0x66A855F7) else Color(0x4DF59E0B)),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background((if (simNight) Color(0xFFA855F7) else Color(0xFFF59E0B)).copy(alpha = pulse))
                        )
                        Text(
                            if (simNight) WebData.t(ctx, "creative.m044", if (Lang.en) "Night View" else "الوضع المسائي (مضيء)")
                            else WebData.t(ctx, "creative.m043", if (Lang.en) "Day View" else "الوضع النهاري (بدون إضاءة)"),
                            color = if (simNight) Color(0xFFD8B4FE) else Color(0xFFFBBF24),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
            HorizontalDivider(color = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7))

            // Live 3D Scene Viewport (310dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(310.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Background Sky + Perspective Road / Storefront / Sidewalk Canvas
                Canvas(Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    // Sky gradient
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = if (simNight) {
                                listOf(Color(0xFF020617), Color(0xFF1E1B4B), Color(0xFF0F172A))
                            } else {
                                listOf(Color(0xFFBAE6FD), Color(0xFFE0F2FE), Color(0xFFE2E8F0))
                            }
                        )
                    )

                    // Night stars
                    if (simNight) {
                        val stars = listOf(
                            Triple(0.22f, 0.14f, 2.2f),
                            Triple(0.75f, 0.24f, 2.5f),
                            Triple(0.50f, 0.16f, 2.0f),
                            Triple(0.12f, 0.30f, 3.0f),
                            Triple(0.84f, 0.36f, 2.0f),
                            Triple(0.35f, 0.09f, 1.8f),
                        )
                        stars.forEachIndexed { i, (sx, sy, r) ->
                            val a = if (i % 2 == 0) pulse * 0.65f else (1.3f - pulse) * 0.55f
                            drawCircle(
                                color = if (i == 3) Color(0xFFFEF08A).copy(alpha = a) else Color.White.copy(alpha = a),
                                radius = r.dp.toPx(),
                                center = Offset(w * sx, h * sy),
                            )
                        }
                    }

                    when (activeGuide.type) {
                        "storefront" -> {
                            val facadeY = h * 0.48f
                            drawRect(
                                color = if (simNight) Color(0xF21C1917) else Color(0xFFD6D3D1),
                                topLeft = Offset(0f, facadeY),
                                size = Size(w, h - facadeY),
                            )
                            drawLine(
                                color = if (simNight) Color.White.copy(alpha = 0.08f) else Color(0x8078716C),
                                start = Offset(0f, facadeY),
                                end = Offset(w, facadeY),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                            // Centered glass double doors
                            val doorW = w * 0.44f
                            val doorH = h * 0.34f
                            val doorX = (w - doorW) / 2f
                            val doorY = h - doorH
                            drawRect(Color.Black.copy(alpha = 0.24f), Offset(doorX, doorY), Size(doorW, doorH))
                            drawRect(Color.White.copy(alpha = 0.14f), Offset(doorX, doorY), Size(doorW, doorH), style = Stroke(1.dp.toPx()))
                            drawLine(Color.White.copy(alpha = 0.14f), Offset(w / 2f, doorY), Offset(w / 2f, h), 1.5.dp.toPx())
                            // Handles
                            drawRect(Color.White.copy(alpha = 0.18f), Offset(w / 2f - 14.dp.toPx(), doorY + doorH * 0.42f), Size(4.dp.toPx(), 18.dp.toPx()))
                            drawRect(Color.White.copy(alpha = 0.18f), Offset(w / 2f + 10.dp.toPx(), doorY + doorH * 0.42f), Size(4.dp.toPx(), 18.dp.toPx()))
                            if (shouldGlow) {
                                drawRect(
                                    brush = Brush.verticalGradient(listOf(glowBorderColor.copy(alpha = 0.18f), Color.Transparent), startY = h * 0.20f, endY = h * 0.62f),
                                    topLeft = Offset(0f, h * 0.20f),
                                    size = Size(w, h * 0.42f),
                                )
                            }
                        }
                        "street" -> {
                            // Perspective highway road at bottom
                            val roadY = h * 0.78f
                            drawRect(
                                color = if (simNight) Color(0xFF0C0A09) else Color(0xFFA8A29E),
                                topLeft = Offset(0f, roadY),
                                size = Size(w, h - roadY),
                            )
                            drawLine(
                                color = if (simNight) Color.White.copy(alpha = 0.10f) else Color(0xFF78716C),
                                start = Offset(0f, roadY),
                                end = Offset(w, roadY),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                            // Perspective dashed yellow lane dividers
                            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                            drawLine(Color(0x88EAB308), Offset(w * 0.34f, roadY), Offset(w * 0.22f, h), 2.dp.toPx(), pathEffect = dash)
                            drawLine(Color(0x88EAB308), Offset(w * 0.66f, roadY), Offset(w * 0.78f, h), 2.dp.toPx(), pathEffect = dash)
                            // Heavy central metallic pole
                            val poleW = 24.dp.toPx()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    if (simNight) listOf(Color(0xFF292524), Color(0xFF1C1917)) else listOf(Color(0xFFA8A29E), Color(0xFF78716C)),
                                    startX = w / 2f - poleW / 2f,
                                    endX = w / 2f + poleW / 2f,
                                ),
                                topLeft = Offset(w / 2f - poleW / 2f, h * 0.56f),
                                size = Size(poleW, roadY - h * 0.56f),
                            )
                            // Ground spotlights upward cones
                            if (shouldGlow) {
                                val leftCone = Path().apply {
                                    moveTo(w * 0.32f, roadY)
                                    lineTo(w * 0.22f, h * 0.32f)
                                    lineTo(w * 0.44f, h * 0.32f)
                                    close()
                                }
                                val rightCone = Path().apply {
                                    moveTo(w * 0.68f, roadY)
                                    lineTo(w * 0.56f, h * 0.32f)
                                    lineTo(w * 0.78f, h * 0.32f)
                                    close()
                                }
                                drawPath(leftCone, Color(0x1CFACC15))
                                drawPath(rightCone, Color(0x1CFACC15))
                            }
                        }
                        "sidewalk" -> {
                            // Perspective tiled concrete sidewalk
                            val walkY = h * 0.68f
                            drawRect(
                                color = if (simNight) Color(0xFF1C1917) else Color(0xFFD6D3D1),
                                topLeft = Offset(0f, walkY),
                                size = Size(w, h - walkY),
                            )
                            drawLine(if (simNight) Color.White.copy(alpha = 0.10f) else Color(0x9978716C), Offset(0f, walkY), Offset(w, walkY), 1.5.dp.toPx())
                            for (k in 1..5) {
                                val topX = w * (k / 6f)
                                val botX = topX + (topX - w / 2f) * 0.35f
                                drawLine(Color.White.copy(alpha = if (simNight) 0.08f else 0.30f), Offset(topX, walkY), Offset(botX, h), 1.dp.toPx())
                            }
                            // Street lamp post on right
                            val lampX = w * 0.86f
                            val lampTopY = h * 0.26f
                            drawRect(if (simNight) Color(0xFF292524) else Color(0xFF78716C), Offset(lampX - 2.dp.toPx(), lampTopY), Size(4.dp.toPx(), walkY - lampTopY))
                            drawCircle(if (simNight) Color(0xFFFBBF24) else Color(0xFFA8A29E), 7.dp.toPx(), Offset(lampX, lampTopY))
                            if (shouldGlow) {
                                drawCircle(
                                    brush = Brush.radialGradient(listOf(Color(0x55FBBF24), Color.Transparent), center = Offset(lampX, lampTopY), radius = 34.dp.toPx()),
                                    radius = 34.dp.toPx(),
                                    center = Offset(lampX, lampTopY),
                                )
                            }
                        }
                        else -> {
                            // Custom architectural dot grid
                            val step = 20.dp.toPx()
                            val dotColor = (if (simNight) Color.White else Color.Black).copy(alpha = 0.15f)
                            var y = step / 2f
                            while (y < h) {
                                var x = step / 2f
                                while (x < w) {
                                    drawCircle(dotColor, 1.dp.toPx(), Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                        }
                    }
                }

                // Signboard + Dimension Rulers Overlay
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp),
                ) {
                    // Top width ruler
                    Row(
                        Modifier.fillMaxWidth(activeGuide.widthFrac).padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f).height(1.dp).background(if (simNight) Color(0x99C084FC) else Color(0xFF64748B)))
                        Surface(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            shape = RoundedCornerShape(6.dp),
                            color = if (simNight) Color(0xFF3B0764) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, if (simNight) Color(0x4DA855F7) else Color(0xFFCBD5E1)),
                        ) {
                            Text(
                                widthMetric,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = if (simNight) Color(0xFFD8B4FE) else Color(0xFF334155),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(Modifier.weight(1f).height(1.dp).background(if (simNight) Color(0x99C084FC) else Color(0xFF64748B)))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Signboard container with exact aspect ratio & dynamic neon glow
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(activeGuide.widthFrac)
                                .aspectRatio(activeGuide.aspect)
                                .heightIn(max = 185.dp)
                                .drawBehind {
                                    if (shouldGlow) {
                                        drawRoundRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(glowBorderColor.copy(alpha = 0.32f), Color.Transparent),
                                                center = center,
                                                radius = size.maxDimension * 0.72f,
                                            ),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                                        )
                                    }
                                }
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (simNight) Color(0xD9000000) else Color.White)
                                .border(
                                    width = if (shouldGlow) 2.dp else 1.5.dp,
                                    color = when {
                                        shouldGlow -> glowBorderColor
                                        simNight -> Color.White.copy(alpha = 0.14f)
                                        else -> Color(0xFFCBD5E1)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Top LED spotlight fixtures if illuminated
                            if (isIlluminatedType) {
                                Row(
                                    Modifier.align(Alignment.TopCenter).padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                                ) {
                                    Box(Modifier.size(width = 12.dp, height = 4.dp).clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)).background(if (simNight) Color(0xFF27272A) else Color(0xFF94A3B8)))
                                    Box(Modifier.size(width = 12.dp, height = 4.dp).clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)).background(if (simNight) Color(0xFF27272A) else Color(0xFF94A3B8)))
                                }
                            }

                            Column(
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = calligraphy,
                                    color = if (simNight) Color(0xFFE879F9) else Color(0xFFC026D3),
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = storeName,
                                    style = TextStyle(
                                        color = when {
                                            shouldGlow -> glowTextColor
                                            simNight -> Color.White
                                            else -> Color(0xFF0F172A)
                                        },
                                        fontSize = when (activeGuide.id) {
                                            "wide_3x1" -> 20.sp
                                            "std_2x1" -> 18.sp
                                            "street_4x3" -> 16.sp
                                            else -> 14.sp
                                        },
                                        fontWeight = FontWeight.Black,
                                        textAlign = TextAlign.Center,
                                        shadow = if (shouldGlow) Shadow(color = glowBorderColor.copy(alpha = 0.85f), blurRadius = 18f) else null,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = sloganText,
                                    color = if (simNight) Color(0xFFCBD5E1) else Color(0xFF475569),
                                    fontSize = if (activeGuide.id == "wide_3x1") 11.sp else 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                contactInfo?.let { ci ->
                                    Text(
                                        text = ci,
                                        color = if (simNight) Color(0xFF94A3B8) else Color(0xFF64748B),
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }

                        // Height metric badge on side
                        Surface(
                            modifier = Modifier.padding(start = 6.dp),
                            shape = RoundedCornerShape(6.dp),
                            color = if (simNight) Color(0xFF3B0764) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, if (simNight) Color(0x4DA855F7) else Color(0xFFCBD5E1)),
                        ) {
                            Text(
                                heightMetric,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                color = if (simNight) Color(0xFFD8B4FE) else Color(0xFF334155),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreativelyGallery(preview: Boolean, onBack: () -> Unit = {}) {
    val ctx = LocalContext.current
    val dark = IsDark
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var galleryTab by remember { mutableStateOf("global") }
    var globalDesigns by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var savedDesigns by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var isGalleryLoading by remember { mutableStateOf(!preview) }

    LaunchedEffect(Unit) {
        if (!preview) {
            isGalleryLoading = true
            coroutineScope {
                launch {
                    try {
                        val arr = runCatching { JSONObject(Backend.get("/api/creatively/gallery")).optJSONArray("designs") ?: JSONArray() }.getOrDefault(JSONArray())
                        globalDesigns = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                    } finally {
                        isGalleryLoading = false
                    }
                }
                launch {
                    savedDesigns = runCatching {
                        Backend.fsQuery("creatively_designs", mapOf("ownerId" to (Backend.uid ?: "")))
                    }.getOrDefault(emptyList())
                }
            }
        }
    }

    val activeList = if (galleryTab == "global") globalDesigns else savedDesigns
    val headerBg = if (dark) Color(0xCC09090B) else Color(0xCCFFFFFF)
    val headerBorder = if (dark) Color(0xCC27272A) else Color(0xFFE4E4E7)
    val pillBg = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)
    val pillBorder = if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7)
    val pillText = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
    val titleColor = if (dark) Color.White else Color(0xFF09090B)
    val tabTrackBg = if (dark) Color(0xE618181B) else Color(0xFFF4F4F5)
    val tabTrackBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)

    Box(Modifier.fillMaxSize()) {
        CreativelyAmbientBackdrop(gallery = true)

        Column(Modifier.fillMaxSize()) {
            // Sticky gallery header: back chevron pill + title + "NAJI ARCHIVE" badge
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(headerBg)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Outlined.ChevronLeft,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer { rotationZ = if (isRtl) 180f else 0f },
                                tint = pillText,
                            )
                            Text(
                                WebData.t(ctx, "nav.home", if (Lang.en) "Home" else "الرئيسية"),
                                color = pillText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Row(
                        Modifier.padding(start = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            WebData.t(ctx, "creative.m084", if (Lang.en) "Gallery" else "معرض الإبداعات"),
                            color = titleColor,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                            border = BorderStroke(1.dp, pillBorder),
                        ) {
                            Text(
                                "NAJI ARCHIVE",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(headerBorder))
            }

            // Global / Local segmented tabs
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tabTrackBg,
                    border = BorderStroke(1.dp, tabTrackBorder),
                    shadowElevation = 1.dp,
                ) {
                    Row(
                        Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(
                            "global" to WebData.t(ctx, "creative.m083", if (Lang.en) "Global Gallery" else "المعرض العام"),
                            "local" to WebData.t(ctx, "creative.m082", if (Lang.en) "My Designs" else "تصاميمي"),
                        ).forEach { (id, label) ->
                            val active = galleryTab == id
                            Surface(
                                onClick = { galleryTab = id },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) {
                                    if (dark) Color.White else Color(0xFF09090B)
                                } else {
                                    Color.Transparent
                                },
                                shadowElevation = if (active) 2.dp else 0.dp,
                            ) {
                                Text(
                                    label,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                                    color = if (active) {
                                        if (dark) Color(0xFF09090B) else Color.White
                                    } else {
                                        if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Gallery body: loading / empty / responsive 1-4 col grid
            when {
                isGalleryLoading && galleryTab == "global" -> {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 80.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        NajeGallerySpinner(
                            color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            WebData.t(ctx, "common.loading", if (Lang.en) "Loading..." else "جاري التحميل"),
                            color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                activeList.isEmpty() -> {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 80.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            modifier = Modifier.size(64.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5),
                            border = BorderStroke(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7)),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Dashboard,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            WebData.t(ctx, "creative.m081", if (Lang.en) "No designs yet" else "لا توجد تصاميم"),
                            color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            WebData.t(ctx, "creative.m080", if (Lang.en) "Create your first design to see it here." else "صمّم أول عمل إبداعي إلك حتى يظهر هون."),
                            color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                else -> {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        val cols = when {
                            maxWidth >= 900.dp -> 4
                            maxWidth >= 600.dp -> 3
                            maxWidth >= 340.dp -> 2
                            else -> 1
                        }
                        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(cols),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(activeList.size, key = { i -> activeList[i].optString("id").ifBlank { "$galleryTab-$i" } }) { i ->
                                CreativelyGalleryCard(design = activeList[i])
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NajeGallerySpinner(
    modifier: Modifier = Modifier,
    color: Color = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B),
) {
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "gallerySpin")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(850, easing = androidx.compose.animation.core.LinearEasing),
        ),
        label = "gallerySpinAngle",
    )
    androidx.compose.foundation.Canvas(modifier.size(40.dp)) {
        val stroke = 3.dp.toPx()
        val inset = stroke / 2f
        val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
        drawArc(
            color = color.copy(alpha = 0.18f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            ),
        )
    }
}

@Composable
private fun CreativelyGalleryCard(design: JSONObject) {
    val ctx = LocalContext.current
    val dark = IsDark
    val url = design.optString("url", design.optString("imageUrl", design.optString("blobUrl")))
    val type = design.optString("type")
    val isVideo = type == "video" || type == "video_ad" || url.lowercase().substringBefore("?").endsWith(".mp4")
    val promptText = design.optString("prompt").ifBlank {
        WebData.t(ctx, "creative.noDescription", if (Lang.en) "No description" else "بدون وصف")
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var overlayPinned by remember { mutableStateOf(false) }
    var zoom by remember { mutableStateOf(false) }
    val showOverlay = isHovered || overlayPinned
    val overlayAlpha by animateFloatAsState(if (showOverlay) 1f else 0f, label = "galleryOverlay")

    val cardBg = if (dark) Color(0xE618181B) else Color.White
    val mediaBg = if (dark) Color(0xFF09090B) else Color(0xFFF4F4F5)
    val cardBorder = if (showOverlay) {
        if (dark) Color(0xFF52525B) else Color(0xFFA1A1AA)
    } else {
        if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .hoverable(interactionSource)
            .clickable {
                if (!overlayPinned) {
                    overlayPinned = true
                } else if (!isVideo) {
                    zoom = true
                } else {
                    overlayPinned = false
                }
            },
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (showOverlay) 8.dp else 1.dp,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(mediaBg)
        ) {
            if (isVideo && url.isNotBlank()) {
                GalleryVideoTile(
                    url = url,
                    playing = showOverlay,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!showOverlay) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp), tint = Color.White)
                    }
                }
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(ctx)
                        .data(url)
                        .crossfade(true)
                        .build(),
                    contentDescription = promptText,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }

            if (overlayAlpha > 0.01f) {
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = overlayAlpha }
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.45f to Color.Black.copy(alpha = 0.30f),
                                1.0f to Color.Black.copy(alpha = 0.85f),
                            )
                        )
                        .padding(16.dp)
                ) {
                    if (UserFlags.motion && url.isNotBlank()) {
                        Surface(
                            onClick = { IdentSeed.url = url; OpenStudio.id = "ident" },
                            modifier = Modifier.align(Alignment.TopEnd),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        ) {
                            Text(
                                if (Lang.en) "Use as Ident" else "كمعرّف",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                    ) {
                        Text(
                            promptText,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            onClick = { downloadDesign(ctx, url, isVideo) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            contentColor = Color(0xFF09090B),
                            shadowElevation = 4.dp,
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = Color(0xFF09090B),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    WebData.t(ctx, "common.download", if (Lang.en) "Download" else "تنزيل"),
                                    color = Color(0xFF09090B),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (zoom && !isVideo) ZoomDialog(url, { zoom = false })
}

@Composable
internal fun GalleryVideoTile(
    url: String,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    var mp by remember(url) { mutableStateOf<android.media.MediaPlayer?>(null) }
    var prepared by remember(url) { mutableStateOf(false) }

    LaunchedEffect(playing, prepared, mp) {
        val player = mp ?: return@LaunchedEffect
        if (!prepared) return@LaunchedEffect
        runCatching {
            if (playing) {
                if (!player.isPlaying) player.start()
            } else {
                if (player.isPlaying) player.pause()
            }
        }
    }

    DisposableEffect(url) {
        onDispose {
            runCatching { mp?.stop() }
            runCatching { mp?.release() }
            mp = null
            prepared = false
        }
    }

    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { ctx ->
            android.view.TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                    private var surface: android.view.Surface? = null

                    private fun updateCrop(vw: Int, vh: Int, tw: Int, th: Int) {
                        if (vw <= 0 || vh <= 0 || tw <= 0 || th <= 0) return
                        val viewRatio = tw.toFloat() / th.toFloat()
                        val videoRatio = vw.toFloat() / vh.toFloat()
                        val sx: Float
                        val sy: Float
                        if (videoRatio > viewRatio) {
                            sx = videoRatio / viewRatio
                            sy = 1f
                        } else {
                            sx = 1f
                            sy = viewRatio / videoRatio
                        }
                        val m = android.graphics.Matrix()
                        m.setScale(sx, sy, tw / 2f, th / 2f)
                        setTransform(m)
                    }

                    override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                        val s = android.view.Surface(st)
                        surface = s
                        runCatching {
                            val player = android.media.MediaPlayer().apply {
                                setSurface(s)
                                setDataSource(url)
                                isLooping = true
                                setVolume(0f, 0f)
                                setOnVideoSizeChangedListener { _, vw, vh -> updateCrop(vw, vh, width, height) }
                                setOnPreparedListener { p ->
                                    prepared = true
                                    updateCrop(p.videoWidth, p.videoHeight, width, height)
                                    runCatching { p.seekTo(1) }
                                }
                                prepareAsync()
                            }
                            mp = player
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                        mp?.let { p -> runCatching { updateCrop(p.videoWidth, p.videoHeight, w, h) } }
                    }

                    override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                        runCatching { mp?.stop() }
                        runCatching { mp?.release() }
                        mp = null
                        prepared = false
                        runCatching { surface?.release() }
                        surface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
                }
            }
        }
    )
}

internal fun downloadDesign(ctx: Context, url: String, isVideo: Boolean) {
    if (url.isBlank()) return
    val ext = if (isVideo) "mp4" else "png"
    val fileName = "design-${System.currentTimeMillis()}.$ext"
    runCatching {
        if (url.startsWith("http://") || url.startsWith("https://")) {
            val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            val req = android.app.DownloadManager.Request(android.net.Uri.parse(url))
                .setTitle(fileName)
                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
            dm.enqueue(req)
            android.widget.Toast.makeText(ctx, if (Lang.en) "Downloading..." else "عم يتحمّل...", android.widget.Toast.LENGTH_SHORT).show()
        } else if (url.startsWith("data:")) {
            val bytes = android.util.Base64.decode(url.substringAfter(","), android.util.Base64.DEFAULT)
            val mime = if (isVideo) "video/mp4" else "image/png"
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                }
            }
            val collection = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
            } else {
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            ctx.contentResolver.insert(collection, values)?.let { uri ->
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }
            android.widget.Toast.makeText(ctx, if (Lang.en) "Saved to Downloads" else "انحفظ بالتنزيلات", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }.onFailure {
        runCatching {
            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}


@Composable private fun CLabel(ic: androidx.compose.ui.graphics.vector.ImageVector, t: String, m: Modifier = Modifier) = Row(m.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(ic, null, Modifier.size(14.dp), tint = Muted); Spacer(Modifier.width(6.dp)); Text(t, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
@Composable private fun CBox(c: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 12.dp).najeGlass(16.dp, 4.dp).padding(12.dp), content = c)

/** Owner note: glass tiles/options; the chosen one keeps a clear accent edge. */
@Composable private fun Modifier.gOption(on: Boolean, radius: androidx.compose.ui.unit.Dp): Modifier = if (on) this.najeGlass(radius, 6.dp).border(1.5.dp, Vermilion, RoundedCornerShape(radius)) else this.najeGlass(radius, 3.dp)
/** DETAILS #190 — selected = edge plus check, not colour alone. */
@Composable private fun CChip(on: Boolean, l: String, click: () -> Unit) = Surface(click, Modifier.then(if (on) Modifier else Modifier.najeGlass(10.dp, 2.dp)), shape = RoundedCornerShape(10.dp), color = if (on) Ink else androidx.compose.ui.graphics.Color.Transparent,
    border = if (on) BorderStroke(1.5.dp, Ink) else null) {
    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(l, fontSize = 11.sp, color = if (on) MaterialTheme.colorScheme.background else Ink, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
        if (on) { Spacer(Modifier.width(4.dp)); DrawnCheck(true, MaterialTheme.colorScheme.background, 12.dp) } } }


/** §H1 stub: a sketch sheet. Full pen/shapes/eraser rail ships next; this opens the surface so Creatively can grow into it. */
/** §H1 doodle rail: pen colours, thickness, undo, clear; paths drawn on canvas. */
@Composable fun DoodlePad(onDone: (String) -> Unit) {
    data class InkStroke(val path: androidx.compose.ui.graphics.Path, val color: Color, val width: Float)
    val strokes = remember { mutableStateListOf<InkStroke>() }
    var cur by remember { mutableStateOf<InkStroke?>(null) }
    val inkC = Ink; val fieldC = Field; val paperC = Paper; val mutedC = Muted
    var color by remember { mutableStateOf(inkC) }
    var thick by remember { mutableStateOf(4f) }
    var erase by remember { mutableStateOf(false) }
    val palette = listOf(inkC, Color(0xFFE11D48), Color(0xFF2563EB), Color(0xFF059669), Color(0xFFF59E0B), Color(0xFFFFFFFF))
    Column(Modifier.fillMaxWidth().tile(20.dp).padding(16.dp)) {
        Text(if (Lang.en) "Sketch a frame" else "ارسم إطاراً", color = Ink, fontWeight = FontWeight.SemiBold)
        Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            palette.forEach { c ->
                Box(Modifier.size(28.dp).clip(CircleShape).background(c).border(if (c == color && !erase) 2.dp else 0.dp, inkC, CircleShape)
                    .clickable { color = c; erase = false }) }
            Box(Modifier.size(28.dp).clip(CircleShape).background(if (erase) inkC else fieldC).clickable { erase = !erase }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.FormatColorReset, if (Lang.en) "Eraser" else "ممحاة", Modifier.size(16.dp), tint = if (erase) paperC else inkC) }
            listOf(2f to "S", 4f to "M", 8f to "L").forEach { (w, l) ->
                Text(l, Modifier.clip(RoundedCornerShape(10.dp)).background(if (thick == w) inkC else fieldC).clickable { thick = w }
                    .padding(horizontal = 10.dp, vertical = 6.dp), color = if (thick == w) paperC else inkC, fontSize = 12.sp) }
            Spacer(Modifier.weight(1f))
            IconButton({ if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }, enabled = strokes.isNotEmpty()) { Icon(Icons.Outlined.Undo, null, tint = inkC) }
            IconButton({ strokes.clear(); cur = null }, enabled = strokes.isNotEmpty() || cur != null) { Icon(Icons.Outlined.Delete, null, tint = mutedC) }
        }
        Box(Modifier.fillMaxWidth().padding(top = 12.dp).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(fieldC)
            .pointerInput(color, thick, erase, fieldC) {
                detectDragGestures(
                    onDragStart = { off ->
                        val p = androidx.compose.ui.graphics.Path().apply { moveTo(off.x, off.y) }
                        cur = InkStroke(p, if (erase) fieldC else color, if (erase) thick * 3f else thick)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        cur?.path?.lineTo(change.position.x, change.position.y)
                    },
                    onDragEnd = { cur?.let { strokes.add(it) }; cur = null },
                    onDragCancel = { cur = null })
            }) {
            var tick by remember { mutableIntStateOf(0) }
            // Force recomposition while drawing
            LaunchedEffect(cur) { while (cur != null) { tick++; kotlinx.coroutines.delay(16) } }
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION") tick
                strokes.forEach { s -> drawPath(s.path, s.color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = s.width, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)) }
                cur?.let { s -> drawPath(s.path, s.color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = s.width, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)) }
            }
            if (strokes.isEmpty() && cur == null) Text(if (Lang.en) "Draw here" else "ارسم هنا", Modifier.align(Alignment.Center), color = Muted)
        }
        Button({ onDone(if (Lang.en) "Animate my doodle" else "حرّك رسمتي") }, Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) {
            Text(if (Lang.en) "Animate" else "حرّك") }
    }
}

/** Short human labels for the chips that summarise an embedded-studio request in the Brand chat. */
fun creativeModeLabel(ctx: Context, mode: String): String = when (mode) {
    "logo" -> WebData.t(ctx, "creative.logoCardTitle", if (Lang.en) "Logo" else "شعار")
    "identity" -> WebData.t(ctx, "creative.identityCardTitle", if (Lang.en) "Identity" else "هوية")
    "brand_kit" -> WebData.t(ctx, "creative.welcome.card.app_brand_kit.name", if (Lang.en) "Brand kit" else "طقم الهوية")
    "video_ad" -> WebData.t(ctx, "creative.videoCardTitle", if (Lang.en) "Video ad" else "إعلان فيديو")
    "doodle" -> if (Lang.en) "Doodle" else "رسمة"
    else -> mode
}
fun creativeFormatLabel(ctx: Context, mode: String, fmt: String): String? = when (mode) {
    "logo" -> LOGO_FORMATS.firstOrNull { it.first == fmt }?.let { WebData.t(ctx, it.second, it.first) }
    "identity" -> ID_FORMATS.firstOrNull { it.first == fmt }?.let { WebData.t(ctx, it.second, it.first) }
    else -> null
}
