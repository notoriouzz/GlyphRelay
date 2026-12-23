# Test plan

## v0.1.0 acceptance matrix

Start in the dedicated GlyphRelay Fixture app. Use only its synthetic data or fresh synthetic browser fields. Keep HeliBoard selected and type through its visible keys. ADB-injected characters can diagnose the adapter but do not count as HeliBoard verification.

| Check | Expected result | Status |
| --- | --- | --- |
| Normal and email fields | `mail1` stays until a literal space. The space yields `mail1@hotmail.com` without trailing space. No form submits. | Pass on the physical Samsung with HeliBoard on-screen taps. |
| Surrounding text and cursor | In a multiline sample, type at the designated gap. The text on either side is identical and the cursor is immediately after the expansion. | Pass. The fixture checked the emoji prefix, newline, suffix and collapsed UTF-16 cursor. |
| Full boundary and recursion | `xmail1 ` stays unchanged. After expansion the app does not expand its own edit. | Pass. The longer word was left as typed and the existing expansion remained stable. Unit tests also cover action-generated edits. |
| Protected fields | Password and PIN fields never expand. | Password pass with the literal space. PIN input passed for `1234`. Its numeric keyboard offered no literal space, so PIN activation exclusion was verified by the input-type unit test. |
| Browser | Use a safe synthetic normal tab and private tab if available. Record compatibility and restrictions by browser. | Checked, with limits. Jelly 17 on Android WebView 158 expands plain and email fields and leaves the password unchanged. Its multiline field and all Firefox 162 fields stay as typed, in normal and private tabs. See browser results below. Both limits were solved in v0.9.0. |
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

## v0.9.0 results on 13 December 2026

APK `artifacts/GlyphRelay-0.9.0-debug.apk`, SHA-256 `1dd4f6d529022175637ff061fe0a532fbd4e4d9b6b815ce24156556b747a93a1`. These browser results replace the ones of v0.1.0.

| Browser on the Samsung, Android 17, HeliBoard | Plain | Email | Password | Multiline |
| --- | --- | --- | --- | --- |
| Firefox 162.0 normal | Expanded | Expanded | Unchanged, as required | Expanded |
| Firefox 162.0 private | Expanded | Expanded | Unchanged, as required | Expanded |
| Jelly 17, Android WebView 158 | Expanded | Expanded | Unchanged, as required | Expanded |

| Check | Where | Result |
| --- | --- | --- |
| 37 unit tests. New cases cover 50,000 random edits, recovery of overwritten keys, the smallest change for Firefox, web text fields and a missing text class. | PC | Pass |
| 17 device tests. The new one plans a replacement with 5,000 rules. | Emulator | Pass. Planning took 3 ms. |
| Eight shortcuts in a row with a fixed delay between keys, full text compared | Emulator | 10, 20 and 30 ms: 8 of 8 runs exact. 5 ms: 6 of 8. 0 ms: 5 of 8. Before the fix, letters also disappeared at 30 ms. |
| Native fixture with plain, email, password, PIN and cursor in the middle | Emulator | Pass |
| Compose fixture, Unrecognized fields off | Emulator | Plain, state and email expand. Hidden, visible and unlabeled passwords stay unchanged. |
| Settings search, Files search and the first name in Google Contacts, also as `Mail1` | Emulator | Expanded. Nothing was saved. |
| Process killed, phone restarted, battery saver, deep idle, restricted standby, screen off and rotation halfway a shortcut | Emulator | Expanded each time |
| Accessibility access revoked | Emulator | Nothing expands and the overview shows what to do. Works again after access returns. |
| Undo with backspace in native and Compose fields | Emulator | Pass |
| Names and size of every control in the overview, settings and editor | Emulator | Every control has a name and is at least 48 dp |
| 60 seconds idle with the service on | Both | 0 ms CPU time on the Samsung, 20 ms on the emulator |
| Update from v0.5.0 | Samsung | Service connected. `mail1 ` expanded in the native plain field. |
| Permissions and exported parts of the APK | PC | No internet permission. Only the start screen is open to other apps. The service and tile need system permissions. |

Known limits:

- Firefox sometimes describes a field as empty right after a switch between normal and private tabs. This happened on 5 of the 18 pages opened during these tests, all directly after such a switch. GlyphRelay then does nothing on that page. The next tab in the same mode worked.
- Firefox, and fields without a type, need Android 13. On Android 10 to 12 Firefox does not work, and Compose needs Unrecognized fields. No device or image with Android 10 to 12 was available, so those versions are untested.
- Undo with backspace does not work in Firefox. It was not checked in Chromium.
- A password that a web page shows as plain text is an ordinary text field for Android. GlyphRelay recognizes it only by its label.
- Android cannot always tell a pasted or dictated space from a typed one.
- With the cursor inside an existing word, HeliBoard can drop the first letter. This also happens with GlyphRelay turned off.
- Not tested: Chrome and Brave, because their first start asks to accept terms. Chromium private tabs, other keyboards, listening with TalkBack, and the fingerprint lock and tile on the Samsung.

