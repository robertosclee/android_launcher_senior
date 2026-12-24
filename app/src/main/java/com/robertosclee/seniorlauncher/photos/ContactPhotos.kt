package com.robertosclee.seniorlauncher.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale

/** What was found in a picked image: [whole] is the image as one photo, [cut] the photos when it is a sheet. */
class CutResult(val whole: Bitmap, val cut: List<Bitmap>)

/** File names of the photos that were given to [ContactPhotos.add], and how many of them are new. */
class AddResult(val names: List<String>, val added: Int)

/**
 * The launcher's own photos for contacts (square JPEG files in filesDir/contact_photos) and which contact uses
 * which one. Kept apart from the settings file: contact ids and photos only mean something on this phone, and
 * downloaded settings must not wipe them.
 */
class ContactPhotos private constructor(private val context: Context) {

    private val dir = File(context.filesDir, "contact_photos")
    private val prefs = context.getSharedPreferences("contact_photos", Context.MODE_PRIVATE)

    private val _photos = MutableStateFlow(list())
    /** File names, oldest first. */
    val photos: StateFlow<List<String>> = _photos.asStateFlow()

    private val _choices = MutableStateFlow(readChoices())
    /** Contact id to the file name of the chosen photo. Contacts that are not here use the phone's own photo. */
    val choices: StateFlow<Map<Long, String>> = _choices.asStateFlow()

    private fun list(): List<String> = dir.list { _, name -> name.endsWith(SUFFIX) }.orEmpty().sorted()

    private fun readChoices(): Map<Long, String> = prefs.all.mapNotNull { (id, name) ->
        val contactId = id.toLongOrNull() ?: return@mapNotNull null
        (name as? String)?.let { contactId to it }
    }.toMap()

    /** Uses [photo] for a contact; null = the photo from the phone's contacts. */
    fun choose(contactId: Long, photo: String?) {
        prefs.edit().apply { if (photo == null) remove(contactId.toString()) else putString(contactId.toString(), photo) }.apply()
        _choices.value = if (photo == null) _choices.value - contactId else _choices.value + (contactId to photo)
    }

    /** The photo to show for a contact: the chosen one, otherwise the one from the phone's contacts. */
    fun photoOf(contactId: Long, choice: String?): ImageBitmap? =
        choice?.let { load(it) } ?: DeviceQueries.contactPhoto(context, contactId)

    fun load(photo: String): ImageBitmap? =
        runCatching { BitmapFactory.decodeFile(File(dir, photo).path) }.getOrNull()?.asImageBitmap()

    /** Reads a picked image and cuts it. Null when it cannot be read. */
    suspend fun cut(uri: Uri): CutResult? = withContext(Dispatchers.Default) {
        val image = PhotoSource.load(context, uri, MAX_SHEET)?.let { onWhite(it) } ?: return@withContext null
        try {
            val pixels = IntArray(image.width * image.height)
            image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
            val cutter = PhotoCutter(pixels, image.width, image.height)
            CutResult(
                whole = copy(image, cutter.square(Area(0, 0, image.width, image.height))),
                cut = cutter.photos().map { copy(image, cutter.square(it)) },
            )
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "Image too big: $uri", e)
            null
        }
    }

    /** Adds photos after the ones that are there; a photo that is already there is not added again. */
    suspend fun add(bitmaps: List<Bitmap>): AddResult = withContext(Dispatchers.IO) {
        synchronized(this@ContactPhotos) {
            dir.mkdirs()
            val known = list().associateBy { it.hash() }.toMutableMap()
            val now = System.currentTimeMillis()
            val names = mutableListOf<String>()
            var added = 0
            try {
                bitmaps.forEachIndexed { i, bitmap ->
                    val bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
                    val hash = MessageDigest.getInstance("SHA-256").digest(bytes).take(8).joinToString("") { "%02x".format(it) }
                    names += known.getOrPut(hash) {
                        // The name keeps the photos in the order in which they were added.
                        val name = "%013d-%03d-%s%s".format(Locale.ROOT, now, i, hash, SUFFIX)
                        val tmp = File(dir, "$name.tmp")
                        tmp.writeBytes(bytes)
                        if (!tmp.renameTo(File(dir, name))) throw IOException("Cannot save $name")
                        added++
                        name
                    }
                }
            } finally {
                _photos.value = list()
            }
            AddResult(names, added)
        }
    }

    /** Contacts that used the photo go back to the one from the phone's contacts. */
    fun remove(photo: String) {
        File(dir, photo).delete()
        _choices.value.filterValues { it == photo }.keys.forEach { choose(it, null) }
        _photos.value = list()
    }

    private fun String.hash() = removeSuffix(SUFFIX).substringAfterLast('-')

    private fun onWhite(image: Bitmap): Bitmap {
        if (!image.hasAlpha()) return image
        val result = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
        Canvas(result).apply { drawColor(Color.WHITE); drawBitmap(image, 0f, 0f, null) }
        return result
    }

    private fun copy(image: Bitmap, area: Area): Bitmap {
        val side = minOf(area.width, MAX_PHOTO)
        val result = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        Canvas(result).drawBitmap(image, Rect(area.left, area.top, area.right, area.bottom), Rect(0, 0, side, side), paint)
        return result
    }

    companion object {
        private const val TAG = "ContactPhotos"
        private const val SUFFIX = ".jpg"
        private const val MAX_SHEET = 3000
        private const val MAX_PHOTO = 720

        @Volatile private var instance: ContactPhotos? = null

        fun get(context: Context): ContactPhotos = instance ?: synchronized(this) {
            instance ?: ContactPhotos(context.applicationContext).also { instance = it }
        }
    }
}
