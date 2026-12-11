package com.capstone.nik.mixology.ui.recipes

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.capstone.nik.mixology.ui.theme.MixologyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class RecipeEditorScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aSaveStoppedByAnErrorPutsTheCursorInTheFirstFieldToFix() {
        val form = RecipeForm(name = "Sour", glass = "g".repeat(RecipeLimits.GLASS + 1))
        var state by mutableStateOf(RecipeEditorUiState(form = form))
        composeRule.setContent {
            MixologyTheme {
                RecipeEditorScreen(state = state, onIntent = {})
            }
        }
        composeRule.onNodeWithTag("recipe_glass").assertIsNotFocused()

        state = state.copy(errors = validateRecipe(form), invalidSaves = 1)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("recipe_glass").assertIsFocused()
        composeRule.onNodeWithTag("recipe_name").assertIsNotFocused()
    }

    @Test
    fun errorsAlreadyShowingDoNotTakeTheCursorOnFirstShow() {
        val form = RecipeForm()
        composeRule.setContent {
            MixologyTheme {
                RecipeEditorScreen(
                    state = RecipeEditorUiState(form = form, errors = validateRecipe(form), invalidSaves = 3),
                    onIntent = {},
                )
            }
        }

        composeRule.onNodeWithTag("recipe_name").assertIsNotFocused()
    }
}
