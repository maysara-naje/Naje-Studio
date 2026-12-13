package com.qelva.naje

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect

/**
 * Naje Brand — logos, ads and identity kits designed in code by one agent loop on the server
 * (/v1/brand): reads the brand knowledge by module, renders, looks at the result, then a bounded
 * critic pass. Price is shown before starting; only what is used is charged.
 * Access: Naje Design plan or Naje Ultra.
 */
object BrandAccess {
    var specialist by mutableStateOf<List<String>>(emptyList())
    private var loadedUid: String? = null
    suspend fun load() {
        val u = Backend.uid
        if (u == null) { specialist = emptyList(); loadedUid = null; return }
        if (u != loadedUid) { specialist = emptyList(); loadedUid = u }
        runCatching {
            val a = Backend.fsGet("users", u).optJSONArray("specialistPlans")
            specialist = if (a != null) (0 until a.length()).map { a.optString(it) } else emptyList()
        }
    }
    val allowed get() = UserFlags.admin || UserTier.rank >= 4 || specialist.any { it in setOf("design", "design_lite", "design_pro", "dev_pro") }
}

private val BRAND_KINDS get() = listOf(
    (if (Lang.en) "Logo" else "شعار") to "logo",
    (if (Lang.en) "Ad" else "إعلان") to "ad",
    (if (Lang.en) "Full identity" else "هوية كاملة") to "kit",
)

private fun brandImageModel(quote: JSONObject?) =
    quote?.optJSONObject("decision")?.optString("image_model")?.takeIf { it.isNotBlank() && it != "null" } ?: "naje-imagine"

private fun pts(v: Double): String {
    val s = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(java.util.Locale.US, "%.1f", v)
    return if (Lang.en) s else s.map { if (it in '0'..'9') ('٠' + (it - '0')) else if (it == '.') '٫' else it }.joinToString("")
}

/** Normalised rectangle on the design (0..1), sent as `region` with an edit. */
data class BrandRegion(val x: Float, val y: Float, val w: Float, val h: Float) {
    fun json(): JSONObject = JSONObject().put("x", r3(x)).put("y", r3(y)).put("w", r3(w)).put("h", r3(h))
    private fun r3(v: Float) = Math.round(v * 1000) / 1000.0
}

private val BRAND_FILE_TYPES = arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml", "text/plain", "text/markdown", "text/csv", "text/html", "text/css", "application/json")
private fun brandMimeOk(m: String) = m in BRAND_FILE_TYPES || m.startsWith("text/")
private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun b(ar: String, en: String) = if (Lang.en) en else ar

/** Confirm flow: re-show the estimate whenever the new quote is missing its old baseline or moved up. */
internal fun brandShouldReshowEstimate(oldMax: Double, newMax: Double): Boolean =
    !newMax.isNaN() && (oldMax.isNaN() || newMax > oldMax + 0.01)

/** Held-chat merge for the composer: never drops either side, never duplicates blank lines. */
internal fun brandMergePending(input: String, pending: String): String {
    val p = pending.trim()
    if (p.isBlank()) return input
    if (input.isBlank()) return p
    return "${input.trimEnd()}\n$p"
}

/** Stable idempotency key per user intent: confirm/legacy retries share one key, new intents mint a new one. */
internal fun newBrandIdemKey(scope: String): String = "brand-$scope-${java.util.UUID.randomUUID()}"

/** Preview data: the real quote numbers of the live price tables (core text, Imagine images, 2K). */
private object BrandSamples {
    fun line(ar: String, en: String, e: Double, m: Double, name: String? = null) = JSONObject().put("label_ar", ar).put("label_en", en).put("estimate_points", e).put("max_points", m).also { o -> name?.let { o.put("name", it) } }
    val newLogo get() = JSONObject().put("mode", "new").put("estimate_points", 15).put("max_points", 33).put("allowed", true).put("breakdown", JSONArray(listOf(
        line("التصميم والمراجعة", "Design and review", 12.8, 28.4), line("حتى صورة واحدة بالنموذج", "Up to 1 model image", 1.8, 4.0))))
    val withUploads get() = JSONObject().put("mode", "new").put("estimate_points", 17).put("max_points", 37).put("allowed", true).put("breakdown", JSONArray(listOf(
        line("التصميم والمراجعة", "Design and review", 12.8, 28.4), line("حتى صورة واحدة بالنموذج", "Up to 1 model image", 1.8, 4.0),
        line("صورة مرفقة", "Attached image", .8, 1.7, "logo-old.png"), line("صورة مرفقة", "Attached image", .8, 1.7, "shop-front.jpg"), line("قراءة ملف", "Read a file", .5, 1.1, "colors.svg"))))
    val edit get() = JSONObject().put("mode", "edit").put("estimate_points", 4).put("max_points", 8).put("allowed", true).put("breakdown", JSONArray(listOf(
        line("التعديل على المشروع المحفوظ", "Edit on the saved project", 3.5, 7.1))))
    fun version(v: Int, instr: String?, pts: Double) = JSONObject().put("id", "bj_p$v").put("version", v).put("mode", if (v == 1) "new" else "edit").put("status", "done")
        .put("instruction", instr ?: JSONObject.NULL).put("cover", "preview:$v").put("points", pts).put("editable", true).put("created_at", System.currentTimeMillis() - (4 - v) * 3_600_000L)
    val versions get() = listOf(version(1, null, 14.2), version(2, b("خلّي الدائرة أخضر زيتي بدل القرميدي", "Make the circle olive green instead of terracotta"), 3.1), version(3, b("كبّر ورقة السماق وحطها فوق الاسم", "Make the sumac leaf bigger and put it above the name"), 3.6))
    fun job(v: Int) = JSONObject().put("id", "bj_p$v").put("kind", "logo").put("status", "done").put("version", v).put("root_id", "bj_p1").put("editable", true)
        .put("brief", b("شعار عربي لمقهى اسمه «سُمّاق»، دافئ وبسيط", "Arabic logo for a café called «Summaq», warm and simple"))
        .put("note", b("دائرة بلون زيتي فيها اسم «سُمّاق» بخط نسخي عريض، وورقة سماق صغيرة. سلّمتك PNG وSVG.", "An olive circle with «Summaq» in a bold naskh, plus a small sumac leaf. PNG and SVG delivered."))
        .put("points", if (v == 1) 14.2 else 3.1).put("files", JSONArray(listOf(JSONObject().put("name", "logo.png").put("mime_type", "image/png").put("url", "preview:$v"), JSONObject().put("name", "logo.svg").put("mime_type", "image/svg+xml").put("url", "preview:$v"))))
    private fun item(url: String, fmt: String, w: Int, h: Int, label: String, rat: String, name: String = "") = JSONObject().put("url", url).put("format", fmt).put("width", w).put("height", h)
        .put("aspect", if (h > 0) Math.round(w.toDouble() / h * 1000) / 1000.0 else 0.0).put("label", label).put("rationale", rat).put("name", name)
    val galleryJob get() = JSONObject().put("id", "bj_g1").put("kind", "kit").put("status", "done").put("version", 1).put("root_id", "bj_g1").put("editable", true)
        .put("brief", b("هوية لمقهى «سُمّاق»", "Identity for «Summaq» café"))
        .put("note", b("سلّمتك الشعار بصيغتين، وغلاف يوتيوب، وبوست عمودي، مع دليل الهوية.", "Delivered the logo in two formats, a YouTube cover, a vertical post and the brand guide."))
        .put("points", 21.4).put("bundle_zip_url", "https://example.com/bundle.zip").put("guide_pdf_url", "https://example.com/guide.pdf")
        .put("variations", brandLogoPackPreviewVariations()).put("mockups", brandLogoPackPreviewMockups())
        .put("items", JSONArray(listOf(
            item("preview:1", "png", 1024, 1024, b("الشعار", "Logo"), b("دائرة زيتية بنقطة مركزية، والاسم بخط نسخي عريض يتنفّس حوله فراغ واسع.", "An olive circle with a bold naskh name and generous negative space."), "logo.png"),
            item("preview:1", "svg", 1024, 1024, b("الشعار", "Logo"), "", "logo.svg"),
            item("preview:ad", "png", 1920, 1080, b("غلاف يوتيوب", "YouTube cover"), b("تباين عالي وقراءة سريعة بحجم صغير، والاسم بالثلث الأيمن.", "High contrast, readable at small size, name on the right third."), "cover.png"),
            item("preview:kit", "png", 1080, 1350, b("بوست عمودي", "Vertical post"), b("تدرّج بزاوية ١٣٥ بلونين من الباليت، بدون لمعة.", "A 135° two-colour gradient from the palette, no gloss."), "post.png"),
            item("preview:kit", "pdf", 0, 0, b("بوست عمودي", "Vertical post"), "", "post.pdf")
        )))
    val galleryJobB get() = JSONObject(galleryJob.toString()).also { it.put("note", ""); it.put("items", JSONArray((2 until 5).map { i -> galleryJob.getJSONArray("items").getJSONObject(i) })) }
    // 15a4 preview fixtures: a finished logo reveal inside the Brand thread.
    val revealJob get() = JSONObject().put("id", "bm_preview").put("source", "brand").put("status", "done").put("pack", "logo_reveal")
        .put("aspect", "16:9").put("duration_sec", 18).put("percent", 100)
        .put("brief", b("كشف شعار «سُمّاق»", "«Summaq» logo reveal"))
        .put("video_url", "https://example.com/naje-motion.mp4").put("poster_url", "preview:1")
        .put("gif_url", "https://example.com/naje-motion.gif").put("lottie_url", "https://example.com/naje-motion.json")
    val projects get() = listOf(
        JSONObject().put("id", "bj_p3").put("brief", b("شعار عربي لمقهى اسمه «سُمّاق»", "Arabic logo for a café called «Summaq»")).put("kind", "logo").put("versions", 3).put("points", 20.9).put("cover", "preview:3").put("status", "done"),
        JSONObject().put("id", "bj_q1").put("brief", b("إعلان إنستغرام لافتتاح فرع نابلس", "Instagram ad for the Nablus branch opening")).put("kind", "ad").put("versions", 1).put("points", 18.6).put("cover", "preview:ad").put("status", "done"),
        JSONObject().put("id", "bj_r1").put("brief", b("هوية كاملة لمتجر عطور «عنبر»", "Full identity for «Anbar» perfume shop")).put("kind", "kit").put("versions", 2).put("points", 31.4).put("cover", "preview:kit").put("status", "done"))
    val uploads get() = listOf(Attachment("logo-old.png", "image/png", ByteArray(400_000)), Attachment("shop-front.jpg", "image/jpeg", ByteArray(1_200_000)), Attachment("colors.svg", "image/svg+xml", ByteArray(12_000)))
    // 15a3 preview fixtures: destination results and a check-issue list without a server.
    val resizeItems get() = brandResizePreviewItems()
    val checkResult get() = brandCheckPreviewResult()
    val socialItems get() = brandSocialPackPreviewItems()
}

