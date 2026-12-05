package com.qelva.naje

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

fun fileKind(u: String): String = mediaPathOf(u).substringAfterLast('/').substringAfterLast('.', "").lowercase().take(5)
fun isDocUrl(u: String): Boolean = fileKind(u) in setOf("pdf", "docx", "doc", "xlsx", "pptx", "txt", "md", "csv", "zip")
private fun isVideoK(k: String) = k in setOf("mp4", "webm", "mov", "m4v")
private fun isAudioK(k: String) = k in setOf("mp3", "wav", "m4a", "ogg", "aac")
private fun mimeOfK(k: String) = when (k) {
    "pdf" -> "application/pdf"; "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "doc" -> "application/msword"; "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    "mp4", "m4v" -> "video/mp4"; "webm" -> "video/webm"; "mov" -> "video/quicktime"
    "mp3" -> "audio/mpeg"; "wav" -> "audio/wav"; "m4a" -> "audio/mp4"; "ogg" -> "audio/ogg"; "aac" -> "audio/aac"
    "txt", "md" -> "text/plain"; "csv" -> "text/csv"; "zip" -> "application/zip"; else -> "*/*" }

object Viewer {
    var url by mutableStateOf<String?>(null)
    var name by mutableStateOf<String?>(null)
    var botPageId by mutableStateOf<String?>(null)
    var botPageInitial by mutableStateOf<BotPageDocument?>(null)
    var botPagePreview by mutableStateOf(false)
    var botArtifactId by mutableStateOf<String?>(null)
    var botArtifactInitial by mutableStateOf<BotArtifactDocument?>(null)
    var botArtifactPreview by mutableStateOf(false)

    fun open(url: String, name: String? = null) {
        if (BotFeatureFlags.pagesEnabled) {
            extractBotPageIdFromUrl(url)?.let { pid ->
                openPage(pageId = pid, initial = null, preview = false)
                return
            }
        }
        if (BotFeatureFlags.artifactsEnabled) {
            extractBotArtifactIdFromUrl(url)?.let { aid ->
                openArtifact(artifactId = aid, initial = null, preview = false)
                return
            }
        }
        this.url = url
        this.name = name
    }

    fun openPage(pageId: String, initial: BotPageDocument? = null, preview: Boolean = false) {
        botPageId = pageId
        botPageInitial = initial
        botPagePreview = preview
    }

    fun openArtifact(artifactId: String? = null, initial: BotArtifactDocument? = null, preview: Boolean = false) {
        botArtifactId = artifactId ?: initial?.id
        botArtifactInitial = initial
        botArtifactPreview = preview
    }

    fun closePage() {
        botPageId = null
        botPageInitial = null
        botPagePreview = false
    }

    fun closeArtifact() {
        botArtifactId = null
        botArtifactInitial = null
        botArtifactPreview = false
    }

    fun close() { url = null; name = null }
}

/** Stable SHA-256 cache key for a viewer url (32 hex chars — no 32-bit hash collisions). */
internal fun cacheKeyForUrl(url: String): String =
    java.security.MessageDigest.getInstance("SHA-256")
        .digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)

/** Local copy of a file:// or http(s) url, inside cacheDir/docs (FileProvider-shared).
 * Server media goes through [Backend] so protected attachments carry the session token. */
suspend fun localCopy(ctx: Context, url: String): File = withContext(Dispatchers.IO) {
    if (url.startsWith("file://")) return@withContext File(url.removePrefix("file://"))
    val resolved = if (url.startsWith("/")) BuildConfig.API_BASE.trimEnd('/') + url else url
    require(resolved.startsWith("http://") || resolved.startsWith("https://")) { "unsupported viewer url" }
    val ext = fileKind(resolved).ifBlank { "bin" }
    val dir = File(ctx.cacheDir, "docs").apply { mkdirs() }
    val f = File(dir, "v_" + cacheKeyForUrl(resolved) + "." + ext)
    if (f.exists() && f.length() > 0) return@withContext f
    val bytes = Backend.getBytes(resolved)
    val tmp = File(f.parentFile, f.name + ".part")
    try {
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(f)) { tmp.copyTo(f, overwrite = true); tmp.delete() }
    } catch (e: Exception) { tmp.delete(); throw e }
    f
}

