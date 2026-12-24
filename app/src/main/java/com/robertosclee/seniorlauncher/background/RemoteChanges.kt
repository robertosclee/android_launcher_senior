package com.robertosclee.seniorlauncher.background

import android.content.Context
import com.robertosclee.seniorlauncher.config.SettingChange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** One download of the remote settings that changed something. */
@Serializable
data class RemoteUpdate(val time: Long, val changes: List<SettingChange>)

/** What the remote settings changed on this phone and when, newest first. Survives restarts. */
object RemoteChanges {
    private const val FILE = "remote_changes.json"
    private const val MAX = 100
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(RemoteUpdate.serializer())
    private val state = MutableStateFlow<List<RemoteUpdate>>(emptyList())
    private var loaded = false

    fun entries(ctx: Context): StateFlow<List<RemoteUpdate>> {
        load(ctx)
        return state
    }

    @Synchronized
    fun add(ctx: Context, changes: List<SettingChange>) {
        load(ctx)
        state.value = (listOf(RemoteUpdate(System.currentTimeMillis(), changes)) + state.value).take(MAX)
        runCatching { file(ctx).writeText(json.encodeToString(serializer, state.value)) }
    }

    @Synchronized
    private fun load(ctx: Context) {
        if (loaded) return
        state.value = runCatching { json.decodeFromString(serializer, file(ctx).readText()) }.getOrDefault(emptyList())
        loaded = true
    }

    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, FILE)
}
