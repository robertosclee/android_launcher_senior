package com.robertosclee.seniorlauncher.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.config.AppTheme
import com.robertosclee.seniorlauncher.config.ColorMode

val HeaderBlue = Color(0xFF1F3A5F)

private fun bigTypography(font: FontFamily? = null, spacing: TextUnit = TextUnit.Unspecified): Typography {
    fun style(size: Int, weight: FontWeight? = null) =
        TextStyle(fontSize = size.sp, fontWeight = weight, fontFamily = font, letterSpacing = spacing)
    return Typography(
        bodyLarge = style(22),
        bodyMedium = style(20),
        titleLarge = style(26, FontWeight.Bold),
        titleMedium = style(22, FontWeight.SemiBold),
        labelLarge = style(20, FontWeight.SemiBold),
    )
}

private val DefaultTypography = bigTypography()
private val HudTypography = bigTypography(HudFont, 0.3.sp)

private val LightColors = lightColorScheme(
    primary = HeaderBlue,
    background = Color.White,
    surface = Color.White,
    surfaceContainerHigh = Color(0xFFF1F3F5), // dialogs, list rows
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC4FF),
    onPrimary = Color(0xFF0A2038),
    background = Color(0xFF121316),
    surface = Color(0xFF121316),
    surfaceContainerHigh = Color(0xFF26282D),
)
private val HudColors = darkColorScheme(
    primary = HudCyan,
    onPrimary = HudBackground,
    background = HudBackground,
    surface = HudPanel,
    surfaceContainerHigh = HudPanel, // dialogs
    onSurface = HudInk,
    onSurfaceVariant = HudDim,
    outline = HudCyan,
)

/** Colours for the dialogs of a theme that has its own page colours. */
private fun pageColors(skin: Skin, accent: Color) =
    if (skin.light) lightColorScheme(
        primary = accent,
        background = skin.background,
        surface = skin.panel,
        surfaceContainerHigh = skin.panel, // dialogs
        onSurface = skin.ink,
        outline = skin.line,
    ) else darkColorScheme(
        primary = accent,
        onPrimary = skin.background,
        background = skin.background,
        surface = skin.panel,
        surfaceContainerHigh = skin.panel, // dialogs
        onSurface = skin.ink,
        outline = skin.line,
    )

private fun colorsFor(theme: AppTheme, dark: Boolean): ColorScheme = when (theme) {
    AppTheme.DEFAULT, AppTheme.KEYS -> if (dark) DarkColors else LightColors
    AppTheme.HUD -> if (dark) HudColors else pageColors(HudLightSkin, HudTeal)
    AppTheme.EREADER -> if (dark) pageColors(EreaderDarkSkin, Color(0xFF6FD3AA)) else pageColors(EreaderSkin, Color(0xFF0B7A50))
    AppTheme.INK -> skinFor(theme, dark).let { pageColors(it, it.ink) }
}

/** The launcher's own text size (1 = normal). Already included in every sp; needed for sizes in dp. */
val LocalTextScale = staticCompositionLocalOf { 1f }

/** From this text size on, cards that normally share a row get more room. */
const val LARGE_TEXT = 1.3f

/** The chosen clock: true = 14:05, false = 2:05 PM. */
val LocalUse24Hour = staticCompositionLocalOf { true }

@Composable
@ReadOnlyComposable
fun isDark(mode: ColorMode): Boolean = when (mode) {
    ColorMode.DARK -> true
    ColorMode.LIGHT -> false
    ColorMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun SeniorTheme(
    theme: AppTheme = AppTheme.DEFAULT,
    dark: Boolean = true,
    textScale: Float = 1f,
    use24Hour: Boolean = true,
    content: @Composable () -> Unit,
) {
    val skin = skinFor(theme, dark)
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalSkin provides skin,
        LocalTextScale provides textScale,
        LocalUse24Hour provides use24Hour,
        LocalDensity provides Density(density.density, density.fontScale * textScale),
    ) {
        MaterialTheme(
            colorScheme = remember(theme, dark) { colorsFor(theme, dark) },
            typography = if (theme == AppTheme.HUD) HudTypography else DefaultTypography,
            content = content,
        )
    }
}
