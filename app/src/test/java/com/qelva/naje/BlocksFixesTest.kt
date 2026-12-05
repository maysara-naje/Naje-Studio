package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Regression tests for the android-Blocks-1-161 review findings (all in Blocks.kt). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlocksFixesTest {

    @Before
    fun setUp() {
        Lang.en = true
        StageRuntime.send = null
        StageRuntime.attach = null
        StageRuntime.toast = null
    }

    // [1] strict fence JSON: full object only, no surrounding-text swallowing.

    @Test
    fun parseLooseJson_acceptsCompleteObject() {
        val j = parseLooseJson("{\"title\": \"hi\", \"n\": 3}")
        assertNotNull(j)
        assertEquals("hi", j!!.optString("title"))
    }

    @Test
    fun parseLooseJson_acceptsPrettyPrintedObject() {
        val j = parseLooseJson("{\n  \"a\": 1\n}\n")
        assertNotNull(j)
        assertEquals(1, j!!.optInt("a"))
    }

    @Test
    fun parseLooseJson_toleratesTrailingComma() {
        val j = parseLooseJson("{\"a\": 1,}")
        assertNotNull(j)
        assertEquals(1, j!!.optInt("a"))
    }

    @Test
    fun parseLooseJson_rejectsProseAroundJson() {
        assertNull(parseLooseJson("here is the card {\"a\": 1} hope you like it"))
    }

    @Test
    fun parseLooseJson_rejectsTrailingText() {
        assertNull(parseLooseJson("{\"a\": 1} trailing explanation"))
    }

    @Test
    fun parseLooseJson_rejectsBracesThatAreNotJson() {
        assertNull(parseLooseJson("use {x} as a placeholder in code"))
    }

    @Test
    fun parseLooseJson_rejectsPartialStreamingBody() {
        assertNull(parseLooseJson("{\"title\": \"half"))
        assertNull(parseLooseJson(""))
    }

    // [4] safeReplyPhoto: tight scheme/authority checks.

    @Test
    fun safeReplyPhoto_allowsFirstPartyAndPublicHttps() {
        assertTrue(safeReplyPhoto("/api/media/abc/photo.jpg"))
        assertTrue(safeReplyPhoto("https://images.example.com/pic.jpg"))
        assertTrue(safeReplyPhoto("https://example.com:443/pic.jpg"))
    }

    @Test
    fun safeReplyPhoto_rejectsNonHttps() {
        assertFalse(safeReplyPhoto("http://example.com/pic.jpg"))
        assertFalse(safeReplyPhoto("javascript:alert(1)"))
        assertFalse(safeReplyPhoto("data:text/html,<img src=x>"))
        assertFalse(safeReplyPhoto(null))
        assertFalse(safeReplyPhoto("  "))
    }

    @Test
    fun safeReplyPhoto_rejectsPrivateNames() {
        assertFalse(safeReplyPhoto("https://localhost/pic.jpg"))
        assertFalse(safeReplyPhoto("https://127.0.0.1/pic.jpg"))
        assertFalse(safeReplyPhoto("https://10.0.0.5/pic.jpg"))
        assertFalse(safeReplyPhoto("https://192.168.1.1/pic.jpg"))
        assertFalse(safeReplyPhoto("https://169.254.169.254/latest"))
        assertFalse(safeReplyPhoto("https://printer.local/pic.jpg"))
    }

    @Test
    fun safeReplyPhoto_rejectsIpLiteralsUserInfoAndOddPorts() {
        assertFalse(safeReplyPhoto("https://93.184.216.34/pic.jpg"))
        assertFalse(safeReplyPhoto("https://[::1]/pic.jpg"))
        assertFalse(safeReplyPhoto("https://user:pass@example.com/pic.jpg"))
        assertFalse(safeReplyPhoto("https://example.com:8443/pic.jpg"))
    }

    @Test
    fun isIpLiteralHost_detectsLiteralsOnly() {
        assertTrue(isIpLiteralHost("93.184.216.34"))
        assertTrue(isIpLiteralHost("::1"))
        assertTrue(isIpLiteralHost("2001:db8::1"))
        assertFalse(isIpLiteralHost("example.com"))
        assertFalse(isIpLiteralHost("fcm.example.com"))
        assertFalse(isIpLiteralHost(""))
    }

    // [5] visual query privacy: redaction + sensitive auto-photo gate.

    @Test
    fun sanitizeVisualQuery_stripsPiiAndCapsLength() {
        assertEquals("call me at", sanitizeVisualQuery("call me at john@example.com"))
        assertEquals("tour athens", sanitizeVisualQuery("tour athens +1-555-123-4567"))
        val long = sanitizeVisualQuery("x".repeat(200))
        assertNotNull(long)
        assertTrue(long!!.length <= MAX_VISUAL_QUERY_LEN)
        assertNull(sanitizeVisualQuery("john@example.com"))
        assertNull(sanitizeVisualQuery(null))
        assertNull(sanitizeVisualQuery(" "))
    }

    @Test
    fun isSensitiveVisualTitle_flagsHealthContent() {
        assertTrue(isSensitiveVisualTitle("تشخيص مرض السكري لدى أمي"))
        assertTrue(isSensitiveVisualTitle("patient treatment plan"))
        assertFalse(isSensitiveVisualTitle("شاطئ جميل في اليونان"))
        assertFalse(isSensitiveVisualTitle("a calm mountain lake at dawn"))
    }

    @Test
    fun decideItemVisualMode_autoPhotoOnlyForGenericTitles() {
        val generic = decideItemVisualMode(title = "شاطئ جميل في اليونان", domain = "travel_geo")
        assertEquals("photo", generic.mode)
        assertNotNull(generic.query)

        val health = decideItemVisualMode(title = "تشخيص مرض السكري لدى أمي", domain = "biology_med")
        assertEquals("icon", health.mode)
        assertNull(health.query)
    }

    @Test
    fun decideItemVisualMode_explicitFigureStillHonoredButRedacted() {
        val explicit = decideItemVisualMode(
            title = "anything",
            domain = "biology_med",
            explicitFig = "report chart john@example.com",
        )
        assertEquals("photo", explicit.mode)
        assertFalse(explicit.query!!.contains("@"))
    }

    // [6]/[8]/[10] stage network policy + renderer backoff.

    @Test
    fun isStageSubresourceAllowed_blocksUntrustedHttps() {
        assertTrue(isStageSubresourceAllowed("data", null, emptySet()))
        assertTrue(isStageSubresourceAllowed("blob", null, emptySet()))
        assertTrue(isStageSubresourceAllowed("about", null, emptySet()))
        assertTrue(isStageSubresourceAllowed("https", "stage.invalid", emptySet()))
        assertTrue(isStageSubresourceAllowed("https", "user-images.example.com", setOf("user-images.example.com")))
        assertFalse(isStageSubresourceAllowed("https", "tracker.example", setOf("user-images.example.com")))
        assertFalse(isStageSubresourceAllowed("https", "tracker.example", emptySet()))
        assertFalse(isStageSubresourceAllowed("http", "user-images.example.com", setOf("user-images.example.com")))
        assertFalse(isStageSubresourceAllowed(null, null, emptySet()))
    }

    @Test
    fun stageAttachmentHosts_collectsHttpsHostsOnly() {
        val atts = listOf(
            JSONObject().put("dataUrl", "https://user-images.example.com/a.jpg"),
            JSONObject().put("url", "https://cdn.example.org/b.png"),
            JSONObject().put("src", "https://static.example.net/c.png"),
            JSONObject().put("dataUrl", "data:image/png;base64,AAA"),
            JSONObject().put("dataUrl", "http://insecure.example.com/d.jpg"),
        )
        assertEquals(
            setOf("user-images.example.com", "cdn.example.org", "static.example.net"),
            stageAttachmentHosts(atts),
        )
    }

    @Test
    fun stageRenderBackoff_growsLinearly() {
        assertEquals(1000L, stageRenderBackoffMs(1))
        assertEquals(2000L, stageRenderBackoffMs(2))
        assertEquals(1000L, stageRenderBackoffMs(0))
        assertEquals(MAX_STAGE_RENDER_RETRIES, 2)
    }

    // [7] page() path: sanitizer + CSP wired into the generated host page.

    @Test
    fun buildStageHostPage_embedsSanitizerAndCsp() {
        val html = buildStageHostPage(
            raw = "<html><body>hi</body></html>",
            host = JSONObject().put("najeHost", 1),
            docJs = "window.NajeStageDoc={stageDocument:function(){return '<p>x</p>'}};",
            threeJs = null,
        )
        assertTrue(html.contains("stageDocument"))
        assertTrue(html.contains(STAGE_DOC_SANITIZER_JS))
        assertTrue(html.contains("Content-Security-Policy"))
        assertTrue(html.contains("document.write(d)"))
        // The sanitizer covers all four required vectors.
        assertTrue(STAGE_DOC_SANITIZER_JS.contains("src"))
        assertTrue(STAGE_DOC_SANITIZER_JS.contains("iframe"))
        assertTrue(STAGE_DOC_SANITIZER_JS.contains("on\\w+"))
        assertTrue(STAGE_DOC_SANITIZER_JS.contains("javascript"))
    }

    @Test
    fun stageHtml_stripsExternalVectorsAndInjectsCsp() {
        val raw = "<html><head></head><body>" +
            "<script src=\"https://evil.example/x.js\"></script>" +
            "<iframe src=\"https://evil.example/\"></iframe>" +
            "<img src=\"x\" onload=\"steal()\">" +
            "<a href=\"javascript:steal()\">x</a>" +
            "<p>keep me</p></body></html>"
        val out = stageHtml(raw)
        assertNotNull(out)
        assertFalse(out!!.contains("evil.example"))
        assertFalse(out.contains("<iframe"))
        assertFalse(out.contains("onload"))
        assertFalse(out.contains("javascript:"))
        assertTrue(out.contains("keep me"))
        assertTrue(out.contains("Content-Security-Policy"))
    }

    @Test
    fun stageHtml_rejectsStreamingOrOversize() {
        assertNull(stageHtml("<html><body>half"))
        assertNull(stageHtml("x".repeat(160_001) + "</html>"))
    }

    // [9] bridge action classification + rate limiting.

    @Test
    fun classifyStageAction_sendNeedsConfirm() {
        val dec = classifyStageAction(JSONObject().put("action", "send").put("text", " hello "), "s1")
        assertTrue(dec is StageActionDecision.Sensitive)
        assertEquals("send", (dec as StageActionDecision.Sensitive).action)
        assertEquals("hello", dec.text)
    }

    @Test
    fun classifyStageAction_ignoresEmptyAndUnknown() {
        assertTrue(classifyStageAction(JSONObject().put("action", "send").put("text", "  "), "s1") is StageActionDecision.Ignore)
        assertTrue(classifyStageAction(JSONObject().put("action", "bogus"), "s1") is StageActionDecision.Ignore)
        assertTrue(classifyStageAction(JSONObject().put("action", "save").put("key", "k"), "") is StageActionDecision.Ignore)
    }

    @Test
    fun classifyStageAction_rejectsOversizePayloads() {
        val big = "A".repeat(MAX_STAGE_DATA_LEN + 1)
        assertTrue(classifyStageAction(JSONObject().put("action", "attach").put("data", big), "s1") is StageActionDecision.Reject)
        assertTrue(classifyStageAction(JSONObject().put("action", "download").put("data", big), "s1") is StageActionDecision.Reject)
    }

    @Test
    fun classifyStageAction_sanitizesFilenames() {
        val dec = classifyStageAction(
            JSONObject().put("action", "download").put("data", "hi").put("filename", "../../etc/passwd"),
            "s1",
        ) as StageActionDecision.Sensitive
        assertFalse(dec.filename.contains("/"))
    }

    @Test
    fun classifyStageAction_immediateActionsStayImmediate() {
        assertTrue(classifyStageAction(JSONObject().put("action", "toast").put("text", "hi"), "s1") is StageActionDecision.Toast)
        assertTrue(
            classifyStageAction(JSONObject().put("action", "preview").put("data", "https://x.example/i.png"), "s1")
                is StageActionDecision.Preview,
        )
        assertTrue(
            classifyStageAction(JSONObject().put("action", "save").put("key", "k").put("value", 1), "s1")
                is StageActionDecision.Save,
        )
    }

    @Test
    fun rateLimiter_blocksBurstThenRecovers() {
        var now = 0L
        val limiter = StageActionRateLimiter(nowMs = { now })
        repeat(MAX_STAGE_SENSITIVE_ACTIONS) { assertTrue(limiter.tryAcquire()) }
        assertFalse(limiter.tryAcquire())
        now += STAGE_SENSITIVE_WINDOW_MS + 1
        assertTrue(limiter.tryAcquire())
    }

    @Test
    fun sanitizeStageFileName_stripsSeparators() {
        // Dots are kept (same convention as artifact names); what matters is that no
        // path separator survives, so File(cacheDir, name) cannot escape the directory.
        val clean = sanitizeStageFileName("../../etc/passwd", "fallback")
        assertFalse(clean.contains("/"))
        assertFalse(clean.contains("\\"))
        assertEquals("fallback", sanitizeStageFileName("", "fallback"))
    }

    // [11]/[12]/[13] artifact download plumbing.

    @Test
    fun readCappedBytes_enforcesCap() {
        assertEquals("hello", String(readCappedBytes(ByteArrayInputStream("hello".toByteArray()), 100)!!))
        assertNull(readCappedBytes(ByteArrayInputStream("hello world".toByteArray()), 5))
        val exact = readCappedBytes(ByteArrayInputStream(ByteArray(10) { 1 }), 10)
        assertNotNull(exact)
        assertEquals(10, exact!!.size)
    }

    @Test
    fun mapArtifactHttpResult_splitsAuthFromNetwork() {
        assertTrue(mapArtifactHttpResult(401) is ArtifactFetchResult.Auth)
        assertTrue(mapArtifactHttpResult(403) is ArtifactFetchResult.Auth)
        assertTrue(mapArtifactHttpResult(500) is ArtifactFetchResult.Network)
        assertTrue(mapArtifactHttpResult(404) is ArtifactFetchResult.Network)
    }

    @Test
    fun checkArtifactSize_flagsOversize() {
        assertTrue(checkArtifactSize(MAX_WORK_ARTIFACT_BYTES + 1, -1L) is ArtifactFetchResult.TooLarge)
        assertTrue(checkArtifactSize(-1L, MAX_WORK_ARTIFACT_BYTES + 1) is ArtifactFetchResult.TooLarge)
        assertNull(checkArtifactSize(-1L, 10L))
        assertNull(checkArtifactSize(100L, 100L))
    }

    @Test
    fun writeBytesToStream_handlesNullAndThrowingStreams() {
        val ok = ByteArrayOutputStream()
        assertTrue(writeBytesToStream({ ok }, "abc".toByteArray()))
        assertEquals("abc", ok.toString(Charsets.UTF_8.name()))
        assertFalse(writeBytesToStream({ null }, "abc".toByteArray()))
        assertFalse(writeBytesToStream({ throw SecurityException("denied") }, "abc".toByteArray()))
    }

    // [14]/[15] polling helpers.

    @Test
    fun pollDelayForAttempt_backsOffToCap() {
        assertEquals(2_500L, pollDelayForAttempt(0))
        assertEquals(5_000L, pollDelayForAttempt(1))
        assertEquals(10_000L, pollDelayForAttempt(2))
        assertEquals(20_000L, pollDelayForAttempt(3))
        assertEquals(30_000L, pollDelayForAttempt(4))
        assertEquals(30_000L, pollDelayForAttempt(10))
    }

    @Test
    fun isWorkJobIdValid_acceptsKnownShapesRejectsTraversal() {
        assertTrue(isWorkJobIdValid("abcdef0123456789abcdef0123456789"))
        assertTrue(isWorkJobIdValid("ABCDEF0123456789ABCDEF0123456789"))
        assertTrue(isWorkJobIdValid("123e4567-e89b-12d3-a456-426614174000"))
        assertTrue(isWorkJobIdValid("job_42"))
        assertFalse(isWorkJobIdValid(""))
        assertFalse(isWorkJobIdValid("ab"))
        assertFalse(isWorkJobIdValid("../../etc/passwd"))
        assertFalse(isWorkJobIdValid("job id"))
        assertFalse(isWorkJobIdValid("a".repeat(65)))
    }
}
package com.qelva.naje

