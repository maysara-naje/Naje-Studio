package com.qelva.naje

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** User-facing copy must never name an underlying AI model or provider (P12-10). Admin keys (`admin_*`) are allowlisted. */
class CopyGuardTest {
    private val banned = Regex(
        """(?:\b(?:gemini|gpt(?:-\d[\w.-]*)?|openai|chatgpt|claude|anthropic|llama|mistral|deepseek|nvidia|nim|kimi|nemotron|grok|imagen|veo|flux|elevenlabs|vertex(?:\s+ai)?|palm|bard|perplexity|cohere|midjourney|sora|dall-?e|qwen|sonnet|opus|haiku|google\s+ai(?:\s+studio)?|google\s+cloud|google\s+grounding|google\s+adk|google)\b|جيميني|جيمناي|أوبن\s*إيه\s*آي|كلود|غروك|جروك|شات\s*جي\s*بي\s*تي|محرك\s*بحث\s*جوجل|جوجل\s*كلاود|جوجل\s*إيه\s*آي)""",
        RegexOption.IGNORE_CASE,
    )
    private val allowedPlatformGoogle = Regex(
        """(?:Google\s+Play|Google\s+Workspace|Google\s+Drive|Google\s+Docs|Google\s+Sheets|Google\s+Slides|Google\s+Forms|Google\s+Keep(?:/Note)?|Google\s+OAuth|Google\s+Connectors?|Google\s*/\s*Drive|Open\s+in\s+Google|Continue\s+with\s+Google|No\s+Google\s+account|Connect\s+your\s+Google\s+account|موصلات\s+Google|فتح\s+في\s+Google|حساب\s+Google|باستخدام\s+Google|مع\s+Google)""",
        RegexOption.IGNORE_CASE,
    )
    // Mirrors the checkVendorStrings exemptions: a url is a technical token — strip it, then scan the prose.
    private val urlRe = Regex("""https?://\S+""")
    private val technicalTokenRe = Regex("""com\.google\.|googleapis\.com|play-services|android\.permission\.|cloud\.google\.com|googleusercontent\.com""")

    private fun scanLiteral(lit: String): String? {
        if (lit.startsWith("/api/")) return null // relative route constant, never displayed
        val scannable = technicalTokenRe.replace(urlRe.replace(lit, ""), "")
        if (scannable.isBlank()) return null
        return banned.find(allowedPlatformGoogle.replace(scannable, ""))?.value
    }

