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

/** Three steps: the room (#F7F7F7), the slip (white cards), the well (inputs).
 *  Light never stacks the same gray on itself. Dark never stacks charcoal on charcoal. */
object Room {
    // Site default canvas / card / line / ink (index.css :root and .dark).
    val pageL = Color(0xFFFFFFFF)
    val slipL = Color(0xFFFFFFFF)
    val wellL = Color(0xFFF4F4F7)
    val edgeL = Color(0xFFE4E4E7)
    val inkL = Color(0xFF18181B)
    val muteL = Color(0xFF71717A)
    val pageD = Color(0xFF100E0C)
    val slipD = Color(0xFF1C1916)
    val wellD = Color(0xFF28241F)
    val edgeD = Color(0xFF3D362E)
    val inkD = Color(0xFFF6F1E8)
    val muteD = Color(0xFFCBBFAE)
}

/** True when the active scheme is the charcoal (dark) one. */
val IsDark @Composable get() = MaterialTheme.colorScheme.background.luminance() < .5f

/** Group card: a slip on the page. Hairline only — no shadow, no glass. */
fun Modifier.tile(radius: Dp = 20.dp, lift: Dp = 0.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    var pressed by remember { mutableStateOf(false) }
    val base = Tile
    val fill = if (pressed) lerp(base, if (IsDark) Color.White else Color.Black, if (IsDark) 0.06f else 0.035f) else base
    clip(shape).background(fill).border(1.dp, Line, shape)
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false); pressed = true
                waitForUpOrCancellation(); pressed = false
            }
        }
}

/** Filled well: inputs and trays. Always a step off whatever they sit on, plus an edge. */
fun Modifier.field(radius: Dp = 12.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    clip(shape).background(Field).border(1.dp, Line, shape)
}

/** Choice: unselected sinks into a well; selected rises to a slip with an ink edge. Fill and edge both change — never colour alone, never a glow. */
fun Modifier.option(on: Boolean, radius: Dp = 12.dp, accent: Color? = null, width: Dp = 1.5.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val a = accent ?: Ink
    if (on) clip(shape).background(Tile).border(width, a, shape)
    else clip(shape).background(Field).border(1.dp, Line, shape)
}

/** Text field colours: filled with the Field tone, no outline at rest, a calm ink edge on focus. */
val LocalCursorAccent = staticCompositionLocalOf<Color?> { null }

@Composable fun najeFieldColors(cursor: Color? = null): TextFieldColors {
    val c = cursor ?: LocalCursorAccent.current ?: Ink
    return OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Tile, unfocusedContainerColor = Field, disabledContainerColor = Field, errorContainerColor = Field,
    focusedBorderColor = Ink.copy(alpha = .7f), unfocusedBorderColor = Line, disabledBorderColor = Line.copy(alpha = .4f),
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
    activeContainerColor = Tile, activeContentColor = Ink, activeBorderColor = Ink.copy(alpha = .55f),
    inactiveContainerColor = Field, inactiveContentColor = Muted, inactiveBorderColor = Line)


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
