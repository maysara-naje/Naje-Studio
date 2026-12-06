package com.qelva.naje

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

private suspend fun cvLite(prompt: String) = Backend.askNaje(prompt, "lite")

/**
 * The web's CV logic (src/lib/cvStudio.ts + cvToHtml) bundled verbatim by tools/build_cvjs.sh and run in Rhino,
 * so scoring, ATS risk, rails, prompts and patch-merging are the website's own code, not a rewrite.
 */
object CvJs {
    private var scope: org.mozilla.javascript.Scriptable? = null
    @Synchronized fun eval(ctx: Context, expr: String): String {
        val cx = org.mozilla.javascript.Context.enter()
        try { cx.optimizationLevel = -1; cx.languageVersion = org.mozilla.javascript.Context.VERSION_ES6
            val sc = scope ?: cx.initSafeStandardObjects().also { s ->
                cx.evaluateString(s, "var require=function(){return {}};" + ctx.assets.open("cvStudio.js").bufferedReader().readText(), "cvStudio", 1, null); scope = s }
            return org.mozilla.javascript.Context.toString(cx.evaluateString(sc, expr, "q", 1, null))
        } finally { org.mozilla.javascript.Context.exit() }
    }
    fun obj(ctx: Context, fn: String, vararg args: Any): JSONObject = JSONObject(en(ctx, fn, eval(ctx, "JSON.stringify(CV.$fn(${args.joinToString(",") { js(it) }}))")))
    fun arr(ctx: Context, fn: String, vararg args: Any): JSONArray = JSONArray(en(ctx, fn, eval(ctx, "JSON.stringify(CV.$fn(${args.joinToString(",") { js(it) }}))")))
    fun str(ctx: Context, fn: String, vararg args: Any): String = eval(ctx, "String(CV.$fn(${args.joinToString(",") { js(it) }}))").let { r -> if (wantsEn(ctx, fn)) enMap(ctx)[r] ?: frag(r, enMap(ctx)) else r }
    fun const(ctx: Context, name: String): String = en(ctx, name, eval(ctx, "typeof CV.$name==='string'?CV.$name:JSON.stringify(CV.$name)"))
    // English UI: the web's motion studio and sample CV are Arabic-only; exact-match labels are swapped from ar_en_motion.json (translated once, offline).
    private var enM: Map<String, String>? = null
    private fun enMap(ctx: Context) = enM ?: runCatching { JSONObject(ctx.assets.open("web/ar_en_motion.json").bufferedReader().readText()).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }.getOrDefault(emptyMap()).also { enM = it }
    private val AR = Regex("[\\u0600-\\u06FF]")
    private var fragKeys: List<Pair<Regex, String>>? = null
    /** Template-built labels mix values with Arabic phrases: swap each known phrase (longest first, whole-word only). */
    private fun frag(x: String, m: Map<String, String>): String { if (!AR.containsMatchIn(x)) return x
        val ks = fragKeys ?: m.entries.sortedByDescending { it.key.length }.map { Regex("(?<![\\u0600-\\u06FF])" + Regex.escape(it.key) + "(?![\\u0600-\\u06FF])") to it.value }.also { fragKeys = it }
        var r = x; for ((re, v) in ks) { if (!AR.containsMatchIn(r)) break; r = re.replace(r, Regex.escapeReplacement(v)) }; return r }
    private fun wantsEn(ctx: Context, fn: String) = (fn.startsWith("MOTION.") || fn == "demoCv") && Lang.en
    private fun en(ctx: Context, fn: String, json: String): String { if (!wantsEn(ctx, fn)) return json; val m = enMap(ctx)
        fun w(x: Any?): Any? = when (x) { is JSONObject -> JSONObject().also { o -> x.keys().forEach { k -> o.put(k, w(x.get(k))) } }; is JSONArray -> JSONArray().also { a -> for (i in 0 until x.length()) a.put(w(x.get(i))) }; is String -> m[x] ?: if ('\n' in x) x.split('\n').joinToString("\n") { l -> m[l] ?: m[l.trim()] ?: frag(l, m) } else frag(x, m); else -> x }
        return runCatching { val t = json.trim(); when { t.startsWith("{") -> w(JSONObject(t)).toString(); t.startsWith("[") -> w(JSONArray(t)).toString(); else -> m[t] ?: frag(json, m) } }.getOrDefault(json) }
    private fun js(a: Any) = when (a) { is JSONObject, is JSONArray -> a.toString(); is String -> JSONObject.quote(a); else -> a.toString() }
}

private const val KEY = "naje-cv-chat-v2"
private fun JSONArray.objs() = (0 until length()).map { getJSONObject(it) }

/** Bounded photo decode (finding 9): downsamples to [maxDim] and applies EXIF rotation, returns null on failure. */
private fun decodeSampledBitmap(stream: java.io.InputStream, maxDim: Int): Bitmap? {
    val bytes = stream.readBytes()
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDim) }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

private fun applyExifRotation(ctx: Context, uri: android.net.Uri, src: Bitmap): Bitmap = runCatching {
    ctx.contentResolver.openInputStream(uri)?.use { ins ->
        val exif = android.media.ExifInterface(ins)
        val rot = when (exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rot == 0f) src else Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(rot) }, true)
    }
}.getOrNull() ?: src

/** Preview thumbnail decode: bounded, off-main-thread caller, null-safe. */
private fun decodeCvPhotoThumb(dataUrl: String): Bitmap? = runCatching {
    val bytes = android.util.Base64.decode(dataUrl.substringAfter("base64,"), android.util.Base64.DEFAULT)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, 512) }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}.getOrNull()
private fun w(ctx: Context, k: String, fb: String = "") = WebData.t(ctx, k, fb.ifEmpty { k.substringAfterLast('.') })

/** G8-027: Port of cleanFirestoreData() from src/utils/firestoreSanitizer.ts. */
private fun cleanCvFirestoreValue(v: Any?): Any? = when (v) {
    null, JSONObject.NULL -> null
    is JSONObject -> JSONObject().also { out ->
        val ks = v.keys()
        while (ks.hasNext()) {
            val k = ks.next()
            val cleaned = cleanCvFirestoreValue(v.opt(k))
            if (cleaned != null) out.put(k, cleaned)
        }
    }
    is JSONArray -> JSONArray().also { out ->
        for (i in 0 until v.length()) {
            val cleaned = cleanCvFirestoreValue(v.opt(i))
            if (cleaned != null) out.put(cleaned)
        }
    }
    is Double -> if (v.isNaN() || v.isInfinite()) 0 else v
    is Float -> if (v.isNaN() || v.isInfinite()) 0 else v
    else -> v
}

/** G8-068: Structured Firestore error logging mirroring NajeCvChat.tsx:276-295. */
private enum class CvFirestoreOp(val wire: String) {
    CREATE("create"),
    UPDATE("update"),
    GET("get"),
    LIST("list"),
    WRITE("write"),
    DELETE("delete"),
}

private fun logCvFirestoreError(error: Throwable, operationType: CvFirestoreOp, path: String?) {
    val errInfo = JSONObject()
        .put("error", error.message ?: error.toString())
        .put("operationType", operationType.wire)
        .put("path", path ?: JSONObject.NULL)
        .put(
            "authInfo",
            JSONObject()
                .put("userId", Backend.uid ?: JSONObject.NULL)
                .put("email", Backend.auth?.currentUser?.email ?: JSONObject.NULL),
        )
    android.util.Log.w("NajeCvChat", "[NajeCvChat Firestore Error] $errInfo")
}

