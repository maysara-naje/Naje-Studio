package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Ten-language i18n contract (ar/en/fr/es/tr/pt/de/zh/ja/hi + system default;
 * "zh" = Simplified Chinese, resources values-b+zh+Hans, tag zh-Hans).
 * Adding a language later = new values-<code> resources + one entry in
 * L10n.SUPPORTED + locales_config + dictionary tables; these tests iterate
 * L10n.SUPPORTED so they cover the new language automatically.
 */
class I18nTest {

    @Test fun systemResolutionPicksFirstSupported() {
        assertEquals("fr", AppLocale.resolve("system", listOf("fr-CA")))
        assertEquals("es", AppLocale.resolve("system", listOf("es-419")))
        assertEquals("tr", AppLocale.resolve("system", listOf("tr-TR")))
        assertEquals("ar", AppLocale.resolve("system", listOf("ar-EG")))
        assertEquals("en", AppLocale.resolve("system", listOf("en-US")))
        assertEquals("tr", AppLocale.resolve("system", listOf("ko-KR", "tr")))
        assertEquals("pt", AppLocale.resolve("system", listOf("pt-BR")))
        assertEquals("pt", AppLocale.resolve("system", listOf("pt-PT")))
        assertEquals("de", AppLocale.resolve("system", listOf("de-DE")))
        assertEquals("de", AppLocale.resolve("system", listOf("de-AT", "fr")))
        assertEquals("zh", AppLocale.resolve("system", listOf("zh-CN")))
        assertEquals("zh", AppLocale.resolve("system", listOf("zh-Hans")))
        assertEquals("zh", AppLocale.resolve("system", listOf("zh")))
        assertEquals("ja", AppLocale.resolve("system", listOf("ja-JP")))
        assertEquals("hi", AppLocale.resolve("system", listOf("hi-IN")))
        assertEquals("hi", AppLocale.resolve("system", listOf("ko-KR", "hi")))
    }

    @Test fun unsupportedSystemFallsBackToEnglish() {
        assertEquals("en", AppLocale.resolve("system", listOf("ko-KR")))
        assertEquals("en", AppLocale.resolve("system", listOf("ko-KR", "ru-RU")))
        assertEquals("en", AppLocale.resolve("system", emptyList()))
        assertEquals("en", AppLocale.resolve(null, emptyList()))
        assertEquals("en", AppLocale.resolve("nope", listOf("ko")))
    }

    @Test fun traditionalChineseIsNotSimplified() {
        // zh-Hant/zh-TW/zh-HK/zh-MO: unsupported, resolution continues, else English.
        assertEquals("en", AppLocale.resolve("system", listOf("zh-Hant")))
        assertEquals("en", AppLocale.resolve("system", listOf("zh-TW")))
        assertEquals("en", AppLocale.resolve("system", listOf("zh-HK")))
        assertEquals("ja", AppLocale.resolve("system", listOf("zh-TW", "ja-JP")))
        assertEquals("zh", AppLocale.resolve("zh", listOf("zh-TW")))
        assertEquals("en", AppLocale.normalize("zh-Hant"))
        assertEquals("zh", AppLocale.normalize("zh-Hans"))
        assertEquals("zh-Hans", AppLocale.systemTag("zh"))
    }

    @Test fun explicitPreferenceWinsOverSystem() {
        assertEquals("ar", AppLocale.resolve("ar", listOf("fr-FR")))
        assertEquals("tr", AppLocale.resolve("tr", listOf("ar-EG")))
        assertEquals("en", AppLocale.resolve("en", listOf("es-ES")))
        assertEquals("de", AppLocale.resolve("de", listOf("ar-EG")))
        assertEquals("hi", AppLocale.resolve("hi", listOf("fr-FR")))
    }

    @Test fun directionRtlOnlyForArabic() {
        assertTrue(AppLocale.isRtl("ar"))
        for (code in L10n.SUPPORTED - "ar") assertFalse(code, AppLocale.isRtl(code))
        Lang.code = "ar"; assertTrue(Lang.rtl)
        for (code in L10n.SUPPORTED - "ar") { Lang.code = code; assertFalse(code, Lang.rtl) }
    }

