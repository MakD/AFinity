package com.makd.afinity.ui.tv.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import com.makd.afinity.navigation.Destination
import com.makd.afinity.navigation.HomeKey
import com.makd.afinity.navigation.LoginKey
import com.makd.afinity.navigation.Navigator
import com.makd.afinity.ui.components.LocalTvTopTabs
import com.makd.afinity.ui.components.TvTopTabs
import com.makd.afinity.ui.tv.apps.LocalIsTvHomeScreen
import com.makd.afinity.ui.tv.homebutton.TvHomeBackHandler
import com.makd.afinity.ui.tv.homebutton.TvHomeButtonViewModel

@Composable
fun TvNavigationFrame(
    destinations: List<Destination>,
    selectedKey: NavKey,
    accountKey: String?,
    navigator: Navigator,
    modifier: Modifier = Modifier,
    homeButtonViewModel: TvHomeButtonViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val homeButton by homeButtonViewModel.state.collectAsStateWithLifecycle()
    val backStartsScreensaver by
        homeButtonViewModel.backStartsScreensaver.collectAsStateWithLifecycle()
    TvHomeBackHandler(
        enabled = homeButton.opensAfinity,
        startsScreensaver = backStartsScreensaver == true,
        isHomeShown = { navigator.currentKey == HomeKey },
        onStartScreensaver = { homeButtonViewModel.startScreensaver() },
    )

    val tabFocusPending = rememberSaveable(accountKey) { mutableStateOf(true) }
    val tabs =
        remember(destinations, selectedKey, navigator, tabFocusPending) {
            TvTopTabs(
                destinations = destinations,
                selected = destinations.find { it.key == selectedKey },
                pendingFocus = tabFocusPending,
                onNavigate = { destination ->
                    navigator.navigate(destination.key)
                    navigator.currentKey == destination.key
                },
            )
        }

    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val profileMenuHost =
        remember(viewModelStoreOwner, navigator) {
            TvProfileMenuHost(
                viewModelStoreOwner = viewModelStoreOwner,
                onAddAccount = { server ->
                    navigator.navigate(LoginKey(serverUrl = server.address))
                },
            )
        }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        CompositionLocalProvider(
            LocalTvTopTabs provides tabs,
            LocalIsTvHomeScreen provides homeButton.isHomeScreen,
            LocalTvProfileMenuHost provides profileMenuHost,
            content = content,
        )
    }
}
