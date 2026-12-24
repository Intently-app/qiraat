#!/bin/bash
# Runs :core:data's iPhone tests (AvQuranPlayerTest) in a simulator made for this run and deleted after it.
#
#   scripts/local-ci/ios-player-tests.sh
set -euo pipefail

cd "$(dirname "$0")/../.."
./gradlew :core:data:linkDebugTestIosSimulatorArm64

SIMULATOR="qiraat-tests-$$"
# By its name, and before it is made: stopped while making it, the script still leaves none behind.
trap 'xcrun simctl shutdown "$SIMULATOR" >/dev/null 2>&1 || true; xcrun simctl delete "$SIMULATOR" 2>/dev/null || true' EXIT
xcrun simctl create "$SIMULATOR" com.apple.CoreSimulator.SimDeviceType.iPhone-17 >/dev/null
xcrun simctl bootstatus "$SIMULATOR" -b >/dev/null
xcrun simctl spawn "$SIMULATOR" "$PWD/core/data/build/bin/iosSimulatorArm64/debugTest/test.kexe"
