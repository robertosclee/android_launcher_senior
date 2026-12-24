package com.robertosclee.seniorlauncher.background

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.config.LauncherConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import kotlin.coroutines.resume

/**
 * The regular status report, with triggers modelled on a Tasker profile: significant motion, every N
 * steps, and every N minutes. Each trigger does "Get Location v2" (5 s timeout, switch location on if
 * needed, last known location on timeout) and then an HTTP POST (30 s timeout, optionally trusting any
 * certificate) to [LauncherConfig.heartbeat].
 *
 * The triggers are owned by [GuardianService]: [start] on every change of the settings, [stop] when the
 * service ends.
 */
object LocationTracker {
    private const val TAG = "LocationTracker"
    private const val PREFS = "tracking"
    private const val FIX_TIMEOUT_MS = 5_000L
    const val POST_TIMEOUT_MS = 30_000
    /** Steps may be delivered this much later, so walking does not wake the phone at every step. */
    private const val STEP_LATENCY_US = 5_000_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** One request at a time: a trigger that comes while one is running is skipped. */
    private val busy = Mutex()

    private var motionListener: TriggerEventListener? = null
    private var stepListener: SensorEventListener? = null

    // ------------------------------------------------------------------ triggers

    @Synchronized
    fun start(ctx: Context, config: LauncherConfig) {
        val app = ctx.applicationContext
        stop(app)
        if (!config.isReporting()) return
        val sm = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        if (config.trackSignificantMotion) startMotion(app, sm)
        if (config.trackSteps > 0) startSteps(app, sm, config.trackSteps)
        scheduleNext(app, config)
    }

