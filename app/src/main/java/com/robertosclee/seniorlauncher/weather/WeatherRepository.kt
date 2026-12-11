package com.robertosclee.seniorlauncher.weather

import com.robertosclee.seniorlauncher.UserAgent
import com.robertosclee.seniorlauncher.background.EventLog
import com.robertosclee.seniorlauncher.background.LogKind
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.robertosclee.seniorlauncher.config.LauncherConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

data class LatLon(val lat: Double, val lon: Double)

@Serializable
data class CurrentWeather(val temperatureC: Double, val weatherCode: Int, val windKmh: Double)

/** One point of the rain forecast: time (epoch ms) and intensity in mm/h. */
@Serializable
data class RainPoint(val t: Long, val mm: Double)

/** When rain starts in the next 3 hours: rainStartsAtMillis null = dry. */
@Serializable
data class RainOutlook(
    val rainStartsAtMillis: Long?,
    val rainingNow: Boolean,
    val points: List<RainPoint> = emptyList(),
)

@Serializable
data class WeatherState(
    val current: CurrentWeather? = null,
    val rain: RainOutlook? = null,
    val updatedAtMillis: Long = 0,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
)

/**
 * Current weather from Open-Meteo (free, no key) and rain for the next 3 hours.
 * Buienradar's radar forecast is used first (accurate, about 2 hours ahead); Open-Meteo's
 * hourly precipitation fills in the rest of the 3 hours, and is the fallback if Buienradar fails.
 */
object WeatherRepository {

    private const val TAG = "Weather"
    const val CACHE_MS = 30 * 60 * 1000L
    private const val CACHE_FILE = "weather_cache.json"
    private const val RAIN_THRESHOLD_MM_H = 0.1
    private const val HORIZON_MS = 3 * 60 * 60 * 1000L
    private val json = Json { ignoreUnknownKeys = true }
    private val amsterdam: ZoneId = ZoneId.of("Europe/Amsterdam")

