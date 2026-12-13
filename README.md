# GlyphRelay

**Type less. Say more.** GlyphRelay is a native Android text expander by Tartaruzz. It uses Android accessibility actions on eligible editable fields while you keep your current keyboard.

- Package `com.tartaruzz.glyphrelay`. Android 10 (API 29) and later.
- Current milestone `v1.0.0-rc1`, a release candidate that is not published. It has rules, groups, per-app scopes, dates and times, undo with backspace, a quick settings tile, backups, import and export, an app lock, themes, English and Dutch, and a manual. Expansion works with HeliBoard in native and Compose fields, Firefox and a Chromium-based browser on Android 13 or later. Older versions support fewer fields and are untested. See the [test plan](TEST_PLAN.md) and the [privacy statement](PRIVACY.md).
- Source license GPL-3.0-only. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Build

Use the Android SDK and Android Studio JDK. The Gradle wrapper pins the build version.

```powershell
.\gradlew.bat :app:assembleDebug :fixture:assembleDebug :app:testDebugUnitTest :app:lintDebug :fixture:lintDebug
```

The main APK is built at `app/build/outputs/apk/debug/app-debug.apk`. The separate test app is built at `fixture/build/outputs/apk/debug/fixture-debug.apk`. See [TEST_PLAN.md](TEST_PLAN.md) for installation, phone verification, and current evidence.

`bash tools/package.sh` copies the built APKs to `artifacts/` with their SHA-256.

### Release build

```powershell
.\gradlew.bat :app:assembleRelease
```

This gives an optimized, unsigned APK at `app/build/outputs/apk/release/app-release-unsigned.apk`. It needs JDK 17 or later and Android SDK platform 37.1, and no other tools or keys. The store texts and screenshots are in `fastlane/metadata/android`.

The owner signs it with a key that stays outside this folder and outside Git. Losing the key means that nobody can install updates over the old app.

```powershell
keytool -genkeypair -keystore <safe folder>\glyphrelay.jks -alias glyphrelay -keyalg RSA -keysize 4096 -validity 10000
apksigner sign --ks <safe folder>\glyphrelay.jks --out GlyphRelay-1.0.0.apk app\build\outputs\apk\release\app-release-unsigned.apk
```

A test build has another key, so Android does not install the signed app over it. Make a backup in the app, remove the test build, install the signed app and restore the backup.

### Release checklist

1. Raise `versionCode` and set `versionName` in `app/build.gradle`. Add `fastlane/metadata/android/<language>/changelogs/<versionCode>.txt`.
2. Run the build command above, the device tests and the checks in the [test plan](TEST_PLAN.md).
3. Update the changelog, test plan and roadmap.
4. The owner approves the release, signs the APK and keeps a copy of the key.
5. The owner makes the repository public and creates the GitHub release with the APK and its SHA-256. F-Droid needs the public repository and a version tag.

### Device tests

Run the device tests on an emulator only, because they replace all rules:

```bash
bash tools/emulator-tests.sh emulator-5554
```

English and Dutch texts come from one table. Edit `tools/strings.py` and run `python tools/strings.py`.

## Privacy and compatibility

Grant accessibility access only if you want to use automatic expansion. GlyphRelay processes text from the focused eligible field as needed for a rule match and replacement. It stores only the configurations you save. The app is designed for local-only operation without internet access, input history, telemetry, clipboard monitoring or automatic backups. You can turn expansion off in the app or revoke the service in Android Settings.

Field and keyboard implementations vary. Protected fields and fields that omit the required accessibility data or actions are skipped. The [design](DESIGN.md) documents how eligibility and cursor safety work.
