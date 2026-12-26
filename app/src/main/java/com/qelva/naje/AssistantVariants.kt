package com.qelva.naje

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * D3 — the 20 «مساعدك» robot colour variants: 10 accents × white/black body.
 *
 * Stable id format (sync contract): "<body>-<accent>", all lowercase ASCII,
 * e.g. "white-gold", "black-teal". This is exactly the material-variant naming
 * the web robot model already uses (web selects "white-gold" / "black-gold"
 * by theme), so the same id can travel in the backend bot `variant` field and
 * be handed to the 3D scene unchanged on every platform.
 *
 * Backwards compatibility: older bots only carry `color` (a hex accent). The
 * accent is recovered as the nearest of the 10 accents and the body defaults
 * from the current theme (dark → black body, light → white body), mirroring
 * the web behaviour. The body choice itself is NOT recoverable from a hex
 * alone — that is why `variant` is saved alongside `color` from now on.
 * `color` keeps being written (the accent hex) so old clients keep working.
 */

/** Robot body finish. [id] is the first half of the variant id. */
enum class AssistantBody(val id: String, val ar: String, val en: String, val hex: String) {
    WHITE("white", "أبيض", "White", "#FFFFFF"),
    BLACK("black", "أسود", "Black", "#171717");

    val title: String get() = Loc.pick(ar, en)

    companion object {
        fun of(id: String?): AssistantBody? = values().firstOrNull { it.id == id?.trim()?.lowercase() }
    }
}

/** One accent colour. [hex] is what is stored in the legacy bot `color` field. */
data class AssistantAccent(val id: String, val ar: String, val en: String, val hex: String) {
    val title: String get() = Loc.pick(ar, en)
}

/** The 10 accents, in picker order (gold first — the web default). */
val ASSISTANT_ACCENTS: List<AssistantAccent> = listOf(
    AssistantAccent("gold", "ذهبي", "Gold", "#C9A227"),
    AssistantAccent("green", "أخضر", "Green", "#22C55E"),
    AssistantAccent("purple", "بنفسجي", "Purple", "#8B5CF6"),
    AssistantAccent("blue", "أزرق", "Blue", "#2563EB"),
    AssistantAccent("pink", "وردي", "Pink", "#EC4899"),
    AssistantAccent("red", "أحمر", "Red", "#EF4444"),
    AssistantAccent("orange", "برتقالي", "Orange", "#F97316"),
    AssistantAccent("cyan", "سماوي", "Cyan", "#06B6D4"),
    AssistantAccent("yellow", "أصفر", "Yellow", "#EAB308"),
    AssistantAccent("teal", "فيروزي", "Teal", "#14B8A6"),
)

fun assistantAccent(id: String?): AssistantAccent? =
    ASSISTANT_ACCENTS.firstOrNull { it.id == id?.trim()?.lowercase() }

/** One of the 20 variants. [id] is the stable sync id, e.g. "black-teal". */
data class AssistantVariant(val body: AssistantBody, val accent: AssistantAccent) {
    val id: String get() = "${body.id}-${accent.id}"
    val titleAr: String get() = "${accent.ar} · ${body.ar}"
    val titleEn: String get() = "${accent.en} · ${body.en}"
    val title: String get() = Loc.pick(titleAr, titleEn)

    /** Legacy `color` value for this variant (accent hex; body needs [id]). */
    fun toBotColorHex(): String = accent.hex

