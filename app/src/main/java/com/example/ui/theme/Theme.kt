package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ArcadeColorScheme = darkColorScheme(
    primary = HudActionBlue,
    onPrimary = Color.White,
    secondary = HudGold,
    onSecondary = HudNavyDark,
    tertiary = HudCrimson,
    onTertiary = Color.White,
    background = SkyBlueTop,
    onBackground = Color.White,
    surface = SurfaceDarkNavy,
    onSurface = Color.White,
    surfaceVariant = SurfaceVariantNavy,
    onSurfaceVariant = Color(0xFFD8E4FF)
)

@Composable
fun HelixSmashTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ArcadeColorScheme,
        typography = AppTypography,
        content = content
    )
}
