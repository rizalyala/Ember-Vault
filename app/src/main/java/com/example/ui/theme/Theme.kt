package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EmberLightColorScheme = lightColorScheme(
    primary = AmberPrimary,
    onPrimary = OnAmber,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberGlow,
    secondary = CopperSecondary,
    onSecondary = OnAmber,
    secondaryContainer = CopperContainer,
    onSecondaryContainer = ParchmentPrimary,
    tertiary = SageSuccess,
    onTertiary = OnAmber,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = ParchmentPrimary,
    background = EspressoCanvas,
    onBackground = ParchmentPrimary,
    surface = EspressoSidebar,
    onSurface = ParchmentPrimary,
    surfaceVariant = EspressoCard,
    onSurfaceVariant = TaupeSecondary,
    surfaceContainerLowest = EspressoElevated,
    surfaceContainerLow = EspressoCanvas,
    surfaceContainer = EspressoSidebar,
    surfaceContainerHigh = EspressoCard,
    surfaceContainerHighest = EspressoCard,
    outline = EspressoOutlineStrong,
    outlineVariant = EspressoHairline,
    error = TerracottaError,
    onError = OnAmber,
    errorContainer = TerracottaContainer,
    onErrorContainer = ParchmentPrimary
)

val EmberShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun EmberVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EmberLightColorScheme,
        typography = Typography,
        shapes = EmberShapes,
        content = content
    )
}
