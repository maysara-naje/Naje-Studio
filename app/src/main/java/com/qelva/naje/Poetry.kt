package com.qelva.naje

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

/** A single classical Arabic verse (بيت) split into its two hemistichs (صدر / عجز). */
data class PoetryVerse(val sadr: String, val ajuz: String)

/** Ordered prose and poetry segments produced from a reply or copy-card body. */
sealed class TextSegment {
    data class Prose(val text: String) : TextSegment()
    data class Poem(val verses: List<PoetryVerse>) : TextSegment()
}

private val horizontalRuleRe = Regex("^\\s*(\\*{3,}|-{3,}|_{3,})\\s*$")
private val markdownBlockPrefixRe = Regex("^\\s*(#{1,6}\\s|>|[-*•]\\s+|\\d+[.)]\\s+|[↳↪]|!\\[|\\|)")
private val tripleStarSepRe = Regex("\\s*\\*{3,}\\s*")
private val rubElHizbSepRe = Regex("\\s*۞\\s*")
private val singleStarSepRe = Regex("\\s+\\*\\s+")
private val pipeSepRe = Regex("\\s*\\|\\s*")
private val arabicDiacriticsRe = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
private val arabicLetterRe = Regex("[\\u0621-\\u064A\\u0671-\\u06D3]")
private val latinOrDigitRe = Regex("[A-Za-z0-9\\u0660-\\u0669\\u06F0-\\u06F9]")
private val urlOrTagRe = Regex("(?i)https?://|www\\.|[#@]")
private val nonPoetryPunctRe = Regex("[:：;؛\\[\\]{}<>`~\\\\/=+_]")
private val emailOrProseStartRe = Regex(
    "^(?:الموضوع|إلى|من|التاريخ|السلام عليكم|تحية طيبة|مع خالص|وتفضلوا|أرجو|نرجو|عزيزي|السيد|الأخ|الأخت|ملاحظة|تنبيه)\\b",
)

internal fun stripArabicDiacritics(s: String): String = arabicDiacriticsRe.replace(s, "")

private fun hasArabicDiacritics(s: String): Boolean = arabicDiacriticsRe.containsMatchIn(s)

private fun countArabicLetters(s: String): Int = arabicLetterRe.findAll(s).count()

private fun baseCharLength(s: String): Int = stripArabicDiacritics(s).trim().length

private fun wordCount(s: String): Int = s.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

private fun stripOuterStarEmphasis(s: String): String {
    val t = s.trim()
    if (t.length >= 4 && t.startsWith("**") && t.endsWith("**") && !t.substring(2, t.length - 2).contains("**")) {
        return t.substring(2, t.length - 2).trim()
    }
    return t
}

private fun isValidExplicitHemistich(part: String): Boolean {
    val t = part.trim()
    if (t.isEmpty()) return false
    val arabicLetters = countArabicLetters(t)
    if (arabicLetters < 4) return false
    val baseLen = baseCharLength(t)
    if (baseLen < 4 || baseLen > 95) return false
    val words = wordCount(t)
    if (words < 1 || words > 13) return false
    if (urlOrTagRe.containsMatchIn(t)) return false
    return true
}

/**
 * Parses a single line containing an explicit hemistich separator (`***`, `۞`, `*`, or `|`).
 * Standalone horizontal rules like `***` return null. Preserves all Arabic tashkeel.
 */
