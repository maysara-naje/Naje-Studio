# Report: android-SourceLib-194 (SourceLib review findings)

**Branch:** `dec3-fix/android-SourceLib-194`
**Commit:** `e59851b` — "SourceLib: fix OOM upload read, chat resume+persist, honest delete, off-main decode, honest Workspace copy"
**Files changed:**
- `app/src/main/java/com/qelva/naje/SourceLib.kt` (+133/−30)
- `app/src/test/java/com/qelva/naje/SourceLibFixTest.kt` (new)
**Note on placement:** PROMPT.md asks for this report at
`/workspace/owner-notes/dec3-grok-fixes/reports/android-SourceLib-194.md`,
but that path is outside this session's writable roots (read-only file
system; `muse.write_file` rejects absolute paths outside the workspace; bash
writes there are sandbox-blocked) and one-time escalation is unavailable
(approval prompts disabled). The report is therefore committed in-worktree at
`reports/android-SourceLib-194.md`. To place the required copy, run from a
shell with write access:
`mkdir -p /workspace/owner-notes/dec3-grok-fixes/reports && cp reports/android-SourceLib-194.md /workspace/owner-notes/dec3-grok-fixes/reports/`

**Verification status (honest):** the full gradle suite was NOT run (forbidden by
PROMPT). A focused `./gradlew :app:testDebugUnitTest --tests
"com.qelva.naje.SourceLibFixTest"` was attempted: Gradle itself runs, but the
build fails at `:app:processDebugGoogleServices` because `google-services.json`
is gitignored and not present in this worktree (it is injected by the
pipeline). No secrets file was created to work around this (forbidden). All
"verified in code" claims below were checked by reading the referenced
symbols/call-sites; the new unit tests cover the new pure helpers and the
copy regression, and will run in the pipeline gate.

## Per-finding verdicts

### [1] HIGH — full-file `readBytes()` before size check → OOM — FIXED
Verified real: `uploadUri` read the whole stream with `readBytes()` and only
then compared `bytes.size > 15MB`.
Fix (`SourceLib.kt`, `uploadUri` + `attachChatImages`, same defect expanded):
reuse the codebase's own siblings from `Chat.kt` — declared-size pre-check via
`uriMeta(...)` (rejects before any byte is read) and a streaming capped read
via `readCapped(..., SOURCE_MAX_BYTES, ...)` which throws `"big"` past the cap,
so a lying/missing declared size still cannot OOM. `"big"` maps to the
existing 15MB error message; other read failures map to the existing
could-not-read message. New `internal const SOURCE_MAX_BYTES` +
`isSourceUploadTooLarge()` helper. `attachChatImages` got the same treatment
(15MB cap, image-specific messages).

### [2] HIGH — source chat history never loads; `chatId` never sent — FIXED (client side; server binding unverified)
Verified real: the `LaunchedEffect(activeWs)` only restored `_id`/`title`, and
`sendSourceChat` never sent any chat id nor persisted turns anywhere
(`Backend.saveMessage`/`touchChat` pattern used by WebChat was absent here).
Fix:
- After restoring `activeChatId`, load `Backend.remoteMessages(cid)` and map
  docs through the new `mapSourceChatMessage()` (blank role skipped, unknown
  role → assistant, `images`/`documentData`/`usage.charged→cost.points→points`
  restored); applied only when `messages` is still empty so in-flight turns are
  never clobbered.
- Before SSE, ensure a chat exists (`Backend.newChat("najeSource",
  prompt.take(40))` + `fsPatch` workspaceId, mirroring the rename flow) and
  send it as `chatId` in the `/api/source/chat` body.
- After the stream (success or failure), best-effort persist user turn (with
  images extra) + final assistant turn (with documentData extra, only if
  non-blank) via `saveMessage`, then `touchChat` — all inside `runCatching`
  so persistence can never break the reply UI.
- NOT verified: whether `/api/source/chat` (server) actually stores binds by
  `chatId`. If the server ignores `chatId`, resume still works via the client
  persistence above; if the server later persists by `chatId` too, duplicate
  turns could appear on reload (no server contract available in this worktree
  to dedupe against — flagged, not stubbed).

