package com.qelva.naje

import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * Owner 12/07: exact native port of naje-qv src/components/NajeModelTierSelector.tsx (text tiers).
 * Every value below is read from the TSX / Tailwind classes (mobile breakpoint), see the comments.
 */

val LuCpu: ImageVector by lazy {
    lu("cpu", "M12 20v2", "M12 2v2", "M17 20v2", "M17 2v2", "M2 12h2", "M2 17h2", "M2 7h2", "M20 12h2", "M20 17h2", "M20 7h2", "M7 20v2", "M7 2v2",
        "M6 4h12a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z",
        "M9 8h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z")
}

/** MODEL_TIERS + surface.tier.*.badge (surfaceChrome.ts). */
data class WebTier(val id: String, val label: String, val badgeAr: String, val badgeEn: String, val short: String)
val WEB_TEXT_TIERS = listOf(
    WebTier("lite", "Naje Lite", "فائق السرعة", "Fastest", "Lite"),
    WebTier("core", "Naje Core", "المتوازن (افتراضي)", "Balanced (default)", "Core"),
    WebTier("max", "Naje Max", "تفكير احترافي", "Professional reasoning", "Max"),
    WebTier("ultra", "Naje Ultra", "أقصى استدلال", "Deepest reasoning", "Ultra"),
)

internal object Zn {
    val z50 = Color(0xFFFAFAFA); val z100 = Color(0xFFF4F4F5); val z200 = Color(0xFFE4E4E7); val z300 = Color(0xFFD4D4D8)
    val z400 = Color(0xFFA1A1AA); val z500 = Color(0xFF71717A); val z600 = Color(0xFF52525B); val z700 = Color(0xFF3F3F46)
    val z800 = Color(0xFF27272A); val z900 = Color(0xFF18181B); val z950 = Color(0xFF09090B)
}

/**
 * Trigger: "naje-ink-tool flex items-center gap-1 px-2.5 py-0.5 rounded-xl text-[10px] font-bold bg-transparent
 * border border-zinc-200/85 dark:border-zinc-800/85 text-zinc-800 dark:text-zinc-200"; open → ring-2 zinc-900/20 + border zinc-900.
 * Content: {tier label} + <span font-mono text-[10px] opacity-80>{Low|Medium|High|Max}</span>.
 */
