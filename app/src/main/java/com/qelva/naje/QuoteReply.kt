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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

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
}

/**
 * Extracts the quoted span from a read-only field: the selected range, or the whole [text]
 * when the selection is collapsed, empty, or out of bounds. Pure so it is unit tested.
 */
fun resolveQuoteText(text: String, start: Int, end: Int): String {
    val s = start.coerceIn(0, text.length)
    val e = end.coerceIn(0, text.length)
    if (e <= s) return text
    return text.substring(s, e).trim().ifBlank { text }
}

/**
 * Positions the quote toolbar above its anchor, horizontally centered and clamped inside the
 * window. Centering is direction-agnostic, so the bar lands correctly in both RTL and LTR.
 */
private class QuoteToolbarPositionProvider(private val marginPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = (anchorBounds.top - popupContentSize.height - marginPx).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

/** Selection with a small toolbar that adds «اقتبس» to copy / select-all. */
@Composable
fun QuoteSelectionArea(
    text: String,
    modifier: Modifier = Modifier,
    onQuote: (String) -> Unit,
) {
    val density = LocalDensity.current
    val holder = remember(text) { QuoteToolbarState() }
    // Rebuilt with the holder, so a text change can never leave the toolbar writing to a stale one.
    val toolbar = remember(holder) {
        object : TextToolbar {
            override val status: TextToolbarStatus
                get() = if (holder.rect != null) TextToolbarStatus.Shown else TextToolbarStatus.Hidden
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

    val latestOnQuote by rememberUpdatedState(onQuote)
    // Read-only field: the selection is readable directly from TextFieldValue, so quoting
    // never touches the clipboard (no wiped user content, no stale-content misquote).
    var field by remember(text) { mutableStateOf(TextFieldValue(text)) }
    fun quoteCurrent() {
        val sel = field.selection
        latestOnQuote(resolveQuoteText(text, sel.start, sel.end))
        toolbar.hide()
    }
    val positionProvider = remember(density) {
        QuoteToolbarPositionProvider(with(density) { 8.dp.roundToPx() })
    }

    CompositionLocalProvider(LocalTextToolbar provides toolbar) {
        Box(modifier.heightIn(max = 420.dp)) {
            BasicTextField(
                value = field,
                onValueChange = { field = it.copy(text = text) },
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(2.dp),
                readOnly = true,
                textStyle = TextStyle(color = Ink, fontSize = 15.sp, lineHeight = 26.sp),
                cursorBrush = SolidColor(Ink),
            )
            holder.rect?.let {
                Popup(
                    popupPositionProvider = positionProvider,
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
                            quoteCurrent()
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
