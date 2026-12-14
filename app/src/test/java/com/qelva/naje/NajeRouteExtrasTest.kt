package com.qelva.naje

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NajeRouteExtrasTest {
    @Test fun routeCardsSurviveJsonRoundTripAndLegacyRestoresUnchanged() {
        val cards = listOf(
            NajeRouteCard(type = "naje_build", prefill = "بدي موقع لعيادة أسنان", id = "card_rt1_0"),
            NajeRouteCard(type = "naje_brand", prefill = "لوغو لمحل قهوة", id = "card_rt1_1"),
        )
        val encoded = routeCardsToJson(cards)
        val restored = routeCardsFromJson(encoded)
        assertEquals(cards, restored)

        // Legacy message JSON with no routeCards restores empty cleanly.
        val legacyMsg = JSONObject().put("role", "assistant").put("content", "مرحباً بك!")
        assertTrue(routeCardsFromJson(legacyMsg.optJSONArray("routeCards")).isEmpty())

        // Unknown card types in stored JSON are ignored without failing.
        val withUnknown = JSONArray()
            .put(JSONObject().put("type", "future_card").put("prefill", "x"))
            .put(JSONObject().put("id", "c1").put("type", "naje_brand").put("prefill", "ok"))
        val filtered = routeCardsFromJson(withUnknown)
        assertEquals(1, filtered.size)
        assertEquals("naje_brand", filtered[0].type)
    }

    @Test fun routeTurnInfoSurvivesJsonRoundTripAndLegacyIsNull() {
        val route = NajeRoute(
            v = 1, turnId = "rt_save", intent = "image", confidence = 0.91,
            source = "router", handoff = true, needsSearch = false, thinking = null,
            asksCapabilities = false,
            image = RouteImage("generate", "ultra", "4K", "16:9", false, 1),
            video = null, voice = null, file = null, cards = emptyList(),
        )
        val info = RouteTurnInfo(route = route, prompt = "sunset over sea")
        val json = routeTurnInfoToJson(info)
        val restored = routeTurnInfoFromJson(json)
        assertEquals(info.prompt, restored?.prompt)
        assertEquals(info.route.image, restored?.route?.image)
        assertEquals("Imagine Ultra · 4K · 16:9", restored?.route?.paramsChipText(en = true))
        assertNull(routeTurnInfoFromJson(null))
        assertNull(routeTurnInfoFromJson(JSONObject()))
    }

    @Test fun chatCachePreservesRouteCardsAndLoadsLegacyThreadsWithoutRcKey() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ChatCache.clear(ctx)

        val cards = listOf(NajeRouteCard("naje_build", "build a portfolio", "card_1"))
        val msgs = listOf(
            Msg("user", "بتعمل مواقع؟"),
            Msg("assistant", "أكيد، ناجي بيلد بيبني مواقع وتطبيقات كاملة.", routeCards = cards),
        )
        ChatCache.putThread(ctx, "chat_router_1", "text", "بتعمل مواقع؟", msgs)
        val restored = ChatCache.thread(ctx, "chat_router_1")
        assertEquals(2, restored.size)
        assertTrue(restored[0].routeCards.isEmpty())
        assertEquals(cards, restored[1].routeCards)

        // Legacy thread saved by an older app version (no "rc" key at all) restores unchanged.
        val legacyJson = JSONArray()
            .put(JSONObject().put("r", "user").put("t", "مرحبا").put("k", "user").put("m", JSONArray()))
            .put(JSONObject().put("r", "assistant").put("t", "أهلاً!").put("k", "reply").put("m", JSONArray()))
        ctx.getSharedPreferences("naje_threads", Context.MODE_PRIVATE)
            .edit().putString("m_legacy_1", legacyJson.toString()).apply()
        val legacyRestored = ChatCache.thread(ctx, "legacy_1")
        assertEquals(2, legacyRestored.size)
        assertEquals("أهلاً!", legacyRestored[1].text)
        assertTrue(legacyRestored[1].routeCards.isEmpty())
    }

    @Test fun msgExtrasStoreStoresRouteCardsAndTurnInfo() {
        val msgId = 987_654_321L
        val cards = listOf(NajeRouteCard("naje_brand", "logo for bakery", "c_brand"))
        MsgExtrasStore.setRouteCards(msgId, cards)
        assertEquals(cards, MsgExtrasStore.routeCards(msgId))

        val route = NajeRoute(
            v = 1, turnId = "rt_ex", intent = "video", confidence = 0.88,
            source = "router", handoff = true, needsSearch = false, thinking = null,
            asksCapabilities = false, image = null,
            video = RouteVideo("pro", 10, "1080p", "16:9"),
            voice = null, file = null, cards = emptyList(),
        )
        val info = RouteTurnInfo(route, "waves at sunset")
        MsgExtrasStore.setRouteInfo(msgId, info)
        assertEquals(info, MsgExtrasStore.routeInfo(msgId))
    }
}
