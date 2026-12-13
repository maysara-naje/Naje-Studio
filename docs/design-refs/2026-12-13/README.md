# NAJE design references — 2026-12-13

Assets only. Nothing here is compiled or packaged into the app; this folder exists so the
GitHub Copilot coding agent can read the owner's references directly from the repository.

## Files

| Path | What it is | Used by |
|---|---|---|
| `app-icon-source.png` | Owner's new **no-ring** N (white/gold 3D ribbon N on #000000), 1254x1254. The owner chose this as the app icon ("تمام ايقونة التطبيق على هاد"). | Launcher icon, Play 512 |
| `owner-ring-logo/owner-ring-logo-white-on-black-1254.png` | Owner's **ring** logo: white/gold N with the gold orbit ring, on black, 1254x1254. Sent 16:18. | Splash + loaders (dark) |
| `owner-ring-logo/owner-ring-logo-black-on-white-882x887.png` | Owner's **ring** logo: black/gold N with gold orbit ring, on white, 882x887 (slightly non-square, ~5px shorter than tall). Sent 16:18. | Splash + loaders (light) |
| `owner-ring-logo/owner-noring-logo-black-on-white-1254.png` | No-ring black/gold N on white, 1254x1254. Light-background counterpart of `app-icon-source.png`. Sent 16:18. | Reference only |
| `naje-dark-current.jpg` | Current NAJE dark theme home screen (blue-black background ~#0B0C0E, blue-tinted #171A23 chips, dark composer ~#121420). This is the "sheen / gradient" look the owner does NOT want. | Dark theme "before" |
| `gpt-dark-reference.jpg` | ChatGPT Android dark theme: pure #000000 background, flat #2F2F2F/#303030 composer and round icon buttons, light grey placeholder. The colour style the owner asked for. | Dark theme "after" target |
| `naje-brand-flat/` | Flat brand set: `naje-n-flat-{black,white,gold}.svg`, `naje-n-ring-mono-{black,white}.svg`, PNG exports in `png/{black,white,gold,ring-black,ring-white}/`, Android notification icons `android-notification/ic_stat_naje_{mdpi_24px,hdpi_36px,xhdpi_48px,xxhdpi_72px,xxxhdpi_96px}.png`, `contact-sheet.png` overview. | Monochrome layer, notification icon, flat marks |
| `owner-brand-drop/` | The owner's Android drop (zip "naje-android"): `java/com/naje/studio/ui/NajeBrand.kt` (animated N with orbiting comet, `NajeLogo`, `NajeWordmark`, `NajeBrand`), `LineMorph.kt`, `AshReveal.kt`, `LoginScreen.kt`, `README.md`, and `res/drawable-nodpi/naje_n_{white,black}.png`, `naje_n_order_{dark,light}.png`. `naje-android-owner-drop.zip` is the original zip, byte-for-byte. | Thinking indicator, login screen, in-app logos |

## Placement rules agreed with the owner

- No-ring N: app icon (launcher) and favicon.
- Ring version: splash screen and loaders.
- Flat white N: notification small icon.
- Dark theme: flat ChatGPT-style colours, no sheen or gradients.

Draft PR #58 (`feature/supplied-login-thinking-ui`) already adapted the owner's drop into
`app/src/main/java/com/qelva/naje/loginbrand/` and added the four `naje_n_*` PNGs.
