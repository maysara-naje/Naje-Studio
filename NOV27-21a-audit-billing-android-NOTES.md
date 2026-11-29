# nov27-21a-audit-billing-android — metered billing audit (12a)

Branch: `nov27-21a-audit-billing-android` (base `1bbc3735b6a977ce038f1a06839e0a8899d31a82`).
Area: the metered-billing client added by 12a — `Metering.kt`, its SSE wiring in
`Api.kt` / `NajeChatStreamingUi.kt`, and the billing display helpers it calls.

Commands used:

```
./gradlew :app:compileDebugKotlin --offline --max-workers=1        # pass
./gradlew :app:testDebugUnitTest --offline --max-workers=1 \
  --tests 'com.qelva.naje.MeterParseTest'                          # 24/24 pass
```

## Bugs found and fixed

1. **Token total counted cached tokens twice** (`Metering.kt`, `MeterTokens.total`).
   The 12s server contract sets `tokens.in = promptTokenCount`, which already contains
   `cachedContentTokenCount`, and `tokens.out` excludes `thinking` (billed as output).
   `input + output + cached + thinking` inflated the total by the whole cached count
   (a typical frame 1200/340/800/90 reported 2430 instead of 1630). Fixed to
   `input + output + thinking` with saturating addition, and non-negative fields.

2. **Arabic-locale crash on the Settings balance card** (`MainActivity.kt`).
   `"%.1f".format(it)` without a locale produced `١٢٫٥` on an Arabic device, then
   `bal!!.toDouble()` threw `NumberFormatException` inside composition. Verified with
   the local JDK: `String.format("%.1f", 12.5)` under `Locale("ar")` is
   `U+0661 U+0662 U+066B U+0665` and `Double.parseDouble` rejects it. The card now uses
   `LiveBalance.shortText()` (`Locale.US`).

3. **Locale-dependent label matching** (`Metering.kt`, `featureLabel`/`tierLabel`).
   `lowercase()` on the default locale turns `IMAGE` into `ımage` under Turkish, so
   bills were labelled «أخرى» / tier returned `null`. Switched to `Locale.ROOT`.

4. **`"delivery"` was classified as Live voice** (`Metering.kt`). The Voice branch used
   `contains("live")`, which matches any feature name containing that substring. It now
   matches `live` / `live_*` only.

5. **Points formatter leaked `NaN`, `Infinity`, and saturated huge values**
   (`Insufficient.kt`). `fmtPts(NaN)` rendered `NaN`, `fmtPts(Infinity)` rendered
   `9223372036854775807`, and any integral value above `Long.MAX_VALUE` did the same.
   Non-finite now renders `0`, and only integral values inside the safe range use
   `toLong()`.

6. **Insufficient-balance payload accepted non-finite / negative points**
   (`Insufficient.kt`). `Infinity` and `-3` reached the card and its messages. Parsing
   now clamps missing/non-finite/negative `estimate_points`, `balance_points`, and
   `spent_points` to 0.

7. **Weekly plans showed a monthly usage percentage** (`Metering.kt`,
   `UsageStore.fromJson`). The fallback percentage always divided the *month* total by
   the plan points, so a weekly plan hit 100 % after one month's spend. It now uses
   `week` / `today` / `month` according to `period`. Also: `plan_points: 0` from
   `/v1/usage` no longer hides a valid summary value, and percentages round (79.6 → 80,
   82.5 → 83) instead of truncating, so the bar agrees with the 80 % warning.

8. **Credit lots and renewal dates were parsed too strictly** (`Metering.kt`).
   Negative or non-numeric lot points reduced the displayed extra balance; a non-number
   `renewsAt` (ISO string or seconds) showed “renewal is off”. Lots now count only
   positive finite points, and `renewsAt` goes through the same `parseTime` as
   `resets_at` (ms, seconds, or ISO-8601).

9. **Malformed / oversized reset timestamps** (`Metering.kt`, `parseTime`). Values
   such as `1e300` became `Long.MAX_VALUE` and were formatted as a year-292-million
   date; padded numeric strings were dropped. Numeric strings are trimmed, and
   timestamps outside 1970–2100 are treated as unknown.

10. **`LiveBalance` accepted non-finite balances** (`LiveBalance.kt`). `Infinity`
    survived `set()` and was displayed as `0` while the stored value stayed infinite.
    `set()` now requires `isFinite()`.

