# Changelog

## v1.1.0 new look, a test field and capitals

- New look: a shortcut is a key, and the chevron of the logo points to the text it becomes. The grey bars and column titles are gone, and search and sort are behind one icon.
- The main screen has a field to try a shortcut right away.
- Start a shortcut with a capital and the text starts with one too: `asap` gives "as soon as possible" and `Asap` gives "As soon as possible". Rules that match capitals exactly keep their text as saved.
- A shortcut also works when the keyboard corrects its capitals together with the space, such as `bIjv` to `bijv`.
- A new installation starts with the shortcut `mvg` for "Met vriendelijke groet". It does not come back after you delete it, and an update does not add it.
- The introduction shows one step at a time, and its main button always does the next one: allow access, allow unrestricted battery with one tap, and try a shortcut. The battery step can be skipped.
- The app now has the `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission, only to show that question of Android. It still has no internet permission.
- An empty list offers examples for an email address, an address and the date.
- A test screen lists all your shortcuts, and a check mark shows which ones worked. You open it with the arrow in the test field, after saving a new rule and under the three dots. Rules for chosen apps work there too.
- A long replacement wraps in the editor, up to five lines at a time.
- A new rule opens the keyboard right away. The keyboard no longer corrects a shortcut and has a Next key.
- Save always responds, says what is missing and goes to that field.
- The main screen only shows the switch when it decides something. Without access it shows what is needed.
- In the settings, an arrow to the right opens another screen. Delete all data is red.
- The debug build is an app of its own, so tests on a phone never touch the rules of the released app.

## v1.0.1 fast typing, formatting and fixes

- Shortcuts keep up when you type on quickly, and letters no longer disappear or move. Tested with Gboard and HeliBoard.
- Bold text, mentions and other formatting in the field now stay. This needs Android 13 or later.
- Shortcuts now also work in address fields, in front of an existing space in Jetpack Compose apps, and at the end of a web editor, also in Firefox.
- Fixed dragging the same rule a second time.
- Undo after deleting now always brings back what you deleted last. It also stays after rotating the phone or opening another screen.
- When a change cannot be saved, the app says so and keeps your text. When the rules cannot be opened, the app no longer crashes and lets you try again.
- The import preview now counts every rule that will be replaced.
- The manual explains Advanced Protection and formatting on Android 10 to 12.

## v1.0.0 first stable release

- The same app as 1.0.0-rc1, now signed with its own release key.
- The README and the user guide are written for users.

## v1.0.0-rc1 release candidate

- The release build is optimized: about 3 MB in place of 34 MB.
- The settings keep their scroll position when you return from the manual or the app picker.
- Added store texts and screenshots for F-Droid in English and Dutch.
- Added release instructions and a checklist, now in the [development guide](docs/DEVELOPMENT.md).
- Rewrote the README for users and added a [user guide](USER_GUIDE.md).

## v0.9.0 more apps and broad tests

- Shortcuts now work in Firefox, in normal and private tabs. This needs Android 13 or later.
- Shortcuts now work in Jetpack Compose apps and in large text boxes of Chromium-based browsers without turning on Unrecognized fields. This needs Android 13 or later. A visible password in a Compose app is now recognized there and stays unchanged.
- Shortcuts now work in the name fields of Google Contacts.
- Fixed lost letters when you type on very quickly after a shortcut.
- Updated the help and privacy texts for these changes.

## v0.5.0 privacy, backups and import

- Added a backup of all rules, groups and settings in one file, with an optional password.
- Added export of all rules, one group or a selection as JSON, CSV or text.
- Added import of JSON, CSV and backups. It first shows what will change. You can keep your own rules, replace them, or restore everything.
- Added an optional app lock that uses the fingerprint or screen lock of the phone.
- Added Delete all data, with a confirmation.
- Added a [privacy statement](PRIVACY.md).
- The app now has the `USE_BIOMETRIC` permission for the app lock. It still has no internet permission.

## v0.4.0 dates, undo and quick switch

- Replacements can contain the date, the time, the week number and a cursor position. The editor has a button for each and shows the result while you type.
- Settings choose the date and time format. `{date+1:d MMMM}` sets an offset and a format for one rule.
- Backspace directly after a replacement can bring the shortcut back. This setting is off by default.
- Added a quick settings tile that pauses and resumes all rules.

## v0.3.0 look, help and languages

- Added the logo, launcher icon, themed icon and start screen.
- Added settings for theme, color, language, new-rule defaults and blocked apps. English and Dutch can be chosen apart from the phone language.
- Added a short introduction with a test field, and a manual with nine topics.
- Found that apps built with Jetpack Compose do not report a field type, so nothing expanded there. The new setting Unrecognized fields solves this. It is off by default, because a password that is shown as plain text can look like a normal field in those apps.
- The overview keeps the chosen group, search and scroll position while you edit, and uses two rows of bars in landscape.

## v0.2.0 rules, groups and overview

- Added as many rules as you want, with a compact two-column overview in the Midnight Pro colors, light and dark.
- Added groups, search, three sort orders, drag to reorder, multi-select, duplicate, copy, and undo after deleting.
- A rule can work everywhere or only in apps you choose. Two active rules can never claim the same shortcut in the same app.
- Replacements are one word or short text on a single line. Pasted line breaks become spaces.
- The rule from v0.1.0 is kept when you update.

## v0.1.0 proof of concept

- Added the Kotlin matcher, accessibility service, English and Dutch setup screen, and a separate native test fixture.
- Built and installed signed debug APKs locally. Nine unit tests and both lint tasks passed. The Gradle wrapper and license are in the project.
- Verified physical HeliBoard expansion in native plain, email and multiline fields, including activation-space consumption, word boundaries and cursor placement. The synthetic password stayed unchanged.
- Fixed expansion in Chromium-based web fields. Chromium stays silent until a service requests a node, so the service now does this when a field gains focus.
- Verified plain and email web fields in Jelly, and confirmed that nothing expands while the switch is off.
- Known limits: Firefox fields (normal and private) and multiline web fields in Chromium do not expand. See [TEST_PLAN.md](docs/TEST_PLAN.md).
