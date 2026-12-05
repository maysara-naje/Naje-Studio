package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression tests for the dec3 Chat-1 findings fix round (Chat.kt).
 * Covers only pure helpers so the suite stays cheap and hermetic.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChatFindingsTest {

    // Finding 14: parseUi must keep text around the html fence and use the fence range.

    @Test fun parseUiKeepsCodeBeforeHtmlAndNoteAfter() {
        val md = "```json\n{\"a\": 1}\n```\nSome intro\n```html\n<b>hi</b>\n```\nThanks!"
        val (text, html) = parseUi(md)
        assertEquals("<b>hi</b>", html)
        assertTrue(text.contains("{\"a\": 1}"))
        assertTrue(text.contains("Some intro"))
        assertTrue(text.contains("Thanks!"))
        assertFalse(text.contains("```html"))
    }

    @Test fun parseUiHtmlOnlyHasEmptyText() {
        val (text, html) = parseUi("```html\n<p>x</p>\n```")
        assertEquals("<p>x</p>", html)
        assertEquals("", text)
    }

    @Test fun parseUiNoHtmlReturnsNullSecond() {
        val (text, html) = parseUi("just **chat**")
        assertEquals("just **chat**", text)
        assertNull(html)
    }

    // Finding 4: only well-formed question objects feed ClarifyCard.

    @Test fun clarifyItemsSkipsMalformedRows() {
        val qs = JSONArray()
            .put(JSONObject().put("question", "q1"))
            .put("junk-string")
            .put(JSONObject.NULL)
            .put(JSONObject().put("question", "q2"))
        val items = clarifyItems(qs)
        assertEquals(2, items.size)
        assertEquals("q1", items[0].optString("question"))
        assertEquals("q2", items[1].optString("question"))
    }

    @Test fun clarifyItemsEmptyStaysEmpty() {
        assertTrue(clarifyItems(JSONArray()).isEmpty())
    }

    // Finding 8: stable proposal keys keep approve/decline sticky per message.

    @Test fun proposalKeyPrefersServerId() {
        assertEquals("p1", proposalKey(JSONObject().put("id", "p1"), 99L))
        assertEquals("pp2", proposalKey(JSONObject().put("proposalId", "pp2"), 99L))
        assertEquals("99", proposalKey(JSONObject(), 99L))
        assertTrue(proposalKey(JSONObject(), null).isNotBlank())
    }

    // Finding 2: deck images + icon keywords.

    @Test fun deckImageUrlPrefersContentThenSlide() {
        val content = JSONObject().put("imageUrl", "/api/media/a.png")
        val slide = JSONObject().put("backgroundImage", "https://cdn/x.jpg")
        assertTrue(deckImageUrl(slide, content).endsWith("/api/media/a.png"))
        assertEquals("https://cdn/x.jpg", deckImageUrl(slide, null))
        assertEquals("", deckImageUrl(JSONObject(), null))
    }

    @Test fun deckIconKindNormalizesAndHidesUnknown() {
        assertEquals("chart", deckIconKind("chart"))
        assertEquals("chart", deckIconKind(" Chart "))
        assertEquals("rocket", deckIconKind("rocket"))
        assertEquals("idea", deckIconKind("light-bulb"))
        assertEquals("", deckIconKind("some_custom_thing"))
        assertEquals("", deckIconKind(""))
    }

    // Finding 3: per-preview origin + request filter.

    @Test fun htmlPreviewOriginIsUniqueAndHostSafe() {
        val a = htmlPreviewOrigin("<p>a</p>")
        val b = htmlPreviewOrigin("<p>b</p>")
        assertTrue(a.startsWith("https://p-"))
        assertTrue(a.endsWith(".naje.invalid/"))
        assertTrue(a != b)
        val host = a.removePrefix("https://").removeSuffix(".naje.invalid/")
        assertTrue(Regex("^[a-z0-9-]+$").matches(host.removePrefix("p-")))
    }

    @Test fun htmlRequestBlockedFiltersLanAndCleartext() {
        // Local schemes for the rendered doc itself stay allowed.
        assertFalse(htmlRequestBlocked("data", null))
        assertFalse(htmlRequestBlocked("blob", null))
        assertFalse(htmlRequestBlocked("about", null))
        // Public https is allowed, including the preview origin itself.
        assertFalse(htmlRequestBlocked("https", "cdn.example.com"))
        assertFalse(htmlRequestBlocked("https", "p-abc.naje.invalid"))
        // Cleartext + no scheme are dropped.
        assertTrue(htmlRequestBlocked("http", "example.com"))
        assertTrue(htmlRequestBlocked(null, null))
        // Loopback / LAN / link-local are dropped, on both families.
        assertTrue(htmlRequestBlocked("https", "localhost"))
        assertTrue(htmlRequestBlocked("https", "127.0.0.1"))
        assertTrue(htmlRequestBlocked("https", "10.1.2.3"))
        assertTrue(htmlRequestBlocked("https", "192.168.1.10"))
        assertTrue(htmlRequestBlocked("https", "169.254.9.9"))
        assertTrue(htmlRequestBlocked("https", "172.16.0.2"))
        assertTrue(htmlRequestBlocked("https", "172.31.255.1"))
        assertTrue(htmlRequestBlocked("https", "::1"))
        // Public neighbours of the private ranges stay allowed.
        assertFalse(htmlRequestBlocked("https", "172.15.0.2"))
        assertFalse(htmlRequestBlocked("https", "172.32.0.2"))
        assertFalse(htmlRequestBlocked("https", "8.8.8.8"))
    }

    // Finding 5/9/10: protected-URL routing for download/play.

    @Test fun serverPathOfExtractsOnlyPlatformPaths() {
        assertEquals("/api/media/a.png?x=1", serverPathOf(BuildConfig.API_BASE + "/api/media/a.png?x=1"))
        assertEquals("/v1/files/f", serverPathOf("/v1/files/f"))
        assertNull(serverPathOf("https://other.example/f.png"))
        assertNull(serverPathOf("data:image/png;base64,AAA"))
    }

    @Test fun isProtectedServerUrlMatchesOnlyPlatform() {
        assertTrue(isProtectedServerUrl(BuildConfig.API_BASE + "/api/media/a.png"))
        assertTrue(isProtectedServerUrl("/api/media/a.png"))
        assertTrue(isProtectedServerUrl("/v1/files/f"))
        assertFalse(isProtectedServerUrl("https://cdn.example/x.png"))
        assertFalse(isProtectedServerUrl("data:image/png;base64,AAA"))
        assertFalse(isProtectedServerUrl("file:///x/y.png"))
        assertFalse(isProtectedServerUrl(""))
    }

    // Finding 11: aspect-preserving inpaint target.

    @Test fun inpaintTargetSizeKeepsAspect() {
        assertEquals(2048 to 1024, inpaintTargetSize(3000f, 1500f))
        assertEquals(1024 to 2048, inpaintTargetSize(1500f, 3000f))
        assertEquals(800 to 600, inpaintTargetSize(800f, 600f))
        assertNull(inpaintTargetSize(0f, 600f))
        assertNull(inpaintTargetSize(Float.NaN, 10f))
        assertNull(inpaintTargetSize(Float.POSITIVE_INFINITY, 10f))
    }

    // Finding 13: raw HTML error pages never reach the user.

    @Test fun realBuildServerErrorFiltersHtmlPages() {
        assertEquals("plain boom", realBuildServerError(ApiError("plain boom", 500)))
        val html = realBuildServerError(ApiError("<html><body>502 Bad Gateway</body></html>", 502))
        assertTrue(html.isNotBlank())
        assertFalse(html.contains("<html"))
        val doctype = realBuildServerError(ApiError("<!DOCTYPE html><html></html>", 502))
        assertTrue(doctype.isNotBlank())
        assertFalse(doctype.contains("<!DOCTYPE", ignoreCase = true))
        val json = realBuildServerError(ApiError("{\"code\": 500}", 500))
        assertTrue(json.isNotBlank())
        assertFalse(json.startsWith("{"))
    }
}
