package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import org.json.JSONObject

/**
 * Structured result of parsing a copy/writing block (`naje-doc`, `naje-canvas`, `prompt-doc`,
 * `naje-copy`, `naje-writing`, `writing`).
 * Metadata lines (`label:`, `title:`, `subtitle:`, bare known labels) never appear in [body].
 */
data class ParsedCopyBlock(
    val label: String?,
    val title: String?,
    val subtitle: String?,
    val body: String,
) {
    val isEmpty: Boolean get() = body.isBlank()
}

/**
 * Deliverable extracted from the nearest earlier assistant message in the conversation,
 * used as a fallback when a copy card block arrives empty (e.g. only `label: قصيدة الأم`).
 */
val LocalPreviousAssistantText = compositionLocalOf<String?> { null }

private val copyMetaLineRe = Regex(
    "^\\s*(label|title|subtitle|النوع|التصنيف)\\s*[:：]\\s*(.*)$",
    RegexOption.IGNORE_CASE,
)

private val bareKnownLabels: Set<String> = setOf(
    // Arabic
    "الكتابة",
    "نص جاهز للنسخ",
    "نسخ",
    "قصيدة",
    "شعر",
    "رسالة",
    "بريد",
    "بريد إلكتروني",
    "بريد الكتروني",
    "إيميل",
    "ايميل",
    "منشور",
    "مقال",
    "مستند",
    "مذكرة",
    "تقرير",
    "نبذة",
    "سيرة",
    "سيناريو",
    "سكربت",
    "نص",
    "خطاب",
    "دعوة",
    "إعلان",
    "اعلان",
    "وصف",
    "كابشن",
    "تغريدة",
    "ملخص",
    "وثيقة",
    // English (stored lowercase for case-insensitive lookup)
    "writing",
    "copy",
    "ready to copy",
    "poem",
    "poetry",
    "email",
    "message",
    "post",
    "article",
    "document",
    "doc",
    "note",
    "report",
    "bio",
    "script",
    "caption",
    "letter",
    "draft",
    "text",
    "summary",
    "speech",
    "announcement",
    "tweet",
    "prompt",
)

private fun isBareKnownLabel(line: String): Boolean {
    val norm = line.trim().lowercase()
    return norm.isNotEmpty() && norm in bareKnownLabels
}

private fun jsonOptNonNull(j: JSONObject, key: String): String? {
    if (!j.has(key) || j.isNull(key)) return null
    return j.optString(key, "").trim().takeIf { it.isNotBlank() }
}

/** True when [raw] appears to be an incomplete JSON object still arriving during streaming. */
fun looksLikeIncompleteCopyJson(raw: String): Boolean {
    val t = raw.removePrefix("\uFEFF").trim()
    if (!t.startsWith("{")) return false
    if (parseLooseJson(t) != null) return false
    return t == "{" || t.startsWith("{\"") || t.startsWith("{\n") || t.startsWith("{ \"")
}

/**
 * Shared copy-block parser mirroring the web writing-canvas parser:
 * - JSON object (`label`, `title`, `subtitle`, `body` | `content` | `text`)
 * - Metadata leading lines (`label:`, `Label:`, `النوع:`, `التصنيف:`, `title:`, `subtitle:`, ASCII or full-width colon)
 * - Optional YAML `---` frontmatter around metadata lines
 * - Optional leading `# title` / `## subtitle`
 * - Bare known label line (`الكتابة`, `Writing`, …)
 * Metadata never appears in [ParsedCopyBlock.body].
 */
