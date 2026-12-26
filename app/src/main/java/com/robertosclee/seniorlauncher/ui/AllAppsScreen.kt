package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.actions.AppCache
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.i18n.Strings

/**
 * Simple full-screen list of the installed apps, 4 per row, with a big Back bar. Holding the icon in that bar
 * for 3 seconds lets the one who looks after the phone choose which apps are listed.
 */
@Composable
fun AllAppsScreen(
    config: LauncherConfig,
    strings: Strings,
    onUpdate: ((LauncherConfig) -> LauncherConfig) -> Unit,
    onClose: () -> Unit,
) {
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
    // Room for two lines in any script: Chinese and Thai lines are higher than Latin ones.
    val labelStyle = LocalTextStyle.current.copy(fontSize = 14.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
    val measurer = rememberTextMeasurer()
    val labelHeight = with(LocalDensity.current) { measurer.measure("Ag國ที่\nAg國ที่", labelStyle).size.height.toDp() }
    var choosing by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().screenBackground()) {
        Row(
            Modifier.fillMaxWidth().panelBackground(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).clickable(onClick = onClose).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = Ink, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Text(strings.back + "   ·   " + strings.allApps, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            // Only once the apps are known: the ticks start from what is listed now.
            if (all != null) ChooseAppsIcon(strings, onHeld = { choosing = true })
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
                    // Always room for two lines, so that every button is equally high.
                    Text(
                        app.label,
                        color = Ink,
                        style = labelStyle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.height(labelHeight),
                    )
                }
            }
        }
    }

    if (choosing) {
        MultiAppPickerDialog(
            strings = strings,
            initial = apps.map { it.packageName }.toSet(),
            onSave = { chosen ->
                choosing = false
                onUpdate { it.withListedApps(chosen, all.orEmpty().map { app -> app.packageName }) }
            },
            onDismiss = { choosing = false },
        )
    }
}

/** Hold it for 3 seconds, while a ring fills up around it. A short tap only tells to hold it. */
@Composable
private fun ChooseAppsIcon(strings: Strings, onHeld: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val held by rememberUpdatedState(onHeld)
    val hint by rememberUpdatedState(strings.holdToChooseApps)
    var holding by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        if (holding) 1f else 0f,
        if (holding) tween(HOLD_MS.toInt(), easing = LinearEasing) else snap(),
        label = "chooseAppsHold",
    )
    Box(
        Modifier
            .size(68.dp)
            .semantics {
                role = Role.Button
                contentDescription = strings.chooseAllApps
                onClick { held(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    holding = true
                    try {
                        // Wrapped so "held 3 s" (timeout) and "finger slid off" (cancel) differ.
                        val result = withTimeoutOrNull(HOLD_MS) { listOf(waitForUpOrCancellation()) }
                        when {
                            result == null -> {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                held()
                            }
                            result[0] != null -> Toast.makeText(context, hint, Toast.LENGTH_LONG).show()
                        }
                    } finally {
                        holding = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Checklist, null, tint = Ink, modifier = Modifier.size(34.dp))
        if (holding) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.size(56.dp),
                color = Ink,
                trackColor = Color.Transparent,
            )
        }
    }
}

private const val HOLD_MS = 3_000L

/** Lists only [chosen] on the Apps screen, or every app (also ones installed later) when all of [installed] are chosen. */
internal fun LauncherConfig.withListedApps(chosen: Set<String>, installed: Collection<String>): LauncherConfig =
    copy(allAppsOnlySelected = !chosen.containsAll(installed), allAppsSelected = chosen.toList())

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
