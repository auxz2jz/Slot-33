#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?Set ANDROID_JAR to SDK platform android.jar}"
: "${BUILD_TOOLS:?Set BUILD_TOOLS to Android SDK build-tools directory}"
: "${KEYSTORE:?Set KEYSTORE to private local signing keystore}"
rm -rf build/classes build/dex build/classes.jar
mkdir -p build/classes build/dex
"$BUILD_TOOLS/aapt2" compile --dir res -o build/resources.zip
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest AndroidManifest.xml -o build/base.apk build/resources.zip
if command -v javac >/dev/null; then
 javac --release 8 -encoding UTF-8 -cp "$ANDROID_JAR" -d build/classes $(find src -name '*.java')
else
 : "${ECJ_JAR:?Set ECJ_JAR when javac is absent}"
 java -jar "$ECJ_JAR" -1.8 -proc:none -encoding UTF-8 -bootclasspath "$ANDROID_JAR:$BUILD_TOOLS/core-lambda-stubs.jar" -d build/classes $(find src -name '*.java')
fi
(cd build/classes && zip -q -r ../classes.jar .)
"$BUILD_TOOLS/d8" --min-api 26 --lib "$ANDROID_JAR" --output build/dex build/classes.jar
(cd build/dex && zip -q ../base.apk classes.dex)
"$BUILD_TOOLS/zipalign" -f 4 build/base.apk build/aligned.apk
"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-key-alias printerlab --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEYSTORE_PASSWORD --out build/Printer-Lab-v0.3.13.apk build/aligned.apk
"$BUILD_TOOLS/apksigner" verify --verbose build/Printer-Lab-v0.3.13.apk
