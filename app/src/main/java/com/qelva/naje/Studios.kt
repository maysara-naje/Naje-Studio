package com.qelva.naje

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
    // Naje Build = Agent + Developer merged (MASTER_PLAN §A). One door; inside, «بناء» runs priced missions and «كود» is the developer chat.
    Studio("agent", BUILD_NAME, "/naje-build", if (Lang.en) "Plan it, price it, build it. Missions with tools, plus code that runs in an isolated sandbox." else "خطّط، اعرف السعر، وابنِ. مهام بأدوات حقيقية، وكود يشتغل في ساندبوكس معزول.", Icons.Outlined.SmartToy, "chat",
        listOf(tr(R.string.s_8fc75cd7), tr(R.string.s_b9dae952), tr(R.string.s_7651effd)), tr(R.string.s_2e4ff434), "Autonomous mission agent. Prefer proposing a priced multi-step mission when the request needs tools.",
        if (Lang.en) listOf(
            "Build a shop with cart and checkout",
            "Booking calendar for a clinic",
            "CSV dashboard with charts",
            "A small browser game",
            "Portfolio site for a designer",
            "Tip calculator with split bill"
        ) else listOf(
            "ابنِ متجراً مع سلة ودفع",
            "تقويم حجوزات لعيادة",
            "لوحة بيانات من ملف CSV",
            "لعبة صغيرة في المتصفح",
            "موقع معرض أعمال لمصمم",
            "حاسبة بقشيش وتقسيم فاتورة"
        ), group = tr(R.string.s_5c7d4545)),
    Studio("dev", BUILD_NAME, "/naje-build", if (Lang.en) "Code sandbox inside Naje Build." else "ساندبوكس الكود داخل ناجي بيلد.", Icons.Outlined.Code, "chat",
        listOf(tr(R.string.s_b9dae952), tr(R.string.s_f73ee1fe), tr(R.string.s_7651effd)), tr(R.string.s_303b7b1f), "Senior software engineer. Give working code, explain briefly, run it in the sandbox when useful.",
        listOf(tr(R.string.s_313fda90), tr(R.string.s_29079bc7)), group = tr(R.string.s_5c7d4545)),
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
    val all = STUDIOS.filter { it.id != "dev" }
    // Cached local catalogue always available; quiet offline line when the network is gone (#172).
    val online = rememberNetworkOnline()
    Column(Modifier.fillMaxSize()) {
    if (!online) Text(if (Lang.en) "Offline · showing saved studios" else "بدون نت · الاستوديوهات المحفوظة",
        Modifier.fillMaxWidth().background(Field).padding(horizontal = 16.dp, vertical = 8.dp), color = Muted, fontSize = 12.sp)
    LazyColumn(state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), modifier = Modifier.weight(1f)) {
    recentId?.let { rid -> all.firstOrNull { it.id == rid } }?.let { recent ->
        item(key = "recent_h") { Text(if (Lang.en) "Recently used" else "استخدمته مؤخراً", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = .3.sp, modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 8.dp)) }
        item(key = "recent_r") {
            val tint = when (recent.id) { "creative" -> Vermilion; "ad" -> Tungsten; else -> Ink }
            Row(Modifier.fillMaxWidth().tile(18.dp).clickable { Prefs.setRecentStudio(ctx, recent.id); open(recent) }.heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(if (tint == Ink) Field else tint.copy(alpha = if (IsDark) .18f else .1f)), contentAlignment = Alignment.Center) { Icon(recent.icon, null, tint = tint, modifier = Modifier.size(19.dp)) }
                Spacer(Modifier.width(14.dp)); Text(recent.name, Modifier.weight(1f), color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Icon(Icons.Outlined.ChevronLeft, null, tint = Muted.copy(alpha = .7f), modifier = Modifier.size(20.dp).graphicsLayer { scaleX = if (Lang.en) -1f else 1f })
            }
        }
    }
    all.groupBy { it.group }.forEach { (g, list) ->
        item(key = "g_$g") { Text(g, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = .3.sp, modifier = Modifier.padding(start = 8.dp, top = 22.dp, bottom = 8.dp)) }
        item(key = "c_$g") { AppearIn(g) { Column(Modifier.fillMaxWidth().tile(18.dp)) {
            list.forEachIndexed { i, s -> val tint = when (s.id) { "creative" -> Vermilion; "ad" -> Tungsten; else -> Ink }
                if (i > 0) NajeDivider(startInset = 64.dp)
                Row(Modifier.fillMaxWidth().combinedClickable(
                    onClick = { Prefs.setRecentStudio(ctx, s.id); open(s) },
                    onLongClick = {
                        Prefs.addDrawerStudio(ctx, s.id); Haptic.confirm(view)
                        android.widget.Toast.makeText(ctx, if (Lang.en) "Added to drawer" else "انضاف للدرج", android.widget.Toast.LENGTH_SHORT).show()
                    }
                ).heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(if (tint == Ink) Field else tint.copy(alpha = if (IsDark) .18f else .1f)), contentAlignment = Alignment.Center) { Icon(s.icon, null, tint = tint, modifier = Modifier.size(19.dp)) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.name, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            if (s.id in listOf("agent", "learn")) Text(if (Lang.en) "New" else "جديد", Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(Field).padding(horizontal = 7.dp, vertical = 2.dp), color = Muted, fontSize = 10.sp)
                        }
                        Text(s.desc, color = Muted, fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 2)
                        val pts = when (s.id) { "ad" -> if (Lang.en) "12 pts+" else "١٢ نقطة+"; "agent", "dev", "learn" -> if (Lang.en) "2 pts+" else "٢ نقطة+"; "creative" -> if (Lang.en) "3 pts+" else "٣ نقاط+"; "cv" -> if (Lang.en) "1 pt+" else "١ نقطة+"; else -> if (Lang.en) "1 pt+" else "١ نقطة+" }
                        Text(pts, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    val need = STUDIO_MIN_TIER[s.id] ?: 0
                    if (need > 0 && UserTier.known && locked(need)) Icon(Icons.Outlined.Lock, null, Modifier.size(16.dp).padding(end = 6.dp), tint = Muted)
                    Icon(Icons.Outlined.ChevronLeft, null, tint = Muted.copy(alpha = .7f), modifier = Modifier.size(20.dp).graphicsLayer { scaleX = if (Lang.en) -1f else 1f })
                } } } } }
    }
    }
    }
}

