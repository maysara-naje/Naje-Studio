# Naje Studio — Google Play in-app products

Package: `com.qelva.naje` · Billing Library `billing-ktx:8.0.0` (9.x needs Kotlin 2.3 metadata; project is on Kotlin 2.0 — upgrade Kotlin to move to 9.x).
All purchase buttons (Store studio + paywall/pricing cards → `PackageCard`) use Google Play only. No PayPal/web checkout on Android.

**Model: 4 tiers sold as one-time, consumable in-app products.** Subscriptions were considered and rejected for now. The site sells one-time packs, and the server credits points plus a permanent `highestPurchasedTier`, which is cumulative via max(). Selling subscriptions on Android only would make plans differ by platform and require expiry/downgrade logic the server doesn't have.

| Play product ID | Tier (rank) | Points | Price (USD base) | Highlights |
|---|---|---|---|---|
| `naje_lite`  | Naje Lite (1)   | 50  | **4.99**  | All image models · video ≤10s · Creatively (exclusive) · Naje Prompt (basic) |
| `naje_core`  | Naje Core (2)    | 110 (100 + 10 bonus) | **9.99**  | + Naje Developer · video ≤20s @1080p · Naje CV · more accurate answers & priority |
| `naje_pro`   | Naje Pro (3) | 230 (200 + 30 bonus) | **19.99** | + Naje Bot (own cloud computer, live take-control) · Naje Agent · 4K image/video · video ≤30s |
| `naje_ultra` | Naje Ultra (4) | 600 (500 + 100 bonus) | **49.99** | + video ≤40s top quality · early access to new models/features · top queue priority, more parallel bots/agents and longer sessions, Ultra badge (**marked "coming soon" in-app**) |

Old IDs `naje_points_50/100/200` were never created in Play. Don't create them.

### Server locks (naje-qv `android-steer`, commit `4746a47`, local only)
- `FEATURE_MIN_TIER`: Creatively 1 (Lite+), Source 1, Developer 2 (Core+), **Agent 3 (Pro+) for everyone**, Ad 3, **najeBot 3 (Pro+)**.
- Video limits on `/api/generate` (type=video, not edits): rank 0/1 up to 10s and 720p, Core up to 20s and 1080p, Pro up to 30s and 4K, Ultra up to 40s and 4K. Over the limit returns 402 `feature_locked` (feature `videoTier`) with the tier needed. The app opens the plans sheet.
- **Naje Bot:** the bot routes live on branch `naje-bots`, not here. The lock key exists, but `checkFeatureAccess(res, userDoc, 'najeBot')` still has to be added to the `/api/bots` create/run/acquire routes when the branches merge. The app already shows the plans sheet on 402.
- Not covered: Creatively's own video (it is already capped at 4–10s, so it fits Lite), Naje Ad scene videos (Ad is Pro+ anyway), and agent-tool videos.
- **Impact on live website users once deployed:**
  1. Earlier $10 (pkg_10) buyers lose Naje Agent until they reach Pro.
  2. Users with no purchase or the $5 pack can't make videos over 10s or at 1080p/4K. Before, Pro/Ultra models allowed 30–40s for anyone with balance.
  3. $10 buyers are capped at 20s and 1080p, so the Pro (30s) and Ultra (40s) models need tier 3/4. The web pickers still offer those options, and users will get a 402 "needs Naje Pro/Ultra" message.
  4. There is no web package for Ultra (tier 4) yet, so 40s video is only reachable via Play `naje_ultra` or admin.

## Flow
1. The app calls `launchBillingFlow` with `obfuscatedAccountId = sha256(firebase uid)`.
2. The app sends `POST /api/play/verify {productId, purchaseToken, orderId}` (Firebase ID token bearer).
3. Server (naje-qv branch `android-steer`, commits `74d4870` + `90e9973`, **local, not pushed**):
   - Calls Android Publisher `purchases.products.get`.
   - Requires `purchaseState=0` and a matching account hash.
   - In a transaction, credits the product's points and tier rank via its own map `PLAY_PRODUCTS` (naje_lite→1/50, naje_core→2/110, naje_pro→3/230, naje_ultra→4/600 per PRICING.md, Oct 2026), with the same fields as PayPal (`users.balance/points_balance/highestPurchasedTier`, `transactions` source=`google_play`).
   - Writes an idempotency doc `play_purchases/{sha256(token)}` and then calls `:consume`.
4. The client consumes as a fallback. Unconsumed purchases are re-verified on every app start, so a payment is never lost.

## Required setup (not done; needs you)
- Google Cloud project `gen-lang-client-0549025293`: enable the **Google Play Android Developer API**.
- Play Console → Users & permissions: invite the Cloud Run runtime service account email with the app permissions **View financial data** and **Manage orders and subscriptions**. It can take up to 24h to take effect.
- (Optional) Set the env `PLAY_PACKAGE_NAME` (defaults to `com.qelva.naje`).
- Upload the AAB to an internal/closed test track first. Billing only works for builds installed from Play and for license testers (Settings → License testing). Test cards don't charge.
- Recommended next step: Real-time developer notifications (Pub/Sub) for refunds/voids, using the `voidedpurchases` API to claw back points. Not implemented.
- `package.json` adds `google-auth-library` (already present transitively). Run `npm install` to refresh the lockfile before deploying.
- Policy note: the Store screen still has the **redeem code** box. That's fine for promo/gift codes you issue, but don't sell codes outside Play to unlock this app's content.
