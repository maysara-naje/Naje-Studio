package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Live 2–3 word activity pill: real task state → short Arabic/English label. */
class AssistantActivityPillTest {
    private fun task(
        id: String = "t",
        status: String = "running",
        steps: List<BotStep> = emptyList(),
        activeTool: String? = null,
        background: Boolean = false,
    ) = BotTask(id = id, goal = "g", status = status, steps = steps, activeTool = activeTool, backgroundAgent = background)

    private fun label(tasks: List<BotTask>, en: Boolean): String? {
        Lang.en = en
        return resolveAssistantActivityPill(tasks)?.label
    }

    @Test
    fun idleIsHidden() {
        assertNull(resolveAssistantActivityPill(emptyList()))
        assertNull(resolveAssistantActivityPill(listOf(task(status = "completed", steps = listOf(BotStep("web_search", ""))))))
        assertNull(resolveAssistantActivityPill(listOf(task(status = "cancelled"), task(status = "failed"))))
        assertNull(resolveAssistantActivityPill(listOf(task(status = "completed", background = true))))
    }

    @Test
    fun thinkingAndWrapping() {
        assertEquals("يفكر في طلبك", label(listOf(task()), false))
        assertEquals("Thinking now", label(listOf(task(id = "local_1")), true))
        assertEquals("يجهّز النتيجة الآن", label(listOf(task(steps = listOf(BotStep("web_search", "")))), false))
        assertEquals("Wrapping up", label(listOf(task(steps = listOf(BotStep("shell", "")))), true))
        assertEquals("بانتظار تأكيدك", label(listOf(task(status = "needs_permission")), false))
    }

    @Test
    fun activeTools() {
        assertEquals("يبحث في الويب", label(listOf(task(activeTool = "web_search")), false))
        assertEquals("Searching web", label(listOf(task(activeTool = "web_fetch")), true))
        assertEquals("يشغّل الكود الآن", label(listOf(task(activeTool = "run_sandbox_code")), false))
        assertEquals("Running code", label(listOf(task(activeTool = "python")), true))
        assertEquals("يتصفح الصفحة الآن", label(listOf(task(activeTool = "browser")), false))
        assertEquals("Browsing page", label(listOf(task(activeTool = "capture_screen")), true))
        assertEquals("يصمم لك الآن", label(listOf(task(activeTool = "studio_brand")), false))
        assertEquals("Creating now", label(listOf(task(activeTool = "studio_video")), true))
        assertEquals("يبني لك الآن", label(listOf(task(activeTool = "build_publish")), false))
        assertEquals("Researching now", label(listOf(task(activeTool = "deep_research")), true))
    }

    @Test
    fun backgroundAgents() {
        assertEquals("وكيل يعمل بالخلفية", label(listOf(task(id = "b1", background = true)), false))
        assertEquals("Agent working", label(listOf(task(id = "b1", background = true)), true))
        assertEquals("يبحث في الويب", label(listOf(task(id = "b1", background = true, activeTool = "web_search")), false))
        val two = listOf(task(id = "b1", background = true), task(id = "b2", background = true))
        assertEquals("٢ وكلاء يعملون", label(two, false))
        assertEquals("2 agents working", label(two, true))
        val three = two + task(id = "b3", background = true)
        assertEquals("3 agents working", label(three, true))
        assertEquals("يشغّل الكود الآن", label(listOf(task(activeTool = "run_sandbox_code")) + two, false))
    }

    @Test
    fun labelsAreTwoToThreeWordsWithoutVendorNames() {
        val vendors = Regex("gemini|google|vertex|openai|gpt|claude|anthropic|deepseek|grok|xai|firebase|helium|هيليوم|hydrogen|neon", RegexOption.IGNORE_CASE)
        for (l in allAssistantActivityPillLabels()) {
            val words = l.trim().split(Regex("\\s+")).size
            assertTrue("$l has $words words", words in 2..3)
            assertFalse("vendor in $l", vendors.containsMatchIn(l))
        }
    }

    @Test
    fun headerIsSymmetricalFloatingWithoutNewChat() {
        val header = File("src/main/java/com/qelva/naje/BotChatHeader.kt").readText()
        assertFalse(header.contains("EditNote"))
        assertFalse(header.contains("محادثة جديدة"))
        assertFalse(header.contains("صفحة جديدة"))
        assertFalse(header.contains(".background(W.canvas)\n"))
        assertTrue(header.contains("Brush.verticalGradient"))
        // The pill is no longer a composable named AssistantActivityPillView in the header:
        // the header takes `activity: AssistantActivityPill?` and Bots.kt resolves it.
        assertTrue(header.contains("activity: AssistantActivityPill?"))
        assertTrue(header.contains("Alignment.TopStart"))
        assertTrue(header.contains("Alignment.TopEnd"))
        assertFalse("no double-frame hull", header.contains("// Keel line under the hull"))
        val bots = File("src/main/java/com/qelva/naje/Bots.kt").readText()
        assertTrue(bots.contains("activity = resolveAssistantActivityPill(tasks)"))
    }
}
