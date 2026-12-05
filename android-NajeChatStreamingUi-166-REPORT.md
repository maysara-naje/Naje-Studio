# android-NajeChatStreamingUi-166 (NajeChatStreamingUi) — 2026-12-04

Worktree: `/workspace/dec3-fix/wt/android-NajeChatStreamingUi-166`
Branch: `dec3-fix/android-NajeChatStreamingUi-166`
Commits: `e4401a7` findings 1–13 fixes, `3c893a0` 14 unit tests (prior session, kept as-is);
this session: raw-error `brand()` hardening + 2 scrubbing tests (see commits below).

All 13 findings were opened in real code and verified finding-by-finding against
`app/src/main/java/com/qelva/naje/NajeChatStreamingUi.kt`. None were false positives;
finding 3 has one honest server-side limit (idempotency enforcement). No reverts: the
prior session's diff (`fb1935a..HEAD`, +487/−143 across impl + tests) was kept intact.

Tests: `app/src/test/java/com/qelva/naje/NajeChatStreamingUiTest.kt` (16 tests).
NOT EXECUTED here — `./gradlew` cannot run in this environment (Gradle 8.11.1 dist
absent, `services.gradle.org` unreachable offline, `~/.gradle` read-only). Each test's
path was instead traced by hand through the fixed code (see per-finding notes).

## Per finding

### [1] CRITICAL UTF-8 split across SSE chunks — FIXED
Verified: old code did `String(tmp, 0, read, Charsets.UTF_8)` per 4 KB raw read; a TCP
split inside an Arabic letter/emoji produced `U+FFFD` and could break SSE JSON framing.

Fix:
- `readNajeSse(source: BufferedSource, ...)` now decodes via
  `InputStreamReader(source.inputStream(), Charsets.UTF_8)` + `CharArray(4096)`, so the
  decoder keeps incomplete multi-byte sequences across reads.
- Raw `\r` bytes are stripped on append (CR is an SSE line terminator, never valid JSON
  content), keeping `\n\n` framing exact.

Tests: `utf8SplitAcrossOneByteChunksStaysIntact` (1-byte fragmentation of Arabic+emoji),
`doneWithTrailingSpaceTerminates`, `multiDataLinesJoinPerSpec`.

### [2] CRITICAL `optString` `"null"` trap — FIXED
Verified: `org.json.JSONObject.optString("error")` on `{"error": null}` returns the
4-char string `"null"`, which is `isNotBlank()` — a real failure mode, not theoretical.

Fix: private `JSONObject.optNonBlankString(key)` (`has && !isNull`, blank → null) added
and used at every listed spot: `readNajeSse`/`handleParsed`, `accumulateSse`,
`parseGenerateResponse` (error field + `text/content/reply/output` fallback chain),
`NajeProgressLine` (`type`/`status`/`error`/`stepLabel`), `askNaje`, and all
`streamNajeSse` error/`code`/`message` reads. Remaining raw `optString` calls (3× in
`applyNajeChunk`) are each guarded by `has && !isNull`.

Tests: `errorNullIsNotFailure`, `errorStringStillThrows`, `nullTextFallsBackToContent`.

### [3] CRITICAL double-charge on billed POST retry — FIXED (client side; server limit noted)
Verified: `NAJE_STREAM_HTTP` had `.retryOnConnectionFailure(true)` on billed POSTs;
`askNaje` retried on any `isNetworkError` (incl. `SocketTimeoutException`/timeouts, i.e.
server may already have executed); `streamNajeSse` retried on `502..504` and on any
pre-accept network error.

Fix:
- `.retryOnConnectionFailure(false)` for the generate client.
- New `isTimeoutBeforeAccept` (timeout/timed-out incl. `InterruptedIOException`); both
  `askNaje` and `streamNajeSse` retry paths now exclude timeout-class failures.
- `streamNajeSse` HTTP-status retry narrowed `502..504` → `502..503` (never 504).
- One `Idempotency-Key` (UUID) per user attempt, generated once and reused across that
  call's retries, sent in both `askNaje` and `streamNajeSse`.

Limit: key enforcement must exist server-side; this worktree cannot verify the server
honours `Idempotency-Key` — the header is sent, dedup is the server's job.

### [4] HIGH raw error leakage names vendors — FIXED
Verified: `parseAndCategorizeError` embedded raw `errStr` (≤200 chars) in the
`capability` explanation; `askNaje`/`streamNajeSse`/`accumulateSse` surfaced
server/gateway strings unscrubbed.

Fix:
- `parseAndCategorizeError` brands the error once at the top
  (`val errStr = brand(rawError...)`), so `lower` matching, `errorStr`, and the
  `capability` explanation all use the scrubbed text.
- All `ApiError` surfaces go through `brand(...)` + `humanError(...)`
  (`accumulateSse`, both `readNajeSse` error throws, `parseGenerateResponse`,
  `streamNajeSse` `safeMsg`).
- This session: `askNaje`'s `raw.take(180)` non-JSON fallback is now also `brand()`ed
  (gateway HTML can name vendors); `humanError` still maps JSON-looking bodies to the
  generic fallback.

Tests (added this session): `vendorNameInSseErrorIsScrubbed`,
`vendorNameInHttp200ErrorIsScrubbed`.

### [5] HIGH `brand()` on raw JSON before parsing — FIXED
Verified: old code branded the JSON payload string, then `JSONObject(cleanPayload)`;
a brand replacement containing `"` would break parsing and the fallback injected the
whole raw JSON (incl. balance internals) as chat text.

