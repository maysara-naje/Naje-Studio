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
    var docFormat by mutableStateOf("deck"); var slides by mutableStateOf("8"); var pages by mutableStateOf("5"); var paper by mutableStateOf("a4")
    fun summary(type: String): List<Pair<String, Boolean>> = when (type) {
        "image" -> listOf(modelLabel(type) to true, (IMAGE_PRESETS.firstOrNull { it.id == imagePreset && it.id.isNotEmpty() }?.label ?: aspect) to false, (if (imageQuality == "hd") "2K" else "1K") to false)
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
    var tmpl by remember { mutableStateOf<Tmpl?>(null) }; var showTmpl by remember { mutableStateOf(preview && PreviewFlags.screen == "templates") }; var attachMenu by remember { mutableStateOf(false) }
    var risk by remember { mutableStateOf<Pair<String, JSONObject?>?>(if (preview && PreviewFlags.screen == "textrisk") "بوستر مكتوب عليه: افتتاح قريب" to JSONObject().put("wordCount", 3).put("extractedText", "افتتاح قريب") else null) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val favs = remember { mutableStateListOf<String>() }; val votes = remember { mutableStateMapOf<String, String>() }
    var fb by remember { mutableStateOf<Pair<Msg, String>?>(if (preview && PreviewFlags.screen == "feedback") Msg("assistant", "") to "down" else null) }
    LaunchedEffect(Unit) { if (!preview) runCatching { Backend.fsQuery("favorites", mapOf("ownerId" to (Backend.uid ?: ""))).map { it.optString("messageId") } }.onSuccess { favs.addAll(it) } }
    fun toggleFav(m: Msg) { val mid = m.remoteId ?: return; val did = "${Backend.uid}_$mid"; val on = mid in favs
        if (on) favs.remove(mid) else favs.add(mid); haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { runCatching { if (on) Backend.fsDelete("favorites", did) else Backend.fsSet("favorites", did, JSONObject().put("messageId", mid).put("ownerId", Backend.uid).put("userId", Backend.uid).put("createdAt", System.currentTimeMillis())) } } }
    var editSrc by remember { mutableStateOf<String?>(null) }; var mask by remember { mutableStateOf<String?>(null) }
    var versions by remember { mutableStateOf(preview && PreviewFlags.screen == "versions") }
    var paywall by remember { mutableStateOf(preview && PreviewFlags.screen == "paywall") }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { u -> runCatching { val cr = ctx.contentResolver; val bytes = cr.openInputStream(u)!!.use { it.readBytes() }
            require(bytes.size < 15_000_000) { "الملف كبير" }
            val name = cr.query(u, null, null, null, null)?.use { c -> c.moveToFirst(); c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) } ?: "file"
            files.add(JSONObject().put("name", name).put("mimeType", cr.getType(u) ?: "application/octet-stream").put("data", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))) }
            .onFailure { android.widget.Toast.makeText(ctx, "ما قدرنا نرفق الملف", android.widget.Toast.LENGTH_SHORT).show() } } }
    var camUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        val u = camUri; if (ok && u != null) runCatching { val b = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() }
            files.add(JSONObject().put("name", "camera_${System.currentTimeMillis()}.jpg").put("mimeType", "image/jpeg").put("data", android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP))) } }
    fun openCamera() { val f = java.io.File(ctx.cacheDir, "cam").apply { mkdirs() }.let { java.io.File(it, "shot.jpg") }
        camUri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f); camera.launch(camUri!!) }
    val mic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { input = (input + " " + it).trim() } }
    fun listen() = runCatching { mic.launch(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ar")) }
        .onFailure { android.widget.Toast.makeText(ctx, "التعرف على الصوت مش متاح على هالجهاز", android.widget.Toast.LENGTH_SHORT).show() }
    fun send(t0: String, resend: Boolean = false, ack: Boolean = false, forceModel: String? = null) {
        val t = t0.trim(); if (t.isEmpty() || busy) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (tmpl?.requiresPhoto == true && files.isEmpty() && editSrc == null) { android.widget.Toast.makeText(ctx, "هالأسلوب بحتاج صورة مرفقة", android.widget.Toast.LENGTH_SHORT).show(); return }
        val src = editSrc; val sentMask = mask; editSrc = null; mask = null
        val sentFiles = JSONArray().apply { src?.let { put(JSONObject().put("name", "source_image.png").put("data", it).put("mimeType", "image/png")) }; files.forEach { put(it) } }; val fileNames = files.map { it.optString("name") }; files.clear()
        if (!resend) msgs.add(Msg("user", t, attach = fileNames)); input = ""; busy = true; activity = null
        job = scope.launch {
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
            val tp = tmpl; val finalPrompt = when { tp == null -> t; type == "video" -> "${tp.prompt} Subject: $t"
                type == "image" -> listOfNotNull(tp.prompt, IDENTITY_LOCK.takeIf { tp.requiresPhoto || sentFiles.length() > 0 }, QUALITY_ANCHOR, t.takeIf { it.isNotBlank() }?.let { "Additional User Details: $it" }, NEGATIVE_DIRECTIVES).joinToString("\n\n")
                else -> t }
            val body = use.body(if (et == "document") "text" else et, finalPrompt, id, history, sentFiles)
            if (ack) body.put("textRiskAcknowledged", true); forceModel?.let { body.put("model", it) }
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
                        docFiles(ctx, ev.optJSONObject("artifact")?.let { a -> JSONObject().put("textBody", a.optString("text")).put("filename", a.optString("filename")) }).takeIf { it.isNotEmpty() }?.let { fs -> upd { it.copy(media = (it.media + fs).distinct()) } }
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
                        upd { it.copy(text = acc.toString(), thought = thought.toString(), media = (it.media + findMedia(ev)).distinct()) } }
                    if (acc.isEmpty()) upd { it.copy(text = "ما وصل رد.") }
                } else {
                    activity = "عم نجهّز الطلب…"
                    val myJob = newFsId(); body.put("jobId", myJob)
                    if (et == "document") { body.put("type", "document").put("docType", use.docFormat).put("pagesCount", use.pages.toInt()).put("paperSize", use.paper) }
                    val j = Backend.call("/api/generate", body)
                    if (j.optString("action") == "model_upgrade_suggestion") { risk = t to j.optJSONObject("textRisk"); msgs.remove(cur); throw Done() }
                    if (j.optBoolean("needsClarification") || j.optString("action") == "chat") { upd { it.copy(text = j.optString("message").ifBlank { j.optString("chatReply") }) }; throw Done() }
                    val jid = j.optString("jobId").ifBlank { if (j.optString("status") == "queued" || j.optBoolean("success")) myJob else "" }
                    if (jid.isNotBlank()) { val done = Backend.pollJob(jid, false) { activity = "عم يتولّد… $it" }
                        docFiles(ctx, done.optJSONObject("documentData") ?: done.optJSONObject("result")?.optJSONObject("documentData")).takeIf { it.isNotEmpty() }?.let { fs -> upd { it.copy(media = (it.media + fs).distinct()) } }
                        if (done.optString("action") == "model_upgrade_suggestion") { risk = t to done.optJSONObject("textRisk"); msgs.remove(cur); throw Done() }
                        upd { it.copy(text = done.optString("message").ifBlank { "جاهز." }, media = (listOfNotNull(done.optString("permanentMediaUrl").takeIf { u -> u.startsWith("http") }) + findMedia(done)).distinct()) } }
                    else upd { it.copy(text = j.optString("message").ifBlank { j.optString("chatReply").ifBlank { outputText(j).ifBlank { "تم." } } }, media = findMedia(j)) }
                }
            }.onFailure { e -> if (e is Done) Unit else if ((e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true) { paywall = true; msgs.remove(cur) } else upd { it.copy(text = e.message ?: "صار خطأ", kind = "error") } }
            activity = null; busy = false
            if (et == "ui" && cur.kind != "error" && cur.text.isNotBlank()) id?.let { rid -> runCatching { val n = Backend.fsQuery("edit_history", mapOf("docId" to rid, "ownerId" to (Backend.uid ?: ""))).size + 1
                Backend.fsCreate("edit_history", JSONObject().put("docId", rid).put("ownerId", Backend.uid).put("version", n).put("changeSummary", t.take(100)).put("content", cur.text).put("timestamp", System.currentTimeMillis())) } }
            id?.let { rid -> runCatching { val mid = Backend.saveMessage(rid, "assistant", cur.text, JSONObject().put("mediaUrls", JSONArray(cur.media)).apply { if (cur.thought.isNotBlank()) put("thought", cur.thought) }); upd { it.copy(remoteId = mid) }; Backend.touchChat(rid, null) } }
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
                    MessageView(m, busy, onQuick = { send(it) }, onApprove = {}, fav = m.remoteId?.let { it in favs }, onFav = { toggleFav(m) }, voted = m.remoteId?.let { votes[it] }, onVote = { sig -> fb = m to sig }, onOpenVideo = { onNewChat("video", it) },
                        onRegenerate = if (last && !busy) ({ val u = msgs.lastOrNull { it.role == "user" }; msgs.remove(m); u?.let { send(it.text, resend = true) } }) else null,
                        onVersions = if (m.role == "assistant" && (type == "ui" || (type == "image" && m.media.isNotEmpty()))) ({ versions = true }) else null,
                        onEdit = if (m.role == "user" && !busy) ({ val i = msgs.indexOf(m); input = m.text; while (msgs.size > i) msgs.removeAt(msgs.size - 1) }) else null) }
                if (!busy && msgs.size >= 2) item { TextButton({ exportChatPdf(ctx, msgs.toList(), CHAT_TYPES.first { it.id == type }.label) }) { Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("تصدير المحادثة PDF") } }
                if (busy) item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Muted); Spacer(Modifier.width(10.dp))
                    Text(activity ?: "ناجي عم يكتب…", color = Muted, style = MaterialTheme.typography.bodyMedium) } }
            }
        }
        WebComposer(input, { input = it }, busy, { job?.cancel(); busy = false; activity = null; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }, type, files.map { it.optString("name") }, onAttach = { attachMenu = true }, onMic = { listen() }, style = if (type == "image" || type == "video") (tmpl?.name ?: "الأسلوب") else null, onStyle = { showTmpl = true }, onRemove = { files.removeAt(it) }, onSettings = { showSettings = true }, grounding = st.grounding,
            controls = st.summary(type), onModel = { showModels = true },
            onGrounding = { st.grounding = !st.grounding; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }) { send(input) }
    } }
    if (showModels) ModelSheet(type, st) { showModels = false }
    if (paywall) PaywallSheet { paywall = false }
    risk?.let { (p, r) -> TextRiskSheet(r, onPro = { risk = null; st.imageModel = "nova"; send(p, resend = true, ack = true, forceModel = "nova") }, onKeep = { risk = null; send(p, resend = true, ack = true) }) { risk = null } }
    if (attachMenu) AttachSheet(type == "image", { attachMenu = false; picker.launch(arrayOf("image/*")) }, { attachMenu = false; openCamera() }, { attachMenu = false; picker.launch(arrayOf("*/*")) }) { attachMenu = false }
    if (showTmpl) TemplateSheet(if (type == "video") VIDEO_TEMPLATES else IMAGE_TEMPLATES, tmpl, { tmpl = it; showTmpl = false }) { showTmpl = false }
    fb?.let { (m, sig) -> FeedbackSheet(sig) { reasons, note -> fb = null; m.remoteId?.let { votes[it] = sig }
        if (!preview) scope.launch { runCatching { Backend.fsCreate("feedback_signals", JSONObject().put("ownerId", Backend.uid).put("chatId", remoteId).put("messageId", m.remoteId).put("chatType", type)
            .put("decision_matrix_key", "${type}_" + when (type) { "image" -> st.imagePreset.ifBlank { st.imageModel }; "document" -> st.docFormat; else -> st.textTier }).put("signal", sig).put("reasons", JSONArray(reasons)).put("note", note.trim())
            .put("templateId", JSONObject.NULL).put("isEdit", false).put("modelUsed", when (type) { "image" -> st.imageModel; "video" -> st.videoModel; else -> st.textTier }).put("createdAt", System.currentTimeMillis())) }
            android.widget.Toast.makeText(ctx, "شكراً على رأيك", android.widget.Toast.LENGTH_SHORT).show() } } }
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
fun WebComposer(input: String, onInput: (String) -> Unit, busy: Boolean, onStop: (() -> Unit)? = null, type: String, files: List<String>, onAttach: () -> Unit, onMic: (() -> Unit)? = null, style: String? = null, onStyle: () -> Unit = {}, onRemove: (Int) -> Unit, onSettings: () -> Unit, grounding: Boolean, controls: List<Pair<String, Boolean>> = emptyList(), onModel: () -> Unit = {}, onGrounding: () -> Unit, onSend: () -> Unit) =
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
                    style?.let { Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Raised).clickable(onClick = onStyle).heightIn(min = 36.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(14.dp), tint = Ink); Spacer(Modifier.width(4.dp)); Text(it.take(18), color = Ink, fontSize = 13.sp, maxLines = 1) } }
                    controls.forEach { (label, isModel) -> Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Raised).clickable(onClick = if (isModel) onModel else onSettings).heightIn(min = 36.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = Ink, fontSize = 13.sp, maxLines = 1); Icon(Icons.Outlined.ExpandMore, null, Modifier.size(14.dp), tint = Muted) } } }
                Spacer(Modifier.width(8.dp))
                if (onMic != null && input.isBlank() && !busy) IconButton(onMic) { Icon(Icons.Outlined.Mic, "إملاء صوتي", tint = Muted) }
                val can = (input.isNotBlank() && !busy) || (busy && onStop != null)
                FilledIconButton({ if (busy) onStop?.invoke() else onSend() }, Modifier.size(40.dp), enabled = can, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Ink, contentColor = Bar, disabledContainerColor = Raised, disabledContentColor = Muted)) {
                    if (busy && onStop != null) Icon(Icons.Outlined.Stop, "إيقاف التوليد", Modifier.size(20.dp)) else if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Muted) else Icon(Icons.Outlined.ArrowUpward, "إرسال", Modifier.size(20.dp)) }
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
                VOICES.firstOrNull { it.id == st.voice }?.let { Text(it.tone, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                Row(Modifier.padding(top = 8.dp)) { (if (st.voiceMode == "single") listOf(st.voice) else listOf(st.spk1, st.spk2)).forEach { v ->
                    OutlinedButton({ playSample(v) }, Modifier.padding(end = 8.dp), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("استماع: " + (VOICES.firstOrNull { it.id == v }?.ar ?: v)) } } } }
            "ui" -> OptRow("الوضع", listOf(Opt("build", "بناء"), Opt("plan", "تخطيط")), st.uiMode) { st.uiMode = it }
            "document" -> { OptRow("نوع الملف", DOC_FORMATS, st.docFormat) { st.docFormat = it }
                if (st.docFormat == "deck") OptRow("عدد الشرائح", listOf("5", "8", "10", "12", "15").map { Opt(it, it) }, st.slides) { st.slides = it }
                if (st.docFormat in listOf("pdf_doc", "docx")) OptRow("عدد الصفحات", listOf("1", "3", "5", "10", "15", "25").map { Opt(it, it) }, st.pages) { st.pages = it }
                if (st.docFormat in listOf("pdf_doc", "docx")) OptRow("حجم الورق", listOf(Opt("a4", "A4"), Opt("a5", "A5")), st.paper) { st.paper = it } }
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

/** web Chat.tsx feedback modal → feedback_signals */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable fun FeedbackSheet(signal: String, submit: (List<String>, String) -> Unit) {
    val reasons = if (signal == "up") listOf("معلومات صحيحة", "سهل الفهم", "غني بالمعلومات", "إبداعي / مثير للاهتمام", "غير ذلك")
        else listOf("المحتوى مسيء أو غير آمن", "معلومات غير صحيحة", "لا يتّبع التعليمات", "مشكلة في التخصيص", "اللغة غير صحيحة", "غير ذلك")
    val sel = remember { mutableStateListOf<String>() }; var note by remember { mutableStateOf("") }
    ModalBottomSheet({ submit(emptyList(), "") }, containerColor = Bar) { Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
        Text("ليش اخترت هالتقييم؟", style = MaterialTheme.typography.titleMedium, color = Ink)
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { reasons.forEach { r -> FilterChip(r in sel, { if (r in sel) sel.remove(r) else sel.add(r) }, { Text(r) }) } }
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text("تقديم ملاحظات إضافية (اختياري)") }, minLines = 3, shape = RoundedCornerShape(12.dp))
        Button({ submit(sel.toList(), note) }, Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("إرسال") } } }
}

