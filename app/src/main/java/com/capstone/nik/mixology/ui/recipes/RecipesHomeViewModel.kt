package com.capstone.nik.mixology.ui.recipes

import android.content.Context
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.capstone.nik.mixology.Network.NetworkMonitor
import com.capstone.nik.mixology.Network.connectionMessage
import com.capstone.nik.mixology.Network.serverDetail
import com.capstone.nik.mixology.data.DrinkFilter
import com.capstone.nik.mixology.repository.DrinkRepository
import com.capstone.nik.mixology.repository.RecipeRepository
import com.capstone.nik.mixology.ui.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecipesHomeViewModel @Inject constructor(
    private val recipes: RecipeRepository,
    private val drinks: DrinkRepository,
    private val networkMonitor: NetworkMonitor,
    @ApplicationContext private val context: Context,
) : MviViewModel<RecipesHomeIntent, RecipesHomeUiState, RecipesHomeEffect>(RecipesHomeUiState()) {

    init {
        viewModelScope.launch {
            recipes.recipes.collect { list -> setState { copy(mine = list) } }
        }
        viewModelScope.launch {
            drinks.observeDrinks(DrinkFilter.SAVED).collect { list -> setState { copy(saved = list) } }
        }
        viewModelScope.launch {
            drinks.observeBarRecommendations().collect { recs -> setState { copy(bar = recs) } }
        }
        viewModelScope.launch {
            networkMonitor.retries.collect { load(retry = true) }
        }
        load()
    }

    override fun onIntent(intent: RecipesHomeIntent) {
        when (intent) {
            RecipesHomeIntent.Retry -> load(retry = true)
            RecipesHomeIntent.Refresh -> load(retry = true, fromUser = true)
            is RecipesHomeIntent.OpenDrink -> sendEffect(RecipesHomeEffect.OpenDrink(intent.drink))
            RecipesHomeIntent.AddRecipe -> sendEffect(RecipesHomeEffect.OpenEditor)
            RecipesHomeIntent.ImportRecipe -> sendEffect(RecipesHomeEffect.OpenImport)
            RecipesHomeIntent.SeeAllRecipes -> sendEffect(RecipesHomeEffect.OpenMyRecipes)
            RecipesHomeIntent.SeeAllSaved -> sendEffect(RecipesHomeEffect.OpenSaved)
        }
    }

    /**
     * [retry]: after a failure, a reconnect or a pull, so the saved list is asked for even if it
     * just was. [fromUser]: a pull to refresh, which shows its own indicator until both are back.
     */
    private fun load(retry: Boolean = false, fromUser: Boolean = false) {
        if (currentState.loading) return
        setState { copy(loading = true, refreshing = fromUser, error = null) }
        viewModelScope.launch { syncBar() }
        viewModelScope.launch {
            // My recipes and the saved list don't depend on each other, so they load side by side.
            val failure = coroutineScope {
                val mine = async { attempt { recipes.load() } }
                val saved = async { attempt { drinks.syncSaved(force = retry) } }
                mine.await() ?: saved.await()
            }
            val message = failure?.let { networkMonitor.connectionMessage(context, it) ?: it.serverDetail() }
            setState { copy(loading = false, refreshing = false, loaded = true, error = message) }
        }
    }

    /** Runs [block], returning what it threw instead of throwing it; cancellation still cancels. */
    private suspend fun attempt(block: suspend () -> Unit): Exception? =
        try {
            block()
            null
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            error
        }

    /** The hero carousel is a bonus: a failed My Bar pull leaves the rest of the screen alone. */
    private suspend fun syncBar() {
        try {
            drinks.syncBar()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Failed to sync My Bar", error)
        }
    }

    private companion object {
        const val TAG = "RecipesHome"
    }
}