import org.json.JSONArray

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlocksFixesTest {
    private fun form(vararg fields: JSONObject) = JSONArray(fields.toList())

    private fun field(id: String?, label: String, required: Boolean) =
        JSONObject().put("label", label).put("required", required)
            .also { if (id != null) it.put("id", id) }

    @Test fun askFieldIdUsesExplicitIdOrPositionalFallback() {
        assertEquals("name", askFieldId(JSONObject().put("id", "name"), 0))
        assertEquals("f0", askFieldId(JSONObject().put("label", "x"), 0))
        assertEquals("f2", askFieldId(JSONObject().put("label", "x"), 2))
        assertEquals("f0", askFieldId(null, 0))
    }

    @Test fun askFormMissingRequiredIdLessFieldIsAnswerable() {
        val fields = form(field(null, "العمر", true))
        assertTrue(askFormMissing(fields, emptyMap()))
        assertFalse(askFormMissing(fields, mapOf("f0" to "٢٠")))
    }

    @Test fun askFormMissingMixedFields() {
        val fields = form(
            field("name", "الاسم", true),
            field(null, "ملاحظة", false),
        )
        assertTrue(askFormMissing(fields, emptyMap()))
        assertTrue(askFormMissing(fields, mapOf("f1" to "x")))
        assertFalse(askFormMissing(fields, mapOf("name" to "ناجي")))
        assertFalse(askFormMissing(fields, mapOf("name" to "ناجي", "f1" to "hi")))
    }

    private fun quiz(vararg qs: JSONObject) = JSONArray(qs.toList())

    private fun q(text: String, vararg options: String, answer: Int) =
        JSONObject().put("q", text)
            .put("options", JSONArray(options.toList()))
            .put("answer", answer)

    @Test fun quizAnswerIndexPrefersAnswerThenIndexThenZero() {
        assertEquals(2, quizAnswerIndex(JSONObject().put("answer", 2).put("answer_index", 0)))
        assertEquals(1, quizAnswerIndex(JSONObject().put("answer_index", 1)))
        assertEquals(0, quizAnswerIndex(JSONObject()))
        assertEquals(0, quizAnswerIndex(null))
    }

    @Test fun quizMistakesListsOnlyWrongWithResolvedText() {
        val qs = quiz(
            q("عاصمة الأردن؟", "عمّان", "إربد", "العقبة", answer = 0),
            q("2+2؟", "3", "4", "5", answer = 1),
        )
        val mistakes = quizMistakes(qs, mapOf(0 to 2, 1 to 1))
        assertEquals(1, mistakes.size)
        assertEquals(1, mistakes[0].number)
        assertEquals("عاصمة الأردن؟", mistakes[0].question)
        assertEquals("العقبة", mistakes[0].yours)
        assertEquals("عمّان", mistakes[0].correct)
    }

    @Test fun quizMistakesEmptyWhenAllCorrect() {
        val qs = quiz(q("2+2؟", "3", "4", answer = 1))
        assertTrue(quizMistakes(qs, mapOf(0 to 1)).isEmpty())
    }

    @Test fun quizMistakesCapsEntries() {
        val qs = quiz(*(0 until 12).map { q("س$it", "أ", "ب", answer = 0) }.toTypedArray())
        val answers = (0 until 12).associateWith { 1 }
        assertEquals(10, quizMistakes(qs, answers).size)
        assertEquals(2, quizMistakes(qs, answers, max = 2).size)
    }

    @Test fun quizReviewMessageHasScoreAndMistakeDetails() {
        val qs = quiz(
            q("عاصمة الأردن؟", "عمّان", "إربد", answer = 0),
            q("2+2؟", "3", "4", answer = 1),
        )
        val ar = quizReviewMessage(qs, mapOf(0 to 1, 1 to 1), score = 1, en = false)
        assertTrue(ar.contains("(1/2)"))
        assertTrue(ar.contains("عاصمة الأردن؟"))
        assertTrue(ar.contains("إجابتي: إربد"))
        assertTrue(ar.contains("الصحيحة: عمّان"))
        assertFalse(ar.contains("2+2؟"))
        val en = quizReviewMessage(qs, mapOf(0 to 1, 1 to 1), score = 1, en = true)
        assertTrue(en.contains("(1/2)"))
        assertTrue(en.contains("my answer:"))
        assertTrue(en.contains("correct:"))
    }

    @Test fun quizReviewMessageAllCorrectMentionsNoMistakes() {
        val qs = quiz(q("2+2؟", "3", "4", answer = 1))
        assertTrue(quizReviewMessage(qs, mapOf(0 to 1), score = 1, en = false).contains("صحيحة"))
        assertTrue(quizReviewMessage(qs, mapOf(0 to 1), score = 1, en = true).contains("everything right"))
    }

    @Test fun stageInlineFreshOnlyAfterResetSinceLastClose() {
        assertFalse(stageInlineFresh(reset = 0, syncAtReset = 0, closeSync = 0))
        assertTrue(stageInlineFresh(reset = 1, syncAtReset = 0, closeSync = 0))
        assertFalse(stageInlineFresh(reset = 1, syncAtReset = 0, closeSync = 1))
        assertTrue(stageInlineFresh(reset = 2, syncAtReset = 1, closeSync = 1))
    }

    @Test fun stageFullFreshOnlyWhenResetAfterDialogOpened() {
        assertFalse(stageFullFresh(reset = 1, resetAtOpen = 1))
        assertTrue(stageFullFresh(reset = 2, resetAtOpen = 1))
        assertFalse(stageFullFresh(reset = 0, resetAtOpen = 0))
    }
}
