package com.qelva.naje

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class ShareLink(val url: String, val id: String)

private fun activeShareLinks(ctx: Context, chatId: String): List<ShareLink> = runCatching {
    val p = ctx.getSharedPreferences("naje_share_links", Context.MODE_PRIVATE)
    val arr = JSONArray(p.getString("chat_$chatId", "[]") ?: "[]")
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val url = o.optString("url")
        val id = o.optString("id")
        if (url.isBlank() || id.isBlank()) null else ShareLink(url, id)
    }
}.getOrDefault(emptyList())

private fun storeShareLinks(ctx: Context, chatId: String, links: List<ShareLink>) {
    runCatching {
        val arr = JSONArray()
        links.forEach { arr.put(JSONObject().put("url", it.url).put("id", it.id)) }
        ctx.getSharedPreferences("naje_share_links", Context.MODE_PRIVATE)
            .edit().putString("chat_$chatId", arr.toString()).apply()
    }
}

/**
 * Read-only chat link. The server may not expose /api/chat/share yet, so every failure stays silent
 * and the sheet offers no action instead of an error.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareLinkSheet(chatId: String?, chatTitle: String, dismiss: () -> Unit) {
    if (chatId.isNullOrBlank()) return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    var busy by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    var links by remember(chatId) { mutableStateOf(activeShareLinks(ctx, chatId)) }
    var lastUrl by remember { mutableStateOf<String?>(links.firstOrNull()?.url) }

    fun addLink(url: String, id: String) {
        val next = (links.filterNot { it.id == id } + ShareLink(url, id))
        links = next
        lastUrl = url
        storeShareLinks(ctx, chatId, next)
    }

    fun create() {
        if (busy) return
        busy = true
        unavailable = false
        scope.launch {
            val res = runCatching { Backend.call("/api/chat/share", JSONObject().put("chatId", chatId)) }.getOrNull()
            val url = res?.optString("url").orEmpty()
            val id = res?.optString("id").orEmpty()
            busy = false
            if (url.startsWith("http") && id.isNotBlank()) {
                addLink(url, id)
                android.widget.Toast.makeText(ctx, tr(R.string.cp_share_created), android.widget.Toast.LENGTH_SHORT).show()
            } else {
                unavailable = true
            }
        }
    }

    fun revoke(link: ShareLink) {
        scope.launch {
            val res = runCatching { Backend.send("/api/chat/share/${link.id}", JSONObject(), "DELETE") }
            val gone = (res.exceptionOrNull() as? ApiError)?.code == 404
            if (res.isSuccess || gone) {
                val next = links.filterNot { it.id == link.id }
                links = next
                if (lastUrl == link.url) lastUrl = next.firstOrNull()?.url
                storeShareLinks(ctx, chatId, next)
            }
        }
    }

    val shape = RoundedCornerShape(14.dp)
    ModalBottomSheet(dismiss, containerColor = Paper, dragHandle = { NajeGrabber() }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tr(R.string.cp_share_title), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(
                chatTitle.take(80),
                color = Muted,
                fontSize = 13.sp,
                maxLines = 1,
            )
            Row(
                Modifier.fillMaxWidth().clip(shape).background(Raised).border(1.dp, Line, shape).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Link, null, tint = Muted, modifier = Modifier.size(18.dp))
                Text(tr(R.string.cp_share_warn), color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            lastUrl?.let { url ->
                Row(
                    Modifier.fillMaxWidth().clip(shape).background(Field).border(1.dp, Line, shape).padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(url, color = Ink, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    IconButton({ clip.setText(AnnotatedString(url)); android.widget.Toast.makeText(ctx, tr(R.string.cp_copied), android.widget.Toast.LENGTH_SHORT).show() }) {
                        Icon(Icons.Outlined.ContentCopy, tr(R.string.cp_share_copy), tint = Muted, modifier = Modifier.size(18.dp))
                    }
                    IconButton({
                        runCatching {
                            ctx.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url),
                                    tr(R.string.cp_share_share),
                                )
                            )
                        }
                    }) {
                        Icon(Icons.Outlined.IosShare, tr(R.string.cp_share_share), tint = Muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (links.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(tr(R.string.cp_share_active), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                links.forEach { link ->
                    Row(
                        Modifier.fillMaxWidth().clip(shape).background(Paper).border(1.dp, Line, shape).padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(link.url, color = Muted, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        TextButton({ revoke(link) }) { Text(tr(R.string.cp_share_revoke), color = Muted, fontSize = 12.sp) }
                        IconButton({ revoke(link) }) {
                            Icon(Icons.Outlined.Delete, tr(R.string.cp_share_revoke), tint = Muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (unavailable) Text(tr(R.string.cp_share_unavailable), color = Muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(dismiss, enabled = !busy) { Text(tr(R.string.cp_cancel), color = Muted) }
                TextButton({ create() }, enabled = !busy) {
                    if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text(tr(R.string.cp_share_create), color = Ink, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
