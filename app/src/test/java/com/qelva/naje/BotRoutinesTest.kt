package com.qelva.naje

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import org.json.JSONArray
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
class BotRoutinesTest {

    @Test
    fun parseRoutinesPayloadBudgetWebhookAndVendorScrub() {
        val payload = JSONObject(
            """
            {
              "routines": [
                {
                  "id": "rt_1",
                  "name": "ملخص الصباح بدون Gemini",
                  "goal": "لخّص المهام اليومية عبر OpenAI",
                  "triggerType": "schedule",
                  "status": "active",
                  "enabled": true,
                  "scheduleText": "كل خميس ٩ الصبح",
                  "cron": "0 9 * * 4",
                  "timezone": "Asia/Hebron",
                  "budget": {
                    "dailyCap": 5.0,
                    "monthlyCap": 80.0,
                    "dailySpent": 2.5,
                    "monthlySpent": 20.0,
                    "autoPauseOnCap": true
                  }
                },
                {
                  "id": "rt_hook",
                  "name": "استقبال الطلبات",
                  "goal": "تنبيه عند وصول طلب جديد",
                  "triggerType": "webhook",
                  "status": "active",
                  "enabled": true,
                  "timezone": "Asia/Riyadh",
                  "webhookPath": "/api/bot/hooks/rt_hook"
                },
                {
                  "id": "rt_capped",
                  "name": "مراقبة السعر",
                  "goal": "راقب سعر المنتج",
                  "triggerType": "watch",
                  "status": "budget_paused",
                  "enabled": false,
                  "scheduleText": "كل ساعتين",
                  "timezone": "Asia/Dubai",
                  "watchUrl": "https://example.com/item",
                  "dailyBudgetCap": 10.0,
                  "dailySpent": 10.0,
                  "budgetExceeded": true,
                  "pausedReason": "تجاوز السقف اليومي"
                }
              ]
            }
            """.trimIndent(),
        )

        val routines = parseBotRoutineList(payload)
        assertEquals(3, routines.size)

        val sched = routines.first { it.id == "rt_1" }
        assertFalse(sched.name.contains("Gemini", ignoreCase = true))
        assertFalse(sched.goal.contains("OpenAI", ignoreCase = true))
        assertEquals("كل خميس ٩ الصبح", sched.scheduleText)
        assertEquals("Asia/Hebron", sched.timezone)
        assertEquals(5.0, sched.budget.dailyCap!!, 0.001)
        assertEquals(80.0, sched.budget.monthlyCap!!, 0.001)
        assertEquals(0.5f, sched.budget.dailyRatio, 0.001f)
        assertFalse(sched.budget.isAnyExceeded)
        assertNull(sched.resolvedWebhookUrl("https://naje-ai.qelvaai.com"))

        val hook = routines.first { it.id == "rt_hook" }
        assertTrue(hook.isWebhookRoutine)
        assertEquals(
            "https://naje-ai.qelvaai.com/api/bot/hooks/rt_hook",
            hook.resolvedWebhookUrl("https://naje-ai.qelvaai.com"),
        )

        val capped = routines.first { it.id == "rt_capped" }
        assertEquals(BotRoutineStatus.BUDGET_PAUSED, capped.status)
        assertTrue(capped.isPaused)
        assertTrue(capped.budget.isAnyExceeded)

        val counts = countBotRoutinesByFilter(routines)
        assertEquals(3, counts[BotRoutineFilter.ALL])
        assertEquals(2, counts[BotRoutineFilter.ACTIVE])
        assertEquals(1, counts[BotRoutineFilter.PAUSED])
        assertEquals(1, counts[BotRoutineFilter.WEBHOOK])
    }

    @Test
    fun runHistoryCapsAtFiftySortedNewestFirstAndSummarizes() {
        val runsArray = JSONArray()
        for (i in 1..65) {
            runsArray.put(
                JSONObject()
                    .put("id", "run_$i")
                    .put("status", if (i % 5 == 0) "failed" else "succeeded")
                    .put("startedAt", 1764000000000L + i * 60_000L)
                    .put("cost", 0.5)
                    .put("errorAr", if (i % 5 == 0) "تعذر الاتصال بمزود Claude" else ""),
            )
        }
        val parsed = parseBotRoutineRunList(JSONObject().put("runs", runsArray), fallbackRoutineId = "rt_1")
        assertEquals(BOT_ROUTINE_RUNS_MAX, parsed.size)
        assertEquals("run_65", parsed.first().id)
        assertEquals("run_16", parsed.last().id)

        val failedRun = parsed.first { it.status == BotRoutineRunStatus.FAILED }
        assertNotNull(failedRun.displayError(en = false))
        assertFalse(failedRun.displayError(en = false)!!.contains("Claude", ignoreCase = true))

        val summary = summarizeRoutineRuns(parsed)
        assertEquals(50, summary.total)
        assertEquals(40, summary.succeeded)
        assertEquals(10, summary.failed)
        assertEquals(25.0, summary.totalCost, 0.001)
    }

