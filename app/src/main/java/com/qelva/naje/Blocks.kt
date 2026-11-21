package com.qelva.naje

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import coil.compose.AsyncImage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.math.roundToInt

/** Sends a structured reply back into the thread (ask-form answers, quiz results). Provided by MessageView. */
val LocalReply = staticCompositionLocalOf<(String) -> Unit> { {} }

private fun L(ar: String, en: String) = if (Lang.en) en else ar

/** Fenced interactive blocks inside a reply. Returns false when the fence is not one of ours (render as code). */
@Composable fun NajeBlock(lang: String, body: String, live: Boolean = false): Boolean {
    if (lang == "naje-stage") { StageCard(body); return true }
    when (lang) {
        "naje-steps" -> {
            val parsed = remember(body) { parseVisualStepsBlock(body) }
            if (parsed == null) {
                if (live) { NajeWidgetStreamingSkeleton(L("جاري تجهيز الخطوات التوضيحية...", "Preparing visual steps...")); return true }
                return false
            }
            val reply = LocalReply.current
            NajeVisualStepsList(
                heading = parsed.heading,
                subtitle = parsed.subtitle,
                steps = parsed.steps,
                live = live,
                onAskDeepDive = reply,
            )
            return true
        }
        "naje-architecture" -> {
            val parsed = remember(body) { parseArchitectureBlock(body) }
            if (parsed == null) {
                if (live) { NajeWidgetStreamingSkeleton(L("جاري بناء مخطط الهيكلة...", "Building architecture flow...")); return true }
                return false
            }
            NajeArchitectureFlowCard(parsed)
            return true
        }
        "naje-decisions" -> {
            val parsed = remember(body) { parseDecisionsBlock(body) }
            if (parsed == null) {
                if (live) { NajeWidgetStreamingSkeleton(L("جاري تجهيز النقاط الحاسمة...", "Preparing key decisions...")); return true }
                return false
            }
            NajeEngineeringDecisionsCard(heading = parsed.heading, items = parsed.items, live = live)
            return true
        }
        "naje-doc" -> {
            val j = remember(body) { parseLooseJson(body) }
            if (j == null) {
                if (live) { NajeWidgetStreamingSkeleton(L("جاري تجهيز البطاقة...", "Preparing writing card...")); return true }
                return false
            }
            val label = j.optString("label").ifBlank { L("الكتابة", "Writing") }
            val title = j.optString("title").takeIf { it.isNotBlank() }
            val subtitle = j.optString("subtitle").takeIf { it.isNotBlank() }
            val docBody = j.optString("body").ifBlank { j.optString("content") }.ifBlank { j.optString("text") }
            NajeWritingCanvasCard(label = label, title = title, subtitle = subtitle, content = docBody)
            return true
        }
        "naje-form" -> {
            val reply = LocalReply.current
            NajeFormWidget(raw = body, live = live, onSubmit = reply)
            return true
        }
        "naje-sources" -> {
            val j = remember(body) { parseLooseJson(body) }
            if (j == null) {
                if (live) { NajeWidgetStreamingSkeleton(L("جاري تحميل المصادر...", "Loading sources...")); return true }
                return false
            }
            val arr = j.optJSONArray("items") ?: JSONArray()
            val sources = (0 until arr.length()).mapNotNull { idx ->
                val it = arr.optJSONObject(idx) ?: return@mapNotNull null
                val url = it.optString("url").trim()
                if (!url.startsWith("http", ignoreCase = true)) return@mapNotNull null
                val title = it.optString("name").ifBlank { it.optString("title") }.ifBlank { url }
                NajeSourceLink(title = title, url = url)
            }
            if (sources.isNotEmpty()) {
                Box(Modifier.padding(vertical = 4.dp)) { NajeSourcesPill(sources = sources) }
            }
            return true
        }
        "naje-metrics" -> {
            NajeMetricsWidget(raw = body, live = live)
            return true
        }
        "naje-gallery" -> {
            NajeGalleryWidget(raw = body, live = live)
            return true
        }
        "naje-details" -> {
            NajeDetailsWidget(raw = body, live = live)
            return true
        }
        "naje-diagram", "naje-svg" -> {
            NajeDiagramBlock(raw = body, live = live)
            return true
        }
        "svg" -> {
            if (sanitizeSvgMarkup(body) == null && !live) return false
            NajeDiagramBlock(raw = body, live = live)
            return true
        }
        "naje-poll" -> {
            val reply = LocalReply.current
            NajeInteractivePollBlock(raw = body, live = live, onSelectOption = reply)
            return true
        }
        "naje-assessment" -> {
            val reply = LocalReply.current
            NajeAssessmentBlock(raw = body, live = live, onSubmitAnswers = reply)
            return true
        }
        "naje-clarify", "clarification" -> {
            val reply = LocalReply.current
            NajeClarificationFenceBlock(raw = body, live = live, onSubmitPlan = reply)
            return true
        }
        "naje-timeline" -> {
            NajeTimelineWidget(raw = body, live = live)
            return true
        }
        "naje-skill-work" -> {
            val j = remember(body) { parseLooseJson(body) } ?: return live
            val sw = remember(j) { SkillWork.fromJson(j) }
            val reply = LocalReply.current
            SkillWorkCard(
                work = sw,
                isLatest = true,
                onApprove = { reply(L("ابدأ", "Start")) },
                onCancel = { reply(L("إلغاء", "Cancel")) },
            )
            return true
        }
    }
    if (lang in SITE_FENCES) return SiteBlock(lang, body)   // the website's reply environment (SiteBlocks.kt)
    if (lang !in setOf("naje-quiz", "naje-cards", "naje-map", "naje-geo", "naje-choose", "naje-split", "naje-points")) {
        if (lang == "naje-copy") { CopyCard(body); return true }
        return false
    }
    val j = remember(body) { parseLooseJson(body) }
    if (j == null) {   // still streaming: exact per-widget streaming skeleton
        val label = when (lang) {
            "naje-map" -> L("جاري بناء الخريطة التفاعلية...", "Building interactive map...")
            "naje-points" -> L("جاري تنظيم النقاط التفاعلية...", "Organizing interactive points...")
            "naje-split" -> L("جاري تجهيز المقارنة...", "Preparing comparison...")
            "naje-choose" -> L("جاري تجهيز بطاقة الاختيارات...", "Preparing choices card...")
            "naje-quiz" -> L("جاري تجهيز الاختبار التفاعلي...", "Preparing interactive quiz...")
            "naje-cards" -> L("جاري تجهيز البطاقات التعليمية...", "Preparing flashcards...")
            "naje-geo" -> L("جاري تحميل بيانات الموقع...", "Loading location data...")
            else -> L("جاري تجهيز المكون التفاعلي...", "Preparing interactive widget...")
        }
        NajeWidgetStreamingSkeleton(label)
        return true
    }
    when (lang) {
        "naje-quiz" -> QuizCard(j)
        "naje-cards" -> FlashCards(j)
        "naje-map" -> FlowMap(j)
        "naje-geo" -> PlaceCard(j)
        "naje-choose" -> ChooseCard(j)
        "naje-split" -> SplitSteps(j)
        "naje-points" -> PointList(j)
        else -> return false
    }
    return true
}

private fun parseLooseJson(raw: String): JSONObject? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    val start = t.indexOf('{')
    val end = t.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val slice = t.substring(start, end + 1)
    runCatching { return JSONObject(slice) }
    val cleaned = slice.replace(Regex(",\\s*([}\\]])"), "$1")
    return runCatching { JSONObject(cleaned) }.getOrNull()
}

@Composable
private fun NajeWidgetStreamingSkeleton(label: String) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(glassFill())
            .border(1.dp, glassLine(), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(LuSparkles, null, Modifier.size(16.dp).breathe(), tint = Ink)
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = Ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .width(56.dp)
                .height(5.dp)
                .clip(CircleShape)
                .background(if (IsDark) Color(0x1AFFFFFF) else Color(0xCCE4E4E7)),
        ) {
            val x by rememberInfiniteTransition(label = "wsh").animateFloat(
                initialValue = -1f,
                targetValue = 2f,
                animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing)),
                label = "wx",
            )
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(28.dp)
                    .graphicsLayer { translationX = x * 28.dp.toPx() }
                    .clip(CircleShape)
                    .background(Ink),
            )
        }
    }
}

/* ============================================================================
 * G3-046: SEMANTIC ICON & DOMAIN RESOLUTION (najeSemanticIcons + visual decision)
 * ============================================================================ */

private val VALID_DOMAINS = setOf(
    "git", "code", "ai", "cloud", "security", "design",
    "business", "science", "history", "geography", "general",
)

private val ICON_ALIASES = mapOf(
    "tick" to "check",
    "done" to "check",
    "verify" to "check",
    "chain" to "link",
    "connect" to "link",
    "partner" to "handshake",
    "deal" to "handshake",
    "color" to "palette",
    "colors" to "palette",
    "theme" to "palette",
    "web" to "globe",
    "internet" to "globe",
    "world" to "globe",
    "photo" to "image",
    "picture" to "image",
    "team" to "users",
    "group" to "users",
    "bolt" to "zap",
    "fast" to "zap",
    "flash" to "zap",
    "idea" to "light",
    "bulb" to "light",
    "goal" to "target",
    "aim" to "target",
    "github" to "github-auth",
    "github-auth" to "github-auth",
    "oauth" to "github-auth",
    "repo-tree" to "repo-tree",
    "tree" to "repo-tree",
    "pr-diff" to "pr-diff",
    "diff" to "pr-diff",
    "pr" to "pr-diff",
    "bot" to "agent",
    "ai" to "spark",
    "sparkles" to "spark",
    "doc" to "book",
    "docs" to "book",
    "folder" to "repo",
    "repository" to "repo",
    "db" to "server",
    "database" to "server",
    "lock" to "shield",
    "auth" to "key",
    "token" to "key",
)

private val KNOWN_ICON_KEYS = setOf(
    "number", "github-auth", "repo-tree", "pr-diff",
    "user", "agent", "server", "repo", "check", "key", "layers", "search",
    "link", "handshake", "cloud", "palette", "spark", "book", "shield",
    "globe", "image", "star", "users", "zap", "code", "light", "target",
)

internal fun resolveExplicitIcon(raw: String?): String? {
    val s = raw?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
    val mapped = ICON_ALIASES[s] ?: s
    return mapped.takeIf { it in KNOWN_ICON_KEYS }
}

internal fun classifyBlockDomain(fullText: String, explicitDomain: String? = null): String {
    explicitDomain?.trim()?.lowercase()?.takeIf { it in VALID_DOMAINS }?.let { return it }
    val t = fullText.lowercase()
    return when {
        Regex("(github|جيت ?هاب|جيت ?هب|قيت ?هاب|pull request|\\bpr\\b|commit|branch|\\brepo\\b|مستودع|دمج)").containsMatchIn(t) -> "git"
        Regex("(أمان|حماية|تشفير|مصادقة|\\bauth\\b|oauth|\\btoken\\b|\\bjwt\\b|\\bssl\\b|security|firewall|صلاحيات)").containsMatchIn(t) -> "security"
        Regex("(سحابة|سيرفر|خادم|docker|kubernetes|firebase|\\baws\\b|vercel|cloud|deploy|استضافة|نشر)").containsMatchIn(t) -> "cloud"
        Regex("(ذكاء اصطناعي|نموذج|\\bllm\\b|\\bprompt\\b|\\bagent\\b|وكيل|neural|embedding|\\brag\\b|\\bai\\b)").containsMatchIn(t) -> "ai"
        Regex("(برمجة|كود|\\bapi\\b|database|\\bsql\\b|react|kotlin|typescript|backend|frontend|function|خوارزمية|قاعدة بيانات)").containsMatchIn(t) -> "code"
        Regex("(تصميم|واجهة|\\bui\\b|\\bux\\b|لون|ألوان|خطوط|figma|design|typography|\\bcss\\b|layout)").containsMatchIn(t) -> "design"
        Regex("(تسويق|مبيعات|عملاء|شركة|استراتيجية|نمو|إيرادات|business|marketing|startup|\\bkpi\\b)").containsMatchIn(t) -> "business"
        Regex("(فيزياء|كيمياء|أحياء|طب|فضاء|خلية|ذرة|طاقة|physics|biology|chemistry|science|space|quantum)").containsMatchIn(t) -> "science"
        Regex("(تاريخ|حضارة|عصر|قرن|حرب|ثورة|ملوك|history|ancient|century|empire)").containsMatchIn(t) -> "history"
        Regex("(جغرافيا|دولة|مدينة|قارة|بحر|جبل|خريطة|geography|country|city|mountain|ocean)").containsMatchIn(t) -> "geography"
        else -> "general"
    }
}

