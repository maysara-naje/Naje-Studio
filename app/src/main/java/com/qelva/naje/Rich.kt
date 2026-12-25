package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val looksLikeCode = Regex("^(\\s{2,}|import |from |def |class |const |let |function |public |val |fun |<\\w|#include|\\$ )")

private sealed class Blk { data class Code(val lang: String, val body: String, val live: Boolean = false) : Blk(); data class Table(val rows: List<List<String>>) : Blk()
    data class Quote(val body: String) : Blk(); object Rule : Blk(); data class Prose(val body: String) : Blk(); data class Math(val body: String) : Blk() }

private fun cells(l: String) = l.trim().trim('|').split('|').map { it.trim() }
private val tableSep = Regex("^\\s*\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?\\s*$")

/** True inside black assistant bubbles (Build, Agent, Brand, Bot, CV) so prose text renders white. */
val LocalOnDarkBubble = androidx.compose.runtime.compositionLocalOf { false }

private fun parse(text: String): List<Blk> {
    val out = mutableListOf<Blk>(); val buf = StringBuilder(); val lines = text.lines(); var i = 0
    fun flush() { if (buf.isNotBlank()) out.add(Blk.Prose(buf.toString().trimEnd('\n'))); buf.clear() }
    while (i < lines.size) { val l = lines[i]; val t = l.trimStart()
        when {
            t.startsWith("```") || t.startsWith("~~~") -> {
                flush()
                val fence = if (t.startsWith("~~~")) "~~~" else "```"
                val info = t.removePrefix(fence).trim()
                val lang = info.substringBefore(' ').substringBefore('{').trim().lowercase()
                val c = StringBuilder(); i++
                while (i < lines.size && !lines[i].trimStart().startsWith(fence)) { c.append(lines[i]).append('\n'); i++ }
                val closed = i < lines.size && lines[i].trimStart().startsWith(fence)
                var body = c.toString().trimEnd()
                if (lang == "naje-writing" || lang == "writing") {
                    Regex("title=\"([^\"]+)\"").find(info)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
                        ?.let { body = "# $it\n$body" }
                }
                out.add(Blk.Code(lang, body, live = !closed)); i++; continue }   // unclosed fence (cut output) still renders as code
            t.startsWith("<svg", ignoreCase = true) -> { flush(); val s = StringBuilder(l).append('\n'); var closed = t.contains("</svg>", ignoreCase = true); i++
                while (!closed && i < lines.size) { val nl = lines[i]; s.append(nl).append('\n'); if (nl.contains("</svg>", ignoreCase = true)) closed = true; i++ }
                out.add(Blk.Code("naje-diagram", s.toString().trimEnd(), live = !closed)); continue }
            (t.startsWith("$$") || t.startsWith("\\[")) -> { flush()
                val isD = t.startsWith("$$"); val close = if (isD) "$$" else "\\]"
                val first = t.removePrefix(if (isD) "$$" else "\\[").trim(); i++
                if (first.endsWith(close) && first.length > close.length) { out.add(Blk.Math(first.removeSuffix(close).trim())); continue }
                val b = StringBuilder(first)
                while (i < lines.size && !lines[i].trimStart().startsWith(close)) { b.append('\n').append(lines[i]); i++ }
                if (i < lines.size) { val last = lines[i].trimStart().removePrefix(close).trim(); if (last.isNotBlank()) b.append('\n').append(last); i++ }
                out.add(Blk.Math(b.toString().trim())); continue }
            t.startsWith("|") && i + 1 < lines.size && tableSep.matches(lines[i + 1]) -> { flush(); val rows = mutableListOf(cells(l)); i += 2
                while (i < lines.size && lines[i].trimStart().startsWith("|")) { rows.add(cells(lines[i])); i++ }; out.add(Blk.Table(rows)); continue }
            t.startsWith(">") -> { flush(); val q = StringBuilder(); while (i < lines.size && lines[i].trimStart().startsWith(">")) { q.append(lines[i].trimStart().removePrefix(">").trimStart()).append('\n'); i++ }
                out.add(Blk.Quote(q.toString().trimEnd())); continue }
            Regex("^\\s*(\\*{3,}|-{3,}|_{3,})\\s*$").matches(l) -> { flush(); out.add(Blk.Rule) }
            looksLikeCode.containsMatchIn(l) && i + 1 < lines.size && looksLikeCode.containsMatchIn(lines[i + 1]) && !Regex("^\\s*([-*•]|\\d+[.)])\\s").containsMatchIn(l) -> { flush()
                val c = StringBuilder(); while (i < lines.size && lines[i].isNotBlank() && !lines[i].trimStart().startsWith("```")) { c.append(lines[i]).append('\n'); i++ }
                out.add(Blk.Code("", c.toString().trimEnd())); continue }
            else -> buf.append(l).append('\n') }
        i++ }
    flush(); return out
}

