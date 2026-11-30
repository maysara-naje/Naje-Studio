package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BotEventsTest {

    @Test
    fun sseParserHandlesMultilineDataCommentsCrlfRetryAndLastEventId() {
        val parser = BotSseParser()
        val raw = buildString {
            append(": heartbeat ping\r\n")
            append("retry: 2500\r\n")
            append("id: 101\r\n")
            append("event: step.start\r\n")
            append("data: {\"stepId\":\"s1\",\r\n")
            append("data: \"title\":\"قراءة الملفات\"}\r\n")
            append("\r\n")
            append("event: text.delta\n")
            append("data: {\"delta\":\"مرحباً\"}\n")
            append("\n")
            append("id: bad\u0000id\n")
            append("data: {\"type\":\"step.end\",\"stepId\":\"s1\",\"ok\":true}\n")
            append("\n")
        }

        val frames = parser.parseAll(raw)
        assertEquals(3, frames.size)

        // Frame 1: explicit id, event, multi-line data, retry
        assertEquals("101", frames[0].id)
        assertEquals("step.start", frames[0].event)
        assertEquals("{\"stepId\":\"s1\",\n\"title\":\"قراءة الملفات\"}", frames[0].data)
        assertEquals(2500L, frames[0].retryMs)

        // Frame 2: inherits sticky lastEventId when id field omitted
        assertEquals("101", frames[1].id)
        assertEquals("text.delta", frames[1].event)

        // Frame 3: id containing NUL is ignored per SSE spec, keeping sticky lastEventId
        assertEquals("101", frames[2].id)
        assertEquals("101", parser.lastEventId)
    }

    @Test
    fun sseParserIncrementalFeedAndFlush() {
        val parser = BotSseParser()
        assertNull(parser.feedLine("id: 7"))
        assertNull(parser.feedLine("event: tool.call"))
        assertNull(parser.feedLine("data: {\"toolName\":\"shell\",\"intent\":\"تشغيل الاختبارات\"}"))

        val frame = parser.feedLine("")
        assertNotNull(frame)
        assertEquals("7", frame!!.id)
        assertEquals("tool.call", frame.event)

        // Tail without trailing blank line is delivered on flush()
        assertNull(parser.feedLine("id: 8"))
        assertNull(parser.feedLine("data: {\"type\":\"text.delta\",\"delta\":\"انتهى\"}"))
        val flushed = parser.flush()
        assertNotNull(flushed)
        assertEquals("8", flushed!!.id)
    }

    @Test
    fun parseBotEventCoversFullEventContractAndUnknownSafely() {
        val frames = listOf(
            BotSseFrame("1", "step.start", """{"taskId":"t1","botId":"b1","stepId":"s1","title":"تخطيط الخطوات","index":1,"total":4}"""),
            BotSseFrame("2", "tool.call", """{"taskId":"t1","botId":"b1","callId":"c1","toolName":"browser","kind":"read","intent":"فتح الصفحة"}"""),
            BotSseFrame("3", "tool.result", """{"taskId":"t1","botId":"b1","callId":"c1","toolName":"browser","ok":true,"summary":"تمت قراءة العنوان"}"""),
            BotSseFrame("4", "approval.needed", """{"taskId":"t1","botId":"b1","approvalId":"a1","toolName":"send_email","action":"إرسال رسالة","reasonAr":"تأكيد إرسال البريد"}"""),
            BotSseFrame("5", "task.update", """{"task":{"id":"t1","botId":"b1","kind":"browser","title":"فحص الموقع","status":"RUNNING","progress":60,"resumeToken":"rt_1"}}"""),
            BotSseFrame("6", "step.end", """{"taskId":"t1","botId":"b1","stepId":"s1","title":"تخطيط الخطوات","ok":true}"""),
            BotSseFrame("7", "text.delta", """{"taskId":"t1","delta":"تم تجهيز التقرير"}"""),
            BotSseFrame("8", "error", """{"taskId":"t1","code":"timeout","message":"upstream timeout"}"""),
            BotSseFrame("9", "future.custom", """{"taskId":"t1","foo":"bar"}"""),
        )

        val events = frames.map { parseBotEvent(it) }
        assertTrue(events[0] is BotEvent.StepStart)
        assertTrue(events[1] is BotEvent.ToolCall)
        assertTrue(events[2] is BotEvent.ToolResult)
        assertTrue(events[3] is BotEvent.ApprovalNeeded)
        assertTrue(events[4] is BotEvent.TaskUpdate)
        assertTrue(events[5] is BotEvent.StepEnd)
        assertTrue(events[6] is BotEvent.TextDelta)
        assertTrue(events[7] is BotEvent.ErrorEvent)
        assertTrue(events[8] is BotEvent.Unknown)

        val taskEv = events[4] as BotEvent.TaskUpdate
        assertEquals("t1", taskEv.task.id)
        assertEquals(BotTaskStatus.RUNNING, taskEv.task.status)
        assertEquals(60, taskEv.task.progress)
        assertEquals("rt_1", taskEv.task.resumeToken)

        val errEv = events[7] as BotEvent.ErrorEvent
        assertEquals("timeout", errEv.error.code)
        assertTrue(errEv.error.messageAr.contains("المهلة"))

        // [DONE] and malformed JSON return null cleanly
        assertNull(parseBotEvent(BotSseFrame("10", null, "[DONE]")))
        assertNull(parseBotEvent(BotSseFrame("11", "error", "not-json")))
    }

    @Test
    fun deduperPreventsDuplicatesAcrossLastEventIdReconnectNumericAndOpaque() {
        // Monotonic numeric IDs across reconnect replay
        val numeric = BotEventDeduper()
        assertTrue(numeric.acceptId("1"))
        assertTrue(numeric.acceptId("2"))
        assertTrue(numeric.acceptId("3"))
        assertEquals("3", numeric.lastEventId)

        // Server reconnects with Last-Event-ID: 3 and replays 2, 3, 4, 5
        assertFalse(numeric.acceptId("2"))
        assertFalse(numeric.acceptId("3"))
        assertTrue(numeric.acceptId("4"))
        assertTrue(numeric.acceptId("5"))
        assertEquals("5", numeric.lastEventId)

        // Duplicate 4 after 5 is rejected
        assertFalse(numeric.acceptId("4"))

        // Opaque string IDs across reconnect replay
        val opaque = BotEventDeduper(maxTrackedIds = 3)
        assertTrue(opaque.acceptId("evt_a"))
        assertTrue(opaque.acceptId("evt_b"))
        assertTrue(opaque.acceptId("evt_c"))
        assertFalse(opaque.acceptId("evt_b"))
        assertEquals("evt_c", opaque.lastEventId)

        // Evicts oldest when exceeding maxTrackedIds
        assertTrue(opaque.acceptId("evt_d"))
        assertEquals("evt_d", opaque.lastEventId)
        assertFalse(opaque.acceptId("evt_c"))

        // Initial Last-Event-ID seeded on construction prevents re-delivery of that ID
        val seeded = BotEventDeduper(initialLastEventId = "42")
        assertEquals("42", seeded.lastEventId)
        assertFalse(seeded.acceptId("41"))
        assertFalse(seeded.acceptId("42"))
        assertTrue(seeded.acceptId("43"))

        // Events without IDs pass through safely
        assertTrue(seeded.acceptId(null))
        assertTrue(seeded.acceptId("   "))
    }

    @Test
    fun reduceBotEventTracksStepToolProgressAndArabicErrors() {
        var state = emptyMap<String, BotUnifiedTask>()
        val parser = BotSseParser()
        val deduper = BotEventDeduper()

        val stream1 = """
            id: 1
            event: task.update
            data: {"task":{"id":"task_9","botId":"bot_1","kind":"build","title":"بناء صفحة الهبوط","status":"RUNNING","progress":20,"resumeToken":"tok_abc"}}

            id: 2
            event: step.start
            data: {"taskId":"task_9","botId":"bot_1","stepId":"st_1","title":"تجهيز الملفات","index":2,"total":4}

            id: 3
            event: tool.call
            data: {"taskId":"task_9","botId":"bot_1","callId":"call_1","toolName":"shell","intent":"تشغيل البناء"}

        """.trimIndent() + "\n\n"

        parser.parseAll(stream1).mapNotNull(::parseBotEvent).forEach { ev ->
            if (deduper.accept(ev)) state = reduceBotEvent(state, ev)
        }

        val mid = state["task_9"]
        assertNotNull(mid)
        assertEquals(BotTaskStatus.RUNNING, mid!!.status)
        assertEquals(50, mid.progress)
        assertEquals("shell", mid.currentTool)
        assertTrue(mid.canCancel)
        assertEquals(2, mid.steps.size)

        // Reconnect replay (re-sends id 2 and 3, plus new id 4 error)
        val stream2 = """
            id: 2
            event: step.start
            data: {"taskId":"task_9","botId":"bot_1","stepId":"st_1","title":"تجهيز الملفات","index":2,"total":4}

            id: 3
            event: tool.call
            data: {"taskId":"task_9","botId":"bot_1","callId":"call_1","toolName":"shell","intent":"تشغيل البناء"}

            id: 4
            event: error
            data: {"taskId":"task_9","code":"build_failed","message":"compile syntax error from Gemini"}

        """.trimIndent() + "\n\n"

        val parser2 = BotSseParser()
        var acceptedCount = 0
        parser2.parseAll(stream2).mapNotNull(::parseBotEvent).forEach { ev ->
            if (deduper.accept(ev)) {
                acceptedCount++
                state = reduceBotEvent(state, ev)
            }
        }
        assertEquals(1, acceptedCount)

        val failed = state["task_9"]!!
        assertEquals(BotTaskStatus.FAILED, failed.status)
        assertEquals("build_failed", failed.errorCode)
        assertNotNull(failed.errorAr)
        assertFalse(failed.errorAr!!.contains("Gemini", ignoreCase = true))
        assertTrue(failed.canResume)
        assertFalse(failed.canCancel)
    }

    @Test
    fun arabicErrorsCover20PlusClassesAreVendorFreeAndTimeoutWinsOverCredits() {
        assertTrue("Expected at least 20 error classes", BotArabicErrors.allCodes.size >= 20)
        val banned = Regex("""\b(gemini|google|openai|chatgpt|claude|anthropic|grok|veo|imagen|flux|deepseek|mistral|llama)\b""", RegexOption.IGNORE_CASE)

        for (code in BotArabicErrors.allCodes) {
            val e = BotArabicErrors.resolve(code = code)
            assertTrue("Missing Arabic message for $code", e.messageAr.isNotBlank())
            assertTrue("Missing Arabic next-step hint for $code", e.nextStepAr.isNotBlank())
            assertTrue("Missing English message for $code", e.messageEn.isNotBlank())
            assertFalse("Vendor leaked in Arabic error ($code): ${e.messageAr}", banned.containsMatchIn(e.messageAr))
            assertFalse("Vendor leaked in English error ($code): ${e.messageEn}", banned.containsMatchIn(e.messageEn))
        }

        // Timeout wins over credit wording (mirrors server failureClass.ts)
        val mixed = BotArabicErrors.resolve(rawMessage = "sandbox timeout while checking balance")
        assertEquals("timeout", mixed.code)

        // Vendor names injected in server errorAr are scrubbed cleanly
        val scrubbed = BotArabicErrors.resolve(
            code = "tool_failed",
            serverErrorAr = "فشل الاتصال مع Google Gemini و OpenAI Claude",
            serverHintAr = "جرّب مرة ثانية بدون Grok",
        )
        assertFalse("Vendor leaked: ${scrubbed.messageAr}", banned.containsMatchIn(scrubbed.messageAr))
        assertFalse("Vendor leaked: ${scrubbed.nextStepAr}", banned.containsMatchIn(scrubbed.nextStepAr))
    }

    @Test
    fun botFeatureFlagsDefaultOffAndOnlyActivateOnNajeBotKeys() {
        BotFeatureFlags.clear()
        assertFalse(BotFeatureFlags.anyBotFlagEnabled)

        // Non-bot flags must NOT enable the bot beta entry
        val nonBot = BotFeatureFlags.extractBotFlags(JSONObject("""{"admin":true,"motion":true,"live":true}"""))
        assertTrue(nonBot.isEmpty())

        // Flat NAJE_BOT_* false stays off
        val allOff = BotFeatureFlags.extractBotFlags(JSONObject("""{"NAJE_BOT_RUNTIME":false,"NAJE_BOT_TASKS":false}"""))
        assertEquals(false, allOff["NAJE_BOT_RUNTIME"])
        assertFalse(allOff.values.any { it })

        // Nested under flags or botFlags enables matching NAJE_BOT_* keys
        val nested = BotFeatureFlags.extractBotFlags(
            JSONObject("""{"admin":false,"flags":{"NAJE_BOT_RUNTIME":true,"NAJE_BOT_TASKS":false},"botFlags":{"NAJE_BOT_STREAM":1}}"""),
        )
        assertEquals(true, nested["NAJE_BOT_RUNTIME"])
        assertEquals(false, nested["NAJE_BOT_TASKS"])
        assertEquals(true, nested["NAJE_BOT_STREAM"])
    }
}
