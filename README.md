# Dristy Dialer

SIM + SIP calling app in one place, by CodeCloud.BD. Opens on call history.
Completely free — no ads, no premium.

## Features

- **History first** — search, All / Missed / SIP / SIM filters, favorites row,
  clear all, call statistics. Missed calls are red with a missed icon;
  received and outgoing calls have their own icons.
- **Contacts** — search, All / Favorites, A-Z groups with index rail, star favorites.
- **Keypad** — round keys with letters, long-press 0 for +, live contact search,
  explicit SIM Call and SIP Call buttons.
- **Recordings** — play / duration / delete. SIP recording records both sides
  (Linphone); SIM recording is best-effort mic capture and may only contain
  your side on many phones. Auto-record toggle in Settings.
- **Settings** (gear icon) — multiple SIP accounts (server / username /
  password / port / transport / codec), balance and minutes from the provider
  portal when the portal password matches the SIP password, Ask Before Call,
  Call Recording, Dark Mode System / Light / Dark, Default Dialer prompt.
- **Ask Before Call** — history/contact call taps ask SIM or SIP; the keypad's
  explicit SIM/SIP buttons are the choice itself.
- **Security** — SIP passwords are encrypted at rest with an Android Keystore
  AES-GCM key; app backup is disabled.
- **SIM calls in-app** — set Dristy Dialer as the default dialer and SIM calls
  use this app's in-call screen instead of the system dialer.
- Navy/gold premium theme, light and dark.

## Build

Android 8.0+ (minSdk 26). `./gradlew :app:assembleDebug`
CI publishes a debug-signed APK release on every push to `main`.

Developed By: Sojib Khan
