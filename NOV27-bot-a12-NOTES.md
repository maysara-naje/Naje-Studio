# NOV27-bot-a12 Notes — Android Permission Guard, Vendor-String Guard, and Emulator E2E Scenarios

**Branch:** `nov27-bot-a12`  
**Plan features:** `P08-09` (Sensitive Permission Policy), `P12-10` (Vendor/Model Strings Guard), `P12-04` (5 Android Emulator E2E Scenarios)

## Done

### 1. Manifest Permission Guard (`P08-09`) — `app/build.gradle.kts`, `scripts/check_manifest_permissions.py`
- Added Gradle verification task `:app:checkManifestPermissions` (pure JDK XML parser, zero external tool dependencies, wired into `:app:check` and `:app:checkNajeGuards`).
- Inspects every `app/src/*/AndroidManifest.xml` (and supports `-PpermissionGuardManifest=<path>` for negative testing) and fails with `GradleException` if any manifest declares:
  - **Owner-decision-required permissions (`P08-09`):** `READ_SMS`, `SEND_SMS`, `RECEIVE_SMS`, `RECEIVE_MMS`, `RECEIVE_WAP_PUSH`, `CALL_PHONE`, `READ_CALL_LOG`, `WRITE_CALL_LOG`, `PROCESS_OUTGOING_CALLS`, `ANSWER_PHONE_CALLS`, `READ_PHONE_NUMBERS`, `READ_PHONE_STATE`.
  - **Bot lane blocked privacy permissions:** `READ_CONTACTS`, `WRITE_CONTACTS`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`.
- Explicitly preserves normal permission `android.permission.USE_BIOMETRIC` (vault lock only) and existing baseline app permissions.
- Added standalone CLI script [`scripts/check_manifest_permissions.py`](scripts/check_manifest_permissions.py) with `--self-test` verifying both positive (repo manifest passes) and negative cases (`READ_SMS`, `SEND_SMS`, `CALL_PHONE`, `READ_CALL_LOG` fail; `USE_BIOMETRIC` passes).

### 2. Vendor / Model Strings Guard (`P12-10`) — `app/build.gradle.kts`, `scripts/check_vendor_strings.py`, `CopyGuardTest.kt`, `strings_l10n.xml`, `Polish.kt`
- Added Gradle verification task `:app:checkVendorStrings` (wired into `:app:check` and `:app:checkNajeGuards`) and standalone CLI script [`scripts/check_vendor_strings.py`](scripts/check_vendor_strings.py) with `--self-test`.
- Scans **both** Android string resource XML files (`app/src/main/res/values*/strings*.xml`) and non-admin Kotlin Compose UI string literals (`app/src/main/java/com/qelva/naje/*.kt`) for AI model/vendor names (English & Arabic: `Gemini`, `GPT`, `OpenAI`, `ChatGPT`, `Claude`, `Anthropic`, `Grok`, `Veo`, `Imagen`, `Flux`, `ElevenLabs`, `Vertex`, `Llama`, `Mistral`, `DeepSeek`, `Sora`, `Midjourney`, `DALL-E`, `Qwen`, `Google AI/Cloud/Grounding/ADK`, `جيميني`, `جيمناي`, `أوبن إيه آي`, `كلود`, `غروك`, `جروك`, `محرك بحث جوجل`, etc.).
- **Admin allowlist:**
  - Admin-only screens (`Admin*.kt`, e.g., `AdminGrant.kt`), XML keys prefixed with `admin_*`, and lines explicitly annotated with `vendor-guard-allow: admin` are allowlisted.
  - Platform store / OAuth sign-in / user Workspace connector labels (`Google Play`, `Continue with Google`, `Google Workspace`, `Google Drive/Docs/Sheets/Slides/Forms/Keep`, `Google OAuth`) and internal vendor-scrubber regex definitions / wire IDs remain cleanly distinguished from AI model/vendor copy.
- **Real vendor leaks discovered & fixed by the new guard:**
  - `app/src/main/res/values/strings_l10n.xml` & `values-en/strings_l10n.xml`: scrubbed `s_4d165365`, `s_982bdb20`, and `s_f589b18d` (`Google Grounding` / `Google search` / `محرك بحث جوجل` → Arabic/English live web search copy).
  - `app/src/main/java/com/qelva/naje/Polish.kt` (lines 303–304): scrubbed `"service's Google billing"` / `"فوترة Google الخاصة بالخدمة"` in user-facing `humanError(...)` → neutral maintenance message.
- Updated `app/src/test/java/com/qelva/naje/CopyGuardTest.kt` to match the expanded bilingual vendor pattern and `admin_*` allowlist.

### 3. Five Emulator-Runnable `androidTest` E2E Scenarios (`P12-04`) — `BotE2eScenariosTest.kt`, `app/build.gradle.kts`, `scripts/run_android_e2e.sh`, `docs/ANDROID_E2E.md`
- Configured `testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"` and offline-cached `androidTestImplementation` dependencies (Compose UI Test JUnit4, AndroidX Test Ext JUnit, Runner, Monitor, Espresso) in `app/build.gradle.kts`.
- Added [`app/src/androidTest/java/com/qelva/naje/BotE2eScenariosTest.kt`](app/src/androidTest/java/com/qelva/naje/BotE2eScenariosTest.kt) implementing all 5 Arabic-first RTL scenarios deterministically (no live backend credentials required):
  1. `scenario1_botChat_streamsStepsShowsTaskCardAndSupportsRtlSend` — Bot chat RTL composer send, SSE parse/dedup/reduce into `BotTaskCard` + `BotTodosPanel`, vendor scrubbing check, and task cancel.
  2. `scenario2_approval_editsDraftAndSubmitsApproveDecision` — `BotApprovalsContent` + `BotApprovalCard`, inline draft edit (`to`/`subject`/`body`), «معدّل» badge verification, Approve decision payload & `APPROVED` transition.
  3. `scenario3_computerCard_showsTruthfulPowerStateQueueAndHoldControlToggle` — Truthful `BotComputerControlsContent` («جاهز»), «أنا بتحكم» / «رجّع السيطرة» screen control toggle, and heavy computer «بالدور» queue card (`دورك رقم 2 من 5`) + leave-queue action (applying `_report.md` §4.5–4.7 truthful state requirements).
  4. `scenario4_routineCreate_opensEditorFillsArabicScheduleAndAddsRoutine` — `BotRoutinesContent` + `BotRoutineEditorSheet`, creates a routine with Arabic name, goal, natural-language schedule (`كل يوم ٨ الصبح`), and daily/monthly caps, validates payload, and confirms card renders in list.
  5. `scenario5_memoryDelete_filtersAndDeletesMemoryItemImmediately` — `BotMemoryScreenContent` («شو بتعرف عني»), triggers delete + Arabic confirmation dialog, verifies immediate item removal and updated count (`الكل (3)`), and verifies `BotMemorySecretFilter` remains active.
- Added executable runner script [`scripts/run_android_e2e.sh`](scripts/run_android_e2e.sh) (supports `--build-only`, `--offline`, and `--scenario <name>`) and full run documentation in [`docs/ANDROID_E2E.md`](docs/ANDROID_E2E.md).

## Audit Report (`_report.md`) Findings Considered
- **§5.7 (`TEST-01`):** Added reproducible Gradle/CLI guards and emulator `androidTest` E2E coverage with exact commands documented in `docs/ANDROID_E2E.md`.
- **§4.5–4.7 (Truthful Computer UI):** Scenario 3 verifies truthful power states («جاهز» / «بالدور» queue card) and interactive hold/release control without misrepresenting static previews as live streams.
- **§5.5 (`BUILD-ANDROID-01`):** Inspected `gradle.properties` (`org.gradle.java.home=/home/box/jdk21`); intentionally left untouched because `java` is not installed on system `PATH` on this build host and removing it would break offline `./gradlew` invocations here.

## Verification
- `python3 scripts/check_manifest_permissions.py` & `--self-test` — **PASSED** (rejected `READ_SMS`, `SEND_SMS`, `CALL_PHONE`, `READ_CALL_LOG`; allowed `USE_BIOMETRIC`).
- `./gradlew :app:checkManifestPermissions --offline --max-workers=1` — **PASSED** on repo manifest, and **FAILED as expected** on synthetic manifest with `READ_SMS`/`SEND_SMS`/`CALL_PHONE`/`READ_CALL_LOG`.
- `python3 scripts/check_vendor_strings.py` & `--self-test` — **PASSED** (repo clean; rejected non-admin XML/Kotlin vendor names; allowed `Admin*.kt` and `admin_*` keys).
- `./gradlew :app:checkVendorStrings --offline --max-workers=1` — **PASSED** on repo, **FAILED as expected** on synthetic non-admin `Gemini`/`Claude`/`Veo` files, and **PASSED** on synthetic `AdminDiagnostics.kt` + `admin_*` keys.
- `./gradlew :app:checkNajeGuards --offline --max-workers=1` — **PASSED**.
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_DEBUG_OK`).
- `./gradlew :app:compileDebugAndroidTestKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_ANDROID_TEST_OK`).
- `./scripts/run_android_e2e.sh --build-only --offline` (`:app:assembleDebug` + `:app:assembleDebugAndroidTest`) — **PASSED** (`app-debug.apk` 48 MB, `app-debug-androidTest.apk` 1.1 MB).
- Hard-rule compliance: zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `NajeComputer.kt`, `AndroidManifest.xml`, `NAJE_CAPS`, or keystore/signing config; no deploy/Play/gcloud.

## Not Done / Environment Limits
- Live execution of `./gradlew :app:connectedDebugAndroidTest` on a booted emulator was not run in this environment because no Android AVD image or connected device is present (`emulator -list-avds` and `adb devices` are empty on this headless build host). Both `app-debug.apk` and `app-debug-androidTest.apk` compile and assemble cleanly offline and are ready to execute via `./scripts/run_android_e2e.sh` once an AVD is started.
- `git push -u origin HEAD` could not complete non-interactively in this session because no GitHub HTTPS/SSH/`gh` credentials are configured for this environment (`gh auth status` reports not logged in and no `~/.git-credentials` or `~/.ssh` keys exist). All commits are cleanly committed on local branch `nov27-bot-a12` and ready to push via `git push -u origin HEAD` once credentials are present.