## v1.0.0-rc1 results on 13 December 2026

`artifacts/GlyphRelay-1.0.0-rc1-unsigned.apk`, SHA-256 `33475ead763ddb399b81adea53f20b1ef0ca08034bfb11ef14a1015d80f03967`. The checks below used `GlyphRelay-1.0.0-rc1-test.apk`, SHA-256 `449557f8785998f01766f82449b1101097cc0bbd3070319b290bb9bc6ed39e40`. That is the same build, signed with the debug key of the development PC. It is also the `GlyphRelay.apk` of GitHub release `v1.0.0-rc1`.

| Check | Where | Result |
| --- | --- | --- |
| 37 unit tests, 17 device tests and lint | PC and emulator | Pass, 0 lint errors |
| Two clean release builds | PC | Identical files |
| Permissions and libraries of the release build | PC | No internet permission. Only AndroidX, Kotlin, Guava ListenableFuture, JetBrains annotations and JSpecify, all Apache-2.0. |
| Native and Compose fixtures, fast typing at 20 and 40 ms | Emulator | Pass, 8 of 8 runs exact |
| Update from v0.9.0, backup with password and opening it, manual, app lock with a throwaway PIN | Emulator | Pass |
| Firefox 162.0, one normal and two private pages, all four fields | Samsung | Expanded. Password unchanged. |
| Update from v0.9.0 and the native plain field | Samsung | Expanded |

The backup, manual and app lock checks ran on an earlier build of the same candidate. The only code change after the backup check was the scroll position in the settings. The limits of v0.9.0 still apply.

## v1.0.0 results on 20 December 2026

`artifacts/GlyphRelay-1.0.0.apk`, SHA-256 `1336275ca8cb938a3bfdfbb203e5ad1cafbb322e75cdc1e6916c56931d84f6bf`, signed with the owner's release key, certificate SHA-256 `9fbf58510f2fdfaea41239036fa243a660fd56505b18d87f5689a885e26e8a53`. The code is the same as v1.0.0-rc1. Only the version changed.

| Check | Where | Result |
| --- | --- | --- |
| 37 unit tests and lint | PC | Pass, 0 lint errors |
| Signature, version 1.0.0 (code 8), permissions | PC | Pass. No internet permission. |
| rc1 tested by the owner | Samsung Galaxy S25, Android 17, HeliBoard | Works, reported by the owner |
| Backup in rc1, remove rc1, install 1.0.0, restore the backup | Samsung Galaxy S22+ | Pass. The rule came back. |
| Fixture with synthetic input: plain, email, test password | Samsung Galaxy S22+ | Plain and email expanded. Password unchanged. |

The owner turned on accessibility access on the phone. The device tests on the emulator were not run again, because the code did not change.

## v1.0.1 results on 23 December 2026

`artifacts/GlyphRelay-1.0.1.apk`, SHA-256 `9c47cde4f306464398cd3bc37628ca55318bfbd5b5caf77c0035adadc6986991`, signed with the owner's release key, certificate SHA-256 `9fbf58510f2fdfaea41239036fa243a660fd56505b18d87f5689a885e26e8a53`. Apart from the signature it has the same content as `GlyphRelay-1.0.1-unsigned.apk`, SHA-256 `2d2e0c372654eabb3a7aad734eb59632f6ab2b6fccfe98078dd2a2c3d67f88e3`.

On the Samsung the shortcut `mail1` was typed on the screen keys of the standard Android keyboard (`com.android.inputmethod.latin`), with synthetic text only. The emulator has Android 17 and WebView 145, the Samsung Android 17 and WebView 158.

