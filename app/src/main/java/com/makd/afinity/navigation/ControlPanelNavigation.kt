package com.makd.afinity.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldDefaults
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldDestinationItem
import androidx.compose.material3.adaptive.layout.calculateThreePaneScaffoldValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.makd.afinity.R
import com.makd.afinity.ui.admin.activity.ActivityScreen
import com.makd.afinity.ui.admin.activity.ActivityViewModel
import com.makd.afinity.ui.admin.backups.ServerBackupsScreen
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminNavigationGuard
import com.makd.afinity.ui.admin.components.LocalAdminNavigationGuard
import com.makd.afinity.ui.admin.config.ConfigFormScreen
import com.makd.afinity.ui.admin.config.ConfigFormViewModel
import com.makd.afinity.ui.admin.devices.DevicesScreen
import com.makd.afinity.ui.admin.images.EditImagesScreen
import com.makd.afinity.ui.admin.images.EditImagesViewModel
import com.makd.afinity.ui.admin.keys.ApiKeysScreen
import com.makd.afinity.ui.admin.libraries.AddLibraryScreen
import com.makd.afinity.ui.admin.libraries.LibrariesScreen
import com.makd.afinity.ui.admin.libraries.LibraryDetailScreen
import com.makd.afinity.ui.admin.libraries.LibraryDetailViewModel
import com.makd.afinity.ui.admin.logs.ServerLogViewerScreen
import com.makd.afinity.ui.admin.logs.ServerLogViewerViewModel
import com.makd.afinity.ui.admin.logs.ServerLogsScreen
import com.makd.afinity.ui.admin.plugins.PluginDetailScreen
import com.makd.afinity.ui.admin.plugins.PluginDetailViewModel
import com.makd.afinity.ui.admin.plugins.PluginRepositoriesScreen
import com.makd.afinity.ui.admin.plugins.PluginsScreen
import com.makd.afinity.ui.admin.tasks.TaskDetailScreen
import com.makd.afinity.ui.admin.tasks.TaskDetailViewModel
import com.makd.afinity.ui.admin.users.UserDetailScreen
import com.makd.afinity.ui.admin.users.UserDetailViewModel
import com.makd.afinity.ui.admin.users.UserParentalScreen
import com.makd.afinity.ui.admin.users.UserParentalViewModel
import com.makd.afinity.ui.admin.users.UserPermissionsScreen
import com.makd.afinity.ui.admin.users.UserPermissionsViewModel
import com.makd.afinity.ui.admin.users.UsersScreen
import com.makd.afinity.ui.components.listDetailPaneDirective
import com.makd.afinity.ui.settings.servers.ControlPanelOverviewScreen
import com.makd.afinity.ui.settings.servers.ControlPanelScreen
import com.makd.afinity.ui.settings.servers.ControlPanelViewModel
import com.makd.afinity.ui.settings.servers.ScheduledTasksScreen

