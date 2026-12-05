package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CreativeSupportTest {

    @Test
    fun billboardSizeMigratesTranslatedLabelsToStableIds() {
        assertEquals("wide_3x1", resolveBillboardGuideId(""))
        assertEquals("wide_3x1", resolveBillboardGuideId("wide_3x1"))
        assertEquals("std_2x1", resolveBillboardGuideId("لوحة واجهة متوسطة (2 متر × 1 متر)"))
        assertEquals("street_4x3", resolveBillboardGuideId("Large Street Billboard (4x3 meters)"))
        assertEquals("custom", resolveBillboardGuideId("Other Custom Dimensions"))
    }

    @Test
    fun galleryKeysStayUniqueWhenServerIdsCollide() {
        val a = creativelyGalleryItemKey("same", 0, "global")
        val b = creativelyGalleryItemKey("same", 1, "global")
        assertTrue(a != b)
        assertEquals("mine#2#d", creativelyGalleryItemKey("", 2, "mine"))
    }

    @Test
    fun magicActivationCodesAreStripped() {
        assertTrue(isMagicCreativeActivation("NAJE_AUTHENTICATED"))
        assertTrue(isMagicCreativeActivation("naje_authenticated"))
        assertEquals("", sanitizeCreativeActivationCode("NAJE_AUTHENTICATED"))
        assertEquals("NAJE-1234-PRO", sanitizeCreativeActivationCode("  NAJE-1234-PRO  "))
        val body = applyCreativeActivationCode(JSONObject().put("activationCode", "naje_authenticated"), "naje_authenticated")
        assertFalse(body.has("activationCode"))
        applyCreativeActivationCode(body, "NAJE-1")
        assertEquals("NAJE-1", body.getString("activationCode"))
    }

    @Test
    fun adminCodesParseFromArrayOrWrappedObject() {
        val wrapped = parseAdminCodeItems("""{"codes":[{"code":"NAJE-1","name":"Ada","limit":20,"usage":3,"features":"brand_kit"}]}""")
        assertEquals(1, wrapped.size)
        assertEquals("NAJE-1", wrapped[0].code)
        assertEquals(20, wrapped[0].limit)
        assertEquals(3, wrapped[0].usage)

        val rawArr = parseAdminCodeItems("""[{"id":"X","label":"Bob","maxUses":5,"used":1}]""")
        assertEquals("X", rawArr[0].code)
        assertEquals("Bob", rawArr[0].name)
        assertEquals(5, rawArr[0].limit)
        assertEquals(1, rawArr[0].usage)
    }

    @Test
    fun bulkCodesBodyMatchesServerContractAndSystemDataParsesRedeemRows() {
        assertEquals("AHMADABD", redeemCodePrefix("Ahmad Abdullah"))
        assertEquals("NAJE", redeemCodePrefix("أحمد عبد الله"))
        val body = bulkCodesCreateBody("Ahmad", 50, points = 25)
        assertEquals(1, body.getInt("count"))
        assertEquals(25, body.getInt("points"))
        assertEquals(50, body.getInt("maxUsage"))
        assertEquals("AHMAD", body.getString("prefix"))
        assertFalse(body.has("name"))
        assertFalse(body.has("features"))

        val fromSystem = parseAdminCodeItems(
            """{"ok":true,"codes":[{"id":"doc1","code":"NAJE-AB12","points":40,"used":false,"maxUsage":3,"usageCount":1,"batchId":"B_X"}]}""",
        )
        assertEquals(1, fromSystem.size)
        assertEquals("NAJE-AB12", fromSystem[0].code)
        assertEquals(3, fromSystem[0].limit)
        assertEquals(1, fromSystem[0].usage)
        assertEquals("B_X", fromSystem[0].name)
        assertEquals("points:40", fromSystem[0].features)
    }

    @Test
    fun backupWriteFailsWhenStreamIsNullAndReadCapsSize() {
        try {
            writeUtf8OrThrow(null, "[]")
            throw AssertionError("expected failure")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("output stream"))
        }
        val out = ByteArrayOutputStream()
        writeUtf8OrThrow(out, """[{"id":"s1"}]""")
        val arr = parseCreativeSessionsBackup(out.toByteArray())
        assertEquals(1, arr.length())
        assertEquals("s1", arr.getJSONObject(0).getString("id"))

        try {
            readCappedBytes(ByteArrayInputStream(ByteArray(32)), maxBytes = 8)
            throw AssertionError("expected too large")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("too large"))
        }

        try {
            parseCreativeSessionsBackup("[]".toByteArray())
            throw AssertionError("expected empty")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("empty"))
        }
    }

    @Test
    fun redeemMessageUsesServerPointsWhenPresent() {
        val withPts = messageForRedeemResult(JSONObject().put("addedPoints", 40), en = true)
        assertTrue(withPts.contains("40"))
        val ar = messageForRedeemResult(JSONObject().put("ok", true), en = false)
        assertTrue(ar.contains("تم قبول"))
    }
}
