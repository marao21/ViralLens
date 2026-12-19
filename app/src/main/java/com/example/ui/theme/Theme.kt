package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ViralLensDarkScheme = darkColorScheme(
    primary = SignalCoral,
    onPrimary = WarmWhite,
    primaryContainer = SignalCoralSoft,
    onPrimaryContainer = WarmWhite,
    secondary = SignalAmber,
    onSecondary = Obsidian,
    secondaryContainer = SignalAmberSoft,
    onSecondaryContainer = SignalAmber,
    tertiary = SignalCyan,
    onTertiary = Obsidian,
    tertiaryContainer = SignalCyanSoft,
    onTertiaryContainer = SignalCyan,
    background = Obsidian,
    onBackground = WarmWhite,
    surface = GraphiteBase,
    onSurface = WarmWhite,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = GraphiteBase,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = GraphiteElevated,
    surfaceContainerHighest = GraphiteHighest,
    outline = HairlineDark,
    outlineVariant = GraphiteElevated,
    error = SignalCoral,
    onError = WarmWhite,
)

private val ViralLensLightScheme = lightColorScheme(
    primary = CoralLight,
    onPrimary = SurfaceLight,
    secondary = AmberLight,
    onSecondary = SurfaceLight,
    tertiary = CyanLight,
    onTertiary = SurfaceLight,
    background = CloudWhite,
    onBackground = InkDark,
    surface = SurfaceLight,
    onSurface = InkDark,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkMuted,
    outline = HairlineLight,
)

val ViralLensShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ViralLensTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ViralLensDarkScheme else ViralLensLightScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ViralLensTypography,
        shapes = ViralLensShapes,
        content = content,
    )
}
