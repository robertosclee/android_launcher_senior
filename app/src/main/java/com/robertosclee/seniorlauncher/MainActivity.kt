package com.robertosclee.seniorlauncher

import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import com.robertosclee.seniorlauncher.ui.isDark
import com.robertosclee.seniorlauncher.ui.skinFor
import com.robertosclee.seniorlauncher.config.AppTheme
import android.Manifest
import android.app.ActivityManager
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.LaunchedEffect
import com.robertosclee.seniorlauncher.background.DeviceOwner
import com.robertosclee.seniorlauncher.config.LauncherConfig
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.robertosclee.seniorlauncher.background.GuardianService
import com.robertosclee.seniorlauncher.background.LastSeen
import com.robertosclee.seniorlauncher.background.Maintenance
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.ui.HomeScreen
import com.robertosclee.seniorlauncher.ui.SeniorTheme
import com.robertosclee.seniorlauncher.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private var showSettings by mutableStateOf(false)
    private var homePresses by mutableIntStateOf(0)

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as SeniorLauncherApp).configRepository

        permissionRequest.launch(
            arrayOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.CAMERA, // SOS photos
                "android.permission.ACCESS_MEDIA_LOCATION",
            )
        )

        setContent {
            val config by repo.config.collectAsStateWithLifecycle()
            val strings = Strings.forLanguage(config.language)
            LaunchedEffect(config.kioskMode, config.tiles) { applyKiosk(config) }
            // The settings screen always keeps the plain look, dark or light like the rest.
            val theme = if (showSettings) AppTheme.DEFAULT else config.theme
            val dark = isDark(config.colorModeOrDefault())
            LaunchedEffect(theme, dark) { colorSystemBars(theme, dark) }
            SeniorTheme(theme, dark, config.textSizePercent / 100f, config.use24Hour) {
                if (showSettings) {
                    BackHandler { showSettings = false }
                    SettingsScreen(
                        config = config,
                        strings = strings,
                        repo = repo,
                        onClose = { showSettings = false },
                    )
                } else {
                    // A launcher has nowhere to go "back" to; swallow the back button.
                    BackHandler { }
                    HomeScreen(
                        config = config,
                        strings = strings,
                        homePresses = homePresses,
                        onOpenSettings = { showSettings = true },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        LastSeen.touch(this)
        // Android 17 ignores volume changes from apps in the background, so also fix the
        // volume every time the home screen is shown (the app is in the foreground then).
        val config = (application as SeniorLauncherApp).configRepository.config.value
        Maintenance.applyVolume(this, config)
        Maintenance.ensureWifiOn(this)
        GuardianService.start(this)
        applyKiosk(config)
    }

    /** The phone's own status bar continues the theme's background, with readable icons. */
    @Suppress("DEPRECATION")
    private fun colorSystemBars(theme: AppTheme, dark: Boolean) {
        val skin = skinFor(theme, dark)
        window.setBackgroundDrawable(ColorDrawable(skin.background.toArgb()))
        window.statusBarColor = skin.header.toArgb()
        window.navigationBarColor = skin.header.toArgb()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = skin.light
            isAppearanceLightNavigationBars = skin.light
        }
    }

    /** Kiosk mode (device owner only): pin the launcher so Home/Back/recents can't leave it. */
    private fun applyKiosk(config: LauncherConfig) {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val locked = am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        if (config.kioskMode && runCatching { DeviceOwner.allowKioskApps(this, config) }.getOrDefault(false)) {
            if (!locked) runCatching { startLockTask() }
        } else if (locked) {
            runCatching { stopLockTask() }
        }
    }

    /** Pressing the Home button while in settings or contacts returns to the home screen. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            showSettings = false
            homePresses++
        }
    }
}
