package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sidebar (owner layout): «Naje AI Studios» header with search (chats +
 * settings) and notifications, quick options, one «الاستوديوهات» entry,
 * assistant, then recent chats directly. Fixed footer: settings icon on
 * the left, new-chat icon on the right, icons only.
 */
@Composable
fun NajeDrawer(
    preview: Boolean,
    tempOn: Boolean,
    onClose: () -> Unit,
    onStudios: () -> Unit,
    onNotif: () -> Unit,
    onAccount: () -> Unit,
    onStore: () -> Unit,
    onNewSpace: () -> Unit,
    onTemp: () -> Unit,
    onStudio: (String) -> Unit,
    onFiles: () -> Unit,
    onSkill: () -> Unit,
    onQuick: (String) -> Unit,
    onAllChats: () -> Unit,
    onOpenChat: (String, String) -> Unit = { _, _ -> },
    scrollBottom: Boolean = false,
    open: Boolean = true,
    runs: @Composable () -> Unit,
    bots: @Composable () -> Unit,
    history: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    // ModalNavigationDrawer composes its content even while closed, so the
    // heavy sections (history rows, bots snapshot, background-runs polling)
    // used to mount at startup and recompose with the main screen forever.
    // Mount them on first open only, then keep them mounted so later opens
    // are instant and nothing reloads per animation frame.
    var everOpen by remember { mutableStateOf(open) }
    LaunchedEffect(open) { if (open) everOpen = true }
    Column(Modifier.fillMaxHeight().navigationBarsPadding()) {
        // Header: search left, title, notifications right (physical sides).
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DrawerCircleBtn(LuSearch, Loc.pick("بحث", "Search")) {
                    searching = !searching
                    if (!searching) query = ""
                }
                Text(
                    "Naje AI Studios",
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { onQuick("text") }.padding(vertical = 6.dp),
                    color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                DrawerCircleBtn(LuBell, Loc.pick("الإشعارات", "Notifications")) { onNotif() }
            }
        }
        if (searching) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp)).background(W.groupedCard)
                    .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, Modifier.size(16.dp), tint = W.muted)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            Loc.pick("ابحث بالدردشات والإعدادات…", "Search chats and settings…"),
                            color = W.muted, fontSize = 13.sp, maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = W.ink, fontSize = 13.sp),
                        cursorBrush = SolidColor(W.ink),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Outlined.Close, Loc.pick("مسح", "Clear"),
                        Modifier.size(16.dp).clickable { query = "" }, tint = W.muted,
                    )
                }
            }
        }
        val dScroll = rememberScrollState()
        if (scrollBottom) LaunchedEffect(dScroll.maxValue) { if (dScroll.maxValue > 0) dScroll.scrollTo(dScroll.maxValue) }
        Column(Modifier.weight(1f).clipToBounds().verticalScroll(dScroll).padding(horizontal = 12.dp)) {
            if (searching && query.isNotBlank()) {
                DrawerSearchResults(
                    query = query.trim(),
                    preview = preview,
                    onOpenChat = { id, type -> searching = false; query = ""; onOpenChat(id, type) },
                    onAccount = { searching = false; query = ""; onAccount() },
                    onStudios = { searching = false; query = ""; onStudios() },
                )
            } else {
                Spacer(Modifier.height(4.dp))
                val modes = buildList {
                    add(Triple("image", Loc.pick("صورة", "Image"), LuImage))
                    add(Triple("video", Loc.pick("فيديو", "Video"), LuFilm))
                    add(Triple("voice", Loc.pick("الصوت", "Voice"), LuMic))
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(16.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    modes.forEach { (id, label, icon) ->
                        Row(
                            Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(12.dp))
                                .background(W.zinc100).clickable { onQuick(id) }
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, null, Modifier.size(14.dp), tint = W.ink)
                            Spacer(Modifier.width(4.dp))
                            Text(label, color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(16.dp)).padding(vertical = 4.dp)) {
                    Compact(LuSparkles, Loc.pick("الاستوديوهات", "Studios")) { onStudios() }
                    Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                    Compact(LuFolder, Loc.pick("مشاريعك", "Projects")) { onStudio("projects") }
                    Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                    Compact(LuImage, Loc.pick("المكتبة", "Library")) { onFiles() }
                    Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                    Compact(LuStar, Loc.pick("المفضلة", "Favorites")) { onStudio("favorites") }
                    Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                    Compact(LuWandSparkles, Loc.pick("صانع المهارات", "Skill creator")) { onSkill() }
                }
                if (everOpen) {
                    bots()
                    runs()
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Loc.pick("الدردشات الأخيرة", "Recent chats"), Modifier.weight(1f).padding(horizontal = 4.dp), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(Loc.pick("عرض الكل", "All"), Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAllChats).padding(horizontal = 8.dp, vertical = 4.dp), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                if (everOpen) history()
                Spacer(Modifier.height(12.dp))
            }
        }
        // Fixed footer: one light-grey capsule (same formation as the chat header),
        // settings against the wall, new-chat beside it.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DrawerCapsuleBtn(LuNewChat, Loc.pick("محادثة جديدة", "New chat")) { onNewSpace() }
                Spacer(Modifier.weight(1f))
                DrawerCapsuleBtn(LuSettings, Loc.pick("الإعدادات", "Settings")) { onAccount() }
            }
        }
    }
}

