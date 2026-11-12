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