@Composable
fun StudioScreen(s0: Studio, preview: Boolean, back: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val ctxBuild = LocalContext.current
    var s by remember(s0.id) {
        val start = when {
            preview && s0.id == "agent" && PreviewFlags.sub == "code" -> STUDIOS.first { it.id == "dev" }
            s0.id == "agent" && Prefs.buildMode(ctxBuild) == "dev" -> STUDIOS.first { it.id == "dev" }
            s0.id == "dev" -> STUDIOS.first { it.id == "dev" } // internal Code tab only
            else -> s0
        }
        mutableStateOf(start)
    }
    val build = s.id == "agent" || s.id == "dev"
    if (build && !preview && !Caps.build) {
        StateMsg(Icons.Outlined.CloudOff, if (Lang.en) "Naje Build is waking up" else "ناجي بيلد بيصحى", if (Lang.en) "The build surface is not live on the server yet. Try again in a minute." else "سطح البناء مش مباشر على السيرفر بعد. جرّب بعد دقيقة.")
        return@Column
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr(R.string.s_11e83767)) }
        Icon(s.icon, null, tint = Accent, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
        Text(if (build) BUILD_NAME else s.name, style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
        if (build) BuildSwitch(s.id) { id -> Prefs.setBuildMode(ctxBuild, id); s = STUDIOS.first { it.id == id } }
    }
    NajeDivider()
    if (build) BuildChrome(preview, s.id == "dev")
    LaunchedEffect(Unit) { if (!preview) UserTier.load() else if (PreviewFlags.sub == "gate") UserTier.rank = 2 }
    val need = STUDIO_MIN_TIER[s.id] ?: 0
    if (((!preview && UserTier.known) || (preview && PreviewFlags.sub == "gate")) && locked(need)) { StudioGate(s.name, need); return@Column }
    if (s.id == "creative") { CreativelyStudio(preview); return@Column }
    if (s.id == "projects") { ProjectsScreen(preview); return@Column }
    if (s.id == "ident") { IdentStudio(preview); return@Column }
    if (s.id == "learn") {
        if (!preview && !Caps.learn) {
            StateMsg(Icons.Outlined.CloudOff, if (Lang.en) "Learn with NAJE is offline" else "تعلّم مع ناجي غير متصل",
                if (Lang.en) "The learn capability flag is off on this server." else "علم التعلّم مطفي على هالسيرفر.")
            return@Column
        }
        LearnStudio(preview); return@Column
    }
    if (s.id == "cv") { CvStudio(preview, PreviewFlags.cvTab, PreviewFlags.sub == "hero"); return@Column }
    when (s.kind) {
        "chat" -> if (s.id == "prompt") PromptStudio(preview) else key(s.id) { ChatScreen(preview, sample = if (preview) studioSample(s) else emptyList(), studio = s, sampleAttach = if (preview && s.id == "dev") listOf("naje-web.zip") else if (preview && s.id == "source") listOf(tr(R.string.s_94f40f6e)) else emptyList()) }
        "gen" -> GenStudio(s, preview)
        "list" -> ListStudio(s, preview)
        else -> StoreStudio(preview)
    }
}

