@file:UnstableApi

package com.makd.afinity.ui.favorites

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.ui.components.MediaItemsGrid
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.favorites.chips.MediaTypeChip
import com.makd.afinity.ui.favorites.chips.MediaTypeChipsLayout
import com.makd.afinity.ui.favorites.chips.MediaTypeOptions
import com.makd.afinity.ui.favorites.chips.SavedMediaTypeChips
import com.makd.afinity.ui.favorites.chips.arrangedBy
import com.makd.afinity.ui.favorites.chips.genreNames
import com.makd.afinity.ui.music.player.MusicPlayerViewModel

@Composable
internal fun FavoritesChips(
    uiState: FavoritesUiState,
    saved: SavedMediaTypeChips,
    widthSizeClass: WindowWidthSizeClass,
    viewModel: FavoritesViewModel,
    playerViewModel: MusicPlayerViewModel,
    onItemClick: (AfinityItem) -> Unit,
    onPersonClick: (AfinityPerson) -> Unit,
    onMusicAlbumClick: (String) -> Unit,
    onMusicArtistClick: (AfinityArtist) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val types =
        remember(uiState) {
            MediaTypeChip.entries.filter { type ->
                type.favoritesCategory?.let { uiState.itemsFor(it).isNotEmpty() } == true
            }
        }
    val selected = saved.selectedIn(types) ?: return
    val category = selected.favoritesCategory ?: return
    val genres = remember(uiState, category) { uiState.itemsFor(category).genreNames() }
    val options = saved.optionsFor(selected, genres)
    val arranged = remember(uiState, category, options) { uiState.arrangedBy(category, options) }

    MediaTypeChipsLayout(
        types = types,
        selected = selected,
        options = options,
        genres = genres,
        isEmpty = arranged.itemsFor(category).isEmpty(),
        playerClearance = playerClearance(),
        onSelect = viewModel.chips::select,
        onOptionsChange = { viewModel.chips.setOptions(selected, it) },
        modifier = modifier,
    ) { contentPadding ->
        FavoritesCategoryGrid(
            category = category,
            uiState = arranged,
            contentPadding = contentPadding,
            widthSizeClass = widthSizeClass,
            viewModel = viewModel,
            playerViewModel = playerViewModel,
            onItemClick = onItemClick,
            onPersonClick = onPersonClick,
            onMusicAlbumClick = onMusicAlbumClick,
            onMusicArtistClick = onMusicArtistClick,
            onMusicPlaylistClick = onMusicPlaylistClick,
        ) { items, landscape, onClick ->
            MediaItemsGrid(
                items = items,
                landscape = landscape,
                widthSizeClass = widthSizeClass,
                contentPadding = contentPadding,
                onItemClick = onClick,
            )
        }
    }
}

private fun FavoritesUiState.arrangedBy(
    category: FavoritesCategory,
    options: MediaTypeOptions,
): FavoritesUiState =
    when (category) {
        FavoritesCategory.BOXSETS -> copy(boxSets = boxSets.arrangedBy(options))
        FavoritesCategory.MOVIES -> copy(movies = movies.arrangedBy(options))
        FavoritesCategory.SHOWS -> copy(shows = shows.arrangedBy(options))
        FavoritesCategory.SEASONS -> copy(seasons = seasons.arrangedBy(options))
        FavoritesCategory.EPISODES -> copy(episodes = episodes.arrangedBy(options))
        FavoritesCategory.BOOKS -> copy(books = books.arrangedBy(options))
        FavoritesCategory.AUDIOBOOKS -> copy(audiobooks = audiobooks.arrangedBy(options))
        FavoritesCategory.VIDEOS -> copy(videos = videos.arrangedBy(options))
        FavoritesCategory.PHOTOS -> copy(photos = photos.arrangedBy(options))
        FavoritesCategory.CHANNELS -> copy(channels = channels.arrangedBy(options))
        FavoritesCategory.PEOPLE -> copy(people = people.arrangedBy(options))
        FavoritesCategory.ALBUMS -> copy(favoriteAlbums = favoriteAlbums.arrangedBy(options))
        FavoritesCategory.ARTISTS -> copy(favoriteArtists = favoriteArtists.arrangedBy(options))
        FavoritesCategory.TRACKS -> copy(favoriteTracks = favoriteTracks.arrangedBy(options))
        FavoritesCategory.PLAYLISTS ->
            copy(favoritePlaylists = favoritePlaylists.arrangedBy(options))
    }
