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
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

/**
 * G2-107: Exact Tailwind / AI Studio `TextChatPanel.tsx` color tokens (light & dark hex parity).
 * Used across chat surfaces, composer, chips, banners, and sheets.
 */
object Tw {
    val canvas @Composable get() = if (IsDark) Color(0xFF0C0D10) else Color.White                  // bg-white dark:bg-[#0c0d10]
    val well @Composable get() = if (IsDark) Color(0xFF131620) else Color(0xFFF4F4F7)            // bg-[#f4f4f7] dark:bg-[#131620]
    val elevated @Composable get() = if (IsDark) Color(0xFF131620) else Color(0xFFF8F8FA)        // bg-[#f8f8fa] dark:bg-[#131620]
    val elevatedHover @Composable get() = if (IsDark) Color(0xFF1A1E2C) else Color(0xFFEFEFF4)   // hover:bg-[#efeff4] dark:hover:bg-[#1a1e2c]
    val surface @Composable get() = if (IsDark) Color(0xFF09090B) else Color.White               // bg-white dark:bg-zinc-950
    val surface900 @Composable get() = if (IsDark) Color(0xFF18181B) else Color.White            // bg-white dark:bg-zinc-900
    val zinc50 @Composable get() = if (IsDark) Color(0xFF18181B) else Color(0xFFFAFAFA)          // bg-zinc-50 dark:bg-zinc-900
    val zinc100 @Composable get() = if (IsDark) Color(0xFF27272A) else Color(0xFFF4F4F5)         // bg-zinc-100 dark:bg-zinc-800
    val zinc200 @Composable get() = if (IsDark) Color(0xFF27272A) else Color(0xFFE4E4E7)         // border-zinc-200 dark:border-zinc-800
    val border90 @Composable get() = if (IsDark) Color(0xE627272A) else Color(0xE6E4E4E7)        // border-zinc-200/90 dark:border-zinc-800/90
    val border80 @Composable get() = if (IsDark) Color(0xCC27272A) else Color(0xCCE4E4E7)        // border-zinc-200/80 dark:border-zinc-800/80
    val border70 @Composable get() = if (IsDark) Color(0xCC27272A) else Color(0xB3E4E4E7)        // border-zinc-200/70 dark:border-zinc-800/80
    val border50 @Composable get() = if (IsDark) Color(0x8027272A) else Color(0x80E4E4E7)        // border-zinc-200/50 dark:border-zinc-800/50
    val borderFocus @Composable get() = if (IsDark) Color(0xFF52525B) else Color(0xFFA1A1AA)     // focus-within:border-zinc-400 dark:focus-within:border-zinc-600
    val zinc300 @Composable get() = if (IsDark) Color(0xFF3F3F46) else Color(0xFFD4D4D8)         // border-zinc-300 dark:border-zinc-700
    val iconTileBg @Composable get() = if (IsDark) Color(0xE627272A) else Color.White            // bg-white dark:bg-zinc-800/90
    val iconTileBorder @Composable get() = if (IsDark) Color(0xFF3F3F46) else Color(0xCCE4E4E7)  // border-zinc-200/80 dark:border-zinc-700
    val ink @Composable get() = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B)             // text-zinc-900 dark:text-zinc-100
    val ink950 @Composable get() = if (IsDark) Color.White else Color(0xFF09090B)                // bg-zinc-950 dark:bg-white
    val inkInverse @Composable get() = if (IsDark) Color(0xFF18181B) else Color.White            // text-white dark:text-zinc-900
    val ink950Inverse @Composable get() = if (IsDark) Color(0xFF09090B) else Color.White         // text-white dark:text-zinc-950
    val text800 @Composable get() = if (IsDark) Color(0xFFE4E4E7) else Color(0xFF27272A)         // text-zinc-800 dark:text-zinc-200
    val text700 @Composable get() = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)         // text-zinc-700 dark:text-zinc-300
    val muted @Composable get() = if (IsDark) Color(0xFFA1A1AA) else Color(0xFF71717A)           // text-zinc-500 dark:text-zinc-400
    val subtle @Composable get() = if (IsDark) Color(0xFF71717A) else Color(0xFFA1A1AA)          // text-zinc-400 dark:text-zinc-500
    val inputText @Composable get() = if (IsDark) Color.White else Color(0xFF111827)             // text-gray-900 dark:text-white
    val placeholder @Composable get() = if (IsDark) Color(0xFF6B7280) else Color(0xFF9CA3AF)     // placeholder:text-gray-400 dark:placeholder:text-gray-500
    val sendDisabledBg @Composable get() = if (IsDark) Color(0xCC1F2937) else Color(0xFFF3F4F6)  // bg-gray-100 dark:bg-gray-800/80
    val sendDisabledBorder @Composable get() = if (IsDark) Color(0x99374151) else Color(0xCCE5E7EB) // border-gray-200/80 dark:border-gray-700/60
    val sendDisabledFg @Composable get() = if (IsDark) Color(0xFF4B5563) else Color(0xFF9CA3AF)  // text-gray-400 dark:text-gray-600
    val errorBg = Color(0x1AEF4444)                                                              // bg-red-500/10
    val errorBorder = Color(0x33EF4444)                                                          // border-red-500/20
    val errorFg @Composable get() = if (IsDark) Color(0xFFF87171) else Color(0xFFDC2626)         // text-red-600 dark:text-red-400
    val amberBg = Color(0x1AF59E0B)
    val amberBorder = Color(0x33F59E0B)
    val amberFg @Composable get() = if (IsDark) Color(0xFFFBBF24) else Color(0xFFB45309)
}

/** G2-110: Exact CSS / Framer Motion `easeOut` cubic-bezier(0, 0, 0.58, 1) and sheet spring (damping 30, stiffness 320). */
val MotionEaseOut: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
val SheetSpring: SpringSpec<Float> = spring(dampingRatio = 0.84f, stiffness = 320f)
/** G1-049 / G1-071: Exact physics equivalent of Framer Motion spring(damping=30, stiffness=300) (dampingRatio = 30 / (2*sqrt(300)) ≈ 0.866f). */
val DrawerSheetSpring: SpringSpec<Float> = spring(dampingRatio = 0.866f, stiffness = 300f)

