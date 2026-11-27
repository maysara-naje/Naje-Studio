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

import kotlinx.coroutines.launch
import org.json.JSONObject

/** Web Dashboard galleries: generated_media + creatively_designs + Brand jobs + chat messages + local library, deduped by mediaKey, newest first. */
data class GalleryItem(val url: String, val video: Boolean, val at: Long, val from: String, val durationSec: Int = 0)

/** Central auto-save helper so Brand results and all generated images/videos land in the app's image library (المكتبة) automatically. */
object MediaLibrary {
    private val syncedKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    var version by mutableIntStateOf(0)
        private set

    private val NON_LIBRARY_EXT = Regex("(?i)\\.(pdf|pptx|docx|doc|xlsx|zip|mp3|wav|m4a|ogg|aac|csv|json|html|md|txt|svg)(\\?|$)")

    fun save(ctx: android.content.Context, rawUrl: String?, prompt: String = "", source: String = "chat", isVideo: Boolean = false) {
        val url = normalizeMediaUrl(rawUrl)
        if (url.isBlank() || url.startsWith("preview:")) return
        if (!isVideo && NON_LIBRARY_EXT.containsMatchIn(url)) return
        val vid = isVideo || GallerySource.isVideo(url)
        if (!vid && !isImage(url) && !url.startsWith("data:image/")) return
        val app = ctx.applicationContext
        runCatching { Local.addFile(app, url, source) }
        version++
        val uid = Backend.uid ?: return
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        val key = "$uid:${mediaKey(url)}"
        if (!syncedKeys.add(key)) return
        AppScope.scope.launch {
            runCatching {
                Backend.fsCreate(
                    "generated_media",
                    JSONObject()
                        .put("ownerId", uid)
                        .put("userId", uid)
                        .put("type", if (vid) "video" else "image")
                        .put("mediaType", if (vid) "video" else "image")
                        .put("mediaUrl", url)
                        .put("url", url)
                        .put("prompt", prompt.take(400))
                        .put("studio", source)
                        .put("source", source)
                        .put("createdAt", System.currentTimeMillis()),
                )
            }
        }
    }

    fun saveAll(ctx: android.content.Context, urls: Collection<String>, prompt: String = "", source: String = "chat") {
        urls.forEach { u -> save(ctx, u, prompt = prompt, source = source, isVideo = GallerySource.isVideo(u)) }
    }

    fun saveBrandJob(ctx: android.content.Context, job: JSONObject) {
        val prompt = job.optString("brief").ifBlank { job.optString("instruction") }.take(300)
        val pieces = runCatching { brandPieces(job) }.getOrDefault(emptyList())
        val urls = mutableListOf<String>()
        pieces.forEach { p -> p.items.filter { it.raster }.forEach { urls.add(it.url) } }
        job.optString("cover").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }?.let { urls.add(it) }
        urls.distinctMedia().forEach { u -> save(ctx, u, prompt = prompt, source = "brand", isVideo = false) }
    }
}

