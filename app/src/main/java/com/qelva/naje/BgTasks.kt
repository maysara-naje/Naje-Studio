package com.qelva.naje

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.text.style.TextAlign
import org.json.JSONObject

/**
 * t416u: app-wide background-task dock. Any section that starts long work (Brand job, Build mission, image/video generation)
 * registers it here; a small animated Naje mascot floats above the composer while anything runs (with a count when > 1).
 * Title = Naje Lite's short name for the user's actual request (/v1/decide task_title). Lines = the job's own live status.
 */
data class BgTask(val id: String, val section: String, val request: String, val title: String? = null, val lines: List<String> = emptyList(),
                  val progress: Float? = null, val status: String = "running", val stop: (suspend () -> Unit)? = null, val at: Long = System.currentTimeMillis(), val touch: Long = System.currentTimeMillis())

/** Snapshot state below must be touched on the main thread. All production callers
 * (composables, `rememberCoroutineScope`, `AppScope`/`MainScope`, SSE callbacks which
 * re-dispatch via `withContext(Dispatchers.Main)`) already are; this posts any future
 * off-main caller instead of risking torn snapshot writes. */
internal fun ensureBgMainOrPost(block: () -> Unit) {
    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) block()
    else BgTasks.post(block)
}

object BgTasks {
    val items = mutableStateListOf<BgTask>()
    private val scope = MainScope()
    internal fun post(block: () -> Unit) { scope.launch { block() } }
    fun start(id: String, section: String, request: String, stop: (suspend () -> Unit)? = null) = ensureBgMainOrPost {
        if (id.isBlank()) return@ensureBgMainOrPost
        val i = items.indexOfFirst { it.id == id }
        // Restart of a live id: keep the WorkLive slot (it holds the rerun's live log).
        // The stale delayed drop from the previous finish is restart-safe: it only
        // removes non-running items and only drops when no entry with this id remains.
        if (i >= 0) { items[i] = items[i].copy(status = "running", stop = stop ?: items[i].stop, touch = System.currentTimeMillis()); return@ensureBgMainOrPost }
        items.add(BgTask(id, section, request.trim(), stop = stop))
        if (PreviewFlags.sub.startsWith("bg")) return@ensureBgMainOrPost
        scope.launch {
            val t = runCatching { Backend.v1("/decide", JSONObject().put("task", "task_title").put("text", request.take(1500)).put("section", section)).optString("title") }.getOrNull()
            if (!t.isNullOrBlank()) set(id) { it.copy(title = t) }
        }
    }
    fun update(id: String, lines: List<String>, progress: Float? = null) = ensureBgMainOrPost {
        set(id) { it.copy(lines = lines.map { l -> WorkLive.clean(l).trim() }.filter { l -> l.isNotBlank() }.takeLast(5), progress = progress ?: it.progress, touch = System.currentTimeMillis()) }
        lines.lastOrNull()?.let { WorkLive.lineOn(id, it) }
    }
    fun finish(id: String, status: String = "done") = ensureBgMainOrPost {
        val i = items.indexOfFirst { it.id == id }
        // No tracked entry but a live-log slot may remain (e.g. begin without start,
        // or an item removed without drop): release it instead of leaking.
        if (i < 0) { WorkLive.drop(id); return@ensureBgMainOrPost }
        // A stop already marked this cancelled. The worker's finally must not flip it back to done.
        if (items[i].status != "running" && status == "done") return@ensureBgMainOrPost
        set(id) { it.copy(status = status, stop = null) }
        scope.launch {
            delay(if (status == "done") 2500 else 6000)
            items.removeAll { it.id == id && it.status != "running" }
            if (items.none { it.id == id }) WorkLive.drop(id)
        }
    }
    private fun set(id: String, f: (BgTask) -> BgTask) { val i = items.indexOfFirst { it.id == id }; if (i >= 0) items[i] = f(items[i]) }
    val running get() = items.count { it.status == "running" }
    /** A task nobody touched for 20 min is dead (worker killed): end it so the dock never sits on an idle screen. */
    fun sweep() = ensureBgMainOrPost { val now = System.currentTimeMillis(); items.filter { it.status == "running" && now - it.touch > 20 * 60_000L }.forEach { finish(it.id, "failed") } }
}

private fun sectionShape(s: String) = when (s) { "brand" -> 7; "build" -> 3; "image" -> 5; "video" -> 9; else -> 1 }

