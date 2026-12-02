package com.robertosclee.seniorlauncher.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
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
import com.robertosclee.seniorlauncher.weather.WeatherState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date

private const val WEATHER_REFRESH_MS = 15 * 60 * 1000L

/** Two cards side by side: current weather, and "will it rain in the next 3 hours?". */
@Composable
fun WeatherPanel(config: LauncherConfig, strings: Strings) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<WeatherState?>(null) }

    LaunchedEffect(config.useDeviceLocation, config.latitude, config.longitude) {
        while (true) {
            val at = WeatherRepository.location(context, config)
            if (at != null) state = WeatherRepository.fetch(at)
            delay(if (at == null) 60_000 else WEATHER_REFRESH_MS)
        }
    }

    val current = state?.current
    val rain = state?.rain
    val timeFormat = remember(strings.locale) { SimpleDateFormat("HH:mm", strings.locale) }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoCard(
            icon = current?.let { weatherIcon(it.weatherCode) } ?: Icons.Filled.Cloud,
            iconTint = Color(0xFFFFB300),
            title = current?.let { "${Math.round(it.temperatureC)}°" } ?: "–",
            subtitle = current?.let { strings.weatherText(it.weatherCode) } ?: strings.weatherUnavailable,
            modifier = Modifier.weight(1f),
        )
        val rainText = when {
            rain == null -> strings.weatherUnavailable
            rain.rainingNow -> strings.rainNow
            rain.rainStartsAtMillis != null -> strings.rainAt.format(timeFormat.format(Date(rain.rainStartsAtMillis)))
            else -> strings.noRain
        }
        val wet = rain?.rainStartsAtMillis != null
        InfoCard(
            icon = if (wet) Icons.Filled.Umbrella else Icons.Filled.WbSunny,
            iconTint = if (wet) Color(0xFF1565C0) else Color(0xFF2E7D32),
            title = null,
            subtitle = rainText,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun InfoCard(
    icon: ImageVector,
    iconTint: Color,
    title: String?,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(12.dp)
            .height(72.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(48.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            if (title != null) Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = if (title != null) 16.sp else 19.sp, lineHeight = 22.sp, maxLines = 3)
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

    LaunchedEffect(config.photoFolder, config.photoIntervalSeconds) {
        val folder = config.photoFolder?.let(Uri::parse) ?: run { empty = true; return@LaunchedEffect }
        while (true) {
            // Re-read the folder every round so newly added photos show up.
            val photos = PhotoSource.listImages(context, folder).shuffled()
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
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black)
            .clickable {
                val error = if (config.photoAppPackage != null) {
                    TileLauncher.launchApp(context, config.photoAppPackage, strings)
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