    /** Phone's last known location if allowed, else the coordinates from settings. */
    @SuppressLint("MissingPermission")
    fun location(context: Context, config: LauncherConfig): LatLon? {
        if (config.useDeviceLocation) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val best = lm.getProviders(true)
                    .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                    .maxByOrNull { it.time }
                if (best != null) return LatLon(best.latitude, best.longitude)
            }
        }
        val lat = config.latitude
        val lon = config.longitude
        return if (lat != null && lon != null) LatLon(lat, lon) else null
    }

    suspend fun fetch(at: LatLon): WeatherState = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val openMeteo = runCatching { fetchOpenMeteo(at) }
            .onFailure { Log.w(TAG, "Open-Meteo failed", it) }
            .getOrNull()
        val radar = runCatching { fetchBuienradar(at) }
            .onFailure { Log.w(TAG, "Buienradar failed", it) }
            .getOrNull()

        // Merge: radar points (5-min steps) first, then hourly points beyond the radar's reach.
        val radarEnd = radar?.maxOfOrNull { it.first } ?: now
        val points = (radar.orEmpty() + openMeteo?.second.orEmpty().filter { it.first > radarEnd })
            .filter { it.first in (now - 5 * 60_000)..(now + HORIZON_MS) }
            .sortedBy { it.first }

        val rain = if (points.isEmpty()) null else {
            val firstWet = points.firstOrNull { it.second >= RAIN_THRESHOLD_MM_H }
            RainOutlook(
                rainStartsAtMillis = firstWet?.first,
                rainingNow = firstWet != null && firstWet.first <= now + 5 * 60_000,
                points = points.map { RainPoint(it.first, it.second) },
            )
        }
        WeatherState(current = openMeteo?.first, rain = rain, updatedAtMillis = now, lat = at.lat, lon = at.lon)
    }

    /**
     * Cached weather: only goes to the internet when the cache is older than 30 minutes
     * (so at most twice an hour) or the phone moved more than ~5 km.
     */
    suspend fun cachedOrFetch(context: Context, at: LatLon): WeatherState {
        val cached = readCache(context)
        val now = System.currentTimeMillis()
        val moved = cached != null && (Math.abs(cached.lat - at.lat) > 0.05 || Math.abs(cached.lon - at.lon) > 0.05)
        if (cached != null && !moved && now - cached.updatedAtMillis < CACHE_MS) return cached
        val fresh = fetch(at)
        EventLog.add(
            context,
            if (fresh.current == null && fresh.rain == null) LogKind.PROBLEM else LogKind.WEATHER,
            when {
                fresh.current == null && fresh.rain == null -> "Weather update failed"
                fresh.rain == null -> "Weather updated (no rain forecast)"
                else -> "Weather and rain forecast updated"
            },
        )
        // Keep the old data if this fetch failed completely.
        if (fresh.current == null && fresh.rain == null && cached != null) return cached
        writeCache(context, fresh)
        return fresh
    }

    fun readCache(context: Context): WeatherState? = runCatching {
        val f = File(context.filesDir, CACHE_FILE)
        if (f.exists()) json.decodeFromString(WeatherState.serializer(), f.readText()) else null
    }.getOrNull()

    private fun writeCache(context: Context, state: WeatherState) {
        runCatching { File(context.filesDir, CACHE_FILE).writeText(json.encodeToString(WeatherState.serializer(), state)) }
    }

    /** Returns current weather plus hourly (timeMillis, mm/h) points. */
    private fun fetchOpenMeteo(at: LatLon): Pair<CurrentWeather, List<Pair<Long, Double>>> {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${at.lat}&longitude=${at.lon}" +
            "&current=temperature_2m,weather_code,wind_speed_10m" +
            "&hourly=precipitation&forecast_hours=4&timeformat=unixtime&timezone=GMT"
        val root = json.parseToJsonElement(httpGet(url)).jsonObject
        val cur = root["current"]!!.jsonObject
        val current = CurrentWeather(
            temperatureC = cur["temperature_2m"]!!.jsonPrimitive.double,
            weatherCode = cur["weather_code"]!!.jsonPrimitive.int,
            windKmh = cur["wind_speed_10m"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
        )
        val hourly = root["hourly"]!!.jsonObject
        val times = hourly["time"]!!.jsonArray.map { it.jsonPrimitive.long * 1000 }
        val mm = hourly["precipitation"]!!.jsonArray.map { it.jsonPrimitive.doubleOrNull ?: 0.0 }
        // Each hourly value covers the hour *before* its timestamp.
        return current to times.zip(mm).map { (t, v) -> (t - 3_600_000) to v }
    }

    /** Buienradar radar forecast as (timeMillis, mm/h) points. */
    private fun fetchBuienradar(at: LatLon): List<Pair<Long, Double>> {
        val url = "https://graphdata.buienradar.nl/3.0/forecast/geo/RainHistoryForecast" +
            "?lat=${"%.2f".format(java.util.Locale.US, at.lat)}&lon=${"%.2f".format(java.util.Locale.US, at.lon)}&language=nl"
        val root = json.parseToJsonElement(httpGet(url)).jsonObject
        val list = (root["forecasts"] ?: root["Forecasts"]) as? JsonArray ?: return emptyList()
        return list.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val time = parseTime(o) ?: return@mapNotNull null
            val value = (o["precipitation"] ?: o["precipation"] ?: o["value"])?.jsonPrimitive?.doubleOrNull
                ?: return@mapNotNull null
            time to value
        }
    }

    private fun parseTime(o: JsonObject): Long? {
        o["utcdatetime"]?.jsonPrimitive?.content?.let { s ->
            runCatching { return OffsetDateTime.parse(s).toInstant().toEpochMilli() }
            runCatching { return LocalDateTime.parse(s.removeSuffix("Z")).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli() }
        }
        o["datetime"]?.jsonPrimitive?.content?.let { s ->
            runCatching { return OffsetDateTime.parse(s).toInstant().toEpochMilli() }
            runCatching { return LocalDateTime.parse(s).atZone(amsterdam).toInstant().toEpochMilli() }
        }
        return null
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        UserAgent.applyTo(conn)
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode} for $url")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
