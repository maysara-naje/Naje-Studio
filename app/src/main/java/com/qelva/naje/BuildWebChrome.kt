package com.qelva.naje

import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Pure payload builders for the site-settings save (unit-tested). Server contract, verified against
 *  the settings screens: project name via PATCH /v1/build/projects/$pid (BsOverview),
 *  SEO title/description via POST /v1/build/projects/$pid/config {seo} (BsSeo),
 *  language/direction via POST /v1/build/projects/$pid/design {lang, dir} (BsDesign merges partial updates). */
internal fun buildProjectNamePayload(name: String): JSONObject = JSONObject().put("name", name)
internal fun buildSiteSeoPayload(title: String, description: String): JSONObject =
    JSONObject().put("seo", JSONObject().put("title", title).put("description", description))
/** Design language/direction update. The design endpoint merges partial updates
 *  (BsDesign saves {tokens} alone), so sending only {lang, dir} never wipes tokens. */
internal fun buildSiteDesignPayload(langAr: Boolean): JSONObject =
    JSONObject().put("lang", if (langAr) "ar" else "en").put("dir", if (langAr) "rtl" else "ltr")
/** Secrets save body: server keeps values hidden, so already-saved keys are sent with an empty
 *  value to mean "keep". Same contract as PubSecretsSheet. */
internal fun buildSecretsPayload(rows: List<Pair<String, String>>): JSONObject =
    JSONObject().put("secrets", JSONArray(rows.map { (k, v) -> JSONObject().put("key", k).put("value", v) }))

private fun L(ar: String, en: String) = if (Lang.en) en else ar

// ─── 1. WhileWorkingInk (WhileWorkingInk.tsx) ───────────────────────────────

private val INK_LINES = listOf(
    "بتقدر تدردش مع ناجي وهو بيشتغل",
    "اكتب هلق لو بدك يغيّر الاتجاه",
    "هو لسه ما سلّم. الصندوق مفتوح",
)
private val INK_LINES_EN = listOf(
    "You can keep chatting while Naje works",
    "Type now if you want to change course",
    "It hasn't handed over yet. The box is open",
)

/** Website WhileWorkingInk: types/erases invitation lines; a live activity string takes the pen. */
@Composable fun WhileWorkingInk(activity: String?, modifier: Modifier = Modifier) {
    val live = activity?.trim().orEmpty()
    val lines = if (Lang.en) INK_LINES_EN else INK_LINES
    var text by remember { mutableStateOf("") }
    var resting by remember { mutableStateOf(false) }
    val still = LocalStill.current
    LaunchedEffect(live, still) {
        if (still) { text = live.ifBlank { lines[0] }; resting = live.isNotBlank(); return@LaunchedEffect }
        var index = 0; var pos = 0; var phase = "type"; var eraseFrom = ""
        val prev = text
        if (live.isNotBlank() && prev == live) { text = live; resting = true; return@LaunchedEffect }
        if (live.isNotBlank() && prev.isNotBlank() && live.startsWith(prev)) pos = prev.length
        else if (prev.isNotBlank()) { phase = "erase"; eraseFrom = prev; pos = prev.length }
        while (true) {
            when (phase) {
                "erase" -> {
                    resting = false; pos -= 1; text = eraseFrom.take(pos.coerceAtLeast(0))
                    if (pos <= 0) { phase = "type"; pos = 0; if (live.isBlank()) index = (index + 1) % lines.size; delay(150); continue }
                    delay(16); continue
                }
                "hold" -> {
                    if (live.isNotBlank()) { resting = true; return@LaunchedEffect }
                    phase = "erase"; eraseFrom = lines[index % lines.size]; pos = eraseFrom.length; resting = false; delay(18); continue
                }
                else -> {
                    val line = if (live.isNotBlank()) live else lines[index % lines.size]
                    pos += 1; text = line.take(pos)
                    if (pos >= line.length) { phase = "hold"; resting = live.isNotBlank(); delay(if (live.isNotBlank()) 0 else 1200); continue }
                    resting = false; delay(if (live.isNotBlank()) 26 else 42)
                }
            }
        }
    }
    val liveTint = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF52525B)
    val idleTint = if (IsDark) Color(0xFF71717A) else Color(0xFFA1A1AA)
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = if (live.isNotBlank()) liveTint else idleTint, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (!(resting && live.isNotBlank())) {
            val blink by rememberInfiniteTransition(label = "ink").animateFloat(0f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "c")
            Box(Modifier.padding(start = 2.dp).width(2.dp).height(14.dp).background((if (live.isNotBlank()) liveTint else idleTint).copy(alpha = if (LocalStill.current) 1f else blink)))
        }
    }
}

