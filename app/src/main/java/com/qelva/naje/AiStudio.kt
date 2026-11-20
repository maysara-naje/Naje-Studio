package com.qelva.naje

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.*
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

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
private val PHRASES_AR = listOf(
    "كيف بقدر أساعدك اليوم؟",
    "جاهز أساعدك ترتّب أفكارك ومشاريعك.",
    "بشو حاب نبلّش محادثتنا؟",
    "اسأل أي سؤال، اكتب محتوى، أو استكشف حل جديد.",
    "معك خطوة بخطوة لنوصل لأحسن نتيجة.",
    "جاهز للإجابة والتحليل والكتابة الإبداعية.",
)
private val PHRASES_EN = listOf("How can I help you today?", "Ready to bring your ideas and projects to life.", "What would you like to start with?", "Ask a question, write content, or explore solutions.", "Here with you every step of the way.")

fun webGreeting(hour: Int) = when (hour) { in 4..11 -> if (Lang.en) "Good morning" else "صباح الخير"; in 12..16 -> if (Lang.en) "Good afternoon" else "طاب يومك"
    in 17..21 -> if (Lang.en) "Good evening" else "مساء الخير"; else -> if (Lang.en) "Good night" else "طابت ليلتك" }

/** web TextChatPanel welcome: time-aware greeting (system default font) + rotating subline (4200ms) + starter chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AiWelcome(modifier: Modifier, name: String, pick: (String) -> Unit, sendNow: (String) -> Unit = pick, typing: Boolean = false) {
    val still = androidx.compose.ui.platform.LocalInspectionMode.current || PreviewFlags.screen != null
    val hour = remember { if (PreviewFlags.hour >= 0) PreviewFlags.hour else java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val phrases = if (Lang.en) PHRASES_EN else PHRASES_AR
    var pi by remember { mutableIntStateOf(if (still) 4 else 0) }
    val subDyPx = with(LocalDensity.current) { 7.dp.roundToPx() }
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
            fontSize = 24.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp, textAlign = TextAlign.Center)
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
        else Box(Modifier.padding(top = 6.dp).height(28.dp).clipToBounds(), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedContent(pi, transitionSpec = {
                (fadeIn(tween(300, easing = LinearOutSlowInEasing)) + slideInVertically(tween(300, easing = LinearOutSlowInEasing)) { subDyPx }) togetherWith
                    (fadeOut(tween(300, easing = LinearOutSlowInEasing)) + slideOutVertically(tween(300, easing = LinearOutSlowInEasing)) { -subDyPx })
            }, label = "phrase") { i ->
                Text(phrases[i % phrases.size], color = W.muted, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp, textAlign = TextAlign.Center) } }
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
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        icon(); Spacer(Modifier.width(14.dp))
        Text(label, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp, modifier = Modifier.weight(1f))
        trailing?.invoke() }

/** Exact AI Studio MessageBubble.tsx formatNajePoints(n). */
fun fmtNajePoints(n: Double): String {
    if (!n.isFinite() || n == 0.0) return "0"
    if (kotlin.math.abs(n) < 0.01) return "%.4f".format(java.util.Locale.US, n)
    return "%.2f".format(java.util.Locale.US, n)
}

fun fmtPts(v: Double): String = fmtNajePoints(v)

/** Exact AI Studio `chatui.pointsWithCount`: "{{count}} نقطة" / "{{count}} points". */
fun fmtPointsWithCount(cost: Double): String {
    val c = fmtNajePoints(cost)
    return if (Lang.en) "$c points" else "$c نقطة"
}

private val LuStarFilled: ImageVector by lazy {
    ImageVector.Builder("star-filled", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            addPathNodes("M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z"),
            fill = SolidColor(Color(0xFFFBBF24)),
            stroke = SolidColor(Color(0xFFF59E0B)),
            strokeLineWidth = 2f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
    }.build()
}

/** web MessageBubble 3-dots menu: w-64 (256dp), rounded-2xl, bg-white dark:bg-[#18191e], border zinc-200/90 dark:border-zinc-800, shadow-2xl, py-2.
 *  Standing rule: Balance appears ONLY in the drawer — this menu shows Message Cost & token usage breakdown, never wallet balance. */
