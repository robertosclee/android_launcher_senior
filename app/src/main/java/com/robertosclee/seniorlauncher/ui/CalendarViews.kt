package com.robertosclee.seniorlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.calendar.CalendarEvent
import com.robertosclee.seniorlauncher.calendar.CalendarSource
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Events for [days] days, re-read every 5 minutes (and when the settings change). */
@Composable
private fun rememberEvents(config: LauncherConfig, days: Int): State<List<CalendarEvent>?> {
    val context = LocalContext.current
    return produceState<List<CalendarEvent>?>(null, days, config.calendarHidden) {
        while (true) {
            value = withContext(Dispatchers.IO) {
                runCatching { CalendarSource.events(context, days, config.calendarHidden.toSet()) }.getOrDefault(value ?: emptyList())
            }
            delay(5 * 60_000L)
        }
    }
}

private fun timeText(e: CalendarEvent, strings: Strings): String =
    if (e.allDay) strings.allDay
    else Instant.ofEpochMilli(e.begin).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

/** Home-screen tile: today's date and today's appointments. A tap opens the agenda. */
@Composable
fun CalendarTile(tile: Tile, config: LauncherConfig, strings: Strings, compact: Boolean, onOpen: () -> Unit) {
    val context = LocalContext.current
    val events by rememberEvents(config, 1)
    val today = LocalDate.now()
    val todays = events.orEmpty().filter { it.day == today }

    Column(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color(tile.color))
            .clickable(onClick = onOpen)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CalendarMonth, null, tint = Color.White, modifier = Modifier.size(if (compact) 20.dp else 26.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE d MMMM", strings.locale)),
                color = Color.White,
                fontSize = if (compact) 15.sp else 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            !CalendarSource.hasPermission(context) -> SmallLine(strings.calendarNoAccess, compact)
            events == null -> {}
            todays.isEmpty() -> SmallLine(strings.nothingToday, compact)
            else -> {
                // Show what fits; the rest is in the agenda.
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    todays.forEach { e ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                timeText(e, strings) + ":",
                                color = Color.White,
                                fontSize = if (compact) 14.sp else 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.widthIn(min = if (compact) 44.dp else 56.dp),
                            )
                            Text(
                                e.title,
                                color = Color.White,
                                fontSize = if (compact) 14.sp else 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallLine(text: String, compact: Boolean) {
    Text(text, color = Color.White, fontSize = if (compact) 14.sp else 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** Full-screen list of the coming [LauncherConfig.calendarDays] days, with a big Back bar. */
@Composable
fun AgendaScreen(config: LauncherConfig, strings: Strings, onClose: () -> Unit) {
    val events by rememberEvents(config, config.calendarDays.coerceIn(1, 60))
    BackHandler(onBack = onClose)
    val today = LocalDate.now()
    val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", strings.locale)

    Column(Modifier.fillMaxSize().background(DarkBackground)) {
        Row(
            Modifier.fillMaxWidth().background(DarkCard).clickable(onClick = onClose).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = Color.White, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Text(strings.back + "   ·   " + strings.calendar, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        val list = events
        if (list != null && list.isEmpty()) {
            Text(
                strings.noAppointments,
                color = Color.White,
                fontSize = 24.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            list.orEmpty().groupBy { it.day }.forEach { (day, dayEvents) ->
                item(key = day.toString()) {
                    val name = when (day) {
                        today -> strings.today + " · " + day.format(dayFormat)
                        today.plusDays(1) -> strings.tomorrow + " · " + day.format(dayFormat)
                        else -> day.format(dayFormat)
                    }
                    Text(
                        name.replaceFirstChar { it.titlecase(strings.locale) },
                        color = if (day == today) Color(0xFFFFEA00) else Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                    )
                }
                items(dayEvents, key = { "${day}_${it.begin}_${it.title}_${it.color}" }) { e -> AgendaRow(e, strings) }
            }
        }
    }
}

@Composable
private fun AgendaRow(e: CalendarEvent, strings: Strings) {
    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).background(DarkCard)) {
        Box(Modifier.width(8.dp).fillMaxHeight().background(Color(e.color or 0xFF000000.toInt())))
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Text(
                timeText(e, strings) + ":",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.widthIn(min = 80.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(e.title, color = Color.White, fontSize = 22.sp)
                if (e.location != null) Text(e.location, color = Color(0xFFBDBDBD), fontSize = 17.sp)
            }
        }
    }
}
