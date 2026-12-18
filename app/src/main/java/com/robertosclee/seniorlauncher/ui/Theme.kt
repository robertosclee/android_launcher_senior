package com.robertosclee.seniorlauncher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.config.AppTheme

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

private val DefaultColors = lightColorScheme(primary = HeaderBlue)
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

private fun paperColors(skin: Skin, accent: Color) = lightColorScheme(
    primary = accent,
    background = skin.background,
    surface = skin.panel,
    surfaceContainerHigh = skin.panel, // dialogs
    onSurface = skin.ink,
    outline = skin.line,
)
private val EreaderColors = paperColors(EreaderSkin, Color(0xFF0B7A50))
private val InkColors = paperColors(InkSkin, InkSkin.ink)

@Composable
fun SeniorTheme(theme: AppTheme = AppTheme.DEFAULT, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSkin provides skinFor(theme)) {
        MaterialTheme(
            colorScheme = when (theme) {
                AppTheme.DEFAULT, AppTheme.KEYS -> DefaultColors
                AppTheme.HUD -> HudColors
                AppTheme.EREADER -> EreaderColors
                AppTheme.INK -> InkColors
            },
            typography = if (theme == AppTheme.HUD) HudTypography else DefaultTypography,
            content = content,
        )
    }
}
