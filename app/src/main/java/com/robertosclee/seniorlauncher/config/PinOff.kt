package com.robertosclee.seniorlauncher.config

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * "No PIN for 1 hour": the settings open without PIN until the hour is over. Survives a restart.
 * Not part of [LauncherConfig], so that a backup or the remote settings can't switch it on.
 */
object PinOff {

    private const val PREFS = "pin_off"
    private const val SINCE = "since"
    private const val DURATION_MS = 60 * 60_000L

    private val _until = MutableStateFlow<Long?>(null)

    /** When the PIN comes back, or null while it is asked. Only as fresh as the last [isActive]. */
    val until: StateFlow<Long?> = _until.asStateFlow()

    fun start(ctx: Context, now: Long = System.currentTimeMillis()) {
        prefs(ctx).edit().putLong(SINCE, now).apply()
        _until.value = now + DURATION_MS
    }

    fun stop(ctx: Context) {
        prefs(ctx).edit().clear().apply()
        _until.value = null
    }

    /** Whether the PIN is off at this moment; ends it when the hour is over. */
    fun isActive(ctx: Context, now: Long = System.currentTimeMillis()): Boolean {
        val since = prefs(ctx).getLong(SINCE, 0L)
        // now < since: the phone's clock was set back.
        if (since == 0L || now < since || now >= since + DURATION_MS) {
            if (since != 0L) stop(ctx)
            return false
        }
        _until.value = since + DURATION_MS
        return true
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
