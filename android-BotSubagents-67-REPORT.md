# Report — android-BotSubagents-67 (BotSubagents, BotTaskCard, BrandMotionPack)

Worktree branch: `dec3-fix/android-BotSubagents-67`, commit `7d2998e`.
All 12 findings verified in source first, then fixed at root cause. No secrets touched,
no dependencies added, no `NAJE_CAPS` changes, no vendor names in user-visible copy.

## Per-finding verdicts

### [1] HIGH — transcript route / fake «transcript» — FIXED (client-side honest labeling)
`BotApi.getSubagentTranscript` already probes two real routes
(`/api/bot/subagents/:id/transcript`, fallback `/api/bot/tasks/:id/transcript`) and
degrades to `ComingSoon` + a local step fallback — the client contract is sound, so no
endpoint was invented. The fake part was the labeling, now honest:
`BotSubagentTranscriptSheet` ComingSoon branch reads
«السجل الكامل غير متاح — آخر الخطوات المستلمة:» /
"Full transcript unavailable — latest received steps:" instead of presenting fallback
entries as the transcript. (Whether the server route exists is a backend question;
the client handles both cases.)

### [2] HIGH — `hasTranscript || true` tautology — FIXED
`BotUnifiedTask.toSubagentRunOrNull` now uses
`hasTranscript || steps.isNotEmpty() || summaryAr.isNotBlank()`, exactly as suggested.
Tasks with no flag, no steps and no summary no longer show a «شو صار» button that opens
an empty/ComingSoon sheet. Tested in `BotSubagentsTest`.

### [3] HIGH — cancel ignores `cancelled` — FIXED
New pure `foldSubagentCancelResult(optimistic, res)`: `cancelled=false` returns
`NotConfirmed` and the panel reverts the optimistic cancelling card + surfaces
`cancel_not_confirmed` (with the server message when present) instead of announcing
«تم الإيقاف» while the subagent keeps running/billing. Confirmed path unchanged.
Tested in `BotSubagentsTest`.

### [4] HIGH — duplicate LazyColumn keys — FIXED
`parseBotTranscriptPage` now disambiguates repeated ids within a page
(`tool_call`/`tool_result` pairs sharing one `callId` get `#kind_n` suffixes), so
`items(filteredEntries, key = { it.id })` can no longer crash. Cross-page merging
still dedups identical ids. Tested in `BotSubagentsTest`.

### [5] HIGH — vendor names via unfiltered server copy — FIXED
`BotTaskCard` display sites now pass through `sanitizeBotCopy`: `displayTitle`,
`currentStep`, `approvalReasonAr`, step title/tool fallback. (Parse layer already
sanitized these fields and `displayTitle()` already filtered; this adds the UI-boundary
defense so any directly-constructed task is covered.) Verified in code; filter behavior
covered by `BotTaskCardLogicTest`. Central filtering already existed in
`BotUnifiedTask.displayTitle()` / `BotSubagentRun.displayTitle()`.

### [6] HIGH — uncaught exception in stream collection — FIXED
`BotBetaSheet`: flow now has `.catch {}` (sets `streamState="offline"` + banner) and
the `collect` call is wrapped in try/catch (rethrowing `CancellationException`);
`loadTasks()` is likewise guarded. The flow itself already handled IO/parse errors
internally — the gap was the collector/`listTasks` path killing the `LaunchedEffect`.
Verified in code (composable, not unit-testable).

### [7] HIGH — fake `apr_<millis>` approval id — FIXED
New pure `actionableApproval(event)`: a blank `approvalId` (with no parsed `approval`
object) yields null and the event is skipped — no fabricated request, no doomed
`decideApproval` 404, no `key()` collision. Real ids and parsed `approval` objects pass
through unchanged. Tested in `BotTaskCardLogicTest`.

### [8] HIGH — per-action ComingSoon wipes the task list — FIXED
New `comingSoonBanner()` converts a single-action `ComingSoon` (approve/deny/cancel/
resume) into a local `bannerError` (`endpoint_missing`, server messages preserved).
The screen-wide `comingSoon` flag is now only set by `listTasks`/`streamEvents`.
Verified in code; banner mapping tested in `BotTaskCardLogicTest`.

