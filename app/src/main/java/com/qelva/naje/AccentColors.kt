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

/** The ten approved accent colours, in picker order. */
val ACCENT_OPTIONS: List<AccentOption> = listOf(
    AccentOption("black", Color(0xFF18181B), nameAr = "أسود", nameEn = "Black"),
    AccentOption("gold", Color(0xFFC9A227), nameAr = "ذهبي", nameEn = "Gold"),
    AccentOption("green", Color(0xFF22C55E), nameAr = "أخضر", nameEn = "Green"),
    AccentOption("purple", Color(0xFF8B5CF6), nameAr = "بنفسجي", nameEn = "Purple"),
    AccentOption("blue", Color(0xFF2563EB), nameAr = "أزرق", nameEn = "Blue"),
    AccentOption("pink", Color(0xFFEC4899), nameAr = "وردي", nameEn = "Pink"),
    AccentOption("red", Color(0xFFEF4444), nameAr = "أحمر", nameEn = "Red"),
    AccentOption("orange", Color(0xFFF97316), nameAr = "برتقالي", nameEn = "Orange"),
    AccentOption("cyan", Color(0xFF06B6D4), nameAr = "سماوي", nameEn = "Cyan"),
    AccentOption("yellow", Color(0xFFEAB308), darkText = true, nameAr = "أصفر", nameEn = "Yellow"),
    AccentOption("teal", Color(0xFF14B8A6), nameAr = "فيروزي", nameEn = "Teal"),
)

object NajeAccent {
    private const val PREFS = "naje_accent"
    private const val KEY = "accent_id"
    const val DEFAULT_ID = "black"

    var option: AccentOption by mutableStateOf(ACCENT_OPTIONS.first { it.id == DEFAULT_ID })
        private set

    /** Accent fill for send buttons and interactive elements. Black (the
     *  default) flips to white on the dark theme so the button stays visible. */
    val color: Color
        @Composable get() = if (option.id == "black" && IsDark) Color.White else option.color

    val onColor: Color
        @Composable get() = when {
            option.id == "black" && IsDark -> Color(0xFF18181B)
            option.darkText -> Color(0xFF18181B)
            else -> Color.White
        }

    fun load(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // One-time: black becomes the send-button colour for everyone; after
        // that the settings picker choice is respected as saved.
        if (!prefs.getBoolean("black_default_v1", false)) {
            prefs.edit().putBoolean("black_default_v1", true).putString(KEY, DEFAULT_ID).apply()
        }
        val saved = prefs.getString(KEY, DEFAULT_ID)
        // Migrate ids from the earlier option set to the approved ten.
        val id = when (saved) {
            "sky" -> "cyan"
            "rose" -> "pink"
            "violet" -> "purple"
            else -> saved
        }
        option = ACCENT_OPTIONS.firstOrNull { it.id == id }
            ?: ACCENT_OPTIONS.first { it.id == DEFAULT_ID }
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
                    Modifier.size(28.dp).clip(CircleShape)
                        .background(opt.color)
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
                            tint = if (opt.darkText) Color(0xFF18181B) else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
