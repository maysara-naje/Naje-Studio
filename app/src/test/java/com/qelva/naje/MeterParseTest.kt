package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** nov27-12a: meter / budget_reached / usage_warning SSE parsing and the monotonic balance rule. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MeterParseTest {
    private fun meterEv(balance: Double, spent: Double, phase: String = "run") = JSONObject().put("meter", JSONObject()
        .put("balance", balance).put("spent", spent).put("held", 0.4).put("cap", 12.0)
        .put("tokens", JSONObject().put("in", 1200).put("out", 340).put("cached", 800).put("thinking", 90))
        .put("tool_seconds", 7.5).put("phase", phase).put("tier", "core"))

    @Test fun parsesMeterEvent() {
        val m = MeterParse.meter(meterEv(98.25, 1.75))!!
        assertEquals(98.25, m.balance!!, 1e-9)
        assertEquals(1.75, m.spent, 1e-9)
        assertEquals(12.0, m.cap, 1e-9)
        assertEquals(1200L, m.tokens.input); assertEquals(340L, m.tokens.output)
        assertEquals(800L, m.tokens.cached); assertEquals(90L, m.tokens.thinking)
        assertEquals(7.5, m.toolSeconds, 1e-9)
        assertEquals("run", m.phase); assertFalse(m.isFinal)
        assertEquals("core", m.tier)
    }

    @Test fun ignoresNonMeterEvents() {
        assertNull(MeterParse.meter(JSONObject().put("balance", 10.0)))
        assertNull(MeterParse.meter(JSONObject().put("newBalance", 10.0).put("consumedBalance", 1.0)))
        // Live call synthetic frame: type "meter" with seconds/points at the top level is not a billing meter.
        assertNull(MeterParse.meter(JSONObject().put("type", "meter").put("seconds", 30).put("points", 0.4)))
        assertNull(MeterParse.budget(JSONObject().put("text", "hi")))
        assertNull(MeterParse.warning(JSONObject()))
    }

    @Test fun missingFieldsDefaultSafely() {
        val m = MeterParse.meter(JSONObject().put("meter", JSONObject().put("spent", 0.3)))!!
        assertNull(m.balance)
        assertEquals("run", m.phase)
        assertEquals(0L, m.tokens.total)
        assertNull(MeterRun().accept(m))
    }

    @Test fun parsesBudgetReached() {
        val b = MeterParse.budget(JSONObject().put("budget_reached", JSONObject()
            .put("spent", 12.0).put("next_estimate", 4.5).put("reason", "balance").put("resume_token", "rt_x")))!!
        assertEquals(12.0, b.spent, 1e-9); assertEquals(4.5, b.nextEstimate, 1e-9)
        assertTrue(b.isBalance); assertEquals("rt_x", b.resumeToken)
        val c = MeterParse.budget(JSONObject().put("budget_reached", JSONObject().put("spent", 3)))!!
        assertEquals("cap", c.reason); assertFalse(c.isBalance); assertNull(c.resumeToken)
    }

    @Test fun parsesUsageWarning() {
        val w = MeterParse.warning(JSONObject().put("usage_warning", JSONObject().put("percent", 82).put("resets_at", 1_900_000_000L)))!!
        assertEquals(82, w.percent)
        assertEquals(1_900_000_000_000L, w.resetsAt) // seconds → ms
        assertEquals(1_900_000_000_000L, MeterParse.parseTime(1_900_000_000_000L))
        assertEquals(java.time.Instant.parse("2026-12-01T00:00:00Z").toEpochMilli(), MeterParse.parseTime("2026-12-01T00:00:00Z"))
        assertEquals(0L, MeterParse.parseTime(JSONObject.NULL))
    }

    @Test fun balanceIsMonotonicDuringRun() {
        val run = MeterRun()
        assertEquals(100.0, run.accept(MeterParse.meter(meterEv(100.0, 0.0))!!)!!, 1e-9)
        assertEquals(99.0, run.accept(MeterParse.meter(meterEv(99.0, 1.0))!!)!!, 1e-9)
        // A stale / reordered frame must never raise the balance mid-run.
        assertNull(run.accept(MeterParse.meter(meterEv(99.5, 0.5))!!))
        assertEquals(98.0, run.accept(MeterParse.meter(meterEv(98.0, 2.0))!!)!!, 1e-9)
        // Settle may refund the unused hold (balance goes up) and is accepted.
        assertEquals(98.6, run.accept(MeterParse.meter(meterEv(98.6, 1.4, "settle"))!!)!!, 1e-9)
        assertEquals(98.6, run.accept(MeterParse.meter(meterEv(98.6, 1.4, "done"))!!)!!, 1e-9)
        // Any run frame after the close is stale.
        assertNull(run.accept(MeterParse.meter(meterEv(97.0, 3.0))!!))
    }

    @Test fun buildDetection() {
        assertTrue(MeterRun.forRequest("/api/generate", JSONObject().put("type", "ui").put("mode", "build")).isBuild)
        assertFalse(MeterRun.forRequest("/api/generate", JSONObject().put("type", "ui").put("mode", "build").put("stack", "html")).isBuild)
        assertFalse(MeterRun.forRequest("/api/generate", JSONObject().put("type", "text")).isBuild)
        assertTrue(MeterRun.forRequest("/v1/build/continue", JSONObject()).isBuild)
    }

    @Test fun summaryFallsBackToUsageAndWallet() {
        val usage = JSONObject().put("balance", 40.0).put("plan_points", 100)
            .put("today", JSONObject().put("points", 2.0)).put("week", JSONObject().put("points", 10.0)).put("month", JSONObject().put("points", 85.0))
            .put("by_feature", JSONArray().put(JSONObject().put("feature", "build").put("label_ar", "بناء").put("points", 60.0).put("jobs", 3))
                .put(JSONObject().put("feature", "chat").put("points", 25.0).put("jobs", 9)))
        val wallet = JSONObject().put("balance", 40.0)
            .put("lots", JSONArray().put(JSONObject().put("points", 15).put("source", "play_inapp:naje_topup_5")).put(JSONObject().put("points", 25).put("source", "play_sub:naje_core_monthly")))
            .put("subscriptions", JSONArray().put(JSONObject().put("plan", "core").put("active", true).put("renewsAt", 1_900_000_000_000L)))
        val s = UsageStore.fromJson(usage, null, wallet)
        assertEquals(85, s.percentUsed)
        assertEquals(1_900_000_000_000L, s.resetsAt)
        assertEquals(15.0, s.creditsBalance!!, 1e-9)
        assertEquals("month", s.period)
        assertEquals(listOf("build", "chat"), s.byFeature.map { it.feature })
        // 12s2 summary wins when present.
        val s2 = UsageStore.fromJson(usage, JSONObject().put("period", "week").put("percent_used", 30).put("resets_at", "2026-12-01T00:00:00Z").put("credits_balance", 7), wallet)
        assertEquals("week", s2.period); assertEquals(30, s2.percentUsed); assertEquals(7.0, s2.creditsBalance!!, 1e-9)
    }

    @Test fun featureLabelsHaveNoVendorNames() {
        Lang.en = false
        assertEquals("بيلد", UsageStore.featureLabel("build", null))
        assertEquals("دردشة", UsageStore.featureLabel("chat", null))
        assertEquals("صور", UsageStore.featureLabel("image_hd", null))
        assertEquals("فيديو", UsageStore.featureLabel("video", null))
        assertEquals("صوت", UsageStore.featureLabel("tts", null))
        assertEquals("كمبيوتر", UsageStore.featureLabel("computer", null))
        assertEquals("خفيف", UsageStore.tierLabel("lite"))
    }

    // ---- audit fixes below ----

    @Test fun tokenTotalDoesNotCountCachedTwice() {
        // Server contract: in = prompt (includes cached), out = visible output, thinking is billed as output.
        assertEquals(1630L, MeterTokens(input = 1200, output = 340, cached = 800, thinking = 90).total)
        assertEquals(0L, MeterTokens().total)
        assertEquals(0L, MeterTokens(input = -5, output = -1).total)
        // Saturates instead of wrapping.
        assertEquals(Long.MAX_VALUE, MeterTokens(input = Long.MAX_VALUE, output = 5, thinking = 5).total)
    }

    @Test fun featureLabelsAreLocaleIndependent() {
        val prev = Locale.getDefault()
        try {
            Locale.setDefault(Locale("tr"))
            Lang.en = false
            assertEquals("صور", UsageStore.featureLabel("IMAGE", null))
            assertEquals("بيلد", UsageStore.featureLabel("BUILD", null))
            assertEquals("خفيف", UsageStore.tierLabel("LITE"))
            // "delivery" contains "live" but is not Live voice.
            assertEquals("أخرى", UsageStore.featureLabel("delivery", null))
            assertEquals("صوت", UsageStore.featureLabel("live_call", null))
            Lang.en = true
            assertEquals("Images", UsageStore.featureLabel("IMAGE", null))
        } finally { Locale.setDefault(prev); Lang.en = false }
    }

    @Test fun balanceLabelsAreLatinUnderArabicLocale() {
        val prev = Locale.getDefault()
        try {
            Locale.setDefault(Locale("ar"))
            assertEquals("12.5", LiveBalance.shortText(12.5))
            assertEquals(12.5, LiveBalance.shortText(12.5).toDouble(), 0.0)
            assertEquals("12", LiveBalance.shortText(12.0))
            assertEquals("0", LiveBalance.shortText(Double.NaN))
            assertEquals("0", LiveBalance.shortText(Double.POSITIVE_INFINITY))
            assertEquals("98.60", LiveBalance.text(98.6))
            assertEquals(98.6, LiveBalance.text(98.6).toDouble(), 0.0)
        } finally { Locale.setDefault(prev) }
    }

    @Test fun liveBalanceIgnoresNonFiniteValues() {
        LiveBalance.set(4.0)
        LiveBalance.set(Double.POSITIVE_INFINITY)
        assertEquals(4.0, LiveBalance.value!!, 0.0)
        LiveBalance.set(Double.NaN)
        assertEquals(4.0, LiveBalance.value!!, 0.0)
        LiveBalance.set(5.5)
        assertEquals(5.5, LiveBalance.value!!, 0.0)
    }

    @Test fun insufficientFormatterHandlesNonFiniteAndHugeValues() {
        assertEquals("0", Insufficient.fmtPts(Double.NaN))
        assertEquals("0", Insufficient.fmtPts(Double.POSITIVE_INFINITY))
        assertEquals("0", Insufficient.fmtPts(Double.NEGATIVE_INFINITY))
        assertEquals("100000000000000000000", Insufficient.fmtPts(1e20))
        assertEquals("12", Insufficient.fmtPts(12.0))
        assertEquals("12.35", Insufficient.fmtPts(12.345))
        assertEquals("-2.5", Insufficient.fmtPts(-2.5))
        assertEquals("0", Insufficient.fmtPts(0.0))
    }

    @Test fun insufficientParsingRejectsNonFiniteAndNegativePoints() {
        val ins = Insufficient.parse(JSONObject().put("code", "insufficient_balance")
            .put("estimate_points", "Infinity").put("balance_points", "-3").put("spent_points", "NaN"))!!
        assertEquals(0.0, ins.estimate, 0.0)
        assertEquals(0.0, ins.balance, 0.0)
        assertEquals(0.0, ins.spent, 0.0)
    }

    @Test fun parseTimeRejectsImplausibleAndTrimsStrings() {
        assertEquals(0L, MeterParse.parseTime(Double.POSITIVE_INFINITY))
        assertEquals(0L, MeterParse.parseTime(1e300))
        assertEquals(0L, MeterParse.parseTime(Long.MAX_VALUE))
        assertEquals(0L, MeterParse.parseTime(-5))
        assertEquals(0L, MeterParse.parseTime("not a date"))
        assertEquals(1_900_000_000_000L, MeterParse.parseTime(" 1900000000 "))
    }

    @Test fun usageWarningPercentRounds() {
        assertEquals(83, MeterParse.warning(JSONObject().put("usage_warning", JSONObject().put("percent", 82.5)))!!.percent)
        assertEquals(100, MeterParse.warning(JSONObject().put("usage_warning", JSONObject().put("percent", 99.9)))!!.percent)
    }

    @Test fun usagePercentFollowsThePlanPeriod() {
        val usage = JSONObject().put("plan_points", 100)
            .put("today", JSONObject().put("points", 5.0))
            .put("week", JSONObject().put("points", 30.0))
            .put("month", JSONObject().put("points", 85.0))
        val week = UsageStore.fromJson(usage, JSONObject().put("period", "week"), null)
        assertEquals("week", week.period)
        assertEquals(30, week.percentUsed)
        assertEquals(85, UsageStore.fromJson(usage, JSONObject().put("period", "month"), null).percentUsed)
        assertEquals(85, UsageStore.fromJson(usage, null, null).percentUsed)
    }

    @Test fun usagePercentRoundsAndFallsBackWhenPlanPointsAreZero() {
        assertEquals(80, UsageStore.fromJson(JSONObject(), JSONObject().put("percent_used", 79.6), null).percentUsed)
        val usage = JSONObject().put("plan_points", 0).put("month", JSONObject().put("points", 50.0))
        assertEquals(25, UsageStore.fromJson(usage, JSONObject().put("plan_points", 200), null).percentUsed)
    }

    @Test fun creditsFallbackIgnoresBadAndNegativeLots() {
        val wallet = JSONObject().put("lots", JSONArray()
            .put(JSONObject().put("points", 15).put("source", "play_inapp:naje_topup_5"))
            .put(JSONObject().put("points", "oops").put("source", "topup"))
            .put(JSONObject().put("points", -5).put("source", "topup")))
        assertEquals(15.0, UsageStore.fromJson(JSONObject(), null, wallet).creditsBalance!!, 1e-9)
    }

    @Test fun subscriptionRenewalAcceptsMillisAndIsoStrings() {
        val wallet = JSONObject().put("subscriptions", JSONArray()
            .put(JSONObject().put("plan", "core").put("active", true).put("renewsAt", 1_900_000_000_000L)))
        assertEquals(1_900_000_000_000L, UsageStore.fromJson(JSONObject(), null, wallet).resetsAt)
        val iso = JSONObject().put("subscriptions", JSONArray()
            .put(JSONObject().put("plan", "core").put("active", true).put("renewsAt", "2026-12-01T00:00:00Z")))
        assertEquals(java.time.Instant.parse("2026-12-01T00:00:00Z").toEpochMilli(), UsageStore.fromJson(JSONObject(), null, iso).resetsAt)
    }

    @Test fun budgetAndWarningStayBehindTheFlag() {
        UserFlags.metered = false
        MeterUi.budget = null; MeterUi.warning = null
        val budget = JSONObject().put("budget_reached", JSONObject().put("spent", 3).put("next_estimate", 1).put("reason", "cap"))
        assertFalse(Metering.ingest(budget, MeterRun()))
        assertNull(MeterUi.budget)
        UserFlags.metered = true
        assertTrue(Metering.ingest(budget, MeterRun()))
        assertNotNull(MeterUi.budget)
        assertTrue(Metering.ingest(JSONObject().put("usage_warning", JSONObject().put("percent", 90).put("resets_at", 1_900_000_000_000L)), MeterRun()))
        assertEquals(90, MeterUi.warning!!.percent)
        UserFlags.metered = false; MeterUi.budget = null; MeterUi.warning = null
    }

    @Test fun resetPhraseBoundaries() {
        val now = 1_800_000_000_000L
        Lang.en = false
        assertEquals("بتتجدد بعد ساعة", resetPhrase(now + 3_600_000L, now))
        assertEquals("بتتجدد بعد ساعتين", resetPhrase(now + 2 * 3_600_000L, now))
        assertEquals("بتتجدد بعد 5 ساعات", resetPhrase(now + 5 * 3_600_000L, now))
        assertEquals("بتتجدد بعد 12 ساعة", resetPhrase(now + 12 * 3_600_000L, now))
        assertEquals("بتتجدد بأقل من ساعة", resetPhrase(now + 60_000L, now))
        assertEquals("بتتجدد قريباً", resetPhrase(now - 1, now))
        assertNull(resetPhrase(0, now))
        Lang.en = true
        assertEquals("resets in 1 h", resetPhrase(now + 3_600_000L, now))
        assertEquals("resets in 5 h", resetPhrase(now + 5 * 3_600_000L, now))
        assertTrue(resetPhrase(now + 30 * 3_600_000L, now)!!.startsWith("resets on "))
        assertEquals("resets soon", resetPhrase(now - 1, now))
        Lang.en = false
    }

    @Test fun arabicBillingCopyUsesLatinDigits() {
        Lang.en = false
        val ar = subscriptionTerms(100)
        assertFalse(Regex("[\\u0660-\\u0669\\u06F0-\\u06F9]").containsMatchIn(ar))
        assertTrue(ar.contains("100"))
        Lang.en = true
        assertTrue(subscriptionTerms(100).contains("100 points"))
        Lang.en = false
    }
}
