package com.qelva.naje

import androidx.compose.ui.graphics.Color

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import androidx.compose.foundation.combinedClickable

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** kind: chat = conversational (agent loop with studio context), gen = /api/creatively/generate, list = Firestore, store */
data class Studio(val id: String, val name: String, val route: String, val desc: String, val icon: ImageVector, val kind: String,
                  val modes: List<String>, val inputLabel: String, val brief: String = "", val starters: List<String> = emptyList(),
                  val genMode: (String) -> String = { "identity" }, val formats: List<Pair<String, String>> = emptyList(), val group: String = "")

val STUDIOS get() = listOf(
    // 1. Naje Build — full-stack Next.js site/app builder with live preview & *.qelva.site publish.
    Studio("build", BUILD_NAME, "/naje-build",
        if (Lang.en) "Build full websites and apps with live preview and publish to *.qelva.site." else "ابنِ مواقع وتطبيقات متكاملة مع معاينة حية ونشر مباشر على qelva.site.",
        LuHammer, "chat",
        listOf(if (Lang.en) "Build" else "بناء", if (Lang.en) "Plan" else "تخطيط"),
        if (Lang.en) "Describe the site or app to build…" else "صف الموقع أو التطبيق اللي بدك تبنيه…",
        "Full-stack web app builder with Next.js project export and qelva.site publishing.",
        if (Lang.en) listOf(
            "Build a shop with cart and checkout",
            "Booking calendar for a clinic",
            "Portfolio site for a designer",
            "Restaurant website with menu and reservations",
        ) else listOf(
            "ابنِ متجراً إلكترونياً مع سلة ودفع",
            "موقع حجوزات لعيادة مع تقويم",
            "موقع معرض أعمال لمصمم",
            "موقع مطعم مع قائمة طعام وحجز طاولات",
        ), group = tr(R.string.s_5c7d4545)),
    // 2. Naje Agent — autonomous multi-step agent & missions (Chat / Results / Sources).
    Studio("agent", if (Lang.en) "Naje Agent" else "وكيل ناجي", "/naje-agent-core",
        if (Lang.en) "Autonomous multi-step missions for brand identity, ads, research and projects." else "وكيل مهام مستقل متعدد الخطوات للهوية والإعلانات والبحث والمشاريع المتكاملة.",
        LuBotIcon, "chat",
        listOf(tr(R.string.s_8fc75cd7), tr(R.string.s_b9dae952), tr(R.string.s_7651effd)),
        tr(R.string.s_2e4ff434),
        "Autonomous multi-step mission agent with tools, sources and persistent memory.",
        if (Lang.en) listOf(
            "Launch a full brand identity and social campaign for a coffee roastery",
            "Research top competitors and prepare an executive report",
            "Create a promotional launch campaign with visuals and copy",
            "Plan and build a multi-step product launch kit",
        ) else listOf(
            "أنشئ هوية بصرية وحملة إطلاق كاملة لمحمصة قهوة مختصة",
            "ابحث في السوق والمنافسين وجهّز لي تقريراً تنفيذياً",
            "جهّز حملة إعلانية متكاملة بالصور والنصوص لمنتج جديد",
            "خطّط ونفّذ حزمة إطلاق مشروع كامل خطوة بخطوة",
        ), group = tr(R.string.s_5c7d4545)),
    // 3. Naje Developer — code/dev workspace, ZIP unpack, snapshots, rollback & sandbox.
    Studio("developer", if (Lang.en) "Naje Developer" else "ناجي المطوّر", "/naje-developer",
        if (Lang.en) "Inspect, edit, audit and run your project codebase in an isolated sandbox." else "افحص، عدّل، راجع وشغّل كود مشروعك في بيئة ساندبوكس معزولة.",
        LuCode2, "chat",
        listOf(tr(R.string.s_b9dae952), tr(R.string.s_f73ee1fe), tr(R.string.s_7651effd)),
        tr(R.string.s_303b7b1f),
        "Senior software engineer. Inspect uploaded ZIP workspaces, patch files, audit security and run in sandbox.",
        if (Lang.en) listOf(
            "Audit the uploaded project for bugs, security and performance",
            "Write a structured fix prompt in NAJE_FIX_PROMPT.md",
            "Explain the project file tree and architecture",
            "Modify or upgrade a feature in my project",
        ) else listOf(
            "افحصلي المشروع الحالي فحصاً شاملاً للأخطاء والأمان والأداء",
            "اكتب برومبت إصلاح وتطوير منظم داخل ملف NAJE_FIX_PROMPT.md",
            "استعرض شجرة ملفات المشروع واشرح المعمارية",
            "عدّل أو طوّر ميزة داخل مشروعي الحالي",
        ), group = tr(R.string.s_5c7d4545)),
    // 4. UI Design — interactive UI designer (pure HTML/CSS/JS live preview & code).
    Studio("uidesign", if (Lang.en) "UI Design" else "تصميم الواجهات", "/ui-design",
        if (Lang.en) "Design interactive web and app interfaces with live device preview and clean code." else "صمّم واجهات مواقع وتطبيقات تفاعلية مع معاينة حية على الجوال واللابتوب وكود نظيف.",
        LuLayoutPanel, "chat",
        listOf(if (Lang.en) "Design" else "تصميم", if (Lang.en) "Plan" else "تخطيط"),
        if (Lang.en) "Describe the interface you want to design…" else "صف الواجهة اللي بدك تصمّمها…",
        "Interactive UI/UX designer producing clean responsive RTL/LTR HTML interfaces with live preview.",
        if (Lang.en) listOf(
            "Modern Arabic fintech dashboard UI with dark mode",
            "Luxury perfume landing page interface",
            "Mobile food delivery app UI screens",
            "Minimal SaaS pricing and hero section",
        ) else listOf(
            "تصميم لوحة تحكم مالية عصرية بالوضع الليلي",
            "واجهة صفحة هبوط فاخرة لمتجر عطور",
            "تصميم واجهة تطبيق توصيل طعام للجوال",
            "قسم رئيسي وبطاقات أسعار لتطبيق SaaS",
        ), group = tr(R.string.s_5c7d4545)),
    Studio("pro", if (Lang.en) "Naje Pro" else "ناجي برو", "/creative-ai-pro",
        if (Lang.en) "Super creative assistant for deep thinking, search, images and video in one room." else "المساعد الإبداعي الفائق للتفكير والبحث والصور والفيديو في مكان واحد.",
        Icons.Outlined.AutoAwesome, "pro", emptyList(),
        if (Lang.en) "Ask Naje Pro…" else "اكتب لناجي برو…",
        group = tr(R.string.s_b603d13f)),
    Studio("source", tr(R.string.s_add587f2), "/naje-source", tr(R.string.s_e26773fb), Icons.Outlined.MenuBook, "chat",
        listOf(tr(R.string.s_ab79fc14), tr(R.string.s_63ae9a15), tr(R.string.s_5b3a338f)), tr(R.string.s_89754563), "Research assistant. Cite sources, separate facts from assumptions.",
        listOf(tr(R.string.s_483e21a3), tr(R.string.s_d558a91a)), group = tr(R.string.s_5c7d4545)),
    Studio("learn", if (Lang.en) "Learn with NAJE" else "تعلّم مع ناجي", "/naje-learn",
        if (Lang.en) "Source notebooks, cited answers, quizzes." else "دفاتر مصادر، أسئلة باقتباسات، واختبارات.",
        Icons.Outlined.MenuBook, "learn", emptyList(), if (Lang.en) "Ask your notebook…" else "اسأل دفترك…",
        starters = if (Lang.en) listOf("Summarise my sources", "Make flashcards", "Quiz me") else listOf("لخّص مصادري", "اعمل بطاقات حفظ", "اختبرني"),
        group = tr(R.string.s_a4cfb40b)),
    Studio("cv", tr(R.string.s_2553d21d), "/naje-cv", tr(R.string.s_2866c84a), Icons.Outlined.Badge, "chat",
        CV_PERSONAS.map { it.label }, tr(R.string.s_93856b96), "CV writer. Ask only for missing essentials, then produce an ATS-friendly CV and offer PDF export.",
        listOf(tr(R.string.s_1f6d4893), tr(R.string.s_b603fa77)), group = tr(R.string.s_a4cfb40b)),
    Studio("prompt", tr(R.string.s_0129ec0b), "/naje-prompt", tr(R.string.s_bc7c5a91), Icons.Outlined.EditNote, "chat",
        listOf(tr(R.string.s_22d88250), tr(R.string.s_ea433dcf), tr(R.string.s_be035f0f), tr(R.string.s_f58f599d)), tr(R.string.s_673bc103), "Prompt engineer. Return an improved prompt plus one-line rationale; adapt to target modality.",
        listOf(tr(R.string.s_48509245), tr(R.string.s_a6368bc4)), group = tr(R.string.s_a4cfb40b)),
    Studio("voice", tr(R.string.s_219c301d), tr(R.string.s_a6810174), tr(R.string.s_7522adad), Icons.Outlined.RecordVoiceOver, "chat",
        listOf(tr(R.string.s_0f581dc4), tr(R.string.s_737aa056), tr(R.string.s_b44aa3e3)), tr(R.string.s_29d5ea92), "Voice-over scriptwriter. Write timed scripts with tone notes; offer to generate audio when available.",
        listOf(tr(R.string.s_5e8c6afb), tr(R.string.s_63307ce5)), group = tr(R.string.s_a4cfb40b)),
    Studio("imagine", if (Lang.en) "Naje Imagine" else "ناجي تخيّل", "/creative-ai", tr(R.string.s_6a0ad2f2), Icons.Outlined.Image, "gen",
        listOf(tr(R.string.s_22d88250)), tr(R.string.s_e79097c7), formats = listOf(tr(R.string.s_1afda052) to "1:1", tr(R.string.s_c154c9cf) to "16:9", tr(R.string.s_76edef5b) to "9:16"), genMode = { "identity" }, group = tr(R.string.s_b603d13f)),
    Studio("creative", tr(R.string.s_bc197513), "/creative-studio", tr(R.string.s_1d339e65), Icons.Outlined.Palette, "gen",
        listOf(tr(R.string.s_7c1243f9), tr(R.string.s_17d305df), tr(R.string.s_0aeb9a08), tr(R.string.s_3de8c8c2)), tr(R.string.s_de7824c3), formats = listOf(tr(R.string.s_1afda052) to "1:1", tr(R.string.s_76edef5b) to "9:16", tr(R.string.s_c154c9cf) to "16:9"), group = tr(R.string.s_b603d13f)),
    Studio("ident", tr(R.string.s_e8d5c5ec), "/naje-ident", tr(R.string.s_942626a3), Icons.Outlined.Animation, "gen",
        listOf(tr(R.string.s_02a21ca6), tr(R.string.s_19b8ea4c), tr(R.string.s_86c74bcc), tr(R.string.s_f07110a0), tr(R.string.s_4ad3326b), tr(R.string.s_2e495f2e), tr(R.string.s_08ae33b7)), tr(R.string.s_0db45cbe), formats = listOf(tr(R.string.s_7ccd1bec) to "16:9", tr(R.string.s_4d91be93) to "9:16", tr(R.string.s_c1504c34) to "1:1", tr(R.string.s_dcc98494) to "9:16", tr(R.string.s_544a389b) to "9:16", tr(R.string.s_b44aa3e3) to "16:9", tr(R.string.s_73277db2) to "16:9"), genMode = { when (it) { tr(R.string.s_02a21ca6) -> "logo"; tr(R.string.s_86c74bcc) -> "brand_kit"; else -> "identity" } }, group = tr(R.string.s_b603d13f)),
    Studio("brand", if (Lang.en) "Naje Brand" else "ناجي براند", "/naje-brand",
        if (Lang.en) "Logos, ads and identities with a pro designer's eye, reviewed before delivery." else "شعارات وإعلانات وهويات بعين مصمم محترف، ومراجعة قبل التسليم.",
        Icons.Outlined.AutoAwesome, "brand", listOf(if (Lang.en) "Logo" else "شعار", if (Lang.en) "Ad" else "إعلان", if (Lang.en) "Full identity" else "هوية كاملة"),
        if (Lang.en) "Write so I can design" else "اكتب عشان أصمم", group = tr(R.string.s_b603d13f)),
    Studio("ad", if (Lang.en) "Naje Ad" else "ناجي إعلان", "/naje-ad", tr(R.string.s_e76e6470), Icons.Outlined.Movie, "gen",
        listOf(tr(R.string.s_f58f599d), tr(R.string.s_c8deabf2)), tr(R.string.s_26ae169c), formats = listOf("10", "20", "30", "40").map { durLabel(it) to it }, genMode = { "video_ad" }, group = tr(R.string.s_b603d13f)),
    Studio("projects", tr(R.string.s_3743d196), "/projects", tr(R.string.s_611a52bf), Icons.Outlined.Work, "list", emptyList(), "", group = tr(R.string.s_57e008a3)),
    Studio("favorites", tr(R.string.s_5018392b), "/favorites", tr(R.string.s_9d37eeeb), Icons.Outlined.StarOutline, "list", emptyList(), "", group = tr(R.string.s_57e008a3)),
    Studio("store", tr(R.string.s_e18fb66b), "/store", tr(R.string.s_6861069b), Icons.Outlined.Storefront, "store", emptyList(), "", group = tr(R.string.s_57e008a3)),
)

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun StudiosHub(open: (Studio) -> Unit) {
    val ctx = LocalContext.current; val view = androidx.compose.ui.platform.LocalView.current
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = Prefs.studioListScroll(ctx).coerceAtLeast(0))
    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress) Prefs.setStudioListScroll(ctx, listState.firstVisibleItemIndex)
    }
    val recentId = Prefs.recentStudio(ctx)
    val all = STUDIOS.filter { it.id != "ident" || UserFlags.motion }
    // Cached local catalogue always available; quiet offline line when the network is gone (#172).
    val online = rememberNetworkOnline()
    Column(Modifier.fillMaxSize()) {
    if (!online) Text(if (Lang.en) "Offline · showing saved studios" else "بدون نت · الاستوديوهات المحفوظة",
        Modifier.fillMaxWidth().background(Field).padding(horizontal = 16.dp, vertical = 8.dp), color = Muted, fontSize = 12.sp)
    LazyColumn(state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), modifier = Modifier.weight(1f)) {
    recentId?.let { rid -> all.firstOrNull { it.id == rid } }?.let { recent ->
        item(key = "recent_h") { Text(if (Lang.en) "Recently used" else "استخدمته مؤخراً", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = .3.sp, modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 8.dp)) }
        item(key = "recent_r") {
            Row(Modifier.fillMaxWidth().tile(18.dp).clickable { Prefs.setRecentStudio(ctx, recent.id); open(recent) }.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(recent.name, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(recent.desc, color = Muted, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1)
                }
            }
        }
    }
    all.groupBy { it.group }.forEach { (g, list) ->
        item(key = "g_$g") { Text(g, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = .3.sp, modifier = Modifier.padding(start = 8.dp, top = 22.dp, bottom = 8.dp)) }
        item(key = "c_$g") { AppearIn(g) { Column(Modifier.fillMaxWidth().tile(18.dp)) {
            list.forEachIndexed { i, s ->
                if (i > 0) NajeDivider(startInset = 16.dp)
                val pts = when (s.id) { "ad" -> if (Lang.en) "12+" else "١٢+"; "brand" -> if (Lang.en) "5+" else "٥+"; "build", "agent", "developer", "learn" -> if (Lang.en) "2+" else "٢+"; "creative", "pro" -> if (Lang.en) "3+" else "٣+"; else -> if (Lang.en) "1+" else "١+" }
                Row(Modifier.fillMaxWidth().combinedClickable(
                    onClick = { Prefs.setRecentStudio(ctx, s.id); open(s) },
                    onLongClick = {
                        Prefs.addDrawerStudio(ctx, s.id); Haptic.confirm(view)
                        android.widget.Toast.makeText(ctx, if (Lang.en) "Added to drawer" else "انضاف للدرج", android.widget.Toast.LENGTH_SHORT).show()
                    }
                ).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (NajeAgentAvatars.of(s.id) != null) { NajeAgentMark(s.id, 32.dp); Spacer(Modifier.width(12.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(s.name, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(s.desc, color = Muted, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
                    }
                    if (UserTier.known && studioLocked(s.id)) Icon(Icons.Outlined.Lock, null, Modifier.padding(start = 10.dp).size(16.dp), tint = Muted)
                    else Text(pts, Modifier.padding(start = 12.dp), color = Muted, fontSize = 12.sp)
                } } } } }
    }
    }
    }
}

@Composable
fun StudioScreen(s0: Studio, preview: Boolean, chatId: String? = null, back: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val s = s0
    val isBuild = s.id == "build"
    val isAgent = s.id == "agent"
    val isDeveloper = s.id == "developer"
    val isUiDesign = s.id == "uidesign"
    val hasOverlayTabs = isBuild || isUiDesign || isDeveloper
    LaunchedEffect(s.id, chatId) {
        BuildView.tab = if (preview && (isBuild || isUiDesign) && PreviewFlags.sub == "tab-preview") "preview" else "chat"
    }
    if (isBuild && !preview && !Caps.build) {
        StateMsg(Icons.Outlined.CloudOff, if (Lang.en) "Naje Build is waking up" else "ناجي بيلد بيصحى", if (Lang.en) "The build surface is not live on the server yet. Try again in a minute." else "سطح البناء مش مباشر على السيرفر بعد. جرّب بعد دقيقة.")
        return@Column
    }
    when (s.id) {
        "build" -> BuildHeader(
            BUILD_WEB_TABS + BUILD_SETTINGS_TAB,
            BuildView.tab,
            { BuildView.tab = it },
            BuildView.title ?: s.name,
            onBack = back,
            onNew = { NewSpace.open = true },
            icon = LuHammer,
            section = "build",
        ) { BuildMenu(preview) }
        "uidesign" -> BuildHeader(
            UI_WEB_TABS,
            BuildView.tab,
            { BuildView.tab = it },
            BuildView.title ?: s.name,
            onBack = back,
            onNew = { NewSpace.open = true },
            icon = LuLayoutPanel,
            section = "uidesign",
        ) {}
        "developer" -> BuildHeader(
            DEV_WEB_TABS,
            BuildView.tab,
            { BuildView.tab = it },
            BuildView.title ?: s.name,
            onBack = back,
            onNew = { NewSpace.open = true },
            icon = LuCode2,
            section = "developer",
        ) { DeveloperMenu() }
        "agent" -> BuildHeader(
            emptyList(),
            "chat",
            {},
            s.name,
            onBack = back,
            onNew = { NewSpace.open = true },
            icon = LuBotIcon,
            section = "agent",
        ) { AgentMenu() }
        "cv", "ad", "creative", "brand", "pro" -> Unit
        else -> WebStudioBar(s, back)
    }
    LaunchedEffect(Unit) { if (!preview) UserTier.load() else if (PreviewFlags.sub == "gate") UserTier.rank = 2 }
    val need = STUDIO_MIN_TIER[s.id] ?: 0
    // Soft paywall: the studio/chat opens even if it isn't in the plan.
    // Generate/Send (and the screenshot preview flag) show the upgrade screen.
    if (preview && PreviewFlags.sub == "gate") { StudioGate(s.name, need); return@Column }
    if (s.id == "pro") { CreativeAiProChat(preview, onClose = back, onSwitchToStandard = { OpenStudio.id = "creative" }); return@Column }
    if (s.id == "creative") { CreativelyStudio(preview, back); return@Column }
    if (s.id == "projects") { ProjectsScreen(preview); return@Column }
    if (s.id == "ident") { IdentStudio(preview); return@Column }
    if (s.id == "brand") { BrandStudio(preview, back); return@Column }
    if (s.id == "learn") {
        LearnStudio(preview); return@Column
    }
    if (s.id == "cv") { CvStudio(preview, PreviewFlags.cvTab, PreviewFlags.sub == "hero"); return@Column }
    when (s.kind) {
        "chat" -> if (s.id == "prompt") PromptStudio(preview) else key(s.id, BuildView.reset, chatId) { Box(Modifier.fillMaxSize()) { ChatScreen(preview, sample = if (chatId != null) emptyList() else if (preview && PreviewFlags.sub != "empty" && PreviewFlags.sub != "empty-plus") studioSample(s) else emptyList(), studio = s, chatIdIn = chatId, sampleAttach = if (chatId != null) emptyList() else if (preview && isDeveloper) listOf("naje-web.zip") else if (preview && s.id == "source") listOf(tr(R.string.s_94f40f6e)) else emptyList())
            if (hasOverlayTabs) {
                androidx.activity.compose.BackHandler(BuildView.tab != "chat") { BuildView.tab = "chat" }
                if (isBuild || isUiDesign) {
                    androidx.compose.animation.AnimatedVisibility(BuildView.tab == "preview", Modifier.matchParentSize(),
                        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))) {
                        NajeUiPreviewPane(preview, Modifier.fillMaxSize().background(W.canvas),
                            activityText = buildLiveActivity(), isStreaming = ChatBusy.generating) }
                }
                androidx.compose.animation.AnimatedVisibility(BuildView.tab == "code", Modifier.matchParentSize(),
                    enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))) {
                    val html = BuildPub.html
                    Box(Modifier.fillMaxSize().background(Color(0xFF0D1117))) {
                        if (isDeveloper) {
                            DevFilesPane(BuildView.workspace, preview, BuildView.files(preview), Modifier.fillMaxSize())
                        } else {
                            val shell = if (isBuild) ProjectShell.of(html) else null
                            if (shell != null) NajeProjectFilesPane(shell, ChatBusy.generating, Modifier.fillMaxSize(), onDeploy = { BuildView.tab = "settings" })
                            else NajeCodePaneUi(html.orEmpty(), ChatBusy.generating, Modifier.fillMaxSize(), onDeploy = if (isBuild) ({ BuildView.tab = "settings" }) else null)
                        }
                    }
                }
                if (isBuild) {
                    androidx.compose.animation.AnimatedVisibility(BuildView.tab == "settings", Modifier.matchParentSize(),
                        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))) {
                        NajeBuildSettingsUi(Modifier.fillMaxSize(), preview = preview, onPreview = { BuildView.tab = "preview" }, onCode = { BuildView.tab = "code" }, onBack = { BuildView.tab = "chat" })
                    }
                }
            } } }
        "gen" -> GenStudio(s, preview, back)
        "list" -> ListStudio(s, preview)
        else -> StoreStudio(preview)
    }
}

