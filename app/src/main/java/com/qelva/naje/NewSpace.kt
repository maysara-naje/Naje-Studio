package com.qelva.naje

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow

/** Web «بدء مساحة إبداعية جديدة» (t412u): the new-chat button never starts a chat directly; it opens this type picker. */
object NewSpace { var open by mutableStateOf(false) }

private data class SpaceType(val id: String, val title: String, val sub: String, val icon: ImageVector, val tint: Color, val soft: Color, val softDark: Color, val mark: Boolean = false)

private val SPACE_TYPES get() = listOf(
    SpaceType("text", L("دردشة نصية", "Text chat"), L("اكتب، اسأل، أو حلّل مستند", "Write, ask, or analyse a document"), Icons.Outlined.ChatBubbleOutline, Color(0xFFD97706), Color(0xFFFFF7ED), Color(0xFF2A1F12)),
    SpaceType("build", L("ناجي بيلد", "Naje Build"), L("ابني موقع أو تطبيق كامل وانشره على qelva.site", "Build a full site or app and publish to qelva.site"), LuHammer, Color(0xFF111111), Color(0xFFF4F4F5), Color(0xFF222222), mark = true),
    SpaceType("agent", L("وكيل ناجي", "Naje Agent"), L("مهام مستقلة متعددة الخطوات بأدوات حقيقية ومصادر", "Autonomous multi-step missions with real tools and sources"), LuBotIcon, Color(0xFF4F46E5), Color(0xFFEEF2FF), Color(0xFF17182A)),
    SpaceType("developer", L("ناجي المطوّر", "Naje Developer"), L("افحص وعدّل كود مشروعك وشغّله في الساندبوكس", "Inspect and edit your project code and run in sandbox"), LuCode2, Color(0xFF059669), Color(0xFFECFDF5), Color(0xFF10241C)),
    SpaceType("uidesign", L("تصميم الواجهات", "UI Design"), L("صمّم واجهة موقع أو تطبيق تفاعلي بمعاينة حية", "Design a site or app interface with live preview"), LuLayoutPanel, Color(0xFF0284C7), Color(0xFFF0F9FF), Color(0xFF10202A)),
    SpaceType("image", L("دردشة إنشاء صور", "Image chat"), L("صمّم صورة أو شعار بدقة عالية", "Design an image or logo in high quality"), Icons.Outlined.Image, Color(0xFFE11D48), Color(0xFFFFF1F2), Color(0xFF2A1418)),
    SpaceType("video", L("دردشة إنشاء فيديوهات", "Video chat"), L("حوّل فكرتك لفيديو سينمائي", "Turn your idea into a cinematic video"), Icons.Outlined.Movie, Color(0xFFDC2626), Color(0xFFFEF2F2), Color(0xFF2A1414)),
    SpaceType("voice", L("استوديو الصوتيات", "Voice studio"), L("تسجيلات صوتية احترافية بصوت واحد أو حوار", "Pro voice-overs, one voice or a dialogue"), Icons.Outlined.GraphicEq, Color(0xFF9333EA), Color(0xFFFAF5FF), Color(0xFF1F142A)),
    SpaceType("pro", L("ناجي برو", "Naje Pro"), L("مساعد فائق للتفكير والبحث والصور والفيديو", "Super assistant for thinking, search, images and video"), Icons.Outlined.AutoAwesome, Color(0xFFD97706), Color(0xFFFFFBEB), Color(0xFF2A2112)),
    SpaceType("skills", L("صانع المهارات", "Skill creator"), L("علّم ناجي طريقة شغلك، وجرّبها قبل ما تعتمدها", "Teach Naje how you work, and test it first"), Icons.Outlined.AutoAwesome, Color(0xFF4F46E5), Color(0xFFEEF2FF), Color(0xFF17182A)),
    SpaceType("document", L("تحليل المستندات", "Documents"), L("ارفع ملف واسأل عنه، أو لخّصه", "Upload a file, ask about it or summarise it"), Icons.Outlined.Description, Color(0xFF52525B), Color(0xFFF4F4F5), Color(0xFF222222)),
)

