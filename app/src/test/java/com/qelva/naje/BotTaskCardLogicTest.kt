package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BotTaskCardLogicTest {

    private fun approvalEvent(
        approvalId: String,
        approval: BotApprovalRequest? = null,
    ) = BotEvent.ApprovalNeeded(
        eventId = "e1",
        botId = "b",
        taskId = "t",
        timestampMs = 1L,
        approvalId = approvalId,
        toolName = "shell",
        action = "احذف الملف المؤقت",
        reasonAr = "بانتظار التأكيد",
        approval = approval,
    )

    @Test
    fun blankApprovalIdYieldsNoActionableApproval() {
        // The old code fabricated "apr_<millis>" here: deciding on it always 404d.
        assertNull(actionableApproval(approvalEvent(approvalId = "")))
        assertNull(actionableApproval(approvalEvent(approvalId = "   ")))
    }

    @Test
    fun realApprovalIdBuildsActionableRequest() {
        val req = actionableApproval(approvalEvent(approvalId = "apr_9"))
        assertNotNull(req)
        assertEquals("apr_9", req!!.id)
        assertEquals("b", req.botId)
        assertEquals("t", req.taskId)
        assertEquals("shell", req.toolName)
    }

    @Test
    fun parsedServerApprovalPassesThroughUnchanged() {
        val server = BotApprovalRequest(id = "srv_1", botId = "b", taskId = "t")
        assertEquals("srv_1", actionableApproval(approvalEvent(approvalId = "", approval = server))?.id)
    }

    @Test
    fun comingSoonBecomesLocalBannerPreservingServerCopy() {
        val banner = comingSoonBanner(BotApiResult.ComingSoon("ميزة قريباً", "Soon"))
        assertEquals("endpoint_missing", banner.code)
        assertEquals("ميزة قريباً", banner.messageAr)
        assertEquals("Soon", banner.messageEn)
    }

    @Test
    fun comingSoonBannerFallsBackWhenMessagesBlank() {
        val banner = comingSoonBanner(BotApiResult.ComingSoon())
        assertTrue(banner.messageAr.isNotBlank())
        assertTrue(banner.messageEn.isNotBlank())
    }

    @Test
    fun sanitizeFilterGuardsDisplaySites() {
        // The UI now funnels currentStep / titles / step titles through this filter.
        assertTrue(!sanitizeBotCopy("الحالة عبر Gemini الآن").contains("Gemini", ignoreCase = true))
        assertTrue(!sanitizeBotCopy("DeepSeek أنهى الخطوة").contains("DeepSeek", ignoreCase = true))
    }
}