fun studioSample(s: Studio): List<Msg> = when (s.id) {
    "build" -> listOf(Msg("user", s.starters[0]), Msg("assistant", if (Lang.en) "Built your Next.js app — open Preview or Settings to publish on qelva.site." else "بنيتلك تطبيق Next.js — افتح المعاينة أو الإعدادات للنشر على qelva.site."))
    "agent" -> listOf(Msg("user", s.starters[0]), Msg("assistant", tr(R.string.s_767a73f5), "proposal",
        proposal = (if (Lang.en) JSONObject("""{"missionTitle":"Landing page for a perfume store (sample)","totalEstimatedPoints":14,"steps":[{"title":"Write the copy","description":"Headline, benefits, call to action"},{"title":"Generate product images","description":"3 images on a calm background"},{"title":"Build the page","description":"Responsive HTML with RTL"}]}""") else JSONObject("""{"missionTitle":"صفحة هبوط لمتجر عطور (عيّنة)","totalEstimatedPoints":14,"steps":[{"title":"كتابة النصوص","description":"عنوان، مزايا، دعوة للشراء"},{"title":"توليد صور المنتج","description":"3 صور بخلفية هادئة"},{"title":"بناء الصفحة","description":"HTML متجاوب مع RTL"}]}"""))))
    "developer" -> listOf(Msg("user", s.starters[0]), Msg("assistant", (if (Lang.en) "Sure: this script reads a CSV and charts each month's sales:" else "أكيد: هذا سكربت بيقرا CSV وبيرسم مبيعات كل شهر:") + "\n\n```python\nimport pandas as pd\nimport matplotlib.pyplot as plt\ndf = pd.read_csv('sales.csv')\ndf.groupby('month')['total'].sum().plot(kind='bar')\nplt.savefig('chart.png')\n```"))
    "uidesign" -> listOf(Msg("user", s.starters[0]), Msg("assistant", if (Lang.en) "Here is the interface design.\n```html\n<html><body style=\"font-family:sans-serif;padding:24px;background:#fafafa\"><h1>Dashboard</h1></body></html>\n```" else "هاي تصميم الواجهة.\n```html\n<html dir=rtl><body style=\"font-family:sans-serif;padding:24px;background:#fafafa\"><h1>لوحة التحكم</h1></body></html>\n```"))
    "source" -> listOf(Msg("user", s.starters[1]), Msg("assistant", tr(R.string.s_1a9ba119), "clarify", quick = listOf(tr(R.string.s_d61abd3b), tr(R.string.s_14a1f161))))
    "cv" -> listOf(Msg("user", s.starters[0]), Msg("assistant", tr(R.string.s_67169c9b), "clarify", quick = listOf("Frontend Developer", "Full-stack")))
    "prompt" -> listOf(Msg("user", s.starters[0]), Msg("assistant", "Product photo of a matte kraft coffee pouch on a seamless warm-grey backdrop, soft window light from the left, 50mm, shallow depth of field, minimal props.\n\nليش: حددت الإضاءة والعدسة والخلفية عشان النتيجة تطلع ثابتة. (عيّنة)"))
    else -> listOf(Msg("user", s.starters.firstOrNull() ?: s.name), Msg("assistant", tr(R.string.s_0d15d5d9)))
}

