#!/usr/bin/env bash
# Source-only verified bootstrap; standard wrapper can be generated with `./gradlew wrapper`.
set -euo pipefail
ROOT=$(cd -- "$(dirname -- "$0")" && pwd)
cd "$ROOT"
VERSION=8.13
SHA=20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78
JARSHA=81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f
JAR="$ROOT/gradle/wrapper/gradle-wrapper.jar"
if [[ -f "$JAR" ]]; then
  echo "$JARSHA  $JAR" | sha256sum -c -
  exec "${JAVA_HOME:+$JAVA_HOME/bin/}java" -classpath "$JAR" org.gradle.wrapper.GradleWrapperMain "$@"
fi
# Fresh verified distribution; avoid trusting an arbitrary pre-existing executable.
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/fixora-bootstrap"
mkdir -p "$BASE"
TMP=$(mktemp -d "$BASE/tmp.XXXXXXXX")
trap 'rm -rf -- "$TMP"' EXIT
curl --fail --location --proto '=https' --proto-redir '=https' --connect-timeout 15 --max-time 300 --retry 2 -o "$TMP/gradle.zip" "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip"
echo "$SHA  $TMP/gradle.zip" | sha256sum -c -
unzip -q "$TMP/gradle.zip" -d "$TMP"
"$TMP/gradle-$VERSION/bin/gradle" "$@"
