package com.qelva.naje

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Settings state of one web chat (mirrors Chat.tsx + *ChatPanel.tsx). */
class GenSettings {
    var textTier by mutableStateOf("core"); var grounding by mutableStateOf(false)
    var imageModel by mutableStateOf("spectra"); var imageQuality by mutableStateOf("standard"); var imagePreset by mutableStateOf(""); var aspect by mutableStateOf("1:1")
    var videoModel by mutableStateOf("veo"); var videoRes by mutableStateOf("720p"); var videoDur by mutableStateOf("8"); var videoAspect by mutableStateOf("16:9")
    var voiceMode by mutableStateOf("single"); var voiceTier by mutableStateOf("core"); var voice by mutableStateOf("Kore"); var spk1 by mutableStateOf("Puck"); var spk2 by mutableStateOf("Kore")
    var spk1Name by mutableStateOf("أحمد"); var spk2Name by mutableStateOf("سارة"); var delivery by mutableStateOf("default")
    var uiTier by mutableStateOf("core"); var uiMode by mutableStateOf("build")
    var docFormat by mutableStateOf("deck"); var slides by mutableStateOf("8"); var pages by mutableStateOf("5")
    fun summary(type: String): List<Pair<String, Boolean>> = when (type) {
        "image" -> listOf(modelLabel(type) to true, (IMAGE_PRESETS.firstOrNull { it.id == imagePreset && it.id.isNotEmpty() }?.label ?: aspect) to false, IMAGE_QUALITY.first { it.id == imageQuality }.label to false)
        "video" -> listOf(modelLabel(type) to true, videoRes to false, "${videoDur} ث" to false, videoAspect to false)
        "voice" -> listOf(modelLabel(type) to true, (if (voiceMode == "dual") "$spk1Name و$spk2Name" else VOICES.firstOrNull { it.id == voice }?.ar ?: voice) to false, DELIVERY.first { it.id == delivery }.label to false)
        "ui" -> listOf(modelLabel(type) to true, (if (uiMode == "plan") "تخطيط" else "بناء") to false)
        "document" -> listOf(modelLabel(type) to true, DOC_FORMATS.first { it.id == docFormat }.label to false) + (if (docFormat == "deck") listOf("$slides شرائح" to false) else if (docFormat in listOf("pdf_doc", "docx")) listOf("$pages صفحات" to false) else emptyList())
        else -> emptyList() }
    fun modelLabel(type: String) = when (type) {
        "image" -> IMAGE_MODELS.first { it.id == imageModel }.label; "video" -> VIDEO_MODELS.first { it.id == videoModel }.label
        "voice" -> VOICE_TIERS.first { it.id == voiceTier }.label; "ui", "document" -> TEXT_TIERS.first { it.id == uiTier }.label; else -> TEXT_TIERS.first { it.id == textTier }.label }
    fun body(type: String, prompt: String, chatId: String?, history: JSONArray, files: JSONArray) = JSONObject().put("chatId", chatId).put("prompt", prompt).put("type", type)
        .put("history", history).put("files", files).put("enableSearchGrounding", type == "text" && grounding).put("textRiskAcknowledged", false).apply {
            when (type) {
                "text" -> { put("model", textTier); put("config", JSONObject().put("aspectRatio", aspect).put("quality", imageQuality)) }
                "ui" -> { put("model", uiTier); put("mode", uiMode); put("config", JSONObject().put("aspectRatio", aspect).put("quality", imageQuality)) }
                "image" -> { val ar = IMAGE_PRESETS.firstOrNull { it.id == imagePreset && it.id.isNotEmpty() }?.hint ?: aspect
                    put("model", imageModel); put("preset", imagePreset); put("config", JSONObject().put("aspectRatio", ar).put("quality", imageQuality).put("preset", imagePreset)) }
                "video" -> { put("model", videoModel); put("config", JSONObject().put("aspectRatio", if (videoAspect == "9:16") "9:16" else "16:9").put("resolution", videoRes)); put("duration", videoDur) }
                "voice" -> { put("voiceMode", voiceMode); put("voiceTier", voiceTier); put("selectedVoice", voice); put("speaker1Voice", spk1); put("speaker2Voice", spk2)
                    put("speaker1Name", spk1Name); put("speaker2Name", spk2Name); put("deliveryStyle", delivery) }
            } }
}

