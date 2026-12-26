package com.robertosclee.seniorlauncher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.config.Language
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.i18n.CalendarStrings
import com.robertosclee.seniorlauncher.i18n.CallStrings
import com.robertosclee.seniorlauncher.i18n.ContactPhotoStrings
import com.robertosclee.seniorlauncher.i18n.RemoteChoiceStrings
import com.robertosclee.seniorlauncher.i18n.SettingsBackupStrings
import com.robertosclee.seniorlauncher.i18n.SettingsHelp
import com.robertosclee.seniorlauncher.i18n.SharedAlbumStrings
import com.robertosclee.seniorlauncher.i18n.SosStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import java.text.Normalizer

/** One setting that can be found, and where it is. */
class SearchableSetting(
    val tab: SettingsTab,
    /** Place of the section in its tab. */
    val sectionIndex: Int,
    val section: String,
    val title: String,
    val help: String?,
    /** Text of the [settingSpot] to show: another one than [title] while the setting itself is hidden. */
    val spot: String,
)

/** The setting that was just chosen from the search results, while it is marked. */
val LocalFoundSetting = compositionLocalOf<SearchableSetting?> { null }

/** Name of the section around a setting; the same setting can be in more than one. */
val LocalSectionTitle = compositionLocalOf { "" }

/** Marks where the setting called [title] is, so that a search can scroll to it and light it up. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.settingSpot(title: String): Modifier = composed {
    val target = LocalFoundSetting.current
    val found = target != null && target.spot == title && target.section == LocalSectionTitle.current
    val requester = remember { BringIntoViewRequester() }
    val size = remember { arrayOf(IntSize.Zero) }
    val density = LocalDensity.current
    LaunchedEffect(found, target) {
        if (!found) return@LaunchedEffect
        // First let the list put the section on top.
        repeat(2) { withFrameNanos { } }
        // With some room around it, so that the controls under a name are visible too.
        val (above, below) = with(density) { 60.dp.toPx() to 180.dp.toPx() }
        requester.bringIntoView(Rect(0f, -above, size[0].width.toFloat(), size[0].height + below))
    }
    val mark by animateColorAsState(
        MaterialTheme.colorScheme.primary.copy(alpha = if (found) 0.28f else 0f),
        tween(if (found) 200 else 900),
        label = "found",
    )
    bringIntoViewRequester(requester)
        .onSizeChanged { size[0] = it }
        .drawBehind {
            if (mark.alpha > 0f) {
                val out = 8.dp.toPx()
                drawRoundRect(
                    mark,
                    Offset(-out, -out / 2),
                    Size(this.size.width + 2 * out, this.size.height + out),
                    CornerRadius(10.dp.toPx()),
                )
            }
        }
}

/** The search box at the top of the settings. */
@Composable
fun SettingsSearchBox(query: String, strings: Strings, modifier: Modifier, onQuery: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(strings.searchSettings, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = if (query.isEmpty()) null else ({
            IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Clear, strings.delete) }
        }),
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = modifier,
    )
}

