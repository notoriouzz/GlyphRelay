<div align="center">

<img src="docs/logo.svg" width="120" alt="GlyphRelay logo">

# GlyphRelay

**Type less. Say more. Type a short code and a space, and it becomes the word or short text you chose. In your other apps, with your own keyboard. Fully offline.**

[![License](https://img.shields.io/badge/License-GPL--3.0-blue)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%2010%2B-3DDC84)](#install)
[![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF)](docs/DEVELOPMENT.md)
[![Download](https://img.shields.io/badge/Download-APK-9DAFFF)](https://github.com/notoriouzz/GlyphRelay/releases/latest/download/GlyphRelay.apk)

</div>

---

## What it does

You choose a shortcut and the text it stands for. Type the shortcut and a space, and GlyphRelay replaces it.

| You type | You get |
|---|---|
| `mail1` | your full email address |
| `asap` | as soon as possible |
| `Asap` | As soon as possible |
| `date1` | today's date |

These are examples. You decide which shortcuts there are.

## Features

### Typing

- **Works in your other apps**, with the keyboard you already use. GlyphRelay is not a keyboard itself.
- **Only whole words count.** With `mail1` as shortcut, `xmail1` does nothing.
- **Capitals follow along.** Start the shortcut with a capital and the text starts with one too. A slip such as `aSap` still works. You can also make a rule match capitals exactly.
- **Date, time and week number.** `{date}` becomes today, `{date+1}` tomorrow and `{week}` the week number. You can choose your own format.
- **Cursor position.** `{cursor}` sets where you continue typing.
- **The space stays or goes**, as you choose for each rule.
- **Undo with backspace.** Press backspace right after a replacement and your shortcut comes back. You turn this on in the settings.
- **Formatting stays.** Bold text and mentions in the field are kept on Android 13 and newer.

### Your rules

- **As many shortcuts as you want**, each with up to 1000 characters of text and a note for yourself.
- **Groups, search and sorting.** Sort by name, by last change or in your own order.
- **Several at once.** Select rules to move, export, turn on or off, or delete them. Undo brings back what you deleted last.
- **Per app.** A rule works in all apps or only in apps you choose. You can also block apps where nothing may ever be replaced.
- **Try it in the app.** The main screen has a test field, and a test screen shows a check mark next to each shortcut that worked.

### Control and safety

- **Set up step by step.** One button guides you through access and battery.
- **Pause everything** with the switch on the main screen or a tile in the quick settings.
- **Backups.** Save rules, groups and settings to one file, with a password if you like.
- **Import and export.** JSON and CSV both ways, and export as plain text. The import first shows what will change.
- **App lock.** Hide your rules behind your fingerprint, face or screen lock.
- **Passwords are left alone.** Password fields are skipped, and so are fields that say they are for a PIN, code or payment.

### Look and language

- **Light and dark theme** with five color choices, one of them from your wallpaper.
- **English and Dutch**, with a manual inside the app.

The [user guide](USER_GUIDE.md) explains how everything works.

## Screenshots

| Rules | Edit a rule | Settings |
|---|---|---|
| ![Rules](fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Edit a rule](fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![Settings](fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) |

## Install

1. On your Android phone (Android 10 or newer), tap the **Download** badge above. You can also open the [latest release](https://github.com/notoriouzz/GlyphRelay/releases/latest) and download **GlyphRelay.apk**.
2. Open the file. Android may ask you to allow installing apps from this source. Google Play Protect may warn about an unknown app, because GlyphRelay doesn't come from the Play Store.
3. Open **GlyphRelay** and follow the introduction. It asks you to turn on **accessibility access**, because Android only lets an app replace text in other apps that way.
4. **Is the switch grey, or does Android say "Restricted setting"?** Open the phone's Settings → Apps → GlyphRelay, tap **⋮** at the top right and choose **Allow restricted settings**. Then try step 3 again. Android does this for apps from outside a store, and the menu item only appears after you have tried the switch once.
5. Go back to GlyphRelay and tap **Allow unrestricted battery**, or skip this step. It keeps the phone from stopping GlyphRelay in the background.
6. Type `mvg` and a space in the test field. It becomes "Met vriendelijke groet", Dutch for "Kind regards". You can change or delete this first rule.

**Updating:** download the new `GlyphRelay.apk` and install it over the old one. Your rules stay.

## Good to know

- A replacement is **one word or short text on one line**.
- Apps decide which fields can be changed, so GlyphRelay does not work in every field. **Android 13 or newer** supports the most apps, including Firefox.
- Tested on two Samsung phones with Android 17, with HeliBoard and the standard Android keyboard. Gboard was tested on an Android 17 emulator. Android 10 to 12 and other keyboards, such as the Samsung keyboard and SwiftKey, have not been tested yet.
- Does nothing happen in one particular app? Try **Settings → Unrecognized fields**.

## Privacy

GlyphRelay has no account, no internet permission, no ads and no tracking. What you type is never stored. Your rules stay on your phone. Read the full [privacy statement](PRIVACY.md).

## Support

Enjoying the app? You can buy me a coffee on Ko-fi:

[![Support me on Ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/tartaruzz)

Found a problem? Open an issue in this repository, with your phone, Android version, keyboard and the app where it happened. Leave out passwords and personal texts.

## For developers

The source code is in this repository. See [how to build, test and release](docs/DEVELOPMENT.md), the [design](docs/DESIGN.md), the [roadmap](docs/ROADMAP.md) and the [test plan with results](docs/TEST_PLAN.md).

## License

© 2026 Tartaruzz. GlyphRelay is free software under the [GNU General Public License v3.0](LICENSE). The open-source components it uses are listed in the [third-party notices](THIRD_PARTY_NOTICES.md).
