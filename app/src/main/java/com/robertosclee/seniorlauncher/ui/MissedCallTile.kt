package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.actions.DeviceQueries
import com.robertosclee.seniorlauncher.actions.TileLauncher
import com.robertosclee.seniorlauncher.calls.MissedCall
import com.robertosclee.seniorlauncher.i18n.CallStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val MissedColor = Color(0xFF8E1B1B)
private val CallBackColor = Color(0xFF2E7D32)
private val ClearColor = Color(0xFF455A64)

/**
 * Shown where the photos normally are: who called, when, and two big buttons. Both buttons ask for
 * a second tap, like the tiles. [others] = how many other people called as well; they come after this one.
 */
@Composable
fun MissedCallTile(
    call: MissedCall,
    others: Int,
    strings: Strings,
    flip: FlipState,
    modifier: Modifier = Modifier,
    onDone: () -> Unit,
) = OnTile(MissedColor) {
    val context = LocalContext.current
    val s = CallStrings.of(strings.locale)
    val tile = remember(call) { call.callBackTile() }
    val callId = "missed_call:${call.person}"
    val clearId = "missed_clear:${call.person}"

    Column(
        modifier.keyTile(MissedColor).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        BoxWithConstraints {
            val narrow = maxWidth < 300.dp
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CallerPhoto(call.contactId, Modifier.size(if (narrow) 56.dp else 112.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.AutoMirrored.Filled.PhoneMissed, null, tint = Ink, modifier = Modifier.size(24.dp))
                        Text(
                            s.missedCall + if (call.count > 1) " (${call.count}×)" else "",
                            color = Ink,
                            fontSize = if (narrow) 16.sp else 20.sp,
                            lineHeight = if (narrow) 18.sp else 23.sp,
                        )
                    }
                    Text(
                        call.name.ifBlank { s.unknownCaller },
                        color = Ink,
                        fontSize = if (narrow) 22.sp else 30.sp,
                        lineHeight = if (narrow) 25.sp else 34.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (narrow) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(timeText(call.time, strings), s.moreCallers.format(others).takeIf { others > 0 })
                            .joinToString("  ·  "),
                        color = Ink,
                        fontSize = if (narrow) 15.sp else 18.sp,
                        lineHeight = if (narrow) 17.sp else 21.sp,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (call.canCallBack) {
                val armed = flip.isArmed(callId)
                ActionButton(actionIcon(tile.action).first, if (armed) strings.tapAgainCall else s.callBack, CallBackColor, armed, Modifier.weight(1.3f)) {
                    if (!flip.tap(callId)) return@ActionButton
                    val error = TileLauncher.launch(context, tile, strings)
                    if (error == null) onDone() else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                }
            }
            val armed = flip.isArmed(clearId)
            ActionButton(Icons.Filled.Close, if (armed) s.tapAgainClear else s.clear, ClearColor, armed, Modifier.weight(1f)) {
                if (flip.tap(clearId)) onDone()
            }
        }
    }
}

@Composable
private fun CallerPhoto(contactId: Long?, modifier: Modifier) {
    val context = LocalContext.current
    val photo = remember(contactId) { contactId?.let { DeviceQueries.contactPhoto(context, it) } }
    Box(modifier.clip(CircleShape).background(Color(0xFF37474F)), contentAlignment = Alignment.Center) {
        if (photo != null) {
            Image(photo, null, contentScale = ContentScale.Crop, colorFilter = LocalSkin.current.imageFilter, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.fillMaxSize(0.7f))
        }
    }
}

/** Solid in every theme, like SOS, so that it is clearly a button. */
@Composable
private fun ActionButton(icon: ImageVector, label: String, color: Color, armed: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .fillMaxHeight()
            .clip(TileShape)
            .background(color)
            .border(if (armed) 4.dp else 1.dp, Color.White.copy(alpha = if (armed) 1f else 0.4f), TileShape)
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (!armed) Icon(icon, null, tint = Color.White, modifier = Modifier.size(40.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 19.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 3,
        )
    }
}

/** "14:05" today, otherwise with the day: "Wed 14:05". */
@Composable
private fun timeText(time: Long, strings: Strings): String {
    val pattern = timePattern(LocalUse24Hour.current, strings.locale)
    val today = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
    return formatTime(time, if (today) pattern else "EEE $pattern", strings.locale)
}