/** G8-025: 1:1 port of absorbFact() from src/lib/cvReactiveResume.ts for fast local extraction before /api/cv/agent. */
private fun absorbCvFact(ctx: Context, cv: JSONObject, raw: String): Pair<JSONObject, String> {
    val text = raw.trim()
    val next = JSONObject(cv.toString())
    if (text.isEmpty()) return next to ""

    fun ensureArray(key: String): JSONArray = next.optJSONArray(key) ?: JSONArray().also { next.put(key, it) }

    val email = Regex("[\\w.+-]+@[\\w.-]+\\.\\w+").find(text)
    if (email != null) {
        next.put("email", email.value)
        return next to (if (Lang.en) "Email" else "الإيميل")
    }

    val phone = Regex("(?:\\+|00)?\\d[\\d\\s-]{7,}\\d").find(text)
    if (phone != null && !Regex("[a-zA-Z\\u0600-\\u06FF]{3,}").containsMatchIn(text.replace(phone.value, ""))) {
        next.put("phone", phone.value.replace(Regex("\\s+"), " "))
        return next to (if (Lang.en) "Phone" else "الجوال")
    }

    val name = Regex("(?:اسمي|أنا|انا|الاسم)\\s+[:：]?\\s*(.{2,48})").find(text)
    if (name != null) {
        next.put("fullName", name.groupValues[1].replace(Regex("\\..*$"), "").trim())
        return next to (if (Lang.en) "Name" else "الاسم")
    }

    val role = Regex("(?:مسمى|وظيفتي|أشتغل|اشتغل|أعمل|اعمل|منصب)\\s+[:：]?\\s*(.{2,80})").find(text)
    if (role != null) {
        val v = role.groupValues[1].trim()
        next.put("headline", v)
        next.put("targetRole", v)
        return next to (if (Lang.en) "Title" else "المسمى")
    }

    val city = Regex("(?:أسكن|اسكن|المدينة|من مدينة)\\s+[:：]?\\s*(.{2,40})").find(text)
    if (city != null) {
        next.put("city", city.groupValues[1].trim())
        return next to (if (Lang.en) "City" else "المدينة")
    }

    val cert = Regex("(?:شهادة|حاصل على|حصلت على)\\s+[:：]?\\s*(.{2,90})").find(text)
    if (cert != null) {
        val row = runCatching { CvJs.obj(ctx, "emptyCertificate") }.getOrElse {
            JSONObject().put("id", "c${System.nanoTime()}").put("issuer", "").put("year", "")
        }.put("name", cert.groupValues[1].trim())
        val kept = JSONArray()
        ensureArray("certificates").objs().filter { it.optString("name").isNotBlank() }.forEach { kept.put(it) }
        kept.put(row)
        next.put("certificates", kept)
        return next to (if (Lang.en) "Certificate" else "شهادة")
    }

    val exp = Regex("(?:خبرة|عملت|اشتغلت)\\s+[:：]?\\s*(.{2,40}?)\\s+(?:في|عند|لدى)\\s+(.{2,40})").find(text)
    if (exp != null) {
        val row = runCatching { CvJs.obj(ctx, "emptyExperience") }.getOrElse {
            JSONObject().put("id", "e${System.nanoTime()}").put("start", "").put("end", "").put("bullets", "")
        }.put("title", exp.groupValues[1].trim()).put("company", exp.groupValues[2].trim())
        val kept = JSONArray()
        ensureArray("experiences").objs().filter { it.optString("title").isNotBlank() || it.optString("company").isNotBlank() }.forEach { kept.put(it) }
        kept.put(row)
        next.put("experiences", kept)
        return next to (if (Lang.en) "Experience" else "خبرة")
    }

    val edu = Regex("(?:تخرجت|درست|تعليم)\\s+[:：]?\\s*(.{2,80})").find(text)
    if (edu != null) {
        val row = runCatching { CvJs.obj(ctx, "emptyEducation") }.getOrElse {
            JSONObject().put("id", "ed${System.nanoTime()}").put("field", "").put("year", "")
        }.put("school", edu.groupValues[1].trim())
        val kept = JSONArray()
        ensureArray("education").objs().filter { it.optString("school").isNotBlank() }.forEach { kept.put(it) }
        kept.put(row)
        next.put("education", kept)
        return next to (if (Lang.en) "Education" else "تعليم")
    }

    val lang = Regex("(?:لغة|أتحدث|اتحدث)\\s+[:：]?\\s*(.{2,40})").find(text)
    if (lang != null) {
        val row = runCatching { CvJs.obj(ctx, "emptyLanguage") }.getOrElse {
            JSONObject().put("id", "l${System.nanoTime()}").put("level", "fluent")
        }.put("name", lang.groupValues[1].trim())
        val kept = JSONArray()
        ensureArray("languages").objs().filter { it.optString("name").isNotBlank() }.forEach { kept.put(it) }
        kept.put(row)
        next.put("languages", kept)
        return next to (if (Lang.en) "Language" else "لغة")
    }

    val project = Regex("(?:مشروع)\\s+[:：]?\\s*(.{2,80})").find(text)
    if (project != null) {
        val row = runCatching { CvJs.obj(ctx, "emptyProject") }.getOrElse {
            JSONObject().put("id", "p${System.nanoTime()}").put("role", "").put("detail", "")
        }.put("name", project.groupValues[1].trim())
        val kept = JSONArray()
        ensureArray("projects").objs().filter { it.optString("name").isNotBlank() }.forEach { kept.put(it) }
        kept.put(row)
        next.put("projects", kept)
        return next to (if (Lang.en) "Project" else "مشروع")
    }

    val prevSummary = next.optString("summary")
    next.put("summary", if (prevSummary.isNotBlank()) "$prevSummary\n$text" else text)
    return next to (if (Lang.en) "Summary" else "النبذة")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CvStudio(preview: Boolean, startTab: Int = 0, gate: Boolean = false) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("naje", Context.MODE_PRIVATE) }
    var cv by remember { mutableStateOf(runCatching {
        if (preview) CvJs.obj(ctx, "demoCv").apply { if (Lang.en) put("lang", "en"); if (gate) put("wizardDone", false); if (PreviewFlags.sub == "photo") put("market", "gulf").put("atsMode", false).apply { runCatching { put("photo", "data:image/jpeg;base64," + android.util.Base64.encodeToString(ctx.assets.open("preview/headshot.jpg").readBytes(), android.util.Base64.NO_WRAP)) } } }
        else CvJs.obj(ctx, "hydrateCv", JSONObject()) }.getOrDefault(JSONObject())) }
    val undo = remember { ArrayDeque<String>() }
    var isDirty by remember { mutableStateOf(false) }
    fun set(next: JSONObject) { undo.addLast(cv.toString()); if (undo.size > 40) undo.removeFirst(); cv = next; isDirty = true }
    fun upd(f: (JSONObject) -> Unit) = set(JSONObject(cv.toString()).also(f))
    var busy by remember { mutableStateOf<String?>(null) }; var toast by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }

    if (gate && !cv.optBoolean("wizardDone")) { CvHero(cv, onStart = { upd { c -> c.put("wizardDone", true) } }, onDemo = { set(CvJs.obj(ctx, "demoCv").put("wizardDone", true)) },
        onImport = { importing = true }, onPatch = { set(it) }); if (importing) CvImport(cv, { importing = false }) { set(it.put("wizardDone", true)); importing = false }; return }

    val docLine = if (cv.optString("lang") == "en") "OUTPUT LANGUAGE: English only. Ignore any earlier instruction to answer in Arabic. Return only the requested text. Never invent employers, metrics, GPA, or certificates."
        else "لغة المخرجات: العربية فقط. أرجع النص المطلوب فقط. لا تخترع جهات عمل أو أرقاماً أو معدلات أو شهادات."
    fun clean(s: String) = s.replace(Regex("^[\"«]|[\"»]$"), "").trim()
    /** G8-054: Exact 1:1 prompts from NajeCv.tsx `polish()` (summary, headline, cover, linkedin, bio, course, exp). */
    fun polish(kind: String, id: String? = null) {
        if (busy != null) return
        busy = kind + (id ?: "")
        scope.launch {
            fun notifyToast(msg: String) {
                toast = msg
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            }
            runCatching {
                val truth = CvJs.const(ctx, "NAJE_CV_TRUTH")
                val facts = CvJs.str(ctx, "cvFactsForPrompt", cv)
                when (kind) {
                    "summary" -> {
                        val s = clean(cvLite("$truth\n${CvJs.str(ctx, "summaryPolishInstruction", cv)}\n$facts\nالملخص الحالي:\n${cv.optString("summary").ifBlank { "لا يوجد" }}\n$docLine"))
                        require(s.isNotBlank())
                        upd { it.put("summary", s) }
                        notifyToast(w(ctx, "cv.toast.summary"))
                    }
                    "headline" -> {
                        val s = clean(cvLite("$truth\nحسّن المسمّى الوظيفي ليكون تصنيف مهني واضح في 3–7 كلمات. لا ترفع الرتبة إن لم تُذكر. أرجع المسمّى فقط.\nالحالي: ${cv.optString("headline").ifBlank { "لا يوجد" }}\n$facts\n$docLine")).lines().first().take(80)
                        require(s.isNotBlank())
                        upd { it.put("headline", s).put("targetRole", s) }
                        notifyToast(w(ctx, "cv.toast.headline"))
                    }
                    "cover" -> {
                        val s = clean(cvLite("$truth\nاكتب خطاب تغطية مهني قصير (120–180 كلمة) من الحقائق التالية فقط. لا تخترع أرقاماً أو جهات أو معدلات أو شهادات. أرجع النص فقط.\n$facts\nإعلان الوظيفة:\n${cv.optString("jobPosting").ifBlank { "غير مرفق" }}\nخطاب حالي:\n${cv.optString("coverLetter").ifBlank { "لا يوجد" }}\n$docLine"))
                        require(s.isNotBlank())
                        upd { it.put("coverLetter", s) }
                        notifyToast(w(ctx, "cv.toast.cover"))
                    }
                    "linkedin" -> {
                        val s = clean(cvLite("$truth\nWrite a LinkedIn About section in the first person, 80–140 words, using ONLY the facts below. Do not invent employers, metrics, GPA, or certificates. Return only the text.\n$facts\nCurrent draft:\n${cv.optString("linkedinAbout").ifBlank { "none" }}\n$docLine"))
                        require(s.isNotBlank())
                        upd { it.put("linkedinAbout", s) }
                        notifyToast(w(ctx, "cv.toast.linkedin"))
                    }
                    "bio" -> {
                        val s = clean(cvLite("$truth\nWrite a short professional bio in two sentences, under 60 words, using ONLY the facts below. Do not invent employers, metrics, GPA, or certificates. Return only the text.\n$facts\nCurrent draft:\n${cv.optString("shortBio").ifBlank { "none" }}\n$docLine"))
                        require(s.isNotBlank())
                        upd { it.put("shortBio", s) }
                        notifyToast(w(ctx, "cv.toast.bio"))
                    }
                    "course" -> {
                        val courses = cv.optJSONArray("courses")?.objs().orEmpty()
                        val idx = if (id != null && id.startsWith("idx:")) id.removePrefix("idx:").toIntOrNull() else null
                        val course = if (idx != null) courses.getOrNull(idx) else courses.firstOrNull { it.optString("id") == id }
                        if (course != null) {
                            val hint = cvLite("$truth\nأجب بجملتين فقط: ما فائدة وضع هذه الدورة في السيرة لهذه الوظيفة؟ نصيحة موضع لا ادّعاء. لا تخترع اعتماداً أو مهارة.\nالدورة: ${course.optString("name")}\nالجهة: ${course.optString("issuer")}\nالمكتسب المكتوب: ${course.optString("gained").ifBlank { "غير مذكور" }}\nالوظيفة المستهدفة: ${cv.optString("targetRole").ifBlank { cv.optString("headline") }}\nأرجع الجملتين فقط.\n$docLine").trim()
                            require(hint.isNotBlank())
                            notifyToast(hint)
                        }
                    }
                    "exp" -> {
                        val exps = cv.optJSONArray("experiences")?.objs().orEmpty()
                        val idx = if (id != null && id.startsWith("idx:")) id.removePrefix("idx:").toIntOrNull() else null
                        val e = if (idx != null) exps.getOrNull(idx) else exps.firstOrNull { it.optString("id") == id }
                        requireNotNull(e)
                        val s = cvLite("$truth\nحوّل مهام هذه الوظيفة إلى 3–5 نقاط سيرة: فعل قوي + ماذا. إن لم يوجد رقم في النص لا تخترع رقماً. سطر لكل نقطة. بدون مقدمات.\nالمسمّى: ${e.optString("title")}\nالجهة: ${e.optString("company")}\nالنص:\n${e.optString("bullets").ifBlank { e.optString("title") }}\n$docLine").trim()
                        require(s.isNotBlank())
                        upd { c ->
                            val arr = c.optJSONArray("experiences") ?: return@upd
                            val t = if (id != null && id.isNotEmpty() && !id.startsWith("idx:")) {
                                itemTargetIndex(arr, id, idx ?: -1).takeIf { it >= 0 }
                            } else if (idx != null) {
                                idx.takeIf { it in 0 until arr.length() }
                            } else null
                            t?.let { arr.optJSONObject(it)?.put("bullets", s) }
                        }
                        notifyToast(w(ctx, "cv.toast.bullets"))
                    }
                }
            }.onFailure {
                val errMsg = if (it is IllegalArgumentException) w(ctx, "cv.toast.fail") else it.message ?: w(ctx, "cv.toast.fail")
                notifyToast(errMsg)
            }
            busy = null
        }
    }

    var pane by remember { mutableStateOf(when (startTab) { 1 -> "details"; 2 -> "preview"; else -> "chat" }) }
    var selectedDetailTab by remember { mutableStateOf("identity") }
    var coach by remember { mutableStateOf(false) }
    var chatId by remember { mutableStateOf(freshCvChatId()) }
    var createdAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var cvModelTier by remember { mutableStateOf("core") } // "core" | "max" (Naje names only)
    var cvThinkingLevel by remember { mutableStateOf("medium") } // "low" | "medium" | "high" | "xhigh"
    var showAtsModal by remember { mutableStateOf(false) }
    var atsJobText by remember { mutableStateOf("") }
    val turns = remember { mutableStateListOf<CvTurn>() }
    var allPreviousCvs by remember { mutableStateOf<List<PreviousCvItem>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var isGeneratingPdf by remember { mutableStateOf(false) }
    var isExportingDocx by remember { mutableStateOf(false) }
    var copiedMsgId by remember { mutableStateOf<String?>(null) }
    // G8-024: Off-screen 1:1 full-resolution A4 sheet (#naje-cv-sheet) reference for high-DPI PDF compilation
    var offscreenSheet by remember { mutableStateOf<android.webkit.WebView?>(null) }
    var offscreenSheetKey by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val dock = rememberComposerDock()
    val focusMgr = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val liveWorkId = remember { "cv_${System.nanoTime()}" }

    // G8-010 + Standing rule: No in-thread pulsing "N"/"ناجي عم يفكر" row; live work shows inside header bot icon (BgHeaderIcon).
    LaunchedEffect(thinking) {
        ChatBusy.generating = thinking
        if (thinking) {
            val lbl = if (Lang.en) "Drafting CV & updating PDF" else "يصيغ السيرة ويحدّث الـ PDF"
            BgTasks.start(liveWorkId, "cv", lbl)
            BgTasks.update(liveWorkId, listOf(lbl))
        } else {
            BgTasks.finish(liveWorkId, "done")
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            ChatBusy.generating = false
            BgTasks.finish(liveWorkId, "done")
        }
    }

    LaunchedEffect(copiedMsgId) {
        if (copiedMsgId != null) {
            delay(2000L)
            copiedMsgId = null
        }
    }

    // Load previous saved CVs from Firestore (ownerId + userId) + local cache (G8-005).
    suspend fun refreshPreviousCvs() {
        if (preview) return
        val local = CvHistoryLocal.loadList(ctx)
        val uid = Backend.uid
        if (uid.isNullOrBlank()) {
            allPreviousCvs = local
            return
        }
        val remote = runCatching {
            val byOwner = runCatching { Backend.fsQuery("chats", mapOf("ownerId" to uid), 100) }
                .onFailure { logCvFirestoreError(it, CvFirestoreOp.LIST, "chats") }
                .getOrDefault(emptyList())
            val byUser = runCatching { Backend.fsQuery("chats", mapOf("userId" to uid), 100) }
                .onFailure { logCvFirestoreError(it, CvFirestoreOp.LIST, "chats") }
                .getOrDefault(emptyList())
            parsePreviousCvs(byOwner + byUser)
        }.onFailure {
            logCvFirestoreError(it, CvFirestoreOp.LIST, "chats")
        }.getOrDefault(emptyList())
        val merged = LinkedHashMap<String, PreviousCvItem>()
        (remote + local).sortedByDescending { it.updatedAt }.forEach { item ->
            if (!merged.containsKey(item.id)) merged[item.id] = item
        }
        allPreviousCvs = merged.values.sortedByDescending { it.updatedAt }
    }

    LaunchedEffect(preview, Backend.uid) {
        if (!preview) refreshPreviousCvs()
    }

    val visiblePreviousCvs = remember(allPreviousCvs, chatId) {
        allPreviousCvs.filter { it.id != chatId }.take(10)
    }

    // G8-027: Reset state immediately when switching chatId and hydrate ONLY from this chatId's localStorage (KEY:chatId) + Firestore doc.
    LaunchedEffect(chatId, Backend.uid, preview) {
        if (preview) return@LaunchedEffect
        isDirty = false
        createdAt = System.currentTimeMillis()
        val emptyCv = runCatching { CvJs.obj(ctx, "hydrateCv", JSONObject()) }.getOrDefault(JSONObject())
        cv = emptyCv
        turns.clear()
        draft = ""
        thinking = false

        val localDoc = CvHistoryLocal.loadSession(ctx, chatId)
        if (localDoc != null) {
            if (localDoc.optLong("createdAt", 0L) > 0L) createdAt = localDoc.optLong("createdAt")
            localDoc.optJSONObject("cvData")?.let { raw ->
                cv = runCatching { CvJs.obj(ctx, "hydrateCv", raw) }.getOrDefault(raw)
            }
            localDoc.optJSONArray("turns")?.let { arr ->
                if (arr.length() > 0) {
                    turns.clear()
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { turns.add(CvTurn.fromJson(it)) }
                }
            }
        }

        val uid = Backend.uid
        if (uid.isNullOrBlank()) return@LaunchedEffect
        runCatching { Backend.fsGet("chats", chatId) }
            .onFailure { logCvFirestoreError(it, CvFirestoreOp.GET, "chats/$chatId") }
            .getOrNull()?.let { data ->
            if (data.optLong("createdAt", 0L) > 0L) createdAt = data.optLong("createdAt")
            data.optJSONObject("cvData")?.let { raw ->
                cv = runCatching { CvJs.obj(ctx, "hydrateCv", raw) }.getOrDefault(raw)
            }
            data.optJSONArray("turns")?.let { arr ->
                if (arr.length() > 0) {
                    turns.clear()
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { turns.add(CvTurn.fromJson(it)) }
                }
            }
        }
    }

    // G8-027: Persist ONLY per-chatId isolated data when the user actually interacted/edited this chat.
    // Local cache (KEY:chatId) writes immediately; Firestore chats/$chatId syncs with 900ms debounce & cleanFirestoreData.
    val cvSnapshot = cv.toString()
    val turnsCount = turns.size
    val lastTurnId = turns.lastOrNull()?.id.orEmpty()
    LaunchedEffect(cvSnapshot, turnsCount, lastTurnId, chatId, isDirty) {
        if (preview || (!isDirty && turns.isEmpty())) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val sanitizedTurns = JSONArray().apply {
            turns.takeLast(30).forEach { t -> put(t.toSanitizedFirestoreJson()) }
        }
        val firstUserText = turns.firstOrNull { it.role == "user" }?.text?.trim().orEmpty()
        val derivedTitle = cv.optString("fullName").trim().takeIf { it.isNotEmpty() }?.let { if (Lang.en) "CV: $it" else "سيرة: $it" }
            ?: cv.optString("headline").trim().takeIf { it.isNotEmpty() }?.let { if (Lang.en) "CV: $it" else "سيرة: $it" }
            ?: firstUserText.takeIf { it.isNotEmpty() }?.take(42)
            ?: "Naje CV"

        // 1. Immediate per-chatId localStorage write under "$KEY:$chatId"
        CvHistoryLocal.saveSession(ctx, chatId, derivedTitle, JSONObject(cvSnapshot), sanitizedTurns, createdAt, now)

        // 2. Debounced Firestore write with cleanFirestoreData sanitization (matches NajeCvChat.tsx:856-900)
        val uid = Backend.uid
        if (uid.isNullOrBlank()) return@LaunchedEffect
        delay(900L)
        runCatching {
            val rawPayload = JSONObject()
                .put("ownerId", uid)
                .put("userId", uid)
                .put("type", "najeCv")
                .put("title", derivedTitle)
                .put("cvData", JSONObject(cvSnapshot))
                .put("turns", sanitizedTurns)
                .put("createdAt", createdAt)
                .put("updatedAt", System.currentTimeMillis())
            val cleaned = cleanCvFirestoreValue(rawPayload) as? JSONObject ?: rawPayload
            Backend.fsSet("chats", chatId, cleaned)
        }.onFailure { err ->
            logCvFirestoreError(err, CvFirestoreOp.WRITE, "chats/$chatId")
        }
    }

    fun startNewCvChat() {
        val prevDirty = isDirty || turns.isNotEmpty()
        chatId = freshCvChatId()
        pane = "chat"
        coach = false
        if (prevDirty && !preview) {
            scope.launch { refreshPreviousCvs() }
        }
    }

    fun openPreviousCv(targetId: String) {
        chatId = targetId
        pane = "chat"
        coach = false
    }

    // G8-015: Speech recognition (ar-SA) with live isListening red state + MicOff + exact error toasts.
    val speechRec = remember {
        if (!preview && SpeechRecognizer.isRecognitionAvailable(ctx)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(ctx) }.getOrNull()
        } else null
    }
    DisposableEffect(speechRec) {
        if (speechRec != null) {
            speechRec.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { isListening = true }
                override fun onBeginningOfSpeech() { isListening = true }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { isListening = false }
                override fun onError(error: Int) {
                    isListening = false
                    when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            Toast.makeText(
                                ctx,
                                if (Lang.en) "Please allow microphone access to start voice dictation"
                                else "اسمح بالوصول للميكروفون عشان تبدأ الإملاء الصوتي",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        SpeechRecognizer.ERROR_CLIENT -> Unit
                        else -> {
                            Toast.makeText(
                                ctx,
                                if (Lang.en) "Voice recognition interrupted, please try again"
                                else "توقّف الإملاء الصوتي، جرّب مرة تانية",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                    if (spoken.isNotEmpty()) {
                        draft = if (draft.isBlank()) spoken else "${draft.trim()} $spoken"
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        onDispose {
            runCatching {
                speechRec?.cancel()
                speechRec?.destroy()
            }
        }
    }

    val micFallbackLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        isListening = false
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                draft = if (draft.isBlank()) spoken else "${draft.trim()} $spoken"
            }
        }
    }

    fun startSpeechRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en-US" else "ar-SA")
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
        }
        if (speechRec != null) {
            runCatching {
                isListening = true
                speechRec.startListening(intent)
            }.onFailure {
                isListening = false
                Toast.makeText(
                    ctx,
                    if (Lang.en) "Voice dictation is not supported on this device"
                    else "الإملاء الصوتي مش مدعوم على هاد الجهاز",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        } else {
            runCatching {
                isListening = true
                micFallbackLauncher.launch(intent)
            }.onFailure {
                isListening = false
                Toast.makeText(
                    ctx,
                    if (Lang.en) "Voice dictation is not supported on this device"
                    else "الإملاء الصوتي مش مدعوم على هاد الجهاز",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startSpeechRecognition()
        } else {
            isListening = false
            Toast.makeText(
                ctx,
                if (Lang.en) "Please allow microphone access to start voice dictation"
                else "اسمح بالوصول للميكروفون عشان تبدأ الإملاء الصوتي",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    fun toggleListening() {
        if (isListening) {
            isListening = false
            runCatching { speechRec?.stopListening() }.onFailure { runCatching { speechRec?.cancel() } }
            return
        }
        if (speechRec != null) {
            val hasPerm = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) {
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                return
            }
        }
        startSpeechRecognition()
    }

    // G8-019, G8-024, G8-051: Async PDF & Word export using off-screen #naje-cv-sheet with 180ms flush, spinner state, and exact Arabic toasts.
    fun triggerDownloadPdf(targetCv: JSONObject = cv) {
        if (isGeneratingPdf) return
        scope.launch {
            isGeneratingPdf = true
            try {
                // Match compileRealPdfBlob 180ms flush before rendering the A4 sheet
                delay(180L)
                val ok = exportPdfWithResult(ctx, targetCv, offscreenSheet, offscreenSheetKey)
                if (ok) {
                    Toast.makeText(
                        ctx,
                        if (Lang.en) "CV PDF ready for download" else "تم تنزيل ملف السيرة الذاتية PDF بنجاح",
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    Toast.makeText(
                        ctx,
                        if (Lang.en) "Could not prepare PDF, please try again" else "ما قدرنا نجهّز ملف الـ PDF، جرّب مرة تانية",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            } catch (err: Throwable) {
                Toast.makeText(
                    ctx,
                    (if (Lang.en) "PDF export failed: " else "حدث خطأ أثناء تحميل الـ PDF: ") + (err.message.orEmpty()),
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                isGeneratingPdf = false
            }
        }
    }

    fun triggerDownloadDocx(targetCv: JSONObject = cv) {
        if (isExportingDocx) return
        scope.launch {
            isExportingDocx = true
            try {
                val ok = exportDocxAsync(ctx, targetCv)
                if (ok) {
                    Toast.makeText(
                        ctx,
                        if (Lang.en) "CV exported as Word successfully" else "تم تصدير السيرة بصيغة Word بنجاح",
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    Toast.makeText(
                        ctx,
                        if (Lang.en) "Could not export Word file" else "ما قدرنا نصدّر ملف Word، جرّب مرة تانية",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            } catch (err: Throwable) {
                Toast.makeText(
                    ctx,
                    (if (Lang.en) "Word export failed: " else "حدث خطأ أثناء تصدير Word: ") + (err.message.orEmpty()),
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                isExportingDocx = false
            }
        }
    }

    LaunchedEffect(turns.size) {
        if (turns.isNotEmpty()) {
            runCatching { listState.animateScrollToItem((turns.size - 1).coerceAtLeast(0)) }
        }
    }

    fun sendCvText(rawInput: String, atsOverride: String? = null) {
        // Owner standing rule: never auto-rewrite/enhance the user's prompt; send as typed.
        val text = rawInput.trim()
        if (text.isBlank() || thinking) return
        if (isListening) {
            isListening = false
            runCatching { speechRec?.stopListening() }
        }
        focusMgr.clearFocus()
        draft = ""
        isDirty = true
        thinking = true
        val activeAts = (atsOverride ?: atsJobText).trim()
        val nowTs = System.currentTimeMillis()
        val historyArr = JSONArray().apply {
            turns.takeLast(10).forEach { m ->
                put(JSONObject().put("role", if (m.role == "naje") "assistant" else "user").put("content", m.text))
            }
        }
        turns.add(CvTurn(id = "u-$nowTs", role = "user", text = text, timestamp = nowTs))

        // G8-025 step 1: Fast local fact extraction pass (absorbFact from cvReactiveResume.ts)
        val (localExtractedCv, localWrote) = absorbCvFact(ctx, cv, text)
        val workingCv = runCatching { CvJs.obj(ctx, "hydrateCv", localExtractedCv) }.getOrDefault(localExtractedCv)
        if (localWrote.isNotEmpty()) {
            set(workingCv)
        }

        scope.launch {
            suspend fun compilePdfAttachmentFor(targetCv: JSONObject): CvPdfAttachment {
                isGeneratingPdf = true
                return try {
                    // Wait 180ms so offscreen #naje-cv-sheet flushes targetCv
                    delay(180L)
                    buildCvPdfAttachment(ctx, targetCv)
                } finally {
                    isGeneratingPdf = false
                }
            }

            try {
                if (Backend.uid.isNullOrBlank()) {
                    throw ApiError(
                        if (Lang.en) "Please sign in to use the smart CV engine."
                        else "سجّل دخولك عشان تستخدم محرك السيرة الذاتية الذكي.",
                        401,
                    )
                }

                // G8-025 step 2: Call autonomous POST /api/cv/agent (matching NajeCvChat.tsx:1076-1162)
                var agentRes: JSONObject? = null
                var agentErr: Throwable? = null
                try {
                    val body = JSONObject()
                        .put("message", text)
                        .put("history", historyArr)
                        .put("cv", JSONObject(workingCv.toString()))
                        .put("model", if (cvModelTier == "max") "max" else "core")
                        .put("thinkingLevel", cvThinkingLevel)
                        .apply {
                            if (activeAts.isNotEmpty()) put("atsJobDescription", activeAts)
                        }
                    agentRes = Backend.call("/api/cv/agent", body)
                } catch (e: ApiError) {
                    if (e.code == 402 || e.insufficient != null) {
                        thinking = false
                        val msg = e.message?.takeIf { it.isNotBlank() }
                            ?: if (Lang.en) "Your balance is not enough to complete this request."
                            else "رصيدك الحالي ما بيكفي لتنفيذ هالطلب."
                        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                        turns.add(
                            CvTurn(
                                id = "n-${System.currentTimeMillis()}",
                                role = "naje",
                                text = msg,
                                timestamp = System.currentTimeMillis(),
                            ),
                        )
                        return@launch
                    }
                    agentErr = e
                } catch (e: Throwable) {
                    agentErr = e
                }

                if (agentRes != null && (agentRes.has("reply") || agentRes.has("cv"))) {
                    if (agentRes.has("newBalance") && !agentRes.isNull("newBalance")) {
                        agentRes.optDouble("newBalance").takeIf { it.isFinite() }?.let { LiveBalance.set(it) }
                    }
                    val finalCv = agentRes.optJSONObject("cv")?.let { rawObj ->
                        runCatching { CvJs.obj(ctx, "hydrateCv", rawObj) }.getOrDefault(rawObj)
                    } ?: workingCv
                    set(finalCv)

                    val agentActions = mutableListOf<String>()
                    agentRes.optJSONArray("actions")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { agentActions.add(it) }
                        }
                    }
                    val updatedFactLabel = agentActions.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                        ?: localWrote.takeIf { it.isNotEmpty() }
                    val customTplName = if (finalCv.optString("template") == "custom") {
                        finalCv.optJSONObject("customTemplate")?.optString("name")?.trim()?.takeIf { it.isNotEmpty() }
                    } else null
                    val shouldCompilePdf = agentRes.optBoolean("generatePdf") ||
                        agentActions.isNotEmpty() ||
                        localWrote.isNotEmpty() ||
                        CV_PDF_TRIGGER_RE.containsMatchIn(text)
                    val shouldAutoDownload = agentRes.optBoolean("autoDownloadPdf") ||
                        CV_DOWNLOAD_TRIGGER_RE.containsMatchIn(text)
                    val shown = brand(agentRes.optString("reply").trim()).ifBlank {
                        if (Lang.en) "Updated your CV and refreshed the live preview."
                        else "تم تحديث السيرة الذاتية وتجهيز المعاينة الحية."
                    }

                    thinking = false
                    val pdfAtt = if (shouldCompilePdf) compilePdfAttachmentFor(finalCv) else null
                    turns.add(
                        CvTurn(
                            id = "n-${System.currentTimeMillis()}",
                            role = "naje",
                            text = shown,
                            updatedFact = updatedFactLabel,
                            actions = agentActions,
                            customTemplateName = customTplName,
                            pdfAttachment = pdfAtt,
                            timestamp = System.currentTimeMillis(),
                        ),
                    )
                    if (shouldAutoDownload) triggerDownloadPdf(finalCv)
                } else {
                    // G8-025 step 3: Structured patch fallback when /api/cv/agent is unavailable, then exact AI Studio error fallback
                    val fallbackAllowed = agentErr !is ApiError || agentErr.code != 401
                    val promptWithAts = if (activeAts.isNotEmpty()) "$text\n\nالوصف الوظيفي المستهدف (ATS):\n$activeAts" else text
                    val raw = if (fallbackAllowed) {
                        runCatching { Backend.askNaje(cvControlPrompt(ctx, workingCv, promptWithAts), cvModelTier) }.getOrNull().orEmpty()
                    } else ""

                    if (raw.isNotBlank()) {
                        val fence = Regex("```json\\s*([\\s\\S]*?)```").find(raw)
                        val ctrl = fence?.groupValues?.getOrNull(1)?.let { runCatching { JSONObject(it) }.getOrNull() }
                        val patchedKeys = mutableListOf<String>()
                        var nextCv = workingCv
                        ctrl?.optJSONObject("patch")?.let { patch ->
                            val cand = JSONObject(workingCv.toString())
                            val keys = patch.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                if (patch.isNull(k)) continue
                                val v = patch.get(k)
                                val old = cand.opt(k)
                                val same = old == null || old == JSONObject.NULL ||
                                    (v is JSONArray && old is JSONArray) ||
                                    (v is JSONObject && old is JSONObject) ||
                                    (v is String && old is String) ||
                                    (v !is JSONArray && v !is JSONObject && old !is JSONArray && old !is JSONObject)
                                if (!same) continue
                                if (v is JSONArray) {
                                    for (i in 0 until v.length()) {
                                        v.optJSONObject(i)?.let { o -> if (o.optString("id").isBlank()) o.put("id", "ai" + System.nanoTime() + i) }
                                    }
                                }
                                cand.put(k, v)
                                patchedKeys.add(cvFieldLabel(k))
                            }
                            if (runCatching { CvJs.obj(ctx, "scoreCv", cand) }.isSuccess) {
                                set(cand)
                                nextCv = cand
                            }
                        }
                        val updatedSection = ctrl?.optString("updatedSection")?.trim().orEmpty()
                        val actions = buildList {
                            ctrl?.optJSONArray("actions")?.let { arr ->
                                for (i in 0 until arr.length()) arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                            }
                            if (isEmpty() && patchedKeys.size > 1) addAll(patchedKeys.distinct())
                        }
                        val updatedFact = updatedSection.ifBlank {
                            patchedKeys.distinct().joinToString(" · ").ifBlank { localWrote }
                        }.takeIf { it.isNotBlank() }
                        val shouldAttachPdf = ctrl?.optBoolean("generatePdf") == true ||
                            actions.isNotEmpty() ||
                            !updatedFact.isNullOrBlank() ||
                            CV_PDF_TRIGGER_RE.containsMatchIn(text)
                        val shown = brand(raw.replace(fence?.value.orEmpty(), "").trim()).ifBlank {
                            if (ctrl != null) (if (Lang.en) "Updated your CV and refreshed the live preview." else "تم تحديث السيرة الذاتية وتجهيز المعاينة الحية.")
                            else raw
                        }
                        thinking = false
                        val pdfAtt = if (shouldAttachPdf) compilePdfAttachmentFor(nextCv) else null
                        turns.add(
                            CvTurn(
                                id = "n-${System.currentTimeMillis()}",
                                role = "naje",
                                text = shown,
                                updatedFact = if (actions.isEmpty()) updatedFact else null,
                                actions = actions,
                                pdfAttachment = pdfAtt,
                                timestamp = System.currentTimeMillis(),
                            ),
                        )
                        if (ctrl?.optBoolean("generatePdf") == true || CV_DOWNLOAD_TRIGGER_RE.containsMatchIn(text)) {
                            triggerDownloadPdf(nextCv)
                        }
                    } else {
                        // Exact AI Studio error fallback (NajeCvChat.tsx:1167-1191)
                        thinking = false
                        val errMsg = brand(agentErr?.message.orEmpty()).ifBlank {
                            if (Lang.en) "Connection error" else "حدث خطأ في الاتصال"
                        }
                        if (localWrote.isEmpty()) {
                            Toast.makeText(ctx, errMsg, Toast.LENGTH_SHORT).show()
                        }
                        val fallbackText = if (localWrote.isNotEmpty()) {
                            if (Lang.en) "Updated **$localWrote** in your CV and refreshed the PDF viewer."
                            else "تم تحديث **$localWrote** بسيرتك الذاتية وتحديث عارض الـ PDF مباشرة."
                        } else {
                            if (Lang.en) "Could not complete the request via the smart agent right now ($errMsg). You can try again or edit via **Details (+)**."
                            else "ما قدرنا نكمّل الطلب عبر الوكيل الذكي هلّق ($errMsg). بتقدر تجرّب مرة تانية أو تعدّل من **التفاصيل (+)**."
                        }
                        val pdfAtt = compilePdfAttachmentFor(workingCv)
                        turns.add(
                            CvTurn(
                                id = "n-${System.currentTimeMillis()}",
                                role = "naje",
                                text = fallbackText,
                                updatedFact = localWrote.takeIf { it.isNotEmpty() },
                                pdfAttachment = pdfAtt,
                                timestamp = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
            } catch (err: Throwable) {
                thinking = false
                val errMsg = brand(err.message.orEmpty()).ifBlank {
                    if (Lang.en) "Connection error" else "حدث خطأ بالاتصال"
                }
                if (localWrote.isEmpty()) {
                    Toast.makeText(ctx, errMsg, Toast.LENGTH_SHORT).show()
                }
                val fallbackText = if (localWrote.isNotEmpty()) {
                    if (Lang.en) "Updated **$localWrote** in your CV and refreshed the PDF viewer."
                    else "تم تحديث **$localWrote** بسيرتك الذاتية وتحديث عارض الـ PDF مباشرة."
                } else {
                    if (Lang.en) "Could not complete the request via the smart agent right now ($errMsg). You can try again or edit via **Details (+)**."
                    else "ما قدرنا نكمّل الطلب عبر الوكيل الذكي هلّق ($errMsg). بتقدر تجرّب مرة تانية أو تعدّل من **التفاصيل (+)**."
                }
                val pdfAtt = compilePdfAttachmentFor(workingCv)
                turns.add(
                    CvTurn(
                        id = "n-${System.currentTimeMillis()}",
                        role = "naje",
                        text = fallbackText,
                        updatedFact = localWrote.takeIf { it.isNotEmpty() },
                        pdfAttachment = pdfAtt,
                        timestamp = System.currentTimeMillis(),
                    ),
                )
            } finally {
                thinking = false
                isGeneratingPdf = false
            }
        }
    }

    val canvasBg = if (IsDark) Color(0xFF0C0D12) else Color.White

    Box(Modifier.fillMaxSize().background(canvasBg)) {
    Column(Modifier.fillMaxSize().background(canvasBg)) {
        val openDrawer = LocalOpenDrawer.current
        // G8-001, G8-002, G8-003, G8-010: Exact transparent header + sidebar toggle + CV title + BgHeaderIcon + compact 3-icon switcher + 3-dot menu
        CvWebHeader(
            name = cv.optString("fullName"),
            pane = pane,
            onToggleSidebar = { openDrawer?.invoke() ?: backDispatcher?.onBackPressed() },
            onPane = { pane = it; coach = false },
            onNewGeneralChat = { NewSpace.open = true },
            onNewCv = { startNewCvChat() },
            onPdf = { triggerDownloadPdf(cv) },
            onWord = { triggerDownloadDocx(cv) },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (pane) {
                "details" -> if (coach) CvCoach(cv, ::upd, { coach = false }) else Box(Modifier.fillMaxSize()) {
                    CvDetailsPane(
                        cv = cv,
                        selectedCategory = selectedDetailTab,
                        onSelectCategory = { selectedDetailTab = it },
                        onUpdate = { nextCv ->
                            val hydrated = runCatching { CvJs.obj(ctx, "hydrateCv", nextCv) }.getOrDefault(nextCv)
                            set(hydrated)
                        },
                        busy = busy,
                        onPolish = ::polish,
                        onOpenPreview = { pane = "preview"; coach = false },
                        onBackToChat = { pane = "chat"; coach = false },
                    )
                    Text(
                        if (Lang.en) "Coach" else "المدرّب",
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF059669))
                            .clickable { coach = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                "preview" -> RealPdfViewerPane(
                    cv = cv,
                    isGeneratingPdf = isGeneratingPdf,
                    isDesigning = thinking,
                    isExportingDocx = isExportingDocx,
                    onSelectTemplate = { tpl ->
                        val next = JSONObject(cv.toString()).apply {
                            put("template", tpl)
                            put("atsMode", tpl == "naje" || tpl == "jadarat")
                        }
                        val hydrated = runCatching { CvJs.obj(ctx, "hydrateCv", next) }.getOrDefault(next)
                        set(hydrated)
                    },
                    onInventDesign = {
                        pane = "chat"
                        coach = false
                        sendCvText("ابتكر لي قالباً وتصميماً ذكياً جديداً ومبتكراً يختلف عن القالب الحالي ويناسب مسماي الوظيفي ومحتوى سيرتي الحالية مع لوحة ألوان متناسقة، ثم حدّث الـ PDF.")
                    },
                    onDownloadPdf = { triggerDownloadPdf(cv) },
                    onDownloadDocx = { triggerDownloadDocx(cv) },
                    onOpenDetails = { pane = "details"; coach = false },
                )
                else -> Box(Modifier.fillMaxSize().background(canvasBg)) {
                    // PushThread keeps the thread scrolled cleanly above the growing dock / keyboard (G8-011)
                    PushThread(listState, dock)

                    if (turns.isEmpty() && !thinking) {
                        // G8-004: Centered empty state with title, subtitle, and exact 5-card starter grid
                        CvEmptyState(
                            bottomPadding = dock.inset() + 12.dp,
                            onSelectPrompt = { promptText ->
                                draft = promptText
                                ComposerFocus.request()
                            },
                        )
                    } else {
                        // Chat message thread (G8-007, G8-008, G8-009, G8-010)
                        val activeBubbleBar = remember { mutableStateOf<Any?>(null) }
                        CompositionLocalProvider(LocalActiveBubbleBar provides activeBubbleBar) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) { detectTapGestures { if (activeBubbleBar.value != null) activeBubbleBar.value = null } },
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 10.dp,
                                bottom = dock.inset() + 20.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            items(turns, key = { it.id }) { turn ->
                                if (turn.role == "user") {
                                    CvUserBubble(turn.text)
                                } else {
                                    CvAssistantTurn(
                                        turn = turn,
                                        copied = copiedMsgId == turn.id,
                                        onReply = { sendCvText(it) },
                                        onPreviewPdf = { pane = "preview"; coach = false },
                                        onDownloadPdf = { triggerDownloadPdf(cv) },
                                        onCopy = {
                                            clipboard.setText(AnnotatedString(turn.text))
                                            copiedMsgId = turn.id
                                            Toast.makeText(
                                                ctx,
                                                if (Lang.en) "Text copied" else "تم نسخ النص",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        },
                                    )
                                }
                            }
                        }
                        }
                    }

                    // G8-011, G8-005, G8-012: Floating fully transparent bottom dock (Previous CVs + Mode Switcher Pills + Composer)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .asDock(dock)
                            .background(Color.Transparent),
                    ) {
                        if (turns.isEmpty() && visiblePreviousCvs.isNotEmpty()) {
                            CvPreviousStrip(
                                items = visiblePreviousCvs,
                                onOpen = { openPreviousCv(it.id) },
                            )
                        }
                        // G8-012: Exact ChatModeSwitcherPills above composer on empty state (currentType="najeCv"), transparent bg
                        if (turns.isEmpty() && !thinking) {
                            CvModeSwitcherPills(
                                currentType = "najeCv",
                                onSelectType = { targetType ->
                                    when (targetType) {
                                        "najeCv" -> Unit
                                        "najePrompt" -> OpenStudio.id = "prompt"
                                        "agent" -> OpenStudio.id = "agent"
                                        "najeDeveloper" -> OpenStudio.id = "dev"
                                        "najeSource" -> OpenStudio.id = "source"
                                        "najeBrand" -> OpenStudio.id = "brand"
                                        "creative" -> OpenStudio.id = "creative"
                                        "workspace_action" -> {
                                            Toast.makeText(
                                                ctx,
                                                if (Lang.en) "Google Connectors are available in settings"
                                                else "موصلات Google متاحة من الإعدادات",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                        else -> {
                                            Prefs.setLastChatType(ctx, targetType)
                                            backDispatcher?.onBackPressed()
                                        }
                                    }
                                },
                            )
                        }
                        if (thinking && turns.lastOrNull()?.role != "assistant") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AgentThinkingIcon(
                                    section = "cv",
                                    running = true,
                                    thought = WorkLive.log,
                                    stepLabels = BgTasks.items.firstOrNull { it.section == "cv" }?.lines.orEmpty(),
                                )
                            }
                        }
                        CvComposerDock(
                            draft = draft,
                            onDraftChange = { draft = it },
                            thinking = thinking,
                            modelTier = cvModelTier,
                            thinkingLevel = cvThinkingLevel,
                            hasAtsJob = atsJobText.isNotBlank(),
                            isListening = isListening,
                            onOpenDetails = { pane = "details"; coach = false },
                            onSelectModelTier = { tier ->
                                cvModelTier = tier
                                cvThinkingLevel = if (tier == "max") "high" else "medium"
                            },
                            onSelectThinkingLevel = { depth -> cvThinkingLevel = depth },
                            onOpenAtsModal = { showAtsModal = true },
                            onMic = { toggleListening() },
                            onSend = { sendCvText(draft) },
                        )
                    }
                }
            }
        }
        toast?.let { m ->
            LaunchedEffect(m) { delay(2600); toast = null }
            Text(m, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = Ink, fontSize = 12.sp)
        }
    }
    // G8-024: Off-screen 1:1 full-resolution A4 sheet (#naje-cv-sheet) for high-DPI PDF compilation (matches NajeCvChat.tsx:1911-1913)
    if (!preview) {
        OffscreenCvSheet(
            cv = cv,
            onSheetReady = { wv, key ->
                offscreenSheet = wv
                offscreenSheetKey = key
            },
        )
    }
    }
    if (showAtsModal) {
        CvAtsModal(
            jobText = atsJobText,
            onJobTextChange = { atsJobText = it },
            thinking = thinking,
            onDismiss = { showAtsModal = false },
            onAnalyzeNow = { jobDesc ->
                showAtsModal = false
                pane = "chat"
                coach = false
                sendCvText(
                    "حلّل الوصف الوظيفي المرفق وطابق سيرتي الذاتية معه لرفع درجة التوافق مع أنظمة ATS، ثم حدّث السيرة وأخبرني بالفجوات والكلمات المفتاحية المضافة.",
                    atsOverride = jobDesc,
                )
            },
        )
    }
    if (importing) CvImport(cv, { importing = false }) { set(it); importing = false }
}

/* ---------------- Website NajeCvChat shell (G8-001 .. G8-011) ---------------- */

private val LuPlusBoldCv: ImageVector by lazy { lu("plus-bold-cv", "M5 12h14", "M12 5v14", sw = 2.5f) }
private val LuMessageSquarePlusCv: ImageVector by lazy {
    lu("message-square-plus-cv", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z", "M12 8v6", "M9 11h6")
}
private val LuMaximize2Cv: ImageVector by lazy {
    lu("maximize-2-cv", "M15 3h6v6", "m21 3-7 7", "m3 21 7-7", "M9 21H3v-6")
}
private val LuFolderKanbanCv: ImageVector by lazy {
    lu("folder-kanban-cv", "M4 20h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.93a2 2 0 0 1-1.66-.9l-.82-1.2A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13c0 1.1.9 2 2 2Z", "M8 10v4", "M12 10v2", "M16 10v6")
}
private val LuBriefcaseCv: ImageVector by lazy {
    lu("briefcase-cv", "M16 20V4a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16", "M4 6H20A2 2 0 0 1 22 8V18A2 2 0 0 1 20 20H4A2 2 0 0 1 2 18V8A2 2 0 0 1 4 6z")
}
private val LuGraduationCapCv: ImageVector by lazy {
    lu("graduation-cap-cv", "M21.42 10.922a1 1 0 0 0-.019-1.838L12.83 5.18a2 2 0 0 0-1.66 0L2.6 9.08a1 1 0 0 0 0 1.832l8.57 3.908a2 2 0 0 0 1.66 0z", "M22 10v6", "M6 12.5V16a6 3 0 0 0 12 0v-3.5")
}
private val LuTargetCv: ImageVector by lazy {
    lu("target-cv", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0 -20", "M12 6a6 6 0 1 0 0 12a6 6 0 1 0 0 -12", "M12 10a2 2 0 1 0 0 4a2 2 0 1 0 0 -4")
}
private val LuMicOffCv: ImageVector by lazy {
    lu("mic-off-cv", "M12 19v3", "M15 9.34V5a3 3 0 0 0-5.68-1.33", "M16.95 16.95A7 7 0 0 1 5 12v-2", "M18.89 13.23A7 7 0 0 0 19 12v-2", "m2 2 20 20", "M9 9v3a3 3 0 0 0 5.12 2.12")
}
private val LuZoomInCv: ImageVector by lazy {
    lu("zoom-in-cv", "M11 3a8 8 0 1 0 0 16a8 8 0 1 0 0 -16", "m21 21-4.35-4.35", "M11 8v6", "M8 11h6")
}
private val LuZoomOutCv: ImageVector by lazy {
    lu("zoom-out-cv", "M11 3a8 8 0 1 0 0 16a8 8 0 1 0 0 -16", "m21 21-4.35-4.35", "M8 11h6")
}
private val LuUserRoundCv: ImageVector by lazy {
    lu("user-round-cv", "M12 3a5 5 0 1 0 0 10a5 5 0 1 0 0 -10", "M20 21a8 8 0 0 0-16 0")
}
private val LuImagePlusCv: ImageVector by lazy {
    lu("image-plus-cv", "M16 5h6", "M19 2v6", "M21 11.5V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h7.5", "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21", "M9 7a2 2 0 1 0 0 4a2 2 0 1 0 0 -4")
}
private val LuPhoneCv: ImageVector by lazy {
    lu("phone-cv", "M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z")
}
private val LuAwardCv: ImageVector by lazy {
    lu("award-cv", "m15.477 12.89 1.515 8.526a.5.5 0 0 1-.81.47l-3.58-2.687a1 1 0 0 0-1.197 0l-3.586 2.686a.5.5 0 0 1-.81-.469l1.514-8.526", "M12 2a6 6 0 1 0 0 12a6 6 0 1 0 0 -12")
}
private val LuLanguagesCv: ImageVector by lazy {
    lu("languages-cv", "m5 8 6 6", "m4 14 6-6 2-3", "M2 5h12", "M7 2h1", "m22 22-5-10-5 10", "M14 18h6")
}
private val LuBotCv: ImageVector by lazy {
    lu("bot-cv", "M12 8V4H8", "M6 8H18A2 2 0 0 1 20 10V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V10A2 2 0 0 1 6 8z", "M2 14h2", "M20 14h2", "M15 13v2", "M9 13v2")
}
private val LuBookOpenCv: ImageVector by lazy {
    lu("book-open-cv", "M12 7v14", "M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z")
}
private val LuHardDriveCv: ImageVector by lazy {
    lu("hard-drive-cv", "M22 12H2", "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z", "M6 16h.01", "M10 16h.01")
}
private val LuMic2Cv: ImageVector by lazy {
    lu("mic-2-cv", "m12 8-9.04 9.06a2.82 2.82 0 1 0 3.98 3.98L16 12", "M17 2a5 5 0 1 0 0 10a5 5 0 1 0 0 -10")
}
private val LuCpuCv: ImageVector by lazy {
    lu("cpu-cv", "M4 6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z", "M9 9h6v6H9z", "M9 1v3", "M15 1v3", "M9 20v3", "M15 20v3", "M20 9h3", "M20 14h3", "M1 9h3", "M1 14h3")
}

private val CV_PDF_TRIGGER_RE = Regex("pdf|بي دي اف|ملف|سيرة|قالب|تصميم|اطبع|انشئ|أنشئ", RegexOption.IGNORE_CASE)
private val CV_DOWNLOAD_TRIGGER_RE = Regex("حمل|حمّل|تنزيل|download", RegexOption.IGNORE_CASE)

private val CV_PHRASES_AR = listOf(
    "اطلب تصميم قالب مخصص وبناء سيرتك الذاتية ورح أنفّذ كل شي فوراً…",
    "احكي: ابتكرلي تصميم عصري بألوان داكنة لمهندس برمجيات…",
    "اطلب تعديل أي خبرة أو إعادة ترتيب الأقسام أو إضافة قسم مخصص…",
    "احكي: جهّز السيرة بصيغة ATS وحمّل ملف الـ PDF…",
)
private val CV_PHRASES_EN = listOf(
    "Ask to design a custom template and build your CV right away…",
    "Say: Create a modern dark-accent CV for a software engineer…",
    "Ask to edit any experience, reorder sections, or add a custom section…",
    "Say: Format as ATS-friendly and export the PDF…",
)

private data class CvPromptStarter(
    val id: String,
    val labelAr: String,
    val shortLabelAr: String,
    val labelEn: String,
    val shortLabelEn: String,
    val promptAr: String,
    val promptEn: String,
    val icon: ImageVector,
)

private val CV_SUGGESTED_PROMPTS = listOf(
    CvPromptStarter(
        id = "build-cv",
        labelAr = "اعمل لي سيرة ذاتية...",
        shortLabelAr = "سيرة ذاتية جديدة",
        labelEn = "Build me a CV...",
        shortLabelEn = "New CV",
        promptAr = "اعمل لي سيرة ذاتية احترافية بهذه البيانات:\nالاسم: \nالمسمى الوظيفي: \nرقم الجوال: \nالبريد الإلكتروني: \nالمدينة: \nالمؤهل والخبرات: \nأبرز المهارات: ",
        promptEn = "Build me a professional CV with these details:\nName: \nJob Title: \nPhone: \nEmail: \nCity: \nEducation & Experience: \nKey Skills: ",
        icon = LuFileText,
    ),
    CvPromptStarter(
        id = "ats-cv",
        labelAr = "سيرة متوافقة مع ATS...",
        shortLabelAr = "سيرة ATS ذكية",
        labelEn = "ATS-friendly CV...",
        shortLabelEn = "Smart ATS CV",
        promptAr = "صمّم لي سيرة ذاتية متوافقة مع أنظمة ATS بالبيانات التالية:\nالاسم: \nالوظيفة المستهدفة: \nرقم الجوال والبريد: \nسنوات الخبرة: \nالمهارات الأساسية: ",
        promptEn = "Design an ATS-friendly CV with these details:\nName: \nTarget Role: \nPhone & Email: \nYears of Experience: \nCore Skills: ",
        icon = LuSparkles,
    ),
    CvPromptStarter(
        id = "custom-template",
        labelAr = "ابتكر لي قالباً مخصصاً...",
        shortLabelAr = "ابتكار قالب خاص",
        labelEn = "Create a custom template...",
        shortLabelEn = "Custom template",
        promptAr = "ابتكر لي قالباً وتصميماً ذكياً مخصصاً للسيرة الذاتية:\nالتخصص / المجال: \nالأسلوب والألوان المفضلة: \nالاسم والمسمى: \nرقم الجوال والبريد: \nأهم المشاريع والخبرات: ",
        promptEn = "Create a custom CV design and layout:\nField / Specialty: \nPreferred Style & Colors: \nName & Title: \nPhone & Email: \nKey Projects & Experience: ",
        icon = LuFolderKanbanCv,
    ),
    CvPromptStarter(
        id = "add-experience",
        labelAr = "أضف خبرة ومؤهلات...",
        shortLabelAr = "إضافة خبرة عمل",
        labelEn = "Add experience & education...",
        shortLabelEn = "Add experience",
        promptAr = "أضف هذه الخبرة والمؤهلات إلى سيرتي الذاتية:\nالمسمى الوظيفي: \nاسم الشركة: \nالفترة (من - إلى): \nأبرز الإنجازات: \nالشهادة أو التخصص الجامعي: ",
        promptEn = "Add this experience and education to my CV:\nJob Title: \nCompany: \nPeriod (From - To): \nKey Achievements: \nDegree / Major: ",
        icon = LuBriefcaseCv,
    ),
    CvPromptStarter(
        id = "upgrade-pdf",
        labelAr = "طوّر سيرتي وجهّز PDF...",
        shortLabelAr = "تطوير وتنسيق PDF",
        labelEn = "Upgrade CV & prep PDF...",
        shortLabelEn = "Upgrade & PDF",
        promptAr = "طوّر صياغة سيرتي الذاتية وجهزها بصيغة PDF احترافية:\nالاسم: \nالوظيفة المستهدفة: \nنبذة مختصرة عني: \nاللغات والدورات: ",
        promptEn = "Polish my CV wording and prepare a professional PDF:\nName: \nTarget Role: \nBrief Summary: \nLanguages & Courses: ",
        icon = LuGraduationCapCv,
    ),
)

private data class CvPdfAttachment(
    val filename: String,
    val templateName: String,
    val generatedAt: Long,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("filename", filename)
        .put("templateName", templateName)
        .put("generatedAt", generatedAt)

    companion object {
        fun fromJson(o: JSONObject?): CvPdfAttachment? {
            if (o == null) return null
            val fn = o.optString("filename").trim()
            if (fn.isEmpty()) return null
            return CvPdfAttachment(
                filename = fn,
                templateName = o.optString("templateName").ifBlank { if (Lang.en) "Gulf Official" else "الخليجي الرسمي" },
                generatedAt = o.optLong("generatedAt", System.currentTimeMillis()),
            )
        }
    }
}

private data class CvTurn(
    val id: String,
    val role: String,
    val text: String,
    val updatedFact: String? = null,
    val actions: List<String> = emptyList(),
    val customTemplateName: String? = null,
    val pdfAttachment: CvPdfAttachment? = null,
    val timestamp: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("role", role)
        .put("text", text)
        .put("timestamp", timestamp)
        .apply {
            if (!updatedFact.isNullOrBlank()) put("updatedFact", updatedFact)
            if (actions.isNotEmpty()) put("actions", JSONArray(actions))
            if (!customTemplateName.isNullOrBlank()) put("customTemplateName", customTemplateName)
            pdfAttachment?.let { put("pdfAttachment", it.toJson()) }
        }

    /** G8-027: Sanitized turn payload matching NajeCvChat.tsx:858-873 (omits transient blobUrl, preserves filename/templateName/generatedAt). */
    fun toSanitizedFirestoreJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("role", role)
        .put("text", text)
        .put("timestamp", if (timestamp > 0L) timestamp else System.currentTimeMillis())
        .apply {
            if (!updatedFact.isNullOrBlank()) put("updatedFact", updatedFact)
            if (actions.isNotEmpty()) put("actions", JSONArray(actions))
            if (!customTemplateName.isNullOrBlank()) put("customTemplateName", customTemplateName)
            pdfAttachment?.let {
                put(
                    "pdfAttachment",
                    JSONObject()
                        .put("filename", it.filename)
                        .put("templateName", it.templateName)
                        .put("generatedAt", it.generatedAt),
                )
            }
        }

    companion object {
        fun fromJson(o: JSONObject): CvTurn {
            val acts = mutableListOf<String>()
            o.optJSONArray("actions")?.let { arr ->
                for (i in 0 until arr.length()) arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { acts.add(it) }
            }
            return CvTurn(
                id = o.optString("id").ifBlank { "t-${System.nanoTime()}" },
                role = o.optString("role", "naje"),
                text = o.optString("text"),
                updatedFact = o.optString("updatedFact").takeIf { it.isNotBlank() },
                actions = acts,
                customTemplateName = o.optString("customTemplateName").takeIf { it.isNotBlank() },
                pdfAttachment = CvPdfAttachment.fromJson(o.optJSONObject("pdfAttachment")),
                timestamp = o.optLong("timestamp", System.currentTimeMillis()),
            )
        }
    }
}

private data class PreviousCvItem(
    val id: String,
    val title: String,
    val fullName: String,
    val headline: String,
    val templateLabel: String,
    val updatedAt: Long,
)

private fun freshCvChatId(): String = "cv_" + UUID.randomUUID().toString().replace("-", "").take(20)

private fun templateDisplayLabel(cv: JSONObject): String {
    val tpl = cv.optString("template", "gulf").ifBlank { "gulf" }
    if (tpl == "custom") {
        val customName = cv.optJSONObject("customTemplate")?.optString("name")?.trim()
        if (!customName.isNullOrBlank()) return customName
    }
    return if (Lang.en) {
        when (tpl) {
            "gulf" -> "Gulf Official"
            "naje" -> "Naje ATS"
            "jadarat" -> "Jadarat Official"
            "gold" -> "Executive Gold"
            "modern" -> "Modern Split"
            "academic" -> "Academic"
            "custom" -> "Custom Smart Design"
            else -> "Gulf Official"
        }
    } else {
        when (tpl) {
            "gulf" -> "الخليجي الرسمي"
            "naje" -> "ناجي ATS"
            "jadarat" -> "جدارات الحكومي"
            "gold" -> "التنفيذي الذهبي"
            "modern" -> "العصري الجانبي"
            "academic" -> "الأكاديمي البحثي"
            "custom" -> "تصميم ذكي مخصص"
            else -> "الخليجي الرسمي"
        }
    }
}

private fun formatCvRelativeDate(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val diffMs = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    if (mins < 1) return if (Lang.en) "Now" else "الآن"
    if (mins < 60) return if (Lang.en) "${mins}m ago" else "منذ $mins د"
    val hours = mins / 60
    if (hours < 24) return if (Lang.en) "${hours}h ago" else "منذ $hours س"
    val days = hours / 24
    if (days < 7) return if (Lang.en) "${days}d ago" else "منذ $days ي"
    return runCatching {
        SimpleDateFormat("d MMM", if (Lang.en) Locale.ENGLISH else Locale("ar")).format(Date(timestamp))
    }.getOrDefault("")
}

private fun buildCvPdfAttachment(ctx: Context, cv: JSONObject): CvPdfAttachment {
    val base = runCatching { CvJs.str(ctx, "fileBase", cv) }.getOrNull()?.takeIf { it.isNotBlank() } ?: "naje-cv"
    return CvPdfAttachment(
        filename = "$base.pdf",
        templateName = templateDisplayLabel(cv),
        generatedAt = System.currentTimeMillis(),
    )
}

private fun cvFieldLabel(key: String): String = if (Lang.en) {
    when (key) {
        "fullName" -> "Full name"
        "headline" -> "Headline"
        "summary" -> "Summary"
        "targetRole" -> "Target role"
        "email" -> "Email"
        "phone" -> "Phone"
        "city", "country" -> "Location"
        "linkedin", "portfolio", "github" -> "Links"
        "skills" -> "Skills"
        "experiences" -> "Experience"
        "education" -> "Education"
        "languages" -> "Languages"
        "projects" -> "Projects"
        "certificates" -> "Certificates"
        "courses" -> "Courses"
        "template" -> "Template"
        else -> key
    }
} else {
    when (key) {
        "fullName" -> "الاسم الكامل"
        "headline" -> "المسمى الوظيفي"
        "summary" -> "النبذة التنفيذية"
        "targetRole" -> "الوظيفة المستهدفة"
        "email" -> "البريد الإلكتروني"
        "phone" -> "رقم الجوال"
        "city", "country" -> "الموقع"
        "linkedin", "portfolio", "github" -> "الروابط"
        "skills" -> "المهارات"
        "experiences" -> "الخبرات الوظيفية"
        "education" -> "المؤهلات التعليمية"
        "languages" -> "اللغات"
        "projects" -> "المشاريع"
        "certificates" -> "الشهادات"
        "courses" -> "الدورات"
        "template" -> "القالب"
        else -> key
    }
}

private fun parsePreviousCvs(docs: List<JSONObject>): List<PreviousCvItem> {
    val byId = LinkedHashMap<String, JSONObject>()
    docs.forEach { d ->
        val id = d.optString("_id").ifBlank { d.optString("id") }
        if (id.isNotBlank()) byId[id] = d
    }
    val out = ArrayList<PreviousCvItem>()
    for ((id, data) in byId) {
        if (data.optString("type") != "najeCv") continue
        val rawCv = data.optJSONObject("cvData") ?: JSONObject()
        val turnsArr = data.optJSONArray("turns")
        var userTurnsCount = 0
        var firstUserPrompt = ""
        if (turnsArr != null) {
            for (i in 0 until turnsArr.length()) {
                val t = turnsArr.optJSONObject(i) ?: continue
                if (t.optString("role") == "user") {
                    userTurnsCount++
                    if (firstUserPrompt.isEmpty()) firstUserPrompt = t.optString("text").trim()
                }
            }
        }
        val exps = rawCv.optJSONArray("experiences")
        var hasExp = false
        if (exps != null) {
            for (i in 0 until exps.length()) {
                val e = exps.optJSONObject(i) ?: continue
                if (e.optString("title").isNotBlank() || e.optString("company").isNotBlank()) {
                    hasExp = true; break
                }
            }
        }
        val hasContent = rawCv.optString("fullName").isNotBlank() ||
            rawCv.optString("headline").isNotBlank() ||
            rawCv.optString("targetRole").isNotBlank() ||
            rawCv.optString("summary").isNotBlank() ||
            hasExp
        if (!hasContent && userTurnsCount == 0) continue

        val fullName = rawCv.optString("fullName").trim()
        val cleanTitle = data.optString("title").trim().ifEmpty {
            when {
                fullName.isNotEmpty() -> if (Lang.en) "CV: $fullName" else "سيرة: $fullName"
                firstUserPrompt.isNotEmpty() -> firstUserPrompt.take(40)
                else -> if (Lang.en) "CV" else "سيرة ذاتية"
            }
        }
        out.add(
            PreviousCvItem(
                id = id,
                title = cleanTitle,
                fullName = fullName,
                headline = rawCv.optString("headline").trim().ifEmpty { rawCv.optString("targetRole").trim() },
                templateLabel = templateDisplayLabel(rawCv),
                updatedAt = data.optLong("updatedAt", data.optLong("createdAt", 0L)),
            ),
        )
    }
    return out.sortedByDescending { it.updatedAt }
}

private object CvHistoryLocal {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("naje_cv_sessions_v1", Context.MODE_PRIVATE)
    private fun sessionKey(id: String) = "$KEY:$id"

    fun saveSession(ctx: Context, id: String, title: String, cv: JSONObject, turns: JSONArray, createdAt: Long, updatedAt: Long) {
        runCatching {
            val cvCopy = JSONObject(cv.toString())
            val doc = JSONObject()
                .put("_id", id)
                .put("type", "najeCv")
                .put("title", title)
                .put("cv", cvCopy)
                .put("cvData", JSONObject(cvCopy.toString()))
                .put("turns", turns)
                .put("createdAt", createdAt)
                .put("updatedAt", updatedAt)
            val p = prefs(ctx)
            p.edit().putString(sessionKey(id), doc.toString()).apply()
            val idx = JSONArray(p.getString("index", "[]") ?: "[]")
            val next = ArrayList<String>()
            next.add(id)
            for (i in 0 until idx.length()) {
                val cur = idx.optString(i)
                if (cur.isNotBlank() && cur != id && next.size < 20) next.add(cur)
            }
            p.edit().putString("index", JSONArray(next).toString()).apply()
        }
    }

    fun loadSession(ctx: Context, id: String): JSONObject? = runCatching {
        val p = prefs(ctx)
        val raw = p.getString(sessionKey(id), null) ?: p.getString("s_$id", null)
        raw?.let { JSONObject(it) }
    }.getOrNull()

    fun loadList(ctx: Context): List<PreviousCvItem> = runCatching {
        val p = prefs(ctx)
        val idx = JSONArray(p.getString("index", "[]") ?: "[]")
        val docs = ArrayList<JSONObject>()
        for (i in 0 until idx.length()) {
            val id = idx.optString(i)
            val raw = p.getString(sessionKey(id), null) ?: p.getString("s_$id", null)
            raw?.let { runCatching { JSONObject(it) }.getOrNull() }?.let { docs.add(it) }
        }
        parsePreviousCvs(docs)
    }.getOrDefault(emptyList())
}

private fun cvControlPrompt(ctx: Context, cv: JSONObject, text: String): String {
    val facts = runCatching { CvJs.str(ctx, "cvFactsForPrompt", cv) }.getOrDefault(cv.toString().take(4000))
    return """أنت ناجي CV. حدّث السيرة من رسالة المستخدم فقط، ولا تخترع جهات أو أرقاماً لم تُذكر.
الحالة:
$facts
إن كان في تحديث، اختم الرد ببلوك json واحد فيه patch للحقول التي تغيّرت وgeneratePdf إذا طلب الملف.
حقول patch المسموحة بأسمائها الحرفية: fullName, headline, summary, targetRole, email, phone, city, country, linkedin, portfolio, skills (نص مفصول بفواصل), experiences [{title,company,city,start,end,current,bullets (نص، كل بلت بسطر)}], education [{school,degreeLevel,field,year}], languages [{name,level}]. المصفوفات تُستبدل كاملة، فأعد الموجود مع التعديل. لا تضع حقولاً غير مذكورة.
```json
{"updatedSection":"...","actions":[],"generatePdf":false,"patch":{}}
```
الرسالة:
$text"""
}

/** G8-001, G8-002, G8-003, G8-010: Transparent header matching NajeCvChat.tsx:1205-1349 + BgHeaderIcon for live thinking. */
@Composable
private fun CvWebHeader(
    name: String,
    pane: String,
    onToggleSidebar: () -> Unit,
    onPane: (String) -> Unit,
    onNewGeneralChat: () -> Unit,
    onNewCv: () -> Unit,
    onPdf: () -> Unit,
    onWord: () -> Unit,
) {
    val dark = IsDark
    val emerald = if (dark) Color(0xFF34D399) else Color(0xFF059669)
    val blue = if (dark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val clusterBg = if (dark) Color(0xE618181B) else Color(0xE6FFFFFF)
    val clusterBorder = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
    val activeBg = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)
    val inactiveIcon = if (dark) Color(0xFFA1A1AA) else Color(0xFF6B7280)
    val titleColor = if (dark) Color.White else Color(0xFF111827)
    val toggleIconTint = if (dark) Color(0xFFD1D5DB) else Color(0xFF374151)
    var showHeaderMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(Color.Transparent)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Start side (visual right in RTL): Sidebar toggle + Clean CV title
        Row(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5))
                    .border(1.dp, clusterBorder, CircleShape)
                    .clickable(onClick = onToggleSidebar)
                    .semantics { contentDescription = if (Lang.en) "Toggle sidebar" else "القائمة الجانبية" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuPanelRight, null, Modifier.size(18.dp), tint = toggleIconTint)
            }
            Text(
                text = name.trim().ifBlank { if (Lang.en) "CV" else "السيرة الذاتية" },
                modifier = if (name.isBlank()) Modifier else Modifier
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5))
                    .border(1.dp, clusterBorder, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                color = titleColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // End side (visual left in RTL): Header bot icon (live work) + Compact 3-icon switcher & 3-dots menu
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Standing rule + G8-010: live work shows inside header bot icon
            BgHeaderIcon(section = "cv")

            val pillShape = CircleShape
            Row(
                modifier = Modifier
                    .shadow(1.dp, pillShape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
                    .clip(pillShape)
                    .background(clusterBg)
                    .border(1.dp, clusterBorder, pillShape)
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // 1. Chat tab (MessageSquare)
                val chatOn = pane == "chat"
                val btnShape = CircleShape
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .pressScale(.95f)
                        .then(if (chatOn) Modifier.shadow(1.dp, btnShape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000)) else Modifier)
                        .clip(btnShape)
                        .background(if (chatOn) activeBg else Color.Transparent)
                        .clickable { onPane("chat") }
                        .semantics { contentDescription = if (Lang.en) "Chat" else "الدردشة" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuMessageSquare, null, Modifier.size(15.dp), tint = if (chatOn) emerald else inactiveIcon)
                }

                // 2. Details tab (Plus stroke-[2.5])
                val detailsOn = pane == "details"
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .pressScale(.95f)
                        .then(if (detailsOn) Modifier.shadow(1.dp, btnShape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000)) else Modifier)
                        .clip(btnShape)
                        .background(if (detailsOn) activeBg else Color.Transparent)
                        .clickable { onPane("details") }
                        .semantics { contentDescription = if (Lang.en) "Details" else "التفاصيل" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuPlusBoldCv, null, Modifier.size(15.dp), tint = if (detailsOn) emerald else inactiveIcon)
                }

                // Hairline separator
                Box(
                    Modifier
                        .padding(horizontal = 2.dp)
                        .width(1.dp)
                        .height(16.dp)
                        .background(clusterBorder),
                )

                // 3. Three-dots menu (MoreVertical + G8-003 dropdown)
                Box {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .pressScale(.95f)
                            .clip(btnShape)
                            .background(
                                if (showHeaderMenu) (if (dark) Color(0xFF27272A) else Color(0xFF18181B))
                                else Color.Transparent,
                            )
                            .clickable { showHeaderMenu = !showHeaderMenu }
                            .semantics { contentDescription = if (Lang.en) "CV options" else "خيارات السيرة الذاتية" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            LuEllipsisVertical,
                            null,
                            Modifier.size(15.dp),
                            tint = if (showHeaderMenu) Color.White else inactiveIcon,
                        )
                    }

                    DropdownMenu(
                        expanded = showHeaderMenu,
                        onDismissRequest = { showHeaderMenu = false },
                        modifier = Modifier
                            .width(224.dp)
                            .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        containerColor = if (dark) Color(0xFF161923) else Color.White,
                        shadowElevation = 10.dp,
                    ) {
                        val itemText = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
                        val mutedIcon = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
                        val zincIcon = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
                        val sepColor = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)

                        @Composable
                        fun MenuRow(icon: ImageVector, iconTint: Color, label: String, onClick: () -> Unit) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showHeaderMenu = false
                                        onClick()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(icon, null, Modifier.size(16.dp), tint = iconTint)
                                Text(label, color = itemText, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }

                        MenuRow(
                            icon = LuMessageSquarePlusCv,
                            iconTint = zincIcon,
                            label = if (Lang.en) "Start New Chat" else "بدء دردشة جديدة",
                            onClick = onNewGeneralChat,
                        )
                        MenuRow(
                            icon = LuNewChat,
                            iconTint = emerald,
                            label = if (Lang.en) "New CV" else "سيرة ذاتية جديدة",
                            onClick = onNewCv,
                        )
                        HorizontalDivider(Modifier.padding(vertical = 4.dp, horizontal = 8.dp), thickness = 1.dp, color = sepColor)
                        MenuRow(
                            icon = LuMaximize2Cv,
                            iconTint = mutedIcon,
                            label = if (Lang.en) "Preview PDF" else "معاينة ملف PDF",
                            onClick = { onPane("preview") },
                        )
                        HorizontalDivider(Modifier.padding(vertical = 4.dp, horizontal = 8.dp), thickness = 1.dp, color = sepColor)
                        MenuRow(
                            icon = LuDownload,
                            iconTint = emerald,
                            label = if (Lang.en) "Download PDF" else "تحميل PDF",
                            onClick = onPdf,
                        )
                        MenuRow(
                            icon = LuFileText,
                            iconTint = blue,
                            label = if (Lang.en) "Export Word" else "تصدير Word",
                            onClick = onWord,
                        )
                    }
                }
            }
        }
    }
}

/** G8-004: Centered empty state with title, subtitle, and exact 5-card starter grid (2x2 + centered 5th card). */
@Composable
private fun CvEmptyState(bottomPadding: androidx.compose.ui.unit.Dp, onSelectPrompt: (String) -> Unit) {
    val dark = IsDark
    val titleColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val subColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val cardBg = if (dark) Color(0xFF131620) else Color(0xFFF8F8FA)
    val cardBorder = if (dark) Color(0xE627272A) else Color(0xE6E4E4E7)
    val iconBoxBg = if (dark) Color(0xE627272A) else Color.White
    val iconBoxBorder = if (dark) Color(0xFF3F3F46) else Color(0xCCE4E4E7)
    val iconTint = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
    val labelColor = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Standing rule: system default font (no serif override)
        Text(
            text = if (Lang.en) "Your CV" else "سيرتك الذاتية",
            color = titleColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
        Text(
            text = if (Lang.en) "Pick a starting point to fill your details, or type your request directly" else "اختار نقطة بداية لتعبّي بياناتك جوا الصندوق، أو اكتب طلبك مباشرة",
            color = subColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
        )

        @Composable
        fun StarterCard(item: CvPromptStarter, modifier: Modifier) {
            Row(
                modifier = modifier
                    .pressScale(.97f)
                    .najeEmptyCard(12.dp)
                    .clickable { onSelectPrompt(if (Lang.en) item.promptEn else item.promptAr) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(iconBoxBg)
                        .border(1.dp, iconBoxBorder, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(item.icon, null, Modifier.size(12.dp), tint = iconTint)
                }
                Text(
                    text = if (Lang.en) item.shortLabelEn else item.shortLabelAr,
                    color = labelColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StarterCard(CV_SUGGESTED_PROMPTS[0], Modifier.weight(1f))
                StarterCard(CV_SUGGESTED_PROMPTS[1], Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StarterCard(CV_SUGGESTED_PROMPTS[2], Modifier.weight(1f))
                StarterCard(CV_SUGGESTED_PROMPTS[3], Modifier.weight(1f))
            }
            // max-sm:last:col-span-2 max-sm:last:w-[calc(50%-3px)] max-sm:last:mx-auto
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                StarterCard(CV_SUGGESTED_PROMPTS[4], Modifier.fillMaxWidth(0.5f))
            }
        }
    }
}

/** G8-005: Horizontal previous CVs strip shown above composer when turns is empty. */
@Composable
private fun CvPreviousStrip(items: List<PreviousCvItem>, onOpen: (PreviousCvItem) -> Unit) {
    val dark = IsDark
    val headerColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val cardBg = if (dark) Color(0xFF131620) else Color.White
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
    val titleColor = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val subColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
    val metaColor = if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA)
    val emerald = if (dark) Color(0xFF34D399) else Color(0xFF059669)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
    ) {
        Text(
            text = if (Lang.en) "Your previous CVs · ${items.size}" else "سيرك السابقة · ${items.size}",
            color = headerColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { item ->
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .width(210.dp)
                        .pressScale(.99f)
                        .shadow(1.dp, shape, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
                        .clip(shape)
                        .background(cardBg)
                        .border(1.dp, cardBorder, shape)
                        .clickable { onOpen(item) }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x1210B981))
                            .border(1.dp, Color(0x4010B981), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuFileText, null, Modifier.size(14.dp), tint = emerald)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.fullName.ifBlank { item.title },
                            color = titleColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.headline.isNotBlank()) {
                            Text(
                                text = item.headline,
                                color = subColor,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        val rel = formatCvRelativeDate(item.updatedAt)
                        Text(
                            text = if (rel.isNotEmpty()) "${item.templateLabel} · $rel" else item.templateLabel,
                            color = metaColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Standing rule: user bubble is light grey (UserBubbleBg). */
@Composable
private fun CvUserBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 36.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Text(
            text = text,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(UserBubbleBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            color = Ink,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
        )
    }
}

/** G8-007, G8-008, G8-009: Assistant rich reply + actions/updatedFact + interactive PDF card + copy/time row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CvAssistantTurn(
    turn: CvTurn,
    copied: Boolean,
    onReply: (String) -> Unit,
    onPreviewPdf: () -> Unit,
    onDownloadPdf: () -> Unit,
    onCopy: () -> Unit,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val emerald700 = if (dark) Color(0xFF34D399) else Color(0xFF047857)
    val emerald600 = if (dark) Color(0xFF34D399) else Color(0xFF059669)
    val subtleColor = if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA)

    val activeBar = LocalActiveBubbleBar.current
    val barOpen = activeBar?.value == turn.id

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (turn.actions.isNotEmpty() || !turn.updatedFact.isNullOrBlank()) {
            AgentThinkingIcon(
                section = "cv",
                running = false,
                thought = turn.updatedFact.orEmpty().ifBlank { WorkLive.log },
                stepLabels = turn.actions,
            )
        }
        // Black rounded assistant bubble (white text); action bar appears BELOW on tap.
        Column(
            modifier = Modifier
                .widthIn(max = 336.dp)
                .clip(BlackBubbleShape)
                .background(BlackBubbleBg)
                .then(if (dark) Modifier.border(1.dp, BlackBubbleDarkBorder, BlackBubbleShape) else Modifier)
                .clickable {
                    if (activeBar != null) activeBar.value = if (activeBar.value == turn.id) null else turn.id
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            CompositionLocalProvider(LocalOnDarkBubble provides true, LocalReply provides onReply) {
                RichText(turn.text)
            }
        }

        BlackBubbleActionBar(
            visible = barOpen,
            copyText = turn.text,
            onDismissBar = { activeBar?.value = null },
        )

        // G8-007: Action check pills OR "تم تحديث: X"
        if (turn.actions.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                turn.actions.forEach { act ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(LuCheck, null, Modifier.size(12.dp), tint = emerald700)
                        Text(act, color = emerald700, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else if (!turn.updatedFact.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(LuCheck, null, Modifier.size(14.dp), tint = emerald600)
                Text(
                    text = if (Lang.en) "Updated: ${turn.updatedFact}" else "تم تحديث: ${turn.updatedFact}",
                    color = emerald600,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // G8-008: Interactive PDF attachment card
        turn.pdfAttachment?.let { att ->
            val cardBg = if (dark) Color(0xFF131620) else Color(0xFFF8F8FA)
            val cardBorder = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
            val previewBg = if (dark) Color(0xFF27272A) else Color(0xB3E4E4E7)
            val previewFg = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)
            val dlBg = if (dark) Color.White else Color(0xFF18181B)
            val dlFg = if (dark) Color(0xFF09090B) else Color.White

            Row(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x1A10B981))
                            .border(1.dp, Color(0x3310B981), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuFileText, null, Modifier.size(16.dp), tint = emerald600)
                    }
                    Column(Modifier.weight(1f)) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = att.filename,
                                color = if (dark) Color.White else Color(0xFF18181B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = if (Lang.en) "PDF ready · ${att.templateName}" else "ملف PDF جاهز · ${att.templateName}",
                            color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .pressScale(.96f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(previewBg)
                            .clickable(onClick = onPreviewPdf)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(LuEye, null, Modifier.size(14.dp), tint = previewFg)
                        Text(
                            if (Lang.en) "Preview" else "معاينة",
                            color = previewFg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .pressScale(.96f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(dlBg)
                            .clickable(onClick = onDownloadPdf)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(LuDownload, null, Modifier.size(14.dp), tint = dlFg)
                        Text(
                            if (Lang.en) "Download PDF" else "تحميل PDF",
                            color = dlFg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** G8-012: Exact ChatModeSwitcherPills above CV composer on empty state (currentType="najeCv", transparent bg). */
private data class CvModeChip(
    val id: String,
    val type: String,
    val labelAr: String,
    val labelEn: String,
    val icon: ImageVector,
)

private val CV_MODE_CHIPS = listOf(
    CvModeChip("text", "text", "دردشة نصوص", "Text Chat", LuMessageSquare),
    CvModeChip("prompt", "najePrompt", "صياغة برومبت", "Craft Prompt", LuWandSparkles),
    CvModeChip("ui", "ui", "بناء المواقع والتطبيقات", "Build Web UI", LuLayoutGrid),
    CvModeChip("image", "image", "توليد صور", "Create Images", LuImage),
    CvModeChip("video", "video", "توليد فيديو", "Generate Video", LuFilm),
    CvModeChip("agent", "agent", "وكيل ناجي", "Naje Agent", LuBotCv),
    CvModeChip("developer", "najeDeveloper", "طور مشروع الحالي", "Upgrade My Project", LuCode2),
    CvModeChip("source", "najeSource", "من مصادرك", "From Sources", LuBookOpenCv),
    CvModeChip("brand", "najeBrand", "ناجي براند", "Naje Brand", LuPalette),
    CvModeChip("creative", "creative", "الاستوديو الإبداعي", "Creative Studio", LuSparkles),
    CvModeChip("cv", "najeCv", "بناء سيرة ذاتية", "Resume / CV", LuFileText),
    CvModeChip("voice", "voice", "استوديو الصوت", "Voice Studio", LuMic2Cv),
    CvModeChip("workspace", "workspace_action", "موصلات Google", "Google Connectors", LuHardDriveCv),
)

@Composable
private fun CvModeSwitcherPills(
    currentType: String,
    onSelectType: (String) -> Unit,
) {
    val dark = IsDark
    val scroll = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .horizontalScroll(scroll)
            .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CV_MODE_CHIPS.forEach { chip ->
            val isActive = chip.type == currentType
            val pillShape = RoundedCornerShape(12.dp)
            val bg = when {
                isActive && dark -> Color.White
                isActive -> Color(0xFF18181B)
                else -> Glass.modeChipFill
            }
            val fg = when {
                isActive && dark -> Color(0xFF09090B)
                isActive -> Color.White
                dark -> Color(0xFFE4E4E7)
                else -> Color(0xFF3F3F46)
            }
            val borderCol = when {
                isActive -> bg
                dark -> Color(0xFF27272A)
                else -> Color(0xE6E4E4E7)
            }
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .pressScale(.95f)
                    .shadow(
                        elevation = if (isActive) 2.dp else 1.dp,
                        shape = pillShape,
                        ambientColor = if (isActive) Color(0x2E000000) else if (dark) Color(0x59000000) else Color(0x14000000),
                        spotColor = if (isActive) Color(0x2E000000) else if (dark) Color(0x59000000) else Color(0x14000000),
                    )
                    .clip(pillShape)
                    .background(bg)
                    .border(1.dp, borderCol, pillShape)
                    .clickable { onSelectType(chip.type) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    chip.icon,
                    null,
                    Modifier.size(14.dp),
                    tint = fg.copy(alpha = if (isActive) 1f else 0.85f),
                )
                Text(
                    text = if (Lang.en) chip.labelEn else chip.labelAr,
                    color = fg,
                    fontSize = 11.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun formatCvThinkingDepth(level: String): String = when (level) {
    "low" -> "Low"
    "high" -> "High"
    "xhigh" -> "Max"
    else -> "Medium"
}

/**
 * G8-011, G8-013, G8-014, G8-015 + Owner Standing Rules:
 * - Fully transparent outer dock area (Color.Transparent, no najeGlass)
 * - Send + Mic on the visual LEFT, ATS + Model picker + "+" on the visual RIGHT (RTL mirror)
 * - Send button is ALWAYS Send (never Stop)
 * - Exact signature composer box (#f4f4f7 / #131620, rounded-2xl, emerald focus border, min 40dp / max 180dp auto-resize)
 */
@Composable
private fun CvComposerDock(
    draft: String,
    onDraftChange: (String) -> Unit,
    thinking: Boolean,
    modelTier: String,
    thinkingLevel: String,
    hasAtsJob: Boolean,
    isListening: Boolean,
    onOpenDetails: () -> Unit,
    onSelectModelTier: (String) -> Unit,
    onSelectThinkingLevel: (String) -> Unit,
    onOpenAtsModal: () -> Unit,
    onMic: () -> Unit,
    onSend: () -> Unit,
) {
    val dark = IsDark
    val wellBg = if (dark) Color(0xFF131620) else Color(0xFFF4F4F7)
    val borderDefault = if (dark) Color(0xE627272A) else Color(0xE6E4E4E7)
    val borderFocused = Color(0x9910B981) // focus-within:border-emerald-500/60
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        if (focused) borderFocused else borderDefault,
        tween(150),
        label = "cvWellBorder",
    )
    val focusReq = remember { FocusRequester() }
    LaunchedEffect(ComposerFocus.tick) {
        if (ComposerFocus.tick > 0) runCatching { focusReq.requestFocus() }
    }

    // G8-026: Live rotating placeholder matching useLivePlaceholder(CV_PHRASES, interval = 4500)
    val phrases = if (Lang.en) CV_PHRASES_EN else CV_PHRASES_AR
    var phraseIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(draft.isEmpty(), thinking) {
        if (!draft.isEmpty() || thinking) return@LaunchedEffect
        while (true) {
            delay(4500L)
            phraseIdx = (phraseIdx + 1) % phrases.size
        }
    }
    val placeholderText = if (thinking) {
        if (Lang.en) "NAJE is drafting your CV & preparing PDF…" else "ناجي يصيغ السيرة الذاتية ويجهز ملف الـ PDF…"
    } else {
        phrases[phraseIdx % phrases.size]
    }

    val canSend = draft.isNotBlank() && !thinking
    val shape = RoundedCornerShape(22.dp)
    val emerald500 = Color(0xFF10B981)
    val emerald600 = if (dark) Color(0xFF34D399) else Color(0xFF059669)
    val chipBg = if (dark) Color(0xFF18181B) else Color.White
    val chipBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val inputScroll = rememberScrollState()
    LaunchedEffect(draft.length, draft.count { it == '\n' }) {
        if (draft.contains('\n')) {
            kotlinx.coroutines.yield()
            inputScroll.scrollTo(inputScroll.maxValue)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.hasFocus }
                .najeComposerGlass(radius = 22.dp, focused = focused, accentBorder = borderFocused)
                .animateContentSize(),
        ) {
            // Auto-resizing textarea (min 40dp, max 180dp, px-3.5 pt-3 pb-1)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp)
                    .heightIn(min = 40.dp, max = 180.dp)
                    .verticalScroll(inputScroll),
                contentAlignment = Alignment.TopStart,
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = placeholderText,
                        color = if (dark) Color(0xFF6B7280) else Color(0xFF9CA3AF),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    enabled = !thinking,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusReq),
                    textStyle = TextStyle(
                        color = if (dark) Color.White else Color(0xFF111827),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        textDirection = TextDirection.Content,
                    ),
                    cursorBrush = SolidColor(Color(0xFF059669)),
                )
            }

            // Bottom Actions Toolbar (Standing Rule: visual LEFT = Send + Mic; visual RIGHT = ATS + Model + "+")
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Visual LEFT: Send (always send, never stop) + Mic (G8-015)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .pressScale(.92f)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) (if (dark) Color.White else Color(0xFF18181B))
                                    else (if (dark) Color(0xFF1F2937) else Color(0xFFE5E7EB)),
                                )
                                .clickable(enabled = canSend, onClick = onSend)
                                .semantics { contentDescription = if (Lang.en) "Send" else "إرسال" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                LuArrowUpBold,
                                null,
                                Modifier.size(16.dp),
                                tint = if (canSend) (if (dark) Color(0xFF18181B) else Color.White)
                                else (if (dark) Color(0xFF4B5563) else Color(0xFF9CA3AF)),
                            )
                        }

                        // G8-015: Mic button with red-600 + ring-2 ring-red-500/30 + MicOff when listening
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .pressScale(.92f)
                                .then(
                                    if (isListening) Modifier
                                        .border(2.dp, Color(0x4DEF4444), CircleShape)
                                        .padding(2.dp)
                                    else Modifier,
                                )
                                .clip(CircleShape)
                                .background(if (isListening) Color(0xFFDC2626) else chipBg)
                                .border(1.dp, if (isListening) Color(0xFFDC2626) else chipBorder, CircleShape)
                                .clickable(enabled = !thinking, onClick = onMic)
                                .semantics {
                                    contentDescription = if (isListening) {
                                        if (Lang.en) "Stop voice input" else "إيقاف التسجيل الصوتي"
                                    } else {
                                        if (Lang.en) "Voice input" else "تسجيل صوتي"
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (isListening) LuMicOffCv else LuMic,
                                null,
                                Modifier.size(16.dp),
                                tint = if (isListening) Color.White else (if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)),
                            )
                        }
                    }

                    // Visual RIGHT: ATS Match + Model Tier Selector + "+" Details button (G8-014)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    ) {
                        // ATS Match button
                        val atsBg = if (hasAtsJob) Color(0x1A10B981) else chipBg
                        val atsBorder = if (hasAtsJob) Color(0x4D10B981) else chipBorder
                        val atsText = if (hasAtsJob) {
                            if (dark) Color(0xFF6EE7B7) else Color(0xFF047857)
                        } else {
                            if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
                        }
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .alpha(if (thinking) 0.5f else 1f)
                                .pressScale(.95f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(atsBg)
                                .border(1.dp, atsBorder, RoundedCornerShape(12.dp))
                                .clickable(enabled = !thinking, onClick = onOpenAtsModal)
                                .padding(horizontal = 9.dp)
                                .semantics { contentDescription = if (Lang.en) "ATS Job Match" else "مطابقة ATS" },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = if (Lang.en) "ATS" else "مطابقة ATS",
                                color = atsText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Icon(LuTargetCv, null, Modifier.size(14.dp), tint = emerald600)
                        }

                        // G8-038: Model tier selector (core/max only, dropDirection=up anchored dropdown, disabled when thinking, Naje names only)
                        val modelLabel = if (modelTier == "max") "Naje Max" else "Naje Core"
                        var modelMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            Row(
                                modifier = Modifier
                                    .height(34.dp)
                                    .alpha(if (thinking) 0.5f else 1f)
                                    .pressScale(.96f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Transparent)
                                    .border(1.dp, if (modelMenuOpen) emerald600 else chipBorder, RoundedCornerShape(12.dp))
                                    .clickable(enabled = !thinking) { modelMenuOpen = !modelMenuOpen }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = formatCvThinkingDepth(thinkingLevel),
                                    color = (if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)).copy(alpha = 0.78f),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Text(
                                    text = modelLabel,
                                    color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }

                            DropdownMenu(
                                expanded = modelMenuOpen && !thinking,
                                onDismissRequest = { modelMenuOpen = false },
                                modifier = Modifier
                                    .width(236.dp)
                                    .border(1.dp, chipBorder, RoundedCornerShape(16.dp)),
                                shape = RoundedCornerShape(16.dp),
                                containerColor = if (dark) Color(0xFF09090B) else Color.White,
                                shadowElevation = 12.dp,
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(LuCpuCv, null, Modifier.size(13.dp), tint = Muted)
                                            Text(
                                                if (Lang.en) "Naje CV Model" else "النموذج",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Muted,
                                            )
                                        }
                                        HorizontalDivider(color = chipBorder.copy(alpha = 0.7f))
                                        listOf(
                                            Triple("core", "Naje Core", if (Lang.en) "Balanced" else "متوازن"),
                                            Triple("max", "Naje Max", if (Lang.en) "Pro" else "احترافي"),
                                        ).forEach { (id, title, badge) ->
                                            val on = modelTier == id
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (on) (if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5)) else Color.Transparent)
                                                    .border(
                                                        1.dp,
                                                        if (on) (if (dark) Color(0xCCE4E4E7) else Color(0xCC18181B)) else Color.Transparent,
                                                        RoundedCornerShape(10.dp),
                                                    )
                                                    .clickable { onSelectModelTier(id) }
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column {
                                                    Text(title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    Text(badge, color = Muted, fontSize = 10.sp)
                                                }
                                                if (on) Icon(LuCheck, null, Modifier.size(14.dp), tint = Ink)
                                            }
                                        }

                                        HorizontalDivider(color = chipBorder.copy(alpha = 0.7f))
                                        Text(
                                            text = if (Lang.en) "Thinking Strength" else "قوة التفكير",
                                            color = Muted,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            listOf(
                                                Triple("low", "Low", if (Lang.en) "Fast" else "سريع"),
                                                Triple("medium", "Med", if (Lang.en) "Balanced" else "متوازن"),
                                                Triple("high", "High", if (Lang.en) "Deep" else "عميق"),
                                                Triple("xhigh", "Max", if (Lang.en) "Max" else "أقصى"),
                                            ).forEach { (depthId, shortLbl, arLbl) ->
                                                val active = thinkingLevel == depthId
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(
                                                            if (active) (if (dark) Color.White else Color(0xFF18181B))
                                                            else (if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5)),
                                                        )
                                                        .clickable {
                                                            onSelectThinkingLevel(depthId)
                                                            modelMenuOpen = false
                                                        }
                                                        .padding(vertical = 6.dp, horizontal = 2.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                ) {
                                                    Text(
                                                        shortLbl,
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (active) (if (dark) Color(0xFF09090B) else Color.White) else Ink,
                                                        maxLines = 1,
                                                    )
                                                    Text(
                                                        arLbl,
                                                        fontSize = 9.sp,
                                                        color = if (active) (if (dark) Color(0xCC09090B) else Color(0xCCFFFFFF)) else Muted,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // "+" Details button (w-8/9 h-8/9 rounded-xl bg-white border emerald-500 stroke-2.5)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .pressScale(.95f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(chipBg)
                                .border(1.dp, chipBorder, RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenDetails)
                                .semantics { contentDescription = if (Lang.en) "Edit CV details" else "التفاصيل" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuPlusBoldCv, null, Modifier.size(16.dp), tint = emerald500)
                        }
                    }
                }
            }
        }
    }
}

