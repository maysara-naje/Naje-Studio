package com.qelva.naje

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription

import android.content.Context
import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/** Per-thread active black-bubble action bar key: tapping another bubble or the thread background clears it. */
val LocalActiveBubbleBar = compositionLocalOf<MutableState<Any?>?> { null }
/** Footer (action bar) a bubble renders INSIDE itself; provided by the tap wrapper, read by the black bubble. */
val LocalBubbleFooter = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** Standard black rounded assistant bubble used ONLY in Build, Agent, Brand, Bot, and CV chats. */
val BlackBubbleShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
val BlackBubbleBg = Color(0xFF09090B)
val BlackBubbleDarkBorder = Color(0x2EFFFFFF)

/**
 * Tap-revealed action bar (copy, like, dislike, share, ⋮) rendered OUTSIDE and BELOW a black assistant bubble.
 */
@Composable
fun BlackBubbleActionBar(
    visible: Boolean,
    copyText: String,
    voted: String? = null,
    onVote: ((String) -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    moreMenu: (@Composable (open: Boolean, onDismiss: () -> Unit) -> Unit)? = null,
    extraItems: List<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>> = emptyList(),
    cost: Double? = null,
    tokensIn: Int? = null,
    tokensOut: Int? = null,
    onDismissBar: () -> Unit = {},
    inside: Boolean = false,
) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val en = Lang.en
    val ic = if (inside) Color.White.copy(alpha = .72f) else W.icon
    val icOn = if (inside) Color.White else W.ink
    var copied by remember { mutableStateOf(false) }
    var localVote by remember { mutableStateOf(voted) }
    val effVote = voted ?: localVote
    var more by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { kotlinx.coroutines.delay(1600); copied = false } }
    LaunchedEffect(visible) { if (!visible) more = false }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180, easing = MotionEaseOut)) + expandVertically(tween(200, easing = MotionEaseOut)),
        exit = fadeOut(tween(140, easing = MotionEaseOut)) + shrinkVertically(tween(160, easing = MotionEaseOut)),
    ) {
        Box(Modifier.padding(top = if (inside) 6.dp else 8.dp)) {
            Row(
                Modifier
                    .then(if (inside) Modifier else Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (IsDark) Color(0xFF18181B) else Color(0xFFF4F4F5))
                        .border(1.dp, if (IsDark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(14.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp)),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WIconBtn(
                    if (copied) LuCheck else LuCopy,
                    if (en) "Copy" else "نسخ",
                    tint = if (copied) W.emerald else ic,
                ) {
                    clip.setText(AnnotatedString(copyText))
                    copied = true
                    android.widget.Toast.makeText(ctx, if (en) "Copied" else "تم النسخ", android.widget.Toast.LENGTH_SHORT).show()
                }
                WIconBtn(
                    LuThumbsUp,
                    if (en) "Helpful" else "مفيد",
                    active = effVote == "up",
                    tint = if (effVote == "up") icOn else ic,
                ) {
                    localVote = if (effVote == "up") null else "up"
                    onVote?.invoke("up")
                }
                WIconBtn(
                    LuThumbsDown,
                    if (en) "Not helpful" else "غير مفيد",
                    active = effVote == "down",
                    tint = if (effVote == "down") icOn else ic,
                ) {
                    localVote = if (effVote == "down") null else "down"
                    onVote?.invoke("down")
                }
                WIconBtn(
                    LuShare2,
                    if (en) "Share" else "مشاركة",
                    tint = ic,
                ) {
                    if (onShare != null) onShare()
                    else ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, copyText), if (en) "Share" else "مشاركة"))
                    onDismissBar()
                }
                WIconBtn(
                    LuEllipsisVertical,
                    if (en) "More" else "المزيد",
                    tint = ic,
                    active = more,
                ) { more = true }
            }
            if (moreMenu != null) {
                moreMenu(more) { more = false }
            } else {
                MsgMoreMenu(
                    open = more,
                    dismiss = { more = false },
                    onBranch = null,
                    onRetry = null,
                    onSearch = null,
                    cost = cost,
                    balance = LiveBalance.value,
                    tokensIn = tokensIn,
                    tokensOut = tokensOut,
                    fav = null,
                    onFav = {},
                    extra = extraItems,
                )
            }
        }
    }
}

