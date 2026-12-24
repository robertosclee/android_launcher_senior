package com.robertosclee.seniorlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.background.EventLog
import com.robertosclee.seniorlauncher.background.LogEntry
import com.robertosclee.seniorlauncher.background.LogKind
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Suppress("DEPRECATION")
private fun kindIcon(kind: LogKind): Pair<ImageVector, Color> = when (kind) {
    LogKind.UPDATE -> Icons.Filled.SystemUpdate to Color(0xFF64B5F6)
    LogKind.WEATHER -> Icons.Filled.Cloud to Color(0xFF90CAF9)
    LogKind.REPORT -> Icons.Filled.Upload to Color(0xFF81C784)
    LogKind.COMMAND -> Icons.Filled.SettingsRemote to Color(0xFFFFB74D)
    LogKind.SETTINGS -> Icons.Filled.Tune to Color(0xFFBA68C8)
    LogKind.REMINDER -> Icons.Filled.NotificationsActive to Color(0xFFFFEB3B)
    LogKind.VOLUME -> Icons.Filled.VolumeUp to Color(0xFF4DD0E1)
    LogKind.WIFI -> Icons.Filled.Wifi to Color(0xFF00E5FF)
    LogKind.CALL -> Icons.Filled.Call to Color(0xFF25D366)
    LogKind.PROBLEM -> Icons.Filled.Warning to Color(0xFFFF5252)
}

/** "14:05" for today, else "09-12 14:05". */
@Composable
private fun whenText(time: Long, strings: Strings): String {
    val today = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
    val pattern = timePattern(LocalUse24Hour.current, strings.locale)
    return formatTime(time, if (today) pattern else "dd-MM $pattern", strings.locale)
}

/** Home-screen tile with the most recent background events. A tap opens the full log. */
@Composable
fun LogTile(tile: Tile, strings: Strings, compact: Boolean, onOpen: () -> Unit) = OnTile(Color(tile.color)) {
    val context = LocalContext.current
    val entries by remember { EventLog.entries(context) }.collectAsState()
    val size = if (compact) 13.sp else 16.sp
    Column(
        Modifier
            .fillMaxSize()
            .keyTile(Color(tile.color))
            .clickable(onClick = onOpen)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ListAlt, null, tint = tileIcon(Color(tile.color)), modifier = Modifier.size(if (compact) 20.dp else 24.dp))
            Spacer(Modifier.width(6.dp))
            Text(tile.label, color = Ink, fontSize = if (compact) 15.sp else 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (entries.isEmpty()) {
            Text(strings.logEmpty, color = Ink, fontSize = size)
        }
        entries.take(8).forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (icon, tint) = kindIcon(e.kind)
                Icon(icon, null, tint = legible(tint), modifier = Modifier.size(if (compact) 14.dp else 18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    whenText(e.time, strings) + ": " + e.text,
                    color = Ink,
                    fontSize = size,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Full-screen list of all logged background events, newest first, with a big Back bar. */
@Composable
fun LogScreen(strings: Strings, onClose: () -> Unit) {
    val context = LocalContext.current
    val entries by remember { EventLog.entries(context) }.collectAsState()
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().screenBackground()) {
        Row(
            Modifier.fillMaxWidth().panelBackground().clickable(onClick = onClose).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = Ink, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Text(strings.back + "   ·   " + strings.log, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        if (entries.isEmpty()) {
            Text(
                strings.logEmpty,
                color = Ink,
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(entries) { e -> LogRow(e, strings) }
        }
    }
}

@Composable
private fun LogRow(e: LogEntry, strings: Strings) {
    val (icon, tint) = kindIcon(e.kind)
    Row(
        Modifier.fillMaxWidth().panelBackground().padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = legible(tint), modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(whenText(e.time, strings), color = dimInk(Color(0xFFBDBDBD)), fontSize = 15.sp)
            Text(e.text, color = Ink, fontSize = 19.sp)
        }
    }
}
