package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * General-settings completion (approved preview/designs): the ten accent
 * colours, languages as their own screen, and the assistant-settings entry.
 * Same approved style as the rest of settings — light-gray page, grouped
 * white cards, bare outline icons, hairlines, gray chevrons, small floating
 * buttons, and the floating header rule (no title word; back card opposite
 * the three-dots card with options + app version).
 */

/** Full-screen settings sub-screen host, same pattern as the appearance screen. */
@Composable
internal fun SettingsSubScreen(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = SetBg) { content() }
    }
}

@Composable
internal fun SettingsSubColumn(tag: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(SetBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            // Top room after statusBarsPadding: without it the floating header
            // row (and the first card under it) sits clipped against the top.
            .padding(top = 12.dp, bottom = 28.dp)
            .testTag(tag),
    ) { content() }
}

/** «الألوان ›» row for the general settings card; value = current colour name + dot. */
@Composable
fun AccentColorsSettingsRow() {
    var open by remember { mutableStateOf(false) }
    SetRow(
        Loc.pick("الألوان", "Colors"),
        Icons.Outlined.ColorLens,
        value = Loc.pick(NajeAccent.option.nameAr, NajeAccent.option.nameEn),
    ) { open = true }
    if (open) SettingsSubScreen({ open = false }) { AccentColorsScreen { open = false } }
}

