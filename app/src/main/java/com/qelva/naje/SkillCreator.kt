package com.qelva.naje

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * t415u «صانع المهارات»: create a skill from a short description or from the current conversation (Naje Lite asks ≤ 2 questions,
 * Naje Core writes SKILL.md), test it with vs without in the sandbox side by side, rate → improve → re-run (versions kept),
 * and tune the description so it triggers when it should (progressive disclosure: only name + description are always loaded).
 * Server: /v1/skills/… (naje-qv live, src/api/skills.ts). Every paid step shows its cost first.
 */
object SkillCreator {
    var open by mutableStateOf(false)
    /** Conversation to extract a skill from ([{role,text}]), set by the chat that opened us. */
    var history: JSONArray? = null
    /** When opened from a Naje Bot: attach/detach mode for that bot. */
    var botId: String? = null
    /** Optional skill ID to open directly in detail mode (e.g. from BotSkillsCatalogSheet). */
    var initialSkillId: String? = null
    var botSkills = mutableStateListOf<String>()
    fun show(history: JSONArray? = null, botId: String? = null, botSkills: List<String> = emptyList()) {
        this.history = history?.takeIf { it.length() > 0 }
        this.botId = botId
        this.initialSkillId = null
        this.botSkills.clear()
        this.botSkills.addAll(botSkills)
        open = true
    }
    fun showSkill(skillId: String, history: JSONArray? = null, botId: String? = null) {
        this.history = history?.takeIf { it.length() > 0 }
        this.botId = botId
        this.initialSkillId = skillId.trim().takeIf { it.isNotEmpty() }
        open = true
    }
    fun historyOf(msgs: List<Msg>) = JSONArray().apply { msgs.filter { it.text.isNotBlank() && (it.role == "user" || it.kind == "reply") }.takeLast(30).forEach { put(JSONObject().put("role", it.role).put("text", it.text.take(1200))) } }
}

private fun L(ar: String, en: String) = if (Lang.en) en else ar
private fun pts(v: Double) = if (v < 0.01) "<0.01" else if (v % 1.0 == 0.0) v.toInt().toString() else "%.2f".format(v).trimEnd('0').trimEnd('.')
private fun JSONArray?.objs() = this?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
private fun JSONArray?.strs() = this?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
private fun secs(ms: Int) = if (ms <= 0) "—" else "%.1f".format(ms / 1000.0) + L(" ث", "s")

@Composable fun SkillCreatorHost(preview: Boolean) {
    LaunchedEffect(Unit) { if (preview && PreviewFlags.sub.startsWith("skc")) SkillCreator.open = true }
    if (SkillCreator.open) SkillCreatorSheet(preview) { SkillCreator.open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun SkillCreatorSheet(preview: Boolean, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sub = if (preview) PreviewFlags.sub else ""
    var page by remember { mutableStateOf(when { sub.startsWith("skc-list") -> "list"; sub == "skc-tests" || sub == "skc-trigger" || sub == "skc-skill" -> "skill"; else -> "new" }) }
    val list = remember { mutableStateListOf<JSONObject>() }
    var cur by remember { mutableStateOf<JSONObject?>(if (page == "skill") SkcSample.skill() else null) }
    var costs by remember { mutableStateOf(if (preview) SkcSample.costs() else JSONObject()) }
    var err by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(!preview) }
    fun fail(t: Throwable) { if ((t as? ApiError)?.code == 402) PayGate.show = true; err = sanitizeBotCopy(t.message).ifBlank { L("تعذر إكمال العملية، حاول مرة أخرى.", "Couldn't complete the action, please try again.") } }
    fun open(id: String) { if (preview) { cur = SkcSample.skill(); page = "skill"; return }
        scope.launch { runCatching { Backend.v1Get("/skills/$id") }.onSuccess { cur = it; page = "skill" }.onFailure { fail(it) } } }
    LaunchedEffect(Unit) {
        val targetId = SkillCreator.initialSkillId
        if (preview) {
            list.addAll(SkcSample.list())
            if (!targetId.isNullOrBlank()) { cur = SkcSample.skill(); page = "skill" }
            return@LaunchedEffect
        }
        runCatching { Backend.v1Get("/skills").optJSONArray("data").objs() }.onSuccess { list.clear(); list.addAll(it) }.onFailure { fail(it) }
        runCatching { Backend.v1Get("/skills/costs") }.onSuccess { costs = it }
        loading = false
        if (!targetId.isNullOrBlank()) {
            SkillCreator.initialSkillId = null
            open(targetId)
        }
    }

    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = W.canvas, dragHandle = { NajeGrabber() }) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.94f)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page != "list") WIconBtn(if (Lang.en) Icons.Outlined.ChevronLeft else Icons.Outlined.ChevronRight, L("رجوع", "Back"), size = 32.dp, glyph = 20.dp, tint = W.zinc700) { page = "list"; err = null }
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(when (page) { "new" -> L("مهارة جديدة", "New skill"); "skill" -> cur?.optString("title")?.ifBlank { null } ?: L("المهارة", "Skill"); else -> L("صانع المهارات", "Skill creator") },
                        color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (page == "list") Text(SkillCreator.botId?.let { L("اختار المهارات اللي بدك المساعد يستخدمها.", "Pick the skills this assistant can use.") }
                        ?: L("علّم ناجي طريقة شغل بتتكرر عندك، وجرّبها قبل ما تعتمدها.", "Teach Naje a way of working you repeat, and test it first."), color = W.muted, fontSize = 12.sp)
                }
                WIconBtn(LuX, L("إغلاق", "Close"), size = 32.dp, glyph = 18.dp, tint = W.zinc700) { onClose() }
            }
            err?.let { Text(it, color = W.rose, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
            Box(Modifier.weight(1f)) {
                when (page) {
                    "new" -> SkcNew(preview, costs, ::fail) { saved -> list.add(0, saved); cur = saved; page = "skill"; err = null }
                    "skill" -> cur?.let { s -> SkcDetail(preview, s, costs, ::fail, onChange = { n -> cur = n; val i = list.indexOfFirst { it.optString("id") == n.optString("id") }; if (i >= 0) list[i] = n },
                        onDeleted = { list.removeAll { it.optString("id") == s.optString("id") }; cur = null; page = "list" }) }
                    else -> SkcList(preview, list, loading, onNew = { page = "new"; err = null }, onOpen = ::open, onErr = ::fail,
                        onBotsUpdated = { sid, bots -> val i = list.indexOfFirst { it.optString("id") == sid }; if (i >= 0) list[i] = JSONObject(list[i].toString()).put("bots", JSONArray(bots)) })
                }
            }
        }
    }
}

