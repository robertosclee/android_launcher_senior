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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Place
import androidx.compose.runtime.rememberUpdatedState
import com.robertosclee.seniorlauncher.photos.PhotoInfo
import androidx.compose.material.icons.filled.Alarm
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
import kotlinx.coroutines.withTimeoutOrNull
import android.provider.AlarmClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.produceState
import androidx.compose.ui.input.pointer.pointerInput
import java.text.SimpleDateFormat
import java.util.Date

private const val GOOGLE_PHOTOS = "com.google.android.apps.photos"
private val BUIENRADAR_APPS = listOf("nl.rtl.buienradar", "nl.buienradar")

/**
 * Top row: clock + date card, current weather card and a rain card with a 3-hour graph.
 * Like the tiles, each card turns around on the first tap and opens its app on the second.
 * Holding the clock for 3 seconds opens the launcher settings. Card colours follow the sky.
 */
@Composable
fun WeatherPanel(config: LauncherConfig, strings: Strings, flip: FlipState, onClockHeld: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(WeatherRepository.readCache(context)) }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }

    if (config.showWeather) LaunchedEffect(config.useDeviceLocation, config.latitude, config.longitude) {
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

    Row(Modifier.fillMaxWidth().height(124.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ClockCard(config, strings, now, flip, onClockHeld, Modifier.weight(if (config.showWeather) 1.15f else 1f).fillMaxHeight())
        if (!config.showWeather) return@Row

        // ---- current weather ----
        val weatherTitle = current?.let { "${Math.round(it.temperatureC)}° ${strings.weatherText(it.weatherCode)}" } ?: ""
        FlipCard(
            armed = flip.isArmed(ID_WEATHER),
            background = weatherColor(current?.weatherCode, wet = false),
            modifier = Modifier.weight(1f).fillMaxHeight(),
            onClick = { if (flip.tap(ID_WEATHER)) openApp(context, config.weatherAppPackage, null, strings) },
            back = { FlipBack(current?.let { weatherIcon(it.weatherCode) } ?: Icons.Filled.Cloud, weatherTitle, strings.tapAgainOpen) },
        ) {
            Column(
                Modifier.fillMaxSize().padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        current?.let { weatherIcon(it.weatherCode) } ?: Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        current?.let { "${Math.round(it.temperatureC)}°" } ?: "–",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    current?.let { strings.weatherText(it.weatherCode) } ?: strings.weatherUnavailable,
                    color = Color.White,
                    fontSize = 16.sp,
                    maxLines = 2,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // ---- rain in the next 3 hours ----
        val rainText = when {
            rain == null -> strings.weatherUnavailable
            rain.rainingNow -> strings.rainNow
            rain.rainStartsAtMillis != null ->
                strings.rainIn.format(duration(strings, rain.rainStartsAtMillis - now), timeFormat.format(Date(rain.rainStartsAtMillis)))
            else -> strings.noRain
        }
        val wet = rain?.rainStartsAtMillis != null
        val ageMin = state?.updatedAtMillis?.takeIf { it > 0 }?.let { ((now - it) / 60_000).toInt() }
        FlipCard(
            armed = flip.isArmed(ID_RAIN),
            background = rainColor(rain, current?.weatherCode),
            modifier = Modifier.weight(1.85f).fillMaxHeight(),
            onClick = {
                if (flip.tap(ID_RAIN)) {
                    val pkg = config.rainAppPackage
                        ?: BUIENRADAR_APPS.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }
                    openApp(context, pkg, "https://www.buienradar.nl", strings)
                }
            },
            back = { FlipBack(if (wet) Icons.Filled.Umbrella else Icons.Filled.WbSunny, rainText, strings.tapAgainOpen) },
        ) {
            Column(Modifier.fillMaxSize().padding(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (wet) Icons.Filled.Umbrella else Icons.Filled.WbSunny,
                        contentDescription = null,
                        tint = if (wet) Color(0xFFB3E5FC) else Color(0xFFFFD54F),
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        rainText,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        lineHeight = 17.sp,
                    )
                }
                if (ageMin != null) Text(
                    if (ageMin < 1) strings.updatedJustNow else strings.updatedAgo.format(ageMin),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                )
                RainGraph(rain?.points.orEmpty(), Modifier.fillMaxWidth().weight(1f).padding(top = 2.dp))
            }
        }
    }
}

const val ID_CLOCK = "__clock__"
const val ID_WEATHER = "__weather__"
const val ID_RAIN = "__rain__"
const val ID_PHOTO = "__photo__"

/** "45 min" / "1 h 20 min" (in the chosen language). */
private fun duration(strings: Strings, millis: Long): String {
    val minutes = (millis / 60_000).coerceAtLeast(1).toInt()
    return if (minutes < 60) strings.durMin.format(minutes)
    else strings.durHourMin.format(minutes / 60, minutes % 60)
}

/** Big clock, weekday and date (dd-MM-yyyy). Tap twice: alarm clock. Hold 3 s: launcher settings. */
@Composable
private fun ClockCard(config: LauncherConfig, strings: Strings, now: Long, flip: FlipState, onHeld: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val timeFormat = remember { SimpleDateFormat("HH:mm", java.util.Locale.ROOT) }
    val dayFormat = remember(strings.locale) { SimpleDateFormat("EEEE", strings.locale) }
    val dateFormat = remember { SimpleDateFormat("dd-MM-yyyy", java.util.Locale.ROOT) }
    val date = Date(now)
    FlipCard(
        armed = flip.isArmed(ID_CLOCK),
        background = DarkCard,
        onClick = null,
        modifier = modifier.pointerInput(config.clockAppPackage, flip) {
            awaitEachGesture {
                awaitFirstDown()
                // Wrapped so "held 3 s" (timeout) and "finger slid off" (cancel) differ.
                val result = withTimeoutOrNull(3_000) { listOf(waitForUpOrCancellation()) }
                when {
                    result == null -> onHeld()
                    result[0] != null -> if (flip.tap(ID_CLOCK)) openClock(context, config.clockAppPackage)
                }
            }
        },
        back = { FlipBack(Icons.Filled.Alarm, timeFormat.format(date), strings.tapAgainOpen) },
    ) {
        Column(
            Modifier.fillMaxSize().padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(timeFormat.format(date), color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp, maxLines = 1)
            Text(dayFormat.format(date), color = Color.White, fontSize = 15.sp, maxLines = 1)
            Text(dateFormat.format(date), color = Color.LightGray, fontSize = 15.sp, maxLines = 1)
        }
    }
}

/** A short tap on the clock opens the alarm clock (or the app chosen in settings). */
private fun openClock(ctx: android.content.Context, packageName: String?) {
    val intent = packageName?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
        ?: Intent(AlarmClock.ACTION_SHOW_ALARMS)
    runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private val SunColor = Color(0xFFE65100)     // warm orange
private val PartlyColor = Color(0xFF1565C0)  // blue sky
private val CloudColor = Color(0xFF455A64)   // grey
private val RainColor = Color(0xFF0D47A1)    // deep blue
private val StormColor = Color(0xFF4A148C)   // purple
private val SnowColor = Color(0xFF546E7A)

private fun weatherColor(code: Int?, wet: Boolean): Color = when {
    code == null -> DarkCard
    code in 95..99 -> StormColor
    wet || code in 51..67 || code in 80..82 -> RainColor
    code in 71..77 || code == 85 || code == 86 -> SnowColor
    code == 0 || code == 1 -> SunColor
    code == 2 -> PartlyColor
    else -> CloudColor
}

/** Rain card: deep blue when it rains (soon), else the colour of the current sky. */
private fun rainColor(rain: com.robertosclee.seniorlauncher.weather.RainOutlook?, code: Int?): Color = when {
    rain == null -> DarkCard
    rain.rainingNow -> RainColor
    rain.rainStartsAtMillis != null -> Color(0xFF1976D2)
    else -> weatherColor(code, wet = false).let { if (it == RainColor) CloudColor else it }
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
            drawLine(Color.White.copy(alpha = 0.6f), Offset(0f, h), Offset(w, h), strokeWidth = 2f)
            for (i in 1..2) {
                val x = w * i / 3f
                drawLine(Color.White.copy(alpha = 0.3f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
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
                    color = Color(0xFFB3E5FC),
                    topLeft = Offset(x0, h * (1 - frac)),
                    size = Size((x1 - x0 - 1f).coerceAtLeast(1f), h * frac),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            hourLabels.forEach { Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp) }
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

/** Random photos from the chosen folders. First tap: where/when it was taken. Second tap: open it. */
@Composable
fun PhotoSlideshow(config: LauncherConfig, strings: Strings, flip: FlipState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var currentUri by remember { mutableStateOf<Uri?>(null) }
    var empty by remember { mutableStateOf(false) }
    val armed = flip.isArmed(ID_PHOTO)
    val armedNow by rememberUpdatedState(armed)

    LaunchedEffect(config.photoFolders, config.photoIntervalSeconds) {
        val folders = config.photoFolders.map(Uri::parse)
        if (folders.isEmpty()) { empty = true; return@LaunchedEffect }
        var photos = emptyList<Uri>()
        var listedAt = 0L
        while (true) {
            // Re-read the folders every 10 minutes so newly added photos show up.
            if (photos.isEmpty() || System.currentTimeMillis() - listedAt > 10 * 60_000) {
                photos = folders.flatMap { PhotoSource.listImages(context, it) }.distinct()
                listedAt = System.currentTimeMillis()
            }
            empty = photos.isEmpty()
            if (photos.isEmpty()) { delay(60_000); continue }
            val uri = PhotoSource.pickRandom(context, photos)
            val bmp = PhotoSource.load(context, uri, 1280)
            if (bmp == null) { delay(500); continue }
            bitmap = bmp
            currentUri = uri
            delay(config.photoIntervalSeconds.coerceAtLeast(3) * 1000L)
            while (armedNow) delay(500) // keep this photo while it is turned around
        }
    }

    // Where and when the photo on screen was taken (read when the card is turned).
    val info by produceState<PhotoInfo?>(null, armed, currentUri) {
        value = null
        val uri = currentUri
        if (armed && uri != null) value = PhotoSource.info(context, uri, strings.locale)
    }
    val dateFormat = remember { SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.ROOT) }

    FlipCard(
        armed = armed,
        background = Color.Black,
        modifier = modifier,
        onClick = {
            if (!flip.tap(ID_PHOTO)) return@FlipCard
            // Open the photo that is on screen, in the chosen photo app if it can show it.
            val photoApp = config.photoAppPackage
                ?: GOOGLE_PHOTOS.takeIf { context.packageManager.getLaunchIntentForPackage(it) != null }
            val uri = currentUri
            val opened = uri != null && listOf(photoApp, null).distinct().any { pkg ->
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW)
                            .setDataAndType(uri, "image/*")
                            .apply { if (pkg != null) setPackage(pkg) }
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.isSuccess
            }
            val error = if (opened) null
            else if (photoApp != null) TileLauncher.launchApp(context, photoApp, strings)
            else strings.appMissing
            error?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        },
        back = {
            val i = info
            if (i?.place != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, null, tint = Color(0xFFFF5252), modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(6.dp))
                Text(i.place, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
            }
            if (i?.takenMillis != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CalendarMonth, null, tint = Color.White, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(6.dp))
                Text(dateFormat.format(Date(i.takenMillis)), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Text(strings.tapAgainOpen, color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
        },
    ) {
        if (empty || bitmap == null) {
            Text(
                if (empty) strings.noPhotos else "",
                color = Color.White,
                fontSize = 20.sp,
                modifier = Modifier.align(Alignment.Center),
            )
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
