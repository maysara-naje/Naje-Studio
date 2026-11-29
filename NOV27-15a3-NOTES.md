# nov27-15a3 (Android) — resize, Brand Check, social pack, brandify

Branch `nov27-15a3`, worktree `/workspace/naje-wt-nov27-brand-android`. Base `def33ae` as given by the dispatcher. Server contract: spec `15s3`.

## What was done

All four surfaces are behind `brandResize` / `brandCheck` / `brandSocialPack` from config/me (`NAJE_BRAND_RESIZE` / `NAJE_BRAND_CHECK` / `NAJE_BRAND_SOCIAL_PACK`, same camel-case aliases as the existing kits flag). With every flag off nothing new renders. Each surface also hides itself alone when its own route answers 404/405/501, with an Arabic-only short fallback for other failures.

### 1. تغيير المقاس (`BrandResize.kt`)
- «مقاسات ثانية» chip on a finished Brand result (`status = done`).
- Bottom sheet lists the eight well-known destinations from a small local table (Instagram 4:5 / square / story, Facebook, X, LinkedIn, YouTube thumbnail, OG) plus any `destinations` the job already used, marked «مستعمل».
- Up to 20 selections; the picker stops at the 20th.
- `POST /v1/brand/resize` with `job_id`, `piece_name`, selected ids, and `kit_id` when a kit is selected/default.
- Spinner while running, then a two-column grid of results with Arabic label, `width×height`, and a download button. A child-job response is polled for its outputs and can be opened in the normal result/progress UI.
- 404 hides the surface and closes the sheet.

### 2. فحص الهوية (`BrandCheck.kt`)
- «فحص الهوية» chip on a finished job. `POST /v1/brand/check` with `job_id` (+ `kit_id` when a kit is selected/default); the server falls back to the job identity.
- Issue list with `حقّق` (block) / `انتبه` (warn), Arabic message, optional score.
- Selecting an issue highlights its `box` on the piece through the existing `BrandRegion` / `RegionCanvas`. Server boxes may be SVG pixels or 0..1; both are normalised and clamped.
- «صلّح» on safe issues calls `POST /v1/brand/check/:id/fix`; if the server only supplies an instruction, the normal edit flow is started with that instruction (`parent_id` is the current job).
- No issues: «التصميم مطابق للطقم».

### 3. باقة سوشيال (`BrandSocialPack.kt`)
- Entry from the kit sheet («باقة سوشيال» in طقومي) and from a finished result whose job has a kit.
- Short optional caption and offer fields. Empty fields are sent empty, so the server designs without a slogan; no copy is invented on the client.
- `POST /v1/brand/kits/:id/social-pack` (URL-encoded id). Shows avatar / post / story / cover / carousel; carousel slides are downloadable individually.
- «حدّث الباقة» re-runs with `?refresh=1`; a `logo_changed` response adds the Arabic hint that the kit logo changed. The same pill also works as a manual rebuild.

### 4. خلّيه على هوّيتنا (brandify)
- From the upload tray once a file has a server `file_id` (`POST /v1/brand/brandify` with `file_id` + `kit_id`), and from a finished old job (`job_id` + `kit_id`).
- Opens a kit picker, shows the existing progress dialog, and hands the returned child job to the normal result/poll UI.
- Brandify has no dedicated flag in the spec. It is visible while `brandCheck` or `brandSocialPack` is on, and a 404 on `/brand/brandify` hides brandify only (check/social stay available).

### 5. Labels and preview fixtures
- Destination labels are Arabic-first, with the existing English toggle still working (`قصة`, `منشور عمودي`, `غلاف يوتيوب`…).
- `BrandSamples` exposes `resizeItems`, `checkResult`, and `socialItems`. Preview subs `resize`, `check`, and `social` open the sheets with fixtures and no network. The check fixture uses the gallery job so the highlight box is visible.
- `BrandShot` gained `bc-brand-resize`, `bc-brand-check`, and `bc-brand-kits` screenshot cases.

## Files
- New: `app/src/main/java/com/qelva/naje/BrandResize.kt`, `BrandCheck.kt`, `BrandSocialPack.kt`
- Hooks: `BrandStudio.kt` (result tool row + composer dock), `BrandKits.kt` (kit detail social-pack button, compact kit strip in the composer, preview fetch guard)
- Test: `app/src/test/java/com/qelva/naje/BrandShot.kt`

## Audit report findings applied
- No model/vendor names in any user-visible string; only platform names (Instagram, Facebook, X, LinkedIn, YouTube) appear as destination labels.
- No client-side price or cost chip; the client sends ids/instructions only and the server meters the work.
- Preview data stays clearly separate from live routes; no preview path is presented as a real server result.
- Response parsers accept the documented flat shape plus a nested `job` / `pack` wrapper, so a small contract drift fails soft instead of crashing.
- `BUILD-ANDROID-01` (`org.gradle.java.home=/home/box/jdk21`) and the missing CI workflow (`TEST-01`) are outside this feature and were left untouched to keep the queue build stable.

## Verification
- `./gradlew :app:compileDebugKotlin --offline --max-workers=1 --console=plain` → `BUILD SUCCESSFUL`, `:app:compileDebugKotlin UP-TO-DATE` (exit 0). The earlier plain `--offline` run was killed by an external Gradle stop while the VM was running four builds; the 4 GB single-use daemon run completed and produced the `BrandResizeKt`, `BrandCheckKt`, and `BrandSocialPackKt` classes.
- `./gradlew :app:compileDebugUnitTestKotlin` still fails on pre-existing errors in `BotChannelsTest.kt`, `BotMemoryTest.kt`, and `BotVaultAndApprovalsTest.kt` (`GraphicsMode.Mode.NATIVE`, `NajeTheme`). Those files are untouched here; the app's debug Kotlin compile (the queue check) passes.
- No server is available in this worktree, so live `/brand/resize`, `/brand/check`, `/brand/social-pack`, and `/brand/brandify` responses were not exercised. Preview fixtures cover the UI; the routes fail soft when absent.
- Screenshot tests were added but not executed (unit-test compilation is blocked by the pre-existing Bot test errors above).

## Limits / notes
- The local destination ids mirror the names described in `15s3`; the server table remains the size source of truth. If the server uses different ids for the two Instagram post ratios, that mapping needs one-line alignment in `BRAND_CORE_DESTINATIONS`.
- Brandify visibility is derived from `brandCheck` / `brandSocialPack` because the spec defines only three flags.
- No `NAJE_CAPS` change, no new Gradle deps, no new permissions, no deploy/Play action.
