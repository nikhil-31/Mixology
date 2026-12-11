package com.capstone.nik.mixology.repository

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.capstone.nik.mixology.Network.CocktailService
import com.capstone.nik.mixology.Network.remoteModel.CatalogListResponse
import com.capstone.nik.mixology.Network.remoteModel.CocktailDbDrink
import com.capstone.nik.mixology.Network.remoteModel.CocktailDbResponse
import com.capstone.nik.mixology.data.BarDao
import com.capstone.nik.mixology.data.BarIngredientEntity
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkDao
import com.capstone.nik.mixology.data.DrinkFilter
import com.capstone.nik.mixology.data.MAX_BIND_VARS
import com.capstone.nik.mixology.data.ShoppingDao
import com.capstone.nik.mixology.data.ShoppingItemEntity
import com.capstone.nik.mixology.data.ShoppingSection
import com.capstone.nik.mixology.data.groupShoppingSections
import com.capstone.nik.mixology.data.toEntity
import com.capstone.nik.mixology.play.PlayReviewController
import com.capstone.nik.mixology.recordCrash
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

enum class FilterKind {
    ALCOHOL,
    GLASS,
    INGREDIENT,
    DRINK_TYPE,
}

@Singleton
class DrinkRepository @Inject constructor(
    private val dao: DrinkDao,
    private val shoppingDao: ShoppingDao,
    private val barDao: BarDao,
    private val service: CocktailService,
    @ApplicationContext private val context: Context,
    private val playReviews: PlayReviewController = PlayReviewController.disabled(),
    private val savedSync: SavedSync = SavedSync.None,
    private val shoppingSync: ShoppingSync = ShoppingSync.None,
    private val barSync: BarSync = BarSync.None,
) {

    /** Drinks by filter name, in the order the lists were last fetched. */
    private val remoteLists = MutableStateFlow<Map<String, List<Drink>>>(emptyMap())
    private val catalogTerms = MutableStateFlow<Map<FilterKind, List<String>>>(emptyMap())
    /** One [refreshCatalogs] at a time, so screens that open together share its answer. */
    private val catalogLock = Mutex()
    /** When [catalogTerms] was last loaded, by [clock]; null until it has been. Guarded by [catalogLock]. */
    private var catalogsLoadedAt: Long? = null
    /** The saved set the widgets were last told about; null until they have been told. */
    @Volatile
    private var widgetSaved: Set<String>? = null

    /** A clock that only goes forward, for telling how old the catalogs are. */
    @VisibleForTesting
    internal var clock: () -> Long = SystemClock::elapsedRealtime
    /** The ingredient catalog with categories and use counts; empty until [refreshBarTerms] works. */
    private val barTerms = MutableStateFlow<List<BarTerm>>(emptyList())
    /** Bumped to load the public bar recommendations again after a failure. */
    private val barRetries = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDrinks(filter: DrinkFilter): Flow<List<Drink>> {
        val drinksFlow = if (filter.showEmptySaved) {
            savedSync.savedIds.flatMapLatest { ids ->
                // Room emits again for any write to the table, not only to these rows.
                if (ids.isEmpty()) flowOf(emptyList()) else dao.observeByIds(ids.toList()).distinctUntilChanged()
            }.map { entities -> entities.map { it.toDrink(savedOverride = true) } }
        } else {
            // Another filter's list arriving isn't a change to this one.
            remoteLists.map { lists -> lists[filter.name].orEmpty() }.distinctUntilChanged()
        }
        return combine(drinksFlow, savedSync.savedIds, savedSync.notes) { drinks, saved, notes ->
            drinks.map { drink -> drink.copy(saved = drink.id in saved, notes = notes[drink.id].orEmpty()) }
        }
    }

    suspend fun fetchAndCache(filter: DrinkFilter): List<Drink> {
        val kind = filter.kind ?: return emptyList()
        val query = filter.query ?: return emptyList()
        val response = when (kind) {
            FilterKind.ALCOHOL -> service.getAlcoholFilter(query)
            FilterKind.GLASS -> service.getGlassFilter(query)
            FilterKind.INGREDIENT -> service.getIngredientFilter(query)
            FilterKind.DRINK_TYPE -> service.getDrinkTypeFilter(query)
        }
        val drinks = drinksFrom(response)
        remoteLists.update { current -> withList(current, filter.name, drinks) }
        return withSaved(drinks)
    }

    /** Whether [fetchAndCache] has already brought [filter]'s drinks in since the app started. */
    fun hasFetched(filter: DrinkFilter): Boolean = filter.name in remoteLists.value

    /**
     * [lists] with [drinks] under [name], newest last. Searching by ingredient adds a list
     * per term typed, so only the latest few of those are kept; the catalog's own filters all stay.
     */
    private fun withList(
        lists: Map<String, List<Drink>>,
        name: String,
        drinks: List<Drink>,
    ): Map<String, List<Drink>> {
        val updated = LinkedHashMap(lists)
        updated.remove(name)
        updated[name] = drinks
        val searched = updated.keys.filter { it.startsWith(INGREDIENT_SEARCH_PREFIX) }
        searched.take((searched.size - MAX_INGREDIENT_SEARCH_LISTS).coerceAtLeast(0)).forEach { updated.remove(it) }
        return updated
    }

    fun observeSavedIds(): Flow<Set<String>> = savedSync.savedIds

    fun observeRecentlyViewed(): Flow<List<Drink>> {
        return combine(
            dao.observeRecentlyViewed(MAX_RECENTLY_VIEWED).distinctUntilChanged(),
            savedSync.savedIds,
            savedSync.notes,
        ) { drinks, saved, notes ->
            drinks.map { entity ->
                entity.toDrink(savedOverride = entity.id in saved).copy(notes = notes[entity.id].orEmpty())
            }
        }
    }

    suspend fun recordViewed(drink: Drink) {
        if (drink.isUserRecipe) return
        val viewedAt = nextViewedAt()
        dao.recordViewed(drink.toEntity(), viewedAt, MAX_RECENTLY_VIEWED)
    }

    suspend fun cachedDrink(id: String): Drink? =
        dao.getById(id)?.let { withSaved(it.toDrink()) }

    suspend fun lookupDrink(id: String): Drink? {
        val remote = service.getDrinkById(id).drinks.orEmpty().firstOrNull()?.toDrink() ?: return null
        // A drink the user opened or saved has a row with just its name and photo;
        // fill in the recipe so it still opens offline. Other lookups aren't kept.
        if (remote.hasRecipe && dao.getById(id) != null) dao.saveDrink(remote.toEntity())
        return withSaved(remote)
    }

    /** The account's notes by drink id, as SavedSync holds them. */
    fun observeNotes(): Flow<Map<String, String>> = savedSync.notes

    fun observeCatalog(kind: FilterKind): Flow<List<String>> =
        catalogTerms.map { terms -> terms[kind].orEmpty() }.distinctUntilChanged()

    /**
     * Loads the four catalog lists. Several screens ask as they open, so a load that
     * worked less than [CATALOG_MAX_AGE_MS] ago is kept; [force] asks again regardless,
     * for a refresh the user pulled.
     */
    suspend fun refreshCatalogs(force: Boolean = false) {
        catalogLock.withLock {
            val loadedAt = catalogsLoadedAt
            if (!force && loadedAt != null && clock() - loadedAt < CATALOG_MAX_AGE_MS) return
            catalogTerms.value = coroutineScope {
                val categories = async { terms(service.listCategories()) }
                val glasses = async { terms(service.listGlasses()) }
                val ingredients = async { terms(service.listIngredients()) }
                val alcoholic = async { terms(service.listAlcoholic()) }
                mapOf(
                    FilterKind.DRINK_TYPE to categories.await(),
                    FilterKind.GLASS to glasses.await(),
                    FilterKind.INGREDIENT to ingredients.await(),
                    FilterKind.ALCOHOL to alcoholic.await(),
                )
            }
            catalogsLoadedAt = clock()
        }
    }

    /**
     * Loads only the ingredient list, for My Bar's pull to refresh, which shows no other
     * list. The other lists, and when they were loaded, are left alone. A failure keeps the
     * list that was there and throws.
     */
    suspend fun refreshIngredientCatalog() {
        catalogLock.withLock {
            val ingredients = terms(service.listIngredients())
            catalogTerms.update { it + (FilterKind.INGREDIENT to ingredients) }
        }
    }

    suspend fun search(query: String): List<Drink> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        return withSaved(drinksFrom(service.getSearchResults(needle)))
    }

    suspend fun searchByIngredient(query: String): List<Drink> {
        val filter = DrinkFilter.dynamic(FilterKind.INGREDIENT, query)
        return fetchAndCache(filter)
    }

    suspend fun save(drink: Drink) {
        // The server refuses recipe ids; the user's recipes live under My recipes instead.
        if (drink.isUserRecipe) return
        dao.saveDrink(drink.toEntity())
        savedSync.push(drink.id, saved = true)
        recordViewed(drink)
        notifyWidgets()
        playReviews.onDrinkSaved()
    }

    suspend fun unsave(id: String) {
        savedSync.push(id, saved = false)
        notifyWidgets()
    }

    /**
     * Brings in drinks saved on the account from other devices. With [maxAgeMillis], a sync
     * that finished more recently than that is taken as current: for a screen that only
     * wants the list reasonably fresh as it opens, not for a refresh the user asked for.
     */
    suspend fun syncSaved(maxAgeMillis: Long = 0) {
        savedSync.sync(maxAgeMillis)
        // The widgets only list saved drinks: nothing to redraw when the set is as they last saw it.
        if (savedSync.savedIds.value != widgetSaved) notifyWidgets()
    }

    /** Notes live only on the server; nothing is written to Room. */
    fun updateNotes(id: String, notes: String) {
        savedSync.pushNotes(id, notes)
    }

    fun observeShopping(): Flow<List<ShoppingItemEntity>> = shoppingDao.observeAll()

    fun observeShoppingSections(): Flow<List<ShoppingSection>> = flow {
        observeShopping().collect { items ->
            val drinks = items.map { it.drinkId }
                .filter { it.isNotEmpty() }
                .distinct()
                .chunked(MAX_BIND_VARS)
                .flatMap { ids -> dao.getByIds(ids) }
                .associate { it.id to it.toDrink() }
            emit(groupShoppingSections(items, drinks))
        }
    }

    fun observeBar(): Flow<List<String>> = barDao.observeAll().map { items -> items.map { it.name } }

    /**
     * What the bar's picker offers. With the server's ingredient catalog this carries each
     * ingredient's category and how many drinks use it; without it (offline, or an older
     * server) it is the plain ingredient list, all in [BarCategory.OTHER].
     */
    fun observeBarTerms(): Flow<List<BarTerm>> =
        combine(barTerms, observeCatalog(FilterKind.INGREDIENT)) { rich, names ->
            rich.ifEmpty { names.map { BarTerm(it) } }
        }

    /** Loads the ingredient catalog for [observeBarTerms]; a failure keeps what was there. */
    suspend fun refreshBarTerms() {
        try {
            val seen = mutableSetOf<String>()
            barTerms.value = service.ingredients()
                .filter { it.name.isNotBlank() && seen.add(it.name.trim().lowercase()) }
                .map { BarTerm(it.name.trim(), BarCategory.of(it.category), it.usedIn) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load the ingredient catalog", e)
        }
    }

    /** Adds [name] unless the bar already has it in any case. */
    suspend fun addToBar(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || barDao.find(trimmed) != null) return
        barDao.insert(BarIngredientEntity(trimmed))
        barSync.push(trimmed, owned = true)
    }

    suspend fun removeFromBar(name: String) {
        barDao.delete(name)
        barSync.push(name, owned = false)
    }

    /**
     * Brings the account's bar down from the server; does nothing when signed out. Pass
     * [fresh] false when a pull already on its way will do (a screen opening), and leave it
     * true after the account's bar was changed by something else or the user asked to refresh.
     */
    suspend fun syncBar(fresh: Boolean = true) {
        barSync.pull(fresh)
    }

    /**
     * What My Bar can make. Signed in, this is the account's /bar response (the user's own
     * recipes first, then drinks ranked by taste); signed out, or until that first response
     * arrives, it is the public catalog preview for the local bar.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeBarRecommendations(): Flow<BarRecommendations> {
        return barSync.recommendations
            .map { it != null }
            .distinctUntilChanged()
            .flatMapLatest { signedIn ->
                if (signedIn) {
                    combine(barSync.recommendations.filterNotNull(), observeSavedIds()) { recs, saved ->
                        recs.withSaved(saved)
                    }
                } else {
                    publicBarRecommendations()
                }
            }
    }

    /** Asks for the public bar recommendations again, after a load that failed. */
    fun retryBarRecommendations() {
        barRetries.update { it + 1 }
    }

    /**
     * The catalog preview for the device's bar. Quick edits are answered by one request, not
     * one each. A failed load keeps the drinks from before it and says so in
     * [BarRecommendations.error], so the screen can tell "nothing matches" from "couldn't ask".
     */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private fun publicBarRecommendations(): Flow<BarRecommendations> {
        var first = true
        var last = BarRecommendations()
        val loaded = combine(observeBar(), barRetries) { names, _ -> names }
            .debounce { if (first) 0L else BAR_DEBOUNCE_MS }
            .mapLatest { names ->
                first = false
                last = if (names.isEmpty()) {
                    BarRecommendations()
                } else {
                    try {
                        val response = service.getBarRecommendations(names)
                        barRecommendationsOf(
                            response.makeable,
                            response.almost,
                            items = response.items,
                            buyNext = response.buyNext,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to load bar recommendations", e)
                        recordCrash(e)
                        last.copy(error = e)
                    }
                }
                last
            }
        return combine(loaded, observeSavedIds()) { recs, saved -> recs.withSaved(saved) }
    }

    suspend fun addToShoppingList(drink: Drink) {
        val existing = shoppingDao.namesForDrink(drink.id).toSet()
        val seen = mutableSetOf<String>()
        val added = drink.ingredients.mapNotNull { measure ->
            val name = measure.ingredient.trim()
            val key = name.lowercase()
            if (name.isEmpty() || key in existing || !seen.add(key)) return@mapNotNull null
            ShoppingItemEntity(name = name, drinkId = drink.id)
        }
        // One statement, so the list's watchers hear of it once rather than per ingredient.
        if (added.isNotEmpty()) shoppingDao.insertNew(added)
        shoppingSync.push()
    }

    /**
     * Adds one ingredient to the shopping list, under [drinkId] (or none).
     * False when it was already there, so nothing was added.
     */
    suspend fun addIngredientToShoppingList(name: String, drinkId: String = ""): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.lowercase() in shoppingDao.namesForDrink(drinkId)) return false
        shoppingDao.insert(ShoppingItemEntity(name = trimmed, drinkId = drinkId))
        shoppingSync.push()
        return true
    }

    /**
     * Brings in the account's shopping list, after sending any local edits; false when it
     * couldn't. Pass [fresh] false when a sync already on its way will do (a screen opening),
     * and leave it true after the list was changed by something else or the user asked to refresh.
     */
    suspend fun syncShopping(fresh: Boolean = true): Boolean = shoppingSync.sync(fresh)

    suspend fun removeFromShoppingList(drinkId: String) {
        shoppingDao.deleteForDrink(drinkId)
        shoppingSync.push()
    }

    suspend fun setShoppingChecked(id: Long, checked: Boolean) {
        shoppingDao.setChecked(id, checked)
        shoppingSync.push()
    }

    /** [setShoppingChecked] for several items as one change to the list. */
    suspend fun setShoppingItemsChecked(ids: List<Long>, checked: Boolean) {
        if (ids.isEmpty()) return
        shoppingDao.setChecked(ids, checked)
        shoppingSync.push()
    }

    suspend fun removeShoppingItem(id: Long) {
        shoppingDao.delete(id)
        shoppingSync.push()
    }

    /** [removeShoppingItem] for several items as one change to the list. */
    suspend fun removeShoppingItems(ids: List<Long>) {
        if (ids.isEmpty()) return
        shoppingDao.delete(ids)
        shoppingSync.push()
    }

    suspend fun clearCheckedShoppingItems() {
        shoppingDao.deleteChecked()
        shoppingSync.push()
    }

    /** Puts back items taken off the list (Undo). They sync as new rows. */
    suspend fun restoreShoppingItems(items: List<ShoppingItemEntity>) {
        if (items.isEmpty()) return
        shoppingDao.insertAll(items.map { it.copy(id = 0, remoteId = null) })
        shoppingSync.push()
    }

    /** For the widget, which may run before the app has pulled the account's list. */
    suspend fun getSavedSync(): List<Drink> {
        // Once a sync has worked, an empty list is the account's answer, not a reason to ask again.
        if (savedSync.savedIds.value.isEmpty() && !savedSync.synced) savedSync.sync()
        val ids = savedSync.savedIds.value
        if (ids.isEmpty()) return emptyList()
        val notes = savedSync.notes.value
        return ids.chunked(MAX_BIND_VARS)
            .flatMap { dao.getByIds(it) }
            .sortedBy { it.name }
            .map { it.toDrink(savedOverride = true).copy(notes = notes[it.id].orEmpty()) }
    }

    private fun drinksFrom(response: CocktailDbResponse): List<Drink> {
        return response.drinks.orEmpty()
            .filter { it.hasUsableThumb() }
            .mapNotNull { it.toDrink() }
    }

    private fun terms(response: CatalogListResponse): List<String> {
        return response.drinks.orEmpty().mapNotNull { it.term() }.distinct().sorted()
    }

    /** Applies the account's saved set and notes, which Room doesn't keep. */
    private fun withSaved(drinks: List<Drink>): List<Drink> {
        val saved = savedSync.savedIds.value
        val notes = savedSync.notes.value
        return drinks.map { drink -> drink.copy(saved = drink.id in saved, notes = notes[drink.id].orEmpty()) }
    }

    private fun withSaved(drink: Drink): Drink = withSaved(listOf(drink)).single()

    private suspend fun nextViewedAt(): Long {
        val now = System.currentTimeMillis()
        val latest = dao.latestViewedAt() ?: 0L
        return maxOf(now, latest + 1)
    }

    private fun notifyWidgets() {
        widgetSaved = savedSync.savedIds.value
        context.sendBroadcast(
            Intent(ACTION_DATABASE_UPDATED).setPackage(context.packageName),
        )
    }

    companion object {
        private const val TAG = "DrinkRepository"
        const val ACTION_DATABASE_UPDATED = "com.capstone.nik.mixology.action.DATABASE_UPDATED"
        const val MAX_RECENTLY_VIEWED = 30
        /** How long the bar must sit still before the public recommendations are asked for again. */
        const val BAR_DEBOUNCE_MS = 300L
        /** How long loaded catalog lists are taken as current; they change with the catalog, which is rare. */
        const val CATALOG_MAX_AGE_MS = 10 * 60 * 1000L
        /** How many searched-ingredient lists are kept; see [withList]. */
        private const val MAX_INGREDIENT_SEARCH_LISTS = 20
        private val INGREDIENT_SEARCH_PREFIX = "${FilterKind.INGREDIENT.name}:"

        fun hasUsableThumb(drink: CocktailDbDrink): Boolean = drink.hasUsableThumb()
    }
}
