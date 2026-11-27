# NOV27-bot-a06 Notes — Android Routines Screen

**Branch:** `nov27-bot-a06`
**Plan features:** `P06-10`, `P06-09`, `P06-11` (plus natural-language schedule/timezone `P06-02` & webhook URL copy `P06-06`)

## Done

### 1. List / Create / Edit / Pause / Resume / Delete Routines with Natural-Language Schedule & Timezone (`BotRoutines.kt`, `BotApi.kt`, `MainActivity.kt`, `BotTaskCard.kt`, `Bots.kt`)
- Added `BotFeatureFlags.routinesEnabled` / `isRoutinesEnabled()` in `BotApi.kt` checking `NAJE_BOT_ROUTINES`, `NAJE_BOT_ROUTINE_TRIGGERS`, and `NAJE_BOT_SCHEDULER` (default OFF; explicit `false` overrides umbrella `NAJE_BOT_*`; falls back to `anyBotFlagEnabled`).
- Added routines network methods in `BotApi.kt`:
  - `listRoutines()` (`GET /api/bot/routines`)
  - `createRoutine()` (`POST /api/bot/routines`)
  - `updateRoutine()` (`PATCH /api/bot/routines/:id`, with `PUT` fallback on `405`)
  - `pauseRoutine()` (`POST /api/bot/routines/:id/pause`, fallback `PATCH /api/bot/routines/:id { enabled: false, status: "paused" }`)
  - `resumeRoutine()` (`POST /api/bot/routines/:id/resume`, fallback `PATCH /api/bot/routines/:id { enabled: true, status: "active" }`)
  - `deleteRoutine()` (`DELETE /api/bot/routines/:id`)
  - `listRoutineRuns()` (`GET /api/bot/routines/:id/runs?limit=50`)
  - All endpoints fail closed to `BotApiResult.ComingSoon` (Arabic «قريباً») on `404`/`405`/`501`/`503` or `not_enabled`/`feature_disabled` — never crashing.
- Built glass RTL `BotRoutinesScreenSheet`, pure Compose-testable `BotRoutinesContent`, `BotRoutineCard`, and `BotRoutineEditorSheet` in `BotRoutines.kt`:
  - Search input + filter pills with live counts (`الكل`, `شغّالة`, `متوقّفة`, `Webhook`).
  - Trigger type selector: Recurring schedule (`schedule`), One-shot reminder (`one_shot`), Signed webhook (`webhook`), and Watch (`watch`, with URL validation).
  - Natural-language schedule input with Arabic/English quick presets (`كل يوم ٨ الصبح`, `كل خميس ٩ الصبح`, `أول يوم بكل شهر`, `كل ساعتين`, `بعد ساعتين`, `بكرا ٨ الصبح`), live parsed hint (`describeScheduleHint`), and 5-field cron support.
  - IANA timezone selector & editable field (`BOT_ROUTINE_TIMEZONES`, defaulting to device IANA zone or `Asia/Hebron`) with `isValidIanaTimezone()` validation.
  - Pause/resume toggle, edit sheet, and delete confirmation dialog.
- Wired minimal flag-gated entry points in `MainActivity.kt` (Settings Experimental card), `BotTaskCard.kt` (`BotBetaSheet`), and `Bots.kt` (bot settings routines section). All new entries remain hidden unless the server enables `NAJE_BOT_*` flags.
- Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `NajeComputer.kt`, `NAJE_CAPS`, or `AndroidManifest.xml` (no new permissions).

### 2. Run History (Last 50) & Budget Fields (`P06-09`, `P06-11`)
- Added `BotRoutineBudget` (`dailyCap`, `monthlyCap`, `dailySpent`, `monthlySpent`, `autoPauseOnCap`, `exceeded`) with ratio/exceeded helpers and client-side validation (`monthlyCap >= dailyCap`, positive numbers or blank for unlimited).
- Added daily/monthly budget cap numeric inputs and auto-pause switch inside `BotRoutineEditorSheet`, and `BotRoutineBudgetStrip` color-coded progress bars + auto-pause alert banner on `BotRoutineCard` and inside the run history sheet.
- Added `BotRoutineRunRecord`, `BotRoutineRunStatus`, `BOT_ROUTINE_RUNS_MAX = 50`, `normalizeRoutineRuns()` (sorted newest-first, capped at 50), `summarizeRoutineRuns()`, and `BotRoutineRunsSheet` / `BotRoutineRunsContent`:
  - Displays last 50 runs with summary stats (runs/50, succeeded, failed, total cost in points), filter pills (`الكل`, `نجحت`, `فشلت`), duration, cost, summary, and scrubbed Arabic error + next-step hint cards.
  - Falls back to embedded `recentRuns` if available or shows Arabic «قريباً» if the `/runs` endpoint is not yet mounted.

