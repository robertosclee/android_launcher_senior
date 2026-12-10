package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.actions.FavoriteContact
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Key used in the home screen's "armed" state for one favourite's button. */
private fun favKey(contactId: Long, action: ContactAction) = "fav:$contactId:$action"

/**
 * The phone's starred contacts: photo + name, and under it one big button per chosen way of
 * contacting (phone, WhatsApp call / video / message). Like the tiles, the first tap on a button
 * arms it and a second tap within 10 s does it.
 */
@Composable
fun FavoritesSection(
    config: LauncherConfig,
    strings: Strings,
    armedKey: String?,
    onArm: (String?) -> Unit,
) {
    val context = LocalContext.current
    val favorites by produceState(emptyList<FavoriteContact>()) {
        while (true) {
            value = withContext(Dispatchers.IO) {
                runCatching { DeviceQueries.favoriteContacts(context) }.getOrDefault(value)
            }
            delay(60_000) // picks up newly starred contacts without a restart
        }
    }
    val shown = favorites.mapNotNull { fav ->
        val actions = config.favoriteActions.filter { action ->
            when (action) {
                ContactAction.PHONE_CALL -> !fav.phoneNumber.isNullOrBlank()
                else -> fav.onWhatsapp
            }
        }
        if (actions.isEmpty()) null else fav to actions
    }
    if (shown.isEmpty()) return

    val columns = config.columns.coerceIn(1, 4)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (fav, actions) ->
                    FavoriteCard(
                        fav = fav,
                        actions = actions,
                        strings = strings,
                        compact = columns >= 3,
                        armedKey = armedKey,
                        onTap = { action ->
                            val key = favKey(fav.contactId, action)
                            if (armedKey == key) {
                                onArm(null)
                                val tile = Tile(
                                    id = key,
                                    type = TileType.CONTACT,
                                    label = fav.name,
                                    contactId = fav.contactId,
                                    phoneNumber = fav.phoneNumber,
                                    action = action,
                                )
                                TileLauncher.launch(context, tile, strings)?.let {
                                    Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                                }
                            } else {
                                onArm(key)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun FavoriteCard(
    fav: FavoriteContact,
    actions: List<ContactAction>,
    strings: Strings,
    compact: Boolean,
    armedKey: String?,
    onTap: (ContactAction) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val photo = remember(fav.contactId) { DeviceQueries.contactPhoto(context, fav.contactId) }
    val armedAction = actions.firstOrNull { favKey(fav.contactId, it) == armedKey }

    Column(modifier.background(DarkCard)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFF37474F))) {
            if (photo != null) {
                Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(
                    Icons.Filled.Person,
                    null,
                    tint = Color.White,
                    modifier = Modifier.fillMaxSize(0.6f).align(Alignment.Center),
                )
            }
            Text(
                fav.name,
                color = Color.White,
                fontSize = if (compact) 16.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(vertical = 4.dp, horizontal = 2.dp),
            )
            if (armedAction != null) {
                // Armed: say what the second tap will do, over the photo.
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.75f))
                        .border(4.dp, Color.White)
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Icon(actionIcon(armedAction).first, null, tint = Color.White, modifier = Modifier.fillMaxSize(0.35f))
                    Text(
                        if (armedAction == ContactAction.WHATSAPP_MESSAGE) strings.tapAgainMessage else strings.tapAgainCall,
                        color = Color.White,
                        fontSize = if (compact) 12.sp else 16.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = if (compact) 14.sp else 19.sp,
                    )
                }
            }
        }
        // Two buttons per row at most, so they stay big enough to hit.
        actions.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth()) {
                pair.forEach { action ->
                    val (icon, bg) = actionIcon(action)
                    val armed = action == armedAction
                    Box(
                        Modifier
                            .weight(1f)
                            .height(if (compact) 52.dp else 64.dp)
                            .background(bg)
                            .then(if (armed) Modifier.border(4.dp, Color.White) else Modifier)
                            .clickable { onTap(action) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, strings.action(action), tint = Color.White, modifier = Modifier.size(if (compact) 30.dp else 40.dp))
                    }
                }
            }
        }
    }
}
