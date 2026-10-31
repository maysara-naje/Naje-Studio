package com.qelva.naje

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/** True when the active scheme is the charcoal (dark) one. */
val IsDark @Composable get() = MaterialTheme.colorScheme.background.luminance() < .5f

/** Group card (§A): a flat tonal block on the white/charcoal page — no hairline, no shadow; radius defaults to 20dp.
 *  `lift` > 0 keeps a whisper of shadow for floating cards (light only). */
/** DETAILS §17: pressed tile darkens one step (no ripple flash). */
fun Modifier.tile(radius: Dp = 20.dp, lift: Dp = 0.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius); val dark = IsDark
    var pressed by remember { mutableStateOf(false) }
    // Round 2 (web parity): cards are white (dark #161616) with a 1dp zinc-200 hairline + shadow-sm, not a grey slab.
    val base = if (dark) W.elevated else W.canvas
    val fill = if (pressed) lerp(base, if (dark) Color.White else Color.Black, if (dark) 0.05f else 0.03f) else base
    // t411u: clean white — no shadow; one quiet hairline only where a group needs an edge.
    clip(shape).background(fill).border(1.dp, W.line.copy(alpha = .7f), shape)
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false); pressed = true
                waitForUpOrCancellation(); pressed = false
            }
        }
}

/** Filled well: inputs, unselected chips and option tiles. Tone, not lines. */
fun Modifier.field(radius: Dp = 12.dp): Modifier = composed { clip(RoundedCornerShape(radius)).background(Field) }

/** Option tile: unselected sits as a filled well; selected lifts to a tile with an accent edge. */
fun Modifier.option(on: Boolean, radius: Dp = 12.dp, accent: Color? = null, width: Dp = 1.25.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius); val a = accent ?: Ink
    if (on) (if (!IsDark) shadow(2.dp, shape, ambientColor = Color.Black.copy(alpha = .05f), spotColor = Color.Black.copy(alpha = .08f)) else this).clip(shape).background(Tile).border(width, a, shape)
    else clip(shape).background(Field)
}

/** Text field colours: filled with the Field tone, no outline at rest, a calm ink edge on focus. */
val LocalCursorAccent = staticCompositionLocalOf<Color?> { null }

@Composable fun najeFieldColors(cursor: Color? = null): TextFieldColors {
    val c = cursor ?: LocalCursorAccent.current ?: Ink
    return OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Tile, unfocusedContainerColor = Field, disabledContainerColor = Field, errorContainerColor = Field,
    focusedBorderColor = Ink.copy(alpha = .55f), unfocusedBorderColor = Color.Transparent, disabledBorderColor = Color.Transparent,
    focusedTextColor = Ink, unfocusedTextColor = Ink, focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted,
    focusedLabelColor = Ink, unfocusedLabelColor = Muted, cursorColor = c)
}

/** Project-wide OutlinedTextField: shadows material3's (star imports resolve to this package first) so every form field gets the filled tonal look. */
@Composable fun OutlinedTextField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current, label: @Composable (() -> Unit)? = null, placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null, trailingIcon: @Composable (() -> Unit)? = null, prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null, supportingText: @Composable (() -> Unit)? = null, isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None, keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default, singleLine: Boolean = false, maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1, interactionSource: MutableInteractionSource? = null, shape: Shape = RoundedCornerShape(12.dp), colors: TextFieldColors = najeFieldColors(),
) = androidx.compose.material3.OutlinedTextField(value, onValueChange, modifier, enabled, readOnly, textStyle, label, placeholder, leadingIcon, trailingIcon, prefix, suffix,
    supportingText, isError, visualTransformation, keyboardOptions, keyboardActions, singleLine, maxLines, minLines, interactionSource ?: remember { MutableInteractionSource() }, shape, colors)

/** Segmented controls: a filled track with the chosen segment as a raised tile; no outlines. */
@Composable fun najeSegColors() = androidx.compose.material3.SegmentedButtonDefaults.colors(
    activeContainerColor = Tile, activeContentColor = Ink, activeBorderColor = Ink.copy(alpha = .18f),
    inactiveContainerColor = Field, inactiveContentColor = Muted, inactiveBorderColor = Field)


/** DETAILS §19: hairline under header only after content scrolls under it. */
fun Modifier.scrollEdgeHairline(scrolled: Boolean): Modifier = composed {
    val line = Line
    if (!scrolled) this
    else this.drawBehind {
        val y = size.height
        drawLine(
            color = line.copy(alpha = .6f),
            start = androidx.compose.ui.geometry.Offset(0f, y),
            end = androidx.compose.ui.geometry.Offset(size.width, y),
            strokeWidth = 0.5.dp.toPx(),
        )
    }
}


/** DETAILS §297: 36×4 dp grabber in Line, centred. */
@Composable fun NajeGrabber() = Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
    Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Line))
}