fun parseExplicitVerseLine(rawLine: String): PoetryVerse? {
    val line = rawLine.trim()
    if (line.isEmpty()) return null
    if (horizontalRuleRe.matches(line)) return null
    if (markdownBlockPrefixRe.containsMatchIn(line)) return null

    val parts: List<String>? = when {
        tripleStarSepRe.containsMatchIn(line) -> {
            val split = tripleStarSepRe.split(line)
            if (split.size == 2) split else null
        }
        rubElHizbSepRe.containsMatchIn(line) -> {
            val split = rubElHizbSepRe.split(line)
            if (split.size == 2) split else null
        }
        singleStarSepRe.containsMatchIn(line) -> {
            val split = singleStarSepRe.split(line)
            if (split.size == 2 && !split[0].contains('*') && !split[1].contains('*')) split else null
        }
        line.contains('|') && !line.startsWith('|') && !line.endsWith('|') -> {
            val split = pipeSepRe.split(line)
            if (split.size == 2) split else null
        }
        else -> null
    }

    if (parts == null) return null
    val sadr = stripOuterStarEmphasis(parts[0])
    val ajuz = stripOuterStarEmphasis(parts[1])
    if (!isValidExplicitHemistich(sadr) || !isValidExplicitHemistich(ajuz)) return null
    // Require at least 2 words in at least one hemistich to reject simple choices like "نعم | لا".
    if (wordCount(sadr) < 2 && wordCount(ajuz) < 2) return null
    return PoetryVerse(sadr = sadr, ajuz = ajuz)
}

/** True when a line looks like a standalone Arabic hemistich candidate (no explicit separator). */
private fun isStandaloneHemistichCandidate(rawLine: String, isSadr: Boolean): Boolean {
    val line = rawLine.trim()
    if (line.isEmpty()) return false
    if (horizontalRuleRe.matches(line)) return false
    if (markdownBlockPrefixRe.containsMatchIn(line)) return false
    if (latinOrDigitRe.containsMatchIn(line)) return false
    if (urlOrTagRe.containsMatchIn(line)) return false
    if (nonPoetryPunctRe.containsMatchIn(line)) return false
    if (emailOrProseStartRe.containsMatchIn(line)) return false
    // Reject emojis / supplementary symbols common in social posts.
    if (line.any { ch -> Character.isSurrogate(ch) || Character.getType(ch) == Character.OTHER_SYMBOL.toInt() }) return false
    // Sentences ending with a period or colon are prose, not hemistichs.
    if (line.endsWith('.') || line.endsWith('۔')) return false
    if (isSadr && (line.endsWith('؟') || line.endsWith('?') || line.endsWith('!'))) return false
    val words = wordCount(line)
    if (words < 2 || words > 9) return false
    val baseLen = baseCharLength(line)
    if (baseLen < 10 || baseLen > 56) return false
    val arabicLetters = countArabicLetters(line)
    if (arabicLetters < 7) return false
    return true
}

private fun areBalancedHemistichs(sadr: String, ajuz: String): Boolean {
    val a = baseCharLength(sadr)
    val b = baseCharLength(ajuz)
    if (a <= 0 || b <= 0) return false
    val lo = min(a, b).toDouble()
    val hi = max(a, b).toDouble()
    return lo / hi >= 0.45
}

private fun rhymeSuffix(line: String): String {
    val letters = stripArabicDiacritics(line).filter { arabicLetterRe.matches(it.toString()) }
    return if (letters.length >= 2) letters.takeLast(2) else letters
}

private fun rhymeChar(line: String): Char? {
    val letters = stripArabicDiacritics(line).filter { arabicLetterRe.matches(it.toString()) }
    return letters.lastOrNull()
}

private fun hasSharedRhyme(verses: List<PoetryVerse>): Boolean {
    if (verses.size < 2) return false
    val ajuzEndings = verses.mapNotNull { rhymeChar(it.ajuz) }
    if (ajuzEndings.size >= 2) {
        val topCount = ajuzEndings.groupingBy { it }.eachCount().values.maxOrNull() ?: 0
        if (topCount >= 2 && topCount * 2 >= verses.size) return true
    }
    // Also accept couplet rhyme (مثنوي / AABB) where each verse's own sadr & ajuz rhyme.
    val coupletMatches = verses.count { v ->
        val s = rhymeSuffix(v.sadr)
        val a = rhymeSuffix(v.ajuz)
        s.isNotEmpty() && a.isNotEmpty() && s.last() == a.last()
    }
    return coupletMatches == verses.size
}

