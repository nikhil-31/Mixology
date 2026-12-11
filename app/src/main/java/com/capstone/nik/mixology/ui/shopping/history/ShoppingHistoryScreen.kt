package com.capstone.nik.mixology.ui.shopping.history

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.data.ShoppingTrip
import com.capstone.nik.mixology.data.ShoppingTripItem
import com.capstone.nik.mixology.ui.components.EmptyState
import com.capstone.nik.mixology.ui.mvi.CollectMviEffects
import com.capstone.nik.mixology.ui.shopping.MeasureChip
import java.util.Date

@Composable
fun ShoppingHistoryRoute(
    onBack: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    viewModel: ShoppingHistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val refreshFailed = stringResource(R.string.refresh_failed)
    CollectMviEffects(viewModel.effects) { effect ->
        when (effect) {
            ShoppingHistoryEffect.RefreshFailed -> snackbarHostState.showSnackbar(refreshFailed)
        }
    }
    ShoppingHistoryScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onOpenTrip = onOpenTrip,
        onDelete = { viewModel.onIntent(ShoppingHistoryIntent.Delete(it)) },
        onRefresh = { viewModel.onIntent(ShoppingHistoryIntent.Refresh) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingHistoryScreen(
    state: ShoppingHistoryUiState,
    onBack: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onRefresh: () -> Unit,
    nowMillis: Long = System.currentTimeMillis(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTitle(stringResource(R.string.shopping_history), onBack, "shopping_history_back") },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            // Regrouped when the trips change or the day rolls over, not on every pass.
            val today = startOfDay(nowMillis)
            val groups = remember(state.trips, today) { groupTripsByDay(state.trips, today) }
            val formats = rememberTripFormats()
            if (state.loaded && groups.isEmpty()) {
                HistoryEmpty()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("shopping_history_list"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    groups.forEach { group ->
                        item(key = "day-${group.trips.first().id}", contentType = "day") {
                            DayHeader(group.day, formats, Modifier.animateItem())
                        }
                        items(group.trips, key = { it.id }, contentType = { "trip" }) { trip ->
                            SwipeToDelete(onDelete = { onDelete(trip.id) }, modifier = Modifier.animateItem()) {
                                TripRow(trip = trip, formats = formats, onClick = { onOpenTrip(trip.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShoppingTripRoute(
    id: Long,
    onBack: () -> Unit,
    viewModel: ShoppingHistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ShoppingTripScreen(trip = state.trip(id), loaded = state.loaded, onBack = onBack)
}

@Composable
fun ShoppingTripScreen(trip: ShoppingTrip?, loaded: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val formats = rememberTripFormats()
    val at = trip?.at
    val title = remember(at, formats, context) {
        if (at == null) {
            ""
        } else {
            val date = Date(at)
            "${DateFormat.getMediumDateFormat(context).format(date)}, ${formats.time.format(date)}"
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTitle(title, onBack, "shopping_trip_back") },
    ) { padding ->
        if (trip == null) {
            if (loaded) {
                Text(
                    text = stringResource(R.string.history_trip_missing),
                    modifier = Modifier.padding(padding).padding(24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        // Added to the bar first, then the rest, each A–Z.
        val (added, bought) = remember(trip.items) {
            val (inBar, rest) = trip.items.partition { it.addedToBar }
            inBar.sortedBy { it.name.lowercase() } to rest.sortedBy { it.name.lowercase() }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("shopping_trip"),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "summary", contentType = "summary") {
                Text(
                    text = tripSummary(trip),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (added.isNotEmpty()) {
                item(key = "added", contentType = "title") { SectionTitle(stringResource(R.string.history_added_to_bar)) }
                items(added, key = { "a-${it.drinkId}-${it.name}" }, contentType = { "item" }) { TripItemRow(it) }
            }
            if (bought.isNotEmpty()) {
                item(key = "bought", contentType = "title") { SectionTitle(stringResource(R.string.history_bought)) }
                items(bought, key = { "b-${it.drinkId}-${it.name}" }, contentType = { "item" }) { TripItemRow(it) }
            }
        }
    }
}

/** The device's time and long date formats, fetched once for the screen rather than per row. */
private class TripFormats(val time: java.text.DateFormat, val longDate: java.text.DateFormat)

@Composable
private fun rememberTripFormats(): TripFormats {
    val context = LocalContext.current
    // The configuration is a key so a locale change is picked up.
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        TripFormats(DateFormat.getTimeFormat(context), DateFormat.getLongDateFormat(context))
    }
}

@Composable
private fun tripSummary(trip: ShoppingTrip): String {
    val items = pluralStringResource(R.plurals.history_trip_items, trip.items.size, trip.items.size)
    return if (trip.addedCount > 0) {
        "$items · " + pluralStringResource(R.plurals.history_trip_added, trip.addedCount, trip.addedCount)
    } else {
        items
    }
}

@Composable
private fun BackTitle(title: String, onBack: () -> Unit, tag: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag(tag)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.content_desc_up_navigation),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DayHeader(day: TripDay, formats: TripFormats, modifier: Modifier = Modifier) {
    val text = when (day) {
        TripDay.Today -> stringResource(R.string.history_today)
        TripDay.Yesterday -> stringResource(R.string.history_yesterday)
        is TripDay.On -> remember(day, formats) { formats.longDate.format(Date(day.startMillis)) }
    }
    SectionTitle(text, modifier)
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun TripRow(trip: ShoppingTrip, formats: TripFormats, onClick: () -> Unit) {
    val time = remember(trip.at, formats) { formats.time.format(Date(trip.at)) }
    val names = remember(trip.items) { trip.items.joinToString(", ") { it.name } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("trip_${trip.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = time,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = tripSummary(trip),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = names,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    HorizontalDivider(modifier = Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
}

@Composable
private fun TripItemRow(item: ShoppingTripItem) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (item.addedToBar) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            item.drinkName?.takeIf { it.isNotBlank() }?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        // The same chip the live list shows amounts in.
        item.measure?.takeIf { it.isNotBlank() }?.let { MeasureChip(it) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        val label = stringResource(R.string.history_delete)
        Box(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .semantics { customActions = listOf(CustomAccessibilityAction(label) { onDelete(); true }) },
        ) { content() }
    }
}

@Composable
private fun HistoryEmpty() {
    // Scrollable so pull-to-refresh still works with no trips.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("shopping_history_empty"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(
            icon = Icons.Outlined.History,
            title = stringResource(R.string.history_empty_title),
            body = stringResource(R.string.history_empty),
        )
    }
}
