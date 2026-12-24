package com.robertosclee.seniorlauncher.calls

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.config.SosContact
import kotlinx.coroutines.delay

/**
 * Sends the SOS message and photos over WhatsApp. WhatsApp has no way for other apps to send by
 * themselves, so this opens the chat (or WhatsApp's "send to" list, for a group) with everything
 * filled in, and [WhatsAppCallService] presses Send. Needs that helper to be switched on.
 */
object WhatsAppSender {
    private const val TAG = "WhatsAppSender"
    private const val TIMEOUT_MS = 15_000L
    private const val TICK_MS = 350L
    /** The same screen this many ticks in a row before "sent" is believed. */
    private const val STABLE_TICKS = 3
    private const val GONE_TICKS = 11
    private const val MAX_PRESSES = 3

    /** [jid] = WhatsApp's id of a person; null = look [name] up in the "send to" list (groups). */
    data class Recipient(val name: String, val jid: String?)

    fun recipient(ctx: Context, contact: SosContact): Recipient? {
        val fromContacts = contact.contactId?.let { runCatching { TileLauncher.whatsappJid(ctx, it) }.getOrNull() }
        val jid = fromContacts ?: TileLauncher.internationalDigits(contact.phoneNumber)?.let { "$it@s.whatsapp.net" }
        return jid?.let { Recipient(contact.name, it) }
    }

    /** Opens the chat with [text] filled in; also used without the helper, so someone can press Send. */
    fun textIntent(ctx: Context, to: Recipient, text: String): Intent? {
        val pkg = TileLauncher.installedWhatsapp(ctx) ?: return null
        val intent = if (to.jid != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${to.jid.substringBefore('@')}?text=${Uri.encode(text)}"))
        } else {
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        }
        return intent.setPackage(pkg).addFlags(NEW_SCREEN)
    }

