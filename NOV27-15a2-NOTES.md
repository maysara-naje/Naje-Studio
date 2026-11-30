# nov27-15a2 — Android logo variation gallery, mockups, pack download

Branch: `nov27-15a2` (based on `def33ae`, 15a1). Worktree: `/workspace/naje-wt-nov27-gb-15a2`.

## What changed

- New `app/src/main/java/com/qelva/naje/BrandLogoPack.kt`.
- Hooks only in `BrandChat.kt` (`BrandGallery` gets one optional `onReload` parameter and one section call) and `BrandStudio.kt` (flag load, gallery sample fixtures, one refresh helper passed to the result).
- No new Gradle dependency, no manifest or permission change, no `NAJE_CAPS` change, no billing UI.

### Flag

- `BrandLogoPackFlags.on` reads `brandLogoPack` from `GET /api/me/flags` and `GET /v1/me` (also accepts `NAJE_BRAND_LOGO_PACK` / `brand_logo_pack` / `logoPack` if a config response nests it). Missing or false = the section returns immediately, so the existing gallery is unchanged.
- A 404/405/501 from the pack endpoint sets `routeOk = false`: the whole logo-pack block is hidden for the session. Other failures show one short Arabic line, never a stack or raw server error.
- The section is also rendered in the debug design preview for `sub == "gallery"` only, so screenshots work without the network.

### 1. معرض النسخ

- Parses `variations[]` from a finished job (`role`, `format`, `url`, `width`, `height`, `id`). Also accepts nested `formats` / `files` arrays or objects and a `logo_pack.variations` wrapper, so the app does not depend on one exact serialization.
- Groups entries by role and shows a horizontal RTL `LazyRow` labelled «نسخ الشعار» with the Arabic role names: ملوّن شفاف، ملوّن على أبيض، على لون الهوية، أسود، أبيض، مربّع، أفقي، أيقونة، فافيكون. Unknown roles fall back to «نسخة أخرى»; common destination aliases (`logo_primary`, `logo_horizontal`, `business_card`, `signage_horizontal`, `tshirt_print`, …) are mapped too.
- Each card uses a checkerboard tile so transparent variants read correctly. SVG/PNG/PDF chips appear when a role has several formats; the chip selects the format used by the viewer and the download.
- Tap opens a full-screen dialog; long-press or the small download button calls the existing `brandDownload`.
- PDF/SVG files fall back to a format badge when Coil cannot decode them; the download still targets the real file.

### 2. مووك أب

- Second RTL row «على المنتجات» from `mockups[]` with Arabic labels for card / signage / apparel / phone (and alias roles). Tap opens full screen; long-press or the download button downloads the PNG. The cards say «معاينة · مو قابلة للتعديل» because these are not editable in this job.

### 3. تحميل الباقة

- The existing «تحميل الكل (ZIP)» and «دليل الهوية (PDF)» pills are untouched.
- No second ZIP button is added when the bundle already exists. A dedicated `logo_pack_zip_url` gets one «تحميل باقة الشعار (ZIP)» pill, and only when it differs from `bundle_zip_url`.
- On a finished logo/kit/identity job with no `variations[]`, no `mockups[]` and no dedicated ZIP, the block shows «جهّز باقة الشعار» with «جهّز الباقة». It calls `POST /v1/brand/jobs/:id/logo-pack`, or `POST /v1/brand/kits/:kitId/logo-pack` when the job carries a valid `kit_id`, then asks the screen to re-fetch the job and merges `variations` / `mockups` / `logo_pack_zip_url` from the response immediately. No cost text is shown; metering stays in Settings > الاستخدام.

### 4. Preview fixtures

- `BrandSamples.galleryJob` now carries a fake 9-role variation row (12 files including SVG/PNG/PDF chips) and two mockups (card + signage), all local `preview:` art. Sample quote prices and all other sample jobs are unchanged.

## Verification

- `python3 scripts/check_vendor_strings.py` → PASSED (no vendor/model names in user-visible strings).
- `./gradlew :app:compileDebugKotlin --offline --console=plain --no-daemon -Dorg.gradle.jvmargs="-Xmx6g -XX:MaxMetaspaceSize=1536m"` → **BUILD SUCCESSFUL** (19m 48s).
- A follow-up run with the repository’s default `gradle.properties` (`-Xmx3g`) and no edits reported `:app:compileDebugKotlin UP-TO-DATE` → **BUILD SUCCESSFUL** (2m 11s).
- Two earlier compile attempts with the default 3 GB heap were killed by `OutOfMemoryError` inside Kotlin IR codegen for the unrelated `NajeComputer.kt`; the larger-heap run above compiled the whole module including the new file without errors.
- Roborazzi gallery screenshot was attempted with `SHOTS=bc-brand-gallery`. Test compilation is blocked by pre-existing failures in other test files (`BotChannelsTest.kt`, `BotMemoryTest.kt`, `BotVaultAndApprovalsTest.kt`: unresolved `GraphicsMode.Mode.NATIVE` / `NajeTheme`), so no screenshot was produced. No emulator/device is connected, so the Compose flow was verified by compile and code review rather than a device run.

## Limits / not done

- The server 15s2 implementation is not present in this worktree; the parser follows the spec and accepts the common alternate nesting, but a live end-to-end check against a 15s2 server was not possible.
- The kit pack endpoint is used only when the finished job itself exposes `kit_id`. There is no extra lookup from a saved kit back to the job.
- 15a1 kit UI is not wired into Brand here; that file is unchanged apart from reuse of its flag/error helpers.
- Screenshot/dark/LTR variants beyond compile were not captured because of the test-source baseline failure above.
- Audit report items outside this screen (Gradle Java path portability, web/Bots contracts) were left untouched; no secrets, keys, billing, NAJE_CAPS or deployment settings were changed.

## Summary

Done: flag-gated variation gallery, mockup row, full-screen preview/download, dedicated ZIP pill, on-demand pack request with job refresh, and local gallery fixtures. Not done: live server round-trip and device screenshot verification (no 15s2 server in this worktree, no device, baseline test-source errors).
