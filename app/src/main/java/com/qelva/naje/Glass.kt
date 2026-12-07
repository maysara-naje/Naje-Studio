package com.qelva.naje

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sub-surface variants for [Modifier.najeGlass] matching `index.css`:
 * - [BASE]: `.naje-reply-glass` frosted card
 * - [BAR]: `.naje-reply-glass-bar` header/footer sub-bar
 * - [WELL]: `.naje-reply-glass-well` recessed chip/pill/tray
 * - [INPUT]: `.naje-reply-glass-input` composer/form input well
 * - [STATS_CARD]: `.purple-glass-card` (`var(--naje-card)`, `1.5px` `var(--naje-line)`, dark `0 12px 32px -8px rgba(0,0,0,0.45)`)
 * - [STATS]: `.purple-glass-stats` (`var(--naje-card)`, `1.5px` `var(--naje-line)`)
 * - [NOTIFICATIONS_PANEL]: `.naje-notifications-panel` (`#ffffff` / `#18181b`, `1.5px` `#e4e4e7` / `#27272a`, blur `24px`, panel shadow)
 */
enum class NajeGlassVariant { BASE, BAR, WELL, INPUT, STATS_CARD, STATS, NOTIFICATIONS_PANEL }

/**
 * v2 glass & `.naje-reply-glass` / `@utility naje-glass-card(-lg)` / `.purple-glass-card` system (index.css).
 * Fill stays translucent so the canvas shows through; the 1px top inset specular highlight, hairline
 * border, and layered outer shadow separate glass cards from the canvas beneath them.
 */
object Glass {
    // Exact `.naje-reply-glass` rgba values (index.css lines 288–308).
    val fill @Composable get() = if (IsDark) Color(0xB813151C) else Color(0xC7FFFFFF)
    val edge @Composable get() = if (IsDark) Color(0x18FFFFFF) else Color(0xE0E4E4E7)
    val insetHighlight @Composable get() = if (IsDark) Color(0x11FFFFFF) else Color(0xEBFFFFFF)
    val rim @Composable get(): Brush = if (IsDark)
        Brush.linearGradient(listOf(Color.White.copy(alpha = .14f), Color(0x18FFFFFF)))
    else
        Brush.linearGradient(listOf(Color(0xEBFFFFFF), Color(0xE0E4E4E7)))

    // `@utility naje-glass-card` & `@utility naje-glass-card-lg` (index.css lines 217–223, 279–285).
    val cardFill @Composable get() = if (IsDark) Color(0xE618181B) else Color.White
    val cardEdge @Composable get() = if (IsDark) Color(0x14FFFFFF) else Color(0xE6E4E4E7)
    val cardLgFill @Composable get() = if (IsDark) Color(0xF218181B) else Color(0xF2FFFFFF)
    val cardLgEdge @Composable get() = if (IsDark) Color(0x1AFFFFFF) else Color(0xE6E4E4E7)

    // `.naje-reply-glass-bar`, `-well`, `-input` sub-surfaces (index.css lines 310–338).
    val replyBarFill @Composable get() = if (IsDark) Color(0x09FFFFFF) else Color(0xADF4F5F8)
    val replyBarEdge @Composable get() = if (IsDark) Color(0x14FFFFFF) else Color(0xC7E4E4E7)
    val replyWellFill @Composable get() = if (IsDark) Color(0x0BFFFFFF) else Color(0xA6F4F5F8)
    val replyWellEdge @Composable get() = if (IsDark) Color(0x16FFFFFF) else Color(0xD9E4E4E7)
    val replyInputFill @Composable get() = if (IsDark) Color(0x9E0C0D12) else Color(0xD1FFFFFF)
    val replyInputEdge @Composable get() = if (IsDark) Color(0x1CFFFFFF) else Color(0xE6E4E4E7)
    val replySubInset @Composable get() = if (IsDark) Color(0x0DFFFFFF) else Color(0xB8FFFFFF)

    // `.purple-glass-card` & `.purple-glass-stats` (index.css lines 196–215).
    val statsCardFill @Composable get() = RoomPaletteNow.card
    val statsCardEdge @Composable get() = RoomPaletteNow.line
    val statsCardDarkShadow = Color(0x73000000) // rgba(0, 0, 0, 0.45)

