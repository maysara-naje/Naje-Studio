package com.qelva.naje

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Quiet Ask / Imagine / Build strip — NAJE names only. */
@Composable fun AskImagineBuildTabs(active: String, onAsk: () -> Unit, onImagine: () -> Unit, onBuild: () -> Unit) {
    // Removed: اسأل / تخيل / بناء strip — mode via drawer chips + studios only.
}

private data class BuildTpl(val id: String, val ar: String, val en: String, val icon: ImageVector)

private val BUILD_TEMPLATES get() = listOf(
    BuildTpl("bio", "صفحة البايو", "Bio page", Icons.Outlined.Language),
    BuildTpl("products", "عارض المنتجات", "Product viewer", Icons.Outlined.ViewInAr),
    BuildTpl("vectors", "حقل المتجهات", "Vector field", Icons.Outlined.Add),
    BuildTpl("meme", "مولد ميمز", "Meme generator", Icons.Outlined.Mood),
    BuildTpl("runner", "لعبة ركض لا نهائي", "Endless runner", Icons.Outlined.SportsEsports),
    BuildTpl("qr", "مولد QR", "QR generator", Icons.Outlined.QrCode),
)

/** Empty Build home: calm hammer + your apps + template chips. */
@Composable fun BuildEmptyHome(modifier: Modifier, apps: List<JSONObject>, onPickTemplate: (String) -> Unit, onOpenApp: (JSONObject) -> Unit, onRefreshTemplates: () -> Unit) {
    var tplSeed by remember { mutableStateOf(0) }
    val tpl = remember(tplSeed) { BUILD_TEMPLATES.shuffled().take(2) }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(72.dp).clip(CircleShape).background(Field), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Handyman, null, Modifier.size(32.dp), tint = Muted)
        }
        Spacer(Modifier.height(14.dp))
        Text(if (Lang.en) "What should we build?" else "شو بدنا نبني؟", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(36.dp))
        // Your apps
        Column(Modifier.fillMaxWidth()) {
            Text(if (Lang.en) "Your apps" else "تطبيقاتك", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            if (apps.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(18.dp)).background(Field).border(0.75.dp, Line.copy(alpha = .5f), RoundedCornerShape(18.dp)).padding(16.dp), contentAlignment = Alignment.CenterStart) {
                    Text(if (Lang.en) "Nothing published yet — describe an app below." else "ما في شي منشور بعد — وصف تطبيق تحت.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            } else {
                Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    apps.take(2).forEach { app -> BuildAppCard(Modifier.weight(1f), app) { onOpenApp(app) } }
                    if (apps.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Column(Modifier.fillMaxWidth()) {
            Text(if (Lang.en) "Create from a template" else "إنشاء من قالب", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).border(1.dp, Line.copy(alpha = .7f), CircleShape).clickable {
                    tplSeed++; onRefreshTemplates()
                }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Refresh, if (Lang.en) "Refresh" else "تحديث", Modifier.size(18.dp), tint = Muted)
                }
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tpl.forEach { t ->
                        Row(Modifier.clip(RoundedCornerShape(22.dp)).background(Field).clickable { onPickTemplate(if (Lang.en) t.en else t.ar) }.heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(t.icon, null, Modifier.size(16.dp), tint = Muted); Spacer(Modifier.width(8.dp))
                            Text(if (Lang.en) t.en else t.ar, color = Ink, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable private fun BuildAppCard(mod: Modifier, app: JSONObject, onOpen: () -> Unit) {
    val title = app.optString("name").ifBlank { app.optString("slug").ifBlank { "NAJE" } }
    Box(mod.fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(Ink).clickable(onClick = onOpen)) {
        Column(Modifier.padding(12.dp)) {
            Text("NAJE", color = Paper, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(if (Lang.en) "App" else "تطبيق", color = Paper.copy(alpha = .7f), fontSize = 10.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Text(title.take(18), color = Paper, fontSize = 12.sp, maxLines = 1)
        }
    }
}

/** In-chat project preview card: Open + quiet overflow (update / files / download / push Github). NAJE only. */
@Composable fun BuildProjectCard(slug: String, title: String = "NAJE", preview: Boolean, onOpen: () -> Unit, onPublish: () -> Unit, onFiles: () -> Unit = {}, onDownload: () -> Unit = {}, onPushGithub: () -> Unit = {}, onRefresh: () -> Unit = {}) {
    var menu by remember { mutableStateOf(false) }
    val url = "https://${slug.ifBlank { "app" }}.qelva.site"
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(20.dp)).background(Ink)) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = Paper, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(if (Lang.en) "Your project" else "مشروعك", color = Paper.copy(alpha = .75f), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Text(url.removePrefix("https://"), color = Paper.copy(alpha = .45f), fontSize = 11.sp)
            }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton({ menu = true }, Modifier.size(40.dp).clip(CircleShape).background(Paper.copy(alpha = .12f))) {
                        Icon(Icons.Outlined.MoreVert, if (Lang.en) "More" else "المزيد", tint = Paper, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(menu, { menu = false }, containerColor = Pop, shape = RoundedCornerShape(16.dp)) {
                        DropdownMenuItem({ Text(if (Lang.en) "Update" else "تحديث") }, { menu = false; onRefresh() }, leadingIcon = { Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp)) })
                        DropdownMenuItem({ Text(if (Lang.en) "View files" else "عرض الملفات") }, { menu = false; onFiles() }, leadingIcon = { Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp)) })
                        DropdownMenuItem({ Text(if (Lang.en) "Download" else "تحميل") }, { menu = false; onDownload() }, leadingIcon = { Icon(Icons.Outlined.Download, null, Modifier.size(18.dp)) })
                        DropdownMenuItem({ Text(if (Lang.en) "Push to Github" else "ادفع إلى Github") }, { menu = false; onPushGithub() }, leadingIcon = { Icon(Icons.Outlined.Code, null, Modifier.size(18.dp)) })
                        DropdownMenuItem({ Text(if (Lang.en) "Publish…" else "نشر…") }, { menu = false; onPublish() }, leadingIcon = { Icon(Icons.Outlined.Publish, null, Modifier.size(18.dp)) })
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(Modifier.clip(RoundedCornerShape(22.dp)).background(Paper.copy(alpha = .18f)).clickable(onClick = onOpen).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp), tint = Paper)
                    Spacer(Modifier.width(6.dp))
                    Text(if (Lang.en) "Open" else "افتح", color = Paper, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                val ctx = LocalContext.current
                IconButton({
                    ctx.startActivity(android.content.Intent.createChooser(
                        android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, url),
                        if (Lang.en) "Share" else "مشاركة"))
                }, Modifier.size(40.dp).clip(CircleShape).background(Paper.copy(alpha = .12f))) {
                    Icon(Icons.Outlined.Share, if (Lang.en) "Share" else "مشاركة", tint = Paper, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/* ─── Publish / Secrets / Settings sheets ─── */

data class BuildSecret(val key: String, val value: String = "", val saved: Boolean = false)
data class BuildSettings(var najeApi: Boolean = true, var remix: Boolean = false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BuildPublishSheet(
    preview: Boolean,
    projectId: String?,
    initialSlug: String = "naje",
    dismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var slug by remember { mutableStateOf(initialSlug.lowercase().replace(Regex("[^a-z0-9-]"), "-").trim('-').ifBlank { "naje" }) }
    var coverTick by remember { mutableStateOf(0) }
    var sheet by remember { mutableStateOf<String?>(null) } // settings | secrets | access | domain
    var busy by remember { mutableStateOf(false) }
    var published by remember { mutableStateOf(true) }
    val url = "https://${slug.ifBlank { "app" }}.qelva.site"
    ModalBottomSheet(dismiss, containerColor = Paper, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState()).animateContentSize()) {
            Box(Modifier.fillMaxWidth()) {
                Text(if (Lang.en) "Publish app" else "نشر التطبيق", Modifier.align(Alignment.Center), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                IconButton(dismiss, Modifier.align(Alignment.CenterEnd).size(40.dp)) { Icon(Icons.Outlined.Close, null, tint = Muted) }
            }
            Spacer(Modifier.height(8.dp))
            // Dual cover previews
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BuildCoverPreview(Modifier.weight(1f), if (Lang.en) "Standard preview" else "معاينة عادية", coverTick) { coverTick++ }
                BuildCoverPreview(Modifier.weight(1f), if (Lang.en) "Share preview" else "معاينة المشاركة", coverTick) { coverTick++ }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                BuildCircleAction(Icons.Outlined.Share, if (Lang.en) "Share" else "مشاركة") {
                    ctx.startActivity(android.content.Intent.createChooser(
                        android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, url), null))
                }
                BuildCircleAction(Icons.Outlined.Language, if (Lang.en) "Open" else "افتح") {
                    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                }
                BuildCircleAction(Icons.Outlined.MoreHoriz, if (Lang.en) "More" else "أكثر") { sheet = "settings" }
            }
            Spacer(Modifier.height(18.dp))
            Text(if (Lang.en) "App link" else "رابط التطبيق", color = Muted, fontSize = 12.sp, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Raised).border(0.75.dp, Line.copy(alpha = .55f), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = slug,
                    onValueChange = { slug = it.lowercase().replace(Regex("[^a-z0-9-]"), "-") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("name") },
                    trailingIcon = { Text(".qelva.site", color = Muted, fontSize = 13.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                        focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                        cursorColor = Ink, focusedTextColor = Ink, unfocusedTextColor = Ink),
                )
                IconButton({ copySensitive(ctx, "link", url) }) { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp), tint = Muted) }
            }
            Spacer(Modifier.height(14.dp))
            listOf(
                Triple(Icons.Outlined.Settings, if (Lang.en) "Settings" else "الإعدادات", "settings"),
                Triple(Icons.Outlined.Lock, if (Lang.en) "Secrets" else "الأسرار", "secrets"),
                Triple(Icons.Outlined.Public, if (Lang.en) "Access" else "الوصول", "access"),
                Triple(Icons.Outlined.Link, if (Lang.en) "Custom domain" else "دومين مخصص", "domain"),
            ).forEach { (ic, label, id) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Raised).clickable { sheet = id }.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(ic, null, Modifier.size(20.dp), tint = Ink)
                    Spacer(Modifier.width(12.dp))
                    Text(label, Modifier.weight(1f), color = Ink, fontSize = 15.sp)
                    Icon(Icons.Outlined.ChevronLeft, null, Modifier.size(18.dp), tint = Muted)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({
                    busy = true
                    scope.launch {
                        if (!preview && projectId != null) runCatching {
                            Backend.call("/v1/build/projects/$projectId/unpublish", JSONObject())
                        }
                        published = false; busy = false
                    }
                }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(26.dp), border = BorderStroke(0.dp, androidx.compose.ui.graphics.Color.Transparent),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Field, contentColor = MaterialTheme.colorScheme.error), enabled = !busy && published) {
                    Text(if (Lang.en) "Unpublish" else "إلغاء النشر", fontWeight = FontWeight.SemiBold)
                }
                Button({
                    busy = true
                    scope.launch {
                        if (!preview) runCatching {
                            val body = JSONObject().put("slug", slug)
                            if (projectId != null) Backend.call("/v1/build/projects/$projectId/publish", body)
                            else Backend.call("/v1/build/projects", body.put("publish", true))
                        }
                        published = true; busy = false
                        android.widget.Toast.makeText(ctx, if (Lang.en) "Published · $url" else "نُشر · $url", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(Ink, Paper), enabled = !busy) {
                    Text(if (Lang.en) "Republish" else "إعادة النشر", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    when (sheet) {
        "settings" -> BuildSettingsSheet(preview, projectId) { sheet = null }
        "secrets" -> BuildSecretsSheet(preview, projectId) { sheet = null }
        "access" -> BuildAccessSheet { sheet = null }
        "domain" -> BuildDomainSheet(slug) { sheet = null }
    }
}

@Composable private fun BuildCoverPreview(mod: Modifier, label: String, tick: Int, onRegen: () -> Unit) {
    Column(mod) {
        Text(label, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp).fillMaxWidth(), textAlign = TextAlign.Center)
        Box(Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(16.dp)).background(Ink)) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NAJE", color = Paper, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(if (Lang.en) "Think · Create · Build" else "فكّر · أبدع · ابنِ", color = Paper.copy(alpha = .7f), fontSize = 10.sp)
                // tick forces recomposition when regenerated
                Text("v$tick", color = Paper.copy(alpha = .25f), fontSize = 9.sp)
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(8.dp).clip(RoundedCornerShape(16.dp)).background(Paper.copy(alpha = .15f)).clickable(onClick = onRegen).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Refresh, null, Modifier.size(14.dp), tint = Paper)
                Spacer(Modifier.width(4.dp))
                Text(if (Lang.en) "Regenerate" else "إعادة إنشاء", color = Paper, fontSize = 11.sp)
            }
        }
    }
}

@Composable private fun BuildCircleAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(Field).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(22.dp), tint = Ink)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Muted, fontSize = 11.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BuildSecretsSheet(preview: Boolean, projectId: String?, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var secrets by remember {
        mutableStateOf(
            if (preview) listOf(
                BuildSecret("ADMIN_EMAIL", saved = true),
                BuildSecret("GOOGLE_CLOUD_PROJECT", saved = true),
                BuildSecret("NAJE_USE_VERTEX_AI", saved = true),
                BuildSecret("VERTEX_AI_LOCATION", saved = true),
            ) else emptyList()
        )
    }
    var adding by remember { mutableStateOf(false) }
    var newKey by remember { mutableStateOf("") }
    var newVal by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(projectId) {
        if (!preview && projectId != null) {
            runCatching {
                val j = JSONObject(Backend.get("/v1/build/projects/$projectId/secrets"))
                val arr = j.optJSONArray("secrets") ?: JSONArray()
                secrets = (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    BuildSecret(o.optString("key"), "", saved = true)
                }
            }
        }
    }
    ModalBottomSheet(dismiss, containerColor = Paper) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(dismiss) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Ink) }
                Text(if (Lang.en) "Secrets" else "الأسرار", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(if (Lang.en) "Environment variables for your app. Values are hidden after save." else "المتغيرات البيئية المتاحة لتطبيقك. تُخفى القيم بعد الحفظ.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
            secrets.forEachIndexed { i, s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Raised).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.key, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(if (s.saved) "··········" else s.value.take(24), color = Muted, fontSize = 13.sp)
                    }
                    IconButton({ secrets = secrets.toMutableList().also { it.removeAt(i) } }, Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Close, null, Modifier.size(16.dp), tint = Muted)
                    }
                }
            }
            if (adding) {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(Raised).padding(12.dp)) {
                    OutlinedTextField(newKey, { newKey = it }, Modifier.fillMaxWidth(), placeholder = { Text("KEY") }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(newVal, { newVal = it }, Modifier.fillMaxWidth(), placeholder = { Text(if (Lang.en) "Value" else "القيمة") }, singleLine = true, shape = RoundedCornerShape(12.dp))
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({ adding = false }) { Text(if (Lang.en) "Cancel" else "إلغاء") }
                        TextButton({
                            if (newKey.isNotBlank()) {
                                secrets = secrets + BuildSecret(newKey.trim(), newVal, saved = false)
                                newKey = ""; newVal = ""; adding = false
                            }
                        }) { Text(if (Lang.en) "Add" else "أضف") }
                    }
                }
            } else {
                TextButton({ adding = true }, Modifier.padding(top = 8.dp).clip(RoundedCornerShape(20.dp)).background(Field)) {
                    Text(if (Lang.en) "Add secret" else "إضافة سر", color = Ink)
                }
            }
            Spacer(Modifier.height(20.dp))
            Button({
                busy = true
                scope.launch {
                    if (!preview && projectId != null) runCatching {
                        Backend.call("/v1/build/projects/$projectId/secrets", JSONObject().put("secrets", JSONArray(secrets.map {
                            JSONObject().put("key", it.key).put("value", it.value)
                        })))
                    }
                    secrets = secrets.map { it.copy(value = "", saved = true) }
                    busy = false
                    android.widget.Toast.makeText(ctx, if (Lang.en) "Saved" else "حُفظ", android.widget.Toast.LENGTH_SHORT).show()
                }
            }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(Ink, Paper), enabled = !busy) {
                Text(if (Lang.en) "Save" else "حفظ", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BuildSettingsSheet(preview: Boolean, projectId: String?, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var najeApi by remember { mutableStateOf(true) }
    var remix by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(projectId) {
        if (!preview && projectId != null) runCatching {
            val j = JSONObject(Backend.get("/v1/build/projects/$projectId/settings"))
            najeApi = j.optBoolean("najeApi", true)
            remix = j.optBoolean("remix", false)
        }
    }
    ModalBottomSheet(dismiss, containerColor = Paper) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(dismiss) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Ink) }
                Text(if (Lang.en) "Settings" else "الإعدادات", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            BuildToggleCard(
                on = najeApi,
                title = if (Lang.en) "NAJE / Qelva APIs" else "واجهات برمجة التطبيقات لناجي وQelva",
                desc = if (Lang.en) "Allow your app to use chat, images and voice from NAJE models." else "اسمح لتطبيقك أن يستخدم الدردشة والصور والصوت من نماذج ناجي.",
                onChange = { najeApi = it },
            )
            Spacer(Modifier.height(10.dp))
            BuildToggleCard(
                on = remix,
                title = if (Lang.en) "Remix" else "ريمكس",
                desc = if (Lang.en) "Let others make an editable copy of this app. Their changes won’t affect your original." else "خلّ غيرك يسوي نسخة قابلة للتعديل من هالتطبيق. أي تعديلات يسوونها ما راح تأثر على نسختك الأصلية.",
                onChange = { remix = it },
            )
            Spacer(Modifier.height(24.dp))
            Button({
                busy = true
                scope.launch {
                    if (!preview && projectId != null) runCatching {
                        Backend.call("/v1/build/projects/$projectId/settings", JSONObject().put("najeApi", najeApi).put("remix", remix))
                    }
                    busy = false
                    android.widget.Toast.makeText(ctx, if (Lang.en) "Saved" else "حُفظ", android.widget.Toast.LENGTH_SHORT).show()
                    dismiss()
                }
            }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(Ink, Paper), enabled = !busy) {
                Text(if (Lang.en) "Save" else "حفظ", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable private fun BuildToggleCard(on: Boolean, title: String, desc: String, onChange: (Boolean) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Raised).padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = Paper, uncheckedTrackColor = Field, uncheckedThumbColor = Muted))
        }
        Text(desc, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BuildAccessSheet(dismiss: () -> Unit) {
    ModalBottomSheet(dismiss, containerColor = Paper) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(dismiss) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Ink) }
                Text(if (Lang.en) "Access" else "الوصول", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(if (Lang.en) "Anyone with the link can open the published site. Editing stays with you." else "أي شخص معه الرابط يقدر يفتح الموقع المنشور. التعديل يبقى عندك.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BuildDomainSheet(slug: String, dismiss: () -> Unit) {
    ModalBottomSheet(dismiss, containerColor = Paper) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(dismiss) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Ink) }
                Text(if (Lang.en) "Custom domain" else "دومين مخصص", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(if (Lang.en) "Your app is live at $slug.qelva.site. Custom domains come next." else "تطبيقك على $slug.qelva.site. الدومين المخصص جاي قريب.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Load user's build projects from /v1/build/projects (graceful empty). */
suspend fun loadBuildProjects(preview: Boolean): List<JSONObject> {
    if (preview) return listOf(JSONObject().put("name", "NAJE").put("slug", "naje").put("id", "demo"))
    return runCatching {
        val j = JSONObject(Backend.get("/v1/build/projects"))
        val arr = j.optJSONArray("projects") ?: j.optJSONArray("items") ?: JSONArray()
        (0 until arr.length()).map { arr.getJSONObject(it) }
    }.getOrDefault(emptyList())
}
