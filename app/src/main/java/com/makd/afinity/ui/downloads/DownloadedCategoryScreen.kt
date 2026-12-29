package com.makd.afinity.ui.downloads

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadInfo
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.MusicFilterOptions
import com.makd.afinity.data.models.music.MusicFilters
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.MediaItemCard
import com.makd.afinity.ui.components.MediaItemGridCard
import com.makd.afinity.ui.components.bottomClearance
import com.makd.afinity.ui.components.closesGap
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.home.HomeViewModel
import com.makd.afinity.ui.home.components.SquareMediaTile
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.music.components.MusicAlbumCard
import com.makd.afinity.ui.music.components.SortFilterHeaderActions
import com.makd.afinity.ui.music.components.TrackActions
import com.makd.afinity.ui.music.components.musicFiltersSummary
import com.makd.afinity.ui.music.components.musicSortSummary
import com.makd.afinity.ui.music.library.MusicFilterBottomSheet
import com.makd.afinity.ui.music.library.MusicSortDialog
import com.makd.afinity.ui.music.library.MusicSortField
import com.makd.afinity.ui.music.library.TracksList
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.gridMinSize
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import java.time.ZoneOffset
import kotlinx.coroutines.flow.flowOf

private const val TICKS_PER_SECOND = 10_000_000L
private const val DAYS_PER_YEAR = 366L

enum class DownloadedCategory(
    @StringRes val titleRes: Int,
    val sortFields: List<MusicSortField>,
    val canFilter: Boolean,
) {
    MOVIES(
        R.string.home_downloaded_movies,
        listOf(
            MusicSortField.Name,
            MusicSortField.ReleaseDate,
            MusicSortField.DateAdded,
            MusicSortField.CommunityRating,
            MusicSortField.Runtime,
        ),
        true,
    ),
    SHOWS(
        R.string.home_downloaded_shows,
        listOf(
            MusicSortField.Name,
            MusicSortField.ReleaseDate,
            MusicSortField.DateAdded,
            MusicSortField.CommunityRating,
        ),
        true,
    ),
    VIDEOS(
        R.string.home_downloaded_videos,
        listOf(
            MusicSortField.Name,
            MusicSortField.ReleaseDate,
            MusicSortField.DateAdded,
            MusicSortField.Runtime,
        ),
        false,
    ),
    BOOKS(
        R.string.home_downloaded_books,
        listOf(
            MusicSortField.Name,
            MusicSortField.Artist,
            MusicSortField.ReleaseDate,
            MusicSortField.DateAdded,
        ),
        true,
    ),
    AUDIOBOOKS(
        R.string.home_downloaded_audiobooks,
        listOf(MusicSortField.Name, MusicSortField.DateAdded, MusicSortField.Runtime),
        false,
    ),
    JELLYFIN_AUDIOBOOKS(
        R.string.home_downloaded_audiobooks,
        listOf(
            MusicSortField.Name,
            MusicSortField.Artist,
            MusicSortField.ReleaseDate,
            MusicSortField.DateAdded,
            MusicSortField.Runtime,
        ),
        true,
    ),
    PODCASTS(
        R.string.home_downloaded_episodes,
        listOf(
            MusicSortField.Name,
            MusicSortField.ReleaseDate,
            MusicSortField.DateAdded,
            MusicSortField.Runtime,
        ),
        false,
    ),
    ALBUMS(
        R.string.home_downloaded_albums,
        listOf(
            MusicSortField.Name,
            MusicSortField.AlbumArtist,
            MusicSortField.ReleaseDate,
            MusicSortField.Runtime,
        ),
        true,
    ),
    TRACKS(
        R.string.home_downloaded_tracks,
        listOf(
            MusicSortField.Name,
            MusicSortField.Album,
            MusicSortField.Artist,
            MusicSortField.ReleaseDate,
            MusicSortField.PlayCount,
            MusicSortField.Runtime,
        ),
        true,
    ),
}

private data class SortKeys(
    val name: String,
    val creator: String? = null,
    val album: String? = null,
    val released: Long? = null,
    val added: Long? = null,
    val runtime: Long = 0L,
    val rating: Float? = null,
    val playCount: Int? = null,
)