    // `.naje-notifications-panel` (index.css lines 230–252).
    val notificationsPanelFill @Composable get() = if (IsDark) Color(0xFF18181B) else Color.White
    val notificationsPanelBorder @Composable get() = if (IsDark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val notificationsPanelDivider @Composable get() = if (IsDark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val notificationsPanelShadow @Composable get() = if (IsDark) Color(0x80000000) else Color(0x1F000000) // rgba(0,0,0,0.5) / rgba(0,0,0,0.12)
    val notificationsPanelBlurRadius: Dp = 24.dp

    // Light chats use a flat #FFFFFF canvas so cards and the composer can contrast against it.
    val canvas @Composable get(): Brush = if (IsDark)
        Brush.verticalGradient(listOf(Color(0xFF0C0D10), Color(0xFF09090B), Color(0xFF050507)))
    else
        Brush.verticalGradient(listOf(Color.White, Color.White))

    // Theme tokens: cards & idle mode chips #F9F9F9 / #E4E4E7, composer solid white / #D4D4D8 + soft elevation.
    val composerFill @Composable get() = if (IsDark) Color(0xDB161822) else Color.White
    val composerBorder @Composable get() = if (IsDark) Color(0x2EFFFFFF) else Color(0xFFD4D4D8)
    val composerFocusBorder @Composable get() = if (IsDark) Color(0x54FFFFFF) else Color(0xFFA1A1AA)
    val emptyCardFill @Composable get() = if (IsDark) Color(0xFF171923) else Color(0xFFF9F9F9)
    val emptyCardBorder @Composable get() = if (IsDark) Color(0xFF2B2E3B) else Color(0xFFE4E4E7)
    // Unselected composer mode-chip fill. Selected (dark ink) stays in each switcher.
    val modeChipFill @Composable get() = if (IsDark) Color(0xCC131620) else Color(0xFFF9F9F9)
}

fun Modifier.najeCanvas(): Modifier = composed { background(Glass.canvas) }

/**
 * Screen color behind a composer dock when the page paints a solid color
 * (for example [W.canvas]). Null means the dock sits on [Glass.canvas] and must
 * sample that gradient at its own position so the strip is not a second white.
 */
val LocalNajeScreenBg = staticCompositionLocalOf<Color?> { null }

/**
 * Composer / prompt box: fully opaque fill, light attached shadow, no translucent ring or glow.
 * Shadow uses the same corner radius with clip=false, then the fill is clipped to that shape.
 * Light fill is #F9F9F9. Dark fill is the previous composer tone made opaque (#161822).
 */
fun Modifier.najeComposerBox(radius: Dp = 24.dp, focused: Boolean = false): Modifier = composed {
    // Web TextChatPanel.tsx composer card: bg-[#f4f4f7] dark:bg-[#131620], border-zinc-200/90 dark:border-zinc-800/90
    // (focus-within: zinc-400 / zinc-600), shadow 0 4px 20px -2px rgba(0,0,0,.08) + 0 1px 3px rgba(0,0,0,.04)
    // (dark 0 4px 24px rgba(0,0,0,.45) + 0 1px 4px rgba(0,0,0,.3)).
    val dark = IsDark
    val shape = RoundedCornerShape(radius)
    val fill = if (dark) Color(0xFF131620) else Color(0xFFF4F4F7)
    val border = when {
        focused && dark -> Color(0xFF52525B)
        focused -> Color(0xFFA1A1AA)
        dark -> Color(0xE627272A)
        else -> Color(0xE6E4E4E7)
    }
    shadow(
        elevation = if (dark) 12.dp else 10.dp,
        shape = shape,
        clip = false,
        ambientColor = if (dark) Color(0x73000000) else Color(0x0A000000),
        spotColor = if (dark) Color(0x73000000) else Color(0x14000000),
    )
        .clip(shape)
        .background(fill)
        .border(1.dp, border, shape)
}

/**
 * Opaque paint for the padding around a composer. Equals [LocalNajeScreenBg] when the
 * screen sets one, otherwise an opaque slice of [Glass.canvas] aligned to the root.
 * Never a different white, and never transparent over scrolling messages.
 */
fun Modifier.najeComposerSurround(): Modifier = composed {
    // ANDROID-UI-1206 (#11): the area around the composer is fully transparent (no grey strip); the box carries its own shadow.
    val solid: Color? = null
    if (true) {
        this
    } else if (solid != null) {
        background(solid)
    } else {
        val dark = IsDark
        var top by remember { mutableFloatStateOf(Float.NaN) }
        var rootH by remember { mutableFloatStateOf(0f) }
        onGloballyPositioned { coords ->
            top = coords.positionInRoot().y
            rootH = coords.findRootCoordinates().size.height.toFloat()
        }.drawBehind {
            val h = if (rootH > 1f) rootH else size.height
            val y = if (top.isNaN()) (h - size.height).coerceAtLeast(0f) else top
            val brush = if (dark) {
                Brush.verticalGradient(
                    listOf(Color(0xFF0C0D10), Color(0xFF09090B), Color(0xFF050507)),
                    startY = -y,
                    endY = h - y,
                )
            } else {
                Brush.verticalGradient(
                    0f to Color.White,
                    0.36f to Color(0xFFF8F8FA),
                    1f to Color(0xFFF4F4F7),
                    startY = -y,
                    endY = h - y,
                )
            }
            drawRect(brush)
        }
    }
}

/**
 * Kept for existing call sites. The box is the opaque [najeComposerBox]; focus no longer
 * draws a translucent ring.
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.najeComposerGlass(
    radius: Dp = 24.dp,
    focused: Boolean = false,
    accentBorder: Color? = null,
): Modifier = najeComposerBox(radius)

/**
 * Empty-state / suggestion card in the middle of each chat:
 * slightly different tone from the canvas background + professional attached shadow.
 */
fun Modifier.najeEmptyCard(
    radius: Dp = 14.dp,
    borderTint: Color? = null,
): Modifier = composed {
    val dark = IsDark
    val shape = RoundedCornerShape(radius)
    shadow(
        elevation = if (dark) 8.dp else 6.dp,
        shape = shape,
        clip = false,
        ambientColor = if (dark) Color(0x88000000) else Color(0x160F172A),
        spotColor = if (dark) Color(0xA6000000) else Color(0x220F172A),
    )
        .clip(shape)
        .background(Glass.emptyCardFill)
        .border(1.dp, borderTint ?: Glass.emptyCardBorder, shape)
}

/** Draws `inset 0 1px 0 <color>` along the top inner edge of a clipped glass surface. */
private fun Modifier.insetTopHighlight(color: Color): Modifier = drawWithContent {
    drawContent()
    val strokePx = 1.dp.toPx()
    drawLine(
        color = color,
        start = Offset(0f, strokePx * 0.5f),
        end = Offset(size.width, strokePx * 0.5f),
        strokeWidth = strokePx,
    )
}

/**
 * Frosted glass card modifier matching `.naje-reply-glass`, `.naje-reply-glass-bar/-well/-input`,
 * and `.purple-glass-card` / `.purple-glass-stats` (`index.css`).
 * [solid] = an opaque surface (composer boxes: messages scroll behind the transparent area around them and must not show through the box).
 */
fun Modifier.najeGlass(
    radius: Dp = 16.dp,
    lift: Dp = 10.dp,
    solid: Boolean = false,
    variant: NajeGlassVariant = NajeGlassVariant.BASE,
): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val dark = IsDark

    when (variant) {
        NajeGlassVariant.BASE -> {
            // Hardware blur lives on the drawer (API 31+). Below that, a denser sheet reads as glass instead of a washed card.
            val frosted = android.os.Build.VERSION.SDK_INT >= 31
            val targetFill = when {
                solid -> if (dark) Color(0xFF13151C) else Color.White
                else -> Glass.fill
            }
            val fill by animateColorAsState(targetFill, tween(200), label = "najeGlassFill")
            val edge by animateColorAsState(Glass.edge, tween(200), label = "najeGlassEdge")
            val topGloss = Glass.insetHighlight
            val fallback = if (dark)
                Brush.verticalGradient(listOf(Color(0xE813151C), Color(0xE00C0D12)))
            else
                Brush.verticalGradient(listOf(Color(0xF0FFFFFF), Color(0xE6F4F5F8)))

            val sheet = shadow(
                elevation = lift,
                shape = shape,
                clip = false,
                ambientColor = if (dark) Color(0x66000000) else Color(0x080F172A),
                spotColor = if (dark) Color(0x9E000000) else Color(0x140F172A),
            ).clip(shape).then(
                when {
                    solid -> Modifier.background(fill)
                    frosted -> Modifier.background(fill)
                    else -> Modifier.background(fallback)
                },
            ).insetTopHighlight(topGloss)

            sheet.border(1.dp, edge, shape)
        }

        NajeGlassVariant.BAR -> {
            val targetFill = if (solid) (if (dark) Color(0xFF13151C) else Color(0xFFF4F5F8)) else Glass.replyBarFill
            val fill by animateColorAsState(targetFill, tween(200), label = "najeGlassBarFill")
            val edge by animateColorAsState(Glass.replyBarEdge, tween(200), label = "najeGlassBarEdge")
            clip(shape)
                .background(fill)
                .insetTopHighlight(Glass.replySubInset)
                .border(1.dp, edge, shape)
        }

        NajeGlassVariant.WELL -> {
            val targetFill = if (solid) (if (dark) Color(0xFF16181F) else Color(0xFFF4F5F8)) else Glass.replyWellFill
            val fill by animateColorAsState(targetFill, tween(200), label = "najeGlassWellFill")
            val edge by animateColorAsState(Glass.replyWellEdge, tween(200), label = "najeGlassWellEdge")
            clip(shape)
                .background(fill)
                .insetTopHighlight(Glass.replySubInset)
                .border(1.dp, edge, shape)
        }

        NajeGlassVariant.INPUT -> {
            val targetFill = if (solid) (if (dark) Color(0xFF0C0D12) else Color.White) else Glass.replyInputFill
            val fill by animateColorAsState(targetFill, tween(200), label = "najeGlassInputFill")
            val edge by animateColorAsState(Glass.replyInputEdge, tween(200), label = "najeGlassInputEdge")
            clip(shape)
                .background(fill)
                .insetTopHighlight(Glass.replySubInset)
                .border(1.dp, edge, shape)
        }

        NajeGlassVariant.STATS_CARD -> {
            // Exact `.purple-glass-card` (index.css lines 196–205):
            // bg var(--naje-card), 1.5px border var(--naje-line), dark shadow 0 12px 32px -8px rgba(0,0,0,0.45)
            val fill by animateColorAsState(Glass.statsCardFill, tween(200), label = "statsCardFill")
            val edge by animateColorAsState(Glass.statsCardEdge, tween(200), label = "statsCardEdge")
            val base = if (dark) {
                shadow(
                    elevation = 12.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color(0x3D000000),
                    spotColor = Glass.statsCardDarkShadow,
                )
            } else {
                Modifier
            }
            base.clip(shape).background(fill).border(1.5.dp, edge, shape)
        }

        NajeGlassVariant.STATS -> {
            // Exact `.purple-glass-stats` (index.css lines 207–215):
            // bg var(--naje-card), 1.5px border var(--naje-line)
            val fill by animateColorAsState(Glass.statsCardFill, tween(200), label = "statsFill")
            val edge by animateColorAsState(Glass.statsCardEdge, tween(200), label = "statsEdge")
            clip(shape).background(fill).border(1.5.dp, edge, shape)
        }

        NajeGlassVariant.NOTIFICATIONS_PANEL -> {
            // Exact `.naje-notifications-panel` (index.css lines 230–252):
            // light: #ffffff, 1.5px #e4e4e7, shadow 0 20px 40px -12px rgba(0,0,0,0.12)
            // dark:  #18181b, 1.5px #27272a, shadow 0 20px 40px -5px rgba(0,0,0,0.5)
            val fill by animateColorAsState(Glass.notificationsPanelFill, tween(200), label = "notifPanelFill")
            val edge by animateColorAsState(Glass.notificationsPanelBorder, tween(200), label = "notifPanelEdge")
            val shadowSpot = Glass.notificationsPanelShadow
            val shadowAmbient = if (dark) Color(0x4D000000) else Color(0x12000000)
            shadow(
                elevation = 20.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowAmbient,
                spotColor = shadowSpot,
            ).clip(shape).background(fill).border(1.5.dp, edge, shape)
        }
    }
}

/**
 * Exact 1:1 port of `@utility naje-glass-card` (index.css lines 217–219, 279–281):
 * `bg-white dark:bg-zinc-900/90 border border-zinc-200/90 dark:border-white/[0.08] rounded-2xl transition-all duration-200`.
 */
fun Modifier.najeGlassCard(radius: Dp = 16.dp, solid: Boolean = false): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val dark = IsDark
    val fill by animateColorAsState(
        if (solid) (if (dark) Color(0xFF18181B) else Color.White) else Glass.cardFill,
        tween(200),
        label = "glassCardFill",
    )
    val edge by animateColorAsState(Glass.cardEdge, tween(200), label = "glassCardEdge")
    shadow(
        elevation = if (dark) 6.dp else 3.dp,
        shape = shape,
        clip = false,
        ambientColor = if (dark) Color(0x59000000) else Color(0x0A000000),
        spotColor = if (dark) Color(0x59000000) else Color(0x0F000000),
    ).clip(shape).background(fill).border(1.dp, edge, shape)
}

