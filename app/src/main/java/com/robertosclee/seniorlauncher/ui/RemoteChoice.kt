package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.RemoteSettingKeys
import com.robertosclee.seniorlauncher.config.displayJson
import com.robertosclee.seniorlauncher.i18n.CallStrings
import com.robertosclee.seniorlauncher.i18n.ContactPhotoStrings
import com.robertosclee.seniorlauncher.i18n.RemoteChoiceStrings
import com.robertosclee.seniorlauncher.i18n.SettingsHelp
import com.robertosclee.seniorlauncher.i18n.SharedAlbumStrings
import com.robertosclee.seniorlauncher.i18n.Strings

/** Show, copy and paste all settings as JSON. */
@Composable
internal fun JsonSettings(config: LauncherConfig, strings: Strings, repo: ConfigRepository) {
    val context = LocalContext.current
    var showing by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { showing = true }) {
            Text(RemoteChoiceStrings.of(strings.locale).show, fontSize = 16.sp)
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            copyToClipboard(context, repo.exportJson())
            Toast.makeText(context, strings.configCopied, Toast.LENGTH_SHORT).show()
        }) { Text(strings.copyConfig, fontSize = 16.sp) }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            val ok = readClipboard(context)?.let(repo::importJson) == true
            Toast.makeText(context, if (ok) strings.configImported else strings.configInvalid, Toast.LENGTH_LONG).show()
        }) { Text(strings.pasteConfig, fontSize = 16.sp) }
    }
    if (showing) {
        Dialog(onDismissRequest = { showing = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) { JsonView(config, strings) { showing = false } }
        }
    }
}

/** The whole settings JSON, to read; the PIN and keys only when asked for. */
@Composable
internal fun JsonView(config: LauncherConfig, strings: Strings, onClose: () -> Unit) {
    val s = RemoteChoiceStrings.of(strings.locale)
    var secrets by remember { mutableStateOf(false) }
    val text = remember(config, secrets) { config.displayJson(secrets) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back) }
            Text(s.jsonTitle, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(horizontal = 16.dp)) { LabeledSwitch(s.showSecrets, null, secrets) { secrets = it } }
        SelectionContainer(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                text,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
        }
    }
}

