package com.robertosclee.seniorlauncher.config

import kotlinx.serialization.Serializable

@Serializable
enum class Language { EN, NL, ZH_HANS, ZH_HANT }

/**
 * Look of the home screen. DEFAULT = flat coloured tiles; KEYS = the same tiles with a darker
 * bottom edge, like pressable keys; HUD = glowing outlines on black; EREADER = frosted tile
 * colours on light grey; INK = dark ink on warm paper with more muted frosted colours.
 */
@Serializable
enum class AppTheme { DEFAULT, KEYS, HUD, EREADER, INK }

/** Dark or light version of the [AppTheme]; SYSTEM follows the phone's own dark mode. */
@Serializable
enum class ColorMode { DARK, LIGHT, SYSTEM }

@Serializable
enum class TileType { APP, CONTACT, WEB, SOS, CALENDAR, LOG }

/**
 * Parts of the home screen, shown top to bottom in [LauncherConfig.homeOrder].
 * FAVORITES is no longer shown (contacts have their own screen); it stays here because older
 * settings files contain it and would not load without it.
 */
@Serializable
enum class HomeSection { CLOCK_WEATHER, PHOTOS, FAVORITES, TILES, BUTTONS }

/** What happens when a contact tile is tapped. */
@Serializable
enum class ContactAction { PHONE_CALL, WHATSAPP_CALL, WHATSAPP_VIDEO, WHATSAPP_MESSAGE }

@Serializable
data class Tile(
    val id: String,
    val type: TileType,
    /** Text shown on the tile. Free text, so Chinese names work. */
    val label: String,
    /** APP: package to launch. */
    val packageName: String? = null,
    /** CONTACT: Android contact id (used for photo + WhatsApp lookup). */
    val contactId: Long? = null,
    /** CONTACT / SOS: phone number, ideally international (+31...). */
    val phoneNumber: String? = null,
    val action: ContactAction = ContactAction.PHONE_CALL,
    /** ARGB tile colour. */
    val color: Long = 0xFF2E7D32,
    /** WEB: page opened full-screen inside the launcher (e.g. instructions). */
    val url: String? = null,
    /** Size in grid cells (1..4). */
    val width: Int = 1,
    val height: Int = 1,
)

/** Where the status report goes: URL plus optional headers (Cloudflare Access, Authorization, ...). */
@Serializable
data class HttpTarget(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    /**
     * Status report only: body to POST instead of the full JSON, with placeholders such as
     * %gl_latitude or %BATT (see Maintenance.statusRequest). Null = the full JSON report.
     */
    val body: String? = null,
    /** Filled in on the settings screen; sent as headers, see [requestHeaders]. */
    val keys: AccessKeys? = null,
)

/** A daily (or some-days) pop-up, e.g. "Take your blue pill". */
@Serializable
data class Reminder(
    val id: String,
    /** "HH:mm" */
    val time: String,
    val text: String,
    /** 1 = Monday .. 7 = Sunday. Empty = every day. */
    val days: List<Int> = emptyList(),
    val enabled: Boolean = true,
)

/** Someone who gets the SOS message on WhatsApp; a copy of the contact tile that was ticked. */
@Serializable
data class SosContact(val name: String, val phoneNumber: String? = null, val contactId: Long? = null)

/** A Telegram group (negative id) or person the bot can write to. */
@Serializable
data class TelegramChat(val id: Long, val title: String)

/** Who is told, and how, when SOS is pressed. */
@Serializable
data class SosConfig(
    /** First line of the alert. Blank = a standard text in the launcher's language. */
    val message: String = "",
    /** Send a picture of the front and the back camera. */
    val photos: Boolean = true,
    val contacts: List<SosContact> = emptyList(),
    /** Exact name of the WhatsApp group; blank = none. */
    val whatsappGroup: String = "",
    /** From @BotFather. */
    val telegramToken: String = "",
    val telegramChats: List<TelegramChat> = emptyList(),
)

