# Roadmap

| Version | Scope | Acceptance gate |
| --- | --- | --- |
| 0.1.0 | Kotlin matcher, accessibility service, configuration screen, separate test fixture | Confirm typing with HeliBoard on the physical phone. Verify cross-app expansion, email, no trailing space, cursor, surrounding text, recursion, and secure-field exclusions. Check available browsers. |
| 0.2.0 | Persistent CRUD, groups, app scopes, search, sorting, validation, bulk actions, delete undo | Verify persistence, duplicate scope handling, group deletion preserving rules, and all list actions. |
| 0.3.0 | Midnight Pro, onboarding, themes, languages, branding, manual | Verify English and Dutch, dark and light, font scaling, navigation and accessibility. |
| 0.4.0 | Templates, relative dates, cursor marker, expansion undo where reliable, Quick Settings | Verify deterministic template output, safe transient undo, and service state across lifecycles. |
| 0.5.0 | Privacy, app lock, encryption, import/export, backups and reset | Test defensive parsing, transactional restoral, data protection and rollback. |
| 0.9.0 | Broader device, accessibility, compatibility, security and performance checks | Execute the complete specification test matrix. Record all unresolved limitations. |
| 1.0.0 | Release candidate, source build instructions, release notes, F-Droid metadata | Pass applicable gates and prepare artifacts. Public release requires explicit approval. |
| 1.1.0 | Relay design, test field, automatic capital, first rule `mvg`, introduction, empty list, editor, status and settings after a design review | Run the UI tests on the phone in the debug app. Check the signed app on the phone, including the test screen. |

v0.1.0 to v0.9.0 passed their gates on 13 December 2026, and v1.0.0-rc1 is ready. Its test APK is a release in the private GitHub repository. The evidence and known limits are in the [test plan](TEST_PLAN.md). v1.0.0 was released on 20 December 2026 in the private GitHub repository, signed with the owner's release key. A public repository and F-Droid wait for the owner. v1.0.1 fixes fast typing, lost formatting and the findings of a review. v1.1.0 was released on 23 December 2026 with a new look, a test field and automatic capitals.

The owner decided on 13 December 2026 that a rule replaces a shortcut with a word or short text on one line. Multiline replacements are out of scope.
