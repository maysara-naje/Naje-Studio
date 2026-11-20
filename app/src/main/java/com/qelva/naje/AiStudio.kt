package com.qelva.naje

import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Psychology

/** AI-Studio web look (naje-ui-ref/SPEC.md). Every value here is measured from the web build at 390×844; dark values follow the web's dark: classes. */
object W {
    // Default site theme (`:root` / `.dark` / violet) from aistudio-naje-ai-6 src/index.css — not the noir pair.
    val canvas @Composable get() = if (IsDark) Color(0xFF100E0C) else Color.White
    val elevated @Composable get() = if (IsDark) Color(0xFF1C1916) else Color(0xFFF8F8FA)
    val card @Composable get() = if (IsDark) Color(0xFF28241F) else Color(0xFFF4F4F7)
    val zinc50 @Composable get() = if (IsDark) Color(0xFF1C1916) else Color(0xFFFAFAFA)
    val zinc100 @Composable get() = if (IsDark) Color(0xFF28241F) else Color(0xFFF4F4F5)
    val line @Composable get() = if (IsDark) Color(0xFF3D362E) else Color(0xFFE4E4E7)
    val line90 @Composable get() = line.copy(alpha = .9f)
    val line80 @Composable get() = line.copy(alpha = .8f)
    val zinc300 @Composable get() = if (IsDark) Color(0xFFE6DCCB) else Color(0xFFD4D4D8)
    val muted @Composable get() = if (IsDark) Color(0xFFCBBFAE) else Color(0xFF71717A)
    val icon @Composable get() = if (IsDark) Color(0xFFD5C8B6) else Color(0xFF52525B)
    val zinc700 @Composable get() = if (IsDark) Color(0xFFE6DCCB) else Color(0xFF3F3F46)
    val row @Composable get() = if (IsDark) Color(0xFFE6DCCB) else Color(0xFF4B4B55)
    val zinc800 @Composable get() = if (IsDark) Color(0xFFF6F1E8) else Color(0xFF27272A)
    val ink @Composable get() = if (IsDark) Color(0xFFF6F1E8) else Color(0xFF18181B)
    val reply @Composable get() = if (IsDark) Color(0xFFF6F1E8) else Color(0xFF141413)
    /** Raised surface (bubbles, + button): white / elevated charcoal. */
    val surface @Composable get() = if (IsDark) Color(0xFF1C1916) else Color.White
    val inverse @Composable get() = if (IsDark) Color(0xFF100E0C) else Color.White
    val live = Color(0xFF2563EB)
    val amber = Color(0xFFF59E0B)
    val amber700 @Composable get() = if (IsDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    val rose @Composable get() = if (IsDark) Color(0xFFFB7185) else Color(0xFFE11D48)
    val rose500 = Color(0xFFF43F5E)
    val terracotta = Color(0xFFD96548)
    val emerald = Color(0xFF10B981)
}

/** 30dp web action button (radius 8, pad 6, 18dp lucide glyph #52525B). */
@Composable fun WIconBtn(icon: ImageVector, desc: String, size: Dp = 30.dp, glyph: Dp = 18.dp, tint: Color = W.icon, active: Boolean = false, onClick: () -> Unit) =
    Box(Modifier.size(size).clip(RoundedCornerShape(8.dp)).background(if (active) W.icon.copy(alpha = .15f) else Color.Transparent).clickable(onClick = onClick)
        .semantics { role = Role.Button; contentDescription = desc }, contentAlignment = Alignment.Center) { Icon(icon, desc, Modifier.size(glyph), tint = tint) }


// ───────────────────────── Home ─────────────────────────
private data class WStarter(val ar: String, val en: String, val shortAr: String, val shortEn: String, val pAr: String, val pEn: String, val icon: ImageVector, val direct: Boolean = false)
private val W_STARTERS get() = listOf(
    // AI Studio v7 TextChatPanel PROMPT_STARTERS (7): every chip inserts its prompt into the box (no direct submit).
    WStarter("حلل شخصيتي...", "Analyze my personality...", "حلل شخصيتي", "Analyze personality", "حلل شخصيتي", "Analyze my personality", LuNajePerson),
    WStarter("صمّم محاكاة تفاعلية ثلاثية الأبعاد لـ...", "Build an interactive 3D simulation of...", "محاكاة 3D حية", "Live 3D Scene", "صمّم محاكاة تفاعلية ثلاثية الأبعاد (3D) توضّح ", "Build an interactive 3D simulation explaining ", LuBox),
    WStarter("اشرح بالصور الحقيقية والمخططات...", "Explain with real photos & diagrams...", "شرح بصور ومخطط", "Visual Guide", "اشرح لي بعمق مدعوماً بصور حقيقية ومخطط توضيحي ومصادر عن ", "Explain in depth with real photos, visual diagrams, and sources about ", LuGlobe),
    WStarter("حوّل هذه الفكرة إلى مختبر تفاعلي...", "Turn this idea into a live interactive lab...", "مختبر تفاعلي", "Interactive Lab", "حوّل هذا المفهوم إلى مختبر تفاعلي حي بالمعادلات والتجربة المباشرة: ", "Turn this concept into a live interactive lab with formulas and real-time experiments: ", LuFlaskConical),
    WStarter("عالج، قص، أو حلّل أي ملف مرفق...", "Process, edit, or analyze any file...", "معالجة صورة وملف", "File & Image Tool", "ابنِ لي أداة تفاعلية حية لمعالجة الصورة أو الملف المرفق وتنفيذ: ", "Build a live interactive tool to process my attached image or file and: ", LuSlidersVertical),
    WStarter("ابتكر لعبة ذكية بقوانين حقيقية...", "Create a playable game with real rules...", "لعبة بقوانين حقيقية", "Playable Game", "ابتكر لعبة تفاعلية حقيقية كاملة القواعد وسلسة على الجوال عن ", "Create a complete, mobile-friendly playable game with real rules about ", LuGamepad2),
    WStarter("فاجئني بفكرة عشوائية وبنية حية...", "Surprise me with an open interactive build...", "فاجئني بفكرة ذكية", "Surprise Build", "اختر فكرة علمية أو هندسية أو إبداعية غير متوقعة وقدّمها بأقوى مزيج من الشرح الذكي والصور والمخطط والبيئة التفاعلية الحية.", "Pick a surprising scientific, engineering, or creative idea and showcase it with crisp prose, real visuals, diagrams, and a live interactive stage.", LuCompass))
private val PHRASES_AR = listOf("كيف يمكنني مساعدتك اليوم؟", "أنا جاهز لمساعدتك في صياغة أفكارك ومشاريعك.", "بماذا ترغب أن نبدأ محادثتنا؟", "اطرح سؤالاً، صغ محتوى، أو استكشف حلاً جديداً.", "معك خطوة بخطوة للوصول إلى أفضل نتيجة.", "جاهز للإجابة والتحليل والكتابة الإبداعية.")
private val PHRASES_EN = listOf("How can I help you today?", "Ready to bring your ideas and projects to life.", "What would you like to start with?", "Ask a question, write content, or explore solutions.", "Here with you every step of the way.")

fun webGreeting(hour: Int) = when (hour) { in 4..11 -> if (Lang.en) "Good morning" else "صباح الخير"; in 12..16 -> if (Lang.en) "Good afternoon" else "طاب يومك"
    in 17..21 -> if (Lang.en) "Good evening" else "مساء الخير"; else -> if (Lang.en) "Good night" else "طابت ليلتك" }

/** web TextChatPanel welcome: serif greeting + rotating subline + six centred starter chips with icon tiles. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AiWelcome(modifier: Modifier, name: String, pick: (String) -> Unit, sendNow: (String) -> Unit = pick, typing: Boolean = false) {
    val still = androidx.compose.ui.platform.LocalInspectionMode.current || PreviewFlags.screen != null
    val hour = remember { if (PreviewFlags.hour >= 0) PreviewFlags.hour else java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val phrases = if (Lang.en) PHRASES_EN else PHRASES_AR
    var pi by remember { mutableIntStateOf(if (still) 4 else 0) }
    LaunchedEffect(still) { if (!still) while (true) { kotlinx.coroutines.delay(4200); pi = (pi + 1) % phrases.size } }
    BoxWithConstraints(modifier.clipToBounds().fillMaxWidth()) {
    val room = if (maxHeight == Dp.Infinity) 520.dp else maxHeight
    androidx.compose.animation.AnimatedContent(typing, transitionSpec = {
        (androidx.compose.animation.fadeIn(tween(220)) + androidx.compose.animation.slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 3 }) togetherWith
            (androidx.compose.animation.fadeOut(tween(160)) + androidx.compose.animation.slideOutVertically(tween(200)) { -it / 4 })
    }, label = "pairs") { typingNow ->
    if (typingNow) Column(Modifier.fillMaxWidth().heightIn(min = room).padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
        W_STARTERS.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { s -> Box(Modifier.weight(1f)) { StarterChip(if (Lang.en) s.shortEn else s.shortAr, s.icon, ghost = true, fill = true) { val p = if (Lang.en) s.pEn else s.pAr; if (s.direct) sendNow(p) else pick(p) } } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    else Column(Modifier.fillMaxWidth().heightIn(min = room).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(webGreeting(hour) + (if (Lang.en) ", " else "، ") + name, color = W.ink, fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
            fontSize = 24.sp, lineHeight = 34.sp, letterSpacing = 0.sp, textAlign = TextAlign.Center)
        // Live line (round 2): if the server is running a mission for this user, show what Naje is actually doing now
        // (mission title + the running step, from autonoma_missions). Only when nothing runs do the capability phrases rotate.
        var now by remember { mutableStateOf<String?>(if (PreviewFlags.sub == "now") (if (Lang.en) "Working on: Perfume landing page · step 2 of 3 · Generating product images" else "عم يشتغل على: صفحة هبوط للعطر · خطوة ٢ من ٣ · توليد صور المنتج") else null) }
        LaunchedEffect(Unit) { if (PreviewFlags.screen == null) while (true) {
            val uid = Backend.uid
            if (uid != null) runCatching { Backend.fsQuery("autonoma_missions", mapOf("ownerId" to uid), 20) }.onSuccess { all ->
                val m = all.filter { it.optString("status") == "executing" && System.currentTimeMillis() - it.optLong("updatedAt") < 45 * 60 * 1000 }.maxByOrNull { it.optLong("updatedAt") }
                now = m?.let { r -> val st = r.optJSONArray("steps") ?: org.json.JSONArray(); val n = st.length()
                    val i = (0 until n).firstOrNull { st.getJSONObject(it).optString("status") == "running" }
                    val title = r.optString("missionTitle").ifBlank { r.optString("title") }.take(48)
                    val step = i?.let { st.getJSONObject(it).optString("title").take(48) }.orEmpty()
                    buildString { append(if (Lang.en) "Working on: " else "عم يشتغل على: "); append(title)
                        if (i != null) { append(if (Lang.en) " · step ${i + 1} of $n" else " · خطوة ${i + 1} من $n"); if (step.isNotBlank()) append(" · $step") } } } }
            kotlinx.coroutines.delay(8000) } }
        if (now != null) Row(Modifier.padding(top = 10.dp).clip(CircleShape).background(W.zinc100).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val pulse by rememberInfiniteTransition(label = "now").animateFloat(.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dot")
            Box(Modifier.size(6.dp).graphicsLayer { alpha = if (still) 1f else pulse }.clip(CircleShape).background(W.ink)); Spacer(Modifier.width(8.dp))
            Text(now!!, color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        else Box(Modifier.padding(top = 8.dp).height(28.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedContent(pi, transitionSpec = {
                (androidx.compose.animation.fadeIn(tween(300)) + androidx.compose.animation.slideInVertically(tween(300, easing = FastOutSlowInEasing)) { 7 }) togetherWith
                    (androidx.compose.animation.fadeOut(tween(300)) + androidx.compose.animation.slideOutVertically(tween(300)) { -7 }) }, label = "phrase") { i ->
                Text(phrases[i % phrases.size], color = W.icon, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp, textAlign = TextAlign.Center) } }
        Spacer(Modifier.height(24.dp))
        FlowRow(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            W_STARTERS.forEach { s -> StarterChip(if (Lang.en) s.shortEn else s.shortAr, s.icon) { val p = if (Lang.en) s.pEn else s.pAr; if (s.direct) sendNow(p) else pick(p) } } }
        Spacer(Modifier.height(16.dp))
    }
    }
    }
}

/** Website TextChatPanel starter: rounded-xl #f8f8fa chip with a 24dp bordered icon tile. */
@Composable internal fun StarterChip(label: String, icon: ImageVector, ghost: Boolean = false, fill: Boolean = false, onClick: () -> Unit) =
    Row(Modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier).pressScale(.965f).then(if (ghost) Modifier.clip(RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Color.Transparent).border(1.dp, W.line.copy(alpha = .45f), RoundedCornerShape(14.dp)) else Modifier.najeGlass(14.dp, 6.dp)).clickable(onClick = onClick).height(40.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(if (IsDark) Color(0xE618181B) else Color.White)
            .border(1.dp, if (IsDark) Color(0xCC3F3F46) else Color(0xCCE4E4E7), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(14.dp), tint = W.zinc800) }
        Spacer(Modifier.width(8.dp))
        Text(label, color = W.zinc700, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }

/** Website ChatModeSwitcherPills (TextChatPanel): zinc-900 active / #f4f4f7 idle pills above the home composer. */
val W_MODES get() = listOf(
    "text" to (if (Lang.en) "Text Chat" else "دردشة نصوص"),
    "ui" to (if (Lang.en) "Build Web UI" else "بناء المواقع والتطبيقات"),
    "image" to (if (Lang.en) "Create Images" else "توليد صور"),
    "video" to (if (Lang.en) "Generate Video" else "توليد فيديو"),
    "studio:cv" to (if (Lang.en) "Resume / CV" else "بناء سيرة ذاتية"),
    "voice" to (if (Lang.en) "Voice Studio" else "استوديو الصوت"),
    "studio:dev" to (if (Lang.en) "Naje Developer" else "ناجي المطور"),
    "document" to (if (Lang.en) "Documents" else "مستندات وعروض"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ModeTabs(current: String, paired: Boolean = false, onPick: (String) -> Unit) {
    val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    @Composable fun chip(id: String, label: String, mod: Modifier = Modifier) {
        val on = id == current || (id == "text" && current == "general")
        val icon = when (id) {
            "text" -> LuMessageSquare; "ui" -> LuLayoutGrid; "image" -> LuImage; "video" -> LuFilm
            "studio:cv", "document" -> LuFileText; "voice" -> LuMic; "studio:dev" -> LuCode2; else -> LuMessageSquare
        }
        Row(mod.pressScale(.965f).height(32.dp).clip(RoundedCornerShape(12.dp))
            .background(if (on) W.ink else if (IsDark) Color(0xFF14161F) else Color(0xFFF4F4F7))
            .border(1.dp, if (on) androidx.compose.ui.graphics.Color.Transparent else W.line.copy(alpha = .9f), RoundedCornerShape(12.dp))
            .clickable { hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove); onPick(id) }
            .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(14.dp), tint = if (on) W.inverse else W.zinc700)
            Spacer(Modifier.width(6.dp))
            Text(label, color = if (on) W.inverse else W.zinc700, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
        }
    }
    if (paired) Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        W_MODES.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { (id, label) -> chip(id, label, Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        } }
    } else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        W_MODES.forEach { (id, label) -> chip(id, label) }
    }
}

