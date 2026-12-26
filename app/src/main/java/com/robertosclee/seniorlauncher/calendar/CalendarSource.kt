package com.robertosclee.seniorlauncher.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class CalendarInfo(val id: Long, val name: String, val account: String, val color: Int)

data class CalendarEvent(
    /** Id of the event; all days of a repeating event share it. */
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val color: Int,
    val location: String?,
    val description: String?,
    /** The local day the event starts on. */
    val day: LocalDate,
)

/** Reads the phone's calendars (Google, Samsung, ...) through the calendar provider. */
object CalendarSource {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun calendars(context: Context): List<CalendarInfo> {
        if (!hasPermission(context)) return emptyList()
        val out = mutableListOf<CalendarInfo>()
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CalendarContract.Calendars.ACCOUNT_NAME,
                CalendarContract.Calendars.CALENDAR_COLOR,
            ),
            null, null,
            "${CalendarContract.Calendars.ACCOUNT_NAME}, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME}",
        )?.use { c ->
            while (c.moveToNext()) {
                out += CalendarInfo(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getInt(3))
            }
        }
        return out
    }

    /**
     * Events from the start of today for [days] days, sorted by day, all-day events first,
     * then by start time. Events that started on an earlier day and are still running today
     * are listed under today.
     */
    fun events(context: Context, days: Int, hidden: Collection<Long>): List<CalendarEvent> {
        if (!hasPermission(context)) return emptyList()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = today.plusDays(days.coerceAtLeast(1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, start)
            ContentUris.appendId(it, end)
        }.build()
        val out = mutableListOf<CalendarEvent>()
        context.contentResolver.query(
            uri,
            arrayOf(
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.DISPLAY_COLOR,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.DESCRIPTION,
            ),
            "${CalendarContract.Instances.VISIBLE} = 1",
            null,
            "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                if (c.getLong(6) in hidden) continue
                val allDay = c.getInt(3) == 1
                val begin = c.getLong(1)
                // All-day events are stored as UTC midnight; read their date in UTC.
                val beginDay = Instant.ofEpochMilli(begin).atZone(if (allDay) ZoneOffset.UTC else zone).toLocalDate()
                out += CalendarEvent(
                    id = c.getLong(7),
                    title = c.getString(0)?.takeIf { it.isNotBlank() } ?: "–",
                    begin = begin,
                    end = c.getLong(2),
                    allDay = allDay,
                    color = c.getInt(4),
                    location = c.getString(5)?.takeIf { it.isNotBlank() },
                    description = plainText(c.getString(8)),
                    day = if (beginDay.isBefore(today)) today else beginDay,
                )
            }
        }
        return out.sortedWith(compareBy({ it.day }, { !it.allDay }, { it.begin }))
    }

    /** The calendars that the phone keeps up to date, or null when they can't be read. */
    fun syncedCalendars(context: Context): Set<Long>? {
        if (!hasPermission(context)) return null
        return context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID),
            "${CalendarContract.Calendars.SYNC_EVENTS} = 1 OR ${CalendarContract.Calendars.ACCOUNT_TYPE} = ?",
            arrayOf(CalendarContract.ACCOUNT_TYPE_LOCAL),
            null,
        )?.use { c -> buildSet { while (c.moveToNext()) add(c.getLong(0)) } }
    }

    /** All events that are not over at [from], also far ahead, or null when they can't be read. */
    fun items(context: Context, from: Long): List<CalendarItem>? =
        queryItems(context, "(${CalendarContract.Events.LAST_DATE} IS NULL OR ${CalendarContract.Events.LAST_DATE} >= $from)")

    fun itemsById(context: Context, ids: List<Long>): List<CalendarItem>? =
        ids.chunked(500).flatMap { queryItems(context, "${CalendarContract.Events._ID} IN (${it.joinToString(",")})") ?: return null }

    private fun queryItems(context: Context, where: String): List<CalendarItem>? = context.contentResolver.query(
        CalendarContract.Events.CONTENT_URI,
        arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events._SYNC_ID,
            CalendarContract.Events.CALENDAR_ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND,
            CalendarContract.Events.DURATION,
            CalendarContract.Events.ALL_DAY,
            CalendarContract.Events.EVENT_LOCATION,
            CalendarContract.Events.DESCRIPTION,
            CalendarContract.Events.RRULE,
            CalendarContract.Events.ORIGINAL_ID,
            CalendarContract.Events.ORIGINAL_INSTANCE_TIME,
            CalendarContract.Events.STATUS,
            CalendarContract.Events.LAST_DATE,
            CalendarContract.Events.DISPLAY_COLOR,
            CalendarContract.Events.VISIBLE,
        ),
        "${CalendarContract.Events.DELETED} = 0 AND $where",
        null,
        null,
    )?.use { c ->
        buildList {
            while (c.moveToNext()) {
                val start = c.getLong(4)
                val end = if (c.isNull(5)) start + durationMillis(c.getString(6)) else c.getLong(5)
                val repeat = c.getString(10)?.takeIf { it.isNotBlank() }
                val originalId = if (c.isNull(11)) null else c.getLong(11)
                val cancelled = !c.isNull(13) && c.getInt(13) == CalendarContract.Events.STATUS_CANCELED
                if (cancelled && originalId == null) continue
                add(
                    CalendarItem(
                        id = c.getLong(0),
                        syncId = c.getString(1),
                        calendarId = c.getLong(2),
                        title = c.getString(3).orEmpty().trim(),
                        start = start,
                        end = end,
                        allDay = c.getInt(7) == 1,
                        location = c.getString(8).orEmpty().trim(),
                        description = c.getString(9).orEmpty().trim(),
                        repeat = repeat,
                        originalId = originalId,
                        originalStart = c.getLong(12),
                        cancelled = cancelled,
                        last = if (!c.isNull(14)) c.getLong(14) else if (repeat == null) end else null,
                        color = c.getInt(15),
                        visible = c.getInt(16) == 1,
                    ),
                )
            }
        }
    }

    /** Length of a repeating event, such as P3600S, PT1H30M or P1D. */
    internal fun durationMillis(text: String?): Long =
        Regex("(\\d+)([WDHMS])").findAll(text.orEmpty()).sumOf { m ->
            m.groupValues[1].toLong() * when (m.groupValues[2]) {
                "W" -> 7 * 86_400_000L
                "D" -> 86_400_000L
                "H" -> 3_600_000L
                "M" -> 60_000L
                else -> 1_000L
            }
        }

    /** A description without the HTML that Google Calendar puts in it; null when nothing is left. */
    fun plainText(description: String?): String? {
        val text = description?.trim().orEmpty()
        val plain = if (!Regex("</?[a-zA-Z][^>]*>|&#?\\w+;").containsMatchIn(text)) text else {
            val html = if (Regex("<(br|p|div|li)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) text else text.replace("\n", "<br>")
            HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
        }
        return plain.takeIf { it.isNotBlank() }
    }
}
