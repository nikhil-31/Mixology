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

    /** Names of the filters whose drinks are on their way, so the same row isn't asked for twice at once. */
    private val fetching = mutableSetOf<String>()

    init {
        onIntent(HotIntent.Load)
        viewModelScope.launch {
            // Retry, or the server answering again: every row is asked for anew.
            networkMonitor.retries.collect { refreshRemote(refetch = true) }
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
                        // The rows the catalog adds; the ones already here or on their way are left alone.
                        fetchFilters(filters, refetch = false)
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
        refreshRemote(refetch = false)
    }

    /** A pull to refresh: the catalog and every row are asked for anew, under the pull's indicator. */
    private fun refresh() {
        if (currentState.refreshing) return
        setState { copy(refreshing = true) }
        viewModelScope.launch {
            try {
                refreshRemote(refetch = true, force = true).joinAll()
            } finally {
                setState { copy(refreshing = false) }
            }
        }
    }

    /**
     * Loads the catalog and the rows' drinks; with [refetch], also the rows that already have
     * theirs. [force] asks for the catalog even when a recent load is kept.
     */
    private fun refreshRemote(refetch: Boolean, force: Boolean = false): List<Job> {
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
        return listOf(catalog) + fetchFilters(filters, refetch)
    }

    private fun fetchFilters(filters: List<DrinkFilter>, refetch: Boolean): List<Job> =
        filters.mapNotNull { filter ->
            if (!refetch && (filter.name in fetching || repository.hasFetched(filter))) return@mapNotNull null
            fetching += filter.name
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
                } finally {
                    fetching -= filter.name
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
