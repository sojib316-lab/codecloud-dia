# CodeCloud.BD Dial

**SIM + SIP Calling App** — personal use. Light clean design, blue accent, white cards.

Developed By: Sojib Khan

## Features
- SIM + SIP in one app; **Ask Before Call** (Settings → Calling) asks SIM/SIP on every call button in the app (dialpad, contacts, favorites, recents, contact details). Turn it off to always use the chosen default (SIP/SIM).
- Dialpad with live contact search, most-called suggestions.
- Call history (All / Incoming / Outgoing / Missed), favorites, contacts with search + favorites.
- SIP accounts (multi-account, UDP/TCP/TLS, proxy, STUN), registration status, incoming/active call screens, mute/hold/speaker/Bluetooth, DTMF.
- Codecs enabled where the Linphone SDK build includes them: Opus, G.729, G.711 (PCMU/PCMA), GSM, Speex, iLBC.
- **Provider balance & minutes**: Settings → Provider Balance — enter your provider website URL + username + password + rate/minute. The app logs in generically (form POST + cookies, common login paths, or a URL containing `{username}`/`{password}` placeholders) and parses the balance; minutes = balance ÷ rate. Shown on the dialer. Password is stored Android-Keystore encrypted. Panels differ — if a provider uses captcha/OTP/JS-only login, balance fetch will not work for that panel.
- `tel:` and `sip:` links open in the app.

## Setup
1. Settings → SIP Accounts → add username/password/domain (port 5060 UDP typical).
2. Settings → Provider Balance → provider site login for balance.
3. Grant microphone, contacts, notifications and phone permissions when asked.

## Build
GitHub Actions workflow `.github/workflows/build-apk.yml` builds `CodeCloudBD-Dial.apk` and publishes a release. Locally: `./gradlew :app:assembleDebug` (JDK 17, Android SDK 36.1; generate `debug.keystore` first as in the workflow).

Based on the earlier in-house SIP app (Kotlin/Compose/Linphone SDK 5.3.77), rebranded and extended. Not published yet.
