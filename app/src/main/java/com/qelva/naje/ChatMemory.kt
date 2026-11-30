package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun L(ar: String, en: String) = if (Lang.en) en else ar

fun encodeMemoryNote(action: String, line: String) = action + "\u0001" + line
fun memoryNoteAction(s: String) = s.substringBefore('\u0001')
fun memoryNoteLine(s: String) = s.substringAfter('\u0001', s)

fun notesFromJson(m: JSONObject): List<String> {
    val a = m.optJSONArray("memoryNotes") ?: return emptyList()
    return (0 until a.length()).mapNotNull { i ->
        val o = a.optJSONObject(i)
        val line = o?.optString("line")?.ifBlank { null } ?: a.optString(i).takeIf { it.isNotBlank() } ?: return@mapNotNull null
        encodeMemoryNote(o?.optString("action").orEmpty().ifBlank { "save" }, line)
    }
}

fun notesToJson(notes: List<String>) = JSONArray().apply {
    notes.forEach { s -> put(JSONObject().put("action", memoryNoteAction(s)).put("line", memoryNoteLine(s))) }
}

private val SECRET = Regex("password|كلمة\\s*السر|رقم\\s*البطاقة|cvv|\\b\\d{13,19}\\b", RegexOption.IGNORE_CASE)

/** Same store as the website: GET/POST/DELETE /api/chat-memory, Firestore users/{uid}/chat_memory if the route is not up yet. */
@Composable fun ChatMemoryPanel() {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var botMemoryOpen by remember { mutableStateOf(false) }
    fun reload() { scope.launch {
        loading = true; err = null
        val uid = Backend.uid
        val loaded = runCatching {
            val j = JSONObject(Backend.get("/api/chat-memory"))
            val a = j.optJSONArray("items") ?: JSONArray()
            (0 until a.length()).map { a.getJSONObject(it) }
        }.recoverCatching {
            if (uid == null) throw it
            Backend.fsList("users/$uid/chat_memory")
        }
        loaded.onSuccess { items = it.sortedByDescending { o -> o.optLong("updatedAt") } }.onFailure { err = L("ما قدرنا نفتح الذاكرة.", "Couldn't open memory.") }
        loading = false
    } }
    LaunchedEffect(Unit) { reload() }
    Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
        Text(L("الذاكرة", "Memory"), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(L("نفس سجل الموقع. ناجي بيفتحها لما يحتاج يقرأ أو يكتب، مش كل رسالة. المحادثة المؤقتة ما بتكتب فيها.", "Same store as the website. Naje opens it to read or write only when it needs to. Temporary chats skip it."), color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        if (BotFeatureFlags.memoryEnabled) {
            BotMemoryEntryBanner(
                onOpen = { botMemoryOpen = true },
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }
        if (!loading && items.isEmpty() && err == null) Text(L("ما في محفوظات بعد.", "Nothing saved yet."), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
        items.forEach { o ->
            val id = o.optString("id").ifBlank { o.optString("_id") }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    o.optString("topic").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 11.sp) }
                    Text(o.optString("text"), color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
                }
                IconButton({ if (id.isBlank() || busy) return@IconButton; busy = true; scope.launch {
                    runCatching { Backend.del("/api/chat-memory/$id") }.recoverCatching { val uid = Backend.uid ?: throw it; Backend.fsDelete("users/$uid/chat_memory", id) }
                    busy = false; reload()
                } }, Modifier.size(36.dp)) { Icon(Icons.Outlined.Delete, L("امسح", "Delete"), tint = Muted, modifier = Modifier.size(18.dp)) }
            }
        }
        OutlinedTextField(draft, { draft = it.take(280) }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, shape = RoundedCornerShape(12.dp),
            placeholder = { Text(L("جملة تتذكّرها", "A line to remember"), color = Muted, fontSize = 13.sp) })
        TextButton({
            val text = draft.trim()
            if (text.length < 3 || busy) return@TextButton
            if (SECRET.containsMatchIn(text)) { err = L("ما بنحفظ أسرار أو أرقام بطاقات.", "Secrets and card numbers are not saved."); return@TextButton }
            busy = true; err = null
            scope.launch {
                val body = JSONObject().put("text", text).put("topic", L("ملاحظة", "Note"))
                val saved = runCatching { Backend.call("/api/chat-memory", body).optJSONObject("item") ?: error("empty") }
                if (saved.isSuccess) { busy = false; draft = ""; reload(); return@launch }
                val fail = saved.exceptionOrNull()
                if (fail is ApiError && fail.code == 400) { busy = false; err = L("ما انحفظت. الجملة قصيرة أو فيها سر.", "Not saved. Too short, or it looks like a secret."); return@launch }
                val uid = Backend.uid
                if (uid == null) { busy = false; err = fail?.message?.take(140) ?: L("ما انحفظت.", "Not saved."); return@launch }
                runCatching { Backend.fsCreate("users/$uid/chat_memory", JSONObject().put("text", text).put("topic", L("ملاحظة", "Note")).put("updatedAt", System.currentTimeMillis())) }
                    .onSuccess { draft = ""; reload() }
                    .onFailure { err = it.message?.take(140) ?: L("ما انحفظت.", "Not saved.") }
                busy = false
            }
        }, enabled = !busy) { Text(L("احفظ", "Save")) }
    }
    if (botMemoryOpen && BotFeatureFlags.memoryEnabled) {
        BotMemoryScreenSheet(onDismiss = { botMemoryOpen = false })
    }
}

@Composable fun MemoryChips(notes: List<String>) {
    if (notes.isEmpty()) return
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        notes.distinct().forEach { s ->
            val action = memoryNoteAction(s)
            val line = memoryNoteLine(s)
            val (label, bg) = when (action) {
                "open" -> L("فتح الذاكرة", "Opened memory") to ColorNoteOpen
                "forget" -> L("مسح من الذاكرة", "Forgot") to ColorNoteForget
                else -> L("انحفظ بالذاكرة", "Saved to memory") to ColorNoteSave
            }
            Text("$label · $line", color = Ink, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.background(bg, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp))
        }
    }
}

private val ColorNoteSave @Composable get() = if (IsDark) Field else androidx.compose.ui.graphics.Color(0xFFFFF6E5)
private val ColorNoteOpen @Composable get() = if (IsDark) Field else androidx.compose.ui.graphics.Color(0xFFE8F3FF)
private val ColorNoteForget @Composable get() = if (IsDark) Field else androidx.compose.ui.graphics.Color(0xFFFFE8E8)
