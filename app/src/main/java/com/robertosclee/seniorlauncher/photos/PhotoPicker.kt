package com.robertosclee.seniorlauncher.photos

import android.content.Context
import android.net.Uri
import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

/** A photo the slideshow can show: a file in a folder ([uri]) or a photo of a [shared] album. */
data class SlidePhoto(
    /** Remembered in the history of shown photos. */
    val id: String,
    /** When it was added to the folder or album. */
    val added: Long?,
    val uri: Uri? = null,
    val shared: SharedPhoto? = null,
)

/** Decides which photo comes next. */
object PhotoPicker {
    /** Photos count as recently added this long. */
    private const val RECENT_MS = 30 * 24 * 3_600_000L
    /** How many times as often a recently added photo is shown. */
    private const val RECENT_WEIGHT = 5
    /** With many recent photos, at least half of the time an older one is shown. */
    private const val MAX_RECENT_SHARE = 0.5
    private const val PREFS = "photos"
    private const val HISTORY = "recent"
    private const val MAX_HISTORY = 1000
    private val random = SecureRandom().asKotlinRandom()

    /** Picks the next photo and remembers it, also after a restart of the launcher. */
    fun pick(context: Context, photos: List<SlidePhoto>, preferRecent: Boolean): SlidePhoto {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val history = prefs.getString(HISTORY, "").orEmpty().split('\n').filter { it.isNotEmpty() }
        val pick = choose(photos, history, System.currentTimeMillis(), preferRecent, random)
        prefs.edit().putString(HISTORY, (history + pick.id).takeLast(MAX_HISTORY).joinToString("\n")).apply()
        return pick
    }

    /**
     * Recent and older photos each take turns: the last 2/3 that were shown wait, so every photo comes by before one
     * repeats, in a new order each time.
     */
    internal fun choose(photos: List<SlidePhoto>, history: List<String>, now: Long, preferRecent: Boolean, random: Random): SlidePhoto {
        val (recent, older) = photos.partition { preferRecent && it.added != null && now - it.added < RECENT_MS }
        val weight = recent.size * RECENT_WEIGHT.toDouble()
        val share = when {
            older.isEmpty() -> 1.0
            recent.isEmpty() -> 0.0
            else -> minOf(MAX_RECENT_SHARE.coerceAtLeast(recent.size.toDouble() / photos.size), weight / (weight + older.size))
        }
        val pool = if (random.nextDouble() < share) recent else older.ifEmpty { recent }
        val ids = pool.mapTo(HashSet()) { it.id }
        val waiting = history.filter { it in ids }.takeLast((pool.size * 2 / 3).coerceAtMost(MAX_HISTORY / 2)).toSet()
        // Never the same photo twice in a row, as long as there is another one.
        return pool.filter { it.id !in waiting && it.id != history.lastOrNull() }
            .ifEmpty { photos.filter { it.id != history.lastOrNull() } }
            .ifEmpty { photos }
            .random(random)
    }
}
