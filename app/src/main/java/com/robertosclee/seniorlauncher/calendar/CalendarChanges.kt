package com.robertosclee.seniorlauncher.calendar

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** An event as the calendar app stores it: a repeating event is one item. */
@Serializable
data class CalendarItem(
    val id: Long,
    /** Id on the server; stays the same when the phone downloads the calendar again. */
    val syncId: String? = null,
    val calendarId: Long,
    val title: String = "",
    val start: Long,
    val end: Long,
    val allDay: Boolean = false,
    val location: String = "",
    val description: String = "",
    /** How it repeats, or null for a single event. */
    val repeat: String? = null,
    /** For one changed or cancelled day of a repeating event: that event, and when this day was planned. */
    val originalId: Long? = null,
    val originalStart: Long = 0,
    val cancelled: Boolean = false,
    /** End of the last occurrence; null = repeats forever. */
    val last: Long? = null,
    val color: Int = 0,
    val visible: Boolean = true,
) {
    fun sameContent(o: CalendarItem) = title == o.title && start == o.start && end == o.end && allDay == o.allDay &&
        location == o.location && description == o.description && repeat == o.repeat

    fun isOver(today: LocalDate, zone: ZoneId): Boolean {
        val last = last ?: return false
        // All-day events end at UTC midnight after their last day.
        val end = if (allDay) Instant.ofEpochMilli(last).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant()
        else Instant.ofEpochMilli(last)
        return end.isBefore(today.atStartOfDay(zone).toInstant()) || (allDay && end == today.atStartOfDay(zone).toInstant())
    }
}

enum class ChangeKind { NEW, CHANGED, CANCELLED }

@Serializable
data class CalendarChange(
    val kind: ChangeKind,
    val item: CalendarItem,
    /** What it was before, for [ChangeKind.CHANGED]. */
    val before: CalendarItem? = null,
    /** When the launcher noticed it. */
    val at: Long,
    val seen: Boolean = false,
)

@Serializable
data class CalendarState(
    /** Known calendars, with when they appeared (0 = there from the start). */
    val calendars: Map<Long, Long> = emptyMap(),
    val items: List<CalendarItem> = emptyList(),
    val changes: List<CalendarChange> = emptyList(),
)

/**
 * Finds out what changed in the calendars. The phone does not tell when an event was edited, so
 * the events are compared with those of the previous time.
 */
object CalendarChanges {

    private const val HOUR = 60 * 60_000L
    private const val DAY = 24 * HOUR

    /** A tapped change stays in the list this long; an untapped one gets [KEEP_UNSEEN]. */
    private const val KEEP_SEEN = 7 * DAY
    private const val KEEP_UNSEEN = 30 * DAY

    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow<CalendarState?>(null)
    val state: StateFlow<CalendarState?> = _state.asStateFlow()