private var samplePlayer: android.media.MediaPlayer? = null
/** web playVoicePreview → GET /api/voice-sample?voice= */
fun playSample(voice: String) { runCatching { samplePlayer?.release(); samplePlayer = android.media.MediaPlayer().apply {
    setDataSource(BuildConfig.API_BASE + "/api/voice-sample?voice=" + java.net.URLEncoder.encode(voice, "UTF-8")); setOnPreparedListener { it.start() }; prepareAsync() } } }

/** web NajeImageAttachmentMenu: upload image / camera / attach files */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AttachSheet(image: Boolean, onImage: () -> Unit, onCamera: () -> Unit, onFiles: () -> Unit, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        listOf(Triple(Icons.Outlined.Image, "رفع صورة", onImage), Triple(Icons.Outlined.PhotoCamera, "التقاط بالكاميرا", onCamera), Triple(Icons.Outlined.AttachFile, "إرفاق ملفات", onFiles)).forEach { (i, l, f) ->
            Row(Modifier.fillMaxWidth().clip16().clickable(onClick = f).heightIn(min = 56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(i, null, tint = Ink); Spacer(Modifier.width(16.dp)); Text(l, color = Ink, style = MaterialTheme.typography.bodyLarge) } }
    }
}

/** web NajeImageStudioModal styles tab / TextChatPanel template gallery (50 image + 50 video templates with the web thumbnails) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TemplateSheet(list: List<Tmpl>, sel: Tmpl?, pick: (Tmpl?) -> Unit, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    var q by remember { mutableStateOf("") }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("الأساليب", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f)); if (sel != null) TextButton({ pick(null) }) { Text("إلغاء المحدد") } }
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text("ابحث عن أسلوب…") }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = RoundedCornerShape(12.dp))
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Fixed(3), Modifier.heightIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            val f = list.filter { q.isBlank() || it.name.contains(q) || it.desc.contains(q) }
            items(f.size) { i -> val t = f[i]
                Column(Modifier.clip(RoundedCornerShape(12.dp)).border(if (t == sel) 2.dp else 1.dp, if (t == sel) Ink else Line, RoundedCornerShape(12.dp)).clickable { pick(if (t == sel) null else t) }) {
                    coil.compose.AsyncImage(t.thumb?.let { "file:///android_asset/$it" }, t.name, Modifier.fillMaxWidth().aspectRatio(1f).background(Raised), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    Text(t.name, Modifier.padding(6.dp), fontSize = 11.sp, color = Ink, maxLines = 2, lineHeight = 14.sp)
                    if (t.requiresPhoto) Text("بحتاج صورة", Modifier.padding(start = 6.dp, bottom = 6.dp), fontSize = 10.sp, color = Muted) } }
        }
    }
}

/** web Chat.tsx text-risk card (action=model_upgrade_suggestion): upgrade to Nova / keep current model / cancel */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TextRiskSheet(r: JSONObject?, onPro: () -> Unit, onKeep: () -> Unit, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    var more by remember { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
        Text("الصورة فيها نص كثير", style = MaterialTheme.typography.titleMedium, color = Ink)
        Text("النموذج الحالي ممكن يغلط بكتابة ${r?.optInt("wordCount") ?: 0} كلمات. ${IMAGE_MODELS.first { it.id == "nova" }.label} أدق بالنصوص.", color = Muted, modifier = Modifier.padding(top = 8.dp))
        r?.optString("extractedText")?.takeIf { it.isNotBlank() }?.let { t -> Text(if (more) t else t.take(120), color = Ink, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp).background(Raised, RoundedCornerShape(10.dp)).padding(10.dp))
            if (t.length > 120) TextButton({ more = !more }) { Text(if (more) "عرض أقل" else "عرض المزيد") } }
        Button(onPro, Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("الترقية إلى ${IMAGE_MODELS.first { it.id == "nova" }.label} والمتابعة") }
        OutlinedButton(onKeep, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("المتابعة بالنموذج العادي الحالي") }
        TextButton(dismiss, Modifier.fillMaxWidth().padding(top = 4.dp)) { Text("تراجع وإلغاء الأمر") }
    }
}

