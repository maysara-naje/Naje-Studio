# NOV27-bot-a02 Notes — Android Computer Controls (Hold Screen, Sleep/Wake, Restore, Port Preview)

**Branch:** `nov27-bot-a02`
**Plan features:** `P02-05`, `P02-08`, `P02-09`, `P02-12` (+ `P02-04` snapshot restore)

## Done

### 1. Session Power State Chip «نايم / عم يصحى / جاهز» (`BotComputer.kt`, `BotApi.kt`, `NajeComputer.kt`)
- Implemented `BotComputerPowerState` (`SLEEPING` = «نايم», `WAKING` = «عم يصحى», `READY` = «جاهز») with English toggle support (`Sleeping` / `Waking up` / `Ready`) and truthful mapping via `resolveBotComputerPowerState(...)` from `GET /api/computer/session/:id` and `GET /api/computer/status` (`state`, `bootPhase`, `streamReady`, `session`).
- Per `_report.md` truthfulness rules, the chip never displays «جاهز» when an error is present, no session exists, or the stream/boot phase is still acquiring/opening.
- Added `BotComputerPowerChip` (glass-styled RTL chip with animated pulse dot while «عم يصحى») and Wake action (`POST /api/computer/wake`) when «نايم».

### 2. «أنا بتحكم» / «رجّع السيطرة» Toggle Wired to Held Endpoint (`BotComputer.kt`, `BotApi.kt`, `NajeComputer.kt`)
- Added `BotApi.getComputerHoldState()` (`GET /api/bots/computer`) and `BotApi.setComputerHeld(held, sessionId)` (`POST /api/bots/computer/hold` with `{ held, sessionId? }`).
- Implemented `BotHoldControlPill` («أنا بتحكم» / «رجّع السيطرة» with English equivalents) in `BotComputer.kt`.
- Wired `NajeComputer.kt` (when `BotFeatureFlags.computerControlsEnabled` is active) so toggling «أنا بتحكم» / «رجّع السيطرة» updates `/api/bots/computer/hold` and synchronizes with desktop `takeover`/`handback` when a live stream is connected.

### 3. Restore from Snapshot & «صلّح كمبيوتري» with Confirm Dialogs (`BotComputer.kt`, `BotApi.kt`)
- Added `BotApi.listComputerSnapshots()`, `BotApi.restoreComputerSnapshot()`, and `BotApi.repairComputer()`.
- Enhanced `BotApi` missing/disabled detection so HTTP 404/405/501/503 or `not_enabled` / `flag_disabled` / `computer_disabled` responses (including HTTP 200 `{ ok: false, error: "not_enabled" }` or `{ status: "not_enabled" }`) resolve cleanly to `BotApiResult.ComingSoon` (Arabic «قريباً» banner — never crashes).
- Built Arabic-first glass confirmation dialogs `BotRestoreSnapshotDialog` (with snapshot selector when snapshots are available, defaulting to `"latest"`) and `BotRepairComputerDialog` («صلّح كمبيوتري», explaining `/home` preservation and displaying sanitized `lostItems` report on success).
- Accessible both from `NajeComputer.kt` (overflow menu + session info sheet) and from Settings → «ناجي بوت (تجريبي)» (`BotBetaSheet` → `BotComputerSummaryRow` → `BotComputerControlsSheet`).

### 4. In-App Port Preview Viewer (`BotComputer.kt`, `BotApi.kt`, `NajeComputer.kt`)
- Added `BotApi.getPortPreview(port, sessionId)` (`GET /api/computer/preview/:port`) with client-side port range validation (`1..65535`).
- Added quick port chips (`:3000`, `:5173`, `:8080`, `:8000`), session-reported preview links, and custom port entry in `BotComputerControlsContent`.
- Implemented `BotPortPreviewDialog`: hardened full-screen in-app WebView viewer with RTL glass toolbar, port badge, sanitized host display (strips signed query tokens), back/forward/reload, copy link, open in browser, progress bar, error retry state, and `onRenderProcessGone` crash recovery.
- Security hardening per `_report.md`: `validatePortPreviewUrl()` enforces `https://` (or same-host `http://` only when `API_BASE` is `http://`), blocks `javascript:`, `file:`, `content:`, `data:`, `intent:` and private/loopback/metadata IPs (`127.*`, `10.*`, `169.254.*`, `192.168.*`, `localhost`), disables WebView file/content access and mixed content, and never injects Firebase tokens into preview hosts or prints signed tokens to logs.

