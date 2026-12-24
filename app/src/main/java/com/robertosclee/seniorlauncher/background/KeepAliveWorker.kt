package com.robertosclee.seniorlauncher.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.robertosclee.seniorlauncher.SeniorLauncherApp

/**
 * Hourly safety net next to [GuardianService]: restarts the service if Android killed it,
 * re-applies volume / Wi-Fi / restrictions and posts a status report if none went out
 * in the last 55 minutes.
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
        val forced = tags.contains(Scheduler.TAG_NOW)
        val due = System.currentTimeMillis() - Maintenance.lastPostMillis(ctx) > 55 * 60_000L
        if (!config.heartbeat?.url.isNullOrBlank() && (forced || (due && config.reportsEnabled))) {
            val ok = Maintenance.postStatus(ctx, config, if (forced) "manual" else "hourly", GuardianService.lastLocation, false, problems)
            return if (ok) Result.success() else Result.retry()
        }
        LastRun.save(ctx, if (problems.isEmpty()) "OK" else problems.joinToString())
        EventLog.add(ctx, if (problems.isEmpty()) LogKind.REPORT else LogKind.PROBLEM, "Hourly check: " + (if (problems.isEmpty()) "OK" else problems.joinToString()))
        return Result.success()
    }
}