/** Main chat = web /chat/:id: typed chats (text/image/video/voice/ui) through /api/generate. */
@Composable
fun WebChatScreen(preview: Boolean, type: String, draft: String = "", sample: List<Msg> = emptyList(), chatIdIn: String? = null, onType: (String) -> Unit, onNewChat: (String, String) -> Unit = { _, _ -> }, openSettingsInitially: Boolean = false, st: GenSettings = remember { GenSettings() }) {
    val ctx = LocalContext.current; val haptic = LocalHapticFeedback.current
    var remoteId by remember { mutableStateOf(chatIdIn) }
    val msgs = remember { mutableStateListOf<Msg>().apply { addAll(sample) } }
    var loading by remember { mutableStateOf(chatIdIn != null && !preview) }
    var input by remember { mutableStateOf(draft) }; var busy by remember { mutableStateOf(false) }; var activity by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(openSettingsInitially) }; var showModels by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope(); val list = rememberLazyListState()
    LaunchedEffect(msgs.size, msgs.lastOrNull()?.text?.length) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1) }
    LaunchedEffect(chatIdIn) { val id = chatIdIn ?: return@LaunchedEffect; if (preview) return@LaunchedEffect
        runCatching { Backend.remoteMessages(id) }.onSuccess { r -> msgs.addAll(r.map { m -> Msg(if (m.optString("role") == "user") "user" else "assistant", m.optString("content"), media = findMedia(m)) }) }
            .onFailure { msgs.add(Msg("assistant", "ما قدرنا نحمّل المحادثة: ${it.message}", "error")) }; loading = false }

    val files = remember { mutableStateListOf<JSONObject>().apply { if (preview && PreviewFlags.screen == "attach") add(JSONObject().put("name", "مبيعات-الربع-الثالث.xlsx")) } }
    var editSrc by remember { mutableStateOf<String?>(null) }; var mask by remember { mutableStateOf<String?>(null) }
    var versions by remember { mutableStateOf(preview && PreviewFlags.screen == "versions") }
    var paywall by remember { mutableStateOf(preview && PreviewFlags.screen == "paywall") }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { u -> runCatching { val cr = ctx.contentResolver; val bytes = cr.openInputStream(u)!!.use { it.readBytes() }
            require(bytes.size < 15_000_000) { "الملف كبير" }
            val name = cr.query(u, null, null, null, null)?.use { c -> c.moveToFirst(); c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) } ?: "file"
            files.add(JSONObject().put("name", name).put("mimeType", cr.getType(u) ?: "application/octet-stream").put("data", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))) }
            .onFailure { android.widget.Toast.makeText(ctx, "ما قدرنا نرفق الملف", android.widget.Toast.LENGTH_SHORT).show() } } }
    fun send(t0: String, resend: Boolean = false) {
        val t = t0.trim(); if (t.isEmpty() || busy) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val src = editSrc; val sentMask = mask; editSrc = null; mask = null
        val sentFiles = JSONArray().apply { src?.let { put(JSONObject().put("name", "source_image.png").put("data", it).put("mimeType", "image/png")) }; files.forEach { put(it) } }; val fileNames = files.map { it.optString("name") }; files.clear()
        if (!resend) msgs.add(Msg("user", t, attach = fileNames)); input = ""; busy = true; activity = null
        scope.launch {
            if (preview) { busy = false; return@launch }
            // General chat: the server's text model decides the tool/model/quality/size (free text turn). Heuristic only if that call fails.
            val d: Decision = if (type == "text") { activity = "ناجي عم يقرر شو الأنسب…"; Backend.decide(t, fileNames.isNotEmpty()) ?: heuristicDecision(t) }
                else Decision(if (type == "document") "document" else type, prompt = t)
            val et = d.tool
            if (et == "video" && type == "text") { busy = false; activity = null
                msgs.add(Msg("assistant", "الفيديو بينعمل بمحادثة فيديو مخصّصة، فيها اختيار النموذج والدقة والمدة. افتحها وطلبك بيكون جاهز فيها.", videoPrompt = t)); return@launch }
            val use = if (type == "text" && et != "text") GenSettings().apply { textTier = st.textTier; uiTier = st.textTier
                d.model?.takeIf { m -> IMAGE_MODELS.any { it.id == m } }?.let { imageModel = it }; imageQuality = if (imageModel == "lite") "standard" else (d.quality?.takeIf { q -> IMAGE_QUALITY.any { it.id == q } } ?: "hd")
                aspect = d.size?.takeIf { z -> ASPECTS.any { it.id == z } } ?: "1:1"; docFormat = d.docFormat ?: "deck"; d.slides?.let { slides = it.toString() }; d.pages?.let { pages = it.toString() }
                d.voice?.takeIf { v -> VOICES.any { it.id == v } }?.let { voice = it } } else st
            if (type == "text") st.grounding = d.search
            val history = JSONArray().apply { msgs.dropLast(1).takeLast(20).forEach { put(JSONObject().put("role", if (it.role == "user") "user" else "assistant").put("content", it.text.take(6000))) } }
            val id = remoteId ?: runCatching { Backend.newChat(type, t.take(40)) }.getOrNull()?.also { remoteId = it }
            id?.let { runCatching { Backend.saveMessage(it, "user", t) } }
            val body = use.body(if (et == "document") "text" else et, t, id, history, sentFiles)
            if (src != null) { body.put("isEdit", true); sentMask?.let { body.put("maskData", it) } }
            val live = Msg("assistant", ""); msgs.add(live); var cur = live
            if (type == "text" && et != "text") { val lbl = CHAT_TYPES.first { it.id == et }.label + when (et) { "image" -> " · ${use.modelLabel("image")} · ${use.imageQuality.uppercase()} · ${use.aspect}"; "document" -> " · " + DOC_FORMATS.first { it.id == use.docFormat }.label; "voice" -> " · " + (VOICES.firstOrNull { it.id == use.voice }?.ar ?: ""); else -> "" }
                live.let { _ -> val i0 = msgs.indexOfFirst { it.id == cur.id }; cur = cur.copy(steps = listOf(Step((if (d.byModel) "ناجي اختار: " else "اختيار تلقائي: ") + lbl, emptyList(), "done"))); if (i0 >= 0) msgs[i0] = cur } }
            fun upd(f: (Msg) -> Msg) { val i = msgs.indexOfFirst { it.id == cur.id }; cur = f(cur); if (i >= 0) msgs[i] = cur }
            runCatching {
                if (et == "document" && use.docFormat !in listOf("pdf_doc", "docx")) {
                    // web Chat.tsx open-format path → /api/create/stream
                    val f = use.docFormat; val acc = StringBuilder()
                    val cb = JSONObject().put("prompt", if (f == "deck") "$t\n\nعدد الشرائح المطلوب: ${use.slides}." else t).put("format", f).put("search", st.grounding).put("history", JSONArray().apply { for (i in maxOf(0, history.length() - 8) until history.length()) put(history.get(i)) })
                    if (f == "deck") cb.put("slidesCount", use.slides.toInt())
                    activity = "عم نقرأ الطلب…"
                    Backend.sse("/api/create/stream", cb) { ev ->
                        ev.optString("activity").takeIf { it.isNotBlank() }?.let { activity = it }
                        if (f != "deck") ev.optString("text").takeIf { it.isNotEmpty() }?.let { acc.append(it) }
                        if (ev.has("replaceContent")) { acc.clear(); acc.append(ev.optString("replaceContent")) }
                        ev.optJSONObject("deck")?.let { d -> acc.clear(); acc.append("## ${d.optString("title")}\n"); val sl = d.optJSONArray("slides") ?: JSONArray()
                            for (i in 0 until sl.length()) { val o = sl.optJSONObject(i) ?: continue; acc.append("\n**${i + 1}. ${o.optString("title")}**\n"); o.optJSONArray("bullets")?.let { b -> for (k in 0 until b.length()) acc.append("- ${b.optString(k)}\n") } } }
                        ev.optJSONObject("artifact")?.let { a -> acc.clear(); acc.append("**${a.optString("filename").ifBlank { a.optString("title") }}**\n\n```${a.optString("extension")}\n${a.optString("text")}\n```") }
                        upd { it.copy(text = acc.toString(), media = (it.media + findMedia(ev)).distinct()) } }
                    if (acc.isEmpty()) upd { it.copy(text = "ما وصل رد.") }
                } else if (et == "text" || et == "ui") {
                    val acc = StringBuilder(); val thought = StringBuilder()
                    Backend.sse("/api/generate", body) { ev ->
                        ev.optString("activity").takeIf { it.isNotBlank() }?.let { activity = it }
                        ev.optString("skillStep").takeIf { it.isNotBlank() }?.let { s -> upd { m -> m.copy(steps = (m.steps + Step(s, emptyList(), "done")).distinctBy { it.title }) } }
                        (ev.optString("thoughtChunk").ifBlank { ev.optString("thought") }).takeIf { it.isNotBlank() }?.let { thought.append(it); activity = "عم يفكّر…" }
                        if (ev.has("replaceContent")) { acc.clear(); acc.append(ev.optString("replaceContent")) }
                        ev.optString("text").takeIf { it.isNotEmpty() }?.let { acc.append(it); activity = null }
                        upd { it.copy(text = acc.toString(), media = (it.media + findMedia(ev)).distinct()) } }
                    if (acc.isEmpty()) upd { it.copy(text = "ما وصل رد.") }
                } else {
                    activity = "عم نجهّز الطلب…"
                    val myJob = newFsId(); body.put("jobId", myJob)
                    if (et == "document") { body.put("type", "document").put("docType", use.docFormat).put("pagesCount", use.pages.toInt()).put("paperSize", "a4") }
                    val j = Backend.call("/api/generate", body)
                    if (j.optBoolean("needsClarification") || j.optString("action") == "chat") { upd { it.copy(text = j.optString("message").ifBlank { j.optString("chatReply") }) }; throw Done() }
                    val jid = j.optString("jobId").ifBlank { if (j.optString("status") == "queued" || j.optBoolean("success")) myJob else "" }
                    if (jid.isNotBlank()) { val done = Backend.pollJob(jid, false) { activity = "عم يتولّد… $it" }
                        upd { it.copy(text = done.optString("message").ifBlank { "جاهز." }, media = (listOfNotNull(done.optString("permanentMediaUrl").takeIf { u -> u.startsWith("http") }) + findMedia(done)).distinct()) } }
                    else upd { it.copy(text = j.optString("message").ifBlank { j.optString("chatReply").ifBlank { outputText(j).ifBlank { "تم." } } }, media = findMedia(j)) }
                }
            }.onFailure { e -> if (e is Done) Unit else if ((e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true) { paywall = true; msgs.remove(cur) } else upd { it.copy(text = e.message ?: "صار خطأ", kind = "error") } }
            activity = null; busy = false
            if (et == "ui" && cur.kind != "error" && cur.text.isNotBlank()) id?.let { rid -> runCatching { val n = Backend.fsQuery("edit_history", mapOf("docId" to rid, "ownerId" to (Backend.uid ?: ""))).size + 1
                Backend.fsCreate("edit_history", JSONObject().put("docId", rid).put("ownerId", Backend.uid).put("version", n).put("changeSummary", t.take(100)).put("content", cur.text).put("timestamp", System.currentTimeMillis())) } }
            id?.let { rid -> runCatching { Backend.saveMessage(rid, "assistant", cur.text, JSONObject().put("mediaUrls", JSONArray(cur.media))); Backend.touchChat(rid, null) } }
            cur.media.forEach { Local.addFile(ctx, it, CHAT_TYPES.first { c -> c.id == type }.label) }
        }
    }

    CompositionLocalProvider(LocalImageEdit provides if (type == "image") ({ u: String, m: String? -> editSrc = u; mask = m; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }) else null) {
    Column(Modifier.fillMaxSize()) {
        if (editSrc != null) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (mask != null) Icons.Outlined.Brush else Icons.Outlined.Edit, null, Modifier.size(16.dp), tint = Ink); Spacer(Modifier.width(8.dp))
            Text(if (mask != null) "تعديل المنطقة المحددة — اكتب شو بدك يتغيّر" else "تعديل على الصورة — اكتب التعديل", Modifier.weight(1f), color = Ink, fontSize = 13.sp)
            IconButton({ editSrc = null; mask = null }) { Icon(Icons.Outlined.Close, "إلغاء التعديل", Modifier.size(18.dp), tint = Muted) } }
        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
            msgs.isEmpty() -> WebEmpty(type, Modifier.weight(1f), onType) { input = it }
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                items(msgs, key = { it.id }) { m -> val last = m.role == "assistant" && m.id == msgs.lastOrNull()?.id
                    MessageView(m, busy, onQuick = { send(it) }, onApprove = {}, onOpenVideo = { onNewChat("video", it) },
                        onRegenerate = if (last && !busy) ({ val u = msgs.lastOrNull { it.role == "user" }; msgs.remove(m); u?.let { send(it.text, resend = true) } }) else null,
                        onVersions = if (m.role == "assistant" && (type == "ui" || (type == "image" && m.media.isNotEmpty()))) ({ versions = true }) else null,
                        onEdit = if (m.role == "user" && !busy) ({ val i = msgs.indexOf(m); input = m.text; while (msgs.size > i) msgs.removeAt(msgs.size - 1) }) else null) }
                if (busy) item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Muted); Spacer(Modifier.width(10.dp))
                    Text(activity ?: "ناجي عم يكتب…", color = Muted, style = MaterialTheme.typography.bodyMedium) } }
            }
        }
        WebComposer(input, { input = it }, busy, type, files.map { it.optString("name") }, onAttach = { picker.launch(arrayOf("*/*")) }, onRemove = { files.removeAt(it) }, onSettings = { showSettings = true }, grounding = st.grounding,
            controls = st.summary(type), onModel = { showModels = true },
            onGrounding = { st.grounding = !st.grounding; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }) { send(input) }
    } }
    if (showModels) ModelSheet(type, st) { showModels = false }
    if (paywall) PaywallSheet { paywall = false }
    if (versions) VersionSheet(type, remoteId, preview, msgs.filter { it.role == "assistant" }, onRestore = { txt -> msgs.add(Msg("assistant", txt)) }) { versions = false }
    if (showSettings) SettingsSheet(type, st) { showSettings = false }
}

