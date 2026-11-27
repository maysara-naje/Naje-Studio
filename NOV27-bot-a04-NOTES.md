# NOV27-bot-a04 Notes — Android Memory Screen, Save Suggestions, Todos Panel & Filtered Tasks Screen

**Branch:** `nov27-bot-a04`
**Plan features:** `P04-04`, `P04-05`, `P04-08`, `P04-09`

## Done

### 1. «شو بتعرف عني» Memory Screen (`BotMemory.kt`, `BotApi.kt`, `ChatMemory.kt`, `MainActivity.kt`)
- Added `BotMemoryType` (`profile` / «عني», `behavior` / «أسلوبي», `workstream` / «شغلي», `world` / «حقائق») and `BotMemoryItem` with localized source labels, read-only badge support (`brand_dna` / `agent_memory`), project/bot scope badges, and vendor-name scrubbing (`sanitizeBotCopy`).
- Implemented `BotMemoryScreenSheet` and pure `BotMemoryScreenContent` in glass RTL style (`Modifier.najeGlass`, `NajeGlassVariant.INPUT`, `NajeGlassVariant.WELL`) with full English (`Lang.en`) toggle support:
  - Filter by type with live per-type counts + instant free-text search.
  - Add new memory (`POST /api/bot/memory`) and edit existing memory (`PATCH /api/bot/memory/:id`) with category selection.
  - Delete memory (`DELETE /api/bot/memory/:id`) with confirmation and immediate removal from local state and recall.
  - Export JSON (`GET /api/bot/memory/export`, falling back to `GET /api/bot/memory?format=json&export=1` or deterministic client-side bundle of loaded items) shared via `FileProvider` (`naje-memory-export.json`) with one-tap clipboard copy fallback.
  - Client-side `BotMemorySecretFilter` (`P04-03`): blocks Luhn-valid payment card numbers, passwords/CVV/PIN, OTP codes, and API keys/tokens before sending, displaying an Arabic refusal message directing the user to Naje Vault («الخزنة»).
- Added minimal flag-gated entry points in `ChatMemory.kt` (`BotMemoryEntryBanner`), `BotTaskCard.kt` (`BotBetaSheet`), and Settings (`MainActivity.kt`), all hidden unless `BotFeatureFlags.memoryEnabled` is reported true by the server. Missing endpoints render the Arabic «قريباً» card (`BotComingSoonCard`).

### 2. Post-Conversation Save Suggestion Bar (`BotMemory.kt`, `BotApi.kt`, `BotEvents.kt`)
- Added `BotMemorySuggestion`, `parseBotMemorySuggestionList()` (which also drops any candidate failing `BotMemorySecretFilter` as defense-in-depth), and `reduceMemorySuggestionDecision()`.
- Added `BotMemorySuggestionBar` and `BotMemorySuggestionsHost`:
  - Renders 2–3 extracted candidate facts in a glass RTL bar with type badges and one-tap «احفظ» (`Save`) / «رفض» (`Reject`) / «تجاهل» (`Dismiss`) actions.
  - Accepting calls `POST /api/bot/memory/suggestions/:id/accept` (falling back to `POST /api/bot/memory` with `source = "extracted"`).
  - Rejecting calls `POST /api/bot/memory/suggestions/:id/reject` and **never** writes to memory.
- Wired `BotEvent.MemorySuggestionEvent` (`memory.suggestion` / `memory.extract` SSE events) into `BotEvents.kt` and `BotBetaSheet`.

### 3. Live Todos Panel Rendered from Todo Events (`BotMemory.kt`, `BotEvents.kt`, `BotSubagents.kt`, `BotApi.kt`, `BotTaskCard.kt`)
- Added `BotTodoStatus` (`pending` / `in_progress` / `completed` / `cancelled`), `BotTodoItem`, `parseBotTodoList()`, `mergeBotTodos()`, and `reduceBotTodoEvent()`.
- Extended `BotEvents.kt` (`BotUnifiedTask.todos`, `BotEventType.TODO_UPDATE`, `BotEvent.TodoUpdate`) so live SSE frames from both `task.update` (with `todos` array, per `bot-s06`) and dedicated `todo.update` / `todo.write` events update the checklist seamlessly.
- Built collapsible glass RTL `BotTodosPanel` showing completion progress bar (`completed/activeTotal`), highlighted `in_progress` row with «الآن» (`Now`) badge, checkmarks & strikethrough on completed/cancelled items, and wired it into `BotBetaSheet` behind `BotFeatureFlags.todosEnabled`.

