package com.robertosclee.seniorlauncher.ui

import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
import android.os.Build
import com.robertosclee.seniorlauncher.config.AppTheme
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.background.DeviceOwner
import com.robertosclee.seniorlauncher.background.GuardianService
import com.robertosclee.seniorlauncher.weather.LatLon
import com.robertosclee.seniorlauncher.weather.WeatherRepository
import com.robertosclee.seniorlauncher.background.LocationTracker
import com.robertosclee.seniorlauncher.background.Maintenance
import com.robertosclee.seniorlauncher.background.Permissions
import com.robertosclee.seniorlauncher.config.AccessKeys
import com.robertosclee.seniorlauncher.config.HttpTarget
import com.robertosclee.seniorlauncher.config.KeyHeader
import com.robertosclee.seniorlauncher.config.keysInHeaders
import com.robertosclee.seniorlauncher.config.withPlaceholders
import com.robertosclee.seniorlauncher.background.Scheduler
import com.robertosclee.seniorlauncher.actions.InstalledApp
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.ColorMode
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.Language
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.PinOff
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TextSizes
import com.robertosclee.seniorlauncher.config.TileColors
import com.robertosclee.seniorlauncher.config.TileSpacings
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.i18n.SettingsBackupStrings
import com.robertosclee.seniorlauncher.i18n.SettingsHelp
import com.robertosclee.seniorlauncher.i18n.ContactPhotoStrings
import com.robertosclee.seniorlauncher.i18n.RemoteChoiceStrings
import com.robertosclee.seniorlauncher.i18n.SharedAlbumStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import java.util.UUID
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.robertosclee.seniorlauncher.background.RemoteConfigSync
import com.robertosclee.seniorlauncher.background.Updater
import com.robertosclee.seniorlauncher.background.WifiHelper
import com.robertosclee.seniorlauncher.background.HttpTester
import com.robertosclee.seniorlauncher.background.TestKind
import com.robertosclee.seniorlauncher.calendar.CalendarSource
import com.robertosclee.seniorlauncher.config.Reminder
import com.robertosclee.seniorlauncher.i18n.CalendarStrings

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun SettingsScreen(
    config: LauncherConfig,
    strings: Strings,
    repo: ConfigRepository,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<Tile?>(null) }
    var pickingApp by remember { mutableStateOf(false) }
    var choosingAllApps by remember { mutableStateOf(false) }
    /** Which setting the app picker fills in: "photo", "weather" or "rain". */
    var appPickTarget by remember { mutableStateOf<String?>(null) }
    var latText by remember(config.latitude) { mutableStateOf(config.latitude?.toString() ?: "") }
    var wakeText by remember(config.wakeTime) { mutableStateOf(config.wakeTime) }
    var sleepText by remember(config.sleepTime) { mutableStateOf(config.sleepTime) }
    var isOwner by remember { mutableStateOf(DeviceOwner.isOwner(context)) }
    var lonText by remember(config.longitude) { mutableStateOf(config.longitude?.toString() ?: "") }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var remoteResult by remember { mutableStateOf(RemoteConfigSync.lastResult(context)) }
    var updateResult by remember { mutableStateOf(Updater.lastResult(context)) }
    var trackResult by remember { mutableStateOf(LocationTracker.lastResult(context)) }
    val scope = rememberCoroutineScope()
    /** Full report of the last "Test" request; shown in a window while not null. */
    var testResult by remember { mutableStateOf<String?>(null) }
    val runTest: (TestKind, HttpTarget) -> Unit = { kind, target ->
        testResult = strings.testing
        scope.launch { testResult = HttpTester.run(context, kind, target) }
    }
    val h: (String) -> String? = { SettingsHelp.text(strings.locale, it) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(SettingsTab.LOOK) }
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    /** Chosen from the search results, until it was shown. */
    var found by remember { mutableStateOf<SearchableSetting?>(null) }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            // Keep read access after a reboot.
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            repo.update { it.copy(photoFolders = (it.photoFolders + uri.toString()).distinct()) }
        }
    }
    var pinText by remember(config.pin) { mutableStateOf(config.pin) }

    val pickContact = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        val picked = uri?.let { DeviceQueries.readPickedContact(context, it) } ?: return@rememberLauncherForActivityResult
        editing = Tile(
            id = UUID.randomUUID().toString(),
            type = TileType.CONTACT,
            label = picked.name,
            contactId = picked.contactId,
            phoneNumber = picked.phoneNumber,
            color = TileColors[config.tiles.size % TileColors.size],
        )
    }

    Surface(Modifier.fillMaxSize()) { Column {
    // Search box and tabs stay at the top; only the tab's content scrolls.
    SettingsHeader(tab, strings, query, onQuery = { query = it }, onSelect = { tab = it }, onClose = { if (query.isBlank()) onClose() else query = "" })
    // Each tab opens at its top.
    val listState = remember(tab) { androidx.compose.foundation.lazy.LazyListState() }
    LaunchedEffect(found) {
        val setting = found ?: return@LaunchedEffect
        listState.scrollToItem(setting.sectionIndex)
        // The setting stays marked for a moment.
        delay(2_500)
        // Another one may have been chosen by now.
        if (found === setting) found = null
    }
    if (query.isNotBlank()) {
        BackHandler { query = "" }
        val search = remember(strings, config, isOwner) { SettingsSearch(strings, config, isOwner) }
        val focus = LocalFocusManager.current
        SettingsSearchResults(remember(search, query) { search.find(query) }, strings, Modifier.fillMaxWidth().weight(1f)) {
            focus.clearFocus()
            tab = it.tab
            found = it
            query = ""
        }
    } else CompositionLocalProvider(LocalFoundSetting provides found) { LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (tab) {
            SettingsTab.LOOK -> {
                item {
                    SettingsSection(strings.language, h("language"), Icons.Filled.Language, SectionBlue) {
                        ChipRow(
                            options = Language.entries,
                            selected = config.language,
                            label = { Strings.languageName(it) },
                            onSelect = { lang -> repo.update { it.copy(language = lang) } },
                        )
                    }
                }
                item {
                    SettingsSection(strings.theme, h("theme"), Icons.Filled.Palette, SectionPurple) {
                        ChipRow(
                            options = AppTheme.entries,
                            selected = config.theme,
                            label = { strings.themeName(it) },
                            onSelect = { t -> repo.update { it.copy(theme = t) } },
                        )
                        Label(strings.colorMode, h("colorMode"))
                        ChipRow(
                            options = ColorMode.entries,
                            selected = config.colorModeOrDefault(),
                            label = { strings.colorModeName(it) },
                            onSelect = { m -> repo.update { it.copy(colorMode = m) } },
                        )
                    }
                }
                item {
                    SettingsSection(strings.textSize, h("textSize"), Icons.Filled.FormatSize, SectionTeal) {
                        ChipRow(
                            options = TextSizes,
                            selected = config.textSizePercent,
                            label = { "$it%" },
                            onSelect = { n -> repo.update { it.copy(textSizePercent = n) } },
                        )
                    }
                }
            }

            SettingsTab.HOME -> {
                item {
                    SettingsSection(strings.tileLayout, null, Icons.Filled.GridView, SectionGreen) {
                        Label(strings.columns, h("columns"))
                        ChipRow(
                            options = listOf(1, 2, 3, 4),
                            selected = config.columns,
                            label = { it.toString() },
                            onSelect = { n -> repo.update { it.copy(columns = n) } },
                        )
                        Label(strings.tileSpacing, h("tileSpacing"))
                        ChipRow(
                            options = TileSpacings,
                            selected = config.tileSpacing,
                            label = { it.toString() },
                            onSelect = { n -> repo.update { it.copy(tileSpacing = n) } },
                        )
                        LabeledSwitch(strings.showTileLabels, h("showTileLabels"), config.showTileLabels) { on -> repo.update { it.copy(showTileLabels = on) } }
                    }
                }
                item {
                    SettingsSection(strings.secBottomButtons, null, Icons.Filled.Apps, SectionOrange) {
                        LabeledSwitch(strings.showFlashlight, h("showFlashlight"), config.showFlashlight) { on -> repo.update { it.copy(showFlashlight = on) } }
                        LabeledSwitch(strings.showSoundOff, h("showSoundOff"), config.showSoundOff) { on -> repo.update { it.copy(showSoundOff = on) } }
                        LabeledSwitch(strings.showBottomButtons, h("showBottomButtons"), config.showBottomButtons) { on -> repo.update { it.copy(showBottomButtons = on) } }
                        LabeledSwitch(strings.allAppsOnlySelected, h("allAppsOnlySelected"), config.allAppsOnlySelected) { on ->
                            repo.update { it.copy(allAppsOnlySelected = on) }
                        }
                        if (config.allAppsOnlySelected) {
                            OutlinedButton(onClick = { choosingAllApps = true }, modifier = Modifier.fillMaxWidth().settingSpot(strings.chooseAllApps)) {
                                Text("${strings.chooseAllApps} (${config.allAppsSelected.size})", fontSize = 16.sp)
                            }
                        }
                    }
                }
                item {
                    SettingsSection(strings.homeOrder, h("homeOrder"), Icons.Filled.SwapVert, SectionBrown) {
                        val order = config.sections()
                        Column {
                            order.forEachIndexed { i, section ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text("${i + 1}.  " + strings.section(section), fontSize = 18.sp, modifier = Modifier.weight(1f))
                                    IconButton(enabled = i > 0, onClick = { repo.update { it.copy(homeOrder = order.move(i, i - 1)) } }) {
                                        Icon(Icons.Filled.ArrowUpward, null)
                                    }
                                    IconButton(enabled = i < order.lastIndex, onClick = { repo.update { it.copy(homeOrder = order.move(i, i + 1)) } }) {
                                        Icon(Icons.Filled.ArrowDownward, null)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    SettingsSection(strings.statusBar, null, Icons.Filled.SignalCellularAlt, SectionGrey) {
                        Label(strings.onlineColor, h("onlineColor"))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OnlineColors.forEach { c ->
                                Spacer(
                                    Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color(c))
                                        .border(if (c == config.onlineColor) 4.dp else 1.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        .clickable { repo.update { it.copy(onlineColor = c) } },
                                )
                            }
                        }
                    }
                }
            }

            SettingsTab.TILES -> {
                item {
                    SettingsSection(strings.tiles, h("tiles"), Icons.Filled.Dashboard, SectionOrange) {
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = { pickingApp = true }, modifier = Modifier.settingSpot(strings.addApp)) { Text(strings.addApp) }
                            Button(onClick = { pickContact.launch(null) }, modifier = Modifier.settingSpot(strings.addContact)) { Text(strings.addContact) }
                            Button(onClick = {
                                editing = Tile(
                                    id = UUID.randomUUID().toString(),
                                    type = TileType.WEB,
                                    label = "",
                                    url = "https://",
                                    color = TileColors[config.tiles.size % TileColors.size],
                                )
                            }, modifier = Modifier.settingSpot(strings.addWebPage)) { Text(strings.addWebPage) }
                            Button(onClick = {
                                editing = Tile(
                                    id = UUID.randomUUID().toString(),
                                    type = TileType.CALENDAR,
                                    label = strings.calendar,
                                    color = 0xFF1565C0,
                                    width = 2,
                                    height = 1,
                                )
                            }, modifier = Modifier.settingSpot(strings.addCalendar)) { Text(strings.addCalendar) }
                            Button(onClick = {
                                editing = Tile(
                                    id = UUID.randomUUID().toString(),
                                    type = TileType.LOG,
                                    label = strings.log,
                                    color = 0xFF37474F,
                                    width = 2,
                                    height = 2,
                                )
                            }, modifier = Modifier.settingSpot(strings.addLog)) { Text(strings.addLog) }
                            Button(
                                onClick = {
                                    editing = Tile(
                                        id = UUID.randomUUID().toString(),
                                        type = TileType.SOS,
                                        label = "SOS",
                                        color = 0xFFC62828,
                                    )
                                },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                                modifier = Modifier.settingSpot(strings.addSos),
                            ) { Text(strings.addSos) }
                        }
                    }
                }
                itemsIndexed(config.tiles, key = { _, t -> t.id }) { index, tile ->
                    TileRow(
                        tile = tile,
                        strings = strings,
                        canMoveUp = index > 0,
                        canMoveDown = index < config.tiles.lastIndex,
                        onMove = { delta -> repo.update { it.copy(tiles = it.tiles.move(index, index + delta)) } },
                        onEdit = { editing = tile },
                        onDelete = { repo.update { c -> c.copy(tiles = c.tiles.filterNot { it.id == tile.id }) } },
                    )
                }
            }

            SettingsTab.CONTACTS -> {
                item {
                    SettingsSection(strings.favorites, h("favorites"), Icons.Filled.Star, SectionTeal) {
                        LabeledSwitch(strings.showFavorites, null, config.showFavorites) { on -> repo.update { it.copy(showFavorites = on) } }
                        if (config.showFavorites) {
                            val favorites by rememberFavorites(true)
                            Label(strings.favoriteMethods, h("favoriteMethods"))
                            if (favorites.isEmpty()) HelpText(strings.noFavorites)
                            favorites.forEach { fav ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(fav.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                    ActionChips(
                                        options = ContactAction.entries.filter { fav.supports(it) },
                                        selected = config.favoriteActionsFor(fav.contactId),
                                        strings = strings,
                                    ) { chosen ->
                                        repo.update { c ->
                                            c.copy(favoriteActionsByContact = c.favoriteActionsByContact + (fav.contactId.toString() to chosen))
                                        }
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Label(strings.favoriteDefault, null)
                                ActionChips(ContactAction.entries, config.favoriteActions, strings) { chosen ->
                                    repo.update { it.copy(favoriteActions = chosen) }
                                }
                            }
                        }
                    }
                }
                item {
                    val s = ContactPhotoStrings.of(strings.locale)
                    SettingsSection(s.title, s.help, Icons.Filled.Face, SectionPurple) {
                        ContactPhotoChooser(config, strings)
                    }
                }
                item {
                    val s = ContactPhotoStrings.of(strings.locale)
                    SettingsSection(s.library, s.libraryHelp, Icons.Filled.PhotoLibrary, SectionPink) {
                        PhotoLibrarySettings(config, strings)
                        HorizontalDivider()
                        Label(s.repo, s.repoHelp)
                        PhotoRepoSettings(config, strings, repo)
                    }
                }
                item {
                    SettingsSection(strings.calls, h("calls"), Icons.Filled.Call, SectionGreen) {
                        Label(strings.bigCallButtons, h("bigCallButtons"))
                        CallSettings(config, strings, repo)
                        Label(strings.permissions, h("permissions"))
                        PermissionButton(strings.permNotifications, h("permNotifications"), Permissions.hasNotificationAccess(context)) {
                            Permissions.openNotificationAccess(context)
                        }
                        PermissionButton(strings.permCallHelper, h("permCallHelper"), Permissions.hasCallHelper(context)) {
                            Permissions.openAccessibilitySettings(context)
                        }
                        PermissionButton(strings.permOverlay, h("permOverlay"), Permissions.canDrawOverlays(context)) {
                            Permissions.openOverlaySettings(context)
                        }
                        PermissionButton(strings.permBattery, h("permBattery"), Permissions.ignoresBatteryOptimizations(context)) {
                            Permissions.openBatterySettings(context)
                        }
                    }
                }
            }

            SettingsTab.PHOTOS -> {
                item {
                    SettingsSection(strings.photos, h("photos"), Icons.Filled.PhotoLibrary, SectionPink) {
                        config.photoFolders.forEach { folder ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    Uri.parse(folder).lastPathSegment ?: folder,
                                    fontSize = 16.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = {
                                    runCatching {
                                        context.contentResolver.releasePersistableUriPermission(Uri.parse(folder), Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    repo.update { c -> c.copy(photoFolders = c.photoFolders - folder) }
                                }) { Icon(Icons.Filled.Delete, strings.delete) }
                            }
                        }
                        OutlinedButton(onClick = { pickFolder.launch(null) }, modifier = Modifier.settingSpot(strings.addPhotoFolder)) { Text(strings.addPhotoFolder) }
                        LabeledSwitch(SharedAlbumStrings.of(strings.locale).preferRecent, h("photoRecent"), config.photoPreferRecent) { on ->
                            repo.update { it.copy(photoPreferRecent = on) }
                        }
                        AppSetting(strings.photoApp, h("photoApp"), config.photoAppPackage ?: "com.google.android.apps.photos") { appPickTarget = "photo" }
                        Label(strings.photoWidthLabel, h("photoSize"))
                        ChipRow(
                            options = (0 until config.columns.coerceIn(1, 4)).toList(),
                            selected = config.photoWidth.takeIf { it < config.columns } ?: 0,
                            label = { if (it == 0) strings.photoFullWidth else it.toString() },
                            onSelect = { n -> repo.update { it.copy(photoWidth = n) } },
                        )
                        if (config.photoWidth in 1 until config.columns) {
                            Label(strings.photoHeightLabel, h("photoHeightLabel"))
                            ChipRow(
                                options = listOf(1, 2, 3, 4),
                                selected = config.photoHeight,
                                label = { it.toString() },
                                onSelect = { n -> repo.update { it.copy(photoHeight = n) } },
                            )
                        }
                        Label(strings.photoInterval, h("photoInterval"))
                        ChipRow(
                            options = listOf(5, 10, 30, 60),
                            selected = config.photoIntervalSeconds,
                            label = { it.toString() },
                            onSelect = { n -> repo.update { it.copy(photoIntervalSeconds = n) } },
                        )
                    }
                }
                item {
                    val s = SharedAlbumStrings.of(strings.locale)
                    SettingsSection(s.title, s.help, Icons.Filled.PhotoLibrary, SectionPink) {
                        SharedAlbumSettings(config, strings, repo)
                    }
                }
            }

            SettingsTab.TIME_WEATHER -> {
                item {
                    SettingsSection(strings.clock, null, Icons.Filled.Schedule, SectionIndigo) {
                        LabeledSwitch(strings.use24Hour, h("use24Hour"), config.use24Hour) { on -> repo.update { it.copy(use24Hour = on) } }
                        AppSetting(strings.clockApp, h("clockApp"), config.clockAppPackage) { appPickTarget = "clock" }
                    }
                }
                item {
                    SettingsSection(strings.weather, h("weather"), Icons.Filled.WbSunny, SectionSky) {
                        LabeledSwitch(strings.showWeather, h("showWeather"), config.showWeather) { on -> repo.update { it.copy(showWeather = on) } }
                        LabeledSwitch(strings.useDeviceLocation, h("useDeviceLocation"), config.useDeviceLocation) { on ->
                            repo.update { it.copy(useDeviceLocation = on) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = latText,
                                onValueChange = { latText = it },
                                label = { Text(strings.latitude, fontSize = 14.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).settingSpot(strings.latitude),
                            )
                            OutlinedTextField(
                                value = lonText,
                                onValueChange = { lonText = it },
                                label = { Text(strings.longitude, fontSize = 14.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).settingSpot(strings.longitude),
                            )
                        }
                        Button(onClick = {
                            repo.update {
                                it.copy(
                                    latitude = latText.replace(',', '.').toDoubleOrNull(),
                                    longitude = lonText.replace(',', '.').toDoubleOrNull(),
                                )
                            }
                        }) { Text(strings.save) }
                        OutlinedButton(onClick = {
                            val here = WeatherRepository.location(context, config.copy(useDeviceLocation = true, latitude = null, longitude = null))
                                ?: GuardianService.lastLocation?.let { LatLon(it.latitude, it.longitude) }
                            if (here == null) {
                                Toast.makeText(context, strings.noLocation, Toast.LENGTH_LONG).show()
                            } else {
                                latText = "%.4f".format(java.util.Locale.US, here.lat)
                                lonText = "%.4f".format(java.util.Locale.US, here.lon)
                                repo.update { it.copy(latitude = here.lat, longitude = here.lon) }
                            }
                        }, modifier = Modifier.settingSpot(strings.useCurrentLocation)) { Text(strings.useCurrentLocation) }
                        AppSetting(strings.weatherApp, h("weatherApp"), config.weatherAppPackage) { appPickTarget = "weather" }
                        AppSetting(strings.rainApp, h("rainApp"), config.rainAppPackage ?: "Buienradar") { appPickTarget = "rain" }
                    }
                }
                item {
                    SettingsSection(strings.calendar, h("calendar"), Icons.Filled.CalendarMonth, SectionRed) {
                        val refresh = rememberCalendarRefresh()
                        val calendars by rememberCalendars(refresh.count)
                        val texts = CalendarStrings.of(strings.locale)
                        Label(strings.calendarDays, null)
                        ChipRow(
                            options = listOf(3, 7, 14, 21, 31),
                            selected = config.calendarDays,
                            label = { it.toString() },
                            onSelect = { n -> repo.update { it.copy(calendarDays = n) } },
                        )
                        LabeledSwitch(strings.calendarExpanded, h("calendarExpanded"), config.calendarExpanded) { on ->
                            repo.update { it.copy(calendarExpanded = on) }
                        }
                        Column {
                            Label(strings.calendarsToShow, null)
                            if (calendars?.isEmpty() == true) {
                                HelpText(if (CalendarSource.hasPermission(context)) texts.noCalendars else strings.calendarNoAccess)
                            }
                            calendars.orEmpty().forEach { cal ->
                                val checked = cal.id !in config.calendarHidden
                                val toggle = {
                                    repo.update { c ->
                                        c.copy(calendarHidden = if (checked) c.calendarHidden + cal.id else c.calendarHidden - cal.id)
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().clickable(onClick = toggle),
                                ) {
                                    androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = { toggle() })
                                    Spacer(Modifier.size(16.dp).clip(CircleShape).background(Color(cal.color or 0xFF000000.toInt())))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(cal.name, fontSize = 18.sp)
                                        if (cal.account.isNotBlank() && cal.account != cal.name) {
                                            Text(cal.account, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            OutlinedButton(onClick = refresh::start, enabled = !refresh.busy, modifier = Modifier.fillMaxWidth().settingSpot(texts.refresh)) {
                                RefreshIcon(refresh.busy, 20.dp, LocalContentColor.current)
                                Spacer(Modifier.width(8.dp))
                                Text(texts.refresh, fontSize = 16.sp)
                            }
                            refresh.message(strings)?.let { HelpText(it) }
                        }
                    }
                }
            }

            SettingsTab.SOUND -> {
                item {
                    SettingsSection(strings.volume, h("volume"), Icons.Filled.NotificationsActive, SectionPurple) {
                        ChipRow(
                            options = listOf(40, 60, 80, 100),
                            selected = config.volumePercent,
                            label = { it.toString() },
                            onSelect = { n -> repo.update { it.copy(volumePercent = n) } },
                        )
                        Label(strings.nightVolume, h("nightVolume"))
                        ChipRow(
                            options = listOf(0, 20, 30, 40, 60),
                            selected = config.nightVolumePercent,
                            label = { it.toString() },
                            onSelect = { n -> repo.update { it.copy(nightVolumePercent = n) } },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = wakeText,
                                onValueChange = { wakeText = it.take(5) },
                                label = { Text(strings.wakeTime, fontSize = 14.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).settingSpot(strings.wakeTime),
                            )
                            OutlinedTextField(
                                value = sleepText,
                                onValueChange = { sleepText = it.take(5) },
                                label = { Text(strings.sleepTime, fontSize = 14.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).settingSpot(strings.sleepTime),
                            )
                        }
                        Button(
                            enabled = Maintenance.parseTime(wakeText) != null && Maintenance.parseTime(sleepText) != null &&
                                (wakeText != config.wakeTime || sleepText != config.sleepTime),
                            onClick = { repo.update { it.copy(wakeTime = wakeText.trim(), sleepTime = sleepText.trim()) } },
                        ) { Text(strings.save) }
                        HorizontalDivider()
                        LabeledSwitch(strings.autoVolume, h("autoVolume"), config.autoVolume) { on -> repo.update { it.copy(autoVolume = on) } }
                    }
                }
            }

            SettingsTab.REMINDERS -> {
                item {
                    SettingsSection(strings.reminders, h("reminders"), Icons.Filled.Alarm, SectionAmber) {
                        Button(onClick = {
                            editingReminder = Reminder(id = UUID.randomUUID().toString(), time = "09:00", text = "")
                        }, modifier = Modifier.fillMaxWidth().settingSpot(strings.addReminder)) { Text(strings.addReminder, fontSize = 16.sp) }
                    }
                }
                items(config.reminders, key = { it.id }) { r ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(8.dp),
                    ) {
                        Switch(checked = r.enabled, onCheckedChange = { on ->
                            repo.update { c -> c.copy(reminders = c.reminders.map { if (it.id == r.id) it.copy(enabled = on) else it }) }
                        })
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${r.time}  ${r.text}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (r.days.isEmpty()) strings.everyDay else r.days.sorted().joinToString(" ") { strings.dayNames[it - 1] },
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { editingReminder = r }) { Icon(Icons.Filled.Edit, null) }
                        IconButton(onClick = { repo.update { c -> c.copy(reminders = c.reminders.filterNot { it.id == r.id }) } }) {
                            Icon(Icons.Filled.Delete, strings.delete)
                        }
                    }
                }
            }

            SettingsTab.SAFETY -> {
                item { SettingsSection("SOS", null, Icons.Filled.Sos, SectionRed) { SosSettings(config, strings, repo) } }
                item {
                    SettingsSection(strings.battery, null, Icons.Filled.BatteryAlert, SectionAmber) {
                        Label(strings.lowBatteryLevel, h("lowBatteryLevel"))
                        ChipRow(
                            options = listOf(0, 15, 20, 30),
                            selected = config.lowBatteryPercent,
                            label = { if (it == 0) "–" else it.toString() },
                            onSelect = { n -> repo.update { it.copy(lowBatteryPercent = n) } },
                        )
                    }
                }
            }

            SettingsTab.REPORTS -> {
                item {
                    SettingsSection(strings.statusRequest, h("statusRequest"), Icons.Filled.LocationOn, SectionIndigo) {
                        LabeledSwitch(strings.sendReports, h("sendReports"), config.sendReports) { on -> repo.update { it.copy(sendReports = on) } }
                        if (config.sendReports) {
                            PermissionButton(strings.permLocationAlways, h("permLocationAlways"), Permissions.hasLocationAlways(context)) {
                                Permissions.openAppSettings(context)
                            }
                            PermissionButton(strings.permBattery, h("permBattery"), Permissions.ignoresBatteryOptimizations(context)) {
                                Permissions.openBatterySettings(context)
                            }
                        }
                        HorizontalDivider()
                        // Also shown when the reports are off: SOS and other alerts still go to this address.
                        Label(strings.reportAddress, h("reportAddress"))
                        HttpTargetEditor(
                            config.heartbeat,
                            listOf(strings.insertExample to HTTP_EXAMPLE, strings.insertFormExample to HTTP_FORM_EXAMPLE),
                            strings,
                            onTest = { runTest(TestKind.STATUS, it) },
                        ) { t -> repo.update { it.copy(heartbeat = t) } }
                        HelpText(strings.statusBodyHelp + "\n" + STATUS_PLACEHOLDERS)
                        LabeledSwitch(strings.trackAnyCertificate, h("trackAnyCertificate"), config.trackTrustAnyCertificate) { on ->
                            repo.update { it.copy(trackTrustAnyCertificate = on) }
                        }
                        if (config.sendReports) {
                            HorizontalDivider()
                            LabeledSwitch(strings.trackMotion, h("trackMotion"), config.trackSignificantMotion) { on ->
                                repo.update { it.copy(trackSignificantMotion = on) }
                            }
                            Label(strings.trackSteps, h("trackSteps"))
                            ChipRow(
                                options = listOf(0, 25, 50, 100, 250),
                                selected = config.trackSteps,
                                label = { if (it == 0) "–" else it.toString() },
                                onSelect = { n -> repo.update { it.copy(trackSteps = n) } },
                            )
                            Label(strings.trackInterval, h("trackInterval"))
                            ChipRow(
                                options = listOf(0, 5, 15, 30, 60),
                                selected = config.trackIntervalMinutes,
                                label = { if (it == 0) "–" else it.toString() },
                                onSelect = { n -> repo.update { it.copy(trackIntervalMinutes = n) } },
                            )
                            LabeledSwitch(strings.trackEnableLocation, h("trackEnableLocation"), config.trackEnableLocation) { on ->
                                repo.update { it.copy(trackEnableLocation = on) }
                            }
                            if (config.trackEnableLocation && !LocationTracker.canSwitchLocationOn(context)) {
                                h("trackNeedsAdb")?.let { HelpText(it) }
                            }
                        }
                        HorizontalDivider()
                        OutlinedButton(onClick = {
                            trackResult = "…"
                            scope.launch { trackResult = LocationTracker.report(context, "manual") }
                        }, modifier = Modifier.settingSpot(strings.sendNow)) { Text(strings.sendNow) }
                        Text("${strings.lastRun}: ${trackResult ?: "–"}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            SettingsTab.REMOTE -> {
                item {
                    SettingsSection(strings.remote, h("remote"), Icons.Filled.SettingsRemote, SectionBrown) {
                        Label(strings.commandsUrl, h("commandsUrl"))
                        HttpTargetEditor(config.commands, listOf(strings.insertExample to COMMANDS_EXAMPLE), strings, onTest = { runTest(TestKind.COMMANDS, it) }) { t -> repo.update { it.copy(commands = t) } }
                        Label(strings.pollMinutes, h("pollMinutes"))
                        ChipRow(
                            options = listOf(1, 2, 5, 15),
                            selected = config.commandPollMinutes,
                            label = { it.toString() },
                            onSelect = { n -> repo.update { it.copy(commandPollMinutes = n) } },
                        )
                        HorizontalDivider()
                        LabeledSwitch(strings.remoteConfigEnabled, h("remoteConfigEnabled"), config.remoteConfigEnabled) { on ->
                            repo.update { it.copy(remoteConfigEnabled = on) }
                        }
                        if (config.remoteConfigEnabled) {
                            Label(strings.remoteConfigUrl, h("remoteConfigUrl"))
                            HttpTargetEditor(config.remoteConfig, listOf(strings.insertExample to REMOTE_CONFIG_EXAMPLE), strings, onTest = { runTest(TestKind.REMOTE_SETTINGS, it) }) { t -> repo.update { it.copy(remoteConfig = t) } }
                            Label(strings.pollMinutes, h("pollMinutes"))
                            ChipRow(
                                options = listOf(15, 60, 240, 1440),
                                selected = config.remoteConfigMinutes,
                                label = { it.toString() },
                                onSelect = { n -> repo.update { it.copy(remoteConfigMinutes = n) } },
                            )
                            OutlinedButton(onClick = {
                                scope.launch { remoteResult = RemoteConfigSync.fetch(context) }
                            }) { Text(strings.fetchNow) }
                            Text("${strings.lastRun}: ${remoteResult ?: "–"}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    SettingsSection(strings.appUpdates, h("appUpdates"), Icons.Filled.SystemUpdate, SectionBlue) {
                        Text("${strings.currentVersion}: v${com.robertosclee.seniorlauncher.BuildConfig.VERSION_CODE}", fontSize = 16.sp)
                        Label(strings.updatesHint, h("updatesHint"))
                        HttpTargetEditor(config.updates, listOf(strings.insertExample to UPDATES_EXAMPLE), strings, onTest = { runTest(TestKind.UPDATES, it) }) { t -> repo.update { it.copy(updates = t) } }
                        PermissionButton(strings.permInstall, h("permInstall"), Permissions.canInstallUpdates(context) || DeviceOwner.isOwner(context)) {
                            Permissions.openInstallSettings(context)
                        }
                        OutlinedButton(onClick = {
                            updateResult = "…"
                            scope.launch { updateResult = Updater.check(context, manual = true) }
                        }, modifier = Modifier.settingSpot(strings.checkUpdate)) { Text(strings.checkUpdate) }
                        Text("${strings.lastRun}: ${updateResult ?: "–"}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            SettingsTab.SYSTEM -> {
                item {
                    SettingsSection(strings.connection, null, Icons.Filled.Wifi, SectionSky) {
                        LabeledSwitch(strings.autoWifi, h("autoWifi"), config.autoWifi) { on -> repo.update { it.copy(autoWifi = on) } }
                        if (Build.VERSION.SDK_INT >= 29 && !DeviceOwner.isOwner(context)) {
                            // Keeps looking: the installation finishes while this screen is open.
                            val installed by produceState(WifiHelper.isInstalled(context)) {
                                while (true) {
                                    delay(2_000)
                                    value = WifiHelper.isInstalled(context)
                                }
                            }
                            PermissionButton(strings.wifiHelper, h("wifiHelper"), installed) {
                                runCatching { WifiHelper.install(context) }
                                    .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                            }
                        }
                        PermissionButton(strings.permBattery, h("permBattery"), Permissions.ignoresBatteryOptimizations(context)) {
                            Permissions.openBatterySettings(context)
                        }
                    }
                }
                item {
                    SettingsSection(strings.pin, h("pin"), Icons.Filled.Lock, SectionRed) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = pinText,
                                onValueChange = { pinText = it.filter(Char::isDigit).take(8) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.width(160.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Button(
                                enabled = pinText.length >= 4 && pinText != config.pin,
                                onClick = { repo.update { it.copy(pin = pinText) } },
                            ) { Text(strings.save) }
                        }
                        val pinOffUntil = rememberPinOffUntil()
                        LabeledSwitch(
                            pinOffUntil?.let {
                                strings.pinOffUntil.format(formatTime(it, timePattern(LocalUse24Hour.current, strings.locale), strings.locale))
                            } ?: strings.pinOff,
                            h("pinOff"),
                            pinOffUntil != null,
                            spot = strings.pinOff,
                        ) { on -> if (on) PinOff.start(context) else PinOff.stop(context) }
                    }
                }
                item {
                    SettingsSection(strings.setAsHome, h("setAsHome"), Icons.Filled.Home, SectionGreen) {
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }, modifier = Modifier.fillMaxWidth()) { Text(strings.setAsHome, fontSize = 16.sp) }
                    }
                }
                item {
                    val s = RemoteChoiceStrings.of(strings.locale)
                    SettingsSection(s.jsonTitle, s.jsonHelp, Icons.Filled.DataObject, SectionIndigo) {
                        JsonSettings(config, strings, repo)
                    }
                }
                item {
                    val s = RemoteChoiceStrings.of(strings.locale)
                    SettingsSection(s.title, s.help, Icons.Filled.SettingsRemote, SectionBrown) {
                        RemoteUpdateSettings(config, strings)
                        HorizontalDivider()
                        RemoteChoice(config, strings, repo)
                    }
                }
                item {
                    val backup = SettingsBackupStrings.of(strings.locale)
                    SettingsSection(backup.title, backup.help, Icons.Filled.CloudUpload, SectionBlue) {
                        SettingsBackupSettings(config, strings, repo)
                    }
                }
                item {
                    SettingsSection(strings.deviceOwner, h("deviceOwner"), Icons.Filled.AdminPanelSettings, SectionGrey) {
                        Text(if (isOwner) strings.deviceOwnerOn else strings.deviceOwnerOff, fontSize = 14.sp)
                        if (isOwner) {
                            LabeledSwitch(strings.kioskMode, h("kioskMode"), config.kioskMode) { on -> repo.update { it.copy(kioskMode = on) } }
                        } else {
                            Text(strings.kioskNeedsOwner, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isOwner) {
                            LabeledSwitch(strings.lockConnectivity, h("lockConnectivity"), config.lockConnectivity) { on ->
                                repo.update { it.copy(lockConnectivity = on) }
                                DeviceOwner.applyRestrictions(context, on)
                            }
                            OutlinedButton(onClick = {
                                DeviceOwner.release(context)
                                isOwner = DeviceOwner.isOwner(context)
                            }) { Text(strings.releaseOwner, color = dangerColor()) }
                        }
                    }
                }
                item {
                    SettingsSection(strings.about, null, Icons.Filled.Info, SectionTeal) { AboutSettings(strings) }
                }
            }
        }
    } }
    } }

    if (pickingApp) {
        AppPickerDialog(
            strings = strings,
            onPick = { app ->
                pickingApp = false
                editing = Tile(
                    id = UUID.randomUUID().toString(),
                    type = TileType.APP,
                    label = app.label,
                    packageName = app.packageName,
                    color = TileColors[config.tiles.size % TileColors.size],
                )
            },
            onDismiss = { pickingApp = false },
        )
    }

    if (choosingAllApps) {
        MultiAppPickerDialog(
            strings = strings,
            initial = config.allAppsSelected.toSet(),
            onSave = { chosen ->
                choosingAllApps = false
                repo.update { it.copy(allAppsSelected = chosen.toList()) }
            },
            onDismiss = { choosingAllApps = false },
        )
    }

    appPickTarget?.let { target ->
        AppPickerDialog(
            strings = strings,
            onPick = { app ->
                appPickTarget = null
                repo.update {
                    when (target) {
                        "photo" -> it.copy(photoAppPackage = app.packageName)
                        "clock" -> it.copy(clockAppPackage = app.packageName)
                        "weather" -> it.copy(weatherAppPackage = app.packageName)
                        else -> it.copy(rainAppPackage = app.packageName)
                    }
                }
            },
            onDismiss = { appPickTarget = null },
        )
    }

    testResult?.let { TestResultDialog(it, strings) { testResult = null } }

    editingReminder?.let { r ->
        EditReminderDialog(
            initial = r,
            strings = strings,
            onSave = { saved ->
                repo.update { c ->
                    val exists = c.reminders.any { it.id == saved.id }
                    val list = if (exists) c.reminders.map { if (it.id == saved.id) saved else it } else c.reminders + saved
                    c.copy(reminders = list.sortedBy { it.time })
                }
                editingReminder = null
            },
            onDismiss = { editingReminder = null },
        )
    }

    editing?.let { tile ->
        EditTileDialog(
            initial = tile,
            strings = strings,
            onSave = { saved ->
                repo.update { c ->
                    val exists = c.tiles.any { it.id == saved.id }
                    c.copy(tiles = if (exists) c.tiles.map { if (it.id == saved.id) saved else it } else c.tiles + saved)
                }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
private val HttpJson = kotlinx.serialization.json.Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true; explicitNulls = false }

/** Bright colours for the Wi-Fi / mobile icons when online (red means offline). */
private val OnlineColors = listOf(0xFF00E5FF, 0xFF00E676, 0xFF2979FF, 0xFFFFEA00, 0xFFFFFFFF)

private const val COMMANDS_EXAMPLE = """{
  "url": "https://homeassistant.example.com/api/states/input_text.senior_phone_command",
  "headers": {
    "Authorization": "%AUTHORIZATION"
  }
}"""

private const val UPDATES_EXAMPLE = """{
  "url": "https://api.github.com/repos/robertosclee/android_launcher_senior/releases/latest",
  "headers": {
    "Authorization": "%AUTHORIZATION"
  }
}"""

private const val REMOTE_CONFIG_EXAMPLE = """{
  "url": "https://homeassistant.example.com/local/senior-launcher.json",
  "headers": {}
}"""

/** The URL + headers JSON typed in a box, or null (with a message) when it is not valid. */
private fun parseTarget(context: Context, text: String, strings: Strings): HttpTarget? {
    val cleaned = com.robertosclee.seniorlauncher.config.cleanJsonText(text)
    // Just a URL (no headers) is fine too.
    if (cleaned.startsWith("http://") || cleaned.startsWith("https://")) return HttpTarget(cleaned)
    val result = runCatching { HttpJson.decodeFromString(HttpTarget.serializer(), cleaned) }
    val parsed = result.getOrNull()
    if (parsed == null || parsed.url.isBlank()) {
        val why = result.exceptionOrNull()?.let { com.robertosclee.seniorlauncher.config.jsonErrorText(it) } ?: "\"url\" is empty"
        Toast.makeText(context, "${strings.invalidJson}\n$why", Toast.LENGTH_LONG).show()
        return null
    }
    return parsed.copy(url = parsed.url.trim(), headers = parsed.headers.mapKeys { it.key.trim() }.mapValues { it.value.trim() })
}

/** Window with the full request / response of a Test, selectable and copyable. */
@Composable
private fun TestResultDialog(result: String, strings: Strings, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.testResult) },
        text = {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    result,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.ok) } },
        dismissButton = {
            TextButton(enabled = result != strings.testing, onClick = {
                copyToClipboard(context, result)
                Toast.makeText(context, strings.copied, Toast.LENGTH_SHORT).show()
            }) { Text(strings.copy) }
        },
    )
}

/** The JSON shown in the box: everything except the keys, which have their own fields. */
private fun targetJson(target: HttpTarget): String =
    HttpJson.encodeToString(HttpTarget.serializer(), target.copy(keys = null))

/** Text box for a URL + headers JSON and fields for its keys, with Save, Test and "insert example". */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun HttpTargetEditor(
    value: HttpTarget?,
    /** Button text to JSON. */
    examples: List<Pair<String, String>>,
    strings: Strings,
    onTest: (HttpTarget) -> Unit,
    onSave: (HttpTarget?) -> Unit,
) {
    val context = LocalContext.current
    var text by remember(value) { mutableStateOf(value?.takeIf { it.url.isNotBlank() }?.let(::targetJson) ?: "") }
    var keys by remember(value) { mutableStateOf(value?.keys ?: AccessKeys()) }
    val toast: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    /** What is on the screen now, saved or not. */
    val current: () -> HttpTarget? = {
        parseTarget(context, text, strings)?.copy(keys = keys.trimmed().takeUnless { it.isEmpty() })
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
        minLines = 4,
        keyboardOptions = JsonKeyboard,
        modifier = Modifier.fillMaxWidth(),
    )
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            parseTarget(context, text, strings)?.let { target ->
                val found = target.keysInHeaders()
                KeyHeader.entries.filter { found[it].isNotBlank() }.forEach { keys = keys.with(it, found[it]) }
                toast(if (found.isEmpty()) strings.keysNone else strings.keysCopied)
            }
        }) { Text(strings.keysFromJson, fontSize = 16.sp) }
        OutlinedButton(onClick = {
            parseTarget(context, text, strings)?.let { target ->
                val found = target.keysInHeaders()
                // A key that is only in the JSON moves to its field, so it is never lost.
                KeyHeader.entries.filter { keys[it].isBlank() }.forEach { keys = keys.with(it, found[it]) }
                if (!found.isEmpty()) text = targetJson(target.withPlaceholders())
                toast(if (found.isEmpty()) strings.keysNone else strings.keysRemoved)
            }
        }) { Text(strings.keysRemove, fontSize = 16.sp) }
        examples.forEach { (label, json) ->
            OutlinedButton(onClick = { text = json }) { Text(label, fontSize = 16.sp) }
        }
    }
    KeyHeader.entries.forEach { key ->
        OutlinedTextField(
            value = keys[key],
            onValueChange = { typed -> keys = keys.with(key, typed.filterNot { it == '\n' || it == '\r' }) },
            label = { Text(key.header) },
            placeholder = if (key == KeyHeader.AUTHORIZATION) ({ Text("Bearer …") }) else null,
            singleLine = true,
            keyboardOptions = JsonKeyboard,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    SettingsHelp.text(strings.locale, "accessKeys")?.let { HelpText(it) }
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            if (text.isBlank()) {
                // Keys typed before there is an address are kept; without an address nothing is sent.
                onSave(keys.trimmed().takeUnless { it.isEmpty() }?.let { HttpTarget(url = "", keys = it) })
            } else {
                current()?.let(onSave)
            }
        }) { Text(strings.save) }
        OutlinedButton(onClick = { current()?.let(onTest) }) { Text(strings.test, fontSize = 16.sp) }
    }
}

@Composable
private fun EditReminderDialog(initial: Reminder, strings: Strings, onSave: (Reminder) -> Unit, onDismiss: () -> Unit) {
    var r by remember(initial.id) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.reminders) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = r.text,
                    onValueChange = { r = r.copy(text = it) },
                    label = { Text(strings.reminderText, fontSize = 14.sp) },
                    minLines = 2,
                )
                OutlinedTextField(
                    value = r.time,
                    onValueChange = { r = r.copy(time = it.take(5)) },
                    label = { Text(strings.reminderTime, fontSize = 14.sp) },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = r.days.isEmpty(), onCheckedChange = { r = r.copy(days = emptyList()) })
                    Text(strings.everyDay, fontSize = 18.sp)
                }
                (1..7).chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { d ->
                            FilterChip(
                                selected = d in r.days,
                                onClick = { r = r.copy(days = if (d in r.days) r.days - d else (r.days + d).sorted()) },
                                label = { Text(strings.dayNames[d - 1], fontSize = 16.sp) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = r.text.isNotBlank() && Maintenance.parseTime(r.time) != null,
                onClick = { onSave(r.copy(text = r.text.trim(), time = Maintenance.parseTime(r.time).toString())) },
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
    )
}

private const val HTTP_EXAMPLE = """{
  "url": "https://homeassistant.example.com/api/webhook/senior-phone-CHANGE-ME",
  "headers": {
    "CF-Access-Client-Id": "%CF_ACCESS_CLIENT_ID",
    "CF-Access-Client-Secret": "%CF_ACCESS_CLIENT_SECRET",
    "Authorization": "%AUTHORIZATION"
  }
}"""

/** Button showing which app is chosen for a setting; tapping opens the app picker. */
@Composable
private fun AppSetting(title: String, help: String?, packageName: String?, onClick: () -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(title, help)
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Text(packageName?.let { appLabel(context, it) } ?: "–", fontSize = 16.sp)
        }
    }
}

@Composable
private fun PermissionButton(title: String, help: String?, granted: Boolean, onClick: () -> Unit) {
    Column(Modifier.settingSpot(title), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Text((if (granted) "✓  " else "✗  ") + title, fontSize = 16.sp, color = if (granted) allowedColor() else dangerColor())
        }
        if (help != null) HelpText(help)
    }
}

@Composable
internal fun LabeledSwitch(text: String, help: String?, checked: Boolean, spot: String = text, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().settingSpot(spot)) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            if (help != null) HelpText(help)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Setting name with its one-line explanation underneath. */
@Composable
private fun Label(text: String, help: String?) {
    Column(Modifier.fillMaxWidth().settingSpot(text), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (help != null) HelpText(help)
    }
}

@Composable
internal fun HelpText(text: String) {
    Text(text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
}

private fun appLabel(context: Context, packageName: String): String = try {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
} catch (e: Exception) {
    packageName
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option), fontSize = 18.sp) },
            )
        }
    }
}

