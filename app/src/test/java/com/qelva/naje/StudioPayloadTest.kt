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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StudioPayloadTest {
    private fun opt(id: String, labelAr: String, labelEn: String) =
        JSONObject().put("id", id).put("labelAr", labelAr).put("labelEn", labelEn)

    private fun field(id: String, type: String, vararg options: JSONObject) =
        JSONObject().put("id", id).put("type", type).put("labelAr", id).put("labelEn", id)
            .put("options", JSONArray(options.toList()))

    @Test fun radioLabelResolvesToOptionIdAndCanvas() {
        val sizes = field(
            "designSizes", "radio",
            opt("square", "مربع (1080×1080)", "Square (1080x1080)"),
            opt("portrait", "طولي (1080×1350)", "Portrait (1080x1350)"),
            opt("story", "ستوري/ريلز (1080×1920)", "Story/Reel (1080x1920)"),
        )
        val colors = JSONObject().put("id", "identityColors").put("type", "text").put("labelAr", "ألوان الهوية").put("labelEn", "Identity Colors")
        val o = buildStudioPayload(
            mode = "identity", entityType = "company", lang = "ar",
            prompt = "مقاس التصميم: طولي (1080×1350)", modelTier = "standard",
            logoFormat = "default", identityFormat = "social_post", logoName = "سُمّاق",
            traits = emptyList(), otherTrait = "",
            fieldsConfig = JSONArray().put(sizes).put(colors),
            values = mapOf("designSizes" to "طولي (1080×1350)", "identityColors" to "#1A1A1A, #C4A574"),
            labelOf = { if (it.has("labelAr")) it.optString("labelAr") else it.optString("id") },
            images = listOf("shoe-front.jpg" to "product"),
        )
        assertEquals(1, o.getInt("v"))
        assertEquals("creatively", o.getString("source"))
        assertEquals("identity", o.getString("mode"))
        assertEquals("social_post", o.getString("identity_format"))
        assertEquals("portrait", o.getString("size"))
        assertEquals("4:5", o.getString("aspect"))
        assertEquals(1080, o.getInt("width"))
        assertEquals(1350, o.getInt("height"))
        assertEquals("portrait", o.getJSONObject("field_ids").getString("designSizes"))
        assertEquals("طولي (1080×1350)", o.getJSONObject("fields").getString("designSizes"))
        assertEquals("#1A1A1A, #C4A574", o.getJSONObject("colors").getString("identity"))
        assertEquals("product", o.getJSONArray("images").getJSONObject(0).getString("role"))
        assertEquals("shoe-front.jpg", o.getJSONArray("images").getJSONObject(0).getString("name"))
        assertFalse(o.has("logo_format"))
    }

    @Test fun multiSelectListsBecomeArraysInColorsAndSize() {
        val colors = JSONObject().put("id", "preferredColors").put("type", "multi").put("labelAr", "الألوان").put("labelEn", "Colors")
            .put("options", JSONArray(listOf(opt("red", "أحمر", "Red"), opt("blue", "أزرق", "Blue"))))
        val sizes = field(
            "designSizes", "multi",
            opt("square", "مربع (1080×1080)", "Square (1080x1080)"),
            opt("story", "ستوري/ريلز (1080×1920)", "Story/Reel (1080x1920)"),
        )
        val o = buildStudioPayload(
            mode = "identity", entityType = "company", lang = "ar",
            prompt = "p", modelTier = "standard",
            logoFormat = "default", identityFormat = "social_post", logoName = "",
            traits = emptyList(), otherTrait = "",
            fieldsConfig = JSONArray().put(colors).put(sizes),
            values = mapOf("preferredColors" to listOf("Red", "Blue"), "designSizes" to listOf("مربع (1080×1080)")),
            labelOf = { if (it.has("labelAr")) it.optString("labelAr") else it.optString("id") },
            images = emptyList(),
        )
        val preferred = o.getJSONObject("colors").getJSONArray("preferred")
        assertEquals(2, preferred.length())
        assertEquals("red", preferred.getString(0))
        assertEquals("blue", preferred.getString(1))
        assertEquals("square", o.getString("size"))
        assertEquals("1:1", o.getString("aspect"))
        assertEquals(1080, o.getInt("width"))
        assertEquals(1080, o.getInt("height"))
        val ids = o.getJSONObject("field_ids")
        assertEquals("square", ids.getJSONArray("designSizes").getString(0))
    }

    @Test fun jsonArrayNumberAndBooleanValuesAreKept() {
        val colors = JSONObject().put("id", "preferredColors").put("type", "multi").put("labelAr", "الألوان").put("labelEn", "Colors")
            .put("options", JSONArray(listOf(opt("red", "أحمر", "Red"))))
        val copies = JSONObject().put("id", "copies").put("type", "number").put("labelAr", "العدد").put("labelEn", "Count")
        val flag = JSONObject().put("id", "flag").put("type", "bool").put("labelAr", "علم").put("labelEn", "Flag")
        val forbidden = JSONObject().put("id", "forbiddenColors").put("type", "multi").put("labelAr", "ممنوع").put("labelEn", "Forbidden")
        val o = buildStudioPayload(
            mode = "identity", entityType = "company", lang = "ar",
            prompt = "p", modelTier = "standard",
            logoFormat = "default", identityFormat = "social_post", logoName = "",
            traits = emptyList(), otherTrait = "",
            fieldsConfig = JSONArray().put(colors).put(copies).put(flag).put(forbidden),
            values = mapOf(
                "preferredColors" to JSONArray(listOf("red")),
                "copies" to 3,
                "flag" to true,
                "forbiddenColors" to JSONArray(),
            ),
            labelOf = { if (it.has("labelAr")) it.optString("labelAr") else it.optString("id") },
            images = emptyList(),
        )
        assertEquals("red", o.getJSONObject("colors").getJSONArray("preferred").getString(0))
        assertFalse(o.getJSONObject("colors").has("forbidden"))
        assertEquals(3, o.getJSONObject("fields").getInt("copies"))
        assertEquals("3", o.getJSONObject("field_ids").get("copies").toString())
        assertEquals(true, o.getJSONObject("fields").getBoolean("flag"))
        assertEquals("true", o.getJSONObject("field_ids").get("flag").toString())
        assertEquals(3, o.getJSONArray("field_labels").length())
    }

    @Test fun nonObjectConfigEntriesAreSkipped() {
        val sizes = field(
            "designSizes", "radio",
            opt("square", "مربع (1080×1080)", "Square (1080x1080)"),
        )
        val cfg = JSONArray().put("oops").put(42).put(JSONObject.NULL).put(sizes)
        val o = buildStudioPayload(
            mode = "identity", entityType = "company", lang = "ar",
            prompt = "p", modelTier = "standard",
            logoFormat = "default", identityFormat = "social_post", logoName = "",
            traits = emptyList(), otherTrait = "",
            fieldsConfig = cfg,
            values = mapOf("designSizes" to "Square (1080x1080)"),
            labelOf = { if (it.has("labelAr")) it.optString("labelAr") else it.optString("id") },
            images = emptyList(),
        )
        assertEquals("square", o.getString("size"))
        assertEquals("1:1", o.getString("aspect"))
        assertEquals(1, o.getJSONArray("field_labels").length())
    }

    @Test fun logoDefaultCanvasAndTraits() {
        val o = buildStudioPayload(
            mode = "logo", entityType = "company", lang = "ar", prompt = "Logo Name: سُمّاق",
            modelTier = "lite", logoFormat = "default", identityFormat = "social_post",
            logoName = "سُمّاق", traits = listOf("بسيط", "دافئ"), otherTrait = "خط نسخي",
            fieldsConfig = null, values = emptyMap(), labelOf = { it.optString("id") },
            images = emptyList(),
        )
        assertEquals("logo", o.getString("mode"))
        assertEquals("default", o.getString("logo_format"))
        assertEquals("1:1", o.getString("aspect"))
        assertEquals(1024, o.getInt("width"))
        assertEquals(2, o.getJSONArray("traits").length())
        assertEquals("خط نسخي", o.getString("other_trait"))
        assertEquals(0, o.getJSONArray("images").length())
        assertFalse(o.has("identity_format"))
    }

    @Test fun unknownFormatOmitsCanvas() {
        val o = buildStudioPayload(
            mode = "brand_kit", entityType = "company", lang = "en", prompt = "Kit",
            modelTier = "pro", logoFormat = "default", identityFormat = "brand_kit",
            logoName = "", traits = emptyList(), otherTrait = "",
            fieldsConfig = null, values = emptyMap(), labelOf = { it.optString("id") },
            images = emptyList(),
        )
        assertEquals("brand_kit", o.getString("identity_format"))
        assertFalse(o.has("aspect"))
        assertFalse(o.has("width"))
        assertTrue(o.has("field_ids"))
    }
}
