#!/usr/bin/env bash
# Runs the checks that need no device. Build first: tools/build.sh
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
API="$(ls "$SDK/platforms" | sed -n 's/^android-\([0-9][0-9]*\)$/\1/p' | sort -n | tail -1)"
CP="out/work/launcher/classes:$SDK/platforms/android-$API/android.jar"
mkdir -p out/work/test
javac -encoding UTF-8 -cp "$CP" -d out/work/test shared/src/test/java/SelfTest.java
java -cp "out/work/test:$CP" SelfTest
