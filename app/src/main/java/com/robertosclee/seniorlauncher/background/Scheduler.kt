package com.robertosclee.seniorlauncher.background

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Instant
import java.util.concurrent.TimeUnit

object Scheduler {
    private const val PERIODIC = "keep-alive-hourly"

    /** Safe to call often: an already scheduled job is kept. WorkManager survives reboots. */
    fun scheduleHourly(ctx: Context) {
        val request = PeriodicWorkRequestBuilder<KeepAliveWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.NONE)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

/** Last time the home screen was shown: tells family the phone is being used. */
object LastSeen {
    private const val PREFS = "status"
    fun touch(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("last_seen", System.currentTimeMillis()).apply()
    }
    fun get(ctx: Context): Instant? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("last_seen", 0L)
            .takeIf { it > 0 }?.let(Instant::ofEpochMilli)
}
