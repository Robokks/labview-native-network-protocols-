#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:?Android SDK required}"
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-35/android.jar"
OUT="$PWD/app/build/outputs/apk/debug"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$OUT" "$TMP/classes" "$TMP/dex"
# Gradle normally supplies these manifest attributes.
sed 's/<manifest /<manifest package="io.robokks.dstpdashboard" android:versionCode="6" android:versionName="0.6.0" /' app/src/main/AndroidManifest.xml > "$TMP/AndroidManifest.xml"
find app/src/main/java -name '*.java' -print0 | xargs -0 javac -encoding UTF-8 --release 8 -classpath "$JAR" -d "$TMP/classes"
jar cf "$TMP/classes.jar" -C "$TMP/classes" .
"$BT/d8" --min-api 26 --lib "$JAR" --output "$TMP/dex" "$TMP/classes.jar"
"$BT/aapt2" compile --dir app/src/main/res -o "$TMP/resources.zip"
"$BT/aapt2" link -R "$TMP/resources.zip" -o "$TMP/base.apk" -I "$JAR" --manifest "$TMP/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 34 --debug-mode
(cd "$TMP/dex" && zip -q -0 "$TMP/base.apk" classes*.dex)
"$BT/zipalign" -f 4 "$TMP/base.apk" "$TMP/aligned.apk"
KEY="${DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}"
if [[ ! -f "$KEY" ]]; then
 mkdir -p "$(dirname "$KEY")"
 keytool -genkeypair -keystore "$KEY" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Android Debug,O=Android,C=US'
fi
"$BT/apksigner" sign --ks "$KEY" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out "$OUT/app-debug.apk" "$TMP/aligned.apk"
"$BT/apksigner" verify --verbose "$OUT/app-debug.apk"
"$BT/aapt2" dump badging "$OUT/app-debug.apk"
sha256sum "$OUT/app-debug.apk"
