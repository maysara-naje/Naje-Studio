# NOV27-7 Notes — Android Misc Fixes

Branch: `nov27-7`

## Summary of Changes

### 1. Delete chats fixed (`Api.kt`, `Resume.kt`, `ChatActions.kt`, `AiStudio.kt`, `ChatsSheet.kt`, `MainActivity.kt`, `Chat.kt`, `WebChat.kt`)
- **Root causes found**:
  - `Backend.fsDelete()` sent a JSON body `{}` on HTTP `DELETE` (`Api.kt`), which Firestore REST rejects. Fixed `raw()` to support bodyless HTTP methods (`b.method(method, null)`) and updated `fsDelete()` to send a bodyless `DELETE`.
  - Confirmed delete in `ChatOptionsMenuSheet` and `ChatActions` previously used a 5-second fire-and-forget `PendingChatDelete.schedule()`, didn't delete `BrandStore` chats or local caches (`Local.deleteChat`, `naje_drafts`, `LiveChats`, `LastChat`), and reloaded lists before server deletion ran.
- **Fixes applied**:
  - Added `PendingChatDelete.deleteNow(id, type, ctx)` which deletes the server chat document + associated messages (treating 404 as already removed) or Brand/device chat, clears all local caches (`ChatCache`, `Local`, `naje_drafts`, `LiveChats`, `LastChat`, `CurrentChat`), hides the row, and bumps `PendingChatDelete.tick`.
  - Wired immediate confirmed deletion with progress indicator and error handling inside the existing delete confirmation dialogs (`ChatOptionsMenuSheet` and `ChatActions`).
  - Wired `onDeleted` callbacks in `ChatsSheet` and `HistoryScreen` (`NajeDrawer`) so deleting the currently open chat resets to a fresh chat and immediately removes the row + refreshes the list.
  - Added a direct options button (`⋮`) on `ChatsSheet` rows and synced `CurrentChat` + deletion observation in `Chat.kt`.

### 2. Learn with Naje fixed (`Learn.kt`, `Api.kt`, `Blocks.kt`, `Studios.kt`, `NajeDrawer.kt`)
- **Root causes found** (traced against `/workspace/naje-wt-1122/src/api/learn.ts`, `v1.ts`, `featureAccess.ts`):
  - `NajeDrawer.kt` and `Studios.kt` blocked Learn behind `Caps.learn` (showing an offline message), even though `/v1/learn/*` routes are mounted unconditionally in `v1.ts` (and `NAJE_CAPS` must not be modified).
  - `STUDIO_MIN_TIER["learn"]` was set to `4` (Ultra paywall on open), whereas server `featureAccess.ts` does not tier-gate `najeLearn` (metered per call via `api.guard('learn')`).
  - `Learn.kt` read `sourceCount` / array `sources` instead of integer `sources`, never fetched `GET /v1/learn/notebooks/:nid` (`source_list`), lacked file upload (`{type: "file", title, mime_type, data}`), missed `quote`/`ref` citation fields, called non-existent `/briefing` and `/report` endpoints (404), passed server's `{question, answer_index, explanation}` quiz schema unchanged to `QuizCard` (which expected `{q, answer, why}`), and dumped raw JSON for `guide`, `mindmap`, `timeline`, and `audio-overview` (`script` array).
- **Fixes applied**:
  - Unblocked Learn entry in `NajeDrawer.kt` and `Studios.kt`, and aligned `STUDIO_MIN_TIER` with server `featureAccess.ts`.
  - Added `Backend.learnNotebook(nid)`, `Backend.learnDeleteSource(nid, sid)`, and multi-turn `history` support in `Backend.learnAsk(...)`.
  - Updated `Learn.kt` to load and display existing sources with delete support, support URL + pasted text + file upload, parse `ref`/`quote` citations, expose the 7 live server study tools (`flashcards`, `quiz`, `guide`, `mindmap`, `timeline`, `faq`, `audio-overview`), normalize quiz payloads (plus fallback support in `Blocks.kt` `QuizCard`), and render structured outputs cleanly in Arabic/English.

### 3. Naje Ad touch ripple/flicker disabled (`AdPro.kt`, `Studios.kt`)
- **Root causes found**:
  - Global `LocalIndication` (`NajePress`) painted a press-scale + grey overlay animation loop on every touch, and `UploadTile`/`UploadCard`/`SlotCard` decoded Base64 into a new `ByteArray` on every recomposition (causing Coil to flash/reload images on tap).
- **Fixes applied**:
  - Added `AdNoIndication` (no-op `IndicationNodeFactory`) and wrapped `GenStudio("ad")`, `AdStage`, and `AdProControls` with `LocalIndication provides AdNoIndication` and `LocalRippleConfiguration provides null`.
  - Replaced clickable surfaces/modifiers inside `AdPro.kt` with `adClickable` (`indication = null`), memoized decoded Base64 `ByteArray`s, and memoized filtered avatar/location/style lists.

### 4. "أهلاً بك مجدداً" shown only once per session on empty state (`AiStudio.kt`, `ChatExtras.kt`, `Chat.kt`, `WebChat.kt`)
- Added `SessionGreeting` session guard so `AiWelcome` / `EmptyHeadline` only display the welcome greeting once per session on the initial empty state; subsequent empty states show a concise neutral prompt (`كيف بقدر أساعدك؟` / `How can I help you?`).
- Added `stripRepeatedWelcomeBack()` applied to displayed assistant messages in `ChatExtras.kt`, `Chat.kt`, `BrandStudio.kt`, and `Converse.kt` so repeated `"أهلاً بك مجدداً"` / `"Welcome back"` prefixes never appear on every message.

### 5. Removed queued-message auto/system acknowledgements (`WebChat.kt`, `Chat.kt`, `ChatExtras.kt`, `BrandStudio.kt`, `Converse.kt`)
- Removed all client-generated / `Converse.turn(..., hold = true)` / `askNaje` / `ix_steer_ack` auto-replies inserted when messages are queued while work is running or offline (including `"وصلتني الإضافة، عم بشتغل عليها اللحظة اللي بينتهي فيها الشغل الحالي"` and fallbacks).
- Queued user messages now render as `kind = "pending"` (or `tone = "pending"` in `ConvThread`) with a subtle `"بانتظار الإرسال…"` / `"Pending…"` indicator directly beneath the user bubble, clearing automatically when sent.

## Out of Scope (Not Touched)
- `Cv.kt` and `Prompt.kt` were NOT modified (assigned separately).
- `NAJE_CAPS` was NOT modified.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline` — **PASS**
- `./gradlew :app:assembleDebug -q --offline` — **PASS**

## Git Push Status
- `git push -u origin HEAD` is blocked in this non-interactive environment (`fatal: could not read Username for 'https://github.com': terminal prompts disabled`). All commits are cleanly saved on branch `nov27-7` ready to push with credentials.
