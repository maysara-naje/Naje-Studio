package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared list/state views: one empty state, one error-with-retry, one skeleton, so screens match. */
@Composable fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Field), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(24.dp), tint = Muted)
        }
        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.Center,
            lineHeight = 27.sp, modifier = Modifier.padding(top = 14.dp))
        if (!body.isNullOrBlank()) Text(body, color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center,
            lineHeight = 21.sp, modifier = Modifier.padding(top = 8.dp))
        if (actionLabel != null && onAction != null) Button(
            onAction,
            Modifier.padding(top = 16.dp).heightIn(min = 44.dp),
            shape = RoundedCornerShape(22.dp),
        ) { Text(actionLabel) }
    }
}

/** Inline error with a retry button; never shows a raw error code. */
@Composable fun ErrorRetry(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp).clip(RoundedCornerShape(14.dp)).background(Raised).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, Modifier.weight(1f), color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
        OutlinedButton(onRetry, Modifier.padding(start = 10.dp).heightIn(min = 38.dp), shape = RoundedCornerShape(19.dp)) {
            Icon(Icons.Outlined.Refresh, null, Modifier.size(14.dp))
            Text(if (Lang.en) "Retry" else "إعادة المحاولة", Modifier.padding(start = 6.dp), fontSize = 12.sp)
        }
    }
}

/** Shimmering rows in the same shape as the chats list skeleton. */
@Composable fun SkeletonList(rows: Int = 6, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        repeat(rows.coerceAtLeast(1)) { SkeletonRow() }
    }
}

/** Small heading used above a secondary section (e.g. «في المحتوى» / «المؤرشفة»). */
@Composable fun StateSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(top = 20.dp, bottom = 2.dp, start = 10.dp),
        color = Muted.copy(alpha = .7f), fontSize = 11.sp, letterSpacing = .6.sp,
    )
}

/** Keeps the empty state's vertical rhythm on screens that need a fixed-height placeholder. */
@Composable fun StateSpacer(height: Int, modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(height.dp))
