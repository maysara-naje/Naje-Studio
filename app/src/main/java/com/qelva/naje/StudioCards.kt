package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Status line under a Brand or Build compact card.
 * Arabic counts follow the app's counted-noun rule: 1, dual, 3–10 plural, 11+ singular accusative.
 * English: "Ready · 1 version" / "Published · 3 versions".
 */
fun studioCardStatusLine(
    published: Boolean,
    versions: Int,
    english: Boolean,
    working: Boolean = false,
    failed: Boolean = false,
): String {
    val state = when {
        failed && english -> "Stopped"
        failed -> "ما اكتمل"
        working && english -> "In progress"
        working -> "قيد العمل"
        published && english -> "Published"
        published -> "منشور"
        english -> "Ready"
        else -> "جاهز"
    }
    val count = versionCountPhrase(versions, english)
    return if (count.isEmpty()) state else "$state · $count"
}

/** Version-count clause only. Empty when there is no saved version yet. */
fun versionCountPhrase(versions: Int, english: Boolean): String {
    val n = versions.coerceAtLeast(0)
    if (n == 0) return ""
    if (english) return if (n == 1) "1 version" else "$n versions"
    return when (n) {
        1 -> "1 إصدار"
        2 -> "إصداران"
        in 3..10 -> "$n إصدارات"
        else -> "$n إصداراً"
    }
}

/**
 * Brand job status + version count.
 * [versionsArrayLength] wins when the payload sends a versions array; otherwise the numeric fields.
 */
fun brandJobStatusLine(
    status: String?,
    versionsArrayLength: Int,
    versionsNumber: Int,
    versionNumber: Int,
    english: Boolean,
): String {
    val n = when {
        versionsArrayLength > 0 -> versionsArrayLength
        versionsNumber > 0 -> versionsNumber
        versionNumber > 0 -> versionNumber
        else -> 0
    }
    val st = status?.trim()?.lowercase().orEmpty()
    val failed = st in setOf("failed", "error", "cancelled", "canceled")
    val working = st in setOf("running", "queued", "starting", "processing", "pending")
    val published = st == "published" || st == "live"
    return studioCardStatusLine(published, n, english, working = working, failed = failed)
}

/** Build project: published object wins the label; version is current_version, else the versions array length. */
fun buildProjectStatusLine(
    published: Boolean,
    currentVersion: Int,
    versionsArrayLength: Int,
    english: Boolean,
): String {
    val n = when {
        currentVersion > 0 -> currentVersion
        versionsArrayLength > 0 -> versionsArrayLength
        else -> 0
    }
    return studioCardStatusLine(published, n, english)
}

/** Suggestion chips join the row only while it has fewer than 3 cards. */
fun foldStarterPrompts(primaryCount: Int, starters: List<String>): List<String> =
    if (primaryCount >= 3) emptyList() else starters

/**
 * Chat that already owns this Build project.
 * Explicit id on the project wins; otherwise the newest `pid:<chatKey>` entry in build prefs.
 */
fun resolveBuildChatKey(explicitChatId: String?, entries: Map<String, Any?>, projectId: String): String? {
    val explicit = explicitChatId?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    if (explicit != null) return explicit
    if (projectId.isBlank()) return null
    val keys = entries.mapNotNull { (k, v) ->
        if (!k.startsWith("pid:")) return@mapNotNull null
        if (v?.toString() != projectId) return@mapNotNull null
        k.removePrefix("pid:").takeIf { it.isNotEmpty() }
    }
    if (keys.isEmpty()) return null
    return keys.maxWithOrNull(compareBy<String> { key ->
        when (val at = entries["at:$key"]) {
            is Long -> at
            is Int -> at.toLong()
            is Number -> at.toLong()
            is String -> at.toLongOrNull() ?: 0L
            else -> 0L
        }
    }.thenBy { it })
}

/** One compact card in the row pinned above the Brand or Build composer. */
data class CompactStudioCard(
    val key: String,
    val title: String,
    val status: String,
    val imageUrl: String? = null,
    val emoji: String? = null,
    val icon: ImageVector? = null,
    val onClick: () -> Unit,
)

/** One horizontal snap row. Layout direction places the first card at the start edge (right in Arabic). */
@Composable
fun CompactStudioCardRow(cards: List<CompactStudioCard>) {
    if (cards.isEmpty()) return
    val state = rememberLazyListState()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val align = if (rtl) TextAlign.Right else TextAlign.Left
    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
    ) {
        items(cards, key = { it.key }) { c ->
            Row(
                Modifier
                    .width(204.dp)
                    .height(68.dp)
                    .najeEmptyCard(14.dp)
                    .clickable(onClick = c.onClick)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(W.zinc100),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        !c.imageUrl.isNullOrBlank() -> DesignImage(c.imageUrl, Modifier.fillMaxSize())
                        !c.emoji.isNullOrBlank() -> Text(c.emoji, fontSize = 18.sp)
                        c.icon != null -> Icon(c.icon, null, Modifier.size(18.dp), tint = W.ink)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        c.title,
                        Modifier.fillMaxWidth(),
                        color = W.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = align,
                    )
                    Text(
                        c.status,
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        color = W.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = align,
                    )
                }
            }
        }
    }
}