fun studioSample(s: Studio): List<Msg> = when (s.id) {
    "agent" -> listOf(Msg("user", s.starters[0]), Msg("assistant", tr(R.string.s_767a73f5), "proposal",
        proposal = (if (Lang.en) JSONObject("""{"missionTitle":"Landing page for a perfume store (sample)","totalEstimatedPoints":14,"steps":[{"title":"Write the copy","description":"Headline, benefits, call to action"},{"title":"Generate product images","description":"3 images on a calm background"},{"title":"Build the page","description":"Responsive HTML with RTL"}]}""") else JSONObject("""{"missionTitle":"صفحة هبوط لمتجر عطور (عيّنة)","totalEstimatedPoints":14,"steps":[{"title":"كتابة النصوص","description":"عنوان، مزايا، دعوة للشراء"},{"title":"توليد صور المنتج","description":"3 صور بخلفية هادئة"},{"title":"بناء الصفحة","description":"HTML متجاوب مع RTL"}]}"""))))
    "dev" -> listOf(Msg("user", s.starters[0]), Msg("assistant", (if (Lang.en) "Sample: this script reads a CSV and charts each month's sales:" else "عيّنة: هذا سكربت بيقرا CSV وبيرسم مبيعات كل شهر:") + "\n\n```python\nimport pandas as pd\nimport matplotlib.pyplot as plt\ndf = pd.read_csv('sales.csv')\ndf.groupby('month')['total'].sum().plot(kind='bar')\nplt.savefig('chart.png')\n```"))
    "source" -> listOf(Msg("user", s.starters[1]), Msg("assistant", tr(R.string.s_1a9ba119), "clarify", quick = listOf(tr(R.string.s_d61abd3b), tr(R.string.s_14a1f161))))
    "cv" -> listOf(Msg("user", s.starters[0]), Msg("assistant", tr(R.string.s_67169c9b), "clarify", quick = listOf("Frontend Developer", "Full-stack")))
    "prompt" -> listOf(Msg("user", s.starters[0]), Msg("assistant", "Product photo of a matte kraft coffee pouch on a seamless warm-grey backdrop, soft window light from the left, 50mm, shallow depth of field, minimal props.\n\nليش: حددت الإضاءة والعدسة والخلفية عشان النتيجة تطلع ثابتة. (عيّنة)"))
    else -> listOf(Msg("user", s.starters.firstOrNull() ?: s.name), Msg("assistant", tr(R.string.s_0d15d5d9)))
}

/** Naje Ad's signature: "Tungsten", the warm amber of a film-set key light. Only this studio carries it. */
val TungstenLight = androidx.compose.ui.graphics.Color(0xFFB07A1E)
val TungstenDark = androidx.compose.ui.graphics.Color(0xFFE3A845)
val Tungsten @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < .5f) TungstenDark else TungstenLight

@Composable
fun GenStudio(s: Studio, preview: Boolean) {
    if (s.id != "ad") { GenStudioBody(s, preview); return }
    val a = Tungsten; val base = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = base.copy(primary = a, onPrimary = androidx.compose.ui.graphics.Color(0xFF1A1206), secondaryContainer = a.copy(alpha = .16f), onSecondaryContainer = if (base.background.luminance() < .5f) a else androidx.compose.ui.graphics.Color(0xFF6B4708)), typography = MaterialTheme.typography) {
        CompositionLocalProvider(androidx.compose.foundation.text.selection.LocalTextSelectionColors provides androidx.compose.foundation.text.selection.TextSelectionColors(a, a.copy(alpha = .3f))) { GenStudioBody(s, preview) } }
}

/** Slate mark: a clapperboard stripe in Tungsten — Naje Ad's corner signature. */
@Composable fun SlateMark() { val c = Tungsten; androidx.compose.foundation.Canvas(Modifier.size(width = 22.dp, height = 14.dp)) {
    val w = size.width; val h = size.height
    drawRect(c, size = androidx.compose.ui.geometry.Size(w, h * .32f))
    for (i in 0..3) drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = .55f), topLeft = androidx.compose.ui.geometry.Offset(i * w / 4f + w / 16f, 0f), size = androidx.compose.ui.geometry.Size(w / 9f, h * .32f))
    drawRect(c, topLeft = androidx.compose.ui.geometry.Offset(0f, h * .42f), size = androidx.compose.ui.geometry.Size(w, h * .58f), style = androidx.compose.ui.graphics.drawscope.Stroke(h * .1f))
} }

