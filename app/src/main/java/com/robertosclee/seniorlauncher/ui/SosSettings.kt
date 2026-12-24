package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.robertosclee.seniorlauncher.background.Permissions
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.SosConfig
import com.robertosclee.seniorlauncher.config.SosContact
import com.robertosclee.seniorlauncher.config.TelegramChat
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.i18n.SosStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.sos.SosActivity
import com.robertosclee.seniorlauncher.sos.TelegramBot
import kotlinx.coroutines.launch
import java.util.UUID

/** Settings of the SOS alert: the button, who is told on WhatsApp and Telegram, and a test. */
@Composable
fun SosSettings(config: LauncherConfig, strings: Strings, repo: ConfigRepository) {
    val s = SosStrings.of(strings.locale)
    val sos = config.sos
    val change: ((SosConfig) -> SosConfig) -> Unit = { f -> repo.update { it.copy(sos = f(it.sos)) } }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Block { ButtonSettings(config, s, repo); MessageSettings(sos, s, change) }
            Block { WhatsAppSettings(config, s, change) }
            Block { TelegramSettings(sos, s, change) }
            Block { TestSettings(s) }
        }
    }
}

@Composable
private fun ButtonSettings(config: LauncherConfig, s: SosStrings, repo: ConfigRepository) {
    val tile = config.tiles.firstOrNull { it.type == TileType.SOS }
    SwitchRow(s.showButton, s.showButtonHelp, tile != null) { on ->
        repo.update { c ->
            c.copy(
                tiles = if (on) c.tiles + Tile(UUID.randomUUID().toString(), TileType.SOS, "SOS", color = 0xFFC62828)
                else c.tiles.filterNot { it.type == TileType.SOS },
            )
        }
    }
    if (tile != null) TextSetting(tile.phoneNumber.orEmpty(), s.number, KeyboardType.Phone, key = tile.id) { number ->
        repo.update { c -> c.copy(tiles = c.tiles.map { if (it.id == tile.id) it.copy(phoneNumber = number.trim().ifEmpty { null }) else it }) }
    }
}

@Composable
private fun MessageSettings(sos: SosConfig, s: SosStrings, change: ((SosConfig) -> SosConfig) -> Unit) {
    TextSetting(sos.message, s.message, placeholder = s.defaultMessage) { text -> change { it.copy(message = text) } }
    SwitchRow(s.photos, s.photosHelp, sos.photos) { on -> change { it.copy(photos = on) } }
}

