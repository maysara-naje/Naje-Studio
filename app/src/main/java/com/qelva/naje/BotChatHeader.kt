package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

/**
 * Bot chat header from the owner's screenshots: floating and see-through.
 * Back button (round) on the start side, the animated bot face in the middle with a small name pill under it,
 * and a pill on the other side with new chat and the three-dot menu.
 */
@Composable
internal fun BotChatHeader(
    bot: Bot,
    running: Boolean,
    onBack: () -> Unit,
    onNewChat: () -> Unit,
    onProfile: () -> Unit,
    onSearch: () -> Unit,
    onShare: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val glass = Color.White.copy(alpha = 0.82f)
    val edge = Color(0x14000000)
    Box(Modifier.fillMaxWidth().height(64.dp).zIndex(2f).padding(horizontal = 12.dp, vertical = 4.dp)) {
        // start side: back
        Box(
            Modifier.align(Alignment.CenterStart).size(52.dp).clip(CircleShape).background(glass).border(1.dp, edge, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, if (Lang.en) "Back" else "رجوع", tint = W.ink, modifier = Modifier.size(24.dp)) }

        // middle: 3D robot (D2/D3 variant from the bot colour; BotMark fallback
        // inside AssistantRobot) + name pill. D5 restyles this bar later.
        Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            AssistantRobot(
                variant = AssistantVariant.resolve(bot.variant, bot.color, IsDark),
                size = 56.dp,
                working = running,
                fallbackKind = bot.avatar,
                fallbackColor = bot.color,
                fallbackSpec = bot.avatarSpec,
            )
            Text(
                bot.name.ifBlank { if (Lang.en) "Bot" else "مساعد" },
                color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.offset(y = (-4).dp).widthIn(max = 160.dp).clip(RoundedCornerShape(50)).background(Color.White).border(1.dp, edge, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            )
        }

        // end side: new chat + menu in one pill
        Row(
            Modifier.align(Alignment.CenterEnd).height(52.dp).clip(RoundedCornerShape(26.dp)).background(glass).border(1.dp, edge, RoundedCornerShape(26.dp)).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onNewChat), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.EditNote, if (Lang.en) "New chat" else "محادثة جديدة", tint = W.ink, modifier = Modifier.size(26.dp))
            }
            Box {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { menu = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.MoreVert, if (Lang.en) "More" else "المزيد", tint = W.ink, modifier = Modifier.size(24.dp))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(Color.White, RoundedCornerShape(24.dp)).widthIn(min = 250.dp)) {
                    @Composable fun item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, go: () -> Unit) =
                        DropdownMenuItem(
                            text = { Text(label, color = W.ink, fontSize = 16.sp) },
                            trailingIcon = { Icon(icon, null, tint = W.ink, modifier = Modifier.size(24.dp)) },
                            onClick = { menu = false; go() },
                            modifier = Modifier.height(56.dp),
                        )
                    item(if (Lang.en) "View profile" else "عرض الملف الشخصي", Icons.Outlined.Person, onProfile)
                    item(if (Lang.en) "Rename" else "إعادة التسمية", Icons.Outlined.Edit, onProfile)
                    item(if (Lang.en) "Search in chat" else "البحث في الدردشة", Icons.Outlined.Search, onSearch)
                    item(if (Lang.en) "Share as template…" else "مشاركة كقالب…", Icons.Outlined.Reply, onShare)
                    item(if (Lang.en) "Assistant settings" else "إعدادات المساعد", Icons.Outlined.Settings, onProfile)
                }
            }
        }
    }
}
