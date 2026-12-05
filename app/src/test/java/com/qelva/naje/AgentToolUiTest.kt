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
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.runBlocking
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
    fun revertApprovalClearsOptimisticDecision() {
        val feed = AgentActivityFeed()
        feed.ingest(
            JSONObject(
                """{"type":"approval.needed","approval":{"id":"a9","kind":"exec","summary":"الأمر ينتظر موافقتك","command":"ls"}}""",
            ),
        )
        assertEquals(1, feed.approvals.size)
        feed.decideApproval("a9", AgentApprovalChoice.ONCE)
        assertEquals(AgentApprovalChoice.ONCE, feed.approvals[0].decided)
        feed.revertApproval("a9")
        assertNull(feed.approvals[0].decided)
        val row = feed.rows.firstOrNull { it.id == "a9" }
        if (row != null) {
            assertEquals(AgentToolStatus.RUNNING, row.status)
            assertNull(row.endedAt)
        }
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

    @Test
    fun strictApprovalParserRejectsFakeCards() {
        // A result event that merely mentions approvals is a resolution, not a request.
        assertNull(parseAgentExecApproval(JSONObject("""{"type":"tool_approval_result","id":"a1","command":"ls"}""")))
        assertNull(parseAgentExecApproval(JSONObject("""{"type":"approval.resolved","approval":{"id":"a1","command":"ls"}}""")))
        // Bare progress with only a path never mints a card.
        assertNull(parseAgentExecApproval(JSONObject("""{"type":"progress","path":"src/a.ts"}""")))
        // A request without the server's id can't be decided: no synthetic ids.
        assertNull(parseAgentExecApproval(JSONObject("""{"type":"approval.needed","approval":{"command":"ls"}}""")))
        // Path-only approval object: no actionable command or summary.
        assertNull(parseAgentExecApproval(JSONObject("""{"type":"approval.needed","approval":{"id":"a1","path":"src/a.ts"}}""")))
        // Already-decided payloads are resolutions, not pending requests.
        assertNull(parseAgentExecApproval(JSONObject("""{"type":"approval.needed","approval":{"id":"a1","command":"ls","state":"approved"}}""")))
        assertNull(parseAgentExecApproval(JSONObject("""{"type":"approval.needed","approval":{"id":"a1","command":"ls","resolved":true}}""")))
        // Pending markers still produce a card.
        assertNotNull(parseAgentExecApproval(JSONObject("""{"type":"approval.needed","approval":{"id":"a1","command":"ls","state":"pending"}}""")))
        val waiting = parseAgentExecApproval(
            JSONObject("""{"type":"permission.required","id":"a2","command":"ls","state":"waiting_approval"}"""),
        )
        assertNotNull(waiting)
        assertEquals("a2", waiting!!.id)
        assertEquals("ls", waiting.command)
    }

    @Test
    fun approvalRowBindingUsesToolCallId() {
        val feed = AgentActivityFeed()
        feed.ingest(JSONObject("""{"type":"tool.call","callId":"c1","toolName":"shell","command":"rm -rf /tmp/x"}"""))
        feed.ingest(JSONObject("""{"type":"tool.call","callId":"c2","toolName":"shell","command":"ls"}"""))
        feed.ingest(
            JSONObject("""{"type":"approval.needed","approval":{"id":"a1","command":"rm -rf /tmp/x","toolCallId":"c1"}}"""),
        )
        assertEquals(AgentToolStatus.WAITING_APPROVAL, feed.rows.first { it.id == "c1" }.status)
        assertEquals(AgentToolStatus.RUNNING, feed.rows.first { it.id == "c2" }.status)
        // An approval for an unknown tool call leaves every row untouched.
        feed.ingest(JSONObject("""{"type":"approval.needed","approval":{"id":"a9","command":"ls","toolCallId":"nope"}}"""))
        assertEquals(AgentToolStatus.RUNNING, feed.rows.first { it.id == "c2" }.status)
    }

    @Test
    fun approvalDecisionNeedsServerConfirmation() {
        val feed = AgentActivityFeed()
        feed.ingest(JSONObject("""{"type":"tool.call","callId":"c1","toolName":"shell","command":"rm -rf /tmp/x"}"""))
        feed.ingest(
            JSONObject("""{"type":"approval.needed","approval":{"id":"a1","command":"rm -rf /tmp/x","toolCallId":"c1"}}"""),
        )
        assertTrue(feed.markDecisionSending("a1"))
        assertFalse(feed.markDecisionSending("a1"))
        assertEquals(AgentDecisionState.SENDING, feed.approvals.first { it.id == "a1" }.decisionState)
        assertNull(feed.approvals.first { it.id == "a1" }.decided)
        feed.decideApproval("a1", AgentApprovalChoice.ONCE)
        val confirmed = feed.approvals.first { it.id == "a1" }
        assertEquals(AgentApprovalChoice.ONCE, confirmed.decided)
        assertEquals(AgentDecisionState.SUCCEEDED, confirmed.decisionState)
        assertEquals(AgentToolStatus.RUNNING, feed.rows.first { it.id == "c1" }.status)

        val denied = AgentActivityFeed()
        denied.ingest(JSONObject("""{"type":"tool.call","callId":"c7","toolName":"shell"}"""))
        denied.ingest(JSONObject("""{"type":"approval.needed","approval":{"id":"a7","command":"x","toolCallId":"c7"}}"""))
        assertTrue(denied.markDecisionSending("a7"))
        denied.decideApproval("a7", AgentApprovalChoice.DENY)
        assertEquals(AgentToolStatus.FAILED, denied.rows.first { it.id == "c7" }.status)

        val failed = AgentActivityFeed()
        failed.ingest(JSONObject("""{"type":"approval.needed","approval":{"id":"a8","command":"ls"}}"""))
        assertTrue(failed.markDecisionSending("a8"))
        failed.failDecision("a8", "تعذّر إرسال قرارك حالياً. أعد المحاولة.")
        val card = failed.approvals.first { it.id == "a8" }
        assertEquals(AgentDecisionState.FAILED, card.decisionState)
        assertNull(card.decided)
        assertEquals("تعذّر إرسال قرارك حالياً. أعد المحاولة.", card.decisionError)
        failed.revertApproval("a8")
        assertEquals(AgentDecisionState.IDLE, failed.approvals.first { it.id == "a8" }.decisionState)
    }

    @Test
    fun toolRowsKeepIdentityAndNeverRegress() {
        val feed = AgentActivityFeed()
        feed.ingest(JSONObject("""{"type":"tool.start","toolName":"shell","detail":"one"}"""))
        feed.ingest(JSONObject("""{"type":"tool.start","toolName":"shell","detail":"two"}"""))
        // No server call id: two independent rows, both still running.
        assertEquals(2, feed.rows.size)
        assertTrue(feed.rows.all { it.status == AgentToolStatus.RUNNING })
        // A result for an unknown id opens its own row; running rows are NOT auto-closed.
        feed.ingest(JSONObject("""{"type":"tool.result","callId":"zz","toolName":"shell","ok":true}"""))
        assertEquals(3, feed.rows.size)
        assertEquals(2, feed.rows.count { it.status == AgentToolStatus.RUNNING })

        feed.ingest(JSONObject("""{"type":"tool.start","callId":"c9","toolName":"read_file","status":"running"}"""))
        feed.ingest(JSONObject("""{"type":"tool.result","callId":"c9","toolName":"read_file","ok":true}"""))
        val done = feed.rows.first { it.id == "c9" }
        assertEquals(AgentToolStatus.DONE, done.status)
        assertNotNull(done.endedAt)
        // A late duplicate start must not flip a finished tool back to RUNNING.
        feed.ingest(JSONObject("""{"type":"tool.start","callId":"c9","toolName":"read_file","status":"running"}"""))
        val still = feed.rows.first { it.id == "c9" }
        assertEquals(AgentToolStatus.DONE, still.status)
        assertEquals(done.endedAt, still.endedAt)
    }

    @Test
    fun planCarriesIdentityAndRestoreRevertsOptimisticDecision() {
        val feed = AgentActivityFeed()
        feed.ingest(
            JSONObject(
                """{"type":"plan.ready","plan":{"id":"p1","sessionId":"s1","version":3,
                 "title":"T","planText":"1. x","state":"proposed"}}""",
            ),
        )
        val plan = feed.plan!!
        assertEquals("p1", plan.id)
        assertEquals("s1", plan.sessionId)
        assertEquals(3L, plan.version)
        val body = agentPlanDecisionBody(plan, "approved", "")
        assertEquals("p1", body.getString("planId"))
        assertEquals("s1", body.getString("sessionId"))
        assertEquals(3L, body.getLong("version"))
        assertEquals("approved", body.getString("state"))
        assertEquals("1. x", body.getString("planText"))
        assertEquals("1. y", agentPlanDecisionBody(plan, "approved", "1. y").getString("planText"))
        feed.decidePlan("approved")
        assertEquals("approved", feed.plan!!.state)
        feed.restorePlan(plan)
        assertEquals("proposed", feed.plan!!.state)
        assertEquals("p1", feed.plan!!.id)
    }

    @Test
    fun rewindPayloadCarriesIdentityAndStableKey() {
        val point = AgentRewindPoint("pt1", "prompt", 0L, 2)
        val body = agentRewindBody(point, "sess1", "proj1")
        assertEquals("pt1", body.getString("pointId"))
        assertEquals("sess1", body.getString("sessionId"))
        assertEquals("proj1", body.getString("projectId"))
        assertTrue(body.getBoolean("confirm"))
        val key = body.getString("idempotencyKey")
        assertTrue(key.isNotBlank())
        assertEquals(key, agentRewindBody(point, "sess1", "proj1").getString("idempotencyKey"))
        val other = agentRewindBody(AgentRewindPoint("pt2", "prompt", 0L, 0), "sess1", "proj1")
        assertFalse(key == other.getString("idempotencyKey"))
    }

    @Test
    fun approvalResponseNeedsMatchingDecidedEcho() {
        assertFalse(agentApprovalResponseConfirmed("a1", AgentApprovalChoice.ONCE, null))
        assertFalse(agentApprovalResponseConfirmed("a1", AgentApprovalChoice.ONCE, JSONObject("""{"ok":false}""")))
        assertFalse(
            agentApprovalResponseConfirmed(
                "a1", AgentApprovalChoice.ONCE,
                JSONObject("""{"id":"a1","decision":"allow","state":"pending"}"""),
            ),
        )
        assertFalse(
            agentApprovalResponseConfirmed(
                "a1", AgentApprovalChoice.ONCE,
                JSONObject("""{"id":"a2","decision":"allow","state":"decided"}"""),
            ),
        )
        assertFalse(
            agentApprovalResponseConfirmed(
                "a1", AgentApprovalChoice.ONCE,
                JSONObject("""{"id":"a1","decision":"deny","state":"decided"}"""),
            ),
        )
        assertTrue(
            agentApprovalResponseConfirmed(
                "a1", AgentApprovalChoice.ONCE,
                JSONObject("""{"id":"a1","decision":"allow","state":"decided"}"""),
            ),
        )
        assertTrue(
            agentApprovalResponseConfirmed(
                "a1", AgentApprovalChoice.PROJECT,
                JSONObject("""{"approval":{"id":"a1","decision":"allow_always"}}"""),
            ),
        )
        assertTrue(
            agentApprovalResponseConfirmed(
                "a1", AgentApprovalChoice.DENY,
                JSONObject("""{"id":"a1","decision":"deny"}"""),
            ),
        )
        // HTTP success with nothing contradicting: confirmed.
        assertTrue(agentApprovalResponseConfirmed("a1", AgentApprovalChoice.ONCE, JSONObject()))
    }

    @Test
    fun flagsRefreshFailsClosedWhenSignedOut() = runBlocking {
        AgentUiFlags.parse(JSONObject("""{"applyPatch":true,"execApprovals":true,"checkpoints":true}"""))
        assertTrue(AgentUiFlags.anyEnabled)
        // Unit tests run with no signed-in user: refresh must clear, never keep.
        if (Backend.uid == null) {
            AgentUiFlags.refresh()
            assertFalse(AgentUiFlags.anyEnabled)
            assertFalse(AgentUiFlags.loaded)
        }
        AgentUiFlags.clear()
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
        val approvals = mutableListOf<Pair<String, AgentApprovalChoice>>()
        val sectionFeed = feed()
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
                            feed = sectionFeed,
                            flags = AgentUiFlagsSnapshot(
                                applyPatch = true,
                                execApprovals = true,
                                sessionCompaction = true,
                                checkpoints = true,
                                planMode = true,
                            ),
                            // The real flow confirms on the feed only after the server
                            // acknowledges; the test drives that confirmation directly.
                            // Mirror production (Chat/WebChat): record the tap AND mark the feed decided.
                            onApprovalDecision = { approval, choice ->
                                approvals.add(approval.id to choice)
                                sectionFeed.decideApproval(approval.id, choice)
                            },
                            onRewind = { true },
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
                            onRewind = { true },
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

    @Test
    fun approvalSendingDisablesButtonsAndFailureShowsError() {
        Lang.en = false
        val f = feed()
        f.markDecisionSending("appr_preview")
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ProvideNajeColorTheme(dark = false) {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        AgentTranscriptSection(
                            feed = f,
                            flags = AgentUiFlagsSnapshot(execApprovals = true),
                            onRewind = { true },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("agent-approval-sending").assertExists()
        rule.onNodeWithText("السماح مرة").assertIsNotEnabled()
        f.failDecision("appr_preview", "تعذّر إرسال قرارك حالياً. أعد المحاولة.")
        rule.waitForIdle()
        rule.onNodeWithTag("agent-approval-error").assertExists()
        rule.onNodeWithText("السماح مرة").assertIsEnabled()
    }
}
