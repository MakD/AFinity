package com.makd.afinity.ui.tv.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import com.makd.afinity.navigation.Destination
import com.makd.afinity.navigation.Navigator
import com.makd.afinity.ui.components.LocalTvTopTabs
import com.makd.afinity.ui.components.TvTopTabs

@Composable
fun TvNavigationFrame(
    destinations: List<Destination>,
    selectedKey: NavKey,
    navigator: Navigator,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val tabFocusPending = remember { mutableStateOf(false) }
    val tabs =
        remember(destinations, selectedKey, navigator) {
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

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        CompositionLocalProvider(LocalTvTopTabs provides tabs, content = content)
    }
}
