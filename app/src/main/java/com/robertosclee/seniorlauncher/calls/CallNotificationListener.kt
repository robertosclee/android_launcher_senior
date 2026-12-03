package com.robertosclee.seniorlauncher.calls

import android.app.Notification
import android.app.PendingIntent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.robertosclee.seniorlauncher.SeniorLauncherApp

/**
 * Sees WhatsApp's "incoming call" notification and shows our big-button call screen,
 * whose buttons fire WhatsApp's own Answer / Decline actions. Needs "Notification access".
 */
class CallNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        refreshBadges()
    }

    private fun refreshBadges() {
        runCatching { Badges.refreshWhatsapp(this, activeNotifications) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in WHATSAPP) return
        refreshBadges()
        val config = (application as SeniorLauncherApp).configRepository.config.value
        if (!config.bigCallButtons) return
        val n = sbn.notification
        if (!isIncomingCall(n)) return

        val actions = n.actions.orEmpty()
        val answer = extraIntent(n, "android.answerIntent")
            ?: actions.firstOrNull { matches(it, ANSWER_WORDS) }?.actionIntent
            ?: actions.lastOrNull()?.actionIntent
        val decline = extraIntent(n, "android.declineIntent")
            ?: actions.firstOrNull { matches(it, DECLINE_WORDS) }?.actionIntent
            ?: actions.firstOrNull()?.actionIntent
        if (answer == null || decline == null || answer == decline) return

        val name = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        IncomingCalls.whatsappRinging(
            this,
            IncomingCall(
                source = CallSource.WHATSAPP,
                name = name.ifEmpty { "WhatsApp" },
                contactId = IncomingCalls.contactIdForName(this, name),
                answerIntent = answer,
                declineIntent = decline,
                notificationKey = sbn.key,
            ),
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName in WHATSAPP) {
            IncomingCalls.whatsappGone(sbn.key)
            refreshBadges()
        }
    }

    private fun isIncomingCall(n: Notification): Boolean {
        // Android 12+ CallStyle: android.callType 1 = incoming, 2 = ongoing, 3 = screening.
        val callType = n.extras.getInt("android.callType", 0)
        if (callType != 0) return callType == 1
        // Older style: a call-category notification with a full-screen intent and 2+ buttons.
        return n.category == Notification.CATEGORY_CALL && n.fullScreenIntent != null && (n.actions?.size ?: 0) >= 2
    }

    @Suppress("DEPRECATION")
    private fun extraIntent(n: Notification, key: String): PendingIntent? =
        if (Build.VERSION.SDK_INT >= 33) n.extras.getParcelable(key, PendingIntent::class.java)
        else n.extras.getParcelable(key)

    private fun matches(action: Notification.Action, words: List<String>): Boolean {
        val title = action.title?.toString()?.lowercase() ?: return false
        return words.any { title.contains(it) }
    }

    companion object {
        private val WHATSAPP = setOf("com.whatsapp", "com.whatsapp.w4b")
        private val ANSWER_WORDS = listOf("answer", "accept", "opnemen", "beantwoord", "接聽", "接听", "應答", "应答")
        private val DECLINE_WORDS = listOf("decline", "reject", "weiger", "afwijzen", "拒絕", "拒绝", "掛斷", "挂断")
    }
}
