package com.qelva.naje

import androidx.compose.foundation.BorderStroke

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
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
    val a = Vermilion; val base = MaterialTheme.colorScheme
    run {
        CompositionLocalProvider(
            androidx.compose.foundation.text.selection.LocalTextSelectionColors provides androidx.compose.foundation.text.selection.TextSelectionColors(a, a.copy(alpha = .28f)),
            LocalCursorAccent provides a,
        ) { CreativelyBody(preview, onBack, embed) } }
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
    var genTier by st::genTier; var bal by remember { mutableStateOf<String?>(if (preview) "194.42" else null) }
    LaunchedEffect(Unit) { if (!preview) bal = runCatching { Backend.balance().let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.2f".format(java.util.Locale.US, it) } }.getOrNull() }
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
    fun studioPayload(): JSONObject {
        val o = JSONObject().put("source", "creatively").put("mode", mode).put("entity_type", entity).put("lang", if (Lang.en) "en" else "ar")
            .put("prompt", buildPrompt()).put("model_tier", genTier)
        if (mode == "logo") o.put("logo_format", logoFmt)
        if (mode == "identity") o.put("identity_format", idFmt)
        if (logoName.isNotBlank()) o.put("logo_name", logoName.trim())
        if (traits.isNotEmpty()) o.put("traits", JSONArray(traits.toList()))
        if (otherTrait.isNotBlank()) o.put("other_trait", otherTrait.trim())
        val fo = JSONObject(); val labels = JSONArray()
        if (fields != null) (0 until fields.length()).forEach { i -> val f = fields.getJSONObject(i); val v = df[f.optString("id")]
            val shown = when { v == null -> null; v is List<*> -> v.takeIf { it.isNotEmpty() }?.joinToString("، "); else -> (v as? String)?.takeIf { it.isNotBlank() } }
            if (shown != null) { fo.put(f.optString("id"), if (v is List<*>) JSONArray(v) else v); labels.put(JSONObject().put("id", f.optString("id")).put("label", f.label()).put("value", shown)) } }
        o.put("fields", fo).put("field_labels", labels)
        o.put("images", JSONArray(refs.map { (nm, _) -> JSONObject().put("name", nm).put("role", st.refRoles[nm] ?: "product") }))
        return o
    }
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

    Column(Modifier.fillMaxSize()) {
        if (embed == null) {
            FaceBar("Creatively Studio", Icons.Outlined.Palette, if (tab == 1) "gallery" else "studio", { tab = if (it == "gallery") 1 else 0 }, onBack)
            if (tab == 1) { CreativelyGallery(preview); return@Column }
        }
        val formScroll = embed?.form?.scroll ?: rememberScrollState(); if (preview && PreviewFlags.sub.endsWith("@form")) LaunchedEffect(formScroll.maxValue) { formScroll.scrollTo(1500.coerceAtMost(formScroll.maxValue)) }
        Column(Modifier.weight(1f).verticalScroll(formScroll).padding(20.dp).animateContentSize()) {
            // Quiet open — no engine badge, no hype journey copy.
            Text(WebData.t(ctx, "creative.workspaceTitle", if (Lang.en) "What are you making?" else "شو بدك تصمّم؟"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
            Text(WebData.t(ctx, "creative.workspaceSub", if (Lang.en) "Pick a type, fill in the details, then create." else if (embed != null) "اختر النوع، عبّي التفاصيل، واضغط توليد وبترجع للدردشة." else "اختر النوع، عبّي التفاصيل، واضغط إنشاء."), Modifier.padding(top = 6.dp, bottom = 16.dp), color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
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
                            Column(Modifier.weight(1f).option(on, 16.dp).clickable { mode = id; df.clear() }.padding(14.dp)) {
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
                Column(Modifier.fillMaxWidth().field(12.dp).clickable { up.launch("image/*") }.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
                // balance
                Row(Modifier.fillMaxWidth().padding(top = 12.dp).field(12.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AccountBalanceWallet, null, Modifier.size(18.dp), tint = Ink)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) { Text(WebData.t(ctx, "creative.balanceLabel"), color = Muted, fontSize = 10.sp); Text(WebData.t(ctx, "creative.pointsValue").replace("{{n}}", bal ?: "—"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                    Text(WebData.t(ctx, "creative.pointsAuto"), Modifier.weight(1f), color = Muted, fontSize = 9.sp, lineHeight = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End) }
                if (mode != "video_ad") { Text(WebData.t(ctx, "creative.chooseModel"), Modifier.padding(top = 12.dp, bottom = 6.dp), color = Ink, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(Triple("lite", "Naje Imagine Lite", "0.5"), Triple("standard", "Naje Imagine", "1"), Triple("pro", "Naje Imagine Pro", "1.5")).forEach { (id, n, pr) -> val on = genTier == id
                        Column(Modifier.weight(1f).option(on, 10.dp).clickable { genTier = id }.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(n, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1); Text(WebData.t(ctx, "creative.modelPoints").replace("{{price}}", pr), fontSize = 9.sp, color = Muted) } } } }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
                Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                    val pts = cost(); val after = bal?.toDoubleOrNull()?.let { (it - pts).coerceAtLeast(0.0) }
                    Button({ if (embed != null) { val p = buildPrompt(); if (p.isBlank()) err = WebData.t(ctx, "creative.errorInputCompanyDetails") else { err = null; embed.onGenerate(studioPayload(), refs.map { (nm, d) -> Triple(nm, d, st.refRoles[nm] ?: "product") }) } } else generate() }, Modifier.height(46.dp).pressScale(), enabled = !busy && embed?.busy != true, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background), contentPadding = PaddingValues(horizontal = 22.dp)) {
                        Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp))
                        Text(if (embed != null) (if (Lang.en) "Generate" else "توليد") else buildString {
                            append(WebData.t(ctx, "creative.startInnovatingBtn", tr(R.string.s_a761ed65)))
                            append(" · "); append(if (Lang.en) "${pts.toString().trimEnd('0').trimEnd('.')} pts" else "${pts.toString().trimEnd('0').trimEnd('.')} نقاط")
                            after?.let { append(if (Lang.en) " → ${it.toInt()} left" else " ← يبقى ${it.toInt()}") }
                        }, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) } }
            }
            Spacer(Modifier.height(20.dp))
            val shownProg by androidx.compose.animation.core.animateIntAsState(progress, androidx.compose.animation.core.tween(480, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "vprog") // DETAILS #37
            if (embed == null && busy) InkPlaceholder(if (mode == "video_ad") "video" else "image", if (mode == "video_ad") 16f / 9f else 1f, if (shownProg > 0) "$shownProg%" else tr(R.string.s_3c7255bc))
            if (embed == null) result?.let { r ->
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
            Surface({ on(id) }, Modifier.pressScale(), shape = RoundedCornerShape(20.dp), color = if (on2) Vermilion else Raised,
                border = if (on2) BorderStroke(1.5.dp, Vermilion) else BorderStroke(1.dp, Line)) {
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

@Composable private fun CreativelyGallery(preview: Boolean) {
    var list by remember { mutableStateOf<List<JSONObject>?>(if (preview) emptyList() else null) }; var err by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!preview) runCatching {
        val mine = runCatching { Backend.fsQuery("creatively_designs", mapOf("ownerId" to (Backend.uid ?: ""))) }.getOrDefault(emptyList())
        val global = runCatching { JSONObject(Backend.get("/api/creatively/gallery")).optJSONArray("designs") ?: JSONArray() }.getOrDefault(JSONArray())
        mine + (0 until global.length()).map { global.getJSONObject(it) } }.onSuccess { list = it }.onFailure { err = true } }
    when { list == null && !err -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NajeThinking() }
        list.isNullOrEmpty() -> Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            InkAccent(); Text(tr(R.string.s_364ccbe7), color = Ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
        else -> androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Fixed(2), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list!!.size) { i -> val d = list!![i]; var zoom by remember { mutableStateOf(false) }
                val url = d.optString("url", d.optString("imageUrl"))
                Column {
                    AsyncImage(url, d.optString("prompt"), Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Raised).clickable { zoom = true }, contentScale = ContentScale.Crop)
                    if (UserFlags.motion) TextButton({ IdentSeed.url = url; OpenStudio.id = "ident" }, Modifier.heightIn(min = 32.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text(if (Lang.en) "Use as Ident" else "كمعرّف", fontSize = 11.sp) }
                }
                if (zoom) ZoomDialog(url, { zoom = false }) } }
    }
}


@Composable private fun CLabel(ic: androidx.compose.ui.graphics.vector.ImageVector, t: String, m: Modifier = Modifier) = Row(m.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(ic, null, Modifier.size(14.dp), tint = Muted); Spacer(Modifier.width(6.dp)); Text(t, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
@Composable private fun CBox(c: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 12.dp), content = c)
/** DETAILS #190 — selected = edge plus check, not colour alone. */
@Composable private fun CChip(on: Boolean, l: String, click: () -> Unit) = Surface(click, shape = RoundedCornerShape(10.dp), color = if (on) Ink else Field,
    border = if (on) BorderStroke(1.5.dp, Ink) else BorderStroke(1.dp, Line)) {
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
