package com.robertosclee.seniorlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.actions.FavoriteContact
import com.robertosclee.seniorlauncher.calls.BadgeCounts
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileColors
import com.robertosclee.seniorlauncher.config.TileType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The phone's starred contacts, re-read every minute so newly starred contacts appear. */
@Composable
fun rememberFavorites(enabled: Boolean): State<List<FavoriteContact>> {
    val context = LocalContext.current
    return produceState(emptyList(), enabled) {
        if (!enabled) {
            value = emptyList()
            return@produceState
        }
        while (true) {
            value = withContext(Dispatchers.IO) {
                runCatching { DeviceQueries.favoriteContacts(context) }.getOrDefault(value)
            }
            delay(60_000)
        }
    }
}

/** Whether [action] can work for this contact (WhatsApp needs a WhatsApp account, a call needs a number). */
fun FavoriteContact.supports(action: ContactAction): Boolean = when (action) {
    ContactAction.PHONE_CALL -> !phoneNumber.isNullOrBlank()
    else -> onWhatsapp
}

/**
 * Everything on the Contacts screen: starred contacts first, then the contacts added in Settings.
 * A starred contact that was also added there with the same method is shown once, as set up there.
 */
fun contactTiles(favorites: List<FavoriteContact>, config: LauncherConfig): List<Tile> {
    val added = config.tiles.filter { it.type == TileType.CONTACT }
    val starred = favoriteTiles(favorites, config).filterNot { fav ->
        added.any { it.contactId == fav.contactId && it.action == fav.action }
    }
    return starred + added
}

/** The same for all tiles of one person. */
fun Tile.person(): Any = contactId ?: phoneNumber?.filter { it.isDigit() }?.takeLast(9) ?: id

/** Missed calls and unread messages of all contacts together; someone with several tiles counts once. */
fun totalBadge(contacts: List<Tile>, badges: Map<String, BadgeCounts>): BadgeCounts {
    val perPerson = contacts.groupBy { it.person() }.values.map { tiles -> tiles.mapNotNull { badges[it.id] } }
    return BadgeCounts(
        missedCalls = perPerson.sumOf { p -> p.maxOfOrNull { it.missedCalls } ?: 0 },
        unreadWhatsapp = perPerson.sumOf { p -> p.maxOfOrNull { it.unreadWhatsapp } ?: 0 },
    )
}

/**
 * One normal 1x1 contact tile per starred contact and chosen way of contacting. The tile shows the
 * photo with the small round icon of the method, and works like any contact tile (tap twice).
 */
fun favoriteTiles(favorites: List<FavoriteContact>, config: LauncherConfig): List<Tile> =
    favorites.flatMapIndexed { i, fav ->
        config.favoriteActionsFor(fav.contactId).filter { fav.supports(it) }.map { action ->
            Tile(
                id = "fav:${fav.contactId}:$action",
                type = TileType.CONTACT,
                label = fav.name,
                contactId = fav.contactId,
                phoneNumber = fav.phoneNumber,
                action = action,
                color = TileColors[i % TileColors.size],
            )
        }
    }
