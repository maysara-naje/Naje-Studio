package com.qelva.naje

import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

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
    fun set(next: JSONObject) { undo.addLast(cv.toString()); if (undo.size > 40) undo.removeFirst(); cv = next; if (!preview) prefs.edit().putString(KEY, next.toString()).apply() }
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
    var lastScore by remember { mutableStateOf(0) }
    val score = remember(cv.toString()) { runCatching { CvJs.obj(ctx, "scoreCv", cv).optInt("score") }.getOrNull() ?: lastScore }.also { lastScore = it }
    val turns = remember { androidx.compose.runtime.mutableStateListOf(CvTurn("naje", if (Lang.en) CV_WELCOME_EN else CV_WELCOME_AR)) }
    var draft by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    val list = rememberScrollState()
    fun sendCv() {
        val text = draft.trim(); if (text.isBlank() || thinking) return
        draft = ""; thinking = true; turns.add(CvTurn("user", text))
        scope.launch {
            val raw = runCatching { cvLite(cvControlPrompt(ctx, cv, text)) }.getOrNull().orEmpty()
            val fence = Regex("```json\\s*([\\s\\S]*?)```").find(raw)
            val ctrl = fence?.groupValues?.getOrNull(1)?.let { runCatching { JSONObject(it) }.getOrNull() }
            ctrl?.optJSONObject("patch")?.let { patch ->
                // Apply onto a copy, keep only fields whose type matches the existing CV, and drop the patch if the CV can no longer be scored (that is what showed 0%).
                val cand = JSONObject(cv.toString()); val keys = patch.keys()
                while (keys.hasNext()) { val k = keys.next(); if (patch.isNull(k)) continue; val v = patch.get(k); val old = cand.opt(k)
                    val same = old == null || old == JSONObject.NULL || (v is org.json.JSONArray && old is org.json.JSONArray) || (v is JSONObject && old is JSONObject) || (v is String && old is String) || (v !is org.json.JSONArray && v !is JSONObject && old !is org.json.JSONArray && old !is JSONObject)
                    if (!same) continue
                    if (v is org.json.JSONArray) for (i in 0 until v.length()) (v.optJSONObject(i))?.let { o -> if (o.optString("id").isBlank()) o.put("id", "ai" + System.nanoTime() + i) }
                    cand.put(k, v) }
                if (runCatching { CvJs.obj(ctx, "scoreCv", cand) }.isSuccess) set(cand)
            }
            val shown = raw.replace(fence?.value.orEmpty(), "").trim().ifBlank { if (ctrl != null) (if (Lang.en) "Updated the CV." else "تم تحديث السيرة.") else raw.ifBlank { if (Lang.en) "Could not reach Naje." else "ما وصل رد من ناجي." } }
            turns.add(CvTurn("naje", shown))
            if (ctrl?.optBoolean("generatePdf") == true) exportPdf(ctx, cv)
            thinking = false
        }
    }
    Column(Modifier.fillMaxSize().background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF0C0D12) else androidx.compose.ui.graphics.Color.White)) {
        CvWebHeader(score, cv.optString("fullName"), pane, { pane = it; coach = false }, { exportPdf(ctx, cv) }, { exportDocx(ctx, cv) })
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (pane) {
                "details" -> if (coach) CvCoach(cv, ::upd, { coach = false }) else Box(Modifier.fillMaxSize()) {
                    CvBuild(cv, ::upd, busy, ::polish)
                    Text(if (Lang.en) "Coach" else "المدرّب", Modifier.align(Alignment.BottomEnd).padding(16.dp).clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Color(0xFF059669)).clickable { coach = true }.padding(horizontal = 14.dp, vertical = 8.dp), color = androidx.compose.ui.graphics.Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                "preview" -> CvPdfView(cv)
                else -> Column(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).verticalScroll(list).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        turns.forEach { turn ->
                            val mine = turn.role == "user"
                            Text(turn.text, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (!mine) androidx.compose.ui.graphics.Color.Transparent else if (IsDark) androidx.compose.ui.graphics.Color(0xFF181A20) else androidx.compose.ui.graphics.Color(0xFFF4F4F5)).padding(12.dp), color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                        if (thinking) Text(if (Lang.en) "Writing the CV…" else "يكتب السيرة…", color = androidx.compose.ui.graphics.Color(0xFF059669), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth().padding(10.dp).najeGlass(22.dp, 6.dp).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.text.BasicTextField(draft, { draft = it }, Modifier.weight(1f).padding(vertical = 8.dp), textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 15.sp), cursorBrush = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color(0xFF059669)))
                        if (draft.isEmpty()) { /* placeholder drawn by empty check below */ }
                        Box(Modifier.size(34.dp).clip(CircleShape).background(if (draft.isNotBlank()) androidx.compose.ui.graphics.Color(0xFF059669) else W.zinc300).clickable(enabled = draft.isNotBlank() && !thinking, onClick = ::sendCv), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.ArrowUpward, if (Lang.en) "Send" else "إرسال", Modifier.size(16.dp), tint = androidx.compose.ui.graphics.Color.White)
                        }
                    }
                }
            }
        }
        toast?.let { m -> LaunchedEffect(m) { kotlinx.coroutines.delay(2600); toast = null }; Text(m, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = Ink, fontSize = 12.sp) }
    }
    if (importing) CvImport(cv, { importing = false }) { set(it); importing = false }
}