// ───────────────────────── Thinking ─────────────────────────
/** web thinking row: «جارٍ التفكير» with a sweeping shimmer, a chevron, and the terracotta serif dots at the far end. */
@Composable fun AiThinking(label: String, modifier: Modifier = Modifier) {
    val still = LocalStill.current
    val t = rememberInfiniteTransition(label = "shim")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "x")
    val dots by t.animateFloat(0f, 3f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "d")
    val base = W.muted; val hi = W.ink
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        val p = if (still) .5f else x
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, style = TextStyle(brush = Brush.linearGradient(listOf(base, hi, base), start = Offset(p * 300f - 120f, 0f), end = Offset(p * 300f + 120f, 0f))),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Icon(LuChevronLeft.takeIf { !Lang.en } ?: LuChevronRight, null, Modifier.padding(start = 4.dp).size(16.dp), tint = W.muted)
        Spacer(Modifier.weight(1f))
        val n = if (still) 3 else dots.toInt() + 1
        Text(".".repeat(n).padEnd(3, ' '), color = W.terracotta, fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 1.8.sp)
    }
}

// ───────────────────────── Message ⋮ menu ─────────────────────────
@Composable private fun MenuRow(icon: @Composable () -> Unit, label: String, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        icon(); Spacer(Modifier.width(14.dp))
        Text(label, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp, modifier = Modifier.weight(1f))
        trailing?.invoke() }

