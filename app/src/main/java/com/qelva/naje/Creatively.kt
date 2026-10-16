package com.qelva.naje

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
private val MODES get() = listOf(CMode("logo", "creative.logoCardTitle"), CMode("identity", "creative.identityCardTitle"), CMode("video_ad", "creative.videoCardTitle"), CMode("brand_kit", ""))
private val LOGO_FORMATS = listOf("default" to "creative.logoDefault", "app_icon" to "creative.logoAppIcon", "billboard" to "creative.logoBillboard")
private val ID_FORMATS = listOf("logo_and_identity" to "creative.idLogoAndIdentity", "horizontal_logo" to "creative.idHorizontal", "youtube_cover" to "creative.idYoutubeCover", "youtube_thumbnail" to "creative.idYoutubeThumbnail",
    "social_post" to "creative.idSocialPost", "story" to "creative.idStory", "business_card" to "creative.idBusinessCard", "whatsapp_channel" to "creative.idWhatsappChannel")

/** Creatively AI, ported from pages/CreativelyAI.tsx: same modes/formats, the web's FORM_CONFIGS fields, same creatively API calls and Firestore saves. */
@Composable
fun CreativelyStudio(preview: Boolean) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    val forms = remember { WebData.load(ctx, "lib__formConfigs").optJSONObject("FORM_CONFIGS") ?: JSONObject() }
    var tab by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf("identity") }; var logoFmt by remember { mutableStateOf("default") }; var idFmt by remember { mutableStateOf("social_post") }
    val df = remember { mutableStateMapOf<String, Any>() }
    var prompt by remember { mutableStateOf("") }; var logoName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }; var progress by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<JSONObject?>(if (preview) JSONObject().put("conceptTitle", tr(R.string.s_e62ff0a8)).put("conceptExplanation", tr(R.string.s_c5f1a8a1)) else null) }
    var designId by remember { mutableStateOf<String?>(null) }; var rating by remember { mutableIntStateOf(0) }
    var videoUrl by remember { mutableStateOf<String?>(null) }; var paywall by remember { mutableStateOf(false) }
    val configKey = when (mode) { "video_ad" -> "video_ad"; "brand_kit" -> "brand_kit"; "logo" -> if (logoFmt == "billboard") "billboard" else null; else -> idFmt }
    val fields = configKey?.let { forms.optJSONArray(it) }

    fun buildPrompt(): String = if (fields != null) (0 until fields.length()).mapNotNull { i -> val f = fields.getJSONObject(i); val v = df[f.optString("id")]
            when { v == null -> null; v is List<*> -> if (v.isEmpty()) null else "${f.label()}:\n - " + v.joinToString("\n - "); (v as String).isBlank() -> null; else -> "${f.label()}: $v" } }.joinToString("\n\n")
        else listOfNotNull(prompt.trim().takeIf { it.isNotEmpty() }?.let { "Project Details: $it" }, logoName.trim().takeIf { it.isNotEmpty() }?.let { "Logo Name: $it" }).joinToString("\n").ifBlank { "Logo Design" }

    fun generate(concept: String? = null) {
        val p = concept ?: buildPrompt(); if (p.isBlank()) { err = WebData.t(ctx, "creative.errorInputCompanyDetails"); return }
        hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        busy = true; err = null; result = null; videoUrl = null; designId = null; rating = 0; progress = 0
        scope.launch {
            runCatching {
                val rt = if (mode == "video_ad") fields?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("id") == "resultType" } }
                    ?.optJSONArray("options")?.let { o -> (0 until o.length()).map { o.getJSONObject(it) }.firstOrNull { it.optString("labelAr") == df["resultType"] || it.optString("labelEn") == df["resultType"] }?.optString("id") } ?: "video" else null
                val b = JSONObject().put("prompt", p).put("mode", mode).put("logoName", logoName).put("chatId", "creatively_${mode}_${System.currentTimeMillis()}")
                if (mode == "identity") b.put("identityFormat", idFmt); if (mode == "logo") b.put("logoFormat", logoFmt)
                if (mode == "video_ad") { b.put("resultType", rt); df["videoDuration"]?.let { b.put("videoDuration", it) }; (df["aspectRatio"] as? String)?.let { b.put("aspectRatio", it.replace('_', ':')) } }
                concept?.let { b.put("selectedConceptPrompt", it) }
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
            }.onFailure { e -> if ((e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true) paywall = true else err = e.message }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(tab, containerColor = MaterialTheme.colorScheme.background, contentColor = Ink) {
            listOf(WebData.t(ctx, "creative.create", tr(R.string.cr_create)), WebData.t(ctx, "creative.gallery", tr(R.string.cr_gallery))).forEachIndexed { i, l -> Tab(tab == i, { tab = i }, text = { Text(l) }) } }
        if (tab == 1) { CreativelyGallery(preview); return@Column }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp).animateContentSize()) {
            Seg(MODES.map { it.id to (if (it.key.isEmpty()) tr(R.string.s_86c74bcc) else WebData.t(ctx, it.key, it.id)) }, mode) { mode = it; df.clear() }
            Spacer(Modifier.height(12.dp))
            when (mode) { "logo" -> Seg(LOGO_FORMATS.map { it.first to WebData.t(ctx, it.second, it.first) }, logoFmt) { logoFmt = it }
                "identity" -> Seg(ID_FORMATS.map { it.first to WebData.t(ctx, it.second, it.first) }, idFmt) { idFmt = it } }
            Spacer(Modifier.height(16.dp))
            if (fields == null) {
                OutlinedTextField(logoName, { logoName = it }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.s_e96f4041)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp), label = { Text(WebData.t(ctx, "creative.promptLogoTitle", tr(R.string.s_0db45cbe))) }, shape = RoundedCornerShape(14.dp))
            } else (0 until fields.length()).forEach { i -> FormField(fields.getJSONObject(i), df) }
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
            Button({ generate() }, Modifier.fillMaxWidth().padding(top = 20.dp).height(54.dp).pressScale(), enabled = !busy, shape = RoundedCornerShape(27.dp)) {
                Text(WebData.t(ctx, "creative.startInnovatingBtn", tr(R.string.s_a761ed65)), fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(20.dp))
            if (busy) InkPlaceholder(if (mode == "video_ad") "video" else "image", if (mode == "video_ad") 16f / 9f else 1f, if (progress > 0) "$progress%" else tr(R.string.s_3c7255bc))
            result?.let { r ->
                r.optString("imageUrl").takeIf { it.isNotBlank() }?.let { MediaItem(it) }
                videoUrl?.let { MediaItem(it) }
                r.optJSONArray("concepts")?.let { cs -> Text(WebData.t(ctx, "creative.chooseConcept", tr(R.string.cr_concepts)), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(bottom = 8.dp))
                    (0 until cs.length()).forEach { i -> val c = cs.optJSONObject(i) ?: return@forEach
                        Surface({ generate(c.optString("prompt", c.optString("description"))) }, Modifier.fillMaxWidth().padding(vertical = 4.dp).pressScale(), shape = RoundedCornerShape(16.dp), color = Raised) {
                            Column(Modifier.padding(16.dp)) { Text(c.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold); Text(c.optString("description", c.optString("explanation")), color = Muted, fontSize = 13.sp, lineHeight = 20.sp) } } } }
                r.optString("conceptTitle").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.padding(top = 16.dp)) }
                r.optString("conceptExplanation").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
                if (mode == "brand_kit") {
                    r.optString("brandKitSlogan").takeIf { it.isNotBlank() }?.let { Text("“$it”", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(top = 12.dp)) }
                    r.optJSONArray("brandKitColors")?.let { cs -> Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { (0 until cs.length()).forEach { i ->
                        val hex = cs.opt(i).let { if (it is JSONObject) it.optString("hex") else it.toString() }
                        runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex)) }.getOrNull()?.let { c -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(c).border(1.dp, Line, RoundedCornerShape(10.dp))); Text(hex, fontSize = 10.sp, color = Muted) } } } } }
                    r.optString("brandKitGuidelines").takeIf { it.isNotBlank() }?.let { Text(it, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp)) }
                }
                if (designId != null) Row(Modifier.padding(top = 12.dp)) { (1..5).forEach { n -> IconButton({ rating = n; scope.launch { runCatching { Backend.call("/api/creatively/designs/rate", JSONObject().put("id", designId).put("rating", n)) } } }) {
                    Icon(if (n <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline, null, tint = Ink) } } }
            }
        }
    }
    if (paywall) PaywallSheet { paywall = false }
}

