# NOV27-9 Notes — Final Release (Android)

## Done
1. Read `/workspace/owner-notes/nov27/specs/_report.md` and every `NOV27-*-NOTES.md` across Android lane A (`1`, `2`, `7`, `3a`, `4a`, `5a`, `6a`) and Server lane B (`8s`, `3s`, `4s`, `5s`, `6s`).
2. Verified all lane-A branches (`nov27-1` -> `nov27-2` -> `nov27-7` -> `nov27-3a` -> `nov27-4a` -> `nov27-5a` -> `nov27-6a`) are ancestors of `nov27-6a` (`94bc3e6`).
3. Created `release-nov27` from `owner-notes-1120` (`2b36c01`) and true-merged (`--no-ff`) `nov27-6a` (`85d5253`).
4. Bumped `versionCode` `219 -> 220` and `versionName` `2.0.0.19 -> 2.0.0.20` in `app/build.gradle.kts` (`fa4235f`).
5. Verified `./gradlew :app:compileDebugKotlin --offline` and built signed release artifacts via `./gradlew :app:assembleRelease :app:bundleRelease --offline` (using existing repo keystore without reading, printing, or modifying any keystore/signing config).
6. Copied signed outputs to:
   - `/workspace/naje-android/dist/naje-studio-2.0.0.20.apk` (`12,068,412` bytes, verified via `apksigner verify`)
   - `/workspace/naje-android/dist/naje-studio-2.0.0.20.aab` (`21,068,745` bytes, verified via `jarsigner -verify`)
7. Recorded build & smoke test status in `NOV27-RELEASE-NOTES.md`.

## Not Done / Blocked (with Reasons)
1. **`git fetch origin` & open `anas` helper PR check/merge**: Blocked because GitHub HTTPS credentials and `gh` CLI authentication are not configured in this non-interactive sandbox (`fatal: could not read Username for 'https://github.com': terminal prompts disabled`; unauthenticated GitHub API returned `404` on private repo `mahmudnaje-del/Naje-Studio`). Local `origin/owner-notes-1120` (`2b36c01`) and `origin/nov27-6a` (`94bc3e6`) were already synced locally.
2. **Emulator smoke test (step 4)**: Blocked/skipped because `adb devices` showed no attached emulator or device (`List of devices attached` empty, no emulator process running).
3. **`git push -u origin release-nov27` (step 5)**: Blocked by the same missing non-interactive GitHub credentials (`exit 128`). Branch `release-nov27` is committed and ready to push from an authenticated shell (`git push -u origin release-nov27`). Did NOT push to `master`. Did NOT upload to Play.
