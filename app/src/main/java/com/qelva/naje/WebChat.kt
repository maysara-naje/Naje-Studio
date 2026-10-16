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
    fun modelLabel(type: String) = when (type) {
        "image" -> IMAGE_MODELS.first { it.id == imageModel }.label; "video" -> VIDEO_MODELS.first { it.id == videoModel }.label
        "voice" -> VOICE_TIERS.first { it.id == voiceTier }.label; "ui" -> TEXT_TIERS.first { it.id == uiTier }.label; else -> TEXT_TIERS.first { it.id == textTier }.label }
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
fun WebChatScreen(preview: Boolean, type: String, draft: String = "", sample: List<Msg> = emptyList(), chatIdIn: String? = null, onType: (String) -> Unit, openSettingsInitially: Boolean = false) {
    val ctx = LocalContext.current; val haptic = LocalHapticFeedback.current
    val st = remember { GenSettings() }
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

    fun send(t0: String) {
        val t = t0.trim(); if (t.isEmpty() || busy) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        msgs.add(Msg("user", t)); input = ""; busy = true; activity = null
        scope.launch {
            if (preview) { busy = false; return@launch }
            val history = JSONArray().apply { msgs.dropLast(1).takeLast(20).forEach { put(JSONObject().put("role", if (it.role == "user") "user" else "assistant").put("content", it.text.take(6000))) } }
            val id = remoteId ?: runCatching { Backend.newChat(type, t.take(40)) }.getOrNull()?.also { remoteId = it }
            id?.let { runCatching { Backend.saveMessage(it, "user", t) } }
            val body = st.body(type, t, id, history, JSONArray())
            val live = Msg("assistant", ""); msgs.add(live); var cur = live
            fun upd(f: (Msg) -> Msg) { val i = msgs.indexOfFirst { it.id == cur.id }; cur = f(cur); if (i >= 0) msgs[i] = cur }
            runCatching {
                if (type == "text" || type == "ui") {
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
                    val j = Backend.call("/api/generate", body)
                    val jid = j.optString("jobId")
                    if (jid.isNotBlank()) { val done = Backend.pollJob(jid, false) { activity = "عم يتولّد… $it" }
                        upd { it.copy(text = done.optString("message").ifBlank { "جاهز." }, media = (listOfNotNull(done.optString("permanentMediaUrl").takeIf { u -> u.startsWith("http") }) + findMedia(done)).distinct()) } }
                    else upd { it.copy(text = j.optString("message").ifBlank { j.optString("chatReply").ifBlank { outputText(j).ifBlank { "تم." } } }, media = findMedia(j)) }
                }
            }.onFailure { e -> upd { it.copy(text = e.message ?: "صار خطأ", kind = "error") } }
            activity = null; busy = false
            id?.let { rid -> runCatching { Backend.saveMessage(rid, "assistant", cur.text, JSONObject().put("mediaUrls", JSONArray(cur.media))); Backend.touchChat(rid, null) } }
            cur.media.forEach { Local.addFile(ctx, it, CHAT_TYPES.first { c -> c.id == type }.label) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
            msgs.isEmpty() -> WebEmpty(type, Modifier.weight(1f), onType) { input = it }
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                items(msgs, key = { it.id }) { m -> MessageView(m, busy, onQuick = ::send, onApprove = {}) }
                if (busy) item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Muted); Spacer(Modifier.width(10.dp))
                    Text(activity ?: "ناجي عم يكتب…", color = Muted, style = MaterialTheme.typography.bodyMedium) } }
            }
        }
        WebComposer(input, { input = it }, busy, type, st.modelLabel(type), onModel = { showModels = true }, onSettings = { showSettings = true }, grounding = st.grounding,
            onGrounding = { st.grounding = !st.grounding; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }) { send(input) }
    }
    if (showModels) ModelSheet(type, st) { showModels = false }
    if (showSettings) SettingsSheet(type, st) { showSettings = false }
}

@Composable
fun WebEmpty(type: String, modifier: Modifier, onType: (String) -> Unit, pick: (String) -> Unit) =
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp)) {
        Text("شو بدك نشتغل اليوم؟", style = MaterialTheme.typography.headlineSmall, color = Ink)
        Text(CHAT_TYPES.first { it.id == type }.hint, style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.padding(top = 24.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CHAT_TYPES.forEach { c -> FilterChip(c.id == type, { onType(c.id) }, { Text(c.label) }, Modifier.heightIn(min = 40.dp), leadingIcon = { Icon(typeIcon(c.id), null, Modifier.size(18.dp)) }) } }
        Spacer(Modifier.height(24.dp))
        (if (type == "text") TEXT_STARTERS else TYPE_STARTERS[type].orEmpty()).forEach { s ->
            Surface(onClick = { pick(s.prompt) }, shape = RoundedCornerShape(16.dp), color = Raised, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(16.dp)) { Text(s.title, color = Ink, style = MaterialTheme.typography.bodyLarge); Text(s.desc, color = Muted, fontSize = 13.sp, lineHeight = 20.sp) } } }
    }

fun typeIcon(t: String) = when (t) { "image" -> Icons.Outlined.Image; "video" -> Icons.Outlined.Movie; "voice" -> Icons.Outlined.GraphicEq; "ui" -> Icons.Outlined.Web; else -> Icons.Outlined.Notes }

@Composable
fun WebComposer(input: String, onInput: (String) -> Unit, busy: Boolean, type: String, model: String, onModel: () -> Unit, onSettings: () -> Unit, grounding: Boolean, onGrounding: () -> Unit, onSend: () -> Unit) =
    Surface(color = Bar, shadowElevation = 6.dp, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp).animateContentSize()) {
            TextField(input, onInput, Modifier.fillMaxWidth().heightIn(min = 52.dp), placeholder = { Text(when (type) { "image" -> "اوصف الصورة…"; "video" -> "اوصف المشهد…"; "voice" -> "النص اللي بدك ينقرأ…"; "ui" -> "اوصف الواجهة…"; else -> "اسأل ناجي…" }) },
                maxLines = 6, colors = TextFieldDefaults.colors(focusedContainerColor = Bar, unfocusedContainerColor = Bar, focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent, unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onSettings) { Icon(Icons.Outlined.Tune, "إعدادات المحادثة", tint = Muted) }
                if (type == "text") IconToggleButton(grounding, { onGrounding() }) { Icon(Icons.Outlined.TravelExplore, if (grounding) "إيقاف البحث المباشر" else "بحث مباشر", tint = if (grounding) Accent else Muted) }
                AssistChip(onModel, { Text(model, fontSize = 13.sp) }, Modifier.heightIn(min = 40.dp), trailingIcon = { Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp)) }, shape = RoundedCornerShape(20.dp))
                Spacer(Modifier.weight(1f))
                FilledIconButton(onSend, Modifier.size(44.dp), enabled = input.isNotBlank() && !busy) { Icon(if (busy) Icons.Outlined.HourglassTop else Icons.AutoMirrored.Outlined.Send, "إرسال", Modifier.size(20.dp)) }
            }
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
            "ui" -> Triple(TEXT_TIERS, st.uiTier) { v: String -> st.uiTier = v }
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
            else -> { Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("بحث مباشر في Google", color = Ink); Text("نتائج حية مع المصادر", color = Muted, fontSize = 13.sp) }
                Switch(st.grounding, { st.grounding = it }) } }
        }
    }
}
