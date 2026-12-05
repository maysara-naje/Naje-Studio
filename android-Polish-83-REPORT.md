# android-Polish-83 — fix report (dec3, areas: Polish, ReportSheet, SiteBlocks)

Branch: `dec3-fix/android-Polish-83` · commits `61dbca5` (fixes), `115f4d8` (tests). No push performed.

## [1] HIGH / security — Polish.kt `humanError` leaked raw exception text — FIXED

Root cause: the final `else -> m` returned the exception message verbatim.
Only three call sites (`userFacingError`, `userFacingText`, `realBuildServerError`)
wrap the result in `brand()`; every other caller (`BrandStudio`, `Creatively`,
`WebChat`, `DevSandbox`, …) shows `humanError(e)` directly. In addition, `brand()`
in `L10n.kt` had no entries at all for DeepSeek, Kimi/Moonshot, NVIDIA, Anthropic
(and other real backends: Groq, xAI, Llama, Mistral, Qwen, ElevenLabs, Google Cloud),
and its patterns are case-sensitive, so even covered names leaked in lowercase.
Versioned ids (`gemini-2.5`) are intentionally left intact by `brand()`.

Fix (`Polish.kt`, `L10n.kt`):
- Extended `BRAND` with the missing vendors (case-insensitive for the new names),
  still mapping to `Naje` — no `NAJE_CAPS` change, no user-visible vendor strings added.
- `humanError` now returns the human fallback whenever a new `VENDOR_IN_ERROR`
  regex (case-insensitive, version-suffix aware, incl. hyphenated ids) matches the
  raw message, and otherwise returns `brand(m)` with a fallback if anything
  vendor-like survived the scrub. Billing / bots-offline / technical filters above
  it are untouched, so billing exactness and auth flows are unaffected.

## [2] HIGH / logic — ReportSheet.kt sent the translated label as `reason` — FIXED

Root cause: `reasons.firstOrNull { it.id == picked }?.label ?: picked` put the
localized label (`tr(R.string.cp_report_reason_*)`) into the `reason` JSON field
and into the local report store — one confirmed line, used for both the server
body and `saveLocalReport`.

Fix (`ReportSheet.kt`): new `internal fun resolveReportReasonId(picked, reasons)`
returning `…?.id ?: picked`; `submit()` uses it. No other label-as-value siblings
found (`ReportReason` is only used in this file).

## [3] HIGH / bug — SiteBlocks.kt `parseClarify` NumberFormatException — FIXED

Root cause: `n = qm.groupValues[1].toInt()` threw on digit runs longer than
`Int.MAX_VALUE` (phone numbers, long numeric ids at a line start), crashing chat
rendering. No `runCatching` anywhere on this path.

Fix (`SiteBlocks.kt:84`): `toIntOrNull() ?: (out.size + 1)`, exactly the
suggested fallback (next 1-based question index). `parseClarify`/`ClarifyQ`
widened `private` → `internal` for tests only. Sibling `parseRows` has no
numeric conversion — no same-class defect.

## Tests added (`app/src/test`)

- `PolishHumanErrorTest` — 12 vendor/model spellings (DeepSeek incl. lowercase,
  Kimi, Moonshot, NVIDIA, Anthropic, `gemini-2.5`, GPT-4o, Claude, xAI/Grok, Llama)
  fall back correctly in ar + en; `ApiError` vendor messages never surface;
  plain messages still pass through; existing blank/JSON/digit/`Error:` filters hold;
  `brand()` scrubs the new vendors.
- `ReportReasonTest` — all five ids resolve to themselves; translated labels are
  never the wire value; unknown picks pass through.
- `SiteBlocksClarifyTest` — 23-digit, `Int.MAX+1`, and phone-like leading numbers
  parse without throwing (fallback numbering); normal `1.`/`2.` numbering preserved;
  empty/option-less input still yields nothing.

Verification status: tests were NOT executed in this worktree — Gradle cannot start
here (wrapper lock fails on the read-only `~/.gradle`, and the unpacked 8.11.1
binary fails to load `libnative-platform.so` in this sandbox). No code was changed
to chase the environment. Each fix was verified by reading the real call sites and
keeping the change minimal; please let the pipeline gate run the suite. The exact
focused command to run where Gradle works:

    ./gradlew :app:testDebugUnitTest --tests "com.qelva.naje.PolishHumanErrorTest" --tests "com.qelva.naje.ReportReasonTest" --tests "com.qelva.naje.SiteBlocksClarifyTest"

Per-finding verdicts: [1] FIXED · [2] FIXED · [3] FIXED. No ALREADY-OK /
FALSE-POSITIVE / NOT-FIXED items.
