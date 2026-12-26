package com.robertosclee.seniorlauncher.calls

import com.robertosclee.seniorlauncher.SeniorLauncherApp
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
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CallSource { PHONE, WHATSAPP, WHATSAPP_VIDEO }

data class IncomingCall(
    val source: CallSource,
    val name: String,
    val contactId: Long?,
    /** WhatsApp: the notification's own answer / decline actions. Test calls: see [CallTest]. */
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null,
    val notificationKey: String? = null,
    /** Started from the settings, nobody is calling. */
    val test: Boolean = false,
)

/**
 * The one incoming call that is ringing right now (or null). [CallActivity] shows it with
 * big buttons; the buttons call [answer] / [decline].
 */
object IncomingCalls {

    private const val TAG = "IncomingCalls"
    private const val KEEP_IN_FRONT_MS = 8_000L
    private const val CHECK_IN_FRONT_MS = 700L
    private val _current = MutableStateFlow<IncomingCall?>(null)
    val current: StateFlow<IncomingCall?> = _current.asStateFlow()

    /** Whether [CallActivity] has come to the front for the current call; Android can refuse that. */
    @Volatile
    var screenShown = false
        internal set

    /** Whether [CallActivity] is in front right now. */
    @Volatile
    internal var inFront = false

    private val handler = Handler(Looper.getMainLooper())

    /** Whether the settings ask for the big buttons for this kind of call. */
    fun enabled(ctx: Context, source: CallSource): Boolean {
        val config = (ctx.applicationContext as SeniorLauncherApp).configRepository.config.value
        return when (source) {
            CallSource.PHONE -> config.bigButtonsPhone
            CallSource.WHATSAPP -> config.bigButtonsWhatsapp
            CallSource.WHATSAPP_VIDEO -> config.bigButtonsWhatsappVideo
        }
    }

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

    // ------------------------------------------------------------------ test

    fun testRinging(ctx: Context, call: IncomingCall) = show(ctx, call)

    fun testGone() {
        if (_current.value?.test == true) _current.value = null
    }

    // ------------------------------------------------------------------ actions

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun answer(ctx: Context) {
        val call = _current.value ?: return
        if (call.answerIntent != null) send(ctx, call.answerIntent)
        else runCatching {
            (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).acceptRingingCall()
        }.onFailure { Log.w(TAG, "acceptRingingCall failed", it) }
        _current.value = null
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun decline(ctx: Context) {
        val call = _current.value ?: return
        if (!call.test) call.notificationKey?.let { MissedCalls.whatsappDeclined(it) }
        if (call.declineIntent != null) send(ctx, call.declineIntent)
        else runCatching {
            (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).endCall()
        }.onFailure { Log.w(TAG, "endCall failed", it) }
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
        // A ringing call is announced more than once: WhatsApp updates its notification, the phone adds the number.
        val previous = _current.value
        val again = previous != null && previous.source == call.source && previous.notificationKey == call.notificationKey
        _current.value = call
        if (!again) screenShown = false
        if (!again || previous?.name != call.name) {
            val kind = (if (call.test) "test " else "") + call.source.name.lowercase().replace('_', ' ')
            EventLog.add(ctx, LogKind.CALL, "Incoming $kind call: ${call.name}")
        }
        openScreen(ctx)
        if (!again) keepInFront(ctx.applicationContext, SystemClock.uptimeMillis() + KEEP_IN_FRONT_MS)
    }

    /**
     * On a locked phone Android also opens WhatsApp's or the phone app's own full-screen call screen, at about the
     * same moment. Whichever opens last covers the other, so for the first seconds ours is put back on top.
     */
    private fun keepInFront(ctx: Context, until: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            if (_current.value == null) return@postDelayed
            if (SystemClock.uptimeMillis() < until) {
                if (!inFront) openScreen(ctx)
                keepInFront(ctx, until)
            } else if (!inFront) {
                val why = if (screenShown) "another screen covered it" else "Android did not open it (display over other apps?)"
                EventLog.add(ctx, LogKind.PROBLEM, "Big call buttons not visible: $why")
            }
        }, CHECK_IN_FRONT_MS)
    }

    private fun openScreen(ctx: Context) {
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
