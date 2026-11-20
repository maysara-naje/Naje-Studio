package com.qelva.naje

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private data class VisualStepItem(
    val title: String,
    val description: String,
    val number: String = "",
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
        val steps = (0 until arr.length()).mapNotNull { idx ->
            val it = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = it.optString("title").ifBlank { it.optString("step") }.ifBlank { it.optString("name") }.trim()
            val desc = it.optString("description").ifBlank { it.optString("text") }.ifBlank { it.optString("detail") }.trim()
            if (title.isBlank() && desc.isBlank()) return@mapNotNull null
            VisualStepItem(
                title = title.ifBlank { desc },
                description = if (title.isBlank()) "" else desc,
                number = it.optString("n").ifBlank { "${idx + 1}" },
            )
        }
        if (steps.isEmpty()) return null
        return VisualStepsBlock(
            heading = j.optString("heading").ifBlank { j.optString("title") }.trim(),
            subtitle = j.optString("subtitle").trim().takeIf { it.isNotBlank() },
            steps = steps,
        )
    }

    var heading = ""
    var subtitle: String? = null
    val steps = mutableListOf<VisualStepItem>()
    for (line in t.lines()) {
        val l = line.trim()
        if (l.isEmpty() || isTableSeparatorLine(l)) continue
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
            if (steps.isEmpty() && (col0 == "الخطوة" || col0 == "step") && parts.getOrNull(1)?.lowercase() in setOf("ماذا يحدث", "الوصف", "what happens", "description")) {
                continue
            }
            val rawTitle = parts[0].replace(Regex("^(\\d+|[\\u0660-\\u0669]+)[.)\\-]\\s*"), "")
            val desc = parts.drop(1).joinToString(" — ")
            if (rawTitle.isNotBlank() || desc.isNotBlank()) {
                steps += VisualStepItem(
                    title = rawTitle.ifBlank { desc },
                    description = if (rawTitle.isBlank()) "" else desc,
                    number = "${steps.size + 1}",
                )
            }
        }
    }
    if (steps.isEmpty()) return null
    return VisualStepsBlock(heading = heading, subtitle = subtitle, steps = steps)
}

