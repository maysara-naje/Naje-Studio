package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** «اللغات» on its own screen; settings shows only the «اللغات ›» entry. */
@Composable
fun LanguagesScreen(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val options = listOf(
        "system" to Loc.pick("لغة النظام", "System default"),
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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = W.groupedBg) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    androidx.compose.material3.IconButton(onClick = onDismiss, modifier = Modifier.floatingCircle()) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            Loc.pick("رجوع", "Back"), tint = W.ink, modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        Loc.pick("اللغات", "Languages"),
                        Modifier.weight(1f),
                        color = W.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.size(48.dp))
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp).padding(bottom = 40.dp),
                ) {
                    Spacer(Modifier.height(8.dp))
                    SetCard(Modifier.padding(vertical = 4.dp)) {
                        options.forEachIndexed { i, (code, label) ->
                            if (i > 0) {
                                Box(
                                    Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp)
                                        .background(W.line.copy(alpha = .6f)),
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                    .clickable { if (code != Lang.pref) L10n.set(ctx, code) }
                                    .semantics { role = Role.RadioButton; selected = code == Lang.pref }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        label,
                                        color = W.ink, fontSize = 15.sp,
                                        fontWeight = if (code == Lang.pref) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    if (code == "system") {
                                        val resolved = options.firstOrNull { it.first == L10n.code(ctx) }?.second
                                        if (resolved != null) Text(resolved, color = W.muted, fontSize = 12.sp)
                                    }
                                }
                                if (code == Lang.pref) {
                                    Icon(
                                        Icons.Outlined.Check, contentDescription = null,
                                        tint = NajeAccent.color, modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
