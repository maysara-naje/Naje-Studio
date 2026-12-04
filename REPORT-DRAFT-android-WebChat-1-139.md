# android-WebChat-1-139 (WebChat-1) — 2026-12-04

Worktree: `/workspace/dec3-fix/wt/android-WebChat-1-139`
Branch: `dec3-fix/android-WebChat-1-139`
Commits: `75aa733` source fixes, `1c0df90` tests, `37140fb` keep prior-session fixes

NOTE: this worktree already contained uncommitted fixes from an interrupted prior session
(AgentToolUi rollback APIs, Chat.kt wiring, Resume bg-job fields, plus the first half of the
WebChat.kt fixes). All of it was kept, verified finding-by-finding, and finished. Nothing was
reverted. Prior-session hunks and this session's hunks are separate commits (see above).

Verification limits (honest): the full gradle suite was NOT run (PROMPT forbids it) and even the
single focused test class could not execute here — the Android Gradle plugin (8.7.3) is not in the
local gradle cache and the sandbox has no network to fetch it (`./gradlew` fails at plugin
resolution; a writable GRADLE_USER_HOME with a copied 2 GB cache was tried, offline and online).
Every fix below was verified by reading the real code paths; new unit tests were added for the
pure helpers so the pipeline gate can execute them. `BotUsageTest` already fails on main and is
unrelated (not touched).

## Per finding

### [1] CRITICAL fake search grounding — FIXED (prior session, verified this session)
Verified: `GenSettings.body()` hardcoded `.put("enableSearchGrounding", false)`; resend path
overwrote `st.grounding` from `d.search`.
Fix (already in tree, re-checked): `body(..., enableGrounding: Boolean = grounding)`,
`.put("enableSearchGrounding", enableGrounding)`,
`autoSearch = (type == "text" || type == "general") && !enableGrounding`; resend uses
`effectiveGrounding = st.grounding || (type == "text" && d.search)` without clobbering the toggle;
`onSearch` sets `st.grounding = true` then resends, which now survives. Covered by
`bodyCarriesGroundingAndAutoSearch` in `WebChatFindingsTest`.

### [2] CRITICAL StageRuntime.send/attach — FIXED (prior session + this session)
Verified: `stageSendNow` called `send(t)` directly when `!busy`; `stageAttachNow` decoded Base64
and `decodePreview` on the Main thread with no size cap.
Fix (already in tree, re-checked + extended): send now requires an explicit confirm dialog
(`pendingStageSend`), 1.5 s cooldown (`StageBridgeGuard.checkSend`), 4000-char cap; attach checks
`MAX_ATTACHMENTS` and `MAX_DATA_URL_CHARS`, decodes on `Dispatchers.IO`, uploads via the same
`takeUri` path with 80 ms progress throttle, keeps Base64 only as fallback. This session added the
missing busy-drop toast on the confirm dialog (a confirmed stage send that lands while `busy`
no longer vanishes silently). Covered by `stageSendGuardRejectsEmptyAndBursts` and
`stageDataUrlDecodesSmallAndRejectsHuge`.

### [3] CRITICAL pendingEdit deletes history before gates — FIXED (prior session, verified)
Verified: `pendingEdit` block now runs AFTER `studioLocked`, offline, top-up, `SpendGuard`,
attachment-loading, and `requiresPhoto` gates (`WebChat.kt` ~L847), and `queueable` excludes
`pendingEdit != null`, so an edit can never be dropped into the offline outbox path either.

### [4] CRITICAL SpendConfirm resends empty input — FIXED (prior session, verified)
Verified: `spendAsk: PendingSpend?` carries the full `proceed` closure
(`send(t0, resend, ack, forceModel, asIs, retryMessageId, spendConfirmed = true)`); the dialog
calls `ps.proceed()`; the global `spendOk` flag is gone, so no sticky bypass leaks into the next
send. No remaining `spendOk` references in the file.

### [5] HIGH dead onApprove — FALSE-POSITIVE (with cleanup)
Verified: the only consumer of `onApprove` inside `WebChatMessageBubble` is `ProposalCard`,
rendered only when `m.kind == "proposal"`. Nothing in the WebChat flow ever creates a
`kind == "proposal"` message (proposals/`runPlan` live in `Chat.kt` agent-studio flow, a different
screen). So no reachable dead button exists in WebChat. Cleanup: removed the misleading explicit
`onApprove = {}` argument at the call site so it falls back to the composable default instead of
pretending to handle approval.

