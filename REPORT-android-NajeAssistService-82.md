# android-NajeAssistService-82 (NajeAssistService, NajeAvatar, Plans) — 2026-12-05

Worktree: `/workspace/dec3-fix/wt/android-NajeAssistService-82`
Branch: `dec3-fix/android-NajeAssistService-82`
Commits: `00fc183` [1], `cf0ce84` [2], `7d985e3` [3], `5b2ae46` tests
Intended report path: `/workspace/owner-notes/dec3-grok-fixes/reports/android-NajeAssistService-82.md` (write blocked by sandbox; move this file there)

Prior interrupted-session work (commits `00fc183`, `cf0ce84`, `7d985e3`) was inspected via `git log`/`git diff` and KEPT as-is; this session verified each fix against the real code, committed the untracked test file, and ran no `git push`. Note: `PROMPT.md` in this worktree ends abruptly mid-sentence inside finding [3] (line 73 with no closing); the fix below matches the readable part of [3] (missing/failing `/v1/usage?days=30` route) and the prior commit's scope. No `NAJE_CAPS` change, no vendor/model names in user-visible strings, no new dependencies, no secrets touched.

## Per finding

### [1] HIGH — `NajeAssistSession.onShow` used `context.startActivity`, `hide()` instead of `finish()`, no `setDisabledShowContext` — FIXED
Verified real in `app/src/main/java/com/qelva/naje/NajeAssistService.kt` (current code carries the fix from `00fc183`).

Fix (kept):
- `onCreate()` calls `setDisabledShowContext(SHOW_WITH_ASSIST or SHOW_WITH_SCREENSHOT)` so the framework never captures screenshot/assist structure for this session.
- `onShow()` launches via `startAssistantActivity(launch)` (carries the assistant BAL exemption) with `context.startActivity(launch)` only as a `recoverCatching` fallback, then calls `finish()` instead of `hide()`.
- Intent construction extracted to pure `AssistLaunch.intent(ctx)` (ACTION_ASSIST, screen=chat, assist=1, NEW_TASK+CLEAR_TOP+SINGLE_TOP) so tests pin it.

### [2] HIGH — avatar export races/share flags/Bitmap leak/`svg` clamp — FIXED
Verified real in `app/src/main/java/com/qelva/naje/NajeAvatar.kt` (all four sub-defects addressed by `cf0ce84`).

Fix (kept):
- Single-flight guard: `var exporting by remember { mutableStateOf(false) }`; `export()` returns early while busy, resets in `finally`, buttons use `clickable(enabled = !exporting)` — no parallel writes to the same export file, no stacked choosers.
- `share()` sets `ClipData.newRawUri("", uri)` + `FLAG_GRANT_READ_URI_PERMISSION` on the send intent, adds the grant flag on the chooser, and adds `FLAG_ACTIVITY_NEW_TASK` when `ctx` is not an `Activity` (fixes the non-Activity crash).
- `pngBytes()` wraps draw+compress in `try/finally { bmp.recycle() }` — no Bitmap leak on draw/compress exceptions.
- Shared `internal fun avatarExportSize(px) = px.coerceIn(64, 2048)` used by both `pngBytes()` and `svg()` (previously only PNG clamped).

### [3] HIGH — `/v1/usage?days=30` missing on server; wallet usage section — FIXED (client-side, fail-open)
Verified real in `app/src/main/java/com/qelva/naje/Plans.kt` (`WalletDetails`, `spendGroups`, `usageTotal`, `previewUsage`; fix from `7d985e3`). Server routes cannot be added from this Android worktree, and the same route is also referenced (already fail-open via `runCatching getOrNull`) in `Metering.kt:189`, so the route string itself was left unchanged.

Fix (kept):
- `usageFailed` state: a null/failed fetch sets `usageFailed = true`, so the section renders the empty state ("No recorded usage in this period.") instead of a stuck spinner, and does not refetch in a loop.
- `spendGroups(u: JSONObject?)` is null-tolerant and accepts legacy `byFeature` alongside `byKind`, with the same family folding and Top-4-plus-other bucketing.
- `usageTotal(u: JSONObject?)` is null-tolerant and accepts `total_points`/`points` aliases only when `totalPoints` is absent; ignores non-finite/negative values.
- `previewUsage()` fixture kept parseable by the real parser (pinned by test).

Limit (honest): whether `/v1/usage?days=30` exists on the server could not be verified from this worktree; if the route is truly unmounted, the section now shows the empty state rather than hanging. No fake success is reported.

## Tests
- Added `app/src/test/java/com/qelva/naje/AssistExportUsageTest.kt` (committed in `5b2ae46`, same package so `internal` helpers visible; uses the repo's existing JUnit4 + Robolectric 4.14.1 setup): `assistIntentOpensChat` [1], `exportSizeClamped` [2], `spendGroupsFoldsFamilies` / `spendGroupsHandlesMissingAndLegacyShapes` / `previewUsageMatchesParser` [3].
- NOT executed in-worktree: gradle cannot run in this sandbox (`~/.gradle` is read-only so the wrapper cannot take its dist lock; a fresh `GRADLE_USER_HOME` forces a re-download and there is no network for `services.gradle.org`). All referenced symbols were verified present with matching signatures instead. The pipeline test gate runs at the end per PROMPT.md.
- Full suite deliberately not run (per hard rules). Known pre-existing `BotUsageTest` failure on main left untouched.
