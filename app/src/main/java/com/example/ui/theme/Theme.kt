package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ApexDarkColorScheme = darkColorScheme(
    primary = ElectricLime,
    onPrimary = InkOnAccent,
    primaryContainer = ElectricLimeDim,
    onPrimaryContainer = ElectricLime,
    secondary = CyberCyan,
    onSecondary = InkOnAccent,
    secondaryContainer = CyberCyanDim,
    onSecondaryContainer = CyberCyan,
    tertiary = ThermalAmber,
    onTertiary = InkOnAccent,
    tertiaryContainer = ThermalAmberDim,
    onTertiaryContainer = ThermalAmber,
    error = ShieldCrimson,
    onError = InkPrimary,
    errorContainer = ShieldCrimsonDim,
    onErrorContainer = ShieldCrimson,
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = SlateDeck,
    onSurface = InkPrimary,
    surfaceVariant = ElevatedDeck,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = SlateDeck,
    surfaceContainer = ElevatedDeck,
    surfaceContainerHigh = ElevatedDeckHigh,
    outline = TacticalBorder,
    outlineVariant = TacticalBorderSubtle
)

private val ApexShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ApexModeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = ApexTypography,
        shapes = ApexShapes,
        content = content
    )
}