fun parseCopyBlock(raw: String): ParsedCopyBlock {
    val trimmed = raw.removePrefix("\uFEFF").trim()
    if (trimmed.isEmpty()) return ParsedCopyBlock(null, null, null, "")

    if (trimmed.startsWith("{")) {
        val j = parseLooseJson(trimmed)
        if (j != null) {
            val label = jsonOptNonNull(j, "label")
                ?: jsonOptNonNull(j, "kind")
                ?: jsonOptNonNull(j, "type")
            val title = jsonOptNonNull(j, "title")
            val subtitle = jsonOptNonNull(j, "subtitle")
            val body = jsonOptNonNull(j, "body")
                ?: jsonOptNonNull(j, "content")
                ?: jsonOptNonNull(j, "text")
                ?: ""
            return ParsedCopyBlock(label = label, title = title, subtitle = subtitle, body = body)
        }
        // Incomplete JSON object (e.g. cut off without closing brace): treat as empty rather than showing raw JSON.
        if (looksLikeIncompleteCopyJson(trimmed)) {
            return ParsedCopyBlock(null, null, null, "")
        }
    }

    val lines = trimmed.lines()
    var label: String? = null
    var title: String? = null
    var subtitle: String? = null
    var idx = 0

    // Optional YAML frontmatter block (`---` ... `---`) containing only metadata lines.
    if (lines.firstOrNull()?.trim() == "---") {
        val closeIdx = (1 until lines.size).firstOrNull { lines[it].trim() == "---" }
        if (closeIdx != null && (1 until closeIdx).all { lines[it].isBlank() || copyMetaLineRe.matches(lines[it].trim()) }) {
            for (k in 1 until closeIdx) {
                val m = copyMetaLineRe.matchEntire(lines[k].trim()) ?: continue
                val key = m.groupValues[1].lowercase()
                val value = m.groupValues[2].trim().takeIf { it.isNotBlank() }
                when (key) {
                    "label", "النوع", "التصنيف" -> if (label == null && value != null) label = value
                    "title" -> if (title == null && value != null) title = value
                    "subtitle" -> if (subtitle == null && value != null) subtitle = value
                }
            }
            idx = closeIdx + 1
        }
    }

    while (idx < lines.size) {
        val line = lines[idx].trim()
        if (line.isBlank()) {
            var next = idx + 1
            while (next < lines.size && lines[next].isBlank()) next++
            if (next >= lines.size) {
                idx = next
                break
            }
            val nextLine = lines[next].trim()
            val nextIsHeader = copyMetaLineRe.matches(nextLine) ||
                (label == null && title == null && isBareKnownLabel(nextLine)) ||
                (title == null && nextLine.startsWith("# ")) ||
                (title != null && subtitle == null && nextLine.startsWith("## "))
            if (nextIsHeader) {
                idx = next
                continue
            }
            idx = next
            break
        }

        val metaMatch = copyMetaLineRe.matchEntire(line)
        if (metaMatch != null) {
            val key = metaMatch.groupValues[1].lowercase()
            val value = metaMatch.groupValues[2].trim().takeIf { it.isNotBlank() }
            when (key) {
                "label", "النوع", "التصنيف" -> if (label == null && value != null) label = value
                "title" -> if (title == null && value != null) title = value
                "subtitle" -> if (subtitle == null && value != null) subtitle = value
            }
            idx++
            continue
        }

        if (label == null && title == null && isBareKnownLabel(line)) {
            label = line
            idx++
            continue
        }

        if (title == null && line.startsWith("# ")) {
            title = line.removePrefix("# ").trim().takeIf { it.isNotBlank() }
            idx++
            continue
        }

        if (title != null && subtitle == null && line.startsWith("## ")) {
            subtitle = line.removePrefix("## ").trim().takeIf { it.isNotBlank() }
            idx++
            continue
        }

        break
    }

    val body = lines.drop(idx).joinToString("\n").trim()
    return ParsedCopyBlock(label = label, title = title, subtitle = subtitle, body = body)
}

/**
 * Resolves [raw] into a displayable [ParsedCopyBlock], falling back to [previousAssistantText]
 * when [raw] parses to an empty body. Returns null when both are empty (render no empty card).
 */
fun resolveCopyBlock(raw: String, previousAssistantText: String?): ParsedCopyBlock? {
    val parsed = parseCopyBlock(raw)
    if (!parsed.isEmpty) return parsed
    val fallback = previousAssistantText?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return parsed.copy(body = fallback)
}

