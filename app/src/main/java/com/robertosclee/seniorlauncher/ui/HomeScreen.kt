package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date

val DarkBackground = Color(0xFF101010)
val DarkCard = Color(0xFF1E1E1E)
private const val FLIP_TIMEOUT_MS = 10_000L

@Composable
fun HomeScreen(config: LauncherConfig, strings: Strings, onOpenSettings: () -> Unit) {
    var askPin by remember { mutableStateOf(false) }
    /** The tile that was tapped once and now waits for a confirming second tap. */
    var armedTileId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(armedTileId) {
        if (armedTileId != null) {
            delay(FLIP_TIMEOUT_MS)
            armedTileId = null
        }
    }

    Column(Modifier.fillMaxSize().background(DarkBackground)) {
        ClockHeader(strings, onHeld = { askPin = true })

        val columns = config.columns.coerceIn(1, 4)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (config.showWeather) {
                item(key = "weather", span = { GridItemSpan(maxLineSpan) }) {
                    WeatherPanel(config, strings)
                }
            }
            if (config.photoFolders.isNotEmpty()) {
                item(key = "photos", span = { GridItemSpan(maxLineSpan) }) {
                    PhotoSlideshow(config, strings, Modifier.fillMaxWidth().height(240.dp))
                }
            }
            if (config.tiles.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        strings.noTilesYet,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        fontSize = 24.sp,
                        modifier = Modifier.padding(32.dp),
                    )
                }
            }
            items(config.tiles, key = { it.id }) { tile ->
                TileButton(
                    tile = tile,
                    strings = strings,
                    compact = columns >= 4,
                    armed = armedTileId == tile.id,
                    onTap = {
                        if (armedTileId == tile.id) {
                            armedTileId = null
                            true // confirmed: launch
                        } else {
                            armedTileId = tile.id
                            false
                        }
                    },
                )
            }
        }
    }

    if (askPin) {
        PinDialog(
            strings = strings,
            expectedPin = config.pin,
            onSuccess = { askPin = false; onOpenSettings() },
            onDismiss = { askPin = false },
        )
    }
}

/** Big clock and date. Holding it for 3 seconds opens the (PIN-protected) settings. */
@Composable
private fun ClockHeader(strings: Strings, onHeld: () -> Unit) {
    val now by produceState(Date()) {
        while (true) {
            value = Date()
            delay(1_000)
        }
    }
    val timeFormat = remember(strings.locale) { SimpleDateFormat("HH:mm", strings.locale) }
    val dateFormat = remember(strings.locale) { DateFormat.getDateInstance(DateFormat.FULL, strings.locale) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val released = withTimeoutOrNull(3_000) { waitForUpOrCancellation() }
                    if (released == null) onHeld()
                }
            }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(timeFormat.format(now), color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold)
        Text(dateFormat.format(now), color = Color.White, fontSize = 24.sp)
    }
}

/**
 * A square, sharp-edged tile. Contacts show their photo full-size. The first tap turns the
 * tile around to show what will happen; a second tap (within 10 s) does it.
 */
@Composable
private fun TileButton(tile: Tile, strings: Strings, compact: Boolean, armed: Boolean, onTap: () -> Boolean) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { 96.dp.roundToPx() }
    val image: ImageBitmap? = remember(tile.packageName, tile.contactId) {
        when (tile.type) {
            TileType.APP -> tile.packageName?.let { DeviceQueries.appIcon(context, it, iconPx) }
            TileType.CONTACT -> tile.contactId?.let { DeviceQueries.contactPhoto(context, it) }
        }
    }
    val rotation by animateFloatAsState(if (armed) 180f else 0f, animationSpec = tween(400), label = "flip")
    val density = LocalDensity.current.density
    val labelSize = if (compact) 16.sp else 22.sp

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .background(Color(tile.color))
            .clickable {
                if (onTap()) {
                    TileLauncher.launch(context, tile, strings)?.let { error ->
                        Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                    }
                }
            },
    ) {
        if (rotation <= 90f) {
            // ---- front ----
            if (image != null && tile.type == TileType.CONTACT) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(0.55f).align(Alignment.Center).offset(y = (-10).dp),
                )
            } else {
                Icon(
                    if (tile.type == TileType.CONTACT) Icons.Filled.Person else Icons.Filled.Apps,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.fillMaxSize(0.55f).align(Alignment.Center).offset(y = (-10).dp),
                )
            }
            if (tile.type == TileType.CONTACT) {
                Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { ActionBadge(tile.action) }
            }
            Text(
                tile.label,
                color = Color.White,
                fontSize = labelSize,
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
        } else {
            // ---- back: mirrored so it reads correctly after the 180° turn ----
            val (icon, _) = if (tile.type == TileType.CONTACT) actionIcon(tile.action) else (Icons.Filled.Apps to Color.White)
            val hint = when {
                tile.type == TileType.APP -> strings.tapAgainOpen
                tile.action == ContactAction.WHATSAPP_MESSAGE -> strings.tapAgainMessage
                else -> strings.tapAgainCall
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
                    .border(4.dp, Color.White)
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.fillMaxSize(0.35f))
                Text(
                    tile.label,
                    color = Color.White,
                    fontSize = labelSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    hint,
                    color = Color.White,
                    fontSize = if (compact) 12.sp else 16.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = if (compact) 14.sp else 19.sp,
                )
            }
        }
    }
}

/** Small round icon on the contact photo that says what tapping does. */
@Composable
private fun ActionBadge(action: ContactAction) {
    val (icon, bg) = actionIcon(action)
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

private val WhatsAppGreen = Color(0xFF25D366)

fun actionIcon(action: ContactAction): Pair<ImageVector, Color> = when (action) {
    ContactAction.PHONE_CALL -> Icons.Filled.Phone to Color(0xFF1565C0)
    ContactAction.WHATSAPP_CALL -> Icons.Filled.Call to WhatsAppGreen
    ContactAction.WHATSAPP_VIDEO -> Icons.Filled.Videocam to WhatsAppGreen
    ContactAction.WHATSAPP_MESSAGE -> Icons.AutoMirrored.Filled.Chat to WhatsAppGreen
}
