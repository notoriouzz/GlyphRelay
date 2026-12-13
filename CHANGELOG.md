# Changelog

## v0.1.0 proof of concept

- Added the Kotlin matcher, accessibility service, English and Dutch setup screen, and a separate native test fixture.
- Built and installed signed debug APKs locally. Nine unit tests and both lint tasks passed. The Gradle wrapper and license are in the project.
- Verified physical HeliBoard expansion in native plain, email and multiline fields, including activation-space consumption, word boundaries and cursor placement. The synthetic password stayed unchanged.
- Fixed expansion in Chromium-based web fields. Chromium stays silent until a service requests a node, so the service now does this when a field gains focus.
- Verified plain and email web fields in Jelly, and confirmed that nothing expands while the switch is off.
- Known limits: Firefox fields (normal and private) and multiline web fields in Chromium do not expand. See [TEST_PLAN.md](TEST_PLAN.md).