private data class FilterKeys(
    val favorite: Boolean,
    val played: Boolean,
    val genres: List<String>,
    val year: Int?,
)

private fun comparatorFor(field: MusicSortField): Comparator<SortKeys> {
    val byName = compareBy<SortKeys, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    val primary: Comparator<SortKeys> =
        when (field) {
            MusicSortField.Album -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.album.orEmpty() }

            MusicSortField.AlbumArtist,
            MusicSortField.Artist ->
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.creator.orEmpty() }

            MusicSortField.ReleaseDate -> compareBy { it.released ?: 0L }
            MusicSortField.DateAdded -> compareBy { it.added ?: 0L }
            MusicSortField.Runtime -> compareBy { it.runtime }
            MusicSortField.CommunityRating -> compareBy { it.rating ?: 0f }
            MusicSortField.PlayCount -> compareBy { it.playCount ?: 0 }
            else -> return byName
        }
    return primary.then(byName)
}

private fun FilterKeys.matches(filters: MusicFilters): Boolean {
    if (filters.favoritesOnly && !favorite) return false
    if (filters.playedOnly && !played) return false
    if (filters.unplayedOnly && played) return false
    if (filters.genres.isNotEmpty() && genres.none { it in filters.genres }) return false
    if (filters.years.isNotEmpty() && year !in filters.years) return false
    return true
}

private fun <T> List<T>.sortedAndFiltered(
    field: MusicSortField,
    descending: Boolean,
    filters: MusicFilters,
    sortKeys: (T) -> SortKeys,
    filterKeys: ((T) -> FilterKeys)?,
): List<T> {
    val filtered =
        if (filterKeys == null || !filters.isActive) this
        else filter { filterKeys(it).matches(filters) }
    val comparator = comparatorFor(field)
    val sorted =
        filtered
            .map { it to sortKeys(it) }
            .sortedWith { a, b -> comparator.compare(a.second, b.second) }
            .map { it.first }
    return if (descending) sorted.reversed() else sorted
}

private fun <T> List<T>.filterOptions(filterKeys: (T) -> FilterKeys): MusicFilterOptions {
    val keys = map(filterKeys)
    return MusicFilterOptions(
        genres = keys.flatMap { it.genres }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER),
        years = keys.mapNotNull { it.year }.distinct().sortedDescending(),
    )
}

private fun releasedFrom(year: Int?): Long? = year?.let { it * DAYS_PER_YEAR }

private fun AfinityMovie.sortKeys() =
    SortKeys(
        name = name,
        released = premiereDate?.toLocalDate()?.toEpochDay() ?: releasedFrom(productionYear),
        added = dateCreated?.toEpochSecond(ZoneOffset.UTC),
        runtime = runtimeTicks,
        rating = communityRating,
    )

private fun AfinityMovie.filterKeys() =
    FilterKeys(favorite = favorite, played = played, genres = genres, year = productionYear)

private fun AfinityShow.sortKeys() =
    SortKeys(
        name = name,
        released = premiereDate?.toLocalDate()?.toEpochDay() ?: releasedFrom(productionYear),
        added = dateCreated?.toEpochSecond(ZoneOffset.UTC),
        runtime = runtimeTicks,
        rating = communityRating,
    )

private fun AfinityShow.filterKeys() =
    FilterKeys(favorite = favorite, played = played, genres = genres, year = productionYear)

private fun AfinityItem.videoSortKeys() =
    when (this) {
        is AfinityMusicVideo ->
            SortKeys(
                name = name,
                creator = artists.firstOrNull(),
                released =
                    premiereDate?.toLocalDate()?.toEpochDay() ?: releasedFrom(productionYear),
                added = dateCreated?.toEpochSecond(ZoneOffset.UTC),
                runtime = runtimeTicks,
                rating = communityRating,
            )
        is AfinityVideo ->
            SortKeys(
                name = name,
                released =
                    premiereDate?.toLocalDate()?.toEpochDay() ?: releasedFrom(productionYear),
                runtime = runtimeTicks,
                rating = communityRating,
            )
        else -> SortKeys(name = name, runtime = runtimeTicks)
    }

