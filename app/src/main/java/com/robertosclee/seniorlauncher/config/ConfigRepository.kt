package com.robertosclee.seniorlauncher.config

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File

/** How the settings are written and read. */
internal val ConfigJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Keeps the whole launcher configuration in one JSON file (filesDir/config.json).
 * Writes go through a temp file so a crash can never leave a half-written config.
 */
class ConfigRepository(context: Context) {

    private val file = File(context.filesDir, "config.json")

    private val _config = MutableStateFlow(load())
    val config: StateFlow<LauncherConfig> = _config.asStateFlow()

    private fun load(): LauncherConfig = try {
        if (file.exists()) ConfigJson.decodeFromString(LauncherConfig.serializer(), file.readText()).migrated()
        else LauncherConfig()
    } catch (e: Exception) {
        Log.e(TAG, "Config unreadable, using defaults", e)
        LauncherConfig()
    }

    @Synchronized
    fun update(transform: (LauncherConfig) -> LauncherConfig) {
        val next = transform(_config.value)
        val tmp = File(file.parentFile, "config.json.tmp")
        tmp.writeText(ConfigJson.encodeToString(LauncherConfig.serializer(), next))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
        _config.value = next
    }

    fun exportJson(): String = ConfigJson.encodeToString(LauncherConfig.serializer(), _config.value)

    private fun decode(text: String): LauncherConfig {
        require(HIDDEN_SECRET !in text) { "The PIN and keys are hidden in this text; use Copy settings" }
        return ConfigJson.decodeFromString(LauncherConfig.serializer(), cleanJsonText(text))
    }

    /** Like [exportJson], for a file that is kept outside the phone; see [withoutSecrets]. */
    fun exportWithoutSecrets(): String =
        ConfigJson.encodeToString(LauncherConfig.serializer(), _config.value.withoutSecrets())

    /** Parses a settings JSON, or returns null when it is not valid. */
    fun parse(text: String): LauncherConfig? = try {
        decode(text).migrated()
    } catch (e: Exception) {
        Log.w(TAG, "Not a valid config", e)
        null
    }

    /** Why [text] is not a valid settings file, or null when it is valid. */
    fun parseError(text: String): String? = try {
        decode(text)
        null
    } catch (e: Exception) {
        e.message?.lineSequence()?.firstOrNull { it.isNotBlank() } ?: e.javaClass.simpleName
    }

    /** Returns false when the text is not a valid config. */
    fun importJson(text: String): Boolean = try {
        val parsed = decode(text).migrated()
        update { parsed.keepKeysOf(it) }
        true
    } catch (e: Exception) {
        Log.w(TAG, "Import failed", e)
        false
    }

    companion object {
        private const val TAG = "ConfigRepository"
    }
}
