package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = LightGreenHeader,
    onPrimary = Color.White,
    primaryContainer = LightGreenHeaderDark,
    onPrimaryContainer = Color.White,
    secondary = LightGreenHeader,
    onSecondary = Color.White,
    background = SurfaceDark,
    surface = CardBgDark,
    onBackground = TextPrimaryDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SubHeaderBgDark,
    onSurfaceVariant = TextSecondaryDark
)

private val LightColorScheme = lightColorScheme(
    primary = LightGreenHeader,
    onPrimary = Color.White,
    primaryContainer = LightGreenHeader,
    onPrimaryContainer = Color.White,
    secondary = LightGreenHeader,
    onSecondary = Color.White,
    background = SurfaceLight,
    surface = CardBgLight,
    onBackground = TextPrimaryLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SubHeaderBgLight,
    onSurfaceVariant = TextSecondaryLight
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
