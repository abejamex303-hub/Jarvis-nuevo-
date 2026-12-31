package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ColorMixHighest = Color(0xFF192B34)

private val JarvisDarkColorScheme = darkColorScheme(
    primary = EditorialGold,
    onPrimary = EditorialGoldOn,
    primaryContainer = EditorialGoldContainer,
    onPrimaryContainer = EditorialGoldBright,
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

// Angular chamfered armor plate geometry across Material 3 components
val JarvisShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(10.dp),
    large = CutCornerShape(14.dp),
    extraLarge = CutCornerShape(18.dp),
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
