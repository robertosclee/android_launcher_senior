package com.robertosclee.seniorlauncher.config

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** Settings the remote file can never change, whatever is chosen: they decide about the remote file itself. */
private val PhoneOnly = setOf("remoteConfigEnabled", "remoteKeep")

/** Old settings that are only read to migrate them, see [LauncherConfig.migrated]. */
private val Legacy = setOf("photoFolder", "heartbeatUrl", "reportsEnabled", "trackLocation", "trackTarget", "bigCallButtons")

/** JSON names of the settings that can be put in [LauncherConfig.remoteKeep]. */
val RemoteSettingKeys: List<String> = LauncherConfig.serializer().descriptor.let { d ->
    (0 until d.elementsCount).map(d::getElementName) - PhoneOnly - Legacy
}

/** These settings, but with the ones in [LauncherConfig.remoteKeep] of [local] as they are in [local]. */
fun LauncherConfig.keepChosenOf(local: LauncherConfig): LauncherConfig {
    val keep = local.remoteKeep.toSet() + PhoneOnly
    val kept = local.toJson().filterKeys { it in keep }
    return ConfigJson.decodeFromJsonElement(LauncherConfig.serializer(), JsonObject(toJson() + kept))
}

private fun LauncherConfig.toJson(): JsonObject =
    ConfigJson.encodeToJsonElement(LauncherConfig.serializer(), this).jsonObject

/** Stands for a key or PIN in the JSON on the screen. A text that contains it is refused as settings. */
const val HIDDEN_SECRET = "••••••"

/** The settings as JSON to look at; without [showSecrets] the PIN, keys, tokens and header values are hidden. */
fun LauncherConfig.displayJson(showSecrets: Boolean): String {
    val all = toJson()
    return ConfigJson.encodeToString(JsonElement.serializer(), if (showSecrets) all else hideSecrets(all))
}

private fun hideSecrets(element: JsonElement): JsonElement = when (element) {
    is JsonObject -> JsonObject(
        element.mapValues { (name, value) ->
            when {
                name == "pin" || name == "telegramToken" -> hidden(value)
                (name == "keys" || name == "headers") && value is JsonObject -> JsonObject(value.mapValues { hidden(it.value) })
                else -> hideSecrets(value)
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
