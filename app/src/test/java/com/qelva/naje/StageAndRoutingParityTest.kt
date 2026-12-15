package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Parity tests for issue #75:
 * - General/text chat tool resolution (UI requests stay inline as text, never launching detached Build job)
 * - Stage HTML fragment handling & size limit
 * - Stage ID stability
 * - Contextual status labels
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StageAndRoutingParityTest {

    @Test
    fun resolveChatTool_generalChat_mapsUiToText() {
        // In general/text chat with no attachment and no override, router suggesting "ui" must stay "text"
        val tool = resolveChatTool(type = "text", src = null, dTool = "ui", routeOverride = null)
        assertEquals("text", tool)

        val generalTool = resolveChatTool(type = "general", src = null, dTool = "ui", routeOverride = null)
        assertEquals("text", generalTool)

        val blankTool = resolveChatTool(type = "", src = null, dTool = "ui", routeOverride = null)
        assertEquals("text", blankTool)
    }

    @Test
    fun resolveChatTool_generalChat_preservesExplicitMediaTools() {
        // Image, video, document are allowed in text chat
        assertEquals("image", resolveChatTool("text", null, "image", null))
        assertEquals("video", resolveChatTool("text", null, "video", null))
        assertEquals("document", resolveChatTool("text", null, "document", null))
        // Voice is only allowed when routeOverride is present
        assertEquals("text", resolveChatTool("text", null, "voice", null))
        assertEquals("voice", resolveChatTool("text", null, "voice", "override"))
    }

    @Test
    fun resolveChatTool_generalChatWithRouteOverride_stillMapsUiToText() {
        // Even with route override, in general text chat with no media, ui must stay text
        val tool = resolveChatTool(type = "text", src = null, dTool = "ui", routeOverride = "override")
        assertEquals("text", tool)
    }

    @Test
    fun resolveChatTool_studioOrAttachment_preservesUi() {
        // Dedicated studio chat (e.g. type == "ui") allows ui tool
        val studioTool = resolveChatTool(type = "ui", src = null, dTool = "ui", routeOverride = null)
        assertEquals("ui", studioTool)

        // General chat with attachment (src != null) allows ui tool if in allowed list
        val attachmentTool = resolveChatTool(type = "text", src = "file.png", dTool = "ui", routeOverride = null)
        assertEquals("ui", attachmentTool)
    }

    @Test
    fun stageHtml_completeDocument_returnsExtractedHtml() {
        val raw = "<!DOCTYPE html><html><head><title>App</title></head><body><h1>Hi</h1></body></html>"
        val extracted = stageHtml(raw)
        assertNotNull(extracted)
        assertTrue(extracted!!.contains("<h1>Hi</h1>"))
        assertTrue(extracted.contains("</html>"))
    }

    @Test
    fun stageHtml_fragmentWithoutClosingTag_wrapsAndCloses() {
        val raw = "<!DOCTYPE html><html><head><title>Fragment</title></head><body><div>Content without closing html tag"
        val extracted = stageHtml(raw)
        assertNotNull(extracted)
        assertTrue(extracted!!.contains("Content without closing html tag"))
        assertTrue(extracted.contains("</html>"))
    }

    @Test
    fun stageHtml_bodyOnlyFragment_wrapsInDocumentStructure() {
        val raw = "<div class=\"widget\"><p>Interactive widget</p></div>"
        val extracted = stageHtml(raw)
        assertNotNull(extracted)
        assertTrue(extracted!!.contains("<!doctype html>", ignoreCase = true))
        assertTrue(extracted.contains("<meta charset=\"utf-8\">"))
        assertTrue(extracted.contains("Interactive widget"))
        assertTrue(extracted.endsWith("</body></html>"))
    }

    @Test
    fun stageHtml_over160Kb_returnsNull() {
        val largeContent = "a".repeat(170_000)
        val raw = "<div>$largeContent</div>"
        val extracted = stageHtml(raw)
        assertNull(extracted)
    }

    @Test
    fun stageId_isStableAndFormatted() {
        val raw1 = "<div>Test 1</div>"
        val raw2 = "<div>Test 2</div>"

        val id1a = StageRuntime.stageId(raw1)
        val id1b = StageRuntime.stageId(raw1)
        val id2 = StageRuntime.stageId(raw2)

        assertEquals(id1a, id1b)
        assertNotEquals(id1a, id2)
        assertTrue(id1a.startsWith("naje_stage_"))
        assertTrue(id1a.endsWith("_" + raw1.length))
    }

    @Test
    fun buildContextualStatusLabel_contextualKeywords() {
        // Calculator
        val calcEn = buildContextualStatusLabel("Make a mortgage calculator", "", en = true)
        val calcAr = buildContextualStatusLabel("اصنع حاسبة قروض", "", en = false)
        assertEquals("Preparing interactive calculator...", calcEn)
        assertEquals("جارٍ تجهيز الحاسبة التفاعلية...", calcAr)

        // Chart / Dashboard
        val chartEn = buildContextualStatusLabel("Show a sales dashboard with charts", "", en = true)
        val chartAr = buildContextualStatusLabel("لوحة بيانات ومخطط مبيعات", "", en = false)
        assertEquals("Preparing interactive chart...", chartEn)
        assertEquals("جارٍ تجهيز المخطط التفاعلي...", chartAr)

        // Game
        val gameEn = buildContextualStatusLabel("Create a tic tac toe game", "", en = true)
        val gameAr = buildContextualStatusLabel("لعبة تفاعلية ممتعة", "", en = false)
        assertEquals("Preparing interactive game...", gameEn)
        assertEquals("جارٍ تجهيز اللعبة التفاعلية...", gameAr)

        // Form
        val formEn = buildContextualStatusLabel("Create a survey form", "", en = true)
        val formAr = buildContextualStatusLabel("نموذج استبيان تفاعلي", "", en = false)
        assertEquals("Preparing interactive form...", formEn)
        assertEquals("جارٍ تجهيز النموذج التفاعلي...", formAr)

        // Fallback with custom prompt
        val customEn = buildContextualStatusLabel("My custom widget", "", en = true)
        val customAr = buildContextualStatusLabel("تطبيقي الخاص", "", en = false)
        assertEquals("Preparing interactive experience: My custom widget...", customEn)
        assertEquals("جارٍ تجهيز العرض التفاعلي: تطبيقي الخاص...", customAr)

        // Default with blank prompt
        val defEn = buildContextualStatusLabel("", "", en = true)
        val defAr = buildContextualStatusLabel("", "", en = false)
        assertEquals("Preparing interactive preview...", defEn)
        assertEquals("جارٍ تجهيز المعاينة التفاعلية...", defAr)
    }
}
