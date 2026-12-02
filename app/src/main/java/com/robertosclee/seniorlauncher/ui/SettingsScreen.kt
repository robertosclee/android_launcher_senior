package com.robertosclee.seniorlauncher.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.background.DeviceOwner
import com.robertosclee.seniorlauncher.background.LastRun
import com.robertosclee.seniorlauncher.background.Scheduler
import com.robertosclee.seniorlauncher.actions.InstalledApp
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.Language
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileColors
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.i18n.Strings
import java.util.UUID

@Composable
fun SettingsScreen(
    config: LauncherConfig,
    strings: Strings,
    repo: ConfigRepository,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<Tile?>(null) }
    var pickingApp by remember { mutableStateOf(false) }
    var pickingPhotoApp by remember { mutableStateOf(false) }
    var latText by remember(config.latitude) { mutableStateOf(config.latitude?.toString() ?: "") }
    var urlText by remember(config.heartbeatUrl) { mutableStateOf(config.heartbeatUrl ?: "") }
    var lastRun by remember { mutableStateOf(LastRun.get(context)) }
    var isOwner by remember { mutableStateOf(DeviceOwner.isOwner(context)) }
    var lonText by remember(config.longitude) { mutableStateOf(config.longitude?.toString() ?: "") }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            // Keep read access after a reboot.
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            repo.update { it.copy(photoFolder = uri.toString()) }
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

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.White),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                }
                Text(strings.settings, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
        }

        // ---- Language ----
        item { SectionTitle(strings.language) }
        item {
            ChipRow(
                options = Language.entries,
                selected = config.language,
                label = { Strings.languageName(it) },
                onSelect = { lang -> repo.update { it.copy(language = lang) } },
            )
        }

        // ---- Columns ----
        item { SectionTitle(strings.columns) }
        item {
            ChipRow(
                options = listOf(1, 2, 3),
                selected = config.columns,
                label = { it.toString() },
                onSelect = { n -> repo.update { it.copy(columns = n) } },
            )
        }

        // ---- Tiles ----
        item { SectionTitle(strings.tiles) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { pickingApp = true }) { Text(strings.addApp) }
                Button(onClick = { pickContact.launch(null) }) { Text(strings.addContact) }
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

        // ---- Photos ----
        item { SectionTitle(strings.photos) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickFolder.launch(null) }) { Text(strings.choosePhotoFolder) }
                config.photoFolder?.let {
                    Text(Uri.parse(it).lastPathSegment ?: it, fontSize = 14.sp, color = Color.DarkGray)
                }
                OutlinedButton(onClick = { pickingPhotoApp = true }) {
                    Text(strings.photoApp + ": " + (config.photoAppPackage?.let { appLabel(context, it) } ?: "–"), fontSize = 16.sp)
                }
                Text(strings.photoInterval, fontSize = 16.sp)
                ChipRow(
                    options = listOf(5, 10, 30, 60),
                    selected = config.photoIntervalSeconds,
                    label = { it.toString() },
                    onSelect = { n -> repo.update { it.copy(photoIntervalSeconds = n) } },
                )
            }
        }

        // ---- Weather ----
        item { SectionTitle(strings.weather) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabeledSwitch(strings.showWeather, config.showWeather) { on -> repo.update { it.copy(showWeather = on) } }
                LabeledSwitch(strings.useDeviceLocation, config.useDeviceLocation) { on ->
                    repo.update { it.copy(useDeviceLocation = on) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text(strings.latitude, fontSize = 14.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lonText,
                        onValueChange = { lonText = it },
                        label = { Text(strings.longitude, fontSize = 14.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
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
            }
        }

        // ---- Every hour ----
        item { SectionTitle(strings.everyHour) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.volume, fontSize = 16.sp)
                ChipRow(
                    options = listOf(40, 60, 80, 100),
                    selected = config.volumePercent,
                    label = { it.toString() },
                    onSelect = { n -> repo.update { it.copy(volumePercent = n) } },
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it.trim() },
                    label = { Text(strings.heartbeatUrl, fontSize = 14.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        enabled = urlText != (config.heartbeatUrl ?: ""),
                        onClick = { repo.update { it.copy(heartbeatUrl = urlText.ifBlank { null }) } },
                    ) { Text(strings.save) }
                    OutlinedButton(onClick = {
                        Scheduler.runNow(context)
                        Toast.makeText(context, strings.runStarted, Toast.LENGTH_SHORT).show()
                    }) { Text(strings.runNow) }
                    TextButton(onClick = { lastRun = LastRun.get(context) }) { Text("↻") }
                }
                Text("${strings.lastRun}: ${lastRun ?: "–"}", fontSize = 14.sp, color = Color.DarkGray)

                Text(strings.deviceOwner, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(if (isOwner) strings.deviceOwnerOn else strings.deviceOwnerOff, fontSize = 14.sp)
                if (isOwner) {
                    LabeledSwitch(strings.lockConnectivity, config.lockConnectivity) { on ->
                        repo.update { it.copy(lockConnectivity = on) }
                        DeviceOwner.applyRestrictions(context, on)
                    }
                    OutlinedButton(onClick = {
                        DeviceOwner.release(context)
                        isOwner = DeviceOwner.isOwner(context)
                    }) { Text(strings.releaseOwner, color = Color(0xFFC62828)) }
                }
            }
        }

        // ---- PIN ----
        item { SectionTitle(strings.pin) }
        item {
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
        }

        // ---- Phone setup & backup ----
        item { HorizontalDivider() }
        item {
            OutlinedButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(strings.setAsHome) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    copyToClipboard(context, repo.exportJson())
                    Toast.makeText(context, strings.configCopied, Toast.LENGTH_SHORT).show()
                }) { Text(strings.copyConfig, fontSize = 16.sp) }
                OutlinedButton(onClick = {
                    val ok = readClipboard(context)?.let(repo::importJson) == true
                    Toast.makeText(context, if (ok) strings.configImported else strings.configInvalid, Toast.LENGTH_LONG).show()
                }) { Text(strings.pasteConfig, fontSize = 16.sp) }
            }
        }
    }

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

    if (pickingPhotoApp) {
        AppPickerDialog(
            strings = strings,
            onPick = { app ->
                pickingPhotoApp = false
                repo.update { it.copy(photoAppPackage = app.packageName) }
            },
            onDismiss = { pickingPhotoApp = false },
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

@Composable
private fun LabeledSwitch(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(text, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun appLabel(context: Context, packageName: String): String = try {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
} catch (e: Exception) {
    packageName
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            .background(Color(0xFFF2F2F2))
            .padding(8.dp),
    ) {
        Spacer(Modifier.size(28.dp).clip(CircleShape).background(Color(tile.color)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tile.label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (tile.type == TileType.CONTACT) strings.action(tile.action) else (tile.packageName ?: ""),
                fontSize = 14.sp,
                color = Color.DarkGray,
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
    val apps = remember { DeviceQueries.installedApps(context) }
    val iconPx = with(LocalDensity.current) { 40.dp.roundToPx() }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(Modifier.padding(20.dp)) {
                Text(strings.chooseApp, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 480.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        val icon = remember(app.packageName) { DeviceQueries.appIcon(context, app.packageName, iconPx) }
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
                            .border(if (c == selected) 4.dp else 0.dp, Color.Black, CircleShape)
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

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Senior launcher settings", text))
}

private fun readClipboard(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}
