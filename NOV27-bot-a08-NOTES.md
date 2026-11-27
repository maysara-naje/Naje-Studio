# NOV27-bot-a08 Notes — Android Vault, Secure Form Card, Approval & Draft Cards

**Branch:** `nov27-bot-a08`
**Plan features:** `P08-01`, `P08-02`, `P08-03`, `P08-04`

## Done

### 1. Vault Screen Behind BiometricPrompt (`BotVault.kt`, `AndroidManifest.xml`, `BotApi.kt`, `MainActivity.kt`, `BotTaskCard.kt`)
- Added `<uses-permission android:name="android.permission.USE_BIOMETRIC"/>` (normal permission, explicitly permitted for the vault only) to `app/src/main/AndroidManifest.xml`. Zero dangerous permissions added.
- **Offline-buildable BiometricPrompt + Device-Credential Fallback:** `androidx.biometric` is not present in the offline Gradle cache (`/home/box/.gradle/caches`), so adding it to `app/build.gradle.kts` would break `--offline` builds. Instead, `rememberBotVaultAuthenticator` in `BotVault.kt` uses Android's native framework `android.hardware.biometrics.BiometricPrompt` on API 28+ (`BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL` on API 30+, `setDeviceCredentialAllowed(true)` on API 29, negative-button PIN fallback on API 28) and automatically falls back to `KeyguardManager.createConfirmDeviceCredentialIntent(...)` on API 26–27 or whenever biometric hardware is unavailable/unenrolled. If no device screen lock is configured, it fails closed with an Arabic instruction to enable screen lock first.
- Applied reference-counted `WindowManager.LayoutParams.FLAG_SECURE` (`BotWindowSecureEffect` / `BotSecureWindowTracker`) while the vault or item editor is visible, restoring the prior window flag on dispose.
- Auto-locks the vault automatically whenever the app moves to background (`Lifecycle.Event.ON_STOP`).
- Supports all 4 vault item types (`login`, `card`, `address`, `contact`) with search, category filters, add sheet, and delete confirmation:
  - Raw passwords are write-only (never displayed back, redacted in `BotVaultItemDraft.toString()`, wiped on dispose).
  - Cards store only brand + last 4 digits + provider token reference; Luhn raw PAN detection (`containsRawCardPan`) rejects any 13–19 digit raw card number with an Arabic warning.
- Added `BotFeatureFlags.vaultEnabled` / `isVaultEnabled()` (checks `NAJE_BOT_VAULT`, `NAJE_BOT_VAULT_UI`, `NAJE_BOT_SECURE_FORMS`, fallback `anyBotFlagEnabled`; default OFF) and `BotApi` vault endpoints (`listVaultItems`, `createVaultItem`, `deleteVaultItem`) failing closed to Arabic «قريباً» on missing/disabled endpoints.
- Wired flag-gated entry points in `MainActivity.kt` (Settings Experimental card) and `BotTaskCard.kt` (`BotBetaSheet`).

### 2. Secure Form Card with FLAG_SECURE (`BotVault.kt`, `BotEvents.kt`, `BotSubagents.kt`, `BotApi.kt`, `BotTaskCard.kt`)
- Added `BotEventType.FORM_NEEDED("form.needed")` and `BotEvent.FormNeeded` parsing in `BotEvents.kt` (plus exhaustive handling in `BotSubagents.kt` and `reduceBotEvent`).
- Built glass RTL `BotSecureFormCard` and `BotSecureFormSheet` in `BotVault.kt`:
  - Enables `WindowManager.LayoutParams.FLAG_SECURE` via `BotWindowSecureEffect(active = true)` for the entire lifetime of the card so screenshots and screen recordings are blocked.
  - Supports masked password/PIN/secret inputs (`PasswordVisualTransformation` + visibility toggle) and numeric OTP fields (`KeyboardType.NumberPassword`, `autoCorrectEnabled = false`).
  - Stores typed values strictly in ephemeral local `remember` state (never `rememberSaveable`, never chat `Msg` state, never `Local`, memory, or logs) and wipes all field values immediately on submit, cancel, or `onDispose`.
  - Posts directly to `POST /api/bot/forms/:id` via `BotApi.submitSecureForm` (and cancel via `BotApi.cancelSecureForm`), failing closed to Arabic «قريباً» when the endpoint is not yet mounted.
- Wired live `BotEvent.FormNeeded` rendering in `BotBetaSheet` (`BotTaskCard.kt`).

### 3. Approval Card (موافق/لا) with Full Details + Editable Draft Card (`BotApprovals.kt`, `BotEvents.kt`, `BotApi.kt`, `MainActivity.kt`, `BotTaskCard.kt`)
- Created `BotApprovals.kt` with glass RTL UI and full `Lang.en` toggle:
  - `BotApprovalCard`: shows tool/bot header, action kind pill (`إجراء خارجي` / `إجراء كتابة`), target, estimated cost, reason, collapsible **Full Details** table (scrubbed of any secret keys like `password`/`otp`/`token` and vendor names via `sanitizeBotCopy`), and explicit **«موافق»** / **«لا»** actions.
  - `BotDraftCard`: editable outgoing message draft card (`to`, `subject`, `body`) with channel pill, live **«معدّلة»** (`Edited`) indicator, **«استعادة»** (`Reset`) control, validation, and **«موافق وإرسال» / «موافق وإرسال المعدّل»** action that posts the edited draft payload to `POST /api/bot/approvals/:id`.
  - `BotApprovalsScreenSheet` & pure Compose-testable `BotApprovalsContent` with pending/all/resolved filters, highlighted target approval sorting, and Arabic «قريباً» fallback.
