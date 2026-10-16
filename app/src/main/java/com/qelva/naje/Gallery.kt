package com.qelva.naje

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/** Web Dashboard galleries: generated_media + creatively_designs + chat messages with media, deduped by URL, newest first. */
data class GalleryItem(val url: String, val video: Boolean, val at: Long, val from: String)

object GallerySource {
    suspend fun load(): List<GalleryItem> { val uid = Backend.uid ?: return emptyList(); val out = mutableListOf<GalleryItem>()
        fun at(o: org.json.JSONObject) = o.optLong("createdAt").takeIf { it > 0 } ?: runCatching { java.time.Instant.parse(o.optString("_updated")).toEpochMilli() }.getOrDefault(0L)
        runCatching { Backend.fsQuery("generated_media", mapOf("ownerId" to uid), 300) }.getOrDefault(emptyList()).forEach { o -> val u = o.optString("mediaUrl").ifBlank { o.optString("url") }
            if (u.startsWith("http")) out.add(GalleryItem(u, (o.optString("type").ifBlank { o.optString("mediaType") }) == "video", at(o), o.optString("studio").ifBlank { o.optString("source") })) }
        runCatching { Backend.fsQuery("creatively_designs", mapOf("ownerId" to uid), 200) }.getOrDefault(emptyList()).forEach { o -> val u = o.optString("mediaUrl").ifBlank { o.optString("url").ifBlank { o.optString("imageUrl") } }
            if (u.startsWith("http")) out.add(GalleryItem(u, o.optString("type") == "video", at(o), "Creatively")) }
        runCatching { Backend.fsQuery("messages", mapOf("ownerId" to uid), 400) }.getOrDefault(emptyList()).forEach { o -> findMedia(o).forEach { u -> if (!Regex("(?i)\\.(pdf|pptx|docx|zip|mp3|wav|csv|json|html|md|txt)(\\?|$)").containsMatchIn(u)) out.add(GalleryItem(u, isVideo(u), at(o), "chat")) } }
        return out.distinctBy { it.url }.sortedByDescending { it.at } }
    fun isVideo(u: String) = Regex("(?i)\\.(mp4|webm|mov)(\\?|$)").containsMatchIn(u)
}

@Composable fun GalleryScreen(preview: Boolean) {
    val ctx = LocalContext.current; var tab by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<GalleryItem>?>(if (preview) (AD_LOCATIONS.take(5).map { GalleryItem(BuildConfig.API_BASE + "/locations/${it.id}.webp", false, 0, "") } + AD_AVATARS.take(4).map { GalleryItem(BuildConfig.API_BASE + "/avatars/${it.id}.jpg", false, 0, "") } + GalleryItem("https://example.com/intro.mp4", true, 0, "")) else null) }
    var zoom by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (!preview) items = GallerySource.load() }
    Column(Modifier.fillMaxSize()) {
        TabRow(tab, containerColor = Color.Transparent) { listOf(tr(R.string.gl_images), tr(R.string.gl_videos), tr(R.string.gl_files)).forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) } }
        if (tab == 2) { FilesScreen(preview); return@Column }
        val shown = items?.filter { it.video == (tab == 1) }
        when {
            shown == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NajeThinking(30.dp) }
            shown.isEmpty() -> StateMsg(Icons.Outlined.PhotoLibrary, tr(R.string.gl_empty), tr(R.string.gl_empty_sub))
            else -> LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(shown, key = { it.url }) { g -> Box(Modifier.aspectRatio(1f).background(Raised).clickable { if (g.video) { if (!preview) download(ctx, g.url) } else zoom = g.url }) {
                    if (!g.video) AsyncImage(g.url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(Icons.Outlined.PlayArrow, null, Modifier.align(Alignment.Center).size(30.dp), tint = Muted) } } } }
    }
    zoom?.let { u -> ZoomDialog(u) { zoom = null } }
}
