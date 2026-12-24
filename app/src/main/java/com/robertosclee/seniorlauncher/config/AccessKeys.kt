package com.robertosclee.seniorlauncher.config

import kotlinx.serialization.Serializable
import java.net.URL

/** Secrets of one [HttpTarget], kept apart from its JSON so that the JSON can be shown or shared. */
@Serializable
data class AccessKeys(
    val cfClientId: String = "",
    val cfClientSecret: String = "",
    /** Whole header value, e.g. "Bearer abc". */
    val authorization: String = "",
) {
    operator fun get(header: KeyHeader): String = when (header) {
        KeyHeader.CF_CLIENT_ID -> cfClientId
        KeyHeader.CF_CLIENT_SECRET -> cfClientSecret
        KeyHeader.AUTHORIZATION -> authorization
    }

    fun with(header: KeyHeader, value: String): AccessKeys = when (header) {
        KeyHeader.CF_CLIENT_ID -> copy(cfClientId = value)
        KeyHeader.CF_CLIENT_SECRET -> copy(cfClientSecret = value)
        KeyHeader.AUTHORIZATION -> copy(authorization = value)
    }

    fun trimmed() = AccessKeys(cfClientId.trim(), cfClientSecret.trim(), authorization.trim())

    fun isEmpty(): Boolean = KeyHeader.entries.all { this[it].isBlank() }
}

/** The request headers that have their own field, and the text that stands for them in the JSON. */
enum class KeyHeader(val header: String, val placeholder: String) {
    CF_CLIENT_ID("CF-Access-Client-Id", "%CF_ACCESS_CLIENT_ID"),
    CF_CLIENT_SECRET("CF-Access-Client-Secret", "%CF_ACCESS_CLIENT_SECRET"),
    AUTHORIZATION("Authorization", "%AUTHORIZATION");

    companion object {
        fun of(name: String): KeyHeader? = entries.firstOrNull { it.header.equals(name.trim(), ignoreCase = true) }
    }
}

private fun isPlaceholder(key: KeyHeader, value: String) = value.trim() == key.placeholder

/**
 * The headers to really send. A filled-in key is always sent, also when the JSON has another value
 * or does not mention the header. A placeholder without a key is left out.
 */
fun HttpTarget.requestHeaders(): Map<String, String> {
    val keys = keys ?: AccessKeys()
    val own = headers.filter { (name, value) ->
        val key = KeyHeader.of(name)
        key == null || (keys[key].isBlank() && !isPlaceholder(key, value))
    }
    return own + KeyHeader.entries.filter { keys[it].isNotBlank() }.associate { it.header to keys[it].trim() }
}

/** The real keys written in the JSON; empty where it has none or only a placeholder. */
fun HttpTarget.keysInHeaders(): AccessKeys =
    headers.entries.fold(AccessKeys()) { found, (name, value) ->
        val key = KeyHeader.of(name)
        if (key == null || isPlaceholder(key, value)) found else found.with(key, value.trim())
    }

/** The same target with placeholders instead of the keys in its JSON. */
fun HttpTarget.withPlaceholders(): HttpTarget =
    copy(headers = headers.mapValues { (name, value) -> KeyHeader.of(name)?.placeholder ?: value })

/**
 * For settings that come from a file: keys the file does not give are kept from the phone. A real
 * key in the file wins, and goes to the field when the phone uses the field for it. Nothing is kept
 * when the file points to another server, which must not receive this server's keys.
 */
fun HttpTarget.keepKeysOf(local: HttpTarget?): HttpTarget {
    val localKeys = local?.keys ?: return this
    if (origin(url) == null || origin(url) != origin(local.url)) return this
    val inFile = keysInHeaders()
    val merged = KeyHeader.entries.fold(keys ?: AccessKeys()) { result, key ->
        when {
            result[key].isNotBlank() || localKeys[key].isBlank() -> result
            inFile[key].isNotBlank() -> result.with(key, inFile[key])
            else -> result.with(key, localKeys[key])
        }
    }
    return copy(
        headers = headers.mapValues { (name, value) ->
            KeyHeader.of(name)?.takeIf { merged[it].isNotBlank() }?.placeholder ?: value
        },
        keys = merged.takeUnless { it.isEmpty() },
    )
}

private fun origin(url: String): String? = runCatching {
    val u = URL(url.trim())
    "${u.protocol}://${u.host.lowercase()}:${if (u.port == -1) u.defaultPort else u.port}"
}.getOrNull()

/** [keepKeysOf] for every address in the settings, and the other secrets when the file was saved without them. */
fun LauncherConfig.keepKeysOf(local: LauncherConfig): LauncherConfig = fillInFrom(local).keepAddressKeysOf(local)

private fun LauncherConfig.keepAddressKeysOf(local: LauncherConfig): LauncherConfig = copy(
    // Never without a PIN.
    pin = pin.ifBlank { local.pin },
    heartbeat = heartbeat?.keepKeysOf(local.heartbeat),
    commands = commands?.keepKeysOf(local.commands),
    remoteConfig = remoteConfig?.keepKeysOf(local.remoteConfig),
    updates = updates?.keepKeysOf(local.updates),
    contactPhotoRepo = contactPhotoRepo?.keepKeysOf(local.contactPhotoRepo),
    settingsRepo = settingsRepo?.keepKeysOf(local.settingsRepo),
)
