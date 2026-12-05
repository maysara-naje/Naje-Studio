package com.qelva.naje

import kotlinx.coroutines.runBlocking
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
 * dec3-fix/android-MainActivity-151: pure-logic coverage for the 11 findings.
 * Robolectric (like the other suites here) so android.net.Uri works on the JVM.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivity151Test {

    // #4 — release builds ignore launch extras, debug previews keep them.
    @Test fun startArgsBlankInRelease() {
        val a = resolveStartArgs(false, "bot", "build", "hi", true, "image")
        assertEquals(StartArgs(), a)
    }

    @Test fun startArgsKeptInPreview() {
        val a = resolveStartArgs(true, "bot", "build", "hi", true, "image")
        assertEquals("bot", a.screen)
        assertEquals("build", a.studio)
        assertEquals("hi", a.draft)
        assertEquals(true, a.dark)
        assertEquals("image", a.chatType)
    }

    // #6 — null-safe history ids + dedupe.
    @Test fun historyDocIdFallbacks() {
        assertEquals("a1", historyDocId(JSONObject().put("_id", "a1")))
        assertEquals("b2", historyDocId(JSONObject().put("id", "b2")))
        assertEquals("a1", historyDocId(JSONObject().put("_id", "a1").put("id", "b2")))
        assertNull(historyDocId(JSONObject().put("title", "no id")))
        assertNull(historyDocId(JSONObject()))
    }

    @Test fun mergeHistoryRowsDedupesAndSorts() {
        val remote = listOf(Triple("r1", "R1", 30L), Triple("dup", "remote", 20L))
        val local = listOf(Triple("dup", "local", 10L), Triple("l1", "L1", 40L))
        val merged = mergeHistoryRows(remote, local)
        assertEquals(listOf("l1", "r1", "dup"), merged.map { it.first })
        // Remote row wins the dedupe, local-only rows survive.
        assertEquals("remote", merged.first { it.first == "dup" }.second)
    }

    // #10 — gift codes are not forced into XXXX-XXXX.
    @Test fun redeemCodeKeepsLongCodes() {
        assertEquals("ABCD-1234-EFGH-5678", normalizeRedeemCode("abcd-1234-efgh-5678"))
        assertEquals("ABCDEFGHIJKL", normalizeRedeemCode("abcdefghijkl"))
        assertEquals("AB12", normalizeRedeemCode("  ab12  "))
        assertEquals("AB12CD34", normalizeRedeemCode("ab!@12 cd34"))
        assertEquals(32, normalizeRedeemCode("a".repeat(40)).length)
        assertEquals("", normalizeRedeemCode("---"))
    }

    // #11 — onboarding age floor.
    @Test fun onboardingAgeFloor() {
        assertFalse(isOnboardingAgeValid(null))
        assertFalse(isOnboardingAgeValid(1))
        assertFalse(isOnboardingAgeValid(12))
        assertTrue(isOnboardingAgeValid(13))
        assertTrue(isOnboardingAgeValid(30))
        assertTrue(isOnboardingAgeValid(120))
        assertFalse(isOnboardingAgeValid(121))
    }

    // #9 — immutable notification rows.
    @Test fun notifItemsMapAndSort() {
        val docs = listOf(
            JSONObject().put("_id", "old").put("title", "O").put("read", true).put("createdAt", 100L),
            JSONObject().put("id", "new").put("title", "N").put("message", "m").put("time", 200L)
                .put("approvalId", "apr1").put("botId", "b7").put("link", "naje://chat?chat=c1"),
        )
        val items = notifItemsOf(docs)
        assertEquals(listOf("new", "old"), items.map { it.id })
        val n = items.first()
        assertEquals("apr1", n.approvalId)
        assertEquals("b7", n.botId)
        assertEquals("naje://chat?chat=c1", n.link)
        assertFalse(n.read)
    }

    @Test fun notifReadFlipsAreNewValues() {
        val items = listOf(NotifItem("a", "t", "m", false, 1L, "", null, ""), NotifItem("b", "t", "m", true, 2L, "", null, ""))
        val flipped = markNotifRead(items, "a")
        assertTrue(flipped.first { it.id == "a" }.read)
        // The pre-flip list is untouched (Compose diffing sees a real change).
        assertFalse(items.first { it.id == "a" }.read)
        // No-op keeps the same reference: already-read / unknown / blank ids.
        assertTrue(markNotifRead(items, "b") === items)
        assertTrue(markNotifRead(items, "zzz") === items)
        assertTrue(markNotifRead(items, "") === items)
        val all = markAllNotifRead(items)
        assertTrue(all.all { it.read })
        assertTrue(markAllNotifRead(all) === all)
    }

    // #5 — deep links never throw, studios sync with resolveStudio, plain chats default to text.
    @Test fun resolveChatRejectsNonHierarchical() = runBlocking {
        assertNull(DeepLink.resolveChat("mailto:someone@example.com"))
        assertNull(DeepLink.resolveChat("this is not a link (chat=1)"))
    }

    @Test fun resolveChatMapsStudiosAndDefaultsText() = runBlocking {
        assertEquals("abc" to "learn", DeepLink.resolveChat("/learn?chat=abc"))
        assertEquals("abc" to "brand", DeepLink.resolveChat("https://naje-ai.qelvaai.com/brand?chat=abc"))
        assertEquals("b1" to "brand", DeepLink.resolveChat("naje://brand?chat=b1"))
        // Pathless chat links open the plain text chat, not the agent studio.
        assertEquals("c9" to "text", DeepLink.resolveChat("naje://chat?chat=c9"))
        assertEquals("" to "build", DeepLink.resolveChat("https://naje-ai.qelvaai.com/build"))
    }

    @Test fun studioFromPathCoversResolveStudio() {
        assertEquals("learn", DeepLink.studioFromPath("/learn"))
        assertEquals("brand", DeepLink.studioFromPath("naje-brand"))
        assertEquals("ident", DeepLink.studioFromPath("/motion"))
        assertNull(DeepLink.studioFromPath("/chat"))
    }
}
