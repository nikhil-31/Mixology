package com.capstone.nik.mixology.ui.grid

import com.capstone.nik.mixology.Network.ConnectionError
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkFilter

data class DrinkGridUiState(
    val filter: DrinkFilter = DrinkFilter.ALCOHOLIC,
    val drinks: List<Drink> = emptyList(),
    val listView: Boolean = false,
    val query: String = "",
    /** The filter's drinks are being fetched; only shown while there are none to show yet. */
    val loading: Boolean = false,
    /** The fetch got no answer and nothing is cached. */
    val connectionError: ConnectionError? = null,
    /** The fetch failed some other way and nothing is cached. */
    val failed: Boolean = false,
    /** A pull to refresh is waiting on the server. */
    val refreshing: Boolean = false,
) {
    val showEmpty: Boolean get() = filter.showEmptySaved && drinks.isEmpty()
}

/** Saved syncs with the server; a catalog filter fetches its drinks. Others are only local. */
internal val DrinkFilter.canRefresh: Boolean get() = showEmptySaved || (kind != null && query != null)

internal fun filterSavedDrinks(drinks: List<Drink>, query: String): List<Drink> {
    val needle = query.trim()
    if (needle.isEmpty()) return drinks
    return drinks.filter { it.name.contains(needle, ignoreCase = true) }
}

sealed interface DrinkGridIntent {
    data class Bind(val filter: DrinkFilter) : DrinkGridIntent
    data class ToggleSaved(val item: Drink) : DrinkGridIntent
    data class OpenDrink(val drink: Drink) : DrinkGridIntent
    data object ToggleListView : DrinkGridIntent
    data class QueryChanged(val query: String) : DrinkGridIntent
    /** Fetch the filter's drinks again after a failure. */
    data object Retry : DrinkGridIntent
    /** Pull to refresh: Saved syncs with the server, a catalog filter fetches again. */
    data object Refresh : DrinkGridIntent
    /** A swipe took [drink] out of Saved; the snackbar offers it back. */
    data class SwipeUnsave(val drink: Drink) : DrinkGridIntent
    /** The snackbar's Undo after [SwipeUnsave]: saves [drink] again. */
    data class UndoUnsave(val drink: Drink) : DrinkGridIntent
}

sealed interface DrinkGridEffect {
    data class ShowMessage(val text: String) : DrinkGridEffect
    data class ShowMessageRes(val resId: Int) : DrinkGridEffect
    data class OpenDrink(val drink: Drink) : DrinkGridEffect
    /** [drink] was swiped out of Saved: show a snackbar with Undo. */
    data class Unsaved(val drink: Drink) : DrinkGridEffect
}