@Composable
private fun NajeVisualStepsList(
    heading: String,
    subtitle: String?,
    steps: List<VisualStepItem>,
    live: Boolean,
    onAskDeepDive: (String) -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(glassFill())
            .border(1.dp, glassLine(), shape),
    ) {
        val displayTitle = heading.ifBlank { L("الخطوات التوضيحية", "Visual Steps") }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(glassBar())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = displayTitle,
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Muted,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            steps.forEachIndexed { idx, step ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(glassWellFill())
                                .border(1.dp, glassWellBorder(), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = step.number.ifBlank { "${idx + 1}" },
                                color = Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (idx < steps.lastIndex) {
                            Box(
                                Modifier
                                    .padding(vertical = 4.dp)
                                    .width(1.5.dp)
                                    .height(22.dp)
                                    .background(glassDividerColor()),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).padding(bottom = if (idx < steps.lastIndex) 12.dp else 2.dp)) {
                        Text(
                            text = step.title,
                            color = Ink,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 20.sp,
                        )
                        if (step.description.isNotBlank()) {
                            Text(
                                text = step.description,
                                color = Muted,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                        if (!live) {
                            Text(
                                text = L("تعمّق في هذه الخطوة ↳", "Explore this step ↳"),
                                color = Accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onAskDeepDive(
                                            L(
                                                "اشرح لي بالتفصيل: ${step.title}",
                                                "Explain in detail: ${step.title}",
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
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
            val role = it.optString("role").ifBlank { it.optString("text") }.ifBlank { it.optString("description") }.trim()
            if (name.isBlank() && role.isBlank()) return@mapNotNull null
            ArchitectureLayer(name = name.ifBlank { role }, role = if (name.isBlank()) "" else role)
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
            val name = parts[0].replace(Regex("^(\\d+|[\\u0660-\\u0669]+)[.)\\-]\\s*"), "")
            val role = parts.drop(1).joinToString(" — ")
            if (name.isNotBlank() || role.isNotBlank()) {
                layers += ArchitectureLayer(name = name.ifBlank { role }, role = if (name.isBlank()) "" else role)
            }
        }
    }
    if (layers.isEmpty()) return null
    return ArchitectureBlock(title = title, layers = layers)
}

@Composable
private fun NajeArchitectureFlowCard(block: ArchitectureBlock) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .padding(vertical = 6.dp)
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
        ) {
            Icon(Icons.Outlined.Layers, null, Modifier.size(16.dp), tint = Ink)
            Spacer(Modifier.width(8.dp))
            Text(
                text = block.title.ifBlank { L("مخطط الهيكلة", "Architecture Flow") },
                color = Ink,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            block.layers.forEachIndexed { idx, layer ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glassWellFill())
                        .border(1.dp, glassWellBorder(), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Text(
                        text = layer.name,
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (layer.role.isNotBlank()) {
                        Text(
                            text = layer.role,
                            color = Muted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
                if (idx < block.layers.lastIndex) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Muted,
                        modifier = Modifier.padding(vertical = 4.dp).size(18.dp),
                    )
                }
            }
        }
    }
}

private data class EngineeringDecisionItem(
    val decision: String,
    val reason: String,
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
            val decision = it.optString("decision").ifBlank { it.optString("title") }.trim()
            val reason = it.optString("reason").ifBlank { it.optString("why") }.ifBlank { it.optString("text") }.trim()
            if (decision.isBlank() && reason.isBlank()) return@mapNotNull null
            EngineeringDecisionItem(decision = decision.ifBlank { reason }, reason = if (decision.isBlank()) "" else reason)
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
            val decision = parts[0].replace(Regex("^(\\d+|[\\u0660-\\u0669]+)[.)\\-]\\s*"), "")
            val reason = parts.drop(1).joinToString(" — ")
            if (decision.isNotBlank() || reason.isNotBlank()) {
                items += EngineeringDecisionItem(decision = decision.ifBlank { reason }, reason = if (decision.isBlank()) "" else reason)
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
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .padding(vertical = 6.dp)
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
        ) {
            Icon(Icons.Outlined.TrackChanges, null, Modifier.size(16.dp), tint = Ink)
            Spacer(Modifier.width(8.dp))
            Text(
                text = heading.ifBlank { L("النقاط الحاسمة", "Key Decisions") },
                color = Ink,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            if (live) {
                Spacer(Modifier.weight(1f))
                Icon(LuSparkles, null, Modifier.size(14.dp).breathe(), tint = Muted)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            items.forEachIndexed { idx, item ->
                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(glassDividerColor()))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = Accent,
                        modifier = Modifier.padding(top = 2.dp).size(16.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.decision,
                            color = Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 20.sp,
                        )
                        if (item.reason.isNotBlank()) {
                            Text(
                                text = item.reason,
                                color = Muted,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier.padding(top = 3.dp),
                            )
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

@Composable private fun ConceptNode(s: JSONObject, modifier: Modifier) {
    val swatch = hexOrNull(s.optString("swatch").ifBlank { s.optString("color") })
    val chip = s.optString("label").ifBlank { s.optString("swatch").takeIf { hexOrNull(it) != null }.orEmpty() }
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Tile).border(1.dp, Line, RoundedCornerShape(16.dp)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (swatch != null) Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(12.dp)).background(swatch).border(1.dp, Line, RoundedCornerShape(12.dp)))
        else Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(12.dp)).background(SoftCard), contentAlignment = Alignment.Center) { IconTile(s.optString("icon", "layers")) }
        Text(s.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        if (chip.isNotBlank()) Text(chip, color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp)).background(SoftTile).padding(horizontal = 8.dp, vertical = 2.dp))
        s.optString("text").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
    }
}

/** Concept map: title, root card, arrow, two columns, then the line that ties them. */
@Composable fun FlowMap(j: JSONObject) {
    val nodes = j.optJSONArray("nodes") ?: j.optJSONArray("cards") ?: j.optJSONArray("steps") ?: org.json.JSONArray()
    val root = j.optJSONObject("root")?.takeIf { it.optString("title").isNotBlank() || it.optString("text").isNotBlank() }
    val result = j.optJSONObject("result")?.takeIf { it.optString("title").isNotBlank() || it.optString("text").isNotBlank() }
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
                        if (i < nodes.length()) ConceptNode(nodes.optJSONObject(i) ?: JSONObject(), Modifier.weight(1f))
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

/** Numbered sections with a large side icon tile. */
@Composable fun PointList(j: JSONObject) {
    val items = j.optJSONArray("items") ?: return
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        j.optString("title").takeIf { it.isNotBlank() }?.let { Text(it, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.padding(bottom = 2.dp).semantics { heading() }) }
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
                IconTile(it.optString("icon", "layers"))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    val n = it.optString("n")
                    Text((if (n.isNotBlank()) "$n. " else "") + it.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp)
                    it.optString("text").takeIf { t -> t.isNotBlank() }?.let { t -> Text(t, color = Ink, fontSize = 15.sp, lineHeight = 24.sp, modifier = Modifier.padding(top = 6.dp)) }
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
