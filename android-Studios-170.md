# android-Studios-170 (Studios, Motion) — 2026-12-04

Worktree: `/workspace/dec3-fix/wt/android-Studios-170`
Branch: `dec3-fix/android-Studios-170`
Commits: `667e51c` Motion, `36dc631` Studios/Api/L10n, `a649ef8` tests
Intended path: `/workspace/owner-notes/dec3-grok-fixes/reports/android-Studios-170.md`
(this session's sandbox is read-only outside the worktree, so the report was left
here — please move it to the path above)

All 15 findings were opened in real code and verified. [1] is a false positive (no change).
Tests added in `app/src/test/.../StudiosMotion170Test.kt` (12 tests) but NOT executed
locally: the Android build requires `google-services.json`, which is absent from this
worktree and must not be created here (secrets rule); the pipeline gate runs them.

## Per finding

### [1] CRITICAL fake `/api/creatively/*` — FALSE-POSITIVE (no change)
Verified against code: `Backend.creatively` (`Api.kt:572` → `POST /api/creatively/generate`),
`Backend.videoStatus` (`:573` → `/api/creatively/video-status`), and
`Backend.videoDownloadUrl` (`:576` → `/api/creatively/video-download`) are real,
and the full Creatively studio (`Creatively.kt:1062,1609,3598`) generates, polls,
rates, and lists galleries through them; `Studios.kt:37` documents the same contract.
No server route list exists in this worktree to corroborate a 404, and changing the
client endpoint would break the working Creatively studio. No change made.

### [2] CRITICAL uncaught crash in `onSuccess` — FIXED
Verified: `j.getString("operationName")`, `Backend.pollJob`, and `MediaLibrary.saveAll`
ran outside `runCatching` on `Dispatchers.Main` — any throw was an app crash.

Fix (`Studios.kt` produce block): the whole creatively flow (generate → video-status
poll / job poll / direct media → save) now runs inside one `runCatching` with
`optString` access; missing `operationName` and empty results throw `ApiError`;
video-status errors throw with `refunded` preserved; every `onFailure` rethrows
`CancellationException` after resetting `status`/`busy`. Same cancel-rethrow added to
the naje-ad branch. Error display goes through `genErrorText`.

### [3] HIGH main-thread unbounded file read in `MemoryAddDialog` — FIXED
Verified: picker callback did `openInputStream()!!.use { readBytes() }` + Base64 on
Main, `!!`, ignored `moveToFirst()`, silent catch.

Fix: read moves to `Dispatchers.IO` in `scope.launch` with a streaming 32KB loop
that aborts via `memoryFileAllowed(total, usedBytes)` (5MB cap minus current usage),
`moveToFirst()` checked, `getColumnIndex` (no throw), open failure raises a clear
message, and `fileErr` is shown in the dialog; submit is disabled while reading.

### [4] HIGH dead favorites/projects code in `ListStudio` — FIXED
Verified: `StudioScreen` routes `projects` to `ProjectsScreen`, so `ListStudio` only
ever served `favorites`, whose rows were `clickable(enabled = false)` and whose
`mem`/`MemorySheet` branch was unreachable. `MemorySheet` is genuinely used by
`ProjectDetail` (`Projects.kt:117`), so it stays.

Fix: `ListStudio` now loads `favorites` docs + resolves messages in one batched
`fsQuery("messages")` (by `messageId`), rows are tappable, and a new `FavDetail`
sheet shows text/media with "Open chat" (`LocalOpenChat` + chat `type` lookup) and
"Remove" (`fsDelete` + reload). Missing messages still show with a remove option.
Dead `projects`/`mem` branches removed.

### [5] HIGH double-charge on rapid tap — FIXED
Verified: `produce` and `follow` had no same-frame guard (`enabled = !busy` only
takes effect after recomposition).

Fix: `if (!busy)` guard wraps `produce`; `if (busy) return` opens `follow()`; every
generate/edit/extend payload (`b`, `nb`, follow bodies) carries a fresh
`newIdempotencyKey()` UUID.

### [6] HIGH share on Main, no auth, no timeout, `image/jpg` — FIXED
Verified: `mkdirs` + file copy on Main, `URL.openStream()` without auth/timeouts/size
cap, fixed `naje-ad.$ext` filename, `"image/$ext"` → `image/jpg`.

Fix: whole file stage in `withContext(Dispatchers.IO)`; new
`Backend.downloadToFile` (same Firebase Bearer header as `raw`, shared client
timeouts, 200MB cap, non-2xx mapped to `ApiError`); unique
`naje-ad-<ts>.<ext>` files with old-share cleanup; MIME via `shareMimeForExt`
(`image/jpeg`, never `image/jpg`); file:// copies size-checked; double-tap guarded
by `sharing`; toasts use `genErrorText`, cancellation silent.