/**
 * Exact 1:1 port of `@utility naje-glass-card-lg` (index.css lines 221–223, 283–285):
 * `bg-white/95 dark:bg-zinc-900/95 backdrop-blur-xl border border-zinc-200/90 dark:border-white/10 shadow-sm rounded-3xl transition-all duration-200`.
 */
fun Modifier.najeGlassCardLg(radius: Dp = 24.dp, solid: Boolean = false): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val dark = IsDark
    val fill by animateColorAsState(
        if (solid) (if (dark) Color(0xFF18181B) else Color.White) else Glass.cardLgFill,
        tween(200),
        label = "glassCardLgFill",
    )
    val edge by animateColorAsState(Glass.cardLgEdge, tween(200), label = "glassCardLgEdge")
    shadow(
        elevation = if (dark) 8.dp else 4.dp,
        shape = shape,
        clip = false,
        ambientColor = if (dark) Color(0x66000000) else Color(0x0A0F172A),
        spotColor = if (dark) Color(0x80000000) else Color(0x140F172A),
    ).clip(shape).background(fill).insetTopHighlight(Glass.insetHighlight).border(1.dp, edge, shape)
}

/**
 * Exact 1:1 port of `.naje-reply-glass` (index.css lines 288–308):
 * `rgba(255,255,255,0.78)` light / `rgba(19,21,28,0.72)` dark, border `rgba(228,228,231,0.88)` / `rgba(255,255,255,0.095)`,
 * inset `0 1px 0 rgba(255,255,255,0.92)` / `0.065`, outer shadows `0 8px 28px -14px rgba(15,23,42,0.08)` / `rgba(0,0,0,0.62)`,
 * 200ms ease transitions.
 */
