package com.robertosclee.seniorlauncher.ui

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.database.ContentObserver
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.material.icons.filled.BatteryAlert
import com.robertosclee.seniorlauncher.config.LauncherConfig
import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.AirplanemodeInactive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DoNotDisturbOff
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SignalCellularOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.robertosclee.seniorlauncher.background.DoNotDisturb
import com.robertosclee.seniorlauncher.background.Maintenance
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Online = Color(0xFF43A047) // battery fill
private val Offline = Color(0xFFE53935)

data class PhoneStatus(
    val wifiEnabled: Boolean = true,
    val wifiConnected: Boolean = false,
    val mobileDataEnabled: Boolean = true,
    val airplaneMode: Boolean = false,
    val online: Boolean = true,
    val batteryPercent: Int = -1,
    val charging: Boolean = false,
)

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
private fun readStatus(ctx: Context): PhoneStatus {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
    val battery = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    return PhoneStatus(
        wifiEnabled = wm.isWifiEnabled,
        wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
        mobileDataEnabled = runCatching { tm.isDataEnabled }.getOrDefault(true),
        airplaneMode = Maintenance.isAirplaneMode(ctx),
        online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
        batteryPercent = if (level >= 0) level * 100 / scale else -1,
        charging = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0,
    )
}

@Composable
fun rememberPhoneStatus(): PhoneStatus {
    val context = LocalContext.current
    val status by produceState(PhoneStatus()) {
        while (true) {
            value = runCatching { readStatus(context) }.getOrDefault(value)
            delay(3_000)
        }
    }
    return status
}

