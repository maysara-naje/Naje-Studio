# NOV27-10a Notes — Android Live Search Favicons, Count Chip & Thinking-Screen Stream

Branch: `nov27-10a` (based on `844b3f1`)

## Summary of What Was Done

All 4 acceptance items for `nov27-10a` are implemented and verified with `./gradlew :app:compileDebugKotlin -q --offline` and `./gradlew :app:assembleDebug -q --offline`.

| # | Item | Status | Commit | Files |
|---|---|---|---|---|
| 1 | Thinking screen live site list (favicon + domain, RTL), overlapping real favicon chips (no hardcoded `W`/`GH`), 1–2 dynamic domain initials fallback | Done | `5044e89`, `812d65f` | `SearchSourcesUi.kt`, `NajeChatStreamingUi.kt`, `Campaign.kt` |
| 2 | Finished-answer tappable `N مواقع` / `N sites` chip (real unique-site count, not query count), `المصادر` / `Sources` bottom sheet with favicons + title + domain/url + open-in-browser, persistence across leave/reopen | Done | `5044e89`, `634aaa7` | `SearchSourcesUi.kt`, `ChatExtras.kt`, `WebChat.kt`, `Chat.kt`, `SourceLib.kt` |
| 3 | Favicons strictly loaded from NAJE `/api/favicon?...` (server-provided relative/same-origin `faviconUrl`, or derived `{API_BASE}/api/favicon?domain={host}` when missing); zero third-party icon vendor URLs; zero vendor/model names in UI | Done | `5044e89` | `SearchSourcesUi.kt`, `SearchSourcesTest.kt` |
| 4 | Hooked regular text chat (`WebChat.kt` `/api/generate`, `/api/create/stream`, retry, non-streaming JSON + `pollJob`), `Chat.kt` (`/api/generate`, `/api/developer/chat`, `/api/source/chat`), and `SourceLib.kt` (live stream + reusing chip & sheet) | Done | `634aaa7` | `WebChat.kt`, `Chat.kt`, `ChatExtras.kt`, `SourceLib.kt` |

---

## Implementation Highlights

- **New isolated module (`app/src/main/java/com/qelva/naje/SearchSourcesUi.kt`)**:
  - `SearchSourceEntry`, `normalizeSearchPublicDomain`, `buildNajeFaviconUrl`, `resolveNajeFaviconUrl`, `normalizeSearchSourceEntry`, `parseSearchSourceJson`, `parseSearchSourcesArray`, `mergeSearchSources`, `deduplicateSitesByDomain`, `uniqueSiteCount`, `searchDomainInitials`.
  - **Backward + 10s forward compatibility**: works with both pre-10s payloads (`{ activity: "surface.activity.searching", searchQueries }` + final `{ searchSources: [{ title, url }] }`) and `nov27-10s` incremental `{ searchSource: { url, title, domain, faviconUrl } }` + enriched final `{ searchSources }`.
  - **Strict favicon & vendor safety (applying `_report.md` & hard rules)**:
    - Accepts only `http://`/`https://` URLs; rejects private/IP/loopback/internal hostnames when deriving `/api/favicon?domain=...`.
    - Rejects/rewrites any third-party favicon vendor URL back to `{API_BASE}/api/favicon?domain={host}`.
    - Strips internal grounding redirect hostnames from displayed domains/subtitles and scrubs any vendor/model names (`brand(...)` + regex guard).
    - Coil `SubcomposeAsyncImage` renders clean 1–2 dynamic domain initials (`DomainInitialsFallback`) while loading or on error / HTTP `204`.
  - **Sidecar store & persistence (`SearchSourcesStore`)**:
    - Compose-observable `mutableStateMapOf` keyed by `msgId` and `liveKey` — no changes needed to `Msg` in `Api.kt` or `BgTasks.kt`.
    - Persists `searchSources` on Firestore assistant message saves, in offline `ChatCache` (`mu_<chatId>`), and in a bounded on-device `SharedPreferences("naje_search_sources")` sidecar (keyed by `remoteId` and `(chatId, contentHash)`), restoring on chat reopen across `WebChat.kt` and `Chat.kt`.
  - **UI components (Arabic-first RTL, English toggle supported)**:
    - `SearchFaviconBadge`, `SearchFaviconStack` (replaces hardcoded `W`/`GH` pills with overlapping real favicons or a clean globe chip before the first site arrives).
    - `LiveSearchSitesStream` (compact live-appending site list inside the open ticker, `ThoughtTimeline`, and `SourceLib`) and `ThinkingSearchTimelineSection` (full live site list inside the `NajeReasoningIndicator` timeline sheet).
    - `SearchSourcesFooterChip` (`موقع واحد` / `موقعان` / `N مواقع` · `1 site` / `N sites`) + `SearchSourcesBottomSheet` titled `المصادر` / `Sources`.