### 4. Tasks & Queues Screen with Filters `running`/`waiting`/`failed` and Resume (`BotMemory.kt`, `BotApi.kt`, `BgTasks.kt`, `BotTaskCard.kt`, `MainActivity.kt`)
- Added `BotTaskFilter` (`ALL`, `RUNNING`, `WAITING`, `FAILED`), `BotTasksPage`, `parseBotTasksPage()`, `filterBotTasks()`, `countBotTasksByFilter()`, and `BotApi.listTasksPage()` supporting status filtering and cursor/page pagination (`GET /api/bot/tasks?status=&filter=&cursor=&page=&limit=`).
- Built `BotTasksScreenSheet` and `BotTasksScreenContent` with filter pills + live counts (`الكل`, `قيد التشغيل`, `بانتظار موافقة`, `فاشلة`), contextual Arabic empty states, pagination («تحميل المزيد»), live SSE updates via `BotApi.streamEvents()`, cancel (`POST /api/bot/tasks/:id/cancel`), and resume (`POST /api/bot/tasks/:id/resume` with `resumeToken`).
- Added minimal flag-gated wiring in `BgTasks.kt` (`BgTaskSheet` entry banner `BotTasksEntryBanner`), `BotTaskCard.kt` (`BotBetaSheet` filter bar + full view trigger), and `MainActivity.kt` (Settings Experimental card).
- Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `NajeComputer.kt`, `NAJE_CAPS`, or `AndroidManifest.xml` (no new permissions).

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` did not exist yet on the server worktree (`bot-s01` only present so far). Based on `/workspace/owner-notes/nov27/NAJE-BOT-MASTER-PLAN.md` (`P04-01`..`P04-09`) and `specs/bot-s05` / `specs/bot-s06`:
- **Memory CRUD & Export:** `GET/POST/PATCH/DELETE /api/bot/memory` (and `GET /api/bot/memory/export` with fallback to `GET /api/bot/memory?format=json&export=1`). Accepts `items`/`memories`/`data` arrays with `{ id, type, text, source, createdAt, updatedAt, readOnly?, scope?: { botId?, projectId? } }`.
- **Save Suggestions:** `GET /api/bot/memory/suggestions`, `POST /api/bot/memory/extract`, `POST /api/bot/memory/suggestions/:id/accept` (fallback to `POST /api/bot/memory` with `source="extracted"`), and `POST /api/bot/memory/suggestions/:id/reject`. Also accepts SSE `memory.suggestion` events.
- **Todos:** Accepts `todos` array or `todo` object inside `task.update` (per `bot-s06`) as well as dedicated `todo.update` / `todo.write` SSE events, plus optional initial load from `GET /api/bot/todos`.
- **Tasks & Queues:** `GET /api/bot/tasks?status={running|waiting|failed}&filter={...}&cursor=&page=&limit=30`, `POST /api/bot/tasks/:id/resume` (with `{ resumeToken? }`), `POST /api/bot/tasks/:id/cancel`.
- **Feature Flags:** `BotFeatureFlags` checks `NAJE_BOT_MEMORY` / `NAJE_BOT_TODOS` / `NAJE_BOT_TASKS` (default OFF; respects explicit `false` overrides and falls back to umbrella `NAJE_BOT_*`). All missing/404/405/501/503/`not_enabled` responses render Arabic «قريباً» without crashing.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Vendor/model name scan on `BotMemory.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)
- Direct JVM execution against compiled debug bytecode (`app/build/tmp/kotlin-classes/debug`):
  - `PASS: memoryParseFilterCountExportAndVendorScrub`
  - `PASS: secretFilterBlocksCardsPasswordsOtpsAndTokensWithVaultHint`
  - `PASS: suggestionsFilterSecretsAndRejectNeverSaves`
  - `PASS: todosPanelReducesTodoEventsAndTaskUpdateEvents`
  - `PASS: tasksScreenFiltersRunningWaitingFailedAndParsesPagination`
  - `PASS: featureFlagsDefaultOffAndRespectOverrides`
  - `PASS: sampleDataVerified`

## Not Done / Blocked
- Running `./gradlew :app:testDebugUnitTest --offline` (including live Robolectric Compose UI tests in `BotMemoryTest.kt`) remains blocked in this offline environment because `junit:4.13.2`, `robolectric:4.14.1`, and `ui-test-junit4` are not present in the offline Gradle cache (same limitation noted in `NOV27-bot-a01-NOTES.md`..`NOV27-bot-a03-NOTES.md`). All pure logic assertions were executed directly on the JVM against the compiled debug classes and passed.
- Live end-to-end verification against a deployed `nov27-bot-s05`/`s06` server is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` failed in this non-interactive environment (`Username for 'https://github.com'` prompt — no non-interactive GitHub credentials configured, same as `nov27-bot-a01`..`nov27-bot-a03`). All commits are cleanly recorded on local branch `nov27-bot-a04` and ready to push with `git push -u origin HEAD`.
