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

/** nov30-30a: exact `cost` object parsing for the reply sheet and Settings usage history. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CostParseTest {
    private fun specCost() = JSONObject()
        .put("points", 0.0842)
        .put("usd", 0.00842)
        .put("currency", "USD")
        .put("tier", "core")
        .put("feature", "chat")
        .put("estimated", false)
        .put("lines", JSONArray()
            .put(JSONObject().put("key", "cached_input").put("label_ar", "مدخلات مخزّنة").put("tokens", 12_000)
                .put("unit", "token").put("usd_per_1m", 0.075).put("points_per_1m", 1.875).put("points", 0.0225).put("usd", 0.00225))
            .put(JSONObject().put("key", "uncached_input").put("label_ar", "مدخلات").put("tokens", 800)
                .put("unit", "token").put("usd_per_1m", 1.50).put("points_per_1m", 37.50).put("points", 0.0300).put("usd", 0.00300))
            .put(JSONObject().put("key", "output").put("label_ar", "مخرجات").put("tokens", 400)
                .put("unit", "token").put("usd_per_1m", 7.50).put("points_per_1m", 187.50).put("points", 0.0750).put("usd", 0.00750))
            .put(JSONObject().put("key", "image_output").put("label_ar", "صور مولَّدة").put("tokens", 1120)
                .put("count", 1).put("unit", "token").put("usd_per_1m", 30.00).put("points_per_1m", 750.0).put("points", 0.84).put("usd", 0.084)))

    @Test fun parsesTheSpecCostObject() {
        Lang.en = false
        val c = CostParse.reply(specCost())!!
        assertEquals(0.0842, c.points, 1e-9)
        assertEquals(0.00842, c.usd!!, 1e-12)
        assertEquals("core", c.tier)
        assertEquals("chat", c.feature)
        assertFalse(c.estimated)
        assertEquals(4, c.lines.size)
        assertEquals(listOf("cached_input", "uncached_input", "output", "image_output"), c.lines.map { it.key })
        assertEquals(12_000L, c.lines[0].tokens)
        assertEquals(1.875, c.lines[0].pointsPer1m!!, 1e-9)
        assertEquals(0.0225, c.lines[0].points, 1e-9)
        assertEquals(1120L, c.lines[3].tokens)
        assertEquals(1, c.lines[3].count)
        // Arabic-first labels for the RTL sheet.
        Lang.en = false
        assertEquals("مدخلات مخزّنة", c.lines[0].label())
        assertEquals("مخرجات", c.lines[2].label())
        assertTrue(c.lines[0].label().any { it in '\u0600'..'\u06FF' })
    }

    @Test fun oldPayloadsWithoutCostStaySilent() {
        assertNull(CostParse.reply(null))
        assertNull(CostParse.reply(JSONObject().put("points", JSONObject.NULL)))
        val oldMessage = JSONObject().put("content", "hi")
            .put("usage", JSONObject().put("inputTokens", 1200).put("outputTokens", 340).put("charged", 1.2))
        assertNull(CostParse.fromMessage(oldMessage))
        val oldMeter = JSONObject().put("meter", JSONObject().put("balance", 98.0)
            .put("tokens", JSONObject().put("in", 1200).put("out", 340)))
        assertNull(CostParse.fromEvent(oldMeter))
        // The legacy meter fields still parse untouched.
        val m = MeterParse.meter(oldMeter)!!
        assertEquals(1200L, m.tokens.input)
        assertEquals(340L, m.tokens.output)
    }

    @Test fun zeroLinesAreOmitted() {
        val cost = JSONObject().put("points", 0.5).put("tier", "lite").put("feature", "chat")
            .put("lines", JSONArray()
                .put(JSONObject().put("key", "cached_input").put("tokens", 0).put("points", 0.0))
                .put(JSONObject().put("key", "uncached_input").put("tokens", 1000).put("points", 0.0))
                .put(JSONObject().put("key", "output").put("tokens", 10).put("points", 0.5))
                .put(JSONObject().put("key", "search").put("count", 2).put("points", 0.0)))
        val c = CostParse.reply(cost)!!
        assertEquals(1, c.lines.size)
        assertEquals("output", c.lines[0].key)
        // No points, no lines, no cost object worth opening.
        assertNull(CostParse.reply(JSONObject().put("points", 0.0).put("lines", JSONArray())))
    }

    @Test fun eventAndMessagePathsFindTheNestedCost() {
        val cost = JSONObject().put("points", 0.4).put("feature", "video").put("tier", "video_core")
        assertEquals(0.4, CostParse.fromEvent(JSONObject().put("meter", JSONObject().put("cost", cost)))!!.points, 1e-9)
        assertEquals(0.4, CostParse.fromEvent(JSONObject().put("cost", cost))!!.points, 1e-9)
        assertEquals(0.4, CostParse.fromEvent(JSONObject().put("usage", JSONObject().put("cost", cost)))!!.points, 1e-9)
        assertEquals(0.4, CostParse.fromMessage(JSONObject().put("usage", JSONObject().put("cost", cost)))!!.points, 1e-9)
        assertEquals(0.4, CostParse.fromMessage(JSONObject().put("cost", cost))!!.points, 1e-9)
    }

    @Test fun labelsNeverExposeVendorOrModelNames() {
        Lang.en = false
        assertNull(safeCostLabel("gemini-4-argon cached"))
        assertNull(safeCostLabel("Google image output"))
        assertNull(safeCostLabel("Veo seconds"))
        assertNull(safeCostLabel("جوجل"))
        assertEquals("مدخلات", safeCostLabel("مدخلات"))
        val c = CostParse.reply(JSONObject().put("points", 2.0).put("tier", "gemini-4-argon").put("feature", "google")
            .put("lines", JSONArray().put(JSONObject().put("key", "output").put("tokens", 10)
                .put("label_ar", "Gemini output").put("points", 2.0))))!!
        assertNull(costTierLabel(c.tier))
        val line = c.lines[0]
        assertEquals("مخرجات", line.labelAr)
        assertEquals("Output", line.labelEn)
        // Feature falls back to a plain Arabic word, not the vendor string.
        assertEquals("أخرى", costFeatureLabel("google", "google gemini"))
    }

    @Test fun englishToggleUsesTheSameRows() {
        val prev = Lang.en
        try {
            Lang.en = true
            val c = CostParse.reply(specCost())!!
            assertEquals("Cached input", c.lines[0].label())
            assertEquals("Output", c.lines[2].label())
            assertEquals("Naje Core", costTierLabel(c.tier))
            assertEquals("Chat", costFeatureLabel(c.feature, null))
            assertEquals("Search", costLineLabelEn("search"))
        } finally { Lang.en = prev }
        Lang.en = false
        assertEquals("ناجي كور", costTierLabel("core"))
        assertEquals("ناجي ألترا", costTierLabel("ultra"))
        assertEquals("دردشة", costFeatureLabel("chat", null))
        assertEquals("بحث", costLineLabelAr("search"))
        Lang.en = true
        assertEquals("Estimate", if (Lang.en) "Estimate" else "تقدير")
        Lang.en = false
        assertEquals("تقدير", if (Lang.en) "Estimate" else "تقدير")
    }

    @Test fun formatsPointsAndUsdWithoutLosingSmallLines() {
        assertEquals("0.905", fmtCostPoints(0.905))
        assertEquals("0.0842", fmtCostPoints(0.0842))
        assertEquals("0.0038", fmtCostPoints(0.00375))
        assertEquals("12", fmtCostPoints(12.0))
        assertEquals("1.25", fmtCostPoints(1.25))
        assertEquals("0", fmtCostPoints(Double.NaN))
        assertEquals("$0.0084", fmtCostUsd(0.00842))
        assertEquals("$0.09", fmtCostUsd(0.0905))
        assertEquals("$0", fmtCostUsd(-1.0))
    }

    @Test fun unitPriceAndQuantityReadFromServerRates() {
        Lang.en = false
        val c = CostParse.reply(specCost())!!
        assertEquals("1.875 نقطة/مليون", costUnitPrice(c.lines[0]))
        assertEquals("12,000 توكن", costQuantity(c.lines[0]))
        assertEquals("1 صورة", costQuantity(c.lines[3]))
        val veo = CostParse.reply(JSONObject().put("points", 10.0).put("lines", JSONArray().put(
            JSONObject().put("key", "video_seconds").put("seconds", 8).put("unit", "second")
                .put("points_per_second", 1.25).put("points", 10.0))))!!
        assertEquals("1.25 نقطة/ث", costUnitPrice(veo.lines[0]))
        assertEquals("8 ث", costQuantity(veo.lines[0]))
    }

    @Test fun historyPageParsesCostRowsAndCursor() {
        val root = JSONObject().put("object", "list").put("has_more", true).put("next_before", 1_900_000_000_000L)
            .put("data", JSONArray()
                .put(JSONObject().put("id", "e1").put("at", 1_900_000_000_000L).put("feature", "chat")
                    .put("feature_label_ar", "دردشة").put("tier", "core").put("points", 0.0842)
                    .put("cost", specCost()))
                .put(JSONObject().put("id", "e2").put("at", 1_899_000_000_000L).put("feature", "build")
                    .put("points", 12.5))
                .put(JSONObject().put("id", "e3").put("at", 1_898_000_000_000L).put("feature", "chat").put("points", 0.0)))
        val p = UsageHistoryParse.page(root)
        assertTrue(p.hasMore)
        assertEquals(1_900_000_000_000L, p.nextBefore)
        assertEquals(2, p.rows.size)
        assertEquals("e1", p.rows[0].id)
        assertNotNull(p.rows[0].cost)
        assertEquals(0.0842, p.rows[0].cost!!.points, 1e-9)
        // Old row without a cost object still opens the same total-only sheet.
        assertEquals(12.5, p.rows[1].cost!!.points, 1e-9)
        assertTrue(p.rows[1].cost!!.lines.isEmpty())
    }

    @Test fun historyAcceptsBareArrayAndToleratesBadRows() {
        val raw = JSONArray().put(JSONObject().put("id", "a").put("feature", "image").put("points", 3.0)).toString()
        val p = UsageHistoryParse.parse(raw)
        assertEquals(1, p.rows.size)
        assertEquals(3.0, p.rows[0].points, 1e-9)
        assertFalse(p.hasMore)
        assertNull(p.nextBefore)
        assertTrue(UsageHistoryParse.parse("not json").rows.isEmpty())
        assertTrue(UsageHistoryParse.parse(null).rows.isEmpty())
    }

    /** EXACT-BILLING.md §0.4 / 30a2 item 1: cached input is never folded away. */
    @Test fun cachedRowIsKeptAndDerivedFromServerRates() {
        Lang.en = false
        val cost = JSONObject().put("tier", "pro").put("feature", "chat")
            .put("lines", JSONArray()
                .put(JSONObject().put("key", "cached_input").put("tokens", 12_000).put("unit", "token")
                    .put("label_ar", "مدخلات مخزّنة").put("usd_per_1m", 0.20).put("points_per_1m", 5.0))
                .put(JSONObject().put("key", "uncached_input").put("tokens", 2_000).put("unit", "token")
                    .put("usd_per_1m", 4.0).put("points_per_1m", 100.0).put("points", 0.2)))
        val c = CostParse.reply(cost)!!
        val cached = c.lines.first { it.key == "cached_input" }
        assertEquals(12_000L, cached.tokens)
        assertEquals(5.0, cached.pointsPer1m!!, 1e-9)
        assertEquals(0.06, cached.points, 1e-9)
        assertEquals(0.0024, cached.usd!!, 1e-12)
        assertEquals("مدخلات مخزّنة", cached.label())
        assertEquals("5 نقطة/مليون", costUnitPrice(cached))
        assertEquals("12,000 توكن", costQuantity(cached))
        // The declared total is absent, so the sheet total is the server lines' sum.
        assertEquals(0.26, c.points, 1e-9)
    }

    @Test fun cachedRowWithTokensStaysEvenWithoutAPublishedRate() {
        Lang.en = false
        val cost = JSONObject().put("tier", "video_core").put("feature", "video")
            .put("lines", JSONArray()
                .put(JSONObject().put("key", "cached_input").put("tokens", 9_000).put("unit", "token"))
                .put(JSONObject().put("key", "output").put("tokens", 50).put("points", 0.5)))
        val c = CostParse.reply(cost)!!
        val cached = c.lines.first { it.key == "cached_input" }
        assertEquals(9_000L, cached.tokens)
        assertEquals(0.0, cached.points, 1e-9)
        assertEquals("مدخلات مخزّنة", cached.label())
        assertEquals("9,000 توكن", costQuantity(cached))
    }

    @Test fun cachedOnlyPayloadStillOpensTheSheet() {
        val cost = JSONObject().put("tier", "core").put("feature", "chat")
            .put("lines", JSONArray().put(JSONObject().put("key", "cached_input").put("tokens", 5_000).put("unit", "token")))
        val c = CostParse.reply(cost)!!
        assertEquals(0.0, c.points, 1e-9)
        assertEquals(1, c.lines.size)
        assertEquals("cached_input", c.lines[0].key)
    }

    @Test fun cachedRowIsOmittedWhenTokensAreZero() {
        val cost = JSONObject().put("points", 0.5).put("tier", "core").put("feature", "chat")
            .put("lines", JSONArray()
                .put(JSONObject().put("key", "cached_input").put("tokens", 0).put("points", 0.5))
                .put(JSONObject().put("key", "output").put("tokens", 10).put("points", 0.5)))
        val c = CostParse.reply(cost)!!
        assertEquals(listOf("output"), c.lines.map { it.key })
    }

    /** Settings history parses the same cost object, so the cached row opens there too. */
    @Test fun historyCachedRowSurvivesToTheSameSheet() {
        Lang.en = false
        val page = UsageHistoryParse.parse(
            JSONObject().put("data", JSONArray().put(
                JSONObject().put("id", "h1").put("at", 1_900_000_000_000L).put("feature", "chat")
                    .put("points", 0.26).put("cost", JSONObject().put("points", 0.26).put("tier", "pro")
                        .put("lines", JSONArray()
                            .put(JSONObject().put("key", "cached_input").put("tokens", 12_000)
                                .put("points_per_1m", 5.0).put("points", 0.06))
                            .put(JSONObject().put("key", "output").put("tokens", 400)
                                .put("points_per_1m", 500.0).put("points", 0.2)))))).toString(),
        )
        val row = page.rows.single()
        assertEquals(listOf("cached_input", "output"), row.cost!!.lines.map { it.key })
        assertEquals("مدخلات مخزّنة", row.cost!!.lines[0].label())
    }
}
