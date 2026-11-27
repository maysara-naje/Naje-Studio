# NOV27-5a Summary Notes — Strong Computer (الكمبيوتر القوي)

## Done

1. **Full-screen native Computer UI opened from `+` menu (overrides `2b36c01`)**
   - Replaced the bare WebView in `NajeComputer.kt` with a native full-screen Jetpack Compose desktop screen (`NajeComputerDesktopScreen`) matching the exact HTTP & WebSocket contract of web `ComputerDesktop.tsx` / `DesktopViewer.tsx` and server `cloudComputerDesktopRoutes.ts`:
     - Session lifecycle: `POST /api/computer/desktop/start`, `GET /api/computer/session/:id` polling (2.5s), `POST /api/computer/stop`.
     - Live stream: `GET /api/computer/session/:id/view?mode=view|control` → OkHttp WebSocket (`Backend.socketUrl`) to `wsUrl` (`/api/computer/session/:id/stream?token=...`) with automatic silent token refresh (`refresh_token`) and auto-reconnect.
     - Renders incoming base64/binary JPEG frames with aspect-accurate coordinate mapping (`ContentScale.Fit`).
     - Interactive input forwarding over the control WebSocket (strictly in `control` mode after takeover): single tap (`click`), double tap (`double_click`), long press (`right_click`), direct touch scroll (`scroll`), trackpad pointer move (`move`), cursor recenter (`/recenter`), clipboard copy/paste (`/clipboard`), screenshot (`/screenshot`), and HITL safety confirmation sheet (`/confirm`).
     - Full bottom toolbar with all required tools: **Files** (`ملفات`), **Terminal** (`طرفية`), **Browser** (`متصفح`), **Keyboard** (`كيبورد`), and **Take / Return Control** (`تولَّ السيطرة` / `كمّل · إرجاع`).
   - Wired `+` menu `"الكمبيوتر القوي"` across `WebChat.kt`, `Chat.kt` (`BuildPlusPopup` and `ComposerSheet`), and `BrandStudio.kt` to open the full-screen Computer UI directly (while preserving eligibility gating & `PayGate`). Tapping the active `NajeComputerChip` pill reopens the full Computer UI; tapping `✕` disables it.

2. **Messages sent while open include `najeComputer: true`**
   - Added an integrated RTL prompt bar inside `NajeComputerDesktopScreen`.
   - Sending a prompt from the Computer screen keeps `najeComputer.enabled = true` and dispatches via the active chat's send handler (`WebChat.kt`, `Chat.kt`, `BrandStudio.kt`) so requests go with `najeComputer: true` (and falls back to `/api/computer/desktop/start` with `task` when opened standalone).
   - Fixed `Chat.kt` (`Backend.chatTurn`) to pass `najeComputer = najeComputer.enabled` instead of hardcoded `false`.
   - Updated `MsgExtrasStore.setComputerSessionId` in `ChatExtras.kt` to bind newly created session IDs to an already-open `NajeComputerDesktop`.

3. **Truthful live / connecting / error states & `_report.md` audit findings applied**
   - `NajeComputerDesktopScreen` **never** displays a "مباشر" / "Live" badge unless the WebSocket is connected and stream/frame data is active; otherwise displays explicit connecting (`جارٍ الاتصال…`), reconnecting (`إعادة الاتصال…`), or unavailable/error states with Retry / Upgrade actions.
   - Applied audit finding **BOT-INT-02** in `Bots.kt`: `Bots.acquire(id, browser = true)` now sends `{"browser": true}` to `POST /api/bots/:id/machine/acquire`.
   - Applied audit finding **BOT-INT-01** in `Bots.kt`: `BotLive` no longer assumes `vncPath` is always present. When `vncPath` is absent (matching `najeBots.ts`), it switches to the real `/api/bots/computer/*` interactive API (`screen?fresh=1`, `computer`, `shell`, `act`, `hold`) with Files, Terminal, Browser, Keyboard, Take/Return Control, tap (`click_at`), and scroll (`scroll_at`).
   - Applied truthful preview/snapshot labeling in `Bots.kt` (`BotLive` and `ComputerTab`) and `ChatExtras.kt` (`NajeComputerUseCard`): static bundled `preview/bot_screen.png` is labeled `"معاينة"` / `"Preview"` (never `"مباشر"` / `"Live"`), and `BotLive` API snapshot mode is labeled `"لقطة حية"` / `"Live snapshot"`.

## Not Done / Environment Notes

- `BotsDesk.kt` required no code changes (channels and desk panels had no live-desktop contract defects).
- Live end-to-end streaming against production Cloud Run (`NAJE_COMPUTER_ENABLED`) was not executed from this offline workspace; contract alignment was verified directly against `/workspace/naje-wt-1122/src/server/routes/cloudComputerDesktopRoutes.ts`, `DesktopViewer.tsx`, `desktopStreamGateway.ts`, and `najeBots.ts`.
- `git push -u origin HEAD` prompted interactively for GitHub HTTPS credentials (`Username for 'https://github.com':`), which are unavailable in this non-interactive sandbox. All commits are committed cleanly on local branch `nov27-5a` ready to push with credentials.

## Verification

- `./gradlew :app:compileDebugKotlin -q --offline` — **PASS**
- `./gradlew :app:assembleDebug -q --offline` — **PASS**
- Verified zero vendor/model names added to user-visible strings and `NAJE_CAPS` untouched.
