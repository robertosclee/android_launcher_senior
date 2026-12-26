package com.robertosclee.seniorlauncher.ui

import android.content.Context
import android.database.ContentObserver
import android.provider.CalendarContract
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.robertosclee.seniorlauncher.calendar.CalendarInfo
import com.robertosclee.seniorlauncher.calendar.CalendarSource
import com.robertosclee.seniorlauncher.calendar.CalendarSync
import com.robertosclee.seniorlauncher.calendar.SyncResult
import com.robertosclee.seniorlauncher.i18n.CalendarStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A Refresh button for the calendars: what it is doing, and how the last time went. */
class CalendarRefresh(private val context: Context, private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set

    /** Goes up after every refresh; a key to read the calendars again. */
    var count by mutableIntStateOf(0)
        private set
    private var result by mutableStateOf<SyncResult?>(null)
    private var at = 0L

    fun start() {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val done = CalendarSync.sync(context)
                at = System.currentTimeMillis()
                result = done
                count++
            } finally {
                busy = false
            }
        }
    }

    /** One line for under the button, or null before the first refresh. */
    @Composable
    fun message(strings: Strings): String? {
        val texts = CalendarStrings.of(strings.locale)
        if (busy) return texts.refreshing
        val time = formatTime(at, timePattern(LocalUse24Hour.current, strings.locale), strings.locale)
        return when (result) {
            null -> null
            SyncResult.DONE -> texts.refreshed.format(time)
            SyncResult.ASKED -> texts.refreshAsked.format(time)
            SyncResult.BUSY -> texts.refreshBusy
            SyncResult.OFFLINE -> texts.refreshOffline
        }
    }
}

@Composable
fun rememberCalendarRefresh(): CalendarRefresh {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    return remember { CalendarRefresh(context, scope) }
}

/** Turns around while [busy]. */
@Composable
fun RefreshIcon(busy: Boolean, size: Dp, tint: Color) {
    val angle = if (busy) {
        rememberInfiniteTransition(label = "refresh")
            .animateFloat(0f, 360f, infiniteRepeatable(tween(1_000, easing = LinearEasing)), label = "angle").value
    } else 0f
    Icon(Icons.Filled.Refresh, null, tint = tint, modifier = Modifier.size(size).graphicsLayer { rotationZ = angle })
}

/** The calendars on the phone, read again when one is added or removed and when [key] changes. Null = not read yet. */
@Composable
fun rememberCalendars(key: Any?): State<List<CalendarInfo>?> {
    val context = LocalContext.current
    return produceState<List<CalendarInfo>?>(null, key) {
        val edited = Channel<Unit>(Channel.CONFLATED)
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                edited.trySend(Unit)
            }
        }
        val observing = CalendarSource.hasPermission(context) && runCatching {
            context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        }.isSuccess
        try {
            while (true) {
                value = withContext(Dispatchers.IO) {
                    runCatching { CalendarSource.calendars(context) }.getOrDefault(value ?: emptyList())
                }
                delay(1_000L) // a sync reports many edits in a row
                edited.receive()
            }
        } finally {
            if (observing) context.contentResolver.unregisterContentObserver(observer)
        }
    }
}
