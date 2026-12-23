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
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.shape.RoundedCornerShape

/** Named theme overrides matching AI Studio `index.css` `html[data-naje-color=...]`. */
enum class NajeColorTheme(val id: String, val nameAr: String, val nameEn: String) {
    VIOLET("violet", "الأسود السيادي", "Sovereign Noir"),
    NOIR("noir", "أسود نقي", "Pure Noir"),
    AZURE("azure", "سبج أبنوسي", "Deep Obsidian"),
    EMERALD("emerald", "غرافيت تقني", "Tech Graphite"),
    AMBER("amber", "فحمي نقي", "Pure Charcoal"),
    CORAL("coral", "تيتانيوم مصقول", "Brushed Titanium"),
    TEAL("teal", "فضي إمبراطوري", "Imperial Silver"),
    ROSE("rose", "أبيض وأسود مطلق", "Pure Minimal"),
    SLATE("slate", "رمادي معدني", "Mineral Slate");

    companion object {
        fun fromId(id: String?): NajeColorTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: VIOLET
    }
}

/** Per-mode surface/ink/line overrides from `index.css` (`--naje-canvas`, `--naje-elevated`, `--naje-card`, `--naje-ink`, `--naje-muted`, `--naje-line`). */
data class RoomPalette(
    val canvas: Color,
    val elevated: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
)

/** Active named color theme (`data-naje-color`), defaulting to `violet` (core Naje canvas). */
val LocalNajeColorTheme = staticCompositionLocalOf { NajeColorTheme.VIOLET }

/** Persisted named theme store (`SharedPreferences("naje")`, key `"naje_color"`). */
object NajeColorThemeStore {
    var current by mutableStateOf(NajeColorTheme.VIOLET)
        private set

    fun load(ctx: Context): NajeColorTheme {
        val id = ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).getString("naje_color", "violet")
        return NajeColorTheme.fromId(id).also { current = it }
    }

    fun select(ctx: Context, theme: NajeColorTheme) {
        current = theme
        ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().putString("naje_color", theme.id).apply()
    }

    fun select(ctx: Context, id: String?) = select(ctx, NajeColorTheme.fromId(id))
}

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
    val pageD = Color(0xFF000000)
    val slipD = Color(0xFF212121)
    val wellD = Color(0xFF2F2F2F)
    val edgeD = Color(0xFF3A3A3A)
    val inkD = Color(0xFFFFFFFF)
    val muteD = Color(0xFFAFAFAF)

    /** Exact 1:1 per-mode palette table from `index.css` lines 76–147. */
    fun palette(theme: NajeColorTheme, dark: Boolean): RoomPalette = when (theme) {
        NajeColorTheme.VIOLET -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF18181B), muted = Color(0xFF71717A), line = Color(0xFFE4E4E7),
        ) else RoomPalette(
            canvas = pageD, elevated = slipD, card = wellD, ink = inkD, muted = muteD, line = edgeD,
        )
        NajeColorTheme.NOIR -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF111111), muted = Color(0xFF71717A), line = Color(0xFFE4E4E7),
        ) else RoomPalette(pageD, slipD, wellD, inkD, muteD, edgeD)
        NajeColorTheme.AZURE -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF141824), muted = Color(0xFF64748B), line = Color(0xFFE2E8F0),
        ) else RoomPalette(pageD, slipD, wellD, inkD, muteD, edgeD)
        NajeColorTheme.EMERALD -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF122016), muted = Color(0xFF3E5646), line = Color(0xFFE4E4E7),
        ) else RoomPalette(pageD, slipD, wellD, inkD, muteD, edgeD)
        NajeColorTheme.AMBER -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF2A1C0C), muted = Color(0xFF78716C), line = Color(0xFFE7E5E4),
        ) else RoomPalette(pageD, slipD, wellD, inkD, muteD, edgeD)
        NajeColorTheme.CORAL -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF2A1410), muted = Color(0xFF78716C), line = Color(0xFFE7E5E4),
        ) else RoomPalette(pageD, slipD, wellD, inkD, muteD, edgeD)
        NajeColorTheme.TEAL -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF10201E), muted = Color(0xFF3A5652), line = Color(0xFFE4E4E7),
        ) else RoomPalette(pageD, slipD, wellD, inkD, muteD, edgeD)
        NajeColorTheme.ROSE -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF241018), muted = Color(0xFF78716C), line = Color(0xFFE7E5E4),
        ) else RoomPalette(pageD, slipD, wellD, inkD, muteD, edgeD)
        NajeColorTheme.SLATE -> if (!dark) RoomPalette(
            canvas = Color(0xFFFFFFFF), elevated = Color(0xFFFFFFFF), card = Color(0xFFFFFFFF),
            ink = Color(0xFF16141C), muted = Color(0xFF64748B), line = Color(0xFFE2E8F0),
        ) else RoomPalette(pageD, slipD, wellD, inkD, muteD, edgeD)
    }

    /** Material3 [ColorScheme] derived from any [NajeColorTheme] and dark/light mode. */
    fun colorScheme(theme: NajeColorTheme, dark: Boolean): ColorScheme {
        val p = palette(theme, dark)
        return if (!dark) {
            val well = lerp(p.canvas, p.line, 0.42f)
            lightColorScheme(
                primary = p.ink,
                onPrimary = p.elevated,
                primaryContainer = well,
                onPrimaryContainer = p.ink,
                background = p.canvas,
                onBackground = p.ink,
                surface = p.elevated,
                onSurface = p.ink,
                onSurfaceVariant = p.muted,
                outlineVariant = p.line,
                outline = lerp(p.line, p.muted, 0.45f),
                surfaceContainerHigh = well,
                surfaceContainer = p.elevated,
                surfaceContainerLow = lerp(p.canvas, p.line, 0.55f),
                surfaceContainerLowest = lerp(p.canvas, p.line, 0.7f),
                surfaceVariant = well,
                surfaceDim = lerp(p.canvas, p.line, 0.7f),
                surfaceBright = p.elevated,
                surfaceContainerHighest = lerp(p.canvas, p.line, 0.85f),
                surfaceTint = Color.Transparent,
                secondaryContainer = lerp(p.canvas, p.line, 0.55f),
                onSecondaryContainer = p.ink,
                error = Color(0xFFB3261E),
            )
        } else {
            val raised = p.card
            darkColorScheme(
                primary = p.ink,
                onPrimary = p.canvas,
                primaryContainer = raised,
                onPrimaryContainer = p.ink,
                background = p.canvas,
                onBackground = p.ink,
                surface = p.elevated,
                onSurface = p.ink,
                onSurfaceVariant = p.muted,
                outlineVariant = p.line,
                outline = p.line,
                surfaceContainerHigh = raised,
                surfaceContainer = p.elevated,
                surfaceContainerLow = p.card,
                surfaceContainerLowest = lerp(p.canvas, Color.Black, 0.15f),
                surfaceVariant = p.card,
                surfaceDim = p.canvas,
                surfaceBright = raised,
                surfaceContainerHighest = p.line,
                surfaceTint = Color.Transparent,
                secondaryContainer = raised,
                onSecondaryContainer = p.ink,
                error = Color(0xFFF2B8B5),
            )
        }
    }
}

