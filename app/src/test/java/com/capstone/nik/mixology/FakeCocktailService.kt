package com.capstone.nik.mixology

import com.capstone.nik.mixology.Network.CocktailService
import com.capstone.nik.mixology.Network.remoteModel.ApiBarAlmost
import com.capstone.nik.mixology.Network.remoteModel.ApiBarRecommendations
import com.capstone.nik.mixology.Network.remoteModel.ApiDrink
import com.capstone.nik.mixology.Network.remoteModel.ApiIngredient
import com.capstone.nik.mixology.Network.remoteModel.CatalogListItem
import com.capstone.nik.mixology.Network.remoteModel.CatalogListResponse
import com.capstone.nik.mixology.Network.remoteModel.CocktailDbDrink
import com.capstone.nik.mixology.Network.remoteModel.CocktailDbResponse
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.repository.BarMatcher
import kotlinx.coroutines.CompletableDeferred
import java.net.ConnectException

class FakeCocktailService : CocktailService {
    var alcohol = CocktailDbResponse()
    var glass = CocktailDbResponse()
    var ingredient = CocktailDbResponse()
    var drinkType = CocktailDbResponse()
    var alcoholByQuery: Map<String, CocktailDbResponse> = emptyMap()
    var glassByQuery: Map<String, CocktailDbResponse> = emptyMap()
    var ingredientsByQuery: Map<String, CocktailDbResponse> = emptyMap()
    var drinkTypesByQuery: Map<String, CocktailDbResponse> = emptyMap()
    var search = CocktailDbResponse()
    var lookup = CocktailDbResponse()
    var lookupsById: Map<String, CocktailDbResponse> = emptyMap()
    var letter = CocktailDbResponse()
    var categories = CatalogListResponse()
    var glasses = CatalogListResponse()
    var ingredients = CatalogListResponse()
    var alcoholic = CatalogListResponse()
    /** `GET /ingredients`; empty, as from a server without it, leaves the picker on [ingredients]. */
    var barIngredients: List<ApiIngredient> = emptyList()
    var recommendationDrinks: List<Drink> = emptyList()
    var failRecommendations = false
    var recommendationCalls = 0
    var failLookup = false
    /** Catalog lists and filters fail as if the server can't be reached while set. */
    var failWithIo = false
    val lookedUp = mutableListOf<String>()
    /** While set, lookups by id wait for it; [lookupsInFlight] counts the ones waiting. */
    var lookupGate: CompletableDeferred<Unit>? = null
    var lookupsInFlight = 0
    /** How many times one of the four catalog lists was asked for. */
    var catalogListCalls = 0

    override suspend fun getAlcoholFilter(filter: String) = io { alcoholByQuery[filter] ?: alcohol }
    override suspend fun getGlassFilter(filter: String) = io { glassByQuery[filter] ?: glass }
    override suspend fun getIngredientFilter(filter: String) = io { ingredientsByQuery[filter] ?: ingredient }
    override suspend fun getDrinkTypeFilter(filter: String) = io { drinkTypesByQuery[filter] ?: drinkType }
    override suspend fun getSearchResults(search: String) = this.search
    override suspend fun getDrinkById(id: String): CocktailDbResponse {
        lookedUp += id
        lookupGate?.let { gate ->
            lookupsInFlight++
            try {
                gate.await()
            } finally {
                lookupsInFlight--
            }
        }
        if (failLookup) error("lookup failed")
        return lookupsById[id] ?: lookup
    }
    override suspend fun getSearchByLetter(letter: String) = this.letter
    override suspend fun listCategories(list: String) = catalogList { categories }
    override suspend fun listGlasses(list: String) = catalogList { glasses }
    override suspend fun listIngredients(list: String) = catalogList { ingredients }
    override suspend fun listAlcoholic(list: String) = catalogList { alcoholic }
    override suspend fun ingredients(): List<ApiIngredient> = io { barIngredients }
    override suspend fun getBarRecommendations(ingredients: List<String>): ApiBarRecommendations {
        recommendationCalls++
        if (failRecommendations) error("recommendations failed")
        val result = BarMatcher.recommend(recommendationDrinks, ingredients)
        return ApiBarRecommendations(
            ingredients = ingredients,
            makeable = result.makeable.map { it.toApiDrink() },
            almost = result.almost.map { ApiBarAlmost(it.drink.toApiDrink(), it.missing) },
        )
    }

    private fun <T> catalogList(value: () -> T): T {
        catalogListCalls++
        return io(value)
    }

    private fun <T> io(value: () -> T): T {
        if (failWithIo) throw ConnectException("Failed to connect to /10.0.2.2:8000")
        return value()
    }
}

fun cocktailDrink(
    id: String,
    name: String,
    thumb: String = "https://example.com/$id.jpg",
    instructions: String? = "Shake.",
    ingredient: String? = "Gin",
): CocktailDbDrink = CocktailDbDrink(
    idDrink = id,
    strDrink = name,
    strDrinkThumb = thumb,
    strInstructions = instructions,
    strIngredient1 = ingredient,
    strMeasure1 = "1 oz",
)

fun catalog(vararg names: String) = CatalogListResponse(
    drinks = names.map { CatalogListItem(strIngredient1 = it) },
)

private fun Drink.toApiDrink() = ApiDrink(
    id = id,
    name = name,
    thumb = thumb,
    alcoholic = alcoholic,
    glass = glass,
    category = category,
    iba = iba,
    instructions = instructions,
    video = video,
    ingredients = ingredients,
)
