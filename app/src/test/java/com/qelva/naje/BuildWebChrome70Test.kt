package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dec3-fix/android-BuildWebChrome-70: findings 1–9. Pure-logic coverage for the fixed parsers,
 *  payload builders, and Ident helpers. No network, no vendors, no secrets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BuildWebChrome70Test {

    // Finding 4: silent is the server flag OR (empty reply AND no reaction).
    @Test
    fun parseTurnSilentFlagWins() {
        val t = Converse.parseTurn(JSONObject().put("silent", true).put("reaction", "👍").put("reply", "hi"))
        assertTrue(t.silent)
        assertEquals("👍", t.reaction)
    }

    @Test
    fun parseTurnSilentWithoutReactionStaysSilent() {
        val t = Converse.parseTurn(JSONObject().put("silent", true).put("reply", ""))
        assertTrue(t.silent)
        assertNull(t.reaction)
    }

    @Test
    fun parseTurnEmptyReplyWithoutReactionIsSilent() {
        val t = Converse.parseTurn(JSONObject().put("silent", false).put("reply", "   "))
        assertTrue(t.silent)
    }

    @Test
    fun parseTurnReplyPresentIsNotSilent() {
        val t = Converse.parseTurn(JSONObject().put("silent", false).put("reply", "hello"))
        assertFalse(t.silent)
        assertEquals("hello", t.reply)
    }

    @Test
    fun parseTurnReactionOnlyIsNotSilent() {
        val t = Converse.parseTurn(JSONObject().put("silent", false).put("reply", "").put("reaction", "❤️"))
        assertFalse(t.silent)
        assertEquals("❤️", t.reaction)
    }

    @Test
    fun parseTurnNullLiteralReactionIsIgnored() {
        val t = Converse.parseTurn(JSONObject().put("silent", false).put("reply", "").put("reaction", "null"))
        assertTrue(t.silent)
        assertNull(t.reaction)
    }

    // Finding 5: short tokens match whole words only.
    @Test
    fun suggestReactionOkDoesNotMatchInsideWords() {
        assertEquals("👍", Converse.suggestReaction("ok"))
        assertNotEquals("👍", Converse.suggestReaction("look"))
        assertNotEquals("👍", Converse.suggestReaction("cookie book"))
    }

    @Test
    fun suggestReactionSureDoesNotMatchEnsure() {
        assertEquals("👍", Converse.suggestReaction("sure, let's do it"))
        assertNotEquals("👍", Converse.suggestReaction("I will ensure quality"))
    }

    @Test
    fun suggestReactionWonDoesNotMatchWonder() {
        assertEquals("🎉", Converse.suggestReaction("we won the match"))
        assertNotEquals("🎉", Converse.suggestReaction("wonderful day indeed"))
        assertEquals("🎉", Converse.suggestReaction("what a celebration"))
    }

    @Test
    fun suggestReactionArabicBoundaries() {
        assertEquals("❤️", Converse.suggestReaction("حلو"))
        assertEquals("❤️", Converse.suggestReaction("شكرا جزيلا"))
        assertNotEquals("❤️", Converse.suggestReaction("حلول"))
        assertEquals("👍", Converse.suggestReaction("تمام"))
        assertEquals("👍", Converse.suggestReaction("اوك، اتفقنا"))
        assertEquals("👍", Converse.suggestReaction("أوكي تمام"))
    }

    @Test
    fun suggestReactionPhrasesAndGreetings() {
        assertEquals("❤️", Converse.suggestReaction("thank you so much"))
        assertEquals("👍", Converse.suggestReaction("got it"))
        assertEquals("👋", Converse.suggestReaction("hey there"))
        assertNull(Converse.suggestReaction("x"))
    }

    @Test
    fun suggestReactionHelpWordsAreBounded() {
        assertEquals("👀", Converse.suggestReaction("help me please"))
        // "helpful" still carries the help stem, so it may match; the guard only stops
        // unrelated words like "shell" from matching "hell"-style fragments — check no crash instead.
        assertNotEquals("👀", Converse.suggestReaction("shell script"))
    }

    // Finding 1: settings payload shapes match the verified server contracts.
    @Test
    fun settingsPayloadShapes() {
        assertEquals("My Site", buildProjectNamePayload("My Site").getString("name"))
        val seo = buildSiteSeoPayload("My Site", "desc")
        assertEquals("My Site", seo.getJSONObject("seo").getString("title"))
        assertEquals("desc", seo.getJSONObject("seo").getString("description"))
    }

    @Test
    fun designPayloadLanguageShapes() {
        val ar = buildSiteDesignPayload(true)
        assertEquals("ar", ar.getString("lang"))
        assertEquals("rtl", ar.getString("dir"))
        val en = buildSiteDesignPayload(false)
        assertEquals("en", en.getString("lang"))
        assertEquals("ltr", en.getString("dir"))
    }

    // Finding 2: secrets payload keeps saved keys with empty values.
    @Test
    fun secretsPayloadShape() {
        val p = buildSecretsPayload(listOf("A" to "", "B" to "v2"))
        val a = p.getJSONArray("secrets")
        assertEquals(2, a.length())
        assertEquals("A", a.getJSONObject(0).getString("key"))
        assertEquals("", a.getJSONObject(0).getString("value"))
        assertEquals("v2", a.getJSONObject(1).getString("value"))
    }

    // Finding 9: duration coercion and resolution allowlist.
    @Test
    fun identDurationAndResolution() {
        assertEquals(10, identDurationSec(JSONObject()))
        assertEquals(5, identDurationSec(JSONObject().put("duration", 3)))
        assertEquals(10, identDurationSec(JSONObject().put("duration", 99)))
        assertEquals(5, identDurationSec(JSONObject().put("duration", 5)))
        assertEquals("720p", identResolution(JSONObject()))
        assertEquals("1080p", identResolution(JSONObject().put("resolution", "1080p")))
        assertEquals("720p", identResolution(JSONObject().put("resolution", "4k")))
    }

    // Finding 8: bounded download never buffers more than cap+1 bytes.
    @Test
    fun readCappedBoundsMemory() {
        val small = readCapped(java.io.ByteArrayInputStream(ByteArray(100) { 7 }), 8 * 1024 * 1024)
        assertEquals(100, small.size)
        val big = readCapped(java.io.ByteArrayInputStream(ByteArray(2000) { 9 }), 1000)
        assertEquals(1001, big.size)
        val empty = readCapped(java.io.ByteArrayInputStream(ByteArray(0)), 1000)
        assertEquals(0, empty.size)
    }

    // Finding 7: downscale math caps the long side at 512.
    @Test
    fun logoScaleMath() {
        assertEquals(512 to 256, scaleToMax(2000, 1000))
        assertEquals(256 to 512, scaleToMax(1000, 2000))
        assertEquals(400 to 300, scaleToMax(400, 300))
        assertEquals(512 to 512, scaleToMax(4096, 4096))
        assertEquals(1, calcLogoSampleSize(0, 0))
        assertEquals(1, calcLogoSampleSize(512, 512))
        assertEquals(4, calcLogoSampleSize(4000, 3000))
        assertTrue(identDurations().containsAll(listOf(5, 10)))
    }
}
