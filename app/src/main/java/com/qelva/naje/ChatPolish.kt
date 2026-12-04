package com.qelva.naje

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** First unread assistant message while the reader is scrolled away. -1 means no divider. */
fun nextUnreadAnchor(scrolledAway: Boolean, previousCount: Int, newCount: Int, currentAnchor: Int): Int {
    if (!scrolledAway) return -1
    // No growth since the last render means nothing is unread anymore: a sticky anchor must clear.
    if (newCount <= previousCount) return -1
    if (currentAnchor >= 0) return currentAnchor
    return if (previousCount > 0) previousCount else -1
}

/** Thin «جديد» divider above the first message that arrived while the reader was away. */
@Composable
fun UnreadDivider(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Spacer(Modifier.weight(1f).height(1.dp).background(Line))
        Row(
            Modifier.clip(CircleShape).background(Raised).padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(5.dp).height(5.dp).clip(CircleShape).background(androidx.compose.material3.MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(6.dp))
            Text(
                tr(R.string.cp_new),
                color = Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.weight(1f).height(1.dp).background(Line))
    }
}

/** Compact pill used by the follow-up rows. Keeps the same quiet glass style as the composer chips. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PolishChip(
    label: String,
    modifier: Modifier = Modifier,
    emphasised: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val bg = if (emphasised) Ink else Raised
    val fg = if (emphasised) Paper else Ink
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
    androidx.compose.foundation.layout.Box(
        modifier
            .clip(shape)
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .then(
                if (onLongClick != null) Modifier.polishCombinedClick(onClick, onLongClick)
                else Modifier.polishClick(onClick)
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private fun Modifier.polishCombinedClick(onClick: () -> Unit, onLongClick: () -> Unit): Modifier =
    this.combinedClickable(onClick = onClick, onLongClick = onLongClick)

private fun Modifier.polishClick(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
