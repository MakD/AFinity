@file:UnstableApi

package com.makd.afinity.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalWideNavigationRail
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.makd.afinity.AuthenticationState
import com.makd.afinity.R
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.common.DrawerLibrariesMode
import com.makd.afinity.data.models.common.HeroStyle
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPhoto
import com.makd.afinity.data.models.media.AfinityPhotoAlbum
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.AfinityVideoPlaylist
import com.makd.afinity.data.models.media.BookFormat
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.updater.UpdateManager
import com.makd.afinity.data.websocket.WebSocketState
import com.makd.afinity.player.audiobookshelf.AudiobookSource
import com.makd.afinity.ui.admin.identify.IdentifyScreen
import com.makd.afinity.ui.admin.images.EditImagesScreen
import com.makd.afinity.ui.admin.lyrics.EditLyricsScreen
import com.makd.afinity.ui.admin.metadata.EditMetadataScreen
import com.makd.afinity.ui.audiobook.AudiobookDetailScreen
import com.makd.afinity.ui.audiobookshelf.genre.AudiobookshelfGenreResultsScreen
import com.makd.afinity.ui.audiobookshelf.item.AudiobookshelfItemScreen
import com.makd.afinity.ui.audiobookshelf.item.series.AudiobookshelfSeriesScreen
import com.makd.afinity.ui.audiobookshelf.libraries.AudiobookshelfLibrariesScreen
import com.makd.afinity.ui.audiobookshelf.libraries.AudiobookshelfLibraryScreen
import com.makd.afinity.ui.audiobookshelf.libraries.AudiobookshelfSeriesListScreen
import com.makd.afinity.ui.audiobookshelf.player.AudiobookshelfPlayerScreen
import com.makd.afinity.ui.audiobookshelf.rewind.AbsRewindScreen
import com.makd.afinity.ui.audiobookshelf.withAbsWidth
import com.makd.afinity.ui.book.BookDetailScreen
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.components.AfinitySplashScreen
import com.makd.afinity.ui.components.AppNavigationDrawerContent
import com.makd.afinity.ui.components.LocalNetworkPermissionGrantButton
import com.makd.afinity.ui.components.LocalOriginalImages
import com.makd.afinity.ui.components.TransientSnackbar
import com.makd.afinity.ui.components.UnsupportedServerDialog
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.downloads.DownloadedCategory
import com.makd.afinity.ui.downloads.DownloadedCategoryScreen
import com.makd.afinity.ui.favorites.FavoritesCategory
import com.makd.afinity.ui.favorites.FavoritesCategoryScreen
import com.makd.afinity.ui.favorites.FavoritesScreen
import com.makd.afinity.ui.franchise.FranchiseScreen
import com.makd.afinity.ui.home.HomeScreen
import com.makd.afinity.ui.home.HomeViewModel
import com.makd.afinity.ui.item.ItemDetailScreen
import com.makd.afinity.ui.libraries.LibrariesScreen
import com.makd.afinity.ui.library.LibraryContentScreen
import com.makd.afinity.ui.login.LoginScreen
import com.makd.afinity.ui.main.MainViewModel
import com.makd.afinity.ui.music.album.MusicAlbumScreen
import com.makd.afinity.ui.music.artist.MusicArtistScreen
import com.makd.afinity.ui.music.genre.MusicGenreScreen
import com.makd.afinity.ui.music.library.LibraryFilter
import com.makd.afinity.ui.music.library.MusicBrowseScreen
import com.makd.afinity.ui.music.library.MusicLibraryScreen
import com.makd.afinity.ui.music.player.MusicPlayerScreen
import com.makd.afinity.ui.onboarding.ServicesHubScreen
import com.makd.afinity.ui.person.PersonScreen
import com.makd.afinity.ui.photo.PhotoViewerScreen
import com.makd.afinity.ui.player.AudioMiniPlayer
import com.makd.afinity.ui.player.AudioMiniPlayerState
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.player.audiobookMiniPlayerProgress
import com.makd.afinity.ui.player.musicMiniPlayerProgress
import com.makd.afinity.ui.playlist.PlaylistScreen
import com.makd.afinity.ui.reader.PageReaderScreen
import com.makd.afinity.ui.reader.epub.EpubReaderActivity
import com.makd.afinity.ui.requests.FilterParams
import com.makd.afinity.ui.requests.FilterType
import com.makd.afinity.ui.requests.FilteredMediaScreen
import com.makd.afinity.ui.requests.RequestsScreen
import com.makd.afinity.ui.requests.SeerrImages
import com.makd.afinity.ui.rewind.year.YourYearScreen
import com.makd.afinity.ui.search.GenreResultsScreen
import com.makd.afinity.ui.search.SearchScreen
import com.makd.afinity.ui.settings.LicensesScreen
import com.makd.afinity.ui.settings.SessionSwitcherBottomSheet
import com.makd.afinity.ui.settings.SettingsScreen
import com.makd.afinity.ui.settings.appearance.AppearanceOptionsScreen
import com.makd.afinity.ui.settings.downloads.DownloadSettingsScreen
import com.makd.afinity.ui.settings.downloads.StorageSettingsScreen
import com.makd.afinity.ui.settings.home.CustomSectionsScreen
import com.makd.afinity.ui.settings.logs.LogViewerScreen
import com.makd.afinity.ui.settings.player.PlayerOptionsScreen
import com.makd.afinity.ui.settings.servers.AddEditServerScreen
import com.makd.afinity.ui.settings.servers.ServerManagementScreen
import com.makd.afinity.ui.settings.update.GlobalUpdateDialog
import com.makd.afinity.ui.theme.LocalCardSize
import com.makd.afinity.ui.watchlist.WatchlistCategory
import com.makd.afinity.ui.watchlist.WatchlistCategoryScreen
import com.makd.afinity.ui.watchlist.WatchlistScreen
import com.makd.afinity.ui.watchpath.WatchPathCharactersScreen
import com.makd.afinity.ui.watchpath.WatchPathScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber

val LocalPlayerOffset = compositionLocalOf { 0.dp }
val LocalSideSheetEnabled = compositionLocalOf { true }
val LocalShowRatings = compositionLocalOf { true }
val LocalBlurUnwatchedEpisodes = compositionLocalOf { false }

val LocalShowAwards = compositionLocalOf { true }

val LocalHeroStyle = compositionLocalOf { HeroStyle.FULL_BLEED }