private fun sub(c: Char): String = when (c) { '0' -> "₀"; '1' -> "₁"; '2' -> "₂"; '3' -> "₃"; '4' -> "₄"; '5' -> "₅"; '6' -> "₆"; '7' -> "₇"; '8' -> "₈"; '9' -> "₉"; '+' -> "₊"; '-' -> "₋"; '=' -> "₌"; '(' -> "₍"; ')' -> "₎"; 'n' -> "ₙ"; 'i' -> "ᵢ"; 'x' -> "ₓ"; else -> "_$c" }
private fun sup(c: Char): String = when (c) { '0' -> "⁰"; '1' -> "¹"; '2' -> "²"; '3' -> "³"; '4' -> "⁴"; '5' -> "⁵"; '6' -> "⁶"; '7' -> "⁷"; '8' -> "⁸"; '9' -> "⁹"; '+' -> "⁺"; '-' -> "⁻"; '=' -> "⁼"; '(' -> "⁽"; ')' -> "⁾"; 'n' -> "ⁿ"; 'i' -> "ⁱ"; 'x' -> "ˣ"; else -> "^$c" }
internal fun texToUnicode(s: String): String { var t = s.trim()
    t = t.replace(Regex("\\\\frac\\{([^}]+)\\}\\{([^}]+)\\}"), "($1)/($2)")
    t = t.replace(Regex("\\\\sqrt\\{?([^}]+)\\}?"), "√($1)")
    t = t.replace(Regex("\\\\(?:text|mathrm)\\{([^}]+)\\}"), "$1")
    t = t.replace("\\alpha", "α").replace("\\beta", "β").replace("\\gamma", "γ").replace("\\delta", "δ").replace("\\epsilon", "ε").replace("\\theta", "θ").replace("\\lambda", "λ").replace("\\mu", "μ").replace("\\pi", "π").replace("\\sigma", "σ").replace("\\phi", "φ").replace("\\omega", "ω").replace("\\eta", "η").replace("\\Delta", "Δ").replace("\\Sigma", "Σ").replace("\\Omega", "Ω").replace("\\nabla", "∇")
    t = t.replace("\\cdot", "·").replace("\\times", "×").replace("\\pm", "±").replace("\\leq", "≤").replace("\\geq", "≥").replace("\\neq", "≠").replace("\\approx", "≈").replace("\\infty", "∞").replace("\\sum", "∑").replace("\\int", "∫").replace("\\partial", "∂").replace("\\to", "→").replace("\\rightarrow", "→")
    t = t.replace(Regex("_\\{([^}]+)\\}"), { m -> val g = m.groupValues[1]; val r = g.map { sub(it) }; if (r.none { it.startsWith("_") }) r.joinToString("") else "_" + g })
    t = t.replace(Regex("\\^\\{([^}]+)\\}"), { m -> val g = m.groupValues[1]; val r = g.map { sup(it) }; if (r.none { it.startsWith("^") }) r.joinToString("") else "^" + g })
    t = t.replace(Regex("_([0-9+\\-=()nix])(?![A-Za-z])"), { m -> sub(m.groupValues[1][0]) })
    t = t.replace(Regex("\\^([0-9+\\-=()nix])(?![A-Za-z])"), { m -> sup(m.groupValues[1][0]) })
    return t.replace(Regex("\\\\"), "").replace(Regex("[{}]"), "") }

