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

/** Naje Prompt: a short chat that can ask with a live card, then a markdown project file. The model is the Naje Core slot, not a fixed publisher id. */
sealed class PItem { data class User(val t: String) : PItem(); data class Ask(val q: String, val opts: List<String>, val why: String) : PItem()
    data class Talk(val t: String) : PItem()
    data class Md(val file: String) : PItem()
    data class Ready(val title: String, val prompt: String, val bestFor: String) : PItem(); data class Err(val m: String) : PItem() }

fun enginePrompt(idea: String, qa: List<Pair<String, String>>, asked: Int, force: Boolean): String {
    return """أنت «ناجي برومبت». تفهم فكرة المستخدم بلغته، عربي أو غيرها، وتبني برومبت إنتاج جاهز.
لا تذكر أسماء نماذج. لا تخترع تفاصيل ما قالهاش.
- إذا الفكرة لسا ناقصة و${if (force) "المستخدم طلب الملف الآن، تجاهل النقص واكتب الملف" else "في تفصيل واحد يغيّر الناتج"}: اسأل بأسلوب طبيعي، جملة أو جملتين، ومعهم بطاقة تفاعل واحدة فقط من بيئة الرد (naje-clarify أو naje-poll أو naje-form). لا أسئلة مكررة. عدد الجولات السابقة: $asked.
- إذا الفكرة واضحة${if (force) " أو طُلب الملف" else ""}: اكتب ملف المشروع داخل سياج واحد يبدأ بـ ```md وينتهي بـ ```. قبل الملف مسموح بجملة واحدة، وممنوع بطاقة جديدة.
هيكل الملف:
# عنوان المشروع
## البرومبت
نص إنتاج جاهز، غني، يمكن لصقه في صورة أو فيديو أو إعلان أو نص.
## أسئلة مفتوحة
أسئلة ما زالت اختيارية، كل سؤال في سطر يبدأ بـ -.
## ملاحظات
سطر أو سطرين: ليش هذا الشكل، وبأي لغة.
الطلب الواضح من أول رسالة يطلع الملف مباشرة.

الفكرة:
$idea
""" + if (qa.isEmpty()) "" else "\nما صار:\n" + qa.joinToString("\n") { "- ${it.first} → ${it.second}" }
}