@Composable
private fun WhatsAppSettings(config: LauncherConfig, s: SosStrings, change: ((SosConfig) -> SosConfig) -> Unit) {
    val context = LocalContext.current
    val favorites by rememberFavorites(config.showFavorites)
    val chosen = config.sos.contacts
    val configured = contactTiles(favorites, config).distinctBy { it.person() }.map { SosContact(it.label, it.phoneNumber, it.contactId) }
    // Someone whose tile was removed still gets the SOS, so must stay visible to be unticked.
    val all = configured + chosen.filter { c -> configured.none { it.person() == c.person() } }
    Title(s.contacts, if (all.isEmpty()) s.noContacts else s.contactsHelp)
    if (all.isNotEmpty()) Column {
        for (contact in all) {
            val on = chosen.any { it.person() == contact.person() }
            CheckRow(contact.name, contact.phoneNumber ?: s.noNumber, on) {
                change { c -> c.copy(contacts = c.contacts.filterNot { it.person() == contact.person() } + if (on) emptyList() else listOf(contact)) }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextSetting(config.sos.whatsappGroup, s.waGroup) { text -> change { it.copy(whatsappGroup = text) } }
        Help(s.waGroupHelp)
    }
    // Checked again after coming back from the phone's own settings.
    var helper by remember { mutableStateOf(Permissions.hasCallHelper(context)) }
    LifecycleResumeEffect(Unit) {
        helper = Permissions.hasCallHelper(context)
        onPauseOrDispose { }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = { Permissions.openAccessibilitySettings(context) }, modifier = Modifier.fillMaxWidth()) {
            Text(
                (if (helper) "✓  " else "✗  ") + s.waHelper,
                fontSize = 16.sp,
                color = if (helper) LocalContentColor.current else MaterialTheme.colorScheme.error,
            )
        }
        Help(s.waHelperHelp)
    }
}

/** The same for all tiles of one person, like [Tile.person]. */
private fun SosContact.person(): Any = contactId ?: phoneNumber?.filter { it.isDigit() }?.takeLast(9) ?: name

@Composable
private fun TelegramSettings(sos: SosConfig, s: SosStrings, change: ((SosConfig) -> SosConfig) -> Unit) {
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf(emptyList<TelegramChat>()) }
    var problem by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    var chatId by remember { mutableStateOf("") }
    Title(s.telegram, s.telegramHelp)
    TextSetting(sos.telegramToken, s.token, KeyboardType.Password) { text -> change { it.copy(telegramToken = text.trim()) } }
    OutlinedButton(
        enabled = sos.telegramToken.isNotBlank() && !searching,
        onClick = {
            searching = true
            scope.launch {
                val (chats, error) = TelegramBot(sos.telegramToken).findChats()
                found = chats
                problem = error ?: s.noChats.takeIf { chats.isEmpty() }
                searching = false
            }
        },
    ) { Text(s.findChats, fontSize = 16.sp) }
    problem?.let { Text(it, fontSize = 15.sp, color = MaterialTheme.colorScheme.error) }
    val chats = (sos.telegramChats + found).distinctBy { it.id }
    if (chats.isNotEmpty()) Column {
        for (chat in chats) {
            val on = sos.telegramChats.any { it.id == chat.id }
            CheckRow(chat.title, chat.id.toString(), on) {
                // Keep it in the list, so an accidental untick can be undone.
                if (on) found = found + chat
                change { c -> c.copy(telegramChats = c.telegramChats.filterNot { it.id == chat.id } + if (on) emptyList() else listOf(chat)) }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = chatId,
            onValueChange = { chatId = it },
            label = { Text(s.chatId, fontSize = 14.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        val id = chatId.trim().toLongOrNull()
        Button(enabled = id != null, onClick = {
            if (id != null) change { c -> c.copy(telegramChats = (c.telegramChats + TelegramChat(id, id.toString())).distinctBy { it.id }) }
            chatId = ""
        }) { Text(s.add, fontSize = 16.sp) }
    }
}

@Composable
private fun TestSettings(s: SosStrings) {
    val context = LocalContext.current
    Button(
        onClick = {
            runCatching { context.startActivity(SosActivity.intent(context, null, test = true)) }
                .onFailure { Toast.makeText(context, it.javaClass.simpleName, Toast.LENGTH_LONG).show() }
        },
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828), contentColor = Color.White),
        modifier = Modifier.fillMaxWidth(),
    ) { Text(s.test, fontSize = 18.sp) }
    Help(s.testHelp)
}

// ---------------------------------------------------------------------- building blocks

@Composable
private fun Block(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        content = content,
    )
}

@Composable
private fun Title(text: String, help: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Help(help)
    }
}

@Composable
private fun Help(text: String) {
    Text(text, fontSize = 14.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
}

@Composable
private fun SwitchRow(text: String, help: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) { Title(text, help) }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun CheckRow(text: String, detail: String, checked: Boolean, onToggle: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle)) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Column {
            Text(text, fontSize = 18.sp)
            Help(detail)
        }
    }
}

/** Saved while typing. Keeps its own text, so the cursor stays put; [key] starts it afresh. */
@Composable
private fun TextSetting(
    value: String,
    label: String,
    keyboard: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
    key: Any = Unit,
    onChange: (String) -> Unit,
) {
    var text by remember(key) { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; onChange(it) },
        label = { Text(label, fontSize = 14.sp) },
        placeholder = placeholder?.let { { Text(it, fontSize = 18.sp) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}
