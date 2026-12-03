package com.robertosclee.seniorlauncher.calls

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Parcelable
import android.provider.CallLog
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Unread WhatsApp messages from one chat, as seen in WhatsApp's notification. */
data class Unread(val name: String, val contactId: Long?, val count: Int)

data class BadgeCounts(val missedCalls: Int = 0, val unreadWhatsapp: Int = 0)

/**
 * Counts for the little red numbers on the tiles:
 *  - missed phone calls (from the call log, since the tile was last used),
 *  - unread WhatsApp messages (from WhatsApp's notifications; needs "Notification access").
 */
object Badges {
    private val WHATSAPP = setOf("com.whatsapp", "com.whatsapp.w4b")
    private const val PREFS = "badges"

    private val _whatsapp = MutableStateFlow<List<Unread>>(emptyList())
    val whatsapp: StateFlow<List<Unread>> = _whatsapp.asStateFlow()

    // ------------------------------------------------------------------ WhatsApp

    fun refreshWhatsapp(ctx: Context, active: Array<StatusBarNotification>?) {
        val list = active.orEmpty()
            .filter { it.packageName in WHATSAPP }
            .mapNotNull { sbn ->
                val n = sbn.notification
                if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return@mapNotNull null
                if (n.category == Notification.CATEGORY_CALL || n.extras.getInt("android.callType", 0) != 0) return@mapNotNull null
                if (n.extras.getBoolean("android.isGroupConversation", false)) return@mapNotNull null
                val title = n.extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
                    ?: n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                    ?: return@mapNotNull null
                // "Anna (3 messages)" -> "Anna"
                val name = title.replace(Regex("""\s*\(\d+.*\)\s*$"""), "").trim()
                if (name.isEmpty() || name.equals("WhatsApp", ignoreCase = true)) return@mapNotNull null
                val count = messageCount(n).coerceAtLeast(1)
                Unread(name, IncomingCalls.contactIdForName(ctx, name), count)
            }
            .groupBy { it.contactId?.toString() ?: it.name.lowercase() }
            .map { (_, v) -> v.first().copy(count = v.maxOf { it.count }) }
        _whatsapp.value = list
    }

    @Suppress("DEPRECATION")
    private fun messageCount(n: Notification): Int {
        val msgs: Array<Parcelable>? = if (Build.VERSION.SDK_INT >= 33) {
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
        } else {
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        }
        return msgs?.size ?: n.number
    }

    // ------------------------------------------------------------------ missed calls

    private data class Missed(val digits: String, val date: Long)

    private fun missedCalls(ctx: Context): List<Missed> {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val since = System.currentTimeMillis() - 7 * 24 * 3600_000L
        val out = mutableListOf<Missed>()
        runCatching {
            ctx.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE),
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NEW} = 1 AND ${CallLog.Calls.DATE} > ?",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString(), since.toString()),
                null,
            )?.use { c ->
                while (c.moveToNext()) out += Missed(key(c.getString(0)), c.getLong(1))
            }
        }
        return out
    }

    /** Last 9 digits: "+31 6 1234 5678" and "06-12345678" match. */
    private fun key(number: String?): String = number.orEmpty().filter { it.isDigit() }.takeLast(9)

    private fun seen(ctx: Context, tileId: String) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("seen_$tileId", 0L)

    /** Called when a tile is used: its missed-call number goes back to 0. */
    fun markSeen(ctx: Context, tileId: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("seen_$tileId", System.currentTimeMillis()).apply()
    }

    private fun defaultDialer(ctx: Context): String? =
        runCatching { (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).defaultDialerPackage }.getOrNull()

    /** Badge numbers per tile id. */
    fun countsFor(ctx: Context, tiles: List<Tile>, unread: List<Unread>): Map<String, BadgeCounts> {
        val missed = missedCalls(ctx)
        val dialer = defaultDialer(ctx)
        return tiles.associate { t ->
            val after = seen(ctx, t.id)
            t.id to when (t.type) {
                TileType.CONTACT -> {
                    val k = key(t.phoneNumber)
                    BadgeCounts(
                        missedCalls = if (k.length < 6) 0 else missed.count { it.digits == k && it.date > after },
                        unreadWhatsapp = unread.filter {
                            (t.contactId != null && it.contactId == t.contactId) || it.name.equals(t.label, ignoreCase = true)
                        }.sumOf { it.count },
                    )
                }
                TileType.APP -> when (t.packageName) {
                    dialer -> BadgeCounts(missedCalls = missed.count { it.date > after })
                    in WHATSAPP -> BadgeCounts(unreadWhatsapp = unread.sumOf { it.count })
                    else -> BadgeCounts()
                }
                else -> BadgeCounts()
            }
        }
    }
}