fun fmtPts(v: Double): String = "%.2f".format(java.util.Locale.US, v)

/** web MessageBubble 3-dots menu: w256, white, border zinc-200/90, radius 16, shadow-2xl, py-8. */
@Composable fun MsgMoreMenu(open: Boolean, dismiss: () -> Unit, onBranch: (() -> Unit)?, onRetry: (() -> Unit)?, onSearch: (() -> Unit)?, cost: Double?, balance: Double?, tokensIn: Int?, tokensOut: Int?, fav: Boolean?, onFav: () -> Unit, extra: List<Triple<ImageVector, String, () -> Unit>> = emptyList()) {
    if (!open) return
    val ptsWord = if (Lang.en) "pts" else "نقطة"
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(150, easing = FastOutSlowInEasing)) }
    Popup(alignment = Alignment.TopStart, offset = androidx.compose.ui.unit.IntOffset(0, with(androidx.compose.ui.platform.LocalDensity.current) { 34.dp.roundToPx() }), onDismissRequest = dismiss, properties = PopupProperties(focusable = true)) {
        var showCost by remember { mutableStateOf(PreviewFlags.screen == "msgcost") }
        Column(Modifier.graphicsLayer { alpha = anim.value; scaleX = .96f + .04f * anim.value; scaleY = .96f + .04f * anim.value; transformOrigin = TransformOrigin(if (Lang.en) 0f else 1f, 0f) }.padding(4.dp).width(256.dp).shadow(24.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x40000000), spotColor = Color(0x40000000))
            .clip(RoundedCornerShape(16.dp)).background(if (IsDark) Color(0xFF18191E) else Color.White).border(1.dp, W.line90, RoundedCornerShape(16.dp)).padding(vertical = 8.dp)) {
            val ic = W.ink
            onBranch?.let { b -> MenuRow({ Icon(LuBranch, null, Modifier.size(20.dp), tint = ic) }, if (Lang.en) "Start new chat from this message" else "بدء دردشة جديدة من هذه الرسالة") { dismiss(); b() }
                Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(1.dp).background(W.line80)) }
            onRetry?.let { r -> MenuRow({ Icon(LuRefreshCw, null, Modifier.size(20.dp), tint = ic) }, if (Lang.en) "Try again" else "إعادة المحاولة") { dismiss(); r() } }
            onSearch?.let { s -> MenuRow({ Icon(LuGlobe, null, Modifier.size(20.dp), tint = ic) }, if (Lang.en) "Search the web" else "البحث في الويب") { dismiss(); s() } }
            val costTxt = cost?.let { "${fmtPts(it)} $ptsWord" } ?: "—"
            MenuRow({ Image(painterResource(R.drawable.naje_coins), null, Modifier.size(20.dp)) }, if (Lang.en) "Message cost" else "تكلفة الرسالة", trailing = {
                Text(costTxt, Modifier.clip(RoundedCornerShape(8.dp)).background(W.amber.copy(alpha = .15f)).border(1.dp, W.amber.copy(alpha = .25f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                    color = W.amber700, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1) }) { showCost = !showCost }
            androidx.compose.animation.AnimatedVisibility(showCost) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(W.zinc50).border(1.dp, W.line80, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row { Text(if (Lang.en) "Message cost" else "تكلفة الرسالة", Modifier.weight(1f), color = W.zinc800, fontSize = 12.sp, fontWeight = FontWeight.Bold); Text(costTxt, color = W.zinc800, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    if (tokensIn != null || tokensOut != null) { Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .7f)))
                        Text((if (Lang.en) "Inputs: " else "المدخلات: ") + (tokensIn ?: 0), color = W.icon, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text((if (Lang.en) "Outputs: " else "المخرجات: ") + (tokensOut ?: 0), color = W.icon, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                } }
            if (fav != null) MenuRow({ if (fav) Icon(LuStar, null, Modifier.size(20.dp), tint = W.amber) else Icon(LuStar, null, Modifier.size(20.dp), tint = ic) },
                if (fav) (if (Lang.en) "Remove from favorites" else "إزالة من المفضلة") else (if (Lang.en) "Save to favorites" else "حفظ في المفضلة")) { dismiss(); onFav() }
            extra.forEach { (i, l, go) -> MenuRow({ Icon(i, null, Modifier.size(20.dp), tint = ic) }, l) { dismiss(); go() } }
        }
    }
}

