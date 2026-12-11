package com.capstone.nik.mixology.ui.main

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import com.capstone.nik.mixology.ui.theme.PosterScrimCenter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.capstone.nik.mixology.BuildConfig
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.billing.trialEndingDays
import com.capstone.nik.mixology.Network.ConnectionError
import com.capstone.nik.mixology.data.Drink
import com.capstone.nik.mixology.data.DrinkFilter
import com.capstone.nik.mixology.repository.FilterKind
import com.capstone.nik.mixology.ui.ada.AdaMoreRoute
import com.capstone.nik.mixology.ui.ada.AdaRoute
import com.capstone.nik.mixology.ui.bar.BarRoute
import com.capstone.nik.mixology.ui.catalog.CatalogRoute
import com.capstone.nik.mixology.ui.components.BannerAd
import com.capstone.nik.mixology.ui.components.CollapsingHeaderState
import com.capstone.nik.mixology.ui.components.LocalCollapsingHeader
import com.capstone.nik.mixology.ui.components.collapsingHeader
import com.capstone.nik.mixology.ui.details.DrinkDetailsRoute
import com.capstone.nik.mixology.ui.grid.DrinkGridRoute
import com.capstone.nik.mixology.ui.hot.HotRoute
import com.capstone.nik.mixology.ui.mvi.CollectMviEffects
import com.capstone.nik.mixology.ui.recipes.ImportRecipeRoute
import com.capstone.nik.mixology.ui.shopping.history.ShoppingHistoryRoute
import com.capstone.nik.mixology.ui.shopping.history.ShoppingTripRoute
import com.capstone.nik.mixology.ui.recipes.MyRecipesRoute
import com.capstone.nik.mixology.ui.recipes.RecipesHomeRoute
import com.capstone.nik.mixology.ui.recipes.recipesGreeting
import com.capstone.nik.mixology.ui.recipes.RecipeEditorRoute
import com.capstone.nik.mixology.ui.search.SearchMode
import com.capstone.nik.mixology.ui.search.SearchRoute
import com.capstone.nik.mixology.ui.settings.PRIVACY_POLICY_URL
import com.capstone.nik.mixology.ui.settings.SettingsRoute
import com.capstone.nik.mixology.ui.shopping.ShoppingRoute
import com.capstone.nik.mixology.play.PlayUpdateEvent
import com.capstone.nik.mixology.play.findActivity
import com.capstone.nik.mixology.play.openPlayStoreListing
import com.capstone.nik.mixology.di.AppEntryPoint
import com.capstone.nik.mixology.analytics.analyticsScreenName
import dagger.hilt.android.EntryPointAccessors

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun MixologyApp(
    windowSizeClass: WindowSizeClass,
    pendingDrink: Drink? = null,
    onPendingDrinkConsumed: () -> Unit = {},
    /** Text shared from another app, to open in Import and import. */
    pendingImport: String? = null,
    onPendingImportConsumed: () -> Unit = {},
    /** Whether this account should see banner ads; see [showsBannerAds]. */
    adsEligible: Boolean = false,
    /** Days until the trial ends, when that is soon; see [trialEndingDays]. */
    trialDaysLeft: Int? = null,
    onSubscribe: () -> Unit = {},
    viewModel: MainViewModel = hiltViewModel(),
    bottomBarViewModel: BottomBarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val twoPane = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
    val useRail = usesNavigationRail(windowSizeClass.widthSizeClass)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val route = navBackStackEntry?.destination?.route
    val destination = rememberTabDestination(route, navBackStackEntry?.arguments)
    val overlay = isOverlayRoute(route)
    val showTwoPane = showsTwoPaneDetails(twoPane, route, destination)
    val selectDrinkTwoPane = rememberUpdatedState(showTwoPane)
    val context = LocalContext.current
    val appEntry = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            AppEntryPoint::class.java,
        )
    }
    val networkMonitor = remember { appEntry.networkMonitor() }
    val analytics = remember { appEntry.analyticsTracker() }
    val playUpdates = remember { appEntry.playUpdateController() }
    val playReviews = remember { appEntry.playReviewController() }
    val adConsent = remember { appEntry.adConsentController() }
    val online by networkMonitor.online.collectAsStateWithLifecycle()
    val serverReachable by networkMonitor.serverReachable.collectAsStateWithLifecycle()
    val connectionError = connectionBannerError(online, serverReachable)
    val underStatusBar = drawsUnderStatusBar(route, connectionBanner = connectionError != null)
    val canRequestAds by adConsent.canRequestAds.collectAsStateWithLifecycle()
    val privacyOptionsRequired by adConsent.privacyOptionsRequired.collectAsStateWithLifecycle()
    val activity = context.findActivity()
    val lifecycleOwner = LocalLifecycleOwner.current
    val playScope = rememberCoroutineScope()

    // Consent is only worth asking for from an account that can be shown ads.
    LaunchedEffect(activity, adConsent, adsEligible) {
        if (adsEligible) activity?.let { adConsent.start(it) }
    }
    LaunchedEffect(playReviews) {
        playReviews.onAppOpen()
    }
    LaunchedEffect(activity, playUpdates, lifecycleOwner) {
        val host = activity ?: return@LaunchedEffect
        launch {
            playUpdates.events.collect { event ->
                when (event) {
                    PlayUpdateEvent.Downloaded -> {
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.update_downloaded),
                            actionLabel = context.getString(R.string.update_restart),
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            playUpdates.completeUpdate()
                        }
                    }
                    PlayUpdateEvent.UpToDate -> {
                        snackbarHostState.showSnackbar(context.getString(R.string.update_up_to_date))
                    }
                }
            }
        }
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            playUpdates.start(host)
        }
    }
    LaunchedEffect(activity, playReviews) {
        val host = activity ?: return@LaunchedEffect
        playReviews.prompts.collect { playReviews.launch(host) }
    }

    LaunchedEffect(navBackStackEntry?.destination?.route) {
        val screen = analyticsScreenName(navBackStackEntry?.destination?.route) ?: return@LaunchedEffect
        analytics.logScreenView(screen)
    }

    CollectMviEffects(viewModel.effects) { effect ->
        when (effect) {
            is MainEffect.Navigate -> {
                navController.navigate(effect.destination.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            is MainEffect.OpenSearch -> {
                val route = searchRoute(effect.query, effect.mode, effect.filterKind)
                navController.navigate(route) {
                    popUpTo(SEARCH_ROUTE) { inclusive = true }
                }
            }
            is MainEffect.OpenDetails -> navController.navigate(detailsRoute(effect.drink)) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(pendingDrink) {
        val drink = pendingDrink ?: return@LaunchedEffect
        navController.currentBackStackEntryFlow.first()
        navController.navigate(detailsRoute(drink)) {
            launchSingleTop = true
        }
        onPendingDrinkConsumed()
    }

    LaunchedEffect(pendingImport) {
        val text = pendingImport ?: return@LaunchedEffect
        navController.currentBackStackEntryFlow.first()
        // A new Import for each share, in place of one that's already open.
        navController.navigate(importRecipeRoute(text)) {
            popUpTo(IMPORT_RECIPE_ROUTE) { inclusive = true }
        }
        onPendingImportConsumed()
    }

    // Not tied to the overlay: the header keeps its buttons while it animates out over one.
    val showSearch = destination !is DrawerDestination.Settings &&
        destination !is DrawerDestination.Shopping &&
        destination !is DrawerDestination.Ada
    val showUp = !destination.isBottomNavTab() &&
        destination !is DrawerDestination.Settings
    val settingsSelected = destination is DrawerDestination.Settings ||
        destination is DrawerDestination.Catalog ||
        destination is DrawerDestination.Recipes ||
        destination is DrawerDestination.Hot ||
        destination == DrawerDestination.Filter(DrinkFilter.SAVED)
    val title = when (destination) {
        DrawerDestination.Hot -> stringResource(R.string.nav_item_discover)
        DrawerDestination.Settings -> stringResource(R.string.nav_bottom_settings)
        DrawerDestination.Ada -> stringResource(R.string.nav_bottom_ada)
        DrawerDestination.Catalog -> stringResource(R.string.nav_item_browse_catalog)
        DrawerDestination.Bar -> stringResource(R.string.nav_item_my_bar)
        DrawerDestination.Shopping -> stringResource(R.string.nav_item_shopping_list)
        DrawerDestination.Recipes -> stringResource(R.string.my_recipes_title)
        DrawerDestination.RecipesHome -> recipesGreeting()
        is DrawerDestination.Filter -> destination.filter.titleRes?.let { stringResource(it) }
            ?: destination.filter.displayName()
    }

    // The toolbar scrolls off with the page and comes back at the top. Ada's chat keeps it.
    val header = remember { CollapsingHeaderState() }
    // Overlays (details, search, the editor) have no toolbar for their scrolling to move.
    val headerEnabled = !overlay && destination !is DrawerDestination.Ada
    SideEffect { header.enabled = headerEnabled }
    // Not on the way into an overlay: a toolbar that had scrolled off would flash back to leave.
    LaunchedEffect(destination, overlay) { if (!overlay) header.expand() }

    val adShown = online && canRequestAds && adsEligible && !BuildConfig.DEBUG
    // With nothing in the bottom bar the Scaffold pads the content by the system bar instead,
    // so that is the height the bar's animation rests at. The ad keeps the slot filled.
    val systemBarBottom = WindowInsets.systemBars.getBottom(LocalDensity.current)
    val bottomBarRestPx = if (adShown) 0 else systemBarBottom

    val shoppingLeft by bottomBarViewModel.shoppingLeft.collectAsStateWithLifecycle()
    val onTabSelected: (DrawerDestination) -> Unit = { viewModel.onIntent(MainIntent.SelectDestination(it)) }
    // Light status bar icons over the details photo; the theme's own choice everywhere else.
    val lightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(underStatusBar, lightBackground) {
            val window = activity?.window
            window?.let {
                WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars =
                    lightBackground && !underStatusBar
            }
            onDispose {
                window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = lightBackground }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                if (adShown) {
                    BannerAd(
                        details = navBackStackEntry?.destination?.route?.startsWith("details") == true,
                        enabled = true,
                    )
                }
                AnimatedVisibility(
                    visible = !overlay && !useRail,
                    // From the top edge, so the bar slides off the bottom of the screen.
                    enter = expandVertically(
                        animationSpec = tween(CHROME_MS),
                        expandFrom = Alignment.Top,
                        initialHeight = { bottomBarRestPx },
                    ) + fadeIn(tween(CHROME_MS)),
                    exit = shrinkVertically(
                        animationSpec = tween(CHROME_MS),
                        shrinkTowards = Alignment.Top,
                        targetHeight = { bottomBarRestPx },
                    ) + fadeOut(tween(CHROME_MS)),
                ) {
                    MixologyBottomBar(
                        currentDestination = destination,
                        onDestinationSelected = onTabSelected,
                        shoppingLeft = shoppingLeft,
                        onReselect = { header.requestScrollToTop() },
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { scaffoldPadding ->
        val layoutDirection = LocalLayoutDirection.current
        // Details puts its photo behind the status bar and pads its own buttons below it.
        val padding = if (underStatusBar) scaffoldPadding.withoutTop(layoutDirection) else scaffoldPadding
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            AnimatedVisibility(
                visible = !overlay && useRail,
                enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
            ) {
                MixologyNavigationRail(
                    currentDestination = destination,
                    onDestinationSelected = onTabSelected,
                    shoppingLeft = shoppingLeft,
                    onReselect = { header.requestScrollToTop() },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                AnimatedVisibility(
                    visible = !overlay,
                    enter = expandVertically(tween(CHROME_MS)) + fadeIn(tween(CHROME_MS)),
                    exit = shrinkVertically(tween(CHROME_MS)) + fadeOut(tween(CHROME_MS)),
                ) {
                    ScreenHeader(
                        modifier = Modifier.collapsingHeader(header),
                        title = title,
                        showUp = showUp,
                        showSearch = showSearch,
                        settingsSelected = settingsSelected,
                        onUp = {
                            val parent = when (destination) {
                                DrawerDestination.Catalog,
                                DrawerDestination.Recipes,
                                // Discover (the old home) opens from Settings now.
                                DrawerDestination.Hot,
                                -> DrawerDestination.Settings
                                // Saved lives in Settings now, not the bottom bar.
                                DrawerDestination.Filter(DrinkFilter.SAVED) -> DrawerDestination.Settings
                                is DrawerDestination.Filter -> DrawerDestination.Catalog
                                else -> DrawerDestination.RecipesHome
                            }
                            viewModel.onIntent(MainIntent.SelectDestination(parent))
                        },
                        onSearch = { viewModel.onIntent(MainIntent.ToggleSearch) },
                        onSettings = {
                            viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Settings))
                        },
                        onHistory = if (destination is DrawerDestination.Shopping) {
                            { navController.navigate(SHOPPING_HISTORY_ROUTE) { launchSingleTop = true } }
                        } else {
                            null
                        },
                    )
                }
                val bannerError = connectionError
                // Each banner keeps what it last said while it closes.
                val lastBannerError = rememberLastNonNull(bannerError)
                AnimatedVisibility(
                    visible = bannerError != null,
                    enter = expandVertically(tween(CHROME_MS)) + fadeIn(tween(CHROME_MS)),
                    exit = shrinkVertically(tween(CHROME_MS)) + fadeOut(tween(CHROME_MS)),
                ) {
                    lastBannerError?.let { error ->
                        OfflineBanner(error = error, onRetry = networkMonitor::retry)
                    }
                }
                val lastTrialDays = rememberLastNonNull(trialDaysLeft)
                AnimatedVisibility(
                    visible = trialDaysLeft != null && !overlay && destination is DrawerDestination.RecipesHome,
                    enter = expandVertically(tween(CHROME_MS)) + fadeIn(tween(CHROME_MS)),
                    exit = shrinkVertically(tween(CHROME_MS)) + fadeOut(tween(CHROME_MS)),
                ) {
                    lastTrialDays?.let { days ->
                        TrialEndingBanner(daysLeft = days, onSubscribe = onSubscribe)
                    }
                }
                CompositionLocalProvider(LocalCollapsingHeader provides header) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = RECIPES_HOME_ROUTE,
                            // Only the tab's own content moves the toolbar, not the two-pane details beside it.
                            modifier = Modifier.weight(1f).nestedScroll(header.connection),
                            // The library's own fade takes 700 ms, on every tab tap and every push.
                            // Tabs and the pages under the toolbar fade; full-screen overlays
                            // (search, details, the editor) also slide in, and back out on Back.
                            enterTransition = {
                                if (isOverlayRoute(targetState.destination.route)) {
                                    slideIntoContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                        animationSpec = tween(OVERLAY_SLIDE_MS),
                                        initialOffset = { it / OVERLAY_SLIDE_FRACTION },
                                    ) + fadeIn(tween(OVERLAY_SLIDE_MS))
                                } else {
                                    fadeIn(tween(SCREEN_FADE_MS))
                                }
                            },
                            exitTransition = { fadeOut(tween(SCREEN_FADE_MS)) },
                            popEnterTransition = { fadeIn(tween(SCREEN_FADE_MS)) },
                            popExitTransition = {
                                if (isOverlayRoute(initialState.destination.route)) {
                                    slideOutOfContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                                        animationSpec = tween(OVERLAY_SLIDE_MS),
                                        targetOffset = { it / OVERLAY_SLIDE_FRACTION },
                                    ) + fadeOut(tween(OVERLAY_SLIDE_MS))
                                } else {
                                    fadeOut(tween(SCREEN_FADE_MS))
                                }
                            },
                        ) {
                            composable(
                                route = GRID_ROUTE,
                                arguments = listOf(
                                    navArgument("filter") { type = NavType.StringType },
                                ),
                            ) { entry ->
                                val filter = DrinkFilter.fromName(
                                    entry.arguments?.getString("filter").orEmpty(),
                                )
                                DrinkGridRoute(
                                    filter = filter,
                                    snackbarHostState = snackbarHostState,
                                    onDrinkClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                )
                            }
                            composable(CATALOG_ROUTE) {
                                CatalogRoute(
                                    onOpenFilter = { filter ->
                                        viewModel.onIntent(
                                            MainIntent.OpenSearch(
                                                query = filter.query.orEmpty(),
                                                mode = if (filter.kind == FilterKind.INGREDIENT) {
                                                    SearchMode.INGREDIENT
                                                } else {
                                                    SearchMode.NAME
                                                },
                                                filterKind = filter.kind,
                                            ),
                                        )
                                    },
                                )
                            }
                            composable(BAR_ROUTE) {
                                BarRoute(
                                    snackbarHostState = snackbarHostState,
                                    onOpenAda = { viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Ada)) },
                                    onDrinkClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                )
                            }
                            composable(HOT_ROUTE) {
                                HotRoute(
                                    snackbarHostState = snackbarHostState,
                                    onOpenBar = { viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Bar)) },
                                    onOpenAda = { viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Ada)) },
                                    onDrinkClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                    onSeeAll = { filter ->
                                        viewModel.onIntent(
                                            MainIntent.OpenSearch(
                                                query = filter.query.orEmpty(),
                                                mode = if (filter.kind == FilterKind.INGREDIENT) {
                                                    SearchMode.INGREDIENT
                                                } else {
                                                    SearchMode.NAME
                                                },
                                                filterKind = filter.kind,
                                            ),
                                        )
                                    },
                                )
                            }
                            composable(ADA_ROUTE) {
                                AdaRoute(
                                    onDrinkClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                    onOpenMore = { query, exclude ->
                                        navController.navigate(adaMoreRoute(query, exclude)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    // The editor fills itself from RecipeDraftHandoff.
                                    onEditDraft = {
                                        navController.navigate(recipeEditorRoute(imported = true)) { launchSingleTop = true }
                                    },
                                )
                            }
                            composable(
                                route = ADA_MORE_ROUTE,
                                arguments = listOf(
                                    navArgument("q") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                    navArgument("exclude") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                ),
                            ) { entry ->
                                AdaMoreRoute(
                                    query = entry.arguments?.getString("q").orEmpty(),
                                    exclude = entry.arguments?.getString("exclude").orEmpty()
                                        .split(',')
                                        .filter { it.isNotBlank() },
                                    onBack = { navController.navigateUp() },
                                    onDrinkClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                )
                            }
                            composable(SETTINGS_ROUTE) {
                                SettingsRoute(
                                    onDiscover = {
                                        viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Hot))
                                    },
                                    onSaved = {
                                        viewModel.onIntent(
                                            MainIntent.SelectDestination(DrawerDestination.Filter(DrinkFilter.SAVED)),
                                        )
                                    },
                                    onCatalog = {
                                        viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Catalog))
                                    },
                                    onMyRecipes = {
                                        viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Recipes))
                                    },
                                    onImportRecipe = {
                                        navController.navigate(importRecipeRoute()) { launchSingleTop = true }
                                    },
                                    onCheckForUpdates = {
                                        activity?.let { host ->
                                            playScope.launch { playUpdates.start(host, userRequested = true) }
                                        }
                                    },
                                    onRateApp = {
                                        playReviews.onOpenedListing()
                                        openPlayStoreListing(context)
                                    },
                                    privacyOptionsRequired = privacyOptionsRequired,
                                    onPrivacyPolicy = {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)),
                                        )
                                    },
                                    onPrivacyOptions = {
                                        activity?.let { adConsent.presentPrivacyOptions(it) }
                                    },
                                )
                            }
                            composable(SHOPPING_ROUTE) {
                                ShoppingRoute(
                                    snackbarHostState = snackbarHostState,
                                    onDrinkClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                    onFindRecipe = {
                                        viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.RecipesHome))
                                    },
                                    onOpenHistory = {
                                        navController.navigate(SHOPPING_HISTORY_ROUTE) { launchSingleTop = true }
                                    },
                                )
                            }
                            composable(SHOPPING_HISTORY_ROUTE) {
                                ShoppingHistoryRoute(
                                    onBack = { navController.navigateUp() },
                                    onOpenTrip = { id -> navController.navigate(shoppingTripRoute(id)) },
                                )
                            }
                            composable(
                                route = SHOPPING_TRIP_ROUTE,
                                arguments = listOf(navArgument("id") { type = NavType.LongType }),
                            ) { entry ->
                                ShoppingTripRoute(
                                    id = entry.arguments?.getLong("id") ?: 0L,
                                    onBack = { navController.navigateUp() },
                                )
                            }
                            composable(RECIPES_HOME_ROUTE) {
                                RecipesHomeRoute(
                                    onDrinkClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                    onAddRecipe = {
                                        navController.navigate(recipeEditorRoute()) { launchSingleTop = true }
                                    },
                                    onSeeAllRecipes = {
                                        viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Recipes))
                                    },
                                    onSeeAllSaved = {
                                        viewModel.onIntent(
                                            MainIntent.SelectDestination(DrawerDestination.Filter(DrinkFilter.SAVED)),
                                        )
                                    },
                                    onImportRecipe = {
                                        navController.navigate(importRecipeRoute()) { launchSingleTop = true }
                                    },
                                )
                            }
                            composable(MY_RECIPES_ROUTE) {
                                MyRecipesRoute(
                                    onRecipeClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                    onAddRecipe = {
                                        navController.navigate(recipeEditorRoute()) { launchSingleTop = true }
                                    },
                                    onImportRecipe = {
                                        navController.navigate(importRecipeRoute()) { launchSingleTop = true }
                                    },
                                )
                            }
                            composable(
                                route = RECIPE_EDITOR_ROUTE,
                                arguments = listOf(
                                    navArgument("id") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                    navArgument("imported") {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    },
                                ),
                            ) { entry ->
                                RecipeEditorRoute(
                                    recipeId = entry.arguments?.getString("id")?.takeIf { it.isNotBlank() },
                                    imported = entry.arguments?.getBoolean("imported") == true,
                                    onClose = { navController.navigateUp() },
                                    // Details for the deleted recipe closes itself once it's gone.
                                    onDeleted = { navController.navigateUp() },
                                )
                            }
                            composable(
                                route = IMPORT_RECIPE_ROUTE,
                                arguments = listOf(
                                    navArgument("text") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                ),
                            ) { entry ->
                                ImportRecipeRoute(
                                    sharedText = entry.arguments?.getString("text")?.takeIf { it.isNotBlank() },
                                    onAskAda = {
                                        navController.popBackStack(IMPORT_RECIPE_ROUTE, inclusive = true)
                                        viewModel.onIntent(MainIntent.SelectDestination(DrawerDestination.Ada))
                                    },
                                    onBack = { navController.navigateUp() },
                                    // The editor takes the import's place, so Back returns to Settings.
                                    onImported = { id ->
                                        navController.navigate(recipeEditorRoute(id, imported = true)) {
                                            popUpTo(IMPORT_RECIPE_ROUTE) { inclusive = true }
                                        }
                                    },
                                )
                            }
                            composable(
                                route = SEARCH_ROUTE,
                                arguments = listOf(
                                    navArgument("query") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                    navArgument("mode") {
                                        type = NavType.StringType
                                        defaultValue = SearchMode.NAME.name
                                    },
                                    navArgument("kind") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                ),
                            ) { entry ->
                                SearchRoute(
                                    initialQuery = entry.arguments?.getString("query").orEmpty(),
                                    initialMode = searchModeFromRoute(entry.arguments?.getString("mode")),
                                    initialFilterKind = filterKindFromRoute(entry.arguments?.getString("kind")),
                                    onBack = { navController.navigateUp() },
                                    onDrinkClick = { drink ->
                                        viewModel.onIntent(MainIntent.DrinkSelected(drink, selectDrinkTwoPane.value))
                                    },
                                )
                            }
                            composable(
                                route = DETAILS_ROUTE,
                                arguments = listOf(
                                    navArgument("id") { type = NavType.StringType },
                                    navArgument("name") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                    navArgument("thumb") {
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                ),
                            ) { entry ->
                                val drink = Drink(
                                    id = entry.arguments?.getString("id").orEmpty(),
                                    name = entry.arguments?.getString("name").orEmpty(),
                                    thumb = entry.arguments?.getString("thumb").orEmpty(),
                                )
                                Box {
                                    DrinkDetailsRoute(
                                        drink = drink,
                                        showUpNavigation = true,
                                        onBack = { navController.navigateUp() },
                                        onEditRecipe = { id ->
                                            navController.navigate(recipeEditorRoute(id)) { launchSingleTop = true }
                                        },
                                        wrapInScaffold = true,
                                        edgeToEdge = true,
                                    )
                                    if (underStatusBar) StatusBarScrim()
                                }
                            }
                        }
                        if (showTwoPane) {
                            Box(modifier = Modifier.weight(1f)) {
                                val drink = state.selectedDrink
                                if (drink != null) {
                                    DrinkDetailsRoute(
                                        drink = drink,
                                        showUpNavigation = false,
                                        onBack = { viewModel.onIntent(MainIntent.CloseDetails) },
                                        onEditRecipe = { id ->
                                            navController.navigate(recipeEditorRoute(id)) { launchSingleTop = true }
                                        },
                                        wrapInScaffold = true,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Tablets and phones in landscape get a navigation rail down the side instead of the bottom bar. */
internal fun usesNavigationRail(widthSizeClass: WindowWidthSizeClass): Boolean =
    widthSizeClass != WindowWidthSizeClass.Compact

/**
 * Full-screen details draws its photo behind the status bar, except while the connection
 * banner shows: that sits above the page and must stay below the status bar.
 */
internal fun drawsUnderStatusBar(route: String?, connectionBanner: Boolean = false): Boolean =
    isDetailsRoute(route) && !connectionBanner

private fun PaddingValues.withoutTop(layoutDirection: LayoutDirection) = PaddingValues(
    start = calculateStartPadding(layoutDirection),
    top = 0.dp,
    end = calculateEndPadding(layoutDirection),
    bottom = calculateBottomPadding(),
)

/** Keeps the status bar's light icons readable over a bright photo or a scrolled light page. */
@Composable
private fun StatusBarScrim() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(Brush.verticalGradient(listOf(PosterScrimCenter, Color.Transparent))),
    )
}

@Composable
internal fun ScreenHeader(
    title: String,
    showUp: Boolean,
    showSearch: Boolean,
    onUp: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    settingsSelected: Boolean = false,
    /** Shown next to Settings on the Shopping tab. */
    onHistory: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp)
            .testTag("screen_header"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showUp) {
            IconButton(onClick = onUp) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.content_desc_up_navigation),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (showUp) 0.dp else 12.dp)
                .semantics { heading() }
                .testTag("screen_title"),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            // A long greeting is cut short rather than growing the header.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showSearch) {
            IconButton(onClick = onSearch) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        if (onHistory != null) {
            IconButton(onClick = onHistory, modifier = Modifier.testTag("header_history")) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = stringResource(R.string.shopping_history),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        IconButton(
            onClick = onSettings,
            modifier = Modifier.testTag("header_settings"),
        ) {
            Icon(
                imageVector = if (settingsSelected) Icons.Filled.Settings else Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.action_settings),
                tint = if (settingsSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
            )
        }
    }
}

