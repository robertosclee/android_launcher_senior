package com.robertosclee.seniorlauncher.background

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * The small second app that switches Wi-Fi on (module wifihelper). Android 10+ no longer lets the launcher
 * do that itself, because it targets a recent Android for its silent updates.
 */
object WifiHelper {
    const val PACKAGE = "com.robertosclee.seniorlauncher.wifi"
    private const val ASSET = "wifi-helper.apk"

    fun isInstalled(ctx: Context): Boolean =
        runCatching { ctx.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    fun switchOn(ctx: Context): Boolean = runCatching {
        ctx.contentResolver.call(Uri.parse("content://$PACKAGE"), "on", null, null)?.getBoolean("ok") == true
    }.getOrDefault(false)

    /** Installs the copy that is packed inside the launcher; Android asks to confirm. */
    fun install(ctx: Context) {
        val apk = File(ctx.cacheDir, ASSET)
        ctx.assets.open(ASSET).use { input -> apk.outputStream().use { input.copyTo(it) } }
        Updater.installApk(ctx, apk, silent = false, packageName = PACKAGE)
    }
}
