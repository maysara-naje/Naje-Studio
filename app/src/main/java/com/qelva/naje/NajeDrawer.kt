package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Floating command drawer. Routes are the real studio ids — nothing here is a new product. */
@Composable
fun NajeDrawer(
    preview: Boolean,
    tempOn: Boolean,
    onClose: () -> Unit,
    onStudios: () -> Unit,
    onNotif: () -> Unit,
    onAccount: () -> Unit,
    onStore: () -> Unit,
    onNewSpace: () -> Unit,
    onTemp: () -> Unit,
    onStudio: (String) -> Unit,
    onFiles: () -> Unit,
    onSkill: () -> Unit,
    onQuick: (String) -> Unit,
    onAllChats: () -> Unit,
    scrollBottom: Boolean = false,
    open: Boolean = true,
    runs: @Composable () -> Unit,
    bots: @Composable () -> Unit,
    history: @Composable () -> Unit,
) {
    // Owner 12/07 (t1386u): exact port of the web Dashboard sidebarContent (mobile slide-out drawer).
    // Header row with logo + close and a bottom hairline; scroll area p-3 space-y-3; groups split by border-t zinc-200/60.
    val hair = if (IsDark) Color(0x99272727) else Color(0x99E4E4E7)
    Column(Modifier.fillMaxHeight().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_logo), null, Modifier.size(24.dp), tint = W.ink)
                Spacer(Modifier.width(10.dp))
                Text(if (Lang.en) "Naje AI" else "ناجي AI", color = if (IsDark) Color.White else Color(0xFF18181B), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            WIconBtn(Icons.Outlined.NotificationsNone, if (Lang.en) "Notifications" else "الإشعارات", size = 28.dp, glyph = 16.dp, tint = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF71717A)) { onNotif() }
            WIconBtn(LuPanelRight, if (Lang.en) "Close" else "إغلاق", size = 28.dp, glyph = 16.dp, tint = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF71717A)) { onClose() }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (IsDark) Color(0xCC27272A) else Color(0xCCE4E4E7)))
        val dScroll = rememberScrollState()
        if (scrollBottom) LaunchedEffect(dScroll.maxValue) { if (dScroll.maxValue > 0) dScroll.scrollTo(dScroll.maxValue) }
        Column(Modifier.weight(1f).verticalScroll(dScroll).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Group 1: account card (h48 r12 white, border zinc-200/80).
            WProfileCard(preview, open) { onAccount() }
            // Group 2: new chat (flex-1 h40 r12 zinc-900) + temp chat (h40 w40 r12 white, border zinc-200).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { WPrimaryButton(if (Lang.en) "New chat" else "محادثة جديدة") { onNewSpace() } }
                val tb = if (tempOn) (if (IsDark) Color.White else Color(0xFF18181B)) else (if (IsDark) Color(0xFF18181B) else Color.White)
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tb).border(1.dp, if (IsDark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), RoundedCornerShape(12.dp)).clickable(onClick = onTemp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.VisibilityOff, if (Lang.en) "Temporary chat" else "دردشة مؤقتة", Modifier.size(16.dp),
                        tint = if (tempOn) (if (IsDark) Color(0xFF18181B) else Color.White) else (if (IsDark) Color(0xFFF4F4F5) else Color(0xFF27272A))) }
            }
            // Quick types: grid-cols-3 gap-1 r16 p1, zinc-900/4 bg; buttons h36 r12 white shadow-sm 12/600.
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (IsDark) Color(0x4D000000) else Color(0x0A18181B)).border(1.dp, if (IsDark) Color.White.copy(.10f) else Color(0xCCE4E4E7), RoundedCornerShape(16.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(Triple("image", if (Lang.en) "Image" else "صورة", LuImage), Triple("video", if (Lang.en) "Video" else "فيديو", LuFilm), Triple("voice", if (Lang.en) "Voice" else "صوت", LuMic)).forEach { (id, label, icon) ->
                    Row(Modifier.weight(1f).height(36.dp).shadow(1.dp, RoundedCornerShape(12.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000)).clip(RoundedCornerShape(12.dp)).background(if (IsDark) Color(0xFF18181B) else Color.White)
                        .border(1.dp, if (IsDark) Color.White.copy(.10f) else Color.White.copy(.7f), RoundedCornerShape(12.dp)).clickable { onQuick(id) }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(14.dp), tint = if (IsDark) Color.White else Color(0xFF18181B)); Spacer(Modifier.width(4.dp))
                        Text(label, color = if (IsDark) Color.White else Color(0xFF18181B), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) } }
            }
            // Group 3: core navigation (h36 r8 rows, 12/500 zinc-600; tinted 24dp tiles for studios).
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                WebNavRow({ Icon(LuFolder, null, Modifier.size(16.dp), tint = Color(0xFF71717A)) }, if (Lang.en) "Projects" else "مشاريعك") { onStudio("projects") }
                WebNavRow({ WebTile(LuPalette, Color(0xFFD946EF)) }, if (Lang.en) "Creative studio" else "الاستوديو الإبداعي") { onStudio("creative") }
                WebNavRow({ WebTile(Icons.Outlined.Movie, Color(0xFFF59E0B)) }, "Ad By Naje") { onStudio("ad") }
                WebNavRow({ WebTile(LuPalette, Color(0xFF10B981)) }, if (Lang.en) "Naje Brand" else "ناجي براند") { onStudio("brand") }
                if (UserFlags.motion) WebNavRow({ WebTile(LuFilm, Color(0xFF6366F1)) }, "Naje Motion") { onStudio("ident") }
                // App-only studio doors the web opens from its new-chat modal; same row style so the drawer stays one system.
                WebNavRow({ WebTile(LuHammer, Color(0xFF18181B)) }, BUILD_NAME) { onStudio("build") }
                WebNavRow({ WebTile(LuBotIcon, Color(0xFF4F46E5)) }, if (Lang.en) "Naje Agent" else "وكيل ناجي") { onStudio("agent") }
                WebNavRow({ WebTile(LuCode2, Color(0xFF059669)) }, if (Lang.en) "Naje Developer" else "ناجي المطوّر") { onStudio("developer") }
                WebNavRow({ WebTile(LuLayoutPanel, Color(0xFF0EA5E9)) }, if (Lang.en) "UI Design" else "تصميم الواجهات") { onStudio("uidesign") }
                WebNavRow({ WebTile(Icons.Outlined.AutoAwesome, Color(0xFF7C3AED)) }, if (Lang.en) "Naje Pro" else "ناجي برو") { onStudio("pro") }
                WebNavRow({ WebTile(Icons.Outlined.Badge, Color(0xFF2563EB)) }, if (Lang.en) "CV" else "السيرة الذاتية") { onStudio("cv") }
                WebNavRow({ Icon(Icons.Outlined.MenuBook, null, Modifier.size(16.dp), tint = Color(0xFF71717A)) }, if (Lang.en) "Learn" else "تعلّم") { onStudio("learn") }
                WebNavRow({ Icon(Icons.Outlined.EditNote, null, Modifier.size(16.dp), tint = Color(0xFF71717A)) }, if (Lang.en) "Prompt" else "برومبت") { onStudio("prompt") }
                WebNavRow({ Icon(Icons.Outlined.MenuBook, null, Modifier.size(16.dp), tint = Color(0xFF71717A)) }, if (Lang.en) "Sources" else "المصادر") { onStudio("source") }
                WebNavRow({ Icon(LuSparkles, null, Modifier.size(16.dp), tint = Color(0xFF71717A)) }, if (Lang.en) "Skill creator" else "صانع المهارات") { onSkill() }
                WebNavRow({ Icon(LuPanelRight, null, Modifier.size(16.dp), tint = Color(0xFF71717A)) }, if (Lang.en) "All studios" else "كل الاستوديوهات") { onStudios() }
                bots()
            }
            // Group 4: library.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(hair)); Spacer(Modifier.height(6.dp))
                WebGroupLabel(if (Lang.en) "Library" else "المكتبة")
                WebNavRow({ Icon(LuImage, null, Modifier.size(16.dp), tint = Color(0xFF71717A)) }, if (Lang.en) "Images & videos" else "الصور والفيديوهات") { onFiles() }
            }
            // Group 5: favorites (amber star).
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(hair)); Spacer(Modifier.height(8.dp))
                WebNavRow({ Icon(LuStar, null, Modifier.size(16.dp), tint = Color(0xFFF59E0B)) }, if (Lang.en) "Favorites" else "المفضلة") { onStudio("favorites") }
            }
            runs()
            // Group 6: recent chats.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(hair)); Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (Lang.en) "Recent chats" else "الدردشات الأخيرة", Modifier.weight(1f), color = Color(0xFF71717A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(if (Lang.en) "All" else "عرض الكل", Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAllChats).padding(horizontal = 8.dp, vertical = 2.dp), color = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF27272A), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
                history()
            }
        }
        // Footer: settings link + top up (web sidebar footer, border-t).
        Box(Modifier.fillMaxWidth().height(1.dp).background(hair))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { WebNavRow({ Icon(LuSettings, null, Modifier.size(16.dp), tint = Color(0xFF71717A)) }, if (Lang.en) "Settings" else "الإعدادات") { onAccount() } }
            Text(if (Lang.en) "Top up" else "شحن", Modifier.clip(RoundedCornerShape(8.dp)).background(if (IsDark) Color.White else Color(0xFF18181B)).clickable(onClick = onStore).padding(horizontal = 10.dp, vertical = 6.dp), color = if (IsDark) Color(0xFF18181B) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable private fun WebGroupLabel(t: String) =
    Text(t, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), color = Color(0xFF71717A), fontSize = 11.sp, fontWeight = FontWeight.Bold)

/** Web sidebar link: h36 px12 r8, 12/500 zinc-600 (dark zinc-400), gap 10. */
@Composable private fun WebNavRow(icon: @Composable () -> Unit, label: String, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        icon(); Spacer(Modifier.width(10.dp))
        Text(label, color = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF52525B), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

/** Web studio tile: 24dp r8, brand/10 bg, brand/20 border. */
@Composable private fun WebTile(icon: ImageVector, c: Color) =
    Box(Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(c.copy(alpha = .10f)).border(1.dp, c.copy(alpha = .20f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(15.dp), tint = if (c == Color(0xFF18181B) && IsDark) Color.White else c)
    }

