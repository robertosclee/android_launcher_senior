package com.robertosclee.seniorlauncher.ui

import android.database.ContentObserver
import android.provider.CalendarContract
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.calendar.CalendarChange
import com.robertosclee.seniorlauncher.calendar.CalendarChanges
import com.robertosclee.seniorlauncher.calendar.CalendarEvent
import com.robertosclee.seniorlauncher.calendar.CalendarItem
import com.robertosclee.seniorlauncher.calendar.CalendarSource
import com.robertosclee.seniorlauncher.calendar.ChangeKind
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.i18n.CalendarStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Events for [days] days, re-read when a calendar changes, every 5 minutes, when the settings change, and when [refreshes] does. */
@Composable
private fun rememberEvents(config: LauncherConfig, days: Int, refreshes: Int = 0): State<List<CalendarEvent>?> {
    val context = LocalContext.current
    return produceState<List<CalendarEvent>?>(null, days, config.calendarHidden, refreshes) {
        val edited = Channel<Unit>(Channel.CONFLATED)
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                edited.trySend(Unit)
            }
        }
        var observing = false
        try {
            while (true) {
                if (!observing && CalendarSource.hasPermission(context)) {
                    observing = runCatching {
                        context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
                    }.isSuccess
                }
                value = withContext(Dispatchers.IO) {
                    runCatching { CalendarChanges.refresh(context) }
                    runCatching { CalendarSource.events(context, days, config.calendarHidden.toSet()) }.getOrDefault(value ?: emptyList())
                }
                delay(1_000L) // a sync reports many edits in a row
                withTimeoutOrNull(5 * 60_000L) { edited.receive() }
            }
        } finally {
            if (observing) context.contentResolver.unregisterContentObserver(observer)
        }
    }
}

/** Recent changes in the calendars that are shown, soonest event first. */
@Composable
private fun recentChanges(config: LauncherConfig): List<CalendarChange> {
    val state by CalendarChanges.state.collectAsState()
    return remember(state, config.calendarHidden) {
        state?.changes.orEmpty()
            .filter { it.item.visible && it.item.calendarId !in config.calendarHidden }
            .sortedBy { it.item.start }
    }
}

/** Marks an event that was changed and not tapped yet. */
@Composable
private fun ChangeDot(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(Color(0xFFD50000), CircleShape).border(size / 8, Color.White, CircleShape))
}

@Composable
private fun timeText(e: CalendarEvent, strings: Strings): String =
    if (e.allDay) strings.allDay
    else formatTime(e.begin, timePattern(LocalUse24Hour.current, strings.locale), strings.locale)

