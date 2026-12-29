#!/bin/bash
# Runs this repo's checks on a Mac: what .github/workflows/ci.yml runs, iOS included, and gate.sh's own tests.
#
#   scripts/local-ci/checks.sh [dir]     dir: the checkout to test (default: this one)
#
# One line per step (PASS / FAIL), stops at the first failure, and ends with
#   LOCAL_CI_RESULT status=pass|fail passed=N failed_step="..." logs=<dir>
# Exit: 0 all passed, 1 a step failed, 2 this machine can't run the checks.
# LOCAL_CI_LOG_DIR: where each step's output and results.tsv go (default: a temp folder).
# LOCAL_CI_VERBOSE=1: also show the output as it runs.
set -uo pipefail

die() { echo "local-ci: $*" >&2; exit 2; }

DIR=$(cd "${1:-$(dirname "$0")/../..}" 2>/dev/null && pwd) || die "no such directory: ${1:-}"
[ -x "$DIR/gradlew" ] || die "$DIR is not a checkout of Qira'at"
[ "$(uname)" = Darwin ] || die "the iOS steps need a Mac"
command -v xcodebuild >/dev/null || die "Xcode is not installed"
JAVA_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null) || die "no JDK 21 (brew install --cask corretto@21)"
case "$("$JAVA_HOME/bin/java" -version 2>&1 | head -1)" in *'"21'*) ;; *) die "java_home gave $JAVA_HOME, not a JDK 21" ;; esac
export JAVA_HOME
ANDROID_HOME=${ANDROID_HOME:-$HOME/Library/Android/sdk}
[ -d "$ANDROID_HOME/platforms" ] || die "no Android SDK at $ANDROID_HOME (set ANDROID_HOME)"
export ANDROID_HOME
# As on GitHub: no colours or progress bars in the logs, and tools that read it know nobody is watching.
export CI=true
# Gradle's processes in a list of their own: `gradle --stop` in another project on this Mac stops every process in the
# common one, in the middle of a build (#235). They end by themselves two minutes after their last step.
export GRADLE_OPTS="${GRADLE_OPTS:-} -Dorg.gradle.daemon.registry.base=$HOME/.gradle/daemon-qiraat-checks -Dorg.gradle.daemon.idletimeout=120000"

LOGS=${LOCAL_CI_LOG_DIR:-$(mktemp -d "${TMPDIR:-/tmp}/qiraat-checks.XXXXXX")}
mkdir -p "$LOGS" || die "can't write to $LOGS"
: > "$LOGS/results.tsv"
PASSED=0; FAILED_STEP=""

step() { # name command...
  [ -z "$FAILED_STEP" ] || return 1
  local name=$1 log rc start=$SECONDS
  shift
  log="$LOGS/$(printf '%s' "$name" | tr -cs 'A-Za-z0-9' '-').log"
  if [ "${LOCAL_CI_VERBOSE:-0}" = 1 ]; then
    (cd "$DIR" && "$@") </dev/null 2>&1 | tee "$log"; rc=${PIPESTATUS[0]}
  else
    (cd "$DIR" && "$@") </dev/null >"$log" 2>&1; rc=$?
  fi
  if [ "$rc" -eq 0 ]; then
    PASSED=$((PASSED + 1))
    printf 'PASS  %-32s %5ss\n' "$name" $((SECONDS - start))
    printf 'PASS\t%s\t%s\t%s\n' "$name" $((SECONDS - start)) "$log" >> "$LOGS/results.tsv"
  else
    FAILED_STEP=$name
    printf 'FAIL  %-32s %5ss  (exit %s)\n--- last 40 lines of %s\n' "$name" $((SECONDS - start)) "$rc" "$log"
    tail -n 40 "$log"
    printf 'FAIL\t%s\t%s\t%s\n' "$name" $((SECONDS - start)) "$log" >> "$LOGS/results.tsv"
  fi
  return "$rc"
}

ios_app() {
  xcodebuild -project iosApp/Qiraat.xcodeproj -scheme Qiraat -sdk iphonesimulator \
    -destination 'generic/platform=iOS Simulator' -derivedDataPath build/local-ci-ios \
    build CODE_SIGNING_ALLOWED=NO
}

echo "Checking $(git -C "$DIR" rev-parse --short HEAD) in $DIR"
step "Merge script tests" python3 -m unittest scripts/local-ci/test_gate.py &&
  step "Quality gate" ./gradlew qualityGate &&
  step "Android debug build" ./gradlew assembleDebug &&
  step "Android release bundles" ./gradlew :app:bundleRelease :wear:bundleRelease &&
  step "iOS framework" ./gradlew :shared:linkDebugFrameworkIosSimulatorArm64 &&
  step "iOS app" ios_app &&
  step "iPhone player tests" scripts/local-ci/ios-player-tests.sh

if [ -z "$FAILED_STEP" ]; then STATUS=pass; else STATUS=fail; fi
echo "LOCAL_CI_RESULT status=$STATUS passed=$PASSED failed_step=\"$FAILED_STEP\" logs=$LOGS"
[ "$STATUS" = pass ]
