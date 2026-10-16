package com.qelva.naje

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** NajePrompt (web pages/NajePrompt.tsx + lib/najePromptEngine.ts): ask ≤3 clarifying questions, then a ready production prompt. Same transport as the web: askNaje → /api/generate type text. */
private const val MAX_ASK = 3
sealed class PItem { data class User(val t: String) : PItem(); data class Ask(val q: String, val opts: List<String>, val why: String) : PItem()
    data class Ready(val title: String, val prompt: String, val bestFor: String) : PItem(); data class Err(val m: String) : PItem() }

fun enginePrompt(idea: String, qa: List<Pair<String, String>>, asked: Int, force: Boolean): String {
    val stance = if (force || asked >= MAX_ASK) "لا تسأل. أخرج mode=ready الآن مع افتراضات صريحة في understanding.constraints بصيغة «افترضت: …»." else "يمكنك طرح سؤال واحد فقط في هذا الدور إن لزم."
    return """أنت «ناجي برومبت». طبقة فهم نوايا عربية داخل استوديو ناجي. المستخدم يحكي فكرته باللهجة أو الفصحى — أنت تفهمها وتُخرج برومبت إنتاج جاهز.
أرجع كائن JSON واحد فقط. بدون Markdown. بدون شرح.
الأسئلة المطروحة حتى الآن: $asked / $MAX_ASK
$stance
إذا الفكرة كافية للإنتاج أرجع:
{"mode":"ready","title":"عنوان قصير","prompt":"برومبت إنتاج غني وجاهز","bestFor":"image|video|ad|intro|outro|text|ui|code|cv"}
إذا ينقصك معلومة جوهرية واحدة تغيّر الناتج كثيراً أرجع:
{"mode":"ask","question":{"id":"q1","q":"سؤال واحد طبيعي","options":["خيار1","خيار2","خيار3"]},"why":"لماذا هذا السؤال يغيّر الناتج"}
قواعد: سؤال واحد فقط. ممنوع السؤال عن الألوان أو الخطوط أولاً. ممنوع إعادة سؤال معلومة معروفة. الطلبات البسيطة → ready مباشرة. لغة الرد تتبع المستخدم.

الفكرة الأصلية: $idea
""" + qa.joinToString("\n") { "سؤال: ${it.first}\nجواب: ${it.second}" }
}

@Composable
fun PromptStudio(preview: Boolean) {
    val items = remember { mutableStateListOf<PItem>().apply { if (preview) addAll(listOf(PItem.User("بدي إعلان لمطعم مشاوي"), PItem.Ask("الإعلان صورة ولا فيديو؟", listOf("صورة سوشال", "فيديو 15 ثانية", "الاثنين"), "عشان يتغيّر شكل البرومبت والمقاسات"))) } }
    var idea by remember { mutableStateOf<String?>(if (preview) "بدي إعلان لمطعم مشاوي" else null) }
    val qa = remember { mutableStateListOf<Pair<String, String>>() }
    var input by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope(); val clip = LocalClipboardManager.current
    fun turn(text: String, force: Boolean = false) {
        if (busy || text.isBlank()) return
        val lastAsk = items.lastOrNull() as? PItem.Ask
        items.add(PItem.User(text)); input = ""
        if (idea == null) idea = text else if (lastAsk != null) qa.add(lastAsk.q to text) else idea = idea + "\n" + text
        if (preview) return
        busy = true
        scope.launch {
            runCatching {
                suspend fun once(f: Boolean): JSONObject { val acc = StringBuilder()
                    Backend.sse("/api/generate", JSONObject().put("type", "text").put("prompt", enginePrompt(idea!!, qa, qa.size, f)).put("model", "core").put("history", JSONArray()).put("files", JSONArray())) { ev ->
                        ev.optString("text").takeIf { it.isNotEmpty() }?.let { acc.append(it) }; if (ev.has("replaceContent")) { acc.clear(); acc.append(ev.optString("replaceContent")) } }
                    return JSONObject(Regex("\\{[\\s\\S]*\\}").find(acc)?.value ?: throw ApiError("ما فهمنا رد الموديل، جرّب تعيد الصياغة")) }
                var r = once(force); if (r.optString("mode") == "ask" && (force || qa.size >= MAX_ASK)) r = once(true)
                if (r.optString("mode") == "ask") { val q = r.optJSONObject("question"); val o = q?.optJSONArray("options")
                    items.add(PItem.Ask(q?.optString("q").orEmpty(), (0 until (o?.length() ?: 0)).map { o!!.optString(it) }, r.optString("why"))) }
                else items.add(PItem.Ready(r.optString("title"), r.optString("prompt"), r.optString("bestFor")))
            }.onFailure { items.add(PItem.Err(it.message ?: "صار خطأ")) }
            busy = false
        }
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (items.isEmpty()) item { Text("احكيلي فكرتك بكلامك العادي", style = MaterialTheme.typography.headlineSmall, color = Ink)
                Text("بسألك سؤال أو اثنين بس إذا لزم، وبعدين بطلعلك برومبت جاهز لأي نموذج.", color = Muted, modifier = Modifier.padding(top = 8.dp)) }
            items(items) { it0 -> when (val it = it0) {
                is PItem.User -> Row(Modifier.fillMaxWidth().padding(start = 48.dp), horizontalArrangement = Arrangement.End) { Text(it.t, Modifier.background(Raised, RoundedCornerShape(20.dp)).padding(16.dp, 10.dp), color = Ink) }
                is PItem.Ask -> Column { Text(it.q, style = MaterialTheme.typography.bodyLarge, color = Ink); if (it.why.isNotBlank()) Text(it.why, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        it.opts.forEach { o -> SuggestionChip({ turn(o) }, { Text(o) }) }
                        AssistChip({ turn("كمّل بافتراضاتك", force = true) }, { Text("كمّل بدون أسئلة") }) } }
                is PItem.Ready -> Column(Modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(16.dp)).padding(16.dp)) {
                    Text(it.title.ifBlank { "البرومبت جاهز" }, style = MaterialTheme.typography.titleMedium, color = Ink)
                    if (it.bestFor.isNotBlank()) Text("مناسب لـ: ${it.bestFor}", color = Muted, fontSize = 12.sp)
                    Text(it.prompt, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
                    Row(Modifier.padding(top = 8.dp)) { TextButton({ clip.setText(AnnotatedString(it.prompt)) }) { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("نسخ") }
                        TextButton({ turn("حسّن البرومبت أكثر", force = true) }, enabled = !busy) { Text("حسّن") } } }
                is PItem.Err -> Text(it.m, color = MaterialTheme.colorScheme.error)
            } }
            if (busy) item { Thinking() }
        }
        WebComposer(input, { input = it }, busy, null, "text", emptyList(), onAttach = {}, onRemove = {}, onSettings = {}, grounding = false, onGrounding = {}) { turn(input) }
    }
}