/** Studio face: back on the visual right, studio/gallery in the middle, title on the visual left. */
@Composable fun FaceBar(title: String, icon: ImageVector, tab: String, onTab: (String) -> Unit, onBack: () -> Unit) {
    val openDrawer = LocalOpenDrawer.current
    Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { openDrawer?.invoke() ?: onBack() }) { Icon(LuPanelRight, if (Lang.en) "Open menu" else "القائمة الجانبية", Modifier.size(20.dp), tint = W.zinc700) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            SegmentedTabs(listOf(
                SectionTab("studio", icon, if (Lang.en) "Studio" else "استوديو"),
                SectionTab("gallery", Icons.Outlined.PhotoLibrary, if (Lang.en) "Gallery" else "المعرض"),
            ), tab, onTab, tabW = 44.dp)
        }
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(if (IsDark) Color(0xFF27272A) else Color(0xFFF4F4F5)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(15.dp), tint = W.ink) }
        Spacer(Modifier.width(6.dp))
        Text(title, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
@Composable private fun WebStudioBar(s: Studio, onBack: () -> Unit) {
    val openDrawer = LocalOpenDrawer.current
    Column(Modifier.fillMaxWidth().background(if (IsDark) androidx.compose.ui.graphics.Color(0xE609090B) else androidx.compose.ui.graphics.Color.White.copy(alpha = .92f))) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { openDrawer?.invoke() ?: onBack() }) { Icon(LuPanelRight, if (Lang.en) "Open menu" else "القائمة الجانبية", Modifier.size(20.dp), tint = W.zinc700) }
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(if (IsDark) androidx.compose.ui.graphics.Color(0xFF27272A) else androidx.compose.ui.graphics.Color(0xFFF4F4F5)).border(1.dp, Line, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                Icon(s.icon, null, Modifier.size(16.dp), tint = W.ink) }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(s.desc, color = W.muted, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .7f)))
    }
}
val TungstenLight = androidx.compose.ui.graphics.Color(0xFFB07A1E)
val TungstenDark = androidx.compose.ui.graphics.Color(0xFFE3A845)
val Tungsten @Composable get() = MaterialTheme.colorScheme.onSurface // web parity: monochrome accent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenStudio(s: Studio, preview: Boolean, onBack: () -> Unit = {}) {
    if (s.id != "ad") { GenStudioBody(s, preview, onBack); return }
    val a = Tungsten
    CompositionLocalProvider(
        androidx.compose.foundation.text.selection.LocalTextSelectionColors provides androidx.compose.foundation.text.selection.TextSelectionColors(a, a.copy(alpha = .3f)),
        androidx.compose.foundation.LocalIndication provides AdNoIndication,
        androidx.compose.material3.LocalRippleConfiguration provides null,
    ) { GenStudioBody(s, preview, onBack) }
}

