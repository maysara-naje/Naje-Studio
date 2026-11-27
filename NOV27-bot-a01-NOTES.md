# NOV27-bot-a01 Notes — Android Bot Event Stream Client, Task Cards & Arabic Errors

**Branch:** `nov27-bot-a01`
**Plan features:** `P01-03`, `P01-04`, `P01-09` (+ flag gating per `P01-05`)

## Done

### 1. Event Stream Contract, SSE Parser, Reconnect Dedupe & Arabic Errors (`BotEvents.kt`)
- Implemented typed `BotEvent` hierarchy covering the full `P01-03` stream contract: `step.start`, `step.end`, `tool.call`, `tool.result`, `approval.needed`, `task.update`, `text.delta`, `error`, plus graceful `Unknown` fallback.
- Implemented unified `BotUnifiedTask` model (`P01-04`) with statuses `QUEUED`, `RUNNING`, `WAITING_APPROVAL`, `SUCCEEDED`, `FAILED`, `CANCELLED`, step/tool progress list, `resumeToken`, and camelCase/snake_case defensive JSON parsing. Named `BotUnifiedTask` to avoid colliding with the existing `BotTask` in `Bots.kt`.
- Implemented `BotSseParser`: incremental line-by-line SSE parser handling LF/CRLF, comment heartbeats (`: ...`), multi-line `data:` concatenation, `retry:` directives, sticky `lastEventId`, and NUL-in-`id` rejection per WHATWG SSE spec.
- Implemented `BotEventDeduper`: deduplicates replayed events across reconnects using `Last-Event-ID`, handling both monotonically increasing numeric IDs and opaque string IDs in a bounded insertion-ordered set (default 512).
- Implemented `BotArabicErrors` (`P01-09`): 21 common failure classes mapped to friendly Arabic messages + actionable next-step hints (plus English equivalents when `Lang.en` is active), matching server `failureClass.ts` precedence (timeout wins over credit wording) and scrubbing any underlying vendor/model names via `sanitizeBotCopy()`.
- Implemented pure `reduceBotEvent()` reducer to fold live stream events into task card state.

### 2. Bot Network & SSE Client (`BotApi.kt` — `Api.kt` untouched)
- Created standalone `BotApi.kt` with dedicated `OkHttpClient` instances (REST + zero-read-timeout SSE), `X-Naje-Client: android` / `X-Naje-Client-Version` headers, and Firebase ID token strictly in `Authorization: Bearer` header (never in URL query strings or logs, per `_report.md`).
- Implemented `BotApi.streamEvents()` for `GET /api/bot/stream` with automatic `Last-Event-ID` reconnect, exponential backoff (honoring SSE `retry:` directive), `BotSseParser` + `BotEventDeduper`, 401 single forced-token refresh, and coroutine-cancellation socket teardown.
- Implemented unified task endpoints: `GET /api/bot/tasks`, `POST /api/bot/tasks/:id/cancel`, and `POST /api/bot/tasks/:id/resume`.
- Implemented `BotFeatureFlags` (per-user `NAJE_BOT_*` flags with 30s cache per UID, default OFF, cleared on sign-out).
- Missing/unimplemented endpoints (HTTP 404/405/501 or 503 `bots_offline`/`not_enabled`/`flag_disabled`) map cleanly to `BotApiResult.ComingSoon` / `BotStreamSignal.ComingSoon` so the UI shows an Arabic «قريباً» state and never crashes.

### 3. Glass RTL Task Card & Beta Sheet (`BotTaskCard.kt`)
- Implemented `BotTaskCard`: glass-styled (`Modifier.najeGlass`), Arabic-first RTL Compose card with pulsing status dot, status pill, determinate/indeterminate progress bar, recessed glass well showing current tool & recent steps, approval banner, friendly Arabic error + next-step box, and working Cancel (`إيقاف`) / Resume (`استئناف`) action pills.
- Implemented `BotComingSoonCard` (explicit Arabic «قريباً» state) and `BotBetaSheet` (`ModalBottomSheet`) that loads `/api/bot/tasks`, subscribes live to `/api/bot/stream`, applies `reduceBotEvent`, and handles missing endpoints gracefully.

