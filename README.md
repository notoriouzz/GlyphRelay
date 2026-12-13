# GlyphRelay

**Type less. Say more.** GlyphRelay is a native Android text expander by Tartaruzz. It uses Android accessibility actions on eligible editable fields while you keep your current keyboard.

- Package `com.tartaruzz.glyphrelay`. Android 10 (API 29) and later.
- Current milestone `v0.9.0`, a debug build with rules, groups, per-app scopes, dates and times, undo with backspace, a quick settings tile, backups, import and export, an app lock, themes, English and Dutch, and a manual. Expansion works with HeliBoard in native and Compose fields, Firefox and a Chromium-based browser on Android 13 or later. Older versions support fewer fields and are untested. See the [test plan](TEST_PLAN.md) and the [privacy statement](PRIVACY.md).
- Source license GPL-3.0-only. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Build

Use the Android SDK and Android Studio JDK. The Gradle wrapper pins the build version.

```powershell
.\gradlew.bat :app:assembleDebug :fixture:assembleDebug :app:testDebugUnitTest :app:lintDebug :fixture:lintDebug
```

The main APK is built at `app/build/outputs/apk/debug/app-debug.apk`. The separate test app is built at `fixture/build/outputs/apk/debug/fixture-debug.apk`. See [TEST_PLAN.md](TEST_PLAN.md) for installation, phone verification, and current evidence.

Run the device tests on an emulator only, because they replace all rules:

```bash
bash tools/emulator-tests.sh emulator-5554
```

English and Dutch texts come from one table. Edit `tools/strings.py` and run `python tools/strings.py`.

## Privacy and compatibility

Grant accessibility access only if you want to use automatic expansion. GlyphRelay processes text from the focused eligible field as needed for a rule match and replacement. It stores only the configurations you save. The app is designed for local-only operation without internet access, input history, telemetry, clipboard monitoring or automatic backups. You can turn expansion off in the app or revoke the service in Android Settings.

Field and keyboard implementations vary. Protected fields and fields that omit the required accessibility data or actions are skipped. The [design](DESIGN.md) documents how eligibility and cursor safety work.
