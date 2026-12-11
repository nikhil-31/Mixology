package com.capstone.nik.mixology.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.capstone.nik.mixology.ui.model.IngredientMeasure
import kotlinx.coroutines.flow.Flow

/**
 * How many ids go in one `IN (...)` list. SQLite before 3.32 (Android 10 and older) takes
 * at most 999 bind variables in a statement; this leaves room for the others it has.
 */
internal const val MAX_BIND_VARS = 900

@Dao
interface DrinkDao {

    @Query(
        """
        SELECT drinks.* FROM drinks
        INNER JOIN drink_filter ON drinks.id = drink_filter.drinkId
        WHERE drink_filter.filterName = :filterName
        ORDER BY drinks.name
        """,
    )
    fun observeByFilter(filterName: String): Flow<List<DrinkEntity>>

    @Query("SELECT * FROM drinks WHERE id IN (:ids) ORDER BY name")
    fun observeByIds(ids: List<String>): Flow<List<DrinkEntity>>

    @Query("SELECT * FROM drinks WHERE id IN (:ids) ORDER BY name")
    suspend fun getByIds(ids: List<String>): List<DrinkEntity>

    /** The device's copy of the account's saved list; SavedSync keeps it in step with the server. */
    @Query("SELECT id FROM drinks WHERE saved = 1")
    suspend fun getSavedIds(): List<String>

    @Query("UPDATE drinks SET saved = :saved WHERE id = :id")
    suspend fun setSaved(id: String, saved: Boolean)

    @Query("UPDATE drinks SET saved = 0 WHERE saved = 1")
    suspend fun clearSavedFlags()

    @Query("UPDATE drinks SET saved = :saved WHERE id IN (:ids)")
    suspend fun setSavedIn(ids: List<String>, saved: Boolean)

    /** Flags exactly [ids] as saved. Ids with no cached drink are skipped. */
    @Transaction
    suspend fun replaceSaved(ids: List<String>) {
        clearSavedFlags()
        ids.chunked(MAX_BIND_VARS).forEach { setSavedIn(it, true) }
    }

    /** Drops the saved flag from [unsaved] and sets it on [saved]; other drinks keep theirs. */
    @Transaction
    suspend fun updateSaved(unsaved: List<String>, saved: List<String>) {
        unsaved.chunked(MAX_BIND_VARS).forEach { setSavedIn(it, false) }
        saved.chunked(MAX_BIND_VARS).forEach { setSavedIn(it, true) }
    }

    @Query("SELECT id FROM drinks WHERE id IN (:ids)")
    suspend fun existingIdsIn(ids: List<String>): List<String>

    /** Which of [ids] have a cached drink. */
    suspend fun existingIds(ids: Collection<String>): List<String> =
        ids.chunked(MAX_BIND_VARS).flatMap { existingIdsIn(it) }