/** Live activity line for Build composer: this job's last status, else the focused job, else empty. */
fun buildLiveActivity(id: String? = null): String {
    val use = id?.takeIf { it.isNotBlank() }
    val f = if (use != null) WorkLive.fileOf(use) else WorkLive.file
    val n = if (use != null) WorkLive.fileNOf(use) else WorkLive.fileN
    if (!f.isNullOrBlank()) return if (Lang.en) "Writing $f${if (n.isBlank()) "" else " ($n)"}" else "بكتب الملف $f${if (n.isBlank()) "" else " ($n)"}"
    val last = (if (use != null) WorkLive.logOf(use) else WorkLive.log).trim().lineSequence().lastOrNull()?.trim().orEmpty()
    return last.take(80)
}

// ─── 2. Build + popup (UiChatPanel.tsx Camera/Gallery/Files/Skills/Links) ────

@Composable fun BuildPlusPopup(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onFiles: () -> Unit,
    onSkills: () -> Unit,
    onLinks: () -> Unit,
    najeComputer: Boolean = false,
    najeComputerEligible: Boolean = false,
    onNajeComputer: (() -> Unit)? = null,
) {
    if (!expanded) return
    Popup(alignment = Alignment.BottomEnd, offset = androidx.compose.ui.unit.IntOffset(0, -48),
        onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(Modifier.width(248.dp).shadow(16.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
            .background(if (IsDark) Color(0xFF25252B) else Color(0xFFE1E2E8))
            .border(1.dp, if (IsDark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(16.dp))
            .padding(6.dp)) {
            PlusRow(LuCamera, L("كاميرا", "Camera"), Color(0xFF71717A), onCamera)
            PlusRow(LuImage, L("معرض الصور", "Photo gallery"), Color(0xFF71717A), onGallery)
            PlusRow(LuFileCode, L("الملفات", "Files"), Color(0xFF71717A), onFiles)
            Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(W.line.copy(alpha = .7f)))
            PlusRow(LuLayers, L("المهارات (Skills)", "Skills"), Color(0xFF0EA5E9), onSkills)
            PlusRow(LuLink, L("الروابط (Links)", "Links"), Color(0xFFF59E0B), onLinks)
            if (onNajeComputer != null) {
                Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(W.line.copy(alpha = .7f)))
                PlusRow(
                    icon = LuMonitor,
                    label = NajeComputerCopy.label,
                    tint = if (najeComputer) W.ink else Color(0xFF71717A),
                    onClick = onNajeComputer,
                    hint = NajeComputerCopy.hint(najeComputer, najeComputerEligible),
                    on = najeComputer,
                )
            }
        }
    }
}

@Composable private fun PlusRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    hint: String? = null,
    on: Boolean = false,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = tint)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (hint != null) Text(hint, color = W.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (on) {
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(18.dp).clip(CircleShape).background(W.ink), contentAlignment = Alignment.Center) {
                Icon(LuCheck, null, Modifier.size(11.dp), tint = W.inverse)
            }
        }
    }
}

@Composable fun BuildLinkDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var url by remember { mutableStateOf("") }
    AlertDialog(onDismiss, confirmButton = {
        TextButton({ if (url.isNotBlank()) onConfirm(url.trim()); onDismiss() }, enabled = url.isNotBlank()) { Text(L("تضمين", "Inject")) }
    }, dismissButton = { TextButton(onDismiss) { Text(L("إلغاء", "Cancel")) } },
        title = { Text(L("رابط مرجعي", "Reference link")) },
        text = {
            Column {
                Text(L("أدخل رابط الموقع أو الصفحة التي تود محاكاتها أو استلهام تصميمها:", "Enter a site or page URL to mimic or draw design from:"), color = W.muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("https://…") })
            }
        })
}

// ─── 3. NajeCodePane (NajeCodePane.tsx) ─────────────────────────────────────

