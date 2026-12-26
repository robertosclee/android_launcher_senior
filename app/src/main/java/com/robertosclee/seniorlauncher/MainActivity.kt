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
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import com.robertosclee.seniorlauncher.ui.colorBehindSystemBars
import com.robertosclee.seniorlauncher.ui.keepClearOfSystemBars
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
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
            // The background service starts what it can now do: location, step counter.
            if (answers.values.any { it }) GuardianService.start(this, permissionsChanged = true)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as SeniorLauncherApp).configRepository

        val missing = PERMISSIONS.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) permissionRequest.launch(missing.toTypedArray())
        keepClearOfSystemBars()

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
                        onUpdate = repo::update,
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
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        colorBehindSystemBars(skin.background.toArgb(), skin.header.toArgb())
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

    private companion object {
        val PERMISSIONS = buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_CALENDAR)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.ANSWER_PHONE_CALLS)
            add(Manifest.permission.CAMERA) // SOS photos
            // To read where a photo was taken.
            add(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT >= 29) {
                add(Manifest.permission.ACCESS_MEDIA_LOCATION)
                add(Manifest.permission.ACTIVITY_RECOGNITION) // step counter
            }
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
