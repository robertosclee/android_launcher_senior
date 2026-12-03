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

5. Under **Photos**, choose a folder (e.g. DCIM/Camera or a shared WhatsApp/Google Photos folder) and the app that opens when the photo is tapped.
6. Weather uses the phone's location (allow location), or the latitude/longitude typed in settings.

Weather: Open-Meteo (current conditions). Rain in the next 3 hours: Buienradar radar forecast, topped up with Open-Meteo's hourly forecast.

Settings are stored in one JSON file; "Copy settings" / "Paste settings" in the settings screen back it up via the clipboard.

## Notes
- `targetSdk` is deliberately 28 so the later "keep Wi-Fi on" job can use `WifiManager.setWifiEnabled`.
- WhatsApp call/video buttons use WhatsApp's contact-data rows (no official API). The contact must be in the phone's contacts and on WhatsApp.

## Every hour (step 3)
A background job (WorkManager, survives reboots) runs hourly and when you press **Run now** in settings:
1. Ringer back to normal, ring/notification/media/call volume to the chosen percentage.
2. Wi-Fi switched on if it was off (works because `targetSdk` is 28).
3. If the app is device owner: re-applies the locks below.
4. POSTs a JSON status to the **Status URL**, if set:

```json
{"device":"samsung SM-A155F","app_version":"0.1.0","time":"2026-12-02T15:00:00Z",
 "battery_percent":76,"charging":false,"ring_volume_percent":80,"ringer_mode":"normal",
 "wifi_enabled":true,"network":"wifi","device_owner":false,
 "last_seen":"2026-12-02T14:41:10Z","target_volume_percent":80,"problems":[]}
```
`last_seen` is the last time the home screen was shown, so you can tell whether the phone is being used.
Android limits periodic jobs, so a run can be a few minutes late, but not skipped.

### Home Assistant example
```yaml
template:
  - trigger:
      - trigger: webhook
        webhook_id: senior-phone-CHANGE-ME-RANDOM
        allowed_methods: [POST]
        local_only: false
    sensor:
      - name: Senior phone battery
        unique_id: senior_phone_battery
        unit_of_measurement: "%"
        device_class: battery
        state: "{{ trigger.json.battery_percent }}"
        attributes:
          network: "{{ trigger.json.network }}"
          ringer_mode: "{{ trigger.json.ringer_mode }}"
          last_seen: "{{ trigger.json.last_seen }}"
      - name: Senior phone last report
        unique_id: senior_phone_last_report
        device_class: timestamp
        state: "{{ now().isoformat() }}"
```
Status URL: `https://<your-ha>/api/webhook/senior-phone-CHANGE-ME-RANDOM`.
Then alert with an automation when `sensor.senior_phone_last_report` is older than ~3 hours, or the battery is low.

## Mobile data: device owner (optional)
No normal app can switch mobile data on. As **device owner** the launcher can instead *stop it being
switched off*: it blocks airplane mode and the mobile-network settings, and on Android 13+ also Wi-Fi on/off.

1. Back up the phone. Enable Developer options → USB debugging.
2. Android refuses to set a device owner while accounts exist, so temporarily remove all accounts in
   Settings → Accounts (Google, Samsung, WhatsApp …). Doing it right after a factory reset, before adding accounts, is easiest.
3. Install the APK, then run:
   `adb shell dpm set-device-owner com.robertosclee.seniorlauncher/.background.AdminReceiver`
4. Add the accounts back. Settings → Every hour should now say "Active".

To undo (e.g. before uninstalling): Settings → **Remove device owner**.
Some brands (Xiaomi, some Huawei) add extra blocks to `dpm`; Samsung and Pixel work.

## Round 2 (2026-12-03)
- **Tiles**: square, sharp, full contact photo, 1–4 per row, dark background. First tap turns the tile around
  ("tap again to call"), second tap within 10 s does it.
- **Photos**: several folders; tapping opens the chosen photo app (default Google Photos).
- **Weather/rain**: cached, refreshed at most twice an hour; rain card shows a 3-hour graph. Tapping opens
  the chosen weather/rain app (rain default: Buienradar app, else buienradar.nl).
- **Background service** (small "active" notification): Wi-Fi back on right away unless airplane mode is on;
  ring volume switches between day and night volume at the wake/sleep times; status report every
  *still* minutes, or every *moving* minutes while the phone moves (> 150 m). Report includes location.
  Android 17 ignores volume changes from background apps, so the volume is also fixed every time the
  home screen is shown.
- **Status report** settings are JSON: `{"url": "...", "headers": {"CF-Access-Client-Id": "...", "CF-Access-Client-Secret": "...", "Authorization": "Bearer ..."}}`.
- **Calls**: big green Answer / red Decline buttons for phone and WhatsApp calls. Needs, in
  Settings → Calls → Permissions: *Notification access* (WhatsApp calls), *Display over other apps*
  (to show the screen) and preferably *No battery restrictions*.
- **WhatsApp message tiles** now open the chat via wa.me (WhatsApp's contact-row screen no longer works).
  Numbers without a country code are treated as Dutch (06… → 316…).

## Round 3
- Names under tiles are optional (Settings → "Show names under the tiles", off by default).
- Each tile can be 1–4 cells wide and high; tiles are packed masonry-style (first free spot).
- **Web page tile** (e.g. instructions): opens full screen inside the launcher with a big Back bar.
  The last loaded version is cached, so it still opens offline. Recommended: write the instructions in a
  Google Doc and use *File → Share → Publish to web*; edits show up on the phone automatically.
- Header: Wi-Fi, mobile data and battery (with %) on the left, green = OK, red = not; small clock and
  dd-MM-yyyy date on the right (hold for 3 s for settings). Tapping Wi-Fi switches it on; if that is not
  possible (or for mobile data) the system internet panel opens. A red "Not online" bar appears when
  there is no working internet.
- Weather settings: "Use current location" fills in latitude/longitude.
- Optional half-height **Settings** (PIN) and **All apps** buttons under the tiles (Settings → switch).
