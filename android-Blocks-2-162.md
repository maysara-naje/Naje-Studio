# Report — dec3 review fixes: android-Blocks-2-162 (areas: Blocks-2)

Branch: `dec3-fix/android-Blocks-2-162`. No push performed. Work committed locally in 5 commits (see log).
Files changed: `app/src/main/java/com/qelva/naje/Blocks.kt`, `app/src/main/java/com/qelva/naje/WebChat.kt`,
new `app/src/test/java/com/qelva/naje/BlocksWorkFixesTest.kt` (22 tests, all passing).
NAJE_CAPS untouched. No vendor/model names exposed. No secrets added or read.

## Per-finding status

### [1] HIGH — refund promises without server proof — FIXED (verified in code + tests)
`workStatusLabel` no longer promises refunds: BLOCKED → "توقف"/"Blocked", FAILED → "فشل"/"Failed".
New `workRefundNote(status, refundStatus, refundedCredits)`: proven-refund text only when the server
sends `refundStatus=REFUNDED` (with amount when provided); otherwise a neutral "check your balance details" note.
`SkillWork` and `WorkFileViewState` now parse `refundStatus`/`refundedCredits` from `/api/work/:jobId`.
Quote disclaimer reworded to remove the refund promise. Tests: `workStatusLabelNeverPromisesRefund`,
`workRefundNoteOnlyOnServerProof`, `skillWorkParsesRefundFields`.

### [2] HIGH — quote expiry on device clock + MAX_VALUE default — FIXED (verified in code + tests)
`SkillWorkQuote.expiresAt` defaults to `-1` (missing = already expired, never valid).
New `isQuoteExpired(quote, nowMs)`; card shows "Quote expired — request a new quote", including a new
explicit note when waiting with no usable quote. Tests: `missingQuoteExpiryIsAlreadyExpired`, `quoteExpiryBounds`.
Residual (backend-owned): the server must still reject stale quotes idempotently; the client cannot fix
clock skew or enforce pricing — no `serverNow`/`expiresIn` field exists in the contract today.

### [3] HIGH — answer state reset allows double approve/cancel — FIXED (verified in code)
`answered` is now keyed by `jobId + quote.amount` (a server re-emit with a new `expiresAt` no longer
re-enables the buttons; a new price resets). New `inFlight` flag disables both buttons the moment one is
tapped. Residual (backend-owned): the server must enforce one atomic `AWAITING_APPROVAL → APPROVED/CANCELLED`
transition per quote — the client cannot prevent double-charge alone.

### [4] HIGH — poll shows "sent" before any ack — FIXED (verified in code + tests)
New `PollSendState` (`IDLE/SENDING/SENT/FAILED`) + `pollOptionsLocked()`. "Sent" appears only after the
dispatch callback returns; failure shows a retry note and unlocks the options. Test:
`pollOptionsLockOnlyWhileSendingOrSent`. Note: `reply` dispatch is synchronous local fan-out, so SENDING
may paint for one frame; a true network ack channel does not exist at this layer.

### [5] HIGH — attach reports success with null handler — FIXED (verified in code)
`act("attach")` now refuses oversized payloads and non-attachable MIME types first, then requires a
handler (`onAttach` scoped → `StageRuntime.attach` fallback): null handler shows "تعذر الإرفاق هنا" and
does NOT close fullscreen or claim success.

### [6] HIGH — global mutable stage callbacks leak/misroute — FIXED (verified in code)
New `StageHandlers` + `LocalStageHandlers` CompositionLocal, provided per message in `WebChat`
(`send`/`toast`/`attach`); `StageCard`/`StageWeb`/`StageHeight` prefer the scoped handlers, globals stay
as fallback for non-chat hosts. `StageRuntime` vars are now `private set` with
`bindStageHandlers(scopeId, …)` / `unbindHandlers(scopeId, …)` that only clear on matching scope +
identical lambdas, so a stale screen cannot drop the live chat's handlers. Residual: two stages in the
same message still share that message's scope (correct routing, documented).

### [7] HIGH — uncapped data-URL decode on main thread — FIXED (verified in code + tests)
`STAGE_DATA_URL_MAX_CHARS = 15_000_000`; oversized payloads are refused before regex/decode.
`downloadStagePayload` does match+decode on `Dispatchers.IO` with a failure toast; `act("attach")` and
`stageAttachNow` pre-check length on the caller thread; `normalizeStageAttachMime` allowlists attach
MIMEs (images except SVG, pdf, plain/csv/markdown text, json). Tests: `stageDataUrlCapBoundary`,
`attachMimeAllowlistBlocksActiveContent`.

