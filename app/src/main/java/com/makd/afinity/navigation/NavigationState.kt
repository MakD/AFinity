package com.makd.afinity.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavKeySerializer
import androidx.savedstate.compose.serialization.serializers.MutableStateSerializer
import com.makd.afinity.ui.components.LoadingArea
import com.makd.afinity.ui.components.loadingFade

val MAIN_TOP_LEVEL_ROUTES: List<NavKey> =
    listOf(
        HomeKey,
        LibrariesKey,
        LiveTvKey,
        FavoritesKey,
        WatchlistKey,
        RequestsKey,
        AudiobookshelfLibrariesKey,
    )

@Composable
fun rememberNavigationState(): NavigationState {
    val topLevelRoute =
        rememberSerializable(serializer = MutableStateSerializer(NavKeySerializer())) {
            mutableStateOf<NavKey>(SplashKey)
        }
    val authStack = rememberNavBackStack(SplashKey)
    val mainStacks = MAIN_TOP_LEVEL_ROUTES.associateWith { key -> rememberNavBackStack(key) }
    return remember { NavigationState(topLevelRoute, authStack, mainStacks) }
}

class NavigationState(
    topLevelRoute: MutableState<NavKey>,
    val authStack: NavBackStack<NavKey>,
    val mainStacks: Map<NavKey, NavBackStack<NavKey>>,
) {
    var topLevelRoute: NavKey by topLevelRoute

    val isAuthActive: Boolean
        get() = topLevelRoute == SplashKey

    val homeStack: NavBackStack<NavKey>
        get() = mainStacks.getValue(HomeKey)

    fun currentBackStack(): NavBackStack<NavKey> =
        if (isAuthActive) authStack else mainStacks.getValue(topLevelRoute)

    fun visibleKeys(): List<NavKey> =
        when {
            isAuthActive -> authStack.toList()
            topLevelRoute == HomeKey -> homeStack.toList()
            else -> homeStack.toList() + mainStacks.getValue(topLevelRoute).toList()
        }

    @Composable
    fun toDecoratedEntries(
        entryProvider: (NavKey) -> NavEntry<NavKey>,
    ): List<NavEntry<NavKey>> {
        val authEntries = authStack.rememberDecoratedEntries(entryProvider)
        val mainEntries = mainStacks.mapValues { (_, stack) ->
            stack.rememberDecoratedEntries(entryProvider)
        }
        return when {
            isAuthActive -> authEntries
            topLevelRoute == HomeKey -> mainEntries.getValue(HomeKey)
            else -> mainEntries.getValue(HomeKey) + mainEntries.getValue(topLevelRoute)
        }
    }
}

private val PageLoadingFadeDecorator =
    NavEntryDecorator<NavKey>(
        decorate = { entry ->
            Box(
                modifier = Modifier.loadingFade(LoadingArea.PAGE),
                propagateMinConstraints = true,
            ) {
                entry.Content()
            }
        },
    )

@Composable
private fun NavBackStack<NavKey>.rememberDecoratedEntries(
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): List<NavEntry<NavKey>> {
    val entryDecorators =
        listOf(
            rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
            rememberViewModelStoreNavEntryDecorator<NavKey>(),
            PageLoadingFadeDecorator,
        )
    return rememberDecoratedNavEntries(
        backStack = this,
        entryDecorators = entryDecorators,
        entryProvider = entryProvider,
    )
}
