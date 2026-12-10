package com.robertosclee.seniorlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.actions.FavoriteContact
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
