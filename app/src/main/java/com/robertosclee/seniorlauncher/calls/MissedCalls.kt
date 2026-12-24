package com.robertosclee.seniorlauncher.calls

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.util.Log
import androidx.core.content.ContextCompat
import com.robertosclee.seniorlauncher.background.EventLog
import com.robertosclee.seniorlauncher.background.LogKind
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.math.abs

/** Missed calls from one person; [source] and [time] are those of the latest one. */
@Serializable
data class MissedCall(
    val source: CallSource,
    /** Blank = unknown caller. */
    val name: String,
    val number: String? = null,
    val contactId: Long? = null,
    val time: Long,
    val count: Int = 1,
) {
    /** The same for all calls from one person, also when phone and WhatsApp are mixed. */
    val person: String get() = contactId?.let { "id$it" } ?: digits(number).ifEmpty { name.lowercase() }

    val canCallBack: Boolean get() = !number.isNullOrBlank() || (source != CallSource.PHONE && contactId != null)

    /** Whether the caller is the person on this contact tile. */
    fun isFrom(tile: Tile): Boolean = (contactId != null && tile.contactId == contactId) ||
        digits(number).let { it.length >= 6 && it == digits(tile.phoneNumber) }

    /** A contact tile that calls back the way the call came in. */
    fun callBackTile() = Tile(
        id = "missed:$person",
        type = TileType.CONTACT,
        label = name,
        contactId = contactId,
        phoneNumber = number,
        action = when (source) {
            CallSource.PHONE -> ContactAction.PHONE_CALL
            CallSource.WHATSAPP -> ContactAction.WHATSAPP_CALL
            CallSource.WHATSAPP_VIDEO -> ContactAction.WHATSAPP_VIDEO
        },
    )
}

/**
 * Missed calls that take the place of the photos on the home screen, until they are cleared or
 * the caller has been called back.
 *  - Phone: read from the phone's call log.
 *  - WhatsApp keeps no call log for other apps. A call is missed when its "incoming call"
 *    notification goes away without an answer, or when WhatsApp says so in a notification
 *    (for example when the phone was off while someone called).
 *
 * Works on its own: the big call buttons may be switched off.
 */
object MissedCalls {
    private const val TAG = "MissedCalls"
    private const val PREFS = "missed_calls"
    private const val SINCE = "since"
    private const val WHATSAPP_CALLS = "whatsapp"
    private const val CLEARED = "cleared_"
    private const val KEEP_MS = 7 * 24 * 3600_000L
    /** How long after the ringing stops the phone shows whether the call was answered. */
    private const val ANSWER_CHECK_MS = 2_500L
    /** Two signs of a missed WhatsApp call this close together are about the same call. */
    private const val SAME_CALL_MS = 15_000L

    private val json = Json { ignoreUnknownKeys = true }
    private val handler = Handler(Looper.getMainLooper())

    private val _calls = MutableStateFlow<List<MissedCall>>(emptyList())

    /** One per person, latest first. */
    val calls: StateFlow<List<MissedCall>> = _calls.asStateFlow()

    /** Reads everything again. Not for the main thread. */
    @Synchronized
    fun refresh(ctx: Context) {
        val prefs = prefs(ctx)
        val now = System.currentTimeMillis()
        // Calls from before this feature was installed are not shown.
        if (!prefs.contains(SINCE)) prefs.edit().putLong(SINCE, now).apply()
        val since = maxOf(prefs.getLong(SINCE, now), now - KEEP_MS)
        val open = (phoneCalls(ctx, since) + whatsappCalls(ctx)).filter { it.time > since && it.time > clearedAt(ctx, it.person) }
        _calls.value = open.groupBy { it.person }.values
            .map { calls -> calls.maxBy { it.time }.copy(count = calls.sumOf { it.count }) }
            .sortedByDescending { it.time }
    }

    /** Forgets the missed calls of [person]: cleared, or there has been contact since. */
    @Synchronized
    fun clear(ctx: Context, person: String) {
        prefs(ctx).edit().putLong(CLEARED + person, System.currentTimeMillis()).apply()
        _calls.value = _calls.value.filter { it.person != person }
    }

    /** A contact tile was used to call someone. */
    fun called(ctx: Context, tile: Tile) {
        if (tile.type != TileType.CONTACT || tile.action == ContactAction.WHATSAPP_MESSAGE) return
        _calls.value.filter { it.isFrom(tile) }.forEach { clear(ctx, it.person) }
    }

    // ------------------------------------------------------------------ phone

