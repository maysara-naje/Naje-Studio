package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * «الألوان»: ten accent colours for send buttons and interactive elements
 * across the app. Persisted in SharedPreferences and applied live through
 * [NajeAccent.color] / [NajeAccent.onColor]; every colour keeps contrast on the
 * black theme (dark text on the light accents).
 */
data class AccentOption(val id: String, val color: Color, val darkText: Boolean = false, val nameAr: String = id, val nameEn: String = id)

val ACCENT_OPTIONS: List<AccentOption> = listOf(
    AccentOption("ink", Color(0xFF18181B), nameAr = "حبري", nameEn = "Ink"),
    AccentOption("blue", Color(0xFF2563EB), nameAr = "أزرق", nameEn = "Blue"),
    AccentOption("sky", Color(0xFF0EA5E9), nameAr = "سماوي", nameEn = "Sky"),
    AccentOption("teal", Color(0xFF0D9488), nameAr = "فيروزي", nameEn = "Teal"),
    AccentOption("green", Color(0xFF16A34A), nameAr = "أخضر", nameEn = "Green"),
    AccentOption("gold", Color(0xFFF5C518), darkText = true, nameAr = "ذهبي", nameEn = "Gold"),
    AccentOption("orange", Color(0xFFEA580C), nameAr = "برتقالي", nameEn = "Orange"),
    AccentOption("rose", Color(0xFFE11D48), nameAr = "وردي", nameEn = "Rose"),
    AccentOption("violet", Color(0xFF7C3AED), nameAr = "بنفسجي", nameEn = "Violet"),
    AccentOption("brown", Color(0xFF92400E), nameAr = "بني", nameEn = "Brown"),
)

object NajeAccent {
    private const val PREFS = "naje_accent"
    private const val KEY = "accent_id"

    var option: AccentOption by mutableStateOf(ACCENT_OPTIONS.first())
        private set

    /** Accent fill; the default ink follows the theme (black/white). */
    val color: Color
        @Composable get() = if (option.id == "ink") W.ink else option.color

    val onColor: Color
        @Composable get() = when {
            option.id == "ink" -> W.inverse
            option.darkText -> Color(0xFF18181B)
            else -> Color.White
        }

    fun load(ctx: Context) {
        val id = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "ink")
        option = ACCENT_OPTIONS.firstOrNull { it.id == id } ?: ACCENT_OPTIONS.first()
    }

    fun select(ctx: Context, next: AccentOption) {
        option = next
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, next.id).apply()
    }
}

/** Settings row: label + the ten swatches; tapping applies + saves at once. */
@Composable
fun AccentColorsRow() {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SetIcon(Icons.Outlined.Palette)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    Loc.pick("الألوان", "Colors"),
                    color = W.ink, fontSize = 15.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                )
                Text(
                    Loc.pick(
                        "لون أزرار الإرسال والعناصر التفاعلية",
                        "Colour of send buttons and interactive elements",
                    ),
                    color = W.muted, fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ACCENT_OPTIONS.forEach { opt ->
                val selected = NajeAccent.option.id == opt.id
                Box(
                    Modifier.size(32.dp).clip(CircleShape)
                        .background(if (opt.id == "ink") W.ink else opt.color)
                        .then(
                            if (selected) Modifier.border(2.dp, W.muted, CircleShape)
                            else Modifier,
                        )
                        .clickable { NajeAccent.select(ctx, opt) }
                        .semantics { role = Role.RadioButton; this.selected = selected; contentDescription = Loc.pick(opt.nameAr, opt.nameEn) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            Icons.Outlined.Check, contentDescription = null,
                            tint = if (opt.darkText || (opt.id == "ink" && IsDark)) Color(0xFF18181B) else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
