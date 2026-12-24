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
 * A newer version is downloaded right away. The person using the phone never sees the update:
 *  - when Android allows a silent install, it is installed at night while the phone is not in use
 *    ([installIfIdle]);
 *  - otherwise it waits for the button in the settings, which may show Android's "Update?" screen.
 */
object Updater {
    private const val TAG = "Updater"
    private const val PREFS = "updater"

    /** Version that is downloaded and may be installed unnoticed. */
    private const val READY = "ready_version"

    /** Version Android would not install without a confirmation. */
    private const val REFUSED = "refused_version"
    private const val REPORTED = "reported_version"
    private const val SILENT = "silent_install"
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private data class Available(val versionCode: Int, val download: HttpTarget, val sha256: String?)

    /**
     * Returns a short result text (also kept for the settings screen).
     * [manual] = someone pressed the button in the settings: install now, even if Android asks to confirm.
     */
    suspend fun check(ctx: Context, manual: Boolean = false): String = lock.withLock {
        val target = (ctx.applicationContext as SeniorLauncherApp).configRepository.config.value.updates
            ?.takeIf { it.url.isNotBlank() } ?: return@withLock "no update URL"
        val result = runCatching {
            val body = Maintenance.httpGet(target.copy(headers = target.headers + ("Accept" to "application/vnd.github+json")))
                ?: return@runCatching "check failed (no answer)"
            val found = parse(body, target) ?: return@runCatching "check failed (unknown format)"
            if (found.versionCode <= BuildConfig.VERSION_CODE) return@runCatching "up to date (v${BuildConfig.VERSION_CODE})"
            val apk = alreadyDownloaded(ctx, found) ?: download(ctx, found)
                ?: return@runCatching "download of v${found.versionCode} failed"
            when {
                manual -> {
                    startInstall(ctx, apk, found.versionCode, silent = false)
                    "installing v${found.versionCode}…"
                }
                canInstallSilently(ctx, apk) && prefs(ctx).getInt(REFUSED, 0) != found.versionCode -> {
                    prefs(ctx).edit().putInt(READY, found.versionCode).apply()
                    "v${found.versionCode} ready, will be installed at night"
                }
                else -> {
                    reportWaiting(ctx, found.versionCode)
                    "v${found.versionCode} ready, waiting for the update button in the settings"
                }
            }
        }.getOrElse { Log.w(TAG, "Update failed", it); "error: ${it.javaClass.simpleName} ${it.message.orEmpty()}" }
        save(ctx, result)
        EventLog.add(ctx, if (result.startsWith("error") || result.contains("failed")) LogKind.PROBLEM else LogKind.UPDATE, "Update check: $result")
        result
    }

    /**
     * Installs a downloaded update when nobody can notice: at night, with the screen off for a while
     * and no call or music. Called every now and then; does nothing when there is no update waiting.
     */
    suspend fun installIfIdle(ctx: Context) = lock.withLock {
        val version = prefs(ctx).getInt(READY, 0)
        if (version == 0) return@withLock
        val apk = apkFile(ctx)
        if (version <= BuildConfig.VERSION_CODE || archiveVersion(ctx, apk) != version) {
            prefs(ctx).edit().remove(READY).apply() // installed, or the file is gone: the next check looks again
            return@withLock
        }
        val config = (ctx.applicationContext as SeniorLauncherApp).configRepository.config.value
        if (!Maintenance.isNight(config) || !PhoneUse.isIdle(ctx)) return@withLock
        // Cleared first, so a failing install is tried again after the next check and not in a loop.
        prefs(ctx).edit().remove(READY).apply()
        runCatching { startInstall(ctx, apk, version, silent = true) }.onFailure {
            Log.w(TAG, "Silent install failed", it)
            EventLog.add(ctx, LogKind.PROBLEM, "Installing v$version failed: ${it.message.orEmpty()}")
        }
    }

    /** Android wants a confirmation after all: keep it off the screen and leave it to the settings button. */
    internal fun confirmationRefused(ctx: Context, sessionId: Int) {
        runCatching { ctx.packageManager.packageInstaller.abandonSession(sessionId) }
        val version = archiveVersion(ctx, apkFile(ctx)) ?: return
        prefs(ctx).edit().putInt(REFUSED, version).apply()
        reportWaiting(ctx, version)
        EventLog.add(ctx, LogKind.UPDATE, "v$version needs the update button in the settings")
    }

    /** True once after an update that was installed unnoticed. */
    internal fun takeSilentFlag(ctx: Context): Boolean {
        val silent = prefs(ctx).getBoolean(SILENT, false)
        prefs(ctx).edit().remove(SILENT).apply()
        return silent
    }

