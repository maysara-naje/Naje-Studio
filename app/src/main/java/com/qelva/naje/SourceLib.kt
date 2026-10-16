package com.qelva.naje

import androidx.compose.foundation.layout.*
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
                        Text(android.text.format.DateUtils.getRelativeTimeSpanString(it.optLong("createdAt", now)).toString(), color = Muted, fontSize = 12.sp) }
                    IconButton({ ask = it }) { Icon(Icons.Outlined.DeleteOutline, tr(R.string.sl_delete), tint = Muted) } } } } }
    } }
    ask?.let { item -> AlertDialog({ ask = null }, confirmButton = { TextButton({ ask = null
            if (preview) items = items?.filter { it !== item } else if (ws != null) scope.launch { runCatching { Backend.sourceDelete(ws, item.optString("_id")); items = items?.filter { it !== item } }.onFailure { err = it.message } } }) { Text(tr(R.string.sl_delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ ask = null }) { Text(tr(R.string.sl_cancel)) } },
        title = { Text(tr(R.string.sl_ask)) }, text = { Text(item.optString("title")) }) }
}