fun shareLocal(ctx: Context, f: File) {
    val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    val i = Intent(Intent.ACTION_SEND).setType(mimeOfK(fileKind(f.name))).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, if (Lang.en) "Share" else "مشاركة").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun ViewerHost() {
    BotPageViewerHost()
    BotArtifactViewerHost()
    val url = Viewer.url ?: return
    Dialog({ Viewer.close() }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { ViewerScreen(url, Viewer.name) }
}

@Composable
private fun ViewerScreen(url: String, name0: String?) {
    val ctx = LocalContext.current
    val kind = fileKind(url)
    var file by remember(url) { mutableStateOf<File?>(null) }
    var err by remember(url) { mutableStateOf(false) }
    var tick by remember(url) { mutableIntStateOf(0) }
    var counter by remember(url) { mutableStateOf<String?>(null) }
    LaunchedEffect(url, tick) { err = false; file = null; runCatching { localCopy(ctx, url) }.onSuccess { file = it }.onFailure { err = true } }
    val dark = isVideoK(kind) || isAudioK(kind)
    Column(Modifier.fillMaxSize().background(if (dark) Color.Black else Color(0xFFF1F5F9)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(Tile).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ Viewer.close() }) { Icon(Icons.Outlined.Close, if (Lang.en) "Close" else "إغلاق", tint = Ink) }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(name0 ?: url.substringBefore('?').substringAfterLast('/').take(60), color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                counter?.let { Text(it, color = Muted, fontSize = 12.sp) }
            }
            TextButton({ file?.let { saveToDownloads(ctx, "file://" + it.absolutePath) } }, enabled = file != null) { Icon(Icons.Outlined.Download, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(4.dp)); Text(if (Lang.en) "Download" else "تحميل", color = Ink, fontSize = 13.sp) }
            TextButton({ file?.let { shareLocal(ctx, it) } }, enabled = file != null) { Icon(Icons.Outlined.IosShare, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(4.dp)); Text(if (Lang.en) "Share" else "مشاركة", color = Ink, fontSize = 13.sp) }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val f = file
            when {
                err -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (Lang.en) "Couldn't load the file" else "ما قدرنا نحمّل الملف", color = if (dark) Color.White else Ink)
                    TextButton({ tick++ }) { Text(if (Lang.en) "Retry" else "إعادة المحاولة") } }
                f == null -> CircularProgressIndicator(color = if (dark) Color.White else Ink)
                kind == "pdf" -> PdfPages(f) { counter = it }
                kind == "docx" -> DocxPages(f) { counter = it }
                isVideoK(kind) -> MediaPlayerView(f, true)
                isAudioK(kind) -> MediaPlayerView(f, false)
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (Lang.en) "No preview for this file type" else "ما في معاينة لهالنوع من الملفات", color = Ink)
                    TextButton({ runCatching { val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(u, mimeOfK(kind)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text(if (Lang.en) "Open with…" else "افتح بتطبيق…") } }
            }
        }
    }
}

