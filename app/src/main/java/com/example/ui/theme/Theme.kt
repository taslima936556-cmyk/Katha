package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorBoostHighest = androidx.compose.ui.graphics.Color(0xFF242F42)

private val CinemaDarkColorScheme = darkColorScheme(
    primary = CinemaAmber,
    onPrimary = ObsidianNight,
    primaryContainer = CinemaAmberDark,
    onPrimaryContainer = CinemaAmberLight,
    secondary = StudioCyan,
    onSecondary = ObsidianNight,
    secondaryContainer = StudioCyanDark,
    onSecondaryContainer = StudioCyan,
    tertiary = EmotionCoral,
    onTertiary = ObsidianNight,
    tertiaryContainer = EmotionCoralDark,
    onTertiaryContainer = EmotionCoral,
    background = ObsidianNight,
    onBackground = ChalkWhite,
    surface = ObsidianSurface,
    onSurface = ChalkWhite,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SlateLight,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = ColorBoostHighest,
    outline = ObsidianStroke,
    outlineVariant = ObsidianElevated,
    error = EmotionCoral,
    onError = ObsidianNight
)

val KathaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KathaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CinemaDarkColorScheme,
        typography = KathaTypography,
        shapes = KathaShapes,
        content = content
    )
}
