# android-SkillCreator-180 — fix report (dec3)

Worktree branch: `dec3-fix/android-SkillCreator-180` · no push performed.
Commits: `c5f830f` (fixes), `3e5492f` (tests).

## Verification actually observed

- `:app:compileDebugKotlin` — BUILD SUCCESSFUL (main sources incl. both edited files).
- `:app:testDebugUnitTest --tests "com.qelva.naje.SkillCreatorGuardsTest"` — 7 tests, 0 failures.
- Full `test:ci` / full Gradle suite NOT run (per instructions; pipeline runs the gate).
- `BotUsageTest` still fails on main — pre-existing, unrelated, untouched.
- Test env notes (for reproducibility): this sandbox needed a writable
  `GRADLE_USER_HOME`, `-Duser.home` + `-Drobolectric.dependency.dir` for the
  Robolectric android-all cache, and a throwaway `google-services.json`
  (created for the run, deleted afterwards; pipeline supplies the real one).
  The dummy initially exposed no new code issue except confirming
  `Api.kt:79` (`R.string.default_web_client_id`) resolves from the real
  pipeline-supplied config, not from code.

## Per-finding verdicts

### [1] Manual SKILL.md form reset — FIXED
Verified real: `SkcNew` passed a fresh `JSONObject()` as `initial` on every
recomposition, and `SkcSkillMdEditorForm` keys field state on
`remember(initial)`; `JSONObject` has reference equality, so any recomposition
(`busy`, costs arrival, error banner) wiped all five fields.
Fix: `val emptyManualInitial = remember { JSONObject() }` hoisted in `SkcNew`
and passed as `initial`. Verified in code (no UI test infra for this path).

### [2] Billing race / double-charge between paid buttons — FIXED
Verified real: plan/run/improve buttons each only checked their own
`busy == "..."`, so while `busy == "run"`, improve stayed enabled and could
launch a parallel paid request; `SkcNew.run()` had no re-entry guard.
Fix: every paid button now also requires `enabled = busy == null` (run button
additionally requires `quote != null` outside preview), each callback starts
with `if (busy != null) return@...`, and `SkcNew.run()` starts with
`if (busy) return`. State writes are synchronous so the guard holds
even for same-frame double taps.

### [3] Run-before-quote / NaN max_points — FIXED
Verified real and worse than described: `quote?.optDouble("max_points")`
returns non-null `NaN` when the key is missing, so `?: 0.0` never caught it
and `put("max_points", NaN)` throws `JSONException`; display sites showed
`"NaN نقطة"`.
Fix: new `optFiniteDouble()` / `skillTestsMaxPoints()` helpers
(`BotSkills.kt`) used at every points read in `SkcTests`/run payload;
run button disabled until `quote != null` (non-preview); quote fetch failure
now surfaces an error row with a retry button instead of failing silently.
Covered by `SkillCreatorGuardsTest` (incl. a regression test that the request
body never carries NaN).

### [4] Paid plan/trigger results lost on tab switch — FIXED
Verified real: plan success only set local `cases`, optimize success only set
local `res`; tab switches rebuild from the stale `s` snapshot.
Fix: plan success merges via `onChange(mergeSkillEvals(s, fresh))` (also
adopts the returned `quote`); optimize success merges via
`onChange(mergeSkillTrigger(s, r))`. Improvement flow already propagated via
`onChange`; run flow already refetched the skill. Merge helpers are unit-tested.

### [5] /v1/skills vs BotApi endpoint split-brain — ALREADY-OK (no Android defect)
Checked, not reproducible as an Android bug in this worktree (Android-only;
no server code to audit routes against). Client behavior is already
defensive and unified: `BotApi.listSkillVersions` /
`rollbackSkillVersion` / `getSkillQuarantineStatus` try the exact
`bot-s08` routes first, fall back across `/api/skills/...` and
`/api/bot/skills/...`, and fail closed to `ComingSoon` ("قريباً") instead of
404-crashing; rollback's final fallback is `PATCH /v1/skills/:id` on the same
id/skill set `SkillCreator` writes to, and its refresh reads back via
`/v1/skills/$id`. No endpoint was added, removed, or re-pointed; a server-side
route audit is out of scope for this worktree.

### [6] New-skill screen frozen after /skills/draft failure — FIXED
Verified real, including the silent-swallow path: `sent = true` was set before
the request, and on failure (or empty `questions` + null `draft`) the screen
accepted input it never displayed and eventually swallowed everything.
Fix: `run()` has a `busy` re-entry guard; on failure `sent` resets when no
questions are pending and a `sendFailed` flag shows a retry button
that re-runs with the retained text; empty-draft responses (neither questions
nor draft) now report an error instead of stranding the user; `sendBox()` also
recovers gracefully if `questions` is ever empty mid-flow. Verified in code.

### [7] Bot-skill link binding: no rollback, double write, quarantine detach — FIXED
All three sub-issues verified real in `SkcList`.
Fix: attach is idempotent and detach drops all duplicates
(`nextBotSkills`/`nextSkillBots`, unit-tested); the toggle applies an
optimistic list, reverts it on any failure (plus a best-effort revert of the
first write if the second write fails), and reports via `onErr`; the fresh
`bots` array is pushed back into the list snapshot through a new
`onBotsUpdated` callback wired in `SkillCreatorSheet`; the `Switch` uses
`enabled = canToggleBotSkill(canActivate, on)` so a quarantined-but-attached
skill can always be detached while attach stays blocked (unit-tested).

### [8] Trigger adopt only patched `description`, double-tap dupes — FIXED
Verified real: adopt PATCHed only `"description"` while list/detail read
`"when"` first, so the old text stayed visible; the button had hardcoded
`busy = false`.
Fix: adopt sends `triggerDescriptionPatch()` (`when` + `description` + note,
unit-tested), skips blank descriptions, and is guarded by an `applying`
state passed as the button's busy flag. Also added the missing `busy` guard
(+ `enabled = busy == null`) on the optimize button.

## Tests added

`app/src/test/java/com/qelva/naje/SkillCreatorGuardsTest.kt` (Robolectric,
mirrors existing test conventions): `optFiniteDouble` fallback behavior,
`skillTestsMaxPoints` NaN-safety incl. request-body construction,
`mergeSkillEvals` / `mergeSkillTrigger` round-trips and snapshot isolation,
`nextBotSkills` / `nextSkillBots` idempotence and dupe cleanup,
`canToggleBotSkill` matrix, `triggerDescriptionPatch` shape. 7/7 pass.

## Not changed / out of scope

- `NAJE_CAPS`, vendor-name handling, secrets, dependencies: untouched.
- No git push, no deploys, no production access.
- Finding [5]'s server route inventory cannot be settled from this Android-only
  worktree; flagged for whoever owns the server contract.
