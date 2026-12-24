package com.robertosclee.seniorlauncher.sos

import android.content.Context
import android.location.Location
import android.net.Uri
import android.os.BatteryManager
import android.os.PowerManager
import android.util.Log
import androidx.core.content.FileProvider
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.background.EventLog
import com.robertosclee.seniorlauncher.background.Events
import com.robertosclee.seniorlauncher.background.LocationTracker
import com.robertosclee.seniorlauncher.background.LogKind
import com.robertosclee.seniorlauncher.calls.WhatsAppCallService
import com.robertosclee.seniorlauncher.calls.WhatsAppSender
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.TelegramChat
import com.robertosclee.seniorlauncher.i18n.SosStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class SosStepState { BUSY, OK, FAILED }

/** One line on the SOS screen. */
data class SosStep(val id: String, val label: String, val state: SosStepState, val detail: String? = null)

data class SosStatus(val steps: List<SosStep> = emptyList(), val running: Boolean = false)

/**
 * The SOS alert. At the same moment: get the location and take the photos. Then Telegram and the
 * status server (in the background) and WhatsApp (on the screen, text to everyone first, photos
 * after that), and at the end the phone call to the help number.
 */
object SosAlert {
    private const val TAG = "SosAlert"
    private const val LOCATION_TIMEOUT_MS = 10_000L
    private const val TELEGRAM_TRIES = 6
    private const val TELEGRAM_RETRY_MS = 15_000L

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, e -> Log.e(TAG, "SOS failed", e) },
    )
    private var job: Job? = null
    private val _status = MutableStateFlow(SosStatus())
    val status: StateFlow<SosStatus> = _status

    /** Does nothing while an alert is already being sent. */
    fun start(activity: SosActivity, phoneNumber: String?, test: Boolean) {
        if (job?.isActive == true) return
        val app = activity.applicationContext as SeniorLauncherApp
        val config = app.configRepository.config.value
        _status.value = SosStatus(running = true)
        job = scope.launch {
            // WhatsApp only sends while the screen is on.
            @Suppress("DEPRECATION")
            val wake = (app.getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "SeniorLauncher:sos",
            )
            wake.acquire(5 * 60_000L)
            try {
                run(activity, app, config, phoneNumber?.takeIf { it.isNotBlank() && !test }, test)
            } finally {
                if (wake.isHeld) wake.release()
                _status.update { it.copy(running = false) }
            }
        }
    }

    fun stop() {
        job?.cancel()
        _status.update { s -> s.copy(steps = s.steps.filter { it.state != SosStepState.BUSY }) }
    }

    private suspend fun run(activity: SosActivity, app: SeniorLauncherApp, config: LauncherConfig, phoneNumber: String?, test: Boolean) =
        // Supervisor: when one way fails, the others must go on.
        supervisorScope {
            val sos = config.sos
            val strings = Strings.forLanguage(config.language)
            val s = SosStrings.of(strings.locale)
            EventLog.add(app, LogKind.CALL, if (test) "SOS test" else "SOS pressed")

            val location = async {
                step("location", s.stepLocation)
                val found = orElse(LocationTracker.Located(null, false)) { LocationTracker.locate(app, LOCATION_TIMEOUT_MS) }
                finish("location", found.location != null, if (found.location != null && !found.fresh) s.lastKnown else null)
                found
            }
            val photos = async {
                if (!sos.photos) return@async emptyMap()
                step("photos", s.stepPhotos)
                val taken = orElse(emptyMap()) { SosCamera.capture(activity) }
                finish("photos", taken.size == SosCamera.Side.entries.size, if (SosCamera.allowed(app)) "${taken.size}/2" else s.noPermission)
                taken
            }
            if (!config.heartbeat?.url.isNullOrBlank()) launch {
                val at = location.await()
                step("status", s.stepStatus)
                val ok = Events.deliver(
                    app, if (test) "sos_test" else "sos",
                    mapOf("label" to "SOS", "location_source" to if (at.fresh) "current" else "last_known"), retries = 5,
                )
                finish("status", ok)
            }
            val text = async { alertText(app, sos.message, s, location.await(), test) }

            if (sos.telegramToken.isNotBlank()) {
                for (chat in sos.telegramChats) launch { telegram(app, chat, sos.telegramToken, text, location, photos, s) }
            }

            val people = sos.contacts.map { it.name to WhatsAppSender.recipient(app, it) }
            val group = sos.whatsappGroup.trim().takeIf { it.isNotEmpty() }?.let { it to WhatsAppSender.Recipient(it, null) }
            val recipients = people + listOfNotNull(group)
            val message = text.await()
            val pictures = photos.await() // the camera needs this screen, so nothing else may open before
            val leftScreen = recipients.isNotEmpty() &&
                orElse(true) { whatsapp(app, recipients, message, pictures, s, willCall = phoneNumber != null) }

            if (phoneNumber != null) {
                if (leftScreen) {
                    SosActivity.bringBack(app)
                    delay(700)
                }
                step("call", s.stepCall)
                val error = TileLauncher.callNumber(activity, phoneNumber, strings)
                finish("call", error == null, error ?: phoneNumber)
            } else if (leftScreen) {
                SosActivity.bringBack(app)
            }
        }

    /** An unexpected error in one part may not stop the rest of the alert. */
    private suspend fun <T> orElse(fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Part of the SOS failed", e)
        fallback
    }

    // ------------------------------------------------------------------ message

    internal fun alertText(ctx: Context, message: String, s: SosStrings, at: LocationTracker.Located, test: Boolean): String = buildString {
        // One line: WhatsAppSender recognises the message by how it starts.
        if (test) append(s.testPrefix).append(' ')
        append(message.trim().ifEmpty { s.defaultMessage })
        append("\n\n")
        val l = at.location
        if (l == null) {
            append(s.locationUnknown)
        } else {
            append((if (at.fresh) s.locationNow else s.locationLast).format(timeOf(l)))
            append("\nhttps://www.google.com/maps?q=%.6f,%.6f".format(Locale.US, l.latitude, l.longitude))
            if (l.hasAccuracy()) append(" (±${l.accuracy.toInt()} m)")
        }
        val battery = (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (battery in 1..100) append("\n${s.battery}: $battery%")
    }

    /** Time only when it was today, else with the date. */
    private fun timeOf(l: Location): String {
        val at = Instant.ofEpochMilli(l.time).atZone(ZoneId.systemDefault())
        return at.format(DateTimeFormatter.ofPattern(if (at.toLocalDate() == LocalDate.now()) "HH:mm" else "dd-MM-yyyy HH:mm"))
    }

    // ------------------------------------------------------------------ Telegram

    private suspend fun telegram(
        app: SeniorLauncherApp,
        chat: TelegramChat,
        token: String,
        text: Deferred<String>,
        location: Deferred<LocationTracker.Located>,
        photos: Deferred<Map<SosCamera.Side, File>>,
        s: SosStrings,
    ) {
        val id = "tg${chat.id}"
        step(id, "Telegram: ${chat.title}")
        val bot = TelegramBot(token)
        var chatId = chat.id
        var error: String? = null

        /** Keeps trying: the phone may have no connection for a moment. */
        suspend fun send(call: suspend (Long) -> TelegramBot.Result): Boolean {
            repeat(TELEGRAM_TRIES) { attempt ->
                val r = call(chatId)
                if (r.ok) return true
                error = r.error
                Log.w(TAG, "Telegram: ${r.error}")
                val moved = r.newChatId
                if (moved != null) {
                    chatId = moved
                    app.configRepository.update { c ->
                        c.copy(sos = c.sos.copy(telegramChats = c.sos.telegramChats.map { if (it.id == chat.id) it.copy(id = moved) else it }))
                    }
                } else if (attempt < TELEGRAM_TRIES - 1) {
                    delay(TELEGRAM_RETRY_MS)
                }
            }
            return false
        }

        val message = text.await()
        val sent = send { bot.sendText(it, message) }
        if (sent) {
            location.await().location?.let { l -> send { bot.sendLocation(it, l) } }
            var all = true
            for ((side, file) in photos.await()) {
                all = send { bot.sendPhoto(it, file, if (side == SosCamera.Side.FRONT) s.frontPhoto else s.backPhoto) } && all
            }
            finish(id, all, if (all) null else "${s.stepPhotos}: $error")
        } else {
            finish(id, false, error)
        }
        EventLog.add(app, if (sent) LogKind.CALL else LogKind.PROBLEM, "SOS Telegram ${chat.title}: ${if (sent) "sent" else error}")
    }

    // ------------------------------------------------------------------ WhatsApp

    /** Returns true when WhatsApp was opened, so our own screen has to come back. */
    private suspend fun whatsapp(
        app: SeniorLauncherApp,
        recipients: List<Pair<String, WhatsAppSender.Recipient?>>,
        text: String,
        photos: Map<SosCamera.Side, File>,
        s: SosStrings,
        willCall: Boolean,
    ): Boolean {
        fun id(i: Int) = "wa$i"
        recipients.forEachIndexed { i, (name, to) ->
            step(id(i), "WhatsApp: $name")
            if (to == null) finish(id(i), false, s.noNumber)
        }
        val usable = recipients.withIndex().mapNotNull { (i, r) -> r.second?.let { i to it } }
        if (usable.isEmpty()) return false
        if (WhatsAppCallService.instance == null) {
            usable.forEach { (i, _) -> finish(id(i), false, s.helperOff) }
            EventLog.add(app, LogKind.PROBLEM, "SOS WhatsApp: helper is off")
            // Without the helper someone has to press Send. Do not let that hold up the phone call.
            if (!willCall) WhatsAppSender.textIntent(app, usable.first().second, text)?.let { runCatching { app.startActivity(it) } }
            return false
        }
        val uris: List<Uri> = photos.values.map { FileProvider.getUriForFile(app, "${app.packageName}.files", it) }
        val texted = usable.filter { (i, to) ->
            val ok = WhatsAppSender.sendText(app, to, text)
            if (!ok) finish(id(i), false) else if (uris.isEmpty()) finish(id(i), true)
            EventLog.add(app, if (ok) LogKind.CALL else LogKind.PROBLEM, "SOS WhatsApp ${to.name}: ${if (ok) "sent" else "not sent"}")
            ok
        }
        if (uris.isNotEmpty()) for ((i, to) in texted) {
            val ok = WhatsAppSender.sendPhotos(app, to, uris)
            finish(id(i), ok, if (ok) null else s.stepPhotos)
            if (!ok) EventLog.add(app, LogKind.PROBLEM, "SOS WhatsApp ${to.name}: photos not sent")
        }
        return true
    }

    // ------------------------------------------------------------------ progress

    private fun step(id: String, label: String) = _status.update { st ->
        st.copy(steps = st.steps.filterNot { it.id == id } + SosStep(id, label, SosStepState.BUSY))
    }

    private fun finish(id: String, ok: Boolean, detail: String? = null) = _status.update { st ->
        st.copy(steps = st.steps.map { if (it.id == id) it.copy(state = if (ok) SosStepState.OK else SosStepState.FAILED, detail = detail) else it })
    }
}