| Check | Where | Result |
| --- | --- | --- |
| 40 unit tests and lint | PC | Pass, 0 lint errors |
| 31 device tests, 9 of them with the real service in the test app | Emulator | Pass |
| Signature, version 1.0.1 (code 9), permissions | PC | Pass. No internet permission. |
| Update from v1.0.0 | Samsung Galaxy S22+ | The rule and the accessibility access stayed. The app shows Active. |
| Plain and email field, and the cursor between two lines with an emoji | Samsung Galaxy S22+ | Expanded, cursor behind the replacement |
| Four shortcuts in a row with a word typed on directly behind each, three times | Samsung Galaxy S22+ | 12 of 12 exact |
| Bold text and a mention in a native field, postal address field | Samsung Galaxy S22+ | Expanded, formatting stayed |
| Web editor in WebView 158, at the end of the line and typing on | Samsung Galaxy S22+ | Expanded, bold text stayed |
| Firefox: plain, email, multiline and a web editor | Samsung Galaxy S22+ | Expanded, bold text stayed |
| Password in the native, Compose and Firefox test pages | Samsung Galaxy S22+ | Unchanged, as required |
| Compose field | Samsung Galaxy S22+ | Expanded |
| Crash log and crashed services | Samsung Galaxy S22+ | None |
| Failed save, rules that cannot be opened, dragging twice, undo after two deletes, rotation and another screen | Emulator | Pass, part of the device tests |
| Six shortcuts in a row on the keys of Gboard and HeliBoard, at 60, 90 and 120 ms per key, three times each | Emulator, earlier build | 18 of 18 runs exact |
| Advanced Protection turned on | Emulator, earlier build | GlyphRelay stayed connected. Later Android versions may block it. |

The first signed build did nothing at the end of a web editor in WebView 158 and in a web editor in Firefox. Both were found on the Samsung, fixed and checked again there with the build above. The later changes also put a key back in the right place that was typed during a replacement, seen at 29 ms per key.

Known limits:

- Two keys within one replacement can change places. This was seen at 13 ms per key at the end of a field, and up to 53 ms in front of other text.
- Android 10 to 12 write the whole field, so formatting can disappear there. Those versions are still untested.
- Autocorrect of the keyboard can change a shortcut before GlyphRelay sees it.
- Undo with backspace was not checked in web editors. TalkBack, Brave, Chrome, the Samsung keyboard and SwiftKey were not tested.

## v1.1.0 results on 23 December 2026

Unsigned release build `artifacts/GlyphRelay-1.1.0-unsigned.apk`, SHA-256 `cef57329396a76fa5265c467414c91fc41e1c80e2d8ab085167782fb23018188`. The UI tests ran in the debug app `com.tartaruzz.glyphrelay.debug`, next to the released app, which kept its rule and its access. The debug app was removed afterwards.

| Check | Where | Result |
| --- | --- | --- |
| 44 unit tests and lint, with capitals at the start, in a sentence, with accents and for exact rules, and capitals further on in a shortcut (`bIjv`) | PC | Pass, 0 lint errors |
| 34 device tests for the screens, storage and files | Samsung Galaxy S22+, Android 17 | Pass |
| New installation has `mvg` switched on, and a deleted `mvg` stays away after a restart of the storage | Samsung Galaxy S22+ | Pass |
| Main screen in both themes, with a wide shortcut, a switched-off rule, letters at 200% and in landscape | Samsung Galaxy S22+ | Looked at on the screen, as designed |
| Introduction: the battery button shows the question of Android, Allow exempts the app, and the introduction goes on to the test field by itself | Samsung Galaxy S22+, debug app, accessibility access simulated | Pass |
| All 44 screens, menus and dialogs in Dutch, in both themes, with the service and replacements simulated | Samsung Galaxy S22+ | Photographed, and approved by the owner on 23 December 2026 |

A first signed build, SHA-256 `2f267de193542ec12c28dba7192f362210d470b838e664a11388e5b3697c787a`, was installed over v1.0.1 on the Galaxy S22+ and tested with its on-screen keyboard:

| Check | Result |
| --- | --- |
| Update from v1.0.1 | Pass. The rule and the access stayed, the app was Active, no `mvg` was added |
| Test field on the main screen and the test screen with check marks | Pass |
| `bijv` and `Bijv` in a plain field, a Compose field and a web editor | Pass, bold text stayed. In Compose at full tapping speed one of nine capitals was lost, not reproduced in six more tries |
| Password field in Compose | Not touched |
| `bIjv` in the test field, a Compose field and a web editor | Failed. The keyboard corrects it to `bijv` in the same edit as the space. Fixed in the final build |

The final signed build is `artifacts/GlyphRelay-1.1.0.apk`, SHA-256 `5c4753d107f7ed88a22b9c56085355c741ec492bb4c1b2bc741b04549ae2acf2`. It has the key of v1.0.1 and the contents of the unsigned build above. On the same phone:

| Check | Result |
| --- | --- |
| `bIjv`, `biJv` and `Bijv` in the test field on the main screen | Pass |
| `bIjv` and `Bijv` in a plain field, a Compose field and a web editor, `bijV` in Compose | Pass, bold text stayed |
| `bIjv` in a password field in Compose | Not touched |
| Rule and access after the update, crashes | Kept, no crashes. The test rule was removed afterwards |

The nine tests with the real service did not run, because they need an emulator. TalkBack, Gboard, the Samsung keyboard, SwiftKey, Firefox and Android 10 to 12 were not checked with this version.