@Composable
fun WebEmpty(type: String, modifier: Modifier, onType: (String) -> Unit, pick: (String) -> Unit) =
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp)) {
        Text("شو بدك نشتغل اليوم؟", style = MaterialTheme.typography.headlineSmall, color = Ink)
        Text(CHAT_TYPES.first { it.id == type }.hint, style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(24.dp))
        (if (type == "text") TEXT_STARTERS else TYPE_STARTERS[type].orEmpty()).forEach { s ->
            Surface(onClick = { pick(s.prompt) }, shape = RoundedCornerShape(16.dp), color = Raised, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(16.dp)) { Text(s.title, color = Ink, style = MaterialTheme.typography.bodyLarge); Text(s.desc, color = Muted, fontSize = 13.sp, lineHeight = 20.sp) } } }
    }

fun typeIcon(t: String) = when (t) { "image" -> Icons.Outlined.Image; "video" -> Icons.Outlined.Movie; "voice" -> Icons.Outlined.GraphicEq; "ui" -> Icons.Outlined.Web; "document" -> Icons.Outlined.Description; else -> Icons.Outlined.Notes }

@Composable
fun WebComposer(input: String, onInput: (String) -> Unit, busy: Boolean, type: String, files: List<String>, onAttach: () -> Unit, onRemove: (Int) -> Unit, onSettings: () -> Unit, grounding: Boolean, controls: List<Pair<String, Boolean>> = emptyList(), onModel: () -> Unit = {}, onGrounding: () -> Unit, onSend: () -> Unit) =
    Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp, top = 4.dp)) {
    Surface(color = Bar, shadowElevation = 3.dp, shape = RoundedCornerShape(28.dp), border = BorderStroke(1.dp, Line)) {
        Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).animateContentSize()) {
            if (files.isNotEmpty()) Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                files.forEachIndexed { i, f -> InputChip(true, { onRemove(i) }, { Text(f.take(24), fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Outlined.AttachFile, null, Modifier.size(16.dp)) },
                    trailingIcon = { Icon(Icons.Outlined.Close, "إزالة", Modifier.size(16.dp)) }) } }
            TextField(input, onInput, Modifier.fillMaxWidth().heightIn(min = 48.dp), placeholder = { Text(when (type) { "image" -> "اوصف الصورة…"; "video" -> "اوصف المشهد…"; "voice" -> "النص اللي بدك ينقرأ…"; "ui" -> "اوصف الواجهة…"; else -> "اسأل ناجي…" }, color = Muted) },
                maxLines = 6, textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), colors = TextFieldDefaults.colors(focusedContainerColor = Bar, unfocusedContainerColor = Bar, focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent, unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onAttach) { Icon(Icons.Outlined.Add, "إرفاق ملف", tint = Ink) }
                // general chat: no manual controls (the router decides). Specialized chats: full controls inline.
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    controls.forEach { (label, isModel) -> Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Raised).clickable(onClick = if (isModel) onModel else onSettings).heightIn(min = 36.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = Ink, fontSize = 13.sp, maxLines = 1); Icon(Icons.Outlined.ExpandMore, null, Modifier.size(14.dp), tint = Muted) } } }
                Spacer(Modifier.width(8.dp))
                val can = input.isNotBlank() && !busy
                FilledIconButton(onSend, Modifier.size(40.dp), enabled = can, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Ink, contentColor = Bar, disabledContainerColor = Raised, disabledContentColor = Muted)) {
                    if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Muted) else Icon(Icons.Outlined.ArrowUpward, "إرسال", Modifier.size(20.dp)) }
            }
        }
    } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PaywallSheet(dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    val ctx = LocalContext.current
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Icon(Icons.Outlined.Lock, null, tint = Ink, modifier = Modifier.size(28.dp))
        Text("هالميزة بتحتاج باقة", style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.padding(top = 12.dp))
        Text("رصيدك ما بكفي أو الميزة مقفلة على حسابك. اختار باقة وكمّل الدفع بأمان على الموقع.", color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        PACKAGES.forEach { PackageCard(it) }
        TextButton(dismiss, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) { Text("مش هلأ") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSheet(type: String, st: GenSettings, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
        Text("النموذج", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(bottom = 8.dp))
        val (opts, sel, set) = when (type) {
            "image" -> Triple(IMAGE_MODELS, st.imageModel) { v: String -> st.imageModel = v; if (v == "lite") st.imageQuality = "standard" }
            "video" -> Triple(VIDEO_MODELS, st.videoModel) { v: String -> st.videoModel = v }
            "voice" -> Triple(VOICE_TIERS, st.voiceTier) { v: String -> st.voiceTier = v }
            "ui", "document" -> Triple(TEXT_TIERS, st.uiTier) { v: String -> st.uiTier = v }
            else -> Triple(TEXT_TIERS, st.textTier) { v: String -> st.textTier = v } }
        opts.forEach { o -> Row(Modifier.fillMaxWidth().clip16().clickable { set(o.id); dismiss() }.heightIn(min = 64.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(o.label, color = Ink, style = MaterialTheme.typography.bodyLarge); if (o.hint.isNotBlank()) Text(o.hint, color = Muted, fontSize = 13.sp, lineHeight = 20.sp) }
            if (o.id == sel) Icon(Icons.Outlined.Check, "محدد", tint = Accent) } }
    }
}
fun Modifier.clip16() = this.clip(RoundedCornerShape(16.dp))

@Composable fun OptRow(title: String, opts: List<Opt>, sel: String, set: (String) -> Unit) = Column(Modifier.padding(top = 16.dp)) {
    Text(title, color = Muted, fontSize = 13.sp)
    Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.forEach { o -> FilterChip(o.id == sel, { set(o.id) }, { Text(o.label) }, Modifier.heightIn(min = 40.dp)) } } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(type: String, st: GenSettings, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Text("إعدادات ${CHAT_TYPES.first { it.id == type }.label}", style = MaterialTheme.typography.titleMedium, color = Ink)
        when (type) {
            "image" -> { OptRow("المقاس الجاهز", IMAGE_PRESETS, st.imagePreset) { st.imagePreset = it }
                if (st.imagePreset.isEmpty()) OptRow("النسبة", ASPECTS, st.aspect) { st.aspect = it }
                OptRow("الجودة", if (st.imageModel == "lite") IMAGE_QUALITY.take(1) else IMAGE_QUALITY, st.imageQuality) { st.imageQuality = it } }
            "video" -> { OptRow("الدقة", VIDEO_RES, st.videoRes) { st.videoRes = it }; OptRow("المدة", VIDEO_DUR, st.videoDur) { st.videoDur = it }
                OptRow("النسبة", ASPECTS.take(3).drop(1), st.videoAspect) { st.videoAspect = it } }
            "voice" -> { OptRow("النمط", listOf(Opt("single", "صوت واحد"), Opt("dual", "حوار بصوتين")), st.voiceMode) { st.voiceMode = it }
                OptRow("الأداء", DELIVERY, st.delivery) { st.delivery = it }
                val vs = VOICES.map { Opt(it.id, it.ar + if (it.gender == "female") " · أنثى" else " · ذكر", it.tone) }
                if (st.voiceMode == "single") OptRow("الصوت", vs, st.voice) { st.voice = it }
                else { OutlinedTextField(st.spk1Name, { st.spk1Name = it }, Modifier.fillMaxWidth().padding(top = 16.dp), label = { Text("اسم المتحدث الأول") }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    OptRow("صوته", vs, st.spk1) { st.spk1 = it }
                    OutlinedTextField(st.spk2Name, { st.spk2Name = it }, Modifier.fillMaxWidth().padding(top = 16.dp), label = { Text("اسم المتحدث الثاني") }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    OptRow("صوته", vs, st.spk2) { st.spk2 = it } }
                VOICES.firstOrNull { it.id == st.voice }?.let { Text(it.tone, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) } }
            "ui" -> OptRow("الوضع", listOf(Opt("build", "بناء"), Opt("plan", "تخطيط")), st.uiMode) { st.uiMode = it }
            "document" -> { OptRow("نوع الملف", DOC_FORMATS, st.docFormat) { st.docFormat = it }
                if (st.docFormat == "deck") OptRow("عدد الشرائح", listOf("5", "8", "10", "12", "15").map { Opt(it, it) }, st.slides) { st.slides = it }
                if (st.docFormat in listOf("pdf_doc", "docx")) OptRow("عدد الصفحات", listOf("1", "3", "5", "10", "15", "25").map { Opt(it, it) }, st.pages) { st.pages = it } }
            else -> { Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("بحث مباشر في Google", color = Ink); Text("نتائج حية مع المصادر", color = Muted, fontSize = 13.sp) }
                Switch(st.grounding, { st.grounding = it }) } }
        }
    }
}

class Done : Exception()
fun newFsId(): String { val a = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"; val r = java.security.SecureRandom(); return (1..20).map { a[r.nextInt(a.length)] }.joinToString("") }
data class Decision(val tool: String, val model: String? = null, val quality: String? = null, val size: String? = null, val docFormat: String? = null,
                    val slides: Int? = null, val pages: Int? = null, val voice: String? = null, val search: Boolean = false, val prompt: String = "", val byModel: Boolean = false)
fun heuristicDecision(t: String): Decision { val (tool, doc) = routeIntent(t); return Decision(tool, "spectra", "hd", autoAspect(t), doc, search = wantsLive(t), prompt = t) }

/** web NajeVersionHistoryDrawer (edit_history by docId=chatId) for UI chats; for image chats every generated image is a version. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun VersionSheet(type: String, chatId: String?, preview: Boolean, replies: List<Msg>, onRestore: (String) -> Unit, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    var list by remember { mutableStateOf<List<JSONObject>?>(null) }
    LaunchedEffect(chatId) { list = if (type == "image") emptyList() else if (preview) listOf(JSONObject().put("version", 2).put("changeSummary", "خلّي الأزرار أكبر (عيّنة)"), JSONObject().put("version", 1).put("changeSummary", "صفحة هبوط لمقهى (عيّنة)"))
        else runCatching { Backend.fsQuery("edit_history", mapOf("docId" to (chatId ?: ""), "ownerId" to (Backend.uid ?: ""))).sortedByDescending { it.optInt("version") } }.getOrDefault(emptyList()) }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Text("سجل النسخ", style = MaterialTheme.typography.titleMedium, color = Ink)
        if (type == "image") { val imgs = replies.flatMap { it.media }.filter { isImage(it) }.reversed()
            if (imgs.isEmpty()) Text(if (preview) "عيّنة: الصور اللي بتتولد بهالمحادثة بتظهر هون كنسخ." else "لسا ما في نسخ.", color = Muted, modifier = Modifier.padding(top = 16.dp))
            imgs.forEachIndexed { i, u -> Text("النسخة ${imgs.size - i}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp)); MediaItem(u) } }
        else when { list == null -> CircularProgressIndicator(Modifier.padding(top = 24.dp).size(24.dp), strokeWidth = 2.dp)
            list!!.isEmpty() -> Text("لسا ما في نسخ محفوظة لهالواجهة.", color = Muted, modifier = Modifier.padding(top = 16.dp))
            else -> list!!.forEach { v -> Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("النسخة ${v.optInt("version")}", color = Ink); Text(v.optString("changeSummary"), color = Muted, fontSize = 13.sp, maxLines = 2) }
                TextButton({ v.optString("content").takeIf { it.isNotBlank() }?.let(onRestore); dismiss() }, enabled = v.optString("content").isNotBlank()) { Text("استرجاع") } }; HorizontalDivider(color = Line) } }
    }
}