@Composable
private fun PdfPages(f: File, onCounter: (String?) -> Unit) {
    val ctx = LocalContext.current
    val widthPx = minOf(ctx.resources.displayMetrics.widthPixels, 1600)
    val state = remember(f) { runCatching { val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY); pfd to PdfRenderer(pfd) }.getOrNull() }
    val mutex = remember(f) { Mutex() }
    DisposableEffect(f) { onDispose { runCatching { state?.second?.close(); state?.first?.close() } } }
    if (state == null) { Text(if (Lang.en) "Couldn't open the PDF" else "ما قدرنا نفتح الـ PDF", color = Ink); return }
    val renderer = state.second; val n = renderer.pageCount
    val list = rememberLazyListState()
    var scale by remember { mutableFloatStateOf(1f) }; var ox by remember { mutableFloatStateOf(0f) }; var oy by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(list.firstVisibleItemIndex, n) { onCounter("${list.firstVisibleItemIndex + 1}/$n") }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTransformGestures { _, pan, zoom, _ -> scale = (scale * zoom).coerceIn(1f, 4f); if (scale > 1f) { ox += pan.x; oy += pan.y } else { ox = 0f; oy = 0f } } }
        .pointerInput(Unit) { detectTapGestures(onDoubleTap = { if (scale > 1.2f) { scale = 1f; ox = 0f; oy = 0f } else scale = 2f }) }) {
        LazyColumn(Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = ox; translationY = oy }, state = list, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(8.dp)) {
            itemsIndexed(List(n) { it }) { i, _ ->
                var bmp by remember(f, i) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(f, i) { bmp = withContext(Dispatchers.IO) { mutex.withLock { runCatching {
                    renderer.openPage(i).use { p -> val h = (widthPx * p.height.toFloat() / p.width).toInt().coerceAtLeast(1)
                        Bitmap.createBitmap(widthPx, h, Bitmap.Config.ARGB_8888).also { it.eraseColor(android.graphics.Color.WHITE); p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } } }.getOrNull() } } }
                val b = bmp
                if (b != null) Image(b.asImageBitmap(), "${i + 1}", Modifier.fillMaxWidth().aspectRatio(b.width.toFloat() / b.height), contentScale = ContentScale.FillWidth)
                else Box(Modifier.fillMaxWidth().aspectRatio(0.707f).background(Color.White), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Muted) }
            }
        }
    }
}

private class DLine(val text: androidx.compose.ui.text.AnnotatedString, val level: Int)

private fun parseDocx(f: File): List<DLine> {
    val out = ArrayList<DLine>()
    java.util.zip.ZipInputStream(f.inputStream().buffered()).use { z ->
        var e = z.nextEntry
        while (e != null && e.name != "word/document.xml") e = z.nextEntry
        if (e == null) return out
        val p = android.util.Xml.newPullParser(); p.setInput(z, "UTF-8")
        var para = androidx.compose.ui.text.AnnotatedString.Builder(); var lvl = 0; var bullet = false; var bold = false; var ital = false
        var inT = false; var inTbl = 0; val cells = ArrayList<String>(); var cell = StringBuilder(); var hasText = false
        fun flushPara() { val a = para.toAnnotatedString(); if (inTbl > 0) { if (a.text.isNotBlank()) { if (cell.isNotEmpty()) cell.append(' '); cell.append(a.text) } } else if (a.text.isNotBlank() || hasText) out.add(DLine(if (bullet) androidx.compose.ui.text.AnnotatedString("• ") + a else a, lvl))
            para = androidx.compose.ui.text.AnnotatedString.Builder(); lvl = 0; bullet = false; hasText = false }
        var ev = p.eventType
        while (ev != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            when (ev) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> when (p.name) {
                    "tbl" -> inTbl++
                    "tc" -> cell = StringBuilder()
                    "pStyle" -> { val v = p.getAttributeValue(null, "w:val") ?: ""; Regex("(?i)heading\\s*([1-3])").find(v)?.let { lvl = it.groupValues[1].toInt() }; if (v.equals("Title", true)) lvl = 1 }
                    "numPr" -> bullet = true
                    "r" -> { bold = false; ital = false }
                    "b" -> bold = (p.getAttributeValue(null, "w:val") ?: "1") != "0"
                    "i" -> ital = (p.getAttributeValue(null, "w:val") ?: "1") != "0"
                    "br" -> para.append("\n")
                    "t" -> inT = true
                }
                org.xmlpull.v1.XmlPullParser.TEXT -> if (inT) { val t = p.text; hasText = true
                    val st = androidx.compose.ui.text.SpanStyle(fontWeight = if (bold) FontWeight.Bold else null, fontStyle = if (ital) androidx.compose.ui.text.font.FontStyle.Italic else null)
                    para.pushStyle(st); para.append(t); para.pop() }
                org.xmlpull.v1.XmlPullParser.END_TAG -> when (p.name) {
                    "t" -> inT = false
                    "p" -> flushPara()
                    "tc" -> cells.add(cell.toString())
                    "tr" -> { if (cells.isNotEmpty()) out.add(DLine(androidx.compose.ui.text.AnnotatedString(cells.joinToString("  |  ")), 0)); cells.clear() }
                    "tbl" -> inTbl = maxOf(0, inTbl - 1)
                }
            }
            ev = p.next()
        }
    }
    return out
}

