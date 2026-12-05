# Naje Bot Android Guards & Emulator Integration Scenarios (`P08-09`, `P12-10`, `P12-04`)

This document explains how to run the security/copy guards and the 5 Android instrumentation integration scenarios for Naje Bot.

> These scenarios are Compose **integration** tests with local fixtures
> (`BotIntegrationScenariosTest`) — they do not call `/api/bot/stream` and do not
> cover the network, auth, or billing paths. Server end-to-end coverage is still open.

---

## 1. Security & Copy Guards

Both guards are registered as Gradle tasks in [`app/build.gradle.kts`](../app/build.gradle.kts) and automatically wired into `:app:check`. Standalone Python scripts are also provided under `scripts/`.

### Run all guards via Gradle
```bash
./gradlew :app:checkNajeGuards --offline --max-workers=1
```

### Run individually
```bash
# P08-09 — Manifest Permission Guard
# Fails if any AndroidManifest declares READ_SMS, SEND_SMS, CALL_PHONE, READ_CALL_LOG
# (or other blocked SMS/call/contacts/location permissions without written owner decision).
./gradlew :app:checkManifestPermissions --offline --max-workers=1
python3 scripts/check_manifest_permissions.py --self-test

# P12-10 — Vendor / Model Strings Guard
# Fails if user-visible strings XML or non-admin Kotlin Compose UI mentions AI models/vendors
# (Gemini, Google AI/Cloud/Grounding, OpenAI, ChatGPT, GPT, Claude, Anthropic, Grok, Veo, etc.).
# Admin-only screens (`Admin*.kt`) and `admin_*` XML string keys are allowlisted.
./gradlew :app:checkVendorStrings --offline --max-workers=1
python3 scripts/check_vendor_strings.py --self-test
```

### Negative verification (confirm guards fail on violations)
```bash
# Test permission guard against a synthetic manifest:
./gradlew :app:checkManifestPermissions -PpermissionGuardManifest=/path/to/bad_manifest.xml --offline

# Test vendor-string guard against synthetic directories:
./gradlew :app:checkVendorStrings \
  -PvendorGuardResDir=/path/to/res \
  -PvendorGuardKotlinDir=/path/to/kt --offline
```

---

## 2. The 5 Emulator Integration Scenarios (`P12-04`)

Defined in [`app/src/androidTest/java/com/qelva/naje/BotIntegrationScenariosTest.kt`](../app/src/androidTest/java/com/qelva/naje/BotIntegrationScenariosTest.kt) (`AndroidJUnit4` + Jetpack Compose `createComposeRule()`), running deterministically in Arabic-first RTL mode (`LayoutDirection.Rtl`, `Lang.en = false`):

1. **`scenario1_botChat_streamsStepsShowsTaskCardAndSupportsRtlSend`** — *Bot Chat*
   - Drives SSE event parsing/deduplication (`BotSseParser`, `BotEventDeduper`, `reduceBotEvent`) into `BotTaskCard` and `BotRtlComposer`, sends an Arabic message, verifies the live step/tool progress card updates and vendor names are scrubbed.
2. **`scenario2_approval_editsDraftAndSubmitsApproveDecision`** — *Approval*
   - Renders `BotApprovalsContent` with an editable outgoing email draft approval (`BotApprovalCard`), edits recipient/subject/body, verifies the «معدّل» badge appears, taps «موافق», and asserts the edited `BotMessageDraft` payload and `APPROVED` status transition.
3. **`scenario3_computerCard_showsTruthfulPowerStateQueueAndHoldControlToggle`** — *Computer Card*
   - Renders `BotComputerControlsContent` (preview mode) + `BotComputerQueueCard`, verifies the truthful «جاهز» power chip, toggles «أنا بتحكم» / «رجّع السيطرة» (`BotHoldControlPill`), and verifies the heavy computer «بالدور» queue card displays queue position (`دورك رقم 2 من 5`).
4. **`scenario4_routineCreate_opensEditorFillsArabicScheduleAndAddsRoutine`** — *Routine Create*
   - Renders `BotRoutinesContent` + `BotRoutineEditorSheet`, taps «روتين جديد», fills Arabic routine name, goal, natural-language schedule (`كل يوم ٨ الصبح`), and daily/monthly budget caps, taps save, and verifies the newly created routine appears in the list with valid payload.
5. **`scenario5_memoryDelete_filtersAndDeletesMemoryItemImmediately`** — *Memory Delete*
   - Renders `BotMemoryScreenContent` with `sampleBotMemoryItems()`, verifies all 4 items are displayed, taps delete on an item (`bot_memory_delete_mem_1`), confirms deletion in the Arabic confirmation dialog, and verifies the deleted item immediately disappears from the UI and total count drops from 4 to 3.

---

## 3. How to Run on an Android Emulator

### Prerequisites
- JDK 21 (`JAVA_HOME` configured or `org.gradle.java.home` set)
- Android SDK with `platform-tools` (`adb`) and `emulator` installed
- An Android Virtual Device (AVD) running API 26–36 (API 33/34 recommended)

### Step 1: Create or start an emulator
```bash
# List existing AVDs:
emulator -list-avds

# If none exist, create one (requires an installed system image):
avdmanager create avd -n naje_e2e_api34 -k "system-images;android-34;google_apis;x86_64" -d pixel_6

# Boot the emulator (headless-friendly):
emulator -avd naje_e2e_api34 -no-snapshot-load -no-audio -gpu swiftshader_indirect &
adb wait-for-device
adb shell 'while [[ -z $(getprop sys.boot_completed) ]]; do sleep 1; done'
```

### Step 2: Run all 5 scenarios (recommended script)
```bash
./scripts/run_android_e2e.sh
```

Or run directly via Gradle:
```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.qelva.naje.BotIntegrationScenariosTest \
  --max-workers=1
```

### Step 3: Run a single scenario
```bash
./scripts/run_android_e2e.sh --scenario scenario4_routineCreate_opensEditorFillsArabicScheduleAndAddsRoutine
```

### Step 4: Build & verify APKs without an emulator (CI / offline check)
```bash
./scripts/run_android_e2e.sh --build-only --offline
```
This runs `:app:checkNajeGuards`, compiles and packages both `app-debug.apk` and `app-debug-androidTest.apk`.
