package com.robertosclee.seniorlauncher.background

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.UserManager

/** Needed so the app can be made device owner with `adb shell dpm set-device-owner`. */
class AdminReceiver : DeviceAdminReceiver()

/**
 * Normal apps cannot switch mobile data on. As device owner the launcher can instead stop
 * the user from switching it (and airplane mode / Wi-Fi) off in the first place.
 */
object DeviceOwner {

    private fun dpm(ctx: Context) = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private fun admin(ctx: Context) = ComponentName(ctx, AdminReceiver::class.java)

    fun isOwner(ctx: Context): Boolean = dpm(ctx).isDeviceOwnerApp(ctx.packageName)

    private fun restrictions(): List<String> = buildList {
        add(UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(UserManager.DISALLOW_AIRPLANE_MODE)
        if (Build.VERSION.SDK_INT >= 33) add(UserManager.DISALLOW_CHANGE_WIFI_STATE)
    }

    fun applyRestrictions(ctx: Context, lock: Boolean) {
        if (!isOwner(ctx)) return
        val dpm = dpm(ctx)
        val admin = admin(ctx)
        for (r in restrictions()) {
            if (lock) dpm.addUserRestriction(admin, r) else dpm.clearUserRestriction(admin, r)
        }
    }

    /** Gives up device-owner rights (needed before the app can be uninstalled). */
    fun release(ctx: Context) {
        if (!isOwner(ctx)) return
        applyRestrictions(ctx, lock = false)
        @Suppress("DEPRECATION")
        dpm(ctx).clearDeviceOwnerApp(ctx.packageName)
    }
}