/** Slate mark: a clapperboard stripe in Tungsten — Naje Ad's corner signature. */
@Composable fun SlateMark() { val c = Tungsten; androidx.compose.foundation.Canvas(Modifier.size(width = 22.dp, height = 14.dp)) {
    val w = size.width; val h = size.height
    drawRect(c, size = androidx.compose.ui.geometry.Size(w, h * .32f))
    for (i in 0..3) drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = .55f), topLeft = androidx.compose.ui.geometry.Offset(i * w / 4f + w / 16f, 0f), size = androidx.compose.ui.geometry.Size(w / 9f, h * .32f))
    drawRect(c, topLeft = androidx.compose.ui.geometry.Offset(0f, h * .42f), size = androidx.compose.ui.geometry.Size(w, h * .58f), style = androidx.compose.ui.graphics.drawscope.Stroke(h * .1f))
} }

@Composable
private fun GenStudioBody(s: Studio, preview: Boolean, onBack: () -> Unit = {}) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(s.modes.first()) }; var fmt by remember { mutableStateOf(s.formats.firstOrNull()) }
    var prompt by remember { mutableStateOf(if (preview) when (s.id) { "ident" -> tr(R.string.s_02312c81); "ad" -> tr(R.string.s_af0eee04); else -> tr(R.string.s_f0b80743) } else "") }
    var name by remember { mutableStateOf(if (preview && s.id == "ident") tr(R.string.s_e62ff0a8) else "") }
    var status by remember { mutableStateOf<String?>(null) }; var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }; var sharing by remember { mutableStateOf(false) }; var result by remember { mutableStateOf<List<String>>(emptyList()) }
    var notes by remember { mutableStateOf<String?>(if (preview) tr(R.string.s_c5f1a8a1) else null) }
    val scope = rememberCoroutineScope()
    val adPro = remember { AdPro() }; val produceRef = remember { mutableStateOf<() -> Unit>({}) }
    val adVid = s.id == "ad" && mode == tr(R.string.s_f58f599d)
    val genScroll = rememberScrollState(); if (preview && PreviewFlags.sub.startsWith("f")) LaunchedEffect(genScroll.maxValue) { PreviewFlags.sub.drop(1).toFloatOrNull()?.let { genScroll.scrollTo((genScroll.maxValue * it).toInt()) } }; if (preview && PreviewFlags.sub == "pro") LaunchedEffect(Unit) { genScroll.scrollTo(900) }; if (preview && PreviewFlags.sub == "beats") LaunchedEffect(genScroll.maxValue) { genScroll.scrollTo(1250) }; if (preview && PreviewFlags.sub == "produce") LaunchedEffect(genScroll.maxValue) { genScroll.scrollTo(genScroll.maxValue) }; if (preview && PreviewFlags.sub == "dna") LaunchedEffect(genScroll.maxValue) { genScroll.scrollTo((genScroll.maxValue - 1500).coerceAtLeast(0)) }
    if (preview && PreviewFlags.sub == "scenes") LaunchedEffect(Unit) { kotlinx.coroutines.delay(300); genScroll.scrollTo((genScroll.maxValue - if (PreviewFlags.sub == "dna") 2300 else 3550).coerceAtLeast(0)) }
    var adFace by remember { mutableStateOf("studio") }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
    if (s.id == "ad") FaceBar("Ad By Naje", Icons.Outlined.Movie, adFace, { adFace = it }, onBack)
    if (s.id == "ad" && adFace == "gallery") {
        Column(Modifier.weight(1f).verticalScroll(genScroll).padding(20.dp)) { AdRecent(preview, 0); if (result.isNotEmpty()) result.forEach { MediaItem(it) } }
    } else Column(Modifier.weight(1f).verticalScroll(genScroll).padding(20.dp)) {
        if (s.id != "ad") Text(s.desc, color = Muted, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.padding(top = 16.dp).horizontalScroll(rememberScrollState())) { s.modes.forEach { m -> FilterChip(m == mode, { mode = m }, { Text(m) }, Modifier.padding(end = 8.dp).heightIn(min = 40.dp)) } }
        if (s.id == "ident") OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text(tr(R.string.s_e96f4041)) }, singleLine = true, shape = RoundedCornerShape(12.dp))
        if (!adVid) OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 120.dp), label = { Text(s.inputLabel) }, shape = RoundedCornerShape(12.dp))
        var style by remember { mutableStateOf<AdOpt?>(null) }; var cast by remember { mutableStateOf<AdOpt?>(null) }; var loc by remember { mutableStateOf<AdOpt?>(null) }
        var adRecentTick by remember { mutableIntStateOf(0) }; LaunchedEffect(fmt) { if (s.id == "ad") { adPro.duration = fmt?.second?.toIntOrNull() ?: 10; if (preview && (PreviewFlags.sub == "beats" || PreviewFlags.sub.startsWith("f"))) { adPro.beatInterval = 10; if (adPro.pick.isEmpty()) { adPro.pick["lighting"] = "studio"; adPro.pick["marketingGoal"] = "showcase"; adPro.pick["audioMode"] = "native" }; adPro.productName = "Qelva Cold Brew" }; adPro.rebuildBeats(adPro.duration) } }; LaunchedEffect(Unit) { if (!preview) GenPricing.load() else if (s.id == "ad") UserTier.rank = 3 }; var lastJob by remember { mutableStateOf<String?>(null) }; var editText by remember { mutableStateOf("") }
        if (s.id == "ad" && mode == tr(R.string.s_f58f599d)) {
            AdStage(adPro, prompt, { prompt = it }, style, { style = it }, cast, { cast = it }, loc, { loc = it }, preview)
        }
        if (s.formats.isNotEmpty() && s.id != "ad" && !(s.id == "ident" && mode in listOf(tr(R.string.s_02a21ca6), tr(R.string.s_19b8ea4c), tr(R.string.s_86c74bcc)))) Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState())) { s.formats.forEach { f -> val need = if (s.id == "ad") needVideo(f.second.toIntOrNull() ?: 0, "720p") else 0; val lk = locked(need)
            FilterChip(f == fmt, { if (lk) PayGate.show = true else fmt = f }, { Text(f.first) }, Modifier.padding(end = 8.dp).heightIn(min = 40.dp), trailingIcon = if (lk) ({ Icon(Icons.Outlined.Lock, TIER_NAME[need], Modifier.size(14.dp)) }) else null) } }
        val produce: () -> Unit = { if (!busy) { busy = true; err = null; result = emptyList(); notes = null; status = tr(R.string.s_3c7255bc)
            scope.launch {
                if (preview) { delay(300); status = null; notes = tr(R.string.s_c1a11b69); busy = false; return@launch }
                if (studioLocked(s.id)) { PayGate.show = true; status = null; busy = false; return@launch }
                val gm = s.genMode(mode)
                val b = JSONObject().put("prompt", prompt).put("mode", gm).put("logoName", name).put("complexity", "high").put("idempotencyKey", newIdempotencyKey())
                when (s.id) {
                    "creative" -> b.put("identityFormat", mapOf(tr(R.string.s_7c1243f9) to "social_post", tr(R.string.s_17d305df) to "story", tr(R.string.s_0aeb9a08) to "business_card", tr(R.string.s_3de8c8c2) to "youtube_cover")[mode])
                    "imagine" -> b.put("identityFormat", "social_post")
                    "ad" -> { b.put("resultType", if (mode == tr(R.string.s_f58f599d)) "video" else "image"); if (mode == tr(R.string.s_f58f599d)) b.put("videoDuration", "${adPro.duration}s") }
                }
                fmt?.let { if (s.id != "ad") { b.put("aspectRatio", it.second); b.put("dimension", it.second) } }
                val motion = mapOf(tr(R.string.s_f07110a0) to "intro", tr(R.string.s_4ad3326b) to "outro", tr(R.string.s_2e495f2e) to "both", tr(R.string.s_08ae33b7) to "logo")[mode]
                if (motion != null || (s.id == "ad" && mode == tr(R.string.s_f58f599d))) {
                    // Same endpoint as web NajeIdent / NajeAd: /api/naje-ad/generate → generation_jobs
                    val kindLine = when (motion) { "intro" -> "Brand intro sting before content"; "outro" -> "Brand outro with a clear call to action"; "both" -> "Intro then outro"; "logo" -> "Logo animation reveal"; else -> "Short video ad" }
                    val nb = JSONObject().put("prompt", "$kindLine for ${name.ifBlank { prompt.take(40) }}. $prompt").put("idempotencyKey", newIdempotencyKey()).put("duration", if (s.id == "ad") (fmt?.second ?: "8").toInt() else 10)
                        .put("aspectRatio", if (s.id == "ident") (fmt?.second ?: "16:9") else "16:9").put("resolution", "720p").put("model", "omni-1.2").apply { if (s.id == "ident") put("surface", "motion") }.put("productName", name.ifBlank { prompt.take(40) })
                    if (s.id == "ad") { nb.put("duration", adPro.duration)
                        nb.put("beatInterval", adPro.beatInterval ?: JSONObject.NULL).put("beats", org.json.JSONArray(adPro.beats.map { JSONObject().put("from", it.first).put("to", it.second).put("text", it.third) }))
                        nb.put("sceneCards", org.json.JSONArray(adPro.cards.map { JSONObject(it.toString()).apply { remove("preview") } }))
                        listOf("cameraMotion", "lighting", "marketingGoal", "audioMode").forEach { k -> nb.put(k, adPro.pick[k] ?: "") }
                        if (adPro.productName.isNotBlank()) nb.put("productName", adPro.productName); adPro.productImg?.let { nb.put("productImageBase64", it) }
                        adPro.customChar?.let { nb.put("characterImageBase64", it) }; adPro.customLoc?.let { nb.put("locationImageBase64", it) }
                        nb.put("prompt", composeAdPrompt(ctx, prompt, style?.id, adPro, adPro.duration)).put("aspectRatio", adPro.aspect).put("resolution", adPro.resolution)
                        style?.let { st0 -> if (adPro.pick.isEmpty() && !nb.getString("prompt").contains(st0.prompt.take(30))) nb.put("prompt", nb.getString("prompt") + "\nStyle: " + st0.prompt) }; cast?.let { nb.put("selectedAvatarId", it.id) }; loc?.let { nb.put("selectedLocationId", it.id) } }
                    runCatching { val j = Backend.call("/api/naje-ad/generate", nb); val jid = j.optString("jobId")
                        if (jid.isBlank()) throw ApiError(j.optString("error").ifBlank { tr(R.string.s_1e6d2e6b) }); lastJob = jid
                        val done = Backend.pollJob(jid, false) { status = tr(R.string.s_cdbce2dd, it) }
                        result = extractGeneratedMedia(done, "video")
                        MediaLibrary.saveAll(ctx, result, prompt = prompt.take(300), source = s.id)
                    result.forEach { Local.addFile(ctx, it, s.name) }; adRecentTick++ }.onFailure { e ->
                        if (e is kotlinx.coroutines.CancellationException) { status = null; busy = false; throw e }
                        err = genErrorText(e) }
                    status = null; busy = false; return@launch
                }
                runCatching {
                    val j = Backend.creatively(b)
                    if (j.optString("type") == "video_operation") {
                        val op = j.optString("operationName")
                        if (op.isBlank()) throw ApiError(j.optString("error").ifBlank { tr(R.string.s_1e6d2e6b) })
                        var tries = 0
                        while (tries++ < 60) { status = tr(R.string.s_9e26629f, tries * 5); delay(5000)
                            val st = runCatching { Backend.videoStatus(op) }.getOrNull() ?: continue
                            if (st.optBoolean("done") || st.optString("status") in listOf("done", "completed")) { result = listOf(Backend.videoDownloadUrl(op)); break }
                            if (st.optString("error").isNotBlank()) throw ApiError(st.optString("error"), refunded = st.optBoolean("refunded", false)) }
                        if (result.isEmpty()) throw ApiError(tr(R.string.s_eb653a7c))
                    } else if (j.optString("jobId").isNotBlank() && j.optString("imageUrl").isBlank()) {
                        val done = Backend.pollJob(j.optString("jobId"), false) { status = tr(R.string.s_0b1afb6f, it) }
                        result = findMedia(done)
                    } else {
                        result = listOfNotNull(j.optString("imageUrl").takeIf { it.isNotBlank() }?.let { if (it.startsWith("/")) BuildConfig.API_BASE + it else it }) + findMedia(j.opt("images"))
                        notes = listOf(j.optString("conceptTitle"), j.optString("conceptExplanation"), j.optString("brandKitSlogan")).filter { it.isNotBlank() }.joinToString("\n\n").ifBlank { null }
                    }
                    MediaLibrary.saveAll(ctx, result, prompt = prompt.take(300), source = s.id)
                    result.forEach { Local.addFile(ctx, it, s.name) }
                }.onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) { status = null; busy = false; throw e }
                    err = genErrorText(e) }
                status = null; busy = false } } }
        produceRef.value = produce
        if (!adVid) Button(produce,
            Modifier.fillMaxWidth().padding(top = 18.dp).height(52.dp), enabled = !busy && prompt.isNotBlank(), shape = RoundedCornerShape(12.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text(if (s.id == "ad" && mode == tr(R.string.s_f58f599d)) WebData.t(ctx, "adui.produceCta").replace("{{points}}", "${adPoints(adPro.duration, adPro.resolution, remember { WebData.load(ctx, "lib__omniAd") })}") else tr(R.string.s_a761ed65)) }
        if (false) Text(WebData.t(ctx, "adui.omniPolicy"), color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
        status?.let { Text(it, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)) }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)) }
        notes?.let { Text(it, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 16.dp)) }
        if (result.isEmpty() && !busy) Box(Modifier.padding(top = 16.dp).fillMaxWidth().aspectRatio(if (fmt?.second == "16:9") 16f / 9 else 1f).border(1.dp, Line, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Text(if (preview) tr(R.string.s_8381849a) else tr(R.string.s_cddbb0a6), color = Muted, fontSize = 13.sp) }
        result.forEach { MediaItem(it) }
        if (s.id == "ad" && result.isNotEmpty() && !busy) {
            val shareUrl = result.first()
            TextButton({
                // DETAILS #141: share the file bytes, not a bare link
                if (!sharing) { sharing = true
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            val dir = java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }
                            val ext = when {
                                shareUrl.contains(".mp4") || shareUrl.contains("video") -> "mp4"
                                shareUrl.contains(".png") -> "png"
                                else -> "jpg"
                            }
                            // Unique file per share so two rapid taps never write the same file at once.
                            val f = java.io.File(dir, "naje-ad-${System.currentTimeMillis()}.$ext")
                            dir.listFiles { d, n -> n.startsWith("naje-ad-") }?.sortedBy { it.lastModified() }?.dropLast(3)?.forEach { runCatching { it.delete() } }
                            if (shareUrl.startsWith("file://")) {
                                val src = java.io.File(shareUrl.removePrefix("file://"))
                                if (src.length() > 200L * 1024 * 1024) throw ApiError(if (Lang.en) "File is too large to share." else "الملف كبير وما بينفع مشاركته.")
                                src.copyTo(f, true)
                            } else Backend.downloadToFile(shareUrl, f)
                            f
                        }.let { f ->
                            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                            ctx.startActivity(android.content.Intent.createChooser(
                                android.content.Intent(android.content.Intent.ACTION_SEND).setType(shareMimeForExt(f.extension))
                                    .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                if (Lang.en) "Share ad" else "شارك الإعلان"))
                        }
                    }.onFailure { e ->
                        if (e !is kotlinx.coroutines.CancellationException)
                            android.widget.Toast.makeText(ctx, genErrorText(e), android.widget.Toast.LENGTH_SHORT).show()
                    }
                    sharing = false
                } }
            }, Modifier.padding(top = 8.dp), enabled = !sharing) { Icon(Icons.Outlined.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(if (Lang.en) "Share file" else "شارك الملف") }
        }
        if (s.id == "ad" && lastJob != null && result.isNotEmpty() && !busy) Column(Modifier.padding(top = 12.dp)) {
            // web NajeAd: /api/naje-ad/edit {jobId, instruction} and /api/naje-ad/extend {jobId}
            fun follow(path: String, body: JSONObject) { if (busy) return; busy = true; err = null; scope.launch { runCatching { body.put("idempotencyKey", newIdempotencyKey()); val j = Backend.call(path, body); val jid = j.optString("jobId").ifBlank { throw ApiError(j.optString("error").ifBlank { tr(R.string.s_b1cd8cbc) }) }; lastJob = jid
                val done = Backend.pollJob(jid, false) { status = tr(R.string.s_36ea0ed4, it) }; result = (listOfNotNull(done.optString("permanentMediaUrl").takeIf { it.startsWith("http") }) + findMedia(done)).distinct() }.onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) { status = null; busy = false; throw e }
                    err = genErrorText(e) }; status = null; busy = false } }
            OutlinedTextField(editText, { editText = it }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.s_eae4c59e)) }, shape = RoundedCornerShape(12.dp))
            Row(Modifier.padding(top = 8.dp)) { Button({ follow("/api/naje-ad/edit", JSONObject().put("jobId", lastJob).put("instruction", editText.trim())); editText = "" }, enabled = editText.isNotBlank(), shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.s_b453ea20)) }
                Spacer(Modifier.width(8.dp)); OutlinedButton({ follow("/api/naje-ad/extend", JSONObject().put("jobId", lastJob)) }, shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.s_436495be)) } }
        }
        if (s.id == "ad") AdRecent(preview, adRecentTick)
        if (adVid && adFace == "studio") Spacer(Modifier.height(84.dp))
    }
    }
    if (adVid && adFace == "studio") { val pts = adPoints(adPro.duration, adPro.resolution, remember { WebData.load(ctx, "lib__omniAd") })
        Surface(color = Paper.copy(alpha = .94f), modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) { Column { NajeDivider()
            var ask by remember { mutableStateOf<String?>(null) }; var short by remember { mutableStateOf(false) }; var bal by remember { mutableStateOf<Double?>(null) }
            LaunchedEffect(Unit) { if (!preview) { SpendGuard.load(ctx); bal = runCatching { Backend.balance() }.getOrNull() } }
            ask?.let { r -> SpendConfirm(r, short, { ask = null; produceRef.value() }, { ask = null; PayGate.show = true }) { ask = null } }
            Button({ if (!preview && studioLocked(s.id)) { PayGate.show = true; return@Button }; val r = if (preview) null else SpendGuard.ask(pts.toDouble(), bal); if (r == null) produceRef.value() else { short = bal != null && bal!! < pts; ask = r } }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(50.dp), enabled = !busy && prompt.isNotBlank(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else { Icon(Icons.Outlined.Movie, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text(WebData.t(ctx, "adui.produceCta").replace("{{points}}", "$pts"), fontWeight = FontWeight.SemiBold) } } } } }
    }
}