/** G8-017: Exact ATS Job Description Matching Modal (matching NajeCvChat.tsx:1704-1775). */
@Composable
private fun CvAtsModal(
    jobText: String,
    onJobTextChange: (String) -> Unit,
    thinking: Boolean,
    onDismiss: () -> Unit,
    onAnalyzeNow: (String) -> Unit,
) {
    val dark = IsDark
    val emerald = if (dark) Color(0xFF34D399) else Color(0xFF059669)
    val cardBg = if (dark) Color(0xFF131620) else Color.White
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val fieldBg = if (dark) Color(0xB318181B) else Color(0xFFFAFAFA)
    var focused by remember { mutableStateOf(false) }
    val fieldBorder by animateColorAsState(
        if (focused) Color(0xFF10B981) else cardBorder,
        tween(150),
        label = "atsFieldBorder",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x80000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 512.dp)
                    .fillMaxWidth()
                    .shadow(24.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(LuTargetCv, null, Modifier.size(16.dp), tint = emerald)
                        Text(
                            text = if (Lang.en) "Match CV with Job Description (ATS)" else "مطابقة السيرة مع الوصف الوظيفي (ATS)",
                            color = if (dark) Color.White else Color(0xFF18181B),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuX, if (Lang.en) "Close" else "إغلاق", Modifier.size(16.dp), tint = Color(0xFF71717A))
                    }
                }

                Text(
                    text = if (Lang.en) {
                        "Paste the target job posting here and NAJE will match keywords and experience in your CV to boost ATS fit without inventing any facts."
                    } else {
                        "ألصق نص الوظيفة المستهدفة هون، وناجي بيطابق الكلمات المفتاحية والخبرات بسيرتك ليرفع التوافق بدون ما يخترع أي معلومة."
                    },
                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 136.dp, max = 220.dp)
                        .onFocusChanged { focused = it.hasFocus }
                        .clip(RoundedCornerShape(12.dp))
                        .background(fieldBg)
                        .border(1.dp, fieldBorder, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    if (jobText.isEmpty()) {
                        Text(
                            text = if (Lang.en) "Paste the full job requirements or description..." else "ألصق متطلبات الوظيفة أو الوصف الوظيفي كاملاً...",
                            color = Color(0xFFA1A1AA),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        )
                    }
                    BasicTextField(
                        value = jobText,
                        onValueChange = onJobTextChange,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
                        textStyle = TextStyle(
                            color = if (dark) Color.White else Color(0xFF18181B),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            textDirection = TextDirection.Content,
                        ),
                        cursorBrush = SolidColor(Color(0xFF059669)),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (jobText.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onJobTextChange("") }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (Lang.en) "Clear" else "مسح",
                                color = Color(0xFF71717A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (Lang.en) "Save & Close" else "حفظ وإغلاق",
                            color = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    val canAnalyze = jobText.isNotBlank() && !thinking
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .alpha(if (canAnalyze) 1f else 0.4f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF059669))
                            .clickable(enabled = canAnalyze) { onAnalyzeNow(jobText.trim()) }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (Lang.en) "Analyze & Match Now" else "تحليل ومطابقة الآن",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/* ---------------- Hero + onboarding (CvHero.tsx / CvOnboard) ---------------- */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun CvHero(cv: JSONObject, onStart: () -> Unit, onDemo: () -> Unit, onImport: () -> Unit, onPatch: (JSONObject) -> Unit) {
    val ctx = LocalContext.current; var onboard by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp)) {
        Text(w(ctx, "cv.brand"), color = Muted, fontSize = 11.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
        Text(w(ctx, if (onboard) "cv.onboard.title" else "cv.hero.headline"), color = Ink, fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 10.dp))
        Text(w(ctx, if (onboard) "cv.onboard.sub" else "cv.hero.promise"), color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 22.dp))
        InkAccent(Modifier.padding(bottom = 18.dp).size(56.dp, 10.dp))
        if (!onboard) {
            listOf(Triple("cv.hero.create", "cv.hero.createSub", { onboard = true }), Triple("cv.hero.import", "cv.hero.importSub", onImport), Triple("cv.hero.demo", "cv.hero.demoSub", onDemo))
                .forEachIndexed { i, (a, b, go) -> AppearIn(i) { Row(Modifier.fillMaxWidth().pressScale().clickable { go() }.padding(vertical = 16.dp), verticalAlignment = Alignment.Top) {
                    Text("0${i + 1}", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp).padding(top = 3.dp))
                    Column(Modifier.weight(1f)) { Text(w(ctx, a), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold); Text(w(ctx, b), color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp)) } }
                    NajeDivider() } }
        } else {
            var c by remember { mutableStateOf(JSONObject(cv.toString())) }
            fun put(k: String, v: Any) { c = JSONObject(c.toString()).put(k, v) }
            Label(w(ctx, "cv.onboard.persona"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("student", "graduate", "employee", "specialist", "manager", "freelancer", "switcher", "no_experience").forEach { p ->
                    FilterChip(c.optString("persona") == p, { c = CvJs.obj(ctx, "applyPersonaDefaults", c, p) }, { Text(w(ctx, "cv.persona.$p")) }) } }
            Label(w(ctx, "cv.onboard.market"))
            listOf("gulf", "ats", "jadarat", "creative").forEach { m -> val on = c.optString("market") == m
                Row(Modifier.fillMaxWidth().clickable { c = CvJs.obj(ctx, "applyMarketDefaults", c, m) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(on, null); Column(Modifier.padding(start = 8.dp)) { Text(w(ctx, "cv.market.$m"), color = Ink, fontWeight = FontWeight.SemiBold); Text(w(ctx, "cv.market.${m}Hint"), color = Muted, fontSize = 13.sp) } } }
            Label(w(ctx, "cv.onboard.docLang"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("ar", "en").forEach { l -> FilterChip(c.optString("lang") == l, { put("lang", l) }, { Text(w(ctx, "cv.doc.$l")) }) } }
            Label(w(ctx, "cv.onboard.target"))
            OutlinedTextField(c.optString("targetRole"), { put("targetRole", it) }, Modifier.fillMaxWidth(), placeholder = { Text(w(ctx, "cv.onboard.targetPh")) }, singleLine = true, shape = RoundedCornerShape(12.dp))
            Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ onboard = false }, shape = RoundedCornerShape(24.dp)) { Text(w(ctx, "cv.onboard.back")) }
                Button({ onPatch(c.put("wizardDone", true)) }, Modifier.weight(1f).pressScale(), shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(w(ctx, "cv.onboard.enter"), fontWeight = FontWeight.Bold) } }
        }
    }
}