### 5. Minimal Edits & Flag Gating
- New UI lives in `BotComputer.kt`; network lives in `BotApi.kt`.
- Minimal flag-gated hooks in `NajeComputer.kt` and `BotTaskCard.kt` gated by `BotFeatureFlags.computerControlsEnabled` (defaults OFF unless server reports `NAJE_BOT_*` flag for the user; respects explicit `NAJE_BOT_COMPUTER_CONTROLS` / `NAJE_BOT_COMPUTER` / `NAJE_BOT_COMPUTER_TOOLS` overrides).
- Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `MainActivity.kt`, `NAJE_CAPS`, or `AndroidManifest.xml` (no new permissions).
- Verified zero vendor/model names in user-visible strings (`sanitizeBotCopy()` applied to server responses).

### 6. Unit Tests (`app/src/test/java/com/qelva/naje/BotComputerTest.kt`)
- Added unit tests for power-state mapping (`نايم`/`عم يصحى`/`جاهز`), current + future session JSON parsing, repair/snapshot vendor-name scrubbing, port preview URL safety & token redaction, `not_enabled` handling, and `NAJE_BOT_*` feature-flag gating.

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` did not exist yet on the server worktree (`nov27-bot-base`). Based on existing server routes (`cloudComputerRoutes.ts`, `cloudComputerDesktopRoutes.ts`, `najeBots.ts`) and `/workspace/owner-notes/nov27/NAJE-BOT-MASTER-PLAN.md` (`P02-04`, `P02-05`, `P02-08`, `P02-09`, `P02-12`):
- **Session / power status:** Uses existing `GET /api/computer/session/:id` and `GET /api/computer/status`, defensively supporting both current `state`/`bootPhase`/`streamReady` fields and future `powerState`/`sleepState`/`idleShutdownMinutes`/`disk`/`previews`/`snapshots` fields.
- **Wake:** Assumes `POST /api/computer/wake` (falls back to «قريباً» if missing/`not_enabled`).
- **Held toggle:** Uses existing `GET /api/bots/computer` (`held`) and `POST /api/bots/computer/hold` (`{ held, sessionId? }` -> `{ held }`), plus sync with existing desktop `takeover`/`handback` when live.
- **Snapshots & Restore:** Assumes `GET /api/computer/snapshots` and `POST /api/computer/restore` (`{ snapshotId, sessionId? }`), treating `not_enabled`/404/501/503 as «قريباً».
- **Repair:** Assumes `POST /api/computer/repair` (`{ preserveHome: true, sessionId? }`), parsing `preservedHome` and `lostItems` and treating `not_enabled`/404/501/503 as «قريباً».
- **Port Preview:** Uses plan route `GET /api/computer/preview/:port` (`P02-09`), accepting `url` / `previewUrl` / `signedUrl` (absolute HTTPS or relative path resolved against `API_BASE`).

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Direct JVM compilation & execution against compiled debug classes (`kotlin-compiler-embeddable-2.0.21`):
  - `TEST_COMPILE_OK` (`BotComputerTest.kt` compiles cleanly against `app/build/tmp/kotlin-classes/debug`)
  - `PASS: powerStateMapsSessionApiStatesTruthfullyToArabicChips`
  - `PASS: portPreviewUrlValidationEnforcesSafeSchemesAndBlocksPrivateIps`
  - `PASS: featureFlagGatingBehavesCorrectly`
  - `PASS: notEnabledDetectionBehavesCorrectly`
- Vendor/model string scan across `BotComputer.kt` and `BotApi.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)

## Not Done / Blocked
- Full Gradle `:app:testDebugUnitTest --offline` remains blocked by missing JUnit/Robolectric jars in the offline Gradle cache (same environment limitation noted in `NOV27-bot-a01-NOTES.md`).
- Live end-to-end verification against a deployed server is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` failed in this non-interactive environment (`fatal: could not read Username for 'https://github.com': terminal prompts disabled` — no non-interactive GitHub credentials configured). All commits are cleanly recorded on local branch `nov27-bot-a02` and ready to push with `git push -u origin HEAD`.