    companion object {
        /** Web light-theme default. */
        val DEFAULT = AssistantVariant(AssistantBody.WHITE, ASSISTANT_ACCENTS[0])

        /** All 20 variants: white body row first, then black body. */
        val ALL: List<AssistantVariant> =
            AssistantBody.values().flatMap { body -> ASSISTANT_ACCENTS.map { AssistantVariant(body, it) } }

        /**
         * Parses a variant id. Tolerant of case, spaces and "_" separators and
         * of the reversed "<accent>-<body>" order; null for anything unknown
         * so callers can fall back to the legacy colour instead of crashing.
         */
        fun parse(raw: String?): AssistantVariant? {
            val parts = raw?.trim()?.lowercase()?.split('-', '_', ' ')?.filter { it.isNotEmpty() } ?: return null
            if (parts.size != 2) return null
            val bodyFirst = AssistantBody.of(parts[0]) to assistantAccent(parts[1])
            if (bodyFirst.first != null && bodyFirst.second != null) {
                return AssistantVariant(bodyFirst.first!!, bodyFirst.second!!)
            }
            val accentFirst = assistantAccent(parts[0]) to AssistantBody.of(parts[1])
            if (accentFirst.first != null && accentFirst.second != null) {
                return AssistantVariant(accentFirst.second!!, accentFirst.first!!)
            }
            return null
        }

        /**
         * Best-effort variant for a legacy bot that only has a `color` hex:
         * nearest accent by RGB distance; body from [darkTheme] (web parity).
         * Unparseable/blank hex → gold accent. Never throws.
         */
        fun fromBotColorHex(hex: String?, darkTheme: Boolean): AssistantVariant {
            val body = if (darkTheme) AssistantBody.BLACK else AssistantBody.WHITE
            val rgb = parseHexRgb(hex) ?: return AssistantVariant(body, ASSISTANT_ACCENTS[0])
            // Near-grey legacy colours (the old default #777777, charcoal,
            // near-black) carry no accent signal; nearest-by-distance would
            // arbitrarily land on green, so they take the gold default.
            val spread = maxOf(rgb.first, rgb.second, rgb.third) - minOf(rgb.first, rgb.second, rgb.third)
            if (spread < 24) return AssistantVariant(body, ASSISTANT_ACCENTS[0])
            val nearest = ASSISTANT_ACCENTS.minByOrNull { accent ->
                val a = parseHexRgb(accent.hex)!!
                val dr = rgb.first - a.first
                val dg = rgb.second - a.second
                val db = rgb.third - a.third
                dr * dr + dg * dg + db * db
            } ?: ASSISTANT_ACCENTS[0]
            return AssistantVariant(body, nearest)
        }

        /**
         * The one entry point UI should use: a stored variant id wins, then
         * the legacy colour hex, then the default. Old data never breaks.
         */
        fun resolve(variantId: String?, colorHex: String?, darkTheme: Boolean): AssistantVariant =
            parse(variantId) ?: fromBotColorHex(colorHex, darkTheme)
    }
}

/** "#RGB" / "#RRGGBB" / "#AARRGGBB" (with or without '#') → RGB 0..255, else null. Pure. */
internal fun parseHexRgb(hex: String?): Triple<Int, Int, Int>? {
    val s = hex?.trim()?.removePrefix("#")?.lowercase() ?: return null
    if (s.isEmpty() || s.any { it !in '0'..'9' && it !in 'a'..'f' }) return null
    val full = when (s.length) {
        3 -> s.map { "$it$it" }.joinToString("")
        6 -> s
        8 -> s.substring(2)
        else -> return null
    }
    return Triple(
        full.substring(0, 2).toInt(16),
        full.substring(2, 4).toInt(16),
        full.substring(4, 6).toInt(16),
    )
}

/** Compose colour for a variant accent/body hex (falls back to grey, never throws). */
fun assistantVariantColor(hex: String): Color {
    val rgb = parseHexRgb(hex) ?: return Color(0xFF777777)
    return Color(rgb.first, rgb.second, rgb.third)
}

