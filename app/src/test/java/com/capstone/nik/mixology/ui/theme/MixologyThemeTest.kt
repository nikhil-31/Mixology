package com.capstone.nik.mixology.ui.theme

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34])
class MixologyThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lightTheme_usesLightPalette() {
        var background = Color.Unspecified
        var onSurface = Color.Unspecified
        composeRule.setContent {
            MixologyTheme(darkTheme = false) {
                background = MaterialTheme.colorScheme.background
                onSurface = MaterialTheme.colorScheme.onSurface
            }
        }
        assertEquals(MixologyGray, background)
        assertEquals(MixologyText, onSurface)
    }

    @Test
    fun darkTheme_usesDarkPalette() {
        var background = Color.Unspecified
        var onSurface = Color.Unspecified
        var primary = Color.Unspecified
        var secondary = Color.Unspecified
        composeRule.setContent {
            MixologyTheme(darkTheme = true) {
                background = MaterialTheme.colorScheme.background
                onSurface = MaterialTheme.colorScheme.onSurface
                primary = MaterialTheme.colorScheme.primary
                secondary = MaterialTheme.colorScheme.secondary
            }
        }
        assertEquals(MixologyDarkBackground, background)
        assertEquals(MixologyOnDark, onSurface)
        assertEquals(MixologyDarkPrimary, primary)
        assertEquals(MixologyDarkSecondary, secondary)
    }

    private fun schemeFor(dark: Boolean): ColorScheme {
        var scheme: ColorScheme? = null
        composeRule.setContent {
            MixologyTheme(darkTheme = dark) {
                scheme = MaterialTheme.colorScheme
            }
        }
        composeRule.waitForIdle()
        return scheme!!
    }

    private fun ColorScheme.containerRoles() = listOf(
        surfaceContainerLowest,
        surfaceContainerLow,
        surfaceContainer,
        surfaceContainerHigh,
        surfaceContainerHighest,
        outlineVariant,
        surfaceDim,
        surfaceBright,
    )

    @Test
    fun lightTheme_setsEveryContainerRole_andAVisibleSurfaceVariant() {
        val scheme = schemeFor(dark = false)
        // Neutral greys, none left at Material's lilac baseline.
        scheme.containerRoles().forEach { color ->
            assertTrue("$color", color.red == color.green && color.green == color.blue)
        }
        assertNotEquals(lightColorScheme().surfaceContainer, scheme.surfaceContainer)
        assertNotEquals(scheme.background, scheme.surfaceVariant)
        assertNotEquals(scheme.surface, scheme.surfaceVariant)
        assertContainersDarkenInOrder(scheme, lighterFirst = true)
    }

    @Test
    fun darkTheme_setsEveryContainerRole() {
        val scheme = schemeFor(dark = true)
        scheme.containerRoles().zip(darkColorScheme().containerRoles()).forEach { (ours, baseline) ->
            assertNotEquals(baseline, ours)
        }
        assertEquals(MixologyDarkSurfaceContainer, scheme.surfaceContainer)
        assertContainersDarkenInOrder(scheme, lighterFirst = false)
    }

    /** Lowest to highest: darker each step in light mode, lighter each step in dark mode. */
    private fun assertContainersDarkenInOrder(scheme: ColorScheme, lighterFirst: Boolean) {
        val steps = listOf(
            scheme.surfaceContainerLowest,
            scheme.surfaceContainerLow,
            scheme.surfaceContainer,
            scheme.surfaceContainerHigh,
            scheme.surfaceContainerHighest,
        ).map { it.luminance() }
        steps.zipWithNext().forEach { (a, b) ->
            assertTrue("$steps", if (lighterFirst) a > b else a < b)
        }
    }
}
