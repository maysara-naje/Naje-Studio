package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Bot page from the owner's screenshots: back and ⋮, big avatar with the star, name, «تعديل» pill,
 * tabs «نشاط» / «المكتبة», rounded cards (routines, the bot's computer, alerts).
 * Editing and the computer details stay in BotProfile and the live screen.
 */
@Composable
fun BotPage(bot: Bot, onBack: () -> Unit, onEdit: () -> Unit, onComputer: () -> Unit, onChanged: (Bot) -> Unit) = SystemFontTheme {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("activity") }
    var alerts by remember(bot.id) { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    val bg = Color(0xFFF4F4F4)
    val card = Color(0xFFFCFCFC)
    val en = Lang.en
    Column(Modifier.fillMaxSize().background(bg).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = W.ink) }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, null, tint = W.ink) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(Color.White, RoundedCornerShape(28.dp)).widthIn(min = 260.dp)) {
                    @Composable fun item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, go: () -> Unit) = DropdownMenuItem(
                        text = { Text(label, color = W.ink, fontSize = 17.sp) },
                        trailingIcon = { Icon(icon, null, tint = W.ink, modifier = Modifier.size(24.dp)) },
                        onClick = { menu = false; go() }, modifier = Modifier.height(56.dp),
                    )
                    item(if (en) "Edit instructions" else "تعديل التعليمات", Icons.Outlined.Edit, onEdit)
                    item(if (en) "Replace the main assistant…" else "استبدال الـ Assistant الرئيسي…", Icons.Outlined.SwapHoriz) {
                        scope.launch {
                            runCatching { Bots.update(bot.id, JSONObject().put("pinned", true)) }
                                .onSuccess { res -> onChanged(res.optJSONObject("bot")?.toBot() ?: bot.copy(pinned = true)) }
                                .onFailure { toast = it.message }
                        }
                    }
                    item(if (en) "Copy ID" else "نسخ المعرّف", Icons.Outlined.ContentCopy) { copyToClipboard(ctx, bot.name, bot.id); toast = if (en) "ID copied" else "اننسخ المعرّف" }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                BotMark(bot.avatar, bot.color, 112.dp, state = faceOf(bot), spec = bot.avatarSpec)
                if (bot.pinned) Box(Modifier.align(Alignment.BottomEnd).size(36.dp).clip(CircleShape).background(bg).padding(3.dp).clip(CircleShape).background(Color(0xFFFF9500)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Star, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(bot.name.ifBlank { if (en) "Bot" else "مساعد" }, color = W.ink, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            Text(if (en) "Edit" else "تعديل", color = W.ink, fontSize = 17.sp, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFE9E9EA)).clickable(onClick = onEdit).padding(horizontal = 28.dp, vertical = 14.dp))
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("activity" to (if (en) "Activity" else "نشاط"), "library" to (if (en) "Library" else "المكتبة")).forEach { (id, label) ->
                    val on = tab == id
                    Text(label, color = if (on) W.ink else W.muted, fontSize = 17.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Color.White else Color.Transparent).clickable { tab = id }.padding(horizontal = 26.dp, vertical = 12.dp))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (tab == "activity") {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(card).clickable(onClick = onEdit).padding(horizontal = 24.dp, vertical = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Schedule, null, tint = W.ink, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(if (en) "Routines" else "الروتينات", color = W.ink, fontSize = 19.sp, modifier = Modifier.weight(1f))
                    if (bot.routines.isNotEmpty()) Text("${bot.routines.size}", color = W.muted, fontSize = 15.sp)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = W.muted)
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(card).clickable(onClick = onComputer).padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (en) "Assistant computer" else "حاسوب المساعد", color = W.ink, fontSize = 19.sp)
                        Text(if (bot.machine == "sleeping") (if (en) "Asleep" else "نائم") else (if (en) "Awake" else "مستيقظ"), color = W.muted, fontSize = 15.sp)
                    }
                    Box(Modifier.width(120.dp).height(76.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFBDBDBD)))
                }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(card).padding(horizontal = 24.dp, vertical = 22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (en) "Alerts" else "التنبيهات", color = W.ink, fontSize = 19.sp, modifier = Modifier.weight(1f))
                        Switch(checked = alerts, onCheckedChange = { alerts = it }, colors = SwitchDefaults.colors(checkedTrackColor = Color.Black, checkedThumbColor = Color.White, uncheckedTrackColor = Color.Black, uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Black, checkedBorderColor = Color.Black))
                    }
                }
                Text(if (en) "Get a notification when this assistant finishes or is waiting for you" else "احصل على إشعار عندما ينتهي هذا المساعد أو ينتظرك", color = W.muted, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 12.dp))
            } else {
                val skills = bot.skills
                if (skills.isEmpty()) Text(if (en) "Nothing in the library yet" else "المكتبة فاضية حالياً", color = W.muted, fontSize = 15.sp, modifier = Modifier.padding(12.dp))
                skills.forEach { s -> Text(s, color = W.ink, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(card).padding(24.dp)) }
            }
            toast?.let { Text(it, color = W.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp)) }
            Spacer(Modifier.height(32.dp))
        }
    }
}