### [6] HIGH AgentToolApi fake routes, no rollback — FIXED (prior session + this session)
Verified: prior session added `approvalPaths()` (live `/api/bot/approvals/:id` first, URL-encoded),
per-route bodies, `decideApprovalWithSnapshot`/`restoreApproval`/`restorePlan`, and the shared
`BoundAgentTranscriptSection` (rollback + toast on failure); `Chat.kt` already used it but
`WebChat.kt` still used the raw `AgentTranscriptSection` with fire-and-forget plan calls.
Fix this session: `WebChat.kt` agent section replaced with `BoundAgentTranscriptSection`.
Limit: server-side route unification is out of scope for this Android package; the client is now
fail-closed (tries live bot route first, rolls back optimistic UI, toasts). Covered by
`approvalAndPlanSnapshotsRestore` and `approvalRoutesPreferLiveBotEndpoint`.

### [7] HIGH send-during-detached race, held/queued loss — FIXED (this session)
Verified: two `AppScope` launches could run over one `job` ref; `/decide` responses landed after
`busy` cleared (stuck `held`/`queued`); `stop` did `queued.clear()` + `clearPendingUsers()`
(converting unsent pendings to `kind = "user"`).
Fix: (a) after `/decide` returns, if `!busy && !detached` the message is sent directly
(`clearPendingUsers(matchText)` + `send(resend = true)`) instead of parked in a dead queue;
(b) `busy && detached && !aboutRunning` no longer launches a parallel job — it parks into `held`
(one job at a time, no `busy`/`detached` clobbering); (c) all stop paths (interrupt-stop ×2,
composer onStop ×1, watchdog stall) move `held` into `queued` for the existing drain instead of
deleting, and remove only the stop-command bubble instead of converting pendings to sent.
Limit: the full `bgJob`/`inlineJob` split was NOT done — `Resume.Live` gained `bgJob`/
`inlineBusy`/`bgBusy` fields (prior session) but `WebChat.kt` still drives one `job`; the race is
closed by never starting a second job, which is the smaller blast-radius fix. Not unit-covered
(needs composition); relies on the pipeline gate + review.