---

## Merge Conflict Notes (for merging `nov27-10a` with Lane A `4a`/`5a`/`6a`)

To minimize conflicts with Lane A (`nov27-4a` → `nov27-5a` → `nov27-6a`), `Api.kt`, `BgTasks.kt`, and all Brand/Build/Image/camera files were left completely untouched. Only small wiring hooks were added to shared files:

1. **`WebChat.kt`** (+34 / -8 lines):
   - Remote message load hydration (~line 307): 2-line `SearchSourcesStore.restoreFromMessageJson(...)` call right after `extractComputerSessionId(m)`.
   - `/api/create/stream` (~line 805) and `/api/generate` (~line 880) SSE loops: 2-line `SearchSourcesStore.ingestEvent(...)` call and removed query-count assignment `upd { m -> m.copy(searches = maxOf(m.searches, q.length())) }` from the `surface.activity.searching` handler so `Msg.searches` reflects real unique sites instead of query count.
   - Silent retry SSE (~line 942) and non-streaming `/api/generate` + `pollJob` (~lines 1028, 1046): 2-line `SearchSourcesStore.ingestEvent(...)` calls.
   - Assistant message save (~line 1112): `SearchSourcesStore.toJsonArray(cur.id)?.let { put("searchSources", it) }` and `SearchSourcesStore.persistMessage(...)`.
   - `NajeReasoningIndicator` (~line 1302, ~line 1400) and `WebChatMessageBubble` (~line 1369): passed `searchSources`, `isSearchingWeb`, `searchQueries`, `searchSourcesCount`, and `isStreaming`.
   - `ChatCache.putThreadWithUsage` / `ChatCache.threadWithUsage` (~lines 2978, 3017): 1-line `searchSources` save/restore alongside `uiBillingReceipt`.
2. **`Chat.kt`** (+19 / -2 lines):
   - Local/remote load & `persist()` (~lines 182, 292, 315): 1–2 line `SearchSourcesStore.restoreChat` / `restoreFromMessageJson` / `persistChat`.
   - `/api/generate` (~line 716, ~line 940) and `/api/developer/chat` + `/api/source/chat` (~line 976, ~line 1132): 1-line `SearchSourcesStore.ingestEvent(...)` and `toJsonArray(...)` into `saveExtra`.
   - `MessageView` (~lines 1695, 2260, 2444): optional `isStreaming: Boolean = false` param + `SearchSourcesFooterChip` render under finished answer.
3. **`ChatExtras.kt`** (+6 lines):
   - Optional `isStreaming: Boolean = false` parameter on `WebChatMessageBubble` + `SearchSourcesFooterChip` before the action row.
4. **`NajeChatStreamingUi.kt`** (+50 / -49 lines):
   - Added default-valued `searchSources`, `isSearchingWeb`, `searchQueries` parameters to `NajeReasoningIndicator`, replaced hardcoded `W`/`GH` pills with `SearchFaviconStack` + `LiveSearchSitesStream`, and added `ThinkingSearchTimelineSection` inside the timeline sheet.
5. **`Campaign.kt`** & **`SourceLib.kt`**:
   - Not in Lane A's conflict set; cleanly delegate to `SearchSourcesUi.kt`.

---

## Verification & Not Done / Blocked

- `./gradlew :app:compileDebugKotlin -q --offline` — **PASSED** (exit 0)
- `./gradlew :app:assembleDebug -q --offline` — **PASSED** (exit 0, `app/build/outputs/apk/debug/app-debug.apk` built cleanly)
- **Offline unit test execution (`:app:testDebugUnitTest --offline`)**: `app/src/test/java/com/qelva/naje/SearchSourcesTest.kt` was added (with `@RunWith(RobolectricTestRunner::class)` matching `StudioPayloadTest.kt`) covering legacy & 10s SSE parsing, unique-site counting, NAJE `/api/favicon` derivation, third-party vendor favicon rejection, grounding redirect sanitization, domain initials, Arabic/English labels, and JSON persistence round-trip. However, `junit:junit:4.13.2` and `robolectric:4.14.1` are not present in this machine's offline Gradle cache, so `:app:testDebugUnitTest --offline` cannot resolve test classpath dependencies offline. Run `./gradlew :app:testDebugUnitTest --tests "com.qelva.naje.SearchSourcesTest" --tests "com.qelva.naje.CopyGuardTest"` in an online/CI environment to execute them.
- **Worktree build symlinks**: `app/google-services.json` and `local.properties` (both gitignored) were symlinked locally from `/workspace/naje-android/` so offline Gradle compilation/assembly could run in this fresh worktree; neither file is tracked or committed.
- `NAJE_CAPS` — untouched.
- No Play upload, no deploy, no keystore/signing changes.
