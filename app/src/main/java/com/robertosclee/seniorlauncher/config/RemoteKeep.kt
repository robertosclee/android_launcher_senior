package com.robertosclee.seniorlauncher.config

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Settings the remote file can never change, whatever is chosen: they decide about the remote file itself, or
 * where the settings of this phone are sent.
 */
private val PhoneOnly = setOf("remoteConfigEnabled", "remoteChoice", "remoteKeep", "settingsRepo", "secretsRemoved")

/** Old settings that are only read to migrate them, see [LauncherConfig.migrated]. */
private val Legacy = setOf("photoFolder", "heartbeatUrl", "reportsEnabled", "trackLocation", "trackTarget", "bigCallButtons")

/**
 * Settings that belong to this phone, so by default they do not follow the remote file: they contain contacts,
 * calendars, apps or folders of this phone, keys, or an address that the family needs to reach it.
 */
val BestKeptOnPhone = setOf(
    "tiles", "calendarHidden",
    "allAppsOnlySelected", "allAppsSelected",
    "showFavorites", "favoriteActionsByContact", "favoriteActions", "contactPhotoRepo",
    "photoFolders",
    "sos",
    "heartbeat", "trackTrustAnyCertificate",
    "commands", "remoteConfig", "updates",
    "pin",
)

/** JSON names of the settings that can be chosen in [LauncherConfig.remoteChoice]. */
val RemoteSettingKeys: List<String> = LauncherConfig.serializer().descriptor.let { d ->
    (0 until d.elementsCount).map(d::getElementName) - PhoneOnly - Legacy
}

/** Whether the remote file may change the setting with this JSON name. */
fun LauncherConfig.followsRemote(key: String): Boolean = remoteChoice[key] ?: (key !in BestKeptOnPhone)

/** These settings, but the ones that do not follow the remote file in [local] are as they are in [local]. */
fun LauncherConfig.keepChosenOf(local: LauncherConfig): LauncherConfig {
    val keep = RemoteSettingKeys.filterNot(local::followsRemote) + PhoneOnly
    val kept = local.toJson().filterKeys { it in keep }
    return ConfigJson.decodeFromJsonElement(LauncherConfig.serializer(), JsonObject(toJson() + kept))
}

internal fun LauncherConfig.toJson(): JsonObject =
    ConfigJson.encodeToJsonElement(LauncherConfig.serializer(), this).jsonObject

/** Stands for a key or PIN in the JSON on the screen. A text that contains it is refused as settings. */
const val HIDDEN_SECRET = "••••••"

/** The settings as JSON to look at; without [showSecrets] the PIN, keys, tokens and header values are hidden. */
fun LauncherConfig.displayJson(showSecrets: Boolean): String {
    val all = toJson()
    return ConfigJson.encodeToString(JsonElement.serializer(), if (showSecrets) all else hideSecrets(all))
}

/** Whether the field with this JSON name is, or consists of, secrets. */
internal fun isSecret(name: String): Boolean = name in setOf("pin", "telegramToken", "keys", "headers")

private fun hideSecrets(element: JsonElement): JsonElement = when (element) {
    is JsonObject -> JsonObject(
        element.mapValues { (name, value) ->
            when {
                !isSecret(name) -> hideSecrets(value)
                value is JsonObject -> JsonObject(value.mapValues { hidden(it.value) })
                else -> hidden(value)
            }
        },
    )
    is JsonArray -> JsonArray(element.map(::hideSecrets))
    else -> element
}

/** Empty values and placeholders such as %AUTHORIZATION are no secret. */
private fun hidden(value: JsonElement): JsonElement {
    val text = (value as? JsonPrimitive)?.contentOrNull
    return if (text.isNullOrBlank() || KeyHeader.entries.any { it.placeholder == text }) value else JsonPrimitive(HIDDEN_SECRET)
}