/** web NajeAd "آخر الإعلانات": generated_media (ownerId, type=video), newest 6. Tap plays/downloads. */
@Composable fun AdRecent(preview: Boolean, tick: Int) {
    val ctx = LocalContext.current; var list by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    LaunchedEffect(tick) { if (!preview) runCatching { Backend.fsQuery("generated_media", mapOf("ownerId" to (Backend.uid ?: ""), "type" to "video")) }.onSuccess { l -> list = l.sortedByDescending { it.optLong("createdAt", 0) }.take(6) } }
    if (list.isEmpty()) return
    Text(WebData.t(ctx, "adui.recentAds"), color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { list.forEach { v -> val u = v.optString("mediaUrl")
        Surface(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }, shape = RoundedCornerShape(14.dp), color = Raised, border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = Modifier.size(148.dp, 96.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.PlayCircleOutline, null, tint = Ink, modifier = Modifier.size(30.dp))
                Text(v.optString("prompt").take(40), Modifier.align(Alignment.BottomStart).padding(8.dp), fontSize = 10.sp, color = Muted, maxLines = 1) } } } }
}

/** One favorites row: the saved chat message behind it, resolved for display in one batch query. */
private data class FavItem(val docId: String, val messageId: String, val createdAt: Long, val text: String, val chatId: String?, val media: List<String>)

