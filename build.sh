#!/usr/bin/env bash
# Standalone local test build. The signing key exists only for this run.
set -euo pipefail
cd "$(dirname "$0")"
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
bt="$sdk/build-tools/${BUILD_TOOLS:-36.1.0}"
android="$sdk/platforms/android-36/android.jar"
if [[ ! -f "$android" || ! -x "$bt/aapt2" ]]; then
  echo "Set ANDROID_HOME and install SDK Platform 36 and Build Tools ${BUILD_TOOLS:-36.1.0}." >&2
  exit 1
fi
work="$(mktemp -d "${TMPDIR:-/tmp}/quiet-volume.XXXXXXXX")"
trap 'rm -rf "$work"' EXIT
src=app/src/main
mkdir -p "$work"/{java,classes,dex,test} build

javac --release 17 -d "$work/test" "$src/java/cn/quiet/volume/Gain.java" tests/GainTest.java
java -cp "$work/test" cn.quiet.volume.GainTest

"$bt/aapt2" compile --dir "$src/res" -o "$work/res.zip"
sed 's/<manifest /<manifest package="cn.quiet.volume" /' "$src/AndroidManifest.xml" > "$work/AndroidManifest.xml"
"$bt/aapt2" link -I "$android" --manifest "$work/AndroidManifest.xml" \
  --min-sdk-version 35 --target-sdk-version 36 --version-code 2 --version-name 1.1 \
  --java "$work/java" -o "$work/base.apk" "$work/res.zip"
javac --release 17 -encoding UTF-8 -classpath "$android" -d "$work/classes" \
  "$work/java/cn/quiet/volume/R.java" "$src"/java/cn/quiet/volume/*.java
"$bt/d8" --lib "$android" --min-api 35 --output "$work/dex" "$work"/classes/cn/quiet/volume/*.class
zip -q -j "$work/base.apk" "$work/dex/classes.dex"
"$bt/zipalign" -f 4 "$work/base.apk" "$work/aligned.apk"

export QUIET_TEMP_PASS="$(openssl rand -hex 24)"
keytool -genkeypair -alias test -keyalg RSA -keysize 2048 -validity 3650 \
  -keystore "$work/test.p12" -storetype PKCS12 -storepass:env QUIET_TEMP_PASS \
  -dname 'CN=Quiet Volume Local Test'
apk=build/Quiet-Volume-test.apk
"$bt/apksigner" sign --ks "$work/test.p12" --ks-pass env:QUIET_TEMP_PASS \
  --out "$apk" "$work/aligned.apk"
"$bt/apksigner" verify "$apk"
echo "Local test APK ready at $apk"
