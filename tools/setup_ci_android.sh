#!/usr/bin/env bash
# Resolve SDK executables independently of the runner image's PATH.
set -euo pipefail
export JAVA_HOME="${JAVA_HOME_17_X64:?The runner must provide JDK 17}"
test -x "$JAVA_HOME/bin/java"
export PATH="$JAVA_HOME/bin:$PATH"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
sdkmanager=''
for candidate in "$sdk"/cmdline-tools/latest/bin/sdkmanager "$sdk"/cmdline-tools/*/bin/sdkmanager; do
  if [[ -x "$candidate" && -x "$(dirname "$candidate")/apkanalyzer" ]]; then
    sdkmanager="$candidate"
    break
  fi
done
if [[ -z "$sdkmanager" ]]; then
  # Official Android command-line tools, pinned by archive build and SHA-256.
  prior_sdk="$sdk"
  sdk="${RUNNER_TEMP:?Missing runner temp}/fixora-android-sdk"
  tmp=$(mktemp -d)
  trap 'rm -rf -- "$tmp"' EXIT
  curl --fail --location --proto '=https' --proto-redir '=https' --connect-timeout 15 --max-time 300 --retry 2 \
    https://dl.google.com/android/repository/commandlinetools-linux-15859902_latest.zip -o "$tmp/tools.zip"
  printf '%s  %s\n' 4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583 "$tmp/tools.zip" | sha256sum -c -
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mkdir -p "$sdk/cmdline-tools"
  mv "$tmp/cmdline-tools" "$sdk/cmdline-tools/latest"
  if [[ -d "$prior_sdk/licenses" ]]; then cp -a "$prior_sdk/licenses" "$sdk/licenses"; fi
  sdkmanager="$sdk/cmdline-tools/latest/bin/sdkmanager"
fi
export ANDROID_HOME="$sdk" ANDROID_SDK_ROOT="$sdk"
echo "Android command-line tools: $(dirname "$sdkmanager")"
"$sdkmanager" --sdk_root="$sdk" 'platforms;android-36' 'build-tools;35.0.0' "$@"
printf 'JAVA_HOME=%s\nANDROID_HOME=%s\nANDROID_SDK_ROOT=%s\n' "$JAVA_HOME" "$sdk" "$sdk" >> "$GITHUB_ENV"
printf '%s\n' "$JAVA_HOME/bin" "$(dirname "$sdkmanager")" "$sdk/platform-tools" "$sdk/emulator" >> "$GITHUB_PATH"
