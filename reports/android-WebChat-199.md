# android-WebChat-199 — fix report

Branch: `dec3-fix/android-WebChat-199` (5 commits on top of `12fae99`).
Worktree: `/workspace/dec3-fix/wt/android-WebChat-199`.
No `git push` performed, as instructed.

## Per-finding status

### [1] HIGH / security — `docFiles` traversal / Base64 crash / collision — FIXED (partly already-OK)
The traversal and crash halves were already fixed in this worktree before my
change: `docFiles` (`WebChat.kt`) sanitizes via `sanitizeArtifactFileName`,
contains via `resolveSafeFile` (canonical-path check), and wraps both writes in
`runCatching` (`ChatTurnSupport.kt:66-87`, `WebChat.kt:3215-3236`). I verified
each of those in code; the reviewer's suggested inline rewrite was therefore
not needed. The real remaining defect was the filename collision: both branches
used deterministic names, so every message overwrote
`NajeAI_Document.pdf` / `naje.txt`. Fix: new shared helper
`resolveUniqueSafeFile` (`ChatTurnSupport.kt`) that keeps all
`resolveSafeFile` guarantees and appends a time/counter suffix when the name is
taken; both `docFiles` branches now use it. Also replaced the literal flag `0`
with `android.util.Base64.DEFAULT` (same value, explicit).

### [2] HIGH / merge — missing Stop button in `WebComposer` — FIXED
Confirmed: `SendOrStop` never referenced `onStop`. Fix: new pure helpers
`composerCanSend` / `composerShowStop` plus a `showStop` branch rendering a
stop (square) button that invokes `onStop`, keyed `"stop"` in the existing
`PopSwap`. Text modes keep Send while steering (`busy && textBox && canSend`);
all other busy states show Stop.

### [3] HIGH / fake — fixture name leak in `webFirstName()` — FIXED
Confirmed: fallback `return if (Lang.en) "Mahmud" else "محمود"`. Fix: returns
`""` when no display name / usable email prefix exists (preview branch
unchanged). `AiWelcome` (`AiStudio.kt`) now renders a generic time-based
greeting without the name separator when `name` is blank.

### [4] HIGH / bug — `.first { ... }` crashes — FIXED (expanded)
Confirmed all four reported sites plus three sibling sites with the same
pattern (`WebChat.kt:833` bg-step label, `:1262` media-library label,
`GenSettings.summary` `DELIVERY.first`, and the `spectra` preview fixture in
`MainActivity.kt:600`). Fix: new `chatTypeOf(id)` helper (`Catalog.kt`) and
`firstOrNull` + fallbacks everywhere (`Settings` title, `WebEmpty` hint,
`TextRiskSheet` nova label with `"Naje Imagine Pro"` fallback).

### [5] HIGH / billing — send enabled while busy, files not sendable — FIXED
Confirmed `canSend = hasText && !waiting`. Fix: `canSend =
(hasText || hasReadyFiles) && !waiting && (!busy || textBox)` via
`composerCanSend`; `send()` now (a) accepts file-only sends (early-return only
when raw, files, and `editSrc` are all empty) and (b) refuses concurrent
non-text generations while busy (text steering/queueing above it is unchanged).

## Tests
Added `app/src/test/java/com/qelva/naje/WebChatFixTest.kt` (Robolectric):
traversal containment, bad-Base64 no-crash, same-name non-overwrite,
text-body sanitize+uniqueness, `resolveUniqueSafeFile`, `composerCanSend` /
`composerShowStop` truth tables, `chatTypeOf` fallbacks.
Honesty note: the focused test could not be executed here — Gradle cannot
start in this sandbox (read-only home breaks the wrapper and the distro's
native services), and per PROMPT the full suite is the pipeline's gate. All
fixes above were verified by re-reading the edited code (including catching
and repairing one misplaced-annotation mistake of my own before committing).
No existing tests were changed; `BotUsageTest` was left alone.
