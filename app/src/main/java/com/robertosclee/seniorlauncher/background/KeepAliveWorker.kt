package com.robertosclee.seniorlauncher.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.robertosclee.seniorlauncher.SeniorLauncherApp

/**
 * Hourly safety net next to [GuardianService]: restarts the service if Android killed it,
 * re-applies volume / Wi-Fi / restrictions and sends the status report when
 * the regular ones did not go out.
 */
class KeepAliveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val config = (ctx as SeniorLauncherApp).configRepository.config.value
        GuardianService.start(ctx)

        val problems = listOfNotNull(
            Maintenance.applyVolume(ctx, config),
            Maintenance.ensureWifiOn(ctx),
            runCatching { DeviceOwner.applyRestrictions(ctx, config.lockConnectivity) }.exceptionOrNull()?.let { "restrictions: $it" },
        )
        // Also here: the timers of the service stand still while the phone sleeps.
        runCatching { Updater.installIfIdle(ctx) }
        // Only when the "every N minutes" trigger is on but did not get through.
        val minutes = config.trackIntervalMinutes
        val late = System.currentTimeMillis() - Maintenance.lastPostMillis(ctx) > maxOf(55, minutes + 5) * 60_000L
        if (config.isReporting() && minutes > 0 && late) {
            val started = System.currentTimeMillis()
            LocationTracker.report(ctx, "hourly", problems)
            return if (Maintenance.lastPostMillis(ctx) >= started) Result.success() else Result.retry()
        }
        EventLog.add(ctx, if (problems.isEmpty()) LogKind.REPORT else LogKind.PROBLEM, "Hourly check: " + (if (problems.isEmpty()) "OK" else problems.joinToString()))
        return Result.success()
    }
}
