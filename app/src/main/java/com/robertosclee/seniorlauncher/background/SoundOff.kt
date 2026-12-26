package com.robertosclee.seniorlauncher.background

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/**
 * The "Sound off" button: no ringtone, notification or media sound for one hour. When that hour ends at
 * night, the sound stays off until the wake time. Alarms and the volume during a call are left alone.
 *
 * The phone goes to vibrate and not to silent: silent needs Do Not Disturb access. Do Not Disturb itself is
 * separate: it stays as it is when the sound goes off or comes back.
 */
object SoundOff {

    private const val TAG = "SoundOff"
    private const val PREFS = "sound_off"
    private const val SINCE = "since"
    private const val MEDIA_VOLUME = "media_volume"
    private const val DURATION_MS = 60 * 60_000L

    private val _until = MutableStateFlow<Long?>(null)

    /** When the sound comes back, or null while the sound is on. */
    val until: StateFlow<Long?> = _until.asStateFlow()

    /** The time the alarm is set for. Forgotten with the process, so it is set again after a reboot. */
    private var alarmAt: Long? = null

    /** One hour after [since], or the wake time after that when the hour ends at night. */
    fun endOf(since: Long, config: LauncherConfig, zone: ZoneId = ZoneId.systemDefault()): Long {
        val end = Instant.ofEpochMilli(since + DURATION_MS).atZone(zone)
        if (!Maintenance.isNight(config, end.toLocalTime())) return since + DURATION_MS
        val wake = Maintenance.parseTime(config.wakeTime) ?: LocalTime.of(7, 30)
        val sameDay = end.with(wake)
        return (if (sameDay.isAfter(end)) sameDay else end.plusDays(1).with(wake)).toInstant().toEpochMilli()
    }

    /** Returns false when the phone did not allow it. */
    @Synchronized
    fun start(ctx: Context, config: LauncherConfig, now: Long = System.currentTimeMillis()): Boolean =
        DoNotDisturb.keep(ctx) { switchOff(ctx, config, now) }

    private fun switchOff(ctx: Context, config: LauncherConfig, now: Long): Boolean {
        val am = audio(ctx)
        runCatching { am.ringerMode = AudioManager.RINGER_MODE_VIBRATE }.onFailure { Log.w(TAG, "Ringer mode", it) }
        if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            EventLog.add(ctx, LogKind.PROBLEM, "Could not switch the sound off")
            return false
        }
        prefs(ctx).edit()
            .putLong(SINCE, now)
            .putInt(MEDIA_VOLUME, am.getStreamVolume(AudioManager.STREAM_MUSIC))
            .apply()
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0) }.onFailure { Log.w(TAG, "Media volume", it) }
        val end = endOf(now, config)
        _until.value = end
        setAlarm(ctx, end)
        EventLog.add(ctx, LogKind.VOLUME, "Sound off until ${formatTime(end, timePattern(true, Locale.ENGLISH), Locale.ENGLISH)}")
        return true
    }

    /** Sound back on right away, at the day or night volume. */
    fun stop(ctx: Context, config: LauncherConfig) {
        end(ctx)
        Maintenance.applyVolume(ctx, config)
    }

    /**
     * Whether the sound must stay off now. Switches it back on when the time is over, or when someone
     * already turned the ringer on by hand.
     */
    @Synchronized
    fun isActive(ctx: Context, config: LauncherConfig, now: Long = System.currentTimeMillis()): Boolean {
        val since = prefs(ctx).getLong(SINCE, 0L)
        if (since == 0L) return false
        val end = endOf(since, config)
        // now < since: the phone's clock was set back.
        if (now >= end || now < since || audio(ctx).ringerMode == AudioManager.RINGER_MODE_NORMAL) return !end(ctx)
        _until.value = end
        setAlarm(ctx, end)
        return true
    }

    /** Returns false when the phone refused; the next check then tries again. */
    @Synchronized
    fun end(ctx: Context): Boolean =
        prefs(ctx).getLong(SINCE, 0L) == 0L || DoNotDisturb.keep(ctx) { switchOn(ctx) }

    private fun switchOn(ctx: Context): Boolean {
        val prefs = prefs(ctx)
        val am = audio(ctx)
        runCatching { am.ringerMode = AudioManager.RINGER_MODE_NORMAL }.onFailure { Log.w(TAG, "Ringer mode", it) }
        // Android ignores this without an error when the app may not change the sound at this moment.
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            Log.w(TAG, "Sound could not be switched back on yet")
            return false
        }
        if (am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, prefs.getInt(MEDIA_VOLUME, 0), 0) }
        }
        prefs.edit().clear().apply()
        _until.value = null
        alarmAt = null
        alarms(ctx).cancel(alarmIntent(ctx))
        EventLog.add(ctx, LogKind.VOLUME, "Sound back on")
        return true
    }

    /** An alarm, not a timer: timers stand still while the phone sleeps. */
    private fun setAlarm(ctx: Context, at: Long) {
        if (alarmAt == at) return
        runCatching { alarms(ctx).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(ctx)) }
            .onSuccess { alarmAt = at }
            .onFailure { Log.w(TAG, "Alarm failed", it) }
    }

    private fun alarmIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, SoundOnReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun alarms(ctx: Context) = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private fun audio(ctx: Context) = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** The hour is over, or it is wake time. */
class SoundOnReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SeniorLauncherApp
        // Android only lets the app change the sound while this service runs.
        GuardianService.start(app)
        Maintenance.applyVolume(app, app.configRepository.config.value)
    }
}
