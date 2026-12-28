#!/usr/bin/env bash
# Only run inside an ephemeral GitHub-hosted Linux runner.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_ENVIRONMENT:-}" == github-hosted ]]
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
export ANDROID_USER_HOME="$HOME/.android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
image="system-images;android-33;google_apis;x86_64"
sudo chown "$(id -u)" /dev/kvm
sdkmanager "emulator" "$image" > "$RUNNER_TEMP/sdk.log" || { tail -c 1500 "$RUNNER_TEMP/sdk.log"; exit 1; }
echo no | avdmanager create avd -n offline -k "$image" -p "$ANDROID_AVD_HOME/offline.avd"
if [[ ! -f "$ANDROID_AVD_HOME/offline.ini" ]]; then
  printf 'avd.ini.encoding=UTF-8\npath=%s/offline.avd\ntarget=android-33\n' "$ANDROID_AVD_HOME" > "$ANDROID_AVD_HOME/offline.ini"
fi
"$ANDROID_HOME/emulator/emulator" -list-avds
"$ANDROID_HOME/emulator/emulator" -avd offline -port 5554 -no-window -noaudio -no-boot-anim -no-snapshot -gpu swiftshader_indirect > "$RUNNER_TEMP/boot.log" 2>&1 &
trap 'adb -s emulator-5554 emu kill || true' EXIT
export ANDROID_SERIAL=emulator-5554
for i in {1..150}; do
  if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then break; fi
  kill -0 "$!" || { tail -n 20 "$RUNNER_TEMP/boot.log"; exit 1; }
  sleep 2
done
adb shell input keyevent 82
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
test "$(adb shell settings get global airplane_mode_on | tr -d '\r')" = 1
adb install app/build/outputs/apk/debug/app-debug.apk
timeout 120 adb shell am instrument -w id.bookshie.reader.qa/id.baca.rak.OfflineChecks | tee "$RUNNER_TEMP/result"
grep -q 'PASS offline' "$RUNNER_TEMP/result"