@Composable
fun ControlPanelRoute(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ControlPanelViewModel = hiltViewModel(),
) {
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val currentOnBackClick by rememberUpdatedState(onBackClick)

    LaunchedEffect(isAdmin) { if (isAdmin == false) currentOnBackClick() }

    AdminPanelHost(
        overviewKey = AdminOverviewKey,
        hub = { isDualPane, open ->
            ControlPanelHub(
                isDualPane = isDualPane,
                onBackClick = { currentOnBackClick() },
                onOpen = open,
                viewModel = viewModel,
            )
        },
        overview = { open ->
            ControlPanelOverviewScreen(
                onOpenActivity = { filter -> open(AdminActivityKey(filter.name)) },
                onOpenPlugins = { open(AdminPluginsKey) },
                onOpenTask = { taskId -> open(AdminTaskDetailKey(taskId)) },
                viewModel = viewModel,
            )
        },
        modifier = modifier,
    ) { backStack, overviewContent ->
        entry<AdminOverviewKey> { overviewContent() }
        adminEntries(backStack)
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun AdminPanelHost(
    overviewKey: NavKey,
    hub: @Composable (isDualPane: Boolean, open: (NavKey) -> Unit) -> Unit,
    overview: @Composable (open: (NavKey) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    entries:
        EntryProviderScope<NavKey>.(
            backStack: NavBackStack<NavKey>,
            overviewContent: @Composable () -> Unit,
        ) -> Unit,
) {
    val detailBackStack = rememberNavBackStack(overviewKey)
    val navigationGuard = remember { AdminNavigationGuard() }
    var pendingKey by remember { mutableStateOf<NavKey?>(null) }

    val saveableStateHolderDecorator = rememberSaveableStateHolderNavEntryDecorator<NavKey>()
    val viewModelStoreDecorator = rememberViewModelStoreNavEntryDecorator<NavKey>()
    val entryDecorators =
        remember(saveableStateHolderDecorator, viewModelStoreDecorator) {
            listOf(saveableStateHolderDecorator, viewModelStoreDecorator)
        }

    val directive = listDetailPaneDirective()
    val scaffoldValue =
        calculateThreePaneScaffoldValue(
            maxHorizontalPartitions = directive.maxHorizontalPartitions,
            adaptStrategies = ListDetailPaneScaffoldDefaults.adaptStrategies(),
            currentDestination =
                ThreePaneScaffoldDestinationItem<Nothing>(ListDetailPaneScaffoldRole.Detail),
        )
    val isDualPane = scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded
    val currentIsDualPane by rememberUpdatedState(isDualPane)

    val openDetail =
        remember<(NavKey) -> Unit>(detailBackStack) {
            { key ->
                while (detailBackStack.size > 1) detailBackStack.removeAt(detailBackStack.lastIndex)
                if (detailBackStack.lastOrNull() != key) detailBackStack.add(key)
            }
        }
    val open =
        remember<(NavKey) -> Unit>(navigationGuard, openDetail) {
            { key ->
                if (navigationGuard.hasUnsavedChanges) {
                    pendingKey = key
                } else {
                    openDetail(key)
                }
            }
        }

    pendingKey?.let { key ->
        AdminDiscardDialog(
            message = stringResource(R.string.admin_discard_message),
            onDiscard = {
                pendingKey = null
                openDetail(key)
            },
            onDismiss = { pendingKey = null },
        )
    }

    val entryProvider =
        entryProvider<NavKey> {
            entries(detailBackStack) { if (currentIsDualPane) overview(open) else hub(false, open) }
        }

    CompositionLocalProvider(LocalAdminNavigationGuard provides navigationGuard) {
        ListDetailPaneScaffold(
            directive = directive,
            value = scaffoldValue,
            modifier = modifier,
            listPane = {
                AnimatedPane(
                    modifier = Modifier.preferredWidth(directive.defaultPanePreferredWidth),
                ) {
                    hub(true, open)
                }
            },
            detailPane = {
                AnimatedPane(
                    modifier =
                        Modifier.windowInsetsPadding(
                            WindowInsets.systemBars
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                        ),
                ) {
                    NavDisplay(
                        backStack = detailBackStack,
                        modifier = Modifier.fillMaxSize(),
                        onBack = { detailBackStack.removeLastOrNull() },
                        entryDecorators = entryDecorators,
                        transitionSpec = { adminFade() },
                        popTransitionSpec = { adminFade() },
                        predictivePopTransitionSpec = { adminFade() },
                        entryProvider = entryProvider,
                    )
                }
            },
        )
    }
}

private fun adminFade() =
    fadeIn(animationSpec = tween(700)) togetherWith fadeOut(animationSpec = tween(700))

@Composable
private fun ControlPanelHub(
    isDualPane: Boolean,
    onBackClick: () -> Unit,
    onOpen: (NavKey) -> Unit,
    viewModel: ControlPanelViewModel,
    modifier: Modifier = Modifier,
) {
    ControlPanelScreen(
        onBackClick = onBackClick,
        onOpenUsers = { onOpen(AdminUsersKey) },
        onOpenLibraries = { onOpen(AdminLibrariesKey) },
        onOpenActivity = { filter -> onOpen(AdminActivityKey(filter.name)) },
        onOpenDevices = { onOpen(AdminDevicesKey) },
        onOpenLogs = { onOpen(AdminLogsKey) },
        onOpenPlugins = { onOpen(AdminPluginsKey) },
        onOpenTasks = { onOpen(AdminTasksKey) },
        onOpenTask = { taskId -> onOpen(AdminTaskDetailKey(taskId)) },
        onOpenApiKeys = { onOpen(AdminApiKeysKey) },
        onOpenBackups = { onOpen(AdminBackupsKey) },
        onOpenSettings = { formId -> onOpen(AdminSettingsKey(formId)) },
        modifier = modifier,
        isDualPane = isDualPane,
        viewModel = viewModel,
    )
}

internal fun NavBackStack<NavKey>.pushSingleTop(key: NavKey) {
    if (lastOrNull() != key) add(key)
}

internal fun NavBackStack<NavKey>.popDetail() {
    if (size > 1) removeLastOrNull()
}

private fun EntryProviderScope<NavKey>.adminEntries(backStack: NavBackStack<NavKey>) {
    entry<AdminSettingsKey> { key ->
        ConfigFormScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<ConfigFormViewModel, ConfigFormViewModel.Factory> { it.create(key) },
        )
    }

    entry<AdminBackupsKey> {
        ServerBackupsScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
    }

    entry<AdminApiKeysKey> {
        ApiKeysScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
    }

    entry<AdminTasksKey> {
        ScheduledTasksScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            onOpenTask = { taskId -> backStack.pushSingleTop(AdminTaskDetailKey(taskId)) },
        )
    }

    entry<AdminTaskDetailKey> { key ->
        TaskDetailScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<TaskDetailViewModel, TaskDetailViewModel.Factory> { it.create(key) },
        )
    }

    entry<AdminUsersKey> {
        UsersScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            onOpenUser = { userId ->
                backStack.pushSingleTop(AdminUserDetailKey(userId.toString()))
            },
        )
    }

    entry<AdminUserDetailKey> { key ->
        UserDetailScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            onOpenPermissions = { backStack.pushSingleTop(AdminUserPermissionsKey(key.userId)) },
            onOpenParentalControls = {
                backStack.pushSingleTop(AdminUserParentalKey(key.userId))
            },
            viewModel =
                hiltViewModel<UserDetailViewModel, UserDetailViewModel.Factory> { it.create(key) },
        )
    }

    entry<AdminUserParentalKey> { key ->
        UserParentalScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<UserParentalViewModel, UserParentalViewModel.Factory> {
                    it.create(key)
                },
        )
    }

    entry<AdminUserPermissionsKey> { key ->
        UserPermissionsScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<UserPermissionsViewModel, UserPermissionsViewModel.Factory> {
                    it.create(key)
                },
        )
    }

    entry<AdminLibrariesKey> {
        LibrariesScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            onOpenLibrary = { name -> backStack.pushSingleTop(AdminLibraryDetailKey(name)) },
            onAddLibrary = { backStack.pushSingleTop(AdminLibraryAddKey) },
            onEditImage = { itemId -> backStack.pushSingleTop(EditImagesKey(itemId.toString())) },
        )
    }

    entry<EditImagesKey> { key ->
        EditImagesScreen(
            onNavigateUp = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<EditImagesViewModel, EditImagesViewModel.Factory> { it.create(key) },
        )
    }

    entry<AdminLibraryAddKey> {
        AddLibraryScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
    }

    entry<AdminLibraryDetailKey> { key ->
        LibraryDetailScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<LibraryDetailViewModel, LibraryDetailViewModel.Factory> {
                    it.create(key)
                },
        )
    }

    entry<AdminActivityKey> { key ->
        ActivityScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<ActivityViewModel, ActivityViewModel.Factory> { it.create(key) },
        )
    }

    entry<AdminPluginsKey> {
        PluginsScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            onOpenPlugin = { pluginId ->
                backStack.pushSingleTop(AdminPluginDetailKey(pluginId.toString()))
            },
            onOpenRepositories = { backStack.pushSingleTop(AdminPluginRepositoriesKey) },
        )
    }

    entry<AdminPluginDetailKey> { key ->
        PluginDetailScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<PluginDetailViewModel, PluginDetailViewModel.Factory> {
                    it.create(key)
                },
        )
    }

    entry<AdminPluginRepositoriesKey> {
        PluginRepositoriesScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
    }

    entry<AdminLogsKey> {
        ServerLogsScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            onOpenLog = { name -> backStack.pushSingleTop(AdminLogViewerKey(name)) },
        )
    }

    entry<AdminLogViewerKey> { key ->
        ServerLogViewerScreen(
            onBackClick = dropUnlessResumed { backStack.popDetail() },
            viewModel =
                hiltViewModel<ServerLogViewerViewModel, ServerLogViewerViewModel.Factory> {
                    it.create(key)
                },
        )
    }

    entry<AdminDevicesKey> {
        DevicesScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
    }
}