object GallerySource {
    suspend fun load(ctx: android.content.Context? = null): List<GalleryItem> {
        val out = mutableListOf<GalleryItem>()
        val nonMedia = Regex("(?i)\\.(pdf|pptx|docx|doc|xlsx|zip|mp3|wav|m4a|ogg|aac|csv|json|html|md|txt|svg)(\\?|$)")
        fun at(o: JSONObject) = o.optLong("createdAt").takeIf { it > 0 }
            ?: o.optLong("updated_at").takeIf { it > 0 }
            ?: o.optLong("created_at").takeIf { it > 0 }
            ?: runCatching { java.time.Instant.parse(o.optString("_updated")).toEpochMilli() }.getOrDefault(0L)
        fun addIfMedia(raw: String?, video: Boolean, ts: Long, from: String, dur: Int = 0) {
            val u = normalizeMediaUrl(raw)
            if (u.isBlank() || u.startsWith("preview:")) return
            if (!video && nonMedia.containsMatchIn(u)) return
            if (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("data:image/")) {
                out.add(GalleryItem(u, video || isVideo(u), ts, from, dur))
            }
        }
        val uid = Backend.uid
        if (uid != null) {
            runCatching { Backend.fsQuery("generated_media", mapOf("ownerId" to uid), 300) }.getOrDefault(emptyList()).forEach { o ->
                val u = o.optString("mediaUrl").ifBlank { o.optString("url") }
                addIfMedia(u, (o.optString("type").ifBlank { o.optString("mediaType") }) == "video", at(o), o.optString("studio").ifBlank { o.optString("source") }, o.optInt("durationSec"))
            }
            runCatching { Backend.fsQuery("creatively_designs", mapOf("ownerId" to uid), 200) }.getOrDefault(emptyList()).forEach { o ->
                val u = o.optString("mediaUrl").ifBlank { o.optString("url").ifBlank { o.optString("imageUrl") } }
                addIfMedia(u, o.optString("type") == "video", at(o), "Creatively")
            }
            runCatching { Backend.v1Get("/brand/jobs").optJSONArray("data") }.getOrNull()?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val ts = at(o)
                    addIfMedia(o.optString("cover"), false, ts, "brand")
                    runCatching { brandPieces(o) }.getOrDefault(emptyList()).forEach { p ->
                        p.items.filter { it.raster }.forEach { addIfMedia(it.url, false, ts, "brand") }
                    }
                }
            }
            runCatching { Backend.fsQuery("messages", mapOf("ownerId" to uid), 400) }.getOrDefault(emptyList()).forEach { o ->
                findMedia(o).forEach { u -> addIfMedia(u, isVideo(u), at(o), "chat") }
            }
        }
        if (ctx != null) {
            runCatching { Local.files(ctx) }.getOrDefault(emptyList()).forEach { (raw, from, ts) ->
                val u = normalizeMediaUrl(raw)
                if (!nonMedia.containsMatchIn(u) && (isVideo(u) || isImage(u) || u.startsWith("data:image/"))) {
                    addIfMedia(u, isVideo(u), ts, from)
                }
            }
        }
        return out.distinctBy { mediaKey(it.url) }.sortedByDescending { it.at }
    }
    fun isVideo(u: String) = Regex("(?i)\\.(mp4|webm|mov|m4v)(\\?|$)").containsMatchIn(u)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun GalleryScreen(preview: Boolean) {
    val ctx = LocalContext.current; var tab by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<GalleryItem>?>(if (preview) (AD_LOCATIONS.take(5).map { GalleryItem(BuildConfig.API_BASE + "/locations/${it.id}.webp", false, 0, "") } + AD_AVATARS.take(4).map { GalleryItem(BuildConfig.API_BASE + "/avatars/${it.id}.jpg", false, 0, "") } + GalleryItem("https://example.com/intro.mp4", true, 0, "", 24)) else null) }
    var zoom by remember { mutableStateOf<String?>(null) }
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    LaunchedEffect(MediaLibrary.version) { if (!preview) items = GallerySource.load(ctx) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(tr(R.string.gl_images), tr(R.string.gl_videos), tr(R.string.gl_files)).forEachIndexed { i, t ->
                val on = tab == i
                Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable { tab = i; selecting = false; selected.clear() }.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t, color = if (on) Ink else Muted, fontSize = 15.sp, fontWeight = if (on) FontWeight.Medium else null)
                    Box(Modifier.padding(top = 4.dp).size(4.dp).clip(CircleShape).background(if (on) Ink else Color.Transparent))
                }
            }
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
                shown.isEmpty() -> Column(Modifier.fillMaxSize().padding(horizontal = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(tr(R.string.gl_empty), color = Ink, fontWeight = FontWeight.Bold, fontSize = 26.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 34.sp)
                    Text(tr(R.string.gl_empty_sub), color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 22.sp)
                }
                else -> LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(shown, key = { it.url }) { g ->
                        val on = g.url in selected
                        Box(Modifier.aspectRatio(.86f).clip(RoundedCornerShape(16.dp)).background(Raised).combinedClickable(
                            onClick = {
                                if (selecting) { if (on) selected.remove(g.url) else selected.add(g.url) }
                                else if (g.video) { if (!preview) download(ctx, g.url) } else zoom = g.url
                            },
                            onLongClick = {
                                selecting = true
                                if (g.url !in selected) selected.add(g.url)
                                
                            }
                        )) {
                            if (!g.video) AsyncImage(imageModel(g.url), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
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
    zoom?.let { u -> ZoomDialog(u, { zoom = null }) }
}
