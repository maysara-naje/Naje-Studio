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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
                  val progress: Float? = null, val status: String = "running", val stop: (suspend () -> Unit)? = null, val at: Long = System.currentTimeMillis())

object BgTasks {
    val items = mutableStateListOf<BgTask>()
    private val scope = MainScope()
    fun start(id: String, section: String, request: String, stop: (suspend () -> Unit)? = null) {
        if (id.isBlank()) return
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) { items[i] = items[i].copy(status = "running", stop = stop ?: items[i].stop); return }
        items.add(BgTask(id, section, request.trim(), stop = stop))
        if (PreviewFlags.sub.startsWith("bg")) return
        scope.launch {
            val t = runCatching { Backend.v1("/decide", JSONObject().put("task", "task_title").put("text", request.take(1500)).put("section", section)).optString("title") }.getOrNull()
            if (!t.isNullOrBlank()) set(id) { it.copy(title = t) }
        }
    }
    fun update(id: String, lines: List<String>, progress: Float? = null) = set(id) { it.copy(lines = lines.filter { l -> l.isNotBlank() }.takeLast(5), progress = progress ?: it.progress) }
        .also { lines.lastOrNull()?.let { WorkLive.line(it) } }
    fun finish(id: String, status: String = "done") {
        set(id) { it.copy(status = status, stop = null) }
        scope.launch { delay(if (status == "done") 2500 else 6000); items.removeAll { it.id == id && it.status != "running" } }
    }
    private fun set(id: String, f: (BgTask) -> BgTask) { val i = items.indexOfFirst { it.id == id }; if (i >= 0) items[i] = f(items[i]) }
    val running get() = items.count { it.status == "running" }
}

private fun sectionShape(s: String) = when (s) { "brand" -> 7; "build" -> 3; "image" -> 5; "video" -> 9; else -> 1 }

/**
 * Live worker log behind the working mascot. Tap the icon → the thinking sheet.
 * The light chat model reads [forModel] so it can say where the work is, including which file is being written.
 */
object WorkLive {
    var log by mutableStateOf("")
        private set
    var file by mutableStateOf<String?>(null)
        private set
    var fileN by mutableStateOf("")
        private set
    var open by mutableStateOf(false)
    private const val CAP = 14000

    fun begin() { log = ""; file = null; fileN = "" }

    fun append(chunk: String) {
        if (chunk.isEmpty()) return
        val merged = log + chunk
        log = if (merged.length <= CAP) merged else "…" + merged.takeLast(CAP - 1)
    }

    fun line(s: String) {
        val t = s.trim()
        if (t.isBlank() || log.trimEnd().endsWith(t)) return
        append((if (log.isNotEmpty() && !log.endsWith("\n")) "\n" else "") + t + "\n")
    }

    fun writing(path: String, done: Int, total: Int, note: String? = null) {
        file = path
        fileN = if (total > 0) "$done/$total" else ""
        line(note?.trim().takeUnless { it.isNullOrBlank() }
            ?: ((if (Lang.en) "Writing $path" else "بكتب الملف $path") + if (fileN.isNotBlank()) " ($fileN)" else ""))
    }

    /** One event from a generate / tool / developer stream. */
    fun ingest(ev: JSONObject) {
        ev.optString("thoughtChunk").ifBlank { ev.optString("thought") }.takeIf { it.isNotBlank() }?.let { append(it) }
        ev.optString("skillStep").takeIf { it.isNotBlank() }?.let { line(it) }
        val prog = ev.optJSONObject("progress")
        val path = ev.optString("activeFilePath").ifBlank { ev.optString("writing") }.ifBlank { prog?.optString("activeFilePath").orEmpty() }
            .ifBlank { ev.optJSONObject("artifact")?.optString("filename").orEmpty() }
        if (path.isNotBlank()) {
            val done = when { ev.has("completedFiles") -> ev.optInt("completedFiles"); ev.has("index") -> ev.optInt("index"); else -> prog?.optInt("completedFiles") ?: 0 }
            val total = when { ev.has("totalFiles") -> ev.optInt("totalFiles"); ev.has("total") -> ev.optInt("total"); else -> prog?.optInt("totalFiles") ?: 0 }
            val msg = ev.optString("statusMessage").ifBlank { prog?.optString("statusMessage").orEmpty() }.takeIf { it.isNotBlank() }
            writing(path, done, total, msg)
        } else {
            val msg = ev.optString("statusMessage").ifBlank { prog?.optString("statusMessage").orEmpty() }
            if (msg.isNotBlank()) line(msg)
        }
        ev.optJSONArray("applied")?.let { a -> for (i in 0 until a.length()) a.optString(i).takeIf { it.isNotBlank() }?.let { line(if (Lang.en) "Saved $it" else "انحفظ $it") } }
    }

