package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the image/video template pipeline (tools/gen_templates.js -> Templates.kt).
 * The generator must locate sections by marker (never by fixed line numbers) and must
 * never execute web sources (no eval/new Function); the committed Templates.kt keeps
 * the localized shape (names/descs via tr(), never raw literals that l10n.py owns).
 */
class TemplatesToolTest {
    private fun repoRoot(): File {
        val markers = listOf("settings.gradle.kts", "tools/gen_templates.js")
        return listOf(File("."), File(".."))
            .firstOrNull { d -> markers.all { File(d, it).exists() } }
            ?: error("repo root not found from " + File(".").absolutePath)
    }

    @Test fun generatorUsesNoEvalOrFixedLineSlices() {
        val js = File(repoRoot(), "tools/gen_templates.js").readText()
        assertFalse("eval on web sources is forbidden", Regex("""\beval\s*\(""").containsMatchIn(js))
        assertFalse("new Function on web sources is forbidden", js.contains("new Function"))
        assertFalse(
            "fixed line-number slicing is forbidden",
            Regex("""\.slice\(\d{3,}\s*,\s*\d{3,}""").containsMatchIn(js),
        )
        assertTrue("generator must locate imageTemplates by marker", js.contains("imageTemplates"))
        assertTrue("generator must locate VIDEO_STYLE_TEMPLATES by marker", js.contains("VIDEO_STYLE_TEMPLATES"))
        assertTrue("generator must fail loudly on bad input", js.contains("process.exit(1)"))
    }

    @Test fun legalExtractorFailsClosed() {
        val ts = File(repoRoot(), "tools/legal.ts").readText()
        assertFalse("raw-key fallback leaks keys to users", Regex("""\?\?\s*L\[lg\]\[k\]\s*\?\?""").containsMatchIn(ts))
        assertTrue("missing translations must fail the build", ts.contains("process.exit(1)"))
        assertTrue("extractor must verify coverage", ts.contains("totalCalls"))
    }

    @Test fun committedTemplatesStayLocalizedAndUnique() {
        val kt = File(repoRoot(), "app/src/main/java/com/qelva/naje/Templates.kt").readText()
        val arabic = Regex("[\\u0600-\\u06FF]")
        assertFalse(
            "Templates.kt must not contain raw Arabic literals (names/descs belong to tr()/strings.xml)",
            arabic.containsMatchIn(kt),
        )
        for (list in listOf("IMAGE_TEMPLATES", "VIDEO_TEMPLATES")) {
            val block = kt.substringAfter(list).substringBefore("val ").substringBefore("\n)")
            val ids = Regex("""Tmpl\("([^"]+)"""").findAll(block).map { it.groupValues[1] }.toList()
            assertTrue("$list is empty", ids.isNotEmpty())
            assertEquals("$list has duplicate ids", ids.size, ids.toSet().size)
        }
    }
}
