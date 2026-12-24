package com.robertosclee.seniorlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.calls.CallSource
import com.robertosclee.seniorlauncher.calls.CallTest
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.i18n.CallStrings
import com.robertosclee.seniorlauncher.i18n.Strings

/** Per kind of call: big buttons on or off, and a test call. */
@Composable
internal fun CallSettings(config: LauncherConfig, strings: Strings, repo: ConfigRepository) {
    val s = CallStrings.of(strings.locale)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CallRow(s.phone, s.test, CallSource.PHONE, config.bigButtonsPhone) { on -> repo.update { it.copy(bigButtonsPhone = on) } }
        CallRow(s.whatsappVoice, s.test, CallSource.WHATSAPP, config.bigButtonsWhatsapp) { on -> repo.update { it.copy(bigButtonsWhatsapp = on) } }
        CallRow(s.whatsappVideo, s.test, CallSource.WHATSAPP_VIDEO, config.bigButtonsWhatsappVideo) { on -> repo.update { it.copy(bigButtonsWhatsappVideo = on) } }
        HelpText(s.testHelp)
    }
}

@Composable
private fun CallRow(name: String, test: String, source: CallSource, on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        // Nothing to see when it is off: the phone's or WhatsApp's own screen is used then.
        OutlinedButton(onClick = { CallTest.start(context, source) }, enabled = on) { Text(test, fontSize = 16.sp) }
        Switch(checked = on, onCheckedChange = onChange)
    }
}
