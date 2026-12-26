#!/usr/bin/env bash
# The UI tests on GitHub's emulator, whose software GPU and window focus sometimes fail on their own.
# What fails runs once more on a restarted phone: a defect of the app fails both times.
set -euo pipefail
cd "$(dirname "$0")/../.."
results=app/build/outputs/androidTest-results/connected

prepare() {
  # shellcheck disable=SC2016 # Expanded on the phone.
  adb wait-for-device shell 'until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 1; done'
  # A quarter of the pixels, same layout: at full size the software renderer hangs and Android closes the app.
  adb shell wm size 540x1200
  adb shell wm density 210
  # A system dialog can take focus during first launch (#207).
  adb shell settings put global hide_error_dialogs 1
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS --receiver-registered-only
  adb shell am wait-for-broadcast-barrier
  adb shell svc power stayon true
  adb shell wm dismiss-keyguard
}

run() {
  rm -rf "$results"
  ./gradlew :app:connectedDebugAndroidTest -PqaAbi=x86_64 --console=plain "$@"
}

prepare
if ! run; then
  failed=$(python3 .github/check-tests.py "$results" --failed)
  adb reboot
  prepare
  # No name means the run itself broke off: everything runs again.
  if ! run ${failed:+"-Pandroid.testInstrumentationRunnerArguments.class=$failed"}; then
    python3 .github/check-tests.py "$results"
    exit 1
  fi
fi
python3 .github/check-tests.py "$results"
APK=app/build/outputs/apk/debug/app-debug.apk python3 tools/qa/process-death.py
