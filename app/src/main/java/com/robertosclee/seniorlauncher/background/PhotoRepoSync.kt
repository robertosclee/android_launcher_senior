package com.robertosclee.seniorlauncher.background

import android.content.Context
import android.net.Uri
import android.util.Log
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.UserAgent
import com.robertosclee.seniorlauncher.config.AccessKeys
import com.robertosclee.seniorlauncher.config.HttpTarget
import com.robertosclee.seniorlauncher.config.requestHeaders
import com.robertosclee.seniorlauncher.photos.ContactPhotos
import kotlinx.coroutines.Dispatchers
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
import java.time.Instant

/**
 * Downloads contact photos from the top folder of a (private) GitHub repository into [ContactPhotos].
 * Only adds: a photo that disappears from the repository stays on the phone.
 */
object PhotoRepoSync {
    private const val TAG = "PhotoRepoSync"
    private const val PREFS = "contact_photo_repo"
    private const val LAST_RESULT = "last_result"
    private const val API = "https://api.github.com/repos/"
    private const val MAX_BYTES = 30_000_000L
    private val IMAGE = Regex(".+\\.(jpe?g|png|webp)", RegexOption.IGNORE_CASE)
    private val REPO = Regex("(?:https?://(?:www\\.)?github\\.com/)?([\\w.-]+)/([\\w.-]+?)(?:\\.git)?/?", RegexOption.IGNORE_CASE)
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    /** One entry of GitHub's "repository contents" answer. */
    @Serializable
    internal data class Item(val name: String, val type: String, val sha: String, val size: Long = 0, val url: String)

    private class HttpError(val code: Int) : IOException("HTTP $code")

    /** Turns "owner/name" or a github.com address, plus a token, into a target. Null when it is not a repository. */
    fun target(repository: String, token: String): HttpTarget? {
        val (owner, name) = REPO.matchEntire(repository.trim())?.destructured ?: return null
        val key = token.trim().removePrefix("Bearer ").trim()
        return HttpTarget(
            "$API$owner/$name/contents",
            keys = if (key.isEmpty()) null else AccessKeys(authorization = "Bearer $key"),
        )
    }

    /** "owner/name" of a target made by [target]. */
    fun repositoryOf(target: HttpTarget?): String =
        target?.url?.trim()?.removePrefix(API)?.substringBefore("/contents").orEmpty()

    fun tokenOf(target: HttpTarget?): String = target?.keys?.authorization.orEmpty().removePrefix("Bearer ")

    /**
     * Downloads the photos that were not downloaded before. With [again], also the ones that were removed on the
     * phone since. Returns a short result for the settings screen, or null without a repository.
     */
    suspend fun sync(ctx: Context, again: Boolean = false): String? = mutex.withLock {
        val app = ctx.applicationContext as SeniorLauncherApp
        val target = app.configRepository.config.value.contactPhotoRepo?.takeIf { it.url.isNotBlank() } ?: return null
        val result = try {
            withContext(Dispatchers.IO) { download(app, target, again) }
        } catch (e: HttpError) {
            when (e.code) {
                401 -> "failed: GitHub does not accept the token"
                403, 404 -> "failed: repository not found, or the token may not read it (HTTP ${e.code})"
                else -> "failed: ${e.message}"
            }
        } catch (e: IOException) {
            Log.w(TAG, "Sync failed", e)
            "failed: ${e.javaClass.simpleName} ${e.message.orEmpty()}"
        } catch (e: IllegalArgumentException) {
            // SerializationException included: not the answer of GitHub that we expect.
            Log.w(TAG, "Sync failed", e)
            "failed: unexpected answer"
        }
        EventLog.add(app, if (failed(result)) LogKind.PROBLEM else LogKind.SETTINGS, "Contact photos: $result")
        val line = "${Instant.now()} $result"
        prefs(app).edit().putString(LAST_RESULT, line).apply()
        line
    }

    fun lastResult(ctx: Context): String? = prefs(ctx).getString(LAST_RESULT, null)

    fun failed(result: String): Boolean = "failed" in result

    private suspend fun download(ctx: Context, target: HttpTarget, again: Boolean): String {
        val library = ContactPhotos.get(ctx)
        val prefs = prefs(ctx)
        val host = URL(target.url).host
        val images = parse(get(target, "application/vnd.github+json").toString(Charsets.UTF_8))
        val here = library.photos.value.toSet()
        var added = 0
        val problems = mutableListOf<String>()
        for (item in images) {
            val before = prefs.getString(key(item), null)?.split('\n')?.filter { it.isNotEmpty() }
            if (before != null && (!again || (before.isNotEmpty() && here.containsAll(before)))) continue
            // The token only goes to the server it was filled in for.
            if (item.size > MAX_BYTES || URL(item.url).host != host) {
                problems += item.name
                continue
            }
            val file = File(ctx.cacheDir, "contact_photo_download")
            try {
                file.writeBytes(get(target.copy(url = item.url), "application/vnd.github.raw+json"))
                val image = library.cut(Uri.fromFile(file))
                if (image == null) problems += item.name
                val result = image?.let { library.add(it.cut.ifEmpty { listOf(it.whole) }) }
                added += result?.added ?: 0
                prefs.edit().putString(key(item), result?.names.orEmpty().joinToString("\n")).apply()
            } finally {
                file.delete()
            }
        }
        val counts = "${images.size} pictures in the repository, $added new photos"
        return if (problems.isEmpty()) "OK, $counts" else "$counts, failed: ${problems.joinToString()}"
    }

    internal fun parse(body: String): List<Item> =
        json.decodeFromString(ListSerializer(Item.serializer()), body).filter { it.type == "file" && IMAGE.matches(it.name) }

    private fun get(target: HttpTarget, accept: String): ByteArray {
        val conn = URL(target.url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            UserAgent.applyTo(conn)
            target.requestHeaders().forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.setRequestProperty("Accept", accept)
            if (conn.responseCode !in 200..299) throw HttpError(conn.responseCode)
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    private fun key(item: Item) = "sha:${item.sha}"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
