package com.makd.afinity.ui.music.library

import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.makd.afinity.R
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityMusicGenre
import com.makd.afinity.data.models.music.AfinityPlaylist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.MadeForYouMixKind
import com.makd.afinity.data.models.music.MadeForYouSlot
import com.makd.afinity.player.AudioService
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AlphabetScroller
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.DetailActionRow
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.GridCardArtworkFallbackWidth
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.LibraryShortcutCard
import com.makd.afinity.ui.components.LibraryShortcutsRow
import com.makd.afinity.ui.components.PortraitDetailLayout
import com.makd.afinity.ui.components.PortraitHero
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.components.carouselItemClick
import com.makd.afinity.ui.components.focalAlpha
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberGridCellWidth
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.home.components.ArtistAlbumsCarousel
import com.makd.afinity.ui.home.components.HomeSectionHeader
import com.makd.afinity.ui.home.components.LatestAlbumsSection
import com.makd.afinity.ui.home.components.MostPlayedAlbumsSection
import com.makd.afinity.ui.home.components.MusicAlbumRowSection
import com.makd.afinity.ui.home.components.MusicGenreHomeSection
import com.makd.afinity.ui.music.components.COVER_WALL_MAX_COVERS
import com.makd.afinity.ui.music.components.CoverBoardBackdrop
import com.makd.afinity.ui.music.components.CoverWallBackdrop
import com.makd.afinity.ui.music.components.MusicAlbumCard
import com.makd.afinity.ui.music.components.MusicArtistCard
import com.makd.afinity.ui.music.components.MusicGenreCard
import com.makd.afinity.ui.music.components.MusicTrackRow
import com.makd.afinity.ui.music.components.TrackAdminActions
import com.makd.afinity.ui.music.components.TracksHeaderTitle
import com.makd.afinity.ui.music.components.musicArtistRowHeight
import com.makd.afinity.ui.music.components.rememberCoverWallState
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.horizontalBleed
import com.makd.afinity.ui.utils.shimmerEffect
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.UUID

enum class LibraryFilter(@StringRes val displayNameRes: Int) {
    Home(R.string.music_tab_home),
    Playlists(R.string.music_tab_playlists),
    AlbumArtists(R.string.music_tab_album_artists),
    Artists(R.string.music_tab_artists),
    Albums(R.string.music_tab_albums),
    Tracks(R.string.music_tab_tracks),
    Genres(R.string.music_tab_genres),
}

@Composable
fun MusicLibraryScreen(
    onBackClick: () -> Unit,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (AfinityArtist) -> Unit,
    onBrowseClick: (libraryId: String, libraryName: String, tab: String) -> Unit,
    onOpenMusicPlayer: () -> Unit,
    viewModel: MusicLibraryViewModel,
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
    onMenuClick: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val userProfileImageUrl by viewModel.userProfileImageUrl.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val homeListState = rememberLazyListState()
    val madeForYouFocus = remember { FocusRequester() }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(viewModel.libraryName) },
                backgroundOpacity = backgroundOpacity,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = userName,
                        imageUrl = userProfileImageUrl,
                    ),
                onSearchClick = onSearchClick,
                onMenuClick = onMenuClick,
                onBackClick = onBackClick,
            )
        },
        preferredFocus = {
            madeForYouFocus.takeIf {
                homeListState.firstVisibleItemIndex <= 1 &&
                    (uiState.isLoadingHome || uiState.madeForYouSlots.isNotEmpty())
            }
        },
    ) { innerPadding ->
        MusicHomeContent(
            uiState = uiState,
            listState = homeListState,
            madeForYouFocus = madeForYouFocus,
            onTrackClick = { track ->
                startMusicService(context)
                playerViewModel.playQueue(
                    uiState.recentlyPlayedTracks,
                    uiState.recentlyPlayedTracks
                        .indexOfFirst { it.id == track.id }
                        .coerceAtLeast(0),
                )
                onOpenMusicPlayer()
            },
            onTrackClickWithQueue = { track, queue ->
                startMusicService(context)
                playerViewModel.playQueue(
                    queue,
                    queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0),
                )
                onOpenMusicPlayer()
            },
            onQueuePlay = { tracks ->
                startMusicService(context)
                playerViewModel.playQueue(tracks, 0)
            },
            onInstantMixByTrack = { track ->
                startMusicService(context)
                playerViewModel.playInstantMix(track.id)
                onOpenMusicPlayer()
            },
            onAlbumClick = { album -> onMusicAlbumClick(album.id.toString()) },
            onArtistClick = onMusicArtistClick,
            onBrowse = { filter ->
                onBrowseClick(viewModel.libraryId.toString(), viewModel.libraryName, filter.name)
            },
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        )
    }
}