/** Per-message reactions + marks, persisted locally (and on the Firestore message when it has a remote id). */
object Reactions {
    val map: SnapshotStateMap<Long, String> = mutableStateMapOf(); val marks = mutableStateMapOf<Long, Boolean>()
    val byNaje: SnapshotStateMap<Long, Boolean> = mutableStateMapOf()
    private var loaded = false
    fun load(ctx: Context) { if (loaded) return; loaded = true
        runCatching { val o = JSONObject(ctx.getSharedPreferences("naje", 0).getString("reactions", "{}")!!); o.keys().forEach { map[it.toLong()] = o.getString(it) } } }
    fun set(ctx: Context, m: Msg, e: String?, fromNaje: Boolean = false) {
        if (e == null || (map[m.id] == e && !fromNaje)) { map.remove(m.id); byNaje.remove(m.id) }
        else { map[m.id] = e; if (fromNaje) byNaje[m.id] = true else byNaje.remove(m.id) }
        ctx.getSharedPreferences("naje", 0).edit().putString("reactions", JSONObject(map.mapKeys { it.key.toString() }).toString()).apply()
        m.remoteId?.let { id -> kotlinx.coroutines.MainScope().launch { runCatching {
            Backend.fsPatch("messages", id, JSONObject().put("reaction", map[m.id] ?: "").apply { if (fromNaje && map[m.id] != null) put("reactedBy", "naje") })
        } } }
    }
}
private var sheetShown = false
val REACTIONS = listOf("👍", "❤️", "😂", "😮", "🎉", "👎")