// ───────────── list ─────────────
@Composable private fun SkcList(preview: Boolean, list: List<JSONObject>, loading: Boolean, onNew: () -> Unit, onOpen: (String) -> Unit, onErr: (Throwable) -> Unit, onBotsUpdated: (skillId: String, bots: List<String>) -> Unit = { _, _ -> }) {
    val scope = rememberCoroutineScope()
    val bot = SkillCreator.botId
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, W.line, RoundedCornerShape(16.dp)).clickable(onClick = onNew).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(W.zinc100), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Add, null, Modifier.size(20.dp), tint = W.ink) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(L("مهارة جديدة", "New skill"), color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(if (SkillCreator.history != null) L("من وصف قصير، أو من هالمحادثة", "From a short description, or from this conversation") else L("احكيلي شو بدك ناجي يعمل، وهو بيكتبها", "Say what Naje should do; Naje writes it"), color = W.muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(L("مهاراتي", "My skills"), color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = W.ink, trackColor = W.zinc100)
        else if (list.isEmpty()) Text(L("لسّا ما عندك مهارات. أول مهارة بتاخد دقيقة.", "No skills yet. Your first one takes a minute."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 14.dp))
        list.forEach { s -> val id = s.optString("id")
            val qReport = parseBotQuarantineReport(s)
            val whenSummary = sanitizeBotCopy(s.optString("when").ifBlank { s.optString("description") })
            Row(Modifier.fillMaxWidth().clickable { onOpen(id) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(W.zinc100), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(17.dp), tint = W.zinc700) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(sanitizeBotCopy(s.optString("title").ifBlank { s.optString("name") }), color = W.ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                        Text("v" + s.optInt("version", 1), color = W.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        BotSkillQuarantineBadge(status = qReport.status)
                    }
                    Text(whenSummary, color = W.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
                }
                if (bot != null) {
                    val on = id in SkillCreator.botSkills
                    Switch(on, { v -> if (!qReport.status.canActivate && v) return@Switch
                        val snapshot = SkillCreator.botSkills.toList()
                        val optimistic = nextBotSkills(snapshot, id, v)
                        val nextBots = nextSkillBots(s.optJSONArray("bots").strs(), bot, v)
                        SkillCreator.botSkills.clear()
                        SkillCreator.botSkills.addAll(optimistic)
                        if (!preview) scope.launch { runCatching {
                            Bots.update(bot, JSONObject().put("skills", JSONArray(optimistic)))
                            try {
                                Backend.send("/v1/skills/$id", JSONObject().put("bots", JSONArray(nextBots)), "PATCH")
                            } catch (e: Throwable) {
                                runCatching { Bots.update(bot, JSONObject().put("skills", JSONArray(snapshot))) }
                                throw e
                            }
                        }.onSuccess { onBotsUpdated(id, nextBots) }
                            .onFailure { SkillCreator.botSkills.clear(); SkillCreator.botSkills.addAll(snapshot); onErr(it) } } },
                        enabled = canToggleBotSkill(qReport.status.canActivate, on),
                        colors = SwitchDefaults.colors(checkedTrackColor = W.ink, checkedThumbColor = W.inverse, uncheckedBorderColor = W.line))
                } else Icon(if (Lang.en) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft, null, Modifier.size(18.dp), tint = W.muted)
            }
            NajeDivider()
        }
    }
}

@Composable private fun SkcBubble(mine: Boolean, text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Text(text, Modifier.fillMaxWidth(if (mine) .86f else .92f).clip(RoundedCornerShape(16.dp)).background(if (mine) W.ink else W.zinc100).padding(horizontal = 12.dp, vertical = 8.dp),
            color = if (mine) W.inverse else W.ink, fontSize = 13.5.sp, lineHeight = 19.sp)
    }
}

