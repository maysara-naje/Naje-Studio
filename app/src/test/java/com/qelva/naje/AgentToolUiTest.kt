package com.qelva.naje

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class AgentToolUiTest {

    @Test
    fun serverFlagsDefaultOffAndParseNestedBooleans() {
        AgentUiFlags.clear()
        assertFalse(AgentUiFlags.anyEnabled)

        AgentUiFlags.parse(
            JSONObject(
                """
                {
                  "applyPatch": true,
                  "execApprovals": false,
                  "features": { "sessionCompaction": true },
                  "agent": { "checkpoints": true, "planMode": "false" }
                }
                """.trimIndent(),
            ),
        )
        val flags = AgentUiFlags.snapshot()
        assertTrue(flags.applyPatch)
        assertFalse(flags.execApprovals)
        assertTrue(flags.sessionCompaction)
        assertTrue(flags.checkpoints)
        assertFalse(flags.planMode)
        assertTrue(flags.anyEnabled)

        AgentUiFlags.parse(JSONObject("""{"flags":{"plan_mode":true,"exec_approvals":true}}"""))
        assertTrue(AgentUiFlags.planMode)
        assertTrue(AgentUiFlags.execApprovals)

        AgentUiFlags.clear()
        assertFalse(AgentUiFlags.anyEnabled)
    }

    @Test
    fun toolRowStreamRunsThenCompletesAndParsesDiff() {
        val feed = AgentActivityFeed()
        feed.ingest(
            JSONObject(
                """{"type":"tool.call","callId":"c1","toolName":"apply_patch","status":"running","detail":"src/App.tsx"}""",
            ),
        )
        assertEquals(1, feed.rows.size)
        assertEquals(AgentToolStatus.RUNNING, feed.rows[0].status)
        assertEquals("تعديل ملف", feed.rows[0].title(en = false))

        feed.ingest(
            JSONObject(
                """
                {"type":"tool.result","callId":"c1","toolName":"apply_patch","ok":true,
                 "summary":"updated",
                 "diff":{"path":"src/App.tsx","unified":"--- a/src/App.tsx\n+++ b/src/App.tsx\n@@ -1,2 +1,3 @@\n-<h1>قديم</h1>\n+<h1>جديد</h1>\n+{/* تعليق عربي */}\n"}}
                """.trimIndent(),
            ),
        )
        assertEquals(1, feed.rows.size)
        assertEquals(AgentToolStatus.DONE, feed.rows[0].status)
        assertEquals(1, feed.diffs.size)
        assertEquals("src/App.tsx", feed.diffs[0].path)
        assertEquals(2, feed.diffs[0].additions)
        assertEquals(1, feed.diffs[0].deletions)
        assertTrue(feed.diffs[0].unified.contains("تعليق عربي"))
        assertTrue(feed.diffs[0].lines.any { it.kind == AgentDiffLineKind.ADDED })
        assertTrue(feed.diffs[0].lines.any { it.kind == AgentDiffLineKind.REMOVED })
    }

    @Test
    fun approvalCardUsesExactArabicButtonsAndNoVendorNames() {
        val card = parseAgentExecApproval(
            JSONObject(
                """
                {"type":"approval.needed","approval":{"id":"a1","kind":"exec",
                 "summary":"الأمر ينتظر موافقتك","why":"هذا الأمر يعدّل ملفات المشروع.",
                 "command":"npm run build","path":"/work/app"}}
                """.trimIndent(),
            ),
        )
        assertNotNull(card)
        assertEquals("a1", card!!.id)
        assertEquals("الأمر ينتظر موافقتك", card.summary)
        assertEquals("السماح مرة", AgentApprovalChoice.ONCE.label(en = false))
        assertEquals("السماح دائماً في هذا المشروع", AgentApprovalChoice.PROJECT.label(en = false))
        assertEquals("رفض", AgentApprovalChoice.DENY.label(en = false))
        val copy = listOf(card.summary, card.why, card.command.orEmpty(), card.path.orEmpty()).joinToString(" ")
        assertFalse(Regex("(?i)gemini|openai|claude|grok|google|anthropic|veo").containsMatchIn(copy))
    }

    @Test
    fun planRewindAndCompactionParseFromStreamEvents() {
        val feed = AgentActivityFeed()
        feed.ingest(
            JSONObject(
                """
                {"type":"plan.ready","plan":{"title":"خطة القائمة","summary":"نضيف صفحة عربية",
                 "steps":[{"title":"قراءة الملفات"},{"title":"إضافة الصفحة","description":"مع RTL"}],
                 "planText":"1. قراءة\n2. إضافة","state":"proposed"}}
                """.trimIndent(),
            ),
        )
        val plan = feed.plan
        assertNotNull(plan)
        assertEquals("خطة القائمة", plan!!.title)
        assertEquals(2, plan.steps.size)
        assertTrue(plan.isOpen)

        feed.ingest(
            JSONObject(
                """{"type":"checkpoint","kind":"points","points":[{"id":"p1","prompt":"أضف صفحة القائمة","files":2},{"id":"p2","prompt":"عدّل الترويسة","files":1}]}""",
            ),
        )
        assertEquals(2, feed.rewindPoints.size)
        assertEquals("أضف صفحة القائمة", feed.rewindPoints[0].prompt)
        assertEquals(2, feed.rewindPoints[0].files)

        feed.ingest(JSONObject("""{"type":"session.compacted","messageAr":"تم اختصار المحادثة لتوفير المساحة"}"""))
        assertNotNull(feed.notice)
        assertEquals("تم اختصار المحادثة لتوفير المساحة", feed.notice!!.text)

        feed.decidePlan("approved")
        assertEquals("approved", feed.plan?.state)
        feed.editPlan("نسخة معدّلة")
        assertEquals("نسخة معدّلة", feed.plan?.planText)
        assertNull(feed.plan?.note?.takeIf { it.isNotBlank() })
    }

    @Test
    fun ordinaryDataEventsDoNotRenderFakeApprovalCards() {
        val feed = AgentActivityFeed()
        feed.ingest(JSONObject("""{"type":"progress","data":{"percent":42,"path":"src/a.ts"}}"""))
        feed.ingest(JSONObject("""{"type":"usage","usage":{"inputTokens":120,"outputTokens":30,"cost":0.4}}"""))
        assertTrue(feed.approvals.isEmpty())
        assertTrue(feed.rows.isEmpty())
        assertFalse(feed.hasContent)

        // An approval event may still carry its payload under `data`.
        val card = parseAgentExecApproval(
            JSONObject("""{"type":"exec.approval","data":{"id":"a2","command":"ls","why":"قراءة الملفات"}}"""),
        )
        assertNotNull(card)
        assertEquals("a2", card!!.id)
        assertEquals("ls", card.command)
    }

    @Test
    fun diffObjectValuesAreNeverStringified() {
        val files = parseAgentDiffFiles(
            JSONObject(
                """
                {"type":"tool.result","path":"src/App.tsx",
                 "diff":{"path":"src/App.tsx","unified":"--- a/src/App.tsx\n+++ b/src/App.tsx\n@@ -1 +1 @@\n-قديم\n+جديد\n"}}
                """.trimIndent(),
            ),
        )
        assertEquals(1, files.size)
        assertTrue(files[0].unified.startsWith("--- a/src/App.tsx"))
        assertFalse(files[0].unified.contains("\"path\""))
        assertEquals(1, files[0].additions)
        assertEquals(1, files[0].deletions)
    }

    @Test
    fun toolTitleCoversTerminalAndEditWithoutVendorNames() {
        assertEquals("أمر في الطرفية", agentToolTitle("shell", en = false))
        assertEquals("أمر في الطرفية", agentToolTitle("bash", "exec", en = false))
        assertEquals("تعديل ملف", agentToolTitle("write_file", en = false))
        assertEquals("قراءة ملف", agentToolTitle("read_file", en = false))
        assertEquals("Terminal command", agentToolTitle("shell", en = true))
        assertFalse(Regex("(?i)gemini|openai|claude|grok|google").containsMatchIn(agentToolTitle("shell", "exec", "run with Gemini")))
    }
}

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AgentToolsShotTest {
    @get:Rule
    val rule = createComposeRule()

    private fun feed(): AgentActivityFeed = AgentActivityFeed.sample()

    @Test
    fun flagsOffHideEveryNewSurface() {
        Lang.en = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ProvideNajeColorTheme(dark = false) {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        AgentTranscriptSection(feed = feed(), flags = AgentUiFlagsSnapshot.OFF)
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onAllNodesWithTag("agent-tools-section").assertCountEquals(0)
        rule.onAllNodesWithTag("agent-tool-row").assertCountEquals(0)
        rule.onAllNodesWithTag("agent-diff-card").assertCountEquals(0)
        rule.onAllNodesWithTag("agent-approval-card").assertCountEquals(0)
        rule.onAllNodesWithTag("agent-plan-card").assertCountEquals(0)
    }

    @Test
    fun allFourSurfacesRenderRtlInArabicAndHaveNoTokenMeter() {
        Lang.en = false
        val feed = feed()
        val approvals = mutableListOf<Pair<String, AgentApprovalChoice>>()
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ProvideNajeColorTheme(dark = false) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        AgentTranscriptSection(
                            feed = feed,
                            flags = AgentUiFlagsSnapshot(
                                applyPatch = true,
                                execApprovals = true,
                                sessionCompaction = true,
                                checkpoints = true,
                                planMode = true,
                            ),
                            // Mirror production (Chat/WebChat): record the tap AND mark the feed decided.
                            onApprovalDecision = { approval, choice ->
                                feed.decideApproval(approval.id, choice)
                                approvals.add(approval.id to choice)
                            },
                            onRewind = {},
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // 1) Tool rows (running/done), 2) diff, 3) approval, 4) plan, plus rewind + compact chip.
        rule.onAllNodesWithTag("agent-tool-row").assertCountEquals(3)
        rule.onNodeWithTag("agent-diff-card").assertExists()
        rule.onNodeWithTag("agent-approval-card").assertExists()
        rule.onNodeWithTag("agent-plan-card").assertExists()
        rule.onNodeWithTag("agent-rewind-entry").assertExists()
        rule.onNodeWithTag("agent-compact-chip").assertExists()

        assertTrue(rule.onAllNodesWithText("تعديل ملف").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("أمر في الطرفية").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("السماح مرة").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("السماح دائماً في هذا المشروع").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("رفض").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("اعتماد وابدأ").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("عدّل").fetchSemanticsNodes().isNotEmpty())

        captureScreenRoboImage("screens/agent-tool-ui-light.png")

        // No live token/cost meter anywhere in the thread section (owner t992u).
        rule.onAllNodesWithText("توكن", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("token", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("تكلفة", substring = true).assertCountEquals(0)

        // The approval card sits below the fold: scroll it into view, settle, then tap
        // (the tap is a real gesture and silently misses while the scroll is settling).
        rule.onNodeWithText("السماح مرة").performScrollTo()
        rule.waitForIdle()
        rule.onNodeWithText("السماح مرة").performClick()
        rule.waitForIdle()
        assertEquals(listOf("appr_preview" to AgentApprovalChoice.ONCE), approvals)
        rule.onNodeWithText("تم السماح مرة واحدة").assertExists()
    }

    @Test
    fun diffExpandsAndRewindShowsFileRestoreWarning() {
        Lang.en = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ProvideNajeColorTheme(dark = false) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        AgentDiffCard(feed().diffs.first())
                        AgentTranscriptSection(
                            feed = feed(),
                            flags = AgentUiFlagsSnapshot(checkpoints = true),
                            onRewind = {},
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("agent-diff-toggle").performScrollTo()
        rule.waitForIdle()
        rule.onNodeWithTag("agent-diff-toggle").performClick()
        rule.waitForIdle()
        // Expanded diff lines sit below the fold and carry the +/- prefix, so match by
        // substring: scroll, settle, then assert visibility.
        rule.onNodeWithText("قهوة الحارة", substring = true).performScrollTo()
        rule.waitForIdle()
        rule.onNodeWithText("قهوة الحارة", substring = true).assertIsDisplayed()

        rule.onNodeWithTag("agent-rewind-entry").performScrollTo()
        rule.waitForIdle()
        rule.onNodeWithTag("agent-rewind-entry").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("agent-rewind-sheet").assertIsDisplayed()
        rule.onNodeWithText("أضف صفحة القائمة").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("تأكيد التراجع").assertIsDisplayed()
        rule.onNodeWithText("منستعيد كمان ملفات هذه الجلسة", substring = true).assertIsDisplayed()
        captureScreenRoboImage("screens/agent-tool-ui-rewind.png")
    }
}
