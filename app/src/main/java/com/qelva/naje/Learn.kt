package com.qelva.naje

import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Learn with NAJE — notebooks grounded in the user's sources.
 * Wired to live `/v1/learn/` endpoints (`src/api/learn.ts`).
 */
@Composable fun LearnStudio(preview: Boolean) = SystemFontTheme {
    val scope = rememberCoroutineScope()
    var notebooks by remember { mutableStateOf<List<JSONObject>>(if (preview) listOf(
        JSONObject().put("id", "demo").put("title", if (Lang.en) "Photosynthesis" else "التمثيل الضوئي").put("sources", 3)
    ) else emptyList()) }
    var openId by remember { mutableStateOf<String?>(if (preview) "demo" else null) }
    var creating by remember { mutableStateOf(false) }
    var creatingBusy by remember { mutableStateOf(false) }
    var showPaywall by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(!preview) }
    var reloadTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadTick) {
        if (preview) return@LaunchedEffect
        loading = true
        runCatching { Backend.learnNotebooks() }.onSuccess { notebooks = it; err = null }
            .onFailure {
                if ((it as? ApiError)?.code == 402) showPaywall = true
                err = humanErr(it)
            }
        loading = false
    }

    if (openId != null) {
        LearnNotebook(
            preview = preview,
            nid = openId!!,
            title = notebooks.firstOrNull { it.optString("id").ifBlank { it.optString("_id") } == openId }?.optString("title") ?: "",
            back = {
                openId = null
                if (!preview) reloadTick++
            },
        )
        return@SystemFontTheme
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // T-116: single floating header for Learn — drawer button as a flat circle.
            val learnOpenDrawer = LocalOpenDrawer.current
            Box(Modifier.floatingCircle().clickable { learnOpenDrawer?.invoke() }.semantics { contentDescription = if (Lang.en) "Open menu" else "القائمة الجانبية" }, contentAlignment = Alignment.Center) {
                Icon(LuPanelRight, null, Modifier.size(22.dp), tint = Ink)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (Lang.en) "My notebooks" else "دفاتري", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Text(if (Lang.en) "Source notebooks · cited answers · study tools" else "دفاتر مصادر · إجابات باقتباس · أدوات دراسة", color = Muted, fontSize = 13.sp)
            }
            Button({ creating = true }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text(if (Lang.en) "New notebook" else "دفتر جديد")
            }
        }
        err?.let {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton({ err = null; reloadTick++ }) { Text(if (Lang.en) "Retry" else "إعادة المحاولة") }
            }
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NajeThinking(28.dp) }
            notebooks.isEmpty() -> Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.MenuBook, null, Modifier.size(40.dp), tint = Muted)
                Text(if (Lang.en) "No notebooks yet — create one." else "ما في دفاتر بعد — أنشئ واحداً.", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                Text(if (Lang.en) "Add text, a link, or a file — then ask." else "أضف نصاً أو رابطاً أو ملفاً، بعدين اسأل.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
            else -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(notebooks, key = { i, n -> learnNotebookKey(n, i) }) { _, n ->
                    val id = n.optString("id").ifBlank { n.optString("_id") }
                    val sc = learnSourceCount(n)
                    Row(Modifier.fillMaxWidth().tile(16.dp).clickable { openId = id }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            val prog = (n.optDouble("progress", sc / 5.0).coerceIn(0.0, 1.0)).toFloat()
                            val ringTrack = Field; val ringInk = Ink
                            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                                drawCircle(color = ringTrack, radius = size.minDimension / 2)
                                drawArc(color = ringInk, startAngle = -90f, sweepAngle = 360f * prog, useCenter = false,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                                    size = size)
                            }
                            Icon(Icons.Outlined.MenuBook, null, tint = Ink, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.optString("title").ifBlank { if (Lang.en) "Untitled" else "بدون عنوان" }, color = Ink, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (Lang.en) "$sc sources" else "$sc مصادر", color = Muted, fontSize = 12.sp)
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Muted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
    if (creating) AlertDialog(
        onDismissRequest = { if (!creatingBusy) creating = false },
        title = { Text(if (Lang.en) "New notebook" else "دفتر جديد") },
        text = { OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), placeholder = { Text(if (Lang.en) "e.g. Midterm chapter 3" else "مثلًا: الفصل ٣") }, singleLine = true, shape = RoundedCornerShape(12.dp)) },
        confirmButton = {
            TextButton(enabled = !creatingBusy, onClick = {
                val t = title.trim().ifBlank { if (Lang.en) "Untitled" else "بدون عنوان" }
                if (preview) {
                    val nid = "p${notebooks.size}"
                    notebooks = listOf(JSONObject().put("id", nid).put("title", t).put("sources", 0)) + notebooks
                    openId = nid; creating = false; title = ""
                } else {
                    creatingBusy = true
                    scope.launch {
                        runCatching { Backend.learnCreate(t) }.onSuccess { j ->
                            val id = j.optString("id").ifBlank { j.optString("notebookId").ifBlank { j.optJSONObject("notebook")?.optString("id").orEmpty() } }
                            creating = false; title = ""; err = null
                            notebooks = runCatching { Backend.learnNotebooks() }.getOrDefault(listOf(j) + notebooks)
                            if (id.isNotBlank()) openId = id
                        }.onFailure {
                            if ((it as? ApiError)?.code == 402) showPaywall = true
                            err = humanErr(it)
                            creating = false
                        }
                        creatingBusy = false
                    }
                }
            }) {
                if (creatingBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text(if (Lang.en) "Create" else "أنشئ")
            }
        },
        dismissButton = { TextButton(enabled = !creatingBusy, onClick = { creating = false }) { Text(if (Lang.en) "Cancel" else "إلغاء") } }
    )
    NajeFeaturePaywallModal(
        isOpen = showPaywall,
        featureId = "learn",
        onClose = { showPaywall = false },
        onUpgrade = {
            showPaywall = false
            PayGate.show = true
        },
    )
}

/** Stable LazyColumn key: server id, falling back to the position so blank ids never collide. */
internal fun learnNotebookKey(n: JSONObject, index: Int): String =
    n.optString("id").ifBlank { n.optString("_id") }.ifBlank { "idx_$index" }

private fun learnSourceCount(n: JSONObject): Int {
    if (n.has("sources") && !n.isNull("sources")) {
        val raw = n.opt("sources")
        if (raw is Number) return raw.toInt()
        if (raw is JSONArray) return raw.length()
    }
    if (n.has("source_list")) n.optJSONArray("source_list")?.let { return it.length() }
    return n.optInt("sourceCount", 0)
}

@Composable private fun LearnNotebook(preview: Boolean, nid: String, title: String, back: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPaywall by remember { mutableStateOf(false) }
    var sourcesOnly by remember { mutableStateOf(true) }
    var sourceText by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    var sourceList by remember { mutableStateOf<List<JSONObject>>(if (preview) listOf(
        JSONObject().put("id", "src_1").put("title", if (Lang.en) "Chapter 3 notes" else "ملاحظات الفصل ٣").put("kind", "text")
    ) else emptyList()) }
    var loadingSources by remember { mutableStateOf(!preview) }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<String?>(null) }
    var audioUrl by remember { mutableStateOf<String?>(null) }
    var citations by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var history by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var block by remember { mutableStateOf<Pair<String, JSONObject>?>(null) } // naje-cards / naje-quiz
    var busy by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }

    fun refreshNotebook() {
        if (preview) return
        scope.launch {
            loadingSources = true
            runCatching { Backend.learnNotebook(nid) }.onSuccess { j ->
                val arr = j.optJSONArray("source_list") ?: j.optJSONArray("sources")
                sourceList = if (arr != null) (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } else emptyList()
            }.onFailure {
                if ((it as? ApiError)?.code == 402) showPaywall = true
                err = humanErr(it)
            }
            loadingSources = false
        }
    }

    LaunchedEffect(nid) { refreshNotebook() }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || preview) return@rememberLauncherForActivityResult
        busy = "file"; err = null
        scope.launch {
            runCatching {
                val cr = ctx.contentResolver
                val mime = cr.getType(uri) ?: "application/octet-stream"
                val meta = uriMeta(cr, uri, "document")
                val bytes = withContext(Dispatchers.IO) { readCapped(cr, uri, 15 * 1024 * 1024, meta.size) }
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val body = JSONObject()
                    .put("type", "file")
                    .put("title", meta.name)
                    .put("mime_type", mime)
                    .put("data", b64)
                Backend.learnAddSource(nid, body)
            }.onSuccess { added ->
                sourceList = sourceList + added
                refreshNotebook()
            }.onFailure {
                if ((it as? ApiError)?.code == 402) showPaywall = true
                err = if (it.message == "big") (if (Lang.en) "File is too large (max 15 MB)." else "الملف كبير جداً (الحد الأقصى ١٥ ميجابايت).") else humanErr(it)
            }
            busy = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            // T-116: one floating header row — drawer circle + back-to-notebooks circle, no divider bar.
            val nbOpenDrawer = LocalOpenDrawer.current
            Box(Modifier.floatingCircle().clickable { nbOpenDrawer?.invoke() }.semantics { contentDescription = if (Lang.en) "Open menu" else "القائمة الجانبية" }, contentAlignment = Alignment.Center) {
                Icon(LuPanelRight, null, Modifier.size(22.dp), tint = Ink)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.floatingCircle().clickable(onClick = back).semantics { contentDescription = if (Lang.en) "Back" else "رجوع" }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, Modifier.size(22.dp), tint = Ink)
            }
            Spacer(Modifier.width(12.dp))
            Text(title.ifBlank { if (Lang.en) "Notebook" else "دفتر" }, Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            // Sources tray
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (Lang.en) "Sources (${sourceList.size})" else "المصادر (${sourceList.size})", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(if (Lang.en) "Files, links, or pasted text" else "ملفات أو روابط أو نص ملصوق", color = Muted, fontSize = 12.sp)
                }
                if (loadingSources) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Ink)
            }

            if (sourceList.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sourceList.forEach { s ->
                        val sid = s.optString("id")
                        val sTitle = s.optString("title").ifBlank { s.optString("url").ifBlank { if (Lang.en) "Source" else "مصدر" } }
                        val sSummary = s.optString("summary")
                        Row(Modifier.fillMaxWidth().tile(12.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when (s.optString("kind")) {
                                    "url" -> Icons.Outlined.Link
                                    "text" -> Icons.Outlined.Article
                                    else -> Icons.Outlined.Description
                                },
                                null, Modifier.size(16.dp), tint = Muted,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(sTitle, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (sSummary.isNotBlank()) Text(sSummary, color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            if (sid.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        if (preview) { sourceList = sourceList.filterNot { it.optString("id") == sid }; return@IconButton }
                                        busy = "del_$sid"; err = null
                                        scope.launch {
                                            runCatching { Backend.learnDeleteSource(nid, sid) }
                                                .onSuccess { sourceList = sourceList.filterNot { it.optString("id") == sid } }
                                                .onFailure { err = humanErr(it) }
                                            busy = null
                                        }
                                    },
                                    enabled = busy == null,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, if (Lang.en) "Remove source" else "حذف المصدر", Modifier.size(16.dp), tint = Muted)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(sourceUrl, { sourceUrl = it }, Modifier.fillMaxWidth().padding(top = 8.dp), placeholder = { Text("https://…") }, singleLine = true, shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Outlined.Link, null) })
            OutlinedTextField(sourceText, { sourceText = it }, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 100.dp), placeholder = { Text(if (Lang.en) "Paste notes or a chapter…" else "الصق ملاحظات أو فصلاً…") }, shape = RoundedCornerShape(12.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button({
                    val u = sourceUrl.trim()
                    val t = sourceText.trim()
                    if (u.isBlank() && t.isBlank()) {
                        err = if (Lang.en) "Add a link, paste text, or upload a file." else "ضيف رابط أو نص أو ارفع ملف."
                        return@Button
                    }
                    if (u.isBlank() && t.length < 20) {
                        err = if (Lang.en) "Please paste at least 20 characters so NAJE can index the source." else "اكتب أو الصق ٢٠ حرفاً على الأقل حتى يقدر ناجي يقرأ المصدر."
                        return@Button
                    }
                    if (preview) {
                        sourceList = sourceList + JSONObject().put("id", "p_${sourceList.size}").put("title", u.ifBlank { t.take(40) }).put("kind", if (u.isNotBlank()) "url" else "text")
                        sourceText = ""; sourceUrl = ""; return@Button
                    }
                    busy = "src"; err = null
                    scope.launch {
                        runCatching {
                            if (u.isNotBlank()) {
                                val added = Backend.learnAddSource(nid, JSONObject().put("type", "url").put("url", u))
                                sourceList = sourceList + added
                                sourceUrl = ""
                            }
                            if (t.isNotBlank()) {
                                if (t.length < 20) throw IllegalArgumentException("empty_source")
                                val added = Backend.learnAddSource(nid, JSONObject().put("type", "text").put("text", t).put("title", t.lineSequence().firstOrNull()?.trim()?.take(60)?.ifBlank { null } ?: (if (Lang.en) "Pasted text" else "نص ملصوق")))
                                sourceList = sourceList + added
                                sourceText = ""
                            }
                        }.onSuccess {
                            refreshNotebook()
                        }.onFailure {
                            if ((it as? ApiError)?.code == 402) showPaywall = true
                            err = humanErr(it)
                        }
                        busy = null
                    }
                }, enabled = busy == null, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
                    if (busy == "src") CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Paper)
                    else Text(if (Lang.en) "Add source" else "أضف مصدراً")
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    enabled = busy == null,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (busy == "file") CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Ink)
                    else {
                        Icon(Icons.Outlined.AttachFile, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (Lang.en) "Upload file" else "رفع ملف")
                    }
                }
            }

            // Depth / grounding toggle
            Row(Modifier.padding(top = 16.dp).fillMaxWidth().tile(14.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (Lang.en) "Material only from your sources" else "المادة من مصادرك فقط", color = Ink, fontSize = 14.sp)
                    Text(if (Lang.en) "Answers stay grounded in your sources" else "الإجابات تبقى مربوطة بمصادرك", color = Muted, fontSize = 12.sp)
                }
                Switch(sourcesOnly, { sourcesOnly = it }, colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = Paper))
            }

            // Ask
            Text(if (Lang.en) "Ask your notebook" else "اسأل دفترك", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp))
            OutlinedTextField(question, { question = it }, Modifier.fillMaxWidth().padding(top = 8.dp), placeholder = { Text(if (Lang.en) "Ask anything about this notebook’s sources…" else "اسأل أي شي عن مصادر هالدفتر…") }, shape = RoundedCornerShape(12.dp), minLines = 2)
            Button({
                val q = question.trim()
                if (q.isBlank()) return@Button
                if (preview) {
                    answer = if (Lang.en) "Chloroplasts hold chlorophyll [S1.1]. It absorbs red and blue light [S1.2]." else "البلاستيدات الخضراء فيها الكلوروفيل [S1.1]. بتمتص الضوء الأحمر والأزرق [S1.2]."
                    citations = listOf(
                        JSONObject().put("ref", "S1.1").put("title", if (Lang.en) "Chapter 3" else "الفصل ٣").put("quote", if (Lang.en) "Chlorophyll lives in chloroplasts." else "الكلوروفيل موجود في البلاستيدات."),
                        JSONObject().put("ref", "S1.2").put("title", if (Lang.en) "Chapter 3" else "الفصل ٣").put("quote", if (Lang.en) "It absorbs red and blue wavelengths." else "بيمتص الأطوال الحمراء والزرقاء."),
                    )
                    return@Button
                }
                if (sourceList.isEmpty()) {
                    err = if (Lang.en) "Add at least one source first." else "أضف مصدراً واحداً على الأقل أولاً."
                    return@Button
                }
                busy = "ask"; err = null; answer = null; audioUrl = null; citations = emptyList()
                scope.launch {
                    val histArr = JSONArray().apply {
                        history.takeLast(8).forEach { (r, c) -> put(JSONObject().put("role", r).put("content", c.take(2000))) }
                    }
                    runCatching { Backend.learnAsk(nid, q, sourcesOnly, histArr) }.onSuccess { j ->
                        val ans = j.optString("answer").ifBlank { j.optString("text").ifBlank { j.optString("reply") } }
                        answer = ans
                        if (ans.isNotBlank()) history = (history + ("user" to q) + ("assistant" to ans)).takeLast(12)
                        val cites = j.optJSONArray("citations") ?: j.optJSONArray("sources") ?: j.optJSONArray("refs")
                        citations = if (cites != null) (0 until cites.length()).mapNotNull { cites.optJSONObject(it) } else emptyList()
                    }.onFailure {
                        if ((it as? ApiError)?.code == 402) showPaywall = true
                        err = humanErr(it)
                    }
                    busy = null
                }
            }, Modifier.padding(top = 8.dp), enabled = busy == null && question.isNotBlank(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
                if (busy == "ask") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Paper)
                else Text(if (Lang.en) "Ask" else "اسأل")
            }

            audioUrl?.let { u ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp).tile(12.dp).clickable {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                    }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Headphones, null, Modifier.size(20.dp), tint = Ink)
                    Spacer(Modifier.width(10.dp))
                    Text(if (Lang.en) "Play audio overview (MP3)" else "تشغيل النظرة الصوتية (MP3)", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.OpenInNew, null, Modifier.size(16.dp), tint = Muted)
                }
            }

            answer?.let { a ->
                Text(a, color = Ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).tile(14.dp).padding(14.dp))
                citations.forEachIndexed { idx, c ->
                    var open by remember(c.toString()) { mutableStateOf(false) }
                    val refTag = c.optString("ref").ifBlank { "${c.optInt("i", c.optInt("index", idx + 1))}" }
                    val passage = c.optString("quote").ifBlank { c.optString("passage").ifBlank { c.optString("text").ifBlank { c.optString("snippet") } } }
                    Text("[$refTag] " + c.optString("title").ifBlank { if (Lang.en) "Source ${idx + 1}" else "مصدر ${idx + 1}" },
                        color = Muted, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { open = !open }.padding(6.dp))
                    if (open && passage.isNotBlank()) Text(passage, color = Ink, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp).tile(10.dp).padding(10.dp))
                }
            }

            // Study tools — exact routes implemented in src/api/learn.ts
            Text(if (Lang.en) "Study tools" else "أدوات الدراسة", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp))
            Text(if (Lang.en) "Grounded in your sources only" else "من مصادرك فقط", color = Muted, fontSize = 12.sp)
            Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                data class Tool(val id: String, val ar: String, val en: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
                val tools = listOf(
                    Tool("flashcards", "بطاقات حفظ", "Flashcards", Icons.Outlined.Style),
                    Tool("quiz", "اختبار", "Quiz", Icons.Outlined.Quiz),
                    Tool("guide", "دليل دراسة", "Study guide", Icons.Outlined.MenuBook),
                    Tool("mindmap", "خريطة ذهنية", "Mind map", Icons.Outlined.AccountTree),
                    Tool("timeline", "خط زمني", "Timeline", Icons.Outlined.Timeline),
                    Tool("faq", "أسئلة شائعة", "FAQ", Icons.Outlined.HelpOutline),
                    Tool("audio-overview", "نظرة صوتية", "Audio overview", Icons.Outlined.Headphones),
                )
                fun run(kind: String) {
                    if (preview) {
                        block = when (kind) {
                            "flashcards" -> "naje-cards" to JSONObject("""{"title":"Cards","cards":[{"front":"Chlorophyll?","back":"Green pigment"},{"front":"CO₂","back":"Carbon dioxide"}]}""")
                            "quiz" -> "naje-quiz" to JSONObject("""{"title":"Quiz","questions":[{"q":"Where does photosynthesis happen?","options":["Mitochondria","Chloroplasts","Nucleus"],"answer":1,"why":"Chlorophyll lives there."}]}""")
                            else -> "naje-cards" to JSONObject().put("title", kind).put("cards", JSONArray().put(JSONObject().put("front", kind).put("back", "sample")))
                        }
                        return
                    }
                    if (sourceList.isEmpty()) {
                        err = if (Lang.en) "Add at least one source first." else "أضف مصدراً واحداً على الأقل أولاً."
                        return
                    }
                    busy = kind; err = null; block = null; audioUrl = null
                    scope.launch {
                        val extra = JSONObject().apply {
                            when (kind) {
                                "flashcards" -> put("count", 16)
                                "quiz" -> put("count", 8).put("difficulty", "medium")
                                "faq" -> put("count", 10)
                                "audio-overview" -> put("minutes", 4).put("language", if (Lang.en) "en" else "ar")
                            }
                        }
                        runCatching { Backend.learnTool(nid, kind, extra) }.onSuccess { j ->
                            when (kind) {
                                "flashcards" -> {
                                    val cards = j.optJSONArray("cards") ?: j.optJSONArray("flashcards")
                                    if (cards != null && cards.length() > 0) {
                                        block = "naje-cards" to JSONObject().put("title", j.optString("title").ifBlank { if (Lang.en) "Flashcards" else "بطاقات حفظ" }).put("cards", cards)
                                    } else err = if (Lang.en) "No cards returned" else "ما رجعت بطاقات"
                                }
                                "quiz" -> {
                                    val rawQs = j.optJSONArray("questions") ?: j.optJSONArray("quiz")
                                    if (rawQs != null && rawQs.length() > 0) {
                                        val norm = JSONArray()
                                        for (k in 0 until rawQs.length()) {
                                            val o = rawQs.optJSONObject(k) ?: continue
                                            val qText = o.optString("q").ifBlank { o.optString("question") }
                                            val ansIdx = if (o.has("answer")) o.optInt("answer", 0) else o.optInt("answer_index", 0)
                                            val whyText = o.optString("why").ifBlank { o.optString("explanation") }
                                            norm.put(JSONObject()
                                                .put("q", qText)
                                                .put("options", o.optJSONArray("options") ?: JSONArray())
                                                .put("answer", ansIdx)
                                                .put("why", whyText))
                                        }
                                        block = "naje-quiz" to JSONObject().put("title", j.optString("title").ifBlank { if (Lang.en) "Quiz" else "اختبار" }).put("questions", norm)
                                    } else err = if (Lang.en) "No quiz returned" else "ما رجع اختبار"
                                }
                                "audio-overview" -> {
                                    val u = j.optString("url").takeIf { it.startsWith("http") }
                                    audioUrl = u
                                    val scriptArr = j.optJSONArray("script")
                                    val script = if (scriptArr != null) {
                                        (0 until scriptArr.length()).joinToString("\n\n") { scriptArr.optString(it) }.trim()
                                    } else {
                                        j.optString("script").ifBlank { j.optString("text") }
                                    }
                                    answer = script.ifBlank { if (Lang.en) "Audio overview is ready above." else "النظرة الصوتية جاهزة بالأعلى." }
                                }
                                "guide" -> answer = formatStudyGuide(j)
                                "mindmap" -> answer = formatMindMap(j)
                                "timeline" -> answer = formatTimeline(j)
                                "faq" -> answer = formatFaq(j)
                                else -> answer = j.optString("text").ifBlank { j.optString("markdown").ifBlank { j.optString("summary") } }
                            }
                        }.onFailure {
                            if ((it as? ApiError)?.code == 402) showPaywall = true
                            err = humanErr(it)
                        }
                        busy = null
                    }
                }
                tools.forEach { t ->
                    AssistChip(
                        onClick = { run(t.id) },
                        label = { Text(if (Lang.en) t.en else t.ar) },
                        leadingIcon = {
                            if (busy == t.id) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Ink)
                            else Icon(t.icon, null, Modifier.size(16.dp))
                        },
                        enabled = busy == null,
                    )
                }
            }

            block?.let { (lang, j) ->
                Spacer(Modifier.height(12.dp))
                CompositionLocalProvider(LocalReply provides { }) { NajeBlock(lang, j.toString()) }
            }

            err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
            Spacer(Modifier.height(24.dp))
        }
    }
    NajeFeaturePaywallModal(
        isOpen = showPaywall,
        featureId = "learn",
        onClose = { showPaywall = false },
        onUpgrade = {
            showPaywall = false
            PayGate.show = true
        },
    )
}