    private fun photoIntent(ctx: Context, to: Recipient, photos: List<Uri>): Intent? {
        val pkg = TileLauncher.installedWhatsapp(ctx) ?: return null
        val clip = ClipData.newRawUri("SOS", photos.first())
        photos.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        return Intent(Intent.ACTION_SEND_MULTIPLE)
            .setType("image/jpeg")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(photos))
            .apply { clipData = clip; if (to.jid != null) putExtra("jid", to.jid) }
            .setPackage(pkg)
            .addFlags(NEW_SCREEN or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    suspend fun sendText(ctx: Context, to: Recipient, text: String): Boolean {
        val intent = textIntent(ctx, to, text) ?: return false
        return drive(intent, to, marker = normal(text).take(20))
    }

    suspend fun sendPhotos(ctx: Context, to: Recipient, photos: List<Uri>): Boolean {
        val intent = photoIntent(ctx, to, photos) ?: return false
        return drive(intent, to, marker = null)
    }

    // Clearing WhatsApp's old screens makes sure Send is never pressed in a chat that was still open.
    private const val NEW_SCREEN = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK

    private suspend fun drive(intent: Intent, to: Recipient, marker: String?): Boolean {
        val service = WhatsAppCallService.instance ?: return false
        if (runCatching { service.startActivity(intent) }.onFailure { Log.w(TAG, "Cannot open WhatsApp", it) }.isFailure) return false
        val job = WaJob(marker, direct = to.jid != null)
        val until = SystemClock.elapsedRealtime() + TIMEOUT_MS
        delay(900) // let the previous screen go away
        while (SystemClock.elapsedRealtime() < until) {
            val root = runCatching { service.rootInActiveWindow }.getOrNull()
            if (root != null && root.packageName?.toString() in WhatsAppCallService.WHATSAPP) {
                val nodes = service.walk(root).toList()
                val name = normal(to.name)
                val send = nodes.firstOrNull { it.isUsable() && it.isSend() }
                val row = nodes.firstOrNull { it.isUsable() && !it.isEditable && normal(it.text) == name }
                val field = nodes.firstOrNull { it.isUsable() && it.isEditable }
                val search = nodes.firstOrNull { it.isUsable() && it.isSearch() }
                val screen = WaScreen(
                    conversation = nodes.any { it.idName() in CONVERSATION_IDS },
                    markerInField = marker != null && nodes.any { it.isEditable && marker in normal(it.text) },
                    hasSend = send != null,
                    hasRow = row != null,
                    hasField = field != null,
                    hasSearch = search != null,
                )
                when (job.next(screen)) {
                    WaAction.WAIT -> Unit
                    WaAction.DONE -> return true
                    WaAction.PRESS_SEND -> if (service.click(send!!)) { job.presses++; delay(900) }
                    WaAction.PICK -> if (service.click(row!!)) { job.picked = true; delay(300) }
                    WaAction.OPEN_SEARCH -> { service.click(search!!); delay(300) }
                    WaAction.TYPE_NAME -> {
                        field!!.performAction(
                            AccessibilityNodeInfo.ACTION_SET_TEXT,
                            Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, to.name.trim()) },
                        )
                        job.typed = true
                        delay(700)
                    }
                }
            }
            delay(TICK_MS)
        }
        Log.w(TAG, "Gave up: picked=${job.picked} presses=${job.presses}")
        service.dump()
        return false
    }

    /** What is on WhatsApp's screen, as far as sending is concerned. */
    internal data class WaScreen(
        val conversation: Boolean = false,
        /** Our own text is in the message box. */
        val markerInField: Boolean = false,
        val hasSend: Boolean = false,
        /** A line with exactly the name of the group / contact. */
        val hasRow: Boolean = false,
        val hasField: Boolean = false,
        val hasSearch: Boolean = false,
    )

    internal enum class WaAction { WAIT, PRESS_SEND, PICK, TYPE_NAME, OPEN_SEARCH, DONE }

    /**
     * Decides the next step for one message. [marker] = start of the text (null for photos),
     * [direct] = WhatsApp was told which person it is for, so nothing has to be picked.
     * Send is only pressed when the screen is certainly ours: our text is in the box, or WhatsApp's
     * send screen for this person, or for the name that was picked.
     */
    internal class WaJob(private val marker: String?, private val direct: Boolean) {
        var picked = false
        var typed = false
        var presses = 0
        private var stable = 0

        fun next(s: WaScreen): WaAction {
            if (s.markerInField) {
                stable = 0
                return if (s.hasSend && presses < MAX_PRESSES) WaAction.PRESS_SEND else WaAction.WAIT
            }
            if (s.conversation) return if (presses > 0 && ++stable >= STABLE_TICKS) WaAction.DONE else WaAction.WAIT
            // A text for a person never leaves its chat: without our text in the box, do nothing.
            val chosen = picked || (direct && marker == null)
            if (s.hasSend) {
                stable = 0
                return if (chosen && presses < MAX_PRESSES) WaAction.PRESS_SEND else WaAction.WAIT
            }
            // Back in the chat list instead of the chat.
            if (presses > 0) return if (++stable >= GONE_TICKS) WaAction.DONE else WaAction.WAIT
            return when {
                picked || (direct && marker != null) -> WaAction.WAIT
                s.hasRow -> WaAction.PICK
                s.hasField && !typed -> WaAction.TYPE_NAME
                s.hasSearch && !typed -> WaAction.OPEN_SEARCH
                else -> WaAction.WAIT
            }
        }
    }

    /** Names compared without invisible direction marks and double spaces. */
    internal fun normal(text: CharSequence?): String = text?.toString().orEmpty()
        .filterNot { Character.getType(it) == Character.FORMAT.toInt() }
        .replace(Regex("\\s+"), " ").trim().lowercase()

    private fun AccessibilityNodeInfo.isUsable() = isVisibleToUser && isEnabled
    private fun AccessibilityNodeInfo.idName() = viewIdResourceName?.substringAfterLast('/')

    private fun AccessibilityNodeInfo.isSend(): Boolean =
        idName() in SEND_IDS || (!isEditable && normal(contentDescription) in SEND_WORDS)

    private fun AccessibilityNodeInfo.isSearch(): Boolean =
        !isEditable && (idName() in SEARCH_IDS || SEARCH_WORDS.any { normal(contentDescription).startsWith(it) })

    private val CONVERSATION_IDS = setOf("conversation_contact_name", "conversation_contact", "voice_note_btn", "input_attach_button")
    private val SEND_IDS = setOf("send", "send_btn", "send_button", "send_media_btn")
    private val SEND_WORDS = setOf("send", "verzenden", "versturen", "verstuur", "傳送", "发送", "發送", "传送")
    private val SEARCH_IDS = setOf("menuitem_search", "search_button", "search_icon")
    private val SEARCH_WORDS = listOf("search", "zoek", "搜尋", "搜索")
}
