# GlyphRelay design

## v0.1.0 proof of concept

Use Kotlin and a small Compose setup screen for a single example rule, an expansion toggle, and a user-controlled Android accessibility settings link. A separate native fixture owns the normal, email, password, PIN and multiline fields. It contains only synthetic data and has no submission controls. The app management UI is outside expansion scope.

1. Filter accessibility text-change events to a one-character insertion and reject protected, unknown, unfocused, invisible or uneditable sources. Require both text and selection actions, or use the keyboard connection described below. Read node text only after field eligibility is established. A focus event only requests the focused node, without reading it, because Chromium sends no text events before that.
2. Require the event and live text to agree on a single inserted literal U+0020 at the collapsed cursor. Match the complete configured trigger immediately before it. Letters, digits, combining marks, connector punctuation and format characters prevent a left word boundary. Offsets use UTF-16 and edits must align with Unicode code-point boundaries.
3. Write the new text via `ACTION_SET_TEXT`. When the old field has a suffix, check that the replacement and post-action selection agree before restoring the intended cursor through `ACTION_SET_SELECTION`. Refresh the node before editing. The actions are separate Android calls, so apps with unpredictable selection can still fail restoration. See [AccessibilityEvent](https://developer.android.com/reference/android/view/accessibility/AccessibilityEvent) and [AccessibilityNodeInfo](https://developer.android.com/reference/android/view/accessibility/AccessibilityNodeInfo).
4. Hold only the chosen rule outside an event. Keep field text inside the callback, exclude identifiable sensitive hints and field IDs, and emit no input or replacement contents in logs. Reject bulk inserts and substitutions based on event counts. Android can expose individual typed, pasted or dictated spaces identically.

## Rules and storage

- Domain code is plain Kotlin. `Rule` and `Library` are immutable, and every change is a pure function that checks the rules below. `LibraryStore` writes only changed rows in one SQLite transaction, then publishes the new state. A failed change leaves both as they were.
- Storage uses the platform `SQLiteOpenHelper` and `SharedPreferences`. Two small tables and a few settings do not justify Room, DataStore and their code generation.
- A replacement is one line of at most 1000 characters. This follows the owner's decision and differs from the multiline editor in the specification.
- Conflicts only count between enabled rules whose apps overlap. Case-insensitive rules conflict with every spelling of the same shortcut. Enabling or restoring a rule that conflicts leaves it switched off.
- If several rules match, the longest shortcut wins.
- The app picker sees apps with a launcher icon through a narrow `<queries>` entry. GlyphRelay does not request access to all packages.

## Field types

GlyphRelay reads a field only when its input type is ordinary text. Jetpack Compose (measured with BOM 2026.12.00) and multiline web fields in Chromium report type 0, which says nothing. Compose does mark a hidden password, but a password shown as plain text looks the same as any other field. On Android 13 and later GlyphRelay then uses the type that the app gave to the keyboard, which does mark a visible Compose password. Without any type the field is skipped, unless the user turns on Unrecognized fields. In both cases the labels inside the field are checked for words such as password, PIN and code.

## Language and theme

One small mechanism covers Android 10 and later: the activity wraps its context with the chosen locale. Accents change only the primary, accent text, selected tab and icon tile roles. A unit test checks their contrast.

## Codes in a replacement

| Code | Result |
| --- | --- |
| `{date}`, `{time}` | Now, in the format chosen in the settings |
| `{date+1}`, `{date-7}` | Other days, up to four digits |
| `{date:d MMMM}`, `{time:HH.mm}`, `{date+1:yyyy-MM-dd}` | Own format, with the patterns of `java.time.DateTimeFormatter` |
| `{week}` | ISO week number |
| `{cursor}` | Where typing continues. Allowed once. |
| `{{date}` | The text `{date}` |

Other text in braces stays as it is. Month and day names follow the app language. The editor refuses a code that cannot work.

## Undo

Backspace is the undo key, so nothing has to appear on top of other apps. It works only if it is the first edit after the replacement, in the same field, within ten seconds and with exactly the expected text. It is off by default because it changes what backspace does.

## Files

One JSON format serves exports and backups. A backup also has `settings`. Groups are stored by name, so a file can be merged into another installation. The format has `version: 1`, and a newer version is refused with a clear message.

CSV has the columns `shortcut,replacement,group,enabled,match_capitals,keep_space,apps,note`. Only the first two are required. Import accepts a comma, semicolon or tab. Cells that a spreadsheet would run as a formula get one apostrophe in front, and import removes exactly one.

A backup with a password holds a magic line, the number of rounds, a salt, a nonce and the AES-GCM ciphertext. The whole header is authenticated. Files over 5 MB or 5,000 rules are refused.

## Protection of stored rules

The database relies on the app sandbox and the file encryption of Android. An own key in the Keystore would protect little extra on an unlocked phone, and losing that key would lose all rules. The app lock uses the system prompt, so GlyphRelay never stores a PIN.

## Two ways to write

On Android 13 and later `flagInputMethodEditor` gives the service the same connection to the field that a keyboard has. GlyphRelay checks the complete text, the cursor and the field type through it, selects exactly the shortcut and types over it. Formatting, mentions and the rest of the field stay as they are. This is also the only way that works in Firefox, which reports no cursor and offers no `ACTION_SET_TEXT`.

Selecting and typing are two steps and Android offers no way to join them. A key can arrive before, between or after them. GlyphRelay therefore reads the field again directly afterwards and puts such a key where typing continues. At the end of a field the cursor moves in the same step as the text. Two keys within one replacement can still change places. On the emulator that was seen at 13 ms per key at the end of a field, and up to 53 ms in front of other text. People type slower than that.

Everywhere else `ACTION_SET_TEXT` writes the whole field: on Android 10 to 12, and in fields that are not open to a keyboard connection. That removes formatting. A key that arrives between the last check and the write would be lost. The text event of that key still names the old text, so GlyphRelay can tell what was overwritten and puts it back, but only if the field still holds the expansion.

Next to an existing space, Compose and Chromium can name the wrong space in their text event. The cursor of the field decides which space was typed. A web editor in Chromium or Firefox stores a space at the end of a line as a no-break space, and only there that counts as a space. Android WebView 158 also leaves that space out of its text event and repeats the edit before it. GlyphRelay recognizes this by a text that is one space longer than the event says.

## When storage fails

A failed save changes nothing, shows one message and keeps the editor open with its text. If the rules cannot be opened, the app offers to try again and never replaces the file.

## Midnight Pro

The colors and sizes follow [the specification](GlyphRelay_Masterprompt.md). The owner replaced its table layout with the relay design below in v1.1.0. Use flat surfaces, Roboto system type, subdued separators, 6–12 dp radius, 48 dp touch targets, and support font scaling. Rows have trailing actions. The status and switch are compact, and the rule count and new-rule button are at the bottom. The geometry is shared by light and dark modes.

| Role | Dark | Light |
| --- | --- | --- |
| Background | `#101318` | `#F7F8FC` |
| Surface | `#1D232D` | `#FFFFFF` |
| Header and search | `#252D38` | `#E9EDF6` |
| Border | `#2C3440` | `#E5E9F2` |
| Icon tile | `#242B3E` | `#E0E6FA` |
| Selected tab | `#303B56` | `#DDE4FA` |
| Primary | `#9DAFFF` | `#5266BA` |
| Main text | `#F1F3F8` | `#172033` |
| Accent text | `#C4D0FF` | `#4359A6` |
| Secondary | `#A5ABBA` | `#536078` |
| Replacement | `#D8DDE6` | `#334057` |

Use the specified T and chevron geometry in a 64 by 64 viewBox, with system-adaptive and monochrome launcher variants. Check text contrast at 4.5:1 or above and preserve accessible names and focus order.

UI/UX Pro Max 2.15.0 was available globally. The low-motion, high-density search returned Flat Design, Roboto, and visible-focus guidance. The Jetpack Compose search supported semantic labels, shared typography, and stable test selectors. The approved Midnight Pro tokens and layout govern implementation.

### Relay design

- A shortcut is a flat key with a 3 dp lower edge. The chevron of the logo hands it over to the text. The same pair is used in the list, the test screen and the examples. This is the only decorated element.
- The chevrons of short keys line up at 78 dp, also in a row with the label Off. When a key takes more than 45%, the text goes below it.
- There are no bars, column titles or lines between rows. Search and sort are behind one icon, and take the place of the test field while they are open.
- The test field is only there when the service can act on it.
- The test field and the introduction name `mvg` while that rule is on, otherwise the first rule that works.
- A selected row has half the color of a key, so the keys stay visible.

### Capitals and the first rule

- A shortcut typed with a capital as first character gives a text with a capital as first letter. It changes the outcome after the codes are filled in, never the stored rule. A text that starts with a digit or sign stays as it is. Rules that match capitals exactly are left out, because they can have a rule for each spelling.
- `mvg` is written when Android creates the database, which happens once per installation. An update keeps the database, so it adds nothing, and a deleted rule stays away. Delete all data makes the app new again, including this rule.

### First use and the editor

- A screen has one filled button, for the step that makes the app useful. The introduction shows one step at a time: accessibility access, unrestricted battery and the test field. The button does the step that is next, and moves on by itself when the user comes back. Going on without a step is a text button. The battery step is left out when Android already allows it.
- The status bar shows one line. The switch is only there when it decides something, so never next to "permission required".
- An empty list offers three examples. They open the editor with the shortcut filled in, and nothing is saved before the user does.
- Save is never disabled. It shows what is missing at the field and moves the focus there. Missing input is not marked before the first try.
- A replacement is still one line of text. The field wraps it to at most five visible lines.
- The test field in the introduction and on the test screen is the only field in GlyphRelay that the service changes. Every rule that is on works there, also a rule for chosen apps. The test screen marks a shortcut only after the field really replaced it, and stores nothing.
- A down arrow opens a choice, a right arrow another screen, and an action has no arrow.

## Observed compatibility

On the physical Android 17 test phone, HeliBoard triggered expansion in native EditText plain, email and multiline fields, and in plain, email and multiline web fields in Firefox and a Chromium WebView browser. See [TEST_PLAN.md](TEST_PLAN.md) for the recorded matrix.
