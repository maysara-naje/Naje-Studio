# nov30-30a-exact-billing (Android) — exact cost sheet + usage history

**Base:** Naje-Studio `905d5e2` (origin/master tip at start), worktree `/workspace/naje-wt-nov30-30a`, branch `nov30-30a-exact-billing`.

## nov30-30a2 — cached row + server-only prices (16:51 decisions)

Read `/workspace/owner-notes/nov30/EXACT-BILLING.md` (16:51) and `30a2-exact-billing.md`. Continued on the same branch; 30a's sheet/history work is kept.

### Changes
- `CostParse.parseLines` now treats `cached_input` as a required row whenever the server reports `tokens > 0`:
  - kept even when the line's amount is zero or the model has no published cached rate (record the token count instead of dropping it, per §0.4);
  - omitted when `tokens` is 0 or absent (spec: omit at zero);
  - unit price / token count / amount still come from the server's own `points_per_1m` / `usd_per_1m` / `points` / `usd` fields; nothing is invented.
- `CostParse.reply` keeps a cost object alive when its only surviving row is cached input (total 0). Such a payload now opens the sheet with the cached row instead of disappearing.
- `CostLineRow` shows «—» in the amount column when the server sent no points for a row (e.g. cached count with no published rate). All amounts remain server values.
- `UsageHistoryUi` preview fixture now uses regular list-rate numbers instead of old fixed-looking rates. Preview only; production rows are entirely server-driven.
- Both entry points are unchanged: a reply's `ReplyCostAffordance` and a Settings history row both call the same `ReplyCostSheet`. Both stay behind `UserFlags.metered` (`meteredBilling=true`).
- No header running counter; no vendor/model names.

### Tests added (`CostParseTest`, 5 new; 39 total across the two suites)
- `cachedRowIsKeptAndDerivedFromServerRates` — cached 12,000 tokens, amount derived from the server rates, Arabic label, unit price and quantity.
- `cachedRowWithTokensStaysEvenWithoutAPublishedRate` — count-only cached row survives.
- `cachedOnlyPayloadStillOpensTheSheet`.
- `cachedRowIsOmittedWhenTokensAreZero`.
- `historyCachedRowSurvivesToTheSameSheet` — Settings history parses the same cached row for the same sheet.

### Verified
```
./gradlew --max-workers=1 :app:compileDebugKotlin -q      # passes
./gradlew --max-workers=1 :app:testDebugUnitTest \
  --tests "com.qelva.naje.CostParseTest" \
  --tests "com.qelva.naje.MeterParseTest" -q             # passes (39 tests)
```
No device/emulator UI run is possible in this environment, so visual verification is compile + unit tests only. No `NAJE_CAPS` change, no Play upload, no release, no deploy.
**Spec:** `/workspace/owner-notes/nov30/EXACT-BILLING.md` §4.3 / §5 and `/workspace/owner-notes/nov27/specs/30s-exact-billing.md`.
**Server state:** branch `nov30-30s` was not merged into this worktree (it is still at `548e41a`). The client follows the §4.3 contract and parses defensively; no server code was merged or copied.

## Done

### 1. `cost` parsing (item 1)
- New `CostSheet.kt`:
  - `ReplyCost` + `ReplyCostLine` models: points, optional USD, tier, feature, `estimated`, lines with key/label/tokens/seconds/count/unit prices/amounts.
  - `CostParse.reply/fromEvent/fromMessage`. Reads the final SSE `meter.cost`, a top-level `cost`, `usage.cost`, and the persisted message/job shape. Old payloads without a `cost` object yield `null` and leave `meter.tokens`, balance, `budget_reached` and `usage_warning` untouched.
  - Zero-amount lines are dropped. Missing unit prices are derived from the server's own per-1M / per-second / per-unit rates, never invented.
  - Legacy line keys (`text_in`, `cached_in`, `cache_out`, `image_out`, …) map to the new vocabulary.
- `Msg` gained `costInfo: ReplyCost?` (default null). WebChat (`applyUsageAndBalance`, history mapping) and Chat.kt (build/developer streams, sandbox result, history mapping) populate it. `GET /v1/usage/history` rows are parsed by `UsageHistoryParse`.

### 2. Reply cost sheet (item 2)
- `ReplyCostAffordance` under a completed assistant reply: small muted `N نقطة · التفاصيل` control (no header chip, no running counter). Hidden while streaming, for non-replies, and whenever `meteredBilling=false`.
- `ReplyCostSheet`: modal bottom sheet, RTL in Arabic / LTR in English, Arabic-first labels.
  - Total at the top in points, optional USD.
  - Rows: label, unit price, quantity (tokens / seconds / images), amount. Cached input, uncached input, output, thinking, generated image/video/audio, video/audio seconds, search.
  - `estimated=true` → «تقدير» badge + a short note.
  - Tier/feature only (ناجي لايت/كور/برو/ماكس/ألترا، صورة، فيديو، صوت…). Server-supplied labels are filtered for vendor/model names; unsafe labels fall back to the plain Arabic/English map. No vendor or backend names reach user text.

### 3. Settings → الاستخدام (item 3)
- This base did not contain a rendered 12a usage screen (only `Metering.kt` + tests were present), so a flag-gated section was added to the Account/Settings screen: today / week / month totals (with optional USD) and a «السجل والتفاصيل» row.
- `UsageHistorySheet`: `GET /v1/usage/history?limit=&before=` cursor list; pull-to-refresh, skeleton, empty and error-retry states; tap on a row opens the **same** `ReplyCostSheet`. Old rows without a `cost` object open a total-only sheet from their `points`.
- With `meteredBilling=false` the section is not composed and the Spending card is byte-for-byte the old code path.

### 4. Tests (item 4)
- `CostParseTest.kt` (10 tests): §4.3 payload, nested event/message paths, missing `cost` on old payloads, zero-line omission, Arabic RTL labels, English toggle, vendor-name filtering, small-line formatting (0.00375 pt), unit price/quantity (per 1M, per second, images), history page/cursor, bare array and bad JSON.
- Existing `MeterParseTest.kt` still passes.
- `./gradlew --max-workers=1 :app:compileDebugKotlin -q` passes.
- `./gradlew --max-workers=1 :app:testDebugUnitTest --tests "com.qelva.naje.CostParseTest" --tests "com.qelva.naje.MeterParseTest" -q` passes (34 tests).

## Not done / limits
- No emulator or device UI run was possible in this environment; verification is compile + unit tests. The reply sheet, Settings section and both RTL/English layouts were not exercised on a running app.
- USD totals in Settings depend on the server adding `usd` next to `today`/`week`/`month`; when absent, only points are shown (as specified).
- The final server may name the history cursor differently; the parser accepts `next_before` / `nextBefore`, and a bare array, but a different cursor field name would stop infinite scroll (first page still renders).
- The existing Video Studio picker rate hints (pre-flag hold estimates in `Creatively.kt` / `GenControls.kt`) were left untouched; this job changes the cost sheet only. The sheet itself renders server lines and never a fixed per-second / per-image price.
- `EXACT-BILLING.md` §4.4 example A totals 0.905 pts while its own three row amounts add to 1.0 pts. The UI follows the server's row amounts and declared total; the doc arithmetic is not used anywhere.
- No change to `NAJE_CAPS`, no Play upload, no deploy, no signed release.

## Verification commands
```
./gradlew --max-workers=1 :app:compileDebugKotlin -q
./gradlew --max-workers=1 :app:testDebugUnitTest --tests "com.qelva.naje.CostParseTest" --tests "com.qelva.naje.MeterParseTest" -q
```
