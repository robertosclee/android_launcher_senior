package com.robertosclee.seniorlauncher.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom

/** Lists and decodes photos from a folder chosen with the system folder picker. */
object PhotoSource {

    private const val TAG = "PhotoSource"

    /** All images directly inside the folder (no sub-folders), as document URIs. */
    suspend fun listImages(context: Context, treeUri: Uri): List<Uri> = withContext(Dispatchers.IO) {
        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val result = mutableListOf<Uri>()
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val mime = c.getString(1) ?: continue
                    if (mime.startsWith("image/")) {
                        result += DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0))
                    }
                }
            }
            result
        } catch (e: Exception) {
            Log.w(TAG, "Cannot list $treeUri", e)
            emptyList()
        }
    }

    private val random = SecureRandom()
    private const val PREFS = "photos"

    /**
     * Picks a random photo that was not among the recently shown ones (the last 2/3 of the
     * collection, max 500), so every photo comes by before one repeats, in a new order each
     * time. The history survives restarts of the launcher.
     */
    fun pickRandom(context: Context, photos: List<Uri>): Uri {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val recent = prefs.getString("recent", "").orEmpty().split('\n').filter { it.isNotEmpty() }
        val keep = (photos.size * 2 / 3).coerceIn(0, 500)
        val recentSet = recent.takeLast(keep).toHashSet()
        val candidates = photos.filter { it.toString() !in recentSet }.ifEmpty { photos }
        val pick = candidates[random.nextInt(candidates.size)]
        val updated = (recent + pick.toString()).takeLast(maxOf(keep, 1))
        prefs.edit().putString("recent", updated.joinToString("\n")).apply()
        return pick
    }

    /** Decodes a photo scaled down to fit [maxSize] px, honouring EXIF rotation on Android 9+. */
    suspend fun load(context: Context, uri: Uri, maxSize: Int): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val scale = minOf(1f, maxSize.toFloat() / maxOf(w, h))
                    decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cannot decode $uri", e)
            null
        }
    }
}
