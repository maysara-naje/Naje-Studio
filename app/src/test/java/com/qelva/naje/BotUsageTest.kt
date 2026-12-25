package com.qelva.naje

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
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
class BotUsageTest {

    @Test
    fun p11FeatureFlagsDefaultOffAndRespectExplicitOverrides() {
        assertFalse(BotFeatureFlags.isUsageEnabled(emptyMap()))
        assertFalse(BotFeatureFlags.isBotPlansEnabled(emptyMap()))
        assertFalse(BotFeatureFlags.isQuotaQueueEnabled(emptyMap()))

        assertTrue(BotFeatureFlags.isUsageEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertTrue(BotFeatureFlags.isBotPlansEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertTrue(BotFeatureFlags.isQuotaQueueEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))

        assertFalse(BotFeatureFlags.isUsageEnabled(mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_USAGE" to false)))
        assertFalse(BotFeatureFlags.isBotPlansEnabled(mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_PLANS" to false)))
        assertFalse(BotFeatureFlags.isQuotaQueueEnabled(mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_QUOTA_QUEUE" to false)))

        assertTrue(BotFeatureFlags.isUsageEnabled(mapOf("NAJE_BOT_BUDGET_ALERTS" to true)))
        assertTrue(BotFeatureFlags.isBotPlansEnabled(mapOf("NAJE_BOT_PLANS" to true)))
        assertTrue(BotFeatureFlags.isQuotaQueueEnabled(mapOf("NAJE_BOT_QUOTA" to true)))
    }

    @Test
    fun parseUsageReportPerDayBotFeatureAndBudgetAlerts() {
        val json = JSONObject(
            """
            {
              "range": "7d",
              "reconciledWithLedger": true,
              "totals": {
                "points": 44.5,
                "computerMinutes": 62,
                "heavyMinutes": 50,
                "chatMinutes": 12,
                "toolCalls": 88,
                "tokens": 240000,
                "storageGb": 6.4
              },
              "byDay": [
                { "date": "2026-11-26", "points": 18.0, "computerMinutes": 24, "toolCalls": 35, "tokens": 90000 },
                { "date": "2026-11-27", "points": 26.5, "computerMinutes": 38, "toolCalls": 53, "tokens": 150000 }
              ],
              "byBot": [
                { "botId": "b1", "botName": "مدير المشاريع", "points": 31.0, "computerMinutes": 46, "toolCalls": 60, "tokens": 170000 },
                { "botId": "b2", "botName": "باحث ناجي", "points": 13.5, "computerMinutes": 16, "toolCalls": 28, "tokens": 70000 }
              ],
              "byFeature": [
                { "feature": "computer", "points": 24.0, "computerMinutes": 62 },
                { "feature": "research", "points": 12.5, "toolCalls": 30 },
                { "feature": "routines", "points": 8.0, "toolCalls": 58 }
              ],
              "alerts": {
                "percentUsed": 84.0,
                "level": "warn_80",
                "softStopped": false,
                "thresholds": [
                  { "percent": 50, "triggered": true },
                  { "percent": 80, "triggered": true },
                  { "percent": 100, "triggered": false }
                ],
                "messageAr": "وصلت إلى ٨٠٪ من حد باقة البوت."
              }
            }
            """.trimIndent(),
        )

        val report = parseBotUsageReport(json)
        assertEquals(BotUsageRange.DAYS_7, report.range)
        assertEquals(true, report.reconciledWithLedger)
        assertEquals(44.5, report.totals.points, 0.01)
        assertEquals(62.0, report.totals.computerMinutes, 0.01)
        assertEquals(88, report.totals.toolCalls)
        assertEquals(240_000L, report.totals.tokens)
        assertEquals(2, report.byDay.size)
        assertEquals("2026-11-27", report.byDay[0].date) // sorted newest first
        assertEquals(2, report.byBot.size)
        assertEquals("مدير المشاريع", report.byBot[0].botName)
        assertEquals(3, report.byFeature.size)
        assertEquals("الكمبيوتر القوي", report.byFeature[0].displayLabel(en = false))

        // Alerts state (50/80 triggered, 100 not triggered)
        assertEquals(BotBudgetAlertLevel.WARN_80, report.alerts.level)
        assertFalse(report.alerts.softStopped)
        assertEquals(84.0, report.alerts.percentUsed!!, 0.01)
        assertTrue(report.alerts.thresholds.first { it.percent == 50 }.triggered)
        assertTrue(report.alerts.thresholds.first { it.percent == 80 }.triggered)
        assertFalse(report.alerts.thresholds.first { it.percent == 100 }.triggered)

        // 100% soft-stop alert state
        val softStop = parseBotUsageAlertState(
            JSONObject("""{"alerts":{"percentUsed":100,"softStopped":true,"messageAr":"توقف مؤقت عند ١٠٠٪"}}"""),
        )
        assertEquals(BotBudgetAlertLevel.LIMIT_100, softStop.level)
        assertTrue(softStop.softStopped)
        assertTrue(softStop.thresholds.first { it.percent == 100 }.triggered)
    }

    @Test
    fun budgetAlertNeverInventsSoftStopFromThresholdOrLevel() {
        // 100% usage with NO explicit stop flag: alert level, but no stop and no
        // stop wording in the default summary, and no invented upgrade prompt.
        val full = parseBotUsageAlertState(
            JSONObject("""{"alerts":{"percentUsed":100,"level":"limit_100"}}"""),
        )
        assertEquals(BotBudgetAlertLevel.LIMIT_100, full.level)
        assertFalse(full.softStopped)
        assertFalse(full.upgradeRecommended)
        assertFalse(full.summaryMessage(en = false).contains("الإيقاف المؤقت"))
        assertFalse(full.summaryMessage(en = true).contains("Soft stop"))
        assertTrue(full.summaryMessage(en = false).contains("١٠٠٪"))

        // A 100% item threshold alone is an alert, not a stop.
        val itemOnly = parseBotUsageAlertState(
            JSONObject("""{"alerts":{"items":[{"id":"a1","threshold":100,"message":"limit hit"}]}}"""),
        )
        assertFalse(itemOnly.softStopped)
        assertFalse(itemOnly.items.single().softStop)
        assertEquals(BotBudgetAlertLevel.LIMIT_100, itemOnly.items.single().level)
        assertEquals(BotBudgetAlertLevel.LIMIT_100, itemOnly.level)

        // Bare message-only items with no threshold/level/flag are not an active alert.
        val noise = parseBotUsageAlertState(
            JSONObject("""{"alerts":{"items":[{"id":"n1","message":"hello"}]}}"""),
        )
        assertEquals(BotBudgetAlertLevel.OK, noise.level)
        assertFalse(noise.softStopped)
        assertFalse(noise.hasActiveAlert)

        // Explicit stop flag still means stop: level, wording, and upgrade CTA stay.
        val stopped = parseBotUsageAlertState(
            JSONObject("""{"alerts":{"percentUsed":100,"softStopped":true}}"""),
        )
        assertTrue(stopped.softStopped)
        assertTrue(stopped.hasActiveAlert)
        assertEquals(BotBudgetAlertLevel.LIMIT_100, stopped.level)
        assertTrue(stopped.summaryMessage(en = false).contains("الإيقاف المؤقت"))
        assertTrue(stopped.summaryMessage(en = true).contains("Soft stop"))

        // Upgrade prompt only from the explicit server flag — not from WARN_80/LIMIT_100.
        val warn80 = parseBotUsageAlertState(
            JSONObject("""{"alerts":{"percentUsed":82,"level":"warn_80"}}"""),
        )
        assertEquals(BotBudgetAlertLevel.WARN_80, warn80.level)
        assertFalse(warn80.softStopped)
        assertFalse(warn80.upgradeRecommended)
        val warn80Flagged = parseBotUsageAlertState(
            JSONObject("""{"alerts":{"percentUsed":82,"level":"warn_80","upgradeRecommended":true}}"""),
        )
        assertTrue(warn80Flagged.upgradeRecommended)
    }

    @Test
    fun parseServerDrivenBotPlansNeverInventsMissingLimitsOrPrices() {
        val json = JSONObject(
            """
            {
              "currentPlanId": "pro",
              "configured": true,
              "plans": [
                {
                  "id": "free",
                  "nameAr": "مجاني",
                  "nameEn": "Free",
                  "pendingOwnerConfig": true,
                  "limits": {
                    "computerMinutes": null,
                    "maxBots": 1,
                    "maxRoutines": null,
                    "maxConnectors": 0,
                    "storageGb": null
                  }
                },
                {
                  "id": "pro",
                  "nameAr": "Pro",
                  "nameEn": "Pro",
                  "isCurrent": true,
                  "limits": {
                    "computerMinutes": 300,
                    "maxBots": 5,
                    "maxRoutines": 20,
                    "maxConnectors": 10,
                    "storageGb": 50
                  }
                },
                {
                  "id": "max",
                  "nameAr": "Max",
                  "nameEn": "Max",
                  "limits": {
                    "computerMinutes": -1,
                    "maxBots": "unlimited",
                    "maxRoutines": 100,
                    "maxConnectors": 25,
                    "storageGb": 100
                  }
                }
              ],
              "currentUsage": {
                "computerMinutesUsed": 120,
                "botsUsed": 2,
                "routinesUsed": 4,
                "connectorsUsed": 3,
                "storageGbUsed": 12.5
              }
            }
            """.trimIndent(),
        )

        val snap = parseBotPlansSnapshot(json)
        assertEquals("pro", snap.currentPlanId)
        assertEquals(3, snap.tiers.size)

        val free = snap.tiers.first { it.id == "free" }
        assertTrue(free.pendingOwnerConfig)
        assertNull(free.priceLabel) // no invented price
        assertNull(free.limits.computerMinutes) // placeholder stays null
        assertEquals(1, free.limits.maxBots)
        assertNull(free.limits.maxRoutines)
        assertNull(free.limits.storageGb)

        val pro = snap.currentTier()!!
        assertEquals("pro", pro.id)
        assertTrue(pro.isCurrent)
        assertEquals(300.0, pro.limits.computerMinutes!!, 0.01)
        assertEquals(5, pro.limits.maxBots)
        assertEquals(20, pro.limits.maxRoutines)
        assertEquals(10, pro.limits.maxConnectors)
        assertEquals(50.0, pro.limits.storageGb!!, 0.01)
        assertEquals(120.0, snap.currentUsage!!.computerMinutesUsed!!, 0.01)

        val maxTier = snap.tiers.first { it.id == "max" }
        assertTrue("computerMinutes" in maxTier.limits.unlimitedKeys)
        assertTrue("maxBots" in maxTier.limits.unlimitedKeys)
        assertNull(maxTier.limits.computerMinutes)
        assertNull(maxTier.limits.maxBots)
    }

    @Test
    fun parseComputerQueueStateAndPowerStateResolutionShowInQueueWithPosition() {
        // 1) Status payload with nested queue object
        val queuedStatusJson = JSONObject(
            """
            {
              "ok": true,
              "state": "queued",
              "tier": "heavy",
              "queue": {
                "queued": true,
                "position": 3,
                "queueLength": 7,
                "estimatedWaitSec": 180,
                "ticketId": "q_987"
              }
            }
            """.trimIndent(),
        )
        val status = parseBotComputerStatus(queuedStatusJson)
        assertEquals(BotComputerPowerState.QUEUED, status.powerState)
        assertEquals("بالدور", BotComputerPowerState.QUEUED.labelAr())
        assertEquals("In queue", BotComputerPowerState.QUEUED.labelEn())
        assertNotNull(status.queueState)
        assertEquals(3, status.queueState!!.position)
        assertEquals(7, status.queueState!!.queueLength)
        assertEquals("بالدور · رقم 3", status.queueState!!.badgeText(en = false))
        assertEquals("دورك رقم 3 من 7", status.queueState!!.positionHeadline(en = false))
        assertEquals("Position #3 of 7", status.queueState!!.positionHeadline(en = true))

        // 2) DesktopSessionView queued payload
        val desktopJson = JSONObject("""{"sessionId":"s_q1","state":"queued","bootPhase":"queued","queuePosition":2}""")
        val desktopView = DesktopSessionView.fromJson(desktopJson)
        assertNotNull(desktopView.queueState)
        assertEquals(2, desktopView.queueState!!.position)
        assertEquals(BotComputerPowerState.QUEUED, resolveBotComputerPowerState(session = desktopView))

        // 3) Queued JSON or wire error code inside error message
        val fromErr = parseBotComputerQueueFromError("""{"error":"quota_queued","queued":true,"position":4,"queueLength":9}""")
        assertNotNull(fromErr)
        assertTrue(fromErr!!.isActiveQueue)
        assertEquals(4, fromErr.position)
        assertEquals(9, fromErr.queueLength)

        val fromBareCode = parseBotComputerQueueFromError("in_queue")
        assertNotNull(fromBareCode)
        assertTrue(fromBareCode!!.isActiveQueue)
        assertNull(fromBareCode.position)

        // 4) Non-queued normal running status must NOT produce queueState
        val runningJson = JSONObject("""{"ok":true,"session":{"sessionId":"s_live","state":"running","bootPhase":"live","streamReady":true}}""")
        val running = parseBotComputerStatus(runningJson)
        assertEquals(BotComputerPowerState.READY, running.powerState)
        assertNull(running.queueState)
    }

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34])
    fun usageScreenAndQueueCardRenderInArabicRtl() {
        Lang.en = false
        val report = BotUsageReport(
            range = BotUsageRange.DAYS_7,
            totals = BotUsageTotals(points = 19.0, computerMinutes = 25.0, toolCalls = 40, tokens = 82_000L),
            byDay = listOf(BotUsageDayRow(date = "2026-11-27", points = 19.0, computerMinutes = 25.0, toolCalls = 40)),
            byBot = listOf(BotUsageBotRow(botId = "b1", botName = "مساعد المبيعات", points = 19.0, computerMinutes = 25.0, toolCalls = 40)),
            byFeature = listOf(BotUsageFeatureRow(key = "computer", points = 19.0, computerMinutes = 25.0)),
            alerts = BotUsageAlertState(percentUsed = 82.0, level = BotBudgetAlertLevel.WARN_80),
        )
        val plans = BotPlansSnapshot(
            currentPlanId = "pro",
            tiers = listOf(
                BotPlanTierSpec(
                    id = "pro",
                    nameAr = "Pro",
                    isCurrent = true,
                    limits = BotPlanLimits(computerMinutes = 300.0, maxBots = 5, maxRoutines = 15, maxConnectors = 8, storageGb = 50.0),
                ),
            ),
        )
        val queue = BotComputerQueueState(queued = true, position = 3, queueLength = 6, tier = "heavy")

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BotUsageScreenContent(
                    reportOverride = report,
                    plansOverride = plans,
                    queueOverride = queue,
                )
            }
        }

        composeRule.onNodeWithTag("bot_usage_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_computer_queue_card").assertIsDisplayed()
        composeRule.onNodeWithText("بالدور").assertIsDisplayed()
        composeRule.onNodeWithText("دورك رقم 3 من 6").assertIsDisplayed()
        // The green budget/alerts card was removed from this screen (owner, 2026-12-25).
        composeRule.onNodeWithTag("bot_usage_alerts_card").assertDoesNotExist()
        // The limits card sits below the fold: scroll it into view before asserting.
        composeRule.onNodeWithTag("bot_plan_limits_card").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_plan_limits_card").assertIsDisplayed()

        composeRule.onNodeWithTag("bot_usage_tab_by_bot").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_usage_tab_by_bot").performClick()
        composeRule.onNodeWithText("مساعد المبيعات").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مساعد المبيعات").assertIsDisplayed()

        composeRule.onNodeWithTag("bot_usage_tab_by_feature").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_usage_tab_by_feature").performClick()
        // "الكمبيوتر القوي" shows twice by design: the queued heavy-tier label in the
        // queue card plus the heavy-compute row of the by-feature breakdown
        // (both live in plain Columns, so counting needs no scrolling).
        composeRule.onAllNodesWithText("الكمبيوتر القوي").assertCountEquals(2)
    }
}
