package com.robertosclee.seniorlauncher.background

import com.robertosclee.seniorlauncher.UserAgent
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
import com.robertosclee.seniorlauncher.config.requestHeaders
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.config.LauncherConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

    /**
     * Returns a short problem description, or null when everything was set. Does nothing while the sound is
     * switched off with the "Sound off" button or Do Not Disturb is on; [force] ends both.
     */
    fun applyVolume(ctx: Context, config: LauncherConfig, force: Boolean = false): String? {
        if (force) SoundOff.end(ctx) else if (SoundOff.isActive(ctx, config) || DoNotDisturb.isOn(ctx)) return null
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

    /** Switches Wi-Fi on unless airplane mode is on. Android 10+ leaves that to the helper app or the device owner. */
    @Suppress("DEPRECATION")
    fun ensureWifiOn(ctx: Context, force: Boolean = false): String? {
        val auto = runCatching { (ctx.applicationContext as SeniorLauncherApp).configRepository.config.value.autoWifi }.getOrDefault(true)
        if (!auto && !force) return null
        if (isAirplaneMode(ctx)) return null
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (wm.isWifiEnabled || wm.wifiState == WifiManager.WIFI_STATE_ENABLING) return null
        val ok = runCatching { wm.setWifiEnabled(true) }.getOrDefault(false) || WifiHelper.switchOn(ctx)
        EventLog.add(ctx, if (ok) LogKind.WIFI else LogKind.PROBLEM, if (ok) "Wi-Fi switched on" else "Could not switch Wi-Fi on")
        return if (ok) null else "could not switch Wi-Fi on"
    }

    // ------------------------------------------------------------------ status report

    /** When something last arrived at the status-report address. */
    fun lastPostMillis(ctx: Context): Long =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("last_post", 0L)

    internal fun savePosted(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("last_post", System.currentTimeMillis()).apply()
    }

    /**
     * Builds and POSTs the status JSON for an event; the regular reports come from [LocationTracker].
     * Serialised with a lock so events go out one by one. Returns true on HTTP 2xx.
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
        val target = config.reportTarget() ?: return@withLock false
        val request = statusRequest(ctx, config, target, reason, location, moving, problems, extra)
        val ok = runCatching { send(target, request, trustAnyCertificate = config.trackTrustAnyCertificate) }
            .onFailure { Log.w(TAG, "POST failed", it) }
            .getOrDefault(false)
        if (ok) savePosted(ctx)
        EventLog.add(ctx, if (ok) LogKind.REPORT else LogKind.PROBLEM, (if (ok) "Status report sent" else "Status report failed") + " ($reason)")
        ok
    }

    /** Body and content type of one status POST. */
    class StatusRequest(val contentType: String, val body: String)

    /**
     * The full JSON report, or, when the target has a [HttpTarget.body] template, that template
     * with its placeholders filled in. Placeholders: every field of the JSON report as %name
     * (%battery_percent, %reason, %charging, %network, ...) plus Tasker-style names:
     * %gl_latitude, %gl_longitude, %gl_coordinates_accuracy, %gl_altitude, %gl_speed, %BATT,
     * %event. A template starting with { or [ is sent as JSON (values inserted as they are);
     * anything else as a form (values URL-encoded). Unknown location = empty value.
     */
    fun statusRequest(
        ctx: Context,
        config: LauncherConfig,
        target: HttpTarget,
        reason: String,
        location: Location?,
        moving: Boolean,
        problems: List<String>,
        extra: Map<String, String>,
    ): StatusRequest {
        val json = buildStatus(ctx, config, reason, location, moving, problems, extra)
        val template = target.body?.takeIf { it.isNotBlank() }
            ?: return StatusRequest("application/json; charset=utf-8", json)
        val asJson = template.trimStart().let { it.startsWith("{") || it.startsWith("[") }
        val values = statusValues(json, location)
        // Longest names first, so %gl_speed does not eat the start of a longer name.
        val body = values.keys.sortedByDescending { it.length }.fold(template) { text, name ->
            val v = values[name].orEmpty()
            text.replace("%$name", if (asJson) v else java.net.URLEncoder.encode(v, "UTF-8"))
        }
        return StatusRequest(
            if (asJson) "application/json; charset=utf-8" else "application/x-www-form-urlencoded; charset=utf-8",
            body,
        )
    }

    /** Placeholder name (without %) to value, for [statusRequest]. */
    private fun statusValues(json: String, location: Location?): Map<String, String> {
        val obj = kotlinx.serialization.json.Json.parseToJsonElement(json) as kotlinx.serialization.json.JsonObject
        val values = obj.mapValues { (_, v) ->
            when (v) {
                is kotlinx.serialization.json.JsonPrimitive -> v.content.takeIf { v !is kotlinx.serialization.json.JsonNull }.orEmpty()
                is kotlinx.serialization.json.JsonArray -> v.joinToString("; ") { (it as? JsonPrimitive)?.content ?: it.toString() }
                else -> v.toString()
            }
        }.toMutableMap()
        values["BATT"] = values["battery_percent"].orEmpty()
        values["event"] = values["event"] ?: values["reason"].orEmpty()
        values["gl_latitude"] = location?.latitude?.toString().orEmpty()
        values["gl_longitude"] = location?.longitude?.toString().orEmpty()
        values["gl_coordinates_accuracy"] = location?.accuracy?.toString().orEmpty()
        values["gl_altitude"] = location?.takeIf { it.hasAltitude() }?.altitude?.toString().orEmpty()
        values["gl_speed"] = location?.takeIf { it.hasSpeed() }?.speed?.toString().orEmpty()
        return values
    }

    fun buildStatus(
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
            SoundOff.until.value?.let { put("sound_off_until", Instant.ofEpochMilli(it).toString()) }
            put("do_not_disturb", DoNotDisturb.isOn(ctx))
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
            UserAgent.applyTo(conn)
            target.requestHeaders().forEach { (k, v) -> conn.setRequestProperty(k, v) }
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

    /** With [totalTimeout], [timeoutMs] is for the whole request, not for each part of it. */
    internal suspend fun send(
        target: HttpTarget,
        request: StatusRequest,
        timeoutMs: Int = 15_000,
        trustAnyCertificate: Boolean = false,
        totalTimeout: Boolean = false,
    ): Boolean = withContext(Dispatchers.IO) {
        val conn = URL(target.url.trim()).openConnection() as HttpURLConnection
        val watchdog = if (totalTimeout) launch { delay(timeoutMs.toLong()); conn.disconnect() } else null
        try {
            if (trustAnyCertificate) InsecureTls.applyTo(conn)
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", request.contentType)
            UserAgent.applyTo(conn)
            target.requestHeaders().forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { it.write(request.body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) Log.w(TAG, "POST returned HTTP $code")
            code in 200..299
        } finally {
            watchdog?.cancel()
            conn.disconnect()
        }
    }
}
