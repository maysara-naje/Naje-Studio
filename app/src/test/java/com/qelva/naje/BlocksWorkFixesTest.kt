package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit tests for the dec3 Blocks-2-162 review fixes: honest refund/quote UX, poll send states,
 * stage payload guards, DOM SVG sanitization, clarification gating, and assessment integrity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlocksWorkFixesTest {

    private fun withLang(en: Boolean, block: () -> Unit) {
        val prev = Lang.en
        Lang.en = en
        try {
            block()
        } finally {
            Lang.en = prev
        }
    }

    // ---------- [1] refund honesty ----------

    @Test fun workStatusLabelNeverPromisesRefund() {
        withLang(false) {
            assertEquals("توقف", workStatusLabel("BLOCKED"))
            assertEquals("فشل", workStatusLabel("FAILED"))
        }
        withLang(true) {
            assertEquals("Blocked", workStatusLabel("BLOCKED"))
            assertEquals("Failed", workStatusLabel("FAILED"))
        }
    }

    @Test fun workRefundNoteOnlyOnServerProof() {
        withLang(false) {
            assertNull(workRefundNote("SUCCEEDED", null, null))
            assertNull(workRefundNote("QUEUED", null, null))
            val noProof = workRefundNote("FAILED", null, null)
            assertNotNull(noProof)
            assertTrue(noProof!!.contains("رصيد"))
            assertFalse(noProof.contains("ورجعتلك"))
            val pending = workRefundNote("BLOCKED", "PENDING", 10)
            assertNotNull(pending)
            assertFalse(pending!!.contains("ورجعتلك"))
            assertEquals("ورجعتلك 50 نقاط", workRefundNote("FAILED", "REFUNDED", 50))
            assertEquals("رجعت النقاط", workRefundNote("BLOCKED", "REFUNDED", null))
        }
        withLang(true) {
            assertTrue(workRefundNote("FAILED", null, null)!!.contains("balance"))
            assertTrue(workRefundNote("FAILED", "REFUNDED", 50)!!.contains("50"))
        }
    }

    @Test fun skillWorkParsesRefundFields() {
        val w = SkillWork.fromJson(
            JSONObject("""{"status":"FAILED","jobId":"abc","refundStatus":"REFUNDED","refundedCredits":42}"""),
        )
        assertEquals("REFUNDED", w.refundStatus)
        assertEquals(42, w.refundedCredits)
        val w2 = SkillWork.fromJson(JSONObject("""{"status":"FAILED"}"""))
        assertNull(w2.refundStatus)
        assertNull(w2.refundedCredits)
    }

    // ---------- [2] quote expiry ----------

    @Test fun missingQuoteExpiryIsAlreadyExpired() {
        val w = SkillWork.fromJson(JSONObject("""{"status":"AWAITING_APPROVAL","quote":{"amount":50}}"""))
        assertNotNull(w.quote)
        assertEquals(-1L, w.quote!!.expiresAt)
        assertTrue(isQuoteExpired(w.quote, System.currentTimeMillis()))
    }

    @Test fun quoteExpiryBounds() {
        assertTrue(isQuoteExpired(null, 0L))
        assertTrue(isQuoteExpired(SkillWorkQuote(10, -1L), 0L))
        assertTrue(isQuoteExpired(SkillWorkQuote(10, 1_000L), 1_001L))
        assertFalse(isQuoteExpired(SkillWorkQuote(10, 2_000L), 1_000L))
        // Exact boundary: expiry moment itself is still usable, anything after is not.
        assertFalse(isQuoteExpired(SkillWorkQuote(10, 1_000L), 1_000L))
    }

    // ---------- [4] poll send states ----------

    @Test fun pollOptionsLockOnlyWhileSendingOrSent() {
        assertFalse(pollOptionsLocked(PollSendState.IDLE))
        assertTrue(pollOptionsLocked(PollSendState.SENDING))
        assertTrue(pollOptionsLocked(PollSendState.SENT))
        assertFalse(pollOptionsLocked(PollSendState.FAILED))
    }

    // ---------- [5][7] stage payload guards ----------

    @Test fun stageDataUrlCapBoundary() {
        assertFalse(stageDataUrlTooLarge("data:image/png;base64,xx"))
        assertFalse(stageDataUrlTooLarge("x".repeat(STAGE_DATA_URL_MAX_CHARS)))
        assertTrue(stageDataUrlTooLarge("x".repeat(STAGE_DATA_URL_MAX_CHARS + 1)))
    }

    @Test fun attachMimeAllowlistBlocksActiveContent() {
        assertEquals("image/png", normalizeStageAttachMime("image/png"))
        assertEquals("image/jpeg", normalizeStageAttachMime("image/jpeg; charset=binary"))
        assertEquals("application/pdf", normalizeStageAttachMime("application/pdf"))
        assertNull(normalizeStageAttachMime("image/svg+xml"))
        assertNull(normalizeStageAttachMime("application/svg+xml"))
        assertNull(normalizeStageAttachMime("text/html"))
        assertNull(normalizeStageAttachMime("application/x-sh"))
        assertNull(normalizeStageAttachMime(""))
    }

    // ---------- [9] SVG sanitizer ----------

    @Test fun svgKeepsBenignShapes() {
        val clean = sanitizeSvgMarkup(
            """<svg viewBox="0 0 100 100"><rect width="10" height="10" fill="red"/><circle cx="50" cy="50" r="40"/></svg>""",
        )
        assertNotNull(clean)
        assertTrue(clean!!.contains("<rect"))
        assertTrue(clean.contains("<circle"))
        assertTrue(clean.contains("viewBox"))
    }

    @Test fun svgDropsScriptAndEventHandlers() {
        val clean = sanitizeSvgMarkup(
            """<svg viewBox="0 0 10 10"><rect width="5" height="5" onclick="alert(1)" onload="alert(2)"/><script>alert(3)</script></svg>""",
        )
        assertNotNull(clean)
        assertFalse(clean!!.contains("<script", ignoreCase = true))
        assertFalse(clean.contains("onclick", ignoreCase = true))
        assertFalse(clean.contains("onload", ignoreCase = true))
        assertTrue(clean.contains("<rect"))
    }

    @Test fun svgDropsJavascriptHrefsAndAnchors() {
        val clean = sanitizeSvgMarkup(
            """<svg viewBox="0 0 10 10"><text>click</text><a href="javascript:alert(1)"><text>trap</text></a><rect width="5" height="5" fill="&#106;avascript:alert(1)"/></svg>""",
        )
        assertNotNull(clean)
        assertFalse(clean!!.contains("<a", ignoreCase = true))
        assertFalse(clean.contains("javascript:", ignoreCase = true))
        // Benign text outside the dropped anchor survives; the link (and its child) does not.
        assertTrue(clean.contains("click"))
        assertFalse(clean.contains("trap"))
    }

    @Test fun svgKeepsInternalUseRefsDropsExternal() {
        val internal = sanitizeSvgMarkup(
            """<svg viewBox="0 0 10 10"><defs><g id="g"><circle r="5"/></g></defs><use href="#g"/></svg>""",
        )
        assertNotNull(internal)
        assertTrue(internal!!.contains("href=\"#g\""))
        val external = sanitizeSvgMarkup(
            """<svg viewBox="0 0 10 10"><use href="https://evil.example/x.svg#g"/></svg>""",
        )
        assertNotNull(external)
        assertFalse(external!!.contains("evil.example"))
        val dataRef = sanitizeSvgMarkup(
            """<svg viewBox="0 0 10 10"><use href="data:image/svg+xml;base64,PHN2Zz48L3N2Zz4="/></svg>""",
        )
        assertNotNull(dataRef)
        assertFalse(dataRef!!.contains("data:", ignoreCase = true))
    }

    @Test fun svgDropsActiveAndEmbeddedContent() {
        val clean = sanitizeSvgMarkup(
            """<svg viewBox="0 0 10 10"><style>.a{fill:red}</style><foreignObject><div>x</div></foreignObject><image href="data:image/png;base64,xx"/><circle r="5"><animate attributeName="r" from="5" to="9"/></circle><set attributeName="x" to="1"/></svg>""",
        )
        assertNotNull(clean)
        assertFalse(clean!!.contains("<style", ignoreCase = true))
        assertFalse(clean.contains("foreignObject", ignoreCase = true))
        assertFalse(clean.contains("<image", ignoreCase = true))
        assertFalse(clean.contains("animate", ignoreCase = true))
        assertFalse(clean.contains("<set", ignoreCase = true))
        assertTrue(clean.contains("<circle"))
    }

    @Test fun svgStyleAttributeIsFilteredNotCopied() {
        val clean = sanitizeSvgMarkup(
            """<svg viewBox="0 0 10 10"><rect width="5" height="5" style="fill:red;position:absolute"/></svg>""",
        )
        assertNotNull(clean)
        assertTrue(clean!!.contains("fill:red"))
        assertFalse(clean.contains("position"))
    }

    @Test fun svgRejectsNonSvgAndUndefinedEntities() {
        assertNull(sanitizeSvgMarkup("hello"))
        assertNull(sanitizeSvgMarkup("<div>not svg</div>"))
        // Undefined entity: fail closed, never render raw.
        assertNull(sanitizeSvgMarkup("""<svg viewBox="0 0 10 10"><text>&xxe;</text></svg>"""))
    }

    @Test fun svgDoctypeIsStrippedNeverExecuted() {
        val clean = sanitizeSvgMarkup(
            """<!DOCTYPE svg PUBLIC "-//W3C//DTD SVG 1.1//EN" "http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd"><svg viewBox="0 0 10 10"><rect width="5" height="5"/></svg>""",
        )
        assertNotNull(clean)
        assertFalse(clean!!.contains("DOCTYPE"))
        assertTrue(clean.contains("<rect"))
    }

    // ---------- [10][11] assessment integrity ----------

    private fun assessmentJson(n: Int, title: String = "T"): String {
        val qs = JSONArray()
        repeat(n) { i ->
            qs.put(
                JSONObject()
                    .put("title", "Q$i")
                    .put("scenario", "Scenario $i here")
                    .put("starterTags", JSONArray()),
            )
        }
        return JSONObject().put("title", title).put("badge", "B").put("questions", qs).toString()
    }

    @Test fun assessmentRejectsShortQuestionSets() {
        withLang(false) {
            assertNull(parseAssessmentBlock("""{"title":"T"}"""))
            assertNull(parseAssessmentBlock("not json"))
            assertNull(parseAssessmentBlock(assessmentJson(3)))
            assertNull(parseAssessmentBlock(assessmentJson(4)))
            val five = parseAssessmentBlock(assessmentJson(5))
            assertNotNull(five)
            assertEquals(5, five!!.questions.size)
        }
    }

    @Test fun assessmentKeysAreQuestionScoped() {
        val rawA = assessmentJson(5, "Same Title")
        val rawB = assessmentJson(6, "Same Title")
        val keyA1 = assessmentStorageKey(rawA, "Same Title")
        val keyA2 = assessmentStorageKey(rawA, "Same Title")
        val keyB = assessmentStorageKey(rawB, "Same Title")
        assertEquals(keyA1, keyA2)
        assertTrue(keyA1.startsWith("naje_assessment_answers_"))
        assertTrue(keyB != keyA1)
    }

    // ---------- [13] clarification prose gate ----------

    @Test fun genericArabicProseIsNotClarification() {
        val prose = "إليك ملخص الدرس:\n" +
            "1. ما هي عاصمة فرنسا؟\n" +
            "- مدينة باريس الجميلة\n" +
            "- مدينة ليون القديمة\n" +
            "2. ما هو أطول نهر في العالم؟\n" +
            "- نهر النيل العظيم\n" +
            "- نهر الأمازون الكبير"
        assertFalse(proseHasBuildIntent(prose))
        assertNull(extractClarificationSpecFromText(prose).spec)
    }

    @Test fun buildIntentProseBecomesClarification() {
        val prose = "خليني أحدد لك التنفيذ المناسب:\n" +
            "1. كيف تريد أن أنفذ الوكيل؟\n" +
            "- وكيل يقرأ المستودع فقط\n" +
            "- وكيل ينفذ المهام كاملة\n" +
            "2. أين أربط خطة التنفيذ؟\n" +
            "- اربط مستودع جيت هب الحالي\n" +
            "- أنشئ مستودعا جديدا للخطة"
        assertTrue(proseHasBuildIntent(prose))
        val spec = extractClarificationSpecFromText(prose).spec
        assertNotNull(spec)
        assertEquals(2, spec!!.questions.size)
    }

    @Test fun userPromptIntentUnlocksProseFallback() {
        val prose = "1. ما هي عاصمة فرنسا؟\n" +
            "- مدينة باريس الجميلة\n" +
            "- مدينة ليون القديمة\n" +
            "2. ما هو أطول نهر في العالم؟\n" +
            "- نهر النيل العظيم\n" +
            "- نهر الأمازون الكبير"
        assertNull(extractClarificationSpecFromText(prose).spec)
        assertTrue(userShowsBuildIntent("اربط مستودع github وبعدها نفذ الخطة"))
        assertFalse(userShowsBuildIntent(null))
        assertFalse(userShowsBuildIntent("مرحبا كيف حالك"))
        assertNotNull(extractClarificationSpecFromText(prose, "اربط مستودع github وبعدها نفذ الخطة").spec)
    }

    @Test fun clarifyFenceStillParsesWithoutIntent() {
        val fenced = "```naje-clarify\n1. Choose an option?\n- First candidate option\n- Second candidate option\n```"
        assertNotNull(extractClarificationSpecFromText(fenced).spec)
    }
}
