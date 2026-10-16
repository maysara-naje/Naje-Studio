package com.qelva.naje

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Naje "chats" glyph: two stacked conversation bubbles on the 24-grid, 1.75 stroke, round joins — same weight as Material Outlined. */
val NajeChatsIcon: ImageVector by lazy {
    ImageVector.Builder("NajeChats", 24.dp, 24.dp, 24f, 24f).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, fill = null) {
            // front bubble
            moveTo(6.5f, 8.5f); horizontalLineTo(15.5f); arcTo(2.5f, 2.5f, 0f, false, true, 18f, 11f); verticalLineTo(15.5f); arcTo(2.5f, 2.5f, 0f, false, true, 15.5f, 18f)
            horizontalLineTo(9.5f); lineTo(6f, 20.5f); verticalLineTo(18f); arcTo(2.5f, 2.5f, 0f, false, true, 4f, 15.5f); verticalLineTo(11f); arcTo(2.5f, 2.5f, 0f, false, true, 6.5f, 8.5f); close()
            // back bubble (peeks out top-right)
            moveTo(8f, 5.5f); verticalLineTo(5.5f); arcTo(2f, 2f, 0f, false, true, 10f, 3.5f); horizontalLineTo(18f); arcTo(2.5f, 2.5f, 0f, false, true, 20.5f, 6f); verticalLineTo(10.5f); arcTo(2f, 2f, 0f, false, true, 20.5f, 11.5f)
            // lines
            moveTo(7.5f, 12.25f); horizontalLineTo(14.5f); moveTo(7.5f, 15f); horizontalLineTo(12f)
        }
    }.build()
}

private data class ChatItem(val id: String, val title: String, val at: Long, val type: String)

/** Chats panel: new chat on top, search, type filter (defaults to the current chat type), grouped by date, swipe a row to act on it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable fun ChatsSheet(preview: Boolean, currentType: String, onNew: () -> Unit, onOpen: (String, String) -> Unit, dismiss: () -> Unit) {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf<List<ChatItem>?>(if (preview) { val n = System.currentTimeMillis(); listOf(ChatItem("s1", tr(R.string.s_288b042f), n - 3_600_000, "text"), ChatItem("s4", "شعار مقهى بلون ترابي", n - 5_000_000, "image"),
        ChatItem("s2", tr(R.string.s_770f88f0), n - 86_400_000, "text"), ChatItem("s5", "إعلان عطر 9:16", n - 2 * 86_400_000, "video"), ChatItem("s3", tr(R.string.s_9a311734), n - 9 * 86_400_000, "document")) } else null) }
    var pinned by remember { mutableStateOf(if (preview) setOf("s1") else emptySet<String>()) }; var refresh by remember { mutableIntStateOf(0) }
    var q by remember { mutableStateOf("") }; var filter by remember { mutableStateOf<String?>(if (currentType == "text" || currentType == "general") null else currentType) }
    var menu by remember { mutableStateOf<ChatItem?>(null) }
    LaunchedEffect(refresh) { if (preview) return@LaunchedEffect
        val local = Local.chats(ctx).filter { it.first.startsWith("android-") }.map { ChatItem(it.first, it.second, it.third, "text") }
        runCatching { Backend.remoteChats() }.onSuccess { r -> pinned = r.filter { it.optBoolean("isPinned") }.map { it.getString("_id") }.toSet()
            list = (r.map { ChatItem(it.getString("_id"), it.optString("title").ifBlank { tr(R.string.s_b9dae952) }, it.optLong("updatedAt", it.optLong("createdAt")), it.optString("type", "text")) } + local).sortedByDescending { it.at } }
            .onFailure { list = local } }
    menu?.let { m -> ChatActions(m.id, m.title, m.id in pinned, preview, { menu = null }) { refresh++ } }
    ModalBottomSheet(dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background, dragHandle = { BottomSheetDefaults.DragHandle(color = Line) }) {
        Column(Modifier.fillMaxHeight(.92f).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (Lang.en) "Chats" else "المحادثات", Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
                Button({ onNew(); dismiss() }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background), contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr(R.string.s_592932e2), fontSize = 13.sp) } }
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(top = 12.dp), placeholder = { Text(if (Lang.en) "Search chats" else "ابحث في المحادثات", fontSize = 14.sp) }, leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(18.dp)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
            Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf<Pair<String?, String>>(null to (if (Lang.en) "All" else "الكل")) + CHAT_TYPES.map { it.id to it.label }).forEach { (id, l) -> OptChip(filter == id, l) { filter = id } } }
            val shown = list?.filter { (filter == null || it.type == filter) && (q.isBlank() || it.title.contains(q, true)) }
            when {
                shown == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { NajeThinking() }
                shown.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text(tr(R.string.s_71d8c626), color = Muted) }
                else -> { val day = 86_400_000L; val now = System.currentTimeMillis(); val today0 = now - (now % day)
                    fun grp(c: ChatItem) = when { c.id in pinned -> if (Lang.en) "Pinned" else "مثبّتة"; c.at >= today0 -> if (Lang.en) "Today" else "اليوم"; c.at >= today0 - day -> if (Lang.en) "Yesterday" else "أمس"; c.at >= today0 - 7 * day -> if (Lang.en) "Last 7 days" else "آخر 7 أيام"; else -> if (Lang.en) "Older" else "أقدم" }
                    val groups = shown.groupBy(::grp)
                    LazyColumn(Modifier.weight(1f).padding(top = 6.dp)) {
                        groups.forEach { (g, items) ->
                            item(key = "h_$g") { Text(g, Modifier.padding(top = 14.dp, bottom = 4.dp, start = 4.dp), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                            items(items, key = { it.id }) { c -> SwipeRow(c, c.id in pinned, onAct = { if (!c.id.startsWith("android-")) menu = c }) { if (!preview) { onOpen(c.id, c.type); dismiss() } } } } } } }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun SwipeRow(c: ChatItem, pinned: Boolean, onAct: () -> Unit, onOpen: () -> Unit) {
    val st = rememberSwipeToDismissBoxState(confirmValueChange = { if (it != SwipeToDismissBoxValue.Settled) onAct(); false })
    SwipeToDismissBox(st, backgroundContent = {
        Row(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(Raised).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (st.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Arrangement.Start else Arrangement.End) {
            Icon(Icons.Outlined.PushPin, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(14.dp)); Icon(Icons.Outlined.DriveFileRenameOutline, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(14.dp)); Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) } }) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.background).clickable(onClick = onOpen).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).border(0.75.dp, Line, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(typeIcon(c.type), null, Modifier.size(17.dp), tint = Ink) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(c.title, color = Ink, fontSize = 15.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis); if (c.at > 0) Text(fmtTime(c.at), color = Muted, fontSize = 12.sp) }
            if (pinned) Icon(Icons.Outlined.PushPin, null, Modifier.size(14.dp), tint = Muted)
            IconButton(onAct) { Icon(Icons.Outlined.MoreHoriz, null, Modifier.size(18.dp), tint = Muted) } } }
}
