package com.makd.afinity.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalWideNavigationRail
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailState
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey

@Composable
internal fun AppNavigationFrame(
    destinations: List<Destination>,
    selectedKey: NavKey,
    layoutType: NavigationSuiteType,
    onDestinationClick: (Destination) -> Unit,
    drawerEnabled: Boolean,
    drawerState: WideNavigationRailState,
    drawerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val resources = LocalResources.current

    NavigationSuiteScaffold(
        layoutType = layoutType,
        navigationSuiteItems = {
            destinations.forEach { destination ->
                val selected = selectedKey == destination.key
                val title = resources.getString(destination.titleRes)

                item(
                    selected = selected,
                    modifier =
                        if (selected) Modifier
                        else Modifier.semantics { contentDescription = title },
                    onClick = { onDestinationClick(destination) },
                    icon = {
                        Icon(
                            painter =
                                painterResource(
                                    id =
                                        if (selected) {
                                            destination.selectedIconRes
                                        } else {
                                            destination.unselectedIconRes
                                        },
                                ),
                            contentDescription = stringResource(destination.titleRes),
                        )
                    },
                    label = {
                        if (selected) {
                            Text(
                                text = stringResource(destination.titleRes),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    },
                )
            }
        },
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        navigationSuiteColors =
            NavigationSuiteDefaults.colors(
                navigationBarContainerColor = MaterialTheme.colorScheme.surface,
                navigationRailContainerColor = MaterialTheme.colorScheme.surface,
            ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()

            if (drawerEnabled) {
                ModalWideNavigationRail(
                    state = drawerState,
                    hideOnCollapse = true,
                    expandedShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                    colors =
                        WideNavigationRailDefaults.colors()
                            .copy(
                                modalContainerColor =
                                    MaterialTheme.colorScheme.primary
                                        .copy(alpha = 0.15f)
                                        .compositeOver(
                                            MaterialTheme.colorScheme.surfaceContainerLow,
                                        ),
                            ),
                    windowInsets = WindowInsets(0.dp),
                    content = drawerContent,
                )
            }
        }
    }
}
