package com.robertosclee.seniorlauncher.background

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.robertosclee.seniorlauncher.BuildConfig
import com.robertosclee.seniorlauncher.config.HttpTarget
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.config.LauncherConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalTime
import kotlin.math.roundToInt

/** Volume, Wi-Fi and status-report logic shared by the background service and the hourly job. */
object Maintenance {

    private const val TAG = "Maintenance"
    private const val PREFS = "status"
    private val postLock = Mutex()

    // ------------------------------------------------------------------ volume

    fun isNight(config: LauncherConfig, now: LocalTime = LocalTime.now()): Boolean {
        val wake = parseTime(config.wakeTime) ?: LocalTime.of(7, 30)
        val sleep = parseTime(config.sleepTime) ?: LocalTime.of(22, 30)
        return if (sleep > wake) (now >= sleep || now < wake) else (now >= sleep && now < wake)
    }

    fun parseTime(s: String): LocalTime? = runCatching { LocalTime.parse(s.trim().padStart(5, '0')) }.getOrNull()

    /** Milliseconds until the next wake or sleep moment, so the volume switches right on time. */
    fun millisToNextVolumeChange(config: LauncherConfig): Long {
        val now = LocalTime.now()
        val times = listOfNotNull(parseTime(config.wakeTime), parseTime(config.sleepTime))
        val secs = times.map {
            var d = it.toSecondOfDay() - now.toSecondOfDay()
            if (d <= 0) d += 24 * 3600
            d
        }.minOrNull() ?: 3600
        return secs * 1000L + 1000
    }