    @Synchronized
    fun stop(ctx: Context) {
        val app = ctx.applicationContext
        val sm = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        motionListener?.let { l -> sm.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)?.let { sm.cancelTriggerSensor(l, it) } }
        motionListener = null
        stepListener?.let { sm.unregisterListener(it) }
        stepListener = null
        alarms(app).cancel(alarmIntent(app))
    }

    private fun startMotion(app: Context, sm: SensorManager) {
        val sensor = sm.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)
        if (sensor == null) {
            Log.w(TAG, "No significant-motion sensor")
            return
        }
        val listener = object : TriggerEventListener() {
            override fun onTrigger(event: TriggerEvent?) {
                trigger(app, "tracking_motion")
                // This sensor switches itself off after every event.
                synchronized(LocationTracker) {
                    if (motionListener === this) sm.requestTriggerSensor(this, sensor)
                }
            }
        }
        motionListener = listener
        sm.requestTriggerSensor(listener, sensor)
    }

    private fun startSteps(app: Context, sm: SensorManager, every: Int) {
        // The wake-up variant also reports while the screen is off; not every phone has it.
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER, true) ?: sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor == null) {
            Log.w(TAG, "No step counter")
            return
        }
        val listener = object : SensorEventListener {
            private var from = -1f
            override fun onSensorChanged(event: SensorEvent) {
                val total = event.values[0]
                if (from < 0 || total < from) {
                    from = total
                } else if (total - from >= every) {
                    from = total
                    trigger(app, "tracking_steps")
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        stepListener = listener
        if (!sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL, STEP_LATENCY_US)) {
            Log.w(TAG, "Step counter not available (physical activity permission?)")
        }
    }

    private fun alarms(app: Context) = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun alarmIntent(app: Context): PendingIntent = PendingIntent.getBroadcast(
        app, 0, Intent(app, TrackAlarmReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** An alarm, not a timer: timers stand still while the phone sleeps. */
    internal fun scheduleNext(app: Context, config: LauncherConfig) {
        if (!config.isReporting() || config.trackIntervalMinutes <= 0) return
        val at = SystemClock.elapsedRealtime() + config.trackIntervalMinutes * 60_000L
        runCatching { alarms(app).setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, alarmIntent(app)) }
            .onFailure { Log.w(TAG, "Alarm failed", it) }
    }

    // ------------------------------------------------------------------ one report

    /** Gets the location and sends it, keeping the phone awake until that is done. */
    fun trigger(ctx: Context, reason: String) {
        val app = ctx.applicationContext as SeniorLauncherApp
        val wakeLock = (app.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SeniorLauncher:tracking")
        wakeLock.acquire(2 * 60_000L)
        scope.launch {
            try {
                report(app, reason)
            } finally {
                runCatching { if (wakeLock.isHeld) wakeLock.release() }
            }
        }
    }

    /**
     * Returns a short result text (also kept for the settings screen). Without any location, the motion and
     * step triggers send nothing; the others do, because battery and connection are still worth knowing.
     */
    suspend fun report(ctx: Context, reason: String, knownProblems: List<String> = emptyList()): String {
        if (!busy.tryLock()) return "busy"
        try {
            val app = ctx.applicationContext as SeniorLauncherApp
            val config = app.configRepository.config.value
            val target = config.reportTarget() ?: return save(app, false, "no address set", reason)
            val problems = knownProblems.toMutableList()
            val onlyLocation = reason == "tracking_motion" || reason == "tracking_steps"
            if (reason == "tracking_interval" || reason == "manual") {
                problems += listOfNotNull(Maintenance.applyVolume(app, config), Maintenance.ensureWifiOn(app))
            }
            if (!isLocationOn(app)) {
                if (config.trackEnableLocation) switchLocationOn(app)
                if (!isLocationOn(app)) problems += "location is switched off"
            }
            val fresh = if (isLocationOn(app)) freshLocation(app) else null
            if (fresh != null) GuardianService.lastLocation = fresh
            val location = fresh ?: lastKnown(app)
            if (location == null) {
                problems += "no location"
                if (onlyLocation) return save(app, false, problems.joinToString(), reason)
            }
            val request = Maintenance.statusRequest(
                app, config, target, reason, location, GuardianService.movingNow, problems,
                mapOf("location_source" to when {
                    fresh != null -> "current"
                    location != null -> "last_known"
                    else -> "none"
                }),
            )
            val error = runCatching {
                if (Maintenance.send(target, request, POST_TIMEOUT_MS, config.trackTrustAnyCertificate, totalTimeout = true)) null
                else "server refused it"
            }.getOrElse { Log.w(TAG, "POST failed", it); "${it.javaClass.simpleName} ${it.message.orEmpty()}".trim() }
            if (error == null) Maintenance.savePosted(app)
            val sent = when {
                fresh != null -> "sent"
                location != null -> "sent, last known location"
                else -> "sent, no location"
            }
            return save(app, error == null, error ?: sent, reason)
        } finally {
            busy.unlock()
        }
    }

    /**
     * Keeps the last result for the settings screen. The event log only gets changes (working /
     * not working any more): with a report every 25 steps it would push everything else out.
     */
    private fun save(ctx: Context, ok: Boolean, text: String, reason: String): String {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val state = if (ok) 1 else 0
        if (prefs.getInt("state", -1) != state) {
            EventLog.add(ctx, if (ok) LogKind.REPORT else LogKind.PROBLEM, "Status report: $text ($reason)")
        }
        val line = "${Instant.now()} $text ($reason)"
        prefs.edit().putInt("state", state).putString("last", line).apply()
        return line
    }

    fun lastResult(ctx: Context): String? = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("last", null)

    // ------------------------------------------------------------------ location

    /** A position and whether it was measured just now. */
    class Located(val location: Location?, val fresh: Boolean)

    /** For the SOS alert: switches location on when it can, tries to get a new position, else the last known one. */
    suspend fun locate(ctx: Context, timeoutMs: Long): Located {
        val app = ctx.applicationContext
        if (!isLocationOn(app)) switchLocationOn(app)
        val fresh = if (isLocationOn(app)) freshLocation(app, timeoutMs) else null
        if (fresh != null) GuardianService.lastLocation = fresh
        return Located(fresh ?: lastKnown(app), fresh != null)
    }

    private fun locationManager(ctx: Context) = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private fun isLocationOn(ctx: Context) = LocationManagerCompat.isLocationEnabled(locationManager(ctx))

    /** Android only lets a device owner, or an app given WRITE_SECURE_SETTINGS over adb, do this. */
    fun canSwitchLocationOn(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT >= 30 && DeviceOwner.isOwner(ctx)) || hasSecureSettings(ctx)

    private fun hasSecureSettings(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    private suspend fun switchLocationOn(ctx: Context) {
        runCatching {
            when {
                Build.VERSION.SDK_INT >= 30 && DeviceOwner.isOwner(ctx) -> DeviceOwner.enableLocation(ctx)
                hasSecureSettings(ctx) -> Settings.Secure.putInt(
                    ctx.contentResolver, Settings.Secure.LOCATION_MODE, Settings.Secure.LOCATION_MODE_HIGH_ACCURACY,
                )
                else -> return
            }
        }.onFailure { Log.w(TAG, "Could not switch location on", it); return }
        // Takes a moment to reach the location service.
        repeat(10) {
            if (isLocationOn(ctx)) {
                EventLog.add(ctx, LogKind.SETTINGS, "Location switched on")
                return
            }
            delay(100)
        }
    }

    /** A new position, or null when there is none within [timeoutMs] (or no permission). */
    @SuppressLint("MissingPermission")
    private suspend fun freshLocation(ctx: Context, timeoutMs: Long = FIX_TIMEOUT_MS): Location? {
        val lm = locationManager(ctx)
        val all = lm.allProviders
        val cancel = CancellationSignal()
        var listener: LocationListener? = null
        return try {
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine { cont ->
                    if (Build.VERSION.SDK_INT >= 31 && LocationManager.FUSED_PROVIDER in all) {
                        val request = LocationRequest.Builder(0L)
                            .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                            .setDurationMillis(timeoutMs)
                            .build()
                        lm.getCurrentLocation(LocationManager.FUSED_PROVIDER, request, cancel, ctx.mainExecutor) {
                            if (cont.isActive) cont.resume(it)
                        }
                    } else {
                        // Whichever answers first.
                        val l = object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                if (cont.isActive) cont.resume(location)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                            override fun onProviderEnabled(provider: String) {}
                            override fun onProviderDisabled(provider: String) {}
                        }
                        listener = l
                        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { it in all }
                            .forEach { lm.requestLocationUpdates(it, 0L, 0f, l, Looper.getMainLooper()) }
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "No location permission", e)
            null
        } finally {
            cancel.cancel()
            listener?.let { lm.removeUpdates(it) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(ctx: Context): Location? {
        val lm = locationManager(ctx)
        return (lm.allProviders.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() } +
            listOfNotNull(GuardianService.lastLocation)).maxByOrNull { it.time }
    }
}

/** The "every N minutes" trigger. */
class TrackAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SeniorLauncherApp
        val config = app.configRepository.config.value
        if (!config.isReporting()) return
        GuardianService.start(app)
        LocationTracker.trigger(app, "tracking_interval")
        LocationTracker.scheduleNext(app, config)
    }
}