private fun formatStudyGuide(j: JSONObject): String = buildString {
    val t = j.optString("title")
    if (t.isNotBlank()) appendLine(t).appendLine()
    val ov = j.optString("overview")
    if (ov.isNotBlank()) appendLine(ov).appendLine()
    val concepts = j.optJSONArray("key_concepts")
    if (concepts != null && concepts.length() > 0) {
        appendLine(if (Lang.en) "Key Concepts:" else "المفاهيم الأساسية:")
        for (i in 0 until concepts.length()) {
            val c = concepts.optJSONObject(i) ?: continue
            val term = c.optString("term")
            val exp = c.optString("explanation")
            if (term.isNotBlank()) appendLine("• $term: $exp")
        }
        appendLine()
    }
    val secs = j.optJSONArray("sections")
    if (secs != null && secs.length() > 0) {
        for (i in 0 until secs.length()) {
            val s = secs.optJSONObject(i) ?: continue
            val h = s.optString("heading")
            if (h.isNotBlank()) appendLine(h)
            val pts = s.optJSONArray("points")
            if (pts != null) for (k in 0 until pts.length()) appendLine("  - ${pts.optString(k)}")
            appendLine()
        }
    }
    val qs = j.optJSONArray("questions_to_think_about")
    if (qs != null && qs.length() > 0) {
        appendLine(if (Lang.en) "Questions to think about:" else "أسئلة للتفكير:")
        for (i in 0 until qs.length()) appendLine("${i + 1}. ${qs.optString(i)}")
    }
}.trim().ifBlank { j.optString("text").ifBlank { j.optString("markdown") } }

