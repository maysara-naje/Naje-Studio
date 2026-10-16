# Naje Ad: Web ↔ Android parity (web source: naje-qv `pages/NajeAd.tsx`, `lib/omniAd`)

| # | Web step / feature | Android | Status |
|---|---|---|---|
| 1 | Brief / script textarea | GenStudio prompt field | ✅ existed |
| 2 | Ad styles gallery (StyleGallery) | style chips + DNA cards | ✅ existed |
| 3 | Casting room (preset talent) | AdProControls cast list | ✅ existed |
| 4 | Upload own character (`characterImageBase64`) | AdUploads tile | ✅ added |
| 5 | Location scout + own location (`locationImageBase64`) | presets existed; upload tile | ✅ added |
| 6 | Product name + image (`productName`, `productImageBase64`) | AdUploads | ✅ added |
| 7 | Durations 10/20/30/40 s (`OMNI_DURATIONS`) | was 5/8 → now 10/20/30/40 with tier locks (40s → Ultra) | ✅ fixed |
| 8 | Resolution 360p/720p/1080p/4K + aspect | existed; locked options now show a lock and open the paywall | ✅ fixed |
| 9 | Beat interval 5/10/20/40 + per-window text (`beats`, `beatInterval`) | chips + slot fields (buildBeatSlots logic) | ✅ added |
| 10 | Pro control grid (camera, lighting, goal, audio) | existed; now also sent as separate fields | ✅ fixed |
| 11 | Scene cards (CastBoard) → `sceneCards`, `extraImages` | existed; `sceneCards` now sent explicitly | ✅ fixed |
| 12 | Produce button with points (`adui.produceCta`, estimateOmniPoints) | ceil(clamp(d,10,40)×rate×resMul×1.1), live pricing | ✅ added |
| 13 | Policy note (`adui.omniPolicy`) | under the button | ✅ added |
| 14 | Monitor: status / queue / progress / download | existing status line + result player with download | ✅ existed |
| 15 | Edit / extend a finished ad | existed | ✅ existed |
| 16 | Recent ads (generated_media, ownerId, type=video, 6) | AdRecent row | ✅ added |
| 17 | Not enough points / tier → upgrade | 402 opens PayGate | ✅ added |
| 18 | Tier gate (Naje Ad = Pro+) | server `FEATURE_MIN_TIER.najeAd = 3` + per-tier video limits in `/api/naje-ad/generate` (commit 49e3a39, local) | ✅ server |
| — | Android-only: image ad mode | kept (the web has no equivalent) | note |

Signature accent: **Tungsten** amber (#B07A1E light / #E3A845 dark), clapperboard "slate" mark, only inside Naje Ad. No gradients and no glow.
Email + password sign-in: supported (Backend.signIn/signUp/reset; screenshot 01-login-email).
Screenshots: app/src/test/snapshots… `61-ad-1..6` (+ dark).
