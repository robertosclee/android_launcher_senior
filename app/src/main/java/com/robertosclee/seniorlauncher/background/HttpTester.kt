package com.robertosclee.seniorlauncher.background

import com.robertosclee.seniorlauncher.UserAgent
import android.content.Context
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.config.HttpTarget
import com.robertosclee.seniorlauncher.config.requestHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.net.HttpURLConnection
import java.net.URL

/** What the settings screen's "Test" buttons try. */
enum class TestKind { STATUS, TRACKING, COMMANDS, REMOTE_SETTINGS, UPDATES }

/**
 * Sends one request exactly like the background job would, and returns a readable report:
 * a short verdict first (Cloudflare Access, JSON, meaning), then the request, the HTTP status,
 * response headers and body. Nothing is applied: a command is not run, settings are not changed,
 * no update is installed. Only the status and tracking tests really post (event "test"), because posting is
 * what it checks.
 */
object HttpTester {
    private const val MAX_BODY = 20_000
    private val pretty = Json { prettyPrint = true }

    private class Response(val code: Int, val message: String, val headers: Map<String, String>, val body: String?, val ms: Long)

    suspend fun run(ctx: Context, kind: TestKind, target: HttpTarget): String = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext as SeniorLauncherApp
        val config = app.configRepository.config.value
        // Same body as the real report (full JSON, or the body template filled in).
        val posts = kind == TestKind.STATUS || kind == TestKind.TRACKING
        val status = if (posts) {
            Maintenance.statusRequest(
                app, config, target, "test", GuardianService.lastLocation, GuardianService.movingNow, emptyList(), mapOf("event" to "test"),
            )
        } else {
            null
        }
        val headers = when (kind) {
            TestKind.UPDATES -> target.requestHeaders() + ("Accept" to "application/vnd.github+json")
            TestKind.STATUS, TestKind.TRACKING -> mapOf("Content-Type" to status!!.contentType) + target.requestHeaders()
            else -> mapOf("Accept" to "application/json, text/plain") + target.requestHeaders()
        }
        val body = status?.body
        val method = if (body != null) "POST" else "GET"

        val started = System.currentTimeMillis()
        val result: Result<Response> = runCatching {
            val conn = URL(target.url.trim()).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                val timeout = if (kind == TestKind.TRACKING) LocationTracker.POST_TIMEOUT_MS else 15_000
                conn.connectTimeout = timeout
                conn.readTimeout = timeout
                if (kind == TestKind.TRACKING && config.trackTrustAnyCertificate) InsecureTls.applyTo(conn)
                // Do not follow redirects: a redirect to Cloudflare's login page is what we want to see.
                conn.instanceFollowRedirects = false
                UserAgent.applyTo(conn)
                headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
                if (body != null) {
                    conn.doOutput = true
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val ms = System.currentTimeMillis() - started
                val respHeaders = conn.headerFields.filterKeys { it != null }
                    .mapValues { it.value.joinToString(", ") }
                val stream = if (code >= 400) conn.errorStream else conn.inputStream
                val text = runCatching { stream?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
                Response(code, conn.responseMessage.orEmpty(), respHeaders, text, ms)
            } finally {
                conn.disconnect()
            }
        }

        val verdict = mutableListOf<String>()
        val details = StringBuilder()
        result.onSuccess { r ->
            cloudflare(headers, r)?.let { verdict += it }
            if (r.code in 200..299) verdict += content(app, kind, target, r.body.orEmpty())
            else if (verdict.none { it.contains("✗") }) verdict += "✗ HTTP ${r.code} ${r.message}"
        }.onFailure { e ->
            verdict += "✗ No answer: ${e.javaClass.simpleName} ${e.message.orEmpty()}"
        }

        details.appendLine("$method ${target.url.trim()}")
        headers.forEach { (k, v) -> details.appendLine("$k: ${mask(k, v)}") }
        if (body != null) details.appendLine().appendLine(pretty(body))
        details.appendLine().appendLine("────────────")
        result.onSuccess { r ->
            details.appendLine("HTTP ${r.code} ${r.message}  (${r.ms} ms)")
            listOf("Content-Type", "Content-Length", "Location", "Server", "CF-RAY", "Date").forEach { h ->
                header(r, h)?.let { details.appendLine("$h: $it") }
            }
            r.body?.let { b ->
                details.appendLine().appendLine(
                    if (b.isBlank()) "(empty body)"
                    else pretty(b).let { if (it.length > MAX_BODY) it.take(MAX_BODY) + "\n… (${it.length} characters, cut)" else it },
                )
            }
        }.onFailure { e ->
            details.appendLine("FAILED after ${System.currentTimeMillis() - started} ms")
            details.appendLine("${e.javaClass.simpleName}: ${e.message.orEmpty()}")
        }

        val ok = verdict.none { it.contains("✗") }
        EventLog.add(
            app,
            if (ok) LogKind.SETTINGS else LogKind.PROBLEM,
            "Test ${kind.name.lowercase().replace('_', ' ')}: " + verdict.joinToString(" · ").take(160),
        )
        (verdict.joinToString("\n") + "\n\n════════════\n" + details.toString()).trimEnd()
    }

