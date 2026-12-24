package com.robertosclee.seniorlauncher.background

import com.robertosclee.seniorlauncher.UserAgent
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import com.robertosclee.seniorlauncher.BuildConfig
import com.robertosclee.seniorlauncher.MainActivity
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.config.HttpTarget
import com.robertosclee.seniorlauncher.config.KeyHeader
import com.robertosclee.seniorlauncher.config.requestHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant

/**
 * Self-update without the Play Store. The "update" URL is either
 *  - GitHub's latest release: https://api.github.com/repos/OWNER/REPO/releases/latest
 *    (tag "v42" = version 42, the .apk asset is downloaded, "sha256: ..." in the notes is checked;
 *    a private repository needs an "Authorization: Bearer <token>" header), or
 *  - a small JSON file: {"versionCode": 42, "url": "https://.../app.apk", "sha256": "..."}.
 * When a newer version is found it is downloaded and installed. As device owner this is silent;
 * otherwise Android shows one "Update this app?" screen.
 */
object Updater {
    private const val TAG = "Updater"
    private const val PREFS = "updater"
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private data class Available(val versionCode: Int, val download: HttpTarget, val sha256: String?)

    /** Returns a short result text (also kept for the settings screen). */
    suspend fun check(ctx: Context, install: Boolean = true): String = lock.withLock {
        val target = (ctx.applicationContext as SeniorLauncherApp).configRepository.config.value.updates
            ?.takeIf { it.url.isNotBlank() } ?: return@withLock "no update URL"
        val result = runCatching {
            val body = Maintenance.httpGet(target.copy(headers = target.headers + ("Accept" to "application/vnd.github+json")))
                ?: return@runCatching "check failed (no answer)"
            val found = parse(body, target) ?: return@runCatching "check failed (unknown format)"
            if (found.versionCode <= BuildConfig.VERSION_CODE) return@runCatching "up to date (v${BuildConfig.VERSION_CODE})"
            if (!install) return@runCatching "v${found.versionCode} available"
            val apk = download(ctx, found) ?: return@runCatching "download of v${found.versionCode} failed"
            installApk(ctx, apk)
            Events.send(ctx, "update_started", mapOf("from" to BuildConfig.VERSION_CODE.toString(), "to" to found.versionCode.toString()), retries = 0)
            "installing v${found.versionCode}…"
        }.getOrElse { Log.w(TAG, "Update failed", it); "error: ${it.javaClass.simpleName} ${it.message.orEmpty()}" }
        save(ctx, result)
        EventLog.add(ctx, if (result.startsWith("error") || result.contains("failed")) LogKind.PROBLEM else LogKind.UPDATE, "Update check: $result")
        result
    }

    /** For the settings "Test" button: what the update URL says is the latest version. */
    fun describe(body: String, target: HttpTarget): String {
        val a = parse(body, target) ?: return "not a GitHub release or update JSON this app understands"
        val state = if (a.versionCode > BuildConfig.VERSION_CODE) "newer than installed v${BuildConfig.VERSION_CODE}: would update" else "installed v${BuildConfig.VERSION_CODE} is up to date"
        return "latest v${a.versionCode} ($state)\nAPK: ${a.download.url}" + (a.sha256?.let { "\nsha256: $it" } ?: "")
    }

    private fun parse(body: String, target: HttpTarget): Available? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        fun JsonObject.str(k: String) = runCatching { this[k]?.jsonPrimitive?.contentOrNull }.getOrNull()

        // GitHub release
        if (root["assets"] != null) {
            val code = root.str("tag_name")?.filter { it.isDigit() }?.toIntOrNull() ?: return null
            val asset = root["assets"]!!.jsonArray.map { it.jsonObject }
                .firstOrNull { it.str("name")?.endsWith(".apk") == true } ?: return null
            val sha = root.str("body")?.let { Regex("sha256:\\s*([0-9a-fA-F]{64})").find(it)?.groupValues?.get(1) }
            // The API URL of the asset (works for private repositories with the token) …
            val apiUrl = asset.str("url")
            val download = if (apiUrl != null) {
                HttpTarget(apiUrl, target.requestHeaders() + ("Accept" to "application/octet-stream"))
            } else {
                HttpTarget(asset.str("browser_download_url") ?: return null, target.requestHeaders())
            }
            return Available(code, download, sha)
        }
        // Simple manifest
        val code = root["versionCode"]?.jsonPrimitive?.intOrNull ?: return null
        val url = root.str("url") ?: return null
        val sameHost = runCatching { URL(url).host == URL(target.url).host }.getOrDefault(false)
        return Available(code, HttpTarget(url, if (sameHost) target.requestHeaders() else emptyMap()), root.str("sha256"))
    }

    /** Downloads to the cache, following redirects by hand so the token is not sent to other hosts. */
    private suspend fun download(ctx: Context, a: Available): File? = withContext(Dispatchers.IO) {
        val out = File(ctx.cacheDir, "update.apk")
        var url = URL(a.download.url)
        var headers = a.download.headers
        repeat(6) {
            val conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            UserAgent.applyTo(conn)
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            try {
                when (val code = conn.responseCode) {
                    in 300..399 -> {
                        val next = URL(url, conn.getHeaderField("Location") ?: return@withContext null)
                        if (next.host != url.host) headers = headers.filterKeys { KeyHeader.of(it) == null }
                        url = next
                    }
                    in 200..299 -> {
                        conn.inputStream.use { input -> out.outputStream().use { input.copyTo(it) } }
                        if (a.sha256 != null && !sha256(out).equals(a.sha256, ignoreCase = true)) {
                            Log.w(TAG, "Checksum mismatch")
                            out.delete()
                            return@withContext null
                        }
                        val info = ctx.packageManager.getPackageArchiveInfo(out.path, 0)
                        @Suppress("DEPRECATION")
                        val apkCode = info?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt() else it.versionCode }
                        if (info?.packageName != ctx.packageName || (apkCode ?: 0) <= BuildConfig.VERSION_CODE) {
                            Log.w(TAG, "Downloaded APK is not a newer version of this app")
                            out.delete()
                            return@withContext null
                        }
                        return@withContext out
                    }
                    else -> {
                        Log.w(TAG, "Download HTTP $code")
                        return@withContext null
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
        null
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun installApk(ctx: Context, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(ctx, id, Intent(ctx, UpdateStatusReceiver::class.java), flags)
            session.commit(pi.intentSender)
        }
    }

    private fun save(ctx: Context, text: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("last", "${Instant.now()} $text").putLong("last_check", System.currentTimeMillis()).apply()
    }

    fun lastResult(ctx: Context): String? = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("last", null)

    fun lastCheck(ctx: Context): Long = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("last_check", 0L)
}

/** Gets the installer's answer; shows Android's "Update?" screen when it asks for confirmation. */
class UpdateStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { runCatching { context.startActivity(it) } }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // the app restarts; BootReceiver reports "updated"
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Log.w("Updater", "Install failed: $status $msg")
                Events.send(context, "update_failed", mapOf("status" to status.toString(), "message" to msg), retries = 0)
            }
        }
    }
}

/** After an update: report it and bring the home screen back. */
internal fun onPackageReplaced(ctx: Context) {
    Events.send(ctx, "updated", mapOf("version" to BuildConfig.VERSION_CODE.toString()), retries = 3)
    runCatching {
        ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
