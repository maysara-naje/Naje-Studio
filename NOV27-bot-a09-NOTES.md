# NOV27-bot-a09 Notes — Android Channel Linking, Quiet Hours & Voice Memo

**Branch:** `nov27-bot-a09`
**Plan features:** `P09-02`, `P09-05`, `P09-06`, `P09-07`

## Done

### 1. Link Telegram Flow — Secure Form & One-Time Identity Code (`BotChannels.kt`, `BotApi.kt`)
- Added `BotTelegramSecureLinkCard` in `BotChannels.kt`:
  - Activates `WindowManager.LayoutParams.FLAG_SECURE` via `BotWindowSecureEffect(active = true)` while visible so screenshots and screen recordings are blocked.
  - Stores the user-provided Telegram bot token strictly in ephemeral local `remember` state (never `rememberSaveable`, chat state, memory, or logs), masks input with `PasswordVisualTransformation` + visibility toggle, redacts `BotTelegramLinkDraft.toString()` to `[REDACTED]`, validates canonical Telegram bot token format (`validateTelegramBotToken`) while rejecting raw card PANs, and wipes the token from memory immediately on submit or `onDispose`.
  - Submits directly to `BotApi.linkTelegramBot` (`POST /api/bot/channels/telegram/connect`, fallback `POST /api/bot/channels/telegram`) with `saveToVault: true`, failing closed to Arabic «قريباً» when the server endpoint is not yet mounted.
- Added `BotIdentityLinkCodeCard` in `BotChannels.kt` (`P09-05`):
  - Protected by `FLAG_SECURE` (`BotWindowSecureEffect(active = true)`).
  - Displays the short-lived one-time code (e.g., `NAJE-7392`) and `/link <CODE>` command with live countdown timer, sensitive clipboard copy (`ClipDescription.EXTRA_IS_SENSITIVE = true` on API 33+), «تحقق من الربط» (`Check status`) refresh, and «كود جديد» (`New code`) regeneration via `BotApi.createChannelLinkCode`.
  - Includes channel status card (`متصل وموثّق` / `بانتظار كود الهوية` / `غير مربوط`), token update flow, and disconnect confirmation via `BotApi.disconnectChannel`.

### 2. Smart Notification Settings: Quiet Hours & Categories (`BotChannels.kt`, `Push.kt`, `BotApi.kt`)
- Added `BotNotificationSettingsContent` in `BotChannels.kt`:
  - Quiet hours toggle with live «نشطة الآن» (`Active now`) indicator, 30-minute start/end steppers, quick presets (`11م–8ص`, `10م–7ص`, `9ص–12ظ`), device timezone display, urgent approval bypass toggle (`allowUrgentBypass`), non-urgent deferral toggle (`deferNonUrgent`), similar-notification grouping toggle (`groupSimilar`), and a deferred-alerts preview + clear action.
  - Six per-category bot notification toggles (`APPROVALS` with «عاجل» badge, `ROUTINES`, `TASKS`, `CHANNELS`, `VOICE_MEMOS`, `DIGEST`).
  - Persists immediately to local SharedPreferences (`BotNotificationPrefs`, reusing existing `"naje"` prefs) and syncs with `GET/PUT /api/bot/notifications/settings` (falling back cleanly to local-only with an Arabic «قريباً» sync notice when server endpoints are not yet deployed).
- Updated `Push.kt` minimally:
  - Added bot notification channels `CH_ROUTINES` («روتينات ناجي بوت»), `CH_TASKS` («مهام ناجي بوت»), and `CH_CHANNELS` («قنوات ناجي بوت»).
  - Kept zero-arg `Push.inQuietHours()` backwards compatible and added `Push.inQuietHours(ctx, urgent)` backed by `BotNotificationPrefs`.
  - Updated `Push.show(...)` and `NajeMessagingService.onMessageReceived(...)` to honor bot categories, urgent bypass for approvals/urgent flags, non-urgent deferral during quiet hours (`BotNotificationPrefs.enqueueDeferred`), and channel grouping (`setGroup`) while preserving existing behavior for legacy non-bot notifications.

### 3. Voice Memo Record → Upload to Bot (`BotChannels.kt`, `BotApi.kt`)
- **Zero new permissions added** (`AndroidManifest.xml` untouched): reuses the existing `Manifest.permission.RECORD_AUDIO` permission with `ActivityResultContracts.RequestPermission()`.
- Built `BotVoiceMemoRecorder` in `BotChannels.kt`:
  - Captures 16 kHz mono 16-bit PCM via `AudioRecord` (`VOICE_RECOGNITION` → `MIC` fallback, reusing `computePcm16Rms` from `Dictation.kt`), encodes standard RIFF/WAVE audio via pure `encodePcm16ToWav(...)`, enforces duration (`0.8s..120s`) and size (`≤5 MiB`) limits, writes a temporary WAV in `cacheDir/bot_voice_memos/`, and cleans up temp files on upload, discard, or dispose.
- Built `BotVoiceMemoContent` in `BotChannels.kt`:
  - Live animated glass waveform + `mm:ss / 02:00` timer, record/stop control, local audio preview via `MediaPlayer`, discard button, «اطلب رداً صوتياً من البوت» (`Request a spoken reply`) toggle, upload progress state, and result card displaying scrubbed Arabic/English transcript, bot reply, and optional spoken TTS playback button.
