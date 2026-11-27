# NOV27-6a Notes — Android Mic, Camera, Gallery

## Done

### 1. In-App Streaming Dictation (Removed `RecognizerIntent` / Google Speech Screen)
- **`Api.kt`**: Added `Backend.sttSocket(l)` connecting to `wss://<API_BASE>/api/stt/stream` (matching `nov27-6s` server protocol). Authenticates strictly via `Authorization: Bearer <Firebase ID token>` header (never `?token=` in URL, aligned with `_report.md` workstream A / `nov27-6s` hardening). Automatically syncs `LiveBalance` when `closed.newBalance` is returned and sets `PayGate.reason` on `insufficient_balance`.
- **`Dictation.kt`**: Implemented:
  - `NajeSttStreamClient`: captures 16 kHz LINEAR16 mono PCM via `AudioRecord` (`VOICE_RECOGNITION` with fallback to `MIC`, optional `NoiseSuppressor` and `AutomaticGainControl`), streams 50 ms binary PCM chunks (`1600` bytes) to `/api/stt/stream`, sends `{"type":"start","language":...,"sampleRateHertz":16000}` on open, and sends `{"type":"end"}` on stop to flush pending final transcripts.
  - Automatic silence detection: stops after `2.2 s` of silence once speech/transcript is heard, or `6.0 s` of initial silence, plus a `119 s` safety cap under the server's `120 s` ceiling; also stops immediately on tap.
  - `DictationInterimVisualTransformation` + `joinDictationText`: writes live interim results directly into the composer styled in muted gray (`W.muted`) and transitions them to normal ink (`Ink`) when finalized.
  - Arabic-first error handling (with English toggle) and vendor-name scrubbing (`scrubSttVendorNames`): handles missing `RECORD_AUDIO` permission, offline/network errors, `401`/`402`/`403`/`429`/`404`/`503` HTTP rejections, and WS error frames with Arabic toasts while preserving all previously typed text. Zero vendor names in UI.
  - `rememberNajeDictation`: shared Compose dictation state with permission launcher and lifecycle cleanup.
- **`WebChat.kt`, `Chat.kt`, `NajeLiveCallOverlay.kt`**:
  - Removed all `RecognizerIntent` and `SpeechRecognizer` usage.
  - Wired in-app streaming dictation into `WebComposer` (`WebChat.kt`), `Composer` (`Chat.kt`), and `NajeLiveCallOverlay`.
  - Kept the mic button visible even when text is already typed so users can append dictation or tap to stop while recording, with a pulsing red stop indicator and Arabic-first `"يستمع…"` / `"Listening…"` status label.

### 2. Full-Screen CameraX Camera Overlay (Reference `33.jpg`)
- **`LiveCamera.kt`**: Added `NajeFullScreenCamera`:
  - Full-bleed edge-to-edge CameraX `PreviewView` (`FILL_CENTER`) with tap-to-focus and focus ring feedback.
  - Centered bottom big white round shutter button (`78.dp` outer ring + `64.dp` solid white circle) with capture flash blink and progress indicator while saving.
  - Top bar: Close `X` button and Flash mode cycle (`Off` -> `Auto` -> `On` using CameraX `ImageCapture.FLASH_MODE_*`).
  - Bottom bar: Gallery thumbnail button (loads latest `MediaStore` thumbnail when already accessible, falls back cleanly to gallery icon without extra permission prompts; opens `PickVisualMedia`), centered shutter, and Flip Camera (`DEFAULT_BACK_CAMERA` <-> `DEFAULT_FRONT_CAMERA`).
  - Captures JPEG via CameraX `ImageCapture` into `cacheDir/cam/shot_<ts>.jpg` and returns a `FileProvider` `Uri`.
- **`WebChat.kt`, `Chat.kt`**:
  - Replaced `ActivityResultContracts.TakePicture()` system camera launch with `NajeFullScreenCamera`.
  - Captured photos pass directly into `takeUri(...)` (`WebChat.kt`) and `attachOneUri(...)` (`Chat.kt`), attaching to the composer with live upload progress (`ReadRing`, percentage, and byte counters via `Backend.uploadFileWithProgress`).

### 3. Album in `+` Opens Photo Gallery (`PickVisualMedia`), Not Files
- **`WebChat.kt`**: Verified `AttachSheet` album option uses `PickMultipleVisualMedia(ImageOnly)` and updated `NajeImageStudioDialog.onPickReferenceImage` from `OpenMultipleDocuments("image/*")` to `PickMultipleVisualMedia(ImageOnly)`.
- **`Chat.kt`**: Upgraded `galLauncher` to `PickMultipleVisualMedia()` and added dedicated **الألبوم** (`PickVisualMedia.ImageOnly`), **فتح الكاميرا** (`NajeFullScreenCamera`), and **إرفاق ملف** (`OpenMultipleDocuments`) rows to `ComposerSheet` (`+` menu).
- **`PhotoBooth.kt`**: Replaced `ActivityResultContracts.GetContent()` (`"image/*"`) with `ActivityResultContracts.PickVisualMedia()` (`PickVisualMedia.ImageOnly`).

### 4. Tests & Audit Hygiene (`_report.md`)
- Added `app/src/test/java/com/qelva/naje/DictationTest.kt` covering STT WebSocket frame parsing, text joining, PCM16 RMS silence detection, gray interim `VisualTransformation`, vendor-name scrubbing, and source guards verifying zero `RecognizerIntent` / `SpeechRecognizer` in `WebChat.kt`, `Chat.kt`, and `NajeLiveCallOverlay.kt`.
- No secrets, tokens, or `NAJE_CAPS` modified; no keystore/signing changes; no deploy/gcloud/Play commands run.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline` — **PASSED** (exit 0)
- `./gradlew :app:assembleDebug -q --offline` — **PASSED** (exit 0)
- `./gradlew :app:testDebugUnitTest --offline` — **Blocked by offline cache** (unit-test artifacts `junit:4.13.2`, `robolectric:4.14.1`, `roborazzi:1.40.1`, `ui-test-junit4` are not present in the local offline Gradle cache). `DictationTest.kt` was added for CI / online test runs.

## Not Done / Remaining Verification
- Running `testDebugUnitTest` requires online Gradle resolution (unit test dependencies are not in the offline cache).
- Live on-device audio streaming against `/api/stt/stream` and live CameraX shutter test require a physical device / emulator and deployed `nov27-6s` server with Cloud Speech-to-Text V2 enabled (out of scope per hard rules).
- `git push -u origin HEAD` failed in this non-interactive environment (`fatal: could not read Username for 'https://github.com': terminal prompts disabled` — no non-interactive GitHub credentials configured). All commits are cleanly recorded on local branch `nov27-6a` and ready to push with `git push -u origin HEAD`.