@Composable private fun Label(s: String) = Text(s, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))

/* ---------------- Build (NajeCv build tab + CvEditors) ---------------- */
private val SECTIONS = listOf("identity", "contact", "experience", "education", "skills", "languages", "projects", "extra", "pack", "market", "template")

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun CvBuild(cv: JSONObject, upd: ((JSONObject) -> Unit) -> Unit, busy: String?, polish: (String, String?) -> Unit) {
    val ctx = LocalContext.current; val list = rememberLazyListState(); val scope = rememberCoroutineScope()
    val rail = remember(cvUiSig(cv)) { runCatching { CvJs.arr(ctx, "sectionRailStatus", cv).objs().associate { it.optString("id") to it.optString("status") } }.getOrDefault(emptyMap()) }
    fun tf(k: String, label: String, ph: String = "", lines: Int = 1) = @Composable {
        OutlinedTextField(cv.optString(k), { v -> upd { it.put(k, v) } }, Modifier.fillMaxWidth().padding(vertical = 5.dp), label = { Text(label) }, placeholder = if (ph.isNotEmpty()) ({ Text(ph, maxLines = 2) }) else null,
            singleLine = lines == 1, minLines = lines, shape = RoundedCornerShape(12.dp)) }
    Column {
        LazyRowRail(SECTIONS, rail) { i -> scope.launch { list.animateScrollToItem(i) } }
        LazyColumn(state = list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp)) {
            item { Sec("01", w(ctx, "cv.sec.identity"), w(ctx, "cv.studio.lead")) {
                tf("fullName", w(ctx, "cv.field.name"), w(ctx, "cv.field.namePh"))()
                // Web NajeCv showPhotoBooth: not in ATS mode, and only for markets/templates where a photo is expected.
                if (!cv.optBoolean("atsMode") && (cv.optString("market") in listOf("gulf", "creative") || cv.optString("template") in listOf("gulf", "gold", "modern"))) PhotoBooth(cv, upd)
                tf("headline", w(ctx, "cv.field.headline"), w(ctx, "cv.field.headlinePh"))()
                AiLink(w(ctx, "cv.field.improveHeadline"), busy == "headline") { polish("headline", null) }
                tf("targetRole", w(ctx, "cv.field.targetRole"))()
                tf("summary", w(ctx, "cv.field.summary"), w(ctx, "cv.field.summaryPh"), 4)()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) { listOf("executive", "technical", "academic", "creative", "beginner", "switcher").forEach { s ->
                    FilterChip(cv.optString("summaryStyle") == s, { upd { it.put("summaryStyle", s) } }, { Text(w(ctx, "cv.style.$s", s)) }) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) { val summaryLens = remember { JSONArray(CvJs.const(ctx, "SUMMARY_LENGTHS")).objs() }; summaryLens.forEach { l -> val id = l.optString("id")
                    FilterChip(cv.optString("summaryLength", "three") == id, { upd { it.put("summaryLength", id) } }, { Text(w(ctx, "cv.length.$id", id)) }) } }
                AiLink(w(ctx, "cv.field.polishSummary"), busy == "summary") { polish("summary", null) } } }
            item { Sec("02", w(ctx, "cv.sec.contact")) {
                tf("email", w(ctx, "cv.field.email"))(); tf("phone", w(ctx, "cv.field.phone"))(); tf("city", w(ctx, "cv.field.city"))()
                tf("linkedin", w(ctx, "cv.field.linkedin"))(); tf("portfolio", w(ctx, "cv.field.portfolio"))(); tf("country", w(ctx, "cv.field.country"))(); tf("github", "GitHub")()
                Row(verticalAlignment = Alignment.CenterVertically) { Text(w(ctx, "cv.sec.personal"), color = Ink, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Switch(cv.optBoolean("showPersonal"), { v -> upd { it.put("showPersonal", v) } }) }
                Text(w(ctx, "cv.sec.personalHint"), color = Muted, fontSize = 12.sp)
                if (cv.optBoolean("showPersonal")) { tf("age", w(ctx, "cv.field.age"), "28")(); tf("dob", w(ctx, "cv.field.dob"), "1998-04-12")()
                    Text(w(ctx, "cv.field.gender"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("", "male", "female").forEach { g -> FilterChip(cv.optString("gender") == g, { upd { it.put("gender", g) } }, { Text(w(ctx, if (g.isEmpty()) "cv.gender.omit" else "cv.gender.$g")) }) } }
                    Text(w(ctx, "cv.field.marital"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("", "single", "married").forEach { g -> FilterChip(cv.optString("marital") == g, { upd { it.put("marital", g) } }, { Text(w(ctx, if (g.isEmpty()) "cv.marital.omit" else "cv.marital.$g")) }) } }
                    tf("availability", w(ctx, "cv.field.availability"), w(ctx, "cv.field.availabilityPh"))(); tf("nationality", w(ctx, "cv.field.nationality"))(); tf("visa", w(ctx, "cv.field.visa"), w(ctx, "cv.field.visaPh"))(); tf("notice", w(ctx, "cv.field.notice"), w(ctx, "cv.field.noticePh"))(); tf("license", w(ctx, "cv.field.license"))() } } }
            item { Sec("03", w(ctx, "cv.sec.experience"), w(ctx, "cv.sec.experienceHint")) {
                Items(cv, "experiences", "emptyExperience", w(ctx, "cv.sec.addExp"), upd, listOf("title" to "cv.exp.titlePh", "company" to "cv.exp.companyPh", "city" to "cv.exp.cityPh", "start" to "cv.exp.fromPh", "end" to "cv.exp.toPh", "bullets" to "cv.exp.bulletsPh"),
                    bool = "current" to "cv.exp.current") { e -> AiLink(w(ctx, "cv.exp.polish"), busy == "exp" + e.optString("id")) { polish("exp", e.optString("id")) } } } }
            item { Sec("04", w(ctx, "cv.sec.education"), w(ctx, "cv.sec.educationHint")) {
                Items(cv, "education", "emptyEducation", w(ctx, "cv.sec.addEdu"), upd, listOf("school" to "cv.edu.schoolPh", "field" to "cv.edu.fieldPh", "year" to "cv.edu.yearPh", "gpa" to "cv.edu.gpaPh", "honors" to "cv.edu.honorsPh"),
                    choice = Triple("degreeLevel", listOf("high_school", "diploma", "bachelor", "master", "phd", "board", "other"), "cv.degree.")) {}
                Text(w(ctx, "cv.sec.courses"), color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
                Items(cv, "courses", "emptyCourse", w(ctx, "cv.sec.addCourse"), upd, listOf("name" to "cv.course.namePh", "issuer" to "cv.course.issuerPh", "year" to "cv.course.yearPh", "hours" to "cv.course.hoursPh", "gained" to "cv.course.gainedPh"),
                    choice = Triple("accredited", listOf("yes", "no", "internal"), "cv.accredit.")) {}
                Text(w(ctx, "cv.sec.certs"), color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
                Items(cv, "certificates", "emptyCertificate", w(ctx, "cv.sec.addCert"), upd, listOf("name" to "cv.field.certName", "issuer" to "cv.field.issuer", "year" to "cv.field.year", "idNumber" to "cv.field.certId", "expires" to "cv.field.expires")) {} } }
            item { Sec("05", w(ctx, "cv.sec.skills")) { tf("skills", w(ctx, "cv.skills.comma"), w(ctx, "cv.skills.commaPh"), 2)(); Text(w(ctx, "cv.skills.commaHint"), color = Muted, fontSize = 12.sp) } }
            item { Sec("06", w(ctx, "cv.sec.languages")) {
                Items(cv, "languages", "emptyLanguage", w(ctx, "cv.sec.addLang"), upd, listOf("name" to "cv.field.langPh"), choice = Triple("level", listOf("native", "c2", "c1", "b2", "b1", "a2"), "cv.cefr.")) {} } }
            item { Sec("07", w(ctx, "cv.sec.projects"), w(ctx, "cv.sec.projectsEmpty")) {
                Items(cv, "projects", "emptyProject", w(ctx, "cv.sec.addProject"), upd, listOf("name" to "cv.field.projectName", "role" to "cv.field.role", "year" to "cv.field.year", "detail" to "cv.field.detail", "link" to "cv.field.link")) {}
                Text(w(ctx, "cv.sec.achievements"), color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
                Items(cv, "achievements", "emptyAchievement", w(ctx, "cv.sec.addAchievement"), upd, listOf("title" to "cv.field.title", "org" to "cv.field.org", "year" to "cv.field.year", "detail" to "cv.field.detail")) {} } }
            item { Sec("07b", w(ctx, "cv.sec.extra")) { tf("military", w(ctx, "cv.field.military"))(); tf("volunteer", w(ctx, "cv.field.volunteer"), "", 2)() } }
            item { Sec("08", w(ctx, "cv.pack.title"), w(ctx, "cv.pack.hint")) {
                tf("coverLetter", w(ctx, "cv.pack.cover"), w(ctx, "cv.field.coverPh"), 4)(); AiLink(w(ctx, "cv.pack.genCover"), busy == "cover") { polish("cover", null) }
                tf("linkedinAbout", w(ctx, "cv.pack.linkedin"), w(ctx, "cv.pack.linkedinPh"), 3)(); AiLink(w(ctx, "cv.pack.genLinkedin"), busy == "linkedin") { polish("linkedin", null) }
                tf("shortBio", w(ctx, "cv.pack.bio"), w(ctx, "cv.pack.bioPh"), 2)(); AiLink(w(ctx, "cv.pack.genBio"), busy == "bio") { polish("bio", null) } } }
            item { Sec("09", w(ctx, "cv.sec.market")) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("gulf", "ats", "jadarat", "creative").forEach { m ->
                    FilterChip(cv.optString("market") == m, { upd { c -> CvJs.obj(ctx, "applyMarketDefaults", c, m).let { n -> n.keys().forEach { k -> c.put(k, n.get(k)) } } } }, { Text(w(ctx, "cv.market.$m")) }) } }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("ar", "en").forEach { l -> FilterChip(cv.optString("lang") == l, { upd { it.put("lang", l) } }, { Text(w(ctx, "cv.doc.$l")) }) } } } }
            item { Sec("10", w(ctx, "cv.sec.design")) {
                val accents = remember { JSONArray(CvJs.const(ctx, "ACCENT_PRESETS")).objs() }
                Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { accents.forEach { a -> val hx = a.optString("hex"); val on = cv.optString("accentColor").equals(hx, true)
                    Box(Modifier.size(if (on) 34.dp else 28.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hx))).border(if (on) 2.dp else 0.dp, Ink, androidx.compose.foundation.shape.CircleShape).clickable { upd { it.put("accentColor", if (on) "" else hx) } }) } }
                var tq by remember { mutableStateOf("") }
                OutlinedTextField(tq, { tq = it }, Modifier.fillMaxWidth().padding(bottom = 6.dp), placeholder = { Text(w(ctx, "cv.field.templateSearch")) }, singleLine = true)
                val tpls0 = remember { JSONArray(CvJs.const(ctx, "TEMPLATES")).objs() }; val tpls = tpls0.filter { tq.isBlank() || it.toString().contains(tq, true) }
                tpls.forEach { t -> val on = cv.optString("template") == t.optString("id")
                    Row(Modifier.fillMaxWidth().clickable { upd { it.put("template", t.optString("id")) } }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(on, null); Column(Modifier.padding(start = 8.dp).weight(1f)) { Text(if (Lang.en) t.optString("en") else t.optString("ar"), color = Ink, fontWeight = FontWeight.SemiBold); Text(t.optString("hint"), color = Muted, fontSize = 12.sp) }
                        if (t.optBoolean("ats")) Text("ATS", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.border(1.dp, Ink, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) } }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text(w(ctx, "cv.studio.modeAts"), color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Switch(cv.optBoolean("atsMode"), { on -> upd { c -> CvJs.obj(ctx, "applyAtsMode", c, on).let { n -> n.keys().forEach { k -> c.put(k, n.get(k)) } } } }) }
                Text(w(ctx, if (cv.optBoolean("atsMode")) "cv.studio.atsNote" else "cv.studio.visualNote"), color = Muted, fontSize = 12.sp) } }
        }
    }
}

@Composable private fun LazyRowRail(ids: List<String>, status: Map<String, String>, go: (Int) -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ids.forEachIndexed { i, id -> val st = status["cv-sec-$id"] ?: "optional"
            Row(Modifier.tile(16.dp).clickable { go(i) }.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).then(if (st == "done") Modifier.background(Ink) else Modifier.border(1.5.dp, if (st == "missing") Ink else Muted, CircleShape)))
                Text(w(ctx, "cv.rail.cv-sec-$id", id), color = Ink, fontSize = 13.sp, modifier = Modifier.padding(start = 7.dp)) } } }
}

@Composable private fun Sec(n: String, title: String, hint: String = "", body: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 26.dp).animateContentSize()) {
    Row(verticalAlignment = Alignment.Bottom) { if (n.isNotEmpty()) Text(n, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(30.dp)); Text(title, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black) }
    if (hint.isNotEmpty()) Text(hint, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = if (n.isEmpty()) 0.dp else 30.dp, top = 4.dp, bottom = 6.dp))
    body()
}

@Composable private fun AiLink(label: String, busy: Boolean, go: () -> Unit) = Row(Modifier.padding(vertical = 4.dp).clip(RoundedCornerShape(8.dp)).clickable(enabled = !busy) { go() }.padding(vertical = 6.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    if (busy) CircularProgressIndicator(Modifier.size(14.dp), color = Ink, strokeWidth = 1.5.dp) else Icon(Icons.Outlined.EditNote, null, Modifier.size(18.dp), tint = Ink)
    Text(label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Items(cv: JSONObject, key: String, emptyFn: String, add: String, upd: ((JSONObject) -> Unit) -> Unit, fields: List<Pair<String, String>>,
                              bool: Pair<String, String>? = null, choice: Triple<String, List<String>, String>? = null, extra: @Composable (JSONObject) -> Unit) {
    val ctx = LocalContext.current; val items = cv.optJSONArray(key)?.objs().orEmpty()
    items.forEachIndexed { idx, e -> val id = e.optString("id")
        fun set(k: String, v: Any) = upd { c ->
            val arr = c.optJSONArray(key) ?: return@upd
            val t = itemTargetIndex(arr, id, idx).takeIf { it >= 0 } ?: return@upd
            arr.optJSONObject(t)?.put(k, v)
        }
        Column(Modifier.padding(top = 10.dp).fillMaxWidth().tile(14.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("${idx + 1}", color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                IconButton({ upd { c ->
                    val arr = c.optJSONArray(key) ?: return@upd
                    val keep = JSONArray()
                    arr.objs().forEachIndexed { i, o ->
                        val drop = if (id.isNotEmpty()) o.optString("id") == id else i == idx
                        if (!drop) keep.put(o)
                    }
                    c.put(key, keep)
                } }, Modifier.size(32.dp)) { Icon(Icons.Outlined.Close, w(ctx, "cv.field.delete"), tint = Muted, modifier = Modifier.size(18.dp)) } }
            fields.forEach { (f, lk) -> OutlinedTextField(e.optString(f), { set(f, it) }, Modifier.fillMaxWidth().padding(vertical = 3.dp), label = { Text(w(ctx, lk).removeSuffix("…")) },
                singleLine = f != "bullets" && f != "detail" && f != "gained", minLines = if (f == "bullets") 3 else 1, shape = RoundedCornerShape(10.dp)) }
            choice?.let { (f, opts, pre) -> FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                opts.forEach { o -> FilterChip(e.optString(f) == o, { set(f, o) }, { Text(w(ctx, pre + o, o), fontSize = 13.sp) }) } } }
            bool?.let { (f, lk) -> Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(e.optBoolean(f), { set(f, it) }); Text(w(ctx, lk), color = Ink) } }
            extra(e)
        }
    }
    TextButton({ upd { c -> (c.optJSONArray(key) ?: JSONArray().also { c.put(key, it) }).put(CvJs.obj(ctx, emptyFn)) } }, Modifier.padding(top = 4.dp)) {
        Icon(Icons.Outlined.Add, null, tint = Ink, modifier = Modifier.size(18.dp)); Text(add.removePrefix("+ "), color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp)) }
}

/* ---------------- Coach (CvCoachPanel + CvJobMatch) ---------------- */
@Composable private fun CvCoach(cv: JSONObject, upd: ((JSONObject) -> Unit) -> Unit, toBuild: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cvSig = cvUiSig(cv)
    val score = remember(cvSig) { runCatching { CvJs.obj(ctx, "scoreCv", cv) }.getOrDefault(JSONObject()) }
    val risk = remember(cvSig) { runCatching { CvJs.obj(ctx, "atsRisk", cv) }.getOrDefault(JSONObject()) }
    val comp = remember(cvSig) { runCatching { CvJs.arr(ctx, "completeness", cv).objs() }.getOrDefault(emptyList()) }
    val two = remember(cvSig) { runCatching { CvJs.obj(ctx, "firstTwoLines", cv) }.getOrDefault(JSONObject()) }
    var form by remember { mutableStateOf<JSONObject?>(null) }
    var formBusy by remember { mutableStateOf(false) }
    var formErr by remember { mutableStateOf<String?>(null) }
    LazyColumn(contentPadding = PaddingValues(20.dp)) {
        item { Row(verticalAlignment = Alignment.Bottom) {
            AnimatedPoints(score.optInt("score").toDouble(), TextStyleBig, Ink)
            Text("/100", color = Muted, fontSize = 18.sp, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)) }
            Text(w(ctx, "cv.coach.scan"), color = Ink, fontWeight = FontWeight.Bold)
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(3.dp).background(Line)) { Box(Modifier.fillMaxWidth(score.optInt("score") / 100f).fillMaxHeight().background(Ink)) }
            Text(w(ctx, "cv.coach.scanNote"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        item { Sec("", w(ctx, "cv.coach.twoLines")) {
            Column(Modifier.fillMaxWidth().tile(12.dp).padding(16.dp)) {
                Text(two.optString("name").ifBlank { w(ctx, "cv.coach.namePh") }, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text(two.optString("headline").ifBlank { w(ctx, "cv.coach.headlinePh") }, color = Ink, fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp))
                Text(two.optString("summaryFirst").ifBlank { w(ctx, "cv.coach.summaryPh") }, color = Muted, fontSize = 13.sp, maxLines = 2, modifier = Modifier.padding(top = 8.dp)) } } }
        item { Sec("", w(ctx, "cv.coach.atsRisk").replace("{{level}}", w(ctx, "cv.risk." + risk.optString("level", "low")))) {
            val rs = risk.optJSONArray("reasons")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            if (rs.isEmpty()) Text(w(ctx, "cv.coach.noRisk"), color = Muted, fontSize = 14.sp)
            rs.forEach { r -> Text("— " + w(ctx, "cv.risk.reason.$r"), color = Ink, fontSize = 14.sp, modifier = Modifier.padding(vertical = 3.dp)) } } }
        item { Sec("", w(ctx, "cv.coach.complete")) { comp.forEach { c ->
            Row(Modifier.fillMaxWidth().clickable(enabled = !c.optBoolean("ok")) { toBuild() }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (c.optBoolean("ok")) Icons.Outlined.Check else Icons.Outlined.RadioButtonUnchecked, null, tint = if (c.optBoolean("ok")) Ink else Muted, modifier = Modifier.size(18.dp))
                Text(w(ctx, "cv.line." + mapOf("title" to "headline", "exp" to "exp", "edu" to "edu").getOrDefault(c.optString("id"), c.optString("id")), c.optString("ar")), color = Ink, modifier = Modifier.padding(start = 10.dp).weight(1f))
                if (c.optBoolean("optional")) Text(w(ctx, "cv.rail.optional"), color = Muted, fontSize = 12.sp) } } } }
        val tips = score.optJSONArray("tips")?.objs().orEmpty()
        if (tips.isNotEmpty()) item { Sec("", w(ctx, "cv.coach.improve")) { tips.forEach { t ->
            Column(Modifier.padding(vertical = 8.dp)) { Text(t.optString("title"), color = Ink, fontWeight = FontWeight.Bold); Text(t.optString("body"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)) }
            NajeDivider() } } }
        // REQUESTS_AUDIT #85 — AskForm wired to /v1/cv/ask-form + /apply
        item { Sec("", if (Lang.en) "Fill the gaps" else "كمّل الناقص", if (Lang.en) "Only the fields still missing — applied into your CV." else "بس الحقول الناقصة، بتنضاف على سيرتك.") {
            formErr?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }
            when {
                formBusy -> Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Ink); Spacer(Modifier.width(10.dp))
                    Text(if (Lang.en) "Checking what's missing…" else "عم نشوف شو ناقص…", color = Muted, fontSize = 13.sp) }
                form != null -> AskForm(form!!) { answers ->
                    formBusy = true; formErr = null
                    scope.launch {
                        runCatching { Backend.cvAskFormApply(cv, answers) }.onSuccess { j ->
                            val next = askFormMergeTarget(j)
                            if (next != null) {
                                upd { cur ->
                                    next.keys().forEach { k -> if (!isAskFormMetaKey(k)) cur.put(k, next.get(k)) }
                                    cur
                                }
                                form = null
                            } else {
                                formErr = if (Lang.en) "Couldn't apply the answers. Please try again." else "تعذّر تطبيق الإجابات، حاول مرة ثانية."
                            }
                        }.onFailure { formErr = it.message }
                        formBusy = false
                    }
                }
                else -> Button({
                    formBusy = true; formErr = null
                    scope.launch {
                        runCatching { Backend.cvAskForm(cv, cv.optString("headline").ifBlank { cv.optString("jobPosting").take(80) }) }
                            .onSuccess { j ->
                                val f = j.optJSONObject("form")
                                if (f == null) {
                                    formErr = if (Lang.en) "Couldn't load the questions. Please try again." else "تعذّر تحميل الأسئلة، حاول مرة ثانية."
                                } else if (f.optJSONArray("fields") == null || f.optJSONArray("fields")!!.length() == 0) {
                                    formErr = if (Lang.en) "Looks complete — nothing to ask." else "يبدو مكتمل — ما في شي نسأل عنه."
                                    form = null
                                } else form = f
                            }.onFailure { formErr = it.message }
                        formBusy = false
                    }
                }, colors = ButtonDefaults.buttonColors(Ink, Paper), shape = RoundedCornerShape(12.dp)) {
                    Text(if (Lang.en) "Ask me what's missing" else "اسألني شو ناقص")
                }
            }
        } }
        item { Sec("", w(ctx, "cv.jobmatch.title"), w(ctx, "cv.jobmatch.hint")) {
            OutlinedTextField(cv.optString("jobPosting"), { v -> upd { it.put("jobPosting", v) } }, Modifier.fillMaxWidth(), placeholder = { Text(w(ctx, "cv.jobmatch.ph")) }, minLines = 3, shape = RoundedCornerShape(12.dp))
            val cov = remember(cv.toString()) { runCatching { CvJs.obj(ctx, "jobKeywordCoverage", cv) }.getOrDefault(JSONObject()) }
            val keys = cov.optJSONArray("keys")?.length() ?: 0
            if (cv.optString("jobPosting").length < 20) Text(w(ctx, "cv.jobmatch.need"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            else if (keys > 0) { Text(w(ctx, "cv.jobmatch.coverage").replace("{{hit}}", "${cov.optJSONArray("hit")?.length() ?: 0}").replace("{{total}}", "$keys"), color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                val miss = cov.optJSONArray("missing")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
                if (miss.isNotEmpty()) { Text(w(ctx, "cv.jobmatch.missing"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    miss.take(12).forEach { k -> Row(verticalAlignment = Alignment.CenterVertically) { Text(k, color = Ink, modifier = Modifier.weight(1f))
                        TextButton({ upd { it.put("skills", CvJs.str(ctx, "appendSkill", it.optString("skills"), k)) } }) { Text(w(ctx, "cv.jobmatch.add").replace("«{{k}}»", "").replace("{{k}}", "").trim().ifBlank { "+" }) } } } } } } }
    }
}
private val TextStyleBig = androidx.compose.ui.text.TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Black, lineHeight = 64.sp)

/* ---------------- G8-020: Details Pane (10 Categories + 1:1 DetailFormPane) ---------------- */

private data class CvDetailCategorySpec(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val hintAr: String,
    val hintEn: String,
    val icon: ImageVector,
    val tone: Color,
    val countKey: (JSONObject) -> String,
)

private val CV_DETAIL_CATEGORIES = listOf(
    CvDetailCategorySpec(
        id = "identity",
        labelAr = "الاسم والمسمى",
        labelEn = "Name & Title",
        hintAr = "الاسم الكامل، المسمى الوظيفي المستهدف، والمدينة",
        hintEn = "Full name, target job title, and city",
        icon = LuUserRoundCv,
        tone = Color(0xFF10B981), // emerald-500
        countKey = { cv ->
            val first = cv.optString("fullName").trim().split(Regex("\\s+")).firstOrNull().orEmpty()
            first.ifEmpty { if (Lang.en) "Empty" else "فارغ" }
        },
    ),
    CvDetailCategorySpec(
        id = "photo",
        labelAr = "الصورة الشخصية",
        labelEn = "Profile Photo",
        hintAr = "صورة رسمية بخلفية نظيفة أعلى السيرة",
        hintEn = "Formal headshot with clean background",
        icon = LuImagePlusCv,
        tone = Color(0xFFF59E0B), // amber-500
        countKey = { cv ->
            if (cv.optString("photo").isNotBlank()) (if (Lang.en) "✓ Set" else "✓ محددة")
            else (if (Lang.en) "Empty" else "فارغ")
        },
    ),
    CvDetailCategorySpec(
        id = "contact",
        labelAr = "التواصل والروابط",
        labelEn = "Contact & Links",
        hintAr = "الهاتف، البريد، لينكدإن، ومعرض الأعمال",
        hintEn = "Phone, email, LinkedIn, and portfolio",
        icon = LuPhoneCv,
        tone = Color(0xFF0EA5E9), // sky-500
        countKey = { cv ->
            if (cv.optString("phone").isNotBlank() || cv.optString("email").isNotBlank())
                (if (Lang.en) "✓ Added" else "✓ مدخلة")
            else (if (Lang.en) "Empty" else "فارغ")
        },
    ),
    CvDetailCategorySpec(
        id = "summary",
        labelAr = "النبذة التنفيذية",
        labelEn = "Executive Summary",
        hintAr = "ملخص احترافي يعكس مسيرتك وقيمتك المضافة",
        hintEn = "Focused overview of your career and value",
        icon = LuFileText,
        tone = Color(0xFF14B8A6), // teal-500
        countKey = { cv ->
            if (cv.optString("summary").isNotBlank()) (if (Lang.en) "✓ Written" else "✓ مكتوبة")
            else (if (Lang.en) "Empty" else "فارغ")
        },
    ),
    CvDetailCategorySpec(
        id = "experience",
        labelAr = "الخبرات الوظيفية",
        labelEn = "Work Experience",
        hintAr = "الوظائف السابقة مع إبراز المهام والإنجازات",
        hintEn = "Past roles highlighting impact and achievements",
        icon = LuBriefcaseCv,
        tone = Color(0xFF6366F1), // indigo-500
        countKey = { cv ->
            cv.optJSONArray("experiences")?.objs().orEmpty()
                .count { it.optString("title").isNotBlank() || it.optString("company").isNotBlank() }
                .toString()
        },
    ),
    CvDetailCategorySpec(
        id = "education",
        labelAr = "المؤهلات التعليمية",
        labelEn = "Education",
        hintAr = "الجامعة، الكلية، التخصص، وسنة التخرج",
        hintEn = "University, degree, major, and graduation year",
        icon = LuGraduationCapCv,
        tone = Color(0xFFA855F7), // purple-500
        countKey = { cv ->
            cv.optJSONArray("education")?.objs().orEmpty()
                .count { it.optString("school").isNotBlank() }
                .toString()
        },
    ),
    CvDetailCategorySpec(
        id = "certificate",
        labelAr = "الشهادات المهنية",
        labelEn = "Certifications",
        hintAr = "الشهادات الدولية والرخص المعتمدة (PMP, AWS...)",
        hintEn = "Accredited certifications and licenses",
        icon = LuAwardCv,
        tone = Color(0xFFF43F5E), // rose-500
        countKey = { cv ->
            cv.optJSONArray("certificates")?.objs().orEmpty()
                .count { it.optString("name").isNotBlank() }
                .toString()
        },
    ),
    CvDetailCategorySpec(
        id = "skills",
        labelAr = "المهارات والكلمات",
        labelEn = "Skills & Keywords",
        hintAr = "المهارات التقنية والشخصية المتوافقة مع ATS",
        hintEn = "Technical and soft skills for ATS",
        icon = LuSparkles,
        tone = Color(0xFFF59E0B), // amber-500
        countKey = { cv ->
            val raw = cv.optString("skills")
            if (raw.isBlank()) "0" else raw.split(Regex("[،,\n]")).count { it.trim().isNotEmpty() }.toString()
        },
    ),
    CvDetailCategorySpec(
        id = "languages",
        labelAr = "اللغات",
        labelEn = "Languages",
        hintAr = "اللغات مع تحديد مستوى الطلاقة",
        hintEn = "Languages and fluency levels",
        icon = LuLanguagesCv,
        tone = Color(0xFF06B6D4), // cyan-500
        countKey = { cv ->
            cv.optJSONArray("languages")?.objs().orEmpty()
                .count { it.optString("name").isNotBlank() }
                .toString()
        },
    ),
    CvDetailCategorySpec(
        id = "projects",
        labelAr = "المشاريع البارزة",
        labelEn = "Key Projects",
        hintAr = "الأعمال والمنصات التي تثبت إنجازك العملي",
        hintEn = "Projects and platforms showcasing your impact",
        icon = LuFolderKanbanCv,
        tone = Color(0xFF3B82F6), // blue-500
        countKey = { cv ->
            cv.optJSONArray("projects")?.objs().orEmpty()
                .count { it.optString("name").isNotBlank() }
                .toString()
        },
    ),
)

private val CV_POPULAR_SKILLS = listOf(
    "إدارة المشاريع (Agile / Scrum)",
    "قيادة فرق العمل والتواصل",
    "تحليل البيانات وحل المشكلات",
    "TypeScript & React",
    "Python & Machine Learning",
    "التفكير الاستراتيجي والابتكار",
    "تصميم واجهات المستخدم UI/UX",
    "SQL & Database Architecture",
)

private val CV_SUMMARY_SAMPLES = listOf(
    "متخصص بخبرة تتجاوز 5 سنوات في تحسين وتطوير العمليات، يتميز بقدرة مثبتة على قيادة المبادرات الاستراتيجية وتحقيق أعلى معايير الجودة والنمو.",
    "مهندس تقني شغوف ببناء الحلول الحديثة وقواعد البيانات القابلة للتوسع، مع سجل ناجح في قيادة الفرق التقنية وإنجاز المشاريع في المواعيد المحددة.",
    "قائد تنفيذي ذو رؤية مستقبلية في إدارة الأعمال وتطوير المنتجات، يركز على الابتكار وزيادة العائد وتحسين رضا العملاء.",
)

/** CEFR codes shared with CvBuild; legacy ids (fluent/upper/…) normalize via [normalizeLangLevel]. */
private val CV_LANG_LEVEL_OPTS = listOf(
    "native" to "اللغة الأم",
    "c2" to "إتقان (C2)",
    "c1" to "طلاقة تامة (C1)",
    "b2" to "متقدم (B2)",
    "b1" to "متوسط (B1)",
    "a2" to "مبتدئ (A2)",
)

private fun Modifier.dashedBorder(color: Color, radius: Dp = 16.dp, strokeWidth: Dp = 1.5.dp): Modifier =
    this.drawWithCache {
        val stroke = Stroke(
            width = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
        )
        val corner = CornerRadius(radius.toPx(), radius.toPx())
        onDrawBehind {
            drawRoundRect(
                color = color,
                cornerRadius = corner,
                style = stroke,
            )
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CvDetailsPane(
    cv: JSONObject,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onUpdate: (JSONObject) -> Unit,
    busy: String?,
    onPolish: (String, String?) -> Unit,
    onOpenPreview: () -> Unit,
    onBackToChat: () -> Unit,
) {
    val dark = IsDark
    val rootBg = if (dark) Color(0xFF0E0F14) else Color.White
    val headerBg = if (dark) Color(0xCC111827) else Color.White
    val borderCol = if (dark) Color(0xCC1F2937) else Color(0xCCE5E7EB)
    val navBg = if (dark) Color(0x66030712) else Color(0x80F9FAFB)
    val formBg = if (dark) Color(0x6618181B) else Color.White
    val emerald600 = if (dark) Color(0xFF34D399) else Color(0xFF059669)

    Column(Modifier.fillMaxSize().background(rootBg)) {
        // Sub-header matching NajeCvChat.tsx:1785-1825
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0x52059669), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuPlus, null, Modifier.size(16.dp), tint = Color(0xFF059669))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (Lang.en) "CV Details & Sections" else "تفاصيل وأقسام السيرة",
                        color = if (dark) Color.White else Color(0xFF111827),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (Lang.en) "Every edit reflects live in the real PDF viewer" else "كل تعديل ينعكس فوراً في عارض ملف الـ PDF الحقيقي",
                        color = Color(0xFF6B7280),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x1A10B981))
                        .clickable(onClick = onOpenPreview)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(LuEye, null, Modifier.size(14.dp), tint = emerald600)
                    Text(
                        text = if (Lang.en) "PDF Viewer" else "عارض الـ PDF",
                        color = emerald600,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBackToChat),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuX, if (Lang.en) "Back to chat" else "العودة للدردشة", Modifier.size(16.dp), tint = Color(0xFF9CA3AF))
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = borderCol)

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 580.dp

            @Composable
            fun CategoryChip(cat: CvDetailCategorySpec, fullWidth: Boolean) {
                val active = selectedCategory == cat.id
                val count = cat.countKey(cv)
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                        .clip(shape)
                        .background(if (active) Color(0xFF059669) else Color.Transparent)
                        .clickable { onSelectCategory(cat.id) }
                        .padding(horizontal = 10.dp, vertical = if (fullWidth) 10.dp else 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            cat.icon,
                            null,
                            Modifier.size(14.dp),
                            tint = if (active) Color.White else cat.tone,
                        )
                        Text(
                            text = if (Lang.en) cat.labelEn else cat.labelAr,
                            color = if (active) Color.White else (if (dark) Color(0xFFD1D5DB) else Color(0xFF374151)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = count,
                        color = if (active) Color.White else Color(0xFF6B7280),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) Color(0x33FFFFFF) else (if (dark) Color(0xFF1F2937) else Color(0x99E5E7EB)))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }

            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .width(184.dp)
                            .fillMaxHeight()
                            .background(navBg)
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        CV_DETAIL_CATEGORIES.forEach { cat -> CategoryChip(cat, fullWidth = true) }
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight().background(borderCol))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(formBg)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 84.dp),
                    ) {
                        CvDetailFormPane(selectedCategory, cv, onUpdate, busy, onPolish)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(navBg)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CV_DETAIL_CATEGORIES.forEach { cat -> CategoryChip(cat, fullWidth = false) }
                    }
                    HorizontalDivider(thickness = 1.dp, color = borderCol)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(formBg)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
                    ) {
                        CvDetailFormPane(selectedCategory, cv, onUpdate, busy, onPolish)
                    }
                }
            }
        }
    }
}

