@file:UnstableApi

package com.makd.afinity.navigation

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.media3.common.util.UnstableApi
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.makd.afinity.AuthenticationState
import com.makd.afinity.R
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.common.DrawerLibrariesMode
import com.makd.afinity.data.models.common.HeroStyle
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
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
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.updater.UpdateManager
import com.makd.afinity.data.updater.models.UpdateState
import com.makd.afinity.data.websocket.WebSocketState
import com.makd.afinity.player.AudioService
import com.makd.afinity.player.audiobookshelf.AudiobookSource
import com.makd.afinity.ui.admin.abs.AbsAddPodcastScreen
import com.makd.afinity.ui.admin.abs.AbsAddPodcastViewModel
import com.makd.afinity.ui.admin.abs.AbsAudioToolsScreen
import com.makd.afinity.ui.admin.abs.AbsAudioToolsViewModel
import com.makd.afinity.ui.admin.abs.AbsChaptersScreen
import com.makd.afinity.ui.admin.abs.AbsChaptersViewModel
import com.makd.afinity.ui.admin.abs.AbsCoverScreen
import com.makd.afinity.ui.admin.abs.AbsCoverViewModel
import com.makd.afinity.ui.admin.abs.AbsEditEpisodeScreen
import com.makd.afinity.ui.admin.abs.AbsEditEpisodeViewModel
import com.makd.afinity.ui.admin.abs.AbsEditItemsScreen
import com.makd.afinity.ui.admin.abs.AbsEditItemsViewModel
import com.makd.afinity.ui.admin.abs.AbsEditMetadataScreen
import com.makd.afinity.ui.admin.abs.AbsEditMetadataViewModel
import com.makd.afinity.ui.admin.abs.AbsEditSeriesScreen
import com.makd.afinity.ui.admin.abs.AbsEditSeriesViewModel
import com.makd.afinity.ui.admin.abs.AbsFilesScreen
import com.makd.afinity.ui.admin.abs.AbsFilesViewModel
import com.makd.afinity.ui.admin.abs.AbsFindEpisodesScreen
import com.makd.afinity.ui.admin.abs.AbsFindEpisodesViewModel
import com.makd.afinity.ui.admin.abs.AbsImportPodcastsScreen
import com.makd.afinity.ui.admin.abs.AbsImportPodcastsViewModel
import com.makd.afinity.ui.admin.abs.AbsMatchEpisodeScreen
import com.makd.afinity.ui.admin.abs.AbsMatchEpisodeViewModel
import com.makd.afinity.ui.admin.abs.AbsMatchScreen
import com.makd.afinity.ui.admin.abs.AbsMatchViewModel
import com.makd.afinity.ui.admin.abs.AbsUploadScreen
import com.makd.afinity.ui.admin.abs.AbsUploadViewModel
import com.makd.afinity.ui.admin.identify.IdentifyScreen
import com.makd.afinity.ui.admin.identify.IdentifyViewModel
import com.makd.afinity.ui.admin.images.EditImagesScreen
import com.makd.afinity.ui.admin.images.EditImagesViewModel
import com.makd.afinity.ui.admin.lyrics.EditLyricsScreen
import com.makd.afinity.ui.admin.lyrics.EditLyricsViewModel
import com.makd.afinity.ui.admin.metadata.EditMetadataScreen
import com.makd.afinity.ui.admin.metadata.EditMetadataViewModel
import com.makd.afinity.ui.audiobook.AudiobookDetailScreen
import com.makd.afinity.ui.audiobook.AudiobookDetailViewModel
import com.makd.afinity.ui.audiobookshelf.genre.AudiobookshelfGenreResultsScreen
import com.makd.afinity.ui.audiobookshelf.item.AudiobookshelfItemScreen
import com.makd.afinity.ui.audiobookshelf.item.AudiobookshelfItemViewModel
import com.makd.afinity.ui.audiobookshelf.item.series.AudiobookshelfSeriesScreen
import com.makd.afinity.ui.audiobookshelf.item.series.AudiobookshelfSeriesViewModel
import com.makd.afinity.ui.audiobookshelf.libraries.AudiobookshelfLibrariesScreen
import com.makd.afinity.ui.audiobookshelf.libraries.AudiobookshelfLibraryScreen
import com.makd.afinity.ui.audiobookshelf.libraries.AudiobookshelfLibraryViewModel
import com.makd.afinity.ui.audiobookshelf.libraries.AudiobookshelfSeriesListScreen
import com.makd.afinity.ui.audiobookshelf.player.AudiobookshelfPlayerScreen
import com.makd.afinity.ui.audiobookshelf.player.AudiobookshelfPlayerViewModel
import com.makd.afinity.ui.audiobookshelf.rewind.AbsRewindScreen
import com.makd.afinity.ui.audiobookshelf.rewind.AbsRewindViewModel
import com.makd.afinity.ui.audiobookshelf.withAbsWidth
import com.makd.afinity.ui.book.BookDetailScreen
import com.makd.afinity.ui.book.BookDetailViewModel
import com.makd.afinity.ui.calendar.CalendarScreen
import com.makd.afinity.ui.components.AFinitySnackbarHost
import com.makd.afinity.ui.components.AccountSwitchOverlay
import com.makd.afinity.ui.components.AfinitySplashScreen
import com.makd.afinity.ui.components.AppNavigationDrawerContent
import com.makd.afinity.ui.components.CoverMotion
import com.makd.afinity.ui.components.LocalAccountSwitchMotion
import com.makd.afinity.ui.components.LocalCoverMotion
import com.makd.afinity.ui.components.LocalNetworkPermissionGrantButton
import com.makd.afinity.ui.components.LocalOriginalImages
import com.makd.afinity.ui.components.TransientSnackbar
import com.makd.afinity.ui.components.UnsupportedServerDialog
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.curated.CuratedListScreen
import com.makd.afinity.ui.curated.CuratedListViewModel
import com.makd.afinity.ui.downloads.DownloadedCategory
import com.makd.afinity.ui.downloads.DownloadedCategoryScreen
import com.makd.afinity.ui.favorites.FavoritesCategory
import com.makd.afinity.ui.favorites.FavoritesCategoryScreen
import com.makd.afinity.ui.favorites.FavoritesScreen
import com.makd.afinity.ui.franchise.FranchiseScreen
import com.makd.afinity.ui.franchise.FranchiseViewModel
import com.makd.afinity.ui.home.HomeActions
import com.makd.afinity.ui.home.HomeScreen
import com.makd.afinity.ui.home.HomeViewModel
import com.makd.afinity.ui.item.ItemDetailActions
import com.makd.afinity.ui.item.ItemDetailScreen
import com.makd.afinity.ui.item.ItemDetailViewModel
import com.makd.afinity.ui.libraries.LibrariesScreen
import com.makd.afinity.ui.library.LibraryContentScreen
import com.makd.afinity.ui.library.LibraryContentViewModel
import com.makd.afinity.ui.livetv.channel.LiveTvChannelViewModel
import com.makd.afinity.ui.livetv.program.LiveTvProgramViewModel
import com.makd.afinity.ui.lockdown.LockdownNoticeDialog
import com.makd.afinity.ui.login.LoginScreen
import com.makd.afinity.ui.login.LoginViewModel
import com.makd.afinity.ui.main.MainViewModel
import com.makd.afinity.ui.music.album.MusicAlbumScreen
import com.makd.afinity.ui.music.album.MusicAlbumViewModel
import com.makd.afinity.ui.music.artist.MusicArtistScreen
import com.makd.afinity.ui.music.artist.MusicArtistViewModel
import com.makd.afinity.ui.music.genre.MusicGenreScreen
import com.makd.afinity.ui.music.genre.MusicGenreViewModel
import com.makd.afinity.ui.music.library.LibraryFilter
import com.makd.afinity.ui.music.library.MusicBrowseScreen
import com.makd.afinity.ui.music.library.MusicLibraryScreen
import com.makd.afinity.ui.music.library.MusicLibraryViewModel
import com.makd.afinity.ui.music.player.MusicPlayerScreen
import com.makd.afinity.ui.onboarding.ServicesHubScreen
import com.makd.afinity.ui.person.PersonScreen
import com.makd.afinity.ui.person.PersonViewModel
import com.makd.afinity.ui.photo.PhotoViewerScreen
import com.makd.afinity.ui.photo.PhotoViewerViewModel
import com.makd.afinity.ui.player.AudioMiniPlayerActions
import com.makd.afinity.ui.player.AudioMiniPlayerState
import com.makd.afinity.ui.player.MINI_PLAYER_COVER_PX
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.player.audiobookMiniPlayerProgress
import com.makd.afinity.ui.player.components.rememberPlayerSheetState
import com.makd.afinity.ui.player.musicMiniPlayerProgress
import com.makd.afinity.ui.playlist.PlaylistScreen
import com.makd.afinity.ui.playlist.PlaylistViewModel
import com.makd.afinity.ui.reader.PageReaderScreen
import com.makd.afinity.ui.reader.PageReaderViewModel
import com.makd.afinity.ui.reader.epub.EpubReaderActivity
import com.makd.afinity.ui.requests.FilterParams
import com.makd.afinity.ui.requests.FilterType
import com.makd.afinity.ui.requests.FilteredMediaScreen
import com.makd.afinity.ui.requests.RequestsScreen
import com.makd.afinity.ui.requests.SeerrImages
import com.makd.afinity.ui.requests.SeerrMediaDetailViewModel
import com.makd.afinity.ui.rewind.year.YourYearScreen
import com.makd.afinity.ui.rewind.year.YourYearViewModel
import com.makd.afinity.ui.search.GenreResultsScreen
import com.makd.afinity.ui.search.SearchActions
import com.makd.afinity.ui.search.SearchScreen
import com.makd.afinity.ui.settings.SessionSwitcherBottomSheet
import com.makd.afinity.ui.settings.SettingsPaneDestination
import com.makd.afinity.ui.settings.SettingsScreen
import com.makd.afinity.ui.settings.SettingsSectionScreen
import com.makd.afinity.ui.settings.home.CustomSectionsScreen
import com.makd.afinity.ui.settings.servers.AddEditServerScreen
import com.makd.afinity.ui.settings.servers.AddEditServerViewModel
import com.makd.afinity.ui.settings.update.GlobalUpdateDialog
import com.makd.afinity.ui.theme.LocalCardSize
import com.makd.afinity.ui.tv.apps.TvAllAppsScreen
import com.makd.afinity.ui.tv.audio.LocalTvNowPlaying
import com.makd.afinity.ui.tv.audio.TvAudiobookPlayerScreen
import com.makd.afinity.ui.tv.audio.TvMusicPlayerScreen
import com.makd.afinity.ui.tv.audio.TvNowPlaying
import com.makd.afinity.ui.tv.audio.rememberTvNowPlaying
import com.makd.afinity.ui.tv.components.LocalTvCardActions
import com.makd.afinity.ui.tv.components.rememberTvCardActions
import com.makd.afinity.ui.tv.home.TvHomeScreen
import com.makd.afinity.ui.tv.homebutton.TvHomeButtonDialogs
import com.makd.afinity.ui.tv.item.TvItemDetailScreen
import com.makd.afinity.ui.tv.livetv.TvGuideScreen
import com.makd.afinity.ui.tv.login.TvLoginScreen
import com.makd.afinity.ui.tv.navigation.TvNavigationFrame
import com.makd.afinity.ui.tv.photo.TvPhotoViewerScreen
import com.makd.afinity.ui.tv.requests.TvSeerrMediaDetailScreen
import com.makd.afinity.ui.tv.search.TvSearchScreen
import com.makd.afinity.ui.tv.settings.TvSettingsScreen
import com.makd.afinity.ui.tv.settings.TvSettingsSectionScreen
import com.makd.afinity.ui.tv.watchpath.TvWatchPathScreen
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.watchlist.WatchlistCategory
import com.makd.afinity.ui.watchlist.WatchlistCategoryScreen
import com.makd.afinity.ui.watchlist.WatchlistScreen
import com.makd.afinity.ui.watchpath.WatchPathCharactersScreen
import com.makd.afinity.ui.watchpath.WatchPathCharactersViewModel
import com.makd.afinity.ui.watchpath.WatchPathScreen
import com.makd.afinity.ui.watchpath.WatchPathViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber

