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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern
import com.robertosclee.seniorlauncher.photos.PhotoPicker
import com.robertosclee.seniorlauncher.photos.PhotoSource
import com.robertosclee.seniorlauncher.photos.SharedAlbums
import com.robertosclee.seniorlauncher.photos.SharedPhoto
import com.robertosclee.seniorlauncher.photos.SlidePhoto
import com.robertosclee.seniorlauncher.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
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
    val timeFormat = timePattern(LocalUse24Hour.current, strings.locale)

    val scale = LocalTextScale.current
    val gap = config.tileSpacing.dp

    val clockCard: @Composable (Modifier) -> Unit = { ClockCard(config, strings, now, flip, onClockHeld, it) }

    // ---- current weather ----
    val weatherCard: @Composable (Modifier) -> Unit = { modifier ->
        val weatherTitle = current?.let { "${Math.round(it.temperatureC)}°" } ?: ""
        FlipCard(
            armed = flip.isArmed(ID_WEATHER),
            background = weatherColor(current?.weatherCode, wet = false),
            modifier = modifier,
            onClick = { if (flip.tap(ID_WEATHER)) openApp(context, config.weatherAppPackage, null, strings) },
            back = { FlipBack(current?.let { weatherIcon(it.weatherCode) } ?: Icons.Filled.Cloud, weatherTitle, strings.tapAgainOpen) },
        ) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        current?.let { weatherIcon(it.weatherCode) } ?: Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = legible(Color(0xFFFFD54F)),
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        current?.let { "${Math.round(it.temperatureC)}°" } ?: "–",
                        color = Ink,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Text(
                    current?.let { strings.weatherText(it.weatherCode) } ?: strings.weatherUnavailable,
                    color = Ink,
                    fontSize = 16.sp,
                    maxLines = 2,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

    }

    // ---- rain in the next 3 hours ----
    val rainCard: @Composable (Modifier) -> Unit = { modifier ->
        val rainText = when {
            rain == null -> strings.weatherUnavailable
            rain.rainingNow -> strings.rainNow
            rain.rainStartsAtMillis != null ->
                strings.rainIn.format(duration(strings, rain.rainStartsAtMillis - now), formatTime(rain.rainStartsAtMillis, timeFormat, strings.locale))
            else -> strings.noRain
        }
        val wet = rain?.rainStartsAtMillis != null
        val ageMin = state?.updatedAtMillis?.takeIf { it > 0 }?.let { ((now - it) / 60_000).toInt() }
        FlipCard(
            armed = flip.isArmed(ID_RAIN),
            background = rainColor(rain, current?.weatherCode),
            modifier = modifier,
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
                        tint = legible(if (wet) Color(0xFFB3E5FC) else Color(0xFFFFD54F)),
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        rainText,
                        color = Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        lineHeight = 17.sp,
                    )
                }
                if (ageMin != null) Text(
                    if (ageMin < 1) strings.updatedJustNow else strings.updatedAgo.format(ageMin),
                    color = Ink.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                )
                RainGraph(rain?.points.orEmpty(), Modifier.fillMaxWidth().weight(1f).padding(top = 2.dp))
            }
        }
    }

    if (config.showWeather && scale >= LARGE_TEXT) {
        // Big letters: the rain card moves to a row of its own.
        val height = 124.dp * (1 + (scale - 1) / 2)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            CardRow(height, gap) {
                clockCard(Modifier.weight(1.15f).fillMaxHeight())
                weatherCard(Modifier.weight(1f).fillMaxHeight())
            }
            CardRow(height, gap) { rainCard(Modifier.weight(1f).fillMaxHeight()) }
        }
    } else CardRow(124.dp * scale.coerceAtLeast(1f), gap) {
        clockCard(Modifier.weight(1.15f).fillMaxHeight())
        if (config.showWeather) {
            weatherCard(Modifier.weight(1f).fillMaxHeight())
            rainCard(Modifier.weight(1.85f).fillMaxHeight())
        }
    }
}

