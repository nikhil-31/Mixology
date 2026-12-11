package com.capstone.nik.mixology.ui.shopping

import com.capstone.nik.mixology.data.ShoppingItemEntity
import com.capstone.nik.mixology.data.ShoppingSection

data class ShoppingUiState(
    val sections: List<ShoppingSection> = emptyList(),
    /** Show one row per ingredient, merged across drinks, instead of grouping by drink. */
    val byIngredient: Boolean = false,
    val refreshing: Boolean = false,
    /** Normalised names of the ingredients in My Bar. */
    val bar: Set<String> = emptySet(),
    /** The Done shopping review sheet, while it's open. */
    val review: ReviewUi? = null,
    /** Catalog ingredient categories by normalised name, for grouping By ingredient into aisles. */
    val terms: Map<String, String> = emptyMap(),
    /** The list has been read from the device, so an empty one really is empty. */
    val loaded: Boolean = true,
) {
    // Derived once per state instance, on first use. The screen reads these on every pass, and
    // they sit outside the constructor so equals and copy still go by the fields above.
    val items: List<ShoppingItemEntity> by lazy(LazyThreadSafetyMode.NONE) { sections.flatMap { it.items } }
    val total: Int get() = items.size
    val checkedCount: Int by lazy(LazyThreadSafetyMode.NONE) { items.count { it.checked } }
    val combined: List<CombinedShoppingItem> by lazy(LazyThreadSafetyMode.NONE) { combineByIngredient(sections) }
    /** Ids of unchecked items My Bar already has. */
    val owned: Set<Long> by lazy(LazyThreadSafetyMode.NONE) { ownedOpen(sections, bar) }
    /** By drink: the sections still to buy from, and the checked items for the bottom card. */
    val byDrink: DrinkSplit by lazy(LazyThreadSafetyMode.NONE) { splitByDrink(sections) }
    /** By ingredient: the aisles still to buy from, and the checked rows for the bottom card. */
    val byAisle: AisleSplit by lazy(LazyThreadSafetyMode.NONE) { splitByAisle(combined, terms) }
}

data class ReviewUi(
    val rows: List<ReviewRow>,
    /** Keys of the rows to add to My Bar. */
    val selected: Set<String>,
) {
    val toAdd: List<ReviewRow> get() = rows.filter { !it.inBar && it.key in selected }
    val canConfirm: Boolean get() = toAdd.isNotEmpty()
}

sealed interface ShoppingIntent {
    data class Toggle(val item: ShoppingItemEntity) : ShoppingIntent
    data class Remove(val item: ShoppingItemEntity) : ShoppingIntent
    data object ClearChecked : ShoppingIntent
    data class SetByIngredient(val byIngredient: Boolean) : ShoppingIntent
    /** Removes every item added from this drink. */
    data class RemoveDrink(val drinkId: String) : ShoppingIntent
    /** Checks (or unchecks) every item behind a merged row. */
    data class ToggleCombined(val row: CombinedShoppingItem) : ShoppingIntent
    data class RemoveCombined(val row: CombinedShoppingItem) : ShoppingIntent
    /** Puts back what the last remove or clear took off the list. */
    data object Undo : ShoppingIntent
    data object Refresh : ShoppingIntent
    /** Opens the review of what was checked, to move it into My Bar. */
    data object OpenReview : ShoppingIntent
    data object DismissReview : ShoppingIntent
    data class ToggleReviewRow(val key: String) : ShoppingIntent
    /** Records the trip, adds the selected ingredients to My Bar and clears the checked items. */
    data object ConfirmReview : ShoppingIntent
    /** Not now: records the trip and clears the checked items, adding nothing to My Bar. */
    data object SkipReview : ShoppingIntent
    /** Adds something typed in, under no drink ("Other"). */
    data class AddItem(val name: String) : ShoppingIntent
    /** Takes the unchecked items My Bar already has off the list, with Undo. */
    data object RemoveOwned : ShoppingIntent
    /** Checks every item still to buy for one drink. */
    data class CheckDrink(val drinkId: String) : ShoppingIntent
}

sealed interface ShoppingEffect {
    /** [messageRes] is a plurals resource taking [count], or a plain string when [count] is null. */
    data class ShowUndo(val messageRes: Int, val count: Int?) : ShoppingEffect
    /** A plain message with no action. */
    data class ShowMessage(val messageRes: Int) : ShoppingEffect
}
