package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomizationSettingsTest {

    @Test fun defaultsWhenServerRecordMissing() {
        val c = parseNajeCustomization(null)
        assertTrue(c.memoryEnabled)
        assertEquals(AssistantPersonality(), c.personality)
    }

    @Test fun parsesServerRecordAndClampsLevels() {
        val c = parseNajeCustomization(
            JSONObject(
                """{"customization":{"memoryEnabled":false,"personality":{
                    "style":"concise","tone":"playful","warmth":140,"enthusiasm":-3,
                    "headings":90,"emoji":0,"custom":"ناديني أبو عمر"}}}""",
            ),
        )
        assertFalse(c.memoryEnabled)
        assertEquals("concise", c.personality.style)
        assertEquals("playful", c.personality.tone)
        assertEquals(100, c.personality.warmth)
        assertEquals(0, c.personality.enthusiasm)
        assertEquals(90, c.personality.headings)
        assertEquals(0, c.personality.emoji)
        assertEquals("ناديني أبو عمر", c.personality.custom)
    }

    @Test fun unknownStyleAndToneFallBack() {
        val c = parseNajeCustomization(
            JSONObject("""{"customization":{"personality":{"style":"wild","tone":"loud"}}}"""),
        )
        assertEquals("balanced", c.personality.style)
        assertEquals("warm", c.personality.tone)
    }

    @Test fun personalityPayloadRoundTrips() {
        val p = AssistantPersonality("detailed", "formal", 70, 60, 80, 10, "رد بالعربية")
        val parsed = parseNajeCustomization(
            JSONObject().put("customization", JSONObject().put("personality", personalityPayload(p))),
        )
        assertEquals(p, parsed.personality)
    }

    @Test fun memoryItemsParseAndLegacyIsReadOnly() {
        val items = parseNajeMemoryItems(
            JSONObject(
                """{"items":[
                    {"id":"mem_1","text":"اسمي عمر","type":"profile"},
                    {"id":"legacy_2","text":"درس سابق","type":"behavior"},
                    {"id":"mem_3","text":"  ","type":"profile"}
                ]}""",
            ),
        )
        assertEquals(2, items.size)
        assertFalse(items[0].readOnly)
        assertTrue(items[1].readOnly)
    }

    @Test fun newUserPlanIsNajeFree() {
        assertEquals("Naje Free", currentPlanName(null))
        assertEquals("Naje Free", currentPlanName(JSONObject("""{"subscriptions":[]}""")))
        assertEquals(
            "Naje Free",
            currentPlanName(JSONObject("""{"subscriptions":[{"plan":"core","active":false}]}""")),
        )
    }

    @Test fun activePlanNameIsRealPlan() {
        assertEquals(
            "Naje Core",
            currentPlanName(JSONObject("""{"subscriptions":[{"plan":"core","active":true}]}""")),
        )
        assertEquals(
            "Naje Ultra",
            currentPlanName(
                JSONObject(
                    """{"subscriptions":[{"plan":"lite","active":false},{"plan":"ultra","active":true}]}""",
                ),
            ),
        )
    }
}