private val copyFenceNames = setOf("naje-doc", "naje-canvas", "prompt-doc", "naje-copy", "naje-writing", "writing")
private val figMarkerRe = Regex("\\{\\{\\s*FIG\\s*:[^}]*\\}\\}")
private val standaloneRuleLineRe = Regex("^\\s*(\\*{3,}|-{3,}|_{3,})\\s*$")
private val deliverableProtectedHeaderRe = Regex(
    "^(?:الموضوع|إلى|من|التاريخ|عزيزي|السيد|السيدة|السلام عليكم|تحية طيبة|subject|to|from|date|dear)\\b",
    RegexOption.IGNORE_CASE,
)
private val introCueRe = Regex(
    "(?:إليك|اليك|تفضل|تفضّل|بكل سرور|بالطبع|أكيد|اكيد|طبعاً|طبعا|حسناً|حسنا|حاضر|ها هي|ها هو|هذه |هذا |جاهز للنسخ|جاهزة للنسخ|here is|here's|here are|sure[,! ]|certainly|of course|below is)",
    RegexOption.IGNORE_CASE,
)
private val outroCueRe = Regex(
    "(?:هل تود|هل تريد|هل تحب|هل ترغب|إذا أردت|اذا اردت|إن أردت|ان اردت|إذا رغبت|أخبرني|اخبرني|قل لي|قولي|أتمنى أن|اتمنى ان|آمل أن|يسعدني|لا تتردد|let me know|would you like|feel free|hope you like|hope this helps|want me to|if you'd like|if you want)",
    RegexOption.IGNORE_CASE,
)

private fun isConversationalIntroLine(line: String): Boolean {
    val t = line.trim()
    if (t.isEmpty() || t.length > 150) return false
    if (parseExplicitVerseLine(t) != null) return false
    if (deliverableProtectedHeaderRe.containsMatchIn(t)) return false
    if (t.endsWith(":") || t.endsWith("：")) {
        return true
    }
    return t.length <= 90 && introCueRe.containsMatchIn(t) && (t.endsWith("!") || t.endsWith("،") || t.endsWith("."))
}

private fun isConversationalOutroLine(line: String): Boolean {
    val t = line.trim()
    if (t.isEmpty() || t.length > 170) return false
    if (parseExplicitVerseLine(t) != null) return false
    return outroCueRe.containsMatchIn(t)
}

/**
 * Extracts the copyable deliverable from an earlier assistant message:
 * - If the message already contains a non-empty copy/writing fence, returns its parsed body.
 * - Otherwise strips widget fences (`naje-*`, `interactive-*`, `html-ui`), `{{FIG:...}}` markers,
 *   follow-up prompt lines (`↳` / `↪`), and conversational lead-in / sign-off lines.
 * - Returns null if nothing substantive remains (e.g. an earlier reply that itself only had an empty copy fence).
 */
fun extractAssistantDeliverable(raw: String): String? {
    val cleaned = figMarkerRe.replace(raw, "").trim()
    if (cleaned.isBlank()) return null

    // Scan fenced blocks: prefer non-empty copy fences, strip widget/empty-copy fences.
    val lines = cleaned.lines()
    val outsideLines = mutableListOf<String>()
    var foundEmptyCopyFence = false
    var i = 0
    while (i < lines.size) {
        val t = lines[i].trimStart()
        if (t.startsWith("```") || t.startsWith("~~~")) {
            val fence = if (t.startsWith("~~~")) "~~~" else "```"
            val info = t.removePrefix(fence).trim()
            val lang = info.substringBefore(' ').substringBefore('{').trim().lowercase()
            val buf = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trimStart().startsWith(fence)) {
                buf.append(lines[i]).append('\n')
                i++
            }
            if (i < lines.size) i++
            val body = buf.toString().trimEnd()
            if (lang in copyFenceNames) {
                val parsed = parseCopyBlock(body)
                if (!parsed.isEmpty) return parsed.body
                foundEmptyCopyFence = true
            } else if (lang.startsWith("naje-") || lang.startsWith("interactive-") || lang in setOf(
                    "html-ui", "visual-steps", "architecture", "flowchart", "decisions",
                    "compare", "metrics", "gallery", "details", "diagram", "svg",
                    "poll", "assessment", "clarification", "timeline",
                )
            ) {
                // Non-deliverable interactive widget fence: strip it.
            } else {
                // Keep plain code/text blocks outside if no other prose exists.
                if (body.isNotBlank()) {
                    outsideLines.add(body)
                }
            }
            continue
        }
        if (t.startsWith("↳") || t.startsWith("↪")) {
            i++
            continue
        }
        outsideLines.add(lines[i])
        i++
    }

    val rawOutside = outsideLines.joinToString("\n").trim()
    if (rawOutside.isBlank()) return null

    // If this message contained an empty copy fence and the only remaining text is a short intro line
    // (like «تفضل، هذه القصيدة جاهزة للنسخ بنقرة واحدة:»), skip it so we keep searching earlier messages.
    val nonBlankOutside = rawOutside.lines().filter { it.isNotBlank() }
    if (foundEmptyCopyFence && nonBlankOutside.size <= 1 && isConversationalIntroLine(nonBlankOutside.first())) {
        return null
    }

    val working = rawOutside.lines().toMutableList()
    // Trim leading blank lines and rules.
    while (working.isNotEmpty() && (working.first().isBlank() || standaloneRuleLineRe.matches(working.first()))) {
        working.removeAt(0)
    }
    while (working.isNotEmpty() && (working.last().isBlank() || standaloneRuleLineRe.matches(working.last()))) {
        working.removeAt(working.lastIndex)
    }

    // Strip up to 2 leading conversational intro lines when substantive content follows.
    var strippedIntro = 0
    while (strippedIntro < 2 && working.size >= 2 && isConversationalIntroLine(working.first())) {
        val candidateRest = working.drop(1).dropWhile { it.isBlank() || standaloneRuleLineRe.matches(it) }
        if (candidateRest.isEmpty()) break
        working.removeAt(0)
        while (working.isNotEmpty() && (working.first().isBlank() || standaloneRuleLineRe.matches(working.first()))) {
            working.removeAt(0)
        }
        strippedIntro++
    }

    // Strip a trailing conversational offer/outro line when substantive content precedes it.
    if (working.size >= 2 && isConversationalOutroLine(working.last())) {
        val candidateRest = working.dropLast(1).dropLastWhile { it.isBlank() || standaloneRuleLineRe.matches(it) }
        if (candidateRest.isNotEmpty()) {
            working.removeAt(working.lastIndex)
            while (working.isNotEmpty() && (working.last().isBlank() || standaloneRuleLineRe.matches(working.last()))) {
                working.removeAt(working.lastIndex)
            }
        }
    }

    val finalBody = working.joinToString("\n").trim()
    return finalBody.takeIf { it.isNotBlank() } ?: rawOutside
}

