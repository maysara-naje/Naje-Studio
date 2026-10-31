package com.qelva.naje

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Web NajeSource library: items in source_workspaces/{ws}/items, delete through DELETE /api/source/item (asks first). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun SourceLibrary(ws: String?, preview: Boolean, onClose: () -> Unit) {
    val scope = rememberCoroutineScope(); val now = System.currentTimeMillis()
    var items by remember { mutableStateOf<List<JSONObject>?>(if (preview) listOf(
        JSONObject().put("_id", "a").put("title", "menu-autumn.pdf").put("type", "file").put("createdAt", now - 3_600_000),
        JSONObject().put("_id", "b").put("title", tr(R.string.sl_sample_note)).put("type", "text").put("createdAt", now - 86_400_000),
        JSONObject().put("_id", "c").put("title", "storefront.jpg").put("type", "image").put("createdAt", now - 2 * 86_400_000)) else null) }
    var err by remember { mutableStateOf<String?>(null) }; var ask by remember { mutableStateOf<JSONObject?>(null) }
    if (!preview && ws != null) LaunchedEffect(ws) { runCatching { items = Backend.sourceItems(ws) }.onFailure { err = it.message; items = emptyList() } }
    ModalBottomSheet(onClose) { Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Text(tr(R.string.sl_title), fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = Ink)
        Text(tr(R.string.sl_sub), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        val l = items
        when { l == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            l.isEmpty() -> Text(tr(R.string.sl_empty), color = Muted, modifier = Modifier.padding(vertical = 24.dp))
            else -> LazyColumn(Modifier.heightIn(max = 460.dp)) { items(l, key = { it.optString("_id") }) { it ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(when (it.optString("type")) { "image" -> Icons.Outlined.Image; "text" -> Icons.Outlined.Notes; else -> Icons.Outlined.Description }, null, tint = Muted, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(it.optString("title"), color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(it.optString("excerpt").take(90).ifBlank { if (it.has("createdAt")) android.text.format.DateUtils.getRelativeTimeSpanString(it.optLong("createdAt", now)).toString() else it.optString("type") }, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    IconButton({ ask = it }) { Icon(Icons.Outlined.DeleteOutline, tr(R.string.sl_delete), tint = Muted) } } } } }
    } }
    ask?.let { item -> AlertDialog({ ask = null }, confirmButton = { TextButton({ ask = null
            if (preview) items = items?.filter { it !== item } else if (ws != null) scope.launch { runCatching { Backend.sourceDelete(ws, item.optString("_id")); items = items?.filter { it !== item } }.onFailure { err = it.message } } }) { Text(tr(R.string.sl_delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ ask = null }) { Text(tr(R.string.sl_cancel)) } },
        title = { Text(tr(R.string.sl_ask)) }, text = { Text(item.optString("title")) }) }
}

/** Web NajeDeveloper file tree + read-only viewer: GET /api/developer/workspace/:id and /api/developer/file. */
/** Files view state; Build keeps one per project so the Code tab comes back to the same file. */
class DevFilesState(preview: Boolean) {
    private val sample = listOf("src/App.tsx" to "tsx", "src/main.tsx" to "tsx", "src/styles.css" to "css", "package.json" to "json", "README.md" to "markdown")
    var tree by mutableStateOf<List<JSONObject>?>(if (preview) sample.map { (p, l) -> JSONObject().put("path", p).put("language", l).put("bytes", p.length * 97) } else null)
    var open by mutableStateOf<JSONObject?>(if (preview && PreviewFlags.sub == "files-open") JSONObject().put("path", "src/App.tsx").put("language", "tsx").put("content", "import { useState } from 'react';\n\nexport default function App() {\n  const [count, setCount] = useState(0);\n  return (\n    <main className=\"app\">\n      <h1>Naje Cafe</h1>\n      <button onClick={() => setCount(count + 1)}>Order ({count})</button>\n    </main>\n  );\n}\n") else null)
    var err by mutableStateOf<String?>(null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun DevFiles(ws: String?, preview: Boolean, onClose: () -> Unit) {
    val st = remember { DevFilesState(preview) }
    ModalBottomSheet(onClose) { DevFilesBody(ws, preview, st, Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) }
}

/** The Build Code tab: the same tree inline, filling the screen. */
@Composable fun DevFilesPane(ws: String?, preview: Boolean, st: DevFilesState, modifier: Modifier) =
    Box(modifier.background(W.canvas)) { DevFilesBody(ws, preview, st, Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 8.dp), maxH = 2000.dp) }

@Composable fun DevFilesBody(ws: String?, preview: Boolean, st: DevFilesState, modifier: Modifier, maxH: androidx.compose.ui.unit.Dp = 520.dp) {
    var tree by st::tree; var open by st::open; var err by st::err; val scope = rememberCoroutineScope()
    if (!preview && ws != null) LaunchedEffect(ws) { if (tree == null) runCatching { tree = Backend.devTree(ws) }.onFailure { err = it.message; tree = emptyList() } }
    Column(modifier) {
        val f = open
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (f != null) IconButton({ open = null }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Ink) }
            Text(f?.optString("path") ?: tr(R.string.df_title), fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        if (f != null) {
            Text(tr(R.string.rc_lines, f.optString("content").lines().size), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                Box(Modifier.fillMaxWidth().heightIn(max = maxH).androidx_bg().verticalScrollCompat().horizontalScrollCompat().padding(14.dp)) {
                    Text(f.optString("content"), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.5.sp, color = Ink, softWrap = false) } }
        } else { val l = tree
            when { l == null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                l.isEmpty() -> Text(tr(R.string.sl_empty), color = Muted, modifier = Modifier.padding(vertical = 24.dp))
                else -> LazyColumn(Modifier.heightIn(max = maxH).padding(top = 8.dp)) { items(l, key = { it.optString("path") }) { x ->
                    Row(Modifier.fillMaxWidth().clickableCompat { if (preview) open = JSONObject().put("path", x.optString("path")).put("content", "// " + x.optString("path") + "\n") else if (ws != null) scope.launch { runCatching { open = Backend.devFile(ws, x.optString("path")) }.onFailure { err = it.message } } }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Description, null, tint = Muted, modifier = Modifier.size(20.dp))
                        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                            Text(x.optString("path"), Modifier.weight(1f).padding(horizontal = 12.dp), color = Ink, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        Text("${(x.optInt("bytes") + 1023) / 1024} KB", color = Muted, fontSize = 12.sp) } } } } }
    }
}
@Composable private fun Modifier.androidx_bg() = this.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
@Composable private fun Modifier.verticalScrollCompat() = this.verticalScroll(androidx.compose.foundation.rememberScrollState())
@Composable private fun Modifier.horizontalScrollCompat() = this.horizontalScroll(androidx.compose.foundation.rememberScrollState())
private fun Modifier.clickableCompat(f: () -> Unit) = this.clickable(onClick = f)
