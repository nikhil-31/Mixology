package com.capstone.nik.mixology.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val MixologyLightColorScheme = lightColorScheme(
    primary = MixologyRed,
    onPrimary = Color.White,
    primaryContainer = MixologyGray,
    onPrimaryContainer = MixologyText,
    secondary = MixologyNavy,
    onSecondary = Color.White,
    secondaryContainer = MixologyLightSecondaryContainer,
    onSecondaryContainer = MixologyLightOnSecondaryContainer,
    background = MixologyGray,
    onBackground = MixologyText,
    surface = Color.White,
    onSurface = MixologyText,
    // Darker than the grey background, so chips and placeholders show on it as well as on white.
    surfaceVariant = MixologyLightSurfaceVariant,
    onSurfaceVariant = MixologyText,
    surfaceDim = MixologyLightSurfaceDim,
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = MixologyLightSurfaceContainerLow,
    surfaceContainer = MixologyLightSurfaceContainer,
    surfaceContainerHigh = MixologyLightSurfaceContainerHigh,
    surfaceContainerHighest = MixologyLightSurfaceContainerHighest,
    outline = MixologyHighlight,
    outlineVariant = MixologyLightOutlineVariant,
    error = MixologyRed,
    onError = Color.White,
)

private val MixologyDarkColorScheme = darkColorScheme(
    primary = MixologyDarkPrimary,
    onPrimary = MixologyDarkOnPrimary,
    primaryContainer = MixologyDarkPrimaryContainer,
    onPrimaryContainer = MixologyDarkOnPrimaryContainer,
    secondary = MixologyDarkSecondary,
    onSecondary = MixologyDarkOnSecondary,
    secondaryContainer = MixologyDarkSecondaryContainer,
    onSecondaryContainer = MixologyDarkOnSecondaryContainer,
    background = MixologyDarkBackground,
    onBackground = MixologyOnDark,
    surface = MixologyDarkSurface,
    onSurface = MixologyOnDark,
    surfaceVariant = MixologyDarkSurfaceVariant,
    onSurfaceVariant = MixologyOnDarkVariant,
    surfaceDim = MixologyDarkBackground,
    surfaceBright = MixologyDarkSurfaceBright,
    surfaceContainerLowest = MixologyDarkSurfaceContainerLowest,
    surfaceContainerLow = MixologyDarkSurfaceContainerLow,
    surfaceContainer = MixologyDarkSurfaceContainer,
    surfaceContainerHigh = MixologyDarkSurfaceContainerHigh,
    surfaceContainerHighest = MixologyDarkSurfaceContainerHighest,
    outline = MixologyDarkOutline,
    outlineVariant = MixologyDarkOutlineVariant,
    error = MixologyDarkPrimary,
    onError = MixologyDarkOnPrimary,
)

@Composable
fun MixologyTheme(
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val themeMode = rememberThemeMode()
    val useDark = darkTheme ?: when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) MixologyDarkColorScheme else MixologyLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !useDark
                isAppearanceLightNavigationBars = !useDark
            }
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MixologyTypography,
        content = content,
    )
}