// ───────────────────────── Conversation sheet ─────────────────────────
/** Current text chat, published by WebChatScreen so the header ⋮ can act on it. */
object CurrentChat { var id by mutableStateOf<String?>(null); var title by mutableStateOf(""); var pinned by mutableStateOf(false); var transcript = "" }

/** web ChatOptionsMenu: bottom sheet, top radius 24, drag handle 40×4, rows h36 r12 12sp/600, rose delete. */
@Composable fun ConversationSheet(preview: Boolean, onNew: () -> Unit, dismiss: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val id = CurrentChat.id; val title = CurrentChat.title.ifBlank { if (Lang.en) "New chat" else "محادثة جديدة" }
    var mode by remember { mutableStateOf(if (preview && PreviewFlags.sub == "rename") "rename" else "menu") }
    var name by remember { mutableStateOf(title) }
    var projects by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    fun run(block: suspend () -> Unit) { scope.launch { runCatching { if (!preview && id != null) block() }; dismiss() } }
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(180, easing = LinearOutSlowInEasing)) }
    androidx.compose.ui.window.Dialog(dismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .4f * shown.value)).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = dismiss), contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.fillMaxWidth().graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 20f * density; scaleX = .96f + .04f * shown.value; scaleY = .96f + .04f * shown.value }.shadow(24.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(if (IsDark) Color(0xFF18191E) else Color.White).border(1.dp, W.line80, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}.navigationBarsPadding().imePadding().padding(8.dp)) {
                Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(40.dp, 4.dp).clip(CircleShape).background(W.zinc300)) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    WIconBtn(LuX, if (Lang.en) "Close" else "إغلاق", 28.dp, 16.dp, W.muted, onClick = dismiss) }
                Box(Modifier.fillMaxWidth().height(1.dp).background(W.zinc100))
                Spacer(Modifier.height(6.dp))
                @Composable fun row(i: ImageVector, l: String, color: Color = W.zinc700, tint: Color = W.icon, go: () -> Unit) =
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = go).height(38.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(i, null, Modifier.size(16.dp), tint = tint); Spacer(Modifier.width(10.dp)); Text(l, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                when (mode) {
                    "menu" -> {
                        row(LuShare2, if (Lang.en) "Share" else "مشاركة") { dismiss(); runCatching { ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, CurrentChat.transcript.ifBlank { title }), null)) } }
                        row(LuPencil, if (Lang.en) "Rename" else "إعادة تسمية") { mode = "rename" }
                        row(LuPin, if (CurrentChat.pinned) (if (Lang.en) "Unpin" else "إلغاء التثبيت") else (if (Lang.en) "Pin" else "تثبيت")) { run { Backend.fsPatch("chats", id!!, org.json.JSONObject().put("isPinned", !CurrentChat.pinned)); CurrentChat.pinned = !CurrentChat.pinned } }
                        row(Icons.Outlined.Psychology, if (Lang.en) "Memory" else "الذاكرة") { mode = "memory" }
                        row(LuFolderPlus, if (Lang.en) "Add to project" else "إضافة إلى مشروع") { mode = "move"; scope.launch { projects = runCatching { if (preview) emptyList() else Backend.fsQuery("projects", mapOf("ownerId" to (Backend.uid ?: ""))) }.getOrDefault(emptyList()) } }
                        row(LuHouse, if (Lang.en) "Add to home screen" else "إضافة إلى الشاشة الرئيسية") { dismiss(); pinShortcut(ctx, id, title) }
                        Box(Modifier.padding(vertical = 6.dp, horizontal = 8.dp).fillMaxWidth().height(1.dp).background(W.zinc100))
                        row(LuTrash2, if (Lang.en) "Delete" else "حذف", W.rose, W.rose500) { mode = "delete" }
                    }
                    "rename" -> Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp), textStyle = TextStyle(fontSize = 13.sp, color = W.ink))
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WPill(if (Lang.en) "Save" else "حفظ", primary = true, Modifier.weight(1f)) { val n = name.trim(); if (n.isNotEmpty()) run { Backend.fsPatch("chats", id!!, org.json.JSONObject().put("title", n)); CurrentChat.title = n } }
                            WPill(if (Lang.en) "Cancel" else "إلغاء", primary = false, Modifier.weight(1f)) { mode = "menu" } } }
                    "move" -> Column { if (projects.isEmpty()) Text(if (Lang.en) "No projects yet." else "لا توجد مشاريع بعد.", Modifier.padding(14.dp), color = W.muted, fontSize = 12.sp)
                        projects.forEach { p -> row(LuFolder, p.optString("name")) { run { Backend.fsPatch("chats", id!!, org.json.JSONObject().put("projectId", p.optString("_id"))) } } } }
                    "memory" -> Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp).heightIn(max = 460.dp)) { ChatMemoryPanel() }
                    "delete" -> Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text(if (Lang.en) "Delete this chat and its messages?" else "حذف هذه المحادثة ورسائلها؟", color = W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WPill(if (Lang.en) "Delete" else "حذف", primary = true, Modifier.weight(1f), danger = true) { if (id != null && !preview) PendingChatDelete.schedule(id, title, kotlinx.coroutines.MainScope(), ctx.applicationContext) { }; dismiss(); onNew() }
                            WPill(if (Lang.en) "Cancel" else "إلغاء", primary = false, Modifier.weight(1f)) { mode = "menu" } } }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable fun WPill(label: String, primary: Boolean, modifier: Modifier = Modifier, danger: Boolean = false, onClick: () -> Unit) =
    Box(modifier.height(36.dp).clip(RoundedCornerShape(12.dp)).background(when { danger -> W.rose; primary -> W.ink; else -> W.zinc100 }).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = if (primary || danger) (if (danger) Color.White else W.inverse) else W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold) }

