package com.qelva.naje

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 5 Compose integration scenarios for Naje Bot (P12-04) — NOT end-to-end:
 * hand-built SSE payloads and `sampleBot*()` fixtures drive the real composables
 * (`BotTaskCard`, `BotApprovalsContent`, `BotComputerControlsContent`,
 * `BotRoutinesContent`, `BotMemoryScreenContent`) with local state only.
 * No `/api/bot/stream` call, no network/auth/billing path is exercised here;
 * a passing suite does not imply production endpoints work.
 *   1. Bot chat (RTL composer send + SSE step/tool stream -> BotTaskCard)
 *   2. Approval (editable outgoing draft + approve decision)
 *   3. Computer specs sheet (specs only) and «بالدور» queue card
 *   4. Routine create (natural-language Arabic schedule + budget caps -> added to list)
 *   5. Memory delete (filter + delete confirmation -> item removed immediately)
 *
 * Run on a connected emulator:
 *   ./scripts/run_android_e2e.sh
 */
@RunWith(AndroidJUnit4::class)
class BotIntegrationScenariosTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val vendorRegex = Regex(
        """\b(gemini|openai|chatgpt|claude|anthropic|grok|veo|imagen|flux|vertex|deepseek|mistral|llama)\b""",
        RegexOption.IGNORE_CASE,
    )

    @Before
    fun resetLocaleToArabicRtl() {
        Lang.en = false
    }

    /**
     * Scenario 1: Bot Chat — sends an Arabic prompt via AssistantComposer, feeds live SSE
     * task/step/tool events through BotSseParser + BotEventDeduper + reduceBotEvent,
     * renders BotTaskCard + BotTodosPanel, and verifies vendor names are scrubbed.
     */
    @Test
    fun scenario1_botChat_streamsStepsShowsTaskCardAndSupportsRtlSend() {
        var sentPrompt: String? = null
        var cancelledTaskId: String? = null

        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var input by remember { mutableStateOf("") }
                    var taskMap by remember { mutableStateOf<Map<String, BotUnifiedTask>>(emptyMap()) }
                    var todos by remember { mutableStateOf<List<BotTodoItem>>(emptyList()) }
                    val parser = remember { BotSseParser() }
                    val deduper = remember { BotEventDeduper() }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        taskMap.values.forEach { task ->
                            BotTaskCard(
                                task = task,
                                modifier = Modifier.testTag("e2e_bot_task_card_${task.id}"),
                                onCancel = {
                                    cancelledTaskId = task.id
                                    taskMap = taskMap + (task.id to task.copy(status = BotTaskStatus.CANCELLED))
                                },
                            )
                        }
                        if (todos.isNotEmpty()) {
                            BotTodosPanel(todos = todos)
                        }
                        AssistantComposer(
                            value = input,
                            onValueChange = { input = it },
                            placeholder = "رسالة إلى بوت المبيعات",
                            onMic = {},
                            onSend = {
                                val text = input.trim()
                                if (text.isNotEmpty()) {
                                    sentPrompt = text
                                    input = ""
                                    val ssePayload = buildString {
                                        append("id: 1\n")
                                        append("event: task.update\n")
                                        append(
                                            """data: {"task":{"id":"tsk_chat_1","botId":"bot_sales","title":"$text","status":"RUNNING","progress":35,"todos":[{"id":"td_1","content":"قراءة بيانات المبيعات","status":"in_progress"},{"id":"td_2","content":"تلخيص التقرير بالعربي","status":"pending"}]}}""",
                                        )
                                        append("\n\n")
                                        append("id: 2\n")
                                        append("event: step.start\n")
                                        append("""data: {"taskId":"tsk_chat_1","stepId":"st_1","title":"تحليل الأرقام عبر Gemini","index":1,"total":2}""")
                                        append("\n\n")
                                        append("id: 3\n")
                                        append("event: tool.call\n")
                                        append("""data: {"taskId":"tsk_chat_1","callId":"c_1","toolName":"browser","intent":"فتح لوحة المبيعات"}""")
                                        append("\n\n")
                                        // Duplicate id:2 must be dropped by deduper
                                        append("id: 2\n")
                                        append("event: step.start\n")
                                        append("""data: {"taskId":"tsk_chat_1","stepId":"st_1","title":"تحليل الأرقام عبر Gemini","index":1,"total":2}""")
                                        append("\n\n")
                                    }
                                    parser.parseAll(ssePayload).mapNotNull(::parseBotEvent).forEach { ev ->
                                        if (deduper.accept(ev)) {
                                            taskMap = reduceBotEvent(taskMap, ev)
                                            todos = reduceBotTodoEvent(todos, ev)
                                        }
                                    }
                                }
                            },
                            onMic = {},
                            onAttach = {},
                        )
                    }
                }
            }
        }

        // Type Arabic message in RTL composer and tap Send
        val prompt = "جهّز تقرير المبيعات الأسبوعي"
        composeRule.onNode(hasSetTextAction()).performTextInput(prompt)
        composeRule.onNodeWithContentDescription("إرسال").performClick()
        composeRule.waitForIdle()

        assertEquals(prompt, sentPrompt)
        composeRule.onNodeWithTag("e2e_bot_task_card_tsk_chat_1").assertIsDisplayed()
        composeRule.onNodeWithText(prompt).assertIsDisplayed()
        composeRule.onNodeWithTag("bot_todos_panel").assertIsDisplayed()
        composeRule.onNodeWithText("قراءة بيانات المبيعات").assertIsDisplayed()
        // Vendor string ("Gemini") from server event must never appear
        composeRule.onNodeWithText("Gemini", substring = true, ignoreCase = true).assertDoesNotExist()
        assertFalse(vendorRegex.containsMatchIn(prompt))

        // Cancel running task from task card
        composeRule.onNodeWithText("إلغاء").performClick()
        composeRule.waitForIdle()
        assertEquals("tsk_chat_1", cancelledTaskId)
    }

    /**
     * Scenario 2: Approval — renders an editable outgoing email draft approval card,
     * edits recipient/subject/body, verifies the «معدّل» badge, approves it, and confirms
     * both the edited decision payload and status transition to APPROVED.
     */
    @Test
    fun scenario2_approval_editsDraftAndSubmitsApproveDecision() {
        val target = sampleBotApprovals().first { it.isDraftApproval }
        var submittedDraft: BotMessageDraft? = null
        var submittedPayloadJson: String? = null

        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var approvals by remember { mutableStateOf(listOf(target)) }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        BotApprovalsContent(
                            approvals = approvals,
                            filter = BotApprovalFilter.ALL,
                            highlightApprovalId = target.id,
                            onApprove = { req, editedDraft ->
                                submittedDraft = editedDraft
                                submittedPayloadJson = buildBotApprovalDecisionPayload(
                                    BotApprovalDecision.APPROVE,
                                    editedDraft,
                                ).toString()
                                approvals = upsertBotApproval(
                                    approvals,
                                    req.copy(status = BotApprovalStatus.APPROVED, draft = editedDraft ?: req.draft),
                                )
                            },
                            onDeny = { req ->
                                approvals = upsertBotApproval(approvals, req.copy(status = BotApprovalStatus.DENIED))
                            },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("bot_approval_card_${target.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_approval_details_${target.id}").assertIsDisplayed()

        // Edit outgoing email draft inline before approving
        composeRule.onNodeWithTag("bot_draft_to_${target.id}")
            .performScrollTo()
            .performTextReplacement("finance@naje.example")
        composeRule.onNodeWithTag("bot_draft_subject_${target.id}")
            .performScrollTo()
            .performTextReplacement("اعتماد العرض النهائي")
        composeRule.onNodeWithTag("bot_draft_body_${target.id}")
            .performScrollTo()
            .performTextReplacement("مرحباً، نؤكد اعتماد عرض السعر المحدّث.")

        // Edited badge should appear once draft differs from initial
        composeRule.onNodeWithTag("bot_draft_edited_badge_${target.id}").assertIsDisplayed()

        // Tap Approve
        composeRule.onNodeWithTag("bot_approval_approve_${target.id}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertNotNull(submittedDraft)
        assertEquals("finance@naje.example", submittedDraft!!.to)
        assertEquals("اعتماد العرض النهائي", submittedDraft!!.subject)
        assertEquals("مرحباً، نؤكد اعتماد عرض السعر المحدّث.", submittedDraft!!.body)
        assertTrue(submittedPayloadJson.orEmpty().contains("\"decision\":\"approve\""))
        assertFalse(vendorRegex.containsMatchIn(submittedPayloadJson.orEmpty()))
        composeRule.onNodeWithTag("bot_approval_status_${target.id}").assertIsDisplayed()
    }

    /**
     * Scenario 3: Computer specs sheet — contains only the computer specs
     * (vCPU / RAM / storage pickers, rate, save/confirm), with none of the
     * removed wake / screen-hold / port-preview / snapshot-repair sections.
     * The heavy computer «بالدور» queue card still displays its exact position.
     */
    @Test
    fun scenario3_computerSpecsSheet_showsOnlySpecsAndQueueCard() {
        var leaveQueueClicked = false
        var confirmedSpec: AssistantComputerSpec? = null
        val queueState = BotComputerQueueState(
            queued = true,
            position = 2,
            queueLength = 5,
            estimatedWaitSec = 90,
            tier = "heavy",
            ticketId = "qt_e2e_1",
        )

        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var activeQueue by remember { mutableStateOf<BotComputerQueueState?>(queueState) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        activeQueue?.let { q ->
                            BotComputerQueueCard(
                                queue = q,
                                onRefresh = {},
                                onLeaveQueue = {
                                    leaveQueueClicked = true
                                    activeQueue = null
                                },
                            )
                        }
                        BotComputerControlsContent(
                            computerSpec = AssistantComputerSpec.DEFAULT,
                            computerLocked = false,
                            onComputerSpecConfirmed = { confirmedSpec = it },
                        )
                    }
                }
            }
        }

        // Verify «بالدور» heavy computer queue card with position
        composeRule.onNodeWithTag("bot_computer_queue_card").assertIsDisplayed()
        composeRule.onNodeWithText("بالدور", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("دورك رقم 2 من 5").assertIsDisplayed()

        // Specs only: pickers and rate are present…
        composeRule.onNodeWithText("مواصفات الكمبيوتر").assertIsDisplayed()
        composeRule.onNodeWithText("vCPU").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("الذاكرة (GiB)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("التخزين (GiB)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_computer_rate").performScrollTo().assertIsDisplayed()

        // …and the removed sections are gone.
        composeRule.onNodeWithText("صحّي الجهاز").assertDoesNotExist()
        composeRule.onNodeWithText("السيطرة على الشاشة").assertDoesNotExist()
        composeRule.onNodeWithText("أنا بتحكم").assertDoesNotExist()
        composeRule.onNodeWithText("معاينة المنافذ").assertDoesNotExist()
        composeRule.onNodeWithText("النسخ الاحتياطية والإصلاح").assertDoesNotExist()
        composeRule.onNodeWithText("استعادة من نسخة").assertDoesNotExist()
        composeRule.onNodeWithText("صلّح كمبيوتري").assertDoesNotExist()

        // Changing a spec still goes through save -> confirm -> caller callback.
        composeRule.onNodeWithText("50").performScrollTo().performClick()
        composeRule.onNodeWithTag("assistant_computer_save").performScrollTo().performClick()
        composeRule.onNodeWithText("تغيير مواصفات الكمبيوتر؟").assertIsDisplayed()
        composeRule.onNodeWithTag("propose_computer_confirm").performClick()
        composeRule.waitForIdle()
        assertEquals(AssistantComputerSpec(2, 4, 50), confirmedSpec)

        // Leave queue cleanly
        composeRule.onNodeWithTag("bot_computer_queue_leave").performClick()
        composeRule.waitForIdle()
        assertTrue(leaveQueueClicked)
        composeRule.onNodeWithTag("bot_computer_queue_card").assertDoesNotExist()
    }

    /**
     * Scenario 4: Routine Create — opens the routine editor from BotRoutinesContent,
     * enters Arabic name, goal, natural-language schedule, and budget caps, validates
     * & saves the draft, and verifies the created routine renders in the routines list.
     */
    @Test
    fun scenario4_routineCreate_opensEditorFillsArabicScheduleAndAddsRoutine() {
        var createdDraft: BotRoutineDraft? = null

        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var routines by remember { mutableStateOf(sampleBotRoutines()) }
                    var editorOpen by remember { mutableStateOf(false) }
                    var editorError by remember { mutableStateOf<String?>(null) }

                    BotRoutinesContent(
                        routines = routines,
                        filter = BotRoutineFilter.ALL,
                        query = "",
                        loading = false,
                        comingSoon = false,
                        comingSoonMsg = null,
                        bannerError = null,
                        busyIds = emptySet(),
                        onFilterChange = {},
                        onQueryChange = {},
                        onRefresh = {},
                        onCreateClick = {
                            editorError = null
                            editorOpen = true
                        },
                        onEditClick = {},
                        onTogglePause = {},
                        onDeleteClick = {},
                        onRunsClick = {},
                        copiedWebhookId = null,
                        onCopyWebhook = { _, _ -> },
                    )

                    if (editorOpen) {
                        BotRoutineEditorSheet(
                            initial = null,
                            saving = false,
                            errorText = editorError,
                            onDismiss = { editorOpen = false },
                            onSave = { draft ->
                                val validation = validateBotRoutineDraft(draft)
                                if (!validation.valid) {
                                    editorError = validation.errorsAr.firstOrNull()
                                } else {
                                    createdDraft = draft
                                    val newRec = BotRoutineRecord(
                                        id = "rt_e2e_created",
                                        name = draft.name.trim(),
                                        goal = draft.goal.trim(),
                                        triggerType = draft.triggerType,
                                        status = BotRoutineStatus.ACTIVE,
                                        enabled = true,
                                        scheduleText = draft.scheduleText.trim(),
                                        timezone = draft.timezone.trim().ifBlank { DEFAULT_BOT_ROUTINE_TIMEZONE },
                                        budget = BotRoutineBudget(
                                            dailyCap = draft.dailyCapText.trim().toDoubleOrNull(),
                                            monthlyCap = draft.monthlyCapText.trim().toDoubleOrNull(),
                                            autoPauseOnCap = draft.autoPauseOnCap,
                                        ),
                                        createdAt = System.currentTimeMillis(),
                                        updatedAt = System.currentTimeMillis(),
                                    )
                                    routines = upsertBotRoutine(routines, newRec)
                                    editorOpen = false
                                }
                            },
                        )
                    }
                }
            }
        }

        // Open editor
        composeRule.onNodeWithTag("bot_routines_content").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_routines_create_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bot_routine_editor").assertIsDisplayed()

        // Fill Arabic name, goal, natural-language schedule, and budget caps
        val newName = "تقرير المبيعات اليومي"
        val newGoal = "اجمع مبيعات اليوم وأرسل ملخصاً بالعربي"
        val newSchedule = "كل يوم ٨ الصبح"

        composeRule.onNodeWithTag("bot_routine_field_name").performTextReplacement(newName)
        composeRule.onNodeWithTag("bot_routine_field_goal").performTextReplacement(newGoal)
        composeRule.onNodeWithTag("bot_routine_field_schedule")
            .performScrollTo()
            .performTextReplacement(newSchedule)
        composeRule.onNodeWithTag("bot_routine_field_daily_cap")
            .performScrollTo()
            .performTextReplacement("5")
        composeRule.onNodeWithTag("bot_routine_field_monthly_cap")
            .performScrollTo()
            .performTextReplacement("60")

        // Save new routine
        composeRule.onNodeWithTag("bot_routine_save_btn")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertNotNull(createdDraft)
        assertTrue(validateBotRoutineDraft(createdDraft!!).valid)
        val wirePayload = buildBotRoutinePayload(createdDraft!!, botId = "bot_sales")
        assertEquals(newName, wirePayload.getString("name"))
        assertEquals(newSchedule, wirePayload.getString("scheduleText"))
        assertFalse(vendorRegex.containsMatchIn(wirePayload.toString()))

        // New routine card is visible in the list
        composeRule.onNodeWithTag("bot_routine_card_rt_e2e_created").assertIsDisplayed()
        composeRule.onNodeWithText(newName).assertIsDisplayed()
    }

    /**
     * Scenario 5: Memory Delete — displays BotMemoryScreenContent («شو بتعرف عني»),
     * clicks delete on an editable memory item, confirms deletion, verifies immediate
     * removal from UI and updated total count, and asserts secret filter stays active.
     */
    @Test
    fun scenario5_memoryDelete_filtersAndDeletesMemoryItemImmediately() {
        val initialItems = sampleBotMemoryItems()
        val targetItem = initialItems.first { !it.readOnly }
        var deletedId: String? = null

        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var items by remember { mutableStateOf(initialItems) }
                    var selectedType by remember { mutableStateOf<BotMemoryType?>(null) }
                    var pendingDelete by remember { mutableStateOf<BotMemoryItem?>(null) }
                    var notice by remember { mutableStateOf<String?>(null) }

                    BotMemoryScreenContent(
                        items = items,
                        selectedType = selectedType,
                        searchQuery = "",
                        loading = false,
                        comingSoon = false,
                        comingSoonMsg = null,
                        bannerError = null,
                        statusNotice = notice,
                        busyIds = emptySet(),
                        exporting = false,
                        onSelectType = { selectedType = it },
                        onSearchChange = {},
                        onRefresh = {},
                        onAddClick = {},
                        onEditClick = {},
                        onDeleteClick = { pendingDelete = it },
                        onExportShare = {},
                        onExportCopy = {},
                        onDismissNotice = { notice = null },
                    )

                    pendingDelete?.let { item ->
                        AlertDialog(
                            onDismissRequest = { pendingDelete = null },
                            title = { Text("حذف من الذاكرة؟") },
                            text = { Text(item.text) },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        deletedId = item.id
                                        items = items.filterNot { it.id == item.id }
                                        notice = "تم حذف العنصر من الذاكرة."
                                        pendingDelete = null
                                    },
                                    modifier = Modifier.testTag("e2e_confirm_memory_delete"),
                                ) {
                                    Text("حذف")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingDelete = null }) {
                                    Text("إلغاء")
                                }
                            },
                        )
                    }
                }
            }
        }

        // Verify memory screen and initial count + target item
        composeRule.onNodeWithTag("bot_memory_screen").assertIsDisplayed()
        composeRule.onNodeWithText("الكل (${initialItems.size})").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_memory_item_${targetItem.id}").assertIsDisplayed()

        // Tap delete icon on target memory item, then confirm in Arabic dialog
        composeRule.onNodeWithTag("bot_memory_delete_${targetItem.id}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("e2e_confirm_memory_delete").performClick()
        composeRule.waitForIdle()

        // Verify immediate removal from UI and updated count
        assertEquals(targetItem.id, deletedId)
        composeRule.onNodeWithTag("bot_memory_item_${targetItem.id}").assertDoesNotExist()
        composeRule.onNodeWithText("الكل (${initialItems.size - 1})").assertIsDisplayed()
        composeRule.onNodeWithText("تم حذف العنصر من الذاكرة.").assertIsDisplayed()

        // Secret filter remains active and redirects sensitive entries to Vault
        val secretCheck = BotMemorySecretFilter.check("كلمة السر لحسابي هي MyPass123")
        assertTrue(secretCheck.blocked)
        assertTrue(secretCheck.reasonAr.contains("الخزنة"))
    }
}
