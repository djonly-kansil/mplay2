package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.DarkThemeStyle

private val CharcoalDarkColorScheme = darkColorScheme(
    primary = MplayGold,
    onPrimary = CharcoalBackground,
    primaryContainer = MplayGoldContainer,
    onPrimaryContainer = MplayGoldBright,
    secondary = MplayGoldMuted,
    onSecondary = CharcoalBackground,
    secondaryContainer = CharcoalSurfaceHigh,
    onSecondaryContainer = TextPrimary,
    tertiary = MplayGoldBright,
    onTertiary = CharcoalBackground,
    background = CharcoalBackground,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = CharcoalBackground,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalSurfaceElevated,
    surfaceContainerHigh = CharcoalSurfaceHigh,
    outline = CharcoalOutline,
    outlineVariant = CharcoalSurfaceHigh,
    error = ErrorRose,
    onError = CharcoalBackground
)

private val AmoledDarkColorScheme = darkColorScheme(
    primary = MplayGold,
    onPrimary = AmoledBackground,
    primaryContainer = MplayGoldContainer,
    onPrimaryContainer = MplayGoldBright,
    secondary = MplayGoldMuted,
    onSecondary = AmoledBackground,
    secondaryContainer = AmoledSurfaceHigh,
    onSecondaryContainer = TextPrimary,
    tertiary = MplayGoldBright,
    onTertiary = AmoledBackground,
    background = AmoledBackground,
    onBackground = TextPrimary,
    surface = AmoledSurface,
    onSurface = TextPrimary,
    surfaceVariant = AmoledSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = AmoledBackground,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledSurfaceElevated,
    surfaceContainerHigh = AmoledSurfaceHigh,
    outline = AmoledOutline,
    outlineVariant = AmoledSurfaceHigh,
    error = ErrorRose,
    onError = AmoledBackground
)

private val LightColorScheme = lightColorScheme(
    primary = MplayGoldLightPrimary,
    onPrimary = Color.White,
    primaryContainer = MplayGoldLightContainer,
    onPrimaryContainer = MplayGoldLightOnContainer,
    secondary = MplayGoldMuted,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceHigh,
    onSecondaryContainer = LightTextPrimary,
    tertiary = MplayGold,
    onTertiary = LightTextPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = LightSurfaceHigh,
    outline = LightOutline,
    outlineVariant = LightSurfaceHigh,
    error = ErrorLight,
    onError = Color.White
)

val MplayShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MplayTheme(
    themeStyle: DarkThemeStyle = DarkThemeStyle.CHARCOAL,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        DarkThemeStyle.CHARCOAL -> CharcoalDarkColorScheme
        DarkThemeStyle.AMOLED -> AmoledDarkColorScheme
        DarkThemeStyle.LIGHT -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MplayTypography,
        shapes = MplayShapes,
        content = content
    )
}
