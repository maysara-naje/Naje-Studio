# nov27-4a — Android Background Generation Paths App-Wide

Branch: `nov27-4a` (based on `844b3f1`)

## Summary of Completed Work

All 6 acceptance items were implemented and verified with both `./gradlew :app:compileDebugKotlin -q --offline` and `./gradlew :app:assembleDebug -q --offline` passing cleanly.

### 1. Background image generation delivery by chat ID (`d52386e`)
- **Root causes found**:
  - Server stores `permanentMediaUrl` as relative `/api/media-gcs?...` paths; `WebChat.kt` previously passed relative paths directly into `Msg.media` without prepending `BuildConfig.API_BASE`.
  - `activeJobId` lived only in local Composable state, so switching chats or backgrounding/killing the app lost tracking and rendered a false "interrupted" message instead of resuming `generation_jobs`.
- **Fixes**:
  - `Api.kt`: Added `normalizeMediaUrl()`, `extractGeneratedMedia()`, expanded `findMedia()` (`/api/media`, `/api/artifacts`, `/v1/files/`, `data:image/`), and expanded terminal job state handling in `Backend.pollJob()`.
  - `Resume.kt`: Added `activeJobIdState` to `LiveChats.Live` and added persistent `BgGenJobs` coordinator (SharedPreferences `naje_bg_gen_jobs`) that tracks `(jobId -> chatId)`, polls in `AppScope.scope`, and delivers finished images/messages directly into `LiveChats.get(chatId)`, Firestore `messages/assistant_{jobId}` (stable doc ID prevents duplicates), and `ChatCache`.
  - `NajeWorkService.kt`, `WebChat.kt`, `MainActivity.kt`: Kept foreground work service alive while `BgGenJobs.hasActive()`, wired `BgGenJobs.track`/`complete`/`nudge`/`checkRemoteForChat`, and resumed tracked jobs on app start/foreground (`ON_START`).

### 2. Naje Brand polling recovery, retry, and resume on reopen (`a41b51d`)
- **Root causes found**:
  - `BrandStudio.kt` `poll()` ran an unbounded `while (true)` loop with `getOrNull() ?: continue`, no consecutive-error limit, no stall timeout, no `try/finally { busy = false }`, and an unguarded `Converse.turn(...)` call that could throw and permanently lock the composer.
- **Fixes**:
  - `BrandStudio.kt`: Added `try/finally { if (!handedOff) busy = false }`, consecutive error cap (6 retries, immediate stop on 401/403/404/410), stall timeout (180s idle / 12m total), 90s timeout on `beginBrief`/`sendAnswer`, `runCatching` around `Converse.turn`, blank `jid` guards, `ON_START` auto-resume observer, and Arabic/English Retry actions on both the error strip and failed/timed-out `BrandResult` cards.

### 3. Guard Brand result payload rendering (`055cd88`)
- **Root causes found**:
  - `aspectOf()` could return `NaN`/`Infinity`/`<= 0`, crashing `Modifier.aspectRatio(...)` as soon as a Brand result rendered.
  - Unsafe `getJSONObject`/`getString` calls threw `JSONException` on partial/null payloads, and `BrandPic` used raw `AsyncImage(url)` without URL normalization or error fallback.
- **Fixes**:
  - `BrandChat.kt`: Added `safeBrandAspect()`, hardened `aspectOf()`, `brandPieces()`, `BrandGallery`, `Thumbs`, and upgraded `BrandPic` to `SubcomposeAsyncImage` with `imageModel()`, loading indicator, and tap-to-retry fallback.
  - `BrandStudio.kt`: Replaced unsafe JSON accessors with `opt*`, guarded scroll animations in `runCatching`, removed `cur!!`, fixed `BrandUserBubble` text color, hardened `DesignImage`, and added fallback UI for empty/partial Brand results.

### 4. Auto-save Brand and all generated images into المكتبة (`50d0bf7`)
- **Root causes found**:
  - `GallerySource.load()` filtered `if (u.startsWith("http"))` before normalizing relative `/api/media-gcs?...` URLs, silently dropping server-generated images.
  - Brand jobs never wrote to `generated_media`, and `GallerySource` did not pull `/v1/brand/jobs` outputs or `Local.files(ctx)`.
- **Fixes**:
  - `Gallery.kt`: Added `MediaLibrary` (`save`, `saveAll`, `saveBrandJob`, observable `version`) writing immediately to `Local.addFile` and syncing to Firestore `generated_media` (deduped by `mediaKey`). Fixed `GallerySource.load(ctx)` to normalize URLs first, merge `generated_media` + `/v1/brand/jobs` + `Local.files(ctx)`, and refresh automatically on `MediaLibrary.version`.
  - Hooked `MediaLibrary` saves across `BrandStudio.kt`, `Resume.kt`, `WebChat.kt`, `Chat.kt`, `Studios.kt`, and `Ident.kt`.

### 5. Generated image display sizing, aspect ratio, placeholder swap, and viewer (`76b16ec`)
- **Root causes found**:
  - `detached = true` for image generation suppressed `InkPlaceholder`.
  - `InteractiveMediaImage` and `MediaItem` lacked a measured aspect-ratio container and loading slot (causing collapse/jump or grey pillarbox bars), and `isImage()` misclassified `/api/media-gcs?...mp4` as an image.
- **Fixes**:
  - `ImageDeck.kt`, `ImageStudio.kt`: Normalized URLs, added smooth 220ms crossfade, crisp `px = 1600` fullscreen viewer, and loading/retry states.
  - `Chat.kt`, `ChatExtras.kt`, `WebChat.kt`, `Resume.kt`: Fixed `isImage()`, added `parseAspectRatio()` and `PendingMediaState` in `MsgExtrasStore`, added in-place `Crossfade` from `InkPlaceholder` to final image, sized portrait/landscape images cleanly to their real aspect ratio (portrait capped to 320dp width), and ensured tap opens `ZoomDialog`.

### 6. Real server uploads with byte progress and send gating (`e7baa45`)
- **Root causes found**:
  - Picked attachments in `WebChat.kt`, `Chat.kt`, and `BrandStudio.kt` only called local `readCapped` (~15ms from flash storage) and never uploaded to the server when picked, making them appear "instant without loading".
  - Composer send buttons had `(!waiting || busy)` / `(!holdSend || busy)` which bypassed send gating whenever `busy` was true.
- **Fixes**:
  - `Api.kt`: Added `Backend.UploadedFile`, chunked `ProgressRequestBody` (8KB streaming writes with live byte progress), `Backend.uploadFileWithProgress()` (`POST /v1/files` up to 40MB with fallback to `POST /api/upload-media`, 401 refresh, real `sent / total` bytes callback), and `formatUploadBytes()`.
  - `WebChat.kt`, `Chat.kt`, `BrandStudio.kt`, `MediaStudioModals.kt`, `MediaStudioPolish.kt`: Upload picked files immediately on pick with live percentage, `sent / total` bytes, bottom progress bar, tap-to-retry on upload error, and strict send gating until every attached file finishes uploading without error.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline` — **PASS**
- `./gradlew :app:assembleDebug -q --offline` — **PASS**
- Diff audited: no `NAJE_CAPS` changes, no secrets/tokens, no vendor/model names in user-visible text, Arabic-first RTL preserved with English toggle support.

## Not Done / Environment Notes
- All 6 code acceptance items are implemented, committed, and verified.
- `git push -u origin HEAD` is blocked in this non-interactive environment because `origin` uses HTTPS without stored credentials (`Username for 'https://github.com':`). All commits remain cleanly saved on local branch `nov27-4a` ready to push once credentials are available.