@Composable
fun ListStudio(s: Studio, preview: Boolean) {
    // Only favorites reaches here (projects is routed to ProjectsScreen, which owns MemorySheet).
    var items by remember { mutableStateOf<List<FavItem>?>(null) }; var err by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<FavItem?>(null) }
    LaunchedEffect(s.id, reload) {
        if (preview) { items = listOf(
            FavItem("d1", "m1", System.currentTimeMillis(), tr(R.string.s_75e5e23b), "c1", emptyList()),
            FavItem("d2", "m2", System.currentTimeMillis() - 86400000L, tr(R.string.s_ad28673a), "c2", emptyList())); return@LaunchedEffect }
        runCatching {
            val favs = Backend.fsQuery("favorites", mapOf("ownerId" to (Backend.uid ?: ""))).sortedByDescending { it.optLong("createdAt") }
            val ids = favs.map { it.optString("messageId") }.filter { it.isNotBlank() }.toSet()
            val msgs = if (ids.isEmpty()) emptyMap() else runCatching { Backend.fsQuery("messages", mapOf("ownerId" to (Backend.uid ?: "")), 200) }
                .getOrDefault(emptyList()).filter { it.optString("_id") in ids }.associateBy { it.optString("_id") }
            favs.map { f ->
                val mid = f.optString("messageId"); val m = msgs[mid]
                FavItem(f.optString("_id"), mid, f.optLong("createdAt"), m?.optString("content").orEmpty(), m?.optString("chatId")?.takeIf { it.isNotBlank() }, m?.let { findMedia(it) } ?: emptyList())
            } }
            .onSuccess { items = it }.onFailure { err = genErrorText(it) }
    }
    when {
        err != null -> StateMsg(Icons.Outlined.CloudOff, tr(R.string.s_a13751d3, s.name), err!!)
        items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
        items!!.isEmpty() -> StateMsg(s.icon, tr(R.string.s_364ccbe7), tr(R.string.s_cf24e9fc))
        else -> LazyColumn { items(items!!.size) { i -> val a = items!![i]
            Box(Modifier.clickable { open = a }) { ListRow(a.text.ifBlank { a.messageId }, fmtTime(a.createdAt), s.icon) }; NajeDivider(Modifier.padding(start = 58.dp)) } }
    }
    open?.let { FavDetail(it, preview, onRemoved = { reload++; open = null }) { open = null } }
}

