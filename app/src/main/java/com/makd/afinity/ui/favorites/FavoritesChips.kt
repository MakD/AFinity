@file:UnstableApi

package com.makd.afinity.ui.favorites

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.ui.components.MediaItemsGrid
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.favorites.chips.MediaTypeChip
import com.makd.afinity.ui.favorites.chips.MediaTypeChipsLayout
import com.makd.afinity.ui.favorites.chips.MediaTypeChipsView
import com.makd.afinity.ui.favorites.chips.MediaTypeFacts
import com.makd.afinity.ui.favorites.chips.MediaTypeFactsEntry
import com.makd.afinity.ui.favorites.chips.MediaTypeOptions
import com.makd.afinity.ui.favorites.chips.SavedMediaTypeChips
import com.makd.afinity.ui.favorites.chips.arrangedBy
import com.makd.afinity.ui.favorites.chips.mediaTypeChipsView
import com.makd.afinity.ui.music.player.MusicPlayerViewModel

@Composable
internal fun FavoritesChips(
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
    val view = viewModel.chipsView.collectAsStateWithLifecycle().value ?: return
    val category = view.selected.favoritesCategory ?: return
    val arranged = view.content

    MediaTypeChipsLayout(
        view = view,
        capabilities = view.selected.filters?.copy(favorites = false),
        isEmpty = arranged.itemsFor(category).isEmpty(),
        playerClearance = playerClearance(),
        chips = viewModel.chips,
        chipFacts = viewModel.chipFacts,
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

internal fun FavoritesUiState.chipsView(
    saved: SavedMediaTypeChips,
    entries: Map<MediaTypeChip, MediaTypeFactsEntry>,
): MediaTypeChipsView<FavoritesUiState>? {
    fun itemsFor(type: MediaTypeChip): List<Any> =
        type.favoritesCategory?.let { itemsFor(it) }.orEmpty()
    return mediaTypeChipsView(
        types = MediaTypeChip.entries.filter { itemsFor(it).isNotEmpty() },
        saved = saved,
        entries = entries,
        itemsFor = ::itemsFor,
        arrange = { type, options, facts ->
            type.favoritesCategory?.let { arrangedBy(it, options, facts) } ?: this
        },
    )
}

private fun FavoritesUiState.arrangedBy(
    category: FavoritesCategory,
    options: MediaTypeOptions,
    facts: MediaTypeFacts,
): FavoritesUiState =
    when (category) {
        FavoritesCategory.BOXSETS -> copy(boxSets = boxSets.arrangedBy(options, facts))
        FavoritesCategory.MOVIES -> copy(movies = movies.arrangedBy(options, facts))
        FavoritesCategory.SHOWS -> copy(shows = shows.arrangedBy(options, facts))
        FavoritesCategory.SEASONS -> copy(seasons = seasons.arrangedBy(options, facts))
        FavoritesCategory.EPISODES -> copy(episodes = episodes.arrangedBy(options, facts))
        FavoritesCategory.BOOKS -> copy(books = books.arrangedBy(options, facts))
        FavoritesCategory.AUDIOBOOKS -> copy(audiobooks = audiobooks.arrangedBy(options, facts))
        FavoritesCategory.VIDEOS -> copy(videos = videos.arrangedBy(options, facts))
        FavoritesCategory.PHOTOS -> copy(photos = photos.arrangedBy(options, facts))
        FavoritesCategory.CHANNELS -> copy(channels = channels.arrangedBy(options, facts))
        FavoritesCategory.PEOPLE -> copy(people = people.arrangedBy(options, facts))
        FavoritesCategory.ALBUMS -> copy(favoriteAlbums = favoriteAlbums.arrangedBy(options, facts))
        FavoritesCategory.ARTISTS ->
            copy(favoriteArtists = favoriteArtists.arrangedBy(options, facts))
        FavoritesCategory.TRACKS -> copy(favoriteTracks = favoriteTracks.arrangedBy(options, facts))
        FavoritesCategory.PLAYLISTS ->
            copy(favoritePlaylists = favoritePlaylists.arrangedBy(options, facts))
    }