/** The settings that match, best first; a tap opens the setting itself. */
@Composable
fun SettingsSearchResults(results: List<SearchableSetting>, strings: Strings, modifier: Modifier, onPick: (SearchableSetting) -> Unit) {
    val tabs = SettingsHelp.tabs(strings.locale)
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 48.dp)) {
        if (results.isEmpty()) item { Text(strings.noSettingFound, fontSize = 18.sp, modifier = Modifier.padding(24.dp)) }
        items(results) { r ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(r) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(r.tab.icon, null, tint = onPage(r.tab.color), modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        listOf(tabs[r.tab.ordinal], r.section).filter { it != r.title }.distinct().joinToString(" › "),
                        fontSize = 14.sp,
                        color = onPage(r.tab.color),
                    )
                    if (r.help != null) {
                        Text(
                            r.help,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider()
        }
    }
}

/**
 * Searches in the names and explanations, in every language of the launcher: who sets up the phone
 * may not read the language it is in.
 */
class SettingsSearch(strings: Strings, config: LauncherConfig, isOwner: Boolean) {
    private class Texts(setting: SearchableSetting, tab: String) {
        val title = plain(setting.title)
        val place = title + "\n" + plain(setting.section) + "\n" + plain(tab)
        val all = place + "\n" + plain(setting.help.orEmpty())
    }

    private val settings = searchableSettings(strings, config, isOwner)

    /** For each setting its texts, the shown language first. */
    private val texts: List<List<Texts>> = run {
        val languages = listOf(strings) + Language.entries.map(Strings::forLanguage).filter { it.locale != strings.locale }
        val lists = languages.map { s ->
            val tabs = SettingsHelp.tabs(s.locale)
            searchableSettings(s, config, isOwner).map { Texts(it, tabs[it.tab.ordinal]) }
        }
        settings.indices.map { i -> lists.map { it[i] } }
    }

    fun find(query: String): List<SearchableSetting> {
        val words = plain(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return settings.indices
            .mapNotNull { i -> texts[i].mapIndexedNotNull { l, t -> rank(t, words)?.let { it * 2 + minOf(l, 1) } }.minOrNull()?.let { i to it } }
            .sortedBy { it.second }
            .map { settings[it.first] }
    }

    /** Lower is better; null = no match. Every word has to be there. */
    private fun rank(t: Texts, words: List<String>): Int? = when {
        t.title.startsWith(words.first()) && words.all { it in t.title } -> 0
        // Whole words first: "pin" is rather the PIN than "tapping".
        words.all { " $it" in " ${t.title}" } -> 1
        words.all { it in t.title } -> 2
        words.all { it in t.place } -> 3
        words.all { it in t.all } -> 4
        else -> null
    }
}

private val Accents = Regex("\\p{Mn}+")
private val Joiners = Regex("[-‑'’]")

/** Small letters without accents or hyphens, so that "wifi" finds "Wi-Fi". */
private fun plain(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKD).replace(Accents, "").replace(Joiners, "").lowercase()

private class SettingsList {
    val all = mutableListOf<SearchableSetting>()
    private var tab = SettingsTab.LOOK
    private var sectionIndex = -1
    private var section = ""

    fun tab(tab: SettingsTab) {
        this.tab = tab
        sectionIndex = -1
    }

    fun section(title: String, help: String?) {
        section = title
        sectionIndex++
        add(title, help)
    }

    /** [spot]: where to go instead while the setting itself is hidden. */
    fun add(title: String, help: String? = null, spot: String? = null) {
        all += SearchableSetting(tab, sectionIndex, section, title, help, spot ?: title)
    }
}

/**
 * All settings, with the tabs' sections in the order of SettingsScreen. A new setting has to be added
 * here to be found, and needs a [settingSpot] with the same text on the screen.
 */
internal fun searchableSettings(strings: Strings, config: LauncherConfig, isOwner: Boolean): List<SearchableSetting> = SettingsList().apply {
    val h: (String) -> String? = { SettingsHelp.text(strings.locale, it) }

    tab(SettingsTab.LOOK)
    section(strings.language, h("language"))
    section(strings.theme, h("theme"))
    add(strings.colorMode, h("colorMode"))
    section(strings.textSize, h("textSize"))

    tab(SettingsTab.HOME)
    section(strings.tileLayout, null)
    add(strings.columns, h("columns"))
    add(strings.tileSpacing, h("tileSpacing"))
    add(strings.showTileLabels, h("showTileLabels"))
    section(strings.secBottomButtons, null)
    add(strings.showFlashlight, h("showFlashlight"))
    add(strings.showSoundOff, h("showSoundOff"))
    add(strings.showBottomButtons, h("showBottomButtons"))
    add(strings.allAppsOnlySelected, h("allAppsOnlySelected"))
    add(strings.chooseAllApps, spot = strings.allAppsOnlySelected.takeUnless { config.allAppsOnlySelected })
    section(strings.homeOrder, h("homeOrder"))
    section(strings.statusBar, null)
    add(strings.onlineColor, h("onlineColor"))

    tab(SettingsTab.TILES)
    section(strings.tiles, h("tiles"))
    listOf(strings.addApp, strings.addContact, strings.addWebPage, strings.addCalendar, strings.addLog, strings.addSos).forEach { add(it) }

    tab(SettingsTab.CONTACTS)
    section(strings.favorites, h("favorites"))
    add(strings.showFavorites)
    val favorites = strings.showFavorites.takeUnless { config.showFavorites }
    add(strings.favoriteMethods, h("favoriteMethods"), favorites)
    add(strings.favoriteDefault, spot = favorites)
    val photos = ContactPhotoStrings.of(strings.locale)
    section(photos.title, photos.help)
    section(photos.library, photos.libraryHelp)
    add(photos.repo, photos.repoHelp)
    val calls = CallStrings.of(strings.locale)
    section(strings.calls, h("calls"))
    add(strings.bigCallButtons, h("bigCallButtons"))
    listOf(calls.phone, calls.whatsappVoice, calls.whatsappVideo).forEach { add("${strings.bigCallButtons}: $it", spot = it) }
    add(strings.permissions, h("permissions"))
    add(strings.permNotifications, h("permNotifications"))
    add(strings.permCallHelper, h("permCallHelper"))
    add(strings.permOverlay, h("permOverlay"))
    add(strings.permBattery, h("permBattery"))

    tab(SettingsTab.PHOTOS)
    val albums = SharedAlbumStrings.of(strings.locale)
    section(strings.photos, h("photos"))
    add(strings.addPhotoFolder)
    add(albums.preferRecent, h("photoRecent"))
    add(strings.photoApp, h("photoApp"))
    add(strings.photoWidthLabel, h("photoSize"))
    add(strings.photoHeightLabel, spot = strings.photoWidthLabel.takeUnless { config.photoWidth in 1 until config.columns })
    add(strings.photoInterval, h("photoInterval"))
    section(albums.title, albums.help)

    tab(SettingsTab.TIME_WEATHER)
    section(strings.clock, null)
    add(strings.use24Hour, h("use24Hour"))
    add(strings.clockApp, h("clockApp"))
    section(strings.weather, h("weather"))
    add(strings.showWeather, h("showWeather"))
    add(strings.useDeviceLocation, h("useDeviceLocation"))
    add(strings.latitude)
    add(strings.longitude)
    add(strings.useCurrentLocation)
    add(strings.weatherApp, h("weatherApp"))
    add(strings.rainApp, h("rainApp"))
    section(strings.calendar, h("calendar"))
    add(strings.calendarDays)
    add(strings.calendarExpanded, h("calendarExpanded"))
    add(strings.calendarsToShow)
    add(CalendarStrings.of(strings.locale).refresh)

    tab(SettingsTab.SOUND)
    section(strings.volume, h("volume"))
    add(strings.nightVolume, h("nightVolume"))
    add(strings.wakeTime)
    add(strings.sleepTime)
    add(strings.autoVolume, h("autoVolume"))

    tab(SettingsTab.REMINDERS)
    section(strings.reminders, h("reminders"))
    add(strings.addReminder)

    tab(SettingsTab.SAFETY)
    val sos = SosStrings.of(strings.locale)
    section("SOS", null)
    add(sos.showButton, sos.showButtonHelp)
    add(sos.number, spot = sos.showButton.takeUnless { config.tiles.any { it.type == TileType.SOS } })
    add(sos.message)
    add(sos.photos, sos.photosHelp)
    add(sos.contacts, sos.contactsHelp)
    add(sos.waGroup, sos.waGroupHelp)
    add(sos.waHelper, sos.waHelperHelp)
    add(sos.telegram, sos.telegramHelp)
    add(sos.test, sos.testHelp)
    section(strings.battery, null)
    add(strings.lowBatteryLevel, h("lowBatteryLevel"))

    tab(SettingsTab.REPORTS)
    val reports = strings.sendReports.takeUnless { config.sendReports }
    section(strings.statusRequest, h("statusRequest"))
    add(strings.sendReports, h("sendReports"))
    add(strings.permLocationAlways, h("permLocationAlways"), reports)
    add(strings.permBattery, h("permBattery"), reports)
    add(strings.reportAddress, h("reportAddress"))
    add(strings.trackAnyCertificate, h("trackAnyCertificate"))
    add(strings.trackMotion, h("trackMotion"), reports)
    add(strings.trackSteps, h("trackSteps"), reports)
    add(strings.trackInterval, h("trackInterval"), reports)
    add(strings.trackEnableLocation, h("trackEnableLocation"), reports)
    add(strings.sendNow)

    tab(SettingsTab.REMOTE)
    section(strings.remote, h("remote"))
    add(strings.commandsUrl, h("commandsUrl"))
    add(strings.pollMinutes, h("pollMinutes"))
    add(strings.remoteConfigEnabled, h("remoteConfigEnabled"))
    add(strings.remoteConfigUrl, h("remoteConfigUrl"), strings.remoteConfigEnabled.takeUnless { config.remoteConfigEnabled })
    section(strings.appUpdates, h("appUpdates"))
    add(strings.updatesHint, h("updatesHint"))
    add(strings.permInstall, h("permInstall"))
    add(strings.checkUpdate)

    tab(SettingsTab.SYSTEM)
    section(strings.connection, null)
    add(strings.autoWifi, h("autoWifi"))
    add(strings.wifiHelper, h("wifiHelper"), strings.autoWifi.takeIf { isOwner })
    add(strings.permBattery, h("permBattery"))
    section(strings.pin, h("pin"))
    add(strings.pinOff, h("pinOff"))
    section(strings.setAsHome, h("setAsHome"))
    val json = RemoteChoiceStrings.of(strings.locale)
    section(json.jsonTitle, json.jsonHelp)
    add(json.show)
    add(strings.copyConfig)
    add(strings.pasteConfig)
    section(json.title, json.help)
    add(json.updateNow)
    add(json.changes)
    val backup = SettingsBackupStrings.of(strings.locale)
    section(backup.title, backup.help)
    section(strings.deviceOwner, h("deviceOwner"))
    val owner = strings.deviceOwner.takeUnless { isOwner }
    add(strings.kioskMode, h("kioskMode"), owner)
    add(strings.lockConnectivity, h("lockConnectivity"), owner)
    section(strings.about, null)
    add(strings.currentVersion)
    add(strings.latestRelease)
}.all