/** Relative luminance 0..1 of a hex colour; 0.5 when unparseable. Pure. */
internal fun hexLuminance(hex: String?): Float {
    val rgb = parseHexRgb(hex) ?: return 0.5f
    fun lin(v: Int): Double {
        val c = v / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    return (0.2126 * lin(rgb.first) + 0.7152 * lin(rgb.second) + 0.0722 * lin(rgb.third)).toFloat()
}

/** 0..100 similarity helper for tests/diagnostics: 100 = same accent. Pure. */
internal fun accentMatchPercent(hex: String?, accent: AssistantAccent): Int {
    val rgb = parseHexRgb(hex) ?: return 0
    val a = parseHexRgb(accent.hex) ?: return 0
    val d = kotlin.math.sqrt(
        ((rgb.first - a.first) * (rgb.first - a.first) +
            (rgb.second - a.second) * (rgb.second - a.second) +
            (rgb.third - a.third) * (rgb.third - a.third)).toDouble(),
    )
    return (100.0 - d / 441.67 * 100.0).roundToInt().coerceIn(0, 100)
}


/**
 * Static face rendered from the same «مساعدك» model, one per variant.
 * Small slots (sidebar, picker, lists) use this — zero WebViews. The real
 * 3D scene lives only in the assistant interface / creation preview.
 */
@Composable
fun AssistantRobotFace(variant: AssistantVariant, size: Dp, modifier: Modifier = Modifier) {
    val res = when (variant.id) {
        "white-gold" -> R.drawable.robot_white_gold
        "white-green" -> R.drawable.robot_white_green
        "white-purple" -> R.drawable.robot_white_purple
        "white-blue" -> R.drawable.robot_white_blue
        "white-pink" -> R.drawable.robot_white_pink
        "white-red" -> R.drawable.robot_white_red
        "white-orange" -> R.drawable.robot_white_orange
        "white-cyan" -> R.drawable.robot_white_cyan
        "white-yellow" -> R.drawable.robot_white_yellow
        "white-teal" -> R.drawable.robot_white_teal
        "black-gold" -> R.drawable.robot_black_gold
        "black-green" -> R.drawable.robot_black_green
        "black-purple" -> R.drawable.robot_black_purple
        "black-blue" -> R.drawable.robot_black_blue
        "black-pink" -> R.drawable.robot_black_pink
        "black-red" -> R.drawable.robot_black_red
        "black-orange" -> R.drawable.robot_black_orange
        "black-cyan" -> R.drawable.robot_black_cyan
        "black-yellow" -> R.drawable.robot_black_yellow
        "black-teal" -> R.drawable.robot_black_teal
        else -> R.drawable.robot_white_gold
    }
    Image(painterResource(res), contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier.size(size).aspectRatio(1f))
}

/** The theme half of a variant id is never chosen: the app theme decides it. */
@Composable
fun appThemeBody(): AssistantBody = if (IsDark) AssistantBody.WHITE else AssistantBody.BLACK

/**
 * Reference creation card: one white rounded card holding a row of the ten
 * accent colour circles and, under it, the white/black 3D robots side by
 * side in the chosen accent. Picking a circle keeps the body; picking a
 * robot keeps the accent — together they cover all 20 variants, and the
 * selected robot is framed in its accent colour. The two robots are static faces rendered from the same model;
 * the only live 3D scene is the big preview above them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantVariantPicker(
    selected: AssistantVariant,
    onSelect: (AssistantVariant) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = assistantVariantColor(selected.accent.hex)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(W.groupedCard)
            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 18.dp),
    ) {
        // White / black 3D robots side by side, in the chosen accent.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Both themes of the chosen colour, as previews only: the app theme
            // decides which one the rest of the app shows, so there is nothing to
            // pick here (owner's call - the ten colours are the whole choice).
            AssistantBody.values().forEach { body ->
                val variant = AssistantVariant(body, selected.accent)
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(accentColor.copy(alpha = .10f))
                        .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(18.dp))
                        .height(88.dp)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AssistantRobotAnimated(
                        variant = variant,
                        size = 72.dp,
                        theme = if (body == AssistantBody.WHITE) "white" else "black",
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        // The ten colours as the robot itself, one icon per colour (owner: show
        // icons, not colour dots). The theme follows the app theme, so the row
        // always matches what the rest of the app renders.
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 5,
        ) {
            // Resolved once, outside the click lambda: appThemeBody() is
            // @Composable and the tap handler is not.
            val themeBody = appThemeBody()
            ASSISTANT_ACCENTS.forEach { accent ->
                val on = accent.id == selected.accent.id
                val tileColor = assistantVariantColor(accent.hex)
                val tileVariant = AssistantVariant(themeBody, accent)
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (on) tileColor.copy(alpha = .14f) else Color.Transparent)
                        .border(
                            if (on) 2.dp else 1.dp,
                            if (on) tileColor else W.line.copy(alpha = .5f),
                            RoundedCornerShape(14.dp),
                        )
                        .clickable(role = Role.RadioButton) { onSelect(tileVariant) }
                        .semantics {
                            this.selected = on
                            contentDescription = accent.title
                        }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AssistantRobotAnimated(variant = tileVariant, size = 44.dp)
                }
            }
        }
    }
}
