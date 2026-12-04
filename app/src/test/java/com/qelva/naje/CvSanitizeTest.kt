package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Guards for the Cv-1-163 findings: sanitizers, merge contracts, and export CSS. */
@RunWith(RobolectricTestRunner::class)
class CvSanitizeTest {

    // Finding 1 + 12: strict color gate.

    @Test
    fun safeHex_acceptsOnlySixDigitHex() {
        assertEquals("#059669", safeHex("#059669", "#0f172a"))
        assertEquals("#AABBCC".lowercase(), safeHex("#AABBCC", "#0f172a").lowercase())
        assertEquals("#0f172a", safeHex("  #0f172a  ", "#ffffff"))
    }

    @Test
    fun safeHex_rejectsInjectionAndMalformed() {
        // Classic style-attribute breakout from finding 1.
        assertEquals("#0f172a", safeHex("\"><script>alert(1)</script>", "#0f172a"))
        assertEquals("#0f172a", safeHex("#05966933", "#0f172a"))
        assertEquals("#0f172a", safeHex("red", "#0f172a"))
        assertEquals("#0f172a", safeHex("#fff", "#0f172a"))
        assertEquals("#0f172a", safeHex("", "#0f172a"))
        assertEquals("#0f172a", safeHex(null, "#0f172a"))
        assertEquals("#0f172a", safeHex("#gggggg", "#0f172a"))
        assertEquals("#0f172a", safeHex("  ", "#0f172a"))
    }

    // Finding 2 + 13: photo URL gate.

    @Test
    fun photoGate_allowsOnlyInlineRaster() {
        assertTrue(isSafePhotoDataUrl("data:image/jpeg;base64,/9j/4AAQ=="))
        assertTrue(isSafePhotoDataUrl("data:image/png;base64,iVBORw0KGgo="))
        assertTrue(isSafePhotoDataUrl("  data:image/webp;base64,AABB==  "))
    }

    @Test
    fun photoGate_blocksFileRemoteAndSvg() {
        assertFalse(isSafePhotoDataUrl(""))
        assertFalse(isSafePhotoDataUrl("file:///data/user/0/photo.jpg"))
        assertFalse(isSafePhotoDataUrl("content://media/external/images/1"))
        assertFalse(isSafePhotoDataUrl("https://attacker.example/track.png"))
        assertFalse(isSafePhotoDataUrl("data:image/svg+xml;base64,PHN2Zz48L3N2Zz4="))
        assertFalse(isSafePhotoDataUrl("data:text/html;base64,PGI+PC9iPg=="))
        assertFalse(isSafePhotoDataUrl("data:image/jpeg;base64,!!!not-base64!!!"))
    }

    // Finding 7: portfolio/github dedupe.

    @Test
    fun dedupeContactLinks_keepsDistinctDropsDuplicate() {
        assertEquals(listOf("a.com"), dedupeContactLinks("a.com", "a.com"))
        assertEquals(listOf("a.com"), dedupeContactLinks("a.com", "A.COM"))
        assertEquals(listOf("a.com", "github.com/u"), dedupeContactLinks("a.com", "github.com/u"))
        assertEquals(emptyList<String>(), dedupeContactLinks("", "  "))
        assertEquals(listOf("github.com/u"), dedupeContactLinks("", "github.com/u"))
    }

    // Finding 3: ask-form merge contract.

    @Test
    fun askFormMerge_prefersCvThenPatchNeverEnvelope() {
        val cv = JSONObject().put("headline", "Engineer")
        val patch = JSONObject().put("summary", "Ten years")
        assertEquals("Engineer", askFormMergeTarget(JSONObject().put("cv", cv))?.optString("headline"))
        val both = JSONObject().put("patch", patch).put("cv", cv)
        assertEquals("Engineer", askFormMergeTarget(both)?.optString("headline"))
        assertEquals("Ten years", askFormMergeTarget(JSONObject().put("patch", patch))?.optString("summary"))
        // Raw envelope (server metadata, points, errors) must NOT merge into the CV.
        assertNull(askFormMergeTarget(JSONObject().put("headline", "H").put("ok", true)))
        assertNull(askFormMergeTarget(JSONObject()))
    }