private fun pinShortcut(ctx: android.content.Context, id: String?, title: String) = runCatching {
    val sm = ctx.getSystemService(android.content.pm.ShortcutManager::class.java) ?: return@runCatching
    if (!sm.isRequestPinShortcutSupported) return@runCatching
    val i = android.content.Intent(ctx, MainActivity::class.java).setAction(android.content.Intent.ACTION_VIEW).putExtra("naje_link", "/chat?chat=" + (id ?: ""))
    sm.requestPinShortcut(android.content.pm.ShortcutInfo.Builder(ctx, "chat_" + (id ?: "new")).setShortLabel(title.take(24)).setIcon(android.graphics.drawable.Icon.createWithResource(ctx, R.mipmap.ic_launcher)).setIntent(i).build(), null)
}

// ───────────────────────── Drawer ─────────────────────────
@Composable fun WDrawerRow(icon: @Composable () -> Unit, label: String, selected: Boolean = false, bold: Boolean = false, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (selected) W.zinc100 else Color.Transparent).clickable(onClick = onClick).heightIn(min = 38.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        icon(); Spacer(Modifier.width(10.dp)); Text(label, color = if (bold) W.ink else W.row, fontSize = 12.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium, maxLines = 1) }

@Composable fun WDrawerIcon(i: ImageVector, tint: Color = W.icon) = Icon(i, null, Modifier.size(16.dp), tint = tint)

