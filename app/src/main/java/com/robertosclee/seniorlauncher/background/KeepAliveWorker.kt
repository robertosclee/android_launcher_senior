package com.robertosclee.seniorlauncher.background

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.robertosclee.seniorlauncher.BuildConfig
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.config.LauncherConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import kotlin.math.roundToInt

/**
 * Runs every hour (and on demand from settings):
 *  1. resets the volumes, 2. switches Wi-Fi back on, 3. re-applies device-owner restrictions,
 *  4. POSTs a status report to the configured URL.
 */
class KeepAliveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val config = (ctx as SeniorLauncherApp).configRepository.config.value
        val notes = mutableListOf<String>()

        runStep(notes, "volume") { setVolumes(ctx, config.volumePercent) }
        runStep(notes, "wifi") { ensureWifiOn(ctx) }
        runStep(notes, "restrictions") { DeviceOwner.applyRestrictions(ctx, config.lockConnectivity) }

        val url = config.heartbeatUrl?.trim().orEmpty()
        if (url.isNotEmpty()) {
            val ok = runCatching { postStatus(url, buildStatus(ctx, config, notes)) }
                .onFailure { Log.w(TAG, "Heartbeat failed", it) }
                .getOrDefault(false)
            LastRun.save(ctx, if (ok) "OK" else "POST failed")
            // Retry sooner when the network was down, so the report is not an hour late.
            return if (ok) Result.success() else Result.retry()
        }
        LastRun.save(ctx, "OK" + if (notes.isEmpty()) "" else " (${notes.joinToString()})")
        return Result.success()
    }

    private inline fun runStep(notes: MutableList<String>, name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.w(TAG, "Step $name failed", e)
            notes += "$name: ${e.javaClass.simpleName}"
        }
    }

    private fun setVolumes(ctx: Context, percent: Int) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        // Silent/vibrate → normal. Throws if Do Not Disturb is on and we lack DND access; that's fine.
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            runCatching { am.ringerMode = AudioManager.RINGER_MODE_NORMAL }
        }
        for (stream in listOf(
            AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_VOICE_CALL,
        )) {
            val max = am.getStreamMaxVolume(stream)
            val target = (max * percent.coerceIn(0, 100) / 100.0).roundToInt().coerceAtLeast(1)
            runCatching { am.setStreamVolume(stream, target, 0) }
        }
    }

    @Suppress("DEPRECATION")
    private fun ensureWifiOn(ctx: Context) {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        // Works because targetSdk is 28; on newer targets this call is ignored.
        if (!wm.isWifiEnabled) wm.isWifiEnabled = true
    }

    private fun buildStatus(ctx: Context, config: LauncherConfig, notes: List<String>): String {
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
            put("battery_percent", if (level >= 0) level * 100 / scale else -1)
            put("charging", plugged)
            put("ring_volume_percent", am.getStreamVolume(AudioManager.STREAM_RING) * 100 / am.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1))
            put("ringer_mode", when (am.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> "silent"
                AudioManager.RINGER_MODE_VIBRATE -> "vibrate"
                else -> "normal"
            })
            put("wifi_enabled", wm.isWifiEnabled)
            put("network", currentNetwork(ctx))
            put("device_owner", DeviceOwner.isOwner(ctx))
            put("last_seen", LastSeen.get(ctx)?.toString())
            put("target_volume_percent", config.volumePercent)
            putJsonArray("problems") { notes.forEach { add(JsonPrimitive(it)) } }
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

    private suspend fun postStatus(url: String, body: String): Boolean = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            conn.responseCode in 200..299
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val TAG = "KeepAlive"
    }
}