/**
 * Splits [text] into ordered [TextSegment.Prose] and [TextSegment.Poem] segments.
 *
 * Detects:
 * 1. Verse groups of >= 2 consecutive lines/paragraphs matching `صدر <sep> عجز`
 *    where `<sep>` is `***`, `*`, `۞`, or `|` (single blank lines allowed between verses).
 * 2. Blank-line-separated 2-line classical Arabic stanzas (>= 2 stanzas = >= 2 verses).
 * 3. Contiguous even runs (>= 4 lines = >= 2 verses) of balanced short Arabic hemistichs
 *    with shared rhyme, tashkeel, or tight meter-like length consistency.
 *
 * Keeps all tashkeel intact and never treats a standalone `***` rule as poetry.
 */
fun segmentPoetryText(text: String): List<TextSegment> {
    if (text.isBlank()) return listOf(TextSegment.Prose(text))
    val lines = text.lines()
    val result = mutableListOf<TextSegment>()
    val proseBuf = mutableListOf<String>()

    fun flushProse() {
        if (proseBuf.isNotEmpty()) {
            // Trim empty lines at boundaries only when sandwiched next to a poem; preserve internal blanks.
            val joined = proseBuf.joinToString("\n")
            if (joined.isNotBlank()) {
                result.add(TextSegment.Prose(joined.trim('\n')))
            }
            proseBuf.clear()
        }
    }

    var i = 0
    while (i < lines.size) {
        // 1. Try explicit-separator verse group (>= 2 verses, allowing blank lines between verses).
        val firstExplicit = parseExplicitVerseLine(lines[i])
        if (firstExplicit != null) {
            val verses = mutableListOf(firstExplicit)
            var lastVerseIdx = i
            var j = i + 1
            while (j < lines.size) {
                if (lines[j].isBlank()) {
                    j++
                    continue
                }
                val nextV = parseExplicitVerseLine(lines[j])
                if (nextV != null) {
                    verses.add(nextV)
                    lastVerseIdx = j
                    j++
                } else {
                    break
                }
            }
            if (verses.size >= 2) {
                flushProse()
                result.add(TextSegment.Poem(verses))
                i = lastVerseIdx + 1
                // Skip trailing blank line right after poem if more content follows.
                while (i < lines.size && lines[i].isBlank()) i++
                continue
            }
        }

        // 2. Try blank-line-separated 2-line Arabic stanzas (>= 2 consecutive stanzas).
        if (i + 1 < lines.size &&
            isStandaloneHemistichCandidate(lines[i], isSadr = true) &&
            isStandaloneHemistichCandidate(lines[i + 1], isSadr = false) &&
            areBalancedHemistichs(lines[i], lines[i + 1]) &&
            (i + 2 >= lines.size || lines[i + 2].isBlank())
        ) {
            val verses = mutableListOf(PoetryVerse(lines[i].trim(), lines[i + 1].trim()))
            var lastIdx = i + 1
            var j = i + 2
            while (j < lines.size) {
                if (!lines[j].isBlank()) break
                while (j < lines.size && lines[j].isBlank()) j++
                if (j + 1 < lines.size &&
                    isStandaloneHemistichCandidate(lines[j], isSadr = true) &&
                    isStandaloneHemistichCandidate(lines[j + 1], isSadr = false) &&
                    areBalancedHemistichs(lines[j], lines[j + 1]) &&
                    (j + 2 >= lines.size || lines[j + 2].isBlank())
                ) {
                    verses.add(PoetryVerse(lines[j].trim(), lines[j + 1].trim()))
                    lastIdx = j + 1
                    j += 2
                } else {
                    break
                }
            }
            if (verses.size >= 2) {
                flushProse()
                result.add(TextSegment.Poem(verses))
                i = lastIdx + 1
                while (i < lines.size && lines[i].isBlank()) i++
                continue
            }
        }

        // 3. Try contiguous run of >= 4 even short Arabic hemistich lines (no blank lines inside).
        if (lines[i].isNotBlank() && isStandaloneHemistichCandidate(lines[i], isSadr = true)) {
            var j = i
            while (j < lines.size && lines[j].isNotBlank()) j++
            val runLen = j - i
            if (runLen >= 4 && runLen % 2 == 0) {
                val runLines = lines.subList(i, j)
                val pairs = (0 until runLen step 2).map { k -> runLines[k] to runLines[k + 1] }
                val allValid = pairs.all { (s, a) ->
                    isStandaloneHemistichCandidate(s, isSadr = true) &&
                        isStandaloneHemistichCandidate(a, isSadr = false) &&
                        areBalancedHemistichs(s, a)
                }
                if (allValid) {
                    val verses = pairs.map { (s, a) -> PoetryVerse(s.trim(), a.trim()) }
                    val lengths = runLines.map { baseCharLength(it) }
                    val tightMeter = lengths.min() > 0 && lengths.max().toDouble() / lengths.min().toDouble() <= 1.8
                    val withDiacritics = runLines.any { hasArabicDiacritics(it) }
                    if (hasSharedRhyme(verses) || withDiacritics || tightMeter) {
                        flushProse()
                        result.add(TextSegment.Poem(verses))
                        i = j
                        while (i < lines.size && lines[i].isBlank()) i++
                        continue
                    }
                }
            }
        }

        proseBuf.add(lines[i])
        i++
    }

    flushProse()
    if (result.isEmpty()) return listOf(TextSegment.Prose(text))
    return result
}