private fun isEligiblePreviousAssistantMessage(m: Msg): Boolean =
    m.role == "assistant" &&
        m.kind !in setOf("error", "insufficient", "progress") &&
        m.text.isNotBlank()

/**
 * Returns the cleaned deliverable from the nearest earlier assistant message before [currentIndex],
 * or null if none exists.
 */
fun previousAssistantDeliverable(msgs: List<Msg>, currentIndex: Int): String? {
    var k = (currentIndex - 1).coerceAtMost(msgs.lastIndex)
    while (k >= 0) {
        val m = msgs[k]
        if (isEligiblePreviousAssistantMessage(m)) {
            val extracted = extractAssistantDeliverable(m.text)
            if (!extracted.isNullOrBlank()) return extracted
        }
        k--
    }
    return null
}

@Composable
internal fun rememberPreviousAssistantDeliverable(msgs: List<Msg>, index: Int): String? {
    val prevKey = run {
        var k = (index - 1).coerceAtMost(msgs.lastIndex)
        while (k >= 0) {
            val m = msgs[k]
            if (isEligiblePreviousAssistantMessage(m)) return@run m.id to m.text
            k--
        }
        null
    }
    return remember(prevKey, index) { previousAssistantDeliverable(msgs, index) }
}

/**
 * Shared entry point for `naje-doc`, `naje-canvas`, `prompt-doc`, `naje-copy`, `naje-writing`, and `writing`.
 * Always returns true so empty copy blocks never fall back to a raw code block showing `label: …`.
 */
@Composable
fun RenderCopyBlock(
    raw: String,
    live: Boolean,
    defaultLabel: String? = null,
): Boolean {
    val fallbackLabel = defaultLabel ?: if (Lang.en) "Writing" else "الكتابة"
    val previousText = LocalPreviousAssistantText.current
    val parsed = remember(raw) { parseCopyBlock(raw) }

    if (parsed.isEmpty) {
        if (live) {
            CopyCardStreamingPlaceholder(
                label = parsed.label ?: fallbackLabel,
                statusText = if (Lang.en) "Preparing copy card..." else "جاري تجهيز البطاقة...",
            )
            return true
        }
        val resolved = remember(parsed, previousText) {
            val fb = previousText?.trim()?.takeIf { it.isNotBlank() } ?: return@remember null
            parsed.copy(body = fb)
        }
        if (resolved == null) {
            // No body and no previous deliverable: render no empty card (intro prose renders normally).
            return true
        }
        NajeCopyBlockCard(
            label = resolved.label ?: fallbackLabel,
            title = resolved.title,
            subtitle = resolved.subtitle,
            content = resolved.body,
        )
        return true
    }

    NajeCopyBlockCard(
        label = parsed.label ?: fallbackLabel,
        title = parsed.title,
        subtitle = parsed.subtitle,
        content = parsed.body,
    )
    return true
}

