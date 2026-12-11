package com.capstone.nik.mixology.ui.main

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.ui.ada.AdaPlushieFilled
import com.capstone.nik.mixology.ui.ada.AdaPlushieOutlined

data class BottomNavItem(
    val titleRes: Int,
    val destination: DrawerDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

val bottomNavItems = listOf(
    BottomNavItem(
        titleRes = R.string.nav_item_home,
        // Recipes is the home screen; the old home lives in Settings as Discover.
        destination = DrawerDestination.RecipesHome,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    BottomNavItem(
        titleRes = R.string.nav_item_my_bar,
        destination = DrawerDestination.Bar,
        selectedIcon = Icons.Filled.LocalBar,
        unselectedIcon = Icons.Outlined.LocalBar,
    ),
    BottomNavItem(
        titleRes = R.string.nav_bottom_shopping,
        destination = DrawerDestination.Shopping,
        selectedIcon = Icons.Filled.ShoppingCart,
        unselectedIcon = Icons.Outlined.ShoppingCart,
    ),
    BottomNavItem(
        titleRes = R.string.nav_bottom_ada,
        destination = DrawerDestination.Ada,
        selectedIcon = AdaPlushieFilled,
        unselectedIcon = AdaPlushieOutlined,
    ),
)

fun DrawerDestination.isSelectedBottomNav(item: BottomNavItem): Boolean {
    return when (val tab = item.destination) {
        DrawerDestination.Hot -> this is DrawerDestination.Hot
        DrawerDestination.Bar -> this is DrawerDestination.Bar
        DrawerDestination.Ada -> this is DrawerDestination.Ada
        DrawerDestination.RecipesHome -> this is DrawerDestination.RecipesHome
        DrawerDestination.Shopping -> this is DrawerDestination.Shopping
        DrawerDestination.Catalog,
        DrawerDestination.Settings,
        DrawerDestination.Recipes,
        -> false
        is DrawerDestination.Filter -> this is DrawerDestination.Filter && filter == tab.filter
    }
}

fun DrawerDestination.isBottomNavTab(): Boolean = when (this) {
    DrawerDestination.Catalog,
    DrawerDestination.Recipes,
    DrawerDestination.Settings,
    -> false
    else -> bottomNavItems.any { isSelectedBottomNav(it) }
}

/** Badges above this read "99+", so the badge stays a dot-sized pill. */
private const val BADGE_MAX = 99

@Composable
fun MixologyBottomBar(
    currentDestination: DrawerDestination,
    onDestinationSelected: (DrawerDestination) -> Unit,
    shoppingLeft: Int = 0,
    onReselect: (DrawerDestination) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Column {
        // A hairline so the bar doesn't melt into the page, most of all in dark mode.
        HorizontalDivider(thickness = 0.5.dp, color = colors.outlineVariant.copy(alpha = 0.6f))
        NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
            bottomNavItems.forEach { item ->
                val tab = rememberNavTab(item, currentDestination, shoppingLeft, onDestinationSelected, onReselect)
                NavigationBarItem(
                    selected = tab.selected,
                    onClick = tab.onClick,
                    icon = { NavTabIcon(item, tab) },
                    label = { NavTabLabel(tab) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                        // A tint of the brand colour reads as "you are here" more clearly than grey.
                        indicatorColor = colors.primary.copy(alpha = 0.16f),
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("bottom_${tab.label}"),
                )
            }
        }
    }
}

/**
 * The same tabs as [MixologyBottomBar], down the side for wide windows (tablets, phones in
 * landscape). Tags match the bottom bar's so UI tests find the tabs on either.
 */
@Composable
fun MixologyNavigationRail(
    currentDestination: DrawerDestination,
    onDestinationSelected: (DrawerDestination) -> Unit,
    modifier: Modifier = Modifier,
    shoppingLeft: Int = 0,
    onReselect: (DrawerDestination) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = modifier) {
        NavigationRail(
            containerColor = colors.surface,
            // The shell's Scaffold has already applied the system bar insets.
            windowInsets = WindowInsets(0, 0, 0, 0),
            modifier = Modifier.testTag("navigation_rail"),
        ) {
            bottomNavItems.forEach { item ->
                val tab = rememberNavTab(item, currentDestination, shoppingLeft, onDestinationSelected, onReselect)
                NavigationRailItem(
                    selected = tab.selected,
                    onClick = tab.onClick,
                    icon = { NavTabIcon(item, tab) },
                    label = { NavTabLabel(tab) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                        indicatorColor = colors.primary.copy(alpha = 0.16f),
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("bottom_${tab.label}"),
                )
            }
        }
        VerticalDivider(thickness = 0.5.dp, color = colors.outlineVariant.copy(alpha = 0.6f))
    }
}

/** What one tab shows and does, shared by the bottom bar and the rail. */
private class NavTab(
    val selected: Boolean,
    val label: String,
    val badge: Int,
    val badgeDescription: String,
    val onClick: () -> Unit,
)

@Composable
private fun rememberNavTab(
    item: BottomNavItem,
    currentDestination: DrawerDestination,
    shoppingLeft: Int,
    onDestinationSelected: (DrawerDestination) -> Unit,
    onReselect: (DrawerDestination) -> Unit,
): NavTab {
    val haptics = LocalHapticFeedback.current
    val selected = currentDestination.isSelectedBottomNav(item)
    val badge = if (item.destination == DrawerDestination.Shopping) shoppingLeft else 0
    return NavTab(
        selected = selected,
        label = stringResource(item.titleRes),
        badge = badge,
        badgeDescription = pluralStringResource(R.plurals.nav_bottom_badge, badge, badge),
        onClick = {
            if (selected) {
                onReselect(item.destination)
            } else {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDestinationSelected(item.destination)
            }
        },
    )
}

@Composable
private fun NavTabIcon(item: BottomNavItem, tab: NavTab) {
    val colors = MaterialTheme.colorScheme
    BadgedBox(
        badge = {
            if (tab.badge > 0) {
                Badge(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    modifier = Modifier
                        .testTag("bottom_badge_${tab.label}")
                        .clearAndSetSemantics { contentDescription = tab.badgeDescription },
                ) {
                    Text(if (tab.badge > BADGE_MAX) "$BADGE_MAX+" else tab.badge.toString())
                }
            }
        },
    ) {
        Icon(
            imageVector = if (tab.selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = null,
        )
    }
}

@Composable
private fun NavTabLabel(tab: NavTab) {
    Text(
        text = tab.label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (tab.selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
    )
}