    @Query("SELECT * FROM drinks WHERE id = :id")
    suspend fun getById(id: String): DrinkEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDrinks(drinks: List<DrinkEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMemberships(memberships: List<DrinkFilterCrossRef>)

    @Query("UPDATE drinks SET name = :name, thumb = :thumb WHERE id = :id")
    suspend fun updateIdentity(id: String, name: String, thumb: String)

    @Query(
        """
        UPDATE drinks SET
            name = :name,
            thumb = :thumb,
            alcoholic = :alcoholic,
            glass = :glass,
            category = :category,
            iba = :iba,
            instructions = :instructions,
            video = :video,
            ingredients = :ingredients,
            recipeUpdatedAt = :recipeUpdatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateRecipe(
        id: String,
        name: String,
        thumb: String,
        alcoholic: String?,
        glass: String?,
        category: String?,
        iba: String?,
        instructions: String?,
        video: String?,
        ingredients: List<IngredientMeasure>,
        recipeUpdatedAt: Long,
    )

    @Query("DELETE FROM drink_filter WHERE filterName = :filterName")
    suspend fun deleteFilterMemberships(filterName: String)

    @Transaction
    suspend fun cacheFilterResults(filterName: String, drinks: List<DrinkEntity>) {
        drinks.forEach { drink ->
            val existing = getById(drink.id)
            if (existing == null) {
                insertDrinks(listOf(drink))
            } else {
                updateIdentity(drink.id, drink.name, drink.thumb)
            }
        }
        deleteFilterMemberships(filterName)
        if (drinks.isNotEmpty()) {
            insertMemberships(drinks.map { DrinkFilterCrossRef(it.id, filterName) })
        }
    }

    @Transaction
    suspend fun upsertRecipe(drink: DrinkEntity) {
        val existing = getById(drink.id)
        if (existing == null) {
            insertDrinks(listOf(drink))
        } else {
            updateRecipe(
                id = drink.id,
                name = drink.name.ifBlank { existing.name },
                thumb = drink.thumb.ifBlank { existing.thumb },
                alcoholic = drink.alcoholic,
                glass = drink.glass,
                category = drink.category,
                iba = drink.iba,
                instructions = drink.instructions,
                video = drink.video,
                ingredients = drink.ingredients.orEmpty(),
                recipeUpdatedAt = drink.recipeUpdatedAt,
            )
        }
    }

    /** Caches a drink's details before it is flagged saved; the flag itself is set by SavedSync. */
    @Transaction
    suspend fun saveDrink(drink: DrinkEntity) {
        val existing = getById(drink.id)
        if (existing == null) {
            insertDrinks(listOf(drink.copy(saved = false, notes = "")))
        } else {
            updateIdentity(
                drink.id,
                drink.name.ifBlank { existing.name },
                drink.thumb.ifBlank { existing.thumb },
            )
            if (drink.instructions != null || !drink.ingredients.isNullOrEmpty()) {
                updateRecipe(
                    id = drink.id,
                    name = drink.name.ifBlank { existing.name },
                    thumb = drink.thumb.ifBlank { existing.thumb },
                    alcoholic = drink.alcoholic ?: existing.alcoholic,
                    glass = drink.glass ?: existing.glass,
                    category = drink.category ?: existing.category,
                    iba = drink.iba ?: existing.iba,
                    instructions = drink.instructions ?: existing.instructions,
                    video = drink.video ?: existing.video,
                    ingredients = drink.ingredients.takeUnless { it.isNullOrEmpty() }
                        ?: existing.ingredients.orEmpty(),
                    recipeUpdatedAt = drink.recipeUpdatedAt.takeIf { it > 0 } ?: existing.recipeUpdatedAt,
                )
            }
        }
    }

    @Query(
        """
        SELECT drinks.* FROM drinks
        INNER JOIN recently_viewed ON drinks.id = recently_viewed.drinkId
        ORDER BY recently_viewed.viewedAt DESC
        LIMIT :limit
        """,
    )
    fun observeRecentlyViewed(limit: Int): Flow<List<DrinkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentlyViewed(item: RecentlyViewedEntity)

    @Query("SELECT viewedAt FROM recently_viewed ORDER BY viewedAt DESC LIMIT 1")
    suspend fun latestViewedAt(): Long?

    @Query("SELECT drinkId FROM recently_viewed ORDER BY viewedAt ASC, drinkId ASC")
    suspend fun recentlyViewedIdsOldestFirst(): List<String>

    @Query("DELETE FROM recently_viewed WHERE drinkId IN (:ids)")
    suspend fun deleteRecentlyViewed(ids: List<String>)

    @Transaction
    suspend fun recordViewed(drink: DrinkEntity, viewedAt: Long, limit: Int) {
        val existing = getById(drink.id)
        if (existing == null) {
            insertDrinks(listOf(drink))
        } else {
            updateIdentity(
                drink.id,
                drink.name.ifBlank { existing.name },
                drink.thumb.ifBlank { existing.thumb },
            )
        }
        upsertRecentlyViewed(RecentlyViewedEntity(drink.id, viewedAt))
        val ids = recentlyViewedIdsOldestFirst()
        val extra = ids.size - limit
        if (extra > 0) {
            deleteRecentlyViewed(ids.take(extra))
        }
    }

    @Query("SELECT * FROM drinks WHERE ingredients IS NOT NULL ORDER BY name COLLATE NOCASE ASC")
    fun observeRecipes(): Flow<List<DrinkEntity>>

    @Query("SELECT * FROM drinks WHERE ingredients IS NOT NULL")
    suspend fun getRecipes(): List<DrinkEntity>

    @Query("SELECT * FROM catalog_terms WHERE kind = :kind ORDER BY name")
    fun observeCatalog(kind: String): Flow<List<CatalogTermEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalogTerms(terms: List<CatalogTermEntity>)

    @Query("DELETE FROM catalog_terms WHERE kind = :kind")
    suspend fun deleteCatalog(kind: String)

    @Transaction
    suspend fun replaceCatalog(kind: String, names: List<String>) {
        deleteCatalog(kind)
        if (names.isNotEmpty()) {
            insertCatalogTerms(names.map { CatalogTermEntity(kind, it) })
        }
    }
}
