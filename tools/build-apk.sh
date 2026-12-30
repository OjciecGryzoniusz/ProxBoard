#!/usr/bin/env bash
# Offline build using only JDK 17+ and Android SDK 35.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="$ANDROID_HOME"
bt="$sdk/build-tools/35.0.0"
api="$sdk/platforms/android-35/android.jar"
out="$PWD/build/local"
src="$PWD/app/src/main"
version=$(sed -n "s/^[ ]*versionName '\([^']*\)'$/\1/p" app/build.gradle)
code=$(sed -n "s/^[ ]*versionCode \([0-9]*\)$/\1/p" app/build.gradle)
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && "$code" =~ ^[0-9]+$ ]]
apk="$out/ProxBoard-$version.apk"
mkdir -p "$out"
work=$(mktemp -d "$out/build.XXXXXX")
trap 'rm -rf "$work"' EXIT
cd "$work"
mkdir gen classes
sed 's/<manifest /<manifest package="space.calisil.proxboard" /' "$src/AndroidManifest.xml" > AndroidManifest.xml
"$bt/aapt2" compile --dir "$src/res" -o res.zip
"$bt/aapt2" link -I "$api" --manifest AndroidManifest.xml -o base.apk --java gen \
    --min-sdk-version 26 --target-sdk-version 35 --version-code "$code" --version-name "$version" res.zip
find "$src/java" gen -name '*.java' > sources.txt
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -encoding UTF-8 \
    -bootclasspath "$api:$bt/core-lambda-stubs.jar" -d classes @sources.txt
(cd classes && zip -qr ../bytecode.jar .)
"$bt/d8" --min-api 26 --lib "$api" --output . bytecode.jar
zip -q base.apk classes.dex
"$bt/zipalign" -f -p 4 base.apk aligned.apk
if [[ -n "${PROXBOARD_KEYSTORE:-}" ]]; then
    key="$PROXBOARD_KEYSTORE"
    [[ "$key" = /* && -f "$key" && -n "${PROXBOARD_PASSWORD:-}" ]] || {
        echo "Expected absolute PROXBOARD_KEYSTORE path and PROXBOARD_PASSWORD" >&2
        exit 1
    }
    pass=env:PROXBOARD_PASSWORD
else
    mkdir -p "$HOME/.android"
    key="$HOME/.android/proxboard-test.keystore"
    if [ ! -f "$key" ]; then
        (umask 077; keytool -genkeypair -keystore "$key" -alias androiddebugkey -keyalg RSA \
            -keysize 3072 -validity 3650 -storepass android -keypass android \
            -dname "CN=ProxBoard Test,O=Android,C=PL")
    fi
    pass=pass:android
fi
"$bt/apksigner" sign --ks "$key" --ks-pass "$pass" --out "$apk" aligned.apk
"$bt/apksigner" verify --verbose --print-certs "$apk"
