package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Companion screens for Naje Bots (G10-003 Channels, G10-004 Desk Pages, and ThinkSheet).
 * Mirrors NajeBot.tsx (NewChannel, ChannelChat, DeskPage, Gates, Library, Connectors, ThinkSheet)
 * and components/najeBot/Panels.tsx (SkillsPanel, MemoryPanel, AuditPanel, TeamRoom).
 */

private fun b(ar: String, en: String) = Loc.pick(ar, en)

private fun fmtDate(at: Long): String {
    if (at <= 0L) return ""
    val loc = Lang.locale
    return SimpleDateFormat("MMM d, HH:mm", loc).format(Date(at))
}

// ── ThinkSheet (task step inspection modal) ──────────────────────────────────

@Composable
internal fun BotThinkSheet(task: BotTask, onClose: () -> Unit) {
    val live = task.status == "running"
    Box(
        Modifier
            .fillMaxSize()
            .background(W.ink.copy(alpha = 0.30f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .heightIn(max = 520.dp)
                .background(W.canvas)
                .border(1.dp, W.line)
                .clickable(enabled = false) {}
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    b("شو عم يعمل هلأ", "What it is doing"),
                    color = W.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    b("إغلاق", "Close"),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable(onClick = onClose),
                )
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(thickness = 1.dp, color = W.line)
            task.steps.forEachIndexed { idx, step ->
                val hot = idx == task.steps.lastIndex && live
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        String.format(Locale.US, "%02d", idx + 1),
                        color = W.muted,
                        fontSize = 11.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.width(24.dp),
                    )
                    Text(
                        stepTitle(step),
                        color = if (hot) W.ink else W.muted,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (hot) Box(Modifier.size(6.dp).background(W.ink))
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
            if (live) {
                Text(b("لسا ما خلّص", "Still going"), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

// ── G10-003: NewChannel & ChannelChat ────────────────────────────────────────

@Composable
internal fun NewChannelScreen(
    preview: Boolean,
    bots: List<Bot>,
    onBack: () -> Unit,
    onCreated: (BotChannel) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    fun toggle(id: String) {
        picked = if (picked.contains(id)) picked.filter { it != id } else picked + id
    }

    fun save() {
        val n = name.trim()
        if (n.isEmpty() || picked.isEmpty()) return
        busy = true
        err = null
        if (preview) {
            busy = false
            onCreated(BotChannel("ch_${System.currentTimeMillis()}", n, picked, false, emptyList()))
            return
        }
        scope.launch {
            runCatching { Bots.createChannel(n, picked)!! }
                .onSuccess { busy = false; onCreated(it) }
                .onFailure { busy = false; err = it.message }
        }
    }

    Column(Modifier.fillMaxSize().background(W.canvas)) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = W.ink) }
            Text(b("قناة جديدة", "New channel"), color = W.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
            val canSave = !busy && name.isNotBlank() && picked.isNotEmpty()
            Text(
                text = b("إنشاء", "Create"),
                color = if (canSave) W.ink else W.muted.copy(alpha = 0.4f),
                fontSize = 13.sp,
                modifier = Modifier.clickable(enabled = canSave, onClick = ::save).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        HorizontalDivider(thickness = 1.dp, color = W.line)

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            BotField(
                label = b("الاسم", "Name"),
                value = name,
                onValueChange = { name = it.take(60) },
                placeholder = b("المكتب", "The desk"),
            )

            Text(
                text = b("المساعدين في القناة", "Assistants in the channel"),
                color = W.muted,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 28.dp, bottom = 8.dp),
            )
            HorizontalDivider(thickness = 1.dp, color = W.line)

            bots.forEach { bt ->
                val on = picked.contains(bt.id)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { toggle(bt.id) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .border(1.dp, W.ink)
                            .background(if (on) W.ink else Color.Transparent),
                    )
                    BotMark(bt.avatar, bt.color, 22.dp, spec = bt.avatarSpec)
                    Text(bt.name, color = W.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }

            Text(
                text = b("بيكمّلوا الحكي والشغل حتى لو سكرت الصفحة.", "They keep talking and working after you close the page."),
                color = W.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 12.dp),
            )
            err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChannelChatScreen(
    preview: Boolean,
    channel: BotChannel?,
    bots: List<Bot>,
    onBack: () -> Unit,
    onStartPrimaryChat: () -> Unit,
    onNewChannel: () -> Unit,
    onChange: (BotChannel) -> Unit,
    onDeleted: (String) -> Unit,
) {
    if (channel == null) {
        Box(Modifier.fillMaxSize().background(W.canvas), contentAlignment = Alignment.Center) {
            Text(b("القناة مش موجودة.", "Channel not found."), color = W.muted, fontSize = 13.sp)
        }
        return
    }

    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    val dictation = rememberNajeDictation(input) { input = it }
    var reply by remember { mutableStateOf<Triple<String, String, String>?>(null) } // id, from, text
    var editing by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var title by remember(channel.id) { mutableStateOf(channel.name) }
    var picked by remember(channel.id) { mutableStateOf(channel.botIds) }
    var err by remember { mutableStateOf<String?>(null) }


    // Poll every 2.5s for new channel messages
    if (!preview) {
        LaunchedEffect(channel.id) {
            while (true) {
                delay(2500)
                runCatching { Bots.snapshot() }.onSuccess { snap ->
                    snap.channels.firstOrNull { it.id == channel.id }?.let(onChange)
                }
            }
        }
    }

    // Pinned-to-bottom follow; sending re-pins, polled bot messages only
    // follow while the reader is already at the bottom.
    FollowChatStream(listState, forceKey = channel.id to channel.messages.lastOrNull { it.from == "you" }?.id)

    val members = remember(bots, channel.botIds) { bots.filter { channel.botIds.contains(it.id) } }

    fun send(overrideText: String? = null) {
        val text = (overrideText ?: input).trim()
        if (text.isEmpty()) return
        if (overrideText == null) input = ""
        val replyRef = reply
        reply = null
        err = null
        if (preview) {
            val msg = BotChannelMsg(
                id = "m_${System.currentTimeMillis()}",
                from = "you",
                text = text,
                at = System.currentTimeMillis(),
                reply = replyRef?.let { BotChannelReply(it.second, it.third) },
            )
            onChange(channel.copy(messages = channel.messages + msg))
            return
        }
        scope.launch {
            runCatching { Bots.sendChannelMessage(channel.id, text, replyRef?.first) }
                .onSuccess { (updated, assigned) ->
                    if (updated != null) onChange(updated)
                    if (!assigned && members.size > 1) err = b("اذكر اسم المساعد عشان يرد.", "Name the assistant so it answers.")
                }
                .onFailure { err = it.message }
        }
    }

    Column(Modifier.fillMaxSize().background(W.canvas)) {
        // Header
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = W.ink, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(channel.name, color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    members.joinToString(" · ") { it.name }.ifBlank { b("بدون مساعدين", "No assistants") },
                    color = W.muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (editing) W.zinc100 else Color.Transparent)
                    .clickable { editing = !editing },
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuUsers, b("أعضاء القناة", "Channel members"), tint = if (editing) W.ink else W.muted, modifier = Modifier.size(16.dp))
            }
            Box {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { menuOpen = !menuOpen },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuEllipsisVertical, b("خيارات القناة", "Channel options"), tint = W.muted, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = W.canvas,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Outlined.AddComment, null, tint = W.ink, modifier = Modifier.size(16.dp)) },
                        text = { Text(b("بدء دردشة جديدة", "Start New Chat"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                        onClick = { menuOpen = false; onStartPrimaryChat() },
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(LuNewChat, null, tint = W.ink, modifier = Modifier.size(16.dp)) },
                        text = { Text(b("بدء دردشة قناة جديدة", "Start New Channel"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                        onClick = { menuOpen = false; onNewChannel() },
                    )
                    HorizontalDivider(color = W.line)
                    DropdownMenuItem(
                        text = { Text(if (channel.archived) b("استرجاع القناة", "Restore") else b("أرشفة القناة", "Archive"), color = W.ink, fontSize = 13.sp) },
                        onClick = {
                            menuOpen = false
                            val nextArchived = !channel.archived
                            if (preview) {
                                onChange(channel.copy(archived = nextArchived))
                            } else {
                                scope.launch {
                                    runCatching { Bots.updateChannel(channel.id, JSONObject().put("archived", nextArchived)) }
                                        .onSuccess { if (it != null) onChange(it) }
                                        .onFailure { err = it.message }
                                }
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(b("حذف القناة", "Delete"), color = W.rose, fontSize = 13.sp) },
                        onClick = {
                            menuOpen = false
                            if (preview) {
                                onDeleted(channel.id)
                            } else {
                                scope.launch {
                                    runCatching { Bots.deleteChannel(channel.id) }
                                        .onSuccess { onDeleted(channel.id) }
                                        .onFailure { err = it.message }
                                }
                            }
                        },
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = W.line)

        // Editing header panel (rename + toggle member bots)
        if (editing) {
            Column(Modifier.fillMaxWidth().background(W.elevated).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        BotUnderlineInput(
                            value = title,
                            onValueChange = { title = it.take(60) },
                            placeholder = b("اسم القناة", "Channel name"),
                            fontSize = 14.sp,
                        )
                    }
                    if (title.trim().isNotEmpty() && title.trim() != channel.name) {
                        Text(
                            b("حفظ", "Save"),
                            color = W.ink,
                            fontSize = 12.sp,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable {
                                val nextName = title.trim()
                                if (preview) {
                                    onChange(channel.copy(name = nextName))
                                } else {
                                    scope.launch {
                                        runCatching { Bots.updateChannel(channel.id, JSONObject().put("name", nextName)) }
                                            .onSuccess { if (it != null) onChange(it) }
                                            .onFailure { err = it.message }
                                    }
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    bots.forEach { bt ->
                        val on = picked.contains(bt.id)
                        Text(
                            text = (if (on) "■ " else "□ ") + bt.name,
                            color = if (on) W.ink else W.muted,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable {
                                val next = if (on) picked.filter { it != bt.id } else picked + bt.id
                                val ids = if (next.isNotEmpty()) next else picked
                                picked = ids
                                if (preview) {
                                    onChange(channel.copy(botIds = ids))
                                } else {
                                    scope.launch {
                                        runCatching { Bots.updateChannel(channel.id, JSONObject().put("botIds", JSONArray(ids))) }
                                            .onSuccess { if (it != null) onChange(it) }
                                            .onFailure { err = it.message }
                                    }
                                }
                            },
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = W.line)
        }

        // Messages + transparent-area RTL composer. Measured dock (same
        // pattern as the other chats): the thread reserves the box's real
        // height, so a taller box pushes it up instead of covering it.
        val dock = rememberComposerDock(); val dockH = dock.inset()
        PushThread(listState, dock)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + dockH),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (channel.messages.isEmpty()) {
                    item {
                        Text(b("القناة فاضية.", "The channel is empty."), color = W.muted, fontSize = 13.sp)
                    }
                }
                items(channel.messages, key = { it.id }) { m ->
                    val mine = m.from == "you"
                    val bot = members.firstOrNull { it.name == m.from }
                    if (mine) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                            m.reply?.let { r ->
                                Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.width(1.dp).height(14.dp).background(W.line))
                                    Text("${r.from}: ${r.text}", color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                            // User bubble light grey per OWNER RULE
                            Box(
                                Modifier
                                    .widthIn(max = 300.dp)
                                    .najeGlassCard(16.dp)
                                    .background(W.card)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(m.text, color = W.ink, fontSize = 15.sp, lineHeight = 24.sp)
                            }
                            Row(
                                Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    b("رد", "Reply"),
                                    color = W.muted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.clickable { reply = Triple(m.id, b("أنت", "You"), m.text.take(180)) },
                                )
                                Text(
                                    clockTime(m.at),
                                    color = W.muted,
                                    fontSize = 11.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            if (bot != null) BotMark(bot.avatar, bot.color, 22.dp, spec = bot.avatarSpec) else Spacer(Modifier.width(22.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${m.from} · ${clockTime(m.at)}",
                                    color = W.muted,
                                    fontSize = 11.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                                m.reply?.let { r ->
                                    Row(Modifier.padding(bottom = 2.dp)) {
                                        Box(Modifier.width(1.dp).height(16.dp).background(W.line))
                                        Text("${r.from}: ${r.text}", color = W.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                                    }
                                }
                                RichText(shownNote(m.text).ifBlank { m.text })
                                Text(
                                    b("رد", "Reply"),
                                    color = W.muted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 2.dp).clickable { reply = Triple(m.id, m.from, m.text.take(180)) },
                                )
                            }
                        }
                    }
                }
            }

            // Transparent area around composer, Send+Mic LEFT
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .asDock(dock)
                    .background(Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                // Reply chip: the old composer owned it, AssistantComposer does not.
                reply?.let { r ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${b("رداً على", "Replying to")} ${r.second}",
                            color = W.muted, fontSize = 12.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            b("إلغاء", "Cancel"), color = W.ink, fontSize = 12.sp,
                            modifier = Modifier.clickable { reply = null },
                        )
                    }
                }
                AssistantComposer(
                    value = input,
                    onValueChange = { if (dictation.active || dictation.interimText.isNotBlank()) dictation.cancel(); input = it },
                    placeholder = if (members.size > 1) {
                        b("اذكر مساعد، متل ${members.first().name}", "Name an assistant, such as ${members.first().name}")
                    } else {
                        b("رسالة للقناة", "Message the channel")
                    },
                    onSend = {
                        Haptic.confirm(view)
                        if (dictation.active) input = dictation.commitAndStop()
                        send()
                    },
                    onMic = { dictation.toggle() },
                    micActive = dictation.active,
                )
            }
        }
    }
}

// ── G10-004: DeskPage wrapper & 7 Desk Panels ────────────────────────────────

@Composable
internal fun BotDeskRouter(
    preview: Boolean,
    view: String,
    bots: List<Bot>,
    activeBot: Bot?,
    onBack: () -> Unit,
    onOpenNav: () -> Unit,
    onBotUpdated: (Bot) -> Unit,
    onOpenBotChat: (Bot) -> Unit,
) {
    val title = when (view) {
        "gates" -> b("الأذونات", "Permissions")
        "library" -> b("المكتبة", "Library")
        "connectors" -> b("الموصلات", "Connectors")
        "skills" -> b("مهارات وجدول", "Skills and schedule")
        "memory" -> b("الذاكرة", "Memory")
        "audit" -> b("السجل", "Audit")
        else -> b("غرفة الفريق", "Team room")
    }

    Column(Modifier.fillMaxSize().background(W.canvas)) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = W.ink) }
            Text(
                text = title,
                color = W.muted,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f),
            )
            IconButton(onOpenNav) { Icon(LuLayoutGrid, b("الأقسام", "Sections"), tint = W.muted, modifier = Modifier.size(18.dp)) }
        }
        HorizontalDivider(thickness = 1.dp, color = W.line)

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            when (view) {
                "gates" -> GatesPanel(preview)
                "library" -> LibraryPanel(preview)
                "connectors" -> ConnectorsPanel(preview)
                "skills" -> SkillsDeskPanel(preview, activeBot, onBotUpdated, onOpenBotChat)
                "memory" -> MemoryDeskPanel(preview)
                "audit" -> AuditDeskPanel(preview)
                "room" -> TeamRoomPanel(preview, bots)
            }
        }
    }
}

/**
 * Normalizes a user-typed allowlist host, or returns null when the input is
 * not an addable site. `action:*` entries are never addable from this field:
 * they represent approved bot commands and must only come from the approval
 * flow — accepting them here would let anyone widen bot permissions past the
 * approvals layer.
 */
internal fun normalizeAllowlistHost(raw: String): String? {
    var s = raw.trim()
    if (s.isEmpty()) return null
    if (s.startsWith("action:", ignoreCase = true)) return null
    if (s.startsWith("https://", ignoreCase = true)) s = s.substring(8)
    else if (s.startsWith("http://", ignoreCase = true)) s = s.substring(7)
    s = s.substringBefore("/").trim()
    if (s.isEmpty() || s.startsWith("action:", ignoreCase = true)) return null
    val hostRe = Regex("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(:\\d+)?$")
    return s.takeIf { hostRe.matches(it) }
}

@Composable
private fun GatesPanel(preview: Boolean) {
    val scope = rememberCoroutineScope()
    var rules by remember { mutableStateOf(if (preview) listOf("qelvaai.com", "action:read_file") else emptyList()) }
    var host by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preview) {
        if (!preview) runCatching { Bots.allowlist() }.onSuccess { rules = it }.onFailure { err = it.message }
    }

    fun add() {
        val raw = host.trim()
        if (raw.isEmpty()) return
        if (raw.startsWith("action:", ignoreCase = true)) {
            err = b("الأوامر ما بتتضاف من هون.", "Actions can't be added here.")
            return
        }
        val next = normalizeAllowlistHost(raw)
        if (next == null) {
            err = b("اكتب دومين صحيح.", "Enter a valid domain.")
            return
        }
        val list = (rules + next).distinct().take(40)
        if (preview) {
            rules = list
            host = ""
            return
        }
        scope.launch {
            runCatching { Bots.saveAllowlist(list) }
                .onSuccess { rules = it; host = ""; err = null }
                .onFailure { err = it.message }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            b("المواقع المسموحة، والأوامر اللي اخترت «دائماً» إلها. الحذف والأوامر الخطرة بتضل ممنوعة.", "Sites you allow, and actions you marked always. Deletes and dangerous commands stay blocked."),
            color = W.muted,
            fontSize = 13.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) {
                BotUnderlineInput(host, { host = it }, placeholder = "qelvaai.com", fontSize = 14.sp)
            }
            Text(
                b("إضافة", "Add"),
                color = if (host.isNotBlank()) W.ink else W.muted.copy(alpha = 0.4f),
                fontSize = 13.sp,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable(enabled = host.isNotBlank(), onClick = ::add).padding(bottom = 10.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(thickness = 1.dp, color = W.line)
        if (rules.isEmpty()) {
            Text(b("ما في أذونات لسا.", "Nothing allowed yet."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            rules.forEach { rule ->
                val isAction = rule.startsWith("action:")
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (isAction) rule.removePrefix("action:") else rule,
                        color = W.ink,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(if (isAction) b("أمر", "Action") else b("موقع", "Site"), color = W.muted, fontSize = 11.sp)
                    Text(
                        b("سحب", "Revoke"),
                        color = W.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            if (preview) {
                                rules = rules.filter { it != rule }
                            } else {
                                scope.launch {
                                    runCatching { Bots.revokeAllowlist(rule) }.onSuccess { rules = it }.onFailure { err = it.message }
                                }
                            }
                        },
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }
        err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun LibraryPanel(preview: Boolean) {
    val scope = rememberCoroutineScope()
    var pages by remember {
        mutableStateOf(
            if (preview) {
                listOf(
                    BotSavedPage("p1", b("ملخص أسعار البن", "Coffee prices brief"), b("مقارنة بين ٣ مورّدين في نابلس ورام الله.", "Comparison across 3 suppliers."), b("رصد", "Scout"), pinned = true, updatedAt = System.currentTimeMillis()),
                )
            } else emptyList(),
        )
    }
    var openId by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var openPagesHub by remember { mutableStateOf(false) }

    LaunchedEffect(preview) {
        if (!preview) runCatching { Bots.pages() }.onSuccess { pages = it }.onFailure { err = it.message }
    }

    val openPage = pages.firstOrNull { it.id == openId }
    if (openPage != null) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(b("رجوع", "Back"), color = W.muted, fontSize = 13.sp, modifier = Modifier.clickable { openId = null })
                Text(openPage.title, color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(
                    if (openPage.pinned) b("إلغاء التثبيت", "Unpin") else b("تثبيت", "Pin"),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        val next = !openPage.pinned
                        if (preview) {
                            pages = pages.map { if (it.id == openPage.id) it.copy(pinned = next) else it }
                        } else {
                            scope.launch {
                                runCatching { Bots.patchPage(openPage.id, next) }.onSuccess { p ->
                                    if (p != null) pages = pages.map { if (it.id == p.id) p else it }
                                }.onFailure { err = it.message }
                            }
                        }
                    },
                )
                Text(
                    b("حذف", "Delete"),
                    color = W.rose,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        if (preview) {
                            pages = pages.filter { it.id != openPage.id }
                            openId = null
                        } else {
                            scope.launch {
                                runCatching { Bots.deletePage(openPage.id) }.onSuccess {
                                    pages = pages.filter { it.id != openPage.id }
                                    openId = null
                                }.onFailure { err = it.message }
                            }
                        }
                    },
                )
            }
            if (openPage.botName.isNotBlank()) {
                Text(openPage.botName, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(thickness = 1.dp, color = W.line)
            Spacer(Modifier.height(14.dp))
            Text(openPage.body, color = W.ink, fontSize = 15.sp, lineHeight = 26.sp)
        }
        return
    }

    Column(Modifier.fillMaxWidth()) {
        if (BotFeatureFlags.pagesHubEnabled) {
            BotPagesEntryBanner(
                onOpen = { openPagesHub = true },
                preview = preview,
            )
            Spacer(Modifier.height(12.dp))
        }
        if (pages.isEmpty()) {
            Text(b("المكتبة فاضية. اطلب من المساعد تقرير أو مذكرة.", "The library is empty. Ask an assistant for a report or a memo."), color = W.muted, fontSize = 13.sp)
        } else {
            HorizontalDivider(thickness = 1.dp, color = W.line)
            pages.forEach { item ->
                Column(
                    Modifier.fillMaxWidth().clickable {
                        if (BotFeatureFlags.pagesEnabled) {
                            Viewer.openPage(pageId = item.id, initial = item.toBotPageDocument(), preview = preview)
                        } else {
                            openId = item.id
                        }
                    }.padding(vertical = 12.dp),
                ) {
                    Text((if (item.pinned) "■ " else "") + item.title, color = W.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(item.botName, item.body).filter { it.isNotBlank() }.joinToString(" "),
                        color = W.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }
        err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
    if (openPagesHub && BotFeatureFlags.pagesHubEnabled) {
        BotPagesLibrarySheet(
            preview = preview,
            onDismiss = { openPagesHub = false },
        )
    }
}

@Composable
private fun ConnectorsPanel(preview: Boolean) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(if (preview) BotConnectorsState(googleConnected = false, najeConnected = true, najePrefix = "nj_live_••••") else BotConnectorsState()) }
    var busy by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preview) {
        if (!preview) runCatching { Bots.connectors() }.onSuccess { state = it }.onFailure { err = it.message }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            b("الربط للحساب كله، وكل المساعدين بتقدر تستخدمه.", "Connections apply across your account so all assistants can use them."),
            color = W.muted,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        HorizontalDivider(thickness = 1.dp, color = W.line)

        // Google Drive
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Google Drive", color = W.ink, fontSize = 15.sp)
                Text(
                    if (state.googleConnected) b("مربوط لقرابة ساعة.", "Connected for about an hour.") else b("مستندات وجداول وملفات.", "Docs, sheets and files."),
                    color = W.muted,
                    fontSize = 12.sp,
                )
            }
            if (state.googleConnected) {
                Text(
                    b("فصل", "Disconnect"),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        if (preview) {
                            state = state.copy(googleConnected = false)
                        } else {
                            scope.launch { runCatching { Bots.disconnectGoogle() }.onSuccess { state = it }.onFailure { err = it.message } }
                        }
                    },
                )
            } else {
                // No in-app Drive OAuth flow is wired (only disconnect is);
                // a plain note instead of a button, so the row never looks
                // actionable while connect lives on the web app only.
                Text(
                    b("الربط من موقع ناجي على الويب.", "Connect from the Naje web app."),
                    color = W.muted,
                    fontSize = 12.sp,
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = W.line)

        // Naje API
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Naje API", color = W.ink, fontSize = 15.sp)
                Text(
                    if (state.najeConnected) state.najePrefix.ifBlank { b("مربوط", "Connected") } else b("بحث، نص، صورة، وصوت.", "Search, text, image, and voice."),
                    color = W.muted,
                    fontSize = 12.sp,
                )
            }
            if (state.najeConnected) {
                Text(
                    b("فصل", "Disconnect"),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        if (preview) {
                            state = state.copy(najeConnected = false, najePrefix = "")
                        } else {
                            scope.launch { runCatching { Bots.disconnectNaje() }.onSuccess { state = it }.onFailure { err = it.message } }
                        }
                    },
                )
            } else {
                Text(
                    b("ربط", "Connect"),
                    color = W.ink,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(enabled = busy != "naje") {
                        if (preview) {
                            state = state.copy(najeConnected = true, najePrefix = "nj_live_••••")
                            return@clickable
                        }
                        busy = "naje"
                        err = null
                        scope.launch {
                            runCatching { Bots.connectNaje() }
                                .onSuccess { state = it }
                                .onFailure { err = it.message }
                            busy = ""
                        }
                    },
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = W.line)
        err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)) }
    }
}

@Composable
private fun SkillsDeskPanel(
    preview: Boolean,
    activeBot: Bot?,
    onBotUpdated: (Bot) -> Unit,
    onOpenBotChat: (Bot) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var skills by remember { mutableStateOf<List<BotSkillItem>>(emptyList()) }
    var registry by remember { mutableStateOf<List<BotRegistrySkill>>(emptyList()) }
    var sName by remember { mutableStateOf("") }
    var sInst by remember { mutableStateOf("") }
    var rName by remember { mutableStateOf("") }
    var rGoal by remember { mutableStateOf("") }
    var rEvery by remember { mutableStateOf("day") }
    var rHour by remember { mutableStateOf("8") }
    var rDays by remember { mutableStateOf<List<Int>>(emptyList()) }
    var err by remember { mutableStateOf<String?>(null) }

    val dayMarks = when (Lang.code) {
        "ar" -> listOf("ح", "ن", "ث", "ر", "خ", "ج", "س")
        "fr" -> listOf("D", "L", "M", "M", "J", "V", "S")
        "es" -> listOf("D", "L", "M", "X", "J", "V", "S")
        "tr" -> listOf("P", "P", "S", "Ç", "P", "C", "C")
        "pt" -> listOf("D", "S", "T", "Q", "Q", "S", "S")
        "de" -> listOf("S", "M", "D", "M", "D", "F", "S")
        "zh" -> listOf("日", "一", "二", "三", "四", "五", "六")
        "ja" -> listOf("日", "月", "火", "水", "木", "金", "土")
        "hi" -> listOf("र", "सो", "मं", "बु", "गु", "शु", "श")
        else -> listOf("S", "M", "T", "W", "T", "F", "S")
    }

    LaunchedEffect(preview) {
        if (!preview) {
            runCatching { Bots.skillsData() }
                .onSuccess { (s, reg) -> skills = s; registry = reg }
                .onFailure { err = it.message }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        // Skills section
        Text(b("المهارات", "Skills"), color = W.muted, fontSize = 11.sp)
        BotField(b("الاسم", "Name"), sName, { sName = it }, placeholder = b("اسم المهارة", "Skill name"))
        BotField(b("التعليمات", "Instructions"), sInst, { sInst = it }, placeholder = b("شو بتعمل المهارة", "What the skill does"), area = true)
        Spacer(Modifier.height(10.dp))
        Text(
            b("حفظ", "Save"),
            color = if (sName.isNotBlank()) W.ink else W.muted.copy(alpha = 0.4f),
            fontSize = 13.sp,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable(enabled = sName.isNotBlank()) {
                val n = sName.trim()
                val inst = sInst.trim()
                sName = ""
                sInst = ""
                if (preview) {
                    skills = listOf(BotSkillItem("sk_${System.currentTimeMillis()}", n, inst)) + skills
                } else {
                    scope.launch {
                        runCatching { Bots.saveSkill(n, inst) }.onSuccess { if (it != null) skills = listOf(it) + skills }.onFailure { err = it.message }
                    }
                }
            },
        )
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(thickness = 1.dp, color = W.line)
        if (skills.isEmpty()) {
            Text(b("ما في مهارات لسا.", "No skills yet."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            skills.forEachIndexed { idx, s ->
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(String.format(Locale.US, "%02d", idx + 1), color = W.muted, fontSize = 11.sp, style = TextStyle(fontFeatureSettings = "tnum"), modifier = Modifier.width(22.dp))
                        Text(s.name, color = W.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (activeBot != null) {
                            Text(b("تشغيل", "Run"), color = W.ink, fontSize = 12.sp, modifier = Modifier.clickable {
                                if (preview) {
                                    onOpenBotChat(activeBot)
                                } else {
                                    scope.launch { runCatching { Bots.runSkill(s.id, activeBot.id) }.onSuccess { onOpenBotChat(activeBot) }.onFailure { err = it.message } }
                                }
                            })
                        }
                        Text(b("حذف", "Delete"), color = W.muted, fontSize = 12.sp, modifier = Modifier.clickable {
                            if (preview) {
                                skills = skills.filter { it.id != s.id }
                            } else {
                                scope.launch { runCatching { Bots.deleteSkill(s.id) }.onSuccess { skills = skills.filter { it.id != s.id } }.onFailure { err = it.message } }
                            }
                        })
                    }
                    if (s.instructions.isNotBlank()) {
                        Text(s.instructions, color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 32.dp, top = 4.dp))
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }

        // Naje registry skills
        Spacer(Modifier.height(28.dp))
        Text(b("مهارات ناجي", "Naje skills"), color = W.muted, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 1.dp, color = W.line)
        if (registry.isEmpty()) {
            Text(b("ما في مهارات ظاهرة.", "No skills to show."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            registry.forEach { s ->
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(s.name, color = W.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (activeBot != null) {
                            Text(b("تشغيل", "Run"), color = W.ink, fontSize = 12.sp, modifier = Modifier.clickable {
                                if (preview) onOpenBotChat(activeBot)
                                else scope.launch { runCatching { Bots.runSkill(s.id, activeBot.id) }.onSuccess { onOpenBotChat(activeBot) }.onFailure { err = it.message } }
                            })
                        }
                    }
                    if (s.about.isNotBlank()) Text(s.about, color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }

        // Routines section
        Spacer(Modifier.height(28.dp))
        Text(b("الروتين", "Routines"), color = W.muted, fontSize = 11.sp)
        BotField(b("الاسم", "Name"), rName, { rName = it }, placeholder = b("اسم الروتين", "Routine name"))
        BotField(b("الهدف", "Goal"), rGoal, { rGoal = it }, placeholder = b("شو المطلوب منه يعمل", "What it should do"))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(b("التكرار", "Every"), color = W.muted, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("hour" to b("كل ساعة", "Every hour"), "day" to b("كل يوم", "Every day")).forEach { (id, lbl) ->
                        val on = rEvery == id
                        Text(
                            lbl,
                            color = if (on) W.ink else W.muted,
                            fontSize = 13.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            textDecoration = if (on) TextDecoration.Underline else TextDecoration.None,
                            modifier = Modifier.clickable { rEvery = id }.padding(vertical = 4.dp),
                        )
                    }
                }
            }
            Column(Modifier.width(90.dp)) {
                Text(b("الساعة", "Hour"), color = W.muted, fontSize = 11.sp)
                BotUnderlineInput(rHour, { rHour = it.filter { ch -> ch.isDigit() }.take(2) }, placeholder = "08", fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            dayMarks.forEachIndexed { idx, mark ->
                val on = rDays.contains(idx)
                Box(
                    Modifier
                        .size(28.dp)
                        .border(1.dp, W.line)
                        .background(if (on) W.ink else Color.Transparent)
                        .clickable { rDays = if (on) rDays.filter { it != idx } else rDays + idx },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(mark, color = if (on) W.canvas else W.ink, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val canSaveRoutine = activeBot != null && rName.isNotBlank() && rGoal.isNotBlank()
        Text(
            b("حفظ", "Save"),
            color = if (canSaveRoutine) W.ink else W.muted.copy(alpha = 0.4f),
            fontSize = 13.sp,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable(enabled = canSaveRoutine) {
                val bt = activeBot ?: return@clickable
                val h = (rHour.toIntOrNull() ?: 8).coerceIn(0, 23)
                val n = rName.trim()
                val g = rGoal.trim()
                rName = ""
                rGoal = ""
                if (preview) {
                    val created = BotRoutine("r_${System.currentTimeMillis()}", n, g, rEvery, h, rDays, true)
                    onBotUpdated(bt.copy(routines = listOf(created) + bt.routines))
                } else {
                    scope.launch {
                        runCatching { Bots.createRoutine(bt.id, n, g, rEvery, h, rDays) }
                            .onSuccess { r -> if (r != null) onBotUpdated(bt.copy(routines = listOf(r) + bt.routines)) }
                            .onFailure { err = it.message }
                    }
                }
            },
        )
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(thickness = 1.dp, color = W.line)
        val routines = activeBot?.routines ?: emptyList()
        if (routines.isEmpty()) {
            Text(b("ما في روتين لسا.", "No routines yet."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            routines.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (r.every == "hour") b("ساعة", "1h") else String.format(Locale.US, "%02d:00", r.hour),
                        color = W.muted,
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.width(48.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            r.name,
                            color = if (r.enabled) W.ink else W.muted,
                            fontSize = 14.sp,
                            textDecoration = if (r.enabled) TextDecoration.None else TextDecoration.LineThrough,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(r.goal, color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        if (r.enabled) b("إيقاف", "Pause") else b("تشغيل", "Resume"),
                        color = W.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            val bt = activeBot ?: return@clickable
                            val next = !r.enabled
                            onBotUpdated(bt.copy(routines = bt.routines.map { if (it.id == r.id) it.copy(enabled = next) else it }))
                            if (!preview) {
                                scope.launch { runCatching { Bots.toggleRoutine(bt.id, r.id, next) }.onFailure { err = it.message } }
                            }
                        },
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }
        err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun MemoryDeskPanel(preview: Boolean) {
    val scope = rememberCoroutineScope()
    var notes by remember {
        mutableStateOf(
            if (preview) listOf(BotMemoryNote("n1", b("إرسال تقارير المبيعات بالعربي بصيغة مختصرة.", "Send sales reports in concise Arabic."), System.currentTimeMillis() - 3_600_000))
            else emptyList(),
        )
    }
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preview) {
        if (!preview) runCatching { Bots.memoryNotes() }.onSuccess { notes = it }.onFailure { err = it.message }
    }

    Column(Modifier.fillMaxWidth()) {
        BotField(b("ملاحظة دائمة", "Lasting note"), text, { text = it }, placeholder = b("اكتب شي يتذكره الفريق دايماً", "Write something the team remembers"), area = true)
        Spacer(Modifier.height(10.dp))
        Text(
            b("إضافة", "Add"),
            color = if (text.isNotBlank()) W.ink else W.muted.copy(alpha = 0.4f),
            fontSize = 13.sp,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable(enabled = text.isNotBlank()) {
                val t = text.trim()
                text = ""
                if (preview) {
                    notes = listOf(BotMemoryNote("n_${System.currentTimeMillis()}", t, System.currentTimeMillis())) + notes
                } else {
                    scope.launch {
                        runCatching { Bots.addMemory(t) }.onSuccess { if (it != null) notes = listOf(it) + notes }.onFailure { err = it.message }
                    }
                }
            },
        )
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(thickness = 1.dp, color = W.line)
        val sorted = remember(notes) { notes.sortedByDescending { it.at } }
        if (sorted.isEmpty()) {
            Text(b("ما في ملاحظات لسا.", "No notes yet."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            sorted.forEach { n ->
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(n.text, color = W.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(
                            b("حذف", "Delete"),
                            color = W.muted,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable {
                                if (preview) {
                                    notes = notes.filter { it.id != n.id }
                                } else {
                                    scope.launch { runCatching { Bots.deleteMemory(n.id) }.onSuccess { notes = notes.filter { it.id != n.id } }.onFailure { err = it.message } }
                                }
                            },
                        )
                    }
                    Text(fmtDate(n.at), color = W.muted, fontSize = 11.sp, style = TextStyle(fontFeatureSettings = "tnum"), modifier = Modifier.padding(top = 4.dp))
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }
        err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun AuditDeskPanel(preview: Boolean) {
    var events by remember {
        mutableStateOf(
            if (preview) listOf(BotAuditEvent(System.currentTimeMillis() - 60_000, b("ورد", "Ward"), "navigate", "qelvaai.com", true))
            else emptyList(),
        )
    }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preview) {
        if (!preview) runCatching { Bots.auditEvents() }.onSuccess { events = it }.onFailure { err = it.message }
    }

    Column(Modifier.fillMaxWidth()) {
        if (events.isEmpty()) {
            Text(b("ما في أحداث لسا.", "No events yet."), color = W.muted, fontSize = 13.sp)
        } else {
            HorizontalDivider(thickness = 1.dp, color = W.line)
            events.forEach { ev ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.padding(top = 6.dp).size(6.dp).background(if (ev.ok) W.ink else W.line))
                    Column(Modifier.weight(1f)) {
                        Text(
                            fmtDate(ev.at) + if (ev.botName.isNotBlank()) " · ${ev.botName}" else "",
                            color = W.muted,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Text(ev.action, color = W.ink, fontSize = 13.sp)
                        if (ev.detail.isNotBlank()) Text(ev.detail, color = W.muted, fontSize = 13.sp)
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }
        err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun TeamRoomPanel(preview: Boolean, bots: List<Bot>) {
    val scope = rememberCoroutineScope()
    var messages by remember {
        mutableStateOf(
            if (preview) listOf(BotRoomMsg(b("ورد", "Ward"), b("جاهزة لاستلام طلبات اليوم.", "Ready to take today's orders."), System.currentTimeMillis() - 120_000))
            else emptyList(),
        )
    }
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preview) {
        if (!preview) runCatching { Bots.roomMessages() }.onSuccess { messages = it }.onFailure { err = it.message }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            b("اذكر اسم مساعد بالرسالة عشان ياخدها كمهمة.", "Mention an assistant name in the message to assign it the text as a task."),
            color = W.muted,
            fontSize = 13.sp,
        )
        if (bots.isNotEmpty()) {
            Text(bots.joinToString(" · ") { it.name }, color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(thickness = 1.dp, color = W.line)
        if (messages.isEmpty()) {
            Text(b("ما في رسائل لسا.", "No messages yet."), color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            messages.forEach { m ->
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text("${m.from} · ${fmtDate(m.at)}", color = W.muted, fontSize = 11.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                    Text(m.text, color = W.ink, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
                }
                HorizontalDivider(thickness = 1.dp, color = W.line)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) {
                BotUnderlineInput(text, { text = it }, placeholder = b("رسالة للفريق", "Message the team"), fontSize = 14.sp)
            }
            Text(
                b("إرسال", "Send"),
                color = if (text.isNotBlank()) W.ink else W.muted.copy(alpha = 0.4f),
                fontSize = 13.sp,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable(enabled = text.isNotBlank()) {
                    val t = text.trim()
                    text = ""
                    if (preview) {
                        messages = messages + BotRoomMsg(b("أنت", "You"), t, System.currentTimeMillis())
                    } else {
                        scope.launch {
                            runCatching { Bots.sendRoomMessage(t) }.onSuccess { messages = it }.onFailure { err = it.message }
                        }
                    }
                }.padding(bottom = 10.dp),
            )
        }
        err?.let { Text(it, color = W.rose, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}
