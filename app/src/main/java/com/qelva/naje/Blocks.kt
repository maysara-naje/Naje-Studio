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
import androidx.compose.material.icons.outlined.*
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

/** Fenced interactive blocks inside a reply (1:1 parity with website Chat.tsx). Returns false when the fence is not one of ours (render as code). */
@Composable fun NajeBlock(lang: String, body: String, live: Boolean = false): Boolean {
    val norm = lang.trim().lowercase()
    if (norm == "naje-stage") { StageCard(body); return true }
    when (norm) {
        "naje-steps", "visual-steps" -> {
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
        "naje-architecture", "architecture", "flowchart" -> {
            val parsed = remember(body) { parseArchitectureBlock(body) }
            if (parsed == null) {
                if (live) { NajeWidgetStreamingSkeleton(L("جاري بناء مخطط الهيكلة...", "Building architecture flow...")); return true }
                return false
            }
            NajeArchitectureFlowCard(parsed)
            return true
        }
        "naje-decisions", "decisions" -> {
            val parsed = remember(body) { parseDecisionsBlock(body) }
            if (parsed == null) {
                if (live) { NajeWidgetStreamingSkeleton(L("جاري تجهيز النقاط الحاسمة...", "Preparing key decisions...")); return true }
                return false
            }
            NajeEngineeringDecisionsCard(heading = parsed.heading, items = parsed.items, live = live)
            return true
        }
        "naje-writing", "writing" -> {
            val data = remember(body) { parseWritingBlock(body) }
            if (data != null) {
                NajeWritingReplyCard(data)
                return true
            }
            if (live) {
                NajeWidgetStreamingSkeleton(L("جاري تجهيز بطاقة الكتابة...", "Preparing the writing card..."))
                return true
            }
            return false
        }
        "naje-doc", "naje-canvas", "prompt-doc" -> {
            val trimmed = body.trim()
            val j = remember(body) { if (trimmed.startsWith("{")) parseLooseJson(body) else null }
            if (j != null) {
                val label = j.optString("label").ifBlank { L("الكتابة", "Writing") }
                val title = j.optString("title").takeIf { it.isNotBlank() }
                val subtitle = j.optString("subtitle").takeIf { it.isNotBlank() }
                val docBody = j.optString("body").ifBlank { j.optString("content") }.ifBlank { j.optString("text") }
                NajeWritingCanvasCard(label = label, title = title, subtitle = subtitle, content = docBody)
                return true
            }
            if (trimmed.startsWith("{") && live) {
                NajeWidgetStreamingSkeleton(L("جاري تجهيز البطاقة...", "Preparing writing card..."))
                return true
            }
            val lines = trimmed.lines()
            var title: String? = null; var subtitle: String? = null; var start = 0
            if (lines.firstOrNull()?.startsWith("# ") == true) {
                title = lines[0].removePrefix("# ").trim(); start = 1
                if (lines.getOrNull(1)?.startsWith("## ") == true) { subtitle = lines[1].removePrefix("## ").trim(); start = 2 }
            }
            val docBody = lines.drop(start).joinToString("\n").trim()
            if (docBody.isBlank() && title == null) {
                if (live) { NajeWidgetStreamingSkeleton(L("جاري تجهيز البطاقة...", "Preparing writing card...")); return true }
                return false
            }
            NajeWritingCanvasCard(label = L("الكتابة", "Writing"), title = title, subtitle = subtitle, content = docBody)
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
        "naje-compare", "compare" -> {
            NajeCompareWidget(raw = body, live = live)
            return true
        }
        "naje-metrics", "metrics" -> {
            NajeMetricsWidget(raw = body, live = live)
            return true
        }
        "naje-gallery", "naje-figures", "gallery" -> {
            NajeGalleryWidget(raw = body, live = live)
            return true
        }
        "naje-details", "naje-deep", "details" -> {
            NajeDetailsWidget(raw = body, live = live)
            return true
        }
        "naje-diagram", "diagram", "naje-svg" -> {
            NajeDiagramBlock(raw = body, live = live)
            return true
        }
        "svg" -> {
            if (sanitizeSvgMarkup(body) == null && !live) return false
            NajeDiagramBlock(raw = body, live = live)
            return true
        }
        "naje-poll", "poll", "naje-choice", "interactive-choice" -> {
            val reply = LocalReply.current
            NajeInteractivePollBlock(raw = body, live = live, onSelectOption = reply)
            return true
        }
        "naje-assessment", "assessment", "interactive-assessment" -> {
            val reply = LocalReply.current
            NajeAssessmentBlock(raw = body, live = live, onSubmitAnswers = reply)
            return true
        }
        "naje-clarify", "clarification" -> {
            val reply = LocalReply.current
            NajeClarificationFenceBlock(raw = body, live = live, onSubmitPlan = reply)
            return true
        }
        "naje-timeline", "timeline" -> {
            NajeTimelineWidget(raw = body, live = live)
            return true
        }
        "naje-skill-work" -> {
            val j = remember(body) { parseLooseJson(body) }
            if (j == null) {
                if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز المهمة...", "Preparing task..."))
                return live
            }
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
    if (norm in SITE_FENCES) return SiteBlock(norm, body)   // fallback for any remaining site fence
    if (norm !in setOf("naje-quiz", "naje-cards", "naje-map", "naje-geo", "naje-choose", "naje-split", "naje-points")) {
        if (norm == "naje-copy") { CopyCard(body); return true }
        // Unknown interactive block type (newer than this app): never show raw JSON — show its text.
        if (norm.startsWith("naje-") || norm.startsWith("interactive-")) { if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز المكون التفاعلي...", "Preparing interactive widget...")) else BlockPlainFallback(body); return true }
        return false
    }
    val j = remember(body) { parseLooseJson(body) }
    if (j == null && !live) { BlockPlainFallback(body); return true }   // finished but malformed: readable text, not a stuck skeleton
    if (j == null) {   // still streaming: exact per-widget streaming skeleton
        val label = when (norm) {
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
    when (norm) {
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

/**
 * Strict fence-body JSON parser. Only accepts a complete JSON object and nothing else:
 * surrounding prose, code examples with braces, or trailing text must NOT be swallowed
 * (previously indexOf/lastIndexOf slicing turned "explanation + JSON + explanation" into
 * JSON-only and hid the text, or mis-settled naje-doc into the markdown path). Callers
 * already handle null as "still streaming / not JSON" (skeleton or fallback card), so a
 * null here never renders a silent gap. Tolerates one streaming artifact: trailing commas.
 */
internal fun parseLooseJson(raw: String): JSONObject? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    if (!(t.startsWith("{") && t.endsWith("}"))) return null
    runCatching { return JSONObject(t) }
    val cleaned = t.replace(Regex(",\\s*([}\\]])"), "$1")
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
 * G3-046 & G3-059: SEMANTIC ICON & DOMAIN RESOLUTION (najeSemanticIcons.tsx 1:1)
 * ============================================================================ */

private val ICON_ALIASES = mapOf(
    // Culinary & kitchen
    "flame" to "flame", "fire" to "flame", "bake" to "flame", "oven" to "flame",
    "cook" to "chef", "chef" to "chef", "chef-hat" to "chef", "kitchen" to "chef", "recipe" to "chef",
    "utensils" to "utensils", "cutlery" to "utensils", "serve" to "utensils", "food" to "utensils",
    "pizza" to "pizza",
    "wheat" to "wheat", "dough" to "wheat", "flour" to "wheat", "bread" to "wheat", "grain" to "wheat",
    "soup" to "soup", "sauce" to "soup", "bowl" to "soup",
    "coffee" to "coffee", "drink" to "coffee", "tea" to "coffee",
    "timer" to "timer", "stopwatch" to "timer",
    "clock" to "clock", "time" to "clock",
    "droplet" to "droplet", "droplets" to "droplet", "water" to "droplet", "oil" to "droplet", "liquid" to "droplet",
    "leaf" to "leaf", "herb" to "leaf", "plant" to "leaf", "nature" to "leaf", "eco" to "leaf",
    "sun" to "sun", "weather" to "sun",
    "snowflake" to "snowflake", "cold" to "snowflake", "freeze" to "snowflake",
    "moon" to "moon", "sleep" to "moon", "night" to "moon",
    "thermometer" to "thermometer", "temp" to "thermometer",
    "scale" to "scale", "weight" to "scale", "balance" to "scale", "measure" to "scale",

    // Science, Biology & Medical
    "atom" to "atom", "physics" to "atom", "energy" to "atom",
    "flask" to "flask", "chemistry" to "flask", "lab" to "flask", "experiment" to "flask",
    "microscope" to "microscope", "research" to "microscope",
    "dna" to "dna", "genetics" to "dna", "biology" to "dna", "cell" to "dna",
    "brain" to "brain", "mind" to "brain", "neuro" to "brain", "neural" to "brain",
    "heart" to "heart",
    "heart-pulse" to "heart-pulse", "pulse" to "heart-pulse", "health" to "heart-pulse",
    "medical" to "stethoscope", "stethoscope" to "stethoscope", "doctor" to "stethoscope",
    "activity" to "activity", "signal" to "activity",
    "radio" to "radio", "sensory" to "radio", "wave" to "radio",
    "zap" to "zap", "lightning" to "zap", "electric" to "zap", "fast" to "zap", "bolt" to "zap", "flash" to "zap",

    // Technology & Software
    "cpu" to "cpu", "agent" to "cpu", "bot" to "cpu", "chip" to "cpu", "processor" to "cpu", "ai" to "cpu", "model" to "cpu",
    "database" to "database", "db" to "database", "storage" to "database",
    "server" to "server", "backend" to "server", "api" to "server",
    "code" to "code", "dev" to "code",
    "terminal" to "terminal", "cli" to "terminal",
    "repo" to "repo", "git" to "repo", "folder" to "repo", "repository" to "repo",
    "branch" to "branch",
    "key" to "key", "auth" to "key", "oauth" to "key", "token" to "key",
    "shield" to "shield", "security" to "shield", "safe" to "shield",
    "lock" to "lock", "privacy" to "lock",
    "globe" to "globe", "web" to "globe", "world" to "globe", "internet" to "globe",
    "cloud" to "cloud",
    "image" to "image", "photo" to "image", "picture" to "image",
    "github" to "github-auth", "github-auth" to "github-auth",
    "repo-tree" to "repo-tree", "tree" to "repo-tree",
    "pr-diff" to "pr-diff", "diff" to "pr-diff", "pr" to "pr-diff",

    // Travel & Places
    "plane" to "plane", "flight" to "plane", "travel" to "plane", "trip" to "plane",
    "compass" to "compass", "explore" to "compass", "navigate" to "compass",
    "map-pin" to "map-pin", "pin" to "map-pin", "location" to "map-pin", "place" to "map-pin",
    "building" to "building", "hotel" to "building", "city" to "building", "office" to "building",

    // Business, Finance & Productivity
    "briefcase" to "briefcase", "work" to "briefcase", "business" to "briefcase", "job" to "briefcase",
    "wallet" to "wallet", "money" to "wallet", "budget" to "wallet", "pay" to "wallet",
    "coins" to "coins", "price" to "coins",
    "chart" to "chart", "analytics" to "chart", "data" to "chart", "stats" to "chart",
    "trend" to "trend", "growth" to "trend", "profit" to "trend",
    "graduation" to "graduation", "study" to "graduation", "education" to "graduation", "university" to "graduation",
    "book" to "book", "read" to "book", "learn" to "book", "docs" to "book",
    "pen" to "pen", "write" to "pen", "edit" to "pen", "design" to "pen",
    "file" to "file", "doc" to "file", "document" to "file",
    "light" to "light", "idea" to "light", "tip" to "light", "bulb" to "light",
    "target" to "target", "goal" to "target", "focus" to "target", "aim" to "target",
    "flag" to "flag", "milestone" to "flag", "finish" to "flag",
    "award" to "award", "badge" to "award",
    "star" to "star",
    "spark" to "spark", "sparkles" to "spark", "magic" to "spark",
    "tick" to "tick", "check" to "tick", "done" to "tick", "verify" to "tick",
    "users" to "users", "team" to "users", "community" to "users", "group" to "users",
    "user" to "user", "person" to "user", "profile" to "user",
    "handshake" to "handshake", "partner" to "handshake", "deal" to "handshake",
    "chat" to "chat", "message" to "chat", "feedback" to "chat",

    // Media, DIY, Commerce, Fitness
    "camera" to "camera",
    "video" to "film", "film" to "film",
    "music" to "music", "audio" to "music", "sound" to "music",
    "palette" to "palette", "art" to "palette", "color" to "palette", "colors" to "palette", "theme" to "palette",
    "wrench" to "wrench", "tool" to "wrench", "fix" to "wrench", "repair" to "wrench",
    "hammer" to "hammer", "build" to "hammer",
    "package" to "package", "box" to "package",
    "bag" to "bag", "shop" to "bag", "store" to "bag",
    "truck" to "truck", "delivery" to "truck", "ship" to "truck",
    "dumbbell" to "dumbbell", "workout" to "dumbbell", "fitness" to "dumbbell", "gym" to "dumbbell",
    "trophy" to "trophy", "win" to "trophy", "sport" to "trophy",
    "layers" to "layers", "step" to "layers",
    "search" to "search", "find" to "search",
    "link" to "link", "chain" to "link", "connect" to "link",
    "eye" to "eye", "view" to "eye", "watch" to "eye",
    "number" to "number",
)

internal fun resolveExplicitIcon(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val clean = raw.trim().lowercase().replace(Regex("^[^a-z0-9-]+|[^a-z0-9-]+$"), "")
    if (clean.isEmpty()) return null
    return ICON_ALIASES[clean]
}

private const val AR_WB = "(?:^|[\\s،,.;:!?()«»\"'\\-—])(?:ال|و|ب|ل|ف|ك)?"
private const val AR_WE = "(?=[\\s،,.;:!?()«»\"'\\-—]|$)"

private val DOMAIN_SIGNALS: List<Pair<String, List<Regex>>> = listOf(
    "culinary" to listOf(
        Regex("$AR_WB(?:بيتزا|عجين|عجينة|دقيق|طحين|خميرة|صلصة|طماطم|جبن|جبنة|موزاريلا|فرن|خبز|طهي|طبخ|وصفة|مقادير|ملعقة|زيت\\s+زيتون|تخمير|شواء|قلي|تتبيلة|مكونات|مقرمش|طعام|وجبة|سلطة|شوربة|كيك|معجنات|باستا|أرز|لحم|دجاج|سمك)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(pizza|dough|flour|yeast|sauce|tomato|cheese|mozzarella|oven|bake|baking|cook|cooking|recipe|ingredients|kitchen|culinary|roast|simmer|knead|slice|serve)\\b", RegexOption.IGNORE_CASE),
    ),
    "biology_med" to listOf(
        Regex("$AR_WB(?:جهاز\\s+عصبي|خلية\\s+عصبية|خلايا\\s+عصبية|سيال\\s+عصبي|حبل\\s+شوكي|دماغ|مخ|أعصاب|عصب|تشريح|فيسيولوجيا|عضلة|عضلات|غدد|قلب|شرايين|رئة|دم|مناعة|هرمون|جينات|بكتيريا|فيروس|تشخيص|علاج|طبي|مريض|دواء|مستشفى|أعضاء\\s+الحس)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(nervous\\s+system|neuron|synapse|spinal\\s+cord|brain|anatomy|physiology|organ|gland|muscle|heart|blood|immune|hormone|gene|dna|medical|clinical|patient|diagnosis)\\b", RegexOption.IGNORE_CASE),
    ),
    "ai_ml" to listOf(
        Regex("ذكاء\\s+اصطناعي|تعلم\\s+آلي|تعلم\\s+عميق|شبكات\\s+عصبية|نموذج\\s+لغوي|تدريب\\s+النموذج|استدلال|خوارزمية|بيانات\\s+التدريب|توليد\\s+النصوص|تضمين|وكلاء\\s+ذكية", RegexOption.IGNORE_CASE),
        Regex("\\b(artificial\\s+intelligence|machine\\s+learning|deep\\s+learning|neural\\s+network|transformer|llm|dataset|training|inference|embedding|fine-tun|prompt\\s+engineering|ai\\s+model)\\b", RegexOption.IGNORE_CASE),
    ),
    "software_git" to listOf(
        Regex("\\b(github|git|pull\\s+request|commit|branch|repository|repo|diff|typescript|javascript|react|node\\.js|express|docker|kubernetes|api|endpoint|backend|frontend|database|sql|deploy)\\b", RegexOption.IGNORE_CASE),
        Regex("جيت\\s*هاب|جيت\\s*هب|مستودع\\s+الكود|فرع\\s+برمجي|دمج\\s+الكود|برمجة|تطوير\\s+برمج|خادم|سيرفر|واجهة\\s+برمجية|قاعدة\\s+بيانات|كود\\s+برمجي", RegexOption.IGNORE_CASE),
    ),
    "security" to listOf(
        Regex("أمن\\s+سيبراني|تشفير|اختراق|ثغرة|جدار\\s+حماية|مصادقة|كلمة\\s+مرور|صلاحيات\\s+الوصول|توكن|حماية\\s+البيانات", RegexOption.IGNORE_CASE),
        Regex("\\b(cybersecurity|encryption|oauth|jwt|firewall|vulnerability|authentication|2fa|zero-trust|ssl|tls)\\b", RegexOption.IGNORE_CASE),
    ),
    "finance_business" to listOf(
        Regex("$AR_WB(?:ميزانية|استثمار|أرباح|عائد|تسويق|مبيعات|عملاء|خطة\\s+عمل|مشروع\\s+تجاري|تسعير|تمويل|ضريبة|محاسبة|تدفق\\s+نقدي|شركة\\s+ناشئة|ربح|رأس\\s+مال)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(budget|investment|revenue|profit|roi|marketing|sales|startup|business\\s+plan|pricing|finance|accounting|cash\\s+flow|client)\\b", RegexOption.IGNORE_CASE),
    ),
    "education_study" to listOf(
        Regex("$AR_WB(?:مذاكرة|دراسة|امتحان|اختبار|طالب|جامعة|منهج|درس|بحث\\s+علمي|تلخيص|حفظ|مراجعة|أكاديمي|شهادة)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(study|exam|student|university|curriculum|lecture|academic|flashcard|revision|memorize|homework)\\b", RegexOption.IGNORE_CASE),
    ),
    "travel_geo" to listOf(
        Regex("$AR_WB(?:سفر|رحلة|سياحة|مطار|طيران|فندق|حجز|وجهة|تأشيرة|جواز\\s+سفر|جدول\\s+سياحي|معالم|إجازة|تذكرة)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(travel|trip|flight|airport|hotel|itinerary|destination|visa|passport|vacation|tourism|landmark)\\b", RegexOption.IGNORE_CASE),
    ),
    "fitness_health" to listOf(
        Regex("$AR_WB(?:تمرين|تمارين|رياضة|لياقة|جيم|كارديو|تضخيم|تنشيف|سعرات\\s+حرارية|بروتين|نظام\\s+غذائي|جري|مشي|يوغا|تمدد|إحماء)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(workout|exercise|fitness|gym|cardio|calories|protein|diet|running|yoga|warmup|stretch)\\b", RegexOption.IGNORE_CASE),
    ),
    "science_lab" to listOf(
        Regex("$AR_WB(?:فيزياء|كيمياء|ذرة|جزيء|تفاعل\\s+كيميائي|طاقة|جاذبية|مختبر|معادلة|ضوء|موجة|إلكترون|عنصر\\s+كيميائي|تجربة\\s+علمية)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(physics|chemistry|atom|molecule|reaction|laboratory|gravity|quantum|electron|thermodynamics|optics)\\b", RegexOption.IGNORE_CASE),
    ),
    "creative_media" to listOf(
        Regex("$AR_WB(?:تصوير|فيديو|مونتاج|إخراج|تصميم\\s+جرافيك|هوية\\s+بصرية|ألوان|شعار|لوغو|رسم|صوتيات|بودكاست|موسيقى)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(photography|video|editing|cinematography|graphic\\s+design|branding|logo|typography|illustration|music|podcast)\\b", RegexOption.IGNORE_CASE),
    ),
    "crafts_diy" to listOf(
        Regex("$AR_WB(?:صيانة|إصلاح|تركيب|نجارة|سباكة|دهان|أدوات|ورشة|مفك|قياس|خشب|بناء)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(repair|maintenance|diy|woodwork|plumbing|paint|hardware|install|workshop|wrench)\\b", RegexOption.IGNORE_CASE),
    ),
    "commerce_ops" to listOf(
        Regex("$AR_WB(?:متجر\\s+إلكتروني|شحن|توصيل|مخزون|طلبية|تغليف|سلة\\s+التسوق|منتج|مستودع\\s+بضائع)$AR_WE", RegexOption.IGNORE_CASE),
        Regex("\\b(ecommerce|shipping|delivery|inventory|order|packaging|checkout|storefront)\\b", RegexOption.IGNORE_CASE),
    ),
)

/** G3-059: Exact port of `lib/najeSemanticIcons.tsx:classifyBlockDomain`. */
internal fun classifyBlockDomain(fullText: String, explicitDomain: String? = null): String {
    if (!explicitDomain.isNullOrBlank()) {
        val d = explicitDomain.lowercase().trim()
        when {
            Regex("cook|food|recipe|culinary|kitchen|pizza|طبخ|مطبخ|وصفات").containsMatchIn(d) -> return "culinary"
            Regex("bio|med|neuro|health|anatomy|أحياء|طب|عصبي").containsMatchIn(d) -> return "biology_med"
            Regex("ai|ml|neural|data|ذكاء").containsMatchIn(d) -> return "ai_ml"
            Regex("git|code|dev|software|api|web|برمج|تقن").containsMatchIn(d) -> return "software_git"
            Regex("sec|auth|أمان").containsMatchIn(d) -> return "security"
            Regex("fin|biz|market|business|مال|تجار|تسويق").containsMatchIn(d) -> return "finance_business"
            Regex("edu|study|learn|تعليم|دراس").containsMatchIn(d) -> return "education_study"
            Regex("travel|geo|trip|سفر|سياح").containsMatchIn(d) -> return "travel_geo"
            Regex("fit|sport|gym|لياق|رياض").containsMatchIn(d) -> return "fitness_health"
            Regex("sci|chem|phys|علوم|فيزياء|كيمياء").containsMatchIn(d) -> return "science_lab"
            Regex("art|design|media|photo|تصميم|إعلام").containsMatchIn(d) -> return "creative_media"
            Regex("diy|craft|fix|صيان").containsMatchIn(d) -> return "crafts_diy"
            Regex("shop|store|commerce|تجارة\\s*إلكترون").containsMatchIn(d) -> return "commerce_ops"
        }
    }

    var bestDomain = "general"
    var bestScore = 0
    for ((domain, patterns) in DOMAIN_SIGNALS) {
        var score = 0
        for (pat in patterns) {
            score += pat.findAll(fullText).count()
        }
        if (score >= 2 && score > bestScore) {
            bestScore = score
            bestDomain = domain
        }
    }
    return bestDomain
}

/** G3-059: Exact port of `lib/najeSemanticIcons.tsx:resolveItemSemanticIcon`. */
internal fun resolveItemSemanticIcon(
    explicitIcon: String? = null,
    domain: String = "general",
    title: String = "",
    body: String? = null,
    allowGitCards: Boolean = false,
    fallbackToNumber: Boolean = false,
): String {
    resolveExplicitIcon(explicitIcon)?.let { return it }

    val rawTitle = title.lowercase()
    val rawFull = "$title ${body.orEmpty()}".lowercase()

    fun matchFirst(rules: List<Pair<Regex, String>>): String? {
        for ((pat, key) in rules) if (pat.containsMatchIn(rawTitle)) return key
        for ((pat, key) in rules) if (pat.containsMatchIn(rawFull)) return key
        return null
    }

    // 1. Explicit Git/Repo step visuals ONLY when in software_git domain and explicitly Git/Repo/PR
    if (allowGitCards && domain == "software_git") {
        val isGit = Regex("\\b(github|git|pull request|commit|branch|repository|repo|diff|pr)\\b|مستودع|جيت\\s*هاب|فرع\\s+برمجي|دمج\\s+الكود", RegexOption.IGNORE_CASE).containsMatchIn(rawFull)
        if (isGit) {
            if (Regex("مصادقة|oauth|تسجيل الدخول|ربط\\s+حساب|صلاحيات", RegexOption.IGNORE_CASE).containsMatchIn(rawFull)) return "github-auth"
            if (Regex("شجرة|ملفات|قراءة|بنية\\s+المشروع|repository|tree", RegexOption.IGNORE_CASE).containsMatchIn(rawFull)) return "repo-tree"
            if (Regex("تعديل|diff|commit|pull request|فرع|دمج|patch", RegexOption.IGNORE_CASE).containsMatchIn(rawFull)) return "pr-diff"
        }
    }

    // 2. Domain-scoped semantic matching (title priority)
    when (domain) {
        "culinary" -> return matchFirst(listOf(
            Regex("صلصة|طماطم|تتبيل|مرق|حساء|شوربة|\\bsauce\\b|\\btomato\\b|\\bsoup\\b|\\bpaste\\b", RegexOption.IGNORE_CASE) to "soup",
            Regex("بيتزا|جبن|موزاريلا|حشوة|توبينج|\\bpizza\\b|\\bcheese\\b|\\bmozzarella\\b|\\btopping\\b", RegexOption.IGNORE_CASE) to "pizza",
            Regex("عجين|عجن|دقيق|طحين|خميرة|\\bdough\\b|\\bflour\\b|\\byeast\\b|\\bknead\\b|\\bcrust\\b", RegexOption.IGNORE_CASE) to "wheat",
            Regex("خبز|الخبز|فرن|تحمير|شواء|حرارة|قليها|مقلي|\\boven\\b|\\bbake\\b|\\bbaking\\b|\\broast\\b|\\bgrill\\b|\\bheat\\b|\\btoast\\b|\\bgolden\\b", RegexOption.IGNORE_CASE) to "flame",
            Regex("فرد|تشكيل|تقطيع|تقديم|تنسيق|صحن|\\broll\\b|\\bstretch\\b|\\bcut\\b|\\bslice\\b|\\bserve\\b|\\bplate\\b", RegexOption.IGNORE_CASE) to "utensils",
            Regex("تخمير|انتظار|راحة|دقيقة|دقائق|ساعة|\\bferment\\b|\\brest\\b|\\brise\\b|\\bminute\\b|\\btimer\\b", RegexOption.IGNORE_CASE) to "timer",
            Regex("زيت|ماء|سائل|حليب|عصير|\\boil\\b|\\bwater\\b|\\bmilk\\b|\\bliquid\\b", RegexOption.IGNORE_CASE) to "droplet",
            Regex("ريحان|أعشاب|خضار|ورق|نعناع|تزيين|\\bbasil\\b|\\bherb\\b|\\bleaf\\b|\\boregano\\b", RegexOption.IGNORE_CASE) to "leaf",
            Regex("وزن|مقادير|نسبة|غرام|كوب|\\bratio\\b|\\bhydration\\b|\\bscale\\b|\\bgram\\b", RegexOption.IGNORE_CASE) to "scale",
            Regex("قهوة|شاي|مشروب|\\bcoffee\\b|\\btea\\b", RegexOption.IGNORE_CASE) to "coffee",
        )) ?: "chef"

        "biology_med" -> return matchFirst(listOf(
            Regex("استقبال|حواس|جلد|عين|أذن|مؤثر|مستقبلات|\\bsensory\\b|\\breceptor\\b", RegexOption.IGNORE_CASE) to "radio",
            Regex("رد\\s+الفعل|حركة|عضل|استجابة|تنفيذ|انقباض|\\bmotor\\b|\\breflex\\b|\\bmuscle\\b", RegexOption.IGNORE_CASE) to "activity",
            Regex("دماغ|مخيخ|نخاع|حبل\\s+شوكي|عقل|معالجة|\\bcns\\b|\\bbrain\\b|\\bcortex\\b", RegexOption.IGNORE_CASE) to "brain",
            Regex("سيال|إشارة|كهرب|نبض|ناقل|توصيل|\\bsynapse\\b|\\bsignal\\b|\\bimpulse\\b|\\baxon\\b", RegexOption.IGNORE_CASE) to "zap",
            Regex("قلب|دورة\\s+دموية|نبض|ضغط|\\bheart\\b|\\bpulse\\b|\\bcardio\\b", RegexOption.IGNORE_CASE) to "heart-pulse",
            Regex("جين|حمض|خلية|خلايا|وراثة|\\bdna\\b|\\bcell\\b|\\bgene\\b", RegexOption.IGNORE_CASE) to "dna",
            Regex("تشخيص|فحص|طبيب|علاج|دواء|\\bpatient\\b|\\bdiagnosis\\b|\\bdoctor\\b|\\bclinical\\b", RegexOption.IGNORE_CASE) to "stethoscope",
            Regex("مناعة|وقاية|حماية|\\bimmune\\b|\\bantibod", RegexOption.IGNORE_CASE) to "shield",
        )) ?: "dna"

        "ai_ml" -> return matchFirst(listOf(
            Regex("بيانات|جمع|تنظيف|تجهيز|\\bdataset\\b|\\bdata\\b|\\bcorpus\\b", RegexOption.IGNORE_CASE) to "database",
            Regex("شبكة\\s+عصبية|دماغ|أوزان|\\bneural\\b|\\bcortex\\b|\\battention\\b", RegexOption.IGNORE_CASE) to "brain",
            Regex("تدريب|نموذج|خوارزمية|معالجة|\\bmodel\\b|\\btraining\\b|\\bcompute\\b|\\blayer\\b", RegexOption.IGNORE_CASE) to "cpu",
            Regex("استدلال|توليد|تنبؤ|إخراج|نتيجة|\\binference\\b|\\bprompt\\b|\\boutput\\b|\\bgenerate\\b", RegexOption.IGNORE_CASE) to "spark",
            Regex("تقييم|دقة|قياس|\\bbenchmark\\b|\\bmetric\\b|\\beval\\b", RegexOption.IGNORE_CASE) to "chart",
            Regex("أمان|ضوابط|\\bsafety\\b|\\bguardrail\\b|\\balignment\\b", RegexOption.IGNORE_CASE) to "shield",
        )) ?: "cpu"

        "software_git" -> return matchFirst(listOf(
            Regex("أمان|مصادقة|تشفير|صلاحيات|\\boauth\\b|\\bjwt\\b|\\bauth\\b|\\bsecurity\\b|\\btoken\\b", RegexOption.IGNORE_CASE) to "shield",
            Regex("مفتاح|\\bkey\\b|\\bsecret\\b|\\bcredential\\b", RegexOption.IGNORE_CASE) to "key",
            Regex("قاعدة\\s+بيانات|تخزين|\\bsql\\b|\\bdb\\b|\\bdatabase\\b|\\bcache\\b", RegexOption.IGNORE_CASE) to "database",
            Regex("خادم|سيرفر|\\bapi\\b|\\bendpoint\\b|\\bbackend\\b|\\bserver\\b|\\bgateway\\b|\\bwebhook\\b", RegexOption.IGNORE_CASE) to "server",
            Regex("واجهة|تصميم|شاشة|\\bui\\b|\\bcss\\b|\\bcomponent\\b|\\bfrontend\\b", RegexOption.IGNORE_CASE) to "palette",
            Regex("اختبار|فحص|تحقق|\\btest\\b|\\blint\\b|\\bverify\\b|\\bci\\b", RegexOption.IGNORE_CASE) to "tick",
            Regex("نشر|إطلاق|\\bcloud\\b|\\bdeploy\\b|\\bdocker\\b|\\bproduction\\b", RegexOption.IGNORE_CASE) to "cloud",
            Regex("مستودع|\\bgit\\b|\\brepo\\b|\\bcommit\\b|\\bbranch\\b", RegexOption.IGNORE_CASE) to "branch",
            Regex("طرفية|أمر|\\bscript\\b|\\bterminal\\b|\\bcli\\b", RegexOption.IGNORE_CASE) to "terminal",
        )) ?: "code"

        "security" -> return matchFirst(listOf(
            Regex("مفتاح|توكن|\\boauth\\b|\\bkey\\b|\\btoken\\b", RegexOption.IGNORE_CASE) to "key",
            Regex("قفل|تشفير|كلمة\\s+مرور|\\bencrypt\\b|\\bpassword\\b|\\block\\b", RegexOption.IGNORE_CASE) to "lock",
            Regex("مراقبة|رصد|فحص|\\baudit\\b|\\bscan\\b|\\bmonitor\\b", RegexOption.IGNORE_CASE) to "eye",
        )) ?: "shield"

        "finance_business" -> return matchFirst(listOf(
            Regex("ميزانية|تكلفة|تمويل|محفظة|\\bbudget\\b|\\bcost\\b|\\bwallet\\b|\\bcapital\\b", RegexOption.IGNORE_CASE) to "wallet",
            Regex("سعر|تسعير|عملة|رسوم|\\bprice\\b|\\bpricing\\b|\\bfee\\b|\\bcoin\\b", RegexOption.IGNORE_CASE) to "coins",
            Regex("نمو|أرباح|عائد|مبيعات|\\bgrowth\\b|\\bprofit\\b|\\brevenue\\b|\\broi\\b", RegexOption.IGNORE_CASE) to "trend",
            Regex("تحليل|تقرير|بيانات|مؤشر|\\bchart\\b|\\banalytics\\b|\\bkpi\\b|\\bmetric\\b", RegexOption.IGNORE_CASE) to "chart",
            Regex("عميل|جمهور|فريق|مستخدمين|\\bclient\\b|\\bcustomer\\b|\\bteam\\b|\\baudience\\b", RegexOption.IGNORE_CASE) to "users",
            Regex("اتفاق|عقد|شراكة|تفاوض|\\bdeal\\b|\\bpartner\\b|\\bcontract\\b", RegexOption.IGNORE_CASE) to "handshake",
            Regex("هدف|خطة|استراتيج|\\btarget\\b|\\bgoal\\b|\\bstrategy\\b", RegexOption.IGNORE_CASE) to "target",
        )) ?: "briefcase"

        "education_study" -> return matchFirst(listOf(
            Regex("قراءة|تلخيص|فهم|مرجع|كتاب|\\bread\\b|\\bsummary\\b|\\bbook\\b|\\bchapter\\b", RegexOption.IGNORE_CASE) to "book",
            Regex("كتابة|تدوين|ملاحظات|حل|تمارين|\\bwrite\\b|\\bnote\\b|\\bpractice\\b", RegexOption.IGNORE_CASE) to "pen",
            Regex("اختبار|تقييم|مراجعة|\\bquiz\\b|\\bexam\\b|\\btest\\b|\\bcheck\\b", RegexOption.IGNORE_CASE) to "tick",
            Regex("فكرة|استنتاج|مفهوم|\\bidea\\b|\\bconcept\\b|\\binsight\\b", RegexOption.IGNORE_CASE) to "light",
            Regex("وقت|جدول|بومودورو|فترة|\\btimer\\b|\\bschedule\\b|\\bbreak\\b", RegexOption.IGNORE_CASE) to "timer",
        )) ?: "graduation"

        "travel_geo" -> return matchFirst(listOf(
            Regex("طيران|مطار|تذكرة|سفر|\\bflight\\b|\\bairport\\b|\\bplane\\b", RegexOption.IGNORE_CASE) to "plane",
            Regex("فندق|إقامة|سكن|مبنى|\\bhotel\\b|\\bstay\\b|\\bresort\\b", RegexOption.IGNORE_CASE) to "building",
            Regex("معلم|موقع|مدينة|عنوان|مكان|\\blandmark\\b|\\bplace\\b|\\bspot\\b|\\bpin\\b", RegexOption.IGNORE_CASE) to "map-pin",
            Regex("مطعم|طعام|أكل|مقهى|\\bfood\\b|\\brestaurant\\b|\\bcafe\\b|\\beat\\b", RegexOption.IGNORE_CASE) to "utensils",
            Regex("حقيبة|تجهيز|وثائق|تأشيرة|\\bvisa\\b|\\bpack\\b|\\bluggage\\b|\\bdoc\\b", RegexOption.IGNORE_CASE) to "briefcase",
        )) ?: "compass"

        "fitness_health" -> return matchFirst(listOf(
            Regex("تمرين|رفع|أثقال|قوة|عضل|\\bworkout\\b|\\bstrength\\b|\\blift\\b|\\bdumbbell\\b", RegexOption.IGNORE_CASE) to "dumbbell",
            Regex("إحماء|حرق|قلب|كارديو|\\bcardio\\b|\\brun\\b|\\bburn\\b|\\bheart\\b", RegexOption.IGNORE_CASE) to "heart-pulse",
            Regex("غذاء|تغذية|وجبة|بروتين|\\bdiet\\b|\\bmeal\\b|\\bprotein\\b|\\bfood\\b", RegexOption.IGNORE_CASE) to "utensils",
            Regex("ماء|ترطيب|سوائل|\\bwater\\b|\\bhydrate\\b", RegexOption.IGNORE_CASE) to "droplet",
            Regex("نوم|راحة|استشفاء|\\bsleep\\b|\\brest\\b|\\brecovery\\b", RegexOption.IGNORE_CASE) to "moon",
            Regex("وقت|مدة|\\btimer\\b|\\bminute\\b|\\bsecond\\b", RegexOption.IGNORE_CASE) to "timer",
            Regex("هدف|إنجاز|نتيجة|\\bgoal\\b|\\btrophy\\b|\\bmilestone\\b", RegexOption.IGNORE_CASE) to "trophy",
        )) ?: "activity"

        "science_lab" -> return matchFirst(listOf(
            Regex("تفاعل|محلول|مختبر|كيمياء|\\breaction\\b|\\bchemical\\b|\\bflask\\b|\\bmix\\b", RegexOption.IGNORE_CASE) to "flask",
            Regex("ميكروسكوب|فحص|رصد|\\bmicroscope\\b|\\bobserve\\b", RegexOption.IGNORE_CASE) to "microscope",
            Regex("حرارة|درجة|غليان|تمدد|\\bthermometer\\b|\\btemperature\\b|\\bcelsius\\b|\\bkelvin\\b", RegexOption.IGNORE_CASE) to "thermometer",
            Regex("طاقة|ضوء|كهرباء|شرارة|\\benergy\\b|\\bvoltage\\b|\\bspark\\b", RegexOption.IGNORE_CASE) to "zap",
            Regex("قياس|كتلة|وزن|توازن|\\bmass\\b|\\bweight\\b|\\bbalance\\b|\\bscale\\b", RegexOption.IGNORE_CASE) to "scale",
        )) ?: "atom"

        "creative_media" -> return matchFirst(listOf(
            Regex("لون|ألوان|تلوين|رسم|تصميم|\\bpalette\\b|\\bcolor\\b|\\bdraw\\b|\\bdesign\\b", RegexOption.IGNORE_CASE) to "palette",
            Regex("تصوير|لقطة|إضاءة|كاميرا|\\bphoto\\b|\\bcamera\\b|\\blens\\b|\\bshot\\b", RegexOption.IGNORE_CASE) to "camera",
            Regex("فيديو|مونتاج|مشهد|إخراج|\\bvideo\\b|\\bfilm\\b|\\bcut\\b|\\bscene\\b", RegexOption.IGNORE_CASE) to "film",
            Regex("صوت|موسيقى|مؤثرات|\\baudio\\b|\\bmusic\\b|\\bsound\\b", RegexOption.IGNORE_CASE) to "music",
            Regex("كتابة|نص|سيناريو|\\bscript\\b|\\bcopy\\b|\\bfont\\b", RegexOption.IGNORE_CASE) to "pen",
        )) ?: "spark"

        "crafts_diy" -> return matchFirst(listOf(
            Regex("قياس|ميزان|ضبط|\\bmeasure\\b|\\blevel\\b", RegexOption.IGNORE_CASE) to "scale",
            Regex("طرق|تثبيت|خشب|بناء|\\bhammer\\b|\\bnail\\b|\\bbuild\\b", RegexOption.IGNORE_CASE) to "hammer",
            Regex("دهان|طلاء|تشطيب|\\bpaint\\b|\\bfinish\\b", RegexOption.IGNORE_CASE) to "palette",
        )) ?: "wrench"

        "commerce_ops" -> return matchFirst(listOf(
            Regex("تغليف|صندوق|طرد|\\bpackage\\b|\\bpack\\b|\\bbox\\b", RegexOption.IGNORE_CASE) to "package",
            Regex("شحن|توصيل|نقل|\\bship\\b|\\bdelivery\\b|\\btruck\\b", RegexOption.IGNORE_CASE) to "truck",
            Regex("دفع|فاتورة|سعر|\\bpay\\b|\\bprice\\b|\\bwallet\\b", RegexOption.IGNORE_CASE) to "wallet",
        )) ?: "bag"
    }

    // 3. Universal cross-domain cues
    val universal = matchFirst(listOf(
        Regex("وقت|مدة|مؤقت|دقيقة|ساعة|\\btimer\\b|\\bduration\\b|\\bschedule\\b", RegexOption.IGNORE_CASE) to "clock",
        Regex("بحث|استكشاف|جمع\\s+المعلومات|\\bsearch\\b|\\bfind\\b|\\bexplore\\b", RegexOption.IGNORE_CASE) to "search",
        Regex("فكرة|مفهوم|نقطة\\s+مهمة|نصيحة|\\bidea\\b|\\btip\\b|\\binsight\\b", RegexOption.IGNORE_CASE) to "light",
        Regex("هدف|تحديد\\s+الهدف|غرض|\\btarget\\b|\\bgoal\\b|\\bobjective\\b", RegexOption.IGNORE_CASE) to "target",
        Regex("تحقق|مراجعة|تأكد|اعتماد|نجاح|\\bverify\\b|\\bcheck\\b|\\bconfirm\\b|\\bdone\\b", RegexOption.IGNORE_CASE) to "tick",
        Regex("فريق|تعاون|تواصل|أشخاص|\\bteam\\b|\\busers\\b|\\bgroup\\b", RegexOption.IGNORE_CASE) to "users",
        Regex("أداة|أدوات|إصلاح|صيانة|تجهيز\\s+الأدوات|\\btools\\b|\\bwrench\\b|\\bfix\\b", RegexOption.IGNORE_CASE) to "wrench",
        Regex("ملخص|وثيقة|مستند|تقرير|\\bdocument\\b|\\breport\\b|\\bfile\\b", RegexOption.IGNORE_CASE) to "file",
        Regex("كتابة|صياغة|تحرير|\\bwrite\\b|\\bdraft\\b|\\bedit\\b", RegexOption.IGNORE_CASE) to "pen",
        Regex("نتيجة\\s+نهائية|إطلاق|ختام|إنهاء|\\bmilestone\\b|\\blaunch\\b|\\bfinish\\b", RegexOption.IGNORE_CASE) to "flag",
    ))

    if (universal != null) return universal
    return if (fallbackToNumber) "number" else "spark"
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

/** True for IPv4/IPv6 literals (with or without brackets). Such hosts bypass DNS-based
 * protections and are never valid public image origins for model/user-supplied URLs. */
internal fun isIpLiteralHost(host: String): Boolean {
    val h = host.trim().lowercase().removePrefix("[").removeSuffix("]")
    if (h.isEmpty()) return false
    if (Regex("^[0-9a-f:]+$").matches(h) && h.contains(':')) return true // IPv6
    val parts = h.split('.')
    if (parts.size != 4) return false
    return parts.all { p -> p.isNotEmpty() && p.length <= 3 && p.all { c -> c.isDigit() } && p.toIntOrNull() in 0..255 }
}

internal fun safeReplyPhoto(url: String?): Boolean {
    val u = url?.trim() ?: return false
    if (u.startsWith("/api/media/", ignoreCase = true)) return true
    if (!u.startsWith("https://", ignoreCase = true)) return false
    if (Regex("javascript\\s*:|data:text/html", RegexOption.IGNORE_CASE).containsMatchIn(u)) return false
    val uri = runCatching { java.net.URI(u) }.getOrNull() ?: return false
    // Strict scheme + authority check: no credentials in the URL and no odd ports.
    if (uri.scheme?.lowercase() != "https") return false
    if (!uri.userInfo.isNullOrEmpty()) return false
    val port = uri.port
    if (port != -1 && port != 443) return false
    val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return false
    // No IP literals (they dodge DNS policy) and no loopback/link-local/private names.
    // Note: a public hostname that DNS-resolves to a private IP cannot be detected here
    // (no network on this path); Coil follows redirects, so server-vended image hosts
    // remain the trust boundary for fetched bytes.
    if (isIpLiteralHost(host)) return false
    if (host == "localhost" || host == "0.0.0.0" || host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.") || host.endsWith(".local") || host.endsWith(".localhost") || host.endsWith(".internal")) return false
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

/** Max visual-search query length: titles can carry long personal text; the server only
 * needs a short public description. */
internal const val MAX_VISUAL_QUERY_LEN = 80

private val VISUAL_QUERY_EMAIL_RX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
private val VISUAL_QUERY_PHONE_RX = Regex("(?:\\+?\\d[\\d\\s\\-.()]{6,}\\d)")
private val VISUAL_QUERY_ID_RX = Regex("\\b(?:\\d[\\d\\s-]{7,}\\d|[A-Z]{1,3}-?\\d{4,})\\b")

/** Bilingual signals that a title carries health/personal content which must never drive
 * an automatic web-image query (explicit user figure requests are still honored). */
private val VISUAL_SENSITIVE_RX = Regex(
    "تشخيص|مرض|علاج|دواء|دوايا|تحليل|مريض|مريضة|عيادة|مستشفى|وصفة طبية|حمل|جنين|نفسية|اكتئاب|" +
        "diagnos|disease|illness|treatment|therapy|patient|clinic|hospital|prescription|pregnan|symptom|syndrome|disorder|depress|anxiety|medical record",
    RegexOption.IGNORE_CASE,
)

/**
 * Strips PII (emails, phone/ID numbers) from a visual-search query and caps its length.
 * Returns null when nothing safe remains. Never sends raw user text to the image endpoint.
 */
internal fun sanitizeVisualQuery(raw: String?): String? {
    if (raw == null) return null
    var q = raw.trim()
    if (q.isEmpty()) return null
    q = VISUAL_QUERY_EMAIL_RX.replace(q, " ")
    q = VISUAL_QUERY_PHONE_RX.replace(q, " ")
    q = VISUAL_QUERY_ID_RX.replace(q, " ")
    q = q.replace(Regex("\\s+"), " ").trim()
    if (q.length < 2) return null
    if (q.length > MAX_VISUAL_QUERY_LEN) q = q.take(MAX_VISUAL_QUERY_LEN).trim()
    return q.takeIf { it.length >= 2 }
}

/** True when the title looks personal/health-related: automatic web-image fetch stays off. */
internal fun isSensitiveVisualTitle(title: String): Boolean =
    VISUAL_SENSITIVE_RX.containsMatchIn(title)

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
        // Explicit figure request (user/model asked for a photo): honor it, but still strip
        // PII and cap the length before anything leaves the device.
        val q = sanitizeVisualQuery(explicitFig?.takeIf { it.isNotBlank() } ?: title)
        return if (q != null) ItemVisualDecision("photo", q) else ItemVisualDecision("icon", null)
    }
    val d = domain ?: classifyBlockDomain("$blockTitle $title ${body.orEmpty()} ${tag.orEmpty()}")
    if (d in setOf("travel_geo", "biology_med", "science_lab", "creative_media", "culinary")) {
        // Automatic fetch for user titles: only for generic, non-personal titles. Health /
        // personal content never triggers a web query on its own (explicit requests above
        // are unaffected).
        val rawQ = title.trim()
        if (!isSensitiveVisualTitle(rawQ)) {
            val q = sanitizeVisualQuery(rawQ)
            if (q != null && q.length >= 3 && !Regex("[{}\\[\\]<>`;()]").containsMatchIn(q)) {
                return ItemVisualDecision("photo", q)
            }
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
        // Defense in depth: strip PII / cap length again at the network boundary, even
        // though decideItemVisualMode already sanitizes.
        val clean = sanitizeVisualQuery(query) ?: return null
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
    // resolved is keyed by the exact query it was fetched for and only published when the
    // fetch still belongs to the latest composition (stale async write guard): while
    // streaming, the title/query changes fast and a late fetch for an old query must never
    // overwrite the visual of a newer item.
    var resolved by remember(validInitial, initialSource, initialCredit, title, decision.query) {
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
    // Latest query as seen by the current composition (not the one captured at effect launch).
    val latestQuery by rememberUpdatedState(decision.query)

    LaunchedEffect(validInitial, live, decision.mode, decision.query) {
        imgFailed = false
        if (validInitial != null) return@LaunchedEffect
        val q = decision.query
        if (live || decision.mode != "photo" || q.isNullOrBlank()) return@LaunchedEffect
        val hit = SmartVisualFetcher.fetch(q)
        // Cancellation of a restarted effect does not stop fetch (its runCatching swallows
        // it) and there is no suspension point between fetch return and publish, so verify
        // the result still belongs to the current query before publishing it.
        if (hit != null && latestQuery == q) resolved = hit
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

/** Elements that may survive SVG sanitization. Everything else (script/style/image/a/animate/…) is dropped with its subtree. */
internal val SVG_ALLOWED_ELEMENTS = setOf(
    "svg", "g", "path", "rect", "circle", "ellipse", "line", "polyline", "polygon",
    "text", "tspan", "defs", "lineargradient", "radialgradient", "stop",
    "clippath", "use", "symbol", "marker", "title", "desc",
)

/** Presentation/geometry attributes that may survive. `style`, event handlers and URL-bearing attributes are handled separately. */
internal val SVG_ALLOWED_ATTRS = setOf(
    "viewbox", "width", "height", "x", "y", "x1", "y1", "x2", "y2", "cx", "cy", "r",
    "rx", "ry", "points", "d", "transform", "fill", "stroke", "stroke-width",
    "stroke-linecap", "stroke-linejoin", "stroke-dasharray", "stroke-dashoffset",
    "stroke-opacity", "fill-opacity", "fill-rule", "clip-rule", "opacity",
    "font-size", "font-family", "font-weight", "font-style", "text-anchor",
    "dominant-baseline", "textLength", "offset", "stop-color", "stop-opacity",
    "gradientunits", "gradienttransform", "preserveaspectratio", "id", "transform-origin",
)

private val SVG_SAFE_VALUE_RX = Regex("^[a-zA-Z0-9#.,()%'\"\\s_\\-+]+$")
private val SVG_URL_REF_RX = Regex("^url\\(#([^)\"']+)\\)$")

/** Attributes the XML spec spells camelCase: the allowlist matches lowercase, output restores canon. */
private val SVG_CANONICAL_ATTR_NAMES = mapOf(
    "viewbox" to "viewBox",
    "gradienttransform" to "gradientTransform",
    "preserveaspectratio" to "preserveAspectRatio",
    "textlength" to "textLength",
)

/** Keep only `url(#local)` references; any other url() (external file, data:) is dropped. */
internal fun svgSafePaintValue(value: String): String? {
    val v = value.trim()
    if (!v.contains("url(", ignoreCase = true)) return v
    val single = SVG_URL_REF_RX.matchEntire(v) ?: return null
    if (single.groupValues[1].isBlank()) return null
    return v
}

internal fun svgSafeAttrValue(name: String, value: String): String? {
    val v = value.trim()
    if (v.isEmpty()) return null
    if (v.contains("javascript:", ignoreCase = true)) return null
    if (name == "href" || name == "xlink:href") {
        // Internal fragment refs only; external files and data: URLs are never linkable.
        return if (v.startsWith("#") && v.length > 1 && !v.contains(Regex("\\s")) &&
            !v.contains("javascript:", ignoreCase = true) && !v.contains("data:", ignoreCase = true)
        ) v else null
    }
    if (name == "transform") {
        if (!SVG_SAFE_VALUE_RX.matches(v)) return null
        return v
    }
    if (name == "style") {
        val kept = v.split(";").mapNotNull { decl ->
            val kv = decl.split(":").map { it.trim() }
            if (kv.size != 2) return@mapNotNull null
            val prop = kv[0].lowercase()
            if (prop !in SVG_ALLOWED_ATTRS || prop == "id") return@mapNotNull null
            val propVal = svgSafePaintValue(kv[1]) ?: return@mapNotNull null
            if (!SVG_SAFE_VALUE_RX.matches(propVal)) return@mapNotNull null
            "$prop:$propVal"
        }
        if (kept.isEmpty()) return null
        return kept.joinToString(";")
    }
    if (name in setOf("fill", "stroke", "clip-path", "mask", "filter", "color")) {
        return svgSafePaintValue(v)
    }
    return v
}

private fun svgEscapeText(t: String): String =
    t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun svgEscapeAttr(v: String): String =
    v.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")

private fun svgLocalName(node: org.w3c.dom.Node): String {
    val local = node.localName?.substringAfter(':')?.lowercase()
    if (!local.isNullOrBlank()) return local
    return node.nodeName.substringAfter(':').lowercase()
}

private fun appendSanitizedSvgNode(node: org.w3c.dom.Node, out: StringBuilder, isRoot: Boolean) {
    when (node.nodeType) {
        org.w3c.dom.Node.TEXT_NODE, org.w3c.dom.Node.CDATA_SECTION_NODE -> {
            val t = node.nodeValue ?: return
            if (t.isBlank()) return
            out.append(svgEscapeText(t))
            return
        }
        org.w3c.dom.Node.ELEMENT_NODE -> Unit
        else -> return // comments, PIs: dropped
    }
    val tag = svgLocalName(node)
    if (tag !in SVG_ALLOWED_ELEMENTS) return // disallowed element + subtree dropped
    out.append('<').append(tag)
    if (isRoot) out.append(" xmlns=\"http://www.w3.org/2000/svg\"")
    val attrs = node.attributes
    if (attrs != null) {
        for (i in 0 until attrs.length) {
            val a = attrs.item(i)
            val name = a.nodeName.substringAfter(':').lowercase()
            if (name.startsWith("on")) continue
            if (name == "xmlns" || name.startsWith("xmlns:")) continue
            if (name !in SVG_ALLOWED_ATTRS && name != "href" && name != "xlink:href" && name != "style") continue
            val safe = svgSafeAttrValue(name, a.nodeValue ?: continue) ?: continue
            val outName = if (name == "xlink:href") "href" else SVG_CANONICAL_ATTR_NAMES[name] ?: name
            out.append(' ').append(outName)
                .append("=\"").append(svgEscapeAttr(safe)).append('"')
        }
    }
    val kids = node.childNodes
    var hasContent = false
    val inner = StringBuilder()
    for (i in 0 until kids.length) {
        val before = inner.length
        appendSanitizedSvgNode(kids.item(i), inner, false)
        if (inner.length != before) hasContent = true
    }
    if (!hasContent) {
        out.append("/>")
    } else {
        out.append('>').append(inner).append("</").append(tag).append('>')
    }
}

/**
 * Parses SVG with a real XML parser (namespace-aware, DOCTYPE/external entities disabled) and
 * re-emits only allowlisted elements/attributes. Returns null when the input is not an SVG
 * document or fails safe parsing — callers must refuse to render/download, never fall back.
 */
internal fun sanitizeSvgMarkup(rawSvg: String): String? {
    val s = rawSvg.trim()
    val startMatch = Regex("<svg[\\s>]", RegexOption.IGNORE_CASE).find(s) ?: return null
    val endIdx = s.lastIndexOf("</svg>", ignoreCase = true)
    if (endIdx <= startMatch.range.first) return null
    val svg = s.substring(startMatch.range.first, endIdx + 6)
    return try {
        val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        factory.isXIncludeAware = false
        factory.isExpandEntityReferences = false
        val builder = factory.newDocumentBuilder()
        builder.setErrorHandler(object : org.xml.sax.ErrorHandler {
            override fun warning(e: org.xml.sax.SAXParseException) = Unit
            override fun error(e: org.xml.sax.SAXParseException) { throw e }
            override fun fatalError(e: org.xml.sax.SAXParseException) { throw e }
        })
        val doc = builder.parse(org.xml.sax.InputSource(java.io.StringReader(svg)))
        val root = doc.documentElement ?: return null
        if (svgLocalName(root) != "svg") return null
        val out = StringBuilder()
        appendSanitizedSvgNode(root, out, true)
        val clean = out.toString()
        if (clean.length < 10) return null
        // Preserve the old auto-viewBox behavior for SVGs that only carry width/height.
        if (!clean.contains("viewBox", ignoreCase = true)) {
            val w = Regex("\\bwidth\\s*=\\s*\"([\\d.]+)").find(clean)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0 }
            val h = Regex("\\bheight\\s*=\\s*\"([\\d.]+)").find(clean)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0 }
            if (w != null && h != null) {
                return clean.replaceFirst(">", " viewBox=\"0 0 ${w.toInt()} ${h.toInt()}\">")
            }
        }
        clean
    } catch (_: Exception) {
        null
    }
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

/** Send state of a poll choice: the "sent" label appears only after the dispatch callback returns. */
internal enum class PollSendState { IDLE, SENDING, SENT, FAILED }

/** Options lock while a send is in flight or acknowledged; a failed send unlocks them for retry. */
internal fun pollOptionsLocked(state: PollSendState): Boolean =
    state == PollSendState.SENDING || state == PollSendState.SENT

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
    var sendState by rememberSaveable(raw) { mutableStateOf(PollSendState.IDLE) }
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
                    val disabled = pollOptionsLocked(sendState)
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
                                sendState = PollSendState.SENDING
                                runCatching { onSelectOption(opt) }
                                    .onSuccess { sendState = PollSendState.SENT }
                                    .onFailure { sendState = PollSendState.FAILED }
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
                    when (sendState) {
                        PollSendState.SENDING -> {
                            Text(
                                text = L("جارٍ إرسال اختيارك…", "Sending your choice…"),
                                color = Muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        PollSendState.SENT -> {
                            val okColor = if (IsDark) Color(0xFF34D399) else Color(0xFF047857)
                            Icon(Icons.Outlined.CheckCircle, null, Modifier.size(14.dp), tint = okColor)
                            Text(
                                text = L("تم إرسال اختيارك: «$chosen»", "Your choice was sent: «$chosen»"),
                                color = okColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        PollSendState.FAILED -> {
                            val errColor = if (IsDark) Color(0xFFF87171) else Color(0xFFB91C1C)
                            Text(
                                text = L("تعذر إرسال اختيارك — اضغط على خيارك لإعادة المحاولة", "Could not send your choice — tap your option to retry"),
                                color = errColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        PollSendState.IDLE -> Unit
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * NAJE-ASSESSMENT — Interactive Personality / Exploratory Assessment Card
 * ============================================================================ */

internal data class AssessmentQuestionItem(
    val number: String,
    val title: String,
    val scenario: String,
    val placeholder: String = "",
    val starterTags: List<String> = emptyList(),
)



internal data class AssessmentBlockData(
    val title: String,
    val badge: String,
    val questions: List<AssessmentQuestionItem>,
)

/**
 * Parses a server assessment payload. Returns null when the payload is not valid JSON or carries
 * fewer than 5 usable questions. Production never substitutes fixture data for real questions:
 * an incomplete payload is a load error, not a different test.
 */
internal fun parseAssessmentBlock(raw: String): AssessmentBlockData? {
    val j = parseLooseJson(raw) ?: return null
    val arr = j.optJSONArray("questions") ?: return null
    val qs = (0 until arr.length()).mapNotNull { idx ->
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
    if (qs.size < 5) return null
    return AssessmentBlockData(
        title = j.optString("title").trim(),
        badge = j.optString("badge").trim(),
        questions = qs,
    )
}

/**
 * Storage key bound to the exact question set (FNV-1a of the raw payload): different tests —
 * even with the same title — never share answers, and neither do two chats.
 */
internal fun assessmentStorageKey(raw: String, title: String): String {
    var h = 2166136261L.toInt()
    raw.forEach { ch -> h = h xor ch.code; h *= 16777619 }
    val digest = java.lang.Long.toString(h.toLong() and 0xffffffffL, 36)
    val slug = title.replace(Regex("\\s+"), "_").take(48).ifBlank { "test" }
    return "naje_assessment_answers_" + slug + "_" + digest
}

/** Session-only answers: saved instance state (survives rotation), never SharedPreferences. */
private val AssessmentAnswersSaver = androidx.compose.runtime.saveable.Saver<
    androidx.compose.runtime.snapshots.SnapshotStateMap<Int, String>, ArrayList<String>>(
    save = { state -> ArrayList(state.toSortedMap().values.toList()) },
    restore = { saved ->
        androidx.compose.runtime.mutableStateMapOf<Int, String>().apply {
            saved.forEachIndexed { i, v -> put(i, v) }
        }
    },
)

@Composable
private fun AssessmentLoadError(onRetry: (String) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .padding(vertical = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(glassFill())
            .border(1.dp, glassLine(), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = L("تعذر تحميل الاختبار — الأسئلة غير مكتملة", "Could not load the test — the questions are incomplete"),
            color = Ink,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        TextButton({ onRetry(L("أعد توليد الاختبار من فضلك", "Please regenerate the test")) }) {
            Text(L("إعادة التوليد", "Regenerate"), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}


@Composable
private fun NajeAssessmentBlock(
    raw: String,
    live: Boolean,
    onSubmitAnswers: (String) -> Unit,
) {
    val parsed = remember(raw) { parseAssessmentBlock(raw) }
    if (parsed == null) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري تجهيز الاختبار الاستكشافي...", "Preparing assessment..."))
        else AssessmentLoadError(onRetry = onSubmitAnswers)
        return
    }
    val title = parsed.title.ifBlank { L("ما وراء الشخصية", "Beyond the Persona") }
    val badge = parsed.badge.ifBlank { L("اختبار استكشافي", "Exploratory Test") }
    val questions = parsed.questions
    val totalCount = questions.size.coerceAtLeast(1)
    // Keyed by the exact question set: different tests - even with the same title - never share answers.
    val storageKey = remember(raw) { assessmentStorageKey(raw, title) }
    // Session-only answers: saved instance state (survives rotation), never SharedPreferences,
    // so sensitive answers leave no plaintext trace on disk.
    val answers = rememberSaveable(storageKey, saver = AssessmentAnswersSaver) { mutableStateMapOf<Int, String>() }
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

    fun updateAnswer(idx: Int, text: String) {
        answers[idx] = text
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
                Text(
                    text = L("لا نحفظ إجاباتك — تبقى لجلسة الاختبار فقط. والتحليل للاستكشاف الذاتي وليس تشخيصاً طبياً.", "We don't store your answers — they last for this test session only. The analysis is for self-exploration, not a medical diagnosis."),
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

/**
 * Build/agent intent signals required before plain prose (numbered questions + bullets) may
 * become an execution card. Ordinary answers (surveys, lessons, explanations) lack these words,
 * so they stay prose. Fenced/structured payloads never need this gate.
 */
internal val CLARIFY_BUILD_INTENT_RX = Regex(
    "(تنفيذ|نفذ|وكيل|وكلاء|مستودع|خطة التنفيذ|جهز الخطة|مهمة برمجية|انشئ|ابن لي|برمج|نفذها|deploy|agent|github|pull request|\\brepo\\b|\\bcommit\\b|\\bbuild\\b|implement)",
    RegexOption.IGNORE_CASE,
)

internal fun proseHasBuildIntent(text: String): Boolean = CLARIFY_BUILD_INTENT_RX.containsMatchIn(text)

internal fun userShowsBuildIntent(userPrompt: String?): Boolean =
    !userPrompt.isNullOrBlank() && CLARIFY_BUILD_INTENT_RX.containsMatchIn(userPrompt)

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

    // Prose fallback: only when the text itself (or the user's prompt) shows build/agent intent.
    // Ordinary numbered prose (surveys, lessons, explanations) must stay prose, never an execution card.
    val parsedQuestions = parseClarifyQuestionsFromLines(content, requireQuestionMark = true)
    if (parsedQuestions.size in 2..5 && (proseHasBuildIntent(content) || userShowsBuildIntent(userPrompt))) {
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
    /** Epoch-ms. -1 = server did not send an expiry: treat as already expired, never as valid. */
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
    /** Explicit server refund proof. Null/absent = no refund claimed: UI must not promise one. */
    val refundStatus: String? = null,
    val refundedCredits: Int? = null,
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
                        expiresAt = q.optLong("expiresAt", -1L),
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
                refundStatus = j.optString("refundStatus").trim().takeIf { it.isNotBlank() },
                refundedCredits = if (j.has("refundedCredits") && !j.isNull("refundedCredits")) j.optInt("refundedCredits") else null,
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
    /** Client-side polling failure (network errors exhausted / deadline). Retryable. */
    val pollError: String? = null,
    val refundStatus: String? = null,
    val refundedCredits: Int? = null,
)

/** Neutral status text: never promises a refund. Refund is shown only via [workRefundNote] on explicit server proof. */
internal fun workStatusLabel(status: String): String = when (status) {
    "QUEUED" -> L("بالدور", "Queued")
    "LEASED" -> L("شغّال", "Running")
    "SUCCEEDED" -> L("خلصت", "Completed")
    "BLOCKED" -> L("توقف", "Blocked")
    "FAILED" -> L("فشل", "Failed")
    "CANCELLED", "CANCELED" -> L("انلغى", "Cancelled")
    "INVALID" -> L("معرّف مهمة غير صالح", "Invalid job id")
    else -> status.ifBlank { L("بالدور", "Queued") }
}

/**
 * Refund note for FAILED/BLOCKED work. Returns a proven-refund note only when the server
 * says `refundStatus=REFUNDED`; otherwise a neutral "check your balance" note. Null for other states.
 */
internal fun workRefundNote(status: String?, refundStatus: String?, refundedCredits: Int?): String? {
    if (status != "FAILED" && status != "BLOCKED") return null
    if (refundStatus == "REFUNDED") {
        val n = refundedCredits?.takeIf { it > 0 }
        return if (n != null) L("ورجعتلك $n نقاط", "Refunded $n credits")
        else L("رجعت النقاط", "Credits refunded")
    }
    return L("فشل التنفيذ. إذا انخصمت نقاط، راجع تفاصيل الرصيد.", "Execution failed. If credits were charged, check your balance details.")
}

/** A quote with no server expiry (or a past one) is expired: the user must request a fresh quote. */
internal fun isQuoteExpired(quote: SkillWorkQuote?, nowMs: Long): Boolean {
    if (quote == null) return true
    if (quote.expiresAt <= 0) return true
    return nowMs > quote.expiresAt
}

/** Declared client-side cap for in-app artifact downloads (streamed with an exact cut-off). */
internal const val MAX_WORK_ARTIFACT_BYTES = 50L * 1024L * 1024L
internal const val WORK_POLL_START_MS = 2_500L
internal const val WORK_POLL_MAX_MS = 30_000L
internal const val WORK_POLL_DEADLINE_MS = 10L * 60L * 1000L
internal const val WORK_POLL_MAX_ERRORS = 5

/** Exponential polling backoff for work status: 2.5s, 5s, 10s, 20s, then 30s flat. */
internal fun pollDelayForAttempt(attempt: Int): Long {
    var d = WORK_POLL_START_MS
    repeat(attempt.coerceAtLeast(0).coerceAtMost(8)) { d = (d * 2).coerceAtMost(WORK_POLL_MAX_MS) }
    return d
}

/**
 * Accepts legacy 32-hex ids, UUIDs and reasonable server ids. Anything else (empty,
 * path separators, overlong) is rejected so the card shows "invalid id" instead of
 * polling a nonsense path forever. The id is interpolated into /api/work/$jobId, so
 * only path-safe characters pass.
 */
internal fun isWorkJobIdValid(id: String): Boolean {
    val t = id.trim()
    if (t.isEmpty() || t.length > 64) return false
    return Regex("^[A-Za-z0-9_-]{4,64}$").matches(t)
}

/** Reads at most capBytes; returns null (without keeping the bytes) when over the cap. */
internal fun readCappedBytes(input: java.io.InputStream, capBytes: Long): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0L
    while (true) {
        val n = input.read(buf)
        if (n < 0) break
        total += n
        if (total > capBytes) return null
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

/** Sealed fetch outcome so a failed download can tell the user why (never a silent gap). */
internal sealed interface ArtifactFetchResult {
    data class Ok(val bytes: ByteArray, val mime: String) : ArtifactFetchResult
    data object Auth : ArtifactFetchResult
    data object Network : ArtifactFetchResult
    data object TooLarge : ArtifactFetchResult
}

internal fun mapArtifactHttpResult(code: Int): ArtifactFetchResult =
    if (code == 401 || code == 403) ArtifactFetchResult.Auth else ArtifactFetchResult.Network

/** Pre-check before downloading: Content-Length or already-known metadata over the cap. */
internal fun checkArtifactSize(contentLength: Long, knownBytes: Long, capBytes: Long = MAX_WORK_ARTIFACT_BYTES): ArtifactFetchResult? {
    if (contentLength > capBytes || knownBytes > capBytes) return ArtifactFetchResult.TooLarge
    return null
}

/**
 * Writes bytes through an opener lambda (ContentResolver output stream in production).
 * Returns false when the stream is null or the write fails; deleting a partial
 * MediaStore entry is the caller's job (it owns the uri).
 */
internal fun writeBytesToStream(open: () -> java.io.OutputStream?, bytes: ByteArray): Boolean {
    return try {
        val out = open() ?: return false
        out.use { it.write(bytes); it.flush() }
        true
    } catch (t: Throwable) {
        false
    }
}

private suspend fun fetchWorkArtifactBytes(id: String): ArtifactFetchResult {
    val user = Backend.auth?.currentUser ?: return ArtifactFetchResult.Auth
    val token = suspendCoroutine<String?> { cont ->
        user.getIdToken(false)
            .addOnSuccessListener { res -> cont.resume(res.token) }
            .addOnFailureListener { cont.resume(null) }
    } ?: return ArtifactFetchResult.Auth
    return withContext(Dispatchers.IO) {
        try {
            val conn = (java.net.URL("${BuildConfig.API_BASE}/api/artifacts/$id").openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext mapArtifactHttpResult(conn.responseCode)
                val mime = conn.contentType?.substringBefore(';')?.trim().orEmpty().ifBlank { "application/octet-stream" }
                checkArtifactSize(conn.contentLengthLong, -1L)?.let { return@withContext it }
                val bytes = conn.inputStream.use { readCappedBytes(it, MAX_WORK_ARTIFACT_BYTES) }
                    ?: return@withContext ArtifactFetchResult.TooLarge
                ArtifactFetchResult.Ok(bytes, mime)
            } finally {
                conn.disconnect()
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            ArtifactFetchResult.Network
        }
    }
}

@Composable
private fun WorkFileGrid(jobId: String, expected: Int? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var view by remember(jobId) { mutableStateOf(WorkFileViewState(expected = expected)) }
    var busyId by remember { mutableStateOf("") }
    var retryTick by remember(jobId) { mutableIntStateOf(0) }

    LaunchedEffect(jobId, retryTick) {
        // Unknown id shape: fail visibly instead of polling a nonsense path forever.
        if (!isWorkJobIdValid(jobId)) {
            view = WorkFileViewState(status = "INVALID", expected = expected)
            return@LaunchedEffect
        }
        view = WorkFileViewState(expected = expected)
        val doneStates = setOf("SUCCEEDED", "FAILED", "BLOCKED", "CANCELLED", "CANCELED")
        val startedAt = System.currentTimeMillis()
        var attempt = 0
        var errors = 0
        while (true) {
            val data = runCatching { Backend.call("/api/work/$jobId") }.getOrNull()
            if (data != null) {
                errors = 0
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
                    refundStatus = data.optString("refundStatus").trim().takeIf { it.isNotBlank() },
                    refundedCredits = if (data.has("refundedCredits") && !data.isNull("refundedCredits")) data.optInt("refundedCredits") else null,
                )
                if (st in doneStates) break
            } else {
                errors++
                if (errors >= WORK_POLL_MAX_ERRORS) {
                    view = view.copy(pollError = L("تعذر تحديث الحالة، تحقق من الاتصال", "Could not refresh the status, check your connection"))
                    break
                }
            }
            if (System.currentTimeMillis() - startedAt > WORK_POLL_DEADLINE_MS) {
                view = view.copy(pollError = L("انتهت مهلة انتظار المهمة", "Timed out waiting for the job"))
                break
            }
            delay(pollDelayForAttempt(attempt++))
        }
    }

    fun saveAndShareArtifact(bytes: ByteArray, mime: String, item: WorkArtifactItem, index: Int) {
        val ext = mime.substringAfter('/', "bin").replace("jpeg", "jpg")
        val safeName = (item.name.ifBlank { "naje-${index + 1}.$ext" })
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").take(80).ifBlank { "naje-${index + 1}.$ext" }
        scope.launch {
            withContext(Dispatchers.IO) {
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    val saved = runCatching {
                        val values = android.content.ContentValues().apply {
                            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, safeName)
                            put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
                            put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                        }
                        val uri = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                        // Only mark the entry complete after every byte landed; a null
                        // stream or a partial write deletes the entry and reports failure.
                        if (!writeBytesToStream({ ctx.contentResolver.openOutputStream(uri, "w") }, bytes)) {
                            runCatching { ctx.contentResolver.delete(uri, null, null) }
                            return@runCatching false
                        }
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
                    // MediaStore failed: fall through to the share-sheet fallback below.
                }
                val shared = runCatching {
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
                }.isSuccess
                if (!shared) {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(ctx, L("تعذر حفظ الملف", "Could not save the file"), android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    fun downloadArtifact(item: WorkArtifactItem, index: Int) {
        if (busyId.isNotEmpty()) return
        // Known size from metadata: refuse immediately instead of streaming a huge file.
        if (checkArtifactSize(-1L, item.byteSize) != null) {
            android.widget.Toast.makeText(ctx, L("الملف أكبر من الحد المسموح للتنزيل", "File is over the download size limit"), android.widget.Toast.LENGTH_LONG).show()
            return
        }
        busyId = item.id
        scope.launch {
            try {
                when (val res = fetchWorkArtifactBytes(item.id)) {
                    is ArtifactFetchResult.Auth -> android.widget.Toast.makeText(
                        ctx,
                        L("انتهت الجلسة، سجّل الدخول وحاول مجدداً", "Session expired, sign in and try again"),
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                    is ArtifactFetchResult.TooLarge -> android.widget.Toast.makeText(
                        ctx,
                        L("الملف أكبر من الحد المسموح للتنزيل", "File is over the download size limit"),
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                    is ArtifactFetchResult.Network -> android.widget.Toast.makeText(
                        ctx,
                        L("تعذر التنزيل، تحقق من الاتصال وحاول مجدداً", "Download failed, check your connection and try again"),
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                    is ArtifactFetchResult.Ok -> saveAndShareArtifact(res.bytes, res.mime, item, index)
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
        workRefundNote(view.status, view.refundStatus, view.refundedCredits)?.let { refundNote ->
            Text(refundNote, color = Muted, fontSize = 12.5.sp)
        }
        if (!done && !failed && view.pollError != null && view.status != "INVALID") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = view.pollError!!,
                    color = Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = L("إعادة المحاولة", "Retry"),
                    color = Ink,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Line, RoundedCornerShape(8.dp))
                        .clickable { retryTick++ }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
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
    // Keyed by job + quoted price only: a server re-emit of the same approval (new expiresAt,
    // status flicker) must NOT re-enable the buttons. A new price is a new quote and resets.
    var answered by remember(work.jobId, work.quote?.amount) { mutableStateOf(false) }
    // Immediate in-flight lock: tapping Start/Cancel disables both buttons until the request lands.
    // (The server must still enforce a single AWAITING_APPROVAL -> APPROVED/CANCELLED transition.)
    var inFlight by remember(work.jobId, work.quote?.amount) { mutableStateOf(false) }
    val waiting = work.status == "AWAITING_APPROVAL"

    LaunchedEffect(waiting) {
        if (!waiting) return@LaunchedEffect
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }

    val expired = isQuoteExpired(work.quote, now)
    val canAnswer = waiting && isLatest && !expired && !answered && !inFlight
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

            if (waiting && expired && work.quote == null) {
                Text(
                    text = L("انتهت صلاحية العرض — اطلب عرض سعر جديد", "Quote expired — request a new quote"),
                    color = Muted,
                    fontSize = 12.5.sp,
                )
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
                                            inFlight = true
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
                                            inFlight = true
                                            onApprove()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        } else {
                            Text(
                                text = if (expired) L("انتهت صلاحية العرض — اطلب عرض سعر جديد", "Quote expired — request a new quote") else L("تم الرد", "Answered"),
                                color = Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    if (canAnswer) {
                        Text(
                            text = L("ما بينخصم شي قبل ما تضغط ابدأ. وإذا فشل التنفيذ بعد الخصم، راجع تفاصيل الرصيد.", "Nothing is charged until you tap Start. If execution fails after a charge, check your balance details."),
                            color = Muted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            workRefundNote(work.status, work.refundStatus, work.refundedCredits)?.let { refundNote ->
                Text(refundNote, color = Muted, fontSize = 12.5.sp)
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
internal fun stageHtml(raw: String): String? {
    val src = raw.trim()
    if (src.length < 24 || src.length > 160_000 || !src.contains("</html>", ignoreCase = true)) return null
    var body = src
        .replace(Regex("""<script\b[^>]*\bsrc\s*=[^>]*>[\s\S]*?</script>""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""<iframe\b[\s\S]*?</iframe>""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""</?(?:iframe|object|embed|base|meta|link|frame|frameset)\b[^>]*>""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""javascript\s*:""", RegexOption.IGNORE_CASE), "")
        // Inline event handlers are a straight prompt-injection path into the NajeStage
        // bridge; stagedoc.js wires interactivity via addEventListener instead, so static
        // on* attributes are dropped here and in the page() runtime sanitizer alike.
        .replace(Regex("""\son\w+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)""", RegexOption.IGNORE_CASE), "")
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

/** Max renderer-restart attempts for one StageWeb before it gives up with an error card. */
internal const val MAX_STAGE_RENDER_RETRIES = 2
/** Backoff before a renderer restart grows linearly (1s, then 2s) to avoid a crash loop. */
internal fun stageRenderBackoffMs(crashCount: Int): Long = 1000L * crashCount.coerceAtLeast(1)

/**
 * Runtime-output sanitizer for StageRuntime.page: the final document only exists inside
 * the WebView (generated by stagedoc.js), so this JS runs on the output right before
 * document.write and mirrors the stageHtml() policy — drop external scripts,
 * sub-frames/objects, inline event handlers and javascript: URLs. Our own CSP meta and
 * bridge script are injected afterwards, so injected markup cannot smuggle its own CSP.
 */
internal const val STAGE_DOC_SANITIZER_JS =
    "d=d.replace(/<script\\b[^>]*\\bsrc\\s*=[^>]*>[\\s\\S]*?<\\/script\\s*>/gi,\"\");" +
        "d=d.replace(/<\\/?(?:iframe|object|embed|base|link|meta|frame|frameset)\\b[^>]*>/gi,\"\");" +
        "d=d.replace(/\\son\\w+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)/gi,\"\");" +
        "d=d.replace(/javascript\\s*:/gi,\"\");"

/**
 * Pure host-page builder behind StageRuntime.page (split out for tests): assembles the
 * wrapper page that runs stageDocument(raw, host) and writes the sanitized result.
 */
internal fun buildStageHostPage(
    raw: String,
    host: JSONObject,
    docJs: String,
    threeJs: String?,
    bridge: String = "<script>addEventListener('message',function(e){var d=e.data;if(!d||d.najeStage!==1)return;try{if(typeof d.h==='number'&&isFinite(d.h)&&d.h>0)NajeStage.h(Math.round(d.h));if(d.action)NajeStage.act(JSON.stringify(d))}catch(x){}});</script>",
    cspMeta: String = "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src https: data:; font-src data:; media-src data:; connect-src 'none'; frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'\">",
): String {
    return "<!doctype html><html><head><meta charset=\"utf-8\"></head><body>" +
        (threeJs?.let { "<script id=\"naje-three-src\" type=\"text/plain\">" + it.replace("</script", "<\\/script", ignoreCase = true) + "</script>" } ?: "") +
        "<script>" + docJs.replace("</script", "<\\/script", ignoreCase = true) + "</script>" +
        "<script>(function(){var B=" + JSONObject.quote(bridge) + ";var CSP=" + JSONObject.quote(cspMeta) +
        ";var raw=" + JSONObject.quote(raw) + ";var host=" + host +
        ";var t=document.getElementById('naje-three-src');if(t)host.threeScript=t.textContent;" +
        "var d=NajeStageDoc.stageDocument(raw,host);if(!d)return;d=String(d);" + STAGE_DOC_SANITIZER_JS +
        "if(/<\\/head\\s*>/i.test(d)){d=d.replace(/<\\/head\\s*>/i,function(){return CSP+'</head>'})}" +
        "else if(/<head[^>]*>/i.test(d)){d=d.replace(/<head[^>]*>/i,function(m){return m+CSP})}" +
        "else if(/<html[^>]*>/i.test(d)){d=d.replace(/<html[^>]*>/i,function(m){return m+'<head>'+CSP+'</head>'})}" +
        "else{d='<head>'+CSP+'</head>'+d}" +
        "d=d.replace(/<\\/head\\s*>/i,function(){return B+'</head>'});" +
        "document.open();document.write(d);document.close();})();</script></body></html>"
}

/**
 * Decides whether a WebView subresource load may hit the network. Only the stage's own
 * base host plus https hosts already present in the user turn's attachments (user-supplied
 * images) are allowed; everything else — including arbitrary model-authored https pixels —
 * is blocked. data/blob/about never touch the network.
 */
internal fun isStageSubresourceAllowed(scheme: String?, host: String?, allowedHosts: Set<String>): Boolean {
    val s = scheme?.lowercase() ?: return false
    if (s == "data" || s == "blob" || s == "about") return true
    if (s != "https") return false
    val h = host?.lowercase()?.trim().orEmpty()
    if (h.isEmpty()) return false
    if (h == "stage.invalid") return true
    return h in allowedHosts
}

/** https hosts referenced by the answering turn's attachments (data: URLs carry no host). */
internal fun stageAttachmentHosts(atts: List<JSONObject>): Set<String> {
    val out = mutableSetOf<String>()
    for (a in atts) {
        val raw = a.optString("dataUrl").ifBlank { a.optString("url") }.ifBlank { a.optString("src") }.trim()
        if (raw.startsWith("https://", ignoreCase = true)) {
            runCatching { java.net.URI(raw).host?.lowercase() }.getOrNull()
                ?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        }
    }
    return out
}

/** Cap for stage bridge text payloads (send text, attach prompt, toast). */
internal const val MAX_STAGE_TEXT_LEN = 4000
/** Cap for stage bridge data payloads (attach dataUrl, download payload) in chars. */
internal const val MAX_STAGE_DATA_LEN = 15_000_000
/** Sliding-window rate limit for sensitive bridge actions per stage instance. */
internal const val MAX_STAGE_SENSITIVE_ACTIONS = 5
internal const val STAGE_SENSITIVE_WINDOW_MS = 60_000L

/** A sensitive bridge request waiting for explicit user confirmation in Compose UI. */
internal data class StagePendingAction(
    val action: String, // "send" | "attach" | "download"
    val title: String,
    val details: String,
    val accept: () -> Unit,
)

/** Data-only verdict for one NajeStage.act call (execution stays in StageHeight). */
internal sealed interface StageActionDecision {
    data object Ignore : StageActionDecision
    data class Toast(val text: String) : StageActionDecision
    data class Copy(val text: String) : StageActionDecision
    data class Preview(val src: String) : StageActionDecision
    data class Save(val key: String, val value: Any?) : StageActionDecision
    data class Sensitive(val action: String, val text: String, val data: String, val filename: String, val mime: String) : StageActionDecision
    data class Reject(val message: String) : StageActionDecision
}

/** Sliding-window limiter for sensitive bridge actions; nowMs is injectable for tests. */
internal class StageActionRateLimiter(
    private val maxActions: Int = MAX_STAGE_SENSITIVE_ACTIONS,
    private val windowMs: Long = STAGE_SENSITIVE_WINDOW_MS,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val hits = ArrayDeque<Long>()
    @Synchronized fun tryAcquire(): Boolean {
        val now = nowMs()
        while (hits.isNotEmpty() && now - hits.first() > windowMs) hits.removeFirst()
        if (hits.size >= maxActions) return false
        hits.addLast(now)
        return true
    }
}

internal fun sanitizeStageFileName(rawName: String, fallback: String): String =
    rawName.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").take(80).ifBlank { fallback }

/**
 * Classifies one NajeStage.act payload. Sensitive actions (send/attach/download execute
 * real app behavior) return Sensitive so the UI must confirm; everything else stays
 * immediate. Oversized data payloads are rejected, never truncated (truncation corrupts
 * base64). Never exposes model/vendor names; messages are plain Arabic/English via L().
 */
internal fun classifyStageAction(d: JSONObject, stageId: String): StageActionDecision {
    return when (d.optString("action")) {
        "toast" -> {
            val t = d.optString("text").trim().takeIf { it.isNotEmpty() } ?: return StageActionDecision.Ignore
            StageActionDecision.Toast(t.take(MAX_STAGE_TEXT_LEN))
        }
        "copy" -> {
            if (!d.has("text") || d.opt("text") !is String) return StageActionDecision.Ignore
            val t = d.optString("text")
            if (t.isEmpty()) return StageActionDecision.Ignore
            StageActionDecision.Copy(t.take(100_000))
        }
        "preview" -> {
            val src = d.optString("data")
                .takeIf { Regex("^(?:data:image/|https?://)", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                ?: return StageActionDecision.Ignore
            StageActionDecision.Preview(src)
        }
        "save" -> {
            val k = d.optString("key").takeIf { it.isNotEmpty() && stageId.isNotEmpty() }
                ?: return StageActionDecision.Ignore
            StageActionDecision.Save(k, d.opt("value"))
        }
        "send" -> {
            val t = d.optString("text").trim().takeIf { it.isNotEmpty() } ?: return StageActionDecision.Ignore
            StageActionDecision.Sensitive(action = "send", text = t.take(MAX_STAGE_TEXT_LEN), data = "", filename = "", mime = "")
        }
        "attach" -> {
            val dataUrl = d.optString("data").takeIf { it.isNotEmpty() } ?: return StageActionDecision.Ignore
            if (stageDataUrlTooLarge(dataUrl) || dataUrl.length > MAX_STAGE_DATA_LEN) {
                return StageActionDecision.Reject(L("المرفق أكبر من الحد المسموح", "Attachment is over the size limit"))
            }
            val mime = normalizeStageAttachMime(d.optString("mime").ifBlank { "image/png" })
                ?: return StageActionDecision.Reject(L("نوع الملف غير مدعوم للإرفاق", "File type is not supported for attach"))
            val name = sanitizeStageFileName(d.optString("filename").ifBlank { "naje-result.png" }, "naje-result.png")
            val prompt = if (d.has("text") && d.opt("text") is String) d.optString("text").take(MAX_STAGE_TEXT_LEN) else ""
            StageActionDecision.Sensitive(action = "attach", text = prompt, data = dataUrl, filename = name, mime = mime)
        }
        "download" -> {
            val payload = d.optString("data").takeIf { it.isNotEmpty() } ?: return StageActionDecision.Ignore
            if (stageDataUrlTooLarge(payload) || payload.length > MAX_STAGE_DATA_LEN) {
                return StageActionDecision.Reject(L("الملف أكبر من الحد المسموح", "File is over the size limit"))
            }
            val name = sanitizeStageFileName(d.optString("filename").ifBlank { "naje-export.txt" }, "naje-export.txt")
            StageActionDecision.Sensitive(action = "download", text = "", data = payload, filename = name, mime = d.optString("mime"))
        }
        else -> StageActionDecision.Ignore
    }
}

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
        private set
    /** naje.toast: routes to Android Snackbar inside WebChatScreen (Toast fallback elsewhere). */
    var toast: ((String, StageToastKind) -> Unit)? = null
        private set
    /** naje.attach: attaches generated stage asset into the chat composer. */
    var attach: ((name: String, mimeType: String, dataUrl: String, prompt: String) -> Unit)? = null
        private set
    /** Scope that owns the current handlers (see bind/unbind). Stale screens must not clear a newer chat's handlers. */
    var scopeId: String? = null
        private set

    /**
     * Bind one chat's handlers. Replaces any previous binding: the newest visible chat wins,
     * and [unbindStageHandlers] only clears when the scope (and the exact lambdas) still match,
     * so a late dispose from an old screen cannot steal or drop the live chat's handlers.
     */
    fun bindStageHandlers(
        scopeId: String,
        send: ((String) -> Unit)?,
        toast: ((String, StageToastKind) -> Unit)?,
        attach: ((name: String, mimeType: String, dataUrl: String, prompt: String) -> Unit)?,
    ) {
        this.scopeId = scopeId
        this.send = send
        this.toast = toast
        this.attach = attach
    }

    fun unbindStageHandlers(
        scopeId: String,
        send: ((String) -> Unit)? = null,
        toast: ((String, StageToastKind) -> Unit)? = null,
        attach: ((name: String, mimeType: String, dataUrl: String, prompt: String) -> Unit)? = null,
    ) {
        if (this.scopeId != scopeId) return
        if (send != null && this.send !== send) return
        if (toast != null && this.toast !== toast) return
        if (attach != null && this.attach !== attach) return
        this.scopeId = null
        this.send = null
        this.toast = null
        this.attach = null
    }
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
        // The generated document is sanitized + CSP-injected at runtime inside
        // buildStageHostPage; never document.write() raw stageDocument output.
        return buildStageHostPage(raw = raw, host = host, docJs = js, threeJs = three, bridge = BRIDGE, cspMeta = stageCsp)
    }
}
/** The files/images of the user turn a stage answers (MessageBubble.stageAttachments): https/data URLs only. */
val LocalStageAttachments = androidx.compose.runtime.compositionLocalOf<List<JSONObject>> { emptyList() }

/**
 * Chat-scoped stage handlers. The visible chat provides these; [StageRuntime] globals are only
 * the fallback for hosts without a chat scope. Preferring the scoped handlers keeps a stage from
 * an old/background chat from sending text or attachments into the wrong conversation.
 */
internal data class StageHandlers(
    val send: ((String) -> Unit)? = null,
    val toast: ((String, StageToastKind) -> Unit)? = null,
    val attach: ((name: String, mimeType: String, dataUrl: String, prompt: String) -> Unit)? = null,
)
internal val LocalStageHandlers = androidx.compose.runtime.compositionLocalOf { StageHandlers() }

private fun Color.toCssHex(): String {
    val argb = toArgb()
    val a = (argb ushr 24) and 0xff
    val r = (argb ushr 16) and 0xff
    val g = (argb ushr 8) and 0xff
    val b = argb and 0xff
    return if (a == 255) String.format(java.util.Locale.US, "#%02x%02x%02x", r, g, b)
    else String.format(java.util.Locale.US, "rgba(%d,%d,%d,%.3f)", r, g, b, a / 255.0)
}

/** Max data-URL length accepted from a stage (~15MB encoded, ~11MB decoded). Larger payloads are refused before any decode. */
internal const val STAGE_DATA_URL_MAX_CHARS = 15_000_000

internal fun stageDataUrlTooLarge(payload: String): Boolean = payload.length > STAGE_DATA_URL_MAX_CHARS

/**
 * MIME types a stage may attach into the composer. SVG/HTML are excluded: active content must
 * not slip silently into the chat as an "attached result".
 */
internal fun normalizeStageAttachMime(rawMime: String): String? {
    val m = rawMime.substringBefore(';').trim().lowercase()
    if (m == "image/svg+xml" || m == "application/svg+xml" || m == "text/html") return null
    if (m.startsWith("image/")) return m
    if (m in setOf("application/pdf", "text/plain", "text/csv", "text/markdown", "application/json")) return m
    return null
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
    // Cheap length gate on the caller thread: never regex/decode a huge payload on the main thread.
    if (stageDataUrlTooLarge(payload)) {
        main.post { onToast(if (Lang.en) "File is too large to download" else "الملف كبير جداً ولا يمكن تنزيله", StageToastKind.INFO) }
        return
    }

    AppScope.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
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
            }.getOrNull()
                ?: run {
                    main.post { onToast(if (Lang.en) "Could not download this file" else "تعذر تنزيل هذا الملف", StageToastKind.INFO) }
                    return@launch
                }
        } else if (!STAGE_UNSAFE_SCHEME_RX.containsMatchIn(payload)) {
            mime = if (STAGE_SAFE_MIME_RX.containsMatchIn(rawMime)) rawMime else "text/plain;charset=utf-8"
            bytes = payload.toByteArray(Charsets.UTF_8)
        } else {
            return@launch
        }
        // Bound in-memory stage downloads (the bridge path pre-checks this in
        // classifyStageAction; the diagram path sends small sanitized SVG).
        if (bytes.size > MAX_STAGE_DATA_LEN) {
            main.post { onToast(L("الملف أكبر من الحد المسموح", "File is over the size limit"), StageToastKind.INFO) }
            return@launch
        }
        // Active content must never be saved as-is: HTML downloads as .txt, SVG is re-sanitized first.
        val baseMime = mime.substringBefore(';').trim().lowercase().ifBlank { "application/octet-stream" }
        var outName = safeName
        var outMime = baseMime
        var outBytes = bytes
        if (baseMime == "text/html") {
            outMime = "text/plain;charset=utf-8"
            outName = safeName.replace(Regex("\\.html?$", RegexOption.IGNORE_CASE), ".txt")
                .let { renamed -> if (renamed == safeName) "$safeName.txt" else renamed }
        } else if (baseMime == "image/svg+xml" || baseMime == "application/svg+xml") {
            val clean = runCatching { sanitizeSvgMarkup(bytes.toString(Charsets.UTF_8)) }.getOrNull()
            if (clean == null) {
                main.post { onToast(if (Lang.en) "This file was blocked for safety" else "تم حظر هذا الملف لأسباب تتعلق بالسلامة", StageToastKind.INFO) }
                return@launch
            }
            outBytes = clean.toByteArray(Charsets.UTF_8)
        }
        if (outBytes.size > MAX_STAGE_DATA_LEN) {
            main.post { onToast(L("الملف أكبر من الحد المسموح", "File is over the size limit"), StageToastKind.INFO) }
            return@launch
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val savedToDownloads = runCatching {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Downloads.DISPLAY_NAME, outName)
                    put(android.provider.MediaStore.Downloads.MIME_TYPE, outMime)
                    put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = c.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                // Only mark the entry complete after every byte landed; a null stream or
                // a partial write deletes the entry instead of reporting success.
                if (!writeBytesToStream({ c.contentResolver.openOutputStream(uri, "w") }, outBytes)) {
                    runCatching { c.contentResolver.delete(uri, null, null) }
                    return@runCatching false
                }
                values.clear()
                values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                c.contentResolver.update(uri, values, null, null)
                true
            }.getOrDefault(false)
            if (savedToDownloads) {
                main.post { onToast(if (Lang.en) "Downloaded $outName" else "تم تنزيل $outName", StageToastKind.SUCCESS) }
                return@launch
            }
        }
        runCatching {
            val dir = java.io.File(c.cacheDir, "docs").apply { mkdirs() }
            val f = java.io.File(dir, outName).apply { writeBytes(outBytes) }
            val uri = androidx.core.content.FileProvider.getUriForFile(c, c.packageName + ".files", f)
            val intent = android.content.Intent.createChooser(
                android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType(outMime)
                    .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                outName,
            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(intent)
        }
    }
}

/** Height + the v7 bridge actions (send/ask, toast, copy, download, preview, attach, save). Nothing else reaches the app. */
internal class StageHeight(
    private val onH: (Int) -> Unit,
    private val ctx: android.content.Context? = null,
    private val stageId: String = "",
    private val onPreview: ((String) -> Unit)? = null,
    private val onCloseFull: (() -> Unit)? = null,
    private val onToast: ((String, StageToastKind) -> Unit)? = null,
    private val onRequestConfirm: ((StagePendingAction) -> Unit)? = null,
    private val rateLimiter: StageActionRateLimiter = StageActionRateLimiter(),
    /** Chat-scoped handlers (preferred); the StageRuntime globals are the fallback. */
    private val onSend: ((String) -> Unit)? = null,
    private val onAttach: ((name: String, mimeType: String, dataUrl: String, prompt: String) -> Unit)? = null,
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

    /** Executes an already user-confirmed sensitive op. Fullscreen closes only on real success. */
    private fun executeSensitiveOp(c: android.content.Context, op: StageActionDecision.Sensitive) {
        when (op.action) {
            "send" -> {
                val sender = onSend ?: StageRuntime.send
                if (sender != null) {
                    sender(op.text)
                    onCloseFull?.invoke()
                } else {
                    showToast(c, L("تعذر الإرسال", "Could not send"), StageToastKind.INFO)
                }
            }
            "attach" -> {
                if (stageDataUrlTooLarge(op.data)) {
                    showToast(c, L("الملف كبير جداً ولا يمكن إرفاقه", "File is too large to attach"), StageToastKind.INFO)
                    return
                }
                val safeMime = normalizeStageAttachMime(op.mime)
                if (safeMime == null) {
                    showToast(c, L("نوع الملف غير مدعوم للإرفاق", "File type is not supported for attach"), StageToastKind.INFO)
                    return
                }
                val attacher = onAttach ?: StageRuntime.attach
                if (attacher != null) {
                    attacher(op.filename, safeMime, op.data, op.text)
                    onCloseFull?.invoke()
                    showToast(c, L("تم إرفاق النتيجة في صندوق الدردشة", "Result attached to chat box"), StageToastKind.SUCCESS)
                } else {
                    showToast(c, L("تعذر الإرفاق هنا", "Cannot attach here"), StageToastKind.INFO)
                }
            }
            "download" -> downloadStagePayload(c, op.data, op.filename, op.mime, main) { msg, kind -> showToast(c, msg, kind) }
        }
    }

    @android.webkit.JavascriptInterface fun act(json: String) {
        val d = runCatching { JSONObject(json) }.getOrNull() ?: return
        val c = ctx ?: return
        val decision = classifyStageAction(d, stageId)
        main.post {
            when (decision) {
                is StageActionDecision.Ignore -> Unit
                is StageActionDecision.Reject -> showToast(c, decision.message, StageToastKind.INFO)
                is StageActionDecision.Toast -> showToast(c, decision.text, StageToastKind.INFO)
                is StageActionDecision.Copy -> {
                    (c.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager)
                        ?.setPrimaryClip(android.content.ClipData.newPlainText("naje", decision.text))
                    showToast(c, L("تم النسخ بنجاح", "Copied successfully"), StageToastKind.SUCCESS)
                }
                is StageActionDecision.Preview -> onPreview?.invoke(decision.src)
                is StageActionDecision.Save -> StageRuntime.writeSavedState(c, stageId, decision.key, decision.value)
                is StageActionDecision.Sensitive -> {
                    // Any page script (including prompt-injected content) can call act(), so
                    // send/attach/download never run straight from JS: rate-limit, then ask
                    // the Compose UI for explicit confirmation. Fail closed when no UI is wired.
                    if (!rateLimiter.tryAcquire()) {
                        showToast(c, L("طلبات كثيرة، حاول بعد قليل", "Too many requests, try again shortly"), StageToastKind.INFO)
                    } else {
                        val op = decision
                        val pending = when (op.action) {
                            "send" -> StagePendingAction(
                                action = "send",
                                title = L("إرسال رسالة؟", "Send message?"),
                                details = op.text.take(200),
                                accept = { executeSensitiveOp(c, op) },
                            )
                            "attach" -> StagePendingAction(
                                action = "attach",
                                title = L("إرفاق النتيجة؟", "Attach result?"),
                                details = op.filename,
                                accept = { executeSensitiveOp(c, op) },
                            )
                            else -> StagePendingAction(
                                action = "download",
                                title = L("تنزيل الملف؟", "Download file?"),
                                details = op.filename,
                                accept = { executeSensitiveOp(c, op) },
                            )
                        }
                        val handler = onRequestConfirm
                        if (handler != null) handler(pending)
                        else showToast(c, L("هذا الإجراء يتطلب تأكيداً", "This action needs confirmation"), StageToastKind.INFO)
                    }
                }
            }
        }
    }
}

@android.annotation.SuppressLint("SetJavaScriptEnabled")
@Composable private fun StageWeb(
    html: String,
    hostPayload: String,
    modifier: Modifier,
    stageId: String = "",
    allowedNetHosts: Set<String> = emptySet(),
    onHeight: (Int) -> Unit,
    onPreview: (String) -> Unit,
    onCloseFull: (() -> Unit)? = null,
    onToast: (String, StageToastKind) -> Unit,
    onSend: ((String) -> Unit)? = null,
    onAttach: ((name: String, mimeType: String, dataUrl: String, prompt: String) -> Unit)? = null,
) {
    var epoch by remember { mutableIntStateOf(0) }
    // Bounded renderer recovery: repeated crashes of the same content stop auto-reloading
    // and surface an error card with manual retry instead of looping forever.
    var crashCount by remember { mutableIntStateOf(0) }
    var renderDead by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<StagePendingAction?>(null) }
    val heightState by rememberUpdatedState(onHeight)
    val previewState by rememberUpdatedState(onPreview)
    val closeState by rememberUpdatedState(onCloseFull)
    val toastState by rememberUpdatedState(onToast)
    val netHosts by rememberUpdatedState(allowedNetHosts)
    val sendState by rememberUpdatedState(onSend)
    val attachState by rememberUpdatedState(onAttach)
    if (renderDead) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(glassFill())
                .border(1.dp, glassLine(), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = L("تعطل عرض البيئة التفاعلية", "The interactive stage failed to render"),
                color = Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = L("المحتوى يسبب عطلاً متكرراً. يمكنك إعادة المحاولة.", "Its content keeps crashing the renderer. You can retry."),
                color = Muted,
                fontSize = 12.sp,
            )
            TextButton(onClick = { crashCount = 0; renderDead = false; epoch++ }) {
                Text(L("إعادة المحاولة", "Retry"))
            }
        }
    } else key(epoch) {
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
                        onRequestConfirm = { pendingAction = it },
                        onSend = if (sendState != null) ({ t: String -> sendState?.invoke(t) }) else null,
                        onAttach = if (attachState != null) ({ n: String, m: String, d: String, p: String -> attachState?.invoke(n, m, d, p) }) else null,
                    ),
                    "NajeStage",
                )
                // Single WebViewClient: assigning twice would silently drop the first one's
                // policy, so every override lives here exactly once. Do not add a second
                // assignment; extend this object instead.
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: android.webkit.WebView?, r: android.webkit.WebResourceRequest?) = true
                    override fun shouldInterceptRequest(v: android.webkit.WebView?, r: android.webkit.WebResourceRequest?): android.webkit.WebResourceResponse? {
                        // Independent of the page CSP: only data/blob/about and allowlisted
                        // https hosts may load; arbitrary model-authored https (tracking
                        // pixels, untrusted content) is blocked at the network layer.
                        if (isStageSubresourceAllowed(r?.url?.scheme, r?.url?.host, netHosts)) return null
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
                        val main = android.os.Handler(android.os.Looper.getMainLooper())
                        if (crashCount >= MAX_STAGE_RENDER_RETRIES) {
                            main.post { renderDead = true }
                        } else {
                            crashCount++
                            main.postDelayed({ epoch++ }, stageRenderBackoffMs(crashCount))
                        }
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
    val actionRequest = pendingAction
    if (actionRequest != null) {
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(actionRequest.title) },
            text = { Text(actionRequest.details) },
            confirmButton = {
                TextButton(onClick = { pendingAction = null; actionRequest.accept() }) {
                    Text(L("تأكيد", "Confirm"))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) {
                    Text(L("إلغاء", "Cancel"))
                }
            },
        )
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

/**
 * Interactive stage (naje-stage) html freshness.
 * Inline html is rebuilt fresh only when a reset happened after the last fullscreen close;
 * a close re-reads the saved state so dialog progress carries over to the inline view.
 */
internal fun stageInlineFresh(reset: Int, syncAtReset: Int, closeSync: Int): Boolean =
    reset > 0 && syncAtReset == closeSync

/** Fullscreen html is fresh only when a reset happened after the dialog opened (keeps continuity otherwise). */
internal fun stageFullFresh(reset: Int, resetAtOpen: Int): Boolean = reset != resetAtOpen

/** AI Studio v7 ReplyStage: glass card, frosted header (title · إعادة ضبط · تكبير), live loading card, glass fullscreen. */
@Composable private fun StageCard(raw: String) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val atts = LocalStageAttachments.current
    val dark = IsDark; val rtl = !Lang.en
    val screenW = LocalConfiguration.current.screenWidthDp
    var reset by remember { mutableIntStateOf(0) }
    var closeSync by remember { mutableIntStateOf(0) }
    var syncAtReset by remember { mutableIntStateOf(0) }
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
    val html = remember(raw, reset, closeSync) {
        if (stageHtml(raw) == null) null
        else (StageRuntime.page(ctx, raw, dark, rtl, atts, paletteJson, fresh = stageInlineFresh(reset, syncAtReset, closeSync)) ?: stageHtml(raw))
    }
    // Subresource allowlist for the WebView client: user-turn attachment hosts only.
    val allowedHosts = remember(atts) { stageAttachmentHosts(atts) }
    var full by remember { mutableStateOf(false) }
    fun doReset() { StageRuntime.clearSavedState(ctx, sid); syncAtReset = closeSync; reset++ }
    fun closeFull() { closeSync++; full = false }
    var previewSrc by remember { mutableStateOf<String?>(null) }
    var height by remember { mutableIntStateOf(if (screenW < 520) 320 else 360) }
    val title = remember(raw) { stageTitle(raw) ?: L("بيئة تفاعلية حية", "Live interactive stage") }
    val shape = RoundedCornerShape(16.dp)
    val fullSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scopedToastHandler = LocalStageHandlers.current.toast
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
            val handler = scopedToastHandler ?: StageRuntime.toast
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
            BarBtn(Icons.Outlined.Refresh, null) { doReset() }
            BarBtn(Icons.Outlined.OpenInFull, L("تكبير", "Expand")) { full = true }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(glassLine()))
        // Single live WebView: the inline one is parked while fullscreen owns the stage (same stageId).
        if (!full) key(reset) {
            val scoped = LocalStageHandlers.current
            StageWeb(
                html = html,
                hostPayload = hostPayload,
                modifier = Modifier.fillMaxWidth().height(height.dp),
                stageId = sid,
                allowedNetHosts = allowedHosts,
                onHeight = { height = it },
                onPreview = { previewSrc = it },
                onCloseFull = null,
                onToast = { m, k -> dispatchToast(m, k) },
                onSend = scoped.send,
                onAttach = scoped.attach,
            )
        }
    }
    if (full) {
        val resetAtOpen = remember(raw) { reset }
        val fullHtml = remember(raw, reset) {
            StageRuntime.page(ctx, raw, dark, rtl, atts, paletteJson, fresh = stageFullFresh(reset, resetAtOpen)) ?: html
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { closeFull() },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (IsDark) Color(0xEB0C0D10) else Color(0xEBF8F9FA))
                    .systemBarsPadding()
                    .onPreviewKeyEvent {
                        if (it.key == Key.Escape && it.type == KeyEventType.KeyUp) { closeFull(); true } else false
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
                                .clickable { doReset() }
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
                                .clickable { closeFull() }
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
                        val scopedFull = LocalStageHandlers.current
                        StageWeb(
                            html = fullHtml,
                            hostPayload = hostPayload,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            stageId = sid,
                            allowedNetHosts = allowedHosts,
                            onHeight = { },
                            onPreview = { previewSrc = it },
                            onCloseFull = { closeFull() },
                            onToast = { m, k -> dispatchToast(m, k) },
                            onSend = scopedFull.send,
                            onAttach = scopedFull.attach,
                        )
                    }
                }
                SnackbarHost(fullSnackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
            }
        }
    }
    previewSrc?.let { src -> DeckViewer(listOf(src), 0) { previewSrc = null } }
}

/** AskForm field key: the explicit `id`, or the positional `f<i>` fallback used by render + submit. */
internal fun askFieldId(f: JSONObject?, index: Int): String = f?.optString("id", "f$index") ?: "f$index"

/** True when any required field has no answer. Uses [askFieldId] so an id-less required field stays answerable. */
internal fun askFormMissing(fields: JSONArray, vals: Map<String, String>): Boolean =
    (0 until fields.length()).any { i ->
        val f = fields.optJSONObject(i)
        f != null && f.optBoolean("required") && vals[askFieldId(f, i)].isNullOrBlank()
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
        val missing = askFormMissing(fields, vals)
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

/** Quiz answer index: `answer` wins, else `answer_index`, else 0. */
internal fun quizAnswerIndex(q: JSONObject?): Int {
    if (q == null) return 0
    return if (q.has("answer")) q.optInt("answer", 0) else q.optInt("answer_index", 0)
}

internal fun quizQuestionText(q: JSONObject?): String =
    q?.optString("q")?.ifBlank { q.optString("question") }.orEmpty()

/** One wrongly answered quiz question, with the user's pick and the right option resolved to text. */
internal data class QuizMistake(val number: Int, val question: String, val yours: String, val correct: String)

/** Wrongly answered questions in order (1-based numbers), capped at [max] entries. */
internal fun quizMistakes(qs: JSONArray, answers: Map<Int, Int>, max: Int = 10): List<QuizMistake> {
    val out = ArrayList<QuizMistake>()
    for (idx in 0 until qs.length()) {
        if (out.size >= max) break
        val q = qs.optJSONObject(idx) ?: continue
        val ans = quizAnswerIndex(q)
        if ((answers[idx] ?: -1) == ans) continue
        val opts = q.optJSONArray("options")
        fun optText(k: Int): String = opts?.optString(k)?.takeIf { it.isNotBlank() }
            ?: if (k < 0) "—" else "#${k + 1}"
        out += QuizMistake(idx + 1, quizQuestionText(q).ifBlank { "#${idx + 1}" }, optText(answers[idx] ?: -1), optText(ans))
    }
    return out
}

/** «Review my mistakes» message: score plus each mistake's question, the user's pick, and the right answer. */
internal fun quizReviewMessage(qs: JSONArray, answers: Map<Int, Int>, score: Int, en: Boolean): String = buildString {
    if (en) {
        append("Finished the quiz ($score/${qs.length()}). Go over the ones I missed.")
        val wrong = quizMistakes(qs, answers)
        if (wrong.isEmpty()) append(" I got everything right.")
        else for (m in wrong) {
            append("\n• Q${m.number}: ${m.question}\n  my answer: ${m.yours}\n  correct: ${m.correct}")
        }
        val rest = (0 until qs.length()).count { val q = qs.optJSONObject(it); q != null && (answers[it] ?: -1) != quizAnswerIndex(q) } - wrong.size
        if (rest > 0) append("\n• (+$rest more missed)")
    } else {
        append("خلّصت الاختبار ($score/${qs.length()}). راجع معي الأسئلة اللي غلطت فيها.")
        val wrong = quizMistakes(qs, answers)
        if (wrong.isEmpty()) append(" كل إجاباتي صحيحة.")
        else for (m in wrong) {
            append("\n• س${m.number}: ${m.question}\n  إجابتي: ${m.yours}\n  الصحيحة: ${m.correct}")
        }
        val rest = (0 until qs.length()).count { val q = qs.optJSONObject(it); q != null && (answers[it] ?: -1) != quizAnswerIndex(q) } - wrong.size
        if (rest > 0) append("\n• (+$rest أسئلة أخرى غلطت فيها)")
    }
}.trim()

/** Learn with NAJE quiz: one question at a time, the right answer explains itself, a score at the end. */
@Composable fun QuizCard(j: JSONObject) {
    val qs = j.optJSONArray("questions") ?: return; if (qs.length() == 0) return
    val reply = LocalReply.current; val view = rememberView()
    var i by rememberSaveable { mutableIntStateOf(0) }; var pick by rememberSaveable { mutableIntStateOf(-1) }; var score by rememberSaveable { mutableIntStateOf(0) }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).tile(18.dp).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(j.optString("title", L("اختبر نفسك", "Quick quiz")), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f).semantics { heading() })
            Text("${minOf(i + 1, qs.length())}/${qs.length()}", color = Muted, fontSize = 12.sp) }
        LinearProgressIndicator({ (i + if (pick >= 0) 1 else 0).toFloat() / qs.length() }, Modifier.fillMaxWidth().padding(vertical = 10.dp).height(3.dp).clip(CircleShape), color = Accent, trackColor = Field, drawStopIndicator = {})
        if (i >= qs.length()) {
            Text(L("النتيجة: $score من ${qs.length()}", "Score: $score of ${qs.length()}"), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            TextButton({ reply(L(quizReviewMessage(qs, answers, score, en = false), quizReviewMessage(qs, answers, score, en = true))) }) { Text(L("راجع أخطائي", "Review my mistakes")) }
            return@Column }
        val q = qs.optJSONObject(i) ?: return@Column
        val ans = quizAnswerIndex(q)
        val opts = q.optJSONArray("options")
        Text(q.optString("q").ifBlank { q.optString("question") }, color = Ink, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(10.dp))
        for (k in 0 until (opts?.length() ?: 0)) { val right = k == ans; val chosen = k == pick
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).option(chosen || (pick >= 0 && right), 12.dp, accent = if (pick >= 0 && right) Accent else null).clickable(enabled = pick < 0) {
                pick = k; answers[i] = k; if (right) { score++; Haptic.confirm(view) } else Haptic.reject(view) }.padding(14.dp, 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(opts!!.optString(k), color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (pick >= 0 && right) DrawnCheck(true, Accent, 16.dp) } }
        if (pick >= 0) { q.optString("why").ifBlank { q.optString("explanation") }.takeIf { it.isNotBlank() }?.let { Text(L("اشرح: ", "Why: ") + it, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp)) }
            TextButton({ i++; pick = -1 }, Modifier.align(Alignment.End)) { Text(if (i + 1 < qs.length()) L("التالي", "Next") else L("النتيجة", "Result")) } }
    }
}

/** Flashcards: tap to flip (a real 3D turn, snapped when reduce-motion is on), swipe-free next/prev. */
@Composable fun FlashCards(j: JSONObject) {
    val cs = j.optJSONArray("cards") ?: return; if (cs.length() == 0) return
    val count = cs.length()
    var i by rememberSaveable { mutableIntStateOf(0) }; var back by remember(i) { mutableStateOf(false) }
    var known by rememberSaveable { mutableIntStateOf(0) }; var unknown by rememberSaveable { mutableIntStateOf(0) }
    // Restored index (rotation / state restore / shorter content) may be out of range: clamp, never crash or blank the card.
    LaunchedEffect(count) { if (i > count - 1) i = (count - 1).coerceAtLeast(0) }
    val calm = reducedMotion()
    val rot by animateFloatAsState(if (back) 180f else 0f, if (calm) snap() else tween(280, easing = FastOutSlowInEasing), label = "flip")
    val c = cs.optJSONObject(i.coerceIn(0, count - 1)) ?: return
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
    // Culinary & kitchen
    "flame" -> Icons.Outlined.LocalFireDepartment
    "chef" -> Icons.Outlined.Restaurant
    "utensils" -> Icons.Outlined.RestaurantMenu
    "pizza" -> Icons.Outlined.LocalPizza
    "wheat" -> Icons.Outlined.Grass
    "soup" -> Icons.Outlined.SoupKitchen
    "coffee" -> Icons.Outlined.LocalCafe
    "timer" -> Icons.Outlined.Timer
    "clock" -> Icons.Outlined.Schedule
    "droplet" -> Icons.Outlined.WaterDrop
    "leaf" -> Icons.Outlined.Eco
    "sun" -> Icons.Outlined.WbSunny
    "snowflake" -> Icons.Outlined.AcUnit
    "moon" -> Icons.Outlined.DarkMode
    "thermometer" -> Icons.Outlined.Thermostat
    "scale" -> Icons.Outlined.Balance
    // Science, Biology & Medical
    "atom" -> Icons.Outlined.Science
    "flask" -> LuFlaskConical
    "microscope" -> Icons.Outlined.Biotech
    "dna" -> Icons.Outlined.Biotech
    "brain" -> Icons.Outlined.Psychology
    "heart" -> Icons.Outlined.FavoriteBorder
    "heart-pulse" -> Icons.Outlined.MonitorHeart
    "stethoscope" -> Icons.Outlined.MedicalServices
    "activity" -> Icons.Outlined.ShowChart
    "radio" -> Icons.Outlined.Sensors
    "zap", "bolt" -> Icons.Outlined.Bolt
    // Technology & Software
    "cpu", "agent" -> Icons.Outlined.Memory
    "database" -> Icons.Outlined.Storage
    "server" -> Icons.Outlined.Dns
    "code" -> Icons.Outlined.Code
    "terminal" -> Icons.Outlined.Terminal
    "repo" -> Icons.Outlined.Folder
    "branch" -> LuBranch
    "key" -> Icons.Outlined.Key
    "shield" -> Icons.Outlined.Shield
    "lock" -> Icons.Outlined.Lock
    "globe", "web" -> Icons.Outlined.Public
    "cloud" -> Icons.Outlined.Cloud
    "image", "photo" -> Icons.Outlined.Image
    // Travel & Places
    "plane" -> Icons.Outlined.Flight
    "compass" -> LuCompass
    "map-pin" -> Icons.Outlined.LocationOn
    "building" -> Icons.Outlined.Apartment
    // Business, Finance & Productivity
    "briefcase" -> Icons.Outlined.WorkOutline
    "wallet" -> Icons.Outlined.AccountBalanceWallet
    "coins" -> LuCoins
    "chart" -> Icons.Outlined.BarChart
    "trend" -> LuTrendingUp
    "graduation" -> Icons.Outlined.School
    "book" -> Icons.Outlined.MenuBook
    "pen" -> LuPencil
    "file" -> LuFileText
    "light", "idea" -> Icons.Outlined.Lightbulb
    "target" -> Icons.Outlined.TrackChanges
    "flag" -> Icons.Outlined.Flag
    "award" -> Icons.Outlined.WorkspacePremium
    "star" -> Icons.Outlined.Star
    "spark" -> Icons.Outlined.AutoAwesome
    "check", "tick" -> Icons.Outlined.CheckCircle
    "users", "team" -> Icons.Outlined.Group
    "user" -> Icons.Outlined.Person
    "handshake", "partner" -> Icons.Outlined.Handshake
    "chat" -> LuMessageSquare
    // Media, DIY, Commerce, Fitness
    "camera" -> LuCamera
    "music" -> Icons.Outlined.MusicNote
    "film" -> LuFilm
    "palette", "color" -> Icons.Outlined.Palette
    "wrench" -> Icons.Outlined.Build
    "hammer" -> LuHammer
    "package" -> Icons.Outlined.Inventory2
    "bag" -> Icons.Outlined.ShoppingBag
    "truck" -> Icons.Outlined.LocalShipping
    "dumbbell" -> Icons.Outlined.FitnessCenter
    "trophy" -> Icons.Outlined.EmojiEvents
    "layers" -> Icons.Outlined.Layers
    "search" -> Icons.Outlined.Search
    "link", "chain" -> Icons.Outlined.Link
    "eye" -> LuEye
    else -> Icons.Outlined.AutoAwesome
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

/** 1:1 port of website NajeSmartWidgets.tsx:NajeCompareWidget (`naje-compare` / `compare` fence). */
@Composable
private fun NajeCompareWidget(raw: String, live: Boolean) {
    val parsed = remember(raw) { parseLooseJson(raw) }
    val cols = remember(parsed) {
        val arr = parsed?.optJSONArray("columns") ?: return@remember emptyList<String>()
        (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotEmpty() }
    }
    data class CmpRow(val label: String, val values: List<String>, val winner: Int)
    val rows = remember(parsed) {
        val arr = parsed?.optJSONArray("rows") ?: return@remember emptyList<CmpRow>()
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val lbl = o.optString("label").trim()
            if (lbl.isEmpty()) return@mapNotNull null
            val valsArr = o.optJSONArray("values")
            val vals = if (valsArr != null) (0 until valsArr.length()).map { valsArr.optString(it, "—") } else emptyList()
            val winner = if (o.has("winner") && !o.isNull("winner")) o.optInt("winner", -1) else -1
            CmpRow(lbl, vals, winner)
        }
    }
    if (cols.isEmpty() || rows.isEmpty()) {
        if (live) NajeWidgetStreamingSkeleton(L("جاري بناء جدول المقارنة...", "Building comparison matrix..."))
        return
    }
    val title = parsed?.optString("title").orEmpty().trim()
    val verdict = parsed?.optString("verdict").orEmpty().trim()
    val dark = IsDark
    val emeraldBg = Color(0x1A10B981)
    val emeraldBorder = Color(0x66059669)
    val emeraldInk = if (dark) Color(0xFF6EE7B7) else Color(0xFF065F46)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .najeReplyGlass(radius = 16.dp, lift = 6.dp),
    ) {
        if (title.isNotBlank()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .najeReplyGlassBar(0.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                NajeInlineRich(
                    text = title,
                    color = Ink,
                    fontSize = 15.5.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        rows.forEachIndexed { rIdx, row ->
            if (rIdx > 0) NajeDivider()
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NajeInlineRich(
                    text = row.label,
                    color = Ink,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                cols.forEachIndexed { cIdx, colName ->
                    val v = row.values.getOrNull(cIdx).orEmpty().ifBlank { "—" }
                    val isWinner = row.winner == cIdx
                    val cellShape = RoundedCornerShape(12.dp)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (isWinner) Modifier.clip(cellShape).background(emeraldBg).border(1.dp, emeraldBorder, cellShape)
                                else Modifier.najeReplyGlassWell(12.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = colName,
                            color = if (isWinner) emeraldInk else Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        NajeInlineRich(
                            text = v,
                            color = if (isWinner) emeraldInk else Ink,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
        if (verdict.isNotBlank()) {
            NajeDivider()
            Row(
                Modifier
                    .fillMaxWidth()
                    .najeReplyGlassBar(0.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = L("الخلاصة:", "Verdict:"),
                    color = Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(Modifier.weight(1f)) {
                    NajeInlineRich(
                        text = verdict,
                        color = Ink,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
        }
    }
}


/** Readable text of any block body: strings pulled out of JSON in order (titles, items, answers…), or the raw text if not JSON. */
internal fun blockPlainText(body: String): String {
    val t = body.trim()
    val root: Any? = runCatching { if (t.startsWith("[")) JSONArray(t) else JSONObject(t) }.getOrNull()
    if (root == null) return t
    val out = mutableListOf<String>()
    fun walk(v: Any?, depth: Int) {
        if (out.size > 60 || depth > 6) return
        when (v) {
            is JSONObject -> v.keys().forEach { k -> if (k !in setOf("id", "type", "icon", "domain", "src", "url", "color", "lat", "lng", "correct", "answerIndex")) walk(v.opt(k), depth + 1) }
            is JSONArray -> for (i in 0 until v.length()) walk(v.opt(i), depth + 1)
            is String -> v.trim().takeIf { it.isNotEmpty() && !it.startsWith("http") && it.length < 600 }?.let { out += it }
        }
    }
    walk(root, 0)
    return out.distinct().joinToString("\n")
}

@Composable internal fun BlockPlainFallback(body: String) {
    val text = remember(body) { blockPlainText(body) }
    if (text.isBlank()) return
    Text(text, color = Ink, fontSize = 15.sp, lineHeight = 24.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
}
