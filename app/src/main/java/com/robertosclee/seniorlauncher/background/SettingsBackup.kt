package com.robertosclee.seniorlauncher.background

import android.content.Context
import android.util.Log
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.UserAgent
import com.robertosclee.seniorlauncher.config.HttpTarget
import com.robertosclee.seniorlauncher.config.requestHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.Base64

/**
 * Saves the settings, without secrets, as [FILE] in a GitHub repository. Every save is a commit, so older
 * versions stay available. Only to a private repository: names, phone numbers and the location are in it.
 */
object SettingsBackup {
    const val FILE = "senior-launcher-settings.json"
    private const val TAG = "SettingsBackup"
    private const val PREFS = "settings_backup"
    private const val LAST_RESULT = "last_result"
    private val mutex = Mutex()

    private class Failure(message: String) : IOException(message)

    private class Answer(val code: Int, val body: String) {
        fun json(): JsonObject = Json.parseToJsonElement(body).jsonObject
    }

    /** Returns a short result for the settings screen, or null without a repository. */
    suspend fun save(ctx: Context): String? = mutex.withLock {
        val app = ctx.applicationContext as SeniorLauncherApp
        val target = app.configRepository.config.value.settingsRepo?.takeIf { it.url.isNotBlank() } ?: return null
        val text = app.configRepository.exportWithoutSecrets()
        val result = try {
            withContext(Dispatchers.IO) { upload(target, text) }
        } catch (e: Failure) {
            "failed: ${e.message}"
        } catch (e: IOException) {
            Log.w(TAG, "Save failed", e)
            "failed: ${e.javaClass.simpleName} ${e.message.orEmpty()}"
        } catch (e: IllegalArgumentException) {
            // SerializationException included: not the answer of GitHub that we expect.
            Log.w(TAG, "Save failed", e)
            "failed: unexpected answer"
        }
        EventLog.add(app, if (result.startsWith("OK")) LogKind.SETTINGS else LogKind.PROBLEM, "Settings to GitHub: $result")
        val line = "${Instant.now()} $result"
        prefs(app).edit().putString(LAST_RESULT, line).apply()
        line
    }

    fun lastResult(ctx: Context): String? = prefs(ctx).getString(LAST_RESULT, null)

    private fun upload(target: HttpTarget, text: String): String {
        val contents = target.url.trim().trimEnd('/')
        val repository = request(target, contents.removeSuffix("/contents"))
        check(repository)
        if (repository.json()["private"]?.jsonPrimitive?.booleanOrNull != true) {
            throw Failure("this repository is public; use a private one")
        }

        val address = "$contents/$FILE"
        val old = request(target, address)
        // 404: not saved before.
        if (old.code != 404) check(old)
        val oldFile = if (old.code == 404) null else old.json()
        val oldText = oldFile?.get("content")?.jsonPrimitive?.contentOrNull
            ?.let { Base64.getMimeDecoder().decode(it).toString(Charsets.UTF_8) }
        if (oldText == text) return "OK, unchanged"

        val body = buildJsonObject {
            put("message", "Save launcher settings")
            put("content", Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8)))
            // Tells GitHub which version is replaced.
            oldFile?.get("sha")?.jsonPrimitive?.contentOrNull?.let { put("sha", it) }
        }
        val saved = request(target, address, body.toString())
        if (saved.code == 403 || saved.code == 404) throw Failure("the token may not write (HTTP ${saved.code})")
        check(saved)
        return "OK, saved as $FILE"
    }

    private fun check(answer: Answer) {
        when (answer.code) {
            in 200..299 -> Unit
            401 -> throw Failure("GitHub does not accept the token")
            403, 404 -> throw Failure("repository not found, or the token may not read it (HTTP ${answer.code})")
            else -> throw Failure("HTTP ${answer.code}")
        }
    }

    /** GET, or PUT when there is a [body]. */
    private fun request(target: HttpTarget, url: String, body: String? = null): Answer {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.useCaches = false
            UserAgent.applyTo(conn)
            target.requestHeaders().forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (body != null) {
                conn.requestMethod = "PUT"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            return Answer(code, stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty())
        } finally {
            conn.disconnect()
        }
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