// ───────────── create ─────────────
@Composable private fun SkcNew(preview: Boolean, costs: JSONObject, onErr: (Throwable) -> Unit, onSaved: (JSONObject) -> Unit) {
    val scope = rememberCoroutineScope()
    val sub = if (preview) PreviewFlags.sub else ""
    val hasChat = SkillCreator.history != null || sub == "skc-new-chat"
    var mode by remember { mutableStateOf(when { sub == "skc-new-chat" -> "chat"; sub == "skc-manual" -> "manual"; else -> "desc" }) }
    val fromChat = mode == "chat"
    var text by remember { mutableStateOf(if (preview) "مهارة بتكتب ردود خدمة عملاء لمطعمي على إنستغرام" else "") }
    var questions by remember { mutableStateOf(if (sub == "skc-new-q") listOf("الردود بدك ياها باللهجة ولا بالفصحى؟", "في أشياء ممنوع الرد يحكيها، متل الأسعار أو مواعيد التوصيل؟") else emptyList()) }
    val answers = remember { mutableStateListOf("", "") }
    var draft by remember { mutableStateOf(if (sub == "skc-draft") SkcSample.skill() else null) }
    var busy by remember { mutableStateOf(false) }
    var spent by remember { mutableStateOf(0.0) }
    var sendFailed by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(sub == "skc-new-q" || sub == "skc-draft") }
    fun run(skipQ: Boolean = false) {
        if (busy) return
        if (preview) { if (questions.isEmpty() && !skipQ) questions = listOf("الردود بدك ياها باللهجة ولا بالفصحى؟") else { questions = emptyList(); draft = SkcSample.skill() }; return }
        busy = true
        sendFailed = false
        scope.launch { runCatching {
            val body = JSONObject().put("text", if (fromChat) text.ifBlank { "" } else text)
            if (fromChat) body.put("history", SkillCreator.history ?: JSONArray())
            if (questions.isNotEmpty()) body.put("answers", JSONArray().apply { questions.forEachIndexed { i, q -> put(JSONObject().put("q", q).put("a", answers.getOrElse(i) { "" })) } })
            if (skipQ) body.put("skip_questions", true)
            Backend.v1("/skills/draft", body)
        }.onSuccess { j -> spent += j.optDouble("points", 0.0)
            val qs = j.optJSONArray("questions").strs()
            val d = j.optJSONObject("draft")
            when {
                qs.isNotEmpty() -> { questions = qs; answers.clear(); answers.addAll(qs.map { "" }) }
                d != null -> { questions = emptyList(); draft = d }
                else -> { answers.clear(); if (questions.isEmpty()) sent = false; sendFailed = true; onErr(IllegalStateException("empty_draft")) }
            }
        }.onFailure { if (questions.isEmpty()) sent = false; sendFailed = true; onErr(it) }; busy = false }
    }
    fun sendBox() {
        val v = box.trim(); if (v.isBlank() || busy || draft != null) return
        box = ""
        if (!sent) { text = v; sent = true; run() }
        else if (questions.isEmpty()) { text = v; sent = true; run() }
        else {
            val i = answers.indexOfFirst { it.isBlank() }
            if (i >= 0) { answers[i] = v.take(600); if (answers.all { it.isNotBlank() }) run() }
        }
    }
    // Stable across recompositions: `JSONObject` has no value `equals()`, so a fresh
    // instance here would reset every field of the manual form on any recomposition.
    val emptyManualInitial = remember { JSONObject() }
    Column(Modifier.fillMaxSize()) {
        val d = draft
        if (d == null && mode == "manual") {
            SkcSkillMdEditorForm(
                initial = emptyManualInitial,
                preview = preview,
                busy = busy,
                modeTabs = buildList {
                    add("desc" to L("من وصف قصير", "From description"))
                    if (hasChat) add("chat" to L("من هالمحادثة", "From this chat"))
                    add("manual" to L("كتابة SKILL.md", "Write SKILL.md"))
                },
                activeMode = mode,
                onModeChange = { mode = it },
                onBack = null,
                onSave = { payload ->
                    if (preview) { onSaved(payload.put("id", "us_new").put("version", 1).put("status", "quarantined")); return@SkcSkillMdEditorForm }
                    busy = true
                    scope.launch {
                        runCatching { Backend.v1("/skills", payload) }
                            .onSuccess(onSaved)
                            .onFailure(onErr)
                        busy = false
                    }
                },
            )
        } else if (d == null) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()).clip(CircleShape).background(W.zinc100).padding(3.dp)) {
                    val modes = buildList {
                        add("desc" to L("من وصف قصير", "From description"))
                        if (hasChat) add("chat" to L("من هالمحادثة", "From this chat"))
                        add("manual" to L("كتابة SKILL.md", "Write SKILL.md"))
                    }
                    modes.forEach { (k, l) ->
                        Text(l, color = if (mode == k) W.ink else W.muted, fontSize = 12.5.sp, fontWeight = if (mode == k) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.clip(CircleShape).background(if (mode == k) W.surface else Color.Transparent).clickable { mode = k }.padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                }
                SkcBubble(false, if (fromChat) L("قرأت المحادثة. بدك تزيد إشي قبل ما أكتب المهارة؟", "I read the chat. Anything to add before I write the skill?")
                    else L("شو بدك المهارة تعمل، وإيمتى ناجي لازم يستخدمها؟", "What should the skill do, and when should Naje use it?"))
                if (sent && text.isNotBlank()) SkcBubble(true, text)
                questions.forEachIndexed { i, q ->
                    SkcBubble(false, q)
                    if (answers.getOrElse(i) { "" }.isNotBlank()) SkcBubble(true, answers[i])
                }
                if (busy) Text(L("ناجي عم يكتب…", "Naje is writing…"), color = W.muted, fontSize = 12.sp)
                if (sendFailed) TextButton({ sendFailed = false; run() }, enabled = !busy) { Text(L("إعادة المحاولة", "Retry"), color = W.ink) }
                CostLine(L("كتابة المسودة", "Writing the draft"), costs.optDouble("draft_max_points", 0.0), spent)
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(box, { box = it.take(4000) }, Modifier.weight(1f), minLines = 1, maxLines = 4, shape = RoundedCornerShape(16.dp),
                    placeholder = { Text(if (!sent) L("مثلاً: كل ما أبعتلك فاتورة، طلّعلي جدول", "e.g. whenever I send an invoice, extract a table") else L("جاوب ناجي…", "Answer Naje…"), color = W.muted, fontSize = 13.sp) })
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(44.dp).clip(CircleShape).background(W.ink).clickable(enabled = !busy && (box.isNotBlank() || fromChat)) { if (box.isBlank() && fromChat && !sent) { sent = true; run() } else sendBox() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ArrowUpward, null, tint = W.inverse, modifier = Modifier.size(20.dp)) }
            }
            if (questions.isNotEmpty()) TextButton({ run(skipQ = true) }, Modifier.padding(horizontal = 12.dp), enabled = !busy) { Text(L("تخطّى الأسئلة واكتب الملف", "Skip and write the file"), color = W.muted) }
        } else {
            SkcSkillMdEditorForm(
                initial = d,
                preview = preview,
                busy = busy,
                modeTabs = emptyList(),
                activeMode = mode,
                onModeChange = {},
                onBack = { draft = null },
                onSave = { payload ->
                    if (preview) { onSaved(SkcSample.skill()); return@SkcSkillMdEditorForm }
                    busy = true
                    scope.launch {
                        runCatching { Backend.v1("/skills", payload) }
                            .onSuccess(onSaved)
                            .onFailure(onErr)
                        busy = false
                    }
                },
            )
        }
    }
}

