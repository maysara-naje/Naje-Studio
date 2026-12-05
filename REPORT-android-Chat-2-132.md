# android-Chat-2-132 (Chat-2) — 2026-12-05

Worktree: `/workspace/dec3-fix/wt/android-Chat-2-132`
Branch: `dec3-fix/android-Chat-2-132`
Commits: `179cddd` helpers + tests, `f69ec0a` Chat.kt fixes

All 15 findings were opened in real code and root-caused. None were false positives,
except [14], whose headline vulnerability was already mitigated (details below).
No `git push`, no deploys, no secrets touched, no `NAJE_CAPS` change, no vendor names
added, no new npm dependencies.

## Per finding

### [1] HIGH held + steer double execution — FIXED
Verified: busy-branch `send()` appended the same text to both `held` and `steer`;
`runPlan` consumed `steer` per tool call but never removed it from `held`, and
`handBuild` re-sent `held` as a fresh (billed) turn.

Fix: `drainSteer(steer, held)` in `runPlan` snapshots the steer queue and drops the
consumed items from `held`, so a steered message applies once. `held` still receives
the message because server-driven missions (poll loop) have no local steer consumer
and resend via `held`.

### [2] HIGH edit zeroes busy + deletes before guards — FIXED
Verified both parts: `onEdit` set `busy = false` with no cancel (old stream kept
writing); `send()` ran `removeFromAndAfter` + `deleteRemoteMessages` before the
`studioLocked`, attachment, and `SpendGuard` gates.

Fix: new `stopTurnNow()` (local cancel of `turnJob`/`missionPollJob`/`liveMission`
plus best-effort server cancel via `agentMissionCancelPath`, no chat note, `held`
preserved) is called by `onEdit`; destructive `applyPendingEdit()` moved after every
gate — after `SpendGuard` on the normal path, after `studioLocked` on the busy path
(the busy path has no other gates).

### [3] HIGH reconnect loop traps real errors up to 18 min — FIXED
Verified: `catch (e: Throwable)` retried everything (explicit SSE `"error"` events,
401/402, out-of-points), 3 min + 15 min loops without `stopReq`, `fresh()` unguarded.

Fix: `isRetryableNetworkError(e)` — only `ApiError(code == -1)` (how `Backend.raw`
wraps transport I/O), `TimeoutCancellationException`, or unwrapped `IOException`
reconnects; server rejections fail fast. Both loops check `!stopReq`; `fresh()` is
wrapped in `runCatchingCancellable` (keeps the last good project instead of crashing
the loop); user stop during the wait runs the same cancelled-mission path
(`cancelledByUser()` → `CancellationException("user-stop")`, `held` cleared,
`busy`/`liveMission` reset so `finally` does not double-clean).

### [4] HIGH mid-stream errors swallowed, truncated reply saved — FIXED
Verified: Developer/Source `onFailure` only surfaced an error when `acc` was empty;
a partial reply stayed silent and was saved to Firestore as complete.

Fix: new `else` branch — partial content keeps its text, appends `userFacingError(e)`
as a clear notice, and is marked `kind = "error"`, so the follow-up code neither
shows the empty fallback nor saves it (`remote()` is skipped for `error` kind).

### [5] HIGH ignored `remote()` ids break delete/sync — FIXED
Verified: 9 call sites ignored the returned Firestore id (only the reaction path stored it).

Fix: `tagRemoteId(msgs, id, rid)` at every site — sandbox summary, build stream,
developer/source stream, agent launch message, turn-call result, `runPlan` failure and
completion messages, plus the plain-chat user message (`sentUser` id, or last matching
user bubble on re-send). Reaction path now tags `sentUser` instead of `msgs.last()`.

### [6] HIGH full message read every 2.5 s during missions — FIXED
Verified: the poll loop called `Backend.remoteMessages(rid)` unconditionally each cycle.

Fix: `missionProgressKey(d)` (`updatedAt` + completed-step count) gates the fetch —
the thread sync runs only when the mission moved. Step/progress UI still updates every
cycle; the one-shot completion grace fetch is untouched. Dedup now uses
`isRemoteMessageKnown` (same match semantics as before).

### [7] HIGH two serial pre-calls + wrong-message emoji — FIXED
Verified: `Converse.turn` ran in every studio on most messages, and on `again == true`
`msgs.last()` could be an assistant reply receiving the reaction.

Fix: `shouldUseConverseTurn` — plain chat only (`studio == null`), first attempt only
(`!again`), same short-message thresholds. `/decide` kept (it drives build-mode
detection) but its history trimmed (last 4 → 2, 300 → 150 chars).

### [8] HIGH 25 MB in memory + Main-thread base64 — FIXED (with one documented limit)
Verified: `uriMeta`/`getType` on Main, `decodeToString` (source text branch) on Main,
`a.dataUrl()` for every build file on Main, `fileExcerpt` via `attachmentMemoryNote`
on Main, raw `bytes` retained after upload.

Fix, all in Chat.kt + ChatTurnSupport.kt:
- `uriMeta`/`getType` moved to `Dispatchers.IO` (placeholder shows a generic name first).
- Source `textBody`, build `filesArr`, developer `developerChatImages`/`developerChatFileNotes`
  all built on `Dispatchers.IO`.
- Build payload uses `buildFilePayload`: uploaded `url`/`fileId` preferred, base64
  inlined only when the upload never produced a reference.
- Excerpt captured once on a background thread after upload (`Attachment.excerpt`);
  `attachmentMemoryNote`/`attachmentAsSource` prefer it (no more Main-thread decode).
- Raw `bytes` released after upload for non-text/non-image attachments (video/pdf/zip).

