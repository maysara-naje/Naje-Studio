package com.qelva.naje

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/** Web Dashboard galleries: generated_media + creatively_designs + chat messages with media, deduped by URL, newest first. */
data class GalleryItem(val url: String, val video: Boolean, val at: Long, val from: String, val durationSec: Int = 0)

object GallerySource {
    suspend fun load(): List<GalleryItem> { val uid = Backend.uid ?: return emptyList(); val out = mutableListOf<GalleryItem>()
        fun at(o: org.json.JSONObject) = o.optLong("createdAt").takeIf { it > 0 } ?: runCatching { java.time.Instant.parse(o.optString("_updated")).toEpochMilli() }.getOrDefault(0L)
        runCatching { Backend.fsQuery("generated_media", mapOf("ownerId" to uid), 300) }.getOrDefault(emptyList()).forEach { o -> val u = o.optString("mediaUrl").ifBlank { o.optString("url") }
            if (u.startsWith("http")) out.add(GalleryItem(u, (o.optString("type").ifBlank { o.optString("mediaType") }) == "video", at(o), o.optString("studio").ifBlank { o.optString("source") }, o.optInt("durationSec"))) }
        runCatching { Backend.fsQuery("creatively_designs", mapOf("ownerId" to uid), 200) }.getOrDefault(emptyList()).forEach { o -> val u = o.optString("mediaUrl").ifBlank { o.optString("url").ifBlank { o.optString("imageUrl") } }
            if (u.startsWith("http")) out.add(GalleryItem(u, o.optString("type") == "video", at(o), "Creatively")) }
        runCatching { Backend.fsQuery("messages", mapOf("ownerId" to uid), 400) }.getOrDefault(emptyList()).forEach { o -> findMedia(o).forEach { u -> if (!Regex("(?i)\\.(pdf|pptx|docx|zip|mp3|wav|csv|json|html|md|txt)(\\?|$)").containsMatchIn(u)) out.add(GalleryItem(u, isVideo(u), at(o), "chat")) } }
        return out.distinctBy { it.url }.sortedByDescending { it.at } }
    fun isVideo(u: String) = Regex("(?i)\\.(mp4|webm|mov)(\\?|$)").containsMatchIn(u)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun GalleryScreen(preview: Boolean) {
    val ctx = LocalContext.current; var tab by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<GalleryItem>?>(if (preview) (AD_LOCATIONS.take(5).map { GalleryItem(BuildConfig.API_BASE + "/locations/${it.id}.webp", false, 0, "") } + AD_AVATARS.take(4).map { GalleryItem(BuildConfig.API_BASE + "/avatars/${it.id}.jpg", false, 0, "") } + GalleryItem("https://example.com/intro.mp4", true, 0, "", 24)) else null) }
    var zoom by remember { mutableStateOf<String?>(null) }
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    LaunchedEffect(Unit) { if (!preview) items = GallerySource.load() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(tr(R.string.gl_images), tr(R.string.gl_videos), tr(R.string.gl_files)).forEachIndexed { i, t ->
                val on = tab == i
                Text(t, Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Ink else Field).clickable { tab = i; selecting = false; selected.clear() }
                    .padding(horizontal = 14.dp, vertical = 8.dp), color = if (on) Paper else Ink, fontSize = 13.sp) }
            Spacer(Modifier.weight(1f))
            if (selecting) {
                TextButton({
                    val urls = selected.toList()
                    if (urls.isNotEmpty()) {
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).setType("*/*")
                        // best-effort: share first as text links when remote
                        intent.putExtra(android.content.Intent.EXTRA_TEXT, urls.joinToString("\n"))
                        ctx.startActivity(android.content.Intent.createChooser(intent, if (Lang.en) "Share" else "شارك"))
                    }
                }) { Text(if (Lang.en) "Share" else "شارك") }
                TextButton({
                    val urls = selected.toSet()
                    items = items?.filterNot { it.url in urls }
                    // local files only
                    urls.forEach { u -> if (u.startsWith("file:")) runCatching { java.io.File(u.removePrefix("file://")).delete() } }
                    selected.clear(); selecting = false
                }) { Text(if (Lang.en) "Delete" else "احذف", color = MaterialTheme.colorScheme.error) }
                TextButton({ selecting = false; selected.clear() }) { Text(if (Lang.en) "Done" else "تم") }
            }
        }
        if (tab == 2) { FilesScreen(preview); return@Column }
        val shown = items?.filter { it.video == (tab == 1) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                shown == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NajeThinking(30.dp) }
                shown.isEmpty() -> Column(Modifier.fillMaxSize().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(120.dp).clip(RoundedCornerShape(18.dp)).border(1.5.dp, Line, RoundedCornerShape(18.dp)).background(Field), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(36.dp), tint = Muted.copy(alpha = .55f))
                    }
                    Text(tr(R.string.gl_empty), color = Ink, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 18.dp))
                    Text(tr(R.string.gl_empty_sub), color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                else -> LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(shown, key = { it.url }) { g ->
                        val on = g.url in selected
                        Box(Modifier.aspectRatio(1f).background(Raised).combinedClickable(
                            onClick = {
                                if (selecting) { if (on) selected.remove(g.url) else selected.add(g.url) }
                                else if (g.video) { if (!preview) download(ctx, g.url) } else zoom = g.url
                            },
                            onLongClick = {
                                selecting = true
                                if (g.url !in selected) selected.add(g.url)
                                
                            }
                        )) {
                            if (!g.video) AsyncImage(g.url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else {
                                Icon(Icons.Outlined.PlayArrow, null, Modifier.align(Alignment.Center).size(30.dp), tint = Muted)
                                if (g.durationSec > 0) Text("%d:%02d".format(g.durationSec / 60, g.durationSec % 60),
                                    Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color.Black.copy(alpha = .55f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                                    color = Color.White, fontSize = 11.sp)
                            }
                            if (selecting) Box(Modifier.align(Alignment.TopStart).padding(6.dp).size(22.dp).clip(CircleShape).background(if (on) Ink else Color.Black.copy(alpha = .35f)).border(1.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                                if (on) DrawnCheck(true, Paper, 14.dp)
                            }
                        }
                    }
                }
            }
        }
        val mb = Local.files(ctx).sumOf { java.io.File(it.first.removePrefix("file://")).takeIf { f -> f.exists() }?.length() ?: 0L } / (1024.0 * 1024.0)
        Text(if (Lang.en) "%.0f MB on this phone".format(mb) else "%.0f ميغابايت على الجهاز".format(mb),
            Modifier.fillMaxWidth().padding(16.dp, 8.dp), color = Muted, fontSize = 12.sp)
    }
    zoom?.let { u -> ZoomDialog(u) { zoom = null } }
}