private fun L(ar: String, en: String) = if (Lang.en) en else ar

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun NewSpaceSheet(onPick: (String) -> Unit, dismiss: () -> Unit) {
    ModalBottomSheet(dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = W.canvas, dragHandle = { NajeGrabber() }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(L("بدء مساحة إبداعية جديدة", "Start a new creative space"), color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(L("اختار نوع الشغل اللي بدك تبلّش فيه.", "Pick what you want to make."), color = W.muted, fontSize = 12.sp)
                }
                WIconBtn(LuX, L("إغلاق", "Close"), size = 32.dp, glyph = 18.dp, tint = W.zinc700) { dismiss() }
            }
            Spacer(Modifier.height(16.dp))
            SPACE_TYPES.forEach { t ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, W.line.copy(alpha = .7f), RoundedCornerShape(16.dp))
                    .clickable { onPick(t.id) }.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (IsDark) t.softDark else t.soft), contentAlignment = Alignment.Center) {
                        if (NajeAgentAvatars.of(t.id) != null) NajeAgentMark(t.id, 26.dp)
                        else if (t.mark) BuildMark(24.dp)
                        else Icon(t.icon, null, Modifier.size(20.dp), tint = t.tint) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(t.sub, color = W.muted, fontSize = 12.sp, maxLines = 2, lineHeight = 17.sp)
                    }
                    Icon(if (Lang.en) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft, null, Modifier.size(18.dp), tint = W.muted)
                }
            }
        }
    }
}

/** Web section header (t412u): blurred-glass bar, small floating segmented icon tabs centred, new-chat + ⋮ at the far edge. */
data class SectionTab(val id: String, val icon: ImageVector, val label: String)

@Composable fun SectionHeader(tabs: List<SectionTab>, cur: String, onTab: (String) -> Unit, lead: @Composable RowScope.() -> Unit, trail: @Composable RowScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().height(56.dp).background(if (IsDark) Color.Black else W.canvas.copy(alpha = .86f))) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) { lead(); Spacer(Modifier.weight(1f)); trail() }
        SegmentedTabs(tabs, cur, onTab, Modifier.align(Alignment.Center))
    }
}

/** Web segmented control (t448u): a white pill that slides between icon tabs on a spring, the picked icon scales up and darkens. Order follows the web, left to right. */
@Composable fun SegmentedTabs(tabs: List<SectionTab>, cur: String, onTab: (String) -> Unit, modifier: Modifier = Modifier, tabW: androidx.compose.ui.unit.Dp = 40.dp, showLabel: Boolean = false) {
    val view = rememberView()
    val idx = tabs.indexOfFirst { it.id == cur }.coerceAtLeast(0)
    val still = LocalStill.current
    val x by androidx.compose.animation.core.animateDpAsState(tabW * idx,
        if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = .78f, stiffness = 520f), label = "segPill")
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier.clip(CircleShape).background(Field).padding(3.dp)) {
            Box(Modifier.offset(x = x).size(width = tabW, height = 30.dp).clip(CircleShape).background(Tile).border(1.dp, Line, CircleShape))
            Row(verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { t -> val on = t.id == cur
                    val tint by androidx.compose.animation.animateColorAsState(if (on) W.ink else W.muted, androidx.compose.animation.core.tween(180), label = "segTint")
                    val sc by androidx.compose.animation.core.animateFloatAsState(if (on) 1.08f else 1f,
                        if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = .5f, stiffness = 600f), label = "segScale")
                    Box(Modifier.size(width = tabW, height = 30.dp).clip(CircleShape)
                        .semantics { selected = on; role = androidx.compose.ui.semantics.Role.Tab; contentDescription = t.label }
                        .clickable { if (!on) { Haptic.segment(view); onTab(t.id) } }, contentAlignment = Alignment.Center) {
                        Icon(t.icon, null, Modifier.size(17.dp).graphicsLayer { scaleX = sc; scaleY = sc }, tint = tint) }
                }
            }
        }
    }
}

/** Naje Build view state shared by the header tabs and the chat surface. */
object BuildView { var tab by mutableStateOf("chat"); var reset by mutableStateOf(0); var url by mutableStateOf<String?>(null); var title by mutableStateOf<String?>(null)
    /** Per-tab state survives tab switches: the chat stays composed underneath, the preview WebView is kept, the Code tab keeps its open file. */
    var workspace by mutableStateOf<String?>(null)
    private var filesFor = -1; private var filesSt: DevFilesState? = null
    fun files(preview: Boolean): DevFilesState { if (filesFor != reset || filesSt == null) { filesSt = DevFilesState(preview); filesFor = reset }; return filesSt!! }
    var web: android.webkit.WebView? = null; var webFor = -1
    var webViewportW = 0; var webFrameWPx = 0
}