### 4. Flag-Gated Settings Entry Point (`MainActivity.kt`)
- Minimal edit in `MainActivity.kt`: refreshes `BotFeatureFlags` alongside `UserFlags.load()`, clears on sign-out, and renders Settings → «ناجي بوت (تجريبي)» (`Naje Bot (Beta)`) **only** when `BotFeatureFlags.anyBotFlagEnabled` is `true` (server-reported `NAJE_BOT_*` flag). Hidden by default so existing users see zero change.
- Zero edits to `Api.kt`, `Chat.kt`, `WebChat.kt`, `NajeComputer.kt`, `NAJE_CAPS`, or `AndroidManifest.xml`.

### 5. Unit Tests (`app/src/test/java/com/qelva/naje/BotEventsTest.kt`)
- Added tests covering SSE parsing (multi-line data, comments, CRLF/LF, `retry:`, sticky `lastEventId`, NUL-id ignore, incremental `feedLine`/`flush`), all 8 event types + unknown/malformed handling, reconnect deduplication (numeric monotonic + opaque IDs + bounded ring + initial `Last-Event-ID`), `reduceBotEvent`, 20+ Arabic error classes + timeout precedence + vendor-name scrubbing, and `NAJE_BOT_*` flag extraction.

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` was not present yet on the server worktree at implementation time (server `nov27-bot-s01`/`s02` branches were not yet merged there). Based on `/workspace/owner-notes/nov27/NAJE-BOT-MASTER-PLAN.md` and `bot-s01`/`bot-s02` specs, we assumed and defensively support:
- **SSE stream:** `GET /api/bot/stream?botId=&taskId=` with `Accept: text/event-stream`, `Authorization: Bearer <token>`, `Last-Event-ID: <id>`. Supports event name in SSE `event:` or JSON `type`/`event` field, and event ID in SSE `id:` or JSON `eventId`/`seq`.
- **Tasks:** `GET /api/bot/tasks` returning `{ tasks: [...] }` (also accepts `items`, `data`, or a root JSON array), `POST /api/bot/tasks/:id/cancel`, and `POST /api/bot/tasks/:id/resume` (body `{ resumeToken }`). Supports both camelCase and snake_case task fields.
- **Flags:** Checks `GET /api/me/flags` first (existing server route) for any `NAJE_BOT_*` keys (flat or nested under `flags`/`botFlags`/`features`/`bot`), and falls back to probing `GET /api/bot/flags` only if none are present. Fails closed (all OFF) on 404/network failure.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (exit 0)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (exit 0)
- `BotEventsTest.kt` direct JVM compilation & execution (via cached Kotlin 2.0.21 compiler + compiled app `classes.jar`):
  - `TEST_COMPILE_OK` (full `BotEventsTest.kt` typechecks & compiles cleanly against `classes.jar`)
  - `PASS: sseParserHandlesMultilineDataCommentsCrlfRetryAndLastEventId`
  - `PASS: sseParserIncrementalFeedAndFlush`
  - `PASS: deduperPreventsDuplicatesAcrossLastEventIdReconnectNumericAndOpaque`
  - `PASS: arabicErrorsCover20PlusClassesAreVendorFreeAndTimeoutWinsOverCredits`
- `./gradlew :app:testDebugUnitTest --offline --max-workers=1` — **Blocked by offline Gradle cache** (same as `nov27-6a`: `junit:4.13.2`, `robolectric:4.14.1`, `roborazzi:1.40.1`, `ui-test-junit4` are not in the offline cache). The full Robolectric-backed JSON tests (`parseBotEvent`, `reduceBotEvent`, `BotFeatureFlags.extractBotFlags`) compile cleanly and are ready for online/CI runs.
- Note: Symlinked gitignored `app/google-services.json -> /workspace/naje-android/app/google-services.json` locally so `:app:processDebugGoogleServices` could run in this fresh worktree (untracked/gitignored, never committed).

## Not Done / Blocked
- Running the full Gradle `:app:testDebugUnitTest` task requires online artifact resolution for JUnit/Robolectric/Roborazzi jars.
- End-to-end live streaming test against a deployed `nov27-bot-s01`/`s02` server is out of scope per hard rules (no deploy/Cloud Run changes).
- `git push -u origin HEAD` failed in this non-interactive environment (`fatal: could not read Username for 'https://github.com': terminal prompts disabled` — no non-interactive GitHub credentials configured). All commits are cleanly recorded on local branch `nov27-bot-a01` and ready to push with `git push -u origin HEAD`.
