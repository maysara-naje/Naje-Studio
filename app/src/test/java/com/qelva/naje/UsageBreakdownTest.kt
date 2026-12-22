package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageBreakdownTest {
    @Test fun categoryMappingOrder() {
        assertEquals(UsageCategory.BRAND, usageCategoryOf("brand_image"))
        assertEquals(UsageCategory.ASSISTANT, usageCategoryOf("bot_chat"))
        assertEquals(UsageCategory.BUILD, usageCategoryOf("build"))
        assertEquals(UsageCategory.VIDEO, usageCategoryOf("video_clip"))
        assertEquals(UsageCategory.IMAGE, usageCategoryOf("image"))
        assertEquals(UsageCategory.VOICE, usageCategoryOf("tts"))
        assertEquals(UsageCategory.CHAT, usageCategoryOf("chat"))
        assertEquals(UsageCategory.OTHER, usageCategoryOf("developer"))
        assertEquals(UsageCategory.OTHER, usageCategoryOf("computer"))
    }

    @Test fun foldsAndSorts() {
        val cats = usageCategories(
            listOf(
                FeatureUse("chat", "", 10.0, 2),
                FeatureUse("text", "", 5.0, 1),
                FeatureUse("image", "", 30.0, 3),
                FeatureUse("video", "", 0.0, 0),
            ),
        )
        assertEquals(2, cats.size)
        assertEquals(UsageCategory.IMAGE, cats[0].category)
        assertEquals(15.0, cats[1].points, 0.001)
        assertEquals(3, cats[1].jobs)
    }
}
