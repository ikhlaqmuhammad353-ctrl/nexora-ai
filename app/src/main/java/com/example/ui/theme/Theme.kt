package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NexoraDarkColorScheme = darkColorScheme(
    primary = NexoraCyan,
    onPrimary = NexoraObsidian,
    primaryContainer = Color(0xFF0A3347),
    onPrimaryContainer = NexoraCyanSoft,
    secondary = NexoraViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF281D4D),
    onSecondaryContainer = Color(0xFFDDD6FE),
    tertiary = NexoraBlue,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF162B54),
    onTertiaryContainer = Color(0xFFBFDBFE),
    background = NexoraObsidian,
    onBackground = NexoraTextPrimary,
    surface = NexoraMidnight,
    onSurface = NexoraTextPrimary,
    surfaceVariant = NexoraSurface,
    onSurfaceVariant = NexoraTextSecondary,
    surfaceContainerLow = NexoraMidnight,
    surfaceContainer = NexoraSurface,
    surfaceContainerHigh = NexoraSurfaceElevated,
    outline = NexoraGlassBorder,
    outlineVariant = Color(0xFF1E293B),
    error = NexoraRose,
    onError = Color.White
)

private val NexoraLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = NexoraVioletDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = NexoraBlue,
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = NexoraRose,
    onError = Color.White
)

val NexoraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NexoraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NexoraDarkColorScheme else NexoraLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexoraTypography,
        shapes = NexoraShapes,
        content = content
    )
}