@Composable fun NajeCodePaneUi(code: String, isStreaming: Boolean, modifier: Modifier = Modifier, onDeploy: (() -> Unit)? = null, fileName: String = "index.html") {
    val clip = LocalClipboardManager.current
    val ctx = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val lines = remember(code) { (if (code.isBlank()) listOf("") else code.split('\n')) }
    Column(modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Color(0xFF0D1117)).border(1.dp, Color(0xFF21262D), RoundedCornerShape(16.dp))) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF161B22)).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(LuCode2, null, Modifier.size(16.dp), tint = Color(0xFFC9D1D9))
            Spacer(Modifier.width(8.dp))
            Text(fileName, color = Color(0xFFE6EDF3), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
            Spacer(Modifier.width(8.dp))
            Text("${lines.size} ${L("سطر", "lines")}", Modifier.clip(CircleShape).background(Color(0xFF21262D)).border(1.dp, Color(0xFF30363D), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                color = Color(0xFFC9D1D9), fontSize = 10.sp)
            if (isStreaming) {
                Spacer(Modifier.width(6.dp))
                Text(L("جاري البث", "Streaming"), Modifier.clip(CircleShape).border(1.dp, Color(0xFF30363D), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                    color = Color(0xFFC9D1D9), fontSize = 10.sp)
            }
            Spacer(Modifier.weight(1f))
            TextButton({ clip.setText(AnnotatedString(code)); copied = true }) {
                Icon(if (copied) LuCheck else LuCopy, null, Modifier.size(14.dp), tint = Color(0xFFC9D1D9)); Spacer(Modifier.width(4.dp))
                Text(if (copied) L("تم النسخ", "Copied") else L("نسخ", "Copy"), color = Color(0xFFC9D1D9), fontSize = 11.sp)
            }
            TextButton({
                runCatching {
                    val f = File(ctx.cacheDir, fileName.substringAfterLast('/').ifBlank { "index.html" }).apply { writeText(code) }
                    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/html").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), f.name))
                }
            }) { Icon(LuDownload, null, Modifier.size(14.dp), tint = Color(0xFFE6EDF3)); Spacer(Modifier.width(4.dp)); Text(L("تنزيل", "Download"), color = Color(0xFFE6EDF3), fontSize = 11.sp) }
            onDeploy?.let { TextButton(it) { Text(L("نشر", "Deploy"), color = Color(0xFFE6EDF3), fontSize = 11.sp) } }
        }
        LaunchedEffect(copied) { if (copied) { delay(2000); copied = false } }
        Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState()).padding(14.dp)) {
            Column(Modifier.width(36.dp), horizontalAlignment = Alignment.End) {
                lines.forEachIndexed { i, _ -> Text("${i + 1}", color = Color(0xFF484F58), fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.height(18.dp)) }
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF21262D)))
            Spacer(Modifier.width(12.dp))
            Text(code.ifBlank { "<!-- ${L("لسّا ما في كود", "No code yet")} -->" }, color = Color(0xFFC9D1D9), fontSize = 12.sp, fontFamily = FontFamily.Monospace, lineHeight = 18.sp)
        }
    }
}

/** Code tab for a Next.js project build: the real file tree (app/, components/, lib/…) from /v1/build. */
@Composable fun NajeProjectFilesPane(meta: ProjectShell.Meta, isStreaming: Boolean, modifier: Modifier = Modifier, onDeploy: (() -> Unit)? = null) {
    var files by remember(meta.pid, meta.version) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var active by remember(meta.pid) { mutableStateOf("") }
    var err by remember(meta.pid, meta.version) { mutableStateOf<String?>(null) }
    LaunchedEffect(meta.pid, meta.version, isStreaming) {
        if (isStreaming) return@LaunchedEffect
        runCatching {
            val a = org.json.JSONObject(Backend.get("/v1/build/projects/${meta.pid}/files?content=1" + (if (meta.version > 0) "&version=${meta.version}" else ""))).optJSONArray("data") ?: org.json.JSONArray()
            (0 until a.length()).map { a.getJSONObject(it).let { f -> f.optString("path") to f.optString("content") } }
        }.onSuccess { l -> files = l; err = null; if (l.none { it.first == active }) active = l.firstOrNull { it.first == "app/page.tsx" }?.first ?: l.firstOrNull()?.first.orEmpty() }
            .onFailure { err = it.message }
    }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Next.js · v${meta.version}", Modifier.clip(CircleShape).background(Color(0xFF21262D)).padding(horizontal = 10.dp, vertical = 6.dp), color = Color(0xFFE6EDF3), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            files.forEach { (path, _) ->
                Text(path, Modifier.clip(CircleShape).background(if (path == active) Color(0xFF30363D) else Color(0xFF161B22)).border(1.dp, Color(0xFF30363D), CircleShape)
                    .clickable { active = path }.padding(horizontal = 10.dp, vertical = 6.dp), color = Color(0xFFC9D1D9), fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
            }
        }
        err?.let { Text(it, color = Color(0xFFF87171), fontSize = 11.sp, modifier = Modifier.padding(4.dp)) }
        NajeCodePaneUi(files.firstOrNull { it.first == active }?.second.orEmpty(), isStreaming, Modifier.weight(1f).fillMaxWidth(), onDeploy = onDeploy, fileName = active.ifBlank { "app/page.tsx" })
    }
}

// ─── 4. NajeUiPreview (NajeUiPreview.tsx chrome) ────────────────────────────

internal fun previewViewportWidthPx(device: String): Int = when (device) {
    "laptop" -> 1280
    "tablet" -> 820
    else -> 390
}

internal fun applyHtmlViewport(html: String, viewportWidth: Int, cssScale: Float): String {
    if (viewportWidth <= 0) return html
    val s = String.format(java.util.Locale.US, "%.4f", cssScale.coerceIn(0.15f, 3.0f))
    val meta = """<meta name="viewport" content="width=$viewportWidth, initial-scale=$s, minimum-scale=0.1, maximum-scale=3.0, user-scalable=yes">"""
    val viewportRe = Regex("""<meta\s+[^>]*name\s*=\s*["']viewport["'][^>]*>""", RegexOption.IGNORE_CASE)
    if (viewportRe.containsMatchIn(html)) return viewportRe.replaceFirst(html, meta)
    val headRe = Regex("""<head[^>]*>""", RegexOption.IGNORE_CASE)
    headRe.find(html)?.let { m ->
        return html.substring(0, m.range.last + 1) + "\n" + meta + html.substring(m.range.last + 1)
    }
    return meta + "\n" + html
}

