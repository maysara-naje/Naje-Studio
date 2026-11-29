# nov27-17a-computer-use-android — notes

## What was done
- New `BotComputerUse.kt` adds the server-gated computer-use surfaces:
  - `computer.handoff` (`sign_in` / `one_time_code`) banner in the live desktop; auto-takeover once the stream is actually live, and the existing «رجّع السيطرة» path is the way out (clears the banner and shows the existing «رجعت السيطرة لناجي…» toast).
  - Compact chat card for the handoff with a tap-to-open computer action (only when the event carries a session id).
  - Screenshot/thumbnail events render as small RTL cards in the transcript («لقطة من الكمبيوتر»), tap opens a full-size preview. Empty/unsafe/private-host payloads are skipped silently.
  - Browser/computer approval cards with «اسمح» / «ارفض» / «خلّيني أتحكم»; «اسمح»/«ارفض» use `POST /api/bot/approvals/:id` when an approval id is present, otherwise the card shows the Arabic «قريباً» toast. «خلّيني أتحكم» opens the computer and calls the existing hold API.
  - Computer/subagent progress rows in chat and an overlay pill on the live screen, with «إلغاء» wired to `POST /api/bot/tasks/:id/cancel` (hidden when no task id/cancel support).
  - Tapping the live screen during a handoff opens the existing on-screen keyboard panel and focuses its input.
- Flag parsing: `parseBotComputerFlag` reads `computerUse` / `computer_use` / `NAJE_BOT_COMPUTER_USE` / `computerBrowser` / `computerPersistProfile` from config/me, status JSON, or stream payloads (flat, nested, boolean, or `{enabled:true}`). `BotComputerUseFeed.enabled` has no fallback to unrelated `NAJE_BOT_*` flags; explicit `false` always wins.
- `BotComputerStatus` and `DesktopSessionView` now carry the optional server `computerUse` flag so opening the controls/screen also refreshes the gate.
- Chat + WebChat chat streams and the bot task event stream feed the shared `BotComputerUseFeed`; the two chat bubbles render the extras.
- `BotEvent.Unknown` now keeps its raw JSON so untyped `computer.*` events on the bot stream can be parsed without adding new typed events.

## Assumptions (server worktree has no new events yet)
- Event names follow `17s-computer-use-agent`: `computer.handoff`, `computer.screenshot` / `computer.thumbnail`, `computer.progress`, `computer.approval`, plus generic `approval.needed` for browser tools. Parsing is liberal and also accepts `computer_*` spellings, nested `data`/`payload`/`computer` envelopes, and `task.update`/`tool.call` events whose kind/tool mentions computer/browser/desktop.
- Screenshot payload may be `imageBase64`, `thumbnailBase64`, `screenshotBase64`, `imageUrl`/`url`/`screenshotUrl` (relative `/api/...` allowed through the existing safe-URL validator). Only images are accepted; no cookies, HAR, or profile files are requested or cached.
- Approval detection treats `browser`, `computer`, `desktop`, `computer_use`, `vault_fill`, and any tool name containing those words as computer-use; email/connector approvals are untouched.
- On the server, the hold/takeover lock is expected to move toward the user when the handoff event is emitted (per the 17s spec). The client still calls the existing takeover endpoint to be safe.

## Screens touched
- `NajeComputer.kt` — full-screen live desktop (banners, auto-takeover, keyboard focus, progress/approval overlays).
- `BotComputer.kt` — status/controls sheet (flag observation and status model).
- `Chat.kt`, `ChatExtras.kt` (WebChat bubble) — transcript extras call.
- `BotApi.kt` — strict computer-use flag helper.
- `BotEvents.kt`, `BotTaskCard.kt` — raw event retention + feed ingestion.
- New: `app/src/main/java/com/qelva/naje/BotComputerUse.kt`, `app/src/test/java/com/qelva/naje/BotComputerUseTest.kt`.

## Not done / limits
- No server worktree changes (the events/endpoints are assumed from the 17s specs).
- No new dangerous permissions, no noVNC asset changes, no `NAJE_CAPS` changes.
- The screenshot/approval/progress surfaces are intentionally hidden when the server flag is off; the pre-existing full computer controls keep their existing gating.
- Compile/test status is recorded below after the build run.