@Composable
fun WebTierChip(tierId: String, thinking: String, open: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dark = IsDark
    val shape = RoundedCornerShape(12.dp)
    val label = WEB_TEXT_TIERS.firstOrNull { it.id == tierId }?.label ?: "Naje Core"
    val fg = if (dark) Zn.z200 else Zn.z800
    val border = when {
        open && dark -> Color.White
        open -> Zn.z900
        dark -> Zn.z800.copy(alpha = .85f)
        else -> Zn.z200.copy(alpha = .85f)
    }
    Row(
        modifier
            .then(if (open) Modifier.border(2.dp, if (dark) Color.White.copy(alpha = .25f) else Zn.z900.copy(alpha = .20f), RoundedCornerShape(14.dp)).padding(2.dp) else Modifier)
            .clip(shape).border(1.dp, border, shape).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = fg, fontSize = 10.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(formatThinkingDepth(thinking), color = fg.copy(alpha = .8f), fontSize = 10.sp, lineHeight = 15.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Opens above the chip; RTL: right edge aligned with the chip, LTR: left edge; 12px viewport margin (updatePosition()). */
private class WebTierPosition(val gapPx: Int, val marginPx: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val rawX = if (!Lang.en) anchorBounds.right - popupContentSize.width else anchorBounds.left
        val x = rawX.coerceIn(marginPx, (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx))
        val above = anchorBounds.top - popupContentSize.height - gapPx
        val y = if (above >= marginPx) above else (anchorBounds.bottom + gapPx)
        return IntOffset(x, y)
    }
}

/** shadow-2xl (0 25px 50px -12px rgba(0,0,0,.25)) + ring-1 ring-black/5. */
private fun Modifier.webMenuSurface(dark: Boolean): Modifier {
    val shape = RoundedCornerShape(16.dp)
    return this.shadow(24.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = .25f), spotColor = Color.Black.copy(alpha = .25f))
        .clip(shape).background(if (dark) Zn.z950 else Color.White)
        .border(1.dp, if (dark) Zn.z800 else Zn.z200.copy(alpha = .9f), shape)
        .padding(6.dp)
}

/**
 * Menu: fixed, width 214, "p-1.5 rounded-2xl shadow-2xl bg-white dark:bg-zinc-950 border border-zinc-200/90 dark:border-zinc-800 gap-1".
 * Side popover «قوة التفكير»: width min(152, max(128, vw-24)), 6px gap beside the menu (RTL: to its left), top = row top − 6.
 */
@Composable
fun WebTierPopup(
    tierId: String,
    thinking: String,
    title: String = if (Lang.en) "Choose the model" else "اختر نموذج المعالجة",
    tiers: List<WebTier> = WEB_TEXT_TIERS,
    onPickTier: (String) -> Unit,
    onPickTierWithThinking: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val dark = IsDark
    val density = LocalDensity.current
    var sideTier by remember { mutableStateOf<String?>(null) }
    val rowTops = remember { mutableStateMapOf<String, Int>() }
    Popup(
        popupPositionProvider = with(density) { WebTierPosition(8.dp.roundToPx(), 12.dp.roundToPx()) },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides (if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.width(214.dp).webMenuSurface(dark), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Header: px-2.5 py-1 border-b zinc-100 / zinc-800/80, text-[11px] font-semibold zinc-500 / zinc-400, Cpu 3.5
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val c = if (dark) Zn.z400 else Zn.z500
                        Icon(LuCpu, null, Modifier.size(14.dp), tint = c)
                        Text(title, color = c, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Zn.z800.copy(alpha = .8f) else Zn.z100))
                }
                // List: flex-col gap-0.5 pt-0.5
                Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    tiers.forEach { t ->
                        val selected = t.id == tierId
                        val sideOpen = sideTier == t.id
                        val rowShape = RoundedCornerShape(12.dp)
                        // row: rounded-xl border flex items-center gap-1 p-1; selected bg-zinc-100/90 border-zinc-900/80 (dark bg-zinc-900 border-zinc-200/80)
                        Row(
                            Modifier.fillMaxWidth()
                                .onGloballyPositioned { rowTops[t.id] = it.positionInParent().y.toInt() }
                                .clip(rowShape)
                                .background(if (selected) (if (dark) Zn.z900 else Zn.z100.copy(alpha = .9f)) else Color.Transparent)
                                .border(1.dp, if (selected) (if (dark) Zn.z200.copy(alpha = .8f) else Zn.z900.copy(alpha = .8f)) else Color.Transparent, rowShape)
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            // label button: flex-1 px-1.5 py-1; label text-xs font-bold; badge text-[10px] zinc-500 mt-0.5; Check 3.5 stroke 2.6
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { onPickTier(t.id) }.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.label, color = if (selected) (if (dark) Color.White else Zn.z950) else (if (dark) Zn.z200 else Zn.z800), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (Lang.en) t.badgeEn else t.badgeAr, color = if (dark) Zn.z400 else Zn.z500, fontSize = 10.sp, lineHeight = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                                }
                                if (selected) Icon(LuCheck, null, Modifier.size(14.dp), tint = if (dark) Color.White else Zn.z900)
                            }
                            // side trigger: w-7 h-7 rounded-lg border; open bg-zinc-900 text-white; else bg-white / zinc-950, border zinc-200/90 / zinc-800, text zinc-600 / zinc-300
                            val sideShape = RoundedCornerShape(8.dp)
                            Box(
                                Modifier.size(28.dp).clip(sideShape)
                                    .background(if (sideOpen) (if (dark) Color.White else Zn.z900) else (if (dark) Zn.z950 else Color.White))
                                    .border(1.dp, if (sideOpen) (if (dark) Color.White else Zn.z900) else (if (dark) Zn.z800 else Zn.z200.copy(alpha = .9f)), sideShape)
                                    .clickable { sideTier = if (sideOpen) null else t.id },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(if (Lang.en) LuChevronRight else LuChevronLeft, if (Lang.en) "${t.label} strength" else "قوة التفكير لنموذج ${t.label}", Modifier.size(14.dp),
                                    tint = if (sideOpen) (if (dark) Zn.z900 else Color.White) else (if (dark) Zn.z300 else Zn.z600))
                            }
                        }
                    }
                }
            }
            sideTier?.let { st ->
                val topPx = ((rowTops[st] ?: 0) - with(density) { 6.dp.roundToPx() }).coerceAtLeast(0)
                val isThisTierSelected = st == tierId
                Column(
                    Modifier.padding(top = with(density) { topPx.toDp() }).width(152.dp).webMenuSurface(dark),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // header: px-2 py-1 border-b, text-[10.5px] font-bold zinc-500; end: font-mono text-[10px] zinc-400 tier short label
                    Column {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (Lang.en) "Strength" else "قوة التفكير", Modifier.weight(1f), color = if (dark) Zn.z400 else Zn.z500, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(WEB_TEXT_TIERS.firstOrNull { it.id == st }?.short ?: st, color = if (dark) Zn.z500 else Zn.z400, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Zn.z800.copy(alpha = .8f) else Zn.z100))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        thinkingOptionsForTier(st).forEach { opt ->
                            val active = if (isThisTierSelected) thinking == opt.id else defaultThinkingForTier(st) == opt.id
                            val shape = RoundedCornerShape(12.dp)
                            // option: px-2.5 py-1.5 rounded-xl border; active bg-zinc-900 text-white shadow-xs; else border-transparent text-zinc-800
                            Row(
                                Modifier.fillMaxWidth()
                                    .then(if (active) Modifier.shadow(1.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = .05f), spotColor = Color.Black.copy(alpha = .05f)) else Modifier)
                                    .clip(shape)
                                    .background(if (active) (if (dark) Color.White else Zn.z900) else Color.Transparent)
                                    .border(1.dp, if (active) (if (dark) Color.White else Zn.z900) else Color.Transparent, shape)
                                    .clickable { onPickTierWithThinking(st, opt.id) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val fg = if (active) (if (dark) Zn.z900 else Color.White) else (if (dark) Zn.z200 else Zn.z800)
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(opt.short, color = fg, fontSize = 11.sp, lineHeight = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(if (Lang.en) opt.en else opt.ar, color = if (active) fg.copy(alpha = .8f) else (if (dark) Zn.z400 else Zn.z500), fontSize = 10.sp, lineHeight = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (active) Icon(LuCheck, null, Modifier.size(12.dp), tint = fg)
                            }
                        }
                    }
                }
            }
        }
    } }
}

