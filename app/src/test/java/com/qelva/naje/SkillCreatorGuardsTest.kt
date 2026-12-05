package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dec3 SkillCreator-180: guards for paid flows (findings 2, 3, 4, 7, 8). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SkillCreatorGuardsTest {

    @Test fun finiteDoubleFallsBackOnMissingOrNull() {
        val q = JSONObject().put("max_points", 2.1)
        assertEquals(2.1, q.optFiniteDouble("max_points"), 1e-9)
        assertEquals(0.0, q.optFiniteDouble("absent"), 1e-9)
        assertEquals(1.5, q.optFiniteDouble("absent", 1.5), 1e-9)
        val withNull = JSONObject().put("max_points", JSONObject.NULL)
        assertEquals(0.0, withNull.optFiniteDouble("max_points"), 1e-9)
        val nullObj: JSONObject? = null
        assertEquals(0.0, nullObj.optFiniteDouble("max_points"), 1e-9)
    }

    @Test fun maxPointsNeverNaNAndPutNeverThrows() {
        assertEquals(0.0, skillTestsMaxPoints(null), 1e-9)
        assertEquals(0.0, skillTestsMaxPoints(JSONObject()), 1e-9)
        assertEquals(0.0, skillTestsMaxPoints(JSONObject().put("max_points", JSONObject.NULL)), 1e-9)
        assertEquals(0.0, skillTestsMaxPoints(JSONObject().put("max_points", 0.0)), 1e-9)
        assertEquals(0.0, skillTestsMaxPoints(JSONObject().put("max_points", -3.0)), 1e-9)
        assertEquals(2.1, skillTestsMaxPoints(JSONObject().put("max_points", 2.1)), 1e-9)
        // The exact request body from SkcTests must never carry NaN (JSONException before).
        val body = JSONObject().put("max_points", skillTestsMaxPoints(JSONObject()))
        assertEquals(0.0, body.optDouble("max_points"), 1e-9)
    }

    @Test fun mergeEvalsKeepsSkillFieldsAndSurvivesTabSwitch() {
        val skill = JSONObject().put("id", "us_1").put("title", "t")
            .put("evals", JSONArray().put(JSONObject().put("id", "old")))
        val fresh = JSONArray().put(JSONObject().put("id", "late-delivery"))
        val merged = mergeSkillEvals(skill, fresh)
        assertEquals("us_1", merged.optString("id"))
        assertEquals("t", merged.optString("title"))
        assertEquals(1, merged.optJSONArray("evals")?.length())
        assertEquals("late-delivery", merged.optJSONArray("evals")?.optJSONObject(0)?.optString("id"))
        // Original snapshot untouched.
        assertEquals("old", skill.optJSONArray("evals")?.optJSONObject(0)?.optString("id"))
    }

    @Test fun mergeTriggerRoundTripsBestBlock() {
        val skill = JSONObject().put("id", "us_1")
        val trigger = JSONObject().put("changed", true)
            .put("best", JSONObject().put("description", "new desc"))
        val merged = mergeSkillTrigger(skill, trigger)
        val back = merged.optJSONObject("trigger")
        assertTrue(back?.has("best") == true)
        assertEquals("new desc", back?.optJSONObject("best")?.optString("description"))
    }

    @Test fun botSkillsToggleIsIdempotentAndCleansDupes() {
        assertEquals(listOf("b1", "s1"), nextBotSkills(listOf("b1"), "s1", true))
        assertEquals(listOf("s1"), nextBotSkills(listOf("s1"), "s1", true))
        assertEquals(listOf("b1"), nextBotSkills(listOf("b1", "s1"), "s1", false))
        assertEquals(listOf("b1"), nextBotSkills(listOf("b1", "s1", "s1"), "s1", false))
        assertEquals(listOf("b1", "bot9"), nextSkillBots(listOf("b1"), "bot9", true))
        assertEquals(listOf("b1", "bot9"), nextSkillBots(listOf("b1", "bot9"), "bot9", true))
        assertEquals(emptyList<String>(), nextSkillBots(listOf("bot9"), "bot9", false))
    }

    @Test fun quarantinedSkillCanDetachButNotAttach() {
        assertFalse(canToggleBotSkill(canActivate = false, currentlyOn = false))
        assertTrue(canToggleBotSkill(canActivate = false, currentlyOn = true))
        assertTrue(canToggleBotSkill(canActivate = true, currentlyOn = false))
        assertTrue(canToggleBotSkill(canActivate = true, currentlyOn = true))
    }

    @Test fun triggerAdoptPatchWritesBothWhenAndDescription() {
        val patch = triggerDescriptionPatch("new desc", "note")
        assertEquals("new desc", patch.optString("when"))
        assertEquals("new desc", patch.optString("description"))
        assertEquals("note", patch.optString("note"))
    }
}