    @Test
    fun askFormMetaKeys_filtered() {
        assertTrue(isAskFormMetaKey("error"))
        assertTrue(isAskFormMetaKey("ok"))
        assertFalse(isAskFormMetaKey("headline"))
    }

    // Finding 5.2 + 6: index resolution and bounds-checked writes.

    @Test
    fun itemTargetIndex_matchesIdOrFallsBackToIdx() {
        val arr = JSONArray()
            .put(JSONObject().put("id", "a").put("title", "One"))
            .put(JSONObject().put("title", "NoId"))
        assertEquals(0, itemTargetIndex(arr, "a", 1))
        assertEquals(1, itemTargetIndex(arr, "", 1))
        assertEquals(-1, itemTargetIndex(arr, "", 5))
        assertEquals(-1, itemTargetIndex(arr, "missing", 0))
        assertEquals(-1, itemTargetIndex(JSONArray(), "", 0))
    }

    @Test
    fun updateArrayItem_writesInBoundsOnly() {
        val cv = JSONObject().put("experiences", JSONArray().put(JSONObject().put("title", "T")))
        assertTrue(updateArrayItem(cv, "experiences", 0, "title", "New"))
        assertEquals("New", cv.getJSONArray("experiences").getJSONObject(0).optString("title"))
        assertFalse(updateArrayItem(cv, "experiences", 3, "title", "X"))
        assertFalse(updateArrayItem(cv, "missing", 0, "title", "X"))
        assertFalse(updateArrayItem(JSONObject(), "experiences", 0, "title", "X"))
    }

    // Finding 9: downsample math.

    @Test
    fun sampleSizeFor_boundsLongestSide() {
        assertEquals(1, sampleSizeFor(800, 600, 1024))
        assertEquals(4, sampleSizeFor(4000, 3000, 1024))
        assertEquals(1, sampleSizeFor(0, 100, 1024))
        assertEquals(1, sampleSizeFor(100, 100, 0))
    }

    // Finding 10: photo-excluding signature.

    @Test
    fun cvUiSig_ignoresPhotoButSeesText() {
        val base = JSONObject().put("headline", "Engineer").put("photo", "data:image/jpeg;base64,AAA=")
        val sameText = JSONObject(base.toString()).put("photo", "data:image/jpeg;base64,BBBBBBBBBBBB")
        assertEquals(cvUiSig(base), cvUiSig(sameText))
        val changed = JSONObject(base.toString()).put("headline", "Manager")
        assertTrue(cvUiSig(base) != cvUiSig(changed))
    }

    // Finding 11: level unification.

    @Test
    fun normalizeLangLevel_mapsLegacyToCefr() {
        assertEquals("c1", normalizeLangLevel("fluent"))
        assertEquals("b2", normalizeLangLevel("upper"))
        assertEquals("b1", normalizeLangLevel("intermediate"))
        assertEquals("a2", normalizeLangLevel("basic"))
        assertEquals("c2", normalizeLangLevel("c2"))
        assertEquals("native", normalizeLangLevel("native"))
    }

    // Finding 14: export wrapper keeps sheet padding/background.

    @Test
    fun offscreenWrapper_scopesResetToHtmlBody() {
        val html = "<html><head></head><body><article id=\"naje-cv-sheet\" style=\"padding:38px 44px;background:#123456\">hi</article></body></html>"
        val out = wrapCvHtmlForOffscreenSheet(html, rtl = true)
        // The last <style> block is the injected reset.
        val injected = out.substringAfterLast("<style>").substringBefore("</style>")
        assertTrue(injected.contains("html, body"))
        assertTrue(injected.contains("direction: rtl"))
        // The sheet keeps only sizing in the reset: no margin/padding/background wipe.
        val sheetRule = injected.substringAfter("#naje-cv-sheet")
        assertFalse(sheetRule.contains("padding"))
        assertFalse(sheetRule.contains("background"))
        assertFalse(sheetRule.contains("margin"))
        // The article's own inline padding/background survive the wrapper.
        assertTrue(out.contains("padding:38px 44px"))
        val ltr = wrapCvHtmlForOffscreenSheet(html, rtl = false)
        assertTrue(ltr.contains("direction: ltr"))
        assertTrue(ltr.contains("padding:38px 44px"))
    }
}
