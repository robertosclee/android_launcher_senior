package com.robertosclee.seniorlauncher.ui

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.background.Events
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.delay
import java.lang.ref.WeakReference

/**
 * Full-screen pop-up with one huge button, used for:
 *  - RING: "find my phone" – loud alarm sound until Stop is pressed (max 2 minutes),
 *  - MESSAGE: a text sent from Home Assistant,
 *  - REMINDER: medication / appointment reminder; repeats a sound every minute until OK.
 * Pressing the button reports back (event "..._ack").
 */
class AlertActivity : ComponentActivity() {

    enum class Kind { RING, MESSAGE, REMINDER }

    private var player: MediaPlayer? = null
    private var savedAlarmVolume = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keepClearOfSystemBars()
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        current = WeakReference(this)
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        stopSound()
        render(intent)
    }

    private fun render(intent: Intent) {
        val kind = runCatching { Kind.valueOf(intent.getStringExtra(EXTRA_KIND) ?: "") }.getOrDefault(Kind.MESSAGE)
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val config = (application as SeniorLauncherApp).configRepository.config.value
        val s = Strings.forLanguage(config.language)

        if (kind == Kind.RING) startSound(loop = true, alarm = true)

        setContent {
            BackHandler { } // must be confirmed with the big button
            LaunchedEffect(kind, id) {
                when (kind) {
                    Kind.RING -> { delay(120_000); stopSound() }
                    Kind.MESSAGE -> startSound(loop = false, alarm = false)
                    Kind.REMINDER -> {
                        // Sound now and every minute for 30 minutes; then tell the family it was missed.
                        repeat(30) {
                            startSound(loop = false, alarm = false)
                            delay(60_000)
                        }
                        Events.send(this@AlertActivity, "reminder_missed", mapOf("reminder" to text))
                    }
                }
            }
            val (icon, title, color) = when (kind) {
                Kind.RING -> Triple(Icons.Filled.NotificationsActive, s.iAmHere, Color(0xFFEF6C00))
                Kind.MESSAGE -> Triple(Icons.Filled.Email, s.messageTitle, Color(0xFF1565C0))
                Kind.REMINDER -> Triple(Icons.Filled.Alarm, s.reminderTitle, Color(0xFF6A1B9A))
            }
            Column(
                Modifier.fillMaxSize().background(Color.Black).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(icon, null, tint = color, modifier = Modifier.size(140.dp).padding(top = 24.dp))
                    Text(title, color = color, fontSize = 40.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    if (text.isNotBlank()) Text(
                        text,
                        color = Color.White,
                        fontSize = 40.sp,
                        lineHeight = 48.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .background(Color(0xFF2E7D32))
                        .clickable {
                            stopSound()
                            val event = when (kind) {
                                Kind.RING -> "ring_stopped"
                                Kind.MESSAGE -> "message_ack"
                                Kind.REMINDER -> "reminder_ack"
                            }
                            Events.send(this@AlertActivity, event, mapOf("text" to text, "id" to id))
                            finish()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(72.dp))
                        Text(if (kind == Kind.RING) s.stop else s.ok, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    private fun startSound(loop: Boolean, alarm: Boolean) {
        stopSound()
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        val stream = if (alarm) AudioManager.STREAM_ALARM else AudioManager.STREAM_NOTIFICATION
        if (alarm) {
            savedAlarmVolume = am.getStreamVolume(stream)
            runCatching { am.setStreamVolume(stream, am.getStreamMaxVolume(stream), 0) }
        }
        val uri = RingtoneManager.getDefaultUri(if (alarm) RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) ?: return
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(this@AlertActivity, uri)
                isLooping = loop
                prepare()
                start()
            }
        }.onFailure { Log.w(TAG, "No sound", it) }.getOrNull()
    }

    private fun stopSound() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        if (savedAlarmVolume >= 0) {
            val am = getSystemService(AUDIO_SERVICE) as AudioManager
            runCatching { am.setStreamVolume(AudioManager.STREAM_ALARM, savedAlarmVolume, 0) }
            savedAlarmVolume = -1
        }
    }

    override fun onDestroy() {
        stopSound()
        if (current?.get() === this) current = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AlertActivity"
        private const val EXTRA_KIND = "kind"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_ID = "id"
        private var current: WeakReference<AlertActivity>? = null

        /** Works from the background because the app has the "display over other apps" permission. */
        fun show(ctx: Context, kind: Kind, text: String?, id: String) {
            val intent = Intent(ctx, AlertActivity::class.java)
                .putExtra(EXTRA_KIND, kind.name)
                .putExtra(EXTRA_TEXT, text.orEmpty())
                .putExtra(EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            runCatching { ctx.startActivity(intent) }.onFailure { Log.w(TAG, "Cannot show alert", it) }
        }

        fun stopAll() {
            current?.get()?.let { it.runOnUiThread { it.stopSound(); it.finish() } }
        }
    }
}
