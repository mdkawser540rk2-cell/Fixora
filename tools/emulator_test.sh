#!/usr/bin/env bash
set -euo pipefail
mkdir -p emulator-evidence
printf 'no\n' | avdmanager create avd -n fixora_api35 -k 'system-images;android-35;google_apis;x86_64' --force
"$ANDROID_HOME/emulator/emulator" -avd fixora_api35 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect >emulator-evidence/emulator.log 2>&1 &
PID=$!
trap 'adb logcat -d > emulator-evidence/logcat.txt 2>&1 || true; adb emu kill || true; kill "$PID" 2>/dev/null || true' EXIT
timeout 180 adb wait-for-device
for i in $(seq 1 120); do [[ $(adb shell getprop sys.boot_completed | tr -d '\r') == 1 ]] && break; sleep 2; done
[[ $(adb shell getprop sys.boot_completed | tr -d '\r') == 1 ]]
adb shell input keyevent 82
bash gradlew --no-daemon :app:connectedDebugAndroidTest
for language in bn en; do
  for theme in light dark; do
    name="home-$language-$theme.png"
    adb exec-out run-as com.fixora.app.debug cat "files/ui-evidence/$name" > "emulator-evidence/$name"
    test -s "emulator-evidence/$name"
  done
done
adb shell am start -n com.fixora.app.debug/com.fixora.app.MainActivity
sleep 3
adb exec-out screencap -p >emulator-evidence/smoke.png
adb shell getprop ro.build.version.sdk >emulator-evidence/api.txt
