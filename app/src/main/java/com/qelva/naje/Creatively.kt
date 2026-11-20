package com.qelva.naje

import androidx.compose.foundation.BorderStroke

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject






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

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun CreativelyBody(preview: Boolean, onBack: () -> Unit = {}, embed: CreativeEmbed? = null) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    val forms = remember { WebData.load(ctx, "lib__formConfigs").optJSONObject("FORM_CONFIGS") ?: JSONObject() }
    var tab by remember { mutableIntStateOf(0) }
    val st = embed?.form ?: remember { CreativeFormState(if (preview && PreviewFlags.sub.substringBefore("@") in listOf("logo", "identity", "video_ad")) PreviewFlags.sub.substringBefore("@") else "identity") }
    val refs = st.refs; var entity by st::entity; val traits = st.traits; var otherTrait by st::otherTrait
    var genTier by st::genTier; var bal by remember { mutableStateOf<String?>(if (preview && embed == null) "194.42" else null) }
    LaunchedEffect(Unit) { if (!preview && embed == null) bal = runCatching { Backend.balance().let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.2f".format(java.util.Locale.US, it) } }.getOrNull() }
    val Line0 = Line
    var mode by st::mode; var logoFmt by st::logoFmt; var idFmt by st::idFmt
    val df = st.df
    var prompt by st::prompt; var logoName by st::logoName
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }; var progress by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<JSONObject?>(if (preview) JSONObject().put("conceptTitle", tr(R.string.s_e62ff0a8)).put("conceptExplanation", tr(R.string.s_c5f1a8a1)) else null) }
    var designId by remember { mutableStateOf<String?>(null) }; var rating by remember { mutableIntStateOf(0) }
    var videoUrl by remember { mutableStateOf<String?>(null) }; var paywall by remember { mutableStateOf(false) }
    val configKey = when (mode) { "video_ad" -> "video_ad"; "brand_kit" -> "brand_kit"; "logo" -> if (logoFmt == "billboard") "billboard" else null; else -> idFmt }
    val fields = configKey?.let { forms.optJSONArray(it) }

    fun buildPrompt(): String = if (fields != null) (0 until fields.length()).mapNotNull { i -> val f = fields.getJSONObject(i); val v = df[f.optString("id")]
            when { v == null -> null; v is List<*> -> if (v.isEmpty()) null else "${f.label()}:\n - " + v.joinToString("\n - "); (v as String).isBlank() -> null; else -> "${f.label()}: $v" } }.joinToString("\n\n")
        else listOfNotNull(prompt.trim().takeIf { it.isNotEmpty() }?.let { "Project Details: $it" }, logoName.trim().takeIf { it.isNotEmpty() }?.let { "Logo Name: $it" }).joinToString("\n").ifBlank { "Logo Design" }

    /** The structured request the Brand chat receives from the embedded studio (`studio` on /v1/brand/brief). */
    fun studioPayload(): JSONObject = buildStudioPayload(
        mode = mode, entityType = entity, lang = if (Lang.en) "en" else "ar", prompt = buildPrompt(), modelTier = genTier,
        logoFormat = logoFmt, identityFormat = idFmt, logoName = logoName.trim(), traits = traits.toList(), otherTrait = otherTrait.trim(),
        fieldsConfig = fields, values = df.toMap(), labelOf = { it.label() },
        images = refs.map { (nm, _) -> nm to (st.refRoles[nm] ?: "product") })
    var spendAsk by remember { mutableStateOf<Pair<String, Boolean>?>(null) }; var spendOk by remember { mutableStateOf(false) }; var pendingConcept by remember { mutableStateOf<String?>(null) }
    fun cost(): Double = if (mode == "video_ad") (df["videoDuration"] as? String)?.let { Regex("([0-9]+(?:\\.[0-9]+)?)\\s*(?:points|نقط|نقاط)").find(it)?.groupValues?.get(1)?.toDoubleOrNull() } ?: 2.0 else when (genTier) { "lite" -> 0.5; "pro" -> 1.5; else -> 1.0 }
    fun generate(concept: String? = null) {
        val p = concept ?: buildPrompt(); if (p.isBlank()) { err = WebData.t(ctx, "creative.errorInputCompanyDetails"); return }
        if (!preview && studioLocked("creative")) { PayGate.show = true; return }
        if (!preview && !spendOk) { val b = bal?.toDoubleOrNull(); SpendGuard.load(ctx); SpendGuard.ask(cost(), b)?.let { r -> pendingConcept = concept; spendAsk = r to (b != null && b < cost()); return } }
        spendOk = false
        hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        busy = true; err = null; result = null; videoUrl = null; designId = null; rating = 0; progress = 0
        scope.launch {
            runCatching {
                val rt = if (mode == "video_ad") fields?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("id") == "resultType" } }
                    ?.optJSONArray("options")?.let { o -> (0 until o.length()).map { o.getJSONObject(it) }.firstOrNull { it.optString("labelAr") == df["resultType"] || it.optString("labelEn") == df["resultType"] }?.optString("id") } ?: "video" else null
                val b = JSONObject().put("prompt", p).put("mode", mode).put("logoName", logoName).put("chatId", "creatively_${mode}_${System.currentTimeMillis()}")
                if (mode == "identity") b.put("identityFormat", idFmt); if (mode == "logo") b.put("logoFormat", logoFmt)
                if (mode == "doodle") { /* local sketch → animation; server path TBD */ }; if (mode == "video_ad") { b.put("resultType", rt); df["videoDuration"]?.let { b.put("videoDuration", it) }; (df["aspectRatio"] as? String)?.let { b.put("aspectRatio", it.replace('_', ':')) } }
                concept?.let { b.put("selectedConceptPrompt", it) }
                b.put("entityType", entity).put("lang", if (Lang.en) "en" else "ar").put("selectedTraits", JSONArray(traits.toList())).put("otherTrait", otherTrait)
                    .put("productImages", JSONArray(refs.map { it.second })).put("useCreativePro", genTier == "pro").put("complexity", when (genTier) { "lite" -> "low"; "pro" -> "high"; else -> "medium" })
                val d = Backend.creatively(b)
                when {
                    d.optString("type") == "concepts" -> result = d
                    d.optString("type") == "video_operation" -> { val op = d.optString("operationName"); result = d
                        for (i in 0 until 90) { delay(5000); val s = runCatching { Backend.videoStatus(op) }.getOrNull() ?: continue
                            progress = s.optInt("progress", progress); if (s.optBoolean("done")) { videoUrl = Backend.videoDownloadUrl(op); break }
                            if (s.has("error")) error(s.optString("error")) } }
                    else -> { result = d
                        runCatching { val uid = Backend.uid ?: return@runCatching
                            designId = Backend.fsCreate("creatively_designs", JSONObject().put("url", d.optString("imageUrl")).put("prompt", p).put("type", mode).put("conceptTitle", d.optString("conceptTitle")).put("conceptExplanation", d.optString("conceptExplanation")).put("ownerId", uid).put("userId", uid).put("createdAt", java.time.Instant.now().toString()))
                            Backend.fsCreate("generated_media", JSONObject().put("ownerId", uid).put("userId", uid).put("type", "image").put("mediaType", "image").put("mediaUrl", d.optString("imageUrl")).put("prompt", d.optString("conceptTitle").ifBlank { p }).put("studio", "creativelyAI").put("createdAt", System.currentTimeMillis())) } }
                }
            }.onFailure { e -> if ((e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true) paywall = true else err = humanError(e) }
            busy = false
        }
    }

    if (embed == null && tab == 1) {
        CreativelyGallery(preview = preview, onBack = { tab = 0 })
        return
    }
    Column(Modifier.fillMaxSize()) {
        if (embed == null) {
            FaceBar("Creatively Studio", Icons.Outlined.Palette, "studio", { tab = if (it == "gallery") 1 else 0 }, onBack)
        }
        val formScroll = embed?.form?.scroll ?: rememberScrollState(); if (preview && PreviewFlags.sub.endsWith("@form")) LaunchedEffect(formScroll.maxValue) { formScroll.scrollTo(1500.coerceAtMost(formScroll.maxValue)) }
        Column(Modifier.weight(1f).verticalScroll(formScroll).padding(20.dp).animateContentSize()) {
            // Quiet open — no engine badge, no hype journey copy.
            Text(WebData.t(ctx, "creative.workspaceTitle", if (Lang.en) "What are you making?" else "شو بدك تصمّم؟"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
            Text(WebData.t(ctx, "creative.workspaceSub", if (Lang.en) "Pick a type, fill in the details, then create." else "اختر النوع، عبّي التفاصيل، واضغط إنشاء."),
                Modifier.padding(top = 6.dp, bottom = 16.dp), color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
            // 2×2 mode grid — breathing room, vermilion only on the active card.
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
                                Icon(ic, null, Modifier.size(16.dp), tint = if (on) Ink else Ink)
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
                    if (refs.isEmpty()) { Icon(Icons.Outlined.FileUpload, null, Modifier.size(18.dp), tint = Muted); Text(WebData.t(ctx, "creative.uploadPlaceholder"), Modifier.padding(top = 6.dp), color = Muted, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { refs.forEachIndexed { i, (name, r) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box { AsyncImage(android.util.Base64.decode(r.substringAfter(","), 0), null, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                                Icon(Icons.Outlined.Close, null, Modifier.align(Alignment.TopEnd).size(16.dp).background(Tile, RoundedCornerShape(8.dp)).clickable { refs.removeAt(i) }, tint = Ink) }
                            Text(name.take(14), color = Muted, fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                        } } } }
                if (embed != null && refs.isNotEmpty()) {
                    // Embedded copy only: tell Naje what each picture is (product / old logo / reference), sent as the attachment role.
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
                // Step 1 — who (calm segment, not four cramped tiles)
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
                } else (0 until fields.length()).forEach { i -> val f = fields.getJSONObject(i); if (f.optString("type") != "image_upload") CBox { FormField(f, df) } }
                if (mode != "video_ad") { Text(if (embed != null) (if (Lang.en) "Quality" else "الجودة") else WebData.t(ctx, "creative.chooseModel"), Modifier.padding(top = 12.dp, bottom = 6.dp), color = Ink, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(Triple("lite", if (embed != null) (if (Lang.en) "Lite" else "لايت") else "Naje Imagine Lite", "0.5"), Triple("standard", if (embed != null) (if (Lang.en) "Standard" else "عادي") else "Naje Imagine", "1"), Triple("pro", if (embed != null) (if (Lang.en) "Pro" else "برو") else "Naje Imagine Pro", "1.5")).forEach { (id, n, pr) -> val on = genTier == id
                        Column(Modifier.weight(1f).gOption(on, 10.dp).clickable { genTier = id }.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(n, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1)
                        } } } }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
                Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                    val pts = cost()
                    // Owner note 11-20: Generate always runs Creatively's own pipeline (also inside Brand's studio tab).
                    Button({ generate() }, Modifier.height(46.dp).pressScale(), enabled = !busy, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background), contentPadding = PaddingValues(horizontal = 22.dp)) {
                        Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp))
                        Text(WebData.t(ctx, "creative.startInnovatingBtn", tr(R.string.s_a761ed65)), fontWeight = FontWeight.SemiBold, fontSize = 13.sp) } }
            }
            Spacer(Modifier.height(20.dp))
            val shownProg by androidx.compose.animation.core.animateIntAsState(progress, androidx.compose.animation.core.tween(480, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "vprog") // DETAILS #37
            if (busy) InkPlaceholder(if (mode == "video_ad") "video" else "image", if (mode == "video_ad") 16f / 9f else 1f, if (shownProg > 0) "$shownProg%" else tr(R.string.s_3c7255bc))
            result?.let { r ->
                r.optString("imageUrl").takeIf { it.isNotBlank() }?.let { url ->
                    MediaItem(url)
                    // DETAILS #128 — logo/identity result offers "Use as Ident"
                    if (mode == "logo" || mode == "identity" || mode == "brand_kit") {
                        if (UserFlags.motion) TextButton({ IdentSeed.url = url; IdentSeed.name = logoName; OpenStudio.id = "ident" }) {
                            Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                            Text(if (Lang.en) "Use as Ident" else "استخدم كمعرّف")
                        }
                    }
                }
                videoUrl?.let { MediaItem(it) }
                r.optJSONArray("concepts")?.let { cs -> Text(WebData.t(ctx, "creative.chooseConcept", tr(R.string.cr_concepts)), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(bottom = 8.dp))
                    (0 until cs.length()).forEach { i -> val c = cs.optJSONObject(i) ?: return@forEach
                        Surface({ generate(c.optString("prompt", c.optString("description"))) }, Modifier.fillMaxWidth().padding(vertical = 4.dp).pressScale(), shape = RoundedCornerShape(16.dp), color = Tile, border = BorderStroke(1.dp, Line)) {
                            Column(Modifier.padding(16.dp)) { Text(c.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold); Text(c.optString("description", c.optString("explanation")), color = Muted, fontSize = 13.sp, lineHeight = 20.sp) } } } }
                r.optString("conceptTitle").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.padding(top = 16.dp)) }
                r.optString("conceptExplanation").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
                if (mode == "brand_kit") {
                    r.optString("brandKitSlogan").takeIf { it.isNotBlank() }?.let { Text("“$it”", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(top = 12.dp)) }
                    r.optJSONArray("brandKitColors")?.let { cs -> Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { (0 until cs.length()).forEach { i ->
                        val hex = cs.opt(i).let { if (it is JSONObject) it.optString("hex") else it.toString() }
                        runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex)) }.getOrNull()?.let { c -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(c).border(1.dp, Line, RoundedCornerShape(10.dp)).pointerInput(hex) { detectTapGestures(onLongPress = { android.widget.Toast.makeText(ctx, hex, android.widget.Toast.LENGTH_SHORT).show() }) }); Text(hex, fontSize = 10.sp, color = Muted) } } } } }
                    r.optString("brandKitGuidelines").takeIf { it.isNotBlank() }?.let { Text(it, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp)) }
                }
                if (designId != null) Row(Modifier.padding(top = 12.dp)) { (1..5).forEach { n -> IconButton({ rating = n; scope.launch { runCatching { Backend.call("/api/creatively/designs/rate", JSONObject().put("id", designId).put("rating", n)) } } }) {
                    Icon(if (n <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline, null, tint = if (n <= rating) Vermilion else Muted) } } }
            }
        }
    }
    if (paywall) PaywallSheet { paywall = false }
    spendAsk?.let { (r, short) -> SpendConfirm(r, short, { spendAsk = null; spendOk = true; generate(pendingConcept) }, { spendAsk = null; paywall = true }) { spendAsk = null } }
}

