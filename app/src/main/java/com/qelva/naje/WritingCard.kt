package com.qelva.naje

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

data class WritingBlockData(val title: String?, val subtitle: String?, val body: String)

private fun looseJson(raw: String): JSONObject? = runCatching { JSONObject(raw) }.getOrNull()

/**
 * Parses a writing fence: JSON with title/body, or markdown with an optional `# title` / `## subtitle`.
 * The intro and outro around the fence stay in the normal reply.
 */
fun parseWritingBlock(raw: String): WritingBlockData? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    if (trimmed.startsWith("{")) {
        val j = looseJson(trimmed) ?: return null
        val title = j.optString("title").takeIf { it.isNotBlank() }
        val subtitle = j.optString("subtitle").takeIf { it.isNotBlank() }
        val body = j.optString("body").ifBlank { j.optString("content") }.ifBlank { j.optString("text") }.trim()
        if (body.isBlank()) return null
        return WritingBlockData(title, subtitle, body)
    }
    val lines = trimmed.lines()
    var title: String? = null
    var subtitle: String? = null
    var start = 0
    if (lines.firstOrNull()?.startsWith("# ") == true) {
        title = lines[0].removePrefix("# ").trim().takeIf { it.isNotBlank() }
        start = 1
        if (lines.getOrNull(1)?.startsWith("## ") == true) {
            subtitle = lines[1].removePrefix("## ").trim().takeIf { it.isNotBlank() }
            start = 2
        }
    }
    val body = lines.drop(start).joinToString("\n").trim()
    if (body.isBlank()) return null
    return WritingBlockData(title, subtitle, body)
}

/** Rounded «الكتابة» card inside a reply: copy/share only the card, long-press selects, long bodies fold. */
@Composable
fun NajeWritingReplyCard(data: WritingBlockData, label: String = tr(R.string.cp_writing)) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    var expanded by remember(data.body) { mutableStateOf(false) }
    val long = data.body.lines().size > 14 || data.body.length > 900
    val shape = RoundedCornerShape(18.dp)
    val paper = if (IsDark) androidx.compose.ui.graphics.Color(0xFF16181F) else androidx.compose.ui.graphics.Color(0xFFFFFFFF)
    val line = if (IsDark) androidx.compose.ui.graphics.Color(0x24FFFFFF) else androidx.compose.ui.graphics.Color(0xFFE4E4E7)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(shape)
            .background(paper)
            .border(1.dp, line, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Article, null, tint = Muted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).clickable {
                    clip.setText(AnnotatedString(data.body))
                    android.widget.Toast.makeText(ctx, tr(R.string.cp_copied), android.widget.Toast.LENGTH_SHORT).show()
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.ContentCopy, tr(R.string.cp_copy), tint = Muted, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(2.dp))
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).clickable {
                    runCatching {
                        ctx.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, data.body),
                                tr(R.string.cp_share),
                            )
                        )
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.IosShare, tr(R.string.cp_share), tint = Muted, modifier = Modifier.size(17.dp))
            }
        }
        data.title?.let {
            Text(
                it,
                color = Ink,
                fontSize = 17.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        data.subtitle?.let {
            Text(it, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        SelectionContainer {
            Text(
                najeInlineAnnotated(data.body),
                color = Ink,
                fontSize = 15.sp,
                lineHeight = 27.sp,
                maxLines = if (long && !expanded) 12 else Int.MAX_VALUE,
                overflow = if (long && !expanded) TextOverflow.Ellipsis else TextOverflow.Clip,
            )
        }
        if (long) {
            Text(
                if (expanded) tr(R.string.cp_show_less) else tr(R.string.cp_show_all),
                color = Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { expanded = !expanded }.padding(vertical = 4.dp),
            )
        }
    }
}