val LuBriefcase: ImageVector by lazy { lu("briefcase", "M16 20V4a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16", "M4 6h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z") }
val LuGraduationCap: ImageVector by lazy { lu("graduation-cap", "M21.42 10.922a1 1 0 0 0-.019-1.838L12.83 5.18a2 2 0 0 0-1.66 0L2.6 9.08a1 1 0 0 0 0 1.832l8.57 3.908a2 2 0 0 0 1.66 0z", "M22 10v6", "M6 12.5V16a6 3 0 0 0 12 0v-3.5") }
val LuFolderKanban: ImageVector by lazy { lu("folder-kanban", "M4 20h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.93a2 2 0 0 1-1.66-.9l-.82-1.2A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13c0 1.1.9 2 2 2Z", "M8 10v4", "M12 10v2", "M16 10v6") }

/** One starter for the web mobile grid. */
data class WebStarterItem(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * Web mobile starter grid: "grid grid-cols-2 gap-1.5 max-w-[360px] py-1 px-1"; each button px-2.5 py-1.5 rounded-xl
 * bg-[#f8f8fa]/#131620 border zinc-200/90 shadow-2xs, icon tile w-5 h-5 rounded-md border zinc-200/80 bg-white, icon w-3,
 * label text-[11px] font-medium zinc-700; odd last → max-sm:last:col-span-2 w-[calc(50%-3px)] mx-auto.
 */
@Composable
fun WebStarterGrid(items: List<WebStarterItem>, maxWidth: androidx.compose.ui.unit.Dp = 360.dp, iconTint: Color? = null) {
    val dark = IsDark
    val shape = RoundedCornerShape(12.dp)
    val tileShape = RoundedCornerShape(6.dp)
    @Composable fun card(it: WebStarterItem, m: Modifier) {
        Row(
            m.shadow(1.dp, shape, clip = false, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000)).clip(shape)
                .background(if (dark) Color(0xFF131620) else Color(0xFFF8F8FA))
                .border(1.dp, if (dark) Color(0xE627272A) else Color(0xE6E4E4E7), shape)
                .clickable(onClick = it.onClick).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(20.dp).clip(tileShape).background(if (dark) Color(0xE627272A) else Color.White).border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xCCE4E4E7), tileShape), contentAlignment = Alignment.Center) {
                Icon(it.icon, null, Modifier.size(12.dp), tint = iconTint ?: (if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)))
            }
            Text(it.label, color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46), fontSize = 11.sp, lineHeight = 16.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Column(Modifier.widthIn(max = maxWidth).fillMaxWidth().padding(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(2).forEach { row ->
            if (row.size == 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { card(row[0], Modifier.fillMaxWidth(.5f).padding(horizontal = 1.5.dp)) }
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { card(it, Modifier.weight(1f)) } }
        }
    }
}


/** Website-style thinking preview: last 3–4 words of the live reasoning, shimmering, cross-fading as the stream moves. */
@Composable
fun ThinkingSnippet(raw: String, modifier: Modifier = Modifier) {
    val words = sanitizeReasoningText(raw).replace(Regex("[*#`_>]+"), " ").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val snippet = (if (words.isEmpty()) (if (Lang.en) "Thinking" else "عم يفكّر") else words.takeLast(4).joinToString(" ")) + "…"
    val dark = IsDark
    val base = if (dark) Zn.z500 else Zn.z400
    val hi = if (dark) Zn.z100 else Zn.z800
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "snip").animateFloat(
        0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1600, easing = androidx.compose.animation.core.LinearEasing)), label = "snipT").value
    androidx.compose.animation.AnimatedContent(snippet, modifier.padding(top = 2.dp), transitionSpec = {
        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160))
    }, label = "snipText") { s ->
        val w = 600f
        val x = -w + t * (w * 3)
        Text(s, style = androidx.compose.ui.text.TextStyle(brush = androidx.compose.ui.graphics.Brush.linearGradient(listOf(base, hi, base), start = androidx.compose.ui.geometry.Offset(x, 0f), end = androidx.compose.ui.geometry.Offset(x + w, 0f))),
            fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