    @Test fun serverCodeNeverArabicForNonArabic() {
        for (code in L10n.SUPPORTED - "ar") { Lang.code = code; assertEquals("en", Lang.serverCode) }
        Lang.code = "ar"; assertEquals("ar", Lang.serverCode)
    }

    private fun resDir(): File {
        val candidates = listOf(File("src/main/res"), File("app/src/main/res"))
        return candidates.firstOrNull { it.isDirectory }
            ?: error("res dir not found from ${File(".").absolutePath}")
    }

    private fun strings(folder: String): Map<String, String> {
        val dir = File(resDir(), folder)
        assertTrue("missing $folder", dir.isDirectory)
        val out = LinkedHashMap<String, String>()
        val dbf = DocumentBuilderFactory.newInstance()
        dir.listFiles { f -> f.name.startsWith("strings") && f.extension == "xml" }
            ?.sortedBy { it.name }
            ?.forEach { file ->
                val children = dbf.newDocumentBuilder().parse(file).documentElement.childNodes
                for (i in 0 until children.length) {
                    val el = children.item(i) as? Element ?: continue
                    if (el.tagName == "string") {
                        val name = el.getAttribute("name")
                        assertFalse("duplicate key $name in $folder", out.containsKey(name))
                        out[name] = el.textContent.orEmpty()
                    }
                }
            }
        return out
    }

    @Test fun resourceKeyParityPlaceholdersAndNonEmpty() {
        val base = strings("values") // English default fallback
        assertTrue("expected 1236 keys, got ${base.size}", base.size >= 1236)
        val placeholder = Regex("""%\d+\$[sd]|%[sd]""")
        for (code in L10n.SUPPORTED) {
            val map = if (code == "en") base else strings(if (code == "zh") "values-b+zh+Hans" else "values-$code")
            assertEquals("missing keys in $code", emptySet<String>(), base.keys - map.keys)
            assertEquals("extra keys in $code", emptySet<String>(), map.keys - base.keys)
            for ((key, value) in map) {
                assertTrue("empty value $code/$key", value.isNotBlank())
                assertEquals(
                    "placeholders differ $code/$key",
                    placeholder.findAll(base.getValue(key)).map { it.value }.sorted().toList(),
                    placeholder.findAll(value).map { it.value }.sorted().toList(),
                )
            }
            if (code != "ar") {
                // No Arabic UI text in LTR languages (language-name entries exempt).
                val arabic = Regex("""[\u0600-\u06FF]""")
                val offenders = map.filter { (k, v) -> arabic.containsMatchIn(v) && k != "lang_ar" }
                assertTrue("Arabic values in $code: ${offenders.keys}", offenders.isEmpty())
            }
        }
    }

    @Test fun localesConfigListsExactlySupported() {
        val file = File(resDir(), "xml/locales_config.xml")
        val children = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(file).documentElement.childNodes
        val names = mutableListOf<String>()
        for (i in 0 until children.length) {
            val el = children.item(i) as? Element ?: continue
            if (el.tagName == "locale") names += el.getAttribute("android:name")
        }
        val expected = L10n.SUPPORTED.map { if (it == "zh") "zh-Hans" else it }.toSet()
        assertEquals(expected, names.toSet())
        assertEquals(L10n.SUPPORTED.size, names.size)
    }

    @Test fun locPickNeverShowsArabicInLtrLanguages() {
        for (code in L10n.SUPPORTED - "ar") {
            Lang.code = code
            val s = Loc.pick("إلغاء", "Cancel")
            assertFalse("$code shows Arabic: $s", s.any { it in '\u0600'..'\u06FF' })
        }
        Lang.code = "ar"
        assertEquals("إلغاء", Loc.pick("إلغاء", "Cancel"))
    }
}
