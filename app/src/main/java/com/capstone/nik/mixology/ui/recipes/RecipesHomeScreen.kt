package com.capstone.nik.mixology.ui.recipes

import androidx.compose.ui.semantics.Role
import com.capstone.nik.mixology.ui.components.ScrollToTopOnReselect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.outlined.Link
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.ui.components.DrinkImage
import com.capstone.nik.mixology.ui.components.EmptyState
import com.capstone.nik.mixology.ui.components.LocalCollapsingHeader
import com.capstone.nik.mixology.ui.components.collapsingHeaderScroll
import com.capstone.nik.mixology.ui.mvi.CollectMviEffects
import java.util.Locale
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import com.capstone.nik.mixology.ui.components.SkeletonBlock
import com.capstone.nik.mixology.ui.components.skeletonPulse
import androidx.compose.ui.semantics.clearAndSetSemantics

@Composable
fun RecipesHomeRoute(
    onDrinkClick: (Drink) -> Unit,
    onAddRecipe: () -> Unit,
    onSeeAllRecipes: () -> Unit,
    onSeeAllSaved: () -> Unit,
    onImportRecipe: () -> Unit = {},
    viewModel: RecipesHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectMviEffects(viewModel.effects) { effect ->
        when (effect) {
            is RecipesHomeEffect.OpenDrink -> onDrinkClick(effect.drink)
            RecipesHomeEffect.OpenEditor -> onAddRecipe()
            RecipesHomeEffect.OpenImport -> onImportRecipe()
            RecipesHomeEffect.OpenMyRecipes -> onSeeAllRecipes()
            RecipesHomeEffect.OpenSaved -> onSeeAllSaved()
        }
    }
    RecipesHomeScreen(state = state, onIntent = viewModel::onIntent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipesHomeScreen(
    state: RecipesHomeUiState,
    onIntent: (RecipesHomeIntent) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { onIntent(RecipesHomeIntent.Refresh) },
        modifier = Modifier.fillMaxSize().testTag("recipes_home"),
    ) {
        when {
            state.isEmpty && (state.loading || !state.loaded) -> RecipesHomeSkeleton(
                modifier = Modifier.testTag("recipes_home_loading"),
            )
            state.isEmpty && state.error != null -> EmptyState(
                icon = Icons.Outlined.CloudOff,
                title = stringResource(R.string.recipes_home_error),
                body = state.error.takeIf { it.isNotBlank() },
                modifier = Modifier.align(Alignment.Center),
                action = {
                    TextButton(onClick = { onIntent(RecipesHomeIntent.Retry) }) {
                        Text(stringResource(R.string.action_retry))
                    }
                },
            )
            state.showEmpty -> EmptyState(
                icon = Icons.Outlined.MenuBook,
                title = stringResource(R.string.recipes_home_empty_title),
                body = stringResource(R.string.recipes_home_empty_body),
                modifier = Modifier.align(Alignment.Center).testTag("recipes_home_empty"),
                action = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(onClick = { onIntent(RecipesHomeIntent.AddRecipe) }) {
                            Text(stringResource(R.string.recipes_home_create))
                        }
                        ImportFromLinkButton(onClick = { onIntent(RecipesHomeIntent.ImportRecipe) })
                    }
                },
            )
            else -> RecipesHomeContent(state = state, onIntent = onIntent)
        }
    }
}