val LocalPlayerOffset = compositionLocalOf { 0.dp }
val LocalSideSheetEnabled = compositionLocalOf { true }
val LocalShowRatings = compositionLocalOf { true }
val LocalShowEpisodeCounts = compositionLocalOf { true }
val LocalShowChapters = compositionLocalOf { true }
val LocalBlurUnwatchedEpisodes = compositionLocalOf { false }

val LocalShowAwards = compositionLocalOf { true }

val LocalHeroStyle = compositionLocalOf { HeroStyle.FULL_BLEED }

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
    val showEpisodeCounts by viewModel.showEpisodeCounts.collectAsStateWithLifecycle()
    val showChapters by viewModel.showChapters.collectAsStateWithLifecycle()
    val blurUnwatchedEpisodes by viewModel.blurUnwatchedEpisodes.collectAsStateWithLifecycle()
    val showAwards by viewModel.showAwards.collectAsStateWithLifecycle()
    val originalImages by viewModel.originalImages.collectAsStateWithLifecycle()
    val cardSize by viewModel.cardSize.collectAsStateWithLifecycle()
    val heroStyle by viewModel.heroStyle.collectAsStateWithLifecycle()
    val sideSheetEnabled by viewModel.sideSheetEnabled.collectAsStateWithLifecycle()
    val isTelevision = LocalIsTelevision.current
    val navigationDrawerPreference by
        viewModel.navigationDrawerEnabled.collectAsStateWithLifecycle()
    val navigationDrawerEnabled = navigationDrawerPreference && !isTelevision
    val drawerLibrariesMode by viewModel.drawerLibrariesMode.collectAsStateWithLifecycle()
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    val serverName by viewModel.serverName.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val railState = rememberWideNavigationRailState()
    val context = LocalContext.current
    val accountSwitch by viewModel.accountSwitch.collectAsStateWithLifecycle()
    val lastAccountKey by viewModel.lastAccountKey.collectAsStateWithLifecycle()
    val accountSwitchMotion = LocalAccountSwitchMotion.current
    val screenChange: () -> ContentTransform = {
        if (accountSwitchMotion?.isScreenGone == true) {
            EnterTransition.None togetherWith ExitTransition.None
        } else {
            navigationFade(isTelevision)
        }
    }
    val navigationState = rememberNavigationState()
    val navigator = remember(navigationState) { Navigator(navigationState) }
    val currentKey = navigator.currentKey
    val homeViewModelStoreOwner = remember { ViewModelStoreOwnerHolder() }
    LaunchedEffect(currentKey) {
        if (currentKey !is ItemDetailKey) {
            viewModel.themeMusicPlayer.stop()
        }
    }
    val coroutineScope = rememberCoroutineScope()
    val pendingNavigationRoute by viewModel.pendingNavigationRoute.collectAsStateWithLifecycle()

    val isPreAuth = currentKey == null || currentKey is SplashKey || currentKey is LoginKey
    val screenKey =
        if (isTelevision) currentKey else navigator.visibleKeys.lastOrNull { !it.isAudioPlayer() }
    val playerSheet =
        rememberPlayerSheetState(
            initiallyOpen = !isTelevision && currentKey?.isAudioPlayer() == true,
        )

    LaunchedEffect(authState, currentKey) {
        if (
            authState is AuthenticationState.NotAuthenticated &&
                currentKey != null &&
                currentKey !is LoginKey
        ) {
            Timber.d("Not authenticated → login")
            navigator.resetToAuth(LoginKey())
        }
    }

    LaunchedEffect(pendingNavigationRoute, isPreAuth) {
        if (isPreAuth) return@LaunchedEffect
        pendingNavigationRoute?.let { key ->
            when (key) {
                is SettingsSectionKey -> navigator.openSettings(key.section)
                HomeKey -> navigator.navigateHome()
                else -> navigator.navigateSingleTop(key)
            }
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
    val onCollectionCreated: (String, String) -> Unit = { collectionId, message ->
        coroutineScope.launch {
            val result =
                snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = openCollectionLabel,
                    duration = SnackbarDuration.Long,
                )
            if (result == SnackbarResult.ActionPerformed) {
                navigator.navigate(ItemDetailKey(collectionId))
            }
        }
    }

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

    val shouldShowNavigation = Destination.entries.any { it.key == screenKey }

    val useNavRail = widthSizeClass != WindowWidthSizeClass.Compact
    val onMenuClick: (() -> Unit)? =
        if (navigationDrawerEnabled) {
            { coroutineScope.launch { railState.expand() } }
        } else null
    val showIndividualLibraries =
        navigationDrawerEnabled && drawerLibrariesMode == DrawerLibrariesMode.EACH
    val libraryMenuClick = if (showIndividualLibraries) onMenuClick else null
    val isOnLibraryEntry = screenKey is LibraryContentKey || screenKey is MusicLibraryKey
    val selectedLibraryId =
        (screenKey as? LibraryContentKey)?.libraryId ?: (screenKey as? MusicLibraryKey)?.libraryId

    LaunchedEffect(Unit) {
        viewModel.sessionCleared.collect {
            Timber.d("Session cleared, returning to HOME")
            navigator.resetToMain(HomeKey)
        }
    }

    LaunchedEffect(isOffline, isPreAuth) {
        if (isOffline && !isPreAuth) {
            if (currentKey != HomeKey) {
                Timber.d("Switching to offline mode, navigating to HOME")
                navigator.navigate(HomeKey)
            }
        }
    }

    LaunchedEffect(navigationDrawerEnabled, drawerLibrariesMode, currentKey) {
        if (
            currentKey == LibrariesKey &&
                !(navigationDrawerEnabled && drawerLibrariesMode == DrawerLibrariesMode.SCREEN)
        ) {
            Timber.d("Libraries menu entry removed, navigating to HOME")
            navigator.navigate(HomeKey)
        }
    }

    val navigationDestinations =
        Destination.entries.filter { destination ->
            when (destination) {
                Destination.HOME -> true
                Destination.LIBRARIES -> false
                Destination.LIVE_TV -> !isOffline && hasLiveTvAccess
                Destination.FAVORITES -> !isOffline && favoritesCount != 0
                Destination.WATCHLIST -> !isOffline && watchlistCount != 0
                Destination.REQUESTS -> !isOffline && isJellyseerrAuthenticated
                Destination.AUDIOBOOKS -> !isOffline && isAudiobookshelfAuthenticated
            }
        }

    Box(modifier = modifier.fillMaxSize()) {
        val hasMiniPlayer =
            !isTelevision &&
                !isPreAuth &&
                screenKey !is BookReaderKey &&
                screenKey !is PhotoViewerKey &&
                screenKey !is AudiobookshelfRewindKey &&
                screenKey !is YourYearKey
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
        val miniPlayerActions =
            remember(viewModel, navigator, context) {
                AudioMiniPlayerActions(
                    onPlayPause = {
                        when (activeMiniPlayerState) {
                            is AudioMiniPlayerState.Abs ->
                                if (viewModel.audiobookshelfPlayer.isPlaying())
                                    viewModel.audiobookshelfPlayer.pause()
                                else viewModel.audiobookshelfPlayer.play()
                            is AudioMiniPlayerState.Music ->
                                if (musicPlaybackState.isPlaying)
                                    viewModel.musicPlaybackManager.pause()
                                else viewModel.musicPlaybackManager.play()
                            null -> Unit
                        }
                    },
                    onBackward = {
                        when (activeMiniPlayerState) {
                            is AudioMiniPlayerState.Abs ->
                                viewModel.audiobookshelfPlayer.skipBackward()
                            is AudioMiniPlayerState.Music ->
                                viewModel.musicPlaybackManager.skipToPrevious()
                            null -> Unit
                        }
                    },
                    onForward = {
                        when (activeMiniPlayerState) {
                            is AudioMiniPlayerState.Abs ->
                                viewModel.audiobookshelfPlayer.skipForward()
                            is AudioMiniPlayerState.Music ->
                                viewModel.musicPlaybackManager.skipToNext()
                            null -> Unit
                        }
                    },
                    onStop = {
                        when (activeMiniPlayerState) {
                            is AudioMiniPlayerState.Abs -> {
                                Timber.tag("ABS-MiniPlayer")
                                    .d("MainNavigation: ABS onStop, pause()+closeSession()")
                                viewModel.audiobookshelfPlayer.pause()
                                viewModel.audiobookshelfPlayer.closeSession()
                            }
                            is AudioMiniPlayerState.Music -> {
                                Timber.tag("ABS-MiniPlayer")
                                    .d("MainNavigation: Music onStop, stop()+ACTION_STOP")
                                if (viewModel.castManager.castState.value.isMusicCasting) {
                                    viewModel.castManager.stop()
                                }
                                viewModel.musicPlaybackManager.stop()
                                context.startService(
                                    Intent(context, AudioService::class.java)
                                        .setAction(AudioService.ACTION_STOP),
                                )
                            }
                            null -> Unit
                        }
                    },
                    onOpen = {
                        when (activeMiniPlayerState) {
                            is AudioMiniPlayerState.Abs -> {
                                val itemId = audiobookshelfPlaybackState.itemId
                                val source =
                                    Destination.AUDIOBOOK_SOURCE_JELLYFIN.takeIf {
                                        audiobookshelfPlaybackState.source ==
                                            AudiobookSource.JELLYFIN
                                    }
                                if (itemId != null) {
                                    navigator.navigate(
                                        AudiobookshelfPlayerKey(
                                            itemId = itemId,
                                            episodeId = audiobookshelfPlaybackState.episodeId,
                                            source = source,
                                        ),
                                    )
                                }
                            }
                            is AudioMiniPlayerState.Music -> navigator.navigate(MusicPlayerKey)
                            null -> Unit
                        }
                    },
                )
            }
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
        val appLocals =
            arrayOf<ProvidedValue<*>>(
                LocalSideSheetEnabled provides (sideSheetEnabled || isTelevision),
                LocalShowRatings provides showRatings,
                LocalShowEpisodeCounts provides showEpisodeCounts,
                LocalShowChapters provides showChapters,
                LocalBlurUnwatchedEpisodes provides blurUnwatchedEpisodes,
                LocalShowAwards provides showAwards,
                LocalOriginalImages provides originalImages,
                LocalCardSize provides cardSize,
                LocalHeroStyle provides heroStyle,
            )
        val screens: @Composable () -> Unit = {
            val tvNowPlaying =
                if (isTelevision) {
                    rememberTvNowPlaying(
                        fromAfinity =
                            activeMiniPlayerState?.let {
                                TvNowPlaying.FromAfinity(
                                    state = it,
                                    actions = miniPlayerActions,
                                    progress = miniPlayerProgress,
                                )
                            },
                    )
                } else {
                    null
                }
            val density = LocalDensity.current
            var miniPlayerCardHeight by remember { mutableStateOf(80.dp) }
            val navBarBottom =
                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val targetOffset =
                if (hasMiniPlayer && activeMiniPlayerState != null) {
                    miniPlayerCardHeight + navBarBottom
                } else {
                    0.dp
                }
            val globalPlayerOffset by
                animateDpAsState(
                    targetValue = targetOffset,
                    label = "globalPlayerOffset",
                )
            val tvCardActions = rememberTvCardActions { navigator.navigateToSeries(it) }
            CompositionLocalProvider(
                LocalPlayerOffset provides globalPlayerOffset,
                LocalTvNowPlaying provides tvNowPlaying,
                LocalTvCardActions provides tvCardActions,
                *appLocals,
            ) {
                SharedTransitionLayout {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val audioPlayerMetadata = if (isTelevision) emptyMap() else playerSheet()
                        val entryProvider = entryProvider {
                            entry<SplashKey> {
                                LaunchedEffect(authState) {
                                    if (authState is AuthenticationState.Authenticated) {
                                        Timber.d("Splash: authenticated → home")
                                        navigator.resetToMain(HomeKey)
                                    }
                                }

                                Box(modifier = Modifier.fillMaxSize())
                            }

                            entry<HomeKey> {
                                val homeOwner = LocalViewModelStoreOwner.current
                                SideEffect { homeViewModelStoreOwner.owner = homeOwner }
                                val homeActions =
                                    remember(navigator, viewModel, coroutineScope, context) {
                                        HomeActions(
                                            onItemClick = { item ->
                                                navigator.navigateToItem(item)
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
                                                            navigator.navigateToItem(item)
                                                            return@launch
                                                        }

                                                        val position =
                                                            playableItem.playbackPositionTicks
                                                        val resumeMs =
                                                            if (
                                                                !playableItem.played &&
                                                                    position > 0 &&
                                                                    (playableItem.runtimeTicks !in
                                                                        1..position)
                                                            ) {
                                                                position / 10_000L
                                                            } else {
                                                                0L
                                                            }
                                                        PlayerLauncher.launch(
                                                            context = context,
                                                            itemId = playableItem.id,
                                                            mediaSourceId =
                                                                playableItem.sources
                                                                    .firstOrNull()
                                                                    ?.id ?: "",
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
                                            onProfileClick = { navigator.navigateToSettings() },
                                            onSearchClick = { navigator.navigateToSearch() },
                                            onCalendarClick = { navigator.navigate(CalendarKey) },
                                            onServerManagementClick = {
                                                navigator.openSettings(
                                                    SettingsPaneDestination.ServerManagement,
                                                )
                                            },
                                            onLibraryClick = { library ->
                                                navigator.navigate(Destination.libraryKey(library))
                                            },
                                            onDownloadedCategoryClick = { category ->
                                                navigator.navigate(
                                                    DownloadedCategoryKey(category.name),
                                                )
                                            },
                                            onMusicAlbumClick = { albumId ->
                                                navigator.navigateToMusicAlbum(albumId)
                                            },
                                            onOpenMusicPlayer = {
                                                navigator.navigateToMusicPlayer()
                                            },
                                            onStudioClick = { studioName ->
                                                navigator.navigate(StudioContentKey(studioName))
                                            },
                                            onFranchiseClick = { franchiseId ->
                                                navigator.navigate(FranchiseKey(franchiseId))
                                            },
                                            onWatchPathClick = { packId ->
                                                navigator.navigate(WatchPathKey(packId))
                                            },
                                            onCustomSectionClick = { sectionId ->
                                                navigator.navigate(
                                                    CustomSectionContentKey(sectionId),
                                                )
                                            },
                                            onSeriesClick = { seriesId ->
                                                navigator.navigateToSeries(seriesId)
                                            },
                                            onPersonClick = { person ->
                                                navigator.openPerson(person)
                                            },
                                            onAbsItemClick = { itemId ->
                                                navigator.navigate(AudiobookshelfItemKey(itemId))
                                            },
                                            onOpenYourYear = { year ->
                                                navigator.navigate(YourYearKey(year))
                                            },
                                        )
                                    }
                                key(lastAccountKey) {
                                    if (isTelevision) {
                                        TvHomeScreen(
                                            mainUiState = mainUiState,
                                            actions = homeActions,
                                            onAllAppsClick = { navigator.navigate(TvAppsKey) },
                                            snackbarHostState = snackbarHostState,
                                            widthSizeClass = widthSizeClass,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        HomeScreen(
                                            mainUiState = mainUiState,
                                            actions = homeActions,
                                            snackbarHostState = snackbarHostState,
                                            modifier = Modifier.fillMaxSize(),
                                            widthSizeClass = widthSizeClass,
                                            onMenuClick = onMenuClick,
                                            hideLibrariesSection =
                                                navigationDrawerEnabled &&
                                                    drawerLibrariesMode != DrawerLibrariesMode.OFF,
                                        )
                                    }
                                }
                            }

                            entry<LibrariesKey> {
                                LibrariesScreen(
                                    onMenuClick = onMenuClick,
                                    onLibraryClick = { library ->
                                        navigator.navigate(Destination.libraryKey(library))
                                    },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    mainUiState = mainUiState,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<LibraryContentKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val libraryContentViewModel =
                                    hiltViewModel<
                                        LibraryContentViewModel,
                                        LibraryContentViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                LibraryContentScreen(
                                    viewModel = libraryContentViewModel,
                                    onBackClick = up.onBack,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onFolderClick = { folder, gallery ->
                                        navigator.navigate(
                                            FolderContentKey(
                                                folder.id.toString(),
                                                folder.name,
                                                gallery,
                                            ),
                                        )
                                    },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    onCollectionCreated = onCollectionCreated,
                                    modifier = Modifier.fillMaxSize(),
                                    onMenuClick = libraryMenuClick,
                                    onPhotoClick = { photo, sortBy, descending ->
                                        navigator.navigateToPhoto(photo, sortBy, descending)
                                    },
                                )
                            }

                            entry<CustomSectionContentKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val libraryContentViewModel =
                                    hiltViewModel<
                                        LibraryContentViewModel,
                                        LibraryContentViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                LibraryContentScreen(
                                    viewModel = libraryContentViewModel,
                                    onBackClick = up.onBack,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onFolderClick = { folder, gallery ->
                                        navigator.navigate(
                                            FolderContentKey(
                                                folder.id.toString(),
                                                folder.name,
                                                gallery,
                                            ),
                                        )
                                    },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    onCollectionCreated = onCollectionCreated,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<StudioContentKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val libraryContentViewModel =
                                    hiltViewModel<
                                        LibraryContentViewModel,
                                        LibraryContentViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                LibraryContentScreen(
                                    viewModel = libraryContentViewModel,
                                    onBackClick = up.onBack,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onFolderClick = { folder, gallery ->
                                        navigator.navigate(
                                            FolderContentKey(
                                                folder.id.toString(),
                                                folder.name,
                                                gallery,
                                            ),
                                        )
                                    },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    onCollectionCreated = onCollectionCreated,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<FolderContentKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val libraryContentViewModel =
                                    hiltViewModel<
                                        LibraryContentViewModel,
                                        LibraryContentViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                LibraryContentScreen(
                                    viewModel = libraryContentViewModel,
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onFolderClick = { folder, gallery ->
                                        navigator.navigate(
                                            FolderContentKey(
                                                folder.id.toString(),
                                                folder.name,
                                                gallery,
                                            ),
                                        )
                                    },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    onCollectionCreated = onCollectionCreated,
                                    modifier = Modifier.fillMaxSize(),
                                    onPhotoClick = { photo, sortBy, descending ->
                                        navigator.navigateToPhoto(photo, sortBy, descending)
                                    },
                                )
                            }

                            entry<PhotoViewerKey> { key ->
                                val photoViewerViewModel =
                                    hiltViewModel<
                                        PhotoViewerViewModel,
                                        PhotoViewerViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                if (isTelevision) {
                                    TvPhotoViewerScreen(viewModel = photoViewerViewModel)
                                } else {
                                    PhotoViewerScreen(
                                        viewModel = photoViewerViewModel,
                                        onBack = { navigator.popIfTop(key) },
                                    )
                                }
                            }

                            entry<ItemDetailKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val itemDetailViewModel =
                                    hiltViewModel<
                                        ItemDetailViewModel,
                                        ItemDetailViewModel.Factory,
                                    > {
                                        it.create(key, navigator.openedItem(key))
                                    }
                                val itemDetailActions =
                                    remember(
                                        navigator,
                                        key,
                                        coroutineScope,
                                        snackbarHostState,
                                        openCollectionLabel,
                                        context,
                                    ) {
                                        ItemDetailActions(
                                            onMusicArtistClick = { artist ->
                                                navigator.openArtist(artist)
                                            },
                                            onMusicAlbumClick = { albumId ->
                                                navigator.navigateToMusicAlbum(albumId)
                                            },
                                            onItemClick = { item ->
                                                navigator.navigateToItem(item)
                                            },
                                            onSeriesClick = { seriesId ->
                                                navigator.navigateToSeries(seriesId)
                                            },
                                            onSeasonClick = { season ->
                                                navigator.navigateToSeason(season)
                                            },
                                            onPersonClick = { person ->
                                                navigator.openPerson(person)
                                            },
                                            onNavigateToSeerrMedia = { seerrItem ->
                                                navigator.navigateToSeerrMedia(seerrItem)
                                            },
                                            onCuratedListClick = { list ->
                                                navigator.navigate(CuratedListKey(list.id))
                                            },
                                            onEditMetadataClick = { itemId ->
                                                navigator.navigate(EditMetadataKey(itemId))
                                            },
                                            onEditImagesClick = { itemId, seriesId ->
                                                navigator.navigate(EditImagesKey(itemId, seriesId))
                                            },
                                            onIdentifyClick = { itemId, itemType ->
                                                navigator.navigate(
                                                    IdentifyItemKey(
                                                        itemId,
                                                        itemType,
                                                    ),
                                                )
                                            },
                                            onItemDeleted = {
                                                navigator.popIfTop(key)
                                            },
                                            onShowSnackbar = { message ->
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(message)
                                                }
                                            },
                                            onCollectionCreated = onCollectionCreated,
                                            onPlayClick = { item, selection ->
                                                PlayerLauncher.launch(
                                                    context = context,
                                                    itemId = item.id,
                                                    mediaSourceId =
                                                        selection?.mediaSourceId
                                                            ?: item.sources.firstOrNull()?.id
                                                            ?: "",
                                                    audioStreamIndex = selection?.audioStreamIndex,
                                                    subtitleStreamIndex =
                                                        selection?.subtitleStreamIndex,
                                                    startPositionMs =
                                                        selection?.startPositionMs ?: 0L,
                                                    explicitStart =
                                                        selection?.explicitStart == true,
                                                )
                                            },
                                        )
                                    }
                                if (isTelevision) {
                                    TvItemDetailScreen(
                                        actions = itemDetailActions,
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        viewModel = itemDetailViewModel,
                                        widthSizeClass = widthSizeClass,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    ItemDetailScreen(
                                        actions = itemDetailActions,
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        modifier = Modifier.fillMaxSize(),
                                        viewModel = itemDetailViewModel,
                                        widthSizeClass = widthSizeClass,
                                    )
                                }
                            }

                            entry<PersonKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val personViewModel =
                                    hiltViewModel<PersonViewModel, PersonViewModel.Factory> {
                                        it.create(key, navigator.openedPerson(key))
                                    }
                                PersonScreen(
                                    viewModel = personViewModel,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onNavigateToSeerrMedia = { seerrItem ->
                                        navigator.navigateToSeerrMedia(seerrItem)
                                    },
                                    onNavigateToFilteredMedia = { filterParams ->
                                        navigator.navigateToFilteredMedia(filterParams)
                                    },
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onShowSnackbar = { message ->
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(message)
                                        }
                                    },
                                    onEditMetadataClick = { personId ->
                                        navigator.navigateToEditMetadata(personId)
                                    },
                                    onEditImagesClick = { personId ->
                                        navigator.navigateToEditImages(personId)
                                    },
                                    onIdentifyClick = { personId ->
                                        navigator.navigate(
                                            IdentifyItemKey(
                                                personId,
                                                "Person",
                                            ),
                                        )
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<EditMetadataKey> { key ->
                                val editMetadataViewModel =
                                    hiltViewModel<
                                        EditMetadataViewModel,
                                        EditMetadataViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                EditMetadataScreen(
                                    viewModel = editMetadataViewModel,
                                    onNavigateUp = { navigator.goBack() },
                                    onSaveSuccess = { navigator.goBack() },
                                )
                            }

                            entry<IdentifyItemKey> { key ->
                                val identifyViewModel =
                                    hiltViewModel<
                                        IdentifyViewModel,
                                        IdentifyViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                IdentifyScreen(
                                    viewModel = identifyViewModel,
                                    onNavigateUp = { navigator.goBack() },
                                    onApplySuccess = { navigator.goBack() },
                                )
                            }

                            entry<EditImagesKey> { key ->
                                val editImagesViewModel =
                                    hiltViewModel<
                                        EditImagesViewModel,
                                        EditImagesViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                EditImagesScreen(
                                    onNavigateUp = { navigator.goBack() },
                                    viewModel = editImagesViewModel,
                                )
                            }

                            entry<EditLyricsKey> { key ->
                                val editLyricsViewModel =
                                    hiltViewModel<
                                        EditLyricsViewModel,
                                        EditLyricsViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                EditLyricsScreen(
                                    onNavigateUp = { navigator.goBack() },
                                    viewModel = editLyricsViewModel,
                                )
                            }

                            entry<FavoritesKey> {
                                FavoritesScreen(
                                    onMenuClick = onMenuClick,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onViewAllClick = { category ->
                                        navigator.navigate(FavoritesCategoryKey(category.name))
                                    },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onBrowseMediaClick = { navigator.browseHome() },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onMusicAlbumClick = { albumId ->
                                        navigator.navigateToMusicAlbum(albumId)
                                    },
                                    onMusicArtistClick = { artist ->
                                        navigator.openArtist(artist)
                                    },
                                    onMusicPlaylistClick = { playlistId ->
                                        navigator.navigateToMusicPlaylist(playlistId)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                    mainUiState = mainUiState,
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<WatchlistKey> {
                                WatchlistScreen(
                                    onMenuClick = onMenuClick,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onViewAllClick = { category ->
                                        navigator.navigate(WatchlistCategoryKey(category.name))
                                    },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onBrowseMediaClick = { navigator.browseHome() },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onNavigateToSeerrMedia = { seerrItem ->
                                        navigator.navigateToSeerrMedia(seerrItem)
                                    },
                                    onNavigateToFilteredMedia = { filterParams ->
                                        navigator.navigateToFilteredMedia(filterParams)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                    mainUiState = mainUiState,
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<RequestsKey> {
                                SeerrImages {
                                    RequestsScreen(
                                        onMenuClick = onMenuClick,
                                        onSearchClick = { navigator.navigateToSearch() },
                                        onProfileClick = { navigator.navigateToSettings() },
                                        mainUiState = mainUiState,
                                        onNavigateToFilteredMedia = { filterParams ->
                                            navigator.navigateToFilteredMedia(filterParams)
                                        },
                                        onItemClick = { jellyfinItemId, itemType ->
                                            navigator.navigate(
                                                ItemDetailKey(
                                                    itemId = jellyfinItemId,
                                                    itemType = itemType,
                                                ),
                                            )
                                        },
                                        onNavigateToSeerrMedia = { seerrItem ->
                                            navigator.navigateToSeerrMedia(seerrItem)
                                        },
                                        onOpenRequestedTitle =
                                            if (isTelevision) navigator::navigateToRequestedTitle
                                            else null,
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }
                            }

                            entry<LiveTvKey> {
                                com.makd.afinity.ui.livetv.LiveTvScreen(
                                    onMenuClick = onMenuClick,
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onGuideClick = {
                                        navigator.navigate(LiveTvGuideKey)
                                    },
                                    onChannelsClick = {
                                        navigator.navigate(LiveTvChannelsKey)
                                    },
                                    onRecordingsClick = {
                                        navigator.navigate(LiveTvRecordingsKey)
                                    },
                                    onProgramClick = { programId ->
                                        navigator.navigateToLiveTvProgram(programId)
                                    },
                                    mainUiState = mainUiState,
                                    modifier = Modifier.fillMaxSize(),
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<LiveTvGuideKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                if (isTelevision) {
                                    TvGuideScreen(
                                        onBackClick = up.onBack,
                                        mainUiState = mainUiState,
                                        onSearchClick = { navigator.navigateToSearch() },
                                        onProfileClick = { navigator.navigateToSettings() },
                                        onChannelClick = { channelId ->
                                            navigator.navigateToLiveTvChannel(channelId)
                                        },
                                        onProgramClick = { programId ->
                                            navigator.navigateToLiveTvProgram(programId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    com.makd.afinity.ui.livetv.guide.LiveTvGuideScreen(
                                        onBackClick = up.onBack,
                                        mainUiState = mainUiState,
                                        onSearchClick = { navigator.navigateToSearch() },
                                        onProfileClick = { navigator.navigateToSettings() },
                                        onChannelClick = { channelId ->
                                            navigator.navigateToLiveTvChannel(channelId)
                                        },
                                        onProgramClick = { programId ->
                                            navigator.navigateToLiveTvProgram(programId)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }
                            }

                            entry<LiveTvChannelsKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                com.makd.afinity.ui.livetv.channels.LiveTvChannelsScreen(
                                    onBackClick = up.onBack,
                                    mainUiState = mainUiState,
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onChannelClick = { channelId ->
                                        navigator.navigateToLiveTvChannel(channelId)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<LiveTvRecordingsKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                com.makd.afinity.ui.livetv.recordings.LiveTvRecordingsScreen(
                                    onBackClick = up.onBack,
                                    mainUiState = mainUiState,
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onProgramClick = { programId ->
                                        navigator.navigateToLiveTvProgram(programId)
                                    },
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<LiveTvProgramKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val liveTvProgramViewModel =
                                    hiltViewModel<
                                        LiveTvProgramViewModel,
                                        LiveTvProgramViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                com.makd.afinity.ui.livetv.program.LiveTvProgramScreen(
                                    viewModel = liveTvProgramViewModel,
                                    onChannelClick = { channelId ->
                                        navigator.navigateToLiveTvChannel(channelId)
                                    },
                                    onProgramClick = { programId ->
                                        navigator.navigateToLiveTvProgram(programId)
                                    },
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    modifier = Modifier.fillMaxSize(),
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<LiveTvChannelKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val liveTvChannelViewModel =
                                    hiltViewModel<
                                        LiveTvChannelViewModel,
                                        LiveTvChannelViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                com.makd.afinity.ui.livetv.channel.LiveTvChannelScreen(
                                    viewModel = liveTvChannelViewModel,
                                    onProgramClick = { programId ->
                                        navigator.navigateToLiveTvProgram(programId)
                                    },
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<FilteredMediaKey> { key ->
                                val filterParams =
                                    FilterParams(
                                        FilterType.valueOf(key.filterType),
                                        key.filterId,
                                        key.filterName,
                                        key.filterData,
                                    )

                                val up = rememberUpNavigation(navigator, key)
                                SeerrImages {
                                    FilteredMediaScreen(
                                        onBackClick = up.onBack,
                                        filterParams = filterParams,
                                        onSearchClick = { navigator.navigateToSearch() },
                                        onProfileClick = { navigator.navigateToSettings() },
                                        mainUiState = mainUiState,
                                        onItemClick = { jellyfinItemId, itemType ->
                                            navigator.navigate(
                                                ItemDetailKey(
                                                    itemId = jellyfinItemId,
                                                    itemType = itemType,
                                                ),
                                            )
                                        },
                                        onNavigateToSeerrMedia = { seerrItem ->
                                            navigator.navigateToSeerrMedia(seerrItem)
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }
                            }

                            entry<FavoritesCategoryKey> { key ->
                                val category = FavoritesCategory.valueOf(key.category)

                                val up = rememberUpNavigation(navigator, key)
                                FavoritesCategoryScreen(
                                    onBackClick = up.onBack,
                                    category = category,
                                    mainUiState = mainUiState,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onMusicAlbumClick = { albumId ->
                                        navigator.navigateToMusicAlbum(albumId)
                                    },
                                    onMusicArtistClick = { artist ->
                                        navigator.openArtist(artist)
                                    },
                                    onMusicPlaylistClick = { playlistId ->
                                        navigator.navigateToMusicPlaylist(playlistId)
                                    },
                                    widthSizeClass = widthSizeClass,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<DownloadedCategoryKey> { key ->
                                val category = DownloadedCategory.valueOf(key.category)
                                val homeOwner = homeViewModelStoreOwner.owner
                                val homeViewModel: HomeViewModel =
                                    if (homeOwner != null) {
                                        hiltViewModel(homeOwner)
                                    } else {
                                        hiltViewModel()
                                    }

                                val up = rememberUpNavigation(navigator, key)
                                DownloadedCategoryScreen(
                                    onBackClick = up.onBack,
                                    category = category,
                                    mainUiState = mainUiState,
                                    homeViewModel = homeViewModel,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onAbsItemClick = { itemId ->
                                        navigator.navigate(AudiobookshelfItemKey(itemId))
                                    },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onMusicAlbumClick = { albumId ->
                                        navigator.navigateToMusicAlbum(albumId)
                                    },
                                    onOpenMusicPlayer = {
                                        navigator.navigateToMusicPlayer()
                                    },
                                    widthSizeClass = widthSizeClass,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<FranchiseKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val franchiseViewModel =
                                    hiltViewModel<
                                        FranchiseViewModel,
                                        FranchiseViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                FranchiseScreen(
                                    viewModel = franchiseViewModel,
                                    onBackClick = up.onBack,
                                    mainUiState = mainUiState,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    widthSizeClass = widthSizeClass,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<CuratedListKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val curatedListViewModel =
                                    hiltViewModel<
                                        CuratedListViewModel,
                                        CuratedListViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                CuratedListScreen(
                                    viewModel = curatedListViewModel,
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onRequestClick = { mediaType, tmdbId, title ->
                                        navigator.navigate(
                                            SeerrMediaDetailKey(
                                                mediaType = mediaType,
                                                tmdbId = tmdbId,
                                                title = title,
                                            ),
                                        )
                                    },
                                    onShowSnackbar = { message ->
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(message)
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<CalendarKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                CalendarScreen(
                                    onBackClick = up.onBack,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onRequestClick = { mediaType, tmdbId, title ->
                                        navigator.navigate(
                                            SeerrMediaDetailKey(
                                                mediaType = mediaType,
                                                tmdbId = tmdbId,
                                                title = title,
                                            ),
                                        )
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<WatchPathKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val watchPathViewModel =
                                    hiltViewModel<
                                        WatchPathViewModel,
                                        WatchPathViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                val openItem: (AfinityItem) -> Unit = { item ->
                                    navigator.navigateToItem(item)
                                }
                                val openRequest: (WatchPathNode) -> Unit = { node ->
                                    navigator.navigate(
                                        SeerrMediaDetailKey(
                                            mediaType =
                                                if (node.type == WatchPathNodeType.TV) "tv"
                                                else "movie",
                                            tmdbId = node.tmdb,
                                            title = node.title,
                                        ),
                                    )
                                }
                                val openCharacters: (String, String) -> Unit = { packId, routeId ->
                                    navigator.navigate(WatchPathCharactersKey(packId, routeId))
                                }
                                if (isTelevision) {
                                    TvWatchPathScreen(
                                        viewModel = watchPathViewModel,
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onItemClick = openItem,
                                        onRequestClick = openRequest,
                                        onCharactersClick = openCharacters,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    WatchPathScreen(
                                        viewModel = watchPathViewModel,
                                        onBackClick = up.onBack,
                                        onHomeClick = up.onHome,
                                        onItemClick = openItem,
                                        onRequestClick = openRequest,
                                        onCharactersClick = openCharacters,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }

                            entry<WatchPathCharactersKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val watchPathCharactersViewModel =
                                    hiltViewModel<
                                        WatchPathCharactersViewModel,
                                        WatchPathCharactersViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                WatchPathCharactersScreen(
                                    viewModel = watchPathCharactersViewModel,
                                    onBackClick = up.onBack,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onRequestClick = { node ->
                                        navigator.navigate(
                                            SeerrMediaDetailKey(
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

                            entry<WatchlistCategoryKey> { key ->
                                val category = WatchlistCategory.valueOf(key.category)

                                val up = rememberUpNavigation(navigator, key)
                                WatchlistCategoryScreen(
                                    onBackClick = up.onBack,
                                    category = category,
                                    mainUiState = mainUiState,
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSeriesClick = { seriesId ->
                                        navigator.navigateToSeries(seriesId)
                                    },
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    widthSizeClass = widthSizeClass,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<SeerrMediaDetailKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val seerrMediaDetailViewModel =
                                    hiltViewModel<
                                        SeerrMediaDetailViewModel,
                                        SeerrMediaDetailViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                val onLibraryItemClick: (String, String?) -> Unit =
                                    { jellyfinItemId, itemType ->
                                        navigator.navigate(
                                            ItemDetailKey(
                                                itemId = jellyfinItemId,
                                                itemType = itemType,
                                            ),
                                        )
                                    }
                                SeerrImages {
                                    if (isTelevision) {
                                        TvSeerrMediaDetailScreen(
                                            viewModel = seerrMediaDetailViewModel,
                                            onItemClick = onLibraryItemClick,
                                            onNavigateToFilteredMedia = { filterParams ->
                                                navigator.navigateToFilteredMedia(filterParams)
                                            },
                                            onNavigateToSeerrMedia = { seerrItem ->
                                                navigator.navigateToSeerrMedia(seerrItem)
                                            },
                                            onBackClick = up.onBack,
                                            onHomeClick = up.onHome,
                                            modifier = Modifier.fillMaxSize(),
                                            widthSizeClass = widthSizeClass,
                                        )
                                    } else {
                                        com.makd.afinity.ui.requests.SeerrMediaDetailScreen(
                                            viewModel = seerrMediaDetailViewModel,
                                            onItemClick = onLibraryItemClick,
                                            onNavigateToFilteredMedia = { filterParams ->
                                                navigator.navigateToFilteredMedia(filterParams)
                                            },
                                            onNavigateToSeerrMedia = { seerrItem ->
                                                navigator.navigateToSeerrMedia(seerrItem)
                                            },
                                            onBackClick = up.onBack,
                                            onNavigateHome = up.onHome,
                                            modifier = Modifier.fillMaxSize(),
                                            widthSizeClass = widthSizeClass,
                                        )
                                    }
                                }
                            }

                            entry<TvAppsKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                TvAllAppsScreen(
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<SearchKey> {
                                val onBackClick = dropUnlessResumed { navigator.goBack() }
                                val searchActions =
                                    remember(navigator, onBackClick) {
                                        SearchActions(
                                            onBackClick = onBackClick,
                                            onItemClick = { item ->
                                                navigator.navigateToItem(item)
                                            },
                                            onGenreClick = { genre ->
                                                navigator.navigate(GenreResultsKey(genre))
                                            },
                                            onSeriesClick = { seriesId ->
                                                navigator.navigateToSeries(seriesId)
                                            },
                                            onPersonClick = { person ->
                                                navigator.openPerson(person)
                                            },
                                            onAudiobookshelfItemClick = { itemId ->
                                                navigator.navigate(AudiobookshelfItemKey(itemId))
                                            },
                                            onAudiobookshelfGenreClick = { genre ->
                                                navigator.navigate(
                                                    AudiobookshelfGenreResultsKey(genre),
                                                )
                                            },
                                            onMusicAlbumClick = { albumId ->
                                                navigator.navigateToMusicAlbum(albumId)
                                            },
                                            onMusicArtistClick = { artist ->
                                                navigator.openArtist(artist)
                                            },
                                            onMusicPlaylistClick = { playlistId ->
                                                navigator.navigate(PlaylistKey(playlistId))
                                            },
                                            onSeerrMediaClick = { seerrItem ->
                                                navigator.navigateToSeerrMedia(seerrItem)
                                            },
                                            onEditMetadataClick = { itemId ->
                                                navigator.navigateToEditMetadata(itemId)
                                            },
                                            onEditImagesClick = { itemId ->
                                                navigator.navigateToEditImages(itemId)
                                            },
                                            onEditLyricsClick = { itemId ->
                                                navigator.navigateToEditLyrics(itemId)
                                            },
                                        )
                                    }
                                if (isTelevision) {
                                    TvSearchScreen(
                                        actions = searchActions,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    SearchScreen(
                                        actions = searchActions,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }

                            entry<GenreResultsKey> { key ->
                                GenreResultsScreen(
                                    genre = key.genre,
                                    onBackClick = dropUnlessResumed { navigator.goBack() },
                                    onItemClick = { item ->
                                        navigator.navigateToItem(item)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<AudiobookshelfGenreResultsKey> { key ->
                                AudiobookshelfGenreResultsScreen(
                                    genre = key.genre,
                                    onBackClick = dropUnlessResumed { navigator.goBack() },
                                    onItemClick = { itemId ->
                                        navigator.navigate(AudiobookshelfItemKey(itemId))
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<SettingsKey>(metadata = settingsListPane()) {
                                val openSection =
                                    navigator.visibleKeys
                                        .filterIsInstance<SettingsSectionKey>()
                                        .lastOrNull()
                                        ?.section
                                if (isTelevision) {
                                    TvSettingsScreen(
                                        openSection = openSection,
                                        onBackClick =
                                            dropUnlessResumed { navigator.closeSettings() },
                                        onSectionClick = { section ->
                                            navigator.openSettings(section)
                                        },
                                    )
                                } else {
                                    SettingsScreen(
                                        openSection = openSection,
                                        onBackClick =
                                            dropUnlessResumed { navigator.closeSettings() },
                                        onSectionClick = { section ->
                                            navigator.openSettings(section)
                                        },
                                        onControlPanelClick = {
                                            navigator.navigateSingleTop(AdminServerKey)
                                        },
                                        onAudiobookshelfControlPanelClick = {
                                            navigator.navigateSingleTop(AbsAdminServerKey)
                                        },
                                        onOpenYourYear = { year ->
                                            navigator.navigate(YourYearKey(year))
                                        },
                                    )
                                }
                            }

                            entry<SettingsSectionKey>(metadata = settingsDetailPane()) { key ->
                                if (isTelevision) {
                                    TvSettingsSectionScreen(
                                        section = key.section,
                                        onBackClick = { navigator.popIfTop(key) },
                                        onOpenSection = { section ->
                                            navigator.openSettings(section)
                                        },
                                        onAddServerClick = {
                                            navigator.navigate(AddEditServerKey())
                                        },
                                        onEditServerClick = { serverId ->
                                            navigator.navigate(AddEditServerKey(serverId))
                                        },
                                        onAddAccountClick = { serverUrl ->
                                            navigator.navigate(LoginKey(serverUrl = serverUrl))
                                        },
                                    )
                                } else {
                                    SettingsSectionScreen(
                                        section = key.section,
                                        onBackClick = { navigator.popIfTop(key) },
                                        onOpenSection = { section ->
                                            navigator.openSettings(section)
                                        },
                                        onCustomSectionsClick = {
                                            navigator.navigate(CustomSectionsKey)
                                        },
                                        onAddServerClick = {
                                            navigator.navigate(AddEditServerKey())
                                        },
                                        onEditServerClick = { serverId ->
                                            navigator.navigate(AddEditServerKey(serverId))
                                        },
                                        onControlPanelClick = {
                                            navigator.navigateSingleTop(AdminServerKey)
                                        },
                                        onAudiobookshelfControlPanelClick = {
                                            navigator.navigateSingleTop(AbsAdminServerKey)
                                        },
                                        onAddAccountClick = { serverUrl ->
                                            navigator.navigate(LoginKey(serverUrl = serverUrl))
                                        },
                                        onAbsItemClick = { itemId ->
                                            navigator.navigate(AudiobookshelfItemKey(itemId))
                                        },
                                    )
                                }
                            }

                            entry<CustomSectionsKey>(metadata = settingsDetailPane()) { key ->
                                Box(modifier = Modifier.fillMaxSize().settingsDetailInsets()) {
                                    CustomSectionsScreen(
                                        onBackClick = { navigator.popIfTop(key) },
                                    )
                                }
                            }

                            entry<AddEditServerKey>(metadata = settingsDetailPane()) { key ->
                                Box(modifier = Modifier.fillMaxSize().settingsDetailInsets()) {
                                    AddEditServerScreen(
                                        onBackClick = { navigator.popIfTop(key) },
                                        viewModel =
                                            hiltViewModel<
                                                AddEditServerViewModel,
                                                AddEditServerViewModel.Factory,
                                            > {
                                                it.create(key)
                                            },
                                    )
                                }
                            }

                            entry<AdminServerKey> {
                                ControlPanelRoute(
                                    onBackClick = dropUnlessResumed { navigator.goBack() },
                                )
                            }

                            entry<AbsEditMetadataKey> { key ->
                                val absEditMetadataViewModel =
                                    hiltViewModel<
                                        AbsEditMetadataViewModel,
                                        AbsEditMetadataViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsEditMetadataScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absEditMetadataViewModel,
                                )
                            }

                            entry<AbsCoverKey> { key ->
                                val absCoverViewModel =
                                    hiltViewModel<AbsCoverViewModel, AbsCoverViewModel.Factory> {
                                        it.create(key)
                                    }
                                AbsCoverScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absCoverViewModel,
                                )
                            }

                            entry<AbsChaptersKey> { key ->
                                val absChaptersViewModel =
                                    hiltViewModel<
                                        AbsChaptersViewModel,
                                        AbsChaptersViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsChaptersScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absChaptersViewModel,
                                )
                            }

                            entry<AbsFilesKey> { key ->
                                val absFilesViewModel =
                                    hiltViewModel<AbsFilesViewModel, AbsFilesViewModel.Factory> {
                                        it.create(key)
                                    }
                                AbsFilesScreen(
                                    onBackClick = { navigator.popIfTop(key) },
                                    viewModel = absFilesViewModel,
                                )
                            }

                            entry<AbsFindEpisodesKey> { key ->
                                val absFindEpisodesViewModel =
                                    hiltViewModel<
                                        AbsFindEpisodesViewModel,
                                        AbsFindEpisodesViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsFindEpisodesScreen(
                                    onBackClick = { navigator.popIfTop(key) },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    viewModel = absFindEpisodesViewModel,
                                )
                            }

                            entry<AbsEditEpisodeKey> { key ->
                                val absEditEpisodeViewModel =
                                    hiltViewModel<
                                        AbsEditEpisodeViewModel,
                                        AbsEditEpisodeViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsEditEpisodeScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absEditEpisodeViewModel,
                                )
                            }

                            entry<AbsMatchEpisodeKey> { key ->
                                val absMatchEpisodeViewModel =
                                    hiltViewModel<
                                        AbsMatchEpisodeViewModel,
                                        AbsMatchEpisodeViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsMatchEpisodeScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absMatchEpisodeViewModel,
                                )
                            }

                            entry<AbsMatchKey> { key ->
                                val absMatchViewModel =
                                    hiltViewModel<AbsMatchViewModel, AbsMatchViewModel.Factory> {
                                        it.create(key)
                                    }
                                AbsMatchScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absMatchViewModel,
                                )
                            }

                            entry<AbsAddPodcastKey> { key ->
                                val absAddPodcastViewModel =
                                    hiltViewModel<
                                        AbsAddPodcastViewModel,
                                        AbsAddPodcastViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsAddPodcastScreen(
                                    onBackClick = { navigator.popIfTop(key) },
                                    onOpenItem = { itemId ->
                                        navigator.navigateSingleTop(AudiobookshelfItemKey(itemId))
                                    },
                                    onAdded = { itemId ->
                                        navigator.replaceTop(AudiobookshelfItemKey(itemId))
                                    },
                                    viewModel = absAddPodcastViewModel,
                                )
                            }

                            entry<AbsImportPodcastsKey> { key ->
                                val absImportPodcastsViewModel =
                                    hiltViewModel<
                                        AbsImportPodcastsViewModel,
                                        AbsImportPodcastsViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsImportPodcastsScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    viewModel = absImportPodcastsViewModel,
                                )
                            }

                            entry<AbsUploadKey> { key ->
                                val absUploadViewModel =
                                    hiltViewModel<AbsUploadViewModel, AbsUploadViewModel.Factory> {
                                        it.create(key)
                                    }
                                AbsUploadScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absUploadViewModel,
                                )
                            }

                            entry<AbsEditItemsKey> { key ->
                                val absEditItemsViewModel =
                                    hiltViewModel<
                                        AbsEditItemsViewModel,
                                        AbsEditItemsViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsEditItemsScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    viewModel = absEditItemsViewModel,
                                )
                            }

                            entry<AbsAudioToolsKey> { key ->
                                val absAudioToolsViewModel =
                                    hiltViewModel<
                                        AbsAudioToolsViewModel,
                                        AbsAudioToolsViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsAudioToolsScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absAudioToolsViewModel,
                                )
                            }

                            entry<AbsEditSeriesKey> { key ->
                                val absEditSeriesViewModel =
                                    hiltViewModel<
                                        AbsEditSeriesViewModel,
                                        AbsEditSeriesViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsEditSeriesScreen(
                                    onClose = { navigator.popIfTop(key) },
                                    viewModel = absEditSeriesViewModel,
                                )
                            }

                            entry<AbsAdminServerKey> {
                                AbsControlPanelRoute(
                                    onBackClick = dropUnlessResumed { navigator.goBack() },
                                    onOpenItem = { itemId ->
                                        navigator.navigate(AudiobookshelfItemKey(itemId))
                                    },
                                    onPlaySession = { session ->
                                        session.libraryItemId?.let { itemId ->
                                            navigator.navigate(
                                                AudiobookshelfPlayerKey(
                                                    itemId = itemId,
                                                    episodeId = session.episodeId,
                                                    startPosition = session.currentTime,
                                                ),
                                            )
                                        }
                                    },
                                    onAddPodcast = { libraryId ->
                                        navigator.navigateSingleTop(AbsAddPodcastKey(libraryId))
                                    },
                                    onImportPodcasts = { libraryId, source ->
                                        navigator.navigateSingleTop(
                                            AbsImportPodcastsKey(libraryId, source),
                                        )
                                    },
                                    onUpload = { libraryId ->
                                        navigator.navigateSingleTop(AbsUploadKey(libraryId))
                                    },
                                )
                            }

                            entry<LoginKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val loginViewModel =
                                    hiltViewModel<LoginViewModel, LoginViewModel.Factory> {
                                        it.create(key)
                                    }
                                val onLoginSuccess: () -> Unit = {
                                    coroutineScope.launch {
                                        val target =
                                            if (viewModel.isOnboardingFirstRunDone()) {
                                                HomeKey
                                            } else {
                                                ServicesHubKey("firstRun")
                                            }
                                        Timber.d("Login success → $target")
                                        if (target is ServicesHubKey) {
                                            navigator.resetToAuth(target)
                                        } else {
                                            navigator.resetToMain(target)
                                        }
                                    }
                                }
                                if (isTelevision) {
                                    TvLoginScreen(
                                        viewModel = loginViewModel,
                                        openedForServer = !key.serverUrl.isNullOrBlank(),
                                        onLoginSuccess = onLoginSuccess,
                                        onLeave = up.onBack,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    LoginScreen(
                                        viewModel = loginViewModel,
                                        onBackClick = if (up.hasPrevious) up.onBack else null,
                                        onLoginSuccess = onLoginSuccess,
                                        modifier = Modifier.fillMaxSize(),
                                        widthSizeClass = widthSizeClass,
                                    )
                                }
                            }

                            entry<ServicesHubKey> { key ->
                                val entry = key.entry
                                ServicesHubScreen(
                                    onFinish = {
                                        if (navigator.visibleKeys.size > 1) {
                                            navigator.goBack()
                                        } else {
                                            navigator.resetToMain(HomeKey)
                                        }
                                    },
                                    onNavigateToServerManagement = {
                                        navigator.openSettings(
                                            SettingsPaneDestination.ServerManagement,
                                        )
                                    },
                                    finishLabel =
                                        if (entry == "manual") R.string.services_hub_finish_done
                                        else R.string.services_hub_finish_go_to_app,
                                    showRatings = entry == "manual",
                                    showAppBar = entry == "manual",
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            entry<MusicLibraryKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val musicLibraryViewModel =
                                    hiltViewModel<
                                        MusicLibraryViewModel,
                                        MusicLibraryViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                MusicLibraryScreen(
                                    viewModel = musicLibraryViewModel,
                                    onBackClick = up.onBack,
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onMusicAlbumClick = { albumId ->
                                        navigator.navigateToMusicAlbum(albumId)
                                    },
                                    onMusicArtistClick = { artist ->
                                        navigator.openArtist(artist)
                                    },
                                    onBrowseClick = { libraryId, libraryName, tab ->
                                        navigator.navigate(
                                            MusicBrowseKey(
                                                libraryId = libraryId,
                                                libraryName = libraryName,
                                                tab = tab,
                                            ),
                                        )
                                    },
                                    onOpenMusicPlayer = {
                                        navigator.navigateToMusicPlayer()
                                    },
                                    onMenuClick = libraryMenuClick,
                                )
                            }

                            entry<MusicBrowseKey> { key ->
                                val tab =
                                    LibraryFilter.entries.firstOrNull { it.name == key.tab }
                                        ?: LibraryFilter.Albums
                                val up = rememberUpNavigation(navigator, key)
                                val musicLibraryViewModel =
                                    hiltViewModel<
                                        MusicLibraryViewModel,
                                        MusicLibraryViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                MusicBrowseScreen(
                                    viewModel = musicLibraryViewModel,
                                    onBackClick = up.onBack,
                                    tab = tab,
                                    onProfileClick = { navigator.navigateToSettings() },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onMusicAlbumClick = { albumId ->
                                        navigator.navigateToMusicAlbum(albumId)
                                    },
                                    onMusicArtistClick = { artist ->
                                        navigator.openArtist(artist)
                                    },
                                    onMusicPlaylistClick = { playlistId ->
                                        navigator.navigateToMusicPlaylist(playlistId)
                                    },
                                    onMusicGenreClick = { genre, libraryId ->
                                        navigator.navigate(
                                            MusicGenreKey(
                                                genreName = genre.name,
                                                imageUrl = genre.imageUrl,
                                                genreId = genre.id.toString(),
                                                libraryId = libraryId.toString(),
                                            ),
                                        )
                                    },
                                    onOpenMusicPlayer = {
                                        navigator.navigateToMusicPlayer()
                                    },
                                    onEditMetadataClick = { itemId ->
                                        navigator.navigateToEditMetadata(itemId)
                                    },
                                    onEditImagesClick = { itemId ->
                                        navigator.navigateToEditImages(itemId)
                                    },
                                    onEditLyricsClick = { itemId ->
                                        navigator.navigateToEditLyrics(itemId)
                                    },
                                )
                            }

                            entry<AudiobookDetailKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val audiobookDetailViewModel =
                                    hiltViewModel<
                                        AudiobookDetailViewModel,
                                        AudiobookDetailViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AudiobookDetailScreen(
                                    viewModel = audiobookDetailViewModel,
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onPlayClick = { book, startSeconds ->
                                        navigator.navigate(
                                            AudiobookshelfPlayerKey(
                                                itemId = book.playableParts.first().id.toString(),
                                                startPosition = startSeconds,
                                                source = Destination.AUDIOBOOK_SOURCE_JELLYFIN,
                                            ),
                                        )
                                    },
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<BookDetailKey> { key ->
                                val bookContext = LocalContext.current
                                val up = rememberUpNavigation(navigator, key)
                                val bookDetailViewModel =
                                    hiltViewModel<
                                        BookDetailViewModel,
                                        BookDetailViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                BookDetailScreen(
                                    viewModel = bookDetailViewModel,
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onPersonClick = { person ->
                                        navigator.openPerson(person)
                                    },
                                    onBookClick = { book ->
                                        navigator.navigateToItem(book)
                                    },
                                    onReadClick = { book ->
                                        if (book.format == BookFormat.EPUB) {
                                            bookContext.startActivity(
                                                EpubReaderActivity.intent(bookContext, book.id),
                                            )
                                        } else {
                                            navigator.navigate(
                                                BookReaderKey(
                                                    book.id.toString(),
                                                ),
                                            )
                                        }
                                    },
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<BookReaderKey> { key ->
                                val readerContext = LocalContext.current
                                val pageReaderViewModel =
                                    hiltViewModel<
                                        PageReaderViewModel,
                                        PageReaderViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                PageReaderScreen(
                                    viewModel = pageReaderViewModel,
                                    onBack = { navigator.popIfTop(key) },
                                    onOpenBook = { next ->
                                        if (next.format == BookFormat.EPUB) {
                                            navigator.popIfTop(key)
                                            readerContext.startActivity(
                                                EpubReaderActivity.intent(
                                                    readerContext,
                                                    next.id,
                                                ),
                                            )
                                        } else {
                                            navigator.replaceTop(
                                                BookReaderKey(next.id.toString()),
                                            )
                                        }
                                    },
                                )
                            }

                            entry<MusicAlbumKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val musicAlbumViewModel =
                                    hiltViewModel<
                                        MusicAlbumViewModel,
                                        MusicAlbumViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                MusicAlbumScreen(
                                    viewModel = musicAlbumViewModel,
                                    onMusicAlbumClick = { albumId ->
                                        navigator.navigateToMusicAlbum(albumId)
                                    },
                                    onMusicArtistClick = { artist ->
                                        navigator.openArtist(artist)
                                    },
                                    onMusicVideoClick = { videoId ->
                                        navigator.navigate(ItemDetailKey(videoId))
                                    },
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onEditMetadataClick = { itemId ->
                                        navigator.navigateToEditMetadata(itemId)
                                    },
                                    onEditImagesClick = { itemId ->
                                        navigator.navigateToEditImages(itemId)
                                    },
                                    onEditLyricsClick = { itemId ->
                                        navigator.navigateToEditLyrics(itemId)
                                    },
                                    onIdentifyClick = { itemId ->
                                        navigator.navigate(
                                            IdentifyItemKey(
                                                itemId,
                                                "MusicAlbum",
                                            ),
                                        )
                                    },
                                    onNavigateUp = {
                                        navigator.popIfTop(key)
                                    },
                                )
                            }

                            entry<MusicArtistKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val musicArtistViewModel =
                                    hiltViewModel<
                                        MusicArtistViewModel,
                                        MusicArtistViewModel.Factory,
                                    > {
                                        it.create(key, navigator.openedArtist(key))
                                    }
                                MusicArtistScreen(
                                    viewModel = musicArtistViewModel,
                                    onMusicAlbumClick = { albumId ->
                                        navigator.navigateToMusicAlbum(albumId)
                                    },
                                    onMusicVideoClick = { videoId ->
                                        navigator.navigate(ItemDetailKey(videoId))
                                    },
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onEditMetadataClick = { itemId ->
                                        navigator.navigateToEditMetadata(itemId)
                                    },
                                    onEditImagesClick = { itemId ->
                                        navigator.navigateToEditImages(itemId)
                                    },
                                    onEditLyricsClick = { itemId ->
                                        navigator.navigateToEditLyrics(itemId)
                                    },
                                    onNavigateUp = {
                                        navigator.popIfTop(key)
                                    },
                                )
                            }

                            entry<PlaylistKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val playlistViewModel =
                                    hiltViewModel<
                                        PlaylistViewModel,
                                        PlaylistViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                PlaylistScreen(
                                    viewModel = playlistViewModel,
                                    onPlaylistDeleted = { navigator.goBack() },
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onEditMetadataClick = { itemId ->
                                        navigator.navigateToEditMetadata(itemId)
                                    },
                                    onEditImagesClick = { itemId ->
                                        navigator.navigateToEditImages(itemId)
                                    },
                                    onEditLyricsClick = { itemId ->
                                        navigator.navigateToEditLyrics(itemId)
                                    },
                                )
                            }

                            entry<MusicGenreKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val musicGenreViewModel =
                                    hiltViewModel<
                                        MusicGenreViewModel,
                                        MusicGenreViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                MusicGenreScreen(
                                    viewModel = musicGenreViewModel,
                                    onMusicAlbumClick = { albumId ->
                                        navigator.navigateToMusicAlbum(albumId)
                                    },
                                    onMusicArtistClick = { artist ->
                                        navigator.openArtist(artist)
                                    },
                                    onBackClick = up.onBack,
                                    onHomeClick = up.onHome,
                                    onEditMetadataClick = { itemId ->
                                        navigator.navigateToEditMetadata(itemId)
                                    },
                                    onEditImagesClick = { itemId ->
                                        navigator.navigateToEditImages(itemId)
                                    },
                                    onEditLyricsClick = { itemId ->
                                        navigator.navigateToEditLyrics(itemId)
                                    },
                                )
                            }

                            entry<AudiobookshelfLibrariesKey> {
                                AudiobookshelfLibrariesScreen(
                                    onMenuClick = onMenuClick,
                                    onNavigateToItem = { itemId ->
                                        navigator.navigate(AudiobookshelfItemKey(itemId))
                                    },
                                    onNavigateToPlayer = { itemId, episodeId ->
                                        navigator.navigate(
                                            AudiobookshelfPlayerKey(
                                                itemId = itemId,
                                                episodeId = episodeId,
                                            ),
                                        )
                                    },
                                    onNavigateToSeries = { seriesId, libraryId, seriesName ->
                                        navigator.navigate(
                                            AudiobookshelfSeriesKey(
                                                seriesId,
                                                libraryId,
                                                seriesName,
                                            ),
                                        )
                                    },
                                    onNavigateToSeriesList = {
                                        navigator.navigate(AudiobookshelfSeriesListKey)
                                    },
                                    onNavigateToLibrary = { libraryId, libraryName ->
                                        navigator.navigate(
                                            AudiobookshelfLibraryKey(
                                                libraryId,
                                                libraryName,
                                            ),
                                        )
                                    },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    mainUiState = mainUiState,
                                    widthSizeClass = widthSizeClass,
                                    onShowSnackbar = { message, actionLabel, onAction ->
                                        transientSnackbar.show(message, actionLabel, onAction)
                                    },
                                    onNavigateToRewind = { year ->
                                        navigator.navigate(AudiobookshelfRewindKey(year))
                                    },
                                )
                            }

                            entry<AudiobookshelfRewindKey> { key ->
                                val absRewindViewModel =
                                    hiltViewModel<
                                        AbsRewindViewModel,
                                        AbsRewindViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AbsRewindScreen(
                                    viewModel = absRewindViewModel,
                                    onClose = dropUnlessResumed { navigator.goBack() },
                                    onShowMessage = { message ->
                                        transientSnackbar.show(message)
                                    },
                                    onOpenYourYear = { year ->
                                        navigator.replaceTop(YourYearKey(year))
                                    },
                                )
                            }

                            entry<YourYearKey> { key ->
                                val yourYearViewModel =
                                    hiltViewModel<
                                        YourYearViewModel,
                                        YourYearViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                YourYearScreen(
                                    viewModel = yourYearViewModel,
                                    onClose = dropUnlessResumed { navigator.goBack() },
                                    onShowMessage = { message ->
                                        transientSnackbar.show(message)
                                    },
                                    onOpenAudiobooks = { year ->
                                        navigator.replaceTop(AudiobookshelfRewindKey(year))
                                    },
                                )
                            }

                            entry<AudiobookshelfSeriesListKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                AudiobookshelfSeriesListScreen(
                                    onBackClick = up.onBack,
                                    onNavigateToItem = { itemId ->
                                        navigator.navigate(AudiobookshelfItemKey(itemId))
                                    },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    mainUiState = mainUiState,
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<AudiobookshelfLibraryKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val audiobookshelfLibraryViewModel =
                                    hiltViewModel<
                                        AudiobookshelfLibraryViewModel,
                                        AudiobookshelfLibraryViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AudiobookshelfLibraryScreen(
                                    viewModel = audiobookshelfLibraryViewModel,
                                    onEditItems = { itemIds ->
                                        navigator.navigateSingleTop(
                                            AbsEditItemsKey(key.libraryId, itemIds),
                                        )
                                    },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    onBackClick = up.onBack,
                                    onNavigateToItem = { itemId ->
                                        navigator.navigate(AudiobookshelfItemKey(itemId))
                                    },
                                    onSearchClick = { navigator.navigateToSearch() },
                                    onProfileClick = { navigator.navigateToSettings() },
                                    mainUiState = mainUiState,
                                )
                            }

                            entry<AudiobookshelfItemKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val audiobookshelfItemViewModel =
                                    hiltViewModel<
                                        AudiobookshelfItemViewModel,
                                        AudiobookshelfItemViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AudiobookshelfItemScreen(
                                    viewModel = audiobookshelfItemViewModel,
                                    onBackClick = up.onBack,
                                    onNavigateHome = up.onHome,
                                    onNavigateToPlayer = {
                                        itemId,
                                        episodeId,
                                        startPosition,
                                        episodeSort,
                                        includePlayed ->
                                        navigator.navigate(
                                            AudiobookshelfPlayerKey(
                                                itemId,
                                                episodeId,
                                                startPosition,
                                                episodeSort,
                                                includePlayed,
                                            ),
                                        )
                                    },
                                    onNavigateToSeries = { seriesId, libraryId, seriesName ->
                                        navigator.navigate(
                                            AudiobookshelfSeriesKey(
                                                seriesId,
                                                libraryId,
                                                seriesName,
                                            ),
                                        )
                                    },
                                    onNavigateToItem = { itemId ->
                                        navigator.navigate(AudiobookshelfItemKey(itemId))
                                    },
                                    onEditMetadata = { itemId ->
                                        navigator.navigateSingleTop(AbsEditMetadataKey(itemId))
                                    },
                                    onMatch = { itemId ->
                                        navigator.navigateSingleTop(AbsMatchKey(itemId))
                                    },
                                    onOpenAudioTools = { itemId ->
                                        navigator.navigateSingleTop(AbsAudioToolsKey(itemId))
                                    },
                                    onChangeCover = { itemId ->
                                        navigator.navigateSingleTop(AbsCoverKey(itemId))
                                    },
                                    onEditChapters = { itemId ->
                                        navigator.navigateSingleTop(AbsChaptersKey(itemId))
                                    },
                                    onOpenFiles = { itemId ->
                                        navigator.navigateSingleTop(AbsFilesKey(itemId))
                                    },
                                    onFindEpisodes = { itemId ->
                                        navigator.navigateSingleTop(AbsFindEpisodesKey(itemId))
                                    },
                                    onEditEpisode = { itemId, episodeId ->
                                        navigator.navigateSingleTop(
                                            AbsEditEpisodeKey(itemId, episodeId),
                                        )
                                    },
                                    onMatchEpisode = { itemId, episodeId ->
                                        navigator.navigateSingleTop(
                                            AbsMatchEpisodeKey(itemId, episodeId),
                                        )
                                    },
                                    onShowMessage = { transientSnackbar.show(it) },
                                    widthSizeClass = widthSizeClass,
                                )
                            }

                            entry<AudiobookshelfSeriesKey> { key ->
                                val up = rememberUpNavigation(navigator, key)
                                val audiobookshelfSeriesViewModel =
                                    hiltViewModel<
                                        AudiobookshelfSeriesViewModel,
                                        AudiobookshelfSeriesViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                AudiobookshelfSeriesScreen(
                                    viewModel = audiobookshelfSeriesViewModel,
                                    onEditSeries = {
                                        navigator.navigateSingleTop(
                                            AbsEditSeriesKey(key.seriesId, key.libraryId),
                                        )
                                    },
                                    onBackClick = up.onBack,
                                    onNavigateHome = up.onHome,
                                    onNavigateToPlayer = { itemId, episodeId, startPosition ->
                                        navigator.navigate(
                                            AudiobookshelfPlayerKey(
                                                itemId = itemId,
                                                episodeId = episodeId,
                                                startPosition = startPosition,
                                            ),
                                        )
                                    },
                                )
                            }

                            entry<AudiobookshelfPlayerKey>(metadata = audioPlayerMetadata) { key ->
                                val audiobookshelfPlayerViewModel =
                                    hiltViewModel<
                                        AudiobookshelfPlayerViewModel,
                                        AudiobookshelfPlayerViewModel.Factory,
                                    > {
                                        it.create(key)
                                    }
                                if (isTelevision) {
                                    TvAudiobookPlayerScreen(
                                        viewModel = audiobookshelfPlayerViewModel,
                                        onNavigateBack = dropUnlessResumed { navigator.goBack() },
                                    )
                                } else {
                                    AudiobookshelfPlayerScreen(
                                        sheet = playerSheet,
                                        viewModel = audiobookshelfPlayerViewModel,
                                        onNavigateBack = dropUnlessResumed { navigator.goBack() },
                                    )
                                }
                            }

                            entry<MusicPlayerKey>(metadata = audioPlayerMetadata) {
                                val playerLifecycleOwner = LocalLifecycleOwner.current
                                val onNavigateToAlbum: (String) -> Unit = { albumId ->
                                    if (playerLifecycleOwner.isResumed()) {
                                        navigator.leavePlayerFor(MusicAlbumKey(albumId))
                                    }
                                }
                                val onNavigateToArtist: (AfinityArtist) -> Unit = { artist ->
                                    if (playerLifecycleOwner.isResumed()) {
                                        navigator.openArtistFromPlayer(artist)
                                    }
                                }
                                if (isTelevision) {
                                    TvMusicPlayerScreen(
                                        onNavigateBack = dropUnlessResumed { navigator.goBack() },
                                        onNavigateToAlbum = onNavigateToAlbum,
                                        onNavigateToArtist = onNavigateToArtist,
                                    )
                                } else {
                                    MusicPlayerScreen(
                                        sheet = playerSheet,
                                        onNavigateBack = dropUnlessResumed { navigator.goBack() },
                                        onNavigateToAlbum = onNavigateToAlbum,
                                        onNavigateToArtist = onNavigateToArtist,
                                    )
                                }
                            }
                        }

                        val settingsSceneStrategy = rememberSettingsSceneStrategy()
                        val coverMotion =
                            remember(this@SharedTransitionLayout, isTelevision) {
                                CoverMotion(this@SharedTransitionLayout, isTelevision)
                            }
                        val entries = navigationState.toDecoratedEntries(entryProvider)
                        SideEffect {
                            playerSheet.publish(entries.lastOrNull()?.takeIf { it.isPlayerSheet })
                        }
                        CompositionLocalProvider(LocalCoverMotion provides coverMotion) {
                            NavDisplay(
                                entries = entries.filterNot { it.isPlayerSheet },
                                modifier = Modifier.fillMaxSize(),
                                sceneStrategies = listOf(settingsSceneStrategy),
                                sharedTransitionScope = this@SharedTransitionLayout,
                                transitionSpec = { screenChange() },
                                popTransitionSpec = { screenChange() },
                                predictivePopTransitionSpec = { screenChange() },
                                onBack = {
                                    if (
                                        isTelevision &&
                                            settingsSceneStrategy.listFocus.hasFocus &&
                                            navigator.currentKey is SettingsSectionKey
                                    ) {
                                        navigator.closeSettings()
                                    } else {
                                        navigator.goBack()
                                    }
                                },
                            )
                        }

                        AFinitySnackbarHost(
                            hostState = snackbarHostState,
                            modifier =
                                Modifier.align(Alignment.BottomCenter)
                                    .padding(
                                        bottom = max(globalPlayerOffset, navBarBottom) + 8.dp,
                                    ),
                        )

                        if (!isTelevision) {
                            MiniPlayerSlot(
                                sheet = playerSheet,
                                modifier =
                                    Modifier.align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .onSizeChanged { size ->
                                            if (playerSheet.miniHeight > 0) {
                                                miniPlayerCardHeight =
                                                    with(density) { size.height.toDp() }
                                            }
                                        },
                            )
                        }
                    }
                }
            }
        }

        if (isTelevision) {
            TvNavigationFrame(
                destinations = navigationDestinations,
                selectedKey = navigationState.topLevelRoute,
                accountKey = lastAccountKey,
                navigator = navigator,
                content = screens,
            )
            TvHomeButtonDialogs()
        } else {
            BehindPlayerSheet(sheet = playerSheet) {
                AppNavigationFrame(
                    destinations = navigationDestinations,
                    selectedKey = navigationState.topLevelRoute,
                    layoutType =
                        when {
                            authState !is AuthenticationState.Authenticated ->
                                NavigationSuiteType.None
                            isPreAuth -> NavigationSuiteType.None
                            appLoadingState.isLoading -> NavigationSuiteType.None
                            !shouldShowNavigation -> NavigationSuiteType.None
                            navigationDrawerEnabled -> NavigationSuiteType.None
                            useNavRail -> NavigationSuiteType.NavigationRail
                            else -> NavigationSuiteType.NavigationBar
                        },
                    onDestinationClick = { destination -> navigator.navigate(destination.key) },
                    drawerEnabled = navigationDrawerEnabled,
                    drawerState = railState,
                    drawerContent = {
                        AppNavigationDrawerContent(
                            currentKey = screenKey,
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
                                if (isOnLibraryEntry) navigator.truncateCurrent()
                                navigator.navigate(destination.key)
                            },
                            onLibraryClick = { library ->
                                coroutineScope.launch { railState.collapse() }
                                if (library.id.toString() != selectedLibraryId) {
                                    navigator.navigateFromHome(Destination.libraryKey(library))
                                }
                            },
                            onSettingsClick = {
                                coroutineScope.launch { railState.collapse() }
                                navigator.openSettings()
                            },
                            onAddAccountClick = { server ->
                                coroutineScope.launch { railState.collapse() }
                                navigator.navigate(LoginKey(serverUrl = server.address))
                            },
                            onCloseDrawer = { coroutineScope.launch { railState.collapse() } },
                        )
                    },
                    content = screens,
                )
            }
            CompositionLocalProvider(*appLocals) {
                PlayerSheet(
                    sheet = playerSheet,
                    isOpen = { navigator.currentKey?.isAudioPlayer() == true },
                    miniPlayer = { activeMiniPlayerState.takeIf { hasMiniPlayer } },
                    miniPlayerProgress = miniPlayerProgress,
                    miniPlayerActions = miniPlayerActions,
                    onClose = { navigator.goBack() },
                )
            }
            PlayerSheetSnackbar(
                sheet = playerSheet,
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        val isAuthenticating = authState !is AuthenticationState.Authenticated

        AnimatedVisibility(
            visible =
                accountSwitch == null &&
                    currentKey !is LoginKey &&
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
    AccountSwitchOverlay(
        switch = accountSwitch,
        isHomeComing = {
            val key = navigator.currentKey
            key == null || key is SplashKey || key is LoginKey || key == HomeKey
        },
        onFinished = viewModel::finishAccountSwitch,
        onFailed = { accountName ->
            val message = context.getString(R.string.tv_profile_switch_failed_fmt, accountName)
            if (isTelevision) {
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } else {
                coroutineScope.launch { snackbarHostState.showSnackbar(message) }
            }
        },
    )

    if (!isPreAuth) {
        if (accountSwitch == null) GlobalUpdateDialog(updateManager = updateManager)

        val needsLocalNetworkPermission by
            mainViewModel.needsLocalNetworkPermission.collectAsStateWithLifecycle()

        if (needsLocalNetworkPermission && accountSwitch == null) {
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
            currentKey.isSettingsDetail() &&
                navigator.visibleKeys
                    .filterIsInstance<SettingsSectionKey>()
                    .lastOrNull()
                    ?.section == SettingsPaneDestination.ServerManagement

        if (unsupportedServerVersion != null && !onEscapeRoute) {
            var showSessionSwitcher by rememberSaveable { mutableStateOf(false) }
            val sessionSwitcherSheetState = rememberAfinitySheetState()

            if (accountSwitch == null) {
                UnsupportedServerDialog(
                    version = unsupportedServerVersion,
                    onSwitchAccount = { showSessionSwitcher = true },
                    onServerSettings = {
                        navigator.openSettings(SettingsPaneDestination.ServerManagement)
                    },
                )
            }

            if (showSessionSwitcher) {
                SessionSwitcherBottomSheet(
                    onDismiss = { showSessionSwitcher = false },
                    onAddAccountClick = { server ->
                        showSessionSwitcher = false
                        navigator.navigate(LoginKey(serverUrl = server.address))
                    },
                    sheetState = sessionSwitcherSheetState,
                )
            }
        }

        val isHomeReady =
            currentKey == HomeKey &&
                accountSwitch == null &&
                authState is AuthenticationState.Authenticated &&
                !appLoadingState.isLoading

        if (isHomeReady && !needsLocalNetworkPermission && unsupportedServerVersion == null) {
            LockdownNotice(mainViewModel = mainViewModel, updateManager = updateManager)
        }
    }
}

@Composable
private fun LockdownNotice(mainViewModel: MainViewModel, updateManager: UpdateManager) {
    val isPending by mainViewModel.isLockdownNoticePending.collectAsStateWithLifecycle()
    if (!isPending) return
    val updateState by updateManager.updateState.collectAsStateWithLifecycle()
    if (updateState is UpdateState.Available || updateState is UpdateState.Downloaded) return
    LockdownNoticeDialog(onDismiss = mainViewModel::dismissLockdownNotice)
}

private class ViewModelStoreOwnerHolder(var owner: ViewModelStoreOwner? = null)

private const val FADE_MILLIS = 700
private const val TV_FADE_MILLIS = 220

internal fun navigationFade(isTelevision: Boolean): ContentTransform {
    val millis = if (isTelevision) TV_FADE_MILLIS else FADE_MILLIS
    return fadeIn(animationSpec = tween(millis)) togetherWith fadeOut(animationSpec = tween(millis))
}

private fun LifecycleOwner.isResumed(): Boolean =
    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

private fun Navigator.navigateToSearch() {
    navigate(SearchKey)
}

private fun Navigator.navigateToSettings() {
    openSettings()
}

private fun Navigator.navigateToSeries(seriesId: String) {
    navigate(ItemDetailKey(itemId = seriesId, itemType = "Series"))
}

private fun Navigator.browseHome() {
    navigate(HomeKey)
}

private fun Navigator.navigateToLiveTvProgram(programId: String) {
    navigate(LiveTvProgramKey(programId))
}

private fun Navigator.navigateToLiveTvChannel(channelId: String) {
    navigate(LiveTvChannelKey(channelId))
}

private fun Navigator.navigateToMusicPlayer() {
    navigate(MusicPlayerKey)
}

private fun Navigator.navigateToMusicAlbum(albumId: String) {
    navigate(MusicAlbumKey(albumId))
}

private fun Navigator.navigateToMusicPlaylist(playlistId: String) {
    navigate(PlaylistKey(playlistId, audioOnly = true))
}

private fun Navigator.navigateToEditMetadata(itemId: String) {
    navigate(EditMetadataKey(itemId))
}

private fun Navigator.navigateToEditImages(itemId: String) {
    navigate(EditImagesKey(itemId))
}

private fun Navigator.navigateToEditLyrics(itemId: String) {
    navigate(EditLyricsKey(itemId))
}

private fun Navigator.navigateToSeason(season: AfinitySeason) {
    openItem(
        ItemDetailKey(
            itemId = season.id.toString(),
            itemType = "Season",
            seriesId = season.seriesId.toString(),
        ),
        season,
    )
}

private fun Navigator.navigateToSeerrMedia(item: SearchResultItem) {
    navigate(
        SeerrMediaDetailKey(
            mediaType = item.mediaType,
            tmdbId = item.id,
            title = item.getDisplayTitle(),
            backdropUrl = item.getBackdropUrl(),
            posterUrl = item.getPosterUrl(),
        ),
    )
}

private fun Navigator.navigateToRequestedTitle(request: JellyseerrRequest) {
    val tmdbId = request.media.tmdbId ?: return
    val mediaType = request.getMediaType() ?: return
    navigate(
        SeerrMediaDetailKey(
            mediaType = mediaType.toApiString(),
            tmdbId = tmdbId,
            title = request.media.getDisplayTitle(),
            backdropUrl = request.media.getBackdropUrl(),
            posterUrl = request.media.getPosterUrl(),
        ),
    )
}

private fun Navigator.navigateToFilteredMedia(params: FilterParams) {
    navigate(
        FilteredMediaKey(
            filterType = params.type.name,
            filterId = params.id,
            filterName = params.name,
            filterData = params.data,
        ),
    )
}

private fun Navigator.navigateToPhoto(
    photo: AfinityPhoto,
    sortBy: SortBy = SortBy.NAME,
    descending: Boolean = false,
) {
    val parentId = photo.parentId ?: photo.albumId ?: return
    navigate(
        PhotoViewerKey(
            parentId = parentId.toString(),
            startId = photo.id.toString(),
            sortBy = sortBy.name,
            descending = descending,
        ),
    )
}

private fun Navigator.navigateToItem(item: AfinityItem) {
    if (item is AfinityPhoto) {
        navigateToPhoto(item)
        return
    }
    if (item is AfinityPhotoAlbum) {
        navigate(FolderContentKey(item.id.toString(), item.name, gallery = true))
        return
    }
    if (item is AfinityVideoPlaylist) {
        navigate(PlaylistKey(item.id.toString()))
        return
    }
    if (item is AfinityBook) {
        navigate(BookDetailKey(item.id.toString()))
        return
    }
    if (item is AfinityAudiobook) {
        val partId = item.playableParts.first().id
        navigate(AudiobookDetailKey(partId.toString()))
        return
    }
    openItem(
        ItemDetailKey(
            itemId = item.id.toString(),
            itemType =
                when (item) {
                    is AfinityShow -> "Series"
                    is AfinitySeason -> "Season"
                    else -> null
                },
            seriesId = (item as? AfinitySeason)?.seriesId?.toString(),
        ),
        item,
    )
}