    /** Returns a short problem description, or null when everything was set. */
    fun applyVolume(ctx: Context, config: LauncherConfig, force: Boolean = false): String? {
        if (!config.autoVolume && !force) return null
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val problems = mutableListOf<String>()
        val ringPercent = if (isNight(config)) config.nightVolumePercent else config.volumePercent

        // Do Not Disturb blocks ring volume changes unless we have DND access.
        if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
            if (nm.isNotificationPolicyAccessGranted) {
                runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
            } else {
                problems += "do-not-disturb is on"
            }
        }
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            runCatching { am.ringerMode = AudioManager.RINGER_MODE_NORMAL }
                .onFailure { problems += "ringer mode: ${it.javaClass.simpleName}" }
        }
        val targets = mapOf(
            AudioManager.STREAM_RING to ringPercent,
            AudioManager.STREAM_NOTIFICATION to ringPercent,
            AudioManager.STREAM_MUSIC to config.volumePercent,
            AudioManager.STREAM_VOICE_CALL to config.volumePercent,
        )
        val changed = mutableListOf<Int>()
        for ((stream, percent) in targets) {
            val max = am.getStreamMaxVolume(stream)
            val target = (max * percent.coerceIn(0, 100) / 100.0).roundToInt().coerceAtLeast(1)
            val before = am.getStreamVolume(stream)
            runCatching { am.setStreamVolume(stream, target, 0) }
                .onFailure { problems += "stream $stream: ${it.javaClass.simpleName}" }
            if (before != target && am.getStreamVolume(stream) == target) changed += stream
        }
        if (AudioManager.STREAM_RING in changed) EventLog.add(ctx, LogKind.VOLUME, "Ring volume set to $ringPercent%")
        else if (changed.isNotEmpty()) EventLog.add(ctx, LogKind.VOLUME, "Volume set to ${config.volumePercent}%")
        val ringNow = am.getStreamVolume(AudioManager.STREAM_RING)
        val ringWanted = (am.getStreamMaxVolume(AudioManager.STREAM_RING) * ringPercent / 100.0).roundToInt().coerceAtLeast(1)
        if (ringNow != ringWanted) problems += "ring volume is $ringNow, wanted $ringWanted"
        return problems.takeIf { it.isNotEmpty() }?.joinToString("; ")?.also { Log.w(TAG, it) }
    }

    // ------------------------------------------------------------------ wifi

    fun isAirplaneMode(ctx: Context): Boolean =
        Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0

    /** Switches Wi-Fi on unless airplane mode is on. Works because targetSdk is 28. */
    @Suppress("DEPRECATION")
    fun ensureWifiOn(ctx: Context, force: Boolean = false): String? {
        val auto = runCatching { (ctx.applicationContext as SeniorLauncherApp).configRepository.config.value.autoWifi }.getOrDefault(true)
        if (!auto && !force) return null
        if (isAirplaneMode(ctx)) return null
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (wm.isWifiEnabled || wm.wifiState == WifiManager.WIFI_STATE_ENABLING) return null
        val ok = runCatching { wm.setWifiEnabled(true) }.getOrDefault(false)
        EventLog.add(ctx, if (ok) LogKind.WIFI else LogKind.PROBLEM, if (ok) "Wi-Fi switched on" else "Could not switch Wi-Fi on")
        return if (ok) null else "could not switch Wi-Fi on"
    }

    // ------------------------------------------------------------------ status report

    fun lastPostMillis(ctx: Context): Long =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("last_post", 0L)

    /**
     * Builds and POSTs the status JSON. Serialised with a lock so the service and the hourly
     * job never post twice at the same moment. Returns true on HTTP 2xx.
     */
    suspend fun postStatus(
        ctx: Context,
        config: LauncherConfig,
        reason: String,
        location: Location?,
        moving: Boolean,
        problems: List<String>,
        extra: Map<String, String> = emptyMap(),
    ): Boolean = postLock.withLock {
        val target = config.heartbeat?.takeIf { it.url.isNotBlank() } ?: return@withLock false
        val body = buildStatus(ctx, config, reason, location, moving, problems, extra)
        val ok = runCatching { send(target, body) }
            .onFailure { Log.w(TAG, "POST failed", it) }
            .getOrDefault(false)
        if (ok) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("last_post", System.currentTimeMillis()).apply()
        }
        LastRun.save(ctx, (if (ok) "POST OK" else "POST failed") + " ($reason)" +
            if (problems.isEmpty()) "" else " – ${problems.joinToString()}")
        EventLog.add(ctx, if (ok) LogKind.REPORT else LogKind.PROBLEM, (if (ok) "Status report sent" else "Status report failed") + " ($reason)")
        ok
    }

    private fun buildStatus(
        ctx: Context,
        config: LauncherConfig,
        reason: String,
        location: Location?,
        moving: Boolean,
        problems: List<String>,
        extra: Map<String, String>,
    ): String {
        val battery = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

        return buildJsonObject {
            put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("app_version", BuildConfig.VERSION_NAME)
            put("time", Instant.now().toString())
            put("reason", reason)
            put("battery_percent", if (level >= 0) level * 100 / scale else -1)
            put("charging", plugged)
            put("ring_volume_percent", am.getStreamVolume(AudioManager.STREAM_RING) * 100 /
                am.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1))
            put("ringer_mode", when (am.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> "silent"
                AudioManager.RINGER_MODE_VIBRATE -> "vibrate"
                else -> "normal"
            })
            put("night_mode", isNight(config))
            put("wifi_enabled", wm.isWifiEnabled)
            put("airplane_mode", isAirplaneMode(ctx))
            put("network", currentNetwork(ctx))
            put("moving", moving)
            if (location != null) {
                put("latitude", location.latitude)
                put("longitude", location.longitude)
                put("accuracy_m", location.accuracy)
                put("location_time", Instant.ofEpochMilli(location.time).toString())
            }
            put("device_owner", DeviceOwner.isOwner(ctx))
            put("last_seen", LastSeen.get(ctx)?.toString())
            putJsonArray("problems") { problems.forEach { add(JsonPrimitive(it)) } }
            extra.forEach { (k, v) -> put(k, v) }
        }.toString()
    }

    private fun currentNetwork(ctx: Context): String {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "none"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
            else -> "other"
        }
    }

    /** GET with the target's headers. Returns the body on HTTP 2xx, else null. */
    suspend fun httpGet(target: HttpTarget): String? = withContext(Dispatchers.IO) {
        val conn = URL(target.url.trim()).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/json, text/plain")
            target.headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val code = conn.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "GET ${target.url} returned HTTP $code")
                null
            } else {
                conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            }
        } catch (e: Exception) {
            Log.w(TAG, "GET ${target.url} failed", e)
            null
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun send(target: HttpTarget, body: String): Boolean = withContext(Dispatchers.IO) {
        val conn = URL(target.url.trim()).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            target.headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) Log.w(TAG, "POST returned HTTP $code")
            code in 200..299
        } finally {
            conn.disconnect()
        }
    }
}