@Composable
private fun RecipesHomeContent(
    state: RecipesHomeUiState,
    onIntent: (RecipesHomeIntent) -> Unit,
) {
    val slides = remember(state.bar) { heroSlides(state.bar) }
    val featured = remember(state.mine, state.saved) { featuredDrink(state.mine + state.saved) }
    // Cut once per list, so a section card skips when its rows haven't changed.
    val mineRows = remember(state.mine) { state.mine.take(RECIPES_HOME_ROW_LIMIT) }
    val savedRows = remember(state.saved) { state.saved.take(RECIPES_HOME_ROW_LIMIT) }
    val listState = rememberLazyListState()
    ScrollToTopOnReselect(listState)
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .collapsingHeaderScroll(LocalCollapsingHeader.current)
            .testTag("recipes_home_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.error != null) {
            item(key = "error", contentType = "error") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = state.error.ifBlank { stringResource(R.string.recipes_home_error) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onIntent(RecipesHomeIntent.Retry) }) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }
        if (slides.isNotEmpty()) {
            item(key = "hero", contentType = "carousel") {
                RecipeHeroCarousel(slides = slides, onOpen = { onIntent(RecipesHomeIntent.OpenDrink(it)) })
            }
        } else {
            featured?.let { drink ->
                item(key = "hero", contentType = "hero") {
                    RecipeHeroCard(drink = drink, onClick = { onIntent(RecipesHomeIntent.OpenDrink(drink)) })
                }
            }
        }
        item(key = "mine", contentType = "section") {
            RecipeSectionCard(
                title = stringResource(R.string.my_recipes_title),
                drinks = mineRows,
                onSeeAll = if (state.mine.isEmpty()) null else ({ onIntent(RecipesHomeIntent.SeeAllRecipes) }),
                onOpen = { onIntent(RecipesHomeIntent.OpenDrink(it)) },
                testTag = "recipes_home_mine",
            ) {
                if (state.mine.isEmpty()) {
                    OutlinedButton(
                        onClick = { onIntent(RecipesHomeIntent.AddRecipe) },
                        modifier = Modifier.fillMaxWidth().testTag("recipes_home_create"),
                    ) {
                        Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.recipes_home_create))
                    }
                    ImportFromLinkButton(
                        onClick = { onIntent(RecipesHomeIntent.ImportRecipe) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }
        }
        if (state.saved.isNotEmpty()) {
            item(key = "saved", contentType = "section") {
                RecipeSectionCard(
                    title = stringResource(R.string.nav_bottom_saved),
                    drinks = savedRows,
                    onSeeAll = { onIntent(RecipesHomeIntent.SeeAllSaved) },
                    onOpen = { onIntent(RecipesHomeIntent.OpenDrink(it)) },
                    testTag = "recipes_home_saved",
                )
            }
        }
    }
}