// Lucide icons needed for ChatModeSwitcherPills, ChatOptionsMenu, and StudioHeader (1:1 lucide-react paths).
val LuLayoutPanel: ImageVector by lazy { lu("layout-panel", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M3 9h18", "M9 21V9") }
val LuBotIcon: ImageVector by lazy { lu("bot-icon", "M12 8V4H8", "M6 8H18A2 2 0 0 1 20 10V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V10A2 2 0 0 1 6 8z", "M2 14h2", "M20 14h2", "M15 13v2", "M9 13v2") }
val LuMic2Icon: ImageVector by lazy { lu("mic-2-icon", "m12 8-9.04 9.06a2.82 2.82 0 1 0 3.98 3.98L16 12", "M17 2a5 5 0 1 0 0 10a5 5 0 1 0 0 -10") }
val LuHardDriveIcon: ImageVector by lazy { lu("hard-drive-icon", "M22 12H2", "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z", "M6 16h.01", "M10 16h.01") }
val LuMessageSquarePlus: ImageVector by lazy { lu("message-square-plus", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z", "M12 8v6", "M9 11h6") }
val LuPanelLeft: ImageVector by lazy { lu("panel-left", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M9 3v18") }
val LuBell: ImageVector by lazy { lu("bell", "M10.268 21a2 2 0 0 0 3.464 0", "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326") }
val LuAlertTriangle: ImageVector by lazy { lu("alert-triangle", "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3", "M12 9v4", "M12 17h.01") }

/** G2-111: Scrub underlying provider/model names from reasoning & liveActivity strings (matches NajeReasoningIndicator.tsx:86 + standing rule).
 *  Covers bare names, snake_case / kebab-case / dotted model IDs (gemini_pro, deepseek-chat, vertex_ai),
 *  spaced forms (Vertex AI) and vendor/model paths (nvidia/llama-3.1-nemotron). Longer ID alternatives
 *  precede bare names so `gemini-pro` never degrades to a bare `gemini` + leftover suffix. */
private val PROVIDER_NAME_REGEX = Regex(
    """\b(?:Google\s*ADK|naje_adk_computer_agent|gemini[-_][a-z0-9.\-]+|gemini|vertex[-_\s]?ai|vertex|nvidia(?:\/[a-z0-9.\-_]+)?|nim|nemotron(?:[-_][a-z0-9.\-]+)?|kimi(?:[-_][a-z0-9.\-]+)?|deepseek(?:[-_][a-z0-9.\-]+)?|grok[-_][a-z0-9.\-]+|grok|veo[-_][a-z0-9.\-]+|veo|imagen[-_][a-z0-9.\-]+|imagen|openai|gpt[-_][a-z0-9.\-]+|claude[-_][a-z0-9.\-]+|claude|anthropic)\b""",
    RegexOption.IGNORE_CASE,
)

fun sanitizeReasoningText(raw: String): String {
    if (raw.isBlank()) return ""
    val replacement = if (Lang.en) "Naje AI" else "نظام ناجي الذكي"
    return PROVIDER_NAME_REGEX.replace(raw, replacement)
        .replace(Regex("""^\*\*\[[A-Z_]+\]\*\*:\s*"""), "")
        .trim()
}

/** G2-111: Exact port of NajeReasoningIndicator.tsx `cleanInlineHeadline` + latest headline extraction for BgTasks/WhileWorkingInk. */
fun extractReasoningHeadline(thought: String, liveActivity: String? = null): String? {
    val cleanInline: (String) -> String = { s ->
        sanitizeReasoningText(s)
            .replace(Regex("""^#{1,6}\s+"""), "")
            .replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
            .replace(Regex("""__([^_]+)__"""), "$1")
            .replace(Regex("""\*([^*]+)\*"""), "$1")
            .replace(Regex("""`([^`]+)`"""), "$1")
            .replace("**", "")
            .trim()
    }
    if (!liveActivity.isNullOrBlank()) {
        val cleaned = cleanInline(liveActivity)
        if (cleaned.isNotEmpty()) return if (cleaned.length > 82) cleaned.take(80) + "…" else cleaned
    }
    if (thought.isBlank()) return null
    val blocks = thought.replace("\r\n", "\n").split(Regex("""\n{2,}""")).map { it.trim() }.filter { it.length > 2 }
    for (block in blocks.asReversed()) {
        val firstLine = block.lineSequence().firstOrNull()?.trim().orEmpty()
        val boldMatch = Regex("""^\*\*(.+?)\*\*[:：]?$""").matchEntire(firstLine)
        val heading = boldMatch?.groupValues?.get(1) ?: Regex("""^#{1,6}\s+(.+)$""").matchEntire(firstLine)?.groupValues?.get(1)
        val candidate = cleanInline(heading ?: firstLine)
        if (candidate.isNotEmpty()) return if (candidate.length > 82) candidate.take(80) + "…" else candidate
    }
    return null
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

/** Session-level guard: welcome-back / time greeting is shown only once per app session on the empty state. */
object SessionGreeting {
    @Volatile var shown = false
}

private val REPEATED_WELCOME_BACK_RE = Regex(
    """^(?:\s*(?:أهلاً|أهلا|أهلًا|مرحباً|مرحبا|مرحبًا)\s+بك\s+(?:مجدداً|مجددا|مجددًا)\s*[!،,.:\-—–]*\s*|\s*welcome\s+back[!,.:\-—–]*\s*)+""",
    setOf(RegexOption.IGNORE_CASE),
)

/** Strip repeated "أهلاً بك مجدداً" / "Welcome back" prefixes from assistant messages. */
fun stripRepeatedWelcomeBack(text: String): String {
    if (text.isBlank()) return text
    val cleaned = text.replaceFirst(REPEATED_WELCOME_BACK_RE, "").trimStart()
    return if (cleaned.isNotBlank()) cleaned else text
}

fun webGreeting(hour: Int) = when (hour) { in 4..11 -> if (Lang.en) "Good morning" else "صباح الخير"; in 12..16 -> if (Lang.en) "Good afternoon" else "طاب يومك"
    in 17..21 -> if (Lang.en) "Good evening" else "مساء الخير"; else -> if (Lang.en) "Good night" else "طابت ليلتك" }

/** web TextChatPanel welcome: time-aware greeting (shown once per session on the empty state) + rotating subline (4200ms) + starter chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AiWelcome(modifier: Modifier, name: String, pick: (String) -> Unit, sendNow: (String) -> Unit = pick, typing: Boolean = false) {
    val still = androidx.compose.ui.platform.LocalInspectionMode.current || PreviewFlags.screen != null
    // Owner 12/07 (website replica): greeting «طاب يومك، name» + rotating subline like TextChatPanel.
    // Issue #12 still holds: nothing swaps while typing (greeting never flips; rotation pauses while typing).
    val showGreeting = remember(still) { true }
    DisposableEffect(showGreeting, still) {
        onDispose { if (!still && showGreeting) SessionGreeting.shown = true }
    }
    val hour = remember { if (PreviewFlags.hour >= 0) PreviewFlags.hour else java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val phrases = if (Lang.en) PHRASES_EN else PHRASES_AR
    var pi by remember { mutableIntStateOf(if (still) 4 else 0) }
    val subDyPx = with(LocalDensity.current) { 7.dp.roundToPx() }
    LaunchedEffect(still, typing) { if (!still && !typing) while (true) { kotlinx.coroutines.delay(4200); pi = (pi + 1) % phrases.size } }
    // Keep the idle layout on focus and typing; the keyboard may only push or resize this scrollable column.
    BoxWithConstraints(modifier.clipToBounds().fillMaxWidth()) {
    // Issue #12: the home screen must not move while typing. Remember the tallest height seen so the
    // keyboard shrinking the viewport doesn't re-center (and lift) the welcome block; the column just scrolls.
    var tallest by remember { mutableStateOf(0.dp) }
    val seen = if (maxHeight == Dp.Infinity) 520.dp else maxHeight
    if (seen > tallest) tallest = seen
    val room = maxOf(seen, tallest)
    val isWide = maxWidth >= 600.dp
    Column(Modifier.fillMaxWidth().heightIn(min = room).verticalScroll(rememberScrollState()).padding(horizontal = if (isWide) 16.dp else 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (showGreeting) webGreeting(hour) + if (name.isNotBlank()) (if (Lang.en) ", " else "، ") + name else ""
            else if (Lang.en) "How can I help you?" else "كيف بقدر أساعدك؟",
            color = Tw.ink, fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
            fontSize = if (isWide) 36.sp else 24.sp, lineHeight = if (isWide) 44.sp else 32.sp, letterSpacing = (-0.5).sp, textAlign = TextAlign.Center,
        )
        // Live line (round 2): if the server is running a mission for this user, show what Naje is actually doing now
        // (mission title + the running step, from autonoma_missions). Only when nothing runs do the capability phrases rotate.
        var now by remember { mutableStateOf<String?>(if (PreviewFlags.sub == "now") (if (Lang.en) "Working on: Perfume landing page · step 2 of 3 · Generating product images" else "عم يشتغل على: صفحة هبوط للعطر · خطوة ٢ من ٣ · توليد صور المنتج") else null) }
        // Cost guard: poll only while RESUMED, server-side status filter, small limit,
        // 30 s cadence backing off to 60 s after consecutive empty polls.
        val welcomeLife = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(Unit) {
            if (true) return@LaunchedEffect
            var emptyStreak = 0
            while (true) {
                val resumed = welcomeLife.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
                val uid = Backend.uid
                if (resumed && uid != null) runCatching {
                    Backend.fsQuery("autonoma_missions", mapOf("ownerId" to uid, "status" to "executing"), 5)
                }.recoverCatching {
                    // Composite ownerId+status filter may lack a Firestore index; fall back to ownerId only.
                    Backend.fsQuery("autonoma_missions", mapOf("ownerId" to uid), 5)
                }.onSuccess { all ->
                    val all = all.filter { it.optString("status") == "executing" }
                    val m = all.filter { System.currentTimeMillis() - it.optLong("updatedAt") < 45 * 60 * 1000 }.maxByOrNull { it.optLong("updatedAt") }
                    emptyStreak = if (m == null) emptyStreak + 1 else 0
                    now = m?.let { r -> val st = r.optJSONArray("steps") ?: org.json.JSONArray(); val n = st.length()
                        val i = (0 until n).firstOrNull { st.getJSONObject(it).optString("status") == "running" }
                        val title = r.optString("missionTitle").ifBlank { r.optString("title") }.take(48)
                        val step = i?.let { st.getJSONObject(it).optString("title").take(48) }.orEmpty()
                        buildString { append(if (Lang.en) "Working on: " else "عم يشتغل على: "); append(title)
                            if (i != null) { append(if (Lang.en) " · step ${i + 1} of $n" else " · خطوة ${i + 1} من $n"); if (step.isNotBlank()) append(" · $step") } } } }
                kotlinx.coroutines.delay(if (emptyStreak >= 3) 60_000 else 30_000)
            }
        }
        if (false && now != null) Row(Modifier.padding(top = 10.dp).clip(CircleShape).background(Tw.zinc100).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val pulse by rememberInfiniteTransition(label = "now").animateFloat(.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dot")
            Box(Modifier.size(6.dp).graphicsLayer { alpha = if (still) 1f else pulse }.clip(CircleShape).background(Tw.ink)); Spacer(Modifier.width(8.dp))
            Text(now!!, color = Tw.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        else Box(Modifier.padding(top = if (isWide) 8.dp else 4.dp).height(if (isWide) 32.dp else 24.dp).clipToBounds(), contentAlignment = Alignment.Center) {
            // G2-110: Exact TextChatPanel.tsx AnimatePresence mode="wait", y: 7->0->-7, 0.3s easeOut.
            androidx.compose.animation.AnimatedContent(pi, transitionSpec = {
                (fadeIn(tween(300, delayMillis = 180, easing = MotionEaseOut)) + slideInVertically(tween(300, delayMillis = 180, easing = MotionEaseOut)) { subDyPx }) togetherWith
                    (fadeOut(tween(300, easing = MotionEaseOut)) + slideOutVertically(tween(300, easing = MotionEaseOut)) { -subDyPx })
            }, label = "phrase") { i ->
                Text(phrases[i % phrases.size], color = Tw.muted, fontSize = if (isWide) 14.sp else 12.sp, lineHeight = if (isWide) 20.sp else 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp, textAlign = TextAlign.Center) } }
        Spacer(Modifier.height(if (isWide) 24.dp else 12.dp))
        if (isWide) {
            FlowRow(Modifier.fillMaxWidth().widthIn(max = 576.dp).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                W_STARTERS.forEach { s -> StarterChip(if (Lang.en) s.en else s.ar, s.icon, wide = true) { val p = if (Lang.en) s.pEn else s.pAr; if (s.direct) sendNow(p) else pick(p) } } }
        } else {
            // G2-108: Exact TextChatPanel.tsx mobile 2-col grid (gap-1.5 = 6.dp, max-w-[360px], odd last item centered at 50%).
            Column(Modifier.fillMaxWidth().widthIn(max = 360.dp).padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                W_STARTERS.chunked(2).forEach { row ->
                    if (row.size == 1) {
                        val s = row[0]
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            Box(Modifier.fillMaxWidth(0.5f).padding(horizontal = 1.5.dp)) {
                                StarterChip(if (Lang.en) s.shortEn else s.shortAr, s.icon, fill = true, wide = false) { val p = if (Lang.en) s.pEn else s.pAr; if (s.direct) sendNow(p) else pick(p) }
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { s -> Box(Modifier.weight(1f)) { StarterChip(if (Lang.en) s.shortEn else s.shortAr, s.icon, fill = true, wide = false) { val p = if (Lang.en) s.pEn else s.pAr; if (s.direct) sendNow(p) else pick(p) } } }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    }
}

/** Empty-state / suggestion card: slightly distinct tone from background + professional attached shadow. */
@Composable internal fun StarterChip(label: String, icon: ImageVector, ghost: Boolean = false, fill: Boolean = false, wide: Boolean = false, onClick: () -> Unit) {
    val chipShape = RoundedCornerShape(12.dp)
    val iconShape = RoundedCornerShape(if (wide) 8.dp else 6.dp)
    Row(
        Modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .pressScale(.97f)
            .then(
                if (ghost) Modifier.clip(chipShape).background(Color.Transparent).border(1.dp, Tw.border90.copy(alpha = .5f), chipShape)
                // Web starter: rounded-xl bg-[#f8f8fa] dark:bg-[#131620] border-zinc-200/90 dark:border-zinc-800/90 shadow-2xs (0 1px rgba(0,0,0,.05)).
                else Modifier.shadow(1.dp, chipShape, clip = false, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000)).clip(chipShape)
                    .background(if (IsDark) Color(0xFF131620) else Color(0xFFF8F8FA))
                    .border(1.dp, if (IsDark) Color(0xE627272A) else Color(0xE6E4E4E7), chipShape)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (wide) 14.dp else 10.dp, vertical = if (wide) 8.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(if (wide) 24.dp else 20.dp)
                .clip(iconShape)
                .background(Tw.iconTileBg)
                .border(1.dp, Tw.iconTileBorder, iconShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(if (wide) 14.dp else 12.dp), tint = Tw.text800)
        }
        Text(
            label,
            color = Tw.text700,
            fontSize = if (wide) 13.sp else 11.sp,
            lineHeight = if (wide) 18.sp else 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** G1-017: Exact AI Studio ChatModeSwitcherPills.tsx (13 chips, exact order, zinc-900 active / white dark:#131620 idle). */
val W_MODES get() = listOf(
    "text" to (if (Lang.en) "Text Chat" else "دردشة نصوص"),
    "studio:prompt" to (if (Lang.en) "Craft Prompt" else "صياغة برومبت"),
    "studio:build" to (if (Lang.en) "Build Sites & Apps" else "بناء المواقع والتطبيقات"),
    "studio:uidesign" to (if (Lang.en) "UI Design" else "تصميم الواجهات"),
    "image" to (if (Lang.en) "Create Images" else "توليد صور"),
    "video" to (if (Lang.en) "Generate Video" else "توليد فيديو"),
    "studio:agent" to (if (Lang.en) "Naje Agent" else "وكيل ناجي"),
    "studio:developer" to (if (Lang.en) "Develop current project" else "طور مشروع الحالي"),
    "studio:source" to (if (Lang.en) "From Sources" else "من مصادرك"),
    "studio:brand" to (if (Lang.en) "Naje Brand" else "ناجي براند"),
    "studio:creative" to (if (Lang.en) "Creative Studio" else "الاستوديو الإبداعي"),
    "studio:cv" to (if (Lang.en) "Resume / CV" else "بناء سيرة ذاتية"),
    "voice" to (if (Lang.en) "Voice Studio" else "استوديو الصوت"),
    "workspace_action" to (if (Lang.en) "Google Connectors" else "موصلات Google"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ModeTabs(current: String, paired: Boolean = false, onOpenWorkspace: (() -> Unit)? = null, onPick: (String) -> Unit) {
    val hap = androidx.compose.ui.platform.LocalHapticFeedback.current
    val dark = IsDark
    var showWorkspaceInfo by remember { mutableStateOf(false) }

    if (showWorkspaceInfo) {
        val en = Lang.en
        Dialog(onDismissRequest = { showWorkspaceInfo = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                    .clickable(remember { MutableInteractionSource() }, null) { showWorkspaceInfo = false },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.widthIn(max = 384.dp).padding(horizontal = 16.dp).clickable(remember { MutableInteractionSource() }, null) {}) {
                    SetCard(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x1A6366F1)).border(1.dp, Color(0x336366F1), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(LuHardDriveIcon, null, Modifier.size(18.dp), tint = if (dark) Color(0xFF818CF8) else Color(0xFF4F46E5))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (en) "Google Workspace Connectors" else "موصلات Google Workspace", color = Tw.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(if (en) "Docs, Sheets, Drive, Slides & Forms" else "Docs وSheets وDrive وSlides وForms", color = Tw.muted, fontSize = 11.sp)
                            }
                            WIconBtn(LuX, if (en) "Close" else "إغلاق", 28.dp, 16.dp, Tw.muted) { showWorkspaceInfo = false }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (en) "Connect your Google account from Settings to create Docs, Sheets, Slides, Forms, and browse Drive files directly inside Naje."
                            else "اربط حساب Google من الإعدادات عشان تنشئ مستندات وجداول وعروض ونماذج وتتصفح ملفات Drive مباشرة داخل ناجي.",
                            color = Tw.text700,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(16.dp))
                        Box(
                            Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (dark) Color.White else Color(0xFF18181B))
                                .clickable { showWorkspaceInfo = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(if (en) "Got it" else "تمام، فهمت", color = if (dark) Color(0xFF18181B) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    @Composable fun chip(id: String, label: String, mod: Modifier = Modifier) {
        val on = id == current ||
            (id == "text" && current == "general") ||
            (id == "studio:prompt" && (current == "prompt" || current == "najePrompt")) ||
            (id == "studio:build" && (current == "build" || current == "najeBuild")) ||
            (id == "studio:uidesign" && (current == "uidesign" || current == "ui")) ||
            (id == "studio:agent" && (current == "agent" || current == "najeAgent")) ||
            (id == "studio:developer" && (current == "developer" || current == "dev" || current == "najeDeveloper")) ||
            (id == "studio:source" && (current == "source" || current == "najeSource")) ||
            (id == "studio:brand" && (current == "brand" || current == "najeBrand")) ||
            (id == "studio:creative" && current == "creative") ||
            (id == "studio:cv" && (current == "cv" || current == "najeCv"))
        val icon = when (id) {
            "text" -> LuMessageSquare
            "studio:prompt" -> LuWandSparkles
            "studio:build" -> LuHammer
            "studio:uidesign", "ui" -> LuLayoutPanel
            "image" -> LuImage
            "video" -> LuFilm
            "studio:agent" -> LuBotIcon
            "studio:developer" -> LuCode2
            "studio:source" -> LuBookOpen
            "studio:brand" -> LuPalette
            "studio:creative" -> LuSparkles
            "studio:cv", "document" -> LuFileText
            "voice" -> LuMic2Icon
            "workspace_action" -> LuHardDriveIcon
            else -> LuMessageSquare
        }
        val pillShape = RoundedCornerShape(12.dp)
        val bg = when {
            on && dark -> Color.White
            on -> Color(0xFF18181B)
            dark -> Color(0xFF131620) // web idle: bg-white dark:bg-[#131620]
            else -> Color.White
        }
        val borderCol = when {
            on -> bg
            dark -> Color(0xFF27272A)
            else -> Color(0xE6E4E4E7)
        }
        val fg = when {
            on && dark -> Color(0xFF09090B)
            on -> Color.White
            dark -> Color(0xFFE4E4E7)
            else -> Color(0xFF3F3F46)
        }
        Row(
            mod
                .pressScale(.95f)
                .shadow(
                    elevation = if (on) 2.dp else 1.dp,
                    shape = pillShape,
                    ambientColor = if (on) Color(0x2E000000) else if (dark) Color(0x59000000) else Color(0x14000000),
                    spotColor = if (on) Color(0x2E000000) else if (dark) Color(0x59000000) else Color(0x14000000),
                )
                .height(32.dp)
                .clip(pillShape)
                .background(bg)
                .border(1.dp, borderCol, pillShape)
                .clickable {
                    hap.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    if (id == "workspace_action") {
                        if (onOpenWorkspace != null) onOpenWorkspace() else showWorkspaceInfo = true
                    } else {
                        onPick(id)
                    }
                }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, null, Modifier.size(14.dp), tint = fg.copy(alpha = if (on) 1f else 0.85f))
            Text(label, color = fg, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (paired) Column(Modifier.fillMaxWidth().background(Color.Transparent).padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        W_MODES.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { (id, label) -> chip(id, label, Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        } }
    } else Row(Modifier.fillMaxWidth().background(Color.Transparent).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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

/** Per-line cost item from `usage.cost.lines` (costEngine.ts / costReport.ts). */
data class UsageCostLine(
    val kind: String,
    val labelAr: String,
    val qty: Int,
    val unit: String,
    val points: Double,
)

/** Detailed Gemini usageMetadata breakdown matching costEngine.ts:UsageDetail (L173-212). */
data class UsageDetail(
    val prompt: Int = 0,
    val cached: Int = 0,
    val cacheWrite: Int = 0,
    val toolUse: Int = 0,
    val candidates: Int = 0,
    val thoughts: Int = 0,
    val total: Int = 0,
    val thoughtsInCandidates: Boolean = false,
    val inBy: Map<String, Int> = emptyMap(),
    val cachedBy: Map<String, Int> = emptyMap(),
    val outBy: Map<String, Int> = emptyMap(),
    val toolBy: Map<String, Int> = emptyMap(),
) {
    val visibleOutput: Int get() = if (thoughtsInCandidates) maxOf(0, candidates - thoughts) else candidates
}

private fun usageNum(v: Any?): Int = when (v) {
    is Number -> if (v.toDouble().isFinite() && v.toDouble() > 0.0) kotlin.math.round(v.toDouble()).toInt() else 0
    is String -> v.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }?.let { kotlin.math.round(it).toInt() } ?: 0
    else -> 0
}

private fun byModality(arr: JSONArray?): Map<String, Int> {
    if (arr == null || arr.length() == 0) return emptyMap()
    val out = LinkedHashMap<String, Int>()
    for (i in 0 until arr.length()) {
        val d = arr.optJSONObject(i) ?: continue
        val m = d.optString("modality", "TEXT").ifBlank { "TEXT" }.uppercase(java.util.Locale.US).replace("MODALITY_UNSPECIFIED", "TEXT")
        val cnt = usageNum(if (d.has("tokenCount")) d.opt("tokenCount") else d.opt("token_count"))
        if (cnt > 0) out[m] = (out[m] ?: 0) + cnt
    }
    return out
}

/** 1:1 port of costEngine.ts:usageDetail (L195-212): camelCase & snake_case token counts + modality details + thoughtsInCandidates detection. */
fun usageDetail(u: JSONObject?): UsageDetail {
    if (u == null) return UsageDetail()
    fun g(a: String, b: String, c: String? = null): Int {
        val raw = when {
            u.has(a) -> u.opt(a)
            u.has(b) -> u.opt(b)
            c != null && u.has(c) -> u.opt(c)
            else -> null
        }
        return usageNum(raw)
    }
    val prompt = g("promptTokenCount", "prompt_token_count", "inputTokens")
    val cached = minOf(prompt.takeIf { it > 0 } ?: Int.MAX_VALUE, g("cachedContentTokenCount", "cached_content_token_count", "cachedTokens"))
    val cacheWrite = g("cacheCreationTokenCount", "cache_creation_token_count")
    val toolUse = g("toolUsePromptTokenCount", "tool_use_prompt_token_count", "toolUseTokens").let { if (it > 0) it else usageNum(u.opt("toolUse")) }
    val candidates = g("candidatesTokenCount", "candidates_token_count", "outputTokens")
    val thoughts = g("thoughtsTokenCount", "thoughts_token_count", "thoughtsTokens")
    val total = g("totalTokenCount", "total_token_count")
    val thoughtsInCandidates = thoughts > 0 && total > 0 && total < prompt + toolUse + candidates + thoughts - 8
    return UsageDetail(
        prompt = prompt,
        cached = cached,
        cacheWrite = cacheWrite,
        toolUse = toolUse,
        candidates = candidates,
        thoughts = thoughts,
        total = total,
        thoughtsInCandidates = thoughtsInCandidates,
        inBy = byModality(u.optJSONArray("promptTokensDetails") ?: u.optJSONArray("prompt_tokens_details")),
        cachedBy = byModality(u.optJSONArray("cacheTokensDetails") ?: u.optJSONArray("cache_tokens_details")),
        outBy = byModality(u.optJSONArray("candidatesTokensDetails") ?: u.optJSONArray("candidates_tokens_details")),
        toolBy = byModality(u.optJSONArray("toolUsePromptTokensDetails") ?: u.optJSONArray("tool_use_prompt_tokens_details")),
    )
}

/** 1:1 port of costEngine.ts:mergeUsage (L215-231): sums usageMetadata objects field by field including modality details. */
fun mergeUsage(vararg list: JSONObject?): JSONObject {
    val scalarKeys = listOf(
        "promptTokenCount",
        "cachedContentTokenCount",
        "cacheCreationTokenCount",
        "toolUsePromptTokenCount",
        "candidatesTokenCount",
        "thoughtsTokenCount",
        "totalTokenCount",
    )
    val detailKeys = listOf(
        "promptTokensDetails",
        "cacheTokensDetails",
        "candidatesTokensDetails",
        "toolUsePromptTokensDetails",
    )
    val totals = LinkedHashMap<String, Int>().apply { scalarKeys.forEach { put(it, 0) } }
    val details = LinkedHashMap<String, LinkedHashMap<String, Int>>().apply { detailKeys.forEach { put(it, LinkedHashMap()) } }
    for (u in list) {
        if (u == null) continue
        for (k in scalarKeys) totals[k] = (totals[k] ?: 0) + usageNum(u.opt(k))
        for (k in detailKeys) {
            val arr = u.optJSONArray(k) ?: continue
            val map = details[k]!!
            for (i in 0 until arr.length()) {
                val d = arr.optJSONObject(i) ?: continue
                val m = d.optString("modality", "TEXT").ifBlank { "TEXT" }.uppercase(java.util.Locale.US)
                map[m] = (map[m] ?: 0) + usageNum(d.opt("tokenCount"))
            }
        }
    }
    val out = JSONObject()
    for ((k, v) in totals) out.put(k, v)
    for ((k, map) in details) {
        if (map.isNotEmpty()) {
            val arr = JSONArray()
            for ((modality, tokenCount) in map) {
                arr.put(JSONObject().put("modality", modality).put("tokenCount", tokenCount))
            }
            out.put(k, arr)
        }
    }
    return out
}

private val USAGE_KIND_AR = mapOf(
    "text_in" to "قراءة النص",
    "cached_in" to "قراءة من الذاكرة المؤقتة",
    "cached_audio_in" to "قراءة صوت من الذاكرة المؤقتة",
    "cache_write_in" to "حفظ في الذاكرة المؤقتة",
    "tool_use_in" to "نتائج الأدوات",
    "text_out" to "كتابة الرد",
    "thinking" to "التفكير",
    "image_in" to "قراءة الصور",
    "audio_in" to "سماع الصوت",
    "video_in" to "مشاهدة الفيديو",
    "image_out" to "صورة",
    "audio_out" to "صوت",
    "video_out" to "فيديو",
    "request" to "تشغيل الطلب",
    "image" to "صورة",
    "video_second" to "ثانية فيديو",
    "song" to "أغنية",
    "cpu" to "معالجة",
    "memory" to "ذاكرة",
    "storage" to "تخزين",
)

private val USAGE_KIND_EN = mapOf(
    "text_in" to "Input text",
    "cached_in" to "Cached input",
    "cached_audio_in" to "Cached audio",
    "cache_write_in" to "Cache write",
    "tool_use_in" to "Tool results",
    "text_out" to "Reply text",
    "thinking" to "Thinking",
    "image_in" to "Image input",
    "audio_in" to "Audio input",
    "video_in" to "Video input",
    "image_out" to "Image",
    "audio_out" to "Audio",
    "video_out" to "Video",
    "request" to "Request",
    "image" to "Image",
    "video_second" to "Video second",
    "song" to "Song",
    "cpu" to "Compute",
    "memory" to "Memory",
    "storage" to "Storage",
)

private val msgUsageDetails = mutableStateMapOf<Long, UsageDetail>()
private val msgToolUseTokens = mutableStateMapOf<Long, Int>()
private val msgUsageLines = mutableStateMapOf<Long, List<UsageCostLine>>()
private val msgUsageWaived = mutableStateMapOf<Long, Boolean>()
private val msgUsageRaw = mutableStateMapOf<Long, JSONObject>()

fun MsgExtrasStore.setUsageLines(msgId: Long, lines: List<UsageCostLine>) {
    if (lines.isNotEmpty()) msgUsageLines[msgId] = lines
}

fun MsgExtrasStore.usageLines(msgId: Long?): List<UsageCostLine> =
    msgId?.let { msgUsageLines[it] } ?: emptyList()

fun MsgExtrasStore.toolUseTokens(msgId: Long?): Int? =
    msgId?.let { msgToolUseTokens[it] }

fun MsgExtrasStore.usageDetailOf(msgId: Long?): UsageDetail? =
    msgId?.let { msgUsageDetails[it] }

fun MsgExtrasStore.usageWaived(msgId: Long?): Boolean =
    msgId?.let { msgUsageWaived[it] } ?: false

fun MsgExtrasStore.usageJson(msgId: Long?): JSONObject? =
    msgId?.let { msgUsageRaw[it] }

/** Parses Gemini `usage` / `usageMetadata` + `usage.cost.lines` breakdown (GC-003 / GC-027). */
fun MsgExtrasStore.setUsageCost(msgId: Long, usage: JSONObject?) {
    if (usage == null) return
    msgUsageRaw[msgId] = JSONObject(usage.toString())
    val det = usageDetail(usage)
    msgUsageDetails[msgId] = det
    val cached = det.cached.takeIf { it > 0 }
    val thoughts = det.thoughts.takeIf { it > 0 }
    val toolUse = det.toolUse.takeIf { it > 0 }
    setUsageExtras(msgId, cached, thoughts)
    if (toolUse != null) msgToolUseTokens[msgId] = toolUse
    val costObj = usage.optJSONObject("cost") ?: usage.takeIf { it.has("lines") }
    if (costObj != null) {
        if (costObj.has("waived")) msgUsageWaived[msgId] = costObj.optBoolean("waived", false)
        val arr = costObj.optJSONArray("lines")
        if (arr != null && arr.length() > 0) {
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val kind = o.optString("kind", o.optString("type", "text_in"))
                    val labelAr = o.optString("label_ar").ifBlank { USAGE_KIND_AR[kind] ?: kind }
                    val qty = o.optInt("qty", 0)
                    val unit = o.optString("unit", "token")
                    val pts = o.optDouble("points", 0.0).takeIf { !it.isNaN() } ?: 0.0
                    add(UsageCostLine(kind = kind, labelAr = labelAr, qty = qty, unit = unit, points = pts))
                }
            }
            setUsageLines(msgId, parsed)
        }
    }
}

// ───────────────────────── GC-033 / GC-034 / GC-035 / GC-037: UiBillingReceipt & Card ─────────────────────────
data class UiBillingCodeBreakdown(
    val tokens: Int = 0,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val cost: Double = 0.0,
)

data class UiBillingMediaBreakdown(
    val count: Int = 0,
    val cost: Double = 0.0,
    val slots: List<String> = emptyList(),
)

data class UiBillingBreakdown(
    val code: UiBillingCodeBreakdown = UiBillingCodeBreakdown(),
    val images: UiBillingMediaBreakdown = UiBillingMediaBreakdown(),
    val videos: UiBillingMediaBreakdown = UiBillingMediaBreakdown(),
)

data class UiBillingReceipt(
    val receiptId: String,
    val timestamp: Long,
    val grandTotal: Double,
    val currency: String = "نقطة",
    val breakdown: UiBillingBreakdown = UiBillingBreakdown(),
    val newBalance: Double? = null,
    /** True only when the server explicitly confirms atomic ledger reconciliation
     *  (`reconciled` / `reconciledWithLedger` / `reconciled_with_ledger` / `ledgerCommitted`). */
    val reconciled: Boolean = false,
) {
    companion object {
        fun fromJson(o: JSONObject?): UiBillingReceipt? {
            if (o == null) return null
            val bd = o.optJSONObject("breakdown")
            val codeObj = bd?.optJSONObject("code")
            val imgObj = bd?.optJSONObject("images")
            val vidObj = bd?.optJSONObject("videos")
            fun parseSlots(arr: JSONArray?): List<String> =
                if (arr == null) emptyList()
                else (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
            fun numD(obj: JSONObject?, key: String): Double =
                obj?.optDouble(key, 0.0)?.takeIf { !obj.isNull(key) && !it.isNaN() } ?: 0.0
            fun numI(obj: JSONObject?, key: String): Int =
                obj?.optInt(key, 0) ?: 0
            val codeIn = codeObj?.optInt("inputTokens")?.takeIf { !codeObj.isNull("inputTokens") && it > 0 }
            val codeOut = codeObj?.optInt("outputTokens")?.takeIf { !codeObj.isNull("outputTokens") && it >= 0 }
            val codeTokens = numI(codeObj, "tokens").let { if (it > 0) it else ((codeIn ?: 0) + (codeOut ?: 0)) }
            val newBal = if (!o.isNull("newBalance")) o.optDouble("newBalance").takeIf { !it.isNaN() } else null
            val ts = o.optLong("timestamp", 0L).let { if (it > 0L) it else System.currentTimeMillis() }
            val ledger = o.optJSONObject("ledger") ?: o.optJSONObject("ledgerAudit")
            fun flag(vararg keys: String): Boolean =
                keys.any { k -> (!o.isNull(k) && o.optBoolean(k, false)) || (ledger != null && !ledger.isNull(k) && ledger.optBoolean(k, false)) }
            return UiBillingReceipt(
                receiptId = o.optString("receiptId").ifBlank { "rcpt-ui" },
                timestamp = ts,
                grandTotal = numD(o, "grandTotal"),
                currency = o.optString("currency").ifBlank { "نقطة" },
                reconciled = flag("reconciled", "reconciledWithLedger", "reconciled_with_ledger", "ledgerCommitted", "atomicCommitted"),
                breakdown = UiBillingBreakdown(
                    code = UiBillingCodeBreakdown(
                        tokens = codeTokens,
                        inputTokens = codeIn,
                        outputTokens = codeOut,
                        cost = numD(codeObj, "cost"),
                    ),
                    images = UiBillingMediaBreakdown(
                        count = numI(imgObj, "count"),
                        cost = numD(imgObj, "cost"),
                        slots = parseSlots(imgObj?.optJSONArray("slots")),
                    ),
                    videos = UiBillingMediaBreakdown(
                        count = numI(vidObj, "count"),
                        cost = numD(vidObj, "cost"),
                        slots = parseSlots(vidObj?.optJSONArray("slots")),
                    ),
                ),
                newBalance = newBal,
            )
        }
    }
}

private val msgUiReceipts = mutableStateMapOf<Long, UiBillingReceipt>()
private val msgUiReceiptsRaw = mutableStateMapOf<Long, JSONObject>()

fun MsgExtrasStore.setUiReceipt(msgId: Long, receipt: UiBillingReceipt?, raw: JSONObject? = null) {
    if (receipt == null) return
    msgUiReceipts[msgId] = receipt
    if (raw != null) msgUiReceiptsRaw[msgId] = JSONObject(raw.toString())
}

fun MsgExtrasStore.uiReceipt(msgId: Long?): UiBillingReceipt? =
    msgId?.let { msgUiReceipts[it] }

fun MsgExtrasStore.uiReceiptJson(msgId: Long?): JSONObject? =
    msgId?.let { msgUiReceiptsRaw[it] }

private val LuReceipt: ImageVector by lazy {
    lu(
        "receipt",
        "M4 2v20l2-1 2 1 2-1 2 1 2-1 2 1 2-1 2 1V2l-2 1-2-1-2 1-2-1-2 1-2-1-2 1Z",
        "M16 8h-6a2 2 0 1 0 0 4h4a2 2 0 1 1 0 4H8",
        "M12 17.5v-11",
    )
}

private val LuVideoCam: ImageVector by lazy {
    lu(
        "video",
        "m16 13 5.223 3.482a.5.5 0 0 0 .777-.416V7.87a.5.5 0 0 0-.752-.432L16 10.5",
        "M4 6H14A2 2 0 0 1 16 8V16A2 2 0 0 1 14 18H4A2 2 0 0 1 2 16V8A2 2 0 0 1 4 6Z",
    )
}

/**
 * 1:1 port of AI Studio `UiBillingReceiptCard.tsx` (GC-034, GC-035, GC-037).
 * Standing rules:
 * - Never displays `breakdown.code.model` (underlying model/provider names).
 * - Balance appears ONLY in the drawer (GC-036: omits remaining-balance line; `receipt.newBalance` feeds `LiveBalance.set`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UiBillingReceiptCard(
    receipt: UiBillingReceipt,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = false,
) {
    val en = Lang.en
    val dark = IsDark
    var expanded by remember(receipt.receiptId) { mutableStateOf(initialExpanded) }

    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = if (dark) Color(0xE61C1917) else Color(0xFFFBF9F5)       // stone-900/90 : #fbf9f5
    val cardBorder = if (dark) Color(0xFF292524) else Color(0xFFE7E5E4)   // stone-800 : stone-200
    val headerBg = if (dark) Color(0x660C0A09) else Color(0x99FFFFFF)     // stone-950/40 : white/60
    val headerBorder = if (dark) Color(0xCC292524) else Color(0xB3E7E5E4) // stone-800/80 : stone-200/70
    val iconBoxBg = if (dark) Color(0xFFF5F5F4) else Color(0xFF1C1917)    // stone-100 : stone-900
    val iconBoxFg = if (dark) Color(0xFF1C1917) else Color(0xFFF5F5F4)    // stone-900 : stone-100
    val titleCol = if (dark) Color(0xFFF5F5F4) else Color(0xFF1C1917)     // stone-100 : stone-900
    val subCol = if (dark) Color(0xFFA8A29E) else Color(0xFF78716C)       // stone-400 : stone-500
    val rowCol = if (dark) Color(0xFFD6D3D1) else Color(0xFF44403C)       // stone-300 : stone-700
    val metaCol = if (dark) Color(0xFFD6D3D1) else Color(0xFF57534E)      // stone-300 : stone-600
    val totalValCol = if (dark) Color.White else Color(0xFF0C0A09)        // white : stone-950
    val dashCol = if (dark) Color(0xCC44403C) else Color(0xFFD6D3D1)      // stone-700/80 : stone-300
    val emeraldPillBg = Color(0x1A10B981)                                 // emerald-500/10
    val emeraldPillBorder = Color(0x3310B981)                             // emerald-500/20
    val emeraldPillFg = if (dark) Color(0xFF34D399) else Color(0xFF047857)// emerald-400 : emerald-700
    val auditBg = if (dark) Color(0x990C0A09) else Color(0x99F5F5F4)      // stone-950/60 : stone-100/60
    val auditTextCol = if (dark) Color(0xFFA8A29E) else Color(0xFF57534E) // stone-400 : stone-600
    val auditValCol = if (dark) Color(0xFFE7E5E4) else Color(0xFF292524)  // stone-200 : stone-800

    val breakdown = receipt.breakdown
    val hasImages = breakdown.images.count > 0 || breakdown.images.cost > 0.0
    val hasVideos = breakdown.videos.count > 0 || breakdown.videos.cost > 0.0
    val codeCost = breakdown.code.cost
    val photoCost = breakdown.images.cost
    val videoCost = breakdown.videos.cost
    val grandTotal = receipt.grandTotal
    val curLabel = if (en) {
        if (receipt.currency.isBlank() || receipt.currency == "نقطة") "points" else receipt.currency
    } else {
        receipt.currency.ifBlank { "نقطة" }
    }
    val formattedTime = remember(receipt.timestamp) {
        runCatching {
            java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date(receipt.timestamp))
        }.getOrDefault("")
    }
    val shortId = remember(receipt.receiptId) { receipt.receiptId.ifBlank { "rcpt-ui" }.take(14) }
    val codeTokensFormatted = remember(breakdown.code.tokens) {
        if (breakdown.code.tokens > 0) java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(breakdown.code.tokens)
        else ""
    }

    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(cardShape)
            .background(cardBg)
            .border(1.dp, cardBorder, cardShape),
    ) {
        // Header (GC-034)
        Row(
            Modifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(iconBoxBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuReceipt, null, Modifier.size(14.dp), tint = iconBoxFg)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            if (en) "Auto-Metered Billing Receipt" else "إيصال التوليد والخصم التلقائي",
                            color = titleCol,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 16.sp,
                        )
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(emeraldPillBg)
                                .border(1.dp, emeraldPillBorder, CircleShape)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(LuCheckCircle2, null, Modifier.size(10.dp), tint = emeraldPillFg)
                            Text(
                                if (en) "Auto-Deducted" else "مخصوم تلقائياً",
                                color = emeraldPillFg,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 12.sp,
                            )
                        }
                    }
                    Text(
                        "#$shortId • $formattedTime",
                        color = subCol,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                Modifier
                    .padding(start = 6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (expanded) (if (en) "Hide" else "إخفاء التفاصيل") else (if (en) "Details" else "التفاصيل"),
                    color = subCol,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                Icon(
                    if (expanded) LuChevronUp else LuChevronDown,
                    null,
                    Modifier.size(14.dp),
                    tint = subCol,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(headerBorder))

        // Line items & Grand Total (GC-035)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Item 1: Code generation
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(LuCode2, null, Modifier.size(14.dp), tint = Color(0xFFA8A29E))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            if (en) "UI Code & Layout" else "كود وهندسة الواجهة",
                            color = rowCol,
                            fontSize = 12.sp,
                        )
                        if ((UserFlags.admin || UserTier.isAdmin) && codeTokensFormatted.isNotEmpty()) {
                            Text(
                                "($codeTokensFormatted ${if (en) "tokens" else "رمز"})",
                                color = metaCol,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
                Text(
                    if (codeCost > 0.0) "${"%.3f".format(java.util.Locale.US, codeCost)} $curLabel"
                    else if (en) "Included" else "مشمول",
                    color = titleCol,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            // Item 2: Editorial images (conditional)
            if (hasImages) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(LuImage, null, Modifier.size(14.dp), tint = Color(0xFF78716C))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                if (en) "Editorial Image Generation" else "توليد صور الواجهة الفوتوغرافية",
                                color = rowCol,
                                fontSize = 12.sp,
                            )
                            Text(
                                "(${breakdown.images.count} ${if (en) "images" else "صورة"})",
                                color = metaCol,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                    Text(
                        if (photoCost > 0.0) "${"%.2f".format(java.util.Locale.US, photoCost)} $curLabel"
                        else if (en) "Free" else "مجاناً",
                        color = titleCol,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            // Item 3: Videos (conditional)
            if (hasVideos) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(LuVideoCam, null, Modifier.size(14.dp), tint = Color(0xFF78716C))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                if (en) "Cinematic Video Loop" else "توليد فيديو وخلفية متحركة",
                                color = rowCol,
                                fontSize = 12.sp,
                            )
                            Text(
                                "(${breakdown.videos.count} ${if (en) "video" else "فيديو"})",
                                color = metaCol,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                    Text(
                        if (videoCost > 0.0) "${"%.2f".format(java.util.Locale.US, videoCost)} $curLabel"
                        else if (en) "Free" else "مجاناً",
                        color = titleCol,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            // Dashed Grand Total divider + row
            Canvas(Modifier.fillMaxWidth().height(1.dp)) {
                drawLine(
                    color = dashCol,
                    start = Offset(0f, 0.5f),
                    end = Offset(size.width, 0.5f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(LuSparkles, null, Modifier.size(14.dp), tint = Color(0xFFF59E0B))
                    Text(
                        if (en) "Total Auto-Deducted" else "الإجمالي المخصوم تلقائياً",
                        color = titleCol,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    if (grandTotal > 0.0) "${"%.3f".format(java.util.Locale.US, grandTotal)} $curLabel"
                    else if (en) "0.00 points" else "0.00 نقطة",
                    color = totalValCol,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        // Expanded Technical Audit Log (GC-037)
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(auditBg)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (en) "Transaction Ref:" else "معرف المعاملة الذرية:",
                            color = auditTextCol,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            receipt.receiptId,
                            color = auditValCol,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                    }
                    if ((UserFlags.admin || UserTier.isAdmin) && (breakdown.code.inputTokens ?: 0) > 0) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (en) "Input/Output Tokens:" else "رموز الإدخال / الإخراج:",
                                color = auditTextCol,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                "${breakdown.code.inputTokens} in / ${breakdown.code.outputTokens ?: 0} out",
                                color = auditTextCol,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.End,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                    if (breakdown.images.slots.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                if (en) "Injected Image Slots:" else "فتحات الصور المحقونة:",
                                color = auditTextCol,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                breakdown.images.slots.joinToString(", "),
                                color = auditTextCol,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                            )
                        }
                    }
                    if (breakdown.videos.slots.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                if (en) "Injected Video Slots:" else "فتحات الفيديو المحقونة:",
                                color = auditTextCol,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                breakdown.videos.slots.joinToString(", "),
                                color = auditTextCol,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                            )
                        }
                    }
                    Row(
                        Modifier.padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // The atomic-reconciliation claim is shown only when the server explicitly
                        // confirms it; otherwise a neutral receipt-issued line avoids false certainty.
                        if (receipt.reconciled) {
                            Icon(LuCheckCircle2, null, Modifier.size(10.dp), tint = Color(0xFF10B981))
                            Text(
                                if (en) "Atomically reconciled in Firestore ledger." else "تم اعتماد الخصم ذرياً في دفتر حسابات فايرستور دون تكرار.",
                                color = metaCol,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        } else {
                            Icon(LuCheckCircle2, null, Modifier.size(10.dp), tint = metaCol)
                            Text(
                                if (en) "Receipt issued — ledger confirmation pending." else "تم إصدار الإيصال — بانتظار تأكيد الخصم في الدفتر.",
                                color = metaCol,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }
    }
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
    val toolUseTok = MsgExtrasStore.toolUseTokens(msgId)
    val usageLines = MsgExtrasStore.usageLines(msgId)
    val waived = MsgExtrasStore.usageWaived(msgId)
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
            val costTxt = if (waived && (cost == null || cost == 0.0)) (if (en) "Waived" else "مُعفى") else (cost?.let { fmtPointsWithCount(it) } ?: "—")
            val pillAccent = if (waived && (cost == null || cost == 0.0)) W.emerald else W.amber
            val pillTextCol = if (waived && (cost == null || cost == 0.0)) W.emerald else W.amber700
            MenuRow(
                icon = { Image(painterResource(R.drawable.naje_coins), null, Modifier.size(20.dp)) },
                label = if (en) "Message cost" else "تكلفة الرسالة",
                trailing = {
                    Text(
                        costTxt,
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(pillAccent.copy(alpha = .15f))
                            .border(1.dp, pillAccent.copy(alpha = .25f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        color = pillTextCol,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                },
            ) { showCost = !showCost }
            AnimatedVisibility(showCost) {
                val hasUsage = tokensIn != null || tokensOut != null || (cachedTok ?: 0) > 0 || (thoughtsTok ?: 0) > 0 || (toolUseTok ?: 0) > 0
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (en) "Message cost" else "تكلفة الرسالة", color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(costTxt, color = if (waived) W.emerald else if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (waived) {
                        Text(
                            if (en) "Waived (Admin account)" else "مُعفى من الخصم (حساب إداري)",
                            color = W.emerald,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    val isAdmin = UserFlags.admin || UserTier.isAdmin
                    if (isAdmin && hasUsage) {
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
                            if ((toolUseTok ?: 0) > 0) {
                                Text(if (en) "Tool results: $toolUseTok" else "نتائج الأدوات: $toolUseTok", color = tokCol, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (isAdmin && usageLines.isNotEmpty()) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0xFF27272A) else Color(0xB3E4E4E7)))
                        val tokCol = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            usageLines.forEach { ln ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(if (en) USAGE_KIND_EN[ln.kind] ?: ln.labelAr else ln.labelAr, color = tokCol, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    Text(fmtPointsWithCount(ln.points), color = tokCol, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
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

/** Exact AI Studio `getSameTypeStartLabel` from startChatSession.ts. */
fun sameTypeStartLabel(type: String?, en: Boolean = Lang.en): String = when (type.orEmpty()) {
    "image" -> if (en) "Start Image Chat" else "بدء دردشة توليد الصور"
    "video" -> if (en) "Start Video Chat" else "بدء دردشة توليد الفيديو"
    "voice" -> if (en) "Start Voice Studio" else "بدء دردشة استوديو الصوت"
    "build", "najeBuild", "naje-build" -> if (en) "Start Naje Build" else "بدء دردشة ناجي بيلد"
    "uidesign", "ui", "ui-design" -> if (en) "Start UI Design" else "بدء تصميم الواجهات"
    "document" -> if (en) "Start Document Chat" else "بدء دردشة المستندات"
    "design" -> if (en) "Start Creative Design" else "بدء دردشة التصميم الإبداعي"
    "cv", "najeCv" -> if (en) "Start CV Chat" else "بدء دردشة السيرة الذاتية"
    "developer", "dev", "najeDeveloper" -> if (en) "Start Developer Chat" else "بدء دردشة مطور ناجي"
    "source", "najeSource" -> if (en) "Start Source Chat" else "بدء دردشة ناجي من مصادرك"
    "prompt", "najePrompt" -> if (en) "Start Prompt Chat" else "بدء دردشة هندسة الأوامر"
    "agent" -> if (en) "Start Naje Agent" else "بدء دردشة وكيل ناجي"
    "brand", "najeBrand" -> if (en) "Start Brand Identity" else "بدء دردشة الهوية البصرية"
    else -> if (en) "Start Text Chat" else "بدء دردشة نصية"
}

/**
 * G1-008 / G1-012 / G1-062 / G1-073: 1:1 port of AI Studio `ChatOptionsMenu.tsx`.
 * Uses Material3 `ModalBottomSheet` (drag handle 40×4dp, rounded-t-3xl, bg-white dark:#1a1c22, swipe/scrim/Escape dismiss)
 * with exact menu rows & icons, and `SetCard`-styled modals for Rename (autoFocus, rounded-xl, disabled Save when empty),
 * Add to Project, and Delete confirmation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatOptionsMenuSheet(
    chatId: String?,
    chatTitle: String,
    chatType: String = "text",
    isPinned: Boolean = false,
    hasMessages: Boolean = true,
    transcript: String = "",
    preview: Boolean = false,
    showMemory: Boolean = false,
    initialModal: String? = null,
    onNewPrimary: (() -> Unit)? = null,
    onNewSameType: (() -> Unit)? = null,
    onTitleUpdated: (String) -> Unit = {},
    onPinToggled: (Boolean) -> Unit = {},
    onDeleted: () -> Unit = {},
    onChanged: () -> Unit = {},
    /** Extra rows (archive, export) supplied by the caller; `close` hides this sheet. */
    extraRows: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    dismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = IsDark
    val en = Lang.en
    val isLocal = chatId?.startsWith("android-") == true
    val displayTitle = chatTitle.ifBlank { if (en) "Chat" else "محادثة" }

    var showMenuSheet by remember { mutableStateOf(initialModal == null) }
    var showShareLink by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf<String?>(initialModal) }

    var renameText by remember(chatTitle) { mutableStateOf(chatTitle) }
    var isRenaming by remember { mutableStateOf(false) }

    var projects by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loadingProjects by remember { mutableStateOf(false) }
    var selectedProjectId by remember { mutableStateOf("none") }
    var isAssigningProject by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    fun saveRename() {
        val trimmed = renameText.trim()
        if (trimmed.isEmpty() || isRenaming) return
        if (preview || chatId == null) {
            onTitleUpdated(trimmed)
            if (CurrentChat.id == chatId) CurrentChat.title = trimmed
            onChanged()
            dismiss()
            return
        }
        isRenaming = true
        scope.launch {
            val res = runCatching {
                if (isLocal) {
                    Local.renameChat(ctx, chatId, trimmed)
                } else {
                    Backend.fsPatch("chats", chatId, JSONObject().put("title", trimmed))
                    ChatCache.rename(ctx, chatId, trimmed)
                }
            }
            isRenaming = false
            if (res.isSuccess) {
                if (CurrentChat.id == chatId) CurrentChat.title = trimmed
                onTitleUpdated(trimmed)
                onChanged()
                android.widget.Toast.makeText(
                    ctx,
                    if (en) "Chat renamed successfully" else "انحفظ العنوان الجديد",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
                dismiss()
            } else {
                android.widget.Toast.makeText(
                    ctx,
                    if (en) "Failed to rename chat" else "ما زبط تعديل العنوان، جرّب كمان مرة",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun togglePin() {
        val target = !isPinned
        dismiss()
        if (preview || chatId == null || isLocal) {
            onPinToggled(target)
            onChanged()
            return
        }
        scope.launch {
            val res = runCatching {
                Backend.fsPatch("chats", chatId, JSONObject().put("isPinned", target))
            }
            if (res.isSuccess) {
                if (CurrentChat.id == chatId) CurrentChat.pinned = target
                onPinToggled(target)
                onChanged()
                android.widget.Toast.makeText(
                    ctx,
                    if (target) (if (en) "Chat pinned" else "تثبّتت المحادثة فوق")
                    else (if (en) "Chat unpinned" else "انفك تثبيت المحادثة"),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            } else {
                android.widget.Toast.makeText(
                    ctx,
                    if (en) "Failed to update pin" else "ما زبط تحديث التثبيت",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun openProjectModal() {
        showMenuSheet = false
        activeModal = "project"
        if (preview || chatId == null) return
        loadingProjects = true
        scope.launch {
            val list = runCatching {
                Backend.fsQuery("projects", mapOf("ownerId" to (Backend.uid ?: "")))
                    .map { p -> p.optString("_id") to p.optString("name").ifBlank { if (en) "Project" else "مشروع" } }
                    .filter { it.first.isNotBlank() }
            }.getOrDefault(emptyList())
            val curProj = runCatching { Backend.fsGet("chats", chatId).optString("projectId").orEmpty() }.getOrDefault("")
            projects = list
            selectedProjectId = curProj.ifBlank { "none" }
            loadingProjects = false
        }
    }

    fun saveProject() {
        if (isAssigningProject) return
        if (preview || chatId == null) {
            onChanged()
            dismiss()
            return
        }
        isAssigningProject = true
        scope.launch {
            val targetId = if (selectedProjectId == "none") "" else selectedProjectId
            val res = runCatching {
                Backend.fsPatch("chats", chatId, JSONObject().put("projectId", targetId))
            }
            isAssigningProject = false
            if (res.isSuccess) {
                onChanged()
                android.widget.Toast.makeText(
                    ctx,
                    if (targetId.isNotBlank()) (if (en) "Chat added to project" else "انضافت المحادثة للمشروع")
                    else (if (en) "Chat removed from project" else "انشالت المحادثة من المشروع"),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
                dismiss()
            } else {
                android.widget.Toast.makeText(
                    ctx,
                    if (en) "Failed to assign project" else "ما زبط نقل المحادثة",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    if (showMenuSheet) {
        val enterAnim = remember { Animatable(if (preview) 1f else 0f) }
        LaunchedEffect(Unit) { if (!preview) enterAnim.animateTo(1f, DrawerSheetSpring) }
        val sheetBg = if (dark) Color(0xFF1A1C22) else Color.White
        val dividerCol = if (dark) Color(0xCC27272A) else Color(0xFFF4F4F5)
        val rowText = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46)
        val iconMuted = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
        val emeraldTint = if (dark) Color(0xFF34D399) else Color(0xFF059669)
        val roseText = if (dark) Color(0xFFFB7185) else Color(0xFFE11D48)

        ModalBottomSheet(
            onDismissRequest = {
                showMenuSheet = false
                if (activeModal == null) dismiss()
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = sheetBg,
            scrimColor = Color.Black.copy(alpha = 0.4f),
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
            dragHandle = {
                Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(40.dp, 4.dp).clip(CircleShape).background(if (dark) Color(0xFF3F3F46) else Color(0xFFD4D4D8)))
                }
            },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { ev ->
                        if (ev.key == Key.Escape && ev.type == KeyEventType.KeyUp) {
                            showMenuSheet = false
                            dismiss()
                            true
                        } else false
                    }
                    .graphicsLayer {
                        val t = enterAnim.value
                        alpha = t
                        translationY = (1f - t) * 20f * density
                        val sc = 0.96f + 0.04f * t
                        scaleX = sc
                        scaleY = sc
                    }
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                // Header: Chat Title + X button
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        displayTitle,
                        Modifier.weight(1f).padding(end = 8.dp),
                        color = Tw.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    WIconBtn(LuX, if (en) "Close" else "إغلاق", 28.dp, 16.dp, Tw.subtle) {
                        showMenuSheet = false
                        dismiss()
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(dividerCol))
                Spacer(Modifier.height(4.dp))

                @Composable
                fun optRow(
                    icon: ImageVector,
                    label: String,
                    textColor: Color = rowText,
                    iconTint: Color = iconMuted,
                    bold: Boolean = false,
                    onClick: () -> Unit,
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onClick)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(icon, null, Modifier.size(16.dp), tint = iconTint)
                        Text(
                            label,
                            Modifier.weight(1f),
                            color = textColor,
                            fontSize = 12.sp,
                            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 0a. Start New Primary Chat
                if (onNewPrimary != null) {
                    optRow(
                        icon = LuMessageSquarePlus,
                        label = if (en) "Start New Chat" else "بدء دردشة جديدة",
                        textColor = Tw.ink,
                        iconTint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                        bold = true,
                    ) {
                        showMenuSheet = false
                        dismiss()
                        onNewPrimary()
                    }
                }

                // 0b. Start New Chat of Same Type
                if (onNewSameType != null) {
                    optRow(
                        icon = LuNewChat,
                        label = sameTypeStartLabel(chatType, en),
                        textColor = Tw.ink,
                        iconTint = emeraldTint,
                        bold = true,
                    ) {
                        showMenuSheet = false
                        dismiss()
                        onNewSameType()
                    }
                }

                if (onNewPrimary != null || onNewSameType != null) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(dividerCol))
                }

                // 1. Share
                optRow(LuShare2, if (en) "Share" else "مشاركة") {
                    showMenuSheet = false
                    dismiss()
                    runCatching {
                        ctx.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, transcript.ifBlank { displayTitle }),
                                null,
                            ),
                        )
                    }
                }

                if (!isLocal && hasMessages) {
                    optRow(LuLink, tr(R.string.cp_share_link)) {
                        showMenuSheet = false
                        showShareLink = true
                    }
                }

                if (hasMessages) {
                    // 2. Rename
                    optRow(LuPencil, if (en) "Rename" else "إعادة تسمية") {
                        renameText = chatTitle
                        showMenuSheet = false
                        activeModal = "rename"
                    }

                    // 3. Pin / Unpin
                    if (!isLocal) {
                        optRow(
                            icon = LuPin,
                            label = if (isPinned) (if (en) "Unpin" else "إلغاء التثبيت") else (if (en) "Pin" else "تثبيت"),
                            iconTint = if (isPinned) Color(0xFFF59E0B) else iconMuted,
                        ) {
                            showMenuSheet = false
                            togglePin()
                        }
                    }

                    // Memory (preserve existing Android feature in chat header menu)
                    if (showMemory) {
                        optRow(Icons.Outlined.Psychology, if (en) "Memory" else "الذاكرة") {
                            showMenuSheet = false
                            activeModal = "memory"
                        }
                    }

                    // 4. Add to project
                    if (!isLocal) {
                        optRow(LuFolderPlus, if (en) "Add to project" else "إضافة إلى مشروع") {
                            openProjectModal()
                        }
                    }
                }

                extraRows?.invoke(this) { showMenuSheet = false; dismiss() }

                // 5. Add to home screen
                optRow(LuHouse, if (en) "Add to home" else "إضافة إلى الشاشة الرئيسية") {
                    showMenuSheet = false
                    dismiss()
                    toastPinResult(ctx, pinShortcut(ctx, chatId, displayTitle))
                }

                if (hasMessages) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(dividerCol))
                    // 6. Delete (Red)
                    optRow(
                        icon = LuTrash2,
                        label = if (en) "Delete" else "حذف",
                        textColor = roseText,
                        iconTint = Color(0xFFF43F5E),
                    ) {
                        showMenuSheet = false
                        activeModal = "delete"
                    }
                }
            }
        }
    }

    if (showShareLink) {
        ShareLinkSheet(chatId, displayTitle) { showShareLink = false; dismiss() }
    }

    // Centered modal container matching ChatOptionsMenu.tsx (scale 0.95->1, 180ms easeOut, SetCard surface)
    @Composable
    fun OptionCenterModal(onDismissModal: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
        val mAnim = remember { Animatable(if (preview) 1f else 0f) }
        LaunchedEffect(Unit) { if (!preview) mAnim.animateTo(1f, tween(180, easing = MotionEaseOut)) }
        Dialog(
            onDismissRequest = onDismissModal,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f * mAnim.value))
                    .clickable(remember { MutableInteractionSource() }, null, onClick = onDismissModal)
                    .imePadding()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .widthIn(max = 384.dp)
                        .graphicsLayer {
                            val t = mAnim.value
                            alpha = t
                            val s = 0.95f + 0.05f * t
                            scaleX = s
                            scaleY = s
                        }
                        .onPreviewKeyEvent { ev ->
                            if (ev.key == Key.Escape && ev.type == KeyEventType.KeyUp) {
                                onDismissModal()
                                true
                            } else false
                        }
                        .clickable(remember { MutableInteractionSource() }, null) {},
                ) {
                    SetCard(Modifier.padding(20.dp), content = content)
                }
            }
        }
    }

    // Rename Modal (G1-012 / G1-073: SetCard + autoFocus rounded-xl input + disabled Save if empty + Firestore update)
    if (activeModal == "rename") {
        val focusReq = remember { FocusRequester() }
        LaunchedEffect(Unit) { if (!preview) runCatching { focusReq.requestFocus() } }
        OptionCenterModal(onDismissModal = { if (!isRenaming) dismiss() }) {
            Text(
                if (en) "Rename Chat" else "إعادة تسمية المحادثة",
                color = Tw.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = renameText,
                onValueChange = { renameText = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focusReq),
                singleLine = true,
                placeholder = {
                    Text(
                        if (en) "Enter chat title..." else "اكتب عنوان المحادثة...",
                        fontSize = 12.sp,
                        color = Tw.muted,
                    )
                },
                textStyle = TextStyle(fontSize = 13.sp, color = Tw.ink),
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { saveRename() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = if (dark) Color(0xFF27272A) else Color(0xFFFAFAFA),
                    unfocusedContainerColor = if (dark) Color(0xFF27272A) else Color(0xFFFAFAFA),
                    focusedBorderColor = if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA),
                    unfocusedBorderColor = if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7),
                    focusedTextColor = Tw.ink,
                    unfocusedTextColor = Tw.ink,
                    cursorColor = Tw.ink,
                ),
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isRenaming) { dismiss() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        if (en) "Cancel" else "إلغاء",
                        color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                val canSave = renameText.isNotBlank() && !isRenaming
                val saveBg = if (dark) Color.White else Color(0xFF18181B)
                val saveFg = if (dark) Color(0xFF18181B) else Color.White
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(saveBg.copy(alpha = if (canSave) 1f else 0.5f))
                        .clickable(enabled = canSave) { saveRename() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isRenaming) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = saveFg)
                    } else {
                        Text(
                            if (en) "Save" else "حفظ",
                            color = saveFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    // Add / Move to Project Modal
    if (activeModal == "project") {
        OptionCenterModal(onDismissModal = { if (!isAssigningProject) dismiss() }) {
            Text(
                if (en) "Add to Project" else "إضافة إلى مشروع",
                color = Tw.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (en) "Select a project to move this chat into:" else "اختر المشروع اللي بدك تنقل المحادثة إله:",
                color = Tw.muted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(14.dp))
            if (loadingProjects) {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Tw.muted)
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 224.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    @Composable
                    fun projectOption(pid: String, name: String) {
                        val sel = selectedProjectId == pid
                        val optShape = RoundedCornerShape(12.dp)
                        val optBorder = if (sel) Tw.ink else if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
                        val optBg = if (sel) (if (dark) Color(0xFF27272A) else Color(0xFFFAFAFA)) else Color.Transparent
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(optShape)
                                .background(optBg)
                                .border(1.dp, optBorder, optShape)
                                .clickable { selectedProjectId = pid }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                name,
                                Modifier.weight(1f).padding(end = 8.dp),
                                color = Tw.text800,
                                fontSize = 12.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            RadioButton(
                                selected = sel,
                                onClick = { selectedProjectId = pid },
                                colors = RadioButtonDefaults.colors(selectedColor = Tw.ink, unselectedColor = Tw.muted),
                            )
                        }
                    }
                    projectOption("none", if (en) "No project (General)" else "بدون مشروع (عام)")
                    projects.forEach { (pid, pname) -> projectOption(pid, pname) }
                    if (projects.isEmpty()) {
                        Text(
                            if (en) "No projects found" else "ما في مشاريع بعد",
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            color = Tw.subtle,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isAssigningProject) { dismiss() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(if (en) "Cancel" else "إلغاء", color = Tw.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                val saveBg = if (dark) Color.White else Color(0xFF18181B)
                val saveFg = if (dark) Color(0xFF18181B) else Color.White
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(saveBg.copy(alpha = if (isAssigningProject) 0.5f else 1f))
                        .clickable(enabled = !isAssigningProject) { saveProject() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isAssigningProject) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = saveFg)
                    } else {
                        Text(if (en) "Save" else "تأكيد", color = saveFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Memory Panel Modal (preserves existing Android chat memory feature)
    if (activeModal == "memory") {
        ModalBottomSheet(
            onDismissRequest = dismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = if (dark) Color(0xFF1A1C22) else Color.White,
            scrimColor = Color.Black.copy(alpha = 0.4f),
            dragHandle = {
                Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(40.dp, 4.dp).clip(CircleShape).background(if (dark) Color(0xFF3F3F46) else Color(0xFFD4D4D8)))
                }
            },
        ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(max = 460.dp)) {
                ChatMemoryPanel()
            }
        }
    }

    // Delete Confirmation Modal
    if (activeModal == "delete") {
        OptionCenterModal(onDismissModal = { if (!isDeleting) dismiss() }) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0x994C0519) else Color(0xFFFFE4E6)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuAlertTriangle, null, Modifier.size(20.dp), tint = if (dark) Color(0xFFFB7185) else Color(0xFFE11D48))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                if (en) "Delete Chat?" else "حذف المحادثة نهائياً؟",
                color = Tw.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (en) "This conversation and all its messages will be permanently deleted. This action cannot be undone."
                else "رح تنحذف هالمحادثة وكل رسائلها وسجلاتها نهائياً، وما في رجعة عن هالخطوة.",
                color = Tw.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isDeleting) { dismiss() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(if (en) "Cancel" else "إلغاء", color = Tw.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE11D48).copy(alpha = if (isDeleting) 0.5f else 1f))
                        .clickable(enabled = !isDeleting) {
                            if (chatId == null || preview) {
                                onDeleted()
                                onChanged()
                                dismiss()
                                return@clickable
                            }
                            isDeleting = true
                            scope.launch {
                                val res = PendingChatDelete.deleteNow(chatId, chatType, ctx.applicationContext)
                                isDeleting = false
                                if (res.isSuccess) {
                                    android.widget.Toast.makeText(
                                        ctx,
                                        if (en) "Chat deleted" else "تم حذف المحادثة",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                    onDeleted()
                                    onChanged()
                                    dismiss()
                                } else {
                                    android.widget.Toast.makeText(
                                        ctx,
                                        if (en) "Couldn't delete the chat. Try again." else "ما زبط حذف المحادثة، جرّب كمان مرة",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text(if (en) "Delete" else "نعم، احذف", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Header chat options sheet (3-dots menu in chat TopBar): delegates to exact ChatOptionsMenuSheet port. */
@Composable fun ConversationSheet(
    preview: Boolean,
    onNew: () -> Unit,
    currentType: String = "text",
    hasMessages: Boolean = true,
    onNewPrimary: (() -> Unit)? = null,
    onNewSameType: (() -> Unit)? = null,
    dismiss: () -> Unit,
) {
    ChatOptionsMenuSheet(
        chatId = CurrentChat.id,
        chatTitle = CurrentChat.title.ifBlank { if (Lang.en) "New chat" else "محادثة جديدة" },
        chatType = currentType,
        isPinned = CurrentChat.pinned,
        hasMessages = hasMessages,
        transcript = CurrentChat.transcript,
        preview = preview,
        showMemory = true,
        initialModal = if (preview && PreviewFlags.sub == "rename") "rename" else null,
        onNewPrimary = onNewPrimary ?: onNew,
        onNewSameType = onNewSameType ?: onNew,
        onTitleUpdated = { CurrentChat.title = it },
        onPinToggled = { CurrentChat.pinned = it },
        onDeleted = onNew,
        extraRows = { close -> ChatExportActionRow(CurrentChat.id, CurrentChat.title, close) },
        dismiss = dismiss,
    )
}

@Composable fun WPill(label: String, primary: Boolean, modifier: Modifier = Modifier, danger: Boolean = false, onClick: () -> Unit) =
    Box(modifier.height(36.dp).clip(RoundedCornerShape(12.dp)).background(when { danger -> W.rose; primary -> W.ink; else -> W.zinc100 }).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = if (primary || danger) (if (danger) Color.White else W.inverse) else W.zinc700, fontSize = 12.sp, fontWeight = FontWeight.Bold) }

/** Result of an "Add to home screen" pin request (surfaces silently-failing launchers to the user). */
enum class PinShortcutResult { PINNED, UNSUPPORTED, FAILED }

private fun pinShortcut(ctx: android.content.Context, id: String?, title: String): PinShortcutResult = runCatching {
    val sm = ctx.getSystemService(android.content.pm.ShortcutManager::class.java) ?: return@runCatching PinShortcutResult.UNSUPPORTED
    if (!sm.isRequestPinShortcutSupported) return@runCatching PinShortcutResult.UNSUPPORTED
    // Never build a shortcut to `/chat?chat=` (empty id) — fall back to the home route.
    val link = if (id.isNullOrBlank()) "/chat" else "/chat?chat=$id"
    val i = android.content.Intent(ctx, MainActivity::class.java).setAction(android.content.Intent.ACTION_VIEW).putExtra("naje_link", link)
    sm.requestPinShortcut(android.content.pm.ShortcutInfo.Builder(ctx, "chat_" + (id?.takeIf { it.isNotBlank() } ?: "new")).setShortLabel(title.take(24)).setIcon(android.graphics.drawable.Icon.createWithResource(ctx, R.mipmap.ic_launcher)).setIntent(i).build(), null)
    PinShortcutResult.PINNED
}.getOrDefault(PinShortcutResult.FAILED)

/** Toast feedback for the pin request (silent `requestPinShortcut` leaves users guessing otherwise). */
private fun toastPinResult(ctx: android.content.Context, res: PinShortcutResult) {
    val msg = when (res) {
        PinShortcutResult.PINNED -> if (Lang.en) "Shortcut request sent — confirm it on your home screen." else "تم إرسال طلب الاختصار — أكّده من شاشتك الرئيسية."
        PinShortcutResult.UNSUPPORTED -> if (Lang.en) "Your launcher doesn't support pinning shortcuts." else "مشغّل جهازك ما بيدعم تثبيت الاختصارات."
        PinShortcutResult.FAILED -> if (Lang.en) "Couldn't create the shortcut. Try sharing the link instead." else "ما قدرنا ننشئ الاختصار. جرّب مشاركة الرابط بدلاً من ذلك."
    }
    android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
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
    // Metering v3: the live balance lives only here. One fetch when the drawer opens (TTL-guarded);
    // streams, purchases and deductions push fresh values via LiveBalance.set, so no polling loop.
    val bal: Double? = if (preview) (LiveBalance.value ?: 9880.0) else LiveBalance.value
    LaunchedEffect(open) { if (!preview && open) LiveBalance.refreshIfStale() }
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
    val (ic, c) = when (type) {
        "image" -> LuImage to Color(0xFFDB2777)
        "video" -> LuFilm to Color(0xFF7C3AED)
        "build", "najeBuild", "naje-build" -> LuHammer to Color(0xFF18181B)
        "agent", "najeAgent", "naje-agent" -> LuBotIcon to Color(0xFF4F46E5)
        "developer", "dev", "najeDeveloper" -> LuCode2 to Color(0xFF059669)
        "uidesign", "ui", "ui-design" -> LuLayoutPanel to Color(0xFF0284C7)
        "voice" -> LuMic to Color(0xFFEA580C)
        "document" -> LuFileText to Color(0xFF0891B2)
        "text", "general" -> LuSparkles to Color(0xFF2563EB)
        "brand" -> LuPalette to Color(0xFFC2410C)
        else -> LuLayoutGrid to W.icon
    }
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
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 600.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (isWide) 16.dp else 4.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (en) "Smart Voice Studio" else "استوديو الصوت الذكي", color = Tw.ink, fontSize = if (isWide) 36.sp else 24.sp, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center)
            Text(
                if (en) "Write your script for studio audio generation, or enable the dual-speaker icon for automatic turn switching on each new line."
                else "اكتب النص المطلوب تحويله إلى صوت استوديو، أو فعّل أيقونة الشخصين لإدارة حوار ثنائي بتبديل تلقائي عند كل سطر جديد.",
                Modifier.padding(top = 6.dp, bottom = if (isWide) 24.dp else 12.dp).widthIn(max = if (isWide) 512.dp else 360.dp),
                color = Tw.muted,
                fontSize = if (isWide) 14.sp else 12.sp,
                lineHeight = if (isWide) 21.sp else 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 4,
            )
            if (isWide) {
                FlowRow(Modifier.fillMaxWidth().widthIn(max = 576.dp).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    starters.forEach { v -> StarterChip(v.label, v.icon, wide = true) { onPick(v.prompt, v.dual) } }
                }
            } else {
                Column(Modifier.fillMaxWidth().widthIn(max = 360.dp).padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    starters.chunked(2).forEach { row ->
                        if (row.size == 1) {
                            val v = row[0]
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                                Box(Modifier.fillMaxWidth(0.5f)) {
                                    StarterChip(v.label, v.icon, fill = true, wide = false) { onPick(v.prompt, v.dual) }
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { v -> Box(Modifier.weight(1f)) { StarterChip(v.label, v.icon, fill = true, wide = false) { onPick(v.prompt, v.dual) } } }
                            }
                        }
                    }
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

private fun errorHeaderIcon(key: String): ImageVector = when (key.lowercase(java.util.Locale.ROOT)) {
    "shield" -> Icons.Outlined.VerifiedUser
    "quota" -> Icons.Outlined.Speed
    "wallet" -> Icons.Outlined.AccountBalanceWallet
    "folder" -> Icons.Outlined.Folder
    "document" -> Icons.Outlined.Description
    "globe" -> LuGlobe
    "gear" -> LuSettings
    "cpu" -> Icons.Outlined.Memory
    else -> Icons.Outlined.WarningAmber
}

/** 1:1 port of AI Studio `statusFormatter.ts:parseAndCategorizeErrorSync` + `formatProfessionalError`. */
fun formatNajeErrorJson(ctx: android.content.Context, rawError: String): String {
    val trimmed = rawError.trimStart()
    if (trimmed.startsWith("__NAJE_ERROR_JSON__:")) return trimmed
    val errStr = rawError.ifBlank { "Unknown error" }
    val lower = errStr.lowercase(java.util.Locale.ROOT)
    val en = Lang.en

    fun buildErr(kind: String, icon: String): JSONObject {
        val title = WebData.t(ctx, "chatui.err.$kind.title", WebData.t(ctx, "chatui.errCard.title", if (en) "Unexpected technical issue" else "صار خطأ فني غير متوقّع"))
        val intro = WebData.t(ctx, "chatui.err.$kind.intro", WebData.t(ctx, "chatui.errCard.intro", if (en) "Sorry — the system hit a technical problem while running your request." else "نعتذر منك، صارت مشكلة فنية وقت تنفيذ طلبك."))
        val explanation = WebData.t(ctx, "chatui.err.$kind.explanation", WebData.t(ctx, "chatui.errCard.explanation", if (en) "We couldn't identify the error precisely. Please try again later." else "ما قدرنا نحدّد سبب المشكلة بالضبط، جرّب كمان شوي."))
        val sols = listOf(
            WebData.t(ctx, "chatui.err.$kind.s1", ""),
            WebData.t(ctx, "chatui.err.$kind.s2", ""),
            WebData.t(ctx, "chatui.err.$kind.s3", ""),
        ).filter { it.isNotBlank() && !it.startsWith("chatui.err.") }
        return JSONObject()
            .put("title", title)
            .put("emoji", icon)
            .put("icon", icon)
            .put("intro", intro)
            .put("explanation", explanation)
            .put("solutions", JSONArray(sols))
            .put("errorStr", errStr)
    }

    val obj: JSONObject = when {
        listOf("quota", "rate limit", "resource_exhausted", "429", "exceeded your current quota", "limit exceeded").any { it in lower } ->
            buildErr("quota", "quota")
        listOf("safety", "block", "harmful", "flagged", "unacceptable", "حظر", "مخالفته", "فحص أمني", "الفحص الأمني").any { it in lower } ->
            buildErr("safety", "shield")
        listOf("permission_denied", "permission", "unauthorized", "403", "denied access", "billing", "requires billing", "صلاحيات", "غير مصرح").any { it in lower } ->
            buildErr("permission", "warning")
        listOf("balance", "insufficient", "غير كاف", "لا يغطي", "402").any { it in lower } &&
            listOf("permission", "403", "فشل خصم", "خصم الرصيد", "تحديث الرصيد").none { it in lower } ->
            buildErr("balance", "wallet")
        listOf("unsupported file format", "corrupt file", "invalid uploaded file", "file size exceeds", "ملف مرفق", "الملفات المرفقة", "تنسيق الملف المرفوع", "حجم الملف المرفوع").any { it in lower } ->
            buildErr("file", "folder")
        listOf("تعذر إنشاء الملف", "تعذّر إنشاء الملف", "توليد المستند", "إنشاء المستند", "docx_corrupt", "pptx_corrupt", "pdf_corrupt", "empty pdf").any { it in lower } ->
            buildErr("doc", "document")
        listOf("timeout", "network", "fetch", "connect", "502", "503", "504", "529", "cloud", "overloaded", "retryable", "unavailable", "مهلة الاتصال", "الاتصال").any { it in lower } ->
            buildErr("network", "globe")
        listOf("تعذّر قراءة رد النموذج", "قراءة رد النموذج", "تعذّر إكمال الاستجابة", "تعذر إكمال الاستجابة", "لم يتم خصم أي نقاط", "ما انخصم أي نقاط", "high demand", "spikes in demand", "stream ended", "empty response").any { it in lower } ->
            buildErr("stream", "cpu")
        listOf("capability_unknown", "profile_unavailable", "skill_revoked", "skill_unknown", "cost_approval_required", "validation_failed", "القدرة غير متاحة", "تأكيد وموافقة المستخدم").any { it in lower } ->
            JSONObject()
                .put("title", if (en) "Capability & package limits" else "حدود تشغيل القدرات والحزم التخصصية")
                .put("emoji", "shield")
                .put("icon", "shield")
                .put("intro", if (en) "This tool was paused or blocked by safety policies or resource limits." else "توقّف تشغيل الأداة بسبب سياسات الأمان أو قيود الموارد.")
                // Never surface the raw server error to the user: fixed localized copy only.
                // The raw text stays in `errorStr` for the admin-only dev log (scrubbed at display time).
                .put("explanation", if (en) {
                    "The tool could not run because of its current access or resource limits."
                } else {
                    "ما قدرنا نشغّل الأداة بسبب صلاحياتها أو حدود الموارد الحالية."
                })
                .put("supportCode", "capability_unknown")
                .put("solutions", JSONArray(if (en) listOf(
                    "Check that the capability package is enabled.",
                    "Use Standard quality for lighter execution.",
                    "Make sure you have enough balance to run this tool.",
                ) else listOf(
                    "تأكّد إنه الحزمة مفعّلة وموافق على تشغيلها.",
                    "جرّب خيار جودة قياسي (Standard) لتشغيل أخف.",
                    "تأكّد إنه عندك رصيد كافي لتشغيل الأداة.",
                )))
                .put("errorStr", errStr)
        else -> buildErr("unknown", "gear")
    }
    return "__NAJE_ERROR_JSON__:$obj"
}

/** GC-030: Empty-response server SSE error with `refunded: true` — clearly tells the user no points were deducted. */
fun formatRefundedErrorJson(rawError: String): String {
    val en = Lang.en
    val obj = JSONObject()
        .put("title", if (en) "Couldn't complete the reply" else "ما قدرنا نكمّل الرد")
        .put("emoji", "cpu")
        .put("icon", "cpu")
        .put("intro", if (en) "No points were charged — your balance was not touched." else "ما انخصم أي نقاط من رصيدك.")
        .put("explanation", if (en) "The reply came back empty, so nothing was billed. Try sending your request again." else "الرد رجع فاضي فما انخصم أي شي من رصيدك. جرّب تبعت طلبك مرة تانية.")
        .put("solutions", JSONArray(if (en) listOf(
            "Tap Try again in a moment.",
            "If the prompt is long, try splitting it into smaller steps.",
        ) else listOf(
            "اضغط إعادة المحاولة كمان شوي.",
            "إذا الطلب طويل، جرّب تقسّمه لخطوات أصغر.",
        )))
        .put("errorStr", rawError.ifBlank { if (en) "Empty response (refunded)" else "تعذّر إكمال الاستجابة. لم يتم خصم أي نقاط." })
    return "__NAJE_ERROR_JSON__:$obj"
}

/** G2-105: Insufficient balance rendered through NajeErrorCard (`wallet` icon + exact `chatui.err.balance.*` solutions + Top up CTA). */
@Composable fun NajeInsufficientErrorCard(ins: Insufficient, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val en = Lang.en
    val payload = remember(ins, en) {
        val title = WebData.t(ctx, "chatui.err.balance.title", if (en) "Not enough points for this action" else "رصيد النقاط المتاح ما بكفّي للعملية")
        val intro = ins.message.ifBlank { WebData.t(ctx, "chatui.err.balance.intro", if (en) "Notice: your current point balance does not cover this request." else "تنبيه: رصيد النقاط الحالي ما بغطي تكلفة هالطلب.") }
        val explanation = WebData.t(ctx, "chatui.err.balance.explanation", if (en) "Advanced processing uses points to cover cloud compute." else "العمليات المتقدمة بتحتاج نقاط لتغطية تكلفة المعالجة السحابية.")
        val sols = listOf(
            WebData.t(ctx, "chatui.err.balance.s1", if (en) "Check the approximate cost and adjust the scope." else "راجع حجم الطلب وخفّف الخيارات إذا بتحب."),
            WebData.t(ctx, "chatui.err.balance.s2", if (en) "Top up your points from the billing and plans page." else "اشحن رصيد حسابك بنقاط إضافية من صفحة الباقات."),
            WebData.t(ctx, "chatui.err.balance.s3", if (en) "Use lighter models or fewer pages/slides to lower cost." else "استخدم النماذج الأساسية أو قلّل عدد الصفحات والشرائح."),
        )
        "__NAJE_ERROR_JSON__:" + JSONObject()
            .put("icon", "wallet")
            .put("emoji", "wallet")
            .put("title", title)
            .put("intro", intro)
            .put("explanation", explanation)
            .put("solutions", JSONArray(sols))
            .toString()
    }
    NajeErrorCard(
        jsonContent = payload,
        modifier = modifier,
        primaryCta = (if (en) "Top up" else "اشحن رصيدك") to { PayGate.reason = ins; PayGate.show = true },
    )
}

/** AI Studio NajeStatusCard.tsx / NajeErrorCard: rose card with icon map, status, diagnosis box, solutions, optional CTA/retry, WhatsApp CTA & admin dev log. */
@Composable fun NajeErrorCard(
    jsonContent: String,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    primaryCta: Pair<String, () -> Unit>? = null,
) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val en = Lang.en
    var devOpen by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val parsed = remember(jsonContent, en) {
        var title = WebData.t(ctx, "chatui.errCard.title", if (en) "Something unexpected went wrong" else "صار خطأ غير متوقّع")
        var iconKey = "warning"
        var intro = WebData.t(ctx, "chatui.errCard.intro", if (en) "Sorry — the system hit a technical problem while running your request." else "نعتذر منك، صارت مشكلة فنية وقت تنفيذ طلبك.")
        var explanation = WebData.t(ctx, "chatui.errCard.explanation", if (en) "We couldn't identify the error precisely. Please try again later." else "ما قدرنا نحدّد سبب المشكلة بالضبط، جرّب كمان شوي.")
        var solutions = listOf(
            WebData.t(ctx, "chatui.errCard.s1", if (en) "Refresh and try again." else "حدّث الصفحة وجرّب مرة تانية."),
            WebData.t(ctx, "chatui.errCard.s2", if (en) "Check your internet connection." else "تأكّد من اتصال الإنترنت عندك."),
        )
        var errorStr = ""
        var supportCode = ""
        runCatching {
            val clean = jsonContent.trimStart().removePrefix("__NAJE_ERROR_JSON__:")
            val o = JSONObject(clean)
            o.optString("title").takeIf { it.isNotBlank() }?.let { title = it }
            o.optString("icon").ifBlank { o.optString("emoji") }.takeIf { it.isNotBlank() }?.let { iconKey = it }
            o.optString("intro").takeIf { it.isNotBlank() }?.let { intro = it }
            o.optString("explanation").takeIf { it.isNotBlank() }?.let { explanation = it }
            o.optJSONArray("solutions")?.let { a ->
                val list = (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }
                if (list.isNotEmpty()) solutions = list
            }
            o.optString("errorStr").takeIf { it.isNotBlank() }?.let { errorStr = it }
            o.optString("supportCode").takeIf { it.isNotBlank() }?.let { supportCode = it }
        }.onFailure { errorStr = jsonContent }
        listOf(title, iconKey, intro, explanation, errorStr, supportCode) to solutions
    }
    val title = parsed.first[0]
    val iconKey = parsed.first[1]
    val intro = parsed.first[2]
    val explanation = parsed.first[3]
    val errorStr = parsed.first[4]
    val supportCode = parsed.first[5]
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
                Icon(errorHeaderIcon(iconKey), null, Modifier.size(20.dp), tint = roseAccent)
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

        // Optional Primary CTA (e.g. Top up for insufficient balance) or Retry action
        if (primaryCta != null || onRetry != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                primaryCta?.let { (label, go) ->
                    Row(
                        Modifier
                            .weight(1f)
                            .pressScale(.97f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(W.ink)
                            .clickable(onClick = go)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(label, color = W.inverse, fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    }
                }
                onRetry?.let { retry ->
                    Row(
                        Modifier
                            .weight(1f)
                            .pressScale(.97f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(roseChipBg)
                            .border(1.dp, border, RoundedCornerShape(12.dp))
                            .clickable(onClick = retry)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Outlined.Refresh, null, Modifier.size(15.dp), tint = roseAccent)
                        Spacer(Modifier.width(6.dp))
                        Text(tr(R.string.ct_retry_btn), color = roseAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // WhatsApp Support CTA (non-admin): explicit confirm step. Only the localized user-facing
        // copy plus a safe classification code ever leaves the app — never the raw server error,
        // and the name/email go out only if the user keeps them checked.
        if (!UserFlags.admin) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(hair))
            val rawPhone = "+970567929170"
            var waConfirm by remember { mutableStateOf(false) }
            var waIncludeName by remember { mutableStateOf(true) }
            var waIncludeEmail by remember { mutableStateOf(true) }
            // Safe support payload: user-facing localized strings only (scrubbed), plus a
            // classification code the support team can map — the raw `errorStr` never leaves the app.
            val waCode = supportCode.ifBlank { iconKey.ifBlank { "unknown" } }
            val u = Backend.auth?.currentUser
            val unknown = WebData.t(ctx, "shared.unknownPerson", if (en) "Unknown" else "غير معروف")
            fun waBody(includeName: Boolean, includeEmail: Boolean): String {
                val tpl = WebData.t(
                    ctx, "chatui.errCard.whatsappBody",
                    if (en) "Hello NAJE support team\nI hit a technical error:\n\n*Error title:* {{title}}\n*Statement:* {{intro}}\n*Diagnosis:* {{explanation}}\n*Code:* {{code}}\n*User name:* {{name}}\n*Email:* {{email}}"
                    else "مرحبا فريق دعم ناجي\nعم أواجه مشكلة فنية بالتطبيق:\n\n*عنوان الخطأ:* {{title}}\n*البيان:* {{intro}}\n*التشخيص:* {{explanation}}\n*الرمز:* {{code}}\n*الاسم:* {{name}}\n*البريد:* {{email}}",
                )
                return tpl
                    .replace("{{title}}", sanitizeReasoningText(title))
                    .replace("{{intro}}", sanitizeReasoningText(intro))
                    .replace("{{explanation}}", sanitizeReasoningText(explanation))
                    .replace("{{code}}", waCode)
                    .replace("{{name}}", if (includeName) (u?.displayName?.ifBlank { null } ?: unknown) else unknown)
                    .replace("{{email}}", if (includeEmail) (u?.email?.ifBlank { null } ?: unknown) else unknown)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .pressScale(.97f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF059669))
                    .clickable { waConfirm = true }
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
            if (waConfirm) {
                AlertDialog(
                    onDismissRequest = { waConfirm = false },
                    title = { Text(if (en) "Share diagnostics on WhatsApp?" else "مشاركة التشخيص عبر واتساب؟") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (en) "This opens WhatsApp with the text below. The raw technical error never leaves the app — only this summary and code \"$waCode\". Uncheck anything you prefer not to share."
                                else "رح يفتح واتساب مع النص التالي. الخطأ التقني الخام ما بيطلع من التطبيق أبداً — فقط هالملخص والرمز \"$waCode\". شيل الصح عن أي شي ما بدك تشاركه.",
                                fontSize = 12.sp,
                            )
                            Box(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(diagBg)
                                    .border(1.dp, hair, RoundedCornerShape(8.dp)).padding(10.dp)
                                    .heightIn(max = 160.dp).verticalScroll(rememberScrollState()),
                            ) {
                                Text(waBody(waIncludeName, waIncludeEmail), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = waIncludeName, onCheckedChange = { waIncludeName = it })
                                Text(
                                    (if (en) "Include my name" else "تضمين اسمي") + " (" + (u?.displayName?.ifBlank { null } ?: unknown) + ")",
                                    Modifier.clickable { waIncludeName = !waIncludeName }.padding(start = 4.dp), fontSize = 12.sp,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = waIncludeEmail, onCheckedChange = { waIncludeEmail = it })
                                Text(
                                    (if (en) "Include my email" else "تضمين بريدي") + " (" + (u?.email?.ifBlank { null } ?: unknown) + ")",
                                    Modifier.clickable { waIncludeEmail = !waIncludeEmail }.padding(start = 4.dp), fontSize = 12.sp,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            waConfirm = false
                            val body = waBody(waIncludeName, waIncludeEmail)
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/970567929170?text=" + Uri.encode(body)))) }
                        }) { Text(if (en) "Open WhatsApp" else "افتح واتساب") }
                    },
                    dismissButton = {
                        TextButton(onClick = { waConfirm = false }) { Text(if (en) "Cancel" else "إلغاء") }
                    },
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
                        // Admin-only channel: scrub provider/model names even here before display.
                        Text(sanitizeReasoningText(errorStr), Modifier.fillMaxWidth().padding(end = 32.dp).verticalScroll(rememberScrollState()), color = if (IsDark) Color(0xFF9CA3AF) else Color(0xFF1F2937), fontSize = 10.sp, fontFamily = FontFamily.Monospace, lineHeight = 14.sp)
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (IsDark) Color(0xCC111827) else Color.White)
                                .border(1.dp, if (IsDark) Color(0xFF1F2937) else Color(0xFF4B5563), RoundedCornerShape(8.dp))
                                .clickable {
                                    clip.setText(AnnotatedString(sanitizeReasoningText(errorStr).ifBlank { jsonContent }))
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
@Composable fun StealthTempBanner(visible: Boolean, onClose: (() -> Unit)? = null, onInfo: (() -> Unit)? = null) {
    val dyPx = with(LocalDensity.current) { (-10).dp.roundToPx() }
    val still = LocalStill.current
    AnimatedVisibility(
        visible = visible,
        enter = if (still) fadeIn(snap()) else fadeIn(tween(300, easing = MotionEaseOut)) +
            slideInVertically(tween(300, easing = MotionEaseOut)) { dyPx } +
            scaleIn(tween(300, easing = MotionEaseOut), initialScale = 0.98f),
        exit = fadeOut(tween(240, easing = MotionEaseOut)) +
            slideOutVertically(tween(240, easing = MotionEaseOut)) { dyPx } +
            scaleOut(tween(240, easing = MotionEaseOut), targetScale = 0.98f),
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
                Column(Modifier.weight(1f).then(if (onInfo != null) Modifier.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = onInfo) else Modifier)) {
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

// ───────────────────────── G2-120 Incognito Chat Info Modal ─────────────────────────
/**
 * AI Studio TextChatPanel «Incognito Chat Info Modal»: black/40 backdrop (fade), max-w-md card
 * (bg white / #12141C, rounded-2xl, p-6, shadow-2xl, zinc-200/zinc-800 border) entering from
 * opacity 0 · scale .95 · y 10. Header (ghost tile + title + ✕, pb-3 border-b), three bullet points
 * (no history saved / automatic deletion / complete privacy, py-4 space-y-3.5, 13sp), footer
 * (pt-3 border-t, end-aligned zinc-900/white «Got it» button).
 */
@Composable fun IncognitoInfoModal(visible: Boolean, onClose: () -> Unit) {
    if (!visible) return
    val dark = IsDark
    val en = Lang.en
    val still = LocalStill.current
    val shown = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) shown.animateTo(1f, tween(200, easing = MotionEaseOut)) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        if (still) onClose() else scope.launch { shown.animateTo(0f, tween(160, easing = MotionEaseOut)); onClose() }
    }
    val cardShape = RoundedCornerShape(16.dp)
    val divider = if (dark) Color(0xFF27272A) else Color(0xCCE4E4E7)
    val strongCol = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val bodyCol = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B)
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.40f * shown.value))
                .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = close)
                .systemBarsPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .graphicsLayer {
                        alpha = shown.value
                        val sc = 0.95f + 0.05f * shown.value
                        scaleX = sc
                        scaleY = sc
                        translationY = (1f - shown.value) * 10f * density
                    }
                    .fillMaxWidth()
                    .widthIn(max = 448.dp)
                    .shadow(24.dp, cardShape, ambientColor = Color(0x40000000), spotColor = Color(0x40000000))
                    .clip(cardShape)
                    .background(if (dark) Color(0xFF12141C) else Color.White)
                    .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), cardShape)
                    .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}
                    .padding(24.dp),
            ) {
                // Header
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier.size(32.dp).clip(RoundedCornerShape(12.dp)).background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                                Icon(StealthGhostBody, null, Modifier.fillMaxSize(), tint = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                                Icon(StealthGhostEyes, null, Modifier.fillMaxSize(), tint = if (dark) Color(0xFF0C0D10) else Color.White)
                            }
                        }
                        Text(
                            if (en) "About Incognito Chat" else "عن وضع الدردشة المؤقتة",
                            color = strongCol, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = close).padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Close, if (en) "Close" else "سكّر", Modifier.size(16.dp), tint = Color(0xFFA1A1AA))
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(divider))
                // Points
                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val points = if (en) listOf(
                        "No History Saved:" to "Messages exist only in your current session and are not added to your chat history.",
                        "Automatic Deletion:" to "Tapping Close or leaving the chat clears everything permanently.",
                        "Session Only:" to "Messages are not added to your chat list and disappear from this session when closed.",
                    ) else listOf(
                        "ما في حفظ بالسجل:" to "الرسائل بتضل موجودة بس خلال جلستك، وما بتنضاف لقائمة محادثاتك.",
                        "حذف تلقائي:" to "لما تكبس «إغلاق» أو تطلع من المحادثة، بتختفي فوراً وما فيك ترجّعها.",
                        "ضمن الجلسة فقط:" to "الرسائل ما بتنضاف لسجل محادثاتك، وبتنحذف من هالجلسة بس تتسكر.",
                    )
                    points.forEach { (label, body) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(Color(0xFFA1A1AA)))
                            Text(
                                androidx.compose.ui.text.buildAnnotatedString {
                                    pushStyle(androidx.compose.ui.text.SpanStyle(color = strongCol, fontWeight = FontWeight.SemiBold))
                                    append(label)
                                    pop()
                                    append(" ")
                                    append(body)
                                },
                                Modifier.weight(1f),
                                color = bodyCol, fontSize = 13.sp, lineHeight = 21.sp,
                            )
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(divider))
                // Footer
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                    Text(
                        if (en) "Got it" else "تمام، فهمت",
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (dark) Color.White else Color(0xFF18181B))
                            .clickable(onClick = close)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        color = if (dark) Color(0xFF18181B) else Color.White,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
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

private fun docUnitRate(paperSize: String): Double = GenPricing.docUnitRate(paperSize)

private fun docSlideRate(): Double = GenPricing.docSlideRate()

private fun docCalculatedCost(docType: String, paperSize: String, pagesCount: Int, slidesCount: Int = 8): Double =
    GenPricing.document(docType, paperSize, pagesCount, slidesCount)

private fun fmtDocNumber(v: Double): String {
    val r = Math.round(v * 1000.0) / 1000.0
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
        enter = expandVertically(tween(300, easing = MotionEaseOut)) + fadeIn(tween(300, easing = MotionEaseOut)),
        exit = shrinkVertically(tween(240, easing = MotionEaseOut)) + fadeOut(tween(200, easing = MotionEaseOut)),
    ) {
        Column(Modifier.fillMaxWidth().background(Color.Transparent)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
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
                    val slideRate = docSlideRate()
                    val slidesHeading = if (docType == "pptx" || docType == "pdf_slides") {
                        if (en) "Requested slides count (${fmtDocNumber(slideRate)} pts/slide)"
                        else "عدد الشرائح المطلوبة (${fmtDocNumber(slideRate)} نقطة/شريحة)"
                    } else {
                        if (en) "Requested slides count" else "عدد الشرائح المطلوبة"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            slidesHeading,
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
                val cost = docCalculatedCost(docType, paperSize, pagesCount, slidesCount)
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
// internal for the preset/aspect consistency unit test.
internal val IMAGE_PRESET_TO_ASPECT = mapOf(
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

// internal for the preset/aspect consistency unit test.
internal val IMAGE_PANEL_PRESETS = listOf(
    "fb_cover" to "Facebook Cover (16:9)",
    "fb_post" to "Facebook Post (1:1)",
    "ig_square" to "Instagram Square (1:1)",
    "ig_portrait" to "Instagram Portrait (4:5)",
    "ig_story" to "Instagram Story / Reel (9:16)",
    // tw_header / li_cover render at 16:9 end-to-end (IMAGE_PRESET_TO_ASPECT): the labels must not
    // advertise 3:1 / 4:1, which this client cannot produce (IMAGE_ASPECT_IDS has neither).
    "tw_post" to "X / Twitter Post (16:9)",
    "tw_header" to "X / Twitter Header (16:9)",
    "yt_thumb" to "YouTube Thumbnail (16:9)",
    "yt_cover" to "YouTube Channel Art (16:9)",
    "li_cover" to "LinkedIn Cover (16:9)",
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
        enter = expandVertically(tween(300, easing = MotionEaseOut)) + fadeIn(tween(300, easing = MotionEaseOut)),
        exit = shrinkVertically(tween(240, easing = MotionEaseOut)) + fadeOut(tween(200, easing = MotionEaseOut)),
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
                                    if (GenPricing.isLiteImageModel(v)) st.imageQuality = "standard"
                                },
                            )
                        }
                    }
                    // 2. Image Quality
                    add {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (en) "Image Quality" else "جودة الصورة", color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            val qualOpts = if (GenPricing.isLiteImageModel(st.imageModel)) {
                                listOf("standard" to "Standard 1K (${qualityMultText("lite", "standard")})")
                            } else {
                                listOf(
                                    "standard" to "Standard 1K (${qualityMultText(st.imageModel, "standard")})",
                                    "hd" to "HD 2K (${qualityMultText(st.imageModel, "hd")})",
                                    "ultra" to "Ultra 4K (${qualityMultText(st.imageModel, "ultra")})",
                                )
                            }
                            NajeSelectField(
                                value = if (GenPricing.isLiteImageModel(st.imageModel)) "standard" else st.imageQuality,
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

// ───────────────────────── G2-094 Dual Dialogue Live Helper Bar ─────────────────────────

/** Exact port of TextChatPanel.tsx `getNextDialogueSpeaker(textBeforeCursor)`. */
fun getNextDialogueSpeaker(
    textBeforeCursor: String,
    speaker1Name: String,
    speaker2Name: String,
    ctx: android.content.Context? = null,
): String {
    val s1Fallback = ctx?.let { WebData.t(it, "chatui.sampleName1", "عمر") } ?: "عمر"
    val s2Fallback = ctx?.let { WebData.t(it, "chatui.sampleName2", "سارة") } ?: "سارة"
    val s1 = speaker1Name.trim().ifEmpty { s1Fallback }
    val s2 = speaker2Name.trim().ifEmpty { s2Fallback }
    val lines = textBeforeCursor.split('\n')
    var lastSpeaker: String? = null
    for (i in lines.indices.reversed()) {
        val trimmed = lines[i].trim()
        if (trimmed.isEmpty()) continue
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx != -1) {
            val speakerPart = trimmed.substring(0, colonIdx).trim().lowercase(java.util.Locale.ROOT)
            if (s1.isNotEmpty() && speakerPart == s1.lowercase(java.util.Locale.ROOT)) {
                lastSpeaker = "s1"
                break
            }
            if (s2.isNotEmpty() && speakerPart == s2.lowercase(java.util.Locale.ROOT)) {
                lastSpeaker = "s2"
                break
            }
        }
    }
    return when (lastSpeaker) {
        "s1" -> s2
        "s2" -> s1
        else -> s1
    }
}

/** Exact port of TextChatPanel.tsx `insertNextSpeakerLine()`. */
fun insertNextSpeakerLineText(
    input: String,
    speaker1Name: String,
    speaker2Name: String,
    ctx: android.content.Context? = null,
): String {
    val nextSpeaker = getNextDialogueSpeaker(input, speaker1Name, speaker2Name, ctx)
    val prefix = if (input.isEmpty()) {
        "$nextSpeaker: "
    } else {
        "${if (input.endsWith('\n')) "" else "\n"}$nextSpeaker: "
    }
    return "$input$prefix"
}

/** Last explicitly-named speaker in `textBeforeCursor` (speaker display name, or null when none yet). */
fun getLastDialogueSpeaker(
    textBeforeCursor: String,
    speaker1Name: String,
    speaker2Name: String,
    ctx: android.content.Context? = null,
): String? {
    val s1Fallback = ctx?.let { WebData.t(it, "chatui.sampleName1", "عمر") } ?: "عمر"
    val s2Fallback = ctx?.let { WebData.t(it, "chatui.sampleName2", "سارة") } ?: "سارة"
    val s1 = speaker1Name.trim().ifEmpty { s1Fallback }
    val s2 = speaker2Name.trim().ifEmpty { s2Fallback }
    for (line in textBeforeCursor.split('\n').asReversed()) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) continue
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx != -1) {
            val speakerPart = trimmed.substring(0, colonIdx).trim().lowercase(java.util.Locale.ROOT)
            if (s1.isNotEmpty() && speakerPart == s1.lowercase(java.util.Locale.ROOT)) return s1
            if (s2.isNotEmpty() && speakerPart == s2.lowercase(java.util.Locale.ROOT)) return s2
        }
    }
    return null
}

/**
 * Cursor-aware insertion of a speaker line: the speaker is computed from the text *before*
 * the cursor and the `Speaker: ` line is inserted *at* the cursor (replacing any selection).
 * Returns the new text plus the cursor offset right after the inserted prefix.
 * `sameSpeaker = false` inserts the next speaker (Enter); `true` repeats the last one (Shift+Enter).
 */
fun insertSpeakerLineAt(
    input: String,
    cursorStart: Int,
    cursorEnd: Int,
    speaker1Name: String,
    speaker2Name: String,
    sameSpeaker: Boolean,
    ctx: android.content.Context? = null,
): Pair<String, Int> {
    val from = cursorStart.coerceIn(0, input.length)
    val to = cursorEnd.coerceIn(0, input.length)
    val at = minOf(from, to)
    val head = input.take(at)
    val tail = input.drop(maxOf(from, to))
    val speaker = if (sameSpeaker) {
        getLastDialogueSpeaker(head, speaker1Name, speaker2Name, ctx)
            ?: getNextDialogueSpeaker(head, speaker1Name, speaker2Name, ctx)
    } else {
        getNextDialogueSpeaker(head, speaker1Name, speaker2Name, ctx)
    }
    val insertion = (if (head.isEmpty() || head.endsWith('\n')) "" else "\n") + "$speaker: "
    return (head + insertion + tail) to (head.length + insertion.length)
}

/** Cursor-aware next-speaker insertion (Enter in dual-dialogue mode). */
fun insertNextSpeakerLineAt(
    input: String,
    cursor: Int,
    speaker1Name: String,
    speaker2Name: String,
    ctx: android.content.Context? = null,
): Pair<String, Int> = insertSpeakerLineAt(input, cursor, cursor, speaker1Name, speaker2Name, sameSpeaker = false, ctx)

/** Cursor-aware same-speaker insertion (Shift+Enter in dual-dialogue mode). */
fun insertSameSpeakerLineAt(
    input: String,
    cursor: Int,
    speaker1Name: String,
    speaker2Name: String,
    ctx: android.content.Context? = null,
): Pair<String, Int> = insertSpeakerLineAt(input, cursor, cursor, speaker1Name, speaker2Name, sameSpeaker = true, ctx)

/** G2-115: Exact mirror of TextChatPanel.tsx `voiceDualTurnStats` (turns + parseDualScriptLines errors). */
data class VoiceDualTurnStats(
    val turns: Int,
    val errors: List<String>,
)

/** Exact 1:1 port of TextChatPanel.tsx Dual Dialogue Live Helper Bar (lines 2136-2172) + G2-115 parseDualScriptLines errors display. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun DualDialogueHelperBar(
    input: String,
    speaker1Name: String,
    speaker2Name: String,
    onInsertNextSpeaker: () -> Unit,
    onEditNames: () -> Unit,
) {
    val ctx = LocalContext.current
    val en = Lang.en
    val dark = IsDark
    val s1 = speaker1Name.trim().ifEmpty { if (en) "Omar" else "عمر" }
    val s2 = speaker2Name.trim().ifEmpty { if (en) "Sara" else "سارة" }
    val stats = remember(input, s1, s2) {
        if (input.isBlank()) null
        else {
            val res = parseDualScriptLines(input, s1, s2)
            val turns = res.parsed.count { it.speaker == "speaker1" || it.speaker == "speaker2" }
            VoiceDualTurnStats(turns = turns, errors = res.errors)
        }
    }
    val turns = stats?.turns ?: 0
    val errors = stats?.errors.orEmpty()
    val nextSpeaker = remember(input, s1, s2) { getNextDialogueSpeaker(input, s1, s2, ctx) }
    val dividerColor = Tw.border70

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 600.dp
        val hPad = if (isWide) 16.dp else 12.dp
        Column(Modifier.fillMaxWidth()) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = hPad, end = hPad, top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        LuUsers,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Tw.ink,
                    )
                    Text(
                        text = "$s1 ↔ $s2",
                        color = Tw.text700,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (turns > 0) {
                        Text(
                            text = if (en) "· $turns turns" else "· $turns أدوار",
                            color = Tw.muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                    }
                    if (errors.isNotEmpty()) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Tw.errorBg)
                                .border(1.dp, Tw.errorBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(11.dp), tint = Tw.errorFg)
                            Text(
                                text = if (en) "${errors.size} ${if (errors.size == 1) "issue" else "issues"}" else "${errors.size} ${if (errors.size == 1) "ملاحظة" else "ملاحظات"}",
                                color = Tw.errorFg,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isWide) {
                        Text(
                            text = if (en) "Enter: Next speaker · Shift+Enter: Same speaker" else "Enter: المتحدث التالي · Shift+Enter: نفس المتحدث",
                            color = Tw.subtle,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                    val btnShape = RoundedCornerShape(6.dp)
                    Box(
                        modifier = Modifier
                            .pressScale(.97f)
                            .clip(btnShape)
                            .background(Tw.surface900)
                            .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), btnShape)
                            .clickable(onClick = onInsertNextSpeaker)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = if (en) "Insert next speaker line" else "إدراج سطر المتحدث التالي"
                            },
                    ) {
                        Text(
                            text = "+ $nextSpeaker:",
                            color = Tw.text800,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = if (en) "Edit names" else "تعديل الاسمين",
                        color = Tw.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onEditNames)
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                }
            }
            AnimatedVisibility(
                visible = errors.isNotEmpty(),
                enter = expandVertically(tween(240, easing = MotionEaseOut)) + fadeIn(tween(240, easing = MotionEaseOut)),
                exit = shrinkVertically(tween(180, easing = MotionEaseOut)) + fadeOut(tween(160, easing = MotionEaseOut)),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = hPad, end = hPad, top = 2.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Tw.errorBg)
                        .border(1.dp, Tw.errorBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    errors.take(2).forEach { err ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(12.dp), tint = Tw.errorFg)
                            Text(err, color = Tw.errorFg, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (errors.size > 2) {
                        Text(
                            text = if (en) "+${errors.size - 2} more formatting notes" else "+${errors.size - 2} ملاحظات إضافية",
                            color = Tw.errorFg.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
        }
    }
}

// ───────────────────────── G2-095 Infographic Smart Suggestion Chip ─────────────────────────

/** Exact AI Studio TextChatPanel.tsx line 2176 keyword regex for infographic suggestions. */
val INFOGRAPHIC_TRIGGER_REGEX = Regex(
    "(?:مقارنة|إحصائيات|احصائيات|نسبة|أرقام|بيانات|مخطط|إنفوجرافيك|انفوجرافيك|جدول|ترتيب|معدل|توزيع|vs|versus|growth|stats|infographic)",
    RegexOption.IGNORE_CASE,
)

/** 1:1 Compose vector of `naje-persona-designer-data.svg` (3 gradient bars + gold dot). */
@Composable fun NajeDesignerDataIcon(modifier: Modifier = Modifier.size(20.dp)) {
    val gradIndigo = remember { Brush.linearGradient(listOf(Color(0xFF818CF8), Color(0xFF7C3AED))) }
    val gradGold = remember { Brush.linearGradient(listOf(Color(0xFFFCD34D), Color(0xFFF59E0B))) }
    Canvas(modifier) {
        val sx = size.width / 48f
        val sy = size.height / 48f
        val rx = 1.5f * sx
        val ry = 1.5f * sy
        drawRoundRect(gradIndigo, topLeft = Offset(8f * sx, 30f * sy), size = Size(7f * sx, 12f * sy), cornerRadius = CornerRadius(rx, ry))
        drawRoundRect(gradGold, topLeft = Offset(18f * sx, 20f * sy), size = Size(7f * sx, 22f * sy), cornerRadius = CornerRadius(rx, ry))
        drawRoundRect(gradIndigo, topLeft = Offset(28f * sx, 12f * sy), size = Size(7f * sx, 30f * sy), cornerRadius = CornerRadius(rx, ry))
        drawCircle(gradGold, radius = 3f * minOf(sx, sy), center = Offset(12f * sx, 18f * sy))
    }
}

/** 1:1 Compose vector of `naje-spark.svg` (4-point indigo + gold star). */
@Composable fun NajeSparkIcon(modifier: Modifier = Modifier.size(12.dp)) {
    val gradIndigo = remember { Brush.linearGradient(listOf(Color(0xFF818CF8), Color(0xFF7C3AED))) }
    val gradGold = remember { Brush.linearGradient(listOf(Color(0xFFFCD34D), Color(0xFFF59E0B))) }
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rOuter = size.minDimension * 0.44f
        val rInner = size.minDimension * 0.12f
        val star = Path().apply {
            moveTo(cx, cy - rOuter)
            lineTo(cx + rInner, cy - rInner)
            lineTo(cx + rOuter, cy)
            lineTo(cx + rInner, cy + rInner)
            lineTo(cx, cy + rOuter)
            lineTo(cx - rInner, cy + rInner)
            lineTo(cx - rOuter, cy)
            lineTo(cx - rInner, cy - rInner)
            close()
        }
        drawPath(star, brush = gradIndigo)
        drawPath(star, brush = gradGold, alpha = 0.45f)
    }
}

/** 1:1 Compose vector of `naje-ruler-spec.svg` (tilted -15° indigo ruler with white ticks). */
@Composable fun NajeRulerSpecIcon(modifier: Modifier = Modifier.size(12.dp)) {
    val gradIndigo = remember { Brush.linearGradient(listOf(Color(0xFF818CF8), Color(0xFF7C3AED))) }
    Canvas(modifier) {
        val sx = size.width / 48f
        val sy = size.height / 48f
        rotate(-15f, pivot = Offset(size.width / 2f, size.height / 2f)) {
            drawRoundRect(
                brush = gradIndigo,
                topLeft = Offset(6f * sx, 19f * sy),
                size = Size(36f * sx, 10f * sy),
                cornerRadius = CornerRadius(2f * sx, 2f * sy),
            )
            val tickStroke = (1.8f * sx).coerceAtLeast(1f)
            listOf(12f to 25f, 18f to 23.5f, 24f to 25f, 30f to 23.5f, 36f to 25f).forEach { (x, yEnd) ->
                drawLine(Color.White, Offset(x * sx, 19f * sy), Offset(x * sx, yEnd * sy), strokeWidth = tickStroke)
            }
        }
    }
}

/** Exact 1:1 port of TextChatPanel.tsx Infographic Smart Suggestion Chip (lines 2174-2220). */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun InfographicSuggestionChip(
    onSmartInfographic: () -> Unit,
    onBrowseTemplates: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val en = Lang.en
    val dark = IsDark
    val chipShape = RoundedCornerShape(12.dp)
    val promptText = WebData.t(
        ctx,
        "studio.convertDataInfographic",
        if (en) "Would you like to turn this data into a professional infographic with The Designer?"
        else "بتحب تحوّل هالبيانات لإنفوجرافيك مرئي احترافي عبر «المصمم»؟",
    )
    val smartBtnLabel = WebData.t(
        ctx,
        "studio.smartInfographicBtn",
        if (en) "Smart Infographic" else "تصميم إنفوجرافيك ذكي",
    )
    val browseBtnLabel = WebData.t(
        ctx,
        "studio.browseTemplatesBtn",
        if (en) "Browse Templates" else "تصفّح الهياكل والقوالب",
    )
    val closeLabel = WebData.t(
        ctx,
        "chatui.closeSuggestion",
        if (en) "Dismiss suggestion" else "إغلاق الاقتراح",
    )

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .clip(chipShape)
            .background(if (dark) Color(0xFF09090B) else Color.White)
            .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), chipShape)
            .padding(10.dp),
    ) {
        val isWide = maxWidth >= 520.dp
        @Composable fun HeaderRow(mod: Modifier = Modifier) {
            Row(mod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NajeDesignerDataIcon(Modifier.size(20.dp))
                Text(
                    text = promptText,
                    color = if (dark) Color(0xFFE5E7EB) else Color(0xFF1F2937),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                )
            }
        }
        @Composable fun ActionsRow() {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .pressScale(.96f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (dark) Color.White else Color(0xFF18181B))
                        .clickable(onClick = onSmartInfographic)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    NajeSparkIcon(Modifier.size(12.dp))
                    Text(
                        text = smartBtnLabel,
                        color = if (dark) Color(0xFF18181B) else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                Row(
                    modifier = Modifier
                        .pressScale(.96f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (dark) Color(0xFF1F2937) else Color(0xFFF3F4F6))
                        .border(1.dp, if (dark) Color(0xFF374151) else Color(0xFFD1D5DB), RoundedCornerShape(8.dp))
                        .clickable(onClick = onBrowseTemplates)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    NajeRulerSpecIcon(Modifier.size(12.dp))
                    Text(
                        text = browseBtnLabel,
                        color = if (dark) Color(0xFFE5E7EB) else Color(0xFF374151),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(4.dp)
                        .semantics { role = Role.Button; contentDescription = closeLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuX, contentDescription = closeLabel, modifier = Modifier.size(14.dp), tint = Color(0xFF9CA3AF))
                }
            }
        }

        if (isWide) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HeaderRow(Modifier.weight(1f).padding(end = 10.dp))
                ActionsRow()
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HeaderRow(Modifier.fillMaxWidth())
                ActionsRow()
            }
        }
    }
}

// ───────────────────────── G2-101 Infographic Templates Modal ─────────────────────────

internal data class InfographicTemplateSpec(
    val id: String,
    val fallbackName: String,
    val fallbackDesc: String,
    val samplePrompt: String,
)

// internal so tests can assert template-id stability for onSelectTemplate.
internal val INFOGRAPHIC_TEMPLATES = listOf(
    InfographicTemplateSpec(
        id = "infographic_mixed_hybrid",
        fallbackName = "دمج ذكي شامل (Mixed Hybrid)",
        fallbackDesc = "ترك ناجي يدمج بين مؤشرات الأرقام، المقارنات، والتوزيع النسبي في بوستر واحد متكامل.",
        samplePrompt = "صمم إنفوجرافيك دمج ذكي شامل يجمع بين أبرز الأرقام والمقارنات والتوزيع النسبي في لوحة واحدة متكاملة.",
    ),
    InfographicTemplateSpec(
        id = "infographic_stats_grid",
        fallbackName = "شبكة مؤشرات وإحصائيات",
        fallbackDesc = "إبراز 3 إلى 6 أرقام ونسب مع مؤشرات التغير والتقييم بوضوح.",
        samplePrompt = "صمم إنفوجرافيك شبكة إحصائيات يعرض نمو المبيعات بنسبة 94% وعدد المستخدمين 3.8M وزمن الاستجابة 15ms",
    ),
    InfographicTemplateSpec(
        id = "infographic_comparison",
        fallbackName = "مقارنة شاملة وجدولية",
        fallbackDesc = "مقارنة دقيقة بين خيارات متعددة مع أشرطة التقدم وبطاقات الإيجابيات.",
        samplePrompt = "صمم إنفوجرافيك مقارنة شاملة بين الخطة الأساسية والخطة الاحترافية مع مقارنة الميزات والأسعار",
    ),
    InfographicTemplateSpec(
        id = "infographic_timeline",
        fallbackName = "خط زمني وخارطة طريق",
        fallbackDesc = "تسلسل مراحل ومحطات زمنية مع مسار رسومي متصل ونقاط ملونة.",
        samplePrompt = "صمم إنفوجرافيك خط زمني لمراحل إطلاق المشروع من التأسيس والتجهيز حتى الإطلاق والتوسع",
    ),
    InfographicTemplateSpec(
        id = "infographic_process_steps",
        fallbackName = "خطوات إجرائية متسلسلة",
        fallbackDesc = "توضيح سير العمل أو الخطوات الإجرائية بترتيب منطقي وأيقونات مميزة.",
        samplePrompt = "صمم إنفوجرافيك خطوات العمل المتسلسلة لعملية الشراء والتوصيل وخدمة ما بعد البيع",
    ),
    InfographicTemplateSpec(
        id = "infographic_market_share",
        fallbackName = "توزيع الحصص والنسب",
        fallbackDesc = "مخطط دائري وحصص سوقية واضحة مع دليل تصنيفات ملون.",
        samplePrompt = "صمم إنفوجرافيك توزيع الحصص السوقية لقطاع التجارة الإلكترونية لعام 2025 مع دليل النسب",
    ),
    InfographicTemplateSpec(
        id = "infographic_before_after",
        fallbackName = "مقارنة قبل وبعد التحول",
        fallbackDesc = "مقارنة مباشرة جنباً إلى جنب توضح فرق الكفاءة والأثر والنتائج.",
        samplePrompt = "صمم إنفوجرافيك مقارنة قبل وبعد لتوضيح توفير الوقت من 48 ساعة إلى 3 دقائق ومضاعفة الإنتاجية",
    ),
)

private fun catIg(ctx: android.content.Context, id: String, field: String, fallback: String): String =
    WebData.t(ctx, "chatui.ig.$id.$field", fallback)

/** Crystal-clear Compose vector previews mirroring AI Studio `INFOGRAPHIC_THUMBNAILS` (infographicThumbnails.ts). */
@Composable private fun InfographicThumbnailPreview(templateId: String, modifier: Modifier = Modifier) {
    val bgBrush = remember(templateId) {
        if (templateId == "infographic_mixed_hybrid") Brush.linearGradient(listOf(Color(0xFF14112E), Color(0xFF080714)))
        else Brush.linearGradient(listOf(Color(0xFF0F1123), Color(0xFF070811)))
    }
    val cardFill = Color(0xFF181534)
    val headerFill = Color(0xFF1E1B4B)
    val gold = Color(0xFFFBBF24)
    val sky = Color(0xFF38BDF8)
    val indigo = Color(0xFF6366F1)
    val emerald = Color(0xFF10B981)
    val pink = Color(0xFFEC4899)
    val red = Color(0xFFEF4444)
    val slate = Color(0xFFCBD5E1)
    val muted = Color(0xFF94A3B8)

    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(12.dp))
            .background(bgBrush)
            .padding(10.dp),
    ) {
        when (templateId) {
            "infographic_stats_grid" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(headerFill).border(0.75.dp, indigo.copy(alpha = 0.3f), RoundedCornerShape(5.dp)).padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Text("مؤشرات الأداء الرئيسية", color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("94%", "نسبة الرضا", "▲ +12%" to emerald),
                        Triple("3.8M", "المستخدمين", "▲ قياسي" to sky),
                        Triple("15ms", "زمن الاستجابة", "فائق" to emerald),
                    ).forEachIndexed { idx, (num, lbl, badge) ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(cardFill).border(0.75.dp, (if (idx == 1) gold else indigo).copy(alpha = 0.3f), RoundedCornerShape(8.dp)).padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Text(num, color = if (idx == 1) sky else gold, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1)
                            Text(lbl, color = slate, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(badge.first, Modifier.clip(RoundedCornerShape(999.dp)).background(badge.second.copy(alpha = 0.2f)).padding(horizontal = 6.dp, vertical = 1.dp), color = badge.second, fontSize = 6.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            "infographic_comparison" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(headerFill).border(0.75.dp, indigo.copy(alpha = 0.3f), RoundedCornerShape(5.dp)).padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Text("مقارنة المؤشرات والخيارات", color = sky, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
                    listOf(
                        Triple("الخيار (أ) — المتطور", "92%", 0.92f to listOf(indigo, gold)),
                        Triple("الخيار (ب) — القياسي", "68%", 0.68f to listOf(sky, indigo)),
                        Triple("الخيار (ج) — الأساسي", "41%", 0.41f to listOf(Color(0xFFA855F7), pink)),
                    ).forEach { (lbl, pct, bar) ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(lbl, color = slate, fontSize = 8.sp, maxLines = 1)
                                Text(pct, color = bar.second.last(), fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(headerFill)) {
                                Box(Modifier.fillMaxWidth(bar.first).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(bar.second)))
                            }
                        }
                    }
                }
            }

            "infographic_timeline" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(headerFill).border(0.75.dp, indigo.copy(alpha = 0.3f), RoundedCornerShape(5.dp)).padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Text("الخط الزمني وخارطة الطريق", color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val lineX = size.width - 14.dp.toPx()
                        drawLine(
                            color = indigo,
                            start = Offset(lineX, 14.dp.toPx()),
                            end = Offset(lineX, size.height - 14.dp.toPx()),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                        )
                    }
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                        listOf(
                            Triple("1", "مرحلة التأسيس والتجهيز", gold),
                            Triple("2", "الإطلاق التجريبي والتحسين", sky),
                            Triple("3", "التوسع والانتشار الكامل", emerald),
                        ).forEach { (step, title, accent) ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(cardFill).border(0.75.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.CenterEnd) {
                                    Text(title, color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                Box(Modifier.size(20.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                                    Text(step, color = Color(0xFF0F172A), fontSize = 8.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }

            "infographic_process_steps" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(headerFill).border(0.75.dp, indigo.copy(alpha = 0.3f), RoundedCornerShape(5.dp)).padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Text("خطوات العملية المتسلسلة", color = emerald, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("1", "التحليل" to "جمع المعطيات", indigo),
                        Triple("2", "التنفيذ" to "البناء والتطوير", gold),
                        Triple("3", "التسليم" to "التشغيل الفوري", emerald),
                    ).forEach { (num, text, accent) ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(cardFill).border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp)).padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                                Text(num, color = if (accent == indigo) Color.White else Color(0xFF0F172A), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(text.first, color = if (accent == indigo) slate else accent, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(text.second, color = muted, fontSize = 6.5.sp, maxLines = 1)
                        }
                    }
                }
            }

            "infographic_market_share" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(headerFill).border(0.75.dp, indigo.copy(alpha = 0.3f), RoundedCornerShape(5.dp)).padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Text("الحصص السوقية والتوزيع", color = pink, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Canvas(Modifier.size(64.dp)) {
                        val sw = 12.dp.toPx()
                        val stroke = Stroke(width = sw, cap = StrokeCap.Butt)
                        val pad = sw / 2f
                        val arcSize = Size(size.width - sw, size.height - sw)
                        val tl = Offset(pad, pad)
                        drawArc(headerFill, 0f, 360f, false, tl, arcSize, style = stroke)
                        drawArc(indigo, -90f, 180f, false, tl, arcSize, style = stroke)
                        drawArc(gold, 90f, 108f, false, tl, arcSize, style = stroke)
                        drawArc(sky, 198f, 72f, false, tl, arcSize, style = stroke)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(indigo to "الريادة (50%)", gold to "المنافس الأول (30%)", sky to "بقية السوق (20%)").forEach { (c, lbl) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(c))
                                Text(lbl, color = slate, fontSize = 8.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            "infographic_before_after" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(headerFill).border(0.75.dp, indigo.copy(alpha = 0.3f), RoundedCornerShape(5.dp)).padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Text("مقارنة الأداء: قبل وبعد", color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(cardFill).border(0.75.dp, red.copy(alpha = 0.35f), RoundedCornerShape(8.dp)).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Text("قبل التطوير", color = red, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("48h", color = muted, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("وقت المعالجة", color = Color(0xFF64748B), fontSize = 7.sp, maxLines = 1)
                        Text("تأخير وتعطيل", color = red, fontSize = 7.sp, maxLines = 1)
                    }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(cardFill).border(0.75.dp, emerald.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Text("بعد ناجي AI", color = emerald, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("3 min", color = gold, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("إنجاز فوري دقيق", color = slate, fontSize = 7.sp, maxLines = 1)
                        Text("▲ توفير 96%", color = emerald, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(headerFill).border(0.75.dp, gold.copy(alpha = 0.4f), RoundedCornerShape(5.dp)).padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
                    Text("دمج ذكي شامل (Mixed Hybrid)", color = gold, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(cardFill).border(0.75.dp, indigo.copy(alpha = 0.3f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("+98%", color = gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("كفاءة الأداء", color = slate, fontSize = 7.sp, maxLines = 1)
                    }
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(cardFill).border(0.75.dp, sky.copy(alpha = 0.3f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("4.2x", color = sky, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("معدل النمو", color = slate, fontSize = 7.sp, maxLines = 1)
                    }
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(0.36f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(cardFill).border(0.75.dp, indigo.copy(alpha = 0.25f), RoundedCornerShape(6.dp)).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                        Canvas(Modifier.size(34.dp)) {
                            val sw = 7.dp.toPx()
                            val stroke = Stroke(width = sw, cap = StrokeCap.Butt)
                            val pad = sw / 2f
                            val arcSize = Size(size.width - sw, size.height - sw)
                            val tl = Offset(pad, pad)
                            drawArc(headerFill, 0f, 360f, false, tl, arcSize, style = stroke)
                            drawArc(gold, -90f, 205f, false, tl, arcSize, style = stroke)
                            drawArc(indigo, 115f, 155f, false, tl, arcSize, style = stroke)
                        }
                        Text("توزيع الحصص", color = Color(0xFFA5B4FC), fontSize = 6.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Column(Modifier.weight(0.64f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(cardFill).border(0.75.dp, indigo.copy(alpha = 0.25f), RoundedCornerShape(6.dp)).padding(6.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                        listOf(Triple("1", 0.86f, indigo), Triple("2", 0.67f, gold), Triple("3", 0.95f, emerald)).forEach { (n, f, c) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                                    Text(n, color = if (c == indigo) Color.White else Color(0xFF0F172A), fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(3.dp)).background(headerFill)) {
                                    Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(c))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Combines the user's existing composer text with a template description prompt.
 * The user's own data is never discarded: an empty box yields the template prompt alone,
 * otherwise the template prompt is appended after a blank line for review before sending.
 */
fun combineTemplatePrompt(userText: String, templatePrompt: String): String {
    val user = userText.trim()
    val tpl = templatePrompt.trim()
    if (user.isEmpty()) return tpl
    if (tpl.isEmpty()) return user
    return "$user\n\n$tpl"
}

/** Exact 1:1 port of TextChatPanel.tsx Infographic Starter Templates Modal (lines 2871-2974).
 *  Selecting a card fills the composer draft (reviewable text) — it does not execute generation
 *  by itself, so the CTA copy must say "use description", never "transform instantly". */
@Composable fun InfographicTemplatesModal(
    isOpen: Boolean,
    onClose: () -> Unit,
    onSelectTemplate: (templateId: String, prompt: String) -> Unit,
) {
    if (!isOpen) return
    val ctx = LocalContext.current
    val en = Lang.en
    val dark = IsDark
    val modalBg = if (dark) Color(0xFF111827) else Color.White
    val borderCol = if (dark) Color(0xFF1F2937) else Color(0xFFE5E7EB)
    val headerBg = if (dark) Color(0x66030712) else Color(0x80F9FAFB)
    val cardBg = if (dark) Color(0x66030712) else Color(0x80F9FAFB)
    val titleText = WebData.t(ctx, "chatui.infographicStudioTitle", if (en) "Infographic studio — The Designer" else "استوديو الإنفوجرافيك — «المصمم»")
    val descText = WebData.t(ctx, "chatui.infographicStudioDesc", if (en) "Pick a template description to draft from — review the text, add your data, then send." else "اختر وصف قالب لتجهيز مسودة — راجع النص وأضف بياناتك ثم أرسل")
    val useNowText = WebData.t(ctx, "chatui.useTemplateNow", if (en) "Use template description" else "استخدام وصف القالب")

    val shown = remember { Animatable(0f) }
    val still = LocalStill.current
    LaunchedEffect(Unit) { if (still) shown.snapTo(1f) else shown.animateTo(1f, tween(200, easing = MotionEaseOut)) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.60f * shown.value))
                .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = onClose)
                .systemBarsPadding()
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                Modifier
                    .graphicsLayer {
                        alpha = shown.value
                        val sc = 0.96f + 0.04f * shown.value
                        scaleX = sc
                        scaleY = sc
                        translationY = (1f - shown.value) * 10f * density
                    }
                    .fillMaxWidth()
                    .widthIn(max = 896.dp)
                    .fillMaxHeight(0.90f)
                    .shadow(24.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x55000000), spotColor = Color(0x55000000))
                    .clip(RoundedCornerShape(16.dp))
                    .background(modalBg)
                    .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                    .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {},
            ) {
                val cols = when {
                    maxWidth >= 780.dp -> 3
                    maxWidth >= 520.dp -> 2
                    else -> 1
                }
                Column(Modifier.fillMaxSize()) {
                    // Modal Header
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(headerBg)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                NajeDesignerDataIcon(Modifier.size(24.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(titleText, color = if (dark) Color.White else Color(0xFF111827), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(descText, color = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280), fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Box(
                            Modifier
                                .padding(start = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onClose)
                                .padding(8.dp)
                                .semantics { role = Role.Button; contentDescription = if (en) "Close" else "إغلاق" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuX, null, Modifier.size(20.dp), tint = Color(0xFF9CA3AF))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(borderCol))

                    // Templates Grid (7 templates)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        INFOGRAPHIC_TEMPLATES.chunked(cols).forEach { rowItems ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                rowItems.forEach { tpl ->
                                    val name = catIg(ctx, tpl.id, "name", tpl.fallbackName)
                                    val desc = catIg(ctx, tpl.id, "desc", tpl.fallbackDesc)
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .pressScale(.98f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(cardBg)
                                            .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                                            .clickable { onSelectTemplate(tpl.id, tpl.samplePrompt) }
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 10.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .border(1.dp, if (dark) Color(0xFF1F2937) else Color(0x99E5E7EB), RoundedCornerShape(12.dp)),
                                            ) {
                                                InfographicThumbnailPreview(tpl.id)
                                            }
                                            Text(name, color = if (dark) Color.White else Color(0xFF111827), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.height(4.dp))
                                            Text(desc, color = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280), fontSize = 11.5.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Column(Modifier.padding(top = 10.dp)) {
                                            Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0x991F2937) else Color(0x80E5E7EB)))
                                            Row(
                                                Modifier.fillMaxWidth().padding(top = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(useNowText, color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Text(if (en) "→" else "←", color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                                repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
