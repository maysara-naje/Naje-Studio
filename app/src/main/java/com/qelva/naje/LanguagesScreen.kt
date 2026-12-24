package com.qelva.naje

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** «اللغات» on its own screen; general settings shows only the «اللغات ›» entry. */

/** The eleven language choices: system default + the ten supported languages. */
val LANGUAGE_OPTIONS: List<Pair<String, String>> = listOf(
    "system" to "",
    "ar" to "العربية",
    "en" to "English",
    "fr" to "Français",
    "es" to "Español",
    "tr" to "Türkçe",
    "pt" to "Português",
    "de" to "Deutsch",
    "zh" to "简体中文",
    "ja" to "日本語",
    "hi" to "हिन्दी",
)

fun languageDisplayName(code: String): String = when (code) {
    "ar" -> "العربية"; "en" -> "English"; "fr" -> "Français"; "es" -> "Español"
    "tr" -> "Türkçe"; "pt" -> "Português"; "de" -> "Deutsch"; "zh" -> "简体中文"
    "ja" -> "日本語"; "hi" -> "हिन्दी"
    else -> "English"
}

/** «اللغات ›» — the only language control outside its own screen. */
@Composable
fun LanguagesSettingsRow() {
    var open by remember { mutableStateOf(false) }
    val value = if (Lang.pref == "system") {
        Loc.pick("لغة النظام", "System default") + " · " + languageDisplayName(Lang.code)
    } else {
        languageDisplayName(Lang.pref)
    }
    SetRow(Loc.pick("لغة التطبيق", "App language"), Icons.Outlined.Language, value = value) { open = true }
    if (open) SettingsSubScreen({ open = false }) { LanguagesScreen { open = false } }
}

@Composable
fun LanguagesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    SettingsSubColumn("languages_screen") {
        AssistantCenteredHeader(Loc.pick("اللغات", "Languages"), onBack = onBack)
        SetLabel(Loc.pick("لغة التطبيق", "App language"))
        SetCard {
            LANGUAGE_OPTIONS.forEachIndexed { i, (code, name) ->
                if (i > 0) SetDivider()
                val sel = Lang.pref == code
                val label = if (code == "system") {
                    Loc.pick("لغة النظام", "System default") + " · " + languageDisplayName(Lang.code)
                } else {
                    name
                }
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { if (code != Lang.pref) L10n.set(ctx, code) }
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .semantics { selected = sel }
                        .testTag("language_$code"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SetIcon(Icons.Outlined.Language)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        label, Modifier.weight(1f), color = Ink, fontSize = 16.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                    )
                    if (sel) Icon(
                        Icons.Outlined.Check, null, Modifier.size(22.dp), tint = NajeAccent.color,
                    )
                }
            }
        }
    }
}

