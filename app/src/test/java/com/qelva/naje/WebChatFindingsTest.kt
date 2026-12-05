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

/** dec3 WebChat-1-139: unit coverage for the finding fixes in WebChat.kt / AgentToolUi.kt. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WebChatFindingsTest {

    // [2] Stage bridge guard: rate limit, length cap, size cap.
    @Test fun stageSendGuardRejectsEmptyAndBursts() {
        assertNull(StageBridgeGuard.checkSend("   ", 10_000L, 0L))
        assertEquals("hi", StageBridgeGuard.checkSend("  hi  ", 10_000L, 0L))
        assertNull(StageBridgeGuard.checkSend("hi", 1_000L, 500L))
        assertEquals("hi", StageBridgeGuard.checkSend("hi", 2_000L, 500L))
        val long = "x".repeat(5_000)
        assertEquals(4_000, StageBridgeGuard.checkSend(long, 10_000L, 0L)!!.length)
    }

    @Test fun stageDataUrlDecodesSmallAndRejectsHuge() {
        val small = "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(ByteArray(16) { it.toByte() })
        assertEquals(16, StageBridgeGuard.decodeStageDataUrl(small)!!.size)
        val huge = "data:image/png;base64," + "A".repeat(StageBridgeGuard.MAX_DATA_URL_CHARS + 1)
        assertNull(StageBridgeGuard.decodeStageDataUrl(huge))
    }

    // [9] Error/note messages stay out of model history and out of Firestore.
    @Test fun errorAndNoteMessagesExcludedFromHistoryAndPersist() {
        assertTrue(shouldIncludeInModelHistory(Msg("user", "hello")))
        assertTrue(shouldIncludeInModelHistory(Msg("assistant", "hi")))
        assertFalse(shouldIncludeInModelHistory(Msg("assistant", "boom", "error")))
        assertFalse(shouldIncludeInModelHistory(Msg("assistant", "meta", "note")))
        assertFalse(shouldIncludeInModelHistory(Msg("assistant", "wait", "progress")))
        assertFalse(shouldIncludeInModelHistory(Msg("assistant", "stuck", "insufficient")))
        assertFalse(shouldIncludeInModelHistory(Msg("assistant", "__NAJE_ERROR_JSON__:{\"code\":500}")))
        assertFalse(shouldPersistAssistantMessage(Msg("assistant", "boom", "error"), false))
        assertTrue(shouldPersistAssistantMessage(Msg("assistant", "hi"), false))
        assertFalse(shouldPersistAssistantMessage(Msg("assistant", "", "reply"), false))
    }

    // [11] Sub-call billing: strip idempotency ids and accumulate cost/tokens.
    @Test fun subRequestBodyStripsIdsAndFiles() {
        val base = JSONObject().put("prompt", "hi").put("clientMessageId", "m1")
            .put("clientAssistantMsgId", "a1").put("files", JSONArray().put(JSONObject().put("data", "x")))
        val sub = cloneSubRequestBody(base)
        assertEquals("hi", sub.optString("prompt"))
        assertFalse(sub.has("clientMessageId"))
        assertFalse(sub.has("clientAssistantMsgId"))
        assertEquals(0, sub.optJSONArray("files")?.length())
        assertEquals("m1", base.optString("clientMessageId"))
    }

    @Test fun turnUsageAccumulatesAcrossSubCalls() {
        val acc = TurnUsageAccumulator()
        acc.record(1.5, 10, 20)
        acc.beginSubCall()
        acc.record(0.5, 5, 5)
        assertEquals(2.0, acc.totalCost!!, 1e-9)
        assertEquals(15, acc.totalTokIn)
        assertEquals(25, acc.totalTokOut)
    }

    @Test fun intentionalInvalidJsonPromptSkipsRepair() {
        assertTrue(isIntentionalInvalidJsonPrompt("give me an example of broken JSON"))
        assertTrue(isIntentionalInvalidJsonPrompt("مثال على JSON غلط"))
        assertFalse(isIntentionalInvalidJsonPrompt("اكتب لي دالة ترجع JSON"))
    }

    @Test fun jsonRepairReplacesOnlyTheMatchedBlock() {
        val full = "ok ```json\n{\"a\": 1,}\n``` tail {\"a\": 1,} tail"
        val match = Regex("```json\\s*([\\s\\S]*?)```").find(full)!!
        val out = replaceJsonCodeBlock(full, match, "{\"a\": 1}")
        assertTrue(out.contains("```json\n{\"a\": 1}\n```"))
        assertTrue(out.endsWith("tail {\"a\": 1,} tail"))
    }

    // [12] Server balance wins over the manual fallback; every envelope is read.
    @Test fun serverBalanceExtractedFromEveryEnvelope() {
        assertEquals(9.0, extractServerBalance(JSONObject().put("newBalance", 9.0))!!, 1e-9)
        assertEquals(8.0, extractServerBalance(JSONObject().put("balance", 8.0))!!, 1e-9)
        assertEquals(
            7.0,
            extractServerBalance(JSONObject().put("usage", JSONObject().put("cost", JSONObject().put("balance", 7.0))))!!,
            1e-9,
        )
        assertEquals(6.0, extractServerBalance(JSONObject().put("mediaAccess", JSONObject().put("balanceAfter", 6.0)))!!, 1e-9)
        assertEquals(
            5.0,
            extractServerBalance(JSONObject().put("uiBillingReceipt", JSONObject().put("newBalance", 5.0)))!!,
            1e-9,
        )
        assertNull(extractServerBalance(JSONObject().put("consumedBalance", 2.0)))
    }

    // [15] No more first{} crashes on unexpected chat types; counts never throw.
    @Test fun chatTypeLabelNeverThrows() {
        val general = chatTypeLabel("general")
        assertTrue(general.isNotBlank())
        assertEquals(chatTypeLabel("text"), chatTypeLabel(""))
        assertEquals(chatTypeLabel("text"), chatTypeLabel("nope"))
    }

    @Test fun slideAndPageCountsAreSafe() {
        assertEquals(8, safeSlidesCount("abc"))
        assertEquals(8, safeSlidesCount(""))
        assertEquals(5, safePagesCount("xyz"))
        assertEquals(1, safeSlidesCount("0"))
        assertEquals(40, safeSlidesCount("1000"))
        assertEquals(25, safePagesCount("1000"))
        assertEquals(12, safeSlidesCount("12"))
    }

    // [1] Grounding flag actually reaches the request body.
    @Test fun bodyCarriesGroundingAndAutoSearch() {
        val st = GenSettings()
        val on = st.body("text", "hi", null, JSONArray(), JSONArray(), enableGrounding = true)
        assertTrue(on.optBoolean("enableSearchGrounding"))
        assertFalse(on.optBoolean("autoSearch"))
        val off = st.body("text", "hi", null, JSONArray(), JSONArray(), enableGrounding = false)
        assertFalse(off.optBoolean("enableSearchGrounding"))
        assertTrue(off.optBoolean("autoSearch"))
        val img = st.body("image", "hi", null, JSONArray(), JSONArray(), enableGrounding = false)
        assertFalse(img.optBoolean("autoSearch"))
        val def = st.body("text", "hi", null, JSONArray(), JSONArray())
        assertFalse(def.optBoolean("enableSearchGrounding"))
        st.grounding = true
        assertTrue(st.body("text", "hi", null, JSONArray(), JSONArray()).optBoolean("enableSearchGrounding"))
    }

    // [6] Optimistic approval/plan edits roll back when the server call fails.
    @Test fun approvalAndPlanSnapshotsRestore() {
        val feed = AgentActivityFeed()
        feed.ingest(JSONObject("""{"type":"approval.needed","approval":{"id":"a1","kind":"exec","summary":"run","command":"ls"}}"""))
        val snap = feed.decideApprovalWithSnapshot("a1", AgentApprovalChoice.DENY)
        assertEquals(AgentApprovalChoice.DENY, feed.approvals.first { it.id == "a1" }.decided)
        feed.restoreApproval(snap)
        assertNull(feed.approvals.first { it.id == "a1" }.decided)

        feed.ingest(JSONObject("""{"type":"plan.ready","plan":{"title":"t","planText":"v1","state":"proposed"}}"""))
        val prev = feed.plan
        feed.decidePlan("approved")
        assertEquals("approved", feed.plan?.state)
        feed.restorePlan(prev)
        assertEquals("proposed", feed.plan?.state)
    }

    @Test fun approvalRoutesPreferLiveBotEndpoint() {
        val paths = AgentToolApi.approvalPaths("a 1")
        assertTrue(paths.first().startsWith("/api/bot/approvals/a%20"))
        val botBody = AgentToolApi.approvalBody(paths.first(), AgentApprovalChoice.DENY)
        assertEquals("deny", botBody.optString("decision"))
        val legacyBody = AgentToolApi.approvalBody("/api/exec/approvals/a%201", AgentApprovalChoice.ONCE)
        assertEquals(AgentApprovalChoice.ONCE.wire, legacyBody.optString("decision"))
    }

    // [13] Local reaction never needs the network.
    @Test fun suggestReactionIsLocal() {
        assertNotNull(Converse.suggestReaction("شكرا جزيلا"))
        assertNull(Converse.suggestReaction(""))
    }
}
