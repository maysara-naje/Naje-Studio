#!/usr/bin/env bash
set -euo pipefail

# Naje Bot Android integration & Guards Runner (P08-09, P12-10, P12-04)
# NOTE: the "scenarios" below are Compose integration tests with local fixtures
# (BotIntegrationScenariosTest) — not server end-to-end; they never hit /api/bot/stream.
#
# Runs:
#   1. Manifest permission guard (checkManifestPermissions)
#   2. Vendor/model strings guard (checkVendorStrings)
#   3. Builds debug + androidTest APKs
#   4. Executes the 5 Bot integration scenarios on a connected Android emulator/device:
#      - scenario1_botChat_streamsStepsShowsTaskCardAndSupportsRtlSend
#      - scenario2_approval_editsDraftAndSubmitsApproveDecision
#      - scenario3_computerCard_showsTruthfulPowerStateQueueAndHoldControlToggle
#      - scenario4_routineCreate_opensEditorFillsArabicScheduleAndAddsRoutine
#      - scenario5_memoryDelete_filtersAndDeletesMemoryItemImmediately
#
# Usage:
#   ./scripts/run_android_e2e.sh              # Run guards + all 5 scenarios on emulator
#   ./scripts/run_android_e2e.sh --build-only # Run guards + assemble debug & androidTest APKs (no emulator required)
#   ./scripts/run_android_e2e.sh --scenario scenario2_approval_editsDraftAndSubmitsApproveDecision

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$REPO_ROOT"

BUILD_ONLY=0
SCENARIO=""
OFFLINE_FLAG=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --build-only)
      BUILD_ONLY=1
      shift
      ;;
    --offline)
      OFFLINE_FLAG="--offline"
      shift
      ;;
    --scenario)
      SCENARIO="${2:-}"
      shift 2
      ;;
    -h|--help)
      sed -n '3,22p' "$0"
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      exit 2
      ;;
  esac
done

echo "==> [1/4] Running manifest permission & vendor-string guards..."
./gradlew :app:checkNajeGuards $OFFLINE_FLAG --max-workers=1

echo "==> [2/4] Assembling debug APK and androidTest APK..."
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest $OFFLINE_FLAG --max-workers=1

if [[ "$BUILD_ONLY" -eq 1 ]]; then
  echo "BUILD_ONLY complete. APKs ready under app/build/outputs/apk/."
  exit 0
fi

echo "==> [3/4] Checking for connected Android emulator/device..."
if ! command -v adb >/dev/null 2>&1; then
  echo "ERROR: adb not found in PATH. Add \$ANDROID_HOME/platform-tools to PATH." >&2
  exit 1
fi

ONLINE_DEVICES=$(adb devices | awk 'NR>1 && $2=="device" {print $1}')
if [[ -z "$ONLINE_DEVICES" ]]; then
  echo "ERROR: No online Android emulator/device found via 'adb devices'." >&2
  echo "Start an emulator first, e.g.:" >&2
  echo "  emulator -list-avds" >&2
  echo "  emulator -avd <AVD_NAME> -no-snapshot-load -no-audio &" >&2
  echo "  adb wait-for-device" >&2
  exit 1
fi

TARGET_CLASS="com.qelva.naje.BotIntegrationScenariosTest"
if [[ -n "$SCENARIO" ]]; then
  TARGET_CLASS="${TARGET_CLASS}#${SCENARIO}"
fi

echo "==> [4/4] Running Android integration instrumentation suite: $TARGET_CLASS"
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class="$TARGET_CLASS" \
  $OFFLINE_FLAG --max-workers=1

echo "ALL INTEGRATION SCENARIOS PASSED."
