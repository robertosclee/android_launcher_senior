package com.robertosclee.seniorlauncher.background

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.robertosclee.seniorlauncher.MainActivity
import com.robertosclee.seniorlauncher.R
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.photos.SharedAlbums
import com.robertosclee.seniorlauncher.calls.CallSource
import com.robertosclee.seniorlauncher.calls.IncomingCalls
import com.robertosclee.seniorlauncher.calls.MissedCalls
import com.robertosclee.seniorlauncher.config.MIN_UPDATE_CHECK_HOURS
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Always-running foreground service (shows a small "active" notification). It:
 *  - switches Wi-Fi back on the moment it is turned off (unless airplane mode is on),
 *  - keeps the ring volume right, switching between day and night volume on time,
 *  - runs the triggers of the status report ([LocationTracker]),
 *  - watches the location, to know whether the phone is moving,
 *  - shows the big answer/decline screen for incoming phone calls.
 */
class GuardianService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val config get() = (application as SeniorLauncherApp).configRepository.config.value

    private var anchor: Location? = null
    private var lastMovedAt = 0L
    private var withLocation = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, -1)
                    if (state == WifiManager.WIFI_STATE_DISABLED) scope.launch {
                        delay(1_500) // let the switch-off finish first
                        Maintenance.ensureWifiOn(context)
                    }
                }
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> scope.launch {
                    delay(3_000)
                    Maintenance.ensureWifiOn(context)
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    PhoneUse.touch()
                    scope.launch {
                        Maintenance.applyVolume(context, config)
                        Maintenance.ensureWifiOn(context)
                    }
                }
                Intent.ACTION_SCREEN_OFF -> PhoneUse.touch()
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    val on = DoNotDisturb.isOn(context)
                    EventLog.add(context, LogKind.VOLUME, "Do Not Disturb " + if (on) "on" else "off")
                    // The volume was left alone in the meantime, and "Sound off" may have ended.
                    if (!on) scope.launch { Maintenance.applyVolume(context, config) }
                }
                TelephonyManager.ACTION_PHONE_STATE_CHANGED -> onPhoneState(intent)
            }
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) = onLocation(location)
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        goForeground()
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED) // system broadcasts only
        startLocationUpdates()

        // Volume: now, then every 15 minutes and exactly at wake/sleep time.
        scope.launch {
            while (true) {
                Maintenance.applyVolume(this@GuardianService, config)
                delay(minOf(15 * 60_000L, Maintenance.millisToNextVolumeChange(config)))
            }
        }
        // Battery, and whether the phone is still moving (sent with every report).
        scope.launch {
            delay(20_000)
            while (true) {
                isMoving()
                runCatching { BatteryWatch.check(this@GuardianService) }
                delay(60_000)
            }
        }
        // Reminders.
        scope.launch {
            while (true) {
                runCatching { ReminderClock.check(this@GuardianService) }.onFailure { Log.w(TAG, "Reminders", it) }
                delay(20_000)
            }
        }
        // Remote commands from Home Assistant.
        scope.launch {
            delay(15_000)
            while (true) {
                runCatching { RemoteCommands.poll(this@GuardianService) }.onFailure { Log.w(TAG, "Commands", it) }
                delay(config.commandPollMinutes.coerceAtLeast(1) * 60_000L)
            }
        }
        // Status report: (re)start the triggers whenever its settings change.
        scope.launch {
            (application as SeniorLauncherApp).configRepository.config
                .distinctUntilChangedBy {
                    listOf(it.isReporting(), it.trackSignificantMotion, it.trackSteps, it.trackIntervalMinutes, it.language)
                }
                .collect { c ->
                    runCatching { LocationTracker.start(this@GuardianService, c) }.onFailure { Log.w(TAG, "Status report", it) }
                    (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, buildNotification())
                }
        }
        // App updates.
        scope.launch {
            delay(60_000)
            while (true) {
                val c = config
                val due = System.currentTimeMillis() - Updater.lastCheck(this@GuardianService) >=
                    c.updateCheckHours.coerceAtLeast(MIN_UPDATE_CHECK_HOURS) * 3_600_000L
                if (c.updates != null && due) runCatching { Updater.check(this@GuardianService) }
                runCatching { Updater.installIfIdle(this@GuardianService) }.onFailure { Log.w(TAG, "Update", it) }
                delay(15 * 60_000L)
            }
        }
        // New contact photos: four times a day, sooner again when it failed.
        scope.launch {
            delay(60_000)
            while (true) {
                val result = runCatching { PhotoRepoSync.sync(this@GuardianService) }.getOrNull()
                delay(if (result != null && PhotoRepoSync.failed(result)) 3_600_000L else 6 * 3_600_000L)
            }
        }
        // Lists of the shared photo albums; also right after an album was added or removed in the settings.
        scope.launch {
            val albums = SharedAlbums.get(this@GuardianService)
            (application as SeniorLauncherApp).configRepository.config
                .map { it.photoAlbums }
                .distinctUntilChanged()
                .collectLatest {
                    albums.cleanUp()
                    while (true) {
                        albums.syncWhenDue()
                        delay(10 * 60_000L)
                    }
                }
        }
        // Remote settings file: stops when switched off, starts again (after 30 s) when switched on.
        scope.launch {
            (application as SeniorLauncherApp).configRepository.config
                .map { it.remoteConfigEnabled }
                .distinctUntilChanged()
                .collectLatest { enabled ->
                    if (!enabled) return@collectLatest
                    delay(30_000)
                    while (true) {
                        if (config.remoteConfig != null) runCatching { RemoteConfigSync.fetch(this@GuardianService) }
                        delay(config.remoteConfigMinutes.coerceAtLeast(5) * 60_000L)
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Started again from the home screen: now the location may be allowed.
        if (!withLocation) goForeground()
        if (intent?.getBooleanExtra(EXTRA_PERMISSIONS_CHANGED, false) == true) {
            startLocationUpdates()
            LocationTracker.start(this, config)
        }
        Maintenance.ensureWifiOn(this)
        return START_STICKY
    }

    /**
     * Android 14+ refuses the "location" type without location permission, and in the background without
     * "Allow all the time". The service has more to do than that, so it then runs as "special use".
     */
    private fun goForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT < 34) {
            startForeground(NOTIFICATION_ID, notification)
            withLocation = true
            return
        }
        withLocation = runCatching {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        }.isSuccess
        if (!withLocation) runCatching {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        }.onFailure { Log.w(TAG, "Not allowed to run in the foreground now", it) }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(receiver) }
        runCatching { (getSystemService(LOCATION_SERVICE) as LocationManager).removeUpdates(locationListener) }
        scope.cancel()
        LocationTracker.stop(this)
        super.onDestroy()
    }

    // ------------------------------------------------------------------ location

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val providers = lm.allProviders
        val chosen = when {
            Build.VERSION.SDK_INT >= 31 && LocationManager.FUSED_PROVIDER in providers -> listOf(LocationManager.FUSED_PROVIDER)
            else -> listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).filter { it in providers }
        }
        for (p in chosen) {
            try {
                lm.requestLocationUpdates(p, 60_000L, 25f, locationListener, Looper.getMainLooper())
            } catch (e: SecurityException) {
                Log.w(TAG, "No location permission yet")
                return
            } catch (e: Exception) {
                Log.w(TAG, "Provider $p failed", e)
            }
        }
    }

    private fun onLocation(location: Location) {
        lastLocation = location
        val a = anchor
        if (a == null) {
            anchor = location
            return
        }
        if (location.distanceTo(a) > MOVE_THRESHOLD_M + location.accuracy.coerceAtMost(200f)) {
            anchor = location
            lastMovedAt = System.currentTimeMillis()
            isMoving()
        }
    }

    private fun isMoving() = (System.currentTimeMillis() - lastMovedAt < MOVING_WINDOW_MS).also { movingNow = it }

    // ------------------------------------------------------------------ phone calls

    @Suppress("DEPRECATION")
    private fun onPhoneState(intent: Intent) {
        when (intent.getStringExtra(TelephonyManager.EXTRA_STATE)) {
            TelephonyManager.EXTRA_STATE_RINGING -> if (IncomingCalls.enabled(this, CallSource.PHONE)) {
                IncomingCalls.phoneRinging(this, intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER))
            }
            else -> {
                IncomingCalls.phoneStopped()
                scope.launch {
                    delay(2_000) // the call log is written just after the call
                    runCatching { MissedCalls.refresh(this@GuardianService) }.onFailure { Log.w(TAG, "Missed calls", it) }
                }
            }
        }
    }

    // ------------------------------------------------------------------ notification

    private fun buildNotification(): Notification {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val strings = Strings.forLanguage(config.language)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, strings.serviceRunning, NotificationManager.IMPORTANCE_MIN)
                .apply { setShowBadge(false) },
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(strings.serviceRunning)
            .setContentText(if (config.isReporting()) strings.sharingLocation else null)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "Guardian"
        private const val CHANNEL = "guardian"
        private const val NOTIFICATION_ID = 1
        private const val MOVE_THRESHOLD_M = 150f
        private const val MOVING_WINDOW_MS = 10 * 60_000L

        @Volatile
        var lastLocation: Location? = null
            internal set

        @Volatile
        var movingNow: Boolean = false
            private set

        private const val EXTRA_PERMISSIONS_CHANGED = "permissions_changed"

        fun start(ctx: Context, permissionsChanged: Boolean = false) {
            runCatching {
                val intent = Intent(ctx, GuardianService::class.java).putExtra(EXTRA_PERMISSIONS_CHANGED, permissionsChanged)
                ContextCompat.startForegroundService(ctx, intent)
            }.onFailure { Log.w(TAG, "Could not start service", it) }
        }
    }
}

/** Starts the service after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) onPackageReplaced(context)
        GuardianService.start(context)
        Scheduler.scheduleHourly(context)
    }
}
