# Test plan

## v0.1.0 acceptance matrix

Start in the dedicated GlyphRelay Fixture app. Use only its synthetic data or fresh synthetic browser fields. Keep HeliBoard selected and type through its visible keys. ADB-injected characters can diagnose the adapter but do not count as HeliBoard verification.

| Check | Expected result | Status |
| --- | --- | --- |
| Normal and email fields | `mail1` stays until a literal space. The space yields `mail1@hotmail.com` without trailing space. No form submits. | Pass on the physical Samsung with HeliBoard on-screen taps. |
| Surrounding text and cursor | In a multiline sample, type at the designated gap. The text on either side is identical and the cursor is immediately after the expansion. | Pass. The fixture checked the emoji prefix, newline, suffix and collapsed UTF-16 cursor. |
| Full boundary and recursion | `xmail1 ` stays unchanged. After expansion the app does not expand its own edit. | Pass. The longer word was left as typed and the existing expansion remained stable. Unit tests also cover action-generated edits. |
| Protected fields | Password and PIN fields never expand. | Password pass with the literal space. PIN input passed for `1234`. Its numeric keyboard offered no literal space, so PIN activation exclusion was verified by the input-type unit test. |
| Browser | Use a safe synthetic normal tab and private tab if available. Record compatibility and restrictions by browser. | Checked, with limits. Jelly 17 on Android WebView 158 expands plain and email fields and leaves the password unchanged. Its multiline field and all Firefox 162 fields stay as typed, in normal and private tabs. See browser results below. |
| Permission and APK checks | Disabled service does not expand. Inspect both APKs for network permission, then check AndroidRuntime for crashes. | Pass. With the in-app switch off, `mail1 ` stayed as typed in native and web fields. Switching it on again restored expansion, also in a web page that was already open. No internet permission and no crashes. |

## Build and installation

```powershell
.\gradlew.bat :app:assembleDebug :fixture:assembleDebug :app:testDebugUnitTest :app:lintDebug :fixture:lintDebug
adb devices -l
adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <serial> install -r fixture/build/outputs/apk/debug/fixture-debug.apk
adb -s <serial> shell am start -n com.tartaruzz.glyphrelay/.MainActivity
adb -s <serial> shell am start -n com.tartaruzz.glyphrelay.fixture/.FixtureActivity
adb -s <serial> logcat -d -s AndroidRuntime
```

Enable GlyphRelay through Android's accessibility settings with the owner's explicit interaction. Leave existing phone settings, apps, keyboard and data intact.

## Evidence

- Physical target `R3CT50YBMPA` is a Samsung SM-S906B on Android 17/API 37. HeliBoard (`helium314.keyboard/.latin.LatinIME`) stayed active throughout the device checks.
- Emulator inventory contains `Medium_Phone_API_37.0`. Android 10/API 29 coverage will be tracked separately.
- Release checklist: record unit, lint and device evidence, APK version and SHA-256, verify dependency licenses and APK permissions, confirm the local phase commit, then request approval for distribution.

## Candidate verification on 13 December 2026

- Built with Android Studio JDK 25.0.4, Gradle wrapper 9.6.0, AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00 and Activity Compose 1.13.0. The main app uses compile SDK 37.1 for Compose. Both APKs support API 29 and target 37.
- Ran `.\gradlew.bat --offline :app:assembleDebug :fixture:assembleDebug :app:testDebugUnitTest :app:lintDebug :fixture:lintDebug --console=plain`. Nine unit tests passed and both lint tasks completed with warnings and no errors. Launcher artwork is scheduled for v0.3.0.
- Verified both debug signatures with `apksigner verify` and inspected both packaged manifests with `aapt2 dump permissions`. Both APKs disable automatic backup and exclude app data from device transfer. No internet permission was present.
- After the owner enabled accessibility access in Android Settings, typed through HeliBoard’s visible keys in the installed fixture. The fixture recorded `normal=PASS email=PASS password=PASS pin=EMPTY multiline=PASS` before the PIN check and `pin=PASS` after the numeric check. The fixture emits assertion outcomes only.
- The first candidate (SHA-256 `cd56d62c…`) did not expand in Firefox or Jelly. The browser results below describe the cause and the fix.

