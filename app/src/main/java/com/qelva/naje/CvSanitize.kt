package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure, JVM-testable guards for the CV HTML/build pipeline (findings Cv-1-163).
 *
 * Everything here is framework-free on purpose: no Android/Compose imports, so
 * Robolectric/plain unit tests can cover the security invariants directly.
 */
private val HEX6_RE = Regex("^#[0-9a-fA-F]{6}$")

/** Strict `#RRGGBB` gate: any non-conforming color falls back (blocks CSS/XSS injection). */
fun safeHex(raw: String?, fallback: String): String =
    raw?.trim()?.takeIf { HEX6_RE.matches(it) } ?: fallback

private val SAFE_DATA_IMG_RE =
    Regex("^data:image/(png|jpeg|jpg|webp);base64,[A-Za-z0-9+/=]+$")

/** Only inline raster data-URLs produced by [Headshot.encode]; blocks file/content/remote/SVG sources. */
fun isSafePhotoDataUrl(photo: String): Boolean = SAFE_DATA_IMG_RE.matches(photo.trim())

/** CEFR unification: legacy detail-pane ids map onto the CEFR codes used by CvBuild + the PDF. */
fun normalizeLangLevel(lvl: String): String = when (lvl.trim()) {
    "fluent" -> "c1"
    "upper" -> "b2"
    "intermediate" -> "b1"
    "basic" -> "a2"
    else -> lvl.trim()
}

/** Portfolio and GitHub must never mirror each other (finding 7): dedupe, keep both when distinct. */
fun dedupeContactLinks(portfolio: String, github: String): List<String> {
    val p = portfolio.trim()
    val g = github.trim()
    return buildList {
        if (p.isNotEmpty()) add(p)
        if (g.isNotEmpty() && !g.equals(p, ignoreCase = true)) add(g)
    }
}

/** Ask-form merge target: only a wrapped `cv`/`patch` object; never the raw envelope (finding 3). */
fun askFormMergeTarget(response: JSONObject): JSONObject? =
    response.optJSONObject("cv") ?: response.optJSONObject("patch")

/** Envelope metadata keys that must never be copied into the CV document. */
fun isAskFormMetaKey(key: String): Boolean = key == "error" || key == "ok"

/** Index of the array item to update: match non-blank `id`, else fall back to `idx` when in bounds. */
fun itemTargetIndex(arr: JSONArray, id: String, idx: Int): Int {
    if (id.isNotEmpty()) {
        for (i in 0 until arr.length()) {
            if (arr.optJSONObject(i)?.optString("id") == id) return i
        }
        return -1
    }
    return if (idx in 0 until arr.length()) idx else -1
}

/** Bounds-checked single-field write; false when the array or index is missing (finding 5.2). */
fun updateArrayItem(cv: JSONObject, key: String, idx: Int, field: String, value: Any): Boolean {
    val arr = cv.optJSONArray(key) ?: return false
    if (idx !in 0 until arr.length()) return false
    arr.optJSONObject(idx)?.put(field, value) ?: return false
    return true
}

/** inSampleSize math for bounded photo decode (finding 9): keeps the longest side within [maxDim]. */
fun sampleSizeFor(width: Int, height: Int, maxDim: Int): Int {
    if (width <= 0 || height <= 0 || maxDim <= 0) return 1
    var sample = 1
    while (width / sample > maxDim || height / sample > maxDim) sample *= 2
    return sample
}

/**
 * Cheap, photo-excluding composition signature (finding 10): the Base64 `photo`
 * field dominates `JSONObject.toString()` cost, so remember-keys skip it.
 */
fun cvUiSig(cv: JSONObject): Int {
    val sb = StringBuilder()
    val keys = cv.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        if (k == "photo") continue
        sb.append(k).append('=').append(cv.opt(k)?.toString()).append(';')
    }
    return sb.toString().hashCode()
}

/**
 * Off-screen 1:1 A4 sheet wrapper for PDF export (finding 14). The reset is
 * scoped to `html, body` only: `#naje-cv-sheet` keeps its inline padding and
 * background so the exported PDF preserves page margins and template colors.
 */
fun wrapCvHtmlForOffscreenSheet(rawHtml: String, rtl: Boolean): String {
    val dir = if (rtl) "rtl" else "ltr"
    val injected = """
        <style>
          html, body {
            margin: 0 !important;
            padding: 0 !important;
            background: #ffffff !important;
            width: 794px !important;
            min-height: 1123px !important;
            direction: $dir;
          }
          #naje-cv-sheet {
            width: 794px !important;
            min-height: 1123px !important;
          }
        </style>
    """.trimIndent()
    val withId = if (rawHtml.contains("naje-cv-sheet")) {
        rawHtml
    } else if (rawHtml.contains("<body", ignoreCase = true)) {
        rawHtml.replaceFirst(Regex("(<body[^>]*>)", RegexOption.IGNORE_CASE), "$1<div id=\"naje-cv-sheet\">")
            .replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "</div></body>")
    } else {
        "<div id=\"naje-cv-sheet\">$rawHtml</div>"
    }
    return if (withId.contains("</head>", ignoreCase = true)) {
        withId.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$injected</head>")
    } else {
        "$injected$withId"
    }
}
