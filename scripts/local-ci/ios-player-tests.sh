#!/bin/bash
# Runs :core:data's iPhone tests (AvQuranPlayerTest) in a simulator made for this run and deleted after it.
#
#   scripts/local-ci/ios-player-tests.sh
set -euo pipefail

cd "$(dirname "$0")/../.."
./gradlew :core:data:linkDebugTestIosSimulatorArm64

SIMULATOR=$(xcrun simctl create "qiraat-tests-$$" com.apple.CoreSimulator.SimDeviceType.iPhone-17)
trap 'xcrun simctl shutdown "$SIMULATOR" >/dev/null 2>&1 || true; xcrun simctl delete "$SIMULATOR"' EXIT
xcrun simctl bootstatus "$SIMULATOR" -b >/dev/null
xcrun simctl spawn "$SIMULATOR" "$PWD/core/data/build/bin/iosSimulatorArm64/debugTest/test.kexe"
