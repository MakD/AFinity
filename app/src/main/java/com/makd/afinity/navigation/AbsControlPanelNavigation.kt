package com.makd.afinity.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.ui.admin.abs.AbsAddLibraryScreen
import com.makd.afinity.ui.admin.abs.AbsApiKeysScreen
import com.makd.afinity.ui.admin.abs.AbsAuthorsScreen
import com.makd.afinity.ui.admin.abs.AbsAuthorsViewModel
import com.makd.afinity.ui.admin.abs.AbsBackupsScreen
import com.makd.afinity.ui.admin.abs.AbsControlPanelOverviewScreen
import com.makd.afinity.ui.admin.abs.AbsControlPanelScreen
import com.makd.afinity.ui.admin.abs.AbsControlPanelViewModel
import com.makd.afinity.ui.admin.abs.AbsEditAuthorScreen
import com.makd.afinity.ui.admin.abs.AbsEditAuthorViewModel
import com.makd.afinity.ui.admin.abs.AbsEmailScreen
import com.makd.afinity.ui.admin.abs.AbsEpisodeDownloadsScreen
import com.makd.afinity.ui.admin.abs.AbsEpisodeDownloadsViewModel
import com.makd.afinity.ui.admin.abs.AbsGeneralSettingsScreen
import com.makd.afinity.ui.admin.abs.AbsLibrariesScreen
import com.makd.afinity.ui.admin.abs.AbsLibraryDetailScreen
import com.makd.afinity.ui.admin.abs.AbsLibraryDetailViewModel
import com.makd.afinity.ui.admin.abs.AbsLibraryIssuesScreen
import com.makd.afinity.ui.admin.abs.AbsLibraryIssuesViewModel
import com.makd.afinity.ui.admin.abs.AbsLogsScreen
import com.makd.afinity.ui.admin.abs.AbsMailServerScreen
import com.makd.afinity.ui.admin.abs.AbsMetadataProvidersScreen
import com.makd.afinity.ui.admin.abs.AbsNarratorsScreen
import com.makd.afinity.ui.admin.abs.AbsNarratorsViewModel
import com.makd.afinity.ui.admin.abs.AbsNotificationEditScreen
import com.makd.afinity.ui.admin.abs.AbsNotificationEditViewModel
import com.makd.afinity.ui.admin.abs.AbsNotificationsScreen
import com.makd.afinity.ui.admin.abs.AbsRssFeedsScreen
import com.makd.afinity.ui.admin.abs.AbsServerYearScreen
import com.makd.afinity.ui.admin.abs.AbsSessionsScreen
import com.makd.afinity.ui.admin.abs.AbsSessionsViewModel
import com.makd.afinity.ui.admin.abs.AbsSignInScreen
import com.makd.afinity.ui.admin.abs.AbsTermsScreen
import com.makd.afinity.ui.admin.abs.AbsUserDetailScreen
import com.makd.afinity.ui.admin.abs.AbsUserDetailViewModel
import com.makd.afinity.ui.admin.abs.AbsUserPermissionsScreen
import com.makd.afinity.ui.admin.abs.AbsUserPermissionsViewModel
import com.makd.afinity.ui.admin.abs.AbsUserProgressScreen
import com.makd.afinity.ui.admin.abs.AbsUserProgressViewModel
import com.makd.afinity.ui.admin.abs.AbsUsersScreen

