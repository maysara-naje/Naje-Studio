package com.qelva.naje

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.foundation.BorderStroke

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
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

/** Canonical client paths for the standalone Creatively studio backend (CI contract: CreativelyLogicTest pins these). */
internal object CreativelyEndpoints {
    const val GENERATE = "/api/creatively/generate"
    const val VIDEO_STATUS = "/api/creatively/video-status"
    const val VIDEO_DOWNLOAD_PATH = "/api/creatively/video-download"
    const val GALLERY = "/api/creatively/gallery"
    const val RATE = "/api/creatively/designs/rate"
    const val ADMIN_CODES = "/api/admin/bulk-codes"
    fun videoDownload(operationName: String) =
        BuildConfig.API_BASE + VIDEO_DOWNLOAD_PATH + "?operationName=" + java.net.URLEncoder.encode(operationName, "UTF-8")
}

/** Stable value for a form option: machine-readable `id`/`value`, never the translated label ([15]). */
internal fun formOptionValue(o: JSONObject): String =
    o.optString("id").takeIf { it.isNotBlank() }
        ?: o.optString("value").takeIf { it.isNotBlank() }
        ?: o.label().takeIf { it.isNotBlank() }.orEmpty()

/** Server-driven option lists may contain non-objects; never crash the studio on them ([14]). */
internal fun safeFormOptions(f: JSONObject): List<JSONObject> =
    f.optJSONArray("options")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()

internal fun escapeXmlAttr(s: String): String =
    s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")

private val SERVER_PROVIDER_REGEX =
    Regex("""\b(?:gemini|veo|imagen|vertex|grok|gpt|openai|claude|anthropic|deepseek)\b(?:[a-z0-9.\-]*)?""", RegexOption.IGNORE_CASE)
private val TECHNICAL_ERROR_REGEX = Regex("""^\s*(error|code|http)\b""", RegexOption.IGNORE_CASE)

/** Scrub a raw server error for display: null => show the generic message instead ([10]). */
internal fun scrubServerError(raw: String?): String? {
    val t = raw?.trim().orEmpty()
    if (t.isBlank() || t == "null") return null
    if (t.contains('{') || t.contains("\"code\"")) return null
    if (t.firstOrNull()?.isDigit() == true) return null
    if (TECHNICAL_ERROR_REGEX.containsMatchIn(t)) return null
    val replacement = if (Lang.en) "Naje AI" else "نظام ناجي الذكي"
    return SERVER_PROVIDER_REGEX.replace(t, replacement).trim().takeIf { it.isNotBlank() }
}

/** 4xx (other than 429) fails video polling immediately instead of spinning 10 minutes ([7]). */
internal fun isFatalVideoStatusError(t: Throwable): Boolean {
    val e = t as? ApiError ?: return false
    return e.code in 400..499 && e.code != 429
}

/** Base prompt text; blank when there is no input so the caller can refuse before billing ([4]). */
internal fun buildCreativeBasePrompt(
    fields: JSONArray?,
    values: Map<String, Any>,
    prompt: String,
    logoName: String,
    labelOf: (JSONObject) -> String,
): String {
    val base = if (fields != null) (0 until fields.length()).mapNotNull { i ->
        val f = fields.optJSONObject(i) ?: return@mapNotNull null
        val v = values[f.optString("id")]
        when {
            v == null -> null
            v is List<*> -> if (v.isEmpty()) null else "${labelOf(f)}:\n - " + v.joinToString("\n - ")
            (v as? String).isNullOrBlank() -> null
            else -> "${labelOf(f)}: $v"
        }
    }.joinToString("\n\n")
    else listOfNotNull(
        prompt.trim().takeIf { it.isNotEmpty() }?.let { "Project Details: $it" },
        logoName.trim().takeIf { it.isNotEmpty() }?.let { "Logo Name: $it" },
    ).joinToString("\n")
    return base
}

/** One pen stroke: polyline points in canvas px + resolved ARGB color + width in px. */
internal data class DoodleStroke(val points: List<Offset>, val colorArgb: Int, val widthPx: Float)

/** Render doodle strokes to PNG bytes for upload; null when there is nothing to render ([13]). */
internal fun doodleStrokesToPngBytes(strokes: List<DoodleStroke>, w: Int, h: Int, bgArgb: Int): ByteArray? {
    if (w <= 0 || h <= 0 || w > 4096 || h > 4096) return null
    return runCatching {
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(bgArgb)
        strokes.forEach { s ->
            if (s.points.isEmpty()) return@forEach
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = s.colorArgb
                strokeWidth = s.widthPx.coerceAtLeast(1f)
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND
            }
            if (s.points.size == 1) {
                c.drawPoint(s.points[0].x, s.points[0].y, paint)
            } else {
                val p = android.graphics.Path()
                p.moveTo(s.points[0].x, s.points[0].y)
                for (i in 1 until s.points.size) p.lineTo(s.points[i].x, s.points[i].y)
                c.drawPath(p, paint)
            }
        }
        val baos = java.io.ByteArrayOutputStream()
        if (!bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)) return null
        baos.toByteArray().takeIf { it.isNotEmpty() }
    }.getOrNull()
}

/** Drop `creative_video_*.mp4` files older than [maxAgeMs] from the cache dir ([6]). */
internal fun cleanupOldCreativeVideos(cacheDir: File, nowMs: Long = System.currentTimeMillis(), maxAgeMs: Long = 24L * 60 * 60 * 1000) {
    runCatching {
        cacheDir.listFiles { f -> f.isFile && f.name.startsWith("creative_video_") && f.name.endsWith(".mp4") }
            ?.forEach { f -> if (nowMs - f.lastModified() > maxAgeMs) runCatching { f.delete() } }
    }
}

private data class CMode(val id: String, val key: String)
private val MODES get() = listOf(CMode("logo", "creative.logoCardTitle"), CMode("identity", "creative.identityCardTitle"), CMode("video_ad", "creative.videoCardTitle"), CMode("brand_kit", ""), CMode("for_you", ""))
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

/** Exact Tailwind color tokens matching CreativelyAI.tsx & CreativeAiProChat.tsx (G9-077). */
internal object CreativeTw {
    val Zinc950 = Color(0xFF09090B)
    val Zinc900 = Color(0xFF18181B)
    val Zinc800 = Color(0xFF27272A)
    val Zinc700 = Color(0xFF3F3F46)
    val Zinc600 = Color(0xFF52525B)
    val Zinc500 = Color(0xFF71717A)
    val Zinc400 = Color(0xFFA1A1AA)
    val Zinc300 = Color(0xFFD4D4D8)
    val Zinc200 = Color(0xFFE4E4E7)
    val Zinc100 = Color(0xFFF4F4F5)
    val Zinc50 = Color(0xFFFAFAFA)

    val Slate950 = Color(0xFF020617)
    val Slate900 = Color(0xFF0F172A)
    val Slate800 = Color(0xFF1E293B)
    val Slate600 = Color(0xFF475569)
    val Slate500 = Color(0xFF64748B)
    val Slate400 = Color(0xFF94A3B8)
    val Slate300 = Color(0xFFCBD5E1)

    val Emerald600 = Color(0xFF059669)
    val Emerald500 = Color(0xFF10B981)
    val Emerald400 = Color(0xFF34D399)

    val Amber800 = Color(0xFF92400E)
    val Amber600 = Color(0xFFD97706)
    val Amber500 = Color(0xFFF59E0B)
    val Amber400 = Color(0xFFFBBF24)
    val Amber300 = Color(0xFFFCD34D)
    val Amber50 = Color(0xFFFFFBEB)

    val Indigo900 = Color(0xFF312E81)
    val Indigo600 = Color(0xFF4F46E5)
    val Indigo500 = Color(0xFF6366F1)
    val Indigo400 = Color(0xFF818CF8)

    val Rose600 = Color(0xFFE11D48)
    val Rose500 = Color(0xFFF43F5E)
    val Rose400 = Color(0xFFFB7185)
    val Rose300 = Color(0xFFFDA4AF)

    val Purple600 = Color(0xFF9333EA)
    val Purple500 = Color(0xFFA855F7)
    val Purple400 = Color(0xFFC084FC)
    val Purple300 = Color(0xFFD8B4FE)

    val Blue600 = Color(0xFF2563EB)
    val Blue500 = Color(0xFF3B82F6)
    val Blue400 = Color(0xFF60A5FA)

    val Pink600 = Color(0xFFDB2777)
    val Pink400 = Color(0xFFF472B6)
    val Fuchsia400 = Color(0xFFE879F9)

    val Red700 = Color(0xFFB91C1C)
    val Red500 = Color(0xFFEF4444)
    val Red400 = Color(0xFFF87171)
    val Green400 = Color(0xFF4ADE80)

    val StudioCardDark = Color(0xFF111116)
    val StudioBgDark = Color(0xFF070709)
    val StudioBgLight = Color(0xFFFBFBFB)
}

/** Exact 300ms fade-in-up animation matching Tailwind `animate-fade-in-up` on result/concept cards (G9-078). */
internal const val CREATIVE_FADE_IN_UP_DURATION_MS = 300
private val CreativeFadeInUpEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