fun Modifier.najeReplyGlass(radius: Dp = 16.dp, lift: Dp = 10.dp): Modifier =
    najeGlass(radius = radius, lift = lift, solid = false)

/** Exact 1:1 port of `.naje-reply-glass-bar` (index.css lines 310–318). */
fun Modifier.najeReplyGlassBar(radius: Dp = 0.dp): Modifier =
    najeGlass(radius = radius, variant = NajeGlassVariant.BAR)

/** Exact 1:1 port of `.naje-reply-glass-well` (index.css lines 320–328). */
fun Modifier.najeReplyGlassWell(radius: Dp = 12.dp): Modifier =
    najeGlass(radius = radius, variant = NajeGlassVariant.WELL)

/** Exact 1:1 port of `.naje-reply-glass-input` (index.css lines 330–338). */
fun Modifier.najeReplyGlassInput(radius: Dp = 12.dp): Modifier =
    najeGlass(radius = radius, variant = NajeGlassVariant.INPUT)

/** Exact 1:1 port of `.purple-glass-card` (index.css lines 196–205). */
fun Modifier.najePurpleGlassCard(radius: Dp = 16.dp): Modifier =
    najeGlass(radius = radius, variant = NajeGlassVariant.STATS_CARD)

/** Exact 1:1 port of `.purple-glass-stats` (index.css lines 207–215). */
fun Modifier.najePurpleGlassStats(radius: Dp = 16.dp): Modifier =
    najeGlass(radius = radius, variant = NajeGlassVariant.STATS)

/**
 * Exact 1:1 port of `.naje-notifications-panel` (index.css lines 230–252):
 * Light `#FFFFFF`, `1.5.dp` `#E4E4E7` border, `20.dp` shadow (`rgba(0,0,0,0.12)`);
 * Dark `#18181B`, `1.5.dp` `#27272A` border, `20.dp` shadow (`rgba(0,0,0,0.5)`).
 * Pair with [NajeNotificationsPanel] when hosting inside a dialog/popup window for API 31+ `24.dp` backdrop blur.
 */
fun Modifier.najeNotificationsPanel(radius: Dp = 16.dp): Modifier =
    najeGlass(radius = radius, lift = 20.dp, solid = true, variant = NajeGlassVariant.NOTIFICATIONS_PANEL)
