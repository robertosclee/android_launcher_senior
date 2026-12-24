package com.robertosclee.seniorlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.calls.BadgeCounts
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.delay

private val ContactsColor = Color(0xFF00838F)
private val FilterOff = Color(0xFF3A3A3A)

/** The filter buttons, left to right. */
private val Filters = listOf(
    ContactAction.WHATSAPP_VIDEO to Color(0xFF2E7D32),
    ContactAction.WHATSAPP_CALL to Color(0xFF2E7D32),
    ContactAction.PHONE_CALL to Color(0xFF1565C0),
)

/** Home-screen tile that opens [ContactsScreen] with one tap. */
@Composable
fun ContactsTile(strings: Strings, compact: Boolean, badge: BadgeCounts, onOpen: () -> Unit) {
    OnTile(ContactsColor) { Box(Modifier.fillMaxSize().keyTile(ContactsColor).clickable(onClick = onOpen)) {
        Column(
            Modifier.fillMaxSize().padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.People, null, tint = tileIcon(ContactsColor), modifier = Modifier.fillMaxSize(0.55f))
            Text(
                strings.contacts,
                color = Ink,
                fontSize = if (compact) 16.sp else 22.sp,
                fontFamily = LocalSkin.current.titleFont,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CountBadges(badge, Modifier.align(Alignment.TopStart))
    } }
}

/**
 * All contact tiles, with a big Back bar and three filter buttons on top. A filter shows only the
 * tiles for that way of contacting; tapping it again shows all of them. The screen opens on WhatsApp
 * video, or on all tiles when nobody is set up for that.
 */
@Composable
fun ContactsScreen(
    config: LauncherConfig,
    strings: Strings,
    contacts: List<Tile>,
    badges: Map<String, BadgeCounts>,
    onUsed: (Tile) -> Unit,
    onClose: () -> Unit,
) {
    var filter by remember {
        mutableStateOf(ContactAction.WHATSAPP_VIDEO.takeIf { video -> contacts.any { it.action == video } })
    }
    /** The tile that was tapped once and now waits for a confirming second tap. */
    var armedTileId by remember(filter) { mutableStateOf<String?>(null) }
    LaunchedEffect(armedTileId) {
        if (armedTileId != null) {
            delay(FLIP_TIMEOUT_MS)
            armedTileId = null
        }
    }
    val shown = remember(contacts, filter) { contacts.filter { filter == null || it.action == filter } }
    val gap = config.tileSpacing.dp
    BackHandler(onBack = onClose)

    // The empty pointerInput keeps taps between the buttons from reaching the home screen underneath.
    Column(Modifier.fillMaxSize().screenBackground().pointerInput(Unit) {}) {
        Row(
            Modifier.fillMaxWidth().panelBackground().clickable(onClick = onClose).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = Ink, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Text(strings.back + "   ·   " + strings.contacts, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = gap.coerceAtLeast(4.dp), vertical = 8.dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            Filters.forEach { (action, color) ->
                FilterButton(
                    action = action,
                    // On two lines, so that Chinese words are not split in the middle.
                    label = strings.action(action).replace("WhatsApp ", "WhatsApp\n"),
                    color = if (filter == null || filter == action) color else FilterOff,
                    selected = filter == action,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { filter = if (filter == action) null else action }
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(gap.coerceAtLeast(4.dp))) {
            if (shown.isEmpty()) {
                Text(
                    strings.noContactsHere,
                    color = Ink,
                    fontSize = 24.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
            val entries = shown.map { GridEntry(it.id, it.width, it.height, it) }
            TileGrid(entries, config.columns.coerceIn(1, 4), gap = gap) { entry, cellWidth ->
                val tile = entry.tile ?: return@TileGrid
                TileButton(
                    tile = tile,
                    strings = strings,
                    compact = cellWidth < 110.dp && tile.width == 1,
                    showLabel = config.showTileLabels,
                    armed = armedTileId == tile.id,
                    badge = badges[tile.id] ?: BadgeCounts(),
                    onLaunched = onClose,
                ) {
                    val confirmed = armedTileId == tile.id
                    armedTileId = if (confirmed) null else tile.id
                    if (confirmed) onUsed(tile)
                    confirmed
                }
            }
        }
    }
}

@Composable
private fun FilterButton(
    action: ContactAction,
    label: String,
    color: Color,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) = OnTile(color) {
    Column(
        modifier
            .keyTile(color)
            .then(if (selected) Modifier.border(4.dp, Ink, LocalSkin.current.cardShape) else Modifier)
            .selectable(selected = selected, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(actionIcon(action).first, null, tint = tileIcon(color), modifier = Modifier.size(40.dp))
        Text(
            label,
            color = Ink,
            fontSize = 18.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}