@Composable
internal fun TracksList(
    modifier: Modifier = Modifier,
    listState: LazyListState,
    tracks: LazyPagingItems<AfinityTrack>,
    favoriteOverrides: Map<UUID, Boolean>,
    currentTrackId: String?,
    headerTitle: String,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onTrackClick: (AfinityTrack, List<AfinityTrack>, Int) -> Unit,
    onInstantMix: ((AfinityTrack) -> Unit)?,
    onStartRadio: ((AfinityTrack) -> Unit)?,
    onAddNext: (AfinityTrack) -> Unit,
    onAddLast: (AfinityTrack) -> Unit,
    onFavorite: ((AfinityTrack, Boolean) -> Unit)?,
    onAddToPlaylist: ((AfinityTrack) -> Unit)?,
    onDownload: ((AfinityTrack) -> Unit)? = null,
    onDownloadTo: ((AfinityTrack, String?) -> Unit)? = null,
    onCancelDownload: ((AfinityTrack) -> Unit)? = null,
    isDownloadEnabled: Boolean = true,
    trackDownloadInfos: Map<UUID, DownloadInfo> = emptyMap(),
    headerSubtitle: String? = null,
    headerActions: @Composable RowScope.() -> Unit = {},
    adminActions: TrackAdminActions? = null,
    wallCoverUrls: List<String>? = emptyList(),
    playFocusRequester: FocusRequester? = null,
) {
    val isInitialLoading = tracks.loadState.refresh is LoadState.Loading && tracks.itemCount == 0
    if (isInitialLoading) {
        FullScreenLoading()
        return
    }
    if (tracks.loadState.refresh is LoadState.Error && tracks.itemCount == 0) {
        FullScreenError(
            message = stringResource(R.string.error_load_content_generic),
            actionText = stringResource(R.string.action_retry),
            onActionClick = { tracks.retry() },
            modifier = modifier,
        )
        return
    }

    val isLandscape = isLandscapeWindow()
    val coverUrls =
        remember(wallCoverUrls, tracks.itemCount > 0) {
            when {
                wallCoverUrls == null -> emptyList()
                wallCoverUrls.isNotEmpty() -> wallCoverUrls
                else ->
                    tracks.itemSnapshotList.items
                        .asSequence()
                        .distinctBy { it.albumId ?: it.id }
                        .mapNotNull { it.images.primary?.toString() }
                        .distinct()
                        .take(COVER_WALL_MAX_COVERS)
                        .toList()
            }
        }
    val wallState = rememberCoverWallState(coverUrls)
    val actionRow: @Composable () -> Unit = {
        DetailActionRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            playbackEnabled = tracks.itemCount > 0,
            playFocusRequester = playFocusRequester,
            onShuffle = onShuffleAll,
            onPlay = onPlayAll,
            leadingActions = headerActions,
        )
    }

    val trackItems: LazyListScope.() -> Unit = {
        if (isLandscape) {
            item(key = "actions") {
                Box(modifier = Modifier.padding(horizontal = DetailGutter)) { actionRow() }
            }
        }
        items(count = tracks.itemCount, key = tracks.itemKey { it.id }) { index ->
            val track = tracks[index] ?: return@items
            val effectiveFavorite = favoriteOverrides[track.id] ?: track.favorite
            val displayTrack =
                if (effectiveFavorite != track.favorite) track.copy(favorite = effectiveFavorite)
                else track
            MusicTrackRow(
                track = displayTrack,
                isPlaying = track.id.toString() == currentTrackId,
                showAlbumArt = true,
                onClick = {
                    val queue = tracks.itemSnapshotList.items
                    val queueIndex = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    onTrackClick(track, queue, queueIndex)
                },
                onInstantMix = onInstantMix?.let { mix -> { mix(track) } },
                onStartRadio = onStartRadio?.let { radio -> { radio(track) } },
                onAddNext = { onAddNext(track) },
                onAddLast = { onAddLast(track) },
                onFavorite = onFavorite?.let { fav -> { fav(track, effectiveFavorite) } },
                onAddToPlaylist = onAddToPlaylist?.let { atp -> { atp(track) } },
                onDownload = onDownload?.let { dl -> { dl(track) } },
                onDownloadTo = onDownloadTo?.let { dl -> { volumeId -> dl(track, volumeId) } },
                onCancelDownload = onCancelDownload?.let { c -> { c(track) } },
                isDownloadEnabled = isDownloadEnabled,
                downloadInfo = trackDownloadInfos[track.id],
                adminActions = adminActions,
            )
        }
    }

    if (isLandscape) {
        LandscapeDetailLayout(
            backdropStyle = BackdropStyle.BlurredCover,
            backdrop = emptyList(),
            listState = listState,
            arrangement = LandscapeDetailArrangement.Split,
            items = trackItems,
            modifier = modifier,
            paneVerticalArrangement = Arrangement.Bottom,
            customBackdrop = { CoverWallBackdrop(state = wallState) },
        ) {
            TracksHeaderTitle(
                title = headerTitle,
                subtitle = headerSubtitle,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    } else {
        PortraitDetailLayout(
            hero =
                PortraitHero.Cover(
                    backdrop = emptyList(),
                    customBackdrop = {
                        CoverBoardBackdrop(
                            state = wallState,
                            backdrop = backdropChainOf(coverUrls.firstOrNull()),
                        )
                    },
                ),
            listState = listState,
            header = {
                Spacer(
                    modifier = Modifier.height((windowWidthDp() * 0.27f).coerceIn(110.dp, 220.dp)),
                )
                TracksHeaderTitle(title = headerTitle, subtitle = headerSubtitle)
                actionRow()
            },
            modifier = modifier,
            items = trackItems,
        )
    }
}

@Composable
internal fun AlbumsGrid(
    gridState: LazyGridState,
    albums: LazyPagingItems<AfinityAlbum>,
    letterFilter: String?,
    onLetterSelected: (String) -> Unit,
    onAlbumClick: (AfinityAlbum) -> Unit,
    modifier: Modifier = Modifier,
) {
    LetterFilteredGrid(
        gridState = gridState,
        items = albums,
        letterFilter = letterFilter,
        onLetterSelected = onLetterSelected,
        modifier = modifier,
    ) {
        val playerClearance = playerClearance()
        val cellWidth = rememberGridCellWidth()
        val tvFocus = rememberTvGridFocus(gridState)
        LazyVerticalGrid(
            columns = cellWidth.track(CardDimensions.gridCells()),
            state = gridState,
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 16.dp + playerClearance,
                ),
            horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
            verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
            modifier = Modifier.fillMaxSize().tvGridFocus(tvFocus),
        ) {
            items(count = albums.itemCount, key = albums.itemKey { it.id }) { index ->
                val album = albums[index] ?: return@items
                TvGridCard(tvFocus, index) {
                    MusicAlbumCard(
                        album = album,
                        onClick = { onAlbumClick(album) },
                        artworkWidth = cellWidth.orElse(GridCardArtworkFallbackWidth),
                        coverPlace = "music_albums",
                    )
                }
            }
        }
    }
}