@Composable
fun AccentColorsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    SettingsSubColumn("accent_colors_screen") {
        AssistantCenteredHeader(Loc.pick("الألوان", "Colors"), onBack = onBack)
        SetLabel(Loc.pick("لون العناصر التفاعلية", "Interactive elements colour"))
        SetCard(Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
            ACCENT_OPTIONS.chunked(5).forEachIndexed { rowIdx, row ->
                if (rowIdx > 0) Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { a ->
                        val sel = a.id == NajeAccent.option.id
                        val c = a.color
                        Column(
                            Modifier.widthIn(min = 56.dp).clickable { NajeAccent.select(ctx, a) }
                                .semantics { selected = sel }
                                .testTag("accent_${a.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(52.dp).clip(CircleShape).background(c)
                                    .then(
                                        if (sel) Modifier.border(3.dp, c, CircleShape)
                                            .padding(4.dp).clip(CircleShape).background(c)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (sel) Icon(
                                    Icons.Outlined.Check, null, Modifier.size(24.dp),
                                    tint = if (a.darkText) Color(0xFF18181B) else Color.White,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                Loc.pick(a.nameAr, a.nameEn),
                                color = if (sel) Ink else W.muted,
                                fontSize = 13.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        Text(
            Loc.pick(
                "يتحكم هذا اللون بأزرار الإرسال والعناصر التفاعلية في التطبيق كله، ويتناسق مع الثيم الأسود أيضًا.",
                "This colour controls the send buttons and interactive elements across the whole app, and works with the dark theme too.",
            ),
            color = W.muted, fontSize = 14.sp, lineHeight = 21.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
        )
        SetLabel(Loc.pick("معاينة", "Preview"))
        SetCard(Modifier.padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    Loc.pick("تمام، جهّزت لك الملخص.", "Done, I prepared the summary for you."),
                    Modifier.clip(RoundedCornerShape(18.dp)).background(W.zinc100)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    color = Ink, fontSize = 15.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                    .border(1.dp, W.line, RoundedCornerShape(50))
                    .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(NajeAccent.color)
                        .testTag("accent_preview_send"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.ArrowUpward, Loc.pick("إرسال", "Send"), Modifier.size(20.dp), tint = NajeAccent.onColor)
                }
                Spacer(Modifier.weight(1f))
                Text(Loc.pick("اسأل مساعدك", "Ask your assistant"), color = W.muted, fontSize = 15.sp)
            }
        }
    }
}

/**
 * «إعدادات المساعد» entry inside general settings: opens the separate
 * assistant settings screen for the user's assistant. The profile editor
 * stays reachable from inside it; sign-out uses the app's existing path.
 */
@Composable
fun AssistantSettingsEntryRow(preview: Boolean, theme: String, setTheme: (String) -> Unit, onSignOut: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    SetRow(
        Loc.pick("إعدادات المساعد", "Assistant settings"),
        Icons.Outlined.SmartToy,
        Loc.pick("القنوات والموصّلات والخزنة", "Channels, connectors and vault"),
    ) { open = true }
    if (open) {
        SettingsSubScreen({ open = false }) {
            AssistantSettingsEntryHost(preview, theme, setTheme, onSignOut) { open = false }
        }
    }
}

@Composable
private fun AssistantSettingsEntryHost(
    preview: Boolean,
    theme: String,
    setTheme: (String) -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
) {
    var bot by remember { mutableStateOf<Bot?>(if (preview) Bots.samples.firstOrNull() else null) }
    var loadState by remember { mutableStateOf(if (preview) "ready" else "loading") } // loading|ready|empty|error
    var reload by remember { mutableIntStateOf(0) }
    var editingProfile by remember { mutableStateOf(false) }

    LaunchedEffect(preview, reload) {
        if (preview) return@LaunchedEffect
        loadState = "loading"
        runCatching { Bots.snapshot().bots.firstOrNull() }
            .onSuccess { found ->
                bot = found
                loadState = if (found == null) "empty" else "ready"
            }
            .onFailure { loadState = "error" }
    }

    val current = bot
    when {
        editingProfile && current != null -> BotProfile(
            preview = preview,
            start = current,
            isNew = false,
            onBack = { editingProfile = false },
            onSaved = { saved -> bot = saved; editingProfile = false },
            onLive = { editingProfile = false },
            // Re-fetch after a delete so a stale cache cannot keep showing the
            // assistant: the server is the source of truth for whether it is gone.
            onDeleted = { bot = null; editingProfile = false; loadState = "empty"; reload++ },
        )
        current != null && loadState == "ready" -> AssistantSettingsScreen(
            preview = preview,
            bot = current,
            theme = theme,
            setTheme = setTheme,
            onBack = onClose,
            onEditProfile = { editingProfile = true },
            onDeleted = { bot = null; loadState = "empty"; reload++ },
            onSignOut = { onClose(); onSignOut() },
        )
        else -> SettingsSubColumn("assistant_settings_entry") {
            AssistantCenteredHeader(
                Loc.pick("إعدادات المساعد", "Assistant settings"),
                onBack = onClose,
            )
            SetCard(Modifier.padding(20.dp)) {
                when (loadState) {
                    "loading" -> Row(verticalAlignment = Alignment.CenterVertically) {
                        NajeLoader(Modifier.size(22.dp), strokeWidth = 2.dp, color = NajeAccent.color)
                        Spacer(Modifier.width(12.dp))
                        Text(Loc.pick("جارٍ التحميل…", "Loading…"), color = Ink, fontSize = 15.sp)
                    }
                    "error" -> Column {
                        Text(
                            Loc.pick(
                                "ما قدرنا نجيب إعدادات مساعدك. تأكد من النت وجرّب مرة ثانية.",
                                "We couldn't load your assistant settings. Check your connection and try again.",
                            ),
                            color = Ink, fontSize = 15.sp, lineHeight = 22.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(NajeAccent.color)
                                .clickable { reload++ }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(
                                Loc.pick("جرّب مرة ثانية", "Try again"),
                                color = NajeAccent.onColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    else -> Text(
                        Loc.pick(
                            "لسا ما عندك مساعد. أنشئ مساعدك أولًا وبعدها بتقدر تعدّل إعداداته من هون.",
                            "You don't have an assistant yet. Create your assistant first, then you can change its settings here.",
                        ),
                        color = Ink, fontSize = 15.sp, lineHeight = 22.sp,
                    )
                }
            }
        }
    }
}

/** «أداة» row in the app section: pins the Naje home-screen widget. */
@Composable
fun WidgetSettingsRow() {
    val ctx = LocalContext.current
    SetRow(
        Loc.pick("أداة", "Widget"),
        Icons.Outlined.Widgets,
        Loc.pick("أداة ناجي على الشاشة الرئيسية", "Naje widget on your home screen"),
    ) {
        val asked = NajeWidget.requestPin(ctx)
        android.widget.Toast.makeText(
            ctx,
            if (asked) {
                Loc.pick("اختار مكان الأداة على شاشتك الرئيسية.", "Pick a spot for the widget on your home screen.")
            } else {
                Loc.pick(
                    "مشغّلك ما بيدعم الإضافة من هون. اضغط مطوّلًا على الشاشة الرئيسية وأضف أداة ناجي.",
                    "Your launcher can't add it from here. Long-press the home screen and add the Naje widget.",
                )
            },
            android.widget.Toast.LENGTH_LONG,
        ).show()
    }
}
