package com.unival.iotmanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = RedPrimary,
    onPrimary = Color.White,
    primaryContainer = RedContainer,
    onPrimaryContainer = Color(0xFF410002),
    secondary = NeutralGrey,
    onSecondary = Color.White,
    secondaryContainer = SurfaceGrey,
    onSecondaryContainer = Color(0xFF1B1B1D),
    tertiary = SuccessGreen,
    onTertiary = Color.White,
    tertiaryContainer = SuccessContainer,
    onTertiaryContainer = Color(0xFF002106),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = Color(0xFF410002),
    background = Color.White,
    onBackground = Color(0xFF1B1B1D),
    surface = Color.White,
    onSurface = Color(0xFF1B1B1D),
    surfaceVariant = SurfaceGrey,
    onSurfaceVariant = Color(0xFF44474A),
    outline = Color(0xFF8E9094),
    outlineVariant = OutlineGrey,
)

private val DarkColors = darkColorScheme(
    primary = RedPrimaryDark,
    onPrimary = Color(0xFF690005),
    primaryContainer = RedContainerDark,
    onPrimaryContainer = RedContainer,
    secondary = Color(0xFFC6C6CA),
    onSecondary = Color(0xFF2F3033),
    secondaryContainer = Color(0xFF3A3B3E),
    onSecondaryContainer = Color(0xFFE2E2E6),
    tertiary = SuccessGreenDark,
    onTertiary = Color(0xFF00390B),
    tertiaryContainer = SuccessContainerDark,
    onTertiaryContainer = SuccessContainer,
    error = DangerRedDark,
    onError = Color(0xFF690005),
    errorContainer = DangerContainerDark,
    onErrorContainer = DangerContainer,
    background = DarkBackground,
    onBackground = Color(0xFFE4E1E5),
    surface = DarkSurface,
    onSurface = Color(0xFFE4E1E5),
    surfaceVariant = Color(0xFF2A2A2E),
    onSurfaceVariant = Color(0xFFC4C6CA),
    outline = Color(0xFF8E9094),
    outlineVariant = Color(0xFF3F4044),
)

@Composable
fun IotTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = IotTypography,
        content = content,
    )
}