@Composable fun BrandStudio(preview: Boolean, back: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = androidx.compose.ui.platform.LocalView.current
    val sub = if (preview) PreviewFlags.sub else ""
    // One Naje Brand chat = one session: header tab, the embedded studio form, the pre-job conversation and the brief in progress.
    var chatId by rememberSaveable { mutableStateOf((if (preview) null else BrandStore.lastId(ctx)) ?: BrandSessions.newId()) }   // reopening Naje Brand resumes the last conversation
    val najeComputer = rememberNajeComputerState(chatId)
    val session = remember(chatId) { BrandSessions.get(if (preview) null else ctx, chatId).also { if (preview) previewBrandSession(it, sub) } }
    var briefBusy by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf(BRAND_KINDS[0]) }
    var autoKind by remember { mutableStateOf(true) }   // t413u: type choice is optional; Naje reads it from the brief
    var input by remember { mutableStateOf(when (sub) { "upload" -> b("شعار جديد لمقهى «سُمّاق»، خذ ألوان الملف وخلّي الشعار القديم أبسط", "A new logo for «Summaq» café: take the colours from the file, simplify the old logo"); "edit" -> b("خلّي ورقة السماق أخضر غامق وكبّرها شوي", "Make the sumac leaf dark green and a bit bigger"); else -> "" }) }
    var pendingStudio by remember { mutableStateOf<JSONObject?>(null) }
    var pendingRefRoles by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    CollectImageEdits { t -> input = if (input.isBlank()) t else input.trimEnd() + "\n" + t }
    var attachments by remember { mutableStateOf(if (sub == "upload") BrandSamples.uploads else emptyList()) }
    var quote by remember { mutableStateOf<JSONObject?>(if (!preview) null else when (sub) { "upload" -> BrandSamples.withUploads; "edit" -> BrandSamples.edit; else -> BrandSamples.newLogo }) }
    var job by remember { mutableStateOf<JSONObject?>(if (sub == "gallery") BrandSamples.galleryJob else if (sub == "gallery-b") BrandSamples.galleryJobB else if (sub == "check") BrandSamples.galleryJob
        else if (sub in setOf("edit", "versions", "compare", "resize", "social", "brandify")) BrandSamples.job(3)
        else if (sub == "talk") JSONObject().put("id", "bj_talk").put("kind", "ad").put("status", "running").put("version", 1).put("brief", "إعلان لعطر «ليل»")
            .put("events", JSONArray().put(JSONObject().put("kind", "render").put("text", "يطلّع التصميم ويفحصه بعينه").put("at", 1_008L))) else null) }
    var versions by remember { mutableStateOf(if (sub in setOf("edit", "versions", "compare")) BrandSamples.versions else emptyList()) }
    var region by remember { mutableStateOf<BrandRegion?>(if (sub == "edit") BrandRegion(.30f, .16f, .40f, .30f) else null) }
    var selecting by remember { mutableStateOf(sub == "edit") }
    var showVersions by remember { mutableStateOf(sub == "versions") }
    var compare by remember { mutableStateOf<Pair<JSONObject, JSONObject>?>(if (sub == "compare") BrandSamples.versions[1] to BrandSamples.versions[2] else null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var pollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var pollTimedOut by remember { mutableStateOf(false) }
    var failedJobId by remember { mutableStateOf<String?>(null) }
    var motionJob by remember { mutableStateOf<JSONObject?>(if (sub == "motion") BrandSamples.revealJob else null) }
    var revealSheet by remember { mutableStateOf<Pair<BrandKit?, String>?>(if (sub == "reveal") brandKitPreviewSamples().first() to "logo_reveal" else null) }
    var lastFailedBrief by remember { mutableStateOf<Triple<String, List<Pair<Attachment, String?>>, JSONObject?>?>(null) }
    var lastFailedAnswer by remember { mutableStateOf<Triple<JSONObject?, String?, Boolean>?>(null) }
    // Every async answer/job is tagged with the chat it belongs to; newChat/openChat bump this so
    // late responses from the previous chat are dropped instead of polluting the new one.
    var chatEpoch by remember { mutableIntStateOf(0) }
    var projects by remember { mutableStateOf<List<JSONObject>>(if (preview) BrandSamples.projects else emptyList()) }
    var accessKnown by remember { mutableStateOf(preview) }
    val editing = job?.let { it.optString("status") == "done" && it.optBoolean("editable", true) } == true

    suspend fun reloadProjects() { runCatching { Backend.v1Get("/brand/jobs").optJSONArray("data") }.getOrNull()?.let { projects = it.objs() } }
    suspend fun loadVersions(id: String) { runCatching { Backend.v1Get("/brand/jobs/$id/versions").optJSONArray("data") }.getOrNull()?.let { versions = it.objs() } }
    /** Re-fetch the open job (15a2: after the server builds a logo pack). */
    fun refreshCurrentJob() {
        if (preview) return
        val id = job?.optString("id")?.takeIf { it.isNotBlank() && it != "null" } ?: return
        val myEpoch = chatEpoch
        scope.launch {
            val j = runCatching { normJob(Backend.v1Get("/brand/jobs/$id")) }.getOrNull() ?: return@launch
            if (myEpoch != chatEpoch) return@launch
            job = j
            loadVersions(id)
        }
    }
    fun open(id: String) = scope.launch {
        val myEpoch = chatEpoch
        if (preview) { versions.firstOrNull { it.optString("id") == id }?.let { v -> job = BrandSamples.job(v.optInt("version")) }; return@launch }
        runCatching { normJob(Backend.v1Get("/brand/jobs/$id")) }.onSuccess {
            if (myEpoch != chatEpoch) return@onSuccess
            job = it; region = null; selecting = false; loadVersions(id)
            if (it.optString("status") == "done") MediaLibrary.saveBrandJob(ctx, it)
        }.onFailure { if (myEpoch == chatEpoch) err = humanError(it) }
    }

    LaunchedEffect(Unit) {
        if (preview) return@LaunchedEffect
        // Parallel start-up: the paywall gate waits for accessKnown instead of firing on a half-loaded state.
        launch { UserTier.load() }
        launch { runCatching { BrandAccess.load() }; accessKnown = true }
        launch { BrandLogoPackFlags.load() }
        launch { BrandToolFlags.load() }
        launch { BrandMotionFlags.load() }
        launch { reloadProjects() }
    }
    val textModel = "naje-core"
    // Live quote: kind/models + every upload's type and size + (when editing) the saved project and the instruction.
    val editId = if (editing) job?.optString("id") else null
    // Smart routing: in تلقائي (and for every edit) the server's Naje Lite step reads the brief + upload thumbnails and decides
    // the job type, image strategy and upload roles (and for edits whether a new picture is needed). No keyword rules here.
    val kindParam = if (autoKind || editId != null) "auto" else kind.second
    val readyFiles = attachments.filter { !it.loading && it.error == null }
    val attachProg = remember { mutableStateMapOf<Long, Float>() }
    val attachBytes = remember { mutableStateMapOf<Long, Pair<Long, Long>>() }
    val attachUris = remember { HashMap<Long, android.net.Uri>() }
    // Thumbnails are decoded off the Main thread: a 256px JPEG per image, SVG skipped (not decodable).
    val thumbs by produceState(initialValue = JSONArray(), readyFiles) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            JSONArray(readyFiles.filter { it.isImage && it.mime != "image/svg+xml" }.mapNotNull { brandThumb(it) })
        }
    }
    val briefKey = if (kindParam == "auto") input.trim() else ""
    LaunchedEffect(kindParam, readyFiles.map { it.name to it.bytes.size }, editId, briefKey, BrandBriefApi.supported) {
        if (preview) return@LaunchedEffect
        if (BrandBriefApi.supported != false && editId == null) return@LaunchedEffect   // brief flow: the quote comes with the brief, not per keystroke
        if (kindParam == "auto" && briefKey.length < 3) { quote = null; return@LaunchedEffect }
        delay(if (kindParam == "auto") 1100 else 250)   // debounce: one cheap decision per pause, cached server-side per brief
        val body = JSONObject().put("kind", kindParam).put("model", textModel).put("image_model", brandImageModel(quote)).put("thumbs", thumbs)
            .put("files", JSONArray(readyFiles.map { JSONObject().put("name", it.name).put("mime_type", it.mime).put("bytes", it.bytes.size) }))
        if (editId != null) body.put("parent_id", editId).put("instruction", input.take(600)) else body.put("brief", input.take(1500))
        runCatching { Backend.v1("/brand/quote", body) }.onSuccess { quote = it; err = null }.onFailure { err = humanError(it) }
    }
    val decided = quote?.optJSONObject("decision")
    val shownKind = BRAND_KINDS.firstOrNull { it.second == (quote?.optString("kind")?.takeIf { k -> k.isNotBlank() && k != "null" } ?: if (autoKind) "" else kind.second) }
    fun uploadBrandBytes(id: Long, name: String, m: String, bytes: ByteArray) {
        val totalSize = bytes.size.toLong().coerceAtLeast(1L)
        attachProg[id] = 0.10f
        attachBytes[id] = 0L to totalSize
        scope.launch {
            val parent = this
            val upRes = if (preview) {
                Result.success(Backend.UploadedFile("preview:$name", null, totalSize))
            } else {
                runCatching {
                    Backend.uploadFileWithProgress(name, m, bytes, purpose = "brand") { sent, total ->
                        val frac = if (total > 0L) (0.10f + 0.90f * (sent.toFloat() / total.toFloat())).coerceIn(0.10f, 0.99f) else -1f
                        parent.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                            if (attachments.any { it.id == id && it.loading }) {
                                attachProg[id] = frac
                                attachBytes[id] = sent to total
                            }
                        }
                    }
                }
            }
            attachProg.remove(id)
            attachBytes.remove(id)
            if (attachments.none { it.id == id }) return@launch
            val uploaded = upRes.getOrNull()
            if (uploaded == null) {
                val msg = humanError(upRes.exceptionOrNull() ?: Exception("upload_failed"))
                attachments = attachments.map {
                    if (it.id == id) it.copy(bytes = bytes, loading = false, error = msg, sentBytes = 0L, totalBytes = totalSize) else it
                }
                err = msg
            } else {
                attachUris.remove(id)
                attachments = attachments.map {
                    if (it.id == id) it.copy(
                        bytes = bytes,
                        loading = false,
                        uploadedUrl = uploaded.url,
                        fileId = uploaded.fileId,
                        sentBytes = uploaded.bytes,
                        totalBytes = uploaded.bytes,
                        error = null,
                    ) else it
                }
                Haptic.confirm(view)
            }
        }
    }
    fun attachBrandUri(u: android.net.Uri, retryId: Long? = null): Boolean {
        val max = 8_000_000
        val mime = ctx.contentResolver.getType(u) ?: "application/octet-stream"
        val meta = uriMeta(ctx.contentResolver, u, u.lastPathSegment?.substringAfterLast('/') ?: "file")
        val name = meta.name.take(60)
        val m = if (mime == "application/octet-stream" && name.endsWith(".svg", true)) "image/svg+xml" else mime
        if (retryId == null && (!brandMimeOk(m) || meta.size > max)) return false
        val id = retryId ?: System.nanoTime()
        attachUris[id] = u
        val initTotal = meta.size.coerceAtLeast(0L)
        if (retryId == null) {
            attachments = attachments + Attachment(name, m, ByteArray(0), loading = true, id = id, totalBytes = initTotal)
        } else {
            attachments = attachments.map { if (it.id == id) it.copy(loading = true, error = null, sentBytes = 0L, totalBytes = initTotal) else it }
        }
        attachProg[id] = 0f
        if (initTotal > 0L) attachBytes[id] = 0L to initTotal
        Haptic.tick(view)
        scope.launch {
            val parent = this
            val gate = java.util.concurrent.atomic.AtomicLong(0)
            val got = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    readCapped(ctx.contentResolver, u, max, meta.size) { read, total ->
                        val now = android.os.SystemClock.uptimeMillis()
                        val prev = gate.get()
                        if ((now - prev >= 80 || (read >= total && total > 0)) && gate.compareAndSet(prev, now)) {
                            val f = if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) * 0.10f else 0.05f
                            parent.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                if (attachments.any { it.id == id && it.loading }) {
                                    attachProg[id] = f
                                    if (total > 0) attachBytes[id] = (read / 10L) to total
                                }
                            }
                        }
                    }
                }
            }
            val bytes = got.getOrNull()
            if (attachments.none { it.id == id }) {
                attachProg.remove(id); attachBytes.remove(id); attachUris.remove(id)
                return@launch
            }
            if (bytes == null) {
                attachProg.remove(id); attachBytes.remove(id); attachUris.remove(id)
                attachments = attachments.filterNot { it.id == id }
                err = if (got.exceptionOrNull()?.message == "big")
                    b("الملف أكبر من ٨ ميغا.", "That file is over 8 MB.")
                else b("ما قدرنا نقرأ الملف.", "Couldn't read that file.")
                return@launch
            }
            // Keep bytes on chip right away so thumbnail renders under the upload scrim while uploading
            attachments = attachments.map { if (it.id == id) it.copy(bytes = bytes, loading = true, totalBytes = bytes.size.toLong()) else it }
            uploadBrandBytes(id, name, m, bytes)
        }
        return true
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        var skipped = 0
        uris.take((6 - attachments.size).coerceAtLeast(0)).forEach { u ->
            if (!attachBrandUri(u)) skipped++
        }
        if (skipped > 0) err = b("بعض الملفات ما انقبلت: الصور PNG/JPG/WebP، أو ملفات SVG ونصوص حتى ٨ ميغا. ملفات PDF مش مدعومة هون.", "Some files were skipped: images PNG/JPG/WebP, or SVG and text files up to 8 MB. PDF is not supported here.")
    }

    // Shared chat engine: this section's conversation (user turns + Naje Lite acks); designer 'say' events come from the job.
    val talk = remember { mutableStateListOf<ConvMsg>().apply { if (!preview) addAll(session.restoredTalk); if (preview && PreviewFlags.sub == "talk") {
        val t0 = 1_000L
        add(ConvMsg("user", "بدي إعلان لعطر جديد اسمه «ليل»، ستايل فخم وهادي", t0))
        add(ConvMsg("naje", "تمام، فكرتي نبلّش بخلفية غامقة دافية وإضاءة ناعمة على القنينة، وخط عربي رفيع للاسم.", t0 + 1))
        add(ConvMsg("designer", "طلعت أول مسودة: خلفية كحلي غامق مع لمعة ذهبية خفيفة.", t0 + 3, "draft"))
        add(ConvMsg("designer", "شو رأيك باللون الكحلي؟ بحسّه فخم، بس إذا بتحب أدفى بجرّب بنّي محروق.", t0 + 4, "question"))
        add(ConvMsg("user", "حلو كتير 😍", t0 + 5)); add(ConvMsg("user", "بس خلّي الاسم أكبر شوي", t0 + 6))
        add(ConvMsg("naje", "وصلت، عم نكبّر الاسم ونخلّي الكحلي متل ما هو.", t0 + 7)) } } }
    val reacts = remember { mutableStateMapOf<String, String>().apply { if (!preview) putAll(session.restoredReacts); if (preview && PreviewFlags.sub == "talk") { put("user:1005", "❤️"); put("designer:1004", "👍") } } }
    val held = remember { mutableStateListOf<String>() }
    fun designerMsgs(j: JSONObject?): List<ConvMsg> = j?.optJSONArray("events").objs().filter { it.optString("kind") == "say" }
        .map { ConvMsg("designer", it.optString("text"), it.optLong("at"), it.optString("tone"), "designer:" + it.optLong("at")) }
    LaunchedEffect(job?.optJSONObject("reactions")?.toString()) {
        job?.optJSONObject("reactions")?.let { r ->
            r.keys().forEach { k ->
                r.optString(k).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }?.let { reacts["designer:$k"] = it }
            }
        }
    }
    fun clearPendingTalk() {
        for (idx in talk.indices) {
            val m = talk[idx]
            if (m.who == "user" && m.tone == "pending") {
                talk[idx] = m.copy(tone = null)
            }
        }
    }
    fun talkTurn(text: String, running: Boolean, jobId: String?) = scope.launch {
        val myEpoch = chatEpoch
        val u = ConvMsg("user", text, tone = if (running) "pending" else null); talk.add(u)
        if (running) {
            held.add(text)
            return@launch
        }
        val last = job?.optJSONArray("events")?.let { if (it.length() > 0) it.optJSONObject(it.length() - 1)?.optString("text") else null }
        val seen = listOfNotNull(last?.takeIf { it.isNotBlank() }, jobId?.let { BgTasks.eyes(it) }?.ifBlank { null }).joinToString("\n").take(700).ifBlank { null }
        val hist = (talk.toList() + designerMsgs(job)).sortedBy { it.at }.map { (if (it.who == "user") "user" else "assistant") to it.text }
        runCatching { Converse.turn("brand", hist.dropLast(1), listOf(text), jobId, false, seen, hold = false) }.getOrNull()?.let { t ->
            if (myEpoch != chatEpoch) return@let
            t.reaction?.let { reacts["user:${u.at}"] = it }
            if (!t.silent && t.reply.isNotBlank()) talk.add(ConvMsg("naje", stripRepeatedWelcomeBack(t.reply)))
        }
    }
    fun persistBrandNow(jobIdOverride: String? = null) {
        if (preview) return
        val jid = jobIdOverride?.takeIf { it.isNotBlank() } ?: job?.optString("id")?.takeIf { it.isNotBlank() } ?: session.restoredJobId
        if (!jid.isNullOrBlank()) session.restoredJobId = jid
        val json = BrandStore.snapshot(session, talk.toList(), reacts.toMap(), jid)
        scope.launch(kotlinx.coroutines.Dispatchers.IO) { BrandStore.write(ctx, chatId, json) }
    }
    fun poll(id: String): kotlinx.coroutines.Job {
        pollJob?.cancel()
        if (id.isBlank()) {
            busy = false
            pollTimedOut = false
            err = b("ما قدرنا نتابع المهمة. ابعت طلبك مرة ثانية.", "Couldn't track the job. Please send your request again.")
            return scope.launch {}
        }
        pollTimedOut = false
        failedJobId = null
        err = null
        session.restoredJobId = id
        persistBrandNow(id)
        val myEpoch = chatEpoch
        val launched = scope.launch {
            var consecutiveErrors = 0
            val startedAt = System.currentTimeMillis()
            var lastProgressAt = startedAt
            var lastSig = ""
            try {
                while (true) {
                    delay(2500)
                    if (myEpoch != chatEpoch) return@launch
                    val fetch = runCatching { Backend.v1Get("/brand/jobs/$id") }
                    val fetchEx = fetch.exceptionOrNull()
                    if (fetchEx is kotlinx.coroutines.CancellationException) throw fetchEx
                    val rawJ = fetch.getOrNull()
                    if (rawJ == null) {
                        val ex = fetchEx
                        val code = (ex as? ApiError)?.code ?: 0
                        consecutiveErrors++
                        val fatal = code in setOf(401, 403, 404, 410)
                        if (fatal || consecutiveErrors >= 6) {
                            BgTasks.finish(id, "failed")
                            pollTimedOut = !fatal
                            failedJobId = if (fatal) null else id
                            err = if (fatal) humanError(ex ?: Exception("brand_error"))
                                else b("انقطع الاتصال أثناء التصميم. اضغط إعادة المحاولة للمتابعة أو اكتب رسالة جديدة.", "Lost connection while designing. Tap Retry to resume or send a new message.")
                            clearPendingTalk(); held.clear()
                            break
                        }
                        continue
                    }
                    consecutiveErrors = 0
                    val j = normJob(rawJ)
                    job = j
                    val evList = j.optJSONArray("events").objs()
                    val sig = "${j.optString("status")}|${evList.size}|${j.optLong("updated_at")}|${j.optJSONArray("outputs")?.length() ?: 0}|${j.optJSONArray("files")?.length() ?: 0}"
                    if (sig != lastSig) {
                        lastSig = sig
                        lastProgressAt = System.currentTimeMillis()
                    }
                    // t416u: the designer's own live events feed the shared background-task dock.
                    BgTasks.update(id, evList.filter { it.optString("kind") != "say" }.map { it.optString("text") })
                    val st = j.optString("status")
                    if (st == "running") {
                        val now = System.currentTimeMillis()
                        if (now - lastProgressAt > 180_000L || now - startedAt > 720_000L) {
                            BgTasks.finish(id, "failed")
                            pollTimedOut = true
                            failedJobId = id
                            err = b("أخذ التصميم وقتاً أطول من المتوقع وتوقّفت المتابعة. اضغط إعادة المحاولة أو اكتب رسالة جديدة.", "Design took too long and stopped updating. Tap Retry to check again or send a new message.")
                            clearPendingTalk(); held.clear()
                            break
                        }
                        continue
                    }
                    val endStatus = when (st) { "done" -> "done"; "cancelled" -> "cancelled"; else -> "failed" }
                    BgTasks.finish(id, endStatus)
                    val pending0 = held.joinToString("\n").trim()
                    held.clear()
                    clearPendingTalk()
                    if (st == "done") {
                        pollTimedOut = false
                        failedJobId = null
                        if (!preview) MediaLibrary.saveBrandJob(ctx, j)
                        if (pending0.isBlank()) {
                            val hist = (talk.toList() + designerMsgs(j)).sortedBy { it.at }.map { (if (it.who == "user") "user" else "assistant") to it.text }
                            val summary = j.optString("note").ifBlank { j.optString("brief") }.take(300)
                            val turn = runCatching { Converse.turn("brand", hist, listOf(summary.ifBlank { "done" }), status = "done", hold = true, pending = null, statusLine = summary) }.getOrNull()
                            if (turn?.silent != true && turn?.reply?.isNotBlank() == true) talk.add(ConvMsg("naje", stripRepeatedWelcomeBack(turn.reply)))
                        }
                        val pending = listOf(pending0, held.joinToString("\n").trim()).filter { it.isNotBlank() }.joinToString("\n")
                        held.clear()
                        if (pending.isNotBlank() && !preview) {
                            // Never start a paid edit silently from held chat: hand the notes back
                            // for an explicit review + Send, so plain chatter is never billed.
                            input = brandMergePending(input, pending)
                            talk.add(ConvMsg("naje", b("خلص التصميم! جهّزت ملاحظتك بصندوق الإرسال — اضغط إرسال لو بدك أطبّقها كتعديل.", "Design is ready! Your note is in the box — tap Send to apply it as an edit.")))
                        }
                    } else if (st == "failed" || st == "error") {
                        failedJobId = id
                        val rawErr = j.optString("error").takeIf { it.isNotBlank() && it != "null" }
                        err = rawErr?.let { safeBrandError(it) }
                            ?: b("توقّف التصميم قبل ما يكتمل. اضغط إعادة المحاولة أو اكتب رسالة جديدة.", "The design stopped before finishing. Tap Retry or send a new message.")
                    }
                    reloadProjects(); loadVersions(id)
                    break
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                BgTasks.finish(id, "failed")
                failedJobId = id
                err = humanError(t)
            } finally {
                // Only the currently-tracked poll may drop busy: a cancelled older poll must not
                // clear the state of a newer job started via trackChildJob/ON_START/resume.
                val me = coroutineContext[kotlinx.coroutines.Job]
                if (me != null && pollJob === me) {
                    pollJob = null
                    busy = false
                    clearPendingTalk()
                }
            }
        }
        pollJob = launched
        return launched
    }
    /** Old quote → jobs flow (edits, and servers without /v1/brand/brief). [echo] = also add the user line to the job thread. */
    fun startLegacy(text: String, files: List<Attachment>, echo: Boolean) {
        if (busy || briefBusy) return
        if (!BrandAccess.allowed) { PayGate.show = true; return }
        val myEpoch = chatEpoch
        val idemKey = newBrandIdemKey("legacy")
        busy = true; err = null; pollTimedOut = false; failedJobId = null
        // Snapshot Main-state reads before leaving the Main thread.
        val quoteNow = quote
        val kindNow = kindParam
        val imgModelNow = brandImageModel(quote)
        val editIdNow = editId
        val regionNow = region
        val computerNow = najeComputer.enabled
        val jobBriefNow = job?.optString("brief")
        val jobVersionNow = job?.optInt("version", 1) ?: 0
        scope.launch {
            // Heavy image work off the Main thread; reuse already-uploaded files instead of
            // re-sending them as Base64 (avoids ANR/OOM and 413 on large attachments).
            val heavy = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val th = JSONArray(files.filter { it.isImage && it.mime != "image/svg+xml" }.mapNotNull { brandThumb(it) })
                val arr = JSONArray(files.map { a ->
                    JSONObject().put("name", a.name).put("mime_type", a.mime).apply {
                        if (!a.fileId.isNullOrBlank()) put("file_id", a.fileId) else put("data", a.b64())
                        if (!a.uploadedUrl.isNullOrBlank()) put("url", a.uploadedUrl)
                    }
                })
                th to arr
            }
            if (myEpoch != chatEpoch) return@launch
            val body = JSONObject().put("brief", text).put("kind", kindNow).put("model", textModel).put("image_model", imgModelNow).put("thumbs", heavy.first)
                .put("files", heavy.second)
                .put("idempotency_key", idemKey).put("idempotencyKey", idemKey)
            quoteNow?.optDouble("max_points")?.takeIf { !it.isNaN() }?.let { body.put("max_points", it) }
            editIdNow?.let { body.put("parent_id", it); regionNow?.let { r -> body.put("region", r.json()) } }
            if (computerNow) body.put("najeComputer", true)
            runCatching { Backend.v1("/brand/jobs", body) }
                .onSuccess { j ->
                    if (myEpoch != chatEpoch) return@onSuccess
                    val jid = j.optString("id").takeIf { it.isNotBlank() && it != "null" }
                    if (jid == null) {
                        busy = false
                        err = b("ما قدرنا نبدأ التصميم. جرّب مرة ثانية.", "Couldn't start the design. Try again.")
                        return@onSuccess
                    }
                    job = JSONObject().put("id", jid).put("status", "running").put("brief", jobBriefNow?.takeIf { editIdNow != null } ?: text)
                        .put("instruction", if (editIdNow != null) text else JSONObject.NULL).put("version", jobVersionNow + if (editIdNow != null) 1 else 0).put("events", JSONArray())
                        .apply { extractComputerSessionId(j)?.let { put("computerSessionId", it) } }
                    input = ""; attachments = emptyList(); region = null; selecting = false
                    WorkLive.begin(jid)
                    BgTasks.start(jid, "brand", text, stop = { Backend.v1("/brand/jobs/$jid/cancel") })
                    poll(jid); if (echo) talkTurn(text, false, jid)
                }
                .onFailure {
                    if (myEpoch != chatEpoch) return@onFailure
                    busy = false
                    err = if ((it as? ApiError)?.errorCode == "quote_changed") b("تغيّر السعر لأن الطلب تغيّر. راجع التقدير الجديد وابعث مرة ثانية.", "The price changed with the request. Check the new estimate and send again.") else humanError(it)
                    if ((it as? ApiError)?.errorCode == "quote_changed") quote = null
                }
        }
    }

    fun newChat() {
        session.restoredTalk = talk.toList(); session.restoredReacts = reacts.toMap()
        chatEpoch++
        pollJob?.cancel(); pollJob = null
        BrandSessions.drop(chatId); chatId = BrandSessions.newId(); if (!preview) BrandStore.clearLast(ctx)
        job = null; versions = emptyList(); region = null; selecting = false; input = ""; attachments = emptyList(); pendingStudio = null; pendingRefRoles = emptyMap(); quote = null; err = null
        busy = false; briefBusy = false; pollTimedOut = false; failedJobId = null; lastFailedBrief = null; lastFailedAnswer = null
        talk.clear(); reacts.clear(); held.clear()
        attachProg.clear(); attachBytes.clear(); attachUris.clear()
        motionJob = null; revealSheet = null
        if (!preview) scope.launch { reloadProjects() }
    }

    var showPast by remember { mutableStateOf(false) }; var askClear by remember { mutableStateOf(false) }
    var pastList by remember { mutableStateOf<List<BrandStore.Entry>>(emptyList()) }
    fun openChat(id: String) {
        if (id == chatId) return
        session.restoredTalk = talk.toList(); session.restoredReacts = reacts.toMap()
        chatEpoch++
        pollJob?.cancel(); pollJob = null
        val s2 = BrandSessions.get(ctx, id)
        job = null; versions = emptyList(); region = null; selecting = false; input = ""; attachments = emptyList(); pendingStudio = null; pendingRefRoles = emptyMap(); quote = null; err = null
        busy = false; briefBusy = false; pollTimedOut = false; failedJobId = null; lastFailedBrief = null; lastFailedAnswer = null
        talk.clear(); reacts.clear(); held.clear(); talk.addAll(s2.restoredTalk); reacts.putAll(s2.restoredReacts)
        attachProg.clear(); attachBytes.clear(); attachUris.clear()
        motionJob = null; revealSheet = null
        chatId = id
    }
    fun clearChat() { val old = chatId; newChat(); if (!preview) BrandStore.delete(ctx, old) }
    // Owner note: Brand chats are listed in the side drawer; tapping one opens that exact conversation here.
    // From the drawer history: open that exact chat on its chat tab (not the studio form).
    var fromHistory by remember { mutableStateOf(false) }
    LaunchedEffect(BrandOpen.pending) { BrandOpen.pending?.let { id -> BrandOpen.pending = null; fromHistory = true; if (id != chatId) openChat(id) else session.tab = "chat" } }
    LaunchedEffect(chatId, fromHistory) { if (fromHistory) { session.tab = "chat"; fromHistory = false } }

    // ── Brief loop: Core decides what it needs, Lite asks the user, answers go back until status = ready ──
    fun applyBrief(br: BriefState) {
        session.brief = br
        br.reaction?.let { e -> session.feed.filterIsInstance<BrandFeed.UserMsg>().lastOrNull()?.reaction = e }   // Naje's emoji tapback on the user's latest message
        session.feed.filterIsInstance<BrandFeed.Ready>().forEach { it.stale = true }
        // Owner 12/07: when the reply text is just the first question (server falls back to next[0].text), show it once — as the question card.
        val norm = { t: String -> t.trim().trimEnd('؟', '?', '.', '!', '،').replace(Regex("\\s+"), " ") }
        val replyIsQuestion = br.status != "ready" && br.message.isNotBlank() && br.questions.any { norm(it.text) == norm(br.message) }
        // A reply that ends with the question text drops that repeated sentence (the card already shows it).
        val shownReply = if (replyIsQuestion || br.status == "ready") (if (replyIsQuestion) "" else br.message) else
            br.questions.fold(br.message) { acc, q -> if (q.text.length > 12 && acc.contains(q.text.trim())) acc.replace(q.text.trim(), "").trim() else acc }
        if (shownReply.isNotBlank() || br.computerSessionId != null) session.feed.add(BrandFeed.Lite(shownReply, computerSessionId = br.computerSessionId, cost = br.costPoints))
        if (br.status == "ready") { quote = br.quote ?: quote; session.feed.add(BrandFeed.Ready(br.summary.ifBlank { session.briefText }, br.quote)) }
        else if (br.questions.isNotEmpty()) session.feed.add(BrandFeed.Ask(br.questions))
        else if (br.message.isBlank() && br.computerSessionId == null) session.feed.add(BrandFeed.Lite(b("وصلني. احكيلي أكثر عن التصميم اللي بدك ياه.", "Got it. Tell me more about the design you want.")))
    }
    fun beginBrief(text: String, files: List<Pair<Attachment, String?>>, studio: JSONObject?, bubble: BrandFeed?) {
        val myEpoch = chatEpoch
        session.feed.filterIsInstance<BrandFeed.Ask>().forEach { it.answered = true }
        session.feed.filterIsInstance<BrandFeed.Ready>().forEach { it.stale = true }
        bubble?.let { session.feed.add(it) }
        session.briefText = text; session.brief = null
        input = ""; attachments = emptyList(); err = null; briefBusy = true; lastFailedBrief = null; lastFailedAnswer = null; pollTimedOut = false
        val atts = JSONArray(files.map { (a, role) ->
            JSONObject().put("name", a.name).put("mime", a.mime).put("mime_type", a.mime).also { o ->
                if (!a.fileId.isNullOrBlank()) o.put("file_id", a.fileId)
                if (!a.uploadedUrl.isNullOrBlank()) o.put("url", a.uploadedUrl)
                if (a.fileId.isNullOrBlank()) o.put("data", a.dataUrl())
                role?.let { o.put("role", it) }
            }
        })
        val briefTaskId = "brand-brief-${System.currentTimeMillis()}"
        WorkLive.begin(briefTaskId)
        BgTasks.start(briefTaskId, "brand", text.take(140))
        BgTasks.update(briefTaskId, listOf(b("عم أجهّز طلبك…", "Preparing your brief…")))
        scope.launch {
            var endStatus = "done"
            try {
                runCatching { kotlinx.coroutines.withTimeout(90_000L) { BrandBriefApi.start(chatId, text, atts, studio, textModel, brandImageModel(null), najeComputer = najeComputer.enabled) } }
                    .onSuccess { if (myEpoch == chatEpoch) { lastFailedBrief = null; applyBrief(it) } }
                    .onFailure { e ->
                        if (e is kotlinx.coroutines.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                        if (myEpoch != chatEpoch) return@onFailure
                        if (e is BrandBriefApi.Unsupported) startLegacy(text, files.map { it.first }, echo = false)   // older server: keep the old quote → jobs flow
                        else {
                            endStatus = "failed"
                            lastFailedBrief = Triple(text, files, studio)
                            err = if (e is kotlinx.coroutines.TimeoutCancellationException) b("انتهت مهلة تجهيز الطلب. اضغط إعادة المحاولة أو اكتب رسالة جديدة.", "Request preparation timed out. Tap Retry or send a new message.") else humanError(e)
                            session.feed.add(BrandFeed.Note(b("ما قدرت أجهّز الطلب. اضغط إعادة المحاولة أو ابعته كمان مرة.", "I couldn't prepare the request. Tap Retry or send it again.")))
                        }
                    }
            } finally {
                BgTasks.finish(briefTaskId, endStatus)
                if (myEpoch == chatEpoch) briefBusy = false
            }
        }
    }
    fun sendAnswer(answers: JSONObject?, text: String?, skip: Boolean = false) {
        val id = session.brief?.id ?: return
        val myEpoch = chatEpoch
        briefBusy = true; err = null
        val briefTaskId = "brand-brief-${System.currentTimeMillis()}"
        WorkLive.begin(briefTaskId)
        BgTasks.start(briefTaskId, "brand", (text ?: session.briefText).take(140).ifBlank { b("تجهيز الطلب", "Preparing brief") })
        BgTasks.update(briefTaskId, listOf(b("عم أجهّز طلبك…", "Preparing your brief…")))
        scope.launch {
            var endStatus = "done"
            try {
                runCatching { kotlinx.coroutines.withTimeout(90_000L) { BrandBriefApi.answer(id, chatId, answers, text, skip, najeComputer = najeComputer.enabled) } }
                    .onSuccess { if (myEpoch == chatEpoch) { lastFailedAnswer = null; applyBrief(it) } }
                    .onFailure { e ->
                        if (e is kotlinx.coroutines.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                        if (myEpoch != chatEpoch) return@onFailure
                        endStatus = "failed"
                        err = if (e is kotlinx.coroutines.TimeoutCancellationException) b("انتهت مهلة الرد. ابعت جوابك مرة ثانية.", "Response timed out. Please send your answer again.") else humanError(e)
                        if ((e as? ApiError)?.code in setOf(404, 410)) { session.brief = null; session.feed.add(BrandFeed.Note(b("انتهت جلسة الأسئلة. ابعت طلبك من جديد.", "That question session expired. Send your request again."))) }
                        else lastFailedAnswer = Triple(answers, text, skip)
                    }
            } finally {
                BgTasks.finish(briefTaskId, endStatus)
                if (myEpoch == chatEpoch) briefBusy = false
            }
        }
    }
    fun submitAsk(ask: BrandFeed.Ask, delegate: Boolean) {
        if (briefBusy) return
        val (ans, chips) = if (delegate) JSONObject() to emptyList() else ask.collect()
        val said = if (delegate) b("قرّر إنت عني بالأنسب.", "You decide, whatever fits best.") else null
        ask.answered = true
        session.feed.add(BrandFeed.UserAnswer(chips, said.orEmpty()))
        sendAnswer(ans, said, skip = delegate)
    }
    fun answerWithText(text: String) {
        val ask = session.feed.filterIsInstance<BrandFeed.Ask>().lastOrNull { !it.answered }
        val ans = ask?.takeIf { it.hasAnswer() }?.collect()?.first
        ask?.answered = true
        session.feed.filterIsInstance<BrandFeed.Ready>().forEach { it.stale = true }
        session.feed.add(BrandFeed.UserText(text)); input = ""
        sendAnswer(ans, text)
    }
    fun confirmBrief(r: BrandFeed.Ready) {
        val br = session.brief ?: return
        if (busy || r.started || r.jobId != null) return
        if (!BrandAccess.allowed) { PayGate.show = true; return }
        val myEpoch = chatEpoch
        // One key per user confirm: network retries share it, a fresh confirm mints a new one.
        val idemKey = newBrandIdemKey("confirm-${br.id}")
        r.started = true; busy = true; err = null
        val label = session.briefText.ifBlank { br.summary }
        scope.launch {
            var q = r.quote ?: br.quote
            var res: Result<JSONObject>? = null
            for (attempt in 0 until 3) {
                // Contract: POST /brand/jobs {brief_id, max_points}. 409 = brief_busy (retry), quote_changed (re-quote) or brief_not_ready.
                val body = JSONObject().put("brief_id", br.id).put("chat_id", chatId)
                    .put("idempotency_key", idemKey).put("idempotencyKey", idemKey)
                q?.optDouble("max_points")?.takeIf { !it.isNaN() }?.let { body.put("max_points", it) }
                if (najeComputer.enabled) body.put("najeComputer", true)
                res = runCatching { Backend.v1("/brand/jobs", body) }
                val e = res.exceptionOrNull() as? ApiError
                if (e?.code != 409) break
                if (attempt == 2) break   // last attempt: surface the 409 instead of a pointless wait + re-quote
                delay(1200L * (attempt + 1))
                val nq = runCatching { Backend.v1("/brand/quote", JSONObject().put("brief_id", br.id)) }.getOrNull()
                val oldMax = q?.optDouble("max_points") ?: Double.NaN; val newMax = nq?.optDouble("max_points") ?: Double.NaN
                if (nq != null && brandShouldReshowEstimate(oldMax, newMax)) {
                    // Price moved up (or the old baseline is gone): never start silently — show the new estimate for a fresh confirm.
                    if (myEpoch != chatEpoch) return@launch
                    r.stale = true; r.started = false; busy = false; quote = nq; session.brief = br.copy(quote = nq)
                    session.feed.add(BrandFeed.Note(b("تغيّر السعر شوي لأن الطلب اتحدّث. هاد التقدير الجديد:", "The price moved slightly. Here is the new estimate:")))
                    session.feed.add(BrandFeed.Ready(br.summary, nq)); return@launch
                }
                if (nq != null) q = nq
            }
            if (myEpoch != chatEpoch) return@launch
            res?.onSuccess { j ->
                val jid = j.optString("id").takeIf { it.isNotBlank() && it != "null" }
                if (jid == null) {
                    r.started = false; busy = false
                    err = b("ما قدرنا نبدأ التصميم. جرّب مرة ثانية.", "Couldn't start the design. Try again.")
                    return@onSuccess
                }
                r.jobId = jid
                job = JSONObject().put("id", jid).put("status", "running").put("brief", label).put("instruction", JSONObject.NULL).put("version", 1).put("events", JSONArray())
                    .apply { extractComputerSessionId(j)?.let { put("computerSessionId", it) } }
                session.brief = null; quote = null; region = null; selecting = false
                WorkLive.begin(jid)
                BgTasks.start(jid, "brand", label.take(140), stop = { Backend.v1("/brand/jobs/$jid/cancel") })
                poll(jid)
            }?.onFailure {
                r.started = false; busy = false
                err = humanError(it)
            } ?: run {
                r.started = false; busy = false
            }
        }
    }
    /** Format all embedded Creative studio details into a readable draft for the Brand chat composer (no auto-send). */
    fun formatStudioDraft(studio: JSONObject): String {
        val lines = ArrayList<String>()
        val mode = studio.optString("mode")
        if (mode.isNotBlank()) lines.add(b("النوع: ", "Type: ") + creativeModeLabel(ctx, mode))
        creativeFormatLabel(ctx, mode, studio.optString(if (mode == "logo") "logo_format" else "identity_format"))
            ?.takeIf { it.isNotBlank() }?.let { lines.add(b("الصيغة: ", "Format: ") + it) }
        studio.optString("entity_type").takeIf { it.isNotBlank() }?.let {
            lines.add(b("الجهة: ", "Entity: ") + WebData.t(ctx, "creative.entity.$it", it))
        }
        studio.optString("logo_name").takeIf { it.isNotBlank() }?.let {
            lines.add(b("اسم العلامة: ", "Brand name: ") + it)
        }
        studio.optJSONArray("field_labels").objs().forEach { f ->
            val lbl = f.optString("label").trim()
            val v = f.optString("value").trim()
            if (lbl.isNotBlank() && v.isNotBlank()) lines.add("$lbl: $v")
        }
        val traitsArr = studio.optJSONArray("traits")
        if (traitsArr != null && traitsArr.length() > 0) {
            val tList = (0 until traitsArr.length()).mapNotNull { traitsArr.optString(it).takeIf { s -> s.isNotBlank() } }
            if (tList.isNotEmpty()) lines.add(b("السمات: ", "Traits: ") + tList.joinToString(if (Lang.en) ", " else "، "))
        }
        studio.optString("other_trait").takeIf { it.isNotBlank() }?.let {
            lines.add(b("سمات إضافية: ", "Additional traits: ") + it)
        }
        val rawPrompt = studio.optString("prompt").trim()
        if (rawPrompt.isNotBlank() && lines.none { it.contains(rawPrompt) }) {
            lines.add(rawPrompt)
        }
        return lines.joinToString("\n").trim()
    }

    /** Embedded Creative «إنشاء» button pushes all details (images + texts) into the Brand chat composer for review (no auto-send). */
    fun onStudioGenerate(studio: JSONObject, images: List<Triple<String, String, String>>) {
        val draft = formatStudioDraft(studio)
        if (draft.isNotBlank()) {
            input = if (input.isBlank()) draft else (input.trimEnd() + "\n\n" + draft)
        }
        pendingStudio = studio
        session.tab = "chat"
        ComposerFocus.request()
        android.widget.Toast.makeText(
            ctx,
            b("تم نقل التفاصيل والصور لصندوق الدردشة — راجعها واضغط إرسال", "Details and images added to composer — review and send"),
            android.widget.Toast.LENGTH_SHORT,
        ).show()
        if (images.isEmpty()) return
        scope.launch {
            // Base64 decode off the Main thread; composer state updates back on Main.
            val decoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                images.mapNotNull { (name, data, role) ->
                    runCatching {
                        val mime = Regex("^data:([^;]+);base64,").find(data)?.groupValues?.getOrNull(1) ?: "image/jpeg"
                        val bytes = android.util.Base64.decode(data.substringAfter(","), 0)
                        Attachment(name.take(60), mime, bytes, loading = false) to role
                    }.getOrNull()
                }
            }
            if (decoded.isNotEmpty()) {
                val existingNames = attachments.map { it.name }.toSet()
                val slots = (6 - attachments.size).coerceAtLeast(0)
                val toAdd = decoded.map { it.first }.filter { it.name !in existingNames }.take(slots).map {
                    it.copy(loading = !preview, totalBytes = it.bytes.size.toLong())
                }
                attachments = attachments + toAdd
                pendingRefRoles = pendingRefRoles + decoded.associate { it.first.name to it.second }
                if (!preview) {
                    toAdd.forEach { a -> uploadBrandBytes(a.id, a.name, a.mime, a.bytes) }
                }
            }
        }
    }
    fun send() {
        val text = input.trim()
        if (preview) return
        if (!BrandAccess.allowed) {
            // Access flags may still be loading (or failed silently): reload once before paywalling a paying user.
            if (!accessKnown) {
                scope.launch {
                    runCatching { UserTier.load() }
                    runCatching { BrandAccess.load() }
                    accessKnown = true
                    if (!BrandAccess.allowed) PayGate.show = true else send()
                }
                return
            }
            PayGate.show = true; return
        }
        // Several messages in a row while the designer works: each is steering for the running job (not a restart).
        if (busy && job?.optString("status") == "running" && text.isNotEmpty()) { input = ""; talkTurn(text, true, job?.optString("id")); return }
        if (briefBusy || busy) return
        if (attachments.any { it.loading }) {
            err = b("انتظر حتى يكتمل رفع الملفات.", "Please wait until all uploads finish.")
            return
        }
        if (attachments.any { it.error != null }) {
            err = b("بعض الملفات فشل رفعها. اضغط عليها لإعادة الرفع أو احذفها.", "Some files failed to upload. Tap to retry or remove them.")
            return
        }
        val files = readyFiles
        val studioMeta = pendingStudio
        val roleMap = pendingRefRoles
        if (editId != null || BrandBriefApi.supported == false) {
            if (text.length < 3) return
            pendingStudio = null; pendingRefRoles = emptyMap()
            startLegacy(text, files, echo = true); return
        }
        if (session.brief != null && files.isEmpty() && studioMeta == null) { if (text.isNotEmpty()) answerWithText(text); return }
        if (text.length < 3) return
        val myEpoch = chatEpoch
        briefBusy = true
        pendingStudio = null; pendingRefRoles = emptyMap()
        val withRoles = files.map { it to roleMap[it.name] }
        val metaForBody = studioMeta?.apply { put("prompt", text) }
        val fileNames = files.filter { !it.isImage || it.mime == "image/svg+xml" }.map { it.name }
        scope.launch {
            // JPEG downscale off the Main thread; composer state updates back on Main.
            val thumbsBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                files.filter { it.isImage && it.mime != "image/svg+xml" }.map { shrinkThumb(it.bytes) }
            }
            if (myEpoch != chatEpoch) return@launch
            beginBrief(text, withRoles, metaForBody, BrandFeed.UserText(text, thumbsBytes, fileNames))
        }
    }

    /** Starter and suggestion cards send at once. Preview and a busy designer do not fill the box. */
    fun sendStarter(raw: String) {
        val text = raw.trim()
        if (preview || text.length < 3 || briefBusy || busy) return
        if (attachments.any { it.loading || it.error != null }) return
        input = text
        send()
    }

    // Save the whole conversation (feed, job thread, reactions, job id) whenever it changes; restore the job by id on reopen.
    val saveSig = listOf(session.feed.size, session.feed.sumOf { (if (it is BrandFeed.Ask && it.answered) 1 else 0) + (if (it is BrandFeed.Ready && it.stale) 2 else 0) + (if (it is BrandFeed.Ready && it.started) 4 else 0) + ((it as? BrandFeed.Ready)?.jobId?.hashCode() ?: 0) + ((it as? BrandFeed.UserMsg)?.reaction?.hashCode() ?: 0) },
        talk.size, reacts.toMap().hashCode(), job?.optString("id"), session.brief?.id).joinToString("|")
    LaunchedEffect(saveSig) {
        if (preview || (session.feed.isEmpty() && job == null && talk.isEmpty())) return@LaunchedEffect
        val json = BrandStore.snapshot(session, talk.toList(), reacts.toMap(), job?.optString("id")?.takeIf { it.isNotBlank() })
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { BrandStore.write(ctx, chatId, json) }
    }
    fun retryBrandWork() {
        if (briefBusy || busy) return
        val fBrief = lastFailedBrief
        val fAns = lastFailedAnswer
        val fJob = failedJobId ?: job?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
        when {
            fBrief != null -> {
                lastFailedBrief = null
                beginBrief(fBrief.first, fBrief.second, fBrief.third, bubble = null)
            }
            fAns != null -> {
                // A locked Ask bubble stays as-is: just resend the same answer, no duplicate bubble.
                lastFailedAnswer = null
                sendAnswer(fAns.first, fAns.second, fAns.third)
            }
            pollTimedOut && fJob != null -> {
                busy = true; err = null; pollTimedOut = false
                BgTasks.start(fJob, "brand", job?.optString("brief").orEmpty().ifBlank { session.briefText }.take(140), stop = { Backend.v1("/brand/jobs/$fJob/cancel") })
                poll(fJob)
            }
            fJob != null && job == null -> {
                busy = true; err = null; pollTimedOut = false
                scope.launch {
                    val fetched = runCatching { normJob(Backend.v1Get("/brand/jobs/$fJob")) }.getOrNull()
                    if (fetched == null) {
                        busy = false
                        err = b("لسا ما قدرنا نتصل بالمهمة. جرّب كمان مرة أو اكتب رسالة جديدة.", "Still couldn't reach that job. Try again or send a new message.")
                        return@launch
                    }
                    job = fetched; loadVersions(fJob)
                    if (fetched.optString("status") == "running") {
                        WorkLive.begin(fJob)
                        BgTasks.start(fJob, "brand", fetched.optString("brief").take(140), stop = { Backend.v1("/brand/jobs/$fJob/cancel") })
                        poll(fJob)
                    } else {
                        busy = false
                        failedJobId = if (fetched.optString("status") == "failed") fJob else null
                    }
                }
            }
            job?.optString("status") in setOf("failed", "error", "cancelled") -> {
                val retryPrompt = job?.optString("instruction")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: job?.optString("brief")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: session.briefText.takeIf { it.isNotBlank() }
                if (!retryPrompt.isNullOrBlank()) {
                    err = null; failedJobId = null; pollTimedOut = false
                    startLegacy(retryPrompt, emptyList(), echo = false)
                }
            }
        }
    }

    LaunchedEffect(chatId) {
        // Resume after the screen/process was recreated: re-ask the server where the job is, then restore (poll) or clear the «started» state.
        if (preview) return@LaunchedEffect
        val existingId = job?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
        if (existingId != null) {
            if (job?.optString("status") == "running" && pollJob?.isActive != true) {
                busy = true
                WorkLive.begin(existingId)
                BgTasks.start(existingId, "brand", job?.optString("brief").orEmpty().take(140), stop = { Backend.v1("/brand/jobs/$existingId/cancel") })
                poll(existingId)
            }
            return@LaunchedEffect
        }
        val jid = session.restoredJobId
        fun clearStarted() { session.feed.filterIsInstance<BrandFeed.Ready>().forEach { it.started = false }; busy = false }
        if (jid == null) { if (!briefBusy) clearStarted(); return@LaunchedEffect }
        var j: JSONObject? = null
        for (attempt in 0 until 4) { j = runCatching { normJob(Backend.v1Get("/brand/jobs/$jid")) }.getOrNull(); if (j != null) break; delay(1500) }
        if (j == null) {
            // Job state unknown (offline): keep the persisted started/jobId so «start» stays off; Retry resumes via failedJobId.
            busy = false
            failedJobId = jid
            err = b("ما قدرنا نسترجع حالة التصميم. اضغط إعادة المحاولة للمتابعة.", "Couldn't restore design status. Tap Retry to resume.")
            return@LaunchedEffect
        }
        job = j; loadVersions(jid)
        if (j.optString("status") == "running") {
            busy = true; WorkLive.begin(jid); BgTasks.start(jid, "brand", j.optString("brief").take(140), stop = { Backend.v1("/brand/jobs/$jid/cancel") })
            poll(jid)
        } else {
            clearStarted()
            if (j.optString("status") == "done") MediaLibrary.saveBrandJob(ctx, j)
            if (j.optString("status") == "failed") failedJobId = jid
        }
    }
    // Resume polling automatically whenever the app returns from background while a Brand job is still running.
    val brandLifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(brandLifecycle, chatId) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_START && !preview) {
                val jid = job?.optString("id")?.takeIf { it.isNotBlank() && it != "null" } ?: session.restoredJobId
                val st = job?.optString("status")
                if (jid != null && (st == "running" || (job == null && failedJobId == jid)) && pollJob?.isActive != true) {
                    busy = true; pollTimedOut = false; err = null
                    BgTasks.start(jid, "brand", job?.optString("brief").orEmpty().ifBlank { session.briefText }.take(140), stop = { Backend.v1("/brand/jobs/$jid/cancel") })
                    poll(jid)
                }
            }
        }
        brandLifecycle.lifecycle.addObserver(obs)
        onDispose { brandLifecycle.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(job?.optString("id")) { job?.optString("id")?.takeIf { it.isNotBlank() }?.let { session.restoredJobId = it } }

    /** Opens a child job produced by resize / check-fix / social pack / brandify and reuses the normal result + progress UI. */
    fun trackChildJob(id: String) {
        if (id.isBlank() || id == "null") return
        val myEpoch = chatEpoch
        scope.launch {
            val fetched = runCatching { normJob(Backend.v1Get("/brand/jobs/$id")) }.getOrNull()
            if (myEpoch != chatEpoch) return@launch
            if (fetched == null) {
                err = b("ما قدرنا نفتح الطلب الجديد. جرّب مرة ثانية.", "Couldn't open the new job. Try again.")
                return@launch
            }
            job = fetched; region = null; selecting = false; loadVersions(id)
            if (fetched.optString("status") == "running") {
                busy = true; pollTimedOut = false; err = null
                WorkLive.begin(id)
                BgTasks.start(id, "brand", fetched.optString("brief").take(140), stop = { Backend.v1("/brand/jobs/$id/cancel") })
                poll(id)
            } else {
                busy = false
                if (fetched.optString("status") == "done") MediaLibrary.saveBrandJob(ctx, fetched)
                reloadProjects()
            }
        }
    }

    val cur = job
    val listState = rememberLazyListState()
    val tail = listOf(session.feed.size, briefBusy, cur?.optString("id"), cur?.optString("status"), cur?.optJSONArray("events")?.length(), talk.size, motionJob?.optString("id")).joinToString("|")
    LaunchedEffect(tail, session.tab) {
        if (session.tab != "chat" || (session.feed.isEmpty() && cur == null && motionJob == null)) return@LaunchedEffect
        delay(80)   // let the new item measure, then glide to the very bottom (item top first, then the remainder)
        val last = listState.layoutInfo.totalItemsCount - 1
        if (last >= 0) runCatching { listState.animateScrollToItem(last); if (listState.canScrollForward) listState.animateScrollBy(100000f, androidx.compose.animation.core.tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    }
    val hasChat = session.feed.isNotEmpty() || cur != null
    Box(Modifier.fillMaxSize().background(W.canvas)) {
        Column(Modifier.fillMaxSize()) {
            BrandHeader(session.tab, { session.tab = it }, back, hasChat, !busy && !briefBusy, onNew = { newChat() },
                onPast = { pastList = if (preview) emptyList() else BrandStore.list(ctx); showPast = true }, onClear = { askClear = true })
            Crossfade(session.tab, Modifier.weight(1f).fillMaxWidth(), animationSpec = androidx.compose.animation.core.tween(220), label = "brandTab") { tabNow ->
              if (tabNow == "studio") {
                // Studio = the Creatively form, embedded in this chat. «توليد» posts the structured request into the chat.
                Box(Modifier.fillMaxSize()) {
                    CreativelyStudio(preview, {}, CreativeEmbed(session.form, briefBusy || (busy && job?.optString("status") == "running")) { studio, images -> onStudioGenerate(studio, images) })
                }
              } else Box(Modifier.fillMaxSize()) {
                val dock = rememberComposerDock(); val dockH = dock.inset()
                val activeBubbleBar = remember { mutableStateOf<Any?>(null) }
                PushThread(listState, dock)
                CompositionLocalProvider(LocalActiveBubbleBar provides activeBubbleBar) {
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { if (activeBubbleBar.value != null) activeBubbleBar.value = null } },
                    state = listState,
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp + dockH),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (cur == null && session.feed.isEmpty()) {
                        item(key = "hero") { BrandHero() }
                    }
                    items(brandGroups(session.feed.toList()), key = { "g" + it.first().key }) { g ->
                        val fresh = g.last().born - session.createdAt > 400   // restored messages just appear; new ones glide in
                        val turn = @Composable { BrandTurn(g, onSubmit = { ask, d -> submitAsk(ask, d) }, onConfirm = { confirmBrief(it) }, enabled = !briefBusy && !busy) }
                        if (fresh) AppearIn("g" + g.first().key) { turn() } else turn()
                    }
                    if (cur != null) {
                        item(key = "jobhead") {
                            BrandJobHeader(cur, versions.size.coerceAtLeast(cur.optInt("version", 1)), onBack = { newChat() })
                        }
                        val thread = (talk.toList() + designerMsgs(cur)).sortedBy { it.at }
                        if (thread.isNotEmpty()) item(key = "talk") {
                            BrandTalk(thread, reacts) { m, e -> val k = m.key ?: "${m.who}:${m.at}"
                                if (e == null) reacts.remove(k) else reacts[k] = e
                                if (m.who == "designer") cur.optString("id").takeIf { it.isNotBlank() }?.let { id -> scope.launch { runCatching { Backend.v1("/converse/react", JSONObject().put("job_id", id).put("at", m.at).put("emoji", e ?: "")) } } } } }
                        item(key = "job") {
                            BrandResult(cur, region, selecting, onRegion = { region = it },
                                onSelect = { selecting = !selecting; if (!selecting) region = null },
                                onUndo = versions.takeIf { it.size > 1 }?.let { vs -> {
                                    val i = vs.indexOfFirst { it.optString("id") == cur.optString("id") }
                                    if (i > 0) open(vs[i - 1].optString("id"))
                                } },
                                onCompare = null,
                                timedOut = pollTimedOut,
                                onRetry = if (!busy && !briefBusy) ({ retryBrandWork() }) else null,
                                onReload = { refreshCurrentJob() },
                                preview = preview,
                                onTrack = { id -> trackChildJob(id) },
                                onFix = { instr -> startLegacy(instr, emptyList(), echo = true) },
                                onMotionJob = { motionJob = it })
                        }
                    }
                    // Owner 12/07: website pending UI — the thinking row (NajeReasoningIndicator) appears the moment the user sends, until the reply lands.
                    if ((busy || briefBusy) && session.feed.lastOrNull() !is BrandFeed.Lite && talk.lastOrNull()?.who != "designer" && job?.optString("status") !in setOf("running", "queued")) {
                        item(key = "pending-thinking") { NajeReasoningIndicator(chatType = "text", isStreaming = true, liveActivity = "") }
                    }
                    motionJob?.let { mj ->
                        item(key = "motion-${mj.optString("id")}") { BrandMotionJobCard(mj, preview) { motionJob = null } }
                    }
                }
                }
                Column(Modifier.align(Alignment.BottomCenter).asDock(dock)) {
                BrandKitsStrip(preview, compact = true, onMotionStarted = { motionJob = it })
                BrandKitComposerChip()
                err?.let { msg ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp)).background(W.rose.copy(alpha = .10f))
                            .border(1.dp, W.rose.copy(alpha = .28f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(msg, Modifier.weight(1f), color = W.rose, fontSize = 12.sp, lineHeight = 17.sp)
                        val canRetry = !busy && !briefBusy && (lastFailedBrief != null || lastFailedAnswer != null || failedJobId != null || pollTimedOut || job?.optString("status") in setOf("failed", "error", "cancelled"))
                        if (canRetry) {
                            Text(
                                b("إعادة المحاولة", "Retry"),
                                Modifier.clip(RoundedCornerShape(10.dp)).background(W.ink).clickable { retryBrandWork() }.padding(horizontal = 10.dp, vertical = 5.dp),
                                color = W.inverse,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (attachments.isNotEmpty()) UploadTray(
                    list = attachments,
                    progress = attachProg,
                    bytesProgress = attachBytes,
                    onRetry = { i ->
                        val a = attachments.getOrNull(i) ?: return@UploadTray
                        val u = attachUris[a.id]
                        if (u != null) {
                            attachBrandUri(u, retryId = a.id)
                        } else if (a.bytes.isNotEmpty()) {
                            attachments = attachments.map { if (it.id == a.id) it.copy(loading = true, error = null) else it }
                            uploadBrandBytes(a.id, a.name, a.mime, a.bytes)
                        }
                    },
                    onRemove = { i ->
                        attachments.getOrNull(i)?.let {
                            attachProg.remove(it.id)
                            attachBytes.remove(it.id)
                            attachUris.remove(it.id)
                        }
                        attachments = attachments.filterIndexed { k, _ -> k != i }
                    },
                )
                BrandifyTrayAction(attachments, preview = preview, onTrack = { id -> trackChildJob(id) })
                BrandHybridTrayAction(preview) { motionJob = it }
                if (editing && cur != null) EditBar(cur.optInt("version", 1), region) { region = null }
                val studio = STUDIOS.firstOrNull { it.id == "brand" }
                val autoLabel = b("تلقائي", "Auto")
                val legacyKinds = BrandBriefApi.supported == false
                val menu = buildList {
                    if (!editing && legacyKinds) add(MenuGroup(b("شو بدك نصمّم؟", "What are we designing?"), listOf(
                        MenuRow(LuSparkles, autoLabel, b("ناجي بيعرف النوع من وصفك", "Naje picks the type from your brief"), on = autoKind) { autoKind = true }) +
                        BRAND_KINDS.map { k -> MenuRow(when (k.second) { "ad" -> LuTrendingUp; "kit" -> LuLayoutGrid; else -> LuPalette }, k.first, brandKindSub(k.second), on = !autoKind && kind == k) { autoKind = false; kind = k } }))
                    add(MenuGroup(null, listOf(
                        MenuRow(LuPalette, b("استديو", "Studio"), b("عبّي التفاصيل بمربعات وأزرار", "Fill in the details with boxes and buttons")) { session.tab = "studio" },
                        najeComputerMenuRow(najeComputer, ctx) { msg ->
                            najeComputer.enabled = true
                            input = msg
                            send()
                        },
                    )))
                }
                val note: String? = null // owner note: no price lines; real token cost is metered
                val smart = if (legacyKinds && (autoKind || editing)) listOfNotNull(if (!editing) shownKind?.first else null, decided?.optString("image_strategy")?.let { brandStrategyLabel(it) }) else emptyList()
                val core = "Naje Core" to "core"
                // Owner 12/07: the agent's own mark above the composer ONLY while background work runs (a brand job), never for a plain reply wait.
                val bgRunning = job?.optString("status") in setOf("running", "queued") || BgTasks.items.any { it.section == "brand" && it.status == "running" }
                if (bgRunning) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        AgentThinkingIcon(
                            section = "brand",
                            running = true,
                            thought = WorkLive.log,
                            stepLabels = BgTasks.items.firstOrNull { it.section == "brand" }?.lines.orEmpty(),
                        )
                    }
                }
                if (cur == null && session.feed.isEmpty()) {
                    BrandEmptyCardRow(projects, shownKind?.second ?: kind.second, busy || briefBusy, onProject = { id -> open(id) }, onPrompt = { sendStarter(it) })
                }
                Composer(input, { input = it }, (busy && job?.optString("status") != "running") || briefBusy, studio, if (autoKind) autoLabel else kind.first, {},
                    core, {}, onAttach = { if (attachments.size < 6) picker.launch(BRAND_FILE_TYPES) }, tiers = listOf(core),
                    menu = menu, note = null, modeRows = false, glass = true, holdSend = attachments.any { it.loading || it.error != null },
                    najeComputer = najeComputer,
                    onSendComputerPrompt = { msg -> najeComputer.enabled = true; input = msg; send() }) { send() }
                }
            }
              }
        }
        if (showPast) BrandPastChats(pastList, chatId, onOpen = { showPast = false; openChat(it) },
            onDelete = { id -> BrandStore.delete(ctx, id); pastList = pastList.filterNot { it.id == id }; if (id == chatId) { newChat() } }, onClose = { showPast = false })
        if (askClear) AlertDialog(onDismissRequest = { askClear = false }, containerColor = W.canvas,
            title = { Text(b("مسح هالدردشة؟", "Clear this chat?"), color = W.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = { Text(b("بتنمسح المحادثة من الجهاز. التصاميم المحفوظة بمشاريعك بتضل.", "The conversation is removed from this device. Designs saved in your projects stay."), color = W.muted, fontSize = 13.sp, lineHeight = 20.sp) },
            confirmButton = { TextButton({ askClear = false; clearChat() }) { Text(b("مسح", "Clear"), color = W.rose, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ askClear = false }) { Text(b("إلغاء", "Cancel"), color = W.zinc700) } })
        revealSheet?.let { (kit, pack) ->
            BrandRevealSheet(kit = kit, job = null, initialPack = pack, preview = preview,
                onClose = { revealSheet = null }, onStarted = { revealSheet = null; motionJob = it })
        }
    }
}

@Composable private fun BrandHero() = Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(W.terracotta.copy(alpha = .1f)).border(1.dp, W.terracotta.copy(alpha = .2f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
        NajeAgentMark("brand", 42.dp) }
    Text(b("ناجي براند", "Naje Brand"), Modifier.padding(top = 12.dp), color = W.ink, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    Text(b("شعارات وإعلانات وهويات بعين مصمم محترف، وتقدر تعدّل عليها بجملة.", "Logos, ads and identities with a pro designer's eye — edit them with one sentence."),
        Modifier.padding(top = 4.dp, start = 20.dp, end = 20.dp), color = W.icon, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable private fun BrandKindTabs(kind: Pair<String, String>, onKind: (Pair<String, String>) -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        BRAND_KINDS.forEach { k ->
            val on = k.second == kind.second
            Box(Modifier.height(32.dp).clip(RoundedCornerShape(12.dp)).background(if (on) W.ink else W.card).border(1.dp, if (on) Color(0xFF09090B) else W.line.copy(alpha = .9f), RoundedCornerShape(12.dp))
                .clickable { onKind(k) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(k.first, color = if (on) Color.White else W.zinc700, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold)
            }
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun BrandSuggestions(kind: String, onPick: (String) -> Unit) {
    val list = when (kind) {
        "ad" -> listOf(LuTrendingUp to b("إعلان افتتاح مطعم", "Restaurant opening ad"), LuImage to b("ستوري خصم ٣٠٪", "30% off story"), LuSparkles to b("إعلان منتج جديد", "New product ad"))
        "kit" -> listOf(LuPalette to b("هوية متجر عطور", "Perfume shop identity"), LuLayoutGrid to b("هوية مقهى مع منيو", "Café identity with menu"), LuFileText to b("هوية مكتب محاماة", "Law office identity"))
        else -> listOf(LuPalette to b("شعار عربي لمقهى «سُمّاق»", "Arabic logo for «Summaq» café"), LuSparkles to b("شعار حرفي لمخبز", "Lettermark for a bakery"), LuWandSparkles to b("بسّط شعاري القديم", "Simplify my old logo"))
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { (ic, t) ->
            Row(Modifier.height(38.dp).najeEmptyCard(12.dp).clickable { onPick(t) }.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(W.canvas).border(1.dp, W.line.copy(alpha = .8f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) { Icon(ic, null, Modifier.size(14.dp), tint = Color(0xFF27272A)) }
                Text(t, Modifier.padding(start = 8.dp), color = W.zinc700, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** Three real Naje Brand jobs (image-model art + code-set type, reviewed by vision). Pictures live in assets/brand_showcase/. */
private class ShowcaseItem(val id: String, val ar: String, val en: String, val noteAr: String, val noteEn: String, val promptAr: String, val promptEn: String)
/** Compact row above the Brand composer: saved projects, or showcase ideas, plus suggestions only while the row has fewer than three cards. */
@Composable private fun BrandEmptyCardRow(
    projects: List<JSONObject>,
    kind: String,
    busy: Boolean,
    onProject: (String) -> Unit,
    onPrompt: (String) -> Unit,
) {
    val en = Lang.en
    val primary = if (projects.isNotEmpty()) {
        projects.take(12).map { p ->
            val id = p.optString("id").ifBlank { p.hashCode().toString() }
            val rawVersions = p.opt("versions")
            val versionsArr = rawVersions as? JSONArray
            val versionsNum = when (rawVersions) {
                is Number -> rawVersions.toInt()
                is String -> rawVersions.toIntOrNull() ?: 0
                else -> 0
            }
            CompactStudioCard(
                key = "bp:$id",
                title = p.optString("brief").trim().ifBlank { if (en) "Untitled" else "بدون اسم" },
                status = brandJobStatusLine(p.optString("status"), versionsArr?.length() ?: 0, versionsNum, p.optInt("version", 0), en),
                imageUrl = p.optString("cover").takeIf { it.isNotBlank() && it != "null" },
                icon = LuPalette,
                onClick = { if (!busy && p.optString("id").isNotBlank()) onProject(p.optString("id")) },
            )
        }
    } else {
        BRAND_SHOWCASE.map { c ->
            CompactStudioCard(
                key = "bs:${c.id}",
                title = b(c.ar, c.en),
                status = b("فكرة جاهزة", "Starter"),
                imageUrl = "file:///android_asset/brand_showcase/${c.id}.webp",
                icon = LuPalette,
                onClick = { if (!busy) onPrompt(b(c.promptAr, c.promptEn)) },
            )
        }
    }
    val starters = when (kind) {
        "ad" -> listOf(
            LuTrendingUp to b("إعلان افتتاح مطعم", "Restaurant opening ad"),
            LuImage to b("ستوري خصم ٣٠٪", "30% off story"),
            LuSparkles to b("إعلان منتج جديد", "New product ad"),
        )
        "kit" -> listOf(
            LuPalette to b("هوية متجر عطور", "Perfume shop identity"),
            LuLayoutGrid to b("هوية مقهى مع منيو", "Café identity with menu"),
            LuFileText to b("هوية مكتب محاماة", "Law office identity"),
        )
        else -> listOf(
            LuPalette to b("شعار عربي لمقهى «سُمّاق»", "Arabic logo for «Summaq» café"),
            LuSparkles to b("شعار حرفي لمخبز", "Lettermark for a bakery"),
            LuWandSparkles to b("بسّط شعاري القديم", "Simplify my old logo"),
        )
    }
    val extra = foldStarterPrompts(primary.size, starters.map { it.second }).mapIndexed { i, prompt ->
        CompactStudioCard(
            key = "bg:$kind:$i",
            title = prompt,
            status = b("اقتراح", "Suggestion"),
            icon = starters.getOrNull(i)?.first ?: LuSparkles,
            onClick = { if (!busy) onPrompt(prompt) },
        )
    }
    CompactStudioCardRow(primary + extra)
}

private val BRAND_SHOWCASE = listOf(
    ShowcaseItem("sumac-logo", "شعار «سُمّاق»", "«Summaq» logo", "العلامة (عنقود سماق وورق) من نموذج الصورة، والاسم بخط حقيقي.", "The mark (sumac cluster and leaves) comes from the image model; the name is set in a real font.", "شعار لمقهى صغير اسمه «سُمّاق» بالشام، جو دافئ وعصري، عربي ولاتيني", "A logo for a small café called «Summaq» in Damascus, warm and modern, Arabic and Latin"),
    ShowcaseItem("sneaker-story", "ستوري حذاء رياضي", "Sneaker story", "الأجواء من النموذج، وحذاؤك الأصلي بدون أي تعديل، والعرض مكتوب بدقة.", "The atmosphere comes from the model; your real shoe is untouched; the offer is typeset exactly.", "ستوري انستغرام لحذائي الرياضي لعرض تخفيضات نهاية الموسم، الحذاء لازم يضل متل ما هو", "An Instagram story for my sneakers for an end-of-season sale; the shoe must stay exactly as it is"),
    ShowcaseItem("yasmin-menu", "منيو «ياسمين» الفاخر", "«Yasmin» fine-dining menu", "الخلفية والزخارف من النموذج، والأصناف والأسعار مكتوبة بالضبط.", "Background and ornaments come from the model; items and prices are typeset exactly.", "منيو عشاء فخم لمطعم شامي راقي اسمه «ياسمين»، خمري وذهبي", "A fine-dining dinner menu for an upscale Levantine restaurant called «Yasmin», burgundy and gold"),
)

@Composable private fun BrandShowcase(onTry: (String) -> Unit) = Column(Modifier.fillMaxWidth()) {
    WSection(b("مشاريع ناجي براند", "Naje Brand projects"))
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (c in BRAND_SHOWCASE) Column(Modifier.fillMaxWidth().najeEmptyCard(16.dp).clickable { onTry(b(c.promptAr, c.promptEn)) }) {
            coil.compose.AsyncImage("file:///android_asset/brand_showcase/${c.id}.webp", null, Modifier.fillMaxWidth().height(170.dp).background(W.card), contentScale = ContentScale.Crop)
            Column(Modifier.padding(12.dp)) {
                Text(b(c.ar, c.en), color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(b(c.noteAr, c.noteEn), Modifier.padding(top = 2.dp), color = W.icon, fontSize = 12.sp, lineHeight = 18.sp)
                Text(b("جرّب فكرة مشابهة", "Try something similar"), Modifier.padding(top = 6.dp), color = W.terracotta, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable private fun BrandMyProjects(projects: List<JSONObject>, onOpen: (String) -> Unit) = Column(Modifier.fillMaxWidth()) {
    WSection(b("مشاريعك السابقة", "Your projects"))
    LazyRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
        items(projects.take(12), key = { it.optString("id").ifBlank { it.hashCode().toString() } }) { p ->
            Column(Modifier.width(216.dp).najeEmptyCard(16.dp).clickable { onOpen(p.optString("id")) }) {
                DesignImage(p.optString("cover").takeIf { it.isNotBlank() && it != "null" }, Modifier.fillMaxWidth().height(126.dp).background(W.card))
                Column(Modifier.padding(12.dp)) {
                    Text(p.optString("brief"), color = W.ink, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val kindLabel = BRAND_KINDS.firstOrNull { it.second == p.optString("kind") }?.first ?: ""
                    if (kindLabel.isNotBlank()) Text(kindLabel, Modifier.padding(top = 3.dp), color = W.icon, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(b("افتح المشروع", "Open project"), Modifier.padding(top = 6.dp), color = W.terracotta, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable private fun BrandProjectRow(p: JSONObject, onOpen: () -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, W.line.copy(alpha = .9f), RoundedCornerShape(14.dp)).clickable(onClick = onOpen).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        DesignImage(p.optString("cover").takeIf { it.isNotBlank() && it != "null" }, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(p.optString("brief"), color = W.ink, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val v = p.optInt("versions", 1); val pt = p.optDouble("points")
            val kindLabel = BRAND_KINDS.firstOrNull { it.second == p.optString("kind") }?.first ?: ""
            Text(listOfNotNull(kindLabel, null).joinToString(" · "),
                Modifier.padding(top = 2.dp), color = W.icon, fontSize = 11.sp)
        }
        Icon(LuChevronLeft, null, Modifier.size(16.dp), tint = W.muted)
    }

@Composable private fun BrandJobHeader(j: JSONObject, total: Int, onBack: () -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WIconBtn(LuChevronRight, b("مشاريعي", "My projects"), size = 32.dp, glyph = 18.dp, tint = W.zinc700, onClick = onBack)
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(j.optString("brief"), color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // Owner note 11-20: no «النسخ» (versions) in Brand.
    }

@Composable private fun BrandResult(j: JSONObject, region: BrandRegion?, selecting: Boolean, onRegion: (BrandRegion?) -> Unit, onSelect: () -> Unit, onUndo: (() -> Unit)?, onCompare: (() -> Unit)?, timedOut: Boolean = false, onRetry: (() -> Unit)? = null, onReload: (() -> Unit)? = null,
    preview: Boolean = false, onTrack: ((String) -> Unit)? = null, onFix: ((String) -> Unit)? = null, onMotionJob: ((JSONObject) -> Unit)? = null) {
    val computerSid = extractComputerSessionId(j)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        j.optString("instruction").takeIf { it.isNotBlank() && it != "null" }?.let { BrandUserBubble(null) { Text(it, color = W.ink, fontSize = 15.sp, lineHeight = 23.sp) } }
        // The result is a Naje Brand message in the thread: a light bubble holding the note, every piece at its true ratio and the downloads.
        when (j.optString("status")) {
            "running" -> {
                val ev = j.optJSONArray("events")
                val last = if (ev != null && ev.length() > 0) ev.optJSONObject(ev.length() - 1)?.optString("text")?.takeIf { it.isNotBlank() && it != "null" } ?: b("بلّش…", "Starting…") else b("بلّش…", "Starting…")
                // Owner note: no pulsing N / status line in the thread — progress lives in the header bot icon (tap = live stream).
                LaunchedEffect(j.optString("id"), last) { BgTasks.update(j.optString("id"), listOf(last)) }
                if (timedOut) {
                    BrandNajeBubble {
                        Text(b("توقّفت المتابعة قبل ما يوصلك التصميم. تقدر تعيد الفحص أو تبعت رسالة جديدة.", "Updates paused before the design arrived. You can check again or send a new message."), color = Color.White, fontSize = 14.sp, lineHeight = 21.sp)
                        if (onRetry != null) {
                            Spacer(Modifier.height(10.dp))
                            WPill(b("استئناف المتابعة", "Resume checking"), primary = false, modifier = Modifier.height(36.dp)) { onRetry() }
                        }
                    }
                }
                if (computerSid != null) BrandNajeBubble(wide = true) { NajeComputerSessionCard(computerSid) }
            }
            "failed", "error", "cancelled" -> BrandNajeBubble {
                Insufficient.parse(j.optJSONObject("insufficient"))?.let { InsufficientCard(it) } ?: Text(j.optString("error").takeIf { it.isNotBlank() && it != "null" }?.let { safeBrandError(it) } ?: b("ما اكتمل التصميم. ما انخصم إلا اللي انستهلك.", "The design did not finish. Only what was used is charged."), color = W.rose, fontSize = 14.sp, lineHeight = 22.sp)
                if (onRetry != null && Insufficient.parse(j.optJSONObject("insufficient")) == null) {
                    Spacer(Modifier.height(10.dp))
                    WPill(b("إعادة المحاولة", "Retry"), primary = false, modifier = Modifier.height(36.dp)) { onRetry() }
                }
                if (computerSid != null) NajeComputerSessionCard(computerSid)
            }
            else -> BrandNajeBubble(wide = true) {
                val noteTxt = j.optString("note").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                noteTxt?.let { Text(it, Modifier.padding(bottom = 10.dp), color = Color.White, fontSize = 15.sp, lineHeight = 24.sp) }
                val pieces = remember(j.optString("id"), j.optString("status"), j.optJSONArray("outputs")?.length(), j.optJSONArray("items")?.length(), j.optJSONArray("files")?.length()) {
                    runCatching { brandPieces(j) }.getOrDefault(emptyList())
                }
                if (pieces.isNotEmpty() || normalizeMediaUrl(j.optString("bundle_zip_url")).isNotBlank() || normalizeMediaUrl(j.optString("guide_pdf_url")).isNotBlank()) {
                    BrandGallery(j, region, selecting, onRegion, onReload)
                } else if (noteTxt.isNullOrBlank()) {
                    Text(b("اكتمل التصميم لكن لم تصل الصور بعد. اضغط إعادة المحاولة للتحديث.", "Design finished but images haven't arrived yet. Tap Retry to refresh."), color = Color(0xFFD4D4D8), fontSize = 13.sp, lineHeight = 20.sp)
                    // The job is done: re-fetch it (onReload), not the failed/running retry path (onRetry is a no-op here).
                    val refresh = onReload ?: onRetry
                    if (refresh != null) {
                        Spacer(Modifier.height(8.dp))
                        WPill(b("تحديث النتيجة", "Refresh result"), primary = false, modifier = Modifier.height(34.dp)) { refresh() }
                    }
                }
                if (computerSid != null) NajeComputerSessionCard(computerSid)
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (pieces.any { it.primary != null }) ToolChip(LuScan, if (selecting) b("إلغاء التحديد", "Cancel selection") else b("حدّد منطقة", "Select area"), on = selecting, onClick = onSelect)
                    onUndo?.let { ToolChip(LuUndo2, b("تراجع", "Undo"), onClick = it) }
                    onCompare?.let { ToolChip(LuColumns2, b("قارن", "Compare"), onClick = it) }
                }
                BrandResultToolRow(j, preview, onTrack, onFix)
                onMotionJob?.let { BrandMotionRevealRow(j, preview, it) }
                BrandSaveKitPill(j)
                if (selecting) Text(b("اسحب إصبعك على الجزء اللي بدك تعدّله، أو اضغط عليه.", "Drag over the part you want to change, or tap it."), Modifier.padding(top = 6.dp), color = W.icon, fontSize = 11.sp)
                Insufficient.parse(j.optJSONObject("insufficient"))?.let { InsufficientCard(it, Modifier.padding(top = 10.dp)) }
                // Owner T8: no points text under Brand results.
            }
        }
    }
}

@Composable private fun ToolChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean = false, onClick: () -> Unit) =
    Row(Modifier.height(30.dp).clip(RoundedCornerShape(10.dp)).background(if (on) W.ink else W.elevated).border(1.dp, if (on) W.ink else W.line.copy(alpha = .9f), RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = if (on) Color.White else W.zinc700)
        Text(label, Modifier.padding(start = 6.dp), color = if (on) Color.White else W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }

/** The design at its true proportions, with an optional region rectangle the user draws (drag) or drops (tap). */
@Composable internal fun RegionCanvas(url: String, aspect: Float?, region: BrandRegion?, selecting: Boolean, onRegion: (BrandRegion?) -> Unit, modifier: Modifier = Modifier) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    var start by remember { mutableStateOf<Offset?>(null) }
    val cur by rememberUpdatedState(onRegion)
    BrandPic(url, aspect, modifier) {
        val gest = if (!selecting) Modifier else Modifier
            .pointerInput("tap") { detectTapGestures { p -> val w = box.width.toFloat(); val h = box.height.toFloat(); if (w > 0 && h > 0) cur(BrandRegion((p.x / w - .12f).coerceIn(0f, .76f), (p.y / h - .12f).coerceIn(0f, .76f), .24f, .24f)) } }
            .pointerInput("drag") { detectDragGestures(onDragStart = { start = it }, onDragEnd = { start = null }) { ch, _ ->
                val s0 = start ?: return@detectDragGestures; val p = ch.position; val w = box.width.toFloat(); val h = box.height.toFloat()
                if (w <= 0 || h <= 0) return@detectDragGestures
                val x0 = (minOf(s0.x, p.x) / w).coerceIn(0f, 1f); val y0 = (minOf(s0.y, p.y) / h).coerceIn(0f, 1f)
                val x1 = (maxOf(s0.x, p.x) / w).coerceIn(0f, 1f); val y1 = (maxOf(s0.y, p.y) / h).coerceIn(0f, 1f)
                if (x1 - x0 > .02f && y1 - y0 > .02f) cur(BrandRegion(x0, y0, x1 - x0, y1 - y0))
            } }
        Canvas(Modifier.fillMaxSize().onSizeChanged { box = it }.then(gest)) {
            if (selecting && region == null) drawRect(Color.Black.copy(alpha = .04f))
            region?.let { r ->
                val tl = Offset(r.x * size.width, r.y * size.height); val sz = Size(r.w * size.width, r.h * size.height)
                val dim = Color.Black.copy(alpha = .28f) // dim outside the region
                drawRect(dim, Offset.Zero, Size(size.width, tl.y)); drawRect(dim, Offset(0f, tl.y + sz.height), Size(size.width, size.height - tl.y - sz.height))
                drawRect(dim, Offset(0f, tl.y), Size(tl.x, sz.height)); drawRect(dim, Offset(tl.x + sz.width, tl.y), Size(size.width - tl.x - sz.width, sz.height))
                drawRect(W.terracotta.copy(alpha = .10f), tl, sz)
                drawRect(Color.White, tl, sz, style = Stroke(3.dp.toPx()))
                drawRect(W.terracotta, tl, sz, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))))
                listOf(tl, tl + Offset(sz.width, 0f), tl + Offset(0f, sz.height), tl + Offset(sz.width, sz.height)).forEach { c -> drawCircle(Color.White, 5.dp.toPx(), c); drawCircle(W.terracotta, 3.5.dp.toPx(), c) }
            }
        }
    }
}

/** A design image from the server, or a drawn stand-in for previews. */
@Composable fun DesignImage(url: String?, modifier: Modifier = Modifier) {
    val norm = normalizeMediaUrl(url)
    if (norm.startsWith("preview:")) { PreviewArt(norm.removePrefix("preview:"), modifier); return }
    var failed by remember(norm) { mutableStateOf(false) }
    Box(modifier.background(W.card), contentAlignment = Alignment.Center) {
        if (norm.isNotBlank() && !failed) {
            coil.compose.AsyncImage(imageModel(norm), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, onError = { failed = true })
        } else {
            Icon(LuPalette, null, Modifier.size(20.dp), tint = W.muted)
        }
    }
}

@Composable internal fun PreviewArt(k: String, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    Canvas(modifier.background(Color(0xFFF6F1E8))) {
        val c = Offset(size.width / 2, size.height / 2); val r = size.minDimension * .34f
        when (k) {
            "ad" -> { drawRect(Color(0xFF1F2A44)); drawCircle(Color(0xFFF59E0B), r * .7f, Offset(size.width * .7f, size.height * .3f)); drawRect(Color.White, Offset(size.width * .12f, size.height * .62f), Size(size.width * .5f, size.height * .1f)) }
            "kit" -> { drawRect(Color(0xFF3B2A20)); drawCircle(Color(0xFFD4A574), r * .8f, c, style = Stroke(r * .12f)) }
            else -> {
                val v = k.toIntOrNull() ?: 1
                drawCircle(if (v == 1) Color(0xFFD96548) else Color(0xFF55642F), r, c)
                val leaf = androidx.compose.ui.graphics.Path().apply {
                    val lc = if (v >= 3) Offset(c.x, c.y - r * .42f) else Offset(c.x + r * .5f, c.y - r * .5f); val ls = if (v >= 3) r * .30f else r * .16f
                    moveTo(lc.x, lc.y - ls); quadraticTo(lc.x + ls, lc.y, lc.x, lc.y + ls); quadraticTo(lc.x - ls, lc.y, lc.x, lc.y - ls); close()
                }
                drawPath(leaf, if (v >= 3) Color(0xFF1F3B1A) else Color(0xFFF6F1E8))
                val t = tm.measure("سُمّاق", TextStyle(color = Color(0xFFF6F1E8), fontSize = (r / density / 2.6f).sp, fontWeight = FontWeight.Bold))
                drawText(t, topLeft = Offset(c.x - t.size.width / 2, c.y - t.size.height / 2 + if (v >= 3) r * .18f else 0f))
            }
        }
    }
}

@Composable private fun UploadTray(
    list: List<Attachment>,
    progress: Map<Long, Float> = emptyMap(),
    bytesProgress: Map<Long, Pair<Long, Long>> = emptyMap(),
    onRetry: (Int) -> Unit = {},
    onRemove: (Int) -> Unit,
) = Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEachIndexed { i, a ->
            val p = progress[a.id] ?: -1f
            val bp = bytesProgress[a.id]
            val hasErr = !a.loading && a.error != null
            val borderCol = if (hasErr) W.rose else W.line.copy(alpha = .9f)
            Column(Modifier.width(if (a.loading) 86.dp else 74.dp)) {
                Box(
                    Modifier
                        .size(if (a.loading) 86.dp else 74.dp, 58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(W.elevated)
                        .border(if (hasErr) 1.5.dp else 1.dp, borderCol, RoundedCornerShape(12.dp))
                        .then(if (hasErr) Modifier.clickable { onRetry(i) } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    val stub = !a.loading && a.bytes.isNotEmpty() && a.bytes[0] == 0.toByte() && a.bytes[a.bytes.size / 2] == 0.toByte()
                    if (stub && a.isImage && a.mime != "image/svg+xml") {
                        PreviewArt(if (a.name.endsWith(".png")) "1" else "ad", Modifier.fillMaxSize())
                    } else if (a.bytes.isNotEmpty() && a.isImage && a.mime != "image/svg+xml") {
                        coil.compose.AsyncImage(a.bytes, a.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else if (!a.loading && !hasErr) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(if (a.isImage && a.mime != "image/svg+xml") LuImage else LuFileText, null, Modifier.size(18.dp), tint = W.icon)
                            Text(a.name.substringAfterLast('.', "").uppercase().take(4), color = W.icon, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (a.loading) {
                        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = if (a.bytes.isNotEmpty()) .52f else .06f)))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val fg = if (a.bytes.isNotEmpty()) Color.White else W.ink
                            ReadRing(p, 18.dp, fg)
                            if (p >= 0f) Text("${(p * 100).toInt().coerceIn(0, 99)}%", color = fg, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        val frac = p.coerceIn(0f, 1f)
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = .18f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(if (a.bytes.isNotEmpty()) Color.White else W.ink))
                        }
                    } else if (hasErr) {
                        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .58f)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(LuRefreshCw, null, Modifier.size(16.dp), tint = Color.White)
                                Text(b("إعادة", "Retry"), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp).clip(CircleShape).background(W.canvas).border(1.dp, W.line, CircleShape).clickable { onRemove(i) }, contentAlignment = Alignment.Center) {
                        Icon(LuX, b("إزالة", "Remove"), Modifier.size(11.dp), tint = W.zinc700)
                    }
                }
                Text(a.name, Modifier.padding(top = 3.dp), color = W.zinc700, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        hasErr -> b("فشل · أعد", "Failed · retry")
                        a.loading && bp != null && bp.second > 0L -> "${formatUploadBytes(bp.first)} / ${formatUploadBytes(bp.second)}"
                        a.loading && p >= 0f -> "${(p * 100).toInt().coerceIn(0, 99)}%"
                        a.loading -> b("جارٍ الرفع…", "Uploading…")
                        else -> sizeLabel(a.bytes.size)
                    },
                    color = if (hasErr) W.rose else W.muted,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    Text(b("ناجي بيقرّر لحاله شو يعمل بكل ملف: يستعمله بالتصميم، أو ياخد منه ألوان وإحساس.", "Naje decides what to do with each file: use it in the design, or take colours and feel from it."),
        Modifier.padding(top = 4.dp), color = W.icon, fontSize = 11.sp, lineHeight = 16.sp)
}

private fun sizeLabel(n: Int) = if (n >= 1_000_000) String.format(java.util.Locale.US, "%.1f MB", n / 1_000_000.0) else "${(n / 1000).coerceAtLeast(1)} KB"

@Composable private fun EditBar(version: Int, region: BrandRegion?, onClearRegion: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.height(26.dp).clip(RoundedCornerShape(8.dp)).background(W.zinc100).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(LuPencil, null, Modifier.size(12.dp), tint = W.zinc700)
            Text(b("تعديل على التصميم", "Editing the design"), Modifier.padding(start = 5.dp), color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        if (region != null) Row(Modifier.height(26.dp).clip(RoundedCornerShape(8.dp)).background(W.terracotta.copy(alpha = .1f)).border(1.dp, W.terracotta.copy(alpha = .25f), RoundedCornerShape(8.dp)).clickable(onClick = onClearRegion).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(LuScan, null, Modifier.size(12.dp), tint = W.terracotta)
            Text(b("المنطقة المحددة", "Selected area"), Modifier.padding(horizontal = 5.dp), color = W.terracotta, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Icon(LuX, b("إزالة", "Remove"), Modifier.size(11.dp), tint = W.terracotta)
        }
    }

/** Price before starting: total, then each line (design, images, every upload). */
@Composable private fun EstimateCard(q: JSONObject, startOpen: Boolean) {
    if (!BRAND_SHOW_PRICES) return
    val e = q.optDouble("estimate_points"); val m = q.optDouble("max_points")
    if (e.isNaN() || m.isNaN()) return
    var open by remember(startOpen) { mutableStateOf(startOpen) }
    val edit = q.optString("mode") == "edit"
    val lines = q.optJSONArray("breakdown").objs()
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(W.zinc50).border(1.dp, W.line.copy(alpha = .8f), RoundedCornerShape(12.dp)).clickable { open = !open }.padding(horizontal = 12.dp, vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(LuCoins, null, Modifier.size(14.dp), tint = W.amber)
            Text(if (edit) b("تكلفة هذا التعديل", "Cost of this edit") else b("التكلفة قبل البدء", "Cost before you start"), Modifier.weight(1f).padding(start = 6.dp), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(b("≈ ${pts(e)} نقطة", "≈ ${pts(e)} pts"), color = W.amber700, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Icon(LuChevronDown, null, Modifier.padding(start = 4.dp).size(14.dp).graphicsLayerRotate(if (open) 180f else 0f), tint = W.muted)
        }
        if (open) {
            lines.forEach { l ->
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val label = if (Lang.en) l.optString("label_en") else l.optString("label_ar")
                    val name = l.optString("name").takeIf { it.isNotBlank() && it != "null" }
                    Text(label, color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    if (name != null) Text(" · $name", Modifier.weight(1f, fill = false), color = W.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.weight(1f))
                    Text(b("≈ ${pts(l.optDouble("estimate_points"))}", "≈ ${pts(l.optDouble("estimate_points"))}"), color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(b("  حتى ${pts(l.optDouble("max_points"))}", "  up to ${pts(l.optDouble("max_points"))}"), color = W.muted, fontSize = 10.sp)
                }
            }
            Box(Modifier.padding(vertical = 7.dp).fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .7f)))
            Text(b("الحد الأقصى ${pts(m)} نقطة. يُخصم فقط ما يُستهلك فعلاً.", "At most ${pts(m)} points. Only what is used is charged."), color = W.icon, fontSize = 11.sp)
        }
    }
}

private fun Modifier.graphicsLayerRotate(d: Float) = this.then(Modifier.graphicsLayer(rotationZ = d))

/** Version history: every version of the project; open one, compare it, or continue from it (undo). */
@Composable private fun VersionsSheet(list: List<JSONObject>, currentId: String?, onClose: () -> Unit, onOpen: (JSONObject) -> Unit, onCompare: (JSONObject) -> Unit) =
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .4f)).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClose)) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(W.canvas).clickable(enabled = false) {}.padding(8.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 8.dp).size(40.dp, 4.dp).clip(CircleShape).background(W.zinc300))
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(b("نسخ المشروع", "Project versions"), Modifier.weight(1f), color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                WIconBtn(LuX, b("إغلاق", "Close"), size = 28.dp, glyph = 16.dp, tint = W.muted, onClick = onClose)
            }
            Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(1.dp).background(W.zinc100))
            list.asReversed().forEach { v ->
                val isCur = v.optString("id") == currentId
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).background(if (isCur) W.elevated else Color.Transparent).border(1.dp, if (isCur) W.line else Color.Transparent, RoundedCornerShape(12.dp)).clickable { onOpen(v) }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DesignImage(v.optString("cover").takeIf { it.isNotBlank() && it != "null" }, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(b("النسخة ${pts(v.optInt("version", 1).toDouble())}", "Version ${v.optInt("version", 1)}"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            if (isCur) Text(b("الحالية", "Current"), Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(W.ink).padding(horizontal = 6.dp, vertical = 1.dp), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            if (v.optJSONObject("region") != null) Icon(LuScan, null, Modifier.padding(start = 6.dp).size(12.dp), tint = W.terracotta)
                        }
                        Text(v.optString("instruction").takeIf { it.isNotBlank() && it != "null" } ?: b("التصميم الأول", "First design"), color = W.zinc700, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val p = v.optDouble("points"); if (!p.isNaN()) Text(b("${pts(p)} نقطة", "${pts(p)} pts"), color = W.muted, fontSize = 10.sp)
                    }
                    if (!isCur) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(b("كمّل من هون", "Continue here"), Modifier.clip(RoundedCornerShape(8.dp)).background(W.ink).clickable { onOpen(v) }.padding(horizontal = 9.dp, vertical = 4.dp), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(b("قارن", "Compare"), Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, W.line, RoundedCornerShape(8.dp)).clickable { onCompare(v) }.padding(horizontal = 9.dp, vertical = 4.dp), color = W.zinc700, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Text(b("التراجع ما بيمسح شي: اختار نسخة قديمة وكمّل تعديل منها، وبتنحفظ كنسخة جديدة.", "Undo never deletes: pick an earlier version and keep editing from it; it saves as a new version."),
                Modifier.padding(horizontal = 10.dp, vertical = 10.dp), color = W.icon, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }

/** Before / after with a draggable split. */
@Composable private fun CompareView(before: JSONObject, after: JSONObject, onClose: () -> Unit) =
    Box(Modifier.fillMaxSize().background(W.canvas)) {
        var split by remember { mutableFloatStateOf(.5f) }
        var w by remember { mutableIntStateOf(1) }
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b("قارن النسخ", "Compare versions"), Modifier.weight(1f), color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                WIconBtn(LuX, b("إغلاق", "Close"), size = 30.dp, glyph = 16.dp, tint = W.muted, onClick = onClose)
            }
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).border(1.dp, W.line.copy(alpha = .9f), RoundedCornerShape(14.dp)).onSizeChanged { w = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) { detectDragGestures { ch, _ -> split = (ch.position.x / w).coerceIn(0f, 1f) } }) {
                DesignImage(after.optString("cover").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }, Modifier.fillMaxSize())
                DesignImage(before.optString("cover").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }, Modifier.fillMaxSize().drawWithClipLeft { split })
                val ink = W.ink
                Canvas(Modifier.fillMaxSize()) {
                    val x = size.width * split
                    drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 3.dp.toPx())
                    drawCircle(Color.White, 14.dp.toPx(), Offset(x, size.height / 2)); drawCircle(ink, 14.dp.toPx(), Offset(x, size.height / 2), style = Stroke(1.dp.toPx()))
                }
                Text(b("قبل (النسخة ${pts(before.optInt("version", 1).toDouble())})", "Before · v${before.optInt("version", 1)}"), Modifier.align(androidx.compose.ui.AbsoluteAlignment.TopLeft).padding(8.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = .55f)).padding(horizontal = 8.dp, vertical = 3.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(b("بعد (النسخة ${pts(after.optInt("version", 1).toDouble())})", "After · v${after.optInt("version", 1)}"), Modifier.align(androidx.compose.ui.AbsoluteAlignment.TopRight).padding(8.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = .55f)).padding(horizontal = 8.dp, vertical = 3.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            after.optString("instruction").takeIf { it.isNotBlank() && it != "null" }?.let { Text(b("التعديل: $it", "Edit: $it"), Modifier.padding(top = 12.dp), color = W.zinc700, fontSize = 13.sp, lineHeight = 20.sp) }
            Text(b("اسحب الخط لتشوف الفرق.", "Drag the line to see the difference."), Modifier.padding(top = 6.dp), color = W.muted, fontSize = 11.sp)
        }
    }

/** Clip to the left `f()` fraction (layout direction independent: "before" is always on the physical left). */
private fun Modifier.drawWithClipLeft(f: () -> Float) = this.then(Modifier.drawWithContent {
    clipRect(right = size.width * f()) { this@drawWithContent.drawContent() }
})

/** Small JPEG thumbnail of an image upload, so the Lite decision can tell a logo from a photo or an existing design. */
private fun brandThumb(a: Attachment): String? = runCatching {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(a.bytes, 0, a.bytes.size, bounds)
    var s = 1; while (maxOf(bounds.outWidth, bounds.outHeight) / (s * 2) >= 256) s *= 2
    val bm = android.graphics.BitmapFactory.decodeByteArray(a.bytes, 0, a.bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = s }) ?: return null
    try {
        val k = 256f / maxOf(bm.width, bm.height)
        val sc = if (k < 1f) android.graphics.Bitmap.createScaledBitmap(bm, (bm.width * k).toInt().coerceAtLeast(1), (bm.height * k).toInt().coerceAtLeast(1), true) else bm
        try {
            val out = java.io.ByteArrayOutputStream(); sc.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, out)
            "data:image/jpeg;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
        } finally {
            if (sc !== bm) sc.recycle()
        }
    } finally {
        bm.recycle()
    }
}.getOrNull()
private fun brandStrategyLabel(s: String) = when (s) {
    "generate" -> b("صورة جديدة مولّدة", "New generated image")
    "stock" -> b("صورة حقيقية من مكتبة", "Real stock photo")
    "use_uploads" -> b("صورك متل ما هي", "Your uploads as-is")
    "edit_uploads" -> b("تعديل صورك", "Edit your uploads")
    "none" -> b("بدون صور", "No images")
    else -> null
}
private fun brandKindSub(k: String) = when (k) {
    "ad" -> b("بوستر، ستوري، أو إعلان منتج", "Poster, story or product ad")
    "kit" -> b("شعار وألوان وخطوط وتطبيقات", "Logo, colours, type and mockups")
    else -> b("شعار نظيف بملف قابل للتعديل", "A clean, editable logo")
}

/** Screenshot/preview states for the Brand chat (StartArgs sub): studio | asking | ready | sent. */
private fun previewBrandSession(s: BrandSession, sub: String) {
    if (s.feed.isNotEmpty() || s.tab != "chat") return
    val ask = BrandFeed.Ask(listOf(
        BriefQuestion("q1", b("وين رح تستخدم الشعار؟", "Where will you use the logo?"), listOf(b("واجهة المحل", "Shopfront"), b("السوشال ميديا", "Social media"), b("عبوات القهوة", "Coffee packaging"), b("المنيو", "The menu")), true, true),
        BriefQuestion("q2", b("شو الإحساس اللي بدك ياه؟", "What feeling do you want?"), listOf(b("دافئ وبسيط", "Warm and simple"), b("فخم وهادي", "Luxurious and calm"), b("شبابي وجريء", "Young and bold")), false, true)))
    when (sub) {
        "studio" -> s.tab = "studio"
        "asking", "ready", "sent" -> {
            s.feed.add(BrandFeed.UserText(b("بدي شعار لمقهى اسمه «سُمّاق»، دافئ وبسيط", "A logo for a café called «Summaq», warm and simple")).also { it.reaction = "❤️" })
            s.feed.add(BrandFeed.Lite(b("حلو! قبل ما أبلّش بدي أعرف شغلتين عشان يطلع التصميم لحالك مش عام.", "Nice! Two quick things before I start so the design is yours, not generic.")))
            if (sub == "asking") { ask.picks["q1"] = setOf(b("واجهة المحل", "Shopfront"), b("المنيو", "The menu")); s.feed.add(ask) }
            if (sub == "ready") {
                ask.answered = true; s.feed.add(ask)
                s.feed.add(BrandFeed.UserAnswer(listOf(b("واجهة المحل", "Shopfront"), b("دافئ وبسيط", "Warm and simple")), ""))
                s.feed.add(BrandFeed.Lite(b("تمام، هيك فهمت طلبك:", "Great, here is how I understood it:")))
                s.feed.add(BrandFeed.Ready(b("شعار عربي لمقهى «سُمّاق» بإحساس دافئ وبسيط، يتركّب على واجهة المحل. ألوان ترابية وخط نسخي عريض، بمساحة فارغة واسعة.", "An Arabic logo for «Summaq» café, warm and simple, for the shopfront. Earthy colours and a bold naskh with generous negative space."), BrandSamples.newLogo))
            }
            if (sub == "sent") {
                s.feed.clear()
                s.feed.add(BrandFeed.UserStudio(listOf(b("هوية", "Identity"), b("بوست سوشال", "Social post"), b("شركة", "Company"), b("اسم الشركة: سُمّاق", "Company: Summaq"), b("الجمهور: شباب ٢٠–٣٥", "Audience: ages 20–35"), b("٢ صور", "2 images")), emptyList(), ""))
                s.feed.add(BrandFeed.Lite(b("وصلني طلب الاستديو. بدي أتأكد من الألوان قبل ما أبلّش.", "Got the studio request. I want to confirm the colours before I start.")))
                s.feed.add(ask)
            }
        }
    }
}

/** The server may report `queued`/`starting`/`processing`/`pending` before `running`; the UI treats all of them as running. */
private fun normJob(j: JSONObject): JSONObject = j.also {
    val st = it.optString("status").lowercase()
    if (st in setOf("queued", "starting", "processing", "pending")) it.put("status", "running")
}