/** Cards next to each other, all [height] high. */
@Composable
private fun CardRow(height: Dp, gap: Dp, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(gap), content = content)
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
    val use24Hour = LocalUse24Hour.current
    // The 12-hour clock has AM/PM next to the (then short) weekday, so the time itself stays big.
    val dayFormat = remember(strings.locale, use24Hour) { SimpleDateFormat(if (use24Hour) "EEEE" else "EEE · a", strings.locale) }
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
        back = { FlipBack(Icons.Filled.Alarm, formatTime(now, timePattern(use24Hour, strings.locale), strings.locale), strings.tapAgainOpen) },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
            val width = maxWidth
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ClockText(formatTime(now, if (use24Hour) "HH:mm" else "h:mm", strings.locale), width)
                Text(dayFormat.format(date), color = Ink, fontSize = 15.sp, maxLines = 1)
                Text(dateFormat.format(date), color = dimInk(Color.LightGray), fontSize = 15.sp, maxLines = 1)
            }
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
    val pattern = if (LocalUse24Hour.current) "HH:mm" else "h:mm"
    val hourLabels = remember(now / 60_000, pattern) {
        (0..3).map { formatTime(now + it * 3_600_000L, pattern, java.util.Locale.ROOT) }
    }
    val ink = Ink
    val barColor = legible(Color(0xFFB3E5FC))
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width
            val h = size.height
            drawLine(ink.copy(alpha = 0.6f), Offset(0f, h), Offset(w, h), strokeWidth = 2f)
            for (i in 1..2) {
                val x = w * i / 3f
                drawLine(ink.copy(alpha = 0.3f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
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
                    color = barColor,
                    topLeft = Offset(x0, h * (1 - frac)),
                    size = Size((x1 - x0 - 1f).coerceAtLeast(1f), h * frac),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            hourLabels.forEach { Text(it, color = Ink.copy(alpha = 0.8f), fontSize = 11.sp) }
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

/** Random photos from the chosen folders and shared albums. First tap: where/when it was taken. Second tap: open it. */
@Composable
fun PhotoSlideshow(config: LauncherConfig, strings: Strings, flip: FlipState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var currentUri by remember { mutableStateOf<Uri?>(null) }
    var currentShared by remember { mutableStateOf<SharedPhoto?>(null) }
    var empty by remember { mutableStateOf(false) }
    val armed = flip.isArmed(ID_PHOTO)
    val armedNow by rememberUpdatedState(armed)

    LaunchedEffect(config.photoFolders, config.photoAlbums, config.photoPreferRecent, config.photoIntervalSeconds) {
        val folders = config.photoFolders.map(Uri::parse)
        if (!config.hasPhotos()) { empty = true; return@LaunchedEffect }
        val albums = withContext(Dispatchers.IO) { SharedAlbums.get(context) }
        var files = emptyList<SlidePhoto>()
        var listedAt = 0L
        var downloadsFrom = 0L
        while (true) {
            // Re-read the folders every 10 minutes so newly added photos show up.
            if (files.isEmpty() || System.currentTimeMillis() - listedAt > 10 * 60_000) {
                files = folders.flatMap { PhotoSource.listImages(context, it) }.distinctBy { it.id }
                listedAt = System.currentTimeMillis()
            }
            // Without Wi-Fi, or just after a failed download, only the shared photos that are already on the phone.
            val shared = withContext(Dispatchers.IO) {
                val all = System.currentTimeMillis() >= downloadsFrom && albums.canDownload()
                val here = if (all) emptySet() else albums.downloaded()
                albums.photos(config.photoAlbums).filter { all || it.id in here }.map { SlidePhoto(it.id, it.added, shared = it) }
            }
            val photos = files + shared
            empty = photos.isEmpty()
            // The list of an album that was just added comes in soon.
            if (photos.isEmpty()) { delay(if (config.photoAlbums.isEmpty()) 60_000 else 5_000); continue }
            val photo = PhotoPicker.pick(context, photos, config.photoPreferRecent)
            val uri = photo.uri ?: photo.shared?.let { albums.open(it) }
            if (uri == null) {
                downloadsFrom = System.currentTimeMillis() + 60_000
                delay(500)
                continue
            }
            val bmp = PhotoSource.load(context, uri, 1280)
            if (bmp == null) { delay(500); continue }
            bitmap = bmp
            currentShared = photo.shared
            currentUri = uri
            delay(config.photoIntervalSeconds.coerceAtLeast(3) * 1000L)
            while (armedNow) delay(500) // keep this photo while it is turned around
        }
    }

    // Where and when the photo on screen was taken (read when the card is turned).
    val info by produceState<PhotoInfo?>(null, armed, currentUri) {
        value = null
        val uri = currentUri
        if (armed && uri != null) {
            value = currentShared?.let { PhotoSource.info(it) } ?: PhotoSource.info(context, uri, strings.locale)
        }
    }
    val datePattern = "dd-MM-yyyy " + timePattern(LocalUse24Hour.current, strings.locale)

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
                Text(i.place, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
            }
            if (i?.takenMillis != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CalendarMonth, null, tint = Ink, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(6.dp))
                Text(formatTime(i.takenMillis, datePattern, strings.locale), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Text(strings.tapAgainOpen, color = Ink, fontSize = 16.sp, textAlign = TextAlign.Center)
        },
    ) {
        if (empty || bitmap == null) {
            Text(
                if (empty) strings.noPhotos else "",
                color = Ink,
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
                        colorFilter = LocalSkin.current.imageFilter,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
