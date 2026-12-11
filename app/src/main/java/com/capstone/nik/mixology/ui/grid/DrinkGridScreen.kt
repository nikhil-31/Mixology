package com.capstone.nik.mixology.ui.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.capstone.nik.mixology.Network.ConnectionError
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkFilter
import com.capstone.nik.mixology.ui.components.ConnectionErrorState
import com.capstone.nik.mixology.ui.components.DrinkCard
import com.capstone.nik.mixology.ui.components.DrinkGridSkeleton
import com.capstone.nik.mixology.ui.components.DrinkListItem
import com.capstone.nik.mixology.ui.components.DrinkResultsHeader
import com.capstone.nik.mixology.ui.components.DrinkResultsNoMatches
import com.capstone.nik.mixology.ui.components.EmptyState
import com.capstone.nik.mixology.ui.components.SavedDrinkCardAspectRatio
import com.capstone.nik.mixology.ui.components.LocalCollapsingHeader
import com.capstone.nik.mixology.ui.components.bleedHorizontally
import com.capstone.nik.mixology.ui.components.collapsingHeaderScroll
import com.capstone.nik.mixology.ui.mvi.CollectMviEffects

@Composable
fun DrinkGridRoute(
    filter: DrinkFilter,
    snackbarHostState: SnackbarHostState,
    onDrinkClick: (Drink) -> Unit,
    viewModel: DrinkGridViewModel = hiltViewModel(key = filter.name),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(filter) {
        viewModel.onIntent(DrinkGridIntent.Bind(filter))
    }
    CollectMviEffects(viewModel.effects) { effect ->
        when (effect) {
            is DrinkGridEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.text)
            is DrinkGridEffect.ShowMessageRes -> snackbarHostState.showSnackbar(context.getString(effect.resId))
            is DrinkGridEffect.OpenDrink -> onDrinkClick(effect.drink)
            is DrinkGridEffect.Unsaved -> {
                val result = snackbarHostState.showSnackbar(
                    message = context.getString(R.string.saved_removed, effect.drink.name),
                    actionLabel = context.getString(R.string.action_undo),
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.onIntent(DrinkGridIntent.UndoUnsave(effect.drink))
                }
            }
        }
    }

    DrinkGridScreen(
        filter = filter,
        drinks = state.drinks,
        listView = state.listView,
        query = state.query,
        onQueryChanged = { viewModel.onIntent(DrinkGridIntent.QueryChanged(it)) },
        onDrinkClick = { viewModel.onIntent(DrinkGridIntent.OpenDrink(it)) },
        onToggleSaved = { viewModel.onIntent(DrinkGridIntent.ToggleSaved(it)) },
        onToggleListView = { viewModel.onIntent(DrinkGridIntent.ToggleListView) },
        loading = state.loading,
        connectionError = state.connectionError,
        failed = state.failed,
        onRetry = { viewModel.onIntent(DrinkGridIntent.Retry) },
        refreshing = state.refreshing,
        onRefresh = { viewModel.onIntent(DrinkGridIntent.Refresh) },
        onSwipeUnsave = { viewModel.onIntent(DrinkGridIntent.SwipeUnsave(it)) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrinkGridScreen(
    filter: DrinkFilter,
    drinks: List<Drink>,
    onDrinkClick: (Drink) -> Unit,
    onToggleSaved: (Drink) -> Unit,
    listView: Boolean = false,
    onToggleListView: () -> Unit = {},
    query: String = "",
    onQueryChanged: (String) -> Unit = {},
    loading: Boolean = false,
    connectionError: ConnectionError? = null,
    failed: Boolean = false,
    onRetry: () -> Unit = {},
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    /** A swipe on a Saved row; the route offers Undo. */
    onSwipeUnsave: (Drink) -> Unit = onToggleSaved,
) {
    val saved = filter.showEmptySaved
    val visible = remember(saved, drinks, query) { if (saved) filterSavedDrinks(drinks, query) else drinks }
    val emptySaved = saved && drinks.isEmpty()
    val noMatches = saved && drinks.isNotEmpty() && visible.isEmpty()
    val showList = saved && listView
    val count = if (drinks.isEmpty()) null else pluralStringResource(R.plurals.saved_count, drinks.size, drinks.size)
    // Saved's search field and toggle lead the list, so they scroll away with the drinks.
    val header: @Composable (Modifier) -> Unit = { modifier ->
        DrinkResultsHeader(
            query = query,
            onQueryChanged = onQueryChanged,
            listView = listView,
            onToggleListView = onToggleListView,
            label = count,
            modifier = modifier,
        )
    }
    val collapsingHeader = LocalCollapsingHeader.current
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            emptySaved -> Column(modifier = Modifier.fillMaxSize()) {
                header(Modifier)
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = stringResource(R.string.saved_empty_title),
                        body = stringResource(R.string.saved_empty_body),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
            // Loading and errors only take the screen while there is nothing cached to show.
            !saved && drinks.isEmpty() && connectionError != null -> Box(modifier = Modifier.fillMaxSize()) {
                ConnectionErrorState(
                    error = connectionError,
                    onRetry = onRetry,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            !saved && drinks.isEmpty() && failed -> Box(modifier = Modifier.fillMaxSize()) {
                EmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(R.string.network_error),
                    modifier = Modifier.align(Alignment.Center).testTag("drink_grid_error"),
                    action = {
                        TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                    },
                )
            }
            // Only the grid loads from the network (Saved is local), so the placeholder is always a grid.
            !saved && drinks.isEmpty() && loading -> DrinkGridSkeleton(
                modifier = Modifier.clipToBounds().testTag("drink_grid_loading"),
                minCellSize = GridMinCell,
            )
            showList -> LazyColumn(
                modifier = Modifier.fillMaxSize().collapsingHeaderScroll(collapsingHeader),
                contentPadding = PaddingValues(bottom = 50.dp),
            ) {
                item(key = HEADER_KEY, contentType = "header") { header(Modifier) }
                if (noMatches) {
                    item(key = NO_MATCHES_KEY, contentType = "no_matches") { DrinkResultsNoMatches() }
                }
                lazyListItems(visible, key = { it.id }, contentType = { "drink" }) { item ->
                    SwipeUnsaveRow(
                        drink = item,
                        onDrinkClick = onDrinkClick,
                        onToggleSaved = onToggleSaved,
                        onSwipeUnsave = onSwipeUnsave,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = GridMinCell),
                modifier = Modifier.fillMaxSize().collapsingHeaderScroll(collapsingHeader),
                contentPadding = PaddingValues(GridGutter, GridGutter, GridGutter, 50.dp),
                horizontalArrangement = Arrangement.spacedBy(GridGutter),
                verticalArrangement = Arrangement.spacedBy(GridGutter),
            ) {
                if (saved) {
                    item(key = HEADER_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                        header(Modifier.bleedHorizontally(GridGutter))
                    }
                }
                if (noMatches) {
                    item(key = NO_MATCHES_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = "no_matches") {
                        DrinkResultsNoMatches()
                    }
                }
                items(visible, key = { it.id }, contentType = { "drink" }) { item ->
                    DrinkCard(
                        item = item,
                        onClick = { onDrinkClick(item) },
                        onToggleSaved = { onToggleSaved(item) },
                        modifier = Modifier.fillMaxWidth().animateItem(),
                        posterAspectRatio = if (saved) SavedDrinkCardAspectRatio else 1f,
                    )
                }
            }
        }
    }
}

private val GridGutter = 6.dp
// Two columns still fit a 320dp screen with the gutters.
private val GridMinCell = 150.dp
private const val HEADER_KEY = "saved_header"
private const val NO_MATCHES_KEY = "saved_no_matches"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeUnsaveRow(
    drink: Drink,
    onDrinkClick: (Drink) -> Unit,
    onToggleSaved: (Drink) -> Unit,
    onSwipeUnsave: (Drink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart && drink.saved) {
                onSwipeUnsave(drink)
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            // Only reveal the delete affordance while the row is being swiped.
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.content_desc_unsave_cocktail),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        },
    ) {
        // Opaque so the swipe background never shows through the row.
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            DrinkListItem(
                drink = drink,
                onDrinkClick = onDrinkClick,
                onToggleSaved = onToggleSaved,
            )
        }
    }
}
