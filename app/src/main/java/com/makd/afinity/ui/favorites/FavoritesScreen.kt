@file:UnstableApi

package com.makd.afinity.ui.favorites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.common.FavoritesLayout
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPersonDetail
import com.makd.afinity.data.models.media.toPerson
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.MediaRowSection
import com.makd.afinity.ui.components.SectionRowHeader
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.home.components.MusicAlbumRowSection
import com.makd.afinity.ui.home.components.MusicPlaylistRowSection
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.music.library.MusicArtistsRow
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.landscapeWidth
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.tvFocusRing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    modifier: Modifier = Modifier,
    mainUiState: MainUiState,
    onItemClick: (AfinityItem) -> Unit = {},
    onPersonClick: (AfinityPerson) -> Unit = {},
    onViewAllClick: (FavoritesCategory) -> Unit = {},
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onBrowseMediaClick: () -> Unit,
    onSeriesClick: (String) -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (AfinityArtist) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel(),
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
    widthSizeClass: WindowWidthSizeClass,
    onMenuClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout by viewModel.chips.layout.collectAsStateWithLifecycle()
    val savedChips by viewModel.chips.saved.collectAsStateWithLifecycle()
    val currentTrackId by playerViewModel.currentTrackId.collectAsStateWithLifecycle()
    val selectedEpisode by viewModel.selectedEpisode.collectAsStateWithLifecycle()
    val selectedEpisodeWatchlistStatus by
        viewModel.selectedEpisodeWatchlistStatus.collectAsStateWithLifecycle()
    val selectedEpisodeDownloadInfo by
        viewModel.selectedEpisodeDownloadInfo.collectAsStateWithLifecycle()
    val isDownloadAllowedByServer by
        viewModel.isDownloadAllowedByServer.collectAsStateWithLifecycle()
    val canDownloadOnNetwork by viewModel.canDownloadOnNetwork.collectAsStateWithLifecycle()
    val playerClearance = playerClearance()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onScreenResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) { viewModel.loadFavorites() }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.favorites_title)) },
                backgroundOpacity = backgroundOpacity,
                onMenuClick = onMenuClick,
                onSearchClick = onSearchClick,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = mainUiState.userName,
                        imageUrl = mainUiState.userProfileImageUrl,
                    ),
                isTopLevel = true,
            )
        },
        modifier = modifier,
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            when {
                uiState.isLoading -> FullScreenLoading()

                uiState.error != null ->
                    FullScreenError(
                        message = uiState.error,
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = viewModel::retry,
                    )

                else -> {
                    val portraitWidth = widthSizeClass.portraitWidth
                    val landscapeWidth = widthSizeClass.landscapeWidth
                    val hasAnyFavorites =
                        uiState.movies.isNotEmpty() ||
                            uiState.shows.isNotEmpty() ||
                            uiState.seasons.isNotEmpty() ||
                            uiState.episodes.isNotEmpty() ||
                            uiState.boxSets.isNotEmpty() ||
                            uiState.books.isNotEmpty() ||
                            uiState.audiobooks.isNotEmpty() ||
                            uiState.videos.isNotEmpty() ||
                            uiState.photos.isNotEmpty() ||
                            uiState.people.isNotEmpty() ||
                            uiState.channels.isNotEmpty() ||
                            uiState.favoriteAlbums.isNotEmpty() ||
                            uiState.favoriteArtists.isNotEmpty() ||
                            uiState.favoriteTracks.isNotEmpty() ||
                            uiState.favoritePlaylists.isNotEmpty()

                    if (!hasAnyFavorites) {
                        FullScreenEmpty(
                            title = stringResource(R.string.favorites_empty_title),
                            message = stringResource(R.string.favorites_empty_message),
                            actionText = stringResource(R.string.action_browse_media),
                            onActionClick = onBrowseMediaClick,
                        )
                    } else if (layout == FavoritesLayout.CHIPS) {
                        savedChips?.let { saved ->
                            FavoritesChips(
                                uiState = uiState,
                                saved = saved,
                                widthSizeClass = widthSizeClass,
                                viewModel = viewModel,
                                playerViewModel = playerViewModel,
                                onItemClick = onItemClick,
                                onPersonClick = onPersonClick,
                                onMusicAlbumClick = onMusicAlbumClick,
                                onMusicArtistClick = onMusicArtistClick,
                                onMusicPlaylistClick = onMusicPlaylistClick,
                            )
                        }
                    } else if (layout == FavoritesLayout.ROWS) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(top = 16.dp, bottom = 16.dp + playerClearance),
                            verticalArrangement =
                                Arrangement.spacedBy(CardDimensions.RowSectionGap),
                        ) {
                            if (uiState.boxSets.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.section_boxset),
                                        items = uiState.boxSets,
                                        onItemClick = onItemClick,
                                        cardWidth = portraitWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.BOXSETS)
                                        },
                                    )
                                }
                            }
                            if (uiState.movies.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.section_movies),
                                        items = uiState.movies,
                                        onItemClick = onItemClick,
                                        cardWidth = portraitWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.MOVIES)
                                        },
                                    )
                                }
                            }
                            if (uiState.shows.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.section_tv_shows),
                                        items = uiState.shows,
                                        onItemClick = onItemClick,
                                        cardWidth = portraitWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.SHOWS)
                                        },
                                    )
                                }
                            }
                            if (uiState.seasons.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.section_seasons),
                                        items = uiState.seasons,
                                        onItemClick = onItemClick,
                                        cardWidth = portraitWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.SEASONS)
                                        },
                                    )
                                }
                            }
                            if (uiState.episodes.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.section_episodes),
                                        items = uiState.episodes,
                                        onItemClick = { episode ->
                                            viewModel.selectEpisode(episode as AfinityEpisode)
                                        },
                                        cardWidth = landscapeWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.EPISODES)
                                        },
                                    )
                                }
                            }
                            if (uiState.books.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.section_books),
                                        items = uiState.books,
                                        onItemClick = onItemClick,
                                        cardWidth = portraitWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.BOOKS)
                                        },
                                    )
                                }
                            }
                            if (uiState.audiobooks.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.section_audiobooks),
                                        items = uiState.audiobooks,
                                        onItemClick = onItemClick,
                                        cardWidth = portraitWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.AUDIOBOOKS)
                                        },
                                    )
                                }
                            }
                            if (uiState.videos.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.section_videos),
                                        items = uiState.videos,
                                        onItemClick = onItemClick,
                                        cardWidth = landscapeWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.VIDEOS)
                                        },
                                    )
                                }
                            }
                            if (uiState.photos.isNotEmpty()) {
                                item {
                                    MediaRowSection(
                                        title = stringResource(R.string.filter_format_photos),
                                        items = uiState.photos,
                                        onItemClick = onItemClick,
                                        cardWidth = portraitWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.PHOTOS)
                                        },
                                    )
                                }
                            }

                            if (uiState.channels.isNotEmpty()) {
                                item {
                                    FavoriteChannelsSection(
                                        title = stringResource(R.string.section_tv_channels),
                                        channels = uiState.channels,
                                        onChannelClick = { channel ->
                                            PlayerLauncher.launchLiveChannel(
                                                context,
                                                channel.id,
                                                channel.name,
                                            )
                                        },
                                        cardWidth = landscapeWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.CHANNELS)
                                        },
                                    )
                                }
                            }
                            if (uiState.people.isNotEmpty()) {
                                item {
                                    FavoritePeopleSection(
                                        title = stringResource(R.string.section_people),
                                        people = uiState.people,
                                        onPersonClick = onPersonClick,
                                        cardWidth = portraitWidth,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.PEOPLE)
                                        },
                                    )
                                }
                            }
                            if (uiState.favoriteAlbums.isNotEmpty()) {
                                item {
                                    MusicAlbumRowSection(
                                        title = stringResource(R.string.favorites_albums),
                                        albums = uiState.favoriteAlbums,
                                        onAlbumClick = { album ->
                                            onMusicAlbumClick(album.id.toString())
                                        },
                                        coverPlace = "favorites/row",
                                        closesGaps = true,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.ALBUMS)
                                        },
                                    )
                                }
                            }
                            if (uiState.favoriteArtists.isNotEmpty()) {
                                item {
                                    MusicArtistsRow(
                                        title = stringResource(R.string.favorites_artists),
                                        artists = uiState.favoriteArtists,
                                        onArtistClick = onMusicArtistClick,
                                        closesGaps = true,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.ARTISTS)
                                        },
                                    )
                                }
                            }
                            if (uiState.favoriteTracks.isNotEmpty()) {
                                item {
                                    FavoriteTracksSection(
                                        tracks = uiState.favoriteTracks,
                                        currentTrackId = currentTrackId,
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.TRACKS)
                                        },
                                        onTrackClick = { track ->
                                            startMusicService(context)
                                            playerViewModel.playQueue(
                                                uiState.favoriteTracks,
                                                uiState.favoriteTracks.indexOf(track),
                                            )
                                        },
                                        onInstantMix = { track ->
                                            startMusicService(context)
                                            playerViewModel.playInstantMix(track.id)
                                        },
                                        onAddNext = { track ->
                                            playerViewModel.addNext(listOf(track))
                                        },
                                        onAddLast = { track ->
                                            playerViewModel.addLast(listOf(track))
                                        },
                                        onFavorite = { track ->
                                            viewModel.toggleTrackFavorite(track)
                                        },
                                    )
                                }
                            }
                            if (uiState.favoritePlaylists.isNotEmpty()) {
                                item {
                                    MusicPlaylistRowSection(
                                        title = stringResource(R.string.section_favorite_playlists),
                                        playlists = uiState.favoritePlaylists,
                                        onPlaylistClick = { playlist ->
                                            onMusicPlaylistClick(playlist.id.toString())
                                        },
                                        onViewAllClick = {
                                            onViewAllClick(FavoritesCategory.PLAYLISTS)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    EpisodeOverlayHandler(
        selectedEpisode = selectedEpisode,
        watchlistStatus = selectedEpisodeWatchlistStatus,
        downloadInfo = selectedEpisodeDownloadInfo,
        isDownloadAllowedByServer = isDownloadAllowedByServer,
        canDownloadOnNetwork = canDownloadOnNetwork,
        onClearSelection = { viewModel.clearSelectedEpisode() },
        onToggleFavorite = { episode -> viewModel.toggleEpisodeFavorite(episode) },
        onToggleWatchlist = { episode -> viewModel.toggleEpisodeWatchlist(episode) },
        onToggleWatched = { episode -> viewModel.toggleEpisodeWatched(episode) },
        onNavigateToSeries = onSeriesClick,
        onNavigateToPerson = onPersonClick,
    )
}

@Composable
private fun FavoritePeopleSection(
    title: String,
    people: List<AfinityPersonDetail>,
    onPersonClick: (AfinityPerson) -> Unit,
    cardWidth: Dp,
    onViewAllClick: (() -> Unit)? = null,
) {
    val fixedRowHeight =
        CardDimensions.rowHeight(
            cardWidth,
            CardDimensions.ASPECT_RATIO_SQUARE,
            titleHeight = CardDimensions.textHeight(MaterialTheme.typography.bodySmall),
            metadataHeight = 0.dp,
        )
    Column(
        modifier = Modifier.padding(horizontal = CardDimensions.RowGutter),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap),
    ) {
        SectionRowHeader(title = title, onViewAllClick = onViewAllClick)
        CardRow(modifier = Modifier.height(fixedRowHeight), closesGaps = true) {
            items(people, key = { it.id.toString() }) { person ->
                FavoritePersonCard(
                    person = person,
                    onClick = { onPersonClick(person.toPerson()) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
internal fun FavoritePersonCard(person: AfinityPersonDetail, onClick: () -> Unit, cardWidth: Dp) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier =
            Modifier.width(cardWidth)
                .clickable(
                    indication = null,
                    interactionSource = interactionSource,
                    onClick = onClick,
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CardDimensions.CardTextSpacing),
    ) {
        AsyncImage(
            imageUrl = person.images.primaryImageUrl,
            blurHash = person.images.primaryBlurHash,
            contentDescription = person.name,
            targetWidth = cardWidth,
            targetHeight = cardWidth,
            modifier =
                Modifier.widthIn(max = cardWidth)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .tvFocusRing(interactionSource, CircleShape)
                    .clip(CircleShape),
            contentScale = ContentScale.Crop,
            placeholder = painterResource(id = R.drawable.ic_person_heart),
            error = painterResource(id = R.drawable.ic_person_heart),
        )
        Text(
            text = person.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FavoriteChannelsSection(
    title: String,
    channels: List<AfinityChannel>,
    onChannelClick: (AfinityChannel) -> Unit,
    cardWidth: Dp,
    onViewAllClick: (() -> Unit)? = null,
) {
    val fixedRowHeight =
        CardDimensions.rowHeight(
            cardWidth,
            CardDimensions.ASPECT_RATIO_LANDSCAPE,
            metadataHeight = 0.dp,
        )
    Column(
        modifier = Modifier.padding(horizontal = CardDimensions.RowGutter),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap),
    ) {
        SectionRowHeader(title = title, onViewAllClick = onViewAllClick)
        CardRow(modifier = Modifier.height(fixedRowHeight), closesGaps = true) {
            items(channels, key = { it.id.toString() }) { channel ->
                FavoriteChannelCard(
                    channel = channel,
                    onClick = { onChannelClick(channel) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
internal fun FavoriteChannelCard(channel: AfinityChannel, onClick: () -> Unit, cardWidth: Dp) {
    Column(modifier = Modifier.width(cardWidth)) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val imageUrl = channel.images.primary ?: channel.images.thumb
                if (imageUrl != null) {
                    AsyncImage(
                        imageUrl = imageUrl.toString(),
                        contentDescription = channel.name,
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        contentScale = ContentScale.Fit,
                        targetWidth = cardWidth,
                        targetHeight = cardWidth * 9f / 16f,
                    )
                } else {
                    Text(
                        text = channel.channelNumber ?: channel.name.take(3),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            channel.channelNumber?.let { number ->
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FavoriteTracksSection(
    tracks: List<com.makd.afinity.data.models.music.AfinityTrack>,
    currentTrackId: java.util.UUID?,
    onTrackClick: (com.makd.afinity.data.models.music.AfinityTrack) -> Unit,
    onInstantMix: (com.makd.afinity.data.models.music.AfinityTrack) -> Unit,
    onAddNext: (com.makd.afinity.data.models.music.AfinityTrack) -> Unit,
    onAddLast: (com.makd.afinity.data.models.music.AfinityTrack) -> Unit,
    onFavorite: (com.makd.afinity.data.models.music.AfinityTrack) -> Unit,
    onViewAllClick: (() -> Unit)? = null,
) {
    val fixedRowHeight =
        CardDimensions.rowHeight(
            CardDimensions.posterCardWidth,
            CardDimensions.ASPECT_RATIO_SQUARE,
        )
    Column(
        modifier = Modifier.padding(horizontal = CardDimensions.RowGutter),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap),
    ) {
        SectionRowHeader(
            title = stringResource(R.string.favorites_songs),
            onViewAllClick = onViewAllClick,
        )
        CardRow(modifier = Modifier.height(fixedRowHeight), closesGaps = true) {
            items(tracks, key = { it.id }) { track ->
                FavoriteTrackCard(
                    track = track,
                    isPlaying = track.id == currentTrackId,
                    onClick = { onTrackClick(track) },
                    onInstantMix = { onInstantMix(track) },
                    onAddNext = { onAddNext(track) },
                    onAddLast = { onAddLast(track) },
                    onFavorite = { onFavorite(track) },
                )
            }
        }
    }
}

@Composable
internal fun FavoriteTrackCard(
    track: com.makd.afinity.data.models.music.AfinityTrack,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onInstantMix: () -> Unit,
    onAddNext: () -> Unit,
    onAddLast: () -> Unit,
    onFavorite: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val cardWidth = CardDimensions.posterCardWidth
    val interactionSource = remember { MutableInteractionSource() }
    val coverShape = RoundedCornerShape(8.dp)
    val isTelevision = LocalIsTelevision.current
    val clickModifier =
        if (isTelevision) {
            Modifier.combinedClickable(
                indication = null,
                interactionSource = interactionSource,
                onLongClick = { showMenu = true },
                onClick = onClick,
            )
        } else {
            Modifier.clickable(
                indication = null,
                interactionSource = interactionSource,
                onClick = onClick,
            )
        }

    Column(
        modifier = Modifier.width(cardWidth).then(clickModifier),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.CardTextSpacing),
    ) {
        Card(
            modifier =
                Modifier.fillMaxWidth().aspectRatio(1f).tvFocusRing(interactionSource, coverShape),
            shape = coverShape,
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            AsyncImage(
                imageUrl = track.images.primary?.toString(),
                contentDescription = track.name,
                targetWidth = cardWidth,
                targetHeight = cardWidth,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                contentScale = ContentScale.Crop,
            )
        }
        Column(modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                text = track.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color =
                    if (isPlaying) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = track.artist ?: track.artists.firstOrNull() ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    if (!isTelevision) {
                        Box(
                            modifier =
                                Modifier.width(24.dp)
                                    .height(
                                        CardDimensions.textHeight(
                                            MaterialTheme.typography.bodySmall,
                                        ),
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.requiredSize(24.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_dots_vertical),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    AfinityActionMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        actions =
                            listOf(
                                DetailMenuAction(
                                    label =
                                        stringResource(
                                            if (track.favorite) R.string.cd_favorite_remove
                                            else R.string.cd_favorite_add,
                                        ),
                                    iconRes =
                                        if (track.favorite) R.drawable.ic_favorite_filled
                                        else R.drawable.ic_favorite,
                                    onClick = onFavorite,
                                    iconTint = if (track.favorite) Color.Red else null,
                                ),
                                DetailMenuAction(
                                    label = stringResource(R.string.music_action_play_instant_mix),
                                    iconRes = R.drawable.ic_arrows_shuffle,
                                    onClick = onInstantMix,
                                ),
                                DetailMenuAction(
                                    label = stringResource(R.string.music_action_play_next),
                                    iconRes = R.drawable.ic_player_skip_forward,
                                    onClick = onAddNext,
                                ),
                                DetailMenuAction(
                                    label = stringResource(R.string.music_action_add_to_queue),
                                    iconRes = R.drawable.ic_playlist_alt,
                                    onClick = onAddLast,
                                ),
                            ),
                    )
                }
            }
        }
    }
}
