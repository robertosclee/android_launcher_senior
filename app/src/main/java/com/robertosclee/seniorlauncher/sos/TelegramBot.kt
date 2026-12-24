package com.robertosclee.seniorlauncher.sos

import android.location.Location
import com.robertosclee.seniorlauncher.UserAgent
import com.robertosclee.seniorlauncher.config.TelegramChat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** The few Telegram Bot API calls the SOS alert needs. See https://core.telegram.org/bots/api */
class TelegramBot(token: String, private val api: String = "https://api.telegram.org") {
    private val token = token.trim()

    /** Answer of Telegram. [newChatId]: the group was upgraded and has this id from now on. */
    class Result(val ok: Boolean, val error: String?, val newChatId: Long?, internal val body: JsonObject?)

    suspend fun sendText(chatId: Long, text: String): Result =
        call("sendMessage", mapOf("chat_id" to "$chatId", "text" to text))

    suspend fun sendLocation(chatId: Long, location: Location): Result = call(
        "sendLocation",
        mapOf("chat_id" to "$chatId", "latitude" to "${location.latitude}", "longitude" to "${location.longitude}"),
    )

    suspend fun sendPhoto(chatId: Long, photo: File, caption: String): Result =
        call("sendPhoto", mapOf("chat_id" to "$chatId", "caption" to caption), "photo" to photo)

    /** Groups the bot was added to and people who wrote to it, in the last 24 hours. */
    suspend fun findChats(): Pair<List<TelegramChat>, String?> {
        val r = call("getUpdates", mapOf("timeout" to "0"))
        if (!r.ok) return emptyList<TelegramChat>() to r.error
        val chats = (r.body?.get("result") as? JsonArray).orEmpty().flatMap { update ->
            (update as? JsonObject)?.values.orEmpty().mapNotNull { chatOf(it as? JsonObject) }
        }
        return chats.associateBy { it.id }.values.toList() to null
    }

    private fun chatOf(event: JsonObject?): TelegramChat? {
        // After an upgrade to a supergroup the old group id no longer works.
        if (event == null || event["migrate_to_chat_id"] != null) return null
        val chat = event["chat"] as? JsonObject ?: return null
        val id = chat["id"]?.jsonPrimitive?.longOrNull ?: return null
        fun f(k: String) = chat[k]?.jsonPrimitive?.contentOrNull
        val title = f("title") ?: listOfNotNull(f("first_name"), f("last_name")).joinToString(" ")
        return TelegramChat(id, title.ifBlank { f("username") ?: "$id" })
    }

    /** Never throws; errors come back without the address, because that contains the token. */
    private suspend fun call(method: String, fields: Map<String, String>, file: Pair<String, File>? = null): Result =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val c = URL("$api/bot$token/$method").openConnection() as HttpURLConnection
                conn = c
                val boundary = "sos-" + UUID.randomUUID()
                c.requestMethod = "POST"
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                c.doOutput = true
                UserAgent.applyTo(c)
                c.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                val body = multipart(boundary, fields, file)
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
                val json = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
                val ok = code in 200..299 && json?.get("ok")?.jsonPrimitive?.booleanOrNull == true
                Result(
                    ok = ok,
                    error = if (ok) null else json?.get("description")?.jsonPrimitive?.contentOrNull ?: "HTTP $code",
                    newChatId = (json?.get("parameters") as? JsonObject)?.get("migrate_to_chat_id")?.jsonPrimitive?.longOrNull,
                    body = json,
                )
            } catch (e: Exception) {
                Result(false, e.javaClass.simpleName, null, null)
            } finally {
                conn?.disconnect()
            }
        }

    private fun multipart(boundary: String, fields: Map<String, String>, file: Pair<String, File>?): ByteArray {
        val out = ByteArrayOutputStream()
        fun text(s: String) = out.write(s.toByteArray(Charsets.UTF_8))
        for ((k, v) in fields) text("--$boundary\r\nContent-Disposition: form-data; name=\"$k\"\r\n\r\n$v\r\n")
        if (file != null) {
            text("--$boundary\r\nContent-Disposition: form-data; name=\"${file.first}\"; filename=\"${file.second.name}\"\r\nContent-Type: image/jpeg\r\n\r\n")
            out.write(file.second.readBytes())
            text("\r\n")
        }
        text("--$boundary--\r\n")
        return out.toByteArray()
    }
}
