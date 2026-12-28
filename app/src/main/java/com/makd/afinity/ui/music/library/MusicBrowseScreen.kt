package com.makd.afinity.ui.music.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.makd.afinity.R
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityMusicGenre
import com.makd.afinity.data.models.music.RadioSeed
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.bottomClearance
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.music.components.AddToPlaylistDialog
import com.makd.afinity.ui.music.components.AddToPlaylistResult
import com.makd.afinity.ui.music.components.AddToPlaylistViewModel
import com.makd.afinity.ui.music.components.MusicAdminDialogs
import com.makd.afinity.ui.music.components.MusicAdminRequest
import com.makd.afinity.ui.music.components.MusicAdminViewModel
import com.makd.afinity.ui.music.components.RadioModeBottomSheet
import com.makd.afinity.ui.music.components.SortFilterHeaderActions
import com.makd.afinity.ui.music.components.musicFiltersSummary
import com.makd.afinity.ui.music.components.musicSortSummary
import com.makd.afinity.ui.music.components.rememberTrackAdminActions
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.surprise.SurpriseScope
import com.makd.afinity.ui.surprise.SurpriseType
import com.makd.afinity.ui.surprise.surpriseSheet
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun MusicBrowseScreen(
    onBackClick: () -> Unit,
    tab: LibraryFilter,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (AfinityArtist) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
    onMusicGenreClick: (genre: AfinityMusicGenre, libraryId: UUID) -> Unit,
    onOpenMusicPlayer: () -> Unit,
    onEditMetadataClick: (String) -> Unit,
    onEditImagesClick: (String) -> Unit,
    onEditLyricsClick: (String) -> Unit,
    viewModel: MusicLibraryViewModel,
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
    addToPlaylistViewModel: AddToPlaylistViewModel = hiltViewModel(),
    adminViewModel: MusicAdminViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val userProfileImageUrl by viewModel.userProfileImageUrl.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val currentTrackId by playerViewModel.currentTrackId.collectAsStateWithLifecycle()
    val isOffline by playerViewModel.isOffline.collectAsStateWithLifecycle()
    val trackSortField by viewModel.trackSortField.collectAsStateWithLifecycle()
    val trackSortDescending by viewModel.trackSortDescending.collectAsStateWithLifecycle()
    val albumSortField by viewModel.albumSortField.collectAsStateWithLifecycle()
    val albumSortDescending by viewModel.albumSortDescending.collectAsStateWithLifecycle()
    val albumFilterOptions by viewModel.albumFilterOptions.collectAsStateWithLifecycle()
    val albumLetterFilter by viewModel.albumLetterFilter.collectAsStateWithLifecycle()
    val artistLetterFilter by viewModel.artistLetterFilter.collectAsStateWithLifecycle()
    val allArtistLetterFilter by viewModel.allArtistLetterFilter.collectAsStateWithLifecycle()
    val trackFilters by viewModel.trackFilters.collectAsStateWithLifecycle()
    val albumFilters by viewModel.albumFilters.collectAsStateWithLifecycle()
    val artistFilters by viewModel.artistFilters.collectAsStateWithLifecycle()
    val allArtistFilters by viewModel.allArtistFilters.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var addToPlaylistTrackIds by remember { mutableStateOf<List<UUID>>(emptyList()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var radioSeed by remember { mutableStateOf<RadioSeed?>(null) }
    var showAlbumSortDialog by remember { mutableStateOf(false) }
    var showAlbumFilterSheet by remember { mutableStateOf(false) }
    var showArtistFilterSheet by remember { mutableStateOf(false) }
    var showAllArtistFilterSheet by remember { mutableStateOf(false) }
    var showTrackSortDialog by remember { mutableStateOf(false) }
    var showTrackFilterSheet by remember { mutableStateOf(false) }
    var adminRequest by remember { mutableStateOf<MusicAdminRequest?>(null) }
    val trackAdminActions =
        rememberTrackAdminActions(
            adminViewModel = adminViewModel,
            onEditMetadata = onEditMetadataClick,
            onEditImages = onEditImagesClick,
            onEditLyrics = onEditLyricsClick,
            onRequest = { adminRequest = it },
        )

    MusicAdminDialogs(
        request = adminRequest,
        onDismiss = { adminRequest = null },
        onMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
        viewModel = adminViewModel,
    )

    val bottomClearance = bottomClearance()
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()
    val surprise = surpriseSheet(onAlbumClick = onMusicAlbumClick)
    val lazyGenres = viewModel.genresPagingFlow.collectAsLazyPagingItems()

    val lazyTracks = viewModel.tracksPagingFlow.collectAsLazyPagingItems()
    val lazyAlbums = viewModel.albumsPagingFlow.collectAsLazyPagingItems()
    val lazyArtists = viewModel.artistsPagingFlow.collectAsLazyPagingItems()
    val lazyAllArtists = viewModel.allArtistsPagingFlow.collectAsLazyPagingItems()

    val tracksListState = rememberLazyListState()
    val albumsGridState = rememberLazyGridState()
    val artistsGridState = rememberLazyGridState()
    val allArtistsGridState = rememberLazyGridState()
    val playlistsGridState = rememberLazyGridState()
    val genresGridState = rememberLazyGridState()
    val playFocus = remember { FocusRequester() }
    val showsTracks = tab == LibraryFilter.Tracks
    val tracksBarOpacity by rememberTopBarOpacity(tracksListState)

    AfinityScreen(
        mode = if (showsTracks) AfinityScreenMode.Hero else AfinityScreenMode.Standard,
        scrollOpacity = { if (showsTracks) tracksBarOpacity else 0f },
        preferredFocus = { playFocus.takeIf { showsTracks } },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState, snackbar = { AFinitySnackbar(it) })
        },
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(tab.displayNameRes)) },
                onBackClick = onBackClick,
                backgroundOpacity = backgroundOpacity,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = userName,
                        imageUrl = userProfileImageUrl,
                    ),
                onSearchClick = onSearchClick,
            )
        },
        modifier = Modifier.nestedScroll(toolbarScroll),
    ) { innerPadding ->
        val trackTotals =
            if (tab == LibraryFilter.Tracks) {
                viewModel.trackTotals.collectAsStateWithLifecycle().value
            } else {
                TrackTotals()
            }
        val trackSortSummary = musicSortSummary(trackSortField, trackSortDescending)
        val trackCount = trackTotals.count
        val trackHeaderTitle =
            if (trackCount != null) {
                pluralStringResource(R.plurals.download_count_tracks, trackCount, trackCount)
            } else {
                trackSortSummary
            }
        val trackHeaderSubtitle =
            listOfNotNull(
                    trackTotals.runtimeTicks
                        ?.takeIf { !trackFilters.isActive }
                        ?.let { formatRuntimeTicks(it) },
                    trackSortSummary.takeIf { trackCount != null },
                    musicFiltersSummary(trackFilters),
                )
                .joinToString(" · ")
                .ifEmpty { null }

        when (tab) {
            LibraryFilter.Playlists ->
                when {
                    uiState.isLoadingPlaylists && uiState.playlists.isEmpty() ->
                        FullScreenLoading(modifier = Modifier.padding(innerPadding))
                    uiState.playlistsError && uiState.playlists.isEmpty() ->
                        FullScreenError(
                            message = stringResource(R.string.error_load_content_generic),
                            actionText = stringResource(R.string.action_retry),
                            onActionClick = viewModel::retryPlaylists,
                            modifier = Modifier.padding(innerPadding),
                        )
                    uiState.playlists.isEmpty() ->
                        FullScreenEmpty(
                            message = stringResource(R.string.music_playlists_empty),
                            modifier = Modifier.padding(innerPadding),
                        )
                    else ->
                        PlaylistsGrid(
                            gridState = playlistsGridState,
                            playlists = uiState.playlists,
                            onPlaylistClick = { playlist ->
                                onMusicPlaylistClick(playlist.id.toString())
                            },
                            modifier = Modifier.fillMaxSize().padding(innerPadding),
                        )
                }
            LibraryFilter.Albums ->
                AlbumsGrid(
                    gridState = albumsGridState,
                    albums = lazyAlbums,
                    letterFilter = albumLetterFilter,
                    onLetterSelected = viewModel::filterAlbumsByLetter,
                    onAlbumClick = { album -> onMusicAlbumClick(album.id.toString()) },
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            LibraryFilter.AlbumArtists ->
                ArtistsGrid(
                    gridState = artistsGridState,
                    artists = lazyArtists,
                    letterFilter = artistLetterFilter,
                    onLetterSelected = viewModel::filterArtistsByLetter,
                    onArtistClick = onMusicArtistClick,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            LibraryFilter.Artists ->
                ArtistsGrid(
                    gridState = allArtistsGridState,
                    artists = lazyAllArtists,
                    letterFilter = allArtistLetterFilter,
                    onLetterSelected = viewModel::filterAllArtistsByLetter,
                    onArtistClick = onMusicArtistClick,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            LibraryFilter.Tracks ->
                TracksList(
                    adminActions = trackAdminActions,
                    listState = tracksListState,
                    tracks = lazyTracks,
                    favoriteOverrides = uiState.trackFavoriteOverrides,
                    currentTrackId = currentTrackId?.toString(),
                    headerTitle = trackHeaderTitle,
                    headerSubtitle = trackHeaderSubtitle,
                    headerActions = {
                        SortFilterHeaderActions(
                            onSortClick = { showTrackSortDialog = true },
                            onFilterClick = { showTrackFilterSheet = true },
                            filterActive = trackFilters.isActive,
                        )
                    },
                    onPlayAll = {
                        scope.launch {
                            val queue = viewModel.getAllFilteredTracks()
                            if (queue.isNotEmpty()) {
                                startMusicService(context)
                                playerViewModel.playQueue(queue, 0)
                            }
                        }
                    },
                    onShuffleAll = {
                        scope.launch {
                            val queue = viewModel.getAllFilteredTracks()
                            if (queue.isNotEmpty()) {
                                startMusicService(context)
                                playerViewModel.playQueue(queue, 0, shuffle = true)
                            }
                        }
                    },
                    onTrackClick = { track, queue, index ->
                        startMusicService(context)
                        playerViewModel.playQueue(queue, index)
                        onOpenMusicPlayer()
                    },
                    onInstantMix =
                        if (isOffline) null
                        else
                            ({ track ->
                                startMusicService(context)
                                playerViewModel.playInstantMix(track.id)
                                onOpenMusicPlayer()
                            }),
                    onStartRadio = { track ->
                        if (!isOffline) {
                            radioSeed =
                                RadioSeed(
                                    trackId = track.id,
                                    albumId = track.albumId,
                                    sourceTracks = listOf(track),
                                )
                        }
                    },
                    onAddNext = { track -> playerViewModel.addNext(listOf(track)) },
                    onAddLast = { track -> playerViewModel.addLast(listOf(track)) },
                    onFavorite = { track, isFavorite ->
                        viewModel.toggleTrackFavorite(track, isFavorite)
                    },
                    onAddToPlaylist =
                        if (isOffline) null
                        else
                            ({ track ->
                                addToPlaylistTrackIds = listOf(track.id)
                                addToPlaylistViewModel.reset()
                                showAddToPlaylist = true
                            }),
                    onDownload =
                        if (isDownloadAllowedByServer)
                            ({ track -> viewModel.downloadTrack(track.id) })
                        else null,
                    onDownloadTo =
                        if (isDownloadAllowedByServer) {
                            { track, volumeId -> viewModel.downloadTrack(track.id, volumeId) }
                        } else null,
                    onCancelDownload = { track -> viewModel.cancelTrackDownload(track.id) },
                    isDownloadEnabled = canDownloadOnNetwork,
                    trackDownloadInfos =
                        viewModel.trackDownloadInfos.collectAsStateWithLifecycle().value,
                    wallCoverUrls =
                        if (isOffline) emptyList()
                        else viewModel.wallCoverUrls.collectAsStateWithLifecycle().value,
                    playFocusRequester = playFocus,
                    modifier = Modifier.fillMaxSize(),
                )
            LibraryFilter.Genres ->
                GenresGrid(
                    gridState = genresGridState,
                    genres = lazyGenres,
                    onGenreClick = { genre -> onMusicGenreClick(genre, viewModel.libraryId) },
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            LibraryFilter.Home -> Unit
        }

        val toolbarModifier =
            Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp + bottomClearance)
        when (tab) {
            LibraryFilter.Albums ->
                FilterSortToolbar(
                    modifier = toolbarModifier,
                    onFilterClick = { showAlbumFilterSheet = true },
                    filterActive = albumFilters.isActive,
                    onSortClick = { showAlbumSortDialog = true },
                    scrollBehavior = toolbarScroll,
                    onSurpriseClick =
                        if (surprise.isAvailable) {
                            {
                                surprise.open(
                                    SurpriseScope.JellyfinLibrary(
                                        id = viewModel.libraryId,
                                        name = viewModel.libraryName,
                                        types = setOf(SurpriseType.ALBUM),
                                    ),
                                )
                            }
                        } else {
                            null
                        },
                )
            LibraryFilter.AlbumArtists ->
                FilterSortToolbar(
                    modifier = toolbarModifier,
                    onFilterClick = { showArtistFilterSheet = true },
                    filterActive = artistFilters.isActive,
                    scrollBehavior = toolbarScroll,
                )
            LibraryFilter.Artists ->
                FilterSortToolbar(
                    modifier = toolbarModifier,
                    onFilterClick = { showAllArtistFilterSheet = true },
                    filterActive = allArtistFilters.isActive,
                    scrollBehavior = toolbarScroll,
                )
            else -> Unit
        }
    }

    if (showAlbumSortDialog) {
        MusicSortDialog(
            fields = ALBUM_SORT_FIELDS,
            currentField = albumSortField,
            currentDescending = albumSortDescending,
            onDismiss = { showAlbumSortDialog = false },
            onSortSelected = { field, descending -> viewModel.setAlbumSort(field, descending) },
        )
    }

    if (showAlbumFilterSheet) {
        MusicFilterBottomSheet(
            filters = albumFilters,
            options = albumFilterOptions,
            onApply = { viewModel.setAlbumFilters(it) },
            onDismiss = { showAlbumFilterSheet = false },
        )
    }

    if (showArtistFilterSheet) {
        MusicFilterBottomSheet(
            filters = artistFilters,
            options = albumFilterOptions,
            onApply = { viewModel.setArtistFilters(it) },
            onDismiss = { showArtistFilterSheet = false },
        )
    }

    if (showAllArtistFilterSheet) {
        MusicFilterBottomSheet(
            filters = allArtistFilters,
            options = albumFilterOptions,
            onApply = { viewModel.setAllArtistFilters(it) },
            onDismiss = { showAllArtistFilterSheet = false },
        )
    }

    if (showTrackSortDialog) {
        MusicSortDialog(
            fields = TRACK_SORT_FIELDS,
            currentField = trackSortField,
            currentDescending = trackSortDescending,
            onDismiss = { showTrackSortDialog = false },
            onSortSelected = { field, descending -> viewModel.setTrackSort(field, descending) },
        )
    }

    if (showTrackFilterSheet) {
        MusicFilterBottomSheet(
            filters = trackFilters,
            options = albumFilterOptions,
            onApply = { viewModel.setTrackFilters(it) },
            onDismiss = { showTrackFilterSheet = false },
        )
    }

    radioSeed?.let { seed ->
        RadioModeBottomSheet(
            seed = seed,
            onDismiss = { radioSeed = null },
            onSelectMode = { s, mode ->
                startMusicService(context)
                playerViewModel.startRadio(s, mode)
                radioSeed = null
            },
        )
    }

    if (showAddToPlaylist) {
        val addedToPlaylistFmt = stringResource(R.string.music_snackbar_added_to_playlist_fmt)
        val createdPlaylistFmt = stringResource(R.string.music_snackbar_created_playlist_fmt)
        AddToPlaylistDialog(
            trackIds = addToPlaylistTrackIds,
            viewModel = addToPlaylistViewModel,
            onDismiss = { showAddToPlaylist = false },
            onResult = { result ->
                showAddToPlaylist = false
                val message =
                    when (result) {
                        is AddToPlaylistResult.Added ->
                            addedToPlaylistFmt.format(result.playlistName)
                        is AddToPlaylistResult.Created ->
                            createdPlaylistFmt.format(result.playlistName)
                        is AddToPlaylistResult.Error -> result.message
                    }
                scope.launch { snackbarHostState.showSnackbar(message) }
            },
        )
    }
}