/** Home-screen tile: today's date and today's appointments. A tap opens the agenda. */
@Composable
fun CalendarTile(tile: Tile, config: LauncherConfig, strings: Strings, compact: Boolean, onOpen: () -> Unit) = OnTile(Color(tile.color)) {
    val context = LocalContext.current
    val events by rememberEvents(config, 1)
    val today = LocalDate.now()
    val todays = events.orEmpty().filter { it.day == today }
    val unseen = recentChanges(config).filter { !it.seen }.map { it.item.id }.toSet()

    Column(
        Modifier
            .fillMaxSize()
            .keyTile(Color(tile.color))
            .clickable(onClick = onOpen)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CalendarMonth, null, tint = tileIcon(Color(tile.color)), modifier = Modifier.size(if (compact) 20.dp else 26.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE d MMMM", strings.locale)),
                color = Ink,
                fontSize = if (compact) 15.sp else 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (unseen.isNotEmpty()) ChangeDot(if (compact) 14.dp else 18.dp, Modifier.padding(start = 6.dp))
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
                                color = Ink,
                                fontSize = if (compact) 14.sp else 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.widthIn(min = if (compact) 44.dp else 56.dp),
                            )
                            Text(
                                e.title,
                                color = Ink,
                                fontSize = if (compact) 14.sp else 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (e.id in unseen) ChangeDot(if (compact) 10.dp else 12.dp, Modifier.padding(start = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallLine(text: String, compact: Boolean) {
    Text(text, color = Ink, fontSize = if (compact) 14.sp else 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/**
 * Full-screen list of the recent changes and the coming [LauncherConfig.calendarDays] days, with a
 * big Back bar and a Refresh button. Tapping an event shows its whole description (or [LauncherConfig.calendarExpanded] always
 * does) and removes its dot.
 */
@Composable
fun AgendaScreen(config: LauncherConfig, strings: Strings, onClose: () -> Unit) {
    val refresh = rememberCalendarRefresh()
    val events by rememberEvents(config, config.calendarDays.coerceIn(1, 60), refresh.count)
    val changes = recentChanges(config)
    val changeOf = changes.associateBy { it.item.id }
    val texts = CalendarStrings.of(strings.locale)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onSeen: (CalendarChange?) -> Unit = { change ->
        if (change != null && !change.seen) scope.launch(Dispatchers.IO) { CalendarChanges.markSeen(context, change.item.id) }
    }
    BackHandler(onBack = onClose)
    val today = LocalDate.now()
    val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", strings.locale)

    Column(Modifier.fillMaxSize().screenBackground()) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).panelBackground(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).fillMaxHeight().clickable(onClick = onClose).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = Ink, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Text(strings.back + "   ·   " + strings.calendar, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Column(
                Modifier.fillMaxHeight().clickable(enabled = !refresh.busy, onClick = refresh::start).padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                RefreshIcon(refresh.busy, 34.dp, Ink)
                Text(texts.refresh, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        refresh.message(strings)?.let {
            Text(it, color = Ink, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp))
        }
        val list = events
        if (list != null && list.isEmpty() && changes.isEmpty()) {
            Text(
                strings.noAppointments,
                color = Ink,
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
            if (list != null && changes.isNotEmpty()) {
                item(key = "changes") { DayTitle(texts.recentlyChanged, legible(Color(0xFFFFEA00))) }
                items(changes, key = { "change_${it.item.id}" }) { change ->
                    // A repeating event is stored with its first day; show the next one.
                    val next = list.firstOrNull { it.id == change.item.id && change.item.repeat != null }
                    val e = next ?: change.item.asEvent()
                    val day = if (next == null && change.item.repeat != null) texts.repeats else e.day.format(dayFormat)
                    AgendaRow(e, strings, texts, change, onSeen, config.calendarExpanded, day)
                }
            }
            list.orEmpty().groupBy { it.day }.forEach { (day, dayEvents) ->
                item(key = day.toString()) {
                    val name = when (day) {
                        today -> strings.today + " · " + day.format(dayFormat)
                        today.plusDays(1) -> strings.tomorrow + " · " + day.format(dayFormat)
                        else -> day.format(dayFormat)
                    }
                    DayTitle(name.replaceFirstChar { it.titlecase(strings.locale) }, if (day == today) legible(Color(0xFFFFEA00)) else Ink)
                }
                items(dayEvents, key = { "${day}_${it.begin}_${it.id}" }) { e -> AgendaRow(e, strings, texts, changeOf[e.id], onSeen, config.calendarExpanded) }
            }
        }
    }
}

@Composable
private fun DayTitle(text: String, color: Color) {
    Text(text, color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
}

/**
 * One event. A tap shows all of it, unless it is [alwaysOpen]. [day] is shown above the title where the list itself does not tell the day.
 */
@Composable
private fun AgendaRow(
    e: CalendarEvent,
    strings: Strings,
    texts: CalendarStrings,
    change: CalendarChange?,
    onSeen: (CalendarChange?) -> Unit,
    alwaysOpen: Boolean,
    day: String? = null,
) {
    var tapped by rememberSaveable { mutableStateOf(false) }
    val open = alwaysOpen || tapped
    var cut by remember { mutableStateOf(false) }
    val cancelled = change?.kind == ChangeKind.CANCELLED
    val dim = dimInk(Color(0xFFBDBDBD))
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .panelBackground()
            .clickable {
                tapped = !tapped
                onSeen(change)
            },
    ) {
        Box(Modifier.width(8.dp).fillMaxHeight().background(Color(e.color or 0xFF000000.toInt())))
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Text(
                timeText(e, strings) + ":",
                color = Ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.widthIn(min = 80.dp),
            )
            Column(Modifier.weight(1f)) {
                if (day != null) Text(day, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(e.title, color = Ink, fontSize = 22.sp, textDecoration = if (cancelled) TextDecoration.LineThrough else null)
                if (open && !e.allDay && e.end > e.begin) Text(timeRange(e.begin, e.end, strings), color = dim, fontSize = 17.sp)
                if (e.location != null) Text(e.location, color = dim, fontSize = 17.sp)
                if (change != null) {
                    changeLines(change, strings, texts).forEach {
                        Text(it, color = legible(Color(0xFFFFB74D)), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (e.description != null) {
                    Text(
                        e.description,
                        color = Ink,
                        fontSize = 18.sp,
                        maxLines = if (open) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (!open) cut = it.hasVisualOverflow },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (change != null && !change.seen) ChangeDot(20.dp, Modifier.padding(start = 8.dp, top = 4.dp))
                if (cut && !alwaysOpen) {
                    Icon(
                        if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        null,
                        tint = Ink,
                        modifier = Modifier.padding(start = 8.dp).size(32.dp),
                    )
                }
            }
        }
    }
}

private fun CalendarItem.asEvent() = CalendarEvent(
    id = id,
    title = title.ifEmpty { "–" },
    begin = start,
    end = end,
    allDay = allDay,
    color = color,
    location = location.ifEmpty { null },
    description = CalendarSource.plainText(description),
    day = localDay(),
)

/** All-day events are stored as UTC midnight. */
private fun CalendarItem.localDay(): LocalDate =
    Instant.ofEpochMilli(start).atZone(if (allDay) ZoneOffset.UTC else ZoneId.systemDefault()).toLocalDate()

@Composable
private fun timeRange(begin: Long, end: Long, strings: Strings): String {
    val pattern = timePattern(LocalUse24Hour.current, strings.locale)
    return formatTime(begin, pattern, strings.locale) + " – " + formatTime(end, pattern, strings.locale)
}

/** What is different, with the old value where that helps. */
@Composable
private fun changeLines(change: CalendarChange, strings: Strings, texts: CalendarStrings): List<String> {
    val old = change.before
    val new = change.item
    return when {
        change.kind == ChangeKind.NEW -> listOf(texts.isNew)
        change.kind == ChangeKind.CANCELLED -> listOf(texts.cancelled)
        old == null -> emptyList()
        else -> buildList {
            if (old.start != new.start || old.end != new.end || old.allDay != new.allDay) {
                // Of a repeating event only the weekday says something: the date is that of the first time.
                val day = old.localDay().format(DateTimeFormatter.ofPattern(if (old.repeat != null) "EEEE" else "EEE d MMM", strings.locale))
                add(texts.time.format(day + " " + if (old.allDay) strings.allDay else timeRange(old.start, old.end, strings)))
            }
            if (old.title != new.title) add(texts.title.format(old.title.ifEmpty { "–" }))
            if (old.location != new.location) add(if (old.location.isEmpty()) texts.placeAdded else texts.place.format(old.location))
            if (old.description != new.description) add(texts.description)
            if (old.repeat != new.repeat) add(texts.repeat)
        }
    }
}
