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
