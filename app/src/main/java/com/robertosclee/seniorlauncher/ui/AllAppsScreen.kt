package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import com.robertosclee.seniorlauncher.actions.AppCache
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.i18n.Strings

/** Simple full-screen list of every installed app, 4 per row, with a big Back bar. */
@Composable
fun AllAppsScreen(config: LauncherConfig, strings: Strings, onClose: () -> Unit) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { APP_ICON_SIZE.roundToPx() }
    // Show the cached list at once; re-read in the background for newly installed / removed apps.
    LaunchedEffect(Unit) { AppCache.refresh(context, iconPx) }
    val all by AppCache.apps.collectAsState()
    val apps = remember(all, config.allAppsOnlySelected, config.allAppsSelected) {
        val list = all.orEmpty()
        if (config.allAppsOnlySelected) list.filter { it.packageName in config.allAppsSelected } else list
    }
    // App names need some room around them, also when the tiles are close together.
    val gap = config.tileSpacing.dp.coerceAtLeast(8.dp)
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().screenBackground()) {
        Row(
            Modifier.fillMaxWidth().panelBackground().clickable(onClick = onClose).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = Ink, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Text(strings.back + "   ·   " + strings.allApps, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        if (all != null && apps.isEmpty()) {
            Text(
                strings.noAppsChosen,
                color = Ink,
                fontSize = 24.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(apps, key = { it.packageName }) { app ->
                val icon = rememberAppIcon(app.packageName, iconPx)
                Column(
                    Modifier
                        .keyTile(Color(0xFF2E2E2E))
                        .clickable {
                            TileLauncher.launchApp(context, app.packageName, strings)?.let {
                                Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                            }
                            onClose()
                        }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (icon != null) Image(icon, null, Modifier.size(56.dp), colorFilter = LocalSkin.current.imageFilter) else Spacer(Modifier.size(56.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        app.label,
                        color = Ink,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Size the app icons are drawn at (and cached for). */
val APP_ICON_SIZE: Dp = 56.dp

/** App icon from [AppCache]; drawn on a background thread when not cached yet. */
@Composable
fun rememberAppIcon(packageName: String, iconPx: Int): ImageBitmap? {
    val context = LocalContext.current
    val icon by produceState(AppCache.cachedIcon(packageName), packageName, iconPx) {
        if (value == null) value = AppCache.icon(context, packageName, iconPx)
    }
    return icon
}
