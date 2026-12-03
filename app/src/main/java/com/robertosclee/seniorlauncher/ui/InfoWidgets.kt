package com.robertosclee.seniorlauncher.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import com.robertosclee.seniorlauncher.weather.RainPoint
import kotlin.math.sqrt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.photos.PhotoSource
import com.robertosclee.seniorlauncher.weather.WeatherRepository
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date

private const val GOOGLE_PHOTOS = "com.google.android.apps.photos"
private val BUIENRADAR_APPS = listOf("nl.rtl.buienradar", "nl.buienradar")

/** Current weather (1/3) and a rain card with a 3-hour graph (2/3). Data is cached for 30 min. */
@Composable
fun WeatherPanel(config: LauncherConfig, strings: Strings) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(WeatherRepository.readCache(context)) }

    LaunchedEffect(config.useDeviceLocation, config.latitude, config.longitude) {
        while (true) {
            val at = WeatherRepository.location(context, config)
            if (at != null) state = WeatherRepository.cachedOrFetch(context, at)
            val age = System.currentTimeMillis() - (state?.updatedAtMillis ?: 0)
            delay(if (at == null) 60_000 else (WeatherRepository.CACHE_MS - age).coerceIn(60_000, WeatherRepository.CACHE_MS))
        }
    }

    val current = state?.current
    val rain = state?.rain
    val timeFormat = remember(strings.locale) { SimpleDateFormat("HH:mm", strings.locale) }

    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // ---- current weather ----
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(DarkCard)
                .clickable { openApp(context, config.weatherAppPackage, null, strings) }
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    current?.let { weatherIcon(it.weatherCode) } ?: Icons.Filled.Cloud,
                    contentDescription = null,
                    tint = Color(0xFFFFB300),
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    current?.let { "${Math.round(it.temperatureC)}°" } ?: "–",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                current?.let { strings.weatherText(it.weatherCode) } ?: strings.weatherUnavailable,
                color = Color.White,
                fontSize = 16.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
        }

        // ---- rain in the next 3 hours ----
        val rainText = when {
            rain == null -> strings.weatherUnavailable
            rain.rainingNow -> strings.rainNow
            rain.rainStartsAtMillis != null -> strings.rainAt.format(timeFormat.format(Date(rain.rainStartsAtMillis)))
            else -> strings.noRain
        }
        val wet = rain?.rainStartsAtMillis != null
        Column(
            modifier = Modifier
                .weight(2f)
                .fillMaxHeight()
                .background(DarkCard)
                .clickable {
                    val pkg = config.rainAppPackage
                        ?: BUIENRADAR_APPS.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }
                    openApp(context, pkg, "https://www.buienradar.nl", strings)
                }
                .padding(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (wet) Icons.Filled.Umbrella else Icons.Filled.WbSunny,
                    contentDescription = null,
                    tint = if (wet) Color(0xFF64B5F6) else Color(0xFF81C784),
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(rainText, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            RainGraph(rain?.points.orEmpty(), Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp))
        }
    }
}

/** Bars for the next 3 hours; thin lines mark each hour. */
@Composable
private fun RainGraph(points: List<RainPoint>, modifier: Modifier) {
    val now = System.currentTimeMillis()
    val horizon = 3 * 60 * 60 * 1000L
    val hourLabels = remember(now / 60_000) {
        val f = SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        (0..3).map { f.format(Date(now + it * 3_600_000L)) }
    }
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width
            val h = size.height
            drawLine(Color.Gray, Offset(0f, h), Offset(w, h), strokeWidth = 2f)
            for (i in 1..2) {
                val x = w * i / 3f
                drawLine(Color.DarkGray, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            }
            for ((index, p) in points.withIndex()) {
                val start = (p.t - now).coerceAtLeast(0)
                if (start > horizon) continue
                // A point lasts until the next point (5 min for radar, 1 h for the hourly forecast).
                val end = (points.getOrNull(index + 1)?.t ?: (p.t + 5 * 60_000)) - now
                val x0 = w * start / horizon
                val x1 = (w * end.coerceAtMost(horizon) / horizon).coerceAtLeast(x0 + 2f)
                // 0..5 mm/h on a square-root scale so light rain is still visible.
                val frac = sqrt(p.mm.coerceIn(0.0, 5.0) / 5.0).toFloat()
                if (frac <= 0f) continue
                drawRect(
                    color = Color(0xFF42A5F5),
                    topLeft = Offset(x0, h * (1 - frac)),
                    size = Size((x1 - x0 - 1f).coerceAtLeast(1f), h * frac),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            hourLabels.forEach { Text(it, color = Color.LightGray, fontSize = 11.sp) }
        }
    }
}

/** Opens [packageName]; if it is null or not installed, opens [fallbackUrl] (when given). */
private fun openApp(context: android.content.Context, packageName: String?, fallbackUrl: String?, strings: Strings) {
    if (packageName != null && context.packageManager.getLaunchIntentForPackage(packageName) != null) {
        TileLauncher.launchApp(context, packageName, strings)
        return
    }
    if (fallbackUrl != null) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun weatherIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Filled.WbSunny
    2 -> Icons.Filled.WbCloudy
    3 -> Icons.Filled.Cloud
    45, 48 -> Icons.Filled.Dehaze
    in 51..57 -> Icons.Filled.Grain
    in 61..67, in 80..82 -> Icons.Filled.Umbrella
    in 71..77, 85, 86 -> Icons.Filled.AcUnit
    in 95..99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.Cloud
}

/** Rotates through the photos in the chosen folder. Tapping opens the chosen photo app. */
@Composable
fun PhotoSlideshow(config: LauncherConfig, strings: Strings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var currentUri by remember { mutableStateOf<Uri?>(null) }
    var empty by remember { mutableStateOf(false) }

    LaunchedEffect(config.photoFolders, config.photoIntervalSeconds) {
        val folders = config.photoFolders.map(Uri::parse)
        if (folders.isEmpty()) { empty = true; return@LaunchedEffect }
        while (true) {
            // Re-read the folders every round so newly added photos show up.
            val photos = folders.flatMap { PhotoSource.listImages(context, it) }.distinct().shuffled()
            empty = photos.isEmpty()
            if (photos.isEmpty()) { delay(60_000); continue }
            for (uri in photos) {
                val bmp = PhotoSource.load(context, uri, 1280) ?: continue
                bitmap = bmp
                currentUri = uri
                delay(config.photoIntervalSeconds.coerceAtLeast(3) * 1000L)
            }
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable {
                val photoApp = config.photoAppPackage
                    ?: GOOGLE_PHOTOS.takeIf { context.packageManager.getLaunchIntentForPackage(it) != null }
                val error = if (photoApp != null) {
                    TileLauncher.launchApp(context, photoApp, strings)
                } else {
                    currentUri?.let { uri ->
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(uri, "image/*")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.exceptionOrNull()?.let { strings.appMissing }
                    }
                }
                error?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (empty || bitmap == null) {
            Text(if (empty) strings.noPhotos else "", color = Color.White, fontSize = 20.sp)
        } else {
            Crossfade(targetState = bitmap, animationSpec = tween(800), label = "photo") { bmp ->
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
