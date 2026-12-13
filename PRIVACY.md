# Privacy

GlyphRelay works offline. It has no internet permission, no accounts, no analytics and no advertising.

## What the app sees

Android tells GlyphRelay about every change in a text field, because it uses accessibility access. GlyphRelay ignores a change until you type a space. It then reads that field once, looks for one of your shortcuts and forgets the text. Password fields are skipped, and so are fields that identify themselves as a PIN, code or payment field. Fields that do not say what they are for are skipped too, unless you turn on Unrecognized fields. A password that you have made visible can then look like ordinary text.

With Undo with backspace on, the app remembers the text of the field around the last replacement. It does so in memory only, for at most ten seconds.

Nothing you type is stored, logged or sent.

## What the app stores

Your rules, groups and settings are in the private storage of the app. Android keeps other apps out and encrypts that storage together with the rest of the phone. GlyphRelay adds no encryption of its own there, because the service has to read the rules while the phone is in use. Android cloud backup and phone-to-phone transfer are turned off for this app.

## Files you make yourself

An export or a backup without a password can be read by anyone who has the file. A backup with a password uses AES-256-GCM with a key derived by PBKDF2-HMAC-SHA256 (600,000 rounds). Nobody can open it without the password. The app reads and writes only files that you pick.

Copy replacement puts that text on the clipboard, where the Android rules for the clipboard apply.

## App lock

The optional app lock uses the fingerprint, face or screen lock of the phone. Android does the check and GlyphRelay only learns the result. The lock hides the rules in the app. It does not stop shortcuts from working in other apps on an unlocked phone.

## Deleting

Delete all data in the settings removes everything the app has stored. Files you exported stay until you delete them.
