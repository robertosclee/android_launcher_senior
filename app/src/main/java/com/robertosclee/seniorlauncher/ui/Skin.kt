package com.robertosclee.seniorlauncher.ui

import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.border
import com.robertosclee.seniorlauncher.config.AppTheme
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// ---- HUD colours ----
val HudCyan = Color(0xFF00E5FF)
val HudInk = Color(0xFFE0FBFF)
val HudDim = Color(0xFF8FD3DE)
val HudBackground = Color(0xFF01070B)
val HudPanel = Color(0xFF04161E)

/** Lines in the light HUD theme. */
val HudTeal = Color(0xFF00839A)

/** Built into Android; slightly narrow, so the small cards hold as much text as in the default theme. */
val HudFont = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Normal),
    Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Bold),
    Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Black),
)

private val HudShape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp)
private val HudBackShape = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp)

/** Colour of a card without a colour of its own, such as the clock. */
val DarkCard = Color(0xFF1E1E1E)

private val InkDark = Color(0xFF3A2F31)
private val InkPaper = Color(0xFFF8F3F0)

/** Battery fill in the INK theme (light / dark version), so that the percentage on top stays readable. */
val MonoFill = Color(0xFFD3CAC6)
val MonoFillDark = Color(0xFF6A5E60)

/**
 * Looks at a picture as if through frosted glass: softer colours ([saturation] 0..1), mixed with
 * [milk] (0..1) of the [paper] colour. Outlines stay sharp, so faces and icons stay recognisable.
 */
private fun frostedImage(saturation: Float, milk: Float, paper: Color): ColorFilter {
    val m = ColorMatrix().apply { setToSaturation(saturation) }
    val tint = floatArrayOf(paper.red, paper.green, paper.blue)
    for (row in 0..2) {
        for (column in 0..2) m[row, column] *= 1f - milk
        m[row, 4] = 255f * milk * tint[row]
    }
    return ColorFilter.colorMatrix(m)
}

enum class TileStyle { FLAT, KEY, HUD, CARD }

/** What the home screen, Apps, agenda and log screens need to know about the chosen theme. */
@Immutable
data class Skin(
    val tiles: TileStyle,
    /** Text and icons. */
    val ink: Color,
    /** Less important text; null = each place has its own grey. */
    val dim: Color? = null,
    val background: Color = Color(0xFF101010),
    /** Cards, and the bars and rows on the full-screen pages. */
    val panel: Color = DarkCard,
    /** Status bar. */
    val header: Color = Color.Black,
    /** Card outlines and dividers. */
    val line: Color = Color.Transparent,
    /** Behind the name at the bottom of a tile. */
    val labelStrip: Color = Color.Black.copy(alpha = 0.55f),
    /** Dark text on a light background. */
    val light: Boolean = false,
    /** Text and icons only in [ink]; the only colours are the frosted tiles and warnings. */
    val mono: Boolean = false,
    /** CARD tiles: how colourful the frosted tile colours are, 0..1. */
    val frost: Float = 0f,
    /** For contact photos, the slideshow and app icons; null = shown as they are. */
    val imageFilter: ColorFilter? = null,
    val cardShape: Shape = TileShape,
    /** Border on the back of a turned tile. The back is drawn mirrored, so this is too. */
    val backShape: Shape = cardShape,
    /** Tile names; null = the normal font. */
    val titleFont: FontFamily? = null,
    /** Clock font and height; 0 = the normal clock, which follows the phone's font size. */
    val clockFont: FontFamily? = null,
    val clockSize: Dp = 0.dp,
    val clockScaleX: Float = 1f,
    val clockWeight: FontWeight = FontWeight.Bold,
) {
    /** The same theme for the content of a tile in [color]; see [OnTile]. */
    fun onTile(color: Color): Skin =
        if (!light || (tiles != TileStyle.FLAT && tiles != TileStyle.KEY) || isColorless(color)) this
        else copy(ink = Color.White, dim = null, light = false, labelStrip = Color.Black.copy(alpha = 0.55f))

    /** The same theme for the content of a solid tile (SOS): light text in the light themes. */
    fun onStrong(): Skin =
        if (!light) this
        else copy(ink = if (mono) InkPaper else Color.White, panel = HudPanel, light = false, mono = false, labelStrip = Color.Black.copy(alpha = 0.25f))
}