@Composable private fun Seg(items: List<Pair<String, String>>, sel: String, on: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, l) -> val on2 = id == sel
            Surface({ on(id) }, Modifier.pressScale(), shape = RoundedCornerShape(20.dp), color = if (on2) Ink else Raised) {
                Text(l, color = if (on2) MaterialTheme.colorScheme.background else Ink, fontSize = 14.sp, fontWeight = if (on2) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) } } }

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun FormField(f: JSONObject, df: MutableMap<String, Any>) {
    val id = f.optString("id"); val opts = f.optJSONArray("options")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
    Column(Modifier.padding(vertical = 6.dp)) {
        when (f.optString("type")) {
            "radio", "select" -> { Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { opts.forEach { o -> val l = o.label()
                    FilterChip(df[id] == l, { df[id] = l }, { Text(l) }) } } }
            "multicheckbox", "checkbox" -> { Text(f.label(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
                @Suppress("UNCHECKED_CAST") val cur = (df[id] as? List<String>).orEmpty()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { opts.forEach { o -> val l = o.label()
                    FilterChip(l in cur, { df[id] = if (l in cur) cur - l else cur + l }, { Text(l) }) } } }
            else -> OutlinedTextField((df[id] as? String).orEmpty(), { df[id] = it }, Modifier.fillMaxWidth().then(if (f.optString("type") == "textarea") Modifier.heightIn(min = 100.dp) else Modifier),
                label = { Text(f.label()) }, singleLine = f.optString("type") != "textarea", shape = RoundedCornerShape(14.dp))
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
                AsyncImage(d.optString("url", d.optString("imageUrl")), d.optString("prompt"), Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Raised).clickable { zoom = true }, contentScale = ContentScale.Crop)
                if (zoom) ZoomDialog(d.optString("url", d.optString("imageUrl"))) { zoom = false } } }
    }
}
