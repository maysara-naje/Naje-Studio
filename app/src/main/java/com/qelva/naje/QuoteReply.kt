package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Pending selection quote. The chat screen turns it into the normal reply chip above the composer. */
object QuoteBus {
    var pending by mutableStateOf<String?>(null)
        private set

    fun request(text: String) {
        val clean = text.trim()
        pending = clean.takeIf { it.isNotBlank() }
    }

    fun take(): String? {
        val value = pending
        pending = null
        return value
    }
}

/** `> line` prefix builder used when a quoted reply is sent. Pure so it is unit tested. */
fun quotePrefix(text: String): String {
    val clean = text.trim().replace("\r\n", "\n")
    if (clean.isEmpty()) return ""
    val quoted = clean.lines().joinToString("\n") { line -> val t = line.trim(); if (t.isEmpty()) ">" else "> $t" }
    return quoted.trimEnd() + "\n\n"
}

/** Composer prompt with the quote prepended once. */
fun buildQuotedPrompt(quote: String?, prompt: String): String {
    val body = prompt.trim()
    val prefix = quote?.let { quotePrefix(it) }.orEmpty()
    return if (prefix.isEmpty()) body else prefix + body
}

/** Removes the leading `> …` block, for the edit-queued path. */
fun stripQuotePrefix(text: String): String {
    val lines = text.lines()
    var i = 0
    while (i < lines.size && lines[i].startsWith(">")) i++
    return lines.drop(i).joinToString("\n").trimStart()
}

private class QuoteToolbarState {
    var rect by mutableStateOf<Rect?>(null)
    var onCopy by mutableStateOf<(() -> Unit)?>(null)
    var onSelectAll by mutableStateOf<(() -> Unit)?>(null)
    var onQuote by mutableStateOf<(() -> Unit)?>(null)
}

/** Selection with a small toolbar that adds «اقتبس» to copy / select-all. */
@Composable
fun QuoteSelectionArea(
    text: String,
    modifier: Modifier = Modifier,
    onQuote: (String) -> Unit,
) {
    val clip = LocalClipboardManager.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val holder = remember(text) { QuoteToolbarState() }
    val toolbar = remember {
        object : TextToolbar {
            override val status: TextToolbarStatus get() = TextToolbarStatus.Shown
            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?,
            ) {
                holder.rect = rect
                holder.onCopy = onCopyRequested
                holder.onSelectAll = onSelectAllRequested
            }

            override fun hide() {
                holder.rect = null
            }
        }
    }

    // Selection text is not exposed by the public selection API; the toolbar copies the selection
    // and reads it back from the clipboard, which is the same content the copy action writes.
    holder.onQuote = {
        val copy = holder.onCopy
        if (copy == null) {
            onQuote(text)
            toolbar.hide()
        } else {
            copy()
            scope.launch {
                delay(40)
                val picked = runCatching { clip.getText()?.text?.trim().orEmpty() }.getOrDefault("")
                onQuote(picked.ifBlank { text })
                toolbar.hide()
            }
        }
    }

    CompositionLocalProvider(LocalTextToolbar provides toolbar) {
        Box(modifier.heightIn(max = 420.dp)) {
            SelectionContainer {
                Text(
                    text,
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(2.dp),
                    color = Ink,
                    fontSize = 15.sp,
                    lineHeight = 26.sp,
                )
            }
            holder.rect?.let { rect ->
                val above = with(density) { 48.dp.roundToPx() }
                Popup(
                    offset = IntOffset(
                        rect.left.roundToInt().coerceAtLeast(0),
                        (rect.top.roundToInt() - above).coerceAtLeast(0),
                    ),
                    onDismissRequest = { toolbar.hide() },
                    properties = PopupProperties(focusable = false),
                ) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Raised)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ToolbarAction(tr(R.string.cp_copy)) {
                            holder.onCopy?.invoke()
                            toolbar.hide()
                        }
                        ToolbarAction(tr(R.string.cp_quote)) {
                            holder.onQuote?.invoke()
                        }
                        holder.onSelectAll?.let {
                            ToolbarAction(if (Lang.en) "Select all" else "تحديد الكل") {
                                it()
                                toolbar.hide()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarAction(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .widthIn(min = 44.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Opened from the message ⋯ sheet; text selection lives here so the bubble long-press stays the reaction bar. */
@Composable
fun QuoteSelectDialog(text: String, onDismiss: () -> Unit, onQuote: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ onQuote(text) }) { Text(tr(R.string.cp_quote)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr(R.string.cp_cancel)) } },
        title = { Text(tr(R.string.cp_quote_prefix), fontWeight = FontWeight.SemiBold) },
        text = {
            QuoteSelectionArea(
                text = text,
                modifier = Modifier.fillMaxWidth(),
                onQuote = { onQuote(it); onDismiss() },
            )
        },
    )
}
