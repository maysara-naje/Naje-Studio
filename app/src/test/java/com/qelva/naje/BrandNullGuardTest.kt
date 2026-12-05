package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Guards against `JSONObject.optString` stringifying JSON null to the literal "null". */
@RunWith(RobolectricTestRunner::class)
class BrandNullGuardTest {

    @Test
    fun brandStrRejectsJsonNullBlankAndObjects() {
        val o = JSONObject("""{"a":null,"b":"","c":"null","d":"  x  ","e":{"text":"y"}}""")
        assertEquals("", brandStr(o, "a"))
        assertEquals("", brandStr(o, "b"))
        assertEquals("", brandStr(o, "c"))
        assertEquals("x", brandStr(o, "d"))
        assertEquals("", brandStr(o, "e"))
        assertEquals("", brandStr(o, "missing"))
        assertEquals("", brandStr(null, "a"))
        assertEquals("x", bmStr(o, "missing", "d"))
    }

    @Test
    fun brandKitIdOkRejectsNullLiteral() {
        assertTrue(brandKitIdOk("kit_123-ABC"))
        assertFalse(brandKitIdOk("null"))
        assertFalse(brandKitIdOk("NULL"))
        assertFalse(brandKitIdOk(""))
    }

    @Test
    fun parseBrandKitFallsBackWhenHexAndFamilyAreJsonNull() {
        val kit = parseBrandKit(
            JSONObject(
                """
                {
                  "id": "k1",
                  "name": "طقم",
                  "palette": [{"hex": null, "color": "#112233", "name": "داكن"}],
                  "fonts": [{"family": null, "name": "Cairo"}]
                }
                """.trimIndent(),
            ),
        )
        assertNotNull(kit)
        assertEquals("#112233", kit!!.swatches.firstOrNull()?.hex)
        assertEquals("Cairo", kit.fonts.firstOrNull()?.family)
    }

    @Test
    fun parseBrandKitReadsObjectIdentityName() {
        val kit = parseBrandKit(
            JSONObject("""{"id":"k2","name":null,"identity":{"name":{"text":"هوية"}}}"""),
        )
        assertNotNull(kit)
        assertEquals("هوية", kit!!.name)
    }

    @Test
    fun revealRowRejectsJsonNullKitId() {
        assertFalse(brandMotionJobCanReveal(JSONObject("""{"id":"j1","status":"done","kind":"logo","kit_id":null}""")))
        assertFalse(brandMotionJobCanReveal(JSONObject("""{"id":null,"status":"done","kind":"logo","kit_id":"k1"}""")))
        assertFalse(brandMotionJobCanReveal(JSONObject("""{"id":"j1","status":null,"kind":"logo","kit_id":"k1"}""")))
        assertTrue(brandMotionJobCanReveal(JSONObject("""{"id":"j1","status":"done","kind":"logo","kit_id":"k1"}""")))
    }

    @Test
    fun motionVideoFileFallsBackOnJsonNullMimeAndName() {
        val v = brandMotionVideoFile(
            JSONObject("""{"id":"f1","mime_type":null,"mime":"video/mp4","name":null,"url":"https://cdn.example/v.mp4"}"""),
        )
        assertNotNull(v)
        assertEquals("f1", v!!.id)
        assertEquals("video.mp4", v.name)
        assertNull(brandMotionVideoFile(JSONObject("""{"id":null,"mime_type":"video/mp4","name":"v.mp4"}""")))
    }

    @Test
    fun motionUrlSkipsJsonNullValues() {
        assertNull(brandMotionUrl(JSONObject("""{"video_url":null}"""), "video_url"))
        assertEquals(
            "https://cdn.example/a.mp4",
            brandMotionUrl(JSONObject("""{"video_url":null,"mp4_url":"https://cdn.example/a.mp4"}"""), "video_url", "mp4_url"),
        )
    }

    @Test
    fun checkResultIgnoresJsonNullIdAndCode() {
        val res = parseBrandCheck(
            JSONObject(
                """
                {
                  "id": null,
                  "issues": [{"code": null, "severity": "warn", "message_ar": "ملاحظة"}]
                }
                """.trimIndent(),
            ),
        )
        assertEquals("", res.id)
        assertEquals("", res.issues.firstOrNull()?.code)
        assertEquals("ملاحظة", res.issues.firstOrNull()?.messageAr)
    }
}
