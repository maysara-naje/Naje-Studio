package com.qelva.naje

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** User-facing copy must never name an underlying model or provider. */
class CopyGuardTest {
    private val banned = Regex("""\b(gemini|gpt|openai|chatgpt|claude|anthropic|llama|mistral|deepseek|grok|imagen|veo|flux|elevenlabs)\b""", RegexOption.IGNORE_CASE)
    @Test fun noProviderNamesInStrings() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }
        val hits = res.walk().filter { it.name.startsWith("strings") && it.extension == "xml" }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if (banned.containsMatchIn(l)) "${f.parentFile.name}/${f.name}:${i + 1}: ${l.trim().take(120)}" else null } }.toList()
        assertTrue("Provider names in user-facing strings:\n" + hits.joinToString("\n"), hits.isEmpty())
    }
}
