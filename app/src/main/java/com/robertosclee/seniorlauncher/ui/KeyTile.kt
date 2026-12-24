package com.robertosclee.seniorlauncher.ui

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp

/** Shape of a tile's face. */
val TileShape = RoundedCornerShape(12.dp)

/** Height of the darker "side" under each key. */
val KeyEdge = 6.dp

/** How far the face sinks into the edge while pressed. */
private val KeySink = 5.dp

/**
 * Pressable-key look: a rounded face in [color] sitting on a darker edge of the same colour, so
 * each tile looks like a physical button. While a finger is on it the face sinks down into the
 * edge, and it springs back on release or when the touch turns into a scroll. Touches are only
 * watched, never consumed, so the tile's own click/hold handling is unchanged. Content (and
 * anything after this modifier, such as clickable or padding) applies to the face only.
 *
 * That is the KEYS theme. The others draw the same tile differently: DEFAULT flat, without the
 * edge; HUD as a glowing frame in [color]; EREADER and INK as a card with a frosted tint of [color].
 * They light up or darken while pressed. [strong] marks a tile that must stand out (SOS): it gets
 * a solid fill in every theme.
 */
fun Modifier.keyTile(color: Color, strong: Boolean = false): Modifier = composed {
    val skin = LocalSkin.current
    var pressed by remember { mutableStateOf(false) }
    val sink by animateDpAsState(if (pressed) KeySink else 0.dp, tween(if (pressed) 60 else 140), label = "keySink")
    val glow = animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 60 else 200), label = "hudGlow")
    val touch = this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pressed = true
                try {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Final).changes
                            .firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (change.isConsumed && change.positionChanged()) break // scrolling
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    }
                } finally {
                    pressed = false
                }
            }
        }
    // In the light themes, tiles without a colour of their own are as light as the page.
    val face = if (skin.light && isColorless(color)) skin.panel else color
    when (skin.tiles) {
        TileStyle.HUD -> touch.hudFrame(skin.panel, hudAccent(color, skin.light), strong) { glow.value }
        TileStyle.FLAT -> touch.clip(TileShape).background(face).pressShade(glow)
        TileStyle.CARD -> touch.clip(skin.cardShape).pressShade(glow).frostedCard(skin, color, strong)
        TileStyle.KEY -> touch
            .clip(TileShape)
            .background(darken(face))
            .padding(top = sink, bottom = KeyEdge - sink)
            .clip(TileShape)
            .background(face)
    }
}

/** Darkens the whole tile, photo included, while it is pressed. */
private fun Modifier.pressShade(glow: State<Float>) = drawWithContent {
    drawContent()
    if (glow.value > 0f) drawRect(Color.Black.copy(alpha = 0.2f * glow.value))
}

private fun darken(c: Color, f: Float = 0.62f) = Color(c.red * f, c.green * f, c.blue * f, c.alpha)