- Enriched `BotEvent.ApprovalNeeded` in `BotEvents.kt` to parse full approval details + optional `BotMessageDraft` while preserving backwards compatibility.
- Added `BotFeatureFlags.approvalsEnabled` / `isApprovalsEnabled()` (`NAJE_BOT_APPROVALS`, `NAJE_BOT_APPROVALS_UI`, `NAJE_BOT_DRAFTS`; default OFF) and `BotApi` endpoints (`listApprovals`, `getApproval`, `decideApproval`).
- Wired flag-gated entry points in `MainActivity.kt` and live `BotEvent.ApprovalNeeded` cards in `BotBetaSheet`.

### 4. Push Notification Tap Opens Pending Approval (`Push.kt`, `MainActivity.kt`, `BotApprovals.kt`)
- Added dedicated high-importance notification channel `Push.CH_APPROVALS = "naje_approvals"` («موافقات ناجي بوت» / «Naje Bot approvals») in `Push.kt`.
- Added `Push.buildLaunchIntent(...)` and updated `Push.show(...)` & `NajeMessagingService.onMessageReceived(...)` to extract `approvalId`/`approval_id`, `botId`/`bot_id`, `taskId`/`task_id`, `link`/`url`, and `kind`/`type`, populating `MainActivity` launch intent extras and canonical `naje://bot/approvals/<id>` link.
- Added `BotApprovalDeepLink` in `BotApprovals.kt` supporting both direct FCM data extras (foreground & background system-tray taps) and URL/deep-link forms (`naje://bot/approvals/:id`, `/bot/approvals/:id`, `/api/bot/approvals/:id`, `?approvalId=:id`).
- Updated `MainActivity.takeLink(...)`, `AppMain(...)`, and `NotificationsSheet(...)` so tapping an approval push notification (cold start or `onNewIntent`) or in-app approval notification immediately opens `BotApprovalsScreenSheet` focused and highlighted on that exact pending approval.

### 5. Compliance & Guardrails
- Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `NajeComputer.kt`, `NAJE_CAPS`, or keystore/signing configuration.
- All user-visible text is Arabic-first RTL with `Lang.en` toggle support, and zero model/vendor names appear in user-visible text (`sanitizeBotCopy` applied to all dynamic text).

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` currently documents `bot-s01`..`bot-s04` (`bot-s13` and `bot-s14` are not yet landed in the server worktree). Contracts were aligned with `specs/bot-s13`, `specs/bot-s14`, and `NAJE-BOT-MASTER-PLAN.md` (`P08-01`..`P08-04`):
- **Vault:** `GET /api/bot/vault/items` (fallback `/api/bot/vault`), `POST /api/bot/vault/items` (fallback `/api/bot/vault`), `DELETE /api/bot/vault/items/:id` (fallback `/api/bot/vault/:id`). Cards send `{ kind: "card", brand, last4, expMonth, expYear, tokenRef }` (never raw PAN).
- **Secure Forms:** SSE event `form.needed` `{ formId, botId, taskId, titleAr, reasonAr, site, allowSaveToVault, fields: [{ name, kind, labelAr, required, maxLength }] }`; submission via `POST /api/bot/forms/:id` `{ values: { ... }, saveToVault }`; cancel via `POST /api/bot/forms/:id/cancel` (fallback `POST /api/bot/forms/:id { cancelled: true }`).
- **Approvals & Drafts:** SSE event `approval.needed` `{ approvalId, botId, taskId, toolName, toolKind, summaryAr, reasonAr, target, costPoints, details, draft? }`; HTTP routes `GET /api/bot/approvals`, `GET /api/bot/approvals/:id`, `POST /api/bot/approvals/:id` `{ decision: "approve" | "deny", approved: boolean, draft?: { channel, to, subject, body, cc?, replyTo? } }`.
- **Approval Push Payloads:** FCM data keys `approvalId` / `approval_id`, optional `botId`/`taskId`, `kind`/`type` = `approval_needed` | `approval` | `bot_approval` | `draft_approval`, or `link`/`url` matching `/bot/approvals/:id` / `?approvalId=:id`.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Vendor/model string scan on `BotVault.kt` and `BotApprovals.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)
- Direct JVM verification against compiled debug bytecode (`app/build/tmp/kotlin-classes/debug`):
  - `PASS: featureFlagsDefaultOffAndOverrides`
  - `PASS: vaultValidationPanRejectionAndRedaction`
  - `PASS: vaultSampleAndFilter`
  - `PASS: secureFormValidation`
  - `PASS: approvalAndEditableDraftLogic`
  - `PASS: approvalNotificationDetection`

## Not Done / Blocked
- `androidx.biometric:biometric` is not present in the offline Gradle cache, so native framework `android.hardware.biometrics.BiometricPrompt` (API 28+) with `KeyguardManager.createConfirmDeviceCredentialIntent` fallback was implemented instead to preserve offline builds (per item 1 instructions).
- `./gradlew :app:testDebugUnitTest --offline` (Robolectric / Compose UI test runner in `BotVaultAndApprovalsTest.kt`) is not executable in this offline cache because test-only runner artifacts are not cached offline (same environment constraint noted in `NOV27-bot-a01-NOTES.md`..`NOV27-bot-a06-NOTES.md`). Pure logic assertions were verified directly on the JVM against compiled debug bytecode.
- Live end-to-end verification against deployed `bot-s13`/`bot-s14` endpoints is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` is blocked in this non-interactive environment (`Username for 'https://github.com':` — no non-interactive GitHub credentials configured, same as `nov27-bot-a01`..`nov27-bot-a06`). All commits are cleanly recorded on local branch `nov27-bot-a08` and ready to push with `git push -u origin HEAD`.
