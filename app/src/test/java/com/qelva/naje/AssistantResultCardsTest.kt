package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * D9 (Refs #85): pure result-card model/parser — every card kind, tolerant
 * shapes (aliases, nesting, missing fields), web domainOut/approval/
 * subagent shapes, and old-task safety. No network, no Compose.
 */
@RunWith(RobolectricTestRunner::class)
class AssistantResultCardsTest {

    private fun card(json: String): AssistantResultCard? =
        parseAssistantCard(JSONObject(json))

    // ── Kind normalization ───────────────────────────────────────────────

    @Test
    fun kindAliasesNormalize() {
        assertEquals(AssistantCardKind.BUILD_PROGRESS, normalizeAssistantCardKind("build_progress"))
        assertEquals(AssistantCardKind.BUILD_PROGRESS, normalizeAssistantCardKind("buildProgress"))
        assertEquals(AssistantCardKind.BUILD_PREVIEW, normalizeAssistantCardKind("build-preview"))
        assertEquals(AssistantCardKind.PUBLISH_CHOICE, normalizeAssistantCardKind("publishChoice"))
        assertEquals(AssistantCardKind.PUBLISHED_LINK, normalizeAssistantCardKind("published_link"))
        assertEquals(AssistantCardKind.DOMAIN_RECORDS, normalizeAssistantCardKind("build.domain"))
        assertEquals(AssistantCardKind.APPROVAL, normalizeAssistantCardKind("approval_request"))
        assertEquals(AssistantCardKind.BRAND_RESULT, normalizeAssistantCardKind("brand"))
        assertEquals(AssistantCardKind.MOTION_RESULT, normalizeAssistantCardKind("video"))
        assertEquals(AssistantCardKind.IMAGINE_RESULT, normalizeAssistantCardKind("imagine"))
        assertEquals(AssistantCardKind.AUDIO_RESULT, normalizeAssistantCardKind("audio"))
        assertEquals(AssistantCardKind.SUBAGENTS, normalizeAssistantCardKind("sub_agents"))
        assertNull(normalizeAssistantCardKind("naje_build")) // route card, not a result card
        assertNull(normalizeAssistantCardKind("whatever"))
        assertNull(normalizeAssistantCardKind(""))
        assertNull(normalizeAssistantCardKind(null))
    }

    // ── Build progress / preview ─────────────────────────────────────────

    @Test
    fun buildProgressPercentAndSteps() {
        val c = card(
            """{"type":"build_progress","title":"بناء الموقع","status":"running",
                "progress":0.42,
                "steps":[{"title":"التصميم","done":true},{"title":"الصفحات","done":true},
                         {"title":"النشر","status":"running"}]}""",
        )!!
        assertEquals(AssistantCardKind.BUILD_PROGRESS, c.kind)
        assertEquals(42, c.progressPercent)
        assertEquals(listOf("التصميم", "الصفحات", "النشر"), c.steps)
        assertEquals(2, c.doneSteps)
    }

    @Test
    fun buildProgressPercentFieldAndStepFallback() {
        val explicit = card("""{"kind":"build_progress","percent":130}""")!!
        assertEquals(100, explicit.progressPercent)
        val fromSteps = card(
            """{"type":"build_progress","steps":["أ","ب","ج","د"],"doneSteps":1}""",
        )!!
        assertEquals(25, fromSteps.progressPercent)
        val barePercent = card("""{"type":"build_progress","progress":75}""")!!
        assertEquals(75, barePercent.progressPercent)
    }

    @Test
    fun buildPreviewNestedPayloadAndUnsafeUrlDropped() {
        val c = card(
            """{"type":"build_preview","payload":{"title":"معاينة","url":"https://preview.example.com/x",
                "thumbnailUrl":"https://cdn.example.com/t.png","projectId":"p1"}}""",
        )!!
        assertEquals("https://preview.example.com/x", c.url)
        assertEquals("https://cdn.example.com/t.png", c.thumbnailUrl)
        assertEquals("p1", c.projectId)
        val unsafe = card("""{"type":"build_preview","title":"x","url":"javascript:alert(1)"}""")!!
        assertEquals("", unsafe.url)
    }

    // ── Publish choice / published link ──────────────────────────────────

    @Test
    fun publishChoiceDefaultsToThreeDomains() {
        val c = card("""{"type":"publish_choice","slug":"my-app","projectId":"p9"}""")!!
        assertEquals(listOf("naje.me", "qelva.site", "custom"), c.options.map { it.id })
        assertEquals("https://my-app.naje.me", c.options[0].url)
        assertEquals("https://my-app.qelva.site", c.options[1].url)
        assertEquals("", c.options[2].url)
    }

    @Test
    fun publishChoiceServerSubsetStillOffersAllThree() {
        val c = card(
            """{"type":"publish_choice","slug":"my-app","selectedDomain":"qelva.site",
                "options":[{"domain":"qelva.site","selected":true}]}""",
        )!!
        assertEquals(listOf("qelva.site", "naje.me", "custom"), c.options.map { it.id })
        assertTrue(c.options.first { it.id == "qelva.site" }.selected)
        assertFalse(c.options.first { it.id == "naje.me" }.selected)
    }

    @Test
    fun publishedLinkAlternateDomainDerived() {
        val c = card(
            """{"type":"published_link","url":"https://my-app.qelva.site/welcome"}""",
        )!!
        assertEquals("https://my-app.naje.me/welcome", c.alternateUrl)
        val fromSlug = card("""{"type":"published_link","slug":"my-app"}""")!!
        assertEquals("https://my-app.naje.me", fromSlug.url)
        assertEquals("https://my-app.qelva.site", fromSlug.alternateUrl)
        assertEquals("", alternatePublishUrl("https://example.com/x"))
        assertEquals(
            "https://a-b.qelva.site",
            alternatePublishUrl("https://a-b.naje.me"),
        )
    }

    // ── Domain records (web domainOut shape) ─────────────────────────────

    @Test
    fun domainRecordsWebShape() {
        val c = card(
            """{"object":"build.domain","domain":"app.example.com","verified":false,
                "txt_ok":true,"point_ok":false,"ssl":"waiting_for_dns",
                "records":[
                  {"type":"CNAME","name":"app.example.com","value":"my-app.qelva.site"},
                  {"type":"TXT","name":"_naje-verify.app.example.com","value":"naje-verify=abc123"}]}""",
        )!!
        assertEquals(AssistantCardKind.DOMAIN_RECORDS, c.kind)
        assertEquals("app.example.com", c.domain)
        assertEquals(false, c.verified)
        assertEquals(2, c.records.size)
        assertEquals("CNAME", c.records[0].type)
        assertEquals(false, c.records[0].ok) // from point_ok
        assertEquals(true, c.records[1].ok) // from txt_ok
        assertEquals("naje-verify=abc123", c.records[1].value)
    }

    @Test
    fun domainObjectOnTaskBecomesCard() {
        val cards = parseAssistantCards(
            JSONObject(
                """{"id":"t1","goal":"اربط نطاقي","status":"completed",
                    "domain":{"domain":"app.example.com","verified":true,
                      "records":[{"type":"CNAME","name":"app.example.com","value":"my-app.qelva.site"}]}}""",
            ),
        )
        assertEquals(1, cards.size)
        assertEquals(AssistantCardKind.DOMAIN_RECORDS, cards[0].kind)
        assertEquals(true, cards[0].verified)
    }

    // ── Approval (ApprovalPublicView shape) ──────────────────────────────

    @Test
    fun approvalCardActionableOnlyWhenPending() {
        val pending = card(
            """{"type":"approval","id":"ap1","summary":"إرسال بريد للعميل",
                "status":"pending","cost":{"points":12.5}}""",
        )!!
        assertEquals("ap1", pending.approvalId)
        assertEquals("إرسال بريد للعميل", pending.title)
        assertEquals(12.5, pending.costPoints!!, 0.001)
        assertTrue(pending.approvalActionable)

        val approved = card(
            """{"type":"approval","id":"ap1","summary":"x","status":"approved"}""",
        )!!
        assertFalse(approved.approvalActionable)

        val unknown = card(
            """{"type":"approval","id":"ap1","summary":"x","status":"executing"}""",
        )!!
        assertFalse(unknown.approvalActionable) // fail closed
    }

    @Test
    fun approvalObjectOnTaskBecomesCard() {
        val cards = parseAssistantCards(
            JSONObject(
                """{"id":"t1","status":"running",
                    "approval":{"id":"ap7","summary":"نشر منشور","status":"pending"}}""",
            ),
        )
        assertEquals(1, cards.size)
        assertEquals(AssistantCardKind.APPROVAL, cards[0].kind)
        assertEquals("ap7", cards[0].approvalId)
    }

    // ── Studio media results ─────────────────────────────────────────────

    @Test
    fun mediaResultCards() {
        val brand = card(
            """{"type":"brand_result","title":"هوية المقهى","url":"https://cdn.example.com/kit.zip",
                "thumbnailUrl":"https://cdn.example.com/logo.png"}""",
        )!!
        assertEquals(AssistantCardKind.BRAND_RESULT, brand.kind)
        assertEquals("https://cdn.example.com/logo.png", brand.thumbnailUrl)

        val motion = card(
            """{"kind":"motion","videoUrl":"https://cdn.example.com/v.mp4","poster":"https://cdn.example.com/p.jpg"}""",
        )!!
        assertEquals(AssistantCardKind.MOTION_RESULT, motion.kind)
        assertEquals("https://cdn.example.com/v.mp4", motion.url)
        assertEquals("https://cdn.example.com/p.jpg", motion.thumbnailUrl)

        val imagine = card("""{"type":"imagine_result","imageUrl":"https://cdn.example.com/i.png"}""")!!
        assertEquals(AssistantCardKind.IMAGINE_RESULT, imagine.kind)

        val audio = card("""{"type":"audio_result","audioUrl":"https://cdn.example.com/a.mp3"}""")!!
        assertEquals(AssistantCardKind.AUDIO_RESULT, audio.kind)
        assertEquals("https://cdn.example.com/a.mp3", audio.url)
    }

    @Test
    fun studioLinksBecomeCardsButPlainLinksDoNot() {
        val cards = parseAssistantCards(
            JSONObject(
                """{"id":"t1","status":"completed","links":[
                    {"url":"https://cdn.example.com/v.mp4","kind":"video","title":"إعلان"},
                    {"url":"https://cdn.example.com/i.png","kind":"image","title":"صورة"},
                    {"url":"https://cdn.example.com/a.mp3","kind":"audio","title":"صوت"},
                    {"url":"https://example.com/doc.pdf","kind":"file","title":"ملف"}]}""",
            ),
        )
        assertEquals(1, cards.size)
        assertEquals(AssistantCardKind.MOTION_RESULT, cards[0].kind)
        assertEquals("إعلان", cards[0].title)
    }

    // ── Sub-agents pill ──────────────────────────────────────────────────

    @Test
    fun subagentsWebWorkerShape() {
        val c = card(
            """{"type":"subagents","workers":[
                {"taskId":"w1","kind":"research","titleAr":"بحث السوق","status":"running",
                 "progress":40,"statusLineAr":"عم يقرأ المصادر…","cancellable":true},
                {"taskId":"w2","kind":"build","titleAr":"بناء الصفحة","status":"queued",
                 "cancellable":true},
                {"taskId":"w3","kind":"studio","titleAr":"تصميم الشعار","status":"succeeded",
                 "cancellable":false}]}""",
        )!!
        assertEquals(3, c.workerCount)
        assertEquals(2, c.runningCount)
        assertTrue(c.workers[0].canCancel)
        assertEquals(40, c.workers[0].progressPercent)
        assertFalse(c.workers[2].canCancel)
        assertFalse(c.workers[2].isRunning)
    }

    @Test
    fun subagentsCountsOnlyAndTaskArray() {
        val counts = card("""{"type":"subagents_status","runningWorkers":2,"totalWorkers":3}""")!!
        assertEquals(2, counts.runningCount)
        assertEquals(3, counts.workerCount)
        assertTrue(counts.workers.isEmpty())

        val fromTask = parseAssistantCards(
            JSONObject(
                """{"id":"t1","status":"running","subagents":[
                    {"taskId":"w1","titleAr":"بحث","status":"running","cancellable":true}]}""",
            ),
        )
        assertEquals(1, fromTask.size)
        assertEquals(AssistantCardKind.SUBAGENTS, fromTask[0].kind)
        assertEquals(1, fromTask[0].runningCount)
    }

    // ── Task/message collection, tolerance, old tasks ────────────────────

    @Test
    fun oldTaskHasNoCardsAndStillParses() {
        val task = JSONObject(
            """{"id":"t1","goal":"رتّب ملفاتي","status":"completed",
                "steps":[{"action":"read_file","intent":"اقرأ","ok":true}],
                "links":[{"url":"https://example.com/a.png","kind":"image","title":""}],
                "note":"خلصت"}""",
        )
        assertTrue(parseAssistantCards(task).isEmpty())
        val parsed = task.toBotTask()
        assertEquals("t1", parsed.id)
        assertTrue(parsed.cards.isEmpty())
        assertEquals(1, parsed.links.size)
    }

    @Test
    fun cardsArrayPartsAndStepCardsCollectedAndDeduped() {
        val cards = parseAssistantCards(
            JSONObject(
                """{"id":"t1","status":"running",
                    "cards":[{"type":"build_progress","id":"c1","progressPercent":10}],
                    "parts":[{"type":"text","text":"مرحبا"},
                             {"type":"card","card":{"type":"build_progress","id":"c1","progressPercent":10}}],
                    "steps":[{"action":"build","intent":"ابنِ",
                              "card":{"type":"build_preview","url":"https://preview.example.com"}}]}""",
            ),
        )
        assertEquals(2, cards.size)
        assertEquals(AssistantCardKind.BUILD_PROGRESS, cards[0].kind)
        assertEquals(AssistantCardKind.BUILD_PREVIEW, cards[1].kind)
    }

    @Test
    fun unknownAndEmptyCardsDropped() {
        assertNull(card("""{"type":"mystery_card","title":"؟"}"""))
        assertNull(card("""{"type":"build_preview"}""")) // nothing renderable
        assertNull(card("""{"type":"domain_records"}"""))
        assertNull(card("""{"type":"subagents","workers":[]}"""))
        assertNull(card("""{}"""))
        val cards = parseAssistantCards(
            JSONObject("""{"cards":[{"type":"mystery"},{"type":"approval","summary":"موافقة؟"}]}"""),
        )
        assertEquals(1, cards.size)
        assertEquals(AssistantCardKind.APPROVAL, cards[0].kind)
    }

    @Test
    fun botTaskCarriesParsedCards() {
        val task = JSONObject(
            """{"id":"t2","goal":"انشر موقعي","status":"completed",
                "cards":[{"type":"published_link","url":"https://my-app.naje.me"}]}""",
        ).toBotTask()
        assertEquals(1, task.cards.size)
        assertEquals("https://my-app.qelva.site", task.cards[0].alternateUrl)
    }
}