/** Current active [RoomPalette] for the active [NajeColorTheme] and light/dark mode. */
val RoomPaletteNow: RoomPalette
    @Composable get() = Room.palette(LocalNajeColorTheme.current, IsDark)

/** Applies a named `data-naje-color` override to [MaterialTheme] and [LocalNajeColorTheme]. */
@Composable
fun ProvideNajeColorTheme(
    colorId: String? = null,
    dark: Boolean = IsDark,
    content: @Composable () -> Unit,
) {
    val theme = if (colorId != null) NajeColorTheme.fromId(colorId) else NajeColorThemeStore.current
    val scheme = remember(theme, dark) { Room.colorScheme(theme, dark) }
    CompositionLocalProvider(LocalNajeColorTheme provides theme) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, content = content)
    }
}

/** True when the active scheme is the charcoal (dark) one. */
val IsDark @Composable get() = MaterialTheme.colorScheme.background.luminance() < .5f

/** Group card: a slip on the page. Hairline only — no shadow, no glass. */
// Item 33 (decision 1206): cards in the middle of a chat get their own slightly different shade
// plus a soft professional shadow attached to the card. Only chat cards use this; Modifier.tile stays as is.
val ChatCardFill @Composable get() = if (IsDark) Color(0xFF2F2F2F) else Color(0xFFF7F7F8)
fun Modifier.chatCard(radius: Dp = 18.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    shadow(elevation = if (IsDark) 0.dp else 6.dp, shape = shape, clip = false,
        ambientColor = Color.Black.copy(alpha = if (IsDark) 0f else 0.10f),
        spotColor = Color.Black.copy(alpha = if (IsDark) 0f else 0.14f))
        .clip(shape).background(ChatCardFill).border(1.dp, Line, shape)
}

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

/** G11-022: Glass sub-surface field variant matching `.naje-reply-glass-bar` / `-well` / `-input`. */
fun Modifier.field(variant: NajeGlassVariant, radius: Dp = 12.dp): Modifier =
    najeGlass(variant = variant, radius = radius)

/** Choice: unselected sinks into a well; selected rises to a slip with an ink edge. Fill and edge both change — never colour alone, never a glow. */
fun Modifier.option(on: Boolean, radius: Dp = 12.dp, accent: Color? = null, width: Dp = 1.5.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val a = accent ?: Ink
    if (on) clip(shape).background(Tile).border(width, a, shape)
    else clip(shape).background(Field).border(1.dp, Line, shape)
}