    private fun header(r: Response, name: String): String? =
        r.headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    /** Whether Cloudflare Access let the request through, or null when Cloudflare is not involved. */
    private fun cloudflare(sent: Map<String, String>, r: Response): String? {
        val tokenSent = sent.keys.any { it.equals("CF-Access-Client-Id", true) } &&
            sent.keys.any { it.equals("CF-Access-Client-Secret", true) }
        val viaCloudflare = header(r, "Server").equals("cloudflare", true) || header(r, "CF-RAY") != null
        val location = header(r, "Location").orEmpty()
        val loginPage = location.contains("cloudflareaccess.com") || location.contains("/cdn-cgi/access/") ||
            (r.body.orEmpty().contains("cloudflareaccess.com") && r.code !in 200..299)
        val blockedHint = if (tokenSent) {
            "the service token was not accepted. Check the Client ID and Secret, that the token has not expired, " +
                "and that the Access application has a policy with action \"Service Auth\" that includes this token."
        } else {
            "no service token was sent. Add the headers CF-Access-Client-Id and CF-Access-Client-Secret."
        }
        return when {
            loginPage -> "✗ Cloudflare Access: sent to the login page – $blockedHint"
            viaCloudflare && r.code == 403 && r.body.orEmpty().contains("Access", ignoreCase = true) ->
                "✗ Cloudflare Access: forbidden (403) – $blockedHint"
            viaCloudflare && r.code in 300..399 -> "✗ Cloudflare: redirect to $location"
            viaCloudflare && tokenSent -> "✓ Cloudflare Access: service token accepted"
            viaCloudflare -> "✓ Cloudflare: passed (no Access login asked)"
            tokenSent -> "• Not behind Cloudflare: the CF-Access headers are not needed here"
            else -> null
        }.let { line ->
            // Past Cloudflare, but the server behind it said no (e.g. wrong Home Assistant token).
            if (line != null && line.startsWith("✓") && r.code in listOf(401, 403)) {
                "$line\n✗ The server behind it refused (HTTP ${r.code}): check the Authorization header / token"
            } else if (line == null && r.code in listOf(401, 403)) {
                "✗ The server refused (HTTP ${r.code}): check the Authorization header / token"
            } else line
        }
    }

    /** Is the answer valid JSON, and what would the launcher do with it? */
    private fun content(app: SeniorLauncherApp, kind: TestKind, target: HttpTarget, body: String): List<String> {
        if (kind == TestKind.STATUS) return listOf("✓ Status report accepted")
        if (kind == TestKind.TRACKING) return listOf("✓ Location accepted")
        val trimmed = body.trim()
        val jsonError = runCatching { Json.parseToJsonElement(trimmed) }.exceptionOrNull()
        val lines = mutableListOf<String>()
        when {
            trimmed.isEmpty() -> lines += (if (kind == TestKind.COMMANDS) "• Empty answer" else "✗ Empty answer")
            jsonError == null -> lines += "✓ JSON is valid"
            kind == TestKind.COMMANDS && !trimmed.startsWith("{") && !trimmed.startsWith("[") ->
                lines += "• Plain text, not JSON (allowed for commands)"
            trimmed.startsWith("<") -> lines += "✗ Not JSON but an HTML page (a login or error page?)"
            else -> lines += "✗ JSON is not valid: ${firstLine(jsonError.message)}"
        }
        when (kind) {
            TestKind.COMMANDS -> {
                val cmd = RemoteCommands.parse(body)
                lines += when {
                    cmd == null -> "• No command in this answer: nothing would happen"
                    cmd.name in KNOWN_COMMANDS -> "✓ Command \"${cmd.name}\"" + (cmd.text?.let { " with text \"$it\"" } ?: "") +
                        " (id ${cmd.id}" + (cmd.at?.let { ", from $it" } ?: "") + "). Not run by this test."
                    else -> "• \"${cmd.name}\" is not a command this app knows: nothing would happen"
                }
            }
            TestKind.REMOTE_SETTINGS -> if (jsonError == null) {
                lines += app.configRepository.parseError(body)?.let { "✗ Not a valid settings file: $it" }
                    ?: "✓ Valid settings file. Not applied by this test."
            }
            TestKind.UPDATES -> if (jsonError == null) {
                val d = Updater.describe(body, target)
                lines += (if (d.startsWith("latest")) "✓ " else "✗ ") + d
            }
            TestKind.STATUS, TestKind.TRACKING -> Unit
        }
        return lines
    }

    private fun firstLine(text: String?): String =
        text?.lineSequence()?.firstOrNull { it.isNotBlank() }?.take(200) ?: "unknown error"

    private val KNOWN_COMMANDS = setOf(
        "ring", "find", "message", "msg", "say", "stop", "volume", "report", "reload_config", "reload", "update",
    )

    /** Shows enough of a secret to recognise it, not enough to copy it from a screenshot. */
    private fun mask(name: String, value: String): String {
        val secret = name.equals("Authorization", true) || name.contains("secret", true) ||
            name.contains("token", true) || name.contains("key", true)
        if (!secret) return value
        val keep = value.substringBefore(' ', "").let { if (it.isEmpty()) "" else "$it " }
        val rest = value.removePrefix(keep)
        return keep + (if (rest.length <= 8) "••••" else rest.take(4) + "••••" + rest.takeLast(2))
    }

    private fun pretty(text: String): String = runCatching {
        pretty.encodeToString(JsonElement.serializer(), Json.parseToJsonElement(text))
    }.getOrDefault(text)
}