/** Opens the system panel with the Wi-Fi and mobile-data switches. */
fun openInternetPanel(ctx: Context) {
    val intent = if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
    else Intent(Settings.ACTION_WIRELESS_SETTINGS)
    runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Opens the system screen with the airplane mode switch. */
private fun openAirplaneSettings(ctx: Context) {
    val intent = Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
    runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Switch Wi-Fi on ourselves if possible; otherwise (or for mobile data) open the switches. */
private fun reconnect(ctx: Context, status: PhoneStatus, mobile: Boolean) {
    if (!mobile && !status.wifiEnabled && Maintenance.ensureWifiOn(ctx, force = true) == null &&
        !Maintenance.isAirplaneMode(ctx)
    ) return
    openInternetPanel(ctx)
}

/** True while "USB debugging" is on in the phone's developer options. */
@Composable
private fun rememberUsbDebugging(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun isOn() = Settings.Global.getInt(resolver, Settings.Global.ADB_ENABLED, 0) != 0
    var on by remember { mutableStateOf(isOn()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { on = isOn() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ADB_ENABLED), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return on
}

/**
 * Top bar: Wi-Fi, mobile data (coloured = online, red = not), airplane mode (red = on), battery and
 * Do Not Disturb (red = on).
 * The clock is a card below.
 * While USB debugging is on there is also a shortcut to the settings, without PIN.
 */
@Composable
fun StatusHeader(strings: Strings, config: LauncherConfig, onOpenSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().headerBackground().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusIcons(strings, config, Modifier.weight(1f))
        if (rememberUsbDebugging()) {
            Row(Modifier.padding(start = 12.dp).clickable(onClick = onOpenSettings), verticalAlignment = Alignment.CenterVertically) {
                Text("USB", color = dimInk(Color.LightGray), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.Settings, strings.settings, tint = Ink, modifier = Modifier.size(36.dp))
            }
        }
    }
}

/** The icons at the start of the top bar. The gaps shrink on a narrow screen, so the icons always fit. */
@Composable
private fun StatusIcons(strings: Strings, config: LauncherConfig, modifier: Modifier) {
    val context = LocalContext.current
    val onlineColor = legible(Color(config.onlineColor))
    val status = rememberPhoneStatus()

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val gap = @Composable { Spacer(Modifier.weight(1f, fill = false).width(28.dp)) }
        Icon(
            if (status.wifiEnabled) Icons.Filled.Wifi else Icons.Filled.WifiOff,
            contentDescription = strings.wifiLabel,
            tint = if (status.wifiConnected) onlineColor else Offline,
            modifier = Modifier.size(36.dp).clickable { reconnect(context, status, mobile = false) },
        )
        gap()
        Icon(
            if (status.mobileDataEnabled) Icons.Filled.SignalCellularAlt else Icons.Filled.SignalCellularOff,
            contentDescription = strings.mobileLabel,
            tint = if (status.mobileDataEnabled) onlineColor else Offline,
            modifier = Modifier.size(36.dp).clickable { reconnect(context, status, mobile = true) },
        )
        gap()
        Icon(
            if (status.airplaneMode) Icons.Filled.AirplanemodeActive else Icons.Filled.AirplanemodeInactive,
            contentDescription = strings.airplaneLabel,
            tint = if (status.airplaneMode) Offline else dimInk(Color.LightGray),
            modifier = Modifier.size(36.dp).clickable { openAirplaneSettings(context) },
        )
        gap()
        BatteryIcon(status.batteryPercent, status.charging)
        gap()
        DoNotDisturbIcon(strings)
    }
}

/** True while the phone's Do Not Disturb is on, whoever switched it on. */
@Composable
private fun rememberDoNotDisturb(): Boolean {
    val context = LocalContext.current
    var on by remember { mutableStateOf(DoNotDisturb.isOn(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) { on = DoNotDisturb.isOn(ctx) }
        }
        val filter = IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED) // system broadcast only
        on = DoNotDisturb.isOn(context)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return on
}

/** A tap switches Do Not Disturb, or opens the phone's own screen for it when the phone does not let the app do that. */
@Composable
private fun DoNotDisturbIcon(strings: Strings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val on = rememberDoNotDisturb()
    Icon(
        if (on) Icons.Filled.DoNotDisturbOn else Icons.Filled.DoNotDisturbOff,
        contentDescription = strings.dndLabel,
        tint = if (on) Offline else dimInk(Color.LightGray),
        modifier = Modifier.size(36.dp).clickable {
            scope.launch {
                val done = DoNotDisturb.switch(context, !on)
                val text = if (!done) strings.dndByHand else if (on) strings.dndOff else strings.dndOn
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                if (!done) DoNotDisturb.openSettings(context)
            }
        },
    )
}

@Composable
private fun BatteryIcon(percent: Int, charging: Boolean) {
    val fillColor = when {
        percent < 0 -> Color.Gray
        percent <= 15 -> Offline
        percent <= 30 -> Color(0xFFFFA000)
        LocalSkin.current.mono -> if (LocalSkin.current.light) MonoFill else MonoFillDark
        else -> Online
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(58.dp)
                .height(30.dp)
                .border(2.dp, Ink, RoundedCornerShape(5.dp))
                .padding(3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth((percent.coerceIn(0, 100) / 100f).coerceAtLeast(0.04f))
                    .background(fillColor, RoundedCornerShape(2.dp)),
            )
            Text(
                if (percent >= 0) "$percent%" else "?",
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(Modifier.width(4.dp).height(12.dp).background(Ink, RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)))
        if (charging) Icon(Icons.Filled.Bolt, null, tint = legible(Color(0xFFFFEB3B)), modifier = Modifier.size(24.dp))
    }
}

/** Big red bar while the phone has no working internet. Tapping tries to reconnect. */
@Composable
fun OfflineBanner(strings: Strings) {
    val context = LocalContext.current
    val status = rememberPhoneStatus()
    if (status.online) return
    Row(
        Modifier
            .fillMaxWidth()
            .background(Offline)
            .clickable { reconnect(context, status, mobile = status.wifiEnabled) }
            .padding(12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.WifiOff, null, tint = Color.White, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(10.dp))
        Text(strings.offline, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

/** Big orange bar when the battery is low and not charging. */
@Composable
fun LowBatteryBanner(strings: Strings, limit: Int) {
    val status = rememberPhoneStatus()
    if (limit <= 0 || status.batteryPercent < 0 || status.charging || status.batteryPercent > limit) return
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFEF6C00)).padding(12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.BatteryAlert, null, tint = Color.White, modifier = Modifier.size(36.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            "${strings.lowBattery} (${status.batteryPercent}%)",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
