package com.qelva.naje

/**
 * Generated translation tables for inline bilingual strings (see [Loc]).
 * Keys are the exact English (or Arabic) source strings from the code;
 * values are the fr/es/tr/pt/de/zh/ja/hi (or ar/en) translations. Entries whose key
 * contains Kotlin template placeholders ($name / ${expr}) match the
 * runtime string by pattern and substitute the captured values in order.
 * Tables live in I18nDict<Code>.kt / I18nDictArEn.kt (chunked, see those
 * files) and are regenerated from the language workers' JSON.
 */
object I18nDict {
    fun fromEn(s: String, code: String): String {
        if (s.isBlank()) return ""
        val map = when (code) {
            "fr" -> I18N_FR_FROM_EN
            "es" -> I18N_ES_FROM_EN
            "tr" -> I18N_TR_FROM_EN
            "pt" -> I18N_PT_FROM_EN
            "de" -> I18N_DE_FROM_EN
            "zh" -> I18N_ZH_FROM_EN
            "ja" -> I18N_JA_FROM_EN
            "hi" -> I18N_HI_FROM_EN
            "ar" -> I18N_AR_FROM_EN
            else -> return ""
        }
        return lookup(s, map)
    }

    fun fromAr(s: String, code: String): String {
        if (s.isBlank()) return ""
        val map = when (code) {
            "en" -> I18N_EN_FROM_AR
            "fr" -> I18N_FR_FROM_AR
            "es" -> I18N_ES_FROM_AR
            "tr" -> I18N_TR_FROM_AR
            "pt" -> I18N_PT_FROM_AR
            "de" -> I18N_DE_FROM_AR
            "zh" -> I18N_ZH_FROM_AR
            "ja" -> I18N_JA_FROM_AR
            "hi" -> I18N_HI_FROM_AR
            else -> return ""
        }
        return lookup(s, map)
    }

    private val templateCache = HashMap<Int, List<Pair<Regex, String>>>()

    private fun lookup(s: String, map: Map<String, String>): String {
        map[s]?.let { return it }
        val templates = templateCache.getOrPut(System.identityHashCode(map)) {
            map.entries.filter { it.key.contains('$') }.map { (k, v) ->
                val pattern = StringBuilder("^")
                var i = 0
                while (i < k.length) {
                    val c = k[i]
                    if (c == '$') {
                        val rest = k.substring(i)
                        val m = Regex("""^\$\{[^}]*\}|^\$[A-Za-z_][A-Za-z0-9_]*""").find(rest)
                        if (m != null) {
                            pattern.append("(.*?)")
                            i += m.value.length
                            continue
                        }
                        if (rest.startsWith("\${")) {
                            // Truncated template key (nested quotes in source):
                            // the remainder of the runtime string is the value.
                            pattern.append("(.*)")
                            i = k.length
                            continue
                        }
                    }
                    pattern.append(Regex.escape(c.toString()))
                    i++
                }
                pattern.append("$")
                Regex(pattern.toString(), RegexOption.DOT_MATCHES_ALL) to v
            }
        }
        for ((regex, value) in templates) {
            val m = regex.matchEntire(s) ?: continue
            var out = value
            for (g in 1..m.groupValues.lastIndex) {
                val ph = Regex("""\$\{[^}]*\}|\$[A-Za-z_][A-Za-z0-9_]*""").find(out)
                if (ph != null) {
                    out = out.replaceRange(ph.range, m.groupValues[g])
                } else {
                    val dollar = out.indexOf('$')
                    if (dollar < 0) break
                    out = out.substring(0, dollar) + m.groupValues[g]
                }
            }
            return out
        }
        return ""
    }
}