@Composable
private fun GenStudioBody(s: Studio, preview: Boolean) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(s.modes.first()) }; var fmt by remember { mutableStateOf(s.formats.firstOrNull()) }
    var prompt by remember { mutableStateOf(if (preview) when (s.id) { "ident" -> tr(R.string.s_02312c81); "ad" -> tr(R.string.s_af0eee04); else -> tr(R.string.s_f0b80743) } else "") }
    var name by remember { mutableStateOf(if (preview && s.id == "ident") tr(R.string.s_e62ff0a8) else "") }
    var status by remember { mutableStateOf<String?>(null) }; var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }; var result by remember { mutableStateOf<List<String>>(emptyList()) }
    var notes by remember { mutableStateOf<String?>(if (preview) tr(R.string.s_c5f1a8a1) else null) }
    val scope = rememberCoroutineScope()
    val adPro = remember { AdPro() }; val produceRef = remember { mutableStateOf<() -> Unit>({}) }
    val adVid = s.id == "ad" && mode == tr(R.string.s_f58f599d)
    val genScroll = rememberScrollState(); if (preview && PreviewFlags.sub.startsWith("f")) LaunchedEffect(genScroll.maxValue) { PreviewFlags.sub.drop(1).toFloatOrNull()?.let { genScroll.scrollTo((genScroll.maxValue * it).toInt()) } }; if (preview && PreviewFlags.sub == "pro") LaunchedEffect(Unit) { genScroll.scrollTo(900) }; if (preview && PreviewFlags.sub == "beats") LaunchedEffect(genScroll.maxValue) { genScroll.scrollTo(1250) }; if (preview && PreviewFlags.sub == "produce") LaunchedEffect(genScroll.maxValue) { genScroll.scrollTo(genScroll.maxValue) }; if (preview && PreviewFlags.sub == "dna") LaunchedEffect(genScroll.maxValue) { genScroll.scrollTo((genScroll.maxValue - 1500).coerceAtLeast(0)) }
    if (preview && PreviewFlags.sub == "scenes") LaunchedEffect(Unit) { kotlinx.coroutines.delay(300); genScroll.scrollTo((genScroll.maxValue - if (PreviewFlags.sub == "dna") 2300 else 3550).coerceAtLeast(0)) }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(genScroll).padding(20.dp)) {
        if (s.id == "ad") Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) { SlateMark(); Spacer(Modifier.width(8.dp))
            Text("NAJE AD", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 2.sp); Text("  ·  " + (if (Lang.en) "agency-grade video ads" else "إعلانات بمستوى الوكالات"), color = Muted, fontSize = 12.sp) }
        Text(s.desc, color = Muted, style = MaterialTheme.typography.bodyMedium)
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
        val produce: () -> Unit = { busy = true; err = null; result = emptyList(); notes = null; status = tr(R.string.s_3c7255bc)
            scope.launch {
                if (preview) { delay(300); status = null; notes = tr(R.string.s_c1a11b69); busy = false; return@launch }
                val gm = s.genMode(mode)
                val b = JSONObject().put("prompt", prompt).put("mode", gm).put("logoName", name).put("complexity", "high")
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
                    val nb = JSONObject().put("prompt", "$kindLine for ${name.ifBlank { prompt.take(40) }}. $prompt").put("duration", if (s.id == "ad") (fmt?.second ?: "8").toInt() else 10)
                        .put("aspectRatio", if (s.id == "ident") (fmt?.second ?: "16:9") else "16:9").put("resolution", "720p").put("model", "omni-1.1").put("productName", name.ifBlank { prompt.take(40) })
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
                        result = (listOfNotNull(done.optString("permanentMediaUrl").takeIf { it.startsWith("http") }) + findMedia(done)).distinct()
                        result.forEach { Local.addFile(ctx, it, s.name) }; adRecentTick++ }.onFailure { if ((it as? ApiError)?.code == 402) PayGate.show = true else { val m = it.message.orEmpty(); err = if (m.contains("refund", true) || m.contains("returned", true) || m.contains("أُعيد") || m.contains("رجّع")) (if (Lang.en) "Generation failed — your points were returned." else "التوليد فشل — رجّعنا نقاطك.") else m.ifBlank { tr(R.string.s_eb653a7c) } } }
                    status = null; busy = false; return@launch
                }
                runCatching { Backend.creatively(b) }.onSuccess { j ->
                    if (j.optString("type") == "video_operation") {
                        val op = j.getString("operationName"); var tries = 0
                        while (tries++ < 60) { status = tr(R.string.s_9e26629f, tries * 5); delay(5000)
                            val st = runCatching { Backend.videoStatus(op) }.getOrNull() ?: continue
                            if (st.optBoolean("done") || st.optString("status") in listOf("done", "completed")) { result = listOf(Backend.videoDownloadUrl(op)); break }
                            if (st.optString("error").isNotBlank()) { val e = st.optString("error"); err = if (st.optBoolean("refunded") || e.contains("refund", true)) (if (Lang.en) "Generation failed — your points were returned." else "التوليد فشل — رجّعنا نقاطك.") else e; break } }
                        if (result.isEmpty() && err == null) err = tr(R.string.s_eb653a7c)
                    } else if (j.optString("jobId").isNotBlank() && j.optString("imageUrl").isBlank()) {
                        val done = Backend.pollJob(j.getString("jobId"), false) { status = tr(R.string.s_0b1afb6f, it) }
                        result = findMedia(done)
                    } else {
                        result = listOfNotNull(j.optString("imageUrl").takeIf { it.isNotBlank() }?.let { if (it.startsWith("/")) BuildConfig.API_BASE + it else it }) + findMedia(j.opt("images"))
                        notes = listOf(j.optString("conceptTitle"), j.optString("conceptExplanation"), j.optString("brandKitSlogan")).filter { it.isNotBlank() }.joinToString("\n\n").ifBlank { null }
                    }
                    result.forEach { Local.addFile(ctx, it, s.name) }
                }.onFailure { err = it.message }
                status = null; busy = false } }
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
                scope.launch {
                    runCatching {
                        val dir = java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }
                        val ext = when {
                            shareUrl.contains(".mp4") || shareUrl.contains("video") -> "mp4"
                            shareUrl.contains(".png") -> "png"
                            shareUrl.contains(".jpg") || shareUrl.contains(".jpeg") -> "jpg"
                            else -> "mp4"
                        }
                        val f = java.io.File(dir, "naje-ad.$ext")
                        if (shareUrl.startsWith("file://")) java.io.File(shareUrl.removePrefix("file://")).copyTo(f, true)
                        else withContext(Dispatchers.IO) {
                            java.net.URL(shareUrl).openStream().use { inp -> f.outputStream().use { inp.copyTo(it) } }
                        }
                        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                        val mime = if (ext == "mp4") "video/mp4" else "image/$ext"
                        ctx.startActivity(android.content.Intent.createChooser(
                            android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime)
                                .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            if (Lang.en) "Share ad" else "شارك الإعلان"))
                    }.onFailure {
                        android.widget.Toast.makeText(ctx, it.message ?: "—", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }, Modifier.padding(top = 8.dp)) { Icon(Icons.Outlined.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(if (Lang.en) "Share file" else "شارك الملف") }
        }
        if (s.id == "ad" && lastJob != null && result.isNotEmpty() && !busy) Column(Modifier.padding(top = 12.dp)) {
            // web NajeAd: /api/naje-ad/edit {jobId, instruction} and /api/naje-ad/extend {jobId}
            fun follow(path: String, body: JSONObject) { busy = true; err = null; scope.launch { runCatching { val j = Backend.call(path, body); val jid = j.optString("jobId").ifBlank { throw ApiError(j.optString("error").ifBlank { tr(R.string.s_b1cd8cbc) }) }; lastJob = jid
                val done = Backend.pollJob(jid, false) { status = tr(R.string.s_36ea0ed4, it) }; result = (listOfNotNull(done.optString("permanentMediaUrl").takeIf { it.startsWith("http") }) + findMedia(done)).distinct() }.onFailure { err = it.message }; status = null; busy = false } }
            OutlinedTextField(editText, { editText = it }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.s_eae4c59e)) }, shape = RoundedCornerShape(12.dp))
            Row(Modifier.padding(top = 8.dp)) { Button({ follow("/api/naje-ad/edit", JSONObject().put("jobId", lastJob).put("instruction", editText.trim())); editText = "" }, enabled = editText.isNotBlank(), shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.s_b453ea20)) }
                Spacer(Modifier.width(8.dp)); OutlinedButton({ follow("/api/naje-ad/extend", JSONObject().put("jobId", lastJob)) }, shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.s_436495be)) } }
        }
        if (s.id == "ad") AdRecent(preview, adRecentTick)
        if (adVid) Spacer(Modifier.height(84.dp))
    }
    if (adVid) { val pts = adPoints(adPro.duration, adPro.resolution, remember { WebData.load(ctx, "lib__omniAd") })
        Surface(color = Paper.copy(alpha = .94f), modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) { Column { NajeDivider()
            var ask by remember { mutableStateOf<String?>(null) }; var short by remember { mutableStateOf(false) }; var bal by remember { mutableStateOf<Double?>(null) }
            LaunchedEffect(Unit) { if (!preview) { SpendGuard.load(ctx); bal = runCatching { Backend.balance() }.getOrNull() } }
            ask?.let { r -> SpendConfirm(r, short, { ask = null; produceRef.value() }, { ask = null; PayGate.show = true }) { ask = null } }
            // DETAILS #139 — produce bar: time estimate plus points
            Text(
                if (Lang.en) "≈ ${adPro.duration}s · $pts pts" else "≈ ${adPro.duration}ث · $pts نقاط",
                Modifier.fillMaxWidth().padding(top = 6.dp), color = Muted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            SpendGuard.hint()?.let { Text(it, Modifier.fillMaxWidth().padding(top = 2.dp), color = Muted, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            Button({ val r = if (preview) null else SpendGuard.ask(pts.toDouble(), bal); if (r == null) produceRef.value() else { short = bal != null && bal!! < pts; ask = r } }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(50.dp), enabled = !busy && prompt.isNotBlank(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) {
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

@Composable
fun ListStudio(s: Studio, preview: Boolean) {
    var items by remember { mutableStateOf<List<Pair<String, String>>?>(null) }; var err by remember { mutableStateOf<String?>(null) }
    var ids by remember { mutableStateOf<List<String>>(emptyList()) }; var mem by remember { mutableStateOf<Pair<String, String>?>(if (preview && PreviewFlags.screen == "memory") "p1" to tr(R.string.s_5ee6394f) else null) }
    LaunchedEffect(s.id) {
        if (preview) { items = if (s.id == "projects") listOf(tr(R.string.s_5ee6394f) to tr(R.string.s_c0f7fdab), tr(R.string.s_22592970) to tr(R.string.s_8b09fcf6)) else listOf(tr(R.string.s_75e5e23b) to tr(R.string.s_22d88250), tr(R.string.s_ad28673a) to tr(R.string.s_f58f599d)); return@LaunchedEffect }
        runCatching { val r = Backend.listOwned(s.id, "ownerId").ifEmpty { Backend.listOwned(s.id, "userId") }
            ids = r.map { it.optString("_id") }
            r.map { o -> (o.optString("title").ifBlank { o.optString("name") }.ifBlank { o.optString("prompt").take(50) }.ifBlank { tr(R.string.s_64997986) }) to o.optString("_updated").take(10) } }
            .onSuccess { items = it }.onFailure { err = it.message }
    }
    when {
        err != null -> StateMsg(Icons.Outlined.CloudOff, tr(R.string.s_a13751d3, s.name), err!!)
        items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
        items!!.isEmpty() -> StateMsg(s.icon, tr(R.string.s_364ccbe7), if (s.id == "projects") tr(R.string.s_21bced7c) else tr(R.string.s_cf24e9fc))
        else -> LazyColumn { items(items!!.size) { i -> val (a, b) = items!![i]
            Box(Modifier.clickable(enabled = s.id == "projects") { mem = (ids.getOrNull(i) ?: "p$i") to a }) { ListRow(a, b, s.icon) }; NajeDivider(Modifier.padding(start = 58.dp)) } }
    }
    mem?.let { (pid, title) -> MemorySheet(pid, title, preview) { mem = null } }
}

@Composable
fun StoreStudio(preview: Boolean) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(tr(R.string.s_9a25dbbd), color = Muted, style = MaterialTheme.typography.bodyMedium)
        PACKAGES.forEach { PackageCard(it) }
        Spacer(Modifier.height(28.dp)); RedeemBox(preview)
    }
}

@Composable
fun StateMsg(icon: ImageVector, title: String, sub: String, action: (@Composable () -> Unit)? = null) =
    Column(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 32.dp), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
        Vignette(icon); Spacer(Modifier.height(18.dp))
        Text(title, color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Box(Modifier.padding(top = 6.dp).width(28.dp).height(2.dp).background(Ink))
        Text(sub, color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp).fillMaxWidth(.82f))
        action?.let { Spacer(Modifier.height(16.dp)); it() }
    }

@Composable
fun ListRow(a: String, b: String, icon: ImageVector? = null, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) =
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressScale(.98f).clickable { onClick() } else Modifier).heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Icon(it, null, tint = Muted, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp)) }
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
        runCatching { val r = Backend.get("/api/projects/$pid/memory"); val arr = runCatching { org.json.JSONArray(r) }.getOrElse { JSONObject(r).optJSONArray("items") ?: org.json.JSONArray() }
            (0 until arr.length()).map { arr.getJSONObject(it) } }.recoverCatching { Backend.fsList("projects/$pid/memory_items").map { it.put("id", it.optString("_id")) } }
            .onSuccess { list = it.sortedByDescending { o -> o.optLong("createdAt") } }.onFailure { err = it.message } }
    fun toast(t: String) = android.widget.Toast.makeText(ctx, t, android.widget.Toast.LENGTH_SHORT).show()
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(tr(R.string.s_59fda196), style = MaterialTheme.typography.titleMedium, color = Ink); Text(title, color = Muted, fontSize = 13.sp) }
            FilledTonalButton({ adding = true }) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr(R.string.s_b9508aa2)) } }
        Text(tr(R.string.s_2ffd320e), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        val total = list?.sumOf { it.optLong("rawSizeBytes") } ?: 0L
        if (list != null) { LinearProgressIndicator({ (total / (5f * 1024 * 1024)).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 12.dp), color = Ink, trackColor = Line)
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
    if (adding) MemoryAddDialog(preview, { adding = false }) { body -> adding = false; if (preview) return@MemoryAddDialog
        scope.launch { runCatching { Backend.call("/api/projects/$pid/memory", body) }.onSuccess { toast(tr(R.string.s_f553e839)); reload++ }.onFailure { toast(it.message ?: tr(R.string.s_4d3dea65)) } } }
    editing?.let { m -> var l by remember(m) { mutableStateOf(m.optString("label")) }; var sm by remember(m) { mutableStateOf(m.optString("summary")) }
        AlertDialog({ editing = null }, confirmButton = { TextButton({ editing = null; if (!preview) scope.launch { runCatching { Backend.fsPatch("projects/$pid/memory_items", m.optString("id").ifBlank { m.optString("_id") }, JSONObject().put("label", l.trim()).put("summary", sm.trim())) }
            .onSuccess { toast(tr(R.string.s_25389a38)); reload++ }.onFailure { toast(tr(R.string.s_2d3adfe6, it.message)) } } }, enabled = l.isNotBlank()) { Text(tr(R.string.s_871a087a)) } }, dismissButton = { TextButton({ editing = null }) { Text(tr(R.string.s_b9568e86)) } },
            title = { Text(tr(R.string.s_578edc8b)) }, text = { Column { OutlinedTextField(l, { l = it }, label = { Text(tr(R.string.s_6dc65880)) }, singleLine = true); OutlinedTextField(sm, { sm = it }, Modifier.padding(top = 8.dp), label = { Text(tr(R.string.s_c466d4a3)) }, minLines = 3) } }) }
    deleting?.let { m -> AlertDialog({ deleting = null }, confirmButton = { TextButton({ deleting = null; if (!preview) scope.launch { runCatching { Backend.fsDelete("projects/$pid/memory_items", m.optString("id").ifBlank { m.optString("_id") }) }
            .onSuccess { toast(tr(R.string.s_d4763383)); reload++ }.onFailure { toast(tr(R.string.s_a88b74b1)) } } }) { Text(tr(R.string.s_3b9854e1), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ deleting = null }) { Text(tr(R.string.s_b9568e86)) } }, title = { Text(tr(R.string.m_del_q, m.optString("label"))) }, text = { Text(tr(R.string.s_b31d8b49)) }) }
}

/** web ProjectMemoryManager add modal: tabs text / url / file → POST payload {type,label,content|url|fileData,mimeType,fileName,fileSize} */
@Composable fun MemoryAddDialog(preview: Boolean, dismiss: () -> Unit, submit: (JSONObject) -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf("text") }; var label by remember { mutableStateOf("") }; var text by remember { mutableStateOf("") }; var url by remember { mutableStateOf("") }
    var file by remember { mutableStateOf<JSONObject?>(null) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { u -> u ?: return@rememberLauncherForActivityResult
        runCatching { val cr = ctx.contentResolver; val b = cr.openInputStream(u)!!.use { it.readBytes() }
            val n = cr.query(u, null, null, null, null)?.use { c -> c.moveToFirst(); c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) } ?: "file"
            file = JSONObject().put("fileData", android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP)).put("mimeType", cr.getType(u) ?: "application/octet-stream").put("fileName", n).put("fileSize", b.size)
            if (label.isBlank()) label = n.substringBeforeLast('.') } }
    val ok = label.isNotBlank() && when (tab) { "text" -> text.isNotBlank(); "url" -> url.isNotBlank(); else -> file != null }
    AlertDialog(dismiss, confirmButton = { TextButton({ submit(JSONObject().put("type", tab).put("label", label.trim()).apply { when (tab) { "text" -> put("content", text); "url" -> put("url", url.trim()); else -> file!!.keys().forEach { k -> put(k, file!!.get(k)) } } }) }, enabled = ok) { Text(tr(R.string.s_b9508aa2)) } },
        dismissButton = { TextButton(dismiss) { Text(tr(R.string.s_b9568e86)) } }, title = { Text(tr(R.string.s_659a6677)) }, text = { Column {
            Row { listOf("text" to tr(R.string.s_ea433dcf), "url" to tr(R.string.s_30e9169b), "file" to tr(R.string.s_1e679e30)).forEach { (id, l) -> FilterChip(tab == id, { tab = id }, { Text(l) }, Modifier.padding(end = 6.dp)) } }
            OutlinedTextField(label, { label = it }, Modifier.padding(top = 8.dp), label = { Text(tr(R.string.s_c0c903b6)) }, singleLine = true)
            when (tab) { "text" -> OutlinedTextField(text, { text = it }, Modifier.padding(top = 8.dp), label = { Text(tr(R.string.s_09cff955)) }, minLines = 4)
                "url" -> OutlinedTextField(url, { url = it }, Modifier.padding(top = 8.dp), label = { Text(tr(R.string.s_615e66bc)) }, singleLine = true)
                else -> OutlinedButton({ pick.launch(arrayOf("*/*")) }, Modifier.padding(top = 8.dp)) { Text(file?.optString("fileName") ?: tr(R.string.s_5bae1e23)) } } } })
}


