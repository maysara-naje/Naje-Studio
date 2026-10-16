package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val looksLikeCode = Regex("^(\\s{2,}|import |from |def |class |const |let |function |public |val |fun |<\\w|#include|\\$ )")

/** Lightweight markdown: fenced/indented code (LTR, mono, copy), headings, bullets, **bold**, `inline`. Direction follows content. */
@Composable
fun RichText(text: String) {
    val blocks = mutableListOf<Pair<Boolean, String>>()
    var inFence = false; val buf = StringBuilder()
    fun flush(code: Boolean) { if (buf.isNotBlank()) blocks.add(code to buf.toString().trimEnd('\n')); buf.clear() }
    val lines = text.lines()
    var i = 0
    while (i < lines.size) { val l = lines[i]
        if (l.trimStart().startsWith("```")) { flush(inFence); inFence = !inFence }
        else if (!inFence && looksLikeCode.containsMatchIn(l) && (i + 1 < lines.size && looksLikeCode.containsMatchIn(lines[i + 1]) || buf.isEmpty() && blocks.lastOrNull()?.first == true)) {
            flush(false); val c = StringBuilder(); while (i < lines.size && lines[i].isNotBlank() && !lines[i].trimStart().startsWith("```")) { c.append(lines[i]).append('\n'); i++ }
            blocks.add(true to c.toString().trimEnd()); continue }
        else buf.append(l).append('\n')
        i++ }
    flush(inFence)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { blocks.forEach { (code, b) -> if (code) CodeBlock(b) else Prose(b) } }
}

@Composable private fun Prose(b: String) = SelectionContainer { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    b.lines().forEach { raw -> val l = raw.trimEnd()
        when {
            l.isBlank() -> Spacer(Modifier.height(4.dp))
            l.startsWith("#") -> Text(inline(l.trimStart('#', ' ')), style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content), color = Ink)
            Regex("^\\s*([-*•]|\\d+[.)])\\s+").containsMatchIn(l) -> Row { val m = Regex("^\\s*([-*•]|\\d+[.)])\\s+").find(l)!!
                Text(if (m.groupValues[1].first().isDigit()) m.groupValues[1] else "•", color = Muted, modifier = Modifier.width(22.dp), style = MaterialTheme.typography.bodyLarge)
                Text(inline(l.substring(m.range.last + 1)), color = Ink, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content)) }
            else -> Text(inline(l), color = Ink, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content))
        } } } }

@Composable private fun inline(s: String): AnnotatedString { val code = Raised
    return buildAnnotatedString { var rest = s
        val rx = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`")
        while (true) { val m = rx.find(rest) ?: break; append(rest.substring(0, m.range.first))
            if (m.groupValues[1].isNotEmpty()) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(m.groupValues[1]) }
            else withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = code, fontSize = 14.sp)) { append(m.groupValues[2]) }
            rest = rest.substring(m.range.last + 1) }
        append(rest) } }

@Composable fun CodeBlock(code: String) {
    val clip = LocalClipboardManager.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Raised)) {
            Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("code", color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                IconButton({ clip.setText(AnnotatedString(code)) }) { Icon(Icons.Outlined.ContentCopy, tr(R.string.s_eb32f766), tint = Muted, modifier = Modifier.size(18.dp)) } }
            SelectionContainer { Text(code, Modifier.horizontalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, bottom = 14.dp), fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp, color = Ink, softWrap = false) }
        }
    }
}
