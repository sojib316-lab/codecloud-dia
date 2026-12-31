# Dristy Dialer

SIM + SIP calling app in one place, by CodeCloud.BD. Opens on call history.
Completely free — no ads, no premium.

## Features

- **History first** — search, All / Missed / SIP / SIM filters, favorites row,
  clear all, call statistics. Missed calls are red with a missed icon;
  received and outgoing calls have their own icons.
- **Contacts** — search, All / Favorites, A-Z groups with index rail, star
  favorites, contact detail (all numbers, SIM / SIP / SIP video, copy,
  message, recent calls).
- **Keypad** — SIP status + balance pill, round keys with letters, long-press
  0 for +, live contact search, explicit SIM Call, SIP Call and SIP Video
  Call buttons.
- **Recordings** — play / duration / delete. SIP recording records both sides
  (Linphone); SIM recording is best-effort mic capture and may only contain
  your side on many phones. Auto-record toggle in Settings.
- **Settings** (gear icon) — multiple SIP accounts (server / username /
  password / port / transport / codec), balance and minutes from the provider
  portal when the portal password matches the SIP password, Ask Before Call,
  Call Recording, Dark Mode System / Light / Dark, Default Dialer prompt.
- **Make calls with** — history/contact call taps open a sheet listing
  SIM1 / SIM2 (carrier + number) and every SIP account (balance, minutes,
  registration state, video button); the keypad's explicit buttons are the
  choice itself.
- **SIP video** — outgoing/incoming video via the existing Linphone engine,
  remote video + local preview, mid-call video on/off.
- **Diagnostic logs** — Settings → Diagnostic Logs: registration/call/balance
  events kept on-device (passwords scrubbed), copy/share/clear.
- **Security** — SIP passwords are encrypted at rest with an Android Keystore
  AES-GCM key; app backup is disabled.
- **SIM calls in-app** — set Dristy Dialer as the default dialer and SIM calls
  use this app's in-call screen instead of the system dialer.
- Navy/gold premium theme, light and dark. Lean build: no Firebase, analytics,
  ads or paywall; only the dependencies the app actually uses, release build
  minified with resource shrinking.

## Build

Android 8.0+ (minSdk 26). `./gradlew :app:assembleDebug`
CI publishes a debug-signed APK release on every push to `main`.

Developed By: Sojib Khan
