package com.robertosclee.seniorlauncher.background

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.keepChosenOf
import com.robertosclee.seniorlauncher.config.keepKeysOf
import com.robertosclee.seniorlauncher.config.settingChanges
import com.robertosclee.seniorlauncher.ui.AlertActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime

private fun Context.app() = applicationContext as SeniorLauncherApp
private fun Context.cfg() = app().configRepository.config.value

/** One-off events (SOS, reminder confirmed, low battery, ...) sent with the status report. */
object Events {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun send(ctx: Context, event: String, extra: Map<String, String> = emptyMap(), retries: Int = 2) {
        val app = ctx.app()
        scope.launch { deliver(app, event, extra, retries) }
    }

    /** Like [send], but waits for the outcome. */
    suspend fun deliver(ctx: Context, event: String, extra: Map<String, String> = emptyMap(), retries: Int = 2): Boolean {
        val app = ctx.app()
        repeat(retries + 1) { attempt ->
            val ok = Maintenance.postStatus(
                app, app.configRepository.config.value, event, GuardianService.lastLocation,
                GuardianService.movingNow, emptyList(), extra + ("event" to event),
            )
            if (ok) return true
            if (attempt < retries) delay(30_000)
        }
        return false
    }
}

/**
 * Polls the "commands" URL. Accepted answers:
 *  - a Home Assistant entity state (GET /api/states/input_text.xxx): {"state": "ring", "last_changed": "..."}
 *  - {"command": "message", "text": "Dinner at 6", "id": "42"}
 *  - plain text: "ring"
 * Commands: ring, stop, message:<text>, volume, report, reload_config. Anything else is ignored.
 * Each command runs once (remembered by id / last_changed); commands older than 15 minutes are skipped.
 */
object RemoteCommands {
    private const val TAG = "RemoteCommands"
    private const val PREFS = "remote"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Command(val name: String, val text: String?, val id: String, val at: Instant?)

    fun parse(body: String): Command? {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return null
        val obj = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
        val (raw, id, at, textField) = if (obj != null) {
            fun f(k: String) = runCatching { obj[k]?.jsonPrimitive?.contentOrNull }.getOrNull()
            val raw = f("command") ?: f("state") ?: return null
            val changed = f("last_changed") ?: f("last_updated") ?: f("time")
            val at = changed?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
            Quad(raw, f("id") ?: changed ?: raw, at, f("text") ?: f("message"))
        } else {
            Quad(trimmed, trimmed, null, null)
        }
        val name = raw.substringBefore(':').trim().lowercase()
        val text = textField ?: raw.substringAfter(':', "").trim().takeIf { it.isNotEmpty() }
        return Command(name, text, id, at)
    }

    private data class Quad(val a: String, val b: String, val c: Instant?, val d: String?)

    suspend fun poll(ctx: Context) {
        val target = ctx.cfg().commands?.takeIf { it.url.isNotBlank() } ?: return
        val body = Maintenance.httpGet(target) ?: return
        val cmd = parse(body) ?: return
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("last_command_id", null) == cmd.id) return
        prefs.edit().putString("last_command_id", cmd.id).apply()
        if (cmd.at != null && cmd.at.isBefore(Instant.now().minusSeconds(15 * 60))) return
        run(ctx, cmd)
    }

    fun run(ctx: Context, cmd: Command) {
        Log.i(TAG, "Command ${cmd.name}")
        EventLog.add(ctx, LogKind.COMMAND, "Command received: ${cmd.name}" + (cmd.text?.let { " ($it)" } ?: ""))
        when (cmd.name) {
            "ring", "find" -> AlertActivity.show(ctx, AlertActivity.Kind.RING, cmd.text, cmd.id)
            "message", "msg", "say" -> AlertActivity.show(ctx, AlertActivity.Kind.MESSAGE, cmd.text ?: "", cmd.id)
            "stop" -> AlertActivity.stopAll()
            "volume" -> Maintenance.applyVolume(ctx, ctx.cfg(), force = true)
            "report" -> Events.send(ctx, "report_requested", retries = 0)
            "reload_config", "reload" -> CoroutineScope(Dispatchers.IO).launch { RemoteConfigSync.fetch(ctx) }
            "update" -> CoroutineScope(Dispatchers.IO).launch { Updater.check(ctx) }
            else -> return // "idle", "none", "", unknown: do nothing
        }
        if (cmd.name != "report") Events.send(ctx, "command_received", mapOf("command" to cmd.name), retries = 0)
    }
}

