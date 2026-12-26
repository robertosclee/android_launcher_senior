package com.robertosclee.seniorlauncher.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.BuildConfig
import com.robertosclee.seniorlauncher.i18n.Strings

/** GitHub sends this address on to the newest release, so it never has to change. */
internal const val LATEST_RELEASE_URL = "https://github.com/robertosclee/android_launcher_senior/releases/latest"

/** The installed version and a link to the page of the newest release. */
@Composable
internal fun AboutSettings(strings: Strings) {
    val context = LocalContext.current
    Text("${strings.currentVersion}: v${BuildConfig.VERSION_CODE}", fontSize = 16.sp, modifier = Modifier.settingSpot(strings.currentVersion))
    OutlinedButton(onClick = {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(LATEST_RELEASE_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Toast.makeText(context, strings.noBrowser, Toast.LENGTH_LONG).show() }
    }, modifier = Modifier.fillMaxWidth().settingSpot(strings.latestRelease)) { Text(strings.latestRelease, fontSize = 16.sp) }
    Text(LATEST_RELEASE_URL.removePrefix("https://"), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