/** Mirrors server FEATURE_MIN_TIER (android-steer): Agent/Ad/Bot Pro+, Developer Core+, Creatively/Source Lite+. */
val STUDIO_MIN_TIER = mapOf("agent" to 3, "ad" to 3, "bot" to 3, "dev" to 2, "creative" to 1, "source" to 1, "learn" to 4)

@Composable fun StudioGate(name: String, need: Int) = Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
    Icon(Icons.Outlined.Lock, null, tint = Ink, modifier = Modifier.size(36.dp))
    Text(name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp))
    Text(if (Lang.en) "Available from ${TIER_NAME[need]}" else "متاح من ${TIER_NAME[need]}", color = Muted, modifier = Modifier.padding(top = 6.dp))
    Button({ PayGate.show = true }, Modifier.padding(top = 18.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "Upgrade to ${TIER_NAME[need]}" else "ترقية إلى ${TIER_NAME[need]}") }
}

val BUILD_NAME get() = if (Lang.en) "Naje Build" else "ناجي بيلد"

/** Two-way switch inside Naje Build: missions (agent) vs. code (developer). Plan locks still apply per side. */
@Composable fun BuildSwitch(cur: String, pick: (String) -> Unit) {
    val view = rememberView()
    Row(Modifier.padding(end = 8.dp).field(12.dp).padding(3.dp)) {
        listOf("agent" to (if (Lang.en) "Build" else "بناء"), "dev" to (if (Lang.en) "Code" else "كود")).forEach { (id, label) -> val on = cur == id
            Text(label, color = if (on) Ink else Muted, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.selectPulse(on, Ink).then(if (on) Modifier.tile(10.dp, lift = 0.dp) else Modifier).clip(RoundedCornerShape(10.dp))
                    .clickable { if (!on) { Haptic.segment(view); pick(id) } }.padding(horizontal = 12.dp, vertical = 6.dp)) } }
}


