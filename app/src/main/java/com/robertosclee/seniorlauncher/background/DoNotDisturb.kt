package com.robertosclee.seniorlauncher.background

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import kotlinx.coroutines.delay

/** The phone's own Do Not Disturb. While it is on, the launcher leaves the volume alone. */
object DoNotDisturb {

    private const val TAG = "DoNotDisturb"

    /** Settings.ACTION_ZEN_MODE_SETTINGS, which is not in the SDK. */
    private const val SETTINGS_SCREEN = "android.settings.ZEN_MODE_SETTINGS"

    fun isOn(ctx: Context): Boolean = when (manager(ctx).currentInterruptionFilter) {
        NotificationManager.INTERRUPTION_FILTER_ALL, NotificationManager.INTERRUPTION_FILTER_UNKNOWN -> false
        else -> true
    }

    /** Returns false when the phone did not do it. */
    suspend fun switch(ctx: Context, on: Boolean): Boolean {
        val nm = manager(ctx)
        // Notification access, which the launcher needs for calls, includes this permission.
        if (!nm.isNotificationPolicyAccessGranted) return false
        setFilter(nm, on)
        if (becomes(ctx, on)) return true
        if (on) return false
        // Android 15+ only lets an app end what it switched on itself, and ignores the rest without an error.
        // Setting the ringer still ends all of it. The ring volume is 0 when the phone was on vibrate.
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val vibrate = am.getStreamVolume(AudioManager.STREAM_RING) == 0
        runCatching { am.ringerMode = if (vibrate) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL }
            .onFailure { Log.w(TAG, "Ringer mode", it) }
        return becomes(ctx, on)
    }

    /** Runs [change], which sets the ringer mode, and keeps Do Not Disturb on if it was: Android ends it then. */
    fun <T> keep(ctx: Context, change: () -> T): T {
        val wasOn = isOn(ctx)
        val result = change()
        if (wasOn) setFilter(manager(ctx), true)
        return result
    }

    private fun setFilter(nm: NotificationManager, on: Boolean) {
        val filter = if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL
        runCatching { nm.setInterruptionFilter(filter) }.onFailure { Log.w(TAG, "Switch to $on", it) }
    }

    /** The phone takes a moment to switch. */
    private suspend fun becomes(ctx: Context, on: Boolean): Boolean {
        repeat(10) {
            if (isOn(ctx) == on) return true
            delay(100)
        }
        return isOn(ctx) == on
    }

    /** Opens the phone's own Do Not Disturb screen. */
    fun openSettings(ctx: Context) {
        runCatching { ctx.startActivity(Intent(SETTINGS_SCREEN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Log.w(TAG, "Settings screen", it) }
    }

    private fun manager(ctx: Context) = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
}
