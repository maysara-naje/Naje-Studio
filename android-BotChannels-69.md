# Report: android-BotChannels-69 (BotChannels, BotRoutines, BrandSocialPack)

Worktree: `dec3-fix/android-BotChannels-69`. 4 commits on the branch, no push.
Full `:app:testDebugUnitTest` suite NOT run per instructions; focused classes
`BotChannelsTest`, `BotRoutinesTest`, `BrandSocialPackTest` run locally.
Local build needed a temporary gitignored `app/google-services.json` dummy
(the real file is pipeline-supplied); it was deleted afterwards, tree is clean.

## Per-finding verdicts

### [1] HIGH — voice memo double-send / double billing — FIXED
Verified real: after `BotApi.uploadVoiceMemo` success the child kept
`recordedMemo` with the Send button enabled, and no idempotency key was sent.
Fix: `BotRecordedMemo.clientMemoId` (UUID minted per recording) sent as
`clientMemoId` in both multipart and JSON fallback bodies; parent ignores
re-send of an already-confirmed memo id; child drops its local copy on a
non-failed result (keeps it for replay/retry on failure); local file is now
deleted only on success.

### [2] HIGH — fake telegram-link success on malformed payload — FIXED
Verified real: null parse produced `tg_<timestamp>` + success message.
Fix: malformed payload (no channel/account AND no link code) returns
`ERROR` + "couldn't confirm, try refreshing" with deterministic id and
`savedToVault=false`. Bare issued code (no channel yet) stays
`AWAITING_IDENTITY` with a pending message, never "linked successfully".
Well-formed responses are byte-for-byte unchanged in behavior.

### [3] HIGH — voice-memo result card always shows success — FIXED
Verified real. Fix: new `BotVoiceMemoResult.isFailed()` (`failed`/`error`/
`rejected`, case-insensitive); card shows `ErrorOutline`/rose + failure text
and rose border on failure, previous success UI otherwise.

### [4] HIGH — nullable-receiver member access in routine editor — FIXED
Verified real and worse than described: `initial.webhookHeader` / `initial.id`
on `BotRoutineRecord?` does not compile (no smart cast flows from the
derived `existingUrl` check). Fix: capture `val existing = initial` and check
`existingUrl != null && existing != null`, then read members off `existing`.
The header keeps its non-null type default (`"X-Naje-Signature"`).

### [5] HIGH — unknown run statuses counted as success — FIXED
Verified real (`else -> SUCCEEDED` + `optString` returning `""`). Fix: new
`BotRoutineRunStatus.UNKNOWN` (muted tone, `HelpOutline`) as the `else`
branch; unknown runs stay out of `succeeded` counts and out of the
SUCCEEDED/FAILED filters; default `BotRoutineRunRecord.status` changed to
`UNKNOWN`. Known wire mappings unchanged.

### [6] HIGH — preview fake CRUD — FIXED (banner) + ALREADY-OK (exposure)
Verified half-real: sample data + local-only CRUD in `preview = true` is real,
but `preview` is already debug-gated (`MainActivity`: `BuildConfig.DEBUG &&
intent preview`), and every production caller only forwards that flag — no
release path passes `preview = true`. Fix: `BotRoutinesContent(preview=...)`
now shows a "preview mode — sample data, changes are local only" banner
(`bot_routines_preview_banner`) so debug screenshots can't be mistaken for
real state.

### [7] CRITICAL — kit-picker LaunchedEffect crash — FALSE-POSITIVE
Did not reproduce: `brandKitsForPicker()` maps every failure to `emptyList`
(`brandKitsRefresh` catches `ApiError`/`Exception`; only
`CancellationException` propagates, which is normal coroutine teardown, not a
crash). `loading = false` always runs. No change made.

### [8] CRITICAL — brandKitById LaunchedEffect crash — FALSE-POSITIVE
Did not reproduce: `brandKitById` -> `brandKitFetch` catches `ApiError`/
`Exception` (returns null), validates the id first, and only rethrows
`CancellationException`. No change made.

### [9] HIGH — global chipKit shadows the job's kit_id — FIXED
Verified real: `remember(jobId) { BrandApply.chipKit }` + early
`if (kit != null) return` meant another result's kit won over the finished
job's own `kit_id`. Fix: effect always resolves via `resolveSocialPackKit`
(job `kit_id` first via null-safe `brandKitById`, else `chipKit`); deleted
kits resolve to null so the user picks manually. Pure parsing helper
`socialPackJobKitId` extracted for tests.

## Tests
New/extended under `app/src/test` (all in the three focused classes):
- `BotChannelsTest`: malformed link result, code-without-channel pending,
  `isFailed()` incl. wire parse, memo idempotency-key uniqueness, failed
  result-card UI text.
- `BotRoutinesTest`: unknown/missing wire statuses, summary/filter exclusion,
  preview-banner UI tag.
- `BrandSocialPackTest` (new): `kit_id` parsing edge cases, chipKit fallback
  when the job has no kit.

Results: 21 tests, 19 pass. The 2 failures
(`telegramFormOneTimeCodeQuietHoursAndVoiceMemoRenderRtl`,
`routinesUiRendersArabicRtlPauseRunsAndWebhookCopy`) fail byte-identically on
the untouched base in this sandbox (verified via stash + rerun) — pre-existing
environmental failures (Robolectric displayed/clipboard assertions), not
regressions. `BotUsageTest` still fails on main as noted; untouched.
Module compiles cleanly with these changes (finding-4 fix verified by build).
Vendor-string guard: touched files clean (remaining hits are pre-existing in
unrelated files). No NAJE_CAPS, auth, billing-exactness, or vendor-name
changes.

## Follow-up verification (continuation session)
Re-opened the worktree per PROMPT, kept all 4 prior commits untouched, and
re-verified every finding against the current code:
- [1] `clientMemoId` present on `BotRecordedMemo`, sent in multipart + JSON
  fallback (`BotApi.kt`), re-send guard + file-delete-only-on-success in
  `BotChannels.kt`, child `LaunchedEffect(result?.memoId)` clears
  `recordedMemo` on non-failed results. Confirmed FIXED.
- [2] `parseBotTelegramLinkResult` returns `ERROR` + refresh prompt for
  malformed payloads, `AWAITING_IDENTITY` for bare codes. Confirmed FIXED.
- [3] `isFailed()` + failure card (`ErrorOutline`/rose) at result-card site.
  Confirmed FIXED.
- [4] `val existing = initial` + `existingUrl != null && existing != null`
  guard; members read off `existing`. Confirmed FIXED.
- [5] `UNKNOWN` status, `else -> UNKNOWN`, default `UNKNOWN`, excluded from
  counts/filters. Confirmed FIXED.
- [6] `BotRoutinesPreviewBanner` with `bot_routines_preview_banner` tag;
  `preview` gated by `BuildConfig.DEBUG && intent preview` in `MainActivity`,
  all callers forward the flag. Banner FIXED, exposure ALREADY-OK.
- [7]/[8] `brandKitsRefresh`/`brandKitFetch` in `BrandKits.kt` catch
  `ApiError`/`Exception`; only `CancellationException` rethrown.
  Confirmed FALSE-POSITIVE, no change.
- [9] `resolveSocialPackKit` (job `kit_id` first, else `chipKit`) used by
  `BrandSocialPackChip`; no early-return shadowing. Confirmed FIXED.
- Tests present: 11 + 8 + 2 `@Test` counts in the three classes. No test run
  in this session (no code changed; prior session's results stand).
- No vendor names in touched files, no `NAJE_CAPS` changes.
