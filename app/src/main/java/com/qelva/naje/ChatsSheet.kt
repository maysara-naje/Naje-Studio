package com.qelva.naje

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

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

internal data class ChatItem(val id: String, val title: String, val at: Long, val type: String, val archived: Boolean = false)

/** Server row id for the chats list: only a non-blank string id is usable; anything else means a malformed row that must be skipped, never a crash. */
internal fun remoteRowId(row: JSONObject): String? =
    (row.opt("_id") as? String)?.trim()?.takeIf { it.isNotEmpty() }

/** Merge cached/remote chats with on-device rows: brand rows win over a same-id base row, hidden rows drop out, newest first. Pure so the order survives identical refresh payloads. */
internal fun mergeChatLists(base: List<ChatItem>, local: List<ChatItem>, brand: List<ChatItem>, isHidden: (String) -> Boolean): List<ChatItem> {
    val brandIds = brand.map { it.id }.toSet()
    return (base.filterNot { it.id in brandIds || isHidden(it.id) } + local + brand)
        .distinctBy { it.id }
        .sortedByDescending { it.at }
}

private const val ARCHIVED_FILTER = "__archived__"

/** Chats panel: new chat on top, search, type filter (defaults to the current chat type), grouped by date, swipe a row to act on it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable fun ChatsSheet(preview: Boolean, currentType: String, onNew: () -> Unit, onOpen: (String, String) -> Unit, onSettings: () -> Unit = {}, onDeleted: (String) -> Unit = {}, dismiss: () -> Unit) {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf<List<ChatItem>?>(if (preview) { val n = System.currentTimeMillis(); listOf(ChatItem("s1", tr(R.string.s_288b042f), n - 3_600_000, "text"), ChatItem("s4", "شعار مقهى بلون ترابي", n - 5_000_000, "image"),
        ChatItem("s2", tr(R.string.s_770f88f0), n - 86_400_000, "text"), ChatItem("s5", "إعلان عطر 9:16", n - 2 * 86_400_000, "video"), ChatItem("s3", tr(R.string.s_9a311734), n - 9 * 86_400_000, "document")) } else null) }
    var pinned by remember { mutableStateOf(if (preview) setOf("s1") else emptySet<String>()) }; var refresh by remember { mutableIntStateOf(0) }
    var archivedIds by remember { mutableStateOf(if (preview) emptySet<String>() else ChatArchive.localIds(ctx)) }
    var q by remember { mutableStateOf("") }; var filter by remember { mutableStateOf<String?>(if (currentType == "text" || currentType == "general") null else currentType) }
    var menu by remember { mutableStateOf<ChatItem?>(null) }
    // Pull-to-refresh state lives here (not keyed on `list`): only the load below may clear it.
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(refresh, PendingChatDelete.tick) {
        if (preview) { refreshing = false; return@LaunchedEffect }
        try {
            val local = Local.chats(ctx).filter { it.first.startsWith("android-") && !PendingChatDelete.isHidden(it.first) }.map { ChatItem(it.first, it.second, it.third, "text", ChatArchive.isLocalArchived(ctx, it.first)) }
            val brand = BrandStore.list(ctx).filterNot { PendingChatDelete.isHidden(it.id) }.map { ChatItem(it.id, it.title, it.at, "brand", ChatArchive.isLocalArchived(ctx, it.id)) }
            fun merge(base: List<ChatItem>): List<ChatItem> = mergeChatLists(base, local, brand, PendingChatDelete::isHidden)
            fun fromCache(): List<ChatItem> {
                val cached = ChatCache.index(ctx).filterNot { PendingChatDelete.isHidden(it.id) }
                pinned = cached.filter { it.pin }.map { it.id }.toSet()
                val archivedNow = ChatArchive.localIds(ctx); archivedIds = archivedNow
                return merge(cached.map { ChatItem(it.id, it.title.ifBlank { tr(R.string.s_b9dae952) }, it.at, it.type, it.archived || it.id in archivedNow) })
            }
            if (list == null) { val seeded = fromCache(); if (seeded.isNotEmpty()) list = seeded }
            runCatching { Backend.remoteChats() }.onSuccess { r ->
                // Malformed rows (missing/non-string _id) or hidden ids are dropped; the getString calls below are then safe.
                val filtered = r.filter { row -> remoteRowId(row)?.let { !PendingChatDelete.isHidden(it) } == true }
                ChatCache.putIndex(ctx, filtered)
                ChatArchive.mirrorRemote(ctx, filtered)
                pinned = filtered.filter { it.optBoolean("isPinned") }.map { it.getString("_id") }.toSet()
                archivedIds = filtered.filter { it.optBoolean("isArchived") }.map { it.getString("_id") }.toSet() + ChatArchive.localIds(ctx)
                list = merge(filtered.map { ChatItem(it.getString("_id"), it.optString("title").ifBlank { tr(R.string.s_b9dae952) }, it.optLong("updatedAt", it.optLong("createdAt")), it.optString("type", "text"), it.optBoolean("isArchived") || ChatArchive.isLocalArchived(ctx, it.getString("_id"))) })
            }.onFailure { e ->
                if (e is CancellationException) throw e
                if (list == null) list = fromCache().ifEmpty { merge(emptyList()) }
            }
        } finally {
            // A superseded (cancelled) load must not clear the spinner of the load that replaced it.
            if (isActive) refreshing = false
        }
    }
    menu?.let { m ->
        ChatOptionsMenuSheet(
            chatId = m.id,
            chatTitle = m.title,
            chatType = m.type,
            isPinned = m.id in pinned,
            hasMessages = true,
            preview = preview,
            onNewPrimary = { menu = null; onNew(); dismiss() },
            onNewSameType = { menu = null; onNew(); dismiss() },
            onDeleted = {
                list = list?.filterNot { it.id == m.id }
                onDeleted(m.id)
            },
            onChanged = { refresh++ },
            extraRows = { close ->
                ChatArchiveActionRow(m.id, m.title, preview, onChanged = { refresh++ }, close = close, remoteValue = m.archived)
                ChatExportActionRow(m.id, m.title, close)
            },
            dismiss = { menu = null },
        )
    }
    val snack = remember { SnackbarHostState() }
    val scopeSnack = rememberCoroutineScope()
    fun archiveChat(c: ChatItem) {
        if (preview) return
        val target = !c.archived
        scopeSnack.launch {
            val r = ChatArchive.setArchived(ctx, c.id, target)
            if (r.isSuccess) refresh++
            else android.widget.Toast.makeText(ctx, if (Lang.en) "Couldn't archive the chat." else "ما زبطت الأرشفة، جرّب كمان مرة.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(PendingChatDelete.id) {
        val pid = PendingChatDelete.id ?: return@LaunchedEffect
        val r = snack.showSnackbar(if (Lang.en) "Chat deleted" else "انمسحت المحادثة", if (Lang.en) "Undo" else "تراجع", duration = SnackbarDuration.Long)
        if (r == SnackbarResult.ActionPerformed) { PendingChatDelete.undo(); refresh++ }
    }
    val darkSheet = IsDark
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Tile,
        scrimColor = Color.Black.copy(alpha = 0.4f),
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp, 4.dp).clip(CircleShape).background(if (darkSheet) Color(0xFF3A3A3A) else Color(0xFFD4D4D8)))
            }
        },
    ) {
        Box(
            Modifier.fillMaxHeight(.92f).onPreviewKeyEvent { ev ->
                if (ev.key == Key.Escape && ev.type == KeyEventType.KeyUp) { dismiss(); true } else false
            },
        ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Text(if (Lang.en) "Chats" else "المحادثات", Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() }, color = Ink, fontWeight = FontWeight.Medium, fontSize = 18.sp)
            androidx.compose.foundation.text.BasicTextField(q, { q = it }, Modifier.fillMaxWidth().padding(top = 10.dp), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp), cursorBrush = SolidColor(Ink)) { inner ->
                Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Field).border(1.dp, Line, RoundedCornerShape(14.dp)).heightIn(min = 44.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Search, null, Modifier.size(16.dp), tint = Muted.copy(alpha = .7f)); Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) { if (q.isEmpty()) Text(if (Lang.en) "Search" else "ابحث", color = Muted.copy(alpha = .7f), fontSize = 14.sp); inner() } } }
            Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf<Pair<String?, String>>(null to (if (Lang.en) "All" else "الكل")) + VISIBLE_CHAT_TYPES.map { it.id to it.label } +
                    (ARCHIVED_FILTER to (if (Lang.en) "Archived" else "المؤرشفة"))).forEach { (id, l) -> val on = filter == id
                    Box(Modifier.pressScale(.965f).height(34.dp).then(if (on) Modifier.clip(RoundedCornerShape(999.dp)).background(Ink) else Modifier.najeGlass(999.dp, 2.dp)).clickable { filter = id }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(l, color = if (on) Paper else Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) } } }
            if (preview) { // samples only in preview; live list is drawer BotsSection
                Text(if (Lang.en) "Bots" else "البوتات", Modifier.padding(top = 14.dp, start = 4.dp, bottom = 4.dp), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Bots.samples.take(4).forEach { b -> Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        BotMark(b.avatar, b.color, 40.dp, spec = b.avatarSpec); Text(b.name, color = Ink, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)) } } }
            }
            val shown = list?.filter { c ->
                !PendingChatDelete.isHidden(c.id) &&
                    when (filter) { ARCHIVED_FILTER -> c.archived; null -> !c.archived; else -> !c.archived && c.type == filter } &&
                    (q.isBlank() || c.title.contains(q, true))
            }
            val contentState = rememberContentHits(q, list?.associate { it.id to it.type }.orEmpty())
            val contentHits = contentState.orEmpty()
            val archivedShown = list?.filter { !PendingChatDelete.isHidden(it.id) && it.archived && (q.isBlank() || it.title.contains(q, true)) }.orEmpty()
            when {
                shown == null -> SkeletonList(7, Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp))
                shown.isEmpty() && contentState == null -> SkeletonList(3, Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp))
                shown.isEmpty() && contentHits.isEmpty() -> EmptyState(
                    icon = NajeChatsIcon,
                    title = if (q.isNotBlank()) (if (Lang.en) "Nothing matches «$q»" else "ما في شي يطابق «$q»") else (if (Lang.en) "No conversations yet" else "لسا ما في محادثات"),
                    body = if (q.isNotBlank()) (if (Lang.en) "Try fewer words." else "جرّب كلمات أقل.") else (if (Lang.en) "A new one starts from the button below." else "الجديدة بتبلش من الزر تحت."),
                    actionLabel = if (Lang.en) "New chat" else "محادثة جديدة",
                    onAction = { onNew(); dismiss() },
                    modifier = Modifier.weight(1f).padding(top = 12.dp),
                )
                else -> { val today0 = startOfLocalDay(); val week0 = startOfLocalDay(-6)
                    fun grp(c: ChatItem) = when { c.id in pinned -> (if (Lang.en) "Pinned" else "مثبّتة") + (if (pinned.isNotEmpty()) " · ${pinned.size}" else ""); c.at >= today0 -> if (Lang.en) "Today" else "اليوم"; c.at >= week0 -> if (Lang.en) "This week" else "هذا الأسبوع"; else -> if (Lang.en) "Earlier" else "سابقاً" }
                    val groups = shown.sortedWith(compareByDescending<ChatItem> { it.id in pinned }.thenByDescending { it.at }).groupBy(::grp)
                    val ptr = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
                    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                        isRefreshing = refreshing, onRefresh = { refreshing = true; refresh++ },
                        modifier = Modifier.weight(1f), state = ptr,
                        indicator = {
                            // DETAILS #40: ink stroke instead of the M3 spinner
                            val frac = (if (refreshing) 1f else ptr.distanceFraction).coerceIn(0f, 1f)
                            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = 8.dp).height(3.dp)) {
                                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().align(Alignment.Center)
                                    .clip(RoundedCornerShape(2.dp)).background(Ink.copy(alpha = .85f)))
                            }
                        }
                    ) {
                    LazyColumn(Modifier.fillMaxSize().padding(top = 6.dp)) {
                        groups.forEach { (g, items) ->
                            item(key = "h_$g") { Text(g, Modifier.padding(top = 22.dp, bottom = 2.dp, start = 10.dp), color = Muted.copy(alpha = if (androidx.compose.foundation.isSystemInDarkTheme() || MaterialTheme.colorScheme.background.luminance() < .5f) .85f else .6f), fontSize = 11.sp, letterSpacing = .6.sp) }
                            itemsIndexed(items, key = { _, it -> it.id }) { idx, c -> val inA = remember { androidx.compose.animation.core.Animatable(if (preview) 1f else 0f) }
                                LaunchedEffect(Unit) { kotlinx.coroutines.delay(minOf(idx, 8) * 28L); inA.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
                                Box(Modifier.animateItem().graphicsLayerCompat(inA.value, 1f).offset(y = ((1f - inA.value) * 8).dp)) { SwipeRow(c, c.id in pinned, onAct = { menu = c }, onArchive = { archiveChat(c) }, onOpen = { if (!preview) { onOpen(c.id, c.type); dismiss() } }, highlight = q) } } }
                        if (filter == null && archivedShown.isNotEmpty()) {
                            item(key = "h_arch") { StateSectionHeader((if (Lang.en) "Archived" else "المؤرشفة") + " · " + archivedShown.size) }
                            itemsIndexed(archivedShown, key = { _, it -> "a_" + it.id }) { _, c ->
                                SwipeRow(c, c.id in pinned, onAct = { menu = c }, onArchive = { archiveChat(c) }, onOpen = { if (!preview) { onOpen(c.id, c.type); dismiss() } }, highlight = q)
                            }
                        }
                        if (contentHits.isNotEmpty()) {
                            item(key = "h_content") { StateSectionHeader(if (Lang.en) "In content" else "في المحتوى") }
                            itemsIndexed(contentHits, key = { i, h -> "c_${h.chatId}_$i" }) { _, h ->
                                ChatSearchHitRow(h, q) { if (!preview) { onOpen(h.chatId, h.type); dismiss() } }
                            }
                        } } } } }
            // §F2: gear + ink «محادثة جديدة» pill. Temp chat stays in the chat header.
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ onSettings(); dismiss() }, Modifier.size(44.dp)) { Icon(Icons.Outlined.Settings, if (Lang.en) "Settings" else "الإعدادات", tint = Muted) }
                Spacer(Modifier.weight(1f))
                Row(Modifier.pressScale(.97f).clip(RoundedCornerShape(22.dp)).background(Ink).clickable { onNew(); dismiss() }.heightIn(min = 44.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp), tint = Paper); Spacer(Modifier.width(6.dp))
                    Text(if (Lang.en) "New chat" else "محادثة جديدة", color = Paper, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) } }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 88.dp)) // DETAILS #296 above composer/nav
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable private fun SwipeRow(c: ChatItem, pinned: Boolean, onAct: () -> Unit, onArchive: () -> Unit, onOpen: () -> Unit, highlight: String = "") {
    val view = rememberView()
    val ctx = LocalContext.current
    val hasDraft = remember(c.id) { val p = ctx.getSharedPreferences("naje_drafts", 0); !p.getString("d_" + c.id, "").isNullOrBlank() }
    var ticked by remember { mutableStateOf(false) }
    val st = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v != SwipeToDismissBoxValue.Settled && !ticked) { Haptic.tick(view); ticked = true }
        if (v == SwipeToDismissBoxValue.Settled) ticked = false
        when (v) {
            SwipeToDismissBoxValue.StartToEnd -> onAct()
            SwipeToDismissBoxValue.EndToStart -> onArchive()
            else -> Unit
        }
        false
    })
    val titleAnnotated = remember(c.title, highlight) {
        if (highlight.isBlank()) androidx.compose.ui.text.AnnotatedString(c.title)
        else {
            val b = androidx.compose.ui.text.AnnotatedString.Builder(c.title)
            val low = c.title.lowercase(); val q = highlight.lowercase(); var i = low.indexOf(q)
            while (i >= 0) { b.addStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold), i, i + q.length); i = low.indexOf(q, i + q.length) }
            b.toAnnotatedString()
        }
    }
    SwipeToDismissBox(st, backgroundContent = {
        Row(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(Raised.copy(alpha = .6f)).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (st.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Arrangement.Start else Arrangement.End) {
            if (st.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Icon(if (c.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, null, Modifier.size(18.dp), tint = Ink)
                Spacer(Modifier.width(8.dp))
                Text(if (c.archived) (if (Lang.en) "Unarchive" else "إلغاء الأرشفة") else (if (Lang.en) "Archive" else "أرشفة"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Icon(Icons.Outlined.PushPin, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(14.dp)); Icon(Icons.Outlined.DriveFileRenameOutline, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(14.dp)); Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
            }
        } }) {
        Row(Modifier.fillMaxWidth().najeGlass(16.dp, 3.dp).combinedClickable(onClick = onOpen, onLongClick = onAct).heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(typeIcon(c.type), null, Modifier.size(17.dp), tint = Muted.copy(alpha = .55f))
            Text(titleAnnotated, Modifier.weight(1f).padding(start = 14.dp, end = 10.dp), color = Ink, fontSize = 15.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (hasDraft) Box(Modifier.padding(end = 8.dp).size(7.dp).clip(RoundedCornerShape(4.dp)).background(Ink.copy(alpha = .55f)))
            if (pinned) Icon(Icons.Outlined.PushPin, null, Modifier.padding(end = 6.dp).size(12.dp), tint = Muted.copy(alpha = .5f))
            if (c.at > 0) Text(fmtTime(c.at), color = Muted.copy(alpha = .55f), fontSize = 11.sp)
            Box(Modifier.padding(start = 6.dp).size(30.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onAct), contentAlignment = Alignment.Center) {
                Icon(LuEllipsisVertical, if (Lang.en) "Chat options" else "خيارات المحادثة", Modifier.size(15.dp), tint = Muted.copy(alpha = .75f))
            } } }
}


/** Shimmering placeholder in the exact shape of a chat row. */
@Composable fun SkeletonRow() {
    val dark = IsDark
    val still = LocalStill.current
    val t = rememberInfiniteTransition(label = "sk")
    val pulse by t.animateFloat(.35f, .75f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val a = if (still || dark) .55f else pulse
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Field.copy(alpha = a)))
        Column(Modifier.weight(1f).padding(start = 12.dp)) { Box(Modifier.fillMaxWidth(.7f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(Field.copy(alpha = a))); Spacer(Modifier.height(6.dp)); Box(Modifier.fillMaxWidth(.35f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Field.copy(alpha = a))) } }
}