/** Drop an unresolved figure marker only outside code fences, so a fenced example stays visible. */
private fun stripFig(text: String): String {
    val rx = Regex("\\{\\{\\s*FIG\\s*:[^}]*\\}\\}")
    return text.split("```").mapIndexed { i, p -> if (i % 2 == 1) p else p.replace(rx, "") }.joinToString("```")
}

/** Markdown for replies: code, tables, quotes, and a real photo only from a host we resolved ourselves. */
@Composable
fun RichText(text: String) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val reply = LocalReply.current
    val onDark = LocalOnDarkBubble.current
    val proseInk = if (onDark) Color.White else Ink
    val proseMuted = if (onDark) Color(0xFFD4D4D8) else Muted
    val cleaned = remember(text) { stripFig(text) }
    val extractedClarify = remember(cleaned) {
        if (Regex("(?:```|~~~)naje-[\\w-]+", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)) null
        else extractClarificationSpecFromText(cleaned).spec
    }
    val blocks = remember(cleaned) { parse(cleaned) }
    blocks.forEach { b -> when (b) {
        is Blk.Code -> CompositionLocalProvider(LocalOnDarkBubble provides false) {
            if (!NajeBlock(b.lang, b.body, b.live)) CodeBlock(b.body, b.lang)
        }
        is Blk.Table -> CompositionLocalProvider(LocalOnDarkBubble provides false) { MdTable(b.rows) }
        is Blk.Quote -> Row(Modifier.height(IntrinsicSize.Min)) { Box(Modifier.width(2.dp).fillMaxHeight().background(if (onDark) Color(0x55FFFFFF) else Line)); Spacer(Modifier.width(10.dp)); Box(Modifier.weight(1f)) { Prose(b.body, proseMuted) } }
        is Blk.Math -> MathBlock(b.body)
        Blk.Rule -> NajeDivider(Modifier.padding(vertical = 8.dp))
        is Blk.Prose -> if (extractedClarify != null) {
            val lead = remember(b.body) { stripClarificationQuestionsFromMarkdown(b.body) }
            if (lead.isNotBlank()) Prose(lead, proseInk)
        } else {
            Prose(b.body, proseInk)
        } } }
    if (extractedClarify != null) {
        CompositionLocalProvider(LocalOnDarkBubble provides false) {
            NajeClarificationCard(
                spec = extractedClarify,
                onSubmitPlan = { compiled, _ -> reply(compiled) },
            )
        }
    }
}

