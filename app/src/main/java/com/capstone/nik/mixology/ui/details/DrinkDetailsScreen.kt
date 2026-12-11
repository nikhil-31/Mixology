package com.capstone.nik.mixology.ui.details

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.RemoveShoppingCart
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.ui.components.DrinkHeroImage
import com.capstone.nik.mixology.ui.components.FullscreenImage
import com.capstone.nik.mixology.ui.components.HeroActionButton
import com.capstone.nik.mixology.ui.components.SourceLink
import com.capstone.nik.mixology.ui.components.DrinkHeroOverlap
import com.capstone.nik.mixology.ui.components.RecipeSkeleton
import com.capstone.nik.mixology.ui.components.rememberDrinkHeroViewportHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.capstone.nik.mixology.ui.components.EmptyState
import com.capstone.nik.mixology.ui.components.DrinkImage
import com.capstone.nik.mixology.ui.components.DrinkRecipeBody
import com.capstone.nik.mixology.ui.components.RecipeSectionTitle
import com.capstone.nik.mixology.ui.mvi.CollectMviEffects
import com.capstone.nik.mixology.ui.theme.MixologyDetailsTitle
import com.capstone.nik.mixology.ui.theme.PosterBadge
import androidx.compose.ui.platform.testTag
import java.util.Locale
import com.capstone.nik.mixology.repository.DrinkRating
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Button
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.delay

@Composable
fun DrinkDetailsRoute(
    drink: Drink,
    showUpNavigation: Boolean,
    onBack: () -> Unit,
    onEditRecipe: (String) -> Unit = {},
    viewModel: DrinkDetailsViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    wrapInScaffold: Boolean = true,
    /** The page reaches under the status bar, so the photo starts at the top of the screen. */
    edgeToEdge: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareLabel = stringResource(R.string.detail_share_via)

    LaunchedEffect(drink.id) {
        viewModel.onIntent(DrinkDetailsIntent.Load(drink))
    }
    CollectMviEffects(viewModel.effects) { effect ->
        when (effect) {
            is DrinkDetailsEffect.ShowMessageRes ->
                snackbarHostState.showSnackbar(context.getString(effect.resId))
            is DrinkDetailsEffect.ShareRecipe ->
                context.startActivity(Intent.createChooser(effect.intent, shareLabel))
            is DrinkDetailsEffect.OpenUrl ->
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effect.url)))
            DrinkDetailsEffect.NavigateBack -> onBack()
            is DrinkDetailsEffect.OpenRecipeEditor -> onEditRecipe(effect.recipeId)
        }
    }

    val content: @Composable () -> Unit = {
        DrinkDetailsContent(
            state = state,
            onToggleSaved = { viewModel.onIntent(DrinkDetailsIntent.ToggleSaved) },
            onNotesChanged = { viewModel.onIntent(DrinkDetailsIntent.UpdateNotes(it)) },
            onSaveNotes = { viewModel.onIntent(DrinkDetailsIntent.SaveNotes) },
            onAddToShoppingList = { viewModel.onIntent(DrinkDetailsIntent.AddToShoppingList) },
            onRemoveFromShoppingList = { viewModel.onIntent(DrinkDetailsIntent.RemoveFromShoppingList) },
            onOpenVideo = { viewModel.onIntent(DrinkDetailsIntent.OpenVideo(it)) },
            onRate = { viewModel.onIntent(DrinkDetailsIntent.Rate(it)) },
            onRetry = { viewModel.onIntent(DrinkDetailsIntent.Retry) },
        )
    }

    if (wrapInScaffold) {
        DrinkDetailsScaffold(
            showUpNavigation = showUpNavigation,
            edgeToEdge = edgeToEdge,
            onBack = { viewModel.onIntent(DrinkDetailsIntent.Back) },
            onShare = { viewModel.onIntent(DrinkDetailsIntent.Share) },
            onEdit = if (state.isUserRecipe) {
                { viewModel.onIntent(DrinkDetailsIntent.EditRecipe) }
            } else {
                null
            },
            snackbarHostState = snackbarHostState,
            content = content,
        )
    } else {
        content()
    }
}

