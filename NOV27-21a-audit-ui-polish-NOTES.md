# nov27-21a-audit-ui-polish — audit notes

Branch: `nov27-21a-audit-ui-polish` (based on `5e8031e`, the 13a + 13b UI polish stack).
Area: system entry points, widget, app lock, appearance/text scale, RTL/Arabic copy, dark mode.

## Bugs found and fixed

1. **The 13a/13b JVM tests never ran.** `SystemEntryTest` called `Intent.setClipData()` as if it returned an `Intent` (it returns `void`), `BotChannelsTest` and `BotVaultAndApprovalsTest` used `GraphicsMode.NATIVE` instead of `GraphicsMode.Mode.NATIVE`, and `BotMemoryTest` referenced a `NajeTheme` composable that does not exist. The whole `compileDebugUnitTestKotlin` task failed, so every test added by the lane was dead. Fixed the helpers/imports and made the tests compile.
2. **Oversize-share test proved nothing.** `FileChannel.truncate(size)` only shrinks, so the test's "20 MB + 1" file was 0 bytes and the oversize path was never exercised. Now created with `RandomAccessFile.setLength`.
3. **Text-scale test had the wrong expectation.** `appliedFontScale(0f, 1.5f)` is `1 × 1.5` by the helper contract; the test expected `1f`. Corrected to `1.5f`.
4. **App-lock relock bypass on activity recreation.** The 60-second relock ran only from the lifecycle `ON_START` observer. A recreated activity is already started before Compose registers that observer, so pressing Back and reopening later could skip the lock (the `sessionUnlocked` static survived while the activity did not). `NajeRoot` now hydrates and checks the lock once at composition start as well.
5. **Deep-link router stole non-chat URLs.** Any `naje-ai.qelvaai.com` path starting with `/chat` (`/chatty`, `/chats`) was treated as a chat. The router now requires an exact `chat` first segment. The manifest https filter was narrowed from `pathPrefix="/chat"` to `path="/chat"` plus `pathPrefix="/chat/"`, so those URLs stay in the browser. No new permissions.
6. **A second share deleted attachments from the first.** `ShareIntake.prune()` deleted every `cacheDir/shared/*` folder except the new one. A file already attached to an open composer (or being read by the uploader) disappeared. It now keeps the latest `KEPT_SHARE_DIRS` folders and prunes older ones.
7. **Widget clipped Arabic labels/titles.** The layout used fixed 32/36/44 dp heights, so long labels and larger system font scales cut text. Rows are now `wrap_content` with `minHeight`, two-line chips, ellipsis, and `textDirection="firstStrong"` for mixed-language chat titles.
8. **Widget showed chat rows that could not fit.** `CHAT_MIN_DP` was 150 dp while the rows plus header need about 220 dp, so titles were clipped. The threshold is now a pure helper that scales with the system font scale and the base content height.
9. **Long settings labels clipped.** The 13a assistant row and other long Arabic/English labels sat in a `SetRow` with `maxLines = 1` and no ellipsis. Labels/subs now wrap to two lines with ellipsis; the Appearance header title takes the remaining width and ellipsizes so the Reset action can never be pushed off-screen.
10. **Mixed-language preview rendered in the wrong direction.** The Appearance preview contains Arabic and English sample bubbles. In RTL the English bubble used an RTL paragraph and misplaced Latin punctuation. The bubble text now uses `TextDirection.Content`.
11. **Arabic-only glyph in the text-size control.** The sample showed `أ` even in English mode; it now shows `A` in English.
12. **Unknown deep links did not return home.** `onHome` cleared studio state but left the open chat/live chat id, so `naje://nope` kept the current conversation open. It now clears the open chat, live chat and restored id.
13. **Status/navigation bar icons followed the system theme, not the app theme.** A light app on a dark system (or the reverse) could get invisible bar icons. The bar appearance is now set from the in-app theme.
14. **One bad widget could crash/abort the broadcast.** Widget updates are now isolated per widget with `runCatching`.

## Tests added

- `UiPolishHelpersTest` (new, JVM): widget chat-row height helper at normal/invalid/clamped font scales, the cache `freedLabel` formatter in both languages, and text-scale percent/index mapping.
- `SystemEntryTest`: non-chat `/chat*` URLs are ignored, chat links round-trip ids with Arabic and URL-symbol characters, a second share keeps the first copy readable, and share folders stay capped.
- Existing `AppearancePrefsTest` and `SystemEntryTest` now compile and pass.

## Verification

Passed:

- `./gradlew :app:compileDebugKotlin --offline --max-workers=1`
- `./gradlew :app:compileDebugUnitTestKotlin --offline --max-workers=1`
- `./gradlew :app:testDebugUnitTest --offline --max-workers=1 --tests 'com.qelva.naje.AppearancePrefsTest' --tests 'com.qelva.naje.SystemEntryTest' --tests 'com.qelva.naje.UiPolishHelpersTest'` — 18 tests, 0 failures
- `./gradlew :app:checkNajeGuards --offline --max-workers=1` (vendor-string and manifest-permission guards)

`assembleDebug --offline` could not complete in this box because runtime-only artifacts (`auto-value-annotations`, `error_prone_annotations`) are not in the local Gradle cache. This is an environment/cache limit, not a source error; resource and manifest processing during compile pass.

## Left undone / limits

- No emulator or screenshot run: the widget, Appearance sheet and lock cover were verified by compilation and JVM logic tests, not by rendering. Layout fixes are based on measured text heights.
- The 13a intake cap is 20 MB per file, but the composer's `takeUri` rejects files over 15 MB. A 15–20 MB share is copied and then refused with the existing toast. Left at the spec's 20 MB cap.
- `ShareIntake` copies streams synchronously from `takeLink`/`onCreate`. Very large multi-file shares can jank the main thread; a background copy is a follow-up.
- `code_wrap` is stored here but its consumer is 13c, as the spec states.
- The "Naje memory" switch stores locally only; there is no server on/off setting (allowed by the 13b spec).
- App lock has no bypass if the device screen lock is later removed; the cover hint tells the user to restore one, per the spec's "no bypass path".
- `gradle.properties` contains a machine-specific `org.gradle.java.home` (report BUILD-ANDROID-01). It is outside this UI area and shared with the build infrastructure, so it was not changed.
- The widget still shows recent chat titles when "Hide content in Recents" is on; that is a separate product decision.

No changes to `NAJE_CAPS`, signing/keystore, `versionCode`, or permissions. New 13a/13b strings were already in both `values` and `values-en`; the vendor and manifest guards pass.
