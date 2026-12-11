package com.capstone.nik.mixology.ui.components

import android.app.Application
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createComposeRule
import com.capstone.nik.mixology.ui.theme.MixologyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34])
class SkeletonTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gridSkeleton_readsAsLoading() {
        composeRule.setContent {
            MixologyTheme(darkTheme = false) { DrinkGridSkeleton() }
        }
        composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
    }

    @Test
    fun listSkeleton_readsAsLoading() {
        composeRule.setContent {
            MixologyTheme(darkTheme = false) { DrinkListSkeleton(count = 3) }
        }
        composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
    }
}