### 3. Copy Webhook URL for Webhook Routines (`P06-06`)
- Added `resolveRoutineWebhookUrl()` supporting explicit server `webhookUrl`, relative `webhookPath`, or canonical `${API_BASE}/api/bot/hooks/${id}` for webhook routines (returns `null` for non-webhook routines).
- Added `copyRoutineWebhookUrl()` using `ClipboardManager` + localized Toast confirmation, plus `BotRoutineWebhookUrlBox` rendering an explicit LTR monospace URL well inside the RTL layout, HMAC signature header hint (`X-Naje-Signature`), and one-tap **«نسخ الرابط» / «Copy URL»** button with inline **«تم النسخ» / «Copied»** feedback on both `BotRoutineCard` and `BotRoutineEditorSheet`.

### 4. Arabic-First RTL, English Toggle & Zero Vendor Names
- All user-visible copy is Arabic-first RTL with full `Lang.en` toggle support.
- All dynamic routine names, goals, schedule text, paused reasons, run summaries, and error messages pass through `sanitizeBotCopy()` so zero model or vendor names appear.

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` currently documents `bot-s01`..`bot-s03` (`bot-s09`/`bot-s10` are not yet landed on the server worktree). Based on `NAJE-BOT-MASTER-PLAN.md` (`P06-01`..`P06-11`), `specs/bot-s09`, and `specs/bot-s10`:
- **Management CRUD:** `GET /api/bot/routines`, `POST /api/bot/routines`, `PATCH /api/bot/routines/:id` (fallback `PUT`), `POST /api/bot/routines/:id/pause` & `/resume` (fallback `PATCH { enabled, status }`), `DELETE /api/bot/routines/:id`.
- **Schedule & Timezone Payload:** Sends `schedule`, `scheduleText`, `naturalSchedule`, optional `cron` (when 5-field cron detected), `timezone`, and `zone` (IANA, default `Asia/Hebron`). Parses both new `bot_routines` and legacy `every=hour|day` + `hour` shapes.
- **Budget Payload:** Sends nested `budget: { dailyCap, monthlyCap, autoPauseOnCap }` alongside top-level `dailyBudgetCap` / `monthlyBudgetCap`; reads `budget.*` or top-level `dailyCap`/`monthlyCap`/`dailySpent`/`monthlySpent`/`budgetExceeded`/`pausedReason`.
- **Run History:** `GET /api/bot/routines/:id/runs?limit=50` accepting `{ runs | items | history | data: [...] }` with `startedAt`/`at`, `status`, `cost`/`creditsUsed`/`points`, `durationMs`, `summary`/`note`, `errorAr`, `nextStepAr`.
- **Webhook URL:** Accepts `webhookUrl` / `webhook_url` / `webhook.url` / `webhookPath` / `webhook.path`, defaulting to `${API_BASE}/api/bot/hooks/:routineId` per `bot-s10` (`POST /api/bot/hooks/:routineId` with HMAC signature header).

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Vendor/model string scan on `BotRoutines.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)
- Direct JVM verification against compiled debug bytecode (`app/build/tmp/kotlin-classes/debug`):
  - `PASS: draftValidationScheduleZoneAndBudget`
  - `PASS: runHistoryLast50AndSummary`
  - `PASS: budgetCapsAndRatios`
  - `PASS: webhookUrlResolution`
  - `PASS: routinesFeatureFlagsDefaultOffAndOverrides`
  - `PASS: sampleRoutinesAndCrudReducers`

## Not Done / Blocked
- Running `./gradlew :app:testDebugUnitTest --offline` (including Robolectric Compose UI tests in `BotRoutinesTest.kt`) remains blocked in this offline environment because test runner dependencies (`junit`/`robolectric`/`ui-test-junit4`) are not cached offline (same environment limitation noted in `NOV27-bot-a01-NOTES.md`..`NOV27-bot-a05-NOTES.md`). All pure logic assertions were executed directly on the JVM against compiled debug bytecode and passed.
- Live end-to-end verification against deployed `nov27-bot-s09`/`s10` endpoints is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` is blocked in this non-interactive environment (`fatal: could not read Username for 'https://github.com'` — no non-interactive GitHub credentials configured, same as `nov27-bot-a01`..`nov27-bot-a05`). All commits are cleanly recorded on local branch `nov27-bot-a06` and ready to push with `git push -u origin HEAD`.
