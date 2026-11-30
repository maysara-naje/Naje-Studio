package com.qelva.naje

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Campaign wave 1 (t448u): thinking timeline (f4) and cost receipt (f6). Every number here comes from the run's own events — nothing is estimated or invented. */

private fun L(ar: String, en: String) = if (Lang.en) en else ar
private fun num(v: Double): String { val r = Math.round(v * 100) / 100.0; return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString() }

/** Arabic counted nouns: 1 · 2 (dual) · 3–10 (plural) · 11+ (singular accusative). */
private fun arCount(n: Int, one: String, two: String, few: String, many: String) = when { n == 1 -> one; n == 2 -> two; n in 3..10 -> "$n $few"; else -> "$n $many" }
private fun stepsLabel(n: Int) = if (Lang.en) "$n ${if (n == 1) "step" else "steps"}" else arCount(n, "خطوة واحدة", "خطوتين", "خطوات", "خطوة")
private fun searchLabel(n: Int) = if (Lang.en) "$n ${if (n == 1) "search" else "searches"}" else arCount(n, "بحث واحد", "بحثين", "عمليات بحث", "عملية بحث")
private fun secLabel(ms: Long): String {
    val s = maxOf(1L, Math.round(ms / 1000.0))
    if (Lang.en) return "Thought for ${s}s"
    return when (s) {
        1L -> "فكّر ثانية"
        2L -> "فكّر ثانيتين"
        else -> "فكّر $s ثواني"
    }
}

fun hasTimeline(m: Msg) = m.role == "assistant" && (m.thought.isNotBlank() || m.thinkMs != null || m.searches > 0 || m.steps.isNotEmpty() || SearchSourcesStore.hasAny(m.id))

/** f4 — one folded line («فكّر 8 ث · 3 خطوات · 4 مواقع»); tap opens the timeline: live searched sites, steps, and thought summary. */
@Composable fun ThoughtTimeline(m: Msg, startOpen: Boolean = false) {
    val sources = SearchSourcesStore.forMessage(m.id)
    val searching = SearchSourcesStore.isSearching(m.id)
    val queries = SearchSourcesStore.queriesFor(m.id)
    val liveSearching = searching && m.text.isBlank()
    val siteCount = if (sources.isNotEmpty()) uniqueSiteCount(sources) else m.searches
    var open by remember { mutableStateOf(startOpen || liveSearching) }
    LaunchedEffect(sources.size, liveSearching) {
        if (liveSearching && (sources.isNotEmpty() || queries.isNotEmpty())) open = true
    }
    val parts = buildList {
        m.thinkMs?.let { add(secLabel(it)) }
        if (m.steps.isNotEmpty()) add(stepsLabel(m.steps.size))
        if (siteCount > 0 || searching) add(formatThinkingSearchLabel(siteCount, isDone = !liveSearching))
        if (isEmpty()) add(L("عرض ملخص التفكير", "Show thinking summary"))
    }
    val still = LocalStill.current
    Column(Modifier.padding(bottom = 8.dp)) {
        Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable { open = !open }.heightIn(min = 40.dp).padding(horizontal = 8.dp)
            .semantics { contentDescription = parts.joinToString(" · ") }, verticalAlignment = Alignment.CenterVertically) {
            if (sources.isNotEmpty()) {
                SearchFaviconStack(sources = sources, maxCount = 3, iconSize = 18.dp)
                Spacer(Modifier.width(8.dp))
            } else {
                Icon(Icons.Outlined.Psychology, null, Modifier.size(16.dp), tint = W.muted); Spacer(Modifier.width(6.dp))
            }
            Text(parts.joinToString(" · "), color = W.muted, fontSize = 13.sp, letterSpacing = 0.sp)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp).rotate(if (open) 180f else 0f), tint = W.muted)
        }
        AnimatedVisibility(open, enter = if (still) fadeIn(tween(0)) else fadeIn(tween(180)) + expandVertically(tween(180)), exit = fadeOut(tween(120)) + shrinkVertically(tween(120))) {
            Column(Modifier.padding(start = 14.dp, top = 6.dp)) {
                if (sources.isNotEmpty() || queries.isNotEmpty()) {
                    LiveSearchSitesStream(
                        sources = sources,
                        queries = queries,
                        isStreaming = liveSearching,
                        maxInlineRows = 0,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                val rows = m.steps.map { it.title to it.output } + (if (m.thought.isNotBlank()) parseThoughtTimeline(m.thought) else emptyList())
                rows.forEachIndexed { i, (title, body) ->
                    Row {
                        Column(Modifier.width(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(W.zinc700))
                            if (i < rows.lastIndex) Box(Modifier.padding(top = 2.dp).width(1.dp).height(if (body.isBlank()) 20.dp else 36.dp).background(W.zinc300))
                        }
                        Spacer(Modifier.width(8.dp))
                        // AI Studio v7 timeline: bold step heading (15.5sp, #141413) + markdown body (14.5sp, leading 1.78, zinc-600).
                        Column(Modifier.padding(bottom = 14.dp)) {
                            if (title.isNotBlank()) Text(title, color = W.reply, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp, lineHeight = 22.sp)
                            if (body.isNotBlank()) androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides W.icon) {
                                Box(Modifier.padding(top = if (title.isNotBlank()) 4.dp else 0.dp)) { RichText(body.take(4000)) } }
                        }
                    }
                }
            }
        }
    }
}

