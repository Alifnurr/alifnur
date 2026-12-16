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

private val LightColorScheme = lightColorScheme(
    primary = UoGNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FA),
    onPrimaryContainer = UoGNavyDark,
    secondary = UoGGold,
    onSecondary = Color.White,
    secondaryContainer = UoGGoldLight,
    onSecondaryContainer = UoGGoldDark,
    tertiary = UoGRoyalBlue,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    error = NegativeCrimson,
    onError = Color.White,
    errorContainer = NegativeContainer,
    onErrorContainer = NegativeCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF93B4FF),
    onPrimary = UoGNavyDark,
    primaryContainer = Color(0xFF173063),
    onPrimaryContainer = Color(0xFFDCE6FA),
    secondary = Color(0xFFE9BA54),
    onSecondary = Color(0xFF3E2B00),
    secondaryContainer = Color(0xFF5A4000),
    onSecondaryContainer = UoGGoldLight,
    tertiary = Color(0xFF7BA4FF),
    onTertiary = UoGNavyDark,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF2B3E63),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val UoGShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val EnglishTypography by lazy { buildUoGTypography(isAmharic = false) }
private val AmharicTypography by lazy { buildUoGTypography(isAmharic = true) }

@Composable
fun UoGFeedbackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isAmharic: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = if (isAmharic) AmharicTypography else EnglishTypography,
        shapes = UoGShapes,
        content = content
    )
}