/**
 * Formats copy-card text cleanly for clipboard / share:
 * poetry verses are formatted in the clean two-line hemistich form without `***` or separators;
 * non-poetry text is returned unchanged.
 */
fun formatTextForClipboard(text: String): String {
    val segments = segmentPoetryText(text)
    if (segments.none { it is TextSegment.Poem }) return text
    return segments.joinToString("\n\n") { seg ->
        when (seg) {
            is TextSegment.Prose -> seg.text
            is TextSegment.Poem -> seg.verses.joinToString("\n\n") { v -> "${v.sadr}\n${v.ajuz}" }
        }
    }.trim()
}

/**
 * Renders classical Arabic poetry verses centred in RTL:
 * - Side by side (`صدر` right, gap, `عجز` left) when measured single-line widths fit available width.
 * - Stacked and centred (`صدر` above `عجز`, tight pairing, clear spacing between verses) on narrower screens.
 * Never renders `***` or any hemistich separator.
 */
@Composable
fun PoetryBlock(
    verses: List<PoetryVerse>,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.5.sp,
    lineHeight: TextUnit = 28.sp,
) {
    if (verses.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val verseStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = 0.sp,
        textDirection = TextDirection.Rtl,
        textAlign = TextAlign.Center,
    )
    val gapDp = 24.dp

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
        ) {
            val availablePx = constraints.maxWidth
            val gapPx = with(density) { gapDp.roundToPx() }
            val padPx = with(density) { 8.dp.roundToPx() }
            val (maxSadrPx, maxAjuzPx) = remember(verses, verseStyle, textMeasurer) {
                var sMax = 0
                var aMax = 0
                for (v in verses) {
                    val sw = textMeasurer.measure(
                        text = v.sadr,
                        style = verseStyle,
                        maxLines = 1,
                        softWrap = false,
                    ).size.width
                    val aw = textMeasurer.measure(
                        text = v.ajuz,
                        style = verseStyle,
                        maxLines = 1,
                        softWrap = false,
                    ).size.width
                    if (sw > sMax) sMax = sw
                    if (aw > aMax) aMax = aw
                }
                sMax to aMax
            }
            val sideBySide = availablePx > 0 && (maxSadrPx + maxAjuzPx + gapPx + padPx) <= availablePx

            if (sideBySide) {
                val sadrColDp = with(density) { (maxSadrPx + 4).toDp() }
                val ajuzColDp = with(density) { (maxAjuzPx + 4).toDp() }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    verses.forEach { v ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(gapDp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = v.sadr,
                                color = color,
                                style = verseStyle,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(sadrColDp),
                            )
                            Text(
                                text = v.ajuz,
                                color = color,
                                style = verseStyle,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(ajuzColDp),
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    verses.forEach { v ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = v.sadr,
                                color = color,
                                style = verseStyle,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = v.ajuz,
                                color = color,
                                style = verseStyle,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