/**
 * Live worker log behind the working mascot. One buffer per job id, so a text turn cannot wipe a build,
 * and a question in chat A cannot be answered from chat B's file. [log]/[file]/[fileN] stay the focused
 * job for the thinking sheet.
 */
object WorkLive {
    var log by mutableStateOf("")
        private set
    var file by mutableStateOf<String?>(null)
        private set
    var fileN by mutableStateOf("")
        private set
    var open by mutableStateOf(false)
    var focusId by mutableStateOf<String?>(null)
        private set
    private class Slot(var log: String = "", var file: String? = null, var fileN: String = "")
    private val slots = java.util.concurrent.ConcurrentHashMap<String, Slot>()
    private const val CAP = 14000

    // Internal knowledge-module ids (M03, S41, M37.7, load_modules…) are engine detail, never shown in the thinking sheet.
    private val INTERNAL = Regex("""\(?\b[MSW]\d{2}(?:\.\d+)?\b\)?|\bload_(?:modules|sections)\b|\b(?:write|patch|read)_file\b""")
    fun clean(t: String) = INTERNAL.replace(t, "").replace(Regex("[ \\t]{2,}"), " ")
    private fun merge(prev: String, chunk0: String): String {
        val chunk = clean(chunk0)
        if (chunk.isEmpty()) return prev
        val merged = prev + chunk
        return if (merged.length <= CAP) merged else "…" + merged.takeLast(CAP - 1)
    }
    private fun slot(id: String) = slots.getOrPut(id) { Slot() }
    private fun mirror(id: String) {
        if (focusId != id) return
        val s = slots[id] ?: return
        log = s.log; file = s.file; fileN = s.fileN
    }

    fun focus(id: String?) = ensureBgMainOrPost {
        focusId = id?.takeIf { it.isNotBlank() }
        val s = focusId?.let { slots[it] }
        log = s?.log ?: ""
        file = s?.file
        fileN = s?.fileN ?: ""
    }

    /** Reset this job's buffer only. [takeFocus] false leaves another section's sheet alone. */
    fun begin(id: String? = null, takeFocus: Boolean = true) = ensureBgMainOrPost {
        val key = id?.takeIf { it.isNotBlank() } ?: focusId ?: "_chat"
        slots[key] = Slot()
        if (takeFocus || focusId == null || focusId == key) focus(key)
    }

    fun drop(id: String) = ensureBgMainOrPost {
        if (id.isBlank()) return@ensureBgMainOrPost
        slots.remove(id)
        if (focusId != id) return@ensureBgMainOrPost
        val next = BgTasks.items.firstOrNull { it.status == "running" && slots.containsKey(it.id) }?.id
        focus(next)
    }

    fun fileOf(id: String?): String? = id?.let { slots[it]?.file }
    fun fileNOf(id: String?): String = id?.let { slots[it]?.fileN }.orEmpty()
    fun logOf(id: String?): String = id?.let { slots[it]?.log }.orEmpty()

    fun append(chunk: String) = appendOn(focusId ?: "_chat", chunk)
    fun appendOn(id: String, chunk: String) = ensureBgMainOrPost {
        if (id.isBlank() || chunk.isEmpty()) return@ensureBgMainOrPost
        val s = slot(id)
        s.log = merge(s.log, chunk)
        mirror(id)
    }

    fun line(s: String) = lineOn(focusId ?: "_chat", s)
    fun lineOn(id: String, s: String) = ensureBgMainOrPost {
        val t = s.trim()
        if (id.isBlank() || t.isBlank()) return@ensureBgMainOrPost
        val s0 = slot(id)
        if (s0.log.trimEnd().endsWith(t)) return@ensureBgMainOrPost
        appendOn(id, (if (s0.log.isNotEmpty() && !s0.log.endsWith("\n")) "\n" else "") + t + "\n")
    }

    fun writing(path: String, done: Int, total: Int, note: String? = null) = writingOn(focusId ?: "_chat", path, done, total, note)
    fun writingOn(id: String, path: String, done: Int, total: Int, note: String? = null) = ensureBgMainOrPost {
        if (id.isBlank() || path.isBlank()) return@ensureBgMainOrPost
        val s = slot(id)
        s.file = path
        s.fileN = if (total > 0) "$done/$total" else ""
        if (focusId == id) { file = s.file; fileN = s.fileN }
        lineOn(id, note?.trim().takeUnless { it.isNullOrBlank() }
            ?: ((if (Lang.en) "Writing $path" else "بكتب الملف $path") + if (s.fileN.isNotBlank()) " (${s.fileN})" else ""))
    }