internal fun applyWebViewViewport(wv: android.webkit.WebView, viewportWidth: Int, frameWidthPx: Int) {
    if (viewportWidth <= 0) return
    val effFramePx = if (frameWidthPx > 0) frameWidthPx else wv.width
    val density = wv.resources.displayMetrics.density.coerceAtLeast(1f)
    val frameDp = if (effFramePx > 0) effFramePx / density else viewportWidth.toFloat()
    val cssScale = (frameDp / viewportWidth.toFloat()).coerceIn(0.15f, 2.0f)
    val scalePct = if (effFramePx > 0) {
        ((effFramePx.toFloat() / viewportWidth.toFloat()) * 100f).toInt().coerceIn(10, 400)
    } else {
        (cssScale * density * 100f).toInt().coerceIn(10, 400)
    }
    wv.settings.useWideViewPort = true
    wv.settings.loadWithOverviewMode = true
    wv.settings.builtInZoomControls = true
    wv.settings.displayZoomControls = false
    wv.setInitialScale(scalePct)
    val s = String.format(java.util.Locale.US, "%.4f", cssScale)
    val js = """
        (function(){
          try {
            var m = document.querySelector('meta[name="viewport"]');
            if (!m) {
              m = document.createElement('meta');
              m.name = 'viewport';
              (document.head || document.documentElement).appendChild(m);
            }
            m.setAttribute('content', 'width=$viewportWidth, initial-scale=$s, minimum-scale=0.1, maximum-scale=3.0, user-scalable=yes');
            document.documentElement.style.minWidth = '${viewportWidth}px';
            document.documentElement.style.width = '${viewportWidth}px';
            if (document.body) { document.body.style.minWidth = '${viewportWidth}px'; }
            window.dispatchEvent(new Event('resize'));
          } catch (e) {}
        })();
    """.trimIndent()
    wv.evaluateJavascript(js, null)
}

@Composable private fun PreviewViewportStage(
    device: String,
    preview: Boolean,
    html: String?,
    directUrl: String?,
    modifier: Modifier = Modifier,
) {
    val viewportW = previewViewportWidthPx(device)
    val density = androidx.compose.ui.platform.LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
        val frameW = minOf(maxWidth, viewportW.dp)
        val frameWPx = with(density) { frameW.roundToPx() }.coerceAtLeast(1)
        val radius = when (device) {
            "phone" -> 24.dp
            "tablet" -> 16.dp
            else -> 10.dp
        }
        val useDirectUrl = !directUrl.isNullOrBlank()
        Box(
            Modifier
                .width(frameW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(radius))
                .border(1.dp, W.line, RoundedCornerShape(radius))
                .background(Color.White),
        ) {
            when {
                useDirectUrl -> BuildPreviewPane(
                    preview = preview,
                    modifier = Modifier.fillMaxSize(),
                    urlOverride = directUrl,
                    viewportWidthPx = viewportW,
                    frameWidthPx = frameWPx,
                )
                !html.isNullOrBlank() -> HtmlView(
                    html = html,
                    modifier = Modifier.fillMaxSize(),
                    viewportWidthPx = viewportW,
                    frameWidthPx = frameWPx,
                    trackActiveWebView = true,
                )
                else -> BuildPreviewPane(
                    preview = preview,
                    modifier = Modifier.fillMaxSize(),
                    viewportWidthPx = viewportW,
                    frameWidthPx = frameWPx,
                )
            }
        }
    }
}