@Composable fun BuildPreviewPane(
    preview: Boolean,
    modifier: Modifier,
    urlOverride: String? = null,
    viewportWidthPx: Int = 0,
    frameWidthPx: Int = 0,
) {
    val url = urlOverride?.takeIf { it.startsWith("http") } ?: BuildView.url ?: if (preview) "https://naje.qelva.site" else null
    val curViewportW by rememberUpdatedState(viewportWidthPx)
    val curFrameWPx by rememberUpdatedState(frameWidthPx)
    Box(modifier.clipToBounds().background(W.canvas)) {
        if (url == null || (preview && PreviewFlags.sub == "nopreview")) Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Visibility, null, Modifier.size(28.dp), tint = W.muted); Spacer(Modifier.height(10.dp))
            Text(L("لسّا ما في شي نعاينه", "Nothing to preview yet"), color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(L("احكي لناجي شو بدك يبني، وأول ما يجهز بيطلع هون.", "Tell Naje what to build; it shows up here when ready."), color = W.muted, fontSize = 13.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        } else androidx.compose.ui.viewinterop.AndroidView({ c ->
            // Reuse the same WebView across tab switches so scroll and page state stay where the user left them.
            // Application context so the retained view does not pin the Activity. The tag is the URL we asked for:
            // comparing WebView.url reloads forever when the site redirects.
            BuildView.webViewportW = curViewportW
            BuildView.webFrameWPx = curFrameWPx
            (BuildView.web?.takeIf { BuildView.webFor == BuildView.reset }?.also { (it.parent as? android.view.ViewGroup)?.removeView(it) }
                ?: android.webkit.WebView(c.applicationContext).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.safeBrowsingEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    webViewClient = object : android.webkit.WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: android.webkit.WebView, r: android.webkit.WebResourceRequest): Boolean {
                            val scheme = r.url.scheme
                            if (scheme == "https" || scheme == "http") return false
                            return true
                        }
                        override fun onPageFinished(v: android.webkit.WebView, finishedUrl: String?) {
                            super.onPageFinished(v, finishedUrl)
                            if (BuildView.webViewportW > 0) {
                                applyWebViewViewport(v, BuildView.webViewportW, BuildView.webFrameWPx)
                            }
                        }
                        override fun onReceivedHttpError(v: android.webkit.WebView, r: android.webkit.WebResourceRequest, e: android.webkit.WebResourceResponse) { android.util.Log.w("NajePreview", "HTTP ${e.statusCode} ${r.url.toString().takeLast(80)}") }
                        override fun onRenderProcessGone(view: android.webkit.WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                            if (BuildView.web === view) { BuildView.web = null; BuildView.webFor = -1 }
                            (view.parent as? android.view.ViewGroup)?.removeView(view)
                            view.destroy()
                            return true
                        }
                    }
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onConsoleMessage(m: android.webkit.ConsoleMessage): Boolean { android.util.Log.w("NajePreview", "${m.messageLevel()} ${m.message()} @${m.sourceId()?.takeLast(60)}:${m.lineNumber()}"); return true } }
                    if (BuildView.webViewportW > 0) applyWebViewViewport(this, BuildView.webViewportW, BuildView.webFrameWPx)
                    tag = url
                    loadUrl(url)
                }.also { BuildView.web?.destroy(); BuildView.web = it; BuildView.webFor = BuildView.reset }) },
            Modifier.fillMaxSize().clipToBounds(), update = { wv ->
                val viewportChanged = BuildView.webViewportW != viewportWidthPx || BuildView.webFrameWPx != frameWidthPx
                BuildView.webViewportW = viewportWidthPx
                BuildView.webFrameWPx = frameWidthPx
                if (wv.tag != url) {
                    if (viewportWidthPx > 0) applyWebViewViewport(wv, viewportWidthPx, frameWidthPx)
                    wv.tag = url
                    wv.loadUrl(url)
                } else if (viewportChanged && viewportWidthPx > 0) {
                    applyWebViewViewport(wv, viewportWidthPx, frameWidthPx)
                    wv.reload()
                }
            })
    }
}

val BUILD_TABS get() = listOf(SectionTab("code", Icons.Outlined.Code, L("الكود", "Code")), SectionTab("preview", Icons.Outlined.Visibility, L("المعاينة", "Preview")),
    SectionTab("chat", Icons.Outlined.ChatBubbleOutline, L("الدردشة", "Chat")))

