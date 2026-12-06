package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

/*
 * More of the website's open reply environment (replyWidgets.ts / NajeSmartWidgets.tsx), as native cards.
 * Blocks: naje-details, naje-compare, naje-timeline, naje-metrics, naje-points, naje-split, naje-cards,
 * naje-quiz, naje-sources, naje-map. Same JSON the website reads. Dispatched from SiteBlock (SiteBlocks.kt).
 * Not ported yet: naje-gallery, naje-diagram, naje-form, naje-choose, naje-geo, naje-doc, naje-3d.
 */
val MORE_FENCES = setOf(
    "naje-details", "naje-compare", "naje-timeline", "naje-metrics", "naje-points", "naje-split",
    "naje-cards", "naje-quiz", "naje-sources", "naje-map",
)

private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
private fun JSONArray?.strs(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it).trim() }
private fun JSONObject.s(k: String): String = optString(k).trim()

@Composable private fun NHead(title: String) {
    if (title.isNotBlank()) Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(bottom = 10.dp).semantics { heading() })
}

@Composable private fun NDot(label: String) = Box(Modifier.size(24.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
    Text(label, color = Paper, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
}

@Composable private fun NCard(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).chatCard(18.dp).padding(16.dp), content = content)

private fun tone(t: String): Color = when (t.lowercase()) {
    "ok" -> Color(0xFF16A34A); "warn" -> Color(0xFFD97706); "danger" -> Color(0xFFDC2626); else -> Color(0xFF71717A)
}

@Composable fun NajeMoreBlock(lang: String, j: JSONObject) {
    when (lang) {
        "naje-details" -> NDetails(j)
        "naje-compare" -> NCompare(j)
        "naje-timeline" -> NTimeline(j)
        "naje-metrics" -> NMetrics(j)
        "naje-points", "naje-split" -> NPoints(j)
        "naje-cards" -> NCards(j)
        "naje-quiz" -> NQuiz(j)
        "naje-sources" -> NSources(j)
        "naje-map" -> NMap(j)
    }
}

@Composable private fun NDetails(j: JSONObject) = NCard {
    NHead(j.s("title"))
    j.s("summary").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 8.dp)) }
    j.optJSONArray("sections").objs().forEachIndexed { i, sec ->
        var open by rememberSaveable(i, sec.s("title")) { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).field(14.dp).clickable { open = !open }.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(sec.s("title"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                sec.s("tag").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp)) }
                Text(if (open) "−" else "+", color = Muted, fontSize = 16.sp)
            }
            if (open) Text(sec.s("body"), color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable private fun NCompare(j: JSONObject) = NCard {
    NHead(j.s("title"))
    val cols = j.optJSONArray("columns").strs()
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Spacer(Modifier.weight(1f))
        cols.forEach { Text(it, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) }
    }
    j.optJSONArray("rows").objs().forEach { r ->
        val win = if (r.has("winner")) r.optInt("winner", -1) else -1
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(r.s("label"), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 4.dp))
            r.optJSONArray("values").strs().forEachIndexed { i, v ->
                Text((if (i == win) "✓ " else "") + v, color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
                    fontWeight = if (i == win) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f).padding(horizontal = 4.dp))
            }
        }
    }
    j.s("verdict").takeIf { it.isNotBlank() }?.let { Text(it, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp)) }
}

@Composable private fun NTimeline(j: JSONObject) = NCard {
    NHead(j.s("title"))
    val ev = j.optJSONArray("events").objs()
    ev.forEachIndexed { i, e ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxHeight()) {
                Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(Ink))
                if (i < ev.lastIndex) Box(Modifier.weight(1f).width(1.5.dp).background(Line))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).padding(bottom = 12.dp)) {
                e.s("date").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                Text(e.s("title"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                e.s("text").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 13.sp, lineHeight = 20.sp) }
            }
        }
    }
}

