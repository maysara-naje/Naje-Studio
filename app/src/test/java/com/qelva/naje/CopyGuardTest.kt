package com.qelva.naje

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** User-facing copy must never name an underlying AI model or provider (P12-10). Admin keys (`admin_*`) are allowlisted. */
class CopyGuardTest {
    private val banned = Regex(
        """(?:\b(?:gemini|gpt(?:-\d[\w.-]*)?|openai|chatgpt|claude|anthropic|llama|mistral|deepseek|grok|imagen|veo|flux|elevenlabs|vertex(?:\s+ai)?|palm|bard|perplexity|cohere|midjourney|sora|dall-?e|qwen|sonnet|opus|haiku|google\s+ai(?:\s+studio)?|google\s+cloud|google\s+grounding|google\s+adk|google)\b|جيميني|جيمناي|أوبن\s*إيه\s*آي|كلود|غروك|جروك|شات\s*جي\s*بي\s*تي|محرك\s*بحث\s*جوجل|جوجل\s*كلاود|جوجل\s*إيه\s*آي)""",
        RegexOption.IGNORE_CASE,
    )
    private val allowedPlatformGoogle = Regex(
        """(?:Google\s+Play|Continue\s+with\s+Google|No\s+Google\s+account|حساب\s+Google|باستخدام\s+Google|مع\s+Google)""",
        RegexOption.IGNORE_CASE,
    )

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
}