@Composable
private fun CvDetailInput(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 44.dp,
    singleLine: Boolean = true,
    ltr: Boolean = false,
) {
    val dark = IsDark
    var focused by remember { mutableStateOf(false) }
    val bg = if (dark) Color(0xCC1F2937) else Color(0xCCF9FAFB)
    val defaultBorder = if (dark) Color(0xCC374151) else Color(0xFFE5E7EB)
    val borderCol by animateColorAsState(
        if (focused) Color(0x9910B981) else defaultBorder,
        tween(150),
        label = "cvDetailInputBorder",
    )

    Column(modifier.padding(bottom = 12.dp)) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = Color(0xFF6B7280),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        val fieldBox: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .onFocusChanged { focused = it.hasFocus }
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = Color(0xFF9CA3AF),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        maxLines = if (singleLine) 1 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(
                        color = if (dark) Color.White else Color(0xFF111827),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content,
                    ),
                    cursorBrush = SolidColor(Color(0xFF059669)),
                )
            }
        }
        if (ltr) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { fieldBox() }
        } else {
            fieldBox()
        }
    }
}

@Composable
private fun CvDetailAddButton(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .pressScale(.96f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF059669))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(LuPlus, null, Modifier.size(14.dp), tint = Color.White)
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun CvDetailDeleteButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(LuTrash2, if (Lang.en) "Delete" else "حذف", Modifier.size(14.dp), tint = Color(0xFFF43F5E))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CvDetailFormPane(
    category: String,
    cv: JSONObject,
    onUpdate: (JSONObject) -> Unit,
    busy: String?,
    onPolish: (String, String?) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = IsDark
    val titleColor = if (dark) Color.White else Color(0xFF111827)
    val subColor = Color(0xFF6B7280)
    val cardBg = if (dark) Color(0x661F2937) else Color(0x80F9FAFB)
    val cardBorder = if (dark) Color(0xFF1F2937) else Color(0xFFE5E7EB)
    val sepColor = if (dark) Color(0x99374151) else Color(0x99E5E7EB)

    // The photo picker returns asynchronously: always snapshot the LATEST cv so edits
    // made while the picker/decoder runs are not silently overwritten (finding 5.1).
    val latestCv by rememberUpdatedState(cv)
    fun mutate(block: (JSONObject) -> Unit) {
        onUpdate(JSONObject(latestCv.toString()).also(block))
    }

    when (category) {
        "photo" -> {
            var photoBusy by remember { mutableStateOf(false) }
            var photoErr by remember { mutableStateOf<String?>(null) }
            val photoStr = cv.optString("photo")
            // Decoded off the main thread; oversized camera shots are downsampled first (finding 9).
            val bmp by produceState<Bitmap?>(null, photoStr) {
                value = if (photoStr.startsWith("data:")) {
                    withContext(Dispatchers.Default) { runCatching { decodeCvPhotoThumb(photoStr) }.getOrNull() }
                } else null
            }
            val showPhoto = cv.optBoolean("showPhoto", photoStr.isNotBlank())
            val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                uri ?: return@rememberLauncherForActivityResult
                scope.launch {
                    photoBusy = true
                    photoErr = null
                    val encoded = withContext(Dispatchers.Default) {
                        runCatching {
                            val raw = ctx.contentResolver.openInputStream(uri)?.use { decodeSampledBitmap(it, 1024) }
                                ?: return@runCatching null
                            try {
                                val oriented = runCatching { applyExifRotation(ctx, uri, raw) }.getOrDefault(raw)
                                try {
                                    Headshot.encode(Headshot.crop(oriented))
                                } finally {
                                    if (oriented !== raw) oriented.recycle()
                                }
                            } finally {
                                raw.recycle()
                            }
                        }.getOrNull()
                    }
                    if (!encoded.isNullOrBlank()) {
                        mutate { it.put("photo", encoded).put("showPhoto", true) }
                    } else {
                        photoErr = if (Lang.en) "Couldn't read that photo. Try a smaller JPG or PNG." else "تعذّر قراءة الصورة. جرّب صورة JPG أو PNG أصغر."
                    }
                    photoBusy = false
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column {
                    Text(if (Lang.en) "Profile Photo" else "الصورة الشخصية", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (Lang.en) "Choose a clean headshot to display in Gulf, Modern, or Gold templates"
                        else "اختر صورة رسمية بخلفية نظيفة لتظهر في القالب الخليجي أو العصري أو الذهبي",
                        color = subColor,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (dark) Color(0x4D1F2937) else Color(0x80F9FAFB))
                        .dashedBorder(if (dark) Color(0xFF374151) else Color(0xFFE5E7EB), radius = 16.dp, strokeWidth = 2.dp)
                        .clickable(enabled = bmp == null && !photoBusy) { pickPhoto.launch("image/*") }
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val currentBmp = bmp
                    if (photoBusy) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = Color(0xFF059669), strokeWidth = 2.5.dp)
                    } else if (currentBmp != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(
                                bitmap = currentBmp.asImageBitmap(),
                                contentDescription = if (Lang.en) "Profile photo" else "الصورة الشخصية",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(96.dp)
                                    .shadow(6.dp, CircleShape)
                                    .clip(CircleShape)
                                    .border(2.dp, Color(0xFF10B981), CircleShape),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (dark) Color(0x664C0519) else Color(0xFFFFF1F2))
                                        .border(1.dp, if (dark) Color(0xFF881337) else Color(0xFFFECDD3), RoundedCornerShape(12.dp))
                                        .clickable { mutate { it.put("photo", "").put("showPhoto", false) } }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(LuTrash2, null, Modifier.size(14.dp), tint = Color(0xFFE11D48))
                                    Text(
                                        if (Lang.en) "Delete photo" else "حذف الصورة",
                                        color = Color(0xFFE11D48),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (dark) Color(0xFF1F2937) else Color.White)
                                        .border(1.dp, if (dark) Color(0xFF374151) else Color(0xFFE5E7EB), RoundedCornerShape(12.dp))
                                        .clickable { mutate { it.put("showPhoto", !showPhoto) } }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        if (showPhoto) (if (Lang.en) "Hide from CV" else "إخفاء من السيرة")
                                        else (if (Lang.en) "Show in CV" else "إظهار في السيرة"),
                                        color = titleColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x1A10B981)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(LuImagePlusCv, null, Modifier.size(24.dp), tint = Color(0xFF059669))
                            }
                            Text(
                                if (Lang.en) "Tap to select a photo from your device" else "اضغط لتختار صورة من جهازك",
                                color = titleColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (Lang.en) "Supports high-resolution PNG and JPEG" else "تدعم صيغ PNG وJPEG بدقة عالية",
                                color = Color(0xFF9CA3AF),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
                photoErr?.let { err ->
                    Text(err, color = Color(0xFFE11D48), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        "identity" -> {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (Lang.en) "Name & Professional Title" else "الاسم والمسمى المهني", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (Lang.en) "Main heading displayed at the top of your PDF" else "العنوان الرئيسي الذي يظهر في أعلى ملف الـ PDF",
                    color = subColor,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                CvDetailInput(
                    label = if (Lang.en) "Full name:" else "الاسم الكامل:",
                    value = cv.optString("fullName"),
                    placeholder = if (Lang.en) "e.g. Ahmad Abdullah Al-Mohammad" else "مثال: أحمد عبد الله المحمد",
                    onValueChange = { v -> mutate { it.put("fullName", v) } },
                )
                CvDetailInput(
                    label = if (Lang.en) "Target Job Title:" else "المسمى الوظيفي المستهدف:",
                    value = cv.optString("headline"),
                    placeholder = if (Lang.en) "e.g. Senior Software Engineer • Cloud Architect" else "مثال: مهندس برمجيات سينيور • أخصائي حلول سحابية",
                    onValueChange = { v -> mutate { it.put("headline", v).put("targetRole", v) } },
                )
                // G8-054: Exact headline polish button ("حسّن المسمّى") matching NajeCv.tsx
                AiLink(
                    label = w(ctx, "cv.field.improveHeadline", if (Lang.en) "Tighten the title" else "حسّن المسمّى"),
                    busy = busy == "headline",
                ) {
                    onPolish("headline", null)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CvDetailInput(
                        label = if (Lang.en) "City:" else "المدينة:",
                        value = cv.optString("city"),
                        placeholder = if (Lang.en) "e.g. Riyadh" else "مثال: الرياض",
                        onValueChange = { v -> mutate { it.put("city", v) } },
                        modifier = Modifier.weight(1f),
                    )
                    CvDetailInput(
                        label = if (Lang.en) "Country:" else "الدولة:",
                        value = cv.optString("country"),
                        placeholder = if (Lang.en) "e.g. Saudi Arabia" else "مثال: السعودية",
                        onValueChange = { v -> mutate { it.put("country", v) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        "contact" -> {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (Lang.en) "Contact Details & Links" else "بيانات التواصل والروابط", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (Lang.en) "Displayed neatly in the PDF header" else "تظهر بشكل منسق في ترويسة ملف الـ PDF",
                    color = subColor,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                CvDetailInput(
                    label = if (Lang.en) "Phone:" else "رقم الهاتف:",
                    value = cv.optString("phone"),
                    placeholder = "+966 50 123 4567",
                    onValueChange = { v -> mutate { it.put("phone", v) } },
                    ltr = true,
                )
                CvDetailInput(
                    label = if (Lang.en) "Email:" else "البريد الإلكتروني:",
                    value = cv.optString("email"),
                    placeholder = "name@example.com",
                    onValueChange = { v -> mutate { it.put("email", v) } },
                    ltr = true,
                )
                CvDetailInput(
                    label = if (Lang.en) "LinkedIn URL:" else "رابط LinkedIn:",
                    value = cv.optString("linkedin"),
                    placeholder = "linkedin.com/in/username",
                    onValueChange = { v -> mutate { it.put("linkedin", v) } },
                    ltr = true,
                )
                CvDetailInput(
                    label = if (Lang.en) "Portfolio URL:" else "رابط المعرض:",
                    value = cv.optString("portfolio"),
                    placeholder = if (Lang.en) "portfolio.com/username" else "portfolio.com/username",
                    onValueChange = { v -> mutate { it.put("portfolio", v) } },
                    ltr = true,
                )
                CvDetailInput(
                    label = "GitHub:",
                    value = cv.optString("github"),
                    placeholder = "github.com/username",
                    onValueChange = { v -> mutate { it.put("github", v) } },
                    ltr = true,
                )
            }
        }

        "summary" -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (Lang.en) "Executive Summary" else "النبذة المهنية التنفيذية", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (Lang.en) "A focused paragraph summarizing years of experience, impact, and strengths"
                    else "فقرة مركزة توجز سنوات الخبرة، أبرز الإنجازات، والقيمة التنافسية",
                    color = subColor,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                CvDetailInput(
                    label = "",
                    value = cv.optString("summary"),
                    placeholder = if (Lang.en) "Write a professional summary highlighting your field and expertise..." else "اكتب نبذة مهنية توضح مجالك وخبرتك...",
                    onValueChange = { v -> mutate { it.put("summary", v) } },
                    minHeight = 120.dp,
                    singleLine = false,
                )
                AiLink(w(ctx, "cv.field.polishSummary", if (Lang.en) "Naje drafts the summary" else "صياغة النبذة"), busy == "summary") {
                    onPolish("summary", null)
                }
                Text(
                    text = if (Lang.en) "Ready-to-use summary templates (tap to insert):" else "قوالب صياغة جاهزة للنقر:",
                    color = Color(0xFF9CA3AF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                )
                CV_SUMMARY_SAMPLES.forEach { sample ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, if (dark) Color(0xFF1F2937) else Color(0xB3E5E7EB), RoundedCornerShape(12.dp))
                            .clickable { mutate { it.put("summary", sample) } }
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "\"$sample\"",
                            color = if (dark) Color(0xFF9CA3AF) else Color(0xFF4B5563),
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }
        }

        "experience" -> {
            val exps = cv.optJSONArray("experiences")?.objs().orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(if (Lang.en) "Work Experience" else "الخبرات المهنية", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (Lang.en) "Previous roles with measurable achievements" else "الوظائف السابقة مع إبراز المهام بالأرقام والإنجازات",
                            color = subColor,
                            fontSize = 11.sp,
                        )
                    }
                    CvDetailAddButton(if (Lang.en) "New Role" else "وظيفة جديدة") {
                        mutate { c ->
                            val arr = c.optJSONArray("experiences") ?: JSONArray().also { c.put("experiences", it) }
                            arr.put(runCatching { CvJs.obj(ctx, "emptyExperience") }.getOrElse {
                                JSONObject().put("id", "e${System.nanoTime()}").put("title", "").put("company", "").put("start", "").put("end", "").put("bullets", "")
                            })
                        }
                    }
                }

                if (exps.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .dashedBorder(cardBorder, radius = 16.dp, strokeWidth = 1.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(LuBriefcaseCv, null, Modifier.size(30.dp), tint = Color(0xFF9CA3AF))
                        Text(
                            if (Lang.en) "No experience added yet. Tap the button above to add a role."
                            else "ما في خبرات مضافة لسا. اضغط ع الزر فوق لإضافة وظيفة.",
                            color = subColor,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    exps.forEachIndexed { idx, exp ->
                        key(exp.optString("id").ifBlank { "exp:$idx" }) {
                        val title = exp.optString("title")
                        val company = exp.optString("company")
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (Lang.en) {
                                        "Role ${idx + 1}: ${title.ifBlank { "Untitled" }}${if (company.isNotBlank()) " ($company)" else ""}"
                                    } else {
                                        "وظيفة ${idx + 1}: ${title.ifBlank { "بدون مسمى" }}${if (company.isNotBlank()) " ($company)" else ""}"
                                    },
                                    color = if (dark) Color(0xFFD1D5DB) else Color(0xFF374151),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                CvDetailDeleteButton {
                                    mutate { c ->
                                        val next = JSONArray()
                                        c.optJSONArray("experiences")?.objs().orEmpty().forEachIndexed { i, obj ->
                                            if (i != idx) next.put(obj)
                                        }
                                        c.put("experiences", next)
                                    }
                                }
                            }
                            HorizontalDivider(Modifier.padding(bottom = 10.dp), thickness = 1.dp, color = sepColor)
                            CvDetailInput(
                                label = if (Lang.en) "Job Title:" else "المسمى الوظيفي:",
                                value = title,
                                placeholder = if (Lang.en) "e.g. Senior Software Developer" else "مثال: مطور برمجيات سينيور",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "experiences", idx, "title", v) } },
                            )
                            CvDetailInput(
                                label = if (Lang.en) "Company:" else "اسم الشركة:",
                                value = company,
                                placeholder = if (Lang.en) "e.g. Elm Company" else "مثال: شركة علم",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "experiences", idx, "company", v) } },
                            )
                            CvDetailInput(
                                label = if (Lang.en) "City:" else "المدينة:",
                                value = exp.optString("city"),
                                placeholder = if (Lang.en) "e.g. Riyadh" else "مثال: الرياض",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "experiences", idx, "city", v) } },
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CvDetailInput(
                                    label = if (Lang.en) "Start Year:" else "سنة البدء:",
                                    value = exp.optString("start"),
                                    placeholder = if (Lang.en) "e.g. 2021" else "مثال: 2021",
                                    onValueChange = { v -> mutate { c -> updateArrayItem(c, "experiences", idx, "start", v) } },
                                    modifier = Modifier.weight(1f),
                                )
                                CvDetailInput(
                                    label = if (Lang.en) "End Year:" else "سنة الانتهاء:",
                                    value = exp.optString("end"),
                                    placeholder = if (Lang.en) "e.g. 2024 or Present" else "مثال: 2024 أو حتى الآن",
                                    onValueChange = { v -> mutate { c -> updateArrayItem(c, "experiences", idx, "end", v) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (Lang.en) "I currently work here" else "أعمل هنا حالياً",
                                    color = titleColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    exp.optBoolean("current"),
                                    { v -> mutate { c -> updateArrayItem(c, "experiences", idx, "current", v) } },
                                )
                            }
                            CvDetailInput(
                                label = if (Lang.en) "Achievements & Tasks (one per line):" else "الإنجازات والمهام (سطر لكل نقطة):",
                                value = exp.optString("bullets"),
                                placeholder = if (Lang.en) "Led a team of 5 engineers to ship v2.\nImproved system efficiency by 25%." else "قيادة فريق من 5 مهندسين وإطلاق النسخة الجديدة بنجاح.\nزيادة كفاءة النظام بنسبة 25% وخفض التكاليف التشغيلية.",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "experiences", idx, "bullets", v) } },
                                minHeight = 76.dp,
                                singleLine = false,
                            )
                            val expKey = exp.optString("id").ifBlank { "idx:$idx" }
                            AiLink(w(ctx, "cv.exp.polish", if (Lang.en) "Naje drafts the points" else "ناجي يصوغ النقاط"), busy == "exp$expKey") {
                                onPolish("exp", expKey)
                            }
                        }
                        }
                    }
                }
            }
        }

        "education" -> {
            val edus = cv.optJSONArray("education")?.objs().orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(if (Lang.en) "Education" else "المؤهلات التعليمية", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (Lang.en) "University degrees and academic diplomas" else "الشهادات الجامعية والدبلومات الأكاديمية",
                            color = subColor,
                            fontSize = 11.sp,
                        )
                    }
                    CvDetailAddButton(if (Lang.en) "New Degree" else "مؤهل جديد") {
                        mutate { c ->
                            val arr = c.optJSONArray("education") ?: JSONArray().also { c.put("education", it) }
                            arr.put(runCatching { CvJs.obj(ctx, "emptyEducation") }.getOrElse {
                                JSONObject().put("id", "ed${System.nanoTime()}").put("school", "").put("field", "").put("year", "")
                            })
                        }
                    }
                }
                edus.forEachIndexed { idx, edu ->
                    key(edu.optString("id").ifBlank { "edu:$idx" }) {
                    val school = edu.optString("school")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (Lang.en) "Degree ${idx + 1}: ${school.ifBlank { "University" }}" else "مؤهل ${idx + 1}: ${school.ifBlank { "اسم الجامعة" }}",
                                color = if (dark) Color(0xFFD1D5DB) else Color(0xFF374151),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            CvDetailDeleteButton {
                                mutate { c ->
                                    val next = JSONArray()
                                    c.optJSONArray("education")?.objs().orEmpty().forEachIndexed { i, obj ->
                                        if (i != idx) next.put(obj)
                                    }
                                    c.put("education", next)
                                }
                            }
                        }
                        HorizontalDivider(Modifier.padding(bottom = 10.dp), thickness = 1.dp, color = sepColor)
                        CvDetailInput(
                            label = if (Lang.en) "University or Institute:" else "الجامعة أو المعهد:",
                            value = school,
                            placeholder = if (Lang.en) "e.g. King Saud University" else "مثال: جامعة الملك سعود",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "education", idx, "school", v) } },
                        )
                        CvDetailInput(
                            label = if (Lang.en) "Major:" else "التخصص:",
                            value = edu.optString("field"),
                            placeholder = if (Lang.en) "e.g. Computer Science" else "مثال: علوم الحاسب",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "education", idx, "field", v) } },
                        )
                        var degMenuOpen by remember { mutableStateOf(false) }
                        val degOpts = listOf("high_school", "diploma", "bachelor", "master", "phd", "board", "other")
                        val degLbl = mapOf(
                            "high_school" to (if (Lang.en) "High School" else "ثانوية عامة"),
                            "diploma" to (if (Lang.en) "Diploma" else "دبلوم"),
                            "bachelor" to (if (Lang.en) "Bachelor" else "بكالوريوس"),
                            "master" to (if (Lang.en) "Master" else "ماجستير"),
                            "phd" to (if (Lang.en) "PhD" else "دكتوراه"),
                            "board" to (if (Lang.en) "Board / Fellowship" else "بورد / زمالة"),
                            "other" to (if (Lang.en) "Other" else "أخرى"),
                        )
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (dark) Color(0xFF1F2937) else Color.White)
                                    .border(1.dp, if (dark) Color(0xFF374151) else Color(0xFFE5E7EB), RoundedCornerShape(12.dp))
                                    .clickable { degMenuOpen = true }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    degLbl[edu.optString("degreeLevel")] ?: (if (Lang.en) "Degree level…" else "الدرجة العلمية…"),
                                    color = titleColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(LuChevronDown, null, Modifier.size(14.dp), tint = subColor)
                            }
                            DropdownMenu(
                                expanded = degMenuOpen,
                                onDismissRequest = { degMenuOpen = false },
                                containerColor = if (dark) Color(0xFF161923) else Color.White,
                            ) {
                                degOpts.forEach { id ->
                                    DropdownMenuItem(
                                        text = { Text(degLbl[id].orEmpty(), color = titleColor, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                                        onClick = {
                                            degMenuOpen = false
                                            mutate { c -> updateArrayItem(c, "education", idx, "degreeLevel", id) }
                                        },
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CvDetailInput(
                                label = if (Lang.en) "Graduation Year:" else "سنة التخرج:",
                                value = edu.optString("year"),
                                placeholder = if (Lang.en) "e.g. 2021" else "مثال: 2021",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "education", idx, "year", v) } },
                                modifier = Modifier.weight(1f),
                            )
                            CvDetailInput(
                                label = if (Lang.en) "GPA:" else "المعدل:",
                                value = edu.optString("gpa"),
                                placeholder = "3.8",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "education", idx, "gpa", v) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        CvDetailInput(
                            label = if (Lang.en) "Honors:" else "مرتبة الشرف:",
                            value = edu.optString("honors"),
                            placeholder = if (Lang.en) "e.g. First Class Honors" else "مثال: مرتبة الشرف الأولى",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "education", idx, "honors", v) } },
                        )
                    }
                    }
                }
            }
        }

        "certificate" -> {
            val certs = cv.optJSONArray("certificates")?.objs().orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(if (Lang.en) "Accredited Certificates" else "الشهادات المهنية المعتمدة", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (Lang.en) "International certificates and licenses proving your expertise" else "الشهادات الدولية والرخص التي تؤكد كفاءتك",
                            color = subColor,
                            fontSize = 11.sp,
                        )
                    }
                    CvDetailAddButton(if (Lang.en) "New Certificate" else "شهادة جديدة") {
                        mutate { c ->
                            val arr = c.optJSONArray("certificates") ?: JSONArray().also { c.put("certificates", it) }
                            arr.put(runCatching { CvJs.obj(ctx, "emptyCertificate") }.getOrElse {
                                JSONObject().put("id", "c${System.nanoTime()}").put("name", "").put("issuer", "").put("year", "")
                            })
                        }
                    }
                }
                certs.forEachIndexed { idx, cert ->
                    key(cert.optString("id").ifBlank { "cert:$idx" }) {
                    val cname = cert.optString("name")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (Lang.en) "Certificate ${idx + 1}: ${cname.ifBlank { "Certificate Name" }}" else "شهادة ${idx + 1}: ${cname.ifBlank { "اسم الشهادة" }}",
                                color = if (dark) Color(0xFFD1D5DB) else Color(0xFF374151),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            CvDetailDeleteButton {
                                mutate { c ->
                                    val next = JSONArray()
                                    c.optJSONArray("certificates")?.objs().orEmpty().forEachIndexed { i, obj ->
                                        if (i != idx) next.put(obj)
                                    }
                                    c.put("certificates", next)
                                }
                            }
                        }
                        HorizontalDivider(Modifier.padding(bottom = 10.dp), thickness = 1.dp, color = sepColor)
                        CvDetailInput(
                            label = if (Lang.en) "Certificate Name:" else "اسم الشهادة:",
                            value = cname,
                            placeholder = if (Lang.en) "e.g. AWS Certified Solutions Architect" else "مثال: AWS Certified Solutions Architect",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "certificates", idx, "name", v) } },
                        )
                        CvDetailInput(
                            label = if (Lang.en) "Issuing Organization:" else "الجهة المانحة:",
                            value = cert.optString("issuer"),
                            placeholder = "Amazon Web Services",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "certificates", idx, "issuer", v) } },
                        )
                        CvDetailInput(
                            label = if (Lang.en) "Year Earned:" else "سنة الحصول:",
                            value = cert.optString("year"),
                            placeholder = "2023",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "certificates", idx, "year", v) } },
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CvDetailInput(
                                label = if (Lang.en) "Certificate ID:" else "رقم الشهادة:",
                                value = cert.optString("idNumber"),
                                placeholder = "ID-12345",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "certificates", idx, "idNumber", v) } },
                                modifier = Modifier.weight(1f),
                            )
                            CvDetailInput(
                                label = if (Lang.en) "Expires:" else "تنتهي في:",
                                value = cert.optString("expires"),
                                placeholder = "2027",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "certificates", idx, "expires", v) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    }
                }
            }
        }

        "skills" -> {
            val rawSkills = cv.optString("skills")
            val skillsList = remember(rawSkills) {
                rawSkills.split(Regex("[،,\n]")).map { it.trim() }.filter { it.isNotEmpty() }
            }
            fun addSkill(sk: String) {
                val clean = sk.trim()
                if (clean.isEmpty() || skillsList.contains(clean)) return
                val next = if (rawSkills.isBlank()) clean else "$rawSkills، $clean"
                mutate { it.put("skills", next) }
            }
            fun removeSkill(sk: String) {
                val filtered = skillsList.filter { it != sk }
                mutate { it.put("skills", filtered.joinToString("، ")) }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(if (Lang.en) "Skills & Keywords" else "المهارات والكلمات المفتاحية", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (Lang.en) "Key factor for passing ATS screening and recruiter search" else "العامل الأساسي لتجاوز فحص ATS وظهور السيرة في عمليات البحث",
                        color = subColor,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (dark) Color(0x801F2937) else Color(0xB3F9FAFB))
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    contentAlignment = if (skillsList.isEmpty()) Alignment.CenterStart else Alignment.TopStart,
                ) {
                    if (skillsList.isEmpty()) {
                        Text(
                            if (Lang.en) "No skills added yet. Pick from below or type your skills." else "لم تضف مهارات بعد. اختر من القائمة أو اكتب مهاراتك أدناه.",
                            color = Color(0xFF9CA3AF),
                            fontSize = 12.sp,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            skillsList.forEach { sk ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x2610B981))
                                        .border(1.dp, Color(0x4010B981), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        sk,
                                        color = if (dark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Icon(
                                        LuX,
                                        if (Lang.en) "Remove skill" else "حذف المهارة",
                                        Modifier.size(12.dp).clickable { removeSkill(sk) },
                                        tint = if (dark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                    )
                                }
                            }
                        }
                    }
                }

                CvDetailInput(
                    label = if (Lang.en) "Or type skills separated by commas:" else "أو اكتب المهارات مفصولة بفواصل (،):",
                    value = rawSkills,
                    placeholder = if (Lang.en) "e.g. React, TypeScript, Node.js, Project Management..." else "مثال: React, TypeScript, Node.js, إدارة المشاريع, حل المشكلات...",
                    onValueChange = { v -> mutate { it.put("skills", v) } },
                    minHeight = 64.dp,
                    singleLine = false,
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (Lang.en) "Popular ATS skills (tap to add):" else "مهارات شائعة ومطلوبة بـ ATS (اضغط للإضافة):",
                        color = Color(0xFF9CA3AF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CV_POPULAR_SKILLS.forEach { sk ->
                            val already = skillsList.contains(sk)
                            Row(
                                modifier = Modifier
                                    .alpha(if (already) 0.55f else 1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (already) (if (dark) Color(0xFF1F2937) else Color(0xFFF3F4F6))
                                        else (if (dark) Color(0xFF111827) else Color.White),
                                    )
                                    .border(
                                        1.dp,
                                        if (already) Color.Transparent else (if (dark) Color(0xFF374151) else Color(0xFFE5E7EB)),
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable(enabled = !already) { addSkill(sk) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(LuPlus, null, Modifier.size(12.dp), tint = Color(0xFF10B981))
                                Text(
                                    sk,
                                    color = if (already) Color(0xFF9CA3AF) else (if (dark) Color(0xFFD1D5DB) else Color(0xFF374151)),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        "languages" -> {
            val langs = cv.optJSONArray("languages")?.objs().orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(if (Lang.en) "Languages & Fluency" else "اللغات ومستوى الإتقان", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (Lang.en) "Specify languages you speak and your proficiency" else "حدد اللغات التي تجيدها مع درجة الطلاقة",
                            color = subColor,
                            fontSize = 11.sp,
                        )
                    }
                    CvDetailAddButton(if (Lang.en) "New Language" else "لغة جديدة") {
                        mutate { c ->
                            val arr = c.optJSONArray("languages") ?: JSONArray().also { c.put("languages", it) }
                            arr.put(runCatching { CvJs.obj(ctx, "emptyLanguage") }.getOrElse {
                                JSONObject().put("id", "l${System.nanoTime()}").put("name", "").put("level", "c1")
                            })
                        }
                    }
                }
                langs.forEachIndexed { idx, lang ->
                    val langKey = lang.optString("id").ifBlank { "idx:$idx" }
                    key(langKey) {
                    var levelMenuOpen by remember { mutableStateOf(false) }
                    val curLevel = normalizeLangLevel(lang.optString("level").ifBlank { "c1" })
                    val curLevelLabel = CV_LANG_LEVEL_OPTS.firstOrNull { it.first == curLevel }?.second ?: curLevel
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CvDetailInput(
                            label = "",
                            value = lang.optString("name"),
                            placeholder = if (Lang.en) "Language name (e.g. English)" else "اسم اللغة (مثال: الإنجليزية)",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "languages", idx, "name", v) } },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (dark) Color(0xFF1F2937) else Color.White)
                                        .border(1.dp, if (dark) Color(0xFF374151) else Color(0xFFE5E7EB), RoundedCornerShape(12.dp))
                                        .clickable { levelMenuOpen = true }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(curLevelLabel, color = titleColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Icon(LuChevronDown, null, Modifier.size(14.dp), tint = subColor)
                                }
                                DropdownMenu(
                                    expanded = levelMenuOpen,
                                    onDismissRequest = { levelMenuOpen = false },
                                    containerColor = if (dark) Color(0xFF161923) else Color.White,
                                ) {
                                    CV_LANG_LEVEL_OPTS.forEach { (id, lbl) ->
                                        DropdownMenuItem(
                                            text = { Text(lbl, color = titleColor, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                                            onClick = {
                                                levelMenuOpen = false
                                                mutate { c -> updateArrayItem(c, "languages", idx, "level", id) }
                                            },
                                        )
                                    }
                                }
                            }
                            CvDetailDeleteButton {
                                mutate { c ->
                                    val next = JSONArray()
                                    c.optJSONArray("languages")?.objs().orEmpty().forEachIndexed { i, obj ->
                                        if (i != idx) next.put(obj)
                                    }
                                    c.put("languages", next)
                                }
                            }
                        }
                    }
                    }
                }
            }
        }

        "projects" -> {
            val projs = cv.optJSONArray("projects")?.objs().orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(if (Lang.en) "Key Projects" else "المشاريع البارزة", color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (Lang.en) "Work and platforms demonstrating practical impact" else "المشاريع والمنصات التي تثبت إنجازك العملي",
                            color = subColor,
                            fontSize = 11.sp,
                        )
                    }
                    CvDetailAddButton(if (Lang.en) "New Project" else "مشروع جديد") {
                        mutate { c ->
                            val arr = c.optJSONArray("projects") ?: JSONArray().also { c.put("projects", it) }
                            arr.put(runCatching { CvJs.obj(ctx, "emptyProject") }.getOrElse {
                                JSONObject().put("id", "p${System.nanoTime()}").put("name", "").put("role", "").put("detail", "")
                            })
                        }
                    }
                }
                projs.forEachIndexed { idx, proj ->
                    key(proj.optString("id").ifBlank { "proj:$idx" }) {
                    val pname = proj.optString("name")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (Lang.en) "Project ${idx + 1}: ${pname.ifBlank { "Project Name" }}" else "مشروع ${idx + 1}: ${pname.ifBlank { "اسم المشروع" }}",
                                color = if (dark) Color(0xFFD1D5DB) else Color(0xFF374151),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            CvDetailDeleteButton {
                                mutate { c ->
                                    val next = JSONArray()
                                    c.optJSONArray("projects")?.objs().orEmpty().forEachIndexed { i, obj ->
                                        if (i != idx) next.put(obj)
                                    }
                                    c.put("projects", next)
                                }
                            }
                        }
                        HorizontalDivider(Modifier.padding(bottom = 10.dp), thickness = 1.dp, color = sepColor)
                        CvDetailInput(
                            label = if (Lang.en) "Project Name:" else "اسم المشروع:",
                            value = pname,
                            placeholder = if (Lang.en) "e.g. Smart Commerce App" else "مثال: تطبيق التجارة الذكية",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "projects", idx, "name", v) } },
                        )
                        CvDetailInput(
                            label = if (Lang.en) "Your Role:" else "دورك في المشروع:",
                            value = proj.optString("role"),
                            placeholder = if (Lang.en) "e.g. Project Lead & Principal Developer" else "مثال: مدير المشروع والمطور الرئيسي",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "projects", idx, "role", v) } },
                        )
                        CvDetailInput(
                            label = if (Lang.en) "Impact & Tech Stack:" else "تفاصيل الأثر والتقنيات:",
                            value = proj.optString("detail"),
                            placeholder = if (Lang.en) "Built an end-to-end payment system reducing transaction time by 35%..." else "بناء نظام دفع إلكتروني متكامل وتخفيض زمن المعاملات بنسبة 35%...",
                            onValueChange = { v -> mutate { c -> updateArrayItem(c, "projects", idx, "detail", v) } },
                            minHeight = 68.dp,
                            singleLine = false,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CvDetailInput(
                                label = if (Lang.en) "Year:" else "السنة:",
                                value = proj.optString("year"),
                                placeholder = "2024",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "projects", idx, "year", v) } },
                                modifier = Modifier.weight(1f),
                            )
                            CvDetailInput(
                                label = if (Lang.en) "Link:" else "الرابط:",
                                value = proj.optString("link"),
                                placeholder = "github.com/u/repo",
                                onValueChange = { v -> mutate { c -> updateArrayItem(c, "projects", idx, "link", v) } },
                                modifier = Modifier.weight(1f),
                                ltr = true,
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

/* ---------------- G8-018, G8-019, G8-021, G8-022: Real Interactive A4 PDF Document Viewer ---------------- */

private const val CV_A4_W = 794f
private const val CV_A4_H = 1123f

private val CV_TEMPLATE_IDS = listOf("gulf", "naje", "jadarat", "gold", "modern", "academic", "custom")

private const val CV_SHEET_FALLBACK = """<!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><style>
@font-face{font-family:'Cairo';src:url('font/cairo.ttf') format('truetype');font-weight:400 700;}
html,body{margin:0;background:#ececf1;font-family:'Cairo',sans-serif}
.sheet{box-sizing:border-box;width:min(210mm,100%);min-height:297mm;margin:16px auto;background:#fff;color:#111;padding:22mm 18mm;box-shadow:0 18px 48px rgba(9,9,11,.18)}
h1{margin:0;font-size:28px;font-weight:700}
p{color:#444;font-size:15px;line-height:1.7}
</style></head><body><article class="sheet"><h1>CV</h1><p>تعذّر رسم السيرة من القالب. أعد فتح المعاينة.</p></article></body></html>"""

/**
 * G8-053: 1:1 HTML/CSS port of web CvPreview.tsx + CvPaperStyles.tsx across all 7 templates
 * (naje, gulf, jadarat, gold, modern, academic, custom) with exact A4_W=794, A4_H=1123,
 * paperAccentVars, direction rtl/ltr per cv.lang, Ltr bidi isolation, and print-ready layout.
 */
private fun buildCvPreviewHtml(ctx: Context, cv: JSONObject, sheetId: String = "naje-cv-preview"): String {
    val ar = cv.optString("lang", "ar") != "en"
    val dir = if (ar) "rtl" else "ltr"
    val tpl = cv.optString("template", "gulf").ifBlank { "gulf" }
    val jadarat = tpl == "jadarat"

    fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    fun ltr(s: String, cls: String = ""): String =
        "<span dir=\"ltr\"${if (cls.isNotEmpty()) " class=\"$cls\"" else ""} style=\"unicode-bidi:isolate\">${esc(s)}</span>"

    val accentObj = runCatching { CvJs.obj(ctx, "paperAccentVars", cv) }.getOrNull()
    val accent = safeHex(accentObj?.optString("accent").orEmpty().ifBlank { cv.optString("accentColor") }, "#c4a35a")
    val accentInk = safeHex(accentObj?.optString("ink").orEmpty(), "#8a6a28")

    val tSummary = if (ar) "الملخص المهني" else "Professional Summary"
    val tExp = if (ar) "الخبرات العملية" else "Work Experience"
    val tEdu = if (jadarat) (if (ar) "المؤهلات" else "Qualifications") else (if (ar) "التعليم" else "Education")
    val tSkills = if (ar) "المهارات" else "Skills"
    val tCourses = if (ar) "الدورات التدريبية" else "Training"
    val tCerts = if (ar) "الشهادات المهنية" else "Certifications"
    val tLangs = if (ar) "اللغات" else "Languages"
    val tProjects = if (ar) "المشاريع" else "Projects"
    val tPersonal = if (jadarat) (if (ar) "البيانات الشخصية" else "Personal Data") else (if (ar) "بيانات شخصية" else "Personal")
    val tVolunteer = if (ar) "التطوع" else "Volunteer"
    val tMilitary = if (ar) "الخدمة الوطنية" else "National Service"
    val tRefs = if (ar) "المراجع" else "References"
    val tPubs = if (ar) "الأبحاث والمنشورات" else "Publications"
    val tAch = if (ar) "الإنجازات" else "Achievements"
    val tNat = if (ar) "الجنسية" else "Nationality"
    val tVisa = if (ar) "الإقامة" else "Visa / Status"
    val tNotice = if (ar) "الإشعار" else "Notice"
    val tGpa = if (ar) "المعدل" else "GPA"
    val tCvTitle = if (ar) "السيرة الذاتية" else "Curriculum Vitae"

    fun degreeLbl(lvl: String): String = when (lvl) {
        "high_school" -> if (ar) "ثانوية عامة" else "High School"
        "diploma" -> if (ar) "دبلوم" else "Diploma"
        "bachelor" -> if (ar) "بكالوريوس" else "Bachelor"
        "master" -> if (ar) "ماجستير" else "Master"
        "phd" -> if (ar) "دكتوراه" else "PhD"
        "board" -> if (ar) "بورد / زمالة" else "Board / Fellowship"
        else -> if (ar) "أخرى" else "Other"
    }

    fun langLevelLbl(lvl: String): String = when (lvl) {
        "native" -> if (ar) "لغة أم" else "Native"
        "c2" -> if (ar) "إتقان C2" else "C2 Mastery"
        "c1", "fluent" -> if (ar) "طلاقة" else "Fluent"
        "b2", "upper" -> if (ar) "متقدم" else "Upper"
        "b1", "intermediate" -> if (ar) "متوسط" else "Intermediate"
        "a2", "basic" -> if (ar) "مبتدئ" else "Basic"
        else -> lvl
    }

    fun accreditLbl(acc: String): String = when (acc) {
        "yes" -> if (ar) "معتمدة" else "Accredited"
        "no" -> if (ar) "غير معتمدة" else "Not accredited"
        "internal" -> if (ar) "داخلية" else "Internal"
        else -> ""
    }

    fun skillItems(): List<String> =
        cv.optString("skills").split(Regex("[,،\\n]")).map { it.trim() }.filter { it.isNotEmpty() }

    fun detailedSkills(): List<Pair<String, String>> =
        cv.optJSONArray("skillsList")?.objs().orEmpty()
            .map { it.optString("name").trim() to it.optString("level").trim() }
            .filter { it.first.isNotEmpty() }

    fun personalRows(skipGulfTrio: Boolean = false): List<Pair<String, String>> {
        val rows = ArrayList<Pair<String, String>>()
        fun add(k: String, v: String) { if (v.isNotBlank()) rows.add(k to v.trim()) }
        if (!skipGulfTrio) {
            add(if (ar) "الجنسية" else "Nationality", cv.optString("nationality"))
            add(if (ar) "الإقامة" else "Visa", cv.optString("visa"))
            add(if (ar) "الإشعار" else "Notice", cv.optString("notice"))
        }
        add(if (ar) "الميلاد" else "DOB", cv.optString("dob"))
        add(if (ar) "العمر" else "Age", cv.optString("age"))
        cv.optString("gender").takeIf { it.isNotBlank() }?.let { g ->
            add(if (ar) "الجنس" else "Gender", if (g == "male") (if (ar) "ذكر" else "Male") else (if (ar) "أنثى" else "Female"))
        }
        cv.optString("marital").takeIf { it.isNotBlank() }?.let { m ->
            add(if (ar) "الحالة" else "Status", if (m == "married") (if (ar) "متزوج" else "Married") else (if (ar) "أعزب" else "Single"))
        }
        add(if (ar) "الرخصة" else "Licence", cv.optString("license"))
        add(if (ar) "التوفر" else "Availability", cv.optString("availability"))
        return rows
    }

    fun photoHtml(shape: String, size: Int, height: Int = size): String {
        val photo = cv.optString("photo").trim()
        if (!cv.optBoolean("showPhoto") || !isSafePhotoDataUrl(photo)) return ""
        val radius = when (shape) {
            "circle" -> "50%"
            "rounded" -> "12px"
            else -> "0px"
        }
        val border = when (shape) {
            "circle", "rounded" -> "2px solid var(--cv-accent,#c4a35a)"
            "square" -> "1px solid #1b2838"
            else -> "1px solid #d4d4d8"
        }
        return "<img src=\"${esc(photo)}\" alt=\"\" width=\"$size\" height=\"$height\" style=\"width:${size}px;height:${height}px;object-fit:cover;object-position:center 18%;border-radius:$radius;border:$border;flex-shrink:0;display:block;background:#e7e5e4\"/>"
    }

    fun contactLineHtml(cls: String = "contact-line", sep: String = "  ·  "): String {
        val loc = listOf(cv.optString("city"), cv.optString("country")).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(if (ar) "، " else ", ")
        val parts = ArrayList<String>()
        if (loc.isNotEmpty()) parts.add("<span>${esc(loc)}</span>")
        cv.optString("phone").trim().takeIf { it.isNotEmpty() }?.let { parts.add(ltr(it)) }
        cv.optString("email").trim().takeIf { it.isNotEmpty() }?.let { parts.add(ltr(it)) }
        cv.optString("linkedin").trim().takeIf { it.isNotEmpty() }?.let { parts.add(ltr(it)) }
        dedupeContactLinks(cv.optString("portfolio"), cv.optString("github")).forEach { parts.add(ltr(it)) }
        if (parts.isEmpty()) return ""
        return "<p class=\"$cls\" style=\"overflow-wrap:anywhere\">${parts.joinToString(sep)}</p>"
    }

    fun nameLineHtml(cls: String): String {
        val fullName = cv.optString("fullName").trim().ifEmpty { if (ar) "اسمك الثلاثي" else "Your full name" }
        return "<h1 class=\"$cls\">${esc(fullName)}</h1>"
    }

    fun headlineHtml(cls: String): String {
        val hl = cv.optString("headline").trim()
        if (hl.isEmpty()) return ""
        return "<p class=\"$cls\">${esc(hl)}</p>"
    }

    fun sectionWrap(
        title: String,
        tone: String,
        body: String,
        customSectionStyle: String = "left-stripe",
        primary: String = "#0f172a",
        cAccent: String = "#059669",
        surfaceBg: String = "#f1f5f9",
        compact: Boolean = false,
    ): String {
        if (body.isBlank()) return ""
        // Injection sinks: every color interpolated into style="..." must be a strict #RRGGBB (finding 1).
        val primary = safeHex(primary, "#0f172a")
        val cAccent = safeHex(cAccent, "#059669")
        val surfaceBg = safeHex(surfaceBg, "#f1f5f9")
        val upper = !ar && (tone in listOf("naje", "gold", "academic", "modern") || customSectionStyle == "minimal-caps")
        val upStyle = if (upper) "text-transform:uppercase;" else ""
        val mt = when {
            compact -> "10px"
            tone == "gold" -> "20px"
            tone == "academic" -> "16px"
            else -> "12px"
        }
        if (tone == "custom") {
            val head = when (customSectionStyle) {
                "accent-pill" -> "<div style=\"margin-bottom:8px;display:flex;align-items:center;gap:8px\"><h3 style=\"display:inline-block;border-radius:6px;padding:2px 10px;font-size:9.5px;font-weight:900;letter-spacing:0.06em;background:$cAccent;color:#fff;$upStyle\">${esc(title)}</h3><div style=\"height:1px;flex:1;background:${cAccent}33\"></div></div>"
                "boxed-header" -> "<h3 style=\"margin-bottom:8px;border-radius:2px;padding:4px 10px;font-size:10px;font-weight:900;letter-spacing:0.08em;background:$surfaceBg;color:$primary;border-inline-start:3px solid $cAccent;$upStyle\">${esc(title)}</h3>"
                "double-rule" -> "<h3 style=\"margin-bottom:6px;border-top:1px solid $cAccent;border-bottom:1px solid $cAccent;padding:3px 0;font-size:9.5px;font-weight:900;letter-spacing:0.12em;color:$primary;$upStyle\">${esc(title)}</h3>"
                "minimal-caps" -> "<h3 style=\"margin-bottom:6px;font-size:8.5px;font-weight:900;letter-spacing:0.2em;color:$cAccent;$upStyle\">${esc(title)}</h3>"
                "underline-clean" -> "<h3 style=\"margin-bottom:8px;border-bottom:1.5px solid $cAccent;padding-bottom:3px;font-size:10px;font-weight:900;letter-spacing:0.08em;color:$primary;$upStyle\">${esc(title)}</h3>"
                else -> "<h3 style=\"margin-bottom:8px;border-bottom:1px solid #e2e8f0;padding-bottom:3px;padding-inline-start:8px;border-inline-start:3.5px solid $cAccent;font-size:10px;font-weight:900;letter-spacing:0.08em;color:$primary;$upStyle\">${esc(title)}</h3>"
            }
            return "<section style=\"margin-top:$mt\">$head$body</section>"
        }
        val headHtml = when (tone) {
            "naje" -> "<h3 style=\"margin-bottom:6px;border-bottom:1.5px solid #000;padding-bottom:3px;font-size:9.5px;font-weight:900;letter-spacing:0.16em;color:#000;$upStyle\">${esc(title)}</h3>"
            "gulf" -> "<h3 style=\"margin-bottom:6px;border-bottom:1px solid var(--cv-accent,#c4a35a);padding-bottom:3px;font-size:9.5px;font-weight:900;letter-spacing:0.1em;color:#1a140c\">${esc(title)}</h3>"
            "jadarat" -> "<h3 style=\"margin-bottom:6px;background:#e8eef4;padding:5px 8px;font-size:10.5px;font-weight:700;color:#1a2a3a\">${esc(title)}</h3>"
            "gold" -> "<h3 style=\"margin-bottom:0;font-size:8.5px;font-weight:900;letter-spacing:0.22em;color:var(--cv-accent-ink,#8a6a28);$upStyle\">${esc(title)}</h3><div style=\"margin:4px 0 10px;height:1px;width:44px;background:var(--cv-accent,#c4a35a)\"></div>"
            "modern" -> "<h3 style=\"margin-bottom:6px;border-bottom:1px solid color-mix(in srgb,var(--cv-accent,#c4a35a) 45%,transparent);padding-bottom:3px;font-size:9.5px;font-weight:900;letter-spacing:0.14em;color:var(--cv-accent-ink,#6e5420);$upStyle\">${esc(title)}</h3>"
            "academic" -> "<h3 style=\"margin-bottom:6px;border-bottom:1px solid #1e293b;padding-bottom:3px;font-size:10px;font-weight:700;letter-spacing:0.12em;color:#0f172a;$upStyle\">${esc(title)}</h3>"
            else -> "<h3 style=\"margin-bottom:6px;border-bottom:1.5px solid #000;padding-bottom:3px;font-size:9.5px;font-weight:900;color:#000;$upStyle\">${esc(title)}</h3>"
        }
        return "<section style=\"margin-top:$mt\">$headHtml$body</section>"
    }

    fun sectionOrderKeys(): List<String> {
        val standard = listOf("summary", "personal", "experience", "education", "skills", "courses", "certs", "langs", "projects", "achievements", "publications", "volunteer", "military", "custom", "refs")
        fun merge(pref: List<String>): List<String> {
            val out = ArrayList<String>()
            val seen = HashSet<String>()
            pref.forEach { if (it.isNotBlank() && seen.add(it)) out.add(it) }
            standard.forEach { if (seen.add(it)) out.add(it) }
            return out
        }
        cv.optJSONArray("sectionOrderOverride")?.let { arr ->
            val pref = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            if (pref.isNotEmpty()) return merge(pref)
        }
        if (tpl == "custom") {
            cv.optJSONObject("customTemplate")?.optJSONArray("sectionOrder")?.let { arr ->
                val pref = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                if (pref.isNotEmpty()) return merge(pref)
            }
        }
        val persona = cv.optString("persona")
        return when {
            tpl == "academic" -> listOf("summary", "education", "publications", "experience", "projects", "achievements", "skills", "courses", "certs", "langs", "volunteer", "military", "custom", "refs")
            persona == "freelancer" -> listOf("summary", "personal", "experience", "projects", "skills", "education", "certs", "courses", "langs", "achievements", "publications", "volunteer", "military", "custom", "refs")
            persona == "manager" -> listOf("summary", "personal", "experience", "achievements", "skills", "education", "certs", "courses", "projects", "langs", "publications", "volunteer", "military", "custom", "refs")
            persona in listOf("student", "graduate", "no_experience") -> listOf("summary", "personal", "education", "projects", "experience", "skills", "courses", "certs", "langs", "achievements", "publications", "volunteer", "military", "custom", "refs")
            else -> standard
        }
    }

    fun certsHtml(): String {
        val items = cv.optJSONArray("certificates")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
        if (items.isEmpty()) return ""
        return items.joinToString("") { c ->
            val sb = StringBuilder("<p style=\"margin:0 0 4px;font-size:9px;color:#1e293b\"><span style=\"font-weight:900\">${esc(c.optString("name"))}</span>")
            c.optString("issuer").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" — ${esc(it)}") }
            c.optString("year").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" · ${ltr(it)}") }
            c.optString("idNumber").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" · ID ${ltr(it)}") }
            c.optString("expires").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" · ${if (ar) "تنتهي" else "exp."} ${ltr(it)}") }
            sb.append("</p>")
            sb.toString()
        }
    }

    fun skillsBlockHtml(skillStyle: String, primary: String, cAccent: String, surfaceBg: String): String {
        val primary = safeHex(primary, "#0f172a")
        val cAccent = safeHex(cAccent, "#059669")
        val surfaceBg = safeHex(surfaceBg, "#f1f5f9")
        val items = skillItems()
        val det = detailedSkills()
        if (items.isEmpty() && det.isEmpty()) return ""
        val names = if (items.isNotEmpty()) items else det.map { it.first }
        fun pillsHtml(list: List<String>): String =
            "<div style=\"display:flex;flex-wrap:wrap;gap:6px\">" + list.joinToString("") { s ->
                "<span style=\"border-radius:6px;padding:3px 8px;font-size:8.5px;font-weight:700;background:$surfaceBg;color:$primary;border:1px solid ${cAccent}38\">${esc(s)}</span>"
            } + "</div>"
        // Never invent proficiency percentages: without user-provided levels, fall back to pills.
        val style = if (skillStyle == "level-bars" && det.isEmpty()) "pills" else skillStyle
        return when (style) {
            "pills" -> pillsHtml(names)
            "grid-tags" -> "<div style=\"display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:6px\">" + names.joinToString("") { s ->
                "<div style=\"display:flex;align-items:center;gap:6px;border-radius:2px;padding:4px 8px;font-size:8.5px;font-weight:600;background:$surfaceBg;color:$primary\"><span style=\"width:6px;height:6px;border-radius:50%;flex-shrink:0;background:$cAccent\"></span><span style=\"overflow:hidden;text-overflow:ellipsis;white-space:nowrap\">${esc(s)}</span></div>"
            } + "</div>"
            "level-bars" -> {
                val rows = det.map { (n, lvl) ->
                    n to when (lvl) { "expert" -> 95; "advanced" -> 82; "intermediate" -> 65; else -> 42 }
                }
                "<div style=\"display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:6px 16px\">" + rows.joinToString("") { (n, pct) ->
                    "<div><div style=\"display:flex;justify-content:space-between;font-size:8.5px;font-weight:700;color:$primary;margin-bottom:2px\"><span>${esc(n)}</span><span style=\"font-size:7.5px;opacity:.6\">$pct%</span></div><div style=\"height:4px;width:100%;border-radius:999px;background:$surfaceBg;overflow:hidden\"><div style=\"height:100%;width:$pct%;border-radius:999px;background:$cAccent\"></div></div></div>"
                } + "</div>"
            }
            else -> "<p style=\"margin:0;font-size:9px;line-height:1.6;color:#1e293b\">${names.joinToString("  ·  ") { esc(it) }}</p>"
        }
    }

    fun bodySectionsHtml(
        tone: String,
        hide: Set<String> = emptySet(),
        only: Set<String>? = null,
        sectionTitles: JSONObject? = null,
        customSectionStyle: String = "left-stripe",
        customSkillStyle: String = "inline-dots",
        primary: String = "#0f172a",
        cAccent: String = "#059669",
        surfaceBg: String = "#f1f5f9",
        compact: Boolean = false,
    ): String {
        fun include(k: String) = k !in hide && (only == null || k in only)
        fun lbl(k: String, fb: String) = sectionTitles?.optString(k)?.trim()?.takeIf { it.isNotEmpty() } ?: fb
        val nodes = HashMap<String, String>()

        if (include("summary") && cv.optString("summary").isNotBlank()) {
            val fs = if (tone == "gold") "10.5px;line-height:1.6" else "10px;line-height:1.45"
            nodes["summary"] = sectionWrap(lbl("summary", tSummary), tone, "<p style=\"margin:0;font-size:$fs;color:#1e293b;white-space:pre-wrap\">${esc(cv.optString("summary"))}</p>", customSectionStyle, primary, cAccent, surfaceBg, compact)
        }
        if (include("personal") && cv.optBoolean("showPersonal")) {
            val rows = personalRows(skipGulfTrio = tone == "gulf")
            if (rows.isNotEmpty()) {
                val inner = "<div style=\"display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:2px 12px;font-size:8.5px;color:#334155\">" +
                    rows.joinToString("") { (k, v) -> "<p style=\"margin:0\"><span style=\"font-weight:700;color:#64748b\">${esc(k)}: </span>${esc(v)}</p>" } + "</div>"
                nodes["personal"] = sectionWrap(lbl("personal", tPersonal), tone, inner, customSectionStyle, primary, cAccent, surfaceBg, compact)
            }
        }
        if (include("experience")) {
            val items = cv.optJSONArray("experiences")?.objs().orEmpty().filter { it.optString("title").isNotBlank() || it.optString("company").isNotBlank() }
            if (items.isNotEmpty()) {
                val ats = tone == "naje" || tone == "jadarat"
                val mb = if (tone == "gold") "12px" else "8px"
                val titleFs = if (tone == "gold") "11.5px" else "10.5px"
                val bStyle = if (tone == "gold") "font-size:9.5px;line-height:1.55;color:#334155" else "font-size:9px;line-height:1.4;color:#334155"
                val inner = items.joinToString("") { e ->
                    val range = runCatching { CvJs.str(ctx, "rangeLabel", e.optString("start"), e.optString("end"), e.optBoolean("current"), if (ar) "ar" else "en") }
                        .getOrElse { listOf(e.optString("start"), if (e.optBoolean("current")) (if (ar) "الآن" else "Present") else e.optString("end")).filter { it.isNotBlank() }.joinToString(" — ") }
                    val bullets = runCatching {
                        val a = CvJs.arr(ctx, "bulletsOf", e.optString("bullets"))
                        (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() }
                    }.getOrElse {
                        e.optString("bullets").lines().map { it.trim().trimStart('•', '-', '*').trim() }.filter { it.isNotEmpty() }
                    }
                    val empType = e.optString("employmentType").takeIf { it.isNotBlank() }?.let {
                        runCatching { CvJs.str(ctx, "employmentLabel", it, if (ar) "ar" else "en") }.getOrDefault(it)
                    }.orEmpty()
                    val bulletsHtml = bullets.joinToString("") { b ->
                        if (ats) "<p style=\"margin:2px 0 0;$bStyle\">- ${esc(b)}</p>"
                        else "<p style=\"margin:2px 0 0;display:flex;gap:6px;$bStyle\"><span style=\"margin-top:5px;width:3.5px;height:3.5px;border-radius:50%;background:#334155;flex-shrink:0\"></span><span>${esc(b)}</span></p>"
                    }
                    "<div style=\"margin-bottom:$mb\"><div style=\"display:flex;align-items:baseline;justify-content:space-between;gap:8px\"><p style=\"margin:0;font-weight:900;color:#0f172a;font-size:$titleFs\">${esc(e.optString("title"))}${if (e.optString("company").isNotBlank()) "<span style=\"font-weight:600;color:#475569\"> — ${esc(e.optString("company"))}</span>" else ""}${if (empType.isNotBlank()) "<span style=\"font-weight:400;color:#64748b\"> · ${esc(empType)}</span>" else ""}</p>${if (range.isNotBlank()) "<span style=\"flex-shrink:0;font-size:8px;color:#64748b\">${ltr(range)}</span>" else ""}</div>${if (e.optString("city").isNotBlank()) "<p style=\"margin:0;font-size:8px;color:#64748b\">${esc(e.optString("city"))}</p>" else ""}<div style=\"margin-top:2px\">$bulletsHtml</div></div>"
                }
                nodes["experience"] = sectionWrap(lbl("experience", tExp), tone, inner, customSectionStyle, primary, cAccent, surfaceBg, compact)
            }
        }
        if (include("education")) {
            val items = cv.optJSONArray("education")?.objs().orEmpty().filter { it.optString("school").isNotBlank() || it.optString("field").isNotBlank() }
            if (items.isNotEmpty()) {
                val prom = tone == "academic"
                val inner = items.joinToString("") { e ->
                    val deg = degreeLbl(e.optString("degreeLevel", "bachelor"))
                    val field = e.optString("field").trim()
                    val gpa = e.optString("gpa").trim()
                    val showGpa = gpa.isNotEmpty() && e.optBoolean("showGpa", true)
                    val schoolLine = buildString {
                        append(esc(e.optString("school")))
                        e.optString("year").trim().takeIf { it.isNotEmpty() }?.let { append(" · ${ltr(it)}") }
                        e.optString("honors").trim().takeIf { it.isNotEmpty() }?.let { append(" · ${esc(it)}") }
                    }
                    "<div style=\"margin-bottom:${if (prom) "10px" else "6px"}\"><p style=\"margin:0;font-weight:900;color:#0f172a;font-size:${if (prom) "11px" else "10px"}\">${esc(deg)}${if (field.isNotEmpty()) " · ${esc(field)}" else ""}</p><p style=\"margin:0;font-size:9px;color:#475569\">$schoolLine</p>${if (showGpa) "<p style=\"margin:0;color:#1e293b;font-size:${if (prom) "9.5px;font-weight:700" else "8.5px"}\">$tGpa ${esc(gpa)}/${esc(e.optString("gpaScale", "4"))}</p>" else ""}</div>"
                }
                nodes["education"] = sectionWrap(lbl("education", tEdu), tone, inner, customSectionStyle, primary, cAccent, surfaceBg, compact)
            }
        }
        if (include("skills") && (skillItems().isNotEmpty() || detailedSkills().isNotEmpty())) {
            nodes["skills"] = sectionWrap(lbl("skills", tSkills), tone, skillsBlockHtml(customSkillStyle, primary, cAccent, surfaceBg), customSectionStyle, primary, cAccent, surfaceBg, compact)
        }
        if (include("courses")) {
            val items = cv.optJSONArray("courses")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
            if (items.isNotEmpty()) {
                val inner = items.joinToString("") { c ->
                    val meta = listOf(
                        c.optString("issuer").trim(),
                        c.optString("year").trim(),
                        c.optString("hours").trim().takeIf { it.isNotEmpty() }?.let { "$it ${if (ar) "ساعة" else "hrs"}" }.orEmpty(),
                        accreditLbl(c.optString("accredited")),
                    ).filter { it.isNotEmpty() }.joinToString(" · ")
                    "<div style=\"margin-bottom:6px\"><p style=\"margin:0;font-size:10px;font-weight:900;color:#0f172a\">${esc(c.optString("name"))}</p>${if (meta.isNotEmpty()) "<p style=\"margin:0;font-size:8.5px;color:#475569\">${esc(meta)}</p>" else ""}${if (c.optString("gained").isNotBlank()) "<p style=\"margin:0;font-size:8.5px;color:#334155\">${esc(c.optString("gained"))}</p>" else ""}</div>"
                }
                nodes["courses"] = sectionWrap(lbl("courses", tCourses), tone, inner, customSectionStyle, primary, cAccent, surfaceBg, compact)
            }
        }
        if (include("certs")) {
            val ch = certsHtml()
            if (ch.isNotEmpty()) nodes["certs"] = sectionWrap(lbl("certs", tCerts), tone, ch, customSectionStyle, primary, cAccent, surfaceBg, compact)
        }
        if (include("langs")) {
            val items = cv.optJSONArray("languages")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
            if (items.isNotEmpty()) {
                val line = items.joinToString("  ·  ") { l -> "${esc(l.optString("name"))} (${esc(langLevelLbl(l.optString("level")))})" }
                nodes["langs"] = sectionWrap(lbl("langs", tLangs), tone, "<p style=\"margin:0;font-size:9px;color:#1e293b\">$line</p>", customSectionStyle, primary, cAccent, surfaceBg, compact)
            }
        }
        if (include("projects")) {
            val items = cv.optJSONArray("projects")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
            if (items.isNotEmpty()) {
                val inner = items.joinToString("") { p ->
                    val sb = StringBuilder("<p style=\"margin:0 0 4px;font-size:9px;color:#1e293b\"><span style=\"font-weight:900\">${esc(p.optString("name"))}</span>")
                    p.optString("role").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" — ${esc(it)}") }
                    p.optString("year").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" · ${ltr(it)}") }
                    p.optString("detail").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" · ${esc(it)}") }
                    sb.append("</p>")
                    sb.toString()
                }
                nodes["projects"] = sectionWrap(lbl("projects", tProjects), tone, inner, customSectionStyle, primary, cAccent, surfaceBg, compact)
            }
        }
        if (include("achievements")) {
            val items = cv.optJSONArray("achievements")?.objs().orEmpty().filter { it.optString("title").isNotBlank() }
            if (items.isNotEmpty()) {
                val inner = items.joinToString("") { a ->
                    val sb = StringBuilder("<p style=\"margin:0 0 4px;font-size:9px;color:#1e293b\"><span style=\"font-weight:900\">${esc(a.optString("title"))}</span>")
                    a.optString("org").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" — ${esc(it)}") }
                    a.optString("year").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" · ${ltr(it)}") }
                    a.optString("detail").trim().takeIf { it.isNotEmpty() }?.let { sb.append(" · ${esc(it)}") }
                    sb.append("</p>")
                    sb.toString()
                }
                nodes["achievements"] = sectionWrap(lbl("achievements", tAch), tone, inner, customSectionStyle, primary, cAccent, surfaceBg, compact)
            }
        }
        if (include("publications")) {
            val items = cv.optJSONArray("publications")?.objs().orEmpty().filter { it.optString("title").isNotBlank() }
            if (items.isNotEmpty()) {
                val inner = items.mapIndexed { i, p ->
                    val sb = StringBuilder("<p style=\"margin:0 0 4px;font-size:9px;line-height:1.4;color:#1e293b\">")
                    if (items.size > 1) sb.append("${i + 1}. ")
                    sb.append("<span style=\"font-weight:900\">${esc(p.optString("title"))}</span>")
                    p.optString("venue").trim().takeIf { it.isNotEmpty() }?.let { sb.append(". ${esc(it)}") }
                    p.optString("year").trim().takeIf { it.isNotEmpty() }?.let { sb.append(", ${ltr(it)}") }
                    p.optString("doi").trim().takeIf { it.isNotEmpty() }?.let { sb.append(". DOI ${ltr(it)}") }
                    sb.append("</p>")
                    sb.toString()
                }.joinToString("")
                nodes["publications"] = sectionWrap(lbl("publications", tPubs), tone, inner, customSectionStyle, primary, cAccent, surfaceBg, compact)
            }
        }
        if (include("volunteer") && cv.optString("volunteer").isNotBlank()) {
            nodes["volunteer"] = sectionWrap(lbl("volunteer", tVolunteer), tone, "<p style=\"margin:0;font-size:9px;line-height:1.4;color:#1e293b\">${esc(cv.optString("volunteer"))}</p>", customSectionStyle, primary, cAccent, surfaceBg, compact)
        }
        if (include("military") && cv.optString("military").isNotBlank()) {
            nodes["military"] = sectionWrap(lbl("military", tMilitary), tone, "<p style=\"margin:0;font-size:9px;line-height:1.4;color:#1e293b\">${esc(cv.optString("military"))}</p>", customSectionStyle, primary, cAccent, surfaceBg, compact)
        }
        if (include("custom")) {
            val items = cv.optJSONArray("customSections")?.objs().orEmpty().filter { it.optString("title").isNotBlank() || it.optString("body").isNotBlank() }
            if (items.isNotEmpty()) {
                nodes["custom"] = items.joinToString("") { s ->
                    val title = s.optString("title").trim().ifEmpty { if (ar) "قسم إضافي" else "Additional" }
                    sectionWrap(title, tone, "<p style=\"margin:0;white-space:pre-wrap;font-size:9px;line-height:1.4;color:#1e293b\">${esc(s.optString("body"))}</p>", customSectionStyle, primary, cAccent, surfaceBg, compact)
                }
            }
        }
        if (include("refs") && cv.optString("references").isNotBlank()) {
            nodes["refs"] = sectionWrap(lbl("refs", tRefs), tone, "<p style=\"margin:0;font-size:9px;line-height:1.4;color:#1e293b\">${esc(cv.optString("references"))}</p>", customSectionStyle, primary, cAccent, surfaceBg, compact)
        }
        return sectionOrderKeys().mapNotNull { nodes[it] }.joinToString("")
    }

    fun paperWrap(padding: String, innerHtml: String, pageBg: String = "#ffffff", fontCss: String = "'Cairo','Segoe UI',Tahoma,sans-serif"): String =
        "<article id=\"$sheetId\" dir=\"$dir\" style=\"position:relative;width:794px;min-height:1123px;padding:$padding;font-family:$fontCss;background:${safeHex(pageBg, "#ffffff")};box-sizing:border-box;overflow:hidden;color:#0f172a;--cv-accent:$accent;--cv-accent-ink:$accentInk\">$innerHtml</article>"

    val sheetHtml = when (tpl) {
        "gulf" -> {
            val gulfCells = listOfNotNull(
                cv.optString("nationality").trim().takeIf { it.isNotEmpty() }?.let { tNat to it },
                cv.optString("visa").trim().takeIf { it.isNotEmpty() }?.let { tVisa to it },
                cv.optString("notice").trim().takeIf { it.isNotEmpty() }?.let { tNotice to it },
            )
            val gulfRow = if (gulfCells.isEmpty()) "" else
                "<div style=\"margin-top:12px;display:grid;grid-template-columns:repeat(${gulfCells.size},minmax(0,1fr));gap:8px;border-top:1px solid color-mix(in srgb,var(--cv-accent,#c4a35a) 80%,transparent);padding-top:8px\">" +
                    gulfCells.joinToString("") { (k, v) -> "<div><p style=\"margin:0;font-size:7.5px;font-weight:900;letter-spacing:0.14em;color:var(--cv-accent-ink,#8a6a28)\">${esc(k)}</p><p style=\"margin:0;font-size:9px;font-weight:700;color:#1e293b\">${esc(v)}</p></div>" } + "</div>"
            val hdr = "<div style=\"position:absolute;left:0;right:0;top:0;height:3px;background:var(--cv-accent,#c4a35a)\"></div>" +
                "<header style=\"display:flex;align-items:flex-start;gap:16px;direction:ltr;border-bottom:1px solid var(--cv-accent,#c4a35a);padding-bottom:12px\"><div style=\"min-width:0;flex:1;direction:$dir\">" +
                nameLineHtml("n-gulf") + headlineHtml("hl-gulf") + "<div style=\"margin-top:6px\">${contactLineHtml()}</div>$gulfRow</div>${photoHtml("circle", 92)}</header>"
            paperWrap("38px 44px 44px", hdr + bodySectionsHtml("gulf"))
        }
        "jadarat" -> {
            val ltrKeys = setOf("Email", "البريد", "Mobile", "الجوال", "LinkedIn", "DOB", "الميلاد")
            val rows = buildList {
                cv.optString("fullName").trim().takeIf { it.isNotEmpty() }?.let { add((if (ar) "الاسم" else "Name") to it) }
                cv.optString("headline").trim().takeIf { it.isNotEmpty() }?.let { add((if (ar) "المسمّى" else "Title") to it) }
                cv.optString("phone").trim().takeIf { it.isNotEmpty() }?.let { add((if (ar) "الجوال" else "Mobile") to it) }
                cv.optString("email").trim().takeIf { it.isNotEmpty() }?.let { add((if (ar) "البريد" else "Email") to it) }
                val loc = listOf(cv.optString("city"), cv.optString("country")).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(if (ar) "، " else ", ")
                if (loc.isNotEmpty()) add((if (ar) "المدينة" else "City") to loc)
                cv.optString("linkedin").trim().takeIf { it.isNotEmpty() }?.let { add("LinkedIn" to it) }
                if (cv.optBoolean("showPersonal")) addAll(personalRows())
            }
            val grid = "<div style=\"display:grid;grid-template-columns:repeat(2,minmax(0,1fr));column-gap:16px\">" +
                rows.joinToString("") { (k, v) ->
                    val valHtml = if (k in ltrKeys) ltr(v) else esc(v)
                    "<div style=\"display:flex;align-items:baseline;gap:8px;border-bottom:1px solid #e2e8f0;padding:5px 0;font-size:9px\"><span style=\"flex-shrink:0;font-weight:700;color:#64748b\">${esc(k)}</span><span style=\"min-width:0;color:#1e293b;overflow-wrap:anywhere\">$valHtml</span></div>"
                } + "</div>"
            val top = "<p style=\"margin:0 0 8px;text-align:center;font-size:10px;font-weight:700;letter-spacing:0.18em;color:#64748b\">$tCvTitle</p>" +
                "<div style=\"text-align:center\">${nameLineHtml("n-jadarat")}${headlineHtml("hl-jadarat")}</div>" +
                "<section style=\"margin-top:16px\"><h3 style=\"margin:0 0 6px;background:#e8eef4;padding:5px 8px;font-size:10.5px;font-weight:700;color:#1a2a3a\">$tPersonal</h3>$grid</section>"
            paperWrap("40px 46px 46px", top + bodySectionsHtml("jadarat", hide = setOf("personal")))
        }
        "gold" -> {
            val hdr = "<header style=\"display:flex;align-items:flex-start;gap:16px;direction:ltr\"><div style=\"min-width:0;flex:1;direction:$dir\">" +
                nameLineHtml("n-gold") +
                "<div style=\"margin-top:10px;display:flex;align-items:center;gap:8px\"><span style=\"height:1px;width:40px;background:var(--cv-accent,#c4a35a)\"></span><span style=\"height:1px;flex:1;background:color-mix(in srgb,var(--cv-accent,#c4a35a) 35%,transparent)\"></span></div>" +
                headlineHtml("hl-gold") + "<div style=\"margin-top:8px\">${contactLineHtml("contact-gold")}</div></div>${photoHtml("circle", 80)}</header>"
            paperWrap("56px 58px 52px", hdr + bodySectionsHtml("gold"))
        }
        "modern" -> {
            val skills = skillItems()
            val langs = cv.optJSONArray("languages")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
            val sidePersonal = personalRows().take(6)
            val loc = listOf(cv.optString("city"), cv.optString("country")).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(if (ar) "، " else ", ")
            val photo = cv.optString("photo").trim()
            val sidePhoto = if (cv.optBoolean("showPhoto") && isSafePhotoDataUrl(photo))
                "<img src=\"${esc(photo)}\" alt=\"\" style=\"width:100%;height:188px;object-fit:cover;object-position:center 18%;border:1px solid #1b2838;display:block;margin-bottom:16px;background:#1b2838\"/>" else ""
            val sideSb = StringBuilder()
            sideSb.append("<aside style=\"width:228px;flex-shrink:0;align-self:stretch;padding:32px 20px;background:#0c1929;color:#f3ead8;box-sizing:border-box\">")
            sideSb.append(sidePhoto)
            sideSb.append("<h1 style=\"margin:0;font-size:17px;font-weight:900;line-height:1.2;color:#f3ead8\">${esc(cv.optString("fullName").ifBlank { "—" })}</h1>")
            cv.optString("headline").trim().takeIf { it.isNotEmpty() }?.let {
                sideSb.append("<p style=\"margin:4px 0 0;font-size:10px;font-weight:700;color:var(--cv-accent,#c4a35a)\">${esc(it)}</p>")
            }
            sideSb.append("<div style=\"margin-top:20px;font-size:8px;line-height:1.6;color:rgba(255,255,255,0.7);overflow-wrap:anywhere\">")
            cv.optString("phone").trim().takeIf { it.isNotEmpty() }?.let { sideSb.append("<p style=\"margin:0 0 3px\">${ltr(it)}</p>") }
            cv.optString("email").trim().takeIf { it.isNotEmpty() }?.let { sideSb.append("<p style=\"margin:0 0 3px\">${ltr(it)}</p>") }
            if (loc.isNotEmpty()) sideSb.append("<p style=\"margin:0 0 3px\">${esc(loc)}</p>")
            cv.optString("linkedin").trim().takeIf { it.isNotEmpty() }?.let { sideSb.append("<p style=\"margin:0 0 3px\">${ltr(it)}</p>") }
            cv.optString("portfolio").trim().takeIf { it.isNotEmpty() }?.let { sideSb.append("<p style=\"margin:0 0 3px\">${ltr(it)}</p>") }
            sideSb.append("</div>")
            if (cv.optBoolean("showPersonal") && sidePersonal.isNotEmpty()) {
                sideSb.append("<div style=\"margin-top:20px\"><p style=\"margin:0 0 6px;font-size:8px;font-weight:900;letter-spacing:0.16em;color:var(--cv-accent,#c4a35a)\">$tPersonal</p>")
                sidePersonal.forEach { (k, v) -> sideSb.append("<p style=\"margin:0 0 3px;font-size:8px;color:rgba(255,255,255,0.75)\"><span style=\"color:rgba(255,255,255,0.45)\">${esc(k)} · </span>${esc(v)}</p>") }
                sideSb.append("</div>")
            }
            if (skills.isNotEmpty()) {
                sideSb.append("<div style=\"margin-top:20px\"><p style=\"margin:0 0 6px;font-size:8px;font-weight:900;letter-spacing:0.16em;color:var(--cv-accent,#c4a35a)\">$tSkills</p><div style=\"display:flex;flex-direction:column;gap:4px;font-size:8px;color:rgba(255,255,255,0.8)\">")
                skills.forEach { s -> sideSb.append("<span>${esc(s)}</span>") }
                sideSb.append("</div></div>")
            }
            if (langs.isNotEmpty()) {
                sideSb.append("<div style=\"margin-top:20px\"><p style=\"margin:0 0 6px;font-size:8px;font-weight:900;letter-spacing:0.16em;color:var(--cv-accent,#c4a35a)\">$tLangs</p><p style=\"margin:0;font-size:8px;line-height:1.5;color:rgba(255,255,255,0.8)\">${langs.joinToString("  ·  ") { esc(it.optString("name")) }}</p></div>")
            }
            sideSb.append("</aside>")
            val main = "<div style=\"min-width:0;flex:1;padding:32px 28px;box-sizing:border-box\"><div style=\"margin-bottom:12px\">${contactLineHtml("contact-muted")}</div>${bodySectionsHtml("modern", hide = setOf("skills", "langs", "personal"))}</div>"
            paperWrap("0", "<div style=\"display:flex;min-height:1123px\">$sideSb$main</div>")
        }
        "academic" -> {
            val extras = if (cv.optBoolean("showPersonal")) personalRows() else emptyList()
            val photoPart = photoHtml("plain", 64, 80).takeIf { it.isNotEmpty() }?.let { "<div style=\"margin-top:12px;display:flex;justify-content:center\">$it</div>" }.orEmpty()
            val hdr = "<header style=\"margin-bottom:4px;border-bottom:1px solid #1e293b;padding-bottom:12px;text-align:center\">" +
                "<p style=\"margin:0 0 6px;font-size:8px;font-weight:700;letter-spacing:0.22em;color:#64748b\">$tCvTitle</p>" +
                nameLineHtml("n-acad") + headlineHtml("hl-acad") +
                "<div style=\"margin:8px auto 0;max-width:520px\">${contactLineHtml()}</div>$photoPart</header>"
            val extrasHtml = if (extras.isEmpty()) "" else
                sectionWrap(tPersonal, "academic", "<div style=\"display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:2px 16px;font-size:8.5px;color:#334155\">" +
                    extras.joinToString("") { (k, v) -> "<p style=\"margin:0\"><span style=\"font-weight:700;color:#64748b\">${esc(k)}: </span>${esc(v)}</p>" } + "</div>")
            paperWrap("48px 56px 50px", hdr + bodySectionsHtml("academic", hide = setOf("personal")) + extrasHtml)
        }
        "custom" -> {
            val bp = cv.optJSONObject("customTemplate") ?: JSONObject()
            val pal = bp.optJSONObject("palette") ?: JSONObject()
            // Strict #RRGGBB gate on all 10 palette colors: palette data may come from
            // AI output or imported JSON and is interpolated into style="..." (findings 1, 12).
            val primary = safeHex(pal.optString("primary"), "#0f172a")
            val cAccent = safeHex(pal.optString("accent"), "#059669")
            val headerBg = safeHex(pal.optString("headerBg"), "#0f172a")
            val headerText = safeHex(pal.optString("headerText"), "#f8fafc")
            val sidebarBg = safeHex(pal.optString("sidebarBg"), "#f8fafc")
            val sidebarText = safeHex(pal.optString("sidebarText"), "#0f172a")
            val pageBg = safeHex(pal.optString("pageBg"), "#ffffff")
            val surfaceBg = safeHex(pal.optString("surfaceBg"), "#f1f5f9")
            val ink = safeHex(pal.optString("ink"), "#0f172a")
            val muted = safeHex(pal.optString("muted"), "#475569")
            val layout = bp.optString("layout").ifBlank { "executive-band" }
            val headerStyle = bp.optString("headerStyle").ifBlank { "banner-dark" }
            val sectionStyle = bp.optString("sectionStyle").ifBlank { "left-stripe" }
            val skillStyle = bp.optString("skillStyle").ifBlank { "pills" }
            val density = bp.optString("density").ifBlank { "balanced" }
            val photoShape = bp.optString("photoShape").ifBlank { "rounded" }
            val compact = density == "compact"
            val airy = density == "airy"
            val padMain = if (compact) "30px 38px 36px" else if (airy) "48px 54px 52px" else "38px 46px 44px"
            val fontCss = when (bp.optString("fontFamily")) {
                "serif-editorial" -> "'Amiri',Georgia,'Times New Roman',serif"
                "tech-sans" -> "'IBM Plex Sans Arabic','Inter','Cairo',sans-serif"
                else -> "'Cairo','Segoe UI',Tahoma,sans-serif"
            }
            val secTitles = bp.optJSONObject("sectionTitles")
            val footerNote = bp.optString("footerNote").trim()
            val footerHtml = if (footerNote.isNotEmpty()) "<p style=\"margin:16px 0 0;padding:0 44px 16px;font-size:7.5px;opacity:.6;text-align:center;color:$muted\">${esc(footerNote)}</p>" else ""
            val sidebarKeys = bp.optJSONArray("sidebarSections")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet() }?.takeIf { it.isNotEmpty() }
                ?: setOf("personal", "skills", "langs", "certs")

            fun renderCustomHeader(insideSidebar: Boolean = false): String {
                val nFs = if (airy) "25px" else "21px"
                val content = "<h1 style=\"margin:0;font-weight:900;line-height:1.2;font-size:$nFs\">${esc(cv.optString("fullName").ifBlank { if (ar) "اسمك الثلاثي" else "Your full name" })}</h1>" +
                    (cv.optString("headline").trim().takeIf { it.isNotEmpty() }?.let { "<p style=\"margin:2px 0 0;font-size:11.5px;font-weight:700;opacity:.9\">${esc(it)}</p>" }.orEmpty()) +
                    (if (!insideSidebar) "<div style=\"margin-top:6px;opacity:.8\">${contactLineHtml("contact-inherit")}</div>" else "")
                return when (headerStyle) {
                    "banner-dark" -> "<header style=\"padding:20px 28px;background:$headerBg;color:$headerText;border-bottom:3px solid $cAccent;display:flex;align-items:center;justify-content:space-between;gap:16px\"><div style=\"min-width:0;flex:1\">$content</div>${photoHtml(photoShape, 78)}</header>"
                    "centered-editorial" -> "<header style=\"padding-bottom:14px;text-align:center;border-bottom:2px solid $cAccent;color:$primary\">${photoHtml(photoShape, 74).takeIf { it.isNotEmpty() }?.let { "<div style=\"margin-bottom:8px;display:flex;justify-content:center\">$it</div>" }.orEmpty()}$content</header>"
                    "left-accent-bar" -> "<header style=\"padding-inline-start:16px;padding-bottom:10px;border-bottom:1px solid #e2e8f0;border-inline-start:5px solid $cAccent;color:$primary;display:flex;align-items:flex-start;justify-content:space-between;gap:16px\"><div style=\"min-width:0;flex:1\">$content</div>${photoHtml(photoShape, 74)}</header>"
                    "card-boxed" -> "<header style=\"border-radius:8px;padding:16px;background:$surfaceBg;border:1px solid ${cAccent}55;color:$primary;display:flex;align-items:center;justify-content:space-between;gap:16px\"><div style=\"min-width:0;flex:1\">$content</div>${photoHtml(photoShape, 76)}</header>"
                    else -> "<header style=\"padding-bottom:12px;border-bottom:2px solid $primary;color:$primary;display:flex;align-items:flex-start;justify-content:space-between;gap:16px\"><div style=\"min-width:0;flex:1\">$content</div>${photoHtml(photoShape, 78)}</header>"
                }
            }

            when {
                layout == "sidebar-left" || layout == "sidebar-right" -> {
                    val hideId = headerStyle == "banner-dark"
                    val skills = skillItems().ifEmpty { detailedSkills().map { it.first } }
                    val langs = cv.optJSONArray("languages")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
                    val sidePersonal = personalRows().take(6)
                    val loc = listOf(cv.optString("city"), cv.optString("country")).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(if (ar) "، " else ", ")
                    val sb = StringBuilder("<aside style=\"width:224px;flex-shrink:0;align-self:stretch;padding:28px 20px;background:$sidebarBg;color:$sidebarText;display:flex;flex-direction:column;gap:14px;box-sizing:border-box\">")
                    if (!hideId) {
                        photoHtml(photoShape, 96).takeIf { it.isNotEmpty() }?.let { sb.append("<div style=\"display:flex;justify-content:center\">$it</div>") }
                        sb.append("<div><h1 style=\"margin:0;font-size:17px;font-weight:900;line-height:1.2\">${esc(cv.optString("fullName").ifBlank { if (ar) "اسمك الثلاثي" else "Your full name" })}</h1>")
                        cv.optString("headline").trim().takeIf { it.isNotEmpty() }?.let { sb.append("<p style=\"margin:4px 0 0;font-size:10px;font-weight:700\">${esc(it)}</p>") }
                        sb.append("</div>")
                    }
                    sb.append("<div style=\"font-size:8px;line-height:1.55;opacity:.78;overflow-wrap:anywhere\">")
                    cv.optString("phone").trim().takeIf { it.isNotEmpty() }?.let { sb.append("<p style=\"margin:0 0 2px\">${ltr(it)}</p>") }
                    cv.optString("email").trim().takeIf { it.isNotEmpty() }?.let { sb.append("<p style=\"margin:0 0 2px\">${ltr(it)}</p>") }
                    if (loc.isNotEmpty()) sb.append("<p style=\"margin:0 0 2px\">${esc(loc)}</p>")
                    cv.optString("linkedin").trim().takeIf { it.isNotEmpty() }?.let { sb.append("<p style=\"margin:0 0 2px\">${ltr(it)}</p>") }
                    cv.optString("portfolio").trim().takeIf { it.isNotEmpty() }?.let { sb.append("<p style=\"margin:0 0 2px\">${ltr(it)}</p>") }
                    cv.optString("github").trim().takeIf { it.isNotEmpty() }?.let { sb.append("<p style=\"margin:0 0 2px\">${ltr(it)}</p>") }
                    sb.append("</div>")
                    if ("personal" in sidebarKeys && cv.optBoolean("showPersonal") && sidePersonal.isNotEmpty()) {
                        sb.append("<div><p style=\"margin:0 0 6px;font-size:8px;font-weight:900;letter-spacing:0.14em;color:$cAccent\">${esc(secTitles?.optString("personal").orEmpty().ifBlank { tPersonal })}</p>")
                        sidePersonal.forEach { (k, v) -> sb.append("<p style=\"margin:0 0 3px;font-size:8px;opacity:.82\"><b>${esc(k)}:</b> ${esc(v)}</p>") }
                        sb.append("</div>")
                    }
                    if ("skills" in sidebarKeys && skills.isNotEmpty()) {
                        sb.append("<div><p style=\"margin:0 0 6px;font-size:8px;font-weight:900;letter-spacing:0.14em;color:$cAccent\">${esc(secTitles?.optString("skills").orEmpty().ifBlank { tSkills })}</p><div style=\"display:flex;flex-wrap:wrap;gap:4px\">")
                        skills.forEach { s -> sb.append("<span style=\"border-radius:4px;padding:2px 6px;font-size:7.8px;font-weight:700;background:${cAccent}22;color:$sidebarText;border:1px solid ${cAccent}44\">${esc(s)}</span>") }
                        sb.append("</div></div>")
                    }
                    if ("langs" in sidebarKeys && langs.isNotEmpty()) {
                        sb.append("<div><p style=\"margin:0 0 6px;font-size:8px;font-weight:900;letter-spacing:0.14em;color:$cAccent\">${esc(secTitles?.optString("langs").orEmpty().ifBlank { tLangs })}</p><p style=\"margin:0;font-size:8px;opacity:.82\">${langs.joinToString(" · ") { esc(it.optString("name")) }}</p></div>")
                    }
                    if ("certs" in sidebarKeys) {
                        val ch = certsHtml()
                        if (ch.isNotEmpty()) sb.append("<div><p style=\"margin:0 0 6px;font-size:8px;font-weight:900;letter-spacing:0.14em;color:$cAccent\">${esc(secTitles?.optString("certs").orEmpty().ifBlank { tCerts })}</p><div style=\"font-size:8px;opacity:.82\">$ch</div></div>")
                    }
                    sb.append("</aside>")
                    val mainCol = "<div style=\"min-width:0;flex:1;padding:24px 28px;box-sizing:border-box;direction:$dir\">${if (hideId) "" else "<div style=\"margin-bottom:12px\">${contactLineHtml("contact-muted")}</div>"}${bodySectionsHtml("custom", hide = sidebarKeys, sectionTitles = secTitles, customSectionStyle = sectionStyle, customSkillStyle = skillStyle, primary = primary, cAccent = cAccent, surfaceBg = surfaceBg, compact = compact)}</div>"
                    val flexDir = if (layout == "sidebar-right") "rtl" else "ltr"
                    paperWrap("0", "<div style=\"display:flex;flex-direction:column;min-height:1123px;background:$pageBg\">${if (hideId) renderCustomHeader(true) else ""}<div style=\"display:flex;flex:1;direction:$flexDir\"><div style=\"flex-shrink:0;direction:$dir\">$sb</div>$mainCol</div></div>", pageBg, fontCss)
                }
                headerStyle == "banner-dark" || layout == "executive-band" -> {
                    val hdrBlock = if (headerStyle == "banner-dark") renderCustomHeader() else "<div style=\"padding:32px 46px 0\">${renderCustomHeader()}</div>"
                    val bodyPad = if (headerStyle == "banner-dark") "18px 46px 40px" else "8px 46px 40px"
                    paperWrap("0", "<div style=\"display:flex;flex-direction:column;min-height:1123px;background:$pageBg;color:$ink\">$hdrBlock<div style=\"padding:$bodyPad;flex:1\">${bodySectionsHtml("custom", sectionTitles = secTitles, customSectionStyle = sectionStyle, customSkillStyle = skillStyle, primary = primary, cAccent = cAccent, surfaceBg = surfaceBg, compact = compact)}</div>$footerHtml</div>", pageBg, fontCss)
                }
                layout == "editorial-split" -> {
                    val left = bodySectionsHtml("custom", hide = setOf("skills", "langs", "certs", "personal"), sectionTitles = secTitles, customSectionStyle = sectionStyle, customSkillStyle = skillStyle, primary = primary, cAccent = cAccent, surfaceBg = surfaceBg, compact = compact)
                    val right = bodySectionsHtml("custom", only = setOf("skills", "langs", "certs", "personal", "courses"), sectionTitles = secTitles, customSectionStyle = sectionStyle, customSkillStyle = skillStyle, primary = primary, cAccent = cAccent, surfaceBg = surfaceBg, compact = true)
                    paperWrap(padMain, "<div style=\"color:$ink\">${renderCustomHeader()}<div style=\"margin-top:8px;display:grid;grid-template-columns:1.55fr 0.9fr;gap:24px;align-items:start\"><div style=\"min-width:0\">$left</div><div style=\"min-width:0;border-radius:8px;padding:12px;background:$surfaceBg\">$right</div></div>$footerHtml</div>", pageBg, fontCss)
                }
                else -> paperWrap(padMain, "<div style=\"color:$ink\">${renderCustomHeader()}${bodySectionsHtml("custom", sectionTitles = secTitles, customSectionStyle = sectionStyle, customSkillStyle = skillStyle, primary = primary, cAccent = cAccent, surfaceBg = surfaceBg, compact = compact)}$footerHtml</div>", pageBg, fontCss)
            }
        }
        else -> {
            // "naje" ATS single-column default
            val hdr = "<header style=\"border-bottom:2px solid #000;padding-bottom:10px\">${nameLineHtml("n-naje")}${headlineHtml("hl-naje")}<div style=\"margin-top:6px\">${contactLineHtml("contact-naje")}</div></header>"
            paperWrap("44px 52px 48px", hdr + bodySectionsHtml("naje"))
        }
    }

    return """<!DOCTYPE html><html lang="${if (ar) "ar" else "en"}" dir="$dir"><head><meta charset="utf-8"/><title>${esc(cv.optString("fullName").ifBlank { "CV By Naje" })}</title><style>
@font-face{font-family:'Cairo';src:url('file:///android_res/font/cairo.ttf') format('truetype');font-weight:400 900;}
*{box-sizing:border-box}
html,body{margin:0;padding:0;background:#ffffff;color:#0f172a;-webkit-print-color-adjust:exact;print-color-adjust:exact}
h1,h2,h3,p{margin:0}
.n-naje{font-size:20px;font-weight:900;line-height:1.2;letter-spacing:-0.01em;color:#000}
.hl-naje{margin-top:2px;font-size:11px;font-weight:600;color:#1e293b}
.n-gulf{font-size:22px;font-weight:900;line-height:1.2;color:#1a140c}
.hl-gulf{margin-top:2px;font-size:12px;font-weight:700;color:var(--cv-accent-ink,#8a6a28)}
.n-jadarat{font-size:18px;font-weight:900;line-height:1.2;color:#0f172a}
.hl-jadarat{margin-top:2px;font-size:11px;font-weight:600;color:#334155}
.n-gold{font-size:28px;font-weight:900;line-height:1.15;letter-spacing:-0.01em;color:#1a140c}
.hl-gold{margin-top:8px;font-size:12px;font-weight:700;letter-spacing:0.08em;color:var(--cv-accent-ink,#8a6a28)}
.n-acad{font-size:22px;font-weight:900;line-height:1.2;color:#0f172a}
.hl-acad{margin-top:4px;font-size:11px;font-weight:500;color:#475569}
.contact-line{font-size:8.5px;line-height:1.4;color:#475569}
.contact-naje{font-size:8.5px;line-height:1.4;color:#334155}
.contact-gold{font-size:8.5px;line-height:1.6;color:#64748b}
.contact-muted{font-size:8px;line-height:1.4;color:#64748b}
.contact-inherit{font-size:8.5px;line-height:1.4;color:inherit}
</style></head><body>$sheetHtml</body></html>"""
}