private fun formatMindMap(j: JSONObject): String {
    val root = j.optJSONObject("root") ?: return j.optString("text")
    val sb = StringBuilder()
    fun walk(node: JSONObject, depth: Int) {
        val label = node.optString("label").ifBlank { node.optString("title") }
        if (label.isNotBlank()) {
            val prefix = if (depth == 0) "• " else "  ".repeat(depth) + "└─ "
            sb.appendLine(prefix + label)
        }
        val ch = node.optJSONArray("children") ?: return
        for (i in 0 until ch.length()) {
            ch.optJSONObject(i)?.let { walk(it, depth + 1) }
        }
    }
    walk(root, 0)
    return sb.toString().trim()
}

private fun formatTimeline(j: JSONObject): String {
    val events = j.optJSONArray("events") ?: return j.optString("text")
    if (events.length() == 0) return if (Lang.en) "No dated events found in these sources." else "ما في أحداث مؤرّخة بهالمصادر."
    return (0 until events.length()).mapNotNull { i ->
        val e = events.optJSONObject(i) ?: return@mapNotNull null
        val date = e.optString("date")
        val title = e.optString("title")
        val detail = e.optString("detail")
        buildString {
            if (date.isNotBlank()) append("[$date] ")
            append(title)
            if (detail.isNotBlank()) append("\n").append(detail)
        }.trim()
    }.joinToString("\n\n")
}