    /** One event from a generate / tool / developer stream, written onto this job only. */
    fun ingest(ev: JSONObject, id: String? = null) = ensureBgMainOrPost {
        val key = id?.takeIf { it.isNotBlank() } ?: focusId ?: "_chat"
        ev.optString("thoughtChunk").ifBlank { ev.optString("thought") }.takeIf { it.isNotBlank() }?.let { appendOn(key, it) }
        ev.optString("skillStep").takeIf { it.isNotBlank() }?.let { lineOn(key, it) }
        val prog = ev.optJSONObject("progress")
        val path = ev.optString("activeFilePath").ifBlank { ev.optString("writing") }.ifBlank { prog?.optString("activeFilePath").orEmpty() }
            .ifBlank { ev.optJSONObject("artifact")?.optString("filename").orEmpty() }
        if (path.isNotBlank()) {
            val done = when { ev.has("completedFiles") -> ev.optInt("completedFiles"); ev.has("index") -> ev.optInt("index"); else -> prog?.optInt("completedFiles") ?: 0 }
            val total = when { ev.has("totalFiles") -> ev.optInt("totalFiles"); ev.has("total") -> ev.optInt("total"); else -> prog?.optInt("totalFiles") ?: 0 }
            val msg = ev.optString("statusMessage").ifBlank { prog?.optString("statusMessage").orEmpty() }.takeIf { it.isNotBlank() }
            writingOn(key, path, done, total, msg)
        } else {
            val msg = ev.optString("statusMessage").ifBlank { prog?.optString("statusMessage").orEmpty() }
            if (msg.isNotBlank()) lineOn(key, msg)
        }
        ev.optJSONArray("applied")?.let { a -> for (i in 0 until a.length()) a.optString(i).takeIf { it.isNotBlank() }?.let { lineOn(key, if (Lang.en) "Saved $it" else "انحفظ $it") } }
    }

    fun forId(id: String?): String {
        if (id.isNullOrBlank()) return ""
        val s = slots[id] ?: return ""
        val now = s.file?.let { p -> (if (Lang.en) "Currently writing: $p" else "الآن يكتب الملف: $p") + (if (s.fileN.isNotBlank()) " (${s.fileN})" else "") + "\n" }.orEmpty()
        return (now + s.log.takeLast(1600)).trim().take(1800)
    }

    fun forModel(): String = forId(focusId)

    fun chatHint(): String {
        val seen = forModel()
        if (seen.isBlank()) return ""
        return if (Lang.en) "\nLive worker log. If they ask where it is or which file is being written, answer only from this log. Do not invent files or steps.\n$seen\n"
        else "\nسجل الشغل الحي. إذا سأل وين وصل أو أي ملف عم ينكتب، جاوب من هذا السجل فقط ولا تخترع ملفات أو خطوات.\n$seen\n"
    }
}

/** What Lite may say about THIS job. No id means no answer — never another section's task. Reading does not touch the worker. */
fun BgTasks.eyes(id: String? = null): String {
    if (id.isNullOrBlank()) return ""
    val t = items.lastOrNull { it.id == id && it.status == "running" }
    val b = StringBuilder()
    if (t != null) {
        b.append(t.title ?: t.request.take(80))
        val age = System.currentTimeMillis() - t.at
        if (age >= 20_000) {
            val sec = (age / 1000).toInt()
            b.append(" · ")
            b.append(if (sec < 60) (if (Lang.en) "${sec}s" else "$sec ث") else (if (Lang.en) "${sec / 60}m" else "${sec / 60} د"))
        }
        val p = t.progress
        if (p != null && p >= 0.02f && p < 1f) b.append(" · ").append((p * 100).toInt().coerceIn(2, 99)).append('%')
        b.append('\n')
    }
    val f = WorkLive.fileOf(id)
    if (!f.isNullOrBlank()) {
        b.append(if (Lang.en) "Writing $f" else "يكتب $f")
        val n = WorkLive.fileNOf(id)
        if (n.isNotBlank()) b.append(' ').append(n)
        b.append('\n')
    }
    val lines = t?.lines?.takeLast(5).orEmpty()
    if (lines.isNotEmpty()) lines.forEach { b.append(it).append('\n') }
    else {
        val live = WorkLive.forId(id)
        if (live.isNotBlank()) b.append(live)
    }
    return b.toString().trim().take(700)
}

