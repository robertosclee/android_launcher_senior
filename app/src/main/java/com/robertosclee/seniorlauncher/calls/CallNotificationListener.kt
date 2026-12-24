package com.robertosclee.seniorlauncher.calls

import android.app.Notification
import android.app.PendingIntent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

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
        val test = isTest(sbn)
        if (sbn.packageName !in WHATSAPP && !test) return
        if (!test) refreshBadges()
        val n = sbn.notification
        val source = if (isVideo(n)) CallSource.WHATSAPP_VIDEO else CallSource.WHATSAPP
        if (!test) noteMissed(sbn, source)
        if (!isIncomingCall(n)) return
        if (!IncomingCalls.enabled(this, source)) return

        val actions = n.actions.orEmpty()
        val answer = extraIntent(n, "android.answerIntent")
            ?: actions.firstOrNull { matches(it, ANSWER_WORDS) }?.actionIntent
            ?: actions.lastOrNull()?.actionIntent
        val decline = extraIntent(n, "android.declineIntent")
            ?: actions.firstOrNull { matches(it, DECLINE_WORDS) }?.actionIntent
            ?: actions.firstOrNull()?.actionIntent
        if (answer == null || decline == null || answer == decline) return

        val name = title(n)
        IncomingCalls.whatsappRinging(
            this,
            IncomingCall(
                source = source,
                name = name.ifEmpty { "WhatsApp" },
                contactId = IncomingCalls.contactIdForName(this, name),
                answerIntent = answer,
                declineIntent = decline,
                notificationKey = sbn.key,
                test = test,
            ),
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName !in WHATSAPP && !isTest(sbn)) return
        IncomingCalls.whatsappGone(sbn.key)
        if (!isTest(sbn)) {
            MissedCalls.whatsappStopped(this, sbn.key)
            refreshBadges()
        }
    }

    /** Keeps [MissedCalls] up to date, also for calls that do not get the big buttons. */
    private fun noteMissed(sbn: StatusBarNotification, source: CallSource) {
        val n = sbn.notification
        // "Anna (2 missed calls)" -> "Anna"
        val name = title(n).replace(Regex("""\s*\(\d+.*\)\s*$"""), "").trim()
        when {
            n.extras.getInt(EXTRA_CALL_TYPE, 0) == CALL_TYPE_ONGOING -> MissedCalls.whatsappAnswered(this)
            name.isEmpty() || name.startsWith("WhatsApp", ignoreCase = true) -> Unit // nobody to call back
            isIncomingCall(n) -> MissedCalls.whatsappRinging(this, sbn.key, source, name)
            MissedCalls.isMissedCall(n) ->
                MissedCalls.whatsappMissed(this, source, name, n.`when`.takeIf { it > 0 } ?: sbn.postTime)
        }
    }

    private fun title(n: Notification) = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()

    /** A pretend WhatsApp call from [CallTest]. */
    private fun isTest(sbn: StatusBarNotification) =
        sbn.packageName == packageName && sbn.notification.channelId == CallTest.CHANNEL

    private fun isIncomingCall(n: Notification): Boolean {
        // Android 12+ CallStyle: android.callType 1 = incoming, 2 = ongoing, 3 = screening.
        val callType = n.extras.getInt(EXTRA_CALL_TYPE, 0)
        if (callType != 0) return callType == CALL_TYPE_INCOMING
        // Older style: a call-category notification with a full-screen intent and 2+ buttons.
        return n.category == Notification.CATEGORY_CALL && n.fullScreenIntent != null && (n.actions?.size ?: 0) >= 2
    }

    /** WhatsApp says it in the text ("Incoming video call"), in the phone's language. The title is the caller's name. */
    private fun isVideo(n: Notification): Boolean {
        if (n.extras.getBoolean("android.callIsVideo", false)) return true
        val texts = listOf(Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT, Notification.EXTRA_BIG_TEXT)
            .mapNotNull { n.extras.getCharSequence(it)?.toString()?.lowercase() }
        return texts.any { text -> VIDEO_WORDS.any { it in text } }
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
        const val EXTRA_CALL_TYPE = "android.callType"
        const val CALL_TYPE_INCOMING = 1
        private const val CALL_TYPE_ONGOING = 2
        private val WHATSAPP = setOf("com.whatsapp", "com.whatsapp.w4b")
        private val ANSWER_WORDS = listOf("answer", "accept", "opnemen", "beantwoord", "接聽", "接听", "應答", "应答")
        private val VIDEO_WORDS = listOf("video", "視像", "視訊", "視頻", "视频", "视像", "影片")
        private val DECLINE_WORDS = listOf("decline", "reject", "weiger", "afwijzen", "拒絕", "拒绝", "掛斷", "挂断")
    }
}
