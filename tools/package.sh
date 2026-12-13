#!/usr/bin/env bash
# Copies the built debug APKs to artifacts/ with their version, and records SHA-256, signature and permissions.
set -euo pipefail
cd "$(dirname "$0")/.."
version=$(sed -n "s/.*versionName '\(.*\)'.*/\1/p" app/build.gradle)
tools=$(ls -d "${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}"/build-tools/* | tail -1)
mkdir -p artifacts
apk=artifacts/GlyphRelay-$version-debug.apk
cp app/build/outputs/apk/debug/app-debug.apk "$apk"
cp fixture/build/outputs/apk/debug/fixture-debug.apk "artifacts/GlyphRelay-Fixture-$version-debug.apk"
(cd artifacts && sha256sum GlyphRelay*-"$version"-debug.apk | tee "v$version-SHA256SUMS.txt")
"$JAVA_HOME/bin/java" -jar "$tools/lib/apksigner.jar" verify "$apk" && echo "signature ok"
"$tools/aapt2" dump permissions "$apk"
