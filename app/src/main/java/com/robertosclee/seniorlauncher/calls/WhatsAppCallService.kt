package com.robertosclee.seniorlauncher.calls

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * WhatsApp no longer starts calls from the contacts-database intent. So a call tile opens the
 * chat (wa.me link) and this helper presses the chat's voice or video call button, plus the
 * "Start call?" confirmation if WhatsApp shows one. It only acts for a few seconds after a tile
 * asked for it, and only inside WhatsApp.
 */
class WhatsAppCallService : AccessibilityService() {

    enum class Kind { VOICE, VIDEO }

    private data class Pending(val kind: Kind, val until: Long, var pressedAt: Long = 0L)

    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (pending != null) tryNow()
    }

    private fun scheduleRetries() {
        // Events alone are not always enough (the toolbar can be drawn without a new event).
        for (delay in listOf(400L, 900L, 1500L, 2500L, 4000L, 6000L)) handler.postDelayed({ tryNow() }, delay)
    }

    private fun tryNow() {
        val p = pending ?: return
        val now = SystemClock.elapsedRealtime()
        if (now > p.until) {
            if (p.pressedAt == 0L) {
                Log.w(TAG, "Gave up: call button not found")
                dump()
            }
            pending = null
            return
        }
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() !in WHATSAPP) return

        // The call screen is up: done. Never touch anything else (e.g. the "Call" sheet after hanging up).
        if (IN_CALL_IDS.any { id -> WHATSAPP.any { pkg -> root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").isNotEmpty() } }) {
            Log.i(TAG, "Call screen showing")
            pending = null
            return
        }

        if (p.pressedAt == 0L) {
            val button = findCallButton(root, p.kind) ?: return
            if (click(button)) {
                Log.i(TAG, "Pressed ${p.kind} call button")
                // Only a short window for a "Start call?" confirmation dialog.
                pending = p.copy(until = now + 3_000, pressedAt = now)
            }
        } else {
            val confirm = root.findAccessibilityNodeInfosByViewId("android:id/button1").firstOrNull()
                ?: findByText(root, CONFIRM_WORDS)
            pending = null // one confirmation at most
            if (confirm != null && click(confirm)) Log.i(TAG, "Confirmed call")
        }
    }

    private fun findCallButton(root: AccessibilityNodeInfo, kind: Kind): AccessibilityNodeInfo? {
        val ids = if (kind == Kind.VIDEO) VIDEO_IDS else VOICE_IDS
        for (pkg in WHATSAPP) for (id in ids) {
            root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").firstOrNull { it.isVisibleToUser }?.let { return it }
        }
        val words = if (kind == Kind.VIDEO) VIDEO_WORDS else VOICE_WORDS
        val other = if (kind == Kind.VIDEO) VOICE_WORDS else VIDEO_WORDS
        return walk(root).firstOrNull { n ->
            val d = n.contentDescription?.toString()?.lowercase() ?: return@firstOrNull false
            n.isVisibleToUser && words.any { it in d } && (kind == Kind.VIDEO || other.none { it in d })
        }
    }

    private fun findByText(root: AccessibilityNodeInfo, words: List<String>): AccessibilityNodeInfo? =
        walk(root).firstOrNull { n ->
            val t = (n.text ?: n.contentDescription)?.toString()?.trim()?.lowercase() ?: return@firstOrNull false
            n.isVisibleToUser && words.any { t == it }
        }

    internal fun walk(root: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        var seen = 0
        while (stack.isNotEmpty() && seen < 2000) {
            val n = stack.removeLast()
            seen++
            yield(n)
            for (i in n.childCount - 1 downTo 0) n.getChild(i)?.let { stack.add(it) }
        }
    }

    internal fun click(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable && n.isEnabled) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            n = n.parent
        }
        return false
    }

    /** Logs the visible buttons so a failure can be diagnosed with logcat. */
    internal fun dump() {
        val root = rootInActiveWindow ?: return
        walk(root).filter { it.isClickable || it.contentDescription != null }.take(60).forEach {
            Log.i(TAG, "node id=${it.viewIdResourceName} desc=${it.contentDescription} text=${it.text}")
        }
    }

    companion object {
        private const val TAG = "WaCallHelper"
        internal val WHATSAPP = setOf("com.whatsapp", "com.whatsapp.w4b")
        private val VOICE_IDS = listOf("menuitem_voice_call", "menuitem_call", "voice_call", "call_btn", "audio_call")
        private val VIDEO_IDS = listOf("menuitem_video_call", "menuitem_videocall", "video_call", "video_call_btn")
        private val VOICE_WORDS = listOf(
            "voice call", "audio call", "spraakoproep", "audio-oproep", "bellen",
            "語音通話", "语音通话", "語音電話", "语音电话",
        )
        private val VIDEO_WORDS = listOf(
            "video call", "video-oproep", "videogesprek", "videobellen",
            "視像通話", "視訊通話", "视频通话", "視訊電話", "视频电话",
        )
        private val IN_CALL_IDS = listOf("end_call_button", "minimize_btn", "audio_route_button", "mute_button")
        private val CONFIRM_WORDS = listOf("call", "bellen", "start", "通話", "呼叫", "撥打", "拨打")

        /** The running helper, also used by [WhatsAppSender]. */
        @Volatile internal var instance: WhatsAppCallService? = null
            private set
        @Volatile private var pending: Pending? = null

        fun isEnabled(ctx: Context): Boolean {
            val flat = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = ComponentName(ctx, WhatsAppCallService::class.java)
            return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /** Called right before the chat is opened. */
        fun request(kind: Kind) {
            pending = Pending(kind, SystemClock.elapsedRealtime() + 15_000)
            instance?.let { s -> s.handler.post { s.scheduleRetries() } }
        }
    }
}
