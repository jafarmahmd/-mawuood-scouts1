package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ScoutGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = ScoutGreenContainerLight,
    onPrimaryContainer = ScoutGreenOnContainerLight,
    secondary = ScoutGold,
    onSecondary = Color.White,
    secondaryContainer = ScoutGoldContainerLight,
    onSecondaryContainer = ScoutGoldOnContainerLight,
    tertiary = ScoutGreenVibrant,
    onTertiary = Color.White,
    background = NeutralBgLight,
    onBackground = TextPrimaryLight,
    surface = NeutralSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = NeutralSurfaceLowLight,
    surfaceContainer = NeutralSurfaceLowLight,
    surfaceContainerHigh = NeutralSurfaceHighLight,
    surfaceContainerHighest = NeutralSurfaceVariantLight,
    surfaceVariant = NeutralSurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = NeutralOutlineLight,
    outlineVariant = NeutralOutlineVariantLight,
    error = StatusError,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = ScoutGreenPrimaryDark,
    onPrimary = ScoutGreenOnPrimaryDark,
    primaryContainer = ScoutGreenContainerDark,
    onPrimaryContainer = ScoutGreenOnContainerDark,
    secondary = ScoutGoldDark,
    onSecondary = Color(0xFF3E2C00),
    secondaryContainer = ScoutGoldContainerDark,
    onSecondaryContainer = ScoutGoldOnContainerDark,
    tertiary = ScoutGreenLight,
    onTertiary = Color(0xFF00210E),
    background = NeutralBgDark,
    onBackground = TextPrimaryDark,
    surface = NeutralSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceContainerLowest = NeutralBgDark,
    surfaceContainerLow = NeutralSurfaceLowDark,
    surfaceContainer = NeutralSurfaceDark,
    surfaceContainerHigh = NeutralSurfaceHighDark,
    surfaceContainerHighest = NeutralSurfaceVariantDark,
    surfaceVariant = NeutralSurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = NeutralOutlineDark,
    outlineVariant = NeutralOutlineVariantDark,
    error = StatusErrorDark,
    onError = Color(0xFF690005)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MawuoodScoutsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
