package com.robertosclee.seniorlauncher.ui

import androidx.compose.runtime.CompositionLocalProvider
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.key
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.actions.rememberFlashlight
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.HomeSection
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.PinOff
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.background.SoundOff
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import com.robertosclee.seniorlauncher.calls.BadgeCounts
import com.robertosclee.seniorlauncher.calls.Badges
import com.robertosclee.seniorlauncher.calls.MissedCalls

internal const val FLIP_TIMEOUT_MS = 10_000L

/** [homePresses] goes up each time the Home button is pressed; that closes the Contacts screen. */
@Composable
fun HomeScreen(config: LauncherConfig, strings: Strings, homePresses: Int = 0, onOpenSettings: () -> Unit) {
    var askPin by remember { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var showAgenda by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    var showContacts by remember { mutableStateOf(false) }
    LaunchedEffect(homePresses) { showContacts = false }
    /** The tile that was tapped once and now waits for a confirming second tap. */
    var armedTileId by remember { mutableStateOf<String?>(null) }

    /** Same turn-then-confirm behaviour for the clock, weather, rain and photo cards. */
    val flip = remember { FlipState({ armedTileId }, { armedTileId = it }) }

    LaunchedEffect(armedTileId) {
        if (armedTileId != null) {
            delay(FLIP_TIMEOUT_MS)
            armedTileId = null
        }
    }

    val context = LocalContext.current
    val pinOffUntil = rememberPinOffUntil()
    // Checked at the tap itself: the hour can be over before the screen has noticed.
    val openSettings = { if (PinOff.isActive(context)) onOpenSettings() else askPin = true }
    val unread by Badges.whatsapp.collectAsState()
    var badgeTick by remember { mutableStateOf(0) }
    val missedCalls by MissedCalls.calls.collectAsState()
    val favorites by rememberFavorites(config.showFavorites)
    val contacts = remember(favorites, config) { contactTiles(favorites, config) }
    val homeTiles = remember(config.tiles) { config.tiles.filter { it.type != TileType.CONTACT && it.type != TileType.LOG } }
    val badges by produceState(emptyMap<String, BadgeCounts>(), homeTiles, contacts, unread, badgeTick) {
        while (true) {
            value = withContext(Dispatchers.IO) {
                runCatching { MissedCalls.refresh(context) }
                runCatching { Badges.countsFor(context, contacts + homeTiles, unread) }.getOrDefault(value)
            }
            delay(15_000)
        }
    }

    /** All tiles of this person, so that the number on the Contacts tile goes away too. */
    fun markSeen(isPerson: (Tile) -> Boolean) {
        contacts.filter(isPerson).forEach { Badges.markSeen(context, it.id) }
        badgeTick++
    }

    Column(Modifier.fillMaxSize().screenBackground()) {
        StatusHeader(strings, config, onOpenSettings)
        OfflineBanner(strings)
        LowBatteryBanner(strings, config.lowBatteryPercent)

        // Load the app list and icons in the background now, so the Apps screen opens at once.
        val appIconPx = with(LocalDensity.current) { APP_ICON_SIZE.roundToPx() }
        LaunchedEffect(Unit) { com.robertosclee.seniorlauncher.actions.AppCache.refresh(context, appIconPx) }

        val columns = config.columns.coerceIn(1, 4)
        val gap = config.tileSpacing.dp
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(gap.coerceAtLeast(4.dp)),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            val photoInGrid = config.photoFolders.isNotEmpty() && config.photoWidth in 1 until columns + 1
            // A missed call takes the place of the photos. Its two buttons do not fit in a very small slideshow.
            val missed = missedCalls.firstOrNull()
            val photoEntry = GridEntry(
                PHOTO_KEY,
                if (missed == null) config.photoWidth else maxOf(config.photoWidth, if (columns > 3) 3 else 2),
                if (missed == null) config.photoHeight.coerceIn(1, 4) else config.photoHeight.coerceIn(2, 4),
                null,
            )
            val missedTile: @Composable (Modifier) -> Unit = { modifier ->
                if (missed != null) MissedCallTile(missed, missedCalls.size - 1, strings, flip, modifier) {
                    MissedCalls.clear(context, missed.person)
                    markSeen { missed.isFrom(it) }
                }
            }
            // Also with only starred contacts switched on: the list of those is still loading at first.
            val hasContacts = contacts.isNotEmpty() || config.showFavorites
            val tileContent: @Composable (GridEntry, Dp) -> Unit = { entry, cellWidth ->
                val tile = entry.tile
                if (entry.key == CONTACTS_KEY) {
                    ContactsTile(strings, compact = cellWidth < 110.dp, badge = totalBadge(contacts, badges)) { showContacts = true }
                } else if (tile == null && missed != null) {
                    missedTile(Modifier.fillMaxSize())
                } else if (tile == null) {
                    PhotoSlideshow(config, strings, flip, Modifier.fillMaxSize())
                } else if (tile.type == TileType.CALENDAR) {
                    CalendarTile(tile, config, strings, compact = cellWidth < 110.dp, onOpen = { showAgenda = true })
                } else {
                    TileButton(
                        tile = tile,
                        strings = strings,
                        compact = cellWidth < 110.dp && tile.width == 1,
                        showLabel = config.showTileLabels,
                        armed = armedTileId == tile.id,
                        badge = badges[tile.id] ?: BadgeCounts(),
                        onTap = {
                            if (armedTileId == tile.id) {
                                armedTileId = null
                                Badges.markSeen(context, tile.id)
                                badgeTick++
                                true // confirmed: launch
                            } else {
                                armedTileId = tile.id
                                false
                            }
                        },
                    )
                }
            }
            // A slideshow narrower than the screen, and the Contacts tile that always comes right
            // after the photos, join the first tile grid that follows.
            val waiting = mutableListOf<GridEntry>()
            fun gridEntries(tiles: List<Tile>): List<GridEntry> =
                (waiting + tiles.map { GridEntry(it.id, it.width, it.height, it) }).also { waiting.clear() }

            for (section in config.sections()) {
                // Under a full-width slideshow nothing may come between the photos and the Contacts tile.
                if (!photoInGrid && section != HomeSection.TILES && waiting.isNotEmpty()) {
                    TileGrid(gridEntries(emptyList()), columns, gap = gap, content = tileContent)
                }
                when (section) {
                    HomeSection.CLOCK_WEATHER -> WeatherPanel(config, strings, flip, onClockHeld = openSettings)
                    HomeSection.PHOTOS -> {
                        if (photoInGrid) {
                            waiting += photoEntry
                        } else if (missed != null) {
                            missedTile(Modifier.fillMaxWidth().heightIn(min = 240.dp))
                        } else if (config.photoFolders.isNotEmpty()) {
                            PhotoSlideshow(config, strings, flip, Modifier.fillMaxWidth().height(240.dp))
                        }
                        if (hasContacts) waiting += GridEntry(CONTACTS_KEY, 1, 1, null)
                    }
                    HomeSection.FAVORITES -> {} // not in sections() any more
                    HomeSection.TILES -> {
                        if (homeTiles.isEmpty() && !hasContacts) {
                            Text(
                                strings.noTilesYet,
                                color = Ink,
                                textAlign = TextAlign.Center,
                                fontSize = 24.sp,
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                            )
                        }
                        val entries = gridEntries(homeTiles)
                        if (entries.isNotEmpty()) TileGrid(entries, columns, gap = gap, content = tileContent)
                    }
                    HomeSection.BUTTONS -> BottomButtons(config, strings, gap, onAllApps = { showAllApps = true })
                }
            }
            // Photos placed last, with no tile grid after them.
            if (waiting.isNotEmpty()) TileGrid(gridEntries(emptyList()), columns, gap = gap, content = tileContent)
        }

        // Below the scrolling part, so it is always in view.
        if (pinOffUntil != null) {
            Column(Modifier.padding(gap.coerceAtLeast(4.dp)), verticalArrangement = Arrangement.spacedBy(gap)) {
                // The log is for the one who looks after the phone, so it only shows together with this button.
                config.tiles.firstOrNull { it.type == TileType.LOG }?.let {
                    LogTile(it, strings, Modifier.fillMaxWidth(), onOpen = { showLog = true })
                }
                HalfButton(
                    Icons.Filled.Settings,
                    strings.settings,
                    Modifier.fillMaxWidth(),
                    color = SettingsButtonColor,
                    onClick = openSettings,
                )
            }
        }
    }

    if (showAllApps) {
        AllAppsScreen(config, strings, onClose = { showAllApps = false })
    }

    if (showAgenda) {
        AgendaScreen(config, strings, onClose = { showAgenda = false })
    }

    if (showLog) {
        LogScreen(strings, onClose = { showLog = false })
    }

    if (showContacts) {
        ContactsScreen(
            config = config,
            strings = strings,
            contacts = contacts,
            badges = badges,
            onUsed = { used ->
                MissedCalls.called(context, used)
                markSeen { it.person() == used.person() }
            },
            onClose = { showContacts = false },
        )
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

/** Until when the settings open without PIN, or null. Goes back to null by itself when the hour is over. */
@Composable
internal fun rememberPinOffUntil(): Long? {
    val context = LocalContext.current
    // Timers stand still while the phone sleeps, so also look when the screen comes back.
    LifecycleResumeEffect(Unit) {
        PinOff.isActive(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) {
            PinOff.isActive(context)
            delay(10_000)
        }
    }
    return PinOff.until.collectAsState().value
}

/** Flashlight and "All apps" next to each other, and "Sound off" below them: its text needs the full width. */
@Composable
private fun BottomButtons(config: LauncherConfig, strings: Strings, gap: Dp, onAllApps: () -> Unit) {
    val torch = if (config.showFlashlight) rememberFlashlight() else null
    val buttons = listOfNotNull<@Composable (Modifier) -> Unit>(
        torch?.let {
            { modifier ->
                HalfButton(
                    if (it.on) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                    strings.flashlight,
                    modifier,
                    color = if (it.on) FlashlightColor else ButtonColor,
                    on = it.on,
                    onClick = it::toggle,
                )
            }
        },
        if (config.showBottomButtons && !config.kioskMode) {
            { modifier -> HalfButton(Icons.Filled.Apps, strings.allApps, modifier, onClick = onAllApps) }
        } else null,
    )
    if (buttons.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(gap)) { buttons.forEach { it(Modifier.weight(1f)) } }
    // Also shown when the button is switched off in settings while the sound is still off.
    val soundOffUntil by SoundOff.until.collectAsState()
    if (config.showSoundOff || soundOffUntil != null) SoundOffButton(config, strings, soundOffUntil)
}

/** One tap: sound off for an hour. Then it shows when the sound comes back; another tap brings it back now. */
@Composable
private fun SoundOffButton(config: LauncherConfig, strings: Strings, until: Long?) {
    val context = LocalContext.current
    val timeFormat = timePattern(LocalUse24Hour.current, strings.locale)
    HalfButton(
        if (until != null) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
        if (until != null) strings.soundOffUntil.format(formatTime(until, timeFormat, strings.locale)) else strings.soundOff,
        Modifier.fillMaxWidth(),
        color = if (until != null) SoundOffColor else ButtonColor,
        on = until != null,
        onClick = {
            if (until != null) {
                SoundOff.stop(context, config)
            } else if (!SoundOff.start(context, config)) {
                Toast.makeText(context, strings.soundOffFailed, Toast.LENGTH_LONG).show()
            }
        },
    )
}

private val ButtonColor = Color(0xFF3A3A3A)
private val FlashlightColor = Color(0xFFB26A00)
private val SoundOffColor = Color(0xFFB3261E)
private val SettingsButtonColor = Color(0xFF1565C0)

/** Half-height wide button under the tiles. [on] is for switches: whether it is on now. */
@Composable
private fun HalfButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    color: Color = ButtonColor,
    on: Boolean? = null,
    onClick: () -> Unit,
) = OnTile(color) {
    Row(
        modifier
            .height(64.dp + KeyEdge)
            .keyTile(color)
            .then(if (on != null) Modifier.semantics { toggleableState = ToggleableState(on) } else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Ink, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * Masonry-style grid: each tile takes width x height cells and is put in the first free spot
 * (scanning left-to-right, top-to-bottom), so smaller tiles fill the gaps next to big ones.
 */
@Composable
internal fun TileGrid(
    tiles: List<GridEntry>,
    columns: Int,
    gap: Dp,
    content: @Composable (GridEntry, Dp) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = (maxWidth - gap * (columns - 1)) / columns
        val placements = remember(tiles, columns) { packTiles(tiles, columns) }
        val rows = placements.maxOfOrNull { it.row + it.h } ?: 0
        val totalHeight = if (rows == 0) 0.dp else cell * rows + gap * (rows - 1)
        Box(Modifier.fillMaxWidth().height(totalHeight)) {
            for (p in placements) {
                key(p.tile.key) {
                    Box(
                        Modifier
                            .offset(x = (cell + gap) * p.col, y = (cell + gap) * p.row)
                            .size(width = cell * p.w + gap * (p.w - 1), height = cell * p.h + gap * (p.h - 1)),
                    ) { content(p.tile, cell) }
                }
            }
        }
    }
}

private const val PHOTO_KEY = "__photos__"
private const val CONTACTS_KEY = "__contacts__"

/** Something in the grid: a tile, or (tile == null) the photo slideshow or the Contacts tile. */
internal data class GridEntry(val key: String, val width: Int, val height: Int, val tile: Tile?)

private data class Placement(val tile: GridEntry, val row: Int, val col: Int, val w: Int, val h: Int)

private fun packTiles(tiles: List<GridEntry>, columns: Int): List<Placement> {
    val taken = mutableListOf<BooleanArray>()
    fun free(r: Int, c: Int, w: Int, h: Int): Boolean {
        for (rr in r until r + h) {
            if (rr >= taken.size) continue
            for (cc in c until c + w) if (taken[rr][cc]) return false
        }
        return true
    }
    val result = mutableListOf<Placement>()
    for (t in tiles) {
        val w = t.width.coerceIn(1, columns)
        val h = t.height.coerceIn(1, 4)
        var row = 0
        var col = -1
        while (col < 0) {
            col = (0..columns - w).firstOrNull { free(row, it, w, h) } ?: -1
            if (col < 0) row++
        }
        while (taken.size < row + h) taken += BooleanArray(columns)
        for (rr in row until row + h) for (cc in col until col + w) taken[rr][cc] = true
        result += Placement(t, row, col, w, h)
    }
    return result
}

/**
 * A rounded tile that looks like a pressable key. Contacts show their photo full-size. The first tap turns the
 * tile around to show what will happen; a second tap (within 10 s) does it.
 */
@Composable
internal fun TileButton(
    tile: Tile,
    strings: Strings,
    compact: Boolean,
    showLabel: Boolean,
    armed: Boolean,
    badge: BadgeCounts,
    onLaunched: () -> Unit = {},
    onTap: () -> Boolean,
) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { 96.dp.roundToPx() }
    val image: ImageBitmap? = remember(tile.packageName, tile.contactId) {
        when (tile.type) {
            TileType.APP -> tile.packageName?.let { DeviceQueries.appIcon(context, it, iconPx) }
            TileType.CONTACT -> tile.contactId?.let { DeviceQueries.contactPhoto(context, it) }
            TileType.WEB, TileType.SOS, TileType.CALENDAR, TileType.LOG -> null
        }
    }
    val rotation by animateFloatAsState(if (armed) 180f else 0f, animationSpec = tween(400), label = "flip")
    val density = LocalDensity.current.density
    val labelSize = if (compact) 16.sp else 22.sp
    // SOS is a solid tile in every theme, so its text colour can differ from the other tiles'.
    val skin = LocalSkin.current.let { if (tile.type == TileType.SOS) it.onStrong() else it.onTile(Color(tile.color)) }

    CompositionLocalProvider(LocalSkin provides skin) { Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .keyTile(Color(tile.color), strong = tile.type == TileType.SOS)
            .clickable {
                if (onTap()) {
                    val error = TileLauncher.launch(context, tile, strings)
                    if (error == null) onLaunched() else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                }
            },
    ) {
        if (rotation <= 90f) {
            // ---- front ----
            if (tile.type == TileType.SOS) {
                Text(
                    "SOS",
                    color = Ink,
                    fontSize = if (compact) 34.sp else 52.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else if (image != null && tile.type == TileType.CONTACT) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = skin.imageFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    colorFilter = skin.imageFilter,
                    modifier = Modifier.fillMaxSize(0.55f).align(Alignment.Center).offset(y = (-10).dp),
                )
            } else {
                Icon(
                    when (tile.type) {
                        TileType.CONTACT -> Icons.Filled.Person
                        TileType.WEB -> Icons.Filled.Info
                        TileType.APP, TileType.SOS, TileType.CALENDAR, TileType.LOG -> Icons.Filled.Apps
                    },
                    contentDescription = null,
                    tint = tileIcon(Color(tile.color)),
                    modifier = Modifier.fillMaxSize(0.55f).align(Alignment.Center).offset(y = (-10).dp),
                )
            }
            if (tile.type == TileType.CONTACT) {
                Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { ActionBadge(tile.action) }
            }
            CountBadges(badge, Modifier.align(Alignment.TopStart))
            if (showLabel) Text(
                tile.label,
                color = Ink,
                fontSize = labelSize,
                fontFamily = skin.titleFont,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(skin.labelStrip)
                    .padding(vertical = 4.dp, horizontal = 2.dp),
            )
        } else {
            // ---- back: mirrored so it reads correctly after the 180° turn ----
            val icon = when (tile.type) {
                TileType.CONTACT -> actionIcon(tile.action).first
                TileType.WEB -> Icons.Filled.Info
                TileType.APP, TileType.CALENDAR, TileType.LOG -> Icons.Filled.Apps
                TileType.SOS -> Icons.Filled.Warning
            }
            val hint = when {
                tile.type == TileType.SOS -> strings.sosHint
                tile.type != TileType.CONTACT -> strings.tapAgainOpen
                tile.action == ContactAction.WHATSAPP_MESSAGE -> strings.tapAgainMessage
                else -> strings.tapAgainCall
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
                    .border(4.dp, Ink, LocalSkin.current.backShape)
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                Icon(icon, contentDescription = null, tint = tileIcon(Color(tile.color)), modifier = Modifier.fillMaxSize(0.35f))
                Text(
                    tile.label,
                    color = Ink,
                    fontSize = labelSize,
                    fontFamily = skin.titleFont,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    hint,
                    color = Ink,
                    fontSize = if (compact) 12.sp else 16.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = if (compact) 14.sp else 19.sp,
                )
            }
        }
    } }
}

/** Missed calls and unread messages, for the top left corner of a tile. */
@Composable
internal fun CountBadges(badge: BadgeCounts, modifier: Modifier) {
    Column(modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (badge.missedCalls > 0) CountBadge(badge.missedCalls, Icons.AutoMirrored.Filled.PhoneMissed, Color(0xFFD50000))
        if (badge.unreadWhatsapp > 0) CountBadge(badge.unreadWhatsapp, Icons.AutoMirrored.Filled.Chat, Color(0xFF25D366))
    }
}

/** Missed calls / unread messages: coloured pill with an icon and the number. */
@Composable
private fun CountBadge(count: Int, icon: ImageVector, color: Color) {
    Row(
        Modifier
            .clip(RoundedCornerShape(17.dp))
            .background(color)
            .border(2.dp, Color.White, RoundedCornerShape(17.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(3.dp))
        Text(if (count > 99) "99+" else count.toString(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/** Small round icon on the contact photo that says what tapping does. */
@Composable
private fun ActionBadge(action: ContactAction) {
    val (icon, bg) = actionIcon(action)
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(if (LocalSkin.current.mono) Ink else bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (LocalSkin.current.mono) LocalSkin.current.background else Color.White, modifier = Modifier.size(22.dp))
    }
}

private val WhatsAppGreen = Color(0xFF25D366)

fun actionIcon(action: ContactAction): Pair<ImageVector, Color> = when (action) {
    ContactAction.PHONE_CALL -> Icons.Filled.Phone to Color(0xFF1565C0)
    ContactAction.WHATSAPP_CALL -> Icons.Filled.Call to WhatsAppGreen
    ContactAction.WHATSAPP_VIDEO -> Icons.Filled.Videocam to WhatsAppGreen
    ContactAction.WHATSAPP_MESSAGE -> Icons.AutoMirrored.Filled.Chat to WhatsAppGreen
}
