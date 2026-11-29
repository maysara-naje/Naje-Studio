package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** One content-search hit: the chat it belongs to, its title, and a snippet around the first match. */
data class ContentHit(
    val chatId: String,
    val title: String,
    val snippet: String,
    val at: Long = 0L,
    val type: String = "text",
)

/**
 * Full-text search across chat messages. Uses the server route when it exists and quietly falls back
 * to the threads already cached on this device when it is missing (404) or the network is down.
 */
object ContentSearch {
    private const val LIMIT = 10

    suspend fun search(ctx: Context, query: String, types: Map<String, String>): List<ContentHit> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        remote(ctx, q, types)?.let { return it }
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { local(ctx, q, types) }
    }

    /** Null means «the route isn't there / didn't answer», so the caller can fall back. An empty list is a real "no matches". */
    private suspend fun remote(ctx: Context, q: String, types: Map<String, String>): List<ContentHit>? {
        val body = kotlinx.coroutines.withTimeoutOrNull(4_000) {
            runCatching {
                Backend.get("/api/chat/search?q=" + java.net.URLEncoder.encode(q, "UTF-8") + "&limit=$LIMIT")
            }.getOrNull()
        }?.takeIf { it.isNotBlank() } ?: return null
        val arr = runCatching { JSONObject(body).optJSONArray("items") }.getOrNull() ?: return null
        val known = types + runCatching { ChatCache.index(ctx).associate { it.id to it.type } }.getOrDefault(emptyMap())
        val out = ArrayList<ContentHit>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("chatId").ifBlank { o.optString("chat_id") }
            if (id.isBlank()) continue
            val title = o.optString("title").ifBlank { localTitle(ctx, id) }
            out.add(ContentHit(id, title, o.optString("snippet"), o.optLong("updatedAt"), known[id] ?: "text"))
        }
        return out.sortedByDescending { it.at }
    }

    private fun local(ctx: Context, q: String, types: Map<String, String>): List<ContentHit> {
        val out = ArrayList<ContentHit>()
        val seen = HashSet<String>()
        val cached = ChatCache.index(ctx)
        cached.forEach { c ->
            if (!seen.add(c.id)) return@forEach
            val msgs = ChatCache.thread(ctx, c.id)
            snippetFor(msgs.map { it.text }, q)?.let { out.add(ContentHit(c.id, c.title.ifBlank { fallbackTitle() }, it, c.at, types[c.id] ?: c.type)) }
        }
        Local.chats(ctx).forEach { (id, title, at) ->
            if (!seen.add(id)) return@forEach
            val msgs = Local.load(ctx, id)
            snippetFor(msgs.map { it.text }, q)?.let { out.add(ContentHit(id, title.ifBlank { fallbackTitle() }, it, at, "text")) }
        }
        return out.sortedByDescending { it.at }.take(LIMIT)
    }

    private fun snippetFor(texts: List<String>, q: String): String? {
        texts.forEach { t ->
            val at = t.indexOf(q, ignoreCase = true)
            if (at >= 0) {
                val start = (at - 36).coerceAtLeast(0)
                val end = (at + q.length + 64).coerceAtMost(t.length)
                return (if (start > 0) "…" else "") + t.substring(start, end).replace('\n', ' ') + (if (end < t.length) "…" else "")
            }
        }
        return null
    }

    private fun localTitle(ctx: Context, id: String): String =
        ChatCache.index(ctx).firstOrNull { it.id == id }?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle()

    private fun fallbackTitle() = if (Lang.en) "Chat" else "محادثة"
}

@Composable private fun highlighted(snippet: String, query: String): AnnotatedString {
    val q = query.trim()
    if (q.isBlank()) return AnnotatedString(snippet)
    return buildAnnotatedString {
        var i = 0
        while (i < snippet.length) {
            val at = snippet.indexOf(q, i, ignoreCase = true)
            if (at < 0) { append(snippet.substring(i)); break }
            append(snippet.substring(i, at))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(snippet.substring(at, at + q.length)) }
            i = at + q.length
        }
    }
}

/** A content hit row under «في المحتوى». */
@Composable fun ChatSearchHitRow(hit: ContentHit, query: String, onOpen: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).heightIn(min = 54.dp).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(hit.title.ifBlank { if (Lang.en) "Chat" else "محادثة" }, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (hit.snippet.isNotBlank()) Text(highlighted(hit.snippet, query), color = Muted, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Debounced content search state (300 ms after the last keystroke). Null means «still searching». */
@Composable fun rememberContentHits(query: String, types: Map<String, String>): List<ContentHit>? {
    val ctx = LocalContext.current
    var hits by remember { mutableStateOf<List<ContentHit>?>(emptyList()) }
    val typeKey = types.entries.joinToString("|") { "${it.key}:${it.value}" }
    LaunchedEffect(query, typeKey) {
        if (query.trim().length < 2) { hits = emptyList(); return@LaunchedEffect }
        hits = null
        kotlinx.coroutines.delay(300)
        hits = runCatching { ContentSearch.search(ctx, query, types) }.getOrDefault(emptyList())
    }
    return hits
}