private fun formatFaq(j: JSONObject): String {
    val arr = j.optJSONArray("faq") ?: return j.optString("text")
    val qPrefix = if (Lang.en) "Q: " else "س: "
    val aPrefix = if (Lang.en) "A: " else "ج: "
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val q = o.optString("q").ifBlank { o.optString("question") }
        val a = o.optString("a").ifBlank { o.optString("answer") }
        if (q.isBlank() && a.isBlank()) null else "$qPrefix$q\n$aPrefix$a"
    }.joinToString("\n\n")
}

private fun humanErr(t: Throwable): String {
    val api = t as? ApiError
    val m = api?.message ?: t.message.orEmpty()
    val low = m.lowercase()
    return when {
        "no_sources" in low || "at least one source" in low ->
            if (Lang.en) "Add at least one source first." else "أضف مصدراً واحداً على الأقل أولاً."
        "empty_source" in low || "no readable text" in low ->
            if (Lang.en) "No readable text found in this source (needs at least 20 characters)." else "ما لقينا نص مقروء بهالمصدر (يلزم ٢٠ حرفاً على الأقل)."
        api?.code == 401 ->
            if (Lang.en) "Please sign in again." else "يرجى تسجيل الدخول مجدداً."
        api?.code == 402 ->
            if (Lang.en) "Not enough points — please top up." else "رصيد النقاط غير كافٍ — يرجى الشحن."
        api?.code == 404 ->
            if (Lang.en) "Notebook or resource not found." else "الدفتر أو المورد غير موجود."
        m.isBlank() ->
            if (Lang.en) "Something went wrong — try again" else "صار شي غلط — جرّب مرة ثانية"
        m.first().isDigit() || m.startsWith("Error") ->
            if (Lang.en) "That didn't work — try again" else "ما تم — جرّب مرة ثانية"
        else -> m
    }
}
