#!/usr/bin/env bash
set -euo pipefail
mkdir -p emulator-evidence
# Align both avdmanager and emulator with the same explicit, conventional home.
unset ANDROID_SDK_HOME ANDROID_PREFS_ROOT
export ANDROID_USER_HOME="$HOME/.android"
export ANDROID_EMULATOR_HOME="$ANDROID_USER_HOME"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
export ANDROID_SERIAL=emulator-5554
mkdir -p "$ANDROID_AVD_HOME"
name=fixora_api35
emu="$ANDROID_HOME/emulator/emulator"
pid=""
cleanup() {
  rc=$?
  trap - EXIT
  timeout -k 3s 10s adb devices -l >emulator-evidence/adb-devices.txt 2>&1 || true
  if [[ "$(timeout -k 2s 5s adb get-state 2>/dev/null || true)" == device ]]; then
    timeout -k 3s 15s adb logcat -d >emulator-evidence/logcat.txt 2>&1 || true
    timeout -k 3s 10s adb emu kill || true
  else
    echo "No connected emulator; logcat unavailable" >emulator-evidence/logcat.txt
  fi
  if [[ -n "$pid" ]]; then kill "$pid" 2>/dev/null || true; fi
  echo "Emulator test exit: $rc"
  exit "$rc"
}
trap cleanup EXIT
printf "AVD_HOME=%s\nUSER_HOME=%s\n" "$ANDROID_AVD_HOME" "$ANDROID_USER_HOME" | tee emulator-evidence/avd-paths.txt
timeout -k 5s 120s avdmanager create avd -n "$name" -k "system-images;android-35;google_apis;x86_64" --path "$ANDROID_AVD_HOME/$name.avd" --force <<< no
test -s "$ANDROID_AVD_HOME/$name.ini"
test -s "$ANDROID_AVD_HOME/$name.avd/config.ini"
timeout -k 5s 30s "$emu" -list-avds | tee emulator-evidence/avds.txt
grep -Fxq "$name" emulator-evidence/avds.txt
timeout -k 5s 30s "$emu" -accel-check | tee emulator-evidence/acceleration.txt
timeout -k 5s 20s adb start-server
"$emu" -avd "$name" -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -accel on >emulator-evidence/emulator.log 2>&1 &
pid=$!
deadline=$((SECONDS + 360))
booted=false
while (( SECONDS < deadline )); do
  if ! kill -0 "$pid" 2>/dev/null; then
    echo "Emulator exited before boot"; tail -n 80 emulator-evidence/emulator.log; exit 1
  fi
  if [[ "$(timeout -k 2s 10s adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r" || true)" == 1 ]] && timeout -k 2s 10s adb shell pm path android >/dev/null 2>&1; then
    booted=true; break
  fi
  echo "Boot pending (${SECONDS}s elapsed)"
  sleep 5
done
if [[ "$booted" != true ]]; then echo "Emulator boot deadline exceeded"; tail -n 80 emulator-evidence/emulator.log; exit 1; fi
timeout -k 3s 20s adb shell input keyevent 82
timeout -k 3s 20s adb shell settings put global window_animation_scale 0
timeout -k 3s 20s adb shell settings put global transition_animation_scale 0
timeout -k 3s 20s adb shell settings put global animator_duration_scale 0
timeout -k 10s 18m bash gradlew --no-daemon :app:connectedDebugAndroidTest
for language in bn en; do
  for theme in light dark; do
    file="home-$language-$theme.png"
    timeout -k 3s 20s adb exec-out run-as com.fixora.app.debug cat "files/ui-evidence/$file" > "emulator-evidence/$file"
    test -s "emulator-evidence/$file"
  done
done
timeout -k 3s 20s adb shell am start -W -n com.fixora.app.debug/com.fixora.app.MainActivity
sleep 3
timeout -k 3s 20s adb exec-out screencap -p >emulator-evidence/smoke.png
test -s emulator-evidence/smoke.png
timeout -k 3s 20s adb shell getprop ro.build.version.sdk >emulator-evidence/api.txt
echo "Emulator tests and screenshot collection complete."