@Composable
private fun DocxPages(f: File, onCounter: (String?) -> Unit) {
    var lines by remember(f) { mutableStateOf<List<DLine>?>(null) }
    LaunchedEffect(f) { lines = withContext(Dispatchers.IO) { runCatching { parseDocx(f) }.getOrDefault(emptyList()) } }
    val ls = lines
    if (ls == null) { CircularProgressIndicator(color = Ink); return }
    if (ls.isEmpty()) { Text(if (Lang.en) "Couldn't read the document" else "ما قدرنا نقرأ المستند", color = Ink); return }
    val total = ls.sumOf { it.text.length }; val pages = maxOf(1, Math.ceil(total / 2200.0).toInt())
    val st = rememberLazyListState()
    LaunchedEffect(st.firstVisibleItemIndex) { val before = ls.take(st.firstVisibleItemIndex).sumOf { it.text.length }; onCounter("${minOf(pages, before / 2200 + 1)}/$pages") }
    LazyColumn(Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(6.dp)).background(Color.White), state = st, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(ls) { _, l ->
            val sz = when (l.level) { 1 -> 22.sp; 2 -> 18.sp; 3 -> 16.sp; else -> 14.sp }
            Text(l.text, color = Color.Black, style = TextStyle(fontSize = sz, lineHeight = sz * 1.5f, fontWeight = if (l.level > 0) FontWeight.Bold else FontWeight.Normal, textDirection = TextDirection.Content), modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun MediaPlayerView(f: File, video: Boolean) {
    val ctx = LocalContext.current
    val player = remember(f) { ExoPlayer.Builder(ctx).build().apply { setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(f))); prepare(); playWhenReady = true } }
    DisposableEffect(player) { onDispose { player.release() } }
    if (video) AndroidView({ c -> PlayerView(c).apply { this.player = player; useController = true; setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING) } }, Modifier.fillMaxSize())
    else {
        var playing by remember { mutableStateOf(true) }; var pos by remember { mutableLongStateOf(0L) }; var dur by remember { mutableLongStateOf(1L) }
        LaunchedEffect(player) { while (true) { pos = player.currentPosition; dur = maxOf(1L, player.duration.takeIf { it > 0 } ?: 1L); playing = player.isPlaying; delay(250) } }
        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton({ if (player.isPlaying) player.pause() else { if (player.playbackState == Player.STATE_ENDED) player.seekTo(0); player.play() } }, Modifier.size(72.dp)) {
                Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(48.dp)) }
            LinearProgressIndicator({ pos / dur.toFloat() }, Modifier.fillMaxWidth().padding(top = 16.dp), color = Color.White, trackColor = Color(0x33FFFFFF))
        }
    }
}

@Composable
fun FileCard(url: String, name: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val k = fileKind(url)
    val icon = when { k == "pdf" -> Icons.Outlined.PictureAsPdf; k == "docx" || k == "doc" -> Icons.Outlined.Description; isVideoK(k) -> Icons.Outlined.Movie; isAudioK(k) -> Icons.Outlined.Audiotrack; else -> Icons.Outlined.InsertDriveFile }
    val kindLbl = when { isVideoK(k) -> if (Lang.en) "Video" else "فيديو"; isAudioK(k) -> if (Lang.en) "Audio" else "صوت"; else -> if (Lang.en) "Document" else "مستند" }
    Row(modifier.fillMaxWidth().heightIn(min = 70.dp).clip(RoundedCornerShape(16.dp)).border(BorderStroke(1.dp, Line), RoundedCornerShape(16.dp)).background(Tile)
        .clickable { Viewer.open(url, name) }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE0F2FE)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color(0xFF0369A1), modifier = Modifier.size(24.dp)) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(name, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$kindLbl · ${k.uppercase()}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        IconButton({ scope.launch { runCatching { shareLocal(ctx, localCopy(ctx, url)) } } }, Modifier.size(40.dp)) { Icon(Icons.Outlined.IosShare, if (Lang.en) "Share" else "مشاركة", tint = Muted, modifier = Modifier.size(20.dp)) }
    }
}
