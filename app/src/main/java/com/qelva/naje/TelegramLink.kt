package com.qelva.naje

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val telegramEndpoint = "/api/naje-telegram"

internal fun checkedNajeTelegramUrl(value: String): String? = value.takeIf {
    Regex("https://t\\.me/[A-Za-z0-9_]{2,29}[bB][oO][tT]\\?start=[A-Za-z0-9_-]{43}").matches(it)
}

private data class TelegramLinkStatus(val state: String, val account: String, val confirmationId: String, val url: String?) {
    companion object {
        fun read(json: JSONObject): TelegramLinkStatus? {
            val state = json.optString("state")
            if (state !in setOf("idle", "waiting", "confirm", "linked")) return null
            val account = json.optString("username").takeIf { it.isNotBlank() }?.let { "@$it" } ?: json.optString("telegramId")
            return TelegramLinkStatus(state, account, json.optString("confirmationId"), checkedNajeTelegramUrl(json.optString("url")))
        }
        val preview = TelegramLinkStatus("idle", "", "", null)
    }
}

@Composable internal fun NajeTelegramLinkCard(preview: Boolean = false) {
    val uid = Backend.uid
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var status by remember(uid, preview) { mutableStateOf(if (preview) TelegramLinkStatus.preview else null) }
    var busy by remember(uid, preview) { mutableStateOf(false) }
    var error by remember(uid, preview) { mutableStateOf(false) }
    val en = Lang.en
    fun label(ar: String, enText: String) = if (en) enText else ar
    LaunchedEffect(uid, preview) {
        if (uid == null || preview) return@LaunchedEffect
        try { status = TelegramLinkStatus.read(Backend.call(telegramEndpoint)) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Hidden when unavailable or disabled. */ }
    }
    fun change(suffix: String = "", method: String = "GET", id: String? = null) {
        if (busy || uid == null || uid != Backend.uid || preview) return
        busy = true
        error = false
        scope.launch {
            try {
                val json = if (method == "GET") Backend.call(telegramEndpoint)
                    else Backend.send(telegramEndpoint + suffix, JSONObject().apply { if (id != null) put("confirmationId", id) }, method)
                if (uid == Backend.uid) status = TelegramLinkStatus.read(json) ?: throw IllegalStateException("invalid status")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = true }
            finally { busy = false }
        }
    }
    val current = status ?: return
    val shape = RoundedCornerShape(16.dp)
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides (if (en) androidx.compose.ui.unit.LayoutDirection.Ltr else androidx.compose.ui.unit.LayoutDirection.Rtl)) {
        Column(
            Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(vertical = 8.dp).clip(shape)
                .background(Tile).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                        Image(painterResource(if (IsDark) R.drawable.naje_n_white else R.drawable.naje_n_black), null, Modifier.size(24.dp))
                    }
                    Icon(Icons.Outlined.Link, null, Modifier.size(16.dp), tint = Muted)
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF00A4E3)), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.naje_telegram_plane), null, Modifier.size(20.dp), tint = Color.White)
                    }
                }
            }
            Text(label("ناجي على تيليجرام", "Naje on Telegram"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            when (current.state) {
                "idle" -> Button(onClick = { change("/start", "POST") }, enabled = !busy) { Text(label("ربط الحساب", "Link account")) }
                "waiting" -> {
                    current.url?.let { link -> Button(onClick = {
                        try { uri.openUri(link) } catch (_: Exception) { error = true }
                    }, enabled = !busy) { Text(label("افتح تيليجرام", "Open Telegram")) } }
                    TextButton(onClick = { change() }, enabled = !busy) { Text(label("تحقّق من الربط", "Check link")) }
                    TextButton(onClick = { change("/start", "POST") }, enabled = !busy) { Text(label("رابط جديد", "New link")) }
                }
                "confirm" -> {
                    Text(label("أكّد الربط فقط إذا كان هذا حسابك:", "Confirm only if this is your account:"), color = Ink, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Text(current.account, color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(label("طلبات تيليجرام تُخصم من رصيدك في ناجي.", "Telegram requests use your Naje balance."), color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Button(onClick = { change("/confirm", "POST", current.confirmationId) }, enabled = !busy) { Text(label("تأكيد الربط", "Confirm link")) }
                    TextButton(onClick = { change(method = "DELETE") }, enabled = !busy) { Text(label("إلغاء", "Cancel")) }
                }
                "linked" -> {
                    Text(label("تم الربط مع", "Linked to"), color = Muted, fontSize = 12.sp)
                    Text(current.account, color = Ink, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { change(method = "DELETE") }, enabled = !busy) { Text(label("فصل الربط", "Disconnect")) }
                }
            }
            if (error) Text(label("تعذر إكمال الخطوة. حاول مجدداً.", "Could not complete that step. Try again."), color = MaterialTheme.colorScheme.error, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}