/** web MessageBubble: documentData.pdfBase64 → PDF file, textBody → text file. Returns file:// paths for MediaItem. */
fun docFiles(ctx: android.content.Context, d: JSONObject?): List<String> { if (d == null) return emptyList(); val dir = java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }; val out = mutableListOf<String>()
    d.optString("pdfBase64").takeIf { it.length > 20 }?.let { b -> val f = java.io.File(dir, (d.optString("filename").ifBlank { "NajeAI_Document.pdf" }).substringBeforeLast('.') + ".pdf"); f.writeBytes(android.util.Base64.decode(b.substringAfter(","), 0)); out += "file://" + f.path }
    d.optString("textBody").takeIf { it.isNotBlank() }?.let { t -> val f = java.io.File(dir, d.optString("filename").ifBlank { "naje.txt" }); f.writeText(t); out += "file://" + f.path }
    return out }

/** web handleExportChatToPDF: the whole conversation as a PDF, opened via the share sheet. */
fun exportChatPdf(ctx: android.content.Context, msgs: List<Msg>, title: String) {
    val pdf = android.graphics.pdf.PdfDocument(); val W = 595; val H = 842; val m = 48f
    val paint = android.text.TextPaint().apply { textSize = 12f; isAntiAlias = true; typeface = runCatching { ctx.resources.getFont(R.font.cairo) }.getOrNull() }
    var page = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(W, H, 1).create()); var y = m; var n = 1
    fun block(text: String, bold: Boolean) { paint.isFakeBoldText = bold
        val lay = android.text.StaticLayout.Builder.obtain(text, 0, text.length, paint, (W - 2 * m).toInt()).setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL).setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL).build()
        var line = 0
        while (line < lay.lineCount) { if (y + 18 > H - m) { pdf.finishPage(page); n++; page = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(W, H, n).create()); y = m }
            val c = page.canvas; c.save(); c.translate(m, y - lay.getLineTop(line)); c.clipRect(0f, lay.getLineTop(line).toFloat(), W.toFloat(), lay.getLineBottom(line).toFloat()); lay.draw(c); c.restore()
            y += lay.getLineBottom(line) - lay.getLineTop(line); line++ }
        y += 10 }
    block("ناجي · $title", true)
    msgs.forEach { block(if (it.role == "user") "أنت" else "ناجي", true); block(it.text.ifBlank { it.media.joinToString("\n") }, false) }
    pdf.finishPage(page)
    val f = java.io.File(java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }, "naje-chat-${System.currentTimeMillis()}.pdf"); f.outputStream().use { pdf.writeTo(it) }; pdf.close()
    val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/pdf").putExtra(android.content.Intent.EXTRA_STREAM, u).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "تصدير PDF"))
}