@Composable
fun AbsControlPanelRoute(
    onBackClick: () -> Unit,
    onOpenItem: (String) -> Unit,
    onPlaySession: (AbsSession) -> Unit,
    onAddPodcast: (libraryId: String) -> Unit,
    onImportPodcasts: (libraryId: String, source: String) -> Unit,
    onUpload: (libraryId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsControlPanelViewModel = hiltViewModel(),
) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    val isAdmin = account?.isAdmin
    val currentOnBackClick by rememberUpdatedState(onBackClick)

    LaunchedEffect(isAdmin) { if (isAdmin == false) currentOnBackClick() }

    AdminPanelHost(
        overviewKey = AbsAdminOverviewKey,
        hub = { isDualPane, open ->
            AbsControlPanelScreen(
                onBackClick = { currentOnBackClick() },
                onOpenGeneral = { open(AbsAdminGeneralKey) },
                onOpenLibraries = { open(AbsAdminLibrariesKey) },
                onOpenTerms = { open(AbsAdminTermsKey) },
                onOpenMetadataProviders = { open(AbsAdminMetadataProvidersKey) },
                onOpenRssFeeds = { open(AbsAdminRssFeedsKey) },
                onOpenYear = { open(AbsAdminYearKey) },
                onOpenUsers = { open(AbsAdminUsersKey) },
                onOpenSessions = { open(AbsAdminSessionsKey()) },
                onOpenApiKeys = { open(AbsAdminApiKeysKey) },
                onOpenBackups = { open(AbsAdminBackupsKey) },
                onOpenLogs = { open(AbsAdminLogsKey) },
                onOpenNotifications = { open(AbsAdminNotificationsKey) },
                onOpenEmail = { open(AbsAdminEmailKey) },
                onOpenSignIn = { open(AbsAdminSignInKey) },
                onOpenItem = onOpenItem,
                onPlaySession = onPlaySession,
                viewModel = viewModel,
                isDualPane = isDualPane,
            )
        },
        overview = {
            AbsControlPanelOverviewScreen(
                onOpenItem = onOpenItem,
                onPlaySession = onPlaySession,
                viewModel = viewModel,
            )
        },
        modifier = modifier,
    ) { backStack, overviewContent ->
        entry<AbsAdminOverviewKey> { overviewContent() }

        entry<AbsAdminGeneralKey> {
            AbsGeneralSettingsScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminApiKeysKey> {
            AbsApiKeysScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminBackupsKey> {
            AbsBackupsScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminLogsKey> {
            AbsLogsScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminNotificationsKey> {
            AbsNotificationsScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenNotification = { notificationId ->
                    backStack.pushSingleTop(AbsAdminNotificationKey(notificationId))
                },
                onAddNotification = { backStack.pushSingleTop(AbsAdminNotificationKey()) },
            )
        }

        entry<AbsAdminNotificationKey> { key ->
            AbsNotificationEditScreen(
                onClose = dropUnlessResumed { backStack.popDetail() },
                viewModel =
                    hiltViewModel<
                        AbsNotificationEditViewModel,
                        AbsNotificationEditViewModel.Factory,
                    > {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminEmailKey> {
            AbsEmailScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenMailServer = { backStack.pushSingleTop(AbsAdminMailServerKey) },
            )
        }

        entry<AbsAdminMailServerKey> {
            AbsMailServerScreen(onClose = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminSignInKey> {
            AbsSignInScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminSessionsKey> { key ->
            AbsSessionsScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenItem = onOpenItem,
                onPlaySession = onPlaySession,
                viewModel =
                    hiltViewModel<AbsSessionsViewModel, AbsSessionsViewModel.Factory> {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminLibrariesKey> {
            AbsLibrariesScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenLibrary = { libraryId ->
                    backStack.pushSingleTop(AbsAdminLibraryKey(libraryId))
                },
                onAddLibrary = { backStack.pushSingleTop(AbsAdminAddLibraryKey) },
                onOpenIssues = { libraryId ->
                    backStack.pushSingleTop(AbsAdminLibraryIssuesKey(libraryId))
                },
            )
        }

        entry<AbsAdminTermsKey> {
            AbsTermsScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminMetadataProvidersKey> {
            AbsMetadataProvidersScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminRssFeedsKey> {
            AbsRssFeedsScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminAddLibraryKey> {
            AbsAddLibraryScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onCreated = { created ->
                    backStack.popDetail()
                    backStack.pushSingleTop(
                        AbsAdminLibraryKey(
                            libraryId = created.libraryId,
                            isScheduleMissing = created.isScheduleMissing,
                        ),
                    )
                },
            )
        }

        entry<AbsAdminLibraryKey> { key ->
            AbsLibraryDetailScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenEpisodeDownloads = {
                    backStack.pushSingleTop(AbsAdminEpisodeDownloadsKey(key.libraryId))
                },
                onOpenAuthors = { backStack.pushSingleTop(AbsAdminAuthorsKey(key.libraryId)) },
                onOpenNarrators = {
                    backStack.pushSingleTop(AbsAdminNarratorsKey(key.libraryId))
                },
                onAddPodcast = { onAddPodcast(key.libraryId) },
                onImportPodcasts = { source -> onImportPodcasts(key.libraryId, source) },
                onUpload = { onUpload(key.libraryId) },
                viewModel =
                    hiltViewModel<AbsLibraryDetailViewModel, AbsLibraryDetailViewModel.Factory> {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminEpisodeDownloadsKey> { key ->
            AbsEpisodeDownloadsScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                viewModel =
                    hiltViewModel<
                        AbsEpisodeDownloadsViewModel,
                        AbsEpisodeDownloadsViewModel.Factory,
                    > {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminAuthorsKey> { key ->
            AbsAuthorsScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenAuthor = { authorId ->
                    backStack.pushSingleTop(AbsAdminAuthorKey(key.libraryId, authorId))
                },
                viewModel =
                    hiltViewModel<AbsAuthorsViewModel, AbsAuthorsViewModel.Factory> {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminAuthorKey> { key ->
            AbsEditAuthorScreen(
                onClose = dropUnlessResumed { backStack.popDetail() },
                viewModel =
                    hiltViewModel<AbsEditAuthorViewModel, AbsEditAuthorViewModel.Factory> {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminNarratorsKey> { key ->
            AbsNarratorsScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                viewModel =
                    hiltViewModel<AbsNarratorsViewModel, AbsNarratorsViewModel.Factory> {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminYearKey> {
            AbsServerYearScreen(onBackClick = dropUnlessResumed { backStack.popDetail() })
        }

        entry<AbsAdminLibraryIssuesKey> { key ->
            AbsLibraryIssuesScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenItem = onOpenItem,
                viewModel =
                    hiltViewModel<AbsLibraryIssuesViewModel, AbsLibraryIssuesViewModel.Factory> {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminUsersKey> {
            AbsUsersScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenUser = { userId -> backStack.pushSingleTop(AbsAdminUserKey(userId)) },
            )
        }

        entry<AbsAdminUserKey> { key ->
            AbsUserDetailScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                onOpenSessions = { backStack.pushSingleTop(AbsAdminSessionsKey(key.userId)) },
                onOpenProgress = { backStack.pushSingleTop(AbsAdminUserProgressKey(key.userId)) },
                onOpenPermissions = {
                    backStack.pushSingleTop(AbsAdminUserPermissionsKey(key.userId))
                },
                viewModel =
                    hiltViewModel<AbsUserDetailViewModel, AbsUserDetailViewModel.Factory> {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminUserPermissionsKey> { key ->
            AbsUserPermissionsScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                viewModel =
                    hiltViewModel<
                        AbsUserPermissionsViewModel,
                        AbsUserPermissionsViewModel.Factory,
                    > {
                        it.create(key)
                    },
            )
        }

        entry<AbsAdminUserProgressKey> { key ->
            AbsUserProgressScreen(
                onBackClick = dropUnlessResumed { backStack.popDetail() },
                viewModel =
                    hiltViewModel<AbsUserProgressViewModel, AbsUserProgressViewModel.Factory> {
                        it.create(key)
                    },
            )
        }
    }
}
