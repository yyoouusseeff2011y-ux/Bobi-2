package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BobiLightColorScheme = lightColorScheme(
    primary = BobiYellow,
    onPrimary = BobiDarkBrown,
    primaryContainer = BobiSoftBeige,
    onPrimaryContainer = BobiDarkBrown,
    secondary = BobiCoffeeMilk,
    onSecondary = BobiWhite,
    secondaryContainer = BobiSoftBeige,
    onSecondaryContainer = BobiDarkBrown,
    tertiary = BobiLightPink,
    onTertiary = BobiDarkBrown,
    tertiaryContainer = BobiLightPink,
    onTertiaryContainer = BobiDarkBrown,
    background = BobiWhite,
    onBackground = BobiDarkBrown,
    surface = BobiWhite,
    onSurface = BobiDarkBrown,
    surfaceVariant = BobiSoftBeige,
    onSurfaceVariant = BobiDarkBrown,
    surfaceContainerLowest = BobiWhite,
    surfaceContainerLow = BobiWarmCream,
    surfaceContainer = BobiSoftBeige,
    surfaceContainerHigh = BobiSoftBeige,
    outline = BobiCoffeeMilk,
    outlineVariant = BobiSoftBeige,
    error = BobiDarkBrown,
    onError = BobiWhite,
    errorContainer = BobiLightPink,
    onErrorContainer = BobiDarkBrown
)

private val BobiDarkColorScheme = darkColorScheme(
    primary = BobiYellow,
    onPrimary = BobiDarkBrown,
    primaryContainer = BobiDarkCardElevated,
    onPrimaryContainer = BobiSoftBeige,
    secondary = BobiCoffeeMilk,
    onSecondary = BobiDarkBrown,
    secondaryContainer = BobiDarkCard,
    onSecondaryContainer = BobiSoftBeige,
    tertiary = BobiLightPink,
    onTertiary = BobiDarkBrown,
    tertiaryContainer = BobiDarkCardElevated,
    onTertiaryContainer = BobiLightPink,
    background = BobiDarkSurface,
    onBackground = BobiSoftBeige,
    surface = BobiDarkSurface,
    onSurface = BobiSoftBeige,
    surfaceVariant = BobiDarkCard,
    onSurfaceVariant = BobiCoffeeMilk,
    surfaceContainerLowest = BobiDarkSurface,
    surfaceContainerLow = BobiDarkCard,
    surfaceContainer = BobiDarkCard,
    surfaceContainerHigh = BobiDarkCardElevated,
    outline = BobiCoffeeMilk,
    outlineVariant = BobiDarkCardElevated,
    error = BobiLightPink,
    onError = BobiDarkBrown,
    errorContainer = BobiDarkCardElevated,
    onErrorContainer = BobiLightPink
)

val BobiShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BobiTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) BobiDarkColorScheme else BobiLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BobiTypography,
        shapes = BobiShapes,
        content = content
    )
}
