package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** v2 glass: a frosted slip on the page. Fill stays translucent so the canvas shows through;
 *  the specular rim and the shadow are what separate it from white cards above it. */
object Glass {
    val fill @androidx.compose.runtime.Composable get() = if (IsDark) Color(0xC418181B) else Color(0xD6FFFFFF)
    val edge @androidx.compose.runtime.Composable get() = if (IsDark) Color.White.copy(alpha = .14f) else Color(0x3309090B)
    val rim @androidx.compose.runtime.Composable get(): Brush = if (IsDark)
        Brush.linearGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .05f)))
    else
        Brush.linearGradient(listOf(Color.White, Color(0xFFC4C4CC)))
    val canvas @androidx.compose.runtime.Composable get(): Brush = if (IsDark)
        Brush.verticalGradient(listOf(Color(0xFF141418), Color(0xFF09090B), Color(0xFF050507)))
    else
        Brush.verticalGradient(0f to Color.White, 0.36f to Color(0xFFF5F5F7), 1f to Color(0xFFE4E4EB))
}

fun Modifier.najeCanvas(): Modifier = composed { background(Glass.canvas) }

/** [solid] = an opaque surface (composer boxes: messages scroll behind the transparent area around them and must not show through the box). */
fun Modifier.najeGlass(radius: Dp = 22.dp, lift: Dp = 10.dp, solid: Boolean = false): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val dark = IsDark
    // Hardware blur lives on the drawer (API 31+). Below that, a denser sheet reads as glass instead of a washed card.
    val frosted = android.os.Build.VERSION.SDK_INT >= 31
    val solidInk = if (dark) Color(0xFF18181B) else Color(0xFF09090B)
    val fallback = if (dark)
        Brush.verticalGradient(listOf(Color(0xF0141418), Color(0xE009090B)))
    else
        Brush.verticalGradient(listOf(Color(0xF0FFFFFF), Color(0xE0E4E4EB)))
    val sheet = shadow(
        elevation = lift,
        shape = shape,
        clip = false,
        ambientColor = if (dark) Color(0x66000000) else Color(0x14000000),
        spotColor = if (dark) Color(0x99000000) else Color(0x2A000000),
    ).clip(shape).then(if (solid) Modifier.background(if (dark) Color(0xFF18181B) else Color.White) else if (frosted) Modifier.background(Glass.fill) else Modifier.background(fallback))
    if (frosted || solid) sheet.border(1.dp, Glass.rim, shape) else sheet.border(1.25.dp, solidInk, shape)
}
