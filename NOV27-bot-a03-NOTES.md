# NOV27-bot-a03 Notes — Android Subagent Progress Cards & «شو صار» Transcript Viewer

**Branch:** `nov27-bot-a03`
**Plan features:** `P03-06`, `P03-11`

## Done

### 1. Parallel Subagent Cards with Arabic Status Line, Progress & Cancel ≤5s (`BotSubagents.kt`, `BotApi.kt`, `BotEvents.kt`)
- Created `app/src/main/java/com/qelva/naje/BotSubagents.kt` with glass-styled (`Modifier.najeGlass`, `NajeGlassVariant.WELL`), Arabic-first RTL UI and full English toggle (`Lang.en`) support.
- Added `BotSubagentKind` covering the full `P03` roster (`executor`, `computerUse`, `knowledge`, `research`, `build`, `studio`, `critic`, and generic `subagent`), each with distinct Arabic/English labels and icons.
- Implemented `BotSubagentParallelSection` and `BotSubagentProgressCard`:
  - Supports up to 3 parallel subagents (`BOT_SUBAGENT_MAX_PARALLEL = 3`) with a live active counter badge (`X/3`), quick horizontal overview strip, pulsing running indicator, determinate/indeterminate progress bar + `%`, budget step indicator & partial-result callout (`P03-10`), and a prominent Arabic status line well (`displayStatusLine()`).
  - Implements bounded ≤5s cancel (`BOT_SUBAGENT_CANCEL_DEADLINE_MS = 5_000L`): tapping «إيقاف» (`Cancel`) transitions immediately into optimistic «جاري الإيقاف…» state with a live 5s countdown, calls `BotApi.cancelSubagent()` using a dedicated fast-timeout `OkHttpClient` (`callTimeout = 4800ms`) wrapped in `withTimeoutOrNull(deadlineMs)`, and updates cleanly to `CANCELLED` upon confirmation.
- Extended `BotUnifiedTask` / `parseBotUnifiedTask` / `reduceBotEvent` in `BotEvents.kt` (backward-compatible default fields) so live `task.update` SSE events carry `parentTaskId`, `statusLineAr`, `statusLineEn`, `isSubagent`, `budgetExceeded`, `stepsCompleted`, `maxSteps`, `summaryAr`, and `hasTranscript` without losing them.
- Added `reduceSubagentEvent()` and `mergeSubagentRuns()` so 3 parallel subagents update independently from `/api/bot/stream` without cross-talk and preserve in-flight cancel state against stale polls.

### 2. «شو صار» Paged Transcript Sheet (`BotSubagents.kt`, `BotApi.kt`)
- Implemented `BotSubagentTranscriptSheet` («شو صار» / `What happened`) opened directly from any subagent card:
  - Glass RTL `ModalBottomSheet` with category filter chips («الكل», «الأدوات», «الخطوات», «الملاحظات»), localized tool pills, pass/fail status, duration, timestamps, «محتوى خارجي» (`External`) badge for untrusted tool output (`P01-10`), expandable long entries, and one-tap sanitized clipboard copy.
  - Supports both cursor-based (`nextCursor`) and page-based (`page`/`totalPages`/`total`) pagination via `BotApi.getSubagentTranscript()`, deduplicating merged pages cleanly via `mergeTranscriptPages()` with a «تحميل المزيد» (`Load more`) footer and «نهاية السجل» (`End of transcript`) end marker.
  - Handles missing endpoints / `not_enabled` gracefully with an Arabic «قريباً» (`BotComingSoonCard`) state — never crashes — and still renders any locally-buffered live SSE steps under an explicit «آخر الخطوات المباشرة المستلمة» header (truthful UI per `_report.md`).

### 3. Flag Gating & Minimal Edits (`BotApi.kt`, `BotTaskCard.kt`)
- Added `BotFeatureFlags.subagentsEnabled` / `isSubagentsEnabled()` (default OFF; respects explicit `NAJE_BOT_SUBAGENTS` / `NAJE_BOT_SUBAGENT_BUS` / `NAJE_BOT_SUBAGENTS_UI` overrides and falls back to `anyBotFlagEnabled`).
- Wired `BotSubagentsPanel` cleanly into `BotBetaSheet` (`BotTaskCard.kt`) behind `BotFeatureFlags.subagentsEnabled`, deriving subagent runs from both `GET /api/bot/subagents`, `GET /api/bot/tasks`, and live `GET /api/bot/stream` SSE events while avoiding duplicate rendering in the regular tasks list.
- Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `NajeComputer.kt`, `MainActivity.kt`, `NAJE_CAPS`, or `AndroidManifest.xml` (no new permissions).
- All user-visible text is scrubbed via `sanitizeBotCopy()`; zero vendor/model names appear in any UI string.

