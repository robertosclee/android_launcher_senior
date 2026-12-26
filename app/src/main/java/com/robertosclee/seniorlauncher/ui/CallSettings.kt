package com.robertosclee.seniorlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.calls.CallSource
import com.robertosclee.seniorlauncher.calls.CallTest
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.i18n.CallStrings
import com.robertosclee.seniorlauncher.i18n.Strings

/** Per kind of call: big buttons on or off, and a test call. */
@Composable
internal fun CallSettings(config: LauncherConfig, strings: Strings, repo: ConfigRepository) {
    val s = CallStrings.of(strings.locale)
    // Everyone on the Contacts screen, once.
    val favorites by rememberFavorites(config.showFavorites)
    val people = contactTiles(favorites, config).distinctBy { it.person() }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val caller = people.firstOrNull { it.person().toString() == chosen } ?: people.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CallRow(s.phone, s.test, CallSource.PHONE, caller, config.bigButtonsPhone) { on -> repo.update { it.copy(bigButtonsPhone = on) } }
        CallRow(s.whatsappVoice, s.test, CallSource.WHATSAPP, caller, config.bigButtonsWhatsapp) { on -> repo.update { it.copy(bigButtonsWhatsapp = on) } }
        CallRow(s.whatsappVideo, s.test, CallSource.WHATSAPP_VIDEO, caller, config.bigButtonsWhatsappVideo) { on -> repo.update { it.copy(bigButtonsWhatsappVideo = on) } }
        if (caller != null) CallerRow(s.testFrom, people, caller) { chosen = it.person().toString() }
        HelpText(s.testHelp)
    }
}

/** Who the test call seems to come from. */
@Composable
private fun CallerRow(title: String, people: List<Tile>, caller: Tile, onPick: (Tile) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Text(caller.label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                for (p in people) DropdownMenuItem(
                    text = { Text(p.label, fontSize = 18.sp) },
                    onClick = { onPick(p); open = false },
                )
            }
        }
    }
}

@Composable
private fun CallRow(name: String, test: String, source: CallSource, caller: Tile?, on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().settingSpot(name),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        // Nothing to see when it is off: the phone's or WhatsApp's own screen is used then.
        OutlinedButton(onClick = { CallTest.start(context, source, caller) }, enabled = on) { Text(test, fontSize = 16.sp) }
        Switch(checked = on, onCheckedChange = onChange)
    }
}