    private fun phoneCalls(ctx: Context, since: Long): List<MissedCall> {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val missed = mutableListOf<Pair<String?, Long>>()
        /** Callers there has been contact with; the log is read from new to old. */
        val spoken = mutableSetOf<String>()
        runCatching {
            ctx.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE, CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME),
                "${CallLog.Calls.DATE} > ?",
                arrayOf(since.toString()),
                "${CallLog.Calls.DATE} DESC",
            )?.use { c ->
                while (c.moveToNext()) {
                    // WhatsApp calls are handled below, should WhatsApp ever put them in the call log.
                    if (c.getString(3).orEmpty().startsWith("com.whatsapp")) continue
                    // Hidden numbers are empty, or "-1" and "-2" on old phones.
                    val number = c.getString(0)?.takeIf { it.isNotBlank() && !it.startsWith("-") }
                    when (c.getInt(2)) {
                        CallLog.Calls.MISSED_TYPE -> if (number == null || digits(number) !in spoken) missed += number to c.getLong(1)
                        CallLog.Calls.INCOMING_TYPE, CallLog.Calls.OUTGOING_TYPE -> if (number != null) spoken += digits(number)
                    }
                }
            }
        }.onFailure { Log.w(TAG, "Call log", it) }
        return missed.groupBy { digits(it.first) }.values.map { calls ->
            val number = calls.first().first
            val (name, contactId) = runCatching { IncomingCalls.lookup(ctx, number) }.getOrDefault(null to null)
            MissedCall(CallSource.PHONE, name ?: number.orEmpty(), number, contactId, calls.first().second, calls.size)
        }
    }

    // ------------------------------------------------------------------ whatsapp

    private data class Ringing(val source: CallSource, val name: String, val contactId: Long?)

    /** WhatsApp calls ringing now, by notification key. */
    private val ringing = mutableMapOf<String, Ringing>()

    /** Also called again when WhatsApp updates the notification while it rings. */
    @Synchronized
    fun whatsappRinging(ctx: Context, key: String, source: CallSource, name: String) {
        ringing.getOrPut(key) { Ringing(source, name, contactId(ctx, name)) }
    }

    /** A call is going on: what was ringing has been answered. */
    @Synchronized
    fun whatsappAnswered(ctx: Context) {
        ringing.values.forEach { clear(ctx, whatsappCall(it.source, it.name, it.contactId, 0).person) }
        ringing.clear()
    }

    @Synchronized
    fun whatsappDeclined(key: String) {
        ringing.remove(key)
    }

    /** The ringing stopped. Wait a moment to see whether that is because the call was answered. */
    fun whatsappStopped(ctx: Context, key: String) {
        val app = ctx.applicationContext
        val stoppedAt = System.currentTimeMillis()
        handler.postDelayed({ checkAnswered(app, key, stoppedAt) }, ANSWER_CHECK_MS)
    }

    @Synchronized
    private fun checkAnswered(ctx: Context, key: String, stoppedAt: Long) {
        val call = ringing[key] ?: return
        val mode = (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).mode
        if (mode == AudioManager.MODE_IN_COMMUNICATION) return whatsappAnswered(ctx)
        ringing.remove(key)
        // WhatsApp replaced the notification by another one; the call is still ringing.
        if (ringing.values.any { it.name == call.name }) return
        addWhatsapp(ctx, whatsappCall(call.source, call.name, call.contactId, stoppedAt))
    }

    /** WhatsApp's own "missed call" notification. */
    fun whatsappMissed(ctx: Context, source: CallSource, name: String, time: Long) =
        addWhatsapp(ctx, whatsappCall(source, name, contactId(ctx, name), time))

    private fun whatsappCall(source: CallSource, name: String, contactId: Long?, time: Long) = MissedCall(
        source = source,
        name = name,
        // For someone who is not in the contacts, WhatsApp shows the number as the name.
        number = name.takeIf { contactId == null && Regex("""\+?[\d\s()\-]{6,}""").matches(it) },
        contactId = contactId,
        time = time,
    )

    @Synchronized
    private fun addWhatsapp(ctx: Context, call: MissedCall) {
        val calls = whatsappCalls(ctx)
        val old = calls.firstOrNull { it.person == call.person }
        val clearedAt = clearedAt(ctx, call.person)
        // Already known, or an old notification that is shown again.
        if (call.time <= clearedAt) return
        if (old != null && (call.time <= old.time || abs(call.time - old.time) < SAME_CALL_MS)) return
        val count = if (old != null && old.time > clearedAt) old.count + 1 else 1
        val keepFrom = System.currentTimeMillis() - KEEP_MS
        val updated = calls.filter { it.person != call.person && it.time > keepFrom } + call.copy(count = count)
        prefs(ctx).edit()
            .putString(WHATSAPP_CALLS, json.encodeToString(ListSerializer(MissedCall.serializer()), updated)).apply()
        EventLog.add(ctx, LogKind.CALL, "Missed ${call.source.name.lowercase().replace('_', ' ')} call: ${call.name}")
        refresh(ctx)
    }

    private fun whatsappCalls(ctx: Context): List<MissedCall> = runCatching {
        json.decodeFromString(ListSerializer(MissedCall.serializer()), prefs(ctx).getString(WHATSAPP_CALLS, null) ?: "[]")
    }.getOrDefault(emptyList())

    /** "Missed voice call", "2 gemiste oproepen", "未接語音通話". Chat messages do not count, whatever they say. */
    fun isMissedCall(n: Notification): Boolean {
        if (n.extras.containsKey(Notification.EXTRA_MESSAGES)) return false
        if (n.category == "missed_call") return true // Notification.CATEGORY_MISSED_CALL, Android 12+
        val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        return MISSED_TEXT.containsMatchIn(text)
    }

    private val MISSED_TEXT =
        Regex("""^(\d+ )?(missed .{0,12}calls?|gemiste? .{0,12}(oproep(en)?|gesprek(ken)?))$|^.{0,6}未接.{0,8}$""", RegexOption.IGNORE_CASE)

    // ------------------------------------------------------------------ helpers

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun clearedAt(ctx: Context, person: String) = prefs(ctx).getLong(CLEARED + person, 0L)

    private fun contactId(ctx: Context, name: String) =
        runCatching { IncomingCalls.contactIdForName(ctx, name) }.getOrNull()
}

/** Last 9 digits: "+31 6 1234 5678" and "06-12345678" match. */
internal fun digits(number: String?): String = number.orEmpty().filter { it.isDigit() }.takeLast(9)
