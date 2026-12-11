package com.capstone.nik.mixology.ui.grid

import android.content.Context
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.recordCrash
import com.capstone.nik.mixology.analytics.AnalyticsTracker
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkFilter
import com.capstone.nik.mixology.repository.DrinkRepository
import com.capstone.nik.mixology.Network.NetworkMonitor
import com.capstone.nik.mixology.Network.connectionError
import com.capstone.nik.mixology.Network.errorMessageRes
import com.capstone.nik.mixology.ui.components.DrinkViewPreferences
import com.capstone.nik.mixology.ui.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DrinkGridViewModel @Inject constructor(
    private val repository: DrinkRepository,
    private val networkMonitor: NetworkMonitor,
    @ApplicationContext private val context: Context,
    private val analytics: AnalyticsTracker = AnalyticsTracker.forTests(),
) : MviViewModel<DrinkGridIntent, DrinkGridUiState, DrinkGridEffect>(DrinkGridUiState()) {

    private var observeJob: Job? = null
    private var refreshJob: Job? = null

    init {
        setState { copy(listView = DrinkViewPreferences.listView(context)) }
        viewModelScope.launch {
            networkMonitor.retries.collect {
                refresh(currentState.filter)
            }
        }
    }

    override fun onIntent(intent: DrinkGridIntent) {
        when (intent) {
            is DrinkGridIntent.Bind -> bind(intent.filter)
            is DrinkGridIntent.ToggleSaved -> toggleSaved(intent.item)
            is DrinkGridIntent.OpenDrink -> sendEffect(DrinkGridEffect.OpenDrink(intent.drink))
            DrinkGridIntent.ToggleListView -> toggleListView()
            is DrinkGridIntent.QueryChanged -> setState { copy(query = intent.query) }
            DrinkGridIntent.Retry -> refresh(currentState.filter)
            DrinkGridIntent.Refresh -> pullToRefresh()
            is DrinkGridIntent.SwipeUnsave -> swipeUnsave(intent.drink)
            is DrinkGridIntent.UndoUnsave -> undoUnsave(intent.drink)
        }
    }

    private fun bind(filter: DrinkFilter) {
        if (currentState.filter != filter || observeJob == null) {
            setState { copy(filter = filter, query = "", drinks = emptyList(), connectionError = null, failed = false) }
            observeJob?.cancel()
            observeJob = viewModelScope.launch {
                repository.observeDrinks(filter).collect { items ->
                    setState { copy(drinks = items) }
                }
            }
        }
        refresh(filter)
    }

    private fun toggleSaved(item: Drink) {
        viewModelScope.launch {
            if (item.saved) {
                repository.unsave(item.id)
                analytics.logSaveDrink(item.id, item.name, saved = false)
            } else {
                repository.save(item)
                analytics.logSaveDrink(item.id, item.name, saved = true)
            }
        }
    }

    private fun swipeUnsave(drink: Drink) {
        if (!drink.saved) return
        viewModelScope.launch {
            repository.unsave(drink.id)
            analytics.logSaveDrink(drink.id, drink.name, saved = false)
            sendEffect(DrinkGridEffect.Unsaved(drink))
        }
    }

    private fun undoUnsave(drink: Drink) {
        viewModelScope.launch {
            repository.save(drink.copy(saved = true))
            analytics.logSaveDrink(drink.id, drink.name, saved = true)
        }
    }

    private fun pullToRefresh() {
        val filter = currentState.filter
        if (!filter.canRefresh || currentState.refreshing) return
        setState { copy(refreshing = true) }
        viewModelScope.launch {
            try {
                if (filter.showEmptySaved) {
                    syncSaved()
                } else {
                    refresh(filter)?.join()
                }
            } finally {
                setState { copy(refreshing = false) }
            }
        }
    }

    private suspend fun syncSaved() {
        try {
            repository.syncSaved(force = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync saved drinks", e)
            if (networkMonitor.connectionError(e) == null) recordCrash(e, "Failed to sync saved drinks")
            sendEffect(DrinkGridEffect.ShowMessageRes(networkMonitor.errorMessageRes(e, R.string.network_error)))
        }
    }

    private fun toggleListView() {
        val listView = !currentState.listView
        DrinkViewPreferences.setListView(context, listView)
        setState { copy(listView = listView) }
    }

    private fun refresh(filter: DrinkFilter): Job? {
        if (filter.kind == null || filter.query == null) return null
        refreshJob?.cancel()
        setState { copy(loading = true, connectionError = null, failed = false) }
        val job = viewModelScope.launch {
            try {
                repository.fetchAndCache(filter)
                setState { copy(loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to refresh ${filter.name}", e)
                recordCrash(e, "Failed to refresh ${filter.name}")
                if (currentState.drinks.isEmpty()) {
                    // Nothing cached to look at: the screen says so itself, with Retry.
                    val connection = networkMonitor.connectionError(e)
                    setState { copy(loading = false, connectionError = connection, failed = connection == null) }
                } else {
                    setState { copy(loading = false) }
                    sendEffect(DrinkGridEffect.ShowMessageRes(networkMonitor.errorMessageRes(e, R.string.network_error)))
                }
            }
        }
        refreshJob = job
        return job
    }

    companion object {
        private const val TAG = "DrinkGridViewModel"
    }
}