@Composable
private fun RecipeHeroCarousel(slides: List<HeroSlide>, onOpen: (Drink) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val reserveMissing = remember(slides) {
        slides.any { it is HeroSlide.Almost && missingSummary(it.missing).isNotEmpty() }
    }
    val reserveSummary = remember(slides) { slides.any { ingredientSummary(it.drink).isNotEmpty() } }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // The pager sizes each page on its own, so slides with a missing line would make the
        // carousel jump. One undrawn stand-in, with a 4:3 photo space and every line any slide
        // shows, sets the box to the tallest card; each real card fills its page, and its
        // photo takes whatever the text doesn't use.
        Box(modifier = Modifier.fillMaxWidth()) {
            HeroCardSizer(reserveMissing = reserveMissing, reserveSummary = reserveSummary)
            HorizontalPager(
                state = pagerState,
                pageSpacing = 12.dp,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.matchParentSize().testTag("recipes_home_hero_pager"),
            ) { page ->
                HeroSlideCard(
                    slide = slides[page],
                    onOpen = onOpen,
                    modifier = Modifier.fillMaxHeight().testTag("recipes_home_hero"),
                    fillHeight = true,
                )
            }
        }
        if (slides.size >= 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(slides.size) { index ->
                    val selected = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(if (selected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSlideCard(
    slide: HeroSlide,
    onOpen: (Drink) -> Unit,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    when (slide) {
        is HeroSlide.CanMake -> RecipeHeroCard(
            drink = slide.drink,
            onClick = { onOpen(slide.drink) },
            badge = stringResource(R.string.recipes_home_hero_can_make),
            modifier = modifier,
            fillHeight = fillHeight,
        )
        is HeroSlide.Almost -> {
            val missing = remember(slide.missing) { missingSummary(slide.missing) }
            RecipeHeroCard(
                drink = slide.drink,
                onClick = { onOpen(slide.drink) },
                badge = stringResource(R.string.recipes_home_hero_almost),
                missing = missing.takeIf { it.isNotEmpty() }
                    ?.let { stringResource(R.string.recipes_home_hero_missing, it) },
                modifier = modifier,
                fillHeight = fillHeight,
            )
        }
    }
}

@Composable
private fun RecipeHeroCard(
    drink: Drink,
    onClick: () -> Unit,
    badge: String? = null,
    missing: String? = null,
    modifier: Modifier = Modifier.testTag("recipes_home_hero"),
    /** In the carousel: fill the page's height, giving the photo whatever the text doesn't use. */
    fillHeight: Boolean = false,
) {
    val meta = drinkMeta(drink)
    // A bar slide shows CAN MAKE or ALMOST, plus YOUR RECIPE when it's one of the user's own;
    // otherwise YOUR RECIPE or the drink's category.
    val yours = if (drink.isUserRecipe) stringResource(R.string.recipes_home_tag_yours) else null
    val tags = remember(badge, yours, drink.category) {
        when {
            badge != null -> listOfNotNull(badge, yours)
            yours != null -> listOf(yours)
            else -> listOfNotNull(drink.category?.trim()?.takeIf { it.isNotEmpty() })
        }
    }
    val summary = remember(drink) { ingredientSummary(drink) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = if (fillHeight) Modifier.fillMaxHeight() else Modifier) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillHeight) Modifier.weight(1f) else Modifier.aspectRatio(4f / 3f)),
            ) {
                DrinkImage(url = drink.thumbUrl, modifier = Modifier.fillMaxSize())
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            HeroCardText(tags = tags, name = drink.name, missing = missing, summary = summary)
        }
    }
}

/** A hero card's text: its tags, then one line each for the name, what's missing and the ingredients. */
@Composable
private fun HeroCardText(tags: List<String>, name: String, missing: String?, summary: String) {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (tags.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { tag ->
                    Text(
                        text = tag.uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (missing != null) {
            Text(
                text = missing,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (summary.isNotEmpty()) {
            Text(
                text = "$summary.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Takes the room of the tallest carousel card without drawing: a 4:3 photo space over the same
 * text block the cards use, so it follows the font scale. Every carousel card has a tag.
 */
@Composable
private fun HeroCardSizer(reserveMissing: Boolean, reserveSummary: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawWithContent {}
            .clearAndSetSemantics {},
    ) {
        Spacer(Modifier.fillMaxWidth().aspectRatio(4f / 3f))
        HeroCardText(
            tags = HeroSizerTags,
            name = " ",
            missing = if (reserveMissing) " " else null,
            summary = if (reserveSummary) " " else "",
        )
    }
}

private val HeroSizerTags = listOf(" ")

/** Stands in for the loaded page while it loads: the hero card, then a card of recipe rows. */
@Composable
private fun RecipesHomeSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
            .skeletonPulse()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBlock(
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
            shape = RoundedCornerShape(24.dp),
        )
        SkeletonBlock(Modifier.size(140.dp, 20.dp), RoundedCornerShape(8.dp))
        repeat(RECIPES_HOME_ROW_LIMIT) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SkeletonBlock(Modifier.size(52.dp), RoundedCornerShape(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBlock(Modifier.size(160.dp, 16.dp), RoundedCornerShape(8.dp))
                    SkeletonBlock(Modifier.size(96.dp, 12.dp), RoundedCornerShape(8.dp))
                }
            }
        }
    }
}

@Composable
private fun RecipeSectionCard(
    title: String,
    drinks: List<Drink>,
    onSeeAll: (() -> Unit)?,
    onOpen: (Drink) -> Unit,
    testTag: String,
    footer: @Composable () -> Unit = {},
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().testTag(testTag),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (onSeeAll != null) {
                    TextButton(onClick = onSeeAll, modifier = Modifier.testTag("${testTag}_see_all")) {
                        Text(stringResource(R.string.action_see_all))
                    }
                }
            }
            drinks.forEachIndexed { index, drink ->
                if (index > 0) HorizontalDivider()
                RecipeRow(drink = drink, onClick = { onOpen(drink) })
            }
            footer()
            Spacer(Modifier.size(4.dp))
        }
    }
}

@Composable
private fun RecipeRow(drink: Drink, onClick: () -> Unit) {
    val meta = drinkMeta(drink)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag("recipes_home_row_${drink.id}"),
    ) {
        DrinkImage(
            url = drink.thumbUrl,
            contentDescription = null,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = drink.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "4 ingredients · Highball glass", leaving out whatever the drink doesn't have. */
@Composable
private fun drinkMeta(drink: Drink): String {
    val resources = LocalContext.current.resources
    // Built again when the drink or the configuration (and so the language) changes.
    val configuration = LocalConfiguration.current
    return remember(drink, resources, configuration) {
        val count = drink.ingredients.size
        buildList {
            if (count > 0) add(resources.getQuantityString(R.plurals.recipes_home_ingredients, count, count))
            drink.glass?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        }.joinToString(" · ")
    }
}

@Composable
private fun ImportFromLinkButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier.testTag("recipes_home_import")) {
        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.recipe_import_from_link))
    }
}
