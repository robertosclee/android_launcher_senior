package com.robertosclee.seniorlauncher

import android.os.Build
import java.net.HttpURLConnection

/**
 * The User-Agent the app sends on every request, e.g.
 * `SeniorLauncher/1.123 (Android 14; SDK 34; Google Pixel 7; Build/AP2A.240805.005)`.
 */
object UserAgent {
    val value: String by lazy {
        val device = listOf(Build.MANUFACTURER, Build.MODEL)
            .map { it.orEmpty().trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            // Avoid "Google Google Pixel 7" when the model already names the maker.
            .let { if (it.size == 2 && it[1].startsWith(it[0], ignoreCase = true)) listOf(it[1]) else it }
            .joinToString(" ")
        val details = listOf(
            "Android ${Build.VERSION.RELEASE}",
            "SDK ${Build.VERSION.SDK_INT}",
            device,
            "Build/${Build.ID}",
        ).filter { it.isNotBlank() }.joinToString("; ")
        sanitize("SeniorLauncher/${BuildConfig.VERSION_NAME} ($details)")
    }

    /** Sets the header; call before applying user-configured headers so they can override it. */
    fun applyTo(conn: HttpURLConnection) = conn.setRequestProperty("User-Agent", value)

    /** Header values must be printable ASCII. */
    private fun sanitize(s: String) = s.map { if (it in ' '..'~') it else '_' }.joinToString("")
}