### [8] HIGH state leak on chatIdIn switch — FIXED (this session)
Verified: `temp`, `loading`, `input`, `pasteChip`, `held`, `queued`, `pendingEdit`,
`composerBeforeEdit`, `quote`, `hl`, the whole attachment family (`files`, `thumbs`, `prog`,
`progBytes`, `uploadErrs`, `loads`, `uploadedFiles`, `sourceUris`, `payloads`), image-edit state
(`editSrc`, `mask`, `editingMessageId`, `editInstruction`, `selectedCoord`, `inpaint*`,
`editRatio`), and `versions` were all `remember { }` without keys.
Fix: `temp` is now derived reactively (`TempChat.on && chatIdIn == null`); everything listed above
is `remember(chatIdIn)`; added `DisposableEffect(chatIdIn)` cancelling orphaned upload jobs on
chat switch / screen leave (also covers finding [14]'s cancel complaint). Left unkeyed on
purpose: settings-sheet chrome, `tmpl`, `risk`, favorites/votes (global, not per-chat).

### [9] HIGH error JSON persisted + fed to model — FIXED (prior session, verified + tested)
Verified: `shouldIncludeInModelHistory` (excludes `insufficient`/`error`/`note`/`progress` and
`__NAJE_ERROR_JSON__` text) is applied to turn `history`, `WebComposer.chatHistory`, and
`shouldPersistAssistantMessage` gates the Firestore save. Covered by
`errorAndNoteMessagesExcludedFromHistoryAndPersist`.

### [10] HIGH handback wipes server reply, drops held — FIXED (this session)
Verified: `Converse.turn` line replaced `cur.text` for any reply ≤220 chars without a code fence
(including short server texts), and `held.clear()` ran even when the task failed.
Fix: `chatReplyFromServer` flag set on the `needsClarification`/`action == "chat"` path skips the
generic line; the line is prepended, never a replacement (`blank ? line : line + "\n\n" + text`);
`held` is cleared only for the portion actually consumed (`pending0`), and pending follow-ups are
now sent even when `handback` is false (failure/abort path) instead of being deleted.

### [11] HIGH auto /api/generate billing/idempotency — FIXED (prior session, verified + tested)
Verified: continuation (1052), JSON-repair (1061), and HTML-repair paths now use
`cloneSubRequestBody` (fresh `clientMessageId`/`clientAssistantMsgId`, empty `files`) with
`usageAcc.beginSubCall()`; JSON repair calls `applyUsageAndBalance`; replacement is range-based
(`replaceJsonCodeBlock`) so repeated text outside the block is untouched; repair is skipped when
the user asked for invalid JSON. Covered by `subRequestBodyStripsIdsAndFiles`,
`turnUsageAccumulatesAcrossSubCalls`, `intentionalInvalidJsonPromptSkipsRepair`,
`jsonRepairReplacesOnlyTheMatchedBlock`.

### [12] HIGH double LiveBalance deduction — FIXED (prior session, verified + tested)
Verified: `applyUsageAndBalance` returns whether any balance envelope was applied via
`extractServerBalance` (top-level, `usage.cost.balance`, `usage.newBalance`,
`mediaAccess.balanceAfter`, `uiBillingReceipt.newBalance`); the manual `consumed` fallback runs
only when neither the `/api/generate` response nor the polled job carried a balance. Covered by
`serverBalanceExtractedFromEveryEnvelope`.

### [13] HIGH duplicate LLM calls + silent ui/document drop — FIXED (this session)
Verified: every message triggered a network `Converse.turn` (uncapped client history) plus
`Backend.decide` (which already returns `d.react`), and `ui`/`document` short follow-ups
(≤160 chars, `silent`) returned without doing the edit; the non-text branch also lacked the
`!preview` guard.
Fix: `converseTurn` is now local-only (`Converse.suggestReaction`, zero latency/cost — the
`Decide` router already judges reactions server-side); added the missing `!preview` guard; deleted
the silent-cancel block so short `ui`/`document` edits always execute. The one remaining network
`Converse.turn` per detached task is the handback completion line ([10]), which is its purpose.
Covered by `suggestReactionIsLocal`.

### [14] HIGH double upload + main-thread progress storm + silent send block — FIXED (this session)
Verified: `takeUri` stored full Base64 in `payloads` unconditionally and `sentFiles` re-sent it as
`data` alongside `url`/`fileId`; phase-2 progress posted unbounded `Main.immediate` launches;
uploads lived on `AppScope` with no cancel; `send()` returned silently while uploading.
Fix: `payloads` kept only when there is no remote `http(s)` url AND no `fileId` (preview
`preview:*` urls still keep Base64 so previews render); `sentFiles` omits `data` whenever a
remote url/fileId exists (~20 MB saved per 15 MB file); phase-2 progress throttled to 80 ms like
phase 1; uploads cancelled via `DisposableEffect(chatIdIn)` ([8]); `send()` now toasts
("wait for upload") instead of silently returning. The stage-attach path already had all of this
(prior session) and was used as the reference implementation.

### [15] HIGH crash points — FIXED (prior session, verified + tested)
Verified: no `first { }` lookups remain in `WebChat.kt`; `DELIVERY`, `chatTypeLabel` (also used for
`general`/`""`/unknown ids, `Local.addFile`, settings title), `safeSlidesCount`/`safePagesCount`
(`coerceIn`, `toIntOrNull`), and `parseAspectRatio` (rejects 0/negative/NaN, clamps 0.45–2.2)
cover all four reported sites. Covered by `chatTypeLabelNeverThrows` and
`slideAndPageCountsAreSafe`.

## Tests
New: `app/src/test/java/com/qelva/naje/WebChatFindingsTest.kt` (13 tests, Robolectric, mirrors
`CostParseTest` conventions) covering [1][2][6][9][11][12][13][15] helpers. NOT executed in this
environment (AGP 8.7.3 not cached, no network; see note at top) — must run in the pipeline gate.
No existing tests were modified. `BotUsageTest` failure is pre-existing on main and unrelated.

## Files changed (this task)
- `app/src/main/java/com/qelva/naje/WebChat.kt` — findings [2][5][6][7][8][10][13][14] (this
  session) on top of prior-session [1][2][3][4][9][11][12][15] hunks in the same file.
- `app/src/main/java/com/qelva/naje/AgentToolUi.kt` — kept prior-session rollback APIs
  (`decideApprovalWithSnapshot`, `restoreApproval`/`restorePlan`, `BoundAgentTranscriptSection`,
  `approvalPaths`/`approvalBody`).
- `app/src/main/java/com/qelva/naje/Chat.kt` — kept prior-session `BoundAgentTranscriptSection`
  wiring.
- `app/src/main/java/com/qelva/naje/Resume.kt` — kept prior-session `bgJob`/`inlineBusy`/`bgBusy`
  fields (wired into `syncFlags`/`remove`/`anyRunning`; full WebChat job split deferred, see [7]).
- `app/src/test/java/com/qelva/naje/WebChatFindingsTest.kt` — new.
