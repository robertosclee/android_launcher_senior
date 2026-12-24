package com.robertosclee.seniorlauncher.photos

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.background.EventLog
import com.robertosclee.seniorlauncher.background.LogKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** What the phone knows about the album behind [link]. */
@Serializable
data class SharedAlbum(
    val link: String,
    val title: String? = null,
    val photos: List<SharedPhoto> = emptyList(),
    /** Last time the list was read successfully; 0 = never. */
    val readAt: Long = 0,
    val triedAt: Long = 0,
    /** Why the last try failed, or null. */
    val error: AlbumError? = null,
)

enum class AlbumError { NO_INTERNET, NOT_SHARED, CONSENT, NOT_UNDERSTOOD }

/**
 * Photos of shared Google Photos albums. The lists are read a few times a day; a photo is downloaded the first time
 * it is shown and then kept, so the slideshow goes on without internet. Automatic downloads only use networks without
 * a data limit (Wi-Fi).
 */
class SharedAlbums private constructor(private val app: Context) {
    private val listFile = File(app.filesDir, "shared_albums.json")
    private val folder = File(app.cacheDir, "shared_photos")
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val _albums = MutableStateFlow(load())
    val albums: StateFlow<List<SharedAlbum>> = _albums.asStateFlow()

    /** Photos of the albums in [links], each photo once. */
    fun photos(links: List<String>): List<SharedPhoto> =
        _albums.value.filter { it.link in links }.flatMap { it.photos }.distinctBy { it.id }

    /** Ids of the photos that are on the phone. */
    fun downloaded(): Set<String> = folder.list().orEmpty().filter { it.endsWith(EXT) }.map { it.removeSuffix(EXT) }.toSet()

    fun canDownload(): Boolean {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    /** The photo as something other apps can open too. Downloads it when needed; null when that fails. */
    suspend fun open(photo: SharedPhoto): Uri? = withContext(Dispatchers.IO) {
        val file = File(folder, photo.id + EXT)
        try {
            if (!file.exists()) {
                if (!canDownload()) return@withContext null
                download(photo, file)
            }
            file.setLastModified(System.currentTimeMillis()) // the least recently shown ones go first when it gets full
            FileProvider.getUriForFile(app, "${app.packageName}.files", file)
        } catch (e: IOException) {
            // No message: it can hold the address of the photo.
            Log.w(TAG, "Photo not downloaded: ${e.javaClass.simpleName}")
            null
        }
    }

    private fun download(photo: SharedPhoto, file: File) {
        folder.mkdirs()
        val part = File(folder, photo.id + ".part")
        try {
            val conn = connect(photo.url + "=w$PHOTO_SIZE-h$PHOTO_SIZE")
            try {
                if (conn.responseCode != 200 || conn.contentType?.startsWith("image/") != true) throw IOException("no picture")
                conn.inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }
            } finally {
                conn.disconnect()
            }
            if (!part.renameTo(file)) throw IOException("cannot save")
        } finally {
            part.delete()
        }
        val files = folder.listFiles().orEmpty().sortedBy { it.lastModified() }
        var tooMuch = files.sumOf { it.length() } - MAX_BYTES
        for (old in files) {
            if (tooMuch <= 0) break
            if (old != file) { tooMuch -= old.length(); old.delete() }
        }
    }

    /** Reads the lists that are due, when there is Wi-Fi. */
    suspend fun syncWhenDue() {
        val now = System.currentTimeMillis()
        val due = links().filter { link ->
            val album = _albums.value.firstOrNull { it.link == link }
            album == null || now - album.triedAt >= (if (album.error == null) READ_EVERY_MS else RETRY_MS)
        }
        if (due.isNotEmpty() && canDownload()) sync(due)
    }

    /** Reads the lists of the albums in [links] now, over any network. */
    suspend fun sync(links: List<String> = links()) = mutex.withLock {
        for (link in links) {
            val before = _albums.value.firstOrNull { it.link == link } ?: SharedAlbum(link)
            val after = withContext(Dispatchers.IO) { read(before) }
            // The album may have been removed from the settings in the meantime.
            save(_albums.value.filter { it.link != link } + after)
            val name = after.title?.let { "\"$it\"" } ?: "album"
            if (after.error == null) {
                val new = after.photos.size - after.photos.count { p -> before.photos.any { it.id == p.id } }
                if (new > 0) EventLog.add(app, LogKind.SETTINGS, "Shared photos, $name: ${after.photos.size} photos, $new new")
            } else if (after.error != before.error) {
                EventLog.add(app, LogKind.PROBLEM, "Shared photos, $name: failed, ${after.error}")
            }
        }
    }

    /** Forgets albums that are no longer in the settings, and their photos. */
    suspend fun cleanUp() = mutex.withLock { save(_albums.value) }

    private fun links() = (app as SeniorLauncherApp).configRepository.config.value.photoAlbums

