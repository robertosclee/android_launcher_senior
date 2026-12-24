package com.robertosclee.seniorlauncher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A card that turns around on the first tap (showing what a second tap will do) and does it on
 * the second tap – the same behaviour as the tiles. [onClick] null = the caller handles gestures
 * (e.g. the clock, which also has a 3-second hold).
 */
@Composable
fun FlipCard(
    armed: Boolean,
    background: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
    back: @Composable ColumnScope.() -> Unit,
    front: @Composable BoxScope.() -> Unit,
) {
    val rotation by animateFloatAsState(if (armed) 180f else 0f, animationSpec = tween(400), label = "flip")
    val density = LocalDensity.current.density
    OnTile(background) { Box(
        modifier
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .keyTile(background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        if (rotation <= 90f) {
            front()
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f } // mirrored so it reads correctly after the turn
                    .border(4.dp, Ink, LocalSkin.current.backShape)
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
                content = back,
            )
        }
    } }
}

/** Standard back side: icon, title and "tap again" hint. */
@Composable
fun ColumnScope.FlipBack(icon: ImageVector, title: String, hint: String) {
    Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(26.dp))
    if (title.isNotBlank()) Text(
        title,
        color = Ink,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 2,
        lineHeight = 17.sp,
        overflow = TextOverflow.Ellipsis,
    )
    Text(hint, color = Ink, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 13.sp, maxLines = 3)
}

/** Shared "first tap turns, second tap does it" logic. Returns true when the action should run. */
class FlipState(private val get: () -> String?, private val set: (String?) -> Unit) {
    fun isArmed(id: String) = get() == id

    fun tap(id: String): Boolean = if (get() == id) {
        set(null)
        true
    } else {
        set(id)
        false
    }
}