## Browser results on 13 December 2026

The final v0.1.0 APK (SHA-256 `de9c67c3…`) was installed on the Samsung. All checks used HeliBoard's visible keys. The native fixture recorded `normal=PASS email=PASS password=PASS pin=PASS multiline=PASS` with this APK.

| Browser | Plain | Email | Password | Multiline |
| --- | --- | --- | --- | --- |
| Jelly 17, WebView 158.0.8127.92 | Expanded | Expanded | Unchanged, as required | Not supported |
| Firefox 162.0 normal | Not supported | Not supported | Not tested | Not tested |
| Firefox 162.0 private | Not supported | Not supported | Not tested | Not tested |

The Firefox email checks ran on the first candidate. The final APK repeated the plain field in both tab types.

A temporary build logged event and node metadata without any text. It was never committed and has been replaced on the phone.

- Chromium sent no text events at all until a service requested a node. The service now also receives `typeViewFocused` and requests the focused node once, without reading it. This fixed Jelly from a cold start.
- Chromium reports input type 0 for a `<textarea>`. GlyphRelay rejects unknown input types by design, and a unit test covers this.
- Firefox exposes the focused field and its text events, but reports selection `-1..-1` and does not advertise `ACTION_SET_TEXT`. GlyphRelay requires both before it edits a field. [GeckoView](https://searchfox.org/firefox-main/source/mobile/android/geckoview/src/main/java/org/mozilla/geckoview/SessionAccessibility.java) does handle the action when it is sent, so support would mean relaxing those two checks.
- Brave is installed but has never been set up. Its first-run prompts need the owner's choices, so it was left untested. Chromium incognito is also untested.

## Browser fixture

Serve only the synthetic HTML on PC loopback, then forward that port over USB ADB. Open `http://127.0.0.1:8765/` in a fresh normal or private tab. Keep browser testing limited to the fixture.

```powershell
python -m http.server 8765 --bind 127.0.0.1 --directory fixture/browser
adb -s <serial> reverse --no-rebind tcp:8765 tcp:8765
# The page reports outcome names (EXPANDED, UNCHANGED, OTHER) in this server log. Private tabs block screenshots.
# A capitalized `Mail1` from automatic capitalization is logged as OTHER. OTHER also appears during slow typing.
# Run this after the test to remove the test tunnel, then stop the Python process.
adb -s <serial> reverse --remove tcp:8765
```

The test tunnel and server were stopped on 13 December 2026. The v0.1.0 gate passed with the browser limits listed above. APKs, hashes and test notes are in `artifacts/`.

## v0.2.0 results on 13 December 2026

APK `artifacts/GlyphRelay-0.2.0-debug.apk`, SHA-256 `71063927de230bd6a0edced04501387cc896adefe92e2bc98d1c21ba58b0d248`. The emulator is `Medium_Phone_API_37.0` with the same HeliBoard APK as the phone. Accessibility access on the emulator was enabled over ADB. On the phone it stayed as the owner had set it.

| Check | Where | Result |
| --- | --- | --- |
| 18 unit tests, both lint tasks | PC | Pass. Lint reports warnings only. |
| 8 device tests: persistence, rollback, v0.1.0 migration, create, edit, rotation, conflict, discard, delete and undo, groups, bulk move, search, duplicate | Emulator | Pass with `tools/emulator-tests.sh`. |
| Native fixture with HeliBoard keys | Emulator | `normal=PASS email=PASS password=PASS pin=PASS multiline=PASS` |
| Disabled rule stays as typed, enabled rule next to it expands | Emulator | Pass |
| Rule limited to one app | Emulator | Expanded in the chosen app. Stayed as typed in Android Settings, where a global rule did expand. |
| Drag to reorder | Emulator | Pass. The order was kept. |
| Update from v0.1.0 | Samsung | The rule and switch were kept and the service reconnected by itself. `mail1 ` expanded with HeliBoard in the plain fixture field. |

The `uiautomator dump` command briefly disconnects accessibility services. Wait for the reconnect before typing in a test.

## v0.3.0 results on 13 December 2026

APK `artifacts/GlyphRelay-0.3.0-debug.apk`, SHA-256 `5d382881f46e547ff922a523412b1693313345065369e06e0284cde7cb75c2aa`.

| Check | Where | Result |
| --- | --- | --- |
| 19 unit tests, including contrast of at least 4.5:1 for 13 color pairs in every accent, light and dark | PC | Pass |
| 11 device tests, including language change, theme, new-rule default, manual, introduction and returning to the chosen group | Emulator | Pass |
| Introduction test field with HeliBoard | Emulator | `demo1 ` became `demo1@example.com`. This field is the only one in the app that may expand. |
| Compose fields, setting off | Emulator | Nothing expands in any field. |
| Compose fields, setting on | Emulator | Both plain fields and the email field expand. The hidden password and the visible field labeled Password stay as typed. A visible secret without a recognizable label does expand. The setting explains this limit. |
| Text at 200%, landscape, dark and light, Dutch and English | Emulator | Checked by eye. Nothing overlaps or gets cut off in the overview. |
| Update from v0.2.0 | Samsung | Rule kept, service connected, introduction shown in Dutch and dark. `mail1 ` expanded in the native plain field. |

Start the Compose fields with `adb shell am start -n com.tartaruzz.glyphrelay.fixture/.ComposeFixtureActivity`.

The wallpaper color, a TalkBack session and the themed icon on a home screen were not checked.

## v0.4.0 results on 13 December 2026

APK `artifacts/GlyphRelay-0.4.0-debug.apk`, SHA-256 `fb800a1f51bb6d83380f618813c4c67cc5e544ee9f5ae2cc2a5b3fae2e1da902`.

| Check | Where | Result |
| --- | --- | --- |
| 24 unit tests. New cases cover year and leap day rollover, ISO week 53, a clock change, Dutch and English names, escaping, invalid formats and the cursor position. | PC | Pass |
| 12 device tests, including the insert button, the preview and a broken code that cannot be saved | Emulator | Pass |
| `{date} om {time}`, `{date+1:EEEE d MMMM}`, `Beste {cursor}, bedankt` and `{{date}` with HeliBoard | Emulator | Correct text and cursor position. `{{date}` stays `{date}`. |
| Backspace as the first key after a replacement | Emulator | The shortcut and its space come back, also after `{cursor}`. Typing continues normally. |
| Another key first, 11 seconds later, or after visiting another field | Emulator | Backspace deletes one character, as usual. |
| Tile on, off and without accessibility access | Emulator | Same state as the overview. Typing follows it at once. Without access it opens the app and changes nothing. |
| Update from v0.3.0 | Samsung | Service connected. `mail1 ` expanded in the native plain field. |

Undo keeps the field text in memory for at most ten seconds and never writes it to storage. Undo was not checked in browsers. The tile was not checked on the Samsung.

## v0.5.0 results on 13 December 2026

APK `artifacts/GlyphRelay-0.5.0-debug.apk`, SHA-256 `f62f5c7d73ff96723d0bc02c76b5e11d08f98f2ad9715f61ff589c58b86b45fc`.

| Check | Where | Result |
| --- | --- | --- |
| 33 unit tests. New cases cover CSV round trips, spreadsheet formulas, broken CSV with line number, skip and replace, duplicates inside a file, restore, and a backup with a wrong password or any damaged part. | PC | Pass |
| 16 device tests. New cases cover export and import of every format, a password backup, 11 hostile or broken files and unknown settings. No failed import changed a rule. | Emulator | Pass |
| Backup with password through the Android file picker, then restore with a wrong and the right password | Emulator | Wrong password gives a message and changes nothing. The right one restores all 9 rules after a second confirmation. |
| CSV export of one group | Emulator | Only that group, readable as UTF-8 |
| App lock with a throwaway PIN on the emulator | Emulator | Asks at start and at every return, also after the file picker. Cancel keeps it locked. Rotation keeps it open. Unsaved edits survive. Shortcuts keep working in other apps. Turns itself off when the phone has no screen lock. |
| Delete all data | Emulator | App storage is empty, accessibility access is off and exported files remain. |
| Update from v0.4.0 | Samsung | Service connected. `mail1 ` expanded in the native plain field. |

The app lock was not tried with a fingerprint or on the Samsung, because that needs the owner. A failed write halfway through a database save is covered by the v0.2.0 rollback test.
