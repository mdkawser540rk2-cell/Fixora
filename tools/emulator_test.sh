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
instrument_pid=""
cleanup() {
  rc=$?
  trap - EXIT
  if [[ -n "$instrument_pid" ]]; then kill "$instrument_pid" 2>/dev/null || true; fi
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
# Run the same instrumentation suite without Gradle's post-test app uninstall.
# Both APKs are built in this runner so their debug certificates match.
timeout -k 10s 18m bash gradlew --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest
app_apk=app/build/outputs/apk/debug/app-debug.apk
test_apk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
test -s "$app_apk"
test -s "$test_apk"
test "$(apkanalyzer manifest application-id "$app_apk")" = com.fixora.app.debug
test "$(apkanalyzer manifest application-id "$test_apk")" = com.fixora.app.debug.test
timeout -k 5s 90s adb install -r -t "$app_apk" | tee emulator-evidence/install-app.txt
grep -Fxq Success emulator-evidence/install-app.txt
timeout -k 5s 90s adb install -r -t "$test_apk" | tee emulator-evidence/install-test.txt
grep -Fxq Success emulator-evidence/install-test.txt
timeout -k 3s 15s adb shell pm path com.fixora.app.debug | tee emulator-evidence/package-path.txt
grep -q '^package:' emulator-evidence/package-path.txt
# Actual offline runtime: turn on airplane mode only after dependency resolution.
timeout -k 3s 15s adb shell cmd connectivity airplane-mode enable
test "$(timeout -k 3s 10s adb shell settings get global airplane_mode_on | tr -d '\r')" = 1
# Fail early on a standalone fixture process crash; the provider must work without Kotlin.
timeout -k 3s 30s adb shell content call --uri content://com.fixora.app.debug.test.fixture.documents --method reset 2>&1 | tee emulator-evidence/fixture-preflight.txt
grep -q 'fixture_ok=true' emulator-evidence/fixture-preflight.txt
timeout -k 3s 30s adb shell content call --uri content://com.fixora.app.debug.test.fixture.documents --method cleanup | tee -a emulator-evidence/fixture-preflight.txt
# Instrumentation force-stops the target and revokes preflight grants (Run 31).
# Bootstrap the grant only after the live test process explicitly signals readiness.
timeout -k 3s 15s adb shell run-as com.fixora.app.debug rm -f files/saf-fixture-ready
timeout -k 5s 8m adb shell am instrument -w -r com.fixora.app.debug.test/androidx.test.runner.AndroidJUnitRunner >emulator-evidence/instrumentation.txt 2>&1 &
instrument_pid=$!
ready_deadline=$((SECONDS + 360))
ready_pid=""
while (( SECONDS < ready_deadline )); do
  if ! kill -0 "$instrument_pid" 2>/dev/null; then
    cat emulator-evidence/instrumentation.txt
    echo "Instrumentation exited before SAF readiness"; exit 1
  fi
  ready_pid="$(timeout -k 2s 5s adb exec-out run-as com.fixora.app.debug cat files/saf-fixture-ready 2>/dev/null | tr -d '\r\n' || true)"
  if [[ "$ready_pid" =~ ^[0-9]+$ ]]; then
    live_pid="$(timeout -k 2s 5s adb shell pidof com.fixora.app.debug | tr -d '\r' || true)"
    if [[ " $live_pid " == *" $ready_pid "* ]]; then break; fi
  fi
  ready_pid=""
  sleep 1
done
test -n "$ready_pid" || { echo "SAF readiness deadline exceeded"; cat emulator-evidence/instrumentation.txt; exit 1; }
echo "Instrumentation target PID $ready_pid ready; granting fixture control now" | tee emulator-evidence/fixture-runtime-grant.txt
timeout -k 3s 30s adb shell content call --uri content://com.fixora.app.debug.test.fixture.documents --method reset 2>&1 | tee -a emulator-evidence/fixture-runtime-grant.txt
grep -q 'fixture_ok=true' emulator-evidence/fixture-runtime-grant.txt
# Keep the full instrumentation output, including failures, without hiding its exit status.
instrument_rc=0
wait "$instrument_pid" || instrument_rc=$?
instrument_pid=""
cat emulator-evidence/instrumentation.txt
test "$instrument_rc" = 0
python3 - <<'PY'
from pathlib import Path
import re
s = Path("emulator-evidence/instrumentation.txt").read_text()
count = re.search(r'(?m)^OK \((\d+) tests?\)\s*$', s)
assert count and int(count.group(1)) >= 8, "Required tests missing or failed"
assert re.search(r'(?m)^INSTRUMENTATION_CODE: -1\s*$', s), "Instrumentation did not complete"
assert not re.search(r'(?m)^INSTRUMENTATION_STATUS_CODE: -(?:1|2|3|4)\s*$|FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED', s), "Failed or skipped instrumentation test"
assert "test=actualUriMetadataAndExplicitConfirmation" in s and "test=revokedReadOnlyDirectoryAndChangedDocumentAreBlocked" in s, "Required selected file tests absent"
print("Instrumentation passed:", count.group(1), "tests")
PY
timeout -k 3s 15s adb shell cmd connectivity airplane-mode disable
for language in bn en; do
  for theme in light dark; do
    file="home-$language-$theme.png"
    timeout -k 3s 20s adb exec-out run-as com.fixora.app.debug cat "files/ui-evidence/$file" > "emulator-evidence/$file"
    test -s "emulator-evidence/$file"
  done
done
for file in core-home.png core-results.png; do
  timeout -k 3s 20s adb exec-out run-as com.fixora.app.debug cat "files/ui-evidence/$file" > "emulator-evidence/$file"
  test -s "emulator-evidence/$file"
done
timeout -k 3s 30s adb shell am start -S -W -n com.fixora.app.debug/com.fixora.app.MainActivity | tee emulator-evidence/smoke-launch.txt
grep -q '^Status: ok' emulator-evidence/smoke-launch.txt
sleep 3
timeout -k 3s 20s adb exec-out screencap -p >emulator-evidence/smoke.png
timeout -k 3s 20s adb shell getprop ro.build.version.sdk >emulator-evidence/api.txt
# Nonempty files are insufficient: adb may emit a text error as stdout.
python3 - <<'PY'
from pathlib import Path
import struct, zlib
root = Path("emulator-evidence")
names = ["home-bn-dark.png", "home-bn-light.png", "home-en-dark.png", "home-en-light.png", "core-home.png", "core-results.png", "smoke.png"]
for name in names:
    data = (root / name).read_bytes()
    assert data[:8] == b'\x89PNG\r\n\x1a\n', f"{name}: not PNG"
    pos = 8
    seen_header = seen_data = seen_end = False
    while pos < len(data):
        assert pos + 12 <= len(data), f"{name}: truncated chunk"
        length = struct.unpack_from(">I", data, pos)[0]
        end = pos + 12 + length
        assert end <= len(data), f"{name}: truncated data"
        kind = data[pos+4:pos+8]
        chunk = data[pos+8:end-4]
        crc = struct.unpack_from(">I", data, end-4)[0]
        assert zlib.crc32(kind + chunk) & 0xffffffff == crc, f"{name}: CRC mismatch"
        if pos == 8:
            assert kind == b'IHDR' and length == 13
            width, height = struct.unpack_from(">II", chunk)
            assert width >= 240 and height >= 320, f"{name}: invalid dimensions"
            seen_header = True
        if kind == b'IDAT':
            seen_data = True
        if kind == b'IEND':
            assert length == 0 and end == len(data)
            seen_end = True
        pos = end
    assert seen_header and seen_data and seen_end, f"{name}: incomplete PNG"
    print(f"PASS {name} {width}x{height} ({len(data)} bytes)")
PY
echo "Emulator instrumentation, smoke launch and valid PNG collection complete."
