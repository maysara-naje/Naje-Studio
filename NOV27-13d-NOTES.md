# nov27-13d — lists and states (Android, Naje Studio)

Branch `nov27-13d` from `5e8031ef5dde81fe8e6d9f92facfe2a4175e68ef` (tip of lane F / 13c stack).
Scope: UI-GAPS #17 #19 #21 #25 #42 #47 #54 #55 #57 #58 #60 #63.

## What landed

### 1. Archive (#21, P1; swipe #25)
- `ChatArchive.kt` (new): server chats patch the same Firestore `chats` doc the app already uses for `isPinned`, with `isArchived`; device-only chats (`android-…`) keep a local flag. The flag is mirrored into `ChatCache`, so recents stay filtered offline and after a restart.
- An archive/unarchive write that fails offline is kept locally and re-patched on the next chats refresh (a `pending` set in the same prefs file), so an offline archive is not silently lost when the list loads again.
- «أرشفة» / «إلغاء الأرشفة» rows in the chat actions sheets (`ChatsSheet.kt`, `MainActivity.kt` drawer row, `ChatActions.kt` project chats).
- «المؤرشفة» filter chip, an «المؤرشفة» section under the normal list, and an archive/unarchive action on the end-to-start swipe (`ChatsSheet.kt`). Archived chats are excluded from «الكل», the drawer recents, and the home-screen widget recents; they remain in the content search and open normally.
- Hooks: `ChatsSheet.kt`, `ChatActions.kt`, `MainActivity.kt`, `AiStudio.kt` (`ChatOptionsMenuSheet` gained an optional `extraRows` slot), `Local.kt` (`CachedChat.archived` + `ChatCache.setArchived`), `Polish.kt` (unchanged behaviour), `NajeWidget.kt` (one filter line).

### 2. Content search (#19)
- `ChatSearchContent.kt` (new): `GET /api/chat/search?q=&limit=` with a 4 s timeout, a 300 ms debounce, and a «في المحتوى» section after the title filter. Snippets are cut around the first match and the match is bolded.
- Any 404/timeout/bad payload falls back to searching the threads in `ChatCache` and `Local`; server hits that are not in the current list resolve their type from the cache.
- While a content search is in flight the sheet shows a small skeleton instead of flashing «ما في شي يطابق».

### 3. Export (#17)
- `ChatExport.kt` (new): «تصدير» row in the chat actions sheets → Markdown / نص عادي / PDF (PDF reuses the existing `exportChatPdf` path). Files are written to `cacheDir/docs` and opened in the system share sheet through the existing `FileProvider` (`${packageName}.files`).
- Progress/note/insufficient rows and `__NAJE_…__` / `[tool …]` lines are dropped; attachments are links. Arabic text keeps RTL in the PDF because the existing renderer uses first-strong RTL.

### 4. Offline retry (#54)
- `RetryOnReconnect.kt` (new): a send that fails because the network is down keeps the user bubble as «بانتظار الاتصال» with a cancel action and re-sends exactly once when `OfflineStrip` (`Polish.kt`) observes the offline → online edge.
- The pending row is the existing `Outbox` row, keyed by the local message id. Before re-sending, the deterministic server message doc is read (`fsGet`), then patched with the same id, so a partial first attempt cannot duplicate the user message. The assistant doc id is likewise deterministic per user message.
- `RetryQueue` (pure bookkeeping) is covered by a unit test; see item 12.
- A brand-new chat that receives its server id moves its queued rows to that id so the strip and the retry follow the chat.
- Hooks: `WebChat.kt` (send-failure intercept, deterministic ids, drain effect), `Polish.kt` (`OfflineStrip` calls `onReconnect`).

### 5. Limit reached + usage (#42, P0)
- `LimitReachedCard.kt` (new): replaces the old insufficient-balance card in `Chat.kt` and `WebChat.kt` with a card (not a toast) that shows the plain Arabic reason, the remaining points, a usage bar, and «شحن» (existing `PayGate` store route) and «اختر نموذج أرخص».
- The cheaper-model picker lists the light text tiers, applies through the chat's own tier state (`CheaperModel.HostStudio` in the classic chat, `onCheaper` in the web chat). No vendor names, no raw codes.
- If lane F's `BotUsageAlertBadge` reports a bot-plan percentage, it drives the same bar and caption.

### 6. State views (#55)
- `StateViews.kt` (new): `EmptyState`, `ErrorRetry`, `SkeletonList`, plus a small section header. `SkeletonList` reuses the existing `SkeletonRow` shimmer.
- Converted screens (only files not otherwise rewritten):
  - `ChatsSheet.kt` empty result and loading states;
  - `MainActivity.kt` drawer recents skeleton, offline error row;
  - `Gallery.kt` media-grid empty state;
  - `BotMemory.kt` memory empty state (saved + filtered);
  - `BotMemory.kt` tasks empty state (`BotTasksScreenContent`).