@Composable
fun DrinkDetailsScaffold(
    showUpNavigation: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    snackbarHostState: SnackbarHostState,
    content: @Composable () -> Unit,
    edgeToEdge: Boolean = showUpNavigation,
    /** Shown for the user's own recipes. */
    onEdit: (() -> Unit)? = null,
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Box(
                modifier = Modifier.then(
                    if (edgeToEdge) Modifier.navigationBarsPadding() else Modifier,
                ),
            ) {
                content()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (edgeToEdge) Modifier.statusBarsPadding() else Modifier)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showUpNavigation) {
                    HeroActionButton(
                        onClick = onBack,
                        contentDescription = stringResource(R.string.content_desc_up_navigation),
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    )
                }
                Box(Modifier.weight(1f))
                if (onEdit != null) {
                    HeroActionButton(
                        onClick = onEdit,
                        contentDescription = stringResource(R.string.recipe_editor_edit_title),
                        imageVector = Icons.Outlined.Edit,
                    )
                }
                HeroActionButton(
                    onClick = onShare,
                    contentDescription = stringResource(R.string.action_detail_share),
                    imageVector = Icons.Default.Share,
                )
            }
        }
    }
}

@Composable
fun DrinkDetailsContent(
    state: DrinkDetailsUiState,
    onToggleSaved: () -> Unit,
    onNotesChanged: (String) -> Unit = {},
    onSaveNotes: () -> Unit = {},
    onAddToShoppingList: () -> Unit = {},
    onRemoveFromShoppingList: () -> Unit = {},
    onOpenVideo: (String) -> Unit = {},
    onRate: (Int) -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val drink = state.drink
    var fullscreenImage by remember { mutableStateOf(false) }
    val heroViewport = rememberDrinkHeroViewportHeight()
    Box(modifier = Modifier.fillMaxSize()) {
        if (drink != null) {
            // The app draws edge to edge, so the scroll area has to shrink above the keyboard itself.
            Column(modifier = Modifier.imePadding().verticalScroll(rememberScrollState())) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroViewport),
                ) {
                    DrinkHeroImage(
                        url = drink.thumb,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroViewport + DrinkHeroOverlap),
                        onClick = { fullscreenImage = true },
                    )
                }
                if (drink.hasRecipe) {
                    // The two slots capture only values that seldom change, and read the note through
                    // state, so typing in the note recomposes its field and not the recipe.
                    val onShoppingList = state.onShoppingList
                    val video = drink.video
                    val sourceUrl = drink.sourceUrl?.takeIf { state.isUserRecipe }
                    val source = drink.source
                    val rating = state.rating
                    val notes = rememberUpdatedState(drink.notes)
                    val unsavedNote = rememberUpdatedState(state.unsavedNote)
                    DrinkRecipeBody(
                        name = drink.name,
                        alcoholic = drink.alcoholic,
                        glass = drink.glass,
                        category = drink.category,
                        iba = drink.iba,
                        instructions = drink.instructions,
                        ingredients = drink.ingredients,
                        saved = state.saved,
                        onToggleSaved = onToggleSaved,
                        showSave = !state.isUserRecipe,
                        inBar = state.inBar,
                        actions = {
                            DrinkActions(
                                onShoppingList = onShoppingList,
                                video = video,
                                onAddToShoppingList = onAddToShoppingList,
                                onRemoveFromShoppingList = onRemoveFromShoppingList,
                                onOpenVideo = onOpenVideo,
                            )
                        },
                        extraBottomContent = {
                            if (sourceUrl != null) {
                                SourceLink(
                                    sourceUrl = sourceUrl,
                                    source = source,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                )
                            }
                            if (rating != null) {
                                DrinkRatingSection(rating = rating, onRate = onRate)
                            }
                            // Every drink and recipe has a note, saved or not.
                            DrinkNotesSection(
                                notes = { notes.value },
                                unsaved = { unsavedNote.value },
                                onNotesChanged = onNotesChanged,
                                onSave = onSaveNotes,
                            )
                        },
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(bottom = 32.dp),
                    ) {
                        Text(
                            text = drink.name,
                            modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 24.dp, bottom = 20.dp),
                            style = MixologyDetailsTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        when {
                            state.loading -> RecipeSkeleton()
                            state.loadFailed -> RecipeLoadFailed(onRetry = onRetry)
                        }
                    }
                }
            }
        }
    }
    if (fullscreenImage && drink != null) {
        FullscreenImage(
            model = drink.thumb,
            contentDescription = stringResource(R.string.content_desc_fullscreen_drink_image),
            onDismiss = { fullscreenImage = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrinkActions(
    onShoppingList: Boolean,
    video: String?,
    onAddToShoppingList: () -> Unit,
    onRemoveFromShoppingList: () -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalButton(
            onClick = if (onShoppingList) onRemoveFromShoppingList else onAddToShoppingList,
        ) {
            AnimatedContent(targetState = onShoppingList, label = "shoppingListAction") { listed ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (listed) {
                            Icons.Outlined.RemoveShoppingCart
                        } else {
                            Icons.Outlined.ShoppingCart
                        },
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp).size(18.dp),
                    )
                    Text(
                        stringResource(
                            if (listed) {
                                R.string.shopping_remove_ingredients
                            } else {
                                R.string.shopping_add_ingredients
                            },
                        ),
                    )
                }
            }
        }
        if (!video.isNullOrBlank()) {
            OutlinedButton(onClick = { onOpenVideo(video) }) {
                Icon(
                    imageVector = Icons.Outlined.PlayCircle,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp).size(18.dp),
                )
                Text(stringResource(R.string.detail_watch_video))
            }
        }
    }
}

