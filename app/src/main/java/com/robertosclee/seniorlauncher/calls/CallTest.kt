package com.robertosclee.seniorlauncher.calls

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.ContactsContract
import android.widget.Toast
import com.robertosclee.seniorlauncher.R
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.background.EventLog
import com.robertosclee.seniorlauncher.background.LogKind
import com.robertosclee.seniorlauncher.background.Permissions
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.i18n.CallStrings
import com.robertosclee.seniorlauncher.i18n.Strings

/**
 * Pretend calls for trying out [CallActivity] without a caller.
 *
 * WhatsApp: posts a notification built like an incoming WhatsApp call, so that
 * [CallNotificationListener] has to see it and its buttons are really pressed.
 * Phone: goes straight to [IncomingCalls], because only the phone itself can announce a phone call.
 */
object CallTest {

    const val CHANNEL = "call_test"
    const val DELAY_SECONDS = 5
    private const val RING_MS = 30_000L
    private const val CHECK_MS = 4_000L
    private const val NOTIFICATION_ID = 40
    internal const val ACTION_ANSWER = "com.robertosclee.seniorlauncher.TEST_ANSWER"
    internal const val ACTION_DECLINE = "com.robertosclee.seniorlauncher.TEST_DECLINE"

    private val handler = Handler(Looper.getMainLooper())

    /** [from] = the contact who seems to call; null = nobody, shown as "Test". */
    fun start(context: Context, source: CallSource, from: Tile?) {
        val ctx = context.applicationContext
        val s = strings(ctx)
        val problem = when {
            source == CallSource.PHONE -> null
            !Permissions.hasNotificationAccess(ctx) -> s.needsNotificationAccess
            !notificationManager(ctx).areNotificationsEnabled() -> s.needsNotifications
            else -> null
        }
        if (problem != null) return toast(ctx, problem)
        stop(ctx)
        toast(ctx, s.testStarts.format(DELAY_SECONDS))
        keepAwake(ctx)
        handler.postDelayed({ ring(ctx, source, from) }, DELAY_SECONDS * 1000L)
    }

    private fun ring(ctx: Context, source: CallSource, from: Tile?) {
        if (IncomingCalls.current.value != null) return // a real call goes first
        val (name, contactId) = caller(ctx, from)
        if (source == CallSource.PHONE) {
            IncomingCalls.testRinging(
                ctx,
                IncomingCall(source, name, contactId, button(ctx, ACTION_ANSWER), button(ctx, ACTION_DECLINE), test = true),
            )
        } else {
            postNotification(ctx, name, video = source == CallSource.WHATSAPP_VIDEO)
        }
        var seen = false
        // Looked at early as well: the call may already be answered at the second check.
        handler.postDelayed({ seen = IncomingCalls.current.value?.test == true }, CHECK_MS / 4)
        handler.postDelayed({ check(ctx, seen) }, CHECK_MS)
        handler.postDelayed({ finish(ctx, strings(ctx).testEnded) }, RING_MS)
    }

    /** Only runs while nobody has pressed a button yet: [finish] cancels it. */
    private fun check(ctx: Context, seen: Boolean) {
        val current = IncomingCalls.current.value
        if (current != null && !current.test) return stop(ctx)
        val s = strings(ctx)
        when {
            current == null && !seen -> finish(ctx, s.notSeen, LogKind.PROBLEM)
            !IncomingCalls.screenShown -> finish(ctx, s.notShown, LogKind.PROBLEM)
        }
    }

    internal fun finish(ctx: Context, result: String, kind: LogKind = LogKind.CALL) {
        stop(ctx)
        EventLog.add(ctx, kind, result)
        toast(ctx, result)
    }

    private fun stop(ctx: Context) {
        handler.removeCallbacksAndMessages(null)
        notificationManager(ctx).cancel(NOTIFICATION_ID)
        IncomingCalls.testGone()
    }

    private fun postNotification(ctx: Context, name: String, video: Boolean) {
        val nm = notificationManager(ctx)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, strings(ctx).test, NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
        )
        val s = Strings.forLanguage(config(ctx).language)
        val decline = Notification.Action.Builder(null, s.decline, button(ctx, ACTION_DECLINE)).build()
        val answer = Notification.Action.Builder(null, s.accept, button(ctx, ACTION_ANSWER)).build()
        val notification = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(name)
            .setContentText(if (video) "Incoming video call" else "Incoming voice call")
            .setCategory(Notification.CATEGORY_CALL)
            .addAction(decline)
            .addAction(answer)
            .setOngoing(true)
            .build()
        notification.extras.putInt(CallNotificationListener.EXTRA_CALL_TYPE, CallNotificationListener.CALL_TYPE_INCOMING)
        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun button(ctx: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, CallTestReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
    )

    @SuppressLint("MissingPermission")
    private fun caller(ctx: Context, tile: Tile?): Pair<String, Long?> {
        if (tile == null) return "Test" to null
        // WhatsApp shows the name from the phone's contacts, which can differ from the text on the tile.
        val name = if (tile.contactId == null) null else runCatching {
            ctx.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts.DISPLAY_NAME),
                "${ContactsContract.Contacts._ID} = ?",
                arrayOf(tile.contactId.toString()),
                null,
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
        return (name ?: tile.label.ifBlank { "Test" }) to tile.contactId
    }

    /** The phone may be locked while waiting; without this it could fall asleep before the test call. */
    private fun keepAwake(ctx: Context) {
        (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "seniorlauncher:calltest")
            .acquire(DELAY_SECONDS * 1000L + CHECK_MS + 1_000L)
    }

    private fun config(ctx: Context) = (ctx.applicationContext as SeniorLauncherApp).configRepository.config.value

    internal fun strings(ctx: Context) = CallStrings.of(Strings.forLanguage(config(ctx).language).locale)

    private fun notificationManager(ctx: Context) = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun toast(ctx: Context, text: String) = Toast.makeText(ctx, text, Toast.LENGTH_LONG).show()
}

/** The Answer and Decline buttons of a test call. */
class CallTestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val s = CallTest.strings(context)
        when (intent.action) {
            CallTest.ACTION_ANSWER -> CallTest.finish(context, s.testAnswered)
            CallTest.ACTION_DECLINE -> CallTest.finish(context, s.testDeclined)
        }
    }
}
