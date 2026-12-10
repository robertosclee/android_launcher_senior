package com.robertosclee.seniorlauncher.calls

import com.robertosclee.seniorlauncher.background.EventLog
import com.robertosclee.seniorlauncher.background.LogKind
import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CallSource { PHONE, WHATSAPP }

data class IncomingCall(
    val source: CallSource,
    val name: String,
    val contactId: Long?,
    /** WhatsApp only: the notification's own answer / decline actions. */
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null,
    val notificationKey: String? = null,
)

/**
 * The one incoming call that is ringing right now (or null). [CallActivity] shows it with
 * big buttons; the buttons call [answer] / [decline].
 */
object IncomingCalls {

    private const val TAG = "IncomingCalls"
    private val _current = MutableStateFlow<IncomingCall?>(null)
    val current: StateFlow<IncomingCall?> = _current.asStateFlow()

    // ------------------------------------------------------------------ phone

    fun phoneRinging(ctx: Context, number: String?) {
        val (name, contactId) = lookup(ctx, number)
        show(ctx, IncomingCall(CallSource.PHONE, name ?: number ?: "?", contactId))
    }

    fun phoneStopped() {
        if (_current.value?.source == CallSource.PHONE) _current.value = null
    }

    // ------------------------------------------------------------------ whatsapp

    fun whatsappRinging(ctx: Context, call: IncomingCall) = show(ctx, call)

    fun whatsappGone(key: String) {
        if (_current.value?.notificationKey == key) _current.value = null
    }

    // ------------------------------------------------------------------ actions

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun answer(ctx: Context) {
        val call = _current.value ?: return
        when (call.source) {
            CallSource.PHONE -> runCatching {
                (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).acceptRingingCall()
            }.onFailure { Log.w(TAG, "acceptRingingCall failed", it) }
            CallSource.WHATSAPP -> call.answerIntent?.let { send(ctx, it) }
        }
        _current.value = null
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun decline(ctx: Context) {
        val call = _current.value ?: return
        when (call.source) {
            CallSource.PHONE -> runCatching {
                (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).endCall()
            }.onFailure { Log.w(TAG, "endCall failed", it) }
            CallSource.WHATSAPP -> call.declineIntent?.let { send(ctx, it) }
        }
        _current.value = null
    }

    /** Fires a WhatsApp action; on Android 14+ we must explicitly allow it to open WhatsApp's screen. */
    private fun send(ctx: Context, pi: PendingIntent) {
        runCatching {
            val options = ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= 34) {
                @Suppress("DEPRECATION")
                options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }
            pi.send(ctx, 0, null, null, null, null, options.toBundle())
        }.onFailure { Log.w(TAG, "PendingIntent failed", it) }
    }

    private fun show(ctx: Context, call: IncomingCall) {
        _current.value = call
        EventLog.add(ctx, LogKind.CALL, "Incoming ${call.source.name.lowercase()} call: ${call.name}")
        val intent = Intent(ctx, CallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        runCatching { ctx.startActivity(intent) }.onFailure { Log.w(TAG, "Cannot show call screen", it) }
    }

    /** Contact name and id for a phone number (needs READ_CONTACTS). */
    fun lookup(ctx: Context, number: String?): Pair<String?, Long?> {
        if (number.isNullOrBlank()) return null to null
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null to null
        }
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        ctx.contentResolver.query(
            uri,
            arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup._ID),
            null, null, null,
        )?.use { c -> if (c.moveToFirst()) return c.getString(0) to c.getLong(1) }
        return null to null
    }

    /** Contact id for a display name (WhatsApp notifications only give the name). */
    fun contactIdForName(ctx: Context, name: String): Long? {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        ctx.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID),
            "${ContactsContract.Contacts.DISPLAY_NAME} = ?",
            arrayOf(name),
            null,
        )?.use { c -> if (c.moveToFirst()) return c.getLong(0) }
        return null
    }
}
