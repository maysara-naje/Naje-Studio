# dec3 fix report — Android Cv-2-164 (Cv.kt / BotEvents.kt)

Branch: `dec3-fix/android-Cv-2-164` · no push performed.
Commits: `1ed6326` (BotEvents SSE contract), `4578a5d` (Cv.kt findings),
`8a7744c` (delta raw path + tests).

Verification status: code fixes verified by full read-through of every edited
hunk against callers and the Rhino-bundled `cvStudio.js`. Unit tests were
added but **could not be executed**: Gradle cannot run in this sandbox
(read-only `$GRADLE_HOME`, plugin artifacts unresolvable `--offline`, no
network). The pipeline gate must run them. Nothing is claimed green by
execution. `BotUsageTest` was not touched (fails on main, unrelated).

Conventions kept: no `NAJE_CAPS` change, no billing/auth change, no new
dependencies, no vendor/model names in user-visible text.

## Per-finding verdicts

### [1] HIGH — `exportPdfWithResult` fallback WebView — FIXED
Real: local `wv` had no strong ref after return (GC could collect it before
`onPageFinished`), was never destroyed on success, returned `true` before the
print dialog opened, and swallowed print errors. Fix in `Cv.kt`:
module-level `pendingPrintWebViews` set (at most one retained sheet, previous
one destroyed first), WebView built on the application context (no Activity
leak), `destroy()` on render-process-gone and on print failure, delayed
release after a successful print (the adapter still reads from the view),
honest `false` when `loadDataWithBaseURL` itself fails, and a failure toast
instead of the previous silent swallow.

### [2] HIGH — `CvReview` fake checks — FIXED (client part) / NOT-FIXED (server part)
Real: the component took no `cv`, ticked steps 1–5 unconditionally, and is
currently uncalled (no in-repo caller). Fix: new overload
`CvReview(cv, onJumpToStep, onExport, dismiss)` computes real completion
(name+headline, experience, education, skills incl. `skillsList`, template),
shows "ناقص — اضغط للتعديل" on gaps, and jumps to the tapped step. Old
signature kept as a delegating overload so nothing breaks. NOT-FIXED: the
`/cv/review` server route does not exist anywhere in this codebase
(searched app + docs), so wiring "advanced review" to it would invent an
endpoint and billing path. That half needs a server contract first.

### [3] HIGH — DOCX filename traversal — FIXED
Partly defense-in-depth: `fileBase` from `CvJs` is already slugified by
`fileSlug` in `cvStudio.js`, but Kotlin built the path unsanitized. Fix: new
`internal sanitizeExportFileBase()` (strips `/ \ : * ? " < > |` + controls,
collapses `..`, caps at 80 chars, falls back to `CV`) plus a
`canonicalFile.parentFile == docsDir.canonicalFile` require in
`writeDocxZipFile`.

### [4] HIGH — `CvImport` prompt-injection / double-charge — FIXED (client part) / NOT-FIXED (server part)
Real client defects fixed: added `if (busy) return@Button` at entry,
`CancellationException` is rethrown (was swallowed by `runCatching`, breaking
structured concurrency), output keys the schema/merge never accept
(`customTemplate`, `photo`, `template`, `accentColor`, `wizardDone`,
`coverLetter`, `jobPosting`, `atsMode`) are stripped before storing the
patch. Mitigating context: `mergeCvPatch` in `cvStudio.js` already whitelists
scalar keys and list fields, so `customTemplate`/`photo` injection was already
neutralized at merge. NOT-FIXED: moving import to a `/cv/parse` server
endpoint — no such endpoint exists in this codebase, and inventing the client
half alone would break billing/behavior. Same server-contract dependency as
[2].

### [5] HIGH — `CvImport` `patch!!` NPE + main-thread JS — FIXED
Real on both counts (`patch!!` reachable via reject/confirm race; `CvJs.arr`
on every recomposition). Fix: snapshot to local `currentPatch`, preview
lines computed once in `remember(currentPatch)`, confirm path wrapped in
`runCatching { mergeCvPatch }` with the error now surfaced in the confirm UI
(previously a JS throw crashed the app with no message).

### [6] HIGH — DOCX control chars / newlines / `szCs`+`bCs` — FIXED
Real. Fix in `buildCvDocxXml`: `xmlInvalid` strips XML-1.0-illegal controls
before escaping, `\n` becomes `<w:br/>`, every run now emits `<w:szCs/>` and
`<w:bCs/>` for bold. Function widened to `internal` for tests.

### [7] HIGH — DOCX drops sections, ignores `showGpa` — FIXED
Real on every listed item. Fix aligns `buildCvDocxXml` with
`buildCvPreviewHtml`: `showGpa` respected with translated "المعدل"/"GPA"
label; contact adds `linkedin`/`portfolio`/`github` and joins location with
`،`; personal-data section added (behind `showPersonal`, same labels as
preview); `volunteer`, `military`, `references` restored; skills fall back to
`skillsList` names; courses include issuer/hours without dangling `—`;
certs include `idNumber`/`expires`; pubs include `doi`; languages use the
same level labels as preview (`native` → "لغة أم"); experience/current
falls back to "الآن"/"Present"; all head/tail strings built with
`listOf(...).filter { ... }.joinToString` so no dangling separators.

