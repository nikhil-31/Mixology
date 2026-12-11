package com.capstone.nik.mixology.ui.shopping

import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import com.capstone.nik.mixology.ui.components.ScrollToTopOnReselect
import androidx.compose.foundation.lazy.rememberLazyListState
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.capstone.nik.mixology.ui.bar.aisleIcon
import com.capstone.nik.mixology.ui.bar.barCategoryLabel
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.capstone.nik.mixology.Activities.ActivityMain
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.ShoppingItemEntity
import com.capstone.nik.mixology.data.ShoppingSection
import com.capstone.nik.mixology.ui.components.DrinkImage
import com.capstone.nik.mixology.ui.components.EmptyState
import com.capstone.nik.mixology.ui.components.LocalCollapsingHeader
import com.capstone.nik.mixology.ui.components.collapsingHeaderScroll
import com.capstone.nik.mixology.ui.mvi.CollectMviEffects

@Composable
fun ShoppingRoute(
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onDrinkClick: (Drink) -> Unit = {},
    onFindRecipe: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    viewModel: ShoppingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Read by onShare when it's tapped, so the callback isn't a new one for every state.
    val latestState = rememberUpdatedState(state)
    val context = LocalContext.current
    val undoLabel = stringResource(R.string.shopping_undo)
    val otherLabel = stringResource(R.string.shopping_other)
    val shareTitle = stringResource(R.string.shopping_share)

    CollectMviEffects(viewModel.effects) { effect ->
        when (effect) {
            is ShoppingEffect.ShowUndo -> {
                val count = effect.count
                val message = if (count == null) {
                    context.getString(effect.messageRes)
                } else {
                    context.resources.getQuantityString(effect.messageRes, count, count)
                }
                // A newer removal replaces the older prompt, so Undo always means the latest one.
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.onIntent(ShoppingIntent.Undo)
            }
            is ShoppingEffect.ShowMessage -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(context.getString(effect.messageRes))
            }
        }
    }

    ShoppingScreen(
        state = state,
        onToggle = { viewModel.onIntent(ShoppingIntent.Toggle(it)) },
        onRemove = { viewModel.onIntent(ShoppingIntent.Remove(it)) },
        onClearChecked = { viewModel.onIntent(ShoppingIntent.ClearChecked) },
        onByIngredientChange = { viewModel.onIntent(ShoppingIntent.SetByIngredient(it)) },
        onToggleCombined = { viewModel.onIntent(ShoppingIntent.ToggleCombined(it)) },
        onRemoveCombined = { viewModel.onIntent(ShoppingIntent.RemoveCombined(it)) },
        onRemoveDrink = { viewModel.onIntent(ShoppingIntent.RemoveDrink(it)) },
        onDrinkClick = onDrinkClick,
        onRefresh = { viewModel.onIntent(ShoppingIntent.Refresh) },
        onFindRecipe = onFindRecipe,
        onOpenReview = { viewModel.onIntent(ShoppingIntent.OpenReview) },
        onDismissReview = { viewModel.onIntent(ShoppingIntent.DismissReview) },
        onSkipReview = { viewModel.onIntent(ShoppingIntent.SkipReview) },
        onOpenHistory = onOpenHistory,
        onToggleReviewRow = { viewModel.onIntent(ShoppingIntent.ToggleReviewRow(it)) },
        onConfirmReview = { viewModel.onIntent(ShoppingIntent.ConfirmReview) },
        onAddItem = { viewModel.onIntent(ShoppingIntent.AddItem(it)) },
        onRemoveOwned = { viewModel.onIntent(ShoppingIntent.RemoveOwned) },
        onCheckDrink = { viewModel.onIntent(ShoppingIntent.CheckDrink(it)) },
        onShare = {
            val current = latestState.value
            shoppingShareText(
                current.sections,
                current.byIngredient,
                otherLabel,
                terms = current.terms,
                aisleLabel = { context.getString(barCategoryLabel(it)) },
            )?.let { text ->
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                val chooser = Intent.createChooser(send, shareTitle)
                // Mixology takes shared text as a recipe to import, which makes no sense for its own list.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    chooser.putExtra(
                        Intent.EXTRA_EXCLUDE_COMPONENTS,
                        arrayOf(ComponentName(context, ActivityMain::class.java)),
                    )
                }
                context.startActivity(chooser)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingScreen(
    state: ShoppingUiState,
    onToggle: (ShoppingItemEntity) -> Unit,
    onRemove: (ShoppingItemEntity) -> Unit,
    onClearChecked: () -> Unit,
    onByIngredientChange: (Boolean) -> Unit = {},
    onToggleCombined: (CombinedShoppingItem) -> Unit = {},
    onRemoveCombined: (CombinedShoppingItem) -> Unit = {},
    onRemoveDrink: (String) -> Unit = {},
    onDrinkClick: (Drink) -> Unit = {},
    onRefresh: () -> Unit = {},
    onFindRecipe: () -> Unit = {},
    onShare: () -> Unit = {},
    onOpenReview: () -> Unit = {},
    onDismissReview: () -> Unit = {},
    onSkipReview: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onToggleReviewRow: (String) -> Unit = {},
    onConfirmReview: () -> Unit = {},
    onAddItem: (String) -> Unit = {},
    onRemoveOwned: () -> Unit = {},
    onCheckDrink: (String) -> Unit = {},
) {
    state.review?.let { review ->
        ShoppingReviewSheet(
            review = review,
            onToggle = onToggleReviewRow,
            onConfirm = onConfirmReview,
            onDismiss = onDismissReview,
            onSkip = onSkipReview,
        )
    }
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        if (!state.loaded) {
            // Read from the device in a moment: an empty-list prompt would only flash.
            Box(modifier = Modifier.fillMaxSize())
        } else if (state.sections.isEmpty()) {
            ShoppingEmpty(onFindRecipe = onFindRecipe, onOpenHistory = onOpenHistory, onAddItem = onAddItem)
        } else {
            var checkedExpanded by rememberSaveable { mutableStateOf(true) }
            // Keyed on what each is derived from, so a state that only differs elsewhere (a
            // refresh, the review sheet) hands the list the same instances and it stays put.
            val owned = remember(state.sections, state.bar) { state.owned }
            val byIngredient = state.byIngredient
            val byAisle = if (byIngredient) remember(state.sections, state.terms) { state.byAisle } else null
            val byDrink = if (byIngredient) null else remember(state.sections) { state.byDrink }
            val total = state.total
            val checkedCount = state.checkedCount
            val listState = rememberLazyListState()
            ScrollToTopOnReselect(listState)
            // The add field stays pinned under the list, above the keyboard when it's open.
            Column(modifier = Modifier.fillMaxSize().imePadding()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .collapsingHeaderScroll(LocalCollapsingHeader.current),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    item(key = "controls", contentType = "controls") {
                        ShoppingControls(
                            byIngredient = byIngredient,
                            total = total,
                            checkedCount = checkedCount,
                            onByIngredientChange = onByIngredientChange,
                            onClearChecked = onClearChecked,
                            onShare = onShare,
                            onDoneShopping = onOpenReview,
                            onOpenHistory = onOpenHistory,
                            ownedCount = owned.size,
                            onRemoveOwned = onRemoveOwned,
                        )
                    }
                    if (byAisle != null) {
                        val aisles = byAisle.aisles
                        val done = byAisle.done
                        // One aisle (often "Other", before the catalog loads) needs no heading.
                        val headed = aisles.size > 1
                        aisles.forEach { aisle ->
                            if (headed) {
                                item(key = "aisle-${aisle.category}", contentType = "header") {
                                    CardSlice(CardPart.Top, Modifier.animateItem()) {
                                        AisleHeader(aisle.category, aisle.rows.size)
                                    }
                                }
                            }
                            combinedRows(aisle.rows, owned, headed, muted = false, onToggleCombined, onRemoveCombined)
                        }
                        if (done.isNotEmpty()) {
                            checkedHeader(done.size, checkedExpanded) { checkedExpanded = !checkedExpanded }
                            if (checkedExpanded) {
                                combinedRows(done, owned, headed = true, muted = true, onToggleCombined, onRemoveCombined)
                            }
                        }
                    } else if (byDrink != null) {
                        val done = byDrink.done
                        byDrink.open.forEach { section ->
                            item(key = "section-${section.drinkId}", contentType = "section") {
                                CardSlice(CardPart.Top, Modifier.animateItem()) {
                                    ShoppingSectionHeader(
                                        section = section,
                                        onDrinkClick = onDrinkClick,
                                        onRemoveDrink = onRemoveDrink,
                                        onCheckDrink = onCheckDrink,
                                    )
                                }
                            }
                            itemsIndexed(
                                section.items,
                                key = { _, item -> item.id },
                                contentType = { _, _ -> "row" },
                            ) { index, item ->
                                CardSlice(rowPart(index, section.items.size, headed = true), Modifier.animateItem()) {
                                    SwipeToRemove(onRemove = { onRemove(item) }, color = cardColor(muted = false)) {
                                        ShoppingRow(
                                            name = item.name,
                                            detail = null,
                                            measure = section.measure(item),
                                            checked = item.checked,
                                            inBar = item.id in owned,
                                            divider = true,
                                            onToggle = { onToggle(item) },
                                        )
                                    }
                                }
                            }
                        }
                        if (done.isNotEmpty()) {
                            checkedHeader(done.size, checkedExpanded) { checkedExpanded = !checkedExpanded }
                            if (checkedExpanded) {
                                itemsIndexed(
                                    done,
                                    key = { _, row -> row.item.id },
                                    contentType = { _, _ -> "row" },
                                ) { index, row ->
                                    CardSlice(rowPart(index, done.size, headed = true), Modifier.animateItem(), muted = true) {
                                        SwipeToRemove(onRemove = { onRemove(row.item) }, color = cardColor(muted = true)) {
                                            ShoppingRow(
                                                name = row.item.name,
                                                detail = row.drinkName,
                                                measure = row.measure,
                                                checked = true,
                                                divider = true,
                                                onToggle = { onToggle(row.item) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                AddItemBar(onAdd = onAddItem)
            }
        }
    }
}

// --- Cards ---------------------------------------------------------------------------------
// A card can't wrap several lazy items, so each item draws its own slice of one: the header is
// the top, rows are the middle, and the last row rounds off the bottom.

internal enum class CardPart { Top, Middle, Bottom, Single }

private val CardRadius = 16.dp

private fun cardShape(part: CardPart): Shape = when (part) {
    CardPart.Top -> RoundedCornerShape(topStart = CardRadius, topEnd = CardRadius)
    CardPart.Middle -> RectangleShape
    CardPart.Bottom -> RoundedCornerShape(bottomStart = CardRadius, bottomEnd = CardRadius)
    CardPart.Single -> RoundedCornerShape(CardRadius)
}

/** Where row [index] of [count] sits in its card; [headed] when a header slice sits above it. */
internal fun rowPart(index: Int, count: Int, headed: Boolean): CardPart {
    val first = index == 0 && !headed
    val last = index == count - 1
    return when {
        first && last -> CardPart.Single
        first -> CardPart.Top
        last -> CardPart.Bottom
        else -> CardPart.Middle
    }
}

/** The card colour; opaque even when muted, so a swipe's red background can't show through. */
@Composable
private fun cardColor(muted: Boolean): Color {
    val colors = MaterialTheme.colorScheme
    return if (muted) colors.surface.copy(alpha = 0.5f).compositeOver(colors.background) else colors.surface
}

@Composable
private fun CardSlice(
    part: CardPart,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val startsCard = part == CardPart.Top || part == CardPart.Single
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = if (startsCard) 12.dp else 0.dp)
            .clip(cardShape(part))
            .background(cardColor(muted)),
    ) { content() }
}

private fun LazyListScope.combinedRows(
    rows: List<CombinedShoppingItem>,
    owned: Set<Long>,
    headed: Boolean,
    muted: Boolean,
    onToggle: (CombinedShoppingItem) -> Unit,
    onRemove: (CombinedShoppingItem) -> Unit,
) {
    itemsIndexed(
        rows,
        key = { _, row -> "combined-${row.key}" },
        contentType = { _, _ -> "row" },
    ) { index, row ->
        CardSlice(rowPart(index, rows.size, headed), Modifier.animateItem(), muted = muted) {
            SwipeToRemove(onRemove = { onRemove(row) }, color = cardColor(muted)) {
                // Several drinks' measures don't add up, so say how many drinks need it instead.
                val drinks = row.drinkNames.size
                ShoppingRow(
                    name = row.name,
                    detail = row.drinkNames.joinToString(" · ").takeIf { it.isNotEmpty() },
                    measure = if (row.measure.isEmpty() && drinks > 1) {
                        pluralStringResource(R.plurals.shopping_drink_count, drinks, drinks)
                    } else {
                        row.measure
                    },
                    checked = row.checked,
                    inBar = row.items.any { it.id in owned },
                    divider = headed || index > 0,
                    onToggle = { onToggle(row) },
                )
            }
        }
    }
}

/** The muted card at the bottom that holds checked items until they're cleared. */
private fun LazyListScope.checkedHeader(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    item(key = "checked-header", contentType = "checked-header") {
        CardSlice(
            part = if (expanded) CardPart.Top else CardPart.Single,
            modifier = Modifier.animateItem(),
            muted = true,
        ) {
            CheckedHeader(count, expanded, onToggle)
        }
    }
}

@Composable
private fun ShoppingControls(
    byIngredient: Boolean,
    total: Int,
    checkedCount: Int,
    onByIngredientChange: (Boolean) -> Unit,
    onClearChecked: () -> Unit,
    onShare: () -> Unit,
    onDoneShopping: () -> Unit,
    onOpenHistory: () -> Unit,
    ownedCount: Int = 0,
    onRemoveOwned: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val allDone = total > 0 && checkedCount == total
    var overflow by remember { mutableStateOf(false) }
    Column(modifier = Modifier.padding(horizontal = 16.dp).padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                SegmentedButton(
                    selected = !byIngredient,
                    onClick = { onByIngredientChange(false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("shopping_by_drink"),
                ) { Text(stringResource(R.string.shopping_by_drink)) }
                SegmentedButton(
                    selected = byIngredient,
                    onClick = { onByIngredientChange(true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("shopping_by_ingredient"),
                ) { Text(stringResource(R.string.shopping_by_ingredient)) }
            }
            IconButton(
                onClick = onShare,
                enabled = !allDone,
                modifier = Modifier.testTag("shopping_share"),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.shopping_share))
            }
            // Shopping history sits in the screen header, next to Settings.
            if (checkedCount > 0) {
                Box {
                    IconButton(onClick = { overflow = true }, modifier = Modifier.testTag("shopping_overflow")) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.shopping_more_options))
                    }
                    DropdownMenu(expanded = overflow, onDismissRequest = { overflow = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.shopping_clear_checked)) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                            onClick = {
                                overflow = false
                                onClearChecked()
                            },
                            modifier = Modifier.testTag("shopping_clear_checked"),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Progress as one pill: the count, then a short bar (or a tick once everything's in).
            Surface(
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                color = colors.surface,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (allDone) {
                            stringResource(R.string.shopping_all_done)
                        } else {
                            pluralStringResource(R.plurals.shopping_progress, total, checkedCount, total)
                        },
                        modifier = Modifier.weight(1f).testTag("shopping_progress"),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (allDone) colors.primary else colors.onSurface,
                    )
                    if (allDone) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = colors.primary,
                        )
                    } else {
                        val progress = if (total == 0) 0f else checkedCount.toFloat() / total
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.width(64.dp),
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    }
                }
            }
            if (checkedCount > 0) {
                // Done shopping reviews what was bought and offers to move it into My Bar.
                FilledTonalButton(onClick = onDoneShopping, modifier = Modifier.testTag("shopping_done")) {
                    Text(stringResource(R.string.shopping_done))
                }
            }
        }
        if (ownedCount > 0) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("shopping_owned_banner"),
                shape = RoundedCornerShape(CardRadius),
                color = colors.secondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = colors.onSecondaryContainer,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.shopping_owned_banner, ownedCount, ownedCount),
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSecondaryContainer,
                    )
                    TextButton(onClick = onRemoveOwned, modifier = Modifier.testTag("shopping_remove_owned")) {
                        Text(stringResource(R.string.shopping_remove_owned))
                    }
                }
            }
        }
    }
}

