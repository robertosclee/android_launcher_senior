package com.robertosclee.seniorlauncher

import android.app.Application
import com.robertosclee.seniorlauncher.background.GuardianService
import com.robertosclee.seniorlauncher.background.Scheduler
import com.robertosclee.seniorlauncher.config.ConfigRepository

class SeniorLauncherApp : Application() {
    lateinit var configRepository: ConfigRepository
        private set

    override fun onCreate() {
        super.onCreate()
        configRepository = ConfigRepository(this)
        Scheduler.scheduleHourly(this)
        GuardianService.start(this)
    }
}
