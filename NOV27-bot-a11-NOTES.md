# NOV27-bot-a11 Notes — Android Bot Plans, Usage, and Quota Queue Message

**Branch:** `nov27-bot-a11`
**Plan features:** `P11-01` (Naje Bot Plans), `P11-02` (Usage Meter + `P11-03` Budget Alerts state), `P11-07` (Cloud Quota Waiting Queue «بالدور»)

## Done

### 1. Usage Screen per Day / Bot / Feature + Alerts State (`BotUsage.kt`, `BotApi.kt`, `MainActivity.kt`, `BotTaskCard.kt`, `BotEvents.kt`)
- Added `BotUsageScreenSheet` & `BotUsageScreenContent` in `BotUsage.kt`:
  - Range selector pills (`اليوم` / `٧ أيام` / `٣٠ يوم` → `GET /api/bot/usage?range=today|7d|30d`) with refresh and clean empty/error/«قريباً» fail-closed states.
  - **Budget Alerts State (`BotBudgetAlertsCard`):** Renders server-reported budget utilization and 50% / 80% / 100% milestone chips (`OK`, `WARN_50`, `WARN_80`, `LIMIT_100`), soft-stop Arabic notice + upgrade CTA opening `PlansScreen`, plus reactive `BotUsageAlertBadge` for entry banners.
  - **KPI Summary Grid:** Displays computer minutes (including per-tier breakdown for heavy / burst / chat when reported by server), tool calls, formatted tokens, and recorded points with ledger reconciliation badge («متطابق مع دفتر الرصيد»).
  - **3 Breakdown Views:** Segmented tabs for **حسب اليوم** (`By day`), **حسب البوت** (`By bot`), and **حسب الميزة** (`By feature`) with proportional progress bars and localized Arabic/English labels.
- Wired flag-gated entry points:
  - Settings → Experimental row («استخدام البوت والحدود») in `MainActivity.kt` gated by `BotFeatureFlags.billingHubEnabled` (clears `BotUsageAlertBadge` on sign-out).
  - `BotUsageEntryBanner` + `BotUsageScreenSheet` inside `BotBetaSheet` (`BotTaskCard.kt`) gated by `BotFeatureFlags.billingHubEnabled`.
- Added `quota_queued` and `budget_soft_stop` Arabic failure-class mappings to `BotArabicErrors` in `BotEvents.kt`.

### 2. Server-Driven Bot Plan Limits Card (`BotUsage.kt`, `Plans.kt`, `BotApi.kt`)
- Built `BotPlanLimitsCard` in `BotUsage.kt` backed by `BotApi.getBotPlans()` (`GET /api/bot/plans`, fallback `GET /api/bot/plan`):
  - **Zero hardcoded limits or invented prices** (applying `_report.md` §5.4 `BILL-ANDROID-01` & `P11-01`): every tier (`Free` / `Pro` / `Max` or any server-returned tier list) and every limit (`computerMinutes`, `maxBots`, `maxRoutines`, `maxConnectors`, `storageGb`/`storageMb`, plus optional `extraLimits`) is parsed strictly from server JSON.
  - Placeholder / unset values (`null`) display «يُحدَّد لاحقاً» (`TBD`) rather than invented numbers; `-1` / `"unlimited"` renders «غير محدود» (`Unlimited`); price labels appear only when explicitly provided by the server; current usage vs limit progress bars render only when the server provides both values.
  - Missing endpoints fail closed to an Arabic «قريباً» glass card (`BotComingSoonCard`) without crashing.
- Minimal flag-gated hook in `Plans.kt` (`+10` lines): renders `BotPlanLimitsCard` inside `PlansContent()` strictly behind `BotFeatureFlags.botPlansEnabled`, with an optional «الاستخدام» button opening `BotUsageScreenSheet` when `BotFeatureFlags.usageEnabled` is ON. `NAJE_CAPS`, `PACKAGES`, `TOPUPS`, and existing Google Play Billing flows are completely untouched.

### 3. Heavy Computer «بالدور» Queue State with Position (`BotUsage.kt`, `BotComputer.kt`, `NajeComputer.kt`, `BotApi.kt`)
- Added `BotComputerQueueState`, `parseBotComputerQueueState`, `parseBotComputerQueueFromError`, and glass `BotComputerQueueCard` in `BotUsage.kt` (applying `_report.md` §4.5–4.7 truthful state requirements):
  - Displays the Arabic **«بالدور»** (`In queue`) pulsing badge, exact queue position (`دورك رقم X` / `دورك رقم X من Y`), optional server-provided ETA, refresh position button, and leave-queue action (`BotApi.leaveComputerQueue`).