### [3] HIGH — delete reports success even on total failure — FIXED
Verified real: inner `runCatching`s swallowed every error, so the outer
`.onSuccess` toast always fired.
Fix (`handleDeleteSourceChat`): `remoteMessages` failure now throws;
per-message `fsDelete` failures are counted; `fsDelete("chats", cid)` throws;
`failed > 0` raises `error("partial")` → the failure toast fires. Only the
local `Local.deleteChat` (SharedPreferences, non-throwing by construction)
stays best-effort. Success toast + `handleNewSourceChat()` now run only when
every remote delete actually succeeded.

### [4] HIGH — base64 decode on main thread during composition — FIXED
Verified real: `remember(item.src) { decodeBase64Bitmap(...) }` (composer tray)
and `remember(dataUrl) { decodeBase64Bitmap(dataUrl) }` (user bubble) decoded
synchronously on the UI thread; `Base64.encodeToString` in `uploadUri` (2
sites) and `attachChatImages` ran on `scope.launch` = Main.
Fix: new `rememberSourceThumbnail()` composable using `produceState` +
`withContext(Dispatchers.Default)`, used at both decode sites (composer
thumbnails flow through the tray site, so all three render paths are
covered); all three `Base64.encodeToString` calls moved into
`withContext(Dispatchers.Default)`. First frame shows the placeholder icon
until decode lands — same pattern as async image loading elsewhere.

### [5] HIGH — Workspace "Create File Now" is copy+open, not creation — FIXED (honest relabel; no fake integration)
Verified real: `executeCreate()` only copies to clipboard and opens
`https://docs.new` etc.; no API call exists on this path.
Fix: relabeled, not re-plumbed — a real Drive/Docs API + OAuth binding is
server/auth work outside this Android-only worktree, and shipping a fake
"real" integration would be another fake. Tab → "نسخ وفتح في Google" /
"Copy & Open in Google"; button → same; result card (already honest: "جاهز
للصق") kept; header → "Google Workspace — Copy & Open"; entry labels
("موصلات Google…"/"Google Connectors") neutralized to "Google / Drive" /
"Google Workspace". Toast ("Content copied — opening …") unchanged, it was
already truthful.

### [6] HIGH — false "Encrypted & Secured via Google OAuth" claim — FIXED
Verified real: footer claimed Google OAuth encryption; the modal performs only
`ACTION_VIEW` + clipboard, no OAuth/token anywhere on the path.
Fix: footer now reads "يفتح Google Workspace في المتصفح — الصق المحتوى
المنسوخ" / "Opens Google Workspace in your browser — paste the copied
content" with an external-link icon instead of the check badge. No OAuth
wording remains in `SourceLib.kt` (grep-verified). The Drive-URL/SAF import
tab is untouched — that import path is genuinely functional.

## Tests added
`app/src/test/java/com/qelva/naje/SourceLibFixTest.kt` (Robolectric, `@Config(sdk=[35])`,
same style as `CostParseTest`/`SearchSourcesTest`):
- `uploadCapBoundary` — `isSourceUploadTooLarge`: −1/0/15MB → false; 15MB+1 / 300MB → true.
- `mapsUserMessageWithImagesAndUsage`, `mapsAssistantMessageWithCostPointsFallbackAndDocument`,
  `blankRoleIsSkippedAndUnknownRoleReadsAsAssistant`, `fallsBackToIdFieldThenGeneratesId` —
  cover `mapSourceChatMessage`.
- `workspaceSheetMakesNoCreationOrOAuthClaims` — regression guard: fails if any of
  `via Google OAuth`, `Create File Now`, `Instant Create & Export` (+ Arabic
  originals), `Connected directly to…`, `Google Connectors` reappear in `SourceLib.kt`.

## What was NOT done / needs pipeline
- Full gradle suite not run (PROMPT forbids; additionally blocked here by missing
  gitignored `google-services.json`). Focused test compile+run must happen in the
  pipeline gate.
- `BotUsageTest` untouched (known-failing on main, unrelated).
- No `NAJE_CAPS` change; no new dependencies; no secrets touched; no user-visible
  AI-vendor names introduced (only Google Workspace product names that were
  already in the UI; `CopyGuardTest` scans `res/` strings, which were not touched).
- Server half of [2] (`chatId`-bound persistence in `/api/source/chat`) needs a
  server-side check the reviewer already flagged.