    /** Reads the calendars and notes the differences. Call from a background thread. */
    @Synchronized
    fun refresh(ctx: Context) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val calendars = CalendarSource.syncedCalendars(ctx) ?: return
        val old = _state.value ?: load(ctx)
        var items = CalendarSource.items(ctx, today.atStartOfDay(zone).toInstant().toEpochMilli()) ?: return
        // An event that was moved to the past is not among the coming events, but it is not cancelled.
        val ids = items.mapTo(HashSet()) { it.id }
        val gone = old?.items.orEmpty().map { it.id }.filter { it !in ids }
        if (gone.isNotEmpty()) items = items + (CalendarSource.itemsById(ctx, gone) ?: return)
        save(ctx, compare(old, calendars, items, System.currentTimeMillis(), today, zone))
    }

    /** Removes the dot of the event with this id. Call from a background thread. */
    @Synchronized
    fun markSeen(ctx: Context, id: Long) {
        val s = _state.value ?: return
        save(ctx, s.copy(changes = s.changes.map { if (it.item.id == id) it.copy(seen = true) else it }))
    }

    internal fun compare(
        old: CalendarState?,
        calendars: Set<Long>,
        items: List<CalendarItem>,
        now: Long,
        today: LocalDate,
        zone: ZoneId,
    ): CalendarState {
        // The first time there is nothing to compare with.
        if (old == null) return CalendarState(calendars.associateWith { 0L }, items)

        val known = calendars.associateWith { old.calendars[it] ?: now }
        // The events of a newly added calendar come in little by little; those are not changes.
        fun settling(calendar: Long) = known[calendar].let { it == null || (it > 0 && now - it < HOUR) }

        val oldById = old.items.associateBy { it.id }
        val oldBySync = old.items.filter { it.syncId != null }.associateBy { it.calendarId to it.syncId }
        val changes = old.changes.associateByTo(LinkedHashMap()) { it.item.id }
        val matched = HashSet<Long>()

        /** Adds to a change that was not tapped yet, so that it still tells the oldest situation. */
        fun changed(id: Long, before: CalendarItem, item: CalendarItem) {
            val open = changes.remove(id)?.takeIf { !it.seen }
            if (open?.kind == ChangeKind.NEW) {
                changes[item.id] = open.copy(item = item, at = now)
                return
            }
            val oldest = open?.before ?: before
            if (!oldest.sameContent(item)) changes[item.id] = CalendarChange(ChangeKind.CHANGED, item, oldest, now)
        }

        fun cancelled(id: Long, item: CalendarItem) {
            val open = changes.remove(id)
            // Added and cancelled again before anyone looked: nothing to tell.
            if (open?.kind == ChangeKind.NEW && !open.seen) return
            changes[item.id] = CalendarChange(ChangeKind.CANCELLED, item, null, now)
        }

        for (item in items) {
            val prev = item.syncId?.let { oldBySync[item.calendarId to it] }
                ?: oldById[item.id]?.takeIf { it.calendarId == item.calendarId && (it.syncId == null || item.syncId == null) }
            if (prev != null) {
                matched += prev.id
                when {
                    item.cancelled && prev.cancelled -> {}
                    item.cancelled -> cancelled(prev.id, prev.copy(id = item.id))
                    prev.cancelled -> changes.remove(prev.id)
                    !prev.sameContent(item) -> changed(prev.id, prev, item)
                    // Same event, but its id or colour may differ.
                    else -> changes[prev.id]?.let {
                        if (item.id != prev.id) changes.remove(prev.id)
                        changes[item.id] = it.copy(item = item)
                    }
                }
                continue
            }
            if (settling(item.calendarId)) continue
            val removed = item.syncId?.let { sync ->
                changes.values.find { it.kind == ChangeKind.CANCELLED && it.item.syncId == sync && it.item.calendarId == item.calendarId }
            }
            when {
                removed != null && !item.cancelled -> { // it came back
                    changes.remove(removed.item.id)
                    changed(item.id, removed.item, item)
                }
                item.originalId != null -> { // one day of a repeating event became different
                    val series = oldById[item.originalId] ?: continue
                    val planned = series.copy(
                        id = item.id, syncId = item.syncId, repeat = null, originalId = item.originalId,
                        start = item.originalStart, end = item.originalStart + (series.end - series.start),
                        last = item.originalStart + (series.end - series.start),
                    )
                    if (item.cancelled) cancelled(item.id, planned) else changed(item.id, planned, item)
                }
                !item.cancelled -> changes[item.id] = CalendarChange(ChangeKind.NEW, item, null, now)
            }
        }

        // Not there any more, and not because its day has passed.
        val missing = old.items.filter { it.id !in matched && it.calendarId in known && !it.isOver(today, zone) }
        val filled = items.mapTo(HashSet()) { it.calendarId }
        val kept = mutableListOf<CalendarItem>()
        missing.groupBy { it.calendarId }.forEach { (calendar, gone) ->
            if (gone.size >= 3 && calendar !in filled) {
                // The whole calendar is empty: the phone is downloading it again.
                kept += gone
            } else {
                val goneIds = gone.mapTo(HashSet()) { it.id }
                gone.forEach { item ->
                    if (item.cancelled) return@forEach
                    // A single day goes together with its repeating event.
                    if (item.originalId in goneIds) changes.remove(item.id) else cancelled(item.id, item)
                }
            }
        }

        val current = changes.values.filter { c ->
            c.item.calendarId in known && now - c.at < (if (c.seen) KEEP_SEEN else KEEP_UNSEEN) &&
                !(c.item.isOver(today, zone) && c.before?.isOver(today, zone) != false)
        }
        return CalendarState(known, items.filter { !it.isOver(today, zone) } + kept, current)
    }

    private fun file(ctx: Context) = AtomicFile(File(ctx.noBackupFilesDir, "calendar_changes.json"))

    private fun load(ctx: Context): CalendarState? =
        runCatching { json.decodeFromString<CalendarState>(file(ctx).readFully().decodeToString()) }.getOrNull()

    private fun save(ctx: Context, state: CalendarState) {
        if (state == _state.value) return
        _state.value = state
        val file = file(ctx)
        val out = runCatching { file.startWrite() }.getOrNull() ?: return
        runCatching { out.write(json.encodeToString(state).encodeToByteArray()) }
            .onSuccess { file.finishWrite(out) }
            .onFailure { file.failWrite(out) }
    }
}