### [9] HIGH — double-tap race / no idempotency — FIXED
`busy`/`cancelling` are now set synchronously before `scope.launch` in
`BrandRevealSheet.start()`, `BrandHybridSheet.start()`, the motion-job cancel button,
kit make-default/rename/delete, `BrandSaveKitPill`, and (same-defect sibling) the
LogoPack "prepare" button. Both motion POST bodies (`brand-jobs`, `hybrid`) and the
cancel POST now carry `idempotencyKey` (repo convention per `Api.executeTool`;
reviewer wrote `idempotency_key` — server contract for either key name unverified).
All paths use try/finally to reset busy. Verified in code (composable).

### [10] HIGH — «إعادة الفحص» freezes the card — FIXED
`BrandMotionJobCard` gains `pollEpoch` in the polling `LaunchedEffect` keys; the retry
button does `warning = null; pollEpoch++` so the loop restarts with reset backoff
instead of one fire-and-forget fetch. Loop and fetch now propagate
`CancellationException` instead of swallowing it via `runCatching`. Verified in code
(composable).

### [11] HIGH — logo fetch without auth, 8MB Base64 — FIXED (client-side hardening)
`brandMotionFetch` rewritten: `brandSafeMediaUrl` pre-check, Firebase bearer header for
same-host (API) URLs via `Backend.idToken()`, `responseCode in 200..299` check,
non-image `Content-Type` rejection (allows `image/*` + `octet-stream`), 2MB cap
(`BRAND_MOTION_LOGO_CAP`, was 8MB), `ensureActive()` during reads, proper disconnect.
Callers no longer swallow `CancellationException`. The "server reads the logo itself"
variant was not verifiable from this repo (no server contract), so it was not built —
stated here instead of stubbed.

### [12] HIGH — `optString` "null" bugs — FIXED
New shared `bmStr()` (BrandMotionPack) + existing `brandStr()`/`jsonText()`
(BrandKits, now `internal`) used at every listed site: `brandMotionJobCanReveal`
(status/id/kind/kit_id), reveal-row remember key, `brandMotionUrl`,
job-card id/status/stage/text/pack, `brandMotionVideoFile` (id/mime/name/url),
`brandMotionLogoAsset` cover fallback, `brandPackJobKindOk`, LogoPack job ids (with
`brandKitIdOk` replacing the identical `PACK_JOB_ID` regex), `BrandCheckChip`/sheet
id/status + blank-id guard + issue `code`, kit swatch hex/color + font family/name
fallbacks, kit-save identity-object name (`jsonText`) and brief. `normalizeMediaUrl`
and `brandMotionError` already rejected "null" and were left as-is except switching to
`bmStr` at call sites. Covered by `BrandNullGuardTest` (9 tests).

## Tests
- Extended `app/src/test/java/com/qelva/naje/BotSubagentsTest.kt`: hasTranscript
  derivation, duplicate-callId keys, `foldSubagentCancelResult` confirm/revert/message.
- New `BotTaskCardLogicTest.kt`: approval skip/pass-through, banner mapping + fallback,
  sanitize filter spot-checks.
- New `BrandNullGuardTest.kt`: null-safe reads, kit-id guard, kit parse fallbacks,
  reveal/video/url guards, check id/code guards.
- Could NOT execute tests locally: this worktree has no `google-services.json`
  (secret-adjacent config, absent from the checkout), so `:app:testDebugUnitTest` fails at
  `:app:processDebugGoogleServices` before compiling — pre-existing environment gap,
  unrelated to these changes. No test command was run green; the pipeline gate must
  run these (`BrandNullGuardTest`, `BotTaskCardLogicTest`, `BotSubagentsTest`).
  Note: `BotUsageTest` already fails on main (pre-existing, untouched).

## Notes / deviations
- Idempotency key uses repo-convention `idempotencyKey` (as in `Backend.executeTool`),
  not the reviewer's `idempotency_key`; confirm which the server honors.
- [11]: server-side logo-read variant not implemented (no verifiable contract) —
  client hardening only.
- Single commit `7d2998e` (staged work spanned all areas; kept as one coherent commit).