/** Shared SKILL.md form (`name`, `when`, `tools`, `body` + live `SKILL.md` preview & validation, P05-01/P05-04). */
@Composable private fun SkcSkillMdEditorForm(
    initial: JSONObject,
    preview: Boolean,
    busy: Boolean,
    modeTabs: List<Pair<String, String>>,
    activeMode: String,
    onModeChange: (String) -> Unit,
    onBack: (() -> Unit)?,
    onSave: (JSONObject) -> Unit,
) {
    var title by remember(initial) { mutableStateOf(initial.optString("title")) }
    var name by remember(initial) { mutableStateOf(initial.optString("name")) }
    var whenText by remember(initial) { mutableStateOf(initial.optString("when").ifBlank { initial.optString("description") }) }
    var toolsText by remember(initial) { mutableStateOf(initial.optJSONArray("tools").strs().joinToString(", ")) }
    var body by remember(initial) { mutableStateOf(initial.optString("body")) }
    var validationErrors by remember { mutableStateOf<List<String>>(emptyList()) }

    val parsedTools = remember(toolsText) { parseSkillToolsInput(toolsText) }
    val skillMdPreview = remember(name, title, whenText, toolsText, body) {
        formatBotSkillMarkdown(
            name = name.ifBlank { title.ifBlank { "my-skill" } },
            whenText = whenText,
            body = body,
            tools = parsedTools,
            version = 1,
            title = title,
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 24.dp)) {
        if (modeTabs.isNotEmpty()) {
            Row(Modifier.padding(bottom = 10.dp).horizontalScroll(rememberScrollState()).clip(CircleShape).background(W.zinc100).padding(3.dp)) {
                modeTabs.forEach { (k, l) ->
                    Text(l, color = if (activeMode == k) W.ink else W.muted, fontSize = 12.5.sp, fontWeight = if (activeMode == k) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clip(CircleShape).background(if (activeMode == k) W.surface else Color.Transparent).clickable { onModeChange(k) }.padding(horizontal = 14.dp, vertical = 7.dp))
                }
            }
        }
        Text(
            L(
                "اكتب حقول SKILL.md: المعرّف (name)، متى تشتغل (when)، والمحتوى (body). المهارة بتمرق بفحص الحجر الأمني قبل التفعيل.",
                "Write SKILL.md fields: name, when, and body. New skills pass quarantine review before activation.",
            ),
            color = W.muted, fontSize = 12.5.sp, lineHeight = 18.sp,
        )
        Field(L("العنوان (اختياري)", "Title (optional)"), title) { title = it.take(80) }
        Field(L("المعرّف (name)", "Name (slug)"), name, mono = true) { name = sanitizeSkillSlug(it) }
        Field(L("متى تشتغل (when)", "When it triggers (when)"), whenText, lines = 3) { whenText = it.take(1024); validationErrors = emptyList() }
        Field(L("الأدوات (tools — اختياري، مفصولة بفاصلة)", "Tools (optional, comma-separated)"), toolsText, mono = true) { toolsText = it.take(400) }
        Field(L("المحتوى (body · SKILL.md)", "Body (SKILL.md instructions)"), body, lines = 8, mono = true) { body = it.take(30000); validationErrors = emptyList() }
        initial.optJSONArray("files").objs().takeIf { it.isNotEmpty() }?.let { fs ->
            Text(L("ملفات مرفقة: ", "Files: ") + fs.joinToString("، ") { it.optString("path") }, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        BotSkillMdPreviewBox(markdown = skillMdPreview)
        if (validationErrors.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            validationErrors.forEach { msg ->
                Text("• $msg", color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(vertical = 1.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkcButton(L("احفظ المهارة", "Save skill"), busy) {
                val effectiveSlug = sanitizeSkillSlug(name.ifBlank { title })
                val check = validateBotSkillFields(effectiveSlug, whenText, body)
                if (!check.valid) {
                    validationErrors = check.errors(Lang.en)
                    return@SkcButton
                }
                val payload = JSONObject(initial.toString())
                    .put("name", effectiveSlug)
                    .put("title", title.trim().ifBlank { effectiveSlug })
                    .put("when", whenText.trim())
                    .put("description", whenText.trim())
                    .put("body", body.trim())
                    .put("tools", JSONArray(parsedTools))
                    .put("skill_md", skillMdPreview)
                onSave(payload)
            }
            if (onBack != null) {
                TextButton(onBack) { Text(L("ارجع للوصف", "Back to description"), color = W.muted) }
            }
        }
    }
}

// ───────────── detail: skill / tests / trigger ─────────────
@Composable private fun SkcDetail(preview: Boolean, s: JSONObject, costs: JSONObject, onErr: (Throwable) -> Unit, onChange: (JSONObject) -> Unit, onDeleted: () -> Unit) {
    val sub = if (preview) PreviewFlags.sub else ""
    var tab by remember { mutableIntStateOf(when (sub) { "skc-tests" -> 1; "skc-trigger" -> 2; else -> 0 }) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).clip(CircleShape).background(W.zinc100).padding(3.dp)) {
            listOf(L("المهارة", "Skill"), L("الاختبارات", "Tests"), L("التفعيل", "Triggering")).forEachIndexed { i, l ->
                Text(l, color = if (tab == i) W.ink else W.muted, fontSize = 12.5.sp, fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.clip(CircleShape).background(if (tab == i) W.surface else Color.Transparent).clickable { tab = i }.padding(horizontal = 14.dp, vertical = 7.dp)) } }
        Box(Modifier.weight(1f)) {
            when (tab) {
                1 -> SkcTests(preview, s, costs, onErr, onChange)
                2 -> SkcTrigger(preview, s, costs, onErr, onChange)
                else -> SkcBody(preview, s, onErr, onChange, onDeleted)
            }
        }
    }
}

@Composable private fun SkcBody(preview: Boolean, s: JSONObject, onErr: (Throwable) -> Unit, onChange: (JSONObject) -> Unit, onDeleted: () -> Unit) {
    val scope = rememberCoroutineScope()
    val skillId = s.optString("id")
    val currentVersion = s.optInt("version", 1).coerceAtLeast(1)
    var name by remember(s) { mutableStateOf(s.optString("name")) }
    var whenText by remember(s) { mutableStateOf(s.optString("when").ifBlank { s.optString("description") }) }
    var toolsText by remember(s) { mutableStateOf(s.optJSONArray("tools").strs().joinToString(", ")) }
    var body by remember(s) { mutableStateOf(s.optString("body")) }
    var quarantine by remember(s) { mutableStateOf(parseBotQuarantineReport(s)) }
    var checkingQuarantine by remember { mutableStateOf(false) }
    var versions by remember(s) { mutableStateOf(parseBotSkillVersions(s, currentVersion = currentVersion)) }
    var rollingBackVersion by remember { mutableStateOf<Int?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(false) }

    val initialWhen = s.optString("when").ifBlank { s.optString("description") }
    val initialTools = s.optJSONArray("tools").strs().joinToString(", ")
    val dirty = name != s.optString("name") || whenText != initialWhen || body != s.optString("body") || toolsText != initialTools
    val parsedTools = remember(toolsText) { parseSkillToolsInput(toolsText) }
    val skillMdPreview = remember(name, whenText, toolsText, body, currentVersion, s) {
        formatBotSkillMarkdown(
            name = name.ifBlank { s.optString("name") },
            whenText = whenText,
            body = body,
            tools = parsedTools,
            version = currentVersion,
            title = s.optString("title"),
        )
    }

    LaunchedEffect(skillId, currentVersion, preview) {
        if (preview || skillId.isBlank()) return@LaunchedEffect
        when (val res = BotApi.listSkillVersions(skillId, currentVersion = currentVersion)) {
            is BotApiResult.Success -> if (res.data.isNotEmpty()) versions = res.data
            else -> Unit
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text(L("نسخة ", "Version ") + currentVersion + " · " + name, color = W.muted, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(10.dp))

        // Quarantine status card (P05-04)
        BotSkillQuarantineCard(
            report = quarantine,
            busy = checkingQuarantine,
            onRefresh = {
                if (preview) {
                    statusNotice = L("حالة الفحص محدّثة.", "Quarantine status is up to date.")
                    return@BotSkillQuarantineCard
                }
                checkingQuarantine = true
                statusNotice = null
                scope.launch {
                    when (val res = BotApi.getSkillQuarantineStatus(skillId)) {
                        is BotApiResult.Success -> quarantine = res.data
                        is BotApiResult.ComingSoon -> statusNotice = if (Lang.en) res.messageEn else res.messageAr
                        is BotApiResult.Error -> statusNotice = res.error.message(Lang.en)
                    }
                    checkingQuarantine = false
                }
            },
        )

        statusNotice?.let { msg ->
            Text(msg, color = W.zinc700, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }

        // SKILL.md fields: name, when, tools, body (P05-01, P05-04)
        Field(L("المعرّف (name)", "Name (slug)"), name, mono = true) { name = sanitizeSkillSlug(it) }
        Field(L("متى تشتغل (when · ناجي بيشوفه دايماً)", "When it triggers (always visible to Naje)"), whenText, lines = 3) { whenText = it.take(1024) }
        Field(L("الأدوات (tools — اختياري)", "Tools (optional)"), toolsText, mono = true) { toolsText = it.take(400) }
        Field(L("المحتوى (body · SKILL.md)", "Body (loaded when relevant)"), body, lines = 10, mono = true) { body = it.take(30000) }

        Spacer(Modifier.height(10.dp))
        BotSkillMdPreviewBox(markdown = skillMdPreview)

        if (dirty) {
            Spacer(Modifier.height(12.dp))
            SkcButton(L("احفظ كنسخة جديدة", "Save as new version"), busy) {
                val check = validateBotSkillFields(name, whenText, body)
                if (!check.valid) {
                    statusNotice = check.errors(Lang.en).firstOrNull()
                    return@SkcButton
                }
                if (preview) {
                    val nextVer = currentVersion + 1
                    val updatedHist = JSONArray(s.optJSONArray("history")?.toString() ?: "[]").put(
                        JSONObject()
                            .put("version", currentVersion)
                            .put("when", initialWhen)
                            .put("description", initialWhen)
                            .put("body", s.optString("body"))
                            .put("at", System.currentTimeMillis())
                            .put("note", L("تعديل يدوي", "Manual edit")),
                    )
                    onChange(
                        JSONObject(s.toString())
                            .put("name", sanitizeSkillSlug(name))
                            .put("when", whenText.trim())
                            .put("description", whenText.trim())
                            .put("body", body.trim())
                            .put("tools", JSONArray(parsedTools))
                            .put("version", nextVer)
                            .put("history", updatedHist),
                    )
                    return@SkcButton
                }
                busy = true
                statusNotice = null
                scope.launch {
                    val patch = JSONObject()
                        .put("name", sanitizeSkillSlug(name))
                        .put("when", whenText.trim())
                        .put("description", whenText.trim())
                        .put("body", body.trim())
                        .put("tools", JSONArray(parsedTools))
                        .put("skill_md", skillMdPreview)
                        .put("note", L("تعديل يدوي", "Manual edit"))
                    runCatching { Backend.send("/v1/skills/$skillId", patch, "PATCH") }
                        .onSuccess { onChange(it); statusNotice = L("تم حفظ النسخة الجديدة.", "Saved new version.") }
                        .onFailure(onErr)
                    busy = false
                }
            }
        }

        // Version history & one-tap rollback (P05-07)
        Spacer(Modifier.height(16.dp))
        BotSkillVersionsCard(
            currentVersion = currentVersion,
            versions = versions,
            rollingBackVersion = rollingBackVersion,
            onRollback = { target ->
                if (preview) {
                    val nextVer = currentVersion + 1
                    val updatedHist = JSONArray(s.optJSONArray("history")?.toString() ?: "[]").put(
                        JSONObject()
                            .put("version", currentVersion)
                            .put("when", whenText)
                            .put("description", whenText)
                            .put("body", body)
                            .put("at", System.currentTimeMillis())
                            .put("note", L("قبل استرجاع v${target.version}", "Before rollback to v${target.version}")),
                    )
                    onChange(
                        JSONObject(s.toString())
                            .put("when", target.whenText.ifBlank { whenText })
                            .put("description", target.whenText.ifBlank { whenText })
                            .put("body", target.body.ifBlank { body })
                            .put("version", nextVer)
                            .put("history", updatedHist),
                    )
                    statusNotice = L("تم استرجاع النسخة v${target.version}.", "Rolled back to v${target.version}.")
                    return@BotSkillVersionsCard
                }
                rollingBackVersion = target.version
                statusNotice = null
                scope.launch {
                    when (
                        val res = BotApi.rollbackSkillVersion(
                            skillId,
                            target.version,
                            fallbackSnapshot = target,
                            expectedCurrentVersion = currentVersion,
                        )
                    ) {
                        is BotApiResult.Success -> {
                            val returned = res.data
                            val refreshed = if (returned.has("body") || returned.has("description")) returned
                            else runCatching { Backend.v1Get("/skills/$skillId") }.getOrDefault(returned)
                            onChange(refreshed)
                            statusNotice = L("تم استرجاع النسخة v${target.version} بنجاح.", "Rolled back to v${target.version}.")
                        }
                        is BotApiResult.ComingSoon -> {
                            statusNotice = if (Lang.en) res.messageEn else res.messageAr
                        }
                        is BotApiResult.Error -> {
                            statusNotice = res.error.message(Lang.en)
                        }
                    }
                    rollingBackVersion = null
                }
            },
        )

        TextButton({ ask = true }, Modifier.padding(top = 18.dp)) { Icon(Icons.Outlined.DeleteOutline, null, tint = W.rose); Spacer(Modifier.width(6.dp)); Text(L("احذف المهارة", "Delete skill"), color = W.rose) }
    }
    if (ask) AlertDialog({ ask = false }, containerColor = W.canvas,
        confirmButton = { TextButton({ ask = false; if (preview) onDeleted() else scope.launch { runCatching { Backend.send("/v1/skills/$skillId", JSONObject(), "DELETE") }.onSuccess { onDeleted() }.onFailure(onErr) } }) { Text(L("احذف", "Delete"), color = W.rose) } },
        dismissButton = { TextButton({ ask = false }) { Text(L("إلغاء", "Cancel"), color = W.ink) } },
        title = { Text(L("نحذف «${s.optString("title")}»؟", "Delete “${s.optString("title")}”?"), color = W.ink) },
        text = { Text(L("بتنشال من المساعدين المربوطة فيها، وما بترجع.", "It is removed from any assistants using it, for good."), color = W.zinc700) })
}

@Composable private fun SkcTests(preview: Boolean, s: JSONObject, costs: JSONObject, onErr: (Throwable) -> Unit, onChange: (JSONObject) -> Unit) {
    val scope = rememberCoroutineScope()
    val id = s.optString("id")
    var cases by remember(s) { mutableStateOf(s.optJSONArray("evals").objs()) }
    var quote by remember { mutableStateOf<JSONObject?>(if (preview) SkcSample.quote() else null) }
    val iters = s.optJSONArray("iterations").objs()
    var shown by remember(s) { mutableStateOf(iters.lastOrNull()) }
    var busy by remember { mutableStateOf<String?>(null) }
    val rating = remember(shown) { mutableStateMapOf<String, String>() }
    val comments = remember(shown) { mutableStateMapOf<String, String>() }
    var general by remember(shown) { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var quoteError by remember { mutableStateOf(false) }
    fun refreshQuote() {
        if (preview || cases.isEmpty()) return
        quoteError = false
        scope.launch { runCatching { Backend.v1Get("/skills/$id/tests/quote") }.onSuccess { quote = it; quoteError = false }.onFailure { quoteError = true } }
    }
    LaunchedEffect(id, cases.size) { refreshQuote() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text(L("ناجي بيجرّب كل حالة مرتين بنفس الوقت: مرة مع المهارة ومرة بدونها، بالـ sandbox، وبيحطّهم جنب بعض.", "Each case runs twice in parallel in the sandbox, with and without the skill, side by side."), color = W.muted, fontSize = 12.5.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(12.dp))
        if (cases.isEmpty()) {
            CostLine(L("كتابة حالات الاختبار", "Writing test cases"), costs.optDouble("plan_max_points", 0.0), 0.0)
            Spacer(Modifier.height(8.dp))
            SkcButton(L("خلّي ناجي يكتب ٢–٣ حالات", "Let Naje write 2–3 cases"), busy == "plan", enabled = busy == null) {
                if (preview) { cases = SkcSample.skill().optJSONArray("evals").objs(); return@SkcButton }
                if (busy != null) return@SkcButton
                busy = "plan"; scope.launch { runCatching { Backend.v1("/skills/$id/tests/plan") }
                    .onSuccess { j -> val fresh = j.optJSONArray("cases") ?: JSONArray(); cases = fresh.objs(); quote = j.optJSONObject("quote") ?: quote; quoteError = false; onChange(mergeSkillEvals(s, fresh)) }
                    .onFailure(onErr); busy = null } }
        } else {
            cases.forEachIndexed { i, c -> Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, W.line, RoundedCornerShape(14.dp)).padding(12.dp)) {
                Text("${i + 1}. " + c.optString("id"), color = W.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Text(c.optString("prompt"), color = W.zinc800, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                c.optJSONArray("checks").strs().forEach { k -> Text("· $k", color = W.muted, fontSize = 12.sp) }
            } }
            quote?.let { q -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(W.zinc50).border(1.dp, W.line, RoundedCornerShape(14.dp)).padding(12.dp)) {
                Text(L("قبل ما تشغّل", "Before you run"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(L("${q.optInt("cases")} حالات × مع وبدون = ${q.optInt("runs")} تشغيلات", "${q.optInt("cases")} cases × with/without = ${q.optInt("runs")} runs"), color = W.zinc700, fontSize = 12.5.sp)
                Text(L("تقريباً ${pts(q.optFiniteDouble("estimate_points"))} نقطة · الحد الأعلى ${pts(q.optFiniteDouble("max_points"))} — بينخصم بس اللي بينصرف فعلاً", "About ${pts(q.optFiniteDouble("estimate_points"))} pts · at most ${pts(q.optFiniteDouble("max_points"))}; only what is used is charged"), color = W.muted, fontSize = 12.sp)
            } }
            if (!preview && cases.isNotEmpty() && quote == null) {
                if (quoteError) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L("تعذّر تحميل التسعيرة.", "Couldn't load pricing."), color = W.rose, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    TextButton({ refreshQuote() }) { Text(L("إعادة المحاولة", "Retry"), color = W.ink) }
                } else Text(L("عم حمّل التسعيرة…", "Loading pricing…"), color = W.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            SkcButton(if (iters.isEmpty()) L("شغّل الاختبارات", "Run tests") else L("شغّل كمان مرة", "Run again"), busy == "run", enabled = busy == null && (preview || quote != null)) {
                if (preview) return@SkcButton
                if (busy != null) return@SkcButton
                busy = "run"; val tid = "skc-$id-${System.currentTimeMillis()}"
                BgTasks.start(tid, "skills", L("اختبار مهارة ", "Testing skill ") + s.optString("title")); BgTasks.update(tid, listOf(L("عم شغّل ${cases.size * 2} تشغيلات بنفس الوقت…", "Running ${cases.size * 2} runs in parallel…")))
                scope.launch { runCatching { Backend.v1("/skills/$id/tests/run", JSONObject().put("max_points", skillTestsMaxPoints(quote))) }
                    .onSuccess { it2 -> shown = it2; BgTasks.finish(tid); runCatching { Backend.v1Get("/skills/$id") }.onSuccess(onChange) }
                    .onFailure { BgTasks.finish(tid, "failed"); if ((it as? ApiError)?.errorCode == "quote_changed" || it.message?.contains("السعر") == true) runCatching { quote = Backend.v1Get("/skills/$id/tests/quote") }; onErr(it) }; busy = null } }
        }
        if (iters.size > 1) Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState())) { iters.forEach { it2 -> val on = shown?.optInt("n") == it2.optInt("n")
            Text(L("جولة ", "Round ") + it2.optInt("n") + " · v" + it2.optInt("version"), color = if (on) W.inverse else W.zinc700, fontSize = 12.sp,
                modifier = Modifier.padding(end = 6.dp).clip(CircleShape).background(if (on) W.ink else W.zinc100).clickable { shown = it2 }.padding(horizontal = 12.dp, vertical = 6.dp)) } }
        shown?.let { r ->
            val sm = r.optJSONObject("summary") ?: JSONObject()
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, W.line, RoundedCornerShape(14.dp)).padding(12.dp)) {
                Stat(L("مع المهارة", "With skill"), if (sm.isNull("with_pass")) "—" else "${sm.optInt("with_pass")}٪", secs(sm.optInt("with_ms")), Modifier.weight(1f), strong = true)
                Box(Modifier.width(1.dp).height(44.dp).background(W.line))
                Stat(L("بدونها", "Without"), if (sm.isNull("without_pass")) "—" else "${sm.optInt("without_pass")}٪", secs(sm.optInt("without_ms")), Modifier.weight(1f))
            }
            Text(L("انصرف ${pts(r.optFiniteDouble("points"))} نقطة على هالجولة", "This round used ${pts(r.optFiniteDouble("points"))} pts"), color = W.muted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 6.dp))
            r.optJSONArray("cases").objs().forEach { c -> val cid = c.optString("id")
                Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, W.line, RoundedCornerShape(16.dp)).padding(12.dp)) {
                    Text(c.optString("prompt"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RunCol(L("مع المهارة", "With skill"), c.optJSONObject("with_skill") ?: JSONObject(), Modifier.weight(1f), strong = true)
                        RunCol(L("بدونها", "Without"), c.optJSONObject("without_skill") ?: JSONObject(), Modifier.weight(1f))
                    }
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(L("رأيك:", "Your take:"), color = W.muted, fontSize = 12.sp); Spacer(Modifier.width(8.dp))
                        listOf("good" to L("منيح", "Good"), "bad" to L("بدها شغل", "Needs work")).forEach { (k, l) -> val on = rating[cid] == k
                            Text(l, color = if (on) W.inverse else W.zinc700, fontSize = 12.sp, modifier = Modifier.padding(end = 6.dp).clip(CircleShape).background(if (on) W.ink else W.zinc100)
                                .clickable { if (on) rating.remove(cid) else rating[cid] = k }.padding(horizontal = 12.dp, vertical = 5.dp)) } }
                    OutlinedTextField(comments[cid] ?: "", { comments[cid] = it.take(1000) }, Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(12.dp),
                        placeholder = { Text(L("شو بدك يتغيّر بهالنتيجة؟ (اختياري)", "What should change here? (optional)"), color = W.muted, fontSize = 12.5.sp) }, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp))
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(general, { general = it.take(1500) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), minLines = 2,
                placeholder = { Text(L("ملاحظة عامة على المهارة (اختياري)", "Overall comment (optional)"), color = W.muted, fontSize = 12.5.sp) })
            Spacer(Modifier.height(10.dp))
            CostLine(L("تحسين المهارة", "Improving the skill"), costs.optDouble("improve_max_points", 0.0), 0.0)
            Spacer(Modifier.height(8.dp))
            SkcButton(L("حسّن المهارة من ملاحظاتي", "Improve from my feedback"), busy == "improve", enabled = busy == null && (rating.isNotEmpty() || comments.values.any { it.isNotBlank() } || general.isNotBlank())) {
                if (preview) { note = "صارت الردود أقصر وبتسأل عن رقم الطلب قبل أي وعد."; return@SkcButton }
                if (busy != null) return@SkcButton
                val rv = JSONArray(); r.optJSONArray("cases").objs().forEach { c -> val cid = c.optString("id"); rv.put(JSONObject().put("id", cid).put("rating", rating[cid] ?: JSONObject.NULL).put("comment", comments[cid] ?: "")) }
                busy = "improve"; scope.launch { runCatching { Backend.v1("/skills/$id/improve", JSONObject().put("iteration", r.optInt("n")).put("reviews", rv).put("comment", general)) }
                    .onSuccess { n -> note = n.optString("note").ifBlank { null }; onChange(n) }.onFailure(onErr); busy = null } }
            note?.let { Text(L("نسخة جديدة: ", "New version: ") + it + L(" شغّل الاختبارات كمان مرة لتقارن.", " Run the tests again to compare."), color = W.zinc700, fontSize = 12.5.sp, modifier = Modifier.padding(top = 8.dp)) }
        }
    }
}

@Composable private fun Stat(label: String, big: String, small: String, modifier: Modifier, strong: Boolean = false) = Column(modifier.padding(horizontal = 8.dp)) {
    Text(label, color = W.muted, fontSize = 11.5.sp)
    Text(big, color = if (strong) W.ink else W.zinc700, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Text(L("متوسط الوقت ", "avg ") + small, color = W.muted, fontSize = 11.sp)
}

@Composable private fun RunCol(label: String, r: JSONObject, modifier: Modifier, strong: Boolean = false) {
    var more by remember { mutableStateOf(false) }
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(if (strong) W.zinc50 else W.canvas).border(1.dp, if (strong) W.zinc300 else W.line, RoundedCornerShape(12.dp)).padding(10.dp)) {
        Text(label, color = if (strong) W.ink else W.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        Text(secs(r.optInt("ms")) + " · " + pts(r.optFiniteDouble("points")) + L(" نقطة", " pts"), color = W.muted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(6.dp))
        Text(r.optString("output"), color = W.zinc800, fontSize = 12.sp, lineHeight = 17.sp, maxLines = if (more) Int.MAX_VALUE else 7, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { more = !more })
        r.optJSONArray("checks").objs().forEach { k -> Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
            Icon(if (k.optBoolean("passed")) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel, null, Modifier.size(14.dp).padding(top = 1.dp), tint = if (k.optBoolean("passed")) W.emerald else W.rose)
            Spacer(Modifier.width(4.dp)); Text(k.optString("text"), color = W.zinc700, fontSize = 11.sp, lineHeight = 15.sp) } }
    }
}

@Composable private fun SkcTrigger(preview: Boolean, s: JSONObject, costs: JSONObject, onErr: (Throwable) -> Unit, onChange: (JSONObject) -> Unit) {
    val scope = rememberCoroutineScope()
    val id = s.optString("id")
    var res by remember(s) { mutableStateOf(s.optJSONObject("trigger")?.takeIf { it.has("best") }) }
    var busy by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text(L("ناجي ما بيحمّل كل مهاراتك بكل رسالة: بيشوف الاسم والوصف بس، وبيفتح المهارة لما طلبك يناسبها. هون منتأكد إنها بتشتغل لما لازم، وما بتشتغل لما مش لازم.",
            "Naje only sees each skill's name and description, and opens the skill when your request fits. Here we check it triggers when it should, and not when it shouldn't."), color = W.muted, fontSize = 12.5.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(12.dp))
        CostLine(L("تحسين الوصف", "Tuning the description"), costs.optDouble("trigger_max_points", 0.0), 0.0)
        Spacer(Modifier.height(8.dp))
        SkcButton(if (res == null) L("جرّب الوصف وحسّنه", "Test and tune the description") else L("جرّب كمان مرة", "Run again"), busy, enabled = busy == null) {
            if (preview) { res = SkcSample.trigger(); return@SkcButton }
            if (busy) return@SkcButton
            busy = true; scope.launch { runCatching { Backend.v1("/skills/$id/trigger/optimize") }.onSuccess { r -> res = r; onChange(mergeSkillTrigger(s, r)) }.onFailure(onErr); busy = false } }
        if (busy) Text(L("عم جرّب ١٤ رسالة: ٧ لازم تشغّلها و٧ قريبة منها بس ما لازم…", "Trying 14 messages: 7 that should trigger, 7 near-misses…"), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        res?.let { r ->
            val before = r.optJSONObject("before") ?: JSONObject(); val best = r.optJSONObject("best") ?: JSONObject()
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, W.line, RoundedCornerShape(14.dp)).padding(12.dp)) {
                Stat(L("قبل", "Before"), "${before.optInt("test")}٪", "", Modifier.weight(1f)); Box(Modifier.width(1.dp).height(44.dp).background(W.line))
                Stat(L("بعد", "After"), "${best.optInt("test")}٪", "", Modifier.weight(1f), strong = true)
            }
            Text(L("الدقة على رسائل ما شافها ناجي وهو عم يحسّن الوصف.", "Accuracy on messages held out while tuning."), color = W.muted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 6.dp))
            if (r.optBoolean("changed", true) && best.optString("description") != s.optString("description")) {
                Text(L("الوصف المقترح", "Suggested description"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                Text(best.optString("description"), color = W.zinc800, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.zinc50).padding(10.dp))
                Spacer(Modifier.height(10.dp))
                SkcButton(L("اعتمد الوصف الجديد", "Use the new description"), applying) {
                    if (preview || applying) return@SkcButton
                    val desc = best.optString("description").trim()
                    if (desc.isBlank()) return@SkcButton
                    applying = true
                    scope.launch { runCatching { Backend.send("/v1/skills/$id", triggerDescriptionPatch(desc, L("وصف محسّن للتفعيل", "Tuned trigger description")), "PATCH") }.onSuccess(onChange).onFailure(onErr); applying = false } }
            } else Text(L("الوصف الحالي هو الأحسن، ما في داعي تغيّره.", "The current description is already the best."), color = W.zinc700, fontSize = 12.5.sp, modifier = Modifier.padding(top = 12.dp))
            Text(L("الرسائل اللي جرّبناها", "Messages tried"), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            val misses = r.optJSONArray("rounds").objs().lastOrNull()?.optJSONArray("misses").strs().toSet()
            r.optJSONArray("queries").objs().forEach { q -> Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                Text(if (q.optBoolean("should")) L("لازم", "should") else L("لا", "not"), color = if (q.optBoolean("should")) W.ink else W.muted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(34.dp).clip(RoundedCornerShape(6.dp)).background(W.zinc100).padding(vertical = 2.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.width(8.dp))
                Text(q.optString("query"), color = if (q.optString("query") in misses) W.rose else W.zinc700, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f)) } }
        }
    }
}