/** Flat dark card palette scoped strictly to the copy card (does not alter global theme). */
private val CopyCardDarkSurface = Color(0xFF262626)
private val CopyCardDarkFullscreen = Color(0xFF212121)
private val CopyCardDarkBorder = Color(0xFF3A3A3A)
private val CopyCardDarkText = Color(0xFFFFFFFF)
private val CopyCardDarkSecondary = Color(0xFFAFAFAF)

private val CopyCardLightSurface = Color(0xFFFFFFFF)
private val CopyCardLightBorder = Color(0xFFE4E4E7)

@Composable
private fun CopyCardStreamingPlaceholder(label: String, statusText: String) {
    val dark = IsDark
    val surfaceColor = if (dark) CopyCardDarkSurface else CopyCardLightSurface
    val borderColor = if (dark) CopyCardDarkBorder else CopyCardLightBorder
    val secondaryColor = if (dark) CopyCardDarkSecondary else Muted
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.Article,
            contentDescription = null,
            tint = secondaryColor,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$label · $statusText",
            color = secondaryColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Flat dark-theme copy card:
 * - Shows full copy text inline (folds only for very long documents).
 * - Renders classical Arabic poetry with [PoetryBlock] (no `***`).
 * - Header shows parsed label (or «الكتابة»), never duplicates the label as the title.
 * - Copy & Share put clean text (no `label:`, no `***`) on the clipboard / share sheet.
 * - Expand opens a full-screen reader dialog.
 */
@Composable
fun NajeCopyBlockCard(
    label: String,
    title: String?,
    subtitle: String?,
    content: String,
) {
    val ctx = LocalContext.current
    val dark = IsDark

    val surfaceColor = if (dark) CopyCardDarkSurface else CopyCardLightSurface
    val fullscreenBg = if (dark) CopyCardDarkFullscreen else Paper
    val borderColor = if (dark) CopyCardDarkBorder else CopyCardLightBorder
    val primaryColor = if (dark) CopyCardDarkText else Ink
    val secondaryColor = if (dark) CopyCardDarkSecondary else Muted

    val effectiveLabel = label.trim().ifBlank { if (Lang.en) "Writing" else "الكتابة" }
    val effectiveTitle = title?.trim()?.takeIf {
        it.isNotBlank() && !it.equals(effectiveLabel, ignoreCase = true)
    }
    val effectiveSubtitle = subtitle?.trim()?.takeIf { it.isNotBlank() }
    val cleanClipboardText = remember(content) { formatTextForClipboard(content) }

    val isVeryLong = remember(content) { content.lines().size > 24 || content.length > 1600 }
    var expanded by remember(content) { mutableStateOf(false) }
    var openFullscreen by remember { mutableStateOf(false) }
    var justCopied by remember { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1500)
            justCopied = false
        }
    }

    fun copyClean() {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("naje", cleanClipboardText))
        justCopied = true
        android.widget.Toast.makeText(
            ctx,
            if (Lang.en) "Copied" else "تم النسخ",
            android.widget.Toast.LENGTH_SHORT,
        ).show()
    }

    fun shareClean() {
        runCatching {
            ctx.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, cleanClipboardText),
                    if (Lang.en) "Share" else "مشاركة",
                ),
            )
        }
    }

    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, borderColor, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header row: icon + label + Copy / Share / Expand buttons.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Article,
                contentDescription = null,
                tint = secondaryColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = effectiveLabel,
                color = secondaryColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { copyClean() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (justCopied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = if (Lang.en) "Copy" else "نسخ",
                    tint = if (justCopied) primaryColor else secondaryColor,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { shareClean() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.IosShare,
                    contentDescription = if (Lang.en) "Share" else "مشاركة",
                    tint = secondaryColor,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { openFullscreen = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInFull,
                    contentDescription = if (Lang.en) "Expand" else "توسيع",
                    tint = secondaryColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        if (effectiveTitle != null) {
            Text(
                text = effectiveTitle,
                color = primaryColor,
                fontSize = 17.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleMedium.copy(
                    textDirection = TextDirection.Content,
                    letterSpacing = 0.sp,
                ),
            )
        }

        if (effectiveSubtitle != null) {
            Text(
                text = effectiveSubtitle,
                color = secondaryColor,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    textDirection = TextDirection.Content,
                    letterSpacing = 0.sp,
                ),
            )
        }

        SelectionContainer {
            CopyCardBody(
                content = content,
                primaryColor = primaryColor,
                dividerColor = borderColor,
                collapsed = isVeryLong && !expanded,
                fontSize = 15.5.sp,
                lineHeight = 27.sp,
            )
        }

        if (isVeryLong) {
            Text(
                text = if (expanded) {
                    if (Lang.en) "Show less" else "اعرض أقل"
                } else {
                    if (Lang.en) "Show all" else "اعرض الكل"
                },
                color = secondaryColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
            )
        }
    }

    if (openFullscreen) {
        Dialog(
            onDismissRequest = { openFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(fullscreenBg)
                    .systemBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { openFullscreen = false }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (Lang.en) "Close" else "إغلاق",
                            tint = primaryColor,
                        )
                    }
                    Text(
                        text = effectiveLabel,
                        color = secondaryColor,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { copyClean() }) {
                        Icon(
                            imageVector = if (justCopied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = if (Lang.en) "Copy" else "نسخ",
                            tint = primaryColor,
                        )
                    }
                    IconButton(onClick = { shareClean() }) {
                        Icon(
                            imageVector = Icons.Outlined.IosShare,
                            contentDescription = if (Lang.en) "Share" else "مشاركة",
                            tint = primaryColor,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = borderColor)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (effectiveTitle != null) {
                        Text(
                            text = effectiveTitle,
                            color = primaryColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 21.sp,
                            lineHeight = 29.sp,
                            style = MaterialTheme.typography.titleLarge.copy(
                                textDirection = TextDirection.Content,
                                letterSpacing = 0.sp,
                            ),
                        )
                    }
                    if (effectiveSubtitle != null) {
                        Text(
                            text = effectiveSubtitle,
                            color = secondaryColor,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDirection = TextDirection.Content,
                                letterSpacing = 0.sp,
                            ),
                        )
                    }
                    SelectionContainer {
                        CopyCardBody(
                            content = content,
                            primaryColor = primaryColor,
                            dividerColor = borderColor,
                            collapsed = false,
                            fontSize = 17.sp,
                            lineHeight = 30.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyCardBody(
    content: String,
    primaryColor: Color,
    dividerColor: Color,
    collapsed: Boolean,
    fontSize: TextUnit,
    lineHeight: TextUnit,
) {
    val displayText = remember(content, collapsed) {
        if (!collapsed) content
        else content.lines().take(16).joinToString("\n").take(1100).trimEnd() + "…"
    }
    val segments = remember(displayText) { segmentPoetryText(displayText) }
    val bodyStyle = MaterialTheme.typography.bodyLarge.copy(
        textDirection = TextDirection.Content,
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = 0.sp,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        segments.forEach { seg ->
            when (seg) {
                is TextSegment.Poem -> PoetryBlock(
                    verses = seg.verses,
                    color = primaryColor,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                )
                is TextSegment.Prose -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        seg.text.lines().forEach { rawLine ->
                            val line = rawLine.trimEnd()
                            when {
                                line.isBlank() -> Spacer(Modifier.height(4.dp))
                                standaloneRuleLineRe.matches(line) -> HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    thickness = 1.dp,
                                    color = dividerColor,
                                )
                                line.startsWith("#") -> {
                                    val lvl = line.takeWhile { it == '#' }.length
                                    Text(
                                        text = najeInlineAnnotated(line.trimStart('#', ' ')),
                                        color = primaryColor,
                                        style = (if (lvl <= 2) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall)
                                            .copy(textDirection = TextDirection.Content, letterSpacing = 0.sp),
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                else -> Text(
                                    text = najeInlineAnnotated(line),
                                    color = primaryColor,
                                    style = bodyStyle,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