@Composable fun NajeUiPreviewPane(preview: Boolean, modifier: Modifier = Modifier, activityText: String = "", isStreaming: Boolean = false) {
    var device by remember { mutableStateOf("phone") }
    var full by remember { mutableStateOf(false) }
    val html = BuildPub.html
    val shellUrl = remember(html) { ProjectShell.of(html)?.preview?.takeIf { it.startsWith("http") } }
    val directUrl = shellUrl ?: BuildView.url?.takeIf { it.startsWith("http") && html.isNullOrBlank() }
    val viewportW = previewViewportWidthPx(device)
    Column(modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(if (IsDark) Color(0xFF0C0E14) else Color(0xFFF8FAFC))
        .border(1.dp, if (IsDark) Color(0xFF1E293B) else Color(0xFFE2E8F0), RoundedCornerShape(16.dp))) {
        Row(Modifier.fillMaxWidth().background(if (IsDark) Color(0xFF11141C) else Color.White).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clip(RoundedCornerShape(8.dp)).background(if (IsDark) Color(0xFF0F172A) else Color(0xFFF1F5F9)).padding(3.dp)) {
                DeviceChip("phone", device == "phone", LuSmartphone, L("جوال", "Phone")) { device = "phone" }
                DeviceChip("tablet", device == "tablet", LuTablet, L("تابلت", "Tablet")) { device = "tablet" }
                DeviceChip("laptop", device == "laptop", LuMonitor, L("لابتوب", "Laptop")) { device = "laptop" }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                "${viewportW}px",
                Modifier.clip(RoundedCornerShape(6.dp)).background(if (IsDark) Color(0xFF18181B) else Color(0xFFF4F4F5)).padding(horizontal = 6.dp, vertical = 3.dp),
                color = W.muted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            if (isStreaming) {
                Row(Modifier.clip(CircleShape).background(if (IsDark) Color(0xFF18181B) else Color(0xFFF4F4F5)).border(1.dp, W.line, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(activityText.ifBlank { L("ناجي يبني واجهتك…", "Naje is building your UI…") }, color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 140.dp))
                }
            }
            Spacer(Modifier.width(4.dp))
            IconButton({ BuildView.web?.reload() }, Modifier.size(32.dp)) { Icon(LuRotateCw, L("تحديث", "Reload"), Modifier.size(16.dp), tint = W.zinc700) }
            IconButton({ full = true }, Modifier.size(32.dp)) { Icon(LuMaximize, L("ملء الشاشة", "Fullscreen"), Modifier.size(16.dp), tint = W.zinc700) }
        }
        PreviewViewportStage(device = device, preview = preview, html = html, directUrl = directUrl, modifier = Modifier.weight(1f))
    }
    if (full) Dialog({ full = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(if (IsDark) Color.Black else Color(0xFFF1F5F9)).systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ full = false }) { Icon(LuX, L("إغلاق", "Close"), tint = W.ink) }
                Spacer(Modifier.weight(1f))
                Row(Modifier.clip(RoundedCornerShape(8.dp)).background(if (IsDark) Color(0xFF0F172A) else Color.White).padding(3.dp)) {
                    DeviceChip("phone", device == "phone", LuSmartphone, L("جوال", "Phone")) { device = "phone" }
                    DeviceChip("tablet", device == "tablet", LuTablet, L("تابلت", "Tablet")) { device = "tablet" }
                    DeviceChip("laptop", device == "laptop", LuMonitor, L("لابتوب", "Laptop")) { device = "laptop" }
                }
                Spacer(Modifier.weight(1f))
                IconButton({ BuildView.web?.reload() }) { Icon(LuRotateCw, L("تحديث", "Reload"), Modifier.size(18.dp), tint = W.ink) }
            }
            PreviewViewportStage(device = device, preview = preview, html = html, directUrl = directUrl, modifier = Modifier.weight(1f))
        }
    }
}

