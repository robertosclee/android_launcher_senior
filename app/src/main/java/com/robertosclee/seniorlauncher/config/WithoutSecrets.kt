package com.robertosclee.seniorlauncher.config

import java.net.URL

/** Stands in a saved address for the part that was left out. */
private const val REMOVED = "REMOVED"

/**
 * These settings without anything that gives access to something: the PIN, tokens, access keys and other
 * headers, webhook addresses and shared album links. A new setting with a secret must be added here and in
 * [fillInFrom]. What stays is still personal (names, phone numbers, location, reminders).
 */
fun LauncherConfig.withoutSecrets(): LauncherConfig = copy(
    secretsRemoved = true,
    pin = "",
    sos = sos.copy(telegramToken = ""),
    tiles = tiles.map { tile -> tile.copy(url = tile.url?.let(::withoutLogin)) },
    photoAlbums = emptyList(),
    heartbeat = heartbeat?.withoutSecrets(),
    commands = commands?.withoutSecrets(),
    remoteConfig = remoteConfig?.withoutSecrets(),
    updates = updates?.withoutSecrets(),
    contactPhotoRepo = contactPhotoRepo?.withoutSecrets(),
    settingsRepo = settingsRepo?.withoutSecrets(),
    heartbeatUrl = null,
    trackTarget = null,
)

/**
 * Only the server is kept, because the rest of an address can be the secret (a Home Assistant webhook).
 * Addresses of GitHub's API hold just the repository name. The body can hold anything, so it goes too.
 */
private fun HttpTarget.withoutSecrets(): HttpTarget? {
    val u = runCatching { URL(url.trim()) }.getOrNull()?.takeIf { it.host.isNotEmpty() } ?: return null
    val port = if (u.port == -1) "" else ":${u.port}"
    val path = if (u.host.equals("api.github.com", ignoreCase = true)) u.path else "/$REMOVED"
    return HttpTarget("${u.protocol}://${u.host}$port$path")
}

/** A web page address without user:password@ and without everything from ? or #, where tokens are put. */
private fun withoutLogin(url: String): String {
    val page = url.trim().substringBefore('#').substringBefore('?')
    val start = page.indexOf("://").let { if (it < 0) 0 else it + 3 }
    val server = page.substring(start).substringBefore('/')
    return page.take(start) + server.substringAfterLast('@') + page.substring(start + server.length)
}

/** Puts back what [withoutSecrets] left out, from the settings on this phone. */
internal fun LauncherConfig.fillInFrom(local: LauncherConfig): LauncherConfig {
    if (!secretsRemoved) return this
    val localTiles = local.tiles.associateBy { it.id }
    return copy(
        secretsRemoved = false,
        sos = sos.copy(telegramToken = sos.telegramToken.ifBlank { local.sos.telegramToken }),
        tiles = tiles.map { tile ->
            val url = localTiles[tile.id]?.url
            if (url != null && withoutLogin(url) == tile.url) tile.copy(url = url) else tile
        },
        photoAlbums = photoAlbums.ifEmpty { local.photoAlbums },
        heartbeat = heartbeat.fillInFrom(local.heartbeat),
        commands = commands.fillInFrom(local.commands),
        remoteConfig = remoteConfig.fillInFrom(local.remoteConfig),
        updates = updates.fillInFrom(local.updates),
        contactPhotoRepo = contactPhotoRepo.fillInFrom(local.contactPhotoRepo),
        settingsRepo = settingsRepo.fillInFrom(local.settingsRepo),
    )
}

/** The phone's own address when the file has none, or has the same one with parts left out. */
private fun HttpTarget?.fillInFrom(local: HttpTarget?): HttpTarget? =
    if (this == null || (local != null && local.withoutSecrets() == this)) local else this