/** Downloads the settings JSON from the "remote settings" URL and applies it when it changed. */
object RemoteConfigSync {
    private const val PREFS = "remote"
    private const val UNCHANGED = "OK, unchanged"

    /** Returns a short result text for the settings screen. */
    suspend fun fetch(ctx: Context): String {
        val repo = ctx.app().configRepository
        val before = repo.config.value
        if (!before.remoteConfigEnabled) return skipped(ctx)
        val target = before.remoteConfig?.takeIf { it.url.isNotBlank() } ?: return "no URL"
        val body = Maintenance.httpGet(target) ?: return save(ctx, "download failed")
        val remote = repo.parse(body) ?: return save(ctx, "not a valid settings JSON")
        // Settings may have changed on the phone during the download, including this switch.
        val local = repo.config.value
        if (!local.remoteConfigEnabled) return skipped(ctx)
        val merged = merge(local, remote)
        if (merged == local) return save(ctx, UNCHANGED)
        repo.update { merged }
        val changes = settingChanges(local, merged)
        RemoteChanges.add(ctx, changes)
        return save(ctx, "OK, updated: " + changes.joinToString { it.key })
    }

    /**
     * Things that only make sense on this phone (or are secrets) are kept when the remote file leaves them out,
     * and what was chosen in Settings is always kept.
     */
    private fun merge(local: LauncherConfig, remote: LauncherConfig) = remote.copy(
        remoteConfig = remote.remoteConfig ?: local.remoteConfig,
        commands = remote.commands ?: local.commands,
        heartbeat = remote.heartbeat ?: local.heartbeat,
        contactPhotoRepo = remote.contactPhotoRepo ?: local.contactPhotoRepo,
        photoFolders = remote.photoFolders.ifEmpty { local.photoFolders },
        photoAlbums = remote.photoAlbums.ifEmpty { local.photoAlbums },
    ).keepKeysOf(local).keepChosenOf(local)

    private fun skipped(ctx: Context): String {
        EventLog.add(ctx, LogKind.SETTINGS, "Remote settings: skipped, switched off")
        return "switched off"
    }

    private fun save(ctx: Context, text: String): String {
        val line = "${Instant.now()} $text"
        // Every hour "nothing changed" would only hide what matters in the log.
        if (text != UNCHANGED) EventLog.add(ctx, if (text.startsWith("OK")) LogKind.SETTINGS else LogKind.PROBLEM, "Remote settings: $text")
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("last_config", line).apply()
        return line
    }

    fun lastResult(ctx: Context): String? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("last_config", null)
}

/** Fires reminders at their time (checked by the service every 20 s). */
object ReminderClock {
    private const val PREFS = "reminders"

    fun check(ctx: Context) {
        val config = ctx.cfg()
        if (config.reminders.isEmpty()) return
        val now = LocalTime.now()
        val today = LocalDate.now()
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for (r in config.reminders) {
            if (!r.enabled) continue
            if (r.days.isNotEmpty() && today.dayOfWeek.value !in r.days) continue
            val at = Maintenance.parseTime(r.time) ?: continue
            // Fire within 10 minutes after the time (so a short service restart does not lose it).
            val diff = now.toSecondOfDay() - at.toSecondOfDay()
            if (diff !in 0..600) continue
            val key = "fired_${r.id}"
            if (prefs.getString(key, null) == today.toString()) continue
            prefs.edit().putString(key, today.toString()).apply()
            AlertActivity.show(ctx, AlertActivity.Kind.REMINDER, r.text, r.id)
            EventLog.add(ctx, LogKind.REMINDER, "Reminder shown: ${r.text}")
            Events.send(ctx, "reminder_shown", mapOf("reminder" to r.text, "reminder_time" to r.time), retries = 0)
        }
    }
}

/** Sends one "low_battery" event each time the battery drops below the limit. */
object BatteryWatch {
    private var alerted = false

    fun level(ctx: Context): Pair<Int, Boolean> {
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (b?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        return (if (level >= 0) level * 100 / scale else -1) to plugged
    }

    fun check(ctx: Context) {
        val limit = ctx.cfg().lowBatteryPercent
        if (limit <= 0) return
        val (percent, charging) = level(ctx)
        if (percent < 0) return
        if (!alerted && !charging && percent <= limit) {
            alerted = true
            Events.send(ctx, "low_battery", mapOf("battery" to percent.toString()))
        } else if (charging || percent > limit + 5) {
            alerted = false
        }
    }
}
