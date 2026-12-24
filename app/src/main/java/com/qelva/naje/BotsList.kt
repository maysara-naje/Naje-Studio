package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** «مساعدك» assistants manager (fallback / multi-assistant view; the drawer opens the assistant directly via [AssistantEntryGate]): top bar, large round avatars row, collapsible section, bots list with date and preview. */
@Composable
fun BotsListScreen(preview: Boolean, onClose: () -> Unit, onOpen: (Bot) -> Unit, onNew: () -> Unit) = SystemFontTheme {
    var bots by remember { mutableStateOf(if (preview) Bots.samples else emptyList<Bot>()) }
    var loaded by remember { mutableStateOf(preview) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf(true) }
    LaunchedEffect(preview) {
        if (!preview) {
            runCatching { Bots.snapshot() }.onSuccess { bots = it.bots }
            loaded = true
        }
    }
    val bg = Color(0xFFF4F4F4)
    val shown = bots.filter { query.isBlank() || it.name.contains(query, true) }
    val fmt = remember(Lang.code) { SimpleDateFormat("d MMMM", Lang.locale) }
    Column(Modifier.fillMaxSize().background(bg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = W.ink) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (searching) {
                    BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(color = W.ink, fontSize = 17.sp, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
                } else {
                    Text(Loc.pick("مساعدك", "Your Assistant"), color = W.ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                }
            }
            IconButton(onClick = { searching = !searching; if (!searching) query = "" }) { Icon(Icons.Outlined.Search, null, tint = W.ink) }
            IconButton(onClick = onNew) { Icon(Icons.Outlined.Add, null, tint = W.ink) }
        }
        if (loaded && bots.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(104.dp).clip(CircleShape).background(Color.White).clickable(onClick = onNew), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Add, null, tint = W.ink, modifier = Modifier.size(48.dp))
                }
                Spacer(Modifier.height(24.dp))
                // D4.1: same flat creation card as the normal chat empty state.
                CreateAssistantCard(preview = preview, onCreate = onNew)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                item {
                    LazyRow(Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        items(shown.sortedByDescending { it.pinned }) { bt ->
                            Column(Modifier.clickable { onOpen(bt) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box {
                                    BotMark(bt.avatar, bt.color, 96.dp, state = faceOf(bt), spec = bt.avatarSpec)
                                    if (bt.pinned) {
                                        Box(Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape).background(Color.White).padding(3.dp).clip(CircleShape).background(Color(0xFFFF9500)), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Outlined.Star, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(bt.name, color = W.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 96.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(36.dp))
                    Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Loc.pick("قسم جديد", "New section"), color = W.muted, fontSize = 15.sp)
                        Icon(if (open) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowUp, null, tint = W.muted, modifier = Modifier.size(20.dp))
                    }
                }
                if (open) items(shown) { bt ->
                    val t = bt.tasks.firstOrNull()
                    val ms = t?.createdAt?.let { if (it in 1..99_999_999_999L) it * 1000 else it } ?: 0L
                    Row(Modifier.fillMaxWidth().clickable { onOpen(bt) }.padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
                        BotMark(bt.avatar, bt.color, 52.dp, state = faceOf(bt), spec = bt.avatarSpec)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(bt.name, color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
                                if (ms > 0) Text(fmt.format(Date(ms)), color = W.muted, fontSize = 14.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(t?.let { it.summary.ifBlank { it.goal } } ?: bt.role, color = W.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/** Drawer entry: the single «مساعدك» button (replaces every former bot item). */
@Composable
fun BotsDrawerButton(bot: Bot? = null, onClick: () -> Unit) = SystemFontTheme {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        // Static face rendered from the same model, in the chosen colour; before creation
        // the default variant stands in and the label stays «مساعدك».
        AssistantRobotFace(
            variant = AssistantVariant.resolve(bot?.variant, bot?.color, IsDark),
            size = 40.dp,
        )
        Spacer(Modifier.width(12.dp))
        Text(bot?.name?.takeIf { it.isNotBlank() } ?: Loc.pick("مساعدك", "Your Assistant"), color = W.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(if (!Lang.rtl) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft, null, tint = W.muted, modifier = Modifier.size(18.dp))
    }
}

object BotListNav { var back = false }

/**
 * Single entry point of the unified Assistant «مساعدك». Resolves the user's assistant
 * (pinned first, else the first one) and opens it; with none yet it opens the creation flow.
 * Other assistants created before the unification stay reachable from the assistant sidebar,
 * and nothing is deleted. If the list cannot be loaded, [onFallback] shows the assistants manager.
 */
/** Last resolved assistant, so re-entry never flashes a loading screen. */
private object AssistantEntryCache { var bot: Bot? = null }

@Composable
fun AssistantEntryGate(preview: Boolean, onOpen: (Bot) -> Unit, onNew: () -> Unit, onFallback: () -> Unit) = SystemFontTheme {
    var showSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(preview) {
        if (preview) { onOpen(Bots.samples[0]); return@LaunchedEffect }
        // Cached: open instantly, refresh in the background.
        AssistantEntryCache.bot?.let { cached ->
            onOpen(cached)
            runCatching { Bots.snapshot().bots }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { AssistantEntryCache.bot = pickAssistant(it) }
            return@LaunchedEffect
        }
        val mine = runCatching { Bots.snapshot().bots }.getOrNull()
        when {
            mine == null -> onFallback()
            mine.isEmpty() -> onNew()
            else -> { val picked = pickAssistant(mine); AssistantEntryCache.bot = picked; onOpen(picked) }
        }
    }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(450L); showSpinner = true }
    // Same canvas as the assistant screens — no white flash, spinner only
    // if loading actually takes a while.
    Box(Modifier.fillMaxSize().background(W.groupedBg), contentAlignment = Alignment.Center) {
        if (showSpinner) {
            CircularProgressIndicator(color = W.ink, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
    }
}

/** The user's default assistant: the pinned one if any, otherwise the first. */
fun pickAssistant(bots: List<Bot>): Bot = bots.firstOrNull { it.pinned } ?: bots.first()