private const val MINI_PLAYER_COVER_PX = 144

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainNavigation(
    modifier: Modifier = Modifier,
    mainViewModel: MainViewModel = hiltViewModel(),
    viewModel: MainNavigationViewModel = hiltViewModel(),
    updateManager: UpdateManager,
    offlineModeManager: OfflineModeManager,
    widthSizeClass: WindowWidthSizeClass,
    authState: AuthenticationState,
) {
    val mainUiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val appLoadingState by viewModel.appLoadingState.collectAsStateWithLifecycle()
    val favoritesCount by viewModel.favoritesCount.collectAsStateWithLifecycle()
    val watchlistCount by viewModel.watchlistCount.collectAsStateWithLifecycle()
    val isJellyseerrAuthenticated by
        viewModel.isJellyseerrAuthenticated.collectAsStateWithLifecycle()
    val isAudiobookshelfAuthenticated by
        viewModel.isAudiobookshelfAuthenticated.collectAsStateWithLifecycle()
    val hasLiveTvAccess by viewModel.hasLiveTvAccess.collectAsStateWithLifecycle()
    val isOffline by offlineModeManager.isOffline.collectAsStateWithLifecycle(initialValue = false)
    val connectionType by offlineModeManager.connectionType.collectAsStateWithLifecycle()
    val audiobookshelfPlaybackState by
        viewModel.audiobookshelfPlaybackManager.playbackState.collectAsStateWithLifecycle()
    val absSeekBackStep by viewModel.audiobookshelfPlayer.seekBackStep.collectAsStateWithLifecycle()
    val absSeekForwardStep by
        viewModel.audiobookshelfPlayer.seekForwardStep.collectAsStateWithLifecycle()
    val musicPlaybackState by viewModel.musicPlaybackManager.state.collectAsStateWithLifecycle()
    val showRatings by viewModel.showRatings.collectAsStateWithLifecycle()
    val blurUnwatchedEpisodes by viewModel.blurUnwatchedEpisodes.collectAsStateWithLifecycle()
    val showAwards by viewModel.showAwards.collectAsStateWithLifecycle()
    val originalImages by viewModel.originalImages.collectAsStateWithLifecycle()
    val cardSize by viewModel.cardSize.collectAsStateWithLifecycle()
    val heroStyle by viewModel.heroStyle.collectAsStateWithLifecycle()
    val sideSheetEnabled by viewModel.sideSheetEnabled.collectAsStateWithLifecycle()
    val navigationDrawerEnabled by viewModel.navigationDrawerEnabled.collectAsStateWithLifecycle()
    val drawerLibrariesMode by viewModel.drawerLibrariesMode.collectAsStateWithLifecycle()
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    val serverName by viewModel.serverName.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val railState = rememberWideNavigationRailState()
    val navItemResources = LocalResources.current
    val navController = rememberNavController()
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            if (
                destination.route != Destination.ITEM_DETAIL_ROUTE &&
                    destination.route != Destination.EPISODE_LIST_ROUTE
            ) {
                viewModel.themeMusicPlayer.stop()
            }
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val coroutineScope = rememberCoroutineScope()
    val pendingNavigationRoute by viewModel.pendingNavigationRoute.collectAsStateWithLifecycle()

    val isPreAuth =
        currentRoute == null ||
            currentRoute == Destination.SPLASH_ROUTE ||
            currentRoute == Destination.LOGIN_ROUTE

    LaunchedEffect(authState, currentRoute) {
        if (
            authState is AuthenticationState.NotAuthenticated &&
                currentRoute != null &&
                currentRoute != Destination.LOGIN_ROUTE
        ) {
            Timber.d("Not authenticated → login")
            navController.navigate(Destination.createLoginRoute()) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(pendingNavigationRoute, isPreAuth) {
        if (isPreAuth) return@LaunchedEffect
        pendingNavigationRoute?.let { route ->
            navController.navigate(route) { launchSingleTop = true }
            viewModel.consumePendingNavigation()
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val transientSnackbar =
        remember(snackbarHostState) { TransientSnackbar(coroutineScope, snackbarHostState) }
    val webSocketState by mainViewModel.webSocketState.collectAsStateWithLifecycle()
    val serverRestartingMessage = stringResource(R.string.websocket_server_restarting)
    val serverShutdownMessage = stringResource(R.string.websocket_server_shutdown)
    val openCollectionLabel = stringResource(R.string.collection_open)

    LaunchedEffect(webSocketState, isPreAuth) {
        if (isPreAuth) {
            snackbarHostState.currentSnackbarData?.dismiss()
            return@LaunchedEffect
        }
        when (webSocketState) {
            WebSocketState.SERVER_RESTARTING ->
                snackbarHostState.showSnackbar(
                    message = serverRestartingMessage,
                    duration = SnackbarDuration.Long,
                )
            WebSocketState.SERVER_SHUTDOWN ->
                snackbarHostState.showSnackbar(
                    message = serverShutdownMessage,
                    duration = SnackbarDuration.Indefinite,
                )
            else -> snackbarHostState.currentSnackbarData?.dismiss()
        }
    }

    val shouldShowNavigation =
        currentDestination?.route?.let { route -> Destination.entries.any { it.route == route } }
            ?: false

    val useNavRail = widthSizeClass != WindowWidthSizeClass.Compact
    val onMenuClick: (() -> Unit)? =
        if (navigationDrawerEnabled) {
            { coroutineScope.launch { railState.expand() } }
        } else null
    val showIndividualLibraries =
        navigationDrawerEnabled && drawerLibrariesMode == DrawerLibrariesMode.EACH
    val libraryMenuClick = if (showIndividualLibraries) onMenuClick else null
    val isOnLibraryEntry =
        currentRoute == Destination.LIBRARY_CONTENT_ROUTE ||
            currentRoute == Destination.MUSIC_LIBRARY_ROUTE
    val selectedLibraryId =
        if (isOnLibraryEntry) navBackStackEntry?.arguments?.getString("libraryId") else null

    LaunchedEffect(Unit) {
        viewModel.sessionCleared.collect {
            val homeInBackStack = runCatching {
                navController.getBackStackEntry(Destination.HOME.route)
            }
                .isSuccess
            Timber.d("Session cleared, returning to HOME (reuse=$homeInBackStack)")
            navController.navigate(Destination.HOME.route) {
                if (homeInBackStack) {
                    popUpTo(Destination.HOME.route) { inclusive = false }
                } else {
                    popUpTo(0) { inclusive = true }
                }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(isOffline, isPreAuth) {
        if (isOffline && !isPreAuth) {
            if (currentRoute != Destination.HOME.route) {
                Timber.d("Switching to offline mode, navigating to HOME")
                navController.navigate(Destination.HOME.route) {
                    popUpTo(Destination.HOME.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    LaunchedEffect(navigationDrawerEnabled, drawerLibrariesMode, currentDestination) {
        if (
            currentDestination?.route == Destination.LIBRARIES.route &&
                !(navigationDrawerEnabled && drawerLibrariesMode == DrawerLibrariesMode.SCREEN)
        ) {
            Timber.d("Libraries menu entry removed, navigating to HOME")
            navController.navigate(Destination.HOME.route) {
                popUpTo(Destination.HOME.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        NavigationSuiteScaffold(
            layoutType =
                when {
                    authState !is AuthenticationState.Authenticated -> NavigationSuiteType.None
                    isPreAuth -> NavigationSuiteType.None
                    appLoadingState.isLoading -> NavigationSuiteType.None
                    !shouldShowNavigation -> NavigationSuiteType.None
                    navigationDrawerEnabled -> NavigationSuiteType.None
                    useNavRail -> NavigationSuiteType.NavigationRail
                    else -> NavigationSuiteType.NavigationBar
                },
            navigationSuiteItems = {
                Destination.entries.forEach { destination ->
                    if (isOffline && destination != Destination.HOME) {
                        return@forEach
                    }

                    if (destination == Destination.LIBRARIES) {
                        return@forEach
                    }

                    if (destination == Destination.FAVORITES && favoritesCount == 0) {
                        return@forEach
                    }

                    if (destination == Destination.WATCHLIST && watchlistCount == 0) {
                        return@forEach
                    }

                    if (destination == Destination.REQUESTS && !isJellyseerrAuthenticated) {
                        return@forEach
                    }

                    if (destination == Destination.AUDIOBOOKS && !isAudiobookshelfAuthenticated) {
                        return@forEach
                    }

                    if (destination == Destination.LIVE_TV && !hasLiveTvAccess) {
                        return@forEach
                    }

                    val selected =
                        currentDestination?.hierarchy?.any { it.route == destination.route } == true
                    val title = navItemResources.getString(destination.titleRes)

                    item(
                        selected = selected,
                        modifier =
                            if (selected) Modifier
                            else Modifier.semantics { contentDescription = title },
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(Destination.HOME.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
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
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            navigationSuiteColors =
                androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults.colors(
                    navigationBarContainerColor = MaterialTheme.colorScheme.surface,
                    navigationRailContainerColor = MaterialTheme.colorScheme.surface,
                ),
        ) {
            val isOnAudiobookshelfPlayer =
                currentDestination?.route?.startsWith("audiobookshelf/player/") == true
            val isOnMusicPlayer = currentDestination?.route == Destination.MUSIC_PLAYER_ROUTE
            val isOnBookReader = currentDestination?.route == Destination.BOOK_READER_ROUTE
            val isOnPhotoViewer = currentDestination?.route == Destination.PHOTO_VIEWER_ROUTE
            val isOnRewind =
                currentDestination?.route == Destination.AUDIOBOOKSHELF_REWIND_ROUTE ||
                    currentDestination?.route == Destination.YOUR_YEAR_ROUTE
            val isOnAnyPlayer =
                isOnAudiobookshelfPlayer ||
                    isOnMusicPlayer ||
                    isOnBookReader ||
                    isOnPhotoViewer ||
                    isOnRewind
            val activeMiniPlayerState by remember {
                derivedStateOf(structuralEqualityPolicy()) {
                    val absState = audiobookshelfPlaybackState
                    val musicState = musicPlaybackState
                    val currentTrack = musicState.currentTrack
                    when {
                        absState.sessionId != null ->
                            AudioMiniPlayerState.Abs(
                                title = absState.displayTitle,
                                author = absState.displayAuthor,
                                currentChapter = absState.currentChapter,
                                coverUrl = absState.coverUrl,
                                coverImageUrl =
                                    absState.coverUrl?.let { url ->
                                        if (absState.source == AudiobookSource.ABS) {
                                            url.withAbsWidth(MINI_PLAYER_COVER_PX)
                                        } else {
                                            url
                                        }
                                    },
                                isPlaying = absState.isPlaying,
                                isBuffering = absState.isBuffering,
                                seekBackStep = absSeekBackStep,
                                seekForwardStep = absSeekForwardStep,
                            )
                        currentTrack != null ->
                            AudioMiniPlayerState.Music(
                                title = currentTrack.name,
                                artist = currentTrack.artist ?: currentTrack.artists.firstOrNull(),
                                coverUrl = currentTrack.images.primary?.toString(),
                                blurHash = currentTrack.images.primaryImageBlurHash,
                                isPlaying = musicState.isPlaying,
                                isBuffering = musicState.isBuffering,
                            )
                        else -> null
                    }
                }
            }
            val miniPlayerState: AudioMiniPlayerState? =
                if (isOnAnyPlayer) null else activeMiniPlayerState
            val miniPlayerProgress: () -> Float = remember {
                {
                    val absState = audiobookshelfPlaybackState
                    if (absState.sessionId != null) {
                        audiobookMiniPlayerProgress(
                            currentChapter = absState.currentChapter,
                            currentTime = absState.currentTime,
                            duration = absState.duration,
                        )
                    } else {
                        val musicState = musicPlaybackState
                        musicMiniPlayerProgress(musicState.positionMs, musicState.durationMs)
                    }
                }
            }
            val density = LocalDensity.current
            var miniPlayerCardHeight by remember { mutableStateOf(80.dp) }
            val navBarBottom =
                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val targetOffset =
                if (miniPlayerState != null) {
                    miniPlayerCardHeight + navBarBottom
                } else {
                    0.dp
                }
            val globalPlayerOffset by
                animateDpAsState(
                    targetValue = targetOffset,
                    label = "globalPlayerOffset",
                )
            val drawerBody: @Composable () -> Unit = {
                CompositionLocalProvider(
                    LocalPlayerOffset provides globalPlayerOffset,
                    LocalSideSheetEnabled provides sideSheetEnabled,
                    LocalShowRatings provides showRatings,
                    LocalBlurUnwatchedEpisodes provides blurUnwatchedEpisodes,
                    LocalShowAwards provides showAwards,
                    LocalOriginalImages provides originalImages,
                    LocalCardSize provides cardSize,
                    LocalHeroStyle provides heroStyle,
                ) {
                    SharedTransitionLayout {
                        Box(modifier = Modifier.fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = Destination.SPLASH_ROUTE,
                                modifier = Modifier.fillMaxSize(),
                                predictivePopEnterTransition = {
                                    fadeIn(animationSpec = tween(700))
                                },
                                predictivePopExitTransition = {
                                    fadeOut(animationSpec = tween(700))
                                },
                            ) {
                                composable(Destination.SPLASH_ROUTE) {
                                    LaunchedEffect(authState) {
                                        if (authState is AuthenticationState.Authenticated) {
                                            Timber.d("Splash: authenticated → home")
                                            navController.navigate(Destination.HOME.route) {
                                                popUpTo(0) { inclusive = true }
                                            }
                                        }
                                    }

                                    Box(modifier = Modifier.fillMaxSize())
                                }

                                composable(Destination.HOME.route) {
                                    HomeScreen(
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onPlayClick = { item ->
                                            coroutineScope.launch {
                                                try {
                                                    val playableItem =
                                                        viewModel.resolvePlayableItem(item)

                                                    if (playableItem == null) {
                                                        Timber.w(
                                                            "Could not playbackCompletionResolved playable item for: ${item.name}",
                                                        )
                                                        return@launch
                                                    }

                                                    if (
                                                        playableItem !is AfinityMovie &&
                                                            playableItem !is AfinityEpisode &&
                                                            playableItem !is AfinityVideo &&
                                                            playableItem !is AfinityMusicVideo
                                                    ) {
                                                        navController.navigateToItem(item)
                                                        return@launch
                                                    }

                                                    val position =
                                                        playableItem.playbackPositionTicks
                                                    val resumeMs =
                                                        if (
                                                            !playableItem.played &&
                                                                position > 0 &&
                                                                (playableItem.runtimeTicks <= 0 ||
                                                                    position <
                                                                        playableItem.runtimeTicks)
                                                        ) {
                                                            position / 10_000L
                                                        } else {
                                                            0L
                                                        }
                                                    PlayerLauncher.launch(
                                                        context = navController.context,
                                                        itemId = playableItem.id,
                                                        mediaSourceId =
                                                            playableItem.sources.firstOrNull()?.id
                                                                ?: "",
                                                        audioStreamIndex = null,
                                                        subtitleStreamIndex = null,
                                                        startPositionMs = resumeMs,
                                                        explicitStart = false,
                                                    )
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (e: Exception) {
                                                    Timber.e(
                                                        e,
                                                        "Failed to handle play click for: ${item.name}",
                                                    )
                                                }
                                            }
                                        },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onServerManagementClick = {
                                            navController.navigate(
                                                Destination.createServerManagementRoute(),
                                            )
                                        },
                                        onLibraryClick = { library ->
                                            navController.navigate(
                                                Destination.createLibraryRoute(library),
                                            )
                                        },
                                        onDownloadedCategoryClick = { category ->
                                            navController.navigate(
                                                Destination.createDownloadedCategoryRoute(
                                                    category.name,
                                                ),
                                            )
                                        },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onOpenMusicPlayer = {
                                            navController.navigateToMusicPlayer()
                                        },
                                        onStudioClick = { studioName ->
                                            navController.navigate(
                                                Destination.createStudioContentRoute(studioName),
                                            )
                                        },
                                        onFranchiseClick = { franchiseId ->
                                            navController.navigate(
                                                Destination.createFranchiseRoute(franchiseId),
                                            )
                                        },
                                        onWatchPathClick = { packId ->
                                            navController.navigate(
                                                Destination.createWatchPathRoute(packId),
                                            )
                                        },
                                        onCustomSectionClick = { sectionId ->
                                            navController.navigate(
                                                Destination.createCustomSectionContentRoute(
                                                    sectionId,
                                                ),
                                            )
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        onAbsItemClick = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        snackbarHostState = snackbarHostState,
                                        mainUiState = mainUiState,
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                        onMenuClick = onMenuClick,
                                        hideLibrariesSection =
                                            navigationDrawerEnabled &&
                                                drawerLibrariesMode != DrawerLibrariesMode.OFF,
                                        onOpenYourYear = { year ->
                                            navController.navigate(
                                                Destination.createYourYearRoute(year),
                                            )
                                        },
                                    )
                                }

                                composable(Destination.LIBRARIES.route) {
                                    LibrariesScreen(
                                        onMenuClick = onMenuClick,
                                        onLibraryClick = { library ->
                                            navController.navigate(
                                                Destination.createLibraryRoute(library),
                                            )
                                        },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSearchClick = { navController.navigateToSearch() },
                                        mainUiState = mainUiState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.LIBRARY_CONTENT_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("libraryId") { type = NavType.StringType },
                                            navArgument("libraryName") {
                                                type = NavType.StringType
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    LibraryContentScreen(
                                        onBackClick = up.onBack,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onFolderClick = { folder, gallery ->
                                            navController.navigate(
                                                Destination.createFolderContentRoute(
                                                    folder.id.toString(),
                                                    folder.name,
                                                    gallery,
                                                ),
                                            )
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        onMenuClick = libraryMenuClick,
                                        onPhotoClick = { photo, sortBy, descending ->
                                            navController.navigateToPhoto(photo, sortBy, descending)
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.CUSTOM_SECTION_CONTENT_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("sectionId") { type = NavType.StringType },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    LibraryContentScreen(
                                        onBackClick = up.onBack,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onFolderClick = { folder, gallery ->
                                            navController.navigate(
                                                Destination.createFolderContentRoute(
                                                    folder.id.toString(),
                                                    folder.name,
                                                    gallery,
                                                ),
                                            )
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.STUDIO_CONTENT_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("studioName") { type = NavType.StringType },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    LibraryContentScreen(
                                        onBackClick = up.onBack,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onFolderClick = { folder, gallery ->
                                            navController.navigate(
                                                Destination.createFolderContentRoute(
                                                    folder.id.toString(),
                                                    folder.name,
                                                    gallery,
                                                ),
                                            )
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.FOLDER_CONTENT_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("folderId") { type = NavType.StringType },
                                            navArgument("folderName") { type = NavType.StringType },
                                            navArgument("gallery") {
                                                type = NavType.BoolType
                                                defaultValue = false
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    LibraryContentScreen(
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onFolderClick = { folder, gallery ->
                                            navController.navigate(
                                                Destination.createFolderContentRoute(
                                                    folder.id.toString(),
                                                    folder.name,
                                                    gallery,
                                                ),
                                            )
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        onPhotoClick = { photo, sortBy, descending ->
                                            navController.navigateToPhoto(photo, sortBy, descending)
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.PHOTO_VIEWER_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("parentId") { type = NavType.StringType },
                                            navArgument("startId") { type = NavType.StringType },
                                            navArgument("sortBy") {
                                                type = NavType.StringType
                                                defaultValue = SortBy.NAME.name
                                            },
                                            navArgument("desc") {
                                                type = NavType.BoolType
                                                defaultValue = false
                                            },
                                        ),
                                ) { backStackEntry ->
                                    PhotoViewerScreen(
                                        onBack = { navController.popIfCurrent(backStackEntry) },
                                    )
                                }

                                composable(
                                    route = Destination.ITEM_DETAIL_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("itemId") { type = NavType.StringType },
                                            navArgument("itemType") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                            navArgument("seriesId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                        ),
                                ) { backStackEntry ->
                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    ItemDetailScreen(
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onSeasonClick = { season ->
                                            navController.navigateToSeason(season)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        onNavigateToSeerrMedia = { seerrItem ->
                                            navController.navigateToSeerrMedia(seerrItem)
                                        },
                                        onEditMetadataClick = { itemId ->
                                            navController.navigate(
                                                Destination.createEditMetadataRoute(itemId),
                                            )
                                        },
                                        onEditImagesClick = { itemId ->
                                            navController.navigate(
                                                Destination.createEditImagesRoute(itemId),
                                            )
                                        },
                                        onIdentifyClick = { itemId, itemType ->
                                            navController.navigate(
                                                Destination.createIdentifyItemRoute(
                                                    itemId,
                                                    itemType,
                                                ),
                                            )
                                        },
                                        onItemDeleted = {
                                            navController.popIfCurrent(backStackEntry)
                                        },
                                        onShowSnackbar = { message ->
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(message)
                                            }
                                        },
                                        onCollectionCreated = { collectionId, message ->
                                            coroutineScope.launch {
                                                val result =
                                                    snackbarHostState.showSnackbar(
                                                        message = message,
                                                        actionLabel = openCollectionLabel,
                                                        duration = SnackbarDuration.Long,
                                                    )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    navController.navigate(
                                                        Destination.createItemDetailRoute(
                                                            collectionId,
                                                        ),
                                                    )
                                                }
                                            }
                                        },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onPlayClick = { item, selection ->
                                            PlayerLauncher.launch(
                                                context = navController.context,
                                                itemId = item.id,
                                                mediaSourceId =
                                                    selection?.mediaSourceId
                                                        ?: item.sources.firstOrNull()?.id
                                                        ?: "",
                                                audioStreamIndex = selection?.audioStreamIndex,
                                                subtitleStreamIndex =
                                                    selection?.subtitleStreamIndex,
                                                startPositionMs = selection?.startPositionMs ?: 0L,
                                                explicitStart = selection?.explicitStart == true,
                                            )
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.EPISODE_LIST_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("seasonId") { type = NavType.StringType },
                                            navArgument("seasonName") { type = NavType.StringType },
                                        ),
                                ) { backStackEntry ->
                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    ItemDetailScreen(
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onPlayClick = { item, selection ->
                                            if (selection != null) {
                                                PlayerLauncher.launch(
                                                    context = navController.context,
                                                    itemId = item.id,
                                                    mediaSourceId = selection.mediaSourceId,
                                                    audioStreamIndex = selection.audioStreamIndex,
                                                    subtitleStreamIndex =
                                                        selection.subtitleStreamIndex,
                                                    startPositionMs = selection.startPositionMs,
                                                    explicitStart = selection.explicitStart,
                                                )
                                            }
                                        },
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onSeasonClick = { season ->
                                            navController.navigateToSeason(season)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        onNavigateToSeerrMedia = { seerrItem ->
                                            navController.navigateToSeerrMedia(seerrItem)
                                        },
                                        onEditMetadataClick = { itemId ->
                                            navController.navigate(
                                                Destination.createEditMetadataRoute(itemId),
                                            )
                                        },
                                        onEditImagesClick = { itemId ->
                                            navController.navigate(
                                                Destination.createEditImagesRoute(itemId),
                                            )
                                        },
                                        onIdentifyClick = { itemId, itemType ->
                                            navController.navigate(
                                                Destination.createIdentifyItemRoute(
                                                    itemId,
                                                    itemType,
                                                ),
                                            )
                                        },
                                        onItemDeleted = {
                                            navController.popIfCurrent(backStackEntry)
                                        },
                                        onShowSnackbar = { message ->
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(message)
                                            }
                                        },
                                        onCollectionCreated = { collectionId, message ->
                                            coroutineScope.launch {
                                                val result =
                                                    snackbarHostState.showSnackbar(
                                                        message = message,
                                                        actionLabel = openCollectionLabel,
                                                        duration = SnackbarDuration.Long,
                                                    )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    navController.navigate(
                                                        Destination.createItemDetailRoute(
                                                            collectionId,
                                                        ),
                                                    )
                                                }
                                            }
                                        },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.PERSON_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("personId") { type = NavType.StringType },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    PersonScreen(
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onNavigateToSeerrMedia = { seerrItem ->
                                            navController.navigateToSeerrMedia(seerrItem)
                                        },
                                        onNavigateToFilteredMedia = { filterParams ->
                                            navController.navigateToFilteredMedia(filterParams)
                                        },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onShowSnackbar = { message ->
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(message)
                                            }
                                        },
                                        onEditMetadataClick = { personId ->
                                            navController.navigateToEditMetadata(personId)
                                        },
                                        onEditImagesClick = { personId ->
                                            navController.navigateToEditImages(personId)
                                        },
                                        onIdentifyClick = { personId ->
                                            navController.navigate(
                                                Destination.createIdentifyItemRoute(
                                                    personId,
                                                    "Person",
                                                ),
                                            )
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.EDIT_METADATA_ROUTE,
                                    arguments =
                                        listOf(navArgument("itemId") { type = NavType.StringType }),
                                ) {
                                    EditMetadataScreen(
                                        onNavigateUp = { navController.navigateUp() },
                                        onSaveSuccess = { navController.navigateUp() },
                                    )
                                }

                                composable(
                                    route = Destination.IDENTIFY_ITEM_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("itemId") { type = NavType.StringType },
                                            navArgument("itemType") { type = NavType.StringType },
                                        ),
                                ) {
                                    IdentifyScreen(
                                        onNavigateUp = { navController.navigateUp() },
                                        onApplySuccess = { navController.navigateUp() },
                                    )
                                }

                                composable(
                                    route = Destination.EDIT_IMAGES_ROUTE,
                                    arguments =
                                        listOf(navArgument("itemId") { type = NavType.StringType }),
                                ) {
                                    EditImagesScreen(onNavigateUp = { navController.navigateUp() })
                                }

                                composable(
                                    route = Destination.EDIT_LYRICS_ROUTE,
                                    arguments =
                                        listOf(navArgument("itemId") { type = NavType.StringType }),
                                ) {
                                    EditLyricsScreen(onNavigateUp = { navController.navigateUp() })
                                }

                                composable(Destination.FAVORITES.route) {
                                    FavoritesScreen(
                                        onMenuClick = onMenuClick,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        onViewAllClick = { category ->
                                            navController.navigate(
                                                Destination.createFavoritesCategoryRoute(
                                                    category.name,
                                                ),
                                            )
                                        },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onBrowseMediaClick = { navController.browseHome() },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onMusicPlaylistClick = { playlistId ->
                                            navController.navigateToMusicPlaylist(playlistId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        mainUiState = mainUiState,
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(Destination.WATCHLIST.route) {
                                    WatchlistScreen(
                                        onMenuClick = onMenuClick,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onViewAllClick = { category ->
                                            navController.navigate(
                                                Destination.createWatchlistCategoryRoute(
                                                    category.name,
                                                ),
                                            )
                                        },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onBrowseMediaClick = { navController.browseHome() },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        onNavigateToSeerrMedia = { seerrItem ->
                                            navController.navigateToSeerrMedia(seerrItem)
                                        },
                                        onNavigateToFilteredMedia = { filterParams ->
                                            navController.navigateToFilteredMedia(filterParams)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        mainUiState = mainUiState,
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(Destination.REQUESTS.route) {
                                    SeerrImages {
                                        RequestsScreen(
                                            onMenuClick = onMenuClick,
                                            onSearchClick = { navController.navigateToSearch() },
                                            onProfileClick = { navController.navigateToSettings() },
                                            mainUiState = mainUiState,
                                            onNavigateToFilteredMedia = { filterParams ->
                                                navController.navigateToFilteredMedia(filterParams)
                                            },
                                            onItemClick = { jellyfinItemId, itemType ->
                                                val route =
                                                    Destination.createItemDetailRoute(
                                                        itemId = jellyfinItemId,
                                                        itemType = itemType,
                                                    )
                                                navController.navigate(route)
                                            },
                                            onNavigateToSeerrMedia = { seerrItem ->
                                                navController.navigateToSeerrMedia(seerrItem)
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                            widthSizeClass = widthSizeClass,
                                        )
                                    }
                                }

                                composable(Destination.LIVE_TV.route) {
                                    com.makd.afinity.ui.livetv.LiveTvScreen(
                                        onMenuClick = onMenuClick,
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onGuideClick = {
                                            navController.navigate(Destination.LIVE_TV_GUIDE_ROUTE)
                                        },
                                        onChannelsClick = {
                                            navController.navigate(
                                                Destination.LIVE_TV_CHANNELS_ROUTE,
                                            )
                                        },
                                        onRecordingsClick = {
                                            navController.navigate(
                                                Destination.LIVE_TV_RECORDINGS_ROUTE,
                                            )
                                        },
                                        onProgramClick = { programId ->
                                            navController.navigateToLiveTvProgram(programId)
                                        },
                                        mainUiState = mainUiState,
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(Destination.LIVE_TV_GUIDE_ROUTE) {
                                    val up = rememberUpNavigation(navController, it)
                                    com.makd.afinity.ui.livetv.guide.LiveTvGuideScreen(
                                        onBackClick = up.onBack,
                                        mainUiState = mainUiState,
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onChannelClick = { channelId ->
                                            navController.navigateToLiveTvChannel(channelId)
                                        },
                                        onProgramClick = { programId ->
                                            navController.navigateToLiveTvProgram(programId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(Destination.LIVE_TV_CHANNELS_ROUTE) {
                                    val up = rememberUpNavigation(navController, it)
                                    com.makd.afinity.ui.livetv.channels.LiveTvChannelsScreen(
                                        onBackClick = up.onBack,
                                        mainUiState = mainUiState,
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onChannelClick = { channelId ->
                                            navController.navigateToLiveTvChannel(channelId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(Destination.LIVE_TV_RECORDINGS_ROUTE) {
                                    val up = rememberUpNavigation(navController, it)
                                    com.makd.afinity.ui.livetv.recordings.LiveTvRecordingsScreen(
                                        onBackClick = up.onBack,
                                        mainUiState = mainUiState,
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onProgramClick = { programId ->
                                            navController.navigateToLiveTvProgram(programId)
                                        },
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.LIVE_TV_PROGRAM_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("programId") { type = NavType.StringType },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    com.makd.afinity.ui.livetv.program.LiveTvProgramScreen(
                                        onChannelClick = { channelId ->
                                            navController.navigateToLiveTvChannel(channelId)
                                        },
                                        onProgramClick = { programId ->
                                            navController.navigateToLiveTvProgram(programId)
                                        },
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.LIVE_TV_CHANNEL_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("channelId") { type = NavType.StringType },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    com.makd.afinity.ui.livetv.channel.LiveTvChannelScreen(
                                        onProgramClick = { programId ->
                                            navController.navigateToLiveTvProgram(programId)
                                        },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.FILTERED_MEDIA_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("filterType") { type = NavType.StringType },
                                            navArgument("filterId") { type = NavType.IntType },
                                            navArgument("filterName") { type = NavType.StringType },
                                            navArgument("filterData") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                        ),
                                ) { backStackEntry ->
                                    val filterTypeString =
                                        backStackEntry.arguments?.getString("filterType")
                                            ?: return@composable
                                    val filterId =
                                        backStackEntry.arguments?.getInt("filterId")
                                            ?: return@composable
                                    val filterName =
                                        backStackEntry.arguments?.getString("filterName")
                                            ?: return@composable

                                    val filterData =
                                        backStackEntry.arguments?.getString("filterData")

                                    val filterType = FilterType.valueOf(filterTypeString)
                                    val filterParams =
                                        FilterParams(filterType, filterId, filterName, filterData)

                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    SeerrImages {
                                        FilteredMediaScreen(
                                            onBackClick = up.onBack,
                                            filterParams = filterParams,
                                            onSearchClick = { navController.navigateToSearch() },
                                            onProfileClick = { navController.navigateToSettings() },
                                            mainUiState = mainUiState,
                                            onItemClick = { jellyfinItemId, itemType ->
                                                val route =
                                                    Destination.createItemDetailRoute(
                                                        itemId = jellyfinItemId,
                                                        itemType = itemType,
                                                    )
                                                navController.navigate(route)
                                            },
                                            onNavigateToSeerrMedia = { seerrItem ->
                                                navController.navigateToSeerrMedia(seerrItem)
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                            widthSizeClass = widthSizeClass,
                                        )
                                    }
                                }

                                composable(
                                    route = Destination.FAVORITES_CATEGORY_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("category") { type = NavType.StringType },
                                        ),
                                ) { backStackEntry ->
                                    val categoryName =
                                        backStackEntry.arguments?.getString("category")
                                            ?: return@composable
                                    val category = FavoritesCategory.valueOf(categoryName)

                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    FavoritesCategoryScreen(
                                        onBackClick = up.onBack,
                                        category = category,
                                        mainUiState = mainUiState,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onMusicPlaylistClick = { playlistId ->
                                            navController.navigateToMusicPlaylist(playlistId)
                                        },
                                        widthSizeClass = widthSizeClass,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.DOWNLOADED_CATEGORY_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("category") { type = NavType.StringType },
                                        ),
                                ) { backStackEntry ->
                                    val categoryName =
                                        backStackEntry.arguments?.getString("category")
                                            ?: return@composable
                                    val category = DownloadedCategory.valueOf(categoryName)
                                    val homeEntry =
                                        remember(backStackEntry) {
                                            navController.getBackStackEntry(Destination.HOME.route)
                                        }
                                    val homeViewModel: HomeViewModel = hiltViewModel(homeEntry)

                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    DownloadedCategoryScreen(
                                        onBackClick = up.onBack,
                                        category = category,
                                        mainUiState = mainUiState,
                                        homeViewModel = homeViewModel,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onAbsItemClick = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onOpenMusicPlayer = {
                                            navController.navigateToMusicPlayer()
                                        },
                                        widthSizeClass = widthSizeClass,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.FRANCHISE_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("franchiseId") {
                                                type = NavType.StringType
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    FranchiseScreen(
                                        onBackClick = up.onBack,
                                        mainUiState = mainUiState,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        widthSizeClass = widthSizeClass,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.WATCH_PATH_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("packId") { type = NavType.StringType },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    WatchPathScreen(
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onRequestClick = { node ->
                                            navController.navigate(
                                                Destination.createSeerrMediaRoute(
                                                    mediaType =
                                                        if (node.type == WatchPathNodeType.TV) "tv"
                                                        else "movie",
                                                    tmdbId = node.tmdb,
                                                    title = node.title,
                                                ),
                                            )
                                        },
                                        onCharactersClick = { packId, routeId ->
                                            navController.navigate(
                                                Destination.createWatchPathCharactersRoute(
                                                    packId,
                                                    routeId,
                                                ),
                                            )
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.WATCH_PATH_CHARACTERS_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("packId") { type = NavType.StringType },
                                            navArgument("routeId") { type = NavType.StringType },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    WatchPathCharactersScreen(
                                        onBackClick = up.onBack,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onRequestClick = { node ->
                                            navController.navigate(
                                                Destination.createSeerrMediaRoute(
                                                    mediaType =
                                                        if (node.type == WatchPathNodeType.TV) "tv"
                                                        else "movie",
                                                    tmdbId = node.tmdb,
                                                    title = node.title,
                                                ),
                                            )
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.WATCHLIST_CATEGORY_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("category") { type = NavType.StringType },
                                        ),
                                ) { backStackEntry ->
                                    val categoryName =
                                        backStackEntry.arguments?.getString("category")
                                            ?: return@composable
                                    val category = WatchlistCategory.valueOf(categoryName)

                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    WatchlistCategoryScreen(
                                        onBackClick = up.onBack,
                                        category = category,
                                        mainUiState = mainUiState,
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        widthSizeClass = widthSizeClass,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.SEERR_MEDIA_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("seerrMediaType") {
                                                type = NavType.StringType
                                            },
                                            navArgument("seerrTmdbId") { type = NavType.IntType },
                                            navArgument("seerrTitle") {
                                                type = NavType.StringType
                                                defaultValue = ""
                                            },
                                            navArgument("seerrBackdrop") {
                                                type = NavType.StringType
                                                defaultValue = ""
                                            },
                                            navArgument("seerrPoster") {
                                                type = NavType.StringType
                                                defaultValue = ""
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    SeerrImages {
                                        com.makd.afinity.ui.requests.SeerrMediaDetailScreen(
                                            onItemClick = { jellyfinItemId, itemType ->
                                                val route =
                                                    Destination.createItemDetailRoute(
                                                        itemId = jellyfinItemId,
                                                        itemType = itemType,
                                                    )
                                                navController.navigate(route)
                                            },
                                            onNavigateToFilteredMedia = { filterParams ->
                                                navController.navigateToFilteredMedia(filterParams)
                                            },
                                            onNavigateToSeerrMedia = { seerrItem ->
                                                navController.navigateToSeerrMedia(seerrItem)
                                            },
                                            onBackClick = up.onBack,
                                            onNavigateHome = up.onHome,
                                            modifier = Modifier.fillMaxSize(),
                                            widthSizeClass = widthSizeClass,
                                        )
                                    }
                                }

                                composable(Destination.SEARCH_ROUTE) {
                                    SearchScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        onSeriesClick = { seriesId ->
                                            navController.navigateToSeries(seriesId)
                                        },
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId)
                                        },
                                        onGenreClick = { genre ->
                                            val route = Destination.createGenreResultsRoute(genre)
                                            navController.navigate(route)
                                        },
                                        onAudiobookshelfItemClick = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        onAudiobookshelfGenreClick = { genre ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfGenreResultsRoute(
                                                    genre,
                                                ),
                                            )
                                        },
                                        onNavigateToSeerrMedia = { seerrItem ->
                                            navController.navigateToSeerrMedia(seerrItem)
                                        },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onMusicPlaylistClick = { playlistId ->
                                            navController.navigate(
                                                Destination.createPlaylistRoute(playlistId),
                                            )
                                        },
                                        onEditMetadataClick = { itemId ->
                                            navController.navigateToEditMetadata(itemId)
                                        },
                                        onEditImagesClick = { itemId ->
                                            navController.navigateToEditImages(itemId)
                                        },
                                        onEditLyricsClick = { itemId ->
                                            navController.navigateToEditLyrics(itemId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.GENRE_RESULTS_ROUTE,
                                    arguments =
                                        listOf(navArgument("genre") { type = NavType.StringType }),
                                ) {
                                    GenreResultsScreen(
                                        genre = it.arguments?.getString("genre") ?: "",
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onItemClick = { item ->
                                            navController.navigateToItem(item)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.AUDIOBOOKSHELF_GENRE_RESULTS_ROUTE,
                                    arguments =
                                        listOf(navArgument("genre") { type = NavType.StringType }),
                                ) {
                                    AudiobookshelfGenreResultsScreen(
                                        genre = it.arguments?.getString("genre") ?: "",
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onItemClick = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(Destination.SETTINGS_ROUTE) {
                                    SettingsScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onAddAccountClick = { serverUrl ->
                                            navController.navigate(
                                                Destination.createLoginRoute(serverUrl = serverUrl),
                                            )
                                        },
                                        onControlPanelClick = {
                                            navController.navigate(Destination.ADMIN_SERVER_ROUTE) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onAppearanceClick = {
                                            navController.navigate(
                                                Destination.APPEARANCE_OPTIONS_ROUTE,
                                            )
                                        },
                                        onPlayerOptionsClick = {
                                            navController.navigate(Destination.PLAYER_OPTIONS_ROUTE)
                                        },
                                        onStorageClick = {
                                            navController.navigate(
                                                Destination.STORAGE_SETTINGS_ROUTE,
                                            )
                                        },
                                        onDownloadSettingsClick = {
                                            navController.navigate(
                                                Destination.DOWNLOAD_SETTINGS_ROUTE,
                                            )
                                        },
                                        onServerManagementClick = {
                                            navController.navigate(
                                                Destination.SERVER_MANAGEMENT_ROUTE,
                                            )
                                        },
                                        onServicesHubClick = {
                                            navController.navigate(
                                                Destination.createServicesHubRoute("manual"),
                                            )
                                        },
                                        onLogsClick = {
                                            navController.navigate(Destination.createLogsRoute())
                                        },
                                        onLicensesClick = {
                                            navController.navigate(Destination.LICENSES_ROUTE)
                                        },
                                        onAbsItemClick = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        onAddServerClick = {
                                            navController.navigate(
                                                Destination.createAddEditServerRoute(
                                                    serverId = null,
                                                ),
                                            )
                                        },
                                        onEditServerClick = { serverId ->
                                            navController.navigate(
                                                Destination.createAddEditServerRoute(
                                                    serverId = serverId,
                                                ),
                                            )
                                        },
                                        onOpenYourYear = { year ->
                                            navController.navigate(
                                                Destination.createYourYearRoute(year),
                                            )
                                        },
                                    )
                                }

                                composable(Destination.DOWNLOAD_SETTINGS_ROUTE) {
                                    DownloadSettingsScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onNavigateToAbsItem = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(Destination.STORAGE_SETTINGS_ROUTE) {
                                    StorageSettingsScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(Destination.PLAYER_OPTIONS_ROUTE) {
                                    PlayerOptionsScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(Destination.APPEARANCE_OPTIONS_ROUTE) {
                                    AppearanceOptionsScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onCustomSectionsClick =
                                            dropUnlessResumed {
                                                navController.navigate(
                                                    Destination.CUSTOM_SECTIONS_ROUTE,
                                                )
                                            },
                                    )
                                }

                                composable(Destination.CUSTOM_SECTIONS_ROUTE) {
                                    CustomSectionsScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                    )
                                }

                                composable(Destination.LICENSES_ROUTE) {
                                    LicensesScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                    )
                                }

                                composable(Destination.LOGS_ROUTE) {
                                    LogViewerScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                    )
                                }

                                composable(Destination.SERVER_MANAGEMENT_ROUTE) {
                                    ServerManagementScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onAddServerClick = {
                                            val route =
                                                Destination.createAddEditServerRoute(
                                                    serverId = null,
                                                )
                                            navController.navigate(route)
                                        },
                                        onEditServerClick = { serverId ->
                                            val route =
                                                Destination.createAddEditServerRoute(
                                                    serverId = serverId,
                                                )
                                            navController.navigate(route)
                                        },
                                        onOpenControlPanel = {
                                            navController.navigate(Destination.ADMIN_SERVER_ROUTE) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onLoginToServer = { serverUrl ->
                                            navController.navigate(
                                                Destination.createLoginRoute(serverUrl = serverUrl),
                                            )
                                        },
                                    )
                                }

                                composable(Destination.ADMIN_SERVER_ROUTE) {
                                    ControlPanelRoute(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                    )
                                }

                                composable(
                                    route = Destination.ADD_EDIT_SERVER_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("serverId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                        ),
                                ) {
                                    AddEditServerScreen(
                                        onBackClick =
                                            dropUnlessResumed { navController.popBackStack() },
                                    )
                                }

                                composable(
                                    route = Destination.LOGIN_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("serverUrl") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    LoginScreen(
                                        onBackClick = if (up.hasPrevious) up.onBack else null,
                                        onLoginSuccess = {
                                            coroutineScope.launch {
                                                val target =
                                                    if (viewModel.isOnboardingFirstRunDone()) {
                                                        Destination.HOME.route
                                                    } else {
                                                        Destination.createServicesHubRoute(
                                                            "firstRun",
                                                        )
                                                    }
                                                Timber.d("Login success → $target")
                                                navController.navigate(target) {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.SERVICES_HUB_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("entry") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = "firstRun"
                                            },
                                        ),
                                ) { backStackEntry ->
                                    val entry =
                                        backStackEntry.arguments?.getString("entry") ?: "firstRun"
                                    ServicesHubScreen(
                                        onFinish = {
                                            if (!navController.popBackStack()) {
                                                navController.navigate(Destination.HOME.route) {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            }
                                        },
                                        onNavigateToServerManagement = {
                                            navController.navigate(
                                                Destination.SERVER_MANAGEMENT_ROUTE,
                                            ) {
                                                launchSingleTop = true
                                            }
                                        },
                                        finishLabel =
                                            if (entry == "manual") R.string.services_hub_finish_done
                                            else R.string.services_hub_finish_go_to_app,
                                        showRatings = entry == "manual",
                                        showAppBar = entry == "manual",
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                composable(
                                    route = Destination.MUSIC_LIBRARY_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("libraryId") { type = NavType.StringType },
                                            navArgument("libraryName") {
                                                type = NavType.StringType
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    MusicLibraryScreen(
                                        onBackClick = up.onBack,
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onBrowseClick = { libraryId, libraryName, tab ->
                                            navController.navigate(
                                                Destination.createMusicBrowseRoute(
                                                    libraryId = libraryId,
                                                    libraryName = libraryName,
                                                    tab = tab,
                                                ),
                                            )
                                        },
                                        onOpenMusicPlayer = {
                                            navController.navigateToMusicPlayer()
                                        },
                                        onMenuClick = libraryMenuClick,
                                    )
                                }

                                composable(
                                    route = Destination.MUSIC_BROWSE_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("libraryId") { type = NavType.StringType },
                                            navArgument("libraryName") {
                                                type = NavType.StringType
                                            },
                                            navArgument("tab") { type = NavType.StringType },
                                        ),
                                ) { backStackEntry ->
                                    val tabName =
                                        backStackEntry.arguments?.getString("tab") ?: "Albums"
                                    val tab =
                                        LibraryFilter.entries.firstOrNull { it.name == tabName }
                                            ?: LibraryFilter.Albums
                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    MusicBrowseScreen(
                                        onBackClick = up.onBack,
                                        tab = tab,
                                        onProfileClick = { navController.navigateToSettings() },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onMusicPlaylistClick = { playlistId ->
                                            navController.navigateToMusicPlaylist(playlistId)
                                        },
                                        onMusicGenreClick = { genre, libraryId ->
                                            navController.navigate(
                                                Destination.createMusicGenreRoute(
                                                    genreName = genre.name,
                                                    imageUrl = genre.imageUrl,
                                                    genreId = genre.id,
                                                    libraryId = libraryId,
                                                ),
                                            )
                                        },
                                        onOpenMusicPlayer = {
                                            navController.navigateToMusicPlayer()
                                        },
                                        onEditMetadataClick = { itemId ->
                                            navController.navigateToEditMetadata(itemId)
                                        },
                                        onEditImagesClick = { itemId ->
                                            navController.navigateToEditImages(itemId)
                                        },
                                        onEditLyricsClick = { itemId ->
                                            navController.navigateToEditLyrics(itemId)
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.AUDIOBOOK_DETAIL_ROUTE,
                                    arguments =
                                        listOf(navArgument("itemId") { type = NavType.StringType }),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    AudiobookDetailScreen(
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId.toString())
                                        },
                                        onPlayClick = { book, startSeconds ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfPlayerRoute(
                                                    itemId =
                                                        book.playableParts.first().id.toString(),
                                                    startPosition = startSeconds,
                                                    source = Destination.AUDIOBOOK_SOURCE_JELLYFIN,
                                                ),
                                            )
                                        },
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.BOOK_DETAIL_ROUTE,
                                    arguments =
                                        listOf(navArgument("itemId") { type = NavType.StringType }),
                                ) {
                                    val bookContext = LocalContext.current
                                    val up = rememberUpNavigation(navController, it)
                                    BookDetailScreen(
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onPersonClick = { personId ->
                                            navController.navigateToPerson(personId.toString())
                                        },
                                        onBookClick = { book ->
                                            navController.navigateToItem(book)
                                        },
                                        onReadClick = { book ->
                                            if (book.format == BookFormat.EPUB) {
                                                bookContext.startActivity(
                                                    EpubReaderActivity.intent(bookContext, book.id),
                                                )
                                            } else {
                                                navController.navigate(
                                                    Destination.createBookReaderRoute(
                                                        book.id.toString(),
                                                    ),
                                                )
                                            }
                                        },
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.BOOK_READER_ROUTE,
                                    arguments =
                                        listOf(navArgument("itemId") { type = NavType.StringType }),
                                ) { backStackEntry ->
                                    val readerContext = LocalContext.current
                                    PageReaderScreen(
                                        onBack = { navController.popIfCurrent(backStackEntry) },
                                        onOpenBook = { next ->
                                            if (next.format == BookFormat.EPUB) {
                                                navController.popIfCurrent(backStackEntry)
                                                readerContext.startActivity(
                                                    EpubReaderActivity.intent(
                                                        readerContext,
                                                        next.id,
                                                    ),
                                                )
                                            } else {
                                                navController.navigate(
                                                    Destination.createBookReaderRoute(
                                                        next.id.toString(),
                                                    ),
                                                ) {
                                                    popUpTo(Destination.BOOK_READER_ROUTE) {
                                                        inclusive = true
                                                    }
                                                }
                                            }
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.MUSIC_ALBUM_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("albumId") { type = NavType.StringType },
                                        ),
                                ) { backStackEntry ->
                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    MusicAlbumScreen(
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onMusicVideoClick = { videoId ->
                                            navController.navigate(
                                                Destination.createItemDetailRoute(videoId),
                                            )
                                        },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onEditMetadataClick = { itemId ->
                                            navController.navigateToEditMetadata(itemId)
                                        },
                                        onEditImagesClick = { itemId ->
                                            navController.navigateToEditImages(itemId)
                                        },
                                        onEditLyricsClick = { itemId ->
                                            navController.navigateToEditLyrics(itemId)
                                        },
                                        onIdentifyClick = { itemId ->
                                            navController.navigate(
                                                Destination.createIdentifyItemRoute(
                                                    itemId,
                                                    "MusicAlbum",
                                                ),
                                            )
                                        },
                                        onNavigateUp = {
                                            navController.popIfCurrent(backStackEntry)
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.MUSIC_ARTIST_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("artistId") { type = NavType.StringType },
                                        ),
                                ) { backStackEntry ->
                                    val up = rememberUpNavigation(navController, backStackEntry)
                                    MusicArtistScreen(
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onMusicVideoClick = { videoId ->
                                            navController.navigate(
                                                Destination.createItemDetailRoute(videoId),
                                            )
                                        },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onEditMetadataClick = { itemId ->
                                            navController.navigateToEditMetadata(itemId)
                                        },
                                        onEditImagesClick = { itemId ->
                                            navController.navigateToEditImages(itemId)
                                        },
                                        onEditLyricsClick = { itemId ->
                                            navController.navigateToEditLyrics(itemId)
                                        },
                                        onNavigateUp = {
                                            navController.popIfCurrent(backStackEntry)
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.PLAYLIST_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("playlistId") { type = NavType.StringType },
                                            navArgument("audioOnly") {
                                                type = NavType.StringType
                                                defaultValue = "false"
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    PlaylistScreen(
                                        onPlaylistDeleted = { navController.popBackStack() },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onEditMetadataClick = { itemId ->
                                            navController.navigateToEditMetadata(itemId)
                                        },
                                        onEditImagesClick = { itemId ->
                                            navController.navigateToEditImages(itemId)
                                        },
                                        onEditLyricsClick = { itemId ->
                                            navController.navigateToEditLyrics(itemId)
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.MUSIC_GENRE_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("genreName") { type = NavType.StringType },
                                            navArgument("imageUrl") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                            navArgument("genreId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                            navArgument("libraryId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    MusicGenreScreen(
                                        onMusicAlbumClick = { albumId ->
                                            navController.navigateToMusicAlbum(albumId)
                                        },
                                        onMusicArtistClick = { artistId ->
                                            navController.navigateToMusicArtist(artistId)
                                        },
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onEditMetadataClick = { itemId ->
                                            navController.navigateToEditMetadata(itemId)
                                        },
                                        onEditImagesClick = { itemId ->
                                            navController.navigateToEditImages(itemId)
                                        },
                                        onEditLyricsClick = { itemId ->
                                            navController.navigateToEditLyrics(itemId)
                                        },
                                    )
                                }

                                composable(Destination.AUDIOBOOKSHELF_LIBRARIES_ROUTE) {
                                    AudiobookshelfLibrariesScreen(
                                        onMenuClick = onMenuClick,
                                        onNavigateToItem = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        onNavigateToPlayer = { itemId, episodeId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfPlayerRoute(
                                                    itemId = itemId,
                                                    episodeId = episodeId,
                                                ),
                                            )
                                        },
                                        onNavigateToSeries = { seriesId, libraryId, seriesName ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfSeriesRoute(
                                                    seriesId,
                                                    libraryId,
                                                    seriesName,
                                                ),
                                            )
                                        },
                                        onNavigateToSeriesList = {
                                            navController.navigate(
                                                Destination.createAudiobookshelfSeriesListRoute(),
                                            )
                                        },
                                        onNavigateToLibrary = { libraryId, libraryName ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfLibraryRoute(
                                                    libraryId,
                                                    libraryName,
                                                ),
                                            )
                                        },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        mainUiState = mainUiState,
                                        widthSizeClass = widthSizeClass,
                                        onShowSnackbar = { message, actionLabel, onAction ->
                                            transientSnackbar.show(message, actionLabel, onAction)
                                        },
                                        onNavigateToRewind = { year ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfRewindRoute(year),
                                            )
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.AUDIOBOOKSHELF_REWIND_ROUTE,
                                    arguments =
                                        listOf(navArgument("year") { type = NavType.StringType }),
                                ) {
                                    AbsRewindScreen(
                                        onClose =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onShowMessage = { message ->
                                            transientSnackbar.show(message)
                                        },
                                        onOpenYourYear = { year ->
                                            navController.navigate(
                                                Destination.createYourYearRoute(year),
                                            ) {
                                                popUpTo(Destination.AUDIOBOOKSHELF_REWIND_ROUTE) {
                                                    inclusive = true
                                                }
                                            }
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.YOUR_YEAR_ROUTE,
                                    arguments =
                                        listOf(navArgument("year") { type = NavType.StringType }),
                                ) {
                                    YourYearScreen(
                                        onClose =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onShowMessage = { message ->
                                            transientSnackbar.show(message)
                                        },
                                        onOpenAudiobooks = { year ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfRewindRoute(year),
                                            ) {
                                                popUpTo(Destination.YOUR_YEAR_ROUTE) {
                                                    inclusive = true
                                                }
                                            }
                                        },
                                    )
                                }

                                composable(Destination.AUDIOBOOKSHELF_SERIES_LIST_ROUTE) {
                                    val up = rememberUpNavigation(navController, it)
                                    AudiobookshelfSeriesListScreen(
                                        onBackClick = up.onBack,
                                        onNavigateToItem = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        mainUiState = mainUiState,
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.AUDIOBOOKSHELF_LIBRARY_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("libraryId") { type = NavType.StringType },
                                            navArgument("libraryName") {
                                                type = NavType.StringType
                                            },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    AudiobookshelfLibraryScreen(
                                        onBackClick = up.onBack,
                                        onNavigateToItem = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        onSearchClick = { navController.navigateToSearch() },
                                        onProfileClick = { navController.navigateToSettings() },
                                        mainUiState = mainUiState,
                                    )
                                }

                                composable(
                                    route = Destination.AUDIOBOOKSHELF_ITEM_ROUTE,
                                    arguments =
                                        listOf(navArgument("itemId") { type = NavType.StringType }),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    AudiobookshelfItemScreen(
                                        onBackClick = up.onBack,
                                        onNavigateHome = up.onHome,
                                        onNavigateToPlayer = {
                                            itemId,
                                            episodeId,
                                            startPosition,
                                            episodeSort,
                                            includePlayed ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfPlayerRoute(
                                                    itemId,
                                                    episodeId,
                                                    startPosition,
                                                    episodeSort,
                                                    includePlayed,
                                                ),
                                            )
                                        },
                                        onNavigateToSeries = { seriesId, libraryId, seriesName ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfSeriesRoute(
                                                    seriesId,
                                                    libraryId,
                                                    seriesName,
                                                ),
                                            )
                                        },
                                        onNavigateToItem = { itemId ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfItemRoute(itemId),
                                            )
                                        },
                                        widthSizeClass = widthSizeClass,
                                    )
                                }

                                composable(
                                    route = Destination.AUDIOBOOKSHELF_SERIES_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("seriesId") { type = NavType.StringType },
                                            navArgument("libraryId") { type = NavType.StringType },
                                            navArgument("seriesName") { type = NavType.StringType },
                                        ),
                                ) {
                                    val up = rememberUpNavigation(navController, it)
                                    AudiobookshelfSeriesScreen(
                                        onBackClick = up.onBack,
                                        onNavigateHome = up.onHome,
                                        onNavigateToPlayer = { itemId, episodeId, startPosition ->
                                            navController.navigate(
                                                Destination.createAudiobookshelfPlayerRoute(
                                                    itemId = itemId,
                                                    episodeId = episodeId,
                                                    startPosition = startPosition,
                                                ),
                                            )
                                        },
                                    )
                                }

                                composable(
                                    route = Destination.AUDIOBOOKSHELF_PLAYER_ROUTE,
                                    arguments =
                                        listOf(
                                            navArgument("itemId") { type = NavType.StringType },
                                            navArgument("episodeId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                            navArgument("startPosition") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                            navArgument("episodeSort") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                            navArgument("includePlayed") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                            navArgument("source") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            },
                                        ),
                                ) {
                                    AudiobookshelfPlayerScreen(
                                        onNavigateBack =
                                            dropUnlessResumed { navController.popBackStack() },
                                        animatedVisibilityScope = this@composable,
                                    )
                                }

                                composable(route = Destination.MUSIC_PLAYER_ROUTE) { playerEntry ->
                                    MusicPlayerScreen(
                                        onNavigateBack =
                                            dropUnlessResumed { navController.popBackStack() },
                                        onNavigateToAlbum = { albumId ->
                                            if (playerEntry.isResumed()) {
                                                navController.leaveMusicPlayerForAlbum(albumId)
                                            }
                                        },
                                        onNavigateToArtist = { artistId ->
                                            if (playerEntry.isResumed()) {
                                                navController.leaveMusicPlayerForArtist(artistId)
                                            }
                                        },
                                        animatedVisibilityScope = this@composable,
                                    )
                                }
                            }

                            SnackbarHost(
                                hostState = snackbarHostState,
                                snackbar = { data -> AFinitySnackbar(data) },
                                modifier =
                                    Modifier.align(Alignment.BottomCenter)
                                        .padding(
                                            bottom = max(globalPlayerOffset, navBarBottom) + 8.dp,
                                        ),
                            )

                            AnimatedVisibility(
                                visible = miniPlayerState != null && !isPreAuth,
                                enter = slideInVertically { it },
                                exit = slideOutVertically { it },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            ) {
                                if (miniPlayerState != null) {
                                    AudioMiniPlayer(
                                        state = miniPlayerState,
                                        progress = miniPlayerProgress,
                                        modifier =
                                            Modifier.navigationBarsPadding().onSizeChanged { size ->
                                                if (size.height > 0) {
                                                    miniPlayerCardHeight =
                                                        with(density) { size.height.toDp() }
                                                }
                                            },
                                        animatedVisibilityScope = this@AnimatedVisibility,
                                        onPlayPauseClick = {
                                            when (miniPlayerState) {
                                                is AudioMiniPlayerState.Abs ->
                                                    if (viewModel.audiobookshelfPlayer.isPlaying())
                                                        viewModel.audiobookshelfPlayer.pause()
                                                    else viewModel.audiobookshelfPlayer.play()
                                                is AudioMiniPlayerState.Music ->
                                                    if (musicPlaybackState.isPlaying)
                                                        viewModel.musicPlaybackManager.pause()
                                                    else viewModel.musicPlaybackManager.play()
                                            }
                                        },
                                        onBackward = {
                                            when (miniPlayerState) {
                                                is AudioMiniPlayerState.Abs ->
                                                    viewModel.audiobookshelfPlayer.skipBackward()

                                                is AudioMiniPlayerState.Music ->
                                                    viewModel.musicPlaybackManager.skipToPrevious()
                                            }
                                        },
                                        onForward = {
                                            when (miniPlayerState) {
                                                is AudioMiniPlayerState.Abs ->
                                                    viewModel.audiobookshelfPlayer.skipForward()

                                                is AudioMiniPlayerState.Music ->
                                                    viewModel.musicPlaybackManager.skipToNext()
                                            }
                                        },
                                        onCloseClick = {
                                            when (miniPlayerState) {
                                                is AudioMiniPlayerState.Abs -> {
                                                    Timber.tag("ABS-MiniPlayer")
                                                        .d(
                                                            "MainNavigation: ABS onCloseClick — calling pause()+closeSession()",
                                                        )
                                                    viewModel.audiobookshelfPlayer.pause()
                                                    viewModel.audiobookshelfPlayer.closeSession()
                                                }
                                                is AudioMiniPlayerState.Music -> {
                                                    Timber.tag("ABS-MiniPlayer")
                                                        .d(
                                                            "MainNavigation: Music onCloseClick — calling stop()+ACTION_STOP",
                                                        )
                                                    if (
                                                        viewModel.castManager.castState.value
                                                            .isMusicCasting
                                                    ) {
                                                        viewModel.castManager.stop()
                                                    }
                                                    viewModel.musicPlaybackManager.stop()
                                                    navController.context.startService(
                                                        android.content
                                                            .Intent(
                                                                navController.context,
                                                                com.makd.afinity.player
                                                                        .AudioService::class
                                                                    .java,
                                                            )
                                                            .setAction(
                                                                com.makd.afinity.player.AudioService
                                                                    .ACTION_STOP,
                                                            ),
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            when (miniPlayerState) {
                                                is AudioMiniPlayerState.Abs -> {
                                                    val itemId = audiobookshelfPlaybackState.itemId
                                                    val episodeId =
                                                        audiobookshelfPlaybackState.episodeId
                                                    val source =
                                                        Destination.AUDIOBOOK_SOURCE_JELLYFIN
                                                            .takeIf {
                                                                audiobookshelfPlaybackState
                                                                    .source ==
                                                                    AudiobookSource.JELLYFIN
                                                            }
                                                    if (itemId != null) {
                                                        navController.navigate(
                                                            Destination
                                                                .createAudiobookshelfPlayerRoute(
                                                                    itemId = itemId,
                                                                    episodeId = episodeId,
                                                                    source = source,
                                                                ),
                                                        )
                                                    }
                                                }
                                                is AudioMiniPlayerState.Music ->
                                                    navController.navigate(
                                                        Destination.MUSIC_PLAYER_ROUTE,
                                                    )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                drawerBody()

                if (navigationDrawerEnabled) {
                    ModalWideNavigationRail(
                        state = railState,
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
                    ) {
                        AppNavigationDrawerContent(
                            currentDestination = currentDestination,
                            userName = mainUiState.userName,
                            userProfileImageUrl = mainUiState.userProfileImageUrl,
                            serverName = serverName,
                            connectionType = connectionType,
                            isAdmin = isAdmin,
                            isOffline = isOffline,
                            favoritesCount = favoritesCount,
                            watchlistCount = watchlistCount,
                            isJellyseerrAuthenticated = isJellyseerrAuthenticated,
                            isAudiobookshelfAuthenticated = isAudiobookshelfAuthenticated,
                            hasLiveTvAccess = hasLiveTvAccess,
                            librariesInDrawer = drawerLibrariesMode == DrawerLibrariesMode.SCREEN,
                            libraries = if (showIndividualLibraries) libraries else emptyList(),
                            selectedLibraryId = selectedLibraryId,
                            onDestinationClick = { destination ->
                                coroutineScope.launch { railState.collapse() }
                                navController.navigate(destination.route) {
                                    popUpTo(Destination.HOME.route) {
                                        saveState = !isOnLibraryEntry
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onLibraryClick = { library ->
                                coroutineScope.launch { railState.collapse() }
                                if (library.id.toString() != selectedLibraryId) {
                                    navController.navigate(
                                        Destination.createLibraryRoute(library),
                                    ) {
                                        popUpTo(Destination.HOME.route) {
                                            saveState = !isOnLibraryEntry
                                        }
                                    }
                                }
                            },
                            onSettingsClick = {
                                coroutineScope.launch { railState.collapse() }
                                navController.navigate(Destination.createSettingsRoute())
                            },
                            onAddAccountClick = { server ->
                                coroutineScope.launch { railState.collapse() }
                                navController.navigate(
                                    Destination.createLoginRoute(serverUrl = server.address),
                                )
                            },
                            onCloseDrawer = { coroutineScope.launch { railState.collapse() } },
                        )
                    }
                }
            }
        }

        val isAuthenticating = authState !is AuthenticationState.Authenticated

        AnimatedVisibility(
            visible =
                currentRoute != Destination.LOGIN_ROUTE &&
                    (isAuthenticating || appLoadingState.isLoading),
            enter = fadeIn(animationSpec = tween(400)),
            exit = fadeOut(animationSpec = tween(400)),
        ) {
            AfinitySplashScreen(
                statusText =
                    if (isAuthenticating) {
                        stringResource(R.string.splash_status_authenticating)
                    } else {
                        appLoadingState.loadingPhase.ifEmpty {
                            stringResource(R.string.status_loading)
                        }
                    },
                progress = if (isAuthenticating) null else appLoadingState.loadingProgress,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    if (!isPreAuth) {
        GlobalUpdateDialog(updateManager = updateManager)

        val needsLocalNetworkPermission by
            mainViewModel.needsLocalNetworkPermission.collectAsStateWithLifecycle()

        if (needsLocalNetworkPermission) {
            AlertDialog(
                properties = afinityDialogProperties(),
                onDismissRequest = mainViewModel::dismissLocalNetworkPermissionPrompt,
                title = { Text(text = stringResource(R.string.local_network_permission_title)) },
                text = {
                    Text(text = stringResource(R.string.local_network_permission_offline_body))
                },
                confirmButton = {
                    LocalNetworkPermissionGrantButton(
                        onGranted = mainViewModel::onLocalNetworkPermissionGranted,
                    )
                },
                dismissButton = {
                    TextButton(onClick = mainViewModel::dismissLocalNetworkPermissionPrompt) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                },
            )
        }

        val unsupportedServerVersion by
            viewModel.unsupportedServerVersion.collectAsStateWithLifecycle()

        val onEscapeRoute =
            currentRoute == Destination.SERVER_MANAGEMENT_ROUTE ||
                currentRoute == Destination.ADD_EDIT_SERVER_ROUTE

        if (unsupportedServerVersion != null && !onEscapeRoute) {
            var showSessionSwitcher by rememberSaveable { mutableStateOf(false) }
            val sessionSwitcherSheetState = rememberAfinitySheetState()

            UnsupportedServerDialog(
                version = unsupportedServerVersion,
                onSwitchAccount = { showSessionSwitcher = true },
                onServerSettings = {
                    navController.navigate(Destination.createServerManagementRoute())
                },
            )

            if (showSessionSwitcher) {
                SessionSwitcherBottomSheet(
                    onDismiss = { showSessionSwitcher = false },
                    onAddAccountClick = { server ->
                        showSessionSwitcher = false
                        navController.navigate(
                            Destination.createLoginRoute(serverUrl = server.address),
                        )
                    },
                    sheetState = sessionSwitcherSheetState,
                )
            }
        }
    }
}

private fun NavBackStackEntry.isResumed(): Boolean =
    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

private fun NavController.leaveMusicPlayerForAlbum(albumId: String) {
    leaveMusicPlayerFor(
        route = Destination.createMusicAlbumRoute(albumId),
        pattern = Destination.MUSIC_ALBUM_ROUTE,
        argName = "albumId",
        argValue = albumId,
    )
}

private fun NavController.leaveMusicPlayerForArtist(artistId: String) {
    leaveMusicPlayerFor(
        route = Destination.createMusicArtistRoute(artistId),
        pattern = Destination.MUSIC_ARTIST_ROUTE,
        argName = "artistId",
        argValue = artistId,
    )
}

private fun NavController.leaveMusicPlayerFor(
    route: String,
    pattern: String,
    argName: String,
    argValue: String,
) {
    val previous = previousBackStackEntry
    val alreadyBehind =
        previous?.destination?.route == pattern &&
            previous.arguments?.getString(argName) == argValue
    if (alreadyBehind) {
        popBackStack()
    } else {
        navigate(route) { popUpTo(Destination.MUSIC_PLAYER_ROUTE) { inclusive = true } }
    }
}

private fun NavController.navigateToSearch() {
    navigate(Destination.createSearchRoute())
}

private fun NavController.navigateToSettings() {
    navigate(Destination.createSettingsRoute())
}

private fun NavController.navigateToPerson(personId: String) {
    navigate(Destination.createPersonRoute(personId))
}

private fun NavController.navigateToSeries(seriesId: String) {
    navigate(Destination.createItemDetailRoute(itemId = seriesId, itemType = "Series"))
}

private fun NavController.browseHome() {
    navigate(Destination.HOME.route) {
        popUpTo(Destination.HOME.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavController.navigateToLiveTvProgram(programId: String) {
    navigate(Destination.createLiveTvProgramRoute(programId))
}

private fun NavController.navigateToLiveTvChannel(channelId: String) {
    navigate(Destination.createLiveTvChannelRoute(channelId))
}

private fun NavController.navigateToMusicPlayer() {
    navigate(Destination.MUSIC_PLAYER_ROUTE)
}

private fun NavController.navigateToMusicAlbum(albumId: String) {
    navigate(Destination.createMusicAlbumRoute(albumId))
}

private fun NavController.navigateToMusicArtist(artistId: String) {
    navigate(Destination.createMusicArtistRoute(artistId))
}

private fun NavController.navigateToMusicPlaylist(playlistId: String) {
    navigate(Destination.createPlaylistRoute(playlistId, audioOnly = true))
}

private fun NavController.navigateToEditMetadata(itemId: String) {
    navigate(Destination.createEditMetadataRoute(itemId))
}

private fun NavController.navigateToEditImages(itemId: String) {
    navigate(Destination.createEditImagesRoute(itemId))
}

private fun NavController.navigateToEditLyrics(itemId: String) {
    navigate(Destination.createEditLyricsRoute(itemId))
}

private fun NavController.navigateToSeason(season: AfinitySeason) {
    navigate(
        Destination.createEpisodeListRoute(
            seasonId = season.id.toString(),
            seasonName = season.name,
            seriesId = season.seriesId.toString(),
        ),
    )
}

private fun NavController.navigateToSeerrMedia(item: SearchResultItem) {
    navigate(
        Destination.createSeerrMediaRoute(
            mediaType = item.mediaType,
            tmdbId = item.id,
            title = item.getDisplayTitle(),
            backdropUrl = item.getBackdropUrl(),
            posterUrl = item.getPosterUrl(),
        ),
    )
}

private fun NavController.navigateToFilteredMedia(params: FilterParams) {
    navigate(
        Destination.createFilteredMediaRoute(
            filterType = params.type.name,
            filterId = params.id,
            filterName = params.name,
            filterData = params.data,
        ),
    )
}

private fun NavController.popIfCurrent(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}

private fun NavController.navigateToPhoto(
    photo: AfinityPhoto,
    sortBy: SortBy = SortBy.NAME,
    descending: Boolean = false,
) {
    val parentId = photo.parentId ?: photo.albumId ?: return
    navigate(
        Destination.createPhotoViewerRoute(
            parentId = parentId.toString(),
            startId = photo.id.toString(),
            sortBy = sortBy.name,
            descending = descending,
        ),
    )
}

private fun NavController.navigateToItem(item: AfinityItem) {
    if (item is AfinityPhoto) {
        navigateToPhoto(item)
        return
    }
    if (item is AfinityPhotoAlbum) {
        navigate(
            Destination.createFolderContentRoute(item.id.toString(), item.name, gallery = true),
        )
        return
    }
    if (item is AfinityVideoPlaylist) {
        navigate(Destination.createPlaylistRoute(item.id.toString()))
        return
    }
    if (item is AfinityBook) {
        navigate(Destination.createBookDetailRoute(item.id.toString()))
        return
    }
    if (item is AfinityAudiobook) {
        val partId = item.playableParts.first().id
        navigate(Destination.createAudiobookDetailRoute(partId.toString()))
        return
    }
    navigate(
        Destination.createItemDetailRoute(
            itemId = item.id.toString(),
            itemType =
                when (item) {
                    is AfinityShow -> "Series"
                    is AfinitySeason -> "Season"
                    else -> null
                },
            seriesId = (item as? AfinitySeason)?.seriesId?.toString(),
        ),
    )
}