### 7. Notification actions (#57)
- `Push.kt`: finished-run notifications (`CH_RUNS`) now carry «فتح» (the existing content intent) and «نسخ الرد» (a broadcast `PendingIntent`, reply stored in prefs until copied).
- `PushActionReceiver` is the only manifest addition (`receiver`, `exported=false`). No new permission. Quiet hours are unchanged: the notification stays silent and the actions add no sound.

### 8. Update banner (#58)
- `UpdateBanner.kt` (new): once per day it calls `GET /api/app/version`, caches `latest`/`minSupported` with the day, and shows a dismissible «في تحديث جديد» banner, or a blocking sheet when the installed build is below `minSupported`. Both link to `market://details?id=com.qelva.naje` with an https store fallback. The banner is hidden on 404/timeout and it keeps the dismissal per version.
- `VersionCheck` is pure (numeric store codes and dotted names) and covered by a unit test; see item 12.

### 9. Wide screens (#60)
- `WideLayout.kt` (new): on `maxWidth >= 600 dp` the main content column is centred at 720 dp. One hook in `MainActivity.kt` wraps the tab content. No `WindowSizeClass` and no new dependency.

### 10. First-run tips (#63)
- `FirstRunTips.kt` (new): four one-time cards (long-press a chat, swipe to reply, the + sheet, voice), each with its own local flag, «تخطّي الكل», and «أعد عرض النصائح» in settings (`MainActivity.kt` hook).

### 11. Publish access (#47, P2)
- Already present in `Publish.kt` before this task: `PubAccessSheet` writes `mode` = `public` («أي حدا معه الرابط»), `invited`, `private` via `POST /v1/build/projects/{id}/access`, with `access/link` for private and invite links. No change was needed; this item is satisfied by existing code.

### 12. Unit tests
- `app/src/test/java/com/qelva/naje/RetryOnReconnectTest.kt`: enqueue is idempotent per message key, drain claims once, cancel never delivers, reconnect affects only outstanding rows.
- `app/src/test/java/com/qelva/naje/VersionCheckTest.kt`: numeric store codes without overflow, dotted names, minimum-supported comparison, null/malformed fail closed.

## Server contract (spec 13s, may be absent — all calls fail silently)
- `chats` docs: `isArchived: boolean` (same collection as `isPinned`).
- `GET /api/chat/search?q=&limit=` → `{items:[{chatId,title,snippet,updatedAt}]}`.
- `GET /api/app/version` → `{latest, minSupported, url}`.
- `POST /v1/build/projects/{id}/access` (already used by the app).
- Missing endpoints: search falls back to on-device threads, the update banner is hidden, and no new feature throws or shows a raw error.

## Not done / limits
- Widening the chats list into a persistent side pane at `>= 840 dp` was not attempted: the spec allows falling back to max-width centering only, and the drawer itself is hosted above the wrapped content. The centering is in place.
- Play in-app-update library is intentionally not used; the banner opens the store listing.
- The «تصدير» row uses the chat actions sheets (`ChatOptionsMenuSheet`, `ChatActions`); no new row was added to the in-chat header menu.
- New UI strings follow the existing `Lang.en` pattern (Arabic first, English second) rather than new `res/values` entries, matching the surrounding screens.
- No new Gradle dependency, no new dangerous permission, no `NAJE_CAPS` change, no signing/keystore change.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — passes (exit 0). The shared Gradle daemon on this host is frequently killed by other lanes' `./gradlew --stop`, so the passing run used an isolated `GRADLE_USER_HOME` (`/tmp/gradle-home-13d`, caches symlinked to the shared home); the task command is unchanged.
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — see result below.
- `./gradlew :app:compileDebugUnitTestKotlin --offline --max-workers=1` — our two test files compile. Four unrelated tests already in the tree (`BotChannelsTest`, `BotMemoryTest`, `BotVaultAndApprovalsTest`, `SystemEntryTest`) fail to compile on the base commit (`NATIVE`, `NajeTheme`, and an `Intent` type mismatch); they were left untouched, and the check above is the result after moving them aside temporarily.
- `./gradlew :app:testDebugUnitTest` cannot run in this environment: the offline cache lacks the test runtime artifacts (`roborazzi-painter-jvm`, `conscrypt-openjdk-uber`, `snakeyaml`, `test-parameter-injector`, `nativeruntime-dist-compat`). The tests are added and compile; they were not executed.
- No emulator/browser run is available in this worktree; UI behaviour was verified by inspection against the existing screens.

## Result of assembleDebug
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — passes (exit 0, `app/build/outputs/apk/debug/app-debug.apk` produced).

