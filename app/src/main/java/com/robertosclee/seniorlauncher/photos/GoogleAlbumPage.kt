package com.robertosclee.seniorlauncher.photos

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.longOrNull

/** One photo of a shared album. [url] is the picture itself; "=w1600-h1600" behind it gives a smaller one. */
@Serializable
data class SharedPhoto(
    val id: String,
    val url: String,
    /** When it was taken, as the clock said there (milliseconds as if that were UTC). */
    val takenLocal: Long? = null,
    /** When it was added to the album. */
    val added: Long? = null,
)

/** One answer of Google: at most a few hundred photos, and where the next ones are. */
internal class AlbumPart(
    val photos: List<SharedPhoto>,
    val next: String?,
    val albumId: String?,
    val title: String?,
    val key: String?,
)

/**
 * Reads the web page behind a shared Google Photos link. Google has no official way for apps to read shared albums
 * (removed from the Photos API in 2025), so this follows the data inside the page, which Google may change any time.
 */
internal object GoogleAlbumPage {
    /** Marks a video among the extra data of an item. */
    private const val VIDEO = "76647426"
    private const val LIST_CALL = "snAcKc"
    private val LINK = Regex("https://(?:photos\\.app\\.goo\\.gl/[\\w-]+|photos\\.google\\.com/(?:u/\\d+/)?share/[\\w-]+(?:\\?[\\w=&-]+)?)")

    /** The album link inside [text] (sharing often adds words around it), or null. */
    fun findLink(text: String): String? = LINK.find(text)?.value

    /** The first photos, out of the HTML page. Null when the page holds no album. */
    fun parsePage(html: String): AlbumPart? {
        var best: AlbumPart? = null
        var from = 0
        while (true) {
            val start = html.indexOf("AF_initDataCallback(", from)
            if (start < 0) return best
            from = start + 1
            val end = html.indexOf("</script>", start).let { if (it < 0) html.length else it }
            val data = html.indexOf("data:", start)
            if (data !in 0 until end) continue
            val part = array(html, data + "data:".length, end)?.let(::part) ?: continue
            if (best == null || part.photos.size > best.photos.size) best = part
        }
    }

    /** Body of the request for the photos after [token]. */
    fun nextRequest(albumId: String, token: String, key: String?): String {
        val args = buildJsonArray {
            add(JsonPrimitive(albumId))
            add(JsonPrimitive(token))
            add(JsonNull)
            add(JsonPrimitive(key))
        }
        val call = buildJsonArray {
            add(JsonPrimitive(LIST_CALL))
            add(JsonPrimitive(args.toString()))
            add(JsonNull)
            add(JsonPrimitive("generic"))
        }
        return JsonArray(listOf(JsonArray(listOf(call)))).toString()
    }

    const val NEXT_PATH = "https://photos.google.com/_/PhotosUi/data/batchexecute?rpcids=$LIST_CALL"

    /** The answer to [nextRequest], or null when it is not what we expect. */
    fun parseNext(body: String): AlbumPart? {
        // Starts with )]}' and may have lines with only a length in between.
        val start = body.indexOf("[[")
        if (start < 0) return null
        val calls = array(body, start, body.length) as? JsonArray ?: return null
        val answer = calls.firstOrNull { it.at(0).text() == "wrb.fr" && it.at(1).text() == LIST_CALL }
        val json = answer.at(2).text() ?: return null
        return parse(json)?.let(::part)
    }

    /** A value such as FdrFJe out of the page's settings, needed for the next requests. */
    fun setting(html: String, name: String): String? = Regex("\"$name\":\"([^\"\\\\]*)\"").find(html)?.groupValues?.get(1)

    private fun part(data: JsonElement): AlbumPart? {
        val items = data.at(1) as? JsonArray ?: return null
        val info = data.at(3)
        val photos = items.mapNotNull(::photo)
        val albumId = info.at(0).text()
        // Other data on the page is also a list; an album has photos, or at least an id.
        if (photos.isEmpty() && albumId?.startsWith("AF1Qip") != true) return null
        return AlbumPart(
            photos = photos,
            next = data.at(2).text()?.takeIf { it.isNotEmpty() },
            albumId = albumId,
            title = info.at(1).text()?.takeIf { it.isNotBlank() },
            key = info.at(19).text(),
        )
    }

    private fun photo(item: JsonElement): SharedPhoto? {
        val id = item.at(0).text() ?: return null
        val url = item.at(1).at(0).text() ?: return null
        // Both end up in a file name or a request.
        if (!ID.matches(id) || !PICTURE.matches(url)) return null
        if ((item as? JsonArray)?.any { it is JsonObject && VIDEO in it } == true) return null
        return SharedPhoto(
            id = id,
            url = url,
            takenLocal = item.at(2).number()?.let { it + (item.at(4).number() ?: 0) },
            added = item.at(5).number(),
        )
    }

    private val ID = Regex("[\\w-]{10,200}")
    private val PICTURE = Regex("https://[\\w-]+\\.googleusercontent\\.com/[\\w/-]+")

    /** Parses the array that begins at or right after [from]; text behind it is ignored. */
    private fun array(text: String, from: Int, end: Int): JsonElement? {
        var i = from
        while (i < end && text[i].isWhitespace()) i++
        if (i >= end || text[i] != '[') return null
        val start = i
        var depth = 0
        var quoted = false
        while (i < end) {
            when (text[i]) {
                '\\' -> if (quoted) i++
                '"' -> quoted = !quoted
                '[' -> if (!quoted) depth++
                ']' -> if (!quoted && --depth == 0) return parse(text.substring(start, i + 1))
            }
            i++
        }
        return null
    }

    private fun parse(json: String): JsonElement? = runCatching { Json.parseToJsonElement(json) }.getOrNull()

    private fun JsonElement?.at(index: Int): JsonElement? = (this as? JsonArray)?.getOrNull(index)
    private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonElement?.number(): Long? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
}
