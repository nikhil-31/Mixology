package com.capstone.nik.mixology.ui.search

import android.content.Context
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.capstone.nik.mixology.Network.NetworkMonitor
import com.capstone.nik.mixology.Network.connectionError
import com.capstone.nik.mixology.Network.errorMessageRes
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.recordCrash
import com.capstone.nik.mixology.analytics.AnalyticsTracker
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkFilter
import com.capstone.nik.mixology.repository.DrinkRepository
import com.capstone.nik.mixology.repository.FilterKind
import com.capstone.nik.mixology.repository.RecipeRepository
import com.capstone.nik.mixology.runCatchingCancellable
import com.capstone.nik.mixology.ui.components.DrinkViewPreferences
import com.capstone.nik.mixology.ui.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: DrinkRepository,
    @ApplicationContext private val context: Context,
    private val analytics: AnalyticsTracker = AnalyticsTracker.forTests(),
    private val recipes: RecipeRepository = RecipeRepository.None,
    private val networkMonitor: NetworkMonitor = NetworkMonitor.forTests(),
) : MviViewModel<SearchIntent, SearchUiState, SearchEffect>(SearchUiState()) {

    private val drinks = MutableStateFlow<List<Drink>>(emptyList())
    private val loading = MutableStateFlow(false)
    private val errorRes = MutableStateFlow<Int?>(null)
    private val queried = MutableStateFlow(false)
    private val query = MutableStateFlow("")
    private val mode = MutableStateFlow(SearchMode.NAME)
    private val listView = MutableStateFlow(DrinkViewPreferences.listView(context))
    private var catalogKind: FilterKind? = null
    /** The term [catalogKind] was opened with. */
    private var catalogTerm: String? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            try {
                repository.refreshCatalogs()
            } catch (e: CancellationException) {
                // Leaving Search isn't a failure to report.
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to refresh catalogs", e)
                recordCrash(e)
            }
        }
        viewModelScope.launch {
            // Brings in My recipes so they can match; search works without them.
            runCatchingCancellable { recipes.load() }
        }
        viewModelScope.launch {
            combine(
                combine(
                    drinks,
                    repository.observeSavedIds(),
                    combine(loading, errorRes) { isLoading, error -> isLoading to error },
                    queried,
                    query,
                ) { drinkList, savedIds, (isLoading, error), hasQueried, currentQuery ->
                    SearchUiState(
                        query = currentQuery,
                        loading = isLoading,
                        results = drinkList.map { it.copy(saved = it.id in savedIds) },
                        empty = hasQueried && !isLoading && error == null && drinkList.isEmpty(),
                        errorRes = error,
                    )
                },
                mode,
                listView,
                repository.observeCatalog(FilterKind.INGREDIENT),
                recipes.recipes,
            ) { ui, currentMode, isList, ingredients, myRecipes ->
                val suggestions = if (
                    currentMode == SearchMode.INGREDIENT &&
                    !ui.loading &&
                    ui.results.isEmpty()
                ) {
                    filterIngredientSuggestions(ingredients, ui.query)
                } else {
                    emptyList()
                }
                val matchingRecipes = filterMyRecipes(myRecipes, ui.query, currentMode)
                ui.copy(
                    mode = currentMode,
                    listView = isList,
                    empty = ui.empty && suggestions.isEmpty() && matchingRecipes.isEmpty(),
                    suggestions = suggestions,
                    myRecipes = matchingRecipes,
                )
            }.collect { newState -> setState { newState } }
        }
    }

    override fun onIntent(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.Search -> {
                if (intent.mode != null && mode.value != intent.mode) {
                    searchJob?.cancel()
                    mode.value = intent.mode
                }
                // A catalog term ("Highball glass") stays a glass, category or alcohol
                // filter through Retry and the keyboard's Search key; it only becomes
                // a plain search once the text is changed.
                val term = normalize(intent.query)
                if (intent.filterKind != null) {
                    catalogKind = intent.filterKind
                    catalogTerm = term
                } else if (term != catalogTerm) {
                    catalogKind = null
                    catalogTerm = null
                }
                search(
                    intent.query,
                    immediate = catalogKind != null || intent.commit,
                )
            }
            is SearchIntent.SetMode -> setMode(intent.mode)
            is SearchIntent.SelectSuggestion -> selectSuggestion(intent.ingredient)
            is SearchIntent.ToggleSaved -> toggleSaved(intent.drink)
            is SearchIntent.OpenDrink -> sendEffect(SearchEffect.OpenDrink(intent.drink))
            SearchIntent.ToggleListView -> toggleListView()
            SearchIntent.Back -> sendEffect(SearchEffect.NavigateBack)
        }
    }

    private fun selectSuggestion(ingredient: String) {
        searchJob?.cancel()
        if (mode.value != SearchMode.INGREDIENT) {
            mode.value = SearchMode.INGREDIENT
        }
        catalogKind = null
        catalogTerm = null
        search(ingredient, immediate = true)
    }

    private fun setMode(next: SearchMode) {
        if (mode.value == next) return
        searchJob?.cancel()
        mode.value = next
        catalogKind = null
        catalogTerm = null
        search(query.value)
    }

    private fun search(rawQuery: String, immediate: Boolean = false) {
        val adjusted = normalize(rawQuery)
        searchJob?.cancel()
        query.value = adjusted
        // The last results stay up until the new ones arrive, so typing doesn't blank the screen.
        searchText(adjusted, immediate)
    }

    private fun normalize(rawQuery: String): String = rawQuery.replace("%20", " ").trim()

    private fun searchText(adjusted: String, immediate: Boolean) {
        if (adjusted.length < SEARCH_MIN_CHARS) {
            queried.value = false
            drinks.value = emptyList()
            loading.value = false
            return
        }
        if (mode.value == SearchMode.INGREDIENT && !immediate) {
            queried.value = false
            drinks.value = emptyList()
            loading.value = false
            return
        }
        queried.value = true
        loading.value = true
        errorRes.value = null
        searchJob = viewModelScope.launch {
            if (!immediate) {
                delay(SEARCH_DEBOUNCE_MS)
            }
            try {
                val kind = catalogKind
                drinks.value = when {
                    kind != null -> repository.fetchAndCache(DrinkFilter.dynamic(kind, adjusted))
                    mode.value == SearchMode.INGREDIENT -> repository.searchByIngredient(adjusted)
                    else -> repository.search(adjusted)
                }
                analytics.logSearch(adjusted, mode.value.name, drinks.value.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Search failed", e)
                if (networkMonitor.connectionError(e) == null) recordCrash(e)
                drinks.value = emptyList()
                errorRes.value = networkMonitor.errorMessageRes(e, R.string.network_error)
            } finally {
                if (isActive) {
                    loading.value = false
                }
            }
        }
    }

    private fun toggleListView() {
        val next = !listView.value
        DrinkViewPreferences.setListView(context, next)
        listView.value = next
    }

    private fun toggleSaved(drink: Drink) {
        viewModelScope.launch {
            if (drink.saved) {
                repository.unsave(drink.id)
                analytics.logSaveDrink(drink.id, drink.name, saved = false)
            } else {
                repository.save(drink)
                analytics.logSaveDrink(drink.id, drink.name, saved = true)
            }
        }
    }

    companion object {
        private const val TAG = "SearchViewModel"
        private const val SEARCH_DEBOUNCE_MS = 250L
    }
}
