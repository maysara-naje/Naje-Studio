package com.qelva.naje

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * v2 glass & `.naje-reply-glass` / `@utility naje-glass-card(-lg)` system (index.css lines 217–338).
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

    val canvas @Composable get(): Brush = if (IsDark)
        Brush.verticalGradient(listOf(Color(0xFF0C0D10), Color(0xFF09090B), Color(0xFF050507)))
    else
        Brush.verticalGradient(0f to Color.White, 0.36f to Color(0xFFF8F8FA), 1f to Color(0xFFF4F4F7))
}

fun Modifier.najeCanvas(): Modifier = composed { background(Glass.canvas) }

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
 * Frosted glass card modifier matching `.naje-reply-glass` + API-31+ frosted surface / pre-31 fallback gradient.
 * [solid] = an opaque surface (composer boxes: messages scroll behind the transparent area around them and must not show through the box).
 */
fun Modifier.najeGlass(radius: Dp = 16.dp, lift: Dp = 10.dp, solid: Boolean = false): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val dark = IsDark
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
fun Modifier.najeReplyGlassBar(): Modifier = composed {
    val fill by animateColorAsState(Glass.replyBarFill, tween(200), label = "replyBarFill")
    background(fill)
}

/** Exact 1:1 port of `.naje-reply-glass-well` (index.css lines 320–328). */
fun Modifier.najeReplyGlassWell(radius: Dp = 12.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val fill by animateColorAsState(Glass.replyWellFill, tween(200), label = "replyWellFill")
    val edge by animateColorAsState(Glass.replyWellEdge, tween(200), label = "replyWellEdge")
    clip(shape).background(fill).border(1.dp, edge, shape)
}

/** Exact 1:1 port of `.naje-reply-glass-input` (index.css lines 330–338). */
fun Modifier.najeReplyGlassInput(radius: Dp = 12.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val fill by animateColorAsState(Glass.replyInputFill, tween(200), label = "replyInputFill")
    val edge by animateColorAsState(Glass.replyInputEdge, tween(200), label = "replyInputEdge")
    clip(shape).background(fill).border(1.dp, edge, shape)
}