/** AI Studio v7 parseThoughtTimeline: split on blank lines; a standalone **bold** / # heading line becomes the step title;
 *  internal engine names read as «نظام ناجي الذكي». */
fun parseThoughtTimeline(raw: String): List<Pair<String, String>> {
    val clean = raw.replace(Regex("(?i)google adk|naje_adk_computer_agent|gemini-[\\w.\\-]+"), if (Lang.en) "Naje smart system" else "نظام ناجي الذكي").trim()
    val out = mutableListOf<Pair<String, String>>()
    clean.split(Regex("\\n{2,}")).map { it.trim() }.filter { it.isNotBlank() }.forEach { chunk ->
        val lines = chunk.lines(); val first = lines.first().trim()
        val h = Regex("^(?:#{1,4}\\s+(.+)|\\*\\*(.+?)\\*\\*:?)$").matchEntire(first)
        val title = h?.let { (it.groupValues[1].ifBlank { it.groupValues[2] }).trim() }
        val body = if (title != null) lines.drop(1).joinToString("\n").trim() else chunk
        if (title != null && body.isBlank() && out.isNotEmpty() && out.last().second.isBlank()) out[out.lastIndex] = out.last().first to title
        else if (title == null && out.isNotEmpty() && out.last().second.isBlank()) out[out.lastIndex] = out.last().first to body
        else out += (title ?: "") to body
    }
    if (out.isNotEmpty() && out.first().first.isBlank()) out[0] = (if (Lang.en) "Thinking summary" else "ملخص التفكير") to out[0].second
    return out
}

/** f6 — the receipt shows only after a real charge; detail lists only fields the server actually sent. */
fun wantsReceipt(m: Msg, hasUi: Boolean) = false && m.role == "assistant" // owner T8: no cost lines under replies && (m.cost ?: 0.0) > 0.0 && (hasUi || m.media.isNotEmpty() || m.steps.size >= 2)

@Composable fun CostReceipt(m: Msg, startOpen: Boolean = false) {
    val c = m.cost ?: return
    var open by remember { mutableStateOf(startOpen) }
    val line = (if (Lang.en) "Cost ${num(c)} ${if (c == 1.0) "point" else "points"}" else "كلّفت ${num(c)} نقطة") +
        ""
    Column(Modifier.padding(top = 8.dp)) {
        Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = !open }.heightIn(min = 32.dp).padding(horizontal = 4.dp)
            .semantics { contentDescription = line }, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Toll, null, Modifier.size(12.dp), tint = W.amber700); Spacer(Modifier.width(4.dp))
            Text(bidiIsolate(line), color = W.amber700, fontSize = 11.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium)
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.zinc50).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                @Composable fun R(k: String, v: String) = Row { Text(k, color = W.muted, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text(bidiIsolate(v), color = W.ink, fontSize = 12.sp) }
                val isAdmin = UserFlags.admin || UserTier.isAdmin
                if (isAdmin) {
                    m.tokIn?.takeIf { it > 0 }?.let { R(L("توكنز الإدخال", "Input tokens"), it.toString()) }
                    m.tokOut?.takeIf { it > 0 }?.let { R(L("توكنز الإخراج", "Output tokens"), it.toString()) }
                }
                if (m.media.isNotEmpty()) R(L("ملفات وسائط", "Media files"), m.media.size.toString())
                m.refunded?.takeIf { it > 0 }?.let { R(L("رجعنالك", "Refunded"), num(it)) }
                HorizontalDivider(color = W.line)
                R(L("المجموع", "Total"), num(c) + if (Lang.en) " pts" else " نقطة")
            }
        }
    }
}

/** History: reactions saved on messages (messages.reaction — Naje's reaction-only turns and the user's own) come back as pills. */
fun restoreReactions(rows: List<org.json.JSONObject>, msgs: List<Msg>) {
    val tail = msgs.takeLast(rows.size)
    rows.zip(tail).forEach { (j, m) -> j.optString("reaction").takeIf { it.isNotBlank() && it != "null" }?.let { Reactions.map[m.id] = it } }
}