/** Inside chat bubbles long-press belongs to the reaction bar (owner note); text selection lives in the ⋯ sheet. */
val LocalProseSelectable = androidx.compose.runtime.compositionLocalOf { true }
@Composable private fun Prose(b: String, color: Color) { if (LocalProseSelectable.current) SelectionContainer { ProseBody(b, color) } else ProseBody(b, color) }
@Composable private fun ProseBody(b: String, color: Color) = run { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val onDark = LocalOnDarkBubble.current
    val headingColor = if (onDark) Color.White else Ink
    val bulletColor = if (onDark) Color(0xFFA1A1AA) else Muted
    val body = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content, fontSize = 15.5.sp, lineHeight = 27.sp, letterSpacing = 0.sp)
    val segments = remember(b) { segmentPoetryText(b) }
    segments.forEach { seg -> when (seg) {
        is TextSegment.Poem -> PoetryBlock(verses = seg.verses, color = color, fontSize = 15.5.sp, lineHeight = 28.sp)
        is TextSegment.Prose -> seg.text.lines().forEach { raw -> val l = raw.trimEnd()
            val lm = Regex("^(\\s*)([-*•]|\\d+[.)])\\s+").find(l)
            val trimmed = l.trimStart()
            val reply = LocalReply.current
            when {
                l.isBlank() -> Spacer(Modifier.height(4.dp))
                trimmed.startsWith("↳") || trimmed.startsWith("↪") -> {
                    NajeFollowUpPromptButton(text = trimmed, onSelect = reply)
                }
                Regex("^!\\[([^\\]]*)\\]\\((https://[^)\\s]+)\\)\\s*$").matchEntire(l.trim())?.let { im ->
                    val url = im.groupValues[2]
                    if (safePhoto(url)) ReplyImage(url, im.groupValues[1]) else if (im.groupValues[1].isNotBlank()) Text(im.groupValues[1], color = color, style = body)
                    true
                } == true -> Unit
                l.startsWith("#") -> { val lvl = l.takeWhile { it == '#' }.length
                    Text(inline(l.trimStart('#', ' ')), Modifier.padding(top = if (lvl <= 2) 10.dp else 2.dp), style = (if (lvl <= 2) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium).copy(textDirection = TextDirection.Content), color = headingColor) }
                lm != null -> Row(Modifier.padding(start = (lm.groupValues[1].length / 2 * 14).dp)) { val mk = lm.groupValues[2]
                    Text(if (mk.first().isDigit()) mk.trimEnd(')').let { if (it.endsWith('.')) it else "$it." } else if (lm.groupValues[1].isEmpty()) "•" else "◦", color = bulletColor, modifier = Modifier.width(24.dp), style = body)
                    val after = l.substring(lm.range.last + 1); val lets = after.filter { it.isLetter() }; val latin = lets.isNotEmpty() && lets.count { it in 'A'..'Z' || it in 'a'..'z' }.toDouble() / lets.length > 0.6
                    Text(inline(after), color = color, style = body.copy(textDirection = if (latin) TextDirection.Ltr else TextDirection.Content), textAlign = if (latin) TextAlign.Start else TextAlign.Unspecified) }
                else -> Text(inline(l), color = color, style = body)
            } } } } } }

@Composable
private fun NajeFollowUpPromptButton(text: String, onSelect: (String) -> Unit) {
    val prompt = text.removePrefix("↳").removePrefix("↪").trim()
    if (prompt.isBlank()) return
    Row(
        modifier = Modifier
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Tile)
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .clickable { onSelect(prompt) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "↳",
            color = Muted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = prompt,
            color = Ink,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
        )
    }
}

@Composable internal fun najeInlineAnnotated(s: String): AnnotatedString = inline(s)

