package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dec3-fix/android-Skills-84 [1]: discoverSkills payloads must never crash the sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SkillsParseTest {
    @Test fun emptyArrayParsesToEmpty() {
        assertTrue(parseDiscoveredSkills(JSONArray()).isEmpty())
    }

    @Test fun keepsOnlyJsonObjects() {
        val a = JSONArray()
            .put(JSONObject().put("skill", JSONObject().put("id", "a")))
            .put("a string entry")
            .put(JSONObject.NULL)
            .put(42)
            .put(JSONArray())
            .put(JSONObject().put("skill", JSONObject().put("id", "b")))
        val out = parseDiscoveredSkills(a)
        assertEquals(2, out.size)
        assertEquals("a", out[0].optJSONObject("skill")?.optString("id"))
        assertEquals("b", out[1].optJSONObject("skill")?.optString("id"))
    }

    @Test fun doesNotThrowOnMalformedEntries() {
        // A raw non-object root element used to crash SkillsSheet via getJSONObject outside runCatching.
        val a = JSONArray().put(JSONObject.NULL).put("x").put(1.5)
        runCatching { parseDiscoveredSkills(a) }.getOrThrow()
        assertTrue(parseDiscoveredSkills(a).isEmpty())
    }
}
