package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Learn with NAJE — notebooks grounded in the user's sources.
 * Wired to live `/v1/learn/`… (REQUESTS_AUDIT #84, DETAILS §23).
 */
@Composable fun LearnStudio(preview: Boolean) {
    val scope = rememberCoroutineScope()
    var notebooks by remember { mutableStateOf<List<JSONObject>>(if (preview) listOf(
        JSONObject().put("id", "demo").put("title", if (Lang.en) "Photosynthesis" else "التمثيل الضوئي").put("sourceCount", 3)
    ) else emptyList()) }
    var openId by remember { mutableStateOf<String?>(if (preview) "demo" else null) }
    var creating by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(!preview) }

    LaunchedEffect(Unit) {
        if (preview) return@LaunchedEffect
        loading = true
        runCatching { Backend.learnNotebooks() }.onSuccess { notebooks = it; err = null }
            .onFailure { err = humanErr(it) }
        loading = false
    }

    if (openId != null) {
        LearnNotebook(preview, openId!!, notebooks.firstOrNull { it.optString("id").ifBlank { it.optString("_id") } == openId }?.optString("title") ?: "")
        { openId = null; scope.launch { if (!preview) runCatching { notebooks = Backend.learnNotebooks() } } }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (Lang.en) "Your notebooks" else "دفاترك", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Text(if (Lang.en) "Answers cite your sources" else "الإجابات تستشهد بمصادرك", color = Muted, fontSize = 13.sp)
            }
            Button({ creating = true }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text(if (Lang.en) "New notebook" else "دفتر جديد")
            }
        }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp)) }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NajeThinking(28.dp) }
            notebooks.isEmpty() -> Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.MenuBook, null, Modifier.size(40.dp), tint = Muted)
                Text(if (Lang.en) "Start a notebook" else "ابدأ دفتراً", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                Text(if (Lang.en) "Add files, links, or pasted text — then ask." else "أضف ملفات أو روابط أو نصاً، بعدين اسأل.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
            else -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(notebooks, key = { it.optString("id").ifBlank { it.optString("_id") } }) { n ->
                    val id = n.optString("id").ifBlank { n.optString("_id") }
                    Row(Modifier.fillMaxWidth().tile(16.dp).clickable { openId = id }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Field), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.MenuBook, null, tint = Ink, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.optString("title").ifBlank { if (Lang.en) "Untitled" else "بدون عنوان" }, color = Ink, fontWeight = FontWeight.Medium)
                            val sc = n.optInt("sourceCount", n.optJSONArray("sources")?.length() ?: 0)
                            Text(if (Lang.en) "$sc sources" else "$sc مصادر", color = Muted, fontSize = 12.sp)
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Muted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
    if (creating) AlertDialog(
        onDismissRequest = { creating = false },
        title = { Text(if (Lang.en) "New notebook" else "دفتر جديد") },
        text = { OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), placeholder = { Text(if (Lang.en) "e.g. Midterm chapter 3" else "مثلًا: الفصل ٣") }, singleLine = true, shape = RoundedCornerShape(12.dp)) },
        confirmButton = {
            TextButton({
                val t = title.trim().ifBlank { if (Lang.en) "Untitled" else "بدون عنوان" }
                if (preview) { notebooks = notebooks + JSONObject().put("id", "p${notebooks.size}").put("title", t); openId = "p${notebooks.size}"; creating = false; title = "" }
                else scope.launch {
                    runCatching { Backend.learnCreate(t) }.onSuccess { j ->
                        val id = j.optString("id").ifBlank { j.optString("notebookId").ifBlank { j.optJSONObject("notebook")?.optString("id").orEmpty() } }
                        creating = false; title = ""; notebooks = runCatching { Backend.learnNotebooks() }.getOrDefault(notebooks)
                        if (id.isNotBlank()) openId = id
                    }.onFailure { err = humanErr(it) }
                }
            }) { Text(if (Lang.en) "Create" else "أنشئ") }
        },
        dismissButton = { TextButton({ creating = false }) { Text(if (Lang.en) "Cancel" else "إلغاء") } }
    )
}

