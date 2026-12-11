package com.capstone.nik.mixology.ui.grid

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.capstone.nik.mixology.FakeCocktailService
import com.capstone.nik.mixology.MainDispatcherRule
import com.capstone.nik.mixology.Network.ConnectionError
import com.capstone.nik.mixology.Network.NetworkMonitor
import com.capstone.nik.mixology.Network.remoteModel.CocktailDbResponse
import com.capstone.nik.mixology.analytics.AnalyticsTracker
import com.capstone.nik.mixology.analytics.EVENT_REMOVE_FROM_WISHLIST
import com.capstone.nik.mixology.cocktailDrink
import com.capstone.nik.mixology.data.DrinkFilter
import com.capstone.nik.mixology.data.MixologyDatabase
import com.capstone.nik.mixology.repository.DrinkRepository
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class DrinkGridViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: MixologyDatabase
    private val service = FakeCocktailService()
    private lateinit var repository: DrinkRepository
    private lateinit var analytics: AnalyticsTracker
    private lateinit var viewModel: DrinkGridViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("mixology", Context.MODE_PRIVATE)
            .edit()
            .remove("saved_list_view")
            .apply()
        database = Room.inMemoryDatabaseBuilder(context, MixologyDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        repository = DrinkRepository(
            database.drinkDao(),
            database.shoppingDao(),
            database.barDao(),
            service,
            context,
        )
        analytics = AnalyticsTracker.forTests()
        viewModel = DrinkGridViewModel(repository, NetworkMonitor.forTests(), context, analytics)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun bind_loadsCachedFilterDrinks() = runTest {
        service.ingredient = CocktailDbResponse(listOf(cocktailDrink("1", "Gin Fizz")))
        viewModel.onIntent(DrinkGridIntent.Bind(DrinkFilter.GIN))
        viewModel.state.test {
            val loaded = awaitItemUntil { it.drinks.any { drink -> drink.name == "Gin Fizz" } }
            assertEquals("Gin Fizz", loaded.drinks.single().name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun toggleSaved_savesDrinkWithoutMessage() = runTest {
        service.ingredient = CocktailDbResponse(listOf(cocktailDrink("1", "Gin Fizz")))
        viewModel.onIntent(DrinkGridIntent.Bind(DrinkFilter.GIN))
        viewModel.state.test {
            val loaded = awaitItemUntil { it.drinks.isNotEmpty() }
            cancelAndIgnoreRemainingEvents()
            viewModel.effects.test {
                viewModel.onIntent(DrinkGridIntent.ToggleSaved(loaded.drinks.single()))
                expectNoEvents()
            }
        }
        assertTrue(repository.getSavedSync().any { it.id == "1" })
        assertEquals(FirebaseAnalytics.Event.ADD_TO_WISHLIST, analytics.recorded.single().name)
        viewModel.onIntent(DrinkGridIntent.ToggleSaved(loadedDrink(saved = true)))
        assertEquals(
            listOf(FirebaseAnalytics.Event.ADD_TO_WISHLIST, EVENT_REMOVE_FROM_WISHLIST),
            analytics.recorded.map { it.name },
        )
    }

    @Test
    fun aFilterThatCannotLoad_saysSoOnTheScreen_andRetryLoadsIt() = runTest {
        service.failWithIo = true
        viewModel.onIntent(DrinkGridIntent.Bind(DrinkFilter.GIN))
        viewModel.state.test {
            val failed = awaitItemUntil { it.connectionError != null }
            assertEquals(ConnectionError.SERVER_UNREACHABLE, failed.connectionError)
            assertFalse(failed.loading)
            assertTrue(failed.drinks.isEmpty())

            service.failWithIo = false
            service.ingredient = CocktailDbResponse(listOf(cocktailDrink("1", "Gin Fizz")))
            viewModel.onIntent(DrinkGridIntent.Retry)

            val loaded = awaitItemUntil { it.drinks.isNotEmpty() && !it.loading }
            assertNull(loaded.connectionError)
            assertFalse(loaded.failed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRefreshThatFailsOverCachedDrinks_keepsThemAndOnlyShowsAMessage() = runTest {
        service.ingredient = CocktailDbResponse(listOf(cocktailDrink("1", "Gin Fizz")))
        viewModel.onIntent(DrinkGridIntent.Bind(DrinkFilter.GIN))
        viewModel.state.test {
            awaitItemUntil { it.drinks.isNotEmpty() && !it.loading }
            cancelAndIgnoreRemainingEvents()
        }

        service.failWithIo = true
        viewModel.effects.test {
            viewModel.onIntent(DrinkGridIntent.Bind(DrinkFilter.GIN))
            assertTrue(awaitItem() is DrinkGridEffect.ShowMessageRes)
        }
        val state = viewModel.state.value
        assertEquals("Gin Fizz", state.drinks.single().name)
        assertNull(state.connectionError)
        assertFalse(state.failed)
    }

    @Test
    fun openDrink_emitsEffect() = runTest {
        val drink = cocktailDrink("1", "Gin Fizz").toDrink()!!
        viewModel.effects.test {
            viewModel.onIntent(DrinkGridIntent.OpenDrink(drink))
            assertEquals("1", (awaitItem() as DrinkGridEffect.OpenDrink).drink.id)
        }
    }

    @Test
    fun toggleListView_updatesStateAndPersists() = runTest {
        assertTrue(!viewModel.state.value.listView)
        viewModel.onIntent(DrinkGridIntent.ToggleListView)
        assertTrue(viewModel.state.value.listView)
        val context = ApplicationProvider.getApplicationContext<Application>()
        val persisted = context.getSharedPreferences("mixology", Context.MODE_PRIVATE)
            .getBoolean("saved_list_view", false)
        assertTrue(persisted)
    }

    @Test
    fun swipeUnsave_offersUndo_andUndoSavesItAgain() = runTest {
        val drink = loadedDrink(saved = false)
        repository.save(drink)
        assertTrue(repository.getSavedSync().any { it.id == "1" })

        viewModel.effects.test {
            viewModel.onIntent(DrinkGridIntent.SwipeUnsave(drink.copy(saved = true)))
            assertEquals("1", (awaitItem() as DrinkGridEffect.Unsaved).drink.id)
        }
        assertFalse(repository.getSavedSync().any { it.id == "1" })

        viewModel.onIntent(DrinkGridIntent.UndoUnsave(drink.copy(saved = true)))
        assertTrue(repository.getSavedSync().any { it.id == "1" })
        assertEquals(
            listOf(EVENT_REMOVE_FROM_WISHLIST, FirebaseAnalytics.Event.ADD_TO_WISHLIST),
            analytics.recorded.map { it.name },
        )
    }

    @Test
    fun swipeUnsave_ofADrinkThatIsNotSaved_doesNothing() = runTest {
        viewModel.effects.test {
            viewModel.onIntent(DrinkGridIntent.SwipeUnsave(loadedDrink(saved = false)))
            expectNoEvents()
        }
        assertTrue(analytics.recorded.isEmpty())
    }

    @Test
    fun refresh_onACatalogFilter_fetchesAgain_andEndsRefreshing() = runTest {
        service.ingredient = CocktailDbResponse(listOf(cocktailDrink("1", "Gin Fizz")))
        viewModel.onIntent(DrinkGridIntent.Bind(DrinkFilter.GIN))
        viewModel.state.test {
            awaitItemUntil { it.drinks.isNotEmpty() && !it.loading }
            service.ingredient = CocktailDbResponse(
                listOf(cocktailDrink("1", "Gin Fizz"), cocktailDrink("2", "Gin Sour")),
            )
            viewModel.onIntent(DrinkGridIntent.Refresh)
            awaitItemUntil { it.refreshing }
            val refreshed = awaitItemUntil { !it.refreshing && it.drinks.size == 2 }
            assertFalse(refreshed.loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun refresh_onSaved_endsRefreshing() = runTest {
        viewModel.onIntent(DrinkGridIntent.Bind(DrinkFilter.SAVED))
        viewModel.onIntent(DrinkGridIntent.Refresh)
        assertFalse(viewModel.state.value.refreshing)
        assertFalse(viewModel.state.value.loading)
    }

    private fun loadedDrink(saved: Boolean) = cocktailDrink("1", "Gin Fizz").toDrink()!!.copy(saved = saved)
}

private suspend fun <T> app.cash.turbine.ReceiveTurbine<T>.awaitItemUntil(predicate: (T) -> Boolean): T {
    while (true) {
        val item = awaitItem()
        if (predicate(item)) return item
    }
}
