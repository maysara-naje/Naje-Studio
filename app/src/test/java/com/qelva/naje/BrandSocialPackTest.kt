package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BrandSocialPackTest {

    @Test
    fun jobKitIdParsingTreatsBlankAndNullStringAsAbsent() {
        assertEquals("bk_1", socialPackJobKitId(JSONObject().put("kit_id", "bk_1")))
        assertNull(socialPackJobKitId(JSONObject()))
        assertNull(socialPackJobKitId(JSONObject().put("kit_id", "")))
        assertNull(socialPackJobKitId(JSONObject().put("kit_id", "null")))
    }

    @Test
    fun packResolutionFallsBackToChipKitOnlyWhenJobHasNoKit() {
        val chip = brandKitPreviewSamples().first()
        val resolved = kotlinx.coroutines.runBlocking {
            resolveSocialPackKit(JSONObject().put("id", "job_1"), chip)
        }
        assertSame(chip, resolved)
    }
}
