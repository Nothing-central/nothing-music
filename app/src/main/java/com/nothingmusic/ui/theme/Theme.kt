package com.nothingmusic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NothingColorScheme = darkColorScheme(
    primary = NothingGold,
    onPrimary = NothingBlack,
    primaryContainer = NothingGoldDim,
    onPrimaryContainer = NothingTextPrimary,
    secondary = NothingGold,
    onSecondary = NothingBlack,
    secondaryContainer = NothingSurface2,
    onSecondaryContainer = NothingTextPrimary,
    tertiary = NothingGoldDim,
    onTertiary = NothingBlack,
    background = NothingBlack,
    onBackground = NothingTextPrimary,
    surface = NothingSurface,
    onSurface = NothingTextPrimary,
    surfaceVariant = NothingSurface2,
    onSurfaceVariant = NothingTextSecondary,
    surfaceDim = NothingBlack,
    surfaceBright = NothingSurface2,
    surfaceContainerLowest = NothingBlack,
    surfaceContainerLow = NothingBlack,
    surfaceContainer = NothingSurface,
    surfaceContainerHigh = NothingSurface,
    surfaceContainerHighest = NothingSurface2,
    outline = NothingDivider,
    outlineVariant = NothingDivider,
    inverseSurface = NothingTextPrimary,
    inverseOnSurface = NothingBlack,
    inversePrimary = NothingGoldDim,
    error = Color(0xFFCF6679),
    onError = NothingBlack
)

@Composable
fun MusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NothingColorScheme,
        typography = Typography,
        content = content
    )
}
