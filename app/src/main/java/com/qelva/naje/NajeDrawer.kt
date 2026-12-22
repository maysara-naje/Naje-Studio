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
                WIconBtn(Icons.Outlined.NotificationsNone, Loc.pick("الإشعارات", "Notifications"), size = 32.dp, glyph = 16.dp, tint = topTint) { onNotif() }
            }
            Box(topBtnMod, contentAlignment = Alignment.Center) {
                WIconBtn(LuPanelRight, Loc.pick("إغلاق", "Close"), size = 32.dp, glyph = 16.dp, tint = topTint) { onClose() }
            }
        }
        // B (229): «محادثة جديدة» keeps its own lane — spacing below and the menu scroll is clipped so cards never ride over it.
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { WPrimaryButton(Loc.pick("محادثة جديدة", "New chat")) { onNewSpace() } }
            Box(Modifier.size(40.dp).then(
                when {
                    tempOn && IsDark -> Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFFBBF24))
                    tempOn -> Modifier.clip(RoundedCornerShape(12.dp)).background(W.ink)
                    IsDark -> Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF2F2F2F)).border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(12.dp))
                    else -> Modifier.najeGlass(12.dp, 4.dp)
                },
            ).clickable(onClick = onTemp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.VisibilityOff, Loc.pick("دردشة مؤقتة", "Temporary chat"), Modifier.size(16.dp), tint = if (tempOn) W.inverse else W.ink) }
        }
        val dScroll = rememberScrollState()
        if (scrollBottom) LaunchedEffect(dScroll.maxValue) { if (dScroll.maxValue > 0) dScroll.scrollTo(dScroll.maxValue) }
        Column(Modifier.weight(1f).clipToBounds().verticalScroll(dScroll).padding(horizontal = 12.dp)) {
            Spacer(Modifier.height(4.dp))
            val modes = buildList {
                add(Triple("image", Loc.pick("صورة", "Image"), LuImage))
                add(Triple("video", Loc.pick("فيديو", "Video"), LuFilm))
                add(Triple("voice", Loc.pick("صوت", "Voice"), LuMic))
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
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(16.dp)).padding(vertical = 4.dp)) {
                Compact(LuFolder, Loc.pick("مشاريعك", "Projects")) { onStudio("projects") }
                Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(LuImage, Loc.pick("المكتبة", "Library")) { onFiles() }
                Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(LuStar, Loc.pick("المفضلة", "Favorites")) { onStudio("favorites") }
                Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(LuSparkles, Loc.pick("صانع المهارات", "Skill creator")) { onSkill() }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Loc.pick("الاستوديوهات", "Studios"), Modifier.weight(1f), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(Loc.pick("كل الاستوديوهات", "All studios"), Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onStudios).padding(horizontal = 6.dp, vertical = 4.dp), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bento(Modifier.weight(1f), BUILD_NAME, Loc.pick("مواقع وتطبيقات", "Sites & apps"), "Build", { NajeAgentMark("build", 26.dp) }) { onStudio("build") }
                Bento(Modifier.weight(1f), Loc.pick("تصميم الواجهات", "UI Design"), Loc.pick("واجهات تفاعلية", "Interactive UI"), "UI", { Pod(LuLayoutPanel) }) { onStudio("uidesign") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bento(Modifier.weight(1f), Loc.pick("ناجي براند", "Naje Brand"), Loc.pick("هوية وشعارات", "Identity and marks"), "Brand", { NajeAgentMark("brand", 26.dp) }) { onStudio("brand") }
                Bento(Modifier.weight(1f), Loc.pick("Ad By Naje", "Ad By Naje"), Loc.pick("إعلانات", "Agency-grade ads"), "Ad", { Pod(Icons.Outlined.Movie) }) { onStudio("ad") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bento(Modifier.weight(1f), Loc.pick("الاستوديو الإبداعي", "Creatively"), Loc.pick("استوديو التصميم", "Design studio"), "Studio", { Pod(LuPalette) }) { onStudio("creative") }
                Bento(Modifier.weight(1f), Loc.pick("ناجي برو", "Naje Pro"), Loc.pick("المساعد الفائق", "Super assistant"), "Pro", { Pod(Icons.Outlined.AutoAwesome) }) { onStudio("pro") }
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(16.dp)).padding(vertical = 4.dp)) {
                Compact(Icons.Outlined.Badge, Loc.pick("السيرة الذاتية", "CV")) { onStudio("cv") }
                Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(Icons.Outlined.MenuBook, Loc.pick("تعلّم", "Learn")) { onStudio("learn") }
                Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(Icons.Outlined.EditNote, Loc.pick("برومبت", "Prompt")) { onStudio("prompt") }
                Box(Modifier.fillMaxWidth().padding(start = 42.dp).height(1.dp).background(W.line.copy(alpha = .6f)))
                Compact(Icons.Outlined.MenuBook, Loc.pick("المصادر", "Sources")) { onStudio("source") }
                if (UserFlags.motion) Compact(LuFilm, "Naje Motion") { onStudio("ident") }
            }
            bots()
            runs()
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Loc.pick("الدردشات الأخيرة", "Recent chats"), Modifier.weight(1f).padding(horizontal = 4.dp), color = W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(Loc.pick("عرض الكل", "All"), Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAllChats).padding(horizontal = 8.dp, vertical = 4.dp), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            history()
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { WDrawerRow({ WDrawerIcon(Icons.Outlined.Settings, W.icon) }, Loc.pick("الإعدادات", "Settings"), bold = true) { onAccount() } }
                Text(Loc.pick("شحن", "Top up"), Modifier.clip(RoundedCornerShape(8.dp)).background(W.ink).clickable(onClick = onStore).padding(horizontal = 10.dp, vertical = 6.dp), color = W.inverse, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable private fun Bento(modifier: Modifier, title: String, sub: String, badge: String, mark: @Composable () -> Unit, onClick: () -> Unit) =
    Column(modifier.height(74.dp).clip(RoundedCornerShape(16.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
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