private val EMOJI_PICKER_GROUPS: List<Pair<Pair<String, String>, List<String>>> = listOf(
    ("مشاعر" to "Smileys") to listOf("😀", "😃", "😄", "😁", "😆", "🥹", "😂", "🤣", "😊", "😍", "🥰", "😘", "😎", "🤩", "🥳", "🤔", "🤨", "😮", "😲", "🤯", "🥺", "😢", "😭", "😤", "😡", "🤗", "🤭", "🤫", "🫡", "🫠"),
    ("تفاعل وأيادي" to "Gestures") to listOf("👍", "👎", "👏", "🙌", "🫶", "🤝", "🙏", "💪", "👌", "✌️", "🤞", "🫡", "👋", "🤙", "☝️", "👀", "🧠", "⚡"),
    ("قلوب ورموز" to "Hearts & Symbols") to listOf("❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "❤️‍🔥", "💖", "💯", "✅", "⭐", "🌟", "✨", "🔥", "🎯", "🏆", "🥇", "💎"),
    ("أفكار واحتفال" to "Ideas & Party") to listOf("🎉", "🎊", "🚀", "💡", "📌", "📝", "📚", "💻", "🎨", "🎵", "☕", "🌙", "☀️", "🌈", "🌸", "🌿", "🦁", "🕊️"),
)

/** Extracts the first Unicode grapheme cluster (supports ZWJ sequences, flags, skin-tone modifiers). */
fun firstEmojiGrapheme(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val it = java.text.BreakIterator.getCharacterInstance()
    it.setText(trimmed)
    val start = it.first()
    val end = it.next()
    if (start == java.text.BreakIterator.DONE || end == java.text.BreakIterator.DONE) return null
    val g = trimmed.substring(start, end).trim()
    return g.takeIf { it.isNotEmpty() && it.none { c -> c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' } }
}

/** Bottom sheet shown when tapping a reaction pill: "تفاعل ناجي على رسالتك بـ <emoji>". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReactionInfoSheet(
    emoji: String,
    isNajeOnUser: Boolean,
    onChangeEmoji: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val en = Lang.en
    val title = if (isNajeOnUser) {
        if (en) "NAJE reacted to your message with $emoji" else "تفاعل ناجي على رسالتك بـ $emoji"
    } else {
        if (en) "Reaction: $emoji" else "التفاعل على الرسالة بـ $emoji"
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Tw.surface900,
        dragHandle = { NajeGrabber() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(if (IsDark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                    .border(1.dp, Tw.border90, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(emoji, fontSize = 34.sp)
            }
            Text(
                text = title,
                color = Tw.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (isNajeOnUser) {
                Text(
                    text = if (en) "NAJE adds quick emoji reactions to follow your conversation naturally." else "ناجي بيتفاعل مع رسائلك بالإيموجي بشكل تلقائي وطبيعي.",
                    color = Tw.muted,
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onChangeEmoji != null) {
                    OutlinedButton(
                        onClick = { onDismiss(); onChangeEmoji() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (en) "Change emoji" else "تغيير الإيموجي", color = Tw.ink, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (onRemove != null) {
                    OutlinedButton(
                        onClick = { onRemove(); onDismiss() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (en) "Remove" else "إزالة", color = W.rose, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Full Unicode emoji picker sheet: rich categorized emojis + free keyboard input accepting ANY Unicode emoji. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable fun FullEmojiPickerSheet(
    current: String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val en = Lang.en
    var custom by remember { mutableStateOf("") }
    val parsedCustom = remember(custom) { firstEmojiGrapheme(custom) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Tw.surface900,
        dragHandle = { NajeGrabber() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (en) "Choose any emoji" else "اختر أي إيموجي",
                color = Tw.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it.take(16) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    placeholder = { Text(if (en) "Type any emoji from keyboard…" else "اكتب أي إيموجي من لوحة المفاتيح…", fontSize = 13.sp) },
                )
                Button(
                    onClick = { parsedCustom?.let { onPick(it); onDismiss() } },
                    enabled = parsedCustom != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                ) {
                    Text(parsedCustom ?: (if (en) "Use" else "اختيار"), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EMOJI_PICKER_GROUPS.forEach { (titles, emojis) ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (en) titles.second else titles.first,
                            color = Tw.muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            emojis.forEach { e ->
                                val selected = current == e
                                Box(
                                    Modifier
                                        .size(42.dp)
                                        .pressScale(.88f)
                                        .clip(CircleShape)
                                        .background(if (selected) Tw.ink.copy(alpha = .12f) else Color.Transparent)
                                        .border(if (selected) 1.dp else 0.dp, if (selected) Tw.ink else Color.Transparent, CircleShape)
                                        .clickable { onPick(e); onDismiss() },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(e, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
// Naje's own reactions are model-chosen by the shared chat engine (Converse.turn → Naje Lite) and chat_route.

/** Message chrome: swipe-to-reply (direction-aware, haptic at threshold, spring back), long-press sheet, reaction chip, highlight. */
@OptIn(ExperimentalFoundationApi::class)
@Composable fun MessageShell(m: Msg, highlighted: Boolean, onReply: (Msg) -> Unit, onQuoteTap: (Long) -> Unit, onRegenerate: (() -> Unit)?, onEdit: (() -> Unit)?, tapBar: Boolean = false, onAssistantTap: (() -> Unit)? = null, content: @Composable () -> Unit) {
    var bar by remember { mutableStateOf(false) }; var react by remember { mutableStateOf(false) }
    val ctx = LocalContext.current; val hap = LocalHapticFeedback.current; val scope = rememberCoroutineScope(); LaunchedEffect(Unit) { Reactions.load(ctx) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl; val dens = LocalDensity.current
    val off = remember { Animatable(0f) }; val th = with(dens) { 140.dp.toPx() }; val deadzone = with(dens) { 34.dp.toPx() } // OWNER-EDITS-1206 #24: less sensitive reply swipe
    var armed by remember { mutableStateOf(false) }; var rawDrag by remember { mutableFloatStateOf(0f) }
    var reactionInfoEmoji by remember { mutableStateOf<String?>(null) }
    var emojiPickerOpen by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(PreviewFlags.screen == "react" && m.role == "assistant" && m.text.isNotBlank() && !sheetShown.also { if (PreviewFlags.screen == "react" && m.role == "assistant") sheetShown = true }) }; var select by remember { mutableStateOf(false) }; var showTime by remember { mutableStateOf(false) }; var report by remember { mutableStateOf(false) }
    val flash by animateFloatAsState(if (highlighted) 1f else 0f, tween(if (highlighted) 120 else 900), label = "hl")
    val user = m.role == "user"
    Box(Modifier.fillMaxWidth().background(Tw.ink.copy(alpha = .06f * flash), RoundedCornerShape(16.dp))) {
        // reply arrow revealed from the reading-start edge
        val p = (abs(off.value) / th).coerceIn(0f, 1f)
        Icon(Icons.AutoMirrored.Outlined.Reply, null, tint = Tw.ink, modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(22.dp).alpha(p).scale(.6f + .4f * p + if (armed) .15f else 0f))
        Column(Modifier.fillMaxWidth().offset { IntOffset(off.value.roundToInt(), 0) }
            .pointerInput(m.id) { detectHorizontalDragGestures(
                onDragStart = { rawDrag = 0f },
                onDragEnd = { if (armed) onReply(m); armed = false; rawDrag = 0f; scope.launch { off.animateTo(0f, spring(.55f, Spring.StiffnessMedium)) } },
                onDragCancel = { armed = false; rawDrag = 0f; scope.launch { off.animateTo(0f, spring(.55f)) } }) { ch, d ->
                // physical drag towards the reading direction (right in LTR, left in RTL) — raised ~2x threshold + deadzone to prevent accidental triggers
                val dir = if (rtl) -1f else 1f
                rawDrag += d
                val effective = rawDrag * dir
                if (effective <= deadzone) {
                    if (off.value != 0f) scope.launch { off.snapTo(0f) }
                    armed = false
                    return@detectHorizontalDragGestures
                }
                val nv = (((effective - deadzone) * 0.72f) * dir).coerceIn(-th * 1.25f, th * 1.25f)
                ch.consume(); scope.launch { off.snapTo(nv) }
                val now = abs(nv) >= th; if (now && !armed) hap.performHapticFeedback(HapticFeedbackType.LongPress); armed = now } }
            .combinedClickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null,
                // Short tap or long-press on a user message shows Copy / Edit icons nearby. Long press also opens the emoji picker.
                onClick = {
                    if (!user && onAssistantTap != null) onAssistantTap()
                    else if (user || tapBar) bar = !bar
                    else showTime = !showTime
                },
                onLongClick = {
                    hap.performHapticFeedback(HapticFeedbackType.LongPress)
                    react = true
                    if (user) bar = true
                }),
            ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (user) Alignment.End else Alignment.Start) {
            AnimatedVisibility(showTime, enter = fadeIn(tween(200, easing = MotionEaseOut)) + expandVertically(tween(200, easing = MotionEaseOut)), exit = fadeOut(tween(160, easing = MotionEaseOut)) + shrinkVertically(tween(160, easing = MotionEaseOut))) { Text(fmtTime(m.at), color = Tw.muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp, start = 4.dp, end = 4.dp)) }
            m.quote?.let { q -> Row(Modifier.padding(bottom = 4.dp).clip(RoundedCornerShape(10.dp)).clickable { m.quoteId?.let(onQuoteTap) }.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.Reply, null, tint = Tw.muted, modifier = Modifier.size(14.dp))
                Box(Modifier.padding(horizontal = 6.dp).width(2.dp).height(14.dp).background(Tw.muted))
                Text(q.replace('\n', ' '), color = Tw.muted, fontSize = 12.sp, maxLines = 1, modifier = Modifier.widthIn(max = 240.dp)) } }
            Box {
                CompositionLocalProvider(LocalProseSelectable provides false) { content() }
                if (react) androidx.compose.ui.window.Popup(alignment = if (user) Alignment.TopEnd else Alignment.TopStart, offset = IntOffset(0, with(dens) { -56.dp.roundToPx() }),
                    onDismissRequest = { react = false }, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
                    Row(Modifier.shadow(10.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Tw.surface900).border(1.dp, Tw.border90, RoundedCornerShape(24.dp)).padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        REACTIONS.forEach { e -> val on = Reactions.map[m.id] == e
                            Box(Modifier.size(38.dp).pressScale(.85f).clip(CircleShape).background(if (on) Tw.ink.copy(alpha = .08f) else Color.Transparent).clickable { Reactions.set(ctx, m, if (on) null else e); react = false }, contentAlignment = Alignment.Center) { Text(e, fontSize = 21.sp) } }
                        Box(Modifier.size(38.dp).clip(CircleShape).clickable { react = false; emojiPickerOpen = true }, contentAlignment = Alignment.Center) { Icon(LuPlus, if (Lang.en) "More emojis" else "المزيد من الإيموجي", Modifier.size(18.dp), tint = Tw.ink) }
                        Box(Modifier.size(38.dp).clip(CircleShape).clickable { react = false; sheet = true }, contentAlignment = Alignment.Center) { Text("⋯", fontSize = 20.sp, color = Tw.muted) }
                    }
                }
            }
            AnimatedVisibility(bar, enter = fadeIn(tween(200, easing = MotionEaseOut)) + androidx.compose.animation.expandVertically(tween(220, easing = MotionEaseOut)), exit = fadeOut(tween(160, easing = MotionEaseOut)) + androidx.compose.animation.shrinkVertically(tween(180, easing = MotionEaseOut))) {
                val clip = LocalClipboardManager.current
                @Composable fun chip(ic: androidx.compose.ui.graphics.vector.ImageVector, l: String, go: () -> Unit) =
                    Row(Modifier.padding(top = 6.dp).pressScale(.97f).clip(RoundedCornerShape(12.dp)).background(Tw.surface900).border(1.dp, Tw.border90, RoundedCornerShape(12.dp)).clickable { go(); bar = false }.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(ic, null, tint = Tw.ink, modifier = Modifier.size(15.dp)); Text(l, color = Tw.ink, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp)) }
                @Composable fun iconBtn(ic: androidx.compose.ui.graphics.vector.ImageVector, l: String, go: () -> Unit) =
                    Box(Modifier.padding(top = 6.dp).size(32.dp).pressScale(.92f).clip(RoundedCornerShape(10.dp)).background(Tw.surface900).border(1.dp, Tw.border90, RoundedCornerShape(10.dp)).clickable { go(); bar = false }.semantics { contentDescription = l }, contentAlignment = Alignment.Center) {
                        Icon(ic, l, tint = Tw.ink, modifier = Modifier.size(16.dp)) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (user) {
                        onEdit?.let { iconBtn(Icons.Outlined.Edit, if (Lang.en) "Edit" else "تعديل", it) }
                        iconBtn(Icons.Outlined.ContentCopy, if (Lang.en) "Copy" else "نسخ") { clip.setText(AnnotatedString(m.text)); android.widget.Toast.makeText(ctx, if (Lang.en) "Copied" else "انتسخ", android.widget.Toast.LENGTH_SHORT).show() }
                    } else {
                        chip(Icons.Outlined.ContentCopy, if (Lang.en) "Copy" else "نسخ") { clip.setText(AnnotatedString(m.text)); android.widget.Toast.makeText(ctx, if (Lang.en) "Copied" else "انتسخ", android.widget.Toast.LENGTH_SHORT).show() }
                        chip(Icons.Outlined.Share, if (Lang.en) "Share" else "مشاركة") { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m.text), null)) }
                        onRegenerate?.let { chip(Icons.Outlined.Refresh, if (Lang.en) "Retry" else "إعادة", it) }
                        chip(Icons.AutoMirrored.Outlined.Reply, tr(R.string.ix_reply)) { onReply(m) }
                    }
                }
            }
            }
            val r = Reactions.map[m.id]
            // Absolute left of the screen even in RTL — Alignment.Start would mirror under RTL.
            AnimatedVisibility(r != null || Reactions.marks[m.id] == true, enter = scaleIn(spring(.62f, 420f), initialScale = .55f) + fadeIn(androidx.compose.animation.core.tween(160, easing = MotionEaseOut)), exit = scaleOut(targetScale = .7f) + fadeOut(tween(140, easing = MotionEaseOut))) {
                // Force physical left even under RTL (Alignment.Start / Arrangement.Start would flip).
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.CenterVertically) {
                        r?.let { e -> Text(e, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Tw.surface900).border(1.dp, Tw.border90, RoundedCornerShape(12.dp)).clickable { reactionInfoEmoji = e }.padding(horizontal = 8.dp, vertical = 2.dp)) }
                        if (Reactions.marks[m.id] == true) Icon(Icons.Outlined.Bookmark, null, tint = Tw.ink, modifier = Modifier.size(16.dp).padding(start = 6.dp))
                    }
                }
            }
            }
    }
    reactionInfoEmoji?.let { e ->
        ReactionInfoSheet(
            emoji = e,
            isNajeOnUser = user || Reactions.byNaje[m.id] == true,
            onChangeEmoji = { emojiPickerOpen = true },
            onRemove = { Reactions.set(ctx, m, null) },
            onDismiss = { reactionInfoEmoji = null },
        )
    }
    if (emojiPickerOpen) {
        FullEmojiPickerSheet(
            current = Reactions.map[m.id],
            onPick = { e -> Reactions.set(ctx, m, e) },
            onDismiss = { emojiPickerOpen = false },
        )
    }
    if (sheet) MsgSheet(m, { sheet = false }, { onReply(m) }, { select = true }, onRegenerate, onEdit, onMoreEmojis = { sheet = false; emojiPickerOpen = true }, onReport = { report = true })
    if (select) QuoteSelectDialog(m.text, onDismiss = { select = false }) { QuoteBus.request(it); select = false }
    if (report) ReportSheet(chatId = CurrentChat.id?.takeIf { it.isNotBlank() }, messageId = m.remoteId ?: m.id.toString(), dismiss = { report = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun MsgSheet(m: Msg, dismiss: () -> Unit, reply: () -> Unit, select: () -> Unit, regen: (() -> Unit)?, edit: (() -> Unit)?, onMoreEmojis: () -> Unit = {}, onReport: (() -> Unit)? = null) {
    val ctx = LocalContext.current; val clip = LocalClipboardManager.current
    ModalBottomSheet(dismiss, containerColor = Tw.surface900, dragHandle = { NajeGrabber() }) { Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
        Text(fmtTime(m.at), color = Tw.muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            REACTIONS.forEach { e -> val on = Reactions.map[m.id] == e
                Box(Modifier.size(40.dp).pressScale(.85f).clip(CircleShape).background(if (on) Tw.ink.copy(alpha = .08f) else Tw.surface900).border(1.dp, if (on) Tw.ink else Tw.border90, CircleShape).clickable { Reactions.set(ctx, m, e); dismiss() }, contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) } }
            Box(Modifier.size(40.dp).pressScale(.85f).clip(CircleShape).background(Tw.surface900).border(1.dp, Tw.border90, CircleShape).clickable(onClick = onMoreEmojis), contentAlignment = Alignment.Center) { Icon(LuPlus, if (Lang.en) "Any emoji" else "أي إيموجي", Modifier.size(18.dp), tint = Tw.ink) }
        }
        @Composable fun act(ic: androidx.compose.ui.graphics.vector.ImageVector, l: String, lead: Boolean = false, go: () -> Unit) {
            if (!lead) NajeDivider()
            Row(Modifier.fillMaxWidth().clickable { go(); dismiss() }.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(ic, null, tint = Tw.ink, modifier = Modifier.size(20.dp))
                Text(l, color = Tw.ink, fontSize = 16.sp, modifier = Modifier.padding(start = 14.dp))
            }
        }
        Column(Modifier.padding(top = 14.dp).clip(RoundedCornerShape(16.dp)).background(Tw.surface900).border(1.dp, Tw.border90, RoundedCornerShape(16.dp))) {
            act(Icons.AutoMirrored.Outlined.Reply, tr(R.string.ix_reply), lead = true, go = reply)
            if (m.role == "user") edit?.let { act(Icons.Outlined.Edit, tr(R.string.s_2b6ec16b), go = it) }
            act(Icons.Outlined.ContentCopy, tr(R.string.ix_copy)) { clip.setText(AnnotatedString(m.text)) }
            act(Icons.Outlined.TextFields, tr(R.string.ix_select), go = select)
            regen?.let { act(Icons.Outlined.Refresh, tr(R.string.s_cfb84c6a), go = it) }
            if (m.role != "user") edit?.let { act(Icons.Outlined.Edit, tr(R.string.s_2b6ec16b), go = it) }
            act(Icons.Outlined.Share, tr(R.string.s_81a50c9d)) { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m.text), null)) }
            act(if (Reactions.marks[m.id] == true) Icons.Outlined.BookmarkRemove else Icons.Outlined.BookmarkBorder, tr(if (Reactions.marks[m.id] == true) R.string.ix_unmark else R.string.ix_mark)) { Reactions.marks[m.id] = Reactions.marks[m.id] != true }
            if (m.role == "assistant") onReport?.let { act(Icons.Outlined.Flag, tr(R.string.cp_report), go = it) }
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Tw.surface900).border(1.dp, Tw.border90, RoundedCornerShape(16.dp))) {
            act(Icons.Outlined.Tag, tr(R.string.ix_copy_id), lead = true) { clip.setText(AnnotatedString(m.remoteId ?: m.id.toString())) }
        }
    } }
}