@Composable private fun DeviceChip(id: String, on: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, click: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) W.ink else Color.Transparent).clickable(onClick = click).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = if (on) W.inverse else W.muted)
        Spacer(Modifier.width(4.dp))
        Text(label, color = if (on) W.inverse else W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

// ─── 5. NajeAppSettingsPane + Icons panel ───────────────────────────────────

@Composable fun NajeAppSettingsPaneUi(modifier: Modifier = Modifier, onPreview: () -> Unit = {}, onCode: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val defaultTitle = BuildView.title?.takeIf { it !in listOf("دردشة جديدة", "بناء المواقع والتطبيقات", "واجهات وتصاميم") } ?: BuildPub.project?.optString("name")?.takeIf { it.isNotBlank() } ?: L("موقع ويب تفاعلي", "Interactive web app")
    val defaultDesc = L("تطبيق ويب تفاعلي مبني بتقنيات حديثة ومتجاوب مع كافة الشاشات.", "An interactive web app built with modern tech, responsive on every screen.")
    var siteTitle by remember { mutableStateOf(defaultTitle) }
    var siteDesc by remember { mutableStateOf(defaultDesc) }
    var langAr by remember { mutableStateOf(true) }
    var langTouched by remember { mutableStateOf(false) }
    var customDomain by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveErr by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    val liveUrl = BuildPub.openUrl() ?: BuildView.url ?: "https://naje.qelva.site"
    val pid = BuildPub.projectId(ctx)
    data class Env(val id: String, val key: String, val value: String, var hidden: Boolean, val saved: Boolean = false)
    val env = remember { mutableStateListOf<Env>() }
    var adding by remember { mutableStateOf(false) }
    var newKey by remember { mutableStateOf("") }
    var newVal by remember { mutableStateOf("") }
    var secLoading by remember(pid) { mutableStateOf(pid != null) }
    var secErr by remember(pid) { mutableStateOf<String?>(null) }
    var secConfigured by remember(pid) { mutableStateOf(true) }
    var secSaving by remember { mutableStateOf(false) }
    val clip = LocalClipboardManager.current
    // Real secrets from the server (keys only — values are hidden server-side, same as PubSecretsSheet).
    LaunchedEffect(pid) {
        if (pid == null) { secLoading = false; return@LaunchedEffect }
        secLoading = true; secErr = null
        runCatching { JSONObject(Backend.get("/v1/build/projects/$pid/secrets")) }.onSuccess { j ->
            secConfigured = j.optBoolean("configured", true)
            val a = j.optJSONArray("secrets") ?: JSONArray()
            env.clear(); (0 until a.length()).forEach { env.add(Env(System.currentTimeMillis().toString() + it, a.getJSONObject(it).optString("key"), "", true, true)) }
        }.onFailure { secErr = it.message }
        secLoading = false
    }
    // Prefill from the server so re-entry shows saved values and the lang toggle
    // reflects the design config (never overwrite what the user already typed).
    LaunchedEffect(pid) {
        if (pid == null) return@LaunchedEffect
        runCatching { Backend.v1Get("/build/projects/$pid/config") }.onSuccess { cfg ->
            cfg.optJSONObject("seo")?.let { seo ->
                val st = seo.optString("title"); val sd = seo.optString("description")
                if (st.isNotBlank() && siteTitle == defaultTitle) siteTitle = st
                if (sd.isNotBlank() && siteDesc == defaultDesc) siteDesc = sd
            }
        }
        runCatching { Backend.v1Get("/build/projects/$pid/design") }.onSuccess { d ->
            if (!langTouched) langAr = d.optString("lang", if (langAr) "ar" else "en") != "en"
        }
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(if (IsDark) Color(0xFF0C0D12) else Color(0xFFF8FAFC)).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(W.ink), contentAlignment = Alignment.Center) {
                Icon(LuSettings, null, Modifier.size(20.dp), tint = W.inverse) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(L("إعدادات الموقع والنشر", "Site & publish settings"), color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Text(L("تخصيص هوية الموقع، الروابط، المتغيرات، وإعدادات البناء الحقيقية", "Identity, links, env vars, and real build settings"), color = W.muted, fontSize = 11.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onPreview, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Icon(LuEye, null, Modifier.size(14.dp)); Spacer(Modifier.width(6.dp)); Text(L("المعاينة الحية", "Live preview"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Button({
                if (saving) return@Button
                val name = siteTitle.trim()
                if (pid == null) { saveErr = L("ابنِ الموقع أول، بعدين بتنحفظ الإعدادات.", "Build the site first, then settings can be saved."); return@Button }
                saving = true; saveErr = null
                scope.launch {
                    runCatching {
                        if (name.isNotEmpty()) Backend.send("/v1/build/projects/$pid", buildProjectNamePayload(name), "PATCH")
                        Backend.v1("/build/projects/$pid/config", buildSiteSeoPayload(name, siteDesc.trim()))
                        Backend.v1("/build/projects/$pid/design", buildSiteDesignPayload(langAr))
                    }.onSuccess {
                        if (name.isNotEmpty()) { BuildView.title = name; BuildPub.name = name }
                        saved = true
                        android.widget.Toast.makeText(ctx, L("تم حفظ إعدادات الموقع وتحديث الهوية بنجاح", "Site settings saved"), android.widget.Toast.LENGTH_SHORT).show()
                    }.onFailure { saveErr = it.message }
                    saving = false
                }
            }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(W.ink, W.inverse), enabled = !saving) {
                Icon(if (saved && !saving) LuCheck else LuDownload, null, Modifier.size(14.dp)); Spacer(Modifier.width(6.dp))
                Text(if (saving) L("جاري الحفظ…", "Saving…") else if (saved) L("تم الحفظ", "Saved") else L("حفظ التغييرات", "Save changes"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        saveErr?.let { Text(it, color = Color(0xFFF43F5E), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp)) }
        LaunchedEffect(saved) { if (saved) { delay(2500); saved = false } }

        SettingsCard(L("هوية الموقع والبيانات التعريفية (SEO)", "Site identity & SEO"), LuEye) {
            Text(L("عنوان الموقع (Title)", "Site title"), color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(siteTitle, { siteTitle = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
            Spacer(Modifier.height(12.dp))
            Text(L("لغة الموقع والاتجاه", "Language & direction"), color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LangChip(L("العربية (RTL)", "Arabic (RTL)"), langAr) { langAr = true; langTouched = true }
                LangChip("English (LTR)", !langAr) { langAr = false; langTouched = true }
            }
            Spacer(Modifier.height(12.dp))
            Text(L("وصف الموقع (Meta Description)", "Meta description"), color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(siteDesc, { siteDesc = it }, Modifier.fillMaxWidth().heightIn(min = 80.dp), maxLines = 4, shape = RoundedCornerShape(12.dp))
        }

        SettingsCard(L("روابط التشغيل والنشر (Live URL)", "Live URL & publish"), LuLink) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (IsDark) Color(0xFF18181B) else Color(0xFFF4F4F5)).border(1.dp, W.line, RoundedCornerShape(16.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(L("رابط المعاينة المباشر", "Live preview URL"), color = W.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(liveUrl, color = W.ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton({ clip.setText(AnnotatedString(liveUrl)); copied = true }) { Text(if (copied) L("تم النسخ!", "Copied!") else L("نسخ الرابط", "Copy"), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            LaunchedEffect(copied) { if (copied) { delay(2000); copied = false } }
            Spacer(Modifier.height(12.dp))
            Text(L("ربط نطاق خاص (Custom Domain)", "Custom domain"), color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(customDomain, { customDomain = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("example.com") }, shape = RoundedCornerShape(12.dp))
                Button({
                    // No fake success toast: the domain sheet performs the real link + verify flow.
                    if (customDomain.isNotBlank()) BuildPub.sheet = "domain"
                }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(W.ink, W.inverse)) { Text(L("ربط النطاق", "Connect"), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(10.dp))
            TextButton({ BuildPub.sheet = "publish" }) { Text(L("فتح لوحة النشر الكاملة", "Open full publish panel"), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            TextButton({ BuildPub.sheet = "secrets" }) { Text(L("إدارة الأسرار على السيرفر", "Manage server secrets"), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }

        SettingsCard(L("متغيرات البيئة الحقيقية (Environment Variables)", "Environment variables"), LuSettings) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(L("تُستخدم لربط خدمات خارجية أو مفاتيح API", "Wire external services or API keys"), color = W.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                TextButton({ adding = !adding }) { Icon(LuPlus, null, Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text(L("إضافة متغير", "Add variable"), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            if (pid == null) {
                Text(L("ابنِ الموقع أول، بعدين بتنحفظ المتغيرات على السيرفر.", "Build the site first, then variables are stored on the server."), color = W.muted, fontSize = 11.sp)
            } else if (secLoading) {
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }
            } else {
                secErr?.let {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(it, color = Color(0xFFF43F5E), fontSize = 11.sp, modifier = Modifier.weight(1f))
                        TextButton({ secErr = null; secLoading = true; scope.launch {
                            runCatching { JSONObject(Backend.get("/v1/build/projects/$pid/secrets")) }.onSuccess { j ->
                                secConfigured = j.optBoolean("configured", true)
                                val a = j.optJSONArray("secrets") ?: JSONArray()
                                env.clear(); (0 until a.length()).forEach { env.add(Env(System.currentTimeMillis().toString() + it, a.getJSONObject(it).optString("key"), "", true, true)) }
                            }.onFailure { e -> secErr = e.message }
                            secLoading = false
                        } }) { Text(L("إعادة", "Retry")) }
                    }
                }
                if (!secConfigured) Text(L("الأسرار مش متاحة على السيرفر لسّا.", "Secrets aren't available on the server yet."), color = Color(0xFFF43F5E), fontSize = 11.sp)
                if (adding) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(newKey, { newKey = it.uppercase().replace(Regex("[^A-Z0-9_]"), "_") }, Modifier.weight(1f), singleLine = true, placeholder = { Text("API_ENDPOINT") }, shape = RoundedCornerShape(12.dp))
                        OutlinedTextField(newVal, { newVal = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text(L("القيمة...", "Value…")) }, shape = RoundedCornerShape(12.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton({ adding = false }) { Text(L("إلغاء", "Cancel")) }
                        TextButton({
                            if (newKey.isNotBlank()) {
                                env.add(Env(System.currentTimeMillis().toString(), newKey, newVal, false, false))
                                newKey = ""; newVal = ""; adding = false
                            }
                        }) { Text(L("إضافة", "Add"), fontWeight = FontWeight.Bold) }
                    }
                }
                if (env.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(LuSettings, null, Modifier.size(24.dp), tint = W.muted.copy(alpha = .4f))
                        Spacer(Modifier.height(8.dp))
                        Text(L("لا توجد متغيرات بيئة مضافة حالياً", "No environment variables yet"), color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else env.forEach { v ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (IsDark) Color(0xFF18181B) else Color(0xFFF4F4F5)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(v.key, color = W.ink, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(if (v.saved || v.hidden) "••••••••" else v.value.ifBlank { "••••••••" }, color = W.muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        if (!v.saved) IconButton({ val i = env.indexOfFirst { it.id == v.id }; if (i >= 0) env[i] = v.copy(hidden = !v.hidden) }, Modifier.size(32.dp)) {
                            Icon(LuEye, null, Modifier.size(14.dp), tint = W.muted) }
                        IconButton({ env.removeAll { it.id == v.id } }, Modifier.size(32.dp)) { Icon(LuX, null, Modifier.size(14.dp), tint = Color(0xFFF43F5E)) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (!secConfigured) Text(L("الحفظ معطّل", "Saving disabled"), color = W.muted, fontSize = 11.sp)
                    Button({
                        if (secSaving) return@Button
                        secSaving = true; secErr = null
                        scope.launch {
                            runCatching {
                                val rows = env.filter { it.key.isNotBlank() }.map { it.key to (if (it.saved) "" else it.value) }
                                Backend.call("/v1/build/projects/$pid/secrets", buildSecretsPayload(rows))
                            }.onSuccess { j ->
                                val a = j.optJSONArray("secrets") ?: JSONArray()
                                val keys = (0 until a.length()).map { a.getJSONObject(it).optString("key") }
                                env.clear(); keys.forEachIndexed { i, k -> env.add(Env(System.currentTimeMillis().toString() + i, k, "", true, true)) }
                                android.widget.Toast.makeText(ctx, L("تم حفظ الأسرار", "Secrets saved"), android.widget.Toast.LENGTH_SHORT).show()
                            }.onFailure { e -> secErr = e.message }
                            secSaving = false
                        }
                    }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(W.ink, W.inverse), enabled = secConfigured && !secSaving) {
                        Text(if (secSaving) L("جاري الحفظ…", "Saving…") else L("حفظ الأسرار على السيرفر", "Save secrets to server"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        NajeAppIconsPanelUi()
        Spacer(Modifier.height(32.dp))
    }
}

@Composable private fun SettingsCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(20.dp)).background(if (IsDark) Color(0xFF13151F) else Color.White)
        .border(1.dp, if (IsDark) Color(0xE627272A) else Color(0xE6E4E4E7), RoundedCornerShape(20.dp)).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(16.dp), tint = Color(0xFF10B981)); Spacer(Modifier.width(8.dp))
            Text(title, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .5f)))
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable private fun RowScope.LangChip(label: String, on: Boolean, click: () -> Unit) {
    Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).background(if (on) W.ink else (if (IsDark) Color(0xFF18181B) else Color(0xFFF4F4F5)))
        .border(1.dp, if (on) W.ink else W.line, RoundedCornerShape(12.dp)).clickable(onClick = click), contentAlignment = Alignment.Center) {
        Text(label, color = if (on) W.inverse else W.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable fun NajeAppIconsPanelUi() {
    val ctx = LocalContext.current
    var symbol by remember { mutableStateOf("hammer") }
    var accent by remember { mutableStateOf("#0ea5e9") }
    var bg by remember { mutableStateOf("#0f172a") }
    var copied by remember { mutableStateOf(false) }
    val clip = LocalClipboardManager.current
    fun svg(): String {
        val inner = when (symbol) {
            "code" -> """<polyline points="16 18 22 12 16 6" stroke="$accent" stroke-width="2.5" fill="none"/><polyline points="8 6 2 12 8 18" stroke="$accent" stroke-width="2.5" fill="none"/>"""
            "zap" -> """<polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2" fill="$accent"/>"""
            "cpu" -> """<rect x="4" y="4" width="16" height="16" rx="2" stroke="$accent" stroke-width="2.5" fill="none"/><rect x="9" y="9" width="6" height="6" fill="$accent"/>"""
            else -> """<path d="M15 12l-8.5 8.5a2.121 2.121 0 0 1-3-3L12 9" stroke="$accent" stroke-width="2.5" fill="none"/><path d="M17.64 15L22 10.64l-4.24-4.24L13.4 10.76" stroke="$accent" stroke-width="2.5" fill="none"/>"""
        }
        return """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="512" height="512"><rect width="24" height="24" rx="6" fill="$bg"/>$inner</svg>"""
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (IsDark) Color(0xFF13151F) else Color.White)
        .border(1.dp, W.line.copy(alpha = .9f), RoundedCornerShape(20.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(LuImage, null, Modifier.size(18.dp), tint = Color(0xFF0EA5E9)); Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(L("هوية وأيقونات التطبيق", "App identity & icons"), color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(L("توليد Favicon وPWA بجودة متجهة", "Generate favicon & PWA icons"), color = W.muted, fontSize = 11.sp)
            }
            TextButton({ clip.setText(AnnotatedString(svg())); copied = true }) { Text(if (copied) L("تم", "Done") else L("نسخ SVG", "Copy SVG"), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            TextButton({
                runCatching {
                    val f = File(ctx.cacheDir, "app-icon.svg").apply { writeText(svg()) }
                    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/svg+xml").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), f.name))
                }
            }) { Text(L("تحميل", "Download"), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
        LaunchedEffect(copied) { if (copied) { delay(2000); copied = false } }
        Spacer(Modifier.height(12.dp))
        Text(L("رمز الأيقونة الأساسي", "Symbol"), color = W.zinc700, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("hammer" to "🔨", "code" to "💻", "cpu" to "⚡", "zap" to "⚡").forEach { (id, emoji) ->
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(if (symbol == id) W.ink else (if (IsDark) Color(0xFF18181B) else Color(0xFFF4F4F5)))
                    .border(1.dp, if (symbol == id) W.ink else W.line, RoundedCornerShape(12.dp)).clickable { symbol = id }, contentAlignment = Alignment.Center) {
                    Text(emoji, fontSize = 18.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)).background(Color(android.graphics.Color.parseColor(bg))), contentAlignment = Alignment.Center) {
            Text(when (symbol) { "code" -> "</>"; "zap", "cpu" -> "⚡"; else -> "🔨" }, fontSize = 36.sp, color = Color(android.graphics.Color.parseColor(accent)))
        }
    }
}
