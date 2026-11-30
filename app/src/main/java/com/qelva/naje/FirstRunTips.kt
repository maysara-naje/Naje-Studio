package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * Four one-time coach marks: long-press a chat, swipe to reply, the + sheet, and voice.
 * Each is dismissed on its own; «تخطّي الكل» retires the rest, and settings can replay them.
 */
object FirstRunTips {
    var replayTick by mutableIntStateOf(0)
        private set
    private fun p(c: Context) = c.getSharedPreferences("naje_tips", Context.MODE_PRIVATE)
    private fun key(k: String) = "tip_$k"

    data class Tip(val key: String, val title: String, val body: String, val icon: ImageVector)

    val tips: List<Tip> get() = listOf(
        Tip("longpress",
            if (Lang.en) "Long-press a chat" else "اضغط مطوّل على محادثة",
            if (Lang.en) "Pin, rename, move to a project, archive or delete it." else "ثبّتها، غيّر اسمها، انقلها لمشروع، أرشفها أو احذفها.", Icons.Outlined.TouchApp),
        Tip("swipe",
            if (Lang.en) "Swipe to reply" else "اسحب على الرسالة للرد",
            if (Lang.en) "Swipe a message sideways to quote it in your reply." else "اسحب الرسالة على الجنب وبتقتبسها بردّك.", Icons.Outlined.Swipe),
        Tip("plus",
            if (Lang.en) "Start from +" else "ابدأ من +",
            if (Lang.en) "The + sheet opens every studio and chat type in one place." else "زر + بيفتح كل الاستوديوهات وأنواع الدردشة بمكان واحد.", Icons.Outlined.AddCircleOutline),
        Tip("voice",
            if (Lang.en) "Talk instead of typing" else "احكي بدل ما تكتب",
            if (Lang.en) "Tap the mic in the composer to dictate; the words land in the box first." else "اضغط المايك جنب صندوق الكتابة، والكلام بينزل بالنص قبل الإرسال.", Icons.Outlined.Mic),
    )

    fun seen(ctx: Context, key: String) = p(ctx).getBoolean(key(key), false)
    fun markSeen(ctx: Context, key: String) { p(ctx).edit().putBoolean(key(key), true).apply() }
    fun reset(ctx: Context) { p(ctx).edit().clear().apply(); replayTick++ }
    fun anyUnseen(ctx: Context) = tips.any { !seen(ctx, it.key) }

    @Composable fun Host(preview: Boolean) {
        if (preview) return
        val ctx = LocalContext.current
        var current by remember { mutableStateOf<Tip?>(null) }
        LaunchedEffect(replayTick) {
            kotlinx.coroutines.delay(1400)
            current = tips.firstOrNull { !seen(ctx, it.key) }
        }
        val tip = current ?: return
        fun next() { current = tips.firstOrNull { it.key != tip.key && !seen(ctx, it.key) } }
        Dialog(onDismissRequest = {
            markSeen(ctx, tip.key); next()
        }) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Tile).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(tip.icon, null, Modifier.size(22.dp), tint = Ink)
                    Text(
                        if (Lang.en) "A quick tip" else "نصيحة سريعة",
                        Modifier.padding(start = 8.dp), color = Muted, fontSize = 12.sp,
                    )
                }
                Text(tip.title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 23.sp)
                Text(tip.body, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                    Text(
                        if (Lang.en) "Skip all" else "تخطّي الكل",
                        Modifier.clip(RoundedCornerShape(10.dp)).clickable { tips.forEach { markSeen(ctx, it.key) }; current = null }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (Lang.en) "Got it" else "تمام",
                        Modifier.padding(start = 6.dp).clip(RoundedCornerShape(10.dp)).background(Ink)
                            .clickable { markSeen(ctx, tip.key); next() }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        color = Paper, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** «أعد عرض النصائح» row for settings. */
@Composable fun FirstRunTipsSettingsRow() {
    val ctx = LocalContext.current
    SetRow(
        if (Lang.en) "Replay the tips" else "أعد عرض النصائح",
        Icons.Outlined.Lightbulb,
        if (Lang.en) "The four first-run coach marks" else "تلميحات البداية الأربع",
    ) {
        FirstRunTips.reset(ctx)
        android.widget.Toast.makeText(ctx, if (Lang.en) "Tips will show again." else "النصائح رح تظهر مرة ثانية.", android.widget.Toast.LENGTH_SHORT).show()
    }
}