/** The floating mascot just above a composer. The face opens the live thinking sheet; the label opens the task list. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun BgTaskDock(modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(PreviewFlags.sub == "bg-open") }
    LaunchedEffect(Unit) { if (PreviewFlags.sub.startsWith("bg") && BgTasks.items.isEmpty()) {   // preview sample only
        BgTasks.items.add(BgTask("pv1", "brand", "بدي إعلان لعطر جديد اسمه ليل", "إعلان لعطر «ليل»", listOf("قرأت الوصف والصور", "عم صمّم أول مسودة: خلفية كحلي ولمعة ذهبية"), stop = {}))
        BgTasks.items.add(BgTask("pv2", "build", "ابنيلي موقع لمطعم شاورما", "موقع لمطعم شاورما", listOf("✓ تخطيط الصفحات", "… بناء الصفحة الرئيسية"), progress = .4f, stop = {})) } }
    LaunchedEffect(Unit) { while (true) { BgTasks.sweep(); kotlinx.coroutines.delay(30_000) } }
    val list = BgTasks.items
    // The exit animation recomposes this lambda after the list became empty: keep the last task instead of list.first() (crashed the app when a job finished).
    var lastTask by remember { mutableStateOf<BgTask?>(null) }
    list.firstOrNull { it.status == "running" }?.let { lastTask = it } ?: list.firstOrNull()?.let { lastTask = it }
    AnimatedVisibility(list.any { it.status == "running" } || PreviewFlags.sub.startsWith("bg"), modifier, enter = fadeIn() + scaleIn(initialScale = .8f), exit = fadeOut() + scaleOut(targetScale = .8f)) {
        val first = list.firstOrNull { it.status == "running" } ?: list.firstOrNull() ?: lastTask ?: return@AnimatedVisibility
        val isRunning = first.status == "running"
        val infiniteTransition = rememberInfiniteTransition(label = "botAnim")
        val scale by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = if (isRunning) 1.06f else 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )
        val bob by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = if (isRunning) -2f else 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bob"
        )
        Box(
            modifier = Modifier
                .padding(bottom = 6.dp)
                .combinedClickable(
                    onClick = { WorkLive.focus(first.id); WorkLive.open = true },
                    onLongClick = { open = true }
                )
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = bob
                }
        ) {
            NajeAgentMark(first.section, 26.dp, status = if (isRunning) NajeAvatarStatus.THINKING else null)
        }
    }
    if (open) BgTaskSheet { open = false }
    if (WorkLive.open) ThinkingSheet { WorkLive.open = false }
}

/** Header bot icon: visible whenever matching background work is running. Tap 1 opens live thinking; tap again or long-press opens steps/task list. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun BgHeaderIcon(modifier: Modifier = Modifier, section: String? = null) {
    var open by remember { mutableStateOf(PreviewFlags.sub == "bg-open") }
    var nextTapSteps by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { BgTasks.sweep(); kotlinx.coroutines.delay(30_000) } }
    val running = BgTasks.items.firstOrNull { it.status == "running" && (section == null || it.section == section) }
    var lastTask by remember { mutableStateOf<BgTask?>(null) }
    running?.let { lastTask = it }
    AnimatedVisibility(
        visible = BgTasks.items.any { it.status == "running" && (section == null || it.section == section) },
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = .8f),
        exit = fadeOut() + scaleOut(targetScale = .8f)
    ) {
        val task = running ?: lastTask ?: return@AnimatedVisibility
        val infiniteTransition = rememberInfiniteTransition(label = "hdrBotAnim")
        val scale by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hdrScale"
        )
        val bob by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hdrBob"
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .combinedClickable(
                    onClick = {
                        if (nextTapSteps) {
                            nextTapSteps = false
                            open = true
                        } else {
                            nextTapSteps = true
                            WorkLive.focus(task.id)
                            WorkLive.open = true
                        }
                    },
                    onLongClick = { nextTapSteps = false; open = true }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = bob
                }
            ) {
                NajeAgentMark(task.section, 26.dp, status = NajeAvatarStatus.THINKING)
            }
        }
    }
    if (open) BgTaskSheet { open = false }
    if (WorkLive.open) ThinkingSheet { WorkLive.open = false }
}

/**
 * Agent thinking/steps icon for Build, Agent, Brand, Bot, and CV chats:
 * - Single tap: opens Thinking sheet
 * - Tap again (or long press): opens Steps sheet
 * Attaches to a reply when a reply exists, otherwise sits in the header or just above the composer.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable fun AgentThinkingIcon(
    section: String,
    running: Boolean,
    thought: String = "",
    steps: List<Step> = emptyList(),
    stepLabels: List<String> = emptyList(),
    onOpenCustomSteps: (() -> Unit)? = null,
    customAvatar: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val still = LocalStill.current
    var showThinking by remember { mutableStateOf(false) }
    var showSteps by remember { mutableStateOf(false) }
    var nextTapSteps by remember { mutableStateOf(false) }
    val infiniteTransition = rememberInfiniteTransition(label = "agentIconAnim")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (running && !still) 1.07f else 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "agentScale",
    )
    val bob by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (running && !still) -2f else 0f,
        animationSpec = infiniteRepeatable(tween(1050, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "agentBob",
    )
    fun openSteps() {
        nextTapSteps = false
        if (onOpenCustomSteps != null) onOpenCustomSteps() else showSteps = true
    }
    fun openThinking() {
        nextTapSteps = true
        showThinking = true
    }
    Box(
        modifier = modifier
            .size(32.dp)
            .combinedClickable(
                onClick = { if (nextTapSteps) openSteps() else openThinking() },
                onLongClick = { openSteps() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = bob
            },
        ) {
            if (customAvatar != null) customAvatar()
            else NajeAgentMark(section, 24.dp, status = if (running) NajeAvatarStatus.THINKING else null)
        }
    }

    if (showThinking) {
        val logText = thought.ifBlank { WorkLive.log }
        ModalBottomSheet(
            onDismissRequest = { showThinking = false },
            containerColor = W.canvas,
            dragHandle = { BottomSheetDefaults.DragHandle(color = W.zinc300) },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NajeAgentMark(section, 28.dp, status = if (running) NajeAvatarStatus.THINKING else null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (Lang.en) "Agent thinking" else "تفكير الوكيل",
                        color = W.ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showThinking = false; openSteps() }) {
                        Text(if (Lang.en) "Steps" else "الخطوات", color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton({ showThinking = false }) { Icon(Icons.Outlined.Close, null, tint = W.muted) }
                }
                Spacer(Modifier.height(10.dp))
                val scroll = rememberScrollState()
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll)) {
                    if (logText.isBlank()) {
                        Text(
                            if (running) (if (Lang.en) "Working on it…" else "عم يشتغل ويفكّر بالتنفيذ…")
                            else (if (Lang.en) "No thinking log recorded for this reply." else "لا يوجد سجل تفكير لهذه الرسالة."),
                            color = W.muted,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        )
                    } else {
                        Text(WorkLive.clean(logText).trim(), color = W.ink, fontSize = 13.sp, lineHeight = 21.sp)
                    }
                }
            }
        }
    }

    if (showSteps) {
        val bgLines = BgTasks.items.firstOrNull { it.section == section }?.lines.orEmpty()
        ModalBottomSheet(
            onDismissRequest = { showSteps = false },
            containerColor = W.canvas,
            dragHandle = { BottomSheetDefaults.DragHandle(color = W.zinc300) },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NajeAgentMark(section, 28.dp, status = if (running) NajeAvatarStatus.THINKING else null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (Lang.en) "Execution steps" else "خطوات التنفيذ",
                        color = W.ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showSteps = false; showThinking = true }) {
                        Text(if (Lang.en) "Thinking" else "التفكير", color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton({ showSteps = false }) { Icon(Icons.Outlined.Close, null, tint = W.muted) }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        steps.isNotEmpty() -> {
                            steps.forEachIndexed { idx, st ->
                                Surface(shape = RoundedCornerShape(14.dp), color = W.surface, border = BorderStroke(1.dp, W.line)) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("${idx + 1}", color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(st.title, color = W.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                            if (st.output.isNotBlank()) {
                                                Text(st.output.take(400), color = W.muted, fontSize = 12.sp, lineHeight = 17.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        (stepLabels + bgLines).any { buildStageLine(WorkLive.clean(it)).isNotBlank() } -> {
                            val all = stepLabels.map { buildStageLine(WorkLive.clean(it)) }.filter { it.isNotBlank() }.ifEmpty { bgLines.map { buildStageLine(WorkLive.clean(it)) }.filter { it.isNotBlank() } }
                            all.forEachIndexed { idx, line ->
                                Surface(shape = RoundedCornerShape(14.dp), color = W.surface, border = BorderStroke(1.dp, W.line)) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("${idx + 1}", color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text(WorkLive.clean(line), color = W.ink, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        else -> {
                            Text(
                                if (running) (if (Lang.en) "Preparing steps…" else "جارٍ تجهيز الخطوات…")
                                else (if (Lang.en) "No steps recorded for this reply." else "لا توجد خطوات مسجّلة لهذه الرسالة."),
                                color = W.muted,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BgTaskSheet(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var botTasksOpen by remember { mutableStateOf(false) }
    ModalBottomSheet(onClose, containerColor = W.canvas, dragHandle = { BottomSheetDefaults.DragHandle(color = W.zinc300) }) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (BotFeatureFlags.tasksScreenEnabled) {
                item(key = "_bot_tasks_entry") {
                    BotTasksEntryBanner(onOpen = { botTasksOpen = true })
                }
            }
            items(BgTasks.items, key = { it.id }) { t ->
                Surface(shape = RoundedCornerShape(18.dp), color = W.surface, border = BorderStroke(1.dp, W.line)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NajeAgentMark(t.section, 34.dp, status = if (t.status == "running") NajeAvatarStatus.THINKING else null)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(when (t.status) { "running" -> b("ناجي شغّال على:", "Naje is working on:"); "done" -> b("خلص:", "Done:"); "cancelled" -> b("توقّف:", "Stopped:"); else -> b("ما زبط:", "Didn't work:") },
                                    color = W.muted, fontSize = 11.5.sp)
                                Text(t.title ?: t.request.take(60), color = W.ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            t.stop?.takeIf { t.status == "running" }?.let { stop ->
                                OutlinedButton({ scope.launch { runCatching { stop() } } }, shape = RoundedCornerShape(50), border = BorderStroke(1.dp, W.line),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) { Text(b("وقّف", "Stop"), color = W.ink, fontSize = 12.5.sp) }
                            }
                        }
                        if (t.status == "running") {
                            Spacer(Modifier.height(10.dp))
                            val p = t.progress
                            if (p != null) LinearProgressIndicator({ p.coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(3.dp), color = W.ink, trackColor = W.zinc100)
                            else LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = W.ink, trackColor = W.zinc100)
                        }
                        if (t.lines.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            t.lines.forEachIndexed { i, l -> Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                                Box(Modifier.padding(top = 6.dp).size(5.dp).background(if (i == t.lines.lastIndex && t.status == "running") W.ink else W.zinc300, CircleShape))
                                Spacer(Modifier.width(8.dp))
                                Text(l, color = if (i == t.lines.lastIndex) W.zinc800 else W.muted, fontSize = 12.5.sp, lineHeight = 18.sp) } }
                        }
                    }
                }
            }
        }
    }
    if (botTasksOpen && BotFeatureFlags.tasksScreenEnabled) {
        BotTasksScreenSheet(onDismiss = { botTasksOpen = false })
    }
}

/** Live thinking, same shape as a bottom sheet titled عملية التفكير: the worker's own text, including the file it is writing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ThinkingSheet(onClose: () -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(WorkLive.log.length, WorkLive.file) { scroll.animateScrollTo(scroll.maxValue) }
    ModalBottomSheet(onClose, containerColor = if (IsDark) W.elevated else androidx.compose.ui.graphics.Color.White, dragHandle = null) {
        Column(Modifier.fillMaxWidth().heightIn(min = 320.dp).padding(bottom = 18.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 14.dp, start = 8.dp, end = 8.dp)) {
                Text(b("عملية التفكير", "Thinking"), Modifier.align(Alignment.Center), color = W.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                IconButton(onClose, Modifier.align(Alignment.CenterEnd)) { Icon(Icons.Outlined.Close, b("إغلاق", "Close"), tint = W.ink) }
            }
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .7f)))
            val body = WorkLive.log.trim().ifBlank { b("لسا ما في تفصيل. أول ما يبلّش يفكر أو يكتب ملف، بيظهر هون مباشرة.", "Nothing detailed yet. As soon as it thinks or writes a file, it shows here live.") }
            Text(body, Modifier.heightIn(max = 460.dp).verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 16.dp), color = W.ink, fontSize = 15.sp, lineHeight = 24.sp)
            WorkLive.file?.let { f ->
                Text((if (Lang.en) "Writing $f" else "يكتب $f") + WorkLive.fileN.let { if (it.isBlank()) "" else "  $it" },
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp), color = W.muted, fontSize = 12.sp)
            }
        }
    }
}
private fun b(ar: String, en: String) = if (Lang.en) en else ar
