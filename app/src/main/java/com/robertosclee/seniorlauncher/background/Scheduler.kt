package com.robertosclee.seniorlauncher.background

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Instant
import java.util.concurrent.TimeUnit

object Scheduler {
    const val TAG_NOW = "run-now"
    private const val PERIODIC = "keep-alive-hourly"
    private const val NOW = "keep-alive-now"

    /** Safe to call often: an already scheduled job is kept. WorkManager survives reboots. */
    fun scheduleHourly(ctx: Context) {
        val request = PeriodicWorkRequestBuilder<KeepAliveWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.NONE)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun runNow(ctx: Context) {
        WorkManager.getInstance(ctx)
            .enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<KeepAliveWorker>().addTag(TAG_NOW).build())
    }
}

/** Result of the last hourly run, shown in settings. */
object LastRun {
    private const val PREFS = "status"
    fun save(ctx: Context, text: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("last_run", "${Instant.now()} $text").apply()
    }
    fun get(ctx: Context): String? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("last_run", null)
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