@Composable
fun PromptStudio(preview: Boolean) {
    val items = remember { mutableStateListOf<PItem>().apply { if (preview) addAll(listOf(PItem.User(tr(R.string.s_e65df2f7)), PItem.Ask(tr(R.string.s_ce49b629), listOf(tr(R.string.s_8497d825), tr(R.string.s_b4a184ba), tr(R.string.s_70cbbabf)), tr(R.string.s_de756643)))) } }
    var idea by remember { mutableStateOf<String?>(if (preview) tr(R.string.s_e65df2f7) else null) }
    val qa = remember { mutableStateListOf<Pair<String, String>>() }
    var input by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    var attachMenu by remember { mutableStateOf(false) }; var najeComputer by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope(); val clip = LocalClipboardManager.current; val ctx = androidx.compose.ui.platform.LocalContext.current
    fun turn(text: String, force: Boolean = false) {
        if (busy || text.isBlank()) return
        val lastAsk = items.lastOrNull() as? PItem.Ask
        val lastTalk = items.lastOrNull() as? PItem.Talk
        items.add(PItem.User(text)); input = ""
        if (idea == null) idea = text else if (lastAsk != null) qa.add(lastAsk.q to text) else if (lastTalk != null) qa.add(lastTalk.t.take(180) to text) else idea = idea + "\n" + text
        if (preview) return
        busy = true
        scope.launch {
            runCatching {
                val acc = StringBuilder()
                Backend.sse("/api/generate", JSONObject().put("type", "text").put("model", "core").put("prompt", enginePrompt(idea!!, qa, qa.size, force)).put("history", JSONArray()).put("files", JSONArray()).put("najeComputer", najeComputer)) { ev ->
                    ev.optString("text").takeIf { it.isNotEmpty() }?.let { acc.append(it) }; if (ev.has("replaceContent")) { acc.clear(); acc.append(ev.optString("replaceContent")) } }
                val raw = acc.toString().trim()
                val mdFence = Regex("```(?:md|markdown)\\s*([\\s\\S]*?)```").find(raw)
                val md = mdFence?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.startsWith("#") }
                    ?: raw.takeIf { it.startsWith("#") && !it.contains("```") }
                val around = if (mdFence != null) raw.removeRange(mdFence.range).trim() else ""
                if (around.isNotBlank()) items.add(PItem.Talk(around))
                if (md != null) items.add(PItem.Md(md))
                else if (around.isBlank()) items.add(PItem.Talk(raw.ifBlank { if (Lang.en) "Say that again in a sentence." else "عيدها بجملة." }))
            }.onFailure { items.add(PItem.Err(it.message ?: tr(R.string.s_ab6d4a0b))) }
            busy = false
        }
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (items.isEmpty()) item { Text(tr(R.string.s_7863c5c0), style = MaterialTheme.typography.headlineSmall, color = Ink)
                Text(tr(R.string.s_0f251187), color = Muted, modifier = Modifier.padding(top = 8.dp)) }
            items(items) { it0 -> when (val it = it0) {
                is PItem.User -> Row(Modifier.fillMaxWidth().padding(start = 48.dp), horizontalArrangement = Arrangement.End) { Text(it.t, Modifier.background(Raised, RoundedCornerShape(20.dp)).padding(16.dp, 10.dp), color = Ink) }
                is PItem.Talk -> CompositionLocalProvider(LocalReply provides { ans -> turn(ans) }) { RichText(it.t) }
                is PItem.Md -> Column(Modifier.fillMaxWidth().tile(16.dp).padding(16.dp)) {
                    Text(if (Lang.en) "Project prompt" else "برومبت المشروع", style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(it.file, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
                    Row(Modifier.padding(top = 8.dp)) {
                        TextButton({ clip.setText(AnnotatedString(it.file)) }) { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(if (Lang.en) "Copy" else "نسخ") }
                        TextButton({
                            val f = java.io.File(java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }, "naje-prompt.md")
                            f.writeText(it.file)
                            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                            ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/markdown").putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "naje-prompt.md"))
                        }) { Icon(Icons.Outlined.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("MD") }
                    }
                }
                is PItem.Ask -> Column { Text(it.q, style = MaterialTheme.typography.bodyLarge, color = Ink); if (it.why.isNotBlank()) Text(it.why, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        it.opts.forEach { o -> SuggestionChip({ turn(o) }, { Text(o) }) }
                        AssistChip({ turn(if (Lang.en) "Write the file" else "اكتب الملف", force = true) }, { Text(if (Lang.en) "Enough, write it" else "كفاية، اكتب الملف") }) } }
                is PItem.Ready -> Column(Modifier.fillMaxWidth().tile(16.dp).padding(16.dp)) {
                    Text(it.title.ifBlank { tr(R.string.s_563ffdeb) }, style = MaterialTheme.typography.titleMedium, color = Ink)
                    if (it.bestFor.isNotBlank()) Text(tr(R.string.s_b53887c2, it.bestFor), color = Muted, fontSize = 12.sp)
                    Text(it.prompt, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
                    Row(Modifier.padding(top = 8.dp)) { TextButton({ clip.setText(AnnotatedString(it.prompt)) }) { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr(R.string.s_eb32f766)) }
                        TextButton({ turn(tr(R.string.s_e2278351), force = true) }, enabled = !busy) { Text(tr(R.string.s_828d4a79)) } } }
                is PItem.Err -> Text(it.m, color = MaterialTheme.colorScheme.error)
            } }
            if (busy) item { Thinking() }
        }
        WebComposer(input, { input = it }, busy, null, "text", emptyList(), onAttach = { attachMenu = true }, onRemove = {}, onSettings = {}, grounding = false, onGrounding = {}, onSend = { turn(input) },
            attachOpen = attachMenu, onAttachDismiss = { attachMenu = false },
            attachPanel = {
                AttachSheet(false, { attachMenu = false }, { attachMenu = false }, { attachMenu = false }, { attachMenu = false },
                    computerOnly = true, computer = najeComputer,
                    onComputer = { attachMenu = false; toggleNajeComputer(ctx, najeComputer) { najeComputer = it } })
            })
    }
}