/** What the banner reports, or null while the server is answering. */
internal fun connectionBannerError(online: Boolean, serverReachable: Boolean): ConnectionError? = when {
    !online -> ConnectionError.NO_CONNECTION
    !serverReachable -> ConnectionError.SERVER_UNREACHABLE
    else -> null
}

/** Says the whole app locks soon, so the paywall doesn't arrive unannounced. */
@Composable
internal fun TrialEndingBanner(daysLeft: Int, onSubscribe: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("trial_ending_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(R.plurals.trial_ending_banner, daysLeft, daysLeft),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = onSubscribe, modifier = Modifier.testTag("trial_ending_subscribe")) {
            Text(stringResource(R.string.settings_subscription_subscribe))
        }
    }
}

@Composable
internal fun OfflineBanner(error: ConnectionError, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("offline_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                when (error) {
                    ConnectionError.NO_CONNECTION -> R.string.network_error_no_network_available
                    ConnectionError.SERVER_UNREACHABLE -> R.string.error_server_unreachable_title
                },
            ),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

/** The last value of [value] that wasn't null, for content that is still animating out. */
@Composable
private fun <T : Any> rememberLastNonNull(value: T?): T? {
    val last = remember { arrayOfNulls<Any>(1) }
    if (value != null) last[0] = value
    @Suppress("UNCHECKED_CAST")
    return last[0] as T?
}

/** How long one screen takes to fade into the next. */
private const val SCREEN_FADE_MS = 200

/** How long an overlay takes to slide in over a tab, or back out. */
private const val OVERLAY_SLIDE_MS = 220

/** An overlay travels this fraction of the width (one over it) while it fades. */
private const val OVERLAY_SLIDE_FRACTION = 10

/** How long the toolbar, the bottom bar and the banners take to open or close. */
private const val CHROME_MS = 180
