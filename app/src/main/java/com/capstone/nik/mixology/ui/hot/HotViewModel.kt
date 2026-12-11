package com.capstone.nik.mixology.ui.hot

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.capstone.nik.mixology.recordCrash
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkFilter
import com.capstone.nik.mixology.Network.NetworkMonitor
import com.capstone.nik.mixology.Network.connectionError
import com.capstone.nik.mixology.repository.DrinkRepository
import com.capstone.nik.mixology.repository.FilterKind
import com.capstone.nik.mixology.ui.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HotViewModel @Inject constructor(
    private val repository: DrinkRepository,
    private val networkMonitor: NetworkMonitor,
) : MviViewModel<HotIntent, HotUiState, HotEffect>(HotUiState()) {

    private var observeJob: Job? = null

    init {
        onIntent(HotIntent.Load)
        viewModelScope.launch {
            networkMonitor.retries.collect { refreshRemote() }
        }
    }

    override fun onIntent(intent: HotIntent) {
        when (intent) {
            HotIntent.Load -> load()
            is HotIntent.ToggleSaved -> toggleSaved(intent.item)
            is HotIntent.OpenDrink -> sendEffect(HotEffect.OpenDrink(intent.drink))
            is HotIntent.SeeAll -> sendEffect(HotEffect.OpenFilter(intent.filter))
            HotIntent.Refresh -> refresh()
            HotIntent.Retry -> {
                setState { copy(error = null) }
                networkMonitor.retry()
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun load() {
        if (observeJob == null) {
            observeJob = viewModelScope.launch {
                val categoryRows = repository.observeCatalog(FilterKind.DRINK_TYPE)
                    .map { terms -> filtersForCatalog(terms) }
                    .flatMapLatest { filters ->
                        fetchFilters(filters)
                        combine(
                            filters.map { filter ->
                                repository.observeDrinks(filter).map { drinks ->
                                    HotCategory(filter, drinks)
                                }
                            },
                        ) { rows -> rows.toList() }
                    }
                combine(
                    repository.observeRecentlyViewed(),
                    categoryRows,
                ) { recent, categories ->
                    buildList {
                        if (recent.isNotEmpty()) {
                            add(HotCategory(DrinkFilter.RECENTLY_VIEWED, recent))
                        }
                        addAll(categories)
                    }
                }.collect { categories ->
                    setState { copy(loading = false, categories = categories) }
                }
            }
        }
        refreshRemote()
    }

    private fun refresh() {
        if (currentState.refreshing) return
        setState { copy(refreshing = true) }
        viewModelScope.launch {
            try {
                refreshRemote(force = true).joinAll()
            } finally {
                setState { copy(refreshing = false) }
            }
        }
    }

    /** [force]: a pull to refresh, which asks for the catalog even when the stored one is recent. */
    private fun refreshRemote(force: Boolean = false): List<Job> {
        val catalog = viewModelScope.launch {
            try {
                repository.refreshCatalogs(force = force)
                setState { copy(error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to refresh catalogs", e)
                recordCrash(e)
                onFailure(e)
            }
        }
        val filters = currentState.categories
            .map { it.filter }
            .filter { it.kind == FilterKind.DRINK_TYPE }
            .ifEmpty { fallbackFilters }
        return listOf(catalog) + fetchFilters(filters)
    }

    private fun fetchFilters(filters: List<DrinkFilter>): List<Job> =
        filters.map { filter ->
            viewModelScope.launch {
                try {
                    repository.fetchAndCache(filter)
                    setState { copy(error = null) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to refresh ${filter.name}", e)
                    recordCrash(e)
                    onFailure(e)
                }
            }
        }

    /** Keeps a connection error a sibling request already reported. */
    private fun onFailure(error: Exception) {
        val connection = networkMonitor.connectionError(error) ?: return
        setState { copy(error = connection) }
    }

    private fun toggleSaved(item: Drink) {
        viewModelScope.launch {
            if (item.saved) {
                repository.unsave(item.id)
            } else {
                repository.save(item)
            }
        }
    }

    companion object {
        private const val TAG = "HotViewModel"

        internal val fallbackFilters = listOf(DrinkFilter.COCKTAIL, DrinkFilter.ORDINARY_DRINK)

        internal fun filtersForCatalog(terms: List<String>): List<DrinkFilter> {
            if (terms.isEmpty()) return fallbackFilters
            return terms.map { DrinkFilter.dynamic(FilterKind.DRINK_TYPE, it) }
        }
    }
}