### [8] HIGH — text/html + SVG download as active files — FIXED (verified in code)
HTML payloads now save as `.txt` with `text/plain`; SVG payloads are re-sanitized and refused with a
toast when unparsable. `FLAG_GRANT_READ_URI_PERMISSION` is still granted only to the single file the
user chose to download/share.

### [9] HIGH — regex SVG sanitizer insufficient — FIXED (verified in code + tests)
`sanitizeSvgMarkup` now parses with a namespace-aware DOM parser (DOCTYPE/external entities disabled,
fail-closed) and re-emits only allowlisted elements/attributes: drops `script/style/image/a/animate/set/
foreignObject`, event attributes, `javascript:`/`data:`/external `href`s (only `#fragment` kept),
`url()` except `url(#…)`, filtered `style` props; canonical camelCase (`viewBox`, …) restored on output.
Tests: `svgKeepsBenignShapes`, `svgDropsScriptAndEventHandlers`, `svgDropsJavascriptHrefsAndAnchors`,
`svgKeepsInternalUseRefsDropsExternal`, `svgDropsActiveAndEmbeddedContent`,
`svgStyleAttributeIsFilteredNotCopied`, `svgRejectsNonSvgAndUndefinedEntities`, `svgDoctypeIsStrippedNeverExecuted`.

### [10] HIGH — fixture questions replace short server tests — FIXED (verified in code + tests)
`DEFAULT_PERSONALITY_QUESTIONS` deleted from production. New `parseAssessmentBlock(raw)` returns null for
invalid JSON or <5 usable questions; the card then shows a skeleton (streaming) or an explicit load error
with a regenerate action. Test: `assessmentRejectsShortQuestionSets`.

### [11] HIGH — answer storage keyed by title only — FIXED (verified in code + tests)
New `assessmentStorageKey(raw, title)` = slug + FNV-1a of the raw payload: different question sets never
share answers. Test: `assessmentKeysAreQuestionScoped`. Residual: no message/chat id is available in
`NajeAssessmentBlock`'s signature, so the identical payload in two chats shares a key namespace.

### [12] HIGH — sensitive answers in plaintext prefs — FIXED (verified in code)
Answers are session-only (`rememberSaveable` with an index-list saver, survives rotation) — nothing is
written to `SharedPreferences` anymore. A footer disclaimer states answers aren't stored, last for the
test session, and the analysis is self-exploration, not a medical diagnosis.

### [13] HIGH — prose fallback over-triggers execution cards — FIXED (verified in code + tests)
Prose fallback now requires build/agent intent (`proseHasBuildIntent(content)` or
`userShowsBuildIntent(userPrompt)`); fenced/structured/JSON paths are unchanged. Tests:
`genericArabicProseIsNotNull` (survey prose → null), `buildIntentProseBecomesClarification`,
`userPromptIntentUnlocksProseFallback`, `clarifyFenceStillParsesWithoutIntent`.

### [14] CRITICAL — FlashCards out-of-range restored index — FIXED (verified in code)
Index clamped with `coerceIn(0, count - 1)` plus a `LaunchedEffect(count)` repair pass. Composable-only;
no unit test — verified by reading the final code.

### [15] HIGH — QuizCard divide-by-zero on empty questions — FIXED (verified in code)
Early `return` when `questions.length() == 0`, before progress computation. Composable-only; no unit
test — verified by reading the final code.

## Tests
New `app/src/test/java/com/qelva/naje/BlocksWorkFixesTest.kt` — 22 tests, all passing via
`:app:testDebugUnitTest --tests "com.qelva.naje.BlocksWorkFixesTest"` (BUILD SUCCESSFUL, 22/22).
Full suite intentionally not run (per instructions); `BotUsageTest` untouched. Compilation of the
production change caught and fixed two real defects before the green run (private `AssessmentQuestionItem`
exposed via internal API; `@Composable` dispatch-toast reference) plus one test-expectation bug.
Environment notes (all reverted, nothing committed): the sandbox Gradle home is read-only so a writable
copy was used; a dummy `app/google-services.json` (fake values) and two temporary
`robolectric.properties` lines were needed to execute the focused test locally and were removed
afterwards — `git status` shows only the two intended files.