/** G8-053: Exact live A4 scaling with transform: scale(effectiveScale), transform-origin: top left, direction rtl/ltr per cv.lang. */
internal fun wrapCvHtmlForA4Viewer(rawHtml: String, scale: Float, rtl: Boolean): String {
    val dir = if (rtl) "rtl" else "ltr"
    val scaleCss = String.format(Locale.US, "%.4f", scale)
    val scaledW = (CV_A4_W * scale).roundToInt()
    val scaledH = (CV_A4_H * scale).roundToInt()
    // No overflow/height locks: longer CVs lay out past one page and stay reachable via
    // inner scroll instead of being clipped with a false single-page label.
    val injectedStyle = """
        <style>
          html, body {
            margin: 0 !important;
            padding: 0 !important;
            background: #ffffff !important;
            width: ${scaledW}px !important;
            min-height: ${scaledH}px !important;
            direction: ltr !important;
          }
          #naje-cv-preview, #naje-cv-sheet, body > article {
            position: absolute !important;
            top: 0 !important;
            left: 0 !important;
            width: 794px !important;
            min-height: 1123px !important;
            transform: scale($scaleCss) !important;
            transform-origin: top left !important;
            direction: $dir !important;
          }
        </style>
    """.trimIndent()
    return if (rawHtml.contains("</head>", ignoreCase = true)) {
        rawHtml.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$injectedStyle</head>")
    } else {
        "$injectedStyle$rawHtml"
    }
}