- Extended `BotComputerPowerState` in `BotComputer.kt` with `QUEUED("queued")` (`بالدور` / `In queue`), updated `resolveBotComputerPowerState` so queued states never report `READY` or `SLEEPING`, updated `BotComputerPowerChip` to show `بالدور · رقم X`, and mounted `BotComputerQueueCard` inside `BotComputerControlsContent` & `BotComputerSummaryRow`.
- Minimal wiring in `NajeComputer.kt`:
  - Extended `DesktopSessionView` with `queueState` parsed via `parseBotComputerQueueState`.
  - When `NajeDesktopApi.start(...)` returns a queued payload (or throws a queued quota error JSON), `NajeComputerDesktopScreen` shows `BotComputerQueueCard` («بالدور» + position) instead of a generic error, renders the «بالدور» chip in the header, and auto-polls `BotApi.getComputerQueueStatus()` every 4 seconds until a slot frees up.
- **Hard-rule compliance:**
  - Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `AndroidManifest.xml`, `NAJE_CAPS`, or keystore/signing config.
  - All new feature flags (`NAJE_BOT_USAGE`, `NAJE_BOT_PLANS`, `NAJE_BOT_QUOTA_QUEUE`, etc.) default OFF with explicit per-flag overrides respected.
  - Arabic-first RTL glass UI with `Lang.en` toggle support throughout and zero AI model or vendor names in user-visible text.

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` currently documents `bot-s01`..`bot-s08` (`bot-s21` and `bot-s22` are not yet landed in the server worktree). Contracts were aligned with `specs/bot-s21`, `specs/bot-s22`, `NAJE-BOT-MASTER-PLAN.md` (`P11-01`, `P11-02`, `P11-03`, `P11-07`), and existing `cloudComputerRoutes.ts`:
- **Usage & Alerts (`P11-02`, `P11-03` / `bot-s21`):**
  - `GET /api/bot/usage?range=today|7d|30d&botId=` → `{ range, reconciledWithLedger?, totals: { points, computerMinutes, heavyMinutes?, burstMinutes?, chatMinutes?, toolCalls, tokens, storageGb? }, byDay: [{ date, points, computerMinutes, toolCalls, tokens }], byBot: [{ botId, botName, points, computerMinutes, toolCalls, tokens }], byFeature: [{ feature, labelAr?, labelEn?, points, computerMinutes, toolCalls, tokens }], alerts: { percentUsed?, level?, softStopped?, thresholds?: [{ percent: 50|80|100, triggered, triggeredAt? }], messageAr?, messageEn?, upgradeMessageAr?, items?: [...] } }`
- **Bot Plans (`P11-01` / `bot-s21`):**
  - `GET /api/bot/plans` (fallback `GET /api/bot/plan`) → `{ currentPlanId, configured?, noteAr?, noteEn?, plans: [{ id, nameAr?, nameEn?, isCurrent?, priceLabel?, pendingOwnerConfig?, limits: { computerMinutes, maxBots, maxRoutines, maxConnectors, storageGb, extraLimits? }, upgradeMessageAr? }], currentUsage?: { computerMinutesUsed?, botsUsed?, routinesUsed?, connectorsUsed?, storageGbUsed? }, alerts? }`
- **Heavy Computer Quota Queue (`P11-07` / `bot-s22`):**
  - `GET /api/bot/computer/queue` (fallback `GET /api/computer/queue`, then `GET /api/computer/status`) → `{ queued: true, state: "queued", queue?: { queued, position, queueLength?, estimatedWaitSec?, tier?, region?, ticketId?, messageAr?, messageEn? } }` (also parsed from flat `queuePosition`/`position` on `POST /api/computer/desktop/start` or `GET /api/computer/session/:id` or queued error responses).
  - `DELETE /api/bot/computer/queue` (fallback `POST /api/computer/queue/cancel`) → `{ ok: true }`.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Vendor/model string scan on `BotUsage.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)
- Direct JVM verification against compiled debug bytecode (`app/build/tmp/kotlin-classes/debug`):
  - `PASS: p11FeatureFlagsDefaultOffAndOverrides`
  - `PASS: usageReportPerDayBotFeatureAndAlerts`
  - `PASS: serverDrivenBotPlansZeroHardcoding`
  - `PASS: computerQuotaQueueStateAndPosition`
- Added `app/src/test/java/com/qelva/naje/BotUsageTest.kt` covering unit assertions and RTL Compose UI tests.

## Not Done / Blocked
- `./gradlew :app:testDebugUnitTest --offline` (Robolectric / JUnit / Compose test runner for `BotUsageTest.kt`) cannot resolve uncached test-only artifacts in this offline Gradle cache (same environment constraint noted in `NOV27-bot-a01-NOTES.md`..`NOV27-bot-a10-NOTES.md`). Pure logic assertions were verified directly on the JVM against compiled debug bytecode.
- Live end-to-end verification against deployed `bot-s21` / `bot-s22` server routes is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` is blocked in this non-interactive environment (`fatal: could not read Username for 'https://github.com': terminal prompts disabled` — same as `nov27-bot-a01`..`nov27-bot-a10`). All commits are cleanly recorded on local branch `nov27-bot-a11` and ready to push with `git push -u origin HEAD`.