// ───────────── bits ─────────────
@Composable private fun CostLine(what: String, max: Double, spent: Double) = Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.Outlined.Toll, null, Modifier.size(14.dp), tint = W.muted); Spacer(Modifier.width(6.dp))
    Text(if (max > 0) L("$what: لحد ${pts(max)} نقطة، وبينخصم بس اللي بينصرف", "$what: up to ${pts(max)} pts; only what is used is charged") else what, color = W.muted, fontSize = 12.sp)
    if (spent > 0) Text(L(" · انصرف ${pts(spent)}", " · used ${pts(spent)}"), color = W.muted, fontSize = 12.sp)
}

@Composable private fun SkcButton(label: String, busy: Boolean, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, enabled = enabled && !busy, shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse, disabledContainerColor = W.zinc100, disabledContentColor = W.muted),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
        if (busy) { CircularProgressIndicator(Modifier.size(14.dp), color = W.muted, strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
        Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
    }

@Composable private fun Field(label: String, v: String, lines: Int = 1, mono: Boolean = false, on: (String) -> Unit) {
    Text(label, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
    OutlinedTextField(v, on, Modifier.fillMaxWidth(), minLines = lines, maxLines = if (lines == 1) 1 else lines + 6, singleLine = lines == 1, shape = RoundedCornerShape(12.dp),
        textStyle = LocalTextStyle.current.copy(fontSize = if (mono) 12.sp else 13.5.sp, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default, color = W.ink),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = W.ink, unfocusedBorderColor = W.line))
}

/** Preview-only sample data (screenshots / design review); never used for real accounts. */
private object SkcSample {
    fun costs() = JSONObject().put("draft_max_points", 1.2).put("plan_max_points", .08).put("improve_max_points", 1.6).put("trigger_max_points", .6)
    fun list() = listOf(skill(),
        JSONObject().put("id", "us_2").put("name", "invoice-table").put("title", "جدول الفواتير").put("version", 1).put("description", "كل ما يبعت المستخدم فاتورة أو صورة إيصال: طلّع جدول مصاريف مصنّف مع المجموع."))
    fun quote() = JSONObject().put("cases", 3).put("runs", 6).put("estimate_points", .9).put("max_points", 2.1)
    fun skill(): JSONObject = JSONObject().put("id", "us_1").put("name", "restaurant-replies").put("title", "ردود زباين المطعم").put("version", 2)
        .put("status", "published")
        .put("when", "استخدمها كل ما بدك ترد على زبون للمطعم: شكوى، سؤال عن المنيو، تأخير توصيل، أو تقييم على إنستغرام — حتى لو ما قال «رد».")
        .put("description", "استخدمها كل ما بدك ترد على زبون للمطعم: شكوى، سؤال عن المنيو، تأخير توصيل، أو تقييم على إنستغرام — حتى لو ما قال «رد».")
        .put("tools", JSONArray().put("read_skill"))
        .put("body", "# ردود زباين المطعم\n\n1. اقرأ رسالة الزبون وحدّد نوعها.\n2. رد باللهجة، جملتين أو تلاتة.\n3. ما توعد بموعد توصيل قبل ما تطلب رقم الطلب.")
        .put("history", JSONArray().put(
            JSONObject()
                .put("version", 1)
                .put("note", "أول نسخة")
                .put("at", 1764162600000L)
                .put("when", "الرد على رسائل زباين المطعم")
                .put("body", "# ردود زباين المطعم\n\n1. اقرأ رسالة الزبون.\n2. رد بجملة قصيرة ولطيفة."),
        ))
        .put("evals", JSONArray().put(JSONObject().put("id", "late-delivery").put("prompt", "زبون كتب: طلبي صرله ساعة ونص وما وصل، رقم الطلب 4471، شو القصة؟").put("checks", JSONArray().put("الرد بيذكر رقم الطلب").put("ما في وعد بوقت محدد")))
            .put(JSONObject().put("id", "menu-question").put("prompt", "في عندكم خيارات نباتية؟ أنا وصاحبتي جايين الجمعة").put("checks", JSONArray())))
        .put("iterations", JSONArray().put(JSONObject().put("n", 1).put("version", 1).put("points", .84)
            .put("summary", JSONObject().put("with_pass", 100).put("without_pass", 50).put("with_ms", 4200).put("without_ms", 3900))
            .put("cases", JSONArray().put(JSONObject().put("id", "late-delivery").put("prompt", "زبون كتب: طلبي صرله ساعة ونص وما وصل، رقم الطلب 4471، شو القصة؟")
                .put("with_skill", JSONObject().put("output", "يا هلا فيك، بنعتذر كتير عالتأخير 🙏 شيّكنا عالطلب 4471 وهو مع السايق هلّق، رح نبعتلك تحديث أول ما يتحرّك.").put("ms", 4100).put("points", .16)
                    .put("checks", JSONArray().put(JSONObject().put("text", "الرد بيذكر رقم الطلب").put("passed", true)).put(JSONObject().put("text", "ما في وعد بوقت محدد").put("passed", true))))
                .put("without_skill", JSONObject().put("output", "نعتذر عن التأخير! سيصل طلبك خلال 10 دقائق.").put("ms", 3800).put("points", .12)
                    .put("checks", JSONArray().put(JSONObject().put("text", "الرد بيذكر رقم الطلب").put("passed", false)).put(JSONObject().put("text", "ما في وعد بوقت محدد").put("passed", false))))))))
    fun trigger() = JSONObject().put("changed", true).put("before", JSONObject().put("test", 67)).put("best", JSONObject().put("test", 100)
        .put("description", "استخدمها لأي رسالة من زبون للمطعم أو عنه — شكوى، تأخير، سؤال عن المنيو أو الحجز، تقييم أو تعليق على السوشال — حتى لو ما طلب «رد» بالحرف. مش لكتابة منشورات تسويق."))
        .put("rounds", JSONArray().put(JSONObject().put("misses", JSONArray().put("اكتبلي بوست عن عرض الجمعة"))))
        .put("queries", JSONArray().put(JSONObject().put("query", "واحد كاتب عالبيج إن الشاورما كانت باردة، شو بحكيله؟").put("should", true))
            .put(JSONObject().put("query", "اكتبلي بوست عن عرض الجمعة").put("should", false))
            .put(JSONObject().put("query", "زبونة بدها تحجز طاولة لـ 8 أشخاص السبت").put("should", true)))
}
