package com.robertosclee.seniorlauncher.calls

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.robertosclee.seniorlauncher.ui.keepClearOfSystemBars
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.i18n.CallStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.ui.rememberContactPhoto

/** Full-screen incoming call: big photo + name, a big green and a big red button. No swiping. */
class CallActivity : ComponentActivity() {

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
        val config = (application as SeniorLauncherApp).configRepository.config.value
        val strings = Strings.forLanguage(config.language)

        setContent {
            val call by IncomingCalls.current.collectAsStateWithLifecycle()
            LaunchedEffect(call) { if (call == null) finish() }
            call?.let { CallScreen(it, strings) }
        }
    }

    override fun onResume() {
        super.onResume()
        IncomingCalls.screenShown = true
        IncomingCalls.inFront = true
    }

    override fun onPause() {
        IncomingCalls.inFront = false
        super.onPause()
    }

    @Composable
    private fun CallScreen(call: IncomingCall, strings: Strings) {
        val photo = rememberContactPhoto(call.contactId)
        val callStrings = CallStrings.of(strings.locale)
        Column(
            Modifier.fillMaxSize().background(Color.Black).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                when (call.source) {
                    CallSource.PHONE -> strings.incomingCall
                    CallSource.WHATSAPP -> strings.incomingWhatsapp
                    CallSource.WHATSAPP_VIDEO -> callStrings.incomingWhatsappVideo
                } + if (call.test) " (${callStrings.test})" else "",
                color = if (call.source == CallSource.PHONE) Color.White else Color(0xFF25D366),
                fontSize = 28.sp,
                modifier = Modifier.padding(top = 24.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(220.dp).clip(CircleShape).background(Color(0xFF37474F)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (photo != null) {
                        Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(160.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    call.name,
                    color = Color.White,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 50.sp,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BigButton(Icons.Filled.CallEnd, strings.decline, Color(0xFFD32F2F)) {
                    IncomingCalls.decline(this@CallActivity)
                }
                BigButton(if (call.source == CallSource.WHATSAPP_VIDEO) Icons.Filled.Videocam else Icons.Filled.Call, strings.accept, Color(0xFF2E7D32)) {
                    IncomingCalls.answer(this@CallActivity)
                }
            }
        }
    }

    @Composable
    private fun BigButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, onClick: () -> Unit) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(140.dp).clip(CircleShape).background(color).clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(80.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(label, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
    }
}
