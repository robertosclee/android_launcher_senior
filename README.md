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

The search box at the top of the settings finds a setting by its name or explanation, in any of the launcher's
languages, and opens it. New settings must be added to `searchableSettings` in `ui/SettingsSearch.kt` to be found.

Settings are stored in one JSON file; "Copy settings" / "Paste settings" in the settings screen back it up via the clipboard.

## Notes
- `targetSdk` is 35, which Android 17 requires for silent self-updates. Android lets only apps targeting 28 or lower
  switch Wi-Fi on, so that is done by a second small app, see [Wi-Fi helper](#wi-fi-helper).
- WhatsApp call/video buttons use WhatsApp's contact-data rows (no official API). The contact must be in the phone's contacts and on WhatsApp.

## Every hour (step 3)
A background job (WorkManager, survives reboots) runs hourly and when you press **Run now** in settings:
1. Ringer back to normal, ring/notification/media/call volume to the chosen percentage.
2. Wi-Fi switched on if it was off (by the [Wi-Fi helper](#wi-fi-helper)).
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
  ring volume switches between day and night volume at the wake/sleep times; status report with
  location (see [Status and location](#status-and-location)).
  Android 17 ignores volume changes from background apps, so the volume is also fixed every time the
  home screen is shown.
- **Status report** settings are JSON: `{"url": "...", "headers": {"CF-Access-Client-Id": "...", "CF-Access-Client-Secret": "...", "Authorization": "Bearer ..."}}`.
  See [Access keys](#access-keys) to keep the keys out of the JSON.
- **Calls**: big green Answer / red Decline buttons for phone and WhatsApp calls. Needs, in
  Settings → Calls → Permissions: *Notification access* (WhatsApp calls), *Display over other apps*
  (to show the screen) and preferably *No battery restrictions*. On or off per kind of call, see
  [Big call buttons and test calls](#big-call-buttons-and-test-calls).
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

## Round 5
- **Photo size**: Settings → Photos → width 1–3 tiles (tiles fill the space to the right) and height 1–4,
  or "Full width" (old layout above the tiles).
- **Clock**: a short tap opens the alarm clock (or the app chosen in settings); hold 3 s for settings.
- **Online colour** of the Wi-Fi / mobile icons is selectable (default bright cyan); red = offline.
- **Airplane mode icon** before the battery: grey and crossed out = off, red = on. A tap opens the phone's airplane mode setting.
- **Do Not Disturb icon** after the battery: grey and crossed out = off, red = on, whoever switched it on. A tap switches it;
  without notification access the phone's own Do Not Disturb screen opens. While it is on, the launcher leaves the volume alone; the remote `volume` command ends it. It stays on
  until someone switches it off. The status report has `do_not_disturb`.
- **SOS tile** (Settings → Add SOS button): tap twice → alerts the family and calls the help number,
  see *SOS alert* below.
- **Badges**: red pill = missed calls (call log, since the tile was last used), green pill = unread WhatsApp
  messages (from WhatsApp's notifications, needs *Notification access*). A Phone app tile shows all missed
  calls, a WhatsApp app tile all unread messages.
- **Low battery**: orange bar below the chosen % (default 20) while not charging, and one `low_battery` event.
- **Reminders**: Settings → Reminders. Full-screen pop-up with a big OK, sound every minute; events
  `reminder_shown`, `reminder_ack`, and `reminder_missed` after 30 minutes.
- **Kiosk mode** (device owner only): the phone stays in the launcher and the apps on the tiles.
  The All apps button is hidden in kiosk mode. Switch off in Settings.
- Every event is a normal status POST with extra fields `"event": "...", ...`, so one HA webhook handles all.

### Remote commands (Home Assistant)
Create an `input_text.senior_phone_command` helper and a long-lived token, then set Settings → Remote
control → Commands URL to:
```json
{"url": "https://YOUR-HA/api/states/input_text.senior_phone_command",
 "headers": {"Authorization": "Bearer LONG-LIVED-TOKEN"}}
```
The phone checks every minute and runs a new value once (ignored if older than 15 minutes):
- `ring` – loud alarm until Stop is pressed (find the phone)
- `message:Dinner is at six` – full-screen message with OK
- `stop`, `volume` (re-apply volume), `report` (send status now), `reload_config`

Also accepted: plain text, or `{"command": "message", "text": "...", "id": "1"}`.
Each command is confirmed with event `command_received`; OK/Stop send `message_ack` / `ring_stopped`.

### Access keys
Every JSON box (status report, commands, remote settings, app updates) has its own
fields for `CF-Access-Client-Id`, `CF-Access-Client-Secret` and `Authorization` (the whole value,
including `Bearer `). A filled-in field is always sent and wins over the JSON.
- **Copy keys from JSON to fields** fills the fields with the values in the box.
- **Remove keys from JSON** replaces them with `%CF_ACCESS_CLIENT_ID`, `%CF_ACCESS_CLIENT_SECRET` and
  `%AUTHORIZATION`. A key that was only in the JSON moves to its field first. Press Save afterwards.
- A placeholder whose field is empty is not sent.
- "Copy settings" still contains the keys (as `"keys"`), so treat that text as secret. A remote settings
  file may leave them out: the phone keeps its own keys as long as the address is on the same server.

### Remote settings
Remote settings URL (GET) returns the same JSON as "Copy settings". Fetched every N minutes (and with
`reload_config`); applied only when changed. Status/commands URLs, photo folders and albums are kept from the
phone when the remote file leaves them out. Easy place: HA `/config/www/senior-launcher.json` →
`https://YOUR-HA/local/senior-launcher.json`.
Switch **Use remote settings** (Settings → Remote) off to stop the downloads; the address is kept, and
`reload_config` is skipped too. The remote file cannot change this switch. Switched on again, the phone
downloads the file after 30 seconds.

**What remote settings may change** (Settings → System): tick per group, or per setting inside a group, what follows
the remote file. A setting without a tick stays as it is on the phone, also when the file contains it. Settings that
belong to this phone are not ticked at first, and ticking one shows a warning: buttons (they contain contacts), hidden
calendars, the apps on the Apps screen, favourite contacts, contact photo repository, photo folders, SOS, all addresses with their keys, trust any
certificate, and the PIN. The list is `BestKeptOnPhone` in `RemoteKeep.kt`. The remote file cannot change these choices
(`remoteChoice` in the JSON). A ticked setting that is missing from the file goes back to its default, except photo albums.
- **Update from remote now** downloads the file right away.
- **Changes by remote settings** lists when a download changed something, with old and new values (the last 100; keys
  and the PIN are never shown). A download that changes nothing is not logged, here nor in the Log tile.

**Settings as JSON** (Settings → System): shows the current settings, with the PIN, keys and header values hidden
until *Show PIN and keys* is switched on. Text with hidden values is refused by "Paste settings" and as remote file;
use "Copy settings" for a complete copy.

## Round 6
- Clock, weekday and date are now a card next to the weather and rain cards (header keeps Wi-Fi, mobile
  and battery). Tap the clock: alarm clock. Hold 3 s: launcher settings (PIN).
- The bottom **Settings** button opens the phone's own Android settings.
- Rain card: "Rain in 45 min (12:00)", "updated 6 min ago", and the weather/rain cards are coloured by
  the sky: orange = sunny, blue = partly cloudy, grey = cloudy, deep blue = rain, purple = thunder.
- Tapping the slideshow opens the photo that is on screen (in the chosen photo app).
- Photos are picked with a secure random generator and skip the last 2/3 of the collection that was
  shown (recently added and older photos separately), so every photo comes by before one repeats (remembered across restarts).
- Web page tiles show "Changed: dd-MM-yyyy HH:mm": the moment the phone first saw the current text
  (Google's "Publish to web" page doesn't show an edit date itself).

## Round 7
- The clock, weather, rain and photo cards turn around on the first tap and open their app on the
  second tap (within 10 s), exactly like the tiles. Holding the clock 3 s still opens launcher settings.
- The back of the photo shows where (place name from the photo's GPS, via the phone's geocoder) and
  when (EXIF date, else file date) it was taken; the slideshow pauses while it is turned.

## App updates (no Play Store)
Every push to `main` runs `.github/workflows/release.yml`: it builds a signed release APK and publishes
it as GitHub release `v<commit count>` (version code = number of commits). The launcher checks the
latest release twice a day (or with the HA command `update`, or Settings → App updates → Check now),
downloads the APK and checks its sha256. The person using the phone never sees the update:
- Where Android allows a silent install, it happens at night (between the sleep and wake times), once the
  screen has been off for 30 minutes and there is no call or music.
- Otherwise the update waits, without any screen or notification, until someone taps Settings → App updates →
  *Check for update now*. Only that button can bring up Android's "Update?" screen. The status URL gets
  `update_available` once per version.

Android allows a silent install when the app is device owner, or when the new version has a recent target SDK
(35 on Android 17, and each new Android version is expected to ask for one more: raise `targetSdk` in
`app/build.gradle.kts` before the phone gets the next Android version, or updates wait for the button again).

When updating from a version before this change, Android asks for photos, physical activity and notifications again, and
"Allow all the time" for location has to be chosen again (Settings → Reports).

### Wi-Fi helper
`wifihelper/` is a small app without a screen or icon that switches Wi-Fi on when the launcher asks. It must stay on
`targetSdk` 28. Its APK is packed inside the launcher: install it once with Settings → System → *Install the Wi-Fi
helper app*. It only answers an app signed with the same key. Without it the launcher works, but cannot switch Wi-Fi on.

One-time setup:
1. **Signing key secret.** The APK must be signed with the same key as the installed app (the PC's debug
   key). In PowerShell on the PC:
   `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android\debug.keystore")) | Set-Clipboard`
   then GitHub → repo → Settings → Secrets and variables → Actions → New repository secret,
   name `SIGNING_KEYSTORE_BASE64`, paste. (Passwords/alias default to the debug-key values; set
   `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD` only for another key.)
2. **Read-only token** (the repository is private): GitHub → Settings → Developer settings →
   Fine-grained tokens → Generate: only this repository, permission *Contents: Read-only*.
3. On the phone: Settings → App updates → paste
   `{"url": "https://api.github.com/repos/robertosclee/android_launcher_senior/releases/latest", "headers": {}}`,
   type `Bearer <token>` in the *Authorization* field, Save, tap *Allow installing updates*, then *Check for update now*.
Events sent to the status URL: `update_available`, `update_started`, `updated`, `update_failed`.

### Install on a new phone
Open this link in Chrome on the phone and allow "Install unknown apps" for Chrome when asked:
https://github.com/robertosclee/android_launcher_senior/releases/latest/download/senior-launcher.apk
(The repository is public; without a token the updater URL is just
`{"url": "https://api.github.com/repos/robertosclee/android_launcher_senior/releases/latest"}`.)

## Round 8
- **All apps**: Settings → Screen → "Show only chosen apps in All apps", then tick the apps.
  Or on the Apps screen itself: hold the icon at the top right for 3 seconds (no PIN). With every app ticked, apps that
  are installed later show up too; otherwise they stay hidden until they are ticked.
- **Favourite contacts**: the phone's starred contacts appear as normal tiles at the start of the grid, right after the photos.
  Per contact choose the ways of contacting (phone, WhatsApp call, video, message): each becomes its own
  tile with a small icon of the method. Choose none to hide a contact. Tap twice, like other tiles.
- **Calendar**: Buttons → "Add calendar" adds a 2×1 tile with today's date and appointments. Tapping it opens
  a list of the coming 14 days (Settings → Calendar: 3–31 days, and which calendars to show).
  Needs the calendar permission (asked at start).
  The list shows descriptions (tap for the whole text, or switch on "Always show appointments
  in full" in Settings → Calendar). New, changed and cancelled events get a red dot and are listed
  under "Recently changed", with what it was before; a tap removes the dot. Changes are found by comparing with the
  previous time the calendar was read, so they count from the first start of the version that has this.
  **Refresh** (top right of the list, and under the calendars in Settings → Calendar) asks Android to fetch the
  calendars from Google right away; new appointments and newly added calendars then show up without a restart.

## Round 9
- **Order**: Settings → Screen → "Order on the home screen": move clock & weather, photos, favourites,
  tiles and the Apps button up or down. A slideshow narrower than the screen joins the first tile group after it.
- **Calendar**: a colon after the time ("10:00: Dentist").
- "All apps" is now **Apps**; the bottom Settings button (phone settings) is gone, the Apps button is full width.
- **Log tile** (Buttons → "Add log"): the latest background events; tap for the full list (last 300). It only shows during
  "No PIN for 1 hour", full width above the Settings button. Its height setting decides how many lines it has.
  Logged: update checks, weather/rain updates, status reports and events sent (or failed), remote commands,
  remote settings, reminders shown, volume and Wi-Fi changes, incoming calls, hourly checks.

## Round 10
- **Test buttons** in Settings → Remote (status report, commands, remote settings, app updates): sends the
  request in the box (saved or not) and shows the full result: request (secrets masked), HTTP status, time,
  response headers and body (JSON pretty-printed), and what the launcher makes of it ("command ring",
  "valid settings file", "latest v36, would update"). Nothing is applied; only the status test really posts
  (event `test`). Copy button for sharing the result; each test is also written to the log.
- The Test result starts with a short verdict: Cloudflare Access (service token accepted / sent to the login
  page / forbidden, with what to check), whether the server behind it refused (401/403), whether the answer is
  valid JSON (with the parse error if not), and what it means (command, valid settings file, latest version).
  Redirects are not followed by the test, so a Cloudflare login redirect is visible.

## Round 11
- **Status report body template** (like a Tasker HTTP Post): add `"body"` to the status-report JSON, e.g.
  `"body": "dev_id=senior_phone&latitude=%gl_latitude&longitude=%gl_longitude&accuracy=%gl_coordinates_accuracy&battery=%BATT"`.
  Sent as a form (values URL-encoded), or as JSON when the body starts with `{`. Placeholders: `%gl_latitude`,
  `%gl_longitude`, `%gl_coordinates_accuracy`, `%gl_altitude`, `%gl_speed`, `%BATT`, `%event`, and every field of
  the JSON report as `%name` (`%charging`, `%network`, `%ring_volume_percent`, `%time`, ...). Without location: empty.
  In Home Assistant, form fields are in `trigger.data` (not `trigger.json`).
- Pasted JSON is cleaned (smart quotes, invisible spaces), errors name the exact problem.

## Round 12
- **Status report** and **location tracking**: now one section, see [Status and location](#status-and-location).
- **App updates** are checked at most twice a day (`updateCheckHours`, minimum 12; older settings are raised to 12).

## Round 13
- **Contacts screen**: contacts are no longer on the home screen. One **Contacts** tile, always right after the
  photos, opens them (one tap). It appears once a contact is added or starred contacts are switched on, and shows
  the missed calls and unread WhatsApp messages of all contacts together.
- At the top a Back bar to the home screen, below it three filters: WhatsApp video, WhatsApp call, phone call.
  It opens on WhatsApp video (on all contacts when nobody is set up for that).
  A filter shows only the contact tiles set up for that method; tapping it again shows all of them. WhatsApp
  message tiles have no filter, so they are only in the full list.
- Contact tiles work as before (tap twice). After starting a call, or with the Home button, the launcher is back
  on the home screen.
- "Favourites" is gone from the home screen order. Older settings files that still have it keep working.

### Themes
- Settings → Screen → **Theme** (settings JSON: `"theme"`):
  *Default* (`DEFAULT`, flat coloured tiles), *Keys* (`KEYS`, tiles with a darker bottom edge, the look up to
  version 1.40), *HUD* (`HUD`, glowing outlines on black), *E-reader* (`EREADER`, frosted tile colours on
  light grey, serif titles) and *Ink* (`INK`, dark ink on warm paper with more muted frosted colours).
  In E-reader and Ink, photos, contact pictures and app icons are frosted as well.
- A theme covers the home screen, Contacts, Apps, agenda and log. Settings, incoming calls and full-screen alerts look
  the same in all of them.

## SOS alert
Settings → Safety. Tap the red SOS tile twice and the phone:
1. gets a new location (10 seconds at most, switching location on when it may; otherwise the last known one with
   its time) and takes a picture with the front and the back camera;
2. sends the message, a map link and the photos to the ticked Telegram chats, and event `sos` to the status URL;
3. sends the same over WhatsApp to the ticked contacts and the WhatsApp group: first the text to everyone, then
   the photos;
4. calls the help number, if one is set. For 112 Android only opens the dialer; someone has to press call.

- **Telegram** needs a bot: make one with @BotFather, paste the token, add the bot to the family group, tap
  *Find groups* and tick the group. If something else already reads this bot's messages (such as Home Assistant's
  Telegram bot), *Find groups* does not work: type the chat ID instead, or use a separate bot. Failed messages are
  tried again for about a minute.
- **WhatsApp** has no way for apps to send by themselves. The WhatsApp helper (accessibility service) opens each
  chat and presses Send, so it must be switched on and the phone unlocked. The group is found by its exact name.
- *Send a test* sends real messages marked TEST, sends event `sos_test`, and does not call.

## Status and location
Settings → Reports. One address, one message, and the triggers of the Tasker profile.
- **Send regular reports** (`sendReports`, on; needs an address). Off stops the regular reports only: events (SOS,
  low battery, reminders, ...) and the `report` command are still sent. To send nothing at all, clear the address.
- **Triggers**: significant motion (`trackSignificantMotion`, `reason` = `tracking_motion`), every 25 steps
  (`trackSteps`, 0 = off, `tracking_steps`) and every 15 minutes (`trackIntervalMinutes`, 0 = off, `tracking_interval`).
  - Each trigger asks for a new location for at most 5 seconds, else uses the last known one, and POSTs it with a
    30-second timeout. A trigger that comes while a request is running is skipped.
  - `location_source` is `current`, `last_known` (see `location_time`) or `none`. Without any location the motion and
    step triggers send nothing; the timer still reports battery and connection.
  - When the timer does not get through for about an hour, the hourly check sends a report (`reason` = `hourly`).
- **Address** (`heartbeat`): JSON with optional body template, for reports and events alike.
- **Trust any certificate** (`trackTrustAnyCertificate`, off): accepts any HTTPS certificate for this address, events
  included. Anyone on the network path can then read the location and the access keys, so only use it for a server
  with a self-signed certificate.
- Set the phone's location permission to *Allow all the time* and allow the app to run in the background.
- Switching the phone's location on (`trackEnableLocation`) only works as device owner, or after this once:
  `adb shell pm grant com.robertosclee.seniorlauncher android.permission.WRITE_SECURE_SETTINGS`
- The log only shows when the reports start or stop working, not every report. The last result is in the settings.
- **Settings from before the merge** (separate status report and location tracking) are converted: reports stay on when
  either was on, and the status-report address is kept (the tracking address only if the other was empty). The moving
  and still intervals are gone. "Trust any certificate" stays on only if tracking already used the kept address.

## Big call buttons and test calls
Settings → Contacts → Calls.
- Separate switches for phone calls, WhatsApp calls and WhatsApp video calls (settings JSON: `bigButtonsPhone`,
  `bigButtonsWhatsapp`, `bigButtonsWhatsappVideo`). Off = the normal call screen. A settings file with the old
  `"bigCallButtons": false` switches all three off.
- **Test** shows a silent pretend call after 5 seconds, with the name and photo of the contact chosen under *Test call from*. The result is
  shown briefly and kept in the log.
  - WhatsApp tests post a notification like WhatsApp's own, so they also check notification access and the buttons.
    They cannot check that WhatsApp's real notification still looks the same.
  - The phone test checks the screen only, not that a real call is noticed, answered or declined.
- **Locked phone**: the big buttons also show on the lock screen, and answering needs no PIN. Android opens WhatsApp's
  or the phone app's own call screen at the same moment, so for the first 8 seconds of a call the launcher puts its
  screen back on top. If that fails, the log says *Big call buttons not visible* with the reason.
- So also do one real call of each kind, from another phone. The log then says *Incoming phone*, *whatsapp* or
  *whatsapp video call*.
- Voice or video is read from the text of WhatsApp's notification (English, Dutch and Chinese are known). A video
  call that is not recognised counts as a WhatsApp call.

## Missed calls
- A missed call takes the place of the photos: who called, when, and **Call back** and **Clear**. Both need a second
  tap. Without photo folders it appears at the same place. A very small slideshow becomes at least 2 x 2 tiles meanwhile.
- **Call back** uses the way of the last call: phone, WhatsApp call or WhatsApp video (WhatsApp needs the call helper,
  as for the contact tiles). Hidden numbers and WhatsApp groups can only be cleared.
- One person at a time, latest first. The photos come back when everyone is called back or cleared, or after 7 days.
  Calling the person from the Contacts screen, or speaking to them by phone, clears a missed phone call too.
- Phone calls come from the call log. WhatsApp calls come from its notifications (needs *Notification access*):
  ringing that stops without an answer, or WhatsApp's own "missed call" notification. This also works with the big
  call buttons switched off. A call declined on WhatsApp's own screen, or answered on another device, may show as missed.

## Contact photos
Settings → Contacts.
- **Contact photos**: per contact, the photo from the phone's contacts or one from the photo library. It is shown on
  the contact tiles, for missed calls and on the big call screen.
- **Photo library**: add pictures and remove them. A sheet with several photos on an even background is cut into
  separate photos (asks first). Every photo is cut to a square. Adding never replaces a photo that is there.
- **Photos from GitHub**: downloads new pictures (JPG, PNG, WebP) from the top folder of a repository, four times a
  day. Sheets are cut without asking. Pictures removed there stay on the phone; photos removed on the phone only come
  back with *Save and download now*. For a private repository, make a fine-grained token for only that repository with
  *Contents: read-only*. Settings JSON: `contactPhotoRepo`.
- The photos and the choices are kept on the phone (`files/contact_photos`), not in the settings JSON, so downloaded
  settings do not change them. Do not put family photos in this repository: it is public.

## Save settings to GitHub
Settings → System → *Save settings to GitHub*: fill in a repository and token, then **Save to GitHub now**.
- Saves `senior-launcher-settings.json` in the top folder. Every save is a commit, so older versions stay available.
  Nothing is saved by itself; without changes there is no new commit.
- **Left out**: the PIN, the Telegram token, all access keys and headers, body templates, shared album links, addresses
  after the server name (a webhook address is a secret; GitHub API addresses are kept), and logins and everything after
  `?` or `#` in web page tiles.
- **Still in it**: names, phone numbers, location, reminders and the names of the Telegram and WhatsApp groups. The app
  therefore refuses a public repository, such as this one.
- Token: fine-grained, only that repository, *Contents: read and write*.
- **Put back**: copy the text of the file and use *Paste settings*. The phone keeps its own values for what was left
  out. On a new phone fill those in again; `REMOVED` marks an incomplete address.
- Settings JSON: `settingsRepo`. A remote settings file cannot change it.

## Shared Google Photos albums
Settings → Photos → *Shared Google Photos albums*: paste the link of an album (in Google Photos: Share → Create link).
The photos come by in the slideshow, together with those from the folders.
- The link must work without signing in: **anyone who has it can see the album**. Do not put links in this repository.
- Google closed its official access to shared albums in 2025, so the app reads the album's web page. It can stop
  working when Google changes that page; the photos that are already on the phone then stay.
- The list is read every 3 hours, only on Wi-Fi. A photo is downloaded when it is first shown and kept (up to 500 MB),
  so the slideshow goes on without internet. Videos are skipped.
- **Show recently added more often**: photos added in the last 30 days (for folders: files changed in the last 30 days)
  come by up to 5 times as often; older photos keep at least half of the time while they are the majority.
- Settings JSON: `photoAlbums`, `photoPreferRecent`.

## Display options and settings tabs
- **Settings** has 12 coloured tabs, all visible at once: Look, Home, Buttons, Contacts, Photos, Time and weather,
  Sound, Reminders, Safety, Reports, Remote, System. Each group of settings has its own colour.
- **Dark / light / follow the phone** (Look): every theme has a dark and a light version. Settings files from before
  this option keep their look (E-reader and Ink light, the others dark).
- **Text size** (Look): 85–150%, on top of the phone's own font size. **24-hour clock** (Time and weather): on by default.
- **Space between tiles** (Home): 0–24 dp.
- **Flashlight** button at the bottom, next to Apps (Home → Buttons at the bottom). One tap on, one tap off.
- **Sound off** button at the bottom (Home → Buttons at the bottom): no ringtone, notification or media sound for one
  hour; the phone goes to vibrate. If that hour ends at night (Sound → sleep and wake time), the sound stays off until
  the wake time. The button shows when the sound comes back; another tap brings it back at once. Alarms and the
  remote `ring` command still sound, reminders only show. The remote `volume` command ends it early. Meanwhile
  the status report has `sound_off_until`.
- **Settings shortcut**: while USB debugging is on, the top bar shows "USB" with a gear that opens the settings
  without PIN. Switch USB debugging off when the phone goes back to its user.
- **No PIN for 1 hour** (System → Settings PIN): the settings open without PIN for an hour, also after a restart.
  Meanwhile a blue Settings button stays in view at the bottom of the home screen. Switch it off to end it early.
- **About** (System, at the bottom): the installed version and a link to the latest release on GitHub, which opens in
  the browser.
