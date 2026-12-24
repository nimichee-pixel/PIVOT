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

private val PivotLightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = TerracottaSoft,
    onPrimaryContainer = TerracottaDarkContainer,
    secondary = ForestSage,
    onSecondary = Color.White,
    secondaryContainer = ForestSageSoft,
    onSecondaryContainer = SlateTealDeep,
    tertiary = BrassAmber,
    onTertiary = Color.White,
    tertiaryContainer = BrassAmberSoft,
    onTertiaryContainer = SlateTealDeep,
    background = AlabasterBg,
    onBackground = InkPrimary,
    surface = WarmSurface,
    onSurface = InkPrimary,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = OutlineWarm,
    error = LossCrimson,
    onError = Color.White,
    errorContainer = LossCrimsonSoft,
    onErrorContainer = LossCrimson
)

private val PivotDarkColorScheme = darkColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = TerracottaDarkContainer,
    onPrimaryContainer = TerracottaSoft,
    secondary = ProfitGreenDark,
    onSecondary = SlateTealDeep,
    secondaryContainer = SlateTealContainer,
    onSecondaryContainer = ForestSageSoft,
    tertiary = BrassAmber,
    onTertiary = SlateTealDeep,
    tertiaryContainer = Color(0xFF422F10),
    onTertiaryContainer = BrassAmberSoft,
    background = DarkCanvas,
    onBackground = CreamText,
    surface = DarkSurface,
    onSurface = CreamText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = MutedSandText,
    outline = DarkOutline,
    error = Color(0xFFF27B7B),
    onError = DarkCanvas,
    errorContainer = Color(0xFF4E1B1B),
    onErrorContainer = LossCrimsonSoft
)

val PivotShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PivotTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PivotDarkColorScheme else PivotLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PivotTypography,
        shapes = PivotShapes,
        content = content
    )
}