Limit: text/image `bytes` are intentionally retained — excerpts, source snippets, and
the developer image payloads are built from them, and there is no equivalent server
contract change in this worktree.

### [9] HIGH Agent Plan mode forces execute — FIXED
Verified: intent mapped Plan → `"execute"` for agents and `autoExec` was true for
anything but Chat (labels: Plan=`s_8fc75cd7`, Execute=`s_7651effd`, Chat=`s_b9dae952`).

Fix: `agentIntentForMode` (Plan → `"plan_first"` always; Execute → `"execute"` only
with auto-allow/agent as before) and `agentAutoExec` (agent + Execute mode only).

### [10] HIGH held passed twice, onStop never cancels server — FIXED
Verified: `rememberQueuedActions(msgs, held, held, …)` passed `held` for both queue
params; both inline `onStop`s only cancelled local jobs (no server cancel, no
`BgTasks.finish`).

Fix: args are now `(msgs, steer, held)` so queued edit/cancel/send-now updates both
queues. All three stop paths (queued actions, message `onEdit` via `stopTurnNow`,
Composer `onStop`) now cancel the server mission and finish the task; Composer
additionally finishes the `workerId` task, clears `held`, and resets Build state as
before. Deliberate: `stopTurnNow` preserves `held` so a send-now keeps the remaining
queue for the next turn; only the explicit Composer stop wipes it.

### [11] HIGH stale cache never refreshes — FIXED
Verified: `LaunchedEffect(remoteId)` fetched only when `msgs.isEmpty()`; locally
cached chats never saw web/background-mission replies.

Fix: always fetch in background; empty thread keeps the old replace path, non-empty
threads merge only unknown messages via `toMsg` + `isRemoteMessageKnown`, then
`restoreReactions` + `persist`. Fetch failure only surfaces `attachErr` when there is
nothing to show.

### [12] HIGH artifacts re-extracted on every token — FIXED
Verified: `remember(agentMissions.toList(), msgs.toList(), …)` — the `toList()` copy
invalidated the memo on every recomposition, in every studio.

Fix: memo keyed on `msgs.size` (stable across in-place streaming updates) plus
missions/preview/tab/studio, and extraction skipped entirely outside the Agent studio.

### [13] HIGH Build preview URL wiped to null — FIXED
Verified: `LaunchedEffect(msgs.size, BuildPub.project)` assigned `null` when no URL
was ready yet, erasing the live SSE-provided URL.

Fix: `nextBuildViewUrl` — a new valid URL wins, otherwise the current URL is kept.

### [14] CRITICAL path traversal in sourceDocFiles — ALREADY-OK (plus a real overwrite gap, FIXED)
Verified: the reported pattern (`File(dir, safeName)` on raw `filename`) is NOT
present in this worktree — `sourceDocFiles` and sibling `docFiles` already sanitize
via `sanitizeArtifactFileName` and pin containment via `resolveSafeFile` (canonical
prefix check; covered by existing `ChatTurnSupportTest.pathAndUrlEncodingRejectTraversal`).
Traversal with `../`, backslashes, and NULs is neutralized, so the arbitrary-write
headline does not reproduce.

Fix for the part that WAS real: repeated downloads with the same server-supplied name
silently overwrote each other (`report.pdf` replaced prior messages' files).
`sourceDocFiles` now uses `resolveUniqueFile` (`report-1.pdf`, …) with the same
containment guarantee.

### [15] HIGH stop button disabled, send allowed while busy — FIXED
Verified: `Composer` received `onStop` but never referenced it; `ready` ignored `busy`.

Fix: `composerFace`/`composerReady` — `busy && onStop != null` shows a red stop face
that invokes `onStop()`; `ready` now requires `!busy`, so no nested sends.
One deliberate scoping note: the call site passes `busy && !detached`, so the stop
face appears when the composer is actually blocked; detached (steerable) missions keep
the send button for steering and stop via the Agent tab cancel, queued-actions stop,
or Composer `onStop` — all of which now cancel on the server ([10]).

## Tests added

- `app/src/test/java/com/qelva/naje/ChatTurnSupportTest.kt` (extended, Robolectric):
  retryable-network classification (incl. timeout vs billing/401/explicit error),
  `drainSteer` one-shot semantics, `shouldUseConverseTurn` matrix,
  Agent Plan intent/auto-exec, mission progress key, remote-message dedup,
  `nextBuildViewUrl` null-safety, composer stop face/ready, `tagRemoteId`,
  `buildFilePayload` reference-first, cached excerpt preference,
  `resolveUniqueFile` no-overwrite.

## Verification status (honest)

- Unit tests were added but NOT executed in this environment: the Gradle wrapper
  cannot provision its distribution here (read-only `~/.gradle`, no network for the
  wrapper download), and the unpacked Gradle 8.11.1 binary fails to start
  (`Could not initialize native services … libnative-platform.so`). The pipeline
  gate must run `:app:testDebugUnitTest --tests com.qelva.naje.ChatTurnSupportTest`
  once at the end; `BotUsageTest` failure on main is unrelated per the brief.
- Every fix above was verified by reading the edited code and its callers, not by a
  test run. No `FIXED` claim rests on an unverified assumption about server behavior
  beyond what `Api.kt` shows (`ApiError` codes, `-1` transport convention).
- Full `test:ci` / full Gradle suite deliberately not run, per the brief.

## Not in this worktree

- Server-side changes (steer HTTP API, plan/auto-start semantics, `afterTimestamp`
  message sync, dev image payload without base64) — client now sends less and asks
  less often, but the server contracts are unchanged.
- Retaining text/image attachment bytes by design ([8] limit above).