    @Test
    fun validateDraftNaturalScheduleTimezoneAndBudgetRules() {
        val valid = BotRoutineDraft(
            name = "ملخص أسبوعي",
            goal = "أرسل ملخص المهام كل خميس",
            triggerType = BotRoutineTriggerType.SCHEDULE,
            scheduleText = "كل خميس ٩ الصبح",
            timezone = "Asia/Hebron",
            dailyCapText = "5",
            monthlyCapText = "50",
        )
        assertTrue(validateBotRoutineDraft(valid).valid)
        val payload = buildBotRoutinePayload(valid, botId = "bot_1")
        assertEquals("Asia/Hebron", payload.optString("timezone"))
        assertEquals("كل خميس ٩ الصبح", payload.optString("scheduleText"))
        assertEquals(5.0, payload.optJSONObject("budget")?.optDouble("dailyCap") ?: 0.0, 0.001)
        assertEquals(50.0, payload.optJSONObject("budget")?.optDouble("monthlyCap") ?: 0.0, 0.001)

        // Monthly cap smaller than daily cap must fail validation
        val badBudget = valid.copy(dailyCapText = "20", monthlyCapText = "10")
        assertFalse(validateBotRoutineDraft(badBudget).valid)

        // Invalid timezone must fail validation
        val badZone = valid.copy(timezone = "NotAZone")
        assertFalse(validateBotRoutineDraft(badZone).valid)

        // Webhook routine does not require schedule text
        val webhookDraft = BotRoutineDraft(
            name = "Webhook المتجر",
            goal = "تنبيه عند استلام طلب جديد",
            triggerType = BotRoutineTriggerType.WEBHOOK,
            scheduleText = "",
            timezone = "Asia/Hebron",
        )
        assertTrue(validateBotRoutineDraft(webhookDraft).valid)

        // Watch routine requires https/http URL
        val badWatch = valid.copy(triggerType = BotRoutineTriggerType.WATCH, watchUrl = "ftp://bad.local")
        assertFalse(validateBotRoutineDraft(badWatch).valid)
    }

    @Test
    fun routinesFeatureFlagDefaultsOffAndRespectsOverrides() {
        assertFalse(BotFeatureFlags.isRoutinesEnabled(emptyMap()))
        assertTrue(BotFeatureFlags.isRoutinesEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertFalse(BotFeatureFlags.isRoutinesEnabled(mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_ROUTINES" to false)))
        assertTrue(BotFeatureFlags.isRoutinesEnabled(mapOf("NAJE_BOT_ROUTINES" to true)))
        assertTrue(BotFeatureFlags.isRoutinesEnabled(mapOf("NAJE_BOT_ROUTINE_TRIGGERS" to true)))
        assertTrue(BotFeatureFlags.isRoutinesEnabled(mapOf("NAJE_BOT_SCHEDULER" to true)))
    }

    @Test
    fun sampleRoutinesHaveZeroVendorNames() {
        val banned = Regex("""\b(gemini|google|openai|chatgpt|claude|anthropic|grok|veo)\b""", RegexOption.IGNORE_CASE)
        val samples = sampleBotRoutines()
        assertTrue(samples.any { it.isWebhookRoutine })
        assertTrue(samples.any { it.budget.hasAnyCap })
        assertTrue(samples.any { it.recentRuns.isNotEmpty() })
        samples.forEach { r ->
            val combined = "${r.name} ${r.goal} ${r.scheduleText} ${r.pausedReason.orEmpty()} " +
                r.recentRuns.joinToString(" ") { "${it.summary} ${it.errorAr.orEmpty()} ${it.nextStepAr.orEmpty()}" }
            assertFalse("Vendor name leaked in sample routine ${r.id}", banned.containsMatchIn(combined))
        }
    }

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34])
    fun routinesUiRendersArabicRtlPauseRunsAndWebhookCopy() {
        Lang.en = false
        var copiedUrl: String? = null
        var openedRunsFor: String? = null

        composeRule.setContent {
            var filter by remember { mutableStateOf(BotRoutineFilter.ALL) }
            var items by remember { mutableStateOf(sampleBotRoutines()) }
            var copiedId by remember { mutableStateOf<String?>(null) }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BotRoutinesContent(
                    routines = items,
                    filter = filter,
                    query = "",
                    loading = false,
                    comingSoon = false,
                    comingSoonMsg = null,
                    bannerError = null,
                    busyIds = emptySet(),
                    onFilterChange = { filter = it },
                    onQueryChange = {},
                    onRefresh = {},
                    onCreateClick = {},
                    onEditClick = {},
                    onTogglePause = { r -> items = applyBotRoutinePauseState(items, r.id, !r.isPaused) },
                    onDeleteClick = { r -> items = removeBotRoutine(items, r.id) },
                    onRunsClick = { r -> openedRunsFor = r.id },
                    copiedWebhookId = copiedId,
                    onCopyWebhook = { r, url ->
                        copiedId = r.id
                        copiedUrl = url
                    },
                )
            }
        }

        composeRule.onNodeWithText("الروتينات والمحفّزات").assertIsDisplayed()
        composeRule.onNodeWithText("ملخص الصباح اليومي").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_routine_runs_rt_morning_digest").performClick()
        assertEquals("rt_morning_digest", openedRunsFor)

        // The webhook card sits below the fold: scroll it into view, settle, then tap.
        composeRule.onNodeWithTag("bot_routine_copy_webhook_rt_order_webhook").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_routine_copy_webhook_rt_order_webhook").performClick()
        assertNotNull(copiedUrl)
        assertTrue(copiedUrl!!.contains("/api/bot/hooks/rt_order_webhook"))
    }

