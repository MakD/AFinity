package com.makd.afinity.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState

@Immutable
class UpNavigation(
    val onBack: () -> Unit,
    val onHome: (() -> Unit)?,
    val hasPrevious: Boolean,
)

private const val BELOW_ROUTE_KEY = "up_navigation_below_route"

@Composable
fun rememberUpNavigation(navController: NavHostController, entry: NavBackStackEntry): UpNavigation {
    val currentEntry by navController.currentBackStackEntryAsState()
    val isTop = currentEntry?.id == entry.id
    val belowRoute =
        if (isTop) navController.previousBackStackEntry?.destination?.route
        else entry.savedStateHandle.get<String>(BELOW_ROUTE_KEY)

    LaunchedEffect(isTop, belowRoute) {
        if (isTop) entry.savedStateHandle[BELOW_ROUTE_KEY] = belowRoute
    }

    val onBack: () -> Unit =
        remember(navController, entry) {
            {
                if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigateHome()
                    }
                }
            }
        }
    val onHome: () -> Unit =
        remember(navController, entry) {
            {
                if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    navController.navigateHome()
                }
            }
        }

    return remember(onBack, onHome, belowRoute) {
        UpNavigation(
            onBack = onBack,
            onHome = onHome.takeIf { belowRoute != Destination.HOME.route },
            hasPrevious = belowRoute != null && belowRoute != Destination.SPLASH_ROUTE,
        )
    }
}