@Composable
private fun RealPdfViewerPane(
    cv: JSONObject,
    isGeneratingPdf: Boolean,
    isDesigning: Boolean,
    isExportingDocx: Boolean,
    onSelectTemplate: (String) -> Unit,
    onInventDesign: () -> Unit,
    onDownloadPdf: () -> Unit,
    onDownloadDocx: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val stageBg = if (dark) Color(0xFF181A20) else Color.White
    val toolbarBg = if (dark) Color(0xFF111318) else Color.White
    val borderCol = if (dark) Color(0x1AFFFFFF) else Color(0xFFE4E4E7)
    val emerald = if (dark) Color(0xFF34D399) else Color(0xFF059669)
    val emeraldText = if (dark) Color(0xFF6EE7B7) else Color(0xFF047857)

    var zoomFactor by remember { mutableFloatStateOf(1f) }
    var templateMenuOpen by remember { mutableStateOf(false) }

    // Snapshot the (potentially large incl. base64 photo) CV exactly when the instance changes,
    // not on every recomposition (zoom frames included).
    val cvKey = remember(cv) { cv.toString() }
    val pdfFileName = remember(cvKey) {
        val base = runCatching { CvJs.str(ctx, "fileBase", cv) }.getOrNull()?.takeIf { it.isNotBlank() } ?: "CV"
        "$base.pdf"
    }
    val rawPage = remember(cvKey) {
        val built = runCatching { buildCvPreviewHtml(ctx, cv, "naje-cv-preview") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: runCatching { CvJs.str(ctx, "cvToHtml", cv) }.getOrNull()?.takeIf { it.isNotBlank() }
        (built ?: CV_SHEET_FALLBACK) to true
    }
    val hasCustomTemplate = cv.optJSONObject("customTemplate") != null
    val customTemplateName = cv.optJSONObject("customTemplate")?.optString("name")?.trim().orEmpty()
    val currentTemplateId = cv.optString("template", "gulf").ifBlank { "gulf" }
    val currentTemplateText = if (currentTemplateId == "custom" && customTemplateName.isNotBlank()) {
        "✦ $customTemplateName"
    } else {
        templateDisplayLabel(cv)
    }

    Column(Modifier.fillMaxSize().background(stageBg)) {
        // G8-018, G8-019, G8-021, G8-022: Top PDF Reader Toolbar (h-12)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(toolbarBg),
        ) {
            val wideToolbar = maxWidth >= 560.dp
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Emerald FileText icon box (#059669, rgba(5,150,105,0.35) border)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0x59059669), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuFileText, null, Modifier.size(14.dp), tint = Color(0xFF059669))
                }

                // Mono filename on wider viewports
                if (wideToolbar) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = pdfFileName,
                            color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 136.dp),
                        )
                    }
                }

                // Template Selector dropdown (<select> equivalent)
                Box {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .widthIn(max = 152.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (dark) Color(0xE627272A) else Color.White)
                            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                            .clickable { templateMenuOpen = true }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = currentTemplateText,
                            color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(LuChevronDown, null, Modifier.size(12.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A))
                    }
                    DropdownMenu(
                        expanded = templateMenuOpen,
                        onDismissRequest = { templateMenuOpen = false },
                        containerColor = if (dark) Color(0xFF161923) else Color.White,
                    ) {
                        if (hasCustomTemplate && customTemplateName.isNotBlank()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "✦ $customTemplateName",
                                        color = emerald,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                onClick = {
                                    templateMenuOpen = false
                                    onSelectTemplate("custom")
                                },
                            )
                        }
                        CV_TEMPLATE_IDS.forEach { tplId ->
                            // The named ✦ entry above already covers "custom" when a design exists: skip the duplicate.
                            if (tplId == "custom" && hasCustomTemplate && customTemplateName.isNotBlank()) return@forEach
                            val lbl = templateDisplayLabel(JSONObject().put("template", tplId))
                            val active = currentTemplateId == tplId
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        lbl,
                                        color = if (active) emerald else (if (dark) Color.White else Color(0xFF18181B)),
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                onClick = {
                                    templateMenuOpen = false
                                    onSelectTemplate(tplId)
                                },
                            )
                        }
                    }
                }

                // G8-021: Sparkles "تصميم ذكي" emerald button
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .alpha(if (isDesigning) 0.5f else 1f)
                        .pressScale(.96f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x1A10B981))
                        .border(1.dp, Color(0x5910B981), RoundedCornerShape(8.dp))
                        .clickable(enabled = !isDesigning, onClick = onInventDesign)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(LuSparkles, null, Modifier.size(12.dp), tint = emeraldText)
                    Text(
                        text = if (Lang.en) "Smart Design" else "تصميم ذكي",
                        color = emeraldText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }

                // G8-022: Zoom controls cluster (ZoomOut / % mono / ZoomIn / optional Maximize2 reset)
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (dark) Color(0xE618181B) else Color(0xFFFAFAFA))
                        .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { zoomFactor = (zoomFactor - 0.15f).coerceAtLeast(0.6f) }
                            .semantics { contentDescription = if (Lang.en) "Zoom out" else "تصغير" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuZoomOutCv, null, Modifier.size(13.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
                    }
                    Text(
                        text = "${(zoomFactor * 100f).roundToInt()}%",
                        color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(horizontal = 3.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { zoomFactor = (zoomFactor + 0.15f).coerceAtMost(1.6f) }
                            .semantics { contentDescription = if (Lang.en) "Zoom in" else "تكبير" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuZoomInCv, null, Modifier.size(13.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
                    }
                    if (abs(zoomFactor - 1f) > 0.01f) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { zoomFactor = 1f }
                                .semantics { contentDescription = if (Lang.en) "Fit to page" else "ملائمة الصفحة" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuMaximize2Cv, null, Modifier.size(12.dp), tint = emerald)
                        }
                    }
                }

                // G8-019, G8-051: Word button (with spinner) + Emerald PDF button with spinner
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .alpha(if (isExportingDocx) 0.5f else 1f)
                        .pressScale(.95f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (dark) Color(0xCC27272A) else Color.White)
                        .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                        .clickable(enabled = !isExportingDocx, onClick = onDownloadDocx)
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isExportingDocx) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                            strokeWidth = 1.6.dp,
                        )
                    }
                    Text(
                        "Word",
                        color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .alpha(if (isGeneratingPdf) 0.6f else 1f)
                        .pressScale(.95f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF059669))
                        .clickable(enabled = !isGeneratingPdf, onClick = onDownloadPdf)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (isGeneratingPdf) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            color = Color.White,
                            strokeWidth = 1.8.dp,
                        )
                    } else {
                        Icon(LuDownload, null, Modifier.size(13.dp), tint = Color.White)
                    }
                    Text(
                        text = if (isGeneratingPdf) (if (Lang.en) "Working…" else "جاري…")
                        else (if (Lang.en) "Download PDF" else "تحميل PDF"),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = borderCol)

        // G8-050: Real A4 PDF Document Stage with responsive ResizeObserver-equivalent BoxWithConstraints + 2-finger pinch zoom
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(stageBg)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        do {
                            // Initial pass: the inner WebView consumes touches first, so a default-pass
                            // observer never sees the two-finger pinch over the sheet itself.
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
                                val zoomChange = event.calculateZoom()
                                if (abs(zoomChange - 1f) > 0.005f) {
                                    zoomFactor = (zoomFactor * zoomChange).coerceIn(0.6f, 1.6f)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val paddingDp = if (maxWidth < 640.dp) 16f else 32f
            val availW = maxOf(220f, maxWidth.value - paddingDp)
            val baseScale = (availW / CV_A4_W).coerceIn(0.22f, 0.95f)
            val effectiveScale = (baseScale * zoomFactor).coerceIn(0.22f, 1.35f)
            // Layout room grows with zoom for scrolling; the painted sheet scales via graphicsLayer
            // so pinch zoom never reloads the WebView.
            val baseW = (CV_A4_W * baseScale).dp
            val baseH = (CV_A4_H * baseScale).dp
            val scaledW = (CV_A4_W * effectiveScale).dp
            val scaledH = (CV_A4_H * effectiveScale).dp
            val isRtlDoc = cv.optString("lang", "ar") != "en"
            // Loaded once per CV content (and direction/base width) — zoom is paint-only.
            val scaledHtml = remember(rawPage.first, baseScale, isRtlDoc) {
                wrapCvHtmlForA4Viewer(rawPage.first, baseScale, isRtlDoc)
            }
            val scaledHash = remember(scaledHtml, rawPage.second) { "${scaledHtml.hashCode()}_${rawPage.second}" }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isGeneratingPdf) {
                    Row(
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(if (dark) Color(0xF218181B) else Color.White)
                            .border(1.dp, Color(0x6610B981), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(13.dp), color = emerald, strokeWidth = 1.8.dp)
                        Text(
                            text = if (Lang.en) "Rendering print-ready A4 PDF…" else "جاري تصيير ملف الـ PDF بدقة طباعة A4…",
                            color = emeraldText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Horizontally scrollable stage when zoomed wider than viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val sheetShape = RoundedCornerShape(2.dp)
                    Box(
                        modifier = Modifier.size(width = scaledW, height = scaledH),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = baseW, height = baseH)
                                .graphicsLayer {
                                    scaleX = zoomFactor
                                    scaleY = zoomFactor
                                    transformOrigin = TransformOrigin.Center
                                }
                                .shadow(
                                    elevation = if (dark) 18.dp else 14.dp,
                                    shape = sheetShape,
                                    ambientColor = if (dark) Color(0xA6000000) else Color(0x1F000000),
                                    spotColor = if (dark) Color(0xA6000000) else Color(0x1F000000),
                                )
                                .clip(sheetShape)
                                .background(Color.White)
                                .border(1.dp, if (dark) Color(0x26FFFFFF) else Color(0xFFE4E4E7), sheetShape),
                        ) {
                            AndroidView(
                                factory = { c ->
                                    android.webkit.WebView(c).apply {
                                        settings.javaScriptEnabled = false
                                        settings.allowFileAccess = true
                                        settings.allowContentAccess = false
                                        settings.blockNetworkLoads = true
                                        settings.builtInZoomControls = false
                                        settings.displayZoomControls = false
                                        settings.loadWithOverviewMode = false
                                        settings.useWideViewPort = false
                                        isVerticalScrollBarEnabled = false
                                        isHorizontalScrollBarEnabled = false
                                        setBackgroundColor(android.graphics.Color.WHITE)
                                    }
                                },
                                update = { wv ->
                                    if (wv.tag != scaledHash) {
                                        wv.tag = scaledHash
                                        wv.loadDataWithBaseURL(
                                            if (rawPage.second) "file:///android_res/" else null,
                                            scaledHtml,
                                            "text/html",
                                            "utf-8",
                                            null,
                                        )
                                    }
                                },
                                onRelease = { it.destroy() },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                // G8-023: Bottom Floating Page Bar ("صفحة 1 من 1 · A4 PDF · تعديل الحقول (+)")
                Row(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(top = 12.dp, bottom = 8.dp)
                        .shadow(2.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (dark) Color(0xE6111318) else Color(0xE6FFFFFF))
                        .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "A4 PDF",
                        color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                        fontSize = 11.sp,
                    )
                    Text(
                        text = "·",
                        color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                        fontSize = 11.sp,
                    )
                    Text(
                        text = if (Lang.en) "Edit fields (+)" else "تعديل الحقول (+)",
                        color = emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onOpenDetails),
                    )
                }
            }
        }
    }
}

