package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchSourcesTest {
    private val testBase = "https://naje-ai.qelvaai.com"

    @Before
    fun setUp() {
        SearchSourcesStore.clearAllForTest()
        Lang.en = false
    }

    @Test
    fun legacyPayloadDerivesNajeFaviconUrlAndNeverUsesThirdPartyVendor() {
        val arr = JSONArray()
            .put(JSONObject().put("title", "Reuters World News").put("url", "https://www.reuters.com/world/story-1"))
            .put(JSONObject().put("title", "BBC News").put("url", "https://bbc.co.uk/news/tech"))

        val parsed = parseSearchSourcesArray(arr, apiBase = testBase)
        assertEquals(2, parsed.size)
        assertEquals("reuters.com", parsed[0].domain)
        assertEquals("$testBase/api/favicon?domain=reuters.com", parsed[0].faviconUrl)
        assertEquals("bbc.co.uk", parsed[1].domain)
        assertEquals("$testBase/api/favicon?domain=bbc.co.uk", parsed[1].faviconUrl)
    }

    @Test
    fun live10sEventsAppendIncrementallyAndCountUniqueSitesNotQueries() {
        val msgId = 1001L
        val liveKey = "live-1001"

        // 1. Old/new search start with 3 queries must NOT inflate site count
        val startEv = JSONObject()
            .put("activity", "surface.activity.searching")
            .put("searchQueries", JSONArray().put("q1").put("q2").put("q3"))
        val count0 = SearchSourcesStore.ingestEvent(startEv, msgId = msgId, liveKey = liveKey, apiBase = testBase)
        assertEquals(0, count0)
        assertTrue(SearchSourcesStore.isSearching(msgId))
        assertEquals(listOf("q1", "q2", "q3"), SearchSourcesStore.queriesFor(msgId))

        // 2. First incremental searchSource arrives
        val ev1 = JSONObject().put(
            "searchSource",
            JSONObject()
                .put("url", "https://www.reuters.com/article/1")
                .put("title", "خبر اقتصادي")
                .put("domain", "reuters.com")
                .put("faviconUrl", "/api/favicon?domain=reuters.com"),
        )
        val count1 = SearchSourcesStore.ingestEvent(ev1, msgId = msgId, liveKey = liveKey, apiBase = testBase)
        assertEquals(1, count1)
        assertEquals("$testBase/api/favicon?domain=reuters.com", SearchSourcesStore.forMessage(msgId)[0].faviconUrl)

        // 3. Second URL from same domain keeps unique site count at 1 while preserving both articles
        val ev2 = JSONObject().put(
            "searchSource",
            JSONObject()
                .put("url", "https://www.reuters.com/article/2")
                .put("title", "خبر اقتصادي ثاني")
                .put("domain", "reuters.com")
                .put("faviconUrl", "/api/favicon?domain=reuters.com"),
        )
        val count2 = SearchSourcesStore.ingestEvent(ev2, msgId = msgId, liveKey = liveKey, apiBase = testBase)
        assertEquals(1, count2)
        assertEquals(2, SearchSourcesStore.forMessage(msgId).size)

        // 4. Third URL from a second domain advances unique site count to 2
        val ev3 = JSONObject().put(
            "searchSource",
            JSONObject()
                .put("url", "https://www.aljazeera.net/news/2026/11/27")
                .put("title", "الجزيرة")
                .put("domain", "aljazeera.net")
                .put("faviconUrl", "/api/favicon?domain=aljazeera.net"),
        )
        val count3 = SearchSourcesStore.ingestEvent(ev3, msgId = msgId, liveKey = liveKey, apiBase = testBase)
        assertEquals(2, count3)
        assertEquals(3, SearchSourcesStore.forMessage(msgId).size)
        assertEquals(2, deduplicateSitesByDomain(SearchSourcesStore.forMessage(msgId)).size)
    }

    @Test
    fun rejectsThirdPartyFaviconVendorUrlsAndRewritesToNajeProxy() {
        val entry = normalizeSearchSourceEntry(
            rawUrl = "https://www.nature.com/articles/123",
            rawTitle = "Nature",
            rawDomain = "nature.com",
            rawFaviconUrl = "https://www.google.com/s2/favicons?domain=nature.com",
            apiBase = testBase,
        )
        assertNotNull(entry)
        assertEquals("$testBase/api/favicon?domain=nature.com", entry!!.faviconUrl)
        assertFalse(entry.faviconUrl!!.contains("google", ignoreCase = true))
    }

    @Test
    fun groundingRedirectResolvesTitleDomainAndNeverLeaksVendorNames() {
        val withDomainTitle = normalizeSearchSourceEntry(
            rawUrl = "https://vertexaisearch.cloud.google.com/grounding-api-redirect/abc123",
            rawTitle = "reuters.com",
            apiBase = testBase,
        )
        assertNotNull(withDomainTitle)
        assertEquals("reuters.com", withDomainTitle!!.domain)
        assertEquals("$testBase/api/favicon?domain=reuters.com", withDomainTitle.faviconUrl)

        val withVendorTitle = normalizeSearchSourceEntry(
            rawUrl = "https://vertexaisearch.cloud.google.com/grounding-api-redirect/xyz999",
            rawTitle = "Google Vertex AI Search",
            apiBase = testBase,
        )
        assertNotNull(withVendorTitle)
        assertEquals("", withVendorTitle!!.domain)
        assertNull(withVendorTitle.faviconUrl)
        assertFalse(withVendorTitle.title.contains("google", ignoreCase = true))
        assertFalse(withVendorTitle.title.contains("vertex", ignoreCase = true))
        assertEquals("", searchDisplaySubtitle(withVendorTitle))
    }

    @Test
    fun rejectsNonHttpUrlsAndPrivateOrIpHostsForFavicon() {
        assertNull(normalizeSearchSourceEntry("javascript:alert(1)", "bad", apiBase = testBase))
        assertNull(normalizeSearchSourceEntry("file:///etc/passwd", "bad", apiBase = testBase))
        assertNull(normalizeSearchPublicDomain("127.0.0.1"))
        assertNull(normalizeSearchPublicDomain("localhost"))
        assertNull(normalizeSearchPublicDomain("service.internal"))
        assertNull(normalizeSearchPublicDomain("[::1]"))
    }

    @Test
    fun initialsAndArabicEnglishLabelsAreAccurate() {
        val r = normalizeSearchSourceEntry("https://www.reuters.com/a", "Reuters", apiBase = testBase)!!
        val an = normalizeSearchSourceEntry("https://arab-news.com/a", "Arab News", apiBase = testBase)!!
        assertEquals("RE", searchDomainInitials(r))
        assertEquals("AN", searchDomainInitials(an))

        assertEquals("موقع واحد", formatSitesChipLabel(1, en = false))
        assertEquals("موقعان", formatSitesChipLabel(2, en = false))
        assertEquals("5 مواقع", formatSitesChipLabel(5, en = false))
        assertEquals("12 موقع", formatSitesChipLabel(12, en = false))

        assertEquals("1 site", formatSitesChipLabel(1, en = true))
        assertEquals("5 sites", formatSitesChipLabel(5, en = true))
    }

    @Test
    fun jsonRoundTripPreservesSourcesForPersistence() {
        val msgId = 2026L
        val finalEv = JSONObject().put(
            "searchSources",
            JSONArray()
                .put(JSONObject().put("url", "https://reuters.com/x").put("title", "Reuters"))
                .put(JSONObject().put("url", "https://bbc.com/y").put("title", "BBC")),
        )
        SearchSourcesStore.ingestEvent(finalEv, msgId = msgId, apiBase = testBase)
        val serialized = SearchSourcesStore.toJsonArray(msgId)
        assertNotNull(serialized)
        val restored = parseSearchSourcesArray(serialized, apiBase = testBase)
        assertEquals(2, restored.size)
        assertEquals("reuters.com", restored[0].domain)
        assertEquals("$testBase/api/favicon?domain=reuters.com", restored[0].faviconUrl)
        assertEquals("bbc.com", restored[1].domain)
    }
}