/** Per settings tab, and per setting inside it: may the remote settings file change it? */
@Composable
internal fun RemoteChoice(config: LauncherConfig, strings: Strings, repo: ConfigRepository) {
    val names = SettingsHelp.tabs(strings.locale)
    val groups = remember(strings) { remoteGroups(strings) }
    val keep = config.remoteKeep.toSet()
    fun choose(keys: Collection<String>, remote: Boolean) = repo.update { c ->
        c.copy(remoteKeep = if (remote) c.remoteKeep - keys.toSet() else (c.remoteKeep + keys).distinct())
    }
    var open by rememberSaveable { mutableStateOf<SettingsTab?>(null) }
    if (!config.remoteConfigEnabled) HelpText(RemoteChoiceStrings.of(strings.locale).switchedOff)
    Column {
        groups.forEach { (tab, settings) ->
            val keys = settings.map { it.first }
            val remote = keys.count { it !in keep }
            val expanded = open == tab
            Row(
                Modifier.fillMaxWidth().clickable { open = if (expanded) null else tab },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TriStateCheckbox(
                    state = when (remote) {
                        keys.size -> ToggleableState.On
                        0 -> ToggleableState.Off
                        else -> ToggleableState.Indeterminate
                    },
                    onClick = { choose(keys, remote = remote < keys.size) },
                )
                Text(names[tab.ordinal], fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("$remote / ${keys.size}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, Modifier.padding(start = 8.dp))
            }
            if (expanded) settings.forEach { (key, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(key !in keep, role = Role.Checkbox) { choose(listOf(key), it) }
                        .padding(start = 32.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = key !in keep, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, fontSize = 16.sp)
                        if (label != key) {
                            Text(
                                key,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** JSON name and label of every setting, under the tab where it is set. */
internal fun remoteGroups(strings: Strings): List<Pair<SettingsTab, List<Pair<String, String>>>> {
    val s = RemoteChoiceStrings.of(strings.locale)
    val calls = CallStrings.of(strings.locale)
    val albums = SharedAlbumStrings.of(strings.locale)
    val named = listOf(
        SettingsTab.LOOK to listOf(
            "language" to strings.language,
            "theme" to strings.theme,
            "colorMode" to strings.colorMode,
            "textSizePercent" to strings.textSize,
        ),
        SettingsTab.HOME to listOf(
            "columns" to strings.columns,
            "tileSpacing" to strings.tileSpacing,
            "showTileLabels" to strings.showTileLabels,
            "showFlashlight" to strings.showFlashlight,
            "showSoundOff" to strings.showSoundOff,
            "showBottomButtons" to strings.showBottomButtons,
            "allAppsOnlySelected" to strings.allAppsOnlySelected,
            "allAppsSelected" to strings.chooseAllApps,
            "homeOrder" to strings.homeOrder,
            "onlineColor" to strings.onlineColor,
        ),
        SettingsTab.TILES to listOf(
            "tiles" to strings.tiles,
            "calendarDays" to strings.calendarDays,
            "calendarHidden" to strings.calendarsToShow,
        ),
        SettingsTab.CONTACTS to listOf(
            "showFavorites" to strings.showFavorites,
            "favoriteActionsByContact" to strings.favoriteMethods,
            "favoriteActions" to strings.favoriteDefault,
            "contactPhotoRepo" to ContactPhotoStrings.of(strings.locale).repo,
            "bigButtonsPhone" to "${strings.bigCallButtons}: ${calls.phone}",
            "bigButtonsWhatsapp" to "${strings.bigCallButtons}: ${calls.whatsappVoice}",
            "bigButtonsWhatsappVideo" to "${strings.bigCallButtons}: ${calls.whatsappVideo}",
        ),
        SettingsTab.PHOTOS to listOf(
            "photoFolders" to s.photoFolders,
            "photoAlbums" to albums.title,
            "photoPreferRecent" to albums.preferRecent,
            "photoAppPackage" to strings.photoApp,
            "photoWidth" to strings.photoWidthLabel,
            "photoHeight" to strings.photoHeightLabel,
            "photoIntervalSeconds" to strings.photoInterval,
        ),
        SettingsTab.TIME_WEATHER to listOf(
            "use24Hour" to strings.use24Hour,
            "clockAppPackage" to strings.clockApp,
            "showWeather" to strings.showWeather,
            "useDeviceLocation" to strings.useDeviceLocation,
            "latitude" to strings.latitude,
            "longitude" to strings.longitude,
            "weatherAppPackage" to strings.weatherApp,
            "rainAppPackage" to strings.rainApp,
        ),
        SettingsTab.SOUND to listOf(
            "volumePercent" to strings.volume,
            "nightVolumePercent" to strings.nightVolume,
            "wakeTime" to strings.wakeTime,
            "sleepTime" to strings.sleepTime,
            "autoVolume" to strings.autoVolume,
        ),
        SettingsTab.REMINDERS to listOf("reminders" to strings.reminders),
        SettingsTab.SAFETY to listOf("sos" to "SOS", "lowBatteryPercent" to strings.lowBatteryLevel),
        SettingsTab.REPORTS to listOf(
            "sendReports" to strings.sendReports,
            "heartbeat" to strings.reportAddress,
            "trackTrustAnyCertificate" to strings.trackAnyCertificate,
            "trackSignificantMotion" to strings.trackMotion,
            "trackSteps" to strings.trackSteps,
            "trackIntervalMinutes" to strings.trackInterval,
            "trackEnableLocation" to strings.trackEnableLocation,
        ),
        SettingsTab.REMOTE to listOf(
            "commands" to strings.commandsUrl,
            "commandPollMinutes" to strings.pollMinutes,
            "remoteConfig" to strings.remoteConfigUrl,
            "remoteConfigMinutes" to strings.pollMinutes,
            "updates" to strings.updatesHint,
            "updateCheckHours" to s.updateHours,
        ),
        SettingsTab.SYSTEM to listOf(
            "autoWifi" to strings.autoWifi,
            "pin" to strings.pin,
            "kioskMode" to strings.kioskMode,
            "lockConnectivity" to strings.lockConnectivity,
        ),
    )
    // A setting that was added later without a label here can still be chosen, by its JSON name.
    val unnamed = RemoteSettingKeys - named.flatMap { it.second }.map { it.first }.toSet()
    return named.map { (tab, settings) ->
        tab to if (tab == SettingsTab.SYSTEM) settings + unnamed.map { it to it } else settings
    }
}