@Composable
private fun TileRow(
    tile: Tile,
    strings: Strings,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(8.dp),
    ) {
        Spacer(Modifier.size(28.dp).clip(CircleShape).background(Color(tile.color)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tile.label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when (tile.type) {
                    TileType.CONTACT -> strings.action(tile.action)
                    TileType.WEB -> tile.url ?: ""
                    TileType.SOS -> tile.phoneNumber ?: ""
                    TileType.CALENDAR -> strings.calendar
                    TileType.LOG -> strings.log
                    TileType.APP -> tile.packageName ?: ""
                } + "  ·  ${tile.width}×${tile.height}",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { onMove(-1) }, enabled = canMoveUp) { Icon(Icons.Filled.ArrowUpward, null) }
        IconButton(onClick = { onMove(1) }, enabled = canMoveDown) { Icon(Icons.Filled.ArrowDownward, null) }
        IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, strings.editTile) }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, strings.delete) }
    }
}

@Composable
private fun AppPickerDialog(strings: Strings, onPick: (InstalledApp) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { APP_ICON_SIZE.roundToPx() }
    androidx.compose.runtime.LaunchedEffect(Unit) { com.robertosclee.seniorlauncher.actions.AppCache.refresh(context, iconPx) }
    val apps = com.robertosclee.seniorlauncher.actions.AppCache.apps.collectAsState().value.orEmpty()
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(20.dp)) {
                Text(strings.chooseApp, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 480.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        val icon = rememberAppIcon(app.packageName, iconPx)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(app) }.padding(vertical = 8.dp),
                        ) {
                            if (icon != null) Image(icon, null, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, fontSize = 18.sp)
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(strings.cancel) }
            }
        }
    }
}

