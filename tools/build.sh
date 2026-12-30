#!/usr/bin/env bash
# Builds both APKs with nothing but a JDK and the Android SDK. No Gradle, no downloads.
#
#   tools/build.sh             -> out/OldTabby.apk and out/OldTabbyLink.apk
#
# Needs JDK 11 or newer, and ANDROID_HOME pointing at an SDK that has
# "platforms;android-35" (or newer) and "build-tools;35.0.0" (or newer).
set -euo pipefail
cd "$(dirname "$0")/.."

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
[ -d "$SDK/build-tools" ] || { echo "Android SDK not found. Set ANDROID_HOME."; exit 1; }
# Prefer the versions this is tested with, else the newest installed.
if [ -d "$SDK/build-tools/35.0.0" ]; then BT="$SDK/build-tools/35.0.0"
else BT="$SDK/build-tools/$(ls "$SDK/build-tools" | grep -E '^[0-9.]+$' | sort -t. -k1,1n -k2,2n -k3,3n | tail -1)"; fi
if [ -d "$SDK/platforms/android-35" ]; then API=35
else API="$(ls "$SDK/platforms" | sed -n 's/^android-\([0-9][0-9]*\)$/\1/p' | sort -n | tail -1)"; fi
JAR="$SDK/platforms/android-$API/android.jar"
. ./version.properties

# Your own signing key. It is made once and ignored by git. Keep it: Android only
# installs an update over the old version when both carry the same signature.
KEY="${OLD_TABBY_KEYSTORE:-keystore/debug.keystore}"
PASS="${OLD_TABBY_KEYSTORE_PASSWORD:-android}"
if [ ! -f "$KEY" ]; then
  mkdir -p "$(dirname "$KEY")"
  keytool -genkeypair -keystore "$KEY" -storepass "$PASS" -keypass "$PASS" -alias tabby \
    -keyalg RSA -keysize 2048 -validity 10950 -dname "CN=Old Tabby" >/dev/null 2>&1
fi

build() { # module, package, target sdk, output name
  local m=$1 pkg=$2 target=$3 name=$4 w="out/work/$1"
  mkdir -p "$w/gen" "$w/classes" "$w/dex"
  find "$w" -type f -exec rm -f {} +
  # Gradle takes the package name from build.gradle; aapt2 wants it in the manifest.
  sed "s|<manifest |<manifest package=\"$pkg\" |" "$m/src/main/AndroidManifest.xml" > "$w/AndroidManifest.xml"
  "$BT/aapt2" compile --dir "$m/src/main/res" -o "$w/res.zip"
  local assets=()
  [ -d "$m/src/main/assets" ] && assets=(-A "$m/src/main/assets")
  "$BT/aapt2" link -o "$w/base.apk" -I "$JAR" --manifest "$w/AndroidManifest.xml" --java "$w/gen" \
    --min-sdk-version 21 --target-sdk-version "$target" --version-code "$versionCode" --version-name "$versionName" \
    ${assets[@]+"${assets[@]}"} "$w/res.zip"
  find "$m/src/main/java" shared/src/main/java "$w/gen" -name '*.java' > "$w/sources.txt"
  javac -nowarn -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d "$w/classes" @"$w/sources.txt"
  (cd "$w/classes" && jar cf ../classes.jar .)
  "$BT/d8" --release --min-api 21 --lib "$JAR" --output "$w/dex" "$w/classes.jar"
  cp "$w/base.apk" "$w/full.apk"
  (cd "$w/dex" && zip -q ../full.apk classes.dex)
  "$BT/zipalign" -f 4 "$w/full.apk" "$w/aligned.apk"
  "$BT/apksigner" sign --ks "$KEY" --ks-pass "pass:$PASS" --min-sdk-version 21 --out "out/$name.apk" "$w/aligned.apk"
  echo "out/$name.apk  $(($(wc -c < "out/$name.apk") / 1024)) KB"
}

build launcher io.github.oldtabby.launcher 34 OldTabby
build companion io.github.oldtabby.companion 34 OldTabbyLink
