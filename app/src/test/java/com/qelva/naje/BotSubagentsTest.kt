package com.qelva.naje

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class BotSubagentsTest {

    @Test
    fun threeParallelSubagentsParseSortAndFormatArabicStatusLines() {
        val payload = JSONObject(
            """
            {
              "subagents": [
                {
                  "id": "sub_1",
                  "parentTaskId": "root_1",
                  "kind": "executor",
                  "title": "تحويل ملفات التقرير باستخدام Gemini",
                  "status": "RUNNING",
                  "statusLineAr": "عم يجهّز ملف PDF النهائي…",
                  "progress": 45,
                  "currentTool": "shell",
                  "budget": { "usedSteps": 3, "maxSteps": 8 },
                  "updatedAt": 2000
                },
                {
                  "id": "sub_2",
                  "parentTaskId": "root_1",
                  "kind": "research",
                  "title": "بحث عميق عن أسعار الشحن",
                  "status": "RUNNING",
                  "statusLineAr": "عم يقرأ ١٢ مصدر موثّق…",
                  "progress": 72,
                  "currentTool": "deep_research",
                  "updatedAt": 3000
                },
                {
                  "id": "sub_3",
                  "parentTaskId": "root_1",
                  "kind": "computerUse",
                  "title": "فحص بوابة المواعيد",
                  "status": "QUEUED",
                  "progress": 140,
                  "updatedAt": 1000
                }
              ]
            }
            """.trimIndent(),
        )

        val runs = parseBotSubagentList(payload)
        assertEquals(3, runs.size)

        // Running subagents sort ahead of queued, newest updated first
        assertEquals("sub_2", runs[0].id)
        assertEquals("sub_1", runs[1].id)
        assertEquals("sub_3", runs[2].id)

        // Progress clamped to 0..100
        assertEquals(100, runs[2].progress)

        // Vendor names scrubbed from user-visible title
        assertFalse(runs[1].displayTitle(en = false).contains("Gemini", ignoreCase = true))
        assertTrue(runs[1].displayStatusLine(en = false).contains("PDF"))

        // Queued subagent always gets a non-empty Arabic & English status line
        assertTrue(runs[2].displayStatusLine(en = false).isNotBlank())
        assertTrue(runs[2].displayStatusLine(en = true).isNotBlank())

        // Budget steps label formatted in both languages
        assertEquals("الخطوة 3 من 8", runs[1].budget?.stepsLabel(en = false))
        assertEquals("Step 3/8", runs[1].budget?.stepsLabel(en = true))
    }

    @Test
    fun reduceSubagentEventUpdatesThreeParallelCardsIndependently() {
        var state = emptyMap<String, BotSubagentRun>()

        // 3 parallel task.update SSE events arrive for 3 different subagent IDs
        val updates = listOf(
            BotSseFrame("1", "task.update", """{"task":{"id":"sa_a","parentTaskId":"p1","kind":"research","title":"بحث السوق","status":"RUNNING","statusLineAr":"جمع المصادر…","progress":20}}"""),
            BotSseFrame("2", "task.update", """{"task":{"id":"sa_b","parentTaskId":"p1","kind":"executor","title":"تجهيز ملفات","status":"RUNNING","statusLineAr":"تشغيل السكربت…","progress":50}}"""),
            BotSseFrame("3", "task.update", """{"task":{"id":"sa_c","parentTaskId":"p1","kind":"computerUse","title":"تصفح الموقع","status":"RUNNING","statusLineAr":"فتح الصفحة…","progress":80}}"""),
            BotSseFrame("4", "tool.call", """{"taskId":"sa_b","callId":"c_b","toolName":"files","intent":"حفظ جدول البيانات"}"""),
            BotSseFrame("5", "error", """{"taskId":"sa_c","code":"timeout","message":"upstream timeout"}"""),
        )

        for (frame in updates) {
            val ev = parseBotEvent(frame)
            assertNotNull(ev)
            state = reduceSubagentEvent(state, ev!!)
        }

        assertEquals(3, state.size)
        assertEquals("جمع المصادر…", state["sa_a"]?.displayStatusLine(en = false))
        assertEquals(20, state["sa_a"]?.progress)

        assertEquals("files", state["sa_b"]?.currentTool)
        assertEquals("حفظ جدول البيانات", state["sa_b"]?.displayStatusLine(en = false))

        assertEquals(BotTaskStatus.FAILED, state["sa_c"]?.status)
        assertEquals("timeout", state["sa_c"]?.errorCode)
        assertTrue(state["sa_c"]?.errorAr.orEmpty().contains("المهلة"))
    }

    @Test
    fun cancelSlaEnforcesFiveSecondDeadlineAndTransitionsCleanly() {
        assertTrue("Cancel deadline must be <= 5000ms", BOT_SUBAGENT_CANCEL_DEADLINE_MS <= 5_000L)
        assertEquals(3, BOT_SUBAGENT_MAX_PARALLEL)

        val running = sampleParallelSubagentRuns().first()
        assertTrue(running.canCancel)

        // Optimistic cancelling state blocks duplicate clicks and shows Arabic stopping status
        val cancelling = running.copy(cancelling = true, cancelRequestedAtMs = 1_000L)
        assertFalse(cancelling.canCancel)
        assertTrue(cancelling.displayStatusLine(en = false).contains("إيقاف"))
        assertTrue(cancelling.displayStatusLine(en = true).contains("Stopping"))

        // Merging an in-flight RUNNING poll update keeps cancelling=true until server confirms terminal state
        val afterStalePoll = mergeSubagentRuns(mapOf(running.id to cancelling), listOf(running))
        assertTrue(afterStalePoll[running.id]!!.cancelling)

        // Once server reports CANCELLED, cancelling flag clears cleanly
        val confirmed = running.copy(status = BotTaskStatus.CANCELLED)
        val afterConfirm = mergeSubagentRuns(afterStalePoll, listOf(confirmed))
        assertEquals(BotTaskStatus.CANCELLED, afterConfirm[running.id]!!.status)
        assertFalse(afterConfirm[running.id]!!.cancelling)
        assertFalse(afterConfirm[running.id]!!.canCancel)
    }

    @Test
    fun transcriptPagingMergesCursorAndPageResponsesWithoutDuplicates() {
        val page1Json = JSONObject(
            """
            {
              "subagentId": "sub_1",
              "page": 1,
              "totalPages": 2,
              "total": 4,
              "nextCursor": "cur_2",
              "hasMore": true,
              "entries": [
                {"id": "e1", "seq": 1, "kind": "manager", "title": "المهمة", "text": "قارن الأسعار"},
                {"id": "e2", "seq": 2, "kind": "tool_call", "toolName": "web_search", "title": "بحث OpenAI", "text": "بحث عن الموردين"}
              ]
            }
            """.trimIndent(),
        )
        val page2Json = JSONObject(
            """
            {
              "subagentId": "sub_1",
              "page": 2,
              "totalPages": 2,
              "total": 4,
              "hasMore": false,
              "entries": [
                {"id": "e2", "seq": 2, "kind": "tool_call", "toolName": "web_search", "title": "بحث", "text": "بحث عن الموردين"},
                {"id": "e3", "seq": 3, "kind": "tool_result", "toolName": "web_search", "ok": true, "untrusted": true, "text": "تم إيجاد ١٥ مصدراً"},
                {"id": "e4", "seq": 4, "kind": "summary", "ok": true, "text": "الخلاصة جاهزة"}
              ]
            }
            """.trimIndent(),
        )

        val p1 = parseBotTranscriptPage(page1Json, fallbackSubagentId = "sub_1", requestedPage = 1)
        val p2 = parseBotTranscriptPage(page2Json, fallbackSubagentId = "sub_1", requestedPage = 2)

        assertTrue(p1.hasMore)
        assertEquals("cur_2", p1.nextCursor)
        assertEquals(2, p1.entries.size)
        // Vendor name scrubbed from transcript title
        assertFalse(p1.entries[1].title.contains("OpenAI", ignoreCase = true))

        assertFalse(p2.hasMore)
        assertNull(p2.nextCursor)

        // Merging deduplicates overlapping entry e2
        val merged = mergeTranscriptPages(p1.entries, p2.entries)
        assertEquals(4, merged.size)
        assertEquals(listOf("e1", "e2", "e3", "e4"), merged.map { it.id })
        assertTrue(merged[2].untrusted)

        // Category filters
        assertEquals(2, merged.count { BotTranscriptFilter.TOOLS.matches(it) })
        assertEquals(1, merged.count { BotTranscriptFilter.STEPS.matches(it) })
        assertEquals(1, merged.count { BotTranscriptFilter.NOTES.matches(it) })

        // Local fallback transcript produces readable entries from live run steps
        val fallback = buildLocalFallbackTranscript(sampleParallelSubagentRuns().first())
        assertTrue(fallback.size >= 3)
    }

    @Test
    fun subagentHasTranscriptDerivedFromFlagStepsAndSummary() {
        val bare = BotUnifiedTask(id = "t1", parentTaskId = "p", status = BotTaskStatus.RUNNING)
        // No flag, no steps, no summary -> button hidden instead of an empty ComingSoon sheet
        assertFalse(bare.toSubagentRunOrNull()?.hasTranscript ?: true)

        val withSteps = bare.copy(steps = listOf(BotTaskStepProgress("s1", "خطوة", "shell", "done")))
        assertTrue(withSteps.toSubagentRunOrNull()?.hasTranscript == true)

        val withSummary = bare.copy(summaryAr = "خلاصة")
        assertTrue(withSummary.toSubagentRunOrNull()?.hasTranscript == true)

        val flagged = bare.copy(hasTranscript = true)
        assertTrue(flagged.toSubagentRunOrNull()?.hasTranscript == true)
    }

    @Test
    fun transcriptDuplicateCallIdsGetUniqueKeys() {
        val page = parseBotTranscriptPage(
            JSONObject(
                """
                {
                  "subagentId": "sub_1",
                  "page": 1,
                  "entries": [
                    {"id": "c1", "kind": "tool_call", "toolName": "web_search", "title": "بحث"},
                    {"id": "c1", "kind": "tool_result", "toolName": "web_search", "text": "نتائج"}
                  ]
                }
                """.trimIndent(),
            ),
            fallbackSubagentId = "sub_1",
            requestedPage = 1,
        )
        // tool_call/tool_result pairs routinely share one callId: keys must still be unique for LazyColumn
        assertEquals(2, page.entries.size)
        assertEquals(2, page.entries.map { it.id }.toSet().size)
        assertEquals(2, mergeTranscriptPages(emptyList(), page.entries).size)
    }

    @Test
    fun foldSubagentCancelResultConfirmsAndReverts() {
        val optimistic = BotSubagentRun(
            id = "s", status = BotTaskStatus.RUNNING, cancelling = true, cancelRequestedAtMs = 123L,
        )

        // Server says still running: revert to a non-cancelling card, keep RUNNING (no fake «stopped»)
        val denied = foldSubagentCancelResult(
            optimistic,
            BotSubagentCancelResult(id = "s", cancelled = false, elapsedMs = 200, messageAr = "لسا شغال"),
            nowMs = 999L,
        )
        assertTrue(denied is SubagentCancelOutcome.NotConfirmed)
        val reverted = (denied as SubagentCancelOutcome.NotConfirmed).reverted
        assertFalse(reverted.cancelling)
        assertNull(reverted.cancelRequestedAtMs)
        assertEquals(BotTaskStatus.RUNNING, reverted.status)

        // Server confirms: terminal CANCELLED card with the elapsed message
        val ok = foldSubagentCancelResult(
            optimistic,
            BotSubagentCancelResult(id = "s", cancelled = true, elapsedMs = 1200),
            nowMs = 999L,
        )
        assertTrue(ok is SubagentCancelOutcome.Confirmed)
        val confirmed = (ok as SubagentCancelOutcome.Confirmed).run
        assertEquals(BotTaskStatus.CANCELLED, confirmed.status)
        assertFalse(confirmed.cancelling)
        assertNull(confirmed.cancelRequestedAtMs)
        assertEquals(999L, confirmed.updatedAt)
        assertTrue(confirmed.statusLineAr.contains("1.2"))

        // Server-provided message wins over the elapsed fallback
        val withMsg = foldSubagentCancelResult(
            optimistic,
            BotSubagentCancelResult(id = "s", cancelled = true, elapsedMs = 300, messageAr = "تم الإيقاف."),
            nowMs = 999L,
        )
        assertEquals("تم الإيقاف.", (withMsg as SubagentCancelOutcome.Confirmed).run.statusLineAr)
    }

    @Test
    fun subagentFeatureFlagDefaultsOffAndRespectsOverrides() {
        assertFalse(BotFeatureFlags.isSubagentsEnabled(emptyMap()))
        assertTrue(BotFeatureFlags.isSubagentsEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertFalse(BotFeatureFlags.isSubagentsEnabled(mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_SUBAGENTS" to false)))
        assertTrue(BotFeatureFlags.isSubagentsEnabled(mapOf("NAJE_BOT_SUBAGENTS" to true)))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class BotSubagentsParallelShotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun threeParallelSubagentCardsRenderRtlAndTriggerActions() {
        val runs = sampleParallelSubagentRuns()
        val cancelledIds = mutableListOf<String>()
        val transcriptIds = mutableListOf<String>()

        Lang.en = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ProvideNajeColorTheme(dark = false) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        BotSubagentParallelSection(
                            runs = runs,
                            onCancel = { cancelledIds.add(it.id) },
                            onOpenTranscript = { transcriptIds.add(it.id) },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // All 3 parallel cards, progress badges, and Arabic status lines are rendered
        runs.forEach { run ->
            rule.onNodeWithTag("subagent_card_${run.id}").assertIsDisplayed()
            rule.onNodeWithTag("subagent_status_${run.id}").assertIsDisplayed()
            rule.onNodeWithTag("subagent_transcript_btn_${run.id}").assertIsDisplayed()
            rule.onNodeWithTag("subagent_cancel_btn_${run.id}").assertIsDisplayed()
        }
        // Each progress value renders twice by design: once in the overview strip chip
        // and once in the card's own progress row.
        rule.onAllNodesWithText("68%").assertCountEquals(2)
        rule.onAllNodesWithText("42%").assertCountEquals(2)
        rule.onAllNodesWithText("85%").assertCountEquals(2)

        // Capture screenshot of 3 parallel subagent cards (light RTL)
        captureScreenRoboImage("screens/bot-subagents-3-parallel-light.png")

        // Verify «شو صار» and «إيقاف» actions wire through cleanly (scroll: cards sit below the fold)
        rule.onNodeWithTag("subagent_transcript_btn_sub_research_1").performScrollTo()
        rule.waitForIdle()
        rule.onNodeWithTag("subagent_transcript_btn_sub_research_1").performClick()
        rule.onNodeWithTag("subagent_cancel_btn_sub_executor_2").performScrollTo()
        rule.waitForIdle()
        rule.onNodeWithTag("subagent_cancel_btn_sub_executor_2").performClick()
        rule.waitForIdle()

        assertEquals(listOf("sub_research_1"), transcriptIds)
        assertEquals(listOf("sub_executor_2"), cancelledIds)
    }

    @Test
    fun threeParallelSubagentCardsDarkThemeShot() {
        val runs = sampleParallelSubagentRuns()
        Lang.en = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ProvideNajeColorTheme(dark = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        BotSubagentParallelSection(
                            runs = runs,
                            onCancel = {},
                            onOpenTranscript = {},
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("subagent_card_sub_research_1").assertIsDisplayed()
        rule.onNodeWithTag("subagent_card_sub_executor_2").assertIsDisplayed()
        rule.onNodeWithTag("subagent_card_sub_computer_3").assertIsDisplayed()
        captureScreenRoboImage("screens/bot-subagents-3-parallel-dark.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w400dp-h1600dp-xxhdpi")
    fun transcriptSheetLoadsMultiplePagesOnDemand() {
        val run = sampleParallelSubagentRuns().first()
        val (page1, page2) = sampleSubagentTranscriptPages(run.id)
        val requestedPages = mutableListOf<Int>()

        Lang.en = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ProvideNajeColorTheme(dark = false) {
                    BotSubagentTranscriptSheet(
                        run = run,
                        fetchPage = { _, _, page ->
                            requestedPages.add(page)
                            BotApiResult.Success(if (page <= 1) page1 else page2)
                        },
                        onDismiss = {},
                    )
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("bot_transcript_sheet").assertIsDisplayed()
        rule.onNodeWithText("شو صار").assertIsDisplayed()
        // The pager footer lives at the end of a LazyColumn: poll-scroll the list until
        // each footer state is visible (sheet height settles variably in the test window).
        rule.onNodeWithTag("bot_transcript_list").performScrollToNode(hasTestTag("bot_transcript_load_more"))
        rule.waitForIdle()
        rule.onNodeWithTag("bot_transcript_load_more").performClick()
        rule.waitForIdle()

        assertEquals(listOf(1, 2), requestedPages)
        // The footer is the last LazyColumn item (5 paged entries + footer item): jump the
        // list straight to it, then assert visibility.
        rule.onNodeWithTag("bot_transcript_list").performScrollToIndex(5)
        rule.waitForIdle()
        rule.onNodeWithText("نهاية السجل").assertIsDisplayed()
    }
}