/** The add field pinned under the list. */
@Composable
private fun AddItemBar(onAdd: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
        shadowElevation = 8.dp,
    ) {
        AddItemField(onAdd = onAdd, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp))
    }
}

/** A field for adding anything to the list (ice, cups, limes), filed under "Other". */
@Composable
private fun AddItemField(onAdd: (String) -> Unit, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) {
            onAdd(text)
            text = ""
        }
    }
    val surface = MaterialTheme.colorScheme.surface
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = modifier.fillMaxWidth().padding(bottom = 4.dp).testTag("shopping_add_field"),
        placeholder = { Text(stringResource(R.string.shopping_add_item_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(CardRadius),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = surface, unfocusedContainerColor = surface),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        trailingIcon = {
            IconButton(
                onClick = submit,
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("shopping_add_button"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.shopping_add_item))
            }
        },
    )
}

/** A round tinted badge holding a card header's icon. */
@Composable
private fun HeaderIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun CountBadge(count: Int) {
    // A bare number means nothing to TalkBack, so it reads "3 left".
    val description = pluralStringResource(R.plurals.shopping_left, count, count)
    Text(
        text = count.toString(),
        modifier = Modifier
            .semantics { contentDescription = description }
            .testTag("shopping_count_badge")
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
            .padding(horizontal = 10.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}

/** Heads one aisle card of the By ingredient list, using My Bar's shelf names. */
@Composable
private fun AisleHeader(category: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
            .semantics(mergeDescendants = true) { heading() }
            .testTag("shopping_aisle_$category"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HeaderIcon(aisleIcon(category))
        Text(
            text = stringResource(barCategoryLabel(category)),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        CountBadge(count)
    }
}

/** Heads the checked card, which can fold away. */
@Composable
private fun CheckedHeader(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(if (expanded) R.string.shopping_hide_checked else R.string.shopping_show_checked)) { onToggle() }
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
            .semantics(mergeDescendants = true) { heading() }
            .testTag("shopping_checked_header"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.shopping_checked_count, count),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // One chevron that turns over as the card opens, instead of swapping icons.
        val rotation = animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            label = "shopping_checked_chevron",
        )
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = null,
            modifier = Modifier.graphicsLayer { rotationZ = rotation.value },
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ShoppingSectionHeader(
    section: ShoppingSection,
    onDrinkClick: (Drink) -> Unit,
    onRemoveDrink: (String) -> Unit,
    onCheckDrink: (String) -> Unit = {},
) {
    val drink = section.drink
    // Open sections only hold what's still to buy.
    val left = section.items.count { !it.checked }
    if (drink == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
                .semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeaderIcon(Icons.Outlined.ShoppingBasket)
            Text(
                text = stringResource(R.string.shopping_other),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            CountBadge(left)
        }
        return
    }
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onDrinkClick(drink) }
            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 8.dp)
            .testTag("shopping_section_${section.drinkId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DrinkImage(
            url = drink.thumb,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp)),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = drink.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.shopping_left, left, left),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.testTag("shopping_section_menu_${section.drinkId}")) {
                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.shopping_more_options))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.shopping_check_all)) },
                    leadingIcon = { Icon(Icons.Outlined.DoneAll, contentDescription = null) },
                    onClick = {
                        menu = false
                        onCheckDrink(section.drinkId)
                    },
                    modifier = Modifier.testTag("shopping_check_all"),
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.shopping_remove_drink)) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                    onClick = {
                        menu = false
                        onRemoveDrink(section.drinkId)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToRemove(
    onRemove: () -> Unit,
    color: Color,
    content: @Composable () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            // The card slice around this clips it, so the red follows the card's corners.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    // The row itself offers Remove to accessibility services.
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        val removeLabel = stringResource(R.string.shopping_remove_item)
        Box(
            Modifier
                .background(color)
                .testTag("shopping_row")
                .semantics {
                    customActions = listOf(CustomAccessibilityAction(removeLabel) { onRemove(); true })
                },
        ) { content() }
    }
}

