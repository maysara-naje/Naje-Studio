package com.qelva.naje

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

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

private const val KEY = "naje-cv-draft-v1"
private fun JSONArray.objs() = (0 until length()).map { getJSONObject(it) }
private fun w(ctx: Context, k: String, fb: String = "") = WebData.t(ctx, k, fb.ifEmpty { k.substringAfterLast('.') })

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CvStudio(preview: Boolean, startTab: Int = 0, gate: Boolean = false) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("naje", Context.MODE_PRIVATE) }
    var cv by remember { mutableStateOf(runCatching {
        if (preview) CvJs.obj(ctx, "demoCv").apply { if (Lang.en) put("lang", "en"); if (gate) put("wizardDone", false); if (PreviewFlags.sub == "photo") put("market", "gulf").put("atsMode", false).apply { runCatching { put("photo", "data:image/jpeg;base64," + android.util.Base64.encodeToString(ctx.assets.open("preview/headshot.jpg").readBytes(), android.util.Base64.NO_WRAP)) } } }
        else CvJs.obj(ctx, "hydrateCv", prefs.getString(KEY, null)?.let { JSONObject(it) } ?: JSONObject()) }.getOrDefault(JSONObject())) }
    val undo = remember { ArrayDeque<String>() }
    var isDirty by remember { mutableStateOf(false) }
    fun set(next: JSONObject) { undo.addLast(cv.toString()); if (undo.size > 40) undo.removeFirst(); cv = next; isDirty = true; if (!preview) prefs.edit().putString(KEY, next.toString()).apply() }
    fun upd(f: (JSONObject) -> Unit) = set(JSONObject(cv.toString()).also(f))
    var busy by remember { mutableStateOf<String?>(null) }; var toast by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }

    if (gate && !cv.optBoolean("wizardDone")) { CvHero(cv, onStart = { upd { c -> c.put("wizardDone", true) } }, onDemo = { set(CvJs.obj(ctx, "demoCv").put("wizardDone", true)) },
        onImport = { importing = true }, onPatch = { set(it) }); if (importing) CvImport(cv, { importing = false }) { set(it.put("wizardDone", true)); importing = false }; return }

    val docLine = if (cv.optString("lang") == "en") "OUTPUT LANGUAGE: English only. Ignore any earlier instruction to answer in Arabic. Return only the requested text. Never invent employers, metrics, GPA, or certificates."
        else "لغة المخرجات: العربية فقط. أرجع النص المطلوب فقط. لا تخترع جهات عمل أو أرقاماً أو معدلات أو شهادات."
    fun clean(s: String) = s.replace(Regex("^[\"«]|[\"»]$"), "").trim()
    /** Same prompts as NajeCv.tsx `polish()`. */
    fun polish(kind: String, id: String? = null) { if (busy != null) return; busy = kind + (id ?: "")
        scope.launch { runCatching {
            val truth = CvJs.const(ctx, "NAJE_CV_TRUTH"); val facts = CvJs.str(ctx, "cvFactsForPrompt", cv)
            when (kind) {
                "summary" -> { val s = clean(cvLite("$truth\n${CvJs.str(ctx, "summaryPolishInstruction", cv)}\n$facts\nالملخص الحالي:\n${cv.optString("summary").ifBlank { "لا يوجد" }}\n$docLine")); require(s.isNotBlank()); upd { it.put("summary", s) }; toast = w(ctx, "cv.toast.summary") }
                "headline" -> { val s = clean(cvLite("$truth\nحسّن المسمّى الوظيفي ليكون تصنيف مهني واضح في 3–7 كلمات. لا ترفع الرتبة إن لم تُذكر. أرجع المسمّى فقط.\nالحالي: ${cv.optString("headline").ifBlank { "لا يوجد" }}\n$facts\n$docLine")).lines().first().take(80); require(s.isNotBlank()); upd { it.put("headline", s) }; toast = w(ctx, "cv.toast.headline") }
                "cover" -> { val s = clean(cvLite("$truth\nاكتب خطاب تغطية مهني قصير (120–180 كلمة) من الحقائق التالية فقط. لا تخترع أرقاماً أو جهات أو معدلات أو شهادات. أرجع النص فقط.\n$facts\nإعلان الوظيفة:\n${cv.optString("jobPosting").ifBlank { "غير مرفق" }}\nخطاب حالي:\n${cv.optString("coverLetter").ifBlank { "لا يوجد" }}\n$docLine")); require(s.isNotBlank()); upd { it.put("coverLetter", s) }; toast = w(ctx, "cv.toast.cover") }
                "linkedin" -> { val s = clean(cvLite("$truth\nWrite a LinkedIn About section in the first person, 80–140 words, using ONLY the facts below. Do not invent employers, metrics, GPA, or certificates. Return only the text.\n$facts\nCurrent draft:\n${cv.optString("linkedinAbout").ifBlank { "none" }}\n$docLine")); require(s.isNotBlank()); upd { it.put("linkedinAbout", s) }; toast = w(ctx, "cv.toast.linkedin") }
                "bio" -> { val s = clean(cvLite("$truth\nWrite a short professional bio in two sentences, under 60 words, using ONLY the facts below. Do not invent employers, metrics, GPA, or certificates. Return only the text.\n$facts\nCurrent draft:\n${cv.optString("shortBio").ifBlank { "none" }}\n$docLine")); require(s.isNotBlank()); upd { it.put("shortBio", s) }; toast = w(ctx, "cv.toast.bio") }
                "exp" -> { val e = cv.getJSONArray("experiences").objs().first { it.optString("id") == id }
                    val s = cvLite("$truth\nحوّل مهام هذه الوظيفة إلى 3–5 نقاط سيرة: فعل قوي + ماذا. إن لم يوجد رقم في النص لا تخترع رقماً. سطر لكل نقطة. بدون مقدمات.\nالمسمّى: ${e.optString("title")}\nالجهة: ${e.optString("company")}\nالنص:\n${e.optString("bullets").ifBlank { e.optString("title") }}\n$docLine").trim(); require(s.isNotBlank())
                    upd { c -> c.getJSONArray("experiences").objs().first { it.optString("id") == id }.put("bullets", s) }; toast = w(ctx, "cv.toast.bullets") }
            } }.onFailure { toast = if (it is IllegalArgumentException) w(ctx, "cv.toast.fail") else it.message ?: w(ctx, "cv.toast.fail") }; busy = null } }

    var pane by remember { mutableStateOf(when (startTab) { 1 -> "details"; 2 -> "preview"; else -> "chat" }) }
    var coach by remember { mutableStateOf(false) }
    var chatId by remember { mutableStateOf(prefs.getString("naje-cv-chat-id", null)?.takeIf { it.isNotBlank() } ?: freshCvChatId()) }
    var createdAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var cvModelTier by remember { mutableStateOf("core") } // "core" | "max" (Naje names only)
    var showModelPicker by remember { mutableStateOf(false) }
    val turns = remember { mutableStateListOf<CvTurn>() }
    var allPreviousCvs by remember { mutableStateOf<List<PreviousCvItem>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    var copiedMsgId by remember { mutableStateOf<String?>(null) }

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
            val byOwner = runCatching { Backend.fsQuery("chats", mapOf("ownerId" to uid), 100) }.getOrDefault(emptyList())
            val byUser = runCatching { Backend.fsQuery("chats", mapOf("userId" to uid), 100) }.getOrDefault(emptyList())
            parsePreviousCvs(byOwner + byUser)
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

    // Debounced persist of active CV chat to local cache + Firestore (matches NajeCvChat.tsx:848-901).
    val cvSnapshot = cv.toString()
    val turnsCount = turns.size
    LaunchedEffect(cvSnapshot, turnsCount, chatId, isDirty) {
        if (preview || (!isDirty && turns.isEmpty())) return@LaunchedEffect
        delay(900L)
        prefs.edit().putString("naje-cv-chat-id", chatId).apply()
        val now = System.currentTimeMillis()
        val firstUserText = turns.firstOrNull { it.role == "user" }?.text?.trim().orEmpty()
        val derivedTitle = cv.optString("fullName").trim().takeIf { it.isNotEmpty() }?.let { if (Lang.en) "CV: $it" else "سيرة: $it" }
            ?: cv.optString("headline").trim().takeIf { it.isNotEmpty() }?.let { if (Lang.en) "CV: $it" else "سيرة: $it" }
            ?: firstUserText.takeIf { it.isNotEmpty() }?.take(42)
            ?: "Naje CV"
        val turnsJson = JSONArray().apply {
            turns.takeLast(30).forEach { t -> put(t.toJson()) }
        }
        CvHistoryLocal.saveSession(ctx, chatId, derivedTitle, cv, turnsJson, createdAt, now)
        val uid = Backend.uid
        if (!uid.isNullOrBlank()) {
            runCatching {
                val payload = JSONObject()
                    .put("ownerId", uid)
                    .put("userId", uid)
                    .put("type", "najeCv")
                    .put("title", derivedTitle)
                    .put("cvData", JSONObject(cvSnapshot))
                    .put("turns", turnsJson)
                    .put("createdAt", createdAt)
                    .put("updatedAt", now)
                Backend.fsSet("chats", chatId, payload)
            }
        }
    }

    fun startNewCvChat() {
        val prevDirty = isDirty || turns.isNotEmpty()
        chatId = freshCvChatId()
        createdAt = System.currentTimeMillis()
        isDirty = false
        val emptyCv = runCatching { CvJs.obj(ctx, "hydrateCv", JSONObject()) }.getOrDefault(JSONObject())
        cv = emptyCv
        if (!preview) {
            prefs.edit().putString(KEY, emptyCv.toString()).putString("naje-cv-chat-id", chatId).apply()
        }
        turns.clear()
        draft = ""
        thinking = false
        pane = "chat"
        coach = false
        if (prevDirty && !preview) {
            scope.launch { refreshPreviousCvs() }
        }
    }

    fun openPreviousCv(targetId: String) {
        scope.launch {
            val doc = runCatching {
                if (!preview && !Backend.uid.isNullOrBlank()) Backend.fsGet("chats", targetId) else null
            }.getOrNull() ?: CvHistoryLocal.loadSession(ctx, targetId)
            if (doc == null) {
                Toast.makeText(ctx, if (Lang.en) "Could not open CV" else "تعذّر فتح السيرة الذاتية", Toast.LENGTH_SHORT).show()
                return@launch
            }
            chatId = targetId
            createdAt = doc.optLong("createdAt", System.currentTimeMillis())
            isDirty = false
            val rawCv = doc.optJSONObject("cvData") ?: JSONObject()
            val hydrated = runCatching { CvJs.obj(ctx, "hydrateCv", rawCv) }.getOrDefault(rawCv)
            cv = hydrated
            if (!preview) {
                prefs.edit().putString(KEY, hydrated.toString()).putString("naje-cv-chat-id", chatId).apply()
            }
            turns.clear()
            doc.optJSONArray("turns")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { turns.add(CvTurn.fromJson(it)) }
                }
            }
            draft = ""
            pane = "chat"
            coach = false
        }
    }

    // Mic dictation launcher (standing rule: mic next to send on LEFT in RTL)
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                draft = if (draft.isBlank()) spoken else "${draft.trim()} $spoken"
            }
        }
    }
    fun launchMic() {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en-US" else "ar-JO")
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
            }
            micLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(ctx, if (Lang.en) "Voice input unavailable" else "الإملاء الصوتي مش متاح هلّق", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(turns.size) {
        if (turns.isNotEmpty()) {
            runCatching { listState.animateScrollToItem((turns.size - 1).coerceAtLeast(0)) }
        }
    }

    fun sendCvText(rawInput: String) {
        // Owner standing rule: never auto-rewrite/enhance the user's prompt; send as typed.
        val text = rawInput.trim()
        if (text.isBlank() || thinking) return
        focusMgr.clearFocus()
        draft = ""
        isDirty = true
        thinking = true
        val nowTs = System.currentTimeMillis()
        turns.add(CvTurn(id = "u-$nowTs", role = "user", text = text, timestamp = nowTs))
        scope.launch {
            try {
                // 1. Try autonomous /api/cv/agent endpoint (matching NajeCvChat.tsx:1076)
                val historyArr = JSONArray().apply {
                    turns.dropLast(1).takeLast(10).forEach { m ->
                        put(JSONObject().put("role", if (m.role == "naje") "assistant" else "user").put("content", m.text))
                    }
                }
                val agentRes = runCatching {
                    val body = JSONObject()
                        .put("message", text)
                        .put("history", historyArr)
                        .put("cv", JSONObject(cv.toString()))
                        .put("model", cvModelTier)
                        .put("thinkingLevel", "medium")
                    Backend.call("/api/cv/agent", body)
                }.getOrNull()

                if (agentRes != null && (agentRes.has("reply") || agentRes.has("cv"))) {
                    val nextCv = agentRes.optJSONObject("cv")?.let { rawObj ->
                        runCatching { CvJs.obj(ctx, "hydrateCv", rawObj) }.getOrDefault(rawObj)
                    } ?: cv
                    set(nextCv)
                    val actions = mutableListOf<String>()
                    agentRes.optJSONArray("actions")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { actions.add(it) }
                        }
                    }
                    val updatedFact = actions.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                    val shouldAttachPdf = agentRes.optBoolean("generatePdf") || actions.isNotEmpty() || CV_PDF_TRIGGER_RE.containsMatchIn(text)
                    val shouldAutoDownload = agentRes.optBoolean("autoDownloadPdf") || CV_DOWNLOAD_TRIGGER_RE.containsMatchIn(text)
                    val pdfAtt = if (shouldAttachPdf) buildCvPdfAttachment(ctx, nextCv) else null
                    val shown = brand(agentRes.optString("reply").trim()).ifBlank {
                        if (Lang.en) "Updated your CV and refreshed the live preview." else "تم تحديث السيرة الذاتية وتجهيز المعاينة الحية."
                    }
                    turns.add(
                        CvTurn(
                            id = "n-${System.currentTimeMillis()}",
                            role = "naje",
                            text = shown,
                            updatedFact = updatedFact,
                            actions = actions,
                            pdfAttachment = pdfAtt,
                            timestamp = System.currentTimeMillis(),
                        ),
                    )
                    if (shouldAutoDownload) exportPdf(ctx, nextCv)
                } else {
                    // 2. Fallback to Naje text model with structured JSON patch
                    val raw = runCatching { Backend.askNaje(cvControlPrompt(ctx, cv, text), cvModelTier) }.getOrNull().orEmpty()
                    val fence = Regex("```json\\s*([\\s\\S]*?)```").find(raw)
                    val ctrl = fence?.groupValues?.getOrNull(1)?.let { runCatching { JSONObject(it) }.getOrNull() }
                    val patchedKeys = mutableListOf<String>()
                    var nextCv = cv
                    ctrl?.optJSONObject("patch")?.let { patch ->
                        val cand = JSONObject(cv.toString())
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
                    val updatedFact = updatedSection.ifBlank { patchedKeys.distinct().joinToString(" · ") }.takeIf { it.isNotBlank() }
                    val shouldAttachPdf = ctrl?.optBoolean("generatePdf") == true || actions.isNotEmpty() || !updatedFact.isNullOrBlank() || CV_PDF_TRIGGER_RE.containsMatchIn(text)
                    val pdfAtt = if (shouldAttachPdf) buildCvPdfAttachment(ctx, nextCv) else null
                    val shown = brand(raw.replace(fence?.value.orEmpty(), "").trim()).ifBlank {
                        if (ctrl != null) (if (Lang.en) "Updated the CV." else "تم تحديث السيرة الذاتية.")
                        else raw.ifBlank { if (Lang.en) "Could not reach Naje." else "ما وصل رد من ناجي." }
                    }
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
                        exportPdf(ctx, nextCv)
                    }
                }
            } finally {
                thinking = false
            }
        }
    }

    val canvasBg = if (IsDark) Color(0xFF0C0D12) else Color.White

    Column(Modifier.fillMaxSize().background(canvasBg)) {
        // G8-001, G8-002, G8-003, G8-010: Exact transparent header + sidebar toggle + CV title + BgHeaderIcon + compact 3-icon switcher + 3-dot menu
        CvWebHeader(
            name = cv.optString("fullName"),
            pane = pane,
            onToggleSidebar = { backDispatcher?.onBackPressed() },
            onPane = { pane = it; coach = false },
            onNewGeneralChat = { NewSpace.open = true },
            onNewCv = { startNewCvChat() },
            onPdf = { exportPdf(ctx, cv) },
            onWord = { exportDocx(ctx, cv) },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (pane) {
                "details" -> if (coach) CvCoach(cv, ::upd, { coach = false }) else Box(Modifier.fillMaxSize()) {
                    CvBuild(cv, ::upd, busy, ::polish)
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
                "preview" -> CvPdfView(cv)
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
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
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
                                        onDownloadPdf = { exportPdf(ctx, cv) },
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

                    // G8-011 + G8-005: Floating fully transparent bottom dock (Previous CVs strip + Composer)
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
                        CvComposerDock(
                            draft = draft,
                            onDraftChange = { draft = it },
                            thinking = thinking,
                            modelTier = cvModelTier,
                            onOpenDetails = { pane = "details"; coach = false },
                            onOpenModelPicker = { showModelPicker = true },
                            onMic = { launchMic() },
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
    if (showModelPicker) {
        CvModelTierSheet(
            selected = cvModelTier,
            onSelect = { cvModelTier = it; showModelPicker = false },
            onDismiss = { showModelPicker = false },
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

private val CV_PDF_TRIGGER_RE = Regex("pdf|بي دي اف|ملف|سيرة|قالب|تصميم|اطبع|انشئ|أنشئ", RegexOption.IGNORE_CASE)
private val CV_DOWNLOAD_TRIGGER_RE = Regex("حمل|حمّل|تنزيل|download", RegexOption.IGNORE_CASE)

private val CV_PHRASES_AR = listOf(
    "اطلب تصميم قالب مخصص وبناء سيرتك الذاتية وسأنفذ كل ذلك فوراً…",
    "قل: ابتكر لي تصميماً عصرياً بألوان داكنة لمهندس برمجيات…",
    "اطلب تعديل أي خبرة أو إعادة ترتيب الأقسام أو إضافة قسم مخصص…",
    "قل: جهز السيرة بصيغة ATS وحمّل ملف الـ PDF…",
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
            pdfAttachment?.let { put("pdfAttachment", it.toJson()) }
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

    fun saveSession(ctx: Context, id: String, title: String, cv: JSONObject, turns: JSONArray, createdAt: Long, updatedAt: Long) {
        runCatching {
            val doc = JSONObject()
                .put("_id", id)
                .put("type", "najeCv")
                .put("title", title)
                .put("cvData", JSONObject(cv.toString()))
                .put("turns", turns)
                .put("createdAt", createdAt)
                .put("updatedAt", updatedAt)
            val p = prefs(ctx)
            p.edit().putString("s_$id", doc.toString()).apply()
            val idx = JSONArray(p.getString("index", "[]") ?: "[]")
            val next = ArrayList<String>()
            next.add(id)
            for (i in 0 until idx.length()) {
                val cur = idx.optString(i)
                if (cur.isNotBlank() && cur != id && next.size < 16) next.add(cur)
            }
            p.edit().putString("index", JSONArray(next).toString()).apply()
        }
    }

    fun loadSession(ctx: Context, id: String): JSONObject? = runCatching {
        prefs(ctx).getString("s_$id", null)?.let { JSONObject(it) }
    }.getOrNull()

    fun loadList(ctx: Context): List<PreviousCvItem> = runCatching {
        val p = prefs(ctx)
        val idx = JSONArray(p.getString("index", "[]") ?: "[]")
        val docs = ArrayList<JSONObject>()
        for (i in 0 until idx.length()) {
            val id = idx.optString(i)
            p.getString("s_$id", null)?.let { runCatching { JSONObject(it) }.getOrNull() }?.let { docs.add(it) }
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
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleSidebar)
                    .semantics { contentDescription = if (Lang.en) "Toggle sidebar" else "القائمة الجانبية" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuPanelRight, null, Modifier.size(18.dp), tint = toggleIconTint)
            }
            Text(
                text = name.trim().ifBlank { if (Lang.en) "CV" else "السيرة الذاتية" },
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

            val pillShape = RoundedCornerShape(12.dp)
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
                val btnShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .size(30.dp)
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
                        .size(30.dp)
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
                            .size(30.dp)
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
            text = if (Lang.en) "Pick a starting point to fill your details, or type your request directly" else "اختر نقطة بداية لتعبئة بياناتك داخل الصندوق، أو اكتب طلبك مباشرة",
            color = subColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
        )

        @Composable
        fun StarterCard(item: CvPromptStarter, modifier: Modifier) {
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = modifier
                    .pressScale(.97f)
                    .shadow(1.dp, shape, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
                    .clip(shape)
                    .background(cardBg)
                    .border(1.dp, cardBorder, shape)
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Rich assistant markdown body (AssistantTextMessage equivalent)
        CompositionLocalProvider(LocalReply provides onReply) {
            RichText(turn.text)
        }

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

        // G8-009: Copy button + formatted timestamp row
        val timeString = remember(turn.timestamp) {
            if (turn.timestamp <= 0L) "" else runCatching {
                DateFormat.getTimeFormat(ctx).format(Date(turn.timestamp))
            }.getOrDefault("")
        }
        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onCopy)
                    .padding(vertical = 2.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    if (copied) LuCheck else LuCopy,
                    null,
                    Modifier.size(14.dp),
                    tint = if (copied) Color(0xFF10B981) else subtleColor,
                )
                Text(
                    text = if (copied) (if (Lang.en) "Copied" else "تم النسخ") else (if (Lang.en) "Copy" else "نسخ"),
                    color = if (copied) Color(0xFF10B981) else subtleColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (timeString.isNotBlank()) {
                Text(
                    text = "· $timeString",
                    color = subtleColor,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

/**
 * G8-011 + Owner Standing Rules:
 * - Fully transparent outer dock area (Color.Transparent, no najeGlass)
 * - Send + Mic on the visual LEFT, Model picker + "+" on the visual RIGHT (forced LTR toolbar matching WebComposer)
 * - Send button is ALWAYS Send (never Stop)
 */
@Composable
private fun CvComposerDock(
    draft: String,
    onDraftChange: (String) -> Unit,
    thinking: Boolean,
    modelTier: String,
    onOpenDetails: () -> Unit,
    onOpenModelPicker: () -> Unit,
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

    val phrases = if (Lang.en) CV_PHRASES_EN else CV_PHRASES_AR
    var phraseIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3600L)
            phraseIdx = (phraseIdx + 1) % phrases.size
        }
    }
    val placeholderText = if (thinking) {
        if (Lang.en) "NAJE is drafting your CV & preparing PDF…" else "ناجي يصيغ السيرة الذاتية ويجهز ملف الـ PDF…"
    } else {
        phrases[phraseIdx % phrases.size]
    }

    val canSend = draft.isNotBlank() && !thinking
    val shape = RoundedCornerShape(20.dp)
    val emerald = if (dark) Color(0xFF34D399) else Color(0xFF10B981)
    val chipBg = if (dark) Color(0xFF18181B) else Color.White
    val chipBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.hasFocus }
                .shadow(
                    elevation = 5.dp,
                    shape = shape,
                    ambientColor = if (dark) Color(0x66000000) else Color(0x14000000),
                    spotColor = if (dark) Color(0x88000000) else Color(0x1A000000),
                )
                .clip(shape)
                .background(wellBg)
                .border(1.dp, borderColor, shape)
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)
                .animateContentSize(),
        ) {
            // Text input area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp, max = 140.dp)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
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
                    maxLines = 6,
                    cursorBrush = SolidColor(Color(0xFF059669)),
                )
            }

            Spacer(Modifier.height(6.dp))

            // Standing rule toolbar: visual LEFT = Send (always send) + Mic; visual RIGHT = Model picker + "+"
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Visual LEFT: Send (always send, never stop) + Mic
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

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .pressScale(.92f)
                                .clip(CircleShape)
                                .background(chipBg)
                                .border(1.dp, chipBorder, CircleShape)
                                .clickable(enabled = !thinking, onClick = onMic)
                                .semantics { contentDescription = if (Lang.en) "Voice input" else "إملاء صوتي" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                LuMic,
                                null,
                                Modifier.size(15.dp),
                                tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                            )
                        }
                    }

                    // Visual RIGHT: Model tier picker + "+" (Details)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val modelLabel = if (modelTier == "max") "Naje Max" else "Naje Core"
                        Row(
                            modifier = Modifier
                                .height(32.dp)
                                .pressScale(.96f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(chipBg)
                                .border(1.dp, chipBorder, RoundedCornerShape(10.dp))
                                .clickable(enabled = !thinking, onClick = onOpenModelPicker)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = modelLabel,
                                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Icon(
                                LuChevronDown,
                                null,
                                Modifier.size(12.dp),
                                tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .pressScale(.94f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(chipBg)
                                .border(1.dp, chipBorder, RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenDetails)
                                .semantics { contentDescription = if (Lang.en) "Edit CV details" else "التفاصيل" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuPlusBoldCv, null, Modifier.size(16.dp), tint = emerald)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CvModelTierSheet(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val dark = IsDark
    val emerald = if (dark) Color(0xFF34D399) else Color(0xFF059669)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Bar) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (Lang.en) "Naje CV Model" else "نموذج ناجي للسيرة الذاتية",
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            listOf(
                Triple("core", "Naje Core", if (Lang.en) "Fast and balanced for drafting & editing CVs" else "سريع ومتوازن لصياغة وتعديل السيرة"),
                Triple("max", "Naje Max", if (Lang.en) "Deeper ATS matching and executive phrasing" else "صياغة أعمق ومطابقة أقوى مع ATS"),
            ).forEach { (id, title, sub) ->
                val on = selected == id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (on) Color(0x1410B981) else Field)
                        .border(1.dp, if (on) emerald else Line, RoundedCornerShape(14.dp))
                        .clickable { onSelect(id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(sub, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    if (on) Icon(LuCheck, null, Modifier.size(18.dp), tint = emerald)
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
private val SECTIONS = listOf("identity", "contact", "experience", "education", "skills", "languages", "projects", "extra", "market", "template")

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun CvBuild(cv: JSONObject, upd: ((JSONObject) -> Unit) -> Unit, busy: String?, polish: (String, String?) -> Unit) {
    val ctx = LocalContext.current; val list = rememberLazyListState(); val scope = rememberCoroutineScope()
    val rail = remember(cv.toString()) { runCatching { CvJs.arr(ctx, "sectionRailStatus", cv).objs().associate { it.optString("id") to it.optString("status") } }.getOrDefault(emptyMap()) }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) { JSONArray(CvJs.const(ctx, "SUMMARY_LENGTHS")).objs().forEach { l -> val id = l.optString("id")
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
        fun set(k: String, v: Any) = upd { c -> c.getJSONArray(key).objs().first { it.optString("id") == id }.put(k, v) }
        Column(Modifier.padding(top = 10.dp).fillMaxWidth().tile(14.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("${idx + 1}", color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                IconButton({ upd { c -> val a = c.getJSONArray(key); c.put(key, JSONArray(a.objs().filter { it.optString("id") != id })) } }, Modifier.size(32.dp)) { Icon(Icons.Outlined.Close, w(ctx, "cv.field.delete"), tint = Muted, modifier = Modifier.size(18.dp)) } }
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
    val score = remember(cv.toString()) { runCatching { CvJs.obj(ctx, "scoreCv", cv) }.getOrDefault(JSONObject()) }
    val risk = remember(cv.toString()) { runCatching { CvJs.obj(ctx, "atsRisk", cv) }.getOrDefault(JSONObject()) }
    val comp = remember(cv.toString()) { runCatching { CvJs.arr(ctx, "completeness", cv).objs() }.getOrDefault(emptyList()) }
    val two = remember(cv.toString()) { runCatching { CvJs.obj(ctx, "firstTwoLines", cv) }.getOrDefault(JSONObject()) }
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
                            val next = j.optJSONObject("cv") ?: j.optJSONObject("patch") ?: j
                            upd { cur ->
                                next.keys().forEach { k -> if (k != "error" && k != "ok") cur.put(k, next.get(k)) }
                                cur
                            }
                            form = null
                        }.onFailure { formErr = it.message }
                        formBusy = false
                    }
                }
                else -> Button({
                    formBusy = true; formErr = null
                    scope.launch {
                        runCatching { Backend.cvAskForm(cv, cv.optString("headline").ifBlank { cv.optString("jobPosting").take(80) }) }
                            .onSuccess { j ->
                                val f = j.optJSONObject("form") ?: j
                                if (f.optJSONArray("fields") == null || f.optJSONArray("fields")!!.length() == 0) {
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

private const val CV_SHEET_FALLBACK = """<!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><style>
@font-face{font-family:'Cairo';src:url('font/cairo.ttf') format('truetype');font-weight:400 700;}
html,body{margin:0;background:#ececf1;font-family:'Cairo',sans-serif}
.sheet{box-sizing:border-box;width:min(210mm,100%);min-height:297mm;margin:16px auto;background:#fff;color:#111;padding:22mm 18mm;box-shadow:0 18px 48px rgba(9,9,11,.18)}
h1{margin:0;font-size:28px;font-weight:700}
p{color:#444;font-size:15px;line-height:1.7}
</style></head><body><article class="sheet"><h1>CV</h1><p>تعذّر رسم السيرة من القالب. أعد فتح المعاينة.</p></article></body></html>"""

/** In-app document view of the website's cvToHtml — no nested scroll, no crash. */
@Composable private fun CvPdfView(cv: JSONObject) {
    val ctx = LocalContext.current
    val page = remember(cv.toString()) {
        val built = runCatching { CvJs.str(ctx, "cvToHtml", cv) }.getOrNull()?.takeIf { it.isNotBlank() }
        (built ?: CV_SHEET_FALLBACK) to (built == null)
    }
    AndroidView(factory = { c ->
        android.webkit.WebView(c).apply {
            settings.javaScriptEnabled = false
            settings.allowFileAccess = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            setBackgroundColor(android.graphics.Color.WHITE)
        }
    }, update = { it.loadDataWithBaseURL(if (page.second) "file:///android_res/" else null, page.first, "text/html", "utf-8", null) }, modifier = Modifier.fillMaxSize())
}

/* ---------------- A4 paper (kept for the print path's layout reference) ---------------- */
@Composable private fun CvPaper(cv: JSONObject) {
    val ctx = LocalContext.current; val ar = cv.optString("lang") != "en"
    val paper = Color.White; val ink = Color(0xFF111111); val sub = Color(0xFF555555)
    Box(Modifier.fillMaxSize().background(Raised).verticalScroll(rememberScrollState()).padding(16.dp)) {
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            Column(Modifier.fillMaxWidth().aspectRatio(1f / 1.414f, matchHeightConstraintsFirst = false).background(paper).padding(22.dp)) {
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

/** PDF via the web's own cvToHtml(), printed by the system (Save as PDF). */
fun exportPdf(ctx: Context, cv: JSONObject) {
    val html = runCatching { CvJs.str(ctx, "cvToHtml", cv) }.getOrNull() ?: return
    val name = runCatching { CvJs.str(ctx, "fileBase", cv) }.getOrDefault("CV")
    val wv = android.webkit.WebView(ctx)
    wv.webViewClient = object : android.webkit.WebViewClient() {
        override fun onPageFinished(v: android.webkit.WebView, url: String?) {
            (ctx.getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager).print(name, v.createPrintDocumentAdapter(name), android.print.PrintAttributes.Builder().setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4).build())
        }
        override fun onRenderProcessGone(view: android.webkit.WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
            view.destroy(); return true
        }
    }
    wv.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
}

/** Word via the web's own cvDocxXml() (same WordprocessingML as exportCvDocx), zipped here and shared. */
fun exportDocx(ctx: Context, cv: JSONObject) {
    val xml = runCatching { CvJs.str(ctx, "cvDocxXml", cv) }.getOrNull() ?: return
    val name = runCatching { CvJs.str(ctx, "fileBase", cv) }.getOrDefault("CV")
    val f = java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }.let { java.io.File(it, "$name.docx") }
    java.util.zip.ZipOutputStream(f.outputStream()).use { z ->
        fun put(n: String, t: String) { z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() }
        put("[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>")
        put("_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>")
        put("word/document.xml", xml) }
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
        .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), name))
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
        if (patch == null) {
            OutlinedTextField(raw, { raw = it }, Modifier.fillMaxWidth().heightIn(min = 160.dp), placeholder = { Text(w(ctx, "cv.import.ph")) }, shape = RoundedCornerShape(12.dp))
            Text(w(ctx, "cv.import.pdfNote"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
            Button({ if (raw.trim().length < 20) { err = w(ctx, "cv.import.errShort"); return@Button }; busy = true; err = null
                scope.launch { runCatching {
                    val ui = if (Lang.en) "English" else "Arabic"
                    val res = cvLite("${CvJs.const(ctx, "NAJE_CV_TRUTH")}\n\nحوّل نص السيرة التالي إلى JSON:\n{\"patch\":{...},\"confirm\":\"one-sentence summary in $ui of what was written, not invented\"}\n${CvJs.const(ctx, "CV_PATCH_SCHEMA")}\nExtract only what is written. Do not invent jobs, GPAs, or numbers. Leave missing fields out.\nThe confirm sentence must be in $ui. Field values stay in the user's own words.\n\nالنص:\n${raw.trim().take(12000)}")
                    val body = Regex("```(?:json)?\\s*([\\s\\S]*?)```").find(res)?.groupValues?.get(1) ?: res
                    val start = body.indexOf('{'); val end = body.lastIndexOf('}')
                    if (start < 0 || end <= start) error("shape")
                    val j = JSONObject(body.substring(start, end + 1))
                    patch = j.optJSONObject("patch") ?: j.takeIf { it.has("fullName") } ?: error("shape"); confirm = j.optString("confirm").ifBlank { w(ctx, "cv.import.defaultConfirm") }
                }.onFailure { err = w(ctx, if (it.message == "shape") "cv.import.errShape" else "cv.import.errConvert") }; busy = false } },
                Modifier.fillMaxWidth().padding(top = 14.dp).height(50.dp), enabled = !busy, shape = RoundedCornerShape(25.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) {
                if (busy) NajeThinking(22.dp) else Text(w(ctx, "cv.import.convert"), fontWeight = FontWeight.Bold) }
        } else {
            Text(confirm, color = Ink, fontSize = 15.sp)
            runCatching { CvJs.arr(ctx, "patchPreviewLines", patch!!).objs() }.getOrDefault(emptyList()).forEach { l ->
                Row(Modifier.padding(top = 8.dp)) { Text(l.optString("key"), color = Muted, fontSize = 13.sp, modifier = Modifier.width(96.dp)); Text(l.optString("value"), color = Ink, fontSize = 13.sp) } }
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ patch = null }, shape = RoundedCornerShape(24.dp)) { Text(w(ctx, "cv.import.reject")) }
                Button({ apply(CvJs.obj(ctx, "mergeCvPatch", cv, patch!!)) }, Modifier.weight(1f), shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(w(ctx, "cv.import.confirm"), fontWeight = FontWeight.Bold) } }
        }
    } }
}


/** §J «راجِع» step timeline before export. */
@Composable fun CvReview(onExport: () -> Unit, dismiss: () -> Unit) {
    val steps = if (Lang.en) listOf("Role & level", "Experience", "Education", "Skills", "Template", "Export")
        else listOf("الدور والمستوى", "الخبرة", "التعليم", "المهارات", "القالب", "التصدير")
    Column(Modifier.fillMaxWidth().tile(20.dp).padding(16.dp)) {
        Text(if (Lang.en) "Review" else "راجِع", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        steps.forEachIndexed { i, t ->
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(if (i < steps.lastIndex) Ink else Field), contentAlignment = Alignment.Center) {
                    if (i < steps.lastIndex) Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = Paper)
                    else Text("${i + 1}", color = Ink, fontSize = 11.sp) }
                Spacer(Modifier.width(10.dp)); Text(t, color = Ink, fontSize = 14.sp) } }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(dismiss, Modifier.weight(1f)) { Text(if (Lang.en) "Back" else "رجوع") }
            Button(onExport, Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
                Text(if (Lang.en) "Export" else "صدّر") } }
    }
}