/** Legacy simple WebView wrapper kept for compatibility. */
@Composable private fun CvPdfView(cv: JSONObject) {
    val ctx = LocalContext.current
    val page = remember(cv) {
        val built = runCatching { CvJs.str(ctx, "cvToHtml", cv) }.getOrNull()?.takeIf { it.isNotBlank() }
        (built ?: CV_SHEET_FALLBACK) to (built != null)
    }
    AndroidView(factory = { c ->
        android.webkit.WebView(c).apply {
            settings.javaScriptEnabled = false
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.blockNetworkLoads = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            setBackgroundColor(android.graphics.Color.WHITE)
        }
    }, update = { it.loadDataWithBaseURL(if (page.second) "file:///android_res/" else null, page.first, "text/html", "utf-8", null) }, onRelease = { it.destroy() }, modifier = Modifier.fillMaxSize())
}

/* ---------------- G8-053: A4 paper (exact A4_W/A4_H dimensions, shadows, paper styles) ---------------- */
@Composable private fun CvPaper(cv: JSONObject) {
    val ctx = LocalContext.current
    val dark = IsDark
    val ar = cv.optString("lang", "ar") != "en"
    val paper = Color.White
    val ink = Color(0xFF0F172A)
    val sub = Color(0xFF475569)
    val sheetShape = RoundedCornerShape(2.dp)
    Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF181A20) else Color.White).verticalScroll(rememberScrollState()).padding(16.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(CV_A4_W / CV_A4_H, matchHeightConstraintsFirst = false)
                    .shadow(
                        elevation = if (dark) 18.dp else 14.dp,
                        shape = sheetShape,
                        ambientColor = if (dark) Color(0xA6000000) else Color(0x1F000000),
                        spotColor = if (dark) Color(0xA6000000) else Color(0x1F000000),
                    )
                    .clip(sheetShape)
                    .background(paper)
                    .border(1.dp, if (dark) Color(0x26FFFFFF) else Color(0xFFE4E4E7), sheetShape)
                    .padding(22.dp),
            ) {
                val ph = remember(cv.optString("photo")) { cv.optString("photo").takeIf { it.startsWith("data:") && !cv.optBoolean("atsMode") }?.let { Headshot.decode(it)?.asImageBitmap() } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ph != null) androidx.compose.foundation.Image(ph, null, Modifier.padding(end = 12.dp).size(44.dp, 55.dp).clip(RoundedCornerShape(4.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    Column { Text(cv.optString("fullName"), color = ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text(cv.optString("headline"), color = ink, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)) } }
                Text(listOf("email", "phone", "city", "linkedin").map { cv.optString(it) }.filter { it.isNotBlank() }.joinToString("  ·  "), color = sub, fontSize = 8.sp, modifier = Modifier.padding(top = 4.dp))
                fun h(t: String) = @Composable { Text(t.uppercase(), color = ink, fontSize = 8.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 3.dp)); HorizontalDivider(color = Color(0xFFCCCCCC), thickness = .5.dp) }
                if (cv.optString("summary").isNotBlank()) { h(if (ar) "الملخص" else "Summary")(); Text(cv.optString("summary"), color = ink, fontSize = 8.5.sp, lineHeight = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
                val ex = cv.optJSONArray("experiences")?.objs().orEmpty().filter { it.optString("title").isNotBlank() || it.optString("company").isNotBlank() }
                if (ex.isNotEmpty()) { h(if (ar) "الخبرات" else "Experience")()
                    ex.forEach { e -> Row(Modifier.padding(top = 5.dp)) { Text("${e.optString("title")} — ${e.optString("company")}", color = ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(runCatching { CvJs.str(ctx, "rangeLabel", e.optString("start"), e.optString("end"), e.optBoolean("current"), cv.optString("lang")) }.getOrDefault(""), color = sub, fontSize = 8.sp) }
                        CvJs.arr(ctx, "bulletsOf", e.optString("bullets")).let { a -> (0 until a.length()).forEach { i -> Text("•  " + a.getString(i), color = ink, fontSize = 8.sp, lineHeight = 11.sp) } } } }
                val ed = cv.optJSONArray("education")?.objs().orEmpty().filter { it.optString("school").isNotBlank() }
                if (ed.isNotEmpty()) { h(if (ar) "التعليم" else "Education")(); ed.forEach { e -> Text("${e.optString("field")} — ${e.optString("school")}  ${e.optString("year")}", color = ink, fontSize = 8.5.sp, modifier = Modifier.padding(top = 4.dp)) } }
                if (cv.optString("skills").isNotBlank()) { h(if (ar) "المهارات" else "Skills")(); Text(cv.optString("skills"), color = ink, fontSize = 8.5.sp, modifier = Modifier.padding(top = 4.dp)) }
                val lg = cv.optJSONArray("languages")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
                if (lg.isNotEmpty()) { h(if (ar) "اللغات" else "Languages")(); Text(lg.joinToString("  ·  ") { it.optString("name") + " " + it.optString("level").uppercase() }, color = ink, fontSize = 8.5.sp, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
    }
}

/** G8-024: Off-screen 1:1 full-resolution A4 sheet (#naje-cv-sheet) for high-DPI PDF compilation. See [wrapCvHtmlForOffscreenSheet]. */

@Composable
private fun OffscreenCvSheet(
    cv: JSONObject,
    onSheetReady: (android.webkit.WebView?, String) -> Unit,
) {
    val ctx = LocalContext.current
    val cvKey = remember(cv) { cv.toString() }
    val isRtlDoc = cv.optString("lang", "ar") != "en"
    val fullHtml = remember(cvKey, isRtlDoc) {
        val built = runCatching { buildCvPreviewHtml(ctx, cv, "naje-cv-sheet") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: runCatching { CvJs.str(ctx, "cvToHtml", cv) }.getOrNull()?.takeIf { it.isNotBlank() }
        built?.let { wrapCvHtmlForOffscreenSheet(it, isRtlDoc) }
    }
    var holder by remember { mutableStateOf<android.webkit.WebView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            onSheetReady(null, "")
            runCatching { holder?.destroy() }
            holder = null
        }
    }
    Box(
        modifier = Modifier
            .alpha(0f)
            .layout { measurable, _ ->
                // 794 CSS px is exact A4 width; height is unbounded so multi-page CVs print in full.
                val placeable = measurable.measure(
                    Constraints(maxWidth = CV_A4_W.toInt(), maxHeight = Constraints.Infinity),
                )
                layout(0, 0) { placeable.place(-2400, 0) }
            },
    ) {
        AndroidView(
            factory = { c ->
                android.webkit.WebView(c).apply {
                    contentDescription = "naje-cv-sheet"
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = true
                    settings.allowContentAccess = false
                    settings.blockNetworkLoads = true
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    settings.loadWithOverviewMode = false
                    settings.useWideViewPort = false
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    isClickable = false
                    isFocusable = false
                    setBackgroundColor(android.graphics.Color.WHITE)
                    holder = this
                }
            },
            update = { wv ->
                val html = fullHtml ?: return@AndroidView
                if (wv.tag != cvKey) {
                    wv.tag = cvKey
                    wv.webViewClient = object : android.webkit.WebViewClient() {
                        override fun onPageFinished(view: android.webkit.WebView, url: String?) {
                            onSheetReady(view, cvKey)
                        }
                        override fun onRenderProcessGone(view: android.webkit.WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                            onSheetReady(null, "")
                            return true
                        }
                    }
                    wv.loadDataWithBaseURL("file:///android_res/", html, "text/html", "utf-8", null)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Fallback print WebViews must outlive this call (their `onPageFinished` fires later), so they
 * are strongly retained here — at most one at a time — instead of a GC-collectible local.
 */
private val pendingPrintWebViews = Collections.synchronizedSet(mutableSetOf<android.webkit.WebView>())

private fun exportPdfWithResult(
    ctx: Context,
    cv: JSONObject,
    preRenderedSheet: android.webkit.WebView? = null,
    preRenderedKey: String = "",
): Boolean {
    val name = runCatching { CvJs.str(ctx, "fileBase", cv) }.getOrDefault("CV")
    val pm = ctx.getSystemService(Context.PRINT_SERVICE) as? android.print.PrintManager ?: return false
    val attrs = android.print.PrintAttributes.Builder()
        .setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4)
        .build()

    // G8-024: Reuse the live off-screen 1:1 #naje-cv-sheet when already flushed for this CV snapshot
    if (preRenderedSheet != null && preRenderedKey.isNotEmpty() && preRenderedKey == cv.toString()) {
        val printed = runCatching {
            pm.print(name, preRenderedSheet.createPrintDocumentAdapter(name), attrs)
            true
        }.getOrDefault(false)
        if (printed) return true
    }

    val html = runCatching { buildCvPreviewHtml(ctx, cv, "naje-cv-sheet") }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: runCatching { CvJs.str(ctx, "cvToHtml", cv) }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: return false
    // Bound the retained set to one: drop any previous fallback sheet before retaining the new one.
    // Application context avoids leaking the calling Activity through the retained WebView.
    synchronized(pendingPrintWebViews) {
        pendingPrintWebViews.toList().forEach { runCatching { it.destroy() } }
        pendingPrintWebViews.clear()
    }
    val appCtx = ctx.applicationContext ?: ctx
    fun fail() {
        runCatching {
            android.widget.Toast.makeText(
                appCtx,
                if (Lang.en) "Could not prepare PDF, please try again" else "ما قدرنا نجهّز ملف الـ PDF، جرّب مرة تانية",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val wv = android.webkit.WebView(appCtx).apply {
        settings.javaScriptEnabled = false
        settings.allowFileAccess = true
        settings.allowContentAccess = false
        settings.blockNetworkLoads = true
    }
    pendingPrintWebViews.add(wv)
    wv.webViewClient = object : android.webkit.WebViewClient() {
        override fun onPageFinished(v: android.webkit.WebView, url: String?) {
            val printed = runCatching {
                pm.print(name, v.createPrintDocumentAdapter(name), attrs)
                true
            }.getOrDefault(false)
            if (printed) {
                // The print adapter still reads from the WebView: release it after a grace period.
                runCatching {
                    v.postDelayed({
                        pendingPrintWebViews.remove(v)
                        runCatching { v.destroy() }
                    }, 120_000L)
                }
            } else {
                pendingPrintWebViews.remove(v)
                runCatching { v.destroy() }
                fail()
            }
        }
        override fun onRenderProcessGone(view: android.webkit.WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
            pendingPrintWebViews.remove(view)
            view.destroy()
            fail()
            return true
        }
    }
    val started = runCatching {
        wv.loadDataWithBaseURL("file:///android_res/", html, "text/html", "utf-8", null)
        true
    }.getOrDefault(false)
    if (!started) {
        pendingPrintWebViews.remove(wv)
        runCatching { wv.destroy() }
        return false
    }
    return true
}

/** PDF via the web's own cvToHtml(), printed by the system (Save as PDF). */
fun exportPdf(ctx: Context, cv: JSONObject) {
    exportPdfWithResult(ctx, cv)
}

/** Testable DOCX filename guard: strip path separators/control chars and keep the file inside docsDir. */
internal fun sanitizeExportFileBase(raw: String?): String {
    val base = raw?.trim().orEmpty().ifBlank { "CV" }
    return base
        .replace(Regex("[/\\\\:*?\"<>|\\x00-\\x1F]"), "_")
        .replace("..", "_")
        .take(80)
        .trim()
        .ifBlank { "CV" }
}

/** G8-051: 1:1 port of exportCvDocx() WordprocessingML from src/lib/cvExport.ts (including certificates, projects, achievements, publications, customSections). */
internal fun buildCvDocxXml(ctx: Context, cv: JSONObject): String {
    val ar = cv.optString("lang", "ar") != "en"
    val bidi = if (ar) "1" else "0"
    val jc = if (ar) "right" else "left"
    val paras = StringBuilder()
    // Strip XML 1.0-illegal control chars (common when pasting from PDF/Word) before escaping.
    val xmlInvalid = Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]")
    fun xmlEsc(s: String): String = xmlInvalid.replace(s, "")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    fun p(text: String, bold: Boolean = false, size: Int = 22) {
        if (text.isEmpty()) return
        paras.append("<w:p><w:pPr><w:bidi w:val=\"$bidi\"/><w:jc w:val=\"$jc\"/></w:pPr><w:r><w:rPr><w:sz w:val=\"$size\"/><w:szCs w:val=\"$size\"/>")
        if (bold) paras.append("<w:b/><w:bCs/>")
        paras.append("<w:rtl w:val=\"$bidi\"/></w:rPr><w:t xml:space=\"preserve\">")
        // Keep explicit line breaks instead of merging them into one Word line.
        paras.append(xmlEsc(text).replace("\r\n", "\n").replace("\r", "\n").replace("\n", "</w:t><w:br/><w:t xml:space=\"preserve\">"))
        paras.append("</w:t></w:r></w:p>")
    }
    fun degreeLabel(level: String): String = when (level) {
        "high_school" -> if (ar) "ثانوية عامة" else "High School"
        "diploma" -> if (ar) "دبلوم" else "Diploma"
        "bachelor" -> if (ar) "بكالوريوس" else "Bachelor's"
        "master" -> if (ar) "ماجستير" else "Master's"
        "phd" -> if (ar) "دكتوراه" else "PhD"
        "board" -> if (ar) "زمالة / بورد" else "Board / Fellowship"
        else -> ""
    }
    fun accreditLabel(acc: String): String = when (acc) {
        "yes" -> if (ar) "معتمدة" else "Accredited"
        "no" -> if (ar) "غير معتمدة" else "Not accredited"
        "internal" -> if (ar) "داخلية" else "Internal"
        else -> ""
    }

    fun langLbl(lvl: String): String = when (lvl) {
        "native" -> if (ar) "لغة أم" else "Native"
        "c2" -> if (ar) "إتقان C2" else "C2 Mastery"
        "c1", "fluent" -> if (ar) "طلاقة" else "Fluent"
        "b2", "upper" -> if (ar) "متقدم" else "Upper"
        "b1", "intermediate" -> if (ar) "متوسط" else "Intermediate"
        "a2", "basic" -> if (ar) "مبتدئ" else "Basic"
        else -> lvl
    }

    fun personalRows(): List<Pair<String, String>> {
        val rows = ArrayList<Pair<String, String>>()
        fun add(k: String, v: String) { if (v.isNotBlank()) rows.add(k to v.trim()) }
        add(if (ar) "الجنسية" else "Nationality", cv.optString("nationality"))
        add(if (ar) "الإقامة" else "Visa", cv.optString("visa"))
        add(if (ar) "الإشعار" else "Notice", cv.optString("notice"))
        add(if (ar) "الميلاد" else "DOB", cv.optString("dob"))
        add(if (ar) "العمر" else "Age", cv.optString("age"))
        cv.optString("gender").takeIf { it.isNotBlank() }?.let { g ->
            add(if (ar) "الجنس" else "Gender", if (g == "male") (if (ar) "ذكر" else "Male") else (if (ar) "أنثى" else "Female"))
        }
        cv.optString("marital").takeIf { it.isNotBlank() }?.let { m ->
            add(if (ar) "الحالة" else "Status", if (m == "married") (if (ar) "متزوج" else "Married") else (if (ar) "أعزب" else "Single"))
        }
        add(if (ar) "الرخصة" else "Licence", cv.optString("license"))
        add(if (ar) "التوفر" else "Availability", cv.optString("availability"))
        return rows
    }

    p(cv.optString("fullName").ifBlank { "CV" }, bold = true, size = 36)
    cv.optString("headline").trim().takeIf { it.isNotEmpty() }?.let { p(it, bold = true, size = 24) }
    val loc = listOf(cv.optString("city").trim(), cv.optString("country").trim()).filter { it.isNotEmpty() }
        .joinToString(if (ar) "، " else ", ")
    val contact = (listOfNotNull(
        loc.ifBlank { null },
        cv.optString("phone").trim().ifBlank { null },
        cv.optString("email").trim().ifBlank { null },
        cv.optString("linkedin").trim().ifBlank { null },
    ) + dedupeContactLinks(cv.optString("portfolio"), cv.optString("github"))).joinToString("  |  ")
    if (contact.isNotEmpty()) p(contact)
    if (cv.optBoolean("showPersonal")) {
        val rows = personalRows()
        if (rows.isNotEmpty()) {
            p(if (ar) "بيانات شخصية" else "Personal", bold = true, size = 24)
            rows.forEach { (k, v) -> p("$k: $v") }
        }
    }

    cv.optString("summary").trim().takeIf { it.isNotEmpty() }?.let {
        p(if (ar) "الملخص المهني" else "Professional Summary", bold = true, size = 24)
        p(it)
    }
    cv.optString("shortBio").trim().takeIf { it.isNotEmpty() }?.let {
        p(if (ar) "نبذة قصيرة" else "Short bio", bold = true, size = 24)
        p(it)
    }

    val realExp = cv.optJSONArray("experiences")?.objs().orEmpty().filter {
        it.optString("title").isNotBlank() || it.optString("company").isNotBlank()
    }
    if (realExp.isNotEmpty()) {
        p(if (ar) "الخبرات العملية" else "Work Experience", bold = true, size = 24)
        realExp.forEach { e ->
            val range = runCatching {
                CvJs.str(ctx, "rangeLabel", e.optString("start"), e.optString("end"), e.optBoolean("current"), if (ar) "ar" else "en")
            }.getOrElse {
                val endPart = if (e.optBoolean("current")) {
                    if (ar) "الآن" else "Present"
                } else e.optString("end")
                listOf(e.optString("start"), endPart).filter { it.isNotBlank() }.joinToString(" – ")
            }
            val head = listOf(e.optString("title").trim(), e.optString("company").trim())
                .filter { it.isNotEmpty() }.joinToString(" — ")
            val headRange = listOf(head.ifBlank { null }, range.ifBlank { null })
                .filterNotNull().joinToString("  ")
            p(headRange, bold = true)
            val bullets = runCatching {
                val arr = CvJs.arr(ctx, "bulletsOf", e.optString("bullets"))
                (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotEmpty() }
            }.getOrElse {
                e.optString("bullets").lines().map { it.trim().trimStart('•', '-', '*').trim() }.filter { it.isNotEmpty() }
            }
            bullets.forEach { b -> p("• $b") }
        }
    }

    val edu = cv.optJSONArray("education")?.objs().orEmpty().filter {
        it.optString("school").isNotBlank() || it.optString("field").isNotBlank()
    }
    if (edu.isNotEmpty()) {
        p(if (ar) "التعليم" else "Education", bold = true, size = 24)
        edu.forEach { e ->
            val deg = degreeLabel(e.optString("degreeLevel"))
            val field = e.optString("field").trim()
            val school = e.optString("school").trim()
            val gpa = e.optString("gpa").trim()
            val showGpa = gpa.isNotEmpty() && e.optBoolean("showGpa", true)
            val gpaScale = e.optString("gpaScale").ifBlank { "4" }
            val year = e.optString("year").trim()
            val head = listOf(deg, field).filter { it.isNotEmpty() }.joinToString(" ")
            val headSchool = if (head.isNotEmpty() && school.isNotEmpty()) "$head — $school"
                else head.ifEmpty { school }
            val tail = buildString {
                append(headSchool)
                if (showGpa) {
                    if (isNotEmpty()) append(" · ")
                    append("${if (ar) "المعدل" else "GPA"} $gpa/$gpaScale")
                }
                if (year.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(year)
                }
            }
            if (tail.isNotBlank()) p(tail)
        }
    }

    val skillNames = cv.optString("skills").split(Regex("[,،\n]")).map { it.trim() }.filter { it.isNotEmpty() }
        .ifEmpty {
            cv.optJSONArray("skillsList")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    a.optJSONObject(i)?.optString("name")?.trim()?.takeIf { it.isNotEmpty() }
                }
            }.orEmpty()
        }
    if (skillNames.isNotEmpty()) {
        p(if (ar) "المهارات" else "Skills", bold = true, size = 24)
        p(skillNames.joinToString("  ·  "))
    }

    val courses = cv.optJSONArray("courses")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
    if (courses.isNotEmpty()) {
        p(if (ar) "الدورات التدريبية" else "Training", bold = true, size = 24)
        courses.forEach { c ->
            val acc = accreditLabel(c.optString("accredited"))
            val hours = c.optString("hours").trim().takeIf { it.isNotEmpty() }?.let { "$it ${if (ar) "ساعة" else "hrs"}" }.orEmpty()
            val meta = listOf(c.optString("year").trim(), acc, hours).filter { it.isNotEmpty() }.joinToString(" · ")
            val head = listOf(c.optString("name").trim(), c.optString("issuer").trim())
                .filter { it.isNotEmpty() }.joinToString(" — ")
            val headMeta = listOf(head.ifBlank { null }, meta.ifBlank { null })
                .filterNotNull().joinToString(" ")
            p(headMeta, bold = true)
            c.optString("gained").trim().takeIf { it.isNotEmpty() }?.let { p(it) }
        }
    }

    val certs = cv.optJSONArray("certificates")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
    if (certs.isNotEmpty()) {
        p(if (ar) "الشهادات المهنية" else "Certifications", bold = true, size = 24)
        certs.forEach { c ->
            val tail = listOf(
                c.optString("issuer").trim().ifBlank { null },
                c.optString("year").trim().ifBlank { null },
                c.optString("idNumber").trim().takeIf { it.isNotEmpty() }?.let { "ID $it" },
                c.optString("expires").trim().takeIf { it.isNotEmpty() }?.let { "${if (ar) "تنتهي" else "exp."} $it" },
            ).filterNotNull().joinToString(" · ")
            val head = listOf(c.optString("name").trim().ifBlank { null }, tail.ifBlank { null })
                .filterNotNull().joinToString(" — ")
            p(head)
        }
    }

    val projs = cv.optJSONArray("projects")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
    if (projs.isNotEmpty()) {
        p(if (ar) "المشاريع" else "Projects", bold = true, size = 24)
        projs.forEach { pr ->
            val role = pr.optString("role").trim().takeIf { it.isNotEmpty() }?.let { " — $it" }.orEmpty()
            val year = pr.optString("year").trim().takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty()
            p("${pr.optString("name").trim()}$role$year", bold = true)
            pr.optString("detail").trim().takeIf { it.isNotEmpty() }?.let { p(it) }
        }
    }

    val achs = cv.optJSONArray("achievements")?.objs().orEmpty().filter { it.optString("title").isNotBlank() }
    if (achs.isNotEmpty()) {
        p(if (ar) "الإنجازات" else "Achievements", bold = true, size = 24)
        achs.forEach { a ->
            val org = a.optString("org").trim().takeIf { it.isNotEmpty() }?.let { " — $it" }.orEmpty()
            val year = a.optString("year").trim().takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty()
            val detail = a.optString("detail").trim().takeIf { it.isNotEmpty() }?.let { " — $it" }.orEmpty()
            p("${a.optString("title").trim()}$org$year$detail")
        }
    }

    val pubs = cv.optJSONArray("publications")?.objs().orEmpty().filter { it.optString("title").isNotBlank() }
    if (pubs.isNotEmpty()) {
        p(if (ar) "الأبحاث والمنشورات" else "Publications", bold = true, size = 24)
        pubs.forEach { pb ->
            val tail = listOf(
                pb.optString("venue").trim().ifBlank { null },
                pb.optString("year").trim().ifBlank { null },
                pb.optString("doi").trim().takeIf { it.isNotEmpty() }?.let { "DOI $it" },
            ).filterNotNull().joinToString(", ")
            val head = listOf(pb.optString("title").trim().ifBlank { null }, tail.ifBlank { null })
                .filterNotNull().joinToString(". ")
            p(head)
        }
    }

    val langs = cv.optJSONArray("languages")?.objs().orEmpty().filter { it.optString("name").isNotBlank() }
    if (langs.isNotEmpty()) {
        p(if (ar) "اللغات" else "Languages", bold = true, size = 24)
        p(langs.joinToString("  ·  ") { l ->
            val lvl = langLbl(l.optString("level").trim())
            if (lvl.isNotEmpty()) "${l.optString("name").trim()} ($lvl)" else l.optString("name").trim()
        })
    }

    cv.optString("volunteer").trim().takeIf { it.isNotEmpty() }?.let {
        p(if (ar) "التطوع" else "Volunteer", bold = true, size = 24)
        p(it)
    }
    cv.optString("military").trim().takeIf { it.isNotEmpty() }?.let {
        p(if (ar) "الخدمة الوطنية" else "National Service", bold = true, size = 24)
        p(it)
    }

    val customSecs = cv.optJSONArray("customSections")?.objs().orEmpty().filter {
        it.optString("title").isNotBlank() || it.optString("body").isNotBlank()
    }
    customSecs.forEach { s ->
        p(s.optString("title").trim().ifEmpty { if (ar) "قسم إضافي" else "Additional" }, bold = true, size = 24)
        s.optString("body").trim().takeIf { it.isNotEmpty() }?.let { p(it) }
    }

    cv.optString("references").trim().takeIf { it.isNotEmpty() }?.let {
        p(if (ar) "المراجع" else "References", bold = true, size = 24)
        p(it)
    }

    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $paras
    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134"/></w:sectPr>
  </w:body>
</w:document>"""
}

private fun writeDocxZipFile(ctx: Context, cv: JSONObject): Pair<java.io.File, String>? {
    val xml = buildCvDocxXml(ctx, cv).takeIf { it.isNotBlank() }
        ?: runCatching { CvJs.str(ctx, "cvDocxXml", cv) }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: return null
    val name = sanitizeExportFileBase(runCatching { CvJs.str(ctx, "fileBase", cv) }.getOrNull())
    val docsDir = java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }
    val f = java.io.File(docsDir, "$name.docx")
    // Never let a crafted display name escape the export directory.
    require(f.canonicalFile.parentFile == docsDir.canonicalFile) { "Invalid export path" }
    java.util.zip.ZipOutputStream(f.outputStream()).use { z ->
        fun put(n: String, t: String) { z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(t.toByteArray(Charsets.UTF_8)); z.closeEntry() }
        put("[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>")
        put("_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>")
        put("word/document.xml", xml)
    }
    return f to name
}

private suspend fun exportDocxAsync(ctx: Context, cv: JSONObject): Boolean {
    val built = withContext(Dispatchers.IO) { writeDocxZipFile(ctx, cv) } ?: return false
    val (f, name) = built
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(
        android.content.Intent.createChooser(
            android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                .putExtra(android.content.Intent.EXTRA_SUBJECT, "$name.docx")
                .putExtra(android.content.Intent.EXTRA_TITLE, "$name.docx")
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "$name.docx",
        ),
    )
    return true
}

private fun exportDocxWithResult(ctx: Context, cv: JSONObject): Boolean {
    val (f, name) = writeDocxZipFile(ctx, cv) ?: return false
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(
        android.content.Intent.createChooser(
            android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                .putExtra(android.content.Intent.EXTRA_SUBJECT, "$name.docx")
                .putExtra(android.content.Intent.EXTRA_TITLE, "$name.docx")
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "$name.docx",
        ),
    )
    return true
}

/** Word via 1:1 WordprocessingML matching exportCvDocx (including certificates, projects, achievements, publications, customSections), zipped and shared. */
fun exportDocx(ctx: Context, cv: JSONObject) {
    exportDocxWithResult(ctx, cv)
}

/* ---------------- Import (CvImport.tsx — paste text) ---------------- */
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun CvImport(cv: JSONObject, dismiss: () -> Unit, apply: (JSONObject) -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    var patch by remember { mutableStateOf<JSONObject?>(null) }; var confirm by remember { mutableStateOf("") }
    ModalBottomSheet(dismiss, containerColor = Bar) { Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
        Text(w(ctx, "cv.import.kicker"), color = Muted, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text(w(ctx, "cv.import.title"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        val currentPatch = patch
        if (currentPatch == null) {
            OutlinedTextField(raw, { raw = it }, Modifier.fillMaxWidth().heightIn(min = 160.dp), placeholder = { Text(w(ctx, "cv.import.ph")) }, shape = RoundedCornerShape(12.dp))
            Text(w(ctx, "cv.import.pdfNote"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
            Button({ if (busy) return@Button; if (raw.trim().length < 20) { err = w(ctx, "cv.import.errShort"); return@Button }; busy = true; err = null
                scope.launch {
                    try {
                        val ui = if (Lang.en) "English" else "Arabic"
                        val res = cvLite("${CvJs.const(ctx, "NAJE_CV_TRUTH")}\n\nحوّل نص السيرة التالي إلى JSON:\n{\"patch\":{...},\"confirm\":\"one-sentence summary in $ui of what was written, not invented\"}\n${CvJs.const(ctx, "CV_PATCH_SCHEMA")}\nExtract only what is written. Do not invent jobs, GPAs, or numbers. Leave missing fields out.\nThe confirm sentence must be in $ui. Field values stay in the user's own words.\n\nالنص:\n${raw.trim().take(12000)}")
                        val body = Regex("```(?:json)?\\s*([\\s\\S]*?)```").find(res)?.groupValues?.get(1) ?: res
                        val start = body.indexOf('{'); val end = body.lastIndexOf('}')
                        if (start < 0 || end <= start) error("shape")
                        val j = JSONObject(body.substring(start, end + 1))
                        val parsed = j.optJSONObject("patch") ?: j.takeIf { it.has("fullName") } ?: error("shape")
                        // Defense in depth: drop keys the schema/merge never accept even if the model emits them.
                        listOf("customTemplate", "photo", "template", "accentColor", "wizardDone", "coverLetter", "jobPosting", "atsMode").forEach { parsed.remove(it) }
                        patch = parsed; confirm = j.optString("confirm").ifBlank { w(ctx, "cv.import.defaultConfirm") }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        err = w(ctx, if (e.message == "shape") "cv.import.errShape" else "cv.import.errConvert")
                    } finally {
                        busy = false
                    }
                } },
                Modifier.fillMaxWidth().padding(top = 14.dp).height(50.dp), enabled = !busy, shape = RoundedCornerShape(25.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) {
                if (busy) NajeThinking(22.dp) else Text(w(ctx, "cv.import.convert"), fontWeight = FontWeight.Bold) }
        } else {
            Text(confirm, color = Ink, fontSize = 15.sp)
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
            // Compute preview lines off the snapshot so JS never runs on the main thread per recomposition.
            val previewLines = remember(currentPatch) {
                runCatching { CvJs.arr(ctx, "patchPreviewLines", currentPatch).objs() }.getOrDefault(emptyList())
            }
            previewLines.forEach { l ->
                Row(Modifier.padding(top = 8.dp)) { Text(l.optString("key"), color = Muted, fontSize = 13.sp, modifier = Modifier.width(96.dp)); Text(l.optString("value"), color = Ink, fontSize = 13.sp) } }
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ patch = null }, shape = RoundedCornerShape(24.dp)) { Text(w(ctx, "cv.import.reject")) }
                Button({
                    runCatching { CvJs.obj(ctx, "mergeCvPatch", cv, currentPatch) }
                        .onSuccess { apply(it) }
                        .onFailure { err = w(ctx, "cv.import.errConvert") }
                }, Modifier.weight(1f), shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(w(ctx, "cv.import.confirm"), fontWeight = FontWeight.Bold) } }
        }
    } }
}


private data class CvReviewStep(val title: String, val done: Boolean)

/** §J «راجِع» step timeline before export: real per-section completion from [cv], tap a gap to jump back. */
@Composable fun CvReview(cv: JSONObject, onJumpToStep: (Int) -> Unit, onExport: () -> Unit, dismiss: () -> Unit) {
    fun hasExp() = cv.optJSONArray("experiences")?.let { a -> (0 until a.length()).any { a.optJSONObject(it)?.let { e -> e.optString("title").isNotBlank() || e.optString("company").isNotBlank() } == true } } == true
    fun hasEdu() = cv.optJSONArray("education")?.let { a -> (0 until a.length()).any { a.optJSONObject(it)?.let { e -> e.optString("school").isNotBlank() || e.optString("field").isNotBlank() } == true } } == true
    fun hasSkills() = cv.optString("skills").isNotBlank() ||
        cv.optJSONArray("skillsList")?.let { a -> (0 until a.length()).any { a.optJSONObject(it)?.optString("name")?.isNotBlank() == true } } == true
    val steps = if (Lang.en) listOf(
        CvReviewStep("Role & level", cv.optString("fullName").isNotBlank() && cv.optString("headline").isNotBlank()),
        CvReviewStep("Experience", hasExp()),
        CvReviewStep("Education", hasEdu()),
        CvReviewStep("Skills", hasSkills()),
        CvReviewStep("Template", cv.optString("template").isNotBlank()),
    ) else listOf(
        CvReviewStep("الدور والمستوى", cv.optString("fullName").isNotBlank() && cv.optString("headline").isNotBlank()),
        CvReviewStep("الخبرة", hasExp()),
        CvReviewStep("التعليم", hasEdu()),
        CvReviewStep("المهارات", hasSkills()),
        CvReviewStep("القالب", cv.optString("template").isNotBlank()),
    )
    Column(Modifier.fillMaxWidth().tile(20.dp).padding(16.dp)) {
        Text(if (Lang.en) "Review" else "راجِع", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        steps.forEachIndexed { i, s ->
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !s.done) { onJumpToStep(i) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape)
                        .background(if (s.done) Ink else Field)
                        .border(if (s.done) 0.dp else 1.dp, if (s.done) Ink else Muted, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (s.done) Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = Paper)
                    else Text("${i + 1}", color = Muted, fontSize = 11.sp)
                }
                Spacer(Modifier.width(10.dp))
                Text(s.title, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (!s.done) Text(
                    if (Lang.en) "Missing — tap to edit" else "ناقص — اضغط للتعديل",
                    color = MaterialTheme.colorScheme.error, fontSize = 12.sp,
                )
            }
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(dismiss, Modifier.weight(1f)) { Text(if (Lang.en) "Back" else "رجوع") }
            Button(onExport, Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
                Text(if (Lang.en) "Export" else "صدّر") } }
    }
}

/** Backward-compatible overload for existing callers without CV context (all steps unchecked). */
@Composable fun CvReview(onExport: () -> Unit, dismiss: () -> Unit) {
    CvReview(JSONObject(), onJumpToStep = {}, onExport = onExport, dismiss = dismiss)
}
