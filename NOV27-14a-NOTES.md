# NOV27-14a Notes — Agent tool rows, diffs, approvals, plan, rewind

**Branch:** `nov27-14a-agent-tool-ui`
**Base:** `15fcda9dd3bf6741faff8a97110b87c8b62f939b`

## Done

### 1. Server-driven flags with a safe OFF default (`AgentToolUi.kt`)
- Added `AgentUiFlags` reading `applyPatch`, `execApprovals`, `sessionCompaction`, `checkpoints`, and `planMode` from `GET /api/me/flags`.
- Accepts camelCase, snake_case, and `NAJE_*` spellings, plus nested `flags` / `features` / `agent` / `capabilities` objects.
- Every flag starts false. If the server omits a flag, that surface stays hidden.
- `MainActivity` refreshes the flags with the existing `UserFlags` / `BotFeatureFlags` load, clears them on sign-out, and enables all surfaces only for the debug `agent-tools` preview screen.
- No `NAJE_CAPS` change and no new permission.

### 2. Tool rows (`AgentToolUi.kt`, `Chat.kt`, `WebChat.kt`, `NajeComputer.kt`)
- Compact Arabic-first row per tool with status running / done / failed / waiting for approval, short titles («تعديل ملف»، «أمر في الطرفية»، «قراءة ملف»، «بحث»، «تصفح الويب»), and tap-to-expand details (command / path / output).
- `AgentActivityFeed.ingest()` folds the existing chat and Developer/Build SSE events, plus `tool.call` / `tool.result` / `step.*` shapes from the bot-a01 contract. No extra socket is opened.
- Computer sessions can carry `toolRows` / `toolEvents`; those render as a compact dark strip under the live screen header. Subagent work stays on the bot-a03 cards.

### 3. Diff review
- `parseAgentDiffFiles()` accepts a single diff object, `diffs` / `changes` / `files` arrays, and hunk arrays. It counts +/- lines when the server does not send counts.
- `AgentDiffCard` shows the file path, additions/deletions, and an expandable unified diff. Code lines render LTR in a monospace font so Arabic comments stay in the correct bidi order.
- Viewing only: there is no share/save/off-device action.

### 4. Exec approval card
- `AgentApprovalCard` shows the command or path, the reason, and exactly:
  - «السماح مرة»
  - «السماح دائماً في هذا المشروع»
  - «رفض»
- The decision updates the local row immediately and posts best-effort to `/api/exec/approvals/:id` (falls back to the agent/bot approval routes). Missing routes show an Arabic toast and never crash.
- All copy passes through `sanitizeBotCopy`; no vendor or model names appear.

### 5. Plan card, rewind sheet, compact notice
- `AgentPlanCard` shows the plan, steps, and «اعتماد وابدأ» / «عدّل» / «إلغاء». Editing works in place; decisions post best-effort to `/api/agent/plan/decision`.
- `AgentRewindSheet` lists one row per user prompt and requires a confirm dialog that states: the conversation returns to that point **and this session's changed files are restored too**, while files edited outside Naje are left alone.
- `AgentCompactChip` shows a short «تم اختصار المحادثة لتوفير المساحة» notice (`sessionCompaction` only). It is a chip, not a meter.
- There is deliberately **no token or cost counter** in the thread or under any message. Usage stays in Settings → الاستخدام (12a).

### 6. Tests
- `app/src/test/java/com/qelva/naje/AgentToolUiTest.kt`
  - Pure tests: flag parsing and OFF default, tool-row stream running → done, diff counts / Arabic comment, approval copy and vendor scrub, plan / rewind / compaction parsing, tool titles.
  - Compose/Roborazzi tests (`AgentToolsShotTest`): flags-off hides every surface; flags-on renders the four surfaces in Arabic RTL and produces `screens/agent-tool-ui-light.png`; diff expansion and the rewind confirm dialog produce `screens/agent-tool-ui-rewind.png`; the section contains no `توكن` / `token` / `تكلفة` text.

## Not done / limitations
- `./gradlew :app:testDebugUnitTest --offline` cannot resolve `junit:4.13.2`, `robolectric:4.14.1`, `roborazzi:1.40.1`, and `ui-test-junit4` in this offline cache (same limitation as bot-a01 / bot-a03). The test sources are added and compiled in CI/online runs.
- The server 14s branches do not currently expose the five booleans on `/api/me/flags` in this tree. The client is defensive: it reads them when present and hides everything when they are absent.
- The rewind/approval/plan decision endpoints are not present in the reviewed server trees. The UI updates locally and calls the likely routes best-effort; with the flags off (today's server) none of this code runs.
- Audit findings BOT-INT-01 / BOT-INT-02 (live-view `vncPath` and `browser: true` mismatch) are outside this spec and were not changed. The new computer-screen additions only render data the session already returns.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline` — see final run below.
- `./gradlew :app:assembleDebug -q --offline` — see final run below.
- Vendor/model string scan over `AgentToolUi.kt` — no matches.