### 4. Unit & Screenshot Tests for 3 Parallel Cards (`app/src/test/java/com/qelva/naje/BotSubagentsTest.kt`)
- Added `BotSubagentsTest` covering:
  - Parsing, sorting, progress clamping, vendor-name scrubbing, and Arabic/English status lines for 3 parallel subagents.
  - Independent `reduceSubagentEvent()` folding across 3 parallel subagent IDs.
  - ≤5s cancel SLA constant (`BOT_SUBAGENT_CANCEL_DEADLINE_MS <= 5000`), optimistic cancelling state, stale-poll protection, and `CANCELLED` confirmation.
  - Cursor- and page-based transcript parsing (`parseBotTranscriptPage`), deduplicated page merging (`mergeTranscriptPages`), category filtering, and local fallback transcript generation.
  - `NAJE_BOT_*` / `NAJE_BOT_SUBAGENTS` feature-flag gating.
- Added `BotSubagentsParallelShotTest` (Robolectric + Compose UI Test + Roborazzi):
  - Renders 3 parallel subagent cards in Arabic RTL (both light & dark themes), asserts all 3 cards, status lines, progress labels (`68%`, `42%`, `85%`), «شو صار» and «إيقاف» actions, verifies click callbacks, and captures screenshots.
  - Verifies «شو صار» `BotSubagentTranscriptSheet` loads page 1 and loads page 2 via «تحميل المزيد» until «نهاية السجل».

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` did not exist yet on the server worktree (`nov27-bot-base`). Based on `/workspace/owner-notes/nov27/NAJE-BOT-MASTER-PLAN.md` (`P03-01`, `P03-06`, `P03-10`, `P03-11`) and `specs/bot-s15` / `specs/bot-s16`:
- **List subagents:** Probes `GET /api/bot/subagents?botId=&parentTaskId=&limit=` (accepts `subagents`/`runs`/`tasks`/`items`/`data` arrays) and also extracts subagent runs from `GET /api/bot/tasks` + `GET /api/bot/stream` (`task.update`) when `isSubagent`, `parentTaskId`, or a subagent `kind` is present.
- **Cancel subagent (≤5s):** Calls `POST /api/bot/subagents/:id/cancel` with a 4.8s OkHttp call timeout inside a 5s overall deadline; if 404/405/501, falls back to `POST /api/bot/tasks/:id/cancel` within the same 5s budget; if both are missing/`not_enabled`, surfaces «قريباً».
- **Paged transcript («شو صار»):** Calls `GET /api/bot/subagents/:id/transcript?cursor=&page=&limit=30` (falling back to `GET /api/bot/tasks/:id/transcript` on 404/405/501). Accepts `entries`/`messages`/`items`/`events` plus either cursor (`nextCursor`, `hasMore`) or page (`page`, `totalPages`, `total`) pagination fields.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Vendor/model string scan on `BotSubagents.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)
- Direct JVM compilation & execution of `BotSubagentsTest.kt` against compiled debug classes (`kotlin-compiler-embeddable-2.0.21` + Compose compiler plugin):
  - `TEST_COMPILE_OK` (both `BotSubagentsTest` and `BotSubagentsParallelShotTest` compile cleanly)
  - `PASS: cancelSlaEnforcesFiveSecondDeadlineAndTransitionsCleanly`
  - `PASS: subagentFeatureFlagDefaultsOffAndRespectsOverrides`
  - `PASS: reduceSubagentEventParallelIsolationVerified`
  - `PASS: sampleParallel3CardsAndPagedTranscriptVerified`

## Not Done / Blocked
- Running `./gradlew :app:testDebugUnitTest --offline` (including live Roborazzi PNG rendering) remains blocked in this offline environment because `junit:4.13.2`, `robolectric:4.14.1`, `roborazzi:1.40.1`, and `ui-test-junit4` are not present in the offline Gradle cache (same limitation noted in `NOV27-bot-a01-NOTES.md` and `NOV27-bot-a02-NOTES.md`). Both test classes compile cleanly and are ready to execute in CI/online runs.
- Live end-to-end verification against a deployed `nov27-bot-s15`/`s16` server is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` failed in this non-interactive environment (`Username for 'https://github.com'` prompt — no non-interactive GitHub credentials configured, same as `nov27-bot-a01` and `nov27-bot-a02`). All commits are cleanly recorded on local branch `nov27-bot-a03` and ready to push with `git push -u origin HEAD`.
