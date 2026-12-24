package com.robertosclee.seniorlauncher.config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/** One changed setting: its JSON name, and lines such as "60 → 80" or "+ Anna". Never contains a PIN or key. */
@Serializable
data class SettingChange(val key: String, val details: List<String>)

private const val MAX_LINES = 12
private const val MAX_TEXT = 80

/** What is different in [after], setting by setting. */
fun settingChanges(before: LauncherConfig, after: LauncherConfig): List<SettingChange> {
    val old = before.toJson()
    val new = after.toJson()
    return new.keys.filter { old[it] != new[it] }.map { key ->
        val lines = mutableListOf<String>()
        describe("", key, old[key] ?: JsonNull, new[key] ?: JsonNull, isSecret(key), lines)
        SettingChange(key, if (lines.size > MAX_LINES) lines.take(MAX_LINES) + "…" else lines)
    }
}

/** Adds a line per difference; [path] says where inside the setting it is. */
private fun describe(path: String, name: String, old: JsonElement, new: JsonElement, secret: Boolean, lines: MutableList<String>) {
    if (old == new || (isEmpty(old) && isEmpty(new))) return
    val prefix = if (path.isEmpty()) "" else "$path: "
    val items = listOf(old, new).filterIsInstance<JsonArray>().flatten()
    when {
        // The values stay out of the log; that they changed is enough.
        secret && old !is JsonObject && new !is JsonObject -> lines += "$prefix$HIDDEN_SECRET"
        listOf(old, new).all { it is JsonObject || it is JsonNull } -> {
            val a = old as? JsonObject ?: JsonObject(emptyMap())
            val b = new as? JsonObject ?: JsonObject(emptyMap())
            for (field in a.keys + b.keys) {
                describe(join(path, field), field, a[field] ?: JsonNull, b[field] ?: JsonNull, secret || isSecret(field), lines)
            }
        }
        items.isNotEmpty() && items.all { it is JsonObject } -> describeItems(path, old, new, lines)
        else -> lines += "$prefix${show(name, old)} → ${show(name, new)}"
    }
}

/** Lists of buttons, reminders, SOS contacts, ...: which were added, removed, changed or moved. */
private fun describeItems(path: String, old: JsonElement, new: JsonElement, lines: MutableList<String>) {
    fun byId(list: JsonElement) = (list as? JsonArray).orEmpty().map { it as JsonObject }.associateBy { it.text("id") ?: title(it) }
    val a = byId(old)
    val b = byId(new)
    val before = lines.size
    val prefix = if (path.isEmpty()) "" else "$path: "
    (a - b.keys).values.forEach { lines += "$prefix− ${title(it)}" }
    (b - a.keys).values.forEach { lines += "$prefix+ ${title(it)}" }
    for (id in b.keys intersect a.keys) describe(join(path, title(b.getValue(id))), "", a.getValue(id), b.getValue(id), false, lines)
    if (lines.size == before) lines += "$prefix${b.values.joinToString { title(it) }.short()}"
}

/** Not filled in: null and "" mean the same. */
private fun isEmpty(value: JsonElement) = value is JsonPrimitive && value.contentOrNull.isNullOrBlank()

private fun join(path: String, name: String) = if (path.isEmpty()) name else "$path, $name"

private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun title(item: JsonObject): String =
    (item.text("label") ?: item.text("text") ?: item.text("name") ?: item.text("title") ?: item.text("id") ?: "?").short()

private fun show(name: String, value: JsonElement): String = when {
    value is JsonNull -> "–"
    value is JsonArray -> value.joinToString { show(name, it) }.ifEmpty { "–" }.short()
    value is JsonPrimitive && name.endsWith("color", ignoreCase = true) && value.longOrNull != null ->
        "#%06X".format(value.longOrNull!! and 0xFFFFFF)
    value is JsonPrimitive -> value.contentOrNull.orEmpty().ifBlank { "–" }.short()
    else -> value.toString().short()
}

private fun String.short() = if (length > MAX_TEXT) take(MAX_TEXT) + "…" else this