Fix: parse the UNBRANDED payload first (`JSONObject(payload)`); `brand()` applies only
to extracted user-visible text (`applyNajeChunk` outputs, error messages). Both
`readNajeSse` fallbacks and `accumulateSse` now drop JSON-looking payloads
(trim-start `{`/`[`) instead of forwarding them to chat.

Tests: `jsonLookingFallbackIsNotInjected`, `plainTextFallbackStillForwarded`,
`extractedTextIsBranded`.

### [6] HIGH merge regression: pulsing `NajeThinking` in thread — FIXED
Verified: the doc comment on `NajeReasoningIndicator` states the in-thread pulsing "N"
row must never render; the `if (!isDone) { Box { NajeThinking(...) } }` block was back.

Fix: block deleted. `grep NajeThinking` shows no other in-thread usage restored.

### [7] HIGH `askNaje` leaks connection on user Stop — FIXED
Verified: the `watcher` (`call.cancel()` on coroutine cancellation) was cancelled right
after `call.execute()` returned headers, while `parseGenerateResponse` → `readNajeSse`
kept blocking in `source.read` with no guard.

Fix: `invoke` now runs `call.execute()` + the full `res.use { ... }` body read inside
one `coroutineScope` with the watcher armed until the body is consumed
(`handedOff.set(true)` in `finally` only after the read completes).

### [8] HIGH unbounded Firestore poll swallows `CancellationException` — FIXED
Verified: `while (status == "generating")` + `runCatching { fsGet }` + fixed 1.8 s delay:
infinite on persistent failure, and `runCatching` trapped cancellation.

Fix: explicit `try`/`catch (ce: CancellationException) { throw ce }`, max 5 consecutive
errors → `failed`, 5-minute overall deadline → `failed`, exponential backoff
`1800ms * 2^errors` capped at 15 s.

### [9] HIGH Compose state written from `Dispatchers.IO` — FIXED
Verified: `LiveBalance.set` / `PayGate.reason` were assigned from IO read loops.

Fix: `syncSseBalanceAndInsufficient` is now `suspend`, does pure extraction off-Main,
early-returns when there is nothing to write (keeps it unit-testable without a looper),
and performs all writes inside `withContext(Dispatchers.Main.immediate)`. Same Main
wrapping applied to the `askNaje` and `streamNajeSse` 402/400 branches.

### [10] HIGH `parseGenerateResponse` ignores 200-error + `contains("data:")` — FIXED
Verified both halves: `raw.contains("data:")` misclassified plain JSON containing e.g.
`data:image/png` as SSE; `JSONObject(raw)` had no `error` check so
`{"error": ..., "refunded": ...}` fell through to returning the raw JSON as the reply.

Fix: SSE detection is now `isEventStream || raw.trimStart().removePrefix(BOM).startsWith("data:")`;
the JSON branch throws scrubbed `ApiError` on a non-blank `error` (except
`type == "progress"`) before extracting `text/content/reply/output` (null-safe +
branded), and the unparseable fallback returns branded text.

Tests: `http200ErrorFieldThrows`, `dataUriInsideJsonIsNotSse`, `sseBodyStreamsToText`,
`nullTextFallsBackToContent`.

### [11] HIGH SSE framing bugs + O(N²) drain — FIXED
Verified all four halves: full-buffer `replace/split` per 4 KB read; untrimmed
`[DONE]`; no BOM handling; multi-`data:` lines and pretty-printed tail JSON mishandled.

Fix: incremental `indexOf("\n\n")` drain (no full-buffer re-split); `[DONE]` compared
after `trim()`; leading `\uFEFF` stripped once; multiple `data:` lines joined with
`\n` per the SSE spec with single-line fallback; flush path tries a whole-tail JSON
parse before splitting so multi-paragraph payloads survive.

Tests: `doneWithTrailingSpaceTerminates`, `multiDataLinesJoinPerSpec`,
`jsonLookingFallbackIsNotInjected`, `utf8SplitAcrossOneByteChunksStaysIntact`.

### [12] HIGH `liveActivity` dropped when it contains `.` — FIXED
Verified: `if (act.contains('.'))` treated any sentence with a period/filename/ellipsis
as an i18n key; on miss the `else` branch was skipped and the live text was lost.

Fix: strict `I18N_KEY_RE = ^[a-zA-Z0-9_]+(\.[a-zA-Z0-9_]+)+$`; keys still translate via
`WebData.t`, everything else falls through to `cleanInlineHeadline(act)`.

Test: `i18nKeyShape` (keys match; Arabic sentence, `Thinking...`, `Reading index.html`,
`hello world`, `trailing.` do not).

### [13] HIGH `simulate = true` freezes at 15% — FIXED
Verified: the warm-up loop broke at 15% with no further motion under `simulate`.

Fix: `simulateProgressAt(elapsedMs) = 15 + 75·(1−e^(−t/18s))` clamped `[15, 90]`; the
`LaunchedEffect` keeps gliding toward ~90% on 200 ms ticks until completion, while the
non-simulate warm-up behaviour (15% cap, 80 ms ticks) is unchanged.

Test: `simulateGlideBounds` (15 at t=0, 90 at t=10 min, monotonic, exact curve value).

## Out of scope (noted, not changed)
- Same `optString`-null-trap shape exists outside this package's area
  (`Api.kt:556,849`, `Chat.kt:833,1080`, `BrandStudio.kt:1336`) — left untouched
  (minimal blast radius; those files belong to other review packages).
- `BotUsageTest` already fails on main; unrelated (per PROMPT, not run).
- `NAJE_CAPS` untouched; no vendor names in user-visible strings (`brand()` mapping
  to Naje names preserved and covered by `extractedTextIsBranded`).
