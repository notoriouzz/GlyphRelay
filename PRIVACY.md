# Privacy

GlyphRelay works offline. It has no internet permission, no accounts, no analytics and no advertising.

## What the app sees

Android tells GlyphRelay about every change in a text field, because it uses accessibility access. GlyphRelay ignores a change until you type a space. It then reads that field, looks for one of your shortcuts and, without a match, forgets the text. Password fields are skipped, and so are fields that identify themselves as a PIN, code or payment field. If a field does not say what it is for, GlyphRelay looks at the field type the app gave to the keyboard (Android 13 and later). If that says nothing either, the field is skipped, unless you turn on Unrecognized fields. A password that you have made visible can then look like ordinary text. The same goes for a website that shows a password as plain text.

After a replacement the app remembers the text of that field for one second, so no letters get lost when you type on quickly. With Undo with backspace on, that is at most ten seconds. It does so in memory only.

On Android 13 and later, GlyphRelay replaces the shortcut through the same connection that a keyboard uses. It reads the same field through it, right before and right after the replacement. It does not see anything extra that way and it is not a keyboard.

Nothing you type is stored, logged or sent.

The introduction can ask Android to let GlyphRelay run without battery limits. Android shows the question and you decide. It gives the app no access to any data.

## What the app stores

Your rules, groups and settings are in the private storage of the app. Android keeps other apps out and encrypts that storage together with the rest of the phone. GlyphRelay adds no encryption of its own there, because the service has to read the rules while the phone is in use. Android cloud backup and phone-to-phone transfer are turned off for this app.

## Files you make yourself

An export or a backup without a password can be read by anyone who has the file. A backup with a password uses AES-256-GCM with a key derived by PBKDF2-HMAC-SHA256 (600,000 rounds). Nobody can open it without the password. The app reads and writes only files that you pick.

Copy replacement puts that text on the clipboard, where the Android rules for the clipboard apply.

## App lock

The optional app lock uses the fingerprint, face or screen lock of the phone. Android does the check and GlyphRelay only learns the result. The lock hides the rules in the app. It does not stop shortcuts from working in other apps on an unlocked phone.

## Deleting

Delete all data in the settings removes everything the app has stored. Files you exported stay until you delete them.