internal fun Modifier.creativeFadeInUp(
    key: Any = Unit,
    delayMillis: Int = 0,
    distance: Dp = 12.dp,
    durationMillis: Int = CREATIVE_FADE_IN_UP_DURATION_MS,
): Modifier = composed {
    val still = reducedMotion() || LocalStill.current
    val progress = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key, still) {
        if (still) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMillis,
                    delayMillis = delayMillis,
                    easing = CreativeFadeInUpEasing,
                ),
            )
        }
    }
    val p = progress.value
    this.graphicsLayer {
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * distance.toPx()
    }
}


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
    if (operationName.isBlank()) {
        return@coroutineScope VideoPollResult(
            error = WebData.t(ctx, "creative.m296", if (Lang.en) "Failed to generate video." else "فشل إنشاء الفيديو.")
        )
    }
    val pollStartMs = 5_000L
    val pollMaxMs = 30_000L
    val backoffFactor = 1.5
    val maxTotalWaitMs = 10L * 60L * 1000L // 10 minutes
    val simIntervalMs = 2_000L
    val startedAt = System.currentTimeMillis()

    val progressLock = Any()
    var simProgress = 0.0 // guarded by progressLock: touched by simJob and the poll loop
    var consecutiveErrors = 0
    onProgress(0)

    fun failLocked(error: String): VideoPollResult = VideoPollResult(error = error)

    val simJob = launch {
        while (true) {
            delay(simIntervalMs)
            val next = synchronized(progressLock) {
                if (simProgress < 95.0) {
                    simProgress += (95.0 - simProgress) * 0.05
                    simProgress.roundToInt().coerceIn(0, 95)
                } else null
            }
            if (next != null) onProgress(next)
        }
    }

    try {
        var currentDelay = pollStartMs
        while (true) {
            delay(currentDelay)
            if (System.currentTimeMillis() - startedAt > maxTotalWaitMs) {
                simJob.cancel()
                return@coroutineScope failLocked(
                    WebData.t(
                        ctx,
                        "creative.videoTimeout",
                        if (Lang.en) "Video generation took longer than expected. Please try again." else "توليد الفيديو أخد وقت أطول من المتوقع. جرّب مرة ثانية.",
                    )
                )
            }

            val statusResult: JSONObject? = try {
                Backend.videoStatus(operationName).also { consecutiveErrors = 0 }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: ApiError) {
                if (isFatalVideoStatusError(e)) {
                    simJob.cancel()
                    return@coroutineScope failLocked(
                        scrubServerError(e.message) ?: WebData.t(ctx, "creative.m296", if (Lang.en) "Failed to generate video." else "فشل إنشاء الفيديو.")
                    )
                }
                consecutiveErrors++
                if (consecutiveErrors >= 5) {
                    simJob.cancel()
                    return@coroutineScope failLocked(
                        scrubServerError(e.message) ?: WebData.t(ctx, "creative.m296", if (Lang.en) "Failed to generate video." else "فشل إنشاء الفيديو.")
                    )
                }
                null
            } catch (_: Exception) {
                consecutiveErrors++
                if (consecutiveErrors >= 5) {
                    simJob.cancel()
                    return@coroutineScope failLocked(
                        WebData.t(ctx, "creative.m296", if (Lang.en) "Failed to generate video." else "فشل إنشاء الفيديو.")
                    )
                }
                null
            }
            if (statusResult == null) {
                currentDelay = minOf((currentDelay * backoffFactor).toLong(), pollMaxMs)
                continue
            }

            val serverProg = statusResult.optInt("progress", -1)
            if (serverProg > 0) {
                val clamped = serverProg.coerceAtMost(95)
                synchronized(progressLock) { if (clamped > simProgress) simProgress = clamped.toDouble() }
                onProgress(clamped)
            }

            val errText = statusResult.optString("error").takeIf { it.isNotBlank() && it != "null" }
            val state = statusResult.optString("state").uppercase(Locale.US)
            val isDone = statusResult.optBoolean("done", false) || state == "SUCCEEDED" || state == "COMPLETED"

            if ((errText != null && !isDone) || state == "FAILED") {
                simJob.cancel()
                return@coroutineScope failLocked(
                    scrubServerError(errText) ?: WebData.t(ctx, "creative.m296", if (Lang.en) "Failed to generate video." else "فشل إنشاء الفيديو.")
                )
            }

            if (isDone) {
                simJob.cancel()
                val downloaded = downloadVideoBlob(ctx, operationName)
                if (downloaded.url != null) onProgress(100)
                return@coroutineScope downloaded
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
        val token = try {
            Backend.auth?.currentUser?.getIdToken(false)?.await()?.token
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
        val reqBuilder = Request.Builder().url(downloadUrl)
        if (!token.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $token")
        videoBlobHttp.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                return@withContext VideoPollResult(
                    error = WebData.t(ctx, "creative.videoFileFail", if (Lang.en) "Failed to load the final video file." else "فشل تحميل ملف الفيديو النهائي.")
                )
            }
            val body = resp.body ?: return@withContext VideoPollResult(
                error = WebData.t(ctx, "creative.videoFileFail", if (Lang.en) "Failed to load the final video file." else "فشل تحميل ملف الفيديو النهائي.")
            )
            val outFile = File(ctx.cacheDir, "creative_video_${System.currentTimeMillis()}.mp4")
            body.byteStream().use { input ->
                outFile.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
            }
            if (outFile.length() == 0L) {
                runCatching { outFile.delete() }
                return@withContext VideoPollResult(
                    error = WebData.t(ctx, "creative.videoFileFail", if (Lang.en) "Failed to load the final video file." else "فشل تحميل ملف الفيديو النهائي.")
                )
            }
            cleanupOldCreativeVideos(ctx.cacheDir)
            VideoPollResult(url = "file://${outFile.absolutePath}")
        }
    } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
    } catch (_: Exception) {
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
    var tab by remember {
        mutableIntStateOf(
            when {
                preview && embed == null && PreviewFlags.sub == "pro" -> 2
                preview && embed == null && PreviewFlags.sub == "admin" -> 3
                else -> 0
            }
        )
    }
    val st = embed?.form ?: remember { CreativeFormState(if (preview && PreviewFlags.sub.substringBefore("@") in listOf("logo", "identity", "video_ad", "brand_kit")) PreviewFlags.sub.substringBefore("@") else "identity") }
    val refs = st.refs; var entity by st::entity; val traits = st.traits; var otherTrait by st::otherTrait
    var genTier by st::genTier
    var mode by st::mode; var logoFmt by st::logoFmt; var idFmt by st::idFmt
    // «من أجلك» state (CreativelyAI.tsx forYouCategory / forYouTemplateId / forYouValues / aspectRatio)
    var forYouCat by remember { mutableStateOf("certificates") }
    var forYouTpl by remember { mutableStateOf<String?>(null) }
    val forYouVals = remember { mutableStateMapOf<String, String>() }
    var forYouAspect by remember { mutableStateOf("1:1") }
    val df = st.df
    var prompt by st::prompt; var logoName by st::logoName
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }; var progress by remember { mutableIntStateOf(0) }
    var videoPolling by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<JSONObject?>(if (preview) JSONObject().put("conceptTitle", tr(R.string.s_e62ff0a8)).put("conceptExplanation", tr(R.string.s_c5f1a8a1)) else null) }
    var designId by remember { mutableStateOf<String?>(null) }; var rating by remember { mutableIntStateOf(0) }; var isRated by remember { mutableStateOf(false) }
    var videoUrl by remember { mutableStateOf<String?>(null) }; var paywall by remember { mutableStateOf(false) }
    var lastPromptUsed by remember { mutableStateOf("") }

    // Secret 7-click admin trigger (G9-035) + isModelsSoon flag (G9-036 / G9-050) + Pro Settings modal (G9-056)
    var adminClickCount by remember { mutableIntStateOf(0) }
    var lastAdminTapMs by remember { mutableLongStateOf(0L) }
    var isModelsSoon by remember {
        mutableStateOf(
            if (preview) false
            else ctx.getSharedPreferences("creatively_admin_v1", Context.MODE_PRIVATE).getBoolean("is_models_soon", false)
        )
    }
    var showProSettingsModal by remember { mutableStateOf(false) }
    fun handleAdminSecretClick() {
        if (embed != null || !(UserFlags.admin || UserTier.isAdmin)) {
            adminClickCount = 0
            return
        }
        val now = System.currentTimeMillis()
        adminClickCount = if (now - lastAdminTapMs > 2_000L) 1 else adminClickCount + 1
        lastAdminTapMs = now
        if (adminClickCount >= 7) {
            adminClickCount = 0
            tab = 3
        }
    }

    // Brand Kit item selection + sliding right config sheet state (G9-019)
    val selectedKitItems = remember { mutableStateListOf<String>() }
    val kitItemConfigs = remember { mutableStateMapOf<String, BrandKitItemConfig>() }
    var activeKitItemToConfigure by remember { mutableStateOf<String?>(null) }

    // Personal Creations Modal (G9-014)
    var showPersonalGalleryModal by remember { mutableStateOf(false) }
    var personalCreations by remember { mutableStateOf<List<ProGalleryItem>>(emptyList()) }
    var galleryLoading by remember { mutableStateOf(false) }
    var galleryError by remember { mutableStateOf<String?>(null) }
    fun refreshGallery() {
        if (preview) return
        if (galleryLoading) return
        galleryLoading = true
        galleryError = null
        scope.launch {
            runCatching {
                val uid = Backend.uid ?: throw IllegalStateException("signed-out")
                val docs = Backend.fsQuery("generated_media", mapOf("ownerId" to uid), limit = 60)
                docs.mapNotNull { d ->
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
            }.onSuccess { personalCreations = it }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    if (e !is IllegalStateException || e.message != "signed-out") galleryError = humanError(e)
                }
            galleryLoading = false
        }
    }
    LaunchedEffect(Unit) { refreshGallery() }
    LaunchedEffect(showPersonalGalleryModal) {
        if (!preview && showPersonalGalleryModal) refreshGallery()
    }

    val configKey = when (mode) { "video_ad" -> "video_ad"; "brand_kit" -> "brand_kit"; "logo" -> if (logoFmt == "billboard") "billboard" else null; else -> idFmt }
    val fields = configKey?.let { forms.optJSONArray(it) }

    fun buildPrompt(): String {
        if (mode == "for_you") {
            val t = ForYouData.load(ctx).second.firstOrNull { it.id == forYouTpl } ?: return ""
            if (t.fields.none { forYouVals[it.id].orEmpty().isNotBlank() }) return ""
            return buildForYouPrompt(t, forYouVals.toMap(), Lang.en)
        }
        val base = buildCreativeBasePrompt(fields, df.toMap(), prompt, logoName) { it.label() }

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

    val genGuard = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    fun generate(concept: String? = null, overridePrompt: String? = null, isEditAction: Boolean = false) {
        if (busy || !genGuard.compareAndSet(false, true)) return
        val p = concept ?: overridePrompt ?: buildPrompt()
        if (p.isBlank()) { genGuard.set(false); err = WebData.t(ctx, "creative.errorInputCompanyDetails"); return }
        if (!preview && studioLocked("creative")) { genGuard.set(false); PayGate.show = true; return }
        val baseImagePayload = if (isEditAction) result?.optString("imageUrl")?.takeIf { it.isNotBlank() } else null
        lastPromptUsed = p
        hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        busy = true; videoPolling = false; err = null; result = null; videoUrl = null; designId = null; rating = 0; isRated = false; progress = 0
        scope.launch {
            try {
                runCatching {
                    val rt = if (mode == "video_ad") fields?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.firstOrNull { it.optString("id") == "resultType" } }
                        ?.optJSONArray("options")?.let { o ->
                            (0 until o.length()).mapNotNull { o.optJSONObject(it) }
                                .firstOrNull { formOptionValue(it) == df["resultType"] || it.label() == df["resultType"] }?.optString("id")
                        } ?: "video" else null
                    val idempotencyKey = java.util.UUID.randomUUID().toString()
                    val b = JSONObject().put("prompt", p).put("mode", mode).put("logoName", logoName).put("chatId", "creatively_${mode}_${System.currentTimeMillis()}").put("idempotencyKey", idempotencyKey)
                if (mode == "identity") b.put("identityFormat", idFmt)
                if (mode == "logo") b.put("logoFormat", logoFmt)
                if (mode == "for_you") b.put("aspectRatio", forYouAspect)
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
                                Backend.fsCreate("generated_media", JSONObject().put("ownerId", uid).put("userId", uid).put("type", "video").put("mediaType", "video").put("mediaUrl", Backend.videoDownloadUrl(op)).put("localUrl", pollRes.url).put("prompt", d.optString("conceptTitle").ifBlank { p }).put("studio", "creativelyAI").put("createdAt", System.currentTimeMillis()))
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
                }.onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    if ((e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true) paywall = true else err = humanError(e)
                }
            } finally {
                videoPolling = false
                busy = false
                genGuard.set(false)
            }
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
    if (embed == null && tab == 3) {
        CreativelyAdminScreen(
            preview = preview,
            isModelsSoon = isModelsSoon,
            onToggleModelsSoon = { next ->
                isModelsSoon = next
                ctx.getSharedPreferences("creatively_admin_v1", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("is_models_soon", next)
                    .apply()
            },
            onBack = { tab = 0 },
        )
        return
    }

    val dark = IsDark
    val twInk = if (dark) Color.White else CreativeTw.Zinc950
    val twMuted = if (dark) CreativeTw.Zinc400 else CreativeTw.Zinc600
    val twBorder = if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc200

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (embed == null) {
                FaceBar("Creatively Studio", Icons.Outlined.Palette, "studio", { tab = if (it == "gallery") 1 else 0 }, onBack)
                // Studio quick bar: Creative AI Pro chat launcher (G9-007) + Personal Library Modal (G9-014) + Pro Settings (G9-056)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { tab = 2 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (dark) Color(0x1AF59E0B) else CreativeTw.Amber50,
                        border = BorderStroke(1.dp, if (dark) Color(0x4DF59E0B) else Color(0xFFFDE68A)),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(15.dp), tint = CreativeTw.Amber500)
                            Text(
                                if (Lang.en) "Creative AI Pro" else "المساعد الفائق Pro",
                                color = if (dark) CreativeTw.Amber300 else CreativeTw.Amber800,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Surface(
                        onClick = { showPersonalGalleryModal = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (dark) Color.White.copy(alpha = 0.05f) else CreativeTw.Zinc100,
                        border = BorderStroke(1.dp, twBorder),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.History, null, Modifier.size(15.dp), tint = CreativeTw.Amber500)
                            Text(
                                WebData.t(ctx, "creative.m272", if (Lang.en) "My Library" else "مكتبتي الفنية"),
                                color = twInk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (personalCreations.isNotEmpty()) {
                                Surface(shape = CircleShape, color = Color(0x26F59E0B)) {
                                    Text(
                                        "${personalCreations.size}",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        color = if (dark) CreativeTw.Amber400 else Color(0xFFB45309),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        onClick = { showProSettingsModal = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (dark) Color.White.copy(alpha = 0.05f) else CreativeTw.Zinc100,
                        border = BorderStroke(1.dp, twBorder),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.Settings, null, Modifier.size(15.dp), tint = if (dark) CreativeTw.Zinc300 else CreativeTw.Zinc700)
                            Text(
                                WebData.t(ctx, "creative.m192", if (Lang.en) "Settings" else "الإعدادات"),
                                color = twInk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            val formScroll = embed?.form?.scroll ?: rememberScrollState()
            if (preview && PreviewFlags.sub.endsWith("@form")) {
                LaunchedEffect(formScroll.maxValue) { formScroll.scrollTo(1500.coerceAtMost(formScroll.maxValue)) }
            }

            // Smooth scroll refs matching CreativelyAI.tsx lines 1029-1039 (G9-049: 100ms delay, center on loading, start on output)
            var viewportHeightPx by remember { mutableIntStateOf(0) }
            var loadingAnchorY by remember { mutableIntStateOf(0) }
            var outputAnchorY by remember { mutableIntStateOf(0) }
            LaunchedEffect(busy, videoPolling, result, videoUrl) {
                if (preview) return@LaunchedEffect
                if (busy && loadingAnchorY > 0) {
                    delay(100L)
                    val target = (loadingAnchorY - viewportHeightPx / 3).coerceIn(0, formScroll.maxValue)
                    formScroll.animateScrollTo(target, tween(420))
                } else if ((result != null || videoPolling || videoUrl != null) && outputAnchorY > 0) {
                    delay(100L)
                    formScroll.animateScrollTo(outputAnchorY.coerceIn(0, formScroll.maxValue), tween(420))
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .onGloballyPositioned { viewportHeightPx = it.size.height }
                    .verticalScroll(formScroll)
                    .padding(20.dp)
                    .animateContentSize()
            ) {
                // Quiet open — 7-click secret trigger on header title opens Admin Panel (G9-035)
                Text(
                    WebData.t(ctx, "creative.workspaceTitle", if (Lang.en) "What are you making?" else "شو بدك تصمّم؟"),
                    color = twInk,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 28.sp,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::handleAdminSecretClick,
                    ),
                )
                Text(
                    WebData.t(ctx, "creative.workspaceSub", if (Lang.en) "Pick a type, fill in the details, then create." else "اختر النوع، عبّي التفاصيل، واضغط إنشاء."),
                    Modifier.padding(top = 6.dp, bottom = 14.dp),
                    color = twMuted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )

                // "Models coming soon" banner (G9-036 & G9-050)
                AnimatedVisibility(visible = isModelsSoon, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (dark) Color(0x26F59E0B) else CreativeTw.Amber50,
                        border = BorderStroke(1.dp, if (dark) Color(0x59F59E0B) else Color(0xFFFCD34D)),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), tint = if (dark) CreativeTw.Amber400 else CreativeTw.Amber600)
                            Text(
                                text = if (Lang.en) "Models coming soon" else "النماذج قريباً",
                                color = if (dark) CreativeTw.Amber300 else CreativeTw.Amber800,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // 2×2 mode grid with exact Tailwind accent colors (G9-077)
                data class ModeCardSpec(val id: String, val icon: ImageVector, val titleKey: String, val titleFb: String, val descFb: String, val accentLight: Color, val accentDark: Color)
                val modes = listOf(
                    ModeCardSpec("logo", Icons.Outlined.Image, "creative.logoCardTitle", if (Lang.en) "Logo" else "شعار", if (Lang.en) "A mark for your name or product." else "علامة لاسمك أو منتجك.", CreativeTw.Blue600, CreativeTw.Blue400),
                    ModeCardSpec("identity", Icons.Outlined.Tag, "creative.identityCardTitle", if (Lang.en) "Identity" else "هوية", if (Lang.en) "Posts, covers, cards — one look." else "منشورات وبطاقات بنفس الروح.", CreativeTw.Purple600, CreativeTw.Purple400),
                    // Owner 12/07: «من أجلك» (web CreativelyAI.tsx card id for_you, Heart) replaces «رسمة» + its drawing pad.
                    ModeCardSpec("for_you", Icons.Outlined.FavoriteBorder, "creative.forYouCardTitle", if (Lang.en) "For You" else "من أجلك", if (Lang.en) "Tailored custom designs" else "تصاميم مخصّصة جاهزة", CreativeTw.Emerald600, CreativeTw.Emerald400),
                    ModeCardSpec("video_ad", Icons.Outlined.Movie, "creative.videoCardTitle", if (Lang.en) "Video ad" else "إعلان فيديو", if (Lang.en) "A short promotional clip." else "مقطع ترويجي قصير.", CreativeTw.Rose600, CreativeTw.Rose400),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    modes.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { mc ->
                                val on = mode == mc.id || (mc.id == "identity" && mode == "brand_kit")
                                val accent = if (dark) mc.accentDark else mc.accentLight
                                Surface(
                                    onClick = {
                                        mode = mc.id; df.clear(); err = null
                                        if (mc.id == "for_you" && forYouTpl == null) ForYouData.load(ctx).second.firstOrNull()?.let { forYouTpl = it.id; forYouAspect = it.defaultAspectRatio }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    // Owner 12/07: tint composited onto an opaque base, so the elevation shadow never shows through as a grey inner square.
                                    color = if (on) {
                                        accent.copy(alpha = if (dark) 0.14f else 0.08f).compositeOver(if (dark) Color(0xFF18181B) else Color.White)
                                    } else {
                                        if (dark) Color(0xCC18181B) else Color.White
                                    },
                                    border = BorderStroke(if (on) 1.5.dp else 1.dp, if (on) accent else twBorder),
                                    shadowElevation = if (on && !dark) 2.dp else 0.dp,
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        Box(
                                            Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (on) accent else accent.copy(alpha = if (dark) 0.16f else 0.10f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(mc.icon, null, Modifier.size(18.dp), tint = if (on) Color.White else accent)
                                        }
                                        Text(
                                            WebData.t(ctx, mc.titleKey, mc.titleFb),
                                            Modifier.padding(top = 10.dp),
                                            color = if (on) accent else twInk,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            WebData.t(ctx, mc.titleKey.replace("Title", "Desc"), mc.descFb),
                                            Modifier.padding(top = 4.dp),
                                            color = twMuted,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                // ---- form panel (exact bg-white dark:bg-[#111116] border-zinc-200 dark:border-zinc-800 + 300ms animate-fade-in-up) ----
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .creativeFadeInUp(key = "form-$mode")
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (dark) CreativeTw.StudioCardDark else Color.White)
                        .border(1.dp, twBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp)
                ) {
                    if (mode == "for_you") {
                        // ForYouStudioPanel.tsx: selector strip + fields form; the prompt is buildForYouPrompt().
                        ForYouSelectorStrip(forYouCat, { forYouCat = it }, forYouTpl, { t -> forYouTpl = t.id; forYouVals.clear(); forYouAspect = t.defaultAspectRatio }, disabled = busy)
                        ForYouFieldsForm(forYouTpl, forYouVals, { id, v -> forYouVals[id] = v }, disabled = busy)
                    }
                    if (false && mode == "doodle") {
                        DoodlePad { doodleText, doodleImage ->
                            prompt = doodleText
                            doodleImage?.let { refs.add("doodle_${System.currentTimeMillis()}.png" to it) }
                            mode = "video_ad"
                            df.clear()
                            val vidFields = forms.optJSONArray("video_ad")
                            val firstTextId = vidFields?.let { a ->
                                (0 until a.length()).mapNotNull { a.optJSONObject(it) }
                                    .firstOrNull { it.optString("type") in listOf("text", "textarea") }?.optString("id")
                            }
                            if (!firstTextId.isNullOrBlank()) df[firstTextId] = doodleText
                        }
                        return@Column
                    }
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
                    if (mode != "for_you") { // For You (web) has its own fields form instead of the who/what steps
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
                            val f = fields.optJSONObject(i) ?: return@forEach
                            val fId = f.optString("id")
                            if (fId == "videoDuration") {
                                val rtStr = (df["resultType"] as? String).orEmpty()
                                val isVid = rtStr.isBlank() || rtStr == "video" || rtStr.contains("Video", ignoreCase = true) || rtStr.contains("فيديو")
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

                    } // end: not for_you
                    if (mode != "video_ad") {
                        Text(
                            if (embed != null) (if (Lang.en) "Quality" else "الجودة") else WebData.t(ctx, "creative.chooseModel"),
                            Modifier.padding(top = 12.dp, bottom = 6.dp),
                            color = if (dark) CreativeTw.Zinc300 else CreativeTw.Zinc700,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple("lite", if (embed != null) (if (Lang.en) "Lite" else "لايت") else "Naje Imagine Lite", "0.5"),
                                Triple("standard", if (embed != null) (if (Lang.en) "Standard" else "عادي") else "Naje Imagine", "1"),
                                Triple("pro", if (embed != null) (if (Lang.en) "Pro" else "برو") else "Naje Imagine Pro", "1.5"),
                            ).forEach { (id, n, _) ->
                                val on = genTier == id
                                Surface(
                                    onClick = { genTier = id },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (on) {
                                        if (dark) CreativeTw.Zinc800 else Color.White
                                    } else {
                                        if (dark) Color(0x9918181B) else CreativeTw.Zinc50
                                    },
                                    border = BorderStroke(
                                        if (on) 2.dp else 1.dp,
                                        if (on) (if (dark) Color.White else CreativeTw.Zinc950) else twBorder,
                                    ),
                                ) {
                                    Box(Modifier.padding(vertical = 10.dp, horizontal = 6.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            n,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (on) twInk else twMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    err?.let { errorMsg ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (dark) Color(0x33450A0A) else Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, if (dark) Color(0xFF991B1B) else Color(0xFFFECACA)),
                        ) {
                            Text(
                                errorMsg,
                                color = if (dark) CreativeTw.Red400 else CreativeTw.Red700,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                        Button(
                            onClick = {
                                if (embed != null) {
                                    val p = buildPrompt()
                                    if (p.isBlank() && refs.isEmpty()) {
                                        err = WebData.t(ctx, "creative.errorInputCompanyDetails")
                                    } else {
                                        err = null
                                        embed.onGenerate(
                                            studioPayload(),
                                            refs.map { (nm, data) -> Triple(nm, data, st.refRoles[nm] ?: "product") },
                                        )
                                    }
                                } else {
                                    generate()
                                }
                            },
                            modifier = Modifier.height(48.dp).pressScale(),
                            enabled = if (embed != null) !embed.busy else !busy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (dark) Color.White else CreativeTw.Zinc950,
                                contentColor = if (dark) CreativeTw.Zinc950 else Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 24.dp),
                        ) {
                            Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp))
                            Text(
                                if (embed != null) (if (Lang.en) "Create" else "إنشاء")
                                else WebData.t(ctx, "creative.startInnovatingBtn", tr(R.string.s_a761ed65)),
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))

                // Loading / Video Progress (G9-024) + smooth scroll anchor (G9-049)
                Box(Modifier.fillMaxWidth().onGloballyPositioned { loadingAnchorY = it.positionInParent().y.roundToInt() }) {
                    if (busy || videoPolling) {
                        Column(Modifier.fillMaxWidth()) {
                            if (mode == "video_ad" || videoPolling) {
                                VideoProcessingBar(progress = progress)
                                Spacer(Modifier.height(10.dp))
                                InkPlaceholder("video", 16f / 9f, if (progress > 0) "$progress%" else (if (Lang.en) "Processing video..." else "جاري معالجة الفيديو..."))
                            } else {
                                InkPlaceholder("image", 1f, tr(R.string.s_3c7255bc))
                            }
                        }
                    }
                }

                // Results: Concepts (G9-013), Image Result Card (G9-017), Video Result + smooth scroll anchor (G9-049)
                Column(Modifier.fillMaxWidth().onGloballyPositioned { outputAnchorY = it.positionInParent().y.roundToInt() }) {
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
                                        runCatching { Backend.call(CreativelyEndpoints.RATE, JSONObject().put("id", id).put("rating", star)) }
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
                        // Preview / text-only concept explanation fallback when no imageUrl (300ms animate-fade-in-up)
                        if (r.optJSONArray("concepts") == null) {
                            val titleTxt = r.optString("conceptTitle").takeIf { it.isNotBlank() }
                            val explTxt = r.optString("conceptExplanation").takeIf { it.isNotBlank() }
                            if (titleTxt != null || explTxt != null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp)
                                        .creativeFadeInUp(key = "concept-only-$titleTxt"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (dark) Color(0x9909090B) else CreativeTw.Zinc50,
                                    border = BorderStroke(1.dp, twBorder),
                                ) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        titleTxt?.let {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), tint = twInk)
                                                Text(it, style = MaterialTheme.typography.titleLarge, color = twInk, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        explTxt?.let { Text(it, color = twMuted, style = MaterialTheme.typography.bodyMedium) }
                                    }
                                }
                            }
                        }
                    }

                    // Video Result Card (300ms animate-fade-in-up)
                    videoUrl?.let { vUrl ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .creativeFadeInUp(key = vUrl),
                            shape = RoundedCornerShape(24.dp),
                            color = if (dark) Color(0xE618181B) else Color.White,
                            border = BorderStroke(1.dp, twBorder),
                        ) {
                            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    WebData.t(ctx, "creative.m019", if (Lang.en) "Video successfully generated!" else "تم تجهيز الفيديو بنجاح!"),
                                    color = twInk,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                MediaItem(vUrl)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { downloadDesign(ctx, vUrl, isVideo = true) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (dark) Color.White else CreativeTw.Zinc950,
                                            contentColor = if (dark) CreativeTw.Zinc950 else Color.White,
                                        ),
                                    ) {
                                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(WebData.t(ctx, "creative.m018", if (Lang.en) "Download Video" else "تحميل الفيديو"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { videoUrl = null; result = null; prompt = ""; refs.clear() },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, twBorder),
                                    ) {
                                        Icon(Icons.Outlined.Add, null, Modifier.size(16.dp), tint = twInk)
                                        Spacer(Modifier.width(6.dp))
                                        Text(WebData.t(ctx, "creative.newBtn", if (Lang.en) "New" else "جديد"), color = twInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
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
            loading = galleryLoading,
            error = galleryError,
            onDelete = { id ->
                val prev = personalCreations
                personalCreations = prev.filterNot { it.id == id }
                scope.launch {
                    runCatching { Backend.fsDelete("generated_media", id) }
                        .onFailure { e ->
                            if (e is kotlinx.coroutines.CancellationException) throw e
                            personalCreations = prev
                            err = humanError(e)
                        }
                }
            },
            onDismiss = { showPersonalGalleryModal = false },
        )
    }
    if (showProSettingsModal) {
        CreativeProSettingsModal(
            onOpenProWithMode = {
                showProSettingsModal = false
                tab = 2
            },
            onDismiss = { showProSettingsModal = false },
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .creativeFadeInUp(key = concepts),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .creativeFadeInUp(key = "concept-${concepts.size}-$idx", delayMillis = idx * 45),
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
    val scope = rememberCoroutineScope()
    val dark = IsDark
    val maxImgHeight = (LocalConfiguration.current.screenHeightDp * 0.70f).dp
    var zoom by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var editInput by remember { mutableStateOf("") }

    val cardBg = if (dark) Color(0xE618181B) else Color.White
    val subBg = if (dark) Color(0x9909090B) else Color(0xFFFAFAFA)
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .creativeFadeInUp(key = imageUrl),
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

            // Generated image (max-h 70vh, object-contain) with scale-105 hover + black/40 overlay + "عرض كامل" (G9-063)
            val imgInteraction = remember { MutableInteractionSource() }
            val imgHovered by imgInteraction.collectIsHoveredAsState()
            val imgPressed by imgInteraction.collectIsPressedAsState()
            val showHoverOverlay = imgHovered || imgPressed
            val imgScale by animateFloatAsState(
                targetValue = if (showHoverOverlay) 1.05f else 1f,
                animationSpec = tween(300),
                label = "resultImgScale",
            )
            val hoverOverlayAlpha by animateFloatAsState(
                targetValue = if (showHoverOverlay) 1f else 0f,
                animationSpec = tween(220),
                label = "resultImgOverlay",
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (dark) CreativeTw.Zinc950 else CreativeTw.Zinc100)
                    .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                    .hoverable(imgInteraction)
                    .clickable(
                        interactionSource = imgInteraction,
                        indication = null,
                        onClick = { zoom = true },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(imageUrl).crossfade(true).build(),
                    contentDescription = "Generated Design",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxImgHeight)
                        .graphicsLayer {
                            scaleX = imgScale
                            scaleY = imgScale
                        },
                    contentScale = ContentScale.Fit,
                )
                if (hoverOverlayAlpha > 0.01f) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = hoverOverlayAlpha }
                            .background(Color.Black.copy(alpha = 0.40f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            shadowElevation = 6.dp,
                        ) {
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                                Text(
                                    text = if (Lang.en) "Full View" else "عرض كامل",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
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
                        onClick = { downloadSvgDesign(scope, ctx, imageUrl, mode) },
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

            // Expandable Edit Design Textarea (300ms animate-fade-in-down)
            AnimatedVisibility(
                visible = isEditing,
                enter = expandVertically(tween(CREATIVE_FADE_IN_UP_DURATION_MS, easing = CreativeFadeInUpEasing)) +
                    fadeIn(tween(CREATIVE_FADE_IN_UP_DURATION_MS, easing = CreativeFadeInUpEasing)),
                exit = shrinkVertically(tween(240)) + fadeOut(tween(200)),
            ) {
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
                            modifier = Modifier.creativeFadeInUp(key = "rated-$isRated"),
                        )
                    }
                }
            }

            // Brand Kit Visual Strategy Pack OR Concept Explanation Card (300ms animate-fade-in-up)
            if (mode == "brand_kit" && (brandKitSlogan != null || brandKitColors != null || brandKitTypography != null || brandKitGuidelines != null)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .creativeFadeInUp(key = "brandkit-$imageUrl"),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .creativeFadeInUp(key = "concept-$imageUrl"),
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

/** SVG export to Downloads (G9-017): embeds the image bytes as a data URL so the file is self-contained. */
internal fun downloadSvgDesign(scope: CoroutineScope, ctx: Context, imageUrl: String, mode: String) {
    if (imageUrl.isBlank()) return
    scope.launch(Dispatchers.IO) {
        fun toastOk() = scope.launch(Dispatchers.Main) {
            android.widget.Toast.makeText(ctx, if (Lang.en) "SVG saved to Downloads" else "انحفظ ملف SVG بالتنزيلات", android.widget.Toast.LENGTH_SHORT).show()
        }
        fun toastFail() = scope.launch(Dispatchers.Main) {
            android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't save SVG" else "ما قدرنا نحفظ ملف SVG", android.widget.Toast.LENGTH_SHORT).show()
        }
        try {
            val (bytes, mime) = svgSourceBytes(ctx, imageUrl)
            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            val svgContent = """<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024"><image href="data:${escapeXmlAttr(mime)};base64,${escapeXmlAttr(b64)}" width="1024" height="1024"/></svg>"""
            val fileName = "creative-ai-$mode-${System.currentTimeMillis()}.svg"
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
            val uri = ctx.contentResolver.insert(collection, values)
                ?: throw IllegalStateException("MediaStore insert returned null")
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(svgContent.toByteArray(Charsets.UTF_8)) }
                ?: throw IllegalStateException("Cannot open output stream")
            toastOk()
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            toastFail()
        }
    }
}

/** Fetch raw image bytes + mime for SVG embedding; throws when the source cannot be read. */
private fun svgSourceBytes(ctx: Context, imageUrl: String): Pair<ByteArray, String> {
    if (imageUrl.startsWith("data:")) {
        val mime = imageUrl.substringAfter("data:").substringBefore(";").takeIf { it.contains("/") } ?: "image/png"
        val bytes = android.util.Base64.decode(imageUrl.substringAfter(",", ""), android.util.Base64.DEFAULT)
        if (bytes.isEmpty()) throw IllegalStateException("Empty data URL")
        return bytes to mime
    }
    if (imageUrl.startsWith("file://")) {
        val f = File(java.net.URI(imageUrl))
        if (!f.isFile || f.length() == 0L) throw IllegalStateException("Local file missing")
        return f.readBytes() to "image/png"
    }
    if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) {
        videoBlobHttp.newCall(Request.Builder().url(imageUrl).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty body")
            if (bytes.isEmpty()) throw IllegalStateException("Empty body")
            val mime = resp.header("Content-Type")?.substringBefore(";")?.takeIf { it.contains("/") } ?: "image/png"
            return bytes to mime
        }
    }
    throw IllegalStateException("Unsupported image URL")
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
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
            .creativeFadeInUp(key = "brand_kit_selector"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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

@Composable private fun Seg(items: List<Pair<String, String>>, sel: String, on: (String) -> Unit) {
    val dark = IsDark
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, l) ->
            val on2 = id == sel
            Surface(
                onClick = { on(id) },
                modifier = Modifier.pressScale(),
                shape = RoundedCornerShape(20.dp),
                color = if (on2) {
                    if (dark) Color.White else CreativeTw.Zinc950
                } else {
                    if (dark) Color(0xCC27272A) else CreativeTw.Zinc100
                },
                border = BorderStroke(
                    if (on2) 1.5.dp else 1.dp,
                    if (on2) (if (dark) Color.White else CreativeTw.Zinc950) else (if (dark) CreativeTw.Zinc700 else CreativeTw.Zinc200),
                ),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val fg = if (on2) (if (dark) CreativeTw.Zinc950 else Color.White) else (if (dark) CreativeTw.Zinc200 else CreativeTw.Zinc700)
                    Text(l, color = fg, fontSize = 13.sp, fontWeight = if (on2) FontWeight.Bold else FontWeight.Medium)
                    if (on2) { Spacer(Modifier.width(6.dp)); DrawnCheck(true, fg, 14.dp) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun FormField(f: JSONObject, df: MutableMap<String, Any>, busy: Boolean = false) {
    val id = f.optString("id"); val opts = safeFormOptions(f)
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
                val pairs = opts.map { o -> formOptionValue(o) to o.label() }
                val sel = (df[id] as? String)?.takeIf { v -> pairs.any { it.first == v } }
                    ?: pairs.firstOrNull()?.first.orEmpty()
                if (df[id] == null && pairs.isNotEmpty()) df[id] = pairs.first().first
                Seg(pairs, sel) { df[id] = it }
            }
            f.optString("type") in listOf("multicheckbox", "checkbox") -> {
                Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                @Suppress("UNCHECKED_CAST") val cur = (df[id] as? List<String>).orEmpty()
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    opts.forEach { o ->
                        val v = formOptionValue(o); val l = o.label()
                        CChip(v in cur, l) { df[id] = if (v in cur) cur - v else cur + v }
                    }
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

internal fun resolveBillboardGuideId(stored: String): String {
    val v = stored.trim()
    if (v.isEmpty()) return BILLBOARD_GUIDES.first().id
    BILLBOARD_GUIDES.firstOrNull { it.id.equals(v, ignoreCase = true) }?.let { return it.id }
    BILLBOARD_GUIDES.firstOrNull { it.labelAr == v || it.labelEn == v }?.let { return it.id }
    return BILLBOARD_GUIDES.first().id
}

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
    val activeId = resolveBillboardGuideId(curVal)
    val activeGuide = BILLBOARD_GUIDES.firstOrNull { it.id == activeId } ?: BILLBOARD_GUIDES.first()

    LaunchedEffect(curVal) {
        val stored = (df["billboardSize"] as? String).orEmpty()
        val id = resolveBillboardGuideId(stored)
        if (stored != id) df["billboardSize"] = id
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 5 Interactive Size Guide Cards
        BILLBOARD_GUIDES.forEach { guide ->
            val guideVal = if (Lang.en) guide.labelEn else guide.labelAr
            val isSelected = activeGuide.id == guide.id
            Surface(
                onClick = { if (!disabled) df["billboardSize"] = guide.id },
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
    val isIlluminatedType = billboardType != "banner" && !billboardType.contains("بدون إضاءة") && !billboardType.contains("Banner", ignoreCase = true)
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
                        val arr = runCatching { JSONObject(Backend.get(CreativelyEndpoints.GALLERY)).optJSONArray("designs") ?: JSONArray() }.getOrDefault(JSONArray())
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

    val density = LocalDensity.current
    val activeList = if (galleryTab == "global") globalDesigns else savedDesigns
    // Exact gallery header styling (G9-083): bg-white/80 dark:bg-zinc-950/80 backdrop-blur-xl (24dp) border-zinc-200 dark:border-zinc-800/80 shadow-xs
    val headerBg = if (dark) CreativeTw.Zinc950.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.80f)
    val headerBorder = if (dark) CreativeTw.Zinc800.copy(alpha = 0.80f) else CreativeTw.Zinc200
    val headerFrostSheen = remember(dark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.04f else 0.35f),
                Color.Transparent,
            )
        )
    }
    val headerBlurPx = with(density) { 24.dp.toPx() } // Tailwind backdrop-blur-xl = 24px
    val headerBlurEffect = if (android.os.Build.VERSION.SDK_INT >= 31) {
        remember(headerBlurPx) {
            android.graphics.RenderEffect
                .createBlurEffect(headerBlurPx, headerBlurPx, android.graphics.Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    } else null
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }.coerceAtLeast(64.dp)

    val pillBg = if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc100
    val pillBorder = if (dark) CreativeTw.Zinc700 else CreativeTw.Zinc200
    val pillText = if (dark) CreativeTw.Zinc200 else CreativeTw.Zinc800
    val titleColor = if (dark) Color.White else CreativeTw.Zinc950
    val tabTrackBg = if (dark) CreativeTw.Zinc900.copy(alpha = 0.90f) else CreativeTw.Zinc100
    val tabTrackBorder = if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc200

    val segmentedTabs: @Composable () -> Unit = {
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
                                if (dark) Color.White else CreativeTw.Zinc950
                            } else {
                                Color.Transparent
                            },
                            shadowElevation = if (active) 2.dp else 0.dp,
                        ) {
                            Text(
                                label,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                                color = if (active) {
                                    if (dark) CreativeTw.Zinc950 else Color.White
                                } else {
                                    if (dark) CreativeTw.Zinc300 else CreativeTw.Zinc700
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        CreativelyAmbientBackdrop(gallery = true)

        // Full-bleed gallery body scrolling underneath the sticky backdrop-blur-xl header
        when {
            isGalleryLoading && galleryTab == "global" -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(top = headerHeightDp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    segmentedTabs()
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 80.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        NajeGallerySpinner(
                            color = if (dark) CreativeTw.Zinc100 else CreativeTw.Zinc900,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            WebData.t(ctx, "common.loading", if (Lang.en) "Loading..." else "جاري التحميل"),
                            color = if (dark) CreativeTw.Zinc300 else CreativeTw.Zinc700,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            activeList.isEmpty() -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(top = headerHeightDp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    segmentedTabs()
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
                            color = if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc100,
                            border = BorderStroke(1.dp, if (dark) CreativeTw.Zinc700 else CreativeTw.Zinc200),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Dashboard,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = if (dark) CreativeTw.Zinc400 else CreativeTw.Zinc500,
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            WebData.t(ctx, "creative.m081", if (Lang.en) "No designs yet" else "لا توجد تصاميم"),
                            color = if (dark) CreativeTw.Zinc100 else CreativeTw.Zinc900,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            WebData.t(ctx, "creative.m080", if (Lang.en) "Create your first design to see it here." else "صمّم أول عمل إبداعي إلك حتى يظهر هون."),
                            color = if (dark) CreativeTw.Zinc400 else CreativeTw.Zinc600,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            else -> {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val cols = when {
                        maxWidth >= 900.dp -> 4
                        maxWidth >= 600.dp -> 3
                        maxWidth >= 340.dp -> 2
                        else -> 1
                    }
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(cols),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = headerHeightDp + 4.dp,
                            bottom = 36.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(
                            key = "gallery_tabs_header",
                            span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
                        ) {
                            segmentedTabs()
                        }
                        items(activeList.size, key = { i -> creativelyGalleryItemKey(activeList[i].optString("id"), i, galleryTab) }) { i ->
                            CreativelyGalleryCard(design = activeList[i])
                        }
                    }
                }
            }
        }

        // Sticky frosted gallery header: exact bg-white/80 dark:bg-zinc-950/80 backdrop-blur-xl border-b border-zinc-200 dark:border-zinc-800/80 shadow-xs (G9-083)
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .zIndex(2f),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerHeightPx = it.height }
                    .clipToBounds(),
            ) {
                // Backdrop blur layer (24dp RenderEffect on API 31+)
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            if (headerBlurEffect != null) {
                                renderEffect = headerBlurEffect
                            }
                        }
                ) {
                    CreativelyAmbientBackdrop(gallery = true)
                }
                // Exact /80 translucent surface tint + subtle frosted sheen
                Box(
                    Modifier
                        .matchParentSize()
                        .background(headerBg)
                        .background(headerFrostSheen)
                )
                // Unblurred header foreground content (px-6 py-4)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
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
                                color = if (dark) CreativeTw.Zinc300 else CreativeTw.Zinc700,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                // Hairline border-b: border-zinc-200 dark:border-zinc-800/80
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(headerBorder)
                )
            }
            // Subtle shadow-xs drop shadow beneath the sticky frosted header
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = if (dark) 0.22f else 0.05f),
                                Color.Transparent,
                            )
                        )
                    )
            )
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
            .creativeFadeInUp(key = design.optString("id").ifBlank { url })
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
@Composable private fun Modifier.gOption(on: Boolean, radius: androidx.compose.ui.unit.Dp): Modifier {
    val dark = IsDark
    return if (on) {
        this.najeGlass(radius, 6.dp).border(1.5.dp, if (dark) Color.White else CreativeTw.Zinc950, RoundedCornerShape(radius))
    } else {
        this.najeGlass(radius, 3.dp).border(1.dp, if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc200, RoundedCornerShape(radius))
    }
}
/** DETAILS #190 — selected = edge plus check, not colour alone. */
@Composable private fun CChip(on: Boolean, l: String, click: () -> Unit) {
    val dark = IsDark
    val activeBg = if (dark) Color.White else CreativeTw.Zinc950
    val activeFg = if (dark) CreativeTw.Zinc950 else Color.White
    Surface(
        onClick = click,
        shape = RoundedCornerShape(10.dp),
        color = if (on) activeBg else (if (dark) Color(0xCC27272A) else CreativeTw.Zinc100),
        border = BorderStroke(
            if (on) 1.5.dp else 1.dp,
            if (on) activeBg else (if (dark) CreativeTw.Zinc700 else CreativeTw.Zinc200),
        ),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                l,
                fontSize = 11.sp,
                color = if (on) activeFg else (if (dark) CreativeTw.Zinc200 else CreativeTw.Zinc700),
                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
            )
            if (on) { Spacer(Modifier.width(4.dp)); DrawnCheck(true, activeFg, 12.dp) }
        }
    }
}


/** §H1 stub: a sketch sheet. Full pen/shapes/eraser rail ships next; this opens the surface so Creatively can grow into it. */
/** §H1 doodle rail: pen colours, thickness, undo, clear; paths drawn on canvas. */
@Composable fun DoodlePad(onDone: (text: String, imageDataUrl: String?) -> Unit) {
    val strokes = remember { mutableStateListOf<DoodleStroke>() }
    val curPoints = remember { mutableStateListOf<Offset>() }
    var curStyle by remember { mutableStateOf<DoodleStroke?>(null) }
    val inkC = Ink; val fieldC = Field; val paperC = Paper; val mutedC = Muted
    var color by remember { mutableStateOf(inkC) }
    var thick by remember { mutableStateOf(4f) }
    var erase by remember { mutableStateOf(false) }
    var canvasW by remember { mutableIntStateOf(0) }
    var canvasH by remember { mutableIntStateOf(0) }
    val palette = listOf(inkC, Color(0xFFE11D48), Color(0xFF2563EB), Color(0xFF059669), Color(0xFFF59E0B), Color(0xFFFFFFFF))
    fun strokeStyle(): DoodleStroke {
        val c = if (erase) fieldC else color
        return DoodleStroke(emptyList(), c.toArgb(), if (erase) thick * 3f else thick)
    }
    fun drawStroke(scope: androidx.compose.ui.graphics.drawscope.DrawScope, s: DoodleStroke) {
        if (s.points.isEmpty()) return
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(s.points[0].x, s.points[0].y)
            for (i in 1 until s.points.size) lineTo(s.points[i].x, s.points[i].y)
        }
        val c = Color(s.colorArgb)
        with(scope) {
            drawPath(path, c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = s.widthPx, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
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
            IconButton({ strokes.clear(); curPoints.clear(); curStyle = null }, enabled = strokes.isNotEmpty() || curPoints.isNotEmpty()) { Icon(Icons.Outlined.Delete, null, tint = mutedC) }
        }
        Box(Modifier.fillMaxWidth().padding(top = 12.dp).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(fieldC)
            .onSizeChanged { canvasW = it.width; canvasH = it.height }
            .pointerInput(color, thick, erase, fieldC) {
                detectDragGestures(
                    onDragStart = { off ->
                        curPoints.clear()
                        curPoints.add(off)
                        curStyle = strokeStyle()
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        curPoints.add(change.position)
                    },
                    onDragEnd = {
                        curStyle?.let { st -> if (curPoints.isNotEmpty()) strokes.add(st.copy(points = curPoints.toList())) }
                        curPoints.clear(); curStyle = null
                    },
                    onDragCancel = { curPoints.clear(); curStyle = null })
            }) {
            if (curPoints.isNotEmpty()) {
                // Force recomposition while drawing: snapshot read of the in-progress points.
                @Suppress("UNUSED_EXPRESSION") curPoints.size
            }
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                strokes.forEach { s -> drawStroke(this, s) }
                curStyle?.let { st -> if (curPoints.isNotEmpty()) drawStroke(this, st.copy(points = curPoints.toList())) }
            }
            if (strokes.isEmpty() && curPoints.isEmpty()) Text(if (Lang.en) "Draw here" else "ارسم هنا", Modifier.align(Alignment.Center), color = Muted)
        }
        Button({
            val text = if (Lang.en) "Animate my doodle" else "حرّك رسمتي"
            val dataUrl = runCatching {
                doodleStrokesToPngBytes(strokes.toList(), canvasW, canvasH, fieldC.toArgb())
                    ?.let { "data:image/png;base64," + android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) }
            }.getOrNull()
            onDone(text, dataUrl)
        }, Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) {
            Text(if (Lang.en) "Animate" else "حرّك") }
    }
}

// ---- Admin Panel & Secret 7-Click Monitoring Console (G9-035, G9-052, G9-036, G9-050) ----


private fun adminFeatureLabel(ctx: Context, key: String): String = when {
    key.startsWith("points:") -> {
        val n = key.removePrefix("points:")
        if (Lang.en) "$n points" else "$n نقطة"
    }
    key == "all" -> WebData.t(ctx, "common.all", if (Lang.en) "All" else "الكل")
    key == "all_except_pro" -> WebData.t(ctx, "creative.m078", if (Lang.en) "All except Creative AI Pro" else "الكل ماعدا creative ai pro")
    key == "creative_ai" -> "Creative Ai"
    key == "creative_ai_pro" -> "Creative Ai Pro"
    key == "brand_kit" -> WebData.t(ctx, "creative.m077", if (Lang.en) "Integrated Brand Kit Generator" else "مولد حزمة الهوية البصرية المتكاملة")
    key == "logo_identity" -> WebData.t(ctx, "creative.m076", if (Lang.en) "Create Logo or Visual Identity" else "انشئ شعارك او هويتك البصرية")
    else -> key
}

/** Human, scrubbed admin-action error: server messages go through [humanError]; local/internal failures show the fallback. */
private fun adminActionError(e: Throwable, fallbackEn: String, fallbackAr: String): String =
    if (e is ApiError) humanError(e, fallbackAr = fallbackAr, fallbackEn = fallbackEn)
    else if (Lang.en) fallbackEn else fallbackAr

/** Complete Admin Panel matching CreativelyAI.tsx lines 1574-1930 (G9-035, G9-052, G9-036, G9-050). */
@Composable
private fun CreativelyAdminScreen(
    preview: Boolean,
    isModelsSoon: Boolean,
    onToggleModelsSoon: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = IsDark
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    var isAdminLoggedIn by remember { mutableStateOf(preview) }
    var adminError by remember { mutableStateOf<String?>(null) }
    var isLoadingAdmin by remember { mutableStateOf(!preview) }
    var adminTab by remember { mutableStateOf("users") } // "users" | "costs"
    var codesError by remember { mutableStateOf<String?>(null) }
    var codesLoading by remember { mutableStateOf(false) }

    var adminCodes by remember {
        mutableStateOf(
            if (preview) listOf(
                AdminCodeItem("NAJE-8841-PRO", "أحمد عبد الله", 50, 18, "all"),
                AdminCodeItem("NAJE-2093-KIT", "سارة محمود", 25, 10, "brand_kit"),
            ) else emptyList()
        )
    }

    /** Admin access is decided by the server (requireAdmin): a 401/403 here keeps the panel locked.
     *  Also the single refresh path for the codes list; [codesLoading] drops overlapping requests. */
    fun loadAdminCodes() {
        if (preview) {
            isAdminLoggedIn = true
            isLoadingAdmin = false
            return
        }
        if (codesLoading) return
        codesLoading = true
        isLoadingAdmin = true
        adminError = null
        codesError = null
        scope.launch {
            try {
                adminCodes = CreativeAdminApi.listCodes()
                isAdminLoggedIn = true
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                val code = (e as? ApiError)?.code
                if (code == 401 || code == 403) {
                    isAdminLoggedIn = false
                    adminCodes = emptyList()
                    adminError = if (Lang.en) "This panel is for admins only." else "هاد اللوح للأدمن فقط."
                } else if (isAdminLoggedIn) {
                    // Already verified by the server: keep the panel, show why the refresh failed.
                    codesError = adminActionError(e, "Couldn't load admin codes.", "ما قدرنا نحمّل أكواد الأدمن.")
                } else {
                    adminError = adminActionError(e, "Couldn't load admin codes.", "ما قدرنا نحمّل أكواد الأدمن.")
                }
            } finally {
                codesLoading = false
                isLoadingAdmin = false
            }
        }
    }

    LaunchedEffect(preview) { loadAdminCodes() }
    var newCodeName by remember { mutableStateOf("") }
    var newCodeLimit by remember { mutableStateOf("10") }
    var newCodeFeatures by remember { mutableStateOf("all") }
    var showFeaturesMenu by remember { mutableStateOf(false) }
    var codeToDelete by remember { mutableStateOf<String?>(null) }

    val bgCol = if (dark) CreativeTw.StudioBgDark else CreativeTw.StudioBgLight
    val fgInk = if (dark) Color.White else CreativeTw.Zinc950
    val cardBorder = if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc200
    val totalUsage = adminCodes.sumOf { it.usage }
    val estimatedCost = String.format(Locale.US, "%.2f", totalUsage * 0.03)

    val featureOptions = listOf(
        "all",
        "all_except_pro",
        "creative_ai",
        "creative_ai_pro",
        "brand_kit",
        "logo_identity",
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(bgCol)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header Row: Back pill + Admin Panel title
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc100,
                border = BorderStroke(1.dp, if (dark) CreativeTw.Zinc700 else CreativeTw.Zinc200),
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Outlined.ChevronLeft,
                        contentDescription = null,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = if (isRtl) 180f else 0f },
                        tint = if (dark) CreativeTw.Zinc100 else CreativeTw.Zinc900,
                    )
                    Text(
                        WebData.t(ctx, "creative.backHome", if (Lang.en) "Back to home" else "رجوع للرئيسية"),
                        color = if (dark) CreativeTw.Zinc100 else CreativeTw.Zinc900,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                WebData.t(ctx, "creative.adminPanel", if (Lang.en) "Admin & monitoring panel" else "لوحة الإدارة والمراقبة"),
                color = fgInk,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!isAdminLoggedIn) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 448.dp)
                    .padding(top = 24.dp)
                    .creativeFadeInUp(key = "admin-login"),
                shape = RoundedCornerShape(24.dp),
                color = if (dark) Color(0xE618181B) else Color.White,
                border = BorderStroke(1.dp, cardBorder),
                shadowElevation = if (dark) 0.dp else 8.dp,
            ) {
                Column(
                    Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = if (dark) CreativeTw.Zinc100 else CreativeTw.Zinc900,
                    )
                    Text(
                        WebData.t(ctx, "creative.adminLoginTitle", if (Lang.en) "Sign in to the control panel" else "تسجيل الدخول للوحة التحكم"),
                        color = fgInk,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        WebData.t(ctx, "creative.adminRoleNote", if (Lang.en) "Admin access is checked on the server." else "صلاحية الأدمن بتتأكد من الخادم."),
                        color = CreativeTw.Slate400,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    if (isLoadingAdmin) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp, color = fgInk)
                    }
                    adminError?.let { e ->
                        Text(e, color = CreativeTw.Red500, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    Button(
                        onClick = { if (!isLoadingAdmin) loadAdminCodes() },
                        enabled = !isLoadingAdmin,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dark) Color.White else CreativeTw.Zinc950,
                            contentColor = if (dark) CreativeTw.Zinc950 else Color.White,
                        ),
                    ) {
                        Text(
                            WebData.t(ctx, "common.refresh", if (Lang.en) "Retry" else "إعادة المحاولة"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        } else {
            // Models Coming Soon flag toggle wired in admin (G9-036 / G9-050)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (dark) Color(0xFF0F172A) else Color.White,
                border = BorderStroke(1.dp, if (isModelsSoon) Color(0x66F59E0B) else cardBorder),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), tint = CreativeTw.Amber400)
                        Column {
                            Text(
                                if (Lang.en) "Models coming soon" else "النماذج قريباً",
                                color = fgInk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (Lang.en) "Toggle the \"Models coming soon\" banner in Studio" else "إظهار شريط «النماذج قريباً» في شاشة الاستوديو",
                                color = CreativeTw.Slate400,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Switch(
                        checked = isModelsSoon,
                        onCheckedChange = onToggleModelsSoon,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CreativeTw.Zinc950,
                            checkedTrackColor = CreativeTw.Amber400,
                        ),
                    )
                }
            }

            // Admin Tab Bar: Subscribers & Codes (rose) | Site Costs (amber)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (dark) Color.White.copy(alpha = 0.05f) else CreativeTw.Zinc100,
                border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = 0.10f) else CreativeTw.Zinc200),
            ) {
                Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val usersOn = adminTab == "users"
                    Surface(
                        onClick = { adminTab = "users" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = if (usersOn) Color(0x33F43F5E) else Color.Transparent,
                    ) {
                        Text(
                            WebData.t(ctx, "creative.subscribersCodes", if (Lang.en) "Subscribers & codes" else "المشتركين والأكواد"),
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                            color = if (usersOn) CreativeTw.Rose400 else CreativeTw.Slate400,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                    val costsOn = adminTab == "costs"
                    Surface(
                        onClick = { adminTab = "costs" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = if (costsOn) Color(0x33F59E0B) else Color.Transparent,
                    ) {
                        Text(
                            WebData.t(ctx, "creative.siteCosts", if (Lang.en) "Site cost calculator (USD)" else "حساب تكاليف الموقع (دولار)"),
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                            color = if (costsOn) CreativeTw.Amber400 else CreativeTw.Slate400,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (adminTab == "users") {
                // Gradient Indigo Create Code Card (exact from-indigo-900/20 to-slate-900/40 + border-indigo-500/30 + 300ms animate-fade-in-up)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .creativeFadeInUp(key = "admin-users")
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    CreativeTw.Indigo900.copy(alpha = if (dark) 0.45f else 0.90f),
                                    CreativeTw.Slate900.copy(alpha = if (dark) 0.85f else 0.96f),
                                )
                            )
                        )
                        .border(1.dp, CreativeTw.Indigo500.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(CreativeTw.Indigo500.copy(alpha = 0.16f), Color.Transparent),
                                    center = Offset(size.width, 0f),
                                    radius = size.maxDimension * 0.55f,
                                ),
                                radius = size.maxDimension * 0.55f,
                                center = Offset(size.width, 0f),
                            )
                        }
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CreativeTw.Indigo500.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.VpnKey, null, Modifier.size(22.dp), tint = CreativeTw.Indigo400)
                            }
                            Text(
                                WebData.t(ctx, "creative.adminAddCodeTitle", if (Lang.en) "Add New Code" else "إضافة كود جديد"),
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        // Name input
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                WebData.t(ctx, "creative.adminNamePlaceholder", if (Lang.en) "Subscriber Name" else "اسم المشترك"),
                                color = CreativeTw.Slate400,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            OutlinedTextField(
                                value = newCodeName,
                                onValueChange = { newCodeName = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text(WebData.t(ctx, "creative.nameExample", if (Lang.en) "e.g. Ahmad Abdullah" else "مثال: أحمد عبد الله"), color = CreativeTw.Slate500, fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color.Black.copy(alpha = 0.50f),
                                    unfocusedContainerColor = Color.Black.copy(alpha = 0.50f),
                                    focusedBorderColor = CreativeTw.Indigo500,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                                    cursorColor = CreativeTw.Indigo400,
                                ),
                            )
                        }

                        // Limit numeric input
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                WebData.t(ctx, "creative.adminLimitPlaceholder", if (Lang.en) "Image Count" else "عدد الصور"),
                                color = CreativeTw.Slate400,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            OutlinedTextField(
                                value = newCodeLimit,
                                onValueChange = { raw -> newCodeLimit = raw.filter { it.isDigit() } },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text(WebData.t(ctx, "creative.countExample", if (Lang.en) "e.g. 50" else "مثال: 50"), color = CreativeTw.Slate500, fontSize = 13.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color.Black.copy(alpha = 0.50f),
                                    unfocusedContainerColor = Color.Black.copy(alpha = 0.50f),
                                    focusedBorderColor = CreativeTw.Indigo500,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                                    cursorColor = CreativeTw.Indigo400,
                                ),
                            )
                        }

                        // Features exist only on the preview mock. Live redeem codes store points/maxUsage, not feature flags.
                        if (preview) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                WebData.t(ctx, "creative.m079", if (Lang.en) "Permissions & Features" else "الصلاحيات وتخصيص الكود"),
                                color = CreativeTw.Slate400,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Box(Modifier.fillMaxWidth()) {
                                Surface(
                                    onClick = { showFeaturesMenu = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.50f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            adminFeatureLabel(ctx, newCodeFeatures),
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp), tint = CreativeTw.Slate400)
                                    }
                                }
                                DropdownMenu(
                                    expanded = showFeaturesMenu,
                                    onDismissRequest = { showFeaturesMenu = false },
                                    containerColor = CreativeTw.Slate900,
                                ) {
                                    featureOptions.forEach { optKey ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    adminFeatureLabel(ctx, optKey),
                                                    color = if (newCodeFeatures == optKey) CreativeTw.Indigo400 else Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (newCodeFeatures == optKey) FontWeight.Bold else FontWeight.Normal,
                                                )
                                            },
                                            trailingIcon = {
                                                if (newCodeFeatures == optKey) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = CreativeTw.Indigo400)
                                            },
                                            onClick = {
                                                newCodeFeatures = optKey
                                                showFeaturesMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        // Indigo-600 Create Code Button (server is the source of truth; only the preview mock creates codes locally)
                        Button(
                            onClick = {
                                val nm = newCodeName.trim()
                                if (nm.isEmpty() || isLoadingAdmin) return@Button
                                val lim = (newCodeLimit.toIntOrNull() ?: 10).coerceAtLeast(1)
                                if (preview) {
                                    val created = AdminCodeItem("PREVIEW-$lim-${nm.hashCode().and(0xffff)}", nm, lim, 0, newCodeFeatures)
                                    adminCodes = listOf(created) + adminCodes
                                    newCodeName = ""
                                    newCodeLimit = "10"
                                    return@Button
                                }
                                isLoadingAdmin = true
                                adminError = null
                                codesError = null
                                scope.launch {
                                    try {
                                        val created = CreativeAdminApi.createCode(nm, lim)
                                        adminCodes = listOf(created) + adminCodes.filter { it.code != created.code }
                                        newCodeName = ""
                                        newCodeLimit = "10"
                                    } catch (ce: kotlinx.coroutines.CancellationException) {
                                        throw ce
                                    } catch (e: Exception) {
                                        codesError = adminActionError(e, "Couldn't create the code.", "ما قدرنا ننشئ الكود.")
                                    } finally {
                                        isLoadingAdmin = false
                                    }
                                }
                            },
                            enabled = !isLoadingAdmin && newCodeName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CreativeTw.Indigo600,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                WebData.t(ctx, "creative.adminAddCodeBtn", if (Lang.en) "Create Code" else "إنشاء كود"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }

                // Subscriber Cards Header + Refresh button
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (dark) Color.White.copy(alpha = 0.05f) else Color.White,
                    border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = 0.10f) else CreativeTw.Zinc200),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            WebData.t(ctx, "creative.adminCodesHeader", if (Lang.en) "Subscriber Cards" else "بطاقات المشتركين"),
                            color = fgInk,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            onClick = { if (!preview) loadAdminCodes() },
                            shape = RoundedCornerShape(12.dp),
                            color = CreativeTw.Rose500.copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, CreativeTw.Rose500.copy(alpha = 0.50f)),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp), tint = CreativeTw.Rose300)
                                Text(
                                    WebData.t(ctx, "common.refresh", if (Lang.en) "Refresh" else "تحديث"),
                                    color = if (dark) CreativeTw.Rose300 else CreativeTw.Rose600,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                codesError?.let { e ->
                    Text(
                        e,
                        modifier = Modifier.fillMaxWidth(),
                        color = CreativeTw.Rose400,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }

                // Codes List or Empty State
                adminError?.takeIf { isAdminLoggedIn }?.let { e ->
                    Text(e, color = CreativeTw.Red500, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
                }
                if (adminCodes.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = if (dark) Color.White.copy(alpha = 0.05f) else Color.White,
                        border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = 0.10f) else CreativeTw.Zinc200),
                    ) {
                        Text(
                            WebData.t(ctx, "creative.adminNoCodes", if (Lang.en) "No codes available currently." else "لا يوجد أكواد حالياً."),
                            modifier = Modifier.padding(32.dp),
                            color = CreativeTw.Slate400,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        adminCodes.forEach { codeObj ->
                            val pct = (codeObj.usage.toFloat() / codeObj.limit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (dark) Color.White.copy(alpha = 0.05f) else Color.White,
                                border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = 0.10f) else CreativeTw.Zinc200),
                            ) {
                                Column {
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(codeObj.name, color = CreativeTw.Rose400, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (dark) Color.Black.copy(alpha = 0.40f) else CreativeTw.Zinc100,
                                                ) {
                                                    Text(
                                                        codeObj.code,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                        color = if (dark) CreativeTw.Slate400 else CreativeTw.Zinc700,
                                                        fontSize = 12.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                    )
                                                }
                                            }
                                            if (codeToDelete == codeObj.code) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        onClick = { codeToDelete = null },
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = CreativeTw.Zinc500.copy(alpha = 0.22f),
                                                    ) {
                                                        Text(
                                                            WebData.t(ctx, "common.cancel", if (Lang.en) "Cancel" else "إلغاء"),
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            color = if (dark) CreativeTw.Zinc300 else CreativeTw.Zinc700,
                                                            fontSize = 12.sp,
                                                        )
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            val prev = adminCodes
                                                            adminCodes = prev.filterNot { it.code == codeObj.code }
                                                            codeToDelete = null
                                                            codesError = null
                                                            if (preview) return@Surface
                                                            isLoadingAdmin = true
                                                            scope.launch {
                                                                try {
                                                                    CreativeAdminApi.deleteCode(codeObj.code)
                                                                } catch (ce: kotlinx.coroutines.CancellationException) {
                                                                    throw ce
                                                                } catch (e: Exception) {
                                                                    adminCodes = prev
                                                                    codesError = adminActionError(e, "Couldn't delete the code.", "ما قدرنا نحذف الكود.")
                                                                } finally {
                                                                    isLoadingAdmin = false
                                                                }
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = CreativeTw.Red500.copy(alpha = 0.22f),
                                                    ) {
                                                        Text(
                                                            WebData.t(ctx, "creative.confirmDelete", if (Lang.en) "Confirm delete" else "تأكيد الحذف"),
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            color = CreativeTw.Red400,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                }
                                            } else {
                                                IconButton(onClick = { codeToDelete = codeObj.code }) {
                                                    Icon(Icons.Outlined.Close, null, Modifier.size(18.dp), tint = CreativeTw.Red400)
                                                }
                                            }
                                        }

                                        // Usage pill + progress bar + feature badge
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (dark) Color.White.copy(alpha = 0.10f) else CreativeTw.Zinc100,
                                            ) {
                                                Text(
                                                    WebData.t(ctx, "creative.adminUsage", if (Lang.en) "Usage: ${codeObj.usage} / ${codeObj.limit}" else "الاستخدام: ${codeObj.usage} / ${codeObj.limit}")
                                                        .replace("{{u}}", "${codeObj.usage}")
                                                        .replace("{{l}}", "${codeObj.limit}"),
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                                    color = fgInk,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            if (codeObj.features != "all") {
                                                Text(
                                                    adminFeatureLabel(ctx, codeObj.features),
                                                    color = CreativeTw.Fuchsia400,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = { pct },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(CircleShape),
                                            color = if (pct >= 0.9f) CreativeTw.Rose500 else CreativeTw.Emerald500,
                                            trackColor = if (dark) Color.White.copy(alpha = 0.08f) else CreativeTw.Zinc200,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Costs & Pricing Tab (exact CreativelyAI.tsx lines 1810-1923, G9-035 & G9-052 + 300ms animate-fade-in-up)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .creativeFadeInUp(key = "admin-costs"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (dark) CreativeTw.Zinc900 else Color.White,
                    border = BorderStroke(1.dp, cardBorder),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(28.dp), tint = CreativeTw.Amber500)
                            Text(
                                WebData.t(ctx, "creative.pricingTitle", if (Lang.en) "Detailed site pricing and cost calculator (USD)" else "تسعير وحساب تكاليف الموقع التفصيلية (بالدولار $)"),
                                color = fgInk,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        data class PricingRowSpec(val label: String, val value: String, val valueColor: Color)
                        data class PricingSectionSpec(val icon: ImageVector, val iconTint: Color, val title: String, val desc: String, val rows: List<PricingRowSpec>)

                        val amberPrice = if (dark) CreativeTw.Amber400 else CreativeTw.Amber600
                        val perDesignOf: (String) -> String = { p ->
                            WebData.t(ctx, "creative.perDesign", if (Lang.en) "~$$p / design" else "~$p$ / تصميم").replace("{{price}}", p)
                        }
                        val sections = listOf(
                            PricingSectionSpec(
                                icon = Icons.Outlined.Image,
                                iconTint = if (dark) CreativeTw.Purple400 else CreativeTw.Purple600,
                                title = WebData.t(ctx, "creative.logoSection", if (Lang.en) "Logo section" else "قسم الشعارات (Logo)"),
                                desc = WebData.t(ctx, "creative.logoSectionDesc", if (Lang.en) "Professional high-resolution logo production" else "إنتاج الشعار بجودة احترافية عالية الدقة"),
                                rows = listOf(
                                    PricingRowSpec(WebData.t(ctx, "creative.quality1k", if (Lang.en) "1K quality (default)" else "جودة 1K (الافتراضية)"), perDesignOf("0.03"), amberPrice),
                                    PricingRowSpec(WebData.t(ctx, "creative.quality2k", if (Lang.en) "2K quality" else "جودة 2K"), perDesignOf("0.07"), amberPrice),
                                    PricingRowSpec(WebData.t(ctx, "creative.quality4k", if (Lang.en) "4K quality" else "جودة 4K"), perDesignOf("0.12"), amberPrice),
                                ),
                            ),
                            PricingSectionSpec(
                                icon = Icons.Outlined.CropFree,
                                iconTint = if (dark) CreativeTw.Indigo400 else CreativeTw.Indigo600,
                                title = WebData.t(ctx, "creative.identitySection", if (Lang.en) "Visual identity section" else "قسم الهوية البصرية (Identity)"),
                                desc = WebData.t(ctx, "creative.identitySectionDesc", if (Lang.en) "Full identity designs at ultra clarity" else "استخراج تصاميم الهوية الكاملة بنقاء فائق"),
                                rows = listOf(
                                    PricingRowSpec(WebData.t(ctx, "creative.quality1kPlain", if (Lang.en) "1K quality" else "جودة 1K"), perDesignOf("0.03"), amberPrice),
                                    PricingRowSpec(WebData.t(ctx, "creative.quality2k", if (Lang.en) "2K quality" else "جودة 2K"), perDesignOf("0.07"), amberPrice),
                                    PricingRowSpec(WebData.t(ctx, "creative.quality4k", if (Lang.en) "4K quality" else "جودة 4K"), perDesignOf("0.12"), amberPrice),
                                ),
                            ),
                            PricingSectionSpec(
                                icon = Icons.Outlined.Movie,
                                iconTint = if (dark) CreativeTw.Pink400 else CreativeTw.Pink600,
                                title = WebData.t(ctx, "creative.videoSection", if (Lang.en) "Video ad section" else "قسم إعلانات الفيديو (Video Ad)"),
                                desc = WebData.t(ctx, "creative.videoSectionDesc", if (Lang.en) "Cinematic promo videos with realistic motion" else "إنشاء فيديوهات إعلانية سينمائية بحركات واقعية"),
                                rows = listOf(
                                    PricingRowSpec(
                                        WebData.t(ctx, "creative.videoAdLine", if (Lang.en) "Video ad (16:9 or 9:16)" else "إعلان فيديو (16:9 أو 9:16)"),
                                        WebData.t(ctx, "creative.videoPriceLine", if (Lang.en) "~$0.57 for 5s | ~$0.95 for 8s" else "~0.57$ لـ5ث | ~0.95$ لـ8ث"),
                                        if (dark) CreativeTw.Rose400 else CreativeTw.Rose600,
                                    ),
                                    PricingRowSpec(
                                        WebData.t(ctx, "creative.creditsCost", if (Lang.en) "Cost in credits" else "التكلفة بالاعتمادات (Credits)"),
                                        WebData.t(ctx, "creative.creditsValue", if (Lang.en) "3 or 5 credits" else "3 أو 5 اعتمادات"),
                                        if (dark) CreativeTw.Zinc200 else CreativeTw.Zinc800,
                                    ),
                                ),
                            ),
                            PricingSectionSpec(
                                icon = Icons.Outlined.Lightbulb,
                                iconTint = if (dark) CreativeTw.Amber400 else CreativeTw.Amber600,
                                title = WebData.t(ctx, "creative.brainstormEngine", if (Lang.en) "Brainstorm and ideas engine" else "محرك العصف الذهني والأفكار"),
                                desc = WebData.t(ctx, "creative.brainstormDesc", if (Lang.en) "Deep analysis and smart research before every design" else "استخدام التحليل العميق والبحث الذكي لكل عملية قبل التصميم"),
                                rows = listOf(
                                    PricingRowSpec(
                                        WebData.t(ctx, "creative.prepIdeas", if (Lang.en) "Idea prep + review" else "تجهيز الأفكار + الفحص"),
                                        WebData.t(ctx, "creative.perOp", if (Lang.en) "~$0.005 / operation" else "~0.005$ / عملية"),
                                        if (dark) CreativeTw.Emerald400 else CreativeTw.Emerald600,
                                    ),
                                ),
                            ),
                        )

                        // Responsive 4-column / 2-column / 1-column pricing grid
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val cols = when {
                                maxWidth >= 840.dp -> 4
                                maxWidth >= 520.dp -> 2
                                else -> 1
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                sections.chunked(cols).forEach { chunk ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        chunk.forEach { sec ->
                                            Surface(
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (dark) CreativeTw.Zinc950 else CreativeTw.Zinc50,
                                                border = BorderStroke(1.dp, cardBorder),
                                            ) {
                                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Icon(sec.icon, null, Modifier.size(22.dp), tint = sec.iconTint)
                                                        Text(sec.title, color = if (dark) CreativeTw.Zinc100 else CreativeTw.Zinc900, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    Text(sec.desc, color = if (dark) CreativeTw.Zinc400 else CreativeTw.Zinc600, fontSize = 12.sp, lineHeight = 17.sp)
                                                    sec.rows.forEachIndexed { idx, rowSpec ->
                                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Row(
                                                                Modifier.fillMaxWidth(),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                            ) {
                                                                Text(rowSpec.label, color = if (dark) CreativeTw.Zinc300 else CreativeTw.Zinc700, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                                                Spacer(Modifier.width(8.dp))
                                                                Text(rowSpec.value, color = rowSpec.valueColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                            if (idx < sec.rows.lastIndex) {
                                                                HorizontalDivider(color = if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc200)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        repeat(cols - chunk.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }

                        // Amber Gradient Total Cost Estimate Box (exact CreativelyAI.tsx lines 1900-1920)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            CreativeTw.Amber500.copy(alpha = if (dark) 0.15f else 0.10f),
                                            Color(0xFFF97316).copy(alpha = if (dark) 0.10f else 0.05f),
                                        )
                                    )
                                )
                                .border(1.dp, CreativeTw.Amber500.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                                .padding(20.dp)
                        ) {
                            Column(
                                Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    WebData.t(ctx, "creative.totalEstimate", if (Lang.en) "Estimated total consumption (all subscribers)" else "إجمالي الاستهلاك التقديري (لكل المشتركين)"),
                                    color = if (dark) CreativeTw.Amber300 else CreativeTw.Amber800,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    WebData.t(ctx, "creative.totalEstimateDesc", if (Lang.en) "Based on total credits (usage) recorded for codes" else "بناءً على مجموع الاعتمادات (الاستخدام) المسجلة للأكواد"),
                                    color = if (dark) CreativeTw.Slate300 else CreativeTw.Zinc700,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (dark) CreativeTw.Zinc950 else Color.White,
                                        border = BorderStroke(1.dp, cardBorder),
                                    ) {
                                        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                WebData.t(ctx, "creative.totalUsage", if (Lang.en) "Total usage" else "إجمالي الاستخدام"),
                                                color = if (dark) CreativeTw.Slate400 else CreativeTw.Zinc500,
                                                fontSize = 11.sp,
                                            )
                                            Text(
                                                "$totalUsage ${WebData.t(ctx, "creative.times", if (Lang.en) "times" else "مرة")}",
                                                color = fgInk,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Outlined.ChevronLeft,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp)
                                            .size(26.dp)
                                            .graphicsLayer { rotationZ = if (isRtl) 0f else 180f },
                                        tint = CreativeTw.Amber500.copy(alpha = 0.70f),
                                    )
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (dark) Color(0x66451A03) else CreativeTw.Amber50,
                                        border = BorderStroke(1.dp, CreativeTw.Amber500.copy(alpha = 0.30f)),
                                    ) {
                                        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                WebData.t(ctx, "creative.estimatedTotalCost", if (Lang.en) "Estimated total cost" else "التكلفة التقديرية الإجمالية"),
                                                color = if (dark) CreativeTw.Amber300.copy(alpha = 0.85f) else CreativeTw.Amber800,
                                                fontSize = 11.sp,
                                            )
                                            Text(
                                                "$estimatedCost $",
                                                color = if (dark) CreativeTw.Amber400 else CreativeTw.Amber600,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(top = 4.dp),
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
}

/**
 * Creative AI Pro Settings & Mode Details Modal (G9-056, ported from CreativeAiProChat.tsx lines 2208-2396 & 1422-1474):
 * - User profile name edit with forbidden-words + min-length validation & error/success states.
 * - Activation code input (monospace uppercase tracking-widest).
 * - Export & Import JSON backup buttons for Pro chat sessions.
 * - 6-Mode details grid (CREATIVE_PRO_MODES).
 * Note: Balance / remaining designs meter is intentionally omitted per Owner Standing Rule ("Balance appears only in the drawer").
 */
@Composable
internal fun CreativeProSettingsModal(
    onOpenProWithMode: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("creative_ai_pro_v1", Context.MODE_PRIVATE) }

    var userName by remember { mutableStateOf(prefs.getString("creative_pro_user_name", "") ?: "") }
    var userNameError by remember { mutableStateOf<String?>(null) }
    var userNameSuccess by remember { mutableStateOf(false) }
    var activationCode by remember {
        mutableStateOf(sanitizeCreativeActivationCode(prefs.getString(CREATIVE_PRO_ACTIVATION_KEY, "").orEmpty()))
    }
    var codeBusy by remember { mutableStateOf(false) }
    var codeMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var activeModeId by remember { mutableStateOf(prefs.getString("creative_pro_default_mode", "standard") ?: "standard") }

    LaunchedEffect(Unit) {
        val stored = prefs.getString(CREATIVE_PRO_ACTIVATION_KEY, "").orEmpty()
        if (isMagicCreativeActivation(stored)) {
            prefs.edit().remove(CREATIVE_PRO_ACTIVATION_KEY).apply()
        }
    }

    val forbiddenNames = remember {
        listOf("admin", "system", "root", "fake", "test", "مسيء", "كلب", "حمار", "غبي", "fuck", "shit", "bitch")
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = prefs.getString("sessions", "[]") ?: "[]"
                    writeUtf8OrThrow(ctx.contentResolver.openOutputStream(uri), raw)
                }
            }
            android.widget.Toast.makeText(
                ctx,
                if (res.isSuccess) {
                    if (Lang.en) "Backup exported successfully!" else "تم تصدير النسخة الاحتياطية بنجاح!"
                } else {
                    if (Lang.en) "Failed to export JSON" else "فشل تصدير ملف JSON"
                },
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val arr = ctx.contentResolver.openInputStream(uri)?.use { parseCreativeSessionsBackup(readCappedBytes(it)) }
                        ?: throw IllegalStateException("cannot open input stream")
                    prefs.edit().putString("sessions", arr.toString()).apply()
                    arr.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }?.let { firstId ->
                        prefs.edit().putString("current_id", firstId).apply()
                    }
                }
            }
            android.widget.Toast.makeText(
                ctx,
                if (res.isSuccess) {
                    WebData.t(ctx, "creative.m277", if (Lang.en) "Backup imported successfully!" else "تم استيراد المحادثات بنجاح!")
                } else {
                    WebData.t(ctx, "creative.m276", if (Lang.en) "Invalid JSON backup file" else "ملف النسخة الاحتياطية غير صالح")
                },
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.80f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 768.dp)
                    .fillMaxHeight(0.86f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0E0E0E),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                shadowElevation = 24.dp,
            ) {
                Column(Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.40f))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Settings, null, Modifier.size(20.dp), tint = CreativeTw.Amber400)
                            Text(
                                WebData.t(ctx, "creative.m235", if (Lang.en) "Settings & Mode Details" else "الإعدادات وتفاصيل الأوضاع"),
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, null, tint = CreativeTw.Slate400)
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        // 1. User Profile Settings
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(CreativeTw.Blue500.copy(alpha = 0.12f))
                                            .border(1.dp, CreativeTw.Blue500.copy(alpha = 0.30f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Outlined.Person, null, Modifier.size(20.dp), tint = CreativeTw.Blue400)
                                    }
                                    Column {
                                        Text(
                                            WebData.t(ctx, "creative.m234", if (Lang.en) "User Profile" else "الملف الشخصي"),
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            WebData.t(ctx, "creative.m233", if (Lang.en) "Enter your name so the model recognizes you" else "أدخل اسمك ليقوم النموذج بمعرفته"),
                                            color = CreativeTw.Slate400,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                Text(
                                    WebData.t(ctx, "creative.m232", if (Lang.en) "Your Name" else "الاسم الشخصي"),
                                    color = CreativeTw.Slate300,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = userName,
                                        onValueChange = { raw ->
                                            userName = raw
                                            userNameSuccess = false
                                            val lower = raw.lowercase(Locale.US)
                                            userNameError = when {
                                                forbiddenNames.any { lower.contains(it) } ->
                                                    WebData.t(ctx, "creative.m231", if (Lang.en) "Sorry, this name is not allowed (offensive or reserved fake name)." else "عذراً، هذا الاسم غير مسموح به (اسم مسيء أو مستعار).")
                                                raw.isNotEmpty() && raw.length < 2 ->
                                                    WebData.t(ctx, "creative.m230", if (Lang.en) "Name is too short" else "الاسم قصير جداً")
                                                else -> null
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        placeholder = {
                                            Text(
                                                WebData.t(ctx, "creative.m229", if (Lang.en) "Enter your name here..." else "أدخل اسمك هنا..."),
                                                color = CreativeTw.Slate500,
                                                fontSize = 13.sp,
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                                            unfocusedContainerColor = Color.Black.copy(alpha = 0.40f),
                                            focusedBorderColor = if (userNameError != null) CreativeTw.Red500 else CreativeTw.Blue500.copy(alpha = 0.6f),
                                            unfocusedBorderColor = if (userNameError != null) CreativeTw.Red500.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f),
                                            cursorColor = CreativeTw.Blue400,
                                        ),
                                    )
                                    Button(
                                        onClick = {
                                            if (userNameError == null && userName.length >= 2) {
                                                prefs.edit().putString("creative_pro_user_name", userName.trim()).apply()
                                                userNameSuccess = true
                                                scope.launch {
                                                    delay(3000L)
                                                    userNameSuccess = false
                                                }
                                            }
                                        },
                                        enabled = userNameError == null && userName.length >= 2,
                                        modifier = Modifier.height(52.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CreativeTw.Blue600,
                                            contentColor = Color.White,
                                            disabledContainerColor = CreativeTw.Slate600,
                                            disabledContentColor = CreativeTw.Slate300,
                                        ),
                                    ) {
                                        Text(
                                            WebData.t(ctx, "common.save", if (Lang.en) "Save" else "حفظ"),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                        )
                                    }
                                }
                                userNameError?.let { errTxt ->
                                    Text(errTxt, color = CreativeTw.Red400, fontSize = 12.sp)
                                }
                                if (userNameSuccess) {
                                    Text(
                                        WebData.t(ctx, "creative.m228", if (Lang.en) "Name saved successfully! The model will recognize you now." else "تم حفظ الاسم بنجاح وسيتعرف عليك النموذج الآن!"),
                                        color = CreativeTw.Green400,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }

                        // 2. Activation Code Input (monospace tracking-widest uppercase)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(CreativeTw.Amber500.copy(alpha = 0.12f))
                                            .border(1.dp, CreativeTw.Amber500.copy(alpha = 0.30f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Outlined.VpnKey, null, Modifier.size(20.dp), tint = CreativeTw.Amber400)
                                    }
                                    Column {
                                        Text(
                                            WebData.t(ctx, "creative.m227", if (Lang.en) "Subscription Details" else "معلومات الاشتراك"),
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            WebData.t(ctx, "creative.m226", if (Lang.en) "Update your code and track usage" else "قم بتحديث الكود الخاص بك"),
                                            color = CreativeTw.Slate400,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                Text(
                                    WebData.t(ctx, "creative.m225", if (Lang.en) "Activation Code" else "كود التفعيل"),
                                    color = CreativeTw.Slate300,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                OutlinedTextField(
                                    value = activationCode,
                                    onValueChange = { raw ->
                                        activationCode = raw.uppercase(Locale.US)
                                        codeMessage = null
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    textStyle = TextStyle(
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp,
                                        letterSpacing = 2.sp,
                                    ),
                                    placeholder = {
                                        Text(
                                            WebData.t(ctx, "creative.m170", if (Lang.en) "ENTER-CODE-HERE" else "أدخل كود التفعيل..."),
                                            color = CreativeTw.Slate500,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 13.sp,
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedContainerColor = Color.Black.copy(alpha = 0.55f),
                                        unfocusedContainerColor = Color.Black.copy(alpha = 0.40f),
                                        focusedBorderColor = CreativeTw.Amber500.copy(alpha = 0.55f),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                                        cursorColor = CreativeTw.Amber400,
                                    ),
                                )
                                Button(
                                    onClick = {
                                        val code = activationCode.trim()
                                        if (code.isEmpty() || isMagicCreativeActivation(code) || codeBusy) return@Button
                                        codeBusy = true
                                        codeMessage = null
                                        scope.launch {
                                            val res = runCatching { Backend.redeem(code) }
                                            res.onSuccess { json ->
                                                prefs.edit().putString(CREATIVE_PRO_ACTIVATION_KEY, code).apply()
                                                codeMessage = true to messageForRedeemResult(json, Lang.en)
                                            }.onFailure { e ->
                                                codeMessage = false to (e.message ?: if (Lang.en) "Could not redeem this code." else "ما قدرنا نستخدم هاد الكود.")
                                            }
                                            codeBusy = false
                                        }
                                    },
                                    enabled = !codeBusy && activationCode.isNotBlank() && !isMagicCreativeActivation(activationCode),
                                    modifier = Modifier.fillMaxWidth().height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CreativeTw.Amber500,
                                        contentColor = Color.Black,
                                    ),
                                ) {
                                    Text(
                                        if (codeBusy) (if (Lang.en) "Checking…" else "عم نتحقق…")
                                        else WebData.t(ctx, "shell.profile.redeemCode", if (Lang.en) "Redeem code" else "شحن الكود"),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                    )
                                }
                                codeMessage?.let { (ok, msg) ->
                                    Text(
                                        msg,
                                        color = if (ok) CreativeTw.Green400 else CreativeTw.Red400,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }

                        // 3. Export & Import JSON Backup Buttons
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    onClick = { exportLauncher.launch("creative_ai_chats_${System.currentTimeMillis()}.json") },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                ) {
                                    Row(
                                        Modifier.padding(vertical = 11.dp, horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp), tint = CreativeTw.Amber400)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            WebData.t(ctx, "creative.m280", if (Lang.en) "Export JSON" else "تصدير JSON"),
                                            color = CreativeTw.Amber400,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                ) {
                                    Row(
                                        Modifier.padding(vertical = 11.dp, horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Outlined.Upload, null, Modifier.size(16.dp), tint = CreativeTw.Emerald400)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            WebData.t(ctx, "creative.m278", if (Lang.en) "Import JSON" else "استيراد JSON"),
                                            color = CreativeTw.Emerald400,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        // 4. Mode Details Grid (CREATIVE_PRO_MODES)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                WebData.t(ctx, "creative.m219", if (Lang.en) "AI Mode Settings (Creative AI Pro)" else "إعدادات وضع الذكاء الاصطناعي (Creative AI Pro)"),
                                color = CreativeTw.Amber400,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                            CREATIVE_PRO_MODES.forEach { m ->
                                val isSel = activeModeId == m.id
                                Surface(
                                    onClick = {
                                        activeModeId = m.id
                                        prefs.edit().putString("creative_pro_default_mode", m.id).apply()
                                        onOpenProWithMode()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSel) CreativeTw.Amber500.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.05f),
                                    border = BorderStroke(1.dp, if (isSel) CreativeTw.Amber500.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.07f)),
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Box(
                                                Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isSel) CreativeTw.Amber500.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(m.icon, null, Modifier.size(19.dp), tint = m.accentColor)
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    if (Lang.en) m.nameEn else m.nameAr,
                                                    color = if (isSel) CreativeTw.Amber400 else Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                m.badge?.let { b ->
                                                    Surface(
                                                        modifier = Modifier.padding(top = 3.dp),
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = CreativeTw.Amber500.copy(alpha = 0.20f),
                                                    ) {
                                                        Text(
                                                            b,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                            color = CreativeTw.Amber300,
                                                            fontSize = 10.sp,
                                                            fontFamily = FontFamily.Monospace,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            if (Lang.en) m.descEn else m.descAr,
                                            color = CreativeTw.Slate400,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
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

/** Short human labels for the chips that summarise an embedded-studio request in the Brand chat. */
fun creativeModeLabel(ctx: Context, mode: String): String = when (mode) {
    "logo" -> WebData.t(ctx, "creative.logoCardTitle", if (Lang.en) "Logo" else "شعار")
    "identity" -> WebData.t(ctx, "creative.identityCardTitle", if (Lang.en) "Identity" else "هوية")
    "brand_kit" -> WebData.t(ctx, "creative.welcome.card.app_brand_kit.name", if (Lang.en) "Brand kit" else "طقم الهوية")
    "video_ad" -> WebData.t(ctx, "creative.videoCardTitle", if (Lang.en) "Video ad" else "إعلان فيديو")
    "doodle" -> if (Lang.en) "Doodle" else "رسمة"
    "for_you" -> if (Lang.en) "For You" else "من أجلك"
    else -> mode
}
fun creativeFormatLabel(ctx: Context, mode: String, fmt: String): String? = when (mode) {
    "logo" -> LOGO_FORMATS.firstOrNull { it.first == fmt }?.let { WebData.t(ctx, it.second, it.first) }
    "identity" -> ID_FORMATS.firstOrNull { it.first == fmt }?.let { WebData.t(ctx, it.second, it.first) }
    else -> null
}
