#!/usr/bin/env bash
# Builds and runs the device tests on an emulator. Never on a phone: the tests replace all rules.
# Usage: bash tools/emulator-tests.sh [emulator-5554]
set -euo pipefail
cd "$(dirname "$0")/.."
serial=${1:-emulator-5554}
[[ $serial == emulator-* ]] || { echo "Emulator only"; exit 1; }
adb="${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}/platform-tools/adb"
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :fixture:assembleDebug --console=plain -q
"$adb" -s "$serial" install -r -t app/build/outputs/apk/debug/app-debug.apk
"$adb" -s "$serial" install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
"$adb" -s "$serial" install -r -t fixture/build/outputs/apk/debug/fixture-debug.apk
"$adb" -s "$serial" shell am instrument -w com.tartaruzz.glyphrelay.debug.test/androidx.test.runner.AndroidJUnitRunner | tee /dev/stderr | grep -q '^OK ('
