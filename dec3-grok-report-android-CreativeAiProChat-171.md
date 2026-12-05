# Report — android-CreativeAiProChat-171 (CreativeAiProChat)

Worktree: `dec3-fix/android-CreativeAiProChat-171`. Commits: `aa0d866` (fixes), `d969cd3` (tests).
Scope respected: no push, no deploys, no secrets touched, no new npm deps, `NAJE_CAPS` untouched, no vendor names added.

## Per-finding verdicts

### [1] CRITICAL — attachment cap crash — FIXED
Verified real: `uris.take(4 - attachments.size)` in `imagePicker`/`filePicker`, and `cameraLauncher` had no cap, so 5 camera shots then opening the gallery ran `take(-1)` → `IllegalArgumentException` → crash.
Fix: `MAX_PRO_ATTACHMENTS = 4` + `attachmentRoom()` (`coerceAtLeast(0)`) in both pickers; `canAddAttachment()` guard in `cameraLauncher` so the list can never exceed 4.

### [2] HIGH — hardcoded `activationCode` — FIXED
Verified real: both `/api/generate` and `/api/creative-pro-chat` bodies sent `"activationCode": "naje_authenticated"`.
Fix: removed both lines. Auth already travels via `Authorization: Bearer <Firebase ID token>` in `Backend.raw` (`Api.kt`), so nothing else was needed. Note: `Creatively.kt:5359` has a separate user-editable activation-code preference for a different flow — left untouched as out of scope.

### [3] HIGH — edit/redesign buttons attach nothing — FIXED
Verified real: image Edit/Redesign and video Edit only set `input` text; `mediaUrls` comes from `attachments`, so the model never received the media.
Fix: new `attachGeneratedForEdit()` called by all three buttons — dedupes by URL, drops oldest when the tray is full, and sets `previewUri = Uri.parse(url)` for images so the tray thumbnail renders via Coil (a raw remote URL in `dataUrl` would have broken the Base64-decode thumbnail path). Caveat: the server must accept URL entries in `media`/`baseImage`, same as data URLs.

### [4] HIGH — video stuck on "processing" — FIXED
Verified real: when both `operationName` and `videoUrl`/`url` were blank, no branch ran and the message kept `isGeneratingVideo = true`.
Fix: `classifyVideoResponse()` + `when` with a `FAILED` branch that marks `videoStatus = "failed"` and shows the existing `creative.m296` message (same key the poll-failure path uses; no new strings).

### [5] HIGH — gallery delete local-only — FIXED
Verified real: `onDelete` only filtered local state, but the gallery merges local prefs with the server `generated_media` collection (and `addGalleryItem` writes there), so deleted items resurrected on next load.
Fix: `deleteGalleryItem()` — optimistic remove with rollback + error notice on failure; `addGalleryItem()` now swaps the temporary `gallery-*` id for the real `fsCreate` doc id so delete can target it; ids still starting with `gallery-` are treated as local-only and skipped server-side.

### [6] HIGH — "delete all chats" resets too little — PARTIALLY FIXED (see honesty note)
Verified partly: sessions/currentId were in fact propagated to local prefs AND the remote `chats/pro_*` doc by the existing `LaunchedEffect` persistence, so chats did not resurrect; the real gap was composer leftovers (attachments/input/modal/rename state) leaking into the fresh session, plus no double-tap guard.
Fix: clear-all now also clears attachments, input, attachment menu, modal, rename state, persists synchronously, and is disabled while running. Drafts: there is no drafts state in this screen — that part of the finding does not apply. Gallery deliberately kept: it is a separate media library with its own per-item delete; wiping it on "delete all chats" would be destructive scope creep.

### [7] HIGH — `newSession(1)` key collision — FALSE-POSITIVE
Verified in code: `newSession(index)` builds `id = "session-${currentTimeMillis()}-${(1000..9999).random()}"`; the `index` argument only selects the title. Sidebar/session lists are keyed by this unique id, so no key collision occurs. No change made.

## Tests
New `app/src/test/java/com/qelva/naje/CreativeAiProChatLogicTest.kt` (6 tests): room never negative, `take(room)` no-throw regression, cap guard, edit-URL merge policy, video classification (incl. whitespace), gallery id classification.
Not run: `./gradlew :app:testDebugUnitTest` is blocked in this environment (Gradle wrapper dist lock on first try; with a writable `GRADLE_USER_HOME` it proceeds but fails at `:app:processDebugGoogleServices` — `google-services.json` is absent and must not be fabricated). The pipeline gate runs at the end per PROMPT.md. All UI wiring was verified by code inspection against the real call sites.
