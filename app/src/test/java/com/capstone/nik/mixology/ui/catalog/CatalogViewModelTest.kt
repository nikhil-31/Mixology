package com.capstone.nik.mixology.ui.catalog

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.capstone.nik.mixology.FakeCocktailService
import com.capstone.nik.mixology.MainDispatcherRule
import com.capstone.nik.mixology.Network.ConnectionError
import com.capstone.nik.mixology.Network.NetworkMonitor
import com.capstone.nik.mixology.catalog
import com.capstone.nik.mixology.data.MixologyDatabase
import com.capstone.nik.mixology.repository.DrinkRepository
import com.capstone.nik.mixology.repository.FilterKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class CatalogViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: MixologyDatabase
    /** Databases for view models made inside a test; see [freshDatabase]. */
    private val extraDatabases = mutableListOf<MixologyDatabase>()
    private val service = FakeCocktailService()
    private lateinit var viewModel: CatalogViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, MixologyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        service.ingredients = catalog("Tequila")
        service.categories = catalog("Cocktail")
        service.glasses = catalog("Highball glass")
        service.alcoholic = catalog("Alcoholic")
        viewModel = CatalogViewModel(
            DrinkRepository(
                database.drinkDao(),
                database.shoppingDao(),
                database.barDao(),
                service,
                context,
            ),
            NetworkMonitor.forTests(),
        )
    }

    @After
    fun tearDown() {
        database.close()
        extraDatabases.forEach { it.close() }
    }

    /**
     * An empty database for a second view model, so it loads the catalog from [service]
     * rather than finding the terms that [setUp]'s view model stored.
     */
    private fun freshDatabase(): MixologyDatabase {
        val context = ApplicationProvider.getApplicationContext<Application>()
        return Room.inMemoryDatabaseBuilder(context, MixologyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also { extraDatabases += it }
    }

    @Test
    fun load_populatesIngredientTerms() = runTest {
        viewModel.state.test {
            val loaded = awaitItemUntil { it.terms.contains("Tequila") }
            assertEquals(FilterKind.INGREDIENT, loaded.kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun queryChanged_filtersTermsAcrossMultipleSearches() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        service.ingredients = catalog("Tequila", "Rum", "Vodka")
        val database = freshDatabase()
        viewModel = CatalogViewModel(
            DrinkRepository(
                database.drinkDao(),
                database.shoppingDao(),
                database.barDao(),
                service,
                context,
            ),
            NetworkMonitor.forTests(),
        )

        viewModel.state.test {
            awaitItemUntil { it.kind == FilterKind.INGREDIENT && it.terms.contains("Tequila") }

            viewModel.onIntent(CatalogIntent.QueryChanged("rum"))
            val rumSearch = awaitItemUntil { it.query == "rum" && it.visibleTerms == listOf("Rum") }
            assertEquals(listOf("Rum"), rumSearch.visibleTerms)

            viewModel.onIntent(CatalogIntent.QueryChanged("vod"))
            val vodkaSearch = awaitItemUntil { it.query == "vod" && it.visibleTerms == listOf("Vodka") }
            assertEquals(listOf("Vodka"), vodkaSearch.visibleTerms)

            viewModel.onIntent(CatalogIntent.QueryChanged(""))
            val cleared = awaitItemUntil { it.query.isEmpty() && it.visibleTerms.size == 3 }
            assertEquals(listOf("Rum", "Tequila", "Vodka"), cleared.visibleTerms)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectSameKind_doesNotClearQuery() = runTest {
        viewModel.state.test {
            awaitItemUntil { it.kind == FilterKind.INGREDIENT && it.terms.contains("Tequila") }

            viewModel.onIntent(CatalogIntent.QueryChanged("rum"))
            awaitItemUntil { it.query == "rum" }

            viewModel.onIntent(CatalogIntent.SelectKind(FilterKind.INGREDIENT))
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openTerm_emitsDynamicFilter() = runTest {
        val deferred = CompletableDeferred<CatalogEffect>()
        val job = launch {
            deferred.complete(viewModel.effects.first())
        }
        yield()
        viewModel.onIntent(CatalogIntent.OpenTerm("Tequila"))
        val filter = (deferred.await() as CatalogEffect.OpenFilter).filter
        job.cancel()
        assertEquals(FilterKind.INGREDIENT, filter.kind)
        assertEquals("Tequila", filter.query)
    }

    @Test
    fun refreshFailure_withNothingCached_showsOfflineErrorThenRetryRecovers() = runTest {
        val monitor = NetworkMonitor.forTests(online = false)
        service.failWithIo = true
        viewModel = catalogViewModel(monitor)

        viewModel.state.test {
            val failed = awaitItemUntil { it.error != null }
            assertEquals(ConnectionError.NO_CONNECTION, failed.error)
            assertTrue(failed.terms.isEmpty())
            assertFalse(failed.loading)

            service.failWithIo = false
            viewModel.onIntent(CatalogIntent.Retry)
            val loaded = awaitItemUntil { it.terms.contains("Tequila") && it.error == null }
            assertFalse(loaded.loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun refreshFailure_whileOnline_isServerUnreachable() = runTest {
        service.failWithIo = true
        viewModel = catalogViewModel(NetworkMonitor.forTests(online = true))

        viewModel.state.test {
            assertEquals(ConnectionError.SERVER_UNREACHABLE, awaitItemUntil { it.error != null }.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun catalogViewModel(monitor: NetworkMonitor): CatalogViewModel {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val database = freshDatabase()
        return CatalogViewModel(
            DrinkRepository(
                database.drinkDao(),
                database.shoppingDao(),
                database.barDao(),
                service,
                context,
            ),
            monitor,
        )
    }
}

private suspend fun <T> app.cash.turbine.ReceiveTurbine<T>.awaitItemUntil(predicate: (T) -> Boolean): T {
    while (true) {
        val item = awaitItem()
        if (predicate(item)) return item
    }
}