/** Favorite detail: the saved text/media, jump back into its chat, or remove the favorite. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun FavDetail(f: FavItem, preview: Boolean, onRemoved: () -> Unit, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val openChat = LocalOpenChat.current
    var busy by remember { mutableStateOf(false) }
    fun toast(t: String) = android.widget.Toast.makeText(ctx, t, android.widget.Toast.LENGTH_SHORT).show()
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Text(tr(R.string.s_5018392b), style = MaterialTheme.typography.titleMedium, color = Ink)
        Text(if (f.createdAt > 0) fmtTime(f.createdAt) else f.messageId, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        if (f.text.isNotBlank()) Text(f.text, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp))
        else Text(if (Lang.en) "This message is no longer available." else "هالرسالة ما عادت متوفرة.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
        f.media.forEach { MediaItem(it) }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (f.chatId != null) Button({
                if (!busy) { busy = true; scope.launch {
                    runCatching { Backend.fsGet("chats", f.chatId).optString("type", "text") }
                        .onSuccess { ty -> dismiss(); openChat(f.chatId, ty) }
                        .onFailure { e -> if (e !is kotlinx.coroutines.CancellationException) toast(genErrorText(e)) }
                    busy = false } }
            }, enabled = !busy, shape = RoundedCornerShape(12.dp)) { Text(if (Lang.en) "Open chat" else "افتح المحادثة") }
            OutlinedButton({
                if (!busy) { busy = true; scope.launch {
                    runCatching { if (!preview) Backend.fsDelete("favorites", f.docId) }
                        .onSuccess { toast(tr(R.string.s_d4763383)); onRemoved() }
                        .onFailure { e -> if (e !is kotlinx.coroutines.CancellationException) toast(genErrorText(e)); busy = false }
                } }
            }, enabled = !busy, shape = RoundedCornerShape(12.dp)) { Text(if (Lang.en) "Remove" else "إزالة", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
fun StoreStudio(preview: Boolean) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(tr(R.string.s_9a25dbbd), color = Muted, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp)); PlansSettingsRow()
        Spacer(Modifier.height(28.dp)); RedeemBox(preview)
    }
}

@Composable
fun StateMsg(icon: ImageVector, title: String, sub: String, action: (@Composable () -> Unit)? = null) =
    Column(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 32.dp), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
        Text(title, color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Text(sub, color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp).fillMaxWidth(.9f))
        action?.let { Spacer(Modifier.height(16.dp)); it() }
    }

@Composable
fun ListRow(a: String, b: String, icon: ImageVector? = null, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) =
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressScale(.98f).clickable { onClick() } else Modifier).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(a, color = Ink, style = MaterialTheme.typography.bodyLarge, maxLines = 1); if (b.isNotBlank()) Text(b, color = Muted, fontSize = 13.sp) }
        trailing?.invoke()
    }

@Composable fun AdPicker(title: String, opts: List<AdOpt>, sel: AdOpt?, thumbs: Boolean, path: String = "", pick: (AdOpt?) -> Unit) = Column(Modifier.padding(top = 16.dp)) {
    Text(title + (sel?.let { ": ${it.name}" } ?: ""), color = Muted, fontSize = 13.sp)
    androidx.compose.foundation.lazy.LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { FilterChip(sel == null, { pick(null) }, { Text(tr(R.string.s_f3d8cfb6)) }, Modifier.heightIn(min = 40.dp)) }
        items(opts.size) { i -> val o = opts[i]
            if (!thumbs) FilterChip(o == sel, { pick(o) }, { Text(o.name) }, Modifier.heightIn(min = 40.dp))
            else Column(Modifier.width(96.dp).clip(RoundedCornerShape(12.dp)).border(if (o == sel) 2.dp else 1.dp, if (o == sel) Ink else Line, RoundedCornerShape(12.dp)).clickable { pick(o) }) {
                coil.compose.AsyncImage(BuildConfig.API_BASE + "/$path/${o.id}." + (if (path == "locations") "webp" else "jpg"), o.name, Modifier.fillMaxWidth().height(96.dp).background(Raised), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Text(o.name, Modifier.padding(6.dp), fontSize = 11.sp, color = Ink, maxLines = 1) } }
    }
}

/** web ProjectMemoryManager: list (GET /api/projects/:id/memory), add text/url/file (POST same), edit label/summary (Firestore projects/{id}/memory_items/{item}), delete with confirmation (same doc, like the web deleteDoc). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun MemorySheet(pid: String, title: String, preview: Boolean, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<JSONObject>?>(null) }; var err by remember { mutableStateOf<String?>(null) }; var reload by remember { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }; var editing by remember { mutableStateOf<JSONObject?>(null) }; var deleting by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(pid, reload) { if (preview) { list = listOf(JSONObject().put("id", "m1").put("label", tr(R.string.s_b8570642)).put("type", "file").put("summary", tr(R.string.s_548312b2)).put("rawSizeBytes", 240000)); return@LaunchedEffect }
        runCatching { val r = Backend.get(projectMemoryPath(pid)); val arr = runCatching { org.json.JSONArray(r) }.getOrElse { JSONObject(r).optJSONArray("items") ?: org.json.JSONArray() }
            (0 until arr.length()).map { arr.getJSONObject(it) } }.recoverCatching { Backend.fsList("projects/$pid/memory_items").map { it.put("id", it.optString("_id")) } }
            .onSuccess { list = it.sortedByDescending { o -> o.optLong("createdAt") } }.onFailure { err = genErrorText(it) } }
    fun toast(t: String) = android.widget.Toast.makeText(ctx, t, android.widget.Toast.LENGTH_SHORT).show()
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(tr(R.string.s_59fda196), style = MaterialTheme.typography.titleMedium, color = Ink); Text(title, color = Muted, fontSize = 13.sp) }
            FilledTonalButton({ adding = true }) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr(R.string.s_b9508aa2)) } }
        Text(tr(R.string.s_2ffd320e), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        val total = list?.sumOf { it.optLong("rawSizeBytes") } ?: 0L
        if (list != null) { LinearProgressIndicator({ (total / PROJECT_MEMORY_CAP_BYTES.toFloat()).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 12.dp), color = Ink, trackColor = Line)
            Text(tr(R.string.s_5bd10ef5).format(total / 1024.0), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)) }
        when { err != null -> Text(tr(R.string.s_cdfd93f4), color = Muted, modifier = Modifier.padding(top = 16.dp))
            list == null -> CircularProgressIndicator(Modifier.padding(top = 24.dp).size(24.dp), strokeWidth = 2.dp)
            list!!.isEmpty() -> Text(tr(R.string.s_816477d9), color = Muted, modifier = Modifier.padding(top = 16.dp))
            else -> list!!.forEach { m -> Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                Icon(when (m.optString("type")) { "url" -> Icons.Outlined.Link; "text" -> Icons.Outlined.Notes; else -> Icons.Outlined.InsertDriveFile }, null, Modifier.padding(top = 2.dp).size(18.dp), tint = Muted); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text(m.optString("label"), color = Ink); Text(listOf(m.optString("type"), tr(R.string.s_5d154d23).format(m.optDouble("rawSizeBytes", 0.0) / 1024)).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 12.sp)
                    if (m.optString("summary").isNotBlank()) Text(m.optString("summary"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
                IconButton({ editing = m }) { Icon(Icons.Outlined.Edit, tr(R.string.s_759fdc24), Modifier.size(18.dp), tint = Muted) }
                IconButton({ deleting = m }) { Icon(Icons.Outlined.DeleteOutline, tr(R.string.s_3b9854e1), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) } }; NajeDivider() } }
    }
    if (adding) MemoryAddDialog(preview, { adding = false }, usedBytes = total) { body -> adding = false; if (preview) return@MemoryAddDialog
        scope.launch { runCatching { Backend.call(projectMemoryPath(pid), body) }.onSuccess { toast(tr(R.string.s_f553e839)); reload++ }.onFailure { toast(genErrorText(it)) } } }
    editing?.let { m -> var l by remember(m) { mutableStateOf(m.optString("label")) }; var sm by remember(m) { mutableStateOf(m.optString("summary")) }
        AlertDialog({ editing = null }, confirmButton = { TextButton({ editing = null; if (!preview) scope.launch {
            val itemId = m.optString("id").ifBlank { m.optString("_id") }
            val patch = JSONObject().put("label", l.trim()).put("summary", sm.trim())
            // Server route first (ownership/quota/audit); Firestore fallback keeps older projects working.
            runCatching { Backend.send(projectMemoryItemPath(pid, itemId), patch, "PATCH") }
                .recoverCatching { e -> if (e is kotlinx.coroutines.CancellationException) throw e; Backend.fsPatch("projects/$pid/memory_items", itemId, patch) }
            .onSuccess { toast(tr(R.string.s_25389a38)); reload++ }.onFailure { toast(tr(R.string.s_2d3adfe6, genErrorText(it))) } } }, enabled = l.isNotBlank()) { Text(tr(R.string.s_871a087a)) } }, dismissButton = { TextButton({ editing = null }) { Text(tr(R.string.s_b9568e86)) } },
            title = { Text(tr(R.string.s_578edc8b)) }, text = { Column { OutlinedTextField(l, { l = it }, label = { Text(tr(R.string.s_6dc65880)) }, singleLine = true); OutlinedTextField(sm, { sm = it }, Modifier.padding(top = 8.dp), label = { Text(tr(R.string.s_c466d4a3)) }, minLines = 3) } }) }
    deleting?.let { m -> AlertDialog({ deleting = null }, confirmButton = { TextButton({ deleting = null; if (!preview) scope.launch {
            val itemId = m.optString("id").ifBlank { m.optString("_id") }
            runCatching { Backend.del(projectMemoryItemPath(pid, itemId)) }
                .recoverCatching { e -> if (e is kotlinx.coroutines.CancellationException) throw e; Backend.fsDelete("projects/$pid/memory_items", itemId); "" }
            .onSuccess { toast(tr(R.string.s_d4763383)); reload++ }.onFailure { toast(genErrorText(it)) } } }) { Text(tr(R.string.s_3b9854e1), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ deleting = null }) { Text(tr(R.string.s_b9568e86)) } }, title = { Text(tr(R.string.m_del_q, m.optString("label"))) }, text = { Text(tr(R.string.s_b31d8b49)) }) }
}

/** web ProjectMemoryManager add modal: tabs text / url / file → POST payload {type,label,content|url|fileData,mimeType,fileName,fileSize} */
@Composable fun MemoryAddDialog(preview: Boolean, dismiss: () -> Unit, usedBytes: Long = 0L, submit: (JSONObject) -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("text") }; var label by remember { mutableStateOf("") }; var text by remember { mutableStateOf("") }; var url by remember { mutableStateOf("") }
    var file by remember { mutableStateOf<JSONObject?>(null) }; var fileErr by remember { mutableStateOf<String?>(null) }; var reading by remember { mutableStateOf(false) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { u -> u ?: return@rememberLauncherForActivityResult
        if (preview) return@rememberLauncherForActivityResult
        reading = true; fileErr = null
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val cr = ctx.contentResolver
                    var name = "file"
                    cr.query(u, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val ni = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (ni >= 0) c.getString(ni)?.takeIf { !it.isNullOrBlank() }?.let { name = it }
                        }
                    }
                    val bytes = cr.openInputStream(u)?.use { inp ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(32 * 1024)
                        var total = 0L
                        while (true) {
                            val n = inp.read(buf); if (n < 0) break
                            total += n
                            if (!memoryFileAllowed(total, usedBytes)) throw ApiError(if (Lang.en) "This file doesn't fit in the 5MB project memory." else "هالملف ما بيساع بذاكرة المشروع (5MB).")
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    } ?: throw ApiError(if (Lang.en) "Couldn't open this file." else "ما قدرنا نفتح هالملف.")
                    Triple(name, bytes, cr.getType(u) ?: "application/octet-stream")
                }
            }.onSuccess { (name, bytes, mime) ->
                file = JSONObject().put("fileData", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)).put("mimeType", mime).put("fileName", name).put("fileSize", bytes.size)
                if (label.isBlank()) label = name.substringBeforeLast('.')
                reading = false
            }.onFailure { e ->
                reading = false
                if (e !is kotlinx.coroutines.CancellationException) fileErr = genErrorText(e)
            }
        } }
    val ok = label.isNotBlank() && !reading && when (tab) { "text" -> text.isNotBlank(); "url" -> url.isNotBlank(); else -> file != null }
    AlertDialog(dismiss, confirmButton = { TextButton({ submit(JSONObject().put("type", tab).put("label", label.trim()).apply { when (tab) { "text" -> put("content", text); "url" -> put("url", url.trim()); else -> file?.keys()?.forEach { k -> put(k, file!!.get(k)) } } }) }, enabled = ok) { Text(tr(R.string.s_b9508aa2)) } },
        dismissButton = { TextButton(dismiss) { Text(tr(R.string.s_b9568e86)) } }, title = { Text(tr(R.string.s_659a6677)) }, text = { Column {
            Row { listOf("text" to tr(R.string.s_ea433dcf), "url" to tr(R.string.s_30e9169b), "file" to tr(R.string.s_1e679e30)).forEach { (id, l) -> FilterChip(tab == id, { tab = id }, { Text(l) }, Modifier.padding(end = 6.dp)) } }
            OutlinedTextField(label, { label = it }, Modifier.padding(top = 8.dp), label = { Text(tr(R.string.s_c0c903b6)) }, singleLine = true)
            when (tab) { "text" -> OutlinedTextField(text, { text = it }, Modifier.padding(top = 8.dp), label = { Text(tr(R.string.s_09cff955)) }, minLines = 4)
                "url" -> OutlinedTextField(url, { url = it }, Modifier.padding(top = 8.dp), label = { Text(tr(R.string.s_615e66bc)) }, singleLine = true)
                else -> { OutlinedButton({ pick.launch(arrayOf("*/*")) }, Modifier.padding(top = 8.dp), enabled = !reading) { Text(file?.optString("fileName") ?: tr(R.string.s_5bae1e23)) }
                    if (reading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                    fileErr?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) } } } } })
}


/** Mirrors server FEATURE_MIN_TIER (android-steer): Build/Agent/Ad/Bot Pro+, Developer Core+, Creatively/Pro/Source Lite+. */
val STUDIO_MIN_TIER = mapOf("build" to 3, "agent" to 3, "ad" to 3, "bot" to 3, "developer" to 2, "creative" to 1, "pro" to 1, "source" to 1)

/** Feature keys a specialist plan unlocks (mirrors server SPECIALIST_PLANS). */
private val SPECIALIST_STUDIO_FEATURES = mapOf(
    "dev" to setOf("najeDeveloper", "najeBuild", "najeBot", "najeSource", "najePrompt"),
    "design" to setOf("najeBrand", "creativelyAI", "najeAd", "najePrompt"),
)
private fun studioFeatureKeys(id: String) = when (id) {
    "build" -> listOf("najeBuild")
    "agent" -> listOf("najeAgent")
    "ad" -> listOf("najeAd")
    "bot" -> listOf("najeBot")
    "developer" -> listOf("najeDeveloper")
    "creative", "pro" -> listOf("creativelyAI")
    "source" -> listOf("najeSource")
    "brand" -> listOf("najeBrand")
    "prompt" -> listOf("najePrompt")
    "learn" -> listOf("najeLearn")
    else -> emptyList()
}

/** True when this studio/chat is outside the user's plan. Admins always pass. */
fun studioLocked(id: String): Boolean {
    if (id.isBlank() || UserFlags.admin) return false
    if (id == "brand") return !BrandAccess.allowed
    val need = STUDIO_MIN_TIER[id] ?: 0
    if (need <= 0) return false
    if (UserTier.rank >= need) return false
    val feats = studioFeatureKeys(id)
    return BrandAccess.specialist.none { raw ->
        val key = when {
            raw == "dev" || raw.startsWith("dev") -> "dev"
            raw == "design" || raw.startsWith("design") -> "design"
            else -> raw
        }
        val unlocked = SPECIALIST_STUDIO_FEATURES[key] ?: emptySet()
        feats.any { it in unlocked }
    }
}