/** Shown in place of the recipe when it couldn't be fetched and nothing is cached. */
@Composable
private fun RecipeLoadFailed(onRetry: () -> Unit) {
    EmptyState(
        icon = Icons.Outlined.CloudOff,
        title = stringResource(R.string.detail_load_failed),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_load_failed"),
        action = {
            FilledTonalButton(onClick = onRetry) {
                Text(stringResource(R.string.action_retry))
            }
        },
    )
}

/** Everyone's average plus five stars for the user's own 1–5 rating. */
@Composable
private fun DrinkRatingSection(rating: DrinkRating, onRate: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    RecipeSectionTitle(stringResource(R.string.detail_rating))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("detail_rating"),
    ) {
        Text(
            text = rating.average?.let { average ->
                stringResource(
                    R.string.detail_rating_average,
                    String.format(Locale.getDefault(), "%.1f", average),
                    pluralStringResource(R.plurals.detail_rating_count, rating.count, rating.count),
                )
            } ?: stringResource(R.string.detail_rating_none),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.testTag("detail_rating_average"),
        )
        Text(
            text = stringResource(R.string.detail_rating_yours),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            // Pull the first star's touch area flush with the text above.
            modifier = Modifier.offset(x = (-10).dp),
        ) {
            for (stars in 1..5) {
                val filled = (rating.mine ?: 0) >= stars
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onRate(stars) }
                        .semantics { selected = filled }
                        .testTag("detail_rate_$stars"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = pluralStringResource(R.plurals.detail_rate_stars, stars, stars),
                        tint = if (filled) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

/**
 * The note on this drink. While it's being edited the field scrolls above the
 * keyboard and a Save button shows; Save sends the note and closes the keyboard.
 * [notes] and [unsaved] are read here, so a keystroke recomposes this section alone.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun DrinkNotesSection(
    notes: () -> String,
    unsaved: () -> Boolean,
    onNotesChanged: (String) -> Unit,
    onSave: () -> Unit,
) {
    // The field shows its own copy of the text, which follows the saved note when that changes elsewhere.
    val savedNotes = notes()
    var text by remember { mutableStateOf(savedNotes) }
    LaunchedEffect(savedNotes) {
        if (text != savedNotes) {
            text = savedNotes
        }
    }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val bringIntoView = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardOpen = WindowInsets.isImeVisible
    LaunchedEffect(focused, keyboardOpen) {
        // Once the keyboard has opened and the page has shrunk, lift the field and its Save button above it.
        if (focused && keyboardOpen) {
            delay(150)
            bringIntoView.bringIntoView()
        }
    }
    Column(modifier = Modifier.bringIntoViewRequester(bringIntoView)) {
        RecipeSectionTitle(stringResource(R.string.detail_notes))
        OutlinedTextField(
            value = text,
            onValueChange = { value ->
                text = value
                onNotesChanged(value)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .onFocusChanged { focused = it.isFocused }
                .testTag("detail_notes"),
            placeholder = { Text(stringResource(R.string.detail_notes_hint)) },
            shape = RoundedCornerShape(12.dp),
            minLines = 2,
        )
        AnimatedVisibility(
            visible = focused || unsaved(),
            modifier = Modifier.align(Alignment.End),
        ) {
            Button(
                onClick = {
                    onSave()
                    focusManager.clearFocus()
                    keyboard?.hide()
                },
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("detail_notes_save"),
            ) {
                Text(stringResource(R.string.detail_notes_save))
            }
        }
    }
}
