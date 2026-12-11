package com.capstone.nik.mixology.ui.hot

import com.capstone.nik.mixology.Network.ConnectionError
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkFilter

data class HotCategory(
    val filter: DrinkFilter,
    val drinks: List<Drink>,
)

data class HotUiState(
    val loading: Boolean = true,
    val categories: List<HotCategory> = emptyList(),
    /** The last refresh got no answer; shown in full only while there's nothing cached. */
    val error: ConnectionError? = null,
    /** A pull to refresh is waiting on the server. */
    val refreshing: Boolean = false,
) {
    val visibleCategories: List<HotCategory> get() = categories.filter { it.drinks.isNotEmpty() }
}

internal fun featuredDrink(categories: List<HotCategory>): Drink? {
    categories.firstOrNull { it.filter == DrinkFilter.RECENTLY_VIEWED }?.drinks?.firstOrNull()?.let { return it }
    return categories.firstOrNull { it.drinks.isNotEmpty() }?.drinks?.firstOrNull()
}

/** What Discover lays out from its categories: the hero, and the rails under it. */
internal data class HotLayout(
    val categories: List<HotCategory>,
    val featured: Drink?,
    /** The hero is the latest recently viewed drink. */
    val fromRecent: Boolean,
    val rails: List<HotCategory>,
)

internal fun hotLayout(categories: List<HotCategory>): HotLayout {
    val featured = featuredDrink(categories)
    val recent = categories.firstOrNull { it.filter == DrinkFilter.RECENTLY_VIEWED }
    val fromRecent = featured != null && recent?.drinks?.firstOrNull()?.id == featured.id
    // The hero already shows the latest recent drink, so the rail skips it.
    val rails = categories.mapNotNull { category ->
        if (category.filter == DrinkFilter.RECENTLY_VIEWED && fromRecent) {
            category.copy(drinks = category.drinks.drop(1)).takeIf { it.drinks.isNotEmpty() }
        } else {
            category
        }
    }
    return HotLayout(categories, featured, fromRecent, rails)
}

sealed interface HotIntent {
    data object Load : HotIntent
    data class ToggleSaved(val item: Drink) : HotIntent
    data class OpenDrink(val drink: Drink) : HotIntent
    data class SeeAll(val filter: DrinkFilter) : HotIntent
    /** Pull to refresh: asks the server again for this screen's catalog and rails. */
    data object Refresh : HotIntent
    /** Retries every screen waiting on the server, this one included. */
    data object Retry : HotIntent
}

sealed interface HotEffect {
    data class ShowMessageRes(val resId: Int) : HotEffect
    data class OpenDrink(val drink: Drink) : HotEffect
    data class OpenFilter(val filter: DrinkFilter) : HotEffect
}