@Composable private fun NMetrics(j: JSONObject) = NCard {
    NHead(j.s("title"))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        j.optJSONArray("items").objs().forEach { m ->
            Column(Modifier.widthIn(min = 96.dp).field(14.dp).padding(12.dp)) {
                Text(m.s("label"), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text(m.s("value"), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                m.s("delta").takeIf { it.isNotBlank() }?.let { Text(it, color = tone(m.s("tone")), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable private fun NPoints(j: JSONObject) = NCard {
    NHead(j.s("title"))
    j.optJSONArray("items").objs().forEachIndexed { i, p ->
        Row(Modifier.padding(top = if (i == 0) 0.dp else 12.dp)) {
            NDot(p.s("n").ifBlank { "${i + 1}" }); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(p.s("title"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                p.s("text").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 13.sp, lineHeight = 20.sp) }
            }
        }
    }
}

@Composable private fun NCards(j: JSONObject) = NCard {
    NHead(j.s("title"))
    j.optJSONArray("cards").objs().forEachIndexed { i, c ->
        var back by rememberSaveable(i, c.s("front")) { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else 8.dp).field(14.dp).clickable { back = !back }.padding(14.dp)) {
            Text(if (back) c.s("back") else c.s("front"), color = Ink, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = if (back) FontWeight.Normal else FontWeight.SemiBold)
            Text(if (back) (if (Lang.en) "Tap to flip back" else "اضغط للرجوع") else (if (Lang.en) "Tap to flip" else "اضغط لقلب البطاقة"), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable private fun NQuiz(j: JSONObject) = NCard {
    NHead(j.s("title"))
    j.optJSONArray("questions").objs().forEachIndexed { qi, q ->
        var picked by rememberSaveable(qi, q.s("q")) { mutableStateOf(-1) }
        val ans = q.optInt("answer", -1)
        Text(q.s("q"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = if (qi == 0) 0.dp else 14.dp, bottom = 6.dp))
        q.optJSONArray("options").strs().forEachIndexed { oi, o ->
            val done = picked >= 0
            val col = when { !done -> Line; oi == ans -> Color(0xFF16A34A); oi == picked -> Color(0xFFDC2626); else -> Line }
            Text(o, color = Ink, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp))
                .border(if (done && (oi == ans || oi == picked)) 1.5.dp else 1.dp, col, RoundedCornerShape(12.dp))
                .clickable(enabled = !done) { picked = oi }.padding(horizontal = 12.dp, vertical = 10.dp))
        }
        if (picked >= 0) q.s("why").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@Composable private fun NSources(j: JSONObject) = NCard {
    NHead(if (Lang.en) "Sources" else "المصادر")
    val uri = LocalUriHandler.current
    j.optJSONArray("items").objs().forEach { s ->
        val url = s.s("url")
        Text(s.s("name").ifBlank { url }, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Line, RoundedCornerShape(12.dp))
                .clickable(enabled = url.startsWith("http")) { runCatching { uri.openUri(url) } }.padding(horizontal = 12.dp, vertical = 10.dp))
    }
}

@Composable private fun NMap(j: JSONObject) = NCard {
    NHead(j.s("title"))
    j.optJSONObject("root")?.let { r ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ink).padding(12.dp)) {
            Text(r.s("title"), color = Paper, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            r.s("text").takeIf { it.isNotBlank() }?.let { Text(it, color = Paper.copy(alpha = .8f), fontSize = 12.sp, lineHeight = 18.sp) }
        }
    }
    j.optJSONArray("nodes").objs().forEach { n ->
        Box(Modifier.padding(start = 20.dp).width(1.5.dp).height(12.dp).background(Line))
        Column(Modifier.fillMaxWidth().field(14.dp).padding(12.dp)) {
            Text(n.s("title"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            n.s("text").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 12.sp, lineHeight = 18.sp) }
        }
    }
    j.optJSONObject("result")?.let { r ->
        Box(Modifier.padding(start = 20.dp).width(1.5.dp).height(12.dp).background(Line))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.5.dp, Ink, RoundedCornerShape(14.dp)).padding(12.dp)) {
            Text(r.s("title"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            r.s("text").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 12.sp, lineHeight = 18.sp) }
        }
    }
}