11. **Arabic billing copy mixed digit systems** (`Subscriptions.kt`, `Plans.kt`,
    `MainActivity.kt`). `subscriptionTerms`, the top-up/pricing notes, the spending
    header, and the low-balance line hard-coded `٣` / `٣٠` / `١٠`, while every dynamic
    number in the app is Latin (`DETAILS_300.md` #194, owner preference). Switched to
    Latin digits. `Skills.kt`’s credit estimate also formats with `Locale.US` now.

Also hardened `resetPhrase`: Arabic now says «ساعة» / «ساعتين» / «N ساعات» / «N ساعة»
instead of always «N ساعة», and the comment no longer implies Arabic-Indic digits.

## Tests added (`app/src/test/java/com/qelva/naje/MeterParseTest.kt`)

15 new tests, 24 total in the class:

`tokenTotalDoesNotCountCachedTwice`, `featureLabelsAreLocaleIndependent`,
`balanceLabelsAreLatinUnderArabicLocale`, `liveBalanceIgnoresNonFiniteValues`,
`insufficientFormatterHandlesNonFiniteAndHugeValues`,
`insufficientParsingRejectsNonFiniteAndNegativePoints`,
`parseTimeRejectsImplausibleAndTrimsStrings`, `usageWarningPercentRounds`,
`usagePercentFollowsThePlanPeriod`, `usagePercentRoundsAndFallsBackWhenPlanPointsAreZero`,
`creditsFallbackIgnoresBadAndNegativeLots`, `subscriptionRenewalAcceptsMillisAndIsoStrings`,
`budgetAndWarningStayBehindTheFlag`, `resetPhraseBoundaries`,
`arabicBillingCopyUsesLatinDigits`.

Verification that they cover the bugs: restoring the previous `Metering.kt` and
`Insufficient.kt` (keeping the new test file) makes **12 of the 24 fail** —
`tokenTotalDoesNotCountCachedTwice`, `featureLabelsAreLocaleIndependent`,
`insufficientFormatterHandlesNonFiniteAndHugeValues`,
`insufficientParsingRejectsNonFiniteAndNegativePoints`,
`parseTimeRejectsImplausibleAndTrimsStrings`, `usageWarningPercentRounds`,
`usagePercentFollowsThePlanPeriod`, `usagePercentRoundsAndFallsBackWhenPlanPointsAreZero`,
`creditsFallbackIgnoresBadAndNegativeLots`, `subscriptionRenewalAcceptsMillisAndIsoStrings`,
`budgetAndWarningStayBehindTheFlag`, `resetPhraseBoundaries`. With the fixes, all 24 pass.

The Settings crash is pinned by `balanceLabelsAreLatinUnderArabicLocale`, which asserts
the label stays ASCII/Latin under `Locale("ar")` and round-trips through `toDouble()`.
The old inline expression is the one shown failing in bug 2 above.

## Left undone / residual risks

- **The 12a UI surfaces are still not wired up.** `MeterUi.budget`, `MeterUi.warning`,
  `MeterUi.showUsage`, `UsageStore.summary`, and `resetPhrase` have no consumer: there is
  no Settings «الاستخدام» page, no «كمّل؟» budget card, no ≥80 % banner, and no Build
  cap picker. The branch only ships the silent balance/usage ingestion. Building those
  screens is UI work that this JVM-only audit lane cannot verify on a device, so it was
  left for the UI lane; the parsing and formatting they need are now covered.
- **Monotonicity can be bypassed by the drawer poll and legacy balance events.**
  `LiveBalance.refresh()` (`/api/user/balance`, every 3 s while the drawer is open) and
  the legacy `newBalance` / `balance` handlers call `LiveBalance.set()` directly, outside
  `MeterRun`’s guard. A poll that lands before a commit, or a reordered legacy frame, can
  briefly raise the number during a run. Fixing it needs one shared active-run guard across
  `Chat.kt`, `Api.kt`, `SourceLib.kt`, and the drawer; that was too broad for this pass.
- `MeterUi.last` is still updated for a stale meter frame that `MeterRun` rejects. Nothing
  draws it today (the usage page would read the server), so it is inert.
- Meter frames are applied even when `meteredBilling` is false (budget/warning are gated).
  That keeps a live balance for an older client, and a server with the flag off does not
  emit `meter` frames, so the flag-off UI is unchanged.
- No on-device or screenshot verification was possible/runnable in this lane; only the
  Kotlin compile and JVM/Robolectric tests above were run.
- The storefront name “Google Play” stays in billing copy because it is the platform where
  subscriptions are managed. No AI provider or model names were added; tier labels remain
  `lite|core|pro` → «خفيف/أساسي/متقدّم».
- `NAJE_CAPS`, signing/keystore, versionCode, and `app/google-services.json` were not
  touched, and no secrets or tokens were printed.