@Composable
private fun <T : Any> LetterFilteredGrid(
    gridState: LazyGridState,
    items: LazyPagingItems<T>,
    letterFilter: String?,
    onLetterSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    grid: @Composable () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().loadingFade()) {
        LetterFilteredGridContent(
            gridState = gridState,
            items = items,
            letterFilter = letterFilter,
            onLetterSelected = onLetterSelected,
            modifier = modifier,
            grid = grid,
        )
    }
}

@Composable
private fun <T : Any> LetterFilteredGridContent(
    gridState: LazyGridState,
    items: LazyPagingItems<T>,
    letterFilter: String?,
    onLetterSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    grid: @Composable () -> Unit,
) {
    val isTelevision = LocalIsTelevision.current
    val refreshState = items.loadState.refresh
    val isEmpty = items.itemCount == 0
    val isLoading = isEmpty && refreshState is LoadState.Loading
    var hasUsedLetters by remember { mutableStateOf(false) }
    if (isLoading && !(isTelevision && hasUsedLetters)) {
        FullScreenLoading()
        return
    }

    var previousLetterFilter by rememberSaveable { mutableStateOf(letterFilter) }
    LaunchedEffect(letterFilter) {
        if (letterFilter != previousLetterFilter) {
            gridState.scrollToItem(0)
            previousLetterFilter = letterFilter
        }
    }

    Row(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight().loadingFade()) {
            when {
                isLoading -> FullScreenLoading()
                isEmpty && refreshState is LoadState.Error ->
                    FullScreenError(
                        message = stringResource(R.string.error_load_content_generic),
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = { items.retry() },
                    )
                isEmpty && letterFilter != null && refreshState is LoadState.NotLoading ->
                    FullScreenEmpty(
                        title = stringResource(R.string.library_empty_title),
                        message = stringResource(R.string.library_empty_letter_fmt, letterFilter),
                        actionText = stringResource(R.string.action_show_all),
                        onActionClick = { onLetterSelected(letterFilter) },
                    )
                else -> grid()
            }
        }
        Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
            AlphabetScroller(
                selectedLetter = letterFilter,
                onLetterSelected = {
                    hasUsedLetters = true
                    onLetterSelected(it)
                },
            )
        }
    }
}

