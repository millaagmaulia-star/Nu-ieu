package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RSPmusicColorScheme = darkColorScheme(
    primary = NeonRed,
    onPrimary = TextPrimary,
    primaryContainer = NeonRedSurface,
    onPrimaryContainer = NeonRedBright,
    secondary = NeonRedBright,
    onSecondary = PitchBlack,
    secondaryContainer = ObsidianCard,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonRedDim,
    onTertiary = TextPrimary,
    background = PitchBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PitchBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianCard,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = ErrorCrimson,
    onError = TextPrimary
)

val RSPmusicShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RSPmusicTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RSPmusicColorScheme,
        typography = RSPmusicTypography,
        shapes = RSPmusicShapes,
        content = content
    )
}