/** §E2 Naje Build header: live surface at /naje-build, HTTPS *.qelva.site publish, plan-first + cost. */
@Composable fun BuildChrome(preview: Boolean, code: Boolean) {
    var project by remember { mutableStateOf(if (Lang.en) "My project" else "مشروعي") }
    var planFirst by remember { mutableStateOf(true) }
    var art by remember { mutableStateOf(if (code) "code" else "site") }
    var slug by remember { mutableStateOf(if (preview) "demo" else "app") }
    val liveSurface = BuildConfig.API_BASE.trimEnd('/') + "/naje-build"
    val publishUrl = "https://${slug.ifBlank { "app" }.lowercase().replace(Regex("[^a-z0-9-]"), "-").trim('-').ifBlank { "app" }}.qelva.site"
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Group).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(project, color = Ink, fontSize = 13.sp, maxLines = 1); Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp), tint = Muted) }
            if (Caps.build || preview) Text(if (Lang.en) "Live" else "مباشر", Modifier.clip(RoundedCornerShape(14.dp)).background(Ink.copy(alpha = .08f)).padding(horizontal = 10.dp, vertical = 8.dp), color = Ink, fontSize = 12.sp)
            listOf("site" to (if (Lang.en) "Site" else "موقع"), "design" to (if (Lang.en) "Design" else "تصميم"), "code" to (if (Lang.en) "Code" else "كود"), "new" to "+").forEach { (id, l) ->
                val on = art == id
                Text(l, Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Ink else Field).clickable { if (id == "new") art = "site" else art = id }
                    .padding(horizontal = 12.dp, vertical = 8.dp), color = if (on) Paper else Ink, fontSize = 13.sp) }
        }
        val ctx = androidx.compose.ui.platform.LocalContext.current
        // Open the live Naje Build surface (web studio) in the browser — same origin as API_BASE.
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(Group).clickable {
            runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(liveSurface))) }
        }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.OpenInNew, null, Modifier.size(16.dp), tint = Muted); Spacer(Modifier.width(8.dp))
            Text(if (Lang.en) "Open Naje Build" else "افتح ناجي بيلد", Modifier.weight(1f), color = Ink, fontSize = 13.sp, maxLines = 1)
            Text("/naje-build", color = Muted, fontSize = 11.sp) }
        // HTTPS publish on *.qelva.site (wildcard cert live).
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(Group).clickable {
            runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(publishUrl))) }
        }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Language, null, Modifier.size(16.dp), tint = Muted); Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(if (Lang.en) "Published site" else "الموقع المنشور", color = Muted, fontSize = 11.sp)
                Text(publishUrl.removePrefix("https://"), color = Ink, fontSize = 13.sp, maxLines = 1)
            }
            IconButton({ copySensitive(ctx, "link", publishUrl) }, Modifier.size(32.dp)) { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp), tint = Muted) } }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clip(RoundedCornerShape(14.dp)).background(if (planFirst) Ink else Field).clickable { planFirst = !planFirst }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Checkbox(planFirst, { planFirst = it }, Modifier.size(18.dp), colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = if (planFirst) Paper else Ink, uncheckedColor = Ink, checkmarkColor = Ink))
                Spacer(Modifier.width(6.dp)); Text(if (Lang.en) "Plan first" else "خطة أولاً", color = if (planFirst) Paper else Ink, fontSize = 13.sp) }
            Text(if (Lang.en) "2 pts" else "٢ نقطة", Modifier.clip(RoundedCornerShape(14.dp)).background(Field).padding(horizontal = 12.dp, vertical = 8.dp), color = Muted, fontSize = 13.sp)
            Text("HTTPS", Modifier.clip(RoundedCornerShape(14.dp)).background(Field).padding(horizontal = 12.dp, vertical = 8.dp), color = Muted, fontSize = 12.sp) }
        // DETAILS #260 — plan card: steps, price range, hard cap before spending
        if (planFirst) Column(Modifier.fillMaxWidth().padding(top = 10.dp).tile(14.dp).padding(14.dp)) {
            Text(if (Lang.en) "Plan before spend" else "خطة قبل الصرف", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            listOf(
                if (Lang.en) "1. Scope the mission" else "١. حدّد المهمة",
                if (Lang.en) "2. Price each step" else "٢. سعّر كل خطوة",
                if (Lang.en) "3. Cap spend, then run" else "٣. ضع سقفاً، بعدين نفّذ",
            ).forEach { Text(it, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (Lang.en) "Est. 2–14 pts" else "تقدير ٢–١٤ نقطة", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(if (Lang.en) "Hard cap: ask first" else "سقف: اسأل أولاً", color = Muted, fontSize = 12.sp)
            }
        }
    }
}