- Added `BotApi.uploadVoiceMemo(...)` with `executeMultipart(...)` (`POST /api/bot/voice-memo` multipart `audio/wav`, fallback JSON base64 `POST /api/bot/channels/voice-memo`), failing closed to Arabic «قريباً» if unmounted.

### 4. Feature-Flag Gating, Entry Points & Compliance (`BotApi.kt`, `MainActivity.kt`, `BotTaskCard.kt`, `BotChannelsTest.kt`)
- Added `BotFeatureFlags.channelsEnabled`, `smartNotificationsEnabled`, `voiceMemoEnabled`, and `channelsHubEnabled` (all default OFF until server enables `NAJE_BOT_*` flags, respecting explicit per-flag overrides).
- Wired flag-gated entry points in `MainActivity.kt` (Settings Experimental card) and `BotTaskCard.kt` (`BotBetaSheet` quick-jump banner).
- Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `NajeComputer.kt`, `AndroidManifest.xml`, `NAJE_CAPS`, or keystore/signing config.
- Arabic-first RTL UI with `Lang.en` toggle support throughout, and zero AI model/vendor names in user-visible copy (`sanitizeBotCopy` applied to all dynamic strings).
- Added `app/src/test/java/com/qelva/naje/BotChannelsTest.kt` covering P09 flags, Telegram token validation/redaction, one-time link code parsing, quiet-hours overnight & same-day math, urgent bypass, WAV encoding/validation, and RTL Compose rendering.

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` currently documents `bot-s01`..`bot-s06` (`bot-s17` and `bot-s18` are not yet landed in the server worktree). Contracts were aligned with `specs/bot-s17`, `specs/bot-s18`, and `NAJE-BOT-MASTER-PLAN.md` (`P09-02`, `P09-05`, `P09-06`, `P09-07`):
- **Channels & Telegram (`bot-s17`):**
  - `GET /api/bot/channels?botId=` → `{ channels: [{ id, channel, status, botId, botUsername, label, linkedHandle, identityVerified, linkedAt }] }`
  - `POST /api/bot/channels/telegram/connect` (fallback `POST /api/bot/channels/telegram`) `{ channel: "telegram", token, saveToVault: true, botId?, label? }` → `{ channel, linkCode?, savedToVault, messageAr?, messageEn? }`
  - `POST /api/bot/channels/identity/code` (fallback `POST /api/bot/channels/telegram/link-code`) `{ channel: "telegram", botId? }` → `{ code, channel, botUsername?, expiresAt?, expiresInSeconds?, instructionsAr?, instructionsEn? }`
  - `DELETE /api/bot/channels/telegram` (fallback `POST /api/bot/channels/telegram/disconnect`)
- **Smart Notifications (`bot-s18`):**
  - `GET /api/bot/notifications/settings` and `PUT /api/bot/notifications/settings` (fallback `POST`) with `{ quietHours: { enabled, start, end, startMinuteOfDay, endMinuteOfDay, timezone, urgentBypass, deferNonUrgent }, groupSimilar, categories: { approvals, routines, tasks, channels, voice_memos, digest } }`.
  - FCM data payload keys: `kind`/`category`/`type`, `urgent` (`"true"`) / `priority` (`"urgent"`), plus existing `approvalId`/`botId`/`taskId`/`link`.
- **Voice Memos (`bot-s18`):**
  - `POST /api/bot/voice-memo` (`multipart/form-data`: `audio` `audio/wav`, `mimeType`, `durationMs`, `language`, `wantAudioReply`, `botId?`, `conversationId?`), fallback JSON base64 `POST /api/bot/channels/voice-memo` → `{ memoId, taskId?, botId?, status, transcript, replyText, replyAudioUrl?, durationMs? }`.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Vendor/model string scan on `BotChannels.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)
- Direct JVM verification against compiled debug bytecode (`app/build/tmp/kotlin-classes/debug`):
  - `PASS: p09FeatureFlagsDefaultOffAndOverrides`
  - `PASS: telegramValidationRedactionAndLinkCode`
  - `PASS: quietHoursMathUrgentBypassAndCategories`
  - `PASS: voiceMemoWavEncoderValidationAndFormatting`

## Not Done / Blocked
- `./gradlew :app:compileDebugUnitTestKotlin --offline` / `:app:testDebugUnitTest --offline` (Robolectric / JUnit / Compose test runner for `BotChannelsTest.kt`) cannot resolve uncached test-only artifacts (`junit`, `robolectric`, `roborazzi`, `ui-test-junit4`) in this offline Gradle cache (same environment constraint noted in `NOV27-bot-a01-NOTES.md`..`NOV27-bot-a08-NOTES.md`). Pure logic assertions were verified directly on the JVM against compiled debug classes.
- Live end-to-end verification against deployed `bot-s17`/`bot-s18` endpoints is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` is blocked in this non-interactive environment (`fatal: could not read Username for 'https://github.com': terminal prompts disabled` — same as `nov27-bot-a01`..`nov27-bot-a08`). All commits are cleanly recorded on local branch `nov27-bot-a09` and ready to push with `git push -u origin HEAD`.