@Composable
private fun ShoppingRow(
    name: String,
    detail: String?,
    measure: String,
    checked: Boolean,
    onToggle: () -> Unit,
    inBar: Boolean = false,
    divider: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val nameColor by animateColorAsState(
        targetValue = if (checked) colors.onSurfaceVariant.copy(alpha = 0.6f) else colors.onSurface,
        label = "shopping_row_name",
    )
    val showInBar = inBar && !checked
    val tickView = LocalView.current
    Column {
        if (divider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 56.dp, end = 16.dp),
                thickness = 1.dp,
                color = colors.outline.copy(alpha = 0.25f),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // One focusable row for TalkBack, announced as a checkbox, instead of a row plus a box.
                .toggleable(
                    value = checked,
                    role = Role.Checkbox,
                    onValueChange = {
                        // A tick in the hand as the item is crossed off or put back.
                        tickView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggle()
                    },
                )
                .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(end = 16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = nameColor,
                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                )
                // "In your bar" and the drinks it's for share one line.
                if (showInBar || detail != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (showInBar) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.testTag("shopping_in_bar"),
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.primary)
                                Text(
                                    text = stringResource(R.string.shopping_in_bar),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primary,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (detail != null) {
                            if (showInBar) {
                                Text("·", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Text(
                                text = detail,
                                modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (measure.isNotEmpty()) {
                MeasureChip(measure, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** A soft chip with tabular figures so amounts line up down the card. Shopping history uses it too. */
@Composable
internal fun MeasureChip(text: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val base = MaterialTheme.typography.labelLarge
    val style = remember(base) { base.copy(fontFeatureSettings = "tnum") }
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = style,
        color = colors.onSurfaceVariant,
        textAlign = TextAlign.End,
        maxLines = 1,
    )
}

@Composable
private fun ShoppingEmpty(onFindRecipe: () -> Unit, onOpenHistory: () -> Unit, onAddItem: (String) -> Unit = {}) {
    // Scrollable so pull-to-refresh still works on an empty list.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("shopping_empty"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(
            icon = Icons.Outlined.ShoppingCart,
            title = stringResource(R.string.shopping_empty_title),
            body = stringResource(R.string.shopping_empty),
            modifier = Modifier.fillMaxWidth(),
            action = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AddItemField(onAdd = onAddItem, modifier = Modifier.padding(bottom = 12.dp))
                    FilledTonalButton(onClick = onFindRecipe, modifier = Modifier.testTag("shopping_find_recipe")) {
                        Text(stringResource(R.string.shopping_find_recipe))
                    }
                    // With nothing listed there's no menu, so history is offered here too.
                    TextButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.padding(top = 8.dp).testTag("shopping_empty_history"),
                    ) {
                        Text(stringResource(R.string.shopping_history))
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShoppingReviewSheet(
    review: ReviewUi,
    onToggle: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val checkedItems = review.rows.sumOf { it.items.size }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag("shopping_review"),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text(
                text = stringResource(R.string.review_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
            )
            Text(
                text = pluralStringResource(R.plurals.review_subtitle, checkedItems, checkedItems),
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
            items(review.rows, key = { it.key }) { row ->
                ReviewRowItem(row = row, selected = row.key in review.selected, onToggle = { onToggle(row.key) })
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onSkip, modifier = Modifier.testTag("review_not_now")) {
                Text(stringResource(R.string.review_not_now))
            }
            Button(
                onClick = onConfirm,
                enabled = review.canConfirm,
                modifier = Modifier.testTag("review_confirm"),
            ) {
                val adding = review.toAdd.size
                Text(pluralStringResource(R.plurals.review_add, adding, adding))
            }
        }
    }
}

@Composable
private fun ReviewRowItem(row: ReviewRow, selected: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = selected, enabled = !row.inBar, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("review_row_${row.key}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.inBar) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary)
            }
        } else {
            Checkbox(checked = selected, onCheckedChange = null)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (row.inBar) colors.onSurfaceVariant else colors.onSurface,
            )
            val caption = if (row.inBar) {
                stringResource(R.string.review_already_in_bar)
            } else {
                row.drinkNames.joinToString(" · ")
            }
            if (caption.isNotEmpty()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