val DefaultSkin = Skin(tiles = TileStyle.FLAT, ink = Color.White)
val KeysSkin = Skin(tiles = TileStyle.KEY, ink = Color.White)
val HudSkin = Skin(
    tiles = TileStyle.HUD,
    ink = HudInk,
    dim = HudDim,
    background = HudBackground,
    panel = HudPanel,
    header = HudBackground,
    line = HudCyan.copy(alpha = 0.6f),
    cardShape = HudShape,
    backShape = HudBackShape,
    clockFont = FontFamily.Monospace,
    clockSize = 32.dp,
)
val EreaderSkin = Skin(
    tiles = TileStyle.CARD,
    ink = Color(0xFF1B1B1D),
    dim = Color(0xFF5F6166),
    background = Color(0xFFF4F4F5),
    panel = Color.White,
    header = Color(0xFFF4F4F5),
    line = Color(0xFFDADBDE),
    labelStrip = Color.White.copy(alpha = 0.6f),
    light = true,
    frost = 0.85f,
    imageFilter = frostedImage(saturation = 0.7f, milk = 0.22f, paper = Color.White),
    cardShape = RoundedCornerShape(14.dp),
    titleFont = FontFamily.Serif,
    clockFont = FontFamily.Serif,
    clockSize = 38.dp,
)
val InkSkin = Skin(
    tiles = TileStyle.CARD,
    ink = InkDark,
    dim = Color(0xFF6B5F61),
    background = InkPaper,
    panel = InkPaper,
    header = InkPaper,
    line = Color(0xFF9B9091),
    labelStrip = InkPaper.copy(alpha = 0.6f),
    light = true,
    mono = true,
    frost = 0.6f,
    imageFilter = frostedImage(saturation = 0.45f, milk = 0.22f, paper = InkPaper),
    cardShape = RoundedCornerShape(4.dp),
    titleFont = HudFont,
    clockFont = HudFont,
    clockSize = 56.dp,
    clockScaleX = 0.8f,
    clockWeight = FontWeight.Black,
)

// ---- The other version of each theme: light for the dark ones, dark for the light ones ----

/** Coloured tiles stay as they are (see [Skin.onTile]); the page and colourless tiles are light. */
private fun lightTiles(style: TileStyle) = Skin(
    tiles = style,
    ink = Color(0xFF1B1C1E),
    dim = Color(0xFF5A5D63),
    background = Color(0xFFE9EBEE),
    panel = Color.White,
    header = Color(0xFFE9EBEE),
    line = Color(0xFFD0D3D8),
    light = true,
)
val DefaultLightSkin = lightTiles(TileStyle.FLAT)
val KeysLightSkin = lightTiles(TileStyle.KEY)
val HudLightSkin = HudSkin.copy(
    ink = Color(0xFF05303B),
    dim = Color(0xFF3F6A75),
    background = Color(0xFFEAF6F9),
    panel = Color(0xFFFAFEFF),
    header = Color(0xFFEAF6F9),
    line = HudTeal.copy(alpha = 0.6f),
    labelStrip = Color.White.copy(alpha = 0.7f),
    light = true,
)
val EreaderDarkSkin = EreaderSkin.copy(
    ink = Color(0xFFE8E8EA),
    dim = Color(0xFFA9ABB1),
    background = Color(0xFF151618),
    panel = Color(0xFF222428),
    header = Color(0xFF151618),
    line = Color(0xFF43464D),
    labelStrip = Color.Black.copy(alpha = 0.6f),
    light = false,
    imageFilter = frostedImage(saturation = 0.7f, milk = 0.15f, paper = Color(0xFF222428)),
)
private val InkNight = Color(0xFF211C1D)
val InkDarkSkin = InkSkin.copy(
    ink = Color(0xFFEFE7E3),
    dim = Color(0xFFB5A9A8),
    background = InkNight,
    panel = InkNight,
    header = InkNight,
    line = Color(0xFF6F6464),
    labelStrip = InkNight.copy(alpha = 0.6f),
    light = false,
    imageFilter = frostedImage(saturation = 0.45f, milk = 0.15f, paper = InkNight),
)

