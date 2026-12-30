#!/usr/bin/env bash
# Installs the launcher on the tablet connected by USB, and opens it.
set -euo pipefail
cd "$(dirname "$0")/.."
APK="${1:-out/OldTabby.apk}"
[ -f "$APK" ] || { echo "$APK not found. Run tools/build.sh first."; exit 1; }
adb install -r "$APK"
adb shell am start -n io.github.oldtabby.launcher/.HomeActivity
echo "Now press Home on the tablet and choose Old Tabby, then Always."
