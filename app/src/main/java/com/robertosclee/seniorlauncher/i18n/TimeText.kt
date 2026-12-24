package com.robertosclee.seniorlauncher.i18n

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pattern for a time: 14:05, or in 12-hour style 2:05 PM / 下午2:05. */
fun timePattern(use24Hour: Boolean, locale: Locale): String = when {
    use24Hour -> "HH:mm"
    locale.language == "zh" -> "ah:mm"
    else -> "h:mm a"
}

/** [millis] in [pattern], in the phone's time zone. */
fun formatTime(millis: Long, pattern: String, locale: Locale): String =
    DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