@Composable private fun LearnNotebook(preview: Boolean, nid: String, title: String, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    var sourcesOnly by remember { mutableStateOf(true) }
    var sourceText by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<String?>(null) }
    var citations by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var block by remember { mutableStateOf<Pair<String, JSONObject>?>(null) } // naje-cards / naje-quiz
    var busy by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var sources by remember { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, if (Lang.en) "Back" else "رجوع") }
            Text(title.ifBlank { if (Lang.en) "Notebook" else "دفتر" }, Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        HorizontalDivider(color = Line.copy(alpha = .6f), thickness = 0.5.dp)

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            // Sources tray (DETAILS #251/#252)
            Text(if (Lang.en) "Sources" else "المصادر", color = Ink, fontWeight = FontWeight.SemiBold)
            Text(if (Lang.en) "Files, links, or pasted text" else "ملفات أو روابط أو نص ملصوق", color = Muted, fontSize = 12.sp)
            OutlinedTextField(sourceUrl, { sourceUrl = it }, Modifier.fillMaxWidth().padding(top = 8.dp), placeholder = { Text("https://…") }, singleLine = true, shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Outlined.Link, null) })
            OutlinedTextField(sourceText, { sourceText = it }, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 100.dp), placeholder = { Text(if (Lang.en) "Paste notes or a chapter…" else "الصق ملاحظات أو فصلاً…") }, shape = RoundedCornerShape(12.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    if (preview) { sources++; sourceText = ""; sourceUrl = ""; return@Button }
                    busy = "src"; err = null
                    scope.launch {
                        val body = JSONObject()
                        if (sourceUrl.isNotBlank()) body.put("url", sourceUrl.trim())
                        if (sourceText.isNotBlank()) body.put("text", sourceText.trim()).put("title", if (Lang.en) "Pasted text" else "نص ملصوق")
                        if (body.length() == 0) { err = if (Lang.en) "Add a link or some text" else "ضيف رابط أو نص"; busy = null; return@launch }
                        runCatching { Backend.learnAddSource(nid, body) }.onSuccess { sources++; sourceText = ""; sourceUrl = "" }
                            .onFailure { err = humanErr(it) }
                        busy = null
                    }
                }, enabled = busy == null, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
                    Text(if (Lang.en) "Add source" else "أضف مصدراً")
                }
                if (sources > 0) Text(if (Lang.en) "$sources added this session" else "$sources انضافوا بهالجلسة", color = Muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterVertically))
            }

            // From your sources only (DETAILS #254)
            Row(Modifier.padding(top = 16.dp).fillMaxWidth().tile(14.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (Lang.en) "From your sources only" else "من مصادرك فقط", color = Ink, fontSize = 14.sp)
                    Text(if (Lang.en) "On by default" else "مفعّل افتراضياً", color = Muted, fontSize = 12.sp)
                }
                Switch(sourcesOnly, { sourcesOnly = it }, colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = Paper))
            }

            // Ask
            Text(if (Lang.en) "Ask" else "اسأل", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp))
            OutlinedTextField(question, { question = it }, Modifier.fillMaxWidth().padding(top = 8.dp), placeholder = { Text(if (Lang.en) "What should I know for the exam?" else "شو لازم أعرف للامتحان؟") }, shape = RoundedCornerShape(12.dp), minLines = 2)
            Button({
                if (question.isBlank()) return@Button
                if (preview) {
                    answer = if (Lang.en) "Chloroplasts hold chlorophyll [1]. It absorbs red and blue light [2]." else "البلاستيدات الخضراء فيها الكلوروفيل [1]. بتمتص الضوء الأحمر والأزرق [2]."
                    citations = listOf(JSONObject().put("i", 1).put("passage", if (Lang.en) "Chlorophyll lives in chloroplasts." else "الكلوروفيل موجود في البلاستيدات."), JSONObject().put("i", 2).put("passage", if (Lang.en) "It absorbs red and blue wavelengths." else "بيمتص الأطوال الحمراء والزرقاء."))
                    return@Button
                }
                busy = "ask"; err = null; answer = null; citations = emptyList()
                scope.launch {
                    runCatching { Backend.learnAsk(nid, question.trim(), sourcesOnly) }.onSuccess { j ->
                        answer = j.optString("answer").ifBlank { j.optString("text").ifBlank { j.optString("reply") } }
                        val cites = j.optJSONArray("citations") ?: j.optJSONArray("sources") ?: j.optJSONArray("refs")
                        citations = if (cites != null) (0 until cites.length()).map { cites.getJSONObject(it) } else emptyList()
                    }.onFailure { err = humanErr(it) }
                    busy = null
                }
            }, Modifier.padding(top = 8.dp), enabled = busy == null && question.isNotBlank(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
                if (busy == "ask") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Paper)
                else Text(if (Lang.en) "Ask" else "اسأل")
            }

            answer?.let { a ->
                Text(a, color = Ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 14.dp).tile(14.dp).padding(14.dp))
                // Citations (DETAILS #253)
                citations.forEachIndexed { idx, c ->
                    var open by remember(c.toString()) { mutableStateOf(false) }
                    val i = c.optInt("i", c.optInt("index", idx + 1))
                    val passage = c.optString("passage").ifBlank { c.optString("text").ifBlank { c.optString("snippet") } }
                    Text("[$i] " + c.optString("title").ifBlank { if (Lang.en) "Source $i" else "مصدر $i" },
                        color = Muted, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { open = !open }.padding(6.dp))
                    if (open && passage.isNotBlank()) Text(passage, color = Ink, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp).tile(10.dp).padding(10.dp))
                }
            }

            // Study tools
            Text(if (Lang.en) "Study tools" else "أدوات الدراسة", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp))
            Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fun run(kind: String, call: suspend () -> JSONObject) {
                    if (preview) {
                        block = when (kind) {
                            "cards" -> "naje-cards" to JSONObject("""{"title":"Cards","cards":[{"front":"Chlorophyll?","back":"Green pigment"},{"front":"CO₂","back":"Carbon dioxide"}]}""")
                            else -> "naje-quiz" to JSONObject("""{"title":"Quiz","questions":[{"q":"Where does photosynthesis happen?","options":["Mitochondria","Chloroplasts","Nucleus"],"answer":1,"why":"Chlorophyll lives there."}]}""")
                        }
                        return
                    }
                    busy = kind; err = null
                    scope.launch {
                        runCatching { call() }.onSuccess { j ->
                            when (kind) {
                                "cards" -> {
                                    val cards = j.optJSONArray("cards") ?: j.optJSONArray("flashcards")
                                    if (cards != null) block = "naje-cards" to JSONObject().put("title", j.optString("title", if (Lang.en) "Flashcards" else "بطاقات")).put("cards", cards)
                                    else err = if (Lang.en) "No cards returned" else "ما رجعت بطاقات"
                                }
                                "quiz" -> {
                                    val qs = j.optJSONArray("questions") ?: j.optJSONArray("quiz")
                                    if (qs != null) block = "naje-quiz" to JSONObject().put("title", j.optString("title", if (Lang.en) "Quiz" else "اختبار")).put("questions", qs)
                                    else err = if (Lang.en) "No quiz returned" else "ما رجع اختبار"
                                }
                                "brief" -> answer = j.optString("briefing").ifBlank { j.optString("text").ifBlank { j.toString().take(800) } }
                            }
                        }.onFailure { err = humanErr(it) }
                        busy = null
                    }
                }
                AssistChip({ run("cards") { Backend.learnFlashcards(nid) } }, { Text(if (Lang.en) "Flashcards" else "بطاقات") }, leadingIcon = { Icon(Icons.Outlined.Style, null, Modifier.size(16.dp)) }, enabled = busy == null)
                AssistChip({ run("quiz") { Backend.learnQuiz(nid) } }, { Text(if (Lang.en) "Quiz" else "اختبار") }, leadingIcon = { Icon(Icons.Outlined.Quiz, null, Modifier.size(16.dp)) }, enabled = busy == null)
                AssistChip({ run("brief") { Backend.learnBriefing(nid) } }, { Text(if (Lang.en) "Briefing" else "إحاطة") }, leadingIcon = { Icon(Icons.Outlined.Article, null, Modifier.size(16.dp)) }, enabled = busy == null)
            }

            block?.let { (lang, j) ->
                Spacer(Modifier.height(12.dp))
                CompositionLocalProvider(LocalReply provides { }) { NajeBlock(lang, j.toString()) }
            }

            err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun humanErr(t: Throwable): String {
    val m = (t as? ApiError)?.message ?: t.message.orEmpty()
    // Prefer nested v1 message if present in raw — ApiError may already hold it
    return when {
        m.isBlank() -> if (Lang.en) "Something went wrong — try again" else "صار شي غلط — جرّب مرة ثانية"
        m.first().isDigit() || m.startsWith("Error") || m.contains("code", true) ->
            if (Lang.en) "That didn't work — try again" else "ما تم — جرّب مرة ثانية"
        else -> m
    }
}