/** Unified user-facing error text for generation flows: 402 opens PayGate, refunded jobs get the
 *  returned-points line, everything else is scrubbed of vendor names and technical codes. */
fun genErrorText(e: Throwable): String {
    val api = e as? ApiError
    if (api?.code == 402) { PayGate.show = true; return api.insufficient?.message ?: userFacingError(e) }
    val raw = (api?.message ?: e.message).orEmpty()
    if (api?.refunded == true || raw.contains("refund", true) || raw.contains("أُعيد") || raw.contains("رجّع"))
        return if (Lang.en) "Generation failed — your points were returned." else "التوليد فشل — رجّعنا نقاطك."
    return userFacingError(e)
}

/** Fresh idempotency key per generation attempt so a retried tap never bills twice. */
fun newIdempotencyKey(): String = java.util.UUID.randomUUID().toString()

const val PROJECT_MEMORY_CAP_BYTES = 5L * 1024 * 1024
/** True when a memory file of [sizeBytes] fits in the remaining project-memory quota. Unknown or
 *  over-cap sizes ([sizeBytes] <= 0 or > [capBytes]) are rejected. */
fun memoryFileAllowed(sizeBytes: Long, usedBytes: Long, capBytes: Long = PROJECT_MEMORY_CAP_BYTES): Boolean {
    if (sizeBytes <= 0L || sizeBytes > capBytes) return false
    return usedBytes + sizeBytes <= capBytes
}

/** Share-sheet MIME for a file extension (the non-standard "image/jpg" is never emitted). */
fun shareMimeForExt(ext: String): String = when (ext.lowercase(java.util.Locale.US)) { "mp4" -> "video/mp4"; "png" -> "image/png"; else -> "image/jpeg" }

fun projectMemoryPath(pid: String): String = "/api/projects/" + android.net.Uri.encode(pid) + "/memory"
fun projectMemoryItemPath(pid: String, itemId: String): String = projectMemoryPath(pid) + "/" + android.net.Uri.encode(itemId)

@Composable fun StudioGate(name: String, need: Int) = Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
    Icon(Icons.Outlined.Lock, null, tint = Ink, modifier = Modifier.size(36.dp))
    Text(name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp))
    Text(if (Lang.en) "Available from ${TIER_NAME[need]}" else "متاح من ${TIER_NAME[need]}", color = Muted, modifier = Modifier.padding(top = 6.dp))
    Button({ PayGate.show = true }, Modifier.padding(top = 18.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "Upgrade to ${TIER_NAME[need]}" else "ترقية إلى ${TIER_NAME[need]}") }
}

val BUILD_NAME get() = if (Lang.en) "Naje Build" else "ناجي بيلد"

/** Stacked slabs with a soft ground shadow. One mark for Naje Build, not a generic robot. */
private fun bL(ar: String, en: String) = if (Lang.en) en else ar

/** Website Naje Build icon (Chat.tsx:3477 & UiChatPanel.tsx:555): crisp Hammer mark inside a rounded ink tile. */
@Composable fun BuildMark(size: androidx.compose.ui.unit.Dp = 28.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * .30f))
            .background(if (IsDark) Color.White.copy(.10f) else Color(0xFF09090B)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(LuHammer, null, Modifier.size(size * .56f), tint = if (IsDark) W.ink else Color.White)
    }
}

/** One-shot actions from studio overflow menus → ChatScreen sheets. */
object BuildMore {
    var action by mutableStateOf<String?>(null)
    var tick by mutableStateOf(0)
    fun fire(a: String) { action = a; tick++ }
    fun consume() { action = null }
}

/** Naje Build header ⋮ menu: publish to qelva.site, GitHub import, skill creator (no Build/Code mode merge). */
@Composable fun BuildMenu(preview: Boolean) {
    var menu by remember { mutableStateOf(preview && PreviewFlags.sub == "menu") }
    var limits by remember { mutableStateOf<JSONObject?>(if (preview) JSONObject().put("apps", 5).put("apps_used", 2).put("plan", "Naje Dev").put("custom_domain", true) else null) }
    LaunchedEffect(Unit) { if (!preview) limits = runCatching { JSONObject(Backend.get("/v1/build/limits")) }.getOrNull()?.takeIf { it.has("apps") } }
    WIconBtn(LuEllipsisVertical, if (Lang.en) "More" else "المزيد", size = 34.dp, glyph = 20.dp, tint = W.zinc700, active = menu) { menu = true }
    if (menu) {
        val g = listOf(
            MenuGroup(null, listOf(
                MenuRow(Icons.Outlined.Publish, if (Lang.en) "Publish" else "نشر", limits?.let { l -> val apps = l.optInt("apps"); val used = l.optInt("apps_used")
                    if (apps <= 0) bL("البناء مش ضمن باقتك", "Build isn't in your plan") else bL("على qelva.site · التطبيقات $used/$apps · ${l.optString("plan")}", "On qelva.site · apps $used/$apps · ${l.optString("plan")}") } ?: bL("انشر على qelva.site", "Publish on qelva.site")) { menu = false; BuildMore.fire("publish") },
                MenuRow(GithubMark(), if (Lang.en) "Import from GitHub" else "استورد من GitHub", if (Lang.en) "Pick a repo and branch to continue building" else "اختار مستودع وفرع وكمّل البناء عليه") { menu = false; BuildPub.sheet = "gh-import" },
                MenuRow(Icons.Outlined.AutoAwesome, if (Lang.en) "Skill creator" else "صانع المهارات", if (Lang.en) "Turn this chat into a reusable skill" else "حوّل هالشغل لمهارة بتتكرر") { menu = false; BuildMore.fire("skill-creator") },
            )),
        )
        ComposerSheet(g, null) { menu = false }
    }
}

/** Naje Developer header ⋮ menu: project files, snapshots, export ZIP, skills, skill creator. */
@Composable fun DeveloperMenu() {
    var menu by remember { mutableStateOf(false) }
    WIconBtn(LuEllipsisVertical, if (Lang.en) "More" else "المزيد", size = 34.dp, glyph = 20.dp, tint = W.zinc700, active = menu) { menu = true }
    if (menu) {
        val g = listOf(
            MenuGroup(if (Lang.en) "Developer tools" else "أدوات المطوّر", listOf(
                MenuRow(Icons.Outlined.FolderOpen, if (Lang.en) "Project files" else "ملفات المشروع", if (Lang.en) "Browse and open files" else "تصفّح الملفات وافتحها") { menu = false; BuildMore.fire("files") },
                MenuRow(Icons.Outlined.PlayArrow, if (Lang.en) "Run sandbox" else "شغّل المشروع", if (Lang.en) "Run the workspace in an isolated sandbox" else "شغّل الكود في ساندبوكس معزول") { menu = false; BuildMore.fire("sandbox") },
                MenuRow(Icons.Outlined.History, if (Lang.en) "Snapshots" else "اللقطات", if (Lang.en) "Roll back to an earlier state" else "ارجع لحالة قبل") { menu = false; BuildMore.fire("snaps") },
                MenuRow(Icons.Outlined.Archive, if (Lang.en) "Export ZIP" else "تصدير ZIP", if (Lang.en) "Download the whole workspace" else "نزّل المشروع كامل") { menu = false; BuildMore.fire("export") },
                MenuRow(Icons.Outlined.Extension, if (Lang.en) "Skills" else "المهارات", if (Lang.en) "What Naje can use here" else "شو بيقدر ناجي يستخدم هون") { menu = false; BuildMore.fire("skills") },
                MenuRow(Icons.Outlined.AutoAwesome, if (Lang.en) "Skill creator" else "صانع المهارات", if (Lang.en) "Turn this chat into a reusable skill" else "حوّل هالشغل لمهارة بتتكرر") { menu = false; BuildMore.fire("skill-creator") },
            )),
        )
        ComposerSheet(g, null) { menu = false }
    }
}

/** Naje Agent header ⋮ menu: project sources, memory, skill creator. */
@Composable fun AgentMenu() {
    var menu by remember { mutableStateOf(false) }
    WIconBtn(LuEllipsisVertical, if (Lang.en) "More" else "المزيد", size = 34.dp, glyph = 20.dp, tint = W.zinc700, active = menu) { menu = true }
    if (menu) {
        val g = listOf(
            MenuGroup(if (Lang.en) "Agent tools" else "أدوات الوكيل", listOf(
                MenuRow(Icons.Outlined.FolderOpen, if (Lang.en) "Sources" else "المصادر", if (Lang.en) "Files and links Naje Agent works from" else "الملفات والروابط اللي بيشتغل منها وكيل ناجي") { menu = false; BuildMore.fire("sources") },
                MenuRow(Icons.Outlined.Psychology, if (Lang.en) "Memory" else "الذاكرة", if (Lang.en) "What Naje remembers about your projects" else "شو بيتذكّر ناجي عن مشاريعك") { menu = false; BuildMore.fire("memory") },
                MenuRow(Icons.Outlined.AutoAwesome, if (Lang.en) "Skill creator" else "صانع المهارات", if (Lang.en) "Turn this chat into a reusable skill" else "حوّل هالشغل لمهارة بتتكرر") { menu = false; BuildMore.fire("skill-creator") },
            )),
        )
        ComposerSheet(g, null) { menu = false }
    }
}