private fun AfinityBook.sortKeys() =
    SortKeys(
        name = name,
        creator = authors.firstOrNull()?.name,
        released = premiereDate?.toLocalDate()?.toEpochDay() ?: releasedFrom(productionYear),
        added = dateCreated?.toEpochSecond(ZoneOffset.UTC),
        runtime = runtimeTicks,
    )

private fun AfinityBook.filterKeys() =
    FilterKeys(favorite = favorite, played = played, genres = genres, year = productionYear)

private fun AfinityAudiobook.sortKeys() =
    SortKeys(
        name = name,
        creator = authors.firstOrNull()?.name,
        released = premiereDate?.toLocalDate()?.toEpochDay() ?: releasedFrom(productionYear),
        added = dateCreated?.toEpochSecond(ZoneOffset.UTC),
        runtime = runtimeTicks,
    )

private fun AfinityAudiobook.filterKeys() =
    FilterKeys(favorite = favorite, played = played, genres = genres, year = productionYear)

private fun AbsDownloadInfo.sortKeys() =
    SortKeys(
        name = title,
        creator = authorName,
        released = publishedAt,
        added = createdAt,
        runtime = (duration * TICKS_PER_SECOND).toLong(),
    )

private fun AfinityAlbum.sortKeys() =
    SortKeys(
        name = name,
        creator = artist,
        released = releasedFrom(productionYear),
        runtime = runtimeTicks,
    )

private fun AfinityAlbum.filterKeys() =
    FilterKeys(favorite = favorite, played = played, genres = genres, year = productionYear)

private fun AfinityTrack.sortKeys() =
    SortKeys(
        name = name,
        creator = artist ?: artists.firstOrNull(),
        album = album,
        released = releasedFrom(productionYear),
        runtime = runtimeTicks,
        playCount = playCount,
    )

private fun AfinityTrack.filterKeys() =
    FilterKeys(favorite = favorite, played = played, genres = emptyList(), year = productionYear)