@Composable fun WStudioTile(i: ImageVector, brand: Color) = Box(Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(brand.copy(alpha = .1f)).border(1.dp, brand.copy(alpha = .2f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
    Icon(i, null, Modifier.size(14.dp), tint = brand) }

@Composable fun WSection(label: String) = Text(label, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), color = W.icon, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 16.5.sp)
@Composable fun WHair() = Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .6f)))

/** Drawer profile card: h48, r12, border zinc-200/80; 28dp avatar r8 + emerald dot; name 12/700; email 10 · balance mono 10/600. */
@Composable fun WProfileCard(preview: Boolean, open: Boolean = true, onClick: () -> Unit) {
    val u = Backend.auth?.currentUser
    val name = if (preview) "Mahmoud" else (u?.displayName?.takeIf { it.isNotBlank() } ?: u?.email?.substringBefore("@") ?: tr(R.string.s_c0f5269a))
    val email = if (preview) "mahmud@example.com" else (u?.email ?: "")
    // Metering v3: the live balance lives only here. One fetch when the drawer opens, then a 3 s poll while it stays open.
    val bal: Double? = if (preview) (LiveBalance.value ?: 9880.0) else LiveBalance.value
    LaunchedEffect(open) { if (!preview && open) { while (true) { LiveBalance.refresh(); kotlinx.coroutines.delay(3000) } } }
    Row(Modifier.fillMaxWidth().najeGlass(16.dp, 6.dp).clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box { Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF27272A)), contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            Box(Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).size(8.dp).clip(CircleShape).background(Color.White).padding(1.dp).clip(CircleShape).background(W.emerald)) }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(name, color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 16.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(email, Modifier.weight(1f, fill = false), color = W.icon, fontSize = 10.sp, maxLines = 1, lineHeight = 12.5.sp, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                bal?.let { b -> Text(" · ", color = W.muted, fontSize = 10.sp); Image(painterResource(R.drawable.naje_coins), null, Modifier.size(12.dp, 9.dp)); Spacer(Modifier.width(3.dp))
                    Text(LiveBalance.text(b) + (if (Lang.en) " pts" else " ن"), color = W.zinc700, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, maxLines = 1) } } }
        Icon(if (Lang.en) LuChevronRight else LuChevronLeft, null, Modifier.size(14.dp), tint = W.muted)
    }
}

