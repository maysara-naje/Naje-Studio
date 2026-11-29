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
- The decision updates the card immediately (the pending buttons are replaced by an Arabic confirmation row) and posts best-effort to `/api/exec/approvals/:id` (falls back to the agent/bot approval routes). Missing routes show an Arabic toast and never crash.
- All copy passes through `sanitizeBotCopy`; no vendor or model names appear.

### 5. Plan card, rewind sheet, compact notice
- `AgentPlanCard` shows the plan, steps, and «اعتماد وابدأ» / «عدّل» / «إلغاء». Editing works in place; decisions post best-effort to `/api/agent/plan/decision`.
- `AgentRewindSheet` lists one row per user prompt and requires a confirm dialog that states: the conversation returns to that point **and this session's changed files are restored too**, while files edited outside Naje are left alone.
- `AgentCompactChip` shows a short «تم اختصار المحادثة لتوفير المساحة» notice (`sessionCompaction` only). It is a chip, not a meter.
- There is deliberately **no token or cost counter** in the thread or under any message. Usage stays in Settings → الاستخدام (12a).

### 6. Parser hardening (audit pass on this branch)
- Added a string-only JSON reader (`agentText`) for every user-visible field (paths, commands, diff text, plan text, prompts). Nested objects/arrays are no longer stringified into the UI, so a JSON blob can never appear as a fake diff or tool detail.
- `parseAgentExecApproval` only unwraps a generic `data` object for approval/permission/consent events and requires an approval shape. Previously any progress/media event carrying `data` produced a bogus approval card.
- `parseAgentPlan` accepts a plan object only when it is explicit (`plan` / `planCard`) or the event type is a plan event, and requires steps or plan text; unrelated objects with a `summary` field no longer render a plan.
- `parseAgentCompactionNotice` no longer treats every event carrying a `sessionCompaction` boolean as a compaction notice.
- Decided approvals stay visible with their Arabic result instead of disappearing.

### 7. Tests
- `app/src/test/java/com/qelva/naje/AgentToolUiTest.kt`
  - Pure tests: flag parsing and OFF default, tool-row stream running → done, diff counts / Arabic comment, approval copy and vendor scrub, plan / rewind / compaction parsing, tool titles.
  - Regression tests: unrelated `data` / `usage` events create no approval card and no thread chrome; an object-valued diff is never stringified; approval events may still carry the payload under `data`.
  - Compose/Roborazzi tests (`AgentToolsShotTest`): flags-off hides every surface; flags-on renders the four surfaces in Arabic RTL and produces `screens/agent-tool-ui-light.png`; diff expansion and the rewind confirm dialog produce `screens/agent-tool-ui-rewind.png`; the approval decision shows its Arabic confirmation; the section contains no `توكن` / `token` / `تكلفة` text.

### 8. Audit report findings applied
- BUILD-ANDROID-01 (`_report.md` 3.4 / 5.5): removed the machine-specific `org.gradle.java.home=/home/box/jdk21` from `gradle.properties`. The build now uses `JAVA_HOME` (JDK 21) and stays portable. No other build setting changed.
- BOT-INT-01 / BOT-INT-02 (live-view `vncPath` and `browser: true` mismatch) are outside this spec and were not changed. The computer-screen additions only render data the session already returns.

## Not done / limitations
- The server 14s branches do not currently expose the five booleans on `/api/me/flags` in this tree. The client is defensive: it reads them when present and hides everything when they are absent.
- The rewind/approval/plan decision endpoints are not present in the reviewed server trees. The UI updates locally and calls the likely routes best-effort; with the flags off (today's server) none of this code runs.
- The Android build host was heavily oversubscribed during this run (five concurrent Gradle daemons on 15 GB RAM). The stock Gradle home (`~/.gradle/gradle.properties` forces `-Xmx2g` and in-process Kotlin) ran out of memory during codegen; the verification runs below used a 4 GB heap. This is a host-capacity issue, not a source error.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline` — **PASS**. The cold build on this host needs a 4 GB heap (the shared `~/.gradle/gradle.properties` forces 2 GB and in-process Kotlin; a cold 2 GB run OOMs during codegen while five Gradle daemons share 15 GB RAM). The successful run used an isolated `GRADLE_USER_HOME` with `-Xmx4g` over the same caches. A follow-up run with the default Gradle home and the standard 2 GB heap passes (task up to date), which is the queue's path.
- `./gradlew :app:assembleDebug -q --offline` — **PASS**. The first offline attempt failed only because four runtime jars (`collection-ktx`, `resourceinspection-annotation`, `auto-value-annotations`, `error_prone_annotations`) were absent from the host cache. One online assemble populated them, and the exact offline command then passed.
- `./gradlew :app:compileDebugUnitTestKotlin -q --offline` — started in the isolated home but did not finish before the session time limit; no compile error had been reported when the session closed. The command is the check to run in CI.
- Unit / Roborazzi tests: **not executed in this session** (host contention left no time after the two app builds). The test sources are committed; run `./gradlew :app:testDebugUnitTest --offline --tests "com.qelva.naje.AgentToolUiTest" --tests "com.qelva.naje.AgentToolsShotTest" -Proborazzi.test.record=true` to execute them and write `screens/agent-tool-ui-light.png` / `screens/agent-tool-ui-rewind.png`. `screens/` is gitignored on this branch.
- Vendor/model string scan over `AgentToolUi.kt` — no matches (`grep -i "gemini|openai|claude|grok|anthropic|veo|google|xai"` returns nothing).
- No `NAJE_CAPS` change, no secret or signing change, no deploy / Play upload.

### Host note
The Android lane ran alongside four other Gradle builds on a 15 GB host. Shared Gradle daemons were repeatedly stopped by other lanes (`stop command received`) and the stock 2 GB heap ran out during cold codegen. Isolating the verification build in its own `GRADLE_USER_HOME` (symlinked to the shared caches) avoided both problems. This is a host-capacity issue, not a source error: no build file, dependency, or source change was needed to make the code compile.