@Composable
fun DownloadedCategoryScreen(
    onBackClick: () -> Unit,
    category: DownloadedCategory,
    mainUiState: MainUiState,
    homeViewModel: HomeViewModel,
    onItemClick: (AfinityItem) -> Unit,
    onAbsItemClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onOpenMusicPlayer: () -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val currentTrackId by playerViewModel.currentTrackId.collectAsStateWithLifecycle()
    val playerClearance = playerClearance()
    val bottomClearance = bottomClearance()
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()

    var sortField by rememberSaveable { mutableStateOf(MusicSortField.Name) }
    var sortDescending by rememberSaveable { mutableStateOf(false) }
    var filters by remember { mutableStateOf(MusicFilters()) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val movies =
        remember(category, uiState.downloadedMovies, sortField, sortDescending, filters) {
            if (category != DownloadedCategory.MOVIES) {
                emptyList()
            } else {
                uiState.downloadedMovies.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AfinityMovie::sortKeys,
                    AfinityMovie::filterKeys,
                )
            }
        }
    val shows =
        remember(category, uiState.downloadedShows, sortField, sortDescending, filters) {
            if (category != DownloadedCategory.SHOWS) {
                emptyList()
            } else {
                uiState.downloadedShows.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AfinityShow::sortKeys,
                    AfinityShow::filterKeys,
                )
            }
        }
    val videos =
        remember(category, uiState.downloadedVideos, sortField, sortDescending) {
            if (category != DownloadedCategory.VIDEOS) {
                emptyList()
            } else {
                uiState.downloadedVideos.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AfinityItem::videoSortKeys,
                    null,
                )
            }
        }
    val books =
        remember(category, uiState.downloadedBooks, sortField, sortDescending, filters) {
            if (category != DownloadedCategory.BOOKS) {
                emptyList()
            } else {
                uiState.downloadedBooks.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AfinityBook::sortKeys,
                    AfinityBook::filterKeys,
                )
            }
        }
    val audiobooks =
        remember(category, uiState.downloadedAudiobooks, sortField, sortDescending) {
            if (category != DownloadedCategory.AUDIOBOOKS) {
                emptyList()
            } else {
                uiState.downloadedAudiobooks.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AbsDownloadInfo::sortKeys,
                    null,
                )
            }
        }
    val jellyfinAudiobooks =
        remember(
            category,
            uiState.downloadedJellyfinAudiobooks,
            sortField,
            sortDescending,
            filters,
        ) {
            if (category != DownloadedCategory.JELLYFIN_AUDIOBOOKS) {
                emptyList()
            } else {
                uiState.downloadedJellyfinAudiobooks.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AfinityAudiobook::sortKeys,
                    AfinityAudiobook::filterKeys,
                )
            }
        }
    val podcastEpisodes =
        remember(category, uiState.downloadedPodcastEpisodes, sortField, sortDescending) {
            if (category != DownloadedCategory.PODCASTS) {
                emptyList()
            } else {
                uiState.downloadedPodcastEpisodes.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AbsDownloadInfo::sortKeys,
                    null,
                )
            }
        }
    val albums =
        remember(category, uiState.downloadedMusicAlbums, sortField, sortDescending, filters) {
            if (category != DownloadedCategory.ALBUMS) {
                emptyList()
            } else {
                uiState.downloadedMusicAlbums.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AfinityAlbum::sortKeys,
                    AfinityAlbum::filterKeys,
                )
            }
        }
    val tracks =
        remember(category, uiState.downloadedMusicTracks, sortField, sortDescending, filters) {
            if (category != DownloadedCategory.TRACKS) {
                emptyList()
            } else {
                uiState.downloadedMusicTracks.sortedAndFiltered(
                    sortField,
                    sortDescending,
                    filters,
                    AfinityTrack::sortKeys,
                    AfinityTrack::filterKeys,
                )
            }
        }

    val filterOptions =
        remember(
            category,
            uiState.downloadedMovies,
            uiState.downloadedShows,
            uiState.downloadedBooks,
            uiState.downloadedJellyfinAudiobooks,
            uiState.downloadedMusicAlbums,
            uiState.downloadedMusicTracks,
        ) {
            when (category) {
                DownloadedCategory.MOVIES ->
                    uiState.downloadedMovies.filterOptions(AfinityMovie::filterKeys)

                DownloadedCategory.BOOKS ->
                    uiState.downloadedBooks.filterOptions(AfinityBook::filterKeys)

                DownloadedCategory.JELLYFIN_AUDIOBOOKS ->
                    uiState.downloadedJellyfinAudiobooks.filterOptions(AfinityAudiobook::filterKeys)

                DownloadedCategory.SHOWS ->
                    uiState.downloadedShows.filterOptions(AfinityShow::filterKeys)

                DownloadedCategory.ALBUMS ->
                    uiState.downloadedMusicAlbums.filterOptions(AfinityAlbum::filterKeys)

                DownloadedCategory.TRACKS ->
                    uiState.downloadedMusicTracks.filterOptions(AfinityTrack::filterKeys)

                else -> MusicFilterOptions()
            }
        }

    val totalCount =
        when (category) {
            DownloadedCategory.MOVIES -> uiState.downloadedMovies.size
            DownloadedCategory.SHOWS -> uiState.downloadedShows.size
            DownloadedCategory.VIDEOS -> uiState.downloadedVideos.size
            DownloadedCategory.BOOKS -> uiState.downloadedBooks.size
            DownloadedCategory.AUDIOBOOKS -> uiState.downloadedAudiobooks.size
            DownloadedCategory.JELLYFIN_AUDIOBOOKS -> uiState.downloadedJellyfinAudiobooks.size
            DownloadedCategory.PODCASTS -> uiState.downloadedPodcastEpisodes.size
            DownloadedCategory.ALBUMS -> uiState.downloadedMusicAlbums.size
            DownloadedCategory.TRACKS -> uiState.downloadedMusicTracks.size
        }
    val visibleCount =
        when (category) {
            DownloadedCategory.MOVIES -> movies.size
            DownloadedCategory.SHOWS -> shows.size
            DownloadedCategory.VIDEOS -> videos.size
            DownloadedCategory.BOOKS -> books.size
            DownloadedCategory.AUDIOBOOKS -> audiobooks.size
            DownloadedCategory.JELLYFIN_AUDIOBOOKS -> jellyfinAudiobooks.size
            DownloadedCategory.PODCASTS -> podcastEpisodes.size
            DownloadedCategory.ALBUMS -> albums.size
            DownloadedCategory.TRACKS -> tracks.size
        }

    val gridPadding =
        PaddingValues(
            start = 16.dp,
            top = 16.dp,
            end = 16.dp,
            bottom = FAB_CONTENT_BOTTOM_PADDING + playerClearance,
        )

    val tracksListState = rememberLazyListState()
    val playFocus = remember { FocusRequester() }
    val showsTracks = category == DownloadedCategory.TRACKS && tracks.isNotEmpty()
    val tracksBarOpacity by rememberTopBarOpacity(tracksListState)

    AfinityScreen(
        mode = if (showsTracks) AfinityScreenMode.Hero else AfinityScreenMode.Standard,
        scrollOpacity = { if (showsTracks) tracksBarOpacity else 0f },
        preferredFocus = { playFocus.takeIf { showsTracks } },
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(category.titleRes)) },
                onBackClick = onBackClick,
                backgroundOpacity = backgroundOpacity,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = mainUiState.userName,
                        imageUrl = mainUiState.userProfileImageUrl,
                    ),
            )
        },
        modifier = modifier.fillMaxSize().nestedScroll(toolbarScroll),
    ) { innerPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(innerPadding)

        when {
            totalCount == 0 ->
                FullScreenEmpty(
                    message = stringResource(R.string.library_empty_title),
                    modifier = Modifier.padding(innerPadding),
                )

            visibleCount == 0 ->
                FullScreenEmpty(
                    title = stringResource(R.string.library_empty_title),
                    message = stringResource(R.string.filter_empty_filtered),
                    actionText = stringResource(R.string.action_clear_filter),
                    onActionClick = { filters = MusicFilters() },
                    modifier = Modifier.padding(innerPadding),
                )

            category == DownloadedCategory.MOVIES ||
                category == DownloadedCategory.SHOWS ||
                category == DownloadedCategory.VIDEOS ||
                category == DownloadedCategory.BOOKS -> {
                val items: List<AfinityItem> =
                    when (category) {
                        DownloadedCategory.MOVIES -> movies
                        DownloadedCategory.SHOWS -> shows
                        DownloadedCategory.VIDEOS -> videos
                        else -> books
                    }
                DownloadedGrid(
                    columns = CardDimensions.gridCells(),
                    contentPadding = gridPadding,
                    items = items,
                    key = { it.id },
                    modifier = contentModifier,
                ) { item ->
                    MediaItemCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        cardWidth = widthSizeClass.gridMinSize,
                        modifier = Modifier.fillMaxWidth(),
                        isUnavailable = item.id in uiState.unavailableDownloadIds,
                    )
                }
            }

            category == DownloadedCategory.JELLYFIN_AUDIOBOOKS ->
                DownloadedGrid(
                    columns = CardDimensions.gridCells(),
                    contentPadding = gridPadding,
                    items = jellyfinAudiobooks,
                    key = { it.id },
                    modifier = contentModifier,
                ) { book ->
                    MediaItemGridCard(item = book, onClick = { onItemClick(book) })
                }

            category == DownloadedCategory.AUDIOBOOKS ||
                category == DownloadedCategory.PODCASTS -> {
                val items =
                    if (category == DownloadedCategory.AUDIOBOOKS) audiobooks else podcastEpisodes
                DownloadedGrid(
                    columns = CardDimensions.gridCells(),
                    contentPadding = gridPadding,
                    items = items,
                    key = { it.id },
                    modifier = contentModifier,
                ) { download ->
                    SquareMediaTile(
                        imageUrl = download.coverUrl,
                        contentDescription = download.title,
                        title = download.title,
                        subtitle = download.authorName,
                        onClick = { onAbsItemClick(download.libraryItemId) },
                    )
                }
            }

            category == DownloadedCategory.ALBUMS ->
                DownloadedGrid(
                    columns = CardDimensions.gridCells(),
                    contentPadding = gridPadding,
                    items = albums,
                    key = { it.id },
                    modifier = contentModifier,
                ) { album ->
                    MusicAlbumCard(
                        album = album,
                        onClick = { onMusicAlbumClick(album.id.toString()) },
                        coverPlace = "downloads",
                    )
                }

            else -> {
                val pagingFlow =
                    remember(tracks) {
                        val loaded = LoadState.NotLoading(endOfPaginationReached = true)
                        flowOf(
                            PagingData.from(
                                tracks,
                                sourceLoadStates =
                                    LoadStates(
                                        refresh = loaded,
                                        prepend = loaded,
                                        append = loaded,
                                    ),
                            ),
                        )
                    }
                val lazyTracks = pagingFlow.collectAsLazyPagingItems()
                val trackActions =
                    remember(playerViewModel) {
                        TrackActions(
                            onAddNext = { track -> playerViewModel.addNext(listOf(track)) },
                            onAddLast = { track -> playerViewModel.addLast(listOf(track)) },
                        )
                    }
                val durationLabel = formatRuntimeTicks(tracks.sumOf { it.runtimeTicks })
                val headerSubtitle =
                    listOfNotNull(
                            durationLabel,
                            musicSortSummary(sortField, sortDescending),
                            musicFiltersSummary(filters),
                        )
                        .joinToString(" · ")

                TracksList(
                    listState = tracksListState,
                    tracks = lazyTracks,
                    favoriteOverrides = emptyMap(),
                    currentTrackId = currentTrackId?.toString(),
                    headerTitle =
                        pluralStringResource(
                            R.plurals.download_count_tracks,
                            tracks.size,
                            tracks.size,
                        ),
                    headerSubtitle = headerSubtitle,
                    headerActions = {
                        SortFilterHeaderActions(
                            onSortClick = { showSortDialog = true },
                            onFilterClick = { showFilterSheet = true },
                            filterActive = filters.isActive,
                        )
                    },
                    onPlayAll = {
                        startMusicService(context)
                        playerViewModel.playQueue(tracks, 0)
                    },
                    onShuffleAll = {
                        startMusicService(context)
                        playerViewModel.playQueue(tracks, 0, shuffle = true)
                    },
                    onTrackClick = { _, queue, index ->
                        startMusicService(context)
                        playerViewModel.playQueue(queue, index)
                        onOpenMusicPlayer()
                    },
                    trackActions = trackActions,
                    playFocusRequester = playFocus,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (category != DownloadedCategory.TRACKS && totalCount > 0) {
            FilterSortToolbar(
                modifier =
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp + bottomClearance),
                onFilterClick = if (category.canFilter) ({ showFilterSheet = true }) else null,
                filterActive = filters.isActive,
                onSortClick = { showSortDialog = true },
                scrollBehavior = toolbarScroll,
            )
        }
    }

    if (showSortDialog) {
        MusicSortDialog(
            fields = category.sortFields,
            currentField = sortField,
            currentDescending = sortDescending,
            onDismiss = { showSortDialog = false },
            onSortSelected = { field, descending ->
                sortField = field
                sortDescending = descending
            },
        )
    }

    if (showFilterSheet) {
        MusicFilterBottomSheet(
            filters = filters,
            options = filterOptions,
            onApply = { filters = it },
            onDismiss = { showFilterSheet = false },
        )
    }
}

@Composable
private fun <T> DownloadedGrid(
    columns: GridCells,
    contentPadding: PaddingValues,
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
    ) {
        items(items = items, key = { key(it) }) { item ->
            Box(modifier = closesGap(), propagateMinConstraints = true) { itemContent(item) }
        }
    }
}