    private suspend fun save(albums: List<SharedAlbum>) = withContext(Dispatchers.IO) {
        val links = links()
        val kept = albums.filter { it.link in links }
        _albums.value = kept
        try {
            val part = File(app.filesDir, listFile.name + ".part")
            part.writeText(json.encodeToString(ListSerializer(SharedAlbum.serializer()), kept))
            part.renameTo(listFile)
        } catch (e: IOException) {
            Log.w(TAG, "List not saved", e)
        }
        val ids = kept.flatMap { it.photos }.map { it.id }.toSet()
        (downloaded() - ids).forEach { File(folder, it + EXT).delete() }
    }

    private fun load(): List<SharedAlbum> = try {
        if (listFile.exists()) json.decodeFromString(ListSerializer(SharedAlbum.serializer()), listFile.readText()) else emptyList()
    } catch (e: Exception) {
        Log.w(TAG, "List not readable", e)
        emptyList()
    }

    /** The album as it is now. After a failure the photos that were known stay. */
    private fun read(before: SharedAlbum): SharedAlbum {
        val now = System.currentTimeMillis()
        fun failed(error: AlbumError) = before.copy(triedAt = now, error = error)
        return try {
            val conn = connect(before.link)
            val html: String
            val address: URL
            try {
                if (conn.responseCode in 400..499) return failed(AlbumError.NOT_SHARED)
                if (conn.responseCode != 200) return failed(AlbumError.NO_INTERNET)
                html = conn.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
                address = conn.url // after the redirects of the short link
            } finally {
                conn.disconnect()
            }
            when {
                address.host == "consent.google.com" -> return failed(AlbumError.CONSENT)
                address.host == "accounts.google.com" -> return failed(AlbumError.NOT_SHARED)
                address.host != "photos.google.com" -> return failed(AlbumError.NOT_UNDERSTOOD)
            }
            val first = GoogleAlbumPage.parsePage(html) ?: return failed(AlbumError.NOT_UNDERSTOOD)
            val (rest, complete) = readNext(html, address, first)
            // When the rest of a big album could not be read, what was known of it stays.
            val photos = (first.photos + rest + if (complete) emptyList() else before.photos).distinctBy { it.id }
            before.copy(title = first.title ?: before.title, photos = photos, readAt = now, triedAt = now, error = null)
        } catch (e: IOException) {
            Log.w(TAG, "Album not read: ${e.javaClass.simpleName}")
            failed(AlbumError.NO_INTERNET)
        }
    }

    /** The photos after the first few hundred, and whether that went well up to the last one. */
    private fun readNext(html: String, address: URL, first: AlbumPart): Pair<List<SharedPhoto>, Boolean> {
        val photos = mutableListOf<SharedPhoto>()
        val albumId = first.albumId ?: address.path.substringAfter("/share/", "").substringBefore('/')
        val key = Regex("[?&]key=([\\w-]+)").find(address.toString())?.groupValues?.get(1) ?: first.key
        val query = listOf("source-path" to address.path, "f.sid" to GoogleAlbumPage.setting(html, "FdrFJe"), "bl" to GoogleAlbumPage.setting(html, "cfb2h"))
            .mapNotNull { (name, value) -> value?.let { "&$name=" + URLEncoder.encode(it, "UTF-8") } }
            .joinToString("")
        var token = first.next
        var pages = 0
        while (token != null) {
            if (++pages > MAX_PAGES) return photos to false
            val part = try {
                val conn = connect(GoogleAlbumPage.NEXT_PATH + query)
                try {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
                    val body = "f.req=" + URLEncoder.encode(GoogleAlbumPage.nextRequest(albumId, token, key), "UTF-8")
                    conn.outputStream.use { it.write(body.toByteArray()) }
                    if (conn.responseCode != 200) null
                    else GoogleAlbumPage.parseNext(conn.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8))
                } finally {
                    conn.disconnect()
                }
            } catch (e: IOException) {
                null
            }
            if (part == null || part.next == token) {
                Log.w(TAG, "Only the first ${first.photos.size + photos.size} photos could be read")
                return photos to false
            }
            photos += part.photos
            token = part.next
        }
        return photos to true
    }

    private fun connect(address: String): HttpURLConnection {
        val conn = URL(address).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        // Short links send phones to the Google Photos app instead of to the page.
        conn.setRequestProperty("User-Agent", BROWSER)
        conn.setRequestProperty("Accept-Language", "en")
        return conn
    }

    companion object {
        private const val TAG = "SharedAlbums"
        private const val EXT = ".jpg"
        private const val PHOTO_SIZE = 1600
        private const val MAX_BYTES = 500_000_000L
        private const val MAX_PAGES = 60
        private const val READ_EVERY_MS = 3 * 3_600_000L
        private const val RETRY_MS = 3_600_000L
        private const val BROWSER = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"

        @Volatile private var instance: SharedAlbums? = null

        fun get(ctx: Context): SharedAlbums =
            instance ?: synchronized(this) { instance ?: SharedAlbums(ctx.applicationContext).also { instance = it } }
    }
}
