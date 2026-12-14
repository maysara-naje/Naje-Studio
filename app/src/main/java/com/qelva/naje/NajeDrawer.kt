package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clipToBounds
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
    Column(Modifier.fillMaxHeight().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f)) { WProfileCard(preview, open) { onAccount() } }
            val topBtnMod = if (IsDark) Modifier.clip(CircleShape).background(Color(0xFF2F2F2F)).border(1.dp, Color(0xFF3A3A3A), CircleShape) else Modifier
            val topTint = if (IsDark) Color.White else W.zinc700
            Box(topBtnMod, contentAlignment = Alignment.Center) {
                WIconBtn(Icons.Outlined.NotificationsNone, if (Lang.en) "Notifications" else "الإشعارات", size = 32.dp, glyph = 16.dp, tint = topTint) { onNotif() }
            }
            Box(topBtnMod, contentAlignment = Alignment.Center) {
                WIconBtn(LuPanelRight, if (Lang.en) "Close" else "إغلاق", size = 32.dp, glyph = 16.dp, tint = topTint) { onClose() }
            }
        }
        // B (229): «محادثة جديدة» keeps its own lane — spacing below and the menu scroll is clipped so cards never ride over it.
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { WPrimaryButton(if (Lang.en) "New chat" else "محادثة جديدة") { onNewSpace() } }
            Box(Modifier.size(40.dp).then(
                when {
                    tempOn && IsDark -> Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFFBBF24))
                    tempOn -> Modifier.clip(RoundedCornerShape(12.dp)).background(W.ink)
                    IsDark -> Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF2F2F2F)).border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(12.dp))
                    else -> Modifier.najeGlass(12.dp, 4.dp)
                },
            ).clickable(onClick = onTemp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.VisibilityOff, if (Lang.en) "Temporary chat" else "دردشة مؤقتة", Modifier.size(16.dp), tint = if (tempOn) W.inverse else W.ink) }
        }
        val dScroll = rememberScrollState()
        if (scrollBottom) LaunchedEffect(dScroll.maxValue) { if (dScroll.maxValue > 0) dScroll.scrollTo(dScroll.maxValue) }
        Column(Modifier.weight(1f).clipToBounds().verticalScroll(dScroll).padding(horizontal = 12.dp)) {
            Spacer(Modifier.height(4.dp))
            val modes = buildList {
                add(Triple("image", if (Lang.en) "Image" else "صورة", LuImage))
                add(Triple("video", if (Lang.en) "Video" else "فيديو", LuFilm))
                add(Triple("voice", if (Lang.en) "Voice" else "صوت", LuMic))
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (IsDark) Color(0xFF212121) else Color(0x0C09090B)).border(1.dp, if (IsDark) Color(0xFF3A3A3A) else Color(0x1409090B), RoundedCornerShape(16.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                modes.forEach { (id, label, icon) ->
                    Row(Modifier.weight(1f).height(36.dp).then(
                        if (IsDark) Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF2F2F2F)).border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(12.dp))
                        else Modifier.najeGlass(12.dp, 2.dp),
                    ).clickable { onQuick(id) }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(14.dp), tint = W.ink); Spacer(Modifier.width(4.dp)); Text(label, color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) } }
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().najeGlass(16.dp, 4.dp)) {
                Compact(LuFolder, if (Lang.en) "Projects" else "مشاريعك") { onStudio("projects") }
                Compact(LuImage, if (Lang.en) "Library" else "المكتبة") { onFiles() }
                Compact(LuStar, if (Lang.en) "Favorites" else "المفضلة") { onStudio("favorites") }
                Compact(LuSparkles, if (Lang.en) "Skill creator" else "صانع المهارات") { onSkill() }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (Lang.en) "Studios" else "الاستوديوهات", Modifier.weight(1f), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(if (Lang.en) "All studios" else "كل الاستوديوهات", Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onStudios).padding(horizontal = 6.dp, vertical = 4.dp), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bento(Modifier.weight(1f), BUILD_NAME, if (Lang.en) "Sites & apps" else "مواقع وتطبيقات", "Build", { NajeAgentMark("build", 26.dp) }) { onStudio("build") }
                Bento(Modifier.weight(1f), if (Lang.en) "Naje Agent" else "وكيل ناجي", if (Lang.en) "Autonomous missions" else "مهام مستقلة", "Agent", { NajeAgentMark("agent", 26.dp) }) { onStudio("agent") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bento(Modifier.weight(1f), if (Lang.en) "Naje Developer" else "ناجي المطوّر", if (Lang.en) "Code & sandbox" else "كود وساندبوكس", "Dev", { NajeAgentMark("developer", 26.dp) }) { onStudio("developer") }
                Bento(Modifier.weight(1f), if (Lang.en) "UI Design" else "تصميم الواجهات", if (Lang.en) "Interactive UI" else "واجهات تفاعلية", "UI", { Pod(LuLayoutPanel) }) { onStudio("uidesign") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bento(Modifier.weight(1f), if (Lang.en) "Naje Brand" else "ناجي براند", if (Lang.en) "Identity and marks" else "هوية وشعارات", "Brand", { NajeAgentMark("brand", 26.dp) }) { onStudio("brand") }
                Bento(Modifier.weight(1f), if (Lang.en) "Ad By Naje" else "Ad By Naje", if (Lang.en) "Agency-grade ads" else "إعلانات", "Ad", { Pod(Icons.Outlined.Movie) }) { onStudio("ad") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bento(Modifier.weight(1f), if (Lang.en) "Creatively" else "الاستوديو الإبداعي", if (Lang.en) "Design studio" else "استوديو التصميم", "Studio", { Pod(LuPalette) }) { onStudio("creative") }
                Bento(Modifier.weight(1f), if (Lang.en) "Naje Pro" else "ناجي برو", if (Lang.en) "Super assistant" else "المساعد الفائق", "Pro", { Pod(Icons.Outlined.AutoAwesome) }) { onStudio("pro") }
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().najeGlass(16.dp, 4.dp)) {
                Compact(Icons.Outlined.Badge, if (Lang.en) "CV" else "السيرة الذاتية") { onStudio("cv") }
                Compact(Icons.Outlined.MenuBook, if (Lang.en) "Learn" else "تعلّم") { onStudio("learn") }
                Compact(Icons.Outlined.EditNote, if (Lang.en) "Prompt" else "برومبت") { onStudio("prompt") }
                Compact(Icons.Outlined.MenuBook, if (Lang.en) "Sources" else "المصادر") { onStudio("source") }
                if (UserFlags.motion) Compact(LuFilm, "Naje Motion") { onStudio("ident") }
            }
            bots()
            runs()
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (Lang.en) "Recent chats" else "الدردشات الأخيرة", Modifier.weight(1f).padding(horizontal = 4.dp), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(if (Lang.en) "All" else "عرض الكل", Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAllChats).padding(horizontal = 8.dp, vertical = 4.dp), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            history()
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { WDrawerRow({ WDrawerIcon(Icons.Outlined.Settings, W.icon) }, if (Lang.en) "Settings" else "الإعدادات", bold = true) { onAccount() } }
                Text(if (Lang.en) "Top up" else "شحن", Modifier.clip(RoundedCornerShape(8.dp)).background(W.ink).clickable(onClick = onStore).padding(horizontal = 10.dp, vertical = 6.dp), color = W.inverse, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable private fun Bento(modifier: Modifier, title: String, sub: String, badge: String, mark: @Composable () -> Unit, onClick: () -> Unit) =
    Column(modifier.height(74.dp).najeGlass(16.dp, 4.dp).clickable(onClick = onClick).padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            mark()
            Text(badge, color = W.muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Column {
            Text(title, color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = W.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

@Composable private fun Pod(icon: ImageVector) =
    Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFF09090B)), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(14.dp), tint = if (IsDark) W.ink else Color.White)
    }

@Composable private fun Compact(icon: ImageVector, label: String, onClick: () -> Unit) =
    WDrawerRow({ WDrawerIcon(icon) }, label, onClick = onClick)