/** Drop [target] and every message after it from [msgs]. Returns the removed list (for remote delete). */
fun removeFromAndAfter(msgs: MutableList<Msg>, target: Msg): List<Msg> {
    val i = msgs.indexOfFirst { it.id == target.id }
    if (i < 0) return emptyList()
    val dropped = msgs.subList(i, msgs.size).toList()
    while (msgs.size > i) msgs.removeAt(msgs.size - 1)
    return dropped
}

/** Delete persisted message docs when a remote id exists (`messages` collection via fsDelete). */
suspend fun deleteRemoteMessages(dropped: List<Msg>) {
    dropped.mapNotNull { it.remoteId?.takeIf { id -> id.isNotBlank() } }.forEach { id ->
        runCatching { Backend.fsDelete("messages", id) }
    }
}

/** Reply preview above the composer. */
/** Undo / cancel sits above the box while editing; it restores the previous composer text and exits edit mode without deleting messages. */
@Composable fun EditUndoChip(visible: Boolean, onUndo: () -> Unit) = AnimatedVisibility(visible, enter = expandVertically(spring(.8f)) + fadeIn(tween(240, easing = MotionEaseOut)), exit = shrinkVertically(tween(200, easing = MotionEaseOut)) + fadeOut(tween(180, easing = MotionEaseOut))) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (Lang.en) "Editing this message will delete all following messages" else "تعديل هذه الرسالة سيؤدي لحذف كل الرسائل التالية",
            color = Tw.muted,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Row(Modifier.pressScale(.97f).clip(RoundedCornerShape(999.dp)).background(Tw.surface900).border(1.dp, Tw.border90, RoundedCornerShape(999.dp)).clickable(onClick = onUndo).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = Tw.ink, modifier = Modifier.size(16.dp))
            Text(if (Lang.en) "Undo edit" else "تراجع عن التعديل", color = Tw.ink, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Deprecated("Use EditUndoChip(visible, onUndo)", level = DeprecationLevel.HIDDEN)
@Composable fun EditUndoChip(snapshot: List<Msg>?, onUndo: () -> Unit) = EditUndoChip(snapshot != null, onUndo)

@Composable fun QuoteBar(q: Msg?, dismiss: () -> Unit) = AnimatedVisibility(q != null, enter = expandVertically(spring(.8f)) + fadeIn(tween(240, easing = MotionEaseOut)), exit = shrinkVertically(tween(200, easing = MotionEaseOut)) + fadeOut(tween(180, easing = MotionEaseOut))) {
    val last = remember { mutableStateOf(q) }; if (q != null) last.value = q; val m = last.value ?: return@AnimatedVisibility
    val drag = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).graphicsLayer { translationY = drag.floatValue.coerceAtLeast(0f); alpha = 1f - (drag.floatValue / 120f).coerceIn(0f, .6f) }
        .pointerInput(Unit) { detectVerticalDragGestures(onDragEnd = { if (drag.floatValue > 48f) dismiss(); drag.floatValue = 0f }, onVerticalDrag = { _, dy -> drag.floatValue = (drag.floatValue + dy).coerceAtLeast(0f) }) }
        .clip(RoundedCornerShape(12.dp)).background(Tw.well).border(1.dp, Tw.border90, RoundedCornerShape(12.dp)).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(34.dp).background(Tw.ink, RoundedCornerShape(2.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(tr(R.string.ix_reply_to) + " " + if (m.role == "user") tr(R.string.ix_you) else tr(R.string.ix_naje), color = Tw.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(m.text.ifBlank { m.media.firstOrNull() ?: "" }.replace('\n', ' '), color = Tw.muted, fontSize = 13.sp, maxLines = 1) }
        IconButton(dismiss, Modifier.size(48.dp)) { Icon(Icons.Outlined.Close, tr(R.string.s_eed790a8), tint = Tw.muted, modifier = Modifier.size(18.dp)) } }
}

/** Live status line: the real server activity, typed in and erased when it changes. */
@Composable fun LiveStatus(label: String, queued: List<String>) = Column {
    val still = LocalStill.current
    var shown by remember { mutableStateOf(if (still) label else "") }
    LaunchedEffect(label) { if (still) { shown = label; return@LaunchedEffect }
        while (shown.isNotEmpty() && !label.startsWith(shown)) { shown = shown.dropLast(1); kotlinx.coroutines.delay(12) }
        while (shown.length < label.length) { shown = label.take(shown.length + 1); kotlinx.coroutines.delay(22) } }
    // Quiet elapsed counter: appears only after 4s, so quick answers stay clean; long runs show they are alive.
    var secs by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { if (!still) while (true) { kotlinx.coroutines.delay(1000); secs++ } }
    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.breathe()) { NajeThinking(26.dp) }; Text(shown, color = Tw.muted, fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp).semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }); InkCaret(blinking = !LocalStill.current)
        if (secs >= 4) Text(if (secs < 60) "${secs}s" else "${secs / 60}m ${secs % 60}s", color = Tw.muted.copy(alpha = .6f), fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, modifier = Modifier.padding(start = 8.dp)) }
    queued.forEach { q -> Row(Modifier.padding(top = 8.dp, start = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Schedule, null, tint = Tw.muted, modifier = Modifier.size(14.dp))
        Text(tr(R.string.ix_queued) + " «" + q.take(60) + "»", color = Tw.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp)) } }
}

