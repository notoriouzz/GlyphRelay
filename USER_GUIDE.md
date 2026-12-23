# GlyphRelay – User guide

GlyphRelay replaces a short code with a word or short text while you type in another app. The same explanation is in the app under **Settings → Manual**, in English and Dutch.

The main screen shows your rules in two columns: the **shortcut** you type and the **replacement** you get. At the top is the switch that pauses everything. Settings are behind the gear icon.

## Setting up

1. Open GlyphRelay and follow the introduction.
2. Tap **I agree, open settings**, go to the installed apps and turn on GlyphRelay. On some phones these are called "Downloaded apps".
3. Is the switch grey? Open the app info of GlyphRelay, tap **⋮** and choose **Allow restricted settings**. Then try again.
4. Go back to GlyphRelay and tap **Allow unrestricted battery**, then **Allow**. This keeps the phone from stopping GlyphRelay in the background. You can skip this step.
5. Try `mvg` and tap **Start**. The main screen shows **Active** when everything is ready.

The switch on the main screen pauses all shortcuts without removing the access.

## Shortcuts

Tap **+ New rule**, fill in the shortcut and the replacement, and tap **Save**. A new installation starts with one rule, `mvg` for "Met vriendelijke groet". You can change or delete it. Without any rules, the list offers a few examples.

Type a shortcut in the field at the top of the main screen to try it. The arrow in that field opens a list of all your shortcuts, and a check mark appears next to each one that worked.

- A shortcut works when you type it as a separate word and then type a space. With `mail1` as shortcut, `xmail1` does nothing.
- Pick a shortcut you never use as a normal word, for example with a number at the end.
- A shortcut has at most 64 characters and no spaces. A replacement is on one line and has at most 1000 characters.
- **Keep the space** leaves the space you typed after the replacement. When it is off, the space disappears.
- Start the shortcut with a capital and the text starts with one too. With `asap` for "as soon as possible", `Asap` gives "As soon as possible". Only the first letter changes, and the saved rule stays as it is.
- **Match capitals exactly** makes `Mail1` and `mail1` different shortcuts. Their text then always stays exactly as you saved it.
- **Rule is on** turns one rule off without deleting it.
- **Note** is only for you. It is never inserted.

Under **⋮** next to a rule you can edit, test, duplicate, copy, move, turn off or delete it. **Test** is there for rules that are on. Rules for chosen apps work in the test field too. Press and hold a rule to select several at once. After deleting, **Undo** brings back what you deleted last.

## Date, time and cursor

Use the buttons below the replacement. The editor shows the result while you type.

| You write | You get |
|---|---|
| `{date}` | Today |
| `{date+1}` | Tomorrow |
| `{date-7}` | A week ago |
| `{date:d MMMM}` | Today in your own format |
| `{time}` or `{time:HH.mm}` | The time |
| `{week}` | The week number |
| `{cursor}` | Nothing. You continue typing at this spot. |

To insert such a code as plain text, put an extra `{` in front of it. The standard date and time format are in the settings.

## Groups

Groups only help you find rules. **All** always shows every rule. Tap **+** next to the tabs to add a group, and tap a group tab again to rename, move or delete it. Deleting a group keeps its rules.

## Choosing apps

- **Where it works** in a rule: all apps, or only apps you choose.
- **Settings → Never expand in**: apps where nothing may ever be replaced.
- The same shortcut can mean different things in different apps, as long as those rules share no app.

## Undo and pause

- **Undo with backspace.** Turn it on in the settings. If backspace is the first key after a replacement, your shortcut comes back with its space. This works for ten seconds, in the same field only. It does not work in Firefox.
- **Quick switch.** Swipe down twice from the top of the screen, edit the quick settings and drag GlyphRelay into view. Tap it to pause or resume all shortcuts.

## Backup, export and import

GlyphRelay never makes a backup by itself. Make one in the settings before you switch phones.

- **Make a backup** saves your rules, groups and settings in one file, but not the app lock. A password is optional. Without that password, nobody can open the backup, so keep it safe.
- **Export rules** writes all rules, one group or a selection as JSON, CSV or text. Anyone who opens that file can read your replacements.
- **Import or restore a backup** reads JSON, CSV and backups, and first shows what will change. You can add new rules and keep yours, replace rules with the same shortcut, or replace everything.
- To add rules in a spreadsheet, import a CSV file with at least the columns `shortcut` and `replacement`.

## App lock

The app lock asks for your fingerprint, face or screen lock before it shows your rules. GlyphRelay never sees it. Your shortcuts keep working in other apps, so anyone who can use your unlocked phone can still type them. If you remove the screen lock of the phone, the app lock stops too.

## If something does not work

- **Nothing happens anywhere.** Check that the main screen says **Active**. If it keeps waiting, turn the accessibility access off and on again.
- **Nothing happens in one app.** Password, PIN, code and payment fields are skipped on purpose. Other apps hide what GlyphRelay needs to replace text safely. Try **Settings → Unrecognized fields**. Hidden passwords stay protected, but a password you have made visible may then look like normal text.
- **The keyboard changes the shortcut.** Add the shortcut to the dictionary of your keyboard.
- **Nothing happens in Firefox.** This needs Android 13 or newer. After switching to or from a private tab, open a new tab. In other browsers, private tabs work only if the browser allows it.
- **It stops after a while.** Open **Settings → Battery settings** and set GlyphRelay to unrestricted.
- **Bold text or a mention disappears.** This can happen on Android 10 to 12, where GlyphRelay has to write the whole field again. Android 13 and later change only the shortcut.
- **Advanced Protection is on.** This Android setting for extra security can block apps that use accessibility access, such as GlyphRelay. Shortcuts then stop working for as long as it is on.
- **"This change could not be saved."** The phone could not write to its storage. Nothing has changed and your text is still in the editor. Free up some storage and save again.

## Deleting

**Settings → Delete all data** removes all rules, groups and settings from the phone and closes the app. This cannot be undone. Files you exported stay where they are.