/** On/off chips (icon + name) for ways of contacting; [onChange] gets the new list in fixed order. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun ActionChips(
    options: List<ContactAction>,
    selected: List<ContactAction>,
    strings: Strings,
    onChange: (List<ContactAction>) -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { action ->
            val on = action in selected
            val (icon, bg) = actionIcon(action)
            FilterChip(
                selected = on,
                onClick = {
                    val next = if (on) selected - action else selected + action
                    onChange(ContactAction.entries.filter { it in next })
                },
                leadingIcon = { Icon(icon, null, tint = if (on) MaterialTheme.colorScheme.onSecondaryContainer else bg) },
                label = { Text(strings.action(action), fontSize = 16.sp) },
            )
        }
    }
}

@Composable
private fun EditTileDialog(initial: Tile, strings: Strings, onSave: (Tile) -> Unit, onDismiss: () -> Unit) {
    var tile by remember(initial.id) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editTile) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = tile.label,
                    onValueChange = { tile = tile.copy(label = it) },
                    label = { Text(strings.label, fontSize = 14.sp) },
                    singleLine = true,
                )
                if (tile.type == TileType.CONTACT) {
                    OutlinedTextField(
                        value = tile.phoneNumber ?: "",
                        onValueChange = { tile = tile.copy(phoneNumber = it) },
                        label = { Text(strings.phoneNumber, fontSize = 14.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                    Text(strings.tapAction, fontWeight = FontWeight.Bold)
                    ContactAction.entries.forEach { action ->
                        val (icon, bg) = actionIcon(action)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(selected = tile.action == action, onClick = { tile = tile.copy(action = action) }),
                        ) {
                            RadioButton(selected = tile.action == action, onClick = { tile = tile.copy(action = action) })
                            Icon(icon, null, tint = bg)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.action(action), fontSize = 18.sp)
                        }
                    }
                }
                if (tile.type == TileType.SOS) {
                    OutlinedTextField(
                        value = tile.phoneNumber ?: "",
                        onValueChange = { tile = tile.copy(phoneNumber = it) },
                        label = { Text(strings.sosNumber, fontSize = 14.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                }
                if (tile.type == TileType.WEB) {
                    OutlinedTextField(
                        value = tile.url ?: "",
                        onValueChange = { tile = tile.copy(url = it.trim()) },
                        label = { Text(strings.webAddress, fontSize = 14.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                }
                Text(strings.tileWidth, fontWeight = FontWeight.Bold)
                ChipRow(listOf(1, 2, 3, 4), tile.width, { it.toString() }) { tile = tile.copy(width = it) }
                Text(strings.tileHeight, fontWeight = FontWeight.Bold)
                ChipRow(listOf(1, 2, 3, 4), tile.height, { it.toString() }) { tile = tile.copy(height = it) }
                Text(strings.color, fontWeight = FontWeight.Bold)
                ColorPicker(selected = tile.color, onSelect = { tile = tile.copy(color = it) })
            }
        },
        confirmButton = {
            TextButton(enabled = tile.label.isNotBlank(), onClick = { onSave(tile.copy(label = tile.label.trim())) }) {
                Text(strings.save)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
    )
}

@Composable
private fun ColorPicker(selected: Long, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TileColors.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    Spacer(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(if (c == selected) 4.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .clickable { onSelect(c) },
                    )
                }
            }
        }
    }
}

private fun <T> List<T>.move(from: Int, to: Int): List<T> {
    if (to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

internal fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Senior launcher settings", text))
}

internal fun readClipboard(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}

/** No autocorrect / smart quotes in the JSON boxes. */
private val JsonKeyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii)

/** Status report as a form, like a Tasker HTTP Post (placeholders are filled in when sending). */
private const val HTTP_FORM_EXAMPLE = """{
  "url": "https://homeassistant.example.com/api/webhook/senior-phone-CHANGE-ME",
  "headers": {
    "CF-Access-Client-Id": "%CF_ACCESS_CLIENT_ID",
    "CF-Access-Client-Secret": "%CF_ACCESS_CLIENT_SECRET"
  },
  "body": "dev_id=senior_phone&latitude=%gl_latitude&longitude=%gl_longitude&accuracy=%gl_coordinates_accuracy&battery=%BATT&event=%event"
}"""

/** Placeholders a status "body" template may use. */
private const val STATUS_PLACEHOLDERS =
    "%gl_latitude  %gl_longitude  %gl_coordinates_accuracy  %gl_altitude  %gl_speed  %BATT  %event  " +
        "%charging  %network  %wifi_enabled  %ring_volume_percent  %ringer_mode  %moving  %time  %device  " +
        "%app_version  %last_seen  %problems"
