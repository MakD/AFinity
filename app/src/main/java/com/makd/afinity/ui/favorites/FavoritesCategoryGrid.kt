@file:UnstableApi

package com.makd.afinity.ui.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.toPerson
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.ui.components.MasonryItemGrid
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.closesGap
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.music.components.MusicAlbumCard
import com.makd.afinity.ui.music.components.MusicArtistCard
import com.makd.afinity.ui.music.components.MusicPlaylistCard
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.scaledLandscapeWidth
import com.makd.afinity.ui.theme.CardDimensions.scaledPortraitWidth

internal fun FavoritesUiState.itemsFor(category: FavoritesCategory): List<Any> =
    when (category) {
        FavoritesCategory.BOXSETS -> boxSets
        FavoritesCategory.MOVIES -> movies
        FavoritesCategory.SHOWS -> shows
        FavoritesCategory.SEASONS -> seasons
        FavoritesCategory.EPISODES -> episodes
        FavoritesCategory.BOOKS -> books
        FavoritesCategory.AUDIOBOOKS -> audiobooks
        FavoritesCategory.VIDEOS -> videos
        FavoritesCategory.PHOTOS -> photos
        FavoritesCategory.CHANNELS -> channels
        FavoritesCategory.PEOPLE -> people
        FavoritesCategory.ALBUMS -> favoriteAlbums
        FavoritesCategory.ARTISTS -> favoriteArtists
        FavoritesCategory.TRACKS -> favoriteTracks
        FavoritesCategory.PLAYLISTS -> favoritePlaylists
    }

@Composable
internal fun FavoritesCategoryGrid(
    category: FavoritesCategory,
    uiState: FavoritesUiState,
    contentPadding: PaddingValues,
    widthSizeClass: WindowWidthSizeClass,
    viewModel: FavoritesViewModel,
    playerViewModel: MusicPlayerViewModel,
    onItemClick: (AfinityItem) -> Unit,
    onPersonClick: (AfinityPerson) -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (AfinityArtist) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    mediaGrid:
        @Composable
        (items: List<AfinityItem>, landscape: Boolean, onClick: (AfinityItem) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    when (category) {
        FavoritesCategory.BOXSETS -> mediaGrid(uiState.boxSets, false, onItemClick)
        FavoritesCategory.MOVIES -> mediaGrid(uiState.movies, false, onItemClick)
        FavoritesCategory.SHOWS -> mediaGrid(uiState.shows, false, onItemClick)
        FavoritesCategory.SEASONS -> mediaGrid(uiState.seasons, false, onItemClick)
        FavoritesCategory.BOOKS -> mediaGrid(uiState.books, false, onItemClick)
        FavoritesCategory.AUDIOBOOKS -> mediaGrid(uiState.audiobooks, false, onItemClick)
        FavoritesCategory.VIDEOS -> mediaGrid(uiState.videos, true, onItemClick)
        FavoritesCategory.EPISODES ->
            mediaGrid(uiState.episodes, true) { viewModel.selectEpisode(it as AfinityEpisode) }

        FavoritesCategory.PHOTOS ->
            MasonryItemGrid(
                items = uiState.photos,
                onItemClick = onItemClick,
                contentPadding = contentPadding,
                modifier = modifier.fillMaxSize(),
            )

        FavoritesCategory.CHANNELS ->
            FavoritesGrid(
                columns = CardDimensions.landscapeGridCells(),
                contentPadding = contentPadding,
                modifier = modifier,
                items = uiState.channels,
                key = { it.id.toString() },
            ) { channel ->
                FavoriteChannelCard(
                    channel = channel,
                    onClick = {
                        PlayerLauncher.launchLiveChannel(context, channel.id, channel.name)
                    },
                    cardWidth = widthSizeClass.scaledLandscapeWidth,
                )
            }

        FavoritesCategory.PEOPLE ->
            FavoritesGrid(
                columns = CardDimensions.gridCells(),
                contentPadding = contentPadding,
                modifier = modifier,
                items = uiState.people,
                key = { it.id.toString() },
            ) { person ->
                FavoritePersonCard(
                    person = person,
                    onClick = { onPersonClick(person.toPerson()) },
                    cardWidth = widthSizeClass.scaledPortraitWidth,
                )
            }

        FavoritesCategory.ALBUMS ->
            FavoritesGrid(
                columns = CardDimensions.gridCells(),
                contentPadding = contentPadding,
                modifier = modifier,
                items = uiState.favoriteAlbums,
                key = { it.id },
            ) { album ->
                MusicAlbumCard(
                    album = album,
                    onClick = { onMusicAlbumClick(album.id.toString()) },
                    coverPlace = "favorites/grid",
                )
            }

        FavoritesCategory.ARTISTS ->
            FavoritesGrid(
                columns = CardDimensions.gridCells(),
                contentPadding = contentPadding,
                modifier = modifier,
                items = uiState.favoriteArtists,
                key = { it.id },
            ) { artist ->
                MusicArtistCard(
                    name = artist.name,
                    imageUrl = artist.images.primary?.toString(),
                    blurHash = artist.images.primaryImageBlurHash,
                    onClick = { onMusicArtistClick(artist) },
                    size = widthSizeClass.scaledPortraitWidth,
                )
            }

        FavoritesCategory.TRACKS -> {
            val currentTrackId by playerViewModel.currentTrackId.collectAsStateWithLifecycle()
            FavoritesGrid(
                columns = CardDimensions.gridCells(),
                contentPadding = contentPadding,
                modifier = modifier,
                items = uiState.favoriteTracks,
                key = { it.id },
            ) { track ->
                FavoriteTrackCard(
                    track = track,
                    isPlaying = track.id == currentTrackId,
                    onClick = {
                        startMusicService(context)
                        playerViewModel.playQueue(
                            uiState.favoriteTracks,
                            uiState.favoriteTracks.indexOf(track),
                        )
                    },
                    onInstantMix = {
                        startMusicService(context)
                        playerViewModel.playInstantMix(track.id)
                    },
                    onAddNext = { playerViewModel.addNext(listOf(track)) },
                    onAddLast = { playerViewModel.addLast(listOf(track)) },
                    onFavorite = { viewModel.toggleTrackFavorite(track) },
                )
            }
        }

        FavoritesCategory.PLAYLISTS ->
            FavoritesGrid(
                columns = CardDimensions.gridCells(),
                contentPadding = contentPadding,
                modifier = modifier,
                items = uiState.favoritePlaylists,
                key = { it.id },
            ) { playlist ->
                MusicPlaylistCard(
                    playlist = playlist,
                    onClick = { onMusicPlaylistClick(playlist.id.toString()) },
                )
            }
    }
}

@Composable
private fun <T> FavoritesGrid(
    columns: GridCells,
    contentPadding: PaddingValues,
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val gridState = rememberLazyGridState()
    val tvFocus = rememberTvGridFocus(gridState)
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier.fillMaxSize().tvGridFocus(tvFocus),
        state = gridState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
    ) {
        itemsIndexed(items = items, key = { _, item -> key(item) }) { index, item ->
            TvGridCard(tvFocus, index, closesGap()) { itemContent(item) }
        }
    }
}
