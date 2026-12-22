package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AssistantPersonalityTest {
    @Test fun roundTripPreservesCustomInstructions() {
        val p = AssistantPersonality(
            style = "concise", tone = "playful", warmth = 80, enthusiasm = 30,
            headings = 90, emoji = 5, custom = "Always answer in Arabic.",
        )
        val composed = composeAssistantInstructions(p)
        assertEquals(p, parseAssistantPersonality(composed))
    }

    @Test fun plainInstructionsAreCustomOnly() {
        val parsed = parseAssistantPersonality("Be brief.")
        assertEquals("Be brief.", parsed.custom)
        assertEquals("balanced", parsed.style)
    }

    @Test fun questionCardParsesChoices() {
        val card = parseAssistantCard(
            JSONObject(
                """{"type":"question","title":"Which one?","choices":["A",{"label":"B"}]}""",
            ),
        )
        assertNotNull(card)
        assertEquals(AssistantCardKind.QUESTION, card!!.kind)
        assertEquals(listOf("A", "B"), card.choices)
    }

    @Test fun questionCardWithoutChoicesDropped() {
        assertNull(parseAssistantCard(JSONObject("""{"type":"question","title":"?"}""")))
    }

    @Test fun connectorCardParses() {
        val card = parseAssistantCard(
            JSONObject("""{"type":"connector","title":"Link it","connectorId":"gmail"}"""),
        )
        assertNotNull(card)
        assertEquals(AssistantCardKind.CONNECTOR, card!!.kind)
        assertEquals("gmail", card.connectorId)
    }
}