    fun forModel(): String {
        val now = file?.let { p -> (if (Lang.en) "Currently writing: $p" else "الآن يكتب الملف: $p") + (if (fileN.isNotBlank()) " ($fileN)" else "") + "\n" }.orEmpty()
        return (now + log.takeLast(1600)).trim().take(1800)
    }

    fun chatHint(): String {
        val seen = forModel()
        if (seen.isBlank()) return ""
        return if (Lang.en) "\nLive worker log. If they ask where it is or which file is being written, answer only from this log. Do not invent files or steps.\n$seen\n"
        else "\nسجل الشغل الحي. إذا سأل وين وصل أو أي ملف عم ينكتب، جاوب من هذا السجل فقط ولا تخترع ملفات أو خطوات.\n$seen\n"
    }
}

/** The floating mascot just above a composer. The face opens the live thinking sheet; the label opens the task list. */
@Composable fun BgTaskDock(modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(PreviewFlags.sub == "bg-open") }
    LaunchedEffect(Unit) { if (PreviewFlags.sub.startsWith("bg") && BgTasks.items.isEmpty()) {   // preview sample only
        BgTasks.items.add(BgTask("pv1", "brand", "بدي إعلان لعطر جديد اسمه ليل", "إعلان لعطر «ليل»", listOf("قرأت الوصف والصور", "عم صمّم أول مسودة: خلفية كحلي ولمعة ذهبية"), stop = {}))
        BgTasks.items.add(BgTask("pv2", "build", "ابنيلي موقع لمطعم شاورما", "موقع لمطعم شاورما", listOf("✓ تخطيط الصفحات", "… بناء الصفحة الرئيسية"), progress = .4f, stop = {})) } }
    val list = BgTasks.items
    AnimatedVisibility(list.isNotEmpty(), modifier, enter = fadeIn() + scaleIn(initialScale = .8f), exit = fadeOut() + scaleOut(targetScale = .8f)) {
        val first = list.firstOrNull { it.status == "running" } ?: list.first()
        val n = BgTasks.running
        Surface(shape = RoundedCornerShape(50), color = W.surface, border = BorderStroke(1.dp, W.line),
            shadowElevation = 2.dp, modifier = Modifier.padding(bottom = 6.dp)) {
            Row(Modifier.padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clickable { WorkLive.open = true }) {
                    BotAvatar(sectionShape(first.section), W.ink, 26.dp, state = if (first.status == "running") "thinking" else "idle")
                }
                Spacer(Modifier.width(6.dp))
                Row(Modifier.clickable { open = true }, verticalAlignment = Alignment.CenterVertically) {
                Text(WorkLive.file ?: first.title ?: first.request.take(28), color = W.zinc700, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
                if (n > 1) { Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(18.dp).background(W.ink, CircleShape), contentAlignment = Alignment.Center) { Text("$n", color = W.inverse, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) } }
                }
            }
        }
    }
    if (open) BgTaskSheet { open = false }
    if (WorkLive.open) ThinkingSheet { WorkLive.open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BgTaskSheet(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onClose, containerColor = W.canvas, dragHandle = { BottomSheetDefaults.DragHandle(color = W.zinc300) }) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(BgTasks.items, key = { it.id }) { t ->
                Surface(shape = RoundedCornerShape(18.dp), color = W.surface, border = BorderStroke(1.dp, W.line)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BotAvatar(sectionShape(t.section), W.ink, 34.dp, state = if (t.status == "running") "thinking" else "idle")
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