@Composable fun MsgMoreMenu(
    open: Boolean,
    dismiss: () -> Unit,
    onBranch: (() -> Unit)?,
    onRetry: (() -> Unit)?,
    onSearch: (() -> Unit)?,
    cost: Double?,
    balance: Double?,
    tokensIn: Int?,
    tokensOut: Int?,
    fav: Boolean?,
    onFav: () -> Unit,
    extra: List<Triple<ImageVector, String, () -> Unit>> = emptyList(),
    tokensCached: Int? = null,
    tokensThoughts: Int? = null,
) {
    if (!open) return
    val en = Lang.en
    val dark = IsDark
    val msgId = LocalMsgId.current
    val cachedTok = tokensCached ?: MsgExtrasStore.cachedTokens(msgId)
    val thoughtsTok = tokensThoughts ?: MsgExtrasStore.thoughtsTokens(msgId)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(150, easing = FastOutSlowInEasing)) }
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
    val dividerCol = if (dark) Color(0xFF27272A) else Color(0xCCE4E4E7)
    Popup(alignment = Alignment.TopStart, offset = androidx.compose.ui.unit.IntOffset(0, with(androidx.compose.ui.platform.LocalDensity.current) { 34.dp.roundToPx() }), onDismissRequest = dismiss, properties = PopupProperties(focusable = true)) {
        var showCost by remember { mutableStateOf(PreviewFlags.screen == "msgcost") }
        Column(
            Modifier
                .graphicsLayer {
                    alpha = anim.value
                    scaleX = .96f + .04f * anim.value
                    scaleY = .96f + .04f * anim.value
                    transformOrigin = TransformOrigin(if (en) 0f else 1f, 0f)
                }
                .padding(4.dp)
                .width(256.dp)
                .shadow(24.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x40000000), spotColor = Color(0x40000000))
                .clip(RoundedCornerShape(16.dp))
                .background(if (dark) Color(0xFF18191E) else Color.White)
                .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                .padding(vertical = 8.dp)
        ) {
            val ic = W.ink
            // 1. Start new chat from this message
            onBranch?.let { b ->
                MenuRow({ Icon(LuBranch, null, Modifier.size(20.dp), tint = ic) }, if (en) "Start new chat from this message" else "بدء دردشة جديدة من هالرسالة") { dismiss(); b() }
                Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(1.dp).background(dividerCol))
            }
            // 2. Try again
            onRetry?.let { r ->
                MenuRow({ Icon(LuRefreshCw, null, Modifier.size(20.dp), tint = ic) }, if (en) "Try again" else "إعادة المحاولة") { dismiss(); r() }
            }
            // 3. Search the web
            onSearch?.let { s ->
                MenuRow({ Icon(LuGlobe, null, Modifier.size(20.dp), tint = ic) }, if (en) "Search the web" else "البحث في الويب") { dismiss(); s() }
            }
            // 4. Message cost (expandable with exact usage fields; balance stays drawer-only per owner rule)
            val costTxt = cost?.let { fmtPointsWithCount(it) } ?: "—"
            MenuRow(
                icon = { Image(painterResource(R.drawable.naje_coins), null, Modifier.size(20.dp)) },
                label = if (en) "Message cost" else "تكلفة الرسالة",
                trailing = {
                    Text(
                        costTxt,
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(W.amber.copy(alpha = .15f))
                            .border(1.dp, W.amber.copy(alpha = .25f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        color = W.amber700,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                },
            ) { showCost = !showCost }
            AnimatedVisibility(showCost) {
                val hasUsage = tokensIn != null || tokensOut != null || (cachedTok ?: 0) > 0 || (thoughtsTok ?: 0) > 0
                Column(
                    Modifier
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (dark) Color(0xE618181B) else Color(0xFFFAFAFA))
                        .border(1.dp, dividerCol, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (en) "Message cost" else "تكلفة الرسالة", color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(costTxt, color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (hasUsage) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0xFF27272A) else Color(0xB3E4E4E7)))
                        val tokCol = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (en) "Input: ${tokensIn ?: 0}" else "مدخلات: ${tokensIn ?: 0}", color = tokCol, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (en) "Output: ${tokensOut ?: 0}" else "مخرجات: ${tokensOut ?: 0}", color = tokCol, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            if ((cachedTok ?: 0) > 0) {
                                Text(if (en) "Cache: $cachedTok" else "كاش: $cachedTok", color = tokCol, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if ((thoughtsTok ?: 0) > 0) {
                                Text(if (en) "Thinking: $thoughtsTok" else "تفكير: $thoughtsTok", color = tokCol, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            // 5. Save to favorites (chatui.saved / chatui.saveFavorite + filled amber star when saved)
            if (fav != null) {
                MenuRow(
                    icon = {
                        if (fav) Icon(LuStarFilled, null, Modifier.size(20.dp), tint = Color.Unspecified)
                        else Icon(LuStar, null, Modifier.size(20.dp), tint = ic)
                    },
                    label = if (fav) (if (en) "Saved" else "محفوظة") else (if (en) "Save to favorites" else "حفظ في المفضلة"),
                ) { dismiss(); onFav() }
            }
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

// ───────────────────────── G2-004 Maintenance Mode & NajeErrorCard ─────────────────────────
/** Mirrors AI Studio `store.ts` `config/system_status` + `maintenanceDismissed`. */
object SystemStatus {
    var isMaintenance by mutableStateOf(false)
    var title by mutableStateOf("")
    var intro by mutableStateOf("")
    var explanation by mutableStateOf("")
    var solutions by mutableStateOf<List<String>>(emptyList())
    var dismissed by mutableStateOf(false)
    private var loaded = false

    suspend fun load(force: Boolean = false) {
        if (loaded && !force) return
        loaded = true
        runCatching { Backend.fsGet("config", "system_status") }.onSuccess { doc ->
            isMaintenance = doc.optBoolean("isMaintenance", false)
            title = doc.optString("title").orEmpty()
            intro = doc.optString("intro").orEmpty()
            explanation = doc.optString("explanation").orEmpty()
            val arr = doc.optJSONArray("solutions")
            solutions = if (arr != null) (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } } else emptyList()
        }
    }
}

/** AI Studio TextChatPanel Maintenance Mode Card wrapping NajeErrorCard with `chatui.maintenance*` keys. */
@Composable fun MaintenanceModeCard(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val en = Lang.en
    val title = SystemStatus.title.ifBlank { WebData.t(ctx, "chatui.maintenanceTitle", if (en) "Services paused for development and fixes" else "الخدمات متوقّفة مؤقتاً للصيانة والتطوير") }
    val intro = SystemStatus.intro.ifBlank { WebData.t(ctx, "chatui.maintenanceIntro", if (en) "Services are paused for development and fixes. Thank you." else "وقّفنا الخدمات شوي للتطوير والإصلاح، شكراً لصبركم.") }
    val explanation = SystemStatus.explanation.ifBlank { WebData.t(ctx, "chatui.maintenanceExplanation", if (en) "The team is applying important updates and security improvements so the service is faster and more reliable. Everything returns as soon as the update is done." else "الفريق عم يشتغل حالياً على تحديثات مهمة وتحسينات أمنية للبنية التحتية عشان يكون الأداء أسرع وأحسن للكل. بس نخلّص بترجع كل الخدمات فوراً.") }
    val sols = SystemStatus.solutions.ifEmpty {
        listOf(
            WebData.t(ctx, "chatui.maintenanceS1", if (en) "Please wait and come back later." else "استنّى شوي وارجع جرّب بعدين."),
            WebData.t(ctx, "chatui.maintenanceS2", if (en) "Watch official notices for the moment service returns." else "تابع الإشعارات الرسمية لتعرف أول ما ترجع الخدمة تشتغل."),
        )
    }
    val payload = remember(title, intro, explanation, sols) {
        "__NAJE_ERROR_JSON__:" + JSONObject()
            .put("emoji", "")
            .put("title", title)
            .put("intro", intro)
            .put("explanation", explanation)
            .put("solutions", JSONArray(sols))
            .toString()
    }
    NajeErrorCard(jsonContent = payload, onClose = onClose, modifier = modifier)
}

/** AI Studio NajeStatusCard.tsx / NajeErrorCard: rose card with status, diagnosis box, solutions, WhatsApp CTA & admin dev log. */
@Composable fun NajeErrorCard(jsonContent: String, onClose: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val en = Lang.en
    var devOpen by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val parsed = remember(jsonContent, en) {
        var title = WebData.t(ctx, "chatui.errCard.title", if (en) "Something unexpected went wrong" else "صار خطأ غير متوقّع")
        var intro = WebData.t(ctx, "chatui.errCard.intro", if (en) "Sorry — the system hit a technical problem while running your request." else "نعتذر منك، صارت مشكلة فنية وقت تنفيذ طلبك.")
        var explanation = WebData.t(ctx, "chatui.errCard.explanation", if (en) "We couldn't identify the error precisely. Please try again later." else "ما قدرنا نحدّد سبب المشكلة بالضبط، جرّب كمان شوي.")
        var solutions = listOf(
            WebData.t(ctx, "chatui.errCard.s1", if (en) "Refresh and try again." else "حدّث الصفحة وجرّب مرة تانية."),
            WebData.t(ctx, "chatui.errCard.s2", if (en) "Check your internet connection." else "تأكّد من اتصال الإنترنت عندك."),
        )
        var errorStr = ""
        runCatching {
            val clean = jsonContent.removePrefix("__NAJE_ERROR_JSON__:")
            val o = JSONObject(clean)
            o.optString("title").takeIf { it.isNotBlank() }?.let { title = it }
            o.optString("intro").takeIf { it.isNotBlank() }?.let { intro = it }
            o.optString("explanation").takeIf { it.isNotBlank() }?.let { explanation = it }
            o.optJSONArray("solutions")?.let { a ->
                val list = (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }
                if (list.isNotEmpty()) solutions = list
            }
            o.optString("errorStr").takeIf { it.isNotBlank() }?.let { errorStr = it }
        }.onFailure { errorStr = jsonContent }
        listOf(title, intro, explanation, errorStr) to solutions
    }
    val (title, intro, explanation, errorStr) = parsed.first
    val solutions = parsed.second

    val bg = if (IsDark) Color(0x334C0519) else Color(0xCCFFF1F2)
    val border = if (IsDark) Color(0x33F43F5E) else Color(0xFFFECDD3)
    val hair = if (IsDark) Color(0x26F43F5E) else Color(0xCCFECDD3)
    val roseAccent = if (IsDark) Color(0xFFFB7185) else Color(0xFFBE123C)
    val roseChipBg = if (IsDark) Color(0x26F43F5E) else Color(0xFFFFE4E6)
    val roseChipTint = if (IsDark) Color(0xFFFDA4AF) else Color(0xFFBE123C)
    val diagBg = if (IsDark) Color(0x4D000000) else Color(0xE6FFFFFF)

    Column(
        modifier
            .fillMaxWidth()
            .shadow(if (IsDark) 0.dp else 1.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.WarningAmber, null, Modifier.size(20.dp), tint = roseAccent)
                Text(title, color = roseAccent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.3).sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onClose != null) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(roseChipBg)
                            .clickable(onClick = onClose)
                            .padding(4.dp)
                            .semantics { role = Role.Button; contentDescription = WebData.t(ctx, "shared.closeCard", if (en) "Close maintenance card" else "إغلاق البطاقة") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuX, null, Modifier.size(16.dp), tint = roseChipTint)
                    }
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(roseChipBg)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.WarningAmber, null, Modifier.size(16.dp), tint = roseChipTint)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(hair))

        // Official Statement
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                WebData.t(ctx, "chatui.errCard.status", if (en) "Status details:" else "تفاصيل الحالة:"),
                color = roseAccent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp,
            )
            Text(intro, color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp)
        }

        // Technical Diagnosis
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(diagBg)
                .border(1.dp, hair, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Build, null, Modifier.size(14.dp), tint = roseAccent)
                Text(
                    WebData.t(ctx, "chatui.errCard.cause", if (en) "Likely cause:" else "السبب المتوقع:"),
                    color = roseAccent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp,
                )
            }
            Text(explanation, color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46), fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp)
        }

        // Proposed Solutions
        if (solutions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Lightbulb, null, Modifier.size(14.dp), tint = W.ink)
                    Text(
                        WebData.t(ctx, "chatui.errCard.steps", if (en) "Suggested next steps:" else "خطوات الحل المقترحة:"),
                        color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp,
                    )
                }
                Column(Modifier.padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    solutions.forEach { sol ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Text(if (en) "▶" else "◀", color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                            Text(sol, color = W.zinc800, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // WhatsApp Support CTA (non-admin)
        if (!UserFlags.admin) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(hair))
            val rawPhone = "+970567929170"
            Row(
                Modifier
                    .fillMaxWidth()
                    .pressScale(.97f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF059669))
                    .clickable {
                        val u = Backend.auth?.currentUser
                        val unknown = WebData.t(ctx, "shared.unknownPerson", if (en) "Unknown" else "غير معروف")
                        val tpl = WebData.t(
                            ctx, "chatui.errCard.whatsappBody",
                            if (en) "Hello NAJE support team\nI hit a technical error:\n\n*Error title:* {{title}}\n*Statement:* {{intro}}\n*Diagnosis:* {{explanation}}\n*User name:* {{name}}\n*Email:* {{email}}"
                            else "مرحبا فريق دعم ناجي\nعم أواجه مشكلة فنية بالتطبيق:\n\n*عنوان الخطأ:* {{title}}\n*البيان:* {{intro}}\n*التشخيص:* {{explanation}}\n*الاسم:* {{name}}\n*البريد:* {{email}}",
                        )
                        val body = tpl
                            .replace("{{title}}", title)
                            .replace("{{intro}}", intro)
                            .replace("{{explanation}}", explanation)
                            .replace("{{name}}", u?.displayName?.ifBlank { null } ?: unknown)
                            .replace("{{email}}", u?.email?.ifBlank { null } ?: unknown)
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/970567929170?text=" + Uri.encode(body)))) }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(16.dp), tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    WebData.t(ctx, "chatui.errCard.whatsappCta", if (en) "Contact NAJE support on WhatsApp" else "تواصل مع دعم ناجي على واتس آب") + " ($rawPhone)",
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                )
            }
        }

        // Admin Developer Log
        if (UserFlags.admin && errorStr.isNotBlank()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(hair))
            Column {
                Row(
                    Modifier.fillMaxWidth().clickable { devOpen = !devOpen }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Search, null, Modifier.size(14.dp), tint = if (IsDark) Color(0xFF818CF8) else Color(0xFF4F46E5))
                        Text(
                            WebData.t(ctx, "chatui.errCard.devLog", if (en) "Show technical error details" else "عرض تفاصيل الخطأ الفنية للمطورين"),
                            color = if (IsDark) Color(0xFF818CF8) else Color(0xFF4F46E5), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Icon(if (devOpen) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, null, Modifier.size(16.dp), tint = if (IsDark) Color(0xFF818CF8) else Color(0xFF4F46E5))
                }
                AnimatedVisibility(visible = devOpen, enter = expandVertically(tween(200)) + fadeIn(tween(200)), exit = shrinkVertically(tween(200)) + fadeOut(tween(160))) {
                    Box(
                        Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .heightIn(max = 192.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (IsDark) Color(0x99000000) else Color.White)
                            .border(1.dp, if (IsDark) Color(0xFF1F2937) else Color(0xFF4B5563), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text(errorStr, Modifier.fillMaxWidth().padding(end = 32.dp).verticalScroll(rememberScrollState()), color = if (IsDark) Color(0xFF9CA3AF) else Color(0xFF1F2937), fontSize = 10.sp, fontFamily = FontFamily.Monospace, lineHeight = 14.sp)
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (IsDark) Color(0xCC111827) else Color.White)
                                .border(1.dp, if (IsDark) Color(0xFF1F2937) else Color(0xFF4B5563), RoundedCornerShape(8.dp))
                                .clickable {
                                    clip.setText(AnnotatedString(errorStr))
                                    copied = true
                                    scope.launch { kotlinx.coroutines.delay(2000); copied = false }
                                }
                                .padding(6.dp),
                        ) {
                            Icon(if (copied) LuCheck else LuCopy, null, Modifier.size(12.dp), tint = if (IsDark) Color(0xFF9CA3AF) else Color(0xFF1F2937))
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── G2-005 Temporary Chat Stealth Banner ─────────────────────────
private val StealthGhostBody: ImageVector by lazy {
    ImageVector.Builder("stealth-ghost-body", 18.dp, 18.dp, 36f, 36f).apply {
        addPath(
            addPathNodes("M18 5C11.925 5 7 9.925 7 16V29.5C7 30.6 7.9 31.5 9 31.5C9.7 31.5 10.3 31.1 10.7 30.5L12.5 28L14.3 30.5C14.7 31.1 15.3 31.5 16 31.5C16.7 31.5 17.3 31.1 17.7 30.5L18 30.1L18.3 30.5C18.7 31.1 19.3 31.5 20 31.5C20.7 31.5 21.3 31.1 21.7 30.5L23.5 28L25.3 30.5C25.7 31.1 26.3 31.5 27 31.5C28.1 31.5 29 30.6 29 29.5V16C29 9.925 24.075 5 18 5Z"),
            fill = SolidColor(Color.Black),
        )
    }.build()
}

private val StealthGhostEyes: ImageVector by lazy {
    ImageVector.Builder("stealth-ghost-eyes", 18.dp, 18.dp, 36f, 36f).apply {
        addPath(
            addPathNodes("M12.2 16.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M20.2 16.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z"),
            fill = SolidColor(Color.White),
        )
    }.build()
}

/** AI Studio TextChatPanel Temporary Chat Stealth Banner: motion(opacity/y -10/scale 0.98→1→0.98), max-w-xl, p-3.5, shadow-xs, 36×36 ghost SVG + eyes. */
@Composable fun StealthTempBanner(visible: Boolean, onClose: (() -> Unit)? = null) {
    val dyPx = with(LocalDensity.current) { (-10).dp.roundToPx() }
    val still = LocalStill.current
    AnimatedVisibility(
        visible = visible,
        enter = if (still) fadeIn(snap()) else fadeIn(tween(220, easing = LinearOutSlowInEasing)) +
            slideInVertically(tween(220, easing = LinearOutSlowInEasing)) { dyPx } +
            scaleIn(tween(220, easing = LinearOutSlowInEasing), initialScale = 0.98f),
        exit = fadeOut(tween(180, easing = FastOutLinearInEasing)) +
            slideOutVertically(tween(180, easing = FastOutLinearInEasing)) { dyPx } +
            scaleOut(tween(180, easing = FastOutLinearInEasing), targetScale = 0.98f),
    ) {
        val dark = IsDark
        val shape = RoundedCornerShape(16.dp)
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 576.dp)
                    .shadow(if (dark) 0.dp else 1.dp, shape, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
                    .clip(shape)
                    .background(if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA))
                    .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xCCE4E4E7), shape)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (dark) Color(0xFF27272A) else Color(0xB3E4E4E7)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                        Icon(StealthGhostBody, null, Modifier.fillMaxSize(), tint = if (dark) Color.White else Color(0xFF18181B))
                        Icon(StealthGhostEyes, null, Modifier.fillMaxSize(), tint = if (dark) Color(0xFF0C0D10) else Color.White)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (Lang.en) "Incognito Chat Active" else "وضع الدردشة المؤقتة مفعّل",
                        color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (Lang.en) "Messages stay out of history and will disappear upon leaving." else "هاي المحادثة ما بتنحفظ بالسجل وبتختفي لحالها بس تطلع.",
                        color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (onClose != null) {
                    Text(
                        if (Lang.en) "Close" else "إغلاق",
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onClose)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

// ───────────────────────── G2-008 Exact .naje-mark Badge ─────────────────────────
/** AI Studio `.naje-mark` CSS (index.css:587-628): 22dp pill, white/zinc-950 inverted border + 220ms landing animation. */
@Composable fun NajeCheckMark(modifier: Modifier = Modifier) {
    val still = LocalStill.current || reducedMotion()
    val prog = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) prog.animateTo(1f, tween(220, easing = LinearOutSlowInEasing)) }
    val p = prog.value
    val scale = if (p < 0.65f) 0.7f + (0.35f * (p / 0.65f)) else 1.05f - (0.05f * ((p - 0.65f) / 0.35f))
    val tyDp = if (p < 0.65f) -5f + (6f * (p / 0.65f)) else 1f - (1f * ((p - 0.65f) / 0.35f))
    val alpha = if (p < 0.65f) (p / 0.65f).coerceIn(0f, 1f) else 1f
    val dark = IsDark
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = tyDp * density
                this.alpha = alpha
            }
            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
            .height(22.dp)
            .clip(CircleShape)
            .background(if (dark) Color(0xFF09090B) else Color.White)
            .border(1.dp, if (dark) Color.White else Color(0xFF09090B), CircleShape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("✔", color = if (dark) Color.White else Color(0xFF09090B), fontSize = 12.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
    }
}

// ───────────────────────── G2-009 Document Settings Inline Drop-up Panel ─────────────────────────
private data class DocTypeOption(val id: String, val arLabel: String, val enLabel: String, val arDesc: String, val enDesc: String, val icon: ImageVector)

private val DOC_TYPE_OPTIONS = listOf(
    DocTypeOption("none", "بدون مستند", "No Document", "دردشة وبس", "Chat only", LuMessageSquare),
    DocTypeOption("deck", "عرض شرائح", "Slide deck", "PDF و PPTX من المعاينة", "PDF and PPTX from preview", LuFilm),
    DocTypeOption("pdf_doc", "مستند PDF", "PDF Document", "للتقارير والعروض المكتوبة", "For written reports & proposals", LuFileText),
    DocTypeOption("docx", "Word", "Word (DOCX)", "قابل للتعديل", "Fully editable", LuPencil),
    DocTypeOption("markdown", "ماركداون", "Markdown", "ملف .md", ".md file", LuFileCode),
    DocTypeOption("csv", "جدول CSV", "CSV table", "صفوف قابلة للفتح", "Rows you can open", LuChartColumn),
    DocTypeOption("json", "JSON", "JSON", "بيانات منظمة", "Structured data", LuCode2),
    DocTypeOption("html", "صفحة HTML", "HTML page", "صفحة مستقلة", "Standalone page", LuLayoutGrid),
    DocTypeOption("txt", "نص", "Text", "ملف نصي", "Plain text file", LuPencil),
)

/** Mirrors AI Studio `NajeSelect.tsx`: rounded-xl select field + popup menu with active checkmark. */
@Composable fun NajeSelectField(value: String, options: List<Pair<String, String>>, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val dark = IsDark
    val selectedLabel = options.firstOrNull { it.first == value }?.second ?: value
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (dark) Color(0xFF111827) else Color.White)
                .border(1.dp, if (dark) Color(0xFF1F2937) else Color(0xFFE5E7EB), RoundedCornerShape(12.dp))
                .clickable { open = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(selectedLabel, color = if (dark) Color(0xFFF3F4F6) else Color(0xFF111827), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(LuChevronDown, null, Modifier.size(14.dp), tint = W.muted)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = if (dark) Color(0xFF121214) else Color.White,
            shape = RoundedCornerShape(14.dp),
        ) {
            options.forEach { (id, label) ->
                val isSel = id == value
                DropdownMenuItem(
                    text = { Text(label, color = if (isSel) W.ink else W.zinc700, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium) },
                    trailingIcon = if (isSel) ({ Icon(LuCheck, null, Modifier.size(14.dp), tint = W.ink) }) else null,
                    onClick = { onChange(id); open = false },
                )
            }
        }
    }
}

private fun docUnitRate(paperSize: String): Double {
    val docCfg = GenPricing.cfg?.optJSONObject("document")
    val a4 = docCfg?.optDouble("a4PerPage", 0.15)?.takeIf { !it.isNaN() } ?: 0.15
    val a5 = docCfg?.optDouble("a5PerPage", 0.10)?.takeIf { !it.isNaN() } ?: 0.10
    return if (paperSize == "a5") a5 else a4
}

private fun docCalculatedCost(docType: String, paperSize: String, pagesCount: Int): Double =
    if (docType == "pdf_doc" || docType == "docx") Math.round(pagesCount * docUnitRate(paperSize) * 100.0) / 100.0 else 0.0

private fun fmtDocNumber(v: Double): String {
    val r = Math.round(v * 100.0) / 100.0
    return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
}

/** AI Studio TextChatPanel `showDocSettings` inline drop-up panel: AnimatedVisibility height 0→auto, 9 docType buttons, slides/pages NajeSelect, cost warning bar & confirm button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun DocSettingsPanel(
    visible: Boolean,
    docType: String,
    onDocType: (String) -> Unit,
    slidesCount: Int,
    onSlidesCount: (Int) -> Unit,
    paperSize: String,
    onPaperSize: (String) -> Unit,
    pagesCount: Int,
    onPagesCount: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val en = Lang.en
    val dark = IsDark
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
        exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(160)),
    ) {
        Column(Modifier.fillMaxWidth().background(Color.Transparent)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(LuFileText, null, Modifier.size(16.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
                        Text(
                            if (en) "Generate Complete Document" else "توليد مستند متكامل",
                            color = if (dark) Color.White else Color(0xFF111827),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onClose)
                            .padding(4.dp)
                            .semantics { role = Role.Button; contentDescription = if (en) "Close" else "إغلاق" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuX, null, Modifier.size(16.dp), tint = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937))
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0x99111827) else Color(0xFFE5E7EB)))

                // 9-option DocType Grid
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (en) "Target File Type:" else "نوع الملف المطلوب:",
                        color = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val cols = if (maxWidth >= 560.dp) 4 else 2
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DOC_TYPE_OPTIONS.chunked(cols).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { opt ->
                                        val isSel = docType == opt.id
                                        val shape = RoundedCornerShape(12.dp)
                                        Column(
                                            Modifier
                                                .weight(1f)
                                                .then(if (isSel) Modifier.shadow(4.dp, shape, ambientColor = Color(0x3352525B), spotColor = Color(0x3352525B)) else Modifier)
                                                .clip(shape)
                                                .background(if (isSel) Color(0xFF52525B) else if (dark) Color(0xFF111827) else Color.White)
                                                .border(1.dp, if (isSel) Color(0xFF71717A) else if (dark) Color(0xFF1F2937) else Color(0xFFE5E7EB), shape)
                                                .clickable { onDocType(opt.id) }
                                                .padding(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(opt.icon, null, Modifier.size(18.dp), tint = if (isSel) Color.White else if (dark) Color(0xFFD4D4D8) else Color(0xFF27272A))
                                            Text(
                                                if (en) opt.enLabel else opt.arLabel,
                                                color = if (isSel) Color.White else if (dark) Color(0xFFE5E7EB) else Color(0xFF1F2937),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                            )
                                            Text(
                                                if (en) opt.enDesc else opt.arDesc,
                                                color = (if (isSel) Color.White else if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937)).copy(alpha = 0.7f),
                                                fontSize = 9.sp,
                                                lineHeight = 12.sp,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                // Slides count (for deck / pptx / pdf_slides)
                if (docType == "deck" || docType == "pptx" || docType == "pdf_slides") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (en) "Requested slides count" else "عدد الشرائح المطلوبة",
                            color = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937),
                            fontSize = 12.sp,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5, 7, 10, 15, 20).forEach { num ->
                                val isSel = slidesCount == num
                                val shape = RoundedCornerShape(8.dp)
                                Text(
                                    if (en) "$num slides" else "$num شرائح",
                                    Modifier
                                        .clip(shape)
                                        .background(if (isSel) Color(0x3352525B) else if (dark) Color(0xFF111827) else Color.White)
                                        .border(1.dp, if (isSel) Color(0x8071717A) else if (dark) Color(0xFF1F2937) else Color(0xFFE5E7EB), shape)
                                        .clickable { onSlidesCount(num) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    color = if (isSel) (if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B)) else (if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937)),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Paper size & Approximate pages (for pdf_doc / docx) via NajeSelectField
                if (docType == "pdf_doc" || docType == "docx") {
                    val a4Rate = docUnitRate("a4")
                    val a5Rate = docUnitRate("a5")
                    val curRate = docUnitRate(paperSize)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Page Size" else "مقاس الصفحة", color = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937), fontSize = 12.sp)
                            NajeSelectField(
                                value = paperSize,
                                options = listOf(
                                    "a4" to "A4 (${fmtDocNumber(a4Rate)} ${if (en) "pts/page" else "نقطة/صفحة"})",
                                    "a5" to "A5 (${fmtDocNumber(a5Rate)} ${if (en) "pts/page" else "نقطة/صفحة"})",
                                ),
                                onChange = onPaperSize,
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Approximate pages count" else "عدد الصفحات التقريبي", color = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937), fontSize = 12.sp)
                            NajeSelectField(
                                value = pagesCount.toString(),
                                options = listOf(3, 5, 7, 10, 15, 20).map { cnt ->
                                    val total = fmtDocNumber(cnt * curRate)
                                    val label = if (en) "$cnt pages ($total pts)" else if (cnt <= 10) "$cnt صفحات ($total نقطة)" else "$cnt صفحة ($total نقطة)"
                                    cnt.toString() to label
                                },
                                onChange = { it.toIntOrNull()?.let(onPagesCount) },
                            )
                        }
                    }
                }

                // Cost warning bar + Confirm button
                val cost = docCalculatedCost(docType, paperSize, pagesCount)
                val barShape = RoundedCornerShape(12.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(barShape)
                        .background(if (dark) Color(0x1A71717A) else Color(0xFFFAFAFA))
                        .border(1.dp, if (dark) Color(0x3371717A) else Color(0xFFA1A1AA), barShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(14.dp), tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46))
                        Text(
                            if (en) "Cost: ${fmtDocNumber(cost)} points (deducted on send)" else "التكلفة: ${fmtDocNumber(cost)} نقطة (بتنخصم وقت الإرسال)",
                            color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 15.sp,
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .pressScale(.97f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF52525B))
                            .clickable(onClick = onClose)
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (en) "Confirm" else "تأكيد", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0x1AFFFFFF) else Color(0x66E5E7EB)))
        }
    }
}

/** Active document pill inside composer (TextChatPanel.tsx:2065-2084): toggles DocSettingsPanel or clears docType. */
@Composable fun DocActiveBadge(docType: String, slidesCount: Int, pagesCount: Int, paperSize: String, onToggle: () -> Unit, onClear: (() -> Unit)? = null) {
    if (docType == "none") return
    val en = Lang.en
    val dark = IsDark
    val opt = DOC_TYPE_OPTIONS.firstOrNull { it.id == docType }
    val typeName = if (en) (opt?.enLabel ?: docType) else (opt?.arLabel ?: docType)
    val detail = when (docType) {
        "deck", "pptx", "pdf_slides" -> if (en) "$slidesCount slides" else "$slidesCount شرائح"
        "pdf_doc", "docx" -> if (en) "$pagesCount pages (${paperSize.uppercase()})" else "$pagesCount صفحات (${paperSize.uppercase()})"
        else -> docType.uppercase()
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x2671717A))
                .border(1.dp, Color(0x4071717A), RoundedCornerShape(12.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(LuFileText, null, Modifier.size(13.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
            Text("$typeName · $detail", color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Icon(LuChevronDown, null, Modifier.size(12.dp), tint = (if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B)).copy(alpha = 0.7f))
            if (onClear != null) {
                Box(Modifier.clip(CircleShape).clickable(onClick = onClear).padding(2.dp)) {
                    Icon(LuX, if (en) "Clear" else "إلغاء", Modifier.size(11.dp), tint = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B))
                }
            }
        }
    }
}

// ───────────────────────── G2-067 Image Settings Inline Drop-up Panel (ImageChatPanel.tsx) ─────────────────────────
private val IMAGE_PRESET_TO_ASPECT = mapOf(
    "fb_cover" to "16:9",
    "fb_post" to "1:1",
    "ig_square" to "1:1",
    "ig_portrait" to "4:5",
    "ig_story" to "9:16",
    "tw_post" to "16:9",
    "tw_header" to "16:9",
    "yt_thumb" to "16:9",
    "yt_cover" to "16:9",
    "li_cover" to "16:9",
    "li_post" to "1:1",
    "sc_story" to "9:16",
    "tt_video" to "9:16",
)

private val IMAGE_PANEL_PRESETS = listOf(
    "fb_cover" to "Facebook Cover (16:9)",
    "fb_post" to "Facebook Post (1:1)",
    "ig_square" to "Instagram Square (1:1)",
    "ig_portrait" to "Instagram Portrait (4:5)",
    "ig_story" to "Instagram Story / Reel (9:16)",
    "tw_post" to "X / Twitter Post (16:9)",
    "tw_header" to "X / Twitter Header (3:1)",
    "yt_thumb" to "YouTube Thumbnail (16:9)",
    "yt_cover" to "YouTube Channel Art (16:9)",
    "li_cover" to "LinkedIn Cover (4:1)",
    "li_post" to "LinkedIn Post (1:1)",
    "sc_story" to "Snapchat Story (9:16)",
    "tt_video" to "TikTok Video Background (9:16)",
)

/** 1:1 port of AI Studio ImageChatPanel.tsx `ImageSettingsPanel`: AnimatedVisibility height 0→auto, NajeSelectField selects, Fast/High toggle, preset→aspect sync, calculated cost footer. */
@Composable fun ImageSettingsPanel(
    visible: Boolean,
    st: GenSettings,
    filesCount: Int,
    onClose: () -> Unit,
) {
    val en = Lang.en
    val dark = IsDark
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
        exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(160)),
    ) {
        val labelColor = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937)
        val panelBg = if (dark) Color(0x73030712) else Color(0xFFF9FAFB)
        val panelDivider = if (dark) Color(0xCC111827) else Color(0xFFE5E7EB)
        val headerDivider = if (dark) Color(0x99111827) else Color(0xFFE5E7EB)
        val ptsShort = if (en) "pts" else "نقطة"
        val currentPreset = if (st.imagePreset.isBlank()) "custom" else st.imagePreset
        val calculatedCost = GenPricing.image(st, filesCount)

        Column(Modifier.fillMaxWidth().background(panelBg)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(LuImage, null, Modifier.size(16.dp), tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A))
                            Text(
                                if (en) "Image Settings" else "إعدادات الصور",
                                color = if (dark) Color.White else Color(0xFF111827),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onClose)
                                .padding(4.dp)
                                .semantics { role = Role.Button; contentDescription = if (en) "Close" else "إغلاق" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuX, null, Modifier.size(16.dp), tint = if (dark) Color(0xFF9CA3AF) else Color(0xFF1F2937))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(headerDivider))
                }

                // Controls Grid (1 col phone, 3 cols >= 560dp matching grid-cols-1 sm:grid-cols-3 gap-4)
                val fields: List<@Composable () -> Unit> = buildList {
                    // 1. Image Model
                    add {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Image Model" else "نموذج الصور", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            NajeSelectField(
                                value = st.imageModel,
                                options = listOf(
                                    "lite" to "Naje Image Lite (${fmtDocNumber(GenPricing.imageBase("lite"))} $ptsShort)",
                                    "spectra" to "Naje Image (${fmtDocNumber(GenPricing.imageBase("spectra"))} $ptsShort)",
                                    "nova" to "Naje Image Pro (${fmtDocNumber(GenPricing.imageBase("nova"))} $ptsShort)",
                                ),
                                onChange = { v ->
                                    st.imageModel = v
                                    if (v == "lite") st.imageQuality = "standard"
                                },
                            )
                        }
                    }
                    // 2. Image Quality
                    add {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Image Quality" else "جودة الصورة", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            val qualOpts = if (st.imageModel == "lite") {
                                listOf("standard" to "Standard 1K (x1.0)")
                            } else {
                                listOf(
                                    "standard" to "Standard 1K (x1.0)",
                                    "hd" to "HD 2K (x1.5)",
                                )
                            }
                            NajeSelectField(
                                value = if (st.imageModel == "lite") "standard" else st.imageQuality,
                                options = qualOpts,
                                onChange = { q ->
                                    val need = needImage(q)
                                    if (locked(need)) PayGate.show = true else st.imageQuality = q
                                },
                            )
                        }
                    }
                    // 3. Processing Mode (Fast / High)
                    add {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (en) "Processing Mode (Fast / High)" else "وضع المعالجة (السرعة / الجودة)",
                                color = labelColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            val toggleShape = RoundedCornerShape(12.dp)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(toggleShape)
                                    .background(if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5))
                                    .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), toggleShape)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    "fast" to (if (en) "Fast" else "سريع · Fast"),
                                    "high" to (if (en) "High" else "جودة عالية · High"),
                                ).forEach { (mode, label) ->
                                    val active = if (mode == "high") st.imageSpeedMode == "high" else st.imageSpeedMode != "high"
                                    val btnShape = RoundedCornerShape(8.dp)
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .then(if (active && !dark) Modifier.shadow(1.dp, btnShape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000)) else Modifier)
                                            .clip(btnShape)
                                            .background(if (active) (if (dark) Color.White else Color(0xFF18181B)) else Color.Transparent)
                                            .clickable { st.imageSpeedMode = mode }
                                            .padding(vertical = 6.dp, horizontal = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            label,
                                            color = if (active) (if (dark) Color(0xFF18181B) else Color.White) else (if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B)),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // 4. Image Dimensions / Preset
                    add {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Image Dimensions" else "أبعاد الصورة", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            NajeSelectField(
                                value = currentPreset,
                                options = listOf("custom" to (if (en) "Custom Aspect" else "أبعاد مخصّصة")) + IMAGE_PANEL_PRESETS,
                                onChange = { v ->
                                    st.imagePreset = if (v == "custom") "" else v
                                    if (v != "custom") IMAGE_PRESET_TO_ASPECT[v]?.let { st.aspect = it }
                                },
                            )
                        }
                    }
                    // 5. Aspect Ratio (when Custom)
                    if (currentPreset == "custom") {
                        add {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (en) "Aspect Ratio" else "نسبة العرض إلى الارتفاع", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                NajeSelectField(
                                    value = st.aspect,
                                    options = IMAGE_ASPECT_IDS.map { it to it },
                                    onChange = { st.aspect = it },
                                )
                            }
                        }
                    }
                }

                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cols = if (maxWidth >= 560.dp) 3 else 1
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        fields.chunked(cols).forEach { row ->
                            if (cols == 1) {
                                row.first().invoke()
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    row.forEach { field -> Box(Modifier.weight(1f)) { field() } }
                                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                // Calculated Cost Footer + Confirm & Close
                val footShape = RoundedCornerShape(12.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(footShape)
                        .background(if (dark) Color(0xFF09090B) else Color.White)
                        .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), footShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(16.dp), tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A))
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                if (en) "Instant cost:" else "التكلفة الفورية:",
                                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Image(painterResource(R.drawable.naje_coins), null, Modifier.size(14.dp))
                            Text(
                                fmtDocNumber(calculatedCost),
                                color = if (dark) Color.White else Color(0xFF18181B),
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                ptsShort,
                                color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            if (filesCount > 0) {
                                Text(
                                    if (en) "($filesCount source images)" else "($filesCount صور مرجعية)",
                                    color = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .pressScale(.97f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (dark) Color.White else Color(0xFF18181B))
                            .clickable(onClick = onClose)
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (en) "Confirm & Close" else "تأكيد وإغلاق",
                            color = if (dark) Color(0xFF18181B) else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(panelDivider))
        }
    }
}
