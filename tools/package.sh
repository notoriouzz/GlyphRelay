#!/usr/bin/env bash
# Copies the built APKs to artifacts/ with their version, and records SHA-256, signature and permissions.
set -euo pipefail
cd "$(dirname "$0")/.."
version=$(sed -n "s/.*versionName '\(.*\)'.*/\1/p" app/build.gradle)
tools=$(ls -d "${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}"/build-tools/* | tail -1)
mkdir -p artifacts
apk=artifacts/GlyphRelay-$version-debug.apk
cp app/build/outputs/apk/debug/app-debug.apk "$apk"
cp fixture/build/outputs/apk/debug/fixture-debug.apk "artifacts/GlyphRelay-Fixture-$version-debug.apk"
# The release build is unsigned. The owner signs it, see docs/DEVELOPMENT.md. The "-test" copy has the debug key, for testing only.
release=app/build/outputs/apk/release/app-release-unsigned.apk
if [[ -f $release ]]; then
  cp "$release" "artifacts/GlyphRelay-$version-unsigned.apk"
  "$JAVA_HOME/bin/java" -jar "$tools/lib/apksigner.jar" sign --ks "${USERPROFILE:-$HOME}/.android/debug.keystore" --ks-pass pass:android \
    --out "artifacts/GlyphRelay-$version-test.apk" "$release"
  rm -f "artifacts/GlyphRelay-$version-test.apk.idsig"
fi
(cd artifacts && sha256sum GlyphRelay*-"$version"-*.apk | tee "v$version-SHA256SUMS.txt")
"$JAVA_HOME/bin/java" -jar "$tools/lib/apksigner.jar" verify "$apk" && echo "signature ok"
"$tools/aapt2" dump permissions "$apk"
