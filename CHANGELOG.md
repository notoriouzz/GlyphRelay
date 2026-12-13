# Changelog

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
- Known limits: Firefox fields (normal and private) and multiline web fields in Chromium do not expand. See [TEST_PLAN.md](TEST_PLAN.md).
