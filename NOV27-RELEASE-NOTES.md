# NOV27 Release Notes — Android (`release-nov27`, v2.0.0.20 / versionCode 220)

Date: 2026-11-27

## Version & Build Artifacts

- **Branch:** `release-nov27` (created from `owner-notes-1120` @ `2b36c01`, true-merged `nov27-6a` @ `94bc3e6`)
- **Application ID:** `com.qelva.naje`
- **versionCode:** `220` (bumped from `219`)
- **versionName:** `2.0.0.20` (bumped from `2.0.0.19`)
- **Debug compile:** `./gradlew :app:compileDebugKotlin --offline` — **PASS**
- **Signed release build:** `./gradlew :app:assembleRelease :app:bundleRelease --offline` — **PASS** (`BUILD SUCCESSFUL in 4m 40s`)
- **Signed APK:** `/workspace/naje-android/dist/naje-studio-2.0.0.20.apk`
  - Size: `12,068,412` bytes (`12M`)
  - SHA-256: `d29fac719a25cdd2eaee40db08ee42c3849479e93a772d7c3846092221e82f52`
  - Signature verification (`apksigner verify --verbose`): **Verifies** (APK Signature Scheme v2, 1 signer)
- **Signed AAB:** `/workspace/naje-android/dist/naje-studio-2.0.0.20.aab`
  - Size: `21,068,745` bytes (`21M`)
  - SHA-256: `7bb429fc69881718c16cd450529e919e29b9416858a772c6bf3e3e4c3a834307`
  - Signature verification (`jarsigner -verify`): **jar verified**

## Included Lane-A Work (via `nov27-6a` true-merge)

- `nov27-1` (`012ca51`): Separated Naje Build, Naje Agent, Naje Developer, UI Design, Naje Pro, and Creatively; kept Naje Bot visible in drawer; embedded Creative inside Brand pushes into composer; legacy saved-chat migration.
- `nov27-2` (`c098dce`): Website interactive reply blocks parity, black bubbles + tap-below action bar (Build/Agent/Brand/Bot/CV only), Thinking UI updates, light glass composers, empty-state cards, `+` sheet cleanup & PickVisualMedia, temp chat button, top-right drawer button, swipe-to-reply threshold, emoji reactions + full Unicode picker, admin-only token breakdown, model power selector & dialogue button.
- `nov27-7` (`ca3de7e`): Fixed chat deletion (bodyless Firestore DELETE + immediate local/server cleanup), fixed Learn with Naje, disabled Naje Ad touch ripple/flicker, single-session welcome greeting, removed queued-message auto-acknowledgements.
- `nov27-3a` (`844b3f1`): Build preview card gating & enrichment, scaled Phone/Tablet/Laptop preview device switcher, horizontal previous projects lists in Build & Brand, real code edit flow (`projectId` + `currentVersion`, real server errors), Motion ad card hardening.
- `nov27-4a` (`3419fd1`): Persistent background image generation delivery by chat ID, Brand polling recovery/retry/resume, guarded Brand result rendering, auto-save into المكتبة, aspect-ratio image sizing & crossfade, real chunked server uploads with byte progress and send gating.
- `nov27-5a` (`fddaf15`): Full-screen native Strong Computer (`الكمبيوتر القوي`) UI from `+` menu, `najeComputer: true` prompt dispatch, truthful live/connecting/preview states, and Bots acquire contract alignment (`BOT-INT-01` / `BOT-INT-02`).
- `nov27-6a` (`94bc3e6`): In-app streaming STT dictation (`/api/stt/stream`, removed `RecognizerIntent`/`SpeechRecognizer`), full-screen CameraX camera overlay with upload progress, `PickVisualMedia` photo gallery in `+` & PhotoBooth, `DictationTest` unit tests.

## Smoke Test Results

- **Status:** **SKIPPED — No running emulator/device attached**
- **Command run:** `adb devices` -> `List of devices attached` (empty); `ps aux | grep -iE 'qemu|emulator'` -> no emulator process running.
- **Checklist pending on emulator/device:**
  - [ ] Install `/workspace/naje-android/dist/naje-studio-2.0.0.20.apk` (`adb install -r /workspace/naje-android/dist/naje-studio-2.0.0.20.apk`)
  - [ ] App launches cleanly
  - [ ] Open Normal chat & send `"هلا"` (verify light greeting reply, no vendor names)
  - [ ] Open Build, Agent, Developer, UI design, Brand, and CV studios

## Blocked / Follow-Up Items

1. **GitHub HTTPS credentials unavailable in non-interactive sandbox** (`fatal: could not read Username for 'https://github.com': terminal prompts disabled`; `gh auth status` unauthenticated; unauthenticated GitHub REST API returned HTTP 404 on private repo `mahmudnaje-del/Naje-Studio`):
   - `git fetch origin` could not contact GitHub (local `origin/owner-notes-1120` = `2b36c01` and `origin/nov27-6a` = `94bc3e6` were already up to date locally).
   - Open helper PRs targeting `owner-notes-1120` with label `anas` could not be listed or fetched without GitHub auth.
   - `git push -u origin release-nov27` failed with exit `128`.
   - **Follow-up from an authenticated shell:**
     ```bash
     cd /workspace/naje-wt-nov27-android
     git fetch origin
     gh pr list -R mahmudnaje-del/Naje-Studio --state open --base owner-notes-1120 --label anas
     # If any PR #<n> exists: git fetch origin pull/<n>/head:pr-<n> && git merge --no-ff pr-<n>
     git push -u origin release-nov27
     ```
2. **NO Play upload performed** (per hard rules).
3. **No secrets/keystore modified or printed**, `NAJE_CAPS` untouched.