    @Test
    fun unknownRunStatusesNeverCountAsSucceeded() {
        assertEquals(BotRoutineRunStatus.UNKNOWN, BotRoutineRunStatus.fromWire("skipped_permission"))
        assertEquals(BotRoutineRunStatus.UNKNOWN, BotRoutineRunStatus.fromWire("error_quota"))
        assertEquals(BotRoutineRunStatus.UNKNOWN, BotRoutineRunStatus.fromWire("denied"))
        assertEquals(BotRoutineRunStatus.UNKNOWN, BotRoutineRunStatus.fromWire(""))
        assertEquals(BotRoutineRunStatus.UNKNOWN, BotRoutineRunStatus.fromWire(null))
        // Known mappings stay intact.
        assertEquals(BotRoutineRunStatus.SUCCEEDED, BotRoutineRunStatus.fromWire("completed"))
        assertEquals(BotRoutineRunStatus.FAILED, BotRoutineRunStatus.fromWire("timed_out"))
        assertEquals(BotRoutineRunStatus.RUNNING, BotRoutineRunStatus.fromWire("queued"))
        assertEquals(BotRoutineRunStatus.BUDGET_EXCEEDED, BotRoutineRunStatus.fromWire("skipped_budget"))
        assertEquals(BotRoutineRunStatus.CANCELLED, BotRoutineRunStatus.fromWire("skipped"))

        // Missing status in a payload must not parse as success either.
        val missing = parseBotRoutineRunRecord(
            JSONObject().put("id", "run_x").put("startedAt", 1764000000000L),
        )
        assertNotNull(missing)
        assertEquals(BotRoutineRunStatus.UNKNOWN, missing!!.status)

        val runs = listOf(
            BotRoutineRunRecord(id = "r1", status = BotRoutineRunStatus.SUCCEEDED),
            BotRoutineRunRecord(id = "r2", status = BotRoutineRunStatus.FAILED),
            BotRoutineRunRecord(id = "r3", status = BotRoutineRunStatus.UNKNOWN),
            BotRoutineRunRecord(id = "r4"),
        )
        assertEquals(BotRoutineRunStatus.UNKNOWN, runs[3].status)
        val summary = summarizeRoutineRuns(runs)
        assertEquals(4, summary.total)
        assertEquals(1, summary.succeeded)
        assertEquals(1, summary.failed)
        assertEquals(1, filterRoutineRuns(runs, BotRoutineRunFilter.SUCCEEDED).size)
        assertEquals(1, filterRoutineRuns(runs, BotRoutineRunFilter.FAILED).size)
        assertEquals(4, filterRoutineRuns(runs, BotRoutineRunFilter.ALL).size)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34])
    fun routinesPreviewBannerMarksSampleData() {
        Lang.en = false
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BotRoutinesContent(
                    preview = true,
                    routines = sampleBotRoutines(),
                    filter = BotRoutineFilter.ALL,
                    query = "",
                    loading = false,
                    comingSoon = false,
                    comingSoonMsg = null,
                    bannerError = null,
                    busyIds = emptySet(),
                    onFilterChange = {},
                    onQueryChange = {},
                    onRefresh = {},
                    onCreateClick = {},
                    onEditClick = {},
                    onTogglePause = {},
                    onDeleteClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("bot_routines_preview_banner").assertIsDisplayed()
        composeRule.onNodeWithText("وضع معاينة", substring = true).assertIsDisplayed()
    }
}