fun skinFor(theme: AppTheme, dark: Boolean): Skin = when (theme) {
    AppTheme.DEFAULT -> if (dark) DefaultSkin else DefaultLightSkin
    AppTheme.KEYS -> if (dark) KeysSkin else KeysLightSkin
    AppTheme.HUD -> if (dark) HudSkin else HudLightSkin
    AppTheme.EREADER -> if (dark) EreaderDarkSkin else EreaderSkin
    AppTheme.INK -> if (dark) InkDarkSkin else InkSkin
}

/** Black, white and pure greys: tiles without a colour of their own, such as the clock. */
fun isColorless(color: Color): Boolean {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[1] < 0.1f || hsv[2] < 0.05f
}

/**
 * Wrap a tile in this, [keyTile] included. In the light flat and keys themes the coloured tiles
 * keep their full colour, so what is on them needs light text while the page has dark text.
 */
@Composable
fun OnTile(color: Color, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSkin provides LocalSkin.current.onTile(color), content = content)
}

val LocalSkin = staticCompositionLocalOf { DefaultSkin }

/** Colour of text and icons on tiles and full-screen pages. */
val Ink: Color
    @Composable @ReadOnlyComposable get() = LocalSkin.current.ink

/** Less important text: the theme's own dim colour, or else [default]. */
@Composable
@ReadOnlyComposable
fun dimInk(default: Color): Color = LocalSkin.current.dim ?: default

/** [color] was picked for a dark background; this is the version that is readable in this theme. */
@Composable
@ReadOnlyComposable
fun legible(color: Color): Color {
    val skin = LocalSkin.current
    if (skin.mono) return skin.ink
    if (!skin.light) return color
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    if (hsv[1] < 0.1f) return skin.ink
    if (hsv[0] in 40f..65f) return Color(0xFFB86E00) // darkened yellow turns olive; use amber
    return Color.hsv(hsv[0], hsv[1].coerceAtLeast(0.75f), hsv[2].coerceAtMost(0.58f))
}

/** Icon on a tile. Where the tile itself is not coloured, the icon carries the tile's colour. */
@Composable
@ReadOnlyComposable
fun tileIcon(tileColor: Color): Color = if (LocalSkin.current.light) legible(tileColor) else Ink

/**
 * The big clock. Themes with their own clock size ignore the phone's font size but follow the
 * launcher's. It never gets wider than [maxWidth]. Sizes are worked out in dp, because Android
 * hardly enlarges an sp size that is already big.
 */
@Composable
fun ClockText(text: String, maxWidth: Dp) {
    val skin = LocalSkin.current
    val ownSize = skin.clockSize != 0.dp
    val size = with(LocalDensity.current) {
        val wanted = if (ownSize) skin.clockSize * LocalTextScale.current else 36.dp * fontScale
        // A digit is about 0.6 of the font size wide, the colon at most as much.
        minOf(wanted, maxWidth / (text.length * 0.6f * skin.clockScaleX)).toSp()
    }
    Text(
        text,
        color = Ink,
        fontSize = size,
        lineHeight = size * 1.05f,
        fontFamily = skin.clockFont,
        fontWeight = skin.clockWeight,
        letterSpacing = if (ownSize) 0.sp else TextUnit.Unspecified,
        maxLines = 1,
        softWrap = false,
        style = LocalTextStyle.current.copy(textGeometricTransform = TextGeometricTransform(scaleX = skin.clockScaleX)),
    )
}