    /** Platform-integration namings that legitimately appear in user-visible Kotlin copy
     * (connector / Drive / Workspace / sign-in vocabulary), mirroring [allowedPlatformGoogle]. */
    private val allowedKtGoogle = Regex(
        """Google\s*(?:/\s*)?Drive|Google\s+Docs|Google\s+Sheets|Google\s+Slides|Google\s+Forms|Google\s+Keep(?:/Note)?|Google\s+Workspace|Google\s+Connectors|Google\s+OAuth|Google\s+account|Google\s+button|Google\s+search\s+preview|appearance\s+in\s+Google|Open\s+in\s+Google|فتح\s+في\s+Google|موصلات\s+Google""",
        RegexOption.IGNORE_CASE,
    )
    private val domainWithGoogle = Regex("""(?i)[\w.-]*google[\w.-]*\.[a-z]{2,}(?:\.[a-z]{2,})?""")
    private val urlOnly = Regex("""^https?://\S+$""")
    private val lowerTokenOnly = Regex("""^[a-z0-9_.\-/:@ ]+$""")
    private val logTagGoogle = Regex("""(?i)google\s*[:\[].*""")
    private val sinkCall = Regex("""\b(?:Text|l|L|loc|tr)\s*\(""")
    private val contentDescValue = Regex("""contentDescription\s*=\s*"""")
    private val pairKeyAfter = Regex("""^\s+to\b""")
    private val blockedListDecl = Regex("""(?i)(?:blocked|banned|denylist|blocklist|cost_words?)\w*\s*=\s*(?:listOf|setOf|mapOf)\s*\(""")

    /** Strip // and /* */ comments, keeping strings intact and newlines in place (offsets stay aligned). */
    private fun stripKtComments(src: String): String {
        val out = StringBuilder(src.length)
        var i = 0
        while (i < src.length) {
            val c = src[i]
            if (c == '"' && src.startsWith("\"\"\"", i)) {
                val j = src.indexOf("\"\"\"", i + 3)
                val end = if (j < 0) src.length else j + 3
                out.append(src, i, end); i = end
            } else if (c == '"') {
                var j = i + 1
                while (j < src.length && src[j] != '"' && src[j] != '\n') { if (src[j] == '\\') j++; j++ }
                val end = if (j < src.length && src[j] == '"') j + 1 else j
                out.append(src, i, end); i = end
            } else if (c == '/' && i + 1 < src.length && src[i + 1] == '/') {
                val j = src.indexOf('\n', i)
                val end = if (j < 0) src.length else j
                repeat(end - i) { out.append(' ') }; i = end
            } else if (c == '/' && i + 1 < src.length && src[i + 1] == '*') {
                val j = src.indexOf("*/", i + 2)
                val end = if (j < 0) src.length else j + 2
                for (k in i until end) out.append(if (src[k] == '\n') '\n' else ' ')
                i = end
            } else { out.append(c); i++ }
        }
        return out.toString()
    }

    /** Triple of (literal content, start offset, end offset) for every "..." / """...""" literal. */
    private fun ktLiterals(code: String): List<Triple<String, Int, Int>> {
        val res = mutableListOf<Triple<String, Int, Int>>()
        var i = 0
        while (i < code.length) {
            if (code[i] == '"' && code.startsWith("\"\"\"", i)) {
                val j = code.indexOf("\"\"\"", i + 3)
                val end = if (j < 0) code.length else j + 3
                res += Triple(code.substring(i + 3, if (j < 0) code.length else j), i, end)
                i = end
            } else if (code[i] == '"') {
                var j = i + 1
                while (j < code.length && code[j] != '"' && code[j] != '\n') { if (code[j] == '\\') j++; j++ }
                if (j < code.length && code[j] == '"') { res += Triple(code.substring(i + 1, j), i, j + 1); i = j + 1 }
                else i = j
            } else i++
        }
        return res
    }

    /** Skip over a "..." / """...""" literal starting at [i]; returns the offset past its end. */
    private fun skipKtString(code: String, i: Int): Int {
        if (code.startsWith("\"\"\"", i)) { val j = code.indexOf("\"\"\"", i + 3); return if (j < 0) code.length else j + 3 }
        var j = i + 1
        while (j < code.length && code[j] != '"' && code[j] != '\n') { if (code[j] == '\\') j++; j++ }
        return if (j < code.length && code[j] == '"') j + 1 else j
    }

    /** Balanced paren range starting at [open] (the offset of `(`), strings skipped. */
    private fun parenRange(code: String, open: Int): IntRange {
        var depth = 0; var i = open; var end = code.length
        while (i < code.length) {
            val c = code[i]
            if (c == '"') { i = skipKtString(code, i); continue }
            if (c == '(') depth++
            if (c == ')') { depth--; if (depth == 0) { end = i + 1; break } }
            i++
        }
        return open..end
    }

    /** Char ranges of `BLOCKED_... = listOf/setOf/mapOf(...)` denylist definitions (they name vendors on purpose). */
    private fun blockedListRanges(code: String): List<IntRange> =
        blockedListDecl.findAll(code).map { parenRange(code, it.range.last) }.toList()

    /** Argument-list ranges of UI-sink calls (`Text(...)`, `l("ar","en")`, ...) in comment-free code. */
    private fun sinkRanges(code: String): List<IntRange> =
        sinkCall.findAll(code).map { parenRange(code, it.range.last) }.toList()

    /**
     * Same vendor-name guard as [noProviderNamesInStrings], but for inline Kotlin UI copy
     * (`Text(...)`, `l("ar","en")`, ...). Only string-literal *contents* are checked, so internal
     * model ids (`"veo"`), imports, log tags, URLs and the sanitizer/denylist definitions themselves
     * (which must name vendors to do their job) do not count as user-visible leaks.
     */
    @Test
    fun noProviderNamesInKotlinLiterals() {
        val ktRoot = listOf(File("app/src/main/java"), File("src/main/java")).first { it.exists() }
        val hits = mutableListOf<String>()
        ktRoot.walk().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            val code = stripKtComments(f.readText())
            val blocked = blockedListRanges(code)
            val sinks = sinkRanges(code)
            val descPoints = contentDescValue.findAll(code).map { it.range.last }.toSet()
            for ((lit, start, end) in ktLiterals(code)) {
                if (lit.isEmpty() || lit.contains("admin_")) continue
                if (blocked.any { start in it }) continue
                val lineStart = code.lastIndexOf('\n', start).let { if (it < 0) 0 else it + 1 }
                val lineEnd = code.indexOf('\n', start).let { if (it < 0) code.length else it }
                val line = code.substring(lineStart, lineEnd)
                if (line.contains("Regex(")) continue
                if (line.contains(" to \"Naje") || line.contains(" to \"ناجي")) continue
                if (lit.contains("\\\\") || lit.contains("(?")) continue // regex syntax, not UI copy
                if (logTagGoogle.matches(lit)) continue // `google: ...` / `google[...] ...` log tags
                if (urlOnly.matches(lit)) continue // link targets, not displayed names
                // Internal ids/keys are all-lowercase tokens; UI copy always has capitals or
                // non-ASCII text. A lowercase token still counts when it is displayed: passed
                // inline to a UI sink (e.g. Text("gemini")) or a contentDescription value —
                // but never as a comparison operand (`== "veo"`) or a map key (`"veo" to ...`).
                if (lowerTokenOnly.matches(lit)) {
                    val before = code.substring(maxOf(0, start - 8), start).trimEnd()
                    val isCompareOperand = before.endsWith("==") || before.endsWith("!=")
                    val isPairKey = pairKeyAfter.containsMatchIn(code.substring(end, minOf(code.length, end + 8)))
                    val isDisplayed = sinks.any { start in it } || start in descPoints
                    if (isCompareOperand || isPairKey || !isDisplayed) continue
                }
                var c = domainWithGoogle.replace(lit, "")
                c = allowedKtGoogle.replace(c, "")
                c = allowedPlatformGoogle.replace(c, "")
                if (banned.containsMatchIn(c)) {
                    val lineNo = code.count { it == '\n' } - code.substring(start).count { it == '\n' } + 1
                    hits += "${f.name}:$lineNo: ${lit.trim().take(120)}"
                }
            }
        }
        assertTrue("Provider names in user-visible Kotlin literals:\n" + hits.joinToString("\n"), hits.isEmpty())
    }