### [8] HIGH — viewer `cv.toString()` per frame, reload-per-zoom, pinch, leak — FIXED
All four verified real. Fix in `RealPdfViewerPane` (+ same key fix in
`CvPdfView`, `OffscreenCvSheet`): `cv.toString()` hoisted into
`remember(cv)` (edits replace the instance in `set()`/`upd()`, so the key
stays exact without per-frame serialization); HTML loads once per content
(`remember(rawPage.first, baseScale, isRtlDoc)`); zoom is paint-only via
`graphicsLayer` on a base-size sheet inside a zoom-sized scroll box;
pinch uses `PointerEventPass.Initial` so the WebView no longer eats the
gesture; both `AndroidView`s gained `onRelease = { it.destroy() }`
(off-screen sheet already destroyed via `DisposableEffect`).

### [9] HIGH — single-page clip, false counter, px units — FIXED (adapted)
Verified real: `overflow:hidden` + fixed `height` in the viewer CSS plus the
hardcoded "صفحة 1 من 1". Fix: viewer CSS uses `min-height` with no overflow
lock (long CVs lay out fully and stay reachable by inner scroll); the bar no
longer claims a page count. Off-screen sheet now measures with unbounded
height so multi-page CVs print in full. Deliberate deviation: width stays
794 CSS px — multiplying by density (`roundToPx`) would triple the CSS
layout width and break A4 print scale; the sheet is never displayed, so dp
is the wrong unit there. `paperWrap`'s `overflow:hidden` kept: with
`min-height` it does not clip vertical growth and removing it risked
template overflow artifacts.

### [10] HIGH — invented `level-bars` percentages — FIXED
Real. Fix: when `detailedSkills()` is empty, `skillsBlockHtml` falls back to
the `pills` rendering instead of `maxOf(68, 92 - i*4)`; user-provided levels
still map as before.

### [11] CRITICAL — sticky `lastEventId` poisons dedup — FIXED
Real and the most dangerous in the file: `dispatch()` stamped the sticky id
onto id-less frames, so one `id:` anywhere caused every later frame to be
dropped. Fix: frames without explicit `id:` get `id = null`; the parser
still tracks `lastEventId` for the `Last-Event-ID` reconnect header
(`BotApi` use unchanged). Existing test asserting the old inheritance was
updated to the correct contract.

### [12] HIGH — partial `task.update` wipes status/progress/token — FIXED
Real. Fix: `parseBotUnifiedTaskDetailed()` reports `hasStatus`; the event
carries it; `reduceBotEvent` merges status only when explicit, takes
`maxOf` progress, preserves `resumeToken`/`createdAt`/`updatedAt`, keeps
error fields while merged status is FAILED and clears them on genuine
recovery, keeps `approvalReasonAr` only while `WAITING_APPROVAL`.
`parseBotUnifiedTask` keeps its signature (delegates). The sibling subagent
reducer ignores `TaskUpdate` (maps to `prev`), so it has no twin defect.

### [13] HIGH — `event: message` forces UNKNOWN — FIXED
Real for SSE stacks that send generic dispatch names. Fix: `message` and
`ping` fall through to the JSON `type`/`event`/`kind`; real typed names
still win.

### [14] HIGH — per-delta `sanitizeBotCopy` eats spaces, splits vendors — FIXED
Real (plus a second trim inside `JSONObject.str`). Fix: `TEXT_DELTA` stores
the raw chunk via new `rawStr()` (no trim), and display-time scrubbing is
done once over the concatenation via new `assembleBotStreamText()`.
Chat streaming (`WebChat`) already appends raw deltas; bot-task consumers
ignore `TextDelta`, so no caller changes were needed.

### [15] HIGH — vendor regex gaps — FIXED (adapted)
Real gap; fix adds `NVIDIA|NIM|Nemotron|Kimi|Qwen|Perplexity|Cohere` to
`BOT_VENDOR_REGEX` in the existing lookaround style. Deliberate deviation:
"Cloud Run"/"Firestore" were not added — they are infrastructure names, not
model vendors, and scrubbing them would hide real diagnostics; no
user-visible vendor names were introduced by this change.

## Tests added
- `BotEventsTest`: updated sticky-id test to the fixed contract; new
  `idLessFramesAfterExplicitIdAreNotDedupedAway`,
  `genericSseDispatchFallsBackToJsonType`, `textDeltaChunksStayRawUntilAssembled`,
  `partialTaskUpdateNeverClobbersLiveState` (incl. error clear-on-recovery),
  `vendorScrubCoversNvidiaNimAndPeers`.
- `CvExportSafetyTest` (new, pure JVM): filename traversal/control cases for
  `sanitizeExportFileBase`; viewer-CSS assertions for
  `wrapCvHtmlForA4Viewer` (no `overflow:hidden`, keeps `min-height`).
- `DocxTest#kotlinDocxBuildIsCleanAndComplete` (Robolectric): control-char
  strip, `<w:br/>`, `szCs`/`bCs`, hidden-GPA invisibility, restored
  sections, translated level, no dangling dash, `current` → "الآن".