/** Website Naje Build header (naje-qv Chat.tsx, chat.type === 'ui'): a 52dp glass bar with a soft bottom border.
 *  Start (right in Arabic): the back button where the site has its sidebar toggle. Middle: hammer tile + chat title, only once the chat has one.
 *  End (left in Arabic): the icon-only segmented pill — دردشة · رؤية · ملفات المشروع · إعدادات الموقع, chat nearest the middle — then the
 *  «تطبيق جديد» pen at the far edge. Pill: rounded-2xl zinc-100/90, border zinc-200/80, p-0.5, 28dp rounded-xl buttons, 14dp glyphs, the
 *  active one white with a hairline shadow. */
@Composable fun BuildHeader(
    tabs: List<SectionTab>,
    cur: String,
    onTab: (String) -> Unit,
    title: String?,
    onBack: () -> Unit,
    onNew: () -> Unit,
    icon: ImageVector = LuHammer,
    section: String = "build",
    more: @Composable RowScope.() -> Unit,
) {
    val view = rememberView()
    val openDrawer = LocalOpenDrawer.current
    Column(Modifier.fillMaxWidth().background(W.canvas.copy(alpha = .85f))) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = { openDrawer?.invoke() ?: onBack() }).semantics { contentDescription = L("القائمة الجانبية", "Open menu") }, contentAlignment = Alignment.Center) {
                Icon(LuPanelRight, null, Modifier.size(20.dp), tint = W.zinc700) }
            Row(Modifier.weight(1f).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                if (!title.isNullOrBlank()) {
                    if (NajeAgentAvatars.of(section) != null) {
                        NajeAgentMark(section, 26.dp)
                    } else {
                        Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(W.zinc100), contentAlignment = Alignment.Center) {
                            Icon(icon, null, Modifier.size(14.dp), tint = W.ink) }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(title, color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
                }
            }
            BgHeaderIcon(Modifier.padding(end = 6.dp), section = section)
            if (tabs.isNotEmpty()) {
                val pillBg = if (IsDark) Color(0xFF212121) else Color(0xE6F4F4F5)
                val pillEdge = if (IsDark) Color(0xFF3A3A3A) else Color(0xCCE4E4E7)
                Row(Modifier.clip(RoundedCornerShape(16.dp)).background(pillBg).border(1.dp, pillEdge, RoundedCornerShape(16.dp)).padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    tabs.forEach { t -> val on = t.id == cur
                        val bg by androidx.compose.animation.animateColorAsState(if (on) (if (IsDark) Color(0xFF2F2F2F) else Color.White) else Color.Transparent, androidx.compose.animation.core.tween(150), label = "bseg")
                        Box(Modifier.size(28.dp).then(if (on && !IsDark) Modifier.shadow(1.dp, RoundedCornerShape(12.dp)) else Modifier).clip(RoundedCornerShape(12.dp)).background(bg)
                            .semantics { selected = on; role = androidx.compose.ui.semantics.Role.Tab; contentDescription = t.label }
                            .clickable { if (!on || t.id == "settings") { Haptic.segment(view); onTab(t.id) } }, contentAlignment = Alignment.Center) {
                            Icon(t.icon, null, Modifier.size(14.dp), tint = if (on) W.ink else W.muted) }
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onNew).semantics { contentDescription = L("محادثة جديدة", "New chat") }, contentAlignment = Alignment.Center) {
                Icon(LuNewChat, null, Modifier.size(16.dp), tint = W.zinc700) }
            more()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .5f)))
    }
}

/** Website Build pill order (Chat.tsx): chat, preview (رؤية), project files, site settings. */
val BUILD_WEB_TABS get() = listOf(SectionTab("chat", LuMessageSquare, L("دردشة", "Chat")), SectionTab("preview", LuEye, L("رؤية", "Preview")),
    SectionTab("code", LuCode2, L("ملفات المشروع", "Project files")))
val BUILD_SETTINGS_TAB get() = SectionTab("settings", LuSettings, L("إعدادات الموقع", "Site settings"))
/** UI Design pill order (UiChatPanel.tsx): chat, preview (رؤية), HTML code. */
val UI_WEB_TABS get() = listOf(SectionTab("chat", LuMessageSquare, L("دردشة", "Chat")), SectionTab("preview", LuEye, L("رؤية", "Preview")),
    SectionTab("code", LuCode2, L("الكود", "Code")))
/** Naje Developer pill order (NajeDeveloper.tsx): chat, workspace files. */
val DEV_WEB_TABS get() = listOf(SectionTab("chat", LuMessageSquare, L("دردشة", "Chat")),
    SectionTab("code", LuCode2, L("ملفات المشروع", "Project files")))
