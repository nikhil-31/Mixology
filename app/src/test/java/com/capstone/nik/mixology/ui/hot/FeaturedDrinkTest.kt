package com.capstone.nik.mixology.ui.hot

import android.app.Application
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class FeaturedDrinkTest {

    @Test
    fun featuredDrink_prefersLatestRecentlyViewed() {
        val recent = Drink("1", "Negroni", "")
        val firstRail = Drink("2", "Mojito", "")
        val featured = featuredDrink(
            listOf(
                HotCategory(DrinkFilter.RECENTLY_VIEWED, listOf(recent)),
                HotCategory(DrinkFilter.GIN, listOf(firstRail)),
            ),
        )
        assertEquals("1", featured?.id)
    }

    @Test
    fun featuredDrink_fallsBackToFirstRail() {
        val firstRail = Drink("2", "Mojito", "")
        assertEquals("2", featuredDrink(listOf(HotCategory(DrinkFilter.GIN, listOf(firstRail))))?.id)
        assertNull(featuredDrink(emptyList()))
    }

    @Test
    fun hotLayout_skipsTheHeroInTheRecentRail() {
        val recent = listOf(Drink("1", "Negroni", ""), Drink("3", "Daiquiri", ""))
        val rail = listOf(Drink("2", "Mojito", ""))
        val layout = hotLayout(
            listOf(
                HotCategory(DrinkFilter.RECENTLY_VIEWED, recent),
                HotCategory(DrinkFilter.GIN, rail),
            ),
        )
        assertEquals("1", layout.featured?.id)
        assertTrue(layout.fromRecent)
        assertEquals(listOf("3"), layout.rails.first().drinks.map { it.id })
        assertEquals(2, layout.rails.size)
    }

    @Test
    fun hotLayout_dropsARecentRailThatOnlyHadTheHero() {
        val layout = hotLayout(
            listOf(
                HotCategory(DrinkFilter.RECENTLY_VIEWED, listOf(Drink("1", "Negroni", ""))),
                HotCategory(DrinkFilter.GIN, listOf(Drink("2", "Mojito", ""))),
            ),
        )
        assertEquals(listOf(DrinkFilter.GIN), layout.rails.map { it.filter })
    }

    @Test
    fun hotLayout_withoutRecent_keepsEveryRail() {
        val layout = hotLayout(listOf(HotCategory(DrinkFilter.GIN, listOf(Drink("2", "Mojito", "")))))
        assertFalse(layout.fromRecent)
        assertEquals("2", layout.featured?.id)
        assertEquals(listOf("2"), layout.rails.single().drinks.map { it.id })
    }
}
