# GlyphRelay ⌨️

**Type less. Say more. Type a short code and a space, and it becomes the word or short text you chose. In your other apps, with your own keyboard. Fully offline.**

[![License](https://img.shields.io/badge/License-GPL--3.0-blue)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%2010%2B-3DDC84)](#install)
[![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF)](docs/DEVELOPMENT.md)
[![Download](https://img.shields.io/badge/Download-APK-9DAFFF)](https://github.com/notoriouzz/GlyphRelay/releases/latest/download/GlyphRelay.apk)

---

## Features

- **Shortcuts in your other apps.** Type `mail1` and a space, and your full email address appears. A shortcut only works as a separate word, so `xmail1` does nothing.
- **Your own keyboard stays.** GlyphRelay is not a keyboard. It works next to the one you already use.
- **Groups, search and sorting.** Keep work and private apart, and change several rules at once.
- **Per app.** A rule works in all apps or only in apps you choose. You can also block apps where nothing may ever be replaced.
- **Date, time and week number.** `{date}` becomes today, `{date+1}` tomorrow. `{cursor}` sets where you continue typing.
- **Undo with backspace.** Press backspace right after a replacement and your shortcut comes back. You turn this on in the settings.
- **Quick switch.** Pause and resume everything from the quick settings.
- **Backups.** Save everything to one file, with a password if you like. Import and export as JSON or CSV, and export as plain text.
- **App lock.** Hide your rules behind your fingerprint or screen lock.
- **Light and dark theme**, five color choices, in **English and Dutch**.

The [user guide](USER_GUIDE.md) explains how everything works.

## Screenshots

| Rules | Edit a rule | Settings |
|---|---|---|
| ![Rules](fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Edit a rule](fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![Settings](fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) |

## Install

1. On your Android phone (Android 10 or newer), tap the **Download** badge above. You can also open the [latest release](https://github.com/notoriouzz/GlyphRelay/releases/latest) and download **GlyphRelay.apk**. While this repository is private, sign in to GitHub in your browser first. Otherwise you get a "404" page.
2. Open the file. Android may ask you to allow installing apps from this source. Google Play Protect may warn about an unknown app, because GlyphRelay doesn't come from the Play Store.
3. Open **GlyphRelay** and follow the introduction. It asks you to turn on **accessibility access**, because Android only lets an app replace text in other apps that way.
4. **Is the switch grey, or does Android say "Restricted setting"?** Open the phone's Settings → Apps → GlyphRelay, tap **⋮** at the top right and choose **Allow restricted settings**. Then try step 3 again. Android does this for apps from outside a store, and the menu item only appears after you have tried the switch once.
5. Type the example shortcut in the test field. It should change as soon as you type a space.

**Updating:** download the new `GlyphRelay.apk` and install it over the old one. Your rules stay.

### Coming from the test version 1.0.0-rc1?

Version 1.0.0 has its own signing key, so it can't be installed over the test version:

1. In the test version, make a backup (Settings → Make a backup).
2. Uninstall the test version.
3. Install GlyphRelay 1.0.0 and turn on accessibility access again.
4. Restore your backup (Settings → Import or restore a backup).

## Good to know

- A replacement is **one word or short text on one line**.
- Password fields are always skipped, and so are fields that say they are for a PIN, code or payment.
- Apps decide which fields can be changed, so GlyphRelay does not work in every field. **Android 13 or newer** supports the most apps, including Firefox.
- Tested on two Samsung phones with Android 17 and the HeliBoard keyboard. Android 10 to 12 and other keyboards have not been tested yet.
- Does nothing happen in one particular app? Try **Settings → Unrecognized fields**.

## Privacy

GlyphRelay has no account, no internet permission, no ads and no tracking. What you type is never stored. Your rules stay on your phone. Read the full [privacy statement](PRIVACY.md).

## Support

Enjoying the app? You can buy me a coffee on [Ko-fi](https://ko-fi.com/tartaruzz). Found a problem? Open an issue in this repository, with your phone, Android version, keyboard and the app where it happened. Leave out passwords and personal texts.

## For developers

The source code is in this repository. See [how to build, test and release](docs/DEVELOPMENT.md), the [design](docs/DESIGN.md), the [roadmap](docs/ROADMAP.md) and the [test plan with results](docs/TEST_PLAN.md).

## License

© 2026 Tartaruzz. GlyphRelay is free software under the [GNU General Public License v3.0](LICENSE). The open-source components it uses are listed in the [third-party notices](THIRD_PARTY_NOTICES.md).