### [7] HIGH wrong lock icon for specialist/admin — FIXED
Verified: hub used `locked(need)` (rank only), hiding studios specialist plans paid for.

Fix: replaced with `studioLocked(s.id)` (admin + rank + specialist unlock map +
`BrandAccess`), which reduces to the old brand check for `brand`.

### [8] HIGH raw errors, missing 402 — FIXED
Verified: `it.message` / `st.optString("error")` shown raw in produce/follow/share/
ListStudio/MemorySheet; edit/extend never checked 402.

Fix: new `genErrorText()` — 402 sets `PayGate.show` and returns the insufficient
message, refunded/refund-mention returns the returned-points line, everything else
goes through `userFacingError` = `brand(humanError())`. Applied to all
`GenStudioBody` paths, `follow`, share toast, favorites load, memory load/edit/
delete/add toasts. `brand()` extended with DeepSeek/NVIDIA/Kimi/Moonshot and made
case-insensitive (matching `BOT_VENDOR_REGEX` precedent); id-like tokens
(`veo-3.1`) stay intact via the existing lookarounds. `NAJE_CAPS` untouched; no
vendor names added to any user-visible string.

### [9] HIGH direct Firestore writes, unencoded `pid` — FIXED (server-first + fallback)
Verified: GET/POST already use `/api/projects/:id/memory`; edit/delete used
`fsPatch`/`fsDelete` directly (mirroring web `deleteDoc`, per the in-code comment).

Fix: `pid`/`itemId` Uri-encoded in all paths (`projectMemoryPath`,
`projectMemoryItemPath`); edit uses `PATCH` via `Backend.send(.../memory/...,
"PATCH")`, delete uses `Backend.del(...)`, each with a Firestore fallback on
failure (older projects keep working) and cancellation rethrown, not swallowed.
Honest limit: if the server has no item routes, the fallback still bypasses
server-side checks — the client cannot enforce what the server does not expose.

### [10] HIGH `SegmentTrack` crash on `count <= 0` — FIXED
Verified: `index.coerceIn(1, count)` + `repeat(count)` throw on 0/negative.

Fix: early `return` on `count <= 0`; `clampSegmentIndex` helper used for the label;
breathing transition also gated on still/background (see [14]).

### [11] HIGH `InkPlaceholder` crash on bad aspect — FIXED
Verified: `aspect` flows straight into `Modifier.aspectRatio`, which requires
`> 0` finite; `WebChat.kt:1621` can pass 0/Infinity from a `"0:..."` split.

Fix: `safeAspectRatio()` sanitises to `1f`; used for the modifier.

### [12] HIGH global `alphaNow` race, no try/finally — FIXED
Verified: top-level `var alphaNow` mutated by `drawIntoAlpha` without restore-on-throw.

Fix: deleted `alphaNow`/`drawIntoAlpha`; `el()` takes `draw: DrawScope.(Float) ->
Unit` and `robot()` takes `alpha: Float = 1f`; all call sites pass the frame alpha
explicitly. No other references remain.

### [13] HIGH canvas transform leak in `NajeThinking` — FIXED
Verified: root `translate(-106f*k, -146f*k)` with no save/restore leaked into later
draw modifiers.

Fix: body wrapped in `withTransform({ translate(...) }) { ... }`; rendering identical,
leak impossible.

### [14] HIGH always-on infinite transitions — FIXED
Verified: living Inline (4), Duo (6), `FluidWaveCanvas` (7), `najeFluidWaveBackground`
(3), and `SegmentTrack` created `rememberInfiniteTransition` unconditionally and
read `.value` during composition → per-frame recomposition even backgrounded/still.

Fix: creation gated on `still || !isActive` (static `mutableFloatStateOf` frames
otherwise); frame values are read only inside Canvas/graphicsLayer/draw phases, so
still/backgrounded/inactive states do zero per-frame recomposition while active
animation keeps its exact timings. One-shot tweens (`energy`, blinks, entrances)
left as-is.

### [15] HIGH phantom tap reaction + stuck `excited` — FIXED
Verified: `LaunchedEffect(tapTick, still)` in `najeLivingTapReaction`, Inline, and Duo
relaunched on any `still` flip with `tapTick > 0`; cancellation before 750ms skipped
the `onExcitedChange(false)` reset.

Fix: all three key only on `tapTick`, read `still`/callback via `rememberUpdatedState`,
and use try/finally so `excited`/`prog` always reset and the callback always closes.

## Tests added
`app/src/test/java/com/qelva/naje/StudiosMotion170Test.kt` (Robolectric, 12 tests):
studioLocked specialist/admin/rank matrix; genErrorText 402/refund/vendor-scrub
(incl. lowercase) cases; idempotency uniqueness; 5MB quota guard; share MIME;
memory path encoding; segment clamp; aspect sanitiser; keyframe sampler.
NOT executed locally — see note at top.