@Composable
private fun DrawerCircleBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.floatingCircle().clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(19.dp), tint = W.ink)
    }
}

@Composable
private fun DrawerCapsuleBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(19.dp), tint = W.ink)
    }
}

/** Search across chat names (device cache + local) and settings entries. */
@Composable
private fun DrawerSearchResults(
    query: String,
    preview: Boolean,
    onOpenChat: (String, String) -> Unit,
    onAccount: () -> Unit,
    onStudios: () -> Unit,
) {
    val ctx = LocalContext.current
    // Local.chats parses the whole on-device chats JSON; doing that in
    // composition froze the drawer on every search keystroke. Load on IO,
    // cancelling the previous query's load automatically.
    var chats by remember(query, preview) { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }
    var chatsLoaded by remember(query, preview) { mutableStateOf(preview) }
    LaunchedEffect(query, preview) {
        if (preview) {
            chats = emptyList()
        } else {
            chats = withContext(Dispatchers.IO) {
                val cached = ChatCache.index(ctx).map { Triple(it.id, it.title, it.type) }
                val local = Local.chats(ctx).map { Triple(it.first, it.second, "text") }
                (cached + local).distinctBy { it.first }
                    .filter { it.second.contains(query, ignoreCase = true) }
                    .take(20)
            }
        }
        chatsLoaded = true
    }
    val settings = listOf(
        Loc.pick("الإعدادات", "Settings"),
        Loc.pick("اللغات", "Languages"),
        Loc.pick("الألوان", "Colors"),
        Loc.pick("المظهر", "Appearance"),
        Loc.pick("إعدادات المساعد", "Assistant settings"),
        Loc.pick("الاستخدام", "Usage"),
        Loc.pick("الباقات", "Plans"),
        Loc.pick("الخصوصية", "Privacy"),
    ).filter { it.contains(query, ignoreCase = true) }
    val studiosHit = Loc.pick("الاستوديوهات", "Studios").contains(query, ignoreCase = true)
    Spacer(Modifier.height(8.dp))
    if (chatsLoaded && chats.isEmpty() && settings.isEmpty() && !studiosHit) {
        Text(
            Loc.pick("ما في نتائج مطابقة.", "No matching results."),
            color = W.muted, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
        )
    }
    if (chats.isNotEmpty()) {
        Text(Loc.pick("الدردشات", "Chats"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(16.dp)).padding(vertical = 4.dp)) {
            chats.forEachIndexed { i, (id, title, type) ->
                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(LuMessageSquare, title.ifBlank { Loc.pick("دردشة", "Chat") }) { onOpenChat(id, type) }
            }
        }
    }
    if (settings.isNotEmpty() || studiosHit) {
        Spacer(Modifier.height(10.dp))
        Text(Loc.pick("الإعدادات", "Settings"), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(16.dp)).padding(vertical = 4.dp)) {
            settings.forEachIndexed { i, label ->
                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(LuSettings, label) { onAccount() }
            }
            if (studiosHit) {
                if (settings.isNotEmpty()) Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(LuSparkles, Loc.pick("الاستوديوهات", "Studios")) { onStudios() }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable private fun Compact(icon: ImageVector, label: String, onClick: () -> Unit) =
    WDrawerRow({ WDrawerIcon(icon) }, label, onClick = onClick)