/** Text field colours: filled with the Field tone, no outline at rest, a calm ink edge on focus. */
val LocalCursorAccent = staticCompositionLocalOf<Color?> { null }

/**
 * Project-wide text field colors.
 * Set [inkField] = true for `.naje-ink-field` (`index.css` line 416: `caret-color: transparent`)
 * when an overlaid ink caret (e.g., `WhileWorkingInk`) replaces the native text cursor.
 */
@Composable fun najeFieldColors(cursor: Color? = null, inkField: Boolean = false): TextFieldColors {
    val c = if (inkField) Color.Transparent else (cursor ?: LocalCursorAccent.current ?: Ink)
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Tile, unfocusedContainerColor = Field, disabledContainerColor = Field, errorContainerColor = Field,
        focusedBorderColor = Ink.copy(alpha = .7f), unfocusedBorderColor = Line, disabledBorderColor = Line.copy(alpha = .4f),
        focusedTextColor = Ink, unfocusedTextColor = Ink,
        focusedPlaceholderColor = if (IsDark) Color(0xFF8E8E8E) else Muted,
        unfocusedPlaceholderColor = if (IsDark) Color(0xFF8E8E8E) else Muted,
        focusedLabelColor = Ink, unfocusedLabelColor = Muted, cursorColor = c, errorCursorColor = c,
    )
}

/** G11-085: `.naje-ink-field` (`caret-color: transparent`) outlined field colors for special ink fields. */
@Composable fun najeInkFieldColors(transparentCaret: Boolean = true, cursor: Color? = null): TextFieldColors =
    najeFieldColors(cursor = cursor, inkField = transparentCaret)

/** G11-085: `.naje-ink-field` (`caret-color: transparent`) colors for transparent chat composer `TextField`s while loading with empty input. */
@Composable fun najeComposerInkFieldColors(transparentCaret: Boolean, textColor: Color = Ink): TextFieldColors {
    val c = if (transparentCaret) Color.Transparent else textColor
    return androidx.compose.material3.TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        cursorColor = c,
        errorCursorColor = c,
        focusedTextColor = textColor,
        unfocusedTextColor = textColor,
    )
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

/**
 * Approved button system, applied centrally: every button is a pill.
 * Primary buttons use the chosen accent colour (a caller asking for the old
 * black/ink primary gets the accent instead); deliberate colours (danger,
 * success, quiet zinc) are kept. Flat: no elevation shadow.
 */
@Composable
private fun najePrimaryColors(colors: androidx.compose.material3.ButtonColors?): androidx.compose.material3.ButtonColors {
    val accent = androidx.compose.material3.ButtonDefaults.buttonColors(
        containerColor = NajeAccent.color, contentColor = NajeAccent.onColor,
        disabledContainerColor = W.zinc100, disabledContentColor = W.muted,
    )
    if (colors == null) return accent
    val c = colors.containerColor
    val oldPrimary = c == W.ink || c == Color.Black || c == Color(0xFF09090B) || c == Color(0xFF18181B) ||
        (IsDark && (c == Color.White || c == Color(0xFFFAFAFA)))
    return if (oldPrimary) accent else colors
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = androidx.compose.foundation.shape.CircleShape,
    colors: androidx.compose.material3.ButtonColors? = null,
    elevation: androidx.compose.material3.ButtonElevation? = null,
    border: androidx.compose.foundation.BorderStroke? = null,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.material3.ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) = androidx.compose.material3.Button(
    onClick, modifier, enabled, androidx.compose.foundation.shape.CircleShape,
    najePrimaryColors(colors), null, border, contentPadding,
    interactionSource ?: remember { MutableInteractionSource() }, content,
)

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = androidx.compose.foundation.shape.CircleShape,
    colors: androidx.compose.material3.ButtonColors? = null,
    elevation: androidx.compose.material3.ButtonElevation? = null,
    border: androidx.compose.foundation.BorderStroke? = null,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.material3.ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) = androidx.compose.material3.OutlinedButton(
    onClick, modifier, enabled, androidx.compose.foundation.shape.CircleShape,
    colors ?: androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = W.ink),
    null, border ?: androidx.compose.foundation.BorderStroke(1.dp, W.line),
    contentPadding, interactionSource ?: remember { MutableInteractionSource() }, content,
)

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = androidx.compose.foundation.shape.CircleShape,
    colors: androidx.compose.material3.ButtonColors? = null,
    elevation: androidx.compose.material3.ButtonElevation? = null,
    border: androidx.compose.foundation.BorderStroke? = null,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.material3.ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) = androidx.compose.material3.TextButton(
    onClick, modifier, enabled, androidx.compose.foundation.shape.CircleShape,
    colors ?: androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = W.ink),
    null, border, contentPadding,
    interactionSource ?: remember { MutableInteractionSource() }, content,
)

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
