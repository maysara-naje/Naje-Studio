package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** One settings row. The screen itself lives here so MainActivity only adds the call. */
@Composable
fun AppearanceSettingsRow(theme: String, setTheme: (String) -> Unit, preview: Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    SetRow(
        Loc.pick("المظهر", "Appearance"),
        Icons.Outlined.Palette,
        value = when (theme) {
            "dark" -> Loc.pick("داكن", "Dark")
            "light" -> Loc.pick("فاتح", "Light")
            else -> Loc.pick("نظام", "System")
        },
    ) { open = true }
    if (open) {
        Dialog(
            onDismissRequest = { open = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Surface(Modifier.fillMaxSize(), color = SetBg) {
                AppearanceScreen(preview, theme, setTheme) { open = false }
            }
        }
    }
}

@Composable
fun AppearanceScreen(preview: Boolean, theme: String, setTheme: (String) -> Unit, onDismiss: () -> Unit) {
    if (preview) {
        PreviewFlags.screen = "appearance"
        PreviewFlags.preview = true
    }
    val ctx = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .background(SetBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 28.dp)
            .testTag("appearance_screen"),
    ) {
        // Header rule: no title word — floating back card one side, reset card opposite.
        Box(Modifier.fillMaxWidth().height(68.dp)) {
            Box(Modifier.align(Alignment.CenterStart).floatingCircle(), contentAlignment = Alignment.Center) {
                IconButton({ onDismiss() }, Modifier.size(48.dp).testTag("appearance_back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, Loc.pick("رجوع", "Back"), Modifier.size(22.dp), tint = Ink)
                }
            }
            Box(Modifier.align(Alignment.CenterEnd).floatingCircle(), contentAlignment = Alignment.Center) {
                IconButton(
                    { AppScale.reset(ctx, setTheme) },
                    Modifier.size(48.dp).testTag("appearance_reset"),
                ) {
                    Icon(Icons.Outlined.RestartAlt, Loc.pick("إعادة ضبط", "Reset"), Modifier.size(22.dp), tint = Ink)
                }
            }
        }

        SetLabel(Loc.pick("الثيم", "Theme"))
        SetCard(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            AppearanceSeg(
                listOf(
                    "system" to tr(R.string.s_f3d8cfb6),
                    "light" to tr(R.string.s_f9d987e7),
                    "dark" to tr(R.string.s_31546428),
                ),
                theme,
            ) { setTheme(it) }
        }

        SetLabel(Loc.pick("حجم النص", "Text size"))
        SetCard(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.FormatSize, null, Modifier.size(26.dp), tint = Ink)
                Spacer(Modifier.width(14.dp))
                Text(Loc.pick("حجم النص", "Text size"), Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Medium)
                Text("${AppScale.percent()}%", color = Muted, fontSize = 13.sp)
            }
            val sample = Loc.pick("أ", "A")
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(sample, color = Muted, fontSize = 12.sp)
                Slider(
                    value = AppScale.indexOf(AppScale.scale).toFloat(),
                    onValueChange = { AppScale.setStep(ctx, kotlin.math.round(it).toInt()) },
                    valueRange = 0f..(AppScale.STEPS.size - 1).toFloat(),
                    steps = AppScale.STEPS.size - 2,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).padding(horizontal = 8.dp).testTag("text_scale_slider"),
                )
                Text(sample, color = Ink, fontSize = 22.sp)
            }
        }

        SetLabel(Loc.pick("معاينة", "Preview"))
        SetCard(Modifier.padding(20.dp).heightIn(min = 160.dp)) {
            Text(Loc.pick("معاينة", "Preview"), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            PreviewBubble(user = true, "لخّصلي الاجتماع باختصار")
            PreviewBubble(user = false, "الاجتماع غطّى ثلاث نقاط: الميزانية، الموعد، والخطوة الجاية.")
            PreviewBubble(user = true, "Summarize the meeting in a few lines.")
            PreviewBubble(user = false, "The meeting covered budget, timing, and the next step.")
        }

        SetLabel(Loc.pick("القراءة", "Reading"))
        SetCard {
            AppearanceToggle(
                Loc.pick("التفاف أسطر الكود", "Wrap code lines"),
                Loc.pick("الأسطر الطويلة تلتف بدل التمرير جانبياً", "Long code lines wrap instead of scrolling sideways"),
                Icons.Outlined.WrapText,
                AppScale.codeWrap,
                "code_wrap_toggle",
            ) { AppScale.setCodeWrap(ctx, it) }
        }

        SetLabel(Loc.pick("الألوان والحركة", "Colours & motion"))
        SetCard {
            AccentColorsSettingsRow()
            SetDivider()
            var rm by androidx.compose.runtime.remember { mutableStateOf(Prefs.reduceMotion(ctx)) }
            AppearanceToggle(
                Loc.pick("تقليل الحركة", "Reduce motion"),
                Loc.pick("حركة أخف بكل التطبيق", "Lighter motion across the app"),
                Icons.Outlined.Animation,
                rm,
                "reduce_motion_toggle",
            ) { rm = it; Prefs.setReduceMotion(ctx, it); Prefs.reduceMotionOn = it }
            SetDivider()
            FirstRunTipsSettingsRow()
        }

        AppLock.SettingsSection(preview)
        PrivacyControls.Section(onDeleteAccount = {
            onDismiss()
            PrivacyControls.requestDelete()
        })
    }
}

@Composable
fun AppearanceToggle(label: String, sub: String, icon: ImageVector, on: Boolean, tag: String, enabled: Boolean = true, set: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { set(!on) }.heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 10.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).heightIn(min = 40.dp), verticalArrangement = Arrangement.Center) {
            Text(label, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (sub.isNotBlank()) Text(sub, color = W.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        SetSwitch(on, set, enabled = enabled)
    }
}

@Composable
private fun AppearanceSeg(opts: List<Pair<String, String>>, sel: String, onSel: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(if (IsDark) W.zinc100 else androidx.compose.ui.graphics.Color(0xFFE9E9EC)).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        opts.forEach { (k, l) ->
            val on = k == sel
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(11.dp))
                    .background(if (on) SetCardBg else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSel(k) }
                    .semantics { selected = on }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(l, color = if (on) Ink else W.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PreviewBubble(user: Boolean, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = if (user) Alignment.End else Alignment.Start,
    ) {
        Text(
            text,
            Modifier.widthIn(max = 300.dp).heightIn(min = 44.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (user) UserBubbleBg else W.zinc100)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            color = Ink, fontSize = 15.sp, lineHeight = 22.sp,
            style = androidx.compose.ui.text.TextStyle(
                textDirection = androidx.compose.ui.text.style.TextDirection.Content,
            ),
        )
    }
}
