package com.robertosclee.seniorlauncher.background

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** What kind of background work an entry is about (decides its icon). */
@Serializable
enum class LogKind { UPDATE, WEATHER, REPORT, COMMAND, SETTINGS, REMINDER, VOLUME, WIFI, CALL, PROBLEM }

@Serializable
data class LogEntry(val time: Long, val kind: LogKind, val text: String)

/**
 * Short history of what the launcher did in the background (update checks, weather, status
 * reports, commands, ...), newest first. Kept in a small file so it survives restarts.
 */
object EventLog {
    private const val FILE = "event_log.json"
    private const val MAX = 300
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow<List<LogEntry>>(emptyList())
    @Volatile private var loaded = false

    fun entries(ctx: Context): StateFlow<List<LogEntry>> {
        load(ctx)
        return state
    }

    fun add(ctx: Context, kind: LogKind, text: String) {
        val app = ctx.applicationContext
        synchronized(this) {
            load(app)
            state.value = (listOf(LogEntry(System.currentTimeMillis(), kind, text)) + state.value).take(MAX)
            runCatching {
                File(app.filesDir, FILE).writeText(json.encodeToString(ListSerializer(LogEntry.serializer()), state.value))
            }
        }
    }

    private fun load(ctx: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            state.value = runCatching {
                val f = File(ctx.applicationContext.filesDir, FILE)
                if (f.exists()) json.decodeFromString(ListSerializer(LogEntry.serializer()), f.readText()) else emptyList()
            }.getOrDefault(emptyList())
            loaded = true
        }
    }
}
