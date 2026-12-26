package com.qelva.naje

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class BotMemoryTest {

    @Test
    fun memoryParseFilterCountExportAndVendorScrub() {
        val payload = JSONObject(
            """
            {
              "items": [
                {
                  "id": "m1",
                  "type": "profile",
                  "text": "أفضّل الأكل النباتي بدون Gemini",
                  "source": "extracted",
                  "createdAt": 1000,
                  "updatedAt": 3000
                },
                {
                  "id": "m2",
                  "type": "behavior",
                  "text": "اجعل الردود مختصرة",
                  "source": "brand_dna",
                  "createdAt": 1000,
                  "updatedAt": 2000
                },
                {
                  "id": "m3",
                  "type": "workstream",
                  "text": "متابعة إطلاق متجر العطور",
                  "source": "bot",
                  "scope": { "projectId": "proj_1" },
                  "createdAt": 1000,
                  "updatedAt": 4000
                },
                {
                  "id": "m4",
                  "type": "world",
                  "text": "اجتماعات الفريق بتوقيت الخليل",
                  "source": "manual",
                  "createdAt": 1000,
                  "updatedAt": 1500
                }
              ]
            }
            """.trimIndent(),
        )

        val items = parseBotMemoryList(payload)
        assertEquals(4, items.size)
        // Sorted by updatedAt desc
        assertEquals("m3", items[0].id)
        assertEquals("proj_1", items[0].scopeProjectId)
        // Vendor names scrubbed
        val profile = items.first { it.id == "m1" }
        assertFalse(profile.text.contains("Gemini", ignoreCase = true))
        // brand_dna marked readOnly
        val behavior = items.first { it.id == "m2" }
        assertTrue(behavior.readOnly)

        val counts = countBotMemoriesByType(items)
        assertEquals(1, counts[BotMemoryType.PROFILE])
        assertEquals(1, counts[BotMemoryType.BEHAVIOR])
        assertEquals(1, counts[BotMemoryType.WORKSTREAM])
        assertEquals(1, counts[BotMemoryType.WORLD])

        // Filter by type and query
        assertEquals(1, filterBotMemories(items, type = BotMemoryType.WORKSTREAM).size)
        assertEquals(1, filterBotMemories(items, query = "العطور").size)

        // Export JSON structure
        val exported = buildBotMemoryExportJson(items, exportedAtMs = 9999L)
        assertEquals("naje.bot.memory.export.v1", exported.getString("schema"))
        assertEquals(4, exported.getInt("count"))
        assertEquals(4, exported.getJSONArray("items").length())
    }

    @Test
    fun secretFilterBlocksCardsPasswordsOtpsAndTokensWithVaultHint() {
        // Luhn-valid synthetic test card number (4111...)
        val cardRes = BotMemorySecretFilter.check("بطاقتي هي 4111-1111-1111-1111")
        assertTrue(cardRes.blocked)
        assertEquals("card", cardRes.kind)
        assertTrue(cardRes.reasonAr.contains("الخزنة"))

        // Password
        val passRes = BotMemorySecretFilter.check("كلمة السر لحسابي هي MyPass123")
        assertTrue(passRes.blocked)
        assertEquals("password", passRes.kind)
        assertTrue(passRes.reasonAr.contains("الخزنة"))

        // OTP
        val otpRes = BotMemorySecretFilter.check("رمز التحقق الخاص بي 482910")
        assertTrue(otpRes.blocked)
        assertEquals("otp", otpRes.kind)

        // API key
        val keyRes = BotMemorySecretFilter.check("استخدم sk-proj1234567890abcdef12345")
        assertTrue(keyRes.blocked)
        assertEquals("token", keyRes.kind)

        // Normal memory note passes cleanly
        val safeRes = BotMemorySecretFilter.check("أفضّل القهوة العربية بدون سكر")
        assertFalse(safeRes.blocked)
    }

    @Test
    fun suggestionsFilterSecretsAndRejectNeverSaves() {
        val payload = JSONObject(
            """
            {
              "suggestions": [
                { "id": "s1", "type": "profile", "text": "أفضّل الأكل النباتي" },
                { "id": "s2", "type": "behavior", "text": "كلمة السر 123456" },
                { "id": "s3", "type": "workstream", "text": "تطوير تطبيق ناجي" }
              ]
            }
            """.trimIndent(),
        )
        val parsed = parseBotMemorySuggestionList(payload)
        // Secret suggestion dropped automatically
        assertEquals(2, parsed.size)
        assertEquals("s1", parsed[0].id)
        assertEquals("s3", parsed[1].id)

        val afterReject = reduceMemorySuggestionDecision(parsed, "s1", BotMemorySuggestionStatus.REJECTED)
        assertEquals(BotMemorySuggestionStatus.REJECTED, afterReject.first { it.id == "s1" }.status)
        assertEquals(BotMemorySuggestionStatus.PENDING, afterReject.first { it.id == "s3" }.status)

        val afterAccept = reduceMemorySuggestionDecision(afterReject, "s3", BotMemorySuggestionStatus.ACCEPTED)
        assertEquals(BotMemorySuggestionStatus.ACCEPTED, afterAccept.first { it.id == "s3" }.status)
    }

    @Test
    fun todosPanelReducesTodoEventsAndTaskUpdateEvents() {
        var todos = emptyList<BotTodoItem>()

        // 1. Initial todo list carried inside task.update (per P04-08 / bot-s06)
        val ev1 = parseBotEvent(
            BotSseFrame(
                id = "10",
                event = "task.update",
                data = """{"task":{"id":"t1","status":"RUNNING","todos":[{"id":"td1","content":"جمع المتطلبات","status":"in_progress"},{"id":"td2","content":"تصميم الواجهة باستخدام OpenAI","status":"pending"}]}}""",
            ),
        )
        assertNotNull(ev1)
        todos = reduceBotTodoEvent(todos, ev1!!)
        assertEquals(2, todos.size)
        assertEquals(BotTodoStatus.IN_PROGRESS, todos[0].status)
        assertFalse(todos[1].content.contains("OpenAI", ignoreCase = true))

        // 2. Single incremental todo update event
        val ev2 = parseBotEvent(
            BotSseFrame(
                id = "11",
                event = "todo.update",
                data = """{"todo":{"id":"td1","content":"جمع المتطلبات","status":"completed"}}""",
            ),
        )
        assertNotNull(ev2)
        assertTrue(ev2 is BotEvent.TodoUpdate)
        todos = reduceBotTodoEvent(todos, ev2!!)
        assertEquals(2, todos.size)
        assertEquals(BotTodoStatus.COMPLETED, todos[0].status)
        assertEquals(BotTodoStatus.PENDING, todos[1].status)

        // 3. task.update carrying only todos without task object
        val ev3 = parseBotEvent(
            BotSseFrame(
                id = "12",
                event = "task.update",
                data = """{"todos":[{"id":"td1","content":"جمع المتطلبات","status":"completed"},{"id":"td2","content":"تصميم الواجهة","status":"in_progress"},{"id":"td3","content":"النشر","status":"cancelled"}]}""",
            ),
        )
        assertNotNull(ev3)
        assertTrue(ev3 is BotEvent.TodoUpdate)
        todos = reduceBotTodoEvent(todos, ev3!!)
        assertEquals(3, todos.size)
        assertEquals(BotTodoStatus.IN_PROGRESS, todos[1].status)
        assertEquals(BotTodoStatus.CANCELLED, todos[2].status)
    }

    @Test
    fun tasksScreenFiltersRunningWaitingFailedAndParsesPagination() {
        val pageJson = JSONObject(
            """
            {
              "tasks": [
                { "id": "t_run", "title": "بحث السوق", "status": "RUNNING", "progress": 50, "updatedAt": 500 },
                { "id": "t_q", "title": "مهمة مجدولة", "status": "QUEUED", "updatedAt": 400 },
                { "id": "t_wait", "title": "إرسال بريد", "status": "WAITING_APPROVAL", "updatedAt": 600 },
                { "id": "t_fail", "title": "بناء الصفحة", "status": "FAILED", "errorCode": "timeout", "resumeToken": "rt_9", "updatedAt": 300 },
                { "id": "t_done", "title": "تقرير قديم", "status": "SUCCEEDED", "updatedAt": 200 }
              ],
              "page": 1,
              "totalPages": 3,
              "nextCursor": "cur_2",
              "hasMore": true
            }
            """.trimIndent(),
        )
        val page = parseBotTasksPage(pageJson, requestedPage = 1)
        assertEquals(5, page.tasks.size)
        assertTrue(page.hasMore)
        assertEquals("cur_2", page.nextCursor)
        assertEquals(3, page.totalPages)

        val counts = countBotTasksByFilter(page.tasks)
        assertEquals(5, counts[BotTaskFilter.ALL])
        assertEquals(2, counts[BotTaskFilter.RUNNING])
        assertEquals(1, counts[BotTaskFilter.WAITING])
        assertEquals(1, counts[BotTaskFilter.FAILED])

        assertEquals(listOf("t_run", "t_q"), filterBotTasks(page.tasks, BotTaskFilter.RUNNING).map { it.id })
        assertEquals(listOf("t_wait"), filterBotTasks(page.tasks, BotTaskFilter.WAITING).map { it.id })
        val failed = filterBotTasks(page.tasks, BotTaskFilter.FAILED)
        assertEquals(1, failed.size)
        assertEquals("t_fail", failed[0].id)
        assertTrue(failed[0].canResume)
        assertEquals("rt_9", failed[0].resumeToken)
    }

    @Test
    fun mergeBotTasksPreferNewerKeepsFresherSseState() {
        val sseFresh = BotUnifiedTask(id = "t1", title = "sse", status = BotTaskStatus.RUNNING, updatedAt = 2000L)
        val serverStale = BotUnifiedTask(id = "t1", title = "server-old", status = BotTaskStatus.QUEUED, updatedAt = 1000L)
        val cachedOld = BotUnifiedTask(id = "t2", title = "old", status = BotTaskStatus.QUEUED, updatedAt = 1000L)
        val serverNew = BotUnifiedTask(id = "t2", title = "new", status = BotTaskStatus.RUNNING, updatedAt = 3000L)
        val sseOnly = BotUnifiedTask(id = "t3", title = "live", status = BotTaskStatus.RUNNING, updatedAt = 500L)

        val merged = mergeBotTasksPreferNewer(
            mapOf("t1" to sseFresh, "t2" to cachedOld, "t3" to sseOnly),
            listOf(serverStale, serverNew),
        )
        // Fresher SSE state survives an older server page; newer server wins;
        // SSE-only tasks missing from the page are kept.
        assertEquals("sse", merged.getValue("t1").title)
        assertEquals("new", merged.getValue("t2").title)
        assertEquals("live", merged.getValue("t3").title)
    }

    @Test
    fun mergeBotTasksPreferNewerWithEmptyPageKeepsCache() {
        val cached = mapOf("t1" to BotUnifiedTask(id = "t1", title = "c", updatedAt = 100L))
        assertEquals(cached, mergeBotTasksPreferNewer(cached, emptyList()))
        assertTrue(mergeBotTasksPreferNewer(emptyMap(), emptyList()).isEmpty())
    }

    @Test
    fun featureFlagsDefaultOffAndRespectOverrides() {
        assertFalse(BotFeatureFlags.isMemoryEnabled(emptyMap()))
        assertFalse(BotFeatureFlags.isTodosEnabled(emptyMap()))
        assertFalse(BotFeatureFlags.isTasksScreenEnabled(emptyMap()))

        val umbrella = mapOf("NAJE_BOT_RUNTIME" to true)
        assertTrue(BotFeatureFlags.isMemoryEnabled(umbrella))
        assertTrue(BotFeatureFlags.isTodosEnabled(umbrella))
        assertTrue(BotFeatureFlags.isTasksScreenEnabled(umbrella))

        val overrideOff = mapOf(
            "NAJE_BOT_RUNTIME" to true,
            "NAJE_BOT_MEMORY" to false,
            "NAJE_BOT_TODOS" to false,
            "NAJE_BOT_TASKS" to false,
        )
        assertFalse(BotFeatureFlags.isMemoryEnabled(overrideOff))
        assertFalse(BotFeatureFlags.isTodosEnabled(overrideOff))
        assertFalse(BotFeatureFlags.isTasksScreenEnabled(overrideOff))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class BotMemoryUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun memoryScreenFiltersByTypeAndSuggestionBarHandlesRejectWithoutSaving() {
        Lang.en = false
        var acceptedIds = mutableListOf<String>()
        var rejectedIds = mutableListOf<String>()

        rule.setContent {
            ProvideNajeColorTheme(dark = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var selectedType by remember { mutableStateOf<BotMemoryType?>(null) }
                    var suggestions by remember { mutableStateOf(sampleBotMemorySuggestions()) }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                    ) {
                        BotMemorySuggestionBar(
                            suggestions = suggestions,
                            onAccept = { sug ->
                                acceptedIds.add(sug.id)
                                suggestions = reduceMemorySuggestionDecision(suggestions, sug.id, BotMemorySuggestionStatus.ACCEPTED)
                            },
                            onReject = { sug ->
                                rejectedIds.add(sug.id)
                                suggestions = reduceMemorySuggestionDecision(suggestions, sug.id, BotMemorySuggestionStatus.REJECTED)
                            },
                            onDismissAll = { suggestions = emptyList() },
                        )
                        BotMemoryScreenContent(
                            items = sampleBotMemoryItems(),
                            selectedType = selectedType,
                            searchQuery = "",
                            loading = false,
                            comingSoon = false,
                            comingSoonMsg = null,
                            bannerError = null,
                            statusNotice = null,
                            busyIds = emptySet(),
                            exporting = false,
                            onSelectType = { selectedType = it },
                            onSearchChange = {},
                            onRefresh = {},
                            onAddClick = {},
                            onEditClick = {},
                            onDeleteClick = {},
                            onExportShare = {},
                            onExportCopy = {},
                            onDismissNotice = {},
                        )
                    }
                }
            }
        }

        rule.onNodeWithContentDescription("شو بتعرف عني").assertIsDisplayed()
        // Scroll to each target before touching it: scrolling to the header only
        // guarantees the header is on screen, and on a 400x900 test viewport the
        // suggestion buttons below it can still be outside the visible area, so
        // the click lands on nothing.
        rule.onNodeWithTag("bot_memory_suggestion_reject_sug_1").performScrollTo().performClick()
        assertEquals(listOf("sug_1"), rejectedIds)
        assertTrue(acceptedIds.isEmpty())

        rule.onNodeWithTag("bot_memory_suggestion_accept_sug_2").performScrollTo().performClick()
        assertEquals(listOf("sug_2"), acceptedIds)

        rule.onNodeWithTag("bot_memory_filter_workstream").performClick()
        rule.onNodeWithTag("bot_memory_item_mem_3").assertIsDisplayed()
    }

    @Test
    fun todosPanelAndFilteredTasksScreenSupportResume() {
        Lang.en = false
        var resumedTaskId: String? = null

        rule.setContent {
            ProvideNajeColorTheme(dark = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var filter by remember { mutableStateOf(BotTaskFilter.ALL) }
                    Column(Modifier.fillMaxSize().padding(8.dp)) {
                        BotTodosPanel(todos = sampleBotTodos())
                        BotTasksScreenContent(
                            tasks = sampleBotTasksForFilters(),
                            selectedFilter = filter,
                            loading = false,
                            loadingMore = false,
                            hasMore = false,
                            comingSoon = false,
                            comingSoonMsg = null,
                            bannerError = null,
                            statusNotice = null,
                            busyIds = emptySet(),
                            onSelectFilter = { filter = it },
                            onRefresh = {},
                            onLoadMore = {},
                            onDismissNotice = {},
                            onCancel = {},
                            onResume = { resumedTaskId = it.id },
                        )
                    }
                }
            }
        }

        rule.onNodeWithTag("bot_todos_panel").assertIsDisplayed()
        rule.onNodeWithTag("bot_tasks_filter_failed").performClick()
        rule.onNodeWithTag("bot_tasks_card_tsk_fail").assertIsDisplayed()
        rule.onNodeWithText("استئناف").performClick()
        assertEquals("tsk_fail", resumedTaskId)
    }
}