@Composable private fun inline(s: String): AnnotatedString {
    val onDark = LocalOnDarkBubble.current
    val code = if (onDark) Color(0x2EFFFFFF) else Raised
    val link = if (onDark) Color(0xFF93C5FD) else MaterialTheme.colorScheme.primary
    val mutedCol = if (onDark) Color(0xFFA1A1AA) else Muted
    return remember(s, onDark, code, link, mutedCol) { buildAnnotatedString { var rest = s
        val rx = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`|\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)|(https?://[^\\s)]+)|(?<![\\w*])\\*([^*\\s][^*]*?)\\*(?!\\w)|\\[(\\d{1,2})]|~~(.+?)~~|\\$([^$\\s](?:[^$]{0,38}[^$\\s])?)\\$|\\\\\\((.+?)\\\\\\)")
        while (true) { val m = rx.find(rest) ?: break; append(rest.substring(0, m.range.first)); val g = m.groupValues
            when {
                g[1].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(g[1]) }
                g[2].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = code, fontSize = 14.sp)) { append("\u2009" + g[2] + "\u2009") }
                g[3].isNotEmpty() -> {
                    withLink(LinkAnnotation.Url(g[4], TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline)))) { append(g[3]) }
                    val host = runCatching { java.net.URI(g[4]).host?.removePrefix("www.") }.getOrNull()
                    if (!host.isNullOrBlank() && !g[3].contains(host, ignoreCase = true)) withStyle(SpanStyle(color = mutedCol, fontSize = 12.sp)) { append(" · $host") }
                }
                g[5].isNotEmpty() -> withLink(LinkAnnotation.Url(g[5], TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline)))) { append(g[5].removePrefix("https://").removePrefix("http://").removePrefix("www.").let { if (it.length > 38) it.take(36) + "…" else it }) }
                g[6].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[6]) }
                g[8].isNotEmpty() -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(g[8]) }
                g[9].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic)) { append(texToUnicode(g[9])) }
                g[10].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic)) { append(texToUnicode(g[10])) }
                else -> withStyle(SpanStyle(fontSize = 11.sp, color = mutedCol, baselineShift = androidx.compose.ui.text.style.BaselineShift.Superscript, fontWeight = FontWeight.Medium)) { append(g[7]) }   // citation mark
            }
            rest = rest.substring(m.range.last + 1) }
        append(rest) } } }

@Composable private fun ReplyImage(url: String, alt: String) {
    var zoom by remember { mutableStateOf(false) }
    val subject = alt.substringBefore(" · ").trim()
    val credit = alt.substringAfter(" · ", "").trim()
    Column(Modifier.fillMaxWidth()) {
        AsyncImage(url, subject.ifBlank { null }, Modifier.fillMaxWidth().heightIn(max = 280.dp).clip(RoundedCornerShape(14.dp)).background(Field).border(1.dp, Line, RoundedCornerShape(14.dp)).clickable { zoom = true }, contentScale = ContentScale.Fit)
        if (credit.isNotBlank()) Text(Loc.pick("صورة · $credit · بيكسلز", "Photo · $credit · Pexels"), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp, start = 2.dp))
    }
    if (zoom) DeckViewer(listOf(url), 0) { zoom = false }
}

@Composable private fun MathBlock(m: String) {
    val tex = texToUnicode(m)
    val onDark = LocalOnDarkBubble.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).horizontalScroll(rememberScrollState())) {
            Text(tex, color = if (onDark) Color.White else Ink, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

private fun safePhoto(url: String): Boolean {
    val h = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return false
    return h == "images.pexels.com" || h.endsWith(".pexels.com") || h.endsWith(".googleusercontent.com") || h.endsWith(".ggpht.com") || h.endsWith(".qelva.site") || h.endsWith(".qelvaai.com") || h.endsWith(".firebasestorage.app")
}

/** One width per column (so rows line up): from the longest cell, clamped 96–200dp. */
private fun colW(rows: List<List<String>>, c: Int) = (rows.maxOf { it.getOrElse(c) { "" }.replace("**", "").length } * 6.5f + 24).coerceIn(84f, 140f).dp

@Composable private fun MdTable(rows: List<List<String>>) { val n = rows.maxOf { it.size }
    Box(Modifier.fillMaxWidth().tile(12.dp)) {
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            rows.forEachIndexed { r, row -> Row(Modifier.then(if (r == 0) Modifier.background(Raised) else Modifier)) {
                    for (c in 0 until n) Box(Modifier.width(colW(rows, c)).padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(inline(row.getOrElse(c) { "" }), fontSize = 14.sp, lineHeight = 20.sp, color = if (r == 0) Ink else Ink.copy(alpha = .88f), fontWeight = if (r == 0) FontWeight.SemiBold else FontWeight.Normal,
                            style = LocalTextStyle.current.copy(textDirection = TextDirection.Content)) } }
                if (r < rows.lastIndex) NajeDivider() } } } }

private val KW = Regex("\\b(fun|val|var|class|object|if|else|when|for|while|return|import|from|def|const|let|function|public|private|static|new|true|false|null|None|True|False|async|await|try|catch|except|in|is|interface|type|export|default|package|struct|enum|void|int|string|bool|select|where|insert|update|delete)\\b")

/** Quiet syntax colouring: two muted inks for keywords/strings, grey comments. No neon. */
@Composable private fun highlight(code: String): AnnotatedString { val kw = MaterialTheme.colorScheme.primary; val str = MaterialTheme.colorScheme.tertiary
    return buildAnnotatedString { append(code)
        KW.findAll(code).forEach { addStyle(SpanStyle(color = kw, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1) }
        Regex("\\b\\d+(\\.\\d+)?\\b").findAll(code).forEach { addStyle(SpanStyle(color = str), it.range.first, it.range.last + 1) }
        Regex("\"(\\\\.|[^\"\\\\])*\"|'(\\\\.|[^'\\\\\\n])*'").findAll(code).forEach { addStyle(SpanStyle(color = str), it.range.first, it.range.last + 1) }
        Regex("(//|#(?!include)|--)[^\\n]*|/\\*[\\s\\S]*?\\*/|<!--[\\s\\S]*?-->").findAll(code).forEach { addStyle(SpanStyle(color = Muted, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal), it.range.first, it.range.last + 1) } } }

@Composable fun CodeBlock(code: String, lang: String = "") {
    val clip = LocalClipboardManager.current; var copied by remember { mutableStateOf(false) }
    val wrapCtx = androidx.compose.ui.platform.LocalContext.current
    var wrap by remember(code, lang) { mutableStateOf(Prefs.codeWrap(wrapCtx)) }
    LaunchedEffect(copied) { if (copied) { delay(1600); copied = false } }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Raised)) {
            Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(lang.ifBlank { "code" }.lowercase(), color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                Text(tr(R.string.rc_lines, code.lines().size), color = Muted.copy(alpha = .7f), fontSize = 11.sp)
                val cctx = wrapCtx
                IconButton({ wrap = !wrap }) { Icon(Icons.Outlined.WrapText, tr(R.string.cp_code_wrap), tint = if (wrap) Ink else Muted, modifier = Modifier.size(18.dp)) }
                IconButton({ shareCode(cctx, code, lang) }) { Icon(Icons.Outlined.IosShare, Loc.pick("شارك كملف", "Share as file"), tint = Muted, modifier = Modifier.size(18.dp)) }
                IconButton({ clip.setText(AnnotatedString(code)); copied = true; android.widget.Toast.makeText(cctx, Loc.pick("انسخ · ${code.lines().size} سطر", "Copied · ${code.lines().size} lines"), android.widget.Toast.LENGTH_SHORT).show() }) { Icon(if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy, tr(R.string.s_eb32f766), tint = Muted, modifier = Modifier.size(18.dp)) } }
            NajeDivider()
            val scroll = rememberScrollState()
            val edge = Raised
            Box(Modifier.fillMaxWidth().drawWithContent {
                drawContent()
                val w = 28.dp.toPx()
                if (scroll.canScrollBackward) drawRect(Brush.horizontalGradient(listOf(edge, edge.copy(alpha = 0f)), endX = w), size = androidx.compose.ui.geometry.Size(w, size.height))
                if (scroll.canScrollForward) drawRect(Brush.horizontalGradient(listOf(edge.copy(alpha = 0f), edge), startX = size.width - w, endX = size.width), topLeft = androidx.compose.ui.geometry.Offset(size.width - w, 0f), size = androidx.compose.ui.geometry.Size(w, size.height))
            }) {
                SelectionContainer {
                    val textMod = if (wrap) Modifier.padding(14.dp) else Modifier.horizontalScroll(scroll).padding(14.dp)
                    Text(highlight(code), textMod, fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp, color = Ink, softWrap = wrap)
                }
            }
        }
    }
}


private val EXT = mapOf("kotlin" to "kt", "kt" to "kt", "python" to "py", "py" to "py", "javascript" to "js", "js" to "js", "typescript" to "ts", "ts" to "ts", "tsx" to "tsx", "html" to "html", "css" to "css", "json" to "json", "java" to "java", "swift" to "swift", "bash" to "sh", "sh" to "sh", "sql" to "sql", "go" to "go", "rust" to "rs", "cpp" to "cpp", "c" to "c", "yaml" to "yaml", "xml" to "xml", "markdown" to "md", "md" to "md")
/** Share a code block as a real file (cache/shared/snippet.<ext>) through the system share sheet. */
fun shareCode(ctx: android.content.Context, code: String, lang: String) = runCatching {
    val dir = java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }; val f = java.io.File(dir, "naje-snippet." + (EXT[lang.lowercase()] ?: "txt")); f.writeText(code)
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), null)) }
