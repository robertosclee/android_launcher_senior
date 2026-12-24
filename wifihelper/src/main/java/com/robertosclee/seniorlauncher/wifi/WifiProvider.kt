package com.robertosclee.seniorlauncher.wifi

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Binder
import android.os.Bundle

/**
 * Switches Wi-Fi on for the launcher. A provider, because a call to it starts this app for a moment
 * also when the launcher is in the background, and gives the answer right back.
 */
class WifiProvider : ContentProvider() {

    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        val same = ctx.packageManager.checkSignatures(Binder.getCallingUid(), android.os.Process.myUid())
        if (same != PackageManager.SIGNATURE_MATCH) throw SecurityException("Only for Senior Launcher")
        if (method != "on") return null
        val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val ok = wifi.setWifiEnabled(true)
        return Bundle().apply { putBoolean("ok", ok) }
    }

    // There is no data.
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?) = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
}
