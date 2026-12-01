# dec1-31a-unlock-purchase (Android) — remove the lock on buying / subscribing

**Base:** `a3dc06fe` (`main`/`master` `905d5e2f` + clean `nov30-30a-exact-billing`).
**Worktree:** `/workspace/naje-wt-dec1-31a` · **Branch:** `dec1-31a-unlock-purchase`.

## What the lock was

`Plans.kt` → `PlanRow` replaced the «اشترك الآن» / "Subscribe now" button with a **disabled «قريباً» / "Coming soon"**
button whenever `Billing.hasStoreProduct(p.id)` was false. That helper only returns true when the Play product
details are already cached (`details.containsKey(pid)` and not in `missing`). In production that cache is filled by
the launch-time `queryProductDetailsAsync` call, so any transient Play/network failure, a failed first query, or a
delayed product response left every plan row permanently at «قريباً» with no way to buy and no way to retry. It was
a UI lock built on a cache miss, even though `Billing.buy()` could load products and start the real Play flow.

## Changes

- `Plans.kt` `PlanRow`:
  - Removed the `!ready` branch that rendered the disabled «قريباً» button.
  - The Subscribe button is now always rendered and enabled (unless `Billing.busy` is set), and it calls the same
    `Billing.buy(activity, p.id)` → real `launchBillingFlow` path. Play accepts or rejects the purchase.
  - When product details have not loaded yet, a quiet line under the button says «ما قدرنا نحمّل خيارات الدفع.» /
    "Couldn't load payment options." with an «إعادة المحاولة» / "Retry" action. It never hides or disables buying.
  - `PlansContent` now calls `Billing.refreshStore()` when the screen opens, so a stale/failed launch query is
    re-run and localized prices refresh.
- `Billing.kt`:
  - Added `refreshStore()`: reconnects if needed and re-queries product details when the cache is empty or the last
    query failed (including unfetched products).
  - Added `retryStore()`: explicit user retry that reconnects and re-queries.
  - `hasStoreProduct()` is now documented as a price/preview cache hint only. The function is kept (exported API),
    and all real purchase paths still go through Play.
- Unchanged on purpose: `launchBillingFlow`, `onPurchasesUpdated`, `/api/play/subscription/verify`,
  `/api/play/verify`, `/api/play/sync`, acknowledgement/consume, the 20s watchdog and every failure message.
  No fake purchases, no bypass, no local unlock.
- Untouched on purpose: tier locks on unpaid capabilities (normal), `AppLock` (PIN), `NAJE_CAPS`, the
  preview-only `billing-unavailable` card (debug screenshots only; `PreviewFlags.screen` is force-null in release),
  and the exact-billing cost sheet / usage UI from `nov30-30a`.

## Verified

```
./gradlew --max-workers=1 :app:compileDebugKotlin -q   # passes
./gradlew --max-workers=1 :app:assembleDebug -q        # passes
app/build/outputs/apk/debug/app-debug.apk              # 40 MB, built 2026-12-01
```

No emulator is available in this environment (`adb` is not installed), so the Plans screen was not exercised on a
running device. Verification is compile + debug APK build.

## Limits / notes for the owner

- A sideloaded debug APK still cannot buy through Play (Play refuses installs that did not come from Play). The app
  now shows the exact Play error with retry instead of a permanent «قريباً»; install the build from Play (internal /
  closed track or a license-tester account) to complete a real purchase.
- If a specific SKU truly does not exist in Play Console, tapping Subscribe now shows the specific "product not
  available" error from Play. The fix for that case is creating/activating the product in Play, not hiding the CTA.
- No `NAJE_CAPS` change, no Play upload, no deploy, no signed release, no merge to `main`/`master`.