/** Steer queue lines (shown under the web thinking row). */
@Composable fun LiveStatusQueued(queued: List<String>) = Column { queued.forEach { q -> Row(Modifier.padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.Outlined.Schedule, null, tint = Tw.muted, modifier = Modifier.size(14.dp))
    Text(tr(R.string.ix_queued) + " «" + q.take(60) + "»", color = Tw.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp)) } } }

/** Floating jump-to-latest. */
@Composable fun BoxScope.JumpDown(visible: Boolean, unread: Int = 0, go: () -> Unit) = AnimatedVisibility(visible, Modifier.align(Alignment.BottomEnd).padding(16.dp), enter = scaleIn(spring(.6f)) + fadeIn(tween(200, easing = MotionEaseOut)), exit = scaleOut(tween(160, easing = MotionEaseOut)) + fadeOut(tween(160, easing = MotionEaseOut))) {
    Box { Box(Modifier.size(48.dp).pressScale(.95f).clip(CircleShape).background(Tw.surface900).border(1.dp, Tw.border90, CircleShape).clickable { go() }, contentAlignment = Alignment.Center) { Icon(Icons.Outlined.ArrowDownward, if (Lang.en) "Jump to latest" else "انزل لآخر رسالة", tint = Tw.ink, modifier = Modifier.size(20.dp)) }
        if (unread > 0) androidx.compose.material3.Text(if (unread > 9) "9+" else "$unread", Modifier.align(Alignment.TopEnd).clip(CircleShape).background(Tw.ink).padding(horizontal = 6.dp, vertical = 1.dp), color = Tw.inkInverse, fontSize = 10.sp) } }


