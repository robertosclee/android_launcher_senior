package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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

@Composable
fun HomeScreen(config: LauncherConfig, strings: Strings, onOpenSettings: () -> Unit) {
    var askPin by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Color(0xFFF2F2F2))) {
        ClockHeader(strings, onHeld = { askPin = true })

        val columns = config.columns.coerceIn(1, 4)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (config.showWeather) {
                item(key = "weather", span = { GridItemSpan(maxLineSpan) }) {
                    WeatherPanel(config, strings)
                }
            }
            if (config.photoFolder != null) {
                item(key = "photos", span = { GridItemSpan(maxLineSpan) }) {
                    PhotoSlideshow(config, strings, Modifier.fillMaxWidth().height(240.dp))
                }
            }
            if (config.tiles.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        strings.noTilesYet,
                        textAlign = TextAlign.Center,
                        fontSize = 24.sp,
                        modifier = Modifier.padding(32.dp),
                    )
                }
            }
            items(config.tiles, key = { it.id }) { tile -> TileButton(tile, strings) }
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
            .background(HeaderBlue)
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

@Composable
private fun TileButton(tile: Tile, strings: Strings) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { 72.dp.roundToPx() }
    val image: ImageBitmap? = remember(tile.packageName, tile.contactId) {
        when (tile.type) {
            TileType.APP -> tile.packageName?.let { DeviceQueries.appIcon(context, it, iconPx) }
            TileType.CONTACT -> tile.contactId?.let { DeviceQueries.contactPhoto(context, it) }
        }
    }

    Card(
        onClick = {
            TileLauncher.launch(context, tile, strings)?.let { error ->
                Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            }
        },
        colors = CardDefaults.cardColors(containerColor = Color(tile.color)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.aspectRatio(1f),
    ) {
        Column(
            Modifier.fillMaxSize().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(if (tile.type == TileType.CONTACT) CircleShape else RoundedCornerShape(16.dp)),
                    )
                } else {
                    Icon(
                        if (tile.type == TileType.CONTACT) Icons.Filled.Person else Icons.Filled.Apps,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(80.dp),
                    )
                }
                if (tile.type == TileType.CONTACT) ActionBadge(tile.action)
            }
            Text(
                tile.label,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (tile.type == TileType.CONTACT) {
                Text(
                    strings.action(tile.action),
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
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