    @Test
    fun noProviderNamesInStrings() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }
        val dbf = DocumentBuilderFactory.newInstance()
        val hits = mutableListOf<String>()
        res.walk()
            .filter { it.isFile && it.name.startsWith("strings") && it.extension == "xml" }
            .forEach { f ->
                val doc = dbf.newDocumentBuilder().parse(f)
                val children = doc.documentElement.childNodes
                for (i in 0 until children.length) {
                    val el = children.item(i) as? Element ?: continue
                    val name = el.getAttribute("name").trim()
                    if (name.startsWith("admin_")) continue
                    val text = el.textContent.orEmpty()
                    val cleaned = allowedPlatformGoogle.replace(text, "")
                    if (banned.containsMatchIn(cleaned)) {
                        hits += "${f.parentFile.name}/${f.name} [$name]: ${text.trim().take(120)}"
                    }
                }
            }
        assertTrue("Provider names in user-facing strings:\n" + hits.joinToString("\n"), hits.isEmpty())
    }

    @Test
    fun newVendorNamesAreBanned() {
        for (term in listOf("nvidia", "NVIDIA", "nim", "NIM", "kimi", "Kimi", "nemotron", "Nemotron")) {
            assertTrue("'$term' must be banned", scanLiteral("failed on $term backend") != null)
        }
        // Word boundaries: innocent substrings stay clean.
        assertTrue(scanLiteral("minimal animal") == null)
        assertTrue(scanLiteral("seqCursorAlpha") == null)
    }

    @Test
    fun vendorNameNextToUrlIsStillCaught() {
        assertTrue(scanLiteral("Generation failed: NVIDIA NIM timed out https://status.example/x") != null)
        assertTrue(scanLiteral("Kimi error (see https://docs.example/help)") != null)
    }

    @Test
    fun technicalLiteralsStayClean() {
        assertTrue(scanLiteral("https://keep.google.com/") == null)
        assertTrue(scanLiteral("https://play.google.com/store/account/subscriptions") == null)
        assertTrue(scanLiteral("vertexaisearch.cloud.google.com") == null)
        assertTrue(scanLiteral("com.google.android.gms.auth") == null)
        assertTrue(scanLiteral("android.permission.CAMERA") == null)
        assertTrue(scanLiteral("/api/bots/connectors/google") == null)
        assertTrue(scanLiteral("Open your Google Drive files.") == null)
    }
}