/** Local midnight, not UTC. offsetDays is calendar days (so a timezone like Asia/Hebron does not split "today" at 02:00). */
fun startOfLocalDay(offsetDays: Int = 0): Long = java.util.Calendar.getInstance().apply {
    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    if (offsetDays != 0) add(java.util.Calendar.DATE, offsetDays)
}.timeInMillis

/** DETAILS §78: day separators for the thread. */
fun dayLabel(at: Long): String {
    val cal = java.util.Calendar.getInstance()
    val today = cal.clone() as java.util.Calendar
    today.set(java.util.Calendar.HOUR_OF_DAY, 0); today.set(java.util.Calendar.MINUTE, 0); today.set(java.util.Calendar.SECOND, 0); today.set(java.util.Calendar.MILLISECOND, 0)
    val that = java.util.Calendar.getInstance().apply { timeInMillis = at }
    that.set(java.util.Calendar.HOUR_OF_DAY, 0); that.set(java.util.Calendar.MINUTE, 0); that.set(java.util.Calendar.SECOND, 0); that.set(java.util.Calendar.MILLISECOND, 0)
    val diff = ((today.timeInMillis - that.timeInMillis) / 86_400_000L).toInt()
    return when (diff) {
        0 -> if (Lang.en) "Today" else "اليوم"
        1 -> if (Lang.en) "Yesterday" else "أمس"
        // DETAILS #198 — device locale month names; #194 Latin digits
        else -> keepLatn(java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(java.util.Date(at)))
    }
}