/** Full-screen background; the HUD adds a faint grid. */
fun Modifier.screenBackground(): Modifier = composed {
    val skin = LocalSkin.current
    if (skin.tiles != TileStyle.HUD) background(skin.background)
    else background(skin.background).drawBehind {
        val step = 28.dp.toPx()
        val line = if (skin.light) HudTeal.copy(alpha = 0.1f) else HudCyan.copy(alpha = 0.07f)
        var x = step
        while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height)); x += step }
        var y = step
        while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y)); y += step }
    }
}

/** Bars and list rows on the full-screen pages. */
fun Modifier.panelBackground(): Modifier = composed { LocalSkin.current.let { background(it.panel).underline(it.line) } }

/** Status bar at the top of the home screen. */
fun Modifier.headerBackground(): Modifier = composed { LocalSkin.current.let { background(it.header).underline(it.line) } }

private fun Modifier.underline(color: Color) = drawBehind {
    val w = 1.5.dp.toPx()
    drawLine(color, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
}

/** Version of a tile colour that shows up on black (or, with [light], on white). Greys become cyan. */
fun hudAccent(color: Color, light: Boolean = false): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    if (hsv[1] < 0.15f || hsv[2] < 0.05f) return if (light) HudTeal else HudCyan
    if (light) return Color.hsv(hsv[0], hsv[1].coerceIn(0.7f, 0.95f), 0.62f)
    return Color.hsv(hsv[0], hsv[1].coerceIn(0.45f, 0.78f), 1f)
}

/**
 * Frosted-glass card: a milky tint of [color], lighter towards the top, with a soft edge of the
 * same tint. Colours without a hue (clock, Apps button) stay plain paper. [strong] tiles get a
 * muted but solid fill, dark enough for light text.
 */
fun Modifier.frostedCard(skin: Skin, color: Color, strong: Boolean): Modifier {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    val (hue, saturation, _) = hsv
    if (saturation < 0.1f || hsv[2] < 0.05f) {
        return background(skin.panel).border(1.5.dp, skin.line, skin.cardShape)
    }
    if (strong) {
        val fill = Color.hsv(hue, (saturation * skin.frost).coerceAtMost(0.65f), 0.68f)
        return background(Brush.verticalGradient(listOf(lerp(fill, Color.White, 0.08f), fill)))
            .border(1.5.dp, lerp(fill, Color.White, 0.35f), skin.cardShape)
    }
    val tint = Color.hsv(hue, saturation * skin.frost, if (skin.light) 0.88f else 0.75f)
    return background(Brush.verticalGradient(listOf(lerp(skin.panel, tint, 0.18f), lerp(skin.panel, tint, 0.42f))))
        .border(1.5.dp, lerp(skin.line, tint, 0.6f), skin.cardShape)
}

/** Dark glass tile with a glowing [accent] outline and corner brackets. [glow]: 0 = idle, 1 = pressed. */
fun Modifier.hudFrame(panel: Color, accent: Color, strong: Boolean, glow: () -> Float): Modifier = this
    .clip(HudShape)
    .background(panel)
    .drawWithContent {
        val g = glow()
        val top = if (strong) 0.45f else 0.08f
        val bottom = if (strong) 0.65f else 0.24f
        drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = top + 0.2f * g), accent.copy(alpha = bottom + 0.2f * g))))
        drawContent()
        // Drawn over the content so that full-size contact photos get the frame too. The shape
        // clips the outer half of every stroke.
        val outline = HudShape.createOutline(size, layoutDirection, this)
        drawOutline(outline, accent.copy(alpha = 0.18f + 0.3f * g), style = Stroke(12.dp.toPx()))
        drawOutline(outline, accent, style = Stroke(3.dp.toPx()))
        val len = 18.dp.toPx()
        val thick = 4.dp.toPx()
        val half = thick / 2
        val (w, h) = size.width to size.height
        drawLine(accent, Offset(0f, half), Offset(len, half), thick)
        drawLine(accent, Offset(half, 0f), Offset(half, len), thick)
        drawLine(accent, Offset(w - len, h - half), Offset(w, h - half), thick)
        drawLine(accent, Offset(w - half, h - len), Offset(w - half, h), thick)
    }