@Composable fun WPrimaryButton(label: String, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().height(40.dp).pressScale(.98f).clip(RoundedCornerShape(12.dp)).background(if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B)).clickable(onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(LuPlus, null, Modifier.size(16.dp), tint = W.inverse); Spacer(Modifier.width(8.dp)); Text(label, color = W.inverse, fontSize = 12.sp, fontWeight = FontWeight.Bold) }

/** Drawer recent-chat row (web Dashboard sidebar): h36 r8, 22dp type tile (brand tint), amber pin, title 12/600 #18181B. Long-press = chat actions. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun WChatRow(title: String, type: String, pinned: Boolean, onOpen: () -> Unit, onMenu: () -> Unit) {
    val (ic, c) = when (type) { "image" -> LuImage to Color(0xFFDB2777); "video" -> LuFilm to Color(0xFF7C3AED); "ui" -> LuMonitor to Color(0xFF059669)
        "voice" -> LuMic to Color(0xFFEA580C); "document" -> LuFileText to Color(0xFF0891B2); "text", "general" -> LuSparkles to Color(0xFF2563EB); "brand" -> LuPalette to Color(0xFFC2410C); else -> LuLayoutGrid to W.icon }
    val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = onOpen, onLongClick = { hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onMenu() })
        .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(c.copy(alpha = .1f)).border(1.dp, c.copy(alpha = .2f), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) { Icon(ic, null, Modifier.size(14.dp), tint = c) }
        Spacer(Modifier.width(10.dp))
        if (pinned) { Icon(LuPin, if (Lang.en) "Pinned" else "مثبتة", Modifier.size(12.dp), tint = W.amber); Spacer(Modifier.width(6.dp)) }
        Text(title, Modifier.weight(1f), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onMenu), contentAlignment = Alignment.Center) { Icon(LuEllipsisVertical, if (Lang.en) "Chat options" else "خيارات المحادثة", Modifier.size(14.dp), tint = W.muted) }
    }
}


/** AI Studio v7 Voice Studio empty state: monochrome serif hero + 5 starters that fill the box (no auto-send). */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun VoiceWelcome(modifier: Modifier, typing: Boolean, spk1: String, spk2: String, onPick: (prompt: String, dual: Boolean) -> Unit) {
    val en = Lang.en
    val s1 = spk1.ifBlank { if (en) "Omar" else "عمر" }; val s2 = spk2.ifBlank { if (en) "Sara" else "سارة" }
    data class V(val label: String, val icon: ImageVector, val dual: Boolean, val prompt: String)
    val starters = listOf(
        V(if (en) "Commercial Ad" else "إعلان احترافي", LuMic, false, if (en) "Welcome to a studio voice experience crafted with clarity and depth. Discover a new standard of storytelling today." else "أهلاً بكم في تجربة صوتية تجمع بين الوضوح والفخامة. اكتشف اليوم مستوى جديداً من الإلقاء الاحترافي."),
        V(if (en) "Podcast Intro" else "مقدمة بودكاست", LuVolume2, false, if (en) "Welcome back listeners to a brand new episode where we dive behind the scenes of bold ideas and real stories." else "مرحباً بكم مستمعينا الكرام في حلقة جديدة، نغوص فيها معكم اليوم خلف كواليس الأفكار الملهمة والقصص الحقيقية."),
        V(if (en) "Dual Dialogue" else "حوار ثنائي", LuUsers, true, if (en) "$s1: Welcome to today's session, we have an exciting topic ahead.\n$s2: Glad to be here! Let's jump straight into the key highlight." else "$s1: أهلاً بك في حلقة اليوم، لدينا موضوع شيق للغاية.\n$s2: سعيد جداً بالحديث معك، لنبدأ مباشرة بأهم نقطة."),
        V(if (en) "Documentary" else "سرد وثائقي", LuCompass, false, if (en) "In the quiet heart of the desert, where golden dunes meet the horizon, a timeless story began to unfold." else "في قلب الصحراء الصامتة، حيث تعانق الكثبان الذهبية أفق السماء، بدأت حكاية لم تُروَ تفاصيلها كاملة من قبل."),
        V(if (en) "Storytelling" else "سرد قصصي", LuSparkles, false, if (en) "He opened the window at dawn, catching the cool breeze and the quiet echo of footsteps waking the old courtyard." else "فتح النافذة عند الفجر، فوصلت إليه نسمات باردة وصدى خطوات هادئة في الساحة القديمة، وكأن المدينة تستيقظ للتو."))
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = if (typing) 2.dp else 8.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (en) "Smart Voice Studio" else "استوديو الصوت الذكي", color = W.ink, fontSize = if (typing) 20.sp else 24.sp, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center)
        Text(if (en) "Write your script for studio audio generation, or enable the dual-speaker icon for automatic turn switching on each new line."
            else "اكتب النص المطلوب تحويله إلى صوت استوديو، أو فعّل أيقونة الشخصين لإدارة حوار ثنائي بتبديل تلقائي عند كل سطر جديد.",
            Modifier.padding(top = 6.dp, bottom = if (typing) 8.dp else 18.dp).widthIn(max = 360.dp), color = W.muted, fontSize = 12.sp, lineHeight = 18.sp,
            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = if (typing) 2 else 4)
        Column(Modifier.widthIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            starters.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { v -> Box(Modifier.weight(1f)) { StarterChip(v.label, v.icon, fill = true) { onPick(v.prompt, v.dual) } } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
