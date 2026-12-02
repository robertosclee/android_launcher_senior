# Senior Launcher

A simple Android home screen for an elderly user: big buttons, big clock, Chinese/Dutch/English labels.
Personal project, sideloaded (not on the Play Store).

## Build
Open this folder in Android Studio and press Run, or `gradlew assembleDebug`.
The APK lands in `app/build/outputs/apk/debug/`.

## First use
1. Install and open the app, allow the phone and contacts permissions.
2. Hold the blue clock for 3 seconds, enter PIN `1234` (change it in settings).
3. Tap **Make this the home screen** and pick *Senior Launcher*.
4. Add apps and contacts. For a contact choose: phone call, WhatsApp call, WhatsApp video or WhatsApp message.

Settings are stored in one JSON file; "Copy settings" / "Paste settings" in the settings screen back it up via the clipboard.

## Notes
- `targetSdk` is deliberately 28 so the later "keep Wi-Fi on" job can use `WifiManager.setWifiEnabled`.
- WhatsApp call/video buttons use WhatsApp's contact-data rows (no official API). The contact must be in the phone's contacts and on WhatsApp.