@Serializable
data class LauncherConfig(
    val language: Language = Language.ZH_HANT,
    val theme: AppTheme = AppTheme.DEFAULT,
    /** Null = never chosen: the look each theme was made for, see [colorModeOrDefault]. */
    val colorMode: ColorMode? = null,
    /** Size of the texts, on top of the phone's own font size. Calls and pop-ups are always very big. */
    val textSizePercent: Int = 100,
    /** 24-hour clock (14:05) or 12-hour (2:05 PM). */
    val use24Hour: Boolean = true,
    val columns: Int = 3,
    /** Space between the tiles, in dp. */
    val tileSpacing: Int = 4,
    /** PIN that guards the settings screen. */
    val pin: String = "1234",
    val tiles: List<Tile> = emptyList(),
    /** Show the name bar at the bottom of each tile. */
    val showTileLabels: Boolean = false,
    /** Half-height "All apps" button under the tiles. */
    val showBottomButtons: Boolean = true,
    /** Flashlight on/off button at the bottom, next to "All apps". */
    val showFlashlight: Boolean = true,
    /** "Sound off" button at the bottom: silent for an hour, or until [wakeTime] when that hour ends at night. */
    val showSoundOff: Boolean = true,
    /** Order of the home-screen parts; parts missing here are added at the end. */
    val homeOrder: List<HomeSection> = HomeSection.entries.toList(),
    /** "All apps" lists only [allAppsSelected] instead of every installed app. */
    val allAppsOnlySelected: Boolean = false,
    val allAppsSelected: List<String> = emptyList(),
    // --- favourite contacts ---
    /** Show the phone's starred contacts on the Contacts screen. */
    val showFavorites: Boolean = false,
    /** Methods for starred contacts that have no own choice in [favoriteActionsByContact]. */
    val favoriteActions: List<ContactAction> = listOf(ContactAction.PHONE_CALL),
    /** Per starred contact (key = contact id): one tile per method, in this order. */
    val favoriteActionsByContact: Map<String, List<ContactAction>> = emptyMap(),
    /** GitHub repository with photos for contacts, see PhotoRepoSync. The photos and choices are not in these settings. */
    val contactPhotoRepo: HttpTarget? = null,
    // --- calendar ---
    /** How many days (today included) the agenda behind the calendar tile shows. */
    val calendarDays: Int = 14,
    /** Events in the agenda show everything at once, instead of after a tap. */
    val calendarExpanded: Boolean = false,
    /** Calendars that are not shown. New calendars show up automatically. */
    val calendarHidden: List<Long> = emptyList(),
    /** Colour of the Wi-Fi / mobile icons when connected (red when not). */
    val onlineColor: Long = 0xFF00E5FF,
    /** App opened when the clock is tapped. Null = the phone's alarm clock. */
    val clockAppPackage: String? = null,
    /** Battery percentage below which a big "please charge" bar is shown and reported. */
    val lowBatteryPercent: Int = 20,
    /** Device owner only: the launcher cannot be left except to the apps on the tiles. */
    val kioskMode: Boolean = false,
    // --- photos ---
    /** Storage Access Framework tree URIs of the photo folders. */
    val photoFolders: List<String> = emptyList(),
    /** Links of shared Google Photos albums, see SharedAlbums. */
    val photoAlbums: List<String> = emptyList(),
    /** Photos added in the last month come by more often than older ones. */
    val photoPreferRecent: Boolean = true,
    /** Old single-folder setting; migrated into [photoFolders] on load. */
    val photoFolder: String? = null,
    /** App opened when the slideshow is tapped. Null = Google Photos if installed. */
    val photoAppPackage: String? = null,
    val photoIntervalSeconds: Int = 10,
    /** Slideshow width in tiles; 0 = full width above the tiles. Tiles fill the space to its right. */
    val photoWidth: Int = 0,
    /** Slideshow height in tiles (only used when [photoWidth] > 0). */
    val photoHeight: Int = 2,
    // --- weather ---
    val showWeather: Boolean = true,
    /** true: use the phone's location; false (or no fix yet): use latitude/longitude below. */
    val useDeviceLocation: Boolean = true,
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** App opened when the weather card is tapped. */
    val weatherAppPackage: String? = null,
    /** App opened when the rain card is tapped. Null = Buienradar app, else buienradar.nl. */
    val rainAppPackage: String? = null,
    // --- volume ---
    /** false = the launcher never changes the volume by itself. */
    val autoVolume: Boolean = true,
    /** false = the launcher never switches Wi-Fi back on by itself. */
    val autoWifi: Boolean = true,
    /** Daytime volume for ring, notifications, media and calls. */
    val volumePercent: Int = 80,
    /** Ring + notification volume while he sleeps (between sleepTime and wakeTime). */
    val nightVolumePercent: Int = 30,
    /** "HH:mm" */
    val wakeTime: String = "07:30",
    val sleepTime: String = "22:30",
    // --- status report with location (see LocationTracker) ---
    /** false = nothing is sent regularly. Events (SOS, low battery, ...) are still sent to [heartbeat]. */
    val sendReports: Boolean = true,
    val heartbeat: HttpTarget? = null,
    val trackSignificantMotion: Boolean = true,
    /** Send after this many steps; 0 = off. */
    val trackSteps: Int = 25,
    /** Send every so many minutes; 0 = off. */
    val trackIntervalMinutes: Int = 15,
    /** Switch the phone's location on when it is off (needs device owner or an adb permission). */
    val trackEnableLocation: Boolean = true,
    /** Accept any HTTPS certificate for [heartbeat], which then also goes for events and its access keys. */
    val trackTrustAnyCertificate: Boolean = false,
    // Old settings, from when the status report and location tracking were separate; see [migrated].
    val heartbeatUrl: String? = null,
    val reportsEnabled: Boolean? = null,
    val trackLocation: Boolean? = null,
    val trackTarget: HttpTarget? = null,
    // --- calls ---
    /** Show big green/red answer buttons for incoming calls, per kind of call. Off = the normal call screen. */
    val bigButtonsPhone: Boolean = true,
    val bigButtonsWhatsapp: Boolean = true,
    val bigButtonsWhatsappVideo: Boolean = true,
    /** Old switch for all calls together; false is migrated into the three above on load. */
    val bigCallButtons: Boolean = true,
    /** Only works when the app is device owner: block airplane mode / mobile-network / Wi-Fi changes. */
    val lockConnectivity: Boolean = true,
    // --- SOS ---
    val sos: SosConfig = SosConfig(),
    // --- reminders ---
    val reminders: List<Reminder> = emptyList(),
    // --- remote control ---
    /** Polled with GET; the answer is a command (ring, message:..., volume, report, reload_config). */
    val commands: HttpTarget? = null,
    val commandPollMinutes: Int = 1,
    /** Polled with GET; the answer is a full settings JSON (same as "Copy settings"). */
    val remoteConfig: HttpTarget? = null,
    /** Off = the address is kept but never downloaded. Only changed on the phone, never by the remote file. */
    val remoteConfigEnabled: Boolean = true,
    val remoteConfigMinutes: Int = 60,
    /**
     * JSON name of a setting to whether it follows the remote file, for settings where that was chosen on the
     * phone; see [followsRemote]. Only changed on the phone, too.
     */
    val remoteChoice: Map<String, Boolean> = emptyMap(),
    /** Old form of [remoteChoice]: only the settings that do not follow the file; migrated on load. */
    val remoteKeep: List<String>? = null,
    // --- settings saved to GitHub ---
    /** Private GitHub repository the settings are saved to without secrets, see SettingsBackup. */
    val settingsRepo: HttpTarget? = null,
    /** Only true in a file made by [withoutSecrets]: what is missing there is kept from the phone. */
    val secretsRemoved: Boolean = false,
    // --- app updates ---
    /** Latest GitHub release (API URL + token header) or a small JSON file; see Updater. */
    val updates: HttpTarget? = null,
    /** At least [MIN_UPDATE_CHECK_HOURS]. */
    val updateCheckHours: Int = MIN_UPDATE_CHECK_HOURS,
) {
    /** E-reader and Ink started out as light themes, the others as dark ones. */
    fun colorModeOrDefault(): ColorMode =
        colorMode ?: if (theme == AppTheme.EREADER || theme == AppTheme.INK) ColorMode.LIGHT else ColorMode.DARK

    /** There is a slideshow on the home screen. */
    fun hasPhotos(): Boolean = photoFolders.isNotEmpty() || photoAlbums.isNotEmpty()

    /** [homeOrder] with every part exactly once. */
    fun sections(): List<HomeSection> = (homeOrder + HomeSection.entries).distinct() - HomeSection.FAVORITES

    /** Ways of contacting chosen for a starred contact (empty = the contact is not shown). */
    fun favoriteActionsFor(contactId: Long): List<ContactAction> =
        favoriteActionsByContact[contactId.toString()] ?: favoriteActions

    /** Where reports and events go, or null when no address is filled in. */
    fun reportTarget(): HttpTarget? = heartbeat?.takeIf { it.url.isNotBlank() }

    /** Regular reports are switched on and have an address to go to. */
    fun isReporting(): Boolean = sendReports && reportTarget() != null

    /** Applies one-off migrations from older config files. */
    fun migrated(): LauncherConfig {
        var c = this
        if (c.photoFolder != null) {
            c = c.copy(photoFolders = (c.photoFolders + c.photoFolder!!).distinct(), photoFolder = null)
        }
        if (c.heartbeat == null && !c.heartbeatUrl.isNullOrBlank()) {
            c = c.copy(heartbeat = HttpTarget(c.heartbeatUrl!!.trim()))
        }
        c = c.mergeTracking()
        if (!c.bigCallButtons) {
            c = c.copy(bigButtonsPhone = false, bigButtonsWhatsapp = false, bigButtonsWhatsappVideo = false, bigCallButtons = true)
        }
        c.remoteKeep?.let { old -> c = c.copy(remoteChoice = old.associateWith { false } + c.remoteChoice, remoteKeep = null) }
        // Older settings files have 6 hours saved.
        return c.copy(heartbeatUrl = null, updateCheckHours = c.updateCheckHours.coerceAtLeast(MIN_UPDATE_CHECK_HOURS))
    }

    /**
     * The status report and location tracking used to have their own switch and address. Reports stay on when
     * either was on, and the address of the status report is the one that is kept.
     */
    private fun mergeTracking(): LauncherConfig {
        var c = this
        if (reportsEnabled != null || trackLocation != null) {
            // "Trust any certificate" only went for tracking requests. It stays on when those already went to the
            // address that is kept; otherwise that address, with its access keys, would silently become less safe.
            val sameAddress = trackTarget?.url.isNullOrBlank() || reportTarget() == null ||
                trackTarget?.url?.trim() == heartbeat?.url?.trim()
            c = c.copy(
                sendReports = reportsEnabled ?: true || trackLocation == true,
                trackTrustAnyCertificate = trackTrustAnyCertificate && trackLocation == true && sameAddress,
            )
        }
        return c.copy(
            heartbeat = reportTarget() ?: trackTarget ?: heartbeat,
            reportsEnabled = null,
            trackLocation = null,
            trackTarget = null,
        )
    }
}

/** App updates are checked at most twice a day. */
const val MIN_UPDATE_CHECK_HOURS = 12

/** Choices for [LauncherConfig.textSizePercent] and [LauncherConfig.tileSpacing]. */
val TextSizes: List<Int> = listOf(85, 100, 115, 130, 150)
val TileSpacings: List<Int> = listOf(0, 4, 8, 12, 16, 24)

/** Palette offered in settings: high contrast, readable with white text. */
val TileColors: List<Long> = listOf(
    0xFF2E7D32, // green
    0xFF1565C0, // blue
    0xFFC62828, // red
    0xFFEF6C00, // orange
    0xFF6A1B9A, // purple
    0xFF00838F, // teal
    0xFF4E342E, // brown
    0xFF37474F, // grey
)
