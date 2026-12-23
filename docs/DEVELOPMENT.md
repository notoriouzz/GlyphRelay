# Development

Package `com.tartaruzz.glyphrelay`, Android 10 (API 29) and later. The current version is v1.1.0. See the [roadmap](ROADMAP.md), the [design](DESIGN.md) and the [test plan](TEST_PLAN.md).

Run all commands from the project root.

## Build

Use the Android SDK and Android Studio JDK. The Gradle wrapper pins the build version.

```powershell
.\gradlew.bat :app:assembleDebug :fixture:assembleDebug :app:testDebugUnitTest :app:lintDebug :fixture:lintDebug
```

The main APK is built at `app/build/outputs/apk/debug/app-debug.apk`. The separate test app is built at `fixture/build/outputs/apk/debug/fixture-debug.apk`. The [test plan](TEST_PLAN.md) has the installation, phone verification and current evidence.

`bash tools/package.sh` copies the built APKs to `artifacts/` with their SHA-256.

English and Dutch texts come from one table. Edit `tools/strings.py` and run `python tools/strings.py`.

## Device tests

The debug build is an app of its own, `com.tartaruzz.glyphrelay.debug`, so its rules are separate from the released app. The UI and storage tests also run on a phone. Install the debug app and its test APK there and name the classes:

```bash
adb -s <serial> shell am instrument -w -e class com.tartaruzz.glyphrelay.RulesUiTest com.tartaruzz.glyphrelay.debug.test/androidx.test.runner.AndroidJUnitRunner
```

`ExpansionServiceTest` runs on an emulator only, because it changes the accessibility settings and the keyboard. It runs the real service in the test app and types with a small keyboard that the test app brings along:

```bash
bash tools/emulator-tests.sh emulator-5554
```

## Release build

```powershell
.\gradlew.bat :app:assembleRelease
```

This gives an optimized, unsigned APK at `app/build/outputs/apk/release/app-release-unsigned.apk`. It needs JDK 17 or later and Android SDK platform 37.1, and no other tools or keys. The store texts and screenshots are in `fastlane/metadata/android`.

The owner signs it with a key that stays outside this folder and outside Git. Losing the key means that nobody can install updates over the old app.

```powershell
powershell -ExecutionPolicy Bypass -File tools\sign-release.ps1
```

The script keeps the key in `%USERPROFILE%\appkeys\GlyphRelay\glyphrelay.jks` and makes it the first time. It writes `artifacts\GlyphRelay-<version>.apk`. Keep a copy of the key and its password somewhere safe outside this PC.

Test versions on GitHub are the same release build, signed with the debug key of the development PC. Android does not install an APK with another key over them. Make a backup in the app, remove the test version, install the signed app and restore the backup.

## Release checklist

1. Raise `versionCode` and set `versionName` in `app/build.gradle`. Add `fastlane/metadata/android/<language>/changelogs/<versionCode>.txt`.
2. Run the build command above, the device tests and the checks in the [test plan](TEST_PLAN.md).
3. Update the changelog, test plan, roadmap and the version in the [README](../README.md).
4. The owner approves the release, signs the APK and keeps a copy of the key.
5. Create a GitHub release with a version tag. Name the APK `GlyphRelay.apk`, because the download link in the README depends on that name. Put the SHA-256 in the release notes.
6. For the public 1.0.0, the owner makes the repository public. First decide about the phone serial in the test plan and the local path in the specification: they are also in the Git history. F-Droid needs that and the version tag.
7. Before spreading the app widely, look at Google's [developer verification](https://support.google.com/android-developer-console/answer/16561738?hl=en). Certified Android phones will ask for it for apps from outside the Play Store too.
8. Before publishing on Google Play, check the [rules for the battery request](https://developer.android.com/training/monitoring-device-state/doze-standby). Google allows `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` only for some kinds of apps. Without it, open the battery list of Android instead, as the settings screen does.
