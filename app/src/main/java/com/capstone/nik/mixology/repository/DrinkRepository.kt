package com.capstone.nik.mixology.repository

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import com.capstone.nik.mixology.Network.CocktailService
import com.capstone.nik.mixology.Network.remoteModel.CatalogListResponse
import com.capstone.nik.mixology.Network.remoteModel.CocktailDbDrink
import com.capstone.nik.mixology.Network.remoteModel.CocktailDbResponse
import com.capstone.nik.mixology.data.BarDao
import com.capstone.nik.mixology.data.BarIngredientEntity
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkDao
import com.capstone.nik.mixology.data.DrinkFilter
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

    private val remoteLists = MutableStateFlow<Map<String, List<Drink>>>(emptyMap())
    /** Holds when the catalog terms in Room were last loaded from the server. */
    private val catalogPrefs: SharedPreferences by lazy {
        context.getSharedPreferences(CATALOG_PREFS, Context.MODE_PRIVATE)
    }
    /** One catalog load at a time, so screens opening together share it. */
    private val catalogLock = Mutex()
    /** When [syncSaved] last asked the server; 0 before the first time. */
    @Volatile private var savedSyncedAt = 0L

    /** The clock for [refreshCatalogs] and [syncSaved]; tests move it. */
    internal var now: () -> Long = System::currentTimeMillis
    /** The ingredient catalog with categories and use counts; empty until [refreshBarTerms] works. */
    private val barTerms = MutableStateFlow<List<BarTerm>>(emptyList())
    /** Bumped to load the public bar recommendations again after a failure. */
    private val barRetries = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDrinks(filter: DrinkFilter): Flow<List<Drink>> {
        val drinksFlow = if (filter.showEmptySaved) {
            savedSync.savedIds.flatMapLatest { ids ->
                if (ids.isEmpty()) flowOf(emptyList()) else dao.observeByIds(ids.toList())
            }.map { entities -> entities.map { it.toDrink(savedOverride = true) } }
        } else {
            remoteLists.map { lists -> lists[filter.name].orEmpty() }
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
        remoteLists.update { current -> current + (filter.name to drinks) }
        return withSaved(drinks)
    }

    fun observeSavedIds(): Flow<Set<String>> = savedSync.savedIds

    fun observeRecentlyViewed(): Flow<List<Drink>> {
        return combine(
            dao.observeRecentlyViewed(MAX_RECENTLY_VIEWED),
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

    /** The [kind] terms kept in Room by [refreshCatalogs]; they show offline and before a load. */
    fun observeCatalog(kind: FilterKind): Flow<List<String>> =
        dao.observeCatalog(kind.name)
            .map { rows -> rows.map { it.name } }
            .distinctUntilChanged()

    /**
     * Loads the four catalog lists in parallel and keeps them in Room. Within [CATALOG_TTL_MS]
     * of the last load nothing is asked for, unless [force] (pull to refresh). A failure keeps
     * the stored lists and throws.
     */
    suspend fun refreshCatalogs(force: Boolean = false) {
        catalogLock.withLock {
            if (!force && catalogIsFresh()) return
            val terms = coroutineScope {
                val categories = async { terms(service.listCategories()) }
                val glasses = async { terms(service.listGlasses()) }
                val ingredients = async { terms(service.listIngredients()) }
                val alcoholic = async { terms(service.listAlcoholic()) }
                mapOf(
                    FilterKind.DRINK_TYPE.name to categories.await(),
                    FilterKind.GLASS.name to glasses.await(),
                    FilterKind.INGREDIENT.name to ingredients.await(),
                    FilterKind.ALCOHOL.name to alcoholic.await(),
                )
            }
            dao.replaceCatalogs(terms)
            catalogPrefs.edit().putLong(KEY_CATALOG_FETCHED_AT, now()).apply()
        }
    }

    /**
     * Loads only the ingredient list into Room, for My Bar's pull to refresh, which shows no
     * other list. The other lists and their [CATALOG_TTL_MS] clock are left alone. A failure
     * keeps the stored list and throws.
     */
    suspend fun refreshIngredientCatalog() {
        catalogLock.withLock {
            dao.replaceCatalog(FilterKind.INGREDIENT.name, terms(service.listIngredients()))
        }
    }

    private suspend fun catalogIsFresh(): Boolean {
        val fetchedAt = catalogPrefs.getLong(KEY_CATALOG_FETCHED_AT, 0L)
        val age = now() - fetchedAt
        return fetchedAt > 0L && age in 0 until CATALOG_TTL_MS && dao.hasCatalogTerms()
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
     * Brings in drinks saved on the account from other devices. Several screens ask on open,
     * so a call within [SAVED_SYNC_THROTTLE_MS] of the last one does nothing unless [force].
     * The widgets are redrawn only when the saved set changed.
     */
    suspend fun syncSaved(force: Boolean = false) {
        if (!force && syncedSavedRecently()) return
        savedSyncedAt = now()
        val before = savedSync.savedIds.value
        savedSync.sync()
        if (savedSync.savedIds.value != before) notifyWidgets()
    }

    private fun syncedSavedRecently(): Boolean {
        val last = savedSyncedAt
        return last > 0L && now() - last in 0 until SAVED_SYNC_THROTTLE_MS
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
                .chunked(MAX_QUERY_IDS)
                .flatMap { ids -> dao.getByIds(ids) }
                .map { it.toDrink() }
                .associateBy { it.id }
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

    /** Brings the account's bar down from the server; does nothing when signed out. */
    suspend fun syncBar() {
        barSync.pull()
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
        // One write, so the list redraws (and regroups) once rather than per ingredient.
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

    /** Brings in the account's shopping list, after sending any local edits; false when it couldn't. */
    suspend fun syncShopping(): Boolean = shoppingSync.sync()

    suspend fun removeFromShoppingList(drinkId: String) {
        shoppingDao.deleteForDrink(drinkId)
        shoppingSync.push()
    }

    suspend fun setShoppingChecked(id: Long, checked: Boolean) {
        shoppingDao.setChecked(id, checked)
        shoppingSync.push()
    }

    suspend fun removeShoppingItem(id: Long) {
        shoppingDao.delete(id)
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
        // An account with nothing saved would otherwise ask the server on every redraw.
        if (savedSync.savedIds.value.isEmpty() && !syncedSavedRecently()) {
            savedSyncedAt = now()
            savedSync.sync()
        }
        val ids = savedSync.savedIds.value
        if (ids.isEmpty()) return emptyList()
        val notes = savedSync.notes.value
        return dao.getByIds(ids.toList()).map { it.toDrink(savedOverride = true).copy(notes = notes[it.id].orEmpty()) }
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
        /** How long the catalog terms in Room count as current; pull to refresh loads them sooner. */
        const val CATALOG_TTL_MS = 24L * 60 * 60 * 1000
        /** The shortest gap between two saved-list pulls that [syncSaved] makes. */
        const val SAVED_SYNC_THROTTLE_MS = 30_000L
        internal const val CATALOG_PREFS = "catalog_terms"
        internal const val KEY_CATALOG_FETCHED_AT = "fetched_at"
        /** Below SQLite's 999 bound variables. */
        private const val MAX_QUERY_IDS = 500

        fun hasUsableThumb(drink: CocktailDbDrink): Boolean = drink.hasUsableThumb()
    }
}
