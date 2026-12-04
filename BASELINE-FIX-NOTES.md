# Baseline fix notes — `baseline-fix/android-tests` (17 failing tests on clean master)

All 17 baseline failures are fixed. No test was deleted, no assertion was weakened,
no `@Ignore` was added, NAJE billing/auth behaviour is untouched, Arabic user-facing
strings stay Arabic, and no model-vendor names appear in user-visible text.

## The common root cause (12 of the 17)

Most UI failures shared one mechanism, proven with throwaway probes (since removed):

- Compose UI Test 1.8.3 implements `performClick()` as a **real gesture tap** at the
  node's on-screen coordinates. A tap on an off-screen node silently does nothing
  (no throw, no callback).
- `assertIsDisplayed()` fails for anything below the fold.
- The default Robolectric window for these tests is small (320x470 unless the class
  declares `qualifiers`), while the screens under test are tall scrollable pages, so
  cards/buttons/assertions below the fold were unreachable.
- `performScrollTo()` scrolls only the *nearest* scrollable ancestor and is issued as
  an animated scroll, so every scroll is now followed by `waitForIdle()` *before*
  the tap/assert (a chained scroll→tap races the animation and still misses).
- `AgentToolsShotTest` was the only UI test class without `@GraphicsMode(NATIVE)` /
  `@Config`: under legacy graphics mode even taps on *visible* nodes never landed.
  It now matches its sibling shot tests (`NATIVE`, `sdk = [34]`).

Fix pattern used (test harness only, assertions unchanged): `performScrollTo()` (or
`performScrollToNode()` for LazyColumn content) + `waitForIdle()` + tap/assert, plus
scrollable wrappers where the test composed a non-scrollable root.

## Per-test root causes

Pure unit (app-code defects):
- 11 `ChatPolishTest.unreadAnchorOnlyMarksWhileScrolledAway`: `nextUnreadAnchor()`
  kept a sticky anchor after the counts settled (`newCount == previousCount` returned
  the old anchor instead of `-1`). Fixed in `ChatPolish.kt`: clear the anchor whenever
  there is no growth since the last render.
- 12 `ChatPolishTest.quotePrefixTrimsAndHandlesBlankLines`: `quotePrefix()` kept
  leading whitespace on continuation lines (`">  two"`). Fixed in `QuoteReply.kt`:
  trim each line; blank lines render as `">"`.
- 10 `ChatPolishTest.writingBlockParsesMarkdownAndJson`: pure-JVM test hit the
  android `org.json` stub ("not mocked"). The class now runs under Robolectric like
  every other JSON-touching test class (no new dependency).
- 13–14 `DocxTest.docx/omni`: wrote to `/tmp/docxt/` which does not exist. The test
  now creates the parent dir first.

UI (stale tests vs intended UI + harness):
- 2 `allFourSurfaces…`: two issues. The test's approval callback only recorded the
  tap but never marked the feed decided, so «تم السماح مرة واحدة» could never appear
  (production `Chat`/`WebChat` calls `feed.decideApproval()` first — the test now
  mirrors that with a stable feed). Plus the button needed a scroll (see above).
- 1 `diffExpands…`: the toggle tap landed and the diff expanded, but the assertion
  used exact matching against a line that carries its `+` prefix
  (`+  <h1>قهوة الحارة</h1>`). Now matches by substring, which is what the test meant.
- 6 `threeParallelSubagentCards…`: each progress value renders **twice by design**
  (overview-strip chip + the card's own progress row). The test now asserts both
  surfaces (`assertCountEquals(2)`).
- 7 `transcriptSheet…`: the bottom-sheet dialog sizes to its content and overflows
  the default test viewport, leaving the pager footer outside any scroll range
  (list `maxValue` 0–100px vs ~900px needed). The test uses a taller window
  (`w400dp-h1600dp`) so the paged footer is genuinely visible; the paging asserts
  (`requestedPages == [1, 2]`) are unchanged.
- 8 `usageScreen…`: «الكمبيوتر القوي» appears twice by design (queued heavy-tier
  label in the queue card + the heavy-compute row of the by-feature breakdown).
  The test now asserts both instead of stopping at the first.
- 5 `routinesUi…`, 9 `approvalAndDraftCards…`: below-the-fold taps (webhook-copy
  pill, draft approve button) now scroll first; the vault card test wraps its
  content in a scroll. (The approve button's validation gate was checked and passes
  for the test's edits — the miss was purely geometric.)
- 3 `telegramForm…`, 4 `rtlPageViewer…`: secure form below the fold (scroll wrapper
  added); checklist item virtualized in the blocks `LazyColumn` (scroll via
  `performScrollToNode` on `bot_page_blocks_list`).
- 15–17 sidebar trio: two causes. (a) The drawer opens `ChatOptionsMenuSheet`,
  whose copy changed since the tests were written (`WebData` «حذف المحادثة»/«تعديل
  أسم الدردشة» → «حذف»/«نعم، احذف» and «إعادة تسمية»/«حفظ»); the tests now use the
  current copy, and the delete test asserts the row is *removed* (the sheet's
  confirm path optimistically filters it — intended behaviour). (b) `⋯`/long-press/
  undo taps sit far below the fold of the tall drawer and now scroll first; `start()`
  resets the process-global `PendingChatDelete` so tests don't depend on execution
  order (the undo test previously left `s1` hidden for whatever ran next).

## Verification

- All 10 affected classes green in focused runs (55 tests, 0 failures).
- Full `./gradlew :app:testDebugUnitTest --continue` run once at the end after the
  focused runs passed: **917/918 green**. The single failure is
  `Screens.shot[bb1-avatar-picker]` (`AppNotIdleException`, 60s idle timeout) — a
  screenshot test this change never touches (no related app/test edits; the two
  pure-function app fixes cannot loop composition). It passes in isolation
  (`SHOTS="bb1-avatar-picker"`, 1/1 green), so it is a load/order flake of the
  29-minute full run, not a regression. No second full run was done: the task
  allows the full suite at most once.

(Note for local runs in this sandbox: `HOME` is read-only, so tests were run with
`GRADLE_USER_HOME=/tmp/ghome` and `JAVA_TOOL_OPTIONS="-Duser.home=/tmp/fakehome"`
(symlinked to the pre-seeded caches). No repo or committed config changes were needed
for this.)