/* ---------------- Website NajeCvChat shell ---------------- */
private data class CvTurn(val role: String, val text: String)
private const val CV_WELCOME_AR = "أهلاً بك في Naje CV. اكتب مسماك وخبراتك أو اطلب سيرة كاملة، وأجهّزها لك. من التفاصيل تضيف بياناتك، ومن الرؤية تشوف الورقة وتحمّل PDF."
private const val CV_WELCOME_EN = "Welcome to Naje CV. Tell me the role and your experience, or ask for a full CV. Details is where you edit, Preview is the page and the PDF."

private fun cvControlPrompt(ctx: Context, cv: JSONObject, text: String): String {
    val facts = runCatching { CvJs.str(ctx, "cvFactsForPrompt", cv) }.getOrDefault(cv.toString().take(4000))
    return """أنت ناجي CV. حدّث السيرة من رسالة المستخدم فقط، ولا تخترع جهات أو أرقاماً لم تُذكر.
الحالة:
$facts
إن كان في تحديث، اختم الرد ببلوك json واحد فيه patch للحقول التي تغيّرت وgeneratePdf إذا طلب الملف.
حقول patch المسموحة بأسمائها الحرفية: fullName, headline, summary, targetRole, email, phone, city, country, linkedin, portfolio, skills (نص مفصول بفواصل), experiences [{title,company,city,start,end,current,bullets (نص، كل بلت بسطر)}], education [{school,degreeLevel,field,year}], languages [{name,level}]. المصفوفات تُستبدل كاملة، فأعد الموجود مع التعديل. لا تضع حقولاً غير مذكورة.
```json
{"updatedSection":"...","generatePdf":false,"patch":{}}
```
الرسالة:
$text"""
}

@Composable private fun CvWebHeader(score: Int, name: String, pane: String, onPane: (String) -> Unit, onPdf: () -> Unit, onWord: () -> Unit) {
    val emerald = androidx.compose.ui.graphics.Color(0xFF059669)
    Column(Modifier.fillMaxWidth().background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF111318) else androidx.compose.ui.graphics.Color.White)) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(androidx.compose.ui.graphics.Color.White).border(1.dp, emerald.copy(alpha = .32f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Description, null, Modifier.size(14.dp), tint = emerald) }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Naje CV", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text("$score%", Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(emerald.copy(alpha = .12f)).padding(horizontal = 6.dp, vertical = 1.dp), color = emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Text(name.ifBlank { if (Lang.en) "CV assistant" else "مساعد السيرة" }, color = Muted, fontSize = 10.sp, maxLines = 1)
            }
            Text("PDF", Modifier.clip(RoundedCornerShape(8.dp)).background(emerald).clickable(onClick = onPdf).padding(horizontal = 10.dp, vertical = 6.dp), color = androidx.compose.ui.graphics.Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Text("Word", Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, Line, RoundedCornerShape(8.dp)).clickable(onClick = onWord).padding(horizontal = 8.dp, vertical = 6.dp), color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF18181B) else androidx.compose.ui.graphics.Color(0xFFF4F4F5)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf("chat" to (if (Lang.en) "Chat" else "الدردشة"), "details" to (if (Lang.en) "Details" else "التفاصيل"), "preview" to (if (Lang.en) "Preview" else "الرؤية")).forEach { (id, label) ->
                val on = pane == id
                val icon = when (id) { "details" -> LuPlus; "preview" -> LuEye; else -> LuMessageSquare }
                Row(Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(9.dp)).background(if (on) (if (IsDark) androidx.compose.ui.graphics.Color(0xFF27272A) else androidx.compose.ui.graphics.Color.White) else androidx.compose.ui.graphics.Color.Transparent).clickable { onPane(id) }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, Modifier.size(13.dp), tint = if (on) emerald else Muted)
                    Spacer(Modifier.width(4.dp))
                    Text(label, color = if (on) emerald else Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
