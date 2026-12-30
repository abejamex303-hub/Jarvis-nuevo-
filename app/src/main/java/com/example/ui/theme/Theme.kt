package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorMixHighest = androidx.compose.ui.graphics.Color(0xFF351F5C)

private val JarvisDarkColorScheme = darkColorScheme(
    primary = EditorialGold,
    onPrimary = EditorialGoldOn,
    primaryContainer = EditorialGoldContainer,
    onPrimaryContainer = EditorialGold,
    secondary = ResearchCyan,
    onSecondary = ObsidianCanvas,
    secondaryContainer = ResearchCyanContainer,
    onSecondaryContainer = ResearchCyan,
    tertiary = OverlordCrimson,
    onTertiary = InkPrimary,
    tertiaryContainer = OverlordCrimsonContainer,
    onTertiaryContainer = OverlordCrimson,
    background = ObsidianCanvas,
    onBackground = InkPrimary,
    surface = DeepVioletBg,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = DeepVioletBg,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceCardElevated,
    surfaceContainerHighest = ColorMixHighest,
    outline = SurfaceOutline,
    outlineVariant = SurfaceOutline,
    error = OverlordCrimson,
    onError = InkPrimary,
    errorContainer = OverlordCrimsonContainer,
    onErrorContainer = OverlordCrimson,
)

val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun JarvisTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = Typography,
        shapes = JarvisShapes,
        content = content,
    )
}