@Composable
internal fun ArtistsGrid(
    gridState: LazyGridState,
    artists: LazyPagingItems<AfinityArtist>,
    letterFilter: String?,
    onLetterSelected: (String) -> Unit,
    onArtistClick: (AfinityArtist) -> Unit,
    modifier: Modifier = Modifier,
) {
    LetterFilteredGrid(
        gridState = gridState,
        items = artists,
        letterFilter = letterFilter,
        onLetterSelected = onLetterSelected,
        modifier = modifier,
    ) {
        val playerClearance = playerClearance()
        val tvFocus = rememberTvGridFocus(gridState)
        LazyVerticalGrid(
            columns = CardDimensions.gridCells(),
            state = gridState,
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 16.dp + playerClearance,
                ),
            horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
            verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
            modifier = Modifier.fillMaxSize().tvGridFocus(tvFocus),
        ) {
            items(count = artists.itemCount, key = artists.itemKey { it.id }) { index ->
                val artist = artists[index] ?: return@items
                TvGridCard(tvFocus, index) {
                    MusicArtistCard(
                        name = artist.name,
                        imageUrl = artist.images.primary?.toString(),
                        blurHash = artist.images.primaryImageBlurHash,
                        onClick = { onArtistClick(artist) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlaylistsGrid(
    gridState: LazyGridState,
    playlists: List<AfinityPlaylist>,
    onPlaylistClick: (AfinityPlaylist) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerClearance = playerClearance()
    val cellWidth = rememberGridCellWidth()
    val tvFocus = rememberTvGridFocus(gridState)
    LazyVerticalGrid(
        columns = cellWidth.track(CardDimensions.gridCells()),
        state = gridState,
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 16.dp + playerClearance,
            ),
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
        modifier = modifier.fillMaxSize().tvGridFocus(tvFocus),
    ) {
        itemsIndexed(playlists, key = { _, playlist -> playlist.id }) { index, playlist ->
            TvGridCard(tvFocus, index) {
                MusicAlbumCard(
                    album =
                        AfinityAlbum(
                            id = playlist.id,
                            name = playlist.name,
                            artistId = null,
                            artist = null,
                            artists = emptyList(),
                            productionYear = null,
                            songCount = playlist.songCount,
                            runtimeTicks = playlist.runtimeTicks,
                            genres = emptyList(),
                            overview = playlist.overview,
                            favorite = playlist.favorite,
                            played = false,
                            playCount = null,
                            images = playlist.images,
                        ),
                    onClick = { onPlaylistClick(playlist) },
                    artworkWidth = cellWidth.orElse(GridCardArtworkFallbackWidth),
                )
            }
        }
    }
}

@Composable
internal fun GenresGrid(
    gridState: LazyGridState,
    genres: LazyPagingItems<AfinityMusicGenre>,
    onGenreClick: (AfinityMusicGenre) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isInitialLoading = genres.loadState.refresh is LoadState.Loading && genres.itemCount == 0
    if (isInitialLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            FullScreenLoading()
        }
        return
    }
    if (genres.loadState.refresh is LoadState.Error && genres.itemCount == 0) {
        FullScreenError(
            message = stringResource(R.string.error_load_content_generic),
            actionText = stringResource(R.string.action_retry),
            onActionClick = { genres.retry() },
            modifier = modifier,
        )
        return
    }
    val playerClearance = playerClearance()
    val tvFocus = rememberTvGridFocus(gridState)
    LazyVerticalGrid(
        columns = CardDimensions.gridCells(),
        state = gridState,
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 16.dp + playerClearance,
            ),
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
        modifier = modifier.fillMaxSize().tvGridFocus(tvFocus),
    ) {
        items(count = genres.itemCount, key = genres.itemKey { it.id }) { index ->
            val genre = genres[index] ?: return@items
            TvGridCard(tvFocus, index) {
                MusicGenreCard(
                    genre = genre,
                    index = index,
                    onClick = { onGenreClick(genre) },
                )
            }
        }
    }
}

@Composable
private fun MusicHomeContent(
    uiState: MusicLibraryUiState,
    listState: LazyListState,
    madeForYouFocus: FocusRequester,
    onTrackClick: (AfinityTrack) -> Unit,
    onTrackClickWithQueue:
        (
            track: AfinityTrack,
            queue: List<AfinityTrack>,
        ) -> Unit,
    onQueuePlay: (List<AfinityTrack>) -> Unit,
    onInstantMixByTrack: (AfinityTrack) -> Unit,
    onAlbumClick: (AfinityAlbum) -> Unit,
    onArtistClick: (AfinityArtist) -> Unit,
    onBrowse: (LibraryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEmpty =
        uiState.madeForYouSlots.isEmpty() &&
            uiState.recentlyPlayedTracks.isEmpty() &&
            uiState.recentlyPlayedAlbums.isEmpty() &&
            uiState.latestAlbums.isEmpty() &&
            uiState.mostPlayedAlbums.isEmpty() &&
            uiState.randomAlbums.isEmpty()
    if (uiState.isLoadingHome && isEmpty) {
        FullScreenLoading()
        return
    }

    val allRows = remember {
        buildList {
            add(HomeRow.MostPlayed)
            add(HomeRow.Favorites)
            add(HomeRow.FavoriteArtists)
            add(HomeRow.TopArtists)
            add(HomeRow.RandomSongs)
            add(HomeRow.Playlists)
            add(HomeRow.TopRated)
            add(HomeRow.ArtistsToExplore)
            add(HomeRow.Decades)
            repeat(5) { add(HomeRow.MoreFromArtist(it)) }
            repeat(3) { add(HomeRow.TopTracks(it)) }
            repeat(5) { add(HomeRow.Genre(it)) }
            repeat(3) { add(HomeRow.NewGenreRelease(it)) }
            repeat(2) { add(HomeRow.SongsByGenre(it)) }
            repeat(3) { add(HomeRow.Radio(it)) }
        }
    }

    val shuffledRows =
        uiState.homeRowOrder
            .mapNotNull { allRows.getOrNull(it) }
            .filterNot { row ->
                row is HomeRow.Playlists ||
                    row is HomeRow.MostPlayed ||
                    row is HomeRow.Favorites ||
                    row is HomeRow.RandomSongs ||
                    row is HomeRow.Radio ||
                    row is HomeRow.SongsByGenre
            }
            .filter { row ->
                when (row) {
                    HomeRow.FavoriteArtists -> uiState.favoriteArtists.isNotEmpty()
                    HomeRow.TopArtists -> uiState.topArtists.isNotEmpty()
                    HomeRow.TopRated -> uiState.topRatedAlbums.isNotEmpty()
                    HomeRow.ArtistsToExplore -> uiState.randomArtists.isNotEmpty()
                    HomeRow.Decades -> uiState.albumsByDecade != null
                    is HomeRow.MoreFromArtist -> uiState.moreFromArtistSections.size > row.index
                    is HomeRow.TopTracks -> uiState.topTracksSections.size > row.index
                    is HomeRow.Genre -> uiState.musicGenreSections.size > row.index
                    is HomeRow.NewGenreRelease -> uiState.newGenreReleases.size > row.index
                    else -> false
                }
            }

    val playerClearance = playerClearance()
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp + playerClearance),
    ) {
        item(key = "top_spacer") { Spacer(Modifier.height(16.dp)) }

        if (uiState.madeForYouSlots.isNotEmpty()) {
            item(key = "made_for_you_carousel") {
                MadeForYouCarousel(
                    title = stringResource(R.string.music_section_made_for_you),
                    slots = uiState.madeForYouSlots,
                    focusRequester = madeForYouFocus,
                    onPlayMix = onQueuePlay,
                    onAlbumClick = onAlbumClick,
                    modifier = Modifier.padding(bottom = CardDimensions.RowSectionGap),
                )
            }
        }

        item(key = "library_shortcuts") {
            LibraryShortcutsRow(
                onBrowse = onBrowse,
                modifier = Modifier.padding(bottom = CardDimensions.RowSectionGap),
            )
        }

        if (uiState.recentlyPlayedTracks.isNotEmpty()) {
            item(key = "recently_played_tracks") {
                CompactTrackGridSection(
                    title = stringResource(R.string.music_section_jump_back_in),
                    tracks = uiState.recentlyPlayedTracks,
                    onTrackClick = { track ->
                        onTrackClickWithQueue(track, uiState.recentlyPlayedTracks)
                    },
                    modifier = Modifier.padding(bottom = CardDimensions.RowSectionGap),
                )
            }
        }

        if (uiState.recentlyPlayedAlbums.isNotEmpty()) {
            item(key = "recently_played") {
                MusicAlbumRowSection(
                    title = stringResource(R.string.music_section_recently_played_albums),
                    albums = uiState.recentlyPlayedAlbums,
                    onAlbumClick = onAlbumClick,
                    coverPlace = "music/recently_played",
                    modifier = Modifier.padding(bottom = CardDimensions.RowSectionGap),
                )
            }
        }

        if (uiState.latestAlbums.isNotEmpty()) {
            item(key = "latest_albums") {
                MusicAlbumRowSection(
                    title = stringResource(R.string.music_section_recently_added),
                    albums = uiState.latestAlbums,
                    onAlbumClick = onAlbumClick,
                    coverPlace = "music/recently_added",
                    modifier = Modifier.padding(bottom = CardDimensions.RowSectionGap),
                )
            }
        }

        if (uiState.mostPlayedAlbums.isNotEmpty()) {
            item(key = "pinned_most_played") {
                MostPlayedAlbumsSection(
                    albums = uiState.mostPlayedAlbums,
                    onAlbumClick = onAlbumClick,
                    modifier = Modifier.padding(bottom = CardDimensions.RowSectionGap),
                )
            }
        }

        if (uiState.favoriteAlbums.isNotEmpty()) {
            item(key = "pinned_favorites") {
                MusicAlbumRowSection(
                    title = stringResource(R.string.favorites_title),
                    albums = uiState.favoriteAlbums,
                    onAlbumClick = onAlbumClick,
                    coverPlace = "music/favorites",
                    modifier = Modifier.padding(bottom = CardDimensions.RowSectionGap),
                )
            }
        }

        items(shuffledRows, key = { it.key() }) { row ->
            val m = Modifier.padding(bottom = CardDimensions.RowSectionGap)
            when (row) {
                HomeRow.FavoriteArtists ->
                    MusicArtistsRow(
                        title = stringResource(R.string.music_section_favorite_artists),
                        artists = uiState.favoriteArtists,
                        onArtistClick = onArtistClick,
                        modifier = m,
                    )
                HomeRow.TopArtists ->
                    MusicArtistsRow(
                        title = stringResource(R.string.music_section_top_artists),
                        artists = uiState.topArtists,
                        onArtistClick = onArtistClick,
                        modifier = m,
                    )
                HomeRow.TopRated ->
                    LatestAlbumsSection(
                        title = stringResource(R.string.music_section_top_rated),
                        albums = uiState.topRatedAlbums,
                        onAlbumClick = onAlbumClick,
                        modifier = m,
                    )
                HomeRow.ArtistsToExplore ->
                    MusicArtistsRow(
                        title = stringResource(R.string.music_section_artists_to_explore),
                        artists = uiState.randomArtists,
                        onArtistClick = onArtistClick,
                        modifier = m,
                    )
                HomeRow.Decades ->
                    uiState.albumsByDecade?.let { (decade, albums) ->
                        LatestAlbumsSection(
                            title = stringResource(R.string.music_row_from_decade_fmt, decade),
                            albums = albums,
                            onAlbumClick = onAlbumClick,
                            modifier = m,
                        )
                    }
                is HomeRow.MoreFromArtist ->
                    uiState.moreFromArtistSections.getOrNull(row.index)?.let { (artist, albums) ->
                        ArtistAlbumsCarousel(
                            artist = artist,
                            albums = albums,
                            onAlbumClick = onAlbumClick,
                            modifier = m,
                        )
                    }
                is HomeRow.TopTracks ->
                    uiState.topTracksSections.getOrNull(row.index)?.let { (artistName, tracks) ->
                        CompactTrackGridSection(
                            title =
                                stringResource(
                                    R.string.music_row_top_tracks_artist_fmt,
                                    artistName,
                                ),
                            tracks = tracks,
                            onTrackClick = { track -> onTrackClickWithQueue(track, tracks) },
                            modifier = m,
                        )
                    }
                is HomeRow.Genre ->
                    uiState.musicGenreSections.getOrNull(row.index)?.let { (genre, albums) ->
                        MusicGenreHomeSection(
                            name = genre,
                            albums = albums,
                            onAlbumClick = onAlbumClick,
                            modifier = m,
                        )
                    }
                is HomeRow.NewGenreRelease ->
                    uiState.newGenreReleases.getOrNull(row.index)?.let { (genre, albums) ->
                        MusicAlbumRowSection(
                            title =
                                stringResource(
                                    R.string.music_row_new_genre_releases_fmt,
                                    genre,
                                ),
                            albums = albums,
                            onAlbumClick = onAlbumClick,
                            coverPlace = "music/new_in_genre/${row.index}",
                            modifier = m,
                        )
                    }
                else -> Unit
            }
        }
    }
}

private sealed class HomeRow {
    data object MostPlayed : HomeRow()

    data object Favorites : HomeRow()

    data object FavoriteArtists : HomeRow()

    data object TopArtists : HomeRow()

    data object RandomSongs : HomeRow()

    data object Playlists : HomeRow()

    data object TopRated : HomeRow()

    data object ArtistsToExplore : HomeRow()

    data object Decades : HomeRow()

    data class MoreFromArtist(val index: Int) : HomeRow()

    data class TopTracks(val index: Int) : HomeRow()

    data class Genre(val index: Int) : HomeRow()

    data class NewGenreRelease(val index: Int) : HomeRow()

    data class SongsByGenre(val index: Int) : HomeRow()

    data class Radio(val index: Int) : HomeRow()

    fun key(): String =
        when (this) {
            is MostPlayed -> "most_played"
            is Favorites -> "favorites"
            is FavoriteArtists -> "favorite_artists"
            is TopArtists -> "top_artists"
            is RandomSongs -> "random_songs"
            is Playlists -> "home_playlists"
            is TopRated -> "top_rated"
            is ArtistsToExplore -> "random_artists"
            is Decades -> "decades"
            is MoreFromArtist -> "more_from_$index"
            is TopTracks -> "top_tracks_$index"
            is Genre -> "genre_$index"
            is NewGenreRelease -> "new_genre_$index"
            is SongsByGenre -> "songs_genre_$index"
            is Radio -> "radio_$index"
        }
}

private data class LibraryShortcut(
    val filter: LibraryFilter,
    @StringRes val labelRes: Int,
    val iconRes: Int,
    val gradientStart: Color,
    val gradientEnd: Color,
)

@Composable
private fun LibraryShortcutsRow(
    onBrowse: (LibraryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardWidth = CardDimensions.landscapeCardWidth

    val shortcuts = remember {
        listOf(
            LibraryShortcut(
                filter = LibraryFilter.Playlists,
                labelRes = R.string.music_nav_playlists,
                iconRes = R.drawable.ic_music_playlist,
                gradientStart = Color(0xFFB1AADA),
                gradientEnd = Color(0xFF5A5482),
            ),
            LibraryShortcut(
                filter = LibraryFilter.AlbumArtists,
                labelRes = R.string.music_nav_album_artists,
                iconRes = R.drawable.ic_microphone,
                gradientStart = Color(0xFFE2AE95),
                gradientEnd = Color(0xFF965243),
            ),
            LibraryShortcut(
                filter = LibraryFilter.Artists,
                labelRes = R.string.music_nav_artists,
                iconRes = R.drawable.ic_microphone,
                gradientStart = Color(0xFFD9B8A2),
                gradientEnd = Color(0xFF7E5A4E),
            ),
            LibraryShortcut(
                filter = LibraryFilter.Albums,
                labelRes = R.string.music_nav_albums,
                iconRes = R.drawable.ic_vinyl,
                gradientStart = Color(0xFFA4C4D6),
                gradientEnd = Color(0xFF50787A),
            ),
            LibraryShortcut(
                filter = LibraryFilter.Tracks,
                labelRes = R.string.music_nav_tracks,
                iconRes = R.drawable.ic_file_music,
                gradientStart = Color(0xFFAED1AE),
                gradientEnd = Color(0xFF4F7E70),
            ),
            LibraryShortcut(
                filter = LibraryFilter.Genres,
                labelRes = R.string.music_nav_genres,
                iconRes = R.drawable.ic_genre,
                gradientStart = Color(0xFFD4A5C9),
                gradientEnd = Color(0xFF7B4F8C),
            ),
        )
    }

    LibraryShortcutsRow(title = stringResource(R.string.music_action_browse), modifier = modifier) {
        items(shortcuts, key = { it.filter }) { shortcut ->
            LibraryShortcutCard(
                label = stringResource(shortcut.labelRes),
                iconRes = shortcut.iconRes,
                gradientStart = shortcut.gradientStart,
                gradientEnd = shortcut.gradientEnd,
                cardWidth = cardWidth,
                onClick = { onBrowse(shortcut.filter) },
            )
        }
    }
}

@Composable
private fun madeForYouTitle(slot: MadeForYouSlot.Mix): String =
    when (slot.kind) {
        MadeForYouMixKind.Random -> stringResource(R.string.music_mix_surprise_me)
        MadeForYouMixKind.AlbumRadio ->
            slot.seedName?.let { stringResource(R.string.music_mix_radio_title_fmt, it) }
                ?: stringResource(R.string.music_mix_radio)
        MadeForYouMixKind.GenreSongs ->
            slot.seedName?.let { stringResource(R.string.music_mix_instant_mix_genre_fmt, it) }
                ?: stringResource(R.string.music_action_instant_mix)
    }

@Composable
private fun madeForYouSubtitle(kind: MadeForYouMixKind): String =
    when (kind) {
        MadeForYouMixKind.Random -> stringResource(R.string.music_mix_random)
        MadeForYouMixKind.AlbumRadio -> stringResource(R.string.music_mix_radio)
        MadeForYouMixKind.GenreSongs -> stringResource(R.string.music_action_instant_mix)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MadeForYouCarousel(
    title: String,
    slots: List<MadeForYouSlot>,
    focusRequester: FocusRequester,
    onPlayMix: (List<AfinityTrack>) -> Unit,
    onAlbumClick: (AfinityAlbum) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (slots.isEmpty()) return
    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        Text(
            text = title,
            style = afinitySectionTitleStyle(),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = CardDimensions.RowTitleGap),
        )

        val isLandscape = isLandscapeWindow()
        val windowWidth = windowWidthDp()
        val windowHeight = windowHeightDp()
        val state = rememberCarouselState { slots.size }

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().padding(bottom = CardDimensions.PictureRowBottomGap),
        ) {
            val itemSize =
                CardDimensions.carouselItemSize(
                    availableWidth = maxWidth,
                    windowHeight = windowHeight,
                    isLandscape = isLandscape,
                    widthFraction = CardDimensions.spotlightWidthFraction(isLandscape),
                    aspectRatio = CardDimensions.spotlightAspectRatio(isLandscape),
                    maxHeight = CardDimensions.spotlightMaxHeight(windowWidth),
                )

            HorizontalMultiBrowseCarousel(
                state = state,
                preferredItemWidth = itemSize.width,
                modifier =
                    Modifier.focusRequester(focusRequester).focusGroup().height(itemSize.height),
                itemSpacing = 12.dp,
                maxSmallItemWidth = CardDimensions.spotlightMaxSmallItemWidth,
            ) { index ->
                val contentAlpha = { carouselItemDrawInfo.focalAlpha }
                val slot = slots[index]
                val onSlotClick: (() -> Unit)? =
                    when (slot) {
                        is MadeForYouSlot.Mix -> ({ onPlayMix(slot.tracks) })
                        is MadeForYouSlot.Album -> ({ onAlbumClick(slot.album) })
                        is MadeForYouSlot.Pending -> null
                    }
                val clickModifier =
                    if (onSlotClick != null) {
                        Modifier.carouselItemClick(
                            drawInfo = carouselItemDrawInfo,
                            shape = MaterialTheme.shapes.extraLarge,
                            onClick = onSlotClick,
                        )
                    } else {
                        Modifier
                    }

                Box(
                    modifier =
                        Modifier.height(itemSize.height)
                            .maskClip(MaterialTheme.shapes.extraLarge)
                            .then(clickModifier)
                            .clip(MaterialTheme.shapes.extraLarge),
                ) {
                    when (slot) {
                        is MadeForYouSlot.Mix -> {
                            MusicTracksCard(
                                title = madeForYouTitle(slot),
                                subtitle = madeForYouSubtitle(slot.kind),
                                tracks = slot.tracks,
                                onPlay = { onPlayMix(slot.tracks) },
                                cardWidth = itemSize.width,
                                cardHeight = itemSize.height,
                                contentAlpha = contentAlpha,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        is MadeForYouSlot.Album -> {
                            HeroDiscoverCard(
                                album = slot.album,
                                cardWidth = itemSize.width,
                                cardHeight = itemSize.height,
                                contentAlpha = contentAlpha,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        is MadeForYouSlot.Pending -> {
                            Box(modifier = Modifier.fillMaxSize().shimmerEffect())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicTracksCard(
    title: String,
    subtitle: String,
    tracks: List<AfinityTrack>,
    onPlay: () -> Unit,
    cardWidth: Dp,
    cardHeight: Dp,
    contentAlpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    val imageUrl = tracks.firstOrNull()?.images?.primary?.toString()
    val blurHash = tracks.firstOrNull()?.images?.primaryImageBlurHash
    Box(modifier = modifier.clip(RoundedCornerShape(16.dp))) {
        AsyncImage(
            imageUrl = imageUrl,
            contentDescription = title,
            blurHash = blurHash,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            targetWidth = cardWidth,
            targetHeight = cardHeight,
        )
        Box(
            modifier =
                Modifier.fillMaxSize().drawWithCache {
                    val gradient =
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                            startY = size.height * 0.45f,
                            endY = size.height,
                        )
                    onDrawWithContent {
                        drawRect(Color.Black.copy(alpha = 0.4f))
                        drawRect(gradient)
                        drawContent()
                    }
                },
        ) {
            Row(
                modifier =
                    Modifier.align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = contentAlpha() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style =
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
                if (!LocalIsTelevision.current) {
                    Box(
                        modifier =
                            Modifier.size(40.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable(onClick = onPlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_player_play_filled),
                            contentDescription = stringResource(R.string.cd_play),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroDiscoverCard(
    album: AfinityAlbum,
    cardWidth: Dp,
    cardHeight: Dp,
    contentAlpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.clip(RoundedCornerShape(16.dp))) {
        AsyncImage(
            imageUrl = album.images.primary?.toString(),
            contentDescription = album.name,
            blurHash = album.images.primaryImageBlurHash,
            targetWidth = cardWidth,
            targetHeight = cardHeight,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier =
                Modifier.fillMaxSize().drawWithCache {
                    val gradient =
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                            startY = size.height * 0.45f,
                            endY = size.height,
                        )
                    onDrawBehind { drawRect(gradient) }
                },
        )
        Column(
            modifier =
                Modifier.align(Alignment.BottomStart)
                    .graphicsLayer { alpha = contentAlpha() }
                    .padding(16.dp),
        ) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = album.artist ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun MusicArtistsRow(
    title: String,
    artists: List<AfinityArtist>,
    onArtistClick: (AfinityArtist) -> Unit,
    modifier: Modifier = Modifier,
    closesGaps: Boolean = false,
    onViewAllClick: (() -> Unit)? = null,
) {
    val cardSize = CardDimensions.posterCardWidth
    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = title, onViewAllClick = onViewAllClick)
        CardRow(
            modifier = Modifier.height(musicArtistRowHeight(cardSize)),
            closesGaps = closesGaps,
        ) {
            items(artists.take(15), key = { it.id }) { artist ->
                MusicArtistCard(
                    name = artist.name,
                    imageUrl = artist.images.primary?.toString(),
                    blurHash = artist.images.primaryImageBlurHash,
                    onClick = { onArtistClick(artist) },
                    size = cardSize,
                )
            }
        }
    }
}

@Composable
fun CompactTrackGridSection(
    title: String,
    tracks: List<AfinityTrack>,
    onTrackClick: (AfinityTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLandscape = isLandscapeWindow()
    val rowsCount = if (tracks.size >= 6) 3 else if (tracks.size >= 3) 2 else 1
    val rowHeight = CardDimensions.compactTrackRowHeight(isLandscape)
    val itemWidth = if (isLandscape) 320.dp else 280.dp
    val gridHeight = rowHeight * rowsCount + 12.dp * (rowsCount - 1)
    val gridState = rememberLazyGridState()
    val tvFocus = rememberTvGridFocus(gridState, backScrollsToTop = false)
    val isTelevision = LocalIsTelevision.current
    val edgeInset = if (isTelevision) CardDimensions.RowGutter else 0.dp

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        Text(
            text = title,
            style = afinitySectionTitleStyle(),
            modifier = Modifier.padding(bottom = CardDimensions.RowTitleGap),
        )
        LazyHorizontalGrid(
            rows = GridCells.Fixed(rowsCount),
            state = gridState,
            modifier =
                Modifier.height(gridHeight)
                    .then(if (isTelevision) Modifier.horizontalBleed(edgeInset) else Modifier)
                    .tvGridFocus(tvFocus),
            contentPadding = PaddingValues(horizontal = edgeInset),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                TvGridCard(tvFocus, index) {
                    CompactTrack(
                        track = track,
                        onClick = { onTrackClick(track) },
                        modifier = Modifier.width(itemWidth),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTrack(
    track: AfinityTrack,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            imageUrl = track.images.primary?.toString(),
            contentDescription = null,
            blurHash = track.images.primaryImageBlurHash,
            targetWidth = 56.dp,
            targetHeight = 56.dp,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist ?: track.artists.firstOrNull() ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
private interface AbsPlayerEntryPoint {
    fun audiobookshelfPlayer(): AudiobookshelfPlayer
}

@androidx.annotation.OptIn(UnstableApi::class)
internal fun startMusicService(context: Context) {
    EntryPointAccessors.fromApplication(
            context.applicationContext,
            AbsPlayerEntryPoint::class.java,
        )
        .audiobookshelfPlayer()
        .releaseForEngineSwitch()
    context.startService(
        Intent(context, AudioService::class.java).setAction(AudioService.ACTION_ENGINE_MUSIC),
    )
}