    /** Tells the status URL, once per version, that an update waits for the button in the settings. */
    private fun reportWaiting(ctx: Context, version: Int) {
        if (prefs(ctx).getInt(REPORTED, 0) == version) return
        prefs(ctx).edit().putInt(REPORTED, version).apply()
        Events.send(ctx, "update_available", mapOf("from" to BuildConfig.VERSION_CODE.toString(), "to" to version.toString()), retries = 3)
    }

    /**
     * Without device owner, Android 12+ lets an app update itself silently only when the new version
     * targets a recent Android: https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams#setRequireUserAction(int)
     */
    private fun canInstallSilently(ctx: Context, apk: File): Boolean {
        if (DeviceOwner.isOwner(ctx)) return true
        if (!Permissions.canInstallUpdates(ctx)) return false
        val target = ctx.packageManager.getPackageArchiveInfo(apk.path, 0)?.applicationInfo?.targetSdkVersion ?: return false
        return target >= silentTargetSdk(Build.VERSION.SDK_INT)
    }

    internal fun silentTargetSdk(sdk: Int): Int = when {
        sdk < 31 -> Int.MAX_VALUE
        sdk <= 33 -> if (sdk == 33) 30 else 29
        sdk == 34 -> 31
        else -> sdk - 2 // 35 -> 33, 36 -> 34, 37 -> 35; later versions are expected to go on like this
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
        val out = apkFile(ctx)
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
                        if ((archiveVersion(ctx, out) ?: 0) <= BuildConfig.VERSION_CODE) {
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

    private fun apkFile(ctx: Context) = File(ctx.cacheDir, "update.apk")

    /** The version of a downloaded APK, or null when it is missing, broken or another app. */
    private fun archiveVersion(ctx: Context, apk: File): Int? {
        val info = apk.takeIf { it.exists() }?.let { ctx.packageManager.getPackageArchiveInfo(it.path, 0) }
            ?.takeIf { it.packageName == ctx.packageName } ?: return null
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else info.versionCode
    }

    /** An update can wait for days: don't download it again at every check. */
    private suspend fun alreadyDownloaded(ctx: Context, a: Available): File? = withContext(Dispatchers.IO) {
        apkFile(ctx).takeIf { f ->
            archiveVersion(ctx, f) == a.versionCode && (a.sha256 == null || sha256(f).equals(a.sha256, ignoreCase = true))
        }
    }

    private fun startInstall(ctx: Context, apk: File, version: Int, silent: Boolean) {
        // commit(), not apply(): the install ends this process.
        prefs(ctx).edit().putBoolean(SILENT, silent).commit()
        installApk(ctx, apk, silent)
        Events.send(ctx, "update_started", mapOf("from" to BuildConfig.VERSION_CODE.toString(), "to" to version.toString()), retries = 0)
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

    internal fun installApk(ctx: Context, apk: File, silent: Boolean, packageName: String = ctx.packageName) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val answer = Intent(ctx, UpdateStatusReceiver::class.java)
                .putExtra(UpdateStatusReceiver.EXTRA_SILENT, silent)
                .putExtra(UpdateStatusReceiver.EXTRA_PACKAGE, packageName)
            val pi = PendingIntent.getBroadcast(ctx, id, answer, flags)
            session.commit(pi.intentSender)
        }
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun save(ctx: Context, text: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("last", "${Instant.now()} $text").putLong("last_check", System.currentTimeMillis()).apply()
    }

    fun lastResult(ctx: Context): String? = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("last", null)

    fun lastCheck(ctx: Context): Long = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("last_check", 0L)
}

/** Gets the installer's answer; shows Android's "Update?" screen only after the button in the settings. */
class UpdateStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                if (intent.getBooleanExtra(EXTRA_SILENT, true)) {
                    Updater.confirmationRefused(context, intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1))
                    return
                }
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { runCatching { context.startActivity(it) } }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // the app restarts; BootReceiver reports "updated"
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Log.w("Updater", "Install failed: $status $msg")
                val app = intent.getStringExtra(EXTRA_PACKAGE)
                EventLog.add(context, LogKind.PROBLEM, "Install failed: ${app.orEmpty()} $msg")
                if (app == WifiHelper.PACKAGE) return
                Events.send(context, "update_failed", mapOf("status" to status.toString(), "message" to msg), retries = 0)
            }
        }
    }

    companion object {
        const val EXTRA_SILENT = "silent"
        const val EXTRA_PACKAGE = "package"
    }
}

/** After an update: report it and bring the home screen back, unless nobody should notice. */
internal fun onPackageReplaced(ctx: Context) {
    Events.send(ctx, "updated", mapOf("version" to BuildConfig.VERSION_CODE.toString()), retries = 3)
    // The screen is off, and Android restarts the home screen by itself if it was showing.
    if (Updater.takeSilentFlag(ctx)) return
    runCatching {
        ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