@Composable private fun Seg(items: List<Pair<String, String>>, sel: String, on: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, l) -> val on2 = id == sel
            Surface({ on(id) }, Modifier.pressScale().then(if (on2) Modifier else Modifier.najeGlass(20.dp, 2.dp)), shape = RoundedCornerShape(20.dp), color = if (on2) Vermilion else androidx.compose.ui.graphics.Color.Transparent,
                border = if (on2) BorderStroke(1.5.dp, Vermilion) else null) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(l, color = if (on2) Paper else Ink, fontSize = 14.sp, fontWeight = if (on2) FontWeight.SemiBold else FontWeight.Normal)
                    if (on2) { Spacer(Modifier.width(6.dp)); DrawnCheck(true, Paper, 14.dp) } } } } }

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun FormField(f: JSONObject, df: MutableMap<String, Any>) {
    val id = f.optString("id"); val opts = f.optJSONArray("options")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
    // Duration / cost chips come last in the form — keep them as a quiet scroll row, not a wrapping soup.
    val isDuration = id.contains("duration", true) || id.contains("videoDuration", true)
    Column(Modifier.padding(vertical = 6.dp)) {
        when (f.optString("type")) {
            "radio", "select" -> {
                Text(if (isDuration) (if (Lang.en) "3 · Length" else "٣ · المدة") else f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
                val pairs = opts.map { o -> o.label() to o.label() }
                val sel = (df[id] as? String) ?: pairs.firstOrNull()?.first.orEmpty()
                if (df[id] == null && pairs.isNotEmpty()) df[id] = pairs.first().first
                Seg(pairs, sel) { df[id] = it }
            }
            "multicheckbox", "checkbox" -> {
                Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                @Suppress("UNCHECKED_CAST") val cur = (df[id] as? List<String>).orEmpty()
                // At most one row of calm chips; prefer short labels.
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
private fun GalleryVideoTile(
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

private fun downloadDesign(ctx: Context, url: String, isVideo: Boolean) {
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
