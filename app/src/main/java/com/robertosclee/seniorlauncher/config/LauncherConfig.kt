package com.robertosclee.seniorlauncher.config

import kotlinx.serialization.Serializable

@Serializable
enum class Language { EN, NL, ZH_HANS, ZH_HANT }

@Serializable
enum class TileType { APP, CONTACT }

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
    /** CONTACT: phone number, ideally international (+31...). */
    val phoneNumber: String? = null,
    val action: ContactAction = ContactAction.PHONE_CALL,
    /** ARGB tile colour. */
    val color: Long = 0xFF2E7D32,
)

@Serializable
data class LauncherConfig(
    val language: Language = Language.ZH_HANT,
    val columns: Int = 2,
    /** PIN that guards the settings screen. */
    val pin: String = "1234",
    val tiles: List<Tile> = emptyList(),
    // --- photos ---
    /** Storage Access Framework tree URI of the folder with photos. */
    val photoFolder: String? = null,
    /** App opened when the slideshow is tapped (e.g. Google Photos / Gallery). */
    val photoAppPackage: String? = null,
    val photoIntervalSeconds: Int = 10,
    // --- weather ---
    val showWeather: Boolean = true,
    /** true: use the phone's location; false (or no fix yet): use latitude/longitude below. */
    val useDeviceLocation: Boolean = true,
    val latitude: Double? = null,
    val longitude: Double? = null,
    // --- hourly maintenance ---
    /** Ring, notification, media and call volume are reset to this every hour. */
    val volumePercent: Int = 80,
    /** Status JSON is POSTed here every hour (e.g. a Home Assistant webhook). Empty = off. */
    val heartbeatUrl: String? = null,
    /** Only works when the app is device owner: block airplane mode / mobile-network / Wi-Fi changes. */
    val lockConnectivity: Boolean = true,
)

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
