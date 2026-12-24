# CodeCloud.BD Dial

SIM + SIP calling app in one place. Opens on call history.

## Features

- **History first** — search, All / Missed / SIP / SIM filters, favorites row,
  clear all, call statistics, header image. Missed calls are red with a missed
  icon; received and outgoing calls have their own icons.
- **Dialpad** — most called, live contact search, copy/paste, round keys with
  letters, long-press 0 for +.
- **Contacts** — search, All / Favorites, A-Z groups with index rail, star favorites.
- **Balances** — multiple SIP accounts (add / edit / delete / set active).
  Balance and minutes are fetched from the provider portal using the SIP
  username and password, so it shows when the portal password is the same.
  Set the portal URL and per-minute rate per account.
- **In-call** — mute, keypad (DTMF), earpiece/speaker, hold, call recording.
  Codecs: G.729, Opus, G.711, GSM, Speex, iLBC (as available in the SIP stack).
- **Ask Before Call** — every call button asks SIM or SIP; turn it off to use a default.
- **SIM calls in-app** — set CodeCloud.BD Dial as the default dialer and SIM
  calls use this app's in-call screen instead of the system dialer.
- **Dark mode** — System / Light / Dark.

## Build

Android 8.0+ (minSdk 26). `./gradlew :app:assembleDebug`
CI publishes a debug-signed APK release on every push to `main`.

Developed By: Sojib Khan
