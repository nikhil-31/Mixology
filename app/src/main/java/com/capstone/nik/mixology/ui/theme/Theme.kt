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
    primary = MixologyLightPrimary,
    onPrimary = Color.White,
    primaryContainer = MixologyGray,
    onPrimaryContainer = MixologyText,
    secondary = MixologyNavy,
    onSecondary = Color.White,
    secondaryContainer = MixologyLightSecondaryContainer,
    onSecondaryContainer = MixologyLightOnSecondaryContainer,
    tertiary = MixologyLightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = MixologyLightTertiaryContainer,
    onTertiaryContainer = MixologyLightOnTertiaryContainer,
    background = MixologyGray,
    onBackground = MixologyText,
    surface = Color.White,
    onSurface = MixologyText,
    surfaceVariant = MixologyLightSurfaceVariant,
    onSurfaceVariant = MixologyTextMuted,
    surfaceTint = MixologyLightPrimary,
    inverseSurface = MixologyLightInverseSurface,
    inverseOnSurface = MixologyOnDark,
    inversePrimary = MixologyDarkPrimary,
    surfaceBright = Color.White,
    surfaceDim = MixologyLightSurfaceDim,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = MixologyLightSurfaceContainerLow,
    surfaceContainer = MixologyLightSurfaceContainer,
    surfaceContainerHigh = MixologyLightSurfaceContainerHigh,
    surfaceContainerHighest = MixologyLightSurfaceContainerHighest,
    outline = MixologyLightOutline,
    outlineVariant = MixologyLightOutlineVariant,
    error = MixologyLightPrimary,
    onError = Color.White,
    errorContainer = MixologyLightErrorContainer,
    onErrorContainer = MixologyLightOnErrorContainer,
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
    tertiary = MixologyDarkTertiary,
    onTertiary = MixologyDarkOnTertiary,
    tertiaryContainer = MixologyDarkTertiaryContainer,
    onTertiaryContainer = MixologyDarkOnTertiaryContainer,
    background = MixologyDarkBackground,
    onBackground = MixologyOnDark,
    surface = MixologyDarkSurface,
    onSurface = MixologyOnDark,
    surfaceVariant = MixologyDarkSurfaceVariant,
    onSurfaceVariant = MixologyOnDarkVariant,
    surfaceTint = MixologyDarkPrimary,
    inverseSurface = MixologyOnDark,
    inverseOnSurface = MixologyLightInverseSurface,
    inversePrimary = MixologyLightPrimary,
    surfaceBright = MixologyDarkSurfaceBright,
    surfaceDim = MixologyDarkBackground,
    surfaceContainerLowest = MixologyDarkSurfaceContainerLowest,
    surfaceContainerLow = MixologyDarkSurface,
    surfaceContainer = MixologyDarkSurfaceContainer,
    surfaceContainerHigh = MixologyDarkSurfaceContainerHigh,
    surfaceContainerHighest = MixologyDarkSurfaceContainerHighest,
    outline = MixologyDarkOutline,
    outlineVariant = MixologyDarkOutlineVariant,
    error = MixologyDarkPrimary,
    onError = MixologyDarkOnPrimary,
    errorContainer = MixologyDarkPrimaryContainer,
    onErrorContainer = MixologyDarkOnPrimaryContainer,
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
        shapes = MixologyShapes,
        content = content,
    )
}
