package com.robertosclee.seniorlauncher.background

import android.content.Context
import android.media.AudioManager
import android.os.PowerManager
import android.os.SystemClock

/** Whether the phone is lying unused, so a restart of the launcher goes unnoticed. */
object PhoneUse {
    private const val IDLE_MS = 30 * 60_000L

    /** Counts from the start of the app when the screen has not changed since. */
    @Volatile
    private var lastScreenChange = SystemClock.elapsedRealtime()

    /** The screen went on or off. */
    fun touch() {
        lastScreenChange = SystemClock.elapsedRealtime()
    }

    fun isIdle(ctx: Context): Boolean {
        val power = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return !power.isInteractive &&
            SystemClock.elapsedRealtime() - lastScreenChange >= IDLE_MS &&
            audio.mode == AudioManager.MODE_NORMAL && // no phone or WhatsApp call
            !audio.isMusicActive
    }
}
