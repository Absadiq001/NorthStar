package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NorthstarDarkColorScheme = darkColorScheme(
    primary = SkyBright,
    onPrimary = OnSkyBright,
    primaryContainer = SkyContainer,
    onPrimaryContainer = SkySoft,
    secondary = SkySoft,
    onSecondary = OnSkyBright,
    secondaryContainer = NavyElevated,
    onSecondaryContainer = InkPrimary,
    tertiary = GoldAccent,
    onTertiary = OnGold,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = GoldSoft,
    background = NavyVoid,
    onBackground = InkPrimary,
    surface = NavySurface,
    onSurface = InkPrimary,
    surfaceVariant = NavyElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = NavyVoid,
    surfaceContainerLow = NavyDeep,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavyElevated,
    surfaceContainerHighest = NavyHighlight,
    outline = NavyOutline,
    outlineVariant = NavyOutlineSubtle,
    error = CoralAlert,
    onError = OnCoral,
    errorContainer = CoralContainer,
    onErrorContainer = CoralAlert,
)

val NorthstarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NorthstarTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NorthstarDarkColorScheme,
        typography = NorthstarTypography,
        shapes = NorthstarShapes,
        content = content,
    )
}