internal fun resolveItemSemanticIcon(
    explicitIcon: String? = null,
    domain: String = "general",
    title: String = "",
    body: String? = null,
    allowGitCards: Boolean = false,
    fallbackToNumber: Boolean = true,
): String {
    resolveExplicitIcon(explicitIcon)?.let { return it }
    val combined = "$title ${body.orEmpty()}"
    if (allowGitCards || domain == "git") {
        if (allowGitCards && Regex("github.*(auth|login|oauth|ربط|مصادقة|حساب)|oauth.*github", RegexOption.IGNORE_CASE).containsMatchIn(combined)) {
            return "github-auth"
        }
        if (allowGitCards && Regex("repo|مستودع|ملفات|شجرة|tree|structure|هيكل", RegexOption.IGNORE_CASE).containsMatchIn(combined)) {
            return "repo-tree"
        }
        if (allowGitCards && Regex("pull request|\\bpr\\b|diff|تعديل|مراجعة التغييرات|commit", RegexOption.IGNORE_CASE).containsMatchIn(combined)) {
            return "pr-diff"
        }
    }
    return when {
        Regex("(مفتاح|رمز|\\bkey\\b|\\btoken\\b|password|secret|مصادقة|auth)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "key"
        Regex("(فريق|مستخدمين|أعضاء|team|users|members)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "users"
        Regex("(مستخدم|حساب|عميل|شخص|\\buser\\b|profile)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "user"
        Regex("(وكيل|مساعد|ذكي|\\bagent\\b|\\bbot\\b|assistant)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "agent"
        Regex("(خادم|سيرفر|قاعدة بيانات|\\bserver\\b|backend|database|\\bsql\\b)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "server"
        Regex("(مستودع|مجلد|ملفات|\\brepo\\b|folder|directory)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "repo"
        Regex("(تحقق|اختبار|تأكيد|نجاح|\\bcheck\\b|\\btest\\b|verify)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "check"
        Regex("(أمان|حماية|تشفير|قفل|صلاحيات|shield|security|encrypt)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "shield"
        Regex("(بحث|فحص|استكشاف|تحليل|search|inspect|scan|audit)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "search"
        Regex("(ربط|تكامل|اتصال|رابط|\\blink\\b|connect|webhook|integration)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "link"
        Regex("(تعاون|شراكة|اتفاق|handshake|partner)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "handshake"
        Regex("(سحابة|استضافة|رفع|نشر|cloud|deploy|hosting)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "cloud"
        Regex("(لون|ألوان|تصميم|مظهر|palette|color|theme|design)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "palette"
        Regex("(كتاب|درس|توثيق|شرح|مرجع|book|docs|guide)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "book"
        Regex("(ويب|إنترنت|عالم|موقع|دولة|globe|web|world)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "globe"
        Regex("(صورة|صور|رسم|معرض|image|photo|gallery)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "image"
        Regex("(ميزة|نجمة|تقييم|أفضل|star|highlight|best)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "star"
        Regex("(سرعة|فوري|طاقة|أداء|zap|fast|speed|performance)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "zap"
        Regex("(كود|برمجة|سكريبت|دالة|code|script|syntax)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "code"
        Regex("(فكرة|نصيحة|ملاحظة|إضاءة|idea|tip|insight|light)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "light"
        Regex("(هدف|خطة|قرار|نتيجة|target|goal|plan|decision)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "target"
        Regex("(طبقة|مراحل|هيكلة|layers|architecture|stack)", RegexOption.IGNORE_CASE).containsMatchIn(combined) -> "layers"
        fallbackToNumber -> "number"
        else -> when (domain) {
            "git" -> "repo"
            "code" -> "code"
            "ai" -> "spark"
            "cloud" -> "cloud"
            "security" -> "shield"
            "design" -> "palette"
            "business" -> "target"
            "science" -> "light"
            "history" -> "book"
            "geography" -> "globe"
            else -> "layers"
        }
    }
}

@Composable
internal fun NajeSemanticIcon(
    icon: String,
    stepNumber: Int = 1,
    modifier: Modifier = Modifier,
    tint: Color = Ink,
) {
    if (icon == "number") {
        Text(
            text = String.format(java.util.Locale.US, "%02d", stepNumber.coerceAtLeast(1)),
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
    } else {
        Icon(blockIcon(icon), null, modifier, tint = tint)
    }
}

/* ============================================================================
 * G3-045: SMART VISUAL SLOT (safeReplyPhoto + Cache/Inflight/Semaphore + Auth)
 * ============================================================================ */

internal fun safeReplyPhoto(url: String?): Boolean {
    val u = url?.trim() ?: return false
    if (u.startsWith("/api/media/", ignoreCase = true)) return true
    if (!u.startsWith("https://", ignoreCase = true)) return false
    if (Regex("javascript\\s*:|data:text/html", RegexOption.IGNORE_CASE).containsMatchIn(u)) return false
    val host = runCatching { java.net.URI(u).host?.lowercase() }.getOrNull()?.takeIf { it.isNotBlank() } ?: return false
    if (host == "localhost" || host == "0.0.0.0" || host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.") || host.endsWith(".local")) return false
    return true
}

internal data class ResolvedWebVisual(
    val url: String,
    val source: String = "",
    val credit: String = "",
    val alt: String = "",
)

internal data class ItemVisualDecision(
    val mode: String, // "photo" | "icon"
    val query: String? = null,
)

internal fun decideItemVisualMode(
    title: String,
    body: String? = null,
    tag: String? = null,
    blockTitle: String? = null,
    domain: String? = null,
    explicitIcon: String? = null,
    explicitFig: String? = null,
    explicitVisual: String? = null,
    explicitSrc: String? = null,
): ItemVisualDecision {
    if (safeReplyPhoto(explicitSrc)) return ItemVisualDecision("photo", explicitFig?.takeIf { it.isNotBlank() } ?: title)
    val ev = explicitVisual?.trim()?.lowercase()
    if (ev == "icon" || explicitIcon in setOf("github-auth", "repo-tree", "pr-diff")) {
        return ItemVisualDecision("icon", null)
    }
    if (ev == "photo" || !explicitFig.isNullOrBlank()) {
        val q = (explicitFig?.takeIf { it.isNotBlank() } ?: title).trim()
        return if (q.length >= 2) ItemVisualDecision("photo", q) else ItemVisualDecision("icon", null)
    }
    val d = domain ?: classifyBlockDomain("$blockTitle $title ${body.orEmpty()} ${tag.orEmpty()}")
    if (d in setOf("history", "geography", "science")) {
        val q = title.trim()
        if (q.length >= 3 && !Regex("[{}\\[\\]<>`;()]").containsMatchIn(q)) {
            return ItemVisualDecision("photo", q)
        }
    }
    return ItemVisualDecision("icon", null)
}

private object SmartVisualFetcher {
    private const val MAX_CACHE = 300
    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, ResolvedWebVisual?>(MAX_CACHE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ResolvedWebVisual?>?): Boolean = size > MAX_CACHE
    }
    private val inflight = java.util.concurrent.ConcurrentHashMap<String, Deferred<ResolvedWebVisual?>>()
    private val semaphore = Semaphore(4)

    private suspend fun authToken(): String? {
        val user = Backend.auth?.currentUser ?: return null
        return suspendCoroutine { cont ->
            user.getIdToken(false)
                .addOnSuccessListener { res -> cont.resume(res.token) }
                .addOnFailureListener { cont.resume(null) }
        }
    }

    suspend fun fetch(query: String): ResolvedWebVisual? {
        val clean = query.trim()
        if (clean.length < 2) return null
        val key = clean.lowercase()
        synchronized(cacheLock) {
            if (cache.containsKey(key)) return cache[key]
        }
        inflight[key]?.let { return it.await() }

        val deferred = CompletableDeferred<ResolvedWebVisual?>()
        val prev = inflight.putIfAbsent(key, deferred)
        if (prev != null) return prev.await()

        try {
            val result = semaphore.withPermit {
                val token = authToken()
                if (token.isNullOrBlank()) return@withPermit null
                withContext(Dispatchers.IO) {
                    runCatching {
                        val u = "${BuildConfig.API_BASE}/api/web-images/search?q=${java.net.URLEncoder.encode(clean, "UTF-8")}&perPage=1&orientation=landscape"
                        val conn = (java.net.URL(u).openConnection() as java.net.HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 10_000
                            readTimeout = 10_000
                            setRequestProperty("Authorization", "Bearer $token")
                        }
                        try {
                            if (conn.responseCode !in 200..299) return@runCatching null
                            val body = conn.inputStream.bufferedReader().use { it.readText() }
                            val j = JSONObject(body)
                            val first = j.optJSONArray("items")?.optJSONObject(0) ?: return@runCatching null
                            val rawUrl = first.optString("url").trim()
                            if (!safeReplyPhoto(rawUrl)) {
                                synchronized(cacheLock) { cache[key] = null }
                                return@runCatching null
                            }
                            val src = first.optString("source").ifBlank { first.optString("credit") }
                            val cr = first.optString("credit").ifBlank { first.optString("source") }
                            val alt = first.optString("alt").ifBlank { clean }
                            ResolvedWebVisual(url = rawUrl, source = src, credit = cr, alt = alt).also { hit ->
                                synchronized(cacheLock) { cache[key] = hit }
                            }
                        } finally {
                            conn.disconnect()
                        }
                    }.getOrNull()
                }
            }
            deferred.complete(result)
            return result
        } catch (t: Throwable) {
            deferred.complete(null)
            return null
        } finally {
            inflight.remove(key, deferred)
        }
    }
}

internal data class SmartItemVisualState(
    val decision: ItemVisualDecision,
    val photo: ResolvedWebVisual?,
    val markFailed: () -> Unit,
)

@Composable
internal fun useSmartItemVisual(
    title: String,
    body: String? = null,
    tag: String? = null,
    blockTitle: String? = null,
    domain: String? = null,
    explicitIcon: String? = null,
    explicitFig: String? = null,
    explicitVisual: String? = null,
    initialSrc: String? = null,
    initialSource: String? = null,
    initialCredit: String? = null,
    live: Boolean = false,
): SmartItemVisualState {
    val decision = remember(title, body, tag, blockTitle, domain, explicitIcon, explicitFig, explicitVisual, initialSrc) {
        decideItemVisualMode(
            title = title,
            body = body,
            tag = tag,
            blockTitle = blockTitle,
            domain = domain,
            explicitIcon = explicitIcon,
            explicitFig = explicitFig,
            explicitVisual = explicitVisual,
            explicitSrc = initialSrc,
        )
    }
    val validInitial = remember(initialSrc) { initialSrc?.takeIf { safeReplyPhoto(it) } }
    var resolved by remember(validInitial, initialSource, initialCredit, title) {
        mutableStateOf(
            validInitial?.let {
                ResolvedWebVisual(
                    url = it,
                    source = initialSource?.takeIf { s -> s.isNotBlank() } ?: initialCredit.orEmpty(),
                    credit = initialCredit?.takeIf { s -> s.isNotBlank() } ?: initialSource.orEmpty(),
                    alt = title,
                )
            }
        )
    }
    var imgFailed by remember(validInitial, decision.query) { mutableStateOf(false) }

    LaunchedEffect(validInitial, live, decision.mode, decision.query) {
        imgFailed = false
        if (validInitial != null) return@LaunchedEffect
        val q = decision.query
        if (live || decision.mode != "photo" || q.isNullOrBlank()) return@LaunchedEffect
        SmartVisualFetcher.fetch(q)?.let { hit -> resolved = hit }
    }

    val activePhoto = resolved?.takeIf { !imgFailed && safeReplyPhoto(it.url) }
    return SmartItemVisualState(
        decision = decision,
        photo = activePhoto,
        markFailed = { imgFailed = true },
    )
}

@Composable
internal fun NajeSmartPhotoThumbnail(
    photo: ResolvedWebVisual?,
    alt: String,
    onFailed: () -> Unit,
    sizeDp: androidx.compose.ui.unit.Dp = 56.dp,
    cornerDp: androidx.compose.ui.unit.Dp = 16.dp,
    fallback: @Composable () -> Unit,
) {
    var zoomOpen by remember { mutableStateOf(false) }
    if (photo == null) {
        fallback()
        return
    }
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(cornerDp))
            .background(glassWellFill())
            .border(1.dp, glassWellBorder(), RoundedCornerShape(cornerDp))
            .clickable { zoomOpen = true },
    ) {
        AsyncImage(
            model = photo.url,
            contentDescription = photo.alt.ifBlank { alt },
            contentScale = ContentScale.Crop,
            onError = { onFailed() },
            modifier = Modifier.fillMaxSize(),
        )
    }
    if (zoomOpen) {
        DeckViewer(listOf(photo.url), 0) { zoomOpen = false }
    }
}

@Composable
internal fun NajeSmartIconOrThumb(
    title: String,
    body: String? = null,
    tag: String? = null,
    blockTitle: String? = null,
    domain: String? = null,
    explicitIcon: String? = null,
    explicitFig: String? = null,
    explicitVisual: String? = null,
    initialSrc: String? = null,
    initialSource: String? = null,
    initialCredit: String? = null,
    stepNumber: Int = 1,
    iconKey: String,
    live: Boolean = false,
    thumbSizeDp: androidx.compose.ui.unit.Dp = 48.dp,
    iconBoxModifier: Modifier = Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(glassWellFill())
        .border(1.dp, glassWellBorder(), RoundedCornerShape(12.dp)),
    iconSizeDp: androidx.compose.ui.unit.Dp = 20.dp,
    iconTint: Color = Ink,
) {
    val vis = useSmartItemVisual(
        title = title,
        body = body,
        tag = tag,
        blockTitle = blockTitle,
        domain = domain,
        explicitIcon = explicitIcon,
        explicitFig = explicitFig,
        explicitVisual = explicitVisual,
        initialSrc = initialSrc,
        initialSource = initialSource,
        initialCredit = initialCredit,
        live = live,
    )
    NajeSmartPhotoThumbnail(
        photo = vis.photo,
        alt = title,
        onFailed = vis.markFailed,
        sizeDp = thumbSizeDp,
        cornerDp = 12.dp,
    ) {
        Box(iconBoxModifier, contentAlignment = Alignment.Center) {
            NajeSemanticIcon(
                icon = iconKey,
                stepNumber = stepNumber,
                modifier = Modifier.size(iconSizeDp),
                tint = iconTint,
            )
        }
    }
}

@Composable
internal fun NajeInlineRich(
    text: String,
    color: Color = Ink,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 21.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Unspecified,
    fontFeatureSettings: String? = null,
) {
    val annotated = najeInlineAnnotated(text)
    Text(
        text = annotated,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        style = LocalTextStyle.current.copy(
            textDirection = TextDirection.Content,
            fontFeatureSettings = fontFeatureSettings,
        ),
        modifier = modifier,
    )
}

/* ============================================================================
 * VISUAL STEPS + GIT CARDS + ARCHITECTURE + DECISIONS (Upgraded with Smart Visuals)
 * ============================================================================ */

private data class VisualStepItem(
    val title: String,
    val description: String,
    val number: Int = 1,
    val icon: String = "number",
    val domain: String = "general",
    val tag: String? = null,
    val src: String? = null,
    val fig: String? = null,
    val visualMode: String? = null,
    val source: String? = null,
    val credit: String? = null,
)

private data class VisualStepsBlock(
    val heading: String,
    val subtitle: String?,
    val steps: List<VisualStepItem>,
)

private fun isTableSeparatorLine(line: String): Boolean =
    Regex("^\\s*\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?\\s*$").matches(line)

private fun parseKeyPrefix(line: String, vararg prefixes: String): String? {
    val trimmed = line.trim()
    for (p in prefixes) {
        if (trimmed.startsWith(p, ignoreCase = true)) {
            return trimmed.substring(p.length).trim()
        }
    }
    return null
}

private fun parseVisualStepsBlock(raw: String): VisualStepsBlock? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    if (t.startsWith("{")) {
        val j = parseLooseJson(t) ?: return null
        val arr = j.optJSONArray("steps") ?: j.optJSONArray("items") ?: return null
        val heading = j.optString("heading").ifBlank { j.optString("title") }.trim()
        val subtitle = j.optString("subtitle").ifBlank { j.optString("summary") }.trim().takeIf { it.isNotBlank() }
        val rawText = buildString {
            append(heading).append(' ').append(subtitle.orEmpty())
            for (i in 0 until arr.length()) {
                val it = arr.optJSONObject(i) ?: continue
                append(' ').append(it.optString("title")).append(' ').append(it.optString("description")).append(' ').append(it.optString("text"))
            }
        }
        val domain = classifyBlockDomain(rawText, j.optString("domain").takeIf { it.isNotBlank() })
        val steps = (0 until arr.length()).mapNotNull { idx ->
            val it = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = it.optString("title").ifBlank { it.optString("step") }.ifBlank { it.optString("name") }.trim()
            val desc = it.optString("body").ifBlank { it.optString("description") }.ifBlank { it.optString("text") }.ifBlank { it.optString("detail") }.trim()
            if (title.isBlank() && desc.isBlank()) return@mapNotNull null
            val n = it.optInt("number", 0).takeIf { v -> v > 0 } ?: it.optString("n").toIntOrNull() ?: (idx + 1)
            val icon = resolveItemSemanticIcon(
                explicitIcon = it.optString("icon").takeIf { s -> s.isNotBlank() },
                domain = domain,
                title = title,
                body = desc,
                allowGitCards = true,
                fallbackToNumber = domain == "general",
            )
            VisualStepItem(
                title = title.ifBlank { desc },
                description = if (title.isBlank()) "" else desc,
                number = n,
                icon = icon,
                domain = domain,
                tag = it.optString("tag").trim().takeIf { s -> s.isNotBlank() },
                src = it.optString("src").trim().takeIf { s -> s.isNotBlank() },
                fig = it.optString("fig").trim().takeIf { s -> s.isNotBlank() },
                visualMode = it.optString("visualMode").ifBlank { it.optString("visual") }.ifBlank { it.optString("media") }.trim().takeIf { s -> s.isNotBlank() },
                source = it.optString("source").trim().takeIf { s -> s.isNotBlank() },
                credit = it.optString("credit").trim().takeIf { s -> s.isNotBlank() },
            )
        }
        if (steps.isEmpty()) return null
        return VisualStepsBlock(heading = heading, subtitle = subtitle, steps = steps)
    }

    var heading = ""
    var subtitle: String? = null
    var explicitDomain: String? = null
    data class RawEntry(val title: String, val body: String, val explicitIcon: String?, val tag: String?)
    val rawEntries = mutableListOf<RawEntry>()
    for (line in t.lines()) {
        val l = line.trim()
        if (l.isEmpty() || isTableSeparatorLine(l)) continue
        val parsedDomain = parseKeyPrefix(l, "المجال:", "domain:")
        if (parsedDomain != null) { explicitDomain = parsedDomain; continue }
        val parsedHeading = parseKeyPrefix(l, "عنوان:", "العنوان:", "title:", "heading:")
        if (parsedHeading != null) { heading = parsedHeading; continue }
        val parsedSubtitle = parseKeyPrefix(l, "وصف:", "الوصف:", "فرعي:", "subtitle:")
        if (parsedSubtitle != null) { subtitle = parsedSubtitle; continue }
        if (l.startsWith("#") && heading.isBlank()) {
            heading = l.trimStart('#', ' ')
            continue
        }
        if ('|' in l) {
            val parts = l.trim('|').split('|').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isEmpty()) continue
            val col0 = parts[0].lowercase()
            if (rawEntries.isEmpty() && (col0 == "الخطوة" || col0 == "step") && parts.getOrNull(1)?.lowercase() in setOf("ماذا يحدث", "الوصف", "what happens", "description")) {
                continue
            }
            val rawTitle = parts[0].replace(Regex("^(\\d+|[\\u0660-\\u0669]+)[.)\\-]\\s*"), "")
            var expIcon: String? = null
            var tag: String? = null
            var bodyParts = parts.drop(1)
            if (parts.size >= 3) {
                val lastIcon = resolveExplicitIcon(parts.last())
                val prevIcon = if (parts.size >= 4) resolveExplicitIcon(parts[parts.size - 2]) else null
                if (lastIcon != null) {
                    expIcon = parts.last()
                    bodyParts = parts.subList(1, parts.size - 1)
                } else if (prevIcon != null) {
                    expIcon = parts[parts.size - 2]
                    tag = parts.last()
                    bodyParts = parts.subList(1, parts.size - 2)
                }
            }
            val desc = bodyParts.joinToString(" — ")
            if (heading.isBlank() && rawEntries.isEmpty() && (rawTitle.endsWith(":") || rawTitle.endsWith("：") || Regex("الدليل الشامل|ملخص عام|نظرة عامة").containsMatchIn("$rawTitle $desc"))) {
                heading = rawTitle.trimEnd(':', '：').trim()
                subtitle = desc.takeIf { it.isNotBlank() }
                continue
            }
            if (rawTitle.isNotBlank() || desc.isNotBlank()) {
                rawEntries += RawEntry(rawTitle.ifBlank { desc }, if (rawTitle.isBlank()) "" else desc, expIcon, tag)
            }
        }
    }
    if (rawEntries.isEmpty()) return null
    val fullText = "$heading ${subtitle.orEmpty()} ${rawEntries.joinToString(" ") { "${it.title} ${it.body}" }}"
    val domain = classifyBlockDomain(fullText, explicitDomain)
    val steps = rawEntries.mapIndexed { idx, entry ->
        VisualStepItem(
            title = entry.title,
            description = entry.body,
            number = idx + 1,
            icon = resolveItemSemanticIcon(
                explicitIcon = entry.explicitIcon,
                domain = domain,
                title = entry.title,
                body = entry.body,
                allowGitCards = true,
                fallbackToNumber = domain == "general",
            ),
            domain = domain,
            tag = entry.tag,
        )
    }
    return VisualStepsBlock(heading = heading, subtitle = subtitle, steps = steps)
}

@Composable
private fun GitHubMarkIcon(modifier: Modifier = Modifier, tint: Color = Ink) {
    val path = remember {
        PathParser().parsePathString(
            "M12 0.296997C5.37 0.296997 0 5.67 0 12.297C0 17.6 3.438 22.097 8.205 23.682C8.805 23.795 9.025 23.424 9.025 23.105C9.025 22.82 9.015 22.065 9.01 21.065C5.672 21.789 4.968 19.455 4.968 19.455C4.422 18.07 3.633 17.7 3.633 17.7C2.546 16.956 3.717 16.971 3.717 16.971C4.922 17.055 5.555 18.207 5.555 18.207C6.625 20.042 8.364 19.512 9.05 19.205C9.158 18.429 9.467 17.9 9.81 17.6C7.145 17.3 4.344 16.268 4.344 11.67C4.344 10.36 4.809 9.29 5.579 8.45C5.444 8.147 5.039 6.927 5.684 5.274C5.684 5.274 6.689 4.952 8.984 6.504C9.944 6.237 10.964 6.105 11.984 6.099C13.004 6.105 14.024 6.237 14.984 6.504C17.264 4.952 18.269 5.274 18.269 5.274C18.914 6.927 18.509 8.147 18.389 8.45C19.154 9.29 19.619 10.36 19.619 11.67C19.619 16.28 16.814 17.295 14.144 17.59C14.564 17.95 14.954 18.686 14.954 19.81C14.954 21.416 14.939 22.706 14.939 23.096C14.939 23.411 15.149 23.786 15.764 23.666C20.565 22.092 24 17.592 24 12.297C24 5.67 18.627 0.296997 12 0.296997Z"
        ).toPath()
    }
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        drawContext.transform.scale(sx, sy, pivot = Offset.Zero)
        drawPath(path = path, color = tint)
    }
}

@Composable
private fun StepVisualThumbnail(
    step: VisualStepItem,
    heading: String?,
    live: Boolean,
    onClick: () -> Unit,
    onResolvedPhoto: (ResolvedWebVisual) -> Unit,
) {
    val icon = step.icon
    val isSpecialGitCard = icon == "github-auth" || icon == "repo-tree" || icon == "pr-diff"
    val vis = useSmartItemVisual(
        title = step.title,
        body = step.description,
        tag = step.tag,
        blockTitle = heading,
        domain = step.domain,
        explicitIcon = step.icon,
        explicitFig = step.fig,
        explicitVisual = if (isSpecialGitCard) "icon" else step.visualMode,
        initialSrc = step.src,
        initialSource = step.source,
        initialCredit = step.credit,
        live = live,
    )
    LaunchedEffect(vis.photo?.url) {
        vis.photo?.let { onResolvedPhoto(it) }
    }
    val shape = RoundedCornerShape(16.dp)
    when {
        icon == "github-auth" -> Box(
            Modifier
                .size(56.dp)
                .pressScale(0.95f)
                .clip(shape)
                .background(glassWellFill())
                .border(1.dp, glassWellBorder(), shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            GitHubMarkIcon(Modifier.size(28.dp), tint = Ink)
        }
        icon == "repo-tree" -> Column(
            Modifier
                .size(56.dp)
                .pressScale(0.95f)
                .clip(shape)
                .background(glassWellFill())
                .border(1.dp, glassWellBorder(), shape)
                .clickable(onClick = onClick)
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Outlined.Folder, null, Modifier.size(10.dp), tint = Muted)
                Text("repo", fontSize = 7.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Muted)
            }
            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(if (IsDark) Color(0xFF52525B) else Color(0xFFD4D4D8)))
            Box(Modifier.fillMaxWidth(0.8f).height(3.dp).clip(CircleShape).background(if (IsDark) Color(0xFF3F3F46) else Color(0xFFE4E4E7)))
            Box(Modifier.fillMaxWidth(0.6f).height(3.dp).clip(CircleShape).background(if (IsDark) Color(0xFF3F3F46) else Color(0xFFE4E4E7)))
        }
        icon == "pr-diff" -> CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                Modifier
                    .size(56.dp)
                    .pressScale(0.95f)
                    .clip(shape)
                    .background(glassWellFill())
                    .border(1.dp, glassWellBorder(), shape)
                    .clickable(onClick = onClick)
                    .padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Text(
                    "- old",
                    color = if (IsDark) Color(0xFFFDA4AF) else Color(0xFFBE123C),
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(Color(0x26F43F5E)).padding(horizontal = 4.dp, vertical = 1.dp),
                )
                Text(
                    "+ new",
                    color = if (IsDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(Color(0x2610B981)).padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        vis.photo != null -> Box(
            Modifier
                .size(64.dp)
                .pressScale(0.95f)
                .clip(shape)
                .background(glassWellFill())
                .border(1.dp, glassWellBorder(), shape)
                .clickable(onClick = onClick),
        ) {
            AsyncImage(
                model = vis.photo.url,
                contentDescription = vis.photo.alt.ifBlank { step.title },
                contentScale = ContentScale.Crop,
                onError = { vis.markFailed() },
                modifier = Modifier.fillMaxSize(),
            )
        }
        else -> Box(
            Modifier
                .size(48.dp)
                .pressScale(0.95f)
                .clip(shape)
                .background(glassWellFill())
                .border(1.dp, glassWellBorder(), shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            NajeSemanticIcon(icon = icon, stepNumber = step.number, modifier = Modifier.size(20.dp), tint = Ink)
        }
    }
}

@Composable
private fun NajeVisualStepsList(
    heading: String,
    subtitle: String?,
    steps: List<VisualStepItem>,
    live: Boolean,
    onAskDeepDive: (String) -> Unit,
) {
    if (steps.isEmpty()) return
    var activeModalStep by remember { mutableStateOf<VisualStepItem?>(null) }
    val resolvedMap = remember(steps) { mutableStateMapOf<Int, ResolvedWebVisual>() }
    val shape = RoundedCornerShape(22.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape)
                .padding(16.dp),
        ) {
            if (heading.isNotBlank() || !subtitle.isNullOrBlank()) {
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    if (heading.isNotBlank()) {
                        Text(
                            text = heading,
                            color = Ink,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 25.sp,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = Muted,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()).padding(bottom = 8.dp))
            }
            steps.forEachIndexed { idx, step ->
                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                val cachedPhoto = resolvedMap[step.number]
                val effectiveStep = if (cachedPhoto != null && step.src == null) {
                    step.copy(src = cachedPhoto.url, source = cachedPhoto.source, credit = cachedPhoto.credit)
                } else step
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${step.number}. ${step.title}",
                                color = Ink,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 22.sp,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum", textDirection = TextDirection.Content),
                            )
                            step.tag?.let { tg ->
                                Text(
                                    text = tg,
                                    color = Muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(glassWellFill())
                                        .border(1.dp, glassWellBorder(), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (step.description.isNotBlank()) {
                            NajeInlineRich(
                                text = step.description,
                                color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontSize = 14.sp,
                                lineHeight = 24.sp,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    StepVisualThumbnail(
                        step = effectiveStep,
                        heading = heading,
                        live = live,
                        onResolvedPhoto = { p -> resolvedMap[step.number] = p },
                        onClick = { activeModalStep = effectiveStep },
                    )
                }
            }
        }
    }
    activeModalStep?.let { modalStep ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { activeModalStep = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.70f))
                    .clickable { activeModalStep = null }
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val mShape = RoundedCornerShape(24.dp)
                    Column(
                        Modifier
                            .widthIn(max = 512.dp)
                            .fillMaxWidth()
                            .clip(mShape)
                            .background(glassFill())
                            .border(1.dp, glassLine(), mShape)
                            .clickable(enabled = false) {},
                    ) {
                        Row(
                            Modifier.fillMaxWidth().background(glassBar()).padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = L("الخطوة ${String.format(java.util.Locale.US, "%02d", modalStep.number)}", "Step ${modalStep.number}") +
                                    (modalStep.tag?.let { " · $it" } ?: ""),
                                color = Muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton({ activeModalStep = null }, Modifier.size(36.dp)) {
                                Icon(Icons.Outlined.Close, L("إغلاق", "Close"), tint = Muted, modifier = Modifier.size(18.dp))
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            modalStep.src?.let { src ->
                                Column(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                        .background(if (IsDark) Color(0x40000000) else Color(0x8CFFFFFF))
                                        .border(1.dp, glassWellBorder(), RoundedCornerShape(16.dp)),
                                ) {
                                    AsyncImage(
                                        model = src,
                                        contentDescription = modalStep.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                                    )
                                    val credit = modalStep.source ?: modalStep.credit
                                    if (!credit.isNullOrBlank()) {
                                        Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                                        Text(credit, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                                if (modalStep.src == null) {
                                    Box(
                                        Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(glassWellFill()).border(1.dp, glassWellBorder(), RoundedCornerShape(16.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NajeSemanticIcon(icon = modalStep.icon, stepNumber = modalStep.number, modifier = Modifier.size(24.dp), tint = Ink)
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "${modalStep.number}. ${modalStep.title}",
                                        color = Ink,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 25.sp,
                                    )
                                    if (modalStep.description.isNotBlank()) {
                                        Text(
                                            text = modalStep.description,
                                            color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                            fontSize = 14.sp,
                                            lineHeight = 22.sp,
                                            modifier = Modifier.padding(top = 8.dp),
                                        )
                                    }
                                }
                            }
                            if (!live) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Button(
                                        onClick = {
                                            onAskDeepDive(
                                                L(
                                                    "اشرح لي هذه الخطوة بتفصيل عملي أوضح: «${modalStep.title}» (${modalStep.description})",
                                                    "Explain this step in practical detail: «${modalStep.title}» (${modalStep.description})",
                                                )
                                            )
                                            activeModalStep = null
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
                                    ) {
                                        Icon(Icons.Outlined.Lightbulb, null, Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(L("تعمّق في هذه الخطوة مع ناجي", "Explore this step with NAJE"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ArchitectureLayer(
    val name: String,
    val role: String,
    val icon: String? = null,
)

private data class ArchitectureBlock(
    val title: String,
    val layers: List<ArchitectureLayer>,
)

private fun parseArchitectureBlock(raw: String): ArchitectureBlock? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    if (t.startsWith("{")) {
        val j = parseLooseJson(t) ?: return null
        val arr = j.optJSONArray("layers") ?: j.optJSONArray("nodes") ?: j.optJSONArray("items") ?: return null
        val layers = (0 until arr.length()).mapNotNull { idx ->
            val it = arr.optJSONObject(idx) ?: return@mapNotNull null
            val name = it.optString("name").ifBlank { it.optString("layer") }.ifBlank { it.optString("title") }.trim()
            val role = it.optString("role").ifBlank { it.optString("subtitle") }.ifBlank { it.optString("text") }.ifBlank { it.optString("description") }.trim()
            if (name.isBlank() && role.isBlank()) return@mapNotNull null
            ArchitectureLayer(
                name = name.ifBlank { role },
                role = if (name.isBlank()) "" else role,
                icon = resolveExplicitIcon(it.optString("icon")),
            )
        }
        if (layers.isEmpty()) return null
        return ArchitectureBlock(
            title = j.optString("title").ifBlank { j.optString("heading") }.trim(),
            layers = layers,
        )
    }

    var title = ""
    val layers = mutableListOf<ArchitectureLayer>()
    for (line in t.lines()) {
        val l = line.trim()
        if (l.isEmpty() || isTableSeparatorLine(l)) continue
        val parsedTitle = parseKeyPrefix(l, "عنوان:", "العنوان:", "title:", "heading:")
        if (parsedTitle != null) { title = parsedTitle; continue }
        if (l.startsWith("#") && title.isBlank()) {
            title = l.trimStart('#', ' ')
            continue
        }
        if ('|' in l) {
            val parts = l.trim('|').split('|').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isEmpty()) continue
            val col0 = parts[0].lowercase()
            if (layers.isEmpty() && (col0 == "الطبقة" || col0 == "layer") && parts.getOrNull(1)?.lowercase() in setOf("دورها", "الدور", "role", "responsibility")) {
                continue
            }
            val expIcon = if (parts.size >= 3) resolveExplicitIcon(parts.last()) else null
            val bodyParts = if (expIcon != null) parts.subList(1, parts.size - 1) else parts.drop(1)
            val name = parts[0].replace(Regex("^(\\d+|[\\u0660-\\u0669]+)[.)\\-]\\s*"), "")
            val role = bodyParts.joinToString(" — ")
            if (name.isNotBlank() || role.isNotBlank()) {
                layers += ArchitectureLayer(name = name.ifBlank { role }, role = if (name.isBlank()) "" else role, icon = expIcon)
            }
        }
    }
    if (layers.isEmpty()) return null
    return ArchitectureBlock(title = title, layers = layers)
}

@Composable
private fun NajeArchitectureFlowCard(block: ArchitectureBlock) {
    val domain = remember(block) {
        classifyBlockDomain("${block.title} ${block.layers.joinToString(" ") { "${it.name} ${it.role}" }}")
    }
    val shape = RoundedCornerShape(22.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape)
                .padding(16.dp),
        ) {
            Text(
                text = block.title.ifBlank { L("هيكلة وترابط العناصر", "Architecture Flow") },
                color = Ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 14.dp).semantics { heading() },
            )
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                block.layers.forEachIndexed { idx, layer ->
                    val iconKey = layer.icon ?: resolveItemSemanticIcon(
                        domain = domain,
                        title = layer.name,
                        body = layer.role,
                        fallbackToNumber = false,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassWellFill())
                            .border(1.dp, glassWellBorder(), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(glassInputFill())
                                .border(1.dp, glassWellBorder(), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            NajeSemanticIcon(icon = iconKey, stepNumber = idx + 1, modifier = Modifier.size(18.dp), tint = Ink)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = layer.name,
                            color = Ink,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        if (layer.role.isNotBlank()) {
                            NajeInlineRich(
                                text = layer.role,
                                color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    if (idx < block.layers.lastIndex) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Muted,
                            modifier = Modifier.padding(vertical = 6.dp).size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class EngineeringDecisionItem(
    val decision: String,
    val reason: String,
    val icon: String? = null,
    val src: String? = null,
    val fig: String? = null,
    val visualMode: String? = null,
    val source: String? = null,
    val credit: String? = null,
)

private data class DecisionsBlock(
    val heading: String,
    val items: List<EngineeringDecisionItem>,
)

private fun parseDecisionsBlock(raw: String): DecisionsBlock? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    if (t.startsWith("{")) {
        val j = parseLooseJson(t) ?: return null
        val arr = j.optJSONArray("items") ?: j.optJSONArray("decisions") ?: return null
        val items = (0 until arr.length()).mapNotNull { idx ->
            val it = arr.optJSONObject(idx) ?: return@mapNotNull null
            val decision = it.optString("title").ifBlank { it.optString("decision") }.trim()
            val reason = it.optString("body").ifBlank { it.optString("reason") }.ifBlank { it.optString("why") }.ifBlank { it.optString("text") }.trim()
            if (decision.isBlank() && reason.isBlank()) return@mapNotNull null
            EngineeringDecisionItem(
                decision = decision.ifBlank { reason },
                reason = if (decision.isBlank()) "" else reason,
                icon = resolveExplicitIcon(it.optString("icon")),
                src = it.optString("src").trim().takeIf { s -> s.isNotBlank() },
                fig = it.optString("fig").trim().takeIf { s -> s.isNotBlank() },
                visualMode = it.optString("visualMode").ifBlank { it.optString("visual") }.ifBlank { it.optString("media") }.trim().takeIf { s -> s.isNotBlank() },
                source = it.optString("source").trim().takeIf { s -> s.isNotBlank() },
                credit = it.optString("credit").trim().takeIf { s -> s.isNotBlank() },
            )
        }
        if (items.isEmpty()) return null
        return DecisionsBlock(
            heading = j.optString("heading").ifBlank { j.optString("title") }.trim(),
            items = items,
        )
    }

    var heading = ""
    val items = mutableListOf<EngineeringDecisionItem>()
    for (line in t.lines()) {
        val l = line.trim()
        if (l.isEmpty() || isTableSeparatorLine(l)) continue
        val parsedHeading = parseKeyPrefix(l, "عنوان:", "العنوان:", "title:", "heading:")
        if (parsedHeading != null) { heading = parsedHeading; continue }
        if (l.startsWith("#") && heading.isBlank()) {
            heading = l.trimStart('#', ' ')
            continue
        }
        if ('|' in l) {
            val parts = l.trim('|').split('|').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isEmpty()) continue
            val col0 = parts[0].lowercase()
            if (items.isEmpty() && (col0 == "القرار" || col0 == "decision") && parts.getOrNull(1)?.lowercase() in setOf("السبب", "reason", "why")) {
                continue
            }
            val expIcon = if (parts.size >= 3) resolveExplicitIcon(parts.last()) else null
            val bodyParts = if (expIcon != null) parts.subList(1, parts.size - 1) else parts.drop(1)
            val decision = parts[0].replace(Regex("^(\\d+|[\\u0660-\\u0669]+)[.)\\-]\\s*"), "")
            val reason = bodyParts.joinToString(" — ")
            if (decision.isNotBlank() || reason.isNotBlank()) {
                items += EngineeringDecisionItem(decision = decision.ifBlank { reason }, reason = if (decision.isBlank()) "" else reason, icon = expIcon)
            }
        }
    }
    if (items.isEmpty()) return null
    return DecisionsBlock(heading = heading, items = items)
}

@Composable
private fun NajeEngineeringDecisionsCard(
    heading: String,
    items: List<EngineeringDecisionItem>,
    live: Boolean,
) {
    if (items.isEmpty()) return
    val domain = remember(heading, items) {
        classifyBlockDomain("$heading ${items.joinToString(" ") { "${it.decision} ${it.reason}" }}")
    }
    val shape = RoundedCornerShape(22.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape)
                .padding(16.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = heading.ifBlank { L("نقاط وقرارات حاسمة", "Key Decisions") },
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (live) Icon(LuSparkles, null, Modifier.size(14.dp).breathe(), tint = Muted)
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items.forEachIndexed { idx, item ->
                    val iconKey = item.icon ?: resolveItemSemanticIcon(
                        domain = domain,
                        title = item.decision,
                        body = item.reason,
                        fallbackToNumber = false,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        NajeSmartIconOrThumb(
                            title = item.decision,
                            body = item.reason,
                            blockTitle = heading,
                            domain = domain,
                            explicitIcon = item.icon,
                            explicitFig = item.fig,
                            explicitVisual = item.visualMode,
                            initialSrc = item.src,
                            initialSource = item.source,
                            initialCredit = item.credit,
                            stepNumber = idx + 1,
                            iconKey = iconKey,
                            live = live,
                            thumbSizeDp = 48.dp,
                        )
                        Column(Modifier.weight(1f)) {
                            NajeInlineRich(
                                text = item.decision,
                                color = Ink,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 22.sp,
                            )
                            if (item.reason.isNotBlank()) {
                                NajeInlineRich(
                                    text = item.reason,
                                    color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                    fontSize = 14.5.sp,
                                    lineHeight = 24.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NajeWritingCanvasCard(
    label: String,
    title: String?,
    subtitle: String?,
    content: String,
) {
    var open by remember { mutableStateOf(false) }
    val clip = LocalClipboardManager.current
    val ctx = LocalContext.current
    val displayTitle = title?.takeIf { it.isNotBlank() } ?: label
    val shape = RoundedCornerShape(16.dp)
    fun copyDoc() {
        clip.setText(AnnotatedString(content))
        android.widget.Toast.makeText(ctx, L("تم النسخ", "Copied"), android.widget.Toast.LENGTH_SHORT).show()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(shape)
            .background(glassFill())
            .border(1.dp, glassLine(), shape)
            .clickable { open = true }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Article, null, tint = Muted, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 6.dp).weight(1f),
            )
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = L("نسخ", "Copy"),
                tint = Muted,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { copyDoc() }
                    .padding(6.dp),
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Outlined.OpenInFull,
                contentDescription = L("فتح", "Open"),
                tint = Muted,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = displayTitle,
            color = Ink,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            lineHeight = 24.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        content.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() && !it.startsWith("#") }?.let { preview ->
            Text(
                text = preview.take(160),
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
    if (open) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { open = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(Modifier.fillMaxSize().background(Paper).systemBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton({ open = false }) { Icon(Icons.Outlined.Close, L("إغلاق", "Close"), tint = Ink) }
                    Text(label, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    IconButton({ copyDoc() }) { Icon(Icons.Outlined.ContentCopy, L("نسخ", "Copy"), tint = Ink) }
                    IconButton({
                        runCatching {
                            ctx.startActivity(
                                android.content.Intent.createChooser(
                                    android.content.Intent(android.content.Intent.ACTION_SEND)
                                        .setType("text/plain")
                                        .putExtra(android.content.Intent.EXTRA_TEXT, content),
                                    null,
                                ),
                            )
                        }
                    }) { Icon(Icons.Outlined.Share, L("مشاركة", "Share"), tint = Ink) }
                }
                NajeDivider()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            text = title,
                            color = Ink,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 22.sp,
                            lineHeight = 30.sp,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = Muted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(bottom = 14.dp),
                        )
                    }
                    RichText(content)
                }
            }
        }
    }
}

@Composable
private fun NajeFormWidget(
    raw: String,
    live: Boolean,
    onSubmit: (String) -> Unit,
) {
    val j = remember(raw) { parseLooseJson(raw) }
    if (j == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز الأسئلة...", "Preparing questions..."))
        else Text(raw, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
        return
    }
    CompositionLocalProvider(LocalReply provides onSubmit) {
        when {
            j.optJSONArray("fields") != null -> AskForm(j)
            j.optJSONArray("questions") != null -> ChooseCard(j)
            live -> NajeWidgetStreamingSkeleton(L("جاري تجهيز الأسئلة...", "Preparing questions..."))
            else -> Unit
        }
    }
}

private data class NajeSourceLink(val title: String, val url: String)

@Composable
private fun NajeSourcesPill(sources: List<NajeSourceLink>) {
    var expanded by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(glassFill())
                .border(1.dp, glassLine(), RoundedCornerShape(999.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Public, null, Modifier.size(14.dp), tint = Muted)
            Spacer(Modifier.width(6.dp))
            Text(
                text = L("المصادر (${sources.size})", "Sources (${sources.size})"),
                color = Ink,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = Muted,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sources.forEach { src ->
                    val host = remember(src.url) {
                        runCatching { java.net.URI(src.url).host?.removePrefix("www.") }.getOrNull().orEmpty()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glassWellFill())
                            .border(1.dp, glassWellBorder(), RoundedCornerShape(12.dp))
                            .clickable {
                                runCatching {
                                    ctx.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(src.url),
                                        ),
                                    )
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Link, null, Modifier.size(14.dp), tint = Muted)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = src.title,
                            color = Ink,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (host.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(host, color = Muted, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * NAJE-TIMELINE — Chronological / Process Milestones
 * ============================================================================ */

private data class NajeTimelineEventItem(
    val date: String? = null,
    val title: String,
    val text: String? = null,
    val tag: String? = null,
    val icon: String? = null,
    val src: String? = null,
    val fig: String? = null,
    val visualMode: String? = null,
    val source: String? = null,
    val credit: String? = null,
)

@Composable
private fun NajeTimelineEventRow(
    ev: NajeTimelineEventItem,
    idx: Int,
    isLast: Boolean,
    blockTitle: String?,
    domain: String,
    live: Boolean,
    onZoom: (String) -> Unit,
) {
    val icon = resolveItemSemanticIcon(
        explicitIcon = ev.icon,
        domain = domain,
        title = ev.title,
        body = ev.text,
        fallbackToNumber = false,
    )
    val vis = useSmartItemVisual(
        title = ev.title,
        body = ev.text,
        tag = ev.tag,
        blockTitle = blockTitle,
        domain = domain,
        explicitIcon = ev.icon,
        explicitFig = ev.fig,
        explicitVisual = ev.visualMode,
        initialSrc = ev.src,
        initialSource = ev.source,
        initialCredit = ev.credit,
        live = live,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val badgeShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(badgeShape)
                    .background(glassWellFill())
                    .border(1.dp, glassWellBorder(), badgeShape),
                contentAlignment = Alignment.Center,
            ) {
                if (vis.photo != null) {
                    Text(
                        text = String.format(java.util.Locale.US, "%02d", idx + 1),
                        color = Ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    )
                } else {
                    NajeSemanticIcon(
                        icon = icon,
                        stepNumber = idx + 1,
                        modifier = Modifier.size(14.dp),
                        tint = Ink,
                    )
                }
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .width(1.dp)
                        .weight(1f)
                        .background(glassDividerColor()),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 4.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!ev.date.isNullOrBlank() || !ev.tag.isNullOrBlank()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    ev.date?.takeIf { it.isNotBlank() }?.let { d ->
                        Text(
                            text = d,
                            color = Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            style = LocalTextStyle.current.copy(
                                fontFeatureSettings = "tnum",
                                textDirection = TextDirection.Content,
                            ),
                        )
                    }
                    if (!ev.date.isNullOrBlank() && !ev.tag.isNullOrBlank()) {
                        Text("·", color = Muted, fontSize = 11.sp)
                    }
                    ev.tag?.takeIf { it.isNotBlank() }?.let { tg ->
                        Text(
                            text = tg,
                            color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            NajeInlineRich(
                text = ev.title,
                color = Ink,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Bold,
            )
            ev.text?.takeIf { it.isNotBlank() }?.let { txt ->
                NajeInlineRich(
                    text = txt,
                    color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                    fontSize = 13.5.sp,
                    lineHeight = 21.sp,
                )
            }
            vis.photo?.let { photo ->
                val imgShape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth()
                        .clip(imgShape)
                        .background(if (IsDark) Color(0x40000000) else Color(0x8CFFFFFF))
                        .border(1.dp, glassWellBorder(), imgShape)
                        .clickable { onZoom(photo.url) },
                ) {
                    AsyncImage(
                        model = photo.url,
                        contentDescription = photo.alt.ifBlank { ev.title },
                        contentScale = ContentScale.Fit,
                        onError = { vis.markFailed() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 176.dp),
                    )
                    val meta = photo.source.ifBlank { photo.credit }
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = Muted,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NajeTimelineWidget(raw: String, live: Boolean) {
    val parsed = remember(raw) {
        val j = parseLooseJson(raw) ?: return@remember null
        val arr = j.optJSONArray("events") ?: j.optJSONArray("items") ?: return@remember null
        val events = (0 until arr.length()).mapNotNull { idx ->
            val it = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = it.optString("title").ifBlank { it.optString("name") }.trim()
            val text = it.optString("text").ifBlank { it.optString("description") }.ifBlank { it.optString("body") }.trim().takeIf { s -> s.isNotBlank() }
            if (title.isBlank() && text.isNullOrBlank()) return@mapNotNull null
            NajeTimelineEventItem(
                date = it.optString("date").ifBlank { it.optString("time") }.ifBlank { it.optString("year") }.trim().takeIf { s -> s.isNotBlank() },
                title = title.ifBlank { text.orEmpty() },
                text = if (title.isBlank()) null else text,
                tag = it.optString("tag").trim().takeIf { s -> s.isNotBlank() },
                icon = it.optString("icon").trim().takeIf { s -> s.isNotBlank() },
                src = it.optString("src").trim().takeIf { s -> s.isNotBlank() },
                fig = it.optString("fig").trim().takeIf { s -> s.isNotBlank() },
                visualMode = it.optString("visualMode").ifBlank { it.optString("visual") }.trim().takeIf { s -> s.isNotBlank() },
                source = it.optString("source").trim().takeIf { s -> s.isNotBlank() },
                credit = it.optString("credit").trim().takeIf { s -> s.isNotBlank() },
            )
        }
        if (events.isEmpty()) return@remember null
        j.optString("title").ifBlank { j.optString("heading") }.trim().takeIf { it.isNotBlank() } to events
    }
    if (parsed == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري بناء الخط الزمني...", "Building timeline..."))
        return
    }
    val (title, events) = parsed
    val domain = remember(title, events) {
        classifyBlockDomain("${title.orEmpty()} ${events.joinToString(" ") { "${it.title} ${it.text.orEmpty()}" }}")
    }
    var zoomSrc by remember { mutableStateOf<String?>(null) }
    val shape = RoundedCornerShape(18.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Column(Modifier.fillMaxWidth()) {
                    NajeInlineRich(
                        text = title,
                        color = Ink,
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                }
            }
            Column(Modifier.fillMaxWidth()) {
                events.forEachIndexed { idx, ev ->
                    NajeTimelineEventRow(
                        ev = ev,
                        idx = idx,
                        isLast = idx == events.lastIndex,
                        blockTitle = title,
                        domain = domain,
                        live = live,
                        onZoom = { zoomSrc = it },
                    )
                }
            }
        }
    }
    zoomSrc?.let { src -> DeckViewer(listOf(src), 0) { zoomSrc = null } }
}

/* ============================================================================
 * NAJE-METRICS — Structured Key Figures / KPI Summary Strip
 * ============================================================================ */

private data class NajeMetricItem(
    val label: String,
    val value: String,
    val delta: String?,
    val note: String?,
    val tone: String?,
)

@Composable
private fun NajeMetricsWidget(raw: String, live: Boolean) {
    val parsed = remember(raw) {
        val j = parseLooseJson(raw) ?: return@remember null
        val arr = j.optJSONArray("items") ?: j.optJSONArray("metrics") ?: return@remember null
        val items = (0 until arr.length()).mapNotNull { idx ->
            val it = arr.optJSONObject(idx) ?: return@mapNotNull null
            val label = it.optString("label").ifBlank { it.optString("title") }.trim()
            val value = it.optString("value").trim()
            if (label.isBlank() && value.isBlank()) return@mapNotNull null
            NajeMetricItem(
                label = label,
                value = value,
                delta = it.optString("delta").trim().takeIf { s -> s.isNotBlank() },
                note = it.optString("note").trim().takeIf { s -> s.isNotBlank() },
                tone = it.optString("tone").trim().lowercase().takeIf { s -> s.isNotBlank() },
            )
        }
        if (items.isEmpty()) return@remember null
        j.optString("title").ifBlank { j.optString("heading") }.trim().takeIf { it.isNotBlank() } to items
    }
    if (parsed == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز المؤشرات...", "Preparing metrics..."))
        return
    }
    val (title, items) = parsed
    val cols = if (LocalConfiguration.current.screenWidthDp >= 560) 3 else 2
    val shape = RoundedCornerShape(18.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!title.isNullOrBlank()) {
                NajeInlineRich(
                    text = title,
                    color = Ink,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
            }
            val rows = items.chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { item ->
                            val toneColor = when (item.tone) {
                                "ok" -> if (IsDark) Color(0xFF34D399) else Color(0xFF047857)
                                "warn" -> if (IsDark) Color(0xFFFBBF24) else Color(0xFFB45309)
                                "danger" -> if (IsDark) Color(0xFFFB7185) else Color(0xFFBE123C)
                                else -> if (IsDark) Color(0xFFD4D4D8) else Color(0xFF52525B)
                            }
                            val cellShape = RoundedCornerShape(12.dp)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(cellShape)
                                    .background(glassWellFill())
                                    .border(1.dp, glassWellBorder(), cellShape)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (item.label.isNotBlank()) {
                                    Text(
                                        text = item.label,
                                        color = Muted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 16.sp,
                                        style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                                    )
                                }
                                NajeInlineRich(
                                    text = item.value,
                                    color = Ink,
                                    fontSize = 20.sp,
                                    lineHeight = 25.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum",
                                )
                                val sub = item.delta ?: item.note
                                if (!sub.isNullOrBlank()) {
                                    Text(
                                        text = sub,
                                        color = toneColor,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = LocalTextStyle.current.copy(
                                            fontFeatureSettings = "tnum",
                                            textDirection = TextDirection.Content,
                                        ),
                                    )
                                }
                            }
                        }
                        repeat(cols - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * NAJE-GALLERY — Multi-Image Visual Strip & Explanatory Lightbox
 * ============================================================================ */

private data class NajeGalleryItem(
    val src: String,
    val label: String?,
    val title: String?,
    val caption: String?,
    val alt: String?,
    val credit: String?,
    val source: String?,
    val sourceUrl: String?,
)

@Composable
private fun NajeGalleryWidget(raw: String, live: Boolean) {
    val parsed = remember(raw) {
        val j = parseLooseJson(raw) ?: return@remember null
        val arr = j.optJSONArray("items") ?: return@remember null
        val items = (0 until arr.length()).mapNotNull { idx ->
            val it = arr.optJSONObject(idx) ?: return@mapNotNull null
            val src = it.optString("src").trim()
            if (src.isBlank()) return@mapNotNull null
            NajeGalleryItem(
                src = src,
                label = it.optString("label").trim().takeIf { s -> s.isNotBlank() },
                title = it.optString("title").trim().takeIf { s -> s.isNotBlank() },
                caption = it.optString("caption").trim().takeIf { s -> s.isNotBlank() },
                alt = it.optString("alt").trim().takeIf { s -> s.isNotBlank() },
                credit = it.optString("credit").trim().takeIf { s -> s.isNotBlank() },
                source = it.optString("source").trim().takeIf { s -> s.isNotBlank() },
                sourceUrl = it.optString("sourceUrl").trim().takeIf { s -> s.startsWith("http://", true) || s.startsWith("https://", true) },
            )
        }
        Triple(
            j.optString("title").trim().takeIf { it.isNotBlank() },
            j.optString("subtitle").trim().takeIf { it.isNotBlank() },
            items,
        )
    }
    if (parsed == null || parsed.third.isEmpty()) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري جلب المعرض التوضيحي...", "Loading gallery..."))
        return
    }
    val (title, subtitle, allItems) = parsed
    val failedSet = remember(raw) { mutableStateMapOf<String, Boolean>() }
    val validItems = allItems.filter { safeReplyPhoto(it.src) && failedSet[it.src] != true }
    if (validItems.isEmpty()) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري البحث عن الصور التوضيحية من الإنترنت...", "Searching for illustrative photos..."))
        return
    }
    var activeIdx by remember { mutableStateOf<Int?>(null) }
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val cols = when {
        validItems.size == 1 -> 1
        LocalConfiguration.current.screenWidthDp >= 640 && validItems.size >= 3 -> 3
        else -> 2
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!title.isNullOrBlank() || !subtitle.isNullOrBlank()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!title.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Collections, null, Modifier.size(16.dp), tint = Muted)
                            NajeInlineRich(
                                text = title,
                                color = Ink,
                                fontSize = 16.5.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f).semantics { heading() },
                            )
                            Text(
                                text = L("${validItems.size} صور", "${validItems.size} photos"),
                                color = Muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        NajeInlineRich(
                            text = subtitle,
                            color = Muted,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                }
            }

            val rows = validItems.withIndex().chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { indexed ->
                            val idx = indexed.index
                            val it = indexed.value
                            val titleText = it.label ?: it.title ?: it.alt ?: ""
                            val metaSource = it.source ?: it.credit ?: ""
                            val itemShape = RoundedCornerShape(12.dp)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(itemShape)
                                    .background(glassWellFill())
                                    .border(1.dp, glassWellBorder(), itemShape),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(168.dp)
                                        .background(if (IsDark) Color(0x40000000) else Color(0x8CFFFFFF))
                                        .clickable { activeIdx = idx },
                                ) {
                                    val itemSrc = it.src
                                    AsyncImage(
                                        model = itemSrc,
                                        contentDescription = titleText.ifBlank { it.caption ?: L("صورة توضيحية", "Illustrative image") },
                                        contentScale = ContentScale.Fit,
                                        onError = { _ -> failedSet[itemSrc] = true },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xB309090B))
                                            .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(Icons.Outlined.ZoomIn, null, Modifier.size(11.dp), tint = Color.White)
                                        Text(L("تكبير", "Zoom"), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                if (titleText.isNotBlank() || !it.caption.isNullOrBlank() || metaSource.isNotBlank() || it.sourceUrl != null) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (titleText.isNotBlank()) {
                                            NajeInlineRich(
                                                text = titleText,
                                                color = Ink,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        if (!it.caption.isNullOrBlank()) {
                                            NajeInlineRich(
                                                text = it.caption,
                                                color = Muted,
                                                fontSize = 12.sp,
                                                lineHeight = 17.sp,
                                            )
                                        }
                                        if (metaSource.isNotBlank() || it.sourceUrl != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = metaSource,
                                                    color = Muted,
                                                    fontSize = 10.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                it.sourceUrl?.let { sUrl ->
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .clickable {
                                                                runCatching {
                                                                    ctx.startActivity(
                                                                        android.content.Intent(
                                                                            android.content.Intent.ACTION_VIEW,
                                                                            android.net.Uri.parse(sUrl),
                                                                        ),
                                                                    )
                                                                }
                                                            }
                                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    ) {
                                                        Text(L("المصدر", "Source"), color = Ink, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                                        Icon(Icons.Outlined.OpenInNew, null, Modifier.size(10.dp), tint = Ink)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        repeat(cols - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    val currentIdx = activeIdx
    if (currentIdx != null && validItems.isNotEmpty()) {
        val safeIdx = currentIdx.coerceIn(0, validItems.lastIndex)
        val cur = validItems[safeIdx]
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { activeIdx = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.82f))
                    .clickable { activeIdx = null }
                    .systemBarsPadding()
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val mShape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .clip(mShape)
                            .background(glassFill())
                            .border(1.dp, glassLine(), mShape)
                            .clickable(enabled = false) {},
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(glassBar())
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = cur.label ?: cur.title ?: title ?: L("صورة توضيحية", "Image"),
                                    color = Ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = cur.source ?: cur.credit
                                Text(
                                    text = "${safeIdx + 1} / ${validItems.size}" + (if (!meta.isNullOrBlank()) " · $meta" else ""),
                                    color = Muted,
                                    fontSize = 11.sp,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Ink)
                                    .clickable { activeIdx = null }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Outlined.Close, null, Modifier.size(14.dp), tint = Paper)
                                Text(L("إغلاق", "Close"), color = Paper, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp, max = 460.dp)
                                .background(Color(0xF209090B)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = cur.src,
                                contentDescription = cur.label ?: cur.caption ?: "",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                            )
                            if (validItems.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(start = 10.dp)
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xA6000000))
                                        .clickable { activeIdx = (safeIdx - 1 + validItems.size) % validItems.size },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.ChevronRight, L("السابق", "Previous"), tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 10.dp)
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xA6000000))
                                        .clickable { activeIdx = (safeIdx + 1) % validItems.size },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.ChevronLeft, L("التالي", "Next"), tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                        if (!cur.caption.isNullOrBlank() || cur.sourceUrl != null) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(glassBar())
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = cur.caption.orEmpty(),
                                    color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                cur.sourceUrl?.let { sUrl ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                runCatching {
                                                    ctx.startActivity(
                                                        android.content.Intent(
                                                            android.content.Intent.ACTION_VIEW,
                                                            android.net.Uri.parse(sUrl),
                                                        ),
                                                    )
                                                }
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(L("عرض المصدر الأصلي", "View source"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Icon(Icons.Outlined.OpenInNew, null, Modifier.size(13.dp), tint = Ink)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * NAJE-DETAILS — Progressive Deep-Dive Explanation Accordion
 * ============================================================================ */

private data class NajeDetailSection(
    val title: String,
    val tag: String?,
    val body: String,
)

@Composable
private fun NajeDetailsWidget(raw: String, live: Boolean) {
    val parsed = remember(raw) {
        val j = parseLooseJson(raw) ?: return@remember null
        val arr = j.optJSONArray("sections") ?: j.optJSONArray("items") ?: return@remember null
        val sections = (0 until arr.length()).mapNotNull { idx ->
            val it = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = it.optString("title").trim()
            val body = it.optString("body").ifBlank { it.optString("text") }.trim()
            if (title.isBlank() && body.isBlank()) return@mapNotNull null
            NajeDetailSection(
                title = title.ifBlank { body.take(60) },
                tag = it.optString("tag").trim().takeIf { s -> s.isNotBlank() },
                body = body,
            )
        }
        if (sections.isEmpty()) return@remember null
        Triple(
            j.optString("title").trim().takeIf { it.isNotBlank() },
            j.optString("summary").trim().takeIf { it.isNotBlank() },
            sections,
        )
    }
    if (parsed == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز الشرح التفصيلي...", "Preparing detailed guide..."))
        return
    }
    val (title, summary, sections) = parsed
    val openSet = remember(raw) { mutableStateMapOf(0 to true) }
    val allOpen = sections.indices.all { openSet[it] == true }
    val shape = RoundedCornerShape(18.dp)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glassBar())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.MenuBook, null, Modifier.size(16.dp), tint = Muted)
                        NajeInlineRich(
                            text = title ?: L("تفاصيل وشرح أعمق", "Details & deeper guide"),
                            color = Ink,
                            fontSize = 15.5.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    if (!summary.isNullOrBlank()) {
                        NajeInlineRich(
                            text = summary,
                            color = Muted,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                if (sections.size > 1) {
                    Text(
                        text = if (allOpen) L("طيّ الكل", "Collapse all") else L("فتح الكل", "Expand all"),
                        color = Ink,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(glassInputFill())
                            .border(1.dp, glassWellBorder(), RoundedCornerShape(8.dp))
                            .clickable {
                                if (allOpen) {
                                    openSet.clear()
                                } else {
                                    sections.indices.forEach { openSet[it] = true }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
            sections.forEachIndexed { idx, sec ->
                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                val isOpen = openSet[idx] == true
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clickable { openSet[idx] = !isOpen }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            NajeInlineRich(
                                text = sec.title,
                                color = Ink,
                                fontSize = 14.5.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            sec.tag?.let { tg ->
                                Text(
                                    text = "· $tg",
                                    color = Muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Muted,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = if (isOpen) 180f else 0f },
                        )
                    }
                    AnimatedVisibility(visible = isOpen && sec.body.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (IsDark) Color(0x05FFFFFF) else Color(0x05000000))
                                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            sec.body.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                                NajeInlineRich(
                                    text = line,
                                    color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                    fontSize = 13.5.sp,
                                    lineHeight = 22.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * NAJE-DIAGRAM / SVG — Sanitized Vector Diagram Card + Lightbox
 * ============================================================================ */

internal fun sanitizeSvgMarkup(rawSvg: String): String? {
    val s = rawSvg.trim()
    val startMatch = Regex("<svg[\\s>]", RegexOption.IGNORE_CASE).find(s) ?: return null
    val endIdx = s.lastIndexOf("</svg>", ignoreCase = true)
    if (endIdx <= startMatch.range.first) return null
    var svg = s.substring(startMatch.range.first, endIdx + 6)
    svg = svg
        .replace(Regex("<script\\b[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<foreignObject\\b[\\s\\S]*?</foreignObject>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<iframe\\b[\\s\\S]*?</iframe>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\son[a-z]+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)", RegexOption.IGNORE_CASE), "")
        .replace(Regex("javascript\\s*:", RegexOption.IGNORE_CASE), "")
    Regex("<svg\\b([^>]*)>", RegexOption.IGNORE_CASE).find(svg)?.let { m ->
        var cleanedAttrs = m.groupValues[1]
            .replace(Regex("\\bstyle\\s*=\\s*(?:\"[^\"]*\"|'[^']*')", RegexOption.IGNORE_CASE), "")
            .trim()
        if (!Regex("\\bviewBox\\s*=", RegexOption.IGNORE_CASE).containsMatchIn(cleanedAttrs)) {
            val w = Regex("\\bwidth\\s*=\\s*[\"']?(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE).find(cleanedAttrs)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0 } ?: 800.0
            val h = Regex("\\bheight\\s*=\\s*[\"']?(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE).find(cleanedAttrs)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0 } ?: 450.0
            cleanedAttrs = "$cleanedAttrs viewBox=\"0 0 ${w.roundToInt()} ${h.roundToInt()}\"".trim()
        }
        val replacement = "<svg $cleanedAttrs style=\"width:100%;height:auto;max-height:460px;display:block;\">"
        svg = svg.replaceRange(m.range, replacement)
    }
    return svg
}

private data class ParsedNajeDiagram(
    val title: String?,
    val caption: String?,
    val svg: String,
)

@Composable
private fun SvgWebView(svg: String, allowZoom: Boolean, modifier: Modifier) {
    val html = remember(svg) {
        "<!doctype html><html><head><meta charset=\"utf-8\">" +
            "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:;\">" +
            "<style>html,body{margin:0;padding:0;background:transparent;width:100%;height:100%;display:flex;align-items:center;justify-content:center;overflow:hidden;}svg{max-width:100%;max-height:100%;height:auto;}</style>" +
            "</head><body dir=\"ltr\">$svg</body></html>"
    }
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { c ->
            android.webkit.WebView(c).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.builtInZoomControls = allowZoom
                settings.displayZoomControls = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                tag = html
                loadDataWithBaseURL("https://diagram.invalid/", html, "text/html", "utf-8", null)
            }
        },
        modifier = modifier,
        update = { wv ->
            if (wv.tag != html) {
                wv.tag = html
                wv.loadDataWithBaseURL("https://diagram.invalid/", html, "text/html", "utf-8", null)
            }
        },
        onRelease = { it.destroy() },
    )
}

@Composable
private fun NajeDiagramBlock(raw: String, live: Boolean) {
    val parsed = remember(raw) {
        val t = raw.trim()
        if (t.startsWith("{")) {
            val j = parseLooseJson(t)
            val svgRaw = j?.optString("svg").orEmpty()
            val clean = if (svgRaw.isNotBlank()) sanitizeSvgMarkup(svgRaw) else null
            if (clean != null) {
                return@remember ParsedNajeDiagram(
                    title = j?.optString("title")?.trim()?.takeIf { it.isNotBlank() },
                    caption = j?.optString("caption")?.trim()?.takeIf { it.isNotBlank() },
                    svg = clean,
                )
            }
        }
        sanitizeSvgMarkup(t)?.let { clean -> ParsedNajeDiagram(title = null, caption = null, svg = clean) }
    }
    if (parsed == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري رسم المخطط التوضيحي...", "Drawing diagram..."))
        return
    }
    var expanded by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val main = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val aspectHeightDp = remember(parsed.svg) {
        val m = Regex("viewBox\\s*=\\s*[\"']\\s*[\\d.\\-]+\\s+[\\d.\\-]+\\s+([\\d.]+)\\s+([\\d.]+)", RegexOption.IGNORE_CASE).find(parsed.svg)
        val w = m?.groupValues?.getOrNull(1)?.toFloatOrNull()?.takeIf { it > 0f } ?: 800f
        val h = m?.groupValues?.getOrNull(2)?.toFloatOrNull()?.takeIf { it > 0f } ?: 450f
        ((320f * (h / w)).roundToInt()).coerceIn(180, 380)
    }
    val baseName = remember(parsed.title) {
        (parsed.title ?: "naje-diagram").replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").take(64).ifBlank { "naje-diagram" }
    }
    val shape = RoundedCornerShape(18.dp)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glassBar())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = parsed.title ?: L("مخطط توضيحي", "Diagram"),
                    color = Ink,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            downloadStagePayload(
                                c = ctx,
                                payload = parsed.svg,
                                safeName = "$baseName.svg",
                                rawMime = "image/svg+xml",
                                main = main,
                            ) { msg, _ ->
                                android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Outlined.Download, null, Modifier.size(13.dp), tint = Muted)
                    Text("SVG", color = Muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = true }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Outlined.OpenInFull, null, Modifier.size(13.dp), tint = Ink)
                    Text(L("تكبير", "Expand"), color = Ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (IsDark) Color(0x40000000) else Color(0x8CFFFFFF))
                    .clickable { expanded = true }
                    .padding(12.dp),
            ) {
                SvgWebView(
                    svg = parsed.svg,
                    allowZoom = false,
                    modifier = Modifier.fillMaxWidth().height(aspectHeightDp.dp),
                )
            }
            if (!parsed.caption.isNullOrBlank()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                Text(
                    text = parsed.caption,
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(glassBar())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }

    if (expanded) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { expanded = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .systemBarsPadding()
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val mShape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(mShape)
                            .background(glassFill())
                            .border(1.dp, glassLine(), mShape),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(glassBar())
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = parsed.title ?: L("مخطط توضيحي", "Diagram"),
                                color = Ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Ink)
                                    .clickable { expanded = false }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Outlined.Close, null, Modifier.size(14.dp), tint = Paper)
                                Text(L("إغلاق", "Close"), color = Paper, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(if (IsDark) Color(0x9909090B) else Color(0xCCFFFFFF))
                                .padding(12.dp),
                        ) {
                            SvgWebView(
                                svg = parsed.svg,
                                allowZoom = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * NAJE-POLL — Interactive Single-Choice Poll Card
 * ============================================================================ */

@Composable
private fun NajeInteractivePollBlock(
    raw: String,
    live: Boolean,
    onSelectOption: (String) -> Unit,
) {
    val parsed = remember(raw) {
        val j = parseLooseJson(raw) ?: return@remember null
        val question = j.optString("question").ifBlank { j.optString("title") }.trim()
        val arr = j.optJSONArray("options") ?: return@remember null
        val options = (0 until arr.length()).mapNotNull { idx ->
            val v = arr.opt(idx)
            when (v) {
                is String -> v.trim().takeIf { it.isNotBlank() }
                is JSONObject -> v.optString("label").ifBlank { v.optString("text") }.trim().takeIf { it.isNotBlank() }
                else -> null
            }
        }
        if (options.isEmpty()) return@remember null
        Triple(question.ifBlank { L("اختر للمتابعة", "Choose an option") }, options, j.optString("badge").trim().takeIf { it.isNotBlank() })
    }
    if (parsed == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز الاستبيان...", "Preparing poll..."))
        return
    }
    val (question, options, badge) = parsed
    var selectedOption by rememberSaveable(raw) { mutableStateOf<String?>(null) }
    val shape = RoundedCornerShape(18.dp)
    val dir = if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl

    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth()
                .widthIn(max = 576.dp)
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape)
                .padding(16.dp),
        ) {
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Text(
                text = question,
                color = Ink,
                fontSize = 15.5.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { opt ->
                    val isChosen = selectedOption == opt
                    val disabled = selectedOption != null
                    val optShape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(optShape)
                            .background(if (isChosen) Ink else glassWellFill())
                            .border(1.dp, if (isChosen) Ink else glassWellBorder(), optShape)
                            .alpha(if (disabled && !isChosen) 0.55f else 1f)
                            .clickable(enabled = !disabled) {
                                selectedOption = opt
                                onSelectOption(opt)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = opt,
                            color = if (isChosen) Paper else Ink,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                            modifier = Modifier.weight(1f),
                        )
                        if (isChosen) {
                            Icon(Icons.Outlined.CheckCircle, null, Modifier.size(16.dp), tint = Paper)
                        } else {
                            Icon(
                                imageVector = if (Lang.en) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
                                contentDescription = null,
                                tint = Muted.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            selectedOption?.let { chosen ->
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val okColor = if (IsDark) Color(0xFF34D399) else Color(0xFF047857)
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(14.dp), tint = okColor)
                    Text(
                        text = L("تم إرسال اختيارك: «$chosen»", "Your choice was sent: «$chosen»"),
                        color = okColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/* ============================================================================
 * NAJE-ASSESSMENT — Interactive Personality / Exploratory Assessment Card
 * ============================================================================ */

private data class AssessmentQuestionItem(
    val number: String,
    val title: String,
    val scenario: String,
    val placeholder: String = "",
    val starterTags: List<String> = emptyList(),
)

private val DEFAULT_PERSONALITY_QUESTIONS: List<AssessmentQuestionItem> = listOf(
    AssessmentQuestionItem("01", "الدور الغريزي", "تخيل أنك في وضع طارئ أو أزمة مفاجئة مع مجموعة من الناس. أي دور ستلعبه غريزيًا وتلقائيًا دون تفكير؟ (جندي، قائد، طبيب، معالج، مهندس، مخطط، مفاوض، مستشار... أو دور لم يخطر ببال أحد؟)", "الدور الذي سألعبه تلقائيًا هو... لأنني...", listOf("قائد يمسك زمام الأمور", "مخطط يحلل بهدوء", "معالج يحتوي الهلع", "جندي ينفذ فورًا", "مفاوض يمتص التوتر")),
    AssessmentQuestionItem("02", "الغرفة المغلقة", "دخلت غرفة لا يوجد فيها أحد، وعلى طاولتها مرآة ورسالة وصندوق مغلق. قيل لك إن شيئًا واحدًا منها سيكشف حقيقة عن نفسك لم تكن تعرفها. ماذا ستختار؟ وماذا تتوقع أن تجد؟", "سأختار... لأنني أتوقع أن أكتشف...", listOf("المرآة لرؤية صورتي الحقيقية", "الرسالة لمعرفة كلام غائب", "الصندوق المغلق لفك لغز خفي")),
    AssessmentQuestionItem("03", "الشخص الذي ظلمك", "شخص أساء إليك في الماضي، ثم عاد إليك في وقت أصبح فيه بحاجة حقيقية لمساعدتك. لا يوجد أحد يراقب موقفك. ماذا ستفعل؟ وما الذي سيحكم قرارك؟", "سأساعده، سأرفض، سأواجهه أولًا... ما السبب الحقيقي؟", listOf("أساعده احترامًا لمبادئي", "أرفض ليتحمل نتيجة أفعاله", "أواجهه بما فعل ثم أقرر", "أشترط اعتذارًا صريحًا")),
    AssessmentQuestionItem("04", "أمام الجميع", "تحدثت أمام مجموعة من الناس، وفهم الجميع كلامك بطريقة خاطئة، وأصبحوا يحكمون عليك بناءً على ذلك. لديك فرصة واحدة لتوضيح موقفك. كيف ستتصرف؟", "سأشرح موقفي، سأصمت، سأغادر، سأواجههم...", listOf("أشرح بحزم وهدوء لمرة واحدة", "أصمت لأن التبرير ضعف", "أواجه سوء الظن مباشرة", "أنسحب وأترك الأيام توضح")),
    AssessmentQuestionItem("05", "الثمن الخفي للنجاح", "عُرضت عليك فرصة تحقق بها أكبر أحلامك، لكنها تتطلب منك التنازل عن مبدأ أخلاقي تؤمن به. لن يعرف أحد أنك تنازلت عنه. ماذا ستقرر؟ وأين تضع حدودك؟", "الشيء الذي لا يمكن أن أتنازل عنه هو...", listOf("كرامتي ونزاهتي خط أحمر", "المبادئ تُكيّف بحسب الثمن والغاية", "أرفض تمامًا بلا تردد", "أحاول الالتفاف دون تنازل")),
    AssessmentQuestionItem("06", "حين ينهار الفريق", "أنت ضمن فريق يعمل على مشروع مهم، وفجأة فشل المشروع، وبدأ الجميع يلوم بعضهم بعضًا. لا أحد يعرف ماذا يفعل. ما أول شيء ستفعله؟ وأي دور ستأخذه تلقائيًا؟", "سأجمع الفريق، سأبحث عن السبب، سأتحمل المسؤولية، سأعيد توزيع الأدوار...", listOf("إيقاف اللوم والتركيز على الحل", "تحمل المسؤولية لحماية الجميع", "تشخيص الخطأ الفني ببرود", "إعادة هيكلة المهام فورًا")),
    AssessmentQuestionItem("07", "لقاء نفسك القديمة", "تخيّل أنك قابلت نفسك قبل خمس سنوات. لديك خمس دقائق فقط لتقول له شيئًا واحدًا. ماذا ستقول؟ وما الشيء الذي ستمنعه من فعله؟", "سأقول له... وأتمنى لو أنه يعرف...", listOf("لا تخف وكن أجرأ", "توقف عن إرضاء الجميع", "اختر من تثق به بعناية", "استمر فكل تعب سيؤتي ثماره")),
    AssessmentQuestionItem("08", "الحقيقة المؤلمة", "هناك شخص يعرفك جيدًا، اقترب منك وقال: أستطيع أن أخبرك بحقيقة واحدة عن نفسك تتجنب مواجهتها. ما الحقيقة التي تتوقع أن يقولها؟", "ربما سيخبرني أنني...", listOf("أقسو على نفسي أكثر من اللازم", "أخاف من الضعف أو إظهار حاجتي", "أتردد في اتخاذ قرارات حاسمة", "أهرب من المواجهة")),
    AssessmentQuestionItem("09", "الخيانة الصامتة", "اكتشفت أن شخصًا تثق به كان يخفي عنك جانبًا كبيرًا من حياته، لكنه لم يؤذك مباشرة. هل تتغير نظرتك إليه؟ وهل ستمنحه فرصة لتفسير نفسه؟", "أول شيء سأشعر به... وبعدها سأفعل...", listOf("تسقط الثقة تمامًا", "أسمع أسبابه بهدوء", "أتقبل حق خصوصيته بشرط الصدق", "أضع مسافة أمان جديدة")),
    AssessmentQuestionItem("10", "السلطة المطلقة", "أصبحت مسؤولًا عن مدينة كاملة لمدة سنة. لا يوجد أحد يملي عليك قراراتك، لكن كل قرار سيؤثر في حياة الناس. ما أول ثلاثة أشياء ستغيرها؟ وما الشيء الذي سترفض فعله مهما تعرضت للضغط؟", "أول قرار... والثاني... والثالث...", listOf("العدالة ومحاربة المحسوبية", "إعادة بناء التعليم والصحة", "رفض الظلم الفردي بحجة الصالح العام")),
    AssessmentQuestionItem("11", "الشيء الذي تحسده", "رأيت شخصًا يمتلك صفة لا تملكها، وشعرت بشيء من الغيرة تجاهه. ما الصفة التي قد تثير هذا الشعور لديك؟ ولماذا تعني لك الكثير؟", "أغبط من يمتلك... لأنني أشعر أن...", listOf("الهدوء النفسي وتجاهل آراء الناس", "الجرأة المطلقة في التعبير", "القدرة على التسامح والنسيان بسرعة", "الانضباط الحديدي")),
    AssessmentQuestionItem("12", "اختفاء الضجيج", "استيقظت يومًا واكتشفت أنك أصبحت وحيدًا في عالم هادئ، لا أحد ينتظر منك شيئًا، ولا توجد توقعات أو مسؤوليات اجتماعية. كيف ستعيش يومك؟ وما أول شيء ستفتقده؟", "سأبدأ يومي بـ... وأكثر ما سأفتقده...", listOf("سأتنفس بحرية لأول مرة", "سأفتقد دفء العلاقات والحوار", "سأمارس شغفي دون إثبات شيء لأحد", "سأشعر بالوحشة والفراغ")),
    AssessmentQuestionItem("13", "القرار الذي لا رجعة فيه", "أمامك طريقان: الأول آمن ومستقر لكنه لا يشبه طموحاتك، والثاني مجهول وقد يغير حياتك بالكامل، لكنه يحمل احتمال الفشل. كيف ستختار؟ وما الذي قد يجعلك تتراجع؟", "سأختار... لأن... والشيء الذي قد يخيفني هو...", listOf("أختار المجهول لأن الندم أسوأ من الفشل", "أختار الأمان أولاً ثم أوسع طموحي", "أحسب المخاطرة ثم أقفز", "المسؤولية تجاه أهلي قد تعيقني")),
    AssessmentQuestionItem("14", "ما وراء القناع", "تخيّل أن شخصًا استطاع رؤية أفكارك دون أن يسمع كلماتك، وعرف كل ما تخفيه من طموحات ومخاوف وتناقضات. ما أكثر شيء ستخشى أن يراه؟ وما أكثر شيء تتمنى أن يفهمه؟", "أخشى أن يرى... وأتمنى أن يفهم...", listOf("أخشى أن يرى قلقي المستمر", "أتمنى أن يفهم نقاء نواياي رغم قلة كلماتي", "أخشى أن يرى خوفي من الخذلان", "أتمنى أن يدرك عمق معاناتي بصمت")),
    AssessmentQuestionItem("15", "بعد مئة عام", "تخيّل أن مئة سنة مرت، ولم يعد أحد يعرفك شخصيًا، لكن بقيت آثار أفعالك. ماذا تتمنى أن يكون قد بقي منك؟ وما الجملة التي تتمنى أن يقولها شخص عنك بعد رحيلك؟", "أتمنى أن يبقى... وأن يقولوا عني...", listOf("أثر طيب خفف عن غيري", "«كان إنسانًا صادقًا لم يساوم على مبادئه»", "عمل علمي أو معرفي ينتفع به", "«ترك أثرًا لا يُمحى»")),
)

@Composable
private fun NajeAssessmentBlock(
    raw: String,
    live: Boolean,
    onSubmitAnswers: (String) -> Unit,
) {
    val parsed = remember(raw) {
        val j = parseLooseJson(raw) ?: return@remember null
        val title = j.optString("title").trim().ifBlank { L("ما وراء الشخصية", "Beyond the Persona") }
        val badge = j.optString("badge").trim().ifBlank { L("اختبار استكشافي", "Exploratory Test") }
        val arr = j.optJSONArray("questions")
        val qs = if (arr != null) {
            (0 until arr.length()).mapNotNull { idx ->
                val it = arr.optJSONObject(idx) ?: return@mapNotNull null
                val scenario = it.optString("scenario").ifBlank { it.optString("q") }.trim()
                val qTitle = it.optString("title").trim()
                if (scenario.isBlank() && qTitle.isBlank()) return@mapNotNull null
                val tagsArr = it.optJSONArray("starterTags")
                val tags = if (tagsArr != null) {
                    (0 until tagsArr.length()).mapNotNull { ti -> tagsArr.optString(ti).trim().takeIf { s -> s.isNotBlank() } }
                } else emptyList()
                AssessmentQuestionItem(
                    number = it.optString("number").trim().ifBlank { String.format(java.util.Locale.US, "%02d", idx + 1) },
                    title = qTitle.ifBlank { L("سؤال استكشافي", "Question") },
                    scenario = scenario.ifBlank { qTitle },
                    placeholder = it.optString("placeholder").trim(),
                    starterTags = tags,
                )
            }
        } else emptyList()
        Triple(title, badge, if (qs.size >= 5) qs else DEFAULT_PERSONALITY_QUESTIONS)
    }
    if (parsed == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز الاختبار الاستكشافي...", "Preparing assessment..."))
        return
    }
    val (title, badge, questions) = parsed
    val totalCount = questions.size.coerceAtLeast(1)
    val ctx = LocalContext.current
    val storageKey = remember(title) { "naje_assessment_answers_" + title.replace(Regex("\\s+"), "_") }
    val answers = remember(storageKey) {
        mutableStateMapOf<Int, String>().apply {
            runCatching {
                val saved = ctx.getSharedPreferences("naje_assessment_prefs", android.content.Context.MODE_PRIVATE).getString(storageKey, null)
                if (!saved.isNullOrBlank()) {
                    val o = JSONObject(saved)
                    o.keys().forEach { k ->
                        k.toIntOrNull()?.let { idx -> put(idx, o.optString(k)) }
                    }
                }
            }
        }
    }
    var currentIndex by rememberSaveable(storageKey) { mutableIntStateOf(0) }
    var showSummary by rememberSaveable(storageKey) { mutableStateOf(false) }
    var isSubmitted by rememberSaveable(storageKey) { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    LaunchedEffect(confirmReset) {
        if (confirmReset) {
            delay(3000)
            confirmReset = false
        }
    }

    fun persistAnswers() {
        runCatching {
            val o = JSONObject()
            answers.forEach { (k, v) -> o.put(k.toString(), v) }
            ctx.getSharedPreferences("naje_assessment_prefs", android.content.Context.MODE_PRIVATE)
                .edit().putString(storageKey, o.toString()).apply()
        }
    }

    fun updateAnswer(idx: Int, text: String) {
        answers[idx] = text
        persistAnswers()
    }

    fun handleSubmit() {
        if (isSubmitted) return
        val formatted = questions.mapIndexed { idx, q ->
            val ans = answers[idx]?.trim().orEmpty()
            "### [${L("السؤال", "Question")} ${q.number} | ${q.title}]\n${L("السؤال", "Question")}: ${q.scenario}\n${L("الإجابة", "Answer")}: ${ans.ifBlank { L("— (لم يقم بالإجابة)", "— (no answer)") }}\n"
        }.joinToString("\n")
        val promptText = if (Lang.en) {
            "I answered the «$title» test ($totalCount questions). Here are my answers for psychological and behavioral analysis:\n\n$formatted\nRequested:\nAnalyze my personality deeply and accurately, uncover hidden drivers, reactions under pressure, and silent contradictions between my answers, and give me a candid perspective."
        } else {
            "لقد أجبت على اختبار «$title» ($totalCount سؤالًا). إليك إجاباتي للتحليل النفسي والسلوكي:\n\n$formatted\nالمطلوب:\nحلل شخصيتي بعمق ودقة عالية، واكشف المحركات الخفية، ردود الفعل تحت الضغط، والتناقضات الصامتة بين إجاباتي، وقدّم لي رؤية صريحة تجعلني أرى نفسي من زاوية لم أنتبه لها من قبل."
        }
        isSubmitted = true
        onSubmitAnswers(promptText)
    }

    val safeIndex = currentIndex.coerceIn(0, questions.lastIndex)
    val currentQ = questions[safeIndex]
    val answeredCount = answers.values.count { it.isNotBlank() }
    val progress = if (showSummary) answeredCount.toFloat() / totalCount else (safeIndex + 1).toFloat() / totalCount
    val pct = (progress * 100f).roundToInt().coerceIn(0, 100)
    val shape = RoundedCornerShape(24.dp)
    val dir = if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl

    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        Column(
            modifier = Modifier
                .padding(vertical = 10.dp)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .clip(shape)
                .background(glassFill())
                .border(1.dp, glassLine(), shape),
        ) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glassBar())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(badge, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("·", color = Muted, fontSize = 11.sp)
                        Text(
                            text = title,
                            color = Ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (showSummary) Ink else Color.Transparent)
                            .clickable { showSummary = !showSummary }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Outlined.FilterList, null, Modifier.size(14.dp), tint = if (showSummary) Paper else Muted)
                        Text(L("الكل", "All"), color = if (showSummary) Paper else Ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (confirmReset) Color(0x1AEF4444) else Color.Transparent)
                            .then(if (confirmReset) Modifier.border(1.dp, Color(0x4DEF4444), RoundedCornerShape(10.dp)) else Modifier)
                            .clickable {
                                if (!confirmReset) {
                                    confirmReset = true
                                } else {
                                    confirmReset = false
                                    answers.clear()
                                    currentIndex = 0
                                    showSummary = false
                                    isSubmitted = false
                                    runCatching {
                                        ctx.getSharedPreferences("naje_assessment_prefs", android.content.Context.MODE_PRIVATE)
                                            .edit().remove(storageKey).apply()
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val resetTint = if (confirmReset) (if (IsDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)) else Muted
                        Icon(Icons.Outlined.RestartAlt, L("إعادة تعيين", "Reset"), Modifier.size(15.dp), tint = resetTint)
                        if (confirmReset) {
                            Text(L("تأكيد المسح", "Confirm"), color = resetTint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showSummary) L("ملخص الإجابات ($answeredCount من $totalCount مكتمل)", "Summary ($answeredCount of $totalCount completed)")
                        else L("السؤال ${safeIndex + 1} من $totalCount", "Question ${safeIndex + 1} of $totalCount"),
                        color = Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = L("$pct% مكتمل", "$pct% done"),
                        color = Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (IsDark) Color(0x1AFFFFFF) else Color(0xCCE4E4E7)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .clip(CircleShape)
                            .background(Ink),
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))

            // Body
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showSummary) {
                    questions.forEachIndexed { idx, q ->
                        val ans = answers[idx]?.trim().orEmpty()
                        val isDone = ans.isNotEmpty()
                        val itemShape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(glassWellFill())
                                .border(1.dp, if (isDone) Ink.copy(alpha = 0.25f) else glassWellBorder(), itemShape)
                                .clickable {
                                    currentIndex = idx
                                    showSummary = false
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isDone) Ink else (if (IsDark) Color(0x1AFFFFFF) else Color(0x0F000000))),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isDone) {
                                    Icon(Icons.Outlined.Check, null, Modifier.size(13.dp), tint = Paper)
                                } else {
                                    Text(q.number, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(q.title, color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = ans.ifBlank { L("لم تتم الإجابة بعد", "Not answered yet") },
                                    color = Muted,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    val ctaCardShape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ctaCardShape)
                            .background(glassWellFill())
                            .border(1.dp, glassWellBorder(), ctaCardShape)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(L("انتهيت من كشف أوراقك؟", "Ready for your analysis?"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = L("أرسل إجاباتك وسيقوم ناجي بتحليلها فوريًا بذكاء وعمق.", "Send your answers and NAJE will analyze them in depth."),
                            color = Muted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = ::handleSubmit,
                            enabled = !isSubmitted,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
                        ) {
                            Icon(LuSparkles, null, Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isSubmitted) L("تم الإرسال للتحليل", "Sent for analysis") else L("أرسل إجاباتي للتحليل", "Send for analysis"),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                } else {
                    val qCardShape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(qCardShape)
                            .background(glassWellFill())
                            .border(1.dp, glassWellBorder(), qCardShape)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = currentQ.number,
                                color = Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                            )
                            Text("|", color = Muted.copy(alpha = 0.5f), fontSize = 12.sp)
                            Text(currentQ.title, color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = currentQ.scenario,
                            color = Ink,
                            fontSize = 14.5.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    val curAnswer = answers[safeIndex].orEmpty()
                    val inputShape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(inputShape)
                            .background(glassInputFill())
                            .border(1.dp, glassWellBorder(), inputShape)
                            .padding(12.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 76.dp)) {
                            if (curAnswer.isEmpty()) {
                                Text(
                                    text = currentQ.placeholder.ifBlank { L("اكتب إجابتك هنا...", "Write your answer here...") },
                                    color = Muted,
                                    fontSize = 13.5.sp,
                                    lineHeight = 21.sp,
                                )
                            }
                            BasicTextField(
                                value = curAnswer,
                                onValueChange = { updateAnswer(safeIndex, it) },
                                enabled = !isSubmitted,
                                textStyle = LocalTextStyle.current.copy(
                                    color = Ink,
                                    fontSize = 13.5.sp,
                                    lineHeight = 21.sp,
                                    textDirection = TextDirection.Content,
                                ),
                                cursorBrush = SolidColor(Ink),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (curAnswer.isNotBlank()) {
                                val okColor = if (IsDark) Color(0xFF34D399) else Color(0xFF047857)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Outlined.Check, null, Modifier.size(12.dp), tint = okColor)
                                    Text(L("تم الحفظ", "Saved"), color = okColor, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Text(L("يمكنك المتابعة دون إجابة", "You may continue without answering"), color = Muted, fontSize = 10.5.sp)
                            }
                            Text(
                                text = L("${curAnswer.length} حرف", "${curAnswer.length} chars"),
                                color = Muted,
                                fontSize = 10.5.sp,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                    }

                    if (currentQ.starterTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            currentQ.starterTags.forEach { tag ->
                                val tagShape = RoundedCornerShape(10.dp)
                                Text(
                                    text = "+ $tag",
                                    color = Ink,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(tagShape)
                                        .background(glassWellFill())
                                        .border(1.dp, glassWellBorder(), tagShape)
                                        .clickable(enabled = !isSubmitted) {
                                            val trimmed = curAnswer.trim()
                                            val next = if (trimmed.isNotEmpty()) "$trimmed، $tag" else tag
                                            updateAnswer(safeIndex, next)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Footer navigation
            Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glassBar())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val prevEnabled = safeIndex > 0 || showSummary
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (prevEnabled) glassInputFill() else Color.Transparent)
                            .border(1.dp, glassWellBorder(), RoundedCornerShape(10.dp))
                            .alpha(if (prevEnabled) 1f else 0.38f)
                            .clickable(enabled = prevEnabled) {
                                if (showSummary) showSummary = false
                                else if (safeIndex > 0) currentIndex = safeIndex - 1
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(if (Lang.en) Icons.Outlined.ChevronLeft else Icons.Outlined.ChevronRight, null, Modifier.size(14.dp), tint = Ink)
                        Text(L("السابق", "Prev"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        questions.forEachIndexed { idx, q ->
                            val isCur = idx == safeIndex && !showSummary
                            val isFilled = !answers[idx].isNullOrBlank()
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        when {
                                            isCur -> Ink
                                            isFilled -> if (IsDark) Color(0x33FFFFFF) else Color(0xCCD4D4D8)
                                            else -> if (IsDark) Color(0x10FFFFFF) else Color(0x0D000000)
                                        },
                                    )
                                    .clickable {
                                        currentIndex = idx
                                        showSummary = false
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = q.number,
                                    color = if (isCur) Paper else Ink,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    }

                    if (safeIndex == questions.lastIndex || showSummary) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Ink)
                                .alpha(if (isSubmitted) 0.55f else 1f)
                                .clickable(enabled = !isSubmitted) { handleSubmit() }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isSubmitted) L("تم الإرسال للتحليل", "Sent") else L("أرسل إجاباتي للتحليل", "Submit"),
                                color = Paper,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Ink)
                                .clickable { currentIndex = safeIndex + 1 }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(L("التالي", "Next"), color = Paper, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Icon(if (Lang.en) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft, null, Modifier.size(14.dp), tint = Paper)
                        }
                    }
                }
                Text(
                    text = L("يمكنك الرجوع وتغيير إجاباتك قبل إرسالها.", "You can go back and edit your answers before submitting."),
                    color = Muted,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/* ============================================================================
 * NAJE-CLARIFY — Clarification Spec Extraction, Markdown Stripping & Fence Block
 * ============================================================================ */

internal data class ClarificationExtractionResult(
    val spec: ClarificationFlowSpec?,
    val cleanedText: String,
)

private val CLARIFY_FENCE_RX = Regex("(?:```|~~~)(?:naje-clarify|clarification)\\s*([\\s\\S]*?)(?:```|~~~)", RegexOption.IGNORE_CASE)
private val CLARIFY_Q_FENCE_RX = Regex("^(?:###?\\s*)?(\\d+)[.\\-)]\\s+(.+)$")
private val CLARIFY_Q_PROSE_RX = Regex("^(?:###?\\s*)?(\\d+)[.\\-)]\\s+(.+\\?|.+\\؟)$")
private val CLARIFY_OPT_RX = Regex("^[-*•]\\s+(.+)$")

private fun parseClarifyQuestionsFromLines(raw: String, requireQuestionMark: Boolean): List<ClarificationQuestion> {
    val out = mutableListOf<ClarificationQuestion>()
    var currNumber = 0
    var currQuestion = ""
    var currOpts = mutableListOf<ClarificationOption>()
    var currDefaultId: String? = null
    val qRx = if (requireQuestionMark) CLARIFY_Q_PROSE_RX else CLARIFY_Q_FENCE_RX
    fun flush() {
        if (currQuestion.isNotBlank() && currOpts.size >= 2) {
            out += ClarificationQuestion(
                id = "q_$currNumber",
                number = currNumber,
                question = currQuestion,
                options = currOpts.toList(),
                defaultOptionId = currDefaultId ?: currOpts.firstOrNull()?.id,
            )
        }
    }
    for (rawLine in raw.lines()) {
        val line = rawLine.trim()
        val qm = qRx.matchEntire(line)
        if (qm != null) {
            flush()
            currNumber = qm.groupValues[1].toIntOrNull() ?: (out.size + 1)
            currQuestion = qm.groupValues[2].replace("**", "").trim()
            currOpts = mutableListOf()
            currDefaultId = null
            continue
        }
        if (currQuestion.isNotBlank()) {
            val om = CLARIFY_OPT_RX.matchEntire(line)
            if (om != null) {
                val rawLabel = om.groupValues[1]
                if (!requireQuestionMark || (rawLabel.length in 4..139)) {
                    val label = rawLabel.replace("**", "").trim()
                    if (label.isNotBlank()) {
                        val optId = "opt_${currNumber}_${currOpts.size + 1}"
                        currOpts += ClarificationOption(id = optId, label = label)
                        if (currOpts.size == 1) currDefaultId = optId
                    }
                }
            }
        }
    }
    flush()
    return out
}

internal fun extractClarificationSpecFromText(
    content: String,
    userPrompt: String? = null,
): ClarificationExtractionResult {
    if (content.isBlank()) return ClarificationExtractionResult(null, "")

    val fenceMatch = CLARIFY_FENCE_RX.find(content)
    if (fenceMatch != null) {
        val inner = fenceMatch.groupValues[1].trim()
        val cleaned = content.replaceFirst(CLARIFY_FENCE_RX, "").trim()
        if (inner.startsWith("{")) {
            val parsed = parseLooseJson(inner)
            val qArr = parsed?.optJSONArray("questions")
            if (parsed != null && qArr != null && qArr.length() > 0) {
                val qs = (0 until qArr.length()).mapNotNull { idx ->
                    val qObj = qArr.optJSONObject(idx) ?: return@mapNotNull null
                    val qText = qObj.optString("question").ifBlank { qObj.optString("q") }.trim()
                    val oArr = qObj.optJSONArray("options") ?: return@mapNotNull null
                    val opts = (0 until oArr.length()).mapNotNull { oIdx ->
                        val rawOpt = oArr.opt(oIdx)
                        when (rawOpt) {
                            is String -> rawOpt.trim().takeIf { it.isNotBlank() }?.let { ClarificationOption("opt_${idx + 1}_${oIdx + 1}", it) }
                            is JSONObject -> rawOpt.optString("label").ifBlank { rawOpt.optString("text") }.trim().takeIf { it.isNotBlank() }?.let {
                                ClarificationOption(rawOpt.optString("id").ifBlank { "opt_${idx + 1}_${oIdx + 1}" }, it)
                            }
                            else -> null
                        }
                    }
                    if (qText.isBlank() || opts.isEmpty()) return@mapNotNull null
                    ClarificationQuestion(
                        id = qObj.optString("id").ifBlank { "q_${idx + 1}" },
                        number = qObj.optInt("number", idx + 1),
                        question = qText,
                        options = opts,
                        defaultOptionId = qObj.optString("defaultOptionId").takeIf { it.isNotBlank() } ?: opts.first().id,
                    )
                }
                if (qs.isNotEmpty()) {
                    return ClarificationExtractionResult(
                        spec = ClarificationFlowSpec(
                            heading = parsed.optString("heading").ifBlank { L("خليني أحدد لك التنفيذ المناسب", "Let me pin down the right implementation") },
                            ctaLabel = parsed.optString("ctaLabel").ifBlank { L("جهّز خطة التنفيذ لناجي", "Prepare Naje's execution plan") },
                            questions = qs,
                        ),
                        cleanedText = cleaned,
                    )
                }
            }
        }
        val blockQuestions = parseClarifyQuestionsFromLines(inner, requireQuestionMark = false)
        if (blockQuestions.isNotEmpty()) {
            return ClarificationExtractionResult(
                spec = ClarificationFlowSpec(
                    heading = L("خليني أحدد لك التنفيذ المناسب", "Let me pin down the right implementation"),
                    ctaLabel = L("جهّز خطة التنفيذ لناجي", "Prepare Naje's execution plan"),
                    questions = blockQuestions,
                ),
                cleanedText = cleaned,
            )
        }
    }

    if (!userPrompt.isNullOrBlank() && Regex("^جهّز خطة (تنفيذ هندسية|التنفيذ)", RegexOption.IGNORE_CASE).containsMatchIn(userPrompt.trim())) {
        return ClarificationExtractionResult(null, content)
    }

    val hasAnyWidgetFence = Regex("(?:```|~~~)naje-[\\w-]+", RegexOption.IGNORE_CASE).containsMatchIn(content)
    val userCombined = userPrompt.orEmpty()
    if (
        !hasAnyWidgetFence &&
        Regex("(?:github|جيت هاب|جيت هب|قيت هاب)", RegexOption.IGNORE_CASE).containsMatchIn(userCombined) &&
        Regex("(?:اربط|ربط|تطبيق|خطة|وكيل|يتعامل|مستودع|commit|pull request)", RegexOption.IGNORE_CASE).containsMatchIn(userCombined) &&
        Regex("(?:خطة|تنفيذ|حدد|خيارات|تحب|تريد)", RegexOption.IGNORE_CASE).containsMatchIn(content)
    ) {
        return ClarificationExtractionResult(defaultGithubClarificationSpec(), content)
    }

    val parsedQuestions = parseClarifyQuestionsFromLines(content, requireQuestionMark = true)
    if (parsedQuestions.size in 2..5) {
        return ClarificationExtractionResult(
            spec = ClarificationFlowSpec(
                heading = L("خليني أحدد لك التنفيذ المناسب", "Let me pin down the right implementation"),
                ctaLabel = L("جهّز خطة التنفيذ لناجي", "Prepare Naje's execution plan"),
                questions = parsedQuestions,
            ),
            cleanedText = content,
        )
    }

    return ClarificationExtractionResult(null, content)
}

internal fun stripClarificationQuestionsFromMarkdown(markdown: String): String {
    if (markdown.isBlank()) return ""
    val lines = markdown.lines()
    val kept = mutableListOf<String>()
    var inQuestionBlock = false
    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        if (CLARIFY_Q_PROSE_RX.matches(trimmed)) {
            inQuestionBlock = true
            continue
        }
        if (inQuestionBlock) {
            if (trimmed.isEmpty() || CLARIFY_OPT_RX.matches(trimmed)) continue
            inQuestionBlock = false
        }
        kept += rawLine
    }
    return kept.joinToString("\n").trim()
}

@Composable
private fun NajeClarificationFenceBlock(
    raw: String,
    live: Boolean,
    onSubmitPlan: (String) -> Unit,
) {
    val spec = remember(raw) {
        extractClarificationSpecFromText("```naje-clarify\n$raw\n```").spec
    }
    if (spec == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز أسئلة التخطيط...", "Preparing planning questions..."))
        return
    }
    NajeClarificationCard(
        spec = spec,
        onSubmitPlan = { compiled, _ -> onSubmitPlan(compiled) },
    )
}

/* ============================================================================
 * NAJE-SKILL-WORK — Sandbox Run Progress, Approval Quote & Generated Work Files
 * ============================================================================ */

data class SkillWorkPlan(
    val summary: String? = null,
    val steps: List<String> = emptyList(),
    val libraries: List<String> = emptyList(),
)

data class SkillWorkQuote(
    val amount: Int,
    val expiresAt: Long,
)

data class SkillWork(
    val op: String? = null,
    val status: String? = null,
    val jobId: String? = null,
    val error: String? = null,
    val message: String? = null,
    val expected: Int? = null,
    val reservedCredits: Int? = null,
    val steps: List<String> = emptyList(),
    val plan: SkillWorkPlan? = null,
    val quote: SkillWorkQuote? = null,
) {
    companion object {
        fun fromJson(j: JSONObject): SkillWork {
            val stepsArr = j.optJSONArray("steps")
            val steps = if (stepsArr != null) {
                (0 until stepsArr.length()).mapNotNull { i -> stepsArr.optString(i).trim().takeIf { it.isNotBlank() } }
            } else emptyList()
            val planObj = j.optJSONObject("plan")
            val plan = planObj?.let { p ->
                val ps = p.optJSONArray("steps")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optString(i).trim().takeIf { it.isNotBlank() } } }.orEmpty()
                val libs = p.optJSONArray("libraries")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optString(i).trim().takeIf { it.isNotBlank() } } }.orEmpty()
                SkillWorkPlan(
                    summary = p.optString("summary").trim().takeIf { it.isNotBlank() },
                    steps = ps,
                    libraries = libs,
                )
            }
            val quoteObj = j.optJSONObject("quote")
            val quote = quoteObj?.let { q ->
                if (q.has("amount") || q.has("expiresAt")) {
                    SkillWorkQuote(
                        amount = q.optInt("amount", 0),
                        expiresAt = q.optLong("expiresAt", Long.MAX_VALUE),
                    )
                } else null
            }
            return SkillWork(
                op = j.optString("op").trim().takeIf { it.isNotBlank() },
                status = j.optString("status").trim().takeIf { it.isNotBlank() },
                jobId = j.optString("jobId").trim().takeIf { it.isNotBlank() },
                error = j.optString("error").trim().takeIf { it.isNotBlank() },
                message = j.optString("message").trim().takeIf { it.isNotBlank() },
                expected = if (j.has("expected") && !j.isNull("expected")) j.optInt("expected") else null,
                reservedCredits = if (j.has("reservedCredits") && !j.isNull("reservedCredits")) j.optInt("reservedCredits") else null,
                steps = steps,
                plan = plan,
                quote = quote,
            )
        }
    }
}

private data class WorkArtifactItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val byteSize: Long,
)

private data class WorkFileViewState(
    val status: String = "QUEUED",
    val artifacts: List<WorkArtifactItem> = emptyList(),
    val expected: Int? = null,
    val error: String? = null,
    val steps: List<String> = emptyList(),
    val note: String? = null,
)

private fun workStatusLabel(status: String): String = when (status) {
    "QUEUED" -> L("بالدور", "Queued")
    "LEASED" -> L("شغّال", "Running")
    "SUCCEEDED" -> L("خلصت", "Completed")
    "BLOCKED" -> L("توقف، ورجعتلك النقاط", "Blocked — credits refunded")
    "FAILED" -> L("فشل، ورجعتلك النقاط", "Failed — credits refunded")
    "CANCELLED", "CANCELED" -> L("انلغى", "Cancelled")
    else -> status.ifBlank { L("بالدور", "Queued") }
}

private suspend fun fetchWorkArtifactBytes(id: String): Pair<ByteArray, String>? {
    val user = Backend.auth?.currentUser ?: return null
    val token = suspendCoroutine<String?> { cont ->
        user.getIdToken(false)
            .addOnSuccessListener { res -> cont.resume(res.token) }
            .addOnFailureListener { cont.resume(null) }
    } ?: return null
    return withContext(Dispatchers.IO) {
        runCatching {
            val conn = (java.net.URL("${BuildConfig.API_BASE}/api/artifacts/$id").openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val mime = conn.contentType?.substringBefore(';')?.trim().orEmpty().ifBlank { "application/octet-stream" }
                conn.inputStream.use { it.readBytes() } to mime
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}

@Composable
private fun WorkFileGrid(jobId: String, expected: Int? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var view by remember(jobId) { mutableStateOf(WorkFileViewState(expected = expected)) }
    var busyId by remember { mutableStateOf("") }

    LaunchedEffect(jobId) {
        if (!Regex("^[a-f0-9]{32}$").matches(jobId)) return@LaunchedEffect
        val doneStates = setOf("SUCCEEDED", "FAILED", "BLOCKED", "CANCELLED", "CANCELED")
        while (true) {
            val data = runCatching { Backend.call("/api/work/$jobId") }.getOrNull()
            if (data != null) {
                val artsArr = data.optJSONArray("artifacts")
                val artifacts = if (artsArr != null && artsArr.length() > 0) {
                    (0 until artsArr.length()).mapNotNull { i ->
                        val o = artsArr.optJSONObject(i) ?: return@mapNotNull null
                        val id = o.optString("id").trim()
                        if (id.isBlank()) return@mapNotNull null
                        WorkArtifactItem(
                            id = id,
                            name = o.optString("name").trim(),
                            mimeType = o.optString("mimeType").trim(),
                            byteSize = o.optLong("byteSize", 0L),
                        )
                    }
                } else {
                    val idsArr = data.optJSONArray("artifactIds")
                    if (idsArr != null) {
                        (0 until idsArr.length()).mapNotNull { i ->
                            idsArr.optString(i).trim().takeIf { it.isNotBlank() }?.let { WorkArtifactItem(it, "", "", 0L) }
                        }
                    } else emptyList()
                }
                val stepsArr = data.optJSONArray("steps")
                val steps = if (stepsArr != null) {
                    (0 until stepsArr.length()).mapNotNull { i -> stepsArr.optString(i).trim().takeIf { it.isNotBlank() } }
                } else emptyList()
                val st = data.optString("status").trim()
                view = WorkFileViewState(
                    status = st,
                    artifacts = artifacts,
                    expected = if (data.has("expected") && !data.isNull("expected")) data.optInt("expected") else expected,
                    error = data.optString("error").trim().takeIf { it.isNotBlank() },
                    steps = steps,
                    note = data.optString("note").trim().takeIf { it.isNotBlank() },
                )
                if (st in doneStates) break
            }
            delay(2500)
        }
    }

    fun downloadArtifact(item: WorkArtifactItem, index: Int) {
        if (busyId.isNotEmpty()) return
        busyId = item.id
        scope.launch {
            try {
                val res = fetchWorkArtifactBytes(item.id) ?: return@launch
                val (bytes, mime) = res
                val ext = mime.substringAfter('/', "bin").replace("jpeg", "jpg")
                val safeName = (item.name.ifBlank { "naje-${index + 1}.$ext" })
                    .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").take(80).ifBlank { "naje-${index + 1}.$ext" }
                withContext(Dispatchers.IO) {
                    if (android.os.Build.VERSION.SDK_INT >= 29) {
                        val saved = runCatching {
                            val values = android.content.ContentValues().apply {
                                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, safeName)
                                put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
                                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                            }
                            val uri = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                            values.clear()
                            values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                            ctx.contentResolver.update(uri, values, null, null)
                            true
                        }.getOrDefault(false)
                        if (saved) {
                            withContext(Dispatchers.Main) {
                                android.widget.Toast.makeText(ctx, L("تم تنزيل $safeName", "Downloaded $safeName"), android.widget.Toast.LENGTH_SHORT).show()
                            }
                            return@withContext
                        }
                    }
                    runCatching {
                        val dir = java.io.File(ctx.cacheDir, "docs").apply { mkdirs() }
                        val f = java.io.File(dir, safeName).apply { writeBytes(bytes) }
                        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                        val intent = android.content.Intent.createChooser(
                            android.content.Intent(android.content.Intent.ACTION_SEND)
                                .setType(mime)
                                .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            safeName,
                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(intent)
                    }
                }
            } finally {
                busyId = ""
            }
        }
    }

    val zip = view.artifacts.firstOrNull { it.mimeType == "application/zip" || it.name.endsWith(".zip", ignoreCase = true) }
    val items = view.artifacts.filter { it != zip }
    val done = view.status == "SUCCEEDED"
    val failed = view.status in setOf("FAILED", "BLOCKED", "CANCELLED", "CANCELED")
    val recent = view.steps.takeLast(4)
    val cardShape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Tile)
            .border(1.dp, Line, cardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = workStatusLabel(view.status) + if (done && items.isNotEmpty()) L(" · ${items.size} ملف", " · ${items.size} files") else "",
                color = Muted,
                fontSize = 13.sp,
            )
            if (zip != null) {
                Text(
                    text = if (busyId == zip.id) L("جارٍ التنزيل…", "Downloading…") else L("تنزيل الكل", "Download all"),
                    color = Ink,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Line, RoundedCornerShape(8.dp))
                        .clickable(enabled = busyId != zip.id) { downloadArtifact(zip, 0) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        if (!done && recent.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                recent.forEachIndexed { idx, step ->
                    val isLastStep = idx == recent.lastIndex && !failed
                    Text(
                        text = "· $step",
                        color = if (isLastStep) Ink else Muted,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
        }
        if (failed && !view.error.isNullOrBlank()) {
            Text(view.error!!, color = Muted, fontSize = 13.sp)
        }
        if (done && !view.note.isNullOrBlank()) {
            Text(view.note!!, color = Ink, fontSize = 13.sp)
        }
        if (done && items.isEmpty() && zip == null) {
            Text(L("ما طلع ملف", "No file produced"), color = Muted, fontSize = 13.sp)
        }
        if (items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Field)
                            .border(1.dp, Line, RoundedCornerShape(10.dp))
                            .clickable(enabled = busyId != item.id) { downloadArtifact(item, index) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.InsertDriveFile, null, Modifier.size(16.dp), tint = Muted)
                        Text(
                            text = item.name.ifBlank { "file ${index + 1}" },
                            color = Ink,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (busyId == item.id) "…" else L("تنزيل", "Download"),
                            color = Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SkillWorkCard(
    work: SkillWork,
    isLatest: Boolean,
    onApprove: () -> Unit,
    onCancel: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var answered by remember(work.jobId, work.status, work.quote?.expiresAt) { mutableStateOf(false) }
    val waiting = work.status == "AWAITING_APPROVAL"

    LaunchedEffect(waiting) {
        if (!waiting) return@LaunchedEffect
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }

    val expired = work.quote != null && now > work.quote.expiresAt
    val canAnswer = waiting && isLatest && !expired && !answered
    val settled = work.status in setOf("SUCCEEDED", "FAILED", "BLOCKED", "CANCELED", "CANCELLED", "AWAITING_APPROVAL")
    val moving = !work.status.isNullOrBlank() && !settled
    val planSteps = work.plan?.steps.orEmpty()
    val libs = work.plan?.libraries.orEmpty()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .widthIn(max = 576.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (work.steps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    work.steps.forEachIndexed { idx, step ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("· $step", color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f, fill = false))
                            if (moving && idx == work.steps.lastIndex) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(Ink).breathe())
                            }
                        }
                    }
                }
            } else if (moving) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Ink).breathe())
            }

            if (waiting && work.quote != null) {
                val quoteShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(quoteShape)
                        .background(Tile)
                        .border(1.dp, Line, quoteShape)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (planSteps.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            planSteps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                        }
                    }
                    if (libs.isNotEmpty()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = libs.joinToString(" · "),
                                color = Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = L("${work.quote.amount} نقاط", "${work.quote.amount} credits"),
                            color = Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                        if (canAnswer) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = L("إلغاء", "Cancel"),
                                    color = Muted,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            answered = true
                                            onCancel()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                                Text(
                                    text = L("ابدأ", "Start"),
                                    color = Paper,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Ink)
                                        .clickable {
                                            answered = true
                                            onApprove()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        } else {
                            Text(
                                text = if (expired) L("انتهت صلاحية العرض", "Quote expired") else L("تم الرد", "Answered"),
                                color = Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    if (canAnswer) {
                        Text(
                            text = L("ما بينخصم شي قبل ما تضغط ابدأ، وبترجع النقاط إذا ما طلع الملف.", "Nothing is charged until you tap Start, and credits are refunded if no file is produced."),
                            color = Muted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            if (!work.jobId.isNullOrBlank()) {
                WorkFileGrid(jobId = work.jobId, expected = work.expected)
            }
        }
    }
}

private val stageCsp = """<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src https: data:; font-src data:; media-src data:; connect-src 'none'; frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'">"""
private val stageBridge = """<script>(function(){function h(){var n=Math.ceil(Math.max(document.body?document.body.scrollHeight:0,document.documentElement.scrollHeight));try{parent.postMessage({najeStage:1,h:n},'*')}catch(e){}try{if(window.NajeStage&&NajeStage.h)NajeStage.h(n)}catch(e){}}try{new ResizeObserver(h).observe(document.documentElement)}catch(e){}addEventListener('load',h);setTimeout(h,40)})();</script>"""

/** Null while the document is still streaming or over the cap. Never run a half page. */
private fun stageHtml(raw: String): String? {
    val src = raw.trim()
    if (src.length < 24 || src.length > 160_000 || !src.contains("</html>", ignoreCase = true)) return null
    var body = src
        .replace(Regex("""<script\b[^>]*\bsrc\s*=[^>]*>[\s\S]*?</script>""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""<iframe\b[\s\S]*?</iframe>""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""</?(?:iframe|object|embed|base|meta|link)\b[^>]*>""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""javascript\s*:""", RegexOption.IGNORE_CASE), "")
    body = when {
        Regex("</head>", RegexOption.IGNORE_CASE).containsMatchIn(body) -> body.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), Regex.escapeReplacement(stageCsp + "</head>"))
        Regex("<head[^>]*>", RegexOption.IGNORE_CASE).containsMatchIn(body) -> Regex("<head[^>]*>", RegexOption.IGNORE_CASE).find(body)!!.let { m -> body.replaceRange(m.range, m.value + stageCsp) }
        else -> (Regex("<html[^>]*>", RegexOption.IGNORE_CASE).find(body)?.let { m -> body.replaceRange(m.range, m.value + "<head>" + stageCsp + "</head>") } ?: ("<head>" + stageCsp + "</head>" + body))
    }
    body = if (Regex("</body>", RegexOption.IGNORE_CASE).containsMatchIn(body)) body.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), Regex.escapeReplacement(stageBridge + "</body>"))
        else body.replaceFirst(Regex("</html>", RegexOption.IGNORE_CASE), Regex.escapeReplacement(stageBridge + "</html>"))
    return body
}

/**
 * AI Studio v7 stage runtime, 1:1: the web's own stageDoc.ts (window.naje: attachments/files/image tools, create3D,
 * send/ask/toast/copy/save, glass tokens, module→THREE shim) compiled to assets/stage/stagedoc.js, plus the web's
 * local three-naje.min.js for 3D stages (the CSP blocks every network script, so 3D never ran on Android before).
 */
enum class StageToastKind { INFO, SUCCESS }

object StageRuntime {
    @Volatile private var docJs: String? = null
    @Volatile private var threeJs: String? = null
    private const val STATE_PREFS = "naje_stage_state"
    private fun asset(c: android.content.Context, n: String) = runCatching { c.assets.open("stage/$n").bufferedReader().use { it.readText() } }.getOrNull()
    fun doc(c: android.content.Context) = docJs ?: asset(c, "stagedoc.js")?.also { docJs = it }
    fun three(c: android.content.Context) = threeJs ?: asset(c, "three-naje.min.js")?.also { threeJs = it }
    /** naje.save(key, value) per stage id → initialState on the next load (web: sessionStorage). Reset clears it. */
    val saved = java.util.concurrent.ConcurrentHashMap<String, JSONObject>()
    /** naje.send(text) / naje.ask(text): the chat that shows the stage sets this to its own send. */
    var send: ((String) -> Unit)? = null
    /** naje.toast: routes to Android Snackbar inside WebChatScreen (Toast fallback elsewhere). */
    var toast: ((String, StageToastKind) -> Unit)? = null
    /** naje.attach: attaches generated stage asset into the chat composer. */
    var attach: ((name: String, mimeType: String, dataUrl: String, prompt: String) -> Unit)? = null
    fun readSavedState(c: android.content.Context, stageId: String): JSONObject {
        saved[stageId]?.let { return it }
        val raw = runCatching { c.getSharedPreferences(STATE_PREFS, android.content.Context.MODE_PRIVATE).getString(stageId, null) }.getOrNull()
        val parsed = if (!raw.isNullOrBlank()) runCatching { JSONObject(raw) }.getOrNull() else null
        return (parsed ?: JSONObject()).also { saved[stageId] = it }
    }
    fun writeSavedState(c: android.content.Context, stageId: String, key: String, value: Any?) {
        val cur = readSavedState(c, stageId)
        cur.put(key, value)
        saved[stageId] = cur
        runCatching { c.getSharedPreferences(STATE_PREFS, android.content.Context.MODE_PRIVATE).edit().putString(stageId, cur.toString()).apply() }
    }
    fun clearSavedState(c: android.content.Context, stageId: String) {
        saved.remove(stageId)
        runCatching { c.getSharedPreferences(STATE_PREFS, android.content.Context.MODE_PRIVATE).edit().remove(stageId).apply() }
    }
    private val threeRx = Regex("""\b(?:THREE|OrbitControls|RoomEnvironment|naje\.create3D|naje\.three|WebGLRenderer|PerspectiveCamera|OrthographicCamera|BoxGeometry|SphereGeometry|CylinderGeometry|CapsuleGeometry|ConeGeometry|PlaneGeometry|CircleGeometry|RingGeometry|LatheGeometry|ExtrudeGeometry|TorusGeometry|BufferGeometry|IcosahedronGeometry|OctahedronGeometry|TubeGeometry|MeshStandardMaterial|MeshPhysicalMaterial|MeshBasicMaterial|MeshPhongMaterial|MeshLambertMaterial|LineBasicMaterial|PointsMaterial|AmbientLight|DirectionalLight|PointLight|HemisphereLight)\b""")
    private val threeSrcRx = Regex("""from\s+["'][^"']*three[^"']*["']|three(?:\.min|\.module)?\.js""", RegexOption.IGNORE_CASE)
    fun needsThree(raw: String) = threeRx.containsMatchIn(raw) || threeSrcRx.containsMatchIn(raw)
    /** ReplyStage.computeStageKey (FNV-1a over the first 600 chars + length). */
    fun stageId(raw: String): String { var h = 2166136261L.toInt(); raw.take(600).forEach { ch -> h = h xor ch.code; h *= 16777619 }
        return "naje_stage_" + java.lang.Long.toString(h.toLong() and 0xffffffffL, 36) + "_" + raw.length }
    private const val BRIDGE = "<script>addEventListener('message',function(e){var d=e.data;if(!d||d.najeStage!==1)return;try{if(typeof d.h==='number'&&isFinite(d.h)&&d.h>0)NajeStage.h(Math.round(d.h));if(d.action)NajeStage.act(JSON.stringify(d))}catch(x){}});</script>"
    /** Host page: runs stageDocument(raw, host) exactly like the web iframe, then replaces itself with the result. */
    fun page(c: android.content.Context, raw: String, dark: Boolean, rtl: Boolean, attachments: List<JSONObject>, palette: JSONObject, fresh: Boolean): String? {
        val js = doc(c) ?: return null
        val id = stageId(raw)
        val initial = if (fresh) JSONObject() else readSavedState(c, id)
        val host = JSONObject().put("dark", dark).put("dir", if (rtl) "rtl" else "ltr").put("stageId", id)
            .put("initialState", initial).put("palette", palette).put("attachments", org.json.JSONArray(attachments.take(8)))
        val three = if (needsThree(raw)) three(c) else null
        return "<!doctype html><html><head><meta charset=\"utf-8\"></head><body>" +
            (three?.let { "<script id=\"naje-three-src\" type=\"text/plain\">" + it.replace("</script", "<\\/script", ignoreCase = true) + "</script>" } ?: "") +
            "<script>" + js.replace("</script", "<\\/script", ignoreCase = true) + "</script>" +
            "<script>(function(){var B=" + JSONObject.quote(BRIDGE) + ";var raw=" + JSONObject.quote(raw) + ";var host=" + host +
            ";var t=document.getElementById('naje-three-src');if(t)host.threeScript=t.textContent;var d=NajeStageDoc.stageDocument(raw,host);if(!d)return;" +
            "d=/<\\/head>/i.test(d)?d.replace(/<\\/head>/i,function(){return B+'<\\/head>'}):B+d;document.open();document.write(d);document.close();})();</script></body></html>"
    }
}
/** The files/images of the user turn a stage answers (MessageBubble.stageAttachments): https/data URLs only. */
val LocalStageAttachments = androidx.compose.runtime.compositionLocalOf<List<JSONObject>> { emptyList() }

private fun Color.toCssHex(): String {
    val argb = toArgb()
    val a = (argb ushr 24) and 0xff
    val r = (argb ushr 16) and 0xff
    val g = (argb ushr 8) and 0xff
    val b = argb and 0xff
    return if (a == 255) String.format(java.util.Locale.US, "#%02x%02x%02x", r, g, b)
    else String.format(java.util.Locale.US, "rgba(%d,%d,%d,%.3f)", r, g, b, a / 255.0)
}

private val STAGE_DATA_URL_RX = Regex(
    "^data:(image/(?:png|jpeg|webp|svg\\+xml)|text/(?:plain|csv|html|markdown)|application/(?:json|pdf|svg\\+xml))([^,]*),(.*)$",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val STAGE_UNSAFE_SCHEME_RX = Regex("^\\s*(?:javascript|vbscript|file):", RegexOption.IGNORE_CASE)
private val STAGE_SAFE_MIME_RX = Regex("^(?:text/|image/svg\\+xml$|application/json$)", RegexOption.IGNORE_CASE)

private fun downloadStagePayload(
    c: android.content.Context,
    payload: String,
    safeName: String,
    rawMime: String,
    main: android.os.Handler,
    onToast: (String, StageToastKind) -> Unit,
) {
    val dataMatch = STAGE_DATA_URL_RX.matchEntire(payload)
    val mime: String
    val bytes: ByteArray
    if (dataMatch != null) {
        mime = dataMatch.groupValues[1].lowercase()
        val meta = dataMatch.groupValues[2]
        val body = dataMatch.groupValues[3]
        bytes = runCatching {
            if (meta.contains("base64", ignoreCase = true)) android.util.Base64.decode(body.trim(), android.util.Base64.DEFAULT)
            else java.net.URLDecoder.decode(body, "UTF-8").toByteArray(Charsets.UTF_8)
        }.getOrNull() ?: return
    } else if (!STAGE_UNSAFE_SCHEME_RX.containsMatchIn(payload)) {
        mime = if (STAGE_SAFE_MIME_RX.containsMatchIn(rawMime)) rawMime else "text/plain;charset=utf-8"
        bytes = payload.toByteArray(Charsets.UTF_8)
    } else {
        return
    }

    AppScope.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
        val baseMime = mime.substringBefore(';').ifBlank { "application/octet-stream" }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val savedToDownloads = runCatching {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(android.provider.MediaStore.Downloads.MIME_TYPE, baseMime)
                    put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = c.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                c.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                c.contentResolver.update(uri, values, null, null)
                true
            }.getOrDefault(false)
            if (savedToDownloads) {
                main.post { onToast(if (Lang.en) "Downloaded $safeName" else "تم تنزيل $safeName", StageToastKind.SUCCESS) }
                return@launch
            }
        }
        runCatching {
            val dir = java.io.File(c.cacheDir, "docs").apply { mkdirs() }
            val f = java.io.File(dir, safeName).apply { writeBytes(bytes) }
            val uri = androidx.core.content.FileProvider.getUriForFile(c, c.packageName + ".files", f)
            val intent = android.content.Intent.createChooser(
                android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType(baseMime)
                    .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                safeName,
            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(intent)
        }
    }
}

/** Height + the v7 bridge actions (send/ask, toast, copy, download, preview, attach, save). Nothing else reaches the app. */
class StageHeight(
    private val onH: (Int) -> Unit,
    private val ctx: android.content.Context? = null,
    private val stageId: String = "",
    private val onPreview: ((String) -> Unit)? = null,
    private val onCloseFull: (() -> Unit)? = null,
    private val onToast: ((String, StageToastKind) -> Unit)? = null,
) {
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private fun showToast(c: android.content.Context, msg: String, kind: StageToastKind) {
        val local = onToast
        if (local != null) {
            local(msg, kind)
            return
        }
        val global = StageRuntime.toast
        if (global != null) global(msg, kind)
        else android.widget.Toast.makeText(c, msg, android.widget.Toast.LENGTH_SHORT).show()
    }
    @android.webkit.JavascriptInterface fun h(n: Int) {
        if (n > 0) main.post { onH(n.coerceIn(200, 1100)) }
    }
    @android.webkit.JavascriptInterface fun act(json: String) {
        val d = runCatching { JSONObject(json) }.getOrNull() ?: return
        val c = ctx ?: return
        main.post { when (d.optString("action")) {
            "send" -> d.optString("text").trim().takeIf { it.isNotEmpty() }?.take(4000)?.let { t ->
                StageRuntime.send?.invoke(t)
                onCloseFull?.invoke()
            }
            "toast" -> d.optString("text").trim().takeIf { it.isNotEmpty() }?.let { t ->
                showToast(c, t, StageToastKind.INFO)
            }
            "preview" -> d.optString("data").takeIf { Regex("^(?:data:image/|https?://)", RegexOption.IGNORE_CASE).containsMatchIn(it) }?.let { src ->
                onPreview?.invoke(src)
            }
            "attach" -> d.optString("data").takeIf { it.isNotEmpty() }?.let { dataUrl ->
                val name = d.optString("filename").ifBlank { "naje-result.png" }
                val mime = d.optString("mime").ifBlank { "image/png" }
                val prompt = if (d.has("text") && d.opt("text") is String) d.optString("text") else ""
                StageRuntime.attach?.invoke(name, mime, dataUrl, prompt)
                onCloseFull?.invoke()
                showToast(c, L("تم إرفاق النتيجة في صندوق الدردشة", "Result attached to chat box"), StageToastKind.SUCCESS)
            }
            "copy" -> if (d.has("text") && d.opt("text") is String) {
                val t = d.optString("text")
                (c.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager)
                    ?.setPrimaryClip(android.content.ClipData.newPlainText("naje", t.take(100_000)))
                showToast(c, L("تم النسخ بنجاح", "Copied successfully"), StageToastKind.SUCCESS)
            }
            "download" -> d.optString("data").takeIf { it.isNotEmpty() }?.let { payload ->
                val rawName = d.optString("filename").ifBlank { "naje-export.txt" }
                val safeName = rawName.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").take(80).ifBlank { "naje-export.txt" }
                downloadStagePayload(c, payload, safeName, d.optString("mime"), main) { msg, kind -> showToast(c, msg, kind) }
            }
            "save" -> d.optString("key").takeIf { it.isNotEmpty() && stageId.isNotEmpty() }?.let { k ->
                StageRuntime.writeSavedState(c, stageId, k, d.opt("value"))
            }
            else -> Unit
        } }
    }
}

@android.annotation.SuppressLint("SetJavaScriptEnabled")
@Composable private fun StageWeb(
    html: String,
    hostPayload: String,
    modifier: Modifier,
    stageId: String = "",
    onHeight: (Int) -> Unit,
    onPreview: (String) -> Unit,
    onCloseFull: (() -> Unit)? = null,
    onToast: (String, StageToastKind) -> Unit,
) {
    var epoch by remember { mutableIntStateOf(0) }
    val heightState by rememberUpdatedState(onHeight)
    val previewState by rememberUpdatedState(onPreview)
    val closeState by rememberUpdatedState(onCloseFull)
    val toastState by rememberUpdatedState(onToast)
    key(epoch) {
        androidx.compose.ui.viewinterop.AndroidView(factory = { c ->
            android.webkit.WebView(c).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                @Suppress("DEPRECATION") settings.databaseEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                @Suppress("DEPRECATION") settings.allowUniversalAccessFromFileURLs = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                addJavascriptInterface(
                    StageHeight(
                        onH = { heightState(it) },
                        ctx = c,
                        stageId = stageId,
                        onPreview = { previewState(it) },
                        onCloseFull = { closeState?.invoke() },
                        onToast = { m, k -> toastState(m, k) },
                    ),
                    "NajeStage",
                )
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: android.webkit.WebView?, r: android.webkit.WebResourceRequest?) = true
                    override fun shouldInterceptRequest(v: android.webkit.WebView?, r: android.webkit.WebResourceRequest?): android.webkit.WebResourceResponse? {
                        val scheme = r?.url?.scheme ?: return null
                        if (scheme == "https" || scheme == "data" || scheme == "blob" || scheme == "about") return null
                        return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                    }
                    override fun onRenderProcessGone(view: android.webkit.WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                        (view.parent as? android.view.ViewGroup)?.removeView(view)
                        view.destroy()
                        android.os.Handler(android.os.Looper.getMainLooper()).post { epoch++ }
                        return true
                    }
                }
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: android.webkit.WebView?, r: android.webkit.WebResourceRequest?) = true
                    override fun shouldInterceptRequest(v: android.webkit.WebView?, r: android.webkit.WebResourceRequest?): android.webkit.WebResourceResponse? {
                        val scheme = r?.url?.scheme ?: return null
                        if (scheme == "https" || scheme == "data" || scheme == "blob" || scheme == "about") return null
                        return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                    }
                    override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                        val latest = (view?.tag as? Pair<*, *>)?.second as? String ?: return
                        view.evaluateJavascript(
                            "try{var d=document.documentElement;var cs=getComputedStyle(d);var p=JSON.parse(" + JSONObject.quote(latest) + ");" +
                                "var v=function(k){return cs.getPropertyValue(k).trim()||undefined;};" +
                                "var hp={accent:v('--naje-p')||v('--naje-accent'),accentInk:v('--naje-on-accent'),ink:v('--naje-ink'),muted:v('--naje-muted'),line:v('--naje-line')};" +
                                "p.palette=Object.assign({},hp,p.palette||{});window.postMessage(p,'*')}catch(e){}",
                            null,
                        )
                    }
                    override fun onRenderProcessGone(view: android.webkit.WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                        (view.parent as? android.view.ViewGroup)?.removeView(view)
                        view.destroy()
                        android.os.Handler(android.os.Looper.getMainLooper()).post { epoch++ }
                        return true
                    }
                }
                tag = html to hostPayload
                loadDataWithBaseURL("https://stage.invalid/", html, "text/html", "utf-8", null)
            }
        }, modifier = modifier, update = { wv ->
            val prev = wv.tag as? Pair<*, *>
            if (prev?.first != html) {
                wv.tag = html to hostPayload
                wv.loadDataWithBaseURL("https://stage.invalid/", html, "text/html", "utf-8", null)
            } else if (prev.second != hostPayload) {
                wv.tag = html to hostPayload
                wv.evaluateJavascript(
                    "try{var d=document.documentElement;var cs=getComputedStyle(d);var p=JSON.parse(" + JSONObject.quote(hostPayload) + ");" +
                        "var v=function(k){return cs.getPropertyValue(k).trim()||undefined;};" +
                        "var hp={accent:v('--naje-p')||v('--naje-accent'),accentInk:v('--naje-on-accent'),ink:v('--naje-ink'),muted:v('--naje-muted'),line:v('--naje-line')};" +
                        "p.palette=Object.assign({},hp,p.palette||{});window.postMessage(p,'*')}catch(e){}",
                    null,
                )
            }
        }, onRelease = { it.destroy() })
    }
}

/** AI Studio v7 `.naje-reply-glass` surfaces (index.css). */
@Composable private fun glassFill() = if (IsDark) Color(0xB813151C) else Color(0xC7FFFFFF)
@Composable private fun glassLine() = if (IsDark) Color(0x18FFFFFF) else Color(0xE0E4E4E7)
@Composable private fun glassBar() = if (IsDark) Color(0x09FFFFFF) else Color(0xADF4F5F8)
@Composable private fun glassWellFill() = if (IsDark) Color(0x0DFFFFFF) else Color(0x8CF4F4F5)
@Composable private fun glassWellBorder() = if (IsDark) Color(0x18FFFFFF) else Color(0xD9E4E4E7)
@Composable private fun glassInputFill() = if (IsDark) Color(0x14FFFFFF) else Color(0xCCFFFFFF)
@Composable private fun glassDividerColor() = if (IsDark) Color(0x14FFFFFF) else Color(0xBFE4E4E7)
private fun stageTitle(raw: String): String? {
    val titleMatch = Regex("<title[^>]*>([^<]{2,64})</title>", RegexOption.IGNORE_CASE).find(raw)
    titleMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    val h1Match = Regex("<h[12][^>]*>([^<]{2,64})</h[12]>", RegexOption.IGNORE_CASE).find(raw)
    h1Match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    return null
}

/** AI Studio v7 ReplyStage: glass card, frosted header (title · إعادة ضبط · تكبير), live loading card, glass fullscreen. */
@Composable private fun StageCard(raw: String) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val atts = LocalStageAttachments.current
    val dark = IsDark; val rtl = !Lang.en
    val screenW = LocalConfiguration.current.screenWidthDp
    var reset by remember { mutableIntStateOf(0) }
    val sid = remember(raw) { StageRuntime.stageId(raw) }
    val accentColor = Accent
    val onAccent = if (accentColor.luminance() < 0.5f) Color.White else Color(0xFF09090B)
    val inkColor = Ink
    val mutedColor = Muted
    val lineColor = Line
    val paletteStr = remember(accentColor, onAccent, inkColor, mutedColor, lineColor) {
        JSONObject()
            .put("accent", accentColor.toCssHex())
            .put("accentInk", onAccent.toCssHex())
            .put("ink", inkColor.toCssHex())
            .put("muted", mutedColor.toCssHex())
            .put("line", lineColor.toCssHex())
            .toString()
    }
    val paletteJson = remember(paletteStr) { JSONObject(paletteStr) }
    val hostPayload = remember(dark, rtl, atts, paletteStr) {
        JSONObject()
            .put("najeHost", 1)
            .put("theme", if (dark) "dark" else "light")
            .put("dir", if (rtl) "rtl" else "ltr")
            .put("palette", paletteJson)
            .put("attachments", org.json.JSONArray(atts.take(8)))
            .toString()
    }
    val html = remember(raw, reset) {
        if (stageHtml(raw) == null) null
        else (StageRuntime.page(ctx, raw, dark, rtl, atts, paletteJson, fresh = reset > 0) ?: stageHtml(raw))
    }
    var full by remember { mutableStateOf(false) }
    var previewSrc by remember { mutableStateOf<String?>(null) }
    var height by remember { mutableIntStateOf(if (screenW < 520) 320 else 360) }
    val title = remember(raw) { stageTitle(raw) ?: L("بيئة تفاعلية حية", "Live interactive stage") }
    val shape = RoundedCornerShape(16.dp)
    val fullSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun dispatchToast(msg: String, kind: StageToastKind) {
        if (full) {
            scope.launch {
                fullSnackbar.currentSnackbarData?.dismiss()
                fullSnackbar.showSnackbar(
                    message = msg,
                    actionLabel = if (kind == StageToastKind.SUCCESS) "✓" else null,
                    duration = SnackbarDuration.Short,
                )
            }
        } else {
            val handler = StageRuntime.toast
            if (handler != null) handler(msg, kind)
            else android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    if (!raw.contains("</html>", ignoreCase = true)) {
        val kb = String.format(java.util.Locale.US, "%.1f", raw.length / 1024.0)
        Row(Modifier.padding(vertical = 12.dp).fillMaxWidth().clip(shape).background(glassFill()).border(1.dp, glassLine(), shape).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(LuSparkles, null, Modifier.size(16.dp).breathe(), tint = Ink); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(stageTitle(raw) ?: L("جاري بناء التجربة التفاعلية الحية...", "Building the live interactive experience..."), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(L("يُجهّز ناجي البيئة التفاعلية ($kb KB)", "Naje is preparing the stage ($kb KB)"), color = Muted, fontSize = 11.sp) }
            Box(Modifier.width(64.dp).height(6.dp).clip(CircleShape).background(if (IsDark) Color(0x1AFFFFFF) else Color(0xCCE4E4E7))) {
                val x by rememberInfiniteTransition(label = "sh").animateFloat(-1f, 2f, infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing)), label = "x")
                Box(Modifier.fillMaxHeight().width(32.dp).graphicsLayer { translationX = x * 32.dp.toPx() }.clip(CircleShape).background(Ink)) }
        }
        return
    }
    if (html == null) {
        Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().clip(shape).background(glassFill()).border(1.dp, glassLine(), shape).padding(16.dp)) {
            Text(
                L("تعذّر تشغيل هذه البيئة التفاعلية لتجاوزها الحد الأقصى المسموح للحجم.", "This interactive stage is over the size limit, so it did not run."),
                color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                fontSize = 13.sp,
            )
        }
        return
    }
    @Composable fun BarBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String?, onClick: () -> Unit) =
        Row(Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, label, Modifier.size(14.dp), tint = Muted); if (label != null) { Spacer(Modifier.width(4.dp)); Text(label, color = Ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) } }
    Column(Modifier.padding(vertical = 12.dp).fillMaxWidth().clip(shape).background(glassFill()).border(1.dp, glassLine(), shape)) {
        Row(Modifier.fillMaxWidth().background(glassBar()).padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BarBtn(Icons.Outlined.Refresh, null) { StageRuntime.clearSavedState(ctx, sid); reset++ }
            BarBtn(Icons.Outlined.OpenInFull, L("تكبير", "Expand")) { full = true }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(glassLine()))
        key(reset) {
            StageWeb(
                html = html,
                hostPayload = hostPayload,
                modifier = Modifier.fillMaxWidth().height(height.dp),
                stageId = sid,
                onHeight = { height = it },
                onPreview = { previewSrc = it },
                onCloseFull = null,
                onToast = ::dispatchToast,
            )
        }
    }
    if (full) {
        val fullHtml = remember(raw, reset, full) {
            StageRuntime.page(ctx, raw, dark, rtl, atts, paletteJson, fresh = false) ?: html
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { full = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (IsDark) Color(0xEB0C0D10) else Color(0xEBF8F9FA))
                    .systemBarsPadding()
                    .onPreviewKeyEvent {
                        if (it.key == Key.Escape && it.type == KeyEventType.KeyUp) { full = false; true } else false
                    },
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().background(glassBar()).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), color = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(12.dp))
                        Row(
                            Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, if (IsDark) Color(0x1FFFFFFF) else Color(0xE6E4E4E7), RoundedCornerShape(12.dp))
                                .clickable { StageRuntime.clearSavedState(ctx, sid); reset++ }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Refresh, null, Modifier.size(14.dp), tint = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                            Spacer(Modifier.width(6.dp))
                            Text(L("إعادة ضبط", "Reset"), color = if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (IsDark) Color(0xFFF4F4F5) else Color(0xFF18181B))
                                .clickable { full = false }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.CloseFullscreen, null, Modifier.size(14.dp), tint = if (IsDark) Color(0xFF09090B) else Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(L("إغلاق", "Close"), color = if (IsDark) Color(0xFF09090B) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(glassLine()))
                    key(reset) {
                        StageWeb(
                            html = fullHtml,
                            hostPayload = hostPayload,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            stageId = sid,
                            onHeight = { },
                            onPreview = { previewSrc = it },
                            onCloseFull = { full = false },
                            onToast = ::dispatchToast,
                        )
                    }
                }
                SnackbarHost(fullSnackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
            }
        }
    }
    previewSrc?.let { src -> DeckViewer(listOf(src), 0) { previewSrc = null } }
}

/**
 * ask_user form (MASTER_PLAN §C): only the missing fields, each with a «ليش بسأل؟» hint, skippable.
 * Field types: text, number, date, chips (single), multi.
 */
@Composable fun AskForm(j: JSONObject, onAnswers: ((org.json.JSONObject) -> Unit)? = null) {
    val reply = LocalReply.current
    val fields = j.optJSONArray("fields") ?: return
    val vals = remember { mutableStateMapOf<String, String>() }
    var sent by rememberSaveable { mutableStateOf(false) }
    var why by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).tile(18.dp).padding(16.dp)) {
        val filled = (0 until fields.length()).count { i -> !vals[fields.optJSONObject(i)?.optString("id", "f$i").orEmpty()].isNullOrBlank() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(j.optString("title", L("كم تفصيلة ناقصة", "A few details")), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f).semantics { heading() })
            Text(L("$filled من ${fields.length()}", "$filled of ${fields.length()}"), color = Muted, fontSize = 12.sp)
        }
        j.optString("subtitle").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)) }
        for (i in 0 until fields.length()) { val f = fields.optJSONObject(i) ?: continue; val id = f.optString("id", "f$i")
            val label = f.optString("label"); val req = f.optBoolean("required")
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = Ink, fontSize = 13.sp)
                    if (req) Box(Modifier.padding(start = 6.dp).size(5.dp).clip(CircleShape).background(Ink.copy(alpha = .45f)))
                }
                f.optString("why").takeIf { it.isNotBlank() }?.let { w -> Text(L("ليش بسأل؟", "Why?"), color = Muted, fontSize = 11.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { why = if (why == w) null else w }.padding(6.dp, 2.dp)) } }
            f.optString("why").takeIf { it.isNotBlank() && why == it }?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)) }
            Spacer(Modifier.height(6.dp))
            val opts = f.optJSONArray("options")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty()
            when (f.optString("type", "text")) {
                "chips", "select", "multi" -> { val multi = f.optString("type") == "multi"; val cur = vals[id].orEmpty().split("، ").filter { it.isNotBlank() }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { opts.forEach { o -> val on = o in cur
                        Text(o, color = Ink, fontSize = 13.sp, modifier = Modifier.option(on, 12.dp).clickable(enabled = !sent) {
                            vals[id] = if (multi) (if (on) cur - o else cur + o).joinToString("، ") else if (on) "" else o }.padding(12.dp, 8.dp)) } } }
                else -> OutlinedTextField(vals[id].orEmpty(), { vals[id] = it }, Modifier.fillMaxWidth(), enabled = !sent, singleLine = f.optString("type") != "long",
                    placeholder = { Text(f.optString("placeholder", if (f.optString("type") == "date") L("مثلًا: ٢٠٢٢ – ٢٠٢٤", "e.g. 2022 – 2024") else ""), color = Muted, fontSize = 13.sp) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = if (f.optString("type") == "number") androidx.compose.ui.text.input.KeyboardType.Number else androidx.compose.ui.text.input.KeyboardType.Text))
            } }
        val missing = (0 until fields.length()).mapNotNull { fields.optJSONObject(it) }.any { it.optBoolean("required") && vals[it.optString("id")].isNullOrBlank() }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (sent) Row(verticalAlignment = Alignment.CenterVertically) { DrawnCheck(true, Ink, 18.dp); Spacer(Modifier.width(6.dp)); Text(L("انبعتت الإجابات", "Answers sent"), color = Muted, fontSize = 13.sp) }
            else { Button({ sent = true
                    val answers = org.json.JSONObject(); for (i in 0 until fields.length()) { val f = fields.optJSONObject(i) ?: continue; val id = f.optString("id", "f$i"); val v = vals[id].orEmpty(); if (v.isNotBlank()) answers.put(id, v) }
                    if (onAnswers != null) onAnswers(answers)
                    else reply(buildString { append(j.optString("title")).append('\n')
                        for (i in 0 until fields.length()) { val f = fields.optJSONObject(i) ?: continue; val v = vals[f.optString("id", "f$i")].orEmpty(); if (v.isNotBlank()) append("• ").append(f.optString("label")).append(": ").append(v).append('\n') } }.trim()) },
                    enabled = !missing, colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) { Text(L("أرسل", "Send")) }
                Spacer(Modifier.width(8.dp))
                if (j.optBoolean("skippable", true)) TextButton({ sent = true; if (onAnswers != null) onAnswers(org.json.JSONObject()) else reply(L("تخطّيت الأسئلة، كمّل باللي عندك.", "Skipped — continue with what you have.")) }) { Text(L("تخطَّ", "Skip"), color = Muted) } }
        }
    }
}

/** Learn with NAJE quiz: one question at a time, the right answer explains itself, a score at the end. */
@Composable fun QuizCard(j: JSONObject) {
    val qs = j.optJSONArray("questions") ?: return; val reply = LocalReply.current; val view = rememberView()
    var i by rememberSaveable { mutableIntStateOf(0) }; var pick by rememberSaveable { mutableIntStateOf(-1) }; var score by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).tile(18.dp).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(j.optString("title", L("اختبر نفسك", "Quick quiz")), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f).semantics { heading() })
            Text("${minOf(i + 1, qs.length())}/${qs.length()}", color = Muted, fontSize = 12.sp) }
        LinearProgressIndicator({ (i + if (pick >= 0) 1 else 0).toFloat() / qs.length() }, Modifier.fillMaxWidth().padding(vertical = 10.dp).height(3.dp).clip(CircleShape), color = Accent, trackColor = Field, drawStopIndicator = {})
        if (i >= qs.length()) {
            Text(L("النتيجة: $score من ${qs.length()}", "Score: $score of ${qs.length()}"), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            TextButton({ reply(L("خلّصت الاختبار ($score/${qs.length()}). راجع معي الأسئلة اللي غلطت فيها.", "Finished the quiz ($score/${qs.length()}). Go over the ones I missed.")) }) { Text(L("راجع أخطائي", "Review my mistakes")) }
            return@Column }
        val q = qs.optJSONObject(i) ?: return@Column; val ans = q.optInt("answer", 0); val opts = q.optJSONArray("options")
        Text(q.optString("q"), color = Ink, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(10.dp))
        for (k in 0 until (opts?.length() ?: 0)) { val right = k == ans; val chosen = k == pick
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).option(chosen || (pick >= 0 && right), 12.dp, accent = if (pick >= 0 && right) Accent else null).clickable(enabled = pick < 0) {
                pick = k; if (right) { score++; Haptic.confirm(view) } else Haptic.reject(view) }.padding(14.dp, 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(opts!!.optString(k), color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (pick >= 0 && right) DrawnCheck(true, Accent, 16.dp) } }
        if (pick >= 0) { q.optString("why").takeIf { it.isNotBlank() }?.let { Text(L("اشرح: ", "Why: ") + it, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp)) }
            TextButton({ i++; pick = -1 }, Modifier.align(Alignment.End)) { Text(if (i + 1 < qs.length()) L("التالي", "Next") else L("النتيجة", "Result")) } }
    }
}

/** Flashcards: tap to flip (a real 3D turn, snapped when reduce-motion is on), swipe-free next/prev. */
@Composable fun FlashCards(j: JSONObject) {
    val cs = j.optJSONArray("cards") ?: return; if (cs.length() == 0) return
    var i by rememberSaveable { mutableIntStateOf(0) }; var back by remember(i) { mutableStateOf(false) }
    var known by rememberSaveable { mutableIntStateOf(0) }; var unknown by rememberSaveable { mutableIntStateOf(0) }
    val calm = reducedMotion()
    val rot by animateFloatAsState(if (back) 180f else 0f, if (calm) snap() else tween(280, easing = FastOutSlowInEasing), label = "flip")
    val c = cs.optJSONObject(i) ?: return
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 150.dp).graphicsLayer { rotationY = rot; cameraDistance = 14 * density }.tile(18.dp).clickable { back = !back }.padding(20.dp), contentAlignment = Alignment.Center) {
            Text(if (rot <= 90f) c.optString("front") else c.optString("back"), color = Ink, fontSize = if (rot <= 90f) 18.sp else 15.sp, lineHeight = 24.sp,
                fontWeight = if (rot <= 90f) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.graphicsLayer { rotationY = if (rot > 90f) 180f else 0f }) }
        // DETAILS #255 — عرفتها / ما عرفتها after the flip
        if (back) Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ known++; if (i < cs.length() - 1) { i++; back = false } else back = false }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text(L("عرفتها", "Knew it")) }
            OutlinedButton({ unknown++; if (i < cs.length() - 1) { i++; back = false } else back = false }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text(L("ما عرفتها", "Missed it")) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(j.optString("title") + if (known + unknown > 0) L(" · ✓$known · ✗$unknown", " · ✓$known · ✗$unknown") else "", color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            TextButton({ if (i > 0) { i--; back = false } }, enabled = i > 0) { Text(L("السابقة", "Prev")) }
            Text("${i + 1}/${cs.length()}", color = Muted, fontSize = 12.sp)
            TextButton({ if (i < cs.length() - 1) { i++; back = false } }, enabled = i < cs.length() - 1) { Text(L("التالية", "Next")) } }
    }
}

/** Shown to the text model only (not in the bubble). The model decides when a visual is clearer than prose. */
object ReplyShape {
    const val HINT = """Reply shape — you decide. A short direct answer stays prose. Default is one fenced block; two or three only for an interactive lesson the user asked for, each separated by a line of prose, never back to back. No markdown inside a JSON fence. Never invent image URLs or links. No raw JSON outside a fence.
Missing details:
```naje-form
{"title":"...","fields":[{"id":"f1","label":"...","type":"chips","required":true,"why":"...","options":["...","..."]}]}
```
type is text, long, number, date, chips, or multi.
One decision:
```naje-poll
{"question":"...","options":["...","..."]}
```
Two or three questions:
```naje-clarify
1. السؤال
- خيار
- خيار
```
Parts, a comparison, or a system — do not wait for the word خريطة:
```naje-map
{"title":"...","root":{"title":"...","text":"..."},"nodes":[{"title":"...","text":"...","icon":"layers"}],"result":{"title":"...","text":"..."}}
```
icon is one of link, handshake, cloud, palette, spark, book, shield, globe, image, star, users, zap, code, tick, search, key, layers, user, agent, server, repo, light, target.
```naje-points
{"title":"...","items":[{"n":"1","icon":"handshake","title":"...","text":"..."}]}
```
```naje-steps
عنوان: ...
الخطوة | ماذا يحدث
```
```naje-architecture
عنوان: ...
الطبقة | دورها
```
```naje-decisions
عنوان: ...
القرار | السبب
```
```naje-choose
{"title":"...","button":"...","questions":[{"q":"...","options":["..."],"pick":0}]}
```
```naje-split
{"items":[{"n":"1","title":"...","text":"..."}]}
```
Only from material the user already gave:
```naje-quiz
{"title":"...","questions":[{"q":"...","options":["...","..."],"answer":0,"why":"..."}]}
```
```naje-cards
{"title":"...","cards":[{"front":"...","back":"..."}]}
```
A real place on earth, never a concept:
```naje-geo
{"title":"...","center":[31.9,35.2],"zoom":12,"markers":[{"lat":31.9,"lng":35.2,"title":"...","text":"..."}]}
```
```naje-doc
{"label":"...","title":"...","body":"markdown"}
```
Text the user will paste somewhere else (ad copy, caption, post, message, email body, bio, slogan, a rewrite or edit of their text): one naje-copy fence per variant, the body is exactly the text to paste, no markdown, no commentary inside; explanations and chat stay prose outside the fence. Never for a normal answer, explanation, list or code.
```naje-copy
the exact text
```
```naje-sources
{"items":[{"name":"...","url":"https://..."}]}
```
naje-assessment only when they asked to analyze their personality.
A live page or a simulation, only when the blocks above cannot show it:
```naje-stage
<!doctype html>
<html><head><meta charset="utf-8"></head><body>...</body></html>
```
Inline CSS and JS only. No remote scripts, no fetch, no frames, no parent page. https images only. End with </html>. Stay under 40KB. Do not use it for a static explanation."""
}

private fun blockIcon(name: String) = when (name.trim().lowercase()) {
    "user" -> Icons.Outlined.Person
    "agent" -> Icons.Outlined.SmartToy
    "server" -> Icons.Outlined.Dns
    "repo" -> Icons.Outlined.Folder
    "check", "tick" -> Icons.Outlined.CheckCircle
    "key" -> Icons.Outlined.Key
    "layers" -> Icons.Outlined.Layers
    "search" -> Icons.Outlined.Search
    "link", "chain" -> Icons.Outlined.Link
    "handshake", "partner" -> Icons.Outlined.Handshake
    "cloud" -> Icons.Outlined.Cloud
    "palette", "color" -> Icons.Outlined.Palette
    "spark" -> Icons.Outlined.AutoAwesome
    "book" -> Icons.Outlined.MenuBook
    "shield" -> Icons.Outlined.Shield
    "globe", "web" -> Icons.Outlined.Public
    "image", "photo" -> Icons.Outlined.Image
    "star" -> Icons.Outlined.Star
    "users", "team" -> Icons.Outlined.Group
    "zap", "bolt" -> Icons.Outlined.Bolt
    "code" -> Icons.Outlined.Code
    "light", "idea" -> Icons.Outlined.Lightbulb
    "target" -> Icons.Outlined.TrackChanges
    else -> Icons.Outlined.Layers
}

private fun hexOrNull(raw: String): Color? {
    val s = raw.trim()
    if (!Regex("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$").matches(s)) return null
    return runCatching { Color(android.graphics.Color.parseColor(s)) }.getOrNull()
}

private val SoftCard @Composable get() = if (IsDark) Field else Color(0xFFF6F6F6)
private val SoftTile @Composable get() = if (IsDark) Field else Color(0xFFF2F2F2)

@Composable private fun IconTile(name: String, modifier: Modifier = Modifier) =
    Box(modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(SoftTile), contentAlignment = Alignment.Center) {
        Icon(blockIcon(name), null, tint = Ink, modifier = Modifier.size(28.dp))
    }

@Composable private fun ConceptNode(s: JSONObject, idx: Int, blockTitle: String?, mapDomain: String, modifier: Modifier) {
    val swatch = hexOrNull(s.optString("swatch").ifBlank { s.optString("color") })
    val chip = s.optString("label").ifBlank { s.optString("swatch").takeIf { hexOrNull(it) != null }.orEmpty() }
    val title = s.optString("title")
    val text = s.optString("text")
    val expIcon = s.optString("icon").takeIf { it.isNotBlank() && it != "layers" }
    val iconKey = resolveItemSemanticIcon(explicitIcon = expIcon, domain = mapDomain, title = title, body = text)
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(16.dp)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (swatch != null) Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(12.dp)).background(swatch).border(1.dp, Line, RoundedCornerShape(12.dp)))
        else Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(12.dp)).background(SoftCard), contentAlignment = Alignment.Center) {
            NajeSmartIconOrThumb(
                title = title,
                body = text,
                blockTitle = blockTitle,
                domain = mapDomain,
                explicitIcon = s.optString("icon").takeIf { it.isNotBlank() },
                explicitFig = s.optString("fig").takeIf { it.isNotBlank() },
                explicitVisual = s.optString("visualMode").ifBlank { s.optString("visual") }.takeIf { it.isNotBlank() },
                initialSrc = s.optString("src").takeIf { it.isNotBlank() },
                initialSource = s.optString("source").takeIf { it.isNotBlank() },
                initialCredit = s.optString("credit").takeIf { it.isNotBlank() },
                stepNumber = idx + 1,
                iconKey = iconKey,
                thumbSizeDp = 64.dp,
                iconBoxModifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(SoftTile),
                iconSizeDp = 28.dp,
            )
        }
        Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        if (chip.isNotBlank()) Text(chip, color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp)).background(SoftTile).padding(horizontal = 8.dp, vertical = 2.dp))
        text.takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
    }
}

/** Concept map: title, root card, arrow, two columns, then the line that ties them. */
@Composable fun FlowMap(j: JSONObject) {
    val nodes = j.optJSONArray("nodes") ?: j.optJSONArray("cards") ?: j.optJSONArray("steps") ?: org.json.JSONArray()
    val root = j.optJSONObject("root")?.takeIf { it.optString("title").isNotBlank() || it.optString("text").isNotBlank() }
    val result = j.optJSONObject("result")?.takeIf { it.optString("title").isNotBlank() || it.optString("text").isNotBlank() }
    val mapTitle = j.optString("title").takeIf { it.isNotBlank() } ?: root?.optString("title")?.takeIf { it.isNotBlank() }
    val mapDomain = remember(j) {
        val sb = StringBuilder(j.optString("title")).append(' ').append(root?.optString("title").orEmpty()).append(' ').append(root?.optString("text").orEmpty())
        for (i in 0 until nodes.length()) { val n = nodes.optJSONObject(i) ?: continue; sb.append(' ').append(n.optString("title")).append(' ').append(n.optString("text")) }
        sb.append(' ').append(result?.optString("title").orEmpty())
        classifyBlockDomain(sb.toString())
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        j.optString("title").takeIf { it.isNotBlank() }?.let { Text(it, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 12.dp).semantics { heading() }) }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(22.dp)).padding(12.dp)) {
            if (root != null) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SoftCard).padding(horizontal = 16.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(root.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, textAlign = TextAlign.Center)
                    root.optString("text").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
                }
                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = Muted, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 4.dp).size(22.dp))
            }
            val rows = (nodes.length() + 1) / 2
            for (r in 0 until rows) {
                if (r > 0) Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (c in 0..1) {
                        val i = r * 2 + c
                        if (i < nodes.length()) ConceptNode(nodes.optJSONObject(i) ?: JSONObject(), i, mapTitle, mapDomain, Modifier.weight(1f))
                        else Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (result != null) Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).background(SoftCard).padding(horizontal = 16.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(result.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = TextAlign.Center)
                result.optString("text").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
            }
        }
    }
}

/** A real place. Opens the system map; this is not the concept map. */
@Composable fun PlaceCard(j: JSONObject) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val markers = j.optJSONArray("markers")
    val center = j.optJSONArray("center")
    val lat = center?.optDouble(0) ?: markers?.optJSONObject(0)?.optDouble("lat") ?: Double.NaN
    val lng = center?.optDouble(1) ?: markers?.optJSONObject(0)?.optDouble("lng") ?: Double.NaN
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(16.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(16.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(j.optString("icon", "globe"), Modifier)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(j.optString("title").ifBlank { L("المكان", "Place") }, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                if (markers != null) for (i in 0 until markers.length()) {
                    val m = markers.optJSONObject(i) ?: continue
                    Text(m.optString("title").ifBlank { m.optString("text") }, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        if (!lat.isNaN() && !lng.isNaN()) TextButton({
            val uri = android.net.Uri.parse("geo:$lat,$lng?q=$lat,$lng")
            runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }
        }) { Text(L("افتح الخريطة", "Open map")) }
    }
}

/** Radio questions with one confirm button. The suggested option starts filled; the user can move it. */
@Composable fun ChooseCard(j: JSONObject) {
    val qs = j.optJSONArray("questions") ?: return
    val reply = LocalReply.current
    val picks = remember { mutableStateMapOf<Int, Int>().apply { for (i in 0 until qs.length()) qs.optJSONObject(i)?.takeIf { it.has("pick") }?.let { this[i] = it.optInt("pick") } } }
    var sent by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(16.dp)).padding(16.dp)) {
        j.optString("title").takeIf { it.isNotBlank() }?.let { Text(it, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp).semantics { heading() }) }
        for (i in 0 until qs.length()) {
            val q = qs.optJSONObject(i) ?: continue
            val opts = q.optJSONArray("options") ?: continue
            if (i > 0) NajeDivider(Modifier.padding(vertical = 10.dp))
            Text("${i + 1}. ${q.optString("q")}", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp)
            for (k in 0 until opts.length()) {
                val on = picks[i] == k
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = !sent) { picks[i] = k }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(opts.optString(k), color = Ink, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f).padding(end = 12.dp))
                    Box(Modifier.size(22.dp).border(1.5.dp, if (on) Ink else Line, CircleShape), contentAlignment = Alignment.Center) {
                        if (on) Box(Modifier.size(12.dp).clip(CircleShape).background(Ink))
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (sent) Text(L("انبعت الاختيار", "Choice sent"), color = Muted, fontSize = 13.sp)
        else Button({
            sent = true
            reply(buildString {
                append(j.optString("title")).append('\n')
                for (i in 0 until qs.length()) {
                    val q = qs.optJSONObject(i) ?: continue
                    val opts = q.optJSONArray("options") ?: continue
                    val k = picks[i] ?: continue
                    append("${i + 1}. ").append(q.optString("q")).append('\n').append(opts.optString(k)).append('\n')
                }
            }.trim())
        }, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper), enabled = (0 until qs.length()).all { picks[it] != null }) {
            Text(j.optString("button").ifBlank { L("كمّل", "Continue") })
        }
    }
}

/** Numbered steps. A real image sits beside the text and opens full screen. */
@Composable fun SplitSteps(j: JSONObject) {
    val items = j.optJSONArray("items") ?: return
    var zoom by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            val url = it.optString("image").takeIf { u -> u.startsWith("http") }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                if (url != null) AsyncImage(url, it.optString("title"), Modifier.padding(end = 10.dp).size(72.dp).clip(RoundedCornerShape(14.dp)).background(Field).border(1.dp, Line, RoundedCornerShape(14.dp)).clickable { zoom = url }, contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f)) {
                    val n = it.optString("n").ifBlank { "${i + 1}" }
                    Text("$n. ${it.optString("title")}", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp)
                    it.optString("text").takeIf { t -> t.isNotBlank() }?.let { t -> Text(t, color = Ink, fontSize = 14.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 4.dp)) }
                }
            }
        }
    }
    zoom?.let { u -> DeckViewer(listOf(u), 0) { zoom = null } }
}


/** naje-copy: the deliverable text as a card with نسخ / مشاركة. Long-press opens it full screen. Body is the exact text; an optional first line "# label" names the variant. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun CopyCard(body: String) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var full by remember { mutableStateOf(false) }
    val raw = body.trim('\n', '\r')
    val first = raw.lineSequence().firstOrNull().orEmpty()
    val label = if (first.startsWith("# ")) first.removePrefix("# ").trim() else ""
    val text = (if (label.isNotEmpty()) raw.substringAfter('\n', "") else raw).trim()
    fun copy() {
        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("naje", text))
        android.widget.Toast.makeText(ctx, L("انتسخ", "Copied"), android.widget.Toast.LENGTH_SHORT).show()
    }
    fun share() { runCatching { ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), null)) } }
    @Composable fun actions() {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).background(Ink).clickable { copy() }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ContentCopy, null, tint = Paper, modifier = Modifier.size(16.dp)); Text(L("نسخ", "Copy"), color = Paper, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp)) }
            Row(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Line, RoundedCornerShape(12.dp)).clickable { share() }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Share, null, tint = Ink, modifier = Modifier.size(16.dp)); Text(L("مشاركة", "Share"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp)) }
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(16.dp))
        .combinedClickable(onClick = {}, onLongClick = { full = true }).padding(16.dp)) {
        Text(label.ifBlank { L("نص جاهز للنسخ", "Ready to copy") }, color = Muted, fontSize = 12.sp)
        Text(text, color = Ink, fontSize = 16.sp, lineHeight = 26.sp, maxLines = 12, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        actions()
    }
    if (full) androidx.compose.ui.window.Dialog({ full = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Paper)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ full = false }) { Icon(Icons.Outlined.Close, L("إغلاق", "Close"), tint = Ink) }
                Text(label.ifBlank { L("نص جاهز للنسخ", "Ready to copy") }, color = Muted, fontSize = 13.sp)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                androidx.compose.foundation.text.selection.SelectionContainer { Text(text, color = Ink, fontSize = 19.sp, lineHeight = 32.sp) }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) { actions() }
        }
    }
}

/** A document card. Tap opens the writing; it is not dumped into the thread. */
@Composable fun DocCard(j: JSONObject) {
    var open by remember { mutableStateOf(false) }
    val title = j.optString("title").ifBlank { L("مستند", "Document") }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(16.dp)).clickable { open = true }.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Article, null, tint = Muted, modifier = Modifier.size(16.dp))
            Text(j.optString("label").ifBlank { L("الكتابة", "Writing") }, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp).weight(1f))
        }
        Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
        j.optString("body").lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() && !it.startsWith("#") }?.let {
            Text(it.take(140), color = Muted, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        }
    }
    if (open) androidx.compose.ui.window.Dialog({ open = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Paper)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ open = false }) { Icon(Icons.Outlined.Close, L("إغلاق", "Close"), tint = Ink) }
                Text(j.optString("label").ifBlank { L("الكتابة", "Writing") }, color = Muted, fontSize = 13.sp)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 30.sp, modifier = Modifier.padding(bottom = 12.dp))
                RichText(j.optString("body"))
            }
        }
    }
}

/** Numbered sections with a large side icon tile or smart resolved photo. */
@Composable fun PointList(j: JSONObject) {
    val items = j.optJSONArray("items") ?: return
    val blockTitle = j.optString("title").takeIf { it.isNotBlank() }
    val pointsDomain = remember(j) {
        val sb = StringBuilder(blockTitle.orEmpty())
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            sb.append(' ').append(it.optString("title")).append(' ').append(it.optString("text"))
        }
        classifyBlockDomain(sb.toString())
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        blockTitle?.let { Text(it, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.padding(bottom = 2.dp).semantics { heading() }) }
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
            val title = it.optString("title")
            val text = it.optString("text")
            val n = it.optString("n")
            val resolvedIcon = resolveItemSemanticIcon(
                explicitIcon = it.optString("icon").takeIf { s -> s.isNotBlank() },
                domain = pointsDomain,
                title = title,
                body = text,
                fallbackToNumber = pointsDomain == "general",
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
                NajeSmartIconOrThumb(
                    title = title,
                    body = text,
                    blockTitle = blockTitle,
                    domain = pointsDomain,
                    explicitIcon = it.optString("icon").takeIf { s -> s.isNotBlank() },
                    explicitFig = it.optString("fig").takeIf { s -> s.isNotBlank() },
                    explicitVisual = it.optString("visualMode").ifBlank { it.optString("visual") }.takeIf { s -> s.isNotBlank() },
                    initialSrc = it.optString("src").takeIf { s -> s.isNotBlank() },
                    initialSource = it.optString("source").takeIf { s -> s.isNotBlank() },
                    initialCredit = it.optString("credit").takeIf { s -> s.isNotBlank() },
                    stepNumber = n.toIntOrNull() ?: (i + 1),
                    iconKey = resolvedIcon,
                    thumbSizeDp = 64.dp,
                    iconBoxModifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(SoftTile),
                    iconSizeDp = 28.dp,
                )
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text((if (n.isNotBlank()) "$n. " else "") + title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp)
                    text.takeIf { t -> t.isNotBlank() }?.let { t -> Text(t, color = Ink, fontSize = 15.sp, lineHeight = 24.sp, modifier = Modifier.padding(top = 6.dp)) }
                }
            }
        }
    }
}

@Composable fun SourceRow(j: JSONObject) {
    val items = j.optJSONArray("items") ?: return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(L("المصادر", "Sources"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until items.length()) {
                val it = items.optJSONObject(i) ?: continue
                val url = it.optString("url")
                Text(it.optString("name").ifBlank { url }, color = Ink, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(12.dp)).clickable {
                    if (url.startsWith("http")) runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
    }
}

/** Review sheet for the interactive blocks (screenshots only). */
@Composable fun BlocksPreview() = Column(Modifier.fillMaxSize().background(Paper).verticalScrollCompat().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    AskForm(JSONObject("""{"title":"${L("كم تفصيلة ناقصة لسيرتك","A few details for your CV")}","subtitle":"${L("بس اللي ما لقيته بالملف","Only what wasn't in your file")}","fields":[
      {"id":"role","label":"${L("الوظيفة المستهدفة","Target role")}","type":"chips","options":["${L("مصمم منتجات","Product designer")}","${L("مهندس برمجيات","Software engineer")}","${L("مدير مشاريع","Project manager")}"],"required":true,"why":"${L("عشان أرتب الخبرات حسب الأهم للوظيفة","So I can order your experience for this role")}"},
      {"id":"dates","label":"${L("مدة العمل في Qelva","Dates at Qelva")}","type":"date","why":"${L("السِّيَر بدون تواريخ بتخسر نقاط ATS","CVs without dates lose ATS points")}"},
      {"id":"win","label":"${L("إنجاز بالأرقام","A win with numbers")}","type":"text","placeholder":"${L("مثلًا: قللت وقت التسليم ٣٠٪","e.g. cut delivery time 30%")}"}]}"""))
    QuizCard(JSONObject("""{"title":"${L("اختبر نفسك: التمثيل الضوئي","Quiz: photosynthesis")}","questions":[{"q":"${L("وين بصير التمثيل الضوئي في الخلية؟","Where does photosynthesis happen in the cell?")}","options":["${L("الميتوكوندريا","Mitochondria")}","${L("البلاستيدات الخضراء","Chloroplasts")}","${L("النواة","Nucleus")}"],"answer":1,"why":"${L("الكلوروفيل موجود في البلاستيدات الخضراء.","Chlorophyll lives in chloroplasts.")}"}]}"""))
    FlashCards(JSONObject("""{"title":"${L("بطاقات: الفصل ٣","Cards: chapter 3")}","cards":[{"front":"${L("ما هو الكلوروفيل؟","What is chlorophyll?")}","back":"${L("صبغة خضراء تمتص الضوء الأحمر والأزرق.","A green pigment that absorbs red and blue light.")}"},{"front":"CO₂","back":"${L("ثاني أكسيد الكربون","Carbon dioxide")}"}]}"""))
}

@Composable private fun Modifier.verticalScrollCompat() = this.then(Modifier.verticalScroll(rememberScrollState()))
