package com.robertosclee.seniorlauncher.sos

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.ui.keepClearOfSystemBars
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.i18n.SosStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.ui.SeniorTheme

/** Full-screen progress of the SOS alert. Has to be visible while the photos are taken. */
class SosActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keepClearOfSystemBars()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val config = (application as SeniorLauncherApp).configRepository.config.value
        val s = SosStrings.of(Strings.forLanguage(config.language).locale)
        setContent {
            val status by SosAlert.status.collectAsState()
            BackHandler { if (!status.running) finish() }
            SeniorTheme(config.theme, dark = true, config.textSizePercent / 100f, config.use24Hour) {
                SosProgress(status, s, onStop = { SosAlert.stop(); finish() }, onClose = { finish() })
            }
        }
        // Not again when Android rebuilds this screen.
        if (savedInstanceState == null) begin(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        begin(intent)
    }

    private fun begin(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_START, false)) {
            SosAlert.start(this, intent.getStringExtra(EXTRA_NUMBER), intent.getBooleanExtra(EXTRA_TEST, false))
        }
    }

    companion object {
        private const val EXTRA_START = "start"
        private const val EXTRA_NUMBER = "number"
        private const val EXTRA_TEST = "test"

        /** Sends the alert. [test] marks the messages as a test and does not call. */
        fun intent(ctx: Context, phoneNumber: String?, test: Boolean = false): Intent =
            Intent(ctx, SosActivity::class.java)
                .putExtra(EXTRA_START, true)
                .putExtra(EXTRA_NUMBER, phoneNumber)
                .putExtra(EXTRA_TEST, test)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        /** Back in front of WhatsApp, only to show how it went. */
        fun bringBack(ctx: Context) {
            runCatching { ctx.startActivity(Intent(ctx, SosActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

@Composable
internal fun SosProgress(status: SosStatus, s: SosStrings, onStop: () -> Unit, onClose: () -> Unit) {
    val failed = status.steps.any { it.state == SosStepState.FAILED }
    // Location and photos alone reach nobody.
    val reachesSomeone = status.steps.any { it.id != "location" && it.id != "photos" }
    Column(
        Modifier.fillMaxSize().background(Color.Black).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("SOS", color = Color(0xFFFF5252), fontSize = 72.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp))
        Text(
            when {
                status.running -> s.sending
                !reachesSomeone -> s.nothingSet
                failed -> s.someFailed
                else -> s.done
            },
            color = Color.White,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            for (step in status.steps) Row(verticalAlignment = Alignment.CenterVertically) {
                when (step.state) {
                    SosStepState.BUSY -> CircularProgressIndicator(Modifier.size(34.dp), color = Color.White)
                    SosStepState.OK -> Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF00E676), modifier = Modifier.size(34.dp))
                    SosStepState.FAILED -> Icon(Icons.Filled.Error, null, tint = Color(0xFFFF5252), modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(step.label, color = Color.White, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold)
                    step.detail?.let { Text(it, color = Color(0xFFCCCCCC), fontSize = 17.sp) }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (status.running) Color(0xFF424242) else Color(0xFF2E7D32))
                .clickable(onClick = if (status.running) onStop else onClose),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (status.running) s.stop else s.close, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }
    }
}
